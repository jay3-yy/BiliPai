package com.android.purebilibili.feature.video.ui.section

internal fun <T> fullscreenDrawerRelatedVideos(
    showRelatedPreference: Boolean?,
    videos: List<T>,
): List<T> = if (showRelatedPreference == true) videos else emptyList()

internal fun <T> fullscreenDrawerQueuedPlaylist(
    showRelatedPreference: Boolean?,
    isExternalPlaylist: Boolean,
    isUserEdited: Boolean,
    queuedPlaylist: List<T>,
): List<T> = if (showRelatedPreference == true || isExternalPlaylist || isUserEdited) {
    queuedPlaylist
} else {
    emptyList()
}
