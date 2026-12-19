package com.android.purebilibili.core.ui.renderer.material3

import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppTonalPillTabLayoutPolicyTest {

    @Test
    fun `fixed slots expand to the widest measured label`() {
        val layout = resolveTonalPillTabLayout(
            optionCount = 6,
            maxWidth = 290.dp,
            containerHorizontalPadding = 4.dp,
            fixedItemWidth = 60.dp,
            measuredItemWidths = listOf(64.dp, 72.dp, 58.dp, 64.dp, 72.dp, 60.dp),
            requestedScrollable = true,
        )

        assertEquals(72.dp, layout.itemWidth)
        assertEquals(440.dp, layout.contentWidth)
        assertTrue(layout.scrollable)
    }

    @Test
    fun `equal slots stay unchanged when every label fits`() {
        val layout = resolveTonalPillTabLayout(
            optionCount = 4,
            maxWidth = 320.dp,
            containerHorizontalPadding = 4.dp,
            fixedItemWidth = null,
            measuredItemWidths = listOf(58.dp, 64.dp, 52.dp, 60.dp),
            requestedScrollable = false,
        )

        assertEquals(78.dp, layout.itemWidth)
        assertEquals(320.dp, layout.contentWidth)
        assertFalse(layout.scrollable)
    }

    @Test
    fun `labels switch a non-scrollable row to horizontal scrolling instead of clipping`() {
        val layout = resolveTonalPillTabLayout(
            optionCount = 5,
            maxWidth = 300.dp,
            containerHorizontalPadding = 4.dp,
            fixedItemWidth = null,
            measuredItemWidths = listOf(58.dp, 68.dp, 52.dp, 56.dp, 60.dp),
            requestedScrollable = false,
        )

        assertEquals(68.dp, layout.itemWidth)
        assertEquals(348.dp, layout.contentWidth)
        assertTrue(layout.scrollable)
    }
}
