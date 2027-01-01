package com.android.purebilibili.feature.video.screen

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.zIndex
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.components.AppGlassMenuSource
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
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
 * 手机单列非物理遮挡铰链场景下，内联与横屏全屏 / PiP 共用同一父容器内的播放器宿主，
 * 进出全屏仅切换布局约束而不跨父节点搬运 AndroidView，彻底避免 TextureView/SurfaceView detach 断流。
 * 平板分栏与物理遮挡铰链分屏继续由顶层全屏宿主接管。
 */
internal fun shouldHostPhoneFullscreenInSameParent(
    retainedInlineUseTabletLayout: Boolean,
    fullscreenOccludingHingePresent: Boolean,
): Boolean = !retainedInlineUseTabletLayout && !fullscreenOccludingHingePresent

private object PhoneDetailStageSlot {
    const val PLAYER = "phone_detail_player"
    const val BACKDROP = "phone_detail_backdrop"
    const val BODY = "phone_detail_body"
}

/**
 * 手机单列布局：在同一个父 Layout 下统一摆放播放器、过渡黑幕与正文区。
 * - 非全屏：先测播放器实际高度（含折叠与下拉缩放），再将正文紧贴摆放于播放器下缘（同帧零缝隙），
 *   过渡黑幕铺满全屏但不挤占播放器高度（修复此前在 Column 中 fillMaxSize 黑幕把播放器压为 0px 的缺陷）。
 * - 同父容器全屏/PiP：播放器直接按整窗 fixed 约束测量，永不脱离原父节点；
 *   正文区在 [suspendBody] 为 true 时完全跳过测量与放置。
 */
@Composable
private fun PhoneVideoDetailStageLayout(
    fullscreenPlayerFillParent: Boolean,
    suspendBody: Boolean,
    elevatePlayer: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val lastInlinePlayerHeightPx = remember { IntArray(1) }
    Layout(
        content = content,
        modifier = modifier,
    ) { measurables, constraints ->
        val maxW = constraints.maxWidth.coerceAtLeast(0)
        val maxH = constraints.maxHeight.coerceAtLeast(0)
        val playerMeasurable = measurables.firstOrNull { it.layoutId == PhoneDetailStageSlot.PLAYER }
        val backdropMeasurable = measurables.firstOrNull { it.layoutId == PhoneDetailStageSlot.BACKDROP }
        val bodyMeasurable = measurables.firstOrNull { it.layoutId == PhoneDetailStageSlot.BODY }

        val playerConstraints = if (fullscreenPlayerFillParent) {
            Constraints.fixed(maxW, maxH)
        } else {
            constraints.copy(minWidth = maxW, maxWidth = maxW, minHeight = 0, maxHeight = maxH)
        }
        val playerPlaceable = playerMeasurable?.measure(playerConstraints)
        if (!fullscreenPlayerFillParent) {
            lastInlinePlayerHeightPx[0] = playerPlaceable?.height ?: 0
        }
        val backdropPlaceable = backdropMeasurable?.measure(Constraints.fixed(maxW, maxH))
        val bodyTopY = if (fullscreenPlayerFillParent) {
            lastInlinePlayerHeightPx[0].coerceIn(0, maxH)
        } else {
            (playerPlaceable?.height ?: 0).coerceIn(0, maxH)
        }
        val bodyPlaceable = if (suspendBody || bodyMeasurable == null) {
            null
        } else {
            bodyMeasurable.measure(Constraints.fixed(maxW, (maxH - bodyTopY).coerceAtLeast(0)))
        }

        layout(maxW, maxH) {
            bodyPlaceable?.placeRelative(x = 0, y = bodyTopY, zIndex = 0f)
            backdropPlaceable?.placeRelative(x = 0, y = 0, zIndex = 1f)
            playerPlaceable?.placeRelative(
                x = 0,
                y = 0,
                zIndex = if (fullscreenPlayerFillParent || elevatePlayer) 2f else 0f,
            )
        }
    }
}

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
    val phoneFullscreenInSameParentActive: Boolean = false,
    val isLandscape: Boolean,
    val isPortraitFullscreen: Boolean,
    val isPipMode: Boolean,
    val useTabletLayout: Boolean,
    val portraitFullscreenGeometry: PortraitInWindowFullscreenGeometry? = null,
    val portraitFullscreenMotion: PortraitInWindowFullscreenMotionState? = null,
    val phoneLandscapeRotationState: PhoneInWindowLandscapeRotationState? = null,
    val largeScreenGeometry: LargeScreenVideoTransitionGeometry? = null,
    val largeScreenFullscreenMotion: LargeScreenInWindowFullscreenMotionState? = null,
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
    val fullscreenPlayerUnitState: State<Float> = inlinePlayerAlpha,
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

    val phoneFullscreenInSameParentActive = params.phoneFullscreenInSameParentActive
    val suspendPhoneBodyForFullscreen = params.largeScreenFullscreenMotion
        ?.shouldSuspendInlineTree(fullscreenHostMounted = phoneFullscreenInSameParentActive)
        ?: phoneFullscreenInSameParentActive
    val collapseMotionSupport = LocalContinuousPlayerCollapseMotionSupport.current
    val reducedMotionForTransition = LocalSystemReduceMotion.current
    val stageFullscreenPlayerHeight = if (params.isFullscreenMode) {
        screenHeightDp.coerceAtLeast(1.dp)
    } else {
        screenWidthDp.coerceAtLeast(1.dp)
    }
    val stageFullscreenHeightPx = with(params.videoCardTransitionDensity) { stageFullscreenPlayerHeight.toPx() }
    val stageInlineHeightPx = with(params.videoCardTransitionDensity) {
        (phonePlayerCollapse.expandedViewportHeight + playerTopInset).toPx()
    }
    val elevatePlayerForPortraitExit = params.portraitFullscreenMotion?.let { motion ->
        motion.isMorphing || (motion.previousPortraitFullscreen == true && !params.isPortraitFullscreen)
    } == true
    val elevatePlayerForLandscapeCollapse = params.continuousFullscreenTransitionEnabled &&
        params.isContinuousPlayerMorphing &&
        !reducedMotionForTransition &&
        collapseMotionSupport?.surfaceTransformSupported == true
    val elevatePlayerForLandscapeEnter = params.phoneLandscapeRotationState?.isActive == true
    val elevatePlayerForSingleColumnInWindowExit =
        params.largeScreenFullscreenMotion?.isExitingOrPendingExit() == true
    val elevateInlinePlayer = elevatePlayerForPortraitExit ||
        elevatePlayerForLandscapeCollapse ||
        elevatePlayerForLandscapeEnter ||
        elevatePlayerForSingleColumnInWindowExit

    PhoneVideoDetailStageLayout(
        fullscreenPlayerFillParent = phoneFullscreenInSameParentActive,
        suspendBody = suspendPhoneBodyForFullscreen,
        elevatePlayer = elevateInlinePlayer,
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!phoneFullscreenInSameParentActive && freeDragNestedScrollObserver != null) {
                    Modifier.nestedScroll(freeDragNestedScrollObserver)
                } else {
                    Modifier
                }
            )
            .then(
                if (!phoneFullscreenInSameParentActive) {
                    Modifier.nestedScroll(nestedScrollConnection)
                } else {
                    Modifier
                }
            ),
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
                region.allowBottomSwipeUp = freeDragPageAllowed
            }
        }
        DisposableEffect(videoFreeDragRegion) {
            onDispose { videoFreeDragRegion?.clear() }
        }

        val phoneTheaterModePreferred = params.headerSettings?.phoneTheaterMode == true
        val showPhoneTheaterButton = params.headerSettings?.showPhoneTheaterButton != false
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
            showPhoneTheaterButton,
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
                    showToggleButton = showPhoneTheaterButton,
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
            phoneFullscreenInSameParentActive = phoneFullscreenInSameParentActive,
            elevatePlayerForLandscapeEnter = elevatePlayerForLandscapeEnter,
            elevatePlayerForLandscapeCollapse = elevatePlayerForLandscapeCollapse,
            modifier = Modifier.layoutId(PhoneDetailStageSlot.PLAYER),
        )

        if (!phoneFullscreenInSameParentActive &&
            (
                elevatePlayerForPortraitExit ||
                    elevatePlayerForLandscapeCollapse ||
                    elevatePlayerForLandscapeEnter ||
                    elevatePlayerForSingleColumnInWindowExit
                )
        ) {
            Box(
                modifier = Modifier
                    .layoutId(PhoneDetailStageSlot.BACKDROP)
                    .fillMaxSize()
                    .graphicsLayer {
                        val portraitAlpha = if (elevatePlayerForPortraitExit) {
                            params.portraitFullscreenMotion.exitBackdropAlpha()
                        } else 0f
                        val collapseAlpha = if (elevatePlayerForLandscapeCollapse) {
                            resolveContinuousPlayerCollapseLayerFrame(
                                progress = params.continuousPlayerProgress.value,
                                inlineHeightPx = stageInlineHeightPx,
                                fullscreenHeightPx = stageFullscreenHeightPx,
                                reducedMotion = reducedMotionForTransition,
                                surfaceTransformSupported = collapseMotionSupport.surfaceTransformSupported,
                            ).backdropAlpha
                        } else 0f
                        val enterAlpha = params.phoneLandscapeRotationState?.takeIf { it.isActive }?.let { state ->
                            resolvePhoneLandscapeRotationFrame(
                                inlineBounds = state.frozenInlineBounds,
                                windowSize = state.frozenWindowSize,
                                progress = state.progress.value,
                                targetDegrees = state.targetDegrees,
                                reducedMotion = reducedMotionForTransition,
                                inlineTopInsetPx = state.frozenInlineTopInsetPx,
                                videoAspect = state.frozenVideoAspect,
                            ).backdropAlpha
                        } ?: 0f
                        val singleColumnExitAlpha = if (elevatePlayerForSingleColumnInWindowExit) {
                            params.largeScreenFullscreenMotion.exitBackdropAlpha()
                        } else 0f
                        alpha = maxOf(portraitAlpha, collapseAlpha, enterAlpha, singleColumnExitAlpha)
                    }
                    .background(Color.Black),
            )
        }

        CompositionLocalProvider(
            LocalPageImageLoadingAllowed provides
                (LocalPageImageLoadingAllowed.current && !phoneFullscreenInSameParentActive),
            LocalVisualWorkAllowed provides
                (LocalVisualWorkAllowed.current && !phoneFullscreenInSameParentActive),
            LocalChromeBackdropRecordingAllowed provides
                (LocalChromeBackdropRecordingAllowed.current && !phoneFullscreenInSameParentActive),
        ) {
            VideoDetailPhoneBodyRevealContainer(
                params = params,
                phonePlayerCollapse = phonePlayerCollapse,
                playerTopInset = playerTopInset,
                screenWidthDp = screenWidthDp,
                screenHeightDp = screenHeightDp,
                isPhoneTheaterActive = isPhoneTheaterActive,
                phoneTheaterController = phoneTheaterController,
                commentPullToRefreshEnabled = commentPullToRefreshEnabled,
                miuixLandingState = miuixLandingState,
                modifier = Modifier
                    .layoutId(PhoneDetailStageSlot.BODY)
                    .then(
                        if (phoneFullscreenInSameParentActive) Modifier.clearAndSetSemantics { }
                        else Modifier
                    ),
            )
        }
    }

    if (!phoneFullscreenInSameParentActive) {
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
    phoneFullscreenInSameParentActive: Boolean,
    elevatePlayerForLandscapeEnter: Boolean,
    elevatePlayerForLandscapeCollapse: Boolean,
    modifier: Modifier = Modifier,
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

    // 路线 A：视频详情与来源卡的一镜到底由 SettingsSharedContainerTransition 确定性图层容器唯一接管，
    // 不再订阅空置的 SharedTransitionScope / AnimatedVisibilityScope，也不再挂载未生效的 cover sharedBounds。
    val playerContainerModifier: Modifier = Modifier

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

    val collapseMotionSupport = LocalContinuousPlayerCollapseMotionSupport.current
    val resolvedInlineTopInsetPx = if (!params.useOfficialInlinePortraitDetailExperience) {
        with(params.videoCardTransitionDensity) { playerTopInset.toPx() }
    } else 0f
    SideEffect {
        collapseMotionSupport?.inlineTopInsetPx = resolvedInlineTopInsetPx
    }
    val reducedMotionForCollapse = LocalSystemReduceMotion.current
    val fullscreenHeightPx = with(params.videoCardTransitionDensity) { fullscreenPlayerHeight.toPx() }
    val fullscreenViewportWidthState = remember { mutableStateOf(screenWidthDp) }
    SideEffect {
        if (!phoneFullscreenInSameParentActive &&
            abs(fullscreenViewportWidthState.value.value - screenWidthDp.value) > 0.5f
        ) {
            fullscreenViewportWidthState.value = screenWidthDp
        }
    }

    PlayerAmbientLayout(
        modifier = modifier.then(
            if (phoneFullscreenInSameParentActive) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
        ),
        fullscreen = params.isFullscreenMode || phoneFullscreenInSameParentActive,
        playerModifier = if (phoneFullscreenInSameParentActive) {
            Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    if (size.width > 0) {
                        val measuredWidth = with(params.videoCardTransitionDensity) { size.width.toDp() }
                        if (abs(measuredWidth.value - fullscreenViewportWidthState.value.value) > 0.5f) {
                            fullscreenViewportWidthState.value = measuredWidth
                        }
                    }
                }
                .then(
                    if (params.largeScreenFullscreenMotion != null && params.largeScreenGeometry != null) {
                        Modifier.largeScreenFullscreenEnterLayer(
                            state = params.largeScreenFullscreenMotion,
                            inlineBoundsProvider = { params.largeScreenGeometry.playerBoundsInRoot },
                        )
                    } else {
                        Modifier
                    }
                )
        } else {
            playerContainerModifier
                .fillMaxWidth()
                .then(
                    if (phonePlayerCollapse.hidePausedPlayerForComments &&
                        !expandPlayerForSharedReturn &&
                        !elevatePlayerForLandscapeEnter
                    ) {
                        Modifier.clipToBounds()
                    } else {
                        Modifier
                    }
                )
                .continuousPlayerViewportHeight(
                    progressProvider = { params.continuousPlayerProgress.value },
                    inlineHeightProvider = { inlinePlayerHeight.value },
                    fullscreenHeight = fullscreenPlayerHeight,
                    // 退出横屏收起改为纯 GPU graphicsLayer（零逐帧 Re-measure/Re-layout），高度固定为最终内联槽位。
                    enabled = false,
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
                .continuousPlayerCollapseLayer(
                    progressProvider = {
                        if (params.continuousFullscreenTransitionEnabled && params.isContinuousPlayerMorphing) {
                            params.continuousPlayerProgress.value
                        } else 0f
                    },
                    fullscreenHeightProvider = { fullscreenHeightPx },
                    reducedMotionProvider = { reducedMotionForCollapse },
                    surfaceTransformSupportedProvider = {
                        collapseMotionSupport?.surfaceTransformSupported == true
                    },
                )
                .then(
                    if (params.phoneLandscapeRotationState != null) {
                        Modifier.phoneLandscapeRotationLayer(
                            state = params.phoneLandscapeRotationState,
                            reducedMotionProvider = { reducedMotionForCollapse },
                        )
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (params.portraitFullscreenMotion != null && params.portraitFullscreenGeometry != null) {
                        Modifier.portraitFullscreenExitLayer(
                            state = params.portraitFullscreenMotion,
                            inlineBoundsProvider = { params.portraitFullscreenGeometry.playerBoundsInRoot },
                            windowSizeProvider = { params.portraitFullscreenGeometry.rootSize },
                        )
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (params.largeScreenFullscreenMotion != null && params.largeScreenGeometry != null) {
                        Modifier.largeScreenFullscreenExitLayer(
                            state = params.largeScreenFullscreenMotion,
                            inlineBoundsProvider = { params.largeScreenGeometry.playerBoundsInRoot },
                            windowSizeProvider = { params.largeScreenGeometry.rootSize },
                        )
                    } else {
                        Modifier
                    }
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
                        ) || params.portraitFullscreenMotion?.isMorphing == true ||
                            params.largeScreenFullscreenMotion?.isMorphingOrPending == true ||
                            params.phoneLandscapeRotationState?.isActive == true
                    },
                ) { layoutCoordinates ->
                    if (!params.isFullscreenMode && !params.isPortraitFullscreen && !params.isPipMode) {
                        params.portraitFullscreenGeometry?.recordPlayer(layoutCoordinates)
                        params.largeScreenGeometry?.recordPlayer(layoutCoordinates)
                    }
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
                }
        },
    ) {
        // 播放器宿主始终固定在子槽位 0，全屏/内联切换不移出父节点也不触发位次变化。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!phoneFullscreenInSameParentActive && covered) Modifier.clearAndSetSemantics { } else Modifier)
                .then(
                    if (!phoneFullscreenInSameParentActive) {
                        Modifier
                            .videoDetailPhoneReturnPlayerLayout(phoneReturnGeometry)
                            .videoDetailTopOverscrollZoom(topOverscrollZoomState)
                    } else {
                        Modifier
                    }
                )
                .zIndex(0f)
                .graphicsLayer {
                    alpha = if (phoneFullscreenInSameParentActive) {
                        1f
                    } else {
                        returnMediaFrameProvider().playerAlpha * phoneReturnGeometry.nowPlayingMediaAlphaProvider()
                    }
                },
        ) {
            CompositionLocalProvider(
                LocalTabletTheaterModeController provides phoneTheaterController,
                LocalInlinePlayerCovered provides (!phoneFullscreenInSameParentActive && covered),
            ) {
                params.continuousPlayerContent(
                    if (phoneFullscreenInSameParentActive) {
                        ContinuousPlayerHostLayout(
                            modifier = Modifier.fillMaxSize(),
                            viewportWidth = screenWidthDp,
                            viewportWidthProvider = { fullscreenViewportWidthState.value },
                            alpha = params.fullscreenPlayerUnitState,
                            scale = params.fullscreenPlayerUnitState,
                            isFullscreen = true,
                            contentTopInset = 0.dp,
                            statusBarBackdrop = null,
                        )
                    } else {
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
                    }
                )
            }
        }
        if (!phoneFullscreenInSameParentActive) {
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
        }
        // 入场常驻封面与挂载后的播放面共用一条状态栏背景；横屏旋转进出过渡期隐藏，防止模糊条随视频歪转。
        if (!phoneFullscreenInSameParentActive &&
            !params.suppressPhoneDetailBodyForDirectPortrait &&
            !params.isFullscreenMode && !params.isPortraitFullscreen && !params.isPipMode &&
            !elevatePlayerForLandscapeEnter && !elevatePlayerForLandscapeCollapse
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
        if (!phoneFullscreenInSameParentActive) {
            VideoDetailPhoneReturnCoverChrome(
                miuixVisualAssetsActive = params.miuixVisualAssetsActive,
                miuixLandingState = miuixLandingState,
                videoCardDepthBackgroundState = params.videoCardDepthBackgroundState,
                phoneReturnGeometry = phoneReturnGeometry,
                isCommittedCardReturn = params.isCommittedCardReturn,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (!phoneFullscreenInSameParentActive && toolbarStage != CollapsedToolbarStage.Hidden) {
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
    playerTopInset: Dp,
    screenWidthDp: Dp,
    screenHeightDp: Dp,
    isPhoneTheaterActive: Boolean,
    phoneTheaterController: TabletTheaterModeController?,
    commentPullToRefreshEnabled: Boolean,
    miuixLandingState: MiuixVideoCardTransitionState,
    modifier: Modifier = Modifier,
) {
    val isLeaving = params.useReturningVideoDetailVisualState
    val collapseMotionSupport = LocalContinuousPlayerCollapseMotionSupport.current
    val reducedMotionForCollapse = LocalSystemReduceMotion.current
    val fullscreenPlayerHeight = if (params.isFullscreenMode) {
        screenHeightDp.coerceAtLeast(1.dp)
    } else {
        screenWidthDp.coerceAtLeast(1.dp)
    }
    val fullscreenHeightPx = with(params.videoCardTransitionDensity) { fullscreenPlayerHeight.toPx() }
    val inlineHeightPx = with(params.videoCardTransitionDensity) {
        (phonePlayerCollapse.expandedViewportHeight + playerTopInset).toPx()
    }
    val freezePredictiveBackContent = shouldFreezeVideoDetailSecondaryContentDuringBackGesture(
        isCommittedCardReturn = params.isCommittedCardReturn,
        isExitTransitionInProgress = params.isExitTransitionInProgress,
        predictiveBackFrozen = LocalVideoDetailPredictiveBackFrozen.current,
    )
    Box(
        modifier = modifier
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
                val portraitExitChromeAlpha = params.portraitFullscreenMotion?.exitChromeAlpha() ?: 1f
                val landscapeCollapseChromeAlpha = if (
                    params.continuousFullscreenTransitionEnabled && params.isContinuousPlayerMorphing
                ) {
                    resolveContinuousPlayerCollapseLayerFrame(
                        progress = params.continuousPlayerProgress.value,
                        inlineHeightPx = inlineHeightPx,
                        fullscreenHeightPx = fullscreenHeightPx,
                        reducedMotion = reducedMotionForCollapse,
                        surfaceTransformSupported = collapseMotionSupport?.surfaceTransformSupported == true,
                    ).chromeAlpha
                } else 1f
                val landscapeEnterChromeAlpha = params.phoneLandscapeRotationState?.takeIf { it.isActive }?.let { state ->
                    resolvePhoneLandscapeRotationFrame(
                        inlineBounds = state.frozenInlineBounds,
                        windowSize = state.frozenWindowSize,
                        progress = state.progress.value,
                        targetDegrees = state.targetDegrees,
                        reducedMotion = reducedMotionForCollapse,
                        inlineTopInsetPx = state.frozenInlineTopInsetPx,
                        videoAspect = state.frozenVideoAspect,
                    ).chromeAlpha
                } ?: 1f
                val singleColumnInWindowExitChromeAlpha =
                    params.largeScreenFullscreenMotion?.exitChromeAlpha() ?: 1f
                val exitChromeAlpha = minOf(
                    portraitExitChromeAlpha,
                    landscapeCollapseChromeAlpha,
                    landscapeEnterChromeAlpha,
                    singleColumnInWindowExitChromeAlpha,
                )
                if (freezePredictiveBackContent) {
                    alpha = exitChromeAlpha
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
                    alpha = frame.alpha * exitChromeAlpha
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
                    ) * exitChromeAlpha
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
