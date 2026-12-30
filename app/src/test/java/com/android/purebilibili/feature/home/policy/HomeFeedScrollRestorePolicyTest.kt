package com.android.purebilibili.feature.home.policy

import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.home.HomeCategory
import com.android.purebilibili.feature.home.PopularSubCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeFeedScrollRestorePolicyTest {
    @Test
    fun returnTracksMovedVideoWithoutReusingPixelsAcrossLayoutChanges() {
        val anchor = captureHomeFeedScrollAnchor(
            HomeCategory.RECOMMEND, PopularSubCategory.COMPREHENSIVE,
            firstVisibleItemIndex = 8, firstVisibleItemScrollOffset = 47, headerOffsetPx = -12f,
            firstVisibleVideoKey = "home_video_BV1_0", viewportWidthPx = 1080, columns = 2,
        )
        val moved = requireNotNull(anchor.resolveReturnTarget(11, true, 1080, 2))
        assertEquals(11, moved.firstVisibleItemIndex)
        assertEquals(47, moved.firstVisibleItemScrollOffset)
        assertEquals(0, anchor.resolveReturnTarget(11, false, 1080, 2)?.firstVisibleItemScrollOffset)
        assertEquals(0, anchor.resolveReturnTarget(11, true, 540, 2)?.firstVisibleItemScrollOffset)
        assertEquals(0, anchor.resolveReturnTarget(11, true, 1080, 3)?.firstVisibleItemScrollOffset)
        assertEquals(null, anchor.resolveReturnTarget(null, true, 1080, 2))
    }

    @Test
    fun waterfallReturnComputesVisibleDeltaAndDropsSavedViewportYOnLayoutChange() {
        val anchor = captureHomeFeedScrollAnchor(
            HomeCategory.RECOMMEND, PopularSubCategory.COMPREHENSIVE,
            firstVisibleItemIndex = 9, firstVisibleItemScrollOffset = 60, headerOffsetPx = -10f,
            regularGrid = false,
            firstVisibleVideoKey = "home_video_BV9",
            viewportWidthPx = 1080,
            columns = 2,
            anchorItemViewportY = -60,
        )
        val sameLayoutTarget = requireNotNull(anchor.resolveReturnTarget(9, false, 1080, 2))
        assertEquals(-60, sameLayoutTarget.anchorItemViewportY)
        assertEquals(48, resolveHomeWaterfallReturnScrollDeltaPx(sameLayoutTarget.anchorItemViewportY, -12))
        assertEquals(0, resolveHomeWaterfallReturnScrollDeltaPx(sameLayoutTarget.anchorItemViewportY, -59))
        assertEquals(null, resolveHomeWaterfallReturnScrollDeltaPx(sameLayoutTarget.anchorItemViewportY, null))

        val changedColumnsTarget = requireNotNull(anchor.resolveReturnTarget(9, false, 1080, 3))
        assertEquals(null, changedColumnsTarget.anchorItemViewportY)
    }


    @Test
    fun changingLayoutKeepsItsOwnViewportInsteadOfApplyingTheOtherLayoutsIndex() {
        val anchor = captureHomeFeedScrollAnchor(
            HomeCategory.RECOMMEND, PopularSubCategory.COMPREHENSIVE,
            firstVisibleItemIndex = 30,
            firstVisibleItemScrollOffset = 20,
            headerOffsetPx = -28f,
            regularGrid = false,
        )
        assertEquals(
            HomeFeedScrollRestorePlan(restoreGrid = false, restoreHeader = true),
            resolveHomeFeedScrollRestorePlan(4, 12, 0f, anchor, currentRegularGrid = true),
        )
        assertEquals(
            HomeFeedScrollRestorePlan(restoreGrid = true, restoreHeader = true),
            resolveHomeFeedScrollRestorePlan(4, 12, 0f, anchor, currentRegularGrid = false),
        )
    }

    @Test
    fun capture_normalizesNegativeScrollValues() {
        val anchor = captureHomeFeedScrollAnchor(
            category = HomeCategory.RECOMMEND,
            popularSubCategory = PopularSubCategory.COMPREHENSIVE,
            firstVisibleItemIndex = -2,
            firstVisibleItemScrollOffset = -8,
            headerOffsetPx = -42f
        )

        assertEquals(0, anchor.firstVisibleItemIndex)
        assertEquals(0, anchor.firstVisibleItemScrollOffset)
        assertEquals(-42f, anchor.headerOffsetPx)
    }

    @Test
    fun restoreGate_requiresTopLevelSyncedAnchor() {
        val anchor = captureHomeFeedScrollAnchor(
            category = HomeCategory.FOLLOW,
            popularSubCategory = PopularSubCategory.COMPREHENSIVE,
            firstVisibleItemIndex = 3,
            firstVisibleItemScrollOffset = 20,
            headerOffsetPx = -16f
        )

        assertFalse(
            shouldRestoreHomeFeedScrollAnchor(
                isTopLevelActive = false,
                hasSyncedPagerWithState = true,
                anchor = anchor
            )
        )
        assertFalse(
            shouldRestoreHomeFeedScrollAnchor(
                isTopLevelActive = true,
                hasSyncedPagerWithState = false,
                anchor = anchor
            )
        )
        assertFalse(
            shouldRestoreHomeFeedScrollAnchor(
                isTopLevelActive = true,
                hasSyncedPagerWithState = true,
                anchor = null
            )
        )
        assertTrue(
            shouldRestoreHomeFeedScrollAnchor(
                isTopLevelActive = true,
                hasSyncedPagerWithState = true,
                anchor = anchor
            )
        )
    }

    @Test
    fun restorePlan_correctsGridAndHeaderIndependently() {
        val anchor = captureHomeFeedScrollAnchor(
            category = HomeCategory.RECOMMEND,
            popularSubCategory = PopularSubCategory.COMPREHENSIVE,
            firstVisibleItemIndex = 4,
            firstVisibleItemScrollOffset = 36,
            headerOffsetPx = -28f
        )

        assertEquals(
            HomeFeedScrollRestorePlan(restoreGrid = false, restoreHeader = false),
            resolveHomeFeedScrollRestorePlan(
                currentIndex = 4,
                currentOffset = 36,
                currentHeaderOffsetPx = -28f,
                anchor = anchor
            )
        )
        assertEquals(
            HomeFeedScrollRestorePlan(restoreGrid = true, restoreHeader = false),
            resolveHomeFeedScrollRestorePlan(
                currentIndex = 5,
                currentOffset = 36,
                currentHeaderOffsetPx = -28f,
                anchor = anchor
            )
        )
        assertEquals(
            HomeFeedScrollRestorePlan(restoreGrid = true, restoreHeader = false),
            resolveHomeFeedScrollRestorePlan(
                currentIndex = 4,
                currentOffset = 80,
                currentHeaderOffsetPx = -28f,
                anchor = anchor
            )
        )
        assertEquals(
            HomeFeedScrollRestorePlan(restoreGrid = false, restoreHeader = true),
            resolveHomeFeedScrollRestorePlan(
                currentIndex = 4,
                currentOffset = 36,
                currentHeaderOffsetPx = 0f,
                anchor = anchor
            )
        )
        assertEquals(
            HomeFeedScrollRestorePlan(restoreGrid = true, restoreHeader = true),
            resolveHomeFeedScrollRestorePlan(
                currentIndex = 5,
                currentOffset = 80,
                currentHeaderOffsetPx = 0f,
                anchor = anchor
            )
        )
    }

    @Test
    fun restorePlan_preservesIndependentToleranceBoundaries() {
        val anchor = captureHomeFeedScrollAnchor(
            category = HomeCategory.POPULAR,
            popularSubCategory = PopularSubCategory.COMPREHENSIVE,
            firstVisibleItemIndex = 4,
            firstVisibleItemScrollOffset = 36,
            headerOffsetPx = -28f
        )
        for (offset in listOf(35, 36, 37)) {
            for (header in listOf(-28.5f, -28f, -27.5f)) {
                assertEquals(
                    HomeFeedScrollRestorePlan(restoreGrid = false, restoreHeader = false),
                    resolveHomeFeedScrollRestorePlan(4, offset, header, anchor)
                )
            }
        }
        assertEquals(
            HomeFeedScrollRestorePlan(restoreGrid = true, restoreHeader = false),
            resolveHomeFeedScrollRestorePlan(4, 34, -28.5f, anchor)
        )
        assertEquals(
            HomeFeedScrollRestorePlan(restoreGrid = false, restoreHeader = true),
            resolveHomeFeedScrollRestorePlan(4, 37, -27.25f, anchor)
        )
    }

    @Test
    fun bottomBarListPadding_staysReservedForScrollHideAndAlwaysVisible() {
        assertFalse(
            shouldReserveHomeBottomBarListPadding(
                useSideNavigation = true,
                bottomBarVisibilityMode = SettingsManager.BottomBarVisibilityMode.ALWAYS_VISIBLE
            )
        )
        assertFalse(
            shouldReserveHomeBottomBarListPadding(
                useSideNavigation = false,
                bottomBarVisibilityMode = SettingsManager.BottomBarVisibilityMode.ALWAYS_HIDDEN
            )
        )
        assertTrue(
            shouldReserveHomeBottomBarListPadding(
                useSideNavigation = false,
                bottomBarVisibilityMode = SettingsManager.BottomBarVisibilityMode.ALWAYS_VISIBLE
            )
        )
        assertTrue(
            shouldReserveHomeBottomBarListPadding(
                useSideNavigation = false,
                bottomBarVisibilityMode = SettingsManager.BottomBarVisibilityMode.SCROLL_HIDE
            )
        )
    }
}
