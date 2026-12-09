package com.android.purebilibili.core.util

import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import com.android.purebilibili.core.ui.skeleton.skeletonBackground
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle

/**
 * 骨架屏闪光特效 Modifier（深浅色主题自适应）。
 */
fun Modifier.shimmerEffect(): Modifier = composed {
    val animationGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate(
        respectComponentMotion = false,
    )
    val color = com.android.purebilibili.core.ui.skeleton.rememberContentSkeletonBlockColor(
        com.android.purebilibili.core.ui.skeleton.rememberContentSkeletonPulseState(animated = animationGate.active),
    )
    this.then(animationGate.modifier).skeletonBackground(color)
}

// =============================================================================
//  [问题2修复] 防抖点击 - 防止快速点击导致双重导航
// =============================================================================

/**
 *  防抖点击 Modifier
 * 
 * 防止快速连续点击导致多次导航，用于解决以下问题：
 * - 快速点击动态会出现两个二级页面
 * - 网络延迟时重复点击导致多次请求
 * 
 * @param debounceTime 防抖时间间隔（毫秒），默认 500ms
 * @param onClick 点击回调
 */
fun Modifier.debounceClickable(
    debounceTime: Long = 500L,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    var lastClickTime by remember { mutableLongStateOf(0L) }
    
    this.clickable(enabled = enabled) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastClickTime > debounceTime) {
            lastClickTime = currentTime
            onClick()
        }
    }
}

/**
 *  防抖点击函数（用于非 Modifier 场景）
 * 
 * @param debounceTime 防抖时间间隔（毫秒），默认 500ms
 * @param action 要执行的操作
 * @return 包装后的防抖函数
 */
@Composable
fun rememberDebounceClick(
    debounceTime: Long = 500L,
    action: () -> Unit
): () -> Unit {
    var lastClickTime by remember { mutableLongStateOf(0L) }
    
    return {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastClickTime > debounceTime) {
            lastClickTime = currentTime
            action()
        }
    }
}

/**
 *  防抖回调函数（用于带参数的回调）
 * 
 * @param debounceTime 防抖时间间隔（毫秒），默认 500ms
 * @param action 要执行的操作
 * @return 包装后的防抖函数
 */
@Composable
fun <T> rememberDebounceCallback(
    debounceTime: Long = 500L,
    action: (T) -> Unit
): (T) -> Unit {
    var lastClickTime by remember { mutableLongStateOf(0L) }
    
    return { param: T ->
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastClickTime > debounceTime) {
            lastClickTime = currentTime
            action(param)
        }
    }
}

/**
 * 视频网格骨架（历史列表等）。
 * 使用与首页一致的绘制阶段扫光，保留封面尺寸。
 */
@Composable
fun VideoGridItemSkeleton(
    coverAspectRatio: Float = 4f / 3f,
    horizontal: Boolean = false,
) {
    val animationGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate(
        respectComponentMotion = false,
    )
    val pulse = com.android.purebilibili.core.ui.skeleton.rememberContentSkeletonPulseState(animated = animationGate.active)
    val blockColor = com.android.purebilibili.core.ui.skeleton.rememberContentSkeletonBlockColor(pulse)
    com.android.purebilibili.core.ui.skeleton.ContentVideoGridItemSkeleton(
        coverAspectRatio = coverAspectRatio,
        modifier = animationGate.modifier,
        blockColorProvider = blockColor,
        horizontal = horizontal,
    )
}

// =============================================================================
//  Android 特有功能：触觉反馈 + 弹性点击
// =============================================================================

/** 异步结果只在当前可见、前台且窗口有焦点时反馈，恢复页面后不补振。 */
@Composable
fun rememberVisibleHapticFeedback(
    scene: com.android.purebilibili.core.ui.AppHapticScene,
    isVisible: Boolean = true,
): (HapticType) -> Unit {
    val view = LocalView.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val visible by rememberUpdatedState(isVisible && com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current)
    val haptic by rememberUpdatedState(rememberHapticFeedback(scene))
    return remember(view, lifecycle) {
        { type ->
            if (visible && view.hasWindowFocus() &&
                lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
            ) {
                haptic(type)
            }
        }
    }
}

/**
 *  触觉反馈类型枚举
 */
enum class HapticType {
    LIGHT,      // 轻触 (选择/切换)
    MEDIUM,     // 中等 (确认)
    HEAVY,      // 重击 (警告/删除)
    GESTURE_STEP, // 亮度/音量等离散调节刻度
    SELECTION   // 选择变化
}

/**
 * 根据场景和传统 HapticType 解析对应硬件触感模式。
 */
internal fun resolveLegacyHapticPattern(
    scene: com.android.purebilibili.core.ui.AppHapticScene,
    type: HapticType,
): com.android.purebilibili.core.ui.AppRichHapticPattern = when (type) {
    HapticType.LIGHT -> when (scene) {
        com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION ->
            com.android.purebilibili.core.ui.AppRichHapticPattern.NAVIGATION_TAP
        com.android.purebilibili.core.ui.AppHapticScene.MENUS ->
            com.android.purebilibili.core.ui.AppRichHapticPattern.MENU_TICK
        com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK ->
            com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_TICK
        com.android.purebilibili.core.ui.AppHapticScene.ADJUSTMENT,
        com.android.purebilibili.core.ui.AppHapticScene.TEXT,
        -> com.android.purebilibili.core.ui.AppRichHapticPattern.SELECTION_TICK
        else -> com.android.purebilibili.core.ui.AppRichHapticPattern.CONTROL_TAP
    }
    HapticType.MEDIUM -> when (scene) {
        com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION,
        com.android.purebilibili.core.ui.AppHapticScene.REFRESH,
        -> com.android.purebilibili.core.ui.AppRichHapticPattern.BOUNDARY_SNAP
        com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES,
        com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK,
        -> com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_SNAP
        com.android.purebilibili.core.ui.AppHapticScene.LONG_PRESS ->
            com.android.purebilibili.core.ui.AppRichHapticPattern.LONG_PRESS_SNAP
        else -> com.android.purebilibili.core.ui.AppRichHapticPattern.ACTION_CONFIRM
    }
    HapticType.HEAVY -> when (scene) {
        com.android.purebilibili.core.ui.AppHapticScene.LONG_PRESS,
        com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS,
        com.android.purebilibili.core.ui.AppHapticScene.CONTROLS,
        -> com.android.purebilibili.core.ui.AppRichHapticPattern.LONG_PRESS_SNAP
        else -> com.android.purebilibili.core.ui.AppRichHapticPattern.ERROR_REJECT
    }
    HapticType.GESTURE_STEP -> when (scene) {
        com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK,
        com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES,
        -> com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_TICK
        com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION ->
            com.android.purebilibili.core.ui.AppRichHapticPattern.NAVIGATION_TAP
        else -> com.android.purebilibili.core.ui.AppRichHapticPattern.SELECTION_TICK
    }
    HapticType.SELECTION -> when (scene) {
        com.android.purebilibili.core.ui.AppHapticScene.MENUS ->
            com.android.purebilibili.core.ui.AppRichHapticPattern.MENU_TICK
        com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION ->
            com.android.purebilibili.core.ui.AppRichHapticPattern.NAVIGATION_TAP
        com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK ->
            com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_TICK
        else -> com.android.purebilibili.core.ui.AppRichHapticPattern.SELECTION_TICK
    }
}

/**
 * 触发紧致硬件触觉反馈（优先使用 Composition 原语与 HAL Predefined 效果，无硬件支持时走紧致回退）。
 */
@Composable
fun rememberHapticFeedback(
    scene: com.android.purebilibili.core.ui.AppHapticScene = com.android.purebilibili.core.ui.AppHapticScene.CONTROLS,
): (HapticType) -> Unit {
    val view = LocalView.current
    val config by rememberUpdatedState(com.android.purebilibili.core.ui.LocalAppThemeConfig.current)
    return remember(view, scene) {
        { type: HapticType ->
            if (config.hapticFeedbackEnabled && config.hapticSettings.isEnabled(scene)) {
                com.android.purebilibili.core.ui.AppActionHaptics.dispatch {
                    com.android.purebilibili.core.ui.performRichHapticFeedback(
                        view = view,
                        pattern = resolveLegacyHapticPattern(scene, type),
                        texture = config.hapticTexture,
                    )
                }
            } else {
                com.android.purebilibili.core.ui.AppActionHaptics.suppressCurrentActionFeedback()
            }
        }
    }
}

/**
 *  带涟漪效果的触觉点击 (Material 3 风格)
 */
fun Modifier.hapticClickable(
    hapticType: HapticType = HapticType.LIGHT,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val haptic = rememberHapticFeedback()
    
    this.clickable(enabled = enabled) {
        com.android.purebilibili.core.ui.AppActionHaptics.runAction {
            onClick()
            haptic(hapticType)
        }
    }
}

/**
 *  iOS 风格卡片点击效果 Modifier（增强版）
 * 
 * 特性：
 * - 按压时：缩放 + 轻微下沉 + 透明度微调
 * - 释放时：弹性回弹 + 过冲效果
 * - 符合物理规律的动画曲线
 * 
 * @param pressScale 按压时的缩放比例，默认 0.96f
 * @param pressTranslationY 按压时的下沉距离，默认 4dp
 * @param hapticEnabled 是否启用触觉反馈
 * @param onClick 点击回调
 */
fun Modifier.iOSCardTapEffect(
    pressScale: Float = 0.96f,
    pressTranslationY: Float = 8f,
    hapticEnabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val uiStyle = LocalAppUiStyle.current
    val motionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current &&
        !com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()
    val targetScale = if (isPressed && motionEnabled) {
        if (uiStyle == AppUiStyle.MATERIAL3) 0.985f else pressScale
    } else {
        1f
    }
    val targetTranslation = if (isPressed && motionEnabled) {
        if (uiStyle == AppUiStyle.MATERIAL3) 2f else pressTranslationY
    } else {
        0f
    }
    
    val animatedScale = animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (!motionEnabled) snap() else spring(
            dampingRatio = if (uiStyle == AppUiStyle.MATERIAL3) 0.92f else if (isPressed) 0.75f else 0.55f,
            stiffness = if (uiStyle == AppUiStyle.MATERIAL3) 700f else if (isPressed) 600f else 300f
        ),
        label = "card_tap_scale"
    )
    
    val animatedTranslationY = animateFloatAsState(
        targetValue = targetTranslation,
        animationSpec = if (!motionEnabled) snap() else spring(
            dampingRatio = if (uiStyle == AppUiStyle.MATERIAL3) 0.95f else if (isPressed) 0.85f else 0.5f,
            stiffness = if (uiStyle == AppUiStyle.MATERIAL3) 850f else if (isPressed) 800f else 250f
        ),
        label = "card_tap_translationY"
    )
    
    this
        .graphicsLayer {
            scaleX = animatedScale.value
            scaleY = animatedScale.value
            translationY = animatedTranslationY.value
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null
        ) {
            com.android.purebilibili.core.ui.AppActionHaptics.runAction {
                onClick()
                if (hapticEnabled) {
                    haptic(HapticType.LIGHT)
                }
            }
        }
}
