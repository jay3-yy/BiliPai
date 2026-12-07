package com.android.purebilibili.feature.search

import androidx.paging.CombinedLoadStates
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.android.purebilibili.data.repository.SearchRepository.SearchPageInfo
import kotlinx.coroutines.CancellationException

/** 分页键同时携带页码与 gRPC 游标，兼容 Web page 与 App cursor 双栈。 */
internal data class SearchPageKey(
    val page: Int,
    val cursor: String? = null,
)

/** A chunk is one server page, preserving mixed-result sections and server count metadata. */
internal data class SearchPageChunk(val page: SearchResultPageUiState, val info: SearchPageInfo)

internal class SearchPageSource(
    private val loadPage: suspend (SearchPageKey) -> SearchPageChunk,
) : PagingSource<SearchPageKey, SearchPageChunk>() {
    override fun getRefreshKey(state: PagingState<SearchPageKey, SearchPageChunk>): SearchPageKey? = null
    override suspend fun load(params: LoadParams<SearchPageKey>): LoadResult<SearchPageKey, SearchPageChunk> = try {
        val key = params.key ?: SearchPageKey(1, null)
        val chunk = loadPage(key)
        val canAdvance = chunk.info.hasMore &&
            (!chunk.info.fromGrpc || !chunk.info.nextCursor.isNullOrBlank())
        LoadResult.Page(
            data = listOf(chunk),
            prevKey = null,
            nextKey = if (canAdvance) SearchPageKey(key.page + 1, chunk.info.nextCursor) else null,
        )
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        LoadResult.Error(failure)
    }
}

/** 保留搜索分区与服务端计数，使用共用的 Paging 收集入口。 */
internal class SearchPagingSession(
    private val loadPage: suspend (SearchPageKey) -> SearchPageChunk,
    onChanged: (List<SearchPageChunk>, CombinedLoadStates?) -> Unit,
) {
    private val session = com.android.purebilibili.core.paging.ForwardPagingSession(
        config = PagingConfig(pageSize = 1, initialLoadSize = 1, prefetchDistance = 1, enablePlaceholders = false),
        sourceFactory = { SearchPageSource(loadPage) },
        onChanged = onChanged,
    )

    suspend fun run() = session.run()
    fun loadMore() = session.appendOrRetry()
}
