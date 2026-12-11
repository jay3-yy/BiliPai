package com.android.purebilibili.core.ui.components

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 固定「线锚点」约定：搜索联想框与底栏联想只给一条水平线（高度为零），
 * 宿主全靠 anchor.top 定位。曾经的 `takeUnless { it.isEmpty }` 把这类锚点判空，
 * 导致 0.12.8 正式版联想框整块不绘制（debug 因走内联兜底而看不出问题）。
 */
class AppGlassMenuAnchorPolicyTest {

    @Test
    fun lineAnchorWithZeroHeight_isUsable() {
        // 顶栏搜索联想：belowInput = Rect(left, inputBottom + gap, right, inputBottom + gap)
        assertTrue(isUsableAppGlassMenuAnchor(24f, 120f, 1056f, 120f))
    }

    @Test
    fun lineAnchorWithZeroWidth_isUsable() {
        assertTrue(isUsableAppGlassMenuAnchor(48f, 120f, 48f, 640f))
    }

    @Test
    fun measuredRect_isUsable() {
        assertTrue(isUsableAppGlassMenuAnchor(24f, 120f, 1056f, 264f))
    }

    @Test
    fun pointAnchorAtRealPosition_isUsable() {
        // 直播横屏互动浮窗：锚点收敛成右上安全边距上的一个点。
        assertTrue(isUsableAppGlassMenuAnchor(1040f, 56f, 1040f, 56f))
    }

    @Test
    fun unmeasuredPlaceholderRect_isNotUsable() {
        // Rect.Zero 之类完全退化且位于原点的占位矩形才代表「还没有锚点」。
        assertFalse(isUsableAppGlassMenuAnchor(0f, 0f, 0f, 0f))
    }

    @Test
    fun invertedRect_isNotUsable() {
        assertFalse(isUsableAppGlassMenuAnchor(80f, 200f, 20f, 120f))
    }

    @Test
    fun nonFiniteCoordinates_areNotUsable() {
        assertFalse(isUsableAppGlassMenuAnchor(Float.NaN, 0f, 100f, 0f))
        assertFalse(isUsableAppGlassMenuAnchor(0f, Float.NEGATIVE_INFINITY, 100f, 0f))
    }

    @Test
    fun bottomBarLineAnchor_isUsable() {
        // 底栏联想：anchorTop 由胶囊上沿与预估高度推出，bottom == top。
        val anchorTop = 1558f - 36f + 12f - 880f
        assertTrue(isUsableAppGlassMenuAnchor(228f, anchorTop, 1164f, anchorTop))
    }
}