package com.android.purebilibili.core.ui.liquidglass.policy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import com.android.purebilibili.core.ui.adaptive.DeviceThermalBudgetState
import com.android.purebilibili.core.ui.adaptive.DeviceThermalTier
import com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced
import com.android.purebilibili.core.ui.blur.LocalFoldableChromeBackdropPaused
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/**
 * 液态玻璃四档连续运行预算：
 * - [T3_FULL]：正常温度与帧率，完整模糊 + 折射 + 7-tap 光谱色散 + 融合高光；
 * - [T2_FAST]：轻度升温或省电，保持模糊与折射，色散降阶为 3-tap RGB；
 * - [T1_LIGHT]：持续掉帧或低模糊预算，降低采样分辨率并关闭色散与动态折射，保留清晰磨砂对比度；
 * - [T0_SAFE]：平台不支持、严重温控、折叠屏展开或转场保护期，停录实时背景并退回自适应半透明材质。
 */
enum class GlassQualityTier {
    T0_SAFE,
    T1_LIGHT,
    T2_FAST,
    T3_FULL,
    ;

    val allowsRealtimeBackdrop: Boolean get() = this != T0_SAFE
    val allowsRefraction: Boolean get() = this == T2_FAST || this == T3_FULL
    val allowsDispersion: Boolean get() = this == T2_FAST || this == T3_FULL
    val usesFastDispersion: Boolean get() = this == T2_FAST

    val blurDownscaleFactor: Float
        get() = when (this) {
            T3_FULL -> 2f
            T2_FAST -> 2f
            T1_LIGHT -> 4f
            T0_SAFE -> 4f
        }
}

fun resolveGlassQualityTier(
    runtimeShaderSupported: Boolean,
    lowBlurBudgetForced: Boolean,
    thermalTier: DeviceThermalTier,
    foldablePaused: Boolean = false,
    transitionSafe: Boolean = true,
): GlassQualityTier = when {
    !runtimeShaderSupported || foldablePaused || !transitionSafe -> GlassQualityTier.T0_SAFE
    thermalTier == DeviceThermalTier.CRITICAL -> GlassQualityTier.T0_SAFE
    lowBlurBudgetForced -> GlassQualityTier.T1_LIGHT
    thermalTier == DeviceThermalTier.ELEVATED -> GlassQualityTier.T2_FAST
    else -> GlassQualityTier.T3_FULL
}

/**
 * 使用 [State] 容器传递运行档位，确保热降级或掉帧档位切换仅在 Draw / graphicsLayer 阶段消费，
 * 不触发整棵组合树重组。
 */
val LocalGlassQualityTier = staticCompositionLocalOf<State<GlassQualityTier>> {
    mutableStateOf(GlassQualityTier.T3_FULL)
}

@Composable
fun ProvideGlassQualityTier(
    transitionSafe: Boolean = true,
    content: @Composable () -> Unit,
) {
    val lowBlurForcedState = LocalAppLowBlurBudgetForced.current
    val thermalTierState = DeviceThermalBudgetState.tierFlow.collectAsState()
    val foldablePausedState = rememberUpdatedState(LocalFoldableChromeBackdropPaused.current)
    val transitionSafeState = rememberUpdatedState(transitionSafe)
    val runtimeShaderSupported = remember { isRuntimeShaderSupported() }
    val qualityTierState = remember(lowBlurForcedState, thermalTierState, runtimeShaderSupported) {
        derivedStateOf {
            resolveGlassQualityTier(
                runtimeShaderSupported = runtimeShaderSupported,
                lowBlurBudgetForced = lowBlurForcedState.value,
                thermalTier = thermalTierState.value,
                foldablePaused = foldablePausedState.value,
                transitionSafe = transitionSafeState.value,
            )
        }
    }
    CompositionLocalProvider(LocalGlassQualityTier provides qualityTierState, content = content)
}
