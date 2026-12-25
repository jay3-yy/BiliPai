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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private const val PORTRAIT_FULLSCREEN_CORNER_DP = 12f

internal val LocalPortraitInWindowFullscreenMotion =
    compositionLocalOf<PortraitInWindowFullscreenMotionState?> { null }

internal enum class PortraitFullscreenMorphDirection {
    None,
    Entering,
    Exiting,
}

internal enum class PortraitFullscreenLayerPhase {
    Identity,
    Start,
    Animated,
}

internal data class PortraitFullscreenLayerFrame(
    val translationXPx: Float,
    val translationYPx: Float,
    val scaleX: Float,
    val scaleY: Float,
    val cornerRadiusDp: Float,
    val clip: Boolean,
    val clipRect: Rect? = null,
) {
    companion object {
        val Identity = PortraitFullscreenLayerFrame(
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

/**
 * 手机端竖屏内联槽位与根容器的几何快照。
 * 只在 layout / draw 阶段消费，不把逐帧几何值拉入组合阶段。
 */
internal class PortraitInWindowFullscreenGeometry {
    private var root: LayoutCoordinates? = null
    private var player: LayoutCoordinates? = null
    var playerBoundsInRoot by mutableStateOf<Rect?>(null)
        private set
    var rootSize: Size = Size.Zero
        private set

    fun recordRoot(coordinates: LayoutCoordinates) {
        root = coordinates
        rootSize = Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat())
        updateBounds()
    }

    fun recordPlayer(coordinates: LayoutCoordinates) {
        player = coordinates
        updateBounds()
    }

    private fun updateBounds() {
        val ancestor = root?.takeIf { it.isAttached } ?: return
        val coordinates = player?.takeIf { it.isAttached } ?: return
        val bounds = ancestor.localBoundingBoxOf(coordinates, clipBounds = false)
        if (bounds.width > 1f && bounds.height > 1f) {
            playerBoundsInRoot = bounds
        }
    }
}

private fun resolvePortraitUniformEnterScale(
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

private fun resolvePortraitUniformExitScale(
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
 * 计算竖屏同窗全屏进场（内联槽位 → 全窗）的纯图层几何帧。
 * 使用等比缩放 + 动态视口裁切矩形，避免横竖屏比例差异引起画面压扁或拉长。
 */
internal fun resolvePortraitFullscreenEnterFrame(
    inlineBounds: Rect?,
    windowSize: Size,
    progress: Float,
    reducedMotion: Boolean,
    videoAspect: Float = 0f,
): PortraitFullscreenLayerFrame {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p >= 0.999f || inlineBounds == null ||
        inlineBounds.width <= 1f || inlineBounds.height <= 1f ||
        windowSize.width <= 1f || windowSize.height <= 1f
    ) {
        return PortraitFullscreenLayerFrame.Identity
    }
    val startScale = resolvePortraitUniformEnterScale(inlineBounds, windowSize, videoAspect)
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
    val cornerDp = PORTRAIT_FULLSCREEN_CORNER_DP * (1f - p)
    val needsClip = cornerDp > 0.1f ||
        clipRect.width < windowSize.width - 0.5f ||
        clipRect.height < windowSize.height - 0.5f
    return PortraitFullscreenLayerFrame(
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
 * 计算竖屏同窗全屏退场（全窗 → 内联槽位）的纯图层几何帧。
 * 内联播放器以自身中心等比缩放并平移回目标槽位，不产生非等比拉伸。
 */
internal fun resolvePortraitFullscreenExitFrame(
    inlineBounds: Rect?,
    windowSize: Size,
    progress: Float,
    reducedMotion: Boolean,
    videoAspect: Float = 0f,
): PortraitFullscreenLayerFrame {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p >= 0.999f || inlineBounds == null ||
        inlineBounds.width <= 1f || inlineBounds.height <= 1f ||
        windowSize.width <= 1f || windowSize.height <= 1f
    ) {
        return PortraitFullscreenLayerFrame.Identity
    }
    val startScale = resolvePortraitUniformExitScale(inlineBounds, windowSize, videoAspect)
    val scale = startScale + (1f - startScale) * p
    val startCenterX = windowSize.width / 2f
    val startCenterY = windowSize.height / 2f
    val currentCenterX = startCenterX + (inlineBounds.center.x - startCenterX) * p
    val currentCenterY = startCenterY + (inlineBounds.center.y - startCenterY) * p
    return PortraitFullscreenLayerFrame(
        translationXPx = currentCenterX - inlineBounds.center.x,
        translationYPx = currentCenterY - inlineBounds.center.y,
        scaleX = scale,
        scaleY = scale,
        cornerRadiusDp = 0f,
        clip = false,
    )
}

/** 退出竖屏全屏时，全窗黑色遮罩随缩回进度平滑淡出，与进场黑底保持视觉对称。 */
internal fun resolvePortraitFullscreenExitBackdropAlpha(
    direction: PortraitFullscreenMorphDirection,
    progress: Float,
    reducedMotion: Boolean,
): Float {
    if (reducedMotion || direction != PortraitFullscreenMorphDirection.Exiting) return 0f
    return (1f - progress.coerceIn(0f, 1f)).coerceIn(0f, 1f)
}

/** 进入竖屏全屏时，装饰控件在展开后半段柔和淡入，避免放大中途遮挡画面。 */
internal fun resolvePortraitFullscreenEnterChromeAlpha(
    direction: PortraitFullscreenMorphDirection,
    progress: Float,
    reducedMotion: Boolean,
): Float {
    if (reducedMotion || direction != PortraitFullscreenMorphDirection.Entering) return 1f
    val p = progress.coerceIn(0f, 1f)
    return ((p - 0.3f) / 0.7f).coerceIn(0f, 1f)
}

/** 退出竖屏全屏时，简介与评论区在缩回后半段淡入，避免播放器缩回中途抢戏。 */
internal fun resolvePortraitFullscreenExitChromeAlpha(
    direction: PortraitFullscreenMorphDirection,
    progress: Float,
    reducedMotion: Boolean,
): Float {
    if (reducedMotion || direction != PortraitFullscreenMorphDirection.Exiting) return 1f
    val p = progress.coerceIn(0f, 1f)
    return ((p - 0.2f) / 0.8f).coerceIn(0f, 1f)
}

internal fun shouldEnablePortraitInWindowFullscreenHost(
    portraitExperienceEnabled: Boolean,
    useTabletLayout: Boolean,
    useSharedPortraitPlayer: Boolean,
    isInPipMode: Boolean,
    isLandscapeFullscreen: Boolean,
): Boolean = portraitExperienceEnabled &&
    !useTabletLayout &&
    useSharedPortraitPlayer &&
    !isInPipMode &&
    !isLandscapeFullscreen

internal fun shouldAnimatePortraitInWindowFullscreen(
    enabled: Boolean,
    previousPortraitFullscreen: Boolean?,
    isPortraitFullscreen: Boolean,
    reducedMotion: Boolean,
    surfaceTransformSupported: Boolean,
    inlineBounds: Rect?,
    rootSize: Size,
): Boolean = enabled &&
    previousPortraitFullscreen != null &&
    previousPortraitFullscreen != isPortraitFullscreen &&
    !reducedMotion &&
    surfaceTransformSupported &&
    inlineBounds != null &&
    inlineBounds.width > 1f &&
    inlineBounds.height > 1f &&
    rootSize.width > 1f &&
    rootSize.height > 1f

internal fun resolvePortraitFullscreenLayerPhase(
    transitionEnabled: Boolean,
    surfaceTransformSupported: Boolean,
    reducedMotion: Boolean,
    previousPortraitFullscreen: Boolean?,
    direction: PortraitFullscreenMorphDirection,
    targetPortraitFullscreen: Boolean,
): PortraitFullscreenLayerPhase {
    if (!transitionEnabled || !surfaceTransformSupported || reducedMotion) {
        return PortraitFullscreenLayerPhase.Identity
    }
    if (previousPortraitFullscreen != null && previousPortraitFullscreen != targetPortraitFullscreen) {
        return PortraitFullscreenLayerPhase.Start
    }
    val targetDirection = if (targetPortraitFullscreen) {
        PortraitFullscreenMorphDirection.Entering
    } else {
        PortraitFullscreenMorphDirection.Exiting
    }
    return if (direction == targetDirection) {
        PortraitFullscreenLayerPhase.Animated
    } else {
        PortraitFullscreenLayerPhase.Identity
    }
}

@Stable
internal class PortraitInWindowFullscreenMotionState(
    val progress: Animatable<Float, *>,
    initialReducedMotion: Boolean,
) {
    var direction by mutableStateOf(PortraitFullscreenMorphDirection.None)
    var previousPortraitFullscreen by mutableStateOf<Boolean?>(null)
    var frozenInlineBounds by mutableStateOf<Rect?>(null)
    var frozenWindowSize by mutableStateOf(Size.Zero)
    var transitionEnabled by mutableStateOf(false)
    var reducedMotion by mutableStateOf(initialReducedMotion)
    private var transitionGeneration: Long = 0L

    // SurfaceView 运行在独立 BLAST 图层，graphicsLayer 缩放/裁切会导致 SurfaceControl 滞后或黑闪；
    // 仅 TextureView 且未启用 Anime4K 时允许几何缩放变形。
    var surfaceTransformSupported by mutableStateOf(false)
    var videoAspect by mutableStateOf(0f)

    val isMorphing: Boolean
        get() = direction != PortraitFullscreenMorphDirection.None

    fun beginTransition(): Long = ++transitionGeneration

    fun finishTransition(generation: Long) {
        if (transitionGeneration == generation) {
            direction = PortraitFullscreenMorphDirection.None
        }
    }

    fun exitBackdropAlpha(): Float {
        return when (resolvePortraitFullscreenLayerPhase(
            transitionEnabled = transitionEnabled,
            surfaceTransformSupported = surfaceTransformSupported,
            reducedMotion = reducedMotion,
            previousPortraitFullscreen = previousPortraitFullscreen,
            direction = direction,
            targetPortraitFullscreen = false,
        )) {
            PortraitFullscreenLayerPhase.Start -> 1f
            PortraitFullscreenLayerPhase.Animated -> resolvePortraitFullscreenExitBackdropAlpha(
                direction = direction,
                progress = progress.value,
                reducedMotion = reducedMotion,
            )
            PortraitFullscreenLayerPhase.Identity -> 0f
        }
    }

    fun enterChromeAlpha(): Float {
        return when (resolvePortraitFullscreenLayerPhase(
            transitionEnabled = transitionEnabled,
            surfaceTransformSupported = surfaceTransformSupported,
            reducedMotion = reducedMotion,
            previousPortraitFullscreen = previousPortraitFullscreen,
            direction = direction,
            targetPortraitFullscreen = true,
        )) {
            PortraitFullscreenLayerPhase.Start -> 0f
            PortraitFullscreenLayerPhase.Animated -> resolvePortraitFullscreenEnterChromeAlpha(
                direction = direction,
                progress = progress.value,
                reducedMotion = reducedMotion,
            )
            PortraitFullscreenLayerPhase.Identity -> 1f
        }
    }

    fun exitChromeAlpha(): Float {
        return when (resolvePortraitFullscreenLayerPhase(
            transitionEnabled = transitionEnabled,
            surfaceTransformSupported = surfaceTransformSupported,
            reducedMotion = reducedMotion,
            previousPortraitFullscreen = previousPortraitFullscreen,
            direction = direction,
            targetPortraitFullscreen = false,
        )) {
            PortraitFullscreenLayerPhase.Start -> 0f
            PortraitFullscreenLayerPhase.Animated -> resolvePortraitFullscreenExitChromeAlpha(
                direction = direction,
                progress = progress.value,
                reducedMotion = reducedMotion,
            )
            PortraitFullscreenLayerPhase.Identity -> 1f
        }
    }
}

@Composable
internal fun rememberPortraitInWindowFullscreenMotionState(
    enabled: Boolean,
    isPortraitFullscreen: Boolean,
    reducedMotion: Boolean,
    geometry: PortraitInWindowFullscreenGeometry,
): PortraitInWindowFullscreenMotionState {
    val progress = remember { Animatable(1f) }
    val state = remember(progress) {
        PortraitInWindowFullscreenMotionState(
            progress = progress,
            initialReducedMotion = reducedMotion,
        )
    }
    state.transitionEnabled = enabled
    state.reducedMotion = reducedMotion

    LaunchedEffect(enabled, isPortraitFullscreen, reducedMotion) {
        val generation = state.beginTransition()
        try {
            val previous = state.previousPortraitFullscreen
            val inlineBounds = geometry.playerBoundsInRoot
            val rootSize = geometry.rootSize
            if (!shouldAnimatePortraitInWindowFullscreen(
                    enabled = enabled,
                    previousPortraitFullscreen = previous,
                    isPortraitFullscreen = isPortraitFullscreen,
                    reducedMotion = reducedMotion,
                    surfaceTransformSupported = state.surfaceTransformSupported,
                    inlineBounds = inlineBounds,
                    rootSize = rootSize,
                )
            ) {
                state.direction = PortraitFullscreenMorphDirection.None
                progress.snapTo(1f)
                state.previousPortraitFullscreen = isPortraitFullscreen
                return@LaunchedEffect
            }
            state.frozenInlineBounds = inlineBounds
            state.frozenWindowSize = rootSize
            progress.snapTo(0f)
            state.direction = if (isPortraitFullscreen) {
                PortraitFullscreenMorphDirection.Entering
            } else {
                PortraitFullscreenMorphDirection.Exiting
            }
            state.previousPortraitFullscreen = isPortraitFullscreen
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 1f,
                    stiffness = if (isPortraitFullscreen) 420f else 460f,
                    visibilityThreshold = 0.001f,
                ),
            )
        } finally {
            state.finishTransition(generation)
        }
    }

    return state
}

private class PortraitFullscreenClipRectShape(
    private val rect: Rect,
    private val cornerRadiusDp: Float,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radiusPx = with(density) { cornerRadiusDp.dp.toPx() }.coerceAtLeast(0f)
        return Outline.Rounded(
            RoundRect(
                rect = rect,
                cornerRadius = CornerRadius(radiusPx, radiusPx),
            )
        )
    }
}

internal fun Modifier.portraitFullscreenEnterLayer(
    state: PortraitInWindowFullscreenMotionState,
    inlineBoundsProvider: () -> Rect?,
): Modifier = graphicsLayer {
    val frame = when (resolvePortraitFullscreenLayerPhase(
        transitionEnabled = state.transitionEnabled,
        surfaceTransformSupported = state.surfaceTransformSupported,
        reducedMotion = state.reducedMotion,
        previousPortraitFullscreen = state.previousPortraitFullscreen,
        direction = state.direction,
        targetPortraitFullscreen = true,
    )) {
        PortraitFullscreenLayerPhase.Start ->
            resolvePortraitFullscreenEnterFrame(
                inlineBounds = inlineBoundsProvider(),
                windowSize = size,
                progress = 0f,
                reducedMotion = false,
                videoAspect = state.videoAspect,
            )
        PortraitFullscreenLayerPhase.Animated ->
            resolvePortraitFullscreenEnterFrame(
                inlineBounds = state.frozenInlineBounds,
                windowSize = size,
                progress = state.progress.value,
                reducedMotion = false,
                videoAspect = state.videoAspect,
            )
        PortraitFullscreenLayerPhase.Identity -> PortraitFullscreenLayerFrame.Identity
    }
    transformOrigin = TransformOrigin.Center
    translationX = frame.translationXPx
    translationY = frame.translationYPx
    scaleX = frame.scaleX
    scaleY = frame.scaleY
    clip = frame.clip
    if (frame.clip) {
        shape = frame.clipRect?.let { rect ->
            PortraitFullscreenClipRectShape(rect, frame.cornerRadiusDp)
        } ?: RoundedCornerShape(frame.cornerRadiusDp.dp)
    }
}

internal fun Modifier.portraitFullscreenExitLayer(
    state: PortraitInWindowFullscreenMotionState,
    inlineBoundsProvider: () -> Rect?,
    windowSizeProvider: () -> Size,
): Modifier = graphicsLayer {
    val frame = when (resolvePortraitFullscreenLayerPhase(
        transitionEnabled = state.transitionEnabled,
        surfaceTransformSupported = state.surfaceTransformSupported,
        reducedMotion = state.reducedMotion,
        previousPortraitFullscreen = state.previousPortraitFullscreen,
        direction = state.direction,
        targetPortraitFullscreen = false,
    )) {
        PortraitFullscreenLayerPhase.Start ->
            resolvePortraitFullscreenExitFrame(
                inlineBounds = inlineBoundsProvider(),
                windowSize = windowSizeProvider(),
                progress = 0f,
                reducedMotion = false,
                videoAspect = state.videoAspect,
            )
        PortraitFullscreenLayerPhase.Animated ->
            resolvePortraitFullscreenExitFrame(
                inlineBounds = state.frozenInlineBounds,
                windowSize = state.frozenWindowSize,
                progress = state.progress.value,
                reducedMotion = false,
                videoAspect = state.videoAspect,
            )
        PortraitFullscreenLayerPhase.Identity -> PortraitFullscreenLayerFrame.Identity
    }
    transformOrigin = TransformOrigin.Center
    translationX = frame.translationXPx
    translationY = frame.translationYPx
    scaleX = frame.scaleX
    scaleY = frame.scaleY
}
