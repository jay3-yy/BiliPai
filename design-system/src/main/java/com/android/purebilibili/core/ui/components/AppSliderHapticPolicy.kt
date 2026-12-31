package com.android.purebilibili.core.ui.components

import com.android.purebilibili.core.ui.AppVelocityAdaptiveTickTracker

internal sealed interface AppSliderHapticCue {
    data class Tick(val intensityMultiplier: Float) : AppSliderHapticCue
    data object Boundary : AppSliderHapticCue
}

/**
 * 滑块刻度与两端边界触感策略：
 * - 中间分档按拖动速度自适应衰减振幅，快速滑动不糊成蜂鸣，慢速精调保持清脆颗粒；
 * - 首次触达 0% / 100% 边界时突破普通刻度冷却发一次撞停确认，并锁存边界防止指尖微颤连振。
 */
internal class AppSliderHapticPolicy(
    minIntervalMs: Long = 24L,
    crispIntervalMs: Long = 140L,
) {
    private val velocityTracker = AppVelocityAdaptiveTickTracker(
        minIntervalMs = minIntervalMs,
        crispIntervalMs = crispIntervalMs,
    )
    private var initialized: Boolean = false
    private var lastBucket: Int = -1
    private var latchedBoundary: Int? = null

    fun syncValue(
        value: Float,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
    ) {
        val progress = normalizedProgress(value, valueRange) ?: return
        val bucketCount = resolveBucketCount(steps)
        lastBucket = resolveBucket(progress, bucketCount)
        latchedBoundary = resolveBoundary(progress)
        initialized = true
    }

    fun onValueChange(
        nextValue: Float,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        nowMs: Long,
    ): AppSliderHapticCue? {
        val progress = normalizedProgress(nextValue, valueRange) ?: return null
        val bucketCount = resolveBucketCount(steps)
        val bucket = resolveBucket(progress, bucketCount)
        val boundary = resolveBoundary(progress)
        if (!initialized) {
            initialized = true
            lastBucket = bucket
            latchedBoundary = boundary
            return null
        }

        // 离开边界一定滞回距离（连续滑块 3%，离散档位离开首尾格）后再解锁，避免边界回抖重复确认。
        when (latchedBoundary) {
            -1 -> if ((steps > 0 && bucket > 0) || progress >= 0.03f) latchedBoundary = null
            1 -> if ((steps > 0 && bucket < bucketCount) || progress <= 0.97f) latchedBoundary = null
            else -> Unit
        }

        if (boundary != null) {
            lastBucket = bucket
            if (latchedBoundary == boundary) return null
            latchedBoundary = boundary
            // 记录本次边界时刻，避免紧邻帧反向微移立刻追加普通刻度。
            velocityTracker.nextScaleOrNull(nowMs)
            return AppSliderHapticCue.Boundary
        }

        // 连续滑块仍在边界滞回死区内（0..3% 或 97..100%）的微幅抖动不触发跨档刻度。
        if (steps <= 0 && latchedBoundary != null) {
            lastBucket = bucket
            return null
        }

        if (bucket == lastBucket) return null
        lastBucket = bucket
        val scale = velocityTracker.nextScaleOrNull(nowMs) ?: return null
        return AppSliderHapticCue.Tick(scale)
    }

    fun onDragFinished() {
        velocityTracker.reset()
    }

    private fun resolveBucketCount(steps: Int): Int = (steps + 1).takeIf { steps > 0 } ?: 20

    private fun resolveBucket(progress: Float, bucketCount: Int): Int =
        (progress * bucketCount).toInt().coerceIn(0, bucketCount)

    private fun resolveBoundary(progress: Float): Int? = when {
        progress <= 0.0001f -> -1
        progress >= 0.9999f -> 1
        else -> null
    }

    private fun normalizedProgress(
        value: Float,
        valueRange: ClosedFloatingPointRange<Float>,
    ): Float? {
        if (!value.isFinite() || !valueRange.start.isFinite() || !valueRange.endInclusive.isFinite()) {
            return null
        }
        val span = valueRange.endInclusive - valueRange.start
        if (span <= 0f) return null
        return ((value - valueRange.start) / span).coerceIn(0f, 1f)
    }
}
