package com.android.purebilibili.feature.live.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import com.android.purebilibili.data.model.response.LiveMessageMedal
import com.android.purebilibili.feature.live.LiveStatusPalette

private fun liveMedalLabel(medal: LiveMessageMedal): AnnotatedString = buildAnnotatedString {
    append(medal.name)
    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
    append(" ${medal.level}")
    pop()
}

private val medalHorizontalPadding = 6.dp
private val medalVerticalPadding = 3.dp

@Composable
private fun liveMedalTextStyle() =
    MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 10.sp)

@Composable
internal fun rememberLiveMedalSize(medal: LiveMessageMedal, measurer: androidx.compose.ui.text.TextMeasurer): IntSize {
    val density = LocalDensity.current
    val text = remember(medal.name, medal.level) { liveMedalLabel(medal) }
    val style = liveMedalTextStyle()
    val measured = remember(measurer, text, style, density) {
        measurer.measure(text, style = style, softWrap = false, maxLines = 1)
    }
    return with(density) {
        IntSize(
            width = measured.size.width + 2 * medalHorizontalPadding.roundToPx(),
            height = measured.size.height + 2 * medalVerticalPadding.roundToPx(),
        )
    }
}

@Composable
internal fun LiveMedalBadge(medal: LiveMessageMedal, modifier: Modifier = Modifier) {
    val background = if (medal.backgroundColor != 0) Color(medal.backgroundColor) else LiveStatusPalette.MedalFallback
    BasicText(
        text = remember(medal.name, medal.level) { liveMedalLabel(medal) },
        style = liveMedalTextStyle().copy(color = Color(medal.textColor)),
        softWrap = false,
        maxLines = 1,
        modifier = modifier
            .background(background, RoundedCornerShape(4.dp))
            .padding(horizontal = medalHorizontalPadding, vertical = medalVerticalPadding),
    )
}
