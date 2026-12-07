package com.android.purebilibili.feature.plugin

import com.android.purebilibili.data.model.response.biliMcdnTfProxyUrl
import com.android.purebilibili.data.model.response.isAkamaiCdnHost
import com.android.purebilibili.data.model.response.isBiliMcdnTfResource
import kotlinx.serialization.Serializable
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource
import com.android.purebilibili.plugin.sdk.CdnHealthEvent
import com.android.purebilibili.plugin.sdk.CdnLineDiagnostic
import java.net.URI
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

@Serializable
data class IpLocationSnapshot(
    val addr: String = "",
    val country: String = "",
    val province: String = "",
    val city: String = "",
    val isp: String = ""
)

data class CdnRegionSelection(
    val region: String,
    val hosts: List<String>,
    val fallbackUsed: Boolean
)

data class CdnRewriteResult(
    val urls: List<String>,
    val rewrittenCount: Int
)

@Serializable
data class CdnCustomRule(
    val pattern: String = "",
    val replacement: String = "",
    val enabled: Boolean = true
)


enum class PlaybackCdnPreference(
    val storageValue: String,
    private val defaultDisplayName: String,
    val displayNameRes: Int,
    val host: String? = null,
) {
    AUTO("auto", "自动优选", R.string.w15_cdn_pol_auto),
    BASE_URL("base_url", "基础URL", R.string.w15_cdn_pol_base),
    BACKUP_URL("backup_url", "备用URL", R.string.w15_cdn_pol_backup),
    ALI("ali", "ali（阿里云）", R.string.w15_cdn_pol_ali, "upos-sz-mirrorali.bilivideo.com"),
    ALIB("alib", "alib（阿里云）", R.string.w15_cdn_pol_alib, "upos-sz-mirroralib.bilivideo.com"),
    ALIO1("alio1", "alio1（阿里云）", R.string.w15_cdn_pol_alio1, "upos-sz-mirroralio1.bilivideo.com"),
    COS("cos", "cos（腾讯云）", R.string.w15_cdn_pol_cos, "upos-sz-mirrorcos.bilivideo.com"),
    COSB("cosb", "cosb（腾讯云，VOD加速类型）", R.string.w15_cdn_pol_cosb, "upos-sz-mirrorcosb.bilivideo.com"),
    COSO1("coso1", "coso1（腾讯云）", R.string.w15_cdn_pol_coso1, "upos-sz-mirrorcoso1.bilivideo.com"),
    HW("hw", "hw（华为云，融合CDN）", R.string.w15_cdn_pol_hw, "upos-sz-mirrorhw.bilivideo.com"),
    HWB("hwb", "hwb（华为云，融合CDN）", R.string.w15_cdn_pol_hwb, "upos-sz-mirrorhwb.bilivideo.com"),
    HWO1("hwo1", "hwo1（华为云，融合CDN）", R.string.w15_cdn_pol_hwo1, "upos-sz-mirrorhwo1.bilivideo.com"),
    HW_08C("08c", "08c（华为云，融合CDN）", R.string.w15_cdn_pol_08c, "upos-sz-mirror08c.bilivideo.com"),
    HW_08H("08h", "08h（华为云，融合CDN）", R.string.w15_cdn_pol_08h, "upos-sz-mirror08h.bilivideo.com"),
    HW_08CT("08ct", "08ct（华为云，融合CDN）", R.string.w15_cdn_pol_08ct, "upos-sz-mirror08ct.bilivideo.com"),
    TF_HW("tf_hw", "tf_hw（华为云）", R.string.w15_cdn_pol_tfhw, "upos-tf-all-hw.bilivideo.com"),
    TF_TX("tf_tx", "tf_tx（腾讯云）", R.string.w15_cdn_pol_tftx, "upos-tf-all-tx.bilivideo.com"),
    AKAMAI("akamai", "Akamai 海外（原始地址）", R.string.w15_cdn_pol_akamai, "upos-hz-mirrorakam.akamaized.net"),
    ALIOV("aliov", "aliov（阿里云海外）", R.string.w15_cdn_pol_aliov, "upos-sz-mirroraliov.bilivideo.com"),
    COSOV("cosov", "cosov（腾讯云海外）", R.string.w15_cdn_pol_cosov, "upos-sz-mirrorcosov.bilivideo.com"),
    HWOV("hwov", "hwov（华为云海外）", R.string.w15_cdn_pol_hwov, "upos-sz-mirrorhwov.bilivideo.com"),
    HK_BCACHE("hk_bcache", "hk_bcache（Bilibili海外）", R.string.w15_cdn_pol_hk, "cn-hk-eq-bcache-01.bilivideo.com");

    val displayName: String get() = localizedString(displayNameRes, defaultDisplayName)

    companion object {
        val DEFAULT = AUTO

        fun fromStorageValue(value: String?): PlaybackCdnPreference =
            entries.firstOrNull { it.storageValue == value } ?: DEFAULT
    }
}

internal fun applyPlaybackCdnPreference(
    candidates: List<PlaybackCdnCandidate>,
    preference: PlaybackCdnPreference,
    pluginApplied: Boolean = false,
    measuredPreference: PlaybackCdnPreference? = null,
): List<PlaybackCdnCandidate> {
    if (candidates.isEmpty()) return candidates

    if (preference == PlaybackCdnPreference.AKAMAI) {
        val native = candidates.firstOrNull { isAkamaiCdnUrl(it.videoUrl) }
        if (native == null) {
            return applyPlaybackCdnPreference(candidates, PlaybackCdnPreference.AUTO, pluginApplied, measuredPreference)
        }
        return listOf(native) + candidates.filterNot { it == native }
    }

    if (preference == PlaybackCdnPreference.AUTO) {
        // 有常规签名候选时保留实际下发的地址；仅在全是高风险线路时沿用现有兼容回退。
        val hasRegularSignedCandidate = candidates.any { !isRiskyPlaybackCdnCandidate(it) }
        val playbackCandidates = if (hasRegularSignedCandidate) candidates else normalizePlaybackCdnCandidates(candidates)
        if (pluginApplied) return playbackCandidates
        return sortSafeSignedPlaybackCandidates(
            playbackCandidates,
            healthByHost = emptyMap(),
            measuredHost = measuredPreference?.host?.takeIf { hasRegularSignedCandidate },
        )
    }

    val host = preference.host
    if (host != null) {
        val base = candidates.firstOrNull {
            isHostPortableCdnUrl(it.videoUrl) && (it.audioUrl?.let(::isHostPortableCdnUrl) != false)
        } ?: candidates.firstOrNull { isHostPortableCdnUrl(it.videoUrl) }
        val preferred = base?.copy(
            videoUrl = rewriteBilivideoHost(base.videoUrl, host) ?: base.videoUrl,
            audioUrl = base.audioUrl?.let {
                if (isHostPortableCdnUrl(it)) rewriteBilivideoHost(it, host) ?: it else it
            },
        )
        return (listOfNotNull(preferred) + normalizePlaybackCdnCandidates(candidates))
            .distinctBy { it.videoUrl to it.audioUrl }
    }

    if (pluginApplied) return normalizePlaybackCdnCandidates(candidates)
    if (preference != PlaybackCdnPreference.BASE_URL) {
        return sortSafeSignedPlaybackCandidates(normalizePlaybackCdnCandidates(candidates), emptyMap())
    }
    // 基础URL 先排安全候选，不能让 os=mcdn 占住首位。
    val safe = candidates.filterNot(::isRiskyPlaybackCdnCandidate)
    if (safe.isEmpty()) return normalizePlaybackCdnCandidates(candidates)
    val risky = candidates.filter { it !in safe }
    return (safe + normalizePlaybackCdnCandidates(risky)).distinctBy {
        it.videoUrl to it.audioUrl
    }
}

/** 优先保留常规线路，为需要兜底的轨道补充可用地址。 */
internal fun normalizePlaybackCdnCandidates(
    candidates: List<PlaybackCdnCandidate>
): List<PlaybackCdnCandidate> {
    val needsVideoProxy = candidates.none { !isRiskyCdnUrl(it.videoUrl) || isHostPortableCdnUrl(it.videoUrl) }
    val needsAudioProxy = candidates.none {
        it.audioUrl?.let { url -> !isRiskyCdnUrl(url) || isHostPortableCdnUrl(url) } == true
    }
    val normalized = candidates.mapNotNull { candidate ->
        val video = fallbackPlaybackCdnUrl(candidate.videoUrl, needsVideoProxy)
        val audio = candidate.audioUrl?.let { fallbackPlaybackCdnUrl(it, needsAudioProxy) }
        if (video == candidate.videoUrl && audio == candidate.audioUrl) null
        else candidate.copy(videoUrl = video, audioUrl = audio)
    }
    // 高风险的原始候选保留在后面；即使插件给出了顺序，也不能让 mcdn 排在前面。
    return (normalized + candidates).distinctBy { it.videoUrl to it.audioUrl }
}

private fun fallbackPlaybackCdnUrl(url: String, needsProxy: Boolean): String = when {
    needsProxy -> biliMcdnTfProxyUrl(url) ?: url
    isRiskyCdnUrl(url) && isHostPortableCdnUrl(url) -> rewriteBilivideoHost(url, FALLBACK_CDN_HOST) ?: url
    else -> url
}

/** 整批候选都是 PCDN 时改写的目标线路。 */
private const val FALLBACK_CDN_HOST = "upos-sz-mirrorali.bilivideo.com"

data class CdnCustomRuleValidation(
    val rule: CdnCustomRule,
    val error: String? = null
)

@Serializable
data class CdnCandidateHealth(
    val host: String = "",
    val firstFrameTimeoutCount: Int = 0,
    val bufferingCount: Int = 0,
    val playbackErrorCount: Int = 0,
    val readyCount: Int = 0,
    val manualProbeLatencyMs: Long? = null,
    val manualProbeSpeedKbps: Long? = null,
    val lastProbeAtMs: Long = 0L,
    val lastUpdatedAtMs: Long = 0L,
    val healthWindowStartedAtMs: Long = 0L
)


data class CdnProbeLimit(
    val maxCandidates: Int = 5,
    val cooldownMs: Long = CDN_MANUAL_PROBE_COOLDOWN_MS
)

data class CdnProbeCandidate(
    val url: String,
    val host: String,
    val allowed: Boolean,
    val cooldownRemainingMs: Long
)


data class CdnHostDiagnostic(
    val host: String,
    val statusLabel: String,
    val latencyMs: Long?,
    val speedKbps: Long?,
    val errorCount: Int,
    val lastProbeAtMs: Long
)

internal fun selectCdnRegionForLocation(
    location: IpLocationSnapshot,
    catalog: Map<String, List<String>>,
    @Suppress("UNUSED_PARAMETER")
    fallbackRegion: () -> String = { "" }
): CdnRegionSelection {
    val available = catalog.filterValues { it.isNotEmpty() }
    val overseasHosts = available["海外"]
    val normalizedCountry = normalizeRegionName(location.country)

    if (available.isEmpty()) {
        return CdnRegionSelection(region = "", hosts = emptyList(), fallbackUsed = true)
    }

    val directCandidates = listOf(location.city, location.province, location.country)
        .flatMap { value -> listOf(value, normalizeRegionName(value)) }
        .filter { it.isNotBlank() }

    directCandidates.firstNotNullOfOrNull { candidate ->
        available[candidate]?.let { hosts ->
            return CdnRegionSelection(
                candidate,
                sortCdnRegionHostsForIsp(hosts, location.isp),
                fallbackUsed = false
            )
        }
    }

    if (normalizedCountry.isNotBlank() && normalizedCountry !in mainlandCountryNames) {
        overseasHosts?.let {
            return CdnRegionSelection(
                "海外",
                sortCdnRegionHostsForIsp(it, location.isp),
                fallbackUsed = false
            )
        }
    }

    val alias = resolveMainlandRegionAlias(location)
    if (alias != null) {
        available[alias]?.let {
            return CdnRegionSelection(
                alias,
                sortCdnRegionHostsForIsp(it, location.isp),
                fallbackUsed = false
            )
        }
    }

    return CdnRegionSelection(region = "", hosts = emptyList(), fallbackUsed = true)
}

internal fun rewriteCdnUrlCandidates(
    originalUrls: List<String>,
    preferredHosts: List<String>
): CdnRewriteResult {
    if (originalUrls.isEmpty() || preferredHosts.isEmpty()) {
        return CdnRewriteResult(urls = originalUrls.distinct(), rewrittenCount = 0)
    }

    val rewritten = buildList {
        originalUrls.forEach { original ->
            preferredHosts.forEach { host ->
                rewriteBilivideoHost(original, host)?.let { add(it) }
            }
        }
        addAll(originalUrls)
    }.distinct()

    return CdnRewriteResult(
        urls = rewritten,
        rewrittenCount = (rewritten.size - originalUrls.distinct().size).coerceAtLeast(0)
    )
}

internal fun buildPlaybackCdnCandidates(
    videoUrls: List<String>,
    audioUrls: List<String>
): List<PlaybackCdnCandidate> {
    val fallbackAudioUrl = audioUrls.firstOrNull { it.isNotBlank() }
    return videoUrls.filter { it.isNotBlank() }.mapIndexed { index, videoUrl ->
        PlaybackCdnCandidate(
            videoUrl = videoUrl,
            audioUrl = audioUrls.getOrNull(index)?.takeIf { it.isNotBlank() } ?: fallbackAudioUrl,
            source = PlaybackCdnCandidateSource.ORIGINAL
        )
    }.distinctBy { it.videoUrl to it.audioUrl }
}

internal fun rewritePlaybackCdnCandidatesForRegion(
    candidates: List<PlaybackCdnCandidate>,
    preferredHosts: List<String>
): List<PlaybackCdnCandidate> {
    if (preferredHosts.isEmpty()) return candidates
    return buildList {
        candidates.forEach { candidate ->
            preferredHosts.forEach { host ->
                val videoUrl = rewriteBilivideoHost(candidate.videoUrl, host) ?: candidate.videoUrl
                val audioUrl = candidate.audioUrl?.let { rewriteBilivideoHost(it, host) ?: it }
                if (videoUrl != candidate.videoUrl || audioUrl != candidate.audioUrl) {
                    add(candidate.copy(videoUrl = videoUrl, audioUrl = audioUrl, source = PlaybackCdnCandidateSource.REGION))
                }
            }
        }
    }.distinctBy { it.videoUrl to it.audioUrl }
}

internal fun validateCdnCustomRules(rules: List<CdnCustomRule>): List<CdnCustomRuleValidation> {
    return rules.map { rule ->
        val error = when {
            !rule.enabled -> null
            rule.pattern.isBlank() -> localizedString(R.string.w15_cdn_rule_empty_pattern, "匹配表达式不能为空")
            rule.replacement.isBlank() -> localizedString(R.string.w15_cdn_rule_empty_replace, "替换内容不能为空")
            else -> runCatching { Regex(rule.pattern) }
                .exceptionOrNull()
                ?.message
                ?.let { localizedString(R.string.w15_cdn_rule_bad_regex_fmt, "正则表达式无效：$it", it) }
        }
        CdnCustomRuleValidation(rule = rule, error = error)
    }
}

internal fun rewritePlaybackCdnCandidatesForCustomRules(
    candidates: List<PlaybackCdnCandidate>,
    rules: List<CdnCustomRule>
): List<PlaybackCdnCandidate> {
    return rewritePlaybackCdnCandidatesForCompiledCustomRules(candidates, compileCdnCustomRules(rules))
}

internal fun compileCdnCustomRules(rules: List<CdnCustomRule>): List<Pair<CdnCustomRule, Regex>> {
    return validateCdnCustomRules(rules)
        .filter { it.rule.enabled && it.error == null }
        .map { it.rule to Regex(it.rule.pattern) }
}

internal fun rewritePlaybackCdnCandidatesForCompiledCustomRules(
    candidates: List<PlaybackCdnCandidate>,
    compiledRules: List<Pair<CdnCustomRule, Regex>>
): List<PlaybackCdnCandidate> {
    if (compiledRules.isEmpty()) return emptyList()

    val allowedHosts = candidates.flatMap { listOfNotNull(hostFromCdnUrl(it.videoUrl), it.audioUrl?.let(::hostFromCdnUrl)) }
        .filter { it.isNotBlank() }
        .toSet()
    return candidates.mapNotNull { candidate ->
        val rewrittenVideo = rewriteCdnUrlByCustomRules(candidate.videoUrl, compiledRules, allowedHosts)
        val rewrittenAudio = candidate.audioUrl?.let { rewriteCdnUrlByCustomRules(it, compiledRules, allowedHosts) }
        if (rewrittenVideo == candidate.videoUrl && rewrittenAudio == candidate.audioUrl) {
            null
        } else {
            candidate.copy(
                videoUrl = rewrittenVideo,
                audioUrl = rewrittenAudio,
                source = PlaybackCdnCandidateSource.CUSTOM
            )
        }
    }.distinctBy { it.videoUrl to it.audioUrl }
}

private fun rewriteCdnUrlByCustomRules(
    originalUrl: String,
    rules: List<Pair<CdnCustomRule, Regex>>,
    allowedHosts: Set<String>
): String {
    if (isAkamaiCdnUrl(originalUrl)) return originalUrl
    rules.forEach { (rule, regex) ->
        if (!regex.containsMatchIn(originalUrl)) return@forEach
        val replaced = runCatching { regex.replaceFirst(originalUrl, rule.replacement) }.getOrNull()
            ?: return@forEach
        if (isAllowedCustomCdnUrl(replaced, allowedHosts)) return replaced
        return originalUrl
    }
    return originalUrl
}

private fun isAllowedCustomCdnUrl(url: String, allowedHosts: Set<String>): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    return !isAkamaiCdnHost(host) && uri.scheme.equals("https", ignoreCase = true) &&
        (host == "bilivideo.com" || host.endsWith(".bilivideo.com") || host in allowedHosts)
}

internal fun selectPlaybackCdnCandidatesForMode(
    customCandidates: List<PlaybackCdnCandidate>,
    regionCandidates: List<PlaybackCdnCandidate>,
    originalCandidates: List<PlaybackCdnCandidate>,
    strictCustomCdn: Boolean,
    healthByHost: Map<String, CdnCandidateHealth>
): List<PlaybackCdnCandidate> {
    val candidates = if (strictCustomCdn && customCandidates.isNotEmpty()) {
        customCandidates
    } else {
        customCandidates + regionCandidates + originalCandidates
    }
    return sortPlaybackCdnCandidatesByHealth(
        candidates = candidates.distinctBy { it.videoUrl to it.audioUrl },
        healthByHost = healthByHost
    )
}

internal fun sortPlaybackCdnCandidatesByHealth(
    candidates: List<PlaybackCdnCandidate>,
    healthByHost: Map<String, CdnCandidateHealth>
): List<PlaybackCdnCandidate> {
    return candidates.mapIndexed { index, candidate ->
        CdnPlaybackCandidateScore(
            candidate = candidate,
            index = index,
            sourcePriority = when (candidate.source) {
                PlaybackCdnCandidateSource.CUSTOM -> 3
                PlaybackCdnCandidateSource.REGION -> 2
                PlaybackCdnCandidateSource.ORIGINAL -> 1
            },
            healthScore = scoreCdnCandidate(healthByHost[hostFromCdnUrl(candidate.videoUrl)])
        )
    }.sortedWith(
        compareByDescending<CdnPlaybackCandidateScore> { it.sourcePriority }
            .thenByDescending { it.healthScore }
            .thenBy { it.index }
    ).map { it.candidate }
}

private data class CdnPlaybackCandidateScore(
    val candidate: PlaybackCdnCandidate,
    val index: Int,
    val sourcePriority: Int,
    val healthScore: Int
)

internal fun sortCdnCandidatesByHealth(
    urls: List<String>,
    healthByHost: Map<String, CdnCandidateHealth>
): List<String> {
    return urls.distinct().mapIndexed { index, url ->
        val host = hostFromCdnUrl(url)
        Triple(url, index, scoreCdnCandidate(healthByHost[host]))
    }.sortedWith(
        compareByDescending<Triple<String, Int, Int>> { it.third }
            .thenBy { it.second }
    ).map { it.first }
}

internal fun scoreCdnCandidate(health: CdnCandidateHealth?): Int {
    if (health == null) return 1_000
    val speedScore = ((health.manualProbeSpeedKbps ?: 0L) / 128L).coerceAtMost(500L).toInt()
    val latencyPenalty = ((health.manualProbeLatencyMs ?: 0L) / 20L).coerceAtMost(250L).toInt()
    val readyScore = health.readyCount.coerceAtMost(10) * 25
    val errorPenalty = health.playbackErrorCount * 220 +
        health.firstFrameTimeoutCount * 180 +
        health.bufferingCount * 55
    return 1_000 + speedScore + readyScore - latencyPenalty - errorPenalty
}

internal fun recordCdnHealthEvent(
    current: CdnCandidateHealth,
    event: CdnHealthEvent,
    nowMs: Long
): CdnCandidateHealth {
    return when (event) {
        CdnHealthEvent.PLAYBACK_READY -> current.copy(
            readyCount = current.readyCount + 1,
            lastUpdatedAtMs = nowMs
        )
        CdnHealthEvent.FIRST_FRAME_TIMEOUT -> current.copy(
            firstFrameTimeoutCount = current.firstFrameTimeoutCount + 1,
            lastUpdatedAtMs = nowMs
        )
        CdnHealthEvent.AUDIO_TRACK_MISSING,
        CdnHealthEvent.PLAYER_ERROR -> current.copy(
            playbackErrorCount = current.playbackErrorCount + 1,
            lastUpdatedAtMs = nowMs
        )
        CdnHealthEvent.BUFFERING -> current.copy(
            bufferingCount = current.bufferingCount + 1,
            lastUpdatedAtMs = nowMs
        )
    }
}

internal fun recordCdnProbeResult(
    current: CdnCandidateHealth,
    latencyMs: Long?,
    speedKbps: Long?,
    success: Boolean,
    nowMs: Long
): CdnCandidateHealth {
    val base = current.copy(
        manualProbeLatencyMs = latencyMs,
        manualProbeSpeedKbps = speedKbps,
        lastProbeAtMs = nowMs,
        lastUpdatedAtMs = nowMs
    )
    return if (success) {
        base.copy(readyCount = base.readyCount + 1)
    } else {
        base.copy(playbackErrorCount = base.playbackErrorCount + 1)
    }
}

internal fun resolveCdnProbeCandidates(
    urls: List<String>,
    healthByHost: Map<String, CdnCandidateHealth>,
    nowMs: Long,
    limit: CdnProbeLimit = CdnProbeLimit()
): List<CdnProbeCandidate> {
    return urls.distinctBy(::hostFromCdnUrl)
        .filter { hostFromCdnUrl(it).isNotBlank() }
        .take(limit.maxCandidates)
        .map { url ->
            val host = hostFromCdnUrl(url)
            val elapsed = nowMs - (healthByHost[host]?.lastProbeAtMs ?: 0L)
            val cooldownRemaining = (limit.cooldownMs - elapsed).coerceAtLeast(0L)
            CdnProbeCandidate(
                url = url,
                host = host,
                allowed = cooldownRemaining == 0L,
                cooldownRemainingMs = cooldownRemaining
            )
        }
}

internal fun buildCdnLineDiagnostics(
    urls: List<String>,
    healthByHost: Map<String, CdnCandidateHealth>,
    sources: List<PlaybackCdnCandidateSource> = emptyList()
): List<CdnLineDiagnostic> {
    return urls.distinct().mapIndexed { index, url ->
        val host = hostFromCdnUrl(url)
        val health = healthByHost[host]
        val errorCount = (health?.playbackErrorCount ?: 0) + (health?.firstFrameTimeoutCount ?: 0)
        CdnLineDiagnostic(
            index = index,
            host = host.ifBlank { localizedString(R.string.w15_cdn_unknown_route, "未知线路") },
            displayName = resolvePlaybackCdnDisplayName(host, index),
            statusLabel = resolveCdnHealthStatusLabel(health),
            latencyMs = health?.manualProbeLatencyMs,
            speedKbps = health?.manualProbeSpeedKbps,
            errorCount = errorCount,
            bufferingCount = health?.bufferingCount ?: 0,
            lastProbeAtMs = health?.lastProbeAtMs ?: 0L,
            score = scoreCdnCandidate(health),
            sourceLabel = sources.getOrNull(index)?.let(::cdnCandidateSourceLabel)
        )
    }
}

/** User-facing CDN names aligned with PiliPlus' playback CDN selector. */
internal fun resolvePlaybackCdnDisplayName(host: String, index: Int): String {
    val normalizedHost = host.lowercase()
    return resolvePiliplusCdnDisplayNames()[normalizedHost]
        ?: when {
            normalizedHost.contains("mcdn") -> "mcdn（Bilibili）"
            normalizedHost.contains("bcache") -> "bcache（Bilibili）"
            index == 0 -> localizedString(R.string.w15_cdn_pol_base, "基础URL")
            else -> localizedString(R.string.w15_cdn_pol_backup, "备用URL")
        }
}

private fun resolvePiliplusCdnDisplayNames(): Map<String, String> = mapOf(
    "upos-sz-mirrorali.bilivideo.com" to localizedString(R.string.w15_cdn_pol_ali, "ali（阿里云）"),
    "upos-sz-mirroralib.bilivideo.com" to localizedString(R.string.w15_cdn_pol_alib, "alib（阿里云）"),
    "upos-sz-mirroralio1.bilivideo.com" to localizedString(R.string.w15_cdn_pol_alio1, "alio1（阿里云）"),
    "upos-sz-mirrorcos.bilivideo.com" to localizedString(R.string.w15_cdn_pol_cos, "cos（腾讯云）"),
    "upos-sz-mirrorcosb.bilivideo.com" to localizedString(R.string.w15_cdn_pol_cosb, "cosb（腾讯云，VOD加速类型）"),
    "upos-sz-mirrorcoso1.bilivideo.com" to localizedString(R.string.w15_cdn_pol_coso1, "coso1（腾讯云）"),
    "upos-sz-mirrorhw.bilivideo.com" to localizedString(R.string.w15_cdn_pol_hw, "hw（华为云，融合CDN）"),
    "upos-sz-mirrorhwb.bilivideo.com" to localizedString(R.string.w15_cdn_pol_hwb, "hwb（华为云，融合CDN）"),
    "upos-sz-mirrorhwo1.bilivideo.com" to localizedString(R.string.w15_cdn_pol_hwo1, "hwo1（华为云，融合CDN）"),
    "upos-sz-mirror08c.bilivideo.com" to localizedString(R.string.w15_cdn_pol_08c, "08c（华为云，融合CDN）"),
    "upos-sz-mirror08h.bilivideo.com" to localizedString(R.string.w15_cdn_pol_08h, "08h（华为云，融合CDN）"),
    "upos-sz-mirror08ct.bilivideo.com" to localizedString(R.string.w15_cdn_pol_08ct, "08ct（华为云，融合CDN）"),
    "upos-tf-all-hw.bilivideo.com" to localizedString(R.string.w15_cdn_pol_tfhw, "tf_hw（华为云）"),
    "upos-tf-all-tx.bilivideo.com" to localizedString(R.string.w15_cdn_pol_tftx, "tf_tx（腾讯云）"),
    "upos-hz-mirrorakam.akamaized.net" to localizedString(R.string.w15_cdn_pol_akamai_short, "akamai（Akamai海外）"),
    "upos-sz-mirroraliov.bilivideo.com" to localizedString(R.string.w15_cdn_pol_aliov, "aliov（阿里云海外）"),
    "upos-sz-mirrorcosov.bilivideo.com" to localizedString(R.string.w15_cdn_pol_cosov, "cosov（腾讯云海外）"),
    "upos-sz-mirrorhwov.bilivideo.com" to localizedString(R.string.w15_cdn_pol_hwov, "hwov（华为云海外）"),
    "cn-hk-eq-bcache-01.bilivideo.com" to localizedString(R.string.w15_cdn_pol_hk, "hk_bcache（Bilibili海外）")
)

internal fun cdnCandidateSourceLabel(source: PlaybackCdnCandidateSource): String = when (source) {
    PlaybackCdnCandidateSource.CUSTOM -> localizedString(R.string.w15_custom, "自定义")
    PlaybackCdnCandidateSource.REGION -> localizedString(R.string.w15_cdn_src_region, "属地优选")
    PlaybackCdnCandidateSource.ORIGINAL -> localizedString(R.string.w15_cdn_src_origin, "原始")
}

internal fun buildCdnHostDiagnostics(
    hosts: List<String>,
    healthByHost: Map<String, CdnCandidateHealth>
): List<CdnHostDiagnostic> {
    return hosts.distinct().map { host ->
        val health = healthByHost[host]
        CdnHostDiagnostic(
            host = host,
            statusLabel = resolveCdnHealthStatusLabel(health),
            latencyMs = health?.manualProbeLatencyMs,
            speedKbps = health?.manualProbeSpeedKbps,
            errorCount = (health?.playbackErrorCount ?: 0) + (health?.firstFrameTimeoutCount ?: 0),
            lastProbeAtMs = health?.lastProbeAtMs ?: 0L
        )
    }
}

internal fun resolveCdnHealthStatusLabel(health: CdnCandidateHealth?): String {
    if (health == null || health.lastUpdatedAtMs <= 0L) return localizedString(R.string.w15_cdn_unprobed, "未检测")
    val errors = health.playbackErrorCount + health.firstFrameTimeoutCount
    return when {
        errors >= 2 -> localizedString(R.string.w15_cdn_health_unstable, "不稳定")
        health.bufferingCount >= 3 -> localizedString(R.string.w15_cdn_health_buffering, "易缓冲")
        health.manualProbeSpeedKbps != null && health.manualProbeSpeedKbps >= 2_048L -> localizedString(R.string.w15_cdn_health_fast, "速度较好")
        health.manualProbeLatencyMs != null && health.manualProbeLatencyMs <= 250L -> localizedString(R.string.w15_cdn_health_low_lat, "延迟较低")
        health.readyCount > 0 -> localizedString(R.string.w15_cdn_health_ok, "可用")
        else -> localizedString(R.string.w15_cdn_health_probed, "已检测")
    }
}

internal fun shouldRefreshCdnIpLocation(
    enabled: Boolean,
    nowMs: Long,
    lastRefreshMs: Long,
    ttlMs: Long = CDN_REGION_LOCATION_TTL_MS,
    hasSelection: Boolean
): Boolean {
    if (!enabled) return false
    if (!hasSelection) return true
    if (lastRefreshMs <= 0L) return true
    return nowMs - lastRefreshMs >= ttlMs
}

internal fun resolveCdnRegionHosts(
    region: String,
    cachedHosts: List<String>,
    catalog: Map<String, List<String>>,
    isp: String = ""
): List<String> {
    val catalogHosts = catalog[region].orEmpty()
    if (cachedHosts.isEmpty()) return sortCdnRegionHostsForIsp(catalogHosts, isp)
    if (catalogHosts.isEmpty()) return sortCdnRegionHostsForIsp(cachedHosts.distinct(), isp)
    return if (cachedHosts.all { it in catalogHosts }) {
        sortCdnRegionHostsForIsp(cachedHosts.distinct(), isp)
    } else {
        sortCdnRegionHostsForIsp(catalogHosts, isp)
    }
}

internal fun hasUsableCdnRegionSelection(
    region: String,
    cachedHosts: List<String>,
    catalog: Map<String, List<String>>
): Boolean {
    if (region.isBlank() || cachedHosts.isEmpty()) return false
    val catalogHosts = catalog[region].orEmpty()
    if (catalogHosts.isEmpty()) return true
    return cachedHosts.all { it in catalogHosts }
}

internal const val CDN_REGION_LOCATION_TTL_MS: Long = 24L * 60L * 60L * 1000L
internal const val CDN_MANUAL_PROBE_COOLDOWN_MS: Long = 10L * 60L * 1000L

internal fun sortCdnRegionHostsForIsp(
    hosts: List<String>,
    isp: String
): List<String> {
    val carrier = resolveCarrierKey(isp)
    if (carrier == null) return hosts.distinct()
    return hosts.distinct().sortedWith(
        compareByDescending<String> { host -> scoreHostForCarrier(host, carrier) }
    )
}

internal fun maskIpAddressForLog(addr: String): String {
    val trimmed = addr.trim()
    if (trimmed.isBlank()) return ""
    val ipv4Parts = trimmed.split(".")
    if (ipv4Parts.size == 4 && ipv4Parts.all { it.isNotBlank() }) {
        return "${ipv4Parts[0]}.${ipv4Parts[1]}.*.*"
    }
    val ipv6Parts = trimmed.split(":")
    if (ipv6Parts.size > 2) {
        return ipv6Parts.take(2).joinToString(":") + ":*"
    }
    return "***"
}

private val mainlandCountryNames = setOf(
    "中国",
    "中国大陆",
    "中华人民共和国"
)

private val provinceRegionAliases = mapOf(
    "上海" to "上海",
    "北京" to "北京",
    "天津" to "天津",
    "重庆" to "成都",
    "广东" to "广州",
    "四川" to "成都",
    "陕西" to "西安",
    "湖北" to "武汉",
    "江苏" to "南京",
    "黑龙江" to "哈市",
    "内蒙古" to "呼市",
    "香港" to "香港",
    "澳门" to "澳门"
)

private val cityRegionAliases = mapOf(
    "重庆" to "成都",
    "广州" to "广州",
    "深圳" to "深圳",
    "成都" to "成都",
    "西安" to "西安",
    "武汉" to "武汉",
    "南京" to "南京",
    "哈尔滨" to "哈市",
    "呼和浩特" to "呼市",
    "香港" to "香港",
    "澳门" to "澳门"
)

private fun resolveCarrierKey(isp: String): String? {
    val normalized = isp.trim().lowercase()
    return when {
        normalized.contains("电信") || normalized.contains("chinanet") ||
            normalized.contains("telecom") -> "ct"
        normalized.contains("移动") || normalized.contains("cmcc") ||
            normalized.contains("mobile") -> "cm"
        normalized.contains("联通") || normalized.contains("unicom") -> "cu"
        normalized.contains("广电") || normalized.contains("broadcast") -> "gd"
        else -> null
    }
}

private fun scoreHostForCarrier(host: String, carrier: String): Int {
    val normalized = host.lowercase()
    return when {
        normalized.contains("-$carrier-") -> 3
        normalized.contains("-$carrier.") -> 3
        normalized.contains("$carrier-") -> 2
        normalized.contains(carrier) -> 1
        else -> 0
    }
}

private fun resolveMainlandRegionAlias(location: IpLocationSnapshot): String? {
    val city = normalizeRegionName(location.city)
    cityRegionAliases[city]?.let { return it }

    val province = normalizeRegionName(location.province)
    return provinceRegionAliases[province]
}

private fun normalizeRegionName(value: String): String {
    return value.trim()
        .removeSuffix("特别行政区")
        .removeSuffix("壮族自治区")
        .removeSuffix("回族自治区")
        .removeSuffix("维吾尔自治区")
        .removeSuffix("自治区")
        .removeSuffix("省")
        .removeSuffix("市")
}

internal fun rewriteBilivideoHost(url: String, newHost: String): String? {
    if (isBiliMcdnTfResource(url)) return null
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    val originalHost = uri.host ?: return null
    if (newHost.isBlank() || isAkamaiCdnHost(originalHost) || isAkamaiCdnHost(newHost.substringBefore(':'))) return null
    // 普通 CDN 按路径判断是否支持改写，Akamai 始终使用已下发的完整地址。
    // 不按域名白名单判断，否则 mountaintoys.cn / qrstuvwxyzab.com 这类 PCDN
    // 和裸 IP 会被挡掉，设置里的线路就失效了。
    val path = uri.rawPath.orEmpty()
    if (!path.contains("/upgcxcode/") && !path.contains("/v1/resource")) return null

    val hostChanged = !originalHost.equals(newHost, ignoreCase = true)
    val standardPort = uri.port == -1 || uri.port == 80 || uri.port == 443
    if (!hostChanged && standardPort) return null

    val scheme = uri.scheme ?: return null
    val userInfo = uri.rawUserInfo?.let { "$it@" }.orEmpty()
    val query = uri.rawQuery?.let { "?$it" }.orEmpty()
    val fragment = uri.rawFragment?.let { "#$it" }.orEmpty()
    // 换到常规线路时不能沿用 PCDN 的 8082/4483，否则只是换域名继续超时。
    return "$scheme://$userInfo$newHost$path$query$fragment"
}

internal fun hostFromCdnUrl(url: String): String {
    return runCatching { URI(url).host.orEmpty().lowercase() }.getOrDefault("")
}
