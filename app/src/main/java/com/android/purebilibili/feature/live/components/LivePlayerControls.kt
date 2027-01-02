package com.android.purebilibili.feature.live.components
import com.android.purebilibili.feature.video.ui.overlay.BindTabletopDetailControls
import com.android.purebilibili.feature.video.ui.overlay.LocalTabletopDetailControls
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.android.purebilibili.core.ui.components.appActionClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import com.android.purebilibili.feature.video.ui.gesture.detectEdgeSafeVerticalDragGestures
import com.android.purebilibili.feature.video.ui.gesture.detectPlayerTapGestures
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import com.android.purebilibili.core.ui.components.AppWindowActionMenu
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppCommentIcon
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.core.ui.rememberAppPlayIcon
import com.android.purebilibili.core.ui.rememberAppRefreshIcon
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalNavigationBackHandler
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.feature.live.resolveLiveVisualSpec
import com.android.purebilibili.feature.live.LiveFollowChip
import com.android.purebilibili.feature.live.LiveStatusPalette
import com.android.purebilibili.feature.live.LivePlayerGesturePolicy
import com.android.purebilibili.feature.live.shouldShowDirectLiveQualityAction
import com.android.purebilibili.feature.live.shouldShowLandscapeSendDanmakuBar
import com.android.purebilibili.feature.live.shouldToggleLiveFullscreenForDrag
import com.android.purebilibili.feature.video.ui.gesture.GestureLevelKind
import com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayHost
import com.android.purebilibili.feature.video.ui.section.FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.INLINE_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.INLINE_PLAYER_TOP_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.VideoGestureMode
import com.android.purebilibili.feature.video.ui.section.resolveVideoPlayerGestureVerticalExclusions
import com.android.purebilibili.feature.video.ui.section.shouldIgnoreVideoPlayerDragStart
import com.android.purebilibili.feature.video.ui.section.shouldIgnoreVideoPlayerHorizontalEdgeDragStart
import android.app.Activity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SettingsInputComponent
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.purebilibili.feature.live.rememberLiveChromePalette
import com.android.purebilibili.feature.live.resolveLivePlayerControlVisualSpec
import com.android.purebilibili.feature.video.ui.overlay.PlayerGlassIconButtonSize
import com.android.purebilibili.feature.video.ui.overlay.PlayerControlGlassDock
import com.android.purebilibili.feature.video.ui.overlay.PlayerControlsBackdropHost
import com.android.purebilibili.feature.video.ui.overlay.LocalPlayerControlGlassEnabled
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.feature.video.ui.components.NativeDanmakuToggleButton
import com.android.purebilibili.feature.video.ui.components.PiliPlusDanmakuSettingsIcon
import com.android.purebilibili.feature.video.ui.components.PiliPlusDanmakuSendIcon
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

private val LivePlayerTopScrimBrush = Brush.verticalGradient(
    listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)
)
private val LivePlayerBottomScrimBrush = Brush.verticalGradient(
    listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))
)

@Composable
private fun LivePlayerIconButton(
    icon: ImageVector?,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    stateDescription: String? = null,
    /** 点击振动档位；null 关闭（如调用方已自行触发更强的状态反馈）。 */
    hapticType: HapticType? = HapticType.LIGHT,
    hapticScene: com.android.purebilibili.core.ui.AppHapticScene = com.android.purebilibili.core.ui.AppHapticScene.CONTROLS,
    modifier: Modifier = Modifier,
    glassShape: androidx.compose.ui.graphics.Shape = CircleShape,
    iconContent: (@Composable (Color) -> Unit)? = null,
) {
    require(label.isNotBlank()) { "Live player icon button label must not be blank" }

    val playerChromeProfile = rememberAppPlayerChromeProfile()
    val visualSpec = remember(playerChromeProfile.tabPresentation) {
        resolveLiveVisualSpec(playerChromeProfile.tabPresentation)
    }
    val glass = LocalPlayerControlGlassEnabled.current
    val touchTargetSize = visualSpec.playerButtonTouchTargetDp.dp
    val visualSize = visualSpec.playerButtonVisualSizeDp.dp
    val haptic = rememberHapticFeedback(hapticScene)

    LivePlayerGlassDock(
        enabled = glass,
        shape = glassShape,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .then(if (glass) Modifier.size(PlayerGlassIconButtonSize) else Modifier.size(touchTargetSize))
                .appElasticPress(enabled = enabled && !glass, visualSize = visualSize)
                .clickable(
                    enabled = enabled,
                    role = if (stateDescription == null) Role.Button else Role.Switch,
                    onClickLabel = label,
                    onClick = {
                        hapticType?.let(haptic)
                        onClick()
                    }
                )
                .semantics(mergeDescendants = true) {
                    contentDescription = label
                    if (stateDescription != null) {
                        this.selected = selected
                        this.stateDescription = stateDescription
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            AppSurface(
                shape = CircleShape,
                // 未开启仍是可用操作，保持图标对比度；状态由底衬与语义区分。
                color = if (enabled && stateDescription != null && selected) {
                    LiveStatusPalette.MediaContent.copy(alpha = 0.16f)
                } else Color.Transparent,
                modifier = Modifier
                    .size(visualSize)
                    .alpha(if (enabled) 1f else 0.38f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val tint = LiveStatusPalette.MediaContent
                    if (iconContent != null) iconContent(tint) else AppIcon(
                        imageVector = requireNotNull(icon), contentDescription = null,
                        tint = tint, modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/** 直播共用控制层：点击显隐、双击播放、亮度/音量、全屏、缩放、锁定与截图。 */

// 手势分区
private enum class LiveGestureZone {
    None,
    Brightness,
    Volume,
    FullscreenToggle
}

@Immutable
data class LivePlayerSubtitle(
    val host: String = "",
    val watched: String = "",
    val duration: String = "",
    val rank: String = "",
) {
    val hasContent: Boolean get() = host.isNotBlank() || watched.isNotBlank() ||
        duration.isNotBlank() || rank.isNotBlank()
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun LivePlayerControls(
    isPlaying: Boolean,
    isFullscreen: Boolean,
    showTopBar: Boolean = true,
    showBackButton: Boolean = isFullscreen,
    showFollowButton: Boolean = false,
    isFollowing: Boolean = false,
    onToggleFollow: () -> Unit = {},
    title: String,
    subtitleContent: @Composable () -> LivePlayerSubtitle = { LivePlayerSubtitle() },
    onPlayPause: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onBack: () -> Unit,
    onOpenRank: () -> Unit = {},
    onOpenMoreRooms: (() -> Unit)? = null,
    onShareRoom: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    // 新增：弹幕开关
    isDanmakuEnabled: Boolean = true,
    onToggleDanmaku: () -> Unit = {},
    onOpenDanmakuSettings: () -> Unit = {},
    danmakuSettingsSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
    danmakuSettingsVisible: Boolean = false,
    onOpenBlockSettings: () -> Unit = {},
    // [新增] 刷新
    onRefresh: () -> Unit = {},
    isAudioOnly: Boolean = false,
    switchingAudioOnly: Boolean = false,
    onToggleAudioOnly: () -> Unit = {},
    isBackgroundPlaybackEnabled: Boolean = true,
    onToggleBackgroundPlayback: () -> Unit = {},
    onOpenShutdownTimer: () -> Unit = {},
    onOpenPlayerInfo: () -> Unit = {},
    onOpenVolume: () -> Unit = {},
    onOpenPlaybackPreferences: () -> Unit = {},
    onOpenSend: () -> Unit = {},
    showInteractionToggle: Boolean = false,
    interactionWindowVisible: Boolean = false,
    interactionWindowSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
    onToggleInteractionWindow: () -> Unit = {},
    videoFitDesc: String = "",
    videoFitOptions: List<AppWindowAction> = emptyList(),
    currentQualityDesc: String = "",
    qualityOptions: List<AppWindowAction> = emptyList(),
    // [新增] 手动线路切换
    onSourceClick: () -> Unit = {},
    videoScale: () -> Float = { 1f },
    onScale: (Float) -> Unit = {},
    onPan: (androidx.compose.ui.geometry.Offset, androidx.compose.ui.unit.IntSize) -> Unit = { _, _ -> },
    onResetScale: () -> Unit = {},
    showPipButton: Boolean = false,
    canEnterPip: Boolean = true,
    onEnterPip: () -> Unit = {},
    applyTopSystemBarPadding: Boolean = true,
    applyBottomSystemBarPadding: Boolean = true,
    bottomControlsBottomPadding: Dp = AppSpacingTokens.None,
    // [新增] 全屏锁屏：锁定后隐藏控制栏并禁用全部手势，仅保留解锁按钮
    showLockButton: Boolean = false,
    externalLocked: Boolean? = null,
    onLockedChange: (Boolean) -> Unit = {},
    // [新增] 截图当前帧并保存到相册
    onCaptureScreenshot: () -> Unit = {},
    // [新增] 点赞连击
    gesturePolicy: LivePlayerGesturePolicy = LivePlayerGesturePolicy.Shared,
    fullscreenGestureReverse: Boolean = false,
    slideVolumeBrightnessEnabled: Boolean = true,
    captureDanmakuTap: (androidx.compose.ui.geometry.Offset) -> com.android.purebilibili.danmaku.engine.DanmakuClickCapture? = { null },
    onDanmakuInteractionEnabledChange: (Boolean) -> Unit = {},
    // 玻璃调用方显式开启，横竖屏共用材质；原生路径沿用既有尺寸和背景。
    glassEnabled: Boolean = false,
    onControlsVisibilityChange: (Boolean) -> Unit = {},
    onControlMenuChange: (Boolean) -> Unit = {},
    onBackdropRequiredChange: (Boolean) -> Unit = {},
    gestureGlassVisible: MutableState<Boolean>? = null,
    // 手势按请求意图判定方向，旋转尚未完成时重复上滑不会反向取消全屏。
    fullscreenRequested: Boolean = isFullscreen,
) {
    var controlsWindowOffset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val latestCaptureDanmakuTap by rememberUpdatedState(captureDanmakuTap)
    var isControlsVisible by remember { mutableStateOf(true) }
    var menuExpanded by remember { mutableStateOf(false) }
    DisposableEffect(menuExpanded, onControlMenuChange) {
        val open = menuExpanded
        if (open) onControlMenuChange(true)
        onDispose { if (open) onControlMenuChange(false) }
    }
    // 全屏锁屏状态（仅 showLockButton 场景生效）；解锁按钮与普通视频一致：锁定瞬间显示、2 秒自动隐藏，单击屏幕可再唤出。
    var isLocked by rememberSaveable { mutableStateOf(false) }
    var lockedUnlockButtonVisible by remember { mutableStateOf(false) }
    LaunchedEffect(externalLocked) {
        if (externalLocked != null && externalLocked != isLocked) {
            isLocked = externalLocked
            if (!externalLocked) {
                lockedUnlockButtonVisible = false
                isControlsVisible = true
            } else {
                lockedUnlockButtonVisible = true
            }
        }
    }
    LaunchedEffect(isLocked) {
        lockedUnlockButtonVisible = isLocked
    }
    fun unlockControls() {
        isLocked = false
        lockedUnlockButtonVisible = false
        isControlsVisible = true
    }
    LocalNavigationBackHandler(enabled = isFullscreen && isLocked, onBackCompleted = ::unlockControls)
    val latestInteractionEnabledChange by rememberUpdatedState(onDanmakuInteractionEnabledChange)
    val latestLockedChange by rememberUpdatedState(onLockedChange)
    DisposableEffect(isLocked) {
        latestInteractionEnabledChange(!isLocked)
        latestLockedChange(isLocked)
        onDispose {
            latestInteractionEnabledChange(false)
            latestLockedChange(false)
        }
    }
    val palette = rememberLiveChromePalette()
    val controlVisualSpec = remember { resolveLivePlayerControlVisualSpec() }

    val autoHide = com.android.purebilibili.feature.video.ui.overlay.rememberPlayerControlsAutoHide(3_000L)
    LiveControlsVisibilityEffects(
        autoHide, isControlsVisible, isPlaying, isLocked, menuExpanded, danmakuSettingsVisible,
        lockedUnlockButtonVisible, isFullscreen,
        onHideControls = { isControlsVisible = false },
        onHideUnlock = { lockedUnlockButtonVisible = false },
        onExitFullscreen = {
            isLocked = false
            isControlsVisible = true
        },
    )

    // 手势调节状态
    var isGestureVisible by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager }
    val backIcon = rememberAppBackIcon()
    val commentIcon = rememberAppCommentIcon()
    var gestureKind by remember { mutableStateOf(GestureLevelKind.Volume) }
    var gesturePercent by remember { mutableFloatStateOf(0f) }
    // 中部手势按当前全屏状态决定进入或退出。
    var gestureZone by remember { mutableStateOf(LiveGestureZone.None) }
    val latestPlayPause by rememberUpdatedState(onPlayPause)
    val latestToggleFullscreen by rememberUpdatedState(onToggleFullscreen)
    val latestFullscreen by rememberUpdatedState(fullscreenRequested)
    val latestFullscreenGestureReverse by rememberUpdatedState(fullscreenGestureReverse)
    val latestSlideVolumeBrightnessEnabled by rememberUpdatedState(slideVolumeBrightnessEnabled)
    val latestShowTopBar by rememberUpdatedState(showTopBar)
    val latestApplyTopSystemBarPadding by rememberUpdatedState(applyTopSystemBarPadding)
    val latestBottomControlsBottomPadding by rememberUpdatedState(bottomControlsBottomPadding)
    val latestOnScale by rememberUpdatedState(onScale)
    val latestOnPan by rememberUpdatedState(onPan)
    val latestScale by rememberUpdatedState(videoScale)
    val liveScope = rememberCoroutineScope()
    val liveVolumeCapHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val liveIsDarkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val liveInteractionSettings by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getPlayerInteractionSettings(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember { com.android.purebilibili.core.store.PlayerInteractionSettings() }
    )
    val latestLiveInteractionSettings by rememberUpdatedState(liveInteractionSettings)
    val latestLiveIsDarkTheme by rememberUpdatedState(liveIsDarkTheme)
    val liveVolumeCapSession = remember { com.android.purebilibili.feature.video.ui.section.VolumeGestureCapSession() }
    val liveGestureSensitivity by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getGestureSensitivity(context)
    }.collectAsStateWithLifecycle(initialValue = 1.0f)
    val liveSetSystemBrightnessEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getSetSystemBrightnessEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val latestGestureSensitivity by rememberUpdatedState(liveGestureSensitivity)
    val latestSetSystemBrightnessEnabled by rememberUpdatedState(liveSetSystemBrightnessEnabled)
    // 锁定/解锁、双击播放与手势切全屏的状态切换反馈；按钮点击由 LivePlayerIconButton 统一触发。
    val stateHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)

    // 锁定时控制栏强制隐藏；悬浮互动窗展开后不再强行锁死控制层，允许自动淡出与单击显隐。
    val effectiveControlsVisible = isControlsVisible && !isLocked
    val latestEffectiveControlsVisible by rememberUpdatedState(effectiveControlsVisible)
    // 将需求交给页面控制录制周期；锁屏仅在解锁按钮可见期间录制玻璃背景，按钮自动隐藏后停录省电。
    SideEffect {
        onControlsVisibilityChange(effectiveControlsVisible)
        onBackdropRequiredChange(
            effectiveControlsVisible ||
                (isLocked && lockedUnlockButtonVisible) ||
                isGestureVisible ||
                menuExpanded ||
                danmakuSettingsVisible
        )
    }

    val glass = glassEnabled && com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    PlayerControlsBackdropHost(
        enabled = glass,
        modifier = modifier
            .then(autoHide.focusModifier)
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .onGloballyPositioned { controlsWindowOffset = it.positionInWindow() }
            // 锁定时仅保留单击显隐解锁按钮，屏蔽双击/缩放/亮度音量等全部播放手势
            .then(
                if (isLocked) {
                    Modifier.pointerInput(Unit) {
                        detectPlayerTapGestures(
                            detectDoubleTap = false,
                            doubleTapSlopPx = android.view.ViewConfiguration.get(context).scaledDoubleTapSlop.toFloat(),
                            onTap = { lockedUnlockButtonVisible = !lockedUnlockButtonVisible },
                            onDoubleTap = {},
                        )
                    }
                } else {
                    Modifier
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial,
                                )
                                var observedMultiTouch = false
                                var multiTouchEnded = false
                                var blockedByThreeOrMorePointers = false
                                var transforming = false
                                var zoom = 1f
                                var pan = androidx.compose.ui.geometry.Offset.Zero
                                while (true) {
                                    val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    val count = event.changes.count { it.pressed }
                                    if (count >= 3 && !transforming) {
                                        blockedByThreeOrMorePointers = true
                                        observedMultiTouch = false
                                        continue
                                    }
                                    if (blockedByThreeOrMorePointers) {
                                        if (count == 0) break
                                        continue
                                    }
                                    if (count == 2 || observedMultiTouch) {
                                        event.changes.forEach { it.consume() }
                                    }
                                    if (count == 0) break
                                    if (count != 2) {
                                        multiTouchEnded = observedMultiTouch
                                        zoom = 1f
                                        pan = androidx.compose.ui.geometry.Offset.Zero
                                        continue
                                    }
                                    if (multiTouchEnded) continue
                                    if (!observedMultiTouch) {
                                        observedMultiTouch = true
                                        isGestureVisible = false
                                        gestureZone = LiveGestureZone.None
                                        continue
                                    }
                                    zoom *= event.calculateZoom()
                                    pan += event.calculatePan()
                                    if (!transforming) {
                                        val distance = kotlin.math.abs(zoom - 1f) * event.calculateCentroidSize(useCurrent = false)
                                        val canPan = latestScale() > 1f && pan.getDistance() > viewConfiguration.touchSlop
                                        if (distance <= viewConfiguration.touchSlop && !canPan) continue
                                        transforming = true
                                        isGestureVisible = false
                                        gestureZone = LiveGestureZone.None
                                    }
                                    if (zoom != 1f) latestOnScale(zoom)
                                    latestOnPan(pan, size)
                                    zoom = 1f
                                    pan = androidx.compose.ui.geometry.Offset.Zero
                                }
                            }
                        }
                        .pointerInput(gesturePolicy.doubleTapPlayback) {
                            detectPlayerTapGestures(
                                detectDoubleTap = gesturePolicy.doubleTapPlayback,
                                doubleTapSlopPx = android.view.ViewConfiguration.get(context).scaledDoubleTapSlop.toFloat(),
                                captureSingleTap = { latestCaptureDanmakuTap(it + controlsWindowOffset) },
                                onTap = { isControlsVisible = !isControlsVisible },
                                onDoubleTap = { if (gesturePolicy.doubleTapPlayback) {
                                    stateHaptic(HapticType.LIGHT)
                                    latestPlayPause()
                                } },
                            )
                        }
                        .pointerInput(gesturePolicy.centerDragFullscreen) {
                            // 使用 Float 累积变化量，解决"不跟手"问题
                            var volumeFraction = 0f
                            var lastAppliedVolumeStep = -1
                            var brightnessAccumulator = 0f
                            var lastAppliedBrightness = -1f
                            var centerDragAccumulator = 0f
                            var centerDragResolved = false

                            var maxVolume = 0

                            detectEdgeSafeVerticalDragGestures(
                                shouldIgnoreStart = { downOffset ->
                                    // 直播间横竖屏/全屏复用同一组合节点，每次手势必须读取当前实时尺寸。
                                    val containerHeight = size.height.toFloat()
                                    val containerWidth = size.width.toFloat()
                                    val controlsShown = latestEffectiveControlsVisible
                                    val exclusions = resolveVideoPlayerGestureVerticalExclusions(
                                        containerHeightPx = containerHeight,
                                        isFullscreen = latestFullscreen,
                                        controlsVisible = controlsShown,
                                        requestedBottomControlsExclusionPx = (if (controlsShown) 96.dp.toPx() else 0f) + latestBottomControlsBottomPadding.toPx(),
                                        inlineTopExclusionPx = (INLINE_PLAYER_TOP_GESTURE_EXCLUSION_DP.dp + if (!latestShowTopBar && latestApplyTopSystemBarPadding) 56.dp else 0.dp).toPx(),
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
                                        isFullscreen = latestFullscreen,
                                        edgeGestureExclusionPx = FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.dp.toPx(),
                                    )
                                },
                                onDragStart = { offset ->
                                    val containerWidth = size.width.toFloat()
                                    val allowLevelGestures = latestSlideVolumeBrightnessEnabled
                                    // 三分区：左 1/3 亮度、右 1/3 音量、中间 1/3 上下滑切换全屏
                                    gestureZone = when {
                                        offset.x < containerWidth / 3f && allowLevelGestures -> LiveGestureZone.Brightness
                                        offset.x > 2f * containerWidth / 3f && allowLevelGestures -> LiveGestureZone.Volume
                                        offset.x in (containerWidth / 3f)..(2f * containerWidth / 3f) &&
                                            gesturePolicy.centerDragFullscreen -> LiveGestureZone.FullscreenToggle
                                        else -> LiveGestureZone.None
                                    }
                                    centerDragAccumulator = 0f
                                    centerDragResolved = false
                                    when (gestureZone) {
                                        LiveGestureZone.Brightness -> {
                                            // 左侧：亮度
                                            val windowAttr = activity?.window?.attributes?.screenBrightness ?: -1f
                                            brightnessAccumulator = if (windowAttr >= 0) {
                                                windowAttr.coerceIn(0f, 1f)
                                            } else {
                                                com.android.purebilibili.core.util.SystemBrightnessController
                                                    .readSystemBrightnessFraction(context)
                                            }
                                            lastAppliedBrightness = brightnessAccumulator
                                            gestureKind = GestureLevelKind.Brightness
                                            gesturePercent = brightnessAccumulator
                                        }
                                        LiveGestureZone.Volume -> {
                                            // 右侧：音量
                                            val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                            maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                            volumeFraction = if (maxVolume > 0) {
                                                (currentVol.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
                                            } else {
                                                0f
                                            }
                                            lastAppliedVolumeStep = currentVol
                                            liveVolumeCapSession.onStart(volumeFraction)
                                            gestureKind = GestureLevelKind.Volume
                                            gesturePercent = volumeFraction
                                        }
                                        else -> {}
                                    }
                                    isGestureVisible = gestureZone == LiveGestureZone.Brightness ||
                                        gestureZone == LiveGestureZone.Volume
                                },
                                onDragEnd = {
                                    liveVolumeCapSession.onEnd(gestureZone == LiveGestureZone.Volume)
                                    if (gestureZone == LiveGestureZone.Brightness && latestSetSystemBrightnessEnabled) {
                                        val finalBrightness = brightnessAccumulator.coerceIn(0f, 1f)
                                        liveScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                            com.android.purebilibili.core.util.SystemBrightnessController
                                                .writeSystemBrightnessFraction(context, finalBrightness)
                                        }
                                    }
                                    isGestureVisible = false
                                    gestureZone = LiveGestureZone.None
                                },
                                onDragCancel = {
                                    liveVolumeCapSession.onCancel()
                                    isGestureVisible = false
                                    gestureZone = LiveGestureZone.None
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    val sensitivity = com.android.purebilibili.feature.video.ui.section
                                        .resolveVerticalLevelGestureHeightPx(
                                            containerHeightPx = size.height.toFloat(),
                                            minBaselinePx = 220.dp.toPx(),
                                        )

                                    when (gestureZone) {
                                        LiveGestureZone.Brightness -> {
                                            // 调节亮度（保持 0..1 连续丝滑并即时响应反向拖动）
                                            val targetBrightness = com.android.purebilibili.feature.video.ui.section
                                                .resolveIncrementalLevelGestureValue(
                                                    currentFraction = brightnessAccumulator,
                                                    dragDeltaY = dragAmount,
                                                    gestureHeightPx = sensitivity,
                                                    gestureSensitivity = latestGestureSensitivity,
                                                )
                                            brightnessAccumulator = targetBrightness
                                            if (com.android.purebilibili.feature.video.ui.section
                                                    .shouldApplyGestureBrightnessUpdate(targetBrightness, lastAppliedBrightness)
                                            ) {
                                                val lp = activity?.window?.attributes
                                                lp?.screenBrightness = targetBrightness
                                                activity?.window?.attributes = lp
                                                lastAppliedBrightness = targetBrightness
                                            }

                                            gestureKind = GestureLevelKind.Brightness
                                            gesturePercent = targetBrightness
                                        }
                                        LiveGestureZone.Volume -> {
                                            // 调节音量（连续滑动标尺，仅在离散步进变化时写入 AudioManager）
                                            if (maxVolume > 0) {
                                                val proposedFraction = com.android.purebilibili.feature.video.ui.section
                                                    .resolveIncrementalLevelGestureValue(
                                                        currentFraction = volumeFraction,
                                                        dragDeltaY = dragAmount,
                                                        gestureHeightPx = sensitivity,
                                                        gestureSensitivity = latestGestureSensitivity,
                                                    )
                                                val capFraction = com.android.purebilibili.feature.video.ui.section
                                                    .resolveEffectiveVolumeGestureCapFraction(
                                                        maxPercent = latestLiveInteractionSettings.volumeGestureMaxPercent,
                                                        darkCapEnabled = latestLiveInteractionSettings.volumeGestureDarkCapEnabled,
                                                        darkMaxPercent = latestLiveInteractionSettings.volumeGestureDarkMaxPercent,
                                                        isDarkTheme = latestLiveIsDarkTheme,
                                                    )
                                                val targetFraction = liveVolumeCapSession.applyDrag(
                                                    currentFraction = volumeFraction,
                                                    proposedFraction = proposedFraction,
                                                    capFraction = capFraction,
                                                    context = context,
                                                    scope = liveScope,
                                                    haptic = liveVolumeCapHaptic,
                                                    isStillInVolumeGesture = { gestureZone == LiveGestureZone.Volume },
                                                )
                                                volumeFraction = targetFraction

                                                val newVolInt = com.android.purebilibili.feature.video.ui.section
                                                    .resolveVolumeStreamStepFromContinuousFraction(
                                                        volumeFraction = targetFraction,
                                                        maxVolumeStep = maxVolume,
                                                    )
                                                if (newVolInt != lastAppliedVolumeStep) {
                                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVolInt, 0)
                                                    lastAppliedVolumeStep = newVolInt
                                                }

                                                gestureKind = GestureLevelKind.Volume
                                                gesturePercent = targetFraction
                                            }
                                        }
                                        LiveGestureZone.FullscreenToggle -> {
                                            centerDragAccumulator += dragAmount
                                            val threshold = com.android.purebilibili.feature.video.ui.section.SwipeToFullscreenDragThresholdDp.toPx()
                                            if (!centerDragResolved && kotlin.math.abs(centerDragAccumulator) > threshold) {
                                                centerDragResolved = true
                                                if (shouldToggleLiveFullscreenForDrag(
                                                        dragY = centerDragAccumulator,
                                                        threshold = threshold,
                                                        isFullscreen = latestFullscreen,
                                                        reverse = latestFullscreenGestureReverse,
                                                    )
                                                ) {
                                                    stateHaptic(HapticType.MEDIUM)
                                                    latestToggleFullscreen()
                                                }
                                            }
                                        }
                                        LiveGestureZone.None -> {}
                                    }
                                }
                            )
                        }
                }
            )
    ) {
        // 亮度、音量与普通视频共用同一反馈入口；全屏使用完整玻璃轨道，内嵌播放使用紧凑尺寸。
        GestureLevelOverlayHost(
            visible = isGestureVisible,
            compact = if (glass) !isFullscreen else true,
            mode = if (gestureKind == GestureLevelKind.Brightness) {
                VideoGestureMode.Brightness
            } else {
                VideoGestureMode.Volume
            },
            percentProvider = { gesturePercent },
            glassBackdrop = com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop.current
                .takeIf { glass },
            glassEnabled = glass,
            gestureGlassVisible = gestureGlassVisible,
            // 44dp 提示与顶部 34dp 玻璃按钮共用中心线（顶部间距 13dp）。
            glassTopInset = if (isFullscreen) 8.dp else 16.dp,
            glassApplyTopSystemInsets = applyTopSystemBarPadding,
            glassTopSystemInsets = WindowInsets.statusBars,
        )

        val menuSendDm = stringResource(R.string.w12_live_ctrl_send_dm)
        val menuPip = stringResource(R.string.w12_live_ctrl_pip)
        val menuRestoreVideoFirst = stringResource(R.string.w12_live_ctrl_restore_video_first)
        val menuAudioToggleLabel = stringResource(if (switchingAudioOnly) R.string.w12_live_ctrl_switching_ellipsis else if (isAudioOnly) R.string.w12_live_ctrl_restore_video else R.string.w12_live_ctrl_audio_only)
        val menuBgPlayLabel = stringResource(if (isBackgroundPlaybackEnabled) R.string.w12_live_ctrl_disable_bg_play else R.string.w12_live_ctrl_enable_bg_play)
        val menuSleepTimer = stringResource(R.string.w12_live_ctrl_sleep_timer)
        val menuShareRoom = stringResource(R.string.w12_live_ctrl_share_room)
        val menuSwitchSource = stringResource(R.string.w12_live_ctrl_switch_source)
        val menuPlayerInfo = stringResource(R.string.w12_live_ctrl_player_info)
        val menuPlayerVolume = stringResource(R.string.w12_live_ctrl_player_volume)
        val menuPlaybackPrefs = stringResource(R.string.w12_live_ctrl_playback_settings)
        val menuFollowLabel = stringResource(if (isFollowing) R.string.w14_following else R.string.w14_follow)
        val menuMoreRoomsLabel = stringResource(R.string.w12_live_more_rooms)
        val menuBlockLabel = stringResource(R.string.w12_live_ctrl_block)
        val menuDmSettingsLabel = stringResource(R.string.w12_live_ctrl_dm_settings)
        val menuAspectFmt = stringResource(R.string.w12_live_ctrl_aspect_fmt, videoFitDesc)

        // 横竖屏共用精简顶栏；低频工具收进设置菜单，给直播间标题与主播信息留足展示空间。
        AnimatedVisibility(
            visible = showTopBar && effectiveControlsVisible,
            enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            BoxWithConstraints {
                val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                val subtitle = if (isFullscreen) subtitleContent() else LivePlayerSubtitle()
                val compactTop = maxWidth < (600 * fontScale.coerceAtLeast(1f)).dp
                val showInlineFollow = isFullscreen && showFollowButton && maxWidth >= (460 * fontScale.coerceAtLeast(1f)).dp
                val showInlineSendInTop = false
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (!glass) Modifier.background(LivePlayerTopScrimBrush) else Modifier)
                        .then(if (applyTopSystemBarPadding) Modifier.statusBarsPadding() else Modifier)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (glass) 6.dp else 4.dp),
                ) {
                    if (showBackButton) LivePlayerIconButton(backIcon, stringResource(R.string.w12_back), false, true, onBack, glassShape = CircleShape)
                    Column(
                        Modifier.weight(1f).padding(end = 6.dp).then(
                            if (isFullscreen && subtitle.hasContent) Modifier.appActionClickable(onClick = onOpenRank).heightIn(min = 48.dp)
                            else Modifier
                        ),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppText(
                                title,
                                modifier = Modifier.weight(1f, fill = false),
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isFullscreen && subtitle.rank.isNotBlank()) {
                                AppText(
                                    subtitle.rank,
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        if (isFullscreen && subtitle.hasContent) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (subtitle.host.isNotBlank()) {
                                    AppText(
                                        subtitle.host,
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                if (subtitle.watched.isNotBlank()) {
                                    com.android.purebilibili.core.ui.components.AppAnimatedCounterText(
                                        text = subtitle.watched,
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodySmall,
                                        identity = subtitle.host.ifBlank { "live_watched" },
                                        tabularFigures = true,
                                    )
                                }
                                if (subtitle.duration.isNotBlank()) {
                                    AppText(
                                        subtitle.duration,
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (showInlineFollow) {
                        LiveFollowChip(
                            isFollowing = isFollowing,
                            onClick = onToggleFollow,
                            compact = glass,
                        )
                    }
                    if (isFullscreen && !compactTop) {
                        LivePlayerStatus(Modifier.padding(horizontal = 4.dp))
                    }
                    if (showInteractionToggle) LivePlayerIconButton(
                        Icons.Outlined.ChatBubbleOutline, stringResource(R.string.w12_live_ctrl_interact_win), interactionWindowVisible, true,
                        onToggleInteractionWindow, stateDescription = stringResource(if (interactionWindowVisible) R.string.w12_live_state_open else R.string.w12_live_state_closed),
                        modifier = if (glass && interactionWindowSource != null) {
                            Modifier.appGlassMenuSource(interactionWindowSource, onToggleInteractionWindow)
                        } else Modifier,
                    )
                    if (!compactTop && showPipButton) LivePlayerIconButton(
                        Icons.Outlined.PictureInPictureAlt, stringResource(R.string.w12_live_ctrl_pip), false, canEnterPip, onEnterPip,
                        stateDescription = if (isAudioOnly) stringResource(R.string.w12_live_ctrl_restore_video_first) else null,
                        glassShape = CircleShape,
                    )
                    LivePlayerActionMenu(
                        compact = true,
                        glassShape = CircleShape,
                        onExpandedChange = { menuExpanded = it },
                        anchorModifier = if (glass) Modifier.size(PlayerGlassIconButtonSize) else Modifier.size(48.dp),
                        groups = listOf(buildList {
                            if (isFullscreen && showFollowButton && !showInlineFollow) {
                                add(AppWindowAction(menuFollowLabel, selected = isFollowing, onClick = onToggleFollow))
                            }
                            if (isFullscreen && showInlineSendInTop) {
                                add(AppWindowAction(menuSendDm, onClick = onOpenSend))
                            }
                            if (compactTop && showPipButton) add(AppWindowAction(
                                label = menuPip,
                                onClick = onEnterPip,
                                enabled = canEnterPip,
                                summary = if (isAudioOnly) menuRestoreVideoFirst else null,
                            ))
                            add(AppWindowAction(
                                label = menuAudioToggleLabel,
                                selected = isAudioOnly,
                                onClick = onToggleAudioOnly,
                                enabled = !switchingAudioOnly,
                            ))
                            add(AppWindowAction(
                                label = menuBgPlayLabel,
                                selected = isBackgroundPlaybackEnabled,
                                onClick = onToggleBackgroundPlayback,
                            ))
                            add(AppWindowAction(menuSleepTimer, onClick = onOpenShutdownTimer))
                            if (onShareRoom != null) {
                                add(AppWindowAction(menuShareRoom, onClick = onShareRoom))
                            }
                            if (isFullscreen && onOpenMoreRooms != null) {
                                add(AppWindowAction(menuMoreRoomsLabel, onClick = onOpenMoreRooms))
                            }
                            if (isFullscreen) {
                                add(AppWindowAction(menuBlockLabel, onClick = onOpenBlockSettings))
                            }
                            add(AppWindowAction(menuSwitchSource, onClick = onSourceClick))
                            add(AppWindowAction(menuPlayerInfo, onClick = onOpenPlayerInfo))
                            add(AppWindowAction(menuPlayerVolume, onClick = onOpenVolume))
                            add(AppWindowAction(menuPlaybackPrefs, onClick = onOpenPlaybackPreferences))
                        }),
                    ) { AppIcon(Icons.Outlined.Settings, stringResource(R.string.w12_live_ctrl_playback_settings), tint = Color.White, modifier = Modifier.size(18.dp)) }
                }
            }
        }
        val dock = LocalTabletopDetailControls.current?.takeIf { !isFullscreen && !isLocked }
        val bottomControls: @Composable () -> Unit = {
            LiveBottomControls(
                isPlaying = isPlaying,
                isFullscreen = isFullscreen,
                showTopBar = showTopBar,
                applyBottomSystemBarPadding = dock == null && applyBottomSystemBarPadding,
                onPlayPause = onPlayPause,
                onRefresh = onRefresh,
                onToggleFullscreen = onToggleFullscreen,
                onOpenSend = onOpenSend,
                isDanmakuEnabled = isDanmakuEnabled,
                onToggleDanmaku = onToggleDanmaku,
                onOpenDanmakuSettings = onOpenDanmakuSettings,
                danmakuSettingsSource = danmakuSettingsSource,
                onOpenBlockSettings = onOpenBlockSettings,
                videoFitDesc = videoFitDesc,
                videoFitOptions = videoFitOptions,
                currentQualityDesc = currentQualityDesc,
                qualityOptions = qualityOptions,
                onMenuExpandedChange = { menuExpanded = it },
                overflowSettingsMenu = if (!showTopBar) ({
                    LivePlayerActionMenu(
                        compact = true,
                        glassShape = CircleShape,
                        onExpandedChange = { menuExpanded = it },
                        anchorModifier = if (glass) Modifier.size(PlayerGlassIconButtonSize) else Modifier.size(48.dp),
                        groups = listOf(buildList {
                            add(AppWindowAction(menuAspectFmt, children = videoFitOptions))
                            add(AppWindowAction(menuDmSettingsLabel, onClick = onOpenDanmakuSettings))
                            add(AppWindowAction(menuBlockLabel, onClick = onOpenBlockSettings))
                            if (showPipButton) add(AppWindowAction(
                                label = menuPip,
                                onClick = onEnterPip,
                                enabled = canEnterPip,
                                summary = if (isAudioOnly) menuRestoreVideoFirst else null,
                            ))
                            add(AppWindowAction(
                                label = menuAudioToggleLabel,
                                selected = isAudioOnly,
                                onClick = onToggleAudioOnly,
                                enabled = !switchingAudioOnly,
                            ))
                            add(AppWindowAction(
                                label = menuBgPlayLabel,
                                selected = isBackgroundPlaybackEnabled,
                                onClick = onToggleBackgroundPlayback,
                            ))
                            add(AppWindowAction(menuSleepTimer, onClick = onOpenShutdownTimer))
                            add(AppWindowAction(menuSwitchSource, onClick = onSourceClick))
                            add(AppWindowAction(menuPlayerInfo, onClick = onOpenPlayerInfo))
                            add(AppWindowAction(menuPlayerVolume, onClick = onOpenVolume))
                            add(AppWindowAction(menuPlaybackPrefs, onClick = onOpenPlaybackPreferences))
                        }),
                    ) { AppIcon(Icons.Outlined.Settings, stringResource(R.string.w12_live_ctrl_playback_settings), tint = Color.White, modifier = Modifier.size(18.dp)) }
                }) else null,
            )
        }
        if (dock != null) {
            BindTabletopDetailControls(dock, bottomControls)
        } else {
            AnimatedVisibility(
                visible = effectiveControlsVisible,
                enter = fadeIn(), exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomControlsBottomPadding),
            ) { bottomControls() }
        }
        if (effectiveControlsVisible && showLockButton) {
            LivePlayerIconButton(Icons.Outlined.LockOpen, stringResource(R.string.w12_live_ctrl_lock), false, true, { isLocked = true }, hapticType = HapticType.MEDIUM, hapticScene = com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES, glassShape = CircleShape, modifier = Modifier.align(Alignment.CenterStart).padding(start = AppSpacingTokens.Small))
            LivePlayerIconButton(Icons.Outlined.PhotoCamera, stringResource(R.string.w12_live_ctrl_screenshot), false, true, onCaptureScreenshot, glassShape = CircleShape, modifier = Modifier.align(Alignment.CenterEnd).padding(end = AppSpacingTokens.Small))
        }
        val zoomed by remember(videoScale) { androidx.compose.runtime.derivedStateOf { videoScale() != 1f } }
        if (effectiveControlsVisible && zoomed) {
            LivePlayerGlassDock(
                enabled = glass,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 56.dp),
            ) {
                AppSurface(
                    onClick = { stateHaptic(HapticType.LIGHT); onResetScale() },
                    shape = AppShapes.container(ContainerLevel.Pill),
                    color = if (glass) Color.Transparent else palette.scrim.copy(alpha = 0.6f),
                ) {
                    AppText(stringResource(R.string.w12_live_ctrl_reset_zoom), color = LiveStatusPalette.MediaContent, modifier = Modifier.padding(AppSpacingTokens.Small))
                }
            }
        }
        // 4. 锁定状态解锁按钮（垂直居左，2 秒自动隐藏，单击屏幕可唤出）
        AnimatedVisibility(
            visible = isLocked && lockedUnlockButtonVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = AppSpacingTokens.Large),
        ) {
            LivePlayerIconButton(
                icon = Icons.Outlined.Lock,
                label = stringResource(R.string.w12_live_ctrl_unlock),
                glassShape = CircleShape,
                selected = true,
                enabled = true,
                hapticType = HapticType.MEDIUM,
                onClick = ::unlockControls,
                hapticScene = com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES,
                stateDescription = stringResource(R.string.w12_live_ctrl_locked_hint),
            )
        }
    }
}

@Composable
private fun LiveBottomControls(
    isPlaying: Boolean,
    isFullscreen: Boolean,
    showTopBar: Boolean,
    applyBottomSystemBarPadding: Boolean,
    onPlayPause: () -> Unit,
    onRefresh: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenSend: () -> Unit,
    isDanmakuEnabled: Boolean,
    onToggleDanmaku: () -> Unit,
    onOpenDanmakuSettings: () -> Unit,
    danmakuSettingsSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource?,
    onOpenBlockSettings: () -> Unit,
    videoFitDesc: String,
    videoFitOptions: List<AppWindowAction>,
    currentQualityDesc: String,
    qualityOptions: List<AppWindowAction>,
    onMenuExpandedChange: (Boolean) -> Unit,
    overflowSettingsMenu: (@Composable () -> Unit)? = null,
) {
    val glass = LocalPlayerControlGlassEnabled.current
    val playIcon = rememberAppPlayIcon()
    val refreshIcon = rememberAppRefreshIcon()
    BoxWithConstraints {
        val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
        val compact = maxWidth < (520 * fontScale.coerceAtLeast(1f)).dp
        val twoRows = isFullscreen && compact
        val showDirectQuality = qualityOptions.isNotEmpty() &&
            shouldShowDirectLiveQualityAction(maxWidth.value, fontScale, isFullscreen)
        val showSendBar = shouldShowLandscapeSendDanmakuBar(maxWidth.value, fontScale, isFullscreen)
        val collapseDmSettings = !twoRows && maxWidth < (410 * fontScale.coerceAtLeast(1f)).dp
        val collapseRefresh = !twoRows && maxWidth < (320 * fontScale.coerceAtLeast(1f)).dp
        val buttonSpacing = if (glass) 6.dp else 0.dp
        val bottomBarModifier = Modifier
            .fillMaxWidth()
            .then(if (!glass && showTopBar) Modifier.background(LivePlayerBottomScrimBrush) else Modifier)
            .then(if (applyBottomSystemBarPadding) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = 14.dp, vertical = if (isFullscreen) 12.dp else 8.dp)
        val playbackButtons: @Composable () -> Unit = {
            LivePlayerIconButton(if (isPlaying) Icons.Outlined.Pause else playIcon, stringResource(if (isPlaying) R.string.w12_live_ctrl_pause else R.string.w12_live_ctrl_play), false, true, onPlayPause)
            if (!collapseRefresh) LivePlayerIconButton(refreshIcon, stringResource(R.string.w12_refresh), false, true, onRefresh)
        }
        val danmakuButtons: @Composable () -> Unit = {
            LivePlayerDanmakuControls(
                enabled = isDanmakuEnabled,
                showSettings = isFullscreen || !collapseDmSettings,
                onToggle = onToggleDanmaku,
                onOpenSettings = onOpenDanmakuSettings,
                source = danmakuSettingsSource,
            )
        }
        val fullscreenButton: @Composable () -> Unit = {
            LivePlayerIconButton(
                if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                stringResource(if (isFullscreen) R.string.w12_live_ctrl_exit_fullscreen else R.string.w12_live_ctrl_fullscreen),
                false, true, onToggleFullscreen,
            )
        }
        val qualityMenu: @Composable () -> Unit = {
            if (qualityOptions.isNotEmpty()) {
                val anchorSize = Modifier.height(if (glass) 34.dp else 48.dp).widthIn(min = 48.dp, max = 88.dp)
                val qualityCd = stringResource(R.string.w12_live_ctrl_quality)
                LivePlayerActionMenu(
                    compact = true,
                    onExpandedChange = onMenuExpandedChange,
                    anchorModifier = anchorSize.semantics { contentDescription = qualityCd },
                    groups = listOf(qualityOptions),
                ) {
                    AppText(
                        currentQualityDesc,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp),
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        val aspectMenu: @Composable () -> Unit = {
            val anchorSize = Modifier.height(if (glass) 34.dp else 48.dp).widthIn(min = 50.dp, max = 90.dp)
            val aspectRatioCd = stringResource(R.string.w12_live_ctrl_aspect_ratio)
            LivePlayerActionMenu(
                compact = true,
                onExpandedChange = onMenuExpandedChange,
                anchorModifier = anchorSize.semantics { contentDescription = aspectRatioCd },
                groups = listOf(videoFitOptions),
            ) {
                AppText(
                    videoFitDesc,
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp),
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (twoRows) {
            // 窄全屏换行，玻璃和原生控件各自使用已有的触控尺寸。
            Column(bottomBarModifier, verticalArrangement = Arrangement.spacedBy(buttonSpacing)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(buttonSpacing),
                ) {
                    playbackButtons()
                    danmakuButtons()
                    LivePlayerIconButton(
                        null, stringResource(R.string.w12_live_ctrl_send_dm), false, true, onOpenSend,
                        iconContent = { tint -> PiliPlusDanmakuSendIcon(tint = tint, size = 22.dp) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(buttonSpacing, Alignment.End),
                ) {
                    aspectMenu()
                    qualityMenu()
                    fullscreenButton()
                }
            }
        } else if (!showTopBar) {
            // 竖屏直播非全屏底栏：仅保留高频播控、直出清晰度、完整设置与全屏入口，不与聊天重叠。
            Row(
                modifier = bottomBarModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(buttonSpacing),
            ) {
                playbackButtons()
                Spacer(Modifier.weight(1f))
                if (showDirectQuality) qualityMenu()
                overflowSettingsMenu?.invoke()
                fullscreenButton()
            }
        } else {
            Row(
                modifier = bottomBarModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(buttonSpacing),
            ) {
                playbackButtons()
                if (showSendBar) {
                    danmakuButtons()
                    LiveLandscapeSendDanmakuPill(
                        glass = glass,
                        onClick = onOpenSend,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                    )
                    aspectMenu()
                    qualityMenu()
                } else {
                    Spacer(Modifier.weight(1f))
                    danmakuButtons()
                    if (!compact) {
                        aspectMenu()
                        qualityMenu()
                    } else {
                        if (showDirectQuality) qualityMenu()
                        val actRefresh = stringResource(R.string.w12_refresh)
                        val actBlock = stringResource(R.string.w12_live_ctrl_block)
                        val actDmSettings = stringResource(R.string.w12_live_ctrl_dm_settings)
                        val actAspect = stringResource(R.string.w12_live_ctrl_aspect_fmt, videoFitDesc)
                        val actQuality = stringResource(R.string.w12_live_ctrl_quality_fmt, currentQualityDesc)
                        LivePlayerActionMenu(
                            sourceOverride = danmakuSettingsSource.takeIf { collapseDmSettings },
                            compact = true,
                            onExpandedChange = onMenuExpandedChange,
                            anchorModifier = if (glass) Modifier.size(PlayerGlassIconButtonSize) else Modifier.size(48.dp),
                            groups = listOf(buildList {
                                if (collapseRefresh) add(AppWindowAction(actRefresh, onClick = onRefresh))
                                if (collapseDmSettings) add(AppWindowAction(actDmSettings, onClick = onOpenDanmakuSettings))
                                add(AppWindowAction(actBlock, onClick = onOpenBlockSettings))
                                add(AppWindowAction(actAspect, children = videoFitOptions))
                                if (!showDirectQuality && qualityOptions.isNotEmpty()) {
                                    add(AppWindowAction(actQuality, children = qualityOptions))
                                }
                            }),
                        ) { AppIcon(Icons.Outlined.Tune, stringResource(R.string.w12_live_ctrl_player_tools), tint = Color.White, modifier = Modifier.size(18.dp)) }
                    }
                }
                fullscreenButton()
            }
        }
    }
}

@Composable
private fun LiveLandscapeSendDanmakuPill(
    glass: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.w12_live_send_danmaku_hint)
    val pillShape = RoundedCornerShape(percent = 50)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        LivePlayerGlassDock(
            enabled = glass,
            shape = pillShape,
            modifier = Modifier.fillMaxWidth().widthIn(max = 260.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (glass) PlayerGlassIconButtonSize else 48.dp)
                    .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                    .padding(vertical = if (glass) 0.dp else 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (glass) Modifier
                            else Modifier.background(Color.White.copy(alpha = 0.16f), pillShape)
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PiliPlusDanmakuSendIcon(tint = Color.White.copy(alpha = 0.85f), size = 16.dp)
                    AppText(
                        text = label,
                        color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** 菜单沿用真实触发源，横竖屏玻璃材质与普通视频控件共用背景。 */
@Composable
private fun LivePlayerActionMenu(
    compact: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    anchorModifier: Modifier,
    groups: List<List<AppWindowAction>>,
    modifier: Modifier = Modifier,
    glassShape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(percent = 50),
    sourceOverride: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
    content: @Composable () -> Unit,
) {
    val glass = LocalPlayerControlGlassEnabled.current
    val source = sourceOverride ?: com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource()
    LivePlayerGlassDock(
        enabled = glass,
        // 外层材质与内容共用捕获层，菜单打开后不在原位留下玻璃空壳。
        modifier = modifier.then(if (glass) Modifier.appGlassMenuSource(source) else Modifier),
        shape = glassShape,
    ) {
        AppWindowActionMenu(
            source = source.takeIf { glass },
            sourceCapturedByParent = glass,
            compact = compact,
            onExpandedChange = onExpandedChange,
            anchorModifier = anchorModifier,
            groups = groups,
            content = content,
        )
    }
}

/** 材质关闭时不提供玻璃专用的图标装饰与交互局部值。 */
@Composable
private fun LivePlayerGlassDock(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    content: @Composable BoxScope.() -> Unit,
) {
    if (enabled) {
        PlayerControlGlassDock(enabled = true, modifier = modifier, shape = shape, content = content)
    } else {
        Box(modifier = modifier, content = content)
    }
}

/** 横竖屏共用普通视频的弹幕字形；玻璃开关与设置分别使用圆形材质。 */
@Composable
private fun LivePlayerDanmakuControls(
    enabled: Boolean,
    showSettings: Boolean,
    onToggle: () -> Unit,
    onOpenSettings: () -> Unit,
    source: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
    modifier: Modifier = Modifier,
) {
    val glass = LocalPlayerControlGlassEnabled.current
    val playerChromeProfile = rememberAppPlayerChromeProfile()
    val nativeSize = remember(playerChromeProfile.tabPresentation) {
        resolveLiveVisualSpec(playerChromeProfile.tabPresentation).playerButtonTouchTargetDp.dp
    }
    val buttonModifier = if (glass) Modifier.size(PlayerGlassIconButtonSize) else Modifier.size(nativeSize)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (glass) 4.dp else 0.dp),
    ) {
        LivePlayerGlassDock(enabled = glass, shape = CircleShape) {
            NativeDanmakuToggleButton(
                enabled = enabled,
                onToggle = onToggle,
                activeTint = AppContentColors.selectionAccent(glass),
                inactiveTint = Color.White.copy(alpha = 0.74f),
                modifier = buttonModifier,
                iconSize = 22.dp,
            )
        }
        if (showSettings) {
            LivePlayerGlassDock(
                enabled = glass,
                shape = CircleShape,
                modifier = source?.let { Modifier.appGlassMenuSource(it, onOpenSettings) } ?: Modifier,
            ) {
                AppIconButton(onClick = onOpenSettings, modifier = buttonModifier) {
                    PiliPlusDanmakuSettingsIcon(tint = Color.White.copy(alpha = 0.9f), size = 22.dp)
                }
            }
        }
    }
}

@Composable
private fun LiveControlsVisibilityEffects(
    autoHide: com.android.purebilibili.feature.video.ui.overlay.PlayerControlsAutoHidePolicy,
    isControlsVisible: Boolean,
    isPlaying: Boolean,
    isLocked: Boolean,
    menuExpanded: Boolean,
    danmakuSettingsVisible: Boolean,
    lockedUnlockButtonVisible: Boolean,
    isFullscreen: Boolean,
    onHideControls: () -> Unit,
    onHideUnlock: () -> Unit,
    onExitFullscreen: () -> Unit,
) {
    // 自动隐藏控制器（锁定时由解锁按钮独立计时，读屏探索期间不自动隐藏）
    LaunchedEffect(isControlsVisible, isPlaying, isLocked, menuExpanded, danmakuSettingsVisible, autoHide.timeoutMillis) {
        val timeout = autoHide.timeoutMillis ?: return@LaunchedEffect
        if (isControlsVisible && !isLocked && isPlaying && !menuExpanded && !danmakuSettingsVisible) {
            kotlinx.coroutines.delay(timeout)
            if (autoHide.canHide()) onHideControls()
        }
    }
    LaunchedEffect(isLocked, lockedUnlockButtonVisible, autoHide.timeoutMillis) {
        if (!isLocked || !lockedUnlockButtonVisible) return@LaunchedEffect
        if (autoHide.timeoutMillis == null) return@LaunchedEffect
        kotlinx.coroutines.delay(2_000L)
        if (autoHide.canHide()) onHideUnlock()
    }

    // 退出全屏时自动解锁，避免非全屏卡在锁定状态
    LaunchedEffect(isFullscreen) {
        if (!isFullscreen) {
            onExitFullscreen()
        }
    }
}
