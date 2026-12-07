package com.android.purebilibili.core.ui.motion

/** 经典渐近橡皮筋阻尼系数：起手 0.55x 轻盈跟手，随拉伸加深平滑增阻且永不硬撞墙。 */
const val RUBBER_BAND_COEFFICIENT = 0.55f

/** 反解虚拟拉距时的渐近保护比例，防止浮点贴近上限时出现除零发散。 */
private const val RUBBER_BAND_ASYMPTOTE_CAP_RATIO = 0.999f

data class ElasticPullStep(
    val offsetPx: Float,
    val consumedDragPx: Float,
)

/**
 * 渐近橡皮筋前向映射：
 * `d(x) = (x * c * maxOffset) / (x * c + maxOffset)`
 * 在 `x = 0` 处切线斜率为 `c`，随 `x -> +∞` 严格单调逼近 `maxOffset` 而不硬截断。
 */
fun rubberBandDistance(
    rawDistancePx: Float,
    maxOffsetPx: Float,
    coefficient: Float = RUBBER_BAND_COEFFICIENT,
): Float {
    if (!rawDistancePx.isFinite() || !maxOffsetPx.isFinite() || !coefficient.isFinite()) return 0f
    if (rawDistancePx <= 0f || maxOffsetPx <= 0f || coefficient <= 0f) return 0f
    val scaled = rawDistancePx * coefficient
    return (scaled * maxOffsetPx) / (scaled + maxOffsetPx)
}

/**
 * 渐近橡皮筋精确逆映射：
 * 由当前视觉位移 `offsetPx` 还原对应的虚拟原始拉距 `x`，保证反向回推与正向拉伸 1:1 守恒。
 */
fun inverseRubberBandDistance(
    offsetPx: Float,
    maxOffsetPx: Float,
    coefficient: Float = RUBBER_BAND_COEFFICIENT,
): Float {
    if (!offsetPx.isFinite() || !maxOffsetPx.isFinite() || !coefficient.isFinite()) return 0f
    if (offsetPx <= 0f || maxOffsetPx <= 0f || coefficient <= 0f) return 0f
    val clamped = offsetPx.coerceAtMost(maxOffsetPx * RUBBER_BAND_ASYMPTOTE_CAP_RATIO)
    return (clamped * maxOffsetPx) / (coefficient * (maxOffsetPx - clamped))
}

/**
 * 当前拉伸位移处的瞬时切线斜率 `dd/dx = c * (1 - d / maxOffset)^2`，
 * 用于松手时把手指像素速度按当前张力折算为弹簧初速度。
 */
fun rubberBandSlopeAtOffset(
    offsetPx: Float,
    maxOffsetPx: Float,
    coefficient: Float = RUBBER_BAND_COEFFICIENT,
): Float {
    if (!offsetPx.isFinite() || !maxOffsetPx.isFinite() || !coefficient.isFinite()) return 0f
    if (maxOffsetPx <= 0f || coefficient <= 0f) return 0f
    val remaining = 1f - (offsetPx / maxOffsetPx).coerceIn(0f, 1f)
    return coefficient * remaining * remaining
}

/**
 * 单步增量橡皮筋解算：返回更新后的视觉位移与实际消耗的原始手指位移。
 * 当反向拖动超过已累积的虚拟拉距时，精准消耗完弹性行程后把剩余位移退还给滚动容器。
 */
fun resolveElasticPullStep(
    currentOffset: Float,
    dragDelta: Float,
    maxOffset: Float,
    coefficient: Float = RUBBER_BAND_COEFFICIENT,
): ElasticPullStep {
    if (!maxOffset.isFinite() || maxOffset <= 0f || !coefficient.isFinite() || coefficient <= 0f) {
        return ElasticPullStep(offsetPx = 0f, consumedDragPx = 0f)
    }
    val safeCurrent = if (currentOffset.isFinite()) currentOffset.coerceIn(0f, maxOffset) else 0f
    if (!dragDelta.isFinite() || dragDelta == 0f) {
        return ElasticPullStep(offsetPx = safeCurrent, consumedDragPx = 0f)
    }
    val currentVirtual = inverseRubberBandDistance(safeCurrent, maxOffset, coefficient)
    val nextVirtual = currentVirtual + dragDelta
    if (nextVirtual <= 0f) {
        return ElasticPullStep(
            offsetPx = 0f,
            consumedDragPx = -currentVirtual,
        )
    }
    return ElasticPullStep(
        offsetPx = rubberBandDistance(nextVirtual, maxOffset, coefficient),
        consumedDragPx = dragDelta,
    )
}
