package com.android.purebilibili.feature.video.screen

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.zIndex
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSharedTransitionScope
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.AppGlassMenuSource
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.core.ui.transition.LocalMiuixVideoCardTransitionState
import com.android.purebilibili.core.ui.transition.MiuixVideoCardTransitionState
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundState
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionPlaybackIntent
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionVisualSpec
import com.android.purebilibili.core.ui.transition.resolveVideoCardDetailChromeAlpha
import com.android.purebilibili.core.ui.transition.resolveVideoCardSecondaryContentVisualFrame
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedBoundsResizeMode
import com.android.purebilibili.core.ui.transition.resolveVideoDetailShellOverlayCornerDp
import com.android.purebilibili.core.ui.transition.shouldAttachVideoDetailCoverSharedBounds
import com.android.purebilibili.core.ui.transition.shouldEnableVideoCoverSharedTransition
import com.android.purebilibili.core.ui.transition.videoCoverSharedElementKey
import com.android.purebilibili.core.ui.transition.videoSharedElementBoundsTransformSpec
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.data.model.response.BgmInfo
import com.android.purebilibili.feature.video.LocalVideoDetailEntryCover
import com.android.purebilibili.feature.video.ambient.PlayerAmbientLayout
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.ui.overlay.InlineStatusBarImage
import com.android.purebilibili.feature.video.ui.overlay.InlineVideoStatusBarBackdrop
import com.android.purebilibili.feature.video.ui.overlay.InlineVideoStatusBarState
import com.android.purebilibili.feature.video.ui.overlay.rememberInlineVideoStatusBarState
import com.android.purebilibili.feature.video.ui.overlay.rememberVideoDetailOpeningCoverImage
import com.android.purebilibili.feature.video.ui.section.resolveForcedReturnCoverSharedElementSourceRoute
import com.android.purebilibili.feature.video.viewmodel.CommentUiState
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackViewModel
import com.android.purebilibili.navigation3.LocalNavigationSharedContainerDestination
import com.android.purebilibili.navigation3.LocalVideoFreeDragRegionState
import com.android.purebilibili.navigation3.LocalVideoDetailPredictiveBackFrozen
import com.android.purebilibili.navigation3.createVideoFreeDragNestedScrollObserver
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Compact parameter bundle for [VideoDetailPhoneInlineLayout] to keep
 * [VideoDetailScreenStateHolder] and its route sheet main slot well below ART's huge-method cutoff.
 */
@Stable
internal class VideoDetailPhoneInlineLayoutParams(
    val collapseState: InlinePortraitPlayerCollapseState,
    val context: Context,
    val configuration: Configuration,
    val viewModel: VideoPlaybackViewModel,
    val bvid: String,
    val currentBvid: String,
    val playbackTargetCid: Long,
    val statusBarCid: Long,
    val uiState: VideoPlaybackUiState,
    val uiStateHandle: State<VideoPlaybackUiState>,
    val detailContentState: VideoPlaybackUiState.Success?,
    val commentStateHandle: State<CommentUiState>,
    val engagementState: VideoEngagementUiState,
    val playerState: VideoPlayerState,
    val presentationState: VideoDetailPresentationState,
    val displayContext: AppDisplayContext,
    val effectiveLayoutWidthDp: Float,
    val effectiveLayoutHeightDp: Float,
    val systemBarsVisibilityPolicy: VideoDetailSystemBarsVisibilityPolicy,
    val isPlaybackPaused: Boolean,
    val selectedVideoContentTabIndex: Int,
    val subReplyVisible: Boolean,
    val subReplyCoveredBlurProgress: Float,
    val isVerticalVideo: Boolean,
    val useOfficialInlinePortraitDetailExperience: Boolean,
    val suppressPhoneDetailBodyForDirectPortrait: Boolean,
    val isFullscreenMode: Boolean,
    val isLandscape: Boolean,
    val isPortraitFullscreen: Boolean,
    val isPipMode: Boolean,
    val useTabletLayout: Boolean,
    val videoCardTransitionDensity: Density,
    val returnMediaGeometry: VideoDetailReturnMediaGeometry,
    val introListState: LazyListState,
    val commentListState: LazyListState,
    val videoContentPagerState: PagerState,
    val onCommentThreadPlayerScrollConnectionChange: (NestedScrollConnection?) -> Unit,
    val currentCommentThreadPlayerScrollConnectionProvider: () -> NestedScrollConnection?,
    val isExitTransitionInProgress: Boolean,
    val isCommittedCardReturn: Boolean,
    val keepLoadedContentForBackPreview: Boolean,
    val hasCommittedRelatedVideoNavigation: Boolean,
    val isOrientationOwner: Boolean,
    val detailShellSharedBoundsEnabled: Boolean,
    val sharedBoundsActive: Boolean,
    val liveReturnMorph: Boolean,
    val entryOwnsMiuixCardTransition: Boolean,
    val videoCardDepthBackgroundState: VideoCardTransitionBackgroundState,
    val onPlayerChromeCollapsedByScrollChange: (Boolean) -> Unit,
    val sortPreferenceScope: CoroutineScope,
    val sourceRouteForSharedElement: String?,
    val activeVideoSharedTransitionVisualSpec: VideoSharedTransitionVisualSpec,
    val detailChildTransitionEnabled: Boolean,
    val videoSharedPlaybackIntent: VideoSharedTransitionPlaybackIntent,
    val forceCoverOnlyForReturn: Boolean,
    val homeSharedTransitionMotionSpec: VideoSharedTransitionMotionSpec,
    val useReturningVideoDetailVisualState: Boolean,
    val residentCoverSource: VideoDetailResidentCoverSource?,
    val immersiveVideoPageStatusBar: Boolean,
    val scopedHeroDriver: MiuixVideoCardTransitionState,
    val entryHeroDriver: MiuixVideoCardTransitionState?,
    val transitionEnabled: Boolean,
    val deferInlinePlayerHost: Boolean,
    val autoPlayOnOpenEnabledState: State<Boolean>,
    val playerEntryMediaReady: () -> Boolean,
    val deferVideoDetailEntryContent: Boolean,
    val shellSharedBoundsLikely: Boolean,
    val detailTransitionProgress: State<Float>,
    val hasResidentReturnCover: Boolean,
    val progressiveResidentCoverReturn: Boolean,
    val hasRenderedFirstFrameForReturn: Boolean,
    val entryFirstFrameReveal: State<Float>,
    val continuousPlayerProgress: Animatable<Float, AnimationVector1D>,
    val continuousFullscreenTransitionEnabled: Boolean,
    val isContinuousPlayerMorphing: Boolean,
    val continuousPlayerPhase: ContinuousPlayerTransitionPhase,
    val videoPlayerRootBottomPx: MutableIntState,
    val videoPlayerBounds: MutableState<android.graphics.Rect?>,
    val onDecodedResidentReturnCover: () -> Unit,
    val continuousPlayerContent: @Composable (ContinuousPlayerHostLayout) -> Unit,
    val inlinePlayerAlpha: State<Float>,
    val inlinePlayerScale: State<Float>,
    val darkStatusBarIcons: MutableState<Boolean>?,
    val videoCardDetailChromeAlphaProvider: () -> Float,
    val miuixVisualAssetsActive: Boolean,
    val handlePlayerBack: () -> Unit,
    val handleTopBarAction: (VideoDetailTopBarAction) -> Unit,
    val onRequestCollapsedPlayerMore: () -> Unit,
    val collapsedPlayerMoreSource: AppGlassMenuSource,
    val wallpaperCardBackingAlpha: (() -> Float)?,
    val detailInfoRevealProgress: Animatable<Float, AnimationVector1D>,
    val suppressEnterFadeAfterBackPreview: Boolean,
    val isQuickReturningFromDetail: Boolean,
    val isReturningFromDetail: Boolean,
    val navigationOwnsEntryMotion: Boolean,
    val isTransitionFinished: Boolean,
    val entryRelatedReady: Boolean,
    val headerSettings: SettingsManager.VideoDetailHeaderSettings?,
    val detailRelatedVisibility: DetailRelatedVisibility,
    val detachSecondaryContentForReturn: Boolean,
    val homeSettings: HomeSettings,
    val commentMemberDecorationsEnabled: Boolean,
    val playbackActions: VideoDetailPlaybackActions,
    val engagementActions: VideoDetailEngagementActions,
    val commentActions: VideoDetailCommentActions,
    val hazeState: HazeState,
    val entryBodyPlaced: MutableState<Boolean>,
    val showCommentInput: Boolean,
    val showFavoriteFolderDialog: Boolean,
    val downloadProgress: State<Float>,
    val effectiveDanmakuEnabledForDetail: Boolean,
    val sharedDanmakuManager: DanmakuManager,
    val onBgmClick: (BgmInfo) -> Unit,
    val homeUpBadgesVisible: Boolean,
    val isVideoPlaying: Boolean,
    val openFavoriteFolders: (VideoFavoriteEntryPoint, Boolean) -> Unit,
    val navigateToUserSpaceFromVideo: (Long) -> Unit,
    val navigateToRelatedVideo: (String, Bundle?) -> Unit,
    val openCommentUrl: (String) -> Unit,
    val navigateToSearchKeywordFromVideo: (String) -> Unit,
    val onOpenBilibiliLink: ((String) -> Unit)?,
    val externalPlaylistQueueTitle: String,
    val shouldShowExternalPlaylistQueueBar: Boolean,
    val playlistItems: List<PlaylistItem>,
    val onShowExternalPlaylistQueueSheet: () -> Unit,
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun BoxScope.VideoDetailPhoneInlineLayout(
    params: VideoDetailPhoneInlineLayoutParams,
) {
    // 📱 手机竖屏：原有单列布局
    // 详情页的系统栏显隐策略先于系统 inset 回调生效，几何使用稳定高度。
    val displayCutoutTopDp = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding().value
    val collapsedSystemBarInset = maxOf(
        WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding(),
        displayCutoutTopDp.dp,
    )
    val playerTopInset = resolveVideoDetailPortraitPlayerTopInsetDp(
        stableStatusBarHeightDp = collapsedSystemBarInset.value,
        hideStatusBars = params.systemBarsVisibilityPolicy.hideStatusBars,
    ).dp
    val screenWidthDp = params.effectiveLayoutWidthDp.dp
    val screenHeightDp = params.effectiveLayoutHeightDp.dp
    val inlineVideoAspectRatio = resolvePhoneInlineVideoAspectRatio(
        params.detailContentState?.info,
        params.currentBvid,
        params.playbackTargetCid,
    )
    val videoHeight = resolvePhoneInlineVideoViewportHeightDp(
        windowWidthDp = params.effectiveLayoutWidthDp,
        windowHeightDp = params.effectiveLayoutHeightDp,
        isFoldableCoverWindow = params.displayContext.isFoldableCoverWindow,
        // 三种材质共用内容比例；不改变竖屏视频专用布局与大屏分栏参数。
        videoAspectRatio = inlineVideoAspectRatio,
    ).dp
    val playerChromeProfile = rememberAppPlayerChromeProfile()
    val liquidGlassTabMotion = LocalAppThemeConfig.current.liquidGlassEnabled
    val videoContentTabSwitchAnimationSpec = remember(playerChromeProfile.tabPresentation, liquidGlassTabMotion) {
        resolveVideoContentTabSwitchAnimationSpec(playerChromeProfile.tabPresentation, liquidGlassTabMotion)
    }

    val collapseBlocked = androidx.compose.runtime.rememberUpdatedState(
        params.isPortraitFullscreen || params.isFullscreenMode || params.isPipMode,
    )
    val phonePlayerCollapse = rememberVideoDetailPhonePlayerCollapse(
        inlinePlayerCollapseState = params.collapseState,
        currentBvid = params.currentBvid,
        context = params.context,
        player = params.playerState.player,
        isPlaybackPaused = params.isPlaybackPaused,
        selectedVideoContentTabIndex = params.selectedVideoContentTabIndex,
        isPortraitFullscreenState = collapseBlocked,
        subReplyVisible = params.subReplyVisible,
        usesTallRule = usesTallPlayerCollapseRule(params.isVerticalVideo, inlineVideoAspectRatio),
        effectiveLayoutWidthDp = params.effectiveLayoutWidthDp,
        effectiveLayoutHeightDp = params.effectiveLayoutHeightDp,
        isFoldableCoverWindow = params.displayContext.isFoldableCoverWindow,
        useOfficialInlinePortraitDetailExperience = params.useOfficialInlinePortraitDetailExperience,
        suppressPhoneDetailBodyForDirectPortrait = params.suppressPhoneDetailBodyForDirectPortrait,
        screenHeightDp = screenHeightDp,
        videoHeight = videoHeight,
    )
    val videoFreeDragRegion = LocalVideoFreeDragRegionState.current
    val freeDragNestedScrollObserver = remember(videoFreeDragRegion) {
        videoFreeDragRegion?.let(::createVideoFreeDragNestedScrollObserver)
    }
    val topOverscrollZoomAllowed =
        videoFreeDragRegion == null &&
            params.selectedVideoContentTabIndex == 0 &&
            !params.subReplyVisible &&
            !params.isFullscreenMode &&
            !params.isPortraitFullscreen &&
            !params.isPipMode &&
            !LocalSystemReduceMotion.current &&
            LocalComponentMotionEnabled.current
    val topOverscrollZoomState = rememberVideoDetailTopOverscrollZoomState(
        enabled = topOverscrollZoomAllowed,
        density = params.videoCardTransitionDensity.density,
        viewportSize = params.returnMediaGeometry.viewportSize,
    )
    val nestedScrollConnection = rememberVideoDetailPhoneNestedScrollConnection(
        collapse = phonePlayerCollapse,
        isPortraitFullscreenState = collapseBlocked,
        commentListState = params.commentListState,
        scrollTab = params.selectedVideoContentTabIndex,
        switchingTabs = params.videoContentPagerState.isScrollInProgress,
        topOverscrollZoomAllowed = topOverscrollZoomAllowed,
        topOverscrollZoomState = topOverscrollZoomState,
    )
    DisposableEffect(nestedScrollConnection) {
        params.onCommentThreadPlayerScrollConnectionChange(nestedScrollConnection)
        onDispose {
            if (params.currentCommentThreadPlayerScrollConnectionProvider() === nestedScrollConnection) {
                params.onCommentThreadPlayerScrollConnectionChange(null)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (freeDragNestedScrollObserver != null) {
                    Modifier.nestedScroll(freeDragNestedScrollObserver)
                } else {
                    Modifier
                }
            )
            .nestedScroll(nestedScrollConnection),
    ) {
        // 安卓共享容器负责来源卡片的交接，播放器以当前视口参与形变。
        val miuixReturnState = LocalMiuixVideoCardTransitionState.current
        val navigationOwnsSharedContainer = LocalNavigationSharedContainerDestination.current
        val expandPlayerForSharedReturn by remember(
            params.isExitTransitionInProgress,
            params.isCommittedCardReturn,
            params.keepLoadedContentForBackPreview,
            params.hasCommittedRelatedVideoNavigation,
            params.isOrientationOwner,
            params.detailShellSharedBoundsEnabled,
            params.sharedBoundsActive,
            params.liveReturnMorph,
            params.entryOwnsMiuixCardTransition,
            miuixReturnState,
            params.videoCardDepthBackgroundState,
            navigationOwnsSharedContainer,
        ) {
            derivedStateOf {
                val miuixGesture =
                    params.entryOwnsMiuixCardTransition &&
                        miuixReturnState.enabled &&
                        miuixReturnState.isGestureInProgressProvider()
                val ownsExitTransition =
                    !miuixReturnState.enabled || params.entryOwnsMiuixCardTransition
                val phase = if (params.entryOwnsMiuixCardTransition) {
                    params.videoCardDepthBackgroundState.phaseProvider()
                } else {
                    VideoCardTransitionBackgroundPhase.IDLE
                }
                val returnGestureInProgress =
                    params.entryOwnsMiuixCardTransition &&
                        params.videoCardDepthBackgroundState
                            .isReturnGestureInProgressProvider()
                val gestureRestoreInProgress =
                    params.entryOwnsMiuixCardTransition &&
                        params.videoCardDepthBackgroundState
                            .isGestureRestoreInProgressProvider()
                val predictiveBackGestureInProgress =
                    miuixGesture || returnGestureInProgress || gestureRestoreInProgress
                shouldExpandPlayerViewportForSharedReturn(
                    navigationOwnsSharedContainer = navigationOwnsSharedContainer,
                    isCommittedCardReturn = params.isCommittedCardReturn,
                    keepLoadedContentForBackPreview = params.keepLoadedContentForBackPreview ||
                        params.hasCommittedRelatedVideoNavigation,
                    isExitTransitionInProgress =
                        (ownsExitTransition && params.isExitTransitionInProgress) ||
                            miuixGesture ||
                            phase == VideoCardTransitionBackgroundPhase.RETURNING,
                    isReturnGestureInProgress = returnGestureInProgress || miuixGesture,
                    isGestureRestoreInProgress = gestureRestoreInProgress,
                    sharedReturnLikely = params.detailShellSharedBoundsEnabled ||
                        params.sharedBoundsActive ||
                        params.liveReturnMorph ||
                        (params.entryOwnsMiuixCardTransition && miuixReturnState.enabled),
                    isPredictiveBackGestureInProgress = predictiveBackGestureInProgress,
                )
            }
        }
        val collapseMotion = rememberInlinePlayerCollapseMotion(
            collapseState = phonePlayerCollapse.inlinePlayerCollapseState,
            expandedHeight = phonePlayerCollapse.expandedViewportHeight,
            collapseRangePx = phonePlayerCollapse.collapseRangePx,
            compactForCommentTab = phonePlayerCollapse.compactInlinePlayerForCommentTab,
            hidePausedPlayerForComments = phonePlayerCollapse.hidePausedPlayerForComments,
            isPortraitFullscreen = params.isPortraitFullscreen,
            expandForSharedReturn = expandPlayerForSharedReturn,
            durationMillis = if (LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current) {
                0
            } else {
                resolveInlinePortraitPlayerCommentCollapseDurationMillis(videoContentTabSwitchAnimationSpec)
            },
        )
        val layoutCollapseProgress = collapseMotion.progress
        val canPullToRefreshComments by remember(layoutCollapseProgress) {
            derivedStateOf { shouldEnableCommentPullToRefresh(layoutCollapseProgress.value) }
        }
        var idleCommentPullToRefreshEnabled by remember(
            params.commentListState,
            phonePlayerCollapse.keepCommentRefreshHostDuringScroll,
        ) {
            mutableStateOf(canPullToRefreshComments)
        }
        if (phonePlayerCollapse.keepCommentRefreshHostDuringScroll) {
            // Miuix 会在开关切换时移动列表节点，等当前滚动结束再切换宿主。
            LaunchedEffect(params.commentListState, layoutCollapseProgress) {
                snapshotFlow {
                    canPullToRefreshComments.takeUnless { params.commentListState.isScrollInProgress }
                }.collect { enabled ->
                    if (enabled != null) idleCommentPullToRefreshEnabled = enabled
                }
            }
        }
        val commentPullToRefreshEnabled = if (phonePlayerCollapse.keepCommentRefreshHostDuringScroll) {
            idleCommentPullToRefreshEnabled
        } else {
            canPullToRefreshComments
        }
        val chromeCollapsed by remember(layoutCollapseProgress) {
            derivedStateOf { layoutCollapseProgress.value >= 0.98f }
        }
        SideEffect { params.onPlayerChromeCollapsedByScrollChange(chromeCollapsed) }
        val playerExpandedForFreeDrag by remember(layoutCollapseProgress) {
            derivedStateOf { layoutCollapseProgress.value <= 0.01f }
        }
        val freeDragPageAllowed = videoFreeDragRegion != null &&
            navigationOwnsSharedContainer &&
            !params.isFullscreenMode &&
            !params.isLandscape &&
            !params.isPortraitFullscreen &&
            !params.isPipMode &&
            !params.useTabletLayout &&
            !params.subReplyVisible &&
            !params.showCommentInput &&
            !params.showFavoriteFolderDialog &&
            !LocalSystemReduceMotion.current &&
            LocalComponentMotionEnabled.current
        val freeDragPlayerBottomPx = params.videoPlayerRootBottomPx.intValue
        val freeDragAllowPullDown = playerExpandedForFreeDrag &&
            (params.selectedVideoContentTabIndex == 0 || !commentPullToRefreshEnabled)
        SideEffect {
            videoFreeDragRegion?.let { region ->
                region.enabled = freeDragPageAllowed
                region.playerBottomPx = freeDragPlayerBottomPx
                region.allowHorizontalSwipe = freeDragPageAllowed
                region.allowPullDown = freeDragPageAllowed && freeDragAllowPullDown
            }
        }
        DisposableEffect(videoFreeDragRegion) {
            onDispose { videoFreeDragRegion?.clear() }
        }

        val phoneTheaterModePreferred = params.headerSettings?.phoneTheaterMode == true
        val isPhoneTheaterActive = resolvePhoneTheaterModeActive(
            requested = phoneTheaterModePreferred,
            useTabletLayout = params.useTabletLayout,
            isFullscreenMode = params.isFullscreenMode,
            isInPipMode = params.isPipMode,
            isPortraitFullscreen = params.isPortraitFullscreen,
        )
        val phoneTheaterController = remember(
            isPhoneTheaterActive,
            phoneTheaterModePreferred,
            params.useTabletLayout,
            params.isFullscreenMode,
            params.isPipMode,
            params.isPortraitFullscreen,
        ) {
            if (params.useTabletLayout || params.isFullscreenMode || params.isPipMode || params.isPortraitFullscreen) {
                null
            } else {
                TabletTheaterModeController(
                    isActive = isPhoneTheaterActive,
                    toggle = {
                        params.sortPreferenceScope.launch {
                            SettingsManager.setPhoneTheaterModeEnabled(
                                params.context,
                                !phoneTheaterModePreferred,
                            )
                        }
                    },
                )
            }
        }

        val miuixLandingState = LocalMiuixVideoCardTransitionState.current

        VideoDetailPhonePlayerAmbientHost(
            params = params,
            phonePlayerCollapse = phonePlayerCollapse,
            collapseMotion = collapseMotion,
            layoutCollapseProgress = layoutCollapseProgress,
            expandPlayerForSharedReturn = expandPlayerForSharedReturn,
            collapsedSystemBarInset = collapsedSystemBarInset,
            playerTopInset = playerTopInset,
            screenWidthDp = screenWidthDp,
            screenHeightDp = screenHeightDp,
            isPhoneTheaterActive = isPhoneTheaterActive,
            phoneTheaterController = phoneTheaterController,
            topOverscrollZoomState = topOverscrollZoomState,
            miuixLandingState = miuixLandingState,
        )

        VideoDetailPhoneBodyRevealContainer(
            params = params,
            phonePlayerCollapse = phonePlayerCollapse,
            isPhoneTheaterActive = isPhoneTheaterActive,
            phoneTheaterController = phoneTheaterController,
            commentPullToRefreshEnabled = commentPullToRefreshEnabled,
            miuixLandingState = miuixLandingState,
        )
    }

    VideoDetailPhoneReturnSourceCardChrome(
        uiState = params.uiState,
        miuixVisualAssetsActive = params.miuixVisualAssetsActive,
        suppressPhoneDetailBodyForDirectPortrait = params.suppressPhoneDetailBodyForDirectPortrait,
        videoCardDepthBackgroundState = params.videoCardDepthBackgroundState,
        returnMediaGeometry = params.returnMediaGeometry,
        isCommittedCardReturn = params.isCommittedCardReturn,
        modifier = Modifier.align(Alignment.TopStart),
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun VideoDetailPhonePlayerAmbientHost(
    params: VideoDetailPhoneInlineLayoutParams,
    phonePlayerCollapse: VideoDetailPhonePlayerCollapse,
    collapseMotion: InlinePlayerCollapseMotion,
    layoutCollapseProgress: State<Float>,
    expandPlayerForSharedReturn: Boolean,
    collapsedSystemBarInset: Dp,
    playerTopInset: Dp,
    screenWidthDp: Dp,
    screenHeightDp: Dp,
    isPhoneTheaterActive: Boolean,
    phoneTheaterController: TabletTheaterModeController?,
    topOverscrollZoomState: VideoDetailTopOverscrollZoomState,
    miuixLandingState: MiuixVideoCardTransitionState,
) {
    val toolbarStage by rememberCollapsedToolbarStage(
        layoutCollapseProgress, phonePlayerCollapse.collapsedViewportHeight.value,
        params.isPortraitFullscreen || params.isFullscreenMode || params.isPipMode || expandPlayerForSharedReturn,
    )
    val covered = toolbarStage == CollapsedToolbarStage.Covered
    // 返回只覆盖布局折叠进度；不清空手势位移，取消返回后仍保留原收起位置。
    val expandedViewportWidth = if (params.useOfficialInlinePortraitDetailExperience) {
        phonePlayerCollapse.expandedPortraitInlineSpec.widthDp.dp
    } else {
        screenWidthDp
    }
    val collapsedViewportWidth = if (params.useOfficialInlinePortraitDetailExperience) {
        phonePlayerCollapse.collapsedPortraitInlineSpec.widthDp.dp
    } else {
        screenWidthDp
    }
    val inlineViewportWidth = remember(
        expandedViewportWidth,
        collapsedViewportWidth,
        layoutCollapseProgress,
    ) {
        derivedStateOf {
            lerp(expandedViewportWidth, collapsedViewportWidth, layoutCollapseProgress.value)
        }
    }
    val usePhoneInlineAspect = !params.useOfficialInlinePortraitDetailExperience &&
        !params.suppressPhoneDetailBodyForDirectPortrait && !isPhoneTheaterActive
    val entryCover = LocalVideoDetailEntryCover.current
    val defaultPreviewHeight = if (
        entryCover?.takeIf { it.bvid == params.currentBvid }?.defaultInlinePreviewPlaced == true
    ) {
        resolvePhoneInlineVideoViewportHeightDp(
            params.effectiveLayoutWidthDp,
            params.effectiveLayoutHeightDp,
            params.displayContext.isFoldableCoverWindow,
        ).dp
    } else null
    val displayedExpandedHeight = rememberVideoDetailInlineExpandedHeight(
        bvid = params.currentBvid,
        targetHeight = phonePlayerCollapse.expandedViewportHeight,
        defaultPreviewHeight = defaultPreviewHeight.takeUnless { params.collapseState.lastMode != null },
        windowWidth = screenWidthDp,
        windowHeight = screenHeightDp,
        animationEnabled = !params.suppressPhoneDetailBodyForDirectPortrait,
    )
    val inlinePlayerHeight = rememberPhoneInlinePlayerHeight(
        collapseMotion = collapseMotion,
        topInset = playerTopInset,
        theaterActive = isPhoneTheaterActive,
        expandForSharedReturn = expandPlayerForSharedReturn,
        windowHeightDp = params.effectiveLayoutHeightDp,
        targetExpandedHeight = phonePlayerCollapse.expandedViewportHeight,
        displayedExpandedHeight = displayedExpandedHeight,
    )
    // 全屏容器高：全屏（横屏窗口）取窗口高；收起动画起点（竖屏窗口）取
    // 横屏窗口高的等效几何 ≈ 竖屏窗口宽。
    val fullscreenPlayerHeight = if (params.isFullscreenMode) {
        screenHeightDp.coerceAtLeast(1.dp)
    } else {
        screenWidthDp.coerceAtLeast(1.dp)
    }

    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val coverSharedElementSourceRoute = resolveForcedReturnCoverSharedElementSourceRoute(
        params.sourceRouteForSharedElement
    )

    val isFullscreenTarget = params.activeVideoSharedTransitionVisualSpec.fillTargetViewport
    val attachPlayerCoverSharedBounds = shouldAttachVideoDetailCoverSharedBounds(
        coverSharedBoundsEnabled =
            shouldEnableVideoCoverSharedTransition(
                transitionEnabled = params.detailChildTransitionEnabled,
                hasSharedTransitionScope = sharedTransitionScope != null,
                hasAnimatedVisibilityScope = animatedVisibilityScope != null,
            ) && params.activeVideoSharedTransitionVisualSpec.useCoverSharedBounds,
        detailShellSharedBoundsEnabled = params.detailShellSharedBoundsEnabled,
        immediatePlayback = params.videoSharedPlaybackIntent == VideoSharedTransitionPlaybackIntent.ImmediatePlayback,
        forceCoverOnlyForReturn = params.forceCoverOnlyForReturn,
    )
    val playerContainerModifier = if (attachPlayerCoverSharedBounds) {
        with(requireNotNull(sharedTransitionScope)) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(
                    key = videoCoverSharedElementKey(
                        params.bvid,
                        sourceRoute = coverSharedElementSourceRoute,
                    )
                ),
                animatedVisibilityScope = requireNotNull(animatedVisibilityScope),
                boundsTransform = { initialBounds, targetBounds ->
                    val duration = if (
                        params.homeSharedTransitionMotionSpec.enabled && isFullscreenTarget
                    ) {
                        params.homeSharedTransitionMotionSpec.fullscreenDurationMillis
                    } else {
                        params.homeSharedTransitionMotionSpec.durationMillis
                    }
                    videoSharedElementBoundsTransformSpec(
                        motion = params.homeSharedTransitionMotionSpec,
                        initialBounds = initialBounds,
                        targetBounds = targetBounds,
                        durationMillis = duration,
                    )
                },
                resizeMode = resolveVideoCardSharedBoundsResizeMode(
                    fillFullscreenShell = isFullscreenTarget,
                ),
                clipInOverlayDuringTransition = OverlayClip(
                    RoundedCornerShape(
                        resolveVideoDetailShellOverlayCornerDp(
                            visualSpec = params.activeVideoSharedTransitionVisualSpec,
                            liveReturnMorph = params.liveReturnMorph,
                            isReturningVisualState = params.useReturningVideoDetailVisualState,
                        ).dp
                    )
                ),
            )
        }
    } else {
        Modifier
    }

    val residentCoverImageRequest = rememberVideoDetailResidentCoverRequest(
        context = params.context,
        residentCoverSource = params.residentCoverSource,
    )
    val residentStatusBarCover = remember(residentCoverImageRequest, params.currentBvid) {
        mutableStateOf<InlineStatusBarImage?>(null)
    }
    val statusBarBackdrop: InlineVideoStatusBarState = rememberInlineVideoStatusBarState(
        enabled = params.immersiveVideoPageStatusBar,
        height = playerTopInset,
        bvid = params.currentBvid,
        cid = params.statusBarCid,
        player = params.playerState.player,
        collapseProgress = layoutCollapseProgress,
    )
    val statusBarOpeningCover = rememberVideoDetailOpeningCoverImage(params.currentBvid)

    val phoneReturnGeometry = resolveVideoDetailPhoneReturnGeometry(
        miuixLandingState = miuixLandingState,
        videoCardDepthBackgroundState = params.videoCardDepthBackgroundState,
        configuration = params.configuration,
        videoCardTransitionDensity = params.videoCardTransitionDensity,
        playerTopInset = playerTopInset,
        entryOwnsMiuixCardTransition = params.entryOwnsMiuixCardTransition,
        isCommittedCardReturn = params.isCommittedCardReturn,
        usesNativeViewport = params.scopedHeroDriver.enabled,
        uiStateHandle = params.uiStateHandle,
        isVerticalVideo = params.isVerticalVideo,
    )
    val returnMediaFrameProvider = videoDetailPhoneReturnFrameProvider(
        videoCardDepthBackgroundState = params.videoCardDepthBackgroundState,
        transitionEnabled = params.transitionEnabled,
        deferInlinePlayerHost = params.deferInlinePlayerHost,
        autoPlayOnOpenEnabledState = params.autoPlayOnOpenEnabledState,
        isFullscreenMode = params.isFullscreenMode,
        isPipModeState = params.presentationState.pipModeState,
        playerEntryMediaReady = params.playerEntryMediaReady,
        playbackFailed = params.uiState is VideoPlaybackUiState.Error ||
            (params.uiState as? VideoPlaybackUiState.Success)?.mediaSourceFailed == true,
        entryOwnsMiuixCardTransition = params.entryOwnsMiuixCardTransition,
        deferVideoDetailEntryContent = params.deferVideoDetailEntryContent,
        shellSharedBoundsLikely = params.shellSharedBoundsLikely,
        detailTransitionProgress = params.detailTransitionProgress,
        liveReturnMorph = params.liveReturnMorph,
        isCommittedCardReturn = params.isCommittedCardReturn,
        hasResidentReturnCover = params.hasResidentReturnCover,
        progressiveResidentCoverReturn = params.progressiveResidentCoverReturn,
        currentBvidState = params.presentationState.currentBvidState,
        bvid = params.bvid,
        hasRenderedFirstFrameForReturn = params.hasRenderedFirstFrameForReturn,
        entryFirstFrameReveal = params.entryFirstFrameReveal,
    )
    updateVideoDetailPhoneReturnMediaFrameProvider(
        returnMediaGeometry = params.returnMediaGeometry,
        phoneReturnGeometry = phoneReturnGeometry,
        videoCardTransitionDensity = params.videoCardTransitionDensity,
    )

    PlayerAmbientLayout(
        modifier = Modifier.fillMaxWidth(),
        fullscreen = params.isFullscreenMode,
        playerModifier = playerContainerModifier
            .fillMaxWidth()
            .then(
                if (phonePlayerCollapse.hidePausedPlayerForComments && !expandPlayerForSharedReturn) {
                    Modifier.clipToBounds()
                } else {
                    Modifier
                }
            )
            .continuousPlayerViewportHeight(
                progressProvider = { params.continuousPlayerProgress.value },
                inlineHeightProvider = { inlinePlayerHeight.value },
                fullscreenHeight = fullscreenPlayerHeight,
                enabled = params.continuousFullscreenTransitionEnabled,
                preferLayoutWidthInline = usePhoneInlineAspect,
                inlineVideoAspectRatioProvider = {
                    val height = displayedExpandedHeight.value.value
                    if (height > 0f) params.effectiveLayoutWidthDp / height else PHONE_DETAIL_VIDEO_ASPECT_RATIO
                },
                inlineTopInset = if (!params.useOfficialInlinePortraitDetailExperience) {
                    playerTopInset
                } else {
                    0.dp
                },
                removedInlineTopInsetProvider = phoneReturnGeometry.removedPlayerTopInsetProvider,
            )
            .onSizeChanged { params.returnMediaGeometry.viewportSize.value = it }
            .videoDetailPhoneReturnBacking(
                phoneReturnGeometry = phoneReturnGeometry,
                isNowPlayingSource = miuixLandingState.sourceChromeSnapshot?.isNowPlayingBar == true,
                hasResidentCoverRequest = residentCoverImageRequest != null,
                returnMediaFrameProvider = returnMediaFrameProvider,
            )
            .onSettledVideoPlayerPositioned(
                freezeProvider = {
                    shouldFreezeVideoDetailPlayerBounds(
                        continuousPlayerMorphing = params.isContinuousPlayerMorphing,
                        ownsCardTransition = params.entryOwnsMiuixCardTransition,
                        committedCardReturn = params.isCommittedCardReturn,
                        exposure = params.videoCardDepthBackgroundState.exposureProvider(),
                    )
                },
            ) { layoutCoordinates ->
                val position = layoutCoordinates.positionInWindow()
                val rootPosition = layoutCoordinates.positionInRoot()
                val size = layoutCoordinates.size
                val nextBounds = android.graphics.Rect(
                    position.x.toInt(),
                    position.y.toInt(),
                    position.x.toInt() + size.width,
                    position.y.toInt() + size.height,
                )
                val nextRootBottomPx = (rootPosition.y + size.height).roundToInt()
                val shouldTrackPlayerBottom = !params.isFullscreenMode &&
                    !params.isLandscape &&
                    params.continuousPlayerPhase == ContinuousPlayerTransitionPhase.Inline
                if (
                    shouldTrackPlayerBottom &&
                    (
                        params.videoPlayerRootBottomPx.intValue == 0 ||
                            abs(params.videoPlayerRootBottomPx.intValue - nextRootBottomPx) > 3
                        )
                ) {
                    params.videoPlayerRootBottomPx.intValue = nextRootBottomPx
                }
                if (!hasMeaningfulVideoPlayerBoundsChange(params.videoPlayerBounds.value, nextBounds)) {
                    return@onSettledVideoPlayerPositioned
                }
                params.videoPlayerBounds.value = nextBounds
            },
    ) {
        VideoDetailPhoneReturnCover(
            residentCoverImageRequest = residentCoverImageRequest,
            phoneReturnGeometry = phoneReturnGeometry,
            returnMediaFrameProvider = returnMediaFrameProvider,
            onDecoded = params.onDecodedResidentReturnCover,
            onCoverImageDecoded = if (params.currentBvid == params.bvid) {
                { image -> residentStatusBarCover.value = InlineStatusBarImage(image) }
            } else null,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(1f)
                .videoDetailTopOverscrollZoom(topOverscrollZoomState),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (covered) Modifier.clearAndSetSemantics { } else Modifier)
                .videoDetailPhoneReturnPlayerLayout(phoneReturnGeometry)
                .zIndex(0f)
                .videoDetailTopOverscrollZoom(topOverscrollZoomState)
                .graphicsLayer {
                    alpha = returnMediaFrameProvider().playerAlpha * phoneReturnGeometry.nowPlayingMediaAlphaProvider()
                },
        ) {
            CompositionLocalProvider(
                LocalTabletTheaterModeController provides phoneTheaterController,
                LocalInlinePlayerCovered provides covered,
            ) {
                params.continuousPlayerContent(
                    ContinuousPlayerHostLayout(
                        modifier = Modifier.align(
                            if (isPhoneTheaterActive) Alignment.Center else Alignment.TopCenter
                        ),
                        viewportWidth = screenWidthDp,
                        viewportWidthProvider = if (params.continuousFullscreenTransitionEnabled) {
                            null
                        } else {
                            { inlineViewportWidth.value }
                        },
                        alpha = params.inlinePlayerAlpha,
                        scale = params.inlinePlayerScale,
                        isFullscreen = false,
                        contentTopInset = playerTopInset,
                        statusBarBackdrop = statusBarBackdrop,
                    )
                )
            }
        }
        // 入场常驻封面与挂载后的播放面共用一条状态栏背景。
        if (!params.suppressPhoneDetailBodyForDirectPortrait &&
            !params.isFullscreenMode && !params.isPortraitFullscreen && !params.isPipMode
        ) {
            InlineVideoStatusBarBackdrop(
                state = statusBarBackdrop,
                residentCover = residentStatusBarCover,
                openingCover = statusBarOpeningCover,
                darkStatusBarIcons = params.darkStatusBarIcons,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .drawWithContent {
                        val visibleHeight = phoneReturnGeometry.floatingPlayerTopInsetProvider().toPx()
                        clipRect(bottom = visibleHeight.coerceIn(0f, size.height)) {
                            this@drawWithContent.drawContent()
                        }
                    }
                    .graphicsLayer { alpha = params.videoCardDetailChromeAlphaProvider() },
            )
        }
        VideoDetailPhoneReturnCoverChrome(
            miuixVisualAssetsActive = params.miuixVisualAssetsActive,
            miuixLandingState = miuixLandingState,
            videoCardDepthBackgroundState = params.videoCardDepthBackgroundState,
            phoneReturnGeometry = phoneReturnGeometry,
            isCommittedCardReturn = params.isCommittedCardReturn,
            modifier = Modifier.fillMaxSize(),
        )
        if (toolbarStage != CollapsedToolbarStage.Hidden) {
            CollapsedPlayerNavigationBar(
                collapseProgress = layoutCollapseProgress,
                player = params.playerState.player,
                collapse = phonePlayerCollapse.inlinePlayerCollapseState,
                topInset = collapsedSystemBarInset,
                onBack = params.handlePlayerBack,
                onHomeClick = {
                    params.handleTopBarAction(resolveVideoDetailTopBarAction(isHomeButton = true))
                },
                onMoreClick = params.onRequestCollapsedPlayerMore,
                moreMenuSource = params.collapsedPlayerMoreSource,
                modifier = Modifier
                    .matchParentSize()
                    .zIndex(2f),
            )
        }
    }
}

@Composable
private fun VideoDetailPhoneBodyRevealContainer(
    params: VideoDetailPhoneInlineLayoutParams,
    phonePlayerCollapse: VideoDetailPhonePlayerCollapse,
    isPhoneTheaterActive: Boolean,
    phoneTheaterController: TabletTheaterModeController?,
    commentPullToRefreshEnabled: Boolean,
    miuixLandingState: MiuixVideoCardTransitionState,
) {
    val isLeaving = params.useReturningVideoDetailVisualState
    val freezePredictiveBackContent = shouldFreezeVideoDetailSecondaryContentDuringBackGesture(
        isCommittedCardReturn = params.isCommittedCardReturn,
        isExitTransitionInProgress = params.isExitTransitionInProgress,
        predictiveBackFrozen = LocalVideoDetailPredictiveBackFrozen.current,
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .videoDetailBacking(
                if (params.suppressPhoneDetailBodyForDirectPortrait) {
                    Color.Black
                } else {
                    AppSurfaceTokens.background()
                },
                params.wallpaperCardBackingAlpha,
            )
            .drawWithContent {
                val reveal = if (freezePredictiveBackContent) {
                    1f
                } else if (params.entryHeroDriver != null &&
                    params.videoCardDepthBackgroundState.phaseProvider() == VideoCardTransitionBackgroundPhase.OPENING
                ) resolveVideoCardDetailChromeAlpha(
                    params.entryHeroDriver.progressProvider(),
                    VideoCardTransitionBackgroundPhase.OPENING,
                    false,
                    sourceLayout = params.scopedHeroDriver.sourceLayout.takeUnless {
                        params.scopedHeroDriver.sourceChromeSnapshot?.isNowPlayingBar == true
                    },
                ) else params.detailInfoRevealProgress.value.coerceIn(0f, 1f)
                clipRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height * reveal,
                ) {
                    this@drawWithContent.drawContent()
                }
            }
            .graphicsLayer {
                val holdFullyOpaque =
                    params.suppressEnterFadeAfterBackPreview && !params.useReturningVideoDetailVisualState
                val useMorphSecondaryYield =
                    (if (params.scopedHeroDriver.enabled) params.entryOwnsMiuixCardTransition
                    else params.liveReturnMorph || params.detailShellSharedBoundsEnabled) &&
                        !holdFullyOpaque
                if (freezePredictiveBackContent) {
                    alpha = 1f
                    scaleX = 1f
                    scaleY = 1f
                    clip = false
                    translationY = 0f
                } else if (useMorphSecondaryYield) {
                    val frame = resolveVideoCardSecondaryContentVisualFrame(
                        morphDepthProgress = params.videoCardDepthBackgroundState.progressProvider(),
                        phase = params.videoCardDepthBackgroundState.phaseProvider(),
                        isReturnGestureInProgress =
                            params.videoCardDepthBackgroundState.isReturnGestureInProgressProvider() ||
                                params.videoCardDepthBackgroundState.isGestureRestoreInProgressProvider(),
                        motionTier = params.videoCardDepthBackgroundState.motionTierProvider(),
                        sourceLayout = miuixLandingState.sourceLayout,
                        isCommittedCardReturn = params.isCommittedCardReturn,
                        preserveNativeViewport = params.scopedHeroDriver.enabled,
                    )
                    alpha = frame.alpha
                    scaleX = if (params.scopedHeroDriver.enabled) 1f else frame.scale
                    scaleY = if (params.scopedHeroDriver.enabled) 1f else frame.scale
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    clip = frame.handoffProgress > 0.001f
                    translationY = with(params.videoCardTransitionDensity) {
                        (if (params.scopedHeroDriver.enabled) 0f else frame.translationYDp).dp.toPx()
                    }
                } else {
                    alpha = resolveVideoDetailReturnContentAlpha(
                        transitionProgress = params.detailTransitionProgress.value,
                        isCommittedCardReturn = params.isCommittedCardReturn,
                        holdFullyOpaqueAfterBackPreview = holdFullyOpaque,
                        liveReturnMorph = false,
                        isQuickReturn = params.isQuickReturningFromDetail,
                        morphDepthProgress = params.videoCardDepthBackgroundState.progressProvider(),
                    )
                }
            },
    ) {
        VideoDetailPhoneBody(
            currentBvid = params.currentBvid,
            uiState = params.uiState,
            detailContentState = params.detailContentState,
            detailShellSharedBoundsEnabled = params.detailShellSharedBoundsEnabled,
            navigationOwnsEntryMotion = params.navigationOwnsEntryMotion,
            keepLoadedContentForBackPreview = params.keepLoadedContentForBackPreview,
            suppressEnterFadeAfterBackPreview = params.suppressEnterFadeAfterBackPreview,
            isTransitionFinished = params.isTransitionFinished,
            isLeaving = isLeaving,
            deferVideoDetailEntryContent = params.deferVideoDetailEntryContent,
            entryRelatedReady = params.entryRelatedReady,
            headerSettings = params.headerSettings,
            detailRelatedVisibility = params.detailRelatedVisibility,
            suppressPhoneDetailBodyForDirectPortrait = params.suppressPhoneDetailBodyForDirectPortrait,
            detachSecondaryContentForReturn = params.detachSecondaryContentForReturn,
            isPhoneTheaterActive = isPhoneTheaterActive,
            phoneTheaterController = phoneTheaterController,
            onRetry = params.viewModel::retry,
            modifier = Modifier.fillMaxSize(),
        ) { success, detailContentVisible, navigationOwnsContentVisibility, skeletonHandoffReveal, entrySettings ->
            VideoDetailPhoneSuccessContentLayer(
                success = success,
                introListState = params.introListState,
                commentListState = params.commentListState,
                videoContentPagerState = params.videoContentPagerState,
                commentStateHandle = params.commentStateHandle,
                engagementState = params.engagementState,
                androidNativeLiquidGlassEnabled = params.homeSettings.commentBarGlassEnabled,
                commentMemberDecorationsEnabled = params.commentMemberDecorationsEnabled,
                playbackActions = params.playbackActions,
                engagementActions = params.engagementActions,
                commentActions = params.commentActions,
                context = params.context,
                sortPreferenceScope = params.sortPreferenceScope,
                playerState = params.playerState,
                hazeState = params.hazeState,
                relatedContentReady = params.entryRelatedReady,
                onBodyPlaced = { params.entryBodyPlaced.value = true },
                entrySettings = entrySettings,
                detailRelatedVisibility = params.detailRelatedVisibility,
                detailContentVisible = detailContentVisible,
                isLeaving = isLeaving,
                navigationOwnsContentVisibility = navigationOwnsContentVisibility,
                contentReveal = skeletonHandoffReveal,
                shouldShowExternalPlaylistQueueBar = params.shouldShowExternalPlaylistQueueBar,
                selectedVideoContentTabIndex = params.selectedVideoContentTabIndex,
                useTabletLayout = params.useTabletLayout,
                isFullscreenMode = params.isFullscreenMode,
                isPortraitFullscreen = params.isPortraitFullscreen,
                showCommentInput = params.showCommentInput,
                isCommentThreadVisible = params.subReplyVisible,
                commentThreadCoveredBlurProgressProvider = { params.subReplyCoveredBlurProgress },
                showFavoriteFolderDialog = params.showFavoriteFolderDialog,
                downloadProgress = params.downloadProgress,
                danmakuEnabledForDetail = params.effectiveDanmakuEnabledForDetail,
                danmakuManager = params.sharedDanmakuManager,
                isQuickReturnLimitedForSharedElements =
                    params.isReturningFromDetail && params.isQuickReturningFromDetail,
                transitionEnabled = params.detailChildTransitionEnabled,
                sourceRouteForSharedElement = params.sourceRouteForSharedElement,
                isPlayerCollapsed = phonePlayerCollapse.isPlayerCollapsed.value,
                commentPullToRefreshEnabled = commentPullToRefreshEnabled,
                onBgmClick = params.onBgmClick,
                homeUpBadgesVisible = params.homeUpBadgesVisible,
                isVideoPlaying = params.isVideoPlaying,
                onSelectedTabChange = params.presentationState::selectTab,
                openFavoriteFolders = params.openFavoriteFolders,
                navigateToUserSpaceFromVideo = params.navigateToUserSpaceFromVideo,
                navigateToRelatedVideo = params.navigateToRelatedVideo,
                openCommentUrl = params.openCommentUrl,
                onSearchKeywordClick = params.navigateToSearchKeywordFromVideo,
                onOpenBilibiliLink = params.onOpenBilibiliLink,
                externalPlaylistQueueTitle = params.externalPlaylistQueueTitle,
                playlistItems = params.playlistItems,
                onShowExternalPlaylistQueueSheet = params.onShowExternalPlaylistQueueSheet,
            )
        }
    }
}
