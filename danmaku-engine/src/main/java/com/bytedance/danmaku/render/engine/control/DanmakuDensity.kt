package com.bytedance.danmaku.render.engine.control

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 只发布稀疏状态变化。进入低密度需持续三秒，恢复高密度时立即释放限制。 */
internal class DanmakuDensity {
    private val sparse = MutableStateFlow(false)
    val isSparse = sparse.asStateFlow()
    private var sparseSinceMs = -1L

    fun update(visibleCount: Int, renderTimeMs: Long) {
        when {
            visibleCount >= 6 -> reset()
            sparse.value -> return
            visibleCount > 3 -> sparseSinceMs = -1L
            sparseSinceMs < 0L -> sparseSinceMs = renderTimeMs
            renderTimeMs - sparseSinceMs >= 3_000L -> sparse.value = true
        }
    }

    fun reset() {
        sparseSinceMs = -1L
        if (sparse.value) sparse.value = false
    }
}
