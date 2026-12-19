package com.bytedance.danmaku.render.engine.control

import com.android.purebilibili.danmaku.engine.DanmakuRenderLoad
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val SPARSE_WINDOW_MS = 3_000L

internal class DanmakuDensity {
    private val load = MutableStateFlow(DanmakuRenderLoad.IDLE)
    val renderLoad = load.asStateFlow()
    private var sparseSinceMs = -1L

    fun update(visibleCount: Int, renderTimeMs: Long, nextFrameDelayMs: Long = 0L) {
        // 空场时可能不再有绘制回调。沿用渲染器的唤醒计划，不为判断空闲额外请求帧；
        // 短间隔（< 3s）从 IDLE 提前唤醒到 ACTIVE，避免临近弹幕出现时才切换显示模式。
        if (visibleCount == 0 && nextFrameDelayMs != 0L) {
            if (nextFrameDelayMs < 0L || nextFrameDelayMs >= SPARSE_WINDOW_MS) {
                reset()
            } else if (load.value == DanmakuRenderLoad.IDLE) {
                sparseSinceMs = -1L
                load.value = DanmakuRenderLoad.ACTIVE
            }
            return
        }
        if (visibleCount >= 6) {
            sparseSinceMs = -1L
            if (load.value != DanmakuRenderLoad.ACTIVE) load.value = DanmakuRenderLoad.ACTIVE
            return
        }
        if (load.value == DanmakuRenderLoad.SPARSE) return
        if (load.value == DanmakuRenderLoad.IDLE) load.value = DanmakuRenderLoad.ACTIVE
        when {
            visibleCount > 3 -> sparseSinceMs = -1L
            sparseSinceMs < 0L -> sparseSinceMs = renderTimeMs
            renderTimeMs - sparseSinceMs >= SPARSE_WINDOW_MS -> load.value = DanmakuRenderLoad.SPARSE
        }
    }

    fun reset() {
        sparseSinceMs = -1L
        if (load.value != DanmakuRenderLoad.IDLE) load.value = DanmakuRenderLoad.IDLE
    }
}
