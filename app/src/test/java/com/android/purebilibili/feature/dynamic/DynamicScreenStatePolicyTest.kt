package com.android.purebilibili.feature.dynamic

import com.android.purebilibili.data.model.response.DynamicAuthorModule
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.model.response.DynamicModules
import com.android.purebilibili.feature.dynamic.components.sidebarLiveFoldDurationMillis
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DynamicScreenStatePolicyTest {

    @Test
    fun liveFoldDurationScalesWithHeightAndRemainingTravel() {
        for (standard in listOf(180, 200)) {
            val short = sidebarLiveFoldDurationMillis(72f, 1f, standard)
            val medium = sidebarLiveFoldDurationMillis(320f, 1f, standard)
            val tall = sidebarLiveFoldDurationMillis(640f, 1f, standard)
            assertEquals(standard, short)
            assertTrue(short < medium && medium < tall)
            assertEquals(480, sidebarLiveFoldDurationMillis(2000f, 1f, standard))
            assertTrue(sidebarLiveFoldDurationMillis(640f, 0.25f, standard) in 1 until tall)
            assertEquals(0, sidebarLiveFoldDurationMillis(640f, 0f, standard))
        }
    }

    @Test
    fun notInterestedIdsAreNormalizedAndBounded() {
        assertEquals(
            setOf("2", "3"),
            normalizeDynamicNotInterestedIds(listOf(" 1 ", "", "2", "2", "3"), maxSize = 2),
        )
    }


    @Test
    fun `selecting an author from pgc opens all dynamics with that author`() {
        val targetTab = resolveDynamicAuthorSelectionTab(2)
        val selectedUid = resolveDynamicSelectedUserIdAfterClick(null, 42L)
        assertEquals(0, targetTab)
        assertEquals(42L, selectedUid)
        assertTrue(shouldUseSelectedUserDynamicFeed(targetTab, selectedUid))
        assertFalse(shouldUseSelectedUserDynamicFeed(2, selectedUid))
    }

    @Test
    fun `author selection preserves all video and article categories`() {
        for (tab in listOf(0, 1, 3)) {
            assertEquals(tab, resolveDynamicAuthorSelectionTab(tab))
        }
    }

    @Test
    fun `horizontal user list should use compact vertical padding`() {
        assertEquals(4, resolveHorizontalUserListVerticalPaddingDp())
    }

    @Test
    fun `horizontal user list collapses once feed leaves top`() {
        assertFalse(
            shouldCollapseDynamicHorizontalUserList(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0
            )
        )
        assertTrue(
            shouldCollapseDynamicHorizontalUserList(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 1,
                topTolerancePx = DynamicHeaderCollapseTriggerPx,
            )
        )
        assertTrue(
            shouldCollapseDynamicHorizontalUserList(
                firstVisibleItemIndex = 1,
                firstVisibleItemScrollOffset = 0
            )
        )
        assertFalse(
            shouldCollapseDynamicHorizontalUserList(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 200,
                topTolerancePx = 200,
            )
        )
        assertTrue(
            shouldCollapseDynamicHorizontalUserList(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 201,
                topTolerancePx = 200,
            )
        )
    }

    @Test
    fun `horizontal user list height follows scroll like home header`() {
        assertEquals(
            96,
            resolveDynamicScrollCollapsedHeaderHeightPx(
                expandedHeightPx = 96,
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
            )
        )
        assertEquals(
            64,
            resolveDynamicScrollCollapsedHeaderHeightPx(
                expandedHeightPx = 96,
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 32,
            )
        )
        assertEquals(
            -32,
            resolveDynamicScrollCollapsedHeaderOffsetYPx(
                expandedHeightPx = 96,
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 32,
            )
        )
        assertEquals(
            0,
            resolveDynamicScrollCollapsedHeaderHeightPx(
                expandedHeightPx = 96,
                firstVisibleItemIndex = 1,
                firstVisibleItemScrollOffset = 0,
            )
        )
    }

    @Test
    fun `dynamic top bar collapse respects optional setting`() {
        assertFalse(
            shouldCollapseDynamicTopBar(
                collapseOnScrollEnabled = false,
                firstVisibleItemIndex = 1,
                firstVisibleItemScrollOffset = 20
            )
        )
        assertTrue(
            shouldCollapseDynamicTopBar(
                collapseOnScrollEnabled = true,
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 1,
                topTolerancePx = DynamicHeaderCollapseTriggerPx,
            )
        )
        assertTrue(
            shouldCollapseDynamicTopBar(
                collapseOnScrollEnabled = true,
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 12
            )
        )
        assertFalse(
            shouldCollapseDynamicTopBar(
                collapseOnScrollEnabled = true,
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0
            )
        )
    }

    @Test
    fun `error overlay should show when active list is empty and error exists`() {
        assertTrue(
            shouldShowDynamicErrorOverlay(
                error = "加载失败",
                activeItemsCount = 0
            )
        )
    }

    @Test
    fun `error overlay should hide when active list has data`() {
        assertFalse(
            shouldShowDynamicErrorOverlay(
                error = "加载失败",
                activeItemsCount = 3
            )
        )
    }

    @Test
    fun `loading footer should follow active list size`() {
        assertTrue(shouldShowDynamicLoadingFooter(isLoading = true, activeItemsCount = 1))
        assertFalse(shouldShowDynamicLoadingFooter(isLoading = true, activeItemsCount = 0))
        assertFalse(shouldShowDynamicLoadingFooter(isLoading = false, activeItemsCount = 2))
    }

    @Test
    fun `dynamic feed loads more from furthest visible waterfall lane`() {
        val visibleLaneIndices = listOf(18, 22, 20)

        assertTrue(
            shouldLoadMoreDynamicFeed(
                furthestVisibleItemIndex = visibleLaneIndices.maxOrNull(),
                totalItemsCount = 25,
                allowAutomaticLoadMore = true,
                isLoading = false,
                hasMore = true,
            )
        )
        assertFalse(
            shouldLoadMoreDynamicFeed(
                furthestVisibleItemIndex = 20,
                totalItemsCount = 25,
                allowAutomaticLoadMore = true,
                isLoading = false,
                hasMore = true,
            )
        )
    }

    @Test
    fun `author category searches the next page before any result is visible`() {
        assertTrue(
            shouldLoadMoreDynamicFeed(
                furthestVisibleItemIndex = 1,
                totalItemsCount = 7,
                allowAutomaticLoadMore = true,
                isLoading = false,
                hasMore = true,
                isSelectedUserFeedEmpty = true,
            )
        )
        assertFalse(
            shouldLoadMoreDynamicFeed(
                furthestVisibleItemIndex = 1,
                totalItemsCount = 7,
                allowAutomaticLoadMore = true,
                isLoading = false,
                hasMore = true,
                error = "请求超时",
                isSelectedUserFeedEmpty = true,
            )
        )
    }

    @Test
    fun `dynamic feed does not load more when pagination is unavailable`() {
        assertFalse(
            shouldLoadMoreDynamicFeed(
                furthestVisibleItemIndex = 22,
                totalItemsCount = 25,
                allowAutomaticLoadMore = false,
                isLoading = false,
                hasMore = true,
            )
        )
        assertFalse(
            shouldLoadMoreDynamicFeed(
                furthestVisibleItemIndex = 22,
                totalItemsCount = 25,
                allowAutomaticLoadMore = true,
                isLoading = true,
                hasMore = true,
            )
        )
        assertFalse(
            shouldLoadMoreDynamicFeed(
                furthestVisibleItemIndex = 22,
                totalItemsCount = 25,
                allowAutomaticLoadMore = true,
                isLoading = false,
                hasMore = false,
            )
        )
    }

    @Test
    fun `dynamic feed pauses automatic pagination after a request error`() {
        assertFalse(
            shouldLoadMoreDynamicFeed(
                furthestVisibleItemIndex = 2,
                totalItemsCount = 3,
                allowAutomaticLoadMore = true,
                isLoading = false,
                hasMore = true,
                error = "请求数据发生错误",
            )
        )
        assertTrue(
            shouldLoadMoreDynamicFeed(
                furthestVisibleItemIndex = 2,
                totalItemsCount = 3,
                allowAutomaticLoadMore = true,
                isLoading = false,
                hasMore = true,
                error = null,
            )
        )
    }

    @Test
    fun `no more footer should follow active hasMore and list size`() {
        assertTrue(shouldShowDynamicNoMoreFooter(hasMore = false, activeItemsCount = 1))
        assertFalse(shouldShowDynamicNoMoreFooter(hasMore = true, activeItemsCount = 1))
        assertFalse(shouldShowDynamicNoMoreFooter(hasMore = false, activeItemsCount = 0))
    }

    @Test
    fun `static empty dynamic content should reveal bottom bar`() {
        assertTrue(
            shouldRevealDynamicBottomBarForStaticContent(
                activeItemsCount = 0,
                isLoading = false
            )
        )
        assertFalse(
            shouldRevealDynamicBottomBarForStaticContent(
                activeItemsCount = 0,
                isLoading = true
            )
        )
        assertFalse(
            shouldRevealDynamicBottomBarForStaticContent(
                activeItemsCount = 1,
                isLoading = false
            )
        )
    }

    @Test
    fun `comment sheet should only show when a dynamic is selected`() {
        assertTrue(shouldShowDynamicCommentSheet("dyn:123"))
        assertFalse(shouldShowDynamicCommentSheet(null))
        assertFalse(shouldShowDynamicCommentSheet(""))
    }

    @Test
    fun `comment sheet total count should prefer live comment payload`() {
        assertEquals(26, resolveDynamicCommentSheetTotalCount(liveCount = 26, fallbackCount = 12))
        assertEquals(12, resolveDynamicCommentSheetTotalCount(liveCount = 0, fallbackCount = 12))
        assertEquals(0, resolveDynamicCommentSheetTotalCount(liveCount = 0, fallbackCount = -3))
    }

    @Test
    fun `unfollowed author is removed from cached dynamic lists`() {
        val state = DynamicUiState(
            items = listOf(
                buildDynamicItem(id = "100", authorMid = 11L),
                buildDynamicItem(id = "101", authorMid = 12L)
            ).toImmutableList(),
            userItems = listOf(
                buildDynamicItem(id = "200", authorMid = 11L),
                buildDynamicItem(id = "201", authorMid = 13L)
            ).toImmutableList()
        )

        val updated = resolveDynamicStateAfterAuthorUnfollow(state, authorMid = 11L)

        assertEquals(listOf("101"), updated.items.map { it.id_str })
        assertEquals(listOf("201"), updated.userItems.map { it.id_str })
    }

    @Test
    fun `temp banned dynamic is filtered from all tab presentation`() {
        val state = DynamicUiState(
            items = listOf(
                buildDynamicItem(id = "100"),
                buildDynamicItem(id = "101"),
                buildDynamicItem(id = "102")
            ).toImmutableList(),
            tempBannedDynamicIds = persistentSetOf("101")
        )

        val presentation = resolveDynamicPagePresentation(
            state = state,
            logicalTab = 0,
            selectedUserId = null
        )

        assertEquals(listOf("100", "102"), presentation.items.map { it.id_str })
    }

    @Test
    fun `temp banned dynamic is filtered from selected user presentation`() {
        val state = DynamicUiState(
            userItems = listOf(
                buildDynamicItem(id = "200"),
                buildDynamicItem(id = "201")
            ).toImmutableList(),
            tempBannedDynamicIds = persistentSetOf("201")
        )

        val presentation = resolveDynamicPagePresentation(
            state = state,
            logicalTab = 0,
            selectedUserId = 1L
        )

        assertEquals(listOf("200"), presentation.items.map { it.id_str })
    }

    @Test
    fun `unfollowed author is removed from followed user sidebar`() {
        val users = listOf(
            SidebarUser(uid = 11L, name = "removed", face = ""),
            SidebarUser(uid = 12L, name = "kept", face = "")
        )

        val updated = resolveFollowedUsersAfterAuthorUnfollow(users, authorMid = 11L)

        assertEquals(listOf(12L), updated.map { it.uid })
    }

    @Test
    fun `up panel prepends all dynamics and self without duplicating shortcuts`() {
        val users = listOf(
            SidebarUser(uid = 11L, name = "A", face = "a"),
            SidebarUser(uid = 22L, name = "me", face = "old-me"),
            SidebarUser(uid = DYNAMIC_UP_PANEL_ALL_UID, name = "全部动态", face = "")
        )
        val panel = resolveDynamicUpPanelUsers(
            users = users,
            selfUid = 22L,
            selfFace = "https://i0.hdslb.com/bfs/face/current.jpg",
            hiddenUserIds = emptySet(),
            showHidden = false,
        )

        assertEquals(listOf(DYNAMIC_UP_PANEL_ALL_UID, 22L, 11L), panel.map { it.uid })
        assertTrue(isDynamicUpPanelAllShortcut(-1L))
        assertTrue(isDynamicUpPanelShortcut(-1L, selfUid = 22L))
        assertTrue(isDynamicUpPanelShortcut(22L, selfUid = 22L))
        assertFalse(isDynamicUpPanelShortcut(11L, selfUid = 22L))
        assertTrue(isDynamicUpPanelItemSelected(selectedUserId = null, itemUid = -1L))
        assertTrue(isDynamicUpPanelItemSelected(selectedUserId = 11L, itemUid = 11L))
        assertFalse(isDynamicUpPanelItemSelected(selectedUserId = 11L, itemUid = -1L))
    }

    @Test
    fun `self has a hide action but only ordinary authors can be pinned`() {
        val all = resolveDynamicUpPanelMenu(DYNAMIC_UP_PANEL_ALL_UID, selfUid = 22L)
        val self = resolveDynamicUpPanelMenu(22L, selfUid = 22L)
        val author = resolveDynamicUpPanelMenu(11L, selfUid = 22L)

        assertFalse(all.canHide)
        assertFalse(all.canPin)
        assertTrue(self.canHide)
        assertFalse(self.canPin)
        assertTrue(author.canHide)
        assertTrue(author.canPin)
    }

    @Test
    fun `hidden self stays out of the panel even when the feed contains self`() {
        val author = SidebarUser(uid = 11L, name = "A", face = "a", isPinned = true)
        val duplicate = SidebarUser(uid = 22L, name = "me", face = "old-me")
        fun panel(hidden: Set<Long>, showHidden: Boolean) = resolveDynamicUpPanelUsers(
            users = listOf(author, duplicate),
            selfUid = 22L,
            selfFace = "current",
            hiddenUserIds = hidden,
            showHidden = showHidden,
        )

        val hidden = panel(setOf(22L), showHidden = false)
        assertEquals(listOf(DYNAMIC_UP_PANEL_ALL_UID, 11L), hidden.map { it.uid })
        assertEquals(author, hidden.last())

        val revealed = panel(setOf(22L), showHidden = true)
        assertEquals(listOf(DYNAMIC_UP_PANEL_ALL_UID, 22L, 11L), revealed.map { it.uid })
        assertTrue(revealed[1].isHidden)
        assertEquals("current", revealed[1].face)

        val restored = panel(emptySet(), showHidden = false)
        assertEquals(listOf(DYNAMIC_UP_PANEL_ALL_UID, 22L, 11L), restored.map { it.uid })
        assertFalse(restored[1].isHidden)
    }

    @Test
    fun `self visibility works without any followings and guests never get a self shortcut`() {
        fun panel(uid: Long, showHidden: Boolean) = resolveDynamicUpPanelUsers(
            users = emptyList(),
            selfUid = uid,
            selfFace = "",
            hiddenUserIds = setOf(22L),
            showHidden = showHidden,
        ).map { it.uid }

        assertEquals(listOf(DYNAMIC_UP_PANEL_ALL_UID), panel(22L, showHidden = false))
        assertEquals(listOf(DYNAMIC_UP_PANEL_ALL_UID, 22L), panel(22L, showHidden = true))
        assertEquals(listOf(DYNAMIC_UP_PANEL_ALL_UID, 11L), panel(11L, showHidden = false))
        assertEquals(listOf(DYNAMIC_UP_PANEL_ALL_UID), panel(0L, showHidden = true))
    }

    @Test
    fun `disabling showSelf hides self cleanly without counting toward hidden toggle`() {
        val author = SidebarUser(uid = 11L, name = "A", face = "a")

        val hiddenOff = resolveDynamicUpPanelUsers(
            users = listOf(author),
            selfUid = 22L,
            selfFace = "current",
            hiddenUserIds = emptySet(),
            showHidden = false,
            showSelf = false,
        )
        val hiddenOn = resolveDynamicUpPanelUsers(
            users = listOf(author),
            selfUid = 22L,
            selfFace = "current",
            hiddenUserIds = setOf(22L),
            showHidden = true,
            showSelf = false,
        )

        assertEquals(listOf(DYNAMIC_UP_PANEL_ALL_UID, 11L), hiddenOff.map { it.uid })
        assertEquals(listOf(DYNAMIC_UP_PANEL_ALL_UID, 11L), hiddenOn.map { it.uid })
        assertEquals(0, resolveDynamicUpPanelHiddenCount(setOf(22L), selfUid = 22L, showSelf = false))
        assertEquals(1, resolveDynamicUpPanelHiddenCount(setOf(22L, 33L), selfUid = 22L, showSelf = false))
        assertEquals(1, resolveDynamicUpPanelHiddenCount(setOf(22L), selfUid = 22L, showSelf = true))
    }

    @Test
    fun `clicking the all shortcut clears the selected user`() {
        assertNull(
            resolveDynamicSelectedUserIdAfterClick(
                selectedUserId = 10001L,
                clickedUserId = DYNAMIC_UP_PANEL_ALL_UID
            )
        )
    }

    @Test
    fun `followed user list reset should trigger only for fresh prepended refresh while viewing all`() {
        assertTrue(
            shouldResetFollowedUserListToTopOnRefresh(
                boundaryKey = "dyn:123",
                prependedCount = 3,
                selectedUserId = null,
                handledBoundaryKey = null
            )
        )
        assertFalse(
            shouldResetFollowedUserListToTopOnRefresh(
                boundaryKey = "dyn:123",
                prependedCount = 0,
                selectedUserId = null,
                handledBoundaryKey = null
            )
        )
        assertFalse(
            shouldResetFollowedUserListToTopOnRefresh(
                boundaryKey = "dyn:123",
                prependedCount = 2,
                selectedUserId = 10001L,
                handledBoundaryKey = null
            )
        )
        assertFalse(
            shouldResetFollowedUserListToTopOnRefresh(
                boundaryKey = "dyn:123",
                prependedCount = 2,
                selectedUserId = null,
                handledBoundaryKey = "dyn:123"
            )
        )
    }

    @Test
    fun `clicking the selected user again should keep the scoped feed selected`() {
        assertEquals(
            10001L,
            resolveDynamicSelectedUserIdAfterClick(
                selectedUserId = 10001L,
                clickedUserId = 10001L
            )
        )
    }

    @Test
    fun `clicking a different user should switch the dynamic filter`() {
        assertEquals(
            10002L,
            resolveDynamicSelectedUserIdAfterClick(
                selectedUserId = 10001L,
                clickedUserId = 10002L
            )
        )
        assertEquals(
            10003L,
            resolveDynamicSelectedUserIdAfterClick(
                selectedUserId = null,
                clickedUserId = 10003L
            )
        )
    }

    @Test
    fun `selected author scopes all video and article but never pgc`() {
        for (tab in listOf(0, 1, 3)) {
            assertTrue(shouldUseSelectedUserDynamicFeed(selectedTab = tab, selectedUserId = 10001L))
            assertFalse(shouldUseSelectedUserDynamicFeed(selectedTab = tab, selectedUserId = null))
        }
        assertFalse(shouldUseSelectedUserDynamicFeed(selectedTab = 2, selectedUserId = 10001L))
    }

    @Test
    fun `feed should reset scroll when tab or selected user source changes`() {
        assertTrue(
            shouldResetDynamicFeedScrollOnSourceChange(
                previousTab = 0,
                nextTab = 0,
                previousSelectedUserId = 10001L,
                nextSelectedUserId = null
            )
        )
        assertTrue(
            shouldResetDynamicFeedScrollOnSourceChange(
                previousTab = 0,
                nextTab = 0,
                previousSelectedUserId = 10001L,
                nextSelectedUserId = 10002L
            )
        )
        assertFalse(
            shouldResetDynamicFeedScrollOnSourceChange(
                previousTab = 0,
                nextTab = 0,
                previousSelectedUserId = null,
                nextSelectedUserId = null
            )
        )
    }

    @Test
    fun `saved dynamic tab restores when index is valid`() {
        assertEquals(3, resolveDynamicSelectedTab(savedTab = 3, tabCount = 4))
    }

    @Test
    fun `saved dynamic tab falls back to all when index is invalid`() {
        assertEquals(0, resolveDynamicSelectedTab(savedTab = null, tabCount = 4))
        assertEquals(0, resolveDynamicSelectedTab(savedTab = -1, tabCount = 4))
        assertEquals(0, resolveDynamicSelectedTab(savedTab = 4, tabCount = 4))
        assertEquals(0, resolveDynamicSelectedTab(savedTab = 1, tabCount = 0))
    }

    @Test
    fun `dynamic horizontal swipe switches to adjacent tab`() {
        assertEquals(
            1,
            resolveDynamicSwipeTargetTab(
                currentTab = 0,
                tabCount = 4,
                dragDistancePx = -120f
            )
        )
        assertEquals(
            2,
            resolveDynamicSwipeTargetTab(
                currentTab = 3,
                tabCount = 4,
                dragDistancePx = 120f
            )
        )
    }

    @Test
    fun `dynamic horizontal swipe ignores weak drag and clamps edges`() {
        assertNull(
            resolveDynamicSwipeTargetTab(
                currentTab = 2,
                tabCount = 4,
                dragDistancePx = -40f
            )
        )
        assertNull(
            resolveDynamicSwipeTargetTab(
                currentTab = 0,
                tabCount = 4,
                dragDistancePx = 120f
            )
        )
        assertNull(
            resolveDynamicSwipeTargetTab(
                currentTab = 3,
                tabCount = 4,
                dragDistancePx = -120f
            )
        )
    }

    @Test
    fun `dynamic request type aligns with visible tab mapping`() {
        assertEquals("all", resolveDynamicFeedRequestType(selectedTab = 0))
        assertEquals("video", resolveDynamicFeedRequestType(selectedTab = 1))
        assertEquals("pgc", resolveDynamicFeedRequestType(selectedTab = 2))
        assertEquals("article", resolveDynamicFeedRequestType(selectedTab = 3))
    }

    @Test
    fun `only content tabs use server filtered dynamic feed`() {
        assertTrue(shouldUseServerFilteredDynamicFeed(selectedTab = 1))
        assertTrue(shouldUseServerFilteredDynamicFeed(selectedTab = 2))
        assertTrue(shouldUseServerFilteredDynamicFeed(selectedTab = 3))
        assertFalse(shouldUseServerFilteredDynamicFeed(selectedTab = 0))
    }

    @Test
    fun `incremental refresh prepends new items without dropping current list when items overlap`() {
        val existing = listOf(buildDynamicItem("old_a"), buildDynamicItem("old_b")).toImmutableList()
        val result = resolveDynamicFeedStateAfterSuccess(
            currentState = DynamicUiState(items = existing),
            incomingItems = listOf(buildDynamicItem("new_1"), buildDynamicItem("old_a")),
            isRefresh = true,
            requestType = "all",
            incrementalRefreshEnabled = true,
            hasMore = true
        )

        assertEquals(
            listOf("new_1", "old_a", "old_b"),
            result.items.map { it.id_str }
        )
        assertEquals("old_a", result.incrementalRefreshBoundaryKey)
        assertEquals(1, result.incrementalPrependedCount)
        assertEquals(DynamicFeedErrorSource.NONE, result.errorSource)
        assertEquals("all", result.timelineRequestType)
    }

    @Test
    fun `incremental refresh falls back to full replacement when incoming items have no overlap with existing items`() {
        val existing = listOf(buildDynamicItem("old_a"), buildDynamicItem("old_b")).toImmutableList()
        val result = resolveDynamicFeedStateAfterSuccess(
            currentState = DynamicUiState(items = existing),
            incomingItems = listOf(buildDynamicItem("new_1"), buildDynamicItem("new_2")),
            isRefresh = true,
            requestType = "all",
            incrementalRefreshEnabled = true,
            hasMore = true
        )

        assertEquals(
            listOf("new_1", "new_2"),
            result.items.map { it.id_str }
        )
        assertEquals(null, result.incrementalRefreshBoundaryKey)
        assertEquals(0, result.incrementalPrependedCount)
        assertEquals(DynamicFeedErrorSource.NONE, result.errorSource)
    }

    @Test
    fun `incremental refresh on timeline page falls back to full replacement when page is cache placeholder`() {
        val cachedPage = DynamicTimelinePageState(
            items = listOf(buildDynamicItem("cached_old")).toImmutableList(),
            isCachePlaceholder = true
        )
        val result = resolveDynamicTimelinePageAfterSuccess(
            currentPage = cachedPage,
            incomingItems = listOf(buildDynamicItem("fresh_1"), buildDynamicItem("cached_old")),
            isRefresh = true,
            incrementalRefreshEnabled = true,
            hasMore = true
        )

        assertEquals(
            listOf("fresh_1", "cached_old"),
            result.items.map { it.id_str }
        )
        assertEquals(null, result.incrementalRefreshBoundaryKey)
        assertEquals(0, result.incrementalPrependedCount)
        assertFalse(result.isCachePlaceholder)
    }

    @Test
    fun `incremental refresh keeps merged timeline sorted by publish timestamp`() {
        val existing = listOf(
            buildDynamicItem(id = "today_0900", pubTs = 1_800L),
            buildDynamicItem(id = "yesterday_2300", pubTs = 900L)
        ).toImmutableList()
        val result = resolveDynamicFeedStateAfterSuccess(
            currentState = DynamicUiState(
                items = existing,
                timelineRequestType = "all"
            ),
            incomingItems = listOf(
                buildDynamicItem(id = "today_1000", pubTs = 2_000L),
                buildDynamicItem(id = "today_0900", pubTs = 1_800L)
            ),
            isRefresh = true,
            requestType = "all",
            incrementalRefreshEnabled = true,
            hasMore = true
        )

        assertEquals(
            listOf("today_1000", "today_0900", "yesterday_2300"),
            result.items.map { it.id_str }
        )
    }

    @Test
    fun `pagination append keeps server page order instead of resorting the entire list`() {
        val existing = listOf(
            buildDynamicItem(id = "newer", pubTs = 2_000L),
            buildDynamicItem(id = "older", pubTs = 1_000L)
        ).toImmutableList()
        val result = resolveDynamicFeedStateAfterSuccess(
            currentState = DynamicUiState(items = existing),
            incomingItems = listOf(
                buildDynamicItem(id = "page_second", pubTs = 1_200L),
                buildDynamicItem(id = "page_first", pubTs = 1_300L)
            ),
            isRefresh = false,
            requestType = "all",
            incrementalRefreshEnabled = true,
            hasMore = true
        )

        assertEquals(
            listOf("newer", "older", "page_second", "page_first"),
            result.items.map { it.id_str }
        )
    }

    @Test
    fun `incremental refresh does not merge items from a different dynamic feed type`() {
        val result = resolveDynamicFeedStateAfterSuccess(
            currentState = DynamicUiState(
                items = listOf(buildDynamicItem("pgc_old")).toImmutableList(),
                timelineRequestType = "pgc"
            ),
            incomingItems = listOf(buildDynamicItem("all_new")),
            isRefresh = true,
            requestType = "all",
            incrementalRefreshEnabled = true,
            hasMore = true
        )

        assertEquals(listOf("all_new"), result.items.map { it.id_str })
        assertEquals("all", result.timelineRequestType)
        assertEquals(null, result.incrementalRefreshBoundaryKey)
        assertEquals(0, result.incrementalPrependedCount)
    }

    @Test
    fun `pagination failure preserves existing items and marks append error`() {
        val existing = listOf(buildDynamicItem("keep_me")).toImmutableList()
        val result = resolveDynamicFeedStateAfterFailure(
            currentState = DynamicUiState(items = existing),
            errorMessage = "网络错误",
            refresh = false
        )

        assertEquals(existing, result.items)
        assertEquals("网络错误", result.error)
        assertEquals(DynamicFeedErrorSource.APPEND, result.errorSource)
    }

    @Test
    fun `first load error is recorded as initial load source`() {
        val result = resolveDynamicFeedStateAfterFailure(
            currentState = DynamicUiState(),
            errorMessage = "未登录",
            refresh = true
        )

        assertEquals(DynamicFeedErrorSource.INITIAL_LOAD, result.errorSource)
        assertEquals("未登录", result.error)
    }

    @Test
    fun `refresh failure with existing items is not treated as append failure`() {
        val result = resolveDynamicFeedStateAfterFailure(
            currentState = DynamicUiState(items = listOf(buildDynamicItem("keep_me")).toImmutableList()),
            errorMessage = "刷新失败",
            refresh = true
        )

        assertEquals(DynamicFeedErrorSource.REFRESH, result.errorSource)
        assertEquals("刷新失败", result.error)
    }

    @Test
    fun `selected user presentation state uses user scoped loading and error`() {
        val state = DynamicUiState(
            isLoading = false,
            error = "主时间线错误",
            userIsLoading = true,
            userError = "用户动态错误"
        )

        assertTrue(
            resolveDynamicActiveLoadingState(
                currentState = state,
                selectedUserId = 10001L
            )
        )
        assertEquals(
            "用户动态错误",
            resolveDynamicActiveError(
                currentState = state,
                selectedUserId = 10001L
            )
        )
        assertEquals(
            "主时间线错误",
            resolveDynamicActiveError(
                currentState = state,
                selectedUserId = null
            )
        )
    }

    @Test
    fun `isDynamicItemRealUser rejects UGC season and PGC dynamics`() {
        val ugcSeasonItem = DynamicItem(
            type = "DYNAMIC_TYPE_UGC_SEASON",
            modules = DynamicModules(
                module_author = DynamicAuthorModule(mid = 1001L, name = "合集作者", following = true)
            )
        )
        val pgcItem = DynamicItem(
            type = "DYNAMIC_TYPE_PGC",
            modules = DynamicModules(
                module_author = DynamicAuthorModule(mid = 1002L, name = "番剧", following = true)
            )
        )
        val regularItem = DynamicItem(
            type = "DYNAMIC_TYPE_AV",
            modules = DynamicModules(
                module_author = DynamicAuthorModule(mid = 1003L, name = "普通UP", following = true)
            )
        )

        assertFalse(isDynamicItemRealUser(ugcSeasonItem))
        assertFalse(isDynamicItemRealUser(pgcItem))
        assertTrue(isDynamicItemRealUser(regularItem))
    }

    @Test
    fun `isDynamicItemRealUser rejects authors with following set to false`() {
        val unfollowedItem = DynamicItem(
            type = "DYNAMIC_TYPE_AV",
            modules = DynamicModules(
                module_author = DynamicAuthorModule(mid = 2001L, name = "未关注UP", following = false)
            )
        )
        val followedItem = DynamicItem(
            type = "DYNAMIC_TYPE_AV",
            modules = DynamicModules(
                module_author = DynamicAuthorModule(mid = 2001L, name = "已关注UP", following = true)
            )
        )

        assertFalse(isDynamicItemRealUser(unfollowedItem))
        assertTrue(isDynamicItemRealUser(followedItem))
    }

    @Test
    fun `extractUsersFromDynamicItems ignores UGC season and deduplicates identical name and face`() {
        val items = listOf(
            DynamicItem(
                type = "DYNAMIC_TYPE_UGC_SEASON",
                modules = DynamicModules(
                    module_author = DynamicAuthorModule(mid = 9001L, name = "装机猿PC问答3", face = "face1")
                )
            ),
            DynamicItem(
                type = "DYNAMIC_TYPE_UGC_SEASON",
                modules = DynamicModules(
                    module_author = DynamicAuthorModule(mid = 9002L, name = "装机猿PC问答3", face = "face1")
                )
            ),
            DynamicItem(
                type = "DYNAMIC_TYPE_AV",
                modules = DynamicModules(
                    module_author = DynamicAuthorModule(mid = 260882L, name = "远古时代装机猿", face = "face2", pub_ts = 1000L, following = true)
                )
            ),
            DynamicItem(
                type = "DYNAMIC_TYPE_AV",
                modules = DynamicModules(
                    module_author = DynamicAuthorModule(mid = 260882L, name = "远古时代装机猿", face = "face2", pub_ts = 2000L, following = true)
                )
            )
        )

        val users = extractUsersFromDynamicItems(items)

        assertEquals(1, users.size)
        assertEquals(260882L, users[0].uid)
        assertEquals("远古时代装机猿", users[0].name)
        assertEquals(2000L, users[0].lastActiveTs)
    }

    @Test
    fun `resolveMergedFollowedUsers preserves followed whitelist and does not add unfollowed authors from dynamics`() {
        val followingUsers = listOf(
            SidebarUser(uid = 101L, name = "关注UP 1", face = "face1"),
            SidebarUser(uid = 102L, name = "关注UP 2", face = "face2")
        )
        val dynamicUsers = listOf(
            SidebarUser(uid = 101L, name = "关注UP 1", face = "face1", lastActiveTs = 5000L),
            SidebarUser(uid = 999L, name = "装机猿PC问答3", face = "face_fake", lastActiveTs = 9999L)
        )
        val liveUsers = listOf(
            SidebarUser(
                uid = 102L,
                name = "关注UP 2",
                face = "face2",
                isLive = true,
                lastActiveTs = 6000L,
                liveRoomId = 9527L,
                liveRoomTitle = "直播标题",
            )
        )

        val merged = resolveMergedFollowedUsers(
            followingUsers = followingUsers,
            liveUsers = liveUsers,
            dynamicUsers = dynamicUsers
        )

        val uids = merged.map { it.uid }.toSet()
        assertEquals(setOf(101L, 102L), uids)
        assertFalse(uids.contains(999L), "未关注的陌生人或合集虚拟号绝不能进入关注列表")

        val user101 = merged.first { it.uid == 101L }
        assertEquals(5000L, user101.lastActiveTs)

        val user102 = merged.first { it.uid == 102L }
        assertTrue(user102.isLive)
        assertEquals(6000L, user102.lastActiveTs)
        assertEquals(9527L, user102.liveRoomId)
        assertEquals("直播标题", user102.liveRoomTitle)
    }

    @Test
    fun `resolveMergedFollowedUsers fallback deduplicates identical name and face when followingUsers is empty`() {
        val dynamicUsers = listOf(
            SidebarUser(uid = 8001L, name = "相同UP", face = "same_face", lastActiveTs = 100L),
            SidebarUser(uid = 8002L, name = "相同UP", face = "same_face", lastActiveTs = 200L),
            SidebarUser(uid = 8003L, name = "另一个UP", face = "other_face", lastActiveTs = 300L)
        )

        val merged = resolveMergedFollowedUsers(
            followingUsers = emptyList(),
            liveUsers = emptyList(),
            dynamicUsers = dynamicUsers
        )

        assertEquals(2, merged.size)
        val names = merged.map { it.name }
        assertEquals(listOf("相同UP", "另一个UP"), names)
    }

    @Test
    fun `sortDynamicFollowedUsers applies all four sort modes and respects pin and hidden flags`() {
        val users = listOf(
            SidebarUser(uid = 1L, name = "Delta", face = "", isLive = false, lastActiveTs = 100L),
            SidebarUser(uid = 2L, name = "Bravo", face = "", isLive = true, lastActiveTs = 50L),
            SidebarUser(uid = 3L, name = "Alpha", face = "", isLive = false, lastActiveTs = 0L),
            SidebarUser(uid = 4L, name = "Charlie", face = "", isLive = false, lastActiveTs = 200L),
            SidebarUser(uid = 5L, name = "Echo", face = "", isLive = false, lastActiveTs = 300L),
        )
        val pinned = setOf(1L)
        val hidden = setOf(5L)
        val updated = setOf(3L)

        // 有更新优先: 置顶(1) -> 直播(2) -> 未读红点(3) -> 最近活跃(4)
        assertEquals(
            listOf(1L, 2L, 3L, 4L),
            sortDynamicFollowedUsers(
                users = users,
                pinnedUserIds = pinned,
                hiddenUserIds = hidden,
                showHidden = false,
                sortUpdateMids = updated,
                sortMode = com.android.purebilibili.core.store.home.DynamicUpListSortMode.UPDATES_FIRST,
            ).map { it.uid },
        )

        // 最近活跃: 置顶(1) -> 直播(2) -> 最近活跃(4) -> 名称/无活跃(3)
        assertEquals(
            listOf(1L, 2L, 4L, 3L),
            sortDynamicFollowedUsers(
                users = users,
                pinnedUserIds = pinned,
                hiddenUserIds = hidden,
                showHidden = false,
                sortUpdateMids = updated,
                sortMode = com.android.purebilibili.core.store.home.DynamicUpListSortMode.RECENT_ACTIVE,
            ).map { it.uid },
        )

        // 仅未读优先: 置顶(1) -> 未读红点(3) -> 最近活跃(4) -> 直播不提权(2)
        assertEquals(
            listOf(1L, 3L, 4L, 2L),
            sortDynamicFollowedUsers(
                users = users,
                pinnedUserIds = pinned,
                hiddenUserIds = hidden,
                showHidden = false,
                sortUpdateMids = updated,
                sortMode = com.android.purebilibili.core.store.home.DynamicUpListSortMode.UPDATES_ONLY_PRIORITY,
            ).map { it.uid },
        )

        // 按名称: 置顶(1) -> Alpha(3) -> Bravo(2) -> Charlie(4)
        assertEquals(
            listOf(1L, 3L, 2L, 4L),
            sortDynamicFollowedUsers(
                users = users,
                pinnedUserIds = pinned,
                hiddenUserIds = hidden,
                showHidden = false,
                sortUpdateMids = updated,
                sortMode = com.android.purebilibili.core.store.home.DynamicUpListSortMode.NAME_ASC,
            ).map { it.uid },
        )
    }

    @Test
    fun reconcileDynamicUplistUpdateMids_hidesSessionDismissedAndPrunesClearedServerEntries() {
        // 已点过的 UP(101) 服务端仍返回未读时继续隐藏；服务端已清零的 UP(202) 从已读集回收。
        val (visible1, retained1) = reconcileDynamicUplistUpdateMids(
            serverUpdates = mapOf(101L to true, 102L to true, 202L to false),
            dismissedMids = setOf(101L, 202L),
        )
        assertEquals(setOf(102L), visible1)
        assertEquals(setOf(101L), retained1)

        // 当 202 后续再发新动态时，由于此前已回收，应重新显示红点。
        val (visible2, retained2) = reconcileDynamicUplistUpdateMids(
            serverUpdates = mapOf(101L to true, 202L to true),
            dismissedMids = retained1,
        )
        assertEquals(setOf(202L), visible2)
        assertEquals(setOf(101L), retained2)
    }

    @Test
    fun `pinned posts and earlier pages cannot replace the newest post per author`() {
        val state = DynamicUiState(
            userItems = listOf(
                buildDynamicItem("900", 11L, 10L),
                buildDynamicItem("100", 11L, 100L),
                buildDynamicItem("80", 11L, 80L),
            ).toImmutableList(),
            items = listOf(
                buildDynamicItem("99", 11L, 99L),
                buildDynamicItem("110", 22L, 110L),
                buildDynamicItem("", 22L, 111L),
            ).toImmutableList(),
        )
        val latest = state.latestDynamicPosts(setOf(11L, 22L))
        assertEquals(DynamicPostMark("100", 100L), latest[11L])
        assertEquals(DynamicPostMark("110", 110L), latest[22L])
        assertEquals(setOf(11L), state.latestDynamicPosts(setOf(11L)).keys)
    }

    @Test
    fun `read progress includes newer items in another timeline tab`() {
        val state = updateDynamicTimelinePage(DynamicUiState(), "video") {
            it.copy(items = listOf(buildDynamicItem("110", 11L, 110L)).toImmutableList())
        }.copy(userItems = listOf(buildDynamicItem("100", 11L, 100L)).toImmutableList())
        assertEquals(DynamicPostMark("110", 110L), state.latestDynamicPosts(setOf(11L))[11L])
    }

    @Test
    fun `only a strictly newer post can reopen a dismissed dot on refresh`() {
        fun visible(latest: DynamicPostMark, selected: Long? = null) = reconcileDynamicUplistUpdateMids(
            serverUpdates = mapOf(11L to true, 22L to true),
            dismissedMids = setOf(11L),
            seenPosts = mapOf(11L to DynamicPostMark("100", 100L)),
            latestPosts = mapOf(11L to latest),
            selectedUserId = selected,
        ).first
        assertEquals(setOf(22L), visible(DynamicPostMark("100", 100L)))
        assertEquals(setOf(22L), visible(DynamicPostMark("100", 120L)))
        assertEquals(setOf(22L), visible(DynamicPostMark("900", 50L)))
        assertEquals(setOf(22L), visible(DynamicPostMark("99", 0L)))
        assertEquals(setOf(22L), visible(DynamicPostMark("unknown", 0L)))
        assertEquals(setOf(11L, 22L), visible(DynamicPostMark("101", 100L)))
        assertEquals(setOf(11L, 22L), visible(DynamicPostMark("101", 0L)))
        assertEquals(setOf(11L, 22L), visible(DynamicPostMark("90", 101L)))
        assertEquals(setOf(22L), visible(DynamicPostMark("101", 101L), selected = 11L))
    }

    @Test
    fun `temporarily missing author does not clear a local dismissal`() {
        val (_, retained) = reconcileDynamicUplistUpdateMids(
            serverUpdates = mapOf(22L to true),
            dismissedMids = setOf(11L),
        )
        assertEquals(setOf(11L), retained)
        val (visible, _) = reconcileDynamicUplistUpdateMids(
            serverUpdates = mapOf(11L to true, 22L to true),
            dismissedMids = retained,
        )
        assertEquals(setOf(22L), visible)
    }

    @Test
    fun `stale server flags cannot revive a seen post or hide a newer one`() {
        val (visible, _) = reconcileDynamicUplistUpdateMids(
            serverUpdates = mapOf(11L to true),
            dismissedMids = setOf(22L),
            seenPosts = mapOf(11L to DynamicPostMark("100", 100L), 22L to DynamicPostMark("200", 200L)),
            latestPosts = mapOf(11L to DynamicPostMark("100", 100L), 22L to DynamicPostMark("201", 201L)),
        )
        assertEquals(setOf(22L), visible)
    }

    @Test
    fun `disabling up update red dot hides all badges while keeping updates intact for re-enabling`() {
        val updates = setOf(11L, 22L, 33L)
        assertEquals(emptySet(), resolveDisplayedDynamicUplistUpdateMids(updates, redDotVisible = false))
        assertEquals(updates, resolveDisplayedDynamicUplistUpdateMids(updates, redDotVisible = true))
    }

    @Test
    fun `seen posts round trip through the persisted string set`() {
        val seen = mapOf(
            11L to DynamicPostMark("100", 100L),
            22L to DynamicPostMark("201", 200L),
        )
        val encoded = encodeDynamicUplistSeenPosts(seen)
        assertEquals(setOf("11:100:100", "22:201:200"), encoded)
        assertEquals(seen, decodeDynamicUplistSeenPosts(encoded))
        assertTrue(decodeDynamicUplistSeenPosts(null).isEmpty())
        assertTrue(decodeDynamicUplistSeenPosts(emptySet()).isEmpty())
    }

    @Test
    fun `seen post decoding drops malformed entries and keeps the newest per author`() {
        val decoded = decodeDynamicUplistSeenPosts(setOf(
            "11:100:100",
            "11:101:100",   // same second, larger id wins
            "22:200:abc",   // bad timestamp
            "xx:200:200",   // bad mid
            "33:300",       // missing field
            "44::200",      // empty id
            "55:500:500:extra",
            "-1:600:600",
        ))
        assertEquals(mapOf(11L to DynamicPostMark("101", 100L)), decoded)
    }

    @Test
    fun `seen post encoding skips unusable marks and clamps negative timestamps`() {
        val encoded = encodeDynamicUplistSeenPosts(mapOf(
            0L to DynamicPostMark("1", 1L),
            11L to DynamicPostMark("", 1L),
            22L to DynamicPostMark("a:b", 1L),
            33L to DynamicPostMark("300", -5L),
        ))
        assertEquals(setOf("33:300:0"), encoded)
    }

    @Test
    fun `persisted seen post suppresses a stale server update flag after restart`() {
        // 模拟重启：dismissed 为空，仅靠持久化的 seenPosts 压住服务端仍返回的 has_update=true。
        val (visible, retained) = reconcileDynamicUplistUpdateMids(
            serverUpdates = mapOf(11L to true, 22L to true),
            dismissedMids = emptySet(),
            seenPosts = mapOf(
                11L to DynamicPostMark("100", 100L),  // 已读到 100，当前最新也是 100 → 不亮
                22L to DynamicPostMark("200", 200L),  // 已读到 200，当前最新是 201 → 重新亮
            ),
            latestPosts = mapOf(
                11L to DynamicPostMark("100", 100L),
                22L to DynamicPostMark("201", 201L),
            ),
        )
        assertEquals(setOf(22L), visible)
        assertTrue(retained.isEmpty())
    }

    @Test
    fun `missing latest post keeps server update when dismissal was already synced`() {
        // 作者不在当前第一页（或冷启动尚未加载非缓存时间线）且没有未同步的本地消红点时，
        // 应保留服务端明确返回的 has_update=true，避免历史已读记录把跨页新红点永久抹掉。
        val (visible, retained) = reconcileDynamicUplistUpdateMids(
            serverUpdates = mapOf(11L to true, 22L to true),
            dismissedMids = emptySet(),
            seenPosts = mapOf(11L to DynamicPostMark("100", 100L)),
            latestPosts = emptyMap(),
        )
        assertEquals(setOf(11L, 22L), visible)
        assertTrue(retained.isEmpty())
    }

    @Test
    fun `missing latest post keeps author suppressed while dismissal is still pending`() {
        // 本地刚消红点且服务端尚未确认清零时，即便第一页不含该作者也不应复活红点。
        val (visible, retained) = reconcileDynamicUplistUpdateMids(
            serverUpdates = mapOf(11L to true, 22L to true),
            dismissedMids = setOf(11L),
            seenPosts = mapOf(11L to DynamicPostMark("100", 100L)),
            latestPosts = emptyMap(),
        )
        assertEquals(setOf(22L), visible)
        assertEquals(setOf(11L), retained)
    }

    @Test
    fun `cache placeholder timeline does not suppress fresh server red dot`() {
        val cachedState = updateDynamicTimelinePage(DynamicUiState(), "all") {
            it.copy(
                items = listOf(buildDynamicItem("100", 11L, 100L)).toImmutableList(),
                isCachePlaceholder = true,
            )
        }
        assertTrue(cachedState.latestDynamicPosts(setOf(11L)).isEmpty())
        val (visible, _) = reconcileDynamicUplistUpdateMids(
            serverUpdates = mapOf(11L to true),
            dismissedMids = emptySet(),
            seenPosts = mapOf(11L to DynamicPostMark("100", 100L)),
            latestPosts = cachedState.latestDynamicPosts(setOf(11L)),
        )
        assertEquals(setOf(11L), visible)
    }

    @Test
    fun `sidebar keeps live rows together while preserving unread priority within each group`() {
        val sortedUsers = sortDynamicFollowedUsers(
            users = listOf(
                buildSidebarUser(4L, name = "liveUpdated", lastActiveTs = 50L, isLive = true),
                buildSidebarUser(1L, name = "liveOnly", lastActiveTs = 300L, isLive = true),
                buildSidebarUser(2L, name = "updatedUp", lastActiveTs = 100L, isLive = false),
                buildSidebarUser(3L, name = "normalUp", lastActiveTs = 200L, isLive = false),
            ),
            pinnedUserIds = emptySet(),
            hiddenUserIds = emptySet(),
            showHidden = true,
            sortUpdateMids = setOf(2L, 4L),
            sortMode = com.android.purebilibili.core.store.home.DynamicUpListSortMode.UPDATES_ONLY_PRIORITY,
        )
        assertEquals(listOf(2L, 4L, 1L, 3L), sortedUsers.map { it.uid })
        val expanded = resolveDynamicSidebarVisibleUsers(sortedUsers, selfUid = 0L, showLiveUsers = true)
        val collapsed = resolveDynamicSidebarVisibleUsers(sortedUsers, selfUid = 0L, showLiveUsers = false)
        assertEquals(listOf(4L, 1L, 2L, 3L), expanded.map { it.uid })
        assertEquals(listOf(2L, 3L), collapsed.map { it.uid })
    }

    @Test
    fun `clearing a dot removes the author from the updates first sort group`() {
        val users = listOf(
            buildSidebarUser(11L, name = "a", lastActiveTs = 10L),
            buildSidebarUser(22L, name = "b", lastActiveTs = 20L),
            buildSidebarUser(33L, name = "c", lastActiveTs = 30L),
        )
        val before = sortDynamicFollowedUsers(
            users = users,
            pinnedUserIds = emptySet(),
            hiddenUserIds = emptySet(),
            showHidden = true,
            sortUpdateMids = setOf(11L),
            sortMode = com.android.purebilibili.core.store.home.DynamicUpListSortMode.UPDATES_FIRST,
        ).map { it.uid }
        assertEquals(listOf(11L, 33L, 22L), before)

        val after = sortDynamicFollowedUsers(
            users = users,
            pinnedUserIds = emptySet(),
            hiddenUserIds = emptySet(),
            showHidden = true,
            sortUpdateMids = emptySet(),
            sortMode = com.android.purebilibili.core.store.home.DynamicUpListSortMode.UPDATES_FIRST,
        ).map { it.uid }
        assertEquals(listOf(33L, 22L, 11L), after)
    }

    @Test
    fun `clearing red dot keeps avatar order unless red dot sink is enabled`() {
        val users = listOf(
            buildSidebarUser(11L, name = "a", lastActiveTs = 10L),
            buildSidebarUser(22L, name = "b", lastActiveTs = 20L),
            buildSidebarUser(33L, name = "c", lastActiveTs = 30L),
        )
        val initialAnchors = setOf(11L, 22L)
        val anchorsKeep = resolveSortAnchorUpdateMidsAfterClear(
            currentAnchors = initialAnchors,
            clearedMid = 11L,
            sinkOnClear = false,
        )
        val orderKeep = sortDynamicFollowedUsers(
            users = users,
            pinnedUserIds = emptySet(),
            hiddenUserIds = emptySet(),
            showHidden = true,
            sortUpdateMids = anchorsKeep,
            sortMode = com.android.purebilibili.core.store.home.DynamicUpListSortMode.UPDATES_FIRST,
        ).map { it.uid }
        assertEquals(listOf(22L, 11L, 33L), orderKeep)

        val anchorsSink = resolveSortAnchorUpdateMidsAfterClear(
            currentAnchors = initialAnchors,
            clearedMid = 11L,
            sinkOnClear = true,
        )
        val orderSink = sortDynamicFollowedUsers(
            users = users,
            pinnedUserIds = emptySet(),
            hiddenUserIds = emptySet(),
            showHidden = true,
            sortUpdateMids = anchorsSink,
            sortMode = com.android.purebilibili.core.store.home.DynamicUpListSortMode.UPDATES_FIRST,
        ).map { it.uid }
        assertEquals(listOf(22L, 33L, 11L), orderSink)
    }

    @Test
    fun `seen post cap keeps the newest authors only`() {
        val seen = (1L..(DYNAMIC_UPLIST_SEEN_POSTS_MAX + 10)).associateWith { mid ->
            DynamicPostMark(mid.toString(), mid * 10L)
        }
        val decoded = decodeDynamicUplistSeenPosts(encodeDynamicUplistSeenPosts(seen))
        assertEquals(DYNAMIC_UPLIST_SEEN_POSTS_MAX, decoded.size)
        assertFalse(1L in decoded)
        assertTrue(DYNAMIC_UPLIST_SEEN_POSTS_MAX + 10L in decoded)
    }
}

private fun buildSidebarUser(
    uid: Long,
    name: String,
    lastActiveTs: Long,
    isLive: Boolean = false,
) = SidebarUser(
    uid = uid,
    name = name,
    face = "",
    isLive = isLive,
    lastActiveTs = lastActiveTs,
)

private fun buildDynamicItem(
    id: String,
    authorMid: Long = 0L,
    pubTs: Long = 0L
) = DynamicItem(
    id_str = id,
    modules = DynamicModules(
        module_author = DynamicAuthorModule(mid = authorMid, pub_ts = pubTs)
    )
)
