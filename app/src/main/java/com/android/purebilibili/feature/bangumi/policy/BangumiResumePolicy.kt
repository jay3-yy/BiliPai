package com.android.purebilibili.feature.bangumi

import com.android.purebilibili.data.model.response.BangumiEpisode
import com.android.purebilibili.data.model.response.BangumiDetail

internal const val BANGUMI_HEARTBEAT_INTERVAL_MS = 15_000L

internal data class BangumiResumeTarget(
    val epId: Long,
    val resumePositionMs: Long
)

internal fun bangumiAllEpisodes(detail: BangumiDetail): List<BangumiEpisode> =
    detail.episodes.orEmpty() + detail.section.orEmpty().flatMap { it.episodes.orEmpty() }

/** 详情页优先使用入口集，其次本地最近观看集，再其次服务端观看记录，最后才定位到首集。 */
internal fun resolveBangumiCurrentEpisodeId(
    detail: BangumiDetail,
    routeEpisodeId: Long,
    localLastEpisodeId: Long = 0L,
): Long {
    val episodes = bangumiAllEpisodes(detail)
    if (routeEpisodeId > 0L && episodes.any { it.id == routeEpisodeId }) {
        return routeEpisodeId
    }
    if (localLastEpisodeId > 0L && episodes.any { it.id == localLastEpisodeId }) {
        return localLastEpisodeId
    }
    val lastEpisodeId = detail.userStatus?.progress?.lastEpId ?: 0L
    if (lastEpisodeId > 0L && episodes.any { it.id == lastEpisodeId }) {
        return lastEpisodeId
    }
    return detail.episodes.orEmpty().firstOrNull()?.id
        ?: episodes.firstOrNull()?.id
        ?: 0L
}

/** 上下集与连续播放只在当前分区中进行。 */
internal fun resolveBangumiPlaybackEpisodes(detail: BangumiDetail, episodeId: Long): List<BangumiEpisode> {
    val main = detail.episodes.orEmpty()
    if (main.any { it.id == episodeId }) return main
    return detail.section.orEmpty().firstOrNull { section ->
        section.episodes.orEmpty().any { it.id == episodeId }
    }?.episodes.orEmpty()
}

internal fun resolveBangumiAutoResumeTarget(
    detail: BangumiDetail,
    routeEpId: Long,
    autoResumeEnabled: Boolean,
    localLastEpisodeId: Long = 0L,
): BangumiResumeTarget? {
    if (!autoResumeEnabled || routeEpId > 0L) return null

    val episodes = bangumiAllEpisodes(detail)
    val serverProgress = detail.userStatus?.progress
    if (localLastEpisodeId > 0L && (episodes.isEmpty() || episodes.any { it.id == localLastEpisodeId })) {
        val serverPos = if (serverProgress?.lastEpId == localLastEpisodeId) {
            resolveBangumiResumePositionMs(serverProgress.lastTime)
        } else {
            0L
        }
        return BangumiResumeTarget(
            epId = localLastEpisodeId,
            resumePositionMs = serverPos,
        )
    }

    val progress = serverProgress ?: return null
    val lastEpId = progress.lastEpId.takeIf { it > 0L } ?: return null
    if (episodes.isNotEmpty() && episodes.none { it.id == lastEpId }) return null

    return BangumiResumeTarget(
        epId = lastEpId,
        resumePositionMs = resolveBangumiResumePositionMs(progress.lastTime)
    )
}

/** 按指定分集、观看记录、首集正片或附加分区首集选择，课程可优先按 aid 匹配。 */
internal fun resolveBangumiInitialEpisode(
    detail: BangumiDetail,
    preferredAid: Long,
    routeEpId: Long,
    autoResumeEnabled: Boolean,
    localLastEpisodeId: Long = 0L,
): BangumiResumeTarget? {
    val episodes = bangumiAllEpisodes(detail)
    if (episodes.isEmpty()) return null
    fun targetForEpisode(epId: Long): BangumiResumeTarget {
        val progress = detail.userStatus?.progress
        val position = if (autoResumeEnabled && progress?.lastEpId == epId) {
            resolveBangumiResumePositionMs(progress.lastTime)
        } else 0L
        return BangumiResumeTarget(epId, position)
    }
    preferredAid.takeIf { it > 0L }
        ?.let { aid -> episodes.firstOrNull { it.aid == aid }?.let { return targetForEpisode(it.id) } }
    routeEpId.takeIf { it > 0L }
        ?.let { epId -> episodes.firstOrNull { it.id == epId }?.let { return targetForEpisode(it.id) } }
    return resolveBangumiAutoResumeTarget(
        detail = detail,
        routeEpId = routeEpId,
        autoResumeEnabled = autoResumeEnabled,
        localLastEpisodeId = localLastEpisodeId,
    ) ?: episodes.firstOrNull()?.let { BangumiResumeTarget(it.id, 0L) }
}

internal fun resolveBangumiResumePositionMs(lastTimeSec: Long): Long {
    return lastTimeSec.coerceAtLeast(0L) * 1000L
}

internal fun resolveBangumiPlaybackStartPositionMs(
    routeResumePositionMs: Long,
    savedEpisodePositionMs: Long,
    serverResumePositionMs: Long = 0L,
): Long {
    return routeResumePositionMs.takeIf { it > 0L }
        ?: savedEpisodePositionMs.takeIf { it > 0L }
        ?: serverResumePositionMs.coerceAtLeast(0L)
}

internal fun shouldSendBangumiPlaybackHeartbeat(
    isPlaying: Boolean,
    bvid: String,
    cid: Long,
    currentPositionMs: Long,
    epid: Long = 0L,
    sid: Long = 0L
): Boolean {
    // 部分番剧集没有 bvid；只要 epid+sid 齐全即可上报观看历史（对齐 PiliPlus 的 epid/sid 心跳）
    return isPlaying &&
        (bvid.isNotBlank() || (epid > 0L && sid > 0L)) &&
        cid > 0L &&
        currentPositionMs >= 0L
}
