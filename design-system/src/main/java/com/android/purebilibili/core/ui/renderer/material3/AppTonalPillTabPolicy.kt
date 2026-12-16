package com.android.purebilibili.core.ui.renderer.material3

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * PiliPlus 式 tonal 胶囊 Tab 行的几何策略。
 * 规格:secondaryContainer 胶囊、20dp 圆角、13sp 标签，
 * 可见背景与点击布局共用边界，无额外触控扩展。
 */
fun resolveTonalPillTabDefaultLabelFontSize(): TextUnit = 13.sp

fun resolveTonalPillTabCornerRadius(): Dp = 20.dp

fun resolveTonalPillTabItemHorizontalPadding(): Dp = 12.dp

fun resolveTonalPillTabDefaultHeight(): Dp = 40.dp

internal data class TonalPillTabLayout(
    val itemWidth: Dp,
    val contentWidth: Dp,
    val scrollable: Boolean,
)

internal fun resolveTonalPillTabLayout(
    optionCount: Int,
    maxWidth: Dp,
    containerHorizontalPadding: Dp,
    fixedItemWidth: Dp?,
    measuredItemWidths: List<Dp>,
    requestedScrollable: Boolean,
): TonalPillTabLayout {
    if (optionCount <= 0) return TonalPillTabLayout(0.dp, 0.dp, false)
    val horizontalPadding = minOf(containerHorizontalPadding, maxWidth / 2)
    val requiredItemWidth = measuredItemWidths.maxOrNull() ?: 0.dp
    val availableItemWidth = fixedItemWidth ?: if (maxWidth.value.isFinite()) {
        ((maxWidth - horizontalPadding * 2) / optionCount).coerceAtLeast(0.dp)
    } else {
        requiredItemWidth
    }
    val itemWidth = maxOf(availableItemWidth, requiredItemWidth)
    val contentWidth = itemWidth * optionCount + horizontalPadding * 2
    return TonalPillTabLayout(
        itemWidth = itemWidth,
        contentWidth = contentWidth,
        scrollable = requestedScrollable || contentWidth > maxWidth,
    )
}
