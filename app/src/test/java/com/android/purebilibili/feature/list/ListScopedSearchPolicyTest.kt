package com.android.purebilibili.feature.list

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListScopedSearchPolicyTest {

    @Test
    fun listScopedSearch_requiresBottomBarSearchEnabled() {
        assertTrue(
            isListScopedSearchActive(
                bottomBarSearchEnabled = true,
                listScopedSearchEnabled = true,
            )
        )
        assertFalse(
            isListScopedSearchActive(
                bottomBarSearchEnabled = false,
                listScopedSearchEnabled = true,
            )
        )
        assertFalse(
            isListScopedSearchActive(
                bottomBarSearchEnabled = true,
                listScopedSearchEnabled = false,
            )
        )
        assertFalse(
            isListScopedSearchActive(
                bottomBarSearchEnabled = false,
                listScopedSearchEnabled = false,
            )
        )
    }

    @Test
    fun `dynamic resolves to its own list scoped search channel`() {
        assertEquals(
            ListScopedSearchChannelKind.DYNAMIC,
            resolveListScopedSearchChannelKind("DYNAMIC"),
        )
        assertEquals(
            ListScopedSearchChannelKind.HISTORY,
            resolveListScopedSearchChannelKind("HISTORY"),
        )
        assertEquals(
            ListScopedSearchChannelKind.FAVORITE,
            resolveListScopedSearchChannelKind("FAVORITE_SUBSCRIBED"),
        )
        assertEquals(
            ListScopedSearchChannelKind.WATCH_LATER,
            resolveListScopedSearchChannelKind("WATCHLATER"),
        )
        assertEquals(
            ListScopedSearchChannelKind.NONE,
            resolveListScopedSearchChannelKind("HOME"),
        )
    }
}
