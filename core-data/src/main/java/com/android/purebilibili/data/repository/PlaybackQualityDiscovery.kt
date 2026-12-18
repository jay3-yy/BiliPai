package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.response.DashVideo
import com.android.purebilibili.data.model.response.PlayUrlData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

private val HDR_OR_DV_QUALITY_IDS = setOf(125, 126, 129)

/** Actual URLs, rather than advertised tiers or cached account flags, define availability. */
fun PlayUrlData.playableVideoQualityIds(): List<Int> = dash?.video.orEmpty()
    .filter { it.id > 0 && it.getValidUrl().isNotBlank() }
    .map { it.id }
    .distinct()
    .sortedDescending()

fun PlayUrlData.advertisedVideoQualityIds(): List<Int> =
    (supportFormats.orEmpty().map { it.quality } + acceptQuality)
        .filter { it > 0 }
        .distinct()
        .sortedDescending()

fun PlayUrlData.vipVideoQualityIds(): Set<Int> = supportFormats.orEmpty()
    .filter { it.needVip == true }
    .mapTo(mutableSetOf()) { it.quality }

fun missingPlaybackQualityBelowHighest(data: PlayUrlData): Int? {
    val available = data.playableVideoQualityIds().toSet()
    val highest = available.maxOrNull() ?: return null
    return data.supportFormats.orEmpty()
        .map { it.quality }
        .filter { it > 0 && it < highest && it !in available }
        .maxOrNull()
}

/**
 * 仅在起播目标画质本身可能依赖补查档位时才阻塞首帧：
 * 1. 首次响应只含 HDR/杜比视界轨（无任意 SDR 轨）时需同步补查，避免不支持 HDR 或 SDR 快起路径缺轨；
 * 2. 用户显式偏好某个较低画质，且该档位未在首次响应中返回、同时不高于缺失档位时需同步补查；
 * 其余情况（首选画质已可直接播放）立即放行起播，后台异步补全画质目录。
 */
fun shouldBlockForQualitySupplement(
    initial: PlayUrlData,
    targetQuality: Int?,
): Boolean {
    val missing = missingPlaybackQualityBelowHighest(initial) ?: return false
    val available = initial.playableVideoQualityIds()
    if (available.isEmpty()) return false
    if (available.all { it in HDR_OR_DV_QUALITY_IDS }) return true
    if (targetQuality == null || targetQuality <= 0) return false
    if (targetQuality in available) return false
    return targetQuality <= missing
}

fun mergeSupplementedDashVideos(
    existing: List<DashVideo>,
    supplemented: List<DashVideo>,
): List<DashVideo> = (existing + supplemented)
    .filter { it.id > 0 && it.getValidUrl().isNotBlank() }
    .distinctBy { Triple(it.id, it.codecid, it.codecs) }
    .sortedByDescending { it.id }

/**
 * 补查最高可用画质之下缺失的一档，限时完成；超时保留首次可播放结果。
 * 保留首次响应的音频、语言、进度与目录信息。
 * Deduplicate by quality AND codec so AVC/HEVC/AV1 variants remain selectable.
 */
suspend fun supplementPlaybackQualities(
    initial: PlayUrlData,
    timeoutMs: Long = 1_500L,
    fetch: suspend (quality: Int) -> PlayUrlData?
): PlayUrlData {
    val quality = missingPlaybackQualityBelowHighest(initial) ?: return initial
    val supplement = try {
        withTimeoutOrNull(timeoutMs) { fetch(quality) }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        return initial
    } ?: return initial
    val dash = initial.dash ?: return initial
    val videos = mergeSupplementedDashVideos(dash.video, supplement.dash?.video.orEmpty())
    return initial.copy(dash = dash.copy(video = videos))
}
