// 文件路径: feature/bangumi/ui/player/BangumiPlayerComponents.kt
package com.android.purebilibili.feature.bangumi.ui.player

import com.android.purebilibili.feature.video.playback.next.playbackStep

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.plugin.BuiltinPluginIds

import com.android.purebilibili.core.ui.AppSurfaceTokens

import com.android.purebilibili.core.ui.MediaContrastPalette

import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.feature.video.ui.components.cancelPlayerViewViewportRefresh
import com.android.purebilibili.feature.video.ui.components.schedulePlayerViewViewportRefresh
import com.android.purebilibili.feature.video.ui.overlay.NextWatchOverlay
import com.android.purebilibili.feature.video.usecase.playPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.suppressGlobalImagePlaceholder
import coil3.request.crossfade
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.feature.bangumi.shouldShowBangumiPlayerControls
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.drawBehind
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import android.app.Activity
import android.os.SystemClock
import com.android.purebilibili.core.player.SeekTickHapticPolicy
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import android.content.Context
import android.media.AudioManager
import android.view.Surface
import android.view.TextureView
import android.view.View
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
// 🌈 Material Icons Extended - 亮度图标
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.outlined.Check
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import coil3.BitmapImage
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.ContentScale
import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.motion.continuityTween
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.VideoshotData
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.plugin.sdk.Anime4KConfig
import com.android.purebilibili.feature.anime4k.gl.Anime4KGLSurfaceView
import com.android.purebilibili.feature.anime4k.isAnime4KGles3Available
import com.android.purebilibili.feature.anime4k.resolveInitialVideoEnhancementEnabled
import com.android.purebilibili.feature.anime4k.resolveAnime4KOutputDecision
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.danmaku.rememberPlayerDanmakuTargetFrameRateHz
import com.android.purebilibili.feature.video.danmaku.shouldUseIndependentDanmakuSurface
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.feature.video.ui.components.AnimatedGesturePercentText
import com.android.purebilibili.feature.video.ui.components.SponsorSkipButton
import com.android.purebilibili.feature.video.ui.components.TwoFingerSpeedFeedbackOverlay
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.resolveVideoViewportLayout
import com.android.purebilibili.feature.video.ui.components.toAnime4KDisplayScaleMode
import com.android.purebilibili.feature.video.ui.components.toDanmakuMaskScaleMode
import com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayContent
import com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayHost
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.tabletopUpperViewportLayout
import com.android.purebilibili.feature.video.ui.overlay.LocalTabletopDetailControls
import com.android.purebilibili.feature.video.ui.gesture.detectEdgeSafeDragGestures
import com.android.purebilibili.feature.video.ui.gesture.detectPlayerTapGestures
import com.android.purebilibili.feature.video.ui.gesture.resolveGestureLevelKind
import com.android.purebilibili.feature.video.ui.gesture.resolveGestureLevelOverlaySpec
import com.android.purebilibili.feature.video.ui.gesture.rememberGestureLevelOverlayStyle
import com.android.purebilibili.feature.video.ui.overlay.InlineStatusBarImage
import com.android.purebilibili.feature.video.ui.overlay.InlineVideoStatusBarState
import com.android.purebilibili.feature.video.ui.overlay.PlaybackDebugInfo
import com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop
import com.android.purebilibili.feature.video.ui.section.withBasicDesktopPlayerPointerInteractions
import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.ui.section.FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.DanmakuViewportHost
import com.android.purebilibili.feature.video.ui.section.LocalPlayerFeedbackCapture
import com.android.purebilibili.feature.video.ui.section.PlayerPageBackdropCapture
import com.android.purebilibili.feature.video.ui.section.PlayerSurfaceGlassLayer
import com.android.purebilibili.feature.video.ui.section.PlayerPageBackdropCaptureEffect
import com.android.purebilibili.feature.video.ui.section.PlayerMediaSwitchMotionState
import com.android.purebilibili.feature.video.ui.section.VideoDanmakuRenderSurface
import com.android.purebilibili.feature.video.ui.section.buildBangumiMediaOrderSnapshot
import com.android.purebilibili.feature.video.ui.section.playerMediaSwitchLayer
import com.android.purebilibili.feature.video.ui.section.rememberPlayerMediaSwitchMotionState
import com.android.purebilibili.feature.video.ui.section.rememberDanmakuRenderWorkActive
import com.android.purebilibili.core.ui.LocalVideoDetailNavigationTransitionScope
import com.android.purebilibili.core.ui.shouldKeepPlayerDanmakuWorkForReturn
import com.android.purebilibili.feature.video.ui.section.FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.INLINE_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.INLINE_PLAYER_TOP_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.resolveLongPressPlaybackParameters
import com.android.purebilibili.feature.video.ui.section.videoPlayerMultiTouchGestures
import com.android.purebilibili.feature.video.ui.section.ManualStartCoverPlayButton
import com.android.purebilibili.feature.video.ui.section.resolveVideoPlayerCoverLayerZIndex
import com.android.purebilibili.feature.video.ui.section.resolveVideoPlayerRevealMotionSpec
import com.android.purebilibili.feature.video.ui.section.VideoOutputRouter
import com.android.purebilibili.feature.video.ui.section.VideoGestureMode
import com.android.purebilibili.feature.video.ui.section.resolveVerticalGestureMode
import com.android.purebilibili.feature.video.ui.section.resolveVideoPlayerGestureVerticalExclusions
import com.android.purebilibili.feature.video.ui.section.shouldIgnoreVideoPlayerDragStart
import com.android.purebilibili.feature.video.ui.section.shouldIgnoreVideoPlayerHorizontalEdgeDragStart
import com.android.purebilibili.feature.video.ui.section.shouldTriggerFullscreenBySwipe
import com.android.purebilibili.feature.video.ui.section.resolveSystemStreamVolumeFromGesture
import com.android.purebilibili.feature.video.util.captureAndSaveVideoScreenshot
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.plugin.sdk.VideoEnhancementPluginApi
import com.android.purebilibili.feature.bangumi.resolveBangumiDanmakuTopInsetDp
import com.android.purebilibili.feature.bangumi.resolveBangumiPlayerTopControlsPaddingTopDp
import com.android.purebilibili.core.store.DEFAULT_LONG_PRESS_SPEED
import com.android.purebilibili.core.store.SettingsManager
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

/**
 * 手势模式枚举
 */
enum class BangumiGestureMode { None, Brightness, Volume, Seek, SwipeToFullscreen }

/**
 * 增强版播放器视图
 * 支持：左侧亮度调节、右侧音量调节、进度拖动、弹幕显示、倍速、弹幕设置
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun BangumiPlayerView(
    exoPlayer: ExoPlayer,
    danmakuManager: DanmakuManager,
    danmakuEnabled: Boolean,
    onDanmakuToggle: () -> Unit = {},
    seasonId: Long = 0L,
    epId: Long = 0L,
    title: String = "",
    subtitle: String = "",
    bvid: String = "",
    aid: Long = 0L,
    cid: Long = 0L,
    videoshotData: VideoshotData? = null,
    coverUrl: String = "",
    waitingForManualStart: Boolean = false,
    manualStartPending: Boolean = false,
    mediaReady: Boolean = true,
    loadFailed: Boolean = false,
    onManualStartPlay: (() -> Unit)? = null,
    statusBarBackdrop: InlineVideoStatusBarState? = null,
    currentVideoUrl: String = "",
    currentAudioUrl: String = "",
    debugInfo: PlaybackDebugInfo = PlaybackDebugInfo(),
    pages: List<Page> = emptyList(),
    currentPageIndex: Int = 0,
    onPageSelect: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    features: BangumiPlayerFeatures = BangumiPlayerFeatures(),
    isFullscreen: Boolean = false,
    currentQuality: Int = 0,
    acceptQuality: List<Int> = emptyList(),
    acceptDescription: List<String> = emptyList(),
    isLoggedIn: Boolean = false,
    isVip: Boolean = false,
    onQualityChange: (Int) -> Unit = {},
    requestedAudioQuality: Int = -1,
    selectedAudioQuality: Int = -1,
    availableAudioQualities: List<AudioQualityOption> = emptyList(),
    onAudioQualityChange: (Int) -> Unit = {},
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onScreenLockChanged: (Boolean) -> Unit = {},
    sponsorSegment: SponsorSegment? = null,
    showSponsorSkipButton: Boolean = false,
    onSponsorSkip: () -> Unit = {},
    onSponsorDismiss: () -> Unit = {},
    //  新增：倍速控制
    currentSpeed: Float = 1.0f,
    onSpeedChange: (Float) -> Unit = {},
    //  新增：弹幕设置
    danmakuOpacity: Float = 0.85f,
    danmakuFontScale: Float = 1.0f,
    danmakuSpeed: Float = 1.0f,
    danmakuDisplayArea: Float = 0.5f,
    danmakuMergeDuplicates: Boolean = true,
    danmakuDuplicateMergeWindowMs: Int = 500,
    danmakuDuplicateMergeCountThreshold: Int = 2,
    onDanmakuOpacityChange: (Float) -> Unit = {},
    onDanmakuFontScaleChange: (Float) -> Unit = {},
    onDanmakuSpeedChange: (Float) -> Unit = {},
    onDanmakuDisplayAreaChange: (Float) -> Unit = {},
    onDanmakuMergeDuplicatesChange: (Boolean) -> Unit = {},
    onDanmakuDuplicateMergeWindowMsChange: (Int) -> Unit = {},
    onDanmakuDuplicateMergeCountThresholdChange: (Int) -> Unit = {},
    isLiked: Boolean = false,
    likeStatusKnown: Boolean = false,
    coinCount: Int = 0,
    onToggleLike: () -> Unit = {},
    onCoin: () -> Unit = {},
    onReloadVideo: () -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val keepPlaybackAwake = !features.isAudioOnly &&
        com.android.purebilibili.feature.video.screen.rememberVideoPlaybackKeepAwake(exoPlayer)
    val sharedSurfaceVisible = com.android.purebilibili.navigation3.LocalNavigationSharedSurfaceVisible.current
    val sharedTextureSurfaceVisible =
        com.android.purebilibili.navigation3.LocalNavigationSharedTextureSurfaceVisible.current
    val context = LocalContext.current
    val playerInteractionSettings by SettingsManager.getPlayerInteractionSettings(context)
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.PlayerInteractionSettings()
        )
    val latestOnToggleFullscreen by rememberUpdatedState(onToggleFullscreen)
    val statusBarsInsetTopDp = WindowInsets.statusBars
        .asPaddingValues()
        .calculateTopPadding()
        .value
    val topControlsPaddingTop = resolveBangumiPlayerTopControlsPaddingTopDp(
        isFullscreen = isFullscreen,
        statusBarsInsetDp = statusBarsInsetTopDp
    ).dp
    val danmakuTopInset = resolveBangumiDanmakuTopInsetDp(
        isFullscreen = isFullscreen,
        statusBarsInsetDp = statusBarsInsetTopDp
    ).dp

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }

    // 控制层状态
    var showControls by remember { mutableStateOf(true) }
    var isScreenLocked by rememberSaveable { mutableStateOf(false) }
    ReportBangumiScreenLock(isScreenLocked, onScreenLockChanged)
    var currentAspectRatio by remember { mutableStateOf(VideoAspectRatio.FIT) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    val scope = rememberCoroutineScope()
    val volumeCapHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val isDarkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val volumeCapSession = remember { com.android.purebilibili.feature.video.ui.section.VolumeGestureCapSession() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val hostLifecycleStarted = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val registeredPlugins by PluginManager.pluginsFlow.collectAsStateWithLifecycle()
    val anime4kPluginInfo = registeredPlugins.firstOrNull { it.plugin.id == BuiltinPluginIds.VIDEO_ENHANCEMENT }
    val anime4kPlugin = PluginManager.getPlugin(VideoEnhancementPluginApi::class)
    val anime4kConfig = if (anime4kPlugin == null) {
        Anime4KConfig()
    } else {
        anime4kPlugin.configState.collectAsStateWithLifecycle().value
    }
    val anime4kGlesAvailable = remember(context) { isAnime4KGles3Available(context) }
    var anime4kPipelineFailed by remember(exoPlayer) { mutableStateOf(false) }
    var anime4kInputSurface by remember(exoPlayer) { mutableStateOf<Surface?>(null) }
    var anime4kDisplayedFirstFrame by remember(currentVideoUrl, exoPlayer) { mutableStateOf(false) }
    var anime4kSurfaceViewRef by remember(exoPlayer) { mutableStateOf<Anime4KGLSurfaceView?>(null) }
    var videoEnhancementSessionOverride by remember(currentVideoUrl, exoPlayer) {
        mutableStateOf<Boolean?>(null)
    }
    val videoEnhancementSessionRequested = videoEnhancementSessionOverride
        ?: resolveInitialVideoEnhancementEnabled(
            pluginEnabled = anime4kPluginInfo?.enabled == true,
            config = anime4kConfig
        )
    val videoEnhancementEnabled = anime4kPluginInfo?.enabled == true &&
        videoEnhancementSessionRequested
    LaunchedEffect(anime4kConfig.algorithm) {
        anime4kPipelineFailed = false
    }
    var videoInputFormat by remember(exoPlayer) { mutableStateOf<Format?>(null) }
    var videoSizeState by remember(exoPlayer) {
        mutableStateOf(exoPlayer.videoSize.let { it.width to it.height })
    }
    val anime4kOutputDecision = remember(
        videoEnhancementEnabled,
        anime4kGlesAvailable,
        anime4kPipelineFailed,
        videoInputFormat,
        lifecycleState,
        features.isInPipMode,
        features.isAudioOnly,
    ) {
        resolveAnime4KOutputDecision(
            pluginEnabled = videoEnhancementEnabled,
            glAvailable = anime4kGlesAvailable && !anime4kPipelineFailed,
            colorTransfer = videoInputFormat?.colorInfo?.colorTransfer ?: 0,
            sampleMimeType = videoInputFormat?.sampleMimeType,
            isInPipMode = features.isInPipMode,
            isAudioOnly = features.isAudioOnly,
            hostLifecycleStarted = hostLifecycleStarted
        )
    }
    val requiresHdrSurface = com.android.purebilibili.feature.video.ui.section.requiresHdrSurfaceOutput(
        currentQualityId = currentQuality, colorTransfer = videoInputFormat?.colorInfo?.colorTransfer ?: 0,
    )
    val shouldShowBangumiDanmakuLayer = danmakuEnabled && !features.isAudioOnly && !features.isInPipMode
    val hdrPresentation = com.android.purebilibili.feature.video.playback.policy.rememberVideoHdrPresentationEffect(
        requiresHdrSurface = requiresHdrSurface,
        controlsVisible = { showControls && !isScreenLocked && !waitingForManualStart && !features.isInPipMode },
        shouldShowDanmakuLayer = shouldShowBangumiDanmakuLayer,
    )
    val bangumiDanmakuBrightnessFactorState =
        com.android.purebilibili.feature.video.playback.policy.rememberHdrDanmakuBrightnessFactor(hdrPresentation)
    val shouldUseAnime4kPipeline = anime4kOutputDecision.shouldUsePipeline
    val pageGlassSupported = com.android.purebilibili.feature.video.ui.section.supportsPlayerPageGlass(
        liquidGlassEnabled = LocalAppThemeConfig.current.playerGlassEnabled,
        fullscreen = isFullscreen,
        portraitFullscreen = false,
        detailInline = !isFullscreen,
        hdr = requiresHdrSurface,
        anime4k = shouldUseAnime4kPipeline,
        audioOnly = features.isAudioOnly,
        pip = features.isInPipMode,
    )
    val bangumiFreeDragDestination = com.android.purebilibili.navigation3.LocalVideoFreeDragRegionState.current != null
    val useTextureSurface = com.android.purebilibili.feature.video.ui.section.shouldUsePlayerPageTexture(
        hdr = requiresHdrSurface,
        glassSupported = pageGlassSupported,
        existingTextureRequest = com.android.purebilibili.feature.video.ui.section.shouldUseTextureSurfaceForFlip(
            isFlippedHorizontal = features.isFlippedHorizontal,
            isFlippedVertical = features.isFlippedVertical,
            requiresHdrSurfaceOutput = requiresHdrSurface,
        ) || (bangumiFreeDragDestination && !features.isInPipMode && !features.isAudioOnly),
    )
    val shouldRenderAnime4kPipeline = shouldUseAnime4kPipeline &&
        videoSizeState.first > 0 &&
        videoSizeState.second > 0
    val anime4kBypassReason = anime4kOutputDecision.bypassReason
    val anime4kSurfaceReady = shouldRenderAnime4kPipeline && anime4kInputSurface != null
    val anime4kFrameVisible = anime4kSurfaceReady && anime4kDisplayedFirstFrame
    val videoOutputRouter = remember(exoPlayer) { VideoOutputRouter(exoPlayer) }

    var firstFrameReady by remember(exoPlayer, epId, cid, useTextureSurface) { mutableStateOf(false) }
    val outputFrameReady = if (shouldRenderAnime4kPipeline) anime4kFrameVisible else firstFrameReady
    val effectiveSharedSurfaceVisible =
        com.android.purebilibili.navigation3.resolveEffectiveSharedSurfaceVisible(
            sharedSurfaceVisible = sharedSurfaceVisible,
            sharedTextureSurfaceVisible = sharedTextureSurfaceVisible,
            useTextureSurface = useTextureSurface,
            anime4kActive = shouldRenderAnime4kPipeline,
            firstFrameReady = firstFrameReady,
        )
    val sharedLiveTextureState =
        com.android.purebilibili.navigation3.LocalNavigationSharedLiveTextureState.current
    val liveTextureMorphReady = !isFullscreen &&
        !features.isInPipMode &&
        !features.isAudioOnly &&
        !waitingForManualStart &&
        useTextureSurface &&
        !shouldRenderAnime4kPipeline &&
        effectiveSharedSurfaceVisible &&
        firstFrameReady
    SideEffect {
        sharedLiveTextureState?.active = liveTextureMorphReady
    }
    DisposableEffect(sharedLiveTextureState) {
        onDispose {
            sharedLiveTextureState?.active = false
        }
    }
    val pageBackdropCapture = remember { PlayerPageBackdropCapture() }
    val videoFrameVisible = effectiveSharedSurfaceVisible && !waitingForManualStart && outputFrameReady
    com.android.purebilibili.feature.video.ambient.BindPlayerAmbient(
        player = exoPlayer,
        playerView = playerViewRef,
        identity = cid,
        quality = currentQuality,
        width = videoSizeState.first,
        height = videoSizeState.second,
        foreground = hostLifecycleStarted,
        excluded = features.isInPipMode || features.isAudioOnly,
        allowGlow = !isFullscreen,
        glassFrame = pageBackdropCapture.surfaceFrame,
        hdr = com.android.purebilibili.feature.video.ui.section.requiresHdrSurfaceOutput(
            currentQualityId = currentQuality,
            colorTransfer = videoInputFormat?.colorInfo?.colorTransfer ?: 0,
        ),
        anime4k = shouldUseAnime4kPipeline,
        transitioning = !effectiveSharedSurfaceVisible,
        firstFrameReady = videoFrameVisible,
        statusBar = !isFullscreen && statusBarBackdrop?.enabled == true && statusBarBackdrop.targetCid == cid &&
            LocalChromeBackdropRecordingAllowed.current,
        diagnosticLogging = false,
        statusBarCollapseProgress = statusBarBackdrop?.collapseProgress,
        statusBarFrame = statusBarBackdrop?.ambientFrame,
    )

    BindBangumiVideoOutput(
        exoPlayer, epId, cid, useTextureSurface,
        onFormat = { videoInputFormat = it },
        onFirstFrame = { firstFrameReady = true },
        onSize = { videoSizeState = it },
    )

    DisposableEffect(videoOutputRouter) {
        onDispose { videoOutputRouter.release() }
    }

    LaunchedEffect(hostLifecycleStarted, shouldRenderAnime4kPipeline, anime4kSurfaceViewRef) {
        val surfaceView = anime4kSurfaceViewRef ?: return@LaunchedEffect
        if (shouldRenderAnime4kPipeline && hostLifecycleStarted) {
            surfaceView.onResume()
        } else {
            surfaceView.onPause()
        }
    }

    LaunchedEffect(
        playerViewRef,
        anime4kInputSurface,
        shouldRenderAnime4kPipeline,
        hostLifecycleStarted
    ) {
        videoOutputRouter.update(
            playerView = playerViewRef,
            inputSurface = anime4kInputSurface,
            shouldBindDirectPlayerView = hostLifecycleStarted,
            shouldUseAnime4K = shouldRenderAnime4kPipeline
        )
    }

    val playerViewState = rememberUpdatedState(playerViewRef)
    val anime4kWillTakeOverOnForeground = shouldRenderAnime4kPipeline ||
        (anime4kBypassReason == com.android.purebilibili.feature.anime4k.Anime4KBypassReason.HOST_NOT_STARTED &&
            videoSizeState.first > 0 && videoSizeState.second > 0)
    BangumiPlayerForegroundRecoveryEffect(
        context = context,
        lifecycleOwner = lifecycleOwner,
        exoPlayer = exoPlayer,
        playbackIdentity = "${epId}_${cid}_${currentVideoUrl.hashCode()}",
        playerViewState = playerViewState,
        videoOutputRouter = videoOutputRouter,
        danmakuManager = danmakuManager,
        directVideoActive = !anime4kWillTakeOverOnForeground && !features.isAudioOnly && !features.isInPipMode,
        isInPipMode = features.isInPipMode,
    )

    val seekHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK)
    val latestSeekHaptic by rememberUpdatedState(seekHaptic)
    val seekAdaptiveTickHaptic = com.android.purebilibili.core.ui.rememberVelocityAdaptiveTickHaptic(
        scene = com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK,
        pattern = com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_TICK,
        minIntervalMs = com.android.purebilibili.feature.video.ui.overlay.SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS,
        crispIntervalMs = com.android.purebilibili.feature.video.ui.overlay.SEEK_ADAPTIVE_TICK_CRISP_INTERVAL_MS,
    )
    val latestSeekAdaptiveTickHaptic by rememberUpdatedState(seekAdaptiveTickHaptic)
    val seekHaptics = remember(exoPlayer, epId, cid) {
        SeekTickHapticPolicy(
            minIntervalMs = com.android.purebilibili.feature.video.ui.overlay.SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS,
        )
    }

    // 手势状态
    var gestureMode by remember { mutableStateOf(BangumiGestureMode.None) }
    var gestureValue by remember { mutableFloatStateOf(0f) }
    var startVolumeStep by remember { mutableIntStateOf(0) }
    var lastAppliedVolumeStep by remember { mutableIntStateOf(-1) }
    var lastAppliedBrightness by remember { mutableFloatStateOf(-1f) }
    var seekPreviewPosition by remember { mutableLongStateOf(0L) }
    // 横滑快进的起点在拖动开始时定格：拖动期间播放继续推进，目标不随播飘移。
    var seekGestureStartPosition by remember { mutableLongStateOf(0L) }
    // 亮度状态（惰性读取系统亮度，避免首帧组合阶段在主线程同步查 ContentResolver）
    var currentBrightness by remember { mutableFloatStateOf(-1f) }
    val zoomController = com.android.purebilibili.feature.video.ui.section.rememberViewportZoomController(epId to cid)
    LaunchedEffect(currentAspectRatio, isFullscreen) { zoomController.reset() }
    LaunchedEffect(danmakuManager, currentAspectRatio) {
        danmakuManager.updateMaskScaleMode(currentAspectRatio.toDanmakuMaskScaleMode())
    }
    var isMultiTouchActive by remember { mutableStateOf(false) }
    val latestMultiTouchActive by rememberUpdatedState(isMultiTouchActive)
    var twoFingerSpeedFeedbackVisible by remember { mutableStateOf(false) }
    var twoFingerSpeedFeedback by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(epId, cid) {
        twoFingerSpeedFeedbackVisible = false
    }
    LaunchedEffect(twoFingerSpeedFeedbackVisible, isMultiTouchActive) {
        if (twoFingerSpeedFeedbackVisible && !isMultiTouchActive) {
            kotlinx.coroutines.delay(900L)
            twoFingerSpeedFeedbackVisible = false
        }
    }

    // 播放器状态
    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
    var duration by remember { mutableLongStateOf(1L) }

    val bangumiPlaybackWorkActive =
        com.android.purebilibili.core.player.rememberVisiblePlaybackWorkActive() && !features.isInPipMode
    LaunchedEffect(exoPlayer, bangumiPlaybackWorkActive) {
        if (!bangumiPlaybackWorkActive) return@LaunchedEffect
        while (true) {
            isPlaying = exoPlayer.isPlaying
            duration = exoPlayer.duration.coerceAtLeast(1L)
            kotlinx.coroutines.delay(200)
        }
    }

    val longPressSpeedState = rememberBangumiLongPressSpeedState(
        exoPlayer = exoPlayer,
        playbackIdentity = epId to cid,
        isScreenLocked = isScreenLocked,
        requestedAudioQuality = requestedAudioQuality,
        playerInteractionSettings = playerInteractionSettings,
    )
    val latestLongPressingSpeed by rememberUpdatedState(longPressSpeedState.isLongPressing)
    val latestRequestedAudioQuality by rememberUpdatedState(requestedAudioQuality)
    val latestPlayerInteractionSettings by rememberUpdatedState(playerInteractionSettings)
    val latestVideoSize by rememberUpdatedState(videoSizeState)
    val latestOnShowMessage by rememberUpdatedState(onShowMessage)

    PlayerPageBackdropCaptureEffect(
        capture = pageBackdropCapture,
        glassSupported = pageGlassSupported,
        visualWorkActive = rememberVisualWorkActive(),
        miniMode = false,
        overlaysSuppressed = !effectiveSharedSurfaceVisible,
        requestCapture = {
            showControls || !isPlaying || gestureMode != BangumiGestureMode.None ||
                longPressSpeedState.isLongPressing || longPressSpeedState.longPressSpeedLocked
        },
        hasTextureView = { playerViewRef?.videoSurfaceView is TextureView },
    )

    val bangumiMultiTouchCallbacks = remember(exoPlayer, zoomController, longPressSpeedState) {
        com.android.purebilibili.feature.video.ui.section.VideoPlayerMultiTouchCallbacks(
            getScale = { zoomController.scaleState.floatValue },
            setScale = { zoomController.scaleState.floatValue = it },
            getPanX = { zoomController.panXState.floatValue },
            setPanX = { zoomController.panXState.floatValue = it },
            getPanY = { zoomController.panYState.floatValue },
            setPanY = { zoomController.panYState.floatValue = it },
            setMultiTouchActive = { isMultiTouchActive = it },
            isLongPressing = { longPressSpeedState.isLongPressing },
            onFinishLongPress = { longPressSpeedState.finishGesture() },
            isVerticalVideo = {
                val (w, h) = latestVideoSize
                w > 0 && h > 0 && h > w
            },
            getCurrentAudioQuality = { latestRequestedAudioQuality },
            onHideControlsAndGesture = {
                showControls = false
                gestureMode = BangumiGestureMode.None
            },
            onApplyPlaybackSpeed = { requestedSpeed ->
                val applied = resolveLongPressPlaybackParameters(
                    requestedSpeed = requestedSpeed,
                    currentAudioQuality = latestRequestedAudioQuality,
                )
                longPressSpeedState.unlockWithoutRestore()
                exoPlayer.playbackParameters = applied
            },
            onShowTwoFingerSpeedFeedback = { effectiveSpeed ->
                twoFingerSpeedFeedback = effectiveSpeed
                twoFingerSpeedFeedbackVisible = true
            },
            isTwoFingerChapterSkipEnabled = { false },
            getViewPoints = { emptyList() },
            onChapterSeek = { _, _ -> },
            isPinchZoomSnapAndBadgeEnabled = { latestPlayerInteractionSettings.pinchZoomSnapAndBadgeEnabled },
            onZoomSnappedToFill = {
                latestOnShowMessage(context.getString(com.android.purebilibili.R.string.w10v_zoom_fill_toast))
            },
            onCancelZoomSettle = { zoomController.cancelSettle() },
            onAnimateZoomRelease = { targetScale, targetPanX, targetPanY ->
                zoomController.animateTo(targetScale, targetPanX, targetPanY)
            },
        )
    }
    val twoFingerSpeedMode = com.android.purebilibili.feature.video.ui.gesture.resolveTwoFingerSpeedGestureMode(
        verticalEnabled = playerInteractionSettings.twoFingerVerticalSpeedEnabled,
        horizontalEnabled = playerInteractionSettings.twoFingerHorizontalSpeedEnabled,
    )
    val playbackSpeedOptions by remember(context) { SettingsManager.getPlaybackSpeedOptions(context) }
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.DEFAULT_PLAYBACK_SPEED_OPTIONS
        )
    val bangumiMultiTouchGestures = Modifier.videoPlayerMultiTouchGestures(
        currentPlaybackIdentity = epId to cid,
        isScreenLocked = isScreenLocked || waitingForManualStart || features.commentVisible,
        isInPipMode = features.isInPipMode,
        isFullscreen = isFullscreen,
        isPortraitFullscreen = false,
        twoFingerSpeedMode = twoFingerSpeedMode,
        player = exoPlayer,
        playbackSpeedOptions = playbackSpeedOptions,
        callbacks = bangumiMultiTouchCallbacks,
    )
    var doubleTapSeekFeedbackText by remember(epId, cid) { mutableStateOf<String?>(null) }
    var doubleTapSeekFeedbackGeneration by remember(epId, cid) { mutableLongStateOf(0L) }
    var doubleTapSeekFeedbackVisible by remember(epId, cid) { mutableStateOf(false) }
    LaunchedEffect(doubleTapSeekFeedbackGeneration) {
        if (doubleTapSeekFeedbackGeneration > 0L) {
            kotlinx.coroutines.delay(800L)
            doubleTapSeekFeedbackVisible = false
        }
    }
    val tapGestures = rememberBangumiTapGestures(
        exoPlayer = exoPlayer,
        danmakuManager = danmakuManager,
        longPressState = longPressSpeedState,
        isFullscreen = isFullscreen,
        isScreenLocked = isScreenLocked,
        isMultiTouchActiveState = rememberUpdatedState(isMultiTouchActive),
        requestedAudioQuality = requestedAudioQuality,
        playerInteractionSettings = playerInteractionSettings,
        enabled = !waitingForManualStart && !features.isInPipMode,
        onShowMessage = { latestOnShowMessage(it) },
        onDoubleTapSeekFeedback = { deltaSeconds ->
            val feedback = com.android.purebilibili.feature.video.ui.overlay.nextFullscreenSeekFeedbackEvent(
                previousGeneration = doubleTapSeekFeedbackGeneration,
                deltaSeconds = deltaSeconds,
            )
            doubleTapSeekFeedbackGeneration = feedback.generation
            doubleTapSeekFeedbackText = feedback.text
            doubleTapSeekFeedbackVisible = true
        },
        onTap = { showControls = !showControls },
    )
    val bangumiDesktopPointerState =
        com.android.purebilibili.feature.video.ui.section.rememberVideoPlayerDesktopPointerState()
    BoxWithConstraints(
        modifier = modifier
            .background(Color.Black)
            .withBasicDesktopPlayerPointerInteractions(
                pointerState = bangumiDesktopPointerState,
                player = exoPlayer,
                isFullscreen = isFullscreen,
                isScreenLocked = isScreenLocked,
                isInPipMode = features.isInPipMode,
                controlsVisible = showControls,
                hasActiveOverlay = features.commentVisible,
                allowSeek = !waitingForManualStart,
                onShowControls = { if (!waitingForManualStart) showControls = true },
                onSeekCommitted = { target -> danmakuManager.seekTo(target) },
            )
            .then(bangumiMultiTouchGestures)
            .then(
                Modifier.pointerInput(
                    isFullscreen,
                    isScreenLocked,
                    waitingForManualStart,
                    features.isInPipMode,
                    playerInteractionSettings,
                    exoPlayer,
                ) {
                    if (waitingForManualStart || features.isInPipMode) return@pointerInput
                    val minDragThreshold = 20.dp.toPx()
                    val boundaryPadding = 16.dp.toPx()
                    var dragStartX = 0f
                    var totalDragDistanceX = 0f
                    var totalDragDistanceY = 0f

                    detectEdgeSafeDragGestures(
                        shouldIgnoreStart = { downOffset ->
                            if (latestLongPressingSpeed || latestMultiTouchActive) return@detectEdgeSafeDragGestures true
                            val containerWidth = size.width.toFloat()
                            val containerHeight = size.height.toFloat()
                            val exclusions = resolveVideoPlayerGestureVerticalExclusions(
                                containerHeightPx = containerHeight,
                                isFullscreen = isFullscreen,
                                controlsVisible = showControls,
                                requestedBottomControlsExclusionPx = if (showControls) 96.dp.toPx() else 0f,
                                inlineTopExclusionPx = INLINE_PLAYER_TOP_GESTURE_EXCLUSION_DP.dp.toPx(),
                                inlineBottomExclusionPx = INLINE_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.dp.toPx(),
                                fullscreenEdgeExclusionPx = FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.dp.toPx(),
                                fullscreenBottomExclusionPx = FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.dp.toPx(),
                            )
                            shouldIgnoreVideoPlayerDragStart(
                                offsetY = downOffset.y,
                                containerHeightPx = containerHeight,
                                topGestureExclusionPx = exclusions.topPx,
                                bottomGestureExclusionPx = exclusions.bottomPx,
                            ) || shouldIgnoreVideoPlayerHorizontalEdgeDragStart(
                                offsetX = downOffset.x,
                                containerWidthPx = containerWidth,
                                isFullscreen = isFullscreen,
                                edgeGestureExclusionPx = FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.dp.toPx(),
                            )
                        },
                        onDragStart = { position ->
                            if (latestLongPressingSpeed || latestMultiTouchActive) return@detectEdgeSafeDragGestures
                            dragStartX = position.x
                            totalDragDistanceX = 0f
                            totalDragDistanceY = 0f
                            seekPreviewPosition = exoPlayer.currentPosition
                            seekGestureStartPosition = seekPreviewPosition
                            val startVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            volumeCapSession.onStart(if (maxVolume > 0) startVol.toFloat() / maxVolume else 0f)
                            gestureMode = BangumiGestureMode.None
                        },
                        onDragEnd = {
                            seekHaptics.finish()
                            volumeCapSession.onEnd(gestureMode == BangumiGestureMode.Volume)
                            if (
                                gestureMode == BangumiGestureMode.Brightness &&
                                playerInteractionSettings.setSystemBrightnessEnabled
                            ) {
                                val finalBrightness = currentBrightness.coerceIn(0f, 1f)
                                scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                    com.android.purebilibili.core.util.SystemBrightnessController
                                        .writeSystemBrightnessFraction(context, finalBrightness)
                                }
                            }
                            if (
                                gestureMode == BangumiGestureMode.Seek &&
                                com.android.purebilibili.feature.video.ui.section.shouldCommitGestureSeek(
                                    currentPositionMs = seekGestureStartPosition,
                                    targetPositionMs = seekPreviewPosition,
                                )
                            ) {
                                com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction(
                                    exoPlayer, seekPreviewPosition
                                )
                                danmakuManager.seekTo(seekPreviewPosition)
                            }
                            if (!isScreenLocked && gestureMode == BangumiGestureMode.SwipeToFullscreen &&
                                shouldTriggerFullscreenBySwipe(
                                    isFullscreen = isFullscreen,
                                    reverseGesture = playerInteractionSettings.fullscreenGestureReverse,
                                    totalDragDistanceY = totalDragDistanceY,
                                    thresholdPx = 50.dp.toPx()
                                )
                            ) {
                                latestOnToggleFullscreen()
                            }
                            gestureMode = BangumiGestureMode.None
                        },
                        onDragCancel = {
                            seekHaptics.finish()
                            volumeCapSession.onCancel()
                            gestureMode = BangumiGestureMode.None
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (isScreenLocked || latestLongPressingSpeed || latestMultiTouchActive) return@detectEdgeSafeDragGestures
                            val containerWidth = size.width.toFloat()
                            val containerHeight = size.height.toFloat()
                            totalDragDistanceX += dragAmount.x
                            totalDragDistanceY += dragAmount.y

                            if (gestureMode == BangumiGestureMode.None) {
                                if (kotlin.math.hypot(totalDragDistanceX, totalDragDistanceY) < minDragThreshold) {
                                    return@detectEdgeSafeDragGestures
                                }
                                gestureMode = if (
                                    com.android.purebilibili.feature.video.ui.section.shouldEngageHorizontalPlayerSeek(
                                        totalDragDistanceX = totalDragDistanceX,
                                        totalDragDistanceY = totalDragDistanceY,
                                    )
                                ) {
                                    if (seekHaptics.start(seekGestureStartPosition, duration, SystemClock.uptimeMillis())) {
                                        latestSeekHaptic(HapticType.LIGHT)
                                    }
                                    BangumiGestureMode.Seek
                                } else {
                                    when (resolveVerticalGestureMode(
                                        isFullscreen = isFullscreen,
                                        isSwipeUp = totalDragDistanceY < 0f,
                                        startX = dragStartX,
                                        leftZoneEnd = (containerWidth / 3f - boundaryPadding).coerceAtLeast(0f),
                                        rightZoneStart = (containerWidth * 2f / 3f + boundaryPadding).coerceAtMost(containerWidth),
                                        portraitSwipeToFullscreenEnabled = playerInteractionSettings.portraitSwipeToFullscreenEnabled,
                                        centerSwipeToFullscreenEnabled = playerInteractionSettings.centerSwipeToFullscreenEnabled,
                                        slideVolumeBrightnessEnabled = playerInteractionSettings.slideVolumeBrightnessEnabled,
                                        reverseGesture = playerInteractionSettings.fullscreenGestureReverse,
                                    )) {
                                        VideoGestureMode.Brightness -> {
                                            val windowBrightness = (context as? Activity)?.window?.attributes?.screenBrightness ?: -1f
                                            val initialBrightness = when {
                                                windowBrightness >= 0f -> windowBrightness.coerceIn(0f, 1f)
                                                currentBrightness >= 0f -> currentBrightness.coerceIn(0f, 1f)
                                                else -> com.android.purebilibili.core.util.SystemBrightnessController
                                                    .readSystemBrightnessFraction(context)
                                            }
                                            currentBrightness = initialBrightness
                                            gestureValue = initialBrightness
                                            lastAppliedBrightness = initialBrightness
                                            BangumiGestureMode.Brightness
                                        }
                                        VideoGestureMode.Volume -> {
                                            startVolumeStep = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                            lastAppliedVolumeStep = startVolumeStep
                                            gestureValue = if (maxVolume > 0) {
                                                (startVolumeStep.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
                                            } else {
                                                0f
                                            }
                                            BangumiGestureMode.Volume
                                        }
                                        VideoGestureMode.SwipeToFullscreen -> BangumiGestureMode.SwipeToFullscreen
                                        else -> BangumiGestureMode.None
                                    }
                                }
                                if (gestureMode == BangumiGestureMode.Brightness || gestureMode == BangumiGestureMode.Volume) {
                                    return@detectEdgeSafeDragGestures
                                }
                            }

                            val gestureHeightPx = com.android.purebilibili.feature.video.ui.section
                                .resolveVerticalLevelGestureHeightPx(
                                    containerHeightPx = containerHeight,
                                    minBaselinePx = 220.dp.toPx(),
                                )
                            when (gestureMode) {
                                BangumiGestureMode.Brightness -> {
                                    val newBrightness = com.android.purebilibili.feature.video.ui.section
                                        .resolveIncrementalLevelGestureValue(
                                            currentFraction = gestureValue,
                                            dragDeltaY = dragAmount.y,
                                            gestureHeightPx = gestureHeightPx,
                                            gestureSensitivity = playerInteractionSettings.gestureSensitivity,
                                        )
                                    gestureValue = newBrightness
                                    currentBrightness = newBrightness
                                    if (com.android.purebilibili.feature.video.ui.section
                                            .shouldApplyGestureBrightnessUpdate(newBrightness, lastAppliedBrightness)
                                    ) {
                                        (context as? Activity)?.window?.let { window ->
                                            val params = window.attributes
                                            params.screenBrightness = newBrightness
                                            window.attributes = params
                                        }
                                        lastAppliedBrightness = newBrightness
                                    }
                                }
                                BangumiGestureMode.Volume -> {
                                    val proposedFraction = com.android.purebilibili.feature.video.ui.section
                                        .resolveIncrementalLevelGestureValue(
                                            currentFraction = gestureValue,
                                            dragDeltaY = dragAmount.y,
                                            gestureHeightPx = gestureHeightPx,
                                            gestureSensitivity = playerInteractionSettings.gestureSensitivity,
                                        )
                                    val capFraction = com.android.purebilibili.feature.video.ui.section
                                        .resolveEffectiveVolumeGestureCapFraction(
                                            maxPercent = playerInteractionSettings.volumeGestureMaxPercent,
                                            darkCapEnabled = playerInteractionSettings.volumeGestureDarkCapEnabled,
                                            darkMaxPercent = playerInteractionSettings.volumeGestureDarkMaxPercent,
                                            isDarkTheme = isDarkTheme,
                                        )
                                    val newVolumeFraction = volumeCapSession.applyDrag(
                                        currentFraction = gestureValue,
                                        proposedFraction = proposedFraction,
                                        capFraction = capFraction,
                                        context = context,
                                        scope = scope,
                                        haptic = volumeCapHaptic,
                                        isStillInVolumeGesture = { gestureMode == BangumiGestureMode.Volume },
                                    )
                                    gestureValue = newVolumeFraction
                                    val newVolumeStep = com.android.purebilibili.feature.video.ui.section
                                        .resolveVolumeStreamStepFromContinuousFraction(
                                            volumeFraction = newVolumeFraction,
                                            maxVolumeStep = maxVolume,
                                        )
                                    if (newVolumeStep != lastAppliedVolumeStep) {
                                        audioManager.setStreamVolume(
                                            AudioManager.STREAM_MUSIC,
                                            newVolumeStep,
                                            0
                                        )
                                        lastAppliedVolumeStep = newVolumeStep
                                    }
                                }
                                BangumiGestureMode.Seek -> {
                                    // 详情页与全屏共用按时长和灵敏度计算的横滑进度。
                                    val seekDelta = com.android.purebilibili.feature.video.ui.section
                                        .resolveHorizontalSeekDeltaMs(
                                            totalDragDistanceX = totalDragDistanceX,
                                            containerWidthPx = containerWidth,
                                            gestureSensitivity = playerInteractionSettings.gestureSensitivity,
                                            durationMs = duration,
                                            fixedSeekEnabled = playerInteractionSettings.fullscreenSwipeSeekEnabled,
                                            fixedSeekSeconds = playerInteractionSettings.swipeSeekSeconds,
                                        )
                                    if (seekDelta != null) {
                                        seekPreviewPosition = (seekGestureStartPosition + seekDelta).coerceIn(0L, duration)
                                        if (seekHaptics.update(seekPreviewPosition, SystemClock.uptimeMillis())) {
                                            latestSeekAdaptiveTickHaptic()
                                        }
                                    }
                                }
                                else -> {}
                            }
                        }
                    )
                }
            )
            .then(tapGestures)
    ) {
        val bangumiAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
        val isLandscapeWindow = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val reducedSwitchMotion = !LocalComponentMotionEnabled.current ||
            com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
        var requestedStep by remember(seasonId) { mutableStateOf<Pair<Long, Boolean>?>(null) }
        val step = requestedStep?.takeIf { it.first == cid }?.second
        val bangumiSwitchSnapshot = remember(seasonId, epId, cid, currentPageIndex, step, coverUrl) {
            buildBangumiMediaOrderSnapshot(
                seasonId = seasonId,
                epId = epId,
                cid = cid,
                currentPageIndex = currentPageIndex,
                kind = step?.let(::playbackStep),
                coverUrl = coverUrl,
            )
        }
        var lastObservedStepCid by remember(seasonId) { mutableLongStateOf(cid) }
        val cidChangedToOther = cid != lastObservedStepCid && requestedStep != null && requestedStep?.first != cid
        if (cid != lastObservedStepCid || step != null || loadFailed || cidChangedToOther) {
            SideEffect {
                lastObservedStepCid = cid
                if (step != null || loadFailed || cidChangedToOther) {
                    requestedStep = null
                }
            }
        }
        val bangumiMediaSwitchMotionState = rememberPlayerMediaSwitchMotionState(
            snapshot = bangumiSwitchSnapshot,
            isLandscapeWindow = isLandscapeWindow,
            isFullscreen = isFullscreen,
            isPortraitFullscreen = false,
            isInPipMode = features.isInPipMode,
            reducedMotion = reducedSwitchMotion,
            frameReady = videoFrameVisible && mediaReady,
            enabled = rememberVisualWorkActive() && !features.isAudioOnly && !loadFailed,
            preferVideoFrameWhenCoverUnchanged = useTextureSurface && !shouldRenderAnime4kPipeline,
        )
        val bangumiTabletopFullscreen = isFullscreen && !features.isInPipMode &&
            bangumiAdaptiveInfo.posture == AppFoldPosture.Tabletop
        val bangumiTabletopUpperModifier = remember(bangumiTabletopFullscreen, bangumiAdaptiveInfo) {
            Modifier.tabletopUpperViewportLayout(
                enabled = bangumiTabletopFullscreen,
                adaptiveInfo = bangumiAdaptiveInfo,
            )
        }
        BoxWithConstraints(
            modifier = bangumiTabletopUpperModifier
                .fillMaxSize()
                .then(pageBackdropCapture.videoModifier)
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            val density = LocalDensity.current
            PlayerSurfaceGlassLayer(pageBackdropCapture)
            val playerFrameViewport = remember(
                maxWidth,
                maxHeight,
                currentAspectRatio,
                density,
                videoSizeState,
            ) {
                with(density) {
                    resolveVideoViewportLayout(
                        containerWidth = maxWidth.roundToPx(),
                        containerHeight = maxHeight.roundToPx(),
                        aspectRatio = currentAspectRatio,
                        videoWidth = videoSizeState.first,
                        videoHeight = videoSizeState.second,
                    )
                }
            }
            // 平板分栏进出窗口内全屏通过 movableContentOf 迁移同一 PlayerView，不触发窗口旋转；
            // Android 14+ 下需同步刷新原生 PlayerView 与 SurfaceView 视口，避免画面停留在旧分栏尺寸。
            LaunchedEffect(
                playerViewRef,
                exoPlayer,
                playerFrameViewport,
                currentAspectRatio,
                videoSizeState,
                isFullscreen,
                shouldRenderAnime4kPipeline,
            ) {
                val view = playerViewRef ?: return@LaunchedEffect
                if (shouldRenderAnime4kPipeline) return@LaunchedEffect
                schedulePlayerViewViewportRefresh(
                    playerView = view,
                    resizeMode = currentAspectRatio.playerResizeMode,
                    expectedWidth = playerFrameViewport.width,
                    expectedHeight = playerFrameViewport.height,
                    videoWidth = videoSizeState.first,
                    videoHeight = videoSizeState.second,
                    force = true,
                )
            }
            com.android.purebilibili.core.ui.foldable.ReportActiveFoldableSurfaceView(
                active = !useTextureSurface || shouldRenderAnime4kPipeline,
            )
            // 镜像直出使用 TextureView；HDR 保留 SurfaceView 输出。
            key(useTextureSurface) {
                AndroidView(
                    factory = { ctx ->
                        android.util.Log.w("BangumiPlayer", "🎬 PlayerView FACTORY: creating new view, player=${exoPlayer.hashCode()}, isFullscreen=$isFullscreen")
                        val baseView = if (useTextureSurface) {
                            android.view.LayoutInflater.from(ctx).inflate(
                                com.android.purebilibili.R.layout.view_player_texture, null, false
                            ) as PlayerView
                        } else PlayerView(ctx)
                        baseView.apply {
                            if (!useTextureSurface) setEnableComposeSurfaceSyncWorkaround(true)
                            playerViewRef = this
                            // 普通直出必须显式绑定 player，否则未启用 Anime4K 时无视频输出
                            //（只有音频）。Anime4K 启用后由 VideoOutputRouter 主动解除本绑定并接管 surface。
                            player = exoPlayer
                            useController = false
                            keepScreenOn = keepPlaybackAwake
                            resizeMode = currentAspectRatio.playerResizeMode
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            setBackgroundColor(android.graphics.Color.BLACK)
                        }
                    },
                    update = { view ->
                        playerViewRef = view
                        view.keepScreenOn = keepPlaybackAwake
                        view.resizeMode = currentAspectRatio.playerResizeMode
                        val surfaceVisible = effectiveSharedSurfaceVisible && (!waitingForManualStart || useTextureSurface)
                        view.visibility = if (anime4kFrameVisible || !surfaceVisible) View.INVISIBLE else View.VISIBLE
                        view.alpha = if (surfaceVisible) 1f else 0f
                        view.videoSurfaceView?.alpha = if (surfaceVisible) 1f else 0f
                        // MediaSource/Player 变化后确保直出绑定仍与播放器同步；
                        // Anime4K 接管期间不抢回绑定，避免与路由争抢 Surface。
                        if (view.player !== exoPlayer && !shouldRenderAnime4kPipeline) {
                            view.player = exoPlayer
                        }
                    },
                    onRelease = { view ->
                        cancelPlayerViewViewportRefresh(view)
                        view.player = null
                        if (playerViewRef === view) playerViewRef = null
                    },
                    modifier = with(density) {
                        Modifier.requiredSize(
                            width = playerFrameViewport.width.toDp(),
                            height = playerFrameViewport.height.toDp()
                        ).playerMediaSwitchLayer(
                            state = bangumiMediaSwitchMotionState,
                            surfaceTransformSupportedProvider = {
                                useTextureSurface && !shouldRenderAnime4kPipeline
                            },
                            reducedMotionProvider = { reducedSwitchMotion },
                        ).graphicsLayer {
                            val zoomScale = zoomController.scaleState.floatValue
                            scaleX = zoomScale * (if (useTextureSurface && features.isFlippedHorizontal) -1f else 1f)
                            scaleY = zoomScale * (if (useTextureSurface && features.isFlippedVertical) -1f else 1f)
                            translationX = zoomController.panXState.floatValue
                            translationY = zoomController.panYState.floatValue
                        }
                    }
                )
            }

            if (shouldRenderAnime4kPipeline) {
                AndroidView(
                    factory = { ctx ->
                        Anime4KGLSurfaceView(ctx, initialConfig = anime4kConfig).apply {
                            anime4kSurfaceViewRef = this
                            onInputSurfaceChanged = { surface ->
                                anime4kInputSurface = surface
                                if (surface == null) anime4kDisplayedFirstFrame = false
                            }
                            onFirstFrameRendered = {
                                anime4kDisplayedFirstFrame = true
                            }
                            onPipelineError = { error ->
                                Logger.e("BangumiPlayer", "Anime4K 管线不可用，已回退原始视频输出", error)
                                anime4kPipelineFailed = true
                                anime4kInputSurface = null
                            }
                            updateConfig(anime4kConfig)
                            updateInputSize(videoSizeState.first, videoSizeState.second)
                            updateFlip(features.isFlippedHorizontal, features.isFlippedVertical)
                            updateDisplayScaleMode(currentAspectRatio.toAnime4KDisplayScaleMode())
                            visibility = View.VISIBLE
                        }
                    },
                    update = { surfaceView ->
                        anime4kSurfaceViewRef = surfaceView
                        surfaceView.onInputSurfaceChanged = { surface ->
                            anime4kInputSurface = surface
                            if (surface == null) anime4kDisplayedFirstFrame = false
                        }
                        surfaceView.onFirstFrameRendered = {
                            anime4kDisplayedFirstFrame = true
                        }
                        surfaceView.onPipelineError = { error ->
                            Logger.e("BangumiPlayer", "Anime4K 管线不可用，已回退原始视频输出", error)
                            anime4kPipelineFailed = true
                            anime4kInputSurface = null
                        }
                        surfaceView.updateConfig(anime4kConfig)
                        surfaceView.updateInputSize(videoSizeState.first, videoSizeState.second)
                        surfaceView.updateFlip(features.isFlippedHorizontal, features.isFlippedVertical)
                        surfaceView.updateDisplayScaleMode(currentAspectRatio.toAnime4KDisplayScaleMode())
                        val anime4kSurfaceVisible = effectiveSharedSurfaceVisible && !waitingForManualStart
                        surfaceView.visibility = if (anime4kSurfaceVisible) View.VISIBLE else View.INVISIBLE
                        surfaceView.alpha = if (anime4kSurfaceVisible) 1f else 0f
                    },
                    modifier = with(density) {
                        Modifier.requiredSize(
                            width = playerFrameViewport.width.toDp(),
                            height = playerFrameViewport.height.toDp()
                        ).graphicsLayer {
                            val zoomScale = zoomController.scaleState.floatValue
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = zoomController.panXState.floatValue
                            translationY = zoomController.panYState.floatValue
                        }
                    }
                )
            }
        }

        val coverLayerZIndex = resolveVideoPlayerCoverLayerZIndex(
            forceCoverDuringReturnAnimation = !videoFrameVisible,
            shouldKeepCoverForManualStart = waitingForManualStart,
        )
        BangumiPlaybackCover(
            coverUrl = coverUrl,
            visible = !features.isInPipMode && (features.isAudioOnly || !videoFrameVisible),
            fadeOnReveal = useTextureSurface && videoFrameVisible && !features.isAudioOnly,
            isFullscreen = isFullscreen,
            showPlayButton = waitingForManualStart && !manualStartPending &&
                effectiveSharedSurfaceVisible && !features.isInPipMode,
            showBackButton = waitingForManualStart && effectiveSharedSurfaceVisible && !features.isInPipMode,
            topControlsPaddingTop = topControlsPaddingTop,
            onBack = onBack,
            onPlay = { onManualStartPlay?.invoke() ?: playPlayerFromUserAction(exoPlayer) },
            statusBarBackdrop = statusBarBackdrop?.takeIf { it.enabled && it.targetCid == cid },
            mediaSwitchMotionState = bangumiMediaSwitchMotionState,
            reducedMotionProvider = { reducedSwitchMotion },
            modifier = bangumiTabletopUpperModifier
                .fillMaxSize()
                .then(pageBackdropCapture.coverModifier)
                .zIndex(coverLayerZIndex),
        )
        if (shouldShowBangumiDanmakuLayer) {
            BangumiDanmakuLayer(
                manager = danmakuManager,
                player = exoPlayer,
                isPlaying = isPlaying,
                isFullscreen = isFullscreen,
                surfaceVisible = videoFrameVisible,
                videoSurfaceView = playerViewRef?.videoSurfaceView,
                useTextureVideoSurface = useTextureSurface,
                anime4kActive = shouldRenderAnime4kPipeline,
                pageGlassSupported = pageGlassSupported,
                brightnessFactor = bangumiDanmakuBrightnessFactorState.value,
                modifier = bangumiTabletopUpperModifier
                    .fillMaxSize()
                    .then(pageBackdropCapture.danmakuModifier)
                    .padding(top = danmakuTopInset),
            )
        }

        // 详情页与全屏都显示当前手势反馈；悬停态锚定在上半屏避免压在水平折痕上。
        val showGestureIndicator = gestureMode != BangumiGestureMode.None
        val readyPageBackdrop = pageBackdropCapture.readyBackdrop
        val bangumiGestureMotionSpec = remember {
            com.android.purebilibili.feature.video.ui.section.resolveVideoGestureMotionSpec()
        }
        val bangumiUiLayoutPolicy = remember(maxWidth, maxHeight) {
            com.android.purebilibili.feature.video.ui.section.resolveVideoPlayerUiLayoutPolicy(
                widthDp = maxWidth.value.toInt(),
                windowHeightDp = maxHeight.value.toInt(),
            )
        }
        Box(modifier = bangumiTabletopUpperModifier.fillMaxSize()) {
            GestureLevelOverlayHost(
                visible = gestureMode == BangumiGestureMode.Brightness || gestureMode == BangumiGestureMode.Volume,
                mode = if (gestureMode == BangumiGestureMode.Brightness) VideoGestureMode.Brightness else VideoGestureMode.Volume,
                percentProvider = {
                    if (gestureMode == BangumiGestureMode.Brightness) {
                        currentBrightness.coerceIn(0f, 1f)
                    } else {
                        gestureValue
                    }
                },
                compact = !isFullscreen || bangumiTabletopFullscreen,
                glassBackdrop = readyPageBackdrop.takeIf { pageGlassSupported },
                gestureGlassVisible = pageBackdropCapture.gestureGlassVisible.takeIf { pageGlassSupported },
                glassEnabled = com.android.purebilibili.feature.video.ui.section.resolvePlayerGestureLevelGlassEnabled(
                    playerGlassEnabled = LocalAppThemeConfig.current.playerGlassEnabled,
                    isInPipMode = features.isInPipMode,
                ),
            )
            CompositionLocalProvider(LocalPlayerFeedbackCapture provides pageBackdropCapture) {
                TwoFingerSpeedFeedbackOverlay(
                    visible = isFullscreen && !isScreenLocked && !waitingForManualStart && twoFingerSpeedFeedbackVisible,
                    speed = twoFingerSpeedFeedback,
                    mode = twoFingerSpeedMode,
                )
            }
            com.android.purebilibili.feature.video.ui.section.PlayerSpeedLockZones(
                visible = playerInteractionSettings.longPressSpeedLockEnabled &&
                    longPressSpeedState.isLongPressing &&
                    !longPressSpeedState.longPressSpeedLocked &&
                    !isScreenLocked &&
                    !features.isInPipMode,
                longPressSpeedLockSensitivity = com.android.purebilibili.feature.video.ui.section
                    .resolveLongPressSpeedLockSensitivityPolicy(isFullscreen = isFullscreen),
                gestureMotionSpec = bangumiGestureMotionSpec,
                modifier = Modifier.matchParentSize(),
            )
            CompositionLocalProvider(
                LocalPlayerFeedbackCapture provides pageBackdropCapture,
                LocalPlayerPageBackdrop provides readyPageBackdrop,
            ) {
                com.android.purebilibili.feature.video.ui.section.PlayerLongPressSpeedHint(
                    visible = (longPressSpeedState.isLongPressing || longPressSpeedState.longPressSpeedLocked) &&
                        !isScreenLocked &&
                        !features.isInPipMode &&
                        !playerInteractionSettings.longPressSpeedHintHidden &&
                        !longPressSpeedState.hintDismissed,
                    longPressSpeedLocked = longPressSpeedState.longPressSpeedLocked,
                    effectiveLongPressSpeed = longPressSpeedState.effectiveLongPressSpeed,
                    longPressSpeedHintScale = playerInteractionSettings.longPressSpeedHintScale,
                    longPressSpeedHintAlpha = playerInteractionSettings.longPressSpeedHintAlpha,
                    longPressSpeedHintCloseEnabled = playerInteractionSettings.longPressSpeedHintCloseEnabled ||
                        longPressSpeedState.longPressSpeedLocked,
                    gestureMotionSpec = bangumiGestureMotionSpec,
                    slideMode = playerInteractionSettings.longPressSpeedSlideMode,
                    isSlidingSpeed = longPressSpeedState.slideSession.isSlidingSpeed,
                    hintStyle = playerInteractionSettings.longPressSpeedHintStyle,
                    longPressSpeedLockEnabled = playerInteractionSettings.longPressSpeedLockEnabled,
                    isLongPressing = longPressSpeedState.isLongPressing,
                    onDismiss = {
                        if (longPressSpeedState.longPressSpeedLocked) {
                            longPressSpeedState.unlockLockedSpeed()
                            if (playerInteractionSettings.longPressSpeedLockFeedbackEnabled) {
                                latestOnShowMessage(context.getString(com.android.purebilibili.R.string.w10v_speed_unlocked))
                            }
                        } else {
                            longPressSpeedState.hintDismissed = true
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = (topControlsPaddingTop + 12.dp).coerceAtLeast(16.dp)),
                )
            }
            com.android.purebilibili.feature.video.ui.section.PlayerSeekFeedback(
                visible = doubleTapSeekFeedbackVisible && !isScreenLocked && !features.isInPipMode,
                seekFeedbackText = doubleTapSeekFeedbackText,
                uiLayoutPolicy = bangumiUiLayoutPolicy,
                modifier = Modifier.align(Alignment.Center),
                generation = doubleTapSeekFeedbackGeneration,
            )
            com.android.purebilibili.feature.video.ui.section.PlayerRestorePictureButton(
                visible = showControls && !isScreenLocked && !waitingForManualStart && !features.isInPipMode,
                scaleProvider = { zoomController.scaleState.floatValue },
                showScaleBadge = playerInteractionSettings.pinchZoomSnapAndBadgeEnabled,
                uiLayoutPolicy = bangumiUiLayoutPolicy,
                onRestore = { zoomController.reset() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bangumiUiLayoutPolicy.restoreButtonBottomOffsetDp.dp),
            )
        }
        if (showGestureIndicator && gestureMode == BangumiGestureMode.Seek) {
            CompositionLocalProvider(
                LocalPlayerFeedbackCapture provides pageBackdropCapture,
                LocalPlayerPageBackdrop provides readyPageBackdrop,
            ) {
                // 与普通视频一致：预览气泡展示目标时间与相对起点的时间增量；
                // 无缩略图时使用简版气泡，同样带增量文本。
                if (videoshotData?.isValid == true) {
                    com.android.purebilibili.feature.video.ui.components.SeekPreviewBubble(
                        videoshotData = videoshotData,
                        targetPositionMs = seekPreviewPosition,
                        currentPositionMs = seekGestureStartPosition,
                        durationMs = duration,
                        offsetX = 0f,
                        containerWidth = 0f,
                        placement = com.android.purebilibili.feature.video.ui.components.SeekPreviewBubblePlacement.Centered,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    com.android.purebilibili.feature.video.ui.components.SeekPreviewBubbleSimple(
                        targetPositionMs = seekPreviewPosition,
                        currentPositionMs = seekGestureStartPosition,
                        offsetX = 0f,
                        containerWidth = 0f,
                        placement = com.android.purebilibili.feature.video.ui.components.SeekPreviewBubblePlacement.Centered,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }

        val nextEpLabel = stringResource(R.string.w12_next_ep)
        NextWatchOverlay(
            player = exoPlayer,
            mediaKey = "bangumi:$epId:$cid",
            eligible = !features.isInPipMode && !showControls && !isScreenLocked && !showGestureIndicator &&
                exoPlayer.repeatMode != androidx.media3.common.Player.REPEAT_MODE_ONE,
            resolve = {
                pages.getOrNull(currentPageIndex + 1)?.let { next ->
                    com.android.purebilibili.feature.video.playback.next.NextWatchSuggestion(
                        bvid, cid, bvid, next.cid, next.part, coverUrl, nextEpLabel, pageIndex = currentPageIndex + 1
                    )
                }
            },
            play = { target ->
                val index = target.pageIndex
                if (index != null && target.sourceCid == cid && target.sourceBvid == bvid && index == currentPageIndex + 1 &&
                    pages.getOrNull(index)?.cid == target.cid) {
                    onPageSelect(index)
                    true
                } else false
            },
            fallbackFromCountdown = true,
        )

        if (!features.isInPipMode && !features.isAudioOnly && videoFrameVisible) {
            Box(Modifier.fillMaxSize().then(pageBackdropCapture.subtitlesModifier)) {
                BangumiSubtitleOverlay(exoPlayer, features.subtitle, showControls, isFullscreen, playerViewRef?.height ?: 0)
            }
        }
        val bangumiDensity = LocalDensity.current
        val bangumiTabletopPolicy = if (bangumiTabletopFullscreen) {
            com.android.purebilibili.core.util.resolvePlayerTabletopLayoutPolicy(
                foldPosture = bangumiAdaptiveInfo.posture,
                hingeOrientation = bangumiAdaptiveInfo.foldingFeature.hingeOrientation,
                hingeTopPx = bangumiAdaptiveInfo.foldingFeature.hingeBounds?.top,
                hingeBottomPx = bangumiAdaptiveInfo.foldingFeature.hingeBounds?.bottom,
                windowWidthPx = constraints.maxWidth,
                windowHeightPx = constraints.maxHeight,
                density = bangumiDensity.density,
            )
        } else null
        val bangumiTabletopOverlayHeightDp = bangumiTabletopPolicy?.videoHostHeightDp?.dp
        val bangumiTabletopLowerControlTopDp = bangumiTabletopPolicy?.lowerControlTopDp?.dp
        CompositionLocalProvider(
            com.android.purebilibili.core.util.LocalTabletopVideoHostHeightDp provides bangumiTabletopOverlayHeightDp,
            com.android.purebilibili.core.util.LocalTabletopLowerControlTopDp provides bangumiTabletopLowerControlTopDp,
            com.android.purebilibili.feature.video.ui.overlay.LocalPlayerLevelGestureActive provides
                (gestureMode == BangumiGestureMode.Brightness || gestureMode == BangumiGestureMode.Volume),
            LocalPlayerFeedbackCapture provides pageBackdropCapture,
            LocalPlayerPageBackdrop provides readyPageBackdrop,
            LocalTabletopDetailControls provides LocalTabletopDetailControls.current?.takeIf {
                mediaReady && !waitingForManualStart && !manualStartPending && !features.isInPipMode
            },
        ) {
        val captureAndShareScreenshot = com.android.purebilibili.feature.video.ui.components.rememberVideoScreenshotAction()
        com.android.purebilibili.feature.video.ui.section.BasicDesktopPlayerContextMenu(
            pointerState = bangumiDesktopPointerState,
            isPlaying = isPlaying,
            isFullscreen = isFullscreen,
            danmakuEnabled = danmakuEnabled,
            onTogglePlayPause = { togglePlayerPlaybackFromUserAction(exoPlayer) },
            onToggleFullscreen = onToggleFullscreen,
            onToggleDanmaku = onDanmakuToggle,
            seekStepSeconds = 10,
            onSeekRelative = { deltaMs ->
                val durationLimit = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, durationLimit)
                com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction(exoPlayer, target)
                danmakuManager.seekTo(target)
            },
            onScreenshotClick = playerViewRef?.let { view ->
                {
                    captureAndShareScreenshot(
                        view,
                        exoPlayer.videoSize.width,
                        exoPlayer.videoSize.height,
                        title,
                    )
                }
            },
            copyLinkLabel = title,
            copyLinkUrlProvider = {
                when {
                    epId > 0L -> "https://www.bilibili.com/bangumi/play/ep$epId"
                    seasonId > 0L -> "https://www.bilibili.com/bangumi/play/ss$seasonId"
                    bvid.isNotBlank() -> "https://www.bilibili.com/video/$bvid"
                    else -> null
                }
            },
            onCopyLinkFeedback = onShowMessage,
        )
        BangumiPlayerOverlayHost(
            gestureSeekPositionProvider = {
                seekPreviewPosition.takeIf { gestureMode == BangumiGestureMode.Seek }
            },
            viewportWidthDp = maxWidth.value.toInt(),
            player = exoPlayer,
            danmakuManager = danmakuManager,
            features = features.copy(
                isFlippedHorizontal = features.isFlippedHorizontal && !requiresHdrSurface,
                isFlippedVertical = features.isFlippedVertical && !requiresHdrSurface,
                onFlipHorizontal = {
                    if (requiresHdrSurface) onShowMessage(context.getString(R.string.w12_pgm_hdr_mirror_unsupported))
                    else features.onFlipHorizontal()
                },
                onFlipVertical = {
                    if (requiresHdrSurface) onShowMessage(context.getString(R.string.w12_pgm_hdr_flip_unsupported))
                    else features.onFlipVertical()
                },
            ),
            seasonId = seasonId,
            epId = epId,
            title = title,
            subtitle = subtitle,
            bvid = bvid,
            aid = aid,
            cid = cid,
            videoshotData = videoshotData,
            coverUrl = coverUrl,
            currentVideoUrl = currentVideoUrl,
            currentAudioUrl = currentAudioUrl,
            debugInfo = debugInfo,
            isVisible = shouldShowBangumiPlayerControls(
                showControls = showControls,
                waitingForManualStart = waitingForManualStart,
                mediaReady = mediaReady,
                gestureActive = gestureMode != BangumiGestureMode.None,
                isInPipMode = features.isInPipMode,
            ),
            onToggleVisible = { showControls = !showControls },
            isFullscreen = isFullscreen,
            isScreenLocked = isScreenLocked,
            onLockToggle = { isScreenLocked = !isScreenLocked },
            currentQuality = currentQuality,
            acceptQuality = acceptQuality,
            acceptDescription = acceptDescription,
            isLoggedIn = isLoggedIn,
            isVip = isVip,
            onQualityChange = onQualityChange,
            requestedAudioQuality = requestedAudioQuality,
            selectedAudioQuality = selectedAudioQuality,
            availableAudioQualities = availableAudioQualities,
            onAudioQualityChange = onAudioQualityChange,
            onPlaybackSpeedChange = { speed ->
                longPressSpeedState.unlockWithoutRestore()
                onSpeedChange(speed)
            },
            onBack = onBack,
            onToggleFullscreen = onToggleFullscreen,
            danmakuEnabled = danmakuEnabled,
            onDanmakuToggle = onDanmakuToggle,
            danmakuOpacity = danmakuOpacity,
            danmakuFontScale = danmakuFontScale,
            danmakuSpeed = danmakuSpeed,
            danmakuDisplayArea = danmakuDisplayArea,
            danmakuMergeDuplicates = danmakuMergeDuplicates,
            danmakuDuplicateMergeWindowMs = danmakuDuplicateMergeWindowMs,
            danmakuDuplicateMergeCountThreshold = danmakuDuplicateMergeCountThreshold,
            onDanmakuOpacityChange = onDanmakuOpacityChange,
            onDanmakuFontScaleChange = onDanmakuFontScaleChange,
            onDanmakuSpeedChange = onDanmakuSpeedChange,
            onDanmakuDisplayAreaChange = onDanmakuDisplayAreaChange,
            onDanmakuMergeDuplicatesChange = onDanmakuMergeDuplicatesChange,
            onDanmakuDuplicateMergeWindowMsChange = onDanmakuDuplicateMergeWindowMsChange,
            onDanmakuDuplicateMergeCountThresholdChange = onDanmakuDuplicateMergeCountThresholdChange,
            currentAspectRatio = currentAspectRatio,
            onAspectRatioChange = { currentAspectRatio = it },
            pages = pages,
            currentPageIndex = currentPageIndex,
            onPageSelect = onPageSelect,
            onPageStep = { index, forward ->
                requestedStep = pages.getOrNull(index)?.cid?.let { it to forward }
                onPageSelect(index)
            },
            isLiked = isLiked,
            likeStatusKnown = likeStatusKnown,
            coinCount = coinCount,
            onToggleLike = onToggleLike,
            onCoin = onCoin,
            onCaptureScreenshot = {
                val playerView = playerViewRef
                if (playerView == null) {
                    onShowMessage(context.getString(R.string.w12_screenshot_failed_retry))
                    return@BangumiPlayerOverlayHost
                }
                captureAndShareScreenshot(playerView, exoPlayer.videoSize.width, exoPlayer.videoSize.height,
                    subtitle.ifBlank { title.ifBlank { "bangumi" } })
            },
            onReloadVideo = onReloadVideo,
            anime4kEnabled = videoEnhancementEnabled,
            anime4kAvailable = anime4kGlesAvailable,
            anime4kBypassReason = anime4kBypassReason,
            videoEnhancementAlgorithm = anime4kConfig.algorithm,
            anime4kPreset = anime4kConfig.preset,
            fsrSharpness = anime4kConfig.fsrSharpness,
            onAnime4kToggle = { enabled ->
                anime4kPipelineFailed = false
                videoEnhancementSessionOverride = enabled
                scope.launch {
                    if (enabled && anime4kPluginInfo?.enabled != true) {
                        PluginManager.setEnabled(BuiltinPluginIds.VIDEO_ENHANCEMENT, true)
                    }
                    anime4kPlugin?.rememberCurrentVideoEnabled(enabled)
                }
            },
            onVideoEnhancementAlgorithmChange = { algorithm ->
                anime4kPlugin?.setAlgorithm(algorithm)
            },
            onAnime4kPresetChange = { preset ->
                anime4kPlugin?.setPreset(preset)
            },
            onFsrSharpnessChange = { sharpness ->
                anime4kPlugin?.setFsrSharpness(sharpness)
            },
            onShowMessage = onShowMessage
        )

        if (!features.isInPipMode) {
            val decoderContext = androidx.compose.ui.platform.LocalContext.current
            val decoderState by remember(exoPlayer) {
                com.android.purebilibili.core.player.VideoDecoderDiagnostics.observe(exoPlayer)
            }.collectAsStateWithLifecycle()
            val effectiveBangumiDebugInfo = remember(decoderContext, debugInfo, decoderState) {
                debugInfo.copy(
                    videoDecoder = decoderState.decoderName.ifBlank { debugInfo.videoDecoder },
                    videoDecoderType = decoderState.kind.localizedLabel(decoderContext),
                    videoDecoderPreference = decoderState.preference,
                    videoDecoderFallbackReason = decoderState.fallbackReason,
                    videoDecoderDropWarning = decoderState.dropRateWarning,
                )
            }
            var bangumiSoftwareOverloadVisible by remember(seasonId, epId, cid) { mutableStateOf(false) }
            val bangumiBannerTopPadding = if (isFullscreen) 56.dp else 44.dp
            val bangumiUseGlass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.playerGlassEnabled &&
                com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop.current != null
            com.android.purebilibili.feature.video.ui.overlay.SoftwareDecodeOverloadOverlayHost(
                bvid = bvid.ifBlank { "bangumi:$seasonId:$epId" },
                cid = cid.takeIf { it > 0L } ?: epId,
                debugInfo = effectiveBangumiDebugInfo,
                currentQuality = currentQuality,
                qualityIds = acceptQuality,
                qualityLabels = acceptDescription,
                switchableQualityIds = emptyList(),
                isScreenLocked = isScreenLocked,
                suppressTransientOverlays = false,
                onQualitySelected = { index ->
                    acceptQuality.getOrNull(index)?.let(onQualityChange)
                },
                onReloadVideo = onReloadVideo,
                useGlass = bangumiUseGlass,
                onVisibilityChanged = { bangumiSoftwareOverloadVisible = it },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = bangumiBannerTopPadding, start = 12.dp, end = 12.dp),
            )
            com.android.purebilibili.feature.video.ui.overlay.WeakNetworkDegradeOverlayHost(
                player = exoPlayer,
                mediaKey = "bangumi:$seasonId:$epId:$cid",
                currentQuality = currentQuality,
                qualityIds = acceptQuality,
                qualityLabels = acceptDescription,
                isScreenLocked = isScreenLocked,
                suppressedByHigherPriorityBanner = bangumiSoftwareOverloadVisible,
                isBufferingSuppressed = gestureMode == BangumiGestureMode.Seek,
                onSelectLowerQuality = { target -> onQualityChange(target.qualityId) },
                useGlass = bangumiUseGlass,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = bangumiBannerTopPadding, start = 12.dp, end = 12.dp),
            )
        }

        }
        // 空降助手跳过按钮 (位置调整到进度条上方)
        SponsorSkipButton(
            segment = sponsorSegment,
            visible = showSponsorSkipButton,
            onSkip = onSponsorSkip,
            onDismiss = onSponsorDismiss,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 60.dp, end = 16.dp)  //  向上偏移避免与进度条重叠
        )
    }
}

@Composable
private fun BangumiPlaybackCover(
    coverUrl: String,
    visible: Boolean,
    fadeOnReveal: Boolean,
    isFullscreen: Boolean,
    showPlayButton: Boolean,
    showBackButton: Boolean,
    topControlsPaddingTop: Dp,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    statusBarBackdrop: InlineVideoStatusBarState?,
    mediaSwitchMotionState: PlayerMediaSwitchMotionState? = null,
    reducedMotionProvider: () -> Boolean = { false },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reducedMotion = !LocalComponentMotionEnabled.current ||
        com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
    val revealDuration = resolveVideoPlayerRevealMotionSpec(reducedMotion).surfaceRevealDurationMillis
    val coverAlpha = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (!visible && fadeOnReveal) continuityTween(revealDuration) else snap(),
        label = "bangumiCoverAlpha",
    )
    val resolvedCoverUrl = remember(coverUrl) {
        if (coverUrl.isBlank()) "" else FormatUtils.resolveVideoCoverUrl(coverUrl, useLowQuality = false)
    }
    val coverRequest = remember(context, resolvedCoverUrl) {
        if (resolvedCoverUrl.isBlank()) {
            null
        } else {
            coil3.request.ImageRequest.Builder(context)
                .data(resolvedCoverUrl)
                .suppressGlobalImagePlaceholder()
                .crossfade(false)
                .build()
        }
    }
    Box(
        modifier
            .clipToBounds()
            .graphicsLayer { alpha = coverAlpha.value }
            .background(Color.Black)
            .clickable(enabled = visible && showPlayButton, onClick = onPlay)
    ) {
        // 保留已加载的封面，返回手势再次隐藏播放面时可以立即显示；
        // 封面未就绪时保持纯黑底，禁用全局小电视占位图以免待播/加载期闪现占位样式。
        val decoded = remember(coverRequest) { mutableStateOf(false) }
        if (visible && decoded.value && mediaSwitchMotionState != null) {
            SideEffect { mediaSwitchMotionState.onCoverReady() }
        }
        if (coverRequest != null) {
            PageAwareAsyncImage(
                model = coverRequest,
                contentDescription = null,
                colorFilter = rememberContentImageDimFilter(),
                contentScale = if (isFullscreen) ContentScale.Fit else ContentScale.Crop,
                onSuccess = { success ->
                    decoded.value = true
                    if (visible) mediaSwitchMotionState?.onCoverReady()
                    if (statusBarBackdrop != null) {
                        val bitmap = (success.result.image as? BitmapImage)?.bitmap
                        if (bitmap != null) statusBarBackdrop.coverImage.value = InlineStatusBarImage(bitmap.asImageBitmap())
                    }
                },
                modifier = Modifier
                    .matchParentSize()
                    .then(
                        mediaSwitchMotionState?.let { switchState ->
                            Modifier.playerMediaSwitchLayer(
                                state = switchState,
                                surfaceTransformSupportedProvider = { true },
                                reducedMotionProvider = reducedMotionProvider,
                            )
                        } ?: Modifier,
                    ),
            )
        }
        if (showPlayButton) {
            ManualStartCoverPlayButton(onPlay = onPlay)
        }
        if (showBackButton) {
            AppIconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 8.dp, top = topControlsPaddingTop + 4.dp)
                    .background(Color.Black.copy(alpha = 0.36f), CircleShape),
            ) {
                AppIcon(
                    imageVector = rememberAppBackIcon(),
                    contentDescription = stringResource(R.string.w12_back),
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun BangumiDanmakuLayer(
    manager: DanmakuManager,
    player: ExoPlayer,
    isPlaying: Boolean,
    isFullscreen: Boolean,
    surfaceVisible: Boolean,
    videoSurfaceView: View?,
    useTextureVideoSurface: Boolean,
    anime4kActive: Boolean,
    pageGlassSupported: Boolean,
    brightnessFactor: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val navigationTransitionScope = LocalVideoDetailNavigationTransitionScope.current
    val keepDanmakuForReturn = navigationTransitionScope?.let {
        shouldKeepPlayerDanmakuWorkForReturn(it.gestureActive, it.isRemoving)
    } == true
    val renderWorkActive = rememberDanmakuRenderWorkActive(isInPipMode = false) || keepDanmakuForReturn
    val renderingPaused = !surfaceVisible || !renderWorkActive
    val useIndependentSurface = shouldUseIndependentDanmakuSurface(
        useTextureVideoSurface = useTextureVideoSurface,
        anime4kActive = anime4kActive,
        isInPipMode = false,
        exposesLetterboxOutsideVideo = isFullscreen,
    )
    val targetFrameRateHz = rememberPlayerDanmakuTargetFrameRateHz(
        danmakuRenderLoad = manager.danmakuRenderLoad,
        player = player,
        isPlaying = isPlaying && !renderingPaused,
        videoSurfaceView = videoSurfaceView,
    )
    val viewportModifier = if (pageGlassSupported && useTextureVideoSurface) modifier.graphicsLayer() else modifier
    DanmakuViewportHost(viewportModifier) { viewport ->
        VideoDanmakuRenderSurface(
            manager = manager,
            viewport = viewport,
            useFullscreenTextSize = isFullscreen,
            renderingPaused = renderingPaused,
            preserveFrameOnPause = surfaceVisible,
            brightnessFactor = brightnessFactor,
            useIndependentSurface = useIndependentSurface,
            surfaceVisible = surfaceVisible,
            targetFrameRateHz = targetFrameRateHz,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * 可拖动的迷你进度条（竖屏模式） - 紧凑样式
 */
@Composable
fun BangumiMiniProgressBar(
    player: ExoPlayer,
    modifier: Modifier = Modifier
) {
    var progress by remember { mutableFloatStateOf(0f) }
    var bufferedProgress by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }
    val progressSamplingActive = com.android.purebilibili.feature.video.ui.overlay.rememberPlayerProgressSamplingActive()

    // 仅在前台活跃可见时按播放状态采样进度，避免退后台或暂停期空转。
    LaunchedEffect(player, progressSamplingActive) {
        if (!progressSamplingActive) return@LaunchedEffect
        com.android.purebilibili.feature.video.ui.overlay.observeVideoPlayerProgress(
            player = player,
            videoDuration = player.duration.coerceAtLeast(0L),
            pollingIntervalMs = 200L,
        ) { snapshot ->
            if (snapshot.duration > 0L && !isDragging) {
                progress = (snapshot.current.toFloat() / snapshot.duration).coerceIn(0f, 1f)
                bufferedProgress = (snapshot.buffered.toFloat() / snapshot.duration).coerceIn(0f, 1f)
            }
        }
    }

    val trackColor = MediaContrastPalette.Track
    val bufferedColor = Color.White.copy(alpha = 0.3f)
    val accentColor = AppContentColors.accent()
    Box(
        modifier = modifier
            .height(12.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                    val seekPosition = (fraction * player.duration).toLong()
                    player.seekTo(seekPosition)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragProgress = (offset.x / size.width).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        val seekPosition = (dragProgress * player.duration).toLong()
                        player.seekTo(seekPosition)
                        isDragging = false
                    },
                    onDragCancel = { isDragging = false },
                    onDrag = { _, dragAmount ->
                        dragProgress = (dragProgress + dragAmount.x / size.width).coerceIn(0f, 1f)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // 延后到绘制阶段读取进度，避免 5Hz 重组与 fillMaxWidth 重排。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .drawBehind {
                    drawRect(color = trackColor)
                    val bufferedFraction = bufferedProgress.coerceIn(0f, 1f)
                    if (bufferedFraction > 0f) {
                        drawRect(
                            color = bufferedColor,
                            size = size.copy(width = size.width * bufferedFraction),
                        )
                    }
                    val playedFraction = (if (isDragging) dragProgress else progress).coerceIn(0f, 1f)
                    if (playedFraction > 0f) {
                        drawRect(
                            color = accentColor,
                            size = size.copy(width = size.width * playedFraction),
                        )
                    }
                }
        )
    }
}

/**
 * 番剧画质选择菜单
 */
@Composable
fun BangumiQualityMenu(
    qualities: List<String>,
    qualityIds: List<Int>,
    currentQualityId: Int,
    onQualitySelected: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val vipTag = stringResource(R.string.w12_vip)
    fun getQualityTag(qn: Int): String? {
        return when (qn) {
            127, 126, 125, 120, 116, 112 -> vipTag
            else -> null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        AppSurface(
            modifier = Modifier
                .widthIn(min = 200.dp, max = 280.dp)
                .clip(AppShapes.container(ContainerLevel.Card))
                .clickable(enabled = false) {},
            color = AppSurfaceTokens.cardContainer(),
            shape = AppShapes.container(ContainerLevel.Card),
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                AppText(
                    text = stringResource(R.string.w12_quality_select),
                    color = AppContentColors.primaryText(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
                AppHorizontalDivider(color = AppSurfaceTokens.divider())

                qualities.forEachIndexed { index, quality ->
                    val qn = qualityIds.getOrNull(index) ?: 0
                    val isSelected = qn == currentQualityId
                    val tag = getQualityTag(qn)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onQualitySelected(qn) }
                            .background(if (isSelected) AppContentColors.accent().copy(alpha = 0.15f) else Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppText(
                            text = quality,
                            color = if (isSelected) AppContentColors.link() else AppContentColors.primaryText(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )

                        if (tag != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppSurface(
                                color = AppContentColors.accent(),
                                shape = AppShapes.container(ContainerLevel.Tag)
                            ) {
                                AppText(
                                    text = tag,
                                    color = AppContentColors.onAccent(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        if (isSelected) {
                            AppIcon(
                                Icons.Outlined.Check,
                                contentDescription = null,
                                tint = AppContentColors.accent(),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 *  [优化] 细进度条组件 - 参考普通视频播放器的 VideoProgressBar 样式
 * 3dp 高度的细进度条，带圆角和可拖动的圆点滑块
 */
@Composable
fun BangumiSlimProgressBar(
    progress: Float,
    onProgressChange: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var tempProgress by remember { mutableFloatStateOf(progress) }
    val primaryColor = AppContentColors.accent()

    // 同步外部进度
    LaunchedEffect(progress) {
        if (!isDragging) {
            tempProgress = progress
        }
    }

    val displayProgress = if (isDragging) tempProgress else progress

    Box(
        modifier = modifier
            .height(48.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val newProgress = (offset.x / size.width).coerceIn(0f, 1f)
                    onProgressChange(newProgress)
                    onSeekFinished()
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        tempProgress = (offset.x / size.width).coerceIn(0f, 1f)
                        onProgressChange(tempProgress)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        tempProgress = (change.position.x / size.width).coerceIn(0f, 1f)
                        onProgressChange(tempProgress)
                    },
                    onDragEnd = {
                        isDragging = false
                        onSeekFinished()
                    },
                    onDragCancel = {
                        isDragging = false
                        tempProgress = progress
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // 背景轨道
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Color.White.copy(alpha = 0.3f), AppShapes.container(ContainerLevel.Micro))
        )

        // 当前进度
        Box(
            modifier = Modifier
                .fillMaxWidth(displayProgress.coerceIn(0f, 1f))
                .height(3.dp)
                .background(primaryColor, AppShapes.container(ContainerLevel.Micro))
        )

        // 滑块（圆点）- 拖动时放大
        Box(
            modifier = Modifier
                .fillMaxWidth(displayProgress.coerceIn(0f, 1f))
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(if (isDragging) 16.dp else 12.dp)
                    .offset { IntOffset(x = (if (isDragging) 8.dp else 6.dp).roundToPx(), y = 0) }
                    .background(primaryColor, androidx.compose.foundation.shape.CircleShape)
            )
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun BindBangumiVideoOutput(
    exoPlayer: ExoPlayer,
    epId: Long,
    cid: Long,
    useTextureSurface: Boolean,
    onFormat: (Format) -> Unit,
    onFirstFrame: () -> Unit,
    onSize: (Pair<Int, Int>) -> Unit,
) {
    DisposableEffect(exoPlayer, epId, cid, useTextureSurface) {
        val analyticsListener = object : AnalyticsListener {
            override fun onVideoInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
            ) {
                onFormat(format)
            }
        }
        val playerListener = object : Player.Listener {
            override fun onRenderedFirstFrame() { onFirstFrame() }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                onSize(videoSize.width to videoSize.height)
            }
        }
        exoPlayer.addAnalyticsListener(analyticsListener)
        exoPlayer.addListener(playerListener)
        onDispose {
            exoPlayer.removeAnalyticsListener(analyticsListener)
            exoPlayer.removeListener(playerListener)
        }
    }
}

@Stable
private class BangumiLongPressSpeedState(
    private val exoPlayer: ExoPlayer,
    initialSpeed: Float,
) {
    var isLongPressing by mutableStateOf(false)
    var longPressSpeedLocked by mutableStateOf(false)
    var effectiveLongPressSpeed by mutableFloatStateOf(initialSpeed)
    var hintDismissed by mutableStateOf(false)
    var originalParameters: androidx.media3.common.PlaybackParameters? = null
    val slideSession = com.android.purebilibili.feature.video.ui.section.LongPressSlideSpeedSessionState(
        initialSpeed = initialSpeed,
        initialObservedSpeed = exoPlayer.playbackParameters.speed,
    )

    fun startGesture(requestedSpeed: Float, requestedAudioQuality: Int, nowMs: Long) {
        if (!longPressSpeedLocked) {
            originalParameters = exoPlayer.playbackParameters
            val applied = resolveLongPressPlaybackParameters(
                requestedSpeed = requestedSpeed,
                currentAudioQuality = requestedAudioQuality,
            )
            effectiveLongPressSpeed = applied.speed
            exoPlayer.playbackParameters = applied
        }
        slideSession.onLongPressStart(effectiveLongPressSpeed, nowMs)
        hintDismissed = false
        isLongPressing = true
    }

    fun finishGesture() {
        if (!isLongPressing && originalParameters == null) return
        val restoredSpeed = if (!longPressSpeedLocked) {
            originalParameters?.let {
                exoPlayer.playbackParameters = it
                it.speed
            }.also {
                originalParameters = null
            }
        } else {
            null
        }
        isLongPressing = false
        slideSession.onLongPressEnd(restoredSpeed = restoredSpeed)
    }

    fun unlockLockedSpeed() {
        longPressSpeedLocked = false
        val restoredSpeed = originalParameters?.let {
            exoPlayer.playbackParameters = it
            it.speed
        }
        originalParameters = null
        isLongPressing = false
        hintDismissed = false
        slideSession.onLongPressEnd(restoredSpeed = restoredSpeed)
    }

    fun unlockWithoutRestore() {
        longPressSpeedLocked = false
        originalParameters = null
        isLongPressing = false
        slideSession.onLongPressEnd()
    }
}

@Composable
private fun rememberBangumiLongPressSpeedState(
    exoPlayer: ExoPlayer,
    playbackIdentity: Any?,
    isScreenLocked: Boolean,
    requestedAudioQuality: Int,
    playerInteractionSettings: com.android.purebilibili.core.store.PlayerInteractionSettings,
): BangumiLongPressSpeedState {
    val state = remember(exoPlayer) {
        BangumiLongPressSpeedState(
            exoPlayer = exoPlayer,
            initialSpeed = playerInteractionSettings.longPressSpeed,
        )
    }
    LaunchedEffect(playbackIdentity) {
        if (state.isLongPressing || state.longPressSpeedLocked) {
            state.unlockLockedSpeed()
        }
    }
    LaunchedEffect(playerInteractionSettings.longPressSpeedLockEnabled, isScreenLocked) {
        if ((!playerInteractionSettings.longPressSpeedLockEnabled || isScreenLocked) &&
            (state.isLongPressing || state.longPressSpeedLocked)
        ) {
            state.unlockLockedSpeed()
        }
    }
    LaunchedEffect(
        state.isLongPressing,
        state.longPressSpeedLocked,
        playerInteractionSettings.longPressSpeedSlideMode,
        state.effectiveLongPressSpeed,
        requestedAudioQuality,
    ) {
        if (
            state.isLongPressing &&
            !state.longPressSpeedLocked &&
            playerInteractionSettings.longPressSpeedSlideMode ==
                com.android.purebilibili.core.store.LongPressSpeedSlideMode.CONTINUOUS &&
            kotlin.math.abs(state.effectiveLongPressSpeed - state.slideSession.lastAppliedSpeed) > 0.001f
        ) {
            kotlinx.coroutines.delay(
                com.android.purebilibili.feature.video.ui.section.LONG_PRESS_CONTINUOUS_SPEED_APPLY_THROTTLE_MS
            )
            if (
                state.isLongPressing &&
                !state.longPressSpeedLocked &&
                kotlin.math.abs(state.effectiveLongPressSpeed - state.slideSession.lastAppliedSpeed) > 0.001f
            ) {
                val applied = resolveLongPressPlaybackParameters(
                    requestedSpeed = state.effectiveLongPressSpeed,
                    currentAudioQuality = requestedAudioQuality,
                )
                exoPlayer.playbackParameters = applied
                state.slideSession.lastAppliedSpeed = applied.speed
                state.slideSession.lastAppliedAtMs = SystemClock.elapsedRealtime()
            }
        }
    }
    DisposableEffect(state) {
        onDispose {
            if (state.isLongPressing || state.longPressSpeedLocked) {
                state.unlockLockedSpeed()
            }
        }
    }
    return state
}

@Composable
private fun rememberBangumiTapGestures(
    exoPlayer: ExoPlayer,
    danmakuManager: com.android.purebilibili.feature.video.danmaku.DanmakuManager,
    longPressState: BangumiLongPressSpeedState,
    isFullscreen: Boolean,
    isScreenLocked: Boolean,
    isMultiTouchActiveState: State<Boolean>,
    requestedAudioQuality: Int,
    playerInteractionSettings: com.android.purebilibili.core.store.PlayerInteractionSettings,
    enabled: Boolean = true,
    onShowMessage: (String) -> Unit = {},
    onDoubleTapSeekFeedback: (Int) -> Unit = {},
    onTap: () -> Unit,
): Modifier {
    val context = LocalContext.current
    val latestTap by rememberUpdatedState(onTap)
    val latestOnShowMessage by rememberUpdatedState(onShowMessage)
    val latestOnDoubleTapSeekFeedback by rememberUpdatedState(onDoubleTapSeekFeedback)
    val playerGestureHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)
    val seekHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK)
    val slideHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val longPressSpeed = playerInteractionSettings.longPressSpeed
    val slideMode = playerInteractionSettings.longPressSpeedSlideMode
    val speedLockEnabled = playerInteractionSettings.longPressSpeedLockEnabled
    val speedLockFeedbackEnabled = playerInteractionSettings.longPressSpeedLockFeedbackEnabled
    val speedLockSensitivity = remember(isFullscreen) {
        com.android.purebilibili.feature.video.ui.section.resolveLongPressSpeedLockSensitivityPolicy(
            isFullscreen = isFullscreen
        )
    }
    val doubleTapSeekEnabled = playerInteractionSettings.doubleTapSeekEnabled
    val seekForwardSeconds = playerInteractionSettings.seekForwardSeconds
    val seekBackwardSeconds = playerInteractionSettings.seekBackwardSeconds

    return Modifier
        .pointerInput(
            enabled,
            isScreenLocked,
            longPressSpeed,
            slideMode,
            speedLockEnabled,
            speedLockFeedbackEnabled,
            speedLockSensitivity,
            requestedAudioQuality,
            exoPlayer,
            longPressState,
        ) {
            if (enabled && !isScreenLocked) {
                val lockZonePx = speedLockSensitivity.lockZoneHeightDp.dp.toPx()
                val minDragPx = speedLockSensitivity.minDragDistanceDp.dp.toPx()
                var startX = 0f
                var startY = 0f
                var accumulatedDragX = 0f
                var accumulatedDragY = 0f
                var baseSpeed = longPressSpeed
                var startedAt = 0L
                var lockedAtGestureStart = false
                try {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            if (isMultiTouchActiveState.value) return@detectDragGesturesAfterLongPress
                            startX = offset.x
                            startY = offset.y
                            accumulatedDragX = 0f
                            accumulatedDragY = 0f
                            startedAt = SystemClock.elapsedRealtime()
                            lockedAtGestureStart = longPressState.longPressSpeedLocked
                            longPressState.startGesture(
                                requestedSpeed = longPressSpeed,
                                requestedAudioQuality = requestedAudioQuality,
                                nowMs = startedAt,
                            )
                            baseSpeed = longPressState.effectiveLongPressSpeed
                            playerGestureHaptic(HapticType.MEDIUM)
                        },
                        onDragEnd = { longPressState.finishGesture() },
                        onDragCancel = { longPressState.finishGesture() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (!longPressState.isLongPressing || isMultiTouchActiveState.value) {
                                return@detectDragGesturesAfterLongPress
                            }
                            accumulatedDragX += dragAmount.x
                            accumulatedDragY += dragAmount.y
                            if (
                                !longPressState.longPressSpeedLocked
                            ) {
                                longPressState.slideSession.handleSlide(
                                    mode = slideMode,
                                    baseSpeed = baseSpeed,
                                    currentSpeed = longPressState.effectiveLongPressSpeed,
                                    accumulatedDragXPx = accumulatedDragX,
                                    accumulatedDragYPx = accumulatedDragY,
                                    axisLockThresholdPx = com.android.purebilibili.feature.video.ui.section
                                        .LONG_PRESS_SLIDE_AXIS_LOCK_DP.dp.toPx(),
                                    allowVerticalSlide = !speedLockEnabled,
                                    deadzonePx = com.android.purebilibili.feature.video.ui.section
                                        .LONG_PRESS_CONTINUOUS_SPEED_DEADZONE_DP.dp.toPx(),
                                    continuousStepPx = com.android.purebilibili.feature.video.ui.section
                                        .LONG_PRESS_CONTINUOUS_SPEED_STEP_DP.dp.toPx(),
                                    presetStepPx = com.android.purebilibili.feature.video.ui.section
                                        .LONG_PRESS_SLIDE_SPEED_STEP_DP.dp.toPx(),
                                    nowMs = SystemClock.elapsedRealtime(),
                                    haptic = slideHaptic,
                                    onSpeedChanged = { requestedSpeed ->
                                        val applied = resolveLongPressPlaybackParameters(
                                            requestedSpeed = requestedSpeed,
                                            currentAudioQuality = requestedAudioQuality,
                                        )
                                        longPressState.effectiveLongPressSpeed = applied.speed
                                    },
                                    applySpeed = { requestedSpeed ->
                                        val applied = resolveLongPressPlaybackParameters(
                                            requestedSpeed = requestedSpeed,
                                            currentAudioQuality = requestedAudioQuality,
                                        )
                                        exoPlayer.playbackParameters = applied
                                    },
                                )
                            }
                            if (speedLockEnabled) {
                                if (
                                    com.android.purebilibili.feature.video.ui.section
                                        .shouldUnlockLockedLongPressSpeed(
                                            longPressSpeedLocked = longPressState.longPressSpeedLocked,
                                            isLongPressing = longPressState.isLongPressing,
                                            lockedAtGestureStart = lockedAtGestureStart,
                                            startX = startX,
                                            startY = startY,
                                            currentY = change.position.y,
                                            containerWidthPx = size.width.toFloat(),
                                            containerHeightPx = size.height.toFloat(),
                                            lockZoneHeightPx = lockZonePx,
                                            accumulatedDragYPx = accumulatedDragY,
                                            holdDurationMs = SystemClock.elapsedRealtime() - startedAt,
                                            minDragDistancePx = minDragPx,
                                        )
                                ) {
                                    longPressState.unlockLockedSpeed()
                                    playerGestureHaptic(HapticType.MEDIUM)
                                    if (speedLockFeedbackEnabled) {
                                        latestOnShowMessage(context.getString(com.android.purebilibili.R.string.w10v_speed_unlocked))
                                    }
                                } else if (
                                    com.android.purebilibili.feature.video.ui.section
                                        .shouldLockLongPressSpeedInTargetZone(
                                            isLongPressing = longPressState.isLongPressing,
                                            alreadyLocked = longPressState.longPressSpeedLocked,
                                            currentPointerY = change.position.y,
                                            containerHeightPx = size.height.toFloat(),
                                            lockZoneHeightPx = lockZonePx,
                                            accumulatedDragYPx = accumulatedDragY,
                                            minDragDistancePx = minDragPx,
                                        )
                                ) {
                                    longPressState.longPressSpeedLocked = true
                                    longPressState.slideSession.flushPendingSpeedIfNeeded(
                                        longPressState.effectiveLongPressSpeed
                                    ) { requestedSpeed ->
                                        val applied = resolveLongPressPlaybackParameters(
                                            requestedSpeed = requestedSpeed,
                                            currentAudioQuality = requestedAudioQuality,
                                        )
                                        exoPlayer.playbackParameters = applied
                                    }
                                    playerGestureHaptic(HapticType.MEDIUM)
                                    if (speedLockFeedbackEnabled) {
                                        val spdLabel = com.android.purebilibili.feature.video.ui.section
                                            .formatLongPressSpeedLabel(longPressState.effectiveLongPressSpeed)
                                        latestOnShowMessage(
                                            context.getString(
                                                com.android.purebilibili.R.string.w13_offline_speed_locked_fmt,
                                                spdLabel,
                                            )
                                        )
                                    }
                                }
                            }
                        },
                    )
                } finally {
                    longPressState.finishGesture()
                }
            }
        }
        .pointerInput(enabled, isScreenLocked, doubleTapSeekEnabled, seekForwardSeconds, seekBackwardSeconds, exoPlayer) {
            if (!enabled) return@pointerInput
            detectPlayerTapGestures(
                doubleTapSlopPx = android.view.ViewConfiguration.get(context).scaledDoubleTapSlop.toFloat(),
                detectDoubleTap = !isScreenLocked,
                onTap = {
                    latestTap()
                },
                onDoubleTap = { offset ->
                    if (isScreenLocked) return@detectPlayerTapGestures
                    val relativeX = if (size.width > 0) offset.x / size.width.toFloat() else 0.5f
                    when (
                        com.android.purebilibili.feature.video.ui.overlay.resolveFullscreenDoubleTapAction(
                            relativeX = relativeX,
                            doubleTapSeekEnabled = doubleTapSeekEnabled,
                            playWhenReady = exoPlayer.playWhenReady,
                            isPlaying = exoPlayer.isPlaying,
                            playbackState = exoPlayer.playbackState,
                        )
                    ) {
                        com.android.purebilibili.feature.video.ui.overlay.FullscreenDoubleTapAction.SeekForward -> {
                            val newPos = com.android.purebilibili.feature.video.ui.section
                                .resolveRelativeSeekTargetPosition(
                                    currentPositionMs = exoPlayer.currentPosition,
                                    deltaMs = seekForwardSeconds * 1_000L,
                                    durationMs = exoPlayer.duration,
                                )
                            com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction(exoPlayer, newPos)
                            danmakuManager.seekTo(newPos)
                            seekHaptic(HapticType.LIGHT)
                            latestOnDoubleTapSeekFeedback(seekForwardSeconds)
                        }
                        com.android.purebilibili.feature.video.ui.overlay.FullscreenDoubleTapAction.SeekBackward -> {
                            val newPos = com.android.purebilibili.feature.video.ui.section
                                .resolveRelativeSeekTargetPosition(
                                    currentPositionMs = exoPlayer.currentPosition,
                                    deltaMs = -seekBackwardSeconds * 1_000L,
                                    durationMs = exoPlayer.duration,
                                )
                            com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction(exoPlayer, newPos)
                            danmakuManager.seekTo(newPos)
                            seekHaptic(HapticType.LIGHT)
                            latestOnDoubleTapSeekFeedback(-seekBackwardSeconds)
                        }
                        com.android.purebilibili.feature.video.ui.overlay.FullscreenDoubleTapAction.TogglePlayPause -> {
                            togglePlayerPlaybackFromUserAction(exoPlayer)
                            playerGestureHaptic(HapticType.LIGHT)
                        }
                    }
                },
            )
        }
}

@Composable
private fun ReportBangumiScreenLock(isScreenLocked: Boolean, onScreenLockChanged: (Boolean) -> Unit) {
    val latestOnScreenLockChanged by rememberUpdatedState(onScreenLockChanged)
    LaunchedEffect(isScreenLocked) {
        latestOnScreenLockChanged(isScreenLocked)
    }
    DisposableEffect(Unit) {
        onDispose { latestOnScreenLockChanged(false) }
    }
}
