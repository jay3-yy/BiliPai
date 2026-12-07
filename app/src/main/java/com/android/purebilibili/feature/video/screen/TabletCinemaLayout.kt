package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.app.StatusBarScrollableContent
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.core.util.animateScrollToTop

import com.android.purebilibili.feature.video.ui.components.rememberCommentDockBackdrop
import com.android.purebilibili.feature.video.ui.components.commentSectionNotice
import com.android.purebilibili.navigation.tabSelectedPage
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.feature.video.ui.components.RelatedVideoList

import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.feature.video.ambient.PlayerAmbientLayout
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.navigation.animatePagerSelection

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.ui.components.AppHorizontalPager as HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowRight
import androidx.compose.material.icons.outlined.PlaylistPlay
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.rememberBackToTopButtonEnabled
import com.android.purebilibili.core.ui.components.AppLiquidGlassBackToTopButton
import com.android.purebilibili.feature.video.ui.components.shouldShowVideoCommentBackToTop
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope
import com.android.purebilibili.core.ui.LocalSharedTransitionScope
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.core.store.SettingsManager
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import com.android.purebilibili.core.store.TabletCommentPanelWidthPreset
import com.android.purebilibili.core.ui.transition.VIDEO_SHARED_COVER_ASPECT_RATIO
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionSourceCornerDp
import com.android.purebilibili.core.ui.transition.shouldEnableVideoCoverSharedTransition
import com.android.purebilibili.feature.video.ui.section.resolveAllowLivePlayerSharedElementForMorph
import com.android.purebilibili.feature.video.ui.section.resolveNavigationLiveSurfaceTextureEnabled
import com.android.purebilibili.feature.video.share.VideoSharePayload
import com.android.purebilibili.feature.video.share.VideoShareSheetHost
import com.android.purebilibili.feature.video.share.buildVideoSharePayload
import com.android.purebilibili.core.util.ShareUtils
import com.android.purebilibili.data.model.response.BgmInfo
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.common.resolveIndexedVideoLazyKey
import com.android.purebilibili.feature.dynamic.components.ImagePreviewDialog
import com.android.purebilibili.feature.dynamic.components.ImagePreviewSourceAnchor
import com.android.purebilibili.feature.dynamic.components.ImagePreviewTextContent
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.note.VideoNoteEditorDocument
import com.android.purebilibili.feature.video.note.buildVideoNoteShareText
import com.android.purebilibili.feature.video.progress.PbpProgressData
import com.android.purebilibili.feature.video.ui.components.CommentSortHeader
import com.android.purebilibili.feature.video.ui.components.CommentSearchSheet
import com.android.purebilibili.feature.video.ui.components.BottomInputBar
import com.android.purebilibili.feature.video.ui.components.rememberVideoCommentBarGlassEnabled
import com.android.purebilibili.feature.video.ui.components.commentReplyButtonBottomInset
import com.android.purebilibili.feature.video.ui.components.resolveBottomInputBarContentBottomPadding
import com.android.purebilibili.feature.video.ui.components.CollectionRow
import com.android.purebilibili.feature.video.ui.components.CollectionSheet
import com.android.purebilibili.feature.video.ui.components.PagesSelector
import com.android.purebilibili.feature.video.ui.components.RelatedVideoItem
import com.android.purebilibili.feature.video.ui.components.RelatedVideoGridRow
import com.android.purebilibili.feature.video.ui.components.chunkRelatedVideosForHomeStyleGrid
import com.android.purebilibili.feature.video.ui.components.rememberRelatedVideoCardLayout
import com.android.purebilibili.feature.video.ui.components.ReplyItemView
import com.android.purebilibili.feature.video.ui.components.VideoInlineSubReplyDetailContent
import com.android.purebilibili.feature.video.ui.components.rememberVideoCommentAppearance
import com.android.purebilibili.feature.video.ui.components.replyMenuCallbacks
import com.android.purebilibili.feature.video.ui.components.resolveReplyItemContentType
import com.android.purebilibili.feature.video.ui.components.resolveReplyMenuBindings
import com.android.purebilibili.feature.video.ui.components.videoCommentItemModifier
import com.android.purebilibili.feature.video.ui.components.videoCommentSkeletonItems
import com.android.purebilibili.feature.video.ui.section.ActionButtonsRow
import com.android.purebilibili.feature.video.ui.section.UpInfoSection
import com.android.purebilibili.feature.video.ui.section.VideoTitleWithDesc
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSection
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSectionActions
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSectionState
import com.android.purebilibili.feature.video.ui.section.AiSummarySheet
import com.android.purebilibili.feature.video.ui.section.VideoNoteListSheet
import com.android.purebilibili.feature.video.ui.section.VideoSupplementStatsActions
import com.android.purebilibili.feature.video.ui.section.VideoNoteDeleteConfirmDialog
import com.android.purebilibili.feature.video.ui.section.VideoNoteEditorSheet
import com.android.purebilibili.feature.video.viewmodel.CommentUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.SponsorContributionUiState
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementUiState
import com.android.purebilibili.feature.video.viewmodel.withEngagementUiState
import com.android.purebilibili.feature.video.viewmodel.SubReplyUiState
import com.android.purebilibili.feature.video.viewmodel.resolveVideoCommentSkeletonSlotCount
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import androidx.compose.ui.platform.LocalConfiguration
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun TabletCinemaLayout(
    playerState: VideoPlayerState,
    uiState: VideoPlaybackUiState,
    commentState: CommentUiState,
    engagementState: VideoEngagementUiState,
    subReplyState: SubReplyUiState,
    downloadProgress: Float,
    tabletCommentPanelWidthPreset: TabletCommentPanelWidthPreset,
    commentMemberDecorationsEnabled: Boolean,
    videoAiSummaryEntryEnabled: Boolean,
    videoNoteEnabled: Boolean,
    videoNoteDefaultCollapsed: Boolean,
    playbackActions: VideoDetailPlaybackActions,
    engagementActions: VideoDetailEngagementActions,
    commentActions: VideoDetailCommentActions,
    configuration: Configuration,
    isVerticalVideo: Boolean,
    sleepTimerMinutes: Int?,
    viewPoints: List<ViewPoint>,
    pbpProgressData: PbpProgressData?,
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
    danmakuHostActive: Boolean = true,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    showUpBadge: Boolean = true,
    onSearchKeywordClick: (String) -> Unit = {},
    onOpenBilibiliLink: ((String) -> Unit)? = null,
    currentPlayMode: com.android.purebilibili.feature.video.player.PlayMode =
        com.android.purebilibili.feature.video.player.PlayMode.SEQUENTIAL,
    onPlayModeClick: () -> Unit = {},
    forceCoverOnlyOnReturn: Boolean = false,
    predictiveBackCancelRecoveryGeneration: Int = 0,
    sponsorContributionState: SponsorContributionUiState = SponsorContributionUiState(),
    sponsorMarkers: List<SponsorProgressMarker> = emptyList(),
    sponsorSegmentInfo: List<SponsorProgressMarker> = emptyList(),
    liveSurfaceCardTransitionEnabled: Boolean = true,
    isPlayerSurfaceReady: Boolean = true,
) {
    val appContext = LocalContext.current
    val secondaryDefaultTab by SettingsManager
        .getTabletSecondaryDefaultTab(appContext)
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.TabletSecondaryDefaultTab.RELATED)
    val foldPosture = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current.posture
    val policy = remember(configuration.screenWidthDp, tabletCommentPanelWidthPreset, foldPosture) {
        resolveTabletCinemaLayoutPolicy(
            widthDp = configuration.screenWidthDp,
            commentWidthPreset = tabletCommentPanelWidthPreset,
            foldPosture = foldPosture,
        )
    }
    val success = uiState as? VideoPlaybackUiState.Success
    val danmakuChrome = rememberTabletDanmakuChromeState(danmakuManager)
    var pendingVideoShare by remember { mutableStateOf<VideoSharePayload?>(null) }
    val openVideoShareSheet: () -> Unit = {
        val info = (uiState as? VideoPlaybackUiState.Success)?.info
        if (info != null) {
            pendingVideoShare = buildVideoSharePayload(
                title = info.title,
                bvid = info.bvid,
                page = info.pages.indexOfFirst { it.cid == info.cid }.coerceAtLeast(0) + 1,
                positionMs = playerState.player.currentPosition.coerceAtLeast(0L),
                authorId = info.owner.mid,
                coverUrl = info.pic,
                upName = info.owner.name,
                playCountText = com.android.purebilibili.core.util.FormatUtils
                    .formatStat(info.stat.view.toLong()),
            )
        }
    }
    val initialCurtainState = remember(configuration.screenWidthDp) {
        resolveInitialCurtainState(configuration.screenWidthDp).name
    }
    var curtainStateName by rememberSaveable(bvid) { mutableStateOf(initialCurtainState) }
    val curtainState = remember(curtainStateName) {
        runCatching { TabletSideCurtainState.valueOf(curtainStateName) }
            .getOrDefault(resolveInitialCurtainState(configuration.screenWidthDp))
    }
    val detailRelatedVisible = rememberDetailRelatedVisibility().isVisible()
    var selectedTab by rememberSaveable(bvid, secondaryDefaultTab, detailRelatedVisible) {
        mutableIntStateOf(if (detailRelatedVisible) resolveTabletCinemaDefaultTab(secondaryDefaultTab) else 0)
    }
    val curtainPagerState = rememberPagerState(
        initialPage = selectedTab,
        pageCount = { if (detailRelatedVisible) 2 else 1 }
    )
    val curtainWidth by animateDpAsState(
        targetValue = resolveCurtainWidthDp(curtainState, policy).dp,
        animationSpec = tween(durationMillis = 240),
        label = "cinemaCurtainWidth"
    )

    LaunchedEffect(detailRelatedVisible) {
        if (!detailRelatedVisible && selectedTab != 0) {
            selectedTab = 0
        }
    }

    LaunchedEffect(success?.related?.size, commentState.replyCount, commentState.isRepliesLoading) {
        selectedTab = resolveCinemaSideCurtainSelectedTab(
            currentSelectedTab = selectedTab,
            replyCount = commentState.replyCount,
            isRepliesLoading = commentState.isRepliesLoading,
            hasRelatedVideos = !success?.related.isNullOrEmpty()
        )
    }
    LaunchedEffect(selectedTab) {
        if (curtainPagerState.currentPage != selectedTab) {
            animatePagerSelection(curtainPagerState, selectedTab)
        }
    }
    LaunchedEffect(curtainPagerState.currentPage) {
        if (selectedTab != curtainPagerState.currentPage) {
            selectedTab = curtainPagerState.currentPage
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        VideoShareSheetHost(
            payload = pendingVideoShare,
            onDismiss = { pendingVideoShare = null },
        )
        val padding = PaddingValues(
            top = max(WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), policy.horizontalPaddingDp.dp),
            bottom = max(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(), policy.horizontalPaddingDp.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = policy.horizontalPaddingDp.dp)
                .padding(padding)
                .consumeWindowInsets(padding),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CinemaStagePlayer(
                    playerState = playerState,
                    uiState = uiState,
                    commentStateHandle = androidx.compose.runtime.rememberUpdatedState(commentState),
                    playbackActions = playbackActions,
                    engagementActions = engagementActions,
                    engagementState = engagementState,
                    onBack = onBack,
                    onHomeClick = onHomeClick,
                    bvid = bvid,
                    coverUrl = coverUrl,
                    onNavigateToAudioMode = onNavigateToAudioMode,
                    onToggleFullscreen = onToggleFullscreen,
                    onPortraitFullscreen = onPortraitFullscreen,
                    isInPipMode = isInPipMode,
                    onPipClick = onPipClick,
                    sleepTimerMinutes = sleepTimerMinutes,
                    viewPoints = viewPoints,
                    pbpProgressData = pbpProgressData,
                    isVerticalVideo = isVerticalVideo,
                    isPortraitFullscreen = isPortraitFullscreen,
                    currentCodec = currentCodec,
                    onCodecChange = onCodecChange,
                    currentSecondCodec = currentSecondCodec,
                    onSecondCodecChange = onSecondCodecChange,
                    currentAudioQuality = currentAudioQuality,
                    onAudioQualityChange = onAudioQualityChange,
                    transitionEnabled = transitionEnabled,
                    danmakuHostActive = danmakuHostActive,
                    currentPlayMode = currentPlayMode,
                    onPlayModeClick = onPlayModeClick,
                    onRelatedVideoClick = onRelatedVideoClick,
                    playerMaxWidth = policy.playerMaxWidthDp.dp,
                    forceCoverOnlyOnReturn = forceCoverOnlyOnReturn,
                    predictiveBackCancelRecoveryGeneration = predictiveBackCancelRecoveryGeneration,
                    sponsorContributionState = sponsorContributionState,
                    sponsorMarkers = sponsorMarkers,
                    sponsorSegmentInfo = sponsorSegmentInfo,
                    liveSurfaceCardTransitionEnabled = liveSurfaceCardTransitionEnabled,
                    isPlayerSurfaceReady = isPlayerSurfaceReady,
                )

                if (success != null) {
                    CinemaMetaPanel(
                        success = success.withEngagementUiState(engagementState),
                        engagement = engagementState,
                        downloadProgress = downloadProgress,
                        videoAiSummaryEntryEnabled = videoAiSummaryEntryEnabled,
                        videoNoteEnabled = videoNoteEnabled,
                        videoNoteDefaultCollapsed = videoNoteDefaultCollapsed,
                        modifier = Modifier.weight(1f),
                        danmakuEnabled = danmakuChrome.enabled,
                        onDanmakuSendClick = playbackActions.showDanmakuSendDialog,
                        onDanmakuToggle = danmakuChrome.onToggle,
                        onFollowClick = engagementActions.toggleFollow,
                        onUpClick = onUpClick,
                        onFavoriteClick = { engagementActions.onFavoriteAction(false) },
                        onFavoriteLongClick = { engagementActions.onFavoriteAction(true) },
                        onLikeClick = engagementActions.toggleLike,
                        onDislikeClick = engagementActions.toggleDislike,
                        onCoinClick = engagementActions.openCoinDialog,
                        onTripleClick = engagementActions.doTripleAction,
                        onDownloadClick = playbackActions.openDownloadDialog,
                        onWatchLaterClick = engagementActions.toggleWatchLater,
                        onOpenComments = {
                            selectedTab = 0
                            curtainStateName = TabletSideCurtainState.OPEN.name
                        },
                        onCollectionEpisodeClick = onRelatedVideoClick,
                        onPageSelect = playbackActions.switchPage,
                        onOpenBilibiliLink = onOpenBilibiliLink,
                        onBgmClick = onBgmClick,
                        onRelatedVideoClick = onRelatedVideoClick,
                        onSearchKeywordClick = onSearchKeywordClick,
                        onRetryAiSummary = playbackActions.retryAiSummary,
                        onCreateNoteDraftFromAiSummary = playbackActions.createVideoNoteDraftFromAiSummary,
                        onOpenVideoNoteEditor = playbackActions.openVideoNoteEditor,
                        onCloseVideoNoteEditor = playbackActions.closeVideoNoteEditor,
                        onVideoNoteDocumentChange = playbackActions.updateVideoNoteEditorDocument,
                        onInsertVideoNoteTimestamp = playbackActions.currentVideoNoteTimestamp,
                        onVideoNoteTimestampClick = playbackActions.seekTo,
                        onSaveVideoNote = playbackActions.saveVideoNote,
                        onDeleteVideoNote = playbackActions.deleteVideoNote,
                        onRetryVideoNote = playbackActions.retryVideoNote,
                        onLoadMoreVideoNotes = playbackActions.loadMorePublicVideoNotes,
                        onShareVideo = openVideoShareSheet
                    )
                } else {
                    AppSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = AppShapes.container(ContainerLevel.Floating),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            AdaptiveLoadingIndicator()
                        }
                    }
                }
            }

            CinemaSideCurtain(
                state = curtainState,
                width = curtainWidth,
                selectedTab = selectedTab,
                pagerState = curtainPagerState,
                includeRelatedTab = detailRelatedVisible,
                onToggle = {
                    curtainStateName = when (curtainState) {
                        TabletSideCurtainState.OPEN -> TabletSideCurtainState.PEEK.name
                        TabletSideCurtainState.PEEK -> TabletSideCurtainState.OPEN.name
                        TabletSideCurtainState.HIDDEN -> TabletSideCurtainState.PEEK.name
                    }
                },
                onTabSelected = { tab ->
                    selectedTab = tab
                    curtainStateName = TabletSideCurtainState.OPEN.name
                },
                success = success,
                commentState = commentState,
                engagementState = engagementState,
                subReplyState = subReplyState,
                playbackActions = playbackActions,
                engagementActions = engagementActions,
                commentActions = commentActions,
                playerState = playerState,
                onUpClick = onUpClick,
                onRelatedVideoClick = onRelatedVideoClick,
                context = appContext,
                showUpBadge = showUpBadge,
                showIdentityDecorations = commentMemberDecorationsEnabled,
                onSearchKeywordClick = onSearchKeywordClick,
                onOpenBilibiliLink = onOpenBilibiliLink,
                onShareVideo = openVideoShareSheet
            )
        }
    }
}

@Composable
private fun CinemaStagePlayer(
    commentStateHandle: androidx.compose.runtime.State<com.android.purebilibili.feature.video.viewmodel.CommentUiState>,
    playerState: VideoPlayerState,
    uiState: VideoPlaybackUiState,
    playbackActions: VideoDetailPlaybackActions,
    engagementActions: VideoDetailEngagementActions,
    engagementState: VideoEngagementUiState,
    onBack: () -> Unit,
    onHomeClick: () -> Unit,
    bvid: String,
    coverUrl: String,
    onNavigateToAudioMode: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onPortraitFullscreen: () -> Unit,
    isInPipMode: Boolean,
    onPipClick: () -> Unit,
    sleepTimerMinutes: Int?,
    viewPoints: List<ViewPoint>,
    pbpProgressData: PbpProgressData?,
    isVerticalVideo: Boolean,
    isPortraitFullscreen: Boolean,
    currentCodec: String,
    onCodecChange: (String) -> Unit,
    currentSecondCodec: String,
    onSecondCodecChange: (String) -> Unit,
    currentAudioQuality: Int,
    onAudioQualityChange: (Int) -> Unit,
    transitionEnabled: Boolean,
    danmakuHostActive: Boolean,
    currentPlayMode: com.android.purebilibili.feature.video.player.PlayMode,
    onPlayModeClick: () -> Unit,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    playerMaxWidth: Dp,
    forceCoverOnlyOnReturn: Boolean,
    predictiveBackCancelRecoveryGeneration: Int,
    sponsorContributionState: SponsorContributionUiState,
    sponsorMarkers: List<SponsorProgressMarker>,
    sponsorSegmentInfo: List<SponsorProgressMarker>,
    liveSurfaceCardTransitionEnabled: Boolean = true,
    isPlayerSurfaceReady: Boolean = true,
) {
    val success = uiState as? VideoPlaybackUiState.Success
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val sourceRoute = LocalVideoCardSharedElementSourceRoute.current
    val sharedCoverShape = remember(sourceRoute) {
        RoundedCornerShape(resolveVideoSharedTransitionSourceCornerDp(sourceRoute).dp)
    }
    val playerContainerModifier = if (
        shouldEnableVideoCoverSharedTransition(
            transitionEnabled = transitionEnabled,
            hasSharedTransitionScope = sharedTransitionScope != null,
            hasAnimatedVisibilityScope = animatedVisibilityScope != null
        ) && !forceCoverOnlyOnReturn
    ) {
        with(requireNotNull(sharedTransitionScope)) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = com.android.purebilibili.core.ui.transition.videoCoverSharedElementKey(bvid)),
                animatedVisibilityScope = requireNotNull(animatedVisibilityScope),
                resizeMode = com.android.purebilibili.core.ui.transition
                    .resolveVideoCardSharedBoundsResizeMode(),
                clipInOverlayDuringTransition = OverlayClip(sharedCoverShape)
            )
        }
    } else {
        Modifier
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
    ) {
        val playerViewportWidthDp = resolveCinemaPlayerViewportWidthDp(
            availableWidthDp = maxWidth.value.toInt(),
            playerMaxWidthDp = playerMaxWidth.value.toInt(),
        )
        val playerWidth = playerViewportWidthDp.dp
        val videoHeight = if (forceCoverOnlyOnReturn) {
            playerWidth / VIDEO_SHARED_COVER_ASPECT_RATIO
        } else {
            playerWidth * 9f / 16f
        }
        PlayerAmbientLayout(
            modifier = Modifier.fillMaxWidth().align(Alignment.Center),
            playerModifier = playerContainerModifier
                .width(playerWidth)
                .height(videoHeight)
                .aspectRatio(playerWidth / videoHeight),
        ) {
            AppSurface(
                modifier = Modifier.fillMaxSize(),
                shape = AppShapes.container(ContainerLevel.Floating),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
            ) {
                VideoPlayerSection(
                    state = VideoPlayerSectionState(
                        playerState = playerState,
                        uiState = uiState,
                        engagementState = engagementState,
                        commentStateHandle = commentStateHandle,
                        isFullscreen = false,
                        isInPipMode = isInPipMode,
                        danmakuHostActive = danmakuHostActive,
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
                        currentCdnIndex = success?.currentCdnIndex ?: 0,
                        cdnCount = success?.cdnCount ?: 1,
                        cdnLineDiagnostics = success?.cdnLineDiagnostics.orEmpty(),
                        isCdnProbing = success?.isCdnProbing ?: false,
                        isAudioOnly = false,
                        sleepTimerMinutes = sleepTimerMinutes,
                        videoshotData = success?.videoshotData,
                        viewPoints = viewPoints,
                        pbpProgressData = pbpProgressData,
                        isVerticalVideo = isVerticalVideo,
                        isPortraitFullscreen = isPortraitFullscreen,
                        viewportWidthDpOverride = playerViewportWidthDp,
                        currentCodec = currentCodec,
                        currentSecondCodec = currentSecondCodec,
                        currentAudioQuality = currentAudioQuality,
                        currentPlayMode = currentPlayMode,
                        relatedVideos = success?.related ?: emptyList(),
                        forceCoverOnly = forceCoverOnlyOnReturn,
                        ugcSeason = success?.info?.ugc_season,
                        isFollowed = engagementState.isFollowing,
                        followStatusKnown = engagementState.followStatusKnown,
                        isFollowSubmitting = engagementState.isFollowSubmitting,
                        isTripleSubmitting = engagementState.isTripleSubmitting,
                        isLiked = engagementState.isLiked,
                        isDisliked = engagementState.isDisliked,
                        likeStatusKnown = engagementState.likeStatusKnown,
                        isCoined = engagementState.coinCount > 0,
                        isFavorited = engagementState.isFavorited,
                        sponsorContributionState = sponsorContributionState,
                        sponsorMarkers = sponsorMarkers,
                        sponsorSegmentInfo = sponsorSegmentInfo,
                    ),
                    actions = VideoPlayerSectionActions(
                    resolveNextWatch = playbackActions.resolveNextWatch,
                    playNextWatch = playbackActions.playNextWatch,
                        onSavePostcardToNote = playbackActions.openVideoNoteWithPostcard,
                        onJumpToLastPlayedPart = playbackActions.jumpToLastPlayedPart,
                        onDismissPartResumeNotice = playbackActions.dismissPartResumeNotice,
                        onToggleFullscreen = onToggleFullscreen,
                        onQualityChange = playbackActions.changeQuality,
                        onBack = onBack,
                        onHomeClick = onHomeClick,
                        menuActions = playbackActions.menuActions,
                        onQuickFavorite = { engagementActions.onFavoriteAction(true) },
                        onSendSameDanmaku = playbackActions.sendSameDanmaku,
                        onDoubleTapLike = engagementActions.toggleLike,
                        onReloadVideo = playbackActions.reloadVideo,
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
                        onRelatedVideoClick = onRelatedVideoClick,
                        onToggleFollow = engagementActions.toggleFollow,
                        onFollow = engagementActions.followOwner,
                        onToggleLike = engagementActions.toggleLike,
                        onDislike = engagementActions.toggleDislike,
                        onCoin = engagementActions.openCoinDialog,
                        onToggleFavorite = { engagementActions.onFavoriteAction(false) },
                        onTriple = engagementActions.doTripleAction,
                        onSubtitleTrackSelected = playbackActions.selectSubtitleTrack,
                        onDanmakuInputClick = playbackActions.showDanmakuSendDialog,
                        onOpenSponsorContributionEditor = playbackActions.openSponsorContributionEditor,
                        onSponsorSegmentSkip = playbackActions.skipListedSponsorSegment,
                        onSponsorContributionMarkWholeVideo = playbackActions.markWholeVideoAsSponsor,
                        onSponsorContributionEdit = playbackActions.editSponsorContribution,
                        onSponsorContributionSubmit = playbackActions.submitSponsorContribution,
                        onSponsorContributionCancel = playbackActions.cancelSponsorContribution,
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
}

@Composable
private fun CinemaMetaPanel(
    success: VideoPlaybackUiState.Success,
    engagement: VideoEngagementUiState,
    downloadProgress: Float,
    videoAiSummaryEntryEnabled: Boolean,
    videoNoteEnabled: Boolean,
    videoNoteDefaultCollapsed: Boolean,
    modifier: Modifier = Modifier,
    danmakuEnabled: Boolean,
    onDanmakuSendClick: () -> Unit,
    onDanmakuToggle: () -> Unit,
    onFollowClick: () -> Unit,
    onUpClick: (Long) -> Unit,
    onFavoriteClick: () -> Unit,
    onFavoriteLongClick: () -> Unit = {},
    onLikeClick: () -> Unit,
    onDislikeClick: () -> Unit = {},
    onCoinClick: () -> Unit,
    onTripleClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onOpenComments: () -> Unit,
    onCollectionEpisodeClick: (String, android.os.Bundle?) -> Unit,
    onPageSelect: (Int) -> Unit,
    onOpenBilibiliLink: ((String) -> Unit)?,
    onBgmClick: (BgmInfo) -> Unit = {},
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit = { _, _ -> },
    onSearchKeywordClick: (String) -> Unit = {},
    onRetryAiSummary: () -> Unit,
    onCreateNoteDraftFromAiSummary: () -> Unit,
    onOpenVideoNoteEditor: () -> Unit,
    onCloseVideoNoteEditor: () -> Unit,
    onVideoNoteDocumentChange: (VideoNoteEditorDocument) -> Unit,
    onInsertVideoNoteTimestamp: () -> com.android.purebilibili.feature.video.note.VideoNoteBlock.Timestamp?,
    onVideoNoteTimestampClick: (Long) -> Unit,
    onSaveVideoNote: (VideoNoteEditorDocument) -> Unit,
    onDeleteVideoNote: () -> Unit,
    onRetryVideoNote: () -> Unit,
    onLoadMoreVideoNotes: () -> Unit,
    onShareVideo: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val currentPageIndex = remember(success.info.cid, success.info.pages) {
        success.info.pages.indexOfFirst { it.cid == success.info.cid }.coerceAtLeast(0)
    }
    var showCollectionSheet by rememberSaveable(success.info.bvid) { mutableStateOf(false) }
    var confirmDeleteNote by rememberSaveable(success.info.bvid) { mutableStateOf(false) }
    val onShareVideoNote: (VideoNoteEditorDocument, Boolean) -> Unit = { document, isDraft ->
        ShareUtils.shareText(
            context = context,
            subject = document.title.ifBlank { success.info.title },
            text = buildVideoNoteShareText(
                videoTitle = success.info.title,
                bvid = success.info.bvid,
                document = document,
                isDraft = isDraft
            ),
            chooserTitle = context.getString(R.string.w10v_share_video_note)
        )
    }

    success.info.ugc_season?.let { season ->
        if (showCollectionSheet) {
            CollectionSheet(
                ugcSeason = season,
                currentVideoInfo = success.info,
                currentBvid = success.info.bvid,
                currentCid = success.info.cid,
                onDismiss = { showCollectionSheet = false },
                onEpisodeClick = { episode ->
                    showCollectionSheet = false
                    val navOptions = buildVideoNavigationOptions(targetCid = episode.cid)
                    onCollectionEpisodeClick(episode.bvid, navOptions)
                }
            )
        }
    }

    AppSurface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 0.dp),
        shape = AppShapes.container(ContainerLevel.Floating),
        color = resolveCinemaMetaPanelContainerColor(
            isDarkTheme = isDarkTheme,
            surfaceColor = MaterialTheme.colorScheme.surface
        )
    ) {
        val metaBlocks = remember(
            success.info.owner.mid,
            success.info.owner.name,
            success.info.ugc_season,
            success.info.pages.size
        ) {
            resolveCinemaMetaPanelBlocks(
                hasCollection = success.info.ugc_season != null,
                hasMultiplePages = success.info.pages.size > 1
            )
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = metaBlocks,
                key = { it.name },
                contentType = { it },
            ) { block ->
                when (block) {
                    CinemaMetaPanelBlock.ACTIONS -> {
                        if (success.info.owner.mid > 0L || success.info.owner.name.isNotBlank()) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val isWide = maxWidth >= 600.dp

                                AnimatedContent(
                                    targetState = isWide,
                                    label = "ActionUpInfoTransition"
                                ) { targetIsWide ->
                                    if (targetIsWide) {
                                        // 宽度足够，横排
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            CinemaMetaUpInfo(
                                                success = success,
                                                onOpenLiveRoom = onOpenBilibiliLink,
                                                isFollowing = engagement.isFollowing,
                                                followStatusKnown = engagement.followStatusKnown,
                                                onFollowClick = onFollowClick,
                                                onUpClick = onUpClick,
                                                danmakuEnabled = danmakuEnabled,
                                                onDanmakuSendClick = onDanmakuSendClick,
                                                onDanmakuToggle = onDanmakuToggle,
                                                modifier = Modifier.weight(1f)
                                            )
                                            CinemaMetaActions(
                                                success = success,
                                                engagement = engagement,
                                                likeStatusKnown = engagement.likeStatusKnown,
                                                downloadProgress = downloadProgress,
                                                context = context,
                                                onFavoriteClick = onFavoriteClick,
                                                onFavoriteLongClick = onFavoriteLongClick,
                                                onLikeClick = onLikeClick,
                                                onDislikeClick = onDislikeClick,
                                                onCoinClick = onCoinClick,
                                                onTripleClick = onTripleClick,
                                                onDownloadClick = onDownloadClick,
                                                onWatchLaterClick = onWatchLaterClick,
                                                onOpenComments = onOpenComments,
                                                onShareClick = onShareVideo,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    } else {
                                        // 宽度不足，竖排
                                        Column(Modifier.fillMaxWidth()) {
                                            CinemaMetaUpInfo(
                                                success = success,
                                                onOpenLiveRoom = onOpenBilibiliLink,
                                                isFollowing = engagement.isFollowing,
                                                followStatusKnown = engagement.followStatusKnown,
                                                onFollowClick = onFollowClick,
                                                onUpClick = onUpClick,
                                                danmakuEnabled = danmakuEnabled,
                                                onDanmakuSendClick = onDanmakuSendClick,
                                                onDanmakuToggle = onDanmakuToggle,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            CinemaMetaActions(
                                                success = success,
                                                engagement = engagement,
                                                likeStatusKnown = engagement.likeStatusKnown,
                                                downloadProgress = downloadProgress,
                                                context = context,
                                                onFavoriteClick = onFavoriteClick,
                                                onFavoriteLongClick = onFavoriteLongClick,
                                                onLikeClick = onLikeClick,
                                                onDislikeClick = onDislikeClick,
                                                onCoinClick = onCoinClick,
                                                onTripleClick = onTripleClick,
                                                onDownloadClick = onDownloadClick,
                                                onWatchLaterClick = onWatchLaterClick,
                                                onOpenComments = onOpenComments,
                                                onShareClick = onShareVideo,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            CinemaMetaActions(
                                success = success,
                                engagement = engagement,
                                likeStatusKnown = engagement.likeStatusKnown,
                                downloadProgress = downloadProgress,
                                context = context,
                                onFavoriteClick = onFavoriteClick,
                                onLikeClick = onLikeClick,
                                onDislikeClick = onDislikeClick,
                                onCoinClick = onCoinClick,
                                onTripleClick = onTripleClick,
                                onDownloadClick = onDownloadClick,
                                onWatchLaterClick = onWatchLaterClick,
                                onOpenComments = onOpenComments,
                                onShareClick = onShareVideo,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    CinemaMetaPanelBlock.INTRO -> {
                        CinemaVideoIntroSection(
                            success = success,
                            videoAiSummaryEntryEnabled = videoAiSummaryEntryEnabled,
                            videoNoteEnabled = videoNoteEnabled,
                            videoNoteDefaultCollapsed = videoNoteDefaultCollapsed,
                            onOpenBilibiliLink = onOpenBilibiliLink,
                            onBgmClick = onBgmClick,
                            onRelatedVideoClick = onRelatedVideoClick,
                            onSearchKeywordClick = onSearchKeywordClick,
                            onRetryAiSummary = onRetryAiSummary,
                            onCreateNoteDraftFromAiSummary = onCreateNoteDraftFromAiSummary,
                            onOpenVideoNoteEditor = onOpenVideoNoteEditor,
                            onRetryVideoNote = onRetryVideoNote,
                            onLoadMoreVideoNotes = onLoadMoreVideoNotes,
                            onDeleteVideoNoteClick = { confirmDeleteNote = true },
                            onShareVideoNote = { document -> onShareVideoNote(document, false) },
                            onPublicVideoNoteClick = { cvid, _ ->
                                onOpenBilibiliLink?.invoke("https://www.bilibili.com/read/cv$cvid")
                            }
                        )
                    }
                    CinemaMetaPanelBlock.COLLECTION -> {
                        success.info.ugc_season?.let { season ->
                            CollectionRow(
                                ugcSeason = season,
                                currentBvid = success.info.bvid,
                                currentCid = success.info.cid,
                                onClick = { showCollectionSheet = true }
                            )
                        }
                    }
                    CinemaMetaPanelBlock.PAGES -> {
                        if (success.info.pages.size > 1) {
                            PagesSelector(
                                pages = success.info.pages,
                                coverUrl = success.info.pic,
                                currentPageIndex = currentPageIndex,
                                onPageSelect = onPageSelect
                            )
                        }
                    }
                }
            }
        }
    }

    VideoNoteEditorSheet(
        noteState = success.videoNoteState,
        onDismiss = onCloseVideoNoteEditor,
        onDocumentChange = onVideoNoteDocumentChange,
        currentTimestampProvider = onInsertVideoNoteTimestamp,
        onTimestampClick = onVideoNoteTimestampClick,
        onShare = { document -> onShareVideoNote(document, success.videoNoteState.editorFromAiSummary) },
        onSave = onSaveVideoNote
    )

    VideoNoteDeleteConfirmDialog(
        visible = confirmDeleteNote,
        deleting = success.videoNoteState.deleting,
        onConfirm = {
            confirmDeleteNote = false
            onDeleteVideoNote()
        },
        onDismiss = { confirmDeleteNote = false }
    )
}

@Composable
private fun CinemaMetaActions(
    success: VideoPlaybackUiState.Success,
    engagement: VideoEngagementUiState,
    downloadProgress: Float,
    context: android.content.Context,
    onFavoriteClick: () -> Unit,
    onFavoriteLongClick: () -> Unit = {},
    onLikeClick: () -> Unit,
    onDislikeClick: () -> Unit = {},
    likeStatusKnown: Boolean = false,
    onCoinClick: () -> Unit,
    onTripleClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onOpenComments: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ActionButtonsRow(
        info = success.info,
        isFavorited = engagement.isFavorited,
        isLiked = engagement.isLiked,
        likeStatusKnown = likeStatusKnown,
        isDisliked = engagement.isDisliked,
        coinCount = engagement.coinCount,
        downloadProgress = downloadProgress,
        isInWatchLater = engagement.isInWatchLater,
        onFavoriteClick = onFavoriteClick,
        onFavoriteLongClick = onFavoriteLongClick,
        onLikeClick = onLikeClick,
        onDislikeClick = onDislikeClick,
        onCoinClick = onCoinClick,
        onTripleClick = onTripleClick,
        onDownloadClick = onDownloadClick,
        onWatchLaterClick = onWatchLaterClick,
        onCommentClick = onOpenComments,
        onShareClick = onShareClick,
        showCommentAction = false,
        modifier = modifier
    )
}

@Composable
private fun CinemaMetaUpInfo(
    success: VideoPlaybackUiState.Success,
    onOpenLiveRoom: ((String) -> Unit)?,
    isFollowing: Boolean,
    followStatusKnown: Boolean,
    onFollowClick: () -> Unit,
    onUpClick: (Long) -> Unit,
    danmakuEnabled: Boolean,
    onDanmakuSendClick: () -> Unit,
    onDanmakuToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    UpInfoSection(
        info = success.info,
        onOpenLiveRoom = onOpenLiveRoom,
        isFollowing = isFollowing,
        followStatusKnown = followStatusKnown,
        onFollowClick = onFollowClick,
        onUpClick = onUpClick,
        followerCount = success.ownerFollowerCount,
        videoCount = success.ownerVideoCount,
        modifier = modifier,
        trailingContent = {
            TabletSecondaryDanmakuActions(
                danmakuEnabled = danmakuEnabled,
                onDanmakuSendClick = onDanmakuSendClick,
                onDanmakuToggle = onDanmakuToggle,
            )
        },
    )
}

@Composable
private fun CinemaVideoIntroSection(
    success: VideoPlaybackUiState.Success,
    videoAiSummaryEntryEnabled: Boolean,
    videoNoteEnabled: Boolean,
    videoNoteDefaultCollapsed: Boolean,
    onBgmClick: (BgmInfo) -> Unit = {},
    onOpenBilibiliLink: ((String) -> Unit)? = null,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit = { _, _ -> },
    onSearchKeywordClick: (String) -> Unit = {},
    onRetryAiSummary: () -> Unit = {},
    onCreateNoteDraftFromAiSummary: () -> Unit = {},
    onOpenVideoNoteEditor: () -> Unit = {},
    onRetryVideoNote: () -> Unit = {},
    onLoadMoreVideoNotes: () -> Unit = {},
    onDeleteVideoNoteClick: () -> Unit = {},
    onShareVideoNote: (VideoNoteEditorDocument) -> Unit = {},
    onPublicVideoNoteClick: (Long, String) -> Unit = { _, _ -> }
) {
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var showAiSummarySheet by remember { mutableStateOf(false) }
    var showNoteListSheet by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            shape = AppShapes.container(ContainerLevel.Card),
            color = resolveCinemaIntroCardContainerColor(
                isDarkTheme = isDarkTheme,
                surfaceContainerLowColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            VideoTitleWithDesc(
                info = success.info,
                videoTags = success.videoTags,
                bgmList = com.android.purebilibili.feature.video.ui.section.resolveDisplayBgmList(
                    bgmInfo = success.bgmInfo,
                    bgmInfoList = success.bgmInfoList,
                    videoTags = success.videoTags,
                ),
                sponsorLabel = success.sponsorVideoLabel,
                trailingStatsContent = {
                    VideoSupplementStatsActions(
                        showAiSummary = videoAiSummaryEntryEnabled,
                        showNote = videoNoteEnabled,
                        onAiSummaryClick = { showAiSummarySheet = true },
                        onNoteClick = { showNoteListSheet = true },
                    )
                },
                onDescriptionUrlClick = onOpenBilibiliLink,
                onBgmClick = onBgmClick,
                onTagClick = onSearchKeywordClick
            )
        }
        AiSummarySheet(
            visible = showAiSummarySheet,
            aiSummary = success.aiSummary,
            promptState = success.aiSummaryPrompt,
            onDismiss = { showAiSummarySheet = false },
            onTimestampClick = null,
            onRetry = onRetryAiSummary,
            onCreateNoteDraft = {
                showAiSummarySheet = false
                onCreateNoteDraftFromAiSummary()
            }
        )
        VideoNoteListSheet(
            visible = showNoteListSheet,
            noteState = success.videoNoteState,
            isLoggedIn = success.isLoggedIn,
            onDismiss = { showNoteListSheet = false },
            onCreateOrEditClick = {
                showNoteListSheet = false
                onOpenVideoNoteEditor()
            },
            onRetryClick = onRetryVideoNote,
            onDeleteClick = {
                showNoteListSheet = false
                onDeleteVideoNoteClick()
            },
            onShareClick = onShareVideoNote,
            onPublicNoteClick = onPublicVideoNoteClick,
            onAuthorClick = { mid ->
                if (mid > 0L) onOpenBilibiliLink?.invoke("https://space.bilibili.com/$mid")
            },
            onLoadMore = onLoadMoreVideoNotes,
            onOfficialEditorClick = {
                showNoteListSheet = false
                onOpenBilibiliLink?.invoke(
                    "https://www.bilibili.com/h5/note-app?oid=${success.info.aid}&pagefrom=ugcvideo"
                )
            }
        )
    }
}

@Composable
private fun CinemaSideCurtain(
    state: TabletSideCurtainState,
    width: Dp,
    selectedTab: Int,
    pagerState: PagerState,
    includeRelatedTab: Boolean = true,
    onToggle: () -> Unit,
    onTabSelected: (Int) -> Unit,
    success: VideoPlaybackUiState.Success?,
    commentState: CommentUiState,
    engagementState: VideoEngagementUiState,
    subReplyState: SubReplyUiState,
    playbackActions: VideoDetailPlaybackActions,
    engagementActions: VideoDetailEngagementActions,
    commentActions: VideoDetailCommentActions,
    playerState: VideoPlayerState,
    onUpClick: (Long) -> Unit,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    context: android.content.Context,
    showUpBadge: Boolean,
    showIdentityDecorations: Boolean,
    onSearchKeywordClick: (String) -> Unit,
    onOpenBilibiliLink: ((String) -> Unit)?,
    onShareVideo: () -> Unit = {}
) {
    val transition = updateTransition(targetState = state, label = "SideCurtainAnimation")
    LaunchedEffect(subReplyState.visible) {
        if (subReplyState.visible) {
            onTabSelected(0)
        }
    }
    LaunchedEffect(selectedTab) {
        if (pagerState.currentPage != selectedTab) {
            if (transition.currentState == TabletSideCurtainState.OPEN) {
                animatePagerSelection(pagerState, selectedTab)
            } else {    // 动画中或关闭状态停用动画，避免卡动画
                pagerState.scrollToPage(selectedTab)
            }
        }
    }
    transition.AnimatedContent(
        modifier = Modifier.fillMaxHeight()
    ) { targetState ->
        Row(
            modifier = Modifier.fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AppSurface(
                onClick = onToggle,
                modifier = Modifier
                    .width(48.dp)
                    .fillMaxHeight(),
                color = Color.Transparent
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        imageVector = if (targetState == TabletSideCurtainState.OPEN) {
                            Icons.Outlined.KeyboardDoubleArrowRight
                        } else {
                            Icons.Outlined.KeyboardDoubleArrowLeft
                        },
                        contentDescription = stringResource(R.string.w10v_toggle_sidebar),
                        tint = AppContentColors.secondaryText()
                    )
                }
            }

            if (targetState != TabletSideCurtainState.HIDDEN) {
                AppSurface(
                    modifier = Modifier
                        .width(width)
                        .fillMaxHeight()
                        .animateContentSize(),
                    shape = AppShapes.container(ContainerLevel.Floating),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ) {
                    if (targetState == TabletSideCurtainState.PEEK) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            AppIconButton(onClick = { onTabSelected(0) }) {
                                AppIcon(
                                    imageVector = Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = "comments"
                                )
                            }
                            if (includeRelatedTab) {
                                Spacer(modifier = Modifier.height(10.dp))
                                AppIconButton(onClick = { onTabSelected(1) }) {
                                    AppIcon(
                                        imageVector = Icons.AutoMirrored.Outlined.PlaylistPlay,
                                        contentDescription = "related videos"
                                    )
                                }
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (includeRelatedTab) {
                                    TabletSecondaryLiquidTabRow(
                                        labels = listOf(stringResource(R.string.w10v_comments), stringResource(R.string.w10v_related_videos)),
                                        selectedIndex = pagerState.tabSelectedPage,
                                        onSelected = onTabSelected,
                                        indicatorPositionProvider = {
                                            pagerState.tabIndicatorPosition
                                        },
                                        isScrollInProgressProvider = { pagerState.isScrollInProgress },
                                    )
                                } else {
                                    AppText(
                                        text = stringResource(R.string.w10v_comments),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = false,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalPriorityHorizontalPagerSwipe(pagerState),
                            ) { page ->
                                when {
                                    success == null -> {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AdaptiveLoadingIndicator()
                                        }
                                    }

                                    page == 0 || !includeRelatedTab -> {
                                        CinemaCommentsPane(
                                            success = success,
                                            commentState = commentState,
                                            engagementState = engagementState,
                                            subReplyState = subReplyState,
                                            playbackActions = playbackActions,
                                            engagementActions = engagementActions,
                                            commentActions = commentActions,
                                            playerState = playerState,
                                            onUpClick = onUpClick,
                                            context = context,
                                            onRelatedVideoClick = onRelatedVideoClick,
                                            showIdentityDecorations = showIdentityDecorations,
                                            onSearchKeywordClick = onSearchKeywordClick,
                                            onOpenBilibiliLink = onOpenBilibiliLink,
                                            onShareVideo = onShareVideo
                                        )
                                    }

                                    else -> {
                                        CinemaRelatedPane(
                                            success = success,
                                            onRelatedVideoClick = onRelatedVideoClick,
                                            onUpClick = onUpClick,
                                            context = context,
                                            showUpBadge = showUpBadge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CinemaCommentsPane(
    success: VideoPlaybackUiState.Success,
    commentState: CommentUiState,
    engagementState: VideoEngagementUiState,
    subReplyState: SubReplyUiState,
    playbackActions: VideoDetailPlaybackActions,
    engagementActions: VideoDetailEngagementActions,
    commentActions: VideoDetailCommentActions,
    playerState: VideoPlayerState,
    onUpClick: (Long) -> Unit,
    context: android.content.Context,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    showIdentityDecorations: Boolean,
    onSearchKeywordClick: (String) -> Unit,
    onOpenBilibiliLink: ((String) -> Unit)?,
    onShareVideo: () -> Unit = {}
) {
    val avatarPushEnabled = com.android.purebilibili.feature.video.ui.components.rememberCommentAvatarPushEnabled()
    val commentAppearance = rememberVideoCommentAppearance()
    val listState = rememberLazyListState()
    // 首屏骨架按视口高度铺够槽位：少铺会让列表在数据到达时被撑长、整体跳一下。
    val commentSkeletonSlotCount = resolveVideoCommentSkeletonSlotCount(
        LocalConfiguration.current.screenHeightDp
    )
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val openCommentUrl: (String) -> Unit = openCommentUrl@{ rawUrl ->
        val url = rawUrl.trim()
        if (url.isEmpty()) return@openCommentUrl
        if (onOpenBilibiliLink != null) {
            onOpenBilibiliLink(url)
            return@openCommentUrl
        }
        when (val target = resolveCommentUrlNavigationTarget(url)) {
            is CommentUrlNavigationTarget.Video -> {
                onRelatedVideoClick(target.videoId, null)
                return@openCommentUrl
            }

            is CommentUrlNavigationTarget.Search -> {
                onSearchKeywordClick(target.keyword)
                return@openCommentUrl
            }

            is CommentUrlNavigationTarget.Space -> {
                onUpClick(target.mid)
                return@openCommentUrl
            }

            null -> Unit
        }
        runCatching { uriHandler.openUri(url) }
    }
    var showImagePreview by remember { mutableStateOf(false) }
    var previewImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var previewInitialIndex by remember { mutableIntStateOf(0) }
    var sourceRect by remember { mutableStateOf<ImagePreviewSourceAnchor?>(null) }
    var previewTextContent by remember { mutableStateOf<ImagePreviewTextContent?>(null) }
    // 这里只观察列表位置；加载、错误和末页状态由下面带 key 的 effect 读取最新参数。
    val shouldLoadMore by remember(listState) {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount
            val lastVisibleItem = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            totalItems > 0 && lastVisibleItem >= totalItems - 3
        }
    }

    LaunchedEffect(
        shouldLoadMore,
        commentState.isRepliesLoading,
        commentState.isRepliesRefreshing,
        commentState.repliesError,
        commentState.isRepliesEnd,
        commentState.replies.size,
        commentState.nextPage,
    ) {
        if (
            shouldLoadMore &&
            !commentState.isRepliesLoading &&
            !commentState.isRepliesRefreshing &&
            commentState.repliesError == null &&
            !commentState.isRepliesEnd
        ) {
            commentActions.loadComments()
        }
    }

    if (showImagePreview && previewImages.isNotEmpty()) {
        ImagePreviewDialog(
            images = previewImages,
            initialIndex = previewInitialIndex,
            sourceRect = sourceRect?.rect,
            sourceRects = sourceRect?.galleryRects.orEmpty(),
            sourceCornerRadiusDp = sourceRect?.cornerRadiusDp
                ?: AppShapes.containerCornerDp(ContainerLevel.Field).value,
            textContent = previewTextContent,
            onDismiss = {
                showImagePreview = false
                previewTextContent = null
            }
        )
    }

    if (subReplyState.visible) {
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
            },
            onImagePreview = { images, index, rect, textContent ->
                previewImages = images
                previewInitialIndex = index
                sourceRect = rect
                previewTextContent = textContent
                showImagePreview = true
            },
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
            showIdentityDecorations = showIdentityDecorations,
            onAvatarClick = { mid -> mid.toLongOrNull()?.let(onUpClick) ?: Unit }
        )
    } else {
        val commentGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
        val commentBarGlassEnabled = rememberVideoCommentBarGlassEnabled()
        val commentListBottomPadding = resolveBottomInputBarContentBottomPadding(
            showBar = true,
            floatingLiquidGlass = commentBarGlassEnabled,
            showActionButtonsFallback = false,
            replyButtonBottomInset = commentReplyButtonBottomInset(),
            compactCommentButton = true,
        )
        var showCommentSearchSheet by remember { mutableStateOf(false) }
        StatusBarScrollableContent(listState, enabled = !showCommentSearchSheet && !showImagePreview)
        val commentDockVisibility = remember { MutableTransitionState(true) }
        val commentChromeBackdropSource = if (commentGlassEnabled || commentBarGlassEnabled) {
            rememberCommentDockBackdrop(
                visibilityState = commentDockVisibility,
                contentReady = commentBarGlassEnabled,
                otherConsumerVisible = commentGlassEnabled && showCommentSearchSheet,
            )
        } else null
        val commentChromeBackdrop = commentChromeBackdropSource?.backdrop
        Column(modifier = Modifier.fillMaxSize()) {
            CommentSortHeader(
                count = commentState.replyCount,
                sortMode = commentState.sortMode,
                onSortModeChange = { mode ->
                    commentActions.setSortMode(mode)
                    scope.launch {
                        SettingsManager.setCommentDefaultSortMode(context, mode.apiMode)
                    }
                },
                onSearchClick = { showCommentSearchSheet = true },
                compactTypography = true,
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AdaptivePullToRefreshBox(
                isRefreshing = commentState.isRepliesRefreshing,
                onRefresh = commentActions.refreshComments,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(commentChromeBackdropSource?.modifier ?: Modifier),
                    contentPadding = PaddingValues(bottom = commentListBottomPadding)
                ) {
            commentSectionNotice(commentState.pageControl)
            commentState.voteCard?.let { card ->
                item(key = "curtain_vote_${card.voteId}") {
                    com.android.purebilibili.feature.video.ui.components.VideoCommentVoteCard(
                        card = card,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
            }
            val repliesError = commentState.repliesError
            if (repliesError != null) {
                item(key = "cinema_comment_refresh_error") {
                    com.android.purebilibili.feature.video.ui.components.VideoCommentLoadError(
                        message = repliesError,
                        onRetry = { if (commentState.replies.isNotEmpty() && !commentState.isRepliesEnd) commentActions.loadComments() else commentActions.refreshComments() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (commentState.replies.isEmpty() && commentState.voteCard == null) Modifier.fillParentMaxHeight(0.7f) else Modifier),
                    )
                }
            }
            items(
                items = commentState.replies,
                key = { "curtain_reply_${it.rpid}" },
                contentType = { resolveReplyItemContentType(it) }
            ) { reply ->
                val menuBindings = resolveReplyMenuBindings(
                    item = reply,
                    currentMid = commentState.currentMid,
                    upMid = success.info.owner.mid,
                    pinnedReplyIds = commentState.pinnedReplyIds,
                    callbacks = commentActions.replyMenuCallbacks(),
                )
                ReplyItemView(
                    modifier = videoCommentItemModifier(),
                    avatarListState = listState.takeIf { avatarPushEnabled },
                    avatarItemKey = "curtain_reply_${reply.rpid}",
                    item = reply,
                    upMid = success.info.owner.mid,
                    showUpFlag = commentState.showUpFlag,
                    showIdentityDecorations = showIdentityDecorations,
                    isPinned = menuBindings.isPinned,
                    emoteMap = success.emoteMap,
                    onClick = {},
                    onSubClick = commentActions.openSubReply,
                    onTimestampClick = { positionMs ->
                        seekPlayerFromUserAction(playerState.player, positionMs)
                    },
                    maxTimestampMs = success.videoDurationMs.takeIf { it > 0L },
                    onImagePreview = { images, index, rect, textContent ->
                        previewImages = images
                        previewInitialIndex = index
                        sourceRect = rect
                        previewTextContent = textContent
                        showImagePreview = true
                    },
                    onLikeClick = { commentActions.likeComment(reply.rpid) },
                    onHateClick = { commentActions.hateComment(reply.rpid) },
                    isLiked = reply.rpid in commentState.likedComments,
                    isHated = reply.rpid in commentState.hatedComments,
                    onReplyClick = { playbackActions.replyTo(reply) },
                    onReportClick = menuBindings.onReportClick,
                    canToggleTop = menuBindings.canToggleTop,
                    onToggleTopClick = menuBindings.onToggleTopClick,
                    onCheckFraudClick = menuBindings.onCheckFraudClick,
                    onDeleteClick = if (
                        commentState.currentMid > 0 && reply.mid == commentState.currentMid
                    ) {
                        { commentActions.startDissolve(reply.rpid) }
                    } else {
                        null
                    },
                    onUrlClick = openCommentUrl,
                    onAvatarClick = { mid ->
                        mid.toLongOrNull()?.let(onUpClick)
                    }
                )
            }
            // 首包尚未完成或正在刷新时保留骨架；完成后正常显示真实空态。
            val pendingFirstLoad = commentState.replies.isEmpty() &&
                commentState.repliesError == null &&
                (commentState.isRepliesRefreshing || (commentState.nextPage <= 1 && !commentState.isRepliesEnd))
            if (
                (commentState.isRepliesLoading || pendingFirstLoad) &&
                commentState.replies.isEmpty()
            ) {
                // 骨架拆成多个独立 lazy item（而不是 1 个 item 里塞 5 行）：数据到达时是
                // 一个槽位换一个槽位，列表锚点不失效，不会整体跳一下。
                videoCommentSkeletonItems(
                    slotCount = commentSkeletonSlotCount,
                    keyPrefix = "cinema_comment_skeleton_",
                )
            } else if (commentState.isRepliesLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AdaptiveLoadingIndicator()
                    }
                }
            }
            if (
                commentState.replies.isEmpty() &&
                !commentState.isRepliesLoading &&
                !commentState.isRepliesRefreshing &&
                !pendingFirstLoad &&
                commentState.repliesError == null
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AppText(
                            text = commentState.pageControl?.emptyMessage()?.takeIf { it.isNotBlank() } ?: stringResource(R.string.w10v_no_comments_check_related),
                            style = MaterialTheme.typography.bodyMedium,
                            color = commentAppearance.secondaryTextColor
                        )
                    }
                }
            }
            }
            }

            BottomInputBar(
                modifier = Modifier.align(Alignment.BottomCenter),
                floatingLiquidGlass = commentBarGlassEnabled,
                glassVisibilityState = commentDockVisibility,
                isLiked = engagementState.isLiked,
                likeStatusKnown = engagementState.likeStatusKnown,
                isFavorited = engagementState.isFavorited,
                isCoined = engagementState.coinCount > 0,
                onLikeClick = engagementActions.toggleLike,
                onFavoriteClick = { engagementActions.onFavoriteAction(false) },
                onFavoriteLongClick = { engagementActions.onFavoriteAction(true) },
                onCoinClick = engagementActions.openCoinDialog,
                onShareClick = onShareVideo,
                onCommentClick = playbackActions.openRootCommentComposer,
                backdrop = commentChromeBackdrop,
                isScrollInProgressProvider = { listState.isScrollInProgress },
                scrollPositionProvider = {
                    listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
                },
                showActionButtons = false,
                compactCommentButton = true,
            )

            if (showCommentSearchSheet) {
                CommentSearchSheet(
                    replies = commentState.replies,
                    upMid = success.info.owner.mid,
                    onCommentClick = { reply ->
                        playbackActions.replyTo(reply)
                    },
                    onSubReplyClick = commentActions.openSubReply,
                    onDismiss = { showCommentSearchSheet = false },
                    miuixBackdrop = commentChromeBackdrop,
                )
            }

            }
        }
    }
}

@Composable
private fun CinemaRelatedPane(
    success: VideoPlaybackUiState.Success,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    onUpClick: (Long) -> Unit,
    context: android.content.Context,
    showUpBadge: Boolean
) {
    val visibleRelatedVideos = success.related
    val relatedVideoCardLayout = rememberRelatedVideoCardLayout()
    val listState = rememberLazyListState()
    val showBackToTop by remember(listState) {
        derivedStateOf {
            shouldShowVideoCommentBackToTop(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
            )
        }
    }
    val backToTopButtonEnabled = rememberBackToTopButtonEnabled()
    val scope = rememberCoroutineScope()

    val relatedChromeSource = if (com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled) {
        com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource()
    } else {
        null
    }
    val relatedChromeBackdrop = relatedChromeSource?.takeIf { it.isReady }?.backdrop

    Box(modifier = Modifier.fillMaxSize()) {
        RelatedVideoList(
            cardLayout = relatedVideoCardLayout,
            modifier = Modifier
                .fillMaxSize()
                .then(relatedChromeSource?.modifier ?: Modifier),
            state = listState,
            contentPadding = PaddingValues(vertical = 8.dp)
        ) { cardPresentation ->
            val relatedRows = chunkRelatedVideosForHomeStyleGrid(visibleRelatedVideos)
            itemsIndexed(
                items = relatedRows,
                key = { rowIndex, row ->
                    val first = row.firstOrNull()
                    resolveIndexedVideoLazyKey(
                        namespace = "cinema_related_row",
                        index = rowIndex,
                        bvid = first?.bvid.orEmpty(),
                        aid = first?.aid ?: 0L,
                        cid = first?.cid ?: 0L
                    )
                }
            ) { _, row ->
                CompositionLocalProvider(
                    LocalVideoCardSharedElementSourceRoute provides
                        com.android.purebilibili.feature.video.ui.components.resolveRelatedVideoCardHostRoute(
                            LocalVideoCardSharedElementSourceRoute.current, success.info.bvid,
                        )
                ) {
                    RelatedVideoGridRow(
                        videos = row,
                        cardLayout = relatedVideoCardLayout,
                        cardPresentation = cardPresentation,
                        followingMids = success.followingMids,
                        showUpBadge = showUpBadge,
                        onVideoClick = { video ->
                            val navOptions = buildVideoNavigationOptions(
                                targetCid = video.cid,
                                coverUrl = video.pic,
                                fromRecommendation = true,
                            ) ?: android.os.Bundle.EMPTY
                            onRelatedVideoClick(video.bvid, navOptions)
                        },
                        onUpClick = onUpClick,
                    )
                }
            }
            if (visibleRelatedVideos.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AppText(
                            text = stringResource(R.string.w10v_no_related_videos_temp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.secondaryText()
                        )
                    }
                }
            }
        }

        AppLiquidGlassBackToTopButton(
            backdrop = relatedChromeBackdrop,
            visible = backToTopButtonEnabled && showBackToTop,
            statusBarCanScroll = { listState.canScrollBackward },
            onClick = {
                scope.launch {
                    listState.animateScrollToTop()
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
        )
    }
}
