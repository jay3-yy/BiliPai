package com.android.purebilibili.core.ui.liquidglass.physics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/** 单物体体积守恒形变快照（纯值，可在非 UI 线程测试）。 */
data class LiquidBodyTransform(
    val scaleX: Float,
    val scaleY: Float,
    val translationX: Float,
    val translationY: Float,
) {
    val inverseScaleX: Float get() = if (scaleX > 0.001f) 1f / scaleX else 1f
    val inverseScaleY: Float get() = if (scaleY > 0.001f) 1f / scaleY else 1f
}

/**
 * 体积守恒弹性形变公式：
 * 按压时沿主轴放大、拖拽拉扯时按 `1 / sqrt(stretch)` 压扁正交轴，且受最大像素增量限制。
 */
fun resolveLiquidBodyTransform(
    visibleSize: Size,
    pressProgress: Float,
    dragDelta: Offset,
    maxExpansionPx: Float,
    maxDragShiftPx: Float = maxExpansionPx * 0.5f,
): LiquidBodyTransform {
    if (visibleSize.width <= 1f || visibleSize.height <= 1f || pressProgress <= 0.0005f) {
        return LiquidBodyTransform(1f, 1f, 0f, 0f)
    }
    val p = pressProgress.coerceIn(0f, 1.5f)
    val baseScaleX = 1f + (maxExpansionPx * 2f / visibleSize.width) * p
    val baseScaleY = 1f + (maxExpansionPx * 2f / visibleSize.height) * p
    val refSpan = minOf(visibleSize.width, visibleSize.height).coerceAtLeast(24f)
    val normX = (dragDelta.x / (refSpan * 2f)).coerceIn(-0.4f, 0.4f)
    val normY = (dragDelta.y / (refSpan * 2f)).coerceIn(-0.4f, 0.4f)
    val stretchFactorX = (1f + abs(normX) * 0.35f) / sqrt(1f + abs(normY) * 0.35f)
    val stretchFactorY = (1f + abs(normY) * 0.35f) / sqrt(1f + abs(normX) * 0.35f)
    val tx = (dragDelta.x * 0.25f).coerceIn(-maxDragShiftPx, maxDragShiftPx) * p.coerceAtMost(1f)
    val ty = (dragDelta.y * 0.25f).coerceIn(-maxDragShiftPx, maxDragShiftPx) * p.coerceAtMost(1f)
    return LiquidBodyTransform(
        scaleX = (baseScaleX * stretchFactorX).coerceAtLeast(0.5f),
        scaleY = (baseScaleY * stretchFactorY).coerceAtLeast(0.5f),
        translationX = tx,
        translationY = ty,
    )
}

/**
 * 统一单物体弹性状态持有者：
 * 供 `GlassAction`、`GlassValueControl` 与弹窗按钮共享，所有高频动画值仅在 `graphicsLayer` / `draw` 阶段读取。
 */
@Stable
class LiquidBodyState(
    private val scope: CoroutineScope,
    var motionEnabled: Boolean,
    var maxExpansionPx: Float,
    var visibleSizeOverride: Size? = null,
) {
    private val pressAnim = Animatable(0f, visibilityThreshold = 0.001f)
    private val pointerAnim = Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)
    var pressOrigin by mutableStateOf(Offset.Zero)
        private set
    var isElevated by mutableStateOf(false)
        private set
    private var pressJob: Job? = null
    private var pointerJob: Job? = null
    private var releaseJob: Job? = null

    val pressProgress: Float get() = pressAnim.value
    val pointerPosition: Offset get() = pointerAnim.value

    fun onPressStart(position: Offset) {
        pressOrigin = position
        releaseJob?.cancel()
        pressJob?.cancel()
        pointerJob?.cancel()
        if (!motionEnabled) {
            isElevated = false
            pressJob = scope.launch { pressAnim.snapTo(0f) }
            pointerJob = scope.launch { pointerAnim.snapTo(position) }
            return
        }
        isElevated = true
        pressJob = scope.launch { pressAnim.animateTo(1f, LiquidIndicatorMotion.pressSpec()) }
        pointerJob = scope.launch { pointerAnim.snapTo(position) }
    }

    fun onPointerMove(position: Offset) {
        if (!motionEnabled) return
        pointerJob?.cancel()
        pointerJob = scope.launch { pointerAnim.snapTo(position) }
    }

    fun onPressEnd() {
        releaseJob?.cancel()
        pressJob?.cancel()
        pointerJob?.cancel()
        if (!motionEnabled) {
            isElevated = false
            pressJob = scope.launch { pressAnim.snapTo(0f) }
            return
        }
        releaseJob = scope.launch {
            coroutineScope {
                pressJob = launch { pressAnim.animateTo(0f, LiquidIndicatorMotion.pressSpec()) }
                pointerJob = launch {
                    pointerAnim.animateTo(
                        targetValue = pressOrigin,
                        animationSpec = spring(
                            dampingRatio = 0.7f,
                            stiffness = 400f,
                            visibilityThreshold = Offset.VisibilityThreshold,
                        ),
                    )
                }
            }
            isElevated = false
        }
    }

    fun clearElevation() {
        releaseJob?.cancel()
        isElevated = false
    }

    fun resolveTransform(layoutSize: Size): LiquidBodyTransform {
        if (!motionEnabled) return LiquidBodyTransform(1f, 1f, 0f, 0f)
        val effectiveSize = visibleSizeOverride ?: layoutSize
        return resolveLiquidBodyTransform(
            visibleSize = effectiveSize,
            pressProgress = pressAnim.value,
            dragDelta = pointerAnim.value - pressOrigin,
            maxExpansionPx = maxExpansionPx,
        )
    }

    /** 供外层玻璃容器使用；可配合 [LiquidBodyTransform.inverseScaleX]/[inverseScaleY] 对背景采样做逆变换补偿。 */
    val layerBlock: GraphicsLayerScope.() -> Unit = {
        val transform = resolveTransform(size)
        scaleX = transform.scaleX
        scaleY = transform.scaleY
        translationX = transform.translationX
        translationY = transform.translationY
    }
}

@Composable
fun rememberLiquidBodyState(
    motionEnabled: Boolean,
    maxExpansionPx: Float,
    visibleSizeOverride: Size? = null,
): LiquidBodyState {
    val scope = rememberCoroutineScope()
    return remember(scope) {
        LiquidBodyState(
            scope = scope,
            motionEnabled = motionEnabled,
            maxExpansionPx = maxExpansionPx,
            visibleSizeOverride = visibleSizeOverride,
        )
    }.apply {
        this.motionEnabled = motionEnabled
        this.maxExpansionPx = maxExpansionPx
        this.visibleSizeOverride = visibleSizeOverride
    }
}
