package com.android.purebilibili.feature.video.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private const val IN_WINDOW_FULLSCREEN_CORNER_DP = 12f

internal val LocalLargeScreenInWindowFullscreenMotion =
    compositionLocalOf<LargeScreenInWindowFullscreenMotionState?> { null }

internal enum class LargeScreenFullscreenMorphDirection {
    None,
    Entering,
    Exiting,
}

internal enum class LargeScreenFullscreenLayerPhase {
    Identity,
    Start,
    Animated,
}

internal data class LargeScreenFullscreenLayerFrame(
    val translationXPx: Float,
    val translationYPx: Float,
    val scaleX: Float,
    val scaleY: Float,
    val cornerRadiusDp: Float,
    val clip: Boolean,
) {
    companion object {
        val Identity = LargeScreenFullscreenLayerFrame(
            translationXPx = 0f,
            translationYPx = 0f,
            scaleX = 1f,
            scaleY = 1f,
            cornerRadiusDp = 0f,
            clip = false,
        )
    }
}

/**
 * 计算大屏窗口内全屏进场（内联槽位 → 全窗）的纯图层几何帧。
 * 两轴按实际矩形宽高分别缩放，且不逐帧重测播放器或控制栏。
 */
internal fun resolveLargeScreenFullscreenEnterFrame(
    inlineBounds: Rect?,
    windowSize: Size,
    progress: Float,
    reducedMotion: Boolean,
): LargeScreenFullscreenLayerFrame {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p >= 0.999f || inlineBounds == null ||
        inlineBounds.width <= 1f || inlineBounds.height <= 1f ||
        windowSize.width <= 1f || windowSize.height <= 1f
    ) {
        return LargeScreenFullscreenLayerFrame.Identity
    }
    val startScaleX = inlineBounds.width / windowSize.width
    val startScaleY = inlineBounds.height / windowSize.height
    val targetCenterX = windowSize.width / 2f
    val targetCenterY = windowSize.height / 2f
    val currentCenterX = inlineBounds.center.x + (targetCenterX - inlineBounds.center.x) * p
    val currentCenterY = inlineBounds.center.y + (targetCenterY - inlineBounds.center.y) * p
    val cornerDp = IN_WINDOW_FULLSCREEN_CORNER_DP * (1f - p)
    return LargeScreenFullscreenLayerFrame(
        translationXPx = currentCenterX - targetCenterX,
        translationYPx = currentCenterY - targetCenterY,
        scaleX = startScaleX + (1f - startScaleX) * p,
        scaleY = startScaleY + (1f - startScaleY) * p,
        cornerRadiusDp = cornerDp,
        clip = cornerDp > 0.1f,
    )
}

/**
 * 计算大屏窗口内全屏退场（全窗 → 内联槽位）的纯图层几何帧。
 * 播放器以内联槽位中心为原点，从全窗矩形缩回目标槽位。
 */
internal fun resolveLargeScreenFullscreenExitFrame(
    inlineBounds: Rect?,
    windowSize: Size,
    progress: Float,
    reducedMotion: Boolean,
): LargeScreenFullscreenLayerFrame {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p >= 0.999f || inlineBounds == null ||
        inlineBounds.width <= 1f || inlineBounds.height <= 1f ||
        windowSize.width <= 1f || windowSize.height <= 1f
    ) {
        return LargeScreenFullscreenLayerFrame.Identity
    }
    val startScaleX = windowSize.width / inlineBounds.width
    val startScaleY = windowSize.height / inlineBounds.height
    val startCenterX = windowSize.width / 2f
    val startCenterY = windowSize.height / 2f
    val currentCenterX = startCenterX + (inlineBounds.center.x - startCenterX) * p
    val currentCenterY = startCenterY + (inlineBounds.center.y - startCenterY) * p
    return LargeScreenFullscreenLayerFrame(
        translationXPx = currentCenterX - inlineBounds.center.x,
        translationYPx = currentCenterY - inlineBounds.center.y,
        scaleX = startScaleX + (1f - startScaleX) * p,
        scaleY = startScaleY + (1f - startScaleY) * p,
        cornerRadiusDp = 0f,
        clip = false,
    )
}

/** 退出窗口内全屏时，侧栏与简介在后半段淡入，避免播放器缩回中途被侧栏抢戏。 */
internal fun resolveLargeScreenFullscreenExitChromeAlpha(
    direction: LargeScreenFullscreenMorphDirection,
    progress: Float,
    reducedMotion: Boolean,
): Float {
    if (reducedMotion || direction != LargeScreenFullscreenMorphDirection.Exiting) return 1f
    val p = progress.coerceIn(0f, 1f)
    return ((p - 0.2f) / 0.8f).coerceIn(0f, 1f)
}

internal fun shouldEnableLargeScreenInWindowFullscreenHost(
    useLargeScreenLayout: Boolean,
    isOrientationDrivenFullscreen: Boolean,
    isTabletopPosture: Boolean,
    isInPipMode: Boolean,
    isPortraitFullscreen: Boolean = false,
    isHingeSplitPane: Boolean = false,
): Boolean = useLargeScreenLayout &&
    !isOrientationDrivenFullscreen &&
    !isTabletopPosture &&
    !isInPipMode &&
    !isPortraitFullscreen &&
    !isHingeSplitPane

internal fun shouldAnimateLargeScreenInWindowFullscreen(
    enabled: Boolean,
    previousFullscreen: Boolean?,
    isFullscreenMode: Boolean,
    reducedMotion: Boolean,
    surfaceTransformSupported: Boolean,
    inlineBounds: Rect?,
    rootSize: Size,
): Boolean = enabled &&
    previousFullscreen != null &&
    previousFullscreen != isFullscreenMode &&
    !reducedMotion &&
    surfaceTransformSupported &&
    inlineBounds != null &&
    inlineBounds.width > 1f &&
    inlineBounds.height > 1f &&
    rootSize.width > 1f &&
    rootSize.height > 1f

internal fun resolveLargeScreenFullscreenLayerPhase(
    transitionEnabled: Boolean,
    surfaceTransformSupported: Boolean,
    reducedMotion: Boolean,
    previousFullscreen: Boolean?,
    direction: LargeScreenFullscreenMorphDirection,
    targetFullscreen: Boolean,
): LargeScreenFullscreenLayerPhase {
    if (!transitionEnabled || !surfaceTransformSupported || reducedMotion) {
        return LargeScreenFullscreenLayerPhase.Identity
    }
    if (previousFullscreen != null && previousFullscreen != targetFullscreen) {
        return LargeScreenFullscreenLayerPhase.Start
    }
    val targetDirection = if (targetFullscreen) {
        LargeScreenFullscreenMorphDirection.Entering
    } else {
        LargeScreenFullscreenMorphDirection.Exiting
    }
    return if (direction == targetDirection) {
        LargeScreenFullscreenLayerPhase.Animated
    } else {
        LargeScreenFullscreenLayerPhase.Identity
    }
}

@Stable
internal class LargeScreenInWindowFullscreenMotionState(
    val progress: Animatable<Float, *>,
    initialReducedMotion: Boolean,
) {
    var direction by mutableStateOf(LargeScreenFullscreenMorphDirection.None)
    var previousFullscreen by mutableStateOf<Boolean?>(null)
    var frozenInlineBounds by mutableStateOf<Rect?>(null)
    var frozenWindowSize by mutableStateOf(Size.Zero)
    var transitionEnabled by mutableStateOf(false)
    var reducedMotion by mutableStateOf(initialReducedMotion)
    private var transitionGeneration: Long = 0L
    // SurfaceView renders in an independent BLAST layer; Compose graphicsLayer scale/clip
    // can leave its SurfaceControl stuck at the inline pane bounds on Android 14/15.
    var surfaceTransformSupported by mutableStateOf(false)

    fun beginTransition(): Long = ++transitionGeneration

    fun finishTransition(generation: Long) {
        if (transitionGeneration == generation) {
            direction = LargeScreenFullscreenMorphDirection.None
        }
    }

    fun exitChromeAlpha(): Float {
        return when (resolveLargeScreenFullscreenLayerPhase(
            transitionEnabled = transitionEnabled,
            surfaceTransformSupported = surfaceTransformSupported,
            reducedMotion = reducedMotion,
            previousFullscreen = previousFullscreen,
            direction = direction,
            targetFullscreen = false,
        )) {
            LargeScreenFullscreenLayerPhase.Start -> 0f
            LargeScreenFullscreenLayerPhase.Animated -> resolveLargeScreenFullscreenExitChromeAlpha(
                direction = direction,
                progress = progress.value,
                reducedMotion = reducedMotion,
            )
            LargeScreenFullscreenLayerPhase.Identity -> 1f
        }
    }
}

@Composable
internal fun rememberLargeScreenInWindowFullscreenMotionState(
    enabled: Boolean,
    isFullscreenMode: Boolean,
    reducedMotion: Boolean,
    geometry: LargeScreenVideoTransitionGeometry,
): LargeScreenInWindowFullscreenMotionState {
    val progress = remember { Animatable(1f) }
    val state = remember(progress) {
        LargeScreenInWindowFullscreenMotionState(
            progress = progress,
            initialReducedMotion = reducedMotion,
        )
    }
    state.transitionEnabled = enabled
    state.reducedMotion = reducedMotion

    LaunchedEffect(enabled, isFullscreenMode, reducedMotion) {
        val generation = state.beginTransition()
        try {
            val previous = state.previousFullscreen
            val inlineBounds = geometry.playerBoundsInRoot
            val rootSize = geometry.rootSize
            if (!shouldAnimateLargeScreenInWindowFullscreen(
                    enabled = enabled,
                    previousFullscreen = previous,
                    isFullscreenMode = isFullscreenMode,
                    reducedMotion = reducedMotion,
                    surfaceTransformSupported = state.surfaceTransformSupported,
                    inlineBounds = inlineBounds,
                    rootSize = rootSize,
                )
            ) {
                state.direction = LargeScreenFullscreenMorphDirection.None
                progress.snapTo(1f)
                state.previousFullscreen = isFullscreenMode
                return@LaunchedEffect
            }
            state.frozenInlineBounds = inlineBounds
            state.frozenWindowSize = rootSize
            progress.snapTo(0f)
            state.direction = if (isFullscreenMode) {
                LargeScreenFullscreenMorphDirection.Entering
            } else {
                LargeScreenFullscreenMorphDirection.Exiting
            }
            state.previousFullscreen = isFullscreenMode
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 1f,
                    stiffness = if (isFullscreenMode) 420f else 460f,
                    visibilityThreshold = 0.001f,
                ),
            )
        } finally {
            state.finishTransition(generation)
        }
    }

    return state
}

internal fun Modifier.largeScreenFullscreenEnterLayer(
    state: LargeScreenInWindowFullscreenMotionState,
    inlineBoundsProvider: () -> Rect?,
): Modifier = graphicsLayer {
    val frame = when (resolveLargeScreenFullscreenLayerPhase(
        transitionEnabled = state.transitionEnabled,
        surfaceTransformSupported = state.surfaceTransformSupported,
        reducedMotion = state.reducedMotion,
        previousFullscreen = state.previousFullscreen,
        direction = state.direction,
        targetFullscreen = true,
    )) {
        LargeScreenFullscreenLayerPhase.Start ->
            resolveLargeScreenFullscreenEnterFrame(
                inlineBounds = inlineBoundsProvider(),
                windowSize = size,
                progress = 0f,
                reducedMotion = false,
            )
        LargeScreenFullscreenLayerPhase.Animated ->
            resolveLargeScreenFullscreenEnterFrame(
                inlineBounds = state.frozenInlineBounds,
                windowSize = size,
                progress = state.progress.value,
                reducedMotion = false,
            )
        LargeScreenFullscreenLayerPhase.Identity -> LargeScreenFullscreenLayerFrame.Identity
    }
    transformOrigin = TransformOrigin.Center
    translationX = frame.translationXPx
    translationY = frame.translationYPx
    scaleX = frame.scaleX
    scaleY = frame.scaleY
    clip = frame.clip
    if (frame.clip) {
        shape = RoundedCornerShape(frame.cornerRadiusDp.dp)
    }
}

internal fun Modifier.largeScreenFullscreenExitLayer(
    state: LargeScreenInWindowFullscreenMotionState,
    inlineBoundsProvider: () -> Rect?,
    windowSizeProvider: () -> Size,
): Modifier = graphicsLayer {
    val frame = when (resolveLargeScreenFullscreenLayerPhase(
        transitionEnabled = state.transitionEnabled,
        surfaceTransformSupported = state.surfaceTransformSupported,
        reducedMotion = state.reducedMotion,
        previousFullscreen = state.previousFullscreen,
        direction = state.direction,
        targetFullscreen = false,
    )) {
        LargeScreenFullscreenLayerPhase.Start ->
            resolveLargeScreenFullscreenExitFrame(
                inlineBounds = inlineBoundsProvider(),
                windowSize = windowSizeProvider(),
                progress = 0f,
                reducedMotion = false,
            )
        LargeScreenFullscreenLayerPhase.Animated ->
            resolveLargeScreenFullscreenExitFrame(
                inlineBounds = state.frozenInlineBounds,
                windowSize = state.frozenWindowSize,
                progress = state.progress.value,
                reducedMotion = false,
            )
        LargeScreenFullscreenLayerPhase.Identity -> LargeScreenFullscreenLayerFrame.Identity
    }
    transformOrigin = TransformOrigin.Center
    translationX = frame.translationXPx
    translationY = frame.translationYPx
    scaleX = frame.scaleX
    scaleY = frame.scaleY
}
