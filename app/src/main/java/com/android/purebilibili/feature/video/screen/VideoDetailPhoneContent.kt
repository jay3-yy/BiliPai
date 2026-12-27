package com.android.purebilibili.feature.video.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.feature.video.ui.components.VideoDetailSkeleton
import com.android.purebilibili.feature.video.ui.components.VideoDetailSkeletonLayer
import com.android.purebilibili.feature.video.ui.components.rememberCommentDockBackdrop
import com.android.purebilibili.feature.video.ui.components.commentThreadNavigationBlur
import com.android.purebilibili.feature.video.viewmodel.CommentSubjectKey
import com.android.purebilibili.feature.video.viewmodel.resolveReplyCount
import com.android.purebilibili.core.ui.AppContentColors

import android.content.Context
import android.os.Build
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.blur.ChromeBackdropSource
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.shouldAllowRuntimeShaderBackedHazeEffect
import com.android.purebilibili.core.ui.rememberAppChevronUpIcon
import com.android.purebilibili.data.model.response.BgmInfo
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.feature.video.share.VideoSharePayload
import com.android.purebilibili.feature.video.share.VideoShareSheet
import com.android.purebilibili.feature.video.share.buildVideoSharePayload
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.ui.components.BottomInputBar
import com.android.purebilibili.feature.video.ui.components.commentReplyButtonBottomInset
import com.android.purebilibili.feature.video.ui.components.resolveBottomInputBarContentBottomPadding
import com.android.purebilibili.feature.video.ui.components.shouldUseFloatingLiquidBottomInputBar
import com.android.purebilibili.feature.home.components.BottomBarMatchedReusableLiquidDock
import com.android.purebilibili.feature.home.components.resolveFloatingDockGeometryScale
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.feature.video.viewmodel.CommentUiState
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.withEngagementUiState
import com.android.purebilibili.feature.video.viewmodel.toEngagementSeed
import com.android.purebilibili.feature.video.player.PlaylistItem
import dev.chrisbanes.haze.HazeState
import com.android.purebilibili.core.ui.blur.hazeEffectCompat
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsManager

@Composable
internal fun VideoDetailPhoneBody(
    currentBvid: String,
    uiState: VideoPlaybackUiState,
    detailContentState: VideoPlaybackUiState.Success?,
    detailShellSharedBoundsEnabled: Boolean,
    navigationOwnsEntryMotion: Boolean,
    keepLoadedContentForBackPreview: Boolean,
    suppressEnterFadeAfterBackPreview: Boolean,
    isTransitionFinished: Boolean,
    isLeaving: Boolean,
    deferVideoDetailEntryContent: Boolean,
    entryRelatedReady: Boolean,
    headerSettings: SettingsManager.VideoDetailHeaderSettings?,
    detailRelatedVisibility: DetailRelatedVisibility,
    suppressPhoneDetailBodyForDirectPortrait: Boolean,
    detachSecondaryContentForReturn: Boolean,
    isPhoneTheaterActive: Boolean,
    phoneTheaterController: TabletTheaterModeController?,
    onRetry: () -> Unit,
    modifier: Modifier,
    successContent: @Composable (VideoPlaybackUiState.Success, Boolean, Boolean, State<Float>, SettingsManager.VideoDetailHeaderSettings) -> Unit,
) {
    // 「竖屏直达」morph 期间不绘制详情 body，避免先露出简介/评论再跳竖全屏。
    // 错误态仍展示，避免黑屏无法重试。
    key(currentBvid) {
        val navigationOwnsContentVisibility =
            detailShellSharedBoundsEnabled || navigationOwnsEntryMotion
        val keepContentVisibleAfterBackPreview =
            keepLoadedContentForBackPreview || suppressEnterFadeAfterBackPreview
        val detailContentVisible = shouldShowVideoDetailContent(
            isTransitionFinished = isTransitionFinished || keepContentVisibleAfterBackPreview,
            isLeaving = isLeaving,
            rootTransitionOwnsContentAlpha = navigationOwnsContentVisibility,
            keepContentVisibleAfterBackPreview = keepContentVisibleAfterBackPreview,
            deferFreshEntryContent = deferVideoDetailEntryContent,
        )
        val readyForSkeletonReveal = shouldRevealPhoneDetailContentFromSkeleton(
            hasDetailContent = detailContentState != null,
            detailContentVisible = detailContentVisible && headerSettings != null,
            entryRelatedReady = entryRelatedReady,
            relatedAlreadyLoaded = detailContentState?.relatedLoadState ==
                VideoPlaybackUiState.RelatedLoadState.READY,
            showRelatedSection = detailRelatedVisibility == DetailRelatedVisibility.VISIBLE,
        )
        val skeletonHandoffReveal = rememberVideoDetailLateContentReveal(
            animateOnMount = false,
            contentVisible = readyForSkeletonReveal,
        )
        val skeletonHandoffActive by remember(skeletonHandoffReveal) {
            derivedStateOf { skeletonHandoffReveal.value < 1f }
        }
        val showBody = (!suppressPhoneDetailBodyForDirectPortrait &&
            !detachSecondaryContentForReturn) || uiState is VideoPlaybackUiState.Error
        val loadingState = uiState as? VideoPlaybackUiState.Loading
        val showSkeleton = showBody && if (detailContentState != null) {
            skeletonHandoffActive || (!detailContentVisible && !isLeaving)
        } else loadingState?.retryAttempt == 0
        val phoneTheaterBodyAlpha by animateFloatAsState(
            targetValue = if (isPhoneTheaterActive) PHONE_THEATER_BODY_DIM_ALPHA else 1f,
            label = "phoneTheaterBodyAlpha",
        )
        // 保留同一骨架节点直到正文盖住它，避免首帧重新创建与测量整套占位。
        Column(
            modifier = modifier
                .then(if (isPhoneTheaterActive) Modifier.background(Color.Black) else Modifier)
        ) {
            if (isPhoneTheaterActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = "影院暗场模式",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    AppText(
                        text = "退出影院",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier
                            .clip(AppShapes.container(ContainerLevel.Pill))
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable { phoneTheaterController?.toggle() }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = phoneTheaterBodyAlpha }
            ) {
                if (showSkeleton) {
                    // 骨架保持满不透明，由上方带不透明底色的正文 0→1 覆盖淡入，
                    // 避免两层同时半透明在 t=0.5 出现 25% 透明下陷闪底色。
                    VideoDetailSkeletonLayer(loading = detailContentState == null && !isLeaving) {
                        VideoDetailSkeleton(
                            showRelatedSkeleton = detailRelatedVisibility == DetailRelatedVisibility.VISIBLE,
                        )
                    }
                }
                when {
                    !showBody -> Unit
                    detailContentState == null && loadingState != null &&
                        loadingState.retryAttempt > 0 -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                AdaptiveLoadingIndicator()
                                Spacer(Modifier.height(16.dp))
                                AppText(
                                    text = "正在重试 ${loadingState.retryAttempt}/${loadingState.maxAttempts}...",
                                    color = AppContentColors.secondaryText(),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }

                    detailContentState != null && headerSettings != null -> successContent(
                        detailContentState,
                        detailContentVisible,
                        navigationOwnsContentVisibility,
                        skeletonHandoffReveal,
                        headerSettings,
                    )

                    uiState is VideoPlaybackUiState.Error -> {
                        VideoDetailErrorContent(
                            errorState = uiState,
                            onRetry = onRetry,
                        )
                    }
                }
            }
        }
    }
}

/** 顶部渐进模糊、评论输入栏和队列共用正文，避免底栏再次录入整页及其玻璃层。 */
@Composable
internal fun rememberVideoContentBackdrop(
    dockVisibility: MutableTransitionState<Boolean>,
    floatingDock: Boolean,
    showCommentEntry: Boolean,
    showQueue: Boolean,
): ChromeBackdropSource? {
    val theme = LocalAppThemeConfig.current
    val headerGlass = theme.liquidGlassEnabled
    val progressive = headerGlass && theme.progressiveTopBlurEnabled && !theme.headerBlurEnabled
    if (!headerGlass && !floatingDock) return null
    return rememberCommentDockBackdrop(
        visibilityState = dockVisibility,
        contentReady = floatingDock && showCommentEntry,
        otherConsumerVisible = headerGlass || (floatingDock && showQueue),
        progressiveTopBlur = progressive,
        recordingAllowed = com.android.purebilibili.core.ui.blur.chromeBackdropAllowed(progressive) && !isLowBlurBudgetForced(),
    )
}

@Composable
internal fun VideoDetailPhoneSuccessContentLayer(
    success: VideoPlaybackUiState.Success,
    introListState: LazyListState,
    commentListState: LazyListState,
    videoContentPagerState: PagerState,
    commentStateHandle: androidx.compose.runtime.State<CommentUiState>,
    engagementState: VideoEngagementUiState,
    androidNativeLiquidGlassEnabled: Boolean,
    commentMemberDecorationsEnabled: Boolean,
    playbackActions: VideoDetailPlaybackActions,
    engagementActions: VideoDetailEngagementActions,
    commentActions: VideoDetailCommentActions,
    context: Context,
    sortPreferenceScope: CoroutineScope,
    playerState: VideoPlayerState,
    hazeState: HazeState,
    detailContentVisible: Boolean,
    relatedContentReady: Boolean = true,
    isLeaving: Boolean,
    navigationOwnsContentVisibility: Boolean,
    shouldShowExternalPlaylistQueueBar: Boolean,
    selectedVideoContentTabIndex: Int,
    useTabletLayout: Boolean,
    isFullscreenMode: Boolean,
    isPortraitFullscreen: Boolean,
    showCommentInput: Boolean,
    isCommentThreadVisible: Boolean,
    showFavoriteFolderDialog: Boolean,
    downloadProgress: androidx.compose.runtime.State<Float>,
    danmakuEnabledForDetail: Boolean,
    /**
     * 详情页共享的弹幕会话。
     *
     * 必须由上层（与播放器、Overlay 同一份）传入，不能在正文层自行 acquire：
     * 自行 acquire 会以不同的 key 再开一个会话，导致此处切换弹幕开关改动的是另一个
     * manager 实例（功能失效），并在切集时产生额外 acquire/release 与渲染器重建。
     */
    danmakuManager: DanmakuManager,
    isQuickReturnLimitedForSharedElements: Boolean,
    transitionEnabled: Boolean,
    sourceRouteForSharedElement: String?,
    isPlayerCollapsed: Boolean,
    onBgmClick: (BgmInfo) -> Unit,
    homeUpBadgesVisible: Boolean,
    isVideoPlaying: Boolean,
    onSelectedTabChange: (Int) -> Unit,
    openFavoriteFolders: (VideoFavoriteEntryPoint, isLongPress: Boolean) -> Unit,
    navigateToUserSpaceFromVideo: (Long) -> Unit,
    navigateToRelatedVideo: (String, android.os.Bundle?) -> Unit,
    openCommentUrl: (String) -> Unit,
    onSearchKeywordClick: (String) -> Unit,
    onOpenBilibiliLink: ((String) -> Unit)?,
    externalPlaylistQueueTitle: String,
    playlistItems: List<PlaylistItem>,
    onShowExternalPlaylistQueueSheet: () -> Unit,
    commentThreadCoveredBlurProgressProvider: () -> Float = { 0f },
    commentPullToRefreshEnabled: Boolean = true,
    contentReveal: androidx.compose.runtime.State<Float>,
    entrySettings: SettingsManager.VideoDetailHeaderSettings,
    onBodyPlaced: () -> Unit,
    detailRelatedVisibility: DetailRelatedVisibility = rememberDetailRelatedVisibility(),
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val engagementSuccess = success.withEngagementUiState(engagementState)
    val engagementPresentation = engagementSuccess.toEngagementSeed()
    var pendingVideoShare by remember { mutableStateOf<VideoSharePayload?>(null) }
    val shareAnchorState = remember(success.info.bvid) { com.android.purebilibili.feature.video.share.VideoShareAnchorState() }
    // Android 16 ART 曾拒绝校验 VideoDetailScreen 中捕获过多状态的匿名 Compose lambda。
    // 保持这个成功态为命名边界，避免 R8/Compose 再生成单个超大内容块。
    androidx.compose.runtime.CompositionLocalProvider(
        com.android.purebilibili.feature.video.share.LocalVideoShareAnchorState provides shareAnchorState,
    ) {
    key(success.info.bvid) {
        Box(modifier = Modifier.fillMaxSize().videoInputDiagnostics("detail_body") {
            "fullscreen=$isFullscreenMode portraitFs=$isPortraitFullscreen " +
                "leaving=$isLeaving contentVisible=$detailContentVisible thread=$isCommentThreadVisible " +
                "commentInput=$showCommentInput favoriteDialog=$showFavoriteFolderDialog " +
                "tab=${videoContentPagerState.currentPage} introScrolling=${introListState.isScrollInProgress} " +
                "commentScrolling=${commentListState.isScrollInProgress} pagerScrolling=${videoContentPagerState.isScrollInProgress}"
        }) {
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                val detailContentExitFade = fadeOut(
                    tween(
                        durationMillis = 180,
                        delayMillis = 60,
                        easing = com.android.purebilibili.core.ui.motion.AppMotionEasing.Continuity
                    )
                )
                AnimatedVisibility(
                    modifier = Modifier.graphicsLayer { alpha = contentReveal.value },
                    visible = detailContentVisible,
                    enter = EnterTransition.None,
                    exit = if (navigationOwnsContentVisibility) {
                        ExitTransition.None
                    } else {
                        detailContentExitFade
                    }
                ) {
                    // 带不透明表面底色盖在底层骨架上淡入，保证交接全程总覆盖率为 100%。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AppSurfaceTokens.surface())
                            .onPlaced { onBodyPlaced() }
                    ) {
                        val floatingLiquidBottomInputBar = shouldUseFloatingLiquidBottomInputBar(
                            androidNativeLiquidGlassEnabled = androidNativeLiquidGlassEnabled
                        )
                        val showExternalPlaylistQueueBarOnCurrentTab =
                            shouldShowExternalPlaylistQueueBarOnContentTab(
                                queueAvailable = shouldShowExternalPlaylistQueueBar,
                                selectedTabIndex = selectedVideoContentTabIndex
                            )
                        val showFrozenCommentBar = shouldShowVideoDetailBottomInteractionBar(
                            useTabletLayout = useTabletLayout,
                            selectedTabIndex = selectedVideoContentTabIndex,
                            isFullscreenMode = isFullscreenMode,
                            isPortraitFullscreen = isPortraitFullscreen,
                            isCommentInputVisible = showCommentInput,
                            isCommentThreadVisible = isCommentThreadVisible,
                            isFavoriteFolderDialogVisible = showFavoriteFolderDialog,
                            isExternalPlaylistQueueBarVisible = showExternalPlaylistQueueBarOnCurrentTab
                        )

                        // 底栏可见度跟随翻页进度:滑动过程中连续淡入淡出,而不是过半时瞬间弹出。
                        val commentBarProgress = remember(videoContentPagerState) {
                            derivedStateOf {
                                resolveVideoDetailCommentBarProgress(
                                    pagerPosition = videoContentPagerState.currentPage +
                                        videoContentPagerState.currentPageOffsetFraction,
                                    commentTabIndex = VIDEO_CONTENT_COMMENT_TAB_INDEX,
                                )
                            }
                        }
                        val commentBarVisible by remember(commentBarProgress, showFrozenCommentBar) {
                            derivedStateOf { showFrozenCommentBar || commentBarProgress.value > 0f }
                        }
                        val showCommentEntry = if (floatingLiquidBottomInputBar) {
                            commentBarVisible
                        } else {
                            showFrozenCommentBar && !isCommentThreadVisible
                        }
                        val commentDockVisibility = remember(showCommentEntry) {
                            MutableTransitionState(showCommentEntry)
                        }
                        val contentBackdrop = rememberVideoContentBackdrop(
                            dockVisibility = commentDockVisibility,
                            floatingDock = floatingLiquidBottomInputBar,
                            showCommentEntry = showCommentEntry,
                            showQueue = showExternalPlaylistQueueBarOnCurrentTab,
                        )
                        val bottomInputBarBackdrop = if (floatingLiquidBottomInputBar) contentBackdrop?.backdrop else null
                        val showInteractionActions = shouldShowVideoDetailActionButtons()
                        val videoContentBottomPadding = resolveBottomInputBarContentBottomPadding(
                            showBar = showFrozenCommentBar,
                            floatingLiquidGlass = floatingLiquidBottomInputBar,
                            showActionButtonsFallback = showInteractionActions,
                            replyButtonBottomInset = if (floatingLiquidBottomInputBar) 0.dp else commentReplyButtonBottomInset(),
                        )
                        val currentPageIndex = success.info.pages
                            .indexOfFirst { it.cid == success.info.cid }
                            .coerceAtLeast(0)

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (
                                        LocalChromeBackdropRecordingAllowed.current &&
                                            showExternalPlaylistQueueBarOnCurrentTab &&
                                            !floatingLiquidBottomInputBar
                                    ) {
                                        Modifier.hazeSourceCompat(hazeState)
                                    } else Modifier
                                )
                                .commentThreadNavigationBlur {
                                    if (isCommentThreadVisible) commentThreadCoveredBlurProgressProvider() else 0f
                                }
                        ) {
                            VideoDetailBodyUpdates(
                                comments = commentStateHandle,
                                downloadProgress = downloadProgress,
                            ) { commentState, currentDownloadProgress ->
                                VideoContentSection(
                                    commentUpdates = commentStateHandle,
                                    data = VideoContentData(
                                        info = engagementSuccess.info,
                                        introListState = introListState,
                                        commentListState = commentListState,
                                        pagerState = videoContentPagerState,
                                        relatedVideos = success.related,
                                        relatedLoadState = success.relatedLoadState,
                                        replies = commentState.replies,
                                        replyCount = commentState.resolveReplyCount(
                                            subject = CommentSubjectKey(engagementSuccess.info.aid),
                                            detailCount = engagementSuccess.info.stat.knownReplyCount,
                                        ),
                                        emoteMap = success.emoteMap,
                                        followingMids = engagementPresentation.followingMids,
                                        videoTags = success.videoTags,
                                        bgmInfo = success.bgmInfo,
                                        bgmInfoList = success.bgmInfoList,
                                    ),
                                    engagementState = VideoContentEngagementState(
                                        isLoggedIn = success.isLoggedIn,
                                        isFollowing = engagementPresentation.isFollowing,
                                        followStatusKnown = engagementPresentation.followStatusKnown,
                                        isFavorited = engagementPresentation.isFavorited,
                                        isLiked = engagementPresentation.isLiked,
                                        likeStatusKnown = engagementPresentation.likeStatusKnown,
                                        isDisliked = engagementPresentation.isDisliked,
                                        coinCount = engagementPresentation.coinCount,
                                        currentPageIndex = currentPageIndex,
                                        downloadProgress = currentDownloadProgress,
                                        isInWatchLater = engagementPresentation.isInWatchLater,
                                    ),
                                    commentState = VideoContentCommentState(
                                        isRepliesLoading = commentState.isRepliesLoading,
                                        isRepliesRefreshing = commentState.isRepliesRefreshing,
                                        repliesError = commentState.repliesError,
                                        isRepliesEnd = commentState.isRepliesEnd,
                                        voteCard = commentState.voteCard,
                                        sortMode = commentState.sortMode,
                                        currentMid = commentState.currentMid,
                                        showUpFlag = commentState.showUpFlag,
                                        showIdentityDecorations = commentMemberDecorationsEnabled,
                                        dissolvingIds = commentState.dissolvingIds,
                                        likedComments = commentState.likedComments,
                                        hatedComments = commentState.hatedComments,
                                        nextPage = commentState.nextPage,
                                        pageControl = commentState.pageControl,
                                        pinnedReplyIds = commentState.pinnedReplyIds,
                                    ),
                                    noteState = VideoContentNoteState(
                                        aiSummary = success.aiSummary,
                                        aiSummaryPrompt = success.aiSummaryPrompt,
                                        videoNoteState = success.videoNoteState,
                                    ),
                                    presentationState = VideoContentPresentationState(
                                        contentBackdrop = contentBackdrop,
                                        sponsorVideoLabel = success.sponsorVideoLabel,
                                        danmakuEnabled = danmakuEnabledForDetail,
                                        transitionEnabled = transitionEnabled,
                                        isQuickReturnLimitedForSharedElements = isQuickReturnLimitedForSharedElements,
                                        sourceRouteForSharedElement = sourceRouteForSharedElement,
                                        isPlayerCollapsed = isPlayerCollapsed,
                                        onlineCount = success.onlineCount,
                                        headerSettings = entrySettings,
                                        ownerFollowerCount = success.ownerFollowerCount,
                                        ownerVideoCount = success.ownerVideoCount,
                                        showUpBadge = homeUpBadgesVisible,
                                        showInteractionActions = showInteractionActions,
                                        isVideoPlaying = isVideoPlaying,
                                        bottomContentPadding = videoContentBottomPadding,
                                        commentPullToRefreshEnabled = commentPullToRefreshEnabled,
                                        relatedContentReady = relatedContentReady,
                                        detailRelatedVisibility = detailRelatedVisibility,
                                    ),
                                    primaryActions = VideoContentPrimaryActions(
                                        onFollowClick = engagementActions.toggleFollow,
                                        onFavoriteClick = {
                                            openFavoriteFolders(VideoFavoriteEntryPoint.DetailActionRow, false)
                                        },
                                        onLikeClick = engagementActions.toggleLike,
                                        onDislikeClick = engagementActions.toggleDislike,
                                        onCoinClick = engagementActions.openCoinDialog,
                                        onTripleClick = engagementActions.doTripleAction,
                                        onPageSelect = playbackActions.switchPage,
                                        onUpClick = navigateToUserSpaceFromVideo,
                                        onRelatedVideoClick = navigateToRelatedVideo,
                                        onDownloadClick = playbackActions.openDownloadDialog,
                                        onWatchLaterClick = engagementActions.toggleWatchLater,
                                        onShareClick = {
                                            pendingVideoShare = buildVideoSharePayload(
                                                title = success.info.title,
                                                bvid = success.info.bvid,
                                                page = success.info.pages.indexOfFirst { it.cid == success.info.cid }.coerceAtLeast(0) + 1,
                                                positionMs = playerState.player.currentPosition.coerceAtLeast(0L),
                                                authorId = success.info.owner.mid,
                                                coverUrl = success.info.pic,
                                                upName = success.info.owner.name,
                                                playCountText = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, success.info.stat.view.toLong()),
                                            )
                                        },
                                        onTimestampClick = { positionMs -> seekPlayerFromUserAction(playerState.player, positionMs) },
                                        onDanmakuSendClick = {
                                            android.util.Log.d("VideoDetailScreen", "Danmaku send clicked")
                                            playbackActions.showDanmakuSendDialog()
                                        },
                                        onDanmakuToggle = {
                                            val newValue = !danmakuEnabledForDetail
                                            danmakuManager.isEnabled = newValue
                                            if (!newValue) danmakuManager.clear()
                                            sortPreferenceScope.launch {
                                                com.android.purebilibili.core.store.SettingsManager.setDanmakuEnabled(
                                                    context,
                                                    newValue,
                                                    com.android.purebilibili.core.store.DanmakuSettingsScope.PORTRAIT,
                                                )
                                            }
                                        },
                                        onFavoriteLongClick = {
                                            openFavoriteFolders(VideoFavoriteEntryPoint.DetailActionRow, true)
                                        },
                                        onBgmClick = onBgmClick,
                                    ),
                                    commentActions = VideoContentCommentActions(
                                        onSortModeChange = { mode ->
                                            commentActions.setSortMode(mode)
                                            sortPreferenceScope.launch {
                                                com.android.purebilibili.core.store.SettingsManager.setCommentDefaultSortMode(context, mode.apiMode)
                                            }
                                        },
                                        onSubReplyClick = commentActions.openSubReply,
                                        onCommentReplyClick = playbackActions.replyTo,
                                        onLoadMoreReplies = commentActions.loadComments,
                                        onRefreshReplies = commentActions.refreshComments,
                                        onDeleteComment = commentActions.deleteComment,
                                        onDissolveStart = commentActions.startDissolve,
                                        onCommentLike = commentActions.likeComment,
                                        onCommentHate = commentActions.hateComment,
                                        onCommentUrlClick = openCommentUrl,
                                        onDescriptionUrlClick = onOpenBilibiliLink,
                                        onSearchKeywordClick = onSearchKeywordClick,
                                        onReportComment = commentActions.reportComment,
                                        onToggleTopComment = commentActions.toggleTopComment,
                                        onCheckCommentFraud = commentActions.checkCommentFraud,
                                    ),
                                    noteActions = VideoContentNoteActions(
                                        onRetryAiSummary = playbackActions.retryAiSummary,
                                        onCreateNoteDraftFromAiSummary = playbackActions.createVideoNoteDraftFromAiSummary,
                                        onUndoLastVideoNoteAppend = playbackActions.undoLastVideoNoteAppend,
                                        onCaptureVideoCompanionSnapshot = playbackActions.captureVideoCompanionSnapshot,
                                        onCaptureVideoCompanionFrame = playbackActions.captureVideoCompanionFrame,
                                        onHasActiveCompanionPlayer = playbackActions.hasActiveCompanionPlayer,
                                        onAppendCompanionBlocksToDraft = playbackActions.appendCompanionBlocksToVideoNoteDraft,
                                        onOpenVideoNoteEditor = playbackActions.openVideoNoteEditor,
                                        onCloseVideoNoteEditor = playbackActions.closeVideoNoteEditor,
                                        onVideoNoteDocumentChange = playbackActions.updateVideoNoteEditorDocument,
                                        onInsertVideoNoteTimestamp = playbackActions.currentVideoNoteTimestamp,
                                        onVideoNoteTimestampClick = playbackActions.seekTo,
                                        onSaveVideoNote = playbackActions.saveVideoNote,
                                        onDeleteVideoNote = playbackActions.deleteVideoNote,
                                        onRetryVideoNote = playbackActions.retryVideoNote,
                                        onLoadMorePublicVideoNotes = playbackActions.loadMorePublicVideoNotes,
                                        onPublicVideoNoteClick = { cvid, _ ->
                                            onOpenBilibiliLink?.invoke("https://www.bilibili.com/read/cv$cvid")
                                        },
                                    ),
                                    uiActions = VideoContentUiActions(
                                        onSelectedTabChange = onSelectedTabChange,
                                        onCommentScrollStateChange = { _, _ -> },
                                    ),
                                )
                            }
                        }
                        if (showCommentEntry) {
                            BottomInputBar(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .graphicsLayer {
                                        val progress = commentBarProgress.value
                                        alpha = progress
                                        translationY = (1f - progress) * 32f
                                    },
                                floatingLiquidGlass = floatingLiquidBottomInputBar,
                                glassVisibilityState = commentDockVisibility,
                                isLiked = engagementPresentation.isLiked,
                                likeStatusKnown = engagementPresentation.likeStatusKnown,
                                isFavorited = engagementPresentation.isFavorited,
                                isCoined = engagementPresentation.coinCount > 0,
                                onLikeClick = engagementActions.toggleLike,
                                onFavoriteClick = {
                                    openFavoriteFolders(VideoFavoriteEntryPoint.BottomInputBar, false)
                                },
                                onFavoriteLongClick = {
                                    openFavoriteFolders(VideoFavoriteEntryPoint.BottomInputBar, true)
                                },
                                onCoinClick = engagementActions.openCoinDialog,
                                onShareClick = {
                                    pendingVideoShare = buildVideoSharePayload(
                                        title = success.info.title,
                                        bvid = success.info.bvid,
                                        page = success.info.pages.indexOfFirst { it.cid == success.info.cid }.coerceAtLeast(0) + 1,
                                        positionMs = playerState.player.currentPosition.coerceAtLeast(0L),
                                        authorId = success.info.owner.mid,
                                        coverUrl = success.info.pic,
                                        upName = success.info.owner.name,
                                        playCountText = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, success.info.stat.view.toLong()),
                                    )
                                },
                                onCommentClick = {
                                    android.util.Log.d("VideoDetailScreen", "Comment input clicked")
                                    playbackActions.openRootCommentComposer()
                                },
                                backdrop = bottomInputBarBackdrop,
                                isScrollInProgressProvider = {
                                    introListState.isScrollInProgress ||
                                        commentListState.isScrollInProgress ||
                                        videoContentPagerState.isScrollInProgress
                                },
                                scrollPositionProvider = {
                                    val state = if (floatingLiquidBottomInputBar && videoContentPagerState.currentPage == 0) {
                                        introListState
                                    } else {
                                        commentListState
                                    }
                                    state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset
                                },
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showExternalPlaylistQueueBarOnCurrentTab,
                            enter = androidx.compose.animation.fadeIn(
                                com.android.purebilibili.core.ui.motion.AppMotionTokens.standardSpec()
                            ) + androidx.compose.animation.slideInVertically(
                                com.android.purebilibili.core.ui.motion.AppMotionTokens.emphasizedSpec()
                            ) { it / 2 },
                            exit = androidx.compose.animation.fadeOut(
                                com.android.purebilibili.core.ui.motion.AppMotionTokens.standardSpec()
                            ) + androidx.compose.animation.slideOutVertically(
                                com.android.purebilibili.core.ui.motion.AppMotionTokens.standardSpec()
                            ) { it / 2 },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 8.dp,
                                    bottom = 24.dp,
                                ),
                        ) {
                            ExternalPlaylistQueueCollapsedBar(
                                title = externalPlaylistQueueTitle,
                                videoCount = playlistItems.size,
                                onClick = onShowExternalPlaylistQueueSheet,
                                hazeState = hazeState,
                                liquidGlassEnabled = floatingLiquidBottomInputBar,
                                backdrop = bottomInputBarBackdrop,
                                isScrollInProgressProvider = {
                                    introListState.isScrollInProgress ||
                                        commentListState.isScrollInProgress ||
                                        videoContentPagerState.isScrollInProgress
                                },
                            )
                        }
                    }
                }
            }

            pendingVideoShare?.let { sharePayload ->
                VideoShareSheet(
                    payload = sharePayload,
                    glassSource = shareAnchorState.source,
                    onDismiss = { pendingVideoShare = null },
                )
            }
        }
    }
    }
}

@Composable
private fun ExternalPlaylistQueueCollapsedBar(
    title: String,
    videoCount: Int,
    onClick: () -> Unit,
    hazeState: HazeState,
    liquidGlassEnabled: Boolean,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    isScrollInProgressProvider: () -> Boolean,
    modifier: Modifier = Modifier
) {
    val shape = AppShapes.container(ContainerLevel.Pill)
    // 队列入口按内容紧凑排版，两种材质共用最小高度，大字体可自然撑高。
    val minBarHeight = 40.dp
    if (liquidGlassEnabled) {
        BottomBarMatchedReusableLiquidDock(
            shape = shape,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = minBarHeight),
            backdrop = backdrop,
            reuseEnabled = true,
            drawShellLens = true,
            shellLensIntensity = resolveFloatingDockGeometryScale(minBarHeight.value),
            isScrollInProgressProvider = isScrollInProgressProvider,
            captureShellForContent = false,
        ) {
            ExternalPlaylistQueueCollapsedBarContent(
                title = title,
                videoCount = videoCount,
                onClick = onClick,
            )
        }
        return
    }
    val useHazeEffect = shouldAllowRuntimeShaderBackedHazeEffect(Build.VERSION.SDK_INT)
    AppSurface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minBarHeight)
            // 先 clip 再 haze：否则模糊层按矩形绘制，左/右端会露出直角（与展开 sheet 一致）。
            .clip(shape)
            .then(
                if (useHazeEffect) {
                    Modifier.hazeEffectCompat(
                        state = hazeState,
                        style = HazeMaterials.ultraThin()
                    )
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = AppSurfaceTokens.cardContainer().copy(alpha = 0.74f),
        tonalElevation = 0.dp,
        border = BorderStroke(
            width = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        ExternalPlaylistQueueCollapsedBarContent(
            title = title,
            videoCount = videoCount,
            onClick = onClick,
        )
    }
}

@Composable
private fun ExternalPlaylistQueueCollapsedBarContent(
    title: String,
    videoCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppText(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(8.dp))
            AppText(
                text = stringResource(R.string.w10v_videos_count_compact_fmt, videoCount),
                color = AppContentColors.accent(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(4.dp))
            AppIcon(
                imageVector = rememberAppChevronUpIcon(),
                contentDescription = stringResource(R.string.w10v_expand_queue_fmt, title),
                tint = AppContentColors.secondaryText()
            )
        }
}
