// 文件路径: feature/video/FullscreenPlayerOverlay.kt
package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.feature.video.ui.components.PlayerFeedbackNumber
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.util.toPlayerWindowOrientationPolicy

import com.android.purebilibili.feature.video.danmaku.rememberDanmakuManager
import com.android.purebilibili.feature.video.danmaku.configureAsPassiveDanmakuOverlay
import com.android.purebilibili.feature.video.playback.policy.shouldHoldPlaybackTransitionPosition
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.playerKeyboardFocusTarget
import com.android.purebilibili.feature.video.player.rememberPlayerKeyboardFocusHandle
import com.android.purebilibili.feature.video.ui.section.isInSeekCancelEscapeZone
import com.android.purebilibili.feature.video.ui.section.resolveHorizontalSeekDeltaMs
import com.android.purebilibili.feature.video.ui.section.rebindPlayerSurfaceIfNeeded
import com.android.purebilibili.feature.video.ui.section.shouldCommitGestureSeek
import com.android.purebilibili.feature.video.ui.section.shouldKeepVideoPlaybackAwake
import com.android.purebilibili.feature.video.ui.section.shouldEngageHorizontalPlayerSeek
import com.android.purebilibili.feature.video.ui.section.shouldTriggerSeekStepHaptic
import com.android.purebilibili.feature.video.usecase.applyPlaybackButtonUserAction
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction
import com.android.purebilibili.danmaku.engine.DanmakuRenderView

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import com.android.purebilibili.feature.video.ui.gesture.PlayerGestureInputSurface
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material3.*
// 🌈 Material Icons Extended - 亮度图标
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventType
import com.android.purebilibili.core.ui.adaptive.isSecondaryOrStylusActionPressed
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.android.purebilibili.core.store.DanmakuSettings
import com.android.purebilibili.core.store.FullscreenAspectRatio
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.core.ui.AppWindowSystemUiController
import com.android.purebilibili.core.ui.findHostActivity
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayContent
import com.android.purebilibili.feature.video.ui.gesture.detectEdgeSafeDragGestures
import com.android.purebilibili.feature.video.ui.gesture.detectPlayerTapGestures
import com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayStyle
import com.android.purebilibili.feature.video.ui.gesture.resolveGestureLevelOverlaySpec
import com.android.purebilibili.feature.video.ui.gesture.resolveGestureLevelKind
import com.android.purebilibili.feature.video.ui.gesture.rememberGestureLevelOverlayStyle
import com.android.purebilibili.feature.video.ui.section.FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.VideoGestureMode
import com.android.purebilibili.feature.video.ui.section.shouldIgnoreVideoPlayerHorizontalEdgeDragStart
import com.android.purebilibili.feature.video.ui.section.DANMAKU_DURATION_READY_WAIT_INTERVAL_MS
import com.android.purebilibili.feature.video.ui.section.DANMAKU_DURATION_READY_WAIT_MAX_MS
import com.android.purebilibili.feature.video.ui.section.resolveDanmakuDurationHintMs
import com.android.purebilibili.feature.video.ui.section.shouldWaitForDanmakuDuration
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.feature.video.ui.gesture.GestureMode
import com.android.purebilibili.feature.video.ui.gesture.GestureIndicator
import com.android.purebilibili.feature.video.ui.gesture.rememberPlayerGestureState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.feature.video.ui.components.AnimatedGesturePercentText
import com.android.purebilibili.feature.video.ui.components.DanmakuSettingsPanel
import com.android.purebilibili.feature.video.ui.components.NativeDanmakuToggleButton
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.PlaybackSpeed
import com.android.purebilibili.feature.video.ui.components.SpeedSelectionMenuPlacement
import com.android.purebilibili.feature.video.ui.components.resolveSafeVideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.schedulePlayerViewViewportRefresh
import com.android.purebilibili.feature.video.ui.components.cancelPlayerViewViewportRefresh
import com.android.purebilibili.feature.video.ui.components.toFullscreenAspectRatio
import com.android.purebilibili.feature.video.ui.components.toVideoAspectRatio
import com.android.purebilibili.core.ui.common.copyOnLongPress
import androidx.lifecycle.compose.currentStateAsState
import java.util.Date
import java.util.Locale
import dev.chrisbanes.haze.HazeState
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

private const val VISIBLE_TOP_CONTROLS_GESTURE_EXCLUSION_HEIGHT_DP = 96
private const val VISIBLE_BOTTOM_CONTROLS_GESTURE_EXCLUSION_HEIGHT_DP = 90

// Keep for backward compatibility, maps to new GestureMode
enum class FullscreenGestureMode { None, Brightness, Volume, Seek, SwipeToExit }

/** 中间区域竖直滑动退出全屏的触发阈值（占屏高比例）。 */
private const val FULLSCREEN_SWIPE_EXIT_THRESHOLD_FRACTION = 0.12f

internal fun resolveFullscreenVisibleBottomControlsGestureExclusionHeightDp(): Int {
    return VISIBLE_BOTTOM_CONTROLS_GESTURE_EXCLUSION_HEIGHT_DP
}

internal fun Key.toFullscreenShortcutKey(): FullscreenShortcutKey = when (this) {
    Key.Spacebar, Key.K -> FullscreenShortcutKey.Space
    Key.DirectionLeft -> FullscreenShortcutKey.Left
    Key.DirectionRight -> FullscreenShortcutKey.Right
    Key.Escape -> FullscreenShortcutKey.Escape
    Key.F, Key.Enter, Key.NumPadEnter -> FullscreenShortcutKey.KeyF
    Key.M -> FullscreenShortcutKey.KeyM
    Key.D -> FullscreenShortcutKey.KeyD
    else -> FullscreenShortcutKey.Other
}

internal fun resolveFullscreenPendingGestureSeekPosition(
    currentPositionMs: Long,
    pendingSeekPositionMs: Long?
): Long? {
    val targetPositionMs = pendingSeekPositionMs ?: return null
    return if (
        shouldHoldPlaybackTransitionPosition(
            playerPositionMs = currentPositionMs,
            transitionPositionMs = targetPositionMs
        )
    ) {
        targetPositionMs
    } else {
        null
    }
}

internal fun shouldRebindFullscreenSurfaceOnResume(
    hasPlayerView: Boolean,
    hasPlayer: Boolean
): Boolean {
    return hasPlayerView && hasPlayer
}

internal fun resolveFullscreenOverlayExitRequestedOrientation(
    originalRequestedOrientation: Int
): Int {
    return originalRequestedOrientation
}

internal fun shouldStartFullscreenDragGesture(
    gesturesEnabled: Boolean,
    showControls: Boolean,
    startY: Float,
    screenHeight: Float,
    statusBarExclusionZonePx: Float,
    visibleTopControlsHeightPx: Float,
    visibleBottomControlsHeightPx: Float,
    bottomEdgeExclusionZonePx: Float = statusBarExclusionZonePx,
): Boolean {
    if (!gesturesEnabled || screenHeight <= 0f) return false
    if (startY < statusBarExclusionZonePx) return false
    val clampedBottomEdgeExclusionPx = bottomEdgeExclusionZonePx.coerceIn(0f, screenHeight * 0.5f)
    if (startY >= screenHeight - clampedBottomEdgeExclusionPx) return false
    if (!showControls) return true

    val topControlsBottom = visibleTopControlsHeightPx.coerceAtLeast(statusBarExclusionZonePx)
    val bottomControlsTop = (screenHeight - maxOf(visibleBottomControlsHeightPx, clampedBottomEdgeExclusionPx)).coerceAtLeast(0f)
    return startY >= topControlsBottom && startY <= bottomControlsTop
}

/**
 *  全屏播放器覆盖层
 *
 * 从小窗展开时直接显示全屏播放器
 * 包含：亮度调节、音量调节、进度滑动等完整功能
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun FullscreenPlayerOverlay(
    miniPlayerManager: MiniPlayerManager,
    onDismiss: () -> Unit,
    onNavigateToDetail: () -> Unit,
) {
    val config = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    androidx.compose.runtime.CompositionLocalProvider(
        com.android.purebilibili.core.ui.LocalAppThemeConfig provides config.copy(liquidGlassEnabled = config.playerGlassEnabled),
    ) {
        FullscreenPlayerOverlayContent(miniPlayerManager, onDismiss, onNavigateToDetail)
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun FullscreenPlayerOverlayContent(
    miniPlayerManager: MiniPlayerManager,
    onDismiss: () -> Unit,
    onNavigateToDetail: () -> Unit
) {
    val autoHide = rememberPlayerControlsAutoHide(4_000L)
    val context = LocalContext.current
    val density = LocalDensity.current
    val player = miniPlayerManager.player
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val hostLifecycleStarted = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }

    var showControls by remember { mutableStateOf(true) }
    val lockIdentity = "${miniPlayerManager.currentBvid}:${miniPlayerManager.currentCid}"
    var lockedIdentity by androidx.compose.runtime.saveable.rememberSaveable(lockIdentity) {
        mutableStateOf<String?>(null)
    }
    val screenLocked = lockedIdentity == lockIdentity
    val lockButtonEnabled by remember(context) {
        SettingsManager.getShowFullscreenLockButton(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    var lastInteractionTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    //  [新增] 弹幕设置面板状态
    var showDanmakuSettings by remember { mutableStateOf(false) }

    //  播放速度状态
    var playbackSpeed by remember(player) { mutableFloatStateOf(player?.playbackParameters?.speed ?: 1.0f) }
    var showSpeedMenu by remember { mutableStateOf(false) }

    //  视频比例状态
    val aspectRatioSession = com.android.purebilibili.feature.video.ui.components.rememberPlayerAspectRatioSession(player, miniPlayerManager.currentBvid.orEmpty())
    val sessionAspectRatio by aspectRatioSession.selection.collectAsStateWithLifecycle()
    val fixedFullscreenAspectRatio by SettingsManager
        .getFullscreenAspectRatio(context)
        .collectAsStateWithLifecycle(initialValue = FullscreenAspectRatio.FIT
        )
    var playerVideoSize by remember(player) { mutableStateOf(player?.videoSize ?: androidx.media3.common.VideoSize.UNKNOWN) }
    val isVerticalContent = playerVideoSize.width > 0 && playerVideoSize.height > playerVideoSize.width
    var aspectRatio by remember(aspectRatioSession) {
        mutableStateOf(
            resolveSafeVideoAspectRatio(
                preferred = sessionAspectRatio ?: fixedFullscreenAspectRatio.toVideoAspectRatio(),
                isVerticalVideo = isVerticalContent
            )
        )
    }
    var showRatioMenu by remember { mutableStateOf(false) }

    //  画质选择菜单状态
    var showQualityMenu by remember { mutableStateOf(false) }
    var showContextMenu by remember { mutableStateOf(false) }
    var contextMenuOffset by remember { mutableStateOf(DpOffset.Zero) }
    // Tabletop 姿态：画面限在铰链上屏，控制条自然落在下屏；非 tabletop 返回 null 走整窗布局。
    val appWindowAdaptiveInfo = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current
    val latestDisplayContext by rememberUpdatedState(appWindowAdaptiveInfo.displayContext)
    val configuration = LocalConfiguration.current
    val fullscreenExpansion = LocalVideoMiniPlayerMotion.current?.fullscreenExpansion
        ?.takeIf { it.frame.player === player }
    val waitingForLandscape = rememberFullscreenRotationWait(fullscreenExpansion)
    val visualWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    val rootFocusHandle = rememberPlayerKeyboardFocusHandle(
        shouldRequestFocus = visualWorkActive && !waitingForLandscape,
    )
    val tabletopLayoutPolicy = fullscreenTabletopLayout(appWindowAdaptiveInfo, configuration, density.density)
    val scope = rememberCoroutineScope()
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    val latestPlayerView by rememberUpdatedState(playerViewRef)
    val latestPlayer by rememberUpdatedState(player)
    val latestShowControls by rememberUpdatedState(showControls)
    var keepFullscreenPlaybackAwake by remember(player) {
        mutableStateOf(
            player?.let {
                shouldKeepVideoPlaybackAwake(
                    playWhenReady = it.playWhenReady,
                    isPlaying = it.isPlaying,
                    playbackState = it.playbackState
                )
            } ?: false
        )
    }
    //  共享弹幕管理器（横竖屏切换保持状态，同时可用于手势 seek 同步）
    val danmakuManager = rememberDanmakuManager(miniPlayerManager.currentBvid ?: player ?: miniPlayerManager)

    val danmakuScope = com.android.purebilibili.core.store.DanmakuSettingsScope.LANDSCAPE
    val loadedDanmakuSettings by remember(context, danmakuScope) {
        SettingsManager.getDanmakuSettings(context, danmakuScope)
    }.collectAsStateWithLifecycle<DanmakuSettings?>(
        initialValue = com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
            .getCachedDanmakuSettings(danmakuScope)
    )
    val danmakuSettings = loadedDanmakuSettings ?: DanmakuSettings()
    val danmakuSettingsLoaded = loadedDanmakuSettings != null
    val danmakuEnabled = loadedDanmakuSettings?.enabled == true

    DisposableEffect(player) {
        val exoPlayer = player
        if (exoPlayer == null) {
            keepFullscreenPlaybackAwake = false
            onDispose { }
        } else {
            fun updateAwakeState() {
                keepFullscreenPlaybackAwake = shouldKeepVideoPlaybackAwake(
                    playWhenReady = exoPlayer.playWhenReady,
                    isPlaying = exoPlayer.isPlaying,
                    playbackState = exoPlayer.playbackState
                )
            }
            updateAwakeState()
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    updateAwakeState()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    updateAwakeState()
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    updateAwakeState()
                }
            }
            exoPlayer.addListener(listener)
            onDispose {
                exoPlayer.removeListener(listener)
            }
        }
    }

    // 手势状态
    var gestureMode by remember { mutableStateOf(FullscreenGestureMode.None) }
    var gestureValue by remember { mutableFloatStateOf(0f) }
    var dragDelta by remember { mutableFloatStateOf(0f) }
    var dragVerticalDelta by remember { mutableFloatStateOf(0f) }
    var seekPreviewPosition by remember { mutableLongStateOf(0L) }
    var gestureSeekStartPosition by remember { mutableLongStateOf(0L) }
    var lastSeekHapticTargetMs by remember { mutableLongStateOf(0L) }
    // 拖动 seek 时手指进入顶部角落逃生口时置真，松手即取消本次 seek
    var seekCancelPending by remember { mutableStateOf(false) }
    var swipeExitAccumulatedY by remember { mutableFloatStateOf(0f) }
    var doubleTapSeekBurst by remember(player) { mutableStateOf<FullscreenDoubleTapSeekBurst?>(null) }
    LaunchedEffect(screenLocked) {
        if (screenLocked) doubleTapSeekBurst = null
    }
    val haptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)
    val seekSceneHaptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK)
    val seekAdaptiveTickHaptic = com.android.purebilibili.core.ui.rememberVelocityAdaptiveTickHaptic(
        scene = com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK,
        pattern = com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_TICK,
        minIntervalMs = SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS,
        crispIntervalMs = SEEK_ADAPTIVE_TICK_CRISP_INTERVAL_MS,
    )
    val latestSeekAdaptiveTickHaptic by rememberUpdatedState(seekAdaptiveTickHaptic)
    val playerInteractionSettings by remember(context) {
        SettingsManager.getPlayerInteractionSettings(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember { com.android.purebilibili.core.store.PlayerInteractionSettings() }
    )
    val doubleTapSeekEnabled = playerInteractionSettings.doubleTapSeekEnabled
    val seekForwardSeconds = playerInteractionSettings.seekForwardSeconds
    val seekBackwardSeconds = playerInteractionSettings.seekBackwardSeconds

    val isDarkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
    var lastVolumeCapHitAtMs by remember { mutableLongStateOf(0L) }
    var volumeCapUnlockedForGesture by remember { mutableStateOf(false) }
    var volumeCapHitDuringCurrentGesture by remember { mutableStateOf(false) }
    var volumeCapHoldUnlockJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var systemBrightnessDeniedNotified by remember { mutableStateOf(false) }

    // 亮度状态：优先读取当前窗口已生效的覆盖亮度，避免从竖屏调亮后进全屏回落到旧系统亮度。
    var currentBrightness by remember {
        mutableFloatStateOf(
            context.findHostActivity()?.window?.attributes?.screenBrightness
                ?.takeIf { it >= 0f && it.isFinite() }
                ?.coerceIn(0f, 1f)
                ?: com.android.purebilibili.core.util.SystemBrightnessController
                    .readSystemBrightnessFraction(context)
        )
    }

    // 播放器状态 — 用当前 player 位置 seed，避免全屏重建时先显示 00:00
    var isPlaying by remember(player) {
        mutableStateOf(player?.let {
            resolveOverlayPlaybackButtonPlayingState(it.isPlaying, it.playWhenReady, it.playbackState)
        } == true)
    }
    var currentProgress by remember(player) {
        mutableFloatStateOf(
            run {
                val p = player ?: return@run 0f
                val d = p.duration
                if (d > 0L) (p.currentPosition.toFloat() / d.toFloat()).coerceIn(0f, 1f) else 0f
            }
        )
    }
    var currentPosition by remember(player) {
        mutableLongStateOf(player?.currentPosition?.coerceAtLeast(0L) ?: 0L)
    }
    var duration by remember(player) {
        mutableLongStateOf(
            player?.duration?.takeIf { it > 0L } ?: 0L
        )
    }
    var pendingGestureSeekPositionMs by remember(player) { mutableStateOf<Long?>(null) }
    val currentClockText by rememberFullscreenClock(hostLifecycleStarted && showControls && !screenLocked)

    DisposableEffect(player) {
        val exoPlayer = player
        if (exoPlayer == null) {
            onDispose { }
        } else {
            playbackSpeed = exoPlayer.playbackParameters.speed
            val speedListener = object : Player.Listener {
                override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
                    playbackSpeed = playbackParameters.speed
                }
            }
            exoPlayer.addListener(speedListener)
            onDispose {
                exoPlayer.removeListener(speedListener)
            }
        }
    }

    DisposableEffect(player) {
        val exoPlayer = player
        if (exoPlayer == null) {
            playerVideoSize = androidx.media3.common.VideoSize.UNKNOWN
            onDispose { }
        } else {
            playerVideoSize = exoPlayer.videoSize
            val listener = object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                    playerVideoSize = videoSize
                }
            }
            exoPlayer.addListener(listener)
            onDispose { exoPlayer.removeListener(listener) }
        }
    }

    LaunchedEffect(fixedFullscreenAspectRatio, isVerticalContent, sessionAspectRatio, aspectRatioSession) {
        aspectRatio = resolveSafeVideoAspectRatio(
            preferred = sessionAspectRatio ?: fixedFullscreenAspectRatio.toVideoAspectRatio(),
            isVerticalVideo = isVerticalContent
        )
    }

    val latestHideGlobalStatusBar by rememberUpdatedState(
        com.android.purebilibili.core.ui.LocalHideGlobalStatusBar.current
    )
    val latestAppOrientationPolicy by rememberUpdatedState(
        com.android.purebilibili.core.util.LocalAppOrientationPolicy.current
    )
    // 进入全屏时设置横屏和沉浸式
    DisposableEffect(context, lifecycleOwner) {
        val activity = context.findHostActivity() ?: return@DisposableEffect onDispose {}
        val window = activity.window
        val originalOrientation = activity.requestedOrientation
        val originalSystemUi = AppWindowSystemUiController.capture(window).let { snapshot ->
            // 退出独立全屏时恢复小窗所在页面的系统栏。
            if (snapshot.systemBarsVisible) snapshot else snapshot.copy(systemBarsVisible = true)
        }
        val desktopFullscreenRequested =
            AppWindowSystemUiController.requestDesktopFullscreen(activity, enter = true)

        //  首次进入时应用沉浸式
        AppWindowSystemUiController.enterImmersive(window)

        //  [关键修复] 生命周期观察器：返回前台时重新应用沉浸式模式
        val lifecycleObserver = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                AppWindowSystemUiController.enterImmersive(window)
                val view = latestPlayerView
                val exoPlayer = latestPlayer
                if (shouldRebindFullscreenSurfaceOnResume(
                        hasPlayerView = view != null,
                        hasPlayer = exoPlayer != null
                    )
                ) {
                    rebindPlayerSurfaceIfNeeded(
                        playerView = view!!,
                        player = exoPlayer!!
                    )
                    Logger.d("FullscreenPlayer", "🎬 ON_RESUME fullscreen surface rebind applied")
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            //  移除生命周期观察器
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)

            val exitOrientation = when (latestAppOrientationPolicy) {
                com.android.purebilibili.core.store.AppOrientationPolicy.LOCK_LANDSCAPE ->
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                com.android.purebilibili.core.store.AppOrientationPolicy.FOLLOW_SYSTEM ->
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                com.android.purebilibili.core.store.AppOrientationPolicy.AUTO ->
                    resolveFullscreenOverlayExitRequestedOrientation(
                        originalRequestedOrientation = originalOrientation
                    )
            }
            activity.applyPlayerRequestedOrientation(
                exitOrientation,
                displayContext = latestDisplayContext,
            )

            AppWindowSystemUiController.restore(window, originalSystemUi)
            if (latestHideGlobalStatusBar) {
                com.android.purebilibili.core.ui.showSystemBarsRespectingGlobalPolicy(
                    insetsController = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView),
                    hideGlobalStatusBar = true,
                )
            }
            if (desktopFullscreenRequested) {
                AppWindowSystemUiController.requestDesktopFullscreen(activity, enter = false)
            }

            // 取消屏幕常亮（若无其他活跃播放租约）
            com.android.purebilibili.feature.video.screen.AppWindowKeepScreenOnCoordinator.clearIfIdle(window)
        }
    }

    // 姿态变化只更新方向请求，不重启系统栏快照和播放器绑定。
    LaunchedEffect(context, appWindowAdaptiveInfo.displayContext) {
        context.findHostActivity()?.applyPlayerRequestedOrientation(
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            displayContext = appWindowAdaptiveInfo.displayContext,
        )
    }

    com.android.purebilibili.feature.video.screen.WindowKeepScreenOnEffect(
        window = context.findHostActivity()?.window,
        keepAwake = keepFullscreenPlaybackAwake,
    )

    val progressSamplingActive = rememberPlayerProgressSamplingActive()
    val needsProgressTicks = (showControls && !screenLocked) || gestureMode == FullscreenGestureMode.Seek ||
        pendingGestureSeekPositionMs != null
    val fallbackDuration = miniPlayerManager.duration
    LaunchedEffect(player, progressSamplingActive, needsProgressTicks, fallbackDuration) {
        if (player == null || !progressSamplingActive) return@LaunchedEffect
        observeVideoPlayerProgress(
            player = player,
            videoDuration = fallbackDuration,
            pollingIntervalMs = 100L.takeIf { needsProgressTicks },
        ) { progress ->
            isPlaying = resolveOverlayPlaybackButtonPlayingState(
                player.isPlaying, player.playWhenReady, player.playbackState,
            )
            duration = progress.duration
            currentPosition = progress.current
            pendingGestureSeekPositionMs = resolveFullscreenPendingGestureSeekPosition(
                currentPositionMs = progress.current,
                pendingSeekPositionMs = pendingGestureSeekPositionMs,
            )
            if (gestureMode != FullscreenGestureMode.Seek && duration > 0L) {
                currentProgress = (progress.current.toFloat() / duration).coerceIn(0f, 1f)
            }
        }
    }

    // 自动隐藏控制按钮
    LaunchedEffect(showControls, lastInteractionTime, gestureMode, isPlaying, autoHide.timeoutMillis) {
        val timeout = autoHide.timeoutMillis ?: return@LaunchedEffect
        if (
            shouldAutoHideFullscreenControls(
                showControls = showControls,
                gestureMode = gestureMode,
                isPlaying = isPlaying
            )
        ) {
            delay(timeout)
            if (autoHide.canHide() && System.currentTimeMillis() - lastInteractionTime >= timeout) {
                showControls = false
            }
        }
    }

    // [问题6修复] 弹幕设置面板打开时禁用手势
    val gesturesEnabled = !screenLocked && !showDanmakuSettings && !showSpeedMenu && !showRatioMenu &&
        !showQualityMenu && !showContextMenu

    val toggleLock: () -> Unit = {
        lockedIdentity = if (screenLocked) null else lockIdentity
        showControls = screenLocked
        lastInteractionTime = System.currentTimeMillis()
    }
    val closeTopLayerOrExit: () -> Unit = {
        when {
            screenLocked -> {
                showControls = true
                lastInteractionTime = System.currentTimeMillis()
            }
            showContextMenu -> showContextMenu = false
            showQualityMenu -> showQualityMenu = false
            showRatioMenu -> showRatioMenu = false
            showSpeedMenu -> showSpeedMenu = false
            showDanmakuSettings -> showDanmakuSettings = false
            // 这个全屏是从小窗展开的，退出回到小窗；「返回详情页」走三个点菜单里的入口。
            else -> onDismiss()
        }
    }
    val backEventState = rememberNavigationEventState(NavigationEventInfo.None)
    val latestPredictiveBackEnabled = rememberUpdatedState(
        !screenLocked && com.android.purebilibili.core.ui.LocalPredictiveBackGestureEnabled.current
    )
    val readBackProgress: () -> Float = remember(backEventState) {
        {
            if (latestPredictiveBackEnabled.value) {
                (backEventState.transitionState as? NavigationEventTransitionState.InProgress)
                    ?.latestEvent
                    ?.progress
                    ?: 0f
            } else 0f
        }
    }
    NavigationBackHandler(
        state = backEventState,
        isBackEnabled = true,
        onBackCancelled = {
            lastInteractionTime = System.currentTimeMillis()
        },
        onBackCompleted = closeTopLayerOrExit,
    )
    // 横屏布局就绪前让点击时的小窗画面承接系统旋转。
    if (waitingForLandscape) return

    // [问题8修复] 状态栏与底部系统手势排除区域高度（像素）
    val statusBarExclusionZonePx = with(density) { FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.dp.toPx() }
    val bottomEdgeExclusionZonePx = with(density) { FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.dp.toPx() }
    val horizontalEdgeExclusionZonePx = with(density) { FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.dp.toPx() }
    val visibleTopControlsHeightPx = with(density) {
        VISIBLE_TOP_CONTROLS_GESTURE_EXCLUSION_HEIGHT_DP.dp.toPx()
    }
    val visibleBottomControlsHeightPx = with(density) {
        resolveFullscreenVisibleBottomControlsGestureExclusionHeightDp().dp.toPx()
    }
    val overlayHazeState = rememberRecoverableHazeState()
    // 原生与玻璃共用：播放位置只在控制层消费，不作为全屏外壳的 remember 键。
    // 控件隐藏时保留进度采样供手势使用，但不因位置更新重组外壳。
    val displayedProgressState = remember(player) {
        derivedStateOf {
            resolveDisplayedPlayerProgress(
                progress = PlayerProgress(
                    current = currentPosition,
                    duration = duration,
                    buffered = player?.bufferedPosition ?: 0L
                ),
                previewPositionMs = seekPreviewPosition,
                previewActive = gestureMode == FullscreenGestureMode.Seek,
                playbackTransitionPositionMs = pendingGestureSeekPositionMs
            )
        }
    }

    var tripleInFlight by remember { mutableStateOf(false) }
    val triggerTripleAction: () -> Unit = {
        val targetAid = miniPlayerManager.currentAid
        if (!tripleInFlight && !miniPlayerManager.isLiveMode && targetAid > 0L) {
            tripleInFlight = true
            scope.launch {
                try {
                    com.android.purebilibili.data.repository.ActionRepository.tripleAction(targetAid)
                        .onSuccess { result ->
                            if (miniPlayerManager.currentAid != targetAid) return@onSuccess
                            if (result.likeSuccess || result.coinSuccess || result.favoriteSuccess) {
                                com.android.purebilibili.core.ui.AppStatusPillBus.success(
                                    context.getString(R.string.w12_triple_title)
                                )
                            } else {
                                com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                                    context,
                                    result.coinMessage ?: context.getString(R.string.w12_triple_title),
                                )
                            }
                        }
                        .onFailure { error ->
                            if (error is kotlinx.coroutines.CancellationException) throw error
                            if (miniPlayerManager.currentAid != targetAid) return@onFailure
                            com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                                context,
                                error.message ?: context.getString(R.string.w12_triple_title),
                            )
                        }
                } finally {
                    tripleInFlight = false
                }
            }
        }
    }

    // 🎮 小窗展开全屏覆层的手柄场景注册与播放快捷动作订阅
    FullscreenGamepadEffects(
        player = player,
        screenLocked = screenLocked,
        danmakuManager = danmakuManager,
        danmakuEnabled = danmakuEnabled,
        audioManager = audioManager,
        brightness = { currentBrightness },
        updateBrightness = { currentBrightness = it },
        onPendingSeek = { pendingGestureSeekPositionMs = it },
        controls = { toggle ->
            showControls = !toggle || !showControls
            lastInteractionTime = System.currentTimeMillis()
        },
        closeTopLayerOrExit = closeTopLayerOrExit,
        onTripleAction = triggerTripleAction,
    )

    val keyboardShortcutOverrides =
        com.android.purebilibili.core.ui.adaptive.LocalKeyboardShortcutOverrides.current
    Box(
        modifier = Modifier
            .then(autoHide.focusModifier)
            .fillMaxSize()
            .graphicsLayer {
                val progress = readBackProgress().coerceIn(0f, 1f)
                scaleX = 1f - progress * 0.035f
                scaleY = 1f - progress * 0.035f
                alpha = 1f - progress * 0.12f
            }
            .background(Color.Black)
            .hazeSourceCompat(overlayHazeState)
            .playerKeyboardFocusTarget(rootFocusHandle)
            .onPreviewKeyEvent { event ->
                val nativeEvent = event.nativeKeyEvent
                val hasCommandModifier = event.isCtrlPressed || event.isAltPressed || event.isMetaPressed
                val shortcutKey = resolveFullscreenShortcutKey(
                    keyCode = nativeEvent.keyCode,
                    modifiers = nativeEvent.metaState,
                    overrides = keyboardShortcutOverrides,
                )
                val shortcutsEnabled = screenLocked || gesturesEnabled || event.key == Key.Escape
                if (screenLocked && !hasCommandModifier && shortcutKey != FullscreenShortcutKey.KeyL) {
                    if (shortcutKey != FullscreenShortcutKey.Other) {
                        if (event.type == KeyEventType.KeyDown && nativeEvent.repeatCount == 0) {
                            showControls = true
                            lastInteractionTime = System.currentTimeMillis()
                        }
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                val action = resolveFullscreenKeyboardAction(
                    key = shortcutKey,
                    isKeyDown = event.type == KeyEventType.KeyDown,
                    hasCommandModifier = hasCommandModifier,
                    shortcutsEnabled = shortcutsEnabled,
                    isScreenLocked = screenLocked,
                    repeatCount = nativeEvent.repeatCount,
                )
                if (
                    action == FullscreenKeyboardAction.None &&
                    event.type == KeyEventType.KeyDown &&
                    nativeEvent.repeatCount > 0 &&
                    !hasCommandModifier &&
                    shortcutsEnabled &&
                    shortcutKey != FullscreenShortcutKey.Other
                ) {
                    return@onPreviewKeyEvent true
                }
                when (action) {
                    FullscreenKeyboardAction.PlayPause -> {
                        player?.let(::togglePlayerPlaybackFromUserAction)
                        showControls = true
                        lastInteractionTime = System.currentTimeMillis()
                        true
                    }
                    FullscreenKeyboardAction.SeekBackward,
                    FullscreenKeyboardAction.SeekForward,
                    FullscreenKeyboardAction.SeekBackwardLong,
                    FullscreenKeyboardAction.SeekForwardLong -> {
                        val targetPlayer = player ?: return@onPreviewKeyEvent false
                        val deltaMs = when (action) {
                            FullscreenKeyboardAction.SeekBackward -> -seekBackwardSeconds * 1_000L
                            FullscreenKeyboardAction.SeekForward -> seekForwardSeconds * 1_000L
                            FullscreenKeyboardAction.SeekBackwardLong -> -com.android.purebilibili.feature.video.player.KEYBOARD_SEEK_LONG_STEP_MS
                            FullscreenKeyboardAction.SeekForwardLong -> com.android.purebilibili.feature.video.player.KEYBOARD_SEEK_LONG_STEP_MS
                        }
                        val upperBound = targetPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                        val targetPosition = (targetPlayer.currentPosition + deltaMs)
                            .coerceIn(0L, upperBound)
                        pendingGestureSeekPositionMs = targetPosition
                        seekPlayerFromUserAction(targetPlayer, targetPosition)
                        danmakuManager.seekTo(targetPosition)
                        showControls = true
                        lastInteractionTime = System.currentTimeMillis()
                        true
                    }
                    is FullscreenKeyboardAction.SeekPercent -> {
                        val targetPlayer = player ?: return@onPreviewKeyEvent false
                        val duration = targetPlayer.duration.takeIf { it > 0L } ?: return@onPreviewKeyEvent false
                        val targetPosition = (duration * action.fraction).toLong().coerceIn(0L, duration)
                        pendingGestureSeekPositionMs = targetPosition
                        seekPlayerFromUserAction(targetPlayer, targetPosition)
                        danmakuManager.seekTo(targetPosition)
                        showControls = true
                        lastInteractionTime = System.currentTimeMillis()
                        true
                    }
                    FullscreenKeyboardAction.TripleAction -> {
                        triggerTripleAction()
                        true
                    }
                    FullscreenKeyboardAction.VolumeUp,
                    FullscreenKeyboardAction.VolumeDown -> {
                        audioManager.adjustStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            if (action == FullscreenKeyboardAction.VolumeUp) {
                                AudioManager.ADJUST_RAISE
                            } else {
                                AudioManager.ADJUST_LOWER
                            },
                            AudioManager.FLAG_SHOW_UI,
                        )
                        true
                    }
                    FullscreenKeyboardAction.SetSpeedNormal,
                    FullscreenKeyboardAction.SetSpeedFast -> {
                        val targetSpeed = if (action == FullscreenKeyboardAction.SetSpeedFast) 2.0f else 1.0f
                        playbackSpeed = targetSpeed
                        player?.setPlaybackSpeed(targetSpeed)
                        showControls = true
                        lastInteractionTime = System.currentTimeMillis()
                        true
                    }
                    FullscreenKeyboardAction.CloseTopLayer,
                    FullscreenKeyboardAction.ToggleFullscreen -> {
                        closeTopLayerOrExit()
                        true
                    }
                    FullscreenKeyboardAction.ToggleMute -> {
                        com.android.purebilibili.core.player.PlayerVolumeController.toggleMuted(player)
                        true
                    }
                    FullscreenKeyboardAction.ToggleDanmaku -> {
                        val newValue = !danmakuEnabled
                        danmakuManager.isEnabled = newValue
                        scope.launch {
                            SettingsManager.setDanmakuEnabled(context, newValue, danmakuScope)
                        }
                        true
                    }
                    FullscreenKeyboardAction.ToggleLock -> {
                        if (gestureMode == FullscreenGestureMode.None) toggleLock()
                        true
                    }
                    FullscreenKeyboardAction.None -> false
                }
            }
            .focusable()
            .semantics {
                contentDescription = context.getString(R.string.vp_ov_fs_player_desc)
                stateDescription = context.getString(if (isPlaying) R.string.vp_ov_state_playing else R.string.vp_ov_state_paused)
            }
            .pointerInput(density, screenLocked) {
                if (screenLocked) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val primaryChange = event.changes.firstOrNull()
                        if (
                            event.type == PointerEventType.Press &&
                            isSecondaryOrStylusActionPressed(event.buttons, primaryChange?.type)
                        ) {
                            val position = primaryChange?.position ?: continue
                            contextMenuOffset = with(density) {
                                DpOffset(position.x.toDp(), position.y.toDp())
                            }
                            showContextMenu = true
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            }
            .pointerInput(
                gesturesEnabled,
                doubleTapSeekEnabled,
                seekForwardSeconds,
                seekBackwardSeconds
            ) {
                if (!gesturesEnabled) return@pointerInput

                val screenWidth = size.width.toFloat()

                detectPlayerTapGestures(
                    doubleTapSlopPx = android.view.ViewConfiguration.get(context).scaledDoubleTapSlop.toFloat(),
                    onTap = {
                        showControls = !showControls
                        if (showControls) lastInteractionTime = System.currentTimeMillis()
                    },
                    onDoubleTap = { offset ->
                        // 分区双击策略可由设置和当前播放意图控制。
                        val relativeX = if (screenWidth > 0f) offset.x / screenWidth else 0.5f
                        player?.let { p ->
                            when (
                                resolveFullscreenDoubleTapAction(
                                    relativeX = relativeX,
                                    doubleTapSeekEnabled = doubleTapSeekEnabled,
                                    playWhenReady = p.playWhenReady,
                                    isPlaying = p.isPlaying,
                                    playbackState = p.playbackState
                                )
                            ) {
                                FullscreenDoubleTapAction.SeekBackward -> {
                                    seekSceneHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    val seekMs = seekBackwardSeconds * 1000L
                                    val previousPos = p.currentPosition
                                    val newPos = (previousPos - seekMs).coerceAtLeast(0L)
                                    pendingGestureSeekPositionMs = newPos
                                    seekPlayerFromUserAction(p, newPos)
                                    danmakuManager.seekTo(newPos)
                                    doubleTapSeekBurst = resolveNextDoubleTapSeekBurst(
                                        previous = doubleTapSeekBurst,
                                        forward = false,
                                        deltaSeconds = resolveDoubleTapSeekDeltaSeconds(
                                            requestedSeconds = seekBackwardSeconds,
                                            previousPositionMs = previousPos,
                                            newPositionMs = newPos,
                                            durationMs = p.duration,
                                        ),
                                        nowMs = android.os.SystemClock.elapsedRealtime(),
                                    )
                                }
                                FullscreenDoubleTapAction.SeekForward -> {
                                    seekSceneHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    val seekMs = seekForwardSeconds * 1000L
                                    val durationLimit = p.duration.coerceAtLeast(0L)
                                    val previousPos = p.currentPosition
                                    val target = previousPos + seekMs
                                    val newPos = if (durationLimit > 0L) {
                                        target.coerceAtMost(durationLimit)
                                    } else {
                                        target
                                    }
                                    pendingGestureSeekPositionMs = newPos
                                    seekPlayerFromUserAction(p, newPos)
                                    danmakuManager.seekTo(newPos)
                                    doubleTapSeekBurst = resolveNextDoubleTapSeekBurst(
                                        previous = doubleTapSeekBurst,
                                        forward = true,
                                        deltaSeconds = resolveDoubleTapSeekDeltaSeconds(
                                            requestedSeconds = seekForwardSeconds,
                                            previousPositionMs = previousPos,
                                            newPositionMs = newPos,
                                            durationMs = p.duration,
                                        ),
                                        nowMs = android.os.SystemClock.elapsedRealtime(),
                                    )
                                }
                                FullscreenDoubleTapAction.TogglePlayPause -> {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    togglePlayerPlaybackFromUserAction(p)
                                }
                            }
                        }
                    }
                )
            }
            .pointerInput(player, gesturesEnabled, playerInteractionSettings) {
                if (gestureMode == FullscreenGestureMode.Seek) {
                    gestureMode = FullscreenGestureMode.None
                    seekCancelPending = false
                }
                if (!gesturesEnabled) {
                    return@pointerInput
                }

                val screenWidth = size.width.toFloat()
                val screenHeight = size.height.toFloat()
                val minDragThreshold = 20.dp.toPx()
                var dragGestureActive = false
                var dragStartX = 0f
                var startBrightness = currentBrightness
                var lastAppliedBrightness = -1f
                var startVolumeStep = 0
                var lastAppliedVolumeStep = -1

                detectEdgeSafeDragGestures(
                    shouldIgnoreStart = { downOffset ->
                        !shouldStartFullscreenDragGesture(
                            gesturesEnabled = gesturesEnabled,
                            showControls = latestShowControls,
                            startY = downOffset.y,
                            screenHeight = screenHeight,
                            statusBarExclusionZonePx = statusBarExclusionZonePx,
                            visibleTopControlsHeightPx = visibleTopControlsHeightPx,
                            visibleBottomControlsHeightPx = visibleBottomControlsHeightPx,
                            bottomEdgeExclusionZonePx = bottomEdgeExclusionZonePx,
                        ) || shouldIgnoreVideoPlayerHorizontalEdgeDragStart(
                            offsetX = downOffset.x,
                            containerWidthPx = screenWidth,
                            isFullscreen = true,
                            edgeGestureExclusionPx = horizontalEdgeExclusionZonePx,
                        )
                    },
                    onDragStart = { offset ->
                        dragGestureActive = true
                        dragStartX = offset.x
                        lastInteractionTime = System.currentTimeMillis()
                        dragDelta = 0f
                        dragVerticalDelta = 0f
                        swipeExitAccumulatedY = 0f
                        seekCancelPending = false
                        startBrightness = currentBrightness
                        lastAppliedBrightness = currentBrightness
                        startVolumeStep = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        lastAppliedVolumeStep = startVolumeStep
                        val startPosition = player?.currentPosition?.coerceAtLeast(0L) ?: currentPosition
                        seekPreviewPosition = startPosition
                        gestureSeekStartPosition = startPosition
                        lastSeekHapticTargetMs = startPosition
                        gestureMode = FullscreenGestureMode.None
                    },
                    onDragEnd = {
                        val exitThresholdPx = screenHeight * FULLSCREEN_SWIPE_EXIT_THRESHOLD_FRACTION
                        val triggeredExit = gestureMode == FullscreenGestureMode.SwipeToExit &&
                            if (playerInteractionSettings.fullscreenGestureReverse) {
                                swipeExitAccumulatedY < -exitThresholdPx
                            } else {
                                swipeExitAccumulatedY > exitThresholdPx
                            }
                        volumeCapHoldUnlockJob?.cancel()
                        volumeCapHoldUnlockJob = null
                        if (gestureMode == FullscreenGestureMode.Volume &&
                            volumeCapHitDuringCurrentGesture &&
                            !volumeCapUnlockedForGesture
                        ) {
                            lastVolumeCapHitAtMs = android.os.SystemClock.elapsedRealtime()
                        }
                        if (gestureMode == FullscreenGestureMode.Brightness &&
                            playerInteractionSettings.setSystemBrightnessEnabled
                        ) {
                            val finalBrightness = currentBrightness.coerceIn(0f, 1f)
                            val appContext = context.applicationContext
                            scope.launch(kotlinx.coroutines.NonCancellable + kotlinx.coroutines.Dispatchers.IO) {
                                val status = com.android.purebilibili.core.util.SystemBrightnessController
                                    .writeSystemBrightnessFractionWithStatus(appContext, finalBrightness)
                                if (status == com.android.purebilibili.core.util.SystemBrightnessWriteStatus.SUCCESS) {
                                    systemBrightnessDeniedNotified = false
                                } else {
                                    val isDenied = status == com.android.purebilibili.core.util.SystemBrightnessWriteStatus.PERMISSION_DENIED
                                    if (!isDenied || !systemBrightnessDeniedNotified) {
                                        if (isDenied) systemBrightnessDeniedNotified = true
                                        val message = if (isDenied) {
                                            appContext.getString(com.android.purebilibili.R.string.w20_pb_sys_bright_perm_denied)
                                        } else {
                                            appContext.getString(com.android.purebilibili.R.string.w20_pb_sys_bright_write_fail)
                                        }
                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                            com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(appContext, message)
                                        }
                                    }
                                }
                            }
                        }
                        if (triggeredExit) {
                            haptic.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress
                            )
                            onDismiss()
                        } else if (
                            dragGestureActive &&
                            gestureMode == FullscreenGestureMode.Seek &&
                            !seekCancelPending &&
                            shouldCommitGestureSeek(
                                currentPositionMs = gestureSeekStartPosition,
                                targetPositionMs = seekPreviewPosition
                            )
                        ) {
                            player?.let {
                                pendingGestureSeekPositionMs = seekPreviewPosition
                                seekPlayerFromUserAction(it, seekPreviewPosition)
                                danmakuManager.seekTo(seekPreviewPosition)
                            }
                        }
                        dragGestureActive = false
                        gestureMode = FullscreenGestureMode.None
                        seekCancelPending = false
                    },
                    onDragCancel = {
                        volumeCapHoldUnlockJob?.cancel()
                        volumeCapHoldUnlockJob = null
                        dragGestureActive = false
                        gestureMode = FullscreenGestureMode.None
                        seekCancelPending = false
                    },
                    onDrag = { change, dragAmount ->
                        if (!dragGestureActive) return@detectEdgeSafeDragGestures
                        change.consume()
                        dragDelta += dragAmount.x
                        dragVerticalDelta += dragAmount.y
                        if (gestureMode == FullscreenGestureMode.None) {
                            if (kotlin.math.hypot(dragDelta, dragVerticalDelta) < minDragThreshold) {
                                return@detectEdgeSafeDragGestures
                            }
                            if (shouldEngageHorizontalPlayerSeek(dragDelta, dragVerticalDelta)) {
                                gestureMode = FullscreenGestureMode.Seek
                                seekSceneHaptic.performHapticFeedback(
                                    androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
                                )
                            } else {
                                val allowLevelGestures = playerInteractionSettings.slideVolumeBrightnessEnabled
                                gestureMode = when {
                                    dragStartX < screenWidth * 0.3f && allowLevelGestures -> {
                                        gestureValue = startBrightness.coerceIn(0f, 1f)
                                        FullscreenGestureMode.Brightness
                                    }
                                    dragStartX > screenWidth * 0.7f && allowLevelGestures -> {
                                        gestureValue = if (maxVolume > 0) startVolumeStep.toFloat() / maxVolume else 0f
                                        volumeCapUnlockedForGesture = false
                                        volumeCapHitDuringCurrentGesture = false
                                        volumeCapHoldUnlockJob?.cancel()
                                        volumeCapHoldUnlockJob = null
                                        FullscreenGestureMode.Volume
                                    }
                                    dragStartX in (screenWidth * 0.3f)..(screenWidth * 0.7f) &&
                                        playerInteractionSettings.centerSwipeToFullscreenEnabled &&
                                        abs(dragVerticalDelta) >= 1f &&
                                        abs(dragVerticalDelta) > abs(dragDelta) * 1.2f -> {
                                        swipeExitAccumulatedY = dragVerticalDelta
                                        FullscreenGestureMode.SwipeToExit
                                    }
                                    else -> {
                                        dragGestureActive = false
                                        FullscreenGestureMode.None
                                    }
                                }
                            }
                        } else if (gestureMode == FullscreenGestureMode.SwipeToExit) {
                            swipeExitAccumulatedY += dragAmount.y
                        }
                        when (gestureMode) {
                            FullscreenGestureMode.Brightness -> {
                                val deltaPercent = -dragVerticalDelta / screenHeight.coerceAtLeast(1f) *
                                    playerInteractionSettings.gestureSensitivity
                                val newBrightness = (startBrightness + deltaPercent).coerceIn(0f, 1f)
                                gestureValue = newBrightness
                                currentBrightness = newBrightness
                                if (com.android.purebilibili.feature.video.ui.section
                                        .shouldApplyGestureBrightnessUpdate(newBrightness, lastAppliedBrightness)
                                ) {
                                    context.findHostActivity()?.window?.let { window ->
                                        val params = window.attributes
                                        params.screenBrightness = newBrightness
                                        window.attributes = params
                                    }
                                    lastAppliedBrightness = newBrightness
                                }
                            }
                            FullscreenGestureMode.Volume -> {
                                val startPercent = if (maxVolume > 0) startVolumeStep.toFloat() / maxVolume else 0f
                                val proposedPercent = com.android.purebilibili.feature.video.ui.section
                                    .resolveIncrementalLevelGestureValue(
                                        currentFraction = gestureValue,
                                        dragDeltaY = dragAmount.y,
                                        gestureHeightPx = screenHeight.coerceAtLeast(1f),
                                        gestureSensitivity = playerInteractionSettings.gestureSensitivity,
                                    )
                                val capFraction = com.android.purebilibili.feature.video.ui.section
                                    .resolveEffectiveVolumeGestureCapFraction(
                                        maxPercent = playerInteractionSettings.volumeGestureMaxPercent,
                                        darkCapEnabled = playerInteractionSettings.volumeGestureDarkCapEnabled,
                                        darkMaxPercent = playerInteractionSettings.volumeGestureDarkMaxPercent,
                                        isDarkTheme = isDarkTheme,
                                    )
                                val capDecision = com.android.purebilibili.feature.video.ui.section
                                    .resolveCappedVolumeGestureFraction(
                                        currentFraction = gestureValue,
                                        proposedFraction = proposedPercent,
                                        startFraction = startPercent,
                                        capFraction = capFraction,
                                        isUnlockedForGesture = volumeCapUnlockedForGesture,
                                        nowMs = android.os.SystemClock.elapsedRealtime(),
                                        lastCapHitAtMs = lastVolumeCapHitAtMs,
                                    )
                                if (capDecision.unlockedByReenter) {
                                    volumeCapUnlockedForGesture = true
                                    lastVolumeCapHitAtMs = 0L
                                    volumeCapHoldUnlockJob?.cancel()
                                    volumeCapHoldUnlockJob = null
                                    haptic.performHapticFeedback(
                                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                                    )
                                    com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                                        context,
                                        context.getString(com.android.purebilibili.R.string.w20_pb_vol_cap_unlocked_toast),
                                    )
                                } else if (capDecision.hitCap) {
                                    if (!volumeCapHitDuringCurrentGesture) {
                                        volumeCapHitDuringCurrentGesture = true
                                        haptic.performHapticFeedback(
                                            androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                                        )
                                        val capPct = kotlin.math.round(capFraction * 100f).toInt()
                                        com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                                            context,
                                            context.getString(com.android.purebilibili.R.string.w20_pb_vol_cap_hit_toast_fmt, capPct),
                                        )
                                    }
                                    if (volumeCapHoldUnlockJob?.isActive != true) {
                                        volumeCapHoldUnlockJob = scope.launch {
                                            kotlinx.coroutines.delay(
                                                com.android.purebilibili.feature.video.ui.section
                                                    .VOLUME_GESTURE_CAP_HOLD_UNLOCK_MS
                                            )
                                            if (gestureMode == FullscreenGestureMode.Volume &&
                                                !volumeCapUnlockedForGesture
                                            ) {
                                                volumeCapUnlockedForGesture = true
                                                lastVolumeCapHitAtMs = 0L
                                                haptic.performHapticFeedback(
                                                    androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                                                )
                                                com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                                                    context,
                                                    context.getString(com.android.purebilibili.R.string.w20_pb_vol_cap_unlocked_toast),
                                                )
                                            }
                                        }
                                    }
                                } else if (proposedPercent < capFraction - 0.01f) {
                                    volumeCapHoldUnlockJob?.cancel()
                                    volumeCapHoldUnlockJob = null
                                }
                                val newPercent = capDecision.appliedFraction
                                val targetStep = com.android.purebilibili.feature.video.ui.section
                                    .resolveVolumeStreamStepFromContinuousFraction(
                                        volumeFraction = newPercent,
                                        maxVolumeStep = maxVolume,
                                    )
                                if (targetStep != lastAppliedVolumeStep) {
                                    audioManager.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        targetStep,
                                        0
                                    )
                                    lastAppliedVolumeStep = targetStep
                                }
                                gestureValue = newPercent
                            }
                            FullscreenGestureMode.Seek -> {
                                val seekDelta = resolveHorizontalSeekDeltaMs(
                                    totalDragDistanceX = dragDelta,
                                    containerWidthPx = screenWidth,
                                    gestureSensitivity = playerInteractionSettings.gestureSensitivity,
                                    durationMs = duration,
                                    fixedSeekEnabled = playerInteractionSettings.fullscreenSwipeSeekEnabled,
                                    fixedSeekSeconds = playerInteractionSettings.swipeSeekSeconds,
                                )
                                if (seekDelta != null) {
                                    seekPreviewPosition = (gestureSeekStartPosition + seekDelta).coerceIn(0L, duration)
                                    seekCancelPending = isInSeekCancelEscapeZone(
                                        positionX = change.position.x,
                                        positionY = change.position.y,
                                        containerWidthPx = screenWidth,
                                        containerHeightPx = screenHeight
                                    )
                                    currentProgress = if (duration > 0L) {
                                        (seekPreviewPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                    if (
                                        shouldTriggerSeekStepHaptic(
                                            previousTargetMs = lastSeekHapticTargetMs,
                                            currentTargetMs = seekPreviewPosition
                                        )
                                    ) {
                                        latestSeekAdaptiveTickHaptic()
                                        lastSeekHapticTargetMs = seekPreviewPosition
                                    }
                                }
                            }
                            else -> {}
                        }
                    }
                )
            }
    ) {
        AppDropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false },
            offset = contextMenuOffset,
        ) {
            AppDropdownMenuItem(
                text = { AppText(stringResource(if (isPlaying) R.string.vp_ov_pause else R.string.vp_ov_play)) },
                onClick = {
                    showContextMenu = false
                    player?.let(::togglePlayerPlaybackFromUserAction)
                },
            )
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.vp_ov_seek_backward_sec, seekBackwardSeconds)) },
                onClick = {
                    showContextMenu = false
                    player?.let { targetPlayer ->
                        val target = (targetPlayer.currentPosition - seekBackwardSeconds * 1_000L)
                            .coerceAtLeast(0L)
                        seekPlayerFromUserAction(targetPlayer, target)
                        danmakuManager.seekTo(target)
                    }
                },
            )
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.vp_ov_seek_forward_sec, seekForwardSeconds)) },
                onClick = {
                    showContextMenu = false
                    player?.let { targetPlayer ->
                        val durationLimit = targetPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                        val target = (targetPlayer.currentPosition + seekForwardSeconds * 1_000L)
                            .coerceAtMost(durationLimit)
                        seekPlayerFromUserAction(targetPlayer, target)
                        danmakuManager.seekTo(target)
                    }
                },
            )
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.vp_ov_exit_fullscreen)) },
                onClick = {
                    showContextMenu = false
                    onDismiss()
                },
            )
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.vp_ov_back_to_detail)) },
                onClick = {
                    showContextMenu = false
                    onNavigateToDetail()
                },
            )
        }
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
        val danmakuSmartOcclusion = danmakuSettings.smartOcclusion
        val danmakuBlockRulesRaw = danmakuSettings.blockRulesRaw
        val danmakuBlockRules = danmakuSettings.blockRules
        //  获取当前 cid 并加载弹幕
        val currentCid = miniPlayerManager.currentCid
        LaunchedEffect(danmakuManager, loadedDanmakuSettings) {
            loadedDanmakuSettings?.let { danmakuManager.updateSettings(settings = it) }
        }
        LaunchedEffect(danmakuManager, currentCid, danmakuEnabled, danmakuSettingsLoaded, player) {
            if (!danmakuSettingsLoaded) return@LaunchedEffect
            if (currentCid > 0 && danmakuEnabled) {
                danmakuManager.isEnabled = true
                // UP 主弹幕徽章：全屏路径经小窗管理器，owner.mid 从其缓存的详情状态取
                danmakuManager.bindUpOwnerMid(
                    miniPlayerManager.cachedUiState?.info?.owner?.mid ?: 0L
                )

                val metadataDurationMs = miniPlayerManager.cachedUiState
                    ?.info
                    ?.pages
                    ?.firstOrNull { it.cid == currentCid }
                    ?.duration
                    ?.times(1_000L)
                    ?: 0L
                var durationMs = resolveDanmakuDurationHintMs(
                    playerDurationMs = player?.duration ?: 0L,
                    metadataDurationMs = metadataDurationMs,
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
                        delay(DANMAKU_DURATION_READY_WAIT_INTERVAL_MS)
                        waitedMs += DANMAKU_DURATION_READY_WAIT_INTERVAL_MS
                        durationMs = player?.duration?.takeIf { it > 0L } ?: 0L
                        if (durationMs > 0L) break
                    }
                }

                danmakuManager.loadDanmaku(
                    currentCid,
                    miniPlayerManager.currentAid,
                    durationMs,
                    miniPlayerManager.currentBvid.orEmpty()
                )
            } else if (!danmakuEnabled) {
                danmakuManager.isEnabled = false
            }
        }

        // 播放器 owner 成对绑定；渲染 View 由 AndroidView.onRelease 独立解绑。
        DisposableEffect(danmakuManager, player) {
            player?.let { danmakuManager.attachPlayer(it) }
            onDispose {
                player?.let(danmakuManager::detachPlayer)
            }
        }

        // 视频播放器：tabletop 下画面限于铰链上屏，其余姿态整窗居中。
        val fullscreenVideoSurface: @Composable () -> Unit = {
            player?.let { exoPlayer ->
            val useTextureSurface = com.android.purebilibili.feature.video.ui.components.rememberCompatibleVideoTextureSurface(
                exoPlayer, miniPlayerManager.cachedUiState?.currentQuality ?: 0,
            )
            com.android.purebilibili.core.ui.foldable.ReportActiveFoldableSurfaceView(
                active = !useTextureSurface,
            )
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                val viewportLayout = remember(maxWidth, maxHeight, aspectRatio, playerVideoSize) {
                    with(density) {
                        com.android.purebilibili.feature.video.ui.components.resolveVideoViewportLayout(
                            containerWidth = maxWidth.roundToPx(),
                            containerHeight = maxHeight.roundToPx(),
                            aspectRatio = aspectRatio,
                            videoWidth = playerVideoSize.width,
                            videoHeight = playerVideoSize.height,
                        )
                    }
                }
                val viewportModifier = with(density) {
                    Modifier
                        .requiredSize(
                            width = viewportLayout.width.toDp(),
                            height = viewportLayout.height.toDp()
                        )
                }

                LaunchedEffect(playerViewRef, exoPlayer, viewportLayout, aspectRatio, playerVideoSize) {
                    playerViewRef?.let { view ->
                        schedulePlayerViewViewportRefresh(
                            playerView = view,
                            resizeMode = aspectRatio.playerResizeMode,
                            expectedWidth = viewportLayout.width,
                            expectedHeight = viewportLayout.height,
                            videoWidth = playerVideoSize.width,
                            videoHeight = playerVideoSize.height,
                        )
                    }
                }

                key(exoPlayer, useTextureSurface, configuration.orientation) {
                AndroidView(
                    factory = { ctx ->
                        com.android.purebilibili.feature.video.ui.components.createVideoPlayerView(ctx, useTextureSurface).apply {
                            fullscreenExpansion?.frame?.observeFirstFrame()
                            this.player = exoPlayer
                            useController = false
                            keepScreenOn = keepFullscreenPlaybackAwake
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            resizeMode = aspectRatio.playerResizeMode
                            playerViewRef = this
                        }
                    },
                    update = { playerView ->
                        playerView.player = exoPlayer
                        playerView.keepScreenOn = keepFullscreenPlaybackAwake
                        playerView.resizeMode = aspectRatio.playerResizeMode
                        playerViewRef = playerView
                    },
                    onRelease = { view ->
                        cancelPlayerViewViewportRefresh(view)
                        if (playerViewRef === view) playerViewRef = null
                        view.player = null
                    },
                    modifier = if (fullscreenExpansion == null) viewportModifier else viewportModifier
                        .onGloballyPositioned { coordinates ->
                            val bounds = coordinates.boundsInWindow()
                            if (!bounds.isEmpty) fullscreenExpansion.viewportBounds = bounds
                        },
                )
                }

                if (danmakuEnabled) {
                    key(danmakuManager) {
                        AndroidView(
                            factory = { ctx ->
                                DanmakuRenderView(ctx).apply {
                                    danmakuManager.useFullscreenTextSize = true
                                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    configureAsPassiveDanmakuOverlay()
                                    danmakuManager.attachView(this)
                                    com.android.purebilibili.core.util.Logger.d("FullscreenDanmaku", " DanmakuView (RenderEngine) created for fullscreen")
                                }
                            },
                            update = { view ->
                                danmakuManager.useFullscreenTextSize = true
                                if (view.width > 0 && view.height > 0) {
                                    val sizeTag = "${view.width}x${view.height}"
                                    if (view.tag != sizeTag) {
                                        view.tag = sizeTag
                                        danmakuManager.attachView(view)
                                        com.android.purebilibili.core.util.Logger.d("FullscreenDanmaku", " DanmakuView update: size=${view.width}x${view.height}")
                                    }
                                }
                            },
                            onRelease = { view -> danmakuManager.detachView(view) },
                            modifier = viewportModifier
                        )
                    }
                }
            }
            }
        }

        val tabletopVideoHostHeightDp = tabletopLayoutPolicy.videoHostHeightDp?.dp
        if (tabletopVideoHostHeightDp != null) {
            // 上屏分区：画面与弹幕对齐铰链上方，控制条由下方窗格承接。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(tabletopVideoHostHeightDp)
                    .align(Alignment.TopStart),
                contentAlignment = Alignment.Center,
            ) {
                fullscreenVideoSurface()
            }
        } else {
            fullscreenVideoSurface()
        }

        // Same stable hit surface as inline/fullscreen detail playback; controls stay above it.
        PlayerGestureInputSurface(modifier = Modifier.matchParentSize())

        // 手势指示器与 Seek 取消提示：悬停态锚定在上半屏，避免压在水平折痕上。
        Box(
            modifier = if (tabletopVideoHostHeightDp != null) {
                Modifier
                    .fillMaxWidth()
                    .height(tabletopVideoHostHeightDp)
                    .align(Alignment.TopCenter)
            } else {
                Modifier.matchParentSize()
            },
        ) {
            if (!screenLocked) {
                com.android.purebilibili.feature.video.ui.section.PlayerDoubleTapSeekWaveOverlay(
                    burst = doubleTapSeekBurst,
                    onFinished = { doubleTapSeekBurst = null },
                )
            }

            if (gestureMode != FullscreenGestureMode.None &&
                gestureMode != FullscreenGestureMode.SwipeToExit
            ) {
                GestureIndicator(
                    mode = gestureMode,
                    value = when (gestureMode) {
                        FullscreenGestureMode.Brightness -> currentBrightness
                        FullscreenGestureMode.Volume -> gestureValue
                        FullscreenGestureMode.Seek -> currentProgress
                        else -> 0f
                    },
                    seekTime = if (gestureMode == FullscreenGestureMode.Seek) seekPreviewPosition else null,
                    duration = duration,
                    hazeState = overlayHazeState,
                    // Level overlays (esp. MIUIX edge rails) need full-size host for side alignment.
                    modifier = if (gestureMode == FullscreenGestureMode.Seek) {
                        Modifier.align(Alignment.Center)
                    } else {
                        Modifier.fillMaxSize()
                    }
                )
            }

            //  Seek 逃生口提示：拖动进度时手指进入顶部角落，松手取消进退
            AnimatedVisibility(
                visible = gestureMode == FullscreenGestureMode.Seek && seekCancelPending,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 96.dp),
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(300))
            ) {
                AppSurface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shadowElevation = 4.dp
                ) {
                    AppText(
                        text = stringResource(R.string.vp_ov_release_to_cancel_seek),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (screenLocked) {
            Box(Modifier.matchParentSize().pointerInput(Unit) {
                detectTapGestures {
                    showControls = !showControls
                    lastInteractionTime = System.currentTimeMillis()
                }
            })
        }
        if (showControls && (screenLocked || lockButtonEnabled) &&
            gestureMode == FullscreenGestureMode.None && (screenLocked || gesturesEnabled)
        ) {
            FullscreenLockButton(
                visualState = resolveFullscreenLockButtonVisualState(screenLocked),
                onClick = toggleLock,
                cornerRadiusDp = 8,
                iconSizeDp = 15,
                modifier = Modifier.align(Alignment.CenterStart)
                    .playerLockSafeArea(playerControlHorizontalInsets(true, isVerticalContent))
                    .padding(start = 4.dp),
            )
        }

        // 控制层
        AnimatedVisibility(
            visible = !screenLocked && showControls && gestureMode == FullscreenGestureMode.None,
            enter = fadeIn(tween(200)),
            exit = if (screenLocked) ExitTransition.None else fadeOut(tween(300))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // 顶部渐变 + 返回按钮和标题
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        AppIconButton(onClick = onDismiss) {
                            AppIcon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.vp_ov_back_to_mini), tint = Color.White)
                        }
                        Spacer(Modifier.width(8.dp))
                        AppText(
                            text = miniPlayerManager.currentTitle,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .copyOnLongPress(miniPlayerManager.currentTitle, stringResource(R.string.vp_ov_video_title_label))
                        )

                        AppText(
                            text = currentClockText,
                            color = Color.White.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 8.dp)
                        )

                        //  [新增] 弹幕开关按钮；开启态跟随选中主题色，与玻璃底栏共用 selectionAccent 入口。
                        val danmakuActiveColor = AppContentColors.selectionAccent(
                            com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                        )
                        val danmakuInactiveColor = Color.White.copy(alpha = 0.74f)
                        NativeDanmakuToggleButton(
                            enabled = danmakuEnabled,
                            onToggle = {
                                val newValue = !danmakuEnabled
                                danmakuManager.isEnabled = newValue
                                scope.launch {
                                    SettingsManager.setDanmakuEnabled(context, newValue, danmakuScope)
                                }
                                com.android.purebilibili.core.util.Logger.d(
                                    "FullscreenDanmaku",
                                    " Danmaku toggle: $newValue",
                                )
                            },
                            activeTint = danmakuActiveColor,
                            inactiveTint = danmakuInactiveColor,
                        )

                        //  [新增] 弹幕设置按钮
                        AppIconButton(onClick = { showDanmakuSettings = true }) {
                            AppIcon(Icons.Outlined.Settings, stringResource(R.string.vp_dm_title_basic), tint = Color.White)
                        }
                    }
                }

                //  [修改] 移除中间大按钮，改为在底部控制栏左侧显示

                // 底部进度条和控制按钮：悬停态置入下半屏舒适触控区，普通全屏贴底保留视觉沉浸。
                Box(
                    modifier = if (tabletopVideoHostHeightDp != null) {
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .padding(top = tabletopVideoHostHeightDp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .height(90.dp)
                            .align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (tabletopVideoHostHeightDp != null) 24.dp else 16.dp)
                    ) {
                        // 进度条行
                        CompositionLocalProvider(
                            LocalVideoProgressScrubbingConfig provides VideoProgressScrubbingConfig(
                                fineScrubbingEnabled = playerInteractionSettings.progressFineScrubbingEnabled,
                                snapAndOriginCancelEnabled = playerInteractionSettings.progressSnapAndOriginCancelEnabled,
                                relativeDragEnabled = playerInteractionSettings.progressRelativeDragEnabled,
                            )
                        ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppIconButton(
                                onClick = {
                                    lastInteractionTime = System.currentTimeMillis()
                                    player?.let {
                                        applyPlaybackButtonUserAction(player = it)
                                        isPlaying = resolveOverlayPlaybackButtonPlayingState(
                                            isPlaying = it.isPlaying,
                                            playWhenReady = it.playWhenReady,
                                            playbackState = it.playbackState,
                                        )
                                    }
                                },
                            ) {
                                AppIcon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(if (isPlaying) R.string.vp_ov_pause else R.string.vp_ov_play),
                                    tint = AppContentColors.accent(),
                                    modifier = Modifier.size(32.dp),
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            FullscreenProgressReadout(displayedProgressState)
                            FullscreenSeekSlider(
                                progress = { currentProgress },
                                displayed = displayedProgressState,
                                onSeek = { newProgress ->
                                    val seekableDuration = resolveSeekableDurationMs(
                                        playbackDurationMs = duration,
                                        fallbackDurationMs = miniPlayerManager.duration
                                    )
                                    val newPosition = (newProgress * seekableDuration).toLong()
                                    player?.let {
                                        pendingGestureSeekPositionMs = newPosition
                                        seekPlayerFromUserAction(it, newPosition)
                                        danmakuManager.seekTo(newPosition)
                                    }
                                    currentProgress = newProgress
                                },
                                onSeekStart = {
                                    danmakuManager.prepareForSeekScrub()
                                    lastInteractionTime = System.currentTimeMillis()
                                },
                                onSeekDragCancel = {
                                    danmakuManager.cancelSeekScrub()
                                },
                                duration = duration,
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            )

                            AppText(FormatUtils.formatDuration((duration / 1000).toInt()), color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        //  底部控制按钮行
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 倍速按钮
                            FullscreenControlButton(
                                text = PlaybackSpeed.formatSpeed(playbackSpeed),
                                isHighlighted = playbackSpeed != 1.0f,
                                onClick = { showSpeedMenu = true }
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            // 比例按钮
                            FullscreenControlButton(
                                text = aspectRatio.displayName,
                                isHighlighted = aspectRatio != VideoAspectRatio.FIT,
                                onClick = { showRatioMenu = true }
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            //  弹幕设置按钮（横屏/全屏底栏右侧）
                            FullscreenControlButton(
                                text = stringResource(R.string.vp_ov_danmaku_short),
                                isHighlighted = false,
                                onClick = { showDanmakuSettings = true }
                            )
                        }
                    }
                }
            }
        }

        //  [新增] 弹幕设置面板
        if (showDanmakuSettings) {
            //  使用本地状态确保滑动条可以更新
            var localOpacity by remember(danmakuOpacity) { mutableFloatStateOf(danmakuOpacity) }
            var localFontScale by remember(danmakuFontScale) { mutableFloatStateOf(danmakuFontScale) }
            var localFontWeight by remember(danmakuSettings.fontWeight) {
                mutableIntStateOf(danmakuSettings.fontWeight)
            }
            var localSpeed by remember(danmakuSpeed) { mutableFloatStateOf(danmakuSpeed) }
            var localDisplayArea by remember(danmakuDisplayArea) { mutableFloatStateOf(danmakuDisplayArea) }
            var localStrokeWidth by remember(danmakuSettings.strokeWidth) {
                mutableFloatStateOf(danmakuSettings.strokeWidth)
            }
            var localTextColor by remember(danmakuSettings.textColor) {
                mutableIntStateOf(danmakuSettings.textColor)
            }
            var localLineHeight by remember(danmakuSettings.lineHeight) {
                mutableFloatStateOf(danmakuSettings.lineHeight)
            }
            var localScrollDurationSeconds by remember(danmakuSettings.scrollDurationSeconds) {
                mutableFloatStateOf(danmakuSettings.scrollDurationSeconds)
            }
            var localStaticDurationSeconds by remember(danmakuSettings.staticDurationSeconds) {
                mutableFloatStateOf(danmakuSettings.staticDurationSeconds)
            }
            var localScrollFixedVelocity by remember(danmakuSettings.scrollFixedVelocity) {
                mutableStateOf(danmakuSettings.scrollFixedVelocity)
            }
            var localStaticDanmakuToScroll by remember(danmakuSettings.staticDanmakuToScroll) {
                mutableStateOf(danmakuSettings.staticDanmakuToScroll)
            }
            var localMassiveMode by remember(danmakuSettings.massiveMode) {
                mutableStateOf(danmakuSettings.massiveMode)
            }
            var localMergeDuplicates by remember(danmakuMergeDuplicates) { mutableStateOf(danmakuMergeDuplicates) }
            var localDuplicateMergeWindowMs by remember(danmakuDuplicateMergeWindowMs) {
                mutableIntStateOf(danmakuDuplicateMergeWindowMs)
            }
            var localDuplicateMergeCountThreshold by remember(danmakuDuplicateMergeCountThreshold) {
                mutableIntStateOf(danmakuDuplicateMergeCountThreshold)
            }
            var localAllowScroll by remember(danmakuAllowScroll) { mutableStateOf(danmakuAllowScroll) }
            var localAllowTop by remember(danmakuAllowTop) { mutableStateOf(danmakuAllowTop) }
            var localAllowBottom by remember(danmakuAllowBottom) { mutableStateOf(danmakuAllowBottom) }
            var localAllowColorful by remember(danmakuAllowColorful) { mutableStateOf(danmakuAllowColorful) }
            var localAllowSpecial by remember(danmakuAllowSpecial) { mutableStateOf(danmakuAllowSpecial) }
            var localWeightFilterLevel by remember(danmakuSettings.weightFilterLevel) {
                mutableIntStateOf(danmakuSettings.weightFilterLevel)
            }
            var localHideInteractiveCommands by remember(danmakuSettings.hideInteractiveCommands) {
                mutableStateOf(danmakuSettings.hideInteractiveCommands)
            }
            var localSmartOcclusion by remember(danmakuSmartOcclusion) { mutableStateOf(danmakuSmartOcclusion) }
            var localBlockRulesRaw by remember(danmakuBlockRulesRaw) { mutableStateOf(danmakuBlockRulesRaw) }
            var localFullscreenPanelWidthMode by remember(danmakuSettings.fullscreenPanelWidthMode) {
                mutableStateOf(danmakuSettings.fullscreenPanelWidthMode)
            }
            var localPortraitDisplayAreaMode by remember(danmakuSettings.portraitDisplayAreaMode) {
                mutableStateOf(danmakuSettings.portraitDisplayAreaMode)
            }

            DanmakuSettingsPanel(
                isFullscreen = true,
                onSliderPreview = { parameter, next ->
                    com.android.purebilibili.feature.video.ui.components.applyDanmakuSliderPreview(danmakuManager, parameter, next)
                },
                settingsScope = danmakuScope,
                opacity = localOpacity,
                fontScale = localFontScale,
                showAdvancedSection = true,
                fontWeight = localFontWeight,
                speed = localSpeed,
                displayArea = localDisplayArea,
                strokeWidth = localStrokeWidth,
                textColor = localTextColor,
                lineHeight = localLineHeight,
                scrollDurationSeconds = localScrollDurationSeconds,
                staticDurationSeconds = localStaticDurationSeconds,
                scrollFixedVelocity = localScrollFixedVelocity,
                staticDanmakuToScroll = localStaticDanmakuToScroll,
                massiveMode = localMassiveMode,
                mergeDuplicates = localMergeDuplicates,
                duplicateMergeWindowMs = localDuplicateMergeWindowMs,
                duplicateMergeCountThreshold = localDuplicateMergeCountThreshold,
                allowScroll = localAllowScroll,
                allowTop = localAllowTop,
                allowBottom = localAllowBottom,
                allowColorful = localAllowColorful,
                allowSpecial = localAllowSpecial,
                weightFilterLevel = localWeightFilterLevel,
                hideInteractiveCommands = localHideInteractiveCommands,
                showBlockRuleEditor = true,
                showSmartOcclusionSection = true,
                blockRulesRaw = localBlockRulesRaw,
                smartOcclusion = localSmartOcclusion,
                fullscreenWidthMode = localFullscreenPanelWidthMode,
                portraitDisplayAreaMode = localPortraitDisplayAreaMode,
                onOpacityChange = {
                    localOpacity = it
                    danmakuManager.opacity = it
                    SettingsManager.saveDanmakuOpacity(context, it, danmakuScope)
                },
                onFontScaleChange = {
                    localFontScale = it
                    danmakuManager.fontScale = it
                    scope.launch { SettingsManager.setDanmakuFontScale(context, it, danmakuScope) }
                },
                onFontWeightChange = {
                    localFontWeight = it
                    danmakuManager.fontWeight = it
                    scope.launch { SettingsManager.setDanmakuFontWeight(context, it, danmakuScope) }
                },
                onSpeedChange = {
                    localSpeed = it
                    danmakuManager.speedFactor = it
                    scope.launch { SettingsManager.setDanmakuSpeed(context, it, danmakuScope) }
                },
                onDisplayAreaChange = {
                    localDisplayArea = it
                    danmakuManager.displayArea = it
                    scope.launch { SettingsManager.setDanmakuArea(context, it, danmakuScope) }
                },
                onStrokeWidthChange = {
                    localStrokeWidth = it
                    danmakuManager.strokeWidth = it
                    scope.launch { SettingsManager.setDanmakuStrokeWidth(context, it, danmakuScope) }
                },
                onTextColorChange = {
                    localTextColor = it
                    danmakuManager.textColor = it
                    scope.launch { SettingsManager.setDanmakuTextColor(context, it, danmakuScope) }
                },
                onLineHeightChange = {
                    localLineHeight = it
                    danmakuManager.lineHeight = it
                    scope.launch { SettingsManager.setDanmakuLineHeight(context, it, danmakuScope) }
                },
                onScrollDurationSecondsChange = {
                    localScrollDurationSeconds = it
                    danmakuManager.scrollDurationSeconds = it
                    scope.launch {
                        SettingsManager.setDanmakuScrollDurationSeconds(context, it, danmakuScope)
                    }
                },
                onStaticDurationSecondsChange = {
                    localStaticDurationSeconds = it
                    danmakuManager.staticDurationSeconds = it
                    scope.launch {
                        SettingsManager.setDanmakuStaticDurationSeconds(context, it, danmakuScope)
                    }
                },
                onScrollFixedVelocityChange = {
                    localScrollFixedVelocity = it
                    danmakuManager.scrollFixedVelocity = it
                    scope.launch {
                        SettingsManager.setDanmakuScrollFixedVelocity(context, it, danmakuScope)
                    }
                },
                onStaticDanmakuToScrollChange = {
                    localStaticDanmakuToScroll = it
                    danmakuManager.staticDanmakuToScroll = it
                    scope.launch { SettingsManager.setDanmakuStaticToScroll(context, it, danmakuScope) }
                },
                onMassiveModeChange = {
                    localMassiveMode = it
                    danmakuManager.massiveMode = it
                    scope.launch { SettingsManager.setDanmakuMassiveMode(context, it, danmakuScope) }
                },
                onMergeDuplicatesChange = {
                    localMergeDuplicates = it
                    // 需要在 Manager 中添加临时变量或直接持久化
                    // 对于 Switch 这种立即生效的 Prefernce，直接存就行
                    scope.launch { SettingsManager.setDanmakuMergeDuplicates(context, it, danmakuScope) }
                },
                onDuplicateMergeWindowMsChange = {
                    localDuplicateMergeWindowMs = it
                    scope.launch { SettingsManager.setDanmakuDuplicateMergeWindowMs(context, it, danmakuScope) }
                },
                onDuplicateMergeCountThresholdChange = {
                    localDuplicateMergeCountThreshold = it
                    scope.launch { SettingsManager.setDanmakuDuplicateMergeCountThreshold(context, it, danmakuScope) }
                },
                onAllowScrollChange = {
                    localAllowScroll = it
                    scope.launch { SettingsManager.setDanmakuAllowScroll(context, it, danmakuScope) }
                },
                onAllowTopChange = {
                    localAllowTop = it
                    scope.launch { SettingsManager.setDanmakuAllowTop(context, it, danmakuScope) }
                },
                onAllowBottomChange = {
                    localAllowBottom = it
                    scope.launch { SettingsManager.setDanmakuAllowBottom(context, it, danmakuScope) }
                },
                onAllowColorfulChange = {
                    localAllowColorful = it
                    scope.launch { SettingsManager.setDanmakuAllowColorful(context, it, danmakuScope) }
                },
                onAllowSpecialChange = {
                    localAllowSpecial = it
                    scope.launch { SettingsManager.setDanmakuAllowSpecial(context, it, danmakuScope) }
                },
                onWeightFilterLevelChange = {
                    localWeightFilterLevel = it
                    danmakuManager.weightFilterLevel = it
                    scope.launch { SettingsManager.setDanmakuWeightFilterLevel(context, it) }
                },
                onHideInteractiveCommandsChange = {
                    localHideInteractiveCommands = it
                    scope.launch { SettingsManager.setDanmakuHideInteractiveCommands(context, it) }
                },
                onSmartOcclusionChange = {
                    localSmartOcclusion = it
                    scope.launch { SettingsManager.setDanmakuSmartOcclusion(context, it) }
                },
                onBlockRulesRawChange = {
                    localBlockRulesRaw = it
                    scope.launch { SettingsManager.setDanmakuBlockRulesRaw(context, it, danmakuScope) }
                },
                onFullscreenWidthModeChange = {
                    localFullscreenPanelWidthMode = it
                    scope.launch { SettingsManager.setDanmakuFullscreenPanelWidthMode(context, it) }
                },
                onPortraitDisplayAreaModeChange = {
                    localPortraitDisplayAreaMode = it
                    scope.launch { SettingsManager.setPortraitDanmakuDisplayAreaMode(context, it) }
                },
                onDismiss = { showDanmakuSettings = false }
            )
        }

        //  播放速度选择菜单
        if (showSpeedMenu) {
            com.android.purebilibili.feature.video.ui.components.SpeedSelectionMenu(
                currentSpeed = playbackSpeed,
                onSpeedSelected = { speed ->
                    playbackSpeed = speed
                    player?.setPlaybackSpeed(speed)
                    scope.launch {
                        SettingsManager.setLastPlaybackSpeed(context, speed)
                    }
                    showSpeedMenu = false
                    lastInteractionTime = System.currentTimeMillis()
                },
                onDismiss = { showSpeedMenu = false },
                placement = SpeedSelectionMenuPlacement.RIGHT_SIDE
            )
        }

        //  视频比例选择菜单
        if (showRatioMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .pointerInput(Unit) {
                        detectTapGestures { showRatioMenu = false }
                    },
                contentAlignment = Alignment.Center
            ) {
                com.android.purebilibili.feature.video.ui.components.AspectRatioMenu(
                    currentRatio = aspectRatio,
                    onRatioSelected = { ratio ->
                        val safeRatio = resolveSafeVideoAspectRatio(
                            preferred = ratio,
                            isVerticalVideo = isVerticalContent
                        )
                        aspectRatio = safeRatio
                        aspectRatioSession.select(safeRatio)
                        scope.launch { aspectRatioSession.saveIfRemembered(context, safeRatio) }
                        showRatioMenu = false
                        lastInteractionTime = System.currentTimeMillis()
                    },
                    onDismiss = { showRatioMenu = false }
                )
            }
        }
    }
}

@Composable
private fun GestureIndicator(
    mode: FullscreenGestureMode,
    value: Float,
    seekTime: Long?,
    duration: Long,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier
) {
    val playerChromeProfile = rememberAppPlayerChromeProfile()
    val overlayStyle = rememberGestureLevelOverlayStyle(playerChromeProfile.tabPresentation)
    val overlayShape = AppShapes.container(ContainerLevel.Card)
    if (mode == FullscreenGestureMode.Seek) {
        AppSurface(
            modifier = modifier.then(
                if (hazeState != null) {
                    Modifier.unifiedBlur(
                        hazeState = hazeState,
                        shape = overlayShape,
                        surfaceType = BlurSurfaceType.OVERLAY
                    )
                } else {
                    Modifier
                }
            ),
            shape = overlayShape,
            color = Color.Black.copy(alpha = 0.74f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.58f))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(min = 128.dp, max = 190.dp)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                PlayerFeedbackNumber(
                    value = (seekTime ?: 0L) / 1000L,
                    text = "${FormatUtils.formatDuration(((seekTime ?: 0) / 1000).toInt())} / ${FormatUtils.formatDuration((duration / 1000).toInt())}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    } else {
        val mappedMode = when (mode) {
            FullscreenGestureMode.Brightness -> VideoGestureMode.Brightness
            FullscreenGestureMode.Volume -> VideoGestureMode.Volume
            else -> VideoGestureMode.None
        }
        val kind = resolveGestureLevelKind(mappedMode)
        val sideAlignment = if (kind != null) {
            resolveGestureLevelOverlaySpec(
                style = overlayStyle,
                kind = kind,
                percent = value,
                brightnessColor = androidx.compose.ui.res.colorResource(com.android.purebilibili.R.color.player_brightness_accent),
            ).alignment
        } else {
            Alignment.Center
        }
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = sideAlignment
        ) {
            GestureLevelOverlayContent(
                mode = mappedMode,
                percent = value,
                style = overlayStyle,
                modifier = if (overlayStyle == GestureLevelOverlayStyle.Miuix) {
                    Modifier.padding(horizontal = 22.dp)
                } else {
                    Modifier
                }
            )
        }
    }
}

/**
 *  全屏底部控制按钮
 */
@Composable
private fun FullscreenControlButton(
    text: String,
    isHighlighted: Boolean = false,
    onClick: () -> Unit
) {
    AppSurface(
        onClick = onClick,
        shape = AppShapes.container(ContainerLevel.Chip),
        color = Color.Black.copy(alpha = 0.5f)
    ) {
        AppText(
            text = text,
            color = if (isHighlighted) AppContentColors.accent() else Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

private val FULLSCREEN_CLOCK_FORMATTER: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("HH:mm")

private fun formatCurrentClock(): String =
    java.time.LocalTime.now().format(FULLSCREEN_CLOCK_FORMATTER)

private const val FULLSCREEN_LANDSCAPE_WAIT_TIMEOUT_MS = 450L

internal fun shouldWaitForFullscreenLandscapeRotation(
    hasFullscreenExpansion: Boolean,
    orientation: Int,
    isInMultiWindowMode: Boolean,
    usesInWindowFullscreen: Boolean,
    isTabletopPosture: Boolean,
    sdkInt: Int = android.os.Build.VERSION.SDK_INT,
    smallestScreenWidthDp: Int = 0,
    waitTimedOut: Boolean = false,
): Boolean {
    if (!hasFullscreenExpansion || waitTimedOut) return false
    if (orientation == Configuration.ORIENTATION_LANDSCAPE) return false
    if (isInMultiWindowMode || usesInWindowFullscreen || isTabletopPosture) return false
    // Android 16+ (API 36+) ignores requestedOrientation on large screens (smallestWidth >= 600dp).
    if (sdkInt >= 36 && smallestScreenWidthDp >= 600) return false
    return true
}

private fun fullscreenTabletopLayout(
    appWindowAdaptiveInfo: com.android.purebilibili.core.util.AppWindowAdaptiveInfo,
    configuration: Configuration,
    density: Float,
) = com.android.purebilibili.core.util.resolvePlayerTabletopLayoutPolicy(
    foldPosture = appWindowAdaptiveInfo.posture,
    hingeOrientation = appWindowAdaptiveInfo.foldingFeature.hingeOrientation,
    hingeTopPx = appWindowAdaptiveInfo.foldingFeature.hingeBounds?.top,
    hingeBottomPx = appWindowAdaptiveInfo.foldingFeature.hingeBounds?.bottom,
    windowWidthPx = (configuration.screenWidthDp * density).toInt(),
    windowHeightPx = (configuration.screenHeightDp * density).toInt(),
    density = density,
)

@Composable
private fun FullscreenProgressReadout(displayed: State<PlayerProgress>) {
    val seconds by remember(displayed) { derivedStateOf { (displayed.value.current / 1000).toInt() } }
    AppText(FormatUtils.formatDuration(seconds), color = Color.White, style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun FullscreenSeekSlider(
    progress: () -> Float,
    displayed: State<PlayerProgress>,
    onSeek: (Float) -> Unit,
    onSeekStart: () -> Unit,
    onSeekDragCancel: () -> Unit,
    duration: Long,
    modifier: Modifier,
) {
    var dragging by remember(displayed) { mutableStateOf(false) }
    BoxWithConstraints(modifier) {
        ThinWigglyProgressBar(
            progress = progress(),
            seekPositionMs = displayed.value.current,
            isSeekScrubbing = dragging,
            layoutPolicy = resolvePortraitProgressBarLayoutPolicy(maxWidth.value.toInt()),
            onSeek = { dragging = false; onSeek(it) },
            onSeekStart = { dragging = true; onSeekStart() },
            onSeekDragCancel = { dragging = false; onSeekDragCancel() },
            duration = duration,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FullscreenGamepadEffects(
    player: Player?,
    screenLocked: Boolean,
    danmakuManager: com.android.purebilibili.feature.video.danmaku.DanmakuManager,
    danmakuEnabled: Boolean,
    audioManager: AudioManager,
    brightness: () -> Float,
    updateBrightness: (Float) -> Unit,
    onPendingSeek: (Long) -> Unit,
    controls: (Boolean) -> Unit,
    closeTopLayerOrExit: () -> Unit,
    onTripleAction: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val danmakuScope = com.android.purebilibili.core.store.DanmakuSettingsScope.LANDSCAPE
    val gamepadSceneToken = remember { Any() }
    var gamepadSavedSpeed by remember(player) { mutableStateOf<Float?>(null) }
    val latestGamepadDanmakuEnabled by rememberUpdatedState(danmakuEnabled)
    val latestGamepadCloseOrExit by rememberUpdatedState(closeTopLayerOrExit)
    val latestGamepadTripleAction by rememberUpdatedState(onTripleAction)
    DisposableEffect(gamepadSceneToken, player, screenLocked) {
        com.android.purebilibili.core.input.gamepad.GamepadControlEngine.registerScene(
            token = gamepadSceneToken,
            scene = com.android.purebilibili.core.input.gamepad.GamepadScene.VIDEO_FULLSCREEN,
        )
        onDispose {
            gamepadSavedSpeed?.let { saved ->
                player?.setPlaybackSpeed(saved)
                gamepadSavedSpeed = null
            }
            com.android.purebilibili.core.input.gamepad.GamepadControlEngine.unregisterScene(gamepadSceneToken)
        }
    }
    LaunchedEffect(gamepadSceneToken, player, screenLocked, danmakuManager) {
        com.android.purebilibili.core.input.gamepad.GamepadControlEngine.playerActions.collect { action ->
            if (!com.android.purebilibili.core.input.gamepad.GamepadControlEngine.isTopScene(gamepadSceneToken)) {
                return@collect
            }
            val targetPlayer = player ?: return@collect
            if (screenLocked) {
                controls(false)
                return@collect
            }
            when (action) {
                com.android.purebilibili.core.input.gamepad.GamepadPlayerAction.PlayPause -> {
                    togglePlayerPlaybackFromUserAction(targetPlayer)
                    controls(false)
                }
                is com.android.purebilibili.core.input.gamepad.GamepadPlayerAction.SeekRelative -> {
                    val upperBound = targetPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                    val targetPosition = (targetPlayer.currentPosition + action.deltaMs)
                        .coerceIn(0L, upperBound)
                    onPendingSeek(targetPosition)
                    seekPlayerFromUserAction(targetPlayer, targetPosition)
                    danmakuManager.seekTo(targetPosition)
                    controls(false)
                }
                is com.android.purebilibili.core.input.gamepad.GamepadPlayerAction.AdjustVolume -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        if (action.direction >= 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI,
                    )
                }
                is com.android.purebilibili.core.input.gamepad.GamepadPlayerAction.AdjustBrightness -> {
                    val nextBrightness = (brightness() + action.deltaFraction).coerceIn(0.02f, 1.0f)
                    updateBrightness(nextBrightness)
                    context.findHostActivity()?.window?.let { window ->
                        val params = window.attributes
                        params.screenBrightness = nextBrightness
                        window.attributes = params
                    }
                }
                com.android.purebilibili.core.input.gamepad.GamepadPlayerAction.ToggleMute -> {
                    com.android.purebilibili.core.player.PlayerVolumeController.toggleMuted(targetPlayer)
                }
                com.android.purebilibili.core.input.gamepad.GamepadPlayerAction.ToggleDanmaku -> {
                    val newValue = !latestGamepadDanmakuEnabled
                    danmakuManager.isEnabled = newValue
                    if (!newValue) danmakuManager.clear()
                    scope.launch {
                        SettingsManager.setDanmakuEnabled(context, newValue, danmakuScope)
                    }
                }
                com.android.purebilibili.core.input.gamepad.GamepadPlayerAction.ToggleFullscreen -> {
                    latestGamepadCloseOrExit()
                }
                com.android.purebilibili.core.input.gamepad.GamepadPlayerAction.ToggleControls -> {
                    controls(true)
                }
                is com.android.purebilibili.core.input.gamepad.GamepadPlayerAction.SpeedBoostChanged -> {
                    if (action.active) {
                        if (gamepadSavedSpeed == null) {
                            gamepadSavedSpeed = targetPlayer.playbackParameters.speed
                        }
                        targetPlayer.setPlaybackSpeed(action.speed)
                    } else {
                        gamepadSavedSpeed?.let { saved ->
                            targetPlayer.setPlaybackSpeed(saved)
                            gamepadSavedSpeed = null
                        }
                    }
                }
                com.android.purebilibili.core.input.gamepad.GamepadPlayerAction.TripleAction -> {
                    latestGamepadTripleAction()
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun rememberFullscreenRotationWait(expansion: MiniPlayerFullscreenExpansion?): Boolean {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val displayContext = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current.displayContext
    val hostActivity = remember(context) { context.findHostActivity() }
    val orientationPolicy = remember(displayContext) {
        displayContext.toPlayerWindowOrientationPolicy()
    }
    var landscapeWaitTimedOut by remember(expansion) { mutableStateOf(false) }
    val waitingForLandscape = shouldWaitForFullscreenLandscapeRotation(
        hasFullscreenExpansion = expansion != null,
        orientation = configuration.orientation,
        isInMultiWindowMode = hostActivity?.isInMultiWindowMode == true,
        usesInWindowFullscreen = orientationPolicy.usesInWindowFullscreen,
        isTabletopPosture = orientationPolicy.isTabletopPosture,
        smallestScreenWidthDp = configuration.smallestScreenWidthDp,
        waitTimedOut = landscapeWaitTimedOut,
    )
    LaunchedEffect(expansion, waitingForLandscape) {
        if (waitingForLandscape) {
            delay(FULLSCREEN_LANDSCAPE_WAIT_TIMEOUT_MS)
            landscapeWaitTimedOut = true
        }
    }
    return waitingForLandscape
}

@Composable
private fun rememberFullscreenClock(visible: Boolean): State<String> =
    produceState(initialValue = remember { formatCurrentClock() }, visible) {
        while (visible) {
            value = formatCurrentClock()
            val now = System.currentTimeMillis()
            delay((60_000L - now % 60_000L).coerceAtLeast(1_000L))
        }
    }
