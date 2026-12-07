package com.android.purebilibili.core.ui

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle

data class DirectionalHairlineAlphas(
    val topAlpha: Float,
    val bottomAlpha: Float,
)

/**
 * 物理 1px 方向性发丝光边透明度策略：
 * 顶边微受光、底边淡隐，按暗/浅色与液态玻璃显式隔离，避免 1.dp 粗灰框割裂表面。
 */
fun resolveDirectionalHairlineAlphas(
    darkTheme: Boolean,
    liquidGlassEnabled: Boolean,
    uiStyle: AppUiStyle,
): DirectionalHairlineAlphas = when {
    liquidGlassEnabled && darkTheme -> DirectionalHairlineAlphas(topAlpha = 0.22f, bottomAlpha = 0.04f)
    liquidGlassEnabled && !darkTheme -> DirectionalHairlineAlphas(topAlpha = 0.42f, bottomAlpha = 0.08f)
    darkTheme && uiStyle == AppUiStyle.MIUIX -> DirectionalHairlineAlphas(topAlpha = 0.12f, bottomAlpha = 0.02f)
    darkTheme -> DirectionalHairlineAlphas(topAlpha = 0.10f, bottomAlpha = 0.02f)
    else -> DirectionalHairlineAlphas(topAlpha = 0.08f, bottomAlpha = 0.03f)
}

/**
 * 在任意轮廓（含 Miuix Squircle 与标准圆角）上绘制物理 1px（[Dp.Hairline]）方向性渐变发丝光边。
 */
@Composable
fun Modifier.appDirectionalHairlineBorder(
    shape: Shape,
    darkTheme: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
    liquidGlassEnabled: Boolean = LocalAppThemeConfig.current.liquidGlassEnabled,
    uiStyle: AppUiStyle = LocalAppUiStyle.current,
): Modifier {
    val alphas = remember(darkTheme, liquidGlassEnabled, uiStyle) {
        resolveDirectionalHairlineAlphas(
            darkTheme = darkTheme,
            liquidGlassEnabled = liquidGlassEnabled,
            uiStyle = uiStyle,
        )
    }
    val tint = if (darkTheme || liquidGlassEnabled) Color.White else MaterialTheme.colorScheme.onSurface
    val brush = remember(tint, alphas) {
        Brush.verticalGradient(
            colors = listOf(
                tint.copy(alpha = alphas.topAlpha),
                tint.copy(alpha = alphas.bottomAlpha),
            ),
        )
    }
    return this.border(width = Dp.Hairline, brush = brush, shape = shape)
}

/** 滚动驱动顶栏底部分界线透明度：顶部静止时为 0f 完全融于画布，滚入内容后在 [fadeRangePx] 内线性浮现。 */
fun resolveScrollHairlineAlpha(
    scrollOffsetPx: Float,
    fadeRangePx: Float,
    maxAlpha: Float,
): Float {
    if (!scrollOffsetPx.isFinite() || !fadeRangePx.isFinite() || !maxAlpha.isFinite()) return 0f
    if (scrollOffsetPx <= 0f || fadeRangePx <= 0f || maxAlpha <= 0f) return 0f
    return (scrollOffsetPx / fadeRangePx).coerceIn(0f, 1f) * maxAlpha.coerceIn(0f, 1f)
}

/** 渐进模糊顶栏开启时保持羽化无硬线；常规/玻璃顶栏按明暗主题解析克制的 1px 分界线最大透明度。 */
fun resolveTopChromeHairlineMaxAlpha(
    darkTheme: Boolean,
    liquidGlassEnabled: Boolean,
    progressiveBlurActive: Boolean,
): Float = when {
    progressiveBlurActive -> 0f
    liquidGlassEnabled && darkTheme -> 0.14f
    liquidGlassEnabled -> 0.10f
    darkTheme -> 0.10f
    else -> 0.08f
}

/**
 * 滚动像素驱动的物理 1px 顶栏底部分界线：
 * 滚动量仅在 `drawWithContent` 阶段读取，零组合期重组。
 */
@Composable
fun Modifier.appScrollDrivenBottomHairline(
    scrollOffsetPxProvider: () -> Float,
    fadeRange: Dp = 16.dp,
    progressiveBlurActive: Boolean = LocalProgressiveTopChromeActive.current,
): Modifier {
    val darkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val liquidGlassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
    val maxAlpha = remember(darkTheme, liquidGlassEnabled, progressiveBlurActive) {
        resolveTopChromeHairlineMaxAlpha(
            darkTheme = darkTheme,
            liquidGlassEnabled = liquidGlassEnabled,
            progressiveBlurActive = progressiveBlurActive,
        )
    }
    if (maxAlpha <= 0f) return this
    val fadeRangePx = with(LocalDensity.current) { fadeRange.toPx() }
    val lineColor = if (darkTheme) Color.White else MaterialTheme.colorScheme.onSurface
    return this.drawWithContent {
        drawContent()
        val alpha = resolveScrollHairlineAlpha(
            scrollOffsetPx = scrollOffsetPxProvider(),
            fadeRangePx = fadeRangePx,
            maxAlpha = maxAlpha,
        )
        if (alpha > 0.002f) {
            val y = size.height - 0.5f
            drawLine(
                color = lineColor.copy(alpha = alpha),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f,
            )
        }
    }
}
