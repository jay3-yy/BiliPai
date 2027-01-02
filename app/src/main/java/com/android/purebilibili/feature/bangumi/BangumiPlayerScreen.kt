// 文件路径: feature/bangumi/BangumiPlayerScreen.kt
package com.android.purebilibili.feature.bangumi

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.android.purebilibili.feature.video.viewmodel.PlaybackEndResult
import com.android.purebilibili.feature.video.ui.section.PlayerAutoFullscreenEffect
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.suppressGlobalImagePlaceholder
import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import com.android.purebilibili.core.util.toUserFriendlyMessage

import com.android.purebilibili.core.player.rememberVisiblePlaybackWorkActive

import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.feature.video.player.basicPlayerKeyboardShortcuts
import com.android.purebilibili.core.ui.components.LocalAppBulletinController
import com.android.purebilibili.core.ui.components.showOrToast
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.rememberAppCollectionIcon
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.feature.download.BatchDownloadCandidate
import com.android.purebilibili.feature.download.buildBangumiBatchDownloadCandidates
import com.android.purebilibili.feature.download.BatchDownloadDialog
import com.android.purebilibili.feature.download.DownloadManager
import com.android.purebilibili.feature.download.DownloadQualityDialog
import androidx.compose.foundation.clickable


import com.android.purebilibili.feature.video.player.PlayerBackgroundPlaybackSessions
import com.android.purebilibili.feature.video.screen.resolvePhoneInlineVideoViewportHeightDp
import com.android.purebilibili.feature.video.screen.resolveVideoDetailStableStatusBarHeightDp
import com.android.purebilibili.feature.video.screen.resolveVideoDetailPortraitPlayerTopInsetDp
import com.android.purebilibili.feature.video.ambient.AmbientPresentation
import com.android.purebilibili.feature.video.ambient.AmbientFrameController
import com.android.purebilibili.feature.video.ambient.LocalAmbientPresentation
import com.android.purebilibili.feature.video.ambient.LocalAmbientController
import com.android.purebilibili.feature.video.ui.overlay.InlineVideoStatusBarBackdrop
import com.android.purebilibili.feature.video.ui.overlay.InlineVideoStatusBarState
import com.android.purebilibili.feature.video.ui.overlay.rememberInlineVideoStatusBarState
import com.android.purebilibili.feature.video.playback.session.PlaybackFirstFrameTracker
import com.android.purebilibili.feature.video.usecase.playPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction
import android.app.Activity
import com.android.purebilibili.feature.bangumi.ui.player.BangumiPlayerFeatures
import com.android.purebilibili.feature.bangumi.ui.player.rememberBangumiSubtitles
import com.android.purebilibili.feature.video.ui.components.LandscapeSidePanel
import com.android.purebilibili.feature.video.ui.components.LandscapeSidePanelEdge
import com.android.purebilibili.feature.video.ui.components.DanmakuSendDialog
import com.android.purebilibili.feature.video.ui.overlay.resolveLandscapeEndDrawerLayoutPolicy
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.offset
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.annotation.SuppressLint
import com.android.purebilibili.core.player.HiResCompatibleRenderersFactory
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.layoutHinges
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.core.util.formatAppAdaptiveStrategySnapshot
import com.android.purebilibili.core.util.resolvePlayerPresentationPolicy
import com.android.purebilibili.core.util.resolvePlayerWindowOrientationPolicy
import com.android.purebilibili.core.util.shouldReleaseOrientationLockOnDisplayRoleChange
import com.android.purebilibili.core.util.toAdaptiveStrategySnapshot
import com.android.purebilibili.core.ui.LocalNavigationBackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.android.purebilibili.feature.video.screen.applyVideoDetailSystemBarsSpec
import com.android.purebilibili.feature.video.screen.resolveVideoDetailSystemBarsApplySpec
import com.android.purebilibili.feature.video.screen.resolveVideoDetailSystemBarsVisibilityPolicy
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.setWindowNavigationBarColor
import com.android.purebilibili.core.ui.setWindowStatusBarColor
import com.android.purebilibili.feature.video.danmaku.rememberDanmakuManager
import com.android.purebilibili.feature.video.ui.section.DANMAKU_DURATION_READY_WAIT_INTERVAL_MS
import com.android.purebilibili.feature.video.ui.section.DANMAKU_DURATION_READY_WAIT_MAX_MS
import com.android.purebilibili.feature.video.ui.section.resolveDanmakuDurationHintMs
import com.android.purebilibili.feature.video.ui.section.shouldWaitForDanmakuDuration
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.handoff.PlaybackHandoffRegistry
import com.android.purebilibili.feature.video.ui.components.CoinDialog
import com.android.purebilibili.feature.video.viewmodel.CommentSortMode
import com.android.purebilibili.feature.video.viewmodel.VideoCommentViewModel
//  使用提取后的组件
import com.android.purebilibili.feature.bangumi.ui.player.BangumiPlayerView
import com.android.purebilibili.feature.bangumi.ui.player.BangumiPlayerContent
import com.android.purebilibili.feature.bangumi.ui.player.BangumiPlayerContentMode
import com.android.purebilibili.feature.bangumi.ui.player.BangumiLargeScreenLayout
import com.android.purebilibili.feature.video.screen.LargeScreenVideoTransitionGeometry
import com.android.purebilibili.feature.video.screen.largeScreenFullscreenEnterLayer
import com.android.purebilibili.feature.video.screen.largeScreenFullscreenExitLayer
import com.android.purebilibili.feature.video.screen.rememberLargeScreenInWindowFullscreenMotionState
import com.android.purebilibili.feature.video.screen.videoDetailTransitionSurface
import com.android.purebilibili.feature.video.screen.shouldUseLargeScreenVideoLayout
import com.android.purebilibili.feature.bangumi.ui.player.BangumiErrorContent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.android.purebilibili.core.util.FormatUtils
import androidx.compose.material.icons.Icons
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.lerp
import com.android.purebilibili.core.store.PortraitPlayerCollapseMode
import com.android.purebilibili.feature.bangumi.ui.player.BangumiCollapsedPlayerBar
import com.android.purebilibili.feature.video.policy.reduceVideoDetailPostScroll
import com.android.purebilibili.feature.video.policy.reduceVideoDetailPreScroll
import com.android.purebilibili.feature.video.screen.rememberInlinePortraitPlayerCollapseState
import com.android.purebilibili.feature.video.screen.PlayerCollapsePlaybackEffect
import com.android.purebilibili.feature.video.screen.CollapsedPlayerAction
import com.android.purebilibili.feature.video.screen.rememberCollapsedPlayerAction
import com.android.purebilibili.navigation3.LocalVideoDetailPredictiveBackFrozen
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

/**
 * 番剧播放页面
 *
 *  [重构] 简化后的主屏幕，播放器组件已拆分到 ui/player/ 目录
 */
@OptIn(ExperimentalMaterial3Api::class)
// ExoPlayer.Builder 与渲染器工厂属 media3 unstable API：屏幕在应用层封装后消费，opt-in 标记会级联污染导航调用方。
@SuppressLint("UnsafeOptInUsageError")
@Composable
fun BangumiPlayerScreen(
    seasonId: Long,
    epId: Long,
    resumePositionMs: Long = 0L,
    isCourse: Boolean = false,
    preferredAid: Long = 0L,
    mediaId: Long = 0L,
    onBack: () -> Unit,
    onNavigateToLogin: () -> Unit = {},
    onUserClick: (Long) -> Unit = {},
    onOpenBilibiliLink: ((String) -> Unit)? = null,
    onSeasonClick: (Long) -> Unit = {},
    viewModel: BangumiPlayerViewModel = viewModel(),
    commentViewModel: VideoCommentViewModel = viewModel()
) {
    val context = LocalContext.current
    val view = LocalView.current
    // 播放器构造放到后台；绑定与起播等入场转场结束，避免卡片形变期间抢占主线程。
    val playerSlot = rememberBangumiEntryPlayer(context)
    val navigationTransitionScope =
        com.android.purebilibili.core.ui.LocalVideoDetailNavigationTransitionScope.current
    val entryTransitionFinished =
        com.android.purebilibili.feature.video.screen.rememberVideoDetailEntryTransitionFinished(
            deferLoad = navigationTransitionScope != null,
            sharedTransitionScope = null,
            animatedVisibilityScope = null,
            fallbackDurationMillis = 0,
            navigationTransitionScope = navigationTransitionScope,
        )
    val exoPlayer = playerSlot.player
    if (exoPlayer == null) {
        BangumiPlayerEntryLoading()
        return
    }
    val collapsedPlayerAction = rememberCollapsedPlayerAction(exoPlayer)
    val originalSystemBarIconAppearance = remember(view) {
        view.context.findActivity()?.window?.let { window ->
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars to controller.isAppearanceLightNavigationBars
        }
    }
    val configuration = LocalConfiguration.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val coinDialogVisible by viewModel.coinDialogVisible.collectAsStateWithLifecycle()
    var showCourseDownloadMenu by remember { mutableStateOf(false) }
    var showCourseQualityDialog by remember { mutableStateOf(false) }
    var showCourseBatchDialog by remember { mutableStateOf(false) }
    val favoriteFolders by viewModel.favoriteFolders.collectAsStateWithLifecycle()
    val completionKeepsakePrompt by viewModel.completionKeepsakePrompt.collectAsStateWithLifecycle()
    val userCoinBalance by viewModel.userCoinBalance.collectAsStateWithLifecycle()
    val successState = uiState as? BangumiPlayerState.Success
    val currentEpisodeIdForDebug = successState?.currentEpisode?.id ?: epId
    val currentSeasonIdForTracker = successState?.seasonDetail?.seasonId ?: seasonId
    LaunchedEffect(currentSeasonIdForTracker, currentEpisodeIdForDebug) {
        BangumiCurrentPlaybackTracker.update(
            seasonId = currentSeasonIdForTracker,
            episodeId = currentEpisodeIdForDebug,
        )
    }
    var pendingEpisodeShare by remember(currentEpisodeIdForDebug) {
        mutableStateOf<com.android.purebilibili.feature.share.ContentSharePayload?>(null)
    }
    val currentCidForDebug = successState?.currentEpisode?.cid ?: 0L
    var playbackDebugSnapshot by remember {
        mutableStateOf(
            BangumiPlaybackDebugSnapshot(
                episodeId = currentEpisodeIdForDebug,
                cid = currentCidForDebug
            )
        )
    }
    // 与普通视频共用同一套手动起播判定：本集是否真的开始过、播放器是否已进入播放态。
    var hasManualStartPlaybackIntent by remember(exoPlayer, seasonId, epId) {
        mutableStateOf(false)
    }
    var manualStartPending by remember(exoPlayer, seasonId, epId) {
        mutableStateOf(false)
    }
    var collapsePlaybackState by remember(exoPlayer) { mutableIntStateOf(exoPlayer.playbackState) }
    var observedPlayWhenReady by remember(exoPlayer) {
        mutableStateOf(exoPlayer.playWhenReady)
    }
    var observedHasMediaItem by remember(exoPlayer) {
        mutableStateOf(exoPlayer.mediaItemCount > 0)
    }
    val hasPlayedCurrentMedia by PlaybackFirstFrameTracker
        .observeHasPlayed(exoPlayer)
        .collectAsStateWithLifecycle()
    val autoPlayOnOpenEnabled by com.android.purebilibili.core.store.SettingsManager
        .getClickToPlay(context)
        .collectAsStateWithLifecycle(
            initialValue = remember(context) {
                com.android.purebilibili.core.store.SettingsManager.getClickToPlaySync(context)
            }
        )
    val currentMediaPrepared = successState?.playUrl?.isNotBlank() == true && observedHasMediaItem
    val isPlaybackLoadFailed = uiState is BangumiPlayerState.Error ||
        (successState != null && successState.playUrl.isNullOrBlank() && successState.playbackErrorMessage != null)
    LaunchedEffect(currentMediaPrepared, observedPlayWhenReady) {
        if (currentMediaPrepared && observedPlayWhenReady) {
            hasManualStartPlaybackIntent = true
        }
    }
    val playFromManualStartCover: () -> Unit = {
        if (currentMediaPrepared) {
            hasManualStartPlaybackIntent = true
            playPlayerFromUserAction(exoPlayer)
        } else if (!isPlaybackLoadFailed) {
            manualStartPending = true
        }
    }
    LaunchedEffect(manualStartPending, currentMediaPrepared, isPlaybackLoadFailed) {
        if (manualStartPending && currentMediaPrepared && !isPlaybackLoadFailed) {
            hasManualStartPlaybackIntent = true
            manualStartPending = false
            playPlayerFromUserAction(exoPlayer)
        } else if (isPlaybackLoadFailed) {
            manualStartPending = false
        }
    }
    val latestDebugEpisodeId by rememberUpdatedState(currentEpisodeIdForDebug)
    val latestDebugCid by rememberUpdatedState(currentCidForDebug)
    val latestPlaybackDebugSnapshot by rememberUpdatedState(playbackDebugSnapshot)

    //  空降助手状态
    val sponsorSegment by viewModel.currentSponsorSegment.collectAsStateWithLifecycle()
    val showSponsorSkipButton by viewModel.showSkipButton.collectAsStateWithLifecycle()
    val sponsorBlockEnabled by com.android.purebilibili.core.store.SettingsManager
        .getSponsorBlockEnabled(context)
        .collectAsStateWithLifecycle(initialValue = false)
    val autoSkipOpEd by com.android.purebilibili.core.store.SettingsManager
        .getAutoSkipOpEd(context)
        .collectAsStateWithLifecycle(initialValue = false)

    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val windowSizeClass = LocalWindowSizeClass.current
    val appWindowAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val displayContext = appWindowAdaptiveInfo.displayContext
    val horizontalAdaptationEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getHorizontalAdaptationEnabled(context)
    }.collectAsStateWithLifecycle(
        initialValue = windowSizeClass.isTabletDevice || displayContext.isKnownFoldableDevice,
    )
    val isTablet = windowSizeClass.shouldUseSplitLayout || appWindowAdaptiveInfo.shouldAvoidHinge
    val appOrientationPolicy = com.android.purebilibili.core.util.LocalAppOrientationPolicy.current
    val effectiveHorizontalAdaptation =
        com.android.purebilibili.core.util.resolveEffectiveHorizontalAdaptationEnabled(
            horizontalAdaptationEnabled = horizontalAdaptationEnabled,
            appOrientationPolicy = appOrientationPolicy,
        )
    val allowLandscapeSplitDetail = isTablet || effectiveHorizontalAdaptation
    val hostActivity = remember(context) { context.findActivity() }
    val isActivityInMultiWindowMode = hostActivity?.let {
        com.android.purebilibili.feature.video.screen.isActivityInMultiWindowOrFloatingMode(
            activity = it,
            displayContext = displayContext,
        )
    } ?: displayContext.isInMultiWindowMode
    val playerWindowOrientationPolicy = remember(displayContext) {
        resolvePlayerWindowOrientationPolicy(displayContext)
    }
    val usesInWindowFullscreen = playerWindowOrientationPolicy.usesInWindowFullscreen
    var userRequestedFullscreen by rememberSaveable(seasonId) { mutableStateOf(false) }
    var manualPortraitHoldActive by rememberSaveable(seasonId) { mutableStateOf(false) }
    val playerPresentation = remember(
        displayContext,
        isLandscape,
        userRequestedFullscreen,
        isTablet,
        horizontalAdaptationEnabled,
        appOrientationPolicy,
        isActivityInMultiWindowMode,
    ) {
        resolvePlayerPresentationPolicy(
            displayContext = displayContext,
            isLandscape = isLandscape,
            userFullscreenIntent = userRequestedFullscreen,
            prefersManualFullscreen = isTablet,
            isInMultiWindowMode = isActivityInMultiWindowMode,
            horizontalAdaptationEnabled = horizontalAdaptationEnabled,
            appOrientationPolicy = appOrientationPolicy,
        )
    }
    val miniPlayerManager = remember(context) {
        MiniPlayerManager.getInstance(context.applicationContext)
    }
    var isInPipMode by remember(hostActivity) {
        mutableStateOf(android.os.Build.VERSION.SDK_INT >= 24 && hostActivity?.isInPictureInPictureMode == true)
    }
    DisposableEffect(hostActivity, miniPlayerManager) {
        val activity = hostActivity as? androidx.activity.ComponentActivity
        val listener = androidx.core.util.Consumer<androidx.core.app.PictureInPictureModeChangedInfo> {
            isInPipMode = it.isInPictureInPictureMode
            if (!it.isInPictureInPictureMode) {
                miniPlayerManager.updatePlaybackRoutePipRequest(false)
            }
        }
        activity?.addOnPictureInPictureModeChangedListener(listener)
        onDispose {
            activity?.removeOnPictureInPictureModeChangedListener(listener)
            miniPlayerManager.updatePlaybackRoutePipRequest(false)
        }
    }
    val isFullscreen = playerPresentation.isFullscreen || isInPipMode
    var isPlayerScreenLocked by rememberSaveable(seasonId) { mutableStateOf(false) }
    val hideGlobalStatusBar = com.android.purebilibili.core.ui.LocalHideGlobalStatusBar.current
    val statusBarsInsetTop = WindowInsets.statusBars
        .asPaddingValues()
        .calculateTopPadding()
    val stableStatusBarHeight = resolveVideoDetailStableStatusBarHeightDp(
        visibleStatusBarHeightDp = statusBarsInsetTop.value,
        statusBarIgnoringVisibilityHeightDp = WindowInsets.statusBarsIgnoringVisibility
            .asPaddingValues().calculateTopPadding().value,
        hideStatusBars = isFullscreen || hideGlobalStatusBar,
    )
    val portraitPlayerTopPadding = if (!isFullscreen && hideGlobalStatusBar) {
        WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
    } else {
        resolveVideoDetailPortraitPlayerTopInsetDp(
            stableStatusBarHeightDp = stableStatusBarHeight,
            hideStatusBars = isFullscreen,
        ).dp
    }
    val immersiveStatusBarBackdropEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getHideVideoPageStatusBar(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) { com.android.purebilibili.core.store.SettingsManager.getHideVideoPageStatusBarSync(context) }
    )
    val ambientPresentation = remember(seasonId) { AmbientPresentation() }
    val ambientController = remember(ambientPresentation) { AmbientFrameController(ambientPresentation) }
    val autoRotateEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getAutoRotateEnabled(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.store.SettingsManager.isAutoRotateEnabledSync(context)
        }
    )
    val rotationSensitivity by remember(context) {
        com.android.purebilibili.core.store.ContentDisplayPreferences.rotationSensitivity(context)
    }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.util.PlayerRotationSensitivity.STANDARD)
    val landscapeHoldEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getLandscapeHoldEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val systemAutoRotateEnabled by com.android.purebilibili.feature.video.screen.rememberSystemAutoRotateEnabled(context)
    val sensorAutoRotateEnabled =
        com.android.purebilibili.core.util.resolveEffectiveAutoRotateSensorEnabled(
            autoRotateEnabled = autoRotateEnabled,
            appOrientationPolicy = appOrientationPolicy,
        )

    DisposableEffect(miniPlayerManager, viewModel) {
        val nextBangumiCallback: (PlaylistItem) -> Unit = { item ->
            val season = item.seasonId
            val ep = item.epId
            if (season != null && ep != null && season > 0L && ep > 0L) {
                viewModel.loadBangumiPlay(season, ep, isCourse = isCourse, autoPlay = true)
            }
        }
        val previousBangumiCallback: (PlaylistItem) -> Unit = { item ->
            val season = item.seasonId
            val ep = item.epId
            if (season != null && ep != null && season > 0L && ep > 0L) {
                viewModel.loadBangumiPlay(season, ep, isCourse = isCourse, autoPlay = true)
            }
        }
        miniPlayerManager.onPlayNextBangumiCallback = nextBangumiCallback
        miniPlayerManager.onPlayPreviousBangumiCallback = previousBangumiCallback
        onDispose {
            if (miniPlayerManager.onPlayNextBangumiCallback === nextBangumiCallback) {
                miniPlayerManager.onPlayNextBangumiCallback = null
            }
            if (miniPlayerManager.onPlayPreviousBangumiCallback === previousBangumiCallback) {
                miniPlayerManager.onPlayPreviousBangumiCallback = null
            }
        }
    }

    //  [优化] 播放诊断监听先于加载注册，避免错过首帧事件后误报黑屏
    DisposableEffect(exoPlayer) {
        fun updatePlaybackDebug(
            event: String,
            firstFrameRendered: Boolean = latestPlaybackDebugSnapshot.firstFrameRendered
        ) {
            playbackDebugSnapshot = playbackDebugSnapshot.copy(
                episodeId = latestDebugEpisodeId,
                cid = latestDebugCid,
                playbackState = exoPlayer.playbackState,
                playWhenReady = exoPlayer.playWhenReady,
                isPlaying = exoPlayer.isPlaying,
                firstFrameRendered = firstFrameRendered,
                lastVideoEvent = event
            )
        }
        val errorListener = object : androidx.media3.common.Player.Listener {
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                updatePlaybackDebug("player error ${error.errorCodeName}")
                android.util.Log.e("BangumiPlayer", "❌ 播放错误: ${error.errorCodeName} - ${error.message}", error)
                // DRM 加密流（课程 4K 等高码率档）本播放器不支持解密，自动降档重试
                val isDrmError = error.errorCodeName == "ERROR_CODE_DRM_SCHEME_UNSUPPORTED" ||
                    error.errorCodeName == "ERROR_CODE_DRM_CONTENT_ERROR" ||
                    error.errorCodeName == "ERROR_CODE_DRM_SYSTEM_UNSUPPORTED"
                if (isDrmError) {
                    viewModel.handlePlaybackDrmError()
                }
            }

            override fun onPlayerErrorChanged(error: androidx.media3.common.PlaybackException?) {
                if (error != null) {
                    updatePlaybackDebug("player error changed ${error.errorCodeName}")
                    android.util.Log.w("BangumiPlayer", "⚠️ 播放器错误变化: ${error.errorCodeName}")
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val stateName = when (playbackState) {
                    androidx.media3.common.Player.STATE_IDLE -> "IDLE"
                    androidx.media3.common.Player.STATE_BUFFERING -> "BUFFERING"
                    androidx.media3.common.Player.STATE_READY -> "READY"
                    androidx.media3.common.Player.STATE_ENDED -> "ENDED"
                    else -> "UNKNOWN"
                }
                updatePlaybackDebug("playback state $stateName")
                android.util.Log.d("BangumiPlayer", "🎬 播放状态变化: $stateName, isPlaying=${exoPlayer.isPlaying}")
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updatePlaybackDebug("isPlaying=$isPlaying")
                android.util.Log.d("BangumiPlayer", "▶️ 播放状态: isPlaying=$isPlaying")
            }

            override fun onRenderedFirstFrame() {
                updatePlaybackDebug(
                    event = "first frame rendered",
                    firstFrameRendered = true
                )
                android.util.Log.d("BangumiPlayer", "🎬 首帧已渲染")
            }
        }
        exoPlayer.addListener(errorListener)
        onDispose { exoPlayer.removeListener(errorListener) }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                observedPlayWhenReady = playWhenReady
                observedHasMediaItem = exoPlayer.mediaItemCount > 0
                if (playWhenReady && observedHasMediaItem) hasManualStartPlaybackIntent = true
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                collapsePlaybackState = playbackState
                observedPlayWhenReady = exoPlayer.playWhenReady
                observedHasMediaItem = exoPlayer.mediaItemCount > 0
            }

            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                observedHasMediaItem = exoPlayer.mediaItemCount > 0
                observedPlayWhenReady = exoPlayer.playWhenReady
            }
        }
        exoPlayer.addListener(listener)
        collapsePlaybackState = exoPlayer.playbackState
        observedPlayWhenReady = exoPlayer.playWhenReady
        observedHasMediaItem = exoPlayer.mediaItemCount > 0
        if (exoPlayer.playWhenReady && observedHasMediaItem) hasManualStartPlaybackIntent = true
        onDispose { exoPlayer.removeListener(listener) }
    }

    // 附加播放器到 ViewModel 并加载番剧
    // 使用同一个 LaunchedEffect 确保顺序执行，避免竞态条件
    LaunchedEffect(
        exoPlayer,
        seasonId,
        epId,
        resumePositionMs,
        isCourse,
        preferredAid,
        mediaId,
        entryTransitionFinished,
    ) {
        if (!entryTransitionFinished) return@LaunchedEffect
        miniPlayerManager.beginPageOwnedPlayback(exoPlayer)
        // 先附加播放器
        viewModel.attachPlayer(exoPlayer)
        // 然后加载番剧
        viewModel.loadBangumiPlay(
            seasonId,
            epId,
            resumePositionMs,
            isCourse = isCourse,
            preferredAid = preferredAid,
            mediaId = mediaId,
            autoPlayOnEntry = autoPlayOnOpenEnabled,
        )
    }

    val coinSuccessHaptic = rememberUpdatedState(
        com.android.purebilibili.feature.video.ui.components.rememberVideoActionSuccessHaptic()
    )
    LaunchedEffect(viewModel) {
        viewModel.coinSuccessEvents.collect { (episodeId, account) ->
            val current = viewModel.uiState.value as? BangumiPlayerState.Success
            if (current?.currentEpisode?.id == episodeId &&
                com.android.purebilibili.core.store.TokenManager.accountIdentity.value == account
            ) coinSuccessHaptic.value()
        }
    }
    LaunchedEffect(viewModel, context) {
        viewModel.toastEvent.collect { message ->
            AppStatusPillBus.showOrToast(context, message)
        }
    }
    val likeBulletinController by rememberUpdatedState(
        LocalAppBulletinController.current.takeUnless { isInPipMode },
    )
    LaunchedEffect(viewModel, context) {
        viewModel.likeFeedbackEvents.collect { message ->
            likeBulletinController.showOrToast(context, message)
        }
    }

    LaunchedEffect(currentEpisodeIdForDebug, currentCidForDebug) {
        playbackDebugSnapshot = playbackDebugSnapshot.resetForEpisode(
            episodeId = currentEpisodeIdForDebug,
            cid = currentCidForDebug
        )
    }
    // 片头片尾与空降片段的判断跟随可见窗口中的播放时间。
    val bangumiSkipWorkActive = rememberVisiblePlaybackWorkActive() && !isInPipMode
    val sponsorEpisode = successState?.takeIf { !it.playUrl.isNullOrBlank() }?.currentEpisode
    LaunchedEffect(viewModel, sponsorBlockEnabled, sponsorEpisode?.bvid, sponsorEpisode?.cid) {
        if (sponsorBlockEnabled && sponsorEpisode != null) {
            viewModel.runEpisodeSponsorPlayback(sponsorEpisode)
        }
    }
    LaunchedEffect(viewModel, sponsorBlockEnabled, sponsorEpisode?.cid, bangumiSkipWorkActive) {
        if (sponsorBlockEnabled && sponsorEpisode != null && bangumiSkipWorkActive) {
            try {
                while (true) {
                    kotlinx.coroutines.delay(500)
                    viewModel.checkAndSkipSponsor()
                }
            } finally {
                viewModel.restoreSponsorMutedVolume()
            }
        }
    }
    LaunchedEffect(
        autoSkipOpEd,
        successState?.currentEpisode?.id,
        successState?.currentEpisode?.skip,
        bangumiSkipWorkActive,
    ) {
        if (autoSkipOpEd && successState?.currentEpisode?.skip != null && bangumiSkipWorkActive) {
            while (true) {
                kotlinx.coroutines.delay(250)
                viewModel.checkAndSkipEpisodeOpEd()
            }
        }
    }

    // 横竖屏复用当前播放身份的 Session，换集时旧 Session 自动释放。
    val danmakuManager = rememberDanmakuManager("bangumi:$seasonId:$currentEpisodeIdForDebug")
    val activeDanmakuScope = remember(isFullscreen) {
        com.android.purebilibili.core.store.resolveDanmakuSettingsScope(isFullscreen)
    }

    // 弹幕开关设置
    val scope = rememberCoroutineScope()  //  用于弹幕开关和设置保存
    val danmakuSettings by com.android.purebilibili.core.store.SettingsManager
        .getDanmakuSettings(context, activeDanmakuScope)
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
                .getCachedDanmakuSettings(activeDanmakuScope)
                ?: com.android.purebilibili.core.store.DanmakuSettings()
        )
    val danmakuAllowed = canShowBangumiDanmaku(successState?.seasonDetail?.rights)
    var landscapeCommentVisible by rememberSaveable(seasonId) { mutableStateOf(false) }
    var landscapeCommentOnLeft by rememberSaveable(seasonId) { mutableStateOf(false) }
    val landscapeCommentCloseProgress = remember(seasonId) { mutableFloatStateOf(1f) }
    var measuredCommentWidthPx by remember { mutableIntStateOf(0) }
    val commentWidthDp = resolveLandscapeEndDrawerLayoutPolicy(windowSizeClass.widthDp.value.toInt()).drawerWidthDp
    val commentPanelAvailable = isFullscreen && !isInPipMode && successState != null
    val commentPanelVisible = landscapeCommentVisible && commentPanelAvailable
    LaunchedEffect(isFullscreen, isInPipMode) {
        if (!isFullscreen || isInPipMode) {
            landscapeCommentVisible = false
            commentViewModel.closeSubReply()
        }
    }
    var showDanmakuSend by remember(successState?.currentEpisode?.id) { mutableStateOf(false) }
    var sendingDanmaku by remember(successState?.currentEpisode?.id) { mutableStateOf(false) }
    var danmakuSendJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    DisposableEffect(successState?.currentEpisode?.id) {
        onDispose { danmakuSendJob?.cancel() }
    }
    var isAudioOnly by rememberSaveable(seasonId) { mutableStateOf(false) }
    var isFlippedHorizontal by rememberSaveable(seasonId) { mutableStateOf(false) }
    var isFlippedVertical by rememberSaveable(seasonId) { mutableStateOf(false) }
    LaunchedEffect(exoPlayer, isAudioOnly) {
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, isAudioOnly).build()
    }
    val activeLocalSleepTimer by miniPlayerManager.sleepTimer.collectAsStateWithLifecycle()
    val activeCountdownSleepTimer = activeLocalSleepTimer?.resolveForPlayer(exoPlayer) as?
        com.android.purebilibili.feature.audio.player.PlaybackSleepTimer.Countdown
    val sleepTimerMinutes = activeCountdownSleepTimer?.minutes
    val sleepDeadlineMs = activeCountdownSleepTimer?.deadlineMs
    LaunchedEffect(miniPlayerManager, hostActivity) {
        miniPlayerManager.attachSleepTimerActivity(hostActivity)
    }
    DisposableEffect(miniPlayerManager, exoPlayer) {
        miniPlayerManager.attachSleepTimerPlayer(exoPlayer)
        onDispose {
            miniPlayerManager.detachSleepTimerPlayer(exoPlayer)
        }
    }
    com.android.purebilibili.feature.video.player.PlayerBackgroundPlaybackLifecycleEffect(
        player = exoPlayer,
        key = "video:${successState?.currentEpisode?.bvid.orEmpty()}",
        isInPipMode = isInPipMode,
        sleepDeadlineMs = { sleepDeadlineMs },
    )
    val subtitleState = rememberBangumiSubtitles(
        successState?.currentEpisode?.bvid.orEmpty(), successState?.currentEpisode?.cid ?: 0L, exoPlayer
    )
    val abLoopController = com.android.purebilibili.feature.video.playback.policy.rememberPlayerAbLoopController(
        player = exoPlayer,
        identityKey = "${successState?.currentEpisode?.bvid.orEmpty()}_${successState?.currentEpisode?.cid ?: 0L}",
        onSeekedToA = { pointA -> danmakuManager.seekTo(pointA) },
    )
    fun seekFromComment(positionMs: Long) {
        val duration = exoPlayer.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction(exoPlayer, positionMs.coerceIn(0L, duration))
    }
    val onDanmakuInputClick: () -> Unit = {
        if (!danmakuAllowed) AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_pgm_dm_unsupported_ep))
        else if (successState?.isLoggedIn != true) onNavigateToLogin()
        else showDanmakuSend = true
    }
    val playerFeatures = BangumiPlayerFeatures(
        shareSeasonType = successState?.seasonDetail?.seasonType ?: 0,
        commentVisible = commentPanelVisible, commentOnLeft = landscapeCommentOnLeft,
        commentWidthDp = commentWidthDp,
        commentCloseProgressProvider = { landscapeCommentCloseProgress.floatValue },
        onCommentClick = if (commentPanelAvailable) ({
            landscapeCommentVisible = !landscapeCommentVisible
        }) else null,
        onDanmakuInputClick = onDanmakuInputClick,
        isInPipMode = isInPipMode,
        onPipClick = {
            if (android.os.Build.VERSION.SDK_INT >= 26 && hostActivity != null &&
                hostActivity.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
                try {
                    landscapeCommentVisible = false
                    showDanmakuSend = false
                    val params = android.app.PictureInPictureParams.Builder()
                        .setAspectRatio(com.android.purebilibili.core.util.resolveSafeAndroidPipRational(
                            exoPlayer.videoSize.width, exoPlayer.videoSize.height
                        )).build()
                    miniPlayerManager.updatePlaybackRoutePipRequest(true)
                    if (!hostActivity.enterPictureInPictureMode(params)) {
                        miniPlayerManager.updatePlaybackRoutePipRequest(false)
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_pgm_pip_check_perm))
                    }
                } catch (error: IllegalStateException) {
                    miniPlayerManager.updatePlaybackRoutePipRequest(false)
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_pgm_pip_unavailable_now))
                } catch (error: IllegalArgumentException) {
                    miniPlayerManager.updatePlaybackRoutePipRequest(false)
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_pgm_pip_unsupported_params))
                } catch (error: SecurityException) {
                    miniPlayerManager.updatePlaybackRoutePipRequest(false)
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_pgm_pip_check_perm))
                }
            } else AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_pgm_pip_unsupported_device))
        },
        isAudioOnly = isAudioOnly,
        onAudioOnlyToggle = { isAudioOnly = !isAudioOnly },
        isFlippedHorizontal = isFlippedHorizontal,
        isFlippedVertical = isFlippedVertical,
        onFlipHorizontal = { isFlippedHorizontal = !isFlippedHorizontal },
        onFlipVertical = { isFlippedVertical = !isFlippedVertical },
        onSaveCover = { viewModel.saveCover(context) },
        onDownloadAudio = viewModel::downloadAudio,
        sleepTimerMinutes = sleepTimerMinutes,
        onSleepTimerChange = { minutes ->
            val timer = minutes?.takeIf { it > 0 }?.let {
                com.android.purebilibili.feature.audio.player.PlaybackSleepTimer.Countdown(
                    minutes = it,
                    deadlineMs = android.os.SystemClock.elapsedRealtime() + it * 60_000L,
                )
            }
            miniPlayerManager.setSleepTimer(exoPlayer, timer)
        },
        abLoopState = abLoopController.state,
        onSetAbLoopPointA = abLoopController.setPointA,
        onSetAbLoopPointB = abLoopController.setPointB,
        onClearAbLoop = abLoopController.clear,
        subtitle = subtitleState,
    )
    val danmakuEnabled = danmakuSettings.enabled && danmakuAllowed
    val toggleDanmaku: () -> Unit = {
        if (!danmakuAllowed) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_pgm_dm_unsupported_ep))
        } else {
            scope.launch {
                com.android.purebilibili.core.store.SettingsManager.setDanmakuEnabled(
                    context,
                    !danmakuEnabled,
                    activeDanmakuScope,
                )
            }
        }
    }

    //  倍速状态
    var currentSpeed by remember { mutableFloatStateOf(1.0f) }

    //  弹幕设置状态
    val danmakuOpacity = danmakuSettings.opacity
    val danmakuFontScale = danmakuSettings.fontScale
    val danmakuSpeed = danmakuSettings.speed
    val danmakuDisplayArea = danmakuSettings.displayArea
    val danmakuMergeDuplicates = danmakuSettings.mergeDuplicates
    val danmakuDuplicateMergeWindowMs = danmakuSettings.duplicateMergeWindowMs
    val danmakuDuplicateMergeCountThreshold = danmakuSettings.duplicateMergeCountThreshold
    val danmakuAllowScroll = danmakuSettings.allowScroll
    val danmakuAllowTop = danmakuSettings.allowTop
    val danmakuAllowBottom = danmakuSettings.allowBottom
    val danmakuAllowColorful = danmakuSettings.allowColorful
    val danmakuAllowSpecial = danmakuSettings.allowSpecial
    val danmakuBlockRules = danmakuSettings.blockRules

    //  弹幕设置变化时实时应用到 DanmakuManager
    LaunchedEffect(danmakuManager, danmakuSettings) {
        danmakuManager.updateSettings(settings = danmakuSettings)
    }

    // 获取当前剧集 cid
    val currentCid = (uiState as? BangumiPlayerState.Success)?.currentEpisode?.cid ?: 0L
    val currentAid = (uiState as? BangumiPlayerState.Success)?.currentEpisode?.aid ?: 0L
    val defaultCommentSortMode by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getCommentDefaultSortMode(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) { com.android.purebilibili.core.store.SettingsManager.getCommentDefaultSortModeSync(context) },
        context = kotlin.coroutines.EmptyCoroutineContext
    )
    val preferredCommentSortMode = remember(defaultCommentSortMode) {
        CommentSortMode.fromApiMode(defaultCommentSortMode)
    }

    LaunchedEffect(currentEpisodeIdForDebug, currentAid, preferredCommentSortMode, successState?.seasonDetail?.stat?.reply) {
        val isPugv = isCourse || successState?.seasonDetail?.seasonType == 10
        val targetOid = if (isPugv) (successState?.currentEpisode?.id ?: currentEpisodeIdForDebug) else currentAid
        val targetType = if (isPugv) 33 else 1
        val targetUpMid = successState?.seasonDetail?.upInfo?.mid ?: 0L
        if (targetOid > 0L) {
            commentViewModel.init(
                aid = targetOid,
                upMid = targetUpMid,
                preferredSortMode = preferredCommentSortMode,
                expectedReplyCount = successState?.seasonDetail?.stat?.reply?.toInt() ?: 0,
                commentType = targetType
            )
        }
    }

    // 加载弹幕 - 在父级组件管理
    //  [修复] 等待播放器 duration 可用后再加载弹幕，启用 Protobuf API
    LaunchedEffect(
        danmakuManager,
        currentCid,
        currentAid,
        danmakuEnabled,
        exoPlayer,
        successState?.currentEpisode?.duration,
    ) {
        android.util.Log.d("BangumiPlayer", "🎯 Parent Danmaku LaunchedEffect: cid=$currentCid, aid=$currentAid, enabled=$danmakuEnabled")
        if (currentCid > 0 && danmakuEnabled) {
            danmakuManager.isEnabled = true

            var durationMs = resolveDanmakuDurationHintMs(
                playerDurationMs = exoPlayer.duration,
                metadataDurationMs = successState?.currentEpisode?.duration ?: 0L,
            )
            if (shouldWaitForDanmakuDuration(
                    cid = currentCid,
                    danmakuEnabled = danmakuEnabled,
                    hasCachedData = danmakuManager.hasCachedDanmaku(currentCid),
                    durationHintMs = durationMs,
                )
            ) {
                var waitedMs = 0L
                while (waitedMs < DANMAKU_DURATION_READY_WAIT_MAX_MS) {
                    durationMs = exoPlayer.duration.takeIf { it > 0L } ?: 0L
                    if (durationMs > 0L) break
                    kotlinx.coroutines.delay(DANMAKU_DURATION_READY_WAIT_INTERVAL_MS)
                    waitedMs += DANMAKU_DURATION_READY_WAIT_INTERVAL_MS
                }
            }

            android.util.Log.d("BangumiPlayer", "🎯 Loading danmaku for cid=$currentCid, aid=$currentAid, duration=${durationMs}ms")
            danmakuManager.loadDanmaku(
                currentCid,
                currentAid,
                durationMs,
                successState?.currentEpisode?.bvid.orEmpty()
            )
        } else {
            danmakuManager.isEnabled = false
        }
    }

    // 绑定 Player
    DisposableEffect(danmakuManager, exoPlayer) {
        danmakuManager.attachPlayer(exoPlayer)
        onDispose { danmakuManager.detachPlayer(exoPlayer) }
    }

    val nearbyBangumiTitle = successState?.let { state ->
        listOf(
            state.seasonDetail.title,
            state.currentEpisode.longTitle.ifBlank { state.currentEpisode.title },
        ).filter { it.isNotBlank() }.joinToString(" · ")
    }.orEmpty()
    val nearbyBangumiCover = successState?.let { state ->
        state.currentEpisode.cover.ifBlank { state.seasonDetail.cover }
    }.orEmpty()
    val nearbyBangumiBvid = successState?.currentEpisode?.bvid.orEmpty()
    val nearbyBangumiQualityId = successState?.quality ?: 0
    val nearbyBangumiQualityLabel = remember(
        successState?.quality,
        successState?.acceptQuality,
        successState?.acceptDescription,
    ) {
        val state = successState ?: return@remember ""
        val idx = state.acceptQuality.indexOf(state.quality)
        state.acceptDescription.getOrNull(idx).orEmpty()
    }
    val nearbyBangumiAvailableQualities = successState?.acceptQuality.orEmpty()
    val nearbyBangumiAudioQualityId = successState?.selectedAudioQuality?.takeIf { it > 0 } ?: 0
    val nearbyBangumiAudioQualityLabel = remember(
        successState?.selectedAudioQuality,
        successState?.availableAudioQualities,
    ) {
        val state = successState ?: return@remember ""
        state.availableAudioQualities.firstOrNull { it.preferenceId == state.selectedAudioQuality }?.label.orEmpty()
    }
    val nearbyBangumiAvailableAudioQualities = remember(successState?.availableAudioQualities) {
        successState?.availableAudioQualities
            ?.map { it.preferenceId }
            ?.filter { it > 0 }
            .orEmpty()
    }
    DisposableEffect(
        exoPlayer,
        seasonId,
        currentEpisodeIdForDebug,
        currentCid,
        nearbyBangumiTitle,
        nearbyBangumiCover,
        nearbyBangumiBvid,
        nearbyBangumiQualityId,
        nearbyBangumiQualityLabel,
        danmakuEnabled,
        nearbyBangumiAudioQualityId,
        nearbyBangumiAudioQualityLabel,
        nearbyBangumiAvailableQualities,
        nearbyBangumiAvailableAudioQualities,
    ) {
        PlaybackHandoffRegistry.publishBangumi(
            seasonId = seasonId,
            epId = currentEpisodeIdForDebug,
            positionProvider = { exoPlayer.currentPosition }
        )
        com.android.purebilibili.feature.video.assist.AssistContentContextRegistry.publishBangumiMeta(
            com.android.purebilibili.feature.video.assist.BangumiAssistMeta(
                seasonId = seasonId,
                epId = currentEpisodeIdForDebug,
                title = nearbyBangumiTitle,
                coverUrl = nearbyBangumiCover,
                durationProvider = { exoPlayer.duration.coerceAtLeast(0L) },
            ),
        )
        com.android.purebilibili.feature.nearby.NearbyPlaybackBridge.bindBangumi(
            seasonId = seasonId,
            epId = currentEpisodeIdForDebug,
            bvid = nearbyBangumiBvid,
            cid = currentCid,
            title = nearbyBangumiTitle,
            cover = nearbyBangumiCover,
            player = exoPlayer,
            qualityId = nearbyBangumiQualityId,
            qualityLabel = nearbyBangumiQualityLabel,
            danmakuEnabled = danmakuEnabled,
            audioQualityId = nearbyBangumiAudioQualityId,
            audioQualityLabel = nearbyBangumiAudioQualityLabel,
            availableQualityIds = nearbyBangumiAvailableQualities,
            availableAudioQualityIds = nearbyBangumiAvailableAudioQualities,
            onChangeQuality = { viewModel.changeQuality(it) },
            onChangeAudioQuality = viewModel::changeAudioQuality,
        )
        onDispose {
            PlaybackHandoffRegistry.clearBangumi(seasonId, currentEpisodeIdForDebug)
            com.android.purebilibili.feature.video.assist.AssistContentContextRegistry.clearBangumiMeta(
                seasonId = seasonId,
                epId = currentEpisodeIdForDebug,
            )
            com.android.purebilibili.feature.nearby.NearbyPlaybackBridge.unbindBangumi(exoPlayer)
        }
    }

    com.android.purebilibili.feature.video.screen.VideoDetailKeepScreenOnEffect(
        window = context.findActivity()?.window,
        player = exoPlayer,
        enabled = !isAudioOnly,
    )

    val latestAppOrientationPolicy by rememberUpdatedState(appOrientationPolicy)
    val progressLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(progressLifecycleOwner, viewModel) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE ||
                event == androidx.lifecycle.Lifecycle.Event.ON_STOP
            ) {
                viewModel.flushBangumiPlaybackHeartbeat()
            }
        }
        progressLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { progressLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // 清理播放器 +  屏幕常亮管理
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window


        onDispose {
            viewModel.detachPlayer(exoPlayer)
            miniPlayerManager.endPageOwnedPlayback(exoPlayer)
            playerSlot.release()
            // 离开番剧页后按全局方向策略恢复或保持横屏。
            context.findActivity()?.applyPlayerRequestedOrientation(
                requestedOrientation = com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation(
                    latestAppOrientationPolicy
                ),
                displayContext = displayContext,
            )

            //  [修复] 离开番剧播放页时若无其他活跃播放租约，取消屏幕常亮
            window?.let(com.android.purebilibili.feature.video.screen.AppWindowKeepScreenOnCoordinator::clearIfIdle)

            //  [修复] 恢复系统亮度控制，解除亮度锁定
            window?.let { w ->
                val params = w.attributes
                params.screenBrightness = -1f  // -1f 表示跟随系统亮度
                w.attributes = params
            }
        }
    }

    val hasAutoEnteredFullscreenState = rememberSaveable(seasonId) { mutableStateOf(false) }

    // 辅助函数：切换屏幕方向
    fun toggleOrientation() {
        hasAutoEnteredFullscreenState.value = true
        val target = resolveBangumiToggleOrientationTarget(
            isFullscreen = isFullscreen,
            isTablet = allowLandscapeSplitDetail,
            usesInWindowFullscreen = usesInWindowFullscreen,
            isInMultiWindowMode = isActivityInMultiWindowMode,
            appOrientationPolicy = appOrientationPolicy,
        )
        if (target == null) {
            userRequestedFullscreen = !isFullscreen
            return
        }
        val activity = context.findActivity() ?: return
        val nextFullscreen = !isFullscreen
        userRequestedFullscreen = nextFullscreen
        manualPortraitHoldActive = !nextFullscreen && playerPresentation.isOrientationDriven &&
            !isActivityInMultiWindowMode &&
            com.android.purebilibili.feature.video.screen.shouldHoldPortraitAfterPhoneExit(
                appOrientationPolicy, systemAutoRotateEnabled,
            )
        val effectiveTarget = if (manualPortraitHoldActive) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else if (
            !sensorAutoRotateEnabled &&
            !systemAutoRotateEnabled &&
            target == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        ) {
            com.android.purebilibili.feature.video.screen.resolveCurrentExactLandscapeOrientation(
                activity.requestedOrientation
            ) ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            target
        }
        activity.applyPlayerRequestedOrientation(
            requestedOrientation = effectiveTarget,
            displayContext = displayContext,
        )
    }

    BangumiAutoFullscreenEffect(
        player = exoPlayer,
        currentEpisodeId = currentEpisodeIdForDebug,
        isFullscreen = isFullscreen,
        isInPipMode = isInPipMode,
        isAudioOnly = isAudioOnly,
        hasAutoEnteredFullscreenState = hasAutoEnteredFullscreenState,
        playbackEnds = viewModel.playbackEnds,
        onToggleFullscreen = ::toggleOrientation,
    )

    var previousDisplayRole by remember {
        mutableStateOf(displayContext.foldableDisplayRole)
    }
    LaunchedEffect(hostActivity, displayContext.foldableDisplayRole, usesInWindowFullscreen) {
        val shouldReleaseLock = shouldReleaseOrientationLockOnDisplayRoleChange(
            previousRole = previousDisplayRole,
            nextRole = displayContext.foldableDisplayRole,
        )
        if (shouldReleaseLock || usesInWindowFullscreen) {
            manualPortraitHoldActive = false
            hostActivity?.applyPlayerRequestedOrientation(
                requestedOrientation = com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation(
                    appOrientationPolicy
                ),
                displayContext = displayContext,
            )
        }
        previousDisplayRole = displayContext.foldableDisplayRole
    }

    LaunchedEffect(appWindowAdaptiveInfo, playerPresentation) {
        com.android.purebilibili.core.util.Logger.d(
            "BangumiPlayerScreen",
            formatAppAdaptiveStrategySnapshot(
                appWindowAdaptiveInfo.toAdaptiveStrategySnapshot(
                    playerPresentation = if (playerPresentation.usesInWindowFullscreen) {
                        "in-window(user=${playerPresentation.userFullscreenIntent}," +
                            "fullscreen=${playerPresentation.isFullscreen})"
                    } else if (playerPresentation.orientationGeneratedFullscreen) {
                        "orientation-generated"
                    } else if (playerPresentation.isFullscreen) {
                        "user-fullscreen"
                    } else {
                        "inline"
                    },
                )
            ),
        )
    }

    val latestIsFullscreenForLockRestore by rememberUpdatedState(isFullscreen)
    DisposableEffect(context, displayContext, isFullscreen, isPlayerScreenLocked, isTablet) {
        val activity = context.findActivity()
        val shouldLockOrientation = !isTablet && isFullscreen && isPlayerScreenLocked
        val previousRequestedOrientation = activity?.requestedOrientation
        if (shouldLockOrientation) {
            activity?.applyPlayerRequestedOrientation(
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED,
                displayContext = displayContext,
            )
        }
        onDispose {
            // 仅仍在全屏内取消锁屏时回滚方向；因退出全屏或进 PiP dispose 时不得写回横屏方向。
            if (
                activity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LOCKED &&
                previousRequestedOrientation != null &&
                latestIsFullscreenForLockRestore
            ) {
                activity.applyPlayerRequestedOrientation(
                    requestedOrientation = previousRequestedOrientation,
                    displayContext = displayContext,
                )
            }
        }
    }

    // 关闭自动旋转时固定在用户选择的模式，避免系统方向设置绕过应用开关。
    LaunchedEffect(
        hostActivity,
        sensorAutoRotateEnabled,
        manualPortraitHoldActive,
        systemAutoRotateEnabled,
        appOrientationPolicy,
        allowLandscapeSplitDetail,
        usesInWindowFullscreen,
        userRequestedFullscreen,
        isPlayerScreenLocked,
        isInPipMode,
        isActivityInMultiWindowMode,
    ) {
        if (
            !isInPipMode &&
            !isActivityInMultiWindowMode &&
            !usesInWindowFullscreen &&
            !isPlayerScreenLocked &&
            appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.LOCK_LANDSCAPE
        ) {
            val targetOrientation =
                com.android.purebilibili.feature.video.screen.resolveCurrentExactLandscapeOrientation(
                    hostActivity?.requestedOrientation
                ) ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            hostActivity?.applyPlayerRequestedOrientation(
                requestedOrientation = targetOrientation,
                displayContext = displayContext,
            )
        } else if (
            !isInPipMode &&
            !isActivityInMultiWindowMode &&
            !usesInWindowFullscreen &&
            !isPlayerScreenLocked &&
            appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.FOLLOW_SYSTEM
        ) {
            val targetOrientation = if (manualPortraitHoldActive && systemAutoRotateEnabled &&
                playerPresentation.isOrientationDriven
            ) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else if (userRequestedFullscreen) {
                com.android.purebilibili.feature.video.screen.resolveCurrentExactLandscapeOrientation(
                    hostActivity?.requestedOrientation
                ) ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            hostActivity?.applyPlayerRequestedOrientation(
                requestedOrientation = targetOrientation,
                displayContext = displayContext,
            )
        } else if (
            !isInPipMode &&
            !isActivityInMultiWindowMode &&
            !sensorAutoRotateEnabled &&
            !allowLandscapeSplitDetail &&
            !usesInWindowFullscreen &&
            !isPlayerScreenLocked
        ) {
            val targetOrientation = if (userRequestedFullscreen) {
                com.android.purebilibili.feature.video.screen.resolveCurrentExactLandscapeOrientation(
                    hostActivity?.requestedOrientation
                ) ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            hostActivity?.applyPlayerRequestedOrientation(
                requestedOrientation = targetOrientation,
                displayContext = displayContext,
            )
        } else if (
            !isInPipMode &&
            !isActivityInMultiWindowMode &&
            allowLandscapeSplitDetail &&
            !usesInWindowFullscreen &&
            !isPlayerScreenLocked &&
            !userRequestedFullscreen
        ) {
            hostActivity?.applyPlayerRequestedOrientation(
                requestedOrientation = if (sensorAutoRotateEnabled) {
                    ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                },
                displayContext = displayContext,
            )
        }
    }

    // 自动检测设备方向变化；统一复用共享旋转监听，播放器锁定时不再响应传感器。
    com.android.purebilibili.feature.video.screen.PhoneAutoRotateSensorEffect(
        appOrientationPolicy = appOrientationPolicy,
        activity = hostActivity,
        displayContext = displayContext,
        enabled = !isInPipMode && !isPlayerScreenLocked && !allowLandscapeSplitDetail && !usesInWindowFullscreen,
        autoRotateEnabled = sensorAutoRotateEnabled,
        systemAutoRotateEnabled = systemAutoRotateEnabled,
        isOrientationDrivenFullscreen = playerPresentation.isOrientationDriven,
        fullscreenMode = com.android.purebilibili.core.store.FullscreenMode.AUTO,
        isFullscreenMode = isFullscreen,
        manualFullscreenRequested = userRequestedFullscreen,
        manualPortraitHoldActive = manualPortraitHoldActive,
        isInMultiWindowMode = isActivityInMultiWindowMode,
        isInPictureInPictureMode = isInPipMode,
        landscapeHoldEnabled = landscapeHoldEnabled,
        rotationSensitivity = rotationSensitivity,
        onReleaseManualPortraitHold = { manualPortraitHoldActive = false },
        onClearManualFullscreenRequest = { userRequestedFullscreen = false },
    )

    LaunchedEffect(isLandscape) {
        if (!isLandscape && !allowLandscapeSplitDetail && !usesInWindowFullscreen) {
            userRequestedFullscreen = false
        }
    }

    // 拦截系统返回键（锁屏时提示先解锁，避免误退出全屏）
    LocalNavigationBackHandler(enabled = isFullscreen) {
        if (isPlayerScreenLocked) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_offline_unlock_first))
        } else {
            toggleOrientation()
        }
    }

    //  [修复] 离开番剧页时恢复系统栏：横屏沉浸路径（isFullscreen=true）此前没有
    //  onDispose，经小窗/深链等非返回手势路径离开会泄漏隐藏的系统栏。
    if (!view.isInEditMode) {
        DisposableEffect(Unit) {
            onDispose {
                val exitWindow = view.context.findActivity()?.window ?: return@onDispose
                val exitController = WindowCompat.getInsetsController(exitWindow, view)
                originalSystemBarIconAppearance?.let { (lightStatusBars, lightNavigationBars) ->
                    exitController.isAppearanceLightStatusBars = lightStatusBars
                    exitController.isAppearanceLightNavigationBars = lightNavigationBars
                }
                com.android.purebilibili.core.ui.showSystemBarsRespectingGlobalPolicy(
                    insetsController = exitController,
                    hideGlobalStatusBar = hideGlobalStatusBar,
                )
                setWindowStatusBarColor(exitWindow, Color.Transparent.toArgb())
                setWindowNavigationBarColor(exitWindow, Color.Transparent.toArgb())
            }
        }
    }

    val groupedBackgroundColor = AppSurfaceTokens.groupedListContainer()
    val isLightGroupedBackground = groupedBackgroundColor.luminance() > 0.5f
    val bangumiLargeScreenGeometry = remember(seasonId) { LargeScreenVideoTransitionGeometry() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned(bangumiLargeScreenGeometry::recordRoot)
            .basicPlayerKeyboardShortcuts(
                player = exoPlayer.takeIf { entryTransitionFinished && !isPlayerScreenLocked },
                isInPipMode = isInPipMode,
                isTextInputActive = showDanmakuSend || commentPanelVisible,
                onToggleFullscreen = { toggleOrientation() },
                onToggleDanmaku = toggleDanmaku,
            )
            .background(if (isFullscreen) Color.Black else groupedBackgroundColor)
    ) {
        //  获取清晰度数据
        val playbackEpisodes = remember(successState?.seasonDetail, successState?.currentEpisode?.id) {
            successState?.let { resolveBangumiPlaybackEpisodes(it.seasonDetail, it.currentEpisode.id) }.orEmpty()
        }
        val bangumiPages = remember(playbackEpisodes) {
            buildBangumiOverlayPages(playbackEpisodes)
        }
        val currentPageIndex = remember(successState) {
            resolveBangumiOverlayCurrentPageIndex(
                episodes = playbackEpisodes,
                currentEpisodeId = successState?.currentEpisode?.id ?: 0L
            )
        }

        @Composable
        fun playerContentView(
            isFullscreenMode: Boolean,
            statusBarBackdrop: InlineVideoStatusBarState? = null,
        ) {
            CompositionLocalProvider(
                LocalAmbientPresentation provides ambientPresentation,
                LocalAmbientController provides ambientController,
            ) {
                Box(modifier = Modifier.fillMaxSize().layout { measurable, constraints ->
                    val inset = if (commentPanelVisible) {
                        ((measuredCommentWidthPx.takeIf { it > 0 }?.toFloat() ?: commentWidthDp.dp.toPx()) *
                            (1f - landscapeCommentCloseProgress.floatValue)).toInt()
                            .coerceIn(0, constraints.maxWidth)
                    } else 0
                    val placeable = measurable.measure(constraints.offset(horizontal = -inset))
                    layout(placeable.width + inset, placeable.height) {
                        placeable.placeRelative(if (landscapeCommentOnLeft) inset else 0, 0)
                    }
                }) {
                    key(exoPlayer) {
                        if (entryTransitionFinished) {
                            BangumiPlayerView(
                            exoPlayer = exoPlayer,
                            danmakuManager = danmakuManager,
                            danmakuEnabled = danmakuEnabled,
                            onDanmakuToggle = toggleDanmaku,
                            seasonId = successState?.seasonDetail?.seasonId ?: 0L,
                            epId = successState?.currentEpisode?.id ?: 0L,
                            title = successState?.seasonDetail?.title.orEmpty(),
                            subtitle = listOf(
                                successState?.currentEpisode?.title.orEmpty(),
                                successState?.currentEpisode?.longTitle.orEmpty()
                            ).filter { it.isNotBlank() }.joinToString(" "),
                            bvid = successState?.currentEpisode?.bvid.orEmpty(),
                            aid = successState?.currentEpisode?.aid ?: 0L,
                            cid = successState?.currentEpisode?.cid ?: 0L,
                            videoshotData = successState?.videoshotData,
                            coverUrl = successState?.let { state ->
                                state.currentEpisode.cover.ifBlank { state.seasonDetail.cover }
                            }.orEmpty(),
                            waitingForManualStart = resolveBangumiWaitingForManualStart(
                                isLoadFailed = isPlaybackLoadFailed,
                                playWhenReady = observedPlayWhenReady,
                                currentPositionMs = exoPlayer.currentPosition,
                                autoPlayEnabled = autoPlayOnOpenEnabled,
                                hasManualStartPlaybackIntent = hasManualStartPlaybackIntent,
                                hasPlayedCurrentMedia = hasPlayedCurrentMedia,
                            ),
                            manualStartPending = manualStartPending,
                            mediaReady = currentMediaPrepared,
                            loadFailed = isPlaybackLoadFailed,
                            onManualStartPlay = playFromManualStartCover,
                            statusBarBackdrop = statusBarBackdrop,
                            currentVideoUrl = successState?.playUrl.orEmpty(),
                            currentAudioUrl = successState?.audioUrl.orEmpty(),
                            debugInfo = resolveBangumiPlaybackDebugInfo(playbackDebugSnapshot),
                            pages = bangumiPages,
                            currentPageIndex = currentPageIndex,
                            onPageSelect = { selectedPageIndex ->
                                val episode = resolveBangumiEpisodeForPageSelection(
                                    episodes = playbackEpisodes,
                                    selectedPageIndex = selectedPageIndex
                                )
                                if (episode != null) {
                                    viewModel.switchEpisode(episode)
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            features = playerFeatures,
                            isFullscreen = isFullscreenMode,
                            currentQuality = successState?.quality ?: 0,
                            acceptQuality = successState?.acceptQuality ?: emptyList(),
                            acceptDescription = successState?.acceptDescription ?: emptyList(),
                            isLoggedIn = successState?.isLoggedIn == true,
                            isVip = successState?.isVip == true,
                            onQualityChange = { viewModel.changeQuality(it) },
                            requestedAudioQuality = successState?.requestedAudioQuality ?: -1,
                            selectedAudioQuality = successState?.selectedAudioQuality ?: -1,
                            availableAudioQualities = successState?.availableAudioQualities.orEmpty(),
                            onAudioQualityChange = viewModel::changeAudioQuality,
                            onBack = if (isFullscreenMode) { { toggleOrientation() } } else onBack,
                            onToggleFullscreen = { toggleOrientation() },
                            onScreenLockChanged = { isPlayerScreenLocked = it },
                            sponsorSegment = sponsorSegment,
                            showSponsorSkipButton = showSponsorSkipButton,
                            onSponsorSkip = { viewModel.skipCurrentSponsorSegment() },
                            onSponsorDismiss = { viewModel.dismissSponsorSkipButton() },
                            //  倍速控制
                            currentSpeed = currentSpeed,
                            onSpeedChange = {
                                currentSpeed = it
                                viewModel.applyPlaybackSpeedFromUi(it)
                            },
                            //  弹幕设置
                            danmakuOpacity = danmakuOpacity,
                            danmakuFontScale = danmakuFontScale,
                            danmakuSpeed = danmakuSpeed,
                            danmakuDisplayArea = danmakuDisplayArea,
                            danmakuMergeDuplicates = danmakuMergeDuplicates,
                            danmakuDuplicateMergeWindowMs = danmakuDuplicateMergeWindowMs,
                            danmakuDuplicateMergeCountThreshold = danmakuDuplicateMergeCountThreshold,
                            onDanmakuOpacityChange = {
                                scope.launch {
                                    com.android.purebilibili.core.store.SettingsManager.setDanmakuOpacity(context, it, activeDanmakuScope)
                                }
                            },
                            onDanmakuFontScaleChange = {
                                scope.launch {
                                    com.android.purebilibili.core.store.SettingsManager.setDanmakuFontScale(context, it, activeDanmakuScope)
                                }
                            },
                            onDanmakuSpeedChange = {
                                scope.launch {
                                    com.android.purebilibili.core.store.SettingsManager.setDanmakuSpeed(context, it, activeDanmakuScope)
                                }
                            },
                            onDanmakuDisplayAreaChange = {
                                scope.launch {
                                    com.android.purebilibili.core.store.SettingsManager.setDanmakuArea(context, it, activeDanmakuScope)
                                }
                            },
                            onDanmakuMergeDuplicatesChange = {
                                scope.launch {
                                    com.android.purebilibili.core.store.SettingsManager.setDanmakuMergeDuplicates(context, it, activeDanmakuScope)
                                }
                            },
                            onDanmakuDuplicateMergeWindowMsChange = {
                                scope.launch {
                                    com.android.purebilibili.core.store.SettingsManager.setDanmakuDuplicateMergeWindowMs(context, it, activeDanmakuScope)
                                }
                            },
                            onDanmakuDuplicateMergeCountThresholdChange = {
                                scope.launch {
                                    com.android.purebilibili.core.store.SettingsManager.setDanmakuDuplicateMergeCountThreshold(context, it, activeDanmakuScope)
                                }
                            },
                            isLiked = successState?.isLiked ?: false,
                            likeStatusKnown = successState?.likeStatusKnown == true,
                            coinCount = successState?.coinCount ?: 0,
                            onToggleLike = { viewModel.toggleLike() },
                            onCoin = { viewModel.openCoinDialog() },
                            onReloadVideo = { viewModel.retry() },
                            onShowMessage = { message ->
                                AppStatusPillBus.showOrToast(context, message)
                            }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black)
                            )
                        }
                    }

                    if (successState != null && successState.playUrl.isNullOrBlank()) {
                        BangumiPlayNoticeOverlay(
                            title = listOf(
                                successState.currentEpisode.title,
                                successState.currentEpisode.longTitle
                            ).filter { it.isNotBlank() }.joinToString(" ").ifBlank {
                                successState.seasonDetail.title
                            },
                            message = successState.playbackErrorMessage ?: stringResource(R.string.w12_pgm_fetching_resources),
                            loading = successState.playbackErrorMessage == null,
                            reusePlayerCover = entryTransitionFinished && !isInPipMode &&
                                successState.playbackErrorMessage == null,
                            coverUrl = successState.currentEpisode.cover.ifBlank { successState.seasonDetail.cover },
                            isFullscreen = isFullscreenMode,
                            onBack = if (isFullscreenMode) { { toggleOrientation() } } else onBack,
                            onRetry = { viewModel.reloadCurrentEpisode() }
                        )
                    }
                }
            }
        }

        // 播放器折叠状态（对齐 PiliPlus 下滑收起播放器）
        val inlinePlayerCollapseState = rememberInlinePortraitPlayerCollapseState("bangumi:$seasonId:$currentEpisodeIdForDebug")
        val portraitPlayerCollapseMode by com.android.purebilibili.core.store.SettingsManager
            .getPortraitPlayerCollapseMode(context)
            .collectAsStateWithLifecycle(initialValue = null)
        val pauseOnPlayerCollapseEnabled by com.android.purebilibili.core.store.SettingsManager
            .getPauseOnPlayerCollapseEnabled(context)
            .collectAsStateWithLifecycle(initialValue = false)

        val useLargeScreenLayout = !isFullscreen && shouldUseLargeScreenVideoLayout(
            windowWidthDp = maxWidth.value,
            windowHeightDp = maxHeight.value,
            horizontalAdaptationEnabled = effectiveHorizontalAdaptation,
            isFoldableCoverWindow = displayContext.isFoldableCoverWindow,
        )
        // 番剧单栏始终使用 16:9 视口，片源比例不会增高播放器。
        val inlineCollapseEnabled = !isFullscreen && !useLargeScreenLayout && !appWindowAdaptiveInfo.shouldAvoidHinge &&
            (portraitPlayerCollapseMode ?: PortraitPlayerCollapseMode.OFF).allowsCollapse(
                isVerticalVideo = false,
                isPlaybackPaused = com.android.purebilibili.feature.video.screen.resolveIsPlaybackPausedForCollapse(
                    observedPlayWhenReady, collapsePlaybackState,
                ),
            )

        val density = LocalDensity.current
        val playerHeight = resolvePhoneInlineVideoViewportHeightDp(
            windowWidthDp = configuration.screenWidthDp.toFloat(),
            windowHeightDp = configuration.screenHeightDp.toFloat(),
            isFoldableCoverWindow = displayContext.isFoldableCoverWindow,
        ).dp
        val collapsedPlayerHeight = 56.dp
        val collapseRangePx = remember(playerHeight, density) {
            with(density) { (playerHeight - collapsedPlayerHeight).toPx().coerceAtLeast(0f) }
        }

        val collapseWidth = configuration.screenWidthDp * density.density
        val collapseHeight = configuration.screenHeightDp * density.density
        val expandedHeightPx = with(density) { playerHeight.toPx() }
        val singleColumn = !isFullscreen && !useLargeScreenLayout && !appWindowAdaptiveInfo.shouldAvoidHinge
        SideEffect {
            if (singleColumn && portraitPlayerCollapseMode != null) {
                inlinePlayerCollapseState.reconcileLayout(
                    inlineCollapseEnabled,
                    collapseRangePx,
                    collapseWidth,
                    collapseHeight,
                    expandedHeightPx,
                )
            }
        }

        val lastRenderedCollapseProgress = remember(inlinePlayerCollapseState) { FloatArray(1) }
        val collapseSettleAnimatable = remember(inlinePlayerCollapseState) { androidx.compose.animation.core.Animatable(0f) }
        var isAnimatingCollapseSettle by remember(inlinePlayerCollapseState) { mutableStateOf(false) }
        val predictiveBackFrozen = LocalVideoDetailPredictiveBackFrozen.current
        val rawCollapseProgressProvider: () -> Float = {
            if (!inlineCollapseEnabled || collapseRangePx <= 0f) {
                0f
            } else {
                (abs(inlinePlayerCollapseState.offsetPx) / collapseRangePx).coerceIn(0f, 1f)
            }
        }
        LaunchedEffect(
            inlinePlayerCollapseState, inlineCollapseEnabled,
            inlinePlayerCollapseState.restoreRequested,
            inlinePlayerCollapseState.layoutReconciled,
            collapseRangePx,
            predictiveBackFrozen,
        ) {
            if (predictiveBackFrozen) return@LaunchedEffect
            if (
                inlinePlayerCollapseState.restoreRequested ||
                    inlinePlayerCollapseState.layoutReconciled ||
                    !inlineCollapseEnabled
            ) {
                val target = rawCollapseProgressProvider()
                val start = lastRenderedCollapseProgress[0]
                if (abs(start - target) > 0.001f) {
                    collapseSettleAnimatable.snapTo(start)
                    isAnimatingCollapseSettle = true
                    try {
                        collapseSettleAnimatable.animateTo(
                            targetValue = target,
                            animationSpec = tween(durationMillis = 280, easing = AppMotionEasing.M1Standard),
                        )
                    } finally {
                        isAnimatingCollapseSettle = false
                    }
                } else {
                    collapseSettleAnimatable.snapTo(target)
                }
            }
        }
        val collapseProgressProvider: () -> Float = {
            val progress = if (predictiveBackFrozen) {
                lastRenderedCollapseProgress[0]
            } else if (isAnimatingCollapseSettle) {
                collapseSettleAnimatable.value
            } else {
                rawCollapseProgressProvider()
            }
            if (!predictiveBackFrozen) {
                lastRenderedCollapseProgress[0] = progress
            }
            progress
        }

        PlayerCollapsePlaybackEffect(
            state = inlinePlayerCollapseState,
            player = exoPlayer,
            enabled = pauseOnPlayerCollapseEnabled && inlineCollapseEnabled,
        )
        val isPlayerCollapsed by remember(inlinePlayerCollapseState, inlineCollapseEnabled, collapseRangePx) {
            derivedStateOf {
                inlineCollapseEnabled &&
                    !inlinePlayerCollapseState.restoreRequested &&
                    rawCollapseProgressProvider() >= 0.98f
            }
        }
        val showCollapsedPlayerBar by remember(inlinePlayerCollapseState, inlineCollapseEnabled, collapseRangePx) {
            derivedStateOf {
                isAnimatingCollapseSettle || rawCollapseProgressProvider() > 0f
            }
        }
        // Re-grabbing an animated restore continues from the visible height, not its zero target.
        val latestCollapseProgressProvider by rememberUpdatedState(collapseProgressProvider)
        val collapseScroll = remember(
            inlinePlayerCollapseState, inlineCollapseEnabled, isFullscreen, collapseRangePx,
            predictiveBackFrozen,
        ) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (predictiveBackFrozen) return Offset.Zero
                    val scrollUpdate = reduceVideoDetailPreScroll(
                        currentOffsetPx = if (inlinePlayerCollapseState.restoreRequested) {
                            -latestCollapseProgressProvider() * collapseRangePx
                        } else inlinePlayerCollapseState.offsetPx,
                        deltaPx = available.y,
                        minOffsetPx = -collapseRangePx,
                        inlinePortraitScrollEnabled = inlineCollapseEnabled,
                        isPortraitFullscreen = isFullscreen
                    )
                    return Offset(0f, inlinePlayerCollapseState.consumeScroll(scrollUpdate))
                }

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (predictiveBackFrozen) return Offset.Zero
                    val scrollUpdate = reduceVideoDetailPostScroll(
                        currentOffsetPx = if (inlinePlayerCollapseState.restoreRequested) {
                            -latestCollapseProgressProvider() * collapseRangePx
                        } else inlinePlayerCollapseState.offsetPx,
                        deltaPx = available.y,
                        minOffsetPx = -collapseRangePx,
                        inlinePortraitScrollEnabled = inlineCollapseEnabled,
                        isPortraitFullscreen = isFullscreen
                    )
                    return Offset(0f, inlinePlayerCollapseState.consumeScroll(scrollUpdate))
                }
            }
        }

        val nestedScrollConnection = com.android.purebilibili.feature.video.screen.rememberPlayerCollapseFlingConnection(
            collapseScroll,
            inlinePlayerCollapseState,
            collapseRangePx,
            inlineCollapseEnabled && !predictiveBackFrozen,
        )

        val useLargeScreenSupportingContent = useLargeScreenLayout && !appWindowAdaptiveInfo.shouldAvoidHinge
        val supportingContent: @Composable (BangumiPlayerContentMode) -> Unit = { contentMode ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppSurfaceTokens.groupedListContainer())
            ) {
                when (val state = uiState) {
                    is BangumiPlayerState.Loading -> {
                        com.android.purebilibili.feature.bangumi.ui.player.BangumiPlayerSkeleton(
                            contentMode = contentMode,
                            isCourse = isCourse,
                            isLargeScreenLayout = useLargeScreenSupportingContent,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    is BangumiPlayerState.Error -> {
                        BangumiErrorContent(
                            message = state.message,
                            isVipRequired = state.isVipRequired,
                            isLoginRequired = state.isLoginRequired,
                            canRetry = state.canRetry,
                            onRetry = { viewModel.retry() },
                            onLogin = onNavigateToLogin
                        )
                    }

                    is BangumiPlayerState.Success -> {
                        val epBvid = state.currentEpisode.bvid.ifBlank { "ep${state.currentEpisode.id}" }
                        val epCid = state.currentEpisode.cid
                        val currentEpisodeDownloadProgress by remember(epBvid, epCid) {
                            DownloadManager.tasks
                                .map { epTasks ->
                                    val task = epTasks.values.firstOrNull { item ->
                                        !item.isAudioOnly &&
                                            !item.isFailed &&
                                            item.bvid == epBvid &&
                                            item.cid == epCid
                                    }
                                    when {
                                        task == null -> -1f
                                        task.isComplete -> 1f
                                        else -> ((task.progress.coerceIn(0f, 0.99f) * 100f).toInt() / 100f)
                                    }
                                }
                                .distinctUntilChanged()
                        }.collectAsStateWithLifecycle(initialValue = -1f)
                        BangumiPlayerContent(
                            detail = state.seasonDetail,
                            currentEpisode = state.currentEpisode,
                            commentViewModel = commentViewModel,
                            contentMode = contentMode,
                            isLargeScreenLayout = useLargeScreenSupportingContent,
                            isVideoPlaying = playbackDebugSnapshot.isPlaying,
                            handleCommentFeedback = !commentPanelVisible,
                            onEpisodeClick = { viewModel.switchEpisode(it) },
                            onFollowStatusSelect = { viewModel.updateFollowStatus(it) },
                            onUserClick = onUserClick,
                            onCommentUrlClick = onOpenBilibiliLink,
                            onDownloadClick = { showCourseDownloadMenu = true },
                            currentEpisodeDownloadProgress = currentEpisodeDownloadProgress,
                            isLiked = state.isLiked,
                            likeStatusKnown = state.likeStatusKnown,
                            coinCount = state.coinCount,
                            onToggleLike = viewModel::toggleLike,
                            onCoin = viewModel::openCoinDialog,
                            isFavorited = state.isFavorited,
                            onFavorite = viewModel::openFavoriteFolders,
                            inWatchLater = state.inWatchLater,
                            watchLaterBusy = state.watchLaterBusy,
                            onWatchLater = viewModel::toggleWatchLater,
                            onSeasonClick = onSeasonClick,
                            tripleInProgress = state.tripleInProgress,
                            onTriple = viewModel::tripleEpisode,
                            onTimestampClick = ::seekFromComment,
                            currentVideoPositionMsProvider = { exoPlayer.currentPosition.coerceAtLeast(0L) },
                            danmakuEnabled = danmakuEnabled,
                            showDanmakuActions = contentMode == BangumiPlayerContentMode.Tabs,
                            onDanmakuSendClick = onDanmakuInputClick,
                            onDanmakuToggle = toggleDanmaku,
                            onShareClick = {
                                val episode = state.currentEpisode
                                val isCourse = state.seasonDetail.seasonType == 10
                                if (isCourse) {
                                    val shareUrl = "https://www.bilibili.com/cheese/play/ep${episode.id}"
                                    val shareText = listOf(state.seasonDetail.title, episode.title, shareUrl)
                                        .filter { it.isNotBlank() }.joinToString("\n")
                                    runCatching {
                                        context.startActivity(
                                            android.content.Intent.createChooser(
                                                android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                                                },
                                                context.getString(R.string.w12_pgm_share_course)
                                            )
                                        )
                                    }.onFailure {
                                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_pgm_share_sheet_unavailable))
                                    }
                                } else if (episode.id > 0L) {
                                    pendingEpisodeShare = com.android.purebilibili.feature.share.buildBangumiContentSharePayload(
                                        epId = episode.id,
                                        title = resolveBangumiOverlayShareTitle(state.seasonDetail.title, episode.title),
                                        cover = episode.cover.ifBlank { state.seasonDetail.cover },
                                        seasonType = state.seasonDetail.seasonType,
                                        positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                                        aid = episode.aid,
                                    )
                                } else {
                                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_pgm_ep_share_unavailable))
                                }
                            }
                        )
                    }
                }
            }
        }

        // 非全屏有简介等二级内容，半开时分 pane；全屏没有二级内容，仅物理遮挡铰链才分 pane，
        // 软折痕跨整窗避免下半屏留黑。
        val bangumiSplitPanes = appWindowAdaptiveInfo.shouldAvoidHinge &&
            (!isFullscreen || appWindowAdaptiveInfo.foldingFeature.layoutHinges().any { it.isOccluding })
        val bangumiInWindowFullscreenMotion = rememberLargeScreenInWindowFullscreenMotionState(
            enabled = com.android.purebilibili.feature.video.screen.shouldEnableLargeScreenInWindowFullscreenHost(
                useLargeScreenLayout = useLargeScreenLayout,
                isOrientationDrivenFullscreen = playerPresentation.isOrientationDriven,
                isTabletopPosture = appWindowAdaptiveInfo.posture == com.android.purebilibili.core.util.AppFoldPosture.Tabletop,
                isInPipMode = isInPipMode,
                isHingeSplitPane = bangumiSplitPanes,
            ),
            isFullscreenMode = isFullscreen,
            reducedMotion = com.android.purebilibili.core.ui.LocalSystemReduceMotion.current,
            geometry = bangumiLargeScreenGeometry,
        )
        // 沉浸式状态栏控制：大屏分栏顶栏为页面底色，按背景明暗切换状态栏图标颜色；竖屏/折痕顶部为黑底或模糊图，保持浅色图标。
        if (!view.isInEditMode) {
            val systemBarsVisibilityPolicy = resolveVideoDetailSystemBarsVisibilityPolicy(
                isFullscreenMode = playerPresentation.isFullscreen,
                hideVideoPageStatusBar = false,
                isInPipMode = isInPipMode,
                isScreenActive = true,
                hideGlobalStatusBar = hideGlobalStatusBar,
            )
            val systemBarsSpec = resolveVideoDetailSystemBarsApplySpec(
                visibilityPolicy = systemBarsVisibilityPolicy,
                useTabletLayout = !isFullscreen && !bangumiSplitPanes && (useLargeScreenLayout || isPlayerCollapsed),
                isLightBackground = isLightGroupedBackground,
                backgroundColor = Color.Transparent.toArgb(),
                transparentColor = Color.Transparent.toArgb(),
                blackColor = Color.Black.toArgb(),
                transientBarsBehavior = if (isFullscreen) {
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                } else {
                    WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                },
            )
            SideEffect {
                val window = (view.context.findActivity())?.window ?: return@SideEffect
                val insetsController = WindowCompat.getInsetsController(window, view)
                applyVideoDetailSystemBarsSpec(window, insetsController, systemBarsSpec)
            }
        }
        val largeScreenInsets = if (useLargeScreenLayout && !bangumiSplitPanes) {
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
        } else {
            Modifier
        }
        val statusBarCollapseProgress = remember {
            derivedStateOf { latestCollapseProgressProvider() }
        }
        val statusBarBackdrop = rememberInlineVideoStatusBarState(
            enabled = immersiveStatusBarBackdropEnabled && !isFullscreen && !isInPipMode &&
                (bangumiSplitPanes || !useLargeScreenLayout) && portraitPlayerTopPadding > 0.dp,
            height = portraitPlayerTopPadding,
            bvid = "ep:$currentEpisodeIdForDebug",
            cid = currentCidForDebug,
            player = exoPlayer,
            collapseProgress = statusBarCollapseProgress,
        )
        // 全屏、半折、大屏与竖屏共用同一个 movableContentOf 播放器槽位，彻底避免进出全屏重建 PlayerView/Surface/弹幕；
        // 非折痕路径下全屏改为盖在常驻详情正文树之上，挂起底层测量/绘制/图片与动画工作，消除退出横屏整树重建掉帧。
        val latestPlayerContentView = rememberUpdatedState<@Composable (Boolean, InlineVideoStatusBarState?) -> Unit> { fs, backdrop ->
            playerContentView(fs, backdrop)
        }
        val sharedBangumiPlayer = remember {
            movableContentOf<Boolean, InlineVideoStatusBarState?> { fs, backdrop ->
                latestPlayerContentView.value(fs, backdrop)
            }
        }
        val latestBangumiFullscreen = rememberUpdatedState(isFullscreen)
        val latestStatusBarBackdrop = rememberUpdatedState(statusBarBackdrop)
        val inlineGuardedBangumiPlayer: @Composable () -> Unit = remember(sharedBangumiPlayer) {
            {
                if (!latestBangumiFullscreen.value) {
                    val backdrop = latestStatusBarBackdrop.value
                    sharedBangumiPlayer(false, backdrop.takeIf { it.enabled })
                }
            }
        }
        var retainedBangumiLargeScreenLayout by remember(seasonId) { mutableStateOf(useLargeScreenLayout) }
        if (!isFullscreen) {
            retainedBangumiLargeScreenLayout = useLargeScreenLayout
        }
        val suspendBangumiInlineTree = bangumiInWindowFullscreenMotion
            .shouldSuspendInlineTree(fullscreenHostMounted = isFullscreen)
        SideEffect {
            bangumiLargeScreenGeometry.freezeBoundsUpdates = isFullscreen
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .videoDetailTransitionSurface(Color.Black) {
                    bangumiInWindowFullscreenMotion.exitBackdropAlpha()
                }
                .then(largeScreenInsets),
        ) {
            if (bangumiSplitPanes) {
                com.android.purebilibili.feature.video.ui.overlay.PlayerHingePaneLayout(
                    modifier = Modifier.fillMaxSize(),
                    primaryContent = {
                        Box(
                            Modifier.fillMaxSize()
                                .background(Color.Black)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(top = if (isFullscreen) 0.dp else portraitPlayerTopPadding)
                                    // 外层已避让状态栏，所有材质都消费实际占位，防止子顶栏重复下移。
                                    // 这是共用 inset 修复，不改变玻璃与原生组件各自的尺寸、间距和字阶。
                                    .then(
                                        if (!isFullscreen) {
                                            Modifier.consumeWindowInsets(PaddingValues(top = portraitPlayerTopPadding))
                                        } else Modifier
                                    )
                            ) {
                                sharedBangumiPlayer(
                                    isFullscreen,
                                    if (isFullscreen) null else statusBarBackdrop.takeIf { it.enabled },
                                )
                            }
                            if (!isFullscreen) {
                                InlineVideoStatusBarBackdrop(
                                    state = statusBarBackdrop,
                                    residentCover = statusBarBackdrop.coverImage,
                                    openingCover = null,
                                    darkStatusBarIcons = null,
                                )
                            }
                        }
                    },
                    secondaryContent = if (isFullscreen) null else { { supportingContent(BangumiPlayerContentMode.Tabs) } },
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    // 底层：常驻非全屏正文树，全屏铺满后跳过测量、布局、绘制、语义与后台视觉工作。
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed provides
                            (com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current && !isFullscreen),
                        com.android.purebilibili.core.ui.LocalVisualWorkAllowed provides
                            (com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current && !isFullscreen),
                        com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed provides
                            (com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current && !isFullscreen),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (suspendBangumiInlineTree) {
                                        // 保持父级固定约束尺寸，避免 layout(0, 0) 被 fillMaxSize 的
                                        // apparentToRealOffset 居中推到 (+W/2, +H/2) 污染内联几何。
                                        Modifier
                                            .layout { _, constraints ->
                                                layout(constraints.minWidth, constraints.minHeight) {}
                                            }
                                            .clearAndSetSemantics { }
                                    } else if (isFullscreen) {
                                        Modifier.clearAndSetSemantics { }
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            if (retainedBangumiLargeScreenLayout) {
                                // 与视频详情共用窗口几何；玻璃与 MD3/Miuix 原生路径仅改变各自材质。
                                BangumiLargeScreenLayout(
                                    windowWidthDp = this@BoxWithConstraints.maxWidth.value,
                                    windowHeightDp = this@BoxWithConstraints.maxHeight.value,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .videoDetailTransitionSurface(Color.Black) {
                                            bangumiInWindowFullscreenMotion.exitBackdropAlpha()
                                        },
                                    playerSlotModifier = Modifier
                                        .onGloballyPositioned(bangumiLargeScreenGeometry::recordPlayer)
                                        .largeScreenFullscreenExitLayer(
                                            state = bangumiInWindowFullscreenMotion,
                                            inlineBoundsProvider = { bangumiLargeScreenGeometry.playerBoundsInRoot },
                                            windowSizeProvider = { bangumiLargeScreenGeometry.rootSize },
                                        ),
                                    transitionChromeAlphaProvider = { bangumiInWindowFullscreenMotion.exitChromeAlpha() },
                                    playerContent = inlineGuardedBangumiPlayer,
                                    supportingContent = supportingContent,
                                )
                            } else {
                                // 竖屏：播放器 + 内容 (支持下滑收起播放器 & 自由跟手返回)
                                val bangumiFreeDragRegion = com.android.purebilibili.navigation3.LocalVideoFreeDragRegionState.current
                                val bangumiFreeDragNestedScrollObserver = remember(bangumiFreeDragRegion) {
                                    bangumiFreeDragRegion?.let {
                                        com.android.purebilibili.navigation3.createVideoFreeDragNestedScrollObserver(it)
                                    }
                                }
                                var bangumiPlayerBottomPx by remember { mutableIntStateOf(0) }
                                val playerExpandedForFreeDrag by remember {
                                    derivedStateOf { collapseProgressProvider() <= 0.01f }
                                }
                                val bangumiFreeDragAllowed = bangumiFreeDragRegion != null &&
                                    !isFullscreen &&
                                    !isInPipMode &&
                                    !commentPanelVisible &&
                                    !showDanmakuSend
                                SideEffect {
                                    bangumiFreeDragRegion?.let { region ->
                                        region.enabled = bangumiFreeDragAllowed
                                        region.playerBottomPx = bangumiPlayerBottomPx
                                        region.allowHorizontalSwipe = bangumiFreeDragAllowed
                                        region.allowPullDown = bangumiFreeDragAllowed && playerExpandedForFreeDrag
                                        region.allowBottomSwipeUp = bangumiFreeDragAllowed
                                    }
                                }
                                DisposableEffect(bangumiFreeDragRegion) {
                                    onDispose { bangumiFreeDragRegion?.clear() }
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (bangumiFreeDragNestedScrollObserver != null) {
                                                Modifier.nestedScroll(bangumiFreeDragNestedScrollObserver)
                                            } else Modifier
                                        )
                                        .nestedScroll(nestedScrollConnection)
                                ) {
                                    // 状态栏区域：展开时跟随视频沉浸模糊，下滑折叠时在 draw 阶段平滑过渡到折叠顶栏底色并停用模糊，避免顶部残留模糊带
                                    val collapsedBarSurface = MaterialTheme.colorScheme.surface
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(portraitPlayerTopPadding)
                                            .background(Color.Black)
                                    ) {
                                        InlineVideoStatusBarBackdrop(
                                            state = statusBarBackdrop,
                                            residentCover = statusBarBackdrop.coverImage,
                                            openingCover = null,
                                            darkStatusBarIcons = null,
                                        )
                                        Spacer(
                                            modifier = Modifier
                                                .matchParentSize()
                                                .drawBehind {
                                                    val ratio = collapseProgressProvider().coerceIn(0f, 1f)
                                                    if (ratio > 0f) {
                                                        drawRect(
                                                            color = Color.Black,
                                                            alpha = (ratio * 0.85f).coerceIn(0f, 1f),
                                                        )
                                                    }
                                                    val surfaceAlpha = ((ratio - 0.2f) / 0.8f).coerceIn(0f, 1f)
                                                    if (surfaceAlpha > 0f) {
                                                        drawRect(
                                                            color = collapsedBarSurface,
                                                            alpha = surfaceAlpha,
                                                        )
                                                    }
                                                }
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { coordinates ->
                                                bangumiPlayerBottomPx = (coordinates.positionInRoot().y + coordinates.size.height).roundToInt()
                                            }
                                            .layout { measurable, constraints ->
                                                val heightPx = lerp(
                                                    playerHeight,
                                                    collapsedPlayerHeight,
                                                    collapseProgressProvider(),
                                                ).roundToPx().coerceAtLeast(0)
                                                val placeable = measurable.measure(
                                                    constraints.copy(minHeight = heightPx, maxHeight = heightPx)
                                                )
                                                layout(placeable.width, heightPx) {
                                                    placeable.placeRelative(0, 0)
                                                }
                                            }
                                            .background(Color.Black)
                                            // 上方状态栏背景已占位；所有材质共用这次消费，原生组件参数保持不变。
                                            .consumeWindowInsets(PaddingValues(top = portraitPlayerTopPadding))
                                    ) {
                                        inlineGuardedBangumiPlayer()

                                        if (showCollapsedPlayerBar) {
                                            BangumiCollapsedPlayerBar(
                                                scrollRatio = 0f,
                                                scrollRatioProvider = collapseProgressProvider,
                                                topInset = 0.dp,
                                                isPlaying = collapsedPlayerAction == CollapsedPlayerAction.Pause,
                                                isCompleted = collapsedPlayerAction == CollapsedPlayerAction.Replay,
                                                hasPlayed = collapsedPlayerAction != CollapsedPlayerAction.Start,
                                                onBack = onBack,
                                                onPlayClick = {
                                                    inlinePlayerCollapseState.restore()
                                                    exoPlayer?.let(::togglePlayerPlaybackFromUserAction)
                                                },
                                                modifier = Modifier.matchParentSize()
                                            )
                                        }
                                    }

                                    // 内容区域
                                    supportingContent(BangumiPlayerContentMode.Tabs)
                                }
                            }
                        }
                    }

                    // 顶层：全屏播放宿主，与内联复用同一个 sharedBangumiPlayer（零 Surface 重建）。
                    if (isFullscreen) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .largeScreenFullscreenEnterLayer(
                                    state = bangumiInWindowFullscreenMotion,
                                    inlineBoundsProvider = { bangumiLargeScreenGeometry.playerBoundsInRoot },
                                ),
                        ) {
                            sharedBangumiPlayer(true, null)
                        }
                    }
                }
            }
        }
    }

    if (commentPanelVisible) {
        com.android.purebilibili.core.ui.adaptive.AppHingeSafeSidePanel(
            isStart = landscapeCommentOnLeft, modifier = Modifier.fillMaxSize(),
        ) {
            LandscapeSidePanel(
                visible = true,
                edge = if (landscapeCommentOnLeft) LandscapeSidePanelEdge.Start else LandscapeSidePanelEdge.End,
                width = commentWidthDp.dp.coerceAtMost(maxWidth),
                onDismiss = { landscapeCommentVisible = false; commentViewModel.closeSubReply() },
                closeProgress = landscapeCommentCloseProgress,
                modifier = Modifier.align(if (landscapeCommentOnLeft) Alignment.CenterStart else Alignment.CenterEnd)
                    .fillMaxHeight()
                    .onSizeChanged { measuredCommentWidthPx = it.width },
            ) { dismiss ->
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        AppText(stringResource(R.string.w12_comments), modifier = Modifier.weight(1f).padding(start = 12.dp))
                        com.android.purebilibili.core.ui.components.AppTextButton(onClick = {
                            landscapeCommentOnLeft = !landscapeCommentOnLeft
                        }) { AppText(stringResource(if (landscapeCommentOnLeft) R.string.w12_pgm_move_to_right else R.string.w12_pgm_move_to_left)) }
                        com.android.purebilibili.core.ui.components.AppTextButton(onClick = dismiss) { AppText(stringResource(R.string.w12_close)) }
                    }
                    successState?.let { state ->
                        BangumiPlayerContent(
                            detail = state.seasonDetail, currentEpisode = state.currentEpisode,
                            commentViewModel = commentViewModel, contentMode = BangumiPlayerContentMode.CommentOverlay,
                            isVideoPlaying = playbackDebugSnapshot.isPlaying,
                            onEpisodeClick = viewModel::switchEpisode, onFollowStatusSelect = viewModel::updateFollowStatus,
                            onUserClick = onUserClick, onCommentUrlClick = onOpenBilibiliLink,
                            onTimestampClick = ::seekFromComment,
                            currentVideoPositionMsProvider = { exoPlayer.currentPosition.coerceAtLeast(0L) },
                        )
                    }
                }
            }
        }
    }
    DanmakuSendDialog(
        visible = showDanmakuSend && !isInPipMode,
        onDismiss = { if (!sendingDanmaku) showDanmakuSend = false },
        isSending = sendingDanmaku,
        attentionCommandAvailable = false,
        vipColorAvailable = successState?.isVip == true,
        onSend = { message, color, mode, fontSize, attentionCommand ->
            if (!sendingDanmaku) {
                if (attentionCommand) {
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_pgm_no_follow_cmd_dm))
                } else {
                    sendingDanmaku = true
                    danmakuSendJob = scope.launch {
                        try {
                            val result = viewModel.sendEpisodeDanmaku(message, color, mode, fontSize)
                            kotlinx.coroutines.currentCoroutineContext().ensureActive()
                            result.onSuccess {
                                    showDanmakuSend = false
                                    val gradual = color == com.android.purebilibili.feature.video.ui.components.DANMAKU_SEND_VIP_GRADUAL_COLOR
                                    danmakuManager.addLocalDanmaku(message, if (gradual) 16777215 else color, mode, fontSize, gradual)
                                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_dm_send_success))
                                }.onFailure {
                                    AppStatusPillBus.showOrToast(context, it.toUserFriendlyMessage(context.getString(R.string.w12_live_dm_send_failed)))
                                }
                        } finally { sendingDanmaku = false }
                    }
                }
            }
        },
    )

    if (!isInPipMode) pendingEpisodeShare?.let { payload ->
        com.android.purebilibili.feature.share.ContentShareSheet(payload, onDismiss = { pendingEpisodeShare = null })
    }
    favoriteFolders?.let { folders ->
        if (!isInPipMode) {
            com.android.purebilibili.feature.video.ui.components.FavoriteFolderSheet(
                folders = folders.folders,
                isLoading = folders.loading,
                selectedFolderIds = folders.selected,
                isSaving = folders.saving,
                onFolderToggle = viewModel::toggleFavoriteFolder,
                onSaveClick = viewModel::saveFavoriteFolders,
                onDismissRequest = viewModel::dismissFavoriteFolders,
                onCreateFolder = viewModel::createFavoriteFolder,
            )
        }
    }
    completionKeepsakePrompt?.let { keepsakePrompt ->
        com.android.purebilibili.feature.personal.CompletionKeepsakeSheet(
            prompt = keepsakePrompt,
            onSave = viewModel::saveCompletionKeepsake,
            onDismiss = viewModel::dismissCompletionKeepsake,
        )
    }
    CoinDialog(
        visible = coinDialogVisible,
        contentKey = successState?.currentEpisode,
        currentCoinCount = successState?.coinCount ?: 0,
        userBalance = userCoinBalance,
        onDismiss = { viewModel.closeCoinDialog() },
        onConfirm = { count, alsoLike ->
            viewModel.doCoin(count, alsoLike)
        }
    )

    if (showCourseDownloadMenu && successState != null) {
        val isCourseContent = successState.seasonDetail.seasonType == 10
        val episodes = remember(successState.seasonDetail) {
            bangumiAllEpisodes(successState.seasonDetail)
        }
        CourseDownloadSheet(
            isCourseContent = isCourseContent,
            episodeCount = episodes.size,
            onDismiss = { showCourseDownloadMenu = false },
            onCurrent = { showCourseQualityDialog = true },
            onBatch = { showCourseBatchDialog = true },
        )
    }

    if (showCourseQualityDialog && successState != null) {
        val qualityOptions = remember(successState.acceptQuality, successState.acceptDescription) {
            successState.acceptQuality
                .zip(successState.acceptDescription)
                .distinctBy { it.first }
                .sortedByDescending { it.first }
                .ifEmpty { listOf(successState.quality to "${successState.quality}P") }
        }
        DownloadQualityDialog(
            title = successState.currentEpisode.title.ifBlank { successState.seasonDetail.title },
            qualityOptions = qualityOptions,
            currentQuality = successState.quality,
            vipQualityIds = emptySet(),
            onQualitySelected = { quality, options ->
                viewModel.downloadEpisodeWithQuality(quality, options)
                showCourseQualityDialog = false
            },
            onDismiss = { showCourseQualityDialog = false },
        )
    }

    if (showCourseBatchDialog && successState != null) {
        val detail = successState.seasonDetail
        val episodes = remember(detail) {
            bangumiAllEpisodes(detail)
        }
        val candidates = remember(detail, episodes, successState.currentEpisode.id) {
            buildBangumiBatchDownloadCandidates(
                detail = detail,
                episodes = episodes,
                isCourse = detail.seasonType == 10,
                selectedEpisodeId = successState.currentEpisode.id,
            )
        }
        val qualityOptions = remember(successState.acceptQuality, successState.acceptDescription) {
            successState.acceptQuality
                .zip(successState.acceptDescription)
                .distinctBy { it.first }
                .sortedByDescending { it.first }
                .ifEmpty { listOf(successState.quality to "${successState.quality}P") }
        }
        val downloadTasks by DownloadManager.tasks.collectAsStateWithLifecycle()
        val downloadedIds = remember(downloadTasks) {
            downloadTasks.values
                .filter { !it.isFailed && !it.isAudioOnly }
                .map { "${it.bvid}#${it.cid}" }
                .toSet()
        }
        val audioDownloadedIds = remember(downloadTasks) {
            downloadTasks.values
                .filter { !it.isFailed && it.isAudioOnly }
                .map { "${it.bvid}#${it.cid}" }
                .toSet()
        }
        BatchDownloadDialog(
            title = detail.title,
            candidates = candidates,
            qualityOptions = qualityOptions,
            currentQuality = successState.quality,
            downloadedIds = downloadedIds,
            audioDownloadedIds = audioDownloadedIds,
            onConfirm = { quality, options, selected ->
                viewModel.downloadEpisodesBatch(quality, options, selected)
                showCourseBatchDialog = false
            },
            onDismiss = { showCourseBatchDialog = false },
        )
    }
}

private class BangumiPlayerSlot {
    var player by mutableStateOf<ExoPlayer?>(null)

    fun release() {
        player?.release()
        player = null
    }
}

@Composable
private fun rememberBangumiEntryPlayer(context: Context): BangumiPlayerSlot {
    val applicationContext = context.applicationContext
    val slot = remember(applicationContext) { BangumiPlayerSlot() }
    LaunchedEffect(slot, applicationContext) {
        var created: ExoPlayer? = null
        try {
            withContext(Dispatchers.Default) {
                created = buildBangumiPlayer(applicationContext)
            }
            val player = created?.applyBangumiPlayerDefaults(applicationContext)
                ?: return@LaunchedEffect
            if (!currentCoroutineContext().isActive) return@LaunchedEffect
            slot.player = player
            created = null
        } finally {
            created?.let { orphan ->
                withContext(NonCancellable + Dispatchers.Main.immediate) { orphan.release() }
            }
        }
    }
    DisposableEffect(slot) {
        onDispose { slot.release() }
    }
    return slot
}

@Composable
private fun BangumiPlayerEntryLoading() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    )
}

/**
 * 辅助函数：从 Context 获取 Activity
 */
private fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

@Composable
private fun BangumiPlayNoticeOverlay(
    title: String,
    message: String,
    coverUrl: String,
    isFullscreen: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    loading: Boolean = false,
    reusePlayerCover: Boolean = false,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (reusePlayerCover) Color.Black.copy(alpha = 0.3f) else Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (!reusePlayerCover && coverUrl.isNotBlank()) {
            val noticeContext = LocalContext.current
            val noticeCoverRequest = remember(noticeContext, coverUrl) {
                coil3.request.ImageRequest.Builder(noticeContext)
                    .data(FormatUtils.resolveVideoCoverUrl(coverUrl, useLowQuality = false))
                    .suppressGlobalImagePlaceholder()
                    .crossfade(false)
                    .build()
            }
            PageAwareAsyncImage(
                colorFilter = rememberContentImageDimFilter(),
                model = noticeCoverRequest,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = if (loading) 0.7f else 0.25f
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            if (title.isNotBlank()) {
                AppText(
                    text = title,
                    style = if (isFullscreen) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            AppText(
                text = message,
                style = if (isFullscreen) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            if (loading) {
                AdaptiveLoadingIndicator()
            } else {
                AppButton(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppContentColors.accent(),
                        contentColor = AppContentColors.onAccent()
                    )
                ) {
                    AppText(stringResource(R.string.w12_retry), style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // 加载和失败提示盖住控制层时，竖屏仍保留返回入口。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .padding(16.dp)
        ) {
            AppIconButton(onClick = onBack, modifier = Modifier.appElasticPress()) {
                AppIcon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.w12_back),
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun BangumiAutoFullscreenEffect(
    player: androidx.media3.common.Player,
    currentEpisodeId: Long,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    isAudioOnly: Boolean,
    hasAutoEnteredFullscreenState: MutableState<Boolean>,
    playbackEnds: SharedFlow<PlaybackEndResult<Long>>,
    onToggleFullscreen: () -> Unit,
) {
    val context = LocalContext.current
    val autoEnterFullscreenEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getAutoEnterFullscreen(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val autoExitFullscreenMode by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getAutoExitFullscreenMode(context)
    }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.AutoExitFullscreenMode.OFF)
    PlayerAutoFullscreenEffect(
        player = player,
        identity = currentEpisodeId,
        playbackEnds = playbackEnds,
        enabled = !isInPipMode && !isAudioOnly,
        isFullscreen = isFullscreen,
        autoEnter = autoEnterFullscreenEnabled,
        exitMode = autoExitFullscreenMode,
        entered = hasAutoEnteredFullscreenState,
        onToggleFullscreen = onToggleFullscreen,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseDownloadSheet(
    isCourseContent: Boolean,
    episodeCount: Int,
    onDismiss: () -> Unit,
    onCurrent: () -> Unit,
    onBatch: () -> Unit,
) {
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        useWindowPredictiveBack = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp),
        ) {
            AppText(
                text = stringResource(R.string.w12_pgm_cache_options),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onCurrent()
                    }
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(
                    imageVector = rememberAppDownloadIcon(),
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    AppText(
                        text = stringResource(R.string.w12_pgm_cache_current_ep),
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = if (isCourseContent) {
                            stringResource(R.string.w12_pgm_cache_course_desc)
                        } else {
                            stringResource(R.string.w12_pgm_cache_ep_desc)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
            if (episodeCount > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onBatch()
                        }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(
                        imageVector = rememberAppCollectionIcon(),
                        contentDescription = null,
                        tint = AppContentColors.accent(),
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        AppText(
                            text = stringResource(if (isCourseContent) R.string.w12_pgm_batch_cache_course else R.string.w12_pgm_batch_cache_ep),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AppContentColors.primaryText(),
                        )
                        AppText(
                            text = if (isCourseContent) {
                                stringResource(R.string.w12_pgm_batch_cache_course_desc_fmt, episodeCount)
                            } else {
                                stringResource(R.string.w12_pgm_batch_cache_ep_desc_fmt, episodeCount)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
            }
        }
    }
}
