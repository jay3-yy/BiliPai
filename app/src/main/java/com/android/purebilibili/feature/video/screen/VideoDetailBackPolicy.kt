package com.android.purebilibili.feature.video.screen

internal enum class VideoDetailLocalBackTarget {
    NAVIGATE_BACK,
    EXIT_LANDSCAPE_FULLSCREEN,
    EXIT_PORTRAIT_FULLSCREEN,
    EXIT_THEATER_MODE,
    SHOW_LANDSCAPE_COMMENTS,
    NAVIGATE_BACK_KEEP_LANDSCAPE,
}

internal fun resolveVideoDetailLocalBackTarget(
    isLandscapeFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    directPortraitEntry: Boolean = false,
    continuousPlayerPhase: ContinuousPlayerTransitionPhase? = null,
    landscapeBackShowsComments: Boolean = false,
    canShowLandscapeComments: Boolean = false,
    landscapeCommentsVisible: Boolean = false,
    isTheaterModeActive: Boolean = false,
): VideoDetailLocalBackTarget = when {
    isPortraitFullscreen && !directPortraitEntry -> VideoDetailLocalBackTarget.EXIT_PORTRAIT_FULLSCREEN
    landscapeBackShowsComments && isLandscapeFullscreen && canShowLandscapeComments &&
        (continuousPlayerPhase == null || continuousPlayerPhase == ContinuousPlayerTransitionPhase.Fullscreen) ->
        if (landscapeCommentsVisible) VideoDetailLocalBackTarget.NAVIGATE_BACK_KEEP_LANDSCAPE
        else VideoDetailLocalBackTarget.SHOW_LANDSCAPE_COMMENTS
    // 竖屏直达页进入后会把 phase 停在 AwaitingPortrait 以保持横屏宿主收起，
    // 此时若未处于横屏全屏，返回应直接退出视频页而不是派发无效的 ExitFullscreen。
    isPortraitFullscreen && directPortraitEntry && !isLandscapeFullscreen &&
        continuousPlayerPhase == ContinuousPlayerTransitionPhase.AwaitingPortrait ->
        VideoDetailLocalBackTarget.NAVIGATE_BACK
    // 全屏意图先于横屏配置落地；退出和收起结束前也仍由播放器消费返回。
    continuousPlayerPhase != null && continuousPlayerPhase != ContinuousPlayerTransitionPhase.Inline ->
        VideoDetailLocalBackTarget.EXIT_LANDSCAPE_FULLSCREEN
    isLandscapeFullscreen -> VideoDetailLocalBackTarget.EXIT_LANDSCAPE_FULLSCREEN
    isTheaterModeActive -> VideoDetailLocalBackTarget.EXIT_THEATER_MODE
    else -> VideoDetailLocalBackTarget.NAVIGATE_BACK
}
