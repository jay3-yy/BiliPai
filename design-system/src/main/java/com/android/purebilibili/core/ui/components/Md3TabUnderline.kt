package com.android.purebilibili.core.ui.components

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/** Positions the line below centered tab content within the available row height. */
fun Density.resolveMd3TabUnderlineTopPx(
    rowHeightPx: Float,
    contentHeightPx: Float,
    indicatorHeightPx: Float,
): Float {
    val contentBottom = (rowHeightPx + contentHeightPx) / 2f
    return minOf(contentBottom + 2.dp.toPx(), (rowHeightPx - indicatorHeightPx).coerceAtLeast(0f))
}
