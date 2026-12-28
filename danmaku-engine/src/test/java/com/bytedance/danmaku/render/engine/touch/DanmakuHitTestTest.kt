package com.bytedance.danmaku.render.engine.touch

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DanmakuHitTestTest {

    @Test
    fun exactHit_returnsZeroDistance() {
        val distSq = danmakuHitDistanceSquared(
            pointX = 150f,
            pointY = 60f,
            left = 100f,
            top = 40f,
            right = 260f,
            bottom = 88f,
        )
        assertEquals(0f, distSq)
    }

    @Test
    fun tapInVerticalGapWithinSlop_hitsCloserItem() {
        val topItemDistSq = danmakuHitDistanceSquared(
            pointX = 150f,
            pointY = 93f,
            left = 100f,
            top = 40f,
            right = 260f,
            bottom = 88f,
        )
        val bottomItemDistSq = danmakuHitDistanceSquared(
            pointX = 150f,
            pointY = 93f,
            left = 100f,
            top = 104f,
            right = 260f,
            bottom = 152f,
        )
        assertTrue(topItemDistSq.isFinite())
        assertTrue(bottomItemDistSq.isFinite())
        assertTrue(topItemDistSq < bottomItemDistSq)
    }

    @Test
    fun tapFarFromItem_doesNotHijackEmptyPlayerSpace() {
        val distSq = danmakuHitDistanceSquared(
            pointX = 150f,
            pointY = 140f,
            left = 100f,
            top = 40f,
            right = 260f,
            bottom = 88f,
        )
        assertFalse(distSq.isFinite())
    }

    @Test
    fun horizontalSlop_forgesSmallTrailingEdgeMissOnly() {
        val nearTrailingEdge = danmakuHitDistanceSquared(
            pointX = 268f,
            pointY = 64f,
            left = 100f,
            top = 40f,
            right = 260f,
            bottom = 88f,
        )
        val farTrailingEdge = danmakuHitDistanceSquared(
            pointX = 295f,
            pointY = 64f,
            left = 100f,
            top = 40f,
            right = 260f,
            bottom = 88f,
        )
        assertTrue(nearTrailingEdge.isFinite())
        assertFalse(farTrailingEdge.isFinite())
    }
}
