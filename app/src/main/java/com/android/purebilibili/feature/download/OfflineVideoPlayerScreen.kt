package com.android.purebilibili.feature.download

import com.android.purebilibili.feature.video.ui.components.PlayerFeedbackNumber
import com.android.purebilibili.feature.video.ui.components.playerFeedbackSurface
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.app.StatusBarScrollableContent
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.feature.plugin.LocalSponsorStore
import com.android.purebilibili.feature.plugin.sponsorBlockPlaybackConfigFlow
import com.android.purebilibili.feature.video.ui.components.SponsorSkipButton
import com.android.purebilibili.feature.video.ui.overlay.PlayerSponsorSegmentsPanel
import com.android.purebilibili.core.player.withAppVideoDecoderDiagnostics
import com.android.purebilibili.core.player.withAppVideoDecoderPreference
import com.android.purebilibili.feature.video.state.applyAppPlaybackDefaults
import com.android.purebilibili.feature.video.state.withLocalFileLoadControl

import com.android.purebilibili.feature.video.player.basicPlayerKeyboardShortcuts
import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.feature.video.ui.overlay.NextWatchOverlay
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import android.app.Activity
import com.android.purebilibili.feature.video.screen.resolveSystemPlayerOrientationOverride
import android.content.Context
import android.content.pm.ActivityInfo
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.core.util.layoutHinges
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import com.android.purebilibili.core.ui.LocalNavigationBackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import com.android.purebilibili.feature.video.ui.overlay.playerLockSafeArea
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppCommentIcon
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.core.ui.rememberAppPlayIcon
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLiquidAwareSearchField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.theme.resolveAdaptivePrimaryAccentColors
import com.android.purebilibili.core.store.DanmakuSettings
import com.android.purebilibili.core.store.DEFAULT_PLAYBACK_SPEED_OPTIONS
import com.android.purebilibili.core.store.FullscreenMode
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.resolveDanmakuSettingsScope
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.PinyinUtils
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.danmaku.configureAsPassiveDanmakuOverlay
import com.android.purebilibili.feature.video.danmaku.rememberDanmakuManager
import com.android.purebilibili.feature.video.danmaku.rememberPlayerDanmakuTargetFrameRateHz
import com.android.purebilibili.feature.video.danmaku.shouldUseIndependentDanmakuSurface
import com.android.purebilibili.feature.video.ui.components.PlayerNativeMenuTheme
import com.android.purebilibili.feature.video.ui.components.SpeedSelectionMenuDialog
import com.android.purebilibili.feature.video.ui.components.SpeedSelectionMenuPlacement
import com.android.purebilibili.feature.video.ui.components.TwoFingerSpeedFeedbackOverlay
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.cancelPlayerViewViewportRefresh
import com.android.purebilibili.feature.video.ui.components.createVideoPlayerView
import com.android.purebilibili.feature.video.ui.components.rememberCompatibleVideoTextureSurface
import com.android.purebilibili.feature.video.ui.components.resolveVideoViewportLayout
import com.android.purebilibili.feature.video.ui.components.schedulePlayerViewViewportRefresh
import com.android.purebilibili.feature.video.ui.components.toVideoAspectRatio
import com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayHost
import com.android.purebilibili.feature.video.ui.gesture.SwipeToFullscreenHint
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.tabletopUpperViewportLayout
import com.android.purebilibili.feature.video.ui.gesture.detectEdgeSafeDragGestures
import com.android.purebilibili.feature.video.ui.gesture.detectPlayerTapGestures
import com.android.purebilibili.feature.video.ui.gesture.resolveTwoFingerSpeedGestureMode
import com.android.purebilibili.feature.video.ui.overlay.FullscreenDoubleTapAction
import com.android.purebilibili.feature.video.ui.overlay.FullscreenLockButton
import com.android.purebilibili.feature.video.ui.overlay.JumpAheadCandidate
import com.android.purebilibili.feature.video.ui.overlay.PlayerControlsBackdropHost
import com.android.purebilibili.feature.video.ui.overlay.LocalPlayerControlGlassEnabled
import com.android.purebilibili.feature.video.ui.overlay.LocalVideoProgressScrubbingConfig
import com.android.purebilibili.feature.video.ui.overlay.VideoProgressBar
import com.android.purebilibili.feature.video.ui.overlay.VideoProgressScrubbingConfig
import com.android.purebilibili.feature.video.ui.overlay.resolveDoubleTapJumpAheadCandidate
import com.android.purebilibili.feature.video.ui.overlay.resolveVideoProgressBarLayoutPolicy
import com.android.purebilibili.feature.video.ui.overlay.resolveFullscreenLockButtonVisualState
import com.android.purebilibili.feature.video.ui.overlay.nextFullscreenSeekFeedbackEvent
import com.android.purebilibili.feature.video.ui.overlay.resolveFullscreenDoubleTapAction
import com.android.purebilibili.feature.video.ui.section.FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.INLINE_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.INLINE_PLAYER_TOP_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.PlayerFeedbackSnackbarHost
import com.android.purebilibili.feature.video.ui.section.BindLongPressSlideSpeedEffects
import com.android.purebilibili.feature.video.ui.section.LONG_PRESS_CONTINUOUS_SPEED_DEADZONE_DP
import com.android.purebilibili.feature.video.ui.section.LONG_PRESS_CONTINUOUS_SPEED_STEP_DP
import com.android.purebilibili.feature.video.ui.section.LONG_PRESS_SLIDE_AXIS_LOCK_DP
import com.android.purebilibili.feature.video.ui.section.LONG_PRESS_SLIDE_SPEED_STEP_DP
import com.android.purebilibili.feature.video.ui.section.LongPressSlideSpeedSessionState
import com.android.purebilibili.feature.video.ui.section.VideoPlayerJumpAheadChip
import com.android.purebilibili.feature.video.ui.section.PlayerLongPressSpeedHint
import com.android.purebilibili.feature.video.ui.section.PlayerSeekFeedback
import com.android.purebilibili.feature.video.ui.section.PlayerOrientationHint
import com.android.purebilibili.feature.video.ui.section.PlayerRestorePictureButton
import com.android.purebilibili.feature.video.ui.section.VideoPlayerMultiTouchCallbacks
import com.android.purebilibili.feature.video.ui.section.videoPlayerMultiTouchGestures
import com.android.purebilibili.feature.video.ui.section.PlayerSpeedLockZones
import com.android.purebilibili.feature.video.ui.section.SwipeToFullscreenDragThresholdDp
import com.android.purebilibili.feature.video.ui.section.formatLongPressSpeedLabel
import com.android.purebilibili.feature.video.ui.section.resolveLongPressSpeedLockSensitivityPolicy
import com.android.purebilibili.feature.video.ui.section.resolveSwipeToFullscreenHintFraction
import com.android.purebilibili.feature.video.ui.section.resolveVerticalGestureMode
import com.android.purebilibili.feature.video.ui.section.resolveVideoPlayerGestureVerticalExclusions
import com.android.purebilibili.feature.video.ui.section.shouldAutoExitFullscreenOnPlaybackEnded
import com.android.purebilibili.feature.video.ui.section.shouldIgnoreVideoPlayerDragStart
import com.android.purebilibili.feature.video.ui.section.shouldIgnoreVideoPlayerHorizontalEdgeDragStart
import com.android.purebilibili.feature.video.ui.section.shouldLockLongPressSpeedInTargetZone
import com.android.purebilibili.feature.video.ui.section.shouldTriggerFullscreenBySwipe
import com.android.purebilibili.feature.video.ui.section.shouldUnlockLockedLongPressSpeed
import com.android.purebilibili.feature.video.viewmodel.resolvePlaybackCompletionRepeatMode
import kotlinx.coroutines.flow.first
import com.android.purebilibili.feature.video.ui.section.VideoGestureMode
import com.android.purebilibili.feature.video.ui.section.resolveHorizontalSeekDeltaMs
import com.android.purebilibili.feature.video.ui.section.resolveRelativeSeekTargetPosition
import com.android.purebilibili.feature.video.ui.section.resolveVideoGestureMotionSpec
import com.android.purebilibili.feature.video.ui.section.resolveVideoPlayerUiLayoutPolicy
import com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction
import com.android.purebilibili.danmaku.engine.DanmakuRenderView
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.outlined.ClosedCaptionOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.layout.onSizeChanged
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppSingleChoiceRow
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.util.NetworkUtils
import com.android.purebilibili.feature.video.subtitle.PiliExternalSubtitleOverlay
import com.android.purebilibili.feature.video.subtitle.PiliSubtitleTools
import com.android.purebilibili.feature.video.subtitle.SubtitleDisplayMode
import com.android.purebilibili.feature.video.subtitle.rememberPiliSubtitleTools
import com.android.purebilibili.feature.video.subtitle.resolveSubtitleDisplayOptions
import com.android.purebilibili.feature.video.ui.overlay.SubtitleControlCallbacks
import com.android.purebilibili.feature.video.ui.overlay.SubtitleControlUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.feature.video.ui.section.rebindPlayerSurfaceIfNeeded
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogActionTone

// Persists playback progress independently of the composable lifecycle.
private val playbackPersistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 * 🔧 [重构] 离线视频播放器
 * 支持完整手势功能：亮度、音量、进度调节、双击快进/后退、长按倍速
 */
@OptIn(ExperimentalMaterial3Api::class)
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun OfflineVideoPlayerScreen(
    taskId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = androidx.activity.compose.LocalActivity.current
    val displayContext = LocalAppWindowAdaptiveInfo.current.displayContext
    val appWindowAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
    val miniPlayerManager = remember(context) { MiniPlayerManager.getInstance(context) }
    val playerChromeProfile = rememberAppPlayerChromeProfile()
    val backIcon = rememberAppBackIcon()
    val commentIcon = rememberAppCommentIcon()
    val playIcon = rememberAppPlayIcon()

    val tasks by DownloadManager.tasks.collectAsStateWithLifecycle()
    var currentTaskId by remember(taskId) { mutableStateOf(taskId) }
    var verifiedEpisodeFile by remember(taskId) { mutableStateOf<File?>(null) }
    val danmakuManager = rememberDanmakuManager("offline:$currentTaskId")
    val configuration = LocalConfiguration.current
    val danmakuSettingsScope = remember(configuration.orientation) {
        resolveDanmakuSettingsScope(
            isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        )
    }
    val danmakuSettings by SettingsManager
        .getDanmakuSettings(context, danmakuSettingsScope)
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
                .getCachedDanmakuSettings(danmakuSettingsScope)
                ?: DanmakuSettings()
        )
    val playerInteractionSettings by SettingsManager
        .getPlayerInteractionSettings(context)
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.PlayerInteractionSettings(
                longPressSpeedLockEnabled = SettingsManager.getLongPressSpeedLockEnabledSync(context),
                longPressSpeedLockFeedbackEnabled = SettingsManager.getLongPressSpeedLockFeedbackEnabledSync(context),
                longPressSpeedHintHidden = SettingsManager.getLongPressSpeedHintHiddenSync(context),
                longPressSpeedHintStyle = SettingsManager.getLongPressSpeedHintStyleSync(context),
                longPressSpeedHintScale = SettingsManager.getLongPressSpeedHintScaleSync(context),
                longPressSpeedHintAlpha = SettingsManager.getLongPressSpeedHintAlphaSync(context),
            )
        )
    val offlineSnackbarHostState = remember { SnackbarHostState() }
    val feedbackScope = rememberCoroutineScope()
    var speedPreferenceWrite by remember { mutableStateOf<Job?>(null) }
    val showOfflineFeedback: (String) -> Unit = { feedbackMessage ->
        if (feedbackMessage.isNotBlank()) {
            feedbackScope.launch {
                offlineSnackbarHostState.currentSnackbarData?.dismiss()
                offlineSnackbarHostState.showSnackbar(
                    message = feedbackMessage,
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }
    val currentLongPressSpeedLockFeedbackEnabled by rememberUpdatedState(
        playerInteractionSettings.longPressSpeedLockFeedbackEnabled
    )
    val longPressSpeed = playerInteractionSettings.longPressSpeed
    val twoFingerSpeedMode = resolveTwoFingerSpeedGestureMode(
        verticalEnabled = playerInteractionSettings.twoFingerVerticalSpeedEnabled,
        horizontalEnabled = playerInteractionSettings.twoFingerHorizontalSpeedEnabled,
    )
    val playbackSpeedOptions by remember(context) { SettingsManager.getPlaybackSpeedOptions(context) }
        .collectAsStateWithLifecycle(initialValue = DEFAULT_PLAYBACK_SPEED_OPTIONS)
    val fullscreenMode: FullscreenMode? by remember(context) { SettingsManager.getFullscreenMode(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    val completionBehavior by remember(context) { SettingsManager.getPlaybackCompletionBehavior(context) }
        .collectAsStateWithLifecycle(initialValue = remember(context) { SettingsManager.getPlaybackCompletionBehaviorSync(context) })
    val uiLayoutPolicy = resolveVideoPlayerUiLayoutPolicy(
        widthDp = configuration.screenWidthDp,
        windowHeightDp = configuration.screenHeightDp,
    )
    val gestureMotionSpec = remember { resolveVideoGestureMotionSpec() }
    val task = tasks[currentTaskId] ?: verifiedEpisodeFile?.let { DownloadManager.tasks.value[currentTaskId] }

    // === 状态管理 ===
    var showControls by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var playerVideoSize by remember(currentTaskId) { mutableStateOf(VideoSize.UNKNOWN) }
    val isVerticalVideo = if (playerVideoSize.width > 0 && playerVideoSize.height > 0) {
        playerVideoSize.height > playerVideoSize.width
    } else {
        task?.isVerticalVideo == true
    }
    var fullscreenForNextEpisode by remember(taskId) { mutableStateOf<Boolean?>(null) }

    var isFullscreen by remember(currentTaskId) {
        mutableStateOf(fullscreenForNextEpisode == true)
    }
    var manualFullscreenRequested by remember(currentTaskId) {
        mutableStateOf(fullscreenForNextEpisode == true)
    }
    var manualPortraitHoldActive by remember(currentTaskId) {
        mutableStateOf(false)
    }
    val autoRotateEnabled by remember(context) {
        SettingsManager.getAutoRotateEnabled(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) { SettingsManager.isAutoRotateEnabledSync(context) }
    )
    val landscapeHoldEnabled by remember(context) {
        SettingsManager.getLandscapeHoldEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val rotationSensitivity by remember(context) {
        com.android.purebilibili.core.store.ContentDisplayPreferences.rotationSensitivity(context)
    }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.util.PlayerRotationSensitivity.STANDARD)
    val systemAutoRotateEnabled by com.android.purebilibili.feature.video.screen.rememberSystemAutoRotateEnabled(context)
    var isScreenLocked by remember(currentTaskId) { mutableStateOf(false) }
    val playerOverlaySettings by remember(context) { SettingsManager.getPlayerOverlaySettings(context) }
        .collectAsStateWithLifecycle(initialValue = SettingsManager.PlayerOverlaySettings())
    val viewportAspectRatio = if (isFullscreen) {
        playerInteractionSettings.fixedFullscreenAspectRatio.toVideoAspectRatio()
    } else {
        VideoAspectRatio.FIT
    }
    var isMultiTouchActive by remember(currentTaskId) { mutableStateOf(false) }
    var pendingTwoFingerSpeed by remember(currentTaskId) { mutableStateOf<Float?>(null) }
    var zoomScale by remember(currentTaskId) { mutableFloatStateOf(1f) }
    var zoomPanX by remember(currentTaskId) { mutableFloatStateOf(0f) }
    var zoomPanY by remember(currentTaskId) { mutableFloatStateOf(0f) }
    var zoomSettleJob by remember { mutableStateOf<Job?>(null) }
    var zoomSnapHintGeneration by remember(currentTaskId) { mutableLongStateOf(0L) }
    var showZoomSnapHint by remember(currentTaskId) { mutableStateOf(false) }
    val visualWorkActive = rememberVisualWorkActive()
    val zoomMotionActive by rememberUpdatedState(visualWorkActive && !LocalSystemReduceMotion.current)
    var twoFingerSpeedFeedbackVisible by remember(currentTaskId, twoFingerSpeedMode) { mutableStateOf(false) }
    var twoFingerSpeedFeedback by remember(currentTaskId) { mutableFloatStateOf(1f) }
    // 手势状态
    var gestureMode by remember { mutableStateOf(VideoGestureMode.None) }
    var gesturePercent by remember { mutableFloatStateOf(0f) }
    var isGestureVisible by remember { mutableStateOf(false) }
    var fullscreenSwipeProgress by remember { mutableFloatStateOf(0f) }
    val showFullscreenSwipeHint by remember {
        derivedStateOf { gestureMode == VideoGestureMode.SwipeToFullscreen && fullscreenSwipeProgress > 0f }
    }

    // 进度拖动状态
    val seekTargetTimeState = remember { mutableLongStateOf(0L) }
    var seekTargetTime by seekTargetTimeState
    var startPosition by remember { mutableLongStateOf(0L) }
    var totalDragDistanceX by remember { mutableFloatStateOf(0f) }
    var totalDragDistanceY by remember { mutableFloatStateOf(0f) }
    var startVolume by remember { mutableIntStateOf(0) }
    var startBrightness by remember { mutableFloatStateOf(0.5f) }

    // 双击跳转反馈
    var seekFeedbackGeneration by remember(currentTaskId) { mutableLongStateOf(0L) }
    var seekFeedbackText by remember(currentTaskId) { mutableStateOf<String?>(null) }
    var seekFeedbackVisible by remember(currentTaskId) { mutableStateOf(false) }
    var jumpAheadCandidate by remember(currentTaskId) { mutableStateOf<JumpAheadCandidate?>(null) }
    var jumpAheadGeneration by remember(currentTaskId) { mutableLongStateOf(0L) }
    val doubleTapJumpAheadEnabled by rememberUpdatedState(playerInteractionSettings.doubleTapJumpAheadEnabled)

    // 长按倍速状态
    var isLongPressing by remember(currentTaskId) { mutableStateOf(false) }
    var longPressSpeedLocked by remember(currentTaskId) { mutableStateOf(false) }
    val playerGestureHaptic = com.android.purebilibili.core.util.rememberHapticFeedback(
        com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES
    )
    val playerSeekHaptic = com.android.purebilibili.core.util.rememberHapticFeedback(
        com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK
    )
    var originalPlaybackParameters by remember(currentTaskId) { mutableStateOf(PlaybackParameters.DEFAULT) }
    var longPressSpeedHintDismissed by remember { mutableStateOf(false) }
    var danmakuEnabled by remember(currentTaskId) { mutableStateOf(true) }

    LaunchedEffect(danmakuManager, danmakuSettings) {
        danmakuManager.updateSettings(settings = danmakuSettings)
    }
    LaunchedEffect(currentTaskId, danmakuSettings.enabled) {
        danmakuEnabled = danmakuSettings.enabled
    }

    if (task == null || task.filePath == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AppText(stringResource(R.string.w13_offline_file_not_found), color = Color.White)
                Spacer(modifier = Modifier.height(16.dp))
                AppButton(onClick = onBack) { AppText(stringResource(R.string.w13_back)) }
            }
        }
        return
    }

    val file = remember(task.filePath) { File(task.filePath) }
    val splitAudioPath = task.localAudioTrackPath
    val fileExists = if (verifiedEpisodeFile == file) true else key(file, splitAudioPath) {
        produceState<Boolean?>(null, file, splitAudioPath) {
            value = withContext(Dispatchers.IO) {
                isDownloadTaskPlayableOffline(task)
            }
        }.value
    }
    if (fileExists == null) {
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }
    if (!shouldRegisterOfflinePlaybackSession(fileExists, task.filePath)) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AppText(stringResource(R.string.w13_offline_file_deleted), color = Color.White)
                Spacer(modifier = Modifier.height(16.dp))
                AppButton(onClick = onBack) { AppText(stringResource(R.string.w13_back)) }
            }
        }
        return
    }

    val completedTasks = remember(tasks, task.isAudioOnly) {
        tasks.values.filter { it.isComplete && it.isAudioOnly == task.isAudioOnly }
    }
    val (episodeQueue, allOfflinePlayableEpisodes) = key(task.id) {
        produceState(
            listOf(task) to listOf(task),
            completedTasks,
            task.groupKey,
        ) {
            value = withContext(Dispatchers.IO) {
                val queue = resolveOfflineEpisodeQueue(completedTasks, task)
                val library = resolveAllOfflinePlayableTasks(
                    tasks = completedTasks,
                    isAudioOnly = task.isAudioOnly,
                    currentGroupKey = resolveDownloadGroupBucketKey(task),
                    currentTaskId = task.id,
                )
                queue to library
            }
        }.value
    }
    val canOpenEpisodeSheet = episodeQueue.size > 1 || allOfflinePlayableEpisodes.size > 1
    val needsViewPoints = !task.isAudioOnly && task.viewPoints == null
    LaunchedEffect(task.id, needsViewPoints) {
        if (needsViewPoints && withContext(Dispatchers.IO) { NetworkUtils.isNetworkAvailable(context) }) {
            DownloadManager.cacheOfflineViewPoints(task)
        }
    }
    val currentViewPoints by rememberUpdatedState(task.viewPoints.orEmpty())
    val twoFingerChapterSkipEnabled by rememberUpdatedState(playerInteractionSettings.twoFingerChapterSkipEnabled)
    val pinchZoomSnapAndBadgeEnabled by rememberUpdatedState(playerInteractionSettings.pinchZoomSnapAndBadgeEnabled)
    val currentIsVerticalVideo by rememberUpdatedState(isVerticalVideo)
    val currentEpisodeIndex = remember(episodeQueue, task.id) {
        episodeQueue.indexOfFirst { it.id == task.id }
    }

    // 创建播放器（与视频/番剧统一音频焦点、拔耳机暂停、快速 Seek 与组合中止释放兜底）
    val player = remember(context, taskId) {
        val created = ExoPlayer.Builder(context)
            .withLocalFileLoadControl()
            .setRenderersFactory(
                com.android.purebilibili.core.player.createAppAudioRenderersFactory(context)
                    .setExtensionRendererMode(androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
                    .withAppVideoDecoderPreference(context)
            )
            .experimentalSetDynamicSchedulingEnabled(true)
            .applyAppPlaybackDefaults(
                context = context,
                wakeMode = if (SettingsManager.getBackgroundPlaybackEnabledSync(context)) C.WAKE_MODE_LOCAL else C.WAKE_MODE_NONE,
            )
            .build()
            .withAppVideoDecoderDiagnostics(context)
        com.android.purebilibili.core.lifecycle.AbandonableResource(created) { it.release() }
    }.value
    val sponsorConfig by remember(context) { sponsorBlockPlaybackConfigFlow(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    val sponsorLibraryRevision by LocalSponsorStore.revision.collectAsStateWithLifecycle()
    val offlineSponsor = remember(player) { OfflineSponsorPlayback(player) }
    var showSponsorSegments by remember(task.id) { mutableStateOf(false) }
    LaunchedEffect(task.id, task.createdAt, task.sponsorSnapshot, task.viewPoints, sponsorConfig, sponsorLibraryRevision) {
        val config = sponsorConfig
        if (config == null) {
            offlineSponsor.clear()
            showSponsorSegments = false
            return@LaunchedEffect
        }
        val segments = withContext(Dispatchers.IO) { resolveOfflineSponsorSegments(context, task, config) }
        offlineSponsor.configure(task.id, config, segments)
    }
    val sponsorServer = sponsorConfig?.takeIf { task.canDownloadSponsorSnapshot(it) }?.serverBaseUrl
    LaunchedEffect(task.id, task.createdAt, sponsorServer) {
        val config = sponsorConfig ?: return@LaunchedEffect
        if (sponsorServer != null && withContext(Dispatchers.IO) { NetworkUtils.isNetworkAvailable(context) }) {
            DownloadManager.cacheOfflineSponsorSegments(task, config)
        }
    }
    val useTextureSurface = rememberCompatibleVideoTextureSurface(player, task.quality)
    val zoomScope = rememberCoroutineScope()
    var playerView by remember(player) { mutableStateOf<PlayerView?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var foregroundRecoveryGeneration by remember(player) { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner, player) {
        var hasObservedPause = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> hasObservedPause = true
                Lifecycle.Event.ON_RESUME -> if (hasObservedPause) {
                    hasObservedPause = false
                    foregroundRecoveryGeneration++
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(lifecycleOwner, player, playerView, foregroundRecoveryGeneration) {
        if (foregroundRecoveryGeneration == 0) return@LaunchedEffect
        val view = playerView ?: return@LaunchedEffect
        // 等前台轨道恢复与当前布局提交后再重绑；横竖屏共用此恢复入口。
        withFrameNanos { }
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            return@LaunchedEffect
        }
        val needsSurfaceRecovery = miniPlayerManager.consumeForegroundSurfaceRecoveryNeed()
        if (!task.isAudioOnly && needsSurfaceRecovery) {
            // PlayerView 仍持有同一个 player 时，直接赋值不会恢复已被后台清除的输出。
            rebindPlayerSurfaceIfNeeded(view, player)
        }
        danmakuManager.recoverAfterForeground(
            positionMs = player.currentPosition.coerceAtLeast(0L),
            playWhenReady = player.playWhenReady,
            playbackState = player.playbackState,
            preserveTimeline = !needsSurfaceRecovery,
        )
    }

    var playbackFailure by remember(player) { mutableStateOf<OfflinePlaybackFailure?>(null) }
    val episodeSwitchScope = rememberCoroutineScope()
    var episodeSwitchJob by remember(player) { mutableStateOf<Job?>(null) }
    var lastKnownPlaybackPosition by remember(player) {
        mutableLongStateOf(task.lastPlaybackPositionMs.coerceAtLeast(0L))
    }
    val coverModel = key(task.id) {
        produceState<Any>(task.cover, task.cover, task.localCoverPath) {
            value = withContext(Dispatchers.IO) {
                task.localCoverPath?.let(::File)?.takeIf(File::isFile) ?: task.cover
            }
        }.value
    }
    val localDanmakuSource by produceState(
        initialValue = LocalDanmakuSource(),
        key1 = task.localDanmakuSegmentPaths,
        key2 = task.localDanmakuMetadataPath
    ) {
        value = if (task.localDanmakuSegmentPaths.isEmpty()) {
            LocalDanmakuSource()
        } else {
            withContext(Dispatchers.IO) {
                DownloadDanmakuAssetService.readLocalSource(task)
            }
        }
    }
    val danmakuAvailable = shouldShowOfflineDanmakuControl(
        localSegmentCount = localDanmakuSource.totalFileCount,
        isAudioOnly = task.isAudioOnly
    )
    val isOfflineInPipMode by rememberOfflinePipMode(activity)
    val keepOfflinePlaybackAwake = !task.isAudioOnly &&
        playbackFailure == null &&
        com.android.purebilibili.feature.video.screen.rememberVideoPlaybackKeepAwake(player)
    com.android.purebilibili.feature.video.screen.WindowKeepScreenOnEffect(
        window = activity?.window,
        keepAwake = keepOfflinePlaybackAwake,
    )
    com.android.purebilibili.feature.video.player.PlayerBackgroundPlaybackLifecycleEffect(
        player, "offline:$currentTaskId", isOfflineInPipMode,
    ) {
        (miniPlayerManager.sleepTimerFor(player) as? com.android.purebilibili.feature.audio.player.PlaybackSleepTimer.Countdown)?.deadlineMs
    }
    val showDanmakuLayer = shouldShowOfflineDanmakuLayer(
        localSegmentCount = localDanmakuSource.totalFileCount,
        isAudioOnly = task.isAudioOnly,
        danmakuEnabled = danmakuEnabled,
        inPip = isOfflineInPipMode,
        hideInPip = playerInteractionSettings.pipNoDanmakuEnabled,
    )
    val localSubtitleSource = key(task.id) {
        produceState(LocalSubtitleSource(), task.localSubtitleManifestPath) {
            value = if (task.localSubtitleManifestPath == null) {
                LocalSubtitleSource()
            } else {
                withContext(Dispatchers.IO) {
                    DownloadSubtitleAssetService.readLocalSource(task)
                }
            }
        }.value
    }
    val subtitleTools = rememberPiliSubtitleTools(
        bvid = task.bvid,
        cid = task.cid,
        player = player,
        nativeControls = SubtitleControlUiState(),
        nativeCallbacks = SubtitleControlCallbacks(),
        isFullscreen = isFullscreen,
        acquireNativeSubtitles = false,
        acquisitionActive = !task.isAudioOnly,
        preloadedTracks = localSubtitleSource.tracks,
        preloadedCuesByTrackKey = localSubtitleSource.cuesByTrackKey,
    )
    var showSubtitleSheet by remember(currentTaskId) { mutableStateOf(false) }
    var showEpisodeSheet by remember(currentTaskId) { mutableStateOf(false) }
    var showSpeedSheet by remember(currentTaskId) { mutableStateOf(false) }
    var speedMenuAnchor by remember { mutableStateOf<IntRect?>(null) }
    val speedMenuSource = rememberAppGlassMenuSource()
    var isRefreshingSubtitle by remember(currentTaskId) { mutableStateOf(false) }
    var bottomControlsHeightPx by remember { mutableIntStateOf(0) }
    var observedPlaybackSpeed by remember(player) {
        mutableFloatStateOf(player.playbackParameters.speed)
    }

    fun persistCurrentPlaybackPosition(activePlayer: ExoPlayer) {
        val activeTaskId = activePlayer.currentMediaItem?.mediaId ?: return
        // Read ExoPlayer state on its application thread before dispatching persistence.
        val positionMs = resolveOfflinePersistedPlaybackPosition(
            currentPositionMs = if (
                activePlayer.playerError != null || activePlayer.playbackState == Player.STATE_IDLE
            ) {
                lastKnownPlaybackPosition
            } else {
                activePlayer.currentPosition
            },
            durationMs = activePlayer.duration
        )
        playbackPersistenceScope.launch {
            DownloadManager.updatePlaybackPosition(
                taskId = activeTaskId,
                positionMs = positionMs
            )
        }
    }

    // 进度状态
    val progressStateHolder = produceState(
        initialValue = ProgressInfo(0L, 0L, 0L),
        key1 = player,
        key2 = showControls,
        key3 = lifecycleOwner,
    ) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                val duration = if (player.duration < 0) 0L else player.duration
                value = ProgressInfo(
                    current = player.currentPosition,
                    duration = duration,
                    buffered = player.bufferedPosition
                )
                isPlaying = player.isPlaying
                offlineSponsor.onPosition(context, value.current)
                if (player.playbackState == Player.STATE_READY && player.playerError == null) {
                    lastKnownPlaybackPosition = player.currentPosition.coerceAtLeast(0L)
                }
                delay(if (showControls) 200L else 500L)
            }
        }
    }

    // 自动隐藏控制栏
    LaunchedEffect(showControls, isPlaying) {
        if (showControls && isPlaying) {
            delay(4000)
            showControls = false
        }
    }

    // 双击反馈自动消失
    LaunchedEffect(seekFeedbackGeneration) {
        if (seekFeedbackGeneration > 0L) {
            delay(800)
            seekFeedbackVisible = false
        }
    }
    LaunchedEffect(currentTaskId, twoFingerSpeedFeedbackVisible, isMultiTouchActive, isFullscreen, playbackFailure) {
        if (!isFullscreen || playbackFailure != null) {
            twoFingerSpeedFeedbackVisible = false
        } else if (twoFingerSpeedFeedbackVisible && !isMultiTouchActive) {
            delay(900L)
            twoFingerSpeedFeedbackVisible = false
        }
    }

    // 获取 Activity
    fun getActivity(): Activity? = activity

    val isOfflineActivityInMultiWindowMode = activity?.let {
        com.android.purebilibili.feature.video.screen.isActivityInMultiWindowOrFloatingMode(
            activity = it,
            displayContext = displayContext,
        )
    } ?: displayContext.isInMultiWindowMode

    val hideGlobalStatusBar = com.android.purebilibili.core.ui.LocalHideGlobalStatusBar.current
    val appOrientationPolicy = com.android.purebilibili.core.util.LocalAppOrientationPolicy.current

    val offlineFullscreenMode = fullscreenMode ?: FullscreenMode.AUTO
    val isOfflineOrientationDriven =
        appOrientationPolicy != com.android.purebilibili.core.store.AppOrientationPolicy.LOCK_LANDSCAPE &&
            com.android.purebilibili.core.util.shouldUsePhonePlayerOrientation(displayContext) &&
            !displayContext.usesInWindowFullscreen &&
            offlineFullscreenMode != FullscreenMode.NONE &&
            offlineFullscreenMode != FullscreenMode.VERTICAL &&
            !(offlineFullscreenMode == FullscreenMode.AUTO && isVerticalVideo)
    val systemOrientation = resolveSystemPlayerOrientationOverride(
        policy = appOrientationPolicy,
        systemAutoRotateEnabled = systemAutoRotateEnabled,
        orientationDriven = isOfflineOrientationDriven && fullscreenMode != null && !isOfflineInPipMode &&
            !isOfflineActivityInMultiWindowMode && displayContext.foldPosture != com.android.purebilibili.core.util.AppFoldPosture.Tabletop &&
            task?.isAudioOnly == false,
        manualFullscreenRequested = manualFullscreenRequested,
        manualPortraitHoldActive = manualPortraitHoldActive,
        isScreenLocked = isFullscreen && isScreenLocked,
    )

    fun applyWindowMode(fullscreen: Boolean, mode: FullscreenMode) {
        val act = getActivity() ?: return
        val requestedOrientation = systemOrientation ?: when (
            resolveOfflineRequestedOrientationMode(
                isFullscreen = fullscreen,
                displayContext = displayContext,
                fullscreenMode = mode,
                isVerticalVideo = isVerticalVideo,
                isInMultiWindowMode = isOfflineActivityInMultiWindowMode,
                appOrientationPolicy = appOrientationPolicy,
            )
        ) {
            OfflineRequestedOrientationMode.Unspecified ->
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            OfflineRequestedOrientationMode.SensorLandscape ->
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OfflineRequestedOrientationMode.Portrait ->
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            OfflineRequestedOrientationMode.KeepCurrent -> null
        }
        if (requestedOrientation != null) {
            val effectiveOrientation = if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
                com.android.purebilibili.feature.video.screen.resolveCurrentExactLandscapeOrientation(
                    act.requestedOrientation
                ) ?: requestedOrientation
            } else {
                requestedOrientation
            }
            act.applyPlayerRequestedOrientation(
                requestedOrientation = effectiveOrientation,
                displayContext = displayContext,
            )
        }
        if (fullscreen) {
            val windowInsetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
            windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            val windowInsetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
            com.android.purebilibili.core.ui.showSystemBarsRespectingGlobalPolicy(
                insetsController = windowInsetsController,
                hideGlobalStatusBar = hideGlobalStatusBar,
            )
        }
    }

    var hasAutoEnteredFullscreen by remember(currentTaskId) { mutableStateOf(false) }

    // 全屏切换函数
    fun toggleFullscreen() {
        hasAutoEnteredFullscreen = true
        isScreenLocked = false
        val nextFullscreen = !isFullscreen
        manualFullscreenRequested = nextFullscreen
        manualPortraitHoldActive = !nextFullscreen && isOfflineOrientationDriven && !isOfflineActivityInMultiWindowMode
        isFullscreen = nextFullscreen
    }

    fun seekToPosition(targetPositionMs: Long) {
        jumpAheadCandidate = null
        val duration = player.duration.coerceAtLeast(0L)
        val safeTarget = if (duration > 0L) targetPositionMs.coerceIn(0L, duration) else targetPositionMs.coerceAtLeast(0L)
        val shouldResume = shouldResumePlaybackAfterOfflineSeek(
            playbackState = player.playbackState,
            wasPlayingBeforeSeek = player.isPlaying,
            targetPositionMs = safeTarget,
            durationMs = duration
        )
        offlineSponsor.onUserSeek(safeTarget)
        player.seekTo(safeTarget)
        if (shouldResume) {
            player.play()
        }
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun prepareEpisode(episode: DownloadTask, episodeFile: File, positionMs: Long, play: Boolean) {
        offlineSponsor.onMediaChanging(episode.id)
        playbackFailure = null
        lastKnownPlaybackPosition = positionMs
        val splitAudioFile = episode.localAudioTrackPath?.let(::File)
        if (splitAudioFile != null) {
            val mediaSourceFactory = ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context))
            val videoSource = mediaSourceFactory.createMediaSource(
                MediaItem.Builder().setMediaId(episode.id).setUri(Uri.fromFile(episodeFile)).build(),
            )
            val audioSource = mediaSourceFactory.createMediaSource(
                MediaItem.Builder().setUri(Uri.fromFile(splitAudioFile)).build(),
            )
            player.setMediaSource(MergingMediaSource(videoSource, audioSource), positionMs)
        } else {
            player.setMediaItem(
                MediaItem.Builder().setMediaId(episode.id).setUri(Uri.fromFile(episodeFile)).build(),
                positionMs,
            )
        }
        val payload = resolveOfflineMiniPlayerPayload(episode)
        miniPlayerManager.updateOfflinePlaybackItem(
            target = player,
            bvid = payload.bvid,
            title = payload.title,
            cover = payload.coverUrl,
            owner = payload.owner,
            cid = payload.cid,
        )
        player.playWhenReady = play
        player.prepare()
    }

    fun commitEpisodeSwitch(target: DownloadTask, targetFile: File, fromBeginning: Boolean) {
        if (target.id == currentTaskId) {
            if (fromBeginning) {
                seekToPosition(0L)
                player.play()
            }
            return
        }
        persistCurrentPlaybackPosition(player)
        if (isLongPressing || longPressSpeedLocked) player.playbackParameters = originalPlaybackParameters
        fullscreenForNextEpisode = isFullscreen
        verifiedEpisodeFile = targetFile
        currentTaskId = target.id
        showControls = true
        prepareEpisode(
            episode = target,
            episodeFile = targetFile,
            positionMs = if (fromBeginning) 0L else target.lastPlaybackPositionMs.coerceAtLeast(0L),
            play = true,
        )
    }

    fun switchEpisode(targetTaskId: String) {
        episodeSwitchJob?.cancel()
        if (targetTaskId == currentTaskId) {
            miniPlayerManager.finishOfflinePlaybackIfEnded(player)
            return
        }
        episodeSwitchJob = episodeSwitchScope.launch {
            val target = DownloadManager.tasks.value[targetTaskId]
            val targetFile = withContext(Dispatchers.IO) {
                target?.let(::resolveOfflineDownloadFile)
            }
            episodeSwitchJob = null
            if (target == null || targetFile == null) {
                showOfflineFeedback(localizedString(R.string.w13_offline_file_deleted, "视频文件已被删除"))
                miniPlayerManager.finishOfflinePlaybackIfEnded(player)
                return@launch
            }
            commitEpisodeSwitch(target, targetFile, fromBeginning = false)
        }
    }

    var effectiveLongPressSpeed by remember(player) { mutableFloatStateOf(longPressSpeed) }
    val longPressSlideMode = playerInteractionSettings.longPressSpeedSlideMode
    val gestureHaptic = LocalHapticFeedback.current
    val longPressSlideSession = remember(player) {
        LongPressSlideSpeedSessionState(longPressSpeed, observedPlaybackSpeed)
    }
    BindLongPressSlideSpeedEffects(
        session = longPressSlideSession,
        isLongPressing = isLongPressing,
        longPressSpeedLocked = longPressSpeedLocked,
        slideMode = longPressSlideMode,
        effectiveLongPressSpeedProvider = { effectiveLongPressSpeed },
        observedPlaybackSpeed = observedPlaybackSpeed,
        onApplySpeed = { speed -> player.playbackParameters = originalPlaybackParameters.withSpeed(speed) },
    )

    fun finishLongPressSpeedGesture() {
        if (!isLongPressing) return
        val restoredSpeed = if (!longPressSpeedLocked) {
            player.playbackParameters = originalPlaybackParameters
            originalPlaybackParameters.speed
        } else {
            null
        }
        isLongPressing = false
        longPressSlideSession.onLongPressEnd(restoredSpeed = restoredSpeed)
    }

    fun rememberExplicitPlaybackSpeed(speed: Float) {
        val previousWrite = speedPreferenceWrite
        speedPreferenceWrite = playbackPersistenceScope.launch(Dispatchers.Main.immediate) {
            previousWrite?.join()
            SettingsManager.setLastPlaybackSpeed(context.applicationContext, speed)
        }
    }

    fun applyExplicitPlaybackSpeed(speed: Float) {
        longPressSpeedLocked = false
        isLongPressing = false
        longPressSlideSession.onLongPressEnd()
        originalPlaybackParameters = player.playbackParameters.withSpeed(speed)
        player.setPlaybackSpeed(speed)
    }

    fun cancelZoomSettle() {
        zoomSettleJob?.cancel()
        zoomSettleJob = null
    }

    fun restorePicture() {
        cancelZoomSettle()
        zoomScale = 1f
        zoomPanX = 0f
        zoomPanY = 0f
        showZoomSnapHint = false
    }

    LaunchedEffect(player, currentTaskId, isFullscreen, viewportAspectRatio, playbackFailure) { restorePicture() }
    LaunchedEffect(zoomMotionActive) {
        if (!zoomMotionActive && zoomSettleJob?.isActive == true) restorePicture()
    }
    LaunchedEffect(currentTaskId, zoomSnapHintGeneration) {
        if (zoomSnapHintGeneration > 0L) {
            delay(800L)
            showZoomSnapHint = false
        }
    }

    val multiTouchCallbacks = remember(player, currentTaskId) {
        VideoPlayerMultiTouchCallbacks(
            getScale = { zoomScale },
            setScale = { zoomScale = it },
            getPanX = { zoomPanX },
            setPanX = { zoomPanX = it },
            getPanY = { zoomPanY },
            setPanY = { zoomPanY = it },
            setMultiTouchActive = { active ->
                if (active) {
                    isGestureVisible = false
                    gestureMode = VideoGestureMode.None
                } else {
                    pendingTwoFingerSpeed?.let(::rememberExplicitPlaybackSpeed)
                    pendingTwoFingerSpeed = null
                }
                isMultiTouchActive = active
            },
            isLongPressing = { isLongPressing },
            onFinishLongPress = ::finishLongPressSpeedGesture,
            isVerticalVideo = { currentIsVerticalVideo },
            getCurrentAudioQuality = { 0 },
            onHideControlsAndGesture = { showControls = false },
            onApplyPlaybackSpeed = { speed ->
                applyExplicitPlaybackSpeed(speed)
                pendingTwoFingerSpeed = speed
            },
            onShowTwoFingerSpeedFeedback = { speed ->
                twoFingerSpeedFeedback = speed
                twoFingerSpeedFeedbackVisible = true
            },
            isTwoFingerChapterSkipEnabled = { twoFingerChapterSkipEnabled && currentViewPoints.isNotEmpty() },
            getViewPoints = { currentViewPoints },
            onChapterSeek = { positionMs, feedbackText ->
                playerSeekHaptic(com.android.purebilibili.core.util.HapticType.LIGHT)
                seekToPosition(positionMs)
                seekFeedbackText = feedbackText
                seekFeedbackVisible = true
                seekFeedbackGeneration++
            },
            isPinchZoomSnapAndBadgeEnabled = { pinchZoomSnapAndBadgeEnabled },
            onZoomSnappedToFill = {
                playerSeekHaptic(com.android.purebilibili.core.util.HapticType.LIGHT)
                showZoomSnapHint = true
                zoomSnapHintGeneration++
            },
            onCancelZoomSettle = ::cancelZoomSettle,
            onAnimateZoomRelease = { scale, panX, panY ->
                cancelZoomSettle()
                if (zoomMotionActive) {
                    val startScale = zoomScale
                    val startPanX = zoomPanX
                    val startPanY = zoomPanY
                    zoomSettleJob = zoomScope.launch {
                        Animatable(0f).animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                        ) {
                            zoomScale = startScale + (scale - startScale) * value
                            zoomPanX = startPanX + (panX - startPanX) * value
                            zoomPanY = startPanY + (panY - startPanY) * value
                        }
                        zoomSettleJob = null
                    }
                } else {
                    zoomScale = scale
                    zoomPanX = panX
                    zoomPanY = panY
                }
            },
        )
    }

    val speedLockEnabled = playerInteractionSettings.longPressSpeedLockEnabled
    val speedLockSensitivity = remember(isFullscreen) { resolveLongPressSpeedLockSensitivityPolicy(isFullscreen) }
    LaunchedEffect(player, speedLockEnabled) {
        if (!speedLockEnabled && longPressSpeedLocked) {
            longPressSpeedLocked = false
            player.playbackParameters = originalPlaybackParameters
        }
    }

    val onPlaybackEnded: () -> Unit by rememberUpdatedState(newValue = {
        isPlaying = false
        val endedItem = player.currentMediaItem
        if (endedItem != null && episodeSwitchJob?.isActive != true) {
            val autoPlay = SettingsManager.getAutoPlaySync(context)
            val behavior = completionBehavior
            episodeSwitchJob = episodeSwitchScope.launch {
                val nextEpisode = withContext(Dispatchers.IO) {
                    val latestTasks = DownloadManager.tasks.value
                    val endedTask = latestTasks[endedItem.mediaId] ?: return@withContext null
                    val queue = resolveOfflineEpisodeQueue(latestTasks.values, endedTask)
                    val target = resolveOfflineEpisodeAfterPlayback(
                        queue, queue.indexOfFirst { it.id == endedTask.id }, behavior, autoPlay,
                    ) ?: return@withContext null
                    resolveOfflineDownloadFile(target)?.let { target to it }
                }
                episodeSwitchJob = null
                if (player.currentMediaItem?.mediaId != endedItem.mediaId ||
                    player.playbackState != Player.STATE_ENDED
                ) return@launch
                val canContinue = nextEpisode != null && player.playWhenReady
                if (!isOfflineInPipMode && shouldAutoExitFullscreenOnPlaybackEnded(
                        mode = playerInteractionSettings.autoExitFullscreenMode,
                        isFullscreen = isFullscreen,
                        playbackState = Player.STATE_ENDED,
                        willContinueToNextItem = canContinue,
                    )
                ) toggleFullscreen()
                if (nextEpisode != null && canContinue) {
                    commitEpisodeSwitch(nextEpisode.first, nextEpisode.second, fromBeginning = true)
                } else {
                    showControls = true
                    miniPlayerManager.finishOfflinePlaybackIfEnded(player)
                }
            }
        }
    })
    val onPlaybackStarted: () -> Unit by rememberUpdatedState(newValue = {
        if (!task.isAudioOnly && !isOfflineInPipMode && !isFullscreen &&
            fullscreenForNextEpisode == null && !hasAutoEnteredFullscreen &&
            playerInteractionSettings.autoEnterFullscreenEnabled
        ) {
            hasAutoEnteredFullscreen = true
            manualFullscreenRequested = true
            manualPortraitHoldActive = false
            isFullscreen = true
        }
    })

    // 返回键处理
    LocalNavigationBackHandler(enabled = isFullscreen) {
        if (isScreenLocked) {
            showControls = true
            showOfflineFeedback(localizedString(R.string.w13_offline_unlock_first, "请先解锁屏幕"))
        } else {
            toggleFullscreen()
        }
    }

    var previousOfflineDisplayRole by remember {
        mutableStateOf(displayContext.foldableDisplayRole)
    }
    LaunchedEffect(activity, displayContext.foldableDisplayRole) {
        if (
            com.android.purebilibili.core.util.shouldReleaseOrientationLockOnDisplayRoleChange(
                previousRole = previousOfflineDisplayRole,
                nextRole = displayContext.foldableDisplayRole,
            )
        ) {
            manualPortraitHoldActive = false
            activity?.applyPlayerRequestedOrientation(
                requestedOrientation = com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation(
                    appOrientationPolicy
                ),
                displayContext = displayContext,
            )
        }
        previousOfflineDisplayRole = displayContext.foldableDisplayRole
    }
    LaunchedEffect(systemOrientation, configuration.orientation, isScreenLocked, currentTaskId) {
        if (!isScreenLocked && systemOrientation == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
            isFullscreen = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            if (isFullscreen) hasAutoEnteredFullscreen = true
        }
    }
    LaunchedEffect(
        activity,
        displayContext,
        systemOrientation,
        isFullscreen,
        fullscreenMode,
        isVerticalVideo,
        isOfflineActivityInMultiWindowMode,
        appOrientationPolicy,
    ) {
        fullscreenMode?.let { applyWindowMode(isFullscreen, it) }
    }
    com.android.purebilibili.feature.video.screen.PhoneAutoRotateSensorEffect(
        appOrientationPolicy = appOrientationPolicy,
        activity = activity,
        displayContext = displayContext,
        enabled = fullscreenMode != null && !isScreenLocked,
        autoRotateEnabled = com.android.purebilibili.core.util.resolveEffectiveAutoRotateSensorEnabled(
            autoRotateEnabled = autoRotateEnabled,
            appOrientationPolicy = appOrientationPolicy,
        ),
        systemAutoRotateEnabled = systemAutoRotateEnabled,
        isOrientationDrivenFullscreen = isOfflineOrientationDriven,
        fullscreenMode = offlineFullscreenMode,
        isFullscreenMode = isFullscreen,
        manualFullscreenRequested = manualFullscreenRequested,
        manualPortraitHoldActive = manualPortraitHoldActive,
        isInMultiWindowMode = isOfflineActivityInMultiWindowMode,
        isInPictureInPictureMode = isOfflineInPipMode,
        landscapeHoldEnabled = landscapeHoldEnabled,
        rotationSensitivity = rotationSensitivity,
        onReleaseManualPortraitHold = { manualPortraitHoldActive = false },
        onClearManualFullscreenRequest = { manualFullscreenRequested = false },
        onSensorEnterLandscape = {
            hasAutoEnteredFullscreen = true
            isFullscreen = true
        },
        onSensorExitToPortrait = { isFullscreen = false },
    )
    RestoreOfflineWindowOnDispose(activity, appOrientationPolicy)

    DisposableEffect(player) {
        miniPlayerManager.retainPlayerForPage(player)
        var startedTaskId: String? = null
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    startedTaskId = player.currentMediaItem?.mediaId
                    onPlaybackStarted()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackFailure = resolveOfflinePlaybackFailure(error.errorCode)
                isScreenLocked = false
                isPlaying = false
                showControls = true
                isGestureVisible = false
                seekFeedbackVisible = false
                if (isLongPressing || longPressSpeedLocked) {
                    player.playbackParameters = originalPlaybackParameters
                    isLongPressing = false
                    longPressSpeedLocked = false
                    longPressSlideSession.onLongPressEnd()
                }
                player.pause()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) playbackFailure = null
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                playerVideoSize = videoSize
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                observedPlaybackSpeed = playbackParameters.speed
            }
        }
        player.addListener(listener)
        miniPlayerManager.setOfflinePlaybackEndHandler(player) {
            if (startedTaskId == null || startedTaskId != player.currentMediaItem?.mediaId) {
                false
            } else {
                startedTaskId = null
                onPlaybackEnded()
                true
            }
        }
        onDispose {
            offlineSponsor.clear()
            miniPlayerManager.setOfflinePlaybackEndHandler(player, null)
            player.removeListener(listener)
            episodeSwitchJob?.cancel()
            persistCurrentPlaybackPosition(player)
            if (miniPlayerManager.isPlayerManaged(player)) {
                miniPlayerManager.dismiss()
            }
            miniPlayerManager.releasePlayerFromPage(player)
            player.release()
        }
    }

    SideEffect {
        val repeatMode = resolvePlaybackCompletionRepeatMode(completionBehavior)
        if (player.repeatMode != repeatMode) player.repeatMode = repeatMode
    }

    LaunchedEffect(player) {
        val shouldStart = SettingsManager.getClickToPlay(context).first()
        speedPreferenceWrite?.join()
        val speed = SettingsManager.getPreferredPlaybackSpeed(context).first()
        if (player.currentMediaItem != null) return@LaunchedEffect
        player.setPlaybackSpeed(speed)
        prepareEpisode(task, file, task.lastPlaybackPositionMs.coerceAtLeast(0L), shouldStart)
    }

    DisposableEffect(player, danmakuManager) {
        danmakuManager.attachPlayer(player)
        onDispose {
            danmakuManager.detachPlayer(player)
        }
    }

    LaunchedEffect(danmakuManager, task.id, localDanmakuSource) {
        if (localDanmakuSource.totalFileCount > 0) {
            danmakuManager.loadLocalDanmaku(
                cid = task.cid,
                standardSegmentPaths = localDanmakuSource.standardSegmentPaths,
                specialSegmentPaths = localDanmakuSource.specialSegmentPaths
            )
        }
    }

    LaunchedEffect(danmakuManager, showDanmakuLayer) {
        // Data commits and player callbacks also consult the engine's enabled state.
        // Hiding only the View lets an asynchronous load turn it visible again.
        danmakuManager.isEnabled = showDanmakuLayer
    }

    LaunchedEffect(player, task.id, lifecycleOwner) {
        var lastPersistedPosition = task.lastPlaybackPositionMs
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                val resolvedPosition = resolveOfflinePersistedPlaybackPosition(
                    currentPositionMs = player.currentPosition,
                    durationMs = player.duration
                )
                if (
                    player.currentMediaItem?.mediaId == task.id &&
                    player.playerError == null && player.playbackState == Player.STATE_READY &&
                    abs(resolvedPosition - lastPersistedPosition) >= 2_000L
                ) {
                    DownloadManager.updatePlaybackPosition(task.id, resolvedPosition)
                    lastPersistedPosition = resolvedPosition
                }
                delay(2_000L)
            }
        }
    }

    // 半开折叠姿态：媒体与控件整体收进首个安全区，不跨物理铰链（对齐主视频/番剧/直播）。
    val offlineVolumeCapHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val offlineIsDarkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val offlineVolumeCapScope = rememberCoroutineScope()
    val offlineVolumeCapSession = remember { com.android.purebilibili.feature.video.ui.section.VolumeGestureCapSession() }
    val offlinePlayerSurface: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .basicPlayerKeyboardShortcuts(
                    player = player.takeUnless { isScreenLocked },
                    isInPipMode = isOfflineInPipMode,
                    onToggleFullscreen = { toggleFullscreen() },
                    onToggleDanmaku = { danmakuEnabled = !danmakuEnabled },
                )
                .background(Color.Black)
                // 🎛️ 拖拽手势：亮度/音量/进度
                .pointerInput(
                    player,
                    playbackFailure,
                    isFullscreen,
                    isScreenLocked,
                    isOfflineInPipMode,
                    playerInteractionSettings,
                ) {
                    isGestureVisible = false
                    gestureMode = VideoGestureMode.None
                    if (playbackFailure != null || isScreenLocked || isOfflineInPipMode) return@pointerInput
                    var dragStartX = 0f
                    var lastAppliedBrightness = -1f
                    var lastAppliedVolumeStep = -1
                    val fullscreenSwipeThresholdPx = SwipeToFullscreenDragThresholdDp.toPx()
                    fullscreenSwipeProgress = 0f
                    detectEdgeSafeDragGestures(
                        shouldIgnoreStart = { downOffset ->
                            // 边缘防误触（基于初始落点，避免全屏底部快速上滑越过排除区）
                            val gestureExclusions = resolveVideoPlayerGestureVerticalExclusions(
                                containerHeightPx = size.height.toFloat(),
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
                                containerHeightPx = size.height.toFloat(),
                                topGestureExclusionPx = gestureExclusions.topPx,
                                bottomGestureExclusionPx = gestureExclusions.bottomPx,
                            ) || shouldIgnoreVideoPlayerHorizontalEdgeDragStart(
                                offsetX = downOffset.x,
                                containerWidthPx = size.width.toFloat(),
                                isFullscreen = isFullscreen,
                                edgeGestureExclusionPx = FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.dp.toPx(),
                            )
                        },
                        onDragStart = { offset ->
                            isGestureVisible = true
                            gestureMode = VideoGestureMode.None
                            dragStartX = offset.x
                            totalDragDistanceY = 0f
                            totalDragDistanceX = 0f

                            startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            offlineVolumeCapSession.onStart(if (maxVolume > 0) startVolume.toFloat() / maxVolume else 0f)
                            startPosition = player.currentPosition
                            seekTargetTime = startPosition
                        },
                        onDragEnd = {
                            offlineVolumeCapSession.onEnd(gestureMode == VideoGestureMode.Volume)
                            when (gestureMode) {
                                VideoGestureMode.Brightness -> {
                                    if (playerInteractionSettings.setSystemBrightnessEnabled) {
                                        val finalBrightness = gesturePercent.coerceIn(0f, 1f)
                                        val appContext = context.applicationContext
                                        playbackPersistenceScope.launch {
                                            com.android.purebilibili.core.util.SystemBrightnessController
                                                .writeSystemBrightnessFraction(appContext, finalBrightness)
                                        }
                                    }
                                }
                                VideoGestureMode.Seek -> {
                                    if (com.android.purebilibili.feature.video.ui.section.shouldCommitGestureSeek(
                                            currentPositionMs = startPosition,
                                            targetPositionMs = seekTargetTime,
                                        )
                                    ) {
                                        seekToPosition(seekTargetTime)
                                    }
                                }
                                VideoGestureMode.SwipeToFullscreen -> {
                                    if (shouldTriggerFullscreenBySwipe(
                                            isFullscreen = isFullscreen,
                                            reverseGesture = playerInteractionSettings.fullscreenGestureReverse,
                                            totalDragDistanceY = -totalDragDistanceY,
                                            thresholdPx = fullscreenSwipeThresholdPx,
                                        )
                                    ) {
                                        toggleFullscreen()
                                    }
                                }
                                else -> Unit
                            }
                            fullscreenSwipeProgress = 0f
                            isGestureVisible = false
                            gestureMode = VideoGestureMode.None
                        },
                        onDragCancel = {
                            offlineVolumeCapSession.onCancel()
                            fullscreenSwipeProgress = 0f
                            isGestureVisible = false
                            gestureMode = VideoGestureMode.None
                        },
                        onDrag = { _, dragAmount ->
                            if (isGestureVisible) {
                                // 累积拖动距离后再判向，避免单帧噪声导致斜划误判
                                if (gestureMode == VideoGestureMode.None) {
                                    totalDragDistanceX += dragAmount.x
                                    totalDragDistanceY -= dragAmount.y
                                    val minDragThreshold = 20.dp.toPx()
                                    if (kotlin.math.hypot(totalDragDistanceX, totalDragDistanceY) < minDragThreshold) {
                                        return@detectEdgeSafeDragGestures
                                    }
                                    if (com.android.purebilibili.feature.video.ui.section.shouldEngageHorizontalPlayerSeek(
                                            totalDragDistanceX = totalDragDistanceX,
                                            totalDragDistanceY = -totalDragDistanceY,
                                        )
                                    ) {
                                        gestureMode = VideoGestureMode.Seek
                                    } else {
                                        gestureMode = resolveVerticalGestureMode(
                                            isFullscreen = isFullscreen,
                                            isSwipeUp = totalDragDistanceY > 0f,
                                            startX = dragStartX,
                                            leftZoneEnd = size.width * 0.3f,
                                            rightZoneStart = size.width * 0.7f,
                                            portraitSwipeToFullscreenEnabled = !task.isAudioOnly &&
                                                playerInteractionSettings.portraitSwipeToFullscreenEnabled,
                                            centerSwipeToFullscreenEnabled = !task.isAudioOnly &&
                                                playerInteractionSettings.centerSwipeToFullscreenEnabled,
                                            slideVolumeBrightnessEnabled = playerInteractionSettings.slideVolumeBrightnessEnabled,
                                            reverseGesture = playerInteractionSettings.fullscreenGestureReverse,
                                        )
                                        when (gestureMode) {
                                            VideoGestureMode.None -> isGestureVisible = false
                                            VideoGestureMode.Brightness -> {
                                                val currentWindowBrightness = getActivity()?.window?.attributes?.screenBrightness ?: -1f
                                                startBrightness = if (currentWindowBrightness >= 0f) {
                                                    currentWindowBrightness
                                                } else {
                                                    com.android.purebilibili.core.util.SystemBrightnessController
                                                        .readSystemBrightnessFraction(context)
                                                }
                                                val initialBrightness = startBrightness.coerceIn(0f, 1f)
                                                gesturePercent = initialBrightness
                                                lastAppliedBrightness = initialBrightness
                                                return@detectEdgeSafeDragGestures
                                            }
                                            VideoGestureMode.Volume -> {
                                                gesturePercent = if (maxVolume > 0) {
                                                    (startVolume.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
                                                } else {
                                                    0f
                                                }
                                                lastAppliedVolumeStep = startVolume
                                                return@detectEdgeSafeDragGestures
                                            }
                                            else -> Unit
                                        }
                                    }
                                } else {
                                    totalDragDistanceX += dragAmount.x
                                    totalDragDistanceY -= dragAmount.y
                                }

                                val gestureHeightPx = com.android.purebilibili.feature.video.ui.section
                                    .resolveVerticalLevelGestureHeightPx(
                                        containerHeightPx = size.height.toFloat(),
                                        minBaselinePx = 220.dp.toPx(),
                                    )
                                when (gestureMode) {
                                    VideoGestureMode.Seek -> {
                                        val duration = player.duration.coerceAtLeast(0L)
                                        val seekDelta = resolveHorizontalSeekDeltaMs(
                                            totalDragDistanceX = totalDragDistanceX,
                                            containerWidthPx = size.width.toFloat(),
                                            gestureSensitivity = playerInteractionSettings.gestureSensitivity,
                                            durationMs = duration,
                                            fixedSeekEnabled = isFullscreen && playerInteractionSettings.fullscreenSwipeSeekEnabled,
                                            fixedSeekSeconds = playerInteractionSettings.swipeSeekSeconds,
                                        )
                                        if (seekDelta != null) {
                                            seekTargetTime = (startPosition + seekDelta).coerceIn(0L, duration)
                                        }
                                    }
                                    VideoGestureMode.Brightness -> {
                                        val newBrightness = com.android.purebilibili.feature.video.ui.section
                                            .resolveIncrementalLevelGestureValue(
                                                currentFraction = gesturePercent,
                                                dragDeltaY = dragAmount.y,
                                                gestureHeightPx = gestureHeightPx,
                                                gestureSensitivity = playerInteractionSettings.gestureSensitivity,
                                            )
                                        gesturePercent = newBrightness
                                        if (com.android.purebilibili.feature.video.ui.section
                                                .shouldApplyGestureBrightnessUpdate(newBrightness, lastAppliedBrightness)
                                        ) {
                                            getActivity()?.window?.attributes = getActivity()?.window?.attributes?.apply {
                                                screenBrightness = newBrightness
                                            }
                                            lastAppliedBrightness = newBrightness
                                        }
                                    }
                                    VideoGestureMode.Volume -> {
                                        val proposedVolPercent = com.android.purebilibili.feature.video.ui.section
                                            .resolveIncrementalLevelGestureValue(
                                                currentFraction = gesturePercent,
                                                dragDeltaY = dragAmount.y,
                                                gestureHeightPx = gestureHeightPx,
                                                gestureSensitivity = playerInteractionSettings.gestureSensitivity,
                                            )
                                        val capFraction = com.android.purebilibili.feature.video.ui.section
                                            .resolveEffectiveVolumeGestureCapFraction(
                                                maxPercent = playerInteractionSettings.volumeGestureMaxPercent,
                                                darkCapEnabled = playerInteractionSettings.volumeGestureDarkCapEnabled,
                                                darkMaxPercent = playerInteractionSettings.volumeGestureDarkMaxPercent,
                                                isDarkTheme = offlineIsDarkTheme,
                                            )
                                        val newVolPercent = offlineVolumeCapSession.applyDrag(
                                            currentFraction = gesturePercent,
                                            proposedFraction = proposedVolPercent,
                                            capFraction = capFraction,
                                            context = context,
                                            scope = offlineVolumeCapScope,
                                            haptic = offlineVolumeCapHaptic,
                                            isStillInVolumeGesture = { gestureMode == VideoGestureMode.Volume },
                                        )
                                        gesturePercent = newVolPercent
                                        val targetVol = com.android.purebilibili.feature.video.ui.section
                                            .resolveVolumeStreamStepFromContinuousFraction(
                                                volumeFraction = newVolPercent,
                                                maxVolumeStep = maxVolume,
                                            )
                                        if (targetVol != lastAppliedVolumeStep) {
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                            lastAppliedVolumeStep = targetVol
                                        }
                                    }
                                    VideoGestureMode.SwipeToFullscreen -> {
                                        fullscreenSwipeProgress = resolveSwipeToFullscreenHintFraction(
                                            isFullscreen = isFullscreen,
                                            reverseGesture = playerInteractionSettings.fullscreenGestureReverse,
                                            totalDragDistanceY = -totalDragDistanceY,
                                            thresholdPx = fullscreenSwipeThresholdPx,
                                        )
                                    }
                                    VideoGestureMode.SwipeSwitchEpisode,
                                    VideoGestureMode.None -> Unit
                                }
                            }
                        }
                    )
                }
                .pointerInput(
                    player, playbackFailure, isScreenLocked, isOfflineInPipMode, longPressSpeed, speedLockEnabled, speedLockSensitivity,
                    longPressSlideMode, gestureHaptic,
                ) {
                    if (playbackFailure != null || isScreenLocked || isOfflineInPipMode) return@pointerInput
                    val lockZonePx = speedLockSensitivity.lockZoneHeightDp.dp.toPx()
                    val minDragPx = speedLockSensitivity.minDragDistanceDp.dp.toPx()
                    var startX = 0f
                    var startY = 0f
                    var accumulatedDragX = 0f
                    var accumulatedDragY = 0f
                    var startedAt = 0L
                    var lockedAtGestureStart = false
                    try {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                if (isMultiTouchActive) {
                                    return@detectDragGesturesAfterLongPress
                                }
                                startX = offset.x
                                startY = offset.y
                                accumulatedDragX = 0f
                                accumulatedDragY = 0f
                                startedAt = SystemClock.elapsedRealtime()
                                lockedAtGestureStart = longPressSpeedLocked
                                if (!longPressSpeedLocked) {
                                    originalPlaybackParameters = player.playbackParameters
                                    effectiveLongPressSpeed = longPressSpeed
                                    player.setPlaybackSpeed(effectiveLongPressSpeed)
                                }
                                longPressSlideSession.onLongPressStart(effectiveLongPressSpeed, startedAt)
                                isGestureVisible = false
                                gestureMode = VideoGestureMode.None
                                longPressSpeedHintDismissed = false
                                isLongPressing = true
                                playerGestureHaptic(com.android.purebilibili.core.util.HapticType.MEDIUM)
                            },
                            onDragEnd = ::finishLongPressSpeedGesture,
                            onDragCancel = ::finishLongPressSpeedGesture,
                            onDrag = { change, dragAmount ->
                                if (!isLongPressing || isMultiTouchActive) return@detectDragGesturesAfterLongPress
                                accumulatedDragX += dragAmount.x
                                accumulatedDragY += dragAmount.y
                                if (!longPressSpeedLocked) {
                                    longPressSlideSession.handleSlide(
                                        mode = longPressSlideMode,
                                        baseSpeed = longPressSpeed,
                                        currentSpeed = effectiveLongPressSpeed,
                                        accumulatedDragXPx = accumulatedDragX,
                                        accumulatedDragYPx = accumulatedDragY,
                                        axisLockThresholdPx = LONG_PRESS_SLIDE_AXIS_LOCK_DP.dp.toPx(),
                                        allowVerticalSlide = !speedLockEnabled,
                                        deadzonePx = LONG_PRESS_CONTINUOUS_SPEED_DEADZONE_DP.dp.toPx(),
                                        continuousStepPx = LONG_PRESS_CONTINUOUS_SPEED_STEP_DP.dp.toPx(),
                                        presetStepPx = LONG_PRESS_SLIDE_SPEED_STEP_DP.dp.toPx(),
                                        nowMs = SystemClock.elapsedRealtime(),
                                        haptic = gestureHaptic,
                                        onSpeedChanged = { effectiveLongPressSpeed = it },
                                        applySpeed = { player.setPlaybackSpeed(it) },
                                    )
                                }
                                if (speedLockEnabled) {
                                    if (shouldUnlockLockedLongPressSpeed(
                                            longPressSpeedLocked = longPressSpeedLocked,
                                            isLongPressing = isLongPressing,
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
                                        longPressSpeedLocked = false
                                        finishLongPressSpeedGesture()
                                        playerGestureHaptic(com.android.purebilibili.core.util.HapticType.MEDIUM)
                                        if (currentLongPressSpeedLockFeedbackEnabled) {
                                            showOfflineFeedback(localizedString(R.string.w13_offline_speed_unlocked, "已解除倍速锁定"))
                                        }
                                    } else if (shouldLockLongPressSpeedInTargetZone(
                                            isLongPressing = isLongPressing,
                                            alreadyLocked = longPressSpeedLocked,
                                            currentPointerY = change.position.y,
                                            containerHeightPx = size.height.toFloat(),
                                            lockZoneHeightPx = lockZonePx,
                                            accumulatedDragYPx = accumulatedDragY,
                                            minDragDistancePx = minDragPx,
                                        )
                                    ) {
                                        longPressSpeedLocked = true
                                        longPressSlideSession.flushPendingSpeedIfNeeded(effectiveLongPressSpeed) {
                                            player.setPlaybackSpeed(it)
                                        }
                                        playerGestureHaptic(com.android.purebilibili.core.util.HapticType.MEDIUM)
                                        if (currentLongPressSpeedLockFeedbackEnabled) {
                                            val spdLabel = formatLongPressSpeedLabel(effectiveLongPressSpeed); showOfflineFeedback(localizedString(R.string.w13_offline_speed_locked_fmt, "已锁定 $spdLabel", spdLabel))
                                        }
                                    }
                                }
                                change.consume()
                            },
                        )
                    } finally {
                        finishLongPressSpeedGesture()
                    }
                }
                // 点击与双击
                .pointerInput(
                    player,
                    playbackFailure,
                    isScreenLocked,
                    isOfflineInPipMode,
                    playerInteractionSettings.doubleTapSeekEnabled,
                    playerInteractionSettings.seekForwardSeconds,
                    playerInteractionSettings.seekBackwardSeconds,
                ) {
                    if (playbackFailure != null || isOfflineInPipMode) return@pointerInput
                    detectPlayerTapGestures(
                        doubleTapSlopPx = android.view.ViewConfiguration.get(context).scaledDoubleTapSlop.toFloat(),
                        detectDoubleTap = !isScreenLocked,
                        onTap = { showControls = !showControls },
                        onDoubleTap = { offset ->
                            if (isScreenLocked) return@detectPlayerTapGestures
                            val action = resolveFullscreenDoubleTapAction(
                                relativeX = offset.x / size.width,
                                doubleTapSeekEnabled = playerInteractionSettings.doubleTapSeekEnabled,
                                playWhenReady = player.playWhenReady,
                                isPlaying = player.isPlaying,
                                playbackState = player.playbackState,
                            )
                            val deltaSeconds = when (action) {
                                FullscreenDoubleTapAction.SeekForward -> playerInteractionSettings.seekForwardSeconds
                                FullscreenDoubleTapAction.SeekBackward -> -playerInteractionSettings.seekBackwardSeconds
                                FullscreenDoubleTapAction.TogglePlayPause -> {
                                    togglePlayerPlaybackFromUserAction(player)
                                    playerGestureHaptic(com.android.purebilibili.core.util.HapticType.LIGHT)
                                    return@detectPlayerTapGestures
                                }
                            }
                            playerSeekHaptic(com.android.purebilibili.core.util.HapticType.LIGHT)
                            val targetPosition = resolveRelativeSeekTargetPosition(
                                currentPositionMs = player.currentPosition,
                                deltaMs = deltaSeconds * 1000L,
                                durationMs = player.duration,
                            )
                            seekToPosition(targetPosition)
                            if (deltaSeconds > 0 && doubleTapJumpAheadEnabled) {
                                resolveDoubleTapJumpAheadCandidate(
                                    currentPositionMs = targetPosition,
                                    durationMs = player.duration,
                                    viewPoints = currentViewPoints,
                                    pbpRidgeSamples = emptyList(),
                                )?.let { candidate ->
                                    jumpAheadCandidate = candidate
                                    jumpAheadGeneration++
                                }
                            }
                            val feedback = nextFullscreenSeekFeedbackEvent(seekFeedbackGeneration, deltaSeconds)
                            seekFeedbackGeneration = feedback.generation
                            seekFeedbackText = feedback.text
                            seekFeedbackVisible = true
                        },
                    )
                }
                .pointerInput(
                    player, isFullscreen, isScreenLocked, isOfflineInPipMode, playbackFailure, canOpenEpisodeSheet,
                    playerInteractionSettings.fullscreenSwipeUpMoreEnabled,
                ) {
                    if (!isFullscreen || isScreenLocked || isOfflineInPipMode || playbackFailure != null || !canOpenEpisodeSheet ||
                        !playerInteractionSettings.fullscreenSwipeUpMoreEnabled
                    ) return@pointerInput
                    val halfWidthPx = 160.dp.toPx()
                    val zoneHeightPx = FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.dp.toPx()
                    val systemBottomEdgeExclusionPx = 24.dp.toPx()
                    val triggerDistancePx = 20.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (showControls || showEpisodeSheet ||
                            down.position.y < size.height - zoneHeightPx ||
                            down.position.y >= size.height - systemBottomEdgeExclusionPx ||
                            abs(down.position.x - size.width / 2f) > halfWidthPx
                        ) return@awaitEachGesture
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.size != 1) break
                            val change = event.changes.single()
                            if (!change.pressed || change.isConsumed) break
                            val drag = change.position - down.position
                            if (drag.y < -triggerDistancePx && abs(drag.y) > abs(drag.x)) {
                                change.consume()
                                playerSeekHaptic(com.android.purebilibili.core.util.HapticType.LIGHT)
                                showEpisodeSheet = true
                                break
                            }
                        }
                    }
                }
                .then(
                    if (!task.isAudioOnly && playbackFailure == null) Modifier.videoPlayerMultiTouchGestures(
                        currentPlaybackIdentity = task.id,
                        player = player,
                        isFullscreen = isFullscreen,
                        isInPipMode = isOfflineInPipMode,
                        isScreenLocked = isScreenLocked,
                        twoFingerSpeedMode = twoFingerSpeedMode,
                        playbackSpeedOptions = playbackSpeedOptions,
                        isPortraitFullscreen = false,
                        callbacks = multiTouchCallbacks,
                    ) else Modifier
                )
        ) {
            // 画面比例只约束视频视口；悬停态（Tabletop）收进上半屏，控制条留于下半屏。
            BoxWithConstraints(
                modifier = Modifier
                    .tabletopUpperViewportLayout(
                        enabled = appWindowAdaptiveInfo.posture == AppFoldPosture.Tabletop,
                        adaptiveInfo = appWindowAdaptiveInfo,
                    )
                    .fillMaxSize()
                    .clipToBounds(),
                contentAlignment = Alignment.Center,
            ) {
                val density = LocalDensity.current
                val viewport = remember(maxWidth, maxHeight, density, viewportAspectRatio, playerVideoSize) {
                    with(density) {
                        resolveVideoViewportLayout(
                            containerWidth = maxWidth.roundToPx(),
                            containerHeight = maxHeight.roundToPx(),
                            aspectRatio = viewportAspectRatio,
                            videoWidth = playerVideoSize.width,
                            videoHeight = playerVideoSize.height,
                        )
                    }
                }
                val resizeMode = viewportAspectRatio.playerResizeMode
                LaunchedEffect(playerView, player, viewport, resizeMode, playerVideoSize) {
                    playerView?.let { view ->
                        schedulePlayerViewViewportRefresh(
                            playerView = view,
                            resizeMode = resizeMode,
                            expectedWidth = viewport.width,
                            expectedHeight = viewport.height,
                            videoWidth = playerVideoSize.width,
                            videoHeight = playerVideoSize.height,
                        )
                    }
                }
                val sharedSurfaceVisible = com.android.purebilibili.navigation3.LocalNavigationSharedSurfaceVisible.current
                com.android.purebilibili.core.ui.foldable.ReportActiveFoldableSurfaceView(
                    active = !useTextureSurface,
                )
                key(useTextureSurface) {
                    AndroidView(
                        factory = { ctx ->
                            createVideoPlayerView(ctx, useTextureSurface).apply {
                                setEnableComposeSurfaceSyncWorkaround(true)
                                this.player = player
                                useController = false
                                this.resizeMode = resizeMode
                                keepScreenOn = keepOfflinePlaybackAwake
                                visibility = if (sharedSurfaceVisible) android.view.View.VISIBLE else android.view.View.INVISIBLE
                                playerView = this
                            }
                        },
                        update = { view ->
                            view.player = player
                            view.resizeMode = resizeMode
                            view.keepScreenOn = keepOfflinePlaybackAwake
                            view.visibility = if (sharedSurfaceVisible) android.view.View.VISIBLE else android.view.View.INVISIBLE
                        },
                        onRelease = { view ->
                            cancelPlayerViewViewportRefresh(view)
                            view.player = null
                            if (playerView === view) playerView = null
                        },
                        modifier = with(density) {
                            Modifier.requiredSize(viewport.width.toDp(), viewport.height.toDp())
                                .graphicsLayer {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                    translationX = zoomPanX
                                    translationY = zoomPanY
                                }
                        },
                    )
                }
                // 封面常驻就绪，避免返回隐藏 PlayerView 首帧才异步挂载封面造成闪黑。
                if (task.cover.isNotBlank()) {
                    PageAwareAsyncImage(
                        model = task.cover,
                        contentDescription = if (!sharedSurfaceVisible) task.title else null,
                        contentScale = ContentScale.Crop,
                        modifier = with(density) {
                            Modifier
                                .requiredSize(viewport.width.toDp(), viewport.height.toDp())
                                .graphicsLayer {
                                    alpha = if (!sharedSurfaceVisible) 1f else 0f
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                    translationX = zoomPanX
                                    translationY = zoomPanY
                                }
                        },
                    )
                }
            }

            if (danmakuAvailable) {
                val sharedDanmakuVisible = com.android.purebilibili.navigation3.LocalNavigationSharedSurfaceVisible.current
                val useIndependentDanmakuSurface = shouldUseIndependentDanmakuSurface(
                    useTextureVideoSurface = useTextureSurface,
                    anime4kActive = false,
                    isInPipMode = isOfflineInPipMode,
                    exposesLetterboxOutsideVideo = isFullscreen &&
                        viewportAspectRatio != VideoAspectRatio.FILL &&
                        viewportAspectRatio != VideoAspectRatio.STRETCH,
                )
                val danmakuOverlayVisible = showDanmakuLayer && sharedDanmakuVisible
                val danmakuTargetFrameRateHz = rememberPlayerDanmakuTargetFrameRateHz(
                    danmakuRenderLoad = danmakuManager.danmakuRenderLoad,
                    player = player,
                    isPlaying = isPlaying && danmakuOverlayVisible && !task.isAudioOnly,
                    videoSurfaceView = playerView?.videoSurfaceView,
                )
                key(danmakuManager, useIndependentDanmakuSurface) {
                    val lastTargetFrameRateRef = remember { floatArrayOf(0f) }
                    AndroidView(
                        factory = { ctx ->
                            DanmakuRenderView(
                                context = ctx,
                                usesIndependentSurface = useIndependentDanmakuSurface,
                            ).apply {
                                danmakuManager.useFullscreenTextSize = isFullscreen
                                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                configureAsPassiveDanmakuOverlay()
                                setSurfaceOverlayVisible(danmakuOverlayVisible)
                                engine.setTargetFrameRateHz(danmakuTargetFrameRateHz)
                                lastTargetFrameRateRef[0] = danmakuTargetFrameRateHz
                                danmakuManager.attachView(this)
                            }
                        },
                        update = { view ->
                            danmakuManager.useFullscreenTextSize = isFullscreen
                            view.visibility = if (danmakuOverlayVisible) {
                                android.view.View.VISIBLE
                            } else {
                                android.view.View.GONE
                            }
                            view.setSurfaceOverlayVisible(danmakuOverlayVisible)
                            if (lastTargetFrameRateRef[0] != danmakuTargetFrameRateHz) {
                                view.engine.setTargetFrameRateHz(danmakuTargetFrameRateHz)
                                lastTargetFrameRateRef[0] = danmakuTargetFrameRateHz
                            }
                            if (view.width > 0 && view.height > 0) {
                                val sizeTag = "${view.width}x${view.height}"
                                if (view.tag != sizeTag) {
                                    view.tag = sizeTag
                                    danmakuManager.attachView(view)
                                }
                            }
                        },
                        onRelease = { view ->
                            if (lastTargetFrameRateRef[0] != 0f) {
                                view.engine.setTargetFrameRateHz(0f)
                                lastTargetFrameRateRef[0] = 0f
                            }
                            danmakuManager.detachView(view)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // 2. 封面图（播放前显示，或是纯音频模式常驻显示）
            val showCover = (!player.isPlaying && player.playbackState == Player.STATE_IDLE) || task.isAudioOnly
            AnimatedVisibility(visible = showCover, enter = fadeIn(), exit = fadeOut()) {
                PageAwareAsyncImage(
                    model = coverModel,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().background(Color.Black)
                )
            }

            if (!task.isAudioOnly) {
                PiliExternalSubtitleOverlay(
                    tools = subtitleTools,
                    isFullscreen = isFullscreen,
                    controlsVisible = showControls,
                    bottomControlsHeightPx = bottomControlsHeightPx,
                    modifier = Modifier.matchParentSize(),
                )
            }

            // 3. 手势指示器（亮度/音量/进度）
            if (isGestureVisible && gestureMode == VideoGestureMode.Seek) {
                OfflineSeekGestureFeedback(
                    seekTargetTimeState = seekTargetTimeState,
                    startPosition = startPosition,
                    durationMs = player.duration,
                    glassEnabled = LocalAppThemeConfig.current.playerGlassEnabled,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            val offlinePlayerGlassEnabled = LocalAppThemeConfig.current.playerGlassEnabled
            GestureLevelOverlayHost(
                visible = isGestureVisible &&
                    (gestureMode == VideoGestureMode.Brightness || gestureMode == VideoGestureMode.Volume),
                mode = gestureMode,
                percentProvider = { gesturePercent },
                compact = !isFullscreen,
                glassBackdrop = com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop.current
                    .takeIf { offlinePlayerGlassEnabled },
                glassEnabled = offlinePlayerGlassEnabled,
            )

            PlayerSeekFeedback(
                visible = seekFeedbackVisible,
                seekFeedbackText = seekFeedbackText,
                uiLayoutPolicy = uiLayoutPolicy,
                modifier = Modifier.align(Alignment.Center),
                generation = seekFeedbackGeneration,
            )

            VideoPlayerJumpAheadChip(
                candidate = jumpAheadCandidate,
                generation = jumpAheadGeneration,
                enabled = doubleTapJumpAheadEnabled && playbackFailure == null,
                isFullscreen = isFullscreen,
                isInPipMode = isOfflineInPipMode,
                isScreenLocked = isScreenLocked,
                onJumpAhead = ::seekToPosition,
                onClearCandidate = { jumpAheadCandidate = null },
            )

            TwoFingerSpeedFeedbackOverlay(
                visible = isFullscreen && !isScreenLocked && playbackFailure == null && twoFingerSpeedFeedbackVisible,
                speed = twoFingerSpeedFeedback,
                mode = twoFingerSpeedMode,
            )

            PlayerOrientationHint(
                visible = showZoomSnapHint,
                orientationHintText = stringResource(R.string.w13_offline_scaled_fill),
                gestureMotionSpec = gestureMotionSpec,
                modifier = Modifier.align(Alignment.Center).padding(bottom = 196.dp),
            )

            SwipeToFullscreenHint(
                visible = isGestureVisible && showFullscreenSwipeHint,
                progressProvider = { fullscreenSwipeProgress },
                isFullscreen = isFullscreen,
            )

            PlayerSpeedLockZones(
                visible = speedLockEnabled && isLongPressing && !longPressSpeedLocked,
                longPressSpeedLockSensitivity = speedLockSensitivity,
                gestureMotionSpec = gestureMotionSpec,
                modifier = Modifier.matchParentSize(),
            )

            PlayerLongPressSpeedHint(
                visible = isLongPressing && !isScreenLocked && !playerInteractionSettings.longPressSpeedHintHidden &&
                    !longPressSpeedHintDismissed,
                longPressSpeedLocked = longPressSpeedLocked,
                effectiveLongPressSpeed = effectiveLongPressSpeed,
                slideMode = longPressSlideMode,
                isSlidingSpeed = longPressSlideSession.isSlidingSpeed,
                hintStyle = playerInteractionSettings.longPressSpeedHintStyle,
                longPressSpeedLockEnabled = speedLockEnabled,
                isLongPressing = isLongPressing,
                longPressSpeedHintScale = playerInteractionSettings.longPressSpeedHintScale,
                longPressSpeedHintAlpha = playerInteractionSettings.longPressSpeedHintAlpha,
                longPressSpeedHintCloseEnabled = playerInteractionSettings.longPressSpeedHintCloseEnabled,
                gestureMotionSpec = gestureMotionSpec,
                onDismiss = { longPressSpeedHintDismissed = true },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp),
            )

            val nextEpisodeLabel = stringResource(R.string.w13_next_ep)
            NextWatchOverlay(
                player = player,
                mediaKey = "offline:${task.id}",
                eligible = !showControls && !isScreenLocked && playbackFailure == null && !task.isAudioOnly &&
                    gestureMode == VideoGestureMode.None && !isLongPressing && !isMultiTouchActive &&
                    resolvePlaybackCompletionRepeatMode(completionBehavior) != Player.REPEAT_MODE_ONE,
                resolve = {
                    episodeQueue.getOrNull(currentEpisodeIndex + 1)?.let { next ->
                        com.android.purebilibili.feature.video.playback.next.NextWatchSuggestion(
                            task.bvid, task.cid, next.bvid, next.cid, next.title, next.cover, nextEpisodeLabel,
                            playlistIndex = currentEpisodeIndex + 1
                        )
                    }
                },
                play = { target ->
                    val next = episodeQueue.getOrNull(target.playlistIndex ?: -1)
                    if (target.sourceBvid == task.bvid && target.sourceCid == task.cid &&
                        next != null && next.bvid == target.bvid && next.cid == target.cid) {
                        switchEpisode(next.id)
                        true
                    } else false
                },
                fallbackFromCountdown = true,
            )

            // 6. 顶部渐变遮罩
            AnimatedVisibility(
                visible = showControls && !isScreenLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)
                            )
                        )
                )
            }

            // 7. 底部渐变遮罩
            AnimatedVisibility(
                visible = showControls && !isScreenLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                            )
                        )
                )
            }

            // 8. 顶部控制栏
            AnimatedVisibility(
                visible = showControls && !isScreenLocked,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it },
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIconButton(onClick = { if (isFullscreen) toggleFullscreen() else onBack() }) {
                        AppIcon(
                            backIcon,
                            contentDescription = stringResource(R.string.w13_back),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(AppSpacingTokens.Small))

                    AppText(
                        text = resolveOfflinePlayerDisplayTitle(task),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )

                    if (canOpenEpisodeSheet) {
                        Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                        AppSurface(
                            onClick = { showEpisodeSheet = true },
                            color = Color.White.copy(alpha = 0.16f),
                            shape = AppShapes.container(ContainerLevel.Pill),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                AppIcon(
                                    imageVector = Icons.Outlined.List,
                                    contentDescription = stringResource(if (episodeQueue.size > 1) R.string.w13_episodes_short else R.string.w13_local_cache),
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                AppText(
                                    text = if (episodeQueue.size > 1 && currentEpisodeIndex >= 0) {
                                        "${currentEpisodeIndex + 1}/${episodeQueue.size}"
                                    } else {
                                        stringResource(R.string.w13_offline_library_count_fmt, allOfflinePlayableEpisodes.size)
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }

            val offlineDensity = LocalDensity.current
            val offlineConfig = LocalConfiguration.current
            val offlineTabletopPolicy = if (appWindowAdaptiveInfo.posture == AppFoldPosture.Tabletop) {
                com.android.purebilibili.core.util.resolvePlayerTabletopLayoutPolicy(
                    foldPosture = appWindowAdaptiveInfo.posture,
                    hingeOrientation = appWindowAdaptiveInfo.foldingFeature.hingeOrientation,
                    hingeTopPx = appWindowAdaptiveInfo.foldingFeature.hingeBounds?.top,
                    hingeBottomPx = appWindowAdaptiveInfo.foldingFeature.hingeBounds?.bottom,
                    windowWidthPx = with(offlineDensity) { offlineConfig.screenWidthDp.dp.roundToPx() },
                    windowHeightPx = with(offlineDensity) { offlineConfig.screenHeightDp.dp.roundToPx() },
                    density = offlineDensity.density,
                )
            } else null
            val offlineTabletopLowerTopDp = offlineTabletopPolicy?.lowerControlTopDp?.dp
            Box(
                modifier = if (offlineTabletopLowerTopDp != null) {
                    Modifier.fillMaxSize().padding(top = offlineTabletopLowerTopDp, bottom = 72.dp)
                } else {
                    Modifier.fillMaxSize()
                },
            ) {
                AnimatedVisibility(
                    visible = isFullscreen && (showControls || offlineTabletopLowerTopDp != null) && playbackFailure == null &&
                        (playerOverlaySettings.showFullscreenLockButton || isScreenLocked),
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.CenterStart)
                        .playerLockSafeArea(WindowInsets.safeDrawing)
                        .padding(start = 4.dp),
                ) {
                    PlayerControlsBackdropHost(enabled = LocalAppThemeConfig.current.playerGlassEnabled) {
                        FullscreenLockButton(
                            visualState = resolveFullscreenLockButtonVisualState(isScreenLocked),
                            onClick = {
                                isScreenLocked = !isScreenLocked
                                playerGestureHaptic(com.android.purebilibili.core.util.HapticType.LIGHT)
                                showOfflineFeedback(context.getString(if (isScreenLocked) R.string.w13_screen_locked else R.string.w13_screen_unlocked))
                            },
                            cornerRadiusDp = 8,
                            iconSizeDp = 15,
                        )
                    }
                }
            }

            PlayerRestorePictureButton(
                visible = showControls && !isMultiTouchActive && playbackFailure == null && !isScreenLocked,
                scaleProvider = { zoomScale },
                showScaleBadge = pinchZoomSnapAndBadgeEnabled,
                uiLayoutPolicy = uiLayoutPolicy,
                onRestore = ::restorePicture,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = uiLayoutPolicy.restoreButtonBottomOffsetDp.dp),
            )

            SponsorSkipButton(
                segment = offlineSponsor.manualSegment,
                visible = offlineSponsor.manualSegment != null && !isScreenLocked,
                onSkip = { offlineSponsor.manualSegment?.UUID?.let(offlineSponsor::skip) },
                onDismiss = offlineSponsor::dismissPrompt,
                onVote = null,
                modifier = Modifier.align(Alignment.BottomEnd).padding(
                    bottom = with(LocalDensity.current) {
                        (if (showControls) bottomControlsHeightPx else 0).toDp()
                    } + 12.dp,
                    end = 8.dp,
                ),
            )

            // 9. 底部控制栏
            AnimatedVisibility(
                visible = showControls && !isScreenLocked,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { bottomControlsHeightPx = it.height }
                        .navigationBarsPadding()
                        .padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.Small)
                ) {
                    // 进度条
                    OfflineProgressBarSlot(
                        progressState = progressStateHolder,
                        viewPoints = task.viewPoints.orEmpty(),
                        sponsorMarkers = offlineSponsor.markers,
                        scrubbingConfig = VideoProgressScrubbingConfig(
                            fineScrubbingEnabled = playerOverlaySettings.progressFineScrubbingEnabled,
                            snapAndOriginCancelEnabled = playerOverlaySettings.progressSnapAndOriginCancelEnabled,
                            relativeDragEnabled = playerOverlaySettings.progressRelativeDragEnabled,
                        ),
                        onSeek = ::seekToPosition,
                    )

                    if (offlineSponsor.segmentInfo.isNotEmpty()) {
                        AppTextButton(onClick = { showSponsorSegments = true }) { AppText(stringResource(R.string.w13_segment_info)) }
                    }

                    Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))

                    if (canOpenEpisodeSheet) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = AppSpacingTokens.ExtraSmall),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)
                        ) {
                            if (episodeQueue.size > 1 && currentEpisodeIndex >= 0) {
                                AppSurface(
                                    onClick = {
                                        val previousTask = episodeQueue.getOrNull(currentEpisodeIndex - 1) ?: return@AppSurface
                                        switchEpisode(previousTask.id)
                                    },
                                    enabled = currentEpisodeIndex > 0,
                                    color = Color.White.copy(alpha = if (currentEpisodeIndex > 0) 0.15f else 0.08f),
                                    shape = AppShapes.container(ContainerLevel.Chip)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AppIcon(
                                            Icons.Outlined.SkipPrevious,
                                            contentDescription = stringResource(R.string.w13_prev_ep),
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                                        AppText(stringResource(R.string.w13_prev_ep), color = Color.White, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                            AppSurface(
                                onClick = { showEpisodeSheet = true },
                                color = Color.White.copy(alpha = 0.15f),
                                shape = AppShapes.container(ContainerLevel.Chip),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    AppIcon(
                                        imageVector = Icons.Outlined.List,
                                        contentDescription = stringResource(R.string.w13_episode_list_cd),
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    AppText(
                                        text = if (episodeQueue.size > 1 && currentEpisodeIndex >= 0) {
                                            stringResource(R.string.w13_offline_ep_progress_fmt, currentEpisodeIndex + 1, episodeQueue.size)
                                        } else {
                                            stringResource(R.string.w13_offline_switch_cache_fmt, allOfflinePlayableEpisodes.size)
                                        },
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                            if (episodeQueue.size > 1 && currentEpisodeIndex >= 0) {
                                AppSurface(
                                    onClick = {
                                        val nextTask = episodeQueue.getOrNull(currentEpisodeIndex + 1) ?: return@AppSurface
                                        switchEpisode(nextTask.id)
                                    },
                                    enabled = currentEpisodeIndex < episodeQueue.lastIndex,
                                    color = Color.White.copy(alpha = if (currentEpisodeIndex < episodeQueue.lastIndex) 0.15f else 0.08f),
                                    shape = AppShapes.container(ContainerLevel.Chip)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AppText(stringResource(R.string.w13_next_ep), color = Color.White, style = MaterialTheme.typography.labelMedium)
                                        Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                                        AppIcon(
                                            Icons.Outlined.SkipNext,
                                            contentDescription = stringResource(R.string.w13_next_ep),
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 控制按钮行
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeControlColors = resolveAdaptivePrimaryAccentColors(MaterialTheme.colorScheme)
                        // 播放/暂停按钮
                        AppIconButton(
                            onClick = { togglePlayerPlaybackFromUserAction(player) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            AppIcon(
                                if (isPlaying) Icons.Outlined.Pause else playIcon,
                                contentDescription = stringResource(if (isPlaying) R.string.w13_pause else R.string.w13_play),
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        // 时间显示
                        OfflineDurationText(progressState = progressStateHolder)

                        Spacer(modifier = Modifier.weight(1f))

                        val speedHighlighted = abs(observedPlaybackSpeed - 1.0f) > 0.01f
                        AppSurface(
                            onClick = { showSpeedSheet = true },
                            color = if (speedHighlighted) {
                                activeControlColors.backgroundColor.copy(alpha = 0.9f)
                            } else {
                                Color.White.copy(alpha = 0.15f)
                            },
                            shape = AppShapes.container(ContainerLevel.Chip),
                            modifier = Modifier
                                .height(40.dp)
                                .onGloballyPositioned { coordinates ->
                                    val bounds = coordinates.boundsInWindow()
                                    speedMenuAnchor = IntRect(
                                        bounds.left.roundToInt(),
                                        bounds.top.roundToInt(),
                                        bounds.right.roundToInt(),
                                        bounds.bottom.roundToInt(),
                                    )
                                }
                                .appGlassMenuSource(
                                    speedMenuSource,
                                    onOpen = { showSpeedSheet = true },
                                ),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            ) {
                                AppText(
                                    text = if (speedHighlighted) {
                                        formatLongPressSpeedLabel(observedPlaybackSpeed)
                                    } else {
                                        stringResource(R.string.w13_playback_speed)
                                    },
                                    color = if (speedHighlighted) activeControlColors.contentColor else Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        if (danmakuAvailable) {
                            AppSurface(
                                onClick = { danmakuEnabled = !danmakuEnabled },
                                color = if (danmakuEnabled) {
                                    activeControlColors.backgroundColor.copy(alpha = 0.9f)
                                } else {
                                    Color.White.copy(alpha = 0.15f)
                                },
                                shape = AppShapes.container(ContainerLevel.Chip),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    AppIcon(
                                        commentIcon,
                                        contentDescription = stringResource(if (danmakuEnabled) R.string.w13_close_dm else R.string.w13_open_dm),
                                        tint = if (danmakuEnabled) activeControlColors.contentColor else Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        if (!task.isAudioOnly) {
                            val subtitleActive = subtitleTools.controls.trackAvailable && subtitleTools.controls.enabled
                            AppSurface(
                                onClick = { showSubtitleSheet = true },
                                color = if (subtitleActive) {
                                    activeControlColors.backgroundColor.copy(alpha = 0.9f)
                                } else {
                                    Color.White.copy(alpha = 0.15f)
                                },
                                shape = AppShapes.container(ContainerLevel.Chip),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    AppIcon(
                                        imageVector = if (subtitleActive) {
                                            Icons.Filled.ClosedCaption
                                        } else {
                                            Icons.Outlined.ClosedCaptionOff
                                        },
                                        contentDescription = stringResource(R.string.w13_subtitle_settings),
                                        tint = if (subtitleActive) activeControlColors.contentColor else Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        // 📺 全屏按钮
                        AppSurface(
                            onClick = { toggleFullscreen() },
                            color = if (!isFullscreen) {
                                activeControlColors.backgroundColor.copy(alpha = 0.9f)
                            } else {
                                Color.White.copy(alpha = 0.15f)
                            },
                            shape = AppShapes.container(ContainerLevel.Chip),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                AppIcon(
                                    if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                    contentDescription = stringResource(if (isFullscreen) R.string.w13_exit_fullscreen else R.string.w13_fullscreen),
                                    tint = if (!isFullscreen) activeControlColors.contentColor else Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 10. 中央播放按钮（暂停时显示）
            AnimatedVisibility(
                visible = showControls && !isScreenLocked && !isPlaying && playbackFailure == null,
                modifier = Modifier.align(Alignment.Center),
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                AppSurface(
                    onClick = {
                        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                        player.play()
                    },
                    color = Color.Black.copy(alpha = 0.5f),
                    shape = CircleShape,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AppIcon(
                            playIcon,
                            contentDescription = stringResource(R.string.w13_play),
                            tint = Color.White.copy(alpha = 0.95f),
                            modifier = Modifier.size(42.dp)
                        )
                    }
                }
            }
            playbackFailure?.let { failure ->
                Box(
                    modifier = Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.9f))
                        .pointerInput(failure) { detectTapGestures(onTap = {}) }
                        .safeDrawingPadding()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AppText(stringResource(R.string.w13_playback_failed), color = Color.White, style = MaterialTheme.typography.titleLarge)
                        AppText(
                            failure.message,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        if (failure.canRetry) {
                            AppButton(onClick = {
                                playbackFailure = null
                                showControls = true
                                prepareEpisode(task, file, lastKnownPlaybackPosition, play = true)
                            }) { AppText(stringResource(R.string.w13_replay)) }
                        }
                        AppTextButton(onClick = onBack) { AppText(stringResource(R.string.w13_back), color = Color.White) }
                    }
                }
            }

            PlayerFeedbackSnackbarHost(
                hostState = offlineSnackbarHostState,
                hintAlpha = playerInteractionSettings.longPressSpeedHintAlpha,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (isFullscreen) 24.dp else 12.dp),
            )
        }
    }
    val latestOfflinePlayerSurface = androidx.compose.runtime.rememberUpdatedState(offlinePlayerSurface)
    val movableOfflinePlayerSurface = remember {
        androidx.compose.runtime.movableContentOf {
            latestOfflinePlayerSurface.value()
        }
    }
    // 无二级内容的播放器仅避让物理遮挡铰链；软折痕跨整窗，避免半开下半屏留黑。
    val offlineOccludingHingePresent = appWindowAdaptiveInfo.foldingFeature
        .layoutHinges()
        .any { it.isOccluding }
    if (offlineOccludingHingePresent) {
        com.android.purebilibili.core.ui.adaptive.AppHingePaneLayout(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            primaryContent = movableOfflinePlayerSurface,
        )
    } else {
        movableOfflinePlayerSurface()
    }

    sponsorConfig?.let { config ->
        if (showSponsorSegments && offlineSponsor.segmentInfo.isNotEmpty()) {
            PlayerSponsorSegmentsPanel(
                markers = offlineSponsor.segmentInfo,
                behaviorForCategory = config::behaviorFor,
                minimumSegmentDurationSeconds = config.minimumSegmentDurationSeconds,
                categoryColors = config.categoryColorHex,
                onSeek = ::seekToPosition,
                onSkip = offlineSponsor::skip,
                onVote = { _, _ -> },
                onChangeCategory = { _, _ -> },
                onDismiss = { showSponsorSegments = false },
                allowVoting = false,
            )
        }
    }

    if (showSubtitleSheet && !task.isAudioOnly) {
        OfflineSubtitleControlSheet(
            subtitleTools = subtitleTools,
            isRefreshingSubtitle = isRefreshingSubtitle,
            onDismiss = { showSubtitleSheet = false },
            onRefreshSubtitle = {
                if (!NetworkUtils.isNetworkAvailable(context)) {
                    showOfflineFeedback(context.getString(R.string.w13_offline_no_net_sub))
                } else if (!isRefreshingSubtitle) {
                    isRefreshingSubtitle = true
                    feedbackScope.launch {
                        try {
                            DownloadManager.refreshTaskSubtitle(task.id)
                                .onSuccess { count ->
                                    showOfflineFeedback(context.getString(R.string.w13_offline_cached_subs_fmt, count))
                                }
                                .onFailure { error ->
                                    showOfflineFeedback(error.message ?: context.getString(R.string.w13_offline_fetch_sub_failed))
                                }
                        } finally {
                            isRefreshingSubtitle = false
                        }
                    }
                }
            },
        )
    }

    if (showEpisodeSheet && canOpenEpisodeSheet) {
        OfflineEpisodePickerSheet(
            episodes = episodeQueue,
            allOfflineEpisodes = allOfflinePlayableEpisodes,
            currentTaskId = task.id,
            groupTitle = task.groupTitle?.takeIf { it.isNotBlank() } ?: task.title,
            onSelectEpisode = { targetTask ->
                showEpisodeSheet = false
                if (targetTask.id != task.id) {
                    switchEpisode(targetTask.id)
                }
            },
            onDeleteEpisode = { targetTask ->
                if (targetTask.id != task.id) {
                    feedbackScope.launch {
                        DownloadManager.removeTask(targetTask.id)
                        AppStatusPillBus.showOrToast(
                            context,
                            context.getString(R.string.w13_offline_deleted_target_fmt, targetTask.episodeLabel ?: targetTask.title)
                        )
                    }
                }
            },
            onDismiss = { showEpisodeSheet = false },
        )
    }

    val anchoredGlassMenus = com.android.purebilibili.core.ui.components.appGlassMenuAvailable()
    CompositionLocalProvider(
        com.android.purebilibili.core.ui.components.LocalAppGlassMenuSource provides speedMenuSource,
    ) {
        if (showSpeedSheet) {
            PlayerNativeMenuTheme {
                SpeedSelectionMenuDialog(
                    currentSpeed = observedPlaybackSpeed,
                    onSpeedSelected = { speed ->
                        applyExplicitPlaybackSpeed(speed)
                        rememberExplicitPlaybackSpeed(speed)
                        showSpeedSheet = false
                    },
                    onDismiss = { showSpeedSheet = false },
                    anchorBounds = speedMenuAnchor.takeIf { anchoredGlassMenus },
                    placement = if (anchoredGlassMenus) {
                        SpeedSelectionMenuPlacement.ANCHOR_END
                    } else if (isFullscreen) {
                        SpeedSelectionMenuPlacement.RIGHT_SIDE
                    } else {
                        SpeedSelectionMenuPlacement.CENTER
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun OfflineEpisodePickerSheet(
    episodes: List<DownloadTask>,
    allOfflineEpisodes: List<DownloadTask> = episodes,
    currentTaskId: String,
    groupTitle: String,
    onSelectEpisode: (DownloadTask) -> Unit,
    onDeleteEpisode: ((DownloadTask) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var pendingDeleteEpisode by remember { mutableStateOf<DownloadTask?>(null) }
    var showAllLibrary by remember(currentTaskId) { mutableStateOf(false) }
    val hasOtherEpisodes = allOfflineEpisodes.size > episodes.size
    val displayingAll = hasOtherEpisodes && (episodes.size <= 1 || showAllLibrary)
    val activeList = if (displayingAll) allOfflineEpisodes else episodes
    val currentIndex = activeList.indexOfFirst { it.id == currentTaskId }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 2).coerceAtLeast(0))
    val isCollectionGroup = remember(activeList, displayingAll) {
        displayingAll ||
            activeList.map { it.bvid }.distinct().size > 1 ||
            activeList.any {
                it.groupKey?.let { key ->
                    key.startsWith("season:") ||
                        key.startsWith("collection:") ||
                        key.startsWith("ugc:")
                } == true ||
                    it.isCourse ||
                    it.pgcSeasonId > 0L
            }
    }
    var episodeQuery by remember(currentTaskId) { mutableStateOf("") }
    val filteredEpisodes = remember(activeList, episodeQuery) {
        val trimmed = episodeQuery.trim()
        activeList.mapIndexedNotNull { idx, item ->
            if (
                trimmed.isEmpty() ||
                PinyinUtils.matches(item.title, trimmed) ||
                (!item.episodeLabel.isNullOrBlank() && PinyinUtils.matches(item.episodeLabel, trimmed)) ||
                (!item.groupTitle.isNullOrBlank() && PinyinUtils.matches(item.groupTitle, trimmed)) ||
                item.bvid.contains(trimmed, ignoreCase = true)
            ) {
                idx to item
            } else {
                null
            }
        }
    }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        useWindowPredictiveBack = true,
    ) {
        StatusBarScrollableContent(listState, enabled = pendingDeleteEpisode == null, overlay = true)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = if (displayingAll) stringResource(R.string.w13_offline_all_cache) else groupTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                AppText(
                    text = "${currentIndex + 1}/${activeList.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText(),
                )
            }
            if (episodes.size > 1 && hasOtherEpisodes) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilterChip(
                        selected = !showAllLibrary,
                        onClick = { showAllLibrary = false },
                        label = { AppText(stringResource(R.string.w13_offline_cur_list_fmt, episodes.size)) },
                    )
                    AppFilterChip(
                        selected = showAllLibrary,
                        onClick = { showAllLibrary = true },
                        label = { AppText(stringResource(R.string.w13_offline_all_cache_fmt, allOfflineEpisodes.size)) },
                    )
                }
            }
            if (activeList.size > 6) {
                AppLiquidAwareSearchField(
                    query = episodeQuery,
                    onQueryChange = { episodeQuery = it },
                    placeholder = stringResource(R.string.w13_offline_search_hint),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(
                    filteredEpisodes,
                    key = { _, pair -> pair.second.id },
                    contentType = { _, _ -> "offline_episode" },
                ) { _, (index, item) ->
                    val selected = item.id == currentTaskId
                    val itemTitle = resolveMultiPartRowTitle(item, index, isCollectionGroup = isCollectionGroup)
                    val meta = buildString {
                        append(item.qualityDesc)
                        if (item.duration > 0) {
                            append(" · ")
                            append(FormatUtils.formatDuration(item.duration))
                        }
                        if (item.localSubtitlePaths.isNotEmpty()) append(localizedString(R.string.w13_dl_dot_subtitle, " · 字幕"))
                        if (item.localDanmakuSegmentPaths.isNotEmpty()) append(localizedString(R.string.w13_dl_dot_danmaku, " · 弹幕"))
                        if (item.lastPlaybackPositionMs > 1_000L && !selected) {
                            append(localizedString(R.string.w13_offline_last_watched_prefix, " · 上次看到 "))
                            append(FormatUtils.formatDuration((item.lastPlaybackPositionMs / 1000L).toInt()))
                        }
                    }
                    AppSingleChoiceRow(
                        selected = selected,
                        onClick = { onSelectEpisode(item) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                AppText(
                                    text = itemTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) AppContentColors.accent() else AppContentColors.primaryText(),
                                    maxLines = 2,
                                )
                                AppText(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.secondaryText(),
                                    maxLines = 1,
                                )
                            }
                            if (!selected && onDeleteEpisode != null) {
                                AppIconButton(
                                    onClick = { pendingDeleteEpisode = item },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    AppIcon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = stringResource(R.string.w13_offline_delete_item_cd),
                                        tint = AppContentColors.error(),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteEpisode?.let { target ->
        AppAlertDialog(
            onDismissRequest = { pendingDeleteEpisode = null },
            title = { AppText(stringResource(R.string.w13_offline_delete_title)) },
            text = { AppText(stringResource(R.string.w13_offline_delete_confirm_fmt, target.episodeLabel ?: target.title)) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        pendingDeleteEpisode = null
                        onDeleteEpisode?.invoke(target)
                    },
                 tone = AppDialogActionTone.DESTRUCTIVE) {
                    AppText(stringResource(R.string.w13_delete))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingDeleteEpisode = null }) {
                    AppText(stringResource(R.string.w13_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun OfflineSubtitleControlSheet(
    subtitleTools: PiliSubtitleTools,
    isRefreshingSubtitle: Boolean,
    onDismiss: () -> Unit,
    onRefreshSubtitle: () -> Unit,
) {
    val controls = subtitleTools.controls
    val callbacks = subtitleTools.callbacks
    val displayOptions = remember(
        controls.primaryLabel,
        controls.secondaryLabel,
        controls.primaryAvailable,
        controls.secondaryAvailable,
    ) {
        resolveSubtitleDisplayOptions(
            primaryLabel = controls.primaryLabel,
            secondaryLabel = controls.secondaryLabel,
            hasPrimaryTrack = controls.primaryAvailable,
            hasSecondaryTrack = controls.secondaryAvailable,
        )
    }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        useWindowPredictiveBack = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppText(
                text = stringResource(R.string.w13_offline_subtitles_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )

            if (controls.trackAvailable) {
                if (displayOptions.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppText(
                            text = stringResource(R.string.w13_sub_display_mode),
                            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                            color = AppContentColors.secondaryText(),
                        )
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            displayOptions.forEach { option ->
                                AppFilterChip(
                                    selected = controls.displayMode == option.mode,
                                    enabled = option.enabled,
                                    onClick = { callbacks.onDisplayModeChange(option.mode) },
                                    label = { AppText(option.label) },
                                )
                            }
                        }
                    }
                }

                if (controls.trackOptions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AppText(
                            text = stringResource(R.string.w13_sub_tracks),
                            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                            color = AppContentColors.secondaryText(),
                        )
                        controls.trackOptions.forEach { option ->
                            AppSingleChoiceRow(
                                selected = controls.enabled && option.selected,
                                onClick = {
                                    callbacks.onTrackSelected(option.trackKey)
                                    if (!controls.enabled) {
                                        callbacks.onDisplayModeChange(SubtitleDisplayMode.PRIMARY_ONLY)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                AppText(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AppContentColors.primaryText(),
                                )
                            }
                        }
                    }
                }

                AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = stringResource(R.string.w13_sub_large_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.primaryText(),
                        modifier = Modifier.weight(1f),
                    )
                    AppSwitch(
                        checked = controls.largeTextEnabled,
                        onCheckedChange = callbacks.onLargeTextChange,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = stringResource(R.string.w13_sub_lock_position),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.primaryText(),
                        modifier = Modifier.weight(1f),
                    )
                    AppSwitch(
                        checked = controls.positionLocked,
                        onCheckedChange = callbacks.onPositionLockedChange,
                    )
                }
            } else {
                AppText(
                    text = stringResource(R.string.w13_offline_sub_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }

            AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppOutlinedButton(
                    onClick = {
                        onDismiss()
                        subtitleTools.onLoadSubtitle()
                    },
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.FileOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AppText(stringResource(R.string.w13_sub_import))
                }

                if (controls.trackAvailable) {
                    AppOutlinedButton(
                        onClick = {
                            onDismiss()
                            subtitleTools.onSaveSubtitle()
                        },
                    ) {
                        AppIcon(
                            imageVector = rememberAppDownloadIcon(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        AppText(stringResource(R.string.w13_sub_export))
                    }
                }

                AppOutlinedButton(
                    onClick = {
                        onDismiss()
                        subtitleTools.onSubtitleSettings()
                    },
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AppText(stringResource(R.string.w13_sub_style_offset))
                }

                AppOutlinedButton(
                    enabled = !isRefreshingSubtitle,
                    onClick = onRefreshSubtitle,
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AppText(stringResource(if (isRefreshingSubtitle) R.string.w13_sub_fetching else R.string.w13_sub_update_online))
                }
            }
        }
    }
}

/**
 * 进度信息
 */
private data class ProgressInfo(
    val current: Long,
    val duration: Long,
    val buffered: Long
)

@Composable
private fun OfflineProgressBar(
    progress: ProgressInfo,
    viewPoints: List<ViewPoint>,
    sponsorMarkers: List<SponsorProgressMarker>,
    scrubbingConfig: VideoProgressScrubbingConfig,
    onSeek: (Long) -> Unit,
) {
    val widthDp = LocalConfiguration.current.screenWidthDp
    val layoutPolicy = remember(widthDp) { resolveVideoProgressBarLayoutPolicy(widthDp) }
    var isScrubbing by remember { mutableStateOf(false) }
    val currentPosition by rememberUpdatedState(progress.current)
    val displayPositionProvider = remember { { currentPosition } }
    val commitSeek: (Long) -> Unit = { position ->
        isScrubbing = false
        onSeek(position)
    }
    val playerGlassEnabled = LocalAppThemeConfig.current.playerGlassEnabled
    CompositionLocalProvider(
        LocalVideoProgressScrubbingConfig provides scrubbingConfig,
        LocalPlayerControlGlassEnabled provides playerGlassEnabled,
    ) {
        VideoProgressBar(
            currentPosition = progress.current,
            displayPositionMs = progress.current,
            displayPositionProvider = displayPositionProvider,
            duration = progress.duration,
            bufferedPosition = progress.buffered,
            isSeekScrubbing = isScrubbing,
            layoutPolicy = layoutPolicy,
            viewPoints = viewPoints,
            sponsorMarkers = sponsorMarkers,
            onSeek = commitSeek,
            onSeekDragStart = { isScrubbing = true },
            onSeekDragCancel = { isScrubbing = false },
        )
    }
}

@Composable
private fun rememberOfflinePipMode(activity: Activity?): androidx.compose.runtime.State<Boolean> {
    val pipMode = remember(activity) {
        mutableStateOf(android.os.Build.VERSION.SDK_INT >= 24 && activity?.isInPictureInPictureMode == true)
    }
    DisposableEffect(activity) {
        val componentActivity = activity as? androidx.activity.ComponentActivity
        val listener = androidx.core.util.Consumer<androidx.core.app.PictureInPictureModeChangedInfo> {
            pipMode.value = it.isInPictureInPictureMode
        }
        componentActivity?.addOnPictureInPictureModeChangedListener(listener)
        onDispose { componentActivity?.removeOnPictureInPictureModeChangedListener(listener) }
    }
    return pipMode
}

@Composable
private fun RestoreOfflineWindowOnDispose(
    activity: Activity?,
    appOrientationPolicy: com.android.purebilibili.core.store.AppOrientationPolicy,
) {
    val hideGlobalStatusBarOnDispose = com.android.purebilibili.core.ui.LocalHideGlobalStatusBar.current
    val latestAppOrientationPolicy by rememberUpdatedState(appOrientationPolicy)
    DisposableEffect(activity, hideGlobalStatusBarOnDispose) {
        onDispose {
            activity?.applyPlayerRequestedOrientation(
                com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation(
                    latestAppOrientationPolicy
                )
            )
            activity?.let { act ->
                com.android.purebilibili.core.ui.showSystemBarsRespectingGlobalPolicy(
                    insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView),
                    hideGlobalStatusBar = hideGlobalStatusBarOnDispose,
                )
            }
        }
    }
}

@Composable
private fun OfflineSeekGestureFeedback(
    seekTargetTimeState: androidx.compose.runtime.LongState,
    startPosition: Long,
    durationMs: Long,
    glassEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val seekTargetTime = seekTargetTimeState.longValue
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = if (glassEnabled) Modifier
                .playerFeedbackSurface(AppShapes.container(ContainerLevel.Card), Color.Transparent)
                .padding(horizontal = 16.dp, vertical = 10.dp) else Modifier,
        ) {
            val durationSeconds = (durationMs / 1000).coerceAtLeast(1)
            val targetSeconds = (seekTargetTime / 1000).toInt()
            PlayerFeedbackNumber(
                value = targetSeconds.toLong(),
                text = "${FormatUtils.formatDuration(targetSeconds)} / ${FormatUtils.formatDuration(durationSeconds.toInt())}",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            val deltaSeconds = (seekTargetTime - startPosition) / 1000
            val sign = if (deltaSeconds > 0) "+" else ""
            if (deltaSeconds != 0L) {
                PlayerFeedbackNumber(
                    value = deltaSeconds,
                    text = "($sign${deltaSeconds}s)",
                    color = com.android.purebilibili.core.ui.MediaContrastPalette.Foreground,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun OfflineProgressBarSlot(
    progressState: State<ProgressInfo>,
    viewPoints: List<com.android.purebilibili.data.model.response.ViewPoint>,
    sponsorMarkers: List<SponsorProgressMarker>,
    scrubbingConfig: VideoProgressScrubbingConfig,
    onSeek: (Long) -> Unit,
) {
    OfflineProgressBar(
        progress = progressState.value,
        viewPoints = viewPoints,
        sponsorMarkers = sponsorMarkers,
        scrubbingConfig = scrubbingConfig,
        onSeek = onSeek,
    )
}

@Composable
private fun OfflineDurationText(progressState: State<ProgressInfo>) {
    val displayedSeconds by remember(progressState) {
        derivedStateOf {
            (progressState.value.current / 1000).toInt() to
                (progressState.value.duration / 1000).toInt()
        }
    }
    AppText(
        text = "${FormatUtils.formatDuration(displayedSeconds.first)} / ${FormatUtils.formatDuration(displayedSeconds.second)}",
        color = Color.White.copy(alpha = 0.9f),
        style = MaterialTheme.typography.labelMedium
    )
}
