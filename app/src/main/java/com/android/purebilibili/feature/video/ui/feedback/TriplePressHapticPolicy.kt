package com.android.purebilibili.feature.video.ui.feedback

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.android.purebilibili.core.ui.AppRichHapticPattern
import kotlinx.coroutines.delay

/**
 * 间隔逐步收紧的蓄力进度节点（0.18 -> 0.17 -> 0.16 -> 0.14 -> 0.10 -> 0.09）：
 * 在保持「能量逐步加速蓄满」机械节奏的同时，确保最短 900ms 三连蓄力的末尾间距（>= 81ms）
 * 完整容纳 Android 16 单段触感包络（60ms）而不被后一段或完成脉冲中途截断。
 */
internal val TRIPLE_PRESS_CHARGE_CHECKPOINTS = floatArrayOf(
    0.16f, 0.34f, 0.51f, 0.67f, 0.81f, 0.91f,
)

internal const val TRIPLE_PRESS_COMPLETE_SECOND_PULSE_DELAY_MS = 65L

internal enum class TriplePressHapticCue {
    ChargeTick,
    Complete,
}

/**
 * 追踪一次长按三连蓄力过程中的进度节点跨越；单调递增、不重复触发，中途松手调用 [reset] 清零。
 */
internal class TriplePressHapticCadenceTracker(
    private val checkpoints: FloatArray = TRIPLE_PRESS_CHARGE_CHECKPOINTS,
) {
    private var lastTriggeredIndex: Int = -1
    private var completed: Boolean = false

    fun reset() {
        lastTriggeredIndex = -1
        completed = false
    }

    fun onProgress(progress: Float): TriplePressHapticCue? {
        if (completed) return null
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped >= 1f) {
            completed = true
            lastTriggeredIndex = checkpoints.lastIndex
            return TriplePressHapticCue.Complete
        }
        var highestCrossed = -1
        for (index in checkpoints.indices) {
            if (clamped >= checkpoints[index]) {
                highestCrossed = index
            } else {
                break
            }
        }
        if (highestCrossed > lastTriggeredIndex) {
            lastTriggeredIndex = highestCrossed
            return TriplePressHapticCue.ChargeTick
        }
        return null
    }
}

internal fun resolveTripleChargeRichPattern(progress: Float): AppRichHapticPattern = when {
    progress < 0.45f -> AppRichHapticPattern.TRIPLE_CHARGE_LOW
    progress < 0.75f -> AppRichHapticPattern.TRIPLE_CHARGE_MID
    else -> AppRichHapticPattern.TRIPLE_CHARGE_HIGH
}

/** 随蓄力进度连续递增的包络强度乘数（0.66f..1.0f），使同档位内相邻节点同样呈渐强手感。 */
internal fun resolveTripleChargeIntensityMultiplier(progress: Float): Float {
    val clamped = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    return 0.66f + 0.34f * clamped
}

internal fun performTriplePressRichHapticCue(
    richHaptics: (AppRichHapticPattern) -> Unit,
    cue: TriplePressHapticCue,
    progress: Float,
) {
    when (cue) {
        TriplePressHapticCue.ChargeTick -> richHaptics(resolveTripleChargeRichPattern(progress))
        TriplePressHapticCue.Complete -> richHaptics(AppRichHapticPattern.TRIPLE_COMPLETE)
    }
}

internal fun performTriplePressScaledRichHapticCue(
    richHaptics: (AppRichHapticPattern, Float) -> Unit,
    cue: TriplePressHapticCue,
    progress: Float,
) {
    when (cue) {
        TriplePressHapticCue.ChargeTick -> richHaptics(
            resolveTripleChargeRichPattern(progress),
            resolveTripleChargeIntensityMultiplier(progress),
        )
        TriplePressHapticCue.Complete -> richHaptics(AppRichHapticPattern.TRIPLE_COMPLETE, 1f)
    }
}

internal suspend fun performTriplePressHapticCue(
    haptics: HapticFeedback,
    cue: TriplePressHapticCue,
) {
    when (cue) {
        TriplePressHapticCue.ChargeTick -> {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        TriplePressHapticCue.Complete -> {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(TRIPLE_PRESS_COMPLETE_SECOND_PULSE_DELAY_MS)
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
}
