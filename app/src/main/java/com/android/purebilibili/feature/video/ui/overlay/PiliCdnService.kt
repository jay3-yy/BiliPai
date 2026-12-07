package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.data.model.response.biliMcdnTfProxyUrl
import com.android.purebilibili.data.model.response.isAkamaiCdnHost
import com.android.purebilibili.data.model.response.isBiliMcdnTfResource
import com.android.purebilibili.feature.plugin.isAkamaiCdnUrl
import java.net.URI
import java.net.URLDecoder

/** PiliPlus CDNService order, labels and host policies, not aliases for current candidates. */
enum class PiliCdnService(
    val label: String,
    val host: String? = null,
    @androidx.annotation.StringRes val labelRes: Int,
) {
    AUTO("自动优选", labelRes = com.android.purebilibili.R.string.w9v_cdn_auto_best),
    BASE("基础URL（不推荐）", labelRes = com.android.purebilibili.R.string.w9v_cdn_base_url),
    BACKUP("备用URL", labelRes = com.android.purebilibili.R.string.w9v_cdn_backup_url),
    ALI("ali（阿里云）", "upos-sz-mirrorali.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_ali),
    ALIB("alib（阿里云）", "upos-sz-mirroralib.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_alib),
    ALIO1("alio1（阿里云）", "upos-sz-mirroralio1.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_alio1),
    COS("cos（腾讯云）", "upos-sz-mirrorcos.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_cos),
    COSB("cosb（腾讯云，VOD加速类型）", "upos-sz-mirrorcosb.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_cosb),
    COSO1("coso1（腾讯云）", "upos-sz-mirrorcoso1.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_coso1),
    HW("hw（华为云，融合CDN）", "upos-sz-mirrorhw.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_hw),
    HWB("hwb（华为云，融合CDN）", "upos-sz-mirrorhwb.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_hwb),
    HWO1("hwo1（华为云，融合CDN）", "upos-sz-mirrorhwo1.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_hwo1),
    HW_08C("08c（华为云，融合CDN）", "upos-sz-mirror08c.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_08c),
    HW_08H("08h（华为云，融合CDN）", "upos-sz-mirror08h.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_08h),
    HW_08CT("08ct（华为云，融合CDN）", "upos-sz-mirror08ct.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_08ct),
    TF_HW("tf_hw（华为云）", "upos-tf-all-hw.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_tf_hw),
    TF_TX("tf_tx（腾讯云）", "upos-tf-all-tx.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_tf_tx),
    AKAMAI("Akamai 海外（原始地址）", "upos-hz-mirrorakam.akamaized.net", com.android.purebilibili.R.string.w9v_cdn_akamai),
    ALIOV("aliov（阿里云海外）", "upos-sz-mirroraliov.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_aliov),
    COSOV("cosov（腾讯云海外）", "upos-sz-mirrorcosov.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_cosov),
    HWOV("hwov（华为云海外）", "upos-sz-mirrorhwov.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_hwov),
    HK_BCACHE("hk_bcache（Bilibili海外）", "cn-hk-eq-bcache-01.bilivideo.com", com.android.purebilibili.R.string.w9v_cdn_hk_bcache);
}

@androidx.compose.runtime.Composable
internal fun PiliCdnService.localizedLabel(): String = androidx.compose.ui.res.stringResource(labelRes)

private val mirrorPattern = Regex("^https?://(?:upos-\\w+-(?!302)\\w+|(?:upos|proxy)-tf-[^/]+)\\.bilivideo\\.(?:com|net)/upgcxcode")

/** Keeps signed path/query bytes intact while replacing only the authority's host. */
private fun replaceCdnHost(url: String, host: String, forceHttps: Boolean = false): String {
    val uri = URI(url)
    val prefixEnd = url.indexOf("://") + 3
    val authorityEnd = prefixEnd + uri.rawAuthority.length
    val result = url.replaceRange(prefixEnd, authorityEnd, host)
    return if (forceHttps) "https" + result.substring(result.indexOf(':')) else result
}

internal fun selectPiliCdnUrl(urls: List<String>, service: PiliCdnService): String {
    val candidates = urls.filter { it.isNotBlank() }
    require(candidates.isNotEmpty()) { "当前媒体没有可用播放地址" }
    if (service == PiliCdnService.AKAMAI) {
        return candidates.firstOrNull(::isAkamaiCdnUrl)
            ?: selectPiliCdnUrl(candidates, PiliCdnService.AUTO)
    }
    if (service == PiliCdnService.BASE) {
        return candidates.firstOrNull {
            !com.android.purebilibili.feature.plugin.isRiskyCdnUrl(it)
        } ?: candidates.first()
    }
    if (service == PiliCdnService.BACKUP || service == PiliCdnService.AUTO) {
        val normalized = com.android.purebilibili.feature.plugin
            .normalizePlaybackCdnCandidates(
                candidates.map { url ->
                    com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate(
                        videoUrl = url,
                        audioUrl = null,
                        source = com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource.ORIGINAL,
                    )
                }
            )
            .map { it.videoUrl }
        return candidates.firstOrNull {
            !com.android.purebilibili.feature.plugin.isRiskyCdnUrl(it)
        } ?: normalized.firstOrNull {
            !com.android.purebilibili.feature.plugin.isRiskyCdnUrl(it)
        } ?: normalized.first()
    }
    var mcdnTf: String? = null
    var mcdnUpgcxcode: String? = null
    for (url in candidates) {
        if (isAkamaiCdnUrl(url)) continue
        val uri = URI(url)
        val query = uri.rawQuery.orEmpty().split('&').associate {
            val pair = it.split('=', limit = 2)
            pair[0] to URLDecoder.decode(pair.getOrElse(1) { "" }, "UTF-8")
        }
        if (mirrorPattern.containsMatchIn(url)) {
            if (query["os"] == "mcdn") mcdnUpgcxcode = url
            else return if (service == PiliCdnService.BACKUP) url else replaceCdnHost(url, requireNotNull(service.host))
        }
        if (isBiliMcdnTfResource(url)) { mcdnTf = url; continue }
        if (url.contains("/upgcxcode/") &&
            com.android.purebilibili.feature.plugin.isHostPortableCdnUrl(url)
        ) {
            mcdnUpgcxcode = url
            continue
        }
        if (uri.host?.endsWith("szbdyd.com") == true) {
            val upstreamHost = query["xy_usource"]?.takeUnless { isAkamaiCdnHost(it.substringBefore(':')) }
            return replaceCdnHost(url, upstreamHost ?: requireNotNull(service.host), true)
        }
    }
    return mcdnUpgcxcode?.let { replaceCdnHost(it, service.host ?: requireNotNull(PiliCdnService.ALI.host)) }
        ?: mcdnTf?.let(::biliMcdnTfProxyUrl)
        ?: candidates.last()
}
