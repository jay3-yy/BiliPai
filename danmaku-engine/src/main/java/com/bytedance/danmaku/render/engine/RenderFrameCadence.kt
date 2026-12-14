package com.bytedance.danmaku.render.engine

/** 以目标时间线选取 VSync。保留小数余量，90Hz 上的 60fps 不会退成每两帧一次。 */
internal class RenderFrameCadence {
    private var lastFrameNs = Long.MIN_VALUE
    private var nextFrameNs = Long.MIN_VALUE
    private var intervalNs = 0L
    private var toleranceNs = 0L

    fun updateCadence(targetFps: Float, displayHz: Float = 0f) {
        val limited = targetFps.isFinite() && targetFps > 0f &&
            (!displayHz.isFinite() || displayHz <= 0f || displayHz > targetFps + 1.5f)
        val interval = if (limited) (1_000_000_000.0 / targetFps).toLong() else 0L
        if (intervalNs == interval) return
        intervalNs = interval
        toleranceNs = minOf(interval / 16, 500_000L)
        nextFrameNs = Long.MIN_VALUE
    }

    fun shouldRender(frameTimeNs: Long): Boolean =
        frameTimeNs > lastFrameNs && (intervalNs == 0L || frameTimeNs + toleranceNs >= nextFrameNs)

    fun onFrame(frameTimeNs: Long) {
        lastFrameNs = frameTimeNs
        if (intervalNs == 0L) return
        // 暂停、遮挡或长帧后重新起算，禁止补画积压帧。
        nextFrameNs = if (nextFrameNs == Long.MIN_VALUE || frameTimeNs - nextFrameNs >= intervalNs) {
            frameTimeNs + intervalNs
        } else {
            nextFrameNs + intervalNs
        }
    }

    fun reset() {
        lastFrameNs = Long.MIN_VALUE
        nextFrameNs = Long.MIN_VALUE
    }
}
