package com.android.purebilibili.core.ui.liquidglass.primitives

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.liquidglass.backdrop.AcquireBackdropConsumer
import com.android.purebilibili.core.ui.liquidglass.backdrop.BackdropGraphSource
import com.android.purebilibili.core.ui.liquidglass.backdrop.GlassNestingRole
import com.android.purebilibili.core.ui.liquidglass.backdrop.LocalGlassNestingState
import com.android.purebilibili.core.ui.liquidglass.backdrop.ProvideGlassNestingBoundary
import com.android.purebilibili.core.ui.liquidglass.optical.UnifiedGlassLensSpec
import com.android.purebilibili.core.ui.liquidglass.optical.unifiedGlassLens
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.material.EdgeStrokes
import com.android.purebilibili.core.ui.liquidglass.optical.drawGlassEdgeStroke

/**
 * 在玻璃内容之上绘制纯 `SrcOver` 边缘高光描边，避免通过 `drawBackdrop(onDrawFront = ...)`
 * 触发 `miuix-blur 0.9.5-rc06` 强制分配 `CompositingStrategy.Offscreen` 离屏纹理。
 */
fun Modifier.drawGlassFrontRim(onDrawRim: (DrawScope.() -> Unit)?): Modifier =
    if (onDrawRim == null) this else drawWithContent {
        drawContent()
        onDrawRim()
    }

/**
 * 统一液态玻璃静态/滚动响应壳层原语：
 * - 自动按活跃状态占用 [backdropSource] 引用计数，隐藏或退至 `T0_SAFE` 时停止背景录制；
 * - 嵌套在已有玻璃壳内时以 [GlassNestingRole.SUB_SURFACE] 继承材质，不重复磨砂与边缘折射；
 * - 质量档位通过 [LocalGlassQualityTier] 在绘制阶段动态读取，热降级切换不触发整树重组。
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    backdropSource: BackdropGraphSource? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = Color.Unspecified,
    containerColorProvider: (() -> Color)? = null,
    blurRadius: Dp = 18.dp,
    shellLensHeight: Dp = 0.dp,
    shellLensAmount: Dp = 0.dp,
    rimHighlightAlpha: Float = 0.24f,
    nestingRole: GlassNestingRole = GlassNestingRole.SHELL,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val contour = androidx.compose.runtime.remember(shape) { shape.withGlassCorners() }
    val parentNesting = LocalGlassNestingState.current
    val inheritedSubSurface = nestingRole == GlassNestingRole.SUB_SURFACE ||
        (parentNesting != null && nestingRole == GlassNestingRole.SHELL)
    val qualityTierState = LocalGlassQualityTier.current
    val resolvedBackdrop = backdrop ?: backdropSource?.backdrop ?: parentNesting?.backdrop

    AcquireBackdropConsumer(
        source = backdropSource,
        active = !inheritedSubSurface && resolvedBackdrop != null,
    )

    val surfaceModifier = if (inheritedSubSurface || resolvedBackdrop == null) {
        val baseModifier = modifier.clip(contour)
        val coloredModifier = if (containerColorProvider != null) {
            baseModifier.drawBehind {
                val resolved = containerColorProvider()
                val fallbackAlpha = (resolved.alpha + 0.16f).coerceIn(0.62f, 0.92f)
                drawRect(resolved.copy(alpha = fallbackAlpha))
            }
        } else {
            val fallbackAlpha = (containerColor.alpha + 0.16f).coerceIn(0.62f, 0.92f)
            baseModifier.background(containerColor.copy(alpha = fallbackAlpha), contour)
        }
        coloredModifier.border(0.5.dp, Color.White.copy(alpha = rimHighlightAlpha * 0.65f), contour)
    } else {
        modifier.drawBackdrop(
            backdrop = resolvedBackdrop,
            shape = { contour },
            effects = {
                val tier = qualityTierState.value
                if (!tier.allowsRealtimeBackdrop) return@drawBackdrop
                val effectiveBlur = when (tier) {
                    GlassQualityTier.T3_FULL -> blurRadius.toPx()
                    GlassQualityTier.T2_FAST -> blurRadius.toPx() * 0.9f
                    GlassQualityTier.T1_LIGHT -> blurRadius.toPx() * 0.65f
                    GlassQualityTier.T0_SAFE -> 0f
                }
                val lensActive = shellLensHeight > 0.dp && shellLensAmount > 0.dp && tier.allowsRefraction
                if (lensActive) {
                    padding = maxOf(padding, shellLensAmount.toPx())
                }
                if (effectiveBlur > 0.5f) {
                    blur(effectiveBlur)
                }
                if (lensActive) {
                    unifiedGlassLens(
                        UnifiedGlassLensSpec(
                            primaryBounds = Rect(0f, 0f, size.width, size.height),
                            primaryRadiusPx = size.minDimension * 0.5f,
                            refractionHeightPx = shellLensHeight.toPx(),
                            refractionAmountPx = shellLensAmount.toPx(),
                            rimHighlightAlpha = 0f,
                            maskToShape = false,
                            qualityTier = tier,
                        ),
                    )
                }
            },
            onDrawSurface = {
                val tier = qualityTierState.value
                val resolvedColor = containerColorProvider?.invoke() ?: containerColor
                val alpha = if (tier.allowsRealtimeBackdrop) {
                    resolvedColor.alpha
                } else {
                    (resolvedColor.alpha + 0.24f).coerceIn(0.72f, 0.94f)
                }
                drawRect(resolvedColor.copy(alpha = alpha))
            },
        ).drawGlassFrontRim(
            if (rimHighlightAlpha > 0.001f) {
                { drawGlassEdgeStroke(contour, EdgeStrokes.MiddleLight, rimHighlightAlpha) }
            } else null,
        )
    }

    Box(modifier = surfaceModifier, contentAlignment = contentAlignment) {
        ProvideGlassNestingBoundary(
            enabled = true,
            backdrop = resolvedBackdrop,
            ownsDeformation = false,
            role = if (inheritedSubSurface) GlassNestingRole.SUB_SURFACE else nestingRole,
        ) {
            content()
        }
    }
}
