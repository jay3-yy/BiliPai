package com.android.purebilibili.core.player

/**
 * 拖动进度条的刻度触感节流：目标位置跨过整秒时触发一次，最短间隔由 [minIntervalMs] 控制（默认 60ms，
 * 搭配速度自适应触感追踪器时可传入与其一致的最小间隔避免双层限频截断衰减曲线），同一秒内按住不重复触发。
 */
internal class SeekTickHapticPolicy(
    private val minIntervalMs: Long = 60L,
) {
    private var durationMs = 0L
    private var previousSecond = 0L
    private var lastFeedbackMs = 0L

    fun start(positionMs: Long, durationMs: Long, nowMs: Long): Boolean {
        this.durationMs = durationMs.coerceAtLeast(0L)
        previousSecond = positionMs.coerceIn(0L, this.durationMs) / 1_000L
        lastFeedbackMs = nowMs
        return this.durationMs > 0L
    }

    fun update(positionMs: Long, nowMs: Long): Boolean {
        if (durationMs <= 0L) return false
        val second = positionMs.coerceIn(0L, durationMs) / 1_000L
        val crossed = second != previousSecond
        previousSecond = second
        if (!crossed || nowMs - lastFeedbackMs < minIntervalMs) return false
        lastFeedbackMs = nowMs
        return true
    }

    fun finish() {
        durationMs = 0L
    }
}
