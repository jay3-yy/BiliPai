package com.android.purebilibili.core.ui

import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppSegmentedControlSlotLayoutPolicyTest {

    @Test
    fun `fixed segments expand to the widest measured label and scroll in a narrow viewport`() {
        val layout = resolveAppSegmentedControlSlotLayout(
            optionCount = 4,
            maxWidth = 288.dp,
            containerHorizontalPadding = 0.dp,
            fixedItemWidth = 72.dp,
            measuredItemWidths = listOf(93.dp, 101.dp, 89.dp, 96.dp),
            itemSpacing = 0.dp,
        )

        assertEquals(101.dp, layout.itemWidth)
        assertEquals(404.dp, layout.contentWidth)
        assertEquals(288.dp, layout.viewportWidth)
        assertTrue(layout.scrollable)
    }

    @Test
    fun `equal segments fill the viewport without scrolling when all labels fit`() {
        val layout = resolveAppSegmentedControlSlotLayout(
            optionCount = 3,
            maxWidth = 300.dp,
            containerHorizontalPadding = 0.dp,
            fixedItemWidth = null,
            measuredItemWidths = listOf(80.dp, 92.dp, 76.dp),
            itemSpacing = (-1).dp,
        )

        assertEquals(100.67f, layout.itemWidth.value, 0.02f)
        assertEquals(300f, layout.contentWidth.value, 0.02f)
        assertFalse(layout.scrollable)
    }

    @Test
    fun `fixed segments keep their designed width when the labels fit`() {
        val layout = resolveAppSegmentedControlSlotLayout(
            optionCount = 2,
            maxWidth = 132.dp,
            containerHorizontalPadding = 0.dp,
            fixedItemWidth = 66.dp,
            measuredItemWidths = listOf(65.dp, 64.dp),
            itemSpacing = 0.dp,
        )

        assertEquals(66.dp, layout.itemWidth)
        assertEquals(132.dp, layout.contentWidth)
        assertFalse(layout.scrollable)
    }

    @Test
    fun `long labels widen a non-scrollable segmented control instead of ellipsizing`() {
        val layout = resolveAppSegmentedControlSlotLayout(
            optionCount = 3,
            maxWidth = 300.dp,
            containerHorizontalPadding = 0.dp,
            fixedItemWidth = null,
            measuredItemWidths = listOf(112.dp, 124.dp, 108.dp),
            itemSpacing = (-1).dp,
        )

        assertEquals(124.dp, layout.itemWidth)
        assertEquals(370.dp, layout.contentWidth)
        assertEquals(300.dp, layout.viewportWidth)
        assertTrue(layout.scrollable)
    }
}
