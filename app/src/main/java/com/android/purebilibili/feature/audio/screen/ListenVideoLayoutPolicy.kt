package com.android.purebilibili.feature.audio.screen

internal enum class ListenVideoLayout {
    COMPACT_LIST,
    WIDE_GRID
}

internal const val LISTEN_VIDEO_COMPACT_HEIGHT_THRESHOLD_DP = 480
internal const val LISTEN_VIDEO_LARGE_SCREEN_MAX_CONTENT_WIDTH_DP = 1120
internal const val LISTEN_VIDEO_DETAIL_SPLIT_MIN_WIDTH_DP = 840
internal const val LISTEN_VIDEO_DETAIL_SPLIT_MIN_HEIGHT_DP = 480
internal const val LISTEN_VIDEO_HEADER_COLLAPSE_WIDTH_DP = 520

internal fun resolveListenVideoLayout(widthDp: Int): ListenVideoLayout {
    return if (widthDp >= 600) {
        ListenVideoLayout.WIDE_GRID
    } else {
        ListenVideoLayout.COMPACT_LIST
    }
}

internal fun isCompactHeightListenVideo(heightDp: Int): Boolean {
    return heightDp in 1 until LISTEN_VIDEO_COMPACT_HEIGHT_THRESHOLD_DP
}

internal fun shouldShowListenVideoDetailSidePane(widthDp: Int, heightDp: Int): Boolean {
    return widthDp >= LISTEN_VIDEO_DETAIL_SPLIT_MIN_WIDTH_DP &&
        heightDp >= LISTEN_VIDEO_DETAIL_SPLIT_MIN_HEIGHT_DP
}

internal fun shouldCollapseListenVideoHeaderActions(widthDp: Int): Boolean {
    return widthDp in 1 until LISTEN_VIDEO_HEADER_COLLAPSE_WIDTH_DP
}

internal fun resolveListenVideoHeaderActionButtonSizeDp(isCompactHeight: Boolean): Int {
    return if (isCompactHeight) 40 else 44
}

internal fun resolveListenVideoMaxContentWidthDp(widthDp: Int): Int? {
    return if (widthDp >= 840) LISTEN_VIDEO_LARGE_SCREEN_MAX_CONTENT_WIDTH_DP else null
}

internal fun resolveListenVideoBottomPaddingDp(
    bottomDockClearanceDp: Float,
    isCompactHeight: Boolean,
): Float {
    val fallbackFloor = if (isCompactHeight) 24f else 120f
    return maxOf(fallbackFloor, bottomDockClearanceDp)
}
