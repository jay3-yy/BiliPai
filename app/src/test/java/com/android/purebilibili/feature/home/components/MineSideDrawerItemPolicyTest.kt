package com.android.purebilibili.feature.home.components

import kotlin.test.Test
import kotlin.test.assertEquals

class MineSideDrawerItemPolicyTest {

    @Test
    fun `default order places listen video right below inbox`() {
        val inboxIndex = DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS.indexOf(HomeDrawerMenuItem.INBOX.id)
        val listenIndex = DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS.indexOf(HomeDrawerMenuItem.LISTEN_VIDEO.id)
        assertEquals(inboxIndex + 1, listenIndex)
    }

    @Test
    fun `parseHomeDrawerItemOrder deduplicates skips unknown ids and appends missing items`() {
        val parsed = parseHomeDrawerItemOrder("favorite,unknown,favorite,history")
        assertEquals(HomeDrawerMenuItem.FAVORITE, parsed[0])
        assertEquals(HomeDrawerMenuItem.HISTORY, parsed[1])
        assertEquals(DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS.size, parsed.size)
        assertEquals(HomeDrawerMenuItem.LISTEN_VIDEO, parsed.last())
    }

    @Test
    fun `moveHomeDrawerItem moves within bounds without dropping entries`() {
        val initial = listOf("inbox", "listen_video", "history")
        val movedUp = moveHomeDrawerItem(initial, "listen_video", -1)
        assertEquals("listen_video", movedUp.first())
        assertEquals(DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS.size, movedUp.size)

        val clampedTop = moveHomeDrawerItem(movedUp, "listen_video", -1)
        assertEquals(movedUp, clampedTop)

        val lastId = movedUp.last()
        val clampedBottom = moveHomeDrawerItem(movedUp, lastId, 1)
        assertEquals(movedUp, clampedBottom)
    }

    @Test
    fun `moveHomeDrawerItemTo moves across multiple positions and clamps out of range`() {
        val lastIndex = DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS.lastIndex
        val lastId = DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS.last()

        val movedToTop = moveHomeDrawerItemTo(DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS, lastIndex, 0)
        assertEquals(lastId, movedToTop.first())
        assertEquals(DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS.size, movedToTop.size)

        val movedToMiddle = moveHomeDrawerItemTo(movedToTop, 0, 5)
        assertEquals(lastId, movedToMiddle[5])
        assertEquals(DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS.size, movedToMiddle.size)

        assertEquals(movedToMiddle, moveHomeDrawerItemTo(movedToMiddle, -1, 2))
        val clampedEnd = moveHomeDrawerItemTo(movedToMiddle, 0, 99)
        assertEquals(movedToMiddle.first(), clampedEnd.last())
        assertEquals(movedToMiddle.size, clampedEnd.size)
    }

    @Test
    fun `hidden drawer items parse serialize and filter visible items cleanly`() {
        val parsed = parseHomeDrawerHiddenItemIds("listen_video,unknown,bangumi,listen_video")
        assertEquals(setOf("listen_video", "bangumi"), parsed)
        assertEquals("bangumi,listen_video", serializeHomeDrawerHiddenItemIds(parsed))

        val visibleWithoutSwitch = resolveVisibleHomeDrawerItems(
            orderIds = listOf("listen_video", "account_switch", "inbox", "bangumi"),
            hiddenIds = parsed,
            includeAccountSwitch = false,
        )
        assertEquals(HomeDrawerMenuItem.INBOX, visibleWithoutSwitch.first())
        assertEquals(false, HomeDrawerMenuItem.ACCOUNT_SWITCH in visibleWithoutSwitch)
        assertEquals(false, HomeDrawerMenuItem.LISTEN_VIDEO in visibleWithoutSwitch)
        assertEquals(false, HomeDrawerMenuItem.BANGUMI in visibleWithoutSwitch)

        val visibleWithSwitch = resolveVisibleHomeDrawerItems(
            orderIds = listOf("account_switch", "inbox"),
            hiddenIds = setOf("inbox"),
            includeAccountSwitch = true,
        )
        assertEquals(HomeDrawerMenuItem.ACCOUNT_SWITCH, visibleWithSwitch.first())
        assertEquals(false, HomeDrawerMenuItem.INBOX in visibleWithSwitch)
    }
}
