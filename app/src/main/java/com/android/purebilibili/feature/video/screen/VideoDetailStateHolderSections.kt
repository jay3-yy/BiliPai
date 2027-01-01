package com.android.purebilibili.feature.video.screen

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.AccountSessionStore
import com.android.purebilibili.core.store.FullscreenMode
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.motion.softLandingSpring
import com.android.purebilibili.core.ui.resolveFilledButtonContainerColor
import com.android.purebilibili.core.ui.resolveFilledButtonContentColor
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.PlayerRotationSensitivity
import com.android.purebilibili.data.model.VideoLoadError
import com.android.purebilibili.data.model.response.BgmInfo
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.player.PlaylistManager
import com.android.purebilibili.feature.video.player.twoPanePlayerKeyboardFallback
import kotlinx.coroutines.launch
import com.android.purebilibili.feature.video.progress.PbpProgressData
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.ui.components.VideoInlineSubReplyDetailContent
import com.android.purebilibili.feature.video.ui.overlay.resolveLandscapeEndDrawerLayoutPolicy
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.feature.video.viewmodel.CommentUiState
import com.android.purebilibili.feature.video.viewmodel.SubReplyUiState
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.feature.video.viewmodel.resolveReplyCount
import com.android.purebilibili.core.ui.AppStatusPillBus

/**
 * 拆出视频详情页自动旋转监听、错误态视图、横屏评论侧栏与平板布局分发，
 * 避免 VideoDetailScreenStateHolder 突破 ART 16,384 DEX 指令上限导致 AOT 退化。
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun VideoDetailPhoneAutoRotateEffects(
    context: Context,
    activity: Activity?,
    appOrientationPolicy: com.android.purebilibili.core.store.AppOrientationPolicy,
    sensorAutoRotateEnabled: Boolean,
    systemAutoRotateEnabled: Boolean,
    isFullscreenMode: Boolean,
    fullscreenMode: FullscreenMode,
    useTabletLayout: Boolean,
    orientationPolicyDevice: Boolean,
    isOrientationDrivenFullscreen: Boolean,
    manualPortraitHoldActive: Boolean,
    onReleaseManualPortraitHold: () -> Unit,
    isActivityInMultiWindowMode: Boolean,
    isPipMode: Boolean,
    isPortraitFullscreen: Boolean,
    displayContext: AppDisplayContext,
    isFullscreenPlayerLocked: Boolean,
    orientationRequestsAllowed: Boolean,
    latestOrientationRequestsAllowed: State<Boolean>,
    userRequestedFullscreen: Boolean,
    onClearUserRequestedFullscreen: () -> Unit,
    landscapeHoldEnabled: Boolean,
    rotationSensitivity: PlayerRotationSensitivity,
    lastLandscapeAppliedAtMsState: MutableState<Long?>,
    lastPortraitAppliedAtMsState: MutableState<Long?>,
) {
    PhoneAutoRotateSensorEffect(
        appOrientationPolicy = appOrientationPolicy,
        activity = activity,
        displayContext = displayContext,
        enabled = orientationRequestsAllowed &&
            latestOrientationRequestsAllowed.value &&
            !isFullscreenPlayerLocked,
        autoRotateEnabled = sensorAutoRotateEnabled,
        systemAutoRotateEnabled = systemAutoRotateEnabled,
        isOrientationDrivenFullscreen = isOrientationDrivenFullscreen && orientationPolicyDevice,
        fullscreenMode = fullscreenMode,
        isFullscreenMode = isFullscreenMode,
        manualFullscreenRequested = userRequestedFullscreen,
        manualPortraitHoldActive = manualPortraitHoldActive,
        isInMultiWindowMode = isActivityInMultiWindowMode,
        isInPictureInPictureMode = isPipMode,
        isPortraitFullscreen = isPortraitFullscreen,
        landscapeHoldEnabled = landscapeHoldEnabled,
        rotationSensitivity = rotationSensitivity,
        onReleaseManualPortraitHold = onReleaseManualPortraitHold,
        onClearManualFullscreenRequest = onClearUserRequestedFullscreen,
        lastLandscapeAppliedAtMsState = lastLandscapeAppliedAtMsState,
        lastPortraitAppliedAtMsState = lastPortraitAppliedAtMsState,
    )
}

@Composable
internal fun BoxScope.VideoDetailLandscapeCommentPanelHost(
    success: VideoPlaybackUiState.Success,
    playerState: VideoPlayerState,
    commentStateHandle: State<CommentUiState>,
    subReplyStateHandle: State<SubReplyUiState>,
    landscapeCommentListState: LazyListState,
    commentMemberDecorationsEnabled: Boolean,
    commentActions: VideoDetailCommentActions,
    playbackActions: VideoDetailPlaybackActions,
    navigateToUserSpaceFromVideo: (Long) -> Unit,
    openCommentUrl: (String) -> Unit,
    isOnLeft: Boolean,
    closeProgress: MutableFloatState,
    screenWidthDp: Int,
    onDismiss: () -> Unit,
    onSwitchSide: () -> Unit,
) {
    VideoDetailCommentStateScope(commentStateHandle, subReplyStateHandle) { commentState, subReplyState ->
        LandscapeCommentPanel(
            info = success.info,
            listState = landscapeCommentListState,
            replies = commentState.replies,
            replyCount = commentState.resolveReplyCount(
                subject = com.android.purebilibili.feature.video.viewmodel.CommentSubjectKey(success.info.aid),
                detailCount = success.info.stat.knownReplyCount,
            ),
            emoteMap = success.emoteMap,
            isRepliesLoading = commentState.isRepliesLoading,
            isRepliesRefreshing = commentState.isRepliesRefreshing,
            repliesError = commentState.repliesError,
            isRepliesEnd = commentState.isRepliesEnd,
            videoTags = success.videoTags,
            paginationPage = commentState.nextPage,
            pinnedReplyIds = commentState.pinnedReplyIds,
            voteCard = commentState.voteCard,
            pageControl = commentState.pageControl,
            sortMode = commentState.sortMode,
            currentMid = commentState.currentMid,
            showUpFlag = commentState.showUpFlag,
            showIdentityDecorations = commentMemberDecorationsEnabled,
            dissolvingIds = commentState.dissolvingIds,
            likedComments = commentState.likedComments,
            onSortModeChange = commentActions.setSortMode,
            onUpClick = navigateToUserSpaceFromVideo,
            onSubReplyClick = commentActions.openSubReply,
            onRootCommentClick = playbackActions.openRootCommentComposer,
            onCommentReplyClick = playbackActions.replyTo,
            onLoadMoreReplies = commentActions.loadComments,
            onRefreshReplies = commentActions.refreshComments,
            onDeleteComment = commentActions.deleteComment,
            onDissolveStart = commentActions.startDissolve,
            onCommentLike = commentActions.likeComment,
            onCommentHate = commentActions.hateComment,
            hatedComments = commentState.hatedComments,
            onCommentUrlClick = openCommentUrl,
            onReportComment = commentActions.reportComment,
            onToggleTopComment = commentActions.toggleTopComment,
            onCheckCommentFraud = commentActions.checkCommentFraud,
            onTimestampClick = { position -> seekPlayerFromUserAction(playerState.player, position) },
            onDismiss = onDismiss,
            onSwitchSide = onSwitchSide,
            isOnLeft = isOnLeft,
            closeProgress = closeProgress,
            drawerWidth = resolveLandscapeEndDrawerLayoutPolicy(screenWidthDp).drawerWidthDp.dp,
            threadContent = if (subReplyState.visible) {
                { onImagePreview ->
                    VideoInlineSubReplyDetailContent(
                        state = subReplyState,
                        commentState = commentState,
                        emoteMap = success.emoteMap,
                        maxTimestampMs = success.videoDurationMs.takeIf { it > 0L },
                        onLoadMore = commentActions.loadMoreSubReplies,
                        onRefresh = commentActions.refreshSubReplies,
                        onSortModeChange = commentActions.setSubReplySortMode,
                        onDismiss = commentActions.closeSubReply,
                        onRootCommentClick = playbackActions.openRootCommentComposer,
                        onTimestampClick = { positionMs ->
                            seekPlayerFromUserAction(playerState.player, positionMs)
                            commentActions.closeSubReply()
                        },
                        onImagePreview = onImagePreview,
                        onReplyClick = playbackActions.replyTo,
                        onConversationClick = commentActions.openSubReplyConversation,
                        onConversationBack = commentActions.closeSubReplyConversation,
                        onDissolveStart = commentActions.startSubDissolve,
                        onDeleteComment = commentActions.deleteSubComment,
                        onCheckCommentFraud = commentActions.checkCommentFraud,
                        onCommentLike = commentActions.likeComment,
                        onCommentHate = commentActions.hateComment,
                        onReportComment = commentActions.reportComment,
                        onToggleTopComment = commentActions.toggleTopComment,
                        onUrlClick = openCommentUrl,
                        showIdentityDecorations = commentMemberDecorationsEnabled,
                        onAvatarClick = { mid ->
                            mid.toLongOrNull()?.let(navigateToUserSpaceFromVideo) ?: Unit
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                null
            },
            modifier = Modifier
                .align(if (isOnLeft) Alignment.CenterStart else Alignment.CenterEnd)
                .fillMaxHeight(),
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun VideoDetailTabletLayoutHost(
    scroll: TabletDetailScroll,
    shouldAvoidHinge: Boolean,
    playerState: VideoPlayerState,
    uiState: VideoPlaybackUiState,
    detailContentState: VideoPlaybackUiState.Success?,
    commentStateHandle: State<CommentUiState>,
    engagementState: VideoEngagementUiState,
    subReplyStateHandle: State<SubReplyUiState>,
    downloadProgress: State<Float>,
    commentMemberDecorationsEnabled: Boolean,
    playbackActions: VideoDetailPlaybackActions,
    engagementActions: VideoDetailEngagementActions,
    commentActions: VideoDetailCommentActions,
    configuration: Configuration,
    isVerticalVideo: Boolean,
    sleepTimerMinutes: Int?,
    viewPoints: List<ViewPoint>,
    pbpProgressData: PbpProgressData?,
    bvid: String,
    danmakuManager: DanmakuManager,
    coverUrl: String,
    onBack: () -> Unit,
    onUpClick: (Long) -> Unit,
    onNavigateToAudioMode: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onPortraitFullscreen: () -> Unit,
    isInPipMode: Boolean,
    onPipClick: () -> Unit,
    isPortraitFullscreen: Boolean,
    onHomeClick: () -> Unit,
    currentCodec: String,
    onCodecChange: (String) -> Unit,
    currentSecondCodec: String,
    onSecondCodecChange: (String) -> Unit,
    currentAudioQuality: Int,
    onAudioQualityChange: (Int) -> Unit,
    transitionEnabled: Boolean,
    onRelatedVideoClick: (String, Bundle?) -> Unit,
    onBgmClick: (BgmInfo) -> Unit,
    showUpBadge: Boolean,
    onSearchKeywordClick: (String) -> Unit,
    onOpenBilibiliLink: ((String) -> Unit)?,
    currentPlayMode: PlayMode,
    forceCoverOnlyOnReturn: Boolean,
    predictiveBackCancelRecoveryGeneration: Int,
    liveSurfaceCardTransitionEnabled: Boolean,
    isPlayerSurfaceReady: Boolean,
    primaryContentReady: Boolean,
    commentsContentReady: Boolean,
    relatedContentReady: Boolean,
    headerSettings: SettingsManager.VideoDetailHeaderSettings?,
    videoNoteDefaultCollapsed: Boolean,
    externalQueueTitle: String,
    externalQueueContent: (@Composable () -> Unit)?,
    playerContent: (@Composable (Modifier) -> Unit)?,
    transitionChromeAlphaProvider: () -> Float,
    transitionBackdropAlphaProvider: () -> Float = { 0f },
    wallpaperCardBackingAlpha: (() -> Float)?,
) {
    val animatePosturePlayerBounds = !LocalSystemReduceMotion.current &&
        LocalAppThemeConfig.current.uiEntranceAnimationEnabled &&
        !isInPipMode &&
        !forceCoverOnlyOnReturn &&
        primaryContentReady
    // 一旦经历过半折铰链避让态（TabletVideoLayout 卸载了 sharedBounds），展开切回
    // LargeScreenVideoLayout 时不再重挂 sharedBounds，防止与首页卡片重匹配闪现封面。
    var hasEnteredHingePartition by remember(bvid) { mutableStateOf(shouldAvoidHinge) }
    androidx.compose.runtime.SideEffect {
        if (shouldAvoidHinge && !hasEnteredHingePartition) {
            hasEnteredHingePartition = true
        }
    }
    val allowLargeScreenCoverSharedBounds = !hasEnteredHingePartition && !shouldAvoidHinge
    val latestPlayerContent by rememberUpdatedState(playerContent)

    // 避免 BoxWithConstraints（SubcomposeLayout）包裹 movableContentOf：进出全屏或
    // 半折↔全展交接时若跨越子组合边界，会触发 AndroidView.onRelease 重建播放器 Surface。
    val density = LocalDensity.current
    val windowSizeClass = LocalWindowSizeClass.current
    val topInsets = WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top)
    val initialTopInsetDp = if (shouldAvoidHinge) {
        0f
    } else {
        with(density) { topInsets.getTop(density).toDp().value }
    }
    val fallbackWidthDp = windowSizeClass.widthDp.value.takeIf { it > 0f }
        ?: configuration.screenWidthDp.toFloat()
    val fallbackHeightDp = (
        (windowSizeClass.heightDp.value.takeIf { it > 0f } ?: configuration.screenHeightDp.toFloat()) -
            initialTopInsetDp
        ).coerceAtLeast(1f)
    var hostSizePx by remember { mutableStateOf(IntSize.Zero) }
    val resolvedWidthDp = if (hostSizePx.width > 0) {
        with(density) { hostSizePx.width.toDp().value }
    } else {
        fallbackWidthDp
    }
    val resolvedHeightDp = if (hostSizePx.height > 0) {
        with(density) { hostSizePx.height.toDp().value }
    } else {
        fallbackHeightDp
    }
    // 上下布局的播放器高度直接跟随手指，避免姿态切换动画再次插值。
    val stackedViewport = !shouldAvoidHinge && remember(resolvedWidthDp, resolvedHeightDp, isVerticalVideo) {
        resolveLargeScreenVideoMetrics(
            resolvedWidthDp, resolvedHeightDp, isVerticalVideo, enableVerticalExpand = true,
        ).mode == LargeScreenVideoLayoutMode.AlmostSquare
    }
    val latestAnimateBounds by rememberUpdatedState(animatePosturePlayerBounds && !stackedViewport)
    val hostContext = LocalContext.current
    val fallbackScope = rememberCoroutineScope()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .videoDetailTransitionSurface(
                androidx.compose.ui.graphics.Color.Black,
                transitionBackdropAlphaProvider,
            )
            .then(if (shouldAvoidHinge) Modifier else Modifier.windowInsetsPadding(topInsets))
            .twoPanePlayerKeyboardFallback(
                player = playerState.player,
                isInPipMode = isInPipMode,
                onToggleFullscreen = onToggleFullscreen,
                onToggleDanmaku = {
                    val newState = !danmakuManager.isEnabled
                    danmakuManager.isEnabled = newState
                    if (!newState) danmakuManager.clear()
                    fallbackScope.launch {
                        com.android.purebilibili.core.store.SettingsManager.setDanmakuEnabled(hostContext, newState)
                    }
                },
                onSeekCommitted = { target -> danmakuManager.seekTo(target) },
                onSpeedChanged = { speed -> playbackActions.applyPlaybackSpeed(speed) },
            )
            .onSizeChanged { size ->
                if (size.width > 0 && size.height > 0 && size != hostSizePx) {
                    val measuredWidthDp = with(density) { size.width.toDp().value }
                    val measuredHeightDp = with(density) { size.height.toDp().value }
                    if (
                        kotlin.math.abs(measuredWidthDp - resolvedWidthDp) > 0.5f ||
                        kotlin.math.abs(measuredHeightDp - resolvedHeightDp) > 0.5f
                    ) {
                        hostSizePx = size
                    }
                }
            },
    ) {
        LookaheadScope {
            val animatedPlayerSlot: (@Composable (Modifier) -> Unit)? = if (playerContent != null) {
                val movableSlot = remember(this) {
                    movableContentOf<Modifier> { slotModifier ->
                        val boundsModifier = if (latestAnimateBounds) {
                            Modifier.animateBounds(
                                lookaheadScope = this@LookaheadScope,
                                boundsTransform = { _, _ -> softLandingSpring() },
                            )
                        } else {
                            Modifier
                        }
                        Box(modifier = slotModifier.then(boundsModifier)) {
                            latestPlayerContent?.invoke(Modifier.fillMaxSize())
                        }
                    }
                }
                movableSlot
            } else {
                null
            }
            if (shouldAvoidHinge) {
                // 半开折痕和展开后的实体铰链都按实际安全区域切分。
                TabletVideoLayout(
                    sharedComments = scroll.comments,
                    playerState = playerState,
                    uiState = uiState,
                    detailContentState = detailContentState,
                    commentStateHandle = commentStateHandle,
                    engagementState = engagementState,
                    subReplyStateHandle = subReplyStateHandle,
                    downloadProgress = downloadProgress,
                    commentMemberDecorationsEnabled = commentMemberDecorationsEnabled,
                    playbackActions = playbackActions,
                    engagementActions = engagementActions,
                    commentActions = commentActions,
                    configuration = configuration,
                    isVerticalVideo = isVerticalVideo,
                    sleepTimerMinutes = sleepTimerMinutes,
                    viewPoints = viewPoints,
                    pbpProgressData = pbpProgressData,
                    bvid = bvid,
                    danmakuManager = danmakuManager,
                    coverUrl = coverUrl,
                    onBack = onBack,
                    onUpClick = onUpClick,
                    onNavigateToAudioMode = onNavigateToAudioMode,
                    onToggleFullscreen = onToggleFullscreen,
                    onPortraitFullscreen = onPortraitFullscreen,
                    isInPipMode = isInPipMode,
                    onPipClick = onPipClick,
                    isPortraitFullscreen = isPortraitFullscreen,
                    onHomeClick = onHomeClick,
                    currentCodec = currentCodec,
                    onCodecChange = onCodecChange,
                    currentSecondCodec = currentSecondCodec,
                    onSecondCodecChange = onSecondCodecChange,
                    currentAudioQuality = currentAudioQuality,
                    onAudioQualityChange = onAudioQualityChange,
                    transitionEnabled = transitionEnabled,
                    onRelatedVideoClick = onRelatedVideoClick,
                    onBgmClick = onBgmClick,
                    showUpBadge = showUpBadge,
                    onSearchKeywordClick = onSearchKeywordClick,
                    onOpenBilibiliLink = onOpenBilibiliLink,
                    currentPlayMode = currentPlayMode,
                    onPlayModeClick = { PlaylistManager.togglePlayMode() },
                    forceCoverOnlyOnReturn = forceCoverOnlyOnReturn,
                    predictiveBackCancelRecoveryGeneration = predictiveBackCancelRecoveryGeneration,
                    liveSurfaceCardTransitionEnabled = liveSurfaceCardTransitionEnabled,
                    isPlayerSurfaceReady = isPlayerSurfaceReady,
                    primaryContentReady = primaryContentReady,
                    commentsContentReady = commentsContentReady,
                    relatedContentReady = relatedContentReady,
                    headerSettings = headerSettings,
                    videoNoteDefaultCollapsed = videoNoteDefaultCollapsed,
                    externalQueueTitle = externalQueueTitle,
                    externalQueueContent = externalQueueContent,
                    playerContent = animatedPlayerSlot,
                    transitionChromeAlphaProvider = transitionChromeAlphaProvider,
                    transitionBackdropAlphaProvider = transitionBackdropAlphaProvider,
                    wallpaperCardBackingAlpha = wallpaperCardBackingAlpha,
                )
            } else {
                LargeScreenVideoLayout(
                    scroll = scroll,
                    windowWidthDp = resolvedWidthDp,
                    windowHeightDp = resolvedHeightDp,
                    modifier = Modifier.fillMaxSize(),
                    playerState = playerState,
                    uiState = uiState,
                    detailContentState = detailContentState,
                    commentStateHandle = commentStateHandle,
                    engagementState = engagementState,
                    subReplyStateHandle = subReplyStateHandle,
                    downloadProgress = downloadProgress,
                    commentMemberDecorationsEnabled = commentMemberDecorationsEnabled,
                    playbackActions = playbackActions,
                    engagementActions = engagementActions,
                    commentActions = commentActions,
                    configuration = configuration,
                    isVerticalVideo = isVerticalVideo,
                    sleepTimerMinutes = sleepTimerMinutes,
                    viewPoints = viewPoints,
                    pbpProgressData = pbpProgressData,
                    bvid = bvid,
                    danmakuManager = danmakuManager,
                    coverUrl = coverUrl,
                    onBack = onBack,
                    onUpClick = onUpClick,
                    onBgmClick = onBgmClick,
                    onNavigateToAudioMode = onNavigateToAudioMode,
                    onToggleFullscreen = onToggleFullscreen,
                    onPortraitFullscreen = onPortraitFullscreen,
                    isInPipMode = isInPipMode,
                    onPipClick = onPipClick,
                    isPortraitFullscreen = isPortraitFullscreen,
                    onHomeClick = onHomeClick,
                    transitionEnabled = transitionEnabled,
                    currentCodec = currentCodec,
                    onCodecChange = onCodecChange,
                    currentSecondCodec = currentSecondCodec,
                    onSecondCodecChange = onSecondCodecChange,
                    currentAudioQuality = currentAudioQuality,
                    onAudioQualityChange = onAudioQualityChange,
                    onRelatedVideoClick = onRelatedVideoClick,
                    showUpBadge = showUpBadge,
                    onSearchKeywordClick = onSearchKeywordClick,
                    onOpenBilibiliLink = onOpenBilibiliLink,
                    currentPlayMode = currentPlayMode,
                    onPlayModeClick = { PlaylistManager.togglePlayMode() },
                    forceCoverOnlyOnReturn = forceCoverOnlyOnReturn,
                    predictiveBackCancelRecoveryGeneration = predictiveBackCancelRecoveryGeneration,
                    liveSurfaceCardTransitionEnabled = liveSurfaceCardTransitionEnabled,
                    isPlayerSurfaceReady = isPlayerSurfaceReady,
                    primaryContentReady = primaryContentReady,
                    commentsContentReady = commentsContentReady,
                    relatedContentReady = relatedContentReady,
                    headerSettings = headerSettings,
                    videoNoteDefaultCollapsed = videoNoteDefaultCollapsed,
                    externalQueueTitle = externalQueueTitle,
                    externalQueueContent = externalQueueContent,
                    playerContent = animatedPlayerSlot,
                    allowCoverSharedBounds = allowLargeScreenCoverSharedBounds,
                    transitionChromeAlphaProvider = transitionChromeAlphaProvider,
                    transitionBackdropAlphaProvider = transitionBackdropAlphaProvider,
                    wallpaperCardBackingAlpha = wallpaperCardBackingAlpha,
                )
            }
        }
    }
}

@Composable
internal fun VideoDetailErrorContent(
    errorState: VideoPlaybackUiState.Error,
    onRetry: () -> Unit,
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
        ) {
            AppText(
                text = when (errorState.error) {
                    is VideoLoadError.NetworkError -> "📡"
                    is VideoLoadError.VideoNotFound -> "🔍"
                    is VideoLoadError.RegionRestricted -> "🌐"
                    is VideoLoadError.RateLimited -> "⏳"
                    is VideoLoadError.GlobalCooldown -> ""
                    is VideoLoadError.PlayUrlEmpty -> "⚡"
                    else -> ""
                },
                style = MaterialTheme.typography.displayMedium,
            )
            Spacer(Modifier.height(16.dp))
            AppText(
                text = errorState.msg,
                color = AppContentColors.primaryText(),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )

            when (errorState.error) {
                is VideoLoadError.GlobalCooldown,
                is VideoLoadError.PlayUrlEmpty -> {
                    Spacer(Modifier.height(8.dp))
                    AppText(
                        text = stringResource(R.string.w10v_error_advice_network),
                        color = AppContentColors.secondaryText(),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
                is VideoLoadError.RateLimited -> {
                    Spacer(Modifier.height(8.dp))
                    AppText(
                        text = stringResource(R.string.w10v_error_video_unavailable),
                        color = AppContentColors.secondaryText(),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
                else -> {}
            }

            val showRetryButton = errorState.canRetry ||
                errorState.error is VideoLoadError.RateLimited ||
                errorState.error is VideoLoadError.PlayUrlEmpty
            if (showRetryButton) {
                Spacer(Modifier.height(24.dp))
                AppButton(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = resolveFilledButtonContainerColor(MaterialTheme.colorScheme),
                        contentColor = resolveFilledButtonContentColor(MaterialTheme.colorScheme),
                    ),
                ) {
                    AppText(
                        text = when (errorState.error) {
                            is VideoLoadError.RateLimited -> stringResource(R.string.w10v_force_retry)
                            is VideoLoadError.GlobalCooldown -> stringResource(R.string.w10v_clear_cooldown_retry)
                            else -> stringResource(R.string.w10v_retry)
                        },
                    )
                }
            }

            // 大会员受限时，提示用已保存的大会员账号播放
            val isVipRequiredError =
                errorState.error is VideoLoadError.VipRequired ||
                    (errorState.error as? VideoLoadError.ApiError)?.code == -10403 ||
                    (errorState.error as? VideoLoadError.UnknownError)
                        ?.throwable?.message?.contains("大会员") == true
            if (isVipRequiredError) {
                val vipPlaybackCandidates = remember(errorState.error) {
                    val currentPlaybackMid = NetworkModule.playbackAccount()?.mid
                    AccountSessionStore
                        .getAccounts(context)
                        .filter { account ->
                            account.isVip &&
                                account.sessData.isNotBlank() &&
                                account.mid != currentPlaybackMid
                        }
                }
                val vipCandidate = vipPlaybackCandidates.firstOrNull()
                if (vipCandidate != null) {
                    Spacer(Modifier.height(16.dp))
                    AppButton(
                        onClick = {
                            AccountSessionStore.setPlaybackAccountMid(context, vipCandidate.mid)
                            AppStatusPillBus.showOrToast(
                                context,
                                context.getString(R.string.w10v_vip_account_used_fmt, vipCandidate.name.ifBlank { context.getString(R.string.w10v_vip_candidate_uid_fmt, vipCandidate.mid) })
                            )
                            onRetry()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                        ),
                    ) {
                        AppText(stringResource(R.string.w10v_vip_account_using_fmt, vipCandidate.name.ifBlank { stringResource(R.string.w10v_vip_candidate_uid_fmt, vipCandidate.mid) }))
                    }
                    Spacer(Modifier.height(8.dp))
                    AppText(
                        text = stringResource(R.string.w10v_vip_switch_hint),
                        color = AppContentColors.secondaryText(),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
