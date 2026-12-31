package com.android.purebilibili.navigation

import androidx.lifecycle.Lifecycle
import com.android.purebilibili.navigation3.BiliPaiNavKey

internal fun shouldStopPlaybackEagerlyOnVideoRouteExit(
    fromRoute: String?,
    toRoute: String?,
    isVideoEntryRetained: Boolean,
): Boolean {
    if (isVideoEntryRetained || toRoute.isNullOrBlank()) return false
    val toRouteBase = toRoute.substringBefore("?")
    return isVideoDetailRoute(fromRoute) &&
        !isVideoDetailRoute(toRouteBase) &&
        toRouteBase != ScreenRoutes.AudioMode.route &&
        !toRouteBase.startsWith("space/")
}

internal fun shouldDeferBottomBarRevealOnVideoReturn(
    isReturningFromDetail: Boolean,
    activeBottomTabRoute: String?,
    cardTransitionEnabled: Boolean
): Boolean {
    return false
}

internal fun shouldDelayBottomBarRevealAfterVideoReturn(
    isReturningFromDetail: Boolean,
    isBottomBarDestination: Boolean,
    cardTransitionEnabled: Boolean
): Boolean {
    return isReturningFromDetail &&
        isBottomBarDestination &&
        cardTransitionEnabled
}

internal fun resolveVideoReturnBottomBarRevealDelayMs(
    cardTransitionEnabled: Boolean,
    isQuickReturnFromDetail: Boolean
): Long {
    if (!cardTransitionEnabled) return 0L
    return if (isQuickReturnFromDetail) 120L else 160L
}

internal fun shouldClearReturningStateWhenDisposingVideoDestination(
    stillInVideoRoute: Boolean
): Boolean {
    return stillInVideoRoute
}

internal fun isVideoCardReturnTargetRoute(route: String?): Boolean {
    val routeBase = route?.substringBefore("?") ?: return false
    return isVideoDetailRoute(routeBase) ||
        routeBase == "main_host" ||
        routeBase == ScreenRoutes.Home.route ||
        routeBase == ScreenRoutes.ListenVideo.route ||
        routeBase == ScreenRoutes.History.route ||
        routeBase == ScreenRoutes.Favorite.route ||
        routeBase == ScreenRoutes.LikedVideos.route ||
        routeBase == ScreenRoutes.WatchLater.route ||
        routeBase == ScreenRoutes.Search.route ||
        routeBase == ScreenRoutes.Dynamic.route ||
        routeBase.startsWith("dynamic_detail/") ||
        routeBase == ScreenRoutes.Partition.route ||
        routeBase.startsWith("category/") ||
        routeBase.startsWith("season_series_detail/") ||
        routeBase.startsWith("space/") ||
        routeBase.startsWith("chat/")
}

internal fun shouldMarkNavigationLeaveBeforeVideoExit(
    isMiniMode: Boolean
): Boolean = !isMiniMode

internal fun isVideoDetailRoute(route: String?): Boolean {
    return route?.startsWith("${VideoRoute.base}/") == true
}

internal fun resolveAudioNowPlayingBarExpandAutoPlay(
    isPlaying: Boolean,
    playWhenReady: Boolean,
    isPlayerActive: Boolean,
): Boolean = isPlayerActive && (isPlaying || playWhenReady)

internal fun shouldAudioNowPlayingBarExpandToAudioMode(
    opensAudioMode: Boolean,
    bvid: String,
    preferAudioModeReturn: Boolean = false,
): Boolean = opensAudioMode ||
    preferAudioModeReturn ||
    com.android.purebilibili.core.store.isLocalAudioId(bvid)

internal fun resolveAudioNowPlayingBarExpandRoute(
    opensAudioMode: Boolean,
    bvid: String,
    cid: Long,
    coverUrl: String,
    title: String,
    autoPlay: Boolean? = null,
    preferAudioModeReturn: Boolean = false,
): String = if (shouldAudioNowPlayingBarExpandToAudioMode(
        opensAudioMode = opensAudioMode,
        bvid = bvid,
        preferAudioModeReturn = preferAudioModeReturn,
    )
) {
    ScreenRoutes.AudioMode.createRoute(bvid = bvid, cid = cid)
} else {
    VideoRoute.createRoute(
        bvid = bvid,
        cid = cid,
        coverUrl = coverUrl,
        title = title,
        autoPlay = autoPlay,
    )
}

internal fun shouldEnableVideoDetailSharedTransition(
    cardTransitionEnabled: Boolean,
    sourceRoute: String?,
): Boolean {
    return cardTransitionEnabled && !sourceRoute?.substringBefore("?").isNullOrBlank()
}

internal fun shouldShareAudioModeViewModelWithPreviousEntry(
    previousRoute: String?,
    previousLifecycleState: Lifecycle.State?
): Boolean {
    return previousLifecycleState?.isAtLeast(Lifecycle.State.CREATED) == true &&
        isVideoDetailRoute(previousRoute)
}

internal fun shouldNavigateAudioModeBackToCurrentVideo(
    previousVideoBvid: String?,
    currentVideoBvid: String
): Boolean {
    val normalizedCurrentBvid = currentVideoBvid.trim()
    if (normalizedCurrentBvid.isEmpty()) return false
    return previousVideoBvid?.trim() != normalizedCurrentBvid
}

internal data class AudioModeInitialLoadRequest(
    val bvid: String,
    val cid: Long,
    val resumePositionMs: Long
)

internal fun resolveAudioModeInitialLoadRequest(
    key: BiliPaiNavKey.AudioMode,
    hasDisplayState: Boolean
): AudioModeInitialLoadRequest? {
    if (hasDisplayState) return null
    val sourceBvid = key.sourceBvid.trim()
    if (sourceBvid.isEmpty()) return null
    return AudioModeInitialLoadRequest(
        bvid = sourceBvid,
        cid = key.sourceCid.coerceAtLeast(0L),
        resumePositionMs = key.sourceResumePositionMs.coerceAtLeast(0L)
    )
}

/** 入口请求只在导航会话建立时解析，切歌的 Loading/Success 不得重建旧视频入口。 */
@androidx.compose.runtime.Composable
internal fun rememberAudioModeInitialLoadRequest(
    key: BiliPaiNavKey.AudioMode,
    playbackOwner: Any,
    hasDisplayState: () -> Boolean,
): AudioModeInitialLoadRequest? = androidx.compose.runtime.remember(key, playbackOwner) {
    resolveAudioModeInitialLoadRequest(key, hasDisplayState())
}
