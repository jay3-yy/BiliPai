package com.android.purebilibili.feature.home.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal val CompanionExpandHomeIcon = companionPaneChevron(true)
internal val CompanionCollapseHomeIcon = companionPaneChevron(false)

private fun companionPaneChevron(expand: Boolean): ImageVector = ImageVector.Builder(
    name = if (expand) "ExpandHome" else "CollapseHome",
    defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
).apply {
    path(stroke = SolidColor(Color.Black), strokeLineWidth = 2.2f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
        val stem = if (expand) 8f else 16f
        val tip = if (expand) 16f else 8f
        moveTo(stem, 3f)
        lineTo(tip, 12f)
        lineTo(stem, 21f)
    }
}.build()
