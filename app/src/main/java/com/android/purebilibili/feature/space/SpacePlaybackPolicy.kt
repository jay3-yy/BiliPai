package com.android.purebilibili.feature.space

import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.HistoryBusiness
import com.android.purebilibili.data.model.response.HistoryData
import com.android.purebilibili.data.model.response.SpaceVideoItem
import com.android.purebilibili.feature.list.VideoProgressDisplayState
import com.android.purebilibili.feature.list.resolveVideoDisplayProgressState
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

data class SpaceExternalPlaylist(
    val playlistItems: List<PlaylistItem>,
    val startIndex: Int
)

data class SpaceWatchProgress(
    val bvid: String,
    val cid: Long,
    val title: String,
    val progressSec: Int,
    val durationSec: Int,
    val viewAt: Long
)

internal data class SpaceWatchLocateEntry(
    val bvid: String,
    val label: String,
    val history: SpaceWatchProgress?,
)

data class SpacePlaybackTarget(
    val cid: Long,
    val resumePositionMs: Long
)

internal sealed interface SpaceLocateTargetPageAction {
    data class Found(val index: Int) : SpaceLocateTargetPageAction
    data object Wait : SpaceLocateTargetPageAction
    data object LoadMore : SpaceLocateTargetPageAction
    data object LoadFailed : SpaceLocateTargetPageAction
    data object Missing : SpaceLocateTargetPageAction
}

enum class SpaceCollectionDetailType(val raw: String) {
    SEASON("season"),
    SERIES("series"),
    FAVORITE("favorite"),
    FAVORITE_SEASON("favorite_season"),
    FAVORITE_RANDOM_ALL("favorite_random_all");

    companion object {
        fun fromRaw(raw: String): SpaceCollectionDetailType? {
            return entries.firstOrNull { it.raw == raw.trim().lowercase() }
        }
    }
}

internal fun canCopySpaceFavoriteResources(type: String, accountMid: Long?): Boolean =
    type == SpaceCollectionDetailType.FAVORITE.raw && (accountMid ?: 0L) > 0L

internal fun canManageSpaceFavoriteResources(
    type: String,
    ownerMid: Long,
    accountMid: Long?,
): Boolean = canCopySpaceFavoriteResources(type, accountMid) &&
    ownerMid > 0L && ownerMid == accountMid

internal fun resolveSpaceCollectionHasMore(
    type: String,
    pageItemCount: Int,
    favoriteHasMore: Boolean = false,
): Boolean = when (type) {
    SpaceCollectionDetailType.FAVORITE.raw,
    SpaceCollectionDetailType.FAVORITE_SEASON.raw,
    SpaceCollectionDetailType.FAVORITE_RANDOM_ALL.raw -> favoriteHasMore
    else -> pageItemCount >= 30
}

data class SpaceCollectionDetailRequest(
    val type: SpaceCollectionDetailType,
    val id: Long,
    val mid: Long,
    val title: String
)

data class SpacePriorityTabLoadState(
    val contribution: SpaceTabContentState,
    val dynamic: SpaceTabContentState,
    val collections: SpaceTabContentState
)

fun buildExternalPlaylistFromSpaceVideos(
    videos: List<SpaceVideoItem>,
    clickedBvid: String? = null,
    sortByPublishTime: Boolean = true,
): SpaceExternalPlaylist? {
    if (videos.isEmpty()) return null

    val orderedVideos = if (sortByPublishTime) {
        videos.sortedBy { it.created.takeIf { timestamp -> timestamp > 0L } ?: Long.MAX_VALUE }
    } else {
        videos
    }
    val playlistItems = orderedVideos.map { video ->
        PlaylistItem(
            bvid = video.bvid,
            title = video.title,
            cover = video.pic,
            owner = video.author,
            duration = parseSpaceVideoLengthToSeconds(video.length),
            playCount = video.play.toLong().takeIf { it >= 0L },
            commentCount = video.comment.toLong().takeIf { it >= 0L },
            publishedAt = video.created.takeIf { it > 0L },
        )
    }

    val startIndex = clickedBvid
        ?.takeIf { it.isNotBlank() }
        ?.let { bvid -> playlistItems.indexOfFirst { it.bvid == bvid }.takeIf { it >= 0 } }
        ?: 0

    return SpaceExternalPlaylist(
        playlistItems = playlistItems,
        startIndex = startIndex
    )
}

fun resolveSpacePlayAllStartTarget(videos: List<SpaceVideoItem>): String? {
    return videos.firstOrNull()?.bvid
}

internal fun resolveSpaceWatchLocateEntry(
    playedVideoBvid: String?,
    lastWatchedVideo: SpaceWatchProgress?,
    progressByBvid: Map<String, SpaceWatchProgress>,
): SpaceWatchLocateEntry? {
    val playedBvid = playedVideoBvid?.trim()?.takeIf { it.isNotEmpty() }
    if (playedBvid != null) {
        return SpaceWatchLocateEntry(playedBvid, localizedString(R.string.w14_spc_just_watched, "刚刚看过"), progressByBvid[playedBvid])
    }
    return lastWatchedVideo?.let { SpaceWatchLocateEntry(it.bvid, localizedString(R.string.w14_spc_last_watched, "上次观看"), it) }
}

internal fun resolveSpaceWatchLocateProgressText(
    history: SpaceWatchProgress?,
    localPositionMs: Long = 0L,
): String? {
    if (history == null) {
        return if (localPositionMs >= 1_000L) localizedString(R.string.w14_spc_watched_at_fmt, "看到 ${FormatUtils.formatDuration(localPositionMs)}", FormatUtils.formatDuration(localPositionMs)) else null
    }
    val progress = resolveVideoDisplayProgressState(
        serverProgressSec = history.progressSec,
        durationSec = history.durationSec,
        viewAt = history.viewAt,
    )
    if (progress.progressSec == -1) return localizedString(R.string.w14_spc_watched_full, "已看完")
    if (progress.progressSec <= 0) return null
    return localizedString(R.string.w14_spc_watched_at_fmt, "看到 ${FormatUtils.formatDuration(progress.progressSec)}", FormatUtils.formatDuration(progress.progressSec))
}

internal fun resolveSpaceWatchProgressByBvid(
    history: List<HistoryData>,
    upMid: Long
): Map<String, SpaceWatchProgress> {
    if (upMid <= 0L) return emptyMap()

    return buildMap {
        history.forEach { item ->
            val bvid = item.history?.bvid?.trim().orEmpty()
            if (
                item.author_mid != upMid ||
                bvid.isBlank() ||
                HistoryBusiness.fromValue(item.history?.business.orEmpty()) != HistoryBusiness.ARCHIVE ||
                containsKey(bvid)
            ) {
                return@forEach
            }
            put(
                bvid,
                SpaceWatchProgress(
                    bvid = bvid,
                    cid = item.history?.cid ?: 0L,
                    title = item.title.trim(),
                    progressSec = item.progress,
                    durationSec = item.duration,
                    viewAt = item.view_at
                )
            )
        }
    }
}

internal fun resolveSpaceLastWatchedVideo(
    progressByBvid: Map<String, SpaceWatchProgress>
): SpaceWatchProgress? {
    return progressByBvid.values.maxByOrNull { it.viewAt }
}

internal fun resolveSpaceWatchHistoryList(
    progressByBvid: Map<String, SpaceWatchProgress>
): List<SpaceWatchProgress> {
    return progressByBvid.values.sortedByDescending { it.viewAt }
}

internal fun resolveSpaceVideoProgressState(
    video: SpaceVideoItem,
    localPositionMs: Long,
    syncedProgress: SpaceWatchProgress? = null
): VideoProgressDisplayState {
    val durationSec = parseSpaceVideoLengthToSeconds(video.length)
        .toInt()
        .takeIf { it > 0 }
        ?: syncedProgress?.durationSec.orZero()
    return resolveVideoDisplayProgressState(
        serverProgressSec = syncedProgress?.progressSec ?: 0,
        durationSec = durationSec,
        localPositionMs = if (syncedProgress == null) localPositionMs else 0L,
        viewAt = syncedProgress?.viewAt ?: if (localPositionMs > 0L) 1L else 0L
    )
}

internal fun resolveSpacePlaybackTarget(
    syncedProgress: SpaceWatchProgress?,
    localPositionMs: Long
): SpacePlaybackTarget {
    if (syncedProgress != null) {
        val resumePositionMs = syncedProgress.progressSec
            .takeIf { it > 0 }
            ?.times(1_000L)
            ?: 0L
        return SpacePlaybackTarget(
            cid = syncedProgress.cid.takeIf { resumePositionMs > 0L } ?: 0L,
            resumePositionMs = resumePositionMs
        )
    }
    return SpacePlaybackTarget(cid = 0L, resumePositionMs = localPositionMs.coerceAtLeast(0L))
}

internal fun resolveSpaceLocateTargetPageAction(
    targetBvid: String,
    videos: List<SpaceVideoItem>,
    isLoading: Boolean,
    hasMore: Boolean,
    lastLoadFailed: Boolean = false,
): SpaceLocateTargetPageAction {
    val targetIndex = videos.indexOfFirst { it.bvid == targetBvid }
    return when {
        targetIndex >= 0 -> SpaceLocateTargetPageAction.Found(targetIndex)
        isLoading -> SpaceLocateTargetPageAction.Wait
        lastLoadFailed -> SpaceLocateTargetPageAction.LoadFailed
        hasMore -> SpaceLocateTargetPageAction.LoadMore
        else -> SpaceLocateTargetPageAction.Missing
    }
}

private fun Int?.orZero(): Int = this ?: 0

fun resolveSpacePriorityTabLoadState(
    shell: SpaceTabShellState
): SpacePriorityTabLoadState {
    return SpacePriorityTabLoadState(
        contribution = shell.tabStates[SpaceMainTab.CONTRIBUTION] ?: SpaceTabContentState(),
        dynamic = shell.tabStates[SpaceMainTab.DYNAMIC] ?: SpaceTabContentState(),
        collections = shell.tabStates[SpaceMainTab.COLLECTIONS] ?: SpaceTabContentState()
    )
}

fun resolveSpaceCollectionDetailRequest(
    type: String,
    id: Long,
    mid: Long,
    title: String
): SpaceCollectionDetailRequest? {
    val detailType = SpaceCollectionDetailType.fromRaw(type) ?: return null
    if (id <= 0L) return null
    if (
        detailType != SpaceCollectionDetailType.FAVORITE &&
        detailType != SpaceCollectionDetailType.FAVORITE_SEASON &&
        mid <= 0L
    ) return null
    return SpaceCollectionDetailRequest(
        type = detailType,
        id = id,
        mid = mid,
        title = title.trim()
    )
}

internal fun parseSpaceVideoLengthToSeconds(length: String): Long {
    val normalized = length.trim()
    if (normalized.isEmpty()) return 0L
    val parts = normalized.split(":").mapNotNull { it.toLongOrNull() }
    if (parts.isEmpty()) return 0L

    return when (parts.size) {
        2 -> parts[0] * 60 + parts[1]
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        else -> 0L
    }
}
