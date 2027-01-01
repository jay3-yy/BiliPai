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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

// 平板与大屏分栏的内联播放器槽位本身为直角，进出窗口内全屏统一保持直角，避免进场首帧凭空闪圆角。
private const val IN_WINDOW_FULLSCREEN_CORNER_DP = 0f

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
    val clipRect: Rect? = null,
) {
    companion object {
        val Identity = LargeScreenFullscreenLayerFrame(
            translationXPx = 0f,
            translationYPx = 0f,
            scaleX = 1f,
            scaleY = 1f,
            cornerRadiusDp = 0f,
            clip = false,
            clipRect = null,
        )
    }
}

private fun resolveLargeScreenUniformEnterScale(
    inlineBounds: Rect,
    windowSize: Size,
    videoAspect: Float,
): Float {
    if (videoAspect > 0.05f) {
        val inlineVideoW = minOf(inlineBounds.width, inlineBounds.height * videoAspect)
        val windowVideoW = minOf(windowSize.width, windowSize.height * videoAspect)
        if (windowVideoW > 1f) {
            return (inlineVideoW / windowVideoW).coerceIn(0.2f, 1f)
        }
    }
    return maxOf(
        inlineBounds.width / windowSize.width,
        inlineBounds.height / windowSize.height,
    ).coerceIn(0.2f, 1f)
}

private fun resolveLargeScreenUniformExitScale(
    inlineBounds: Rect,
    windowSize: Size,
    videoAspect: Float,
): Float {
    if (videoAspect > 0.05f) {
        val inlineVideoW = minOf(inlineBounds.width, inlineBounds.height * videoAspect)
        val windowVideoW = minOf(windowSize.width, windowSize.height * videoAspect)
        if (inlineVideoW > 1f) {
            return (windowVideoW / inlineVideoW).coerceIn(1f, 3f)
        }
    }
    return minOf(
        windowSize.width / inlineBounds.width,
        windowSize.height / inlineBounds.height,
    ).coerceIn(1f, 3f)
}

/**
 * 计算大屏窗口内全屏进场（内联槽位 → 全窗）的纯图层几何帧。
 * 使用等比缩放 + 动态视口裁切矩形，避免槽位与全窗宽高比差异引起画面压扁或拉长，且不逐帧重测播放器。
 */
internal fun resolveLargeScreenFullscreenEnterFrame(
    inlineBounds: Rect?,
    windowSize: Size,
    progress: Float,
    reducedMotion: Boolean,
    videoAspect: Float = 0f,
): LargeScreenFullscreenLayerFrame {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p >= 0.999f || inlineBounds == null ||
        inlineBounds.width <= 1f || inlineBounds.height <= 1f ||
        windowSize.width <= 1f || windowSize.height <= 1f
    ) {
        return LargeScreenFullscreenLayerFrame.Identity
    }
    val startScale = resolveLargeScreenUniformEnterScale(inlineBounds, windowSize, videoAspect)
    val scale = startScale + (1f - startScale) * p
    val visLeft = inlineBounds.left * (1f - p)
    val visTop = inlineBounds.top * (1f - p)
    val visRight = inlineBounds.right + (windowSize.width - inlineBounds.right) * p
    val visBottom = inlineBounds.bottom + (windowSize.height - inlineBounds.bottom) * p
    val visCenterX = (visLeft + visRight) / 2f
    val visCenterY = (visTop + visBottom) / 2f
    val targetCenterX = windowSize.width / 2f
    val targetCenterY = windowSize.height / 2f
    val localHalfW = ((visRight - visLeft) / scale) / 2f
    val localHalfH = ((visBottom - visTop) / scale) / 2f
    val clipRect = Rect(
        left = (targetCenterX - localHalfW).coerceIn(0f, windowSize.width),
        top = (targetCenterY - localHalfH).coerceIn(0f, windowSize.height),
        right = (targetCenterX + localHalfW).coerceIn(0f, windowSize.width),
        bottom = (targetCenterY + localHalfH).coerceIn(0f, windowSize.height),
    )
    val cornerDp = IN_WINDOW_FULLSCREEN_CORNER_DP * (1f - p)
    val needsClip = cornerDp > 0.1f ||
        clipRect.width < windowSize.width - 0.5f ||
        clipRect.height < windowSize.height - 0.5f
    return LargeScreenFullscreenLayerFrame(
        translationXPx = visCenterX - targetCenterX,
        translationYPx = visCenterY - targetCenterY,
        scaleX = scale,
        scaleY = scale,
        cornerRadiusDp = cornerDp,
        clip = needsClip,
        clipRect = if (needsClip) clipRect else null,
    )
}

/**
 * 计算大屏窗口内全屏退场（全窗 → 内联槽位）的纯图层几何帧。
 * 播放器以内联槽位中心等比缩回目标槽位，不产生非等比拉伸。
 */
internal fun resolveLargeScreenFullscreenExitFrame(
    inlineBounds: Rect?,
    windowSize: Size,
    progress: Float,
    reducedMotion: Boolean,
    videoAspect: Float = 0f,
): LargeScreenFullscreenLayerFrame {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p >= 0.999f || inlineBounds == null ||
        inlineBounds.width <= 1f || inlineBounds.height <= 1f ||
        windowSize.width <= 1f || windowSize.height <= 1f
    ) {
        return LargeScreenFullscreenLayerFrame.Identity
    }
    val startScale = resolveLargeScreenUniformExitScale(inlineBounds, windowSize, videoAspect)
    val scale = startScale + (1f - startScale) * p
    val startCenterX = windowSize.width / 2f
    val startCenterY = windowSize.height / 2f
    val currentCenterX = startCenterX + (inlineBounds.center.x - startCenterX) * p
    val currentCenterY = startCenterY + (inlineBounds.center.y - startCenterY) * p
    return LargeScreenFullscreenLayerFrame(
        translationXPx = currentCenterX - inlineBounds.center.x,
        translationYPx = currentCenterY - inlineBounds.center.y,
        scaleX = scale,
        scaleY = scale,
        cornerRadiusDp = 0f,
        clip = false,
    )
}

/** 退出窗口内全屏时，底层纯黑剧场幕布随进度平滑淡出，无缝承接全屏黑边、避免浅色模式露白边。 */
internal fun resolveLargeScreenFullscreenExitBackdropAlpha(
    direction: LargeScreenFullscreenMorphDirection,
    progress: Float,
    reducedMotion: Boolean,
): Float {
    if (reducedMotion || direction != LargeScreenFullscreenMorphDirection.Exiting) return 0f
    return (1f - progress.coerceIn(0f, 1f)).coerceIn(0f, 1f)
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
    allowSingleColumnInWindow: Boolean = false,
): Boolean = (useLargeScreenLayout || allowSingleColumnInWindow) &&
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
    currentFullscreen: Boolean,
    previousFullscreen: Boolean?,
    direction: LargeScreenFullscreenMorphDirection,
    targetFullscreen: Boolean,
): LargeScreenFullscreenLayerPhase {
    if (!transitionEnabled || !surfaceTransformSupported || reducedMotion) {
        return LargeScreenFullscreenLayerPhase.Identity
    }
    // 双树常驻时，仅与当前全屏态一致的宿主才处于激活转场；非激活宿主保持 Identity，
    // 防止进全屏期间误把底层内联树的 exitChromeAlpha / exitLayer 判为 Start。
    if (currentFullscreen != targetFullscreen) {
        return LargeScreenFullscreenLayerPhase.Identity
    }
    if (previousFullscreen != null && previousFullscreen != currentFullscreen) {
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

/**
 * 窗口内全屏进场首帧（Start）与动画期间（Entering）保持底层内联树可见，
 * 避免首帧挂起闪黑、次帧恢复闪白；进场结束后再挂起底层测量与绘制。
 */
internal fun shouldSuspendInlineTreeForLargeScreenFullscreen(
    fullscreenHostMounted: Boolean,
    isFullscreenMode: Boolean,
    transitionEnabled: Boolean,
    surfaceTransformSupported: Boolean,
    reducedMotion: Boolean,
    previousFullscreen: Boolean?,
    direction: LargeScreenFullscreenMorphDirection,
): Boolean {
    if (!fullscreenHostMounted) return false
    if (!isFullscreenMode) return true
    val enterPhase = resolveLargeScreenFullscreenLayerPhase(
        transitionEnabled = transitionEnabled,
        surfaceTransformSupported = surfaceTransformSupported,
        reducedMotion = reducedMotion,
        currentFullscreen = true,
        previousFullscreen = previousFullscreen,
        direction = direction,
        targetFullscreen = true,
    )
    return enterPhase == LargeScreenFullscreenLayerPhase.Identity
}

@Stable
internal class LargeScreenInWindowFullscreenMotionState(
    val progress: Animatable<Float, *>,
    initialReducedMotion: Boolean,
) {
    var direction by mutableStateOf(LargeScreenFullscreenMorphDirection.None)
    var currentFullscreen by mutableStateOf(false)
    var previousFullscreen by mutableStateOf<Boolean?>(null)
    var frozenInlineBounds by mutableStateOf<Rect?>(null)
    var frozenWindowSize by mutableStateOf(Size.Zero)
    var transitionEnabled by mutableStateOf(false)
    var reducedMotion by mutableStateOf(initialReducedMotion)
    private var transitionGeneration: Long = 0L
    // SurfaceView renders in an independent BLAST layer; Compose graphicsLayer scale/clip
    // can leave its SurfaceControl stuck at the inline pane bounds on Android 14/15.
    var surfaceTransformSupported by mutableStateOf(false)
    var videoAspect by mutableStateOf(0f)

    fun beginTransition(): Long = ++transitionGeneration

    fun finishTransition(generation: Long) {
        if (transitionGeneration == generation) {
            direction = LargeScreenFullscreenMorphDirection.None
        }
    }

    fun isEnteringOrPendingEnter(): Boolean = resolveLargeScreenFullscreenLayerPhase(
        transitionEnabled = transitionEnabled,
        surfaceTransformSupported = surfaceTransformSupported,
        reducedMotion = reducedMotion,
        currentFullscreen = currentFullscreen,
        previousFullscreen = previousFullscreen,
        direction = direction,
        targetFullscreen = true,
    ) != LargeScreenFullscreenLayerPhase.Identity

    fun isExitingOrPendingExit(): Boolean = resolveLargeScreenFullscreenLayerPhase(
        transitionEnabled = transitionEnabled,
        surfaceTransformSupported = surfaceTransformSupported,
        reducedMotion = reducedMotion,
        currentFullscreen = currentFullscreen,
        previousFullscreen = previousFullscreen,
        direction = direction,
        targetFullscreen = false,
    ) != LargeScreenFullscreenLayerPhase.Identity

    val isMorphingOrPending: Boolean
        get() = isEnteringOrPendingEnter() || isExitingOrPendingExit()

    fun shouldSuspendInlineTree(fullscreenHostMounted: Boolean): Boolean =
        shouldSuspendInlineTreeForLargeScreenFullscreen(
            fullscreenHostMounted = fullscreenHostMounted,
            isFullscreenMode = currentFullscreen,
            transitionEnabled = transitionEnabled,
            surfaceTransformSupported = surfaceTransformSupported,
            reducedMotion = reducedMotion,
            previousFullscreen = previousFullscreen,
            direction = direction,
        )

    fun exitBackdropAlpha(): Float {
        return when (resolveLargeScreenFullscreenLayerPhase(
            transitionEnabled = transitionEnabled,
            surfaceTransformSupported = surfaceTransformSupported,
            reducedMotion = reducedMotion,
            currentFullscreen = currentFullscreen,
            previousFullscreen = previousFullscreen,
            direction = direction,
            targetFullscreen = false,
        )) {
            LargeScreenFullscreenLayerPhase.Start -> 1f
            LargeScreenFullscreenLayerPhase.Animated -> resolveLargeScreenFullscreenExitBackdropAlpha(
                direction = direction,
                progress = progress.value,
                reducedMotion = reducedMotion,
            )
            LargeScreenFullscreenLayerPhase.Identity -> 0f
        }
    }

    fun exitChromeAlpha(): Float {
        return when (resolveLargeScreenFullscreenLayerPhase(
            transitionEnabled = transitionEnabled,
            surfaceTransformSupported = surfaceTransformSupported,
            reducedMotion = reducedMotion,
            currentFullscreen = currentFullscreen,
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
    state.currentFullscreen = isFullscreenMode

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

private class LargeScreenFullscreenClipRectShape(
    private val rect: Rect,
    private val cornerRadiusDp: Float,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radiusPx = with(density) { cornerRadiusDp.dp.toPx() }.coerceAtLeast(0f)
        return Outline.Rounded(
            RoundRect(
                rect = rect,
                cornerRadius = CornerRadius(radiusPx, radiusPx),
            ),
        )
    }
}

internal fun Modifier.largeScreenFullscreenEnterLayer(
    state: LargeScreenInWindowFullscreenMotionState,
    inlineBoundsProvider: () -> Rect?,
): Modifier = graphicsLayer {
    val frame = when (resolveLargeScreenFullscreenLayerPhase(
        transitionEnabled = state.transitionEnabled,
        surfaceTransformSupported = state.surfaceTransformSupported,
        reducedMotion = state.reducedMotion,
        currentFullscreen = state.currentFullscreen,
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
                videoAspect = state.videoAspect,
            )
        LargeScreenFullscreenLayerPhase.Animated ->
            resolveLargeScreenFullscreenEnterFrame(
                inlineBounds = state.frozenInlineBounds,
                windowSize = size,
                progress = state.progress.value,
                reducedMotion = false,
                videoAspect = state.videoAspect,
            )
        LargeScreenFullscreenLayerPhase.Identity -> LargeScreenFullscreenLayerFrame.Identity
    }
    transformOrigin = TransformOrigin.Center
    translationX = frame.translationXPx
    translationY = frame.translationYPx
    scaleX = frame.scaleX
    scaleY = frame.scaleY
    clip = frame.clip
    shape = if (frame.clip) {
        frame.clipRect?.let { rect ->
            LargeScreenFullscreenClipRectShape(rect, frame.cornerRadiusDp)
        } ?: RoundedCornerShape(frame.cornerRadiusDp.dp)
    } else {
        RectangleShape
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
        currentFullscreen = state.currentFullscreen,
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
                videoAspect = state.videoAspect,
            )
        LargeScreenFullscreenLayerPhase.Animated ->
            resolveLargeScreenFullscreenExitFrame(
                inlineBounds = state.frozenInlineBounds,
                windowSize = state.frozenWindowSize,
                progress = state.progress.value,
                reducedMotion = false,
                videoAspect = state.videoAspect,
            )
        LargeScreenFullscreenLayerPhase.Identity -> LargeScreenFullscreenLayerFrame.Identity
    }
    transformOrigin = TransformOrigin.Center
    translationX = frame.translationXPx
    translationY = frame.translationYPx
    scaleX = frame.scaleX
    scaleY = frame.scaleY
}
