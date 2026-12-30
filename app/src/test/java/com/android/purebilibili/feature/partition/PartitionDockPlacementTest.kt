package com.android.purebilibili.feature.partition

import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartitionDockPlacementTest {
    @Test
    fun sideRailYieldsToEitherDockEdgeAndRestoresItsPreference() {
        assertFalse(resolvePartitionRailOnRight(preferRight = true, dockPlacement = PhoneDockPlacement.Right))
        assertTrue(resolvePartitionRailOnRight(preferRight = false, dockPlacement = PhoneDockPlacement.Left))
        assertTrue(resolvePartitionRailOnRight(preferRight = true, dockPlacement = null))
        assertFalse(resolvePartitionRailOnRight(preferRight = false, dockPlacement = PhoneDockPlacement.Horizontal))
    }

    @Test
    fun pickerReplacesRailOnlyWhenVerticalDockLeavesTooLittleRoomForVideoCards() {
        assertTrue(shouldShowCompactPartitionSelector(PhoneDockPlacement.Right, 259.dp))
        assertFalse(shouldShowCompactPartitionSelector(PhoneDockPlacement.Left, 260.dp))
        assertFalse(shouldShowCompactPartitionSelector(PhoneDockPlacement.Horizontal, 215.dp))
        assertFalse(shouldShowCompactPartitionSelector(null, 215.dp))
    }

    @Test
    fun backdropPlanStopsAllRecordingWhenThermalOrBudgetDisablesRealtimeBackdrop() {
        val plan = resolvePartitionSideRailBackdropPlan(
            liquidGlassEnabled = true,
            recordingAllowed = true,
            lowBlurBudgetForced = false,
            allowsRealtimeBackdrop = false,
            allowsRefraction = true,
            hasWallpaperBackdrop = false,
            indicatorActive = true,
        )
        assertFalse(plan.recordGlass)
        assertFalse(plan.recordFallbackPage)
        assertFalse(plan.allocateContentStripSource)
        assertFalse(plan.recordContentStrip)
    }

    @Test
    fun backdropPlanSkipsFallbackPageWhenWallpaperIsReadyAndOnlyRecordsStripWhenActive() {
        val idleWithWallpaper = resolvePartitionSideRailBackdropPlan(
            liquidGlassEnabled = true,
            recordingAllowed = true,
            lowBlurBudgetForced = false,
            allowsRealtimeBackdrop = true,
            allowsRefraction = true,
            hasWallpaperBackdrop = true,
            indicatorActive = false,
        )
        assertTrue(idleWithWallpaper.recordGlass)
        assertFalse(idleWithWallpaper.recordFallbackPage)
        assertTrue(idleWithWallpaper.allocateContentStripSource)
        assertFalse(idleWithWallpaper.recordContentStrip)

        val movingWithoutWallpaper = resolvePartitionSideRailBackdropPlan(
            liquidGlassEnabled = true,
            recordingAllowed = true,
            lowBlurBudgetForced = false,
            allowsRealtimeBackdrop = true,
            allowsRefraction = true,
            hasWallpaperBackdrop = false,
            indicatorActive = true,
        )
        assertTrue(movingWithoutWallpaper.recordGlass)
        assertTrue(movingWithoutWallpaper.recordFallbackPage)
        assertTrue(movingWithoutWallpaper.recordContentStrip)
    }

    @Test
    fun indicatorVerticalClipOverflowIsZeroAtRestAndBoundedWhenPressed() {
        assertEquals(
            0f,
            resolvePartitionSideRailIndicatorVerticalClipOverflowPx(
                pressProgress = 0f,
                indicatorHeightPx = 180f,
            ),
        )
        val pressedOverflow = resolvePartitionSideRailIndicatorVerticalClipOverflowPx(
            pressProgress = 1f,
            indicatorHeightPx = 180f,
        )
        assertTrue(pressedOverflow > 0f && pressedOverflow <= 45f)
    }
}
