package com.android.purebilibili.core.ui

import android.content.Context
import android.database.ContentObserver
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

/** 触感质感预设：通过整体缩放硬件原语幅度与回退档位切换「清脆紧致」与「柔和平衡」。 */
enum class AppHapticTexture(
    val label: String,
    val description: String,
    val scaleMultiplier: Float,
) {
    CRISP_TIGHT(
        label = "清脆紧致",
        description = "短促高脆度脉冲与清晰发力，默认推荐",
        scaleMultiplier = 1.0f,
    ),
    SOFT_BALANCED(
        label = "柔和平衡",
        description = "适当收敛脉冲幅度，手感更温和轻盈",
        scaleMultiplier = 0.72f,
    ),
}

/**
 * 面向线性马达的高阶语义触感模式（偏清脆紧致调校）。
 * 三级硬件分级：
 * 1. Android 11+ VibrationEffect.Composition 原生硬件原语编排；
 * 2. Android 11+ 经 HAL 确认支持的 Predefined 硬件预置波形；
 * 3. 紧致向的 View.performHapticFeedback 常量回退。
 */
enum class AppRichHapticPattern {
    /** 滑块、时间滚轮、调色、文本游标等细腻刻度 */
    SELECTION_TICK,
    /** 通用按钮、图标按钮、偏好行轻触 */
    CONTROL_TAP,
    /** 底栏、顶栏、侧栏与标签页切换 */
    NAVIGATION_TAP,
    /** 菜单、单选列表与分集/清晰度选项 */
    MENU_TICK,
    /** 开关或复选框开启（上锁卡扣感） */
    TOGGLE_ON,
    /** 开关关闭或倍速解锁释放（轻干释放感） */
    TOGGLE_OFF,
    /** 主按钮确认、视频互动操作与成功结果 */
    ACTION_CONFIRM,
    /** 列表边缘撞边、下拉刷新阈值与组件回弹吸附 */
    BOUNDARY_SNAP,
    /** 内容长按、进入倍速或手势切全屏 */
    LONG_PRESS_SNAP,
    /** 错误、删除警告或操作失败的双短击 */
    ERROR_REJECT,
    /** 进度条或精细手势的轻刻度 */
    SEEK_TICK,
    /** 章节吸附、高能节点或进入精细拖动模式的明显刻度 */
    SEEK_SNAP,
    /** 长按一键三连蓄力三阶渐强脉冲 */
    TRIPLE_CHARGE_LOW,
    TRIPLE_CHARGE_MID,
    TRIPLE_CHARGE_HIGH,
    /** 一键三连完成瞬间的清脆双脉冲 */
    TRIPLE_COMPLETE,
    /** 设备接力卡片甩出的紧致磁吸反馈 */
    GLASS_SNAP,
    /** 长按倍速锁定双脉冲 */
    SPEED_LOCK,
}

data class RichHapticStep(
    val primitiveId: Int,
    val scale: Float,
    val delayMs: Int = 0,
)

data class RichHapticEnvelopePoint(
    val intensity: Float,
    val sharpness: Float,
    val durationMs: Long,
)

/** Android 16 (API 36) 连续触感波形包络描述：统一在收尾回到 0f 振幅，满足 BasicEnvelopeBuilder 契约。 */
data class RichHapticEnvelopeSpec(
    val initialSharpness: Float,
    val points: List<RichHapticEnvelopePoint>,
)

/**
 * 高速滑动/拨轮的速度自适应刻度衰减：
 * 间隔短于 [minIntervalMs] 时限频跳过（避免马达连震糊成蜂鸣）；
 * 介于 `[minIntervalMs, crispIntervalMs]` 间按线性比例把振幅衰减至 `0.36f..1.0f`；
 * 慢速精调时恢复 `1.0f` 清脆颗粒感。
 */
fun resolveVelocityAdaptiveTickScale(
    intervalMs: Long,
    minIntervalMs: Long = 22L,
    crispIntervalMs: Long = 140L,
): Float {
    if (intervalMs < minIntervalMs) return 0f
    if (intervalMs >= crispIntervalMs || crispIntervalMs <= minIntervalMs) return 1f
    val fraction = (intervalMs - minIntervalMs).toFloat() / (crispIntervalMs - minIntervalMs).toFloat()
    return 0.36f + fraction.coerceIn(0f, 1f) * 0.64f
}

/** 连续刻度手势（进度条、滚轮、倍速条）的速度自适应触感追踪器。 */
class AppVelocityAdaptiveTickTracker(
    private val minIntervalMs: Long = 22L,
    private val crispIntervalMs: Long = 140L,
) {
    private var lastTickMs: Long = Long.MIN_VALUE

    fun nextScaleOrNull(nowMs: Long): Float? {
        if (lastTickMs == Long.MIN_VALUE) {
            lastTickMs = nowMs
            return 1f
        }
        val interval = (nowMs - lastTickMs).coerceAtLeast(0L)
        val scale = resolveVelocityAdaptiveTickScale(
            intervalMs = interval,
            minIntervalMs = minIntervalMs,
            crispIntervalMs = crispIntervalMs,
        )
        if (scale <= 0f) return null
        lastTickMs = nowMs
        return scale
    }

    fun reset() {
        lastTickMs = Long.MIN_VALUE
    }
}

/** Android 16 (API 36) `VibratorEnvelopeEffectInfo` 硬件约束快照。 */
data class RichHapticEnvelopeCapabilities(
    val maxSize: Int,
    val minControlPointDurationMillis: Long,
    val maxControlPointDurationMillis: Long,
    val maxDurationMillis: Long,
) {
    val isValid: Boolean
        get() = maxSize > 0 &&
            minControlPointDurationMillis > 0L &&
            maxControlPointDurationMillis >= minControlPointDurationMillis &&
            maxDurationMillis >= minControlPointDurationMillis
}

/**
 * Tier 0（Android 16 / API 36+）：仅为连续渐强/释放类波形生成 `BasicEnvelopeBuilder` 包络，
 * 并严格遵循硬件 `VibratorEnvelopeEffectInfo`（最小控制点时长、点数上限与总时长上限）；
 * 超短清脆触发（如点按/刻度/轻吸附）返回 null，走更低延迟的 Tier 1 Composition 原语。
 */
fun resolveRichHapticEnvelopeSpec(
    pattern: AppRichHapticPattern,
    texture: AppHapticTexture = AppHapticTexture.CRISP_TIGHT,
    intensityMultiplier: Float = 1f,
    capabilities: RichHapticEnvelopeCapabilities = DEFAULT_ENVELOPE_CAPABILITIES,
): RichHapticEnvelopeSpec? {
    if (!capabilities.isValid) return null
    val gain = (texture.scaleMultiplier * intensityMultiplier).coerceIn(0.2f, 1f)
    fun amp(value: Float): Float = (value * gain).coerceIn(0.05f, 1f)
    val minSegmentMs = capabilities.minControlPointDurationMillis
    fun seg(targetMs: Long): Long = targetMs.coerceAtLeast(minSegmentMs)
    val spec = when (pattern) {
        AppRichHapticPattern.TRIPLE_CHARGE_LOW -> RichHapticEnvelopeSpec(
            initialSharpness = 0.24f,
            points = listOf(
                RichHapticEnvelopePoint(amp(0.24f), 0.30f, seg(16L)),
                RichHapticEnvelopePoint(amp(0.38f), 0.42f, seg(20L)),
                RichHapticEnvelopePoint(0f, 0.34f, seg(16L)),
            ),
        )
        AppRichHapticPattern.TRIPLE_CHARGE_MID -> RichHapticEnvelopeSpec(
            initialSharpness = 0.46f,
            points = listOf(
                RichHapticEnvelopePoint(amp(0.44f), 0.56f, seg(16L)),
                RichHapticEnvelopePoint(amp(0.64f), 0.68f, seg(20L)),
                RichHapticEnvelopePoint(0f, 0.56f, seg(16L)),
            ),
        )
        AppRichHapticPattern.TRIPLE_CHARGE_HIGH -> RichHapticEnvelopeSpec(
            initialSharpness = 0.68f,
            points = listOf(
                RichHapticEnvelopePoint(amp(0.66f), 0.78f, seg(16L)),
                RichHapticEnvelopePoint(amp(0.90f), 0.94f, seg(20L)),
                RichHapticEnvelopePoint(0f, 0.80f, seg(16L)),
            ),
        )
        AppRichHapticPattern.TRIPLE_COMPLETE -> RichHapticEnvelopeSpec(
            initialSharpness = 0.86f,
            points = listOf(
                RichHapticEnvelopePoint(amp(0.84f), 0.92f, seg(18L)),
                RichHapticEnvelopePoint(amp(0.12f), 0.58f, seg(20L)),
                RichHapticEnvelopePoint(amp(1.00f), 1.00f, seg(20L)),
                RichHapticEnvelopePoint(0f, 0.84f, seg(20L)),
            ),
        )
        else -> null
    } ?: return null
    val totalDurationMs = spec.points.sumOf { it.durationMs }
    val fitsCapabilities = spec.points.size <= capabilities.maxSize &&
        totalDurationMs <= capabilities.maxDurationMillis &&
        spec.points.all { it.durationMs in capabilities.minControlPointDurationMillis..capabilities.maxControlPointDurationMillis }
    return if (fitsCapabilities) spec else null
}

private val DEFAULT_ENVELOPE_CAPABILITIES = RichHapticEnvelopeCapabilities(
    maxSize = 16,
    minControlPointDurationMillis = 20L,
    maxControlPointDurationMillis = 1_000L,
    maxDurationMillis = 16_000L,
)

/** 根据功能场景与 Compose 触感语义解析对应的紧致触感模式。 */
fun resolveSceneRichHapticPattern(
    scene: AppHapticScene,
    hapticFeedbackType: HapticFeedbackType,
): AppRichHapticPattern = when (hapticFeedbackType) {
    HapticFeedbackType.ToggleOn -> AppRichHapticPattern.TOGGLE_ON
    HapticFeedbackType.ToggleOff,
    HapticFeedbackType.GestureEnd,
    -> AppRichHapticPattern.TOGGLE_OFF
    HapticFeedbackType.Reject -> AppRichHapticPattern.ERROR_REJECT
    HapticFeedbackType.GestureThresholdActivate -> when (scene) {
        AppHapticScene.PLAYER_SEEK,
        AppHapticScene.PLAYER_GESTURES,
        -> AppRichHapticPattern.SEEK_SNAP
        else -> AppRichHapticPattern.BOUNDARY_SNAP
    }
    HapticFeedbackType.LongPress -> when (scene) {
        AppHapticScene.PLAYER_SEEK -> AppRichHapticPattern.SEEK_SNAP
        else -> AppRichHapticPattern.LONG_PRESS_SNAP
    }
    HapticFeedbackType.Confirm,
    HapticFeedbackType.ContextClick,
    -> when (scene) {
        AppHapticScene.NAVIGATION -> AppRichHapticPattern.NAVIGATION_TAP
        AppHapticScene.MENUS -> AppRichHapticPattern.MENU_TICK
        else -> AppRichHapticPattern.ACTION_CONFIRM
    }
    HapticFeedbackType.SegmentTick,
    HapticFeedbackType.SegmentFrequentTick,
    -> when (scene) {
        AppHapticScene.PLAYER_SEEK -> AppRichHapticPattern.SEEK_TICK
        AppHapticScene.NAVIGATION -> AppRichHapticPattern.NAVIGATION_TAP
        AppHapticScene.MENUS -> AppRichHapticPattern.MENU_TICK
        else -> AppRichHapticPattern.SELECTION_TICK
    }
    HapticFeedbackType.KeyboardTap,
    HapticFeedbackType.VirtualKey,
    -> when (scene) {
        AppHapticScene.NAVIGATION -> AppRichHapticPattern.NAVIGATION_TAP
        AppHapticScene.MENUS -> AppRichHapticPattern.MENU_TICK
        else -> AppRichHapticPattern.CONTROL_TAP
    }
    HapticFeedbackType.TextHandleMove -> when (scene) {
        AppHapticScene.CONTROLS -> AppRichHapticPattern.CONTROL_TAP
        AppHapticScene.NAVIGATION -> AppRichHapticPattern.NAVIGATION_TAP
        AppHapticScene.MENUS -> AppRichHapticPattern.MENU_TICK
        AppHapticScene.ADJUSTMENT,
        AppHapticScene.TEXT,
        -> AppRichHapticPattern.SELECTION_TICK
        AppHapticScene.PLAYER_SEEK,
        AppHapticScene.PLAYER_GESTURES,
        -> AppRichHapticPattern.SEEK_TICK
        AppHapticScene.VIDEO_ACTIONS,
        AppHapticScene.RESULTS,
        -> AppRichHapticPattern.ACTION_CONFIRM
        AppHapticScene.REFRESH -> AppRichHapticPattern.BOUNDARY_SNAP
        AppHapticScene.LONG_PRESS -> AppRichHapticPattern.LONG_PRESS_SNAP
    }
    else -> AppRichHapticPattern.CONTROL_TAP
}

/** 纯策略解析：根据当前设备支持的原语集合与触感质感预设选出微波形编排；返回空列表表示继续尝试预置效果或 View 回退。 */
fun resolveRichHapticSteps(
    pattern: AppRichHapticPattern,
    supportedPrimitives: Set<Int>,
    texture: AppHapticTexture = AppHapticTexture.CRISP_TIGHT,
    intensityMultiplier: Float = 1f,
): List<RichHapticStep> {
    if (supportedPrimitives.isEmpty()) return emptyList()
    val clampedMultiplier = intensityMultiplier.coerceIn(0.25f, 1.0f)

    fun scaled(rawScale: Float): Float =
        (rawScale * texture.scaleMultiplier * clampedMultiplier).coerceIn(0.18f, 1.0f)

    fun singleTickFirst(tickScale: Float, clickScale: Float): List<RichHapticStep> = when {
        VibrationEffect.Composition.PRIMITIVE_TICK in supportedPrimitives ->
            listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_TICK, scale = scaled(tickScale)))
        VibrationEffect.Composition.PRIMITIVE_CLICK in supportedPrimitives ->
            listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_CLICK, scale = scaled(clickScale)))
        else -> emptyList()
    }

    fun singleClickFirst(clickScale: Float, tickScale: Float): List<RichHapticStep> = when {
        VibrationEffect.Composition.PRIMITIVE_CLICK in supportedPrimitives ->
            listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_CLICK, scale = scaled(clickScale)))
        VibrationEffect.Composition.PRIMITIVE_TICK in supportedPrimitives ->
            listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_TICK, scale = scaled(tickScale)))
        else -> emptyList()
    }

    fun singleFineTick(tickScale: Float, lowTickScale: Float): List<RichHapticStep> = when {
        VibrationEffect.Composition.PRIMITIVE_TICK in supportedPrimitives ->
            listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_TICK, scale = scaled(tickScale)))
        VibrationEffect.Composition.PRIMITIVE_LOW_TICK in supportedPrimitives ->
            listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scale = scaled(lowTickScale)))
        else -> emptyList()
    }

    fun risingSnapPair(firstScale: Float, secondScale: Float, delayMs: Int): List<RichHapticStep> {
        val hasTick = VibrationEffect.Composition.PRIMITIVE_TICK in supportedPrimitives
        val hasClick = VibrationEffect.Composition.PRIMITIVE_CLICK in supportedPrimitives
        return when {
            hasTick && hasClick -> listOf(
                RichHapticStep(VibrationEffect.Composition.PRIMITIVE_TICK, scale = scaled(firstScale)),
                RichHapticStep(VibrationEffect.Composition.PRIMITIVE_CLICK, scale = scaled(secondScale), delayMs = delayMs),
            )
            hasClick -> listOf(
                RichHapticStep(VibrationEffect.Composition.PRIMITIVE_CLICK, scale = scaled((firstScale * 0.94f).coerceAtLeast(0.55f))),
                RichHapticStep(VibrationEffect.Composition.PRIMITIVE_CLICK, scale = scaled(secondScale), delayMs = delayMs),
            )
            hasTick -> listOf(
                RichHapticStep(VibrationEffect.Composition.PRIMITIVE_TICK, scale = scaled(firstScale)),
                RichHapticStep(VibrationEffect.Composition.PRIMITIVE_TICK, scale = scaled(secondScale), delayMs = delayMs),
            )
            else -> emptyList()
        }
    }

    return when (pattern) {
        AppRichHapticPattern.SELECTION_TICK -> singleFineTick(tickScale = 0.34f, lowTickScale = 0.44f)
        AppRichHapticPattern.SEEK_TICK -> singleFineTick(tickScale = 0.38f, lowTickScale = 0.48f)
        AppRichHapticPattern.NAVIGATION_TAP -> singleTickFirst(tickScale = 0.56f, clickScale = 0.44f)
        AppRichHapticPattern.MENU_TICK -> singleTickFirst(tickScale = 0.50f, clickScale = 0.40f)
        AppRichHapticPattern.TOGGLE_OFF -> when {
            VibrationEffect.Composition.PRIMITIVE_TICK in supportedPrimitives ->
                listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_TICK, scale = scaled(0.44f)))
            VibrationEffect.Composition.PRIMITIVE_CLICK in supportedPrimitives ->
                listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_CLICK, scale = scaled(0.36f)))
            VibrationEffect.Composition.PRIMITIVE_QUICK_FALL in supportedPrimitives ->
                listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, scale = scaled(0.46f)))
            else -> emptyList()
        }
        AppRichHapticPattern.CONTROL_TAP -> singleClickFirst(clickScale = 0.52f, tickScale = 0.60f)
        AppRichHapticPattern.TOGGLE_ON -> singleClickFirst(clickScale = 0.68f, tickScale = 0.72f)
        AppRichHapticPattern.BOUNDARY_SNAP -> when {
            VibrationEffect.Composition.PRIMITIVE_THUD in supportedPrimitives ->
                listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_THUD, scale = scaled(0.68f)))
            else -> singleClickFirst(clickScale = 0.64f, tickScale = 0.70f)
        }
        AppRichHapticPattern.ACTION_CONFIRM -> singleClickFirst(clickScale = 0.78f, tickScale = 0.82f)
        AppRichHapticPattern.SEEK_SNAP -> singleClickFirst(clickScale = 0.82f, tickScale = 0.84f)
        AppRichHapticPattern.LONG_PRESS_SNAP -> singleClickFirst(clickScale = 0.86f, tickScale = 0.88f)
        AppRichHapticPattern.TRIPLE_CHARGE_LOW -> singleFineTick(tickScale = 0.34f, lowTickScale = 0.42f)
        AppRichHapticPattern.TRIPLE_CHARGE_MID -> when {
            VibrationEffect.Composition.PRIMITIVE_TICK in supportedPrimitives ->
                listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_TICK, scale = scaled(0.58f)))
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK in supportedPrimitives ->
                listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scale = scaled(0.68f)))
            VibrationEffect.Composition.PRIMITIVE_CLICK in supportedPrimitives ->
                listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_CLICK, scale = scaled(0.50f)))
            else -> emptyList()
        }
        AppRichHapticPattern.TRIPLE_CHARGE_HIGH -> when {
            VibrationEffect.Composition.PRIMITIVE_QUICK_RISE in supportedPrimitives ->
                listOf(RichHapticStep(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, scale = scaled(0.78f)))
            else -> singleClickFirst(clickScale = 0.76f, tickScale = 0.82f)
        }
        AppRichHapticPattern.ERROR_REJECT -> {
            val primitive = when {
                VibrationEffect.Composition.PRIMITIVE_CLICK in supportedPrimitives ->
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                VibrationEffect.Composition.PRIMITIVE_TICK in supportedPrimitives ->
                    VibrationEffect.Composition.PRIMITIVE_TICK
                else -> return emptyList()
            }
            listOf(
                RichHapticStep(primitiveId = primitive, scale = scaled(0.70f)),
                RichHapticStep(primitiveId = primitive, scale = scaled(0.88f), delayMs = 36),
            )
        }
        AppRichHapticPattern.TRIPLE_COMPLETE -> risingSnapPair(firstScale = 0.64f, secondScale = 1.0f, delayMs = 28)
        AppRichHapticPattern.GLASS_SNAP -> when {
            VibrationEffect.Composition.PRIMITIVE_CLICK in supportedPrimitives &&
                VibrationEffect.Composition.PRIMITIVE_TICK in supportedPrimitives -> listOf(
                RichHapticStep(VibrationEffect.Composition.PRIMITIVE_CLICK, scale = scaled(0.78f)),
                RichHapticStep(VibrationEffect.Composition.PRIMITIVE_TICK, scale = scaled(0.46f), delayMs = 24),
            )
            else -> singleClickFirst(clickScale = 0.78f, tickScale = 0.75f)
        }
        AppRichHapticPattern.SPEED_LOCK -> when {
            VibrationEffect.Composition.PRIMITIVE_QUICK_RISE in supportedPrimitives &&
                VibrationEffect.Composition.PRIMITIVE_CLICK in supportedPrimitives -> listOf(
                RichHapticStep(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, scale = scaled(0.62f)),
                RichHapticStep(VibrationEffect.Composition.PRIMITIVE_CLICK, scale = scaled(0.88f), delayMs = 28),
            )
            else -> risingSnapPair(firstScale = 0.64f, secondScale = 0.86f, delayMs = 28)
        }
    }
}

/**
 * Tier 2：设备未暴露 Composition 原语、但 HAL 确认支持 Predefined 效果时，
 * 直接调用硬件标定的 EFFECT_* 短脉冲，避免走系统泛用回退波。
 */
fun resolveRichHapticPredefinedEffect(
    pattern: AppRichHapticPattern,
    supportedEffects: Set<Int>,
    texture: AppHapticTexture = AppHapticTexture.CRISP_TIGHT,
): Int? {
    if (supportedEffects.isEmpty()) return null
    val candidates = when (pattern) {
        AppRichHapticPattern.SELECTION_TICK,
        AppRichHapticPattern.SEEK_TICK,
        AppRichHapticPattern.NAVIGATION_TAP,
        AppRichHapticPattern.MENU_TICK,
        AppRichHapticPattern.TOGGLE_OFF,
        AppRichHapticPattern.TRIPLE_CHARGE_LOW,
        AppRichHapticPattern.TRIPLE_CHARGE_MID,
        -> intArrayOf(VibrationEffect.EFFECT_TICK)

        AppRichHapticPattern.CONTROL_TAP,
        AppRichHapticPattern.BOUNDARY_SNAP,
        AppRichHapticPattern.GLASS_SNAP,
        -> if (texture == AppHapticTexture.SOFT_BALANCED) {
            intArrayOf(VibrationEffect.EFFECT_TICK, VibrationEffect.EFFECT_CLICK)
        } else {
            intArrayOf(VibrationEffect.EFFECT_CLICK)
        }

        AppRichHapticPattern.TOGGLE_ON,
        AppRichHapticPattern.TRIPLE_CHARGE_HIGH,
        -> intArrayOf(VibrationEffect.EFFECT_CLICK)

        AppRichHapticPattern.ACTION_CONFIRM -> if (texture == AppHapticTexture.SOFT_BALANCED) {
            intArrayOf(VibrationEffect.EFFECT_TICK)
        } else {
            intArrayOf(VibrationEffect.EFFECT_CLICK, VibrationEffect.EFFECT_HEAVY_CLICK)
        }

        AppRichHapticPattern.SEEK_SNAP -> if (texture == AppHapticTexture.SOFT_BALANCED) {
            intArrayOf(VibrationEffect.EFFECT_CLICK)
        } else {
            intArrayOf(VibrationEffect.EFFECT_CLICK, VibrationEffect.EFFECT_HEAVY_CLICK)
        }

        AppRichHapticPattern.LONG_PRESS_SNAP -> if (texture == AppHapticTexture.SOFT_BALANCED) {
            intArrayOf(VibrationEffect.EFFECT_CLICK, VibrationEffect.EFFECT_HEAVY_CLICK)
        } else {
            intArrayOf(VibrationEffect.EFFECT_HEAVY_CLICK, VibrationEffect.EFFECT_CLICK)
        }

        AppRichHapticPattern.ERROR_REJECT,
        AppRichHapticPattern.TRIPLE_COMPLETE,
        AppRichHapticPattern.SPEED_LOCK,
        -> intArrayOf(
            VibrationEffect.EFFECT_DOUBLE_CLICK,
            VibrationEffect.EFFECT_HEAVY_CLICK,
            VibrationEffect.EFFECT_CLICK,
        )
    }
    return candidates.firstOrNull { it in supportedEffects }
}

/**
 * Tier 3：最终回退到 View.performHapticFeedback。
 * 避开 TEXT_HANDLE_MOVE / CONFIRM / SEGMENT_TICK 等在部分 ROM 上偏虚或拖尾的常量，
 * 优先选用全平台更紧致干脆的 CLOCK_TICK / KEYBOARD_TAP / CONTEXT_CLICK。
 */
internal fun resolveRichHapticFallbackConstant(
    pattern: AppRichHapticPattern,
    sdkInt: Int = Build.VERSION.SDK_INT,
    texture: AppHapticTexture = AppHapticTexture.CRISP_TIGHT,
): Int = when (pattern) {
    AppRichHapticPattern.SELECTION_TICK,
    AppRichHapticPattern.SEEK_TICK,
    AppRichHapticPattern.NAVIGATION_TAP,
    AppRichHapticPattern.MENU_TICK,
    AppRichHapticPattern.TOGGLE_OFF,
    AppRichHapticPattern.TRIPLE_CHARGE_LOW,
    -> HapticFeedbackConstants.CLOCK_TICK

    AppRichHapticPattern.CONTROL_TAP,
    AppRichHapticPattern.TOGGLE_ON,
    AppRichHapticPattern.TRIPLE_CHARGE_MID,
    AppRichHapticPattern.TRIPLE_CHARGE_HIGH,
    -> if (texture == AppHapticTexture.SOFT_BALANCED) {
        HapticFeedbackConstants.CLOCK_TICK
    } else {
        HapticFeedbackConstants.KEYBOARD_TAP
    }

    AppRichHapticPattern.ACTION_CONFIRM,
    AppRichHapticPattern.BOUNDARY_SNAP,
    AppRichHapticPattern.SEEK_SNAP,
    AppRichHapticPattern.LONG_PRESS_SNAP,
    AppRichHapticPattern.GLASS_SNAP,
    -> if (texture == AppHapticTexture.SOFT_BALANCED) {
        HapticFeedbackConstants.KEYBOARD_TAP
    } else {
        HapticFeedbackConstants.CONTEXT_CLICK
    }

    AppRichHapticPattern.TRIPLE_COMPLETE,
    AppRichHapticPattern.SPEED_LOCK,
    -> HapticFeedbackConstants.CONTEXT_CLICK

    AppRichHapticPattern.ERROR_REJECT -> if (sdkInt >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.REJECT
    } else {
        HapticFeedbackConstants.LONG_PRESS
    }
}

/** 本机马达当前生效的硬件触感分级。 */
enum class AppHapticHardwareTier {
    ENVELOPE_API36,
    COMPOSITION_PRIMITIVES,
    PREDEFINED_HAL,
    VIEW_FALLBACK,
    UNAVAILABLE,
    PROBING,
}

/** 只读马达能力诊断快照，供触感设置页展示当前设备实际命中的硬件路径。 */
data class AppHapticHardwareDiagnostics(
    val tier: AppHapticHardwareTier,
    val hasVibrator: Boolean,
    val hasAmplitudeControl: Boolean,
    val supportedPrimitiveNames: List<String>,
    val supportedPredefinedNames: List<String>,
    val envelopeMaxSize: Int? = null,
    val envelopeMinSegmentMs: Long? = null,
)

fun resolveHapticHardwareDiagnostics(
    hasVibrator: Boolean,
    hasAmplitudeControl: Boolean,
    supportedPrimitives: Set<Int>,
    supportedPredefinedEffects: Set<Int>,
    envelopeCapabilities: RichHapticEnvelopeCapabilities?,
): AppHapticHardwareDiagnostics {
    val primitiveNames = buildList {
        if (VibrationEffect.Composition.PRIMITIVE_CLICK in supportedPrimitives) add("CLICK")
        if (VibrationEffect.Composition.PRIMITIVE_TICK in supportedPrimitives) add("TICK")
        if (VibrationEffect.Composition.PRIMITIVE_LOW_TICK in supportedPrimitives) add("LOW_TICK")
        if (VibrationEffect.Composition.PRIMITIVE_THUD in supportedPrimitives) add("THUD")
        if (VibrationEffect.Composition.PRIMITIVE_QUICK_RISE in supportedPrimitives) add("QUICK_RISE")
        if (VibrationEffect.Composition.PRIMITIVE_QUICK_FALL in supportedPrimitives) add("QUICK_FALL")
    }
    val predefinedNames = buildList {
        if (VibrationEffect.EFFECT_TICK in supportedPredefinedEffects) add("TICK")
        if (VibrationEffect.EFFECT_CLICK in supportedPredefinedEffects) add("CLICK")
        if (VibrationEffect.EFFECT_HEAVY_CLICK in supportedPredefinedEffects) add("HEAVY_CLICK")
        if (VibrationEffect.EFFECT_DOUBLE_CLICK in supportedPredefinedEffects) add("DOUBLE_CLICK")
    }
    val tier = when {
        !hasVibrator -> AppHapticHardwareTier.UNAVAILABLE
        envelopeCapabilities?.isValid == true -> AppHapticHardwareTier.ENVELOPE_API36
        primitiveNames.isNotEmpty() -> AppHapticHardwareTier.COMPOSITION_PRIMITIVES
        predefinedNames.isNotEmpty() -> AppHapticHardwareTier.PREDEFINED_HAL
        else -> AppHapticHardwareTier.VIEW_FALLBACK
    }
    return AppHapticHardwareDiagnostics(
        tier = tier,
        hasVibrator = hasVibrator,
        hasAmplitudeControl = hasAmplitudeControl,
        supportedPrimitiveNames = primitiveNames,
        supportedPredefinedNames = predefinedNames,
        envelopeMaxSize = envelopeCapabilities?.takeIf { it.isValid }?.maxSize,
        envelopeMinSegmentMs = envelopeCapabilities?.takeIf { it.isValid }?.minControlPointDurationMillis,
    )
}

internal object RichHapticEngine {
    private data class Capabilities(
        val vibrator: Vibrator?,
        val hasAmplitudeControl: Boolean,
        val supportedPrimitives: Set<Int>,
        val supportedPredefinedEffects: Set<Int>,
        val envelopeCapabilities: RichHapticEnvelopeCapabilities?,
    )

    @Volatile
    private var cachedCapabilities: Capabilities? = null
    private val diagnosticsFlow = MutableStateFlow(
        AppHapticHardwareDiagnostics(
            tier = AppHapticHardwareTier.PROBING,
            hasVibrator = true,
            hasAmplitudeControl = false,
            supportedPrimitiveNames = emptyList(),
            supportedPredefinedNames = emptyList(),
        ),
    )
    @Volatile
    private var legacyTouchFeedbackEnabled: Boolean? = null
    private val legacyTouchAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    suspend fun observeSystemTouchFeedback(context: Context) = withContext(Dispatchers.IO) {
        val resolved = resolveCapabilities(context)
        cachedCapabilities = resolved
        diagnosticsFlow.value = resolveHapticHardwareDiagnostics(
            hasVibrator = resolved.vibrator != null,
            hasAmplitudeControl = resolved.hasAmplitudeControl,
            supportedPrimitives = resolved.supportedPrimitives,
            supportedPredefinedEffects = resolved.supportedPredefinedEffects,
            envelopeCapabilities = resolved.envelopeCapabilities,
        )
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.R until Build.VERSION_CODES.TIRAMISU) {
            observeLegacyTouchFeedback(context)
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun observeLegacyTouchFeedback(context: Context) {
        val resolver = context.contentResolver
        val setting = Settings.System.HAPTIC_FEEDBACK_ENABLED
        callbackFlow {
            val observer = object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) {
                    trySend(Unit)
                }
            }
            resolver.registerContentObserver(Settings.System.getUriFor(setting), false, observer)
            trySend(Unit)
            awaitClose { resolver.unregisterContentObserver(observer) }
        }.conflate().collect {
            legacyTouchFeedbackEnabled = Settings.System.getInt(resolver, setting, 1) != 0
        }
    }

    private fun resolveCapabilities(appContext: Context): Capabilities {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        val activeVibrator = vibrator?.takeIf { it.hasVibrator() }
        val hasAmplitudeControl = activeVibrator?.let {
            runCatching { it.hasAmplitudeControl() }.getOrDefault(false)
        } ?: false
        val supportedPrimitives = if (activeVibrator != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            buildSet {
                val candidates = buildList {
                    add(VibrationEffect.Composition.PRIMITIVE_CLICK)
                    add(VibrationEffect.Composition.PRIMITIVE_TICK)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        add(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
                        add(VibrationEffect.Composition.PRIMITIVE_THUD)
                        add(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)
                        add(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL)
                    }
                }
                val supportFlags = activeVibrator.arePrimitivesSupported(*candidates.toIntArray())
                candidates.forEachIndexed { index, primitive ->
                    if (index < supportFlags.size && supportFlags[index]) {
                        add(primitive)
                    }
                }
            }
        } else {
            emptySet()
        }
        val supportedPredefinedEffects = if (activeVibrator != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            buildSet {
                val candidates = intArrayOf(
                    VibrationEffect.EFFECT_TICK,
                    VibrationEffect.EFFECT_CLICK,
                    VibrationEffect.EFFECT_HEAVY_CLICK,
                    VibrationEffect.EFFECT_DOUBLE_CLICK,
                )
                val supportFlags = activeVibrator.areEffectsSupported(*candidates)
                candidates.forEachIndexed { index, effectId ->
                    if (index < supportFlags.size && supportFlags[index] == Vibrator.VIBRATION_EFFECT_SUPPORT_YES) {
                        add(effectId)
                    }
                }
            }
        } else {
            emptySet()
        }
        val envelopeCapabilities = if (
            activeVibrator != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
            activeVibrator.areEnvelopeEffectsSupported()
        ) {
            activeVibrator.envelopeEffectInfo?.let { info ->
                RichHapticEnvelopeCapabilities(
                    maxSize = info.maxSize,
                    minControlPointDurationMillis = info.minControlPointDurationMillis,
                    maxControlPointDurationMillis = info.maxControlPointDurationMillis,
                    maxDurationMillis = info.maxDurationMillis,
                ).takeIf { it.isValid }
            }
        } else {
            null
        }
        return Capabilities(
            vibrator = activeVibrator,
            hasAmplitudeControl = hasAmplitudeControl,
            supportedPrimitives = supportedPrimitives,
            supportedPredefinedEffects = supportedPredefinedEffects,
            envelopeCapabilities = envelopeCapabilities,
        )
    }

    fun currentDiagnostics(): AppHapticHardwareDiagnostics = diagnosticsFlow.value

    fun observeDiagnostics(): StateFlow<AppHapticHardwareDiagnostics> = diagnosticsFlow.asStateFlow()

    private fun vibrateWithTouchAttributes(
        vibrator: Vibrator,
        effect: VibrationEffect,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_TOUCH)
                .build()
            vibrator.vibrate(effect, attrs)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, legacyTouchAttributes)
        }
    }

    fun perform(
        view: View,
        pattern: AppRichHapticPattern,
        texture: AppHapticTexture = AppHapticTexture.CRISP_TIGHT,
        intensityMultiplier: Float = 1f,
    ) {
        if (!view.isHapticFeedbackEnabled) return
        val platformManagesTouchFeedback = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val legacyTouchEnabled = legacyTouchFeedbackEnabled
        if (!platformManagesTouchFeedback && legacyTouchEnabled == false) return

        val caps = cachedCapabilities
        val vibrator = caps?.vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && caps != null && vibrator != null &&
            (platformManagesTouchFeedback || legacyTouchEnabled == true)
        ) {
            val envelopeCaps = caps.envelopeCapabilities
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && envelopeCaps != null) {
                val envelopeSpec = resolveRichHapticEnvelopeSpec(
                    pattern = pattern,
                    texture = texture,
                    intensityMultiplier = intensityMultiplier,
                    capabilities = envelopeCaps,
                )
                if (envelopeSpec != null && envelopeSpec.points.isNotEmpty()) {
                    val builder = VibrationEffect.BasicEnvelopeBuilder()
                        .setInitialSharpness(envelopeSpec.initialSharpness)
                    envelopeSpec.points.forEach { point ->
                        builder.addControlPoint(point.intensity, point.sharpness, point.durationMs)
                    }
                    vibrateWithTouchAttributes(vibrator, builder.build())
                    return
                }
            }
            val steps = resolveRichHapticSteps(pattern, caps.supportedPrimitives, texture, intensityMultiplier)
            if (steps.isNotEmpty()) {
                val composition = VibrationEffect.startComposition()
                steps.forEach { step ->
                    composition.addPrimitive(step.primitiveId, step.scale, step.delayMs)
                }
                vibrateWithTouchAttributes(vibrator, composition.compose())
                return
            }
            val predefinedEffectId = resolveRichHapticPredefinedEffect(pattern, caps.supportedPredefinedEffects, texture)
            if (predefinedEffectId != null) {
                vibrateWithTouchAttributes(vibrator, VibrationEffect.createPredefined(predefinedEffectId))
                return
            }
        }
        view.performHapticFeedback(resolveRichHapticFallbackConstant(pattern, texture = texture))
    }
}

/** 由应用进程作用域运行，Android 11–12L 持续监听系统触感开关。 */
suspend fun observeSystemTouchFeedback(context: Context) {
    RichHapticEngine.observeSystemTouchFeedback(context)
}

/** 读取当前设备的马达能力诊断快照（不会触发主线程 Binder 查询）。 */
fun currentHapticHardwareDiagnostics(): AppHapticHardwareDiagnostics =
    RichHapticEngine.currentDiagnostics()

/** 订阅设备马达能力诊断流，冷启动异步探测完成后自动刷新，无轮询开销。 */
fun observeHapticHardwareDiagnostics(): StateFlow<AppHapticHardwareDiagnostics> =
    RichHapticEngine.observeDiagnostics()

/** 供跨模块在既有开关与节流约束下直接派发紧致触感。 */
fun performRichHapticFeedback(
    view: View,
    pattern: AppRichHapticPattern,
    texture: AppHapticTexture = AppHapticTexture.CRISP_TIGHT,
    intensityMultiplier: Float = 1f,
) {
    RichHapticEngine.perform(
        view = view,
        pattern = pattern,
        texture = texture,
        intensityMultiplier = intensityMultiplier,
    )
}

/** 供滚轮、进度条等连续刻度场景派发速度自适应振幅衰减的紧致触感。 */
@Composable
fun rememberVelocityAdaptiveTickHaptic(
    scene: AppHapticScene,
    pattern: AppRichHapticPattern = AppRichHapticPattern.SELECTION_TICK,
    minIntervalMs: Long = 22L,
    crispIntervalMs: Long = 140L,
): () -> Unit {
    val view = LocalView.current
    val config by rememberUpdatedState(LocalAppThemeConfig.current)
    val tracker = remember(scene, minIntervalMs, crispIntervalMs) {
        AppVelocityAdaptiveTickTracker(
            minIntervalMs = minIntervalMs,
            crispIntervalMs = crispIntervalMs,
        )
    }
    return remember(view, scene, pattern, tracker) {
        {
            if (config.hapticFeedbackEnabled && config.hapticSettings.isEnabled(scene)) {
                val scale = tracker.nextScaleOrNull(android.os.SystemClock.uptimeMillis())
                if (scale != null) {
                    AppActionHaptics.dispatch {
                        RichHapticEngine.perform(
                            view = view,
                            pattern = pattern,
                            texture = config.hapticTexture,
                            intensityMultiplier = scale,
                        )
                    }
                }
            } else {
                AppActionHaptics.suppressCurrentActionFeedback()
            }
        }
    }
}

/**
 * 复用既有 AppHapticScene 位掩码与 AppActionHaptics 去重边界的高阶线性马达触感入口。
 */
@Composable
fun rememberRichHapticFeedback(
    scene: AppHapticScene,
): (AppRichHapticPattern) -> Unit {
    val scaled = rememberScaledRichHapticFeedback(scene = scene)
    return remember(scaled) { { pattern -> scaled(pattern, 1f) } }
}

/** 支持按连续进度传入强度乘数的高阶线性马达触感入口（供长按三连等连续包络使用）。 */
@Composable
fun rememberScaledRichHapticFeedback(
    scene: AppHapticScene,
): (AppRichHapticPattern, Float) -> Unit {
    val view = LocalView.current
    val config by rememberUpdatedState(LocalAppThemeConfig.current)
    return remember(view, scene) {
        { pattern, intensityMultiplier ->
            if (config.hapticFeedbackEnabled && config.hapticSettings.isEnabled(scene)) {
                AppActionHaptics.dispatch {
                    RichHapticEngine.perform(
                        view = view,
                        pattern = pattern,
                        texture = config.hapticTexture,
                        intensityMultiplier = intensityMultiplier,
                    )
                }
            } else {
                AppActionHaptics.suppressCurrentActionFeedback()
            }
        }
    }
}
