package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.feature.video.ambient.PlayerAmbientLayout
import com.android.purebilibili.core.ui.foldable.FoldableHingePaneSide
import com.android.purebilibili.core.ui.foldable.foldableHingePaneParallax
import com.android.purebilibili.core.ui.foldable.foldablePaneFallbackFrostedEffect
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import android.content.res.Configuration
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope.OverlayClip
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppVerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TabletSecondaryDefaultTab
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope
import com.android.purebilibili.core.ui.LocalSharedTransitionScope
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.LocalVideoTransitionAdaptiveInfo
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionSourceCornerDp
import com.android.purebilibili.core.ui.transition.videoCoverSharedElementKey
import com.android.purebilibili.core.ui.transition.videoSharedElementBoundsTransformSpec
import com.android.purebilibili.data.model.response.BgmInfo
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.progress.PbpProgressData
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSection
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSectionActions
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSectionState
import com.android.purebilibili.feature.video.ui.section.LocalStagePageBackdropOutlet
import com.android.purebilibili.feature.video.ui.section.PlayerPageBackdropOutlet
import com.android.purebilibili.feature.video.ui.section.resolveAllowLivePlayerSharedElementForMorph
import com.android.purebilibili.feature.video.ui.section.resolveNavigationLiveSurfaceTextureEnabled
import com.android.purebilibili.feature.video.viewmodel.CommentUiState
import com.android.purebilibili.feature.video.viewmodel.SubReplyUiState
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.share.VideoShareSheetHost
import com.android.purebilibili.feature.video.share.buildVideoSharePayload
import com.android.purebilibili.feature.video.ui.overlay.PLAYER_GLASS_VISIBILITY_DURATION_MS
import com.android.purebilibili.feature.video.ui.overlay.PortraitEngagementRail
import com.android.purebilibili.feature.video.ui.overlay.PlayerControlsBackdropHost
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun LargeScreenVideoLayout(
    scroll: TabletDetailScroll,
    windowWidthDp: Float,
    windowHeightDp: Float,
    playerState: VideoPlayerState,
    uiState: VideoPlaybackUiState,
    detailContentState: VideoPlaybackUiState.Success? = null,
    commentStateHandle: androidx.compose.runtime.State<CommentUiState>,
    engagementState: VideoEngagementUiState,
    subReplyStateHandle: androidx.compose.runtime.State<SubReplyUiState>,
    downloadProgress: androidx.compose.runtime.State<Float>,
    commentMemberDecorationsEnabled: Boolean,
    playbackActions: VideoDetailPlaybackActions,
    engagementActions: VideoDetailEngagementActions,
    commentActions: VideoDetailCommentActions,
    @Suppress("UNUSED_PARAMETER")
    configuration: Configuration,
    isVerticalVideo: Boolean,
    sleepTimerMinutes: Int?,
    viewPoints: List<ViewPoint>,
    pbpProgressData: PbpProgressData? = null,
    bvid: String,
    /** 详情页共享弹幕会话：不可在本层自行 acquire，否则开关会改到另一个实例。 */
    danmakuManager: DanmakuManager,
    coverUrl: String = "",
    onBack: () -> Unit,
    onUpClick: (Long) -> Unit,
    onBgmClick: (BgmInfo) -> Unit = {},
    onNavigateToAudioMode: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onPortraitFullscreen: () -> Unit,
    isInPipMode: Boolean,
    onPipClick: () -> Unit,
    isPortraitFullscreen: Boolean = false,
    onHomeClick: () -> Unit,
    currentCodec: String = "hev1",
    onCodecChange: (String) -> Unit = {},
    currentSecondCodec: String = "avc1",
    onSecondCodecChange: (String) -> Unit = {},
    currentAudioQuality: Int = -1,
    onAudioQualityChange: (Int) -> Unit = {},
    transitionEnabled: Boolean = false,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    showUpBadge: Boolean = true,
    onSearchKeywordClick: (String) -> Unit = {},
    onOpenBilibiliLink: ((String) -> Unit)? = null,
    currentPlayMode: com.android.purebilibili.feature.video.player.PlayMode =
        com.android.purebilibili.feature.video.player.PlayMode.SEQUENTIAL,
    onPlayModeClick: () -> Unit = {},
    forceCoverOnlyOnReturn: Boolean = false,
    predictiveBackCancelRecoveryGeneration: Int = 0,
    liveSurfaceCardTransitionEnabled: Boolean = false,
    isPlayerSurfaceReady: Boolean = true,
    primaryContentReady: Boolean = true,
    commentsContentReady: Boolean = true,
    relatedContentReady: Boolean = true,
    headerSettings: SettingsManager.VideoDetailHeaderSettings?,
    videoNoteDefaultCollapsed: Boolean = true,
    modifier: Modifier = Modifier,
    playerContent: (@Composable (Modifier) -> Unit)? = null,
    allowCoverSharedBounds: Boolean = true,
    externalQueueTitle: String = stringResource(R.string.w10v_playlist),
    externalQueueContent: (@Composable () -> Unit)? = null,
    transitionChromeAlphaProvider: () -> Float = { 1f },
    wallpaperCardBackingAlpha: (() -> Float)? = null,
) {
    val pageColor = AppSurfaceTokens.chromeBackground()
    // With a supplied transition host, backing pixels must move inside its media clip.
    // A background on the fixed split slot survives underneath the shrinking player.
    val playerBackdropModifier = if (playerContent == null) {
        Modifier.background(Color.Black)
    } else Modifier
        val danmakuChrome = rememberTabletDanmakuChromeState(danmakuManager)
        val context = LocalContext.current
        val secondaryDefaultTab = headerSettings?.secondaryDefaultTab
            ?: com.android.purebilibili.core.store.TabletSecondaryDefaultTab.RELATED
        val secondaryDanmakuActionsEnabled = headerSettings?.secondaryDanmakuActions ?: true
        // 竖屏舞台（Split）里简介在侧栏 tab 中，互动操作固定在画面右缘的竖向 dock；
        // 评论按钮把侧栏 pager 切到评论 tab，分享复用详情页的分享面板。
        var requestedSideTabName by rememberSaveable(bvid) { mutableStateOf<String?>(null) }
        var pendingStageVideoShare by remember { mutableStateOf<com.android.purebilibili.feature.video.share.VideoSharePayload?>(null) }
        VideoShareSheetHost(
            payload = pendingStageVideoShare,
            onDismiss = { pendingStageVideoShare = null },
        )
    Box(
        modifier = modifier.videoDetailBacking(pageColor, wallpaperCardBackingAlpha),
    ) {
        // 舞台 dock 的播放页 backdrop 出口：VideoPlayerSection 采样门控变化时写回，
        // dock 玻璃路径据此采样真实折射并随控制条显隐。
        val stageBackdropOutlet = remember { PlayerPageBackdropOutlet() }
        val playerGlassEnabled = LocalAppThemeConfig.current.playerGlassEnabled
        CompositionLocalProvider(LocalStagePageBackdropOutlet provides stageBackdropOutlet) {
        val commentWidthPreset by rememberTabletCommentPanelWidthPreset(context)
        val metrics = remember(windowWidthDp, windowHeightDp, isVerticalVideo, commentWidthPreset) {
            resolveLargeScreenVideoMetrics(
                windowWidthDp = windowWidthDp,
                windowHeightDp = windowHeightDp,
                isVerticalVideo = isVerticalVideo,
                enableVerticalExpand = true,
                commentWidthPreset = commentWidthPreset,
            )
        }
        val companionPane = LocalVideoCompanionPane.current
        val theaterModePreferred = headerSettings?.tabletTheaterMode == true
        val theaterScope = rememberCoroutineScope()
        var theaterSideCurtainOpen by rememberSaveable(bvid) { mutableStateOf(false) }
        val canUseTheater = !companionPane && resolveLargeScreenTheaterAvailable(
            windowWidthDp = windowWidthDp,
            windowHeightDp = windowHeightDp,
            mode = metrics.mode,
        )
        val isTheaterMode = canUseTheater && theaterModePreferred
        val curtainWidthDp = if (isTheaterMode && theaterSideCurtainOpen) {
            val standardWidth = resolveLargeScreenVideoMetrics(
                windowWidthDp = windowWidthDp,
                windowHeightDp = windowHeightDp,
                isVerticalVideo = isVerticalVideo,
                enableVerticalExpand = true,
            ).sidePaneWidthDp.coerceIn(LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP, LARGE_SCREEN_VIDEO_MAX_SIDE_PANE_DP)
            resolveLargeScreenCommentPaneWidthDp(standardWidth, windowWidthDp, commentWidthPreset)
        } else {
            0f
        }
        val theaterPlayerSize = if (isTheaterMode) {
            val stageWidthDp = (windowWidthDp - curtainWidthDp).coerceAtLeast(1f)
            resolveTabletTheaterPlayerSizeDp(
                availableWidthDp = stageWidthDp,
                screenHeightDp = windowHeightDp.toInt(),
                isTheaterMode = true,
                useTabletopLayout = false,
                policyMaxWidthDp = stageWidthDp.toInt(),
            )
        } else null
        LaunchedEffect(isTheaterMode) {
            if (!isTheaterMode) theaterSideCurtainOpen = false
        }
        val theaterController = remember(canUseTheater, isTheaterMode, theaterModePreferred) {
            if (!canUseTheater) {
                null
            } else {
                TabletTheaterModeController(
                    isActive = isTheaterMode,
                    toggle = {
                        theaterScope.launch {
                            SettingsManager.setTabletTheaterModeEnabled(context, !theaterModePreferred)
                        }
                    },
                )
            }
        }
        com.android.purebilibili.core.ui.LocalNavigationBackHandler(
            enabled = isTheaterMode,
        ) {
            theaterController?.toggle()
        }
        val effectiveBackAction: () -> Unit = if (isTheaterMode) {
            { theaterController?.toggle() }
        } else {
            onBack
        }
        val applySideStatusBarPadding =
            metrics.mode != LargeScreenVideoLayoutMode.AlmostSquare &&
                metrics.mode != LargeScreenVideoLayoutMode.Phone
        val detailRelatedVisible = headerSettings?.showRelatedVideos == true
        val showRelatedInIntro = resolveShowRelatedInIntro(metrics.mode) && detailRelatedVisible
        val includeRelatedTab = resolveIncludeRelatedTabInSecondary(metrics.mode) && detailRelatedVisible
        val relatedTabFirst = includeRelatedTab && resolveRelatedTabFirstInSecondary(
            mode = metrics.mode,
            defaultTab = secondaryDefaultTab,
        )
        val showSupportingInfoInIntro = resolveShowSupportingInfoInIntro(metrics.mode)
        val introSecondaryStream = resolveLargeScreenIntroSecondaryStream(
            showSupportingInfo = showSupportingInfoInIntro,
            showRelatedInIntro = showRelatedInIntro,
            useThreePaneLayout = false,
            relatedTabFirstInSecondary = relatedTabFirst,
            detailRelatedVisible = detailRelatedVisible,
        )
        val sideContentReady = if (relatedTabFirst) relatedContentReady else commentsContentReady
        val success = detailContentState ?: (uiState as? VideoPlaybackUiState.Success)
        val player: @Composable (Modifier) -> Unit = { modifier ->
            LargeScreenPlayerHost(
                modifier = modifier,
                playerContent = playerContent,
                allowCoverSharedBounds = allowCoverSharedBounds,
                playerState = playerState,
                uiState = uiState,
                commentStateHandle = commentStateHandle,
                engagementState = engagementState,
                bvid = bvid,
                coverUrl = coverUrl,
                isVerticalVideo = isVerticalVideo,
                isInPipMode = isInPipMode,
                isPortraitFullscreen = isPortraitFullscreen,
                sleepTimerMinutes = sleepTimerMinutes,
                viewPoints = viewPoints,
                pbpProgressData = pbpProgressData,
                currentCodec = currentCodec,
                currentSecondCodec = currentSecondCodec,
                currentAudioQuality = currentAudioQuality,
                currentPlayMode = currentPlayMode,
                transitionEnabled = transitionEnabled,
                forceCoverOnlyOnReturn = forceCoverOnlyOnReturn,
                predictiveBackCancelRecoveryGeneration = predictiveBackCancelRecoveryGeneration,
                liveSurfaceCardTransitionEnabled = liveSurfaceCardTransitionEnabled,
                isPlayerSurfaceReady = isPlayerSurfaceReady,
                playbackActions = playbackActions,
                engagementActions = engagementActions,
                onBack = effectiveBackAction,
                onHomeClick = onHomeClick,
                onToggleFullscreen = onToggleFullscreen,
                onPortraitFullscreen = onPortraitFullscreen,
                onPipClick = onPipClick,
                onNavigateToAudioMode = onNavigateToAudioMode,
                onCodecChange = onCodecChange,
                onSecondCodecChange = onSecondCodecChange,
                onAudioQualityChange = onAudioQualityChange,
                onPlayModeClick = onPlayModeClick,
                viewportWidthDpOverride = (theaterPlayerSize?.first ?: metrics.playerWidthDp).toInt(),
            )
        }
        val intro: @Composable (Modifier) -> Unit = { modifier ->
            VideoDetailSkeletonHandoff(
                identity = bvid,
                ready = success != null,
                entryContentReady = headerSettings != null && primaryContentReady,
                loading = success == null && uiState is VideoPlaybackUiState.Loading,
                modifier = modifier.videoDetailTransitionChrome(transitionChromeAlphaProvider),
                skeleton = {
                    com.android.purebilibili.feature.video.ui.components.VideoDetailInfoPaneSkeleton(
                        Modifier.fillMaxSize(),
                    )
                },
            ) {
                if (success != null && headerSettings != null) {
                    TabletVideoInfoPane(
                        currentPositionMsProvider = { playerState.player.currentPosition },
                        success = success,
                        engagementState = engagementState,
                        downloadProgress = downloadProgress,
                        playbackActions = playbackActions,
                        engagementActions = engagementActions,
                        onBgmClick = onBgmClick,
                        onRelatedVideoClick = onRelatedVideoClick,
                        onOpenBilibiliLink = onOpenBilibiliLink,
                        danmakuEnabled = danmakuChrome.enabled,
                        onDanmakuSendClick = playbackActions.showDanmakuSendDialog,
                        onDanmakuToggle = danmakuChrome.onToggle,
                        onOwnerUploadsClick = {
                            success.info.owner.mid.takeIf { it > 0L }?.let(onUpClick)
                        },
                        onUpClick = onUpClick,
                        headerSettings = headerSettings,
                        videoNoteDefaultCollapsed = videoNoteDefaultCollapsed,
                        modifier = Modifier.fillMaxSize(),
                        showRelatedVideos = showRelatedInIntro,
                        showSupportingInfo = showSupportingInfoInIntro,
                        introSecondaryStream = introSecondaryStream,
                        commentStateHandle = commentStateHandle,
                        onOpenCommentsTab = { requestedSideTabName = TabletSecondaryTab.COMMENTS.name },
                        onOpenRelatedTab = { requestedSideTabName = TabletSecondaryTab.RELATED.name },
                        onOpenCollectionTab = { requestedSideTabName = TabletSecondaryTab.COLLECTION.name },
                        onSearchKeywordClick = onSearchKeywordClick,
                    )
                }
            }
        }
        val side: @Composable (Boolean, StackedPlayer?) -> Unit = { includeIntro, stacked ->
            Box(Modifier.fillMaxSize().videoDetailTransitionChrome(transitionChromeAlphaProvider)) {
                VideoDetailSkeletonHandoff(
                    identity = bvid,
                    ready = success != null,
                    entryContentReady = headerSettings != null && sideContentReady,
                    loading = success == null && uiState is VideoPlaybackUiState.Loading,
                    modifier = Modifier.fillMaxSize(),
                    skeleton = {
                        com.android.purebilibili.feature.video.ui.components.VideoDetailSecondaryPaneSkeleton(
                            showComments = !relatedTabFirst || !includeRelatedTab,
                            showDanmakuActions = secondaryDanmakuActionsEnabled,
                            applyStatusBarPadding = applySideStatusBarPadding,
                            modifier = Modifier.fillMaxSize(),
                            showIntro = includeIntro,
                        )
                    },
                ) {
                    if (success != null && headerSettings != null) {
                        TabletSecondaryContent(
                            headerSettings = headerSettings,
                            sharedComments = scroll.comments,
                            playerScroll = stacked?.connection,
                            success = success,
                            commentStateHandle = commentStateHandle,
                            subReplyStateHandle = subReplyStateHandle,
                            playbackActions = playbackActions,
                            engagementState = engagementState,
                            engagementActions = engagementActions,
                            commentActions = commentActions,
                            playerState = playerState,
                            onUpClick = onUpClick,
                            paneMode = TabletSecondaryPaneMode.EXPANDED,
                            onPaneModeChange = {},
                            onRelatedVideoClick = onRelatedVideoClick,
                            onSearchKeywordClick = onSearchKeywordClick,
                            showUpBadge = showUpBadge,
                            showIdentityDecorations = commentMemberDecorationsEnabled,
                            onOpenBilibiliLink = onOpenBilibiliLink,
                            externalQueueTitle = externalQueueTitle,
                            externalQueueContent = externalQueueContent,
                            requestedTabName = requestedSideTabName,
                            onRequestedTabConsumed = { requestedSideTabName = null },
                            danmakuEnabled = danmakuChrome.enabled,
                            showDanmakuActions = secondaryDanmakuActionsEnabled,
                            onDanmakuSendClick = playbackActions.showDanmakuSendDialog,
                            onDanmakuToggle = danmakuChrome.onToggle,
                            introContent = if (includeIntro) {
                                { intro(Modifier.fillMaxSize()) }
                            } else {
                                null
                            },
                            applyStatusBarPadding = applySideStatusBarPadding,
                            includeRelatedTab = includeRelatedTab,
                            includeOwnerUploadsTab = true,
                            relatedTabFirst = relatedTabFirst,
                        )
                    }
                }
            }
        }
        CompositionLocalProvider(LocalTabletTheaterModeController provides theaterController) {
        val sidePaneSurfaceColor = AppSurfaceTokens.surface()
        val splitDividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
        if (theaterPlayerSize != null) {
            val (theaterPlayerWidthDp, theaterPlayerHeightDp) = theaterPlayerSize
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .zIndex(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(1f)
                            .videoDetailTransitionSurface(Color.Black, transitionChromeAlphaProvider)
                            .statusBarsPadding(),
                        contentAlignment = Alignment.Center,
                    ) {
                        player(
                            Modifier
                                .width(theaterPlayerWidthDp.dp)
                                .height(theaterPlayerHeightDp.dp)
                                .then(playerBackdropModifier),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .widthIn(max = 1080.dp)
                            .fillMaxWidth()
                            .align(Alignment.CenterHorizontally)
                            .videoDetailTransitionChrome(transitionChromeAlphaProvider)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        com.android.purebilibili.core.ui.components.AppSurface(
                            onClick = { theaterSideCurtainOpen = !theaterSideCurtainOpen },
                            shape = com.android.purebilibili.core.ui.AppShapes.container(
                                com.android.purebilibili.core.ui.ContainerLevel.Pill,
                            ),
                            color = AppSurfaceTokens.surfaceContainer(),
                        ) {
                            com.android.purebilibili.core.ui.components.AppText(
                                text = stringResource(if (theaterSideCurtainOpen) R.string.w10v_collapse_comment_drawer else R.string.w10v_expand_comment_drawer),
                                style = MaterialTheme.typography.labelMedium,
                                color = com.android.purebilibili.core.ui.AppContentColors.primaryText(),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                        com.android.purebilibili.core.ui.components.AppSurface(
                            onClick = { theaterController?.toggle() },
                            shape = com.android.purebilibili.core.ui.AppShapes.container(
                                com.android.purebilibili.core.ui.ContainerLevel.Pill,
                            ),
                            color = AppSurfaceTokens.surfaceContainer(),
                        ) {
                            com.android.purebilibili.core.ui.components.AppText(
                                text = stringResource(R.string.w10v_exit_theater),
                                style = MaterialTheme.typography.labelMedium,
                                color = com.android.purebilibili.core.ui.AppContentColors.secondaryText(),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                    intro(
                        Modifier
                            .widthIn(max = 1080.dp)
                            .fillMaxWidth()
                            .weight(1f)
                            .align(Alignment.CenterHorizontally),
                    )
                }
                if (theaterSideCurtainOpen) {
                    AppVerticalDivider(
                        modifier = Modifier
                            .fillMaxHeight()
                            .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                        color = splitDividerColor,
                        thickness = 0.5.dp,
                    )
                    Box(
                        modifier = Modifier
                            .width(curtainWidthDp.dp)
                            .fillMaxHeight()
                            .videoDetailTransitionSurface(sidePaneSurfaceColor, transitionChromeAlphaProvider),
                    ) {
                        side(false, null)
                    }
                }
            }
        } else {
        when (metrics.mode) {
            LargeScreenVideoLayoutMode.VerticalThreePane -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .width((windowWidthDp - metrics.playerWidthDp - metrics.sidePaneWidthDp).dp)
                            .fillMaxHeight()
                            .videoDetailTransitionSurface(sidePaneSurfaceColor, transitionChromeAlphaProvider)
                            .statusBarsPadding(),
                    ) {
                        intro(Modifier.fillMaxSize())
                    }
                    AppVerticalDivider(
                        modifier = Modifier.fillMaxHeight()
                            .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                        color = splitDividerColor,
                        thickness = 0.5.dp,
                    )
                    player(
                        Modifier
                            .width(metrics.playerWidthDp.dp)
                            .height(metrics.playerHeightDp.dp)
                            .zIndex(1f)
                            .then(playerBackdropModifier),
                    )
                    AppVerticalDivider(
                        modifier = Modifier.fillMaxHeight()
                            .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                        color = splitDividerColor,
                        thickness = 0.5.dp,
                    )
                    Column(
                        modifier = Modifier
                            .width(metrics.sidePaneWidthDp.dp)
                            .fillMaxHeight()
                            .videoDetailTransitionSurface(sidePaneSurfaceColor, transitionChromeAlphaProvider),
                    ) {
                        side(false, null)
                    }
                }
            }
            LargeScreenVideoLayoutMode.Split -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .width(metrics.playerWidthDp.dp)
                            .fillMaxHeight()
                            .zIndex(1f),
                    ) {
                        player(
                            Modifier
                                .fillMaxWidth()
                                .height(metrics.playerHeightDp.dp)
                                .then(playerBackdropModifier),
                        )
                        if (isVerticalVideo && success != null) {
                            // 舞台层不在播放器控制宿主内，需显式接入控制玻璃环境与播放页 backdrop：
                            // 玻璃开启时 dock 与控制条同起同落，退场淡出窗口内采样保持开启，
                            // 全程真实折射；玻璃关闭为常驻原生四按钮，材质分支由 rail 自身处理。
                            CompositionLocalProvider(
                                com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop provides
                                    stageBackdropOutlet.backdrop,
                            ) {
                                // Row 嵌套作用域内必须显式限定顶层重载，避免误解析到 RowScope 扩展版本。
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = !playerGlassEnabled || stageBackdropOutlet.visible,
                                    enter = fadeIn(animationSpec = tween(PLAYER_GLASS_VISIBILITY_DURATION_MS)),
                                    exit = fadeOut(animationSpec = tween(PLAYER_GLASS_VISIBILITY_DURATION_MS)),
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                                ) {
                                    PlayerControlsBackdropHost(
                                        enabled = playerGlassEnabled,
                                        modifier = Modifier.padding(end = 8.dp),
                                    ) {
                                        PortraitEngagementRail(
                                    isLiked = engagementState.isLiked,
                                    likeStatusKnown = engagementState.likeStatusKnown,
                                    isCoined = engagementState.coinCount > 0,
                                    isFavorited = engagementState.isFavorited,
                                    likeCount = engagementState.likeCount
                                        .takeIf { engagementState.likeStatusKnown }?.toLong(),
                                    commentCount = success.info.stat.reply.toLong(),
                                    coinCount = success.info.stat.coin.toLong(),
                                    shareCount = success.info.stat.share.toLong(),
                                    favoriteCount = engagementState.favoriteCount
                                        .takeIf { engagementState.likeStatusKnown }?.toLong(),
                                    onLike = engagementActions.toggleLike,
                                    onTriple = engagementActions.doTripleAction,
                                    onCoin = engagementActions.openCoinDialog,
                                    onComment = if (sideContentReady) ({
                                        requestedSideTabName = TabletSecondaryTab.COMMENTS.name
                                    }) else null,
                                    onFavorite = { engagementActions.onFavoriteAction(false) },
                                    onQuickFavorite = { engagementActions.onFavoriteAction(true) },
                                    onShare = {
                                        pendingStageVideoShare = buildVideoSharePayload(
                                            title = success.info.title,
                                            bvid = success.info.bvid,
                                            page = success.info.pages
                                                .indexOfFirst { it.cid == success.info.cid }
                                                .coerceAtLeast(0) + 1,
                                            positionMs = playerState.player.currentPosition.coerceAtLeast(0L),
                                            authorId = success.info.owner.mid,
                                            coverUrl = success.info.pic,
                                            upName = success.info.owner.name,
                                            playCountText = com.android.purebilibili.core.util.FormatUtils
                                                .formatStat(success.info.stat.view.toLong()),
                                        )
                                    },
                                    )
                                    }
                                }
                            }
                        }
                    }
                    AppVerticalDivider(
                        modifier = Modifier.fillMaxHeight()
                            .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                        color = splitDividerColor,
                        thickness = 0.5.dp,
                    )
                    val theaterFoldableAdaptiveInfo = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current
                    val theaterHingeOrientation = theaterFoldableAdaptiveInfo.foldingFeature.hingeOrientation
                    val theaterDarkTheme = com.android.purebilibili.core.ui.components.LocalContentImageDarkTheme.current
                    val theaterLiquidGlass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
                    Box(
                        modifier = Modifier
                            .width(metrics.sidePaneWidthDp.dp)
                            .fillMaxHeight()
                            .foldableHingePaneParallax(
                                side = FoldableHingePaneSide.End,
                                hingeOrientation = theaterHingeOrientation,
                            )
                            .foldablePaneFallbackFrostedEffect(
                                adaptiveInfo = theaterFoldableAdaptiveInfo,
                                isDarkTheme = theaterDarkTheme,
                                liquidGlassEnabled = theaterLiquidGlass,
                            )
                            .videoDetailTransitionSurface(sidePaneSurfaceColor, transitionChromeAlphaProvider),
                    ) {
                        side(true, null)
                    }
                }
            }
            LargeScreenVideoLayoutMode.AlmostSquare -> {
                val stacked = rememberStackedPlayer(
                    scroll, metrics, windowWidthDp, windowHeightDp, playerState.player,
                    usesTallPlayerCollapseRule(
                        isVerticalVideo,
                        resolvePhoneInlineVideoAspectRatio(success?.info, scroll.bvid, scroll.cid),
                    ),
                )
                Column(modifier = Modifier.fillMaxSize()) {
                    StackedPlayerViewport(
                        stacked, scroll, playerState.player, effectiveBackAction, onHomeClick,
                        playerBackdropModifier, player,
                    )
                    AppHorizontalDivider(
                        modifier = Modifier
                            .fillMaxWidth()
                            .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                        color = splitDividerColor,
                        thickness = 0.5.dp,
                    )
                    val foldableAdaptiveInfo = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current
                    val foldableHingeOrientation = foldableAdaptiveInfo.foldingFeature.hingeOrientation
                    val foldableDarkTheme = com.android.purebilibili.core.ui.components.LocalContentImageDarkTheme.current
                    val foldableLiquidGlass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(windowWidthDp - metrics.sidePaneWidthDp)
                                .fillMaxHeight()
                                .foldableHingePaneParallax(
                                    side = FoldableHingePaneSide.Start,
                                    hingeOrientation = foldableHingeOrientation,
                                )
                                .foldablePaneFallbackFrostedEffect(
                                    adaptiveInfo = foldableAdaptiveInfo,
                                    isDarkTheme = foldableDarkTheme,
                                    liquidGlassEnabled = foldableLiquidGlass,
                                ),
                        ) {
                            intro(Modifier.fillMaxSize().nestedScroll(stacked.connection))
                        }
                        AppVerticalDivider(
                            modifier = Modifier.fillMaxHeight()
                                .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                            color = splitDividerColor,
                            thickness = 0.5.dp,
                        )
                        Box(
                            modifier = Modifier
                                .weight(metrics.sidePaneWidthDp)
                                .fillMaxHeight()
                                .foldableHingePaneParallax(
                                    side = FoldableHingePaneSide.End,
                                    hingeOrientation = foldableHingeOrientation,
                                )
                                .foldablePaneFallbackFrostedEffect(
                                    adaptiveInfo = foldableAdaptiveInfo,
                                    isDarkTheme = foldableDarkTheme,
                                    liquidGlassEnabled = foldableLiquidGlass,
                                )
                                .videoDetailTransitionSurface(sidePaneSurfaceColor, transitionChromeAlphaProvider),
                        ) {
                            side(false, stacked)
                        }
                    }
                }
            }
            LargeScreenVideoLayoutMode.Landscape -> {
                val foldableAdaptiveInfo = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current
                val foldableHingeOrientation = foldableAdaptiveInfo.foldingFeature.hingeOrientation
                val foldableDarkTheme = com.android.purebilibili.core.ui.components.LocalContentImageDarkTheme.current
                val foldableLiquidGlass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .width(metrics.playerWidthDp.dp)
                            .fillMaxHeight()
                            .zIndex(1f),
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            player(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(LARGE_SCREEN_VIDEO_ASPECT_16_9)
                                    .zIndex(1f)
                                    .then(playerBackdropModifier),
                            )
                            if (metrics.introBelowPlayer) {
                                intro(
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                )
                            }
                        }
                    }
                    AppVerticalDivider(
                        modifier = Modifier.fillMaxHeight()
                            .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                        color = splitDividerColor,
                        thickness = 0.5.dp,
                    )
                    Box(
                        modifier = Modifier
                            .width(metrics.sidePaneWidthDp.dp)
                            .fillMaxHeight()
                            .foldableHingePaneParallax(
                                side = FoldableHingePaneSide.End,
                                hingeOrientation = foldableHingeOrientation,
                            )
                            .foldablePaneFallbackFrostedEffect(
                                adaptiveInfo = foldableAdaptiveInfo,
                                isDarkTheme = foldableDarkTheme,
                                liquidGlassEnabled = foldableLiquidGlass,
                            )
                            .videoDetailTransitionSurface(sidePaneSurfaceColor, transitionChromeAlphaProvider),
                    ) {
                        side(!metrics.introBelowPlayer, null)
                    }
                }
            }
            LargeScreenVideoLayoutMode.Phone -> {
                // 窄宽分栏瞬态退化为单列：上方播放器 + 下方含简介/评论/推荐的完整 Tab，不出现 0dp 侧栏。
                Column(modifier = Modifier.fillMaxSize()) {
                    player(
                        Modifier
                            .fillMaxWidth()
                            .height(metrics.playerHeightDp.dp)
                            .zIndex(1f)
                            .then(playerBackdropModifier),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .videoDetailTransitionSurface(sidePaneSurfaceColor, transitionChromeAlphaProvider),
                    ) {
                        side(true, null)
                    }
                }
            }
        }
        }
        }
    }
}
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun LargeScreenPlayerHost(
    commentStateHandle: androidx.compose.runtime.State<com.android.purebilibili.feature.video.viewmodel.CommentUiState>,
    modifier: Modifier,
    playerContent: (@Composable (Modifier) -> Unit)? = null,
    allowCoverSharedBounds: Boolean = true,
    playerState: VideoPlayerState,
    uiState: VideoPlaybackUiState,
    engagementState: VideoEngagementUiState,
    bvid: String,
    coverUrl: String,
    isVerticalVideo: Boolean,
    isInPipMode: Boolean,
    isPortraitFullscreen: Boolean,
    sleepTimerMinutes: Int?,
    viewPoints: List<ViewPoint>,
    pbpProgressData: PbpProgressData? = null,
    currentCodec: String,
    currentSecondCodec: String,
    currentAudioQuality: Int,
    currentPlayMode: com.android.purebilibili.feature.video.player.PlayMode,
    transitionEnabled: Boolean,
    forceCoverOnlyOnReturn: Boolean,
    predictiveBackCancelRecoveryGeneration: Int,
    liveSurfaceCardTransitionEnabled: Boolean,
    isPlayerSurfaceReady: Boolean,
    playbackActions: VideoDetailPlaybackActions,
    engagementActions: VideoDetailEngagementActions,
    onBack: () -> Unit,
    onHomeClick: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onPortraitFullscreen: () -> Unit,
    onPipClick: () -> Unit,
    onNavigateToAudioMode: () -> Unit,
    onCodecChange: (String) -> Unit,
    onSecondCodecChange: (String) -> Unit,
    onAudioQualityChange: (Int) -> Unit,
    onPlayModeClick: () -> Unit,
    viewportWidthDpOverride: Int? = null,
) {
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val sourceRoute = LocalVideoCardSharedElementSourceRoute.current
    val sharedCoverShape = remember(sourceRoute) {
        RoundedCornerShape(resolveVideoSharedTransitionSourceCornerDp(sourceRoute).dp)
    }
    val sharedTransitionSpeedSettings = LocalVideoSharedTransitionSpeedSettings.current
    val transitionAdaptiveInfo = LocalVideoTransitionAdaptiveInfo.current
    val sharedTransitionMotionSpec = remember(
        sourceRoute,
        transitionEnabled,
        sharedTransitionSpeedSettings,
        transitionAdaptiveInfo,
    ) {
        resolveVideoCardSharedTransitionMotionSpec(
            sourceRoute = sourceRoute,
            transitionEnabled = transitionEnabled,
            speedSettings = sharedTransitionSpeedSettings,
            adaptiveInfo = transitionAdaptiveInfo,
        )
    }
    val playerContainerModifier = if (
        allowCoverSharedBounds &&
        transitionEnabled &&
        sharedTransitionScope != null &&
        animatedVisibilityScope != null &&
        !forceCoverOnlyOnReturn
    ) {
        with(sharedTransitionScope) {
            modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(
                    key = videoCoverSharedElementKey(bvid),
                ),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { initialBounds, targetBounds ->
                    if (sharedTransitionMotionSpec.enabled) {
                        videoSharedElementBoundsTransformSpec(
                            motion = sharedTransitionMotionSpec,
                            initialBounds = initialBounds,
                            targetBounds = targetBounds,
                            durationMillis = sharedTransitionMotionSpec.durationMillis,
                        )
                    } else {
                        AppMotionTokens.spatialSpec()
                    }
                },
                clipInOverlayDuringTransition = OverlayClip(sharedCoverShape),
            )
        }
    } else {
        modifier
    }
    PlayerAmbientLayout(playerModifier = playerContainerModifier) {
        if (playerContent != null) {
            playerContent(Modifier.fillMaxSize())
        } else {
            VideoPlayerSection(
                state = VideoPlayerSectionState(
                    playerState = playerState,
                    uiState = uiState,
                    engagementState = engagementState,
                    commentStateHandle = commentStateHandle,
                    isLiked = engagementState.isLiked,
                    isDisliked = engagementState.isDisliked,
                    likeStatusKnown = engagementState.likeStatusKnown,
                    isFollowed = engagementState.isFollowing,
                    followStatusKnown = engagementState.followStatusKnown,
                    isFollowSubmitting = engagementState.isFollowSubmitting,
                    isTripleSubmitting = engagementState.isTripleSubmitting,
                    isCoined = engagementState.coinCount > 0,
                    isFavorited = engagementState.isFavorited,
                    isFullscreen = false,
                    isInPipMode = isInPipMode,
                    useTextureSurfaceForNavigation = resolveNavigationLiveSurfaceTextureEnabled(
                        cardTransitionEnabled = transitionEnabled,
                        liveSurfaceCardTransitionEnabled = liveSurfaceCardTransitionEnabled,
                    ),
                    isPlayerSurfaceReady = isPlayerSurfaceReady,
                    allowLivePlayerSharedElement = resolveAllowLivePlayerSharedElementForMorph(
                        cardTransitionEnabled = transitionEnabled,
                        liveSurfaceCardTransitionEnabled = liveSurfaceCardTransitionEnabled,
                    ),
                    predictiveBackCancelRecoveryGeneration = predictiveBackCancelRecoveryGeneration,
                    bvid = bvid,
                    coverUrl = coverUrl,
                    cdnCount = (uiState as? VideoPlaybackUiState.Success)?.cdnCount ?: 1,
                    cdnLineDiagnostics = (uiState as? VideoPlaybackUiState.Success)
                        ?.cdnLineDiagnostics.orEmpty(),
                    isCdnProbing = (uiState as? VideoPlaybackUiState.Success)?.isCdnProbing ?: false,
                    isAudioOnly = false,
                    sleepTimerMinutes = sleepTimerMinutes,
                    videoshotData = (uiState as? VideoPlaybackUiState.Success)?.videoshotData,
                    viewPoints = viewPoints,
                    pbpProgressData = pbpProgressData,
                    isVerticalVideo = isVerticalVideo,
                    isPortraitFullscreen = isPortraitFullscreen,
                    currentCodec = currentCodec,
                    currentSecondCodec = currentSecondCodec,
                    currentAudioQuality = currentAudioQuality,
                    currentPlayMode = currentPlayMode,
                    viewportWidthDpOverride = viewportWidthDpOverride,
                ),
                actions = VideoPlayerSectionActions(
                    resolveNextWatch = playbackActions.resolveNextWatch,
                    playNextWatch = playbackActions.playNextWatch,
                    playbackEnds = playbackActions.playbackEnds,
                    onSavePostcardToNote = playbackActions.openVideoNoteWithPostcard,
                    onToggleFullscreen = onToggleFullscreen,
                    onQualityChange = playbackActions.changeQuality,
                    onBack = onBack,
                    onHomeClick = onHomeClick,
                    menuActions = playbackActions.menuActions,
                    onQuickFavorite = { engagementActions.onFavoriteAction(true) },
                    onSendSameDanmaku = playbackActions.sendSameDanmaku,
                    onDoubleTapLike = engagementActions.toggleLike,
                    onToggleFollow = engagementActions.toggleFollow,
                    onFollow = engagementActions.followOwner,
                    onToggleLike = engagementActions.toggleLike,
                    onDislike = engagementActions.toggleDislike,
                    onCoin = engagementActions.openCoinDialog,
                    onToggleFavorite = { engagementActions.onFavoriteAction(false) },
                    onTriple = engagementActions.doTripleAction,
                    onReloadVideo = playbackActions.reloadVideo,
                    onJumpToLastPlayedPart = playbackActions.jumpToLastPlayedPart,
                    onDismissPartResumeNotice = playbackActions.dismissPartResumeNotice,
                    onSwitchCdn = playbackActions.switchCdn,
                    onSwitchCdnTo = playbackActions.switchCdnTo,
                    onProbeCdnCandidates = playbackActions.probeCdnCandidates,
                    onAudioOnlyToggle = {
                        playbackActions.setAudioMode(true)
                        onNavigateToAudioMode()
                    },
                    onSleepTimerChange = playbackActions.setSleepTimer,
                    onPortraitFullscreen = onPortraitFullscreen,
                    onPipClick = onPipClick,
                    onCodecChange = onCodecChange,
                    onSecondCodecChange = onSecondCodecChange,
                    onAudioQualityChange = onAudioQualityChange,
                    onPlaybackSpeedChange = playbackActions.applyPlaybackSpeed,
                    onAudioLangChange = playbackActions.changeAudioLanguage,
                    onSaveCover = playbackActions.saveCover,
                    onDownloadAudio = playbackActions.downloadAudio,
                    onPlayModeClick = onPlayModeClick,
                    onSubtitleTrackSelected = playbackActions.selectSubtitleTrack,
                    onDanmakuInputClick = playbackActions.showDanmakuSendDialog,
                    onLikeDanmaku = playbackActions.likeDanmaku,
                    onLikeDanmakuToggle = playbackActions.likeDanmakuToggle,
                    likedDanmakuIds = playbackActions.likedDanmakuIds,
                    onReportDanmaku = playbackActions.reportDanmaku,
                    onRecallDanmaku = playbackActions.recallDanmaku,
                ),
            )
        }
    }
}
