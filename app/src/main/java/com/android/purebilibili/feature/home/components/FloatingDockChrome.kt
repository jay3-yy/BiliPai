// Shared BiliPai liquid-glass dock shell + moving indicator (theme-independent chrome).
// Used by FloatingBottomBar (bottom) and home top tabs so both share one material stack —
// no legacy backdrop / BottomBarGlassMaterialPreset / LiquidIndicator mix-ins.
package com.android.purebilibili.feature.home.components

import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import com.android.purebilibili.core.ui.liquidglass.primitives.drawGlassFrontRim

import com.android.purebilibili.core.ui.animation.rememberLiquidIndicatorWobble
import com.android.purebilibili.core.ui.animation.liquidWobbleScaleX
import com.android.purebilibili.core.ui.animation.liquidWobbleScaleY

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import com.android.purebilibili.core.ui.AppSurfaceTokens
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import kotlin.math.abs
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.android.purebilibili.feature.home.components.liquid.InnerShadow
import com.android.purebilibili.feature.home.components.liquid.innerShadow
import com.android.purebilibili.feature.home.components.liquid.lens
import com.android.purebilibili.feature.home.components.liquid.vibrancy
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.material.EdgeLightSource
import top.yukonga.miuix.kmp.material.EdgePeak
import top.yukonga.miuix.kmp.material.EdgeStroke
import com.android.purebilibili.core.ui.liquidglass.optical.drawGlassEdgeStroke
import dev.chrisbanes.haze.HazeState
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.adaptive.MotionTier

private val iosIndicatorSpecular = EdgeStroke(
    width = 1.dp,
    bevel = 2.dp,
    color = Color.White.copy(alpha = 0.12f),
    primary = EdgeLightSource(0.5f, -0.3f, -0.05f),
    secondary = EdgeLightSource(0.5f, 0.8f, -0.5f, intensity = 0.4f),
    peak = EdgePeak.Dual,
)

private const val LIGHT_REF_X = 0.5f
private const val LIGHT_REF_Y = 0.7f

@Composable
internal fun rememberBiliPaiGravityHighlight(
    base: EdgeStroke = iosIndicatorSpecular,
    extraDegrees: Float = 0f,
    width: Dp = base.width,
    active: Boolean,
): State<EdgeStroke> {
    val highlightSector = rememberSharedGlassHighlightSector(active)
    return remember(base, extraDegrees, highlightSector, width) {
        derivedStateOf {
            val angleRadians = (highlightSector.value * GRAVITY_HIGHLIGHT_QUANTIZE_DEGREES + extraDegrees) *
                PI / 180.0
            base.copy(
                width = width,
                primary = base.primary.copy(
                    x = LIGHT_REF_X + cos(angleRadians).toFloat(),
                    y = LIGHT_REF_Y + sin(angleRadians).toFloat(),
                ),
            )
        }
    }
}

/**
 * Outer floating dock shell — BiliPai FloatingBottomBar base layer:
 * dropShadow + tuning-driven vibrancy / blur / lens + gravity highlight.
 */
@Composable
internal fun Modifier.biliPaiFloatingDockShell(
    backdrop: Backdrop?,
    containerColor: Color,
    pressProgress: Float,
    panelOffsetPx: Float = 0f,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
    blurEnabled: Boolean = false,
    hazeState: HazeState? = null,
    motionTier: MotionTier = MotionTier.Normal,
    isTransitionRunning: Boolean = false,
    forceLowBlurBudget: Boolean = false,
    drawLens: Boolean = true,
    lensIntensity: Float = 1f,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
    interactionLayerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    interactionState: com.android.purebilibili.core.ui.components.AppElasticPressState? = null,
    tint: Color = Color.Unspecified,
    darkTheme: Boolean? = null,
    // Opt-in for surfaces following an already animated theme palette. Keep the
    // native/default dock's existing black/white material unchanged.
    readabilitySurfaceColor: Color = Color.Unspecified,
): Modifier {
    val isDark = darkTheme ?: com.android.purebilibili.core.ui.isAppInDarkTheme()
    val density = LocalDensity.current
    val materialBlur = rememberMaterialBackdropBlur(liquidGlassTuning)
    // 玻璃专属：嵌套外壳采样最近的材质层，原生磨砂路径继续使用调用方的背景。
    val glassEnabled = enabled && com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    val parentGlass = com.android.purebilibili.core.ui.blur.LocalAppGlassContainer.current
        .takeIf { glassEnabled }
    val samplingBackdrop = (if (parentGlass != null) parentGlass.backdrop else backdrop)?.let {
        com.android.purebilibili.core.ui.blur.rememberContinuousBackdrop(it)
    }
    val shellShape = remember(shape, glassEnabled) {
        if (glassEnabled) shape.withGlassCorners() else shape
    }
    val shapeBlock = remember(shellShape) { { shellShape } }
    val baseModifier = this
        .graphicsLayer { translationX = panelOffsetPx }
        .dropShadow(
            shape = shellShape,
            shadow = Shadow(
                radius = 10.dp,
                color = Color.Black,
                alpha = if (isDark) 0.2f else 0.1f,
            ),
        )

    if (enabled && samplingBackdrop != null) {
        val glassQualityTier = com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier.current
        val homeFeedScrolling = com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress.current
        val gravityGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
        val surfaceColor = containerColor.copy(alpha = liquidGlassTuning.surfaceAlpha)
        val readabilityScrimColor = if (readabilitySurfaceColor != Color.Unspecified) {
            readabilitySurfaceColor
        } else if (isDark) Color.Black else Color.White
        val resolvedLensIntensity = lensIntensity.coerceIn(0f, 1f) *
            liquidGlassTuning.contentDistortionScale.coerceIn(0f, 1.8f)
        val shouldDrawLens = parentGlass == null && drawLens && resolvedLensIntensity > 0.001f
        val baseHighlight = rememberBiliPaiGravityHighlight(
            extraDegrees = -45f,
            active = shouldDrawLens && gravityGate.active,
        )
        val refractionHeightDp = liquidGlassTuning.refractionHeight * resolvedLensIntensity
        val refractionAmountDp = liquidGlassTuning.refractionAmount * resolvedLensIntensity
        val effectPaddingDp = resolveFloatingDockEffectPaddingDp(
            refractionAmountDp = refractionAmountDp,
            pressBloomDp = MIUIX_UPSTREAM_DOCK_PRESS_BLOOM_DP,
        )
        val blurRadiusPx = with(density) {
            if (parentGlass == null) liquidGlassTuning.backdropBlurRadius.dp.toPx() else 0f
        }
        val refractionHeightPx = with(density) { refractionHeightDp.dp.toPx() }
        val refractionAmountPx = with(density) { refractionAmountDp.dp.toPx() }
        val effectPaddingPx = with(density) { effectPaddingDp.dp.toPx() }
        val highlightAlpha = if (shouldDrawLens) {
            (0.75f * resolvedLensIntensity).coerceIn(0f, 1f)
        } else {
            0f
        }
        val scrimAlpha = liquidGlassTuning.contentReadabilityScrimAlpha
        val effects = rememberFloatingDockBackdropEffects(
            blurRadiusPx = blurRadiusPx,
            saturation = if (parentGlass == null) liquidGlassTuning.saturation else 1f,
            shouldDrawLens = shouldDrawLens,
            refractionHeightPx = refractionHeightPx,
            refractionAmountPx = refractionAmountPx,
            chromaticAberration = liquidGlassTuning.shellChromaticAberrationAmount,
            effectPaddingPx = effectPaddingPx,
            materialBlur = materialBlur,
            glassQualityTier = glassQualityTier,
            isScrollingState = homeFeedScrolling,
        )
        val drawRim = remember(baseHighlight, highlightAlpha, shapeBlock) {
            val block: DrawScope.() -> Unit = {
                if (highlightAlpha > 0f) drawGlassEdgeStroke(shapeBlock(), baseHighlight.value, highlightAlpha)
            }
            block
        }
        val inheritDeformation = parentGlass?.ownsDeformation == true
        val layerBlock = remember(pressProgress, inheritDeformation) {
            val block: GraphicsLayerScope.() -> Unit = {
                val width = size.width.coerceAtLeast(1f)
                val s = if (inheritDeformation) 1f else lerp(1f, 1f + 16.dp.toPx() / width, pressProgress)
                scaleX = s
                scaleY = s
            }
            block
        }
        val onDrawSurface = remember(surfaceColor, readabilityScrimColor, scrimAlpha, interactionState, tint) {
            val block: DrawScope.() -> Unit = {
                if (tint != Color.Unspecified) {
                    drawRect(tint, blendMode = androidx.compose.ui.graphics.BlendMode.Hue)
                    drawRect(tint.copy(alpha = 0.75f))
                }
                drawRect(surfaceColor)
                if (scrimAlpha > 0f) {
                    drawRect(readabilityScrimColor.copy(alpha = scrimAlpha))
                }
                interactionState?.drawHighlight(this)
            }
            block
        }
        return baseModifier
            .then(gravityGate.modifier)
            .drawBackdrop(
                backdrop = samplingBackdrop,
                shape = shapeBlock,
                effects = effects,
                layerBlock = interactionLayerBlock ?: layerBlock,
                onDrawSurface = onDrawSurface,
            )
            // Inline capsules (search/input) disable the shell lens and its rim highlight
            // together; keeping the highlight alone leaves a one-pixel "shrimp line".
            .drawGlassFrontRim(drawRim)
    }

    if (blurEnabled) {
        if (hazeState != null) {
            val blurSurfaceColor = containerColor.copy(alpha = 0.65f)
            return baseModifier
                .unifiedBlur(
                    hazeState = hazeState,
                    shape = shellShape,
                    surfaceType = BlurSurfaceType.BOTTOM_BAR,
                    motionTier = motionTier,
                    isScrolling = false,
                    isTransitionRunning = isTransitionRunning,
                    forceLowBudget = forceLowBlurBudget,
                )
                .background(blurSurfaceColor, shellShape)
        } else if (samplingBackdrop != null) {
            val blurRadiusPx = with(density) { 25.dp.toPx() }
            val blurSurfaceColor = containerColor.copy(alpha = 0.65f)
            val onDrawBlurSurface = remember(blurSurfaceColor) {
                val block: DrawScope.() -> Unit = {
                    drawRect(blurSurfaceColor)
                }
                block
            }
            return baseModifier.drawBackdrop(
                backdrop = samplingBackdrop,
                shape = shapeBlock,
                effects = {
                    blur(blurRadiusPx, blurRadiusPx)
                },
                onDrawSurface = onDrawBlurSurface,
            )
        }
    }

    val opaqueColor = if (containerColor.alpha == 0f) containerColor else containerColor.copy(alpha = 1f)
    return baseModifier.background(opaqueColor, shellShape)
}

/**
 * Hidden capture layer material — same shell glass as BiliPai foreground Row
 * Caller supplies layerBackdrop + alpha(0); material values match the visible shell.
 */
@Composable
internal fun Modifier.biliPaiFloatingDockCaptureSurface(
    backdrop: Backdrop,
    containerColor: Color,
    panelOffsetPx: Float = 0f,
    shape: Shape = CircleShape,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
): Modifier {
    val isDark = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val density = LocalDensity.current
    val surfaceColor = containerColor.copy(alpha = liquidGlassTuning.surfaceAlpha)
    val readabilityScrimColor = if (isDark) Color.Black else Color.White
    val distortionScale = liquidGlassTuning.contentDistortionScale.coerceIn(0f, 1.8f)
    val shouldDrawLens = distortionScale > 0.001f
    val blurRadiusPx = with(density) { liquidGlassTuning.backdropBlurRadius.dp.toPx() }
    val refractionHeightPx = with(density) {
        liquidGlassTuning.refractionHeight.dp.toPx() * distortionScale
    }
    val refractionAmountPx = with(density) {
        liquidGlassTuning.refractionAmount.dp.toPx() * distortionScale
    }
    val scrimAlpha = liquidGlassTuning.contentReadabilityScrimAlpha
    val shapeBlock = remember(shape) { { shape } }
    val materialBlur = rememberMaterialBackdropBlur(liquidGlassTuning)
    val glassQualityTier = com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier.current
    val homeFeedScrolling = com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress.current
    val effects = rememberFloatingDockBackdropEffects(
        blurRadiusPx = blurRadiusPx,
        saturation = liquidGlassTuning.saturation,
        shouldDrawLens = shouldDrawLens,
        refractionHeightPx = refractionHeightPx,
        refractionAmountPx = refractionAmountPx,
        chromaticAberration = liquidGlassTuning.shellChromaticAberrationAmount,
        effectPaddingPx = 0f,
        materialBlur = materialBlur,
        glassQualityTier = glassQualityTier,
        isScrollingState = homeFeedScrolling,
    )
    val onDrawSurface = remember(surfaceColor, readabilityScrimColor, scrimAlpha) {
        val block: DrawScope.() -> Unit = {
            drawRect(surfaceColor)
            if (scrimAlpha > 0f) {
                drawRect(readabilityScrimColor.copy(alpha = scrimAlpha))
            }
        }
        block
    }
    return this
        .graphicsLayer { translationX = panelOffsetPx }
        .drawBackdrop(
            backdrop = backdrop,
            shape = shapeBlock,
            effects = effects,
            onDrawSurface = onDrawSurface,
        )
}

@Composable
private fun rememberFloatingDockBackdropEffects(
    blurRadiusPx: Float,
    saturation: Float,
    shouldDrawLens: Boolean,
    refractionHeightPx: Float,
    refractionAmountPx: Float,
    chromaticAberration: Float,
    effectPaddingPx: Float,
    materialBlur: BackdropEffectScope.(Float) -> Unit,
    glassQualityTier: State<com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier>? = null,
    isScrollingState: State<Boolean>? = null,
): BackdropEffectScope.() -> Unit = remember(
    blurRadiusPx,
    saturation,
    shouldDrawLens,
    refractionHeightPx,
    refractionAmountPx,
    chromaticAberration,
    effectPaddingPx,
    materialBlur,
    glassQualityTier,
    isScrollingState,
) {
    {
        if (effectPaddingPx > 0f) {
            padding = maxOf(padding, effectPaddingPx)
        }
        // 折射可能扩大采样范围；在模糊之前确定最终边距，避免效果链二次求值。
        if (shouldDrawLens && top.yukonga.miuix.kmp.material.isRuntimeShaderSupported() &&
            refractionHeightPx > 0f && refractionAmountPx > 0f
        ) {
            padding = maxOf(padding, refractionAmountPx)
        }
        val qualityTier = glassQualityTier?.value
        val isScrolling = isScrollingState?.value == true
        vibrancy(saturation)
        materialBlur(blurRadiusPx)
        val targetDownscale = resolveLiquidGlassScrollDownscaleFactor(
            blurRadiusPx = blurRadiusPx,
            isScrolling = isScrolling,
            qualityTier = qualityTier,
        )
        if (targetDownscale > downscaleFactor) {
            downscaleFactor = targetDownscale
        }
        if (shouldDrawLens) {
            lens(
                refractionHeight = refractionHeightPx,
                refractionAmount = refractionAmountPx,
                chromaticAberration = chromaticAberration,
                qualityTier = qualityTier,
                preferFastDispersion = isScrolling,
            )
        }
    }
}

/** One optical recipe for the home indicator and every compact/vertical reuse. */
internal fun homeIndicatorOpticalScale(restHeightDp: Float): Float =
    (restHeightDp / com.android.purebilibili.core.ui.BottomBarReferenceIndicatorHeightDp).coerceIn(0f, 1f)

/**
 * 解析指示器色散边缘带宽度（单位 dp；`null` 表示沿用 shader 默认四角权重）：
 * - 横向 dock 在 `gapOnlyDispersion = false` 时保持原有行为（`null`）；
 * - 纵向侧栏指示器放大时主要沿左右边缘跨越壳体边界，四角 `x * y` 权重会在中段（`y = 0`）归零导致肉眼无色散，
 *   因此显式切到水平边缘带（`chromaticBandHorizontal = true`）并给出随放大/按压进度展开的最小边缘带宽。
 */
internal fun resolveHomeIndicatorChromaticEdgeBandDp(
    restHeightDp: Float,
    progress: Float,
    gapBandDp: Float,
    chromaticAberration: Float,
    chromaticBandHorizontal: Boolean,
    gapOnlyDispersion: Boolean,
): Float? {
    if (chromaticAberration <= 0f) return null
    if (gapOnlyDispersion) return gapBandDp.coerceAtLeast(0f)
    if (!chromaticBandHorizontal) return null
    val pressed = progress.coerceIn(0f, 1f)
    if (pressed <= 0.001f) return 0f
    val minVerticalEdgeBandDp = (restHeightDp * 0.22f * pressed).coerceAtLeast(0f)
    return maxOf(gapBandDp.coerceAtLeast(0f), minVerticalEdgeBandDp)
        .coerceAtMost(restHeightDp / 2f)
}

internal fun BackdropEffectScope.homeIndicatorLens(
    restHeightDp: Float,
    progress: Float,
    tuning: LiquidGlassTuning,
    shellHeightDp: Float = restHeightDp * 64f / 56f,
    indicatorScaleY: Float = 1f,
    shellScaleY: Float = 1f,
    chromaticBandHorizontal: Boolean = false,
    gapOnlyDispersion: Boolean = true,
    qualityTier: com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier? = null,
    preferFastDispersion: Boolean = false,
) {
    val gapBandDp = resolveFloatingDockChromaticGapBand(
        indicatorHeight = restHeightDp,
        shellHeight = shellHeightDp,
        indicatorScaleY = indicatorScaleY,
        shellScaleY = shellScaleY,
    )
    val reach = homeIndicatorOpticalScale(restHeightDp) * progress.coerceIn(0f, 1f)
    val chromaticAberration = resolveLiquidGlassIndicatorChromaticAberration(tuning)
    val chromaticEdgeBandDp = resolveHomeIndicatorChromaticEdgeBandDp(
        restHeightDp = restHeightDp,
        progress = progress,
        gapBandDp = gapBandDp,
        chromaticAberration = chromaticAberration,
        chromaticBandHorizontal = chromaticBandHorizontal,
        gapOnlyDispersion = gapOnlyDispersion,
    )
    lens(
        refractionHeight = 10.dp.toPx() * reach * tuning.indicatorLensBoost * tuning.contentDistortionScale,
        refractionAmount = 14.dp.toPx() * reach * tuning.indicatorEdgeWarpBoost * tuning.contentDistortionScale,
        depthEffect = true,
        chromaticAberration = chromaticAberration,
        chromaticEdgeBand = chromaticEdgeBandDp?.dp?.toPx(),
        chromaticBandHorizontal = chromaticBandHorizontal,
        qualityTier = qualityTier,
        preferFastDispersion = preferFastDispersion,
    )
}

internal fun DrawScope.drawHomeIndicatorSurface(
    progress: Float,
    darkTheme: Boolean,
    idleColor: Color? = null,
) {
    val pressed = progress.coerceIn(0f, 1f)
    drawRect(
        color = idleColor ?: if (darkTheme) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.1f),
        alpha = 1f - pressed,
    )
    drawRect(Color.Black.copy(alpha = 0.03f * pressed))
}

/** 横纵 dock 共用同一透镜、色散、表面与阴影。形变和光学遮罩在绘制时读取相同的实时尺寸。 */
@Composable
internal fun Modifier.floatingDockIndicatorOptics(
    backdrop: Backdrop,
    shape: Shape,
    thickness: Dp,
    shellExtent: Dp,
    tuning: LiquidGlassTuning,
    darkTheme: Boolean,
    progressProvider: () -> Float,
    scaleXProvider: () -> Float,
    scaleYProvider: () -> Float,
    highlightProvider: () -> EdgeStroke?,
    highlightAlphaProvider: () -> Float,
    vertical: Boolean = false,
    shellScaleProvider: () -> Float = { 1f },
    idleColor: Color? = null,
    // 玻璃入口显式关闭缝隙遮罩；共享默认值保留原生调用行为。
    gapOnlyDispersion: Boolean = true,
): Modifier {
    val latestProgress = androidx.compose.runtime.rememberUpdatedState(progressProvider)
    val latestScaleX = androidx.compose.runtime.rememberUpdatedState(scaleXProvider)
    val latestScaleY = androidx.compose.runtime.rememberUpdatedState(scaleYProvider)
    val latestHighlight = androidx.compose.runtime.rememberUpdatedState(highlightProvider)
    val latestHighlightAlpha = androidx.compose.runtime.rememberUpdatedState(highlightAlphaProvider)
    val latestShellScale = androidx.compose.runtime.rememberUpdatedState(shellScaleProvider)
    val shapeBlock = remember(shape) { { shape } }
    val glassQualityTier = com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier.current
    val homeFeedScrolling = com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress.current
    val effects = remember(
        thickness,
        tuning,
        shellExtent,
        vertical,
        gapOnlyDispersion,
        glassQualityTier,
        homeFeedScrolling,
    ) {
        val block: BackdropEffectScope.() -> Unit = {
            val isScrolling = homeFeedScrolling.value
            val qualityTier = glassQualityTier.value
            val targetDownscale = resolveLiquidGlassScrollDownscaleFactor(
                blurRadiusPx = tuning.backdropBlurRadius.dp.toPx(),
                isScrolling = isScrolling,
                qualityTier = qualityTier,
            )
            if (targetDownscale > downscaleFactor) {
                downscaleFactor = targetDownscale
            }
            homeIndicatorLens(
                restHeightDp = thickness.value,
                progress = latestProgress.value(),
                tuning = tuning,
                shellHeightDp = shellExtent.value,
                indicatorScaleY = if (vertical) latestScaleX.value() else latestScaleY.value(),
                shellScaleY = latestShellScale.value(),
                chromaticBandHorizontal = vertical,
                gapOnlyDispersion = gapOnlyDispersion,
                qualityTier = qualityTier,
                preferFastDispersion = isScrolling,
            )
        }
        block
    }
    val onDrawFront = remember(shape) {
        val block: DrawScope.() -> Unit = {
            latestHighlight.value()?.let { drawGlassEdgeStroke(shape, it, latestHighlightAlpha.value()) }
        }
        block
    }
    val layerBlock = remember {
        val block: GraphicsLayerScope.() -> Unit = {
            this.scaleX = latestScaleX.value()
            this.scaleY = latestScaleY.value()
        }
        block
    }
    val onDrawSurface = remember(darkTheme, idleColor) {
        val block: DrawScope.() -> Unit = {
            drawHomeIndicatorSurface(latestProgress.value(), darkTheme, idleColor)
        }
        block
    }
    val shadowBlock = remember(thickness) {
        val opticalScale = homeIndicatorOpticalScale(thickness.value)
        val block: () -> InnerShadow? = {
            val progress = latestProgress.value()
            if (progress <= 0.001f) null else InnerShadow(
                offset = androidx.compose.ui.unit.DpOffset.Zero,
                radius = 8.dp * opticalScale * progress,
                color = Color.Black.copy(alpha = 0.15f),
                alpha = progress,
            )
        }
        block
    }
    return drawBackdrop(
        backdrop = backdrop,
        shape = shapeBlock,
        effects = effects,
        layerBlock = layerBlock,
        onDrawSurface = onDrawSurface,
    )
        .drawGlassFrontRim(onDrawFront)
        .innerShadow(shape = shape, shadow = shadowBlock)
}

/**
 * Moving liquid indicator — BiliPai FloatingBottomBar indicator box:
 * combined backdrop + tuning-driven lens + velocity stretch + innerShadow.
 */
@Composable
internal fun BoxScope.BiliPaiFloatingDockIndicator(
    translationXPxProvider: () -> Float,
    panelOffsetPxProvider: () -> Float,
    widthProvider: () -> Dp,
    height: Dp,
    dockHeight: Dp = height * 64f / 56f,
    gapOnlyDispersion: Boolean = true,
    combinedBackdrop: Backdrop?,
    pressProgressProvider: () -> Float,
    scaleXProvider: () -> Float,
    scaleYProvider: () -> Float,
    isDark: Boolean,
    shape: Shape = CircleShape,
    alignment: Alignment = Alignment.CenterStart,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
    highlightEnabled: Boolean = true,
    wobbleEnabled: Boolean = false,
    wobblePositionProvider: () -> Float,
    wobbleSelectionProvider: () -> Int,
    wobbleLastIndex: Int = -1,
    wobbleEdgeInset: Dp = 4.dp,
    wobbleCanSettle: () -> Boolean,
    wobbleInteracting: Boolean = false,
    wobbleSelectionMotionActive: Boolean? = null,
) {
    val wobble = rememberLiquidIndicatorWobble(
        enabled = wobbleEnabled,
        geometryKey = wobbleLastIndex,
        canSettle = wobbleCanSettle,
        selectionKey = wobbleSelectionProvider,
        interactionActive = { wobbleInteracting },
        selectionMotionActive = { wobbleSelectionMotionActive },
        position = wobblePositionProvider,
    )
    val recoilStretch by remember(wobble, wobbleInteracting, wobbleCanSettle) {
        derivedStateOf {
            if (!wobble.enabled || wobbleInteracting) 0f else {
                com.android.purebilibili.core.ui.animation.resolveLiquidIndicatorRecoilStretch(
                    wobble.value, wobbleCanSettle(),
                )
            }
        }
    }
    val recoilDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    val gravityGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    val highlightVisible by remember(pressProgressProvider) {
        derivedStateOf(androidx.compose.runtime.structuralEqualityPolicy()) { pressProgressProvider() > 0.001f }
    }
    val pillHighlight = rememberBiliPaiGravityHighlight(
        extraDegrees = 90f,
        active = highlightEnabled && combinedBackdrop != null && highlightVisible && gravityGate.active,
    )
    Box(
        modifier = Modifier
            .align(alignment)
            .graphicsLayer {
                translationX = translationXPxProvider() + panelOffsetPxProvider() +
                    com.android.purebilibili.core.ui.animation.liquidWobbleEdgeTranslationPx(
                        recoilStretch, wobblePositionProvider(), wobbleLastIndex, size.width,
                        wobbleEdgeInset.toPx(), baseScale = scaleXProvider(),
                    ) * recoilDirection
            }
            .homeTopTabIndicatorWidth(widthProvider)
            .height(height)
            .zIndex(2f)
            .then(gravityGate.modifier)
            .then(
                if (combinedBackdrop != null) {
                    Modifier.floatingDockIndicatorOptics(
                        backdrop = combinedBackdrop,
                        shape = shape,
                        thickness = height,
                        shellExtent = dockHeight,
                        tuning = liquidGlassTuning,
                        darkTheme = isDark,
                        progressProvider = pressProgressProvider,
                        scaleXProvider = {
                            liquidWobbleScaleX(
                                scaleXProvider(),
                                recoilStretch,
                            )
                        },
                        scaleYProvider = {
                            liquidWobbleScaleY(
                                scaleYProvider(),
                                recoilStretch,
                            )
                        },
                        highlightProvider = { if (highlightEnabled) pillHighlight.value else null },
                        highlightAlphaProvider = pressProgressProvider,
                        gapOnlyDispersion = gapOnlyDispersion,
                    )
                } else {
                    val solidCapsuleColor = if (!isDark) {
                        AppSurfaceTokens.surfaceContainer()
                    } else {
                        AppSurfaceTokens.surfaceContainerHighest()
                    }
                    Modifier
                        .then(
                            if (wobble.enabled) Modifier.graphicsLayer {
                                this.scaleX = liquidWobbleScaleX(1f, recoilStretch)
                                this.scaleY = liquidWobbleScaleY(1f, recoilStretch)
                            } else Modifier
                        )
                        .then(
                            if (!isDark) {
                                Modifier.dropShadow(
                                    shape = shape,
                                    shadow = Shadow(radius = 3.dp, color = Color.Black, alpha = 0.08f)
                                )
                            } else Modifier
                        )
                        .clip(shape)
                        .background(solidCapsuleColor, shape)
                }
            )
    )
}

/** The visible capsule and its drag target use the same width during layout. */
internal fun Modifier.homeTopTabIndicatorWidth(width: () -> Dp): Modifier = layout { measurable, constraints ->
    val widthPx = width().roundToPx().coerceIn(constraints.minWidth, constraints.maxWidth)
    val placeable = measurable.measure(constraints.copy(minWidth = widthPx, maxWidth = widthPx))
    layout(widthPx, placeable.height) { placeable.placeRelative(0, 0) }
}
