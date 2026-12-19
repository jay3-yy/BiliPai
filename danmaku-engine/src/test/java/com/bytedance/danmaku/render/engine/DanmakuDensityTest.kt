package com.bytedance.danmaku.render.engine

import com.bytedance.danmaku.render.engine.control.DanmakuDensity
import com.android.purebilibili.danmaku.engine.DanmakuRenderLoad
import kotlin.test.Test
import kotlin.test.assertEquals

class DanmakuDensityTest {
    @Test
    fun `short gaps do not toggle modes and seeking clears the sparse window`() {
        val density = DanmakuDensity()
        density.update(1, 0)
        density.update(4, 2_900)
        density.update(3, 3_000)
        assertEquals(DanmakuRenderLoad.ACTIVE, density.renderLoad.value)
        density.update(3, 6_000)
        assertEquals(DanmakuRenderLoad.SPARSE, density.renderLoad.value)
        density.update(5, 6_010)
        assertEquals(DanmakuRenderLoad.SPARSE, density.renderLoad.value)
        density.update(6, 6_020)
        assertEquals(DanmakuRenderLoad.ACTIVE, density.renderLoad.value)
        density.update(1, 7_000)
        density.reset()
        density.update(1, 12_000)
        assertEquals(DanmakuRenderLoad.ACTIVE, density.renderLoad.value)
    }

    @Test
    fun `last draw releases long gaps and wakes early for short gaps without disturbing sparse mode`() {
        val density = DanmakuDensity()
        val load = density.renderLoad
        assertEquals(DanmakuRenderLoad.IDLE, load.value)
        density.update(0, 0, nextFrameDelayMs = 5000)
        assertEquals(DanmakuRenderLoad.IDLE, load.value)
        density.update(0, 0, nextFrameDelayMs = 3000)
        assertEquals(DanmakuRenderLoad.IDLE, load.value)
        density.update(0, 0, nextFrameDelayMs = 500)
        assertEquals(DanmakuRenderLoad.ACTIVE, load.value)
        density.update(8, 500)
        density.update(0, 600, nextFrameDelayMs = 400)
        assertEquals(DanmakuRenderLoad.ACTIVE, load.value)
        density.update(0, 1000, nextFrameDelayMs = 5000)
        assertEquals(DanmakuRenderLoad.IDLE, load.value)
        density.update(0, 6000, nextFrameDelayMs = 0)
        assertEquals(DanmakuRenderLoad.ACTIVE, load.value)
        density.update(1, 6100)
        density.update(1, 9200)
        assertEquals(DanmakuRenderLoad.SPARSE, load.value)
        density.update(0, 9300, nextFrameDelayMs = 400)
        assertEquals(DanmakuRenderLoad.SPARSE, load.value)
        density.update(0, 9500, nextFrameDelayMs = -1)
        assertEquals(DanmakuRenderLoad.IDLE, load.value)
        density.update(1, 15000)
        assertEquals(DanmakuRenderLoad.ACTIVE, load.value)
        density.reset()
        assertEquals(DanmakuRenderLoad.IDLE, load.value)
    }
}
