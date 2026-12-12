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

internal data class LargeScreenFullscreenLayerFrame(
    val translationXPx: Float,
    val translationYPx: Float,
    val scale: Float,
    val cornerRadiusDp: Float,
    val clip: Boolean,
) {
    companion object {
        val Identity = LargeScreenFullscreenLayerFrame(
            translationXPx = 0f,
            translationYPx = 0f,
            scale = 1f,
            cornerRadiusDp = 0f,
            clip = false,
        )
    }
}

/**
 * 计算大屏窗口内全屏进场（内联槽位 → 全窗）的纯图层几何帧。
 * 两轴保持等比缩放，避免视频画面拉伸，且不逐帧重测播放器或控制栏。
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
    val startScale = (inlineBounds.width / windowSize.width).coerceIn(0.35f, 1f)
    val scale = startScale + (1f - startScale) * p
    val targetCenterX = windowSize.width / 2f
    val targetCenterY = windowSize.height / 2f
    val currentCenterX = inlineBounds.center.x + (targetCenterX - inlineBounds.center.x) * p
    val currentCenterY = inlineBounds.center.y + (targetCenterY - inlineBounds.center.y) * p
    val cornerDp = IN_WINDOW_FULLSCREEN_CORNER_DP * (1f - p)
    return LargeScreenFullscreenLayerFrame(
        translationXPx = currentCenterX - targetCenterX,
        translationYPx = currentCenterY - targetCenterY,
        scale = scale,
        cornerRadiusDp = cornerDp,
        clip = cornerDp > 0.1f,
    )
}

/**
 * 计算大屏窗口内全屏退场（全窗 → 内联槽位）的纯图层几何帧。
 * 播放器以内联槽位中心为原点，从全窗中心等比缩回目标槽位。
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
    val startScale = (windowSize.width / inlineBounds.width).coerceIn(1f, 2.8f)
    val scale = startScale + (1f - startScale) * p
    val startCenterX = windowSize.width / 2f
    val startCenterY = windowSize.height / 2f
    val currentCenterX = startCenterX + (inlineBounds.center.x - startCenterX) * p
    val currentCenterY = startCenterY + (inlineBounds.center.y - startCenterY) * p
    return LargeScreenFullscreenLayerFrame(
        translationXPx = currentCenterX - inlineBounds.center.x,
        translationYPx = currentCenterY - inlineBounds.center.y,
        scale = scale,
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

@Stable
internal class LargeScreenInWindowFullscreenMotionState(
    val progress: Animatable<Float, *>,
    initialReducedMotion: Boolean,
) {
    var direction by mutableStateOf(LargeScreenFullscreenMorphDirection.None)
    var frozenInlineBounds by mutableStateOf<Rect?>(null)
    var frozenWindowSize by mutableStateOf(Size.Zero)
    var reducedMotion by mutableStateOf(initialReducedMotion)
    // SurfaceView renders in an independent BLAST layer; Compose graphicsLayer scale/clip
    // can leave its SurfaceControl stuck at the inline pane bounds on Android 14/15.
    var surfaceTransformSupported by mutableStateOf(false)

    fun exitChromeAlpha(): Float = resolveLargeScreenFullscreenExitChromeAlpha(
        direction = direction,
        progress = progress.value,
        reducedMotion = reducedMotion,
    )
}

@Composable
internal fun rememberLargeScreenInWindowFullscreenMotionState(
    enabled: Boolean,
    isFullscreenMode: Boolean,
    reducedMotion: Boolean,
    geometry: LargeScreenVideoTransitionGeometry,
): LargeScreenInWindowFullscreenMotionState {
    val progress = remember { Animatable(1f) }
    var previousFullscreen by remember { mutableStateOf<Boolean?>(null) }
    val state = remember(progress) {
        LargeScreenInWindowFullscreenMotionState(
            progress = progress,
            initialReducedMotion = reducedMotion,
        )
    }
    state.reducedMotion = reducedMotion

    LaunchedEffect(enabled, isFullscreenMode, reducedMotion) {
        val previous = previousFullscreen
        previousFullscreen = isFullscreenMode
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
            return@LaunchedEffect
        }
        state.frozenInlineBounds = inlineBounds
        state.frozenWindowSize = rootSize
        state.direction = if (isFullscreenMode) {
            LargeScreenFullscreenMorphDirection.Entering
        } else {
            LargeScreenFullscreenMorphDirection.Exiting
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 1f,
                stiffness = if (isFullscreenMode) 420f else 460f,
                visibilityThreshold = 0.001f,
            ),
        )
        state.direction = LargeScreenFullscreenMorphDirection.None
    }

    return state
}

internal fun Modifier.largeScreenFullscreenEnterLayer(
    state: LargeScreenInWindowFullscreenMotionState,
): Modifier = graphicsLayer {
    if (!state.surfaceTransformSupported ||
        state.direction != LargeScreenFullscreenMorphDirection.Entering
    ) return@graphicsLayer
    val frame = resolveLargeScreenFullscreenEnterFrame(
        inlineBounds = state.frozenInlineBounds,
        windowSize = size,
        progress = state.progress.value,
        reducedMotion = state.reducedMotion,
    )
    transformOrigin = TransformOrigin.Center
    translationX = frame.translationXPx
    translationY = frame.translationYPx
    scaleX = frame.scale
    scaleY = frame.scale
    clip = frame.clip
    if (frame.clip) {
        shape = RoundedCornerShape(frame.cornerRadiusDp.dp)
    }
}

internal fun Modifier.largeScreenFullscreenExitLayer(
    state: LargeScreenInWindowFullscreenMotionState,
): Modifier = graphicsLayer {
    if (!state.surfaceTransformSupported ||
        state.direction != LargeScreenFullscreenMorphDirection.Exiting
    ) return@graphicsLayer
    val frame = resolveLargeScreenFullscreenExitFrame(
        inlineBounds = state.frozenInlineBounds,
        windowSize = state.frozenWindowSize,
        progress = state.progress.value,
        reducedMotion = state.reducedMotion,
    )
    transformOrigin = TransformOrigin.Center
    translationX = frame.translationXPx
    translationY = frame.translationYPx
    scaleX = frame.scale
    scaleY = frame.scale
}
