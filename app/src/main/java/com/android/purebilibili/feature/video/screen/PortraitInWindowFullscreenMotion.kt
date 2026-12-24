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
import androidx.compose.ui.layout.LayoutCoordinates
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
) {
    companion object {
        val Identity = PortraitFullscreenLayerFrame(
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

/**
 * 计算竖屏同窗全屏进场（内联槽位 → 全窗）的纯图层几何帧。
 * 两轴按实际矩形宽高缩放，与横屏同窗全屏保持一致的视觉连续性且不逐帧重测播放器。
 */
internal fun resolvePortraitFullscreenEnterFrame(
    inlineBounds: Rect?,
    windowSize: Size,
    progress: Float,
    reducedMotion: Boolean,
): PortraitFullscreenLayerFrame {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p >= 0.999f || inlineBounds == null ||
        inlineBounds.width <= 1f || inlineBounds.height <= 1f ||
        windowSize.width <= 1f || windowSize.height <= 1f
    ) {
        return PortraitFullscreenLayerFrame.Identity
    }
    val startScaleX = inlineBounds.width / windowSize.width
    val startScaleY = inlineBounds.height / windowSize.height
    val targetCenterX = windowSize.width / 2f
    val targetCenterY = windowSize.height / 2f
    val currentCenterX = inlineBounds.center.x + (targetCenterX - inlineBounds.center.x) * p
    val currentCenterY = inlineBounds.center.y + (targetCenterY - inlineBounds.center.y) * p
    val cornerDp = PORTRAIT_FULLSCREEN_CORNER_DP * (1f - p)
    return PortraitFullscreenLayerFrame(
        translationXPx = currentCenterX - targetCenterX,
        translationYPx = currentCenterY - targetCenterY,
        scaleX = startScaleX + (1f - startScaleX) * p,
        scaleY = startScaleY + (1f - startScaleY) * p,
        cornerRadiusDp = cornerDp,
        clip = cornerDp > 0.1f,
    )
}

/**
 * 计算竖屏同窗全屏退场（全窗 → 内联槽位）的纯图层几何帧。
 * 内联播放器以其自身中心为原点，从全窗矩形缩回目标槽位。
 */
internal fun resolvePortraitFullscreenExitFrame(
    inlineBounds: Rect?,
    windowSize: Size,
    progress: Float,
    reducedMotion: Boolean,
): PortraitFullscreenLayerFrame {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p >= 0.999f || inlineBounds == null ||
        inlineBounds.width <= 1f || inlineBounds.height <= 1f ||
        windowSize.width <= 1f || windowSize.height <= 1f
    ) {
        return PortraitFullscreenLayerFrame.Identity
    }
    val startScaleX = windowSize.width / inlineBounds.width
    val startScaleY = windowSize.height / inlineBounds.height
    val startCenterX = windowSize.width / 2f
    val startCenterY = windowSize.height / 2f
    val currentCenterX = startCenterX + (inlineBounds.center.x - startCenterX) * p
    val currentCenterY = startCenterY + (inlineBounds.center.y - startCenterY) * p
    return PortraitFullscreenLayerFrame(
        translationXPx = currentCenterX - inlineBounds.center.x,
        translationYPx = currentCenterY - inlineBounds.center.y,
        scaleX = startScaleX + (1f - startScaleX) * p,
        scaleY = startScaleY + (1f - startScaleY) * p,
        cornerRadiusDp = 0f,
        clip = false,
    )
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

    val isMorphing: Boolean
        get() = direction != PortraitFullscreenMorphDirection.None

    fun beginTransition(): Long = ++transitionGeneration

    fun finishTransition(generation: Long) {
        if (transitionGeneration == generation) {
            direction = PortraitFullscreenMorphDirection.None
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
            )
        PortraitFullscreenLayerPhase.Animated ->
            resolvePortraitFullscreenEnterFrame(
                inlineBounds = state.frozenInlineBounds,
                windowSize = size,
                progress = state.progress.value,
                reducedMotion = false,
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
        shape = RoundedCornerShape(frame.cornerRadiusDp.dp)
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
            )
        PortraitFullscreenLayerPhase.Animated ->
            resolvePortraitFullscreenExitFrame(
                inlineBounds = state.frozenInlineBounds,
                windowSize = state.frozenWindowSize,
                progress = state.progress.value,
                reducedMotion = false,
            )
        PortraitFullscreenLayerPhase.Identity -> PortraitFullscreenLayerFrame.Identity
    }
    transformOrigin = TransformOrigin.Center
    translationX = frame.translationXPx
    translationY = frame.translationYPx
    scaleX = frame.scaleX
    scaleY = frame.scaleY
}
