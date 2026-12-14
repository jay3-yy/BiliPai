package com.android.purebilibili.core.ui.transition

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FloatSpringSpec
import com.android.purebilibili.core.store.CardTransitionMotionConfig
import kotlin.math.roundToInt

/** 预览和安卓共享容器都按当前窗口修正一次时长，拖动时直接使用手势深度。 */
internal class CardMotionTiming(input: CardTransitionMotionConfig, val enterMs: Int) {
    val config = input.normalized()
    // 仅调节散焦或屏幕适配时，设置行、直播等入口继续使用各自的默认手感。
    val hasCustomTiming = !config.copy(
        blurRhythm = CardTransitionMotionConfig.Standard.blurRhythm,
        largeScreenDurationScalingEnabled = true,
    ).isDefaultStandard
    val returnMs = (enterMs * this.config.returnDurationRatio).roundToInt()
        .coerceAtLeast(VideoHeroMotionTokens.RETURN_MIN_MS)
    private val response = (300f / returnMs).coerceIn(0.65f, 1.35f)
    val commitStiffness = (if (config.springEnabled) config.springStiffness else 390f) * response * response
    val commitDamping = if (config.springEnabled) config.springDamping.coerceAtLeast(1f) else 1f
    val enter = resolveCardTransitionEnterEasing(this.config)
    val exit = if (this.config.springEnabled) enter else resolveCardTransitionReturnEasing(this.config)

    fun openness(elapsed: Float, returning: Boolean): Float {
        val t = elapsed.coerceIn(0f, 1f)
        return if (returning) 1f - exit.transform(t) else enter.transform(t)
    }
}

/** 导航深度到达端点即卸载页面。外壳采用单调的弹簧响应，额外弹性只给内部内容。 */
internal class CardSpringEasing(config: CardTransitionMotionConfig) : Easing {
    private val effectiveDamping = config.springDamping.coerceAtLeast(1f)
    private val rawDamping = config.springDamping.coerceAtMost(1f)
    private val stiffness = config.springStiffness
    private val response = FloatSpringSpec(
        dampingRatio = effectiveDamping,
        stiffness = stiffness,
    )
    private val window = (360f / rawDamping).roundToInt() * 1_000_000L
    private val end = response.getValueFromNanos(window, 0f, 1f, 0f)

    override fun transform(fraction: Float): Float {
        if (fraction <= 0f || fraction >= 1f) return fraction.coerceIn(0f, 1f)
        val nanos = (window.toDouble() * fraction).toLong()
        val start = nanos / 1_000_000L * 1_000_000L
        val a = response.getValueFromNanos(start, 0f, 1f, 0f)
        val b = response.getValueFromNanos(start + 1_000_000L, 0f, 1f, 0f)
        return ((a + (b - a) * ((nanos - start) / 1_000_000f)) / end).coerceIn(0f, 1f)
    }

    override fun equals(other: Any?): Boolean =
        this === other || (
            other is CardSpringEasing &&
                effectiveDamping == other.effectiveDamping &&
                rawDamping == other.rawDamping &&
                stiffness == other.stiffness
            )

    override fun hashCode(): Int {
        var result = effectiveDamping.hashCode()
        result = 31 * result + rawDamping.hashCode()
        result = 31 * result + stiffness.hashCode()
        return result
    }
}

internal fun cardMotionInnerScale(config: CardTransitionMotionConfig, open: Float): Float {
    if (!config.springEnabled || config.springDamping >= 1f) return 1f
    val t = open.coerceIn(0f, 1f)
    return 1f + (1f - config.springDamping) * 0.4f * t * (1f - t)
}
