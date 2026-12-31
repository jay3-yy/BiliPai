package com.android.purebilibili.core.ui.renderer.miuix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppMiuixNonGlassTabGesturePolicyTest {

    @Test
    fun `non-overflowing tabs do not enable horizontal scroll even when scrollable is requested`() {
        assertFalse(
            shouldEnableMiuixNonGlassTabHorizontalScroll(
                needsScroll = true,
                contentWidthDp = 160f,
                maxWidthDp = 320f,
            ),
        )
        assertFalse(
            shouldEnableMiuixNonGlassTabHorizontalScroll(
                needsScroll = true,
                contentWidthDp = 320.4f,
                maxWidthDp = 320f,
            ),
        )
    }

    @Test
    fun `overflowing tabs keep horizontal scroll enabled`() {
        assertTrue(
            shouldEnableMiuixNonGlassTabHorizontalScroll(
                needsScroll = true,
                contentWidthDp = 420f,
                maxWidthDp = 320f,
            ),
        )
        assertFalse(
            shouldEnableMiuixNonGlassTabHorizontalScroll(
                needsScroll = false,
                contentWidthDp = 420f,
                maxWidthDp = 320f,
            ),
        )
    }

    @Test
    fun `dragged pointer x maps accurately across two-tab intro and comment slots`() {
        val lefts = listOf(0f, 168f)
        val widths = listOf(144f, 240f)

        assertEquals(0, resolveMiuixNonGlassDraggedTabIndex(-20f, lefts, widths))
        assertEquals(0, resolveMiuixNonGlassDraggedTabIndex(72f, lefts, widths))
        assertEquals(0, resolveMiuixNonGlassDraggedTabIndex(150f, lefts, widths))
        assertEquals(1, resolveMiuixNonGlassDraggedTabIndex(180f, lefts, widths))
        assertEquals(1, resolveMiuixNonGlassDraggedTabIndex(300f, lefts, widths))
        assertEquals(1, resolveMiuixNonGlassDraggedTabIndex(500f, lefts, widths))
    }

    @Test
    fun `diagonal and vertical drags do not engage tab drag selection`() {
        assertFalse(shouldEngageMiuixNonGlassTabDrag(totalDx = 12f, totalDy = 10f, touchSlop = 8f))
        assertFalse(shouldEngageMiuixNonGlassTabDrag(totalDx = 14f, totalDy = 14f, touchSlop = 8f))
        assertFalse(shouldEngageMiuixNonGlassTabDrag(totalDx = 6f, totalDy = 0f, touchSlop = 8f))
        assertTrue(shouldEngageMiuixNonGlassTabDrag(totalDx = 20f, totalDy = 4f, touchSlop = 8f))
        assertTrue(shouldEngageMiuixNonGlassTabDrag(totalDx = -20f, totalDy = 4f, touchSlop = 8f))
    }
}
