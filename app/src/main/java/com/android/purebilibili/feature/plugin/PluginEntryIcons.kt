package com.android.purebilibili.feature.plugin

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal val SponsorBlockEntryIcon: ImageVector = ImageVector.Builder(
    name = "SponsorBlockParachute",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.75f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(3f, 11f)
        curveTo(3.5f, 6.25f, 7.25f, 3f, 12f, 3f)
        curveTo(16.75f, 3f, 20.5f, 6.25f, 21f, 11f)
        close()

        moveTo(8.5f, 11f)
        curveTo(8.5f, 7.5f, 10f, 4.5f, 12f, 3f)
        curveTo(14f, 4.5f, 15.5f, 7.5f, 15.5f, 11f)

        moveTo(3f, 11f)
        lineTo(12f, 18f)
        lineTo(21f, 11f)

        moveTo(8.5f, 21f)
        horizontalLineTo(15.5f)
    }
}.build()

internal val ContentFilterEntryIcon: ImageVector = ImageVector.Builder(
    name = "ContentFilterCard",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.75f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(17f, 7.5f)
        verticalLineTo(5f)
        quadTo(17f, 3.5f, 15.5f, 3.5f)
        horizontalLineTo(5f)
        quadTo(3.5f, 3.5f, 3.5f, 5f)
        verticalLineTo(17.5f)
        quadTo(3.5f, 19f, 5f, 19f)
        horizontalLineTo(10.5f)

        moveTo(7f, 7.5f)
        horizontalLineTo(13.5f)
        moveTo(7f, 12f)
        horizontalLineTo(8f)

        moveTo(11.5f, 11f)
        horizontalLineTo(21f)
        verticalLineTo(13.25f)
        lineTo(17.5f, 17f)
        verticalLineTo(19.75f)
        lineTo(15f, 21f)
        verticalLineTo(17f)
        lineTo(11.5f, 13.25f)
        close()
    }
}.build()
