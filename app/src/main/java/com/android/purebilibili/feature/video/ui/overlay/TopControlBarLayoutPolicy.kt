package com.android.purebilibili.feature.video.ui.overlay

/** 播放器顶栏按窗口方向与全屏状态选择操作。 */
internal data class TopControlBarLayoutPolicy(
    val showTitle: Boolean,
    val showStatus: Boolean,
    val showAudio: Boolean,
    val showCast: Boolean,
    val showDanmakuActions: Boolean,
    val showEngagement: Boolean,
    val showDislike: Boolean,
) {
    val buttonWidthDp: Int get() = 42
    val buttonHeightDp: Int get() = 34
    val verticalPaddingDp: Int get() = 12
    val titleFontSp: Int get() = 16
    val statusFontSp: Int get() = 13
    val onlineCountFontSp: Int get() = 11
}

internal fun resolveTopControlBarLayoutPolicy(
    isPortrait: Boolean,
    isFullscreen: Boolean,
    horizontalScreen: Boolean = true,
    isFileSource: Boolean = false,
    isUgc: Boolean = true,
    showFullscreenActionItems: Boolean = true,
): TopControlBarLayoutPolicy = TopControlBarLayoutPolicy(
    showTitle = isFullscreen || (!horizontalScreen && !isPortrait),
    showStatus = !isPortrait && (isFullscreen || !horizontalScreen),
    showAudio = !isFileSource && isUgc && (!isFullscreen || !isPortrait),
    showCast = !isFileSource && (!isFullscreen || !isPortrait),
    showDanmakuActions = !isPortrait || isFullscreen,
    showEngagement = !isFileSource && isFullscreen && showFullscreenActionItems,
    showDislike = isUgc,
)

internal fun shouldApplyStatusBarPaddingToTopControlBar(
    isFullscreen: Boolean = false,
    statusBarVisible: Boolean = isFullscreen,
): Boolean = com.android.purebilibili.feature.video.screen
    .shouldApplyStatusBarPaddingToVideoPlayerChrome(statusBarVisible = statusBarVisible)

internal fun shouldPollTopControlBarClock(
    showCurrentTime: Boolean,
    hostLifecycleStarted: Boolean,
): Boolean = showCurrentTime && hostLifecycleStarted

internal fun shouldPollTopControlBarBattery(
    showBatteryLevel: Boolean,
    hostLifecycleStarted: Boolean,
): Boolean = showBatteryLevel && hostLifecycleStarted

/** 全屏顶栏按钮显示配置同时作用于横屏全屏和单视频竖屏全屏；非全屏与精简竖屏保留固定布局。 */
internal fun shouldShowFullscreenTopBarItem(
    isFullscreen: Boolean,
    simplifiedPortrait: Boolean,
    item: com.android.purebilibili.core.store.FullscreenTopBarItem,
    visibleTopBarItems: Set<com.android.purebilibili.core.store.FullscreenTopBarItem>,
): Boolean = !isFullscreen || simplifiedPortrait || item in visibleTopBarItems

/** 横屏全屏顶部显示 UP 主头像、昵称与关注按钮；竖屏与非全屏保持原有布局。 */
internal fun shouldShowLandscapeTopBarAuthor(
    isFullscreen: Boolean,
    isPortrait: Boolean,
    simplifiedPortrait: Boolean,
    authorName: String,
): Boolean = isFullscreen && !isPortrait && !simplifiedPortrait && authorName.isNotBlank()

/** 竖屏无水平挖孔安全区，互动行末尾额外留白避免最右侧计数角标贴紧屏幕边缘。 */
internal fun resolveTopControlBarSecondaryRowEndPaddingDp(
    isPortrait: Boolean,
    centered: Boolean,
    countEndOverflowDp: Int,
): Int = if (isPortrait && !centered) countEndOverflowDp + 8 else countEndOverflowDp

internal const val LANDSCAPE_END_DRAWER_TAB_UP_VIDEOS = 3

internal fun resolveLandscapeEndDrawerSelectedTab(
    initialSelectedTab: Int,
    hasSeason: Boolean,
    showAiSummaryTab: Boolean,
    showUpVideosTab: Boolean,
): Int = when {
    initialSelectedTab == LANDSCAPE_END_DRAWER_TAB_UP_VIDEOS && showUpVideosTab -> LANDSCAPE_END_DRAWER_TAB_UP_VIDEOS
    initialSelectedTab == 2 && showAiSummaryTab -> 2
    initialSelectedTab == 1 && hasSeason -> 1
    else -> 0
}
