package com.android.purebilibili.feature.dynamic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DynamicTabPolicyTest {

    @Test
    fun `visible dynamic tabs follow fixed app order and ignore unknown ids`() {
        val result = resolveDynamicVisibleTabs(
            setOf("article", "all", "unknown")
        )

        assertEquals(
            listOf("all", "article"),
            result.map { it.id }
        )
    }

    @Test
    fun `visible dynamic tabs fall back to all when all tabs are hidden`() {
        val result = resolveDynamicVisibleTabs(emptySet())

        assertEquals(listOf("all"), result.map { it.id })
    }

    @Test
    fun `selected dynamic tab falls back to first visible tab when current tab is hidden`() {
        val visibleTabs = resolveDynamicVisibleTabs(setOf("all", "article"))

        assertEquals(
            0,
            resolveDynamicSelectedTabWithinVisibleTabs(
                selectedTab = 2,
                visibleTabs = visibleTabs
            )
        )
        assertEquals(
            0,
            resolveDynamicSelectedVisibleTabIndex(
                selectedTab = 2,
                visibleTabs = visibleTabs
            )
        )
    }

    @Test
    fun `toggling dynamic tab visibility never hides the last remaining tab`() {
        val visibleOnlyAll = setOf("all")

        assertFalse(
            shouldAllowDynamicTabVisibilityToggleOff(
                currentVisibleTabIds = visibleOnlyAll,
                targetTabId = "all"
            )
        )
        assertEquals(
            visibleOnlyAll,
            resolveDynamicVisibleTabIdsAfterToggle(
                currentVisibleTabIds = visibleOnlyAll,
                targetTabId = "all"
            )
        )
    }

    @Test
    fun `toggling dynamic tab visibility adds and removes tabs from the visible set`() {
        val hiddenArticle = resolveDynamicVisibleTabIdsAfterToggle(
            currentVisibleTabIds = defaultDynamicTabVisibleIds,
            targetTabId = "article"
        )
        val restoredArticle = resolveDynamicVisibleTabIdsAfterToggle(
            currentVisibleTabIds = hiddenArticle,
            targetTabId = "article"
        )

        assertFalse("article" in hiddenArticle)
        assertTrue("article" in restoredArticle)
    }

    @Test
    fun `reselecting the current dynamic tab scrolls to top instead of switching`() {
        assertEquals(
            DynamicTabReselectAction.SCROLL_TO_TOP,
            resolveDynamicTabReselectAction(currentVisibleIndex = 2, tappedVisibleIndex = 2)
        )
        assertEquals(
            DynamicTabReselectAction.SWITCH_TAB,
            resolveDynamicTabReselectAction(currentVisibleIndex = 1, tappedVisibleIndex = 3)
        )
    }

    @Test
    fun `pager key and content tolerate a stale page after tabs are hidden`() {
        val visibleTabs = resolveDynamicVisibleTabs(setOf("all", "video", "article"))

        assertEquals(3, resolveDynamicPagerTabKey(visibleTabs, page = 2))
        assertEquals(
            DynamicPagerInvalidPageKey(page = 3),
            resolveDynamicPagerTabKey(visibleTabs, page = 3)
        )
        assertEquals(null, visibleTabs.getOrNull(3))
    }

    @Test
    fun `watch later and history tabs are opt-in and can replace or extend feed tabs`() {
        assertFalse(DYNAMIC_TAB_ID_WATCH_LATER in defaultDynamicTabVisibleIds)
        assertFalse(DYNAMIC_TAB_ID_HISTORY in defaultDynamicTabVisibleIds)

        val swapped = resolveDynamicVisibleTabs(
            visibleTabIds = setOf("all", "pgc", DYNAMIC_TAB_ID_WATCH_LATER, DYNAMIC_TAB_ID_HISTORY),
            tabOrder = listOf("all", DYNAMIC_TAB_ID_WATCH_LATER, DYNAMIC_TAB_ID_HISTORY, "pgc"),
        )
        assertEquals(
            listOf("all", DYNAMIC_TAB_ID_WATCH_LATER, DYNAMIC_TAB_ID_HISTORY, "pgc"),
            swapped.map { it.id },
        )
        assertEquals(DynamicTabKind.WATCH_LATER, resolveDynamicTabKind(DYNAMIC_TAB_INDEX_WATCH_LATER))
        assertEquals(DynamicTabKind.HISTORY, resolveDynamicTabKind(DYNAMIC_TAB_INDEX_HISTORY))
        assertTrue(shouldShowDynamicUpListForTab(0))
        assertFalse(shouldShowDynamicUpListForTab(DYNAMIC_TAB_INDEX_WATCH_LATER))
        assertFalse(shouldShowDynamicUpListForTab(DYNAMIC_TAB_INDEX_HISTORY))
        assertFalse(shouldUseScrollableDynamicTabRow(4))
        assertTrue(shouldUseScrollableDynamicTabRow(5))
    }
}
