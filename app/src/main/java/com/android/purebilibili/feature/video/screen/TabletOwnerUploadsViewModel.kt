package com.android.purebilibili.feature.video.screen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.LoadState
import androidx.paging.PagingConfig
import com.android.purebilibili.core.paging.ForwardPagingSession
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.SpaceVideoItem
import com.android.purebilibili.data.model.response.VideoSortOrder
import com.android.purebilibili.data.repository.UserContentRepository
import com.android.purebilibili.feature.space.SpaceVideoPageChunk
import com.android.purebilibili.feature.space.SpaceVideoPageKey
import com.android.purebilibili.feature.space.spaceVideoPagingSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class TabletOwnerUploadsState(
    val mid: Long = 0L,
    val account: AccountSessionIdentity? = null,
    val videos: List<SpaceVideoItem> = emptyList(),
    val loading: Boolean = true,
    val failed: Boolean = false,
    val hasMore: Boolean = false,
)

internal class TabletOwnerUploadsViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(TabletOwnerUploadsState())
    val state = mutableState.asStateFlow()
    private var session: ForwardPagingSession<SpaceVideoPageKey, SpaceVideoPageChunk>? = null
    private var collection: Job? = null

    fun load(mid: Long, account: AccountSessionIdentity) {
        if (mid <= 0L || account != TokenManager.accountIdentity.value) return
        if (state.value.mid == mid && state.value.account == account && collection?.isActive == true) return
        collection?.cancel()
        mutableState.value = TabletOwnerUploadsState(mid, account)
        // 每个 Paging 元素是一整页投稿。空间首页的预览不参与页码计算。
        val pageSize = 30
        val paging = ForwardPagingSession<SpaceVideoPageKey, SpaceVideoPageChunk>(
            config = PagingConfig(pageSize = 1, initialLoadSize = 1, prefetchDistance = 1, enablePlaceholders = false),
            sourceFactory = {
                spaceVideoPagingSource(null, VideoSortOrder.PUBDATE, pageSize) { page ->
                    if (account != TokenManager.accountIdentity.value) throw CancellationException("Account changed")
                    val data = UserContentRepository.videos(mid, page, pageSize).getOrThrow()
                    SpaceVideoPageChunk(page, data.list.vlist, data.page.count)
                }
            },
            onChanged = { pages, states ->
                if (states != null && account == TokenManager.accountIdentity.value && state.value.mid == mid) {
                    val failed = states.refresh is LoadState.Error || states.append is LoadState.Error
                    mutableState.value = TabletOwnerUploadsState(
                        mid = mid,
                        account = account,
                        videos = pages.flatMap { it.items },
                        loading = !failed && (pages.isEmpty() || states.refresh is LoadState.Loading ||
                            states.append is LoadState.Loading),
                        failed = failed,
                        hasMore = !states.append.endOfPaginationReached,
                    )
                }
            },
        )
        session = paging
        collection = viewModelScope.launch { paging.run() }
    }

    fun loadMoreOrRetry() {
        if (state.value.account == TokenManager.accountIdentity.value) session?.appendOrRetry()
    }
}
