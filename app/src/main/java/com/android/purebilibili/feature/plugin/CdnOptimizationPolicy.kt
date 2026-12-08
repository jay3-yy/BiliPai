package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.network.cdn.CdnUrlClassifier
import com.android.purebilibili.data.model.response.biliMediaResourcePath
import com.android.purebilibili.data.model.response.isAkamaiCdnHost
import com.android.purebilibili.core.player.dash.AdaptiveDashPlaybackSource
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource

import java.net.URI
import java.security.MessageDigest

internal const val CDN_PREFETCH_SAFE_BUFFER_MS = 15_000L
internal const val CDN_PREFETCH_PROBE_BYTES = 32L * 1024L

/** The normal profile never invents a CDN address; it only ranks playurl candidates. */
enum class CdnOptimizationProfile {
    SAFE_SIGNED,
    LEGACY_EXPERIMENTAL
}

data class CdnAuthorizedCandidate(
    val url: String,
    val host: String = hostFromCdnUrl(url),
    val risky: Boolean = isRiskyCdnUrl(url)
)

data class CdnByteRange(
    val start: Long,
    val endInclusive: Long
) {
    val length: Long get() = (endInclusive - start + 1L).coerceAtLeast(0L)
}

data class CdnDashSegment(
    val range: CdnByteRange,
    val startTimeUs: Long,
    val durationUs: Long
)

data class CdnDashIndex(
    val segments: List<CdnDashSegment>,
    val timescale: Long
)

internal fun parseCdnByteRange(raw: String?): CdnByteRange? {
    val parts = raw?.trim()?.split('-', limit = 2) ?: return null
    val start = parts.getOrNull(0)?.toLongOrNull() ?: return null
    val end = parts.getOrNull(1)?.toLongOrNull() ?: return null
    return CdnByteRange(start, end).takeIf { it.length > 0L }
}

internal fun buildAuthorizedCdnCandidates(urls: List<String>): List<CdnAuthorizedCandidate> {
    return urls.asSequence()
        .filter { it.isNotBlank() }
        .map(::CdnAuthorizedCandidate)
        .distinctBy { it.url }
        .toList()
}

internal fun sortAuthorizedCdnCandidates(
    candidates: List<CdnAuthorizedCandidate>,
    healthByHost: Map<String, CdnCandidateHealth>,
    pinnedHost: String? = null
): List<CdnAuthorizedCandidate> {
    val normalizedPin = pinnedHost?.lowercase()?.takeIf { it.isNotBlank() }
    return candidates.sortedWith(
        compareByDescending<CdnAuthorizedCandidate> { it.host.equals(normalizedPin, ignoreCase = true) }
            .thenBy { it.risky }
            .thenByDescending { scoreCdnCandidate(healthByHost[it.host]) }
    )
}

internal fun isRiskyPlaybackCdnCandidate(candidate: PlaybackCdnCandidate): Boolean =
    isRiskyCdnUrl(candidate.videoUrl) || candidate.audioUrl?.let(::isRiskyCdnUrl) == true

internal fun sortSafeSignedPlaybackCandidates(
    candidates: List<PlaybackCdnCandidate>,
    healthByHost: Map<String, CdnCandidateHealth>,
    measuredHost: String? = null,
): List<PlaybackCdnCandidate> = candidates.sortedWith(
    compareBy(::isRiskyPlaybackCdnCandidate)
        .thenByDescending { scoreCdnCandidate(healthByHost[hostFromCdnUrl(it.videoUrl)]) }
        .thenByDescending {
            it.source == PlaybackCdnCandidateSource.ORIGINAL &&
                !isRiskyPlaybackCdnCandidate(it) && hostFromCdnUrl(it.videoUrl).equals(measuredHost, ignoreCase = true)
        }
)

internal fun buildPlaybackCdnCacheKeys(
    candidates: List<PlaybackCdnCandidate>,
    adaptiveDashSource: AdaptiveDashPlaybackSource? = null,
): Map<String, String> {
    return buildMap {
        candidates.forEach { candidate ->
            if (candidate.videoUrl.isNotBlank()) {
                put(candidate.videoUrl, buildCdnTrackCacheKey(trackId = "video", url = candidate.videoUrl))
            }
            candidate.audioUrl?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                put(audioUrl, buildCdnTrackCacheKey(trackId = "audio", url = audioUrl))
            }
        }
        adaptiveDashSource?.videoTracks?.forEach { track ->
            val url = track.getValidUrl()
            if (url.isNotBlank()) {
                put(url, buildCdnTrackCacheKey(trackId = "video", url = url))
            }
        }
        adaptiveDashSource?.audioTracks?.forEach { track ->
            val url = track.getValidUrl()
            if (url.isNotBlank()) {
                put(url, buildCdnTrackCacheKey(trackId = "audio", url = url))
            }
        }
    }
}

internal fun rebindAdaptiveDashSourceForCdnSelection(
    source: AdaptiveDashPlaybackSource?,
    originalVideoUrl: String,
    originalAudioUrl: String?,
    selectedVideoUrl: String,
    selectedAudioUrl: String?,
): AdaptiveDashPlaybackSource? {
    if (source == null) return null
    if (selectedVideoUrl == originalVideoUrl && selectedAudioUrl == originalAudioUrl) {
        return source
    }
    if (selectedVideoUrl.isBlank()) return null

    fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    fun baseUrlTagRegex(url: String): Regex =
        Regex("""(<BaseURL(?:\s+[^>]*)?>)${Regex.escape(escapeXml(url))}(</BaseURL>)""")

    /** 替换 MPD 中指定 BaseURL，去重同一 Representation 内重复地址并重排主备优先级。 */
    fun replaceBaseUrlTag(mpd: String, oldUrl: String, newUrl: String): String {
        val escapedNewUrl = escapeXml(newUrl)
        val replaced = baseUrlTagRegex(oldUrl).replace(mpd) { match ->
            "${match.groupValues[1]}$escapedNewUrl${match.groupValues[2]}"
        }
        return deduplicateRepresentationBaseUrls(replaced)
    }

    var manifest = source.manifest
    if (originalVideoUrl.isNotBlank() && selectedVideoUrl != originalVideoUrl) {
        if (!baseUrlTagRegex(originalVideoUrl).containsMatchIn(manifest)) return null
        manifest = replaceBaseUrlTag(manifest, originalVideoUrl, selectedVideoUrl)
    }

    val targetVideoHost = hostFromCdnUrl(selectedVideoUrl).takeIf {
        it.isNotBlank() && it != hostFromCdnUrl(originalVideoUrl)
    }
    val canRewriteVideoHost = isHostPortableCdnUrl(selectedVideoUrl) && isHostPortableCdnUrl(originalVideoUrl)

    val updatedVideoTracks = source.videoTracks.map { track ->
        val validUrl = track.getValidUrl()
        val rewrittenUrl = when {
            validUrl == originalVideoUrl -> selectedVideoUrl
            targetVideoHost != null -> resolveSiblingCdnUrl(
                validUrl, track.baseUrl, track.backupUrl.orEmpty(), targetVideoHost, canRewriteVideoHost,
            )
            else -> validUrl
        }
        if (rewrittenUrl != validUrl && validUrl.isNotBlank()) {
            if (baseUrlTagRegex(validUrl).containsMatchIn(manifest)) {
                manifest = replaceBaseUrlTag(manifest, validUrl, rewrittenUrl)
            }
            val cleanedBackups = track.backupUrl.orEmpty().filterNot { backup ->
                backup == rewrittenUrl || hostFromCdnUrl(backup) == hostFromCdnUrl(rewrittenUrl)
            }
            track.copy(baseUrl = rewrittenUrl, backupUrl = cleanedBackups)
        } else {
            track
        }
    }

    val audioChanged = !originalAudioUrl.isNullOrBlank() &&
        !selectedAudioUrl.isNullOrBlank() &&
        selectedAudioUrl != originalAudioUrl
    if (audioChanged) {
        if (!baseUrlTagRegex(originalAudioUrl!!).containsMatchIn(manifest)) return null
        manifest = replaceBaseUrlTag(manifest, originalAudioUrl!!, selectedAudioUrl!!)
    }

    val targetAudioHost = if (audioChanged) {
        hostFromCdnUrl(selectedAudioUrl!!).takeIf {
            it.isNotBlank() && it != hostFromCdnUrl(originalAudioUrl!!)
        }
    } else {
        null
    }
    val canRewriteAudioHost = audioChanged &&
        isHostPortableCdnUrl(selectedAudioUrl!!) && isHostPortableCdnUrl(originalAudioUrl!!)

    val updatedAudioTracks = source.audioTracks.map { track ->
        val validUrl = track.getValidUrl()
        val rewrittenUrl = when {
            audioChanged && validUrl == originalAudioUrl -> selectedAudioUrl!!
            targetAudioHost != null -> resolveSiblingCdnUrl(
                validUrl, track.baseUrl, track.backupUrl.orEmpty(), targetAudioHost, canRewriteAudioHost,
            )
            else -> validUrl
        }
        if (rewrittenUrl != validUrl && validUrl.isNotBlank()) {
            if (baseUrlTagRegex(validUrl).containsMatchIn(manifest)) {
                manifest = replaceBaseUrlTag(manifest, validUrl, rewrittenUrl)
            }
            val cleanedBackups = track.backupUrl.orEmpty().filterNot { backup ->
                backup == rewrittenUrl || hostFromCdnUrl(backup) == hostFromCdnUrl(rewrittenUrl)
            }
            track.copy(baseUrl = rewrittenUrl, backupUrl = cleanedBackups)
        } else {
            track
        }
    }

    return source.copy(
        manifest = manifest,
        videoTracks = updatedVideoTracks,
        audioTracks = updatedAudioTracks,
    )
}

private val representationBlockRegex = Regex("<Representation\\b[\\s\\S]*?</Representation>")
private val baseUrlLineRegex = Regex("""^(\s*)<BaseURL(?:\s+([^>]*))?>(.*)</BaseURL>\s*$""")
private val dvbPriorityAttrRegex = Regex("""\bdvb:priority="[^"]*"""")

private fun deduplicateRepresentationBaseUrls(manifest: String): String =
    representationBlockRegex.replace(manifest) { match ->
        val lines = match.value.lines()
        val seenUrls = LinkedHashSet<String>()
        val keptLines = ArrayList<String>(lines.size)
        val baseUrlIndices = ArrayList<Int>()
        for (line in lines) {
            val baseUrlMatch = baseUrlLineRegex.matchEntire(line)
            if (baseUrlMatch != null) {
                val url = baseUrlMatch.groupValues[3]
                if (seenUrls.add(url)) {
                    baseUrlIndices += keptLines.size
                    keptLines += line
                }
            } else {
                keptLines += line
            }
        }
        baseUrlIndices.forEachIndexed { priorityIndex, lineIndex ->
            val baseUrlMatch = baseUrlLineRegex.matchEntire(keptLines[lineIndex]) ?: return@forEachIndexed
            val indent = baseUrlMatch.groupValues[1]
            val rawAttrs = baseUrlMatch.groupValues[2]
            val url = baseUrlMatch.groupValues[3]
            val otherAttrs = dvbPriorityAttrRegex.replace(rawAttrs, "").trim().replace(Regex("\\s+"), " ")
            val attrs = buildString {
                if (baseUrlIndices.size > 1) {
                    append("""dvb:priority="${priorityIndex + 1}"""")
                }
                if (otherAttrs.isNotEmpty()) {
                    if (isNotEmpty()) append(' ')
                    append(otherAttrs)
                }
            }
            keptLines[lineIndex] = if (attrs.isEmpty()) {
                "$indent<BaseURL>$url</BaseURL>"
            } else {
                "$indent<BaseURL $attrs>$url</BaseURL>"
            }
        }
        keptLines.joinToString("\n")
    }

private fun resolveSiblingCdnUrl(
    currentUrl: String,
    baseUrl: String,
    backups: List<String>,
    host: String,
    canRewriteHost: Boolean,
): String {
    if (hostFromCdnUrl(currentUrl) == host) return currentUrl
    val nativeUrl = (sequenceOf(baseUrl) + backups.asSequence()).firstOrNull {
        hostFromCdnUrl(it) == host && !isRiskyCdnUrl(it)
    }
    if (nativeUrl != null) return nativeUrl
    return if (canRewriteHost && isHostPortableCdnUrl(currentUrl)) {
        rewriteBilivideoHost(currentUrl, host) ?: currentUrl
    } else {
        currentUrl
    }
}

/** 统一委托 `:network-core` 的 [CdnUrlClassifier]，避免与 core-data 各自维护两套黑名单。 */
internal fun isRiskyCdnUrl(url: String): Boolean = CdnUrlClassifier.isRiskyUrl(url)

/** 支持换域名的普通 /upgcxcode 地址。 */
internal fun isHostPortableCdnUrl(url: String): Boolean = CdnUrlClassifier.isHostPortableUrl(url)

internal fun isRiskyCdnHost(host: String): Boolean = CdnUrlClassifier.isRiskyHost(host)

internal fun resolveCdnPrefetchSegmentCount(bufferedDurationMs: Long): Int {
    return when {
        bufferedDurationMs < CDN_PREFETCH_SAFE_BUFFER_MS -> 0
        bufferedDurationMs < 30_000L -> 3
        bufferedDurationMs < 60_000L -> 5
        else -> 8
    }
}

/**
 * Produces a stable key for a single media track across signed mirrors. The supplied track id
 * is intentionally part of the key so video and audio paths can never share cache spans.
 */
internal fun buildCdnTrackCacheKey(trackId: String, url: String): String {
    val path = biliMediaResourcePath(url) ?: url
    val digest = MessageDigest.getInstance("SHA-256")
        .digest((trackId + '\u0000' + path).toByteArray())
        .take(12)
        .joinToString("") { "%02x".format(it) }
    return "bili-cdn-track:$digest"
}

/** Parses an ISO-BMFF sidx response whose first byte maps to [indexRangeStart]. */
internal fun parseCdnSidx(bytes: ByteArray, indexRangeStart: Long): CdnDashIndex? {
    var offset = 0
    while (offset + 8 <= bytes.size) {
        val size32 = readUInt32(bytes, offset) ?: return null
        val type = bytes.copyOfRange(offset + 4, offset + 8).decodeToString()
        val headerSize = when (size32) {
            1L -> 16
            0L -> bytes.size - offset
            else -> 8
        }
        val boxSize = when (size32) {
            1L -> readUInt64(bytes, offset + 8) ?: return null
            0L -> (bytes.size - offset).toLong()
            else -> size32
        }
        if (boxSize < headerSize || offset + boxSize > bytes.size) return null
        if (type == "sidx") {
            return parseSidxBox(
                bytes = bytes,
                boxOffset = offset,
                boxSize = boxSize.toInt(),
                headerSize = headerSize,
                absoluteBoxOffset = indexRangeStart + offset
            )
        }
        offset += boxSize.toInt()
    }
    return null
}

private fun parseSidxBox(
    bytes: ByteArray,
    boxOffset: Int,
    boxSize: Int,
    headerSize: Int,
    absoluteBoxOffset: Long
): CdnDashIndex? {
    var cursor = boxOffset + headerSize
    val version = bytes.getOrNull(cursor)?.toInt()?.and(0xff) ?: return null
    cursor += 4 // version + flags
    cursor += 4 // reference id
    val timescale = readUInt32(bytes, cursor) ?: return null
    if (timescale <= 0L) return null
    cursor += 4
    val earliestPresentationTime: Long
    val firstOffset: Long
    if (version == 0) {
        earliestPresentationTime = readUInt32(bytes, cursor) ?: return null
        cursor += 4
        firstOffset = readUInt32(bytes, cursor) ?: return null
        cursor += 4
    } else if (version == 1) {
        earliestPresentationTime = readUInt64(bytes, cursor) ?: return null
        cursor += 8
        firstOffset = readUInt64(bytes, cursor) ?: return null
        cursor += 8
    } else {
        return null
    }
    cursor += 2 // reserved
    val referenceCount = readUInt16(bytes, cursor) ?: return null
    cursor += 2
    var segmentOffset = absoluteBoxOffset + boxSize + firstOffset
    var segmentTime = earliestPresentationTime
    val segments = buildList {
        repeat(referenceCount) {
            val reference = readUInt32(bytes, cursor) ?: return null
            cursor += 4
            val referenceType = reference shr 31
            val referencedSize = reference and 0x7fff_ffffL
            val duration = readUInt32(bytes, cursor) ?: return null
            cursor += 4
            cursor += 4 // starts_with_SAP, SAP type, SAP delta time
            if (referencedSize <= 0L) return null
            if (referenceType == 0L) {
                add(
                    CdnDashSegment(
                        range = CdnByteRange(segmentOffset, segmentOffset + referencedSize - 1L),
                        startTimeUs = segmentTime * 1_000_000L / timescale,
                        durationUs = duration * 1_000_000L / timescale
                    )
                )
            }
            segmentOffset += referencedSize
            segmentTime += duration
        }
    }
    return CdnDashIndex(segments = segments, timescale = timescale)
}

private fun readUInt16(bytes: ByteArray, offset: Int): Int? {
    if (offset < 0 || offset + 2 > bytes.size) return null
    return ((bytes[offset].toInt() and 0xff) shl 8) or (bytes[offset + 1].toInt() and 0xff)
}

private fun readUInt32(bytes: ByteArray, offset: Int): Long? {
    if (offset < 0 || offset + 4 > bytes.size) return null
    return (0 until 4).fold(0L) { value, index ->
        (value shl 8) or (bytes[offset + index].toLong() and 0xffL)
    }
}

private fun readUInt64(bytes: ByteArray, offset: Int): Long? {
    if (offset < 0 || offset + 8 > bytes.size) return null
    return (0 until 8).fold(0L) { value, index ->
        (value shl 8) or (bytes[offset + index].toLong() and 0xffL)
    }
}
