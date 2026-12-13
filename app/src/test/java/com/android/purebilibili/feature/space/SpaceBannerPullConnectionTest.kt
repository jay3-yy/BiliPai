package com.android.purebilibili.feature.space

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    @Test
    fun bannerPull_expandsToFullPreviewWhenReleasedPastThreshold() = runTest {
        var thresholdHits = 0
        var expandHits = 0
        val connection = SpaceBannerPullConnection(
            scope = this,
            maxPullPx = 120f,
            density = 3f,
            onThresholdReached = { thresholdHits += 1 },
            onExpandToFullPreview = { expandHits += 1 },
            canPull = { true },
        )

        // Small pull below threshold does not trigger full preview.
        connection.onPostScroll(Offset.Zero, Offset(0f, 40f), NestedScrollSource.UserInput)
        assertFalse(shouldExpandSpaceBannerToFullPreview(connection.offsetPx, 120f))
        assertEquals(0, thresholdHits)

        // Pull past threshold triggers haptic callback once, then release opens full preview.
        connection.onPostScroll(Offset.Zero, Offset(0f, 400f), NestedScrollSource.UserInput)
        connection.onPostScroll(Offset.Zero, Offset(0f, 100f), NestedScrollSource.UserInput)
        assertTrue(shouldExpandSpaceBannerToFullPreview(connection.offsetPx, 120f))
        assertEquals(1, thresholdHits)

        val stretchedOffset = connection.offsetPx
        connection.onPreFling(Velocity.Zero)
        assertEquals(1, expandHits)
        // 松手触发全图预览时应保持当前拉伸位移不反向回弹，直至预览接管释放。
        assertTrue(connection.holdingForFullPreview)
        assertEquals(stretchedOffset, connection.offsetPx, 0.01f)
        connection.releaseFullPreviewHold()
        assertFalse(connection.holdingForFullPreview)
        assertEquals(0f, connection.offsetPx, 0.01f)
        connection.cancel()
    }
}
