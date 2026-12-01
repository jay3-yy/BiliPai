package com.android.purebilibili.feature.partition

import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import kotlin.test.Test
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
}
