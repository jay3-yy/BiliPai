package com.android.purebilibili.feature.plugin

import com.android.purebilibili.R
import com.android.purebilibili.core.network.cdn.CdnNodeCatalog
import com.android.purebilibili.core.network.cdn.CdnUrlClassifier
import com.android.purebilibili.core.network.cdn.InferredNetworkGeo
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.data.model.response.biliMediaResourcePath
import com.android.purebilibili.data.model.response.isAkamaiCdnHost
import java.net.URI

enum class CdnAccelerationMode(
    val storageValue: String,
    private val defaultLabel: String,
    private val defaultDescription: String,
    val labelRes: Int,
    val descriptionRes: Int,
) {
    OFF(
        storageValue = "off",
        defaultLabel = "关闭",
        defaultDescription = "始终使用单连接（支持 HTTP/3），省流量且最稳妥",
        labelRes = R.string.w15_cdn_accel_off,
        descriptionRes = R.string.w15_cdn_accel_off_desc,
    ),
    ON_DEMAND(
        storageValue = "on_demand",
        defaultLabel = "按需",
        defaultDescription = "默认单连接；仅在 Wi-Fi 下吞吐不足或缓冲偏低时自动启用 4–6 线程加速，缓冲充足即退回单连接",
        labelRes = R.string.w15_cdn_accel_on_demand,
        descriptionRes = R.string.w15_cdn_accel_on_demand_desc,
    ),
    ALWAYS(
        storageValue = "always",
        defaultLabel = "始终",
        defaultDescription = "始终按设定线程数与节点池并发拉取，适合海外跨洋或 4K 高码率场景",
        labelRes = R.string.w15_cdn_accel_always,
        descriptionRes = R.string.w15_cdn_accel_always_desc,
    );

    val label: String get() = localizedString(labelRes, defaultLabel)
    val description: String get() = localizedString(descriptionRes, defaultDescription)

    companion object {
        val DEFAULT = ON_DEMAND

        fun fromStorageValue(value: String?, legacyParallelEnabled: Boolean = false): CdnAccelerationMode {
            val matched = entries.firstOrNull { it.storageValue == value }
            if (matched != null) return matched
            return if (legacyParallelEnabled) ALWAYS else DEFAULT
        }
    }
}

enum class CdnParallelMirrorMode(
    val storageValue: String,
    private val defaultLabel: String,
    private val defaultDescription: String,
    val labelRes: Int,
    val descriptionRes: Int,
) {
    AUTO_ADAPTIVE(
        storageValue = "auto_adaptive",
        defaultLabel = "智能匹配",
        defaultDescription = "按当前网络区域自动匹配：海外使用海外优先+大陆补片混合池，大陆使用安全签名线路",
        labelRes = R.string.w15_cdn_mirror_auto,
        descriptionRes = R.string.w15_cdn_mirror_auto_desc,
    ),
    SAFE_SIGNED(
        storageValue = "safe_signed",
        defaultLabel = "仅签名",
        defaultDescription = "仅使用 B 站当前返回的签名线路，不合成额外镜像",
        labelRes = R.string.w15_cdn_mirror_signed,
        descriptionRes = R.string.w15_cdn_mirror_signed_desc,
    ),
    HYBRID_OVERSEAS(
        storageValue = "hybrid_overseas",
        defaultLabel = "海外混合",
        defaultDescription = "首包优先海外与香港边缘节点，回源偏慢时自动拉入大陆 UPOS 并发补片",
        labelRes = R.string.w15_cdn_mirror_hybrid,
        descriptionRes = R.string.w15_cdn_mirror_hybrid_desc,
    ),
    MAINLAND_UPOS(
        storageValue = "mainland_upos",
        defaultLabel = "大陆节点",
        defaultDescription = "海外观看冷门/4K 视频推荐：从多个大陆官方 UPOS 节点并发拉取，失败自动回退原线路",
        labelRes = R.string.w15_cdn_mirror_cn,
        descriptionRes = R.string.w15_cdn_mirror_cn_desc,
    ),
    OVERSEAS_UPOS(
        storageValue = "overseas_upos",
        defaultLabel = "海外节点",
        defaultDescription = "优先使用海外与香港官方镜像节点并发拉取",
        labelRes = R.string.w15_cdn_mirror_os,
        descriptionRes = R.string.w15_cdn_mirror_os_desc,
    ),
    CUSTOM_HOSTS(
        storageValue = "custom_hosts",
        defaultLabel = "自定义",
        defaultDescription = "仅在手动指定的 B 站官方 CDN 域名间并发拉取",
        labelRes = R.string.w15_custom,
        descriptionRes = R.string.w15_cdn_mirror_custom_desc,
    );

    val label: String get() = localizedString(labelRes, defaultLabel)
    val description: String get() = localizedString(descriptionRes, defaultDescription)

    companion object {
        fun fromStorageValue(value: String?): CdnParallelMirrorMode =
            entries.firstOrNull { it.storageValue == value } ?: AUTO_ADAPTIVE
    }
}

enum class CdnConcurrencyPreset(
    val storageValue: Int,
    private val defaultLabel: String,
    val labelRes: Int? = null,
    val maxConnections: Int,
    val isAuto: Boolean,
) {
    CONSERVATIVE(
        storageValue = 4,
        defaultLabel = "保守",
        labelRes = R.string.w15_cdn_con_conservative,
        maxConnections = CDN_MAX_CONNECTIONS,
        isAuto = false,
    ),
    AUTO(
        storageValue = 0,
        defaultLabel = "自动",
        labelRes = R.string.w15_cdn_con_auto,
        maxConnections = CDN_ENHANCED_MAX_CONNECTIONS,
        isAuto = true,
    ),
    THREADS_8(
        storageValue = 8,
        defaultLabel = "8",
        maxConnections = 8,
        isAuto = false,
    ),
    THREADS_16(
        storageValue = 16,
        defaultLabel = "16",
        maxConnections = 16,
        isAuto = false,
    ),
    THREADS_32(
        storageValue = 32,
        defaultLabel = "32",
        maxConnections = 32,
        isAuto = false,
    );

    val label: String
        get() = labelRes?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromStorageValue(value: Int?): CdnConcurrencyPreset =
            entries.firstOrNull { it.storageValue == value } ?: CONSERVATIVE
    }
}

data class CdnParallelConfig(
    val active: Boolean = false,
    val parallel: Boolean = false,
    val accelerationMode: CdnAccelerationMode = if (parallel) CdnAccelerationMode.ALWAYS else CdnAccelerationMode.OFF,
    val mirrorMode: CdnParallelMirrorMode = CdnParallelMirrorMode.SAFE_SIGNED,
    val concurrencyPreset: CdnConcurrencyPreset = CdnConcurrencyPreset.CONSERVATIVE,
    val allowCellular: Boolean = false,
    val customHosts: List<String> = emptyList(),
) {
    val isOnDemand: Boolean
        get() = active && accelerationMode == CdnAccelerationMode.ON_DEMAND

    val isAlwaysParallel: Boolean
        get() = active && accelerationMode == CdnAccelerationMode.ALWAYS

    val isEnhanced: Boolean
        get() = mirrorMode != CdnParallelMirrorMode.SAFE_SIGNED ||
            concurrencyPreset != CdnConcurrencyPreset.CONSERVATIVE

    val maxConnections: Int
        get() = when {
            isOnDemand -> minOf(6, maxOf(CDN_MAX_CONNECTIONS, concurrencyPreset.maxConnections))
            isEnhanced -> concurrencyPreset.maxConnections
            else -> CDN_MAX_CONNECTIONS
        }

    val allowOpenEndedParallel: Boolean
        get() = active && (isAlwaysParallel || isOnDemand) && isEnhanced
}

internal val BTR_MAINLAND_UPOS_HOSTS: List<String> = CdnNodeCatalog.mainlandPoolHosts

internal val BTR_OVERSEAS_UPOS_HOSTS: List<String> = CdnNodeCatalog.overseasPoolHosts

internal val BTR_HYBRID_OVERSEAS_UPOS_HOSTS: List<String> = CdnNodeCatalog.hybridOverseasPoolHosts

internal const val CDN_EWMA_MIN_SAMPLE_BYTES = 48 * 1024
internal const val CDN_MEASUREMENT_TTL_MS = 90_000L

internal fun normalizeBiliCdnHost(raw: String): String? =
    CdnUrlClassifier.normalizeTrustedMediaHost(raw)

internal fun parseCustomCdnHosts(raw: String): Pair<List<String>, List<String>> {
    val tokens = raw.split(',', ';', '\n', '\r', ' ', '\t')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    val valid = mutableListOf<String>()
    val invalid = mutableListOf<String>()
    for (token in tokens) {
        val normalized = normalizeBiliCdnHost(token)
        if (normalized != null) {
            if (normalized !in valid) valid += normalized
        } else {
            invalid += token
        }
    }
    return valid.take(16) to invalid
}

internal fun isAkamaiCdnUrl(url: String): Boolean = isAkamaiCdnHost(hostFromCdnUrl(url))

internal fun isRelayMediaUrl(url: String): Boolean {
    if (isRiskyCdnUrl(url)) return true
    val path = runCatching { URI(url).rawPath.orEmpty() }.getOrDefault("")
    return path.startsWith("/v1/resource/", ignoreCase = true)
}

private fun swapPortableMediaHost(rawUrl: String, targetHost: String): String? {
    val normalizedHost = normalizeBiliCdnHost(targetHost) ?: return null
    if (!rawUrl.startsWith("https://", ignoreCase = true) || !isHostPortableCdnUrl(rawUrl)) return null
    return rewriteBilivideoHost(rawUrl, normalizedHost)
}

internal fun buildParallelMirrorUrls(
    originalUrls: List<String>,
    mode: CdnParallelMirrorMode,
    customHosts: List<String> = emptyList(),
): List<String> {
    val originals = originalUrls
        .map { it.trim() }
        .filter { url ->
            runCatching {
                val uri = URI(url)
                uri.scheme.equals("https", ignoreCase = true) &&
                    !uri.host.isNullOrBlank() &&
                    (!uri.rawPath.isNullOrBlank() || !biliMediaResourcePath(url).isNullOrBlank())
            }.getOrDefault(false)
        }
        .distinct()
    if (originals.isEmpty() || mode == CdnParallelMirrorMode.SAFE_SIGNED) {
        return originals
    }

    val effectiveMode = if (mode == CdnParallelMirrorMode.AUTO_ADAPTIVE) {
        when (CdnUrlClassifier.inferGeoFromUrls(originals)) {
            InferredNetworkGeo.OVERSEAS -> CdnParallelMirrorMode.HYBRID_OVERSEAS
            InferredNetworkGeo.MAINLAND, InferredNetworkGeo.UNKNOWN -> return originals
        }
    } else {
        mode
    }

    val canonicalOriginals = originals.map { url ->
        if (isAkamaiCdnUrl(url)) return@map url
        runCatching {
            val uri = URI(url)
            if (uri.port == 443) {
                val userInfo = uri.rawUserInfo?.let { "$it@" }.orEmpty()
                val query = uri.rawQuery?.let { "?$it" }.orEmpty()
                val fragment = uri.rawFragment?.let { "#$it" }.orEmpty()
                "https://$userInfo${uri.host}${uri.rawPath}$query$fragment"
            } else {
                url
            }
        }.getOrDefault(url)
    }.distinct()

    val normalizedCustom = customHosts.mapNotNull(::normalizeBiliCdnHost).distinct()
    val targetHosts = when (effectiveMode) {
        CdnParallelMirrorMode.CUSTOM_HOSTS ->
            normalizedCustom.ifEmpty { BTR_MAINLAND_UPOS_HOSTS }
        CdnParallelMirrorMode.OVERSEAS_UPOS -> BTR_OVERSEAS_UPOS_HOSTS
        CdnParallelMirrorMode.HYBRID_OVERSEAS -> BTR_HYBRID_OVERSEAS_UPOS_HOSTS
        CdnParallelMirrorMode.MAINLAND_UPOS -> BTR_MAINLAND_UPOS_HOSTS
        CdnParallelMirrorMode.SAFE_SIGNED, CdnParallelMirrorMode.AUTO_ADAPTIVE -> return originals
    }

    val ordinary = canonicalOriginals.filterNot(::isRelayMediaUrl)
    val donor = ordinary.firstOrNull(::isHostPortableCdnUrl)
    val synthetic = donor?.let { url -> targetHosts.mapNotNull { host -> swapPortableMediaHost(url, host) } }.orEmpty()

    val allowedOriginals = when {
        effectiveMode == CdnParallelMirrorMode.CUSTOM_HOSTS && normalizedCustom.isNotEmpty() ->
            canonicalOriginals.filter { hostFromCdnUrl(it) in normalizedCustom }
        effectiveMode == CdnParallelMirrorMode.OVERSEAS_UPOS ->
            ordinary.filter { hostFromCdnUrl(it) !in BTR_MAINLAND_UPOS_HOSTS }
        effectiveMode == CdnParallelMirrorMode.HYBRID_OVERSEAS ->
            ordinary.sortedByDescending { CdnUrlClassifier.isOverseasHost(hostFromCdnUrl(it)) }
        else ->
            ordinary.filter { hostFromCdnUrl(it) in BTR_MAINLAND_UPOS_HOSTS }
    }

    val combined = (allowedOriginals + synthetic).distinct()
    return when {
        combined.isNotEmpty() -> combined
        ordinary.isNotEmpty() -> ordinary
        else -> canonicalOriginals
    }
}

/**
 * Tracks 0-byte failures per `(host, pathAndQuery)` and attributes HTTP 4xx blame between
 * CDN nodes and signed addresses using proven-good sets, matching BTR's `createBanList`.
 */
internal class CdnSessionBanList(
    private val strikeLimit: Int = 2,
) {
    private data class StrikeKey(
        val node: String,
        val address: String,
        val refused: Boolean,
    )

    private sealed interface BanTarget {
        data class Node(val host: String) : BanTarget
        data class Address(val address: String) : BanTarget
        data class Pair(val host: String, val address: String) : BanTarget
    }

    private val emptyReplies = mutableMapOf<StrikeKey, Int>()
    private val goodNodes = mutableSetOf<String>()
    private val goodAddresses = mutableSetOf<String>()
    private var banned: Set<BanTarget> = emptySet()

    @Synchronized
    fun recordFailure(url: String, receivedBytes: Long, httpStatus: Int?): Boolean {
        if (receivedBytes > 0L) return false
        if (httpStatus == 412 || httpStatus == 429) return false
        val node = hostFromCdnUrl(url)
        val address = addressOf(url)
        if (node.isBlank()) return false
        val refused = httpStatus != null && httpStatus in 400..499
        val key = StrikeKey(node = node, address = address, refused = refused)
        emptyReplies[key] = (emptyReplies[key] ?: 0) + 1
        return recompute()
    }

    @Synchronized
    fun recordSuccess(url: String) {
        val node = hostFromCdnUrl(url)
        val address = addressOf(url)
        if (node.isBlank()) return
        val changed = goodNodes.add(node) or (address.isNotBlank() && goodAddresses.add(address))
        if (changed) recompute()
    }

    @Synchronized
    fun allows(url: String): Boolean {
        val node = hostFromCdnUrl(url)
        val address = addressOf(url)
        return BanTarget.Node(node) !in banned &&
            BanTarget.Address(address) !in banned &&
            BanTarget.Pair(node, address) !in banned
    }

    @Synchronized
    fun isNodeBanned(host: String): Boolean = BanTarget.Node(host.lowercase()) in banned

    @Synchronized
    fun bannedHosts(): Set<String> =
        banned.filterIsInstance<BanTarget.Node>().mapTo(linkedSetOf()) { it.host }

    @Synchronized
    fun reset() {
        emptyReplies.clear()
        goodNodes.clear()
        goodAddresses.clear()
        banned = emptySet()
    }

    private fun recompute(): Boolean {
        val strikes = mutableMapOf<BanTarget, Int>()
        for ((key, count) in emptyReplies) {
            val target: BanTarget? = when {
                !key.refused -> BanTarget.Node(key.node)
                key.node in goodNodes && key.address in goodAddresses -> BanTarget.Pair(key.node, key.address)
                key.node in goodNodes -> BanTarget.Address(key.address)
                key.address in goodAddresses -> BanTarget.Node(key.node)
                else -> null
            }
            if (target != null) {
                strikes[target] = (strikes[target] ?: 0) + count
            }
        }
        val nextBanned = strikes.filterValues { it >= strikeLimit }.keys.toSet()
        val added = nextBanned.any { it !in banned }
        banned = nextBanned
        return added
    }

    private fun addressOf(url: String): String = runCatching {
        val uri = URI(url)
        val path = uri.rawPath.orEmpty()
        val query = uri.rawQuery?.let { "?$it" }.orEmpty()
        path + query
    }.getOrDefault("")
}

internal fun updateNodeEwmaBps(previousBps: Long, sampleBps: Long): Long {
    if (sampleBps <= 0L) return previousBps.coerceAtLeast(0L)
    if (previousBps <= 0L) return sampleBps
    return (previousBps * 65L + sampleBps * 35L) / 100L
}

/**
 * Selects a bounded candidate pool combining the fastest freshly measured hosts with 1-2
 * exploration slots for unmeasured or stale (>90s) hosts so new mirrors can prove themselves.
 */
internal fun selectParallelCandidates(
    pool: List<String>,
    speedsByHost: Map<String, Long>,
    measuredAtByHost: Map<String, Long>,
    nowMs: Long,
    width: Int,
    exploreCursor: Int,
): Pair<List<String>, Int> {
    if (pool.isEmpty() || width <= 0) return emptyList<String>() to exploreCursor
    fun isFresh(url: String): Boolean {
        val host = hostFromCdnUrl(url)
        val speed = speedsByHost[host] ?: 0L
        val measuredAt = measuredAtByHost[host] ?: 0L
        return speed > 0L && measuredAt > 0L && nowMs - measuredAt <= CDN_MEASUREMENT_TTL_MS
    }

    val measured = pool.filter(::isFresh)
        .sortedByDescending { speedsByHost[hostFromCdnUrl(it)] ?: 0L }
    val unmeasured = pool.filterNot(::isFresh)
    val effectiveWidth = width.coerceAtMost(pool.size)
    val explorePlaces = if (unmeasured.isEmpty()) {
        0
    } else {
        minOf(unmeasured.size, maxOf(1, effectiveWidth - measured.size))
    }
    val measuredLimit = (effectiveWidth - explorePlaces).coerceAtLeast(0)
    val selected = LinkedHashSet<String>(effectiveWidth)
    measured.take(measuredLimit).forEach { selected += it }
    repeat(explorePlaces) { offset ->
        val index = ((exploreCursor % unmeasured.size) + unmeasured.size + offset) % unmeasured.size
        selected += unmeasured[index]
    }
    for (url in pool) {
        if (selected.size >= effectiveWidth) break
        selected += url
    }
    val nextCursor = if (unmeasured.isEmpty()) 0 else (exploreCursor + explorePlaces) % unmeasured.size
    return selected.toList() to nextCursor
}

/**
 * Distributes [pieceCount] primary piece URLs proportionally to measured EWMA speed, capping
 * unmeasured exploration candidates to a single trial piece so slow nodes cannot stall a window.
 */
internal fun assignPieceUrlsBySpeed(
    pieceCount: Int,
    candidates: List<String>,
    speedOf: (String) -> Long,
): List<String> {
    if (pieceCount <= 0 || candidates.isEmpty()) return emptyList()
    if (candidates.size == 1) return List(pieceCount) { candidates.first() }

    val measured = candidates.filter { speedOf(it) > 0L }
        .sortedByDescending(speedOf)
    val unmeasured = candidates.filter { speedOf(it) <= 0L }
    if (measured.isEmpty()) {
        return List(pieceCount) { index -> candidates[index % candidates.size] }
    }

    val assignments = mutableListOf<String>()
    val trialCount = minOf(unmeasured.size, maxOf(1, pieceCount / 4), (pieceCount - 1).coerceAtLeast(0))
    val exploreSlots = unmeasured.take(trialCount)
    val remainingPieces = pieceCount - exploreSlots.size

    val totalSpeed = measured.sumOf { speedOf(it).coerceAtLeast(1L) }.toDouble()
    val quotas = measured.map { url ->
        val exact = remainingPieces * (speedOf(url).toDouble() / totalSpeed)
        val floor = exact.toInt()
        Triple(url, floor, exact - floor)
    }.toMutableList()
    var assigned = quotas.sumOf { it.second }
    val remainderOrder = quotas.indices.sortedByDescending { quotas[it].third }
    var r = 0
    while (assigned < remainingPieces && remainderOrder.isNotEmpty()) {
        val idx = remainderOrder[r % remainderOrder.size]
        val current = quotas[idx]
        quotas[idx] = current.copy(second = current.second + 1)
        assigned++
        r++
    }

    // Interleave high-speed nodes and place single trial pieces near the middle/tail so startup
    // head pieces stay on the proven fastest mirrors.
    val buckets = quotas.map { (url, count, _) -> ArrayDeque(List(count) { url }) }
    while (assignments.size < remainingPieces) {
        var added = false
        for (bucket in buckets) {
            if (bucket.isNotEmpty() && assignments.size < remainingPieces) {
                assignments += bucket.removeFirst()
                added = true
            }
        }
        if (!added) break
    }
    exploreSlots.forEach { trialUrl ->
        val insertAt = minOf(assignments.size, maxOf(1, assignments.size / 2))
        assignments.add(insertAt, trialUrl)
    }
    while (assignments.size < pieceCount) {
        assignments += measured.first()
    }
    return assignments.take(pieceCount)
}
