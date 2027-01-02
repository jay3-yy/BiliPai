package com.android.purebilibili.feature.bangumi

import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.core.util.BilibiliNavigationTargetParser
import com.android.purebilibili.core.util.IdUtils
import com.android.purebilibili.data.model.response.BangumiDetail
import com.android.purebilibili.data.model.response.BangumiEpisode
import com.android.purebilibili.navigation3.BiliPaiNavKey

internal const val BANGUMI_HEARTBEAT_INTERVAL_MS = 15_000L

internal data class BangumiResumeTarget(
    val epId: Long,
    val resumePositionMs: Long
)

internal fun bangumiAllEpisodes(detail: BangumiDetail): List<BangumiEpisode> =
    detail.episodes.orEmpty() + detail.section.orEmpty().flatMap { it.episodes.orEmpty() }

internal fun BangumiEpisode.matchesEpisodeId(targetEpId: Long): Boolean {
    if (targetEpId <= 0L) return false
    return resolvedEpId == targetEpId || id == targetEpId
}

/**
 * 统一解析番剧正片/分幕（section）条目的跳转目标（参考 PiliPlus PGC section 分流）：
 * 1. 若条目 link 明确指向普通视频（/video/BV...），或 cid <= 0 且具备 bvid/aid（如晚会/活动切片），
 *    直接跳转到普通视频页 VideoDetail，避免请求 PGC playurl 报 -404；
 * 2. 若条目 link 指向具体 epId 或另一季 seasonId，优先采用链接目标，防止 section 条目 id 与真实 ep_id 错配串台；
 * 3. 收敛课程判断为显式 from == "pugv" 或课程季，避免 playable/episode_can_view 误触发 PUGV 接口与 preferredAid 串台。
 */
internal fun resolveBangumiEpisodeNavKey(
    seasonId: Long,
    episode: BangumiEpisode,
    isCourseSeason: Boolean = false,
): BiliPaiNavKey {
    val isCourse = isCourseSeason || episode.from.equals("pugv", ignoreCase = true)
    val fallbackBvid = episode.bvid.trim().ifBlank {
        episode.aid.takeIf { it > 0L }?.let(IdUtils::av2bv).orEmpty()
    }
    if (!isCourse && episode.link.isNotBlank()) {
        when (val parsed = BilibiliNavigationTargetParser.parse(episode.link)) {
            is BilibiliNavigationTarget.Video -> {
                val targetCid = parsed.cid.takeIf { it > 0L } ?: episode.cid.coerceAtLeast(0L)
                return BiliPaiNavKey.VideoDetail(
                    bvid = parsed.videoId,
                    cid = targetCid,
                    coverUrl = episode.cover,
                )
            }
            is BilibiliNavigationTarget.BangumiEpisode -> {
                return BiliPaiNavKey.BangumiPlayer(
                    seasonId = seasonId,
                    epId = parsed.epId,
                    preferredAid = episode.aid,
                    isCourse = false,
                )
            }
            is BilibiliNavigationTarget.BangumiSeason -> {
                return BiliPaiNavKey.BangumiDetail(
                    seasonId = parsed.seasonId,
                    mediaId = parsed.mediaId,
                )
            }
            else -> Unit
        }
    }
    // 对齐 PiliPlus section.dart：无有效 cid 的分幕关联稿件直接走普通视频页。
    if (!isCourse && episode.cid <= 0L && fallbackBvid.isNotBlank()) {
        return BiliPaiNavKey.VideoDetail(
            bvid = fallbackBvid,
            cid = 0L,
            coverUrl = episode.cover,
        )
    }
    val targetEpId = episode.resolvedEpId
    if (!isCourse && targetEpId <= 0L && fallbackBvid.isNotBlank()) {
        return BiliPaiNavKey.VideoDetail(
            bvid = fallbackBvid,
            cid = episode.cid.coerceAtLeast(0L),
            coverUrl = episode.cover,
        )
    }
    return BiliPaiNavKey.BangumiPlayer(
        seasonId = seasonId,
        epId = targetEpId,
        preferredAid = episode.aid,
        isCourse = isCourse,
    )
}

/** 详情页优先使用入口集，其次本地最近观看集，再其次服务端观看记录，最后才定位到首集。 */
internal fun resolveBangumiCurrentEpisodeId(
    detail: BangumiDetail,
    routeEpisodeId: Long,
    localLastEpisodeId: Long = 0L,
): Long {
    val episodes = bangumiAllEpisodes(detail)
    if (routeEpisodeId > 0L) {
        episodes.firstOrNull { it.matchesEpisodeId(routeEpisodeId) }?.let { return it.resolvedEpId }
    }
    if (localLastEpisodeId > 0L) {
        episodes.firstOrNull { it.matchesEpisodeId(localLastEpisodeId) }?.let { return it.resolvedEpId }
    }
    val lastEpisodeId = detail.userStatus?.progress?.lastEpId ?: 0L
    if (lastEpisodeId > 0L) {
        episodes.firstOrNull { it.matchesEpisodeId(lastEpisodeId) }?.let { return it.resolvedEpId }
    }
    return detail.episodes.orEmpty().firstOrNull()?.resolvedEpId
        ?: episodes.firstOrNull()?.resolvedEpId
        ?: 0L
}

/** 上下集与连续播放只在当前分区中进行。 */
internal fun resolveBangumiPlaybackEpisodes(detail: BangumiDetail, episodeId: Long): List<BangumiEpisode> {
    val main = detail.episodes.orEmpty()
    if (main.any { it.matchesEpisodeId(episodeId) }) return main
    return detail.section.orEmpty().firstOrNull { section ->
        section.episodes.orEmpty().any { it.matchesEpisodeId(episodeId) }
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
    if (localLastEpisodeId > 0L && (episodes.isEmpty() || episodes.any { it.matchesEpisodeId(localLastEpisodeId) })) {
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
    if (episodes.isNotEmpty() && episodes.none { it.matchesEpisodeId(lastEpId) }) return null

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
        ?.let { aid -> episodes.firstOrNull { it.aid == aid }?.let { return targetForEpisode(it.resolvedEpId) } }
    routeEpId.takeIf { it > 0L }
        ?.let { epId -> episodes.firstOrNull { it.matchesEpisodeId(epId) }?.let { return targetForEpisode(it.resolvedEpId) } }
    return resolveBangumiAutoResumeTarget(
        detail = detail,
        routeEpId = routeEpId,
        autoResumeEnabled = autoResumeEnabled,
        localLastEpisodeId = localLastEpisodeId,
    ) ?: episodes.firstOrNull()?.let { BangumiResumeTarget(it.resolvedEpId, 0L) }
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
