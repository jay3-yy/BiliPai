package com.android.purebilibili.core.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLiquidAwareTabRowGeometryTest {

    @Test
    fun `two and three tablet tabs compact safely to avoid unnecessary overflow in both dynamic modes`() {
        for (minSlotWidth in listOf(47.25f, 48f)) {
            // 2 tabs ("评论", "相关推荐"): preferred 96dp*2+8=200dp overflows 175dp, compact 76dp*2+8=160dp fits.
            val twoTabs = resolveLiquidGlassTabRowScrollSpec(
                liquidGlassEnabled = true,
                contentSizedRail = true,
                forceEqualWidth = false,
                scrollable = true,
                hasBoundedWidth = true,
                maxWidthDp = 175f,
                optionCount = 2,
                preferredTabWidthDp = 96f,
                requestedMinSlotWidthDp = minSlotWidth,
                preferredSlotHorizontalPaddingDp = 16f,
                chromeHorizontalPaddingDp = 8f,
            )
            assertFalse(twoTabs.needsHorizontalScroll)
            assertEquals(83.5f, twoTabs.slotWidthDp, 0.001f)
            assertTrue(twoTabs.slotHorizontalPaddingDp in 6f..16f)

            // 3 tabs ("评论", "相关推荐", "合集"): preferred 84dp*3+8=260dp overflows 250dp, compact 76dp*3+8=236dp fits.
            val threeTabs = resolveLiquidGlassTabRowScrollSpec(
                liquidGlassEnabled = true,
                contentSizedRail = true,
                forceEqualWidth = false,
                scrollable = true,
                hasBoundedWidth = true,
                maxWidthDp = 250f,
                optionCount = 3,
                preferredTabWidthDp = 84f,
                requestedMinSlotWidthDp = minSlotWidth,
                preferredSlotHorizontalPaddingDp = 10f,
                chromeHorizontalPaddingDp = 8f,
            )
            assertFalse(threeTabs.needsHorizontalScroll)
            assertEquals(242f / 3f, threeTabs.slotWidthDp, 0.001f)
            assertTrue(threeTabs.slotHorizontalPaddingDp in 6f..10f)
        }
    }

    @Test
    fun `overflowing glass rails snap to whole slots instead of exposing half a trailing tab`() {
        // 4 tabs in 250dp (with danmaku hidden): 3 whole tabs fit instead of clipping the 3rd or 4th tab.
        val fourTabsIn250 = resolveLiquidGlassTabRowScrollSpec(
            liquidGlassEnabled = true,
            contentSizedRail = true,
            forceEqualWidth = false,
            scrollable = true,
            hasBoundedWidth = true,
            maxWidthDp = 250f,
            optionCount = 4,
            preferredTabWidthDp = 84f,
            requestedMinSlotWidthDp = 47.25f,
            preferredSlotHorizontalPaddingDp = 10f,
            chromeHorizontalPaddingDp = 8f,
        )
        assertTrue(fourTabsIn250.needsHorizontalScroll)
        assertEquals(242f / 3f, fourTabsIn250.slotWidthDp, 0.001f)
        assertEquals(6f, fourTabsIn250.slotHorizontalPaddingDp, 0.001f)

        // 3 tabs in 165dp (with danmaku visible): snaps cleanly to 2 whole tabs ("评论", "相关推荐").
        val threeTabsIn165 = resolveLiquidGlassTabRowScrollSpec(
            liquidGlassEnabled = true,
            contentSizedRail = true,
            forceEqualWidth = false,
            scrollable = true,
            hasBoundedWidth = true,
            maxWidthDp = 165f,
            optionCount = 3,
            preferredTabWidthDp = 84f,
            requestedMinSlotWidthDp = 48f,
            preferredSlotHorizontalPaddingDp = 10f,
            chromeHorizontalPaddingDp = 8f,
        )
        assertTrue(threeTabsIn165.needsHorizontalScroll)
        assertEquals(157f / 2f, threeTabsIn165.slotWidthDp, 0.001f)
        assertEquals(6f, threeTabsIn165.slotHorizontalPaddingDp, 0.001f)
    }

    @Test
    fun `non-glass native paths retain original slot geometry unchanged`() {
        val nativeOverflow = resolveLiquidGlassTabRowScrollSpec(
            liquidGlassEnabled = false,
            contentSizedRail = true,
            forceEqualWidth = false,
            scrollable = true,
            hasBoundedWidth = true,
            maxWidthDp = 250f,
            optionCount = 3,
            preferredTabWidthDp = 84f,
            requestedMinSlotWidthDp = 48f,
            preferredSlotHorizontalPaddingDp = 12f,
            chromeHorizontalPaddingDp = 8f,
        )
        assertTrue(nativeOverflow.needsHorizontalScroll)
        assertEquals(84f, nativeOverflow.slotWidthDp, 0.001f)
        assertEquals(12f, nativeOverflow.slotHorizontalPaddingDp, 0.001f)
    }
}
