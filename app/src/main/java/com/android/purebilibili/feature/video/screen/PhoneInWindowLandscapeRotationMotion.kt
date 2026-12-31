package com.android.purebilibili.feature.video.screen

import android.content.pm.ActivityInfo
import android.view.Surface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay

internal const val PHONE_LANDSCAPE_ROTATION_DURATION_MS = 260
internal const val PHONE_LANDSCAPE_AWAIT_SYSTEM_TIMEOUT_MS = 650L

internal enum class PhoneLandscapeRotationPhase {
    Idle,
    RotatingToLandscape,
    AwaitingSystemLandscape,
}

internal data class PhoneLandscapeRotationLayerFrame(
    val rotationZ: Float,
    val scale: Float,
    val translationXPx: Float,
    val translationYPx: Float,
    val pivotFractionY: Float,
    val backdropAlpha: Float,
    val chromeAlpha: Float,
) {
    companion object {
        val Identity = PhoneLandscapeRotationLayerFrame(
            rotationZ = 0f,
            scale = 1f,
            translationXPx = 0f,
            translationYPx = 0f,
            pivotFractionY = 0.5f,
            backdropAlpha = 0f,
            chromeAlpha = 1f,
        )
    }
}

/**
 * 手机端「同窗 90° GPU 连续旋转 + 落地 JUMPCUT 接管系统横屏」准入策略：
 * Android 12+ Shell Transitions 及主流 ROM 不保证 `ROTATION_ANIMATION_JUMPCUT` 零动画接管
 * （且 `window.attributes` 更新滞后于同步 `requestedOrientation`），同窗 90° 预旋转后再切系统方向
 * 会出现“先同窗转一次、再被系统旋转动画转第二次”的双重旋转。
 * 因此仅当显式确认平台支持无动画 JUMPCUT 接管（[jumpcutSystemRotationSupported]）时启用；
 * 默认走单次系统 `ROTATION_ANIMATION_SEAMLESS` + 同父容器无缝旋转。
 */
internal fun shouldUsePhoneInWindowLandscapeRotation(
    continuousFullscreenTransitionEnabled: Boolean,
    useTabletLayout: Boolean,
    isLandscape: Boolean,
    isFullscreenMode: Boolean,
    isPortraitFullscreen: Boolean,
    isInPipMode: Boolean,
    enterSinglePortrait: Boolean,
    reducedMotion: Boolean,
    surfaceTransformSupported: Boolean,
    inlineBounds: Rect?,
    rootSize: Size,
    jumpcutSystemRotationSupported: Boolean = false,
): Boolean = jumpcutSystemRotationSupported &&
    continuousFullscreenTransitionEnabled &&
    !useTabletLayout &&
    !isLandscape &&
    !isFullscreenMode &&
    !isPortraitFullscreen &&
    !isInPipMode &&
    !enterSinglePortrait &&
    !reducedMotion &&
    surfaceTransformSupported &&
    inlineBounds != null &&
    inlineBounds.width > 1f &&
    inlineBounds.height > 1f &&
    rootSize.width > 1f &&
    rootSize.height > 1f &&
    rootSize.height > rootSize.width

/**
 * 锁定精确的单一横屏落地方向（参考 Nagram/Telegram PhotoViewer）：
 * 避免请求 SENSOR_LANDSCAPE 时动画转 +90° 但系统按传感器落到反横屏造成 180° 倒翻。
 */
internal fun resolveExactPhoneLandscapeRotationOrientation(
    requestedOrientation: Int,
    currentDisplayRotation: Int?,
): Int = when (requestedOrientation) {
    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
    ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
    -> requestedOrientation
    else -> if (currentDisplayRotation == Surface.ROTATION_270) {
        ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
    } else {
        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    }
}

/**
 * 竖屏坐标系下的物理目标旋转角：
 * - LANDSCAPE（听筒向左、右侧长边变为横屏顶边）：画面顺时针 +90°；
 * - REVERSE_LANDSCAPE（听筒向右、左侧长边变为横屏顶边）：画面逆时针 -90°。
 */
internal fun resolvePhoneLandscapeRotationTargetDegrees(exactOrientation: Int): Float =
    if (exactOrientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE) -90f else 90f

/**
 * 计算竖屏内联播放器原地连续旋转 ±90° 并等比铺满整屏的纯 GPU 图层帧：
 * - 扣除顶部沉浸状态栏占位 [inlineTopInsetPx]，以真实视频中心为变换轴心（pivotFractionY）；
 * - 结合真实视频宽高比 [videoAspect] 计算等比缩放，确保 16:9、21:9、4:3 落地均与真横屏画面像素级重合。
 */
internal fun resolvePhoneLandscapeRotationFrame(
    inlineBounds: Rect?,
    windowSize: Size,
    progress: Float,
    targetDegrees: Float = 90f,
    reducedMotion: Boolean = false,
    inlineTopInsetPx: Float = 0f,
    videoAspect: Float = 0f,
): PhoneLandscapeRotationLayerFrame {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p <= 0.001f || inlineBounds == null ||
        inlineBounds.width <= 1f || inlineBounds.height <= 1f ||
        windowSize.width <= 1f || windowSize.height <= 1f
    ) {
        return PhoneLandscapeRotationLayerFrame.Identity
    }
    val safeInset = inlineTopInsetPx.coerceIn(0f, (inlineBounds.height - 1f).coerceAtLeast(0f))
    val contentBounds = Rect(
        left = inlineBounds.left,
        top = inlineBounds.top + safeInset,
        right = inlineBounds.right,
        bottom = inlineBounds.bottom,
    )
    val landW = windowSize.height
    val landH = windowSize.width
    val targetScale = if (videoAspect > 0.05f) {
        val inlineVideoW = minOf(contentBounds.width, contentBounds.height * videoAspect)
        val landscapeVideoW = minOf(landW, landH * videoAspect)
        if (inlineVideoW > 1f) {
            (landscapeVideoW / inlineVideoW).coerceIn(1f, 3f)
        } else {
            minOf(landW / contentBounds.width, landH / contentBounds.height).coerceIn(1f, 3f)
        }
    } else {
        minOf(landW / contentBounds.width, landH / contentBounds.height).coerceIn(1f, 3f)
    }
    val pivotFractionY = ((safeInset + contentBounds.height * 0.5f) / inlineBounds.height)
        .coerceIn(0.5f, 0.9f)
    val targetCenterX = windowSize.width / 2f
    val targetCenterY = windowSize.height / 2f
    return PhoneLandscapeRotationLayerFrame(
        rotationZ = targetDegrees * p,
        scale = 1f + (targetScale - 1f) * p,
        translationXPx = (targetCenterX - contentBounds.center.x) * p,
        translationYPx = (targetCenterY - contentBounds.center.y) * p,
        pivotFractionY = pivotFractionY,
        backdropAlpha = (p * 1.15f).coerceIn(0f, 1f),
        chromeAlpha = (1f - p * 1.6f).coerceIn(0f, 1f),
    )
}

@Stable
internal class PhoneInWindowLandscapeRotationState {
    val progress = Animatable(0f)
    var phase by mutableStateOf(PhoneLandscapeRotationPhase.Idle)
        private set
    var frozenInlineBounds by mutableStateOf<Rect?>(null)
        private set
    var frozenWindowSize by mutableStateOf(Size.Zero)
        private set
    var frozenInlineTopInsetPx by mutableStateOf(0f)
        private set
    var frozenVideoAspect by mutableStateOf(0f)
        private set
    var targetOrientation by mutableStateOf(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        private set
    var targetDegrees by mutableStateOf(90f)
        private set
    var pendingEvent by mutableStateOf<ContinuousPlayerTransitionEvent?>(null)
        private set
    var requestGeneration by mutableStateOf(0L)
        private set

    val isActive: Boolean
        get() = phase != PhoneLandscapeRotationPhase.Idle

    fun beginEnter(
        event: ContinuousPlayerTransitionEvent,
        inlineBounds: Rect,
        windowSize: Size,
        exactOrientation: Int,
        inlineTopInsetPx: Float,
        videoAspect: Float,
    ) {
        frozenInlineBounds = inlineBounds
        frozenWindowSize = windowSize
        frozenInlineTopInsetPx = inlineTopInsetPx.coerceAtLeast(0f)
        frozenVideoAspect = videoAspect.coerceAtLeast(0f)
        targetOrientation = exactOrientation
        targetDegrees = resolvePhoneLandscapeRotationTargetDegrees(exactOrientation)
        pendingEvent = event
        phase = PhoneLandscapeRotationPhase.RotatingToLandscape
        requestGeneration += 1L
    }

    fun markAwaitingSystemLandscape() {
        if (phase == PhoneLandscapeRotationPhase.RotatingToLandscape) {
            phase = PhoneLandscapeRotationPhase.AwaitingSystemLandscape
        }
    }

    fun settle() {
        phase = PhoneLandscapeRotationPhase.Idle
        pendingEvent = null
        frozenInlineBounds = null
        frozenWindowSize = Size.Zero
        frozenInlineTopInsetPx = 0f
        frozenVideoAspect = 0f
    }
}

@Composable
internal fun rememberPhoneInWindowLandscapeRotationState(
    isLandscape: Boolean,
    isFullscreenMode: Boolean,
    isPortraitFullscreen: Boolean,
    isInPipMode: Boolean,
    onCommitLandscapeOrientation: (ContinuousPlayerTransitionEvent, Int) -> Unit,
    onSettledRestoreSeamless: () -> Unit = {},
    onTimeoutAbort: () -> Unit = {},
): PhoneInWindowLandscapeRotationState {
    val state = remember { PhoneInWindowLandscapeRotationState() }
    val latestCommit = androidx.compose.runtime.rememberUpdatedState(onCommitLandscapeOrientation)
    val latestRestore = androidx.compose.runtime.rememberUpdatedState(onSettledRestoreSeamless)
    val latestTimeoutAbort = androidx.compose.runtime.rememberUpdatedState(onTimeoutAbort)

    LaunchedEffect(isLandscape, isFullscreenMode, isPortraitFullscreen, isInPipMode) {
        if (state.isActive && (isLandscape || isFullscreenMode || isPortraitFullscreen || isInPipMode)) {
            state.progress.snapTo(0f)
            state.settle()
            latestRestore.value()
        }
    }

    LaunchedEffect(state.requestGeneration) {
        if (state.requestGeneration == 0L || state.phase != PhoneLandscapeRotationPhase.RotatingToLandscape) {
            return@LaunchedEffect
        }
        val event = state.pendingEvent ?: run {
            state.settle()
            return@LaunchedEffect
        }
        val exactOrientation = state.targetOrientation
        state.progress.snapTo(0f)
        state.progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = PHONE_LANDSCAPE_ROTATION_DURATION_MS,
                easing = FastOutSlowInEasing,
            ),
        )
        if (state.phase != PhoneLandscapeRotationPhase.RotatingToLandscape) return@LaunchedEffect
        state.markAwaitingSystemLandscape()
        latestCommit.value(event, exactOrientation)
        // 安全超时兜底：若系统/分屏拒绝横屏旋转，避免画面永久停留在 90° 并同步复位状态机。
        delay(PHONE_LANDSCAPE_AWAIT_SYSTEM_TIMEOUT_MS)
        if (state.phase == PhoneLandscapeRotationPhase.AwaitingSystemLandscape) {
            state.progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
            )
            state.settle()
            latestRestore.value()
            latestTimeoutAbort.value()
        }
    }

    return state
}

internal fun Modifier.phoneLandscapeRotationLayer(
    state: PhoneInWindowLandscapeRotationState,
    reducedMotionProvider: () -> Boolean,
): Modifier = graphicsLayer {
    if (!state.isActive) return@graphicsLayer
    val frame = resolvePhoneLandscapeRotationFrame(
        inlineBounds = state.frozenInlineBounds,
        windowSize = state.frozenWindowSize,
        progress = state.progress.value,
        targetDegrees = state.targetDegrees,
        reducedMotion = reducedMotionProvider(),
        inlineTopInsetPx = state.frozenInlineTopInsetPx,
        videoAspect = state.frozenVideoAspect,
    )
    transformOrigin = TransformOrigin(0.5f, frame.pivotFractionY)
    rotationZ = frame.rotationZ
    scaleX = frame.scale
    scaleY = frame.scale
    translationX = frame.translationXPx
    translationY = frame.translationYPx
}
