package com.android.purebilibili.feature.search

import androidx.paging.PagingSource
import com.android.purebilibili.data.repository.SearchRepository.SearchPageInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.Assert.*

class SearchPageSourceTest {
    private fun params(key: SearchPageKey?) = PagingSource.LoadParams.Refresh(key, 1, false)

    @Test fun serverMetadataControlsNextKeyEvenWhenFiltersRemoveAllVisibleItems() = runTest {
        val requested = mutableListOf<Int>()
        val source = SearchPageSource { key ->
            requested += key.page
            SearchPageChunk(SearchResultPageUiState(), SearchPageInfo(key.page, 2, 30, key.page < 2))
        }
        val first = source.load(params(null)) as PagingSource.LoadResult.Page<SearchPageKey, SearchPageChunk>
        assertEquals(SearchPageKey(2, null), first.nextKey)
        assertNull(first.prevKey)
        val last = source.load(params(SearchPageKey(2, null))) as PagingSource.LoadResult.Page<SearchPageKey, SearchPageChunk>
        assertNull(last.nextKey)
        assertEquals(listOf(1, 2), requested)
    }

    @Test fun grpcCursorAdvancesAndStopsWhenCursorIsBlank() = runTest {
        val cursors = mutableListOf<String?>()
        val source = SearchPageSource { key ->
            cursors += key.cursor
            when (key.page) {
                1 -> SearchPageChunk(
                    SearchResultPageUiState(),
                    SearchPageInfo(1, 2, 20, hasMore = true, nextCursor = "cursor_2", fromGrpc = true),
                )
                else -> SearchPageChunk(
                    SearchResultPageUiState(),
                    SearchPageInfo(2, 2, 20, hasMore = true, nextCursor = null, fromGrpc = true),
                )
            }
        }
        val first = source.load(params(null)) as PagingSource.LoadResult.Page<SearchPageKey, SearchPageChunk>
        assertEquals(SearchPageKey(2, "cursor_2"), first.nextKey)
        val second = source.load(params(first.nextKey)) as PagingSource.LoadResult.Page<SearchPageKey, SearchPageChunk>
        assertNull(second.nextKey)
        assertEquals(listOf(null, "cursor_2"), cursors)
    }

    @Test fun loadFailureCanRetryTheSameServerPage() = runTest {
        var attempt = 0
        val source = SearchPageSource { key ->
            if (attempt++ == 0) throw IllegalStateException("暂时失败")
            SearchPageChunk(SearchResultPageUiState(), SearchPageInfo(key.page, 3, 30, true))
        }
        assertTrue(source.load(params(SearchPageKey(2, null))) is PagingSource.LoadResult.Error)
        val retried = source.load(params(SearchPageKey(2, null))) as PagingSource.LoadResult.Page<SearchPageKey, SearchPageChunk>
        assertEquals(2, retried.data.single().info.currentPage)
    }

    @Test fun cancellationIsNotConvertedToARetryableError() = runTest {
        val source = SearchPageSource { throw CancellationException("搜索已替换") }
        try {
            source.load(params(null))
            fail("Cancellation must propagate")
        } catch (_: CancellationException) { }
    }
}
