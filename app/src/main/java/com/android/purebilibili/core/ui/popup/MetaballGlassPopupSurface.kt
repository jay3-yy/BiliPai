package com.android.purebilibili.core.ui.popup

import com.android.purebilibili.core.ui.liquidglass.primitives.drawGlassFrontRim

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import com.android.purebilibili.core.ui.liquidglass.optical.GlassFusionContour
import com.android.purebilibili.core.ui.liquidglass.optical.drawFusionRim
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.blur.ChromeBackdropSource
import com.android.purebilibili.core.ui.liquidglass.optical.UnifiedGlassLensSpec
import com.android.purebilibili.core.ui.liquidglass.optical.unifiedGlassLens
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.drawBackdrop

/**
 * 将弹窗当前帧映射为统一 GPU SDF 折射参数：
 * - 仅在降采样缓冲内执行平滑折射与色散（`maskToShape = false`, `rimHighlightAlpha = 0f`），
 *   避免在 `downscaleFactor > 1` 缓冲上做轮廓裁切或描边产生雾蒙蒙的模糊边缘；
 * - 轮廓裁切、0.7dp 精细描边与阴影统一在全分辨率 1x 矢量层完成。
 */
internal fun resolveMetaballPopupLensSpec(
    frame: AppGlassPopupFrame,
    origin: Offset,
    refractionHeightPx: Float,
    refractionAmountPx: Float,
    shadowBlurPx: Float,
    shadowOffsetYPx: Float,
    isDark: Boolean,
    ownership: Float,
    shouldDrawLens: Boolean,
    qualityTier: GlassQualityTier,
    contour: GlassFusionContour = frame.popupContour(origin),
): UnifiedGlassLensSpec {
    val safeOwnership = ownership.coerceIn(0f, 1f)
    val lensAmount = if (shouldDrawLens && qualityTier.allowsRefraction) {
        refractionAmountPx * (0.25f + 0.75f * (frame.lensProgress ?: frame.materialProgress))
    } else 0f
    val lensHeight = if (lensAmount > 0.01f) refractionHeightPx else 0f
    return UnifiedGlassLensSpec(
        primaryBounds = contour.body,
        primaryRadiusPx = contour.radius,
        refractionHeightPx = lensHeight,
        refractionAmountPx = lensAmount,
        chromaticAberration = if (lensAmount > 0.01f && qualityTier.allowsDispersion) 0.14f else 0f,
        sourceBounds = contour.source,
        sourceRadiusPx = contour.sourceRadius,
        smoothBlendPx = if (contour.source != null) contour.blend else 0f,
        shadowBlurPx = shadowBlurPx,
        shadowOffsetYPx = shadowOffsetYPx,
        shadowAlpha = (if (isDark) 0.28f else 0.14f) * safeOwnership * frame.surfaceAlpha.coerceIn(0f, 1f),
        rimHighlightAlpha = 0f,
        maskToShape = false,
        qualityTier = qualityTier,
        popupContour = contour,
    )
}

/**
 * 独立拆出的同窗弹窗液态玻璃表面：
 * - 全分辨率 1x `PopupSurfaceShape` 承担精确矢量裁切、0.7dp 精细描边与硬件投影，稳态直接使用连续圆角路径；
 * - 模糊与 `unifiedGlassLens` 仅负责光学折射与色散，并通过 [LocalGlassQualityTier] 在绘制阶段 0 重组四档降级。
 */
@Composable
internal fun MetaballGlassPopupSurface(
    backdrop: Backdrop,
    morph: PopupMorphState,
    cornerRadiusPx: Float,
    densityScale: Float,
    isDark: Boolean,
    interactivePanel: Boolean,
    themeFrosted: Boolean,
    surfaceColor: Color,
    blurRadiusPx: Float,
    refractionHeightPx: Float,
    refractionAmountPx: Float,
    shouldDrawLens: Boolean,
    materialBlur: BackdropEffectScope.(Float) -> Unit,
    sourceSnapshotAvailable: () -> Boolean,
    panelSurfaceSource: ChromeBackdropSource?,
    modifier: Modifier = Modifier,
) {
    val qualityTierState = LocalGlassQualityTier.current
    val outlineCache = remember { PopupSurfaceOutlineCache() }
    val shadowBlurPx = 12f * densityScale
    val shadowOffsetYPx = 4f * densityScale

    val materialLayer: GraphicsLayerScope.() -> Unit = remember(morph, cornerRadiusPx, densityScale) {
        { alpha = if (morph.card.isEmpty) 0f else morph.frame(cornerRadiusPx, densityScale).surfaceAlpha }
    }

    val effects = remember(
        materialBlur,
        outlineCache,
        blurRadiusPx,
        refractionHeightPx,
        refractionAmountPx,
        shouldDrawLens,
        isDark,
        interactivePanel,
        themeFrosted,
        morph,
        cornerRadiusPx,
        densityScale,
        sourceSnapshotAvailable,
        qualityTierState,
    ) {
        val block: BackdropEffectScope.() -> Unit = {
            val tier = qualityTierState.value
            val frame = morph.frame(cornerRadiusPx, densityScale)
            if (tier.allowsRealtimeBackdrop && !morph.card.isEmpty && !frame.rect.isEmpty) {
                val origin = glassPopupSurfaceBounds(morph.envelopeCard(), morph.anchor, densityScale).topLeft
                val ownership = popupMaterialOwnership(frame, sourceSnapshotAvailable())
                val spec = resolveMetaballPopupLensSpec(
                    frame = frame,
                    origin = origin,
                    refractionHeightPx = refractionHeightPx,
                    refractionAmountPx = refractionAmountPx,
                    shadowBlurPx = shadowBlurPx,
                    shadowOffsetYPx = shadowOffsetYPx,
                    isDark = isDark,
                    ownership = ownership,
                    shouldDrawLens = shouldDrawLens,
                    qualityTier = tier,
                    contour = outlineCache.geometry(frame, origin),
                )
                // 折射边距先于模糊确定，避免模糊与折射采样边界不一致。
                if (spec.refractionHeightPx > 0f && spec.refractionAmountPx > 0f) {
                    padding = maxOf(padding, spec.refractionAmountPx)
                }
                applyPopupFrost(
                    materialBlur = materialBlur,
                    radiusPx = blurRadiusPx,
                    tier = tier,
                    darkTheme = isDark,
                    neutral = interactivePanel && !themeFrosted,
                    progress = frame.materialProgress,
                )
                if (spec.refractionHeightPx > 0f && spec.refractionAmountPx > 0f) {
                    unifiedGlassLens(spec)
                }
            }
        }
        block
    }

    val onDrawSurface = remember(
        surfaceColor,
        morph,
        cornerRadiusPx,
        densityScale,
        sourceSnapshotAvailable,
        qualityTierState,
    ) {
        val block: DrawScope.() -> Unit = {
            val ownership = popupMaterialOwnership(morph.frame(cornerRadiusPx, densityScale), sourceSnapshotAvailable())
            val baseAlpha = if (qualityTierState.value.allowsRealtimeBackdrop) {
                surfaceColor.alpha
            } else {
                (surfaceColor.alpha + 0.24f).coerceIn(0.75f, 0.95f)
            }
            drawRect(surfaceColor.copy(alpha = baseAlpha * ownership))
        }
        block
    }

    val onDrawRim = remember(
        morph,
        cornerRadiusPx,
        isDark,
        densityScale,
        sourceSnapshotAvailable,
        outlineCache,
        qualityTierState,
    ) {
        val block: DrawScope.() -> Unit = {
            val frame = morph.frame(cornerRadiusPx, densityScale)
            val origin = glassPopupSurfaceBounds(morph.envelopeCard(), morph.anchor, densityScale).topLeft
            val outline = outlineCache.outline(frame, origin, densityScale)
            val ownership = popupMaterialOwnership(frame, sourceSnapshotAvailable())
            drawFusionRim(
                contour = outlineCache.geometry(frame, origin),
                outline = outline,
                dark = isDark,
                opacity = ownership,
                widthPx = 0.7.dp.toPx(),
                quality = qualityTierState.value,
            )
        }
        block
    }

    // 光学范围固定覆盖卡片与源控件；阴影位于裁切之外，材质与 0.7dp 描边严格受 1x 联合轮廓裁切。
    Box(modifier.popupSurfaceEnvelope(morph, densityScale)) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    val frame = morph.frame(cornerRadiusPx, densityScale)
                    alpha = if (morph.card.isEmpty) 0f else frame.surfaceAlpha *
                        popupMaterialOwnership(frame, sourceSnapshotAvailable())
                    clip = false
                    shape = PopupSurfaceShape(
                        outlineCache.outline(
                            frame = frame,
                            origin = glassPopupSurfaceBounds(morph.envelopeCard(), morph.anchor, densityScale).topLeft,
                            density = densityScale,
                        ),
                    )
                    shadowElevation = 12.dp.toPx()
                    ambientShadowColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.14f)
                    spotShadowColor = ambientShadowColor
                },
        )
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    // 仅材质受联合轮廓裁切，避免磨砂、遮色和描边溢出到阴影区域。
                    clip = true
                    shape = PopupSurfaceShape(
                        outlineCache.outline(
                            frame = morph.frame(cornerRadiusPx, densityScale),
                            origin = glassPopupSurfaceBounds(morph.envelopeCard(), morph.anchor, densityScale).topLeft,
                            density = densityScale,
                        ),
                    )
                }
                .then(panelSurfaceSource?.modifier ?: Modifier)
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = {
                        PopupSurfaceShape(
                            outlineCache.outline(
                                frame = morph.frame(cornerRadiusPx, densityScale),
                                origin = glassPopupSurfaceBounds(morph.envelopeCard(), morph.anchor, densityScale).topLeft,
                                density = densityScale,
                            ),
                        )
                    },
                    effects = effects,
                    layerBlock = materialLayer,
                    onDrawSurface = onDrawSurface,
                )
                .drawGlassFrontRim(onDrawRim),
        )
    }
}
