package com.android.purebilibili.core.ui.components

import android.os.SystemClock
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppRichHapticPattern
import com.android.purebilibili.core.ui.rememberScaledRichHapticFeedback
import com.android.purebilibili.core.ui.renderer.material3.AppMaterial3Slider
import com.android.purebilibili.core.ui.renderer.miuix.AppMiuixSlider

@Immutable
data class AppSliderColors(
    val thumbColor: Color,
    val activeTrackColor: Color,
    val inactiveTrackColor: Color,
)

object AppSliderDefaults {
    fun colors(
        thumbColor: Color,
        activeTrackColor: Color,
        inactiveTrackColor: Color,
    ): AppSliderColors = AppSliderColors(
        thumbColor = thumbColor,
        activeTrackColor = activeTrackColor,
        inactiveTrackColor = inactiveTrackColor,
    )
}

@Composable
fun AppSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: AppSliderColors? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    val scaledHaptic = rememberScaledRichHapticFeedback(AppHapticScene.ADJUSTMENT)
    val hapticPolicy = remember(valueRange, steps) {
        AppSliderHapticPolicy().apply { syncValue(value, valueRange, steps) }
    }
    val onSliderValueChange: (Float) -> Unit = { nextValue ->
        if (enabled) {
            when (
                val cue = hapticPolicy.onValueChange(
                    nextValue = nextValue,
                    valueRange = valueRange,
                    steps = steps,
                    nowMs = SystemClock.uptimeMillis(),
                )
            ) {
                is AppSliderHapticCue.Tick -> scaledHaptic(AppRichHapticPattern.SELECTION_TICK, cue.intensityMultiplier)
                AppSliderHapticCue.Boundary -> scaledHaptic(AppRichHapticPattern.BOUNDARY_SNAP, 1f)
                null -> Unit
            }
        }
        onValueChange(nextValue)
    }
    val onSliderValueChangeFinished: (() -> Unit)? = if (onValueChangeFinished != null) {
        {
            hapticPolicy.onDragFinished()
            onValueChangeFinished()
        }
    } else {
        { hapticPolicy.onDragFinished() }
    }
    val liquidControls = useAppLiquidValueControls() && value.isFinite() && valueRange.endInclusive > valueRange.start
    val height = if (liquidControls) AppLiquidControlGeometry.controlHeight else appSliderGeometry(LocalAppUiStyle.current).height
    val sizedModifier = modifier.height(height)
    AppExactTouchTargets {
        if (liquidControls) {
            AppLiquidSlider(value, onSliderValueChange, sizedModifier, valueRange, steps, onSliderValueChangeFinished, colors, enabled, interactionSource)
        } else when (LocalAppUiStyle.current) {
        AppUiStyle.MATERIAL3 -> AppMaterial3Slider(
            value = value,
            onValueChange = onSliderValueChange,
            modifier = sizedModifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onSliderValueChangeFinished,
            colors = colors,
            interactionSource = interactionSource,
        )
        AppUiStyle.MIUIX -> AppMiuixSlider(
            value = value,
            // 原生滑块自行提供边缘触感，不叠加本地分档触感。
            onValueChange = onValueChange,
            modifier = sizedModifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
            colors = colors,
        )
    }
    }
}
