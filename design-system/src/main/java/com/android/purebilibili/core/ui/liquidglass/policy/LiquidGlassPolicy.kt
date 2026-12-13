package com.android.purebilibili.core.ui.liquidglass.policy

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import com.android.purebilibili.core.ui.AppLiquidGlassScene
import com.android.purebilibili.core.ui.AppLiquidGlassSettings
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.animation.LocalLiquidIndicatorDynamicLengthEnabled
import com.android.purebilibili.core.ui.liquidglass.physics.SlotWidthMode

const val LIQUID_GLASS_MIN_SDK_INT = Build.VERSION_CODES.TIRAMISU

/**
 * 液态玻璃四维正交渲染决策：
 * 1. [useGlassSurface] 仅由硬件能力、全局开关与场景开关决定，不因控件禁用或减少动态效果回退到原生样式；
 * 2. [motionEnabled] 控制弹簧、按压膨胀与速度形变，关闭时保持完整玻璃材质外观；
 * 3. [elasticStyle] 控制弹性风格与标准风格切换；
 * 4. [dynamicIndicatorLength] 控制纯文字标签是否采用真实变宽槽位。
 */
@Immutable
data class LiquidGlassRenderDecision(
    val useGlassSurface: Boolean,
    val motionEnabled: Boolean,
    val elasticStyle: Boolean,
    val dynamicIndicatorLength: Boolean,
)

fun resolveLiquidGlassDecision(
    sdkInt: Int = Build.VERSION.SDK_INT,
    liquidGlassEnabled: Boolean,
    sceneEnabled: Boolean = true,
    componentMotionEnabled: Boolean = true,
    systemReduceMotion: Boolean = false,
    elasticStyle: Boolean = true,
    dynamicLengthEnabled: Boolean = false,
): LiquidGlassRenderDecision {
    val useGlass = sdkInt >= LIQUID_GLASS_MIN_SDK_INT && liquidGlassEnabled && sceneEnabled
    val effectiveMotion = !systemReduceMotion && componentMotionEnabled
    return LiquidGlassRenderDecision(
        useGlassSurface = useGlass,
        motionEnabled = effectiveMotion,
        elasticStyle = elasticStyle && effectiveMotion,
        dynamicIndicatorLength = useGlass && dynamicLengthEnabled,
    )
}

/**
 * 裁决轨道槽位宽度模式：
 * - 固定底栏、图标导航、显式 `forceEqualWidth` 或关闭「动态长度」时使用等宽槽位；
 * - 纯文字标签在开启液态玻璃与「动态长度」时使用真实变宽槽位。
 */
fun resolveGlassSlotWidthMode(
    useGlassSurface: Boolean,
    dynamicLengthEnabled: Boolean,
    forceEqualWidth: Boolean,
    hasFixedIconLayout: Boolean = false,
): SlotWidthMode = if (
    useGlassSurface && dynamicLengthEnabled && !forceEqualWidth && !hasFixedIconLayout
) {
    SlotWidthMode.VARIABLE
} else {
    SlotWidthMode.EQUAL
}

/** 场景级设置通道，由应用根部注入；默认全开，兼容未显式注入的预览与单测。 */
val LocalAppLiquidGlassSceneSettings = compositionLocalOf { AppLiquidGlassSettings() }

/** 弹性动效风格通道，默认启用。 */
val LocalLiquidGlassElasticMotionEnabled = compositionLocalOf { true }

fun resolveSceneGlassEnabled(
    config: AppThemeConfig,
    sceneSettings: AppLiquidGlassSettings,
    scene: AppLiquidGlassScene,
): Boolean = when (scene) {
    AppLiquidGlassScene.PLAYER_CONTROLS -> config.playerGlassEnabled
    AppLiquidGlassScene.MENUS_DIALOGS -> config.popupGlassEnabled
    AppLiquidGlassScene.NOW_PLAYING -> config.nowPlayingGlassEnabled
    else -> config.liquidGlassEnabled && sceneSettings.isEnabled(scene)
}

@Composable
@ReadOnlyComposable
fun currentLiquidGlassDecision(
    scene: AppLiquidGlassScene = AppLiquidGlassScene.OTHER_COMPONENTS,
    sdkInt: Int = Build.VERSION.SDK_INT,
): LiquidGlassRenderDecision {
    val config = LocalAppThemeConfig.current
    val sceneSettings = LocalAppLiquidGlassSceneSettings.current
    val sceneEnabled = resolveSceneGlassEnabled(config, sceneSettings, scene)
    return resolveLiquidGlassDecision(
        sdkInt = sdkInt,
        liquidGlassEnabled = config.liquidGlassEnabled || sceneEnabled,
        sceneEnabled = sceneEnabled,
        componentMotionEnabled = LocalComponentMotionEnabled.current,
        systemReduceMotion = LocalSystemReduceMotion.current,
        elasticStyle = LocalLiquidGlassElasticMotionEnabled.current,
        dynamicLengthEnabled = false,
    )
}
