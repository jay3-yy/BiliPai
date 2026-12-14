package com.android.purebilibili.navigation3

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemWindowControlNeighborMotionTest {
    @Test
    fun bothNeighborsMoveAwayFromTheSourceAndReleaseRetracesTheirDisplacement() {
        val source = Rect(100f, 0f, 140f, 40f)
        val left = Rect(48f, 0f, 88f, 40f)
        val right = Rect(152f, 0f, 192f, 40f)
        listOf(left, right).forEach { neighbor ->
            val direction = requireNotNull(resolveSystemWindowNeighborDirection(source, neighbor, 24f))
            val pivot = controlNeighborPressurePivot(direction.x)
            // 远端固定：左邻项以左缘为支点，右邻项以右缘为支点。
            assertEquals(if (neighbor.center.x < source.center.x) 0f else 1f, pivot, 0f)
            val displacement = direction.x * controlNeighborPressureDisplacement(1f, neighbor.width, 6f)
            org.junit.Assert.assertTrue(displacement * (neighbor.center.x - source.center.x) > 0f)
            assertEquals(0f, controlNeighborPressureDisplacement(0f, neighbor.width, 6f), 0f)
            val rebound = direction.x * controlNeighborPressureDisplacement(-0.02f, neighbor.width, 6f)
            org.junit.Assert.assertTrue(rebound * displacement < 0f)
        }
    }

    @Test
    fun settingsAndSearchInTheSameRowReactInOppositeDirections() {
        val search = Rect(56f, 8f, 304f, 48f)
        val settings = Rect(316f, 10f, 352f, 46f)
        assertEquals(Offset(-1f, 0f), resolveSystemWindowNeighborDirection(settings, search, 24f))
        assertEquals(Offset(1f, 0f), resolveSystemWindowNeighborDirection(search, settings, 24f))
    }

    @Test
    fun homeHeaderGroupLinksAvatarAndSettingsAcrossTheSearchField() {
        val avatar = Rect(16f, 10f, 52f, 46f)
        val settings = Rect(316f, 10f, 352f, 46f)
        assertEquals(
            Offset(1f, 0f),
            resolveSystemWindowNeighborDirection(avatar, settings, 24f, sameMotionGroup = true),
        )
        assertEquals(
            Offset(-1f, 0f),
            resolveSystemWindowNeighborDirection(settings, avatar, 24f, sameMotionGroup = true),
        )
        assertNull(resolveSystemWindowNeighborDirection(avatar, settings, 24f))
    }

    @Test
    fun explicitlyGroupedServiceRowsCanReactAcrossTheirSectionSpacing() {
        val first = Rect(16f, 16f, 80f, 64f)
        val second = Rect(16f, 110f, 80f, 158f)
        assertNull(resolveSystemWindowNeighborDirection(first, second, 24f))
        assertEquals(Offset(0f, 1f), resolveSystemWindowNeighborDirection(first, second, 24f, sameMotionGroup = true))
        assertEquals(Offset(0f, -1f), resolveSystemWindowNeighborDirection(second, first, 24f, sameMotionGroup = true))
    }

    @Test
    fun stackedShortcutsReactAlongTheirColumn() {
        val first = Rect(16f, 16f, 80f, 64f)
        val second = Rect(16f, 80f, 80f, 128f)
        assertEquals(Offset(0f, 1f), resolveSystemWindowNeighborDirection(first, second, 24f))
        assertEquals(Offset(0f, -1f), resolveSystemWindowNeighborDirection(second, first, 24f))
    }

    @Test
    fun distantDiagonalAndEnclosingControlsDoNotJoinTheTransition() {
        val source = Rect(100f, 100f, 140f, 140f)
        assertNull(resolveSystemWindowNeighborDirection(source, Rect(16f, 100f, 56f, 140f), 24f))
        assertNull(resolveSystemWindowNeighborDirection(source, Rect(150f, 150f, 190f, 190f), 24f))
        assertNull(resolveSystemWindowNeighborDirection(source, Rect(80f, 80f, 180f, 180f), 24f))
    }

    @Test
    fun misalignedNeighborMustStillShareHalfOfTheRow() {
        val source = Rect(100f, 100f, 140f, 140f)
        assertNull(resolveSystemWindowNeighborDirection(source, Rect(150f, 135f, 190f, 175f), 24f))
    }

    @Test
    fun sharedNeighborPressurePeaksAtMidpointAndClearsSmoothlyAtBothEndpoints() {
        assertEquals(0f, navigationSharedNeighborPressure(0f), 0.0001f)
        assertEquals(0f, navigationSharedNeighborPressure(1f), 0.0001f)
        assertEquals(0f, navigationSharedNeighborPressure(Float.NaN), 0.0001f)
        assertEquals(1f, navigationSharedNeighborPressure(0.5f), 0.0001f)
        assertEquals(navigationSharedNeighborPressure(0.2f), navigationSharedNeighborPressure(0.8f), 0.0001f)
        assertTrue(navigationSharedNeighborPressure(0.025f) < 0.01f)
    }

    @Test
    fun neighborReleaseSpringSettlesWithoutRebound() {
        val animation = TargetBasedAnimation(
            animationSpec = controlNeighborPressureSpring(loading = false),
            typeConverter = Float.VectorConverter,
            initialValue = 1f,
            targetValue = 0f,
            initialVelocity = 0f,
        )
        val durationMs = (animation.durationNanos / 1_000_000L).toInt()
        val samples = (0..durationMs).map { animation.getValueFromNanos(it * 1_000_000L) }
        assertTrue(samples.min() >= -0.001f)
        assertEquals(0f, samples.last(), 0.01f)
    }
}
