package com.android.purebilibili.feature.home.components.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.MediaContrastPalette
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

/** 时长按实际宽度预留空间，窄卡片把统计移到时长上方。 */
@Composable
internal fun VideoCardCoverMetadataLayout(
    durationAtEnd: Boolean,
    modifier: Modifier = Modifier,
    stats: @Composable () -> Unit,
    duration: @Composable () -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            Box { stats() }
            Box { duration() }
        },
    ) { measurables, constraints ->
        val spacing = 6.dp.roundToPx()
        val durationPlaceable = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val hasDuration = durationPlaceable.width > 0
        val statsWidth = if (!hasDuration) constraints.maxWidth else {
            (constraints.maxWidth - spacing - durationPlaceable.width).coerceAtLeast(0)
        }
        val stack = hasDuration &&
            measurables[0].maxIntrinsicWidth(constraints.maxHeight) > statsWidth
        val statsHeight = if (stack && constraints.hasBoundedHeight) {
            constraints.maxHeight - durationPlaceable.height
        } else {
            constraints.maxHeight
        }
        val statsPlaceable = measurables[0].measure(
            constraints.copy(
                minWidth = 0,
                minHeight = 0,
                maxWidth = if (stack) constraints.maxWidth else statsWidth,
                maxHeight = statsHeight,
            ),
        )
        val height = if (stack) statsPlaceable.height + durationPlaceable.height
            else maxOf(statsPlaceable.height, durationPlaceable.height)
        layout(constraints.maxWidth, constraints.constrainHeight(height)) {
            statsPlaceable.placeRelative(0, if (stack) 0 else (height - statsPlaceable.height) / 2)
            durationPlaceable.placeRelative(
                x = when {
                    durationAtEnd -> constraints.maxWidth - durationPlaceable.width
                    stack || statsPlaceable.width == 0 -> 0
                    else -> statsPlaceable.width + spacing
                },
                y = if (stack) statsPlaceable.height else (height - durationPlaceable.height) / 2,
            )
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun VideoCardCoverStatsRow(content: @Composable () -> Unit) {
    FlowRow(
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro),
        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Micro),
    ) {
        content()
    }
}

@Composable
internal fun VideoCardCoverStatLabel(
    icon: ImageVector,
    text: String,
    textStyle: TextStyle,
    alpha: Float,
) {
    AppIcon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(AppSpacingTokens.Small + AppSpacingTokens.Micro),
        tint = MediaContrastPalette.Foreground.copy(alpha = alpha),
    )
    AppText(
        text = text,
        color = MediaContrastPalette.Foreground.copy(alpha = alpha),
        fontSize = MaterialTheme.typography.labelSmall.fontSize,
        fontWeight = FontWeight.Medium,
        style = textStyle,
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
internal fun PersonalVideoCardCoverMetadata(
    playText: String,
    danmakuText: String,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    duration: @Composable () -> Unit,
) {
    VideoCardCoverMetadataLayout(
        durationAtEnd = true,
        modifier = modifier,
        stats = {
            if (playText.isNotEmpty() || danmakuText.isNotEmpty()) {
                HorizontalVideoStatRow(
                    playText = playText,
                    danmakuText = danmakuText,
                    contentColor = MediaContrastPalette.Foreground,
                    textStyle = textStyle,
                )
            }
        },
        duration = duration,
    )
}
