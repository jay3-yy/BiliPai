package com.android.purebilibili.core.ui.popup

import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import androidx.compose.foundation.border
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import com.android.purebilibili.feature.home.components.rememberMaterialBackdropBlur
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.core.store.home.GlassPopupPalette
import com.android.purebilibili.core.store.home.LiquidGlassSettingsStore
import com.materialkolor.hct.Hct
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.android.purebilibili.feature.home.components.LiquidGlassTuning
import com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarContainerColor
import com.android.purebilibili.feature.home.components.liquid.lens
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.colorControls
import top.yukonga.miuix.kmp.blur.drawBackdrop

/** 配色仅由玻璃弹窗入口读取，原生组件和侧栏继续使用自身材质。 */
@Composable
internal fun rememberGlassPopupPalette(): GlassPopupPalette {
    val context = LocalContext.current
    val flow = remember(context) { LiquidGlassSettingsStore.observePopupPalette(context) }
    val palette by flow.collectAsStateWithLifecycle(initialValue = GlassPopupPalette.DOCK)
    return palette
}

internal fun resolveThemeFrostedPopupColor(darkTheme: Boolean, colors: ColorScheme): Color {
    if (!darkTheme) return colors.surfaceBright.copy(alpha = 0.55f)
    val card = Hct.fromInt(colors.surfaceContainer.toArgb())
    return Color(Hct.from(card.hue, card.chroma, (card.tone + 7.0).coerceIn(0.0, 100.0)).toInt())
        .copy(alpha = 0.63f)
}

/** 菜单与侧栏共用 Dock 底色；按内容类型保留独立遮色强度。 */
internal fun resolveAppGlassSurfaceColor(
    darkTheme: Boolean,
    lowBlurBudget: Boolean,
    interactivePanel: Boolean,
    mediaBackdrop: Boolean,
    tuning: LiquidGlassTuning,
): Color = resolveBiliPaiBottomBarContainerColor(darkTheme, tuning).copy(alpha = when {
    lowBlurBudget -> 0.96f
    // 浅色模式的弹窗文字为深色，底色必须保证叠在任意亮度背景（如深色视频）上
    // 合成后仍足够浅，因此浅色各分支的白色不透明度更高；深色媒体材质配浅色文字，
    // 维持原有轻遮透明度即可满足对比，避免玻璃变成过实的深色厚板。
    interactivePanel -> if (darkTheme) 0.24f else 0.68f
    mediaBackdrop -> if (darkTheme) 0.36f else 0.72f
    else -> if (darkTheme) 0.63f else 0.70f
})

/** 侧栏保持自身布局与手势，只复用弹窗的中性磨砂、底色和轻折射。 */
@Composable
internal fun Modifier.appGlassDrawerSurface(
    backdrop: Backdrop,
    shape: Shape,
    darkTheme: Boolean,
    tuning: LiquidGlassTuning,
    forceLowBlurBudget: Boolean,
): Modifier {
    val density = LocalDensity.current
    val lowBudget = com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    val surfaceColor = resolveAppGlassSurfaceColor(darkTheme, lowBudget, false, false, tuning)
    val blurPx = with(density) { if (lowBudget) 0f else 24.dp.toPx() }
    val heightPx = with(density) { (tuning.refractionHeight * 0.5f).dp.toPx() }
    val amountPx = with(density) { (tuning.refractionAmount * 0.5f).dp.toPx() }
    // 开合期间只停折射，底色与磨砂保持稳定，避免落定时透明度突然变化。
    val drawLens = !lowBudget && !forceLowBlurBudget && tuning.contentDistortionScale > 0.001f
    val effects = remember(blurPx, heightPx, amountPx, drawLens) {
        val block: BackdropEffectScope.() -> Unit = {
            blur(blurPx, blurPx)
            colorControls(brightness = 0f, saturation = 1f)
            if (drawLens) lens(refractionHeight = heightPx, refractionAmount = amountPx)
        }
        block
    }
    val contour = remember(shape) { shape.withGlassCorners() }
    return this.drawBackdrop(
        backdrop = com.android.purebilibili.core.ui.blur.rememberContinuousBackdrop(backdrop),
        shape = { contour },
        effects = effects,
        onDrawSurface = { drawRect(surfaceColor) },
    ).border(
        0.7.dp,
        (if (darkTheme) Color.White else Color.Black).copy(alpha = if (darkTheme) 0.12f else 0.14f),
        contour,
    )
}

// 菜单与播放器提示共用磨砂采样，轮廓、折射和遮色仍由各自容器决定。
internal fun BackdropEffectScope.applyPopupFrost(
    materialBlur: BackdropEffectScope.(Float) -> Unit,
    radiusPx: Float,
    tier: GlassQualityTier,
    darkTheme: Boolean,
    neutral: Boolean,
    progress: Float = 1f,
) {
    val scale = when (tier) {
        GlassQualityTier.T3_FULL -> 1f
        GlassQualityTier.T2_FAST -> 0.9f
        GlassQualityTier.T1_LIGHT -> 0.65f
        GlassQualityTier.T0_SAFE -> return
    }
    val frost = radiusPx * scale * (0.21f + 0.79f * progress)
    if (frost > 0.5f) materialBlur(frost)
    colorControls(brightness = 0f, saturation = if (neutral) 1f else if (darkTheme) 1.75f else 2f)
}

// 视频可能在一帧内从全黑切到全白，小字号数字需要稳定的明暗对比。
internal fun resolveGestureGlassSurfaceColor(darkTheme: Boolean, tuning: LiquidGlassTuning): Color {
    val color = resolveAppGlassSurfaceColor(
        darkTheme, lowBlurBudget = false, interactivePanel = false, mediaBackdrop = true, tuning = tuning,
    )
    return if (darkTheme) color.copy(alpha = maxOf(color.alpha, 0.65f)) else color
}

@Composable
internal fun Modifier.gestureGlassPopupSurface(
    backdrop: Backdrop,
    shape: Shape,
    darkTheme: Boolean,
    tintOverride: Color? = null,
): Modifier {
    val tuning = LocalLiquidGlassRenderConfig.current.tuning
    val density = LocalDensity.current
    val tierState = LocalGlassQualityTier.current
    val materialBlur = rememberMaterialBackdropBlur(tuning)
    val surface = tintOverride ?: resolveGestureGlassSurfaceColor(darkTheme, tuning)
    val effects = remember(tuning, density, materialBlur, darkTheme, tierState) {
        val radius = with(density) { AppGlassPopupBackdropBlur.toPx() }
        val height = with(density) { (tuning.refractionHeight * 0.5f).dp.toPx() }
        val amount = with(density) { (tuning.refractionAmount * 0.5f).dp.toPx() }
        val block: BackdropEffectScope.() -> Unit = {
            val tier = tierState.value
            val refract = tier.allowsRefraction && tuning.contentDistortionScale > 0.001f
            if (refract) padding = maxOf(padding, amount)
            applyPopupFrost(materialBlur, radius, tier, darkTheme, neutral = false)
            if (refract) lens(refractionHeight = height, refractionAmount = amount, qualityTier = tier)
        }
        block
    }
    val contour = remember(shape) { shape.withGlassCorners() }
    return drawBackdrop(
        backdrop = com.android.purebilibili.core.ui.blur.rememberContinuousBackdrop(backdrop),
        shape = { contour },
        effects = effects,
        onDrawSurface = { drawRect(surface) },
    ).border(0.7.dp, (if (darkTheme) Color.White else Color.Black).copy(alpha = 0.16f), contour)
}
