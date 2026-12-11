package com.android.purebilibili.feature.audio.player

import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.player.PlaylistItem

internal fun findAudioLibraryEntryIndex(
    parent: String,
    queue: List<PlaylistItem>,
    mediaId: String,
): Int {
    val exact = queue.indexOfFirst { "$parent/${it.bvid}:${it.cid}" == mediaId }
    if (exact >= 0) return exact
    val suffix = mediaId.substringAfter('/', missingDelimiterValue = "")
    val bvid = suffix.substringBefore(':', missingDelimiterValue = "")
    if (bvid.isBlank()) return -1
    val requestedCid = suffix.substringAfter(':', missingDelimiterValue = "").toLongOrNull() ?: 0L
    // Android Auto caches browse IDs; after the first play resolves cid=0 -> real cid,
    // clicking the cached item again still passes cid=0 and must match by bvid.
    return queue.indexOfFirst { entry ->
        entry.bvid == bvid && (requestedCid <= 0L || entry.cid <= 0L || entry.cid == requestedCid)
    }
}

internal fun resolveRequestedLibraryMediaId(
    mediaIds: List<String>,
    startIndex: Int,
): String {
    require(mediaIds.isNotEmpty()) { "Media item list is empty" }
    val safeIndex = if (startIndex in mediaIds.indices) startIndex else 0
    return mediaIds[safeIndex]
}

internal fun selectAudioLibraryRequest(
    saved: BackgroundAudioSnapshot?,
    queue: List<PlaylistItem>,
    index: Int,
    accountMid: Long?,
): BackgroundAudioSnapshot {
    require(index in queue.indices)
    require(saved == null || saved.accountMid == accountMid) { "Account changed" }
    val selected = queue[index]
    val samePart = saved?.current?.let { it.bvid == selected.bvid && it.cid == selected.cid } == true
    return saved?.copy(queue = queue, index = index, audioUrl = "", playing = false,
        positionMs = if (samePart) saved.positionMs else 0L,
        sleepTimer = saved.sleepTimer.takeUnless { it is PlaybackSleepTimer.AfterCurrent && !samePart })
        ?: BackgroundAudioSnapshot(queue, index, 0L, false, 1f, accountMid, PlayMode.SEQUENTIAL)
}
