package com.android.purebilibili.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.motion.softLandingSpring
import kotlin.math.roundToInt

enum class AppSplitAxis {
    Horizontal,
    Vertical,
}

@Composable
fun AppAdaptiveSplitLayout(
    useSplitLayout: Boolean,
    primaryContent: @Composable () -> Unit,
    secondaryContent: @Composable () -> Unit,
    primaryRatio: Float = 0.65f,
    splitAxis: AppSplitAxis = AppSplitAxis.Horizontal,
    dividerSize: androidx.compose.ui.unit.Dp = 1.dp,
    modifier: Modifier = Modifier,
) {
    val safePrimaryRatio = primaryRatio.coerceIn(0.05f, 0.95f)
    val animateRatio = !LocalSystemReduceMotion.current &&
        LocalAppThemeConfig.current.uiEntranceAnimationEnabled
    val animatedPrimaryRatioState = animateFloatAsState(
        targetValue = safePrimaryRatio,
        animationSpec = if (animateRatio) softLandingSpring() else snap(),
        label = "app_split_primary_ratio",
    )
    if (!useSplitLayout) {
        Box(modifier = modifier.fillMaxSize()) { primaryContent() }
        return
    }

    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            Box { primaryContent() }
            Spacer(modifier = Modifier.background(dividerColor))
            Box { secondaryContent() }
        },
    ) { measurables, constraints ->
        val ratio = animatedPrimaryRatioState.value.coerceIn(0.05f, 0.95f)
        val dividerPx = dividerSize.roundToPx().coerceAtLeast(0)
        if (splitAxis == AppSplitAxis.Vertical) {
            val totalHeight = constraints.maxHeight
            val width = constraints.maxWidth
            val effectiveDivider = dividerPx.coerceAtMost(totalHeight)
            val available = (totalHeight - effectiveDivider).coerceAtLeast(0)
            val primaryHeight = (available * ratio).roundToInt().coerceIn(0, available)
            val secondaryHeight = (available - primaryHeight).coerceAtLeast(0)
            val primaryPlaceable = measurables[0].measure(Constraints.fixed(width, primaryHeight))
            val dividerPlaceable = measurables[1].measure(Constraints.fixed(width, effectiveDivider))
            val secondaryPlaceable = measurables[2].measure(Constraints.fixed(width, secondaryHeight))
            layout(width, totalHeight) {
                primaryPlaceable.placeRelative(0, 0)
                dividerPlaceable.placeRelative(0, primaryHeight)
                secondaryPlaceable.placeRelative(0, primaryHeight + effectiveDivider)
            }
        } else {
            val totalWidth = constraints.maxWidth
            val height = constraints.maxHeight
            val effectiveDivider = dividerPx.coerceAtMost(totalWidth)
            val available = (totalWidth - effectiveDivider).coerceAtLeast(0)
            val primaryWidth = (available * ratio).roundToInt().coerceIn(0, available)
            val secondaryWidth = (available - primaryWidth).coerceAtLeast(0)
            val primaryPlaceable = measurables[0].measure(Constraints.fixed(primaryWidth, height))
            val dividerPlaceable = measurables[1].measure(Constraints.fixed(effectiveDivider, height))
            val secondaryPlaceable = measurables[2].measure(Constraints.fixed(secondaryWidth, height))
            layout(totalWidth, height) {
                primaryPlaceable.placeRelative(0, 0)
                dividerPlaceable.placeRelative(primaryWidth, 0)
                secondaryPlaceable.placeRelative(primaryWidth + effectiveDivider, 0)
            }
        }
    }
}
