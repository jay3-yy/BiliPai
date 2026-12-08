package com.android.purebilibili.feature.video.ui.section

internal fun <T> fullscreenDrawerRelatedVideos(showPreference: Boolean?, videos: List<T>): List<T> =
    if (showPreference == true) videos else emptyList()
