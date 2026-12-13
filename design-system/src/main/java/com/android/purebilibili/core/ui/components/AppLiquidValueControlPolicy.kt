package com.android.purebilibili.core.ui.components

import com.android.purebilibili.core.ui.AppChromeSizeTokens
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.theme.AppUiStyle
import kotlin.math.abs

/** Authored liquid controls keep their capsule identity in either native theme. */
internal object AppLiquidControlGeometry {
    val thumb = DpSize(40.dp, 24.dp)
    val switchTrack = DpSize(64.dp, 28.dp)
    val controlHeight = AppChromeSizeTokens.CompactActionHeight
    val switchInset = 2.dp
    val sliderTrackHeight = 6.dp
    val sliderInset = thumb.width / 2
}

/** Native resting geometry, shared before choosing the value control's material. */
@Immutable
internal data class AppSwitchGeometry(val track: DpSize, val thumb: Dp) {
    val inset: Dp get() = (track.height - thumb) / 2
}
private val materialSwitchWithContent = AppSwitchGeometry(DpSize(52.dp, 32.dp), 24.dp)
private val materialSwitchWithoutContent = AppSwitchGeometry(DpSize(52.dp, 32.dp), 16.dp)
private val miuixSwitch = AppSwitchGeometry(DpSize(49.dp, 28.dp), 20.dp)

internal fun appSwitchGeometry(
    style: AppUiStyle,
    checked: Boolean,
    hasThumbContent: Boolean,
): AppSwitchGeometry = when (style) {
    AppUiStyle.MATERIAL3 -> if (checked || hasThumbContent) {
        materialSwitchWithContent
    } else {
        materialSwitchWithoutContent
    }
    AppUiStyle.MIUIX -> miuixSwitch
}

@Immutable
internal data class AppSliderGeometry(
    val thumb: DpSize,
    val trackHeight: Dp,
    val horizontalInset: Dp,
    val trackHorizontalInset: Dp,
    val discreteThumbInset: Dp,
) {
    val height: Dp get() = maxOf(thumb.height, trackHeight)
}
private val materialSlider = AppSliderGeometry(DpSize(4.dp, 44.dp), 16.dp, 2.dp, 2.dp, 8.dp)
private val miuixSlider = AppSliderGeometry(DpSize(20.16.dp, 20.16.dp), 28.dp, 14.dp, 0.dp, 0.dp)

internal fun appSliderGeometry(style: AppUiStyle): AppSliderGeometry = when (style) {
    // Material3 SliderDefaults: 4x44dp handle and 16dp track.
    AppUiStyle.MATERIAL3 -> materialSlider
    // Miuix SliderDefaults.MinHeight track; resting knob diameter is 72% of it.
    AppUiStyle.MIUIX -> miuixSlider
}

/** Pointer travel follows the visible thumb endpoints, including RTL and collapsed tracks. */
internal fun resolveAppSliderPointerFraction(
    positionPx: Float,
    widthPx: Float,
    insetPx: Float,
    isLtr: Boolean,
): Float {
    val travel = (widthPx - insetPx * 2f).coerceAtLeast(0f)
    if (travel == 0f) return 0f
    val visual = ((positionPx - insetPx) / travel).coerceIn(0f, 1f)
    return if (isLtr) visual else 1f - visual
}

private const val LiquidSwitchRetractCancelThreshold = 0.15f

/**
 * 区分点击/轻拨时的短暂手抖与“拉出后再拖回原侧取消”的刻意拖动。
 * 仅在未越过中线且明显回拉时保持原状态，避免轻点开关时因微幅水平抖动吞掉切换。
 */
internal fun resolveLiquidSwitchTargetChecked(
    initialChecked: Boolean,
    dragged: Boolean,
    finalPosition: Float,
    maxProgressAway: Float,
): Boolean {
    if (!dragged) return !initialChecked
    val start = if (initialChecked) 1f else 0f
    val progressAway = abs(finalPosition.coerceIn(0f, 1f) - start)
    if (progressAway >= 0.5f) return !initialChecked
    val retracted = (maxProgressAway.coerceIn(0f, 1f) - progressAway).coerceAtLeast(0f)
    return if (retracted >= LiquidSwitchRetractCancelThreshold) initialChecked else !initialChecked
}

/** Appearance is independent of native theme, enabled state and reduced-motion policy. */
@Composable
internal fun useAppLiquidValueControls(): Boolean =
    com.android.purebilibili.core.ui.liquidglass.policy.currentLiquidGlassDecision(
        scene = com.android.purebilibili.core.ui.AppLiquidGlassScene.OTHER_COMPONENTS,
    ).useGlassSurface
