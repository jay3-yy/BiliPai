package com.android.purebilibili.core.ui.liquidglass.physics

import androidx.compose.runtime.Immutable
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** 轨道槽位宽度策略。 */
enum class SlotWidthMode {
    /** 等宽槽位：用于固定底栏、图标导航、显式 forceEqualWidth 或关闭「动态长度」时。 */
    EQUAL,

    /** 真实变宽槽位：用于纯文字分类栏/分段控件在开启「动态长度」时，按每项内容实测宽度排布。 */
    VARIABLE,
}

/** 轨道内一段水平区间（逻辑像素坐标，不含外层 RTL 翻转）。 */
@Immutable
data class SlotSpanPx(
    val leftPx: Float,
    val widthPx: Float,
) {
    val rightPx: Float get() = leftPx + widthPx
    val centerPx: Float get() = leftPx + widthPx * 0.5f
}

/** 槽位测量基准：明确区分真实显示文案与防抖预留文案，禁止靠宽度动画掩盖异步计数跳变。 */
sealed interface SlotWidthBasis {
    data object ExactLabel : SlotWidthBasis

    data class ReservedLabels(val labels: List<String>) : SlotWidthBasis
}

fun resolveSlotMeasurementLabels(
    displayLabels: List<String>,
    basis: SlotWidthBasis,
): List<String> = when (basis) {
    SlotWidthBasis.ExactLabel -> displayLabels
    is SlotWidthBasis.ReservedLabels ->
        if (basis.labels.size == displayLabels.size) basis.labels else displayLabels
}

/**
 * 不可变轨道几何表，作为「等宽」与「真实变宽」两种动态长度模式的唯一几何真相源：
 * - [slotLeftPx] / [slotWidthPx] 描述每个槽位在轨道内容坐标内的准确位置和宽度；
 * - 外壳总宽 [totalTrackWidthPx] 天然贴合首尾槽位，无需首尾裁壳或负偏移补丁；
 * - 指示器 RenderNode 可按 [maxSlotWidthPx] 固定包络，通过 [indicatorRectAt] 输出实时胶囊几何给 GPU Uniform。
 */
@Immutable
class SlotGeometryTable(
    val mode: SlotWidthMode,
    val slotLeftPx: FloatArray,
    val slotWidthPx: FloatArray,
    val trackHorizontalPaddingPx: Float,
    val totalTrackWidthPx: Float,
    val maxSlotWidthPx: Float,
    val needsHorizontalScroll: Boolean,
    val appliedSlotHorizontalPaddingPx: Float,
) {
    val count: Int get() = slotWidthPx.size
    val lastIndex: Int get() = (count - 1).coerceAtLeast(0)

    fun slotSpan(index: Int): SlotSpanPx {
        if (count == 0) return SlotSpanPx(0f, 0f)
        val safe = index.coerceIn(0, lastIndex)
        return SlotSpanPx(slotLeftPx[safe], slotWidthPx[safe])
    }

    /**
     * 连续索引 [position] -> 指示器逻辑像素区间。
     * - 索引内做中心/左右边线性插值，平滑过渡不同宽度槽位；
     * - 超出 `[0, lastIndex]` 时按端点槽宽线性外推，供边缘橡胶过拖使用。
     */
    fun indicatorRectAt(position: Float): SlotSpanPx {
        if (count == 0) return SlotSpanPx(0f, 0f)
        if (!position.isFinite()) return slotSpan(0)
        if (count == 1) {
            val w = slotWidthPx[0]
            return SlotSpanPx(slotLeftPx[0] + position * w, w)
        }
        if (position <= 0f) {
            val w = slotWidthPx[0]
            return SlotSpanPx(slotLeftPx[0] + position * w, w)
        }
        if (position >= lastIndex) {
            val w = slotWidthPx[lastIndex]
            return SlotSpanPx(slotLeftPx[lastIndex] + (position - lastIndex) * w, w)
        }
        val start = floor(position.toDouble()).toInt().coerceIn(0, lastIndex - 1)
        val end = start + 1
        val fraction = (position - start).coerceIn(0f, 1f)
        val left = slotLeftPx[start] + (slotLeftPx[end] - slotLeftPx[start]) * fraction
        val width = slotWidthPx[start] + (slotWidthPx[end] - slotWidthPx[start]) * fraction
        return SlotSpanPx(left, width)
    }

    /**
     * 物理像素横坐标 [centerXPx]（指示器中心点）-> 连续索引 position。
     * 与 [indicatorRectAt] 互为单调逆映射：在长短悬殊的相邻槽位间拖拽时，手指位移与胶囊中心 1:1 跟手。
     */
    fun pxToPosition(centerXPx: Float): Float {
        if (count <= 1 || !centerXPx.isFinite()) return 0f
        val firstCenter = slotCenter(0)
        if (centerXPx <= firstCenter) {
            val denom = slotWidthPx[0].coerceAtLeast(1f)
            return (centerXPx - firstCenter) / denom
        }
        val lastCenter = slotCenter(lastIndex)
        if (centerXPx >= lastCenter) {
            val denom = slotWidthPx[lastIndex].coerceAtLeast(1f)
            return lastIndex + (centerXPx - lastCenter) / denom
        }
        var low = 0
        var high = lastIndex
        while (low + 1 < high) {
            val mid = (low + high) ushr 1
            if (slotCenter(mid) <= centerXPx) low = mid else high = mid
        }
        val c0 = slotCenter(low)
        val c1 = slotCenter(high)
        val span = (c1 - c0).coerceAtLeast(0.001f)
        return low + ((centerXPx - c0) / span).coerceIn(0f, 1f)
    }

    /** 按物理像素点击坐标查找命中的槽位索引（严格对齐每个可见槽位边界）。 */
    fun hitTestSlotIndex(xPx: Float): Int {
        if (count == 0 || !xPx.isFinite()) return -1
        for (i in 0 until count) {
            val left = slotLeftPx[i]
            val right = left + slotWidthPx[i]
            if (xPx >= left && xPx <= right) return i
        }
        return if (xPx < slotLeftPx[0]) 0 else lastIndex
    }

    /**
     * 胶囊实时像素区间与第 [index] 槽位的重叠比例（0..1）。
     * 用于驱动底层未选中文字的淡出，避免变宽相邻标签交界处出现双层文字重影。
     */
    fun overlapCoverage(index: Int, indicatorLeftPx: Float, indicatorRightPx: Float): Float {
        if (index !in 0 until count) return 0f
        val slotLeft = slotLeftPx[index]
        val slotWidth = slotWidthPx[index]
        if (slotWidth <= 0.001f) return 0f
        val slotRight = slotLeft + slotWidth
        val overlap = (min(slotRight, indicatorRightPx) - max(slotLeft, indicatorLeftPx))
            .coerceAtLeast(0f)
        return (overlap / slotWidth).coerceIn(0f, 1f)
    }

    /**
     * 模式热切换、字号变化、点击或键盘焦点移动后，计算使目标项完整可见的最小滚动偏移。
     */
    fun reconcileScrollOffsetPx(
        targetIndex: Int,
        viewportWidthPx: Float,
        currentScrollPx: Float,
        edgePaddingPx: Float = 0f,
    ): Float {
        if (!needsHorizontalScroll || count == 0 || viewportWidthPx <= 0f) return 0f
        val maxScroll = (totalTrackWidthPx - viewportWidthPx).coerceAtLeast(0f)
        val clampedCurrent = currentScrollPx.coerceIn(0f, maxScroll)
        val span = slotSpan(targetIndex)
        val safeEdge = edgePaddingPx.coerceIn(0f, viewportWidthPx * 0.25f)
        val desiredLeft = (span.leftPx - safeEdge).coerceAtLeast(0f)
        val desiredRight = (span.rightPx + safeEdge).coerceAtMost(totalTrackWidthPx)
        return when {
            desiredLeft < clampedCurrent -> desiredLeft.coerceIn(0f, maxScroll)
            desiredRight > clampedCurrent + viewportWidthPx ->
                (desiredRight - viewportWidthPx).coerceIn(0f, maxScroll)
            else -> clampedCurrent
        }
    }

    /** 逻辑坐标转视觉坐标（支持 RTL 布局）。 */
    fun toVisualLeftPx(logicalLeftPx: Float, itemWidthPx: Float, isLtr: Boolean): Float =
        if (isLtr) logicalLeftPx else (totalTrackWidthPx - logicalLeftPx - itemWidthPx)

    private fun slotCenter(index: Int): Float = slotLeftPx[index] + slotWidthPx[index] * 0.5f

    companion object {
        val Empty = SlotGeometryTable(
            mode = SlotWidthMode.EQUAL,
            slotLeftPx = FloatArray(0),
            slotWidthPx = FloatArray(0),
            trackHorizontalPaddingPx = 0f,
            totalTrackWidthPx = 0f,
            maxSlotWidthPx = 0f,
            needsHorizontalScroll = false,
            appliedSlotHorizontalPaddingPx = 0f,
        )
    }
}

/**
 * 构建轨道几何表：
 * - [SlotWidthMode.VARIABLE]：保留每个标签自身的内容宽度（满足 [minSlotWidthPx] 下限）；
 *   若超出 [availableWidthPx] 且允许紧凑收缩，先将内边距收敛到 [compactSlotHorizontalPaddingPx]；
 *   仍超出则切入可滚动轨道（`needsHorizontalScroll = true`）。
 * - [SlotWidthMode.EQUAL]：取最宽槽或视口均分宽，保持传统等宽布局；超出时尝试紧凑收缩再滚动。
 */
fun buildSlotGeometryTable(
    mode: SlotWidthMode,
    measuredContentWidthsPx: List<Float>,
    preferredSlotHorizontalPaddingPx: Float,
    compactSlotHorizontalPaddingPx: Float,
    trackHorizontalPaddingPx: Float,
    minSlotWidthPx: Float,
    availableWidthPx: Float,
    fillAvailableWidthWhenFitting: Boolean = false,
    allowScroll: Boolean = true,
): SlotGeometryTable {
    val count = measuredContentWidthsPx.size
    if (count == 0) return SlotGeometryTable.Empty

    val safeTrackPadding = trackHorizontalPaddingPx.coerceAtLeast(0f)
    val safePreferredPadding = preferredSlotHorizontalPaddingPx.coerceAtLeast(0f)
    val safeCompactPadding = min(safePreferredPadding, compactSlotHorizontalPaddingPx.coerceAtLeast(0f))
    val safeMinSlot = minSlotWidthPx.coerceAtLeast(1f)
    val hasBoundedWidth = availableWidthPx.isFinite() && availableWidthPx > 0f
    val availableTrackPx = if (hasBoundedWidth) {
        (availableWidthPx - safeTrackPadding * 2f).coerceAtLeast(0f)
    } else {
        Float.POSITIVE_INFINITY
    }

    return when (mode) {
        SlotWidthMode.VARIABLE -> buildVariableSlotGeometry(
            measuredContentWidthsPx = measuredContentWidthsPx,
            preferredPaddingPx = safePreferredPadding,
            compactPaddingPx = safeCompactPadding,
            trackPaddingPx = safeTrackPadding,
            minSlotWidthPx = safeMinSlot,
            availableTrackPx = availableTrackPx,
            hasBoundedWidth = hasBoundedWidth,
            allowScroll = allowScroll,
        )
        SlotWidthMode.EQUAL -> buildEqualSlotGeometry(
            measuredContentWidthsPx = measuredContentWidthsPx,
            preferredPaddingPx = safePreferredPadding,
            compactPaddingPx = safeCompactPadding,
            trackPaddingPx = safeTrackPadding,
            minSlotWidthPx = safeMinSlot,
            availableTrackPx = availableTrackPx,
            hasBoundedWidth = hasBoundedWidth,
            fillAvailableWidthWhenFitting = fillAvailableWidthWhenFitting,
            allowScroll = allowScroll,
        )
    }
}

private fun buildVariableSlotGeometry(
    measuredContentWidthsPx: List<Float>,
    preferredPaddingPx: Float,
    compactPaddingPx: Float,
    trackPaddingPx: Float,
    minSlotWidthPx: Float,
    availableTrackPx: Float,
    hasBoundedWidth: Boolean,
    allowScroll: Boolean,
): SlotGeometryTable {
    val count = measuredContentWidthsPx.size
    val preferredWidths = FloatArray(count) { i ->
        max(minSlotWidthPx, measuredContentWidthsPx[i].coerceAtLeast(0f) + preferredPaddingPx * 2f)
    }
    val preferredSum = preferredWidths.sum()

    if (!hasBoundedWidth || preferredSum <= availableTrackPx + 0.5f) {
        return packSlots(
            mode = SlotWidthMode.VARIABLE,
            widths = preferredWidths,
            trackPaddingPx = trackPaddingPx,
            needsScroll = false,
            appliedPaddingPx = preferredPaddingPx,
        )
    }

    val compactWidths = FloatArray(count) { i ->
        max(minSlotWidthPx, measuredContentWidthsPx[i].coerceAtLeast(0f) + compactPaddingPx * 2f)
    }
    val compactSum = compactWidths.sum()
    if (compactSum <= availableTrackPx + 0.5f) {
        // 在安全范围内线性回补内边距，充分利用可用宽度而无需进入横向滚动。
        val slackPerSlot = (availableTrackPx - compactSum) / count
        val extraPaddingPerSide = min(
            preferredPaddingPx - compactPaddingPx,
            (slackPerSlot * 0.5f).coerceAtLeast(0f),
        )
        val fittedPadding = compactPaddingPx + extraPaddingPerSide
        val fittedWidths = FloatArray(count) { i ->
            max(minSlotWidthPx, measuredContentWidthsPx[i].coerceAtLeast(0f) + fittedPadding * 2f)
        }
        return packSlots(
            mode = SlotWidthMode.VARIABLE,
            widths = fittedWidths,
            trackPaddingPx = trackPaddingPx,
            needsScroll = false,
            appliedPaddingPx = fittedPadding,
        )
    }

    if (!allowScroll && availableTrackPx > 0f) {
        // 禁止滚动时按比例温和压缩，仍遵守最小槽宽保护不压扁成零。
        val scale = (availableTrackPx / compactSum.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val squeezed = FloatArray(count) { i -> max(1f, compactWidths[i] * scale) }
        return packSlots(
            mode = SlotWidthMode.VARIABLE,
            widths = squeezed,
            trackPaddingPx = trackPaddingPx,
            needsScroll = false,
            appliedPaddingPx = compactPaddingPx,
        )
    }

    return packSlots(
        mode = SlotWidthMode.VARIABLE,
        widths = preferredWidths,
        trackPaddingPx = trackPaddingPx,
        needsScroll = true,
        appliedPaddingPx = preferredPaddingPx,
    )
}

private fun buildEqualSlotGeometry(
    measuredContentWidthsPx: List<Float>,
    preferredPaddingPx: Float,
    compactPaddingPx: Float,
    trackPaddingPx: Float,
    minSlotWidthPx: Float,
    availableTrackPx: Float,
    hasBoundedWidth: Boolean,
    fillAvailableWidthWhenFitting: Boolean,
    allowScroll: Boolean,
): SlotGeometryTable {
    val count = measuredContentWidthsPx.size
    val maxContentPx = measuredContentWidthsPx.maxOf { it.coerceAtLeast(0f) }
    val preferredSlot = max(minSlotWidthPx, maxContentPx + preferredPaddingPx * 2f)
    val preferredTotal = preferredSlot * count

    if (!hasBoundedWidth || preferredTotal <= availableTrackPx + 0.5f) {
        val slot = if (hasBoundedWidth && fillAvailableWidthWhenFitting) {
            max(preferredSlot, availableTrackPx / count)
        } else {
            preferredSlot
        }
        return packSlots(
            mode = SlotWidthMode.EQUAL,
            widths = FloatArray(count) { slot },
            trackPaddingPx = trackPaddingPx,
            needsScroll = false,
            appliedPaddingPx = preferredPaddingPx,
        )
    }

    val compactSlot = max(minSlotWidthPx, maxContentPx + compactPaddingPx * 2f)
    if (compactSlot * count <= availableTrackPx + 0.5f) {
        val fittedSlot = min(preferredSlot, availableTrackPx / count)
        val fittedPadding = (preferredPaddingPx - (preferredSlot - fittedSlot) * 0.5f)
            .coerceIn(compactPaddingPx, preferredPaddingPx)
        return packSlots(
            mode = SlotWidthMode.EQUAL,
            widths = FloatArray(count) { fittedSlot },
            trackPaddingPx = trackPaddingPx,
            needsScroll = false,
            appliedPaddingPx = fittedPadding,
        )
    }

    if (!allowScroll && availableTrackPx > 0f) {
        val equalSlot = (availableTrackPx / count).coerceAtLeast(1f)
        return packSlots(
            mode = SlotWidthMode.EQUAL,
            widths = FloatArray(count) { equalSlot },
            trackPaddingPx = trackPaddingPx,
            needsScroll = false,
            appliedPaddingPx = compactPaddingPx,
        )
    }

    // 滚动等宽轨道优先按整数个完整槽位收口视口，避免右侧露半个标签。
    val visibleSlots = floor((availableTrackPx / preferredSlot.coerceAtLeast(1f)).toDouble()).toInt()
    val maxSnappedSlots = (count - 1).coerceAtLeast(1)
    val snappedSlot = if (visibleSlots >= 2) {
        max(preferredSlot, availableTrackPx / min(visibleSlots, maxSnappedSlots))
    } else {
        compactSlot
    }
    return packSlots(
        mode = SlotWidthMode.EQUAL,
        widths = FloatArray(count) { snappedSlot },
        trackPaddingPx = trackPaddingPx,
        needsScroll = true,
        appliedPaddingPx = if (visibleSlots >= 2) preferredPaddingPx else compactPaddingPx,
    )
}

private fun packSlots(
    mode: SlotWidthMode,
    widths: FloatArray,
    trackPaddingPx: Float,
    needsScroll: Boolean,
    appliedPaddingPx: Float,
): SlotGeometryTable {
    val count = widths.size
    val lefts = FloatArray(count)
    var cursor = trackPaddingPx
    var maxSlot = 0f
    for (i in 0 until count) {
        lefts[i] = cursor
        val w = widths[i]
        cursor += w
        if (w > maxSlot) maxSlot = w
    }
    val totalTrackWidth = ceil((cursor + trackPaddingPx).toDouble()).toFloat()
    return SlotGeometryTable(
        mode = mode,
        slotLeftPx = lefts,
        slotWidthPx = widths,
        trackHorizontalPaddingPx = trackPaddingPx,
        totalTrackWidthPx = totalTrackWidth,
        maxSlotWidthPx = maxSlot,
        needsHorizontalScroll = needsScroll,
        appliedSlotHorizontalPaddingPx = appliedPaddingPx,
    )
}
