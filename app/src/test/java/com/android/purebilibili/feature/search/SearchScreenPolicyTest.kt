package com.android.purebilibili.feature.search

import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.android.purebilibili.data.model.response.SearchType
import com.android.purebilibili.data.repository.SearchUpOrder
import com.android.purebilibili.data.repository.SearchUserType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchScreenPolicyTest {


    @Test
    fun backToTopButton_onlyShowsAfterResultListScrollsPastThreshold() {
        assertFalse(
            shouldShowSearchBackToTop(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 180
            )
        )
        assertTrue(
            shouldShowSearchBackToTop(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 320
            )
        )
        assertTrue(
            shouldShowSearchBackToTop(
                firstVisibleItemIndex = 1,
                firstVisibleItemScrollOffset = 0
            )
        )
    }

    @Test
    fun submitKeyword_prefersTypedQuery_thenFallsBackToSuggestedKeyword() {
        assertEquals(
            "黑神话悟空",
            resolveSearchSubmitKeyword(
                query = "  黑神话悟空 ",
                suggestedKeyword = "睡羊妹妹m"
            )
        )
        assertEquals(
            "睡羊妹妹m",
            resolveSearchSubmitKeyword(
                query = " ",
                suggestedKeyword = " 睡羊妹妹m "
            )
        )
        assertEquals(
            "",
            resolveSearchSubmitKeyword(
                query = "",
                suggestedKeyword = " "
            )
        )
    }


    @Test
    fun `searchUpUserTypeFilterLabel avoids repeating tab name`() {
        assertEquals("用户类型", resolveSearchUpUserTypeFilterLabel(SearchUserType.ALL))
        assertEquals("仅UP主", resolveSearchUpUserTypeFilterLabel(SearchUserType.UP))
    }


    @Test
    fun searchFilterTabs_preserveExplicitUserOrder() {
        val reordered = resolveSearchFilterTabs(
            listOf(SearchType.UP.value, SearchType.ALL.value, SearchType.LIVE.value)
        )

        assertEquals(listOf(SearchType.UP, SearchType.ALL, SearchType.LIVE), reordered.take(3))
        assertEquals(reordered.size, reordered.distinct().size)
    }

    @Test
    fun searchFilterTabs_migrateSavedTabsWithoutLosingUserSearch() {
        val reordered = resolveSearchFilterTabs(
            listOf("unknown", SearchType.UP.value, SearchType.UP.value, SearchType.VIDEO.value)
        )

        assertEquals(SearchType.ALL, reordered.first())
        assertEquals(1, reordered.count { it == SearchType.UP })
        assertEquals(SearchType.UP, reordered[1])
        assertFalse(SearchType.VIDEO in reordered)
    }

    @Test
    fun searchFilterControls_matchCurrentSearchType() {
        assertEquals(
            listOf(
                SearchFilterControl.VIDEO_ORDER,
                SearchFilterControl.VIDEO_DURATION,
                SearchFilterControl.VIDEO_TID
            ),
            resolveSearchFilterControls(
                currentType = SearchType.VIDEO,
                currentUpOrder = SearchUpOrder.DEFAULT
            )
        )
        assertEquals(
            listOf(
                SearchFilterControl.UP_ORDER,
                SearchFilterControl.UP_ORDER_SORT,
                SearchFilterControl.UP_USER_TYPE
            ),
            resolveSearchFilterControls(
                currentType = SearchType.UP,
                currentUpOrder = SearchUpOrder.FANS
            )
        )
        assertEquals(
            listOf(SearchFilterControl.LIVE_ORDER),
            resolveSearchFilterControls(
                currentType = SearchType.LIVE,
                currentUpOrder = SearchUpOrder.DEFAULT
            )
        )
        assertEquals(
            listOf(
                SearchFilterControl.PHOTO_ORDER,
                SearchFilterControl.PHOTO_CATEGORY
            ),
            resolveSearchFilterControls(
                currentType = SearchType.PHOTO,
                currentUpOrder = SearchUpOrder.DEFAULT
            )
        )
        assertEquals(
            listOf(
                SearchFilterControl.ARTICLE_ORDER,
                SearchFilterControl.ARTICLE_CATEGORY
            ),
            resolveSearchFilterControls(
                currentType = SearchType.ARTICLE,
                currentUpOrder = SearchUpOrder.DEFAULT
            )
        )
    }



    @Test
    fun searchResultGridTypes_includeAllVideoAndArticleOnly() {
        assertTrue(SearchType.ALL.usesSearchResultGrid())
        assertTrue(SearchType.VIDEO.usesSearchResultGrid())
        assertTrue(SearchType.ARTICLE.usesSearchResultGrid())
        assertFalse(SearchType.UP.usesSearchResultGrid())
        assertFalse(SearchType.BANGUMI.usesSearchResultGrid())
        assertFalse(SearchType.MEDIA_FT.usesSearchResultGrid())
        assertFalse(SearchType.LIVE.usesSearchResultGrid())
        assertFalse(SearchType.LIVE_USER.usesSearchResultGrid())
        assertFalse(SearchType.TOPIC.usesSearchResultGrid())
        assertFalse(SearchType.PHOTO.usesSearchResultGrid())
    }

    @Test
    fun searchArticleCardLayout_usesVerticalCardOnlyForMultiColumnGrid() {
        assertFalse(shouldUseVerticalSearchArticleCard(1))
        assertTrue(shouldUseVerticalSearchArticleCard(2))
        assertTrue(shouldUseVerticalSearchArticleCard(3))
    }

    @Test
    fun searchResultLazyItemKey_prefersStableBusinessKeys() {
        assertEquals(
            "video:0:text:BV1xx411c7mD",
            resolveSearchResultLazyItemKey(
                searchType = SearchType.VIDEO,
                index = 0,
                textKey = " BV1xx411c7mD ",
                numericKey = 123L
            )
        )
        assertEquals(
            "video:0:id:123",
            resolveSearchResultLazyItemKey(
                searchType = SearchType.VIDEO,
                index = 0,
                textKey = "",
                numericKey = 123L
            )
        )
        assertEquals(
            "media_bangumi:0:secondary:456",
            resolveSearchResultLazyItemKey(
                searchType = SearchType.BANGUMI,
                index = 0,
                numericKey = 0L,
                secondaryNumericKey = 456L
            )
        )
    }

    @Test
    fun searchResultLazyItemKey_usesIndexedFallbackForMissingIds() {
        val first = resolveSearchResultLazyItemKey(
            searchType = SearchType.VIDEO,
            index = 0,
            textKey = "",
            numericKey = 0L
        )
        val second = resolveSearchResultLazyItemKey(
            searchType = SearchType.VIDEO,
            index = 1,
            textKey = "",
            numericKey = 0L
        )

        assertEquals("video:local:0", first)
        assertEquals("video:local:1", second)
        assertTrue(first != second)
    }

    @Test
    fun searchResultLazyItemKey_disambiguatesDuplicateBusinessKeys() {
        val first = resolveSearchResultLazyItemKey(
            searchType = SearchType.VIDEO,
            index = 0,
            textKey = "BV_DUPLICATE"
        )
        val second = resolveSearchResultLazyItemKey(
            searchType = SearchType.VIDEO,
            index = 1,
            textKey = "BV_DUPLICATE"
        )

        assertEquals("video:0:text:BV_DUPLICATE", first)
        assertEquals("video:1:text:BV_DUPLICATE", second)
        assertTrue(first != second)
    }

    @Test
    fun searchResultLazyItemKey_preventsBlankAndDuplicateVideoGridKeys() {
        val keys = listOf(
            resolveSearchResultLazyItemKey(SearchType.VIDEO, index = 0, textKey = "", numericKey = 0L),
            resolveSearchResultLazyItemKey(SearchType.VIDEO, index = 1, textKey = "", numericKey = 0L),
            resolveSearchResultLazyItemKey(SearchType.VIDEO, index = 2, textKey = "BV_DUPLICATE", numericKey = 100L),
            resolveSearchResultLazyItemKey(SearchType.VIDEO, index = 3, textKey = "BV_DUPLICATE", numericKey = 100L)
        )

        assertEquals(keys.size, keys.toSet().size)
        assertTrue(keys.none { it.isBlank() })
    }

    @Test
    fun searchHighlightedTextSegments_preserveEmphasisAndDecodeEntities() {
        assertEquals(
            listOf(
                SearchHighlightedTextSegment("这是", highlighted = false),
                SearchHighlightedTextSegment("关键词", highlighted = true),
                SearchHighlightedTextSegment("&结尾", highlighted = false)
            ),
            resolveSearchHighlightedTextSegments("这是<em class=\"keyword\">关键词</em>&amp;结尾")
        )
    }

    @Test
    fun searchTypeTabs_useCompactDensityOnNarrowScreens() {
        val compact = resolveSearchTypeTabLayoutSpec(widthDp = 360)
        val regular = resolveSearchTypeTabLayoutSpec(widthDp = 412)

        assertEquals(6, compact.horizontalSpacingDp)
        assertEquals(10, compact.horizontalPaddingDp)
        assertEquals(13, compact.fontSizeSp)
        assertEquals(36, compact.minHeightDp)

        assertEquals(8, regular.horizontalSpacingDp)
        assertEquals(16, regular.horizontalPaddingDp)
        assertEquals(14, regular.fontSizeSp)
        assertEquals(40, regular.minHeightDp)
    }

    @Test
    fun searchResultPager_mapsPageAndTypeUsingVisibleTabs() {
        assertEquals(
            SearchType.MEDIA_FT,
            resolveSearchTypeForPagerPage(2)
        )
        assertEquals(
            3,
            resolveSearchPagerPageForType(SearchType.LIVE)
        )
        assertEquals(
            0,
            resolveSearchPagerPageForType(SearchType.PHOTO)
        )
    }

    @Test
    fun searchResultPageState_usesCurrentMirrorForActiveType() {
        val state = SearchUiState(
            query = "动画",
            showResults = true,
            searchType = SearchType.LIVE,
            isSearching = false,
            currentPage = 2,
            totalPages = 5,
            hasMoreResults = true
        )

        assertEquals(
            2,
            resolveSearchResultPageState(state, SearchType.LIVE).currentPage
        )
        assertTrue(resolveSearchResultPageState(state, SearchType.LIVE).hasMoreResults)
    }

    @Test
    fun searchResultPageState_restoresCachedInactiveType() {
        val cached = SearchResultPageUiState(
            query = "动画",
            currentPage = 1,
            totalPages = 3,
            hasMoreResults = true
        )
        val state = SearchUiState(
            query = "动画",
            showResults = true,
            searchType = SearchType.VIDEO,
            resultPages = mapOf(SearchType.UP to cached)
        )

        assertEquals(
            cached,
            resolveSearchResultPageState(state, SearchType.UP)
        )
    }




    @Test
    fun searchEntryMotion_onlyRunsForBottomBarSourceAndRespectsReducedBudget() {
        assertEquals(
            null,
            resolveSearchEntryMotionSpec(
                source = SearchEntryMotionSource.NONE,
                reducedMotionBudget = false
            )
        )

        val bottomBarSpec = requireNotNull(
            resolveSearchEntryMotionSpec(
                source = SearchEntryMotionSource.BOTTOM_BAR,
                reducedMotionBudget = false
            )
        )
        assertEquals(320, bottomBarSpec.durationMillis)
        assertEquals(0.58f, bottomBarSpec.initialAlpha)
        assertEquals(0.88f, bottomBarSpec.initialScale)
        assertEquals(360f, bottomBarSpec.initialTranslationYDp)
        assertEquals(0.5f, bottomBarSpec.transformOriginPivotX)
        assertEquals(1f, bottomBarSpec.transformOriginPivotY)

        val reducedSpec = requireNotNull(
            resolveSearchEntryMotionSpec(
                source = SearchEntryMotionSource.BOTTOM_BAR,
                reducedMotionBudget = true
            )
        )
        assertEquals(0, reducedSpec.durationMillis)
        assertEquals(1f, reducedSpec.initialAlpha)
        assertEquals(1f, reducedSpec.initialScale)
        assertEquals(0f, reducedSpec.initialTranslationYDp)
    }

    @Test
    fun searchExitMotion_returnsControlTowardBottomSearchSlot() {
        val entry = resolveSearchEntryMotionSpec(
            source = SearchEntryMotionSource.BOTTOM_BAR,
            reducedMotionBudget = false,
        )

        val exit = requireNotNull(
            resolveSearchExitMotionSpec(
                entrySpec = entry,
                screenHeightDp = 900,
            )
        )

        assertEquals(300, exit.durationMillis)
        assertEquals(764f, exit.initialTranslationYDp)
        assertEquals(0.74f, exit.initialScale)
        assertEquals(0.88f, exit.transformOriginPivotX)
    }

    @Test
    fun searchExpandedHeaderHeight_staysConstantAcrossCollapseInPinnedAndUnpinnedModes() {
        // Unpinned mode (MD3 / Liquid Glass): outer layout already measures full expanded height.
        assertEquals(
            220,
            resolveSearchExpandedHeaderHeightPx(
                measuredTopBarHeightPx = 220,
                collapsibleHeightPx = 180,
                headerOffsetPx = -90f,
                pinSearchInput = false,
                collapseEnabled = true,
            )
        )

        // Pinned mode (Miuix without Liquid Glass): measuredTopBarHeightPx shrinks as lower chrome folds,
        // so adding back the folded delta keeps the list's top inset constant throughout scroll.
        assertEquals(
            220,
            resolveSearchExpandedHeaderHeightPx(
                measuredTopBarHeightPx = 220,
                collapsibleHeightPx = 120,
                headerOffsetPx = 0f,
                pinSearchInput = true,
                collapseEnabled = true,
            )
        )
        assertEquals(
            220,
            resolveSearchExpandedHeaderHeightPx(
                measuredTopBarHeightPx = 170,
                collapsibleHeightPx = 120,
                headerOffsetPx = -50f,
                pinSearchInput = true,
                collapseEnabled = true,
            )
        )
        assertEquals(
            220,
            resolveSearchExpandedHeaderHeightPx(
                measuredTopBarHeightPx = 100,
                collapsibleHeightPx = 120,
                headerOffsetPx = -120f,
                pinSearchInput = true,
                collapseEnabled = true,
            )
        )

        // Collapse disabled: always returns measured height directly.
        assertEquals(
            220,
            resolveSearchExpandedHeaderHeightPx(
                measuredTopBarHeightPx = 220,
                collapsibleHeightPx = 120,
                headerOffsetPx = -60f,
                pinSearchInput = true,
                collapseEnabled = false,
            )
        )
    }

    @Test
    fun searchHeaderPreScroll_ignoresMidListFlingButAllowsUserInputAndTopReveal() {
        assertTrue(shouldApplySearchHeaderPreScroll(NestedScrollSource.UserInput, isAtTop = false))
        assertTrue(shouldApplySearchHeaderPreScroll(NestedScrollSource.UserInput, isAtTop = true))
        assertFalse(shouldApplySearchHeaderPreScroll(NestedScrollSource.SideEffect, isAtTop = false))
        assertTrue(shouldApplySearchHeaderPreScroll(NestedScrollSource.SideEffect, isAtTop = true))
    }

    @Test
    fun bottomBarSearchReselect_returnsToLandingAndFocusesFromResults() {
        assertEquals(
            SearchReselectAction.RETURN_TO_LANDING_AND_FOCUS,
            resolveSearchReselectAction(
                backEnabled = true,
                searchWindowInteractive = true,
                showResults = true,
                searchFieldFocused = false,
                searchImeVisible = false,
            )
        )
        assertEquals(
            SearchReselectAction.FOCUS_LANDING_INPUT,
            resolveSearchReselectAction(
                backEnabled = true,
                searchWindowInteractive = true,
                showResults = false,
                searchFieldFocused = false,
                searchImeVisible = false,
            )
        )
        assertEquals(
            SearchReselectAction.FOCUS_LANDING_INPUT,
            resolveSearchReselectAction(
                backEnabled = true,
                searchWindowInteractive = true,
                showResults = false,
                searchFieldFocused = true,
                searchImeVisible = false,
            )
        )
        assertEquals(
            SearchReselectAction.IGNORE,
            resolveSearchReselectAction(
                backEnabled = true,
                searchWindowInteractive = true,
                showResults = false,
                searchFieldFocused = true,
                searchImeVisible = true,
            )
        )
        assertEquals(
            SearchReselectAction.IGNORE,
            resolveSearchReselectAction(
                backEnabled = false,
                searchWindowInteractive = true,
                showResults = true,
                searchFieldFocused = false,
                searchImeVisible = false,
            )
        )
        assertEquals(
            SearchReselectAction.IGNORE,
            resolveSearchReselectAction(
                backEnabled = true,
                searchWindowInteractive = false,
                showResults = true,
                searchFieldFocused = false,
                searchImeVisible = false,
            )
        )
    }

}
