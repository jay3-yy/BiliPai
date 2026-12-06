package com.android.purebilibili.feature.search

import com.android.purebilibili.data.model.response.SearchSuggestTag
import com.android.purebilibili.feature.search.SearchSuggestionKind
import com.android.purebilibili.feature.search.SearchSuggestionUiModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BottomBarSearchPanelViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `query is debounced trimmed mapped and limited to eight suggestions`() = runTest(dispatcher) {
        val requested = mutableListOf<String>()
        val viewModel = BottomBarSearchPanelViewModel(loadSuggest = { keyword ->
            requested += keyword
            Result.success((1..12).map { index -> SearchSuggestTag(term = "tag$index") })
        })

        viewModel.updateQuery("  bili  ")
        assertEquals(emptyList(), viewModel.suggestions.value)
        advanceTimeBy(BOTTOM_BAR_SUGGEST_DEBOUNCE_MS - 1)
        assertEquals(emptyList(), viewModel.suggestions.value)
        advanceTimeBy(1)
        dispatcher.scheduler.runCurrent()

        assertEquals(listOf("bili"), requested)
        val result = viewModel.suggestions.value
        assertEquals(BOTTOM_BAR_SUGGEST_LIMIT, result.size)
        assertEquals("tag1", result.first().keyword)
        assertEquals("tag8", result.last().keyword)
    }

    @Test
    fun `new input clears stale suggestions immediately`() = runTest(dispatcher) {
        val viewModel = BottomBarSearchPanelViewModel(loadSuggest = { keyword ->
            Result.success(listOf(SearchSuggestTag(term = keyword)))
        })
        viewModel.updateQuery("first")
        advanceTimeBy(BOTTOM_BAR_SUGGEST_DEBOUNCE_MS)
        dispatcher.scheduler.runCurrent()
        assertEquals("first", viewModel.suggestions.value.single().keyword)

        viewModel.updateQuery("second")
        assertEquals(emptyList(), viewModel.suggestions.value)
        advanceTimeBy(BOTTOM_BAR_SUGGEST_DEBOUNCE_MS)
        dispatcher.scheduler.runCurrent()
        assertEquals("second", viewModel.suggestions.value.single().keyword)
    }

    @Test
    fun `late result from superseded query is discarded`() = runTest(dispatcher) {
        val firstStarted = CompletableDeferred<Unit>()
        val firstRelease = CompletableDeferred<Unit>()
        val viewModel = BottomBarSearchPanelViewModel(loadSuggest = { keyword ->
            if (keyword == "old") {
                firstStarted.complete(Unit)
                firstRelease.await()
            }
            Result.success(listOf(SearchSuggestTag(term = keyword)))
        })

        viewModel.updateQuery("old")
        advanceTimeBy(BOTTOM_BAR_SUGGEST_DEBOUNCE_MS)
        dispatcher.scheduler.runCurrent()
        firstStarted.await()

        viewModel.updateQuery("new")
        advanceTimeBy(BOTTOM_BAR_SUGGEST_DEBOUNCE_MS)
        dispatcher.scheduler.runCurrent()
        assertEquals("new", viewModel.suggestions.value.single().keyword)

        firstRelease.complete(Unit)
        dispatcher.scheduler.runCurrent()
        assertEquals("new", viewModel.suggestions.value.single().keyword)
    }

    @Test
    fun `empty query and clear remove suggestions and cancel pending work`() = runTest(dispatcher) {
        var loaded = false
        val viewModel = BottomBarSearchPanelViewModel(loadSuggest = { keyword ->
            loaded = true
            Result.success(listOf(SearchSuggestTag(term = keyword)))
        })

        viewModel.updateQuery("term")
        viewModel.clear()
        advanceTimeBy(BOTTOM_BAR_SUGGEST_DEBOUNCE_MS)
        dispatcher.scheduler.runCurrent()
        assertTrue(!loaded)
        assertEquals(emptyList(), viewModel.suggestions.value)

        viewModel.updateQuery("   ")
        assertEquals(emptyList(), viewModel.suggestions.value)
    }

    @Test
    fun `injected suggestion loader replaces global suggest source`() = runTest(dispatcher) {
        val requested = mutableListOf<String>()
        val viewModel = BottomBarSearchPanelViewModel(
            suggestionLoader = { keyword ->
                requested += keyword
                listOf(
                    SearchSuggestionUiModel(
                        keyword = "UP:$keyword",
                        uid = 7L,
                        kind = SearchSuggestionKind.FOLLOWED_UP,
                    )
                )
            },
        )

        viewModel.updateQuery("  xm  ")
        advanceTimeBy(BOTTOM_BAR_SUGGEST_DEBOUNCE_MS)
        dispatcher.scheduler.runCurrent()

        assertEquals(listOf("xm"), requested)
        val result = viewModel.suggestions.value.single()
        assertEquals("UP:xm", result.keyword)
        assertEquals(7L, result.uid)
        assertEquals(SearchSuggestionKind.FOLLOWED_UP, result.kind)
    }

    @Test
    fun `mapping keeps rich text and drops blank keywords`() = runTest(dispatcher) {
        val mapped = listOf(
            SearchSuggestTag(term = "", value = "", name = ""),
            SearchSuggestTag(term = "", value = "tag"),
            SearchSuggestTag(term = "hello", name = "<em>hello</em> world"),
        ).toBottomBarSuggestions()

        assertEquals(2, mapped.size)
        assertEquals("tag", mapped.first().keyword)
        assertEquals("hello", mapped.last().keyword)
        assertTrue(mapped.last().richText.contains("hello"))
    }
}
