package com.android.purebilibili.core.ui.liquidglass.physics

import androidx.compose.runtime.Stable
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * 像素空间拖拽释放落点计算：
 * 先在物理像素坐标上做飞掷投影（`centerPx + velocityPx * t`），再经 [SlotGeometryTable.pxToPosition]
 * 映射回离散索引。这样在「真实变宽槽位」下，跨短标签与长标签的甩动手感保持一致，不会因槽宽差异爆冲。
 */
fun resolvePixelSpaceDragReleaseIndex(
    currentPosition: Float,
    velocityPxPerSecond: Float,
    geometry: SlotGeometryTable,
    flingProjectionSeconds: Float = 0.085f,
    maxReleaseStepCount: Int = 2,
): Int {
    if (geometry.count <= 1) return 0
    val safePosition = currentPosition.coerceIn(0f, geometry.lastIndex.toFloat())
    val baseIndex = safePosition.roundToInt().coerceIn(0, geometry.lastIndex)
    val safeVelocity = if (velocityPxPerSecond.isFinite()) velocityPxPerSecond else 0f
    val currentCenterPx = geometry.indicatorRectAt(safePosition).centerPx
    val projectedCenterPx = currentCenterPx + safeVelocity * flingProjectionSeconds.coerceAtLeast(0f)
    val projectedIndex = geometry.pxToPosition(projectedCenterPx).roundToInt()
    val stepCap = maxReleaseStepCount.coerceAtLeast(1)
    val clampedIndex = if (abs(projectedIndex - baseIndex) > stepCap) {
        baseIndex + (projectedIndex - baseIndex).sign * stepCap
    } else {
        projectedIndex
    }
    return clampedIndex.coerceIn(0, geometry.lastIndex)
}

/**
 * 绝对像素有界横向速度拉伸：
 * 宽胶囊在开启「动态长度」时若按固定比例（如 1.25x）无上限放大，容易冲出采样外溢包络被硬裁切。
 * 本函数同时受比例因子与 [maxAdditionalBloomPx] 绝对像素上限约束。
 */
fun resolveBoundedHorizontalStretchScale(
    capsuleWidthPx: Float,
    baseScaleX: Float,
    velocityPxPerSecond: Float,
    referenceVelocityPxPerSecond: Float,
    maxVelocityScaleRatio: Float = 0.25f,
    maxAdditionalBloomPx: Float = 24f,
): Float {
    if (!capsuleWidthPx.isFinite() || capsuleWidthPx <= 1f) return baseScaleX.coerceAtLeast(1f)
    val safeBase = baseScaleX.coerceAtLeast(1f)
    val safeVel = if (velocityPxPerSecond.isFinite()) abs(velocityPxPerSecond) else 0f
    val safeRef = referenceVelocityPxPerSecond.coerceAtLeast(1f)
    val normalized = (safeVel / safeRef).coerceIn(0f, 1f)
    val ratioExtra = normalized * maxVelocityScaleRatio.coerceAtLeast(0f)
    val desiredTotalScale = safeBase * (1f + ratioExtra)
    val maxScaleByPixels = safeBase + (maxAdditionalBloomPx.coerceAtLeast(0f) * 2f) / capsuleWidthPx
    return min(desiredTotalScale, maxScaleByPixels).coerceAtLeast(1f)
}

/**
 * 拖拽指示器贴近视口边缘时的自动滚动速度比例（-1..1）：
 * 仅由轨道拖拽控制器独占，避免与选中态跟随滚动器竞争。
 */
fun resolveEdgeAutoScrollFraction(
    indicatorCenterInViewportPx: Float,
    viewportWidthPx: Float,
    edgeZonePx: Float,
): Float {
    if (!indicatorCenterInViewportPx.isFinite() || !viewportWidthPx.isFinite() ||
        !edgeZonePx.isFinite() || viewportWidthPx <= 0f || edgeZonePx <= 0f
    ) return 0f
    val zone = min(edgeZonePx, viewportWidthPx * 0.45f)
    return when {
        indicatorCenterInViewportPx < zone ->
            -((zone - indicatorCenterInViewportPx) / zone).coerceIn(0f, 1f)
        indicatorCenterInViewportPx > viewportWidthPx - zone ->
            ((indicatorCenterInViewportPx - (viewportWidthPx - zone)) / zone).coerceIn(0f, 1f)
        else -> 0f
    }
}

/**
 * 跨档单次触觉追踪器：
 * 在拖拽、步进调节或缩放期间，只有真实跨越到新档位时返回 `true`，
 * 在同一档位边界微小抖动时不会重复触发震动。
 */
@Stable
class LiquidTrackHapticTracker(initialIndex: Int = 0) {
    var lastCommittedIndex: Int = initialIndex
        private set
    private var armed = false

    fun begin(currentIndex: Int) {
        lastCommittedIndex = currentIndex
        armed = true
    }

    /** 若跨越至不同于上次提交的合法索引，更新并返回 true。 */
    fun onPositionChanged(candidateIndex: Int, itemCount: Int): Boolean {
        if (!armed || itemCount <= 1) return false
        val safe = candidateIndex.coerceIn(0, itemCount - 1)
        if (safe == lastCommittedIndex) return false
        lastCommittedIndex = safe
        return true
    }

    fun end() {
        armed = false
    }
}
