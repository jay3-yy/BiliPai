package com.android.purebilibili.feature.space

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpaceBannerPullConnectionTest {

    @Test
    fun bannerPull_stretchesAsymptoticallyAndUnwindsConservatively() = runTest {
        val connection = SpaceBannerPullConnection(
            scope = this,
            maxPullPx = 120f,
            density = 3f,
            canPull = { true },
        )

        val firstConsumed = connection.onPostScroll(Offset.Zero, Offset(0f, 100f), NestedScrollSource.UserInput)
        val firstOffset = connection.offsetPx
        assertEquals(100f, firstConsumed.y, 0.01f)
        assertTrue(firstOffset > 0f && firstOffset < 120f)

        connection.onPostScroll(Offset.Zero, Offset(0f, 100f), NestedScrollSource.UserInput)
        val secondDelta = connection.offsetPx - firstOffset
        assertTrue(secondDelta > 0f && secondDelta < firstOffset, "rubber-band resistance should tighten smoothly")
        assertTrue(connection.offsetPx < 120f, "asymptotic pull must never hard-clamp onto maxPullPx")

        val reverseConsumed = connection.onPreScroll(Offset(0f, -300f), NestedScrollSource.UserInput)
        assertEquals(-200f, reverseConsumed.y, 0.05f)
        assertEquals(0f, connection.offsetPx, 0.001f)
    }
}
