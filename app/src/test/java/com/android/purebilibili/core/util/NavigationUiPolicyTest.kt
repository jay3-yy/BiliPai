package com.android.purebilibili.core.util

import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigationUiPolicyTest {

    @Test
    fun compactScreenNeverUsesSidebarEvenWhenEnabled() {
        val windowSizeClass = WindowSizeClass(
            widthSizeClass = WindowWidthSizeClass.Compact,
            heightSizeClass = WindowHeightSizeClass.Medium,
            widthDp = 480.dp,
            heightDp = 900.dp
        )

        assertFalse(shouldUseSidebarNavigationForLayout(windowSizeClass, tabletUseSidebar = true))
    }

    @Test
    fun mediumTabletUsesSidebarWhenEnabled() {
        val windowSizeClass = WindowSizeClass(
            widthSizeClass = WindowWidthSizeClass.Medium,
            heightSizeClass = WindowHeightSizeClass.Medium,
            widthDp = 700.dp,
            heightDp = 1000.dp
        )

        assertTrue(shouldUseSidebarNavigationForLayout(windowSizeClass, tabletUseSidebar = true))
    }

    @Test
    fun tabletStillUsesBottomBarWhenSidebarDisabled() {
        val windowSizeClass = WindowSizeClass(
            widthSizeClass = WindowWidthSizeClass.Expanded,
            heightSizeClass = WindowHeightSizeClass.Medium,
            widthDp = 1024.dp,
            heightDp = 768.dp
        )

        assertFalse(shouldUseSidebarNavigationForLayout(windowSizeClass, tabletUseSidebar = false))
    }

    @Test
    fun homeDrawerDisabledWhenSidebarNavigationEnabled() {
        assertFalse(shouldEnableHomeDrawer(useSideNavigation = true))
    }

    @Test
    fun homeDrawerEnabledWhenUsingBottomNavigation() {
        assertTrue(shouldEnableHomeDrawer(useSideNavigation = false))
    }

    @Test
    fun verticalDockTakesPriorityOverSidebarOnLargeWindowsAndBookPosture() {
        val windows = listOf(
            WindowSizeClass(WindowWidthSizeClass.Compact, WindowHeightSizeClass.Medium, 412.dp, 850.dp),
            WindowSizeClass(
                WindowWidthSizeClass.Compact, WindowHeightSizeClass.Medium, 320.dp, 768.dp,
                deviceWidthSizeClass = WindowWidthSizeClass.Expanded,
            ),
            WindowSizeClass(WindowWidthSizeClass.Medium, WindowHeightSizeClass.Expanded, 700.dp, 1000.dp),
            WindowSizeClass(WindowWidthSizeClass.Expanded, WindowHeightSizeClass.Medium, 1024.dp, 768.dp),
        )
        for (window in windows) {
            for (posture in listOf(AppFoldPosture.None, AppFoldPosture.Flat, AppFoldPosture.Book)) {
                for (placement in listOf(PhoneDockPlacement.Left, PhoneDockPlacement.Right)) {
                    val dock = resolveDockPlacementForLayout(window, posture, placement)
                    assertEquals(placement, dock)
                    assertFalse(
                        shouldUseSidebarNavigationForLayout(
                            windowSizeClass = window,
                            tabletUseSidebar = true,
                            foldPosture = posture,
                            dockPlacement = dock,
                        ),
                    )
                }
            }
        }
        assertTrue(
            shouldUseSidebarNavigationForLayout(
                windowSizeClass = windows.last(),
                tabletUseSidebar = true,
                dockPlacement = PhoneDockPlacement.Horizontal,
            ),
        )
    }

    @Test
    fun verticalDockFallsBackInNarrowOrShortWindowsAndTabletopPosture() {
        val narrow = WindowSizeClass(
            WindowWidthSizeClass.Compact, WindowHeightSizeClass.Medium, 220.dp, 700.dp,
            deviceWidthSizeClass = WindowWidthSizeClass.Expanded,
        )
        val short = WindowSizeClass(
            WindowWidthSizeClass.Expanded, WindowHeightSizeClass.Compact, 1024.dp, 400.dp,
        )
        val tabletop = WindowSizeClass(
            WindowWidthSizeClass.Medium, WindowHeightSizeClass.Expanded, 740.dp, 1000.dp,
        )
        assertEquals(
            PhoneDockPlacement.Horizontal,
            resolveDockPlacementForLayout(narrow, requestedPlacement = PhoneDockPlacement.Left),
        )
        assertEquals(
            PhoneDockPlacement.Horizontal,
            resolveDockPlacementForLayout(short, requestedPlacement = PhoneDockPlacement.Right),
        )
        assertEquals(
            PhoneDockPlacement.Horizontal,
            resolveDockPlacementForLayout(tabletop, AppFoldPosture.Tabletop, PhoneDockPlacement.Left),
        )
    }
}
