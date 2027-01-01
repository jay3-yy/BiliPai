package com.android.purebilibili.feature.video.ui.section

import com.android.purebilibili.feature.video.playback.next.playbackStep

import com.android.purebilibili.feature.video.ui.overlay.PlayerOverlayEngagementState
import com.android.purebilibili.feature.video.ui.overlay.rememberPlayerOverlayMediaMetaState
import com.android.purebilibili.feature.video.ui.overlay.rememberPlayerOverlayPlaylistState
import com.android.purebilibili.feature.video.ui.overlay.rememberPlayerOverlaySubtitleState
import com.android.purebilibili.feature.video.ui.overlay.rememberPlayerQualityOptions
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginInfo
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.store.DanmakuPanelWidthMode
import com.android.purebilibili.core.store.DanmakuSettings
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.core.util.AppWindowAdaptiveInfo
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.LocalTabletopLowerControlTopDp
import com.android.purebilibili.core.util.LocalTabletopVideoHostHeightDp
import com.android.purebilibili.core.util.resolvePlayerTabletopLayoutPolicy
import com.android.purebilibili.core.util.toUserFriendlyMessage
import com.android.purebilibili.feature.anime4k.Anime4KBypassReason
import com.android.purebilibili.feature.audio.player.SleepTimerFinishedEvent
import com.android.purebilibili.feature.video.danmaku.DanmakuExportFormat
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.danmaku.encodeDanmakuToAss
import com.android.purebilibili.feature.video.danmaku.encodeDanmakuToBilibiliXml
import com.android.purebilibili.feature.video.danmaku.exportDanmakuToDownloads
import com.android.purebilibili.feature.video.playback.policy.PlayerAbLoopController
import com.android.purebilibili.feature.video.playback.policy.resolveDisplayedQualityId
import com.android.purebilibili.feature.video.playback.session.PlaybackSeekSessionState
import com.android.purebilibili.feature.video.playback.session.cancelPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.startPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.updatePlaybackSeekInteraction
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.postcard.VideoPostcardDraft
import com.android.purebilibili.feature.video.progress.PbpRidgeSample
import com.android.purebilibili.feature.video.ui.components.LocalPlaybackRecoveryUpdate
import com.android.purebilibili.feature.video.ui.components.PlayerAspectRatioSession
import com.android.purebilibili.feature.video.ui.components.PlayerPanelViewportState
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.resolveSafeVideoAspectRatio
import com.android.purebilibili.feature.video.ui.overlay.PlaybackDebugInfo
import com.android.purebilibili.feature.video.ui.overlay.VideoPlayerOverlay
import com.android.purebilibili.feature.video.ui.overlay.VideoPlayerOverlayActions
import com.android.purebilibili.feature.video.ui.overlay.VideoPlayerOverlayState
import com.android.purebilibili.feature.video.ui.overlay.resolvePiliAvailableCodecIds
import com.android.purebilibili.feature.video.viewmodel.CommentSubjectKey
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.resolveReplyCount
import com.android.purebilibili.feature.video.viewmodel.withEngagementUiState
import com.android.purebilibili.plugin.sdk.Anime4KConfig
import com.android.purebilibili.plugin.sdk.VideoEnhancementPluginApi
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Compact runtime state bundle passed from [VideoPlayerSectionContent] to
 * [VideoPlayerSectionSuccessOverlay] to keep DEX method size and register pressure bounded.
 */
@Stable
internal class VideoPlayerSuccessOverlayRuntime(
    val videoPageStoryEnabled: Boolean,
    val context: Context,
    val scope: CoroutineScope,
    val settingsScope: CoroutineScope,
    val localDensity: Density,
    val configuration: Configuration,
    val adaptiveInfo: AppWindowAdaptiveInfo,
    val playerInsightMode: PlayerSettingsStore.PlayerInsightMode,
    val measuredPlayerViewportSize: MutableState<IntSize>,
    val playerHostSizePx: IntSize,
    val uiLayoutWidthDp: Int,
    val showControls: Boolean,
    val onShowControlsChange: (Boolean) -> Unit,
    val isScreenLocked: Boolean,
    val onScreenLockedChange: (Boolean) -> Unit,
    val gestureMode: VideoGestureMode,
    val pendingSeekPosition: Long?,
    val isBuffering: Boolean,
    val startupLoadingCandidate: Boolean,
    val isFirstFrameRendered: Boolean,
    val danmakuEnabled: Boolean,
    val danmakuSettings: DanmakuSettings,
    val danmakuFullscreenPanelWidthMode: DanmakuPanelWidthMode,
    val activeDanmakuScope: DanmakuSettingsScope,
    val danmakuManager: DanmakuManager,
    val currentAspectRatio: VideoAspectRatio,
    val onCurrentAspectRatioChange: (VideoAspectRatio) -> Unit,
    val aspectRatioSession: PlayerAspectRatioSession,
    val effectiveFlippedHorizontal: Boolean,
    val effectiveFlippedVertical: Boolean,
    val navigationHdrSurfaceRequired: Boolean,
    val onToggleFlipHorizontal: () -> Unit,
    val onToggleFlipVertical: () -> Unit,
    val scale: Float,
    val onVideoScaleChange: (Float) -> Unit,
    val subtitleControls: VideoPlayerSubtitleControls,
    val abLoopController: PlayerAbLoopController,
    val pbpRidgeSamples: List<PbpRidgeSample>,
    val seekSliderMoving: Boolean,
    val isLongPressing: Boolean,
    val longPressSpeedLocked: Boolean,
    val sharedSeekSessionState: MutableState<PlaybackSeekSessionState>,
    val commitExplicitSeek: (Long, Boolean) -> Unit,
    val videoEnhancementEnabled: Boolean,
    val anime4kGlesAvailable: Boolean,
    val anime4kBypassReason: Anime4KBypassReason,
    val anime4kConfig: Anime4KConfig,
    val anime4kPluginInfo: PluginInfo?,
    val anime4kPlugin: VideoEnhancementPluginApi?,
    val onAnime4kToggle: (Boolean) -> Unit,
    val showEndDrawer: Boolean,
    val endDrawerInitialTab: Int,
    val endDrawerReservedWidthDp: Int,
    val endDrawerCloseProgress: MutableFloatState,
    val endDrawerReservedWidthProvider: () -> Dp,
    val onShowEndDrawer: (Int) -> Unit,
    val onDismissEndDrawer: () -> Unit,
    val overlayDrawerHazeState: HazeState,
    val lockHaptic: (HapticType) -> Unit,
    val onBottomControlsSizeChanged: (Int) -> Unit,
    val onPersistentChapterBarHeightChanged: (Int) -> Unit,
    val showPlayerFeedback: (String) -> Unit,
    val playerViewProvider: () -> PlayerView?,
    val videoSizeState: Pair<Int, Int>,
    val captureScreenshot: (PlayerView, Int, Int, String) -> Unit,
    val applyExplicitPlaybackSpeedChange: (Float) -> Unit,
    val showDanmakuPoolSheet: Boolean,
    val onShowDanmakuPoolSheetChange: (Boolean) -> Unit,
    val tabletopPlayback: Boolean,
    val playerTopInWindowPx: Int,
    val panelViewport: PlayerPanelViewportState,
    val panelAvoidanceEnabled: Boolean,
    val shouldShowLevelIndicator: Boolean,
    val pageBackdropCapture: PlayerPageBackdropCapture,
    val pendingPostcardHintDraft: VideoPostcardDraft?,
    val onClearPendingPostcardHint: () -> Unit,
    val miniPlayerManagerForOverlay: MiniPlayerManager,
)

@Composable
internal fun BoxScope.VideoPlayerSectionSuccessOverlay(
    state: VideoPlayerSectionState,
    actions: VideoPlayerSectionActions,
    uiState: VideoPlaybackUiState.Success,
    runtime: VideoPlayerSuccessOverlayRuntime,
) {
    val playerState = state.playerState
    val bvid = state.bvid
    val isFullscreen = state.isFullscreen
    val isPortraitFullscreen = state.isPortraitFullscreen
    val suppressTransientOverlaysForTransition = state.suppressTransientOverlaysForTransition
    val currentPageIndex = uiState.info.pages.indexOfFirst { it.cid == uiState.info.cid }.coerceAtLeast(0)
    val displayedQualityId = resolveDisplayedQualityId(
        currentQuality = uiState.currentQuality,
        requestedQuality = uiState.requestedQuality,
        isQualitySwitching = uiState.isQualitySwitching,
    )

    val tabletopPolicy = if (runtime.tabletopPlayback) {
        val hostWidthPx = runtime.playerHostSizePx.width.takeIf { it > 0 }
            ?: with(runtime.localDensity) { runtime.configuration.screenWidthDp.dp.roundToPx() }
        val hostHeightPx = runtime.playerHostSizePx.height.takeIf { it > 0 }
            ?: with(runtime.localDensity) { runtime.configuration.screenHeightDp.dp.roundToPx() }
        resolvePlayerTabletopLayoutPolicy(
            foldPosture = runtime.adaptiveInfo.posture,
            hingeOrientation = runtime.adaptiveInfo.foldingFeature.hingeOrientation,
            hingeTopPx = runtime.adaptiveInfo.foldingFeature.hingeBounds?.top?.minus(runtime.playerTopInWindowPx),
            hingeBottomPx = runtime.adaptiveInfo.foldingFeature.hingeBounds?.bottom?.minus(runtime.playerTopInWindowPx),
            windowWidthPx = hostWidthPx,
            windowHeightPx = hostHeightPx,
            density = runtime.localDensity.density,
        )
    } else null
    val tabletopOverlayHeightDp = tabletopPolicy?.videoHostHeightDp?.dp
    val tabletopLowerControlTopDp = tabletopPolicy?.lowerControlTopDp?.dp

    CompositionLocalProvider(
        LocalTabletopVideoHostHeightDp provides tabletopOverlayHeightDp,
        LocalTabletopLowerControlTopDp provides tabletopLowerControlTopDp,
    ) {
        VideoPlayerOverlayHost(
            panelViewport = runtime.panelViewport.takeIf { runtime.panelAvoidanceEnabled },
            levelGestureActive = runtime.shouldShowLevelIndicator,
            pageBackdropProvider = { runtime.pageBackdropCapture.readyBackdrop },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = state.transitionChromeAlphaProvider()
                },
        ) {
            VideoPlayerOverlayContentBridge(
                state = state,
                actions = actions,
                uiState = uiState,
                runtime = runtime,
                currentPageIndex = currentPageIndex,
                displayedQualityId = displayedQualityId,
            )
        }
    }

    val sleepTimerFinishedEvent by runtime.miniPlayerManagerForOverlay.sleepTimerFinishedEvent.collectAsStateWithLifecycle()
    VideoPlayerSuccessPostOverlayHost(
        bvid = bvid,
        uiState = uiState,
        playerState = playerState,
        danmakuManager = runtime.danmakuManager,
        activeDanmakuScope = runtime.activeDanmakuScope,
        sponsorSegment = state.sponsorSegment,
        showSponsorSkipButton = state.showSponsorSkipButton,
        sponsorUndoSkipState = state.sponsorUndoSkipState,
        sponsorMuteBannerState = state.sponsorMuteBannerState,
        suppressTransientOverlaysForTransition = suppressTransientOverlaysForTransition,
        onSponsorSkip = actions.onSponsorSkip,
        onSponsorDismiss = actions.onSponsorDismiss,
        onSponsorVote = actions.onSponsorVote,
        onSponsorUndoSkip = actions.onSponsorUndoSkip,
        onSponsorUndoSkipDismiss = actions.onSponsorUndoSkipDismiss,
        onSponsorUndoSkipDownvote = actions.onSponsorUndoSkipDownvote,
        onSponsorUnmuteNow = actions.onSponsorUnmuteNow,
        sponsorContributionState = state.sponsorContributionState,
        onSponsorContributionEdit = actions.onSponsorContributionEdit,
        onSponsorContributionSubmit = actions.onSponsorContributionSubmit,
        onSponsorContributionCancel = actions.onSponsorContributionCancel,
        pendingPostcardHintDraft = runtime.pendingPostcardHintDraft,
        onClearPendingPostcardHint = runtime.onClearPendingPostcardHint,
        onSavePostcardToNote = actions.onSavePostcardToNote,
        showPlayerFeedback = runtime.showPlayerFeedback,
        sleepTimerFinishedEvent = sleepTimerFinishedEvent,
        miniPlayerManagerForOverlay = runtime.miniPlayerManagerForOverlay,
        showDanmakuPoolSheet = runtime.showDanmakuPoolSheet,
        likedDanmakuIdsFlow = actions.likedDanmakuIds,
        onSeekTo = { runtime.commitExplicitSeek(it, false) },
        onLikeDanmaku = actions.onLikeDanmakuToggle,
        onRecallDanmaku = actions.onRecallDanmaku,
        onReportDanmaku = actions.onReportDanmaku,
        onDismissDanmakuPoolSheet = { runtime.onShowDanmakuPoolSheetChange(false) },
    )
}

@Composable
private fun VideoPlayerOverlayContentBridge(
    state: VideoPlayerSectionState,
    actions: VideoPlayerSectionActions,
    uiState: VideoPlaybackUiState.Success,
    runtime: VideoPlayerSuccessOverlayRuntime,
    currentPageIndex: Int,
    displayedQualityId: Int,
) {
    val playerState = state.playerState
    val context = runtime.context
    val bvid = state.bvid
    val isFullscreen = state.isFullscreen
    val isPortraitFullscreen = state.isPortraitFullscreen

    // Diagnostics and pending user actions are passed as StateFlow handles so HUD ticks
    // and seek acknowledgements stay inside the isolated diagnostic scope instead of
    // rebuilding the entire overlay contract on every tick.
    val playerDiagnosticLoggingEnabled by remember(context) {
        SettingsManager.getPlayerDiagnosticLoggingEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val displayedCommentCount by remember(
        state.commentStateHandle,
        uiState.info.bvid,
        uiState.info.aid,
        uiState.info.stat.reply,
        uiState.info.stat.replyKnown,
        bvid,
    ) {
        derivedStateOf {
            val detailCount = uiState.info.takeIf { it.bvid == bvid }?.stat?.knownReplyCount
            state.commentStateHandle?.value?.resolveReplyCount(
                subject = CommentSubjectKey(uiState.info.aid),
                detailCount = detailCount,
            ) ?: detailCount
        }
    }
    // 只为互动显示合并当前视频计数，避免重建字幕与播放副作用的状态键。
    val displayedEngagement = state.engagementState?.let {
        uiState.withEngagementUiState(it)
    } ?: uiState
    val danmakuSettings = runtime.danmakuSettings
    val activeSubtitleTracks = remember(uiState.subtitleTracks, uiState.subtitleOwnerBvid, uiState.subtitleOwnerCid, bvid, uiState.info.cid) {
        uiState.subtitleTracks.takeIf {
            uiState.subtitleOwnerBvid == bvid && uiState.subtitleOwnerCid == uiState.info.cid
        }.orEmpty()
    }
    val availableCodecIds = remember(uiState.cachedDashVideos) {
        resolvePiliAvailableCodecIds(uiState.cachedDashVideos)
    }
    val subtitleState = rememberPlayerOverlaySubtitleState(
        controlState = runtime.subtitleControls.controlState,
        tracks = activeSubtitleTracks,
    )
    val playlistState = rememberPlayerOverlayPlaylistState(
        pages = uiState.info.pages,
        currentPageIndex = currentPageIndex,
        relatedVideos = state.relatedVideos,
        ugcSeason = state.ugcSeason,
        hasExternalPlaylist = state.hasExternalPlaylist,
        currentPlayMode = state.currentPlayMode,
    )
    val engagementState = PlayerOverlayEngagementState(
        isLoggedIn = uiState.isLoggedIn,
        isVip = uiState.isVip,
        isFollowed = state.isFollowed,
        followStatusKnown = state.followStatusKnown,
        isLiked = state.isLiked,
        isDisliked = state.isDisliked,
        likeStatusKnown = state.likeStatusKnown,
        isCoined = state.isCoined,
        isFavorited = state.isFavorited,
        commentCount = displayedCommentCount?.toLong(),
        engagementCountsKnown = uiState.info.bvid == bvid,
        likeCount = displayedEngagement.info.stat.like.toLong(),
        favoriteCount = displayedEngagement.info.stat.favorite.toLong(),
        totalCoinCount = displayedEngagement.info.stat.coin.toLong(),
        shareCount = displayedEngagement.info.stat.share.toLong(),
        coinCount = uiState.coinCount,
    )
    val mediaMetaState = rememberPlayerOverlayMediaMetaState(
        currentCodec = state.currentCodec,
        availableCodecIds = availableCodecIds,
        currentSecondCodec = state.currentSecondCodec,
        currentAudioQuality = state.currentAudioQuality,
        selectedAudioQuality = uiState.selectedAudioQuality,
        availableAudioQualities = uiState.availableAudioQualities,
        currentCdnIndex = state.currentCdnIndex,
        cdnCount = state.cdnCount,
        cdnLineDiagnostics = state.cdnLineDiagnostics,
        isCdnProbing = state.isCdnProbing,
        aiAudioInfo = uiState.aiAudio,
        currentAudioLang = uiState.currentAudioLang,
        videoshotData = state.videoshotData,
        viewPoints = state.viewPoints,
        sponsorMarkers = state.sponsorMarkers,
        sponsorSegmentInfo = state.sponsorSegmentInfo,
        pbpRidgeSamples = runtime.pbpRidgeSamples,
    )
    val overlayState = VideoPlayerOverlayState(
        moreMenuRequested = state.moreMenuRequested,
        player = playerState.player,
        title = uiState.info.title,
        // [修复] 竖屏全屏模式下隐藏底部 Overlay，避免进度状态冲突
        // 手势调节音量/亮度/进度时隐藏控制栏，避免盖住中间手势 UI
        isVisible = runtime.showControls && !state.suppressTransientOverlaysForTransition &&
            !isPortraitFullscreen &&
            runtime.gestureMode == VideoGestureMode.None,
        isFullscreen = isFullscreen,
        singleVideoFullscreen = isFullscreen && !isPortraitFullscreen,
        currentQualityLabel = uiState.qualityLabels.getOrNull(uiState.qualityIds.indexOf(displayedQualityId)) ?: "自动",
        qualityOptions = rememberPlayerQualityOptions(
            uiState.qualityLabels,
            uiState.qualityIds, uiState.switchableQualityIds,
        ),
        subtitleState = subtitleState,
        playlistState = playlistState,
        engagementState = engagementState,
        mediaMetaState = mediaMetaState,
        isScreenLocked = runtime.isScreenLocked,
        insightMode = runtime.playerInsightMode,
        debugInfoFlow = playerState.debugInfo,
        playerViewportSize = runtime.measuredPlayerViewportSize.value,
        viewportWidthDpOverride = runtime.uiLayoutWidthDp,
        diagnosticEvents = playerState.diagnosticEvents,
        pendingUserActionFlow = playerState.pendingUserAction,
        hasPendingSeekResume = runtime.pendingSeekPosition != null,
        playerDiagnosticLoggingEnabled = playerDiagnosticLoggingEnabled,
        isQualitySwitching = uiState.isQualitySwitching,
        isBuffering = runtime.isBuffering,
        startupLoadingActive = runtime.startupLoadingCandidate && LocalPlaybackRecoveryUpdate.current?.finished != false,
        hasRenderedFirstFrame = runtime.isFirstFrameRendered,
        suppressTransientOverlaysForTransition = state.suppressTransientOverlaysForTransition,
        sponsorContributionAvailable = state.sponsorContributionState.showsMarkAction,
        danmakuEnabled = runtime.danmakuEnabled,
        danmakuComposerVisible = state.danmakuComposerVisible,
        isSendingDanmakuComposer = state.isSendingDanmakuComposer,
        danmakuComposerInitialText = state.danmakuComposerInitialText,
        danmakuComposerInitialAttentionCommand = state.danmakuComposerInitialAttentionCommand,
        danmakuComposerInitialColor = state.danmakuComposerInitialColor,
        danmakuComposerInitialMode = state.danmakuComposerInitialMode,
        danmakuComposerInitialFontSize = state.danmakuComposerInitialFontSize,
        danmakuOpacity = danmakuSettings.opacity,
        danmakuFontScale = danmakuSettings.fontScale,
        danmakuFontWeight = danmakuSettings.fontWeight,
        danmakuSpeed = danmakuSettings.speed,
        danmakuDisplayArea = danmakuSettings.displayArea,
        danmakuStrokeWidth = danmakuSettings.strokeWidth,
        danmakuTextColor = danmakuSettings.textColor,
        danmakuLineHeight = danmakuSettings.lineHeight,
        danmakuScrollDurationSeconds = danmakuSettings.scrollDurationSeconds,
        danmakuStaticDurationSeconds = danmakuSettings.staticDurationSeconds,
        danmakuScrollFixedVelocity = danmakuSettings.scrollFixedVelocity,
        danmakuStaticToScroll = danmakuSettings.staticDanmakuToScroll,
        danmakuMassiveMode = danmakuSettings.massiveMode,
        danmakuMergeDuplicates = danmakuSettings.mergeDuplicates,
        danmakuDuplicateMergeWindowMs = danmakuSettings.duplicateMergeWindowMs,
        danmakuDuplicateMergeCountThreshold = danmakuSettings.duplicateMergeCountThreshold,
        danmakuAllowScroll = danmakuSettings.allowScroll,
        danmakuWeightFilterLevel = danmakuSettings.weightFilterLevel,
        danmakuAllowTop = danmakuSettings.allowTop,
        danmakuAllowBottom = danmakuSettings.allowBottom,
        danmakuAllowColorful = danmakuSettings.allowColorful,
        danmakuAllowSpecial = danmakuSettings.allowSpecial,
        danmakuHideInteractiveCommands = danmakuSettings.hideInteractiveCommands,
        danmakuBlockRulesRaw = danmakuSettings.blockRulesRaw,
        danmakuSmartOcclusion = danmakuSettings.smartOcclusion,
        danmakuFullscreenPanelWidthMode = runtime.danmakuFullscreenPanelWidthMode,
        portraitDanmakuDisplayAreaMode = danmakuSettings.portraitDisplayAreaMode,
        danmakuSettingsScope = runtime.activeDanmakuScope,
        currentAspectRatio = runtime.currentAspectRatio,
        bvid = bvid,
        cid = uiState.info.cid,
        videoOwnerName = uiState.info.owner.name,
        videoSharePlayCountText = FormatUtils.formatStat(uiState.info.stat.view.toLong()),
        videoOwnerFace = uiState.info.owner.face,
        videoOwnerMid = uiState.info.owner.mid,
        videoDuration = uiState.videoDurationMs,
        videoTitle = uiState.info.title,
        currentAid = uiState.info.aid,
        currentQuality = uiState.currentQuality,
        currentVideoUrl = uiState.playUrl,
        currentAudioUrl = uiState.audioUrl ?: "",
        coverUrl = uiState.info.pic,
        isFlippedHorizontal = runtime.effectiveFlippedHorizontal,
        isFlippedVertical = runtime.effectiveFlippedVertical,
        videoScale = runtime.scale,
        isAudioOnly = state.isAudioOnly,
        sleepTimerMinutes = state.sleepTimerMinutes,
        abLoopState = runtime.abLoopController.state,
        danmakuTimeOffsetMs = runtime.danmakuManager.timeOffsetMs,
        isVerticalVideo = state.isVerticalVideo,
        isSeekScrubbing = runtime.seekSliderMoving && runtime.gestureMode != VideoGestureMode.Seek,
        isPlaybackTransitionPending = uiState.pendingPlaybackTransitionPositionMs != null,
        highFrequencyProgressActive = runtime.isLongPressing,
        anime4kEnabled = runtime.videoEnhancementEnabled,
        anime4kAvailable = runtime.anime4kGlesAvailable,
        anime4kBypassReason = runtime.anime4kBypassReason,
        videoEnhancementAlgorithm = runtime.anime4kConfig.algorithm,
        anime4kPreset = runtime.anime4kConfig.preset,
        fsrSharpness = runtime.anime4kConfig.fsrSharpness,
        onlineCount = uiState.onlineCount,
        endDrawerVisible = runtime.showEndDrawer,
        endDrawerInitialTab = runtime.endDrawerInitialTab,
        endDrawerReservedWidth = runtime.endDrawerReservedWidthDp.dp,
        endDrawerCloseProgress = runtime.endDrawerCloseProgress,
        endDrawerReservedWidthProvider = runtime.endDrawerReservedWidthProvider,
        aiSummary = uiState.aiSummary,
        aiSummaryPrompt = uiState.aiSummaryPrompt,
        drawerHazeState = runtime.overlayDrawerHazeState,
        statusBarBackdropHeight = state.contentTopInset,
        landscapeCommentPanelVisible = state.landscapeCommentPanelVisible,
        landscapeCommentPanelOnLeft = state.landscapeCommentPanelOnLeft,
        landscapeCommentCloseProgressProvider = state.landscapeCommentCloseProgressProvider,
    )

    val overlayActions = VideoPlayerOverlayActions(
        onMoreMenuRequestConsumed = actions.onMoreMenuRequestConsumed,
        moreMenuSource = actions.moreMenuSource,
        onToggleVisible = { runtime.onShowControlsChange(!runtime.showControls) },
        onQualitySelected = { index ->
            val id = uiState.qualityIds.getOrNull(index) ?: 0
            actions.onQualityChange(id)
        },
        onBack = actions.onBack,
        onHomeClick = resolveVideoPlayerOverlayHomeClick(
            onBack = actions.onBack,
            onHomeClick = actions.onHomeClick,
        ),
        onToggleFullscreen = actions.onToggleFullscreen,
        onLockToggle = {
            runtime.lockHaptic(HapticType.LIGHT)
            runtime.onScreenLockedChange(!runtime.isScreenLocked)
        },
        onBottomControlsSizeChanged = runtime.onBottomControlsSizeChanged,
        onPersistentChapterBarHeightChanged = runtime.onPersistentChapterBarHeightChanged,
        onOpenSponsorContributionEditor = actions.onOpenSponsorContributionEditor,
        onSponsorSegmentSkip = actions.onSponsorSegmentSkip,
        onSponsorContributionMarkWholeVideo = actions.onSponsorContributionMarkWholeVideo,
        onDanmakuInputClick = actions.onDanmakuInputClick,
        onDanmakuTimeOffsetMsChange = { offsetMs ->
            runtime.danmakuManager.updateTimeOffsetMs(offsetMs)
        },
        onExportDanmaku = { format ->
            val (exportCid, items) = runtime.danmakuManager.snapshotExportableDanmaku()
            if (items.isEmpty()) {
                runtime.showPlayerFeedback("当前暂无可导出的弹幕")
            } else {
                val title = uiState.info.title.ifBlank { bvid }
                runtime.scope.launch {
                    val content = withContext(Dispatchers.Default) {
                        when (format) {
                            DanmakuExportFormat.XML -> encodeDanmakuToBilibiliXml(exportCid, items)
                            DanmakuExportFormat.ASS -> encodeDanmakuToAss(title, items)
                        }
                    }
                    val result = exportDanmakuToDownloads(
                        context = context,
                        fileNameBase = "${title}_${bvid}",
                        format = format,
                        content = content,
                    )
                    result.onSuccess { path ->
                        runtime.showPlayerFeedback("已导出 ${items.size} 条弹幕至 $path")
                    }.onFailure { error ->
                        runtime.showPlayerFeedback("导出弹幕失败：${error.toUserFriendlyMessage("未知错误")}")
                    }
                }
            }
        },
        onDismissDanmakuComposer = actions.onDismissDanmakuComposer,
        onSendDanmakuComposer = actions.onSendDanmakuComposer,
        onDanmakuComposerDraftChange = actions.onDanmakuComposerDraftChange,
        onDanmakuComposerSelectionChange = actions.onDanmakuComposerSelectionChange,
        onAspectRatioChange = { ratio ->
            val safeRatio = resolveSafeVideoAspectRatio(
                preferred = ratio,
                isVerticalVideo = state.isVerticalVideo,
            )
            runtime.onCurrentAspectRatioChange(safeRatio)
            runtime.aspectRatioSession.select(safeRatio)
            runtime.scope.launch { runtime.aspectRatioSession.saveIfRemembered(context, safeRatio) }
        },
        onReloadVideo = actions.onReloadVideo,
        onFlipHorizontal = {
            if (runtime.navigationHdrSurfaceRequired) {
                runtime.showPlayerFeedback("HDR 原色输出不支持画面翻转，请先切换至普通画质")
            } else {
                runtime.onToggleFlipHorizontal()
            }
        },
        onFlipVertical = {
            if (runtime.navigationHdrSurfaceRequired) {
                runtime.showPlayerFeedback("HDR 原色输出不支持画面翻转，请先切换至普通画质")
            } else {
                runtime.onToggleFlipVertical()
            }
        },
        onVideoScaleChange = runtime.onVideoScaleChange,
        onQualityChange = { qid -> actions.onQualityChange(qid) },
        onSwitchCdn = actions.onSwitchCdn,
        onSwitchCdnTo = actions.onSwitchCdnTo,
        onProbeCdnCandidates = actions.onProbeCdnCandidates,
        onAudioOnlyToggle = actions.onAudioOnlyToggle,
        subtitleControlCallbacks = remember(
            runtime.subtitleControls,
            actions.onSubtitleTrackSelected,
            context,
        ) {
            createPlayerSubtitleControlCallbacks(
                primarySelectable = runtime.subtitleControls.controlState.primaryAvailable,
                secondarySelectable = runtime.subtitleControls.controlState.secondaryAvailable,
                onModePreferenceChange = runtime.subtitleControls.onModePreferenceChange,
                onTrackSelected = actions.onSubtitleTrackSelected,
                onLargeTextChange = runtime.subtitleControls.onLargeTextChange,
                onPositionLockedChange = { locked ->
                    runtime.scope.launch {
                        SettingsManager.setSubtitlePositionLocked(context, locked)
                    }
                },
            )
        },
        onSleepTimerChange = actions.onSleepTimerChange,
        onSetAbLoopPointA = runtime.abLoopController.setPointA,
        onSetAbLoopPointB = runtime.abLoopController.setPointB,
        onClearAbLoop = runtime.abLoopController.clear,
        onPortraitFullscreen = actions.onPortraitFullscreen.takeIf { runtime.videoPageStoryEnabled },
        onPipClick = actions.onPipClick,
        onSeekStart = { runtime.danmakuManager.prepareForSeekScrub() },
        onSeekDragStart = { position ->
            runtime.sharedSeekSessionState.value = startPlaybackSeekInteraction(
                state = runtime.sharedSeekSessionState.value,
                player = playerState.player,
                positionMs = position,
            )
        },
        onSeekDragUpdate = { position ->
            runtime.sharedSeekSessionState.value = updatePlaybackSeekInteraction(
                state = runtime.sharedSeekSessionState.value,
                positionMs = position,
            )
        },
        onSeekDragCancel = {
            runtime.sharedSeekSessionState.value = cancelPlaybackSeekInteraction(runtime.sharedSeekSessionState.value)
            runtime.danmakuManager.cancelSeekScrub()
        },
        onSeekTo = { runtime.commitExplicitSeek(it, false) },
        onChapterSeekTo = { runtime.commitExplicitSeek(it, true) },
        progressDisplayOverridePositionProvider = {
            resolveProgressDisplayOverridePositionMs(
                seekSession = runtime.sharedSeekSessionState.value,
                pendingPlaybackTransitionPositionMs = uiState.pendingPlaybackTransitionPositionMs,
                isLongPressing = runtime.isLongPressing,
                longPressSpeedLocked = runtime.longPressSpeedLocked,
            )
        },
        onCodecChange = actions.onCodecChange,
        onSecondCodecChange = actions.onSecondCodecChange,
        onAudioQualityChange = actions.onAudioQualityChange,
        onAnime4kToggle = { enabled ->
            runtime.onAnime4kToggle(enabled)
            runtime.settingsScope.launch {
                if (enabled && runtime.anime4kPluginInfo?.enabled != true) {
                    PluginManager.setEnabled(BuiltinPluginIds.VIDEO_ENHANCEMENT, true)
                }
                runtime.anime4kPlugin?.rememberCurrentVideoEnabled(enabled)
            }
        },
        onVideoEnhancementAlgorithmChange = { algorithm ->
            runtime.anime4kPlugin?.setAlgorithm(algorithm)
        },
        onAnime4kPresetChange = { preset ->
            runtime.anime4kPlugin?.setPreset(preset)
        },
        onFsrSharpnessChange = { sharpness ->
            runtime.anime4kPlugin?.setFsrSharpness(sharpness)
        },
        onAudioLangChange = actions.onAudioLangChange,
        onSaveCover = actions.onSaveCover,
        onCaptureScreenshot = {
            val playerView = runtime.playerViewProvider()
            if (playerView == null) {
                runtime.showPlayerFeedback("截图失败：播放器未就绪")
            } else {
                runtime.captureScreenshot(
                    playerView,
                    runtime.videoSizeState.first,
                    runtime.videoSizeState.second,
                    uiState.info.title,
                )
            }
        },
        onDownloadAudio = actions.onDownloadAudio,
        onPlayModeClick = actions.onPlayModeClick,
        onPlaybackSpeedChange = runtime.applyExplicitPlaybackSpeedChange,
        onShowEndDrawer = runtime.onShowEndDrawer,
        onDismissEndDrawer = runtime.onDismissEndDrawer,
        onToggleFollow = actions.onToggleFollow,
        onToggleLike = actions.onToggleLike,
        onDislike = actions.onDislike,
        onCoin = actions.onCoin,
        onToggleFavorite = actions.onToggleFavorite,
        onDrawerVideoClick = { vid, options ->
            actions.onRelatedVideoClick(vid, options)
        },
        onPageSelect = actions.onPageSelect,
        onPageStep = actions.onPageStep?.let { select ->
            { index, forward -> select(index, playbackStep(forward)) }
        },
        onExternalPlaylistClick = actions.onExternalPlaylistClick,
        onLandscapeCommentClick = actions.onLandscapeCommentClick,
        onShowDanmakuPool = { runtime.onShowDanmakuPoolSheetChange(true) },
        menuActions = remember(actions.menuActions, uiState.allVideoUrls, uiState.allAudioUrls) {
            actions.menuActions.copy(
                videoUrlCandidates = uiState.allVideoUrls,
                audioUrlCandidates = uiState.allAudioUrls,
            )
        },
        onTripleAction = actions.onTriple,
        onQuickFavorite = actions.onQuickFavorite,
    ).withPlayerDanmakuSettingsCallbacks(
        context = context,
        danmakuManager = runtime.danmakuManager,
        danmakuEnabled = runtime.danmakuEnabled,
        activeDanmakuScope = runtime.activeDanmakuScope,
        launchSettingsWrite = { write ->
            runtime.scope.launch { write() }
            Unit
        },
    )

    VideoPlayerOverlay(state = overlayState, actions = overlayActions)
}
