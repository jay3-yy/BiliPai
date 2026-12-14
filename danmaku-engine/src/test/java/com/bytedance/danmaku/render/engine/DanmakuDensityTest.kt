package com.bytedance.danmaku.render.engine

import com.bytedance.danmaku.render.engine.control.DanmakuDensity
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DanmakuDensityTest {
    @Test
    fun `short gaps do not toggle modes and seeking clears the sparse window`() {
        val density = DanmakuDensity()
        density.update(1, 0)
        density.update(4, 2_900)
        density.update(3, 3_000)
        assertFalse(density.isSparse.value)
        density.update(3, 6_000)
        assertTrue(density.isSparse.value)
        density.update(5, 6_010)
        assertTrue(density.isSparse.value)
        density.update(6, 6_020)
        assertFalse(density.isSparse.value)
        density.update(1, 7_000)
        density.reset()
        density.update(1, 12_000)
        assertFalse(density.isSparse.value)
    }
}
