package com.android.purebilibili.feature.dynamic.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.R
import com.android.purebilibili.core.network.purposeAccount
import com.android.purebilibili.core.refresh.WatchLaterRefreshBus
import com.android.purebilibili.core.store.AccountPurpose
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.FeedVerticalStaggeredGrid
import com.android.purebilibili.core.ui.components.AppCard
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.HistoryBusiness
import com.android.purebilibili.data.model.response.HistoryCursor
import com.android.purebilibili.data.model.response.HistoryItem
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.repository.HistoryRepository
import com.android.purebilibili.data.repository.WatchLaterRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class DynamicEmbeddedWatchLaterUiState(
    val items: List<VideoItem> = emptyList(),
    val totalCount: Int? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val loaded: Boolean = false,
    val requiresLogin: Boolean = false,
    val error: String? = null,
)

internal data class DynamicEmbeddedHistoryUiState(
    val items: List<HistoryItem> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val loaded: Boolean = false,
    val requiresLogin: Boolean = false,
    val error: String? = null,
)

internal class DynamicEmbeddedCollectionViewModel : ViewModel() {
    private val _watchLaterState = MutableStateFlow(DynamicEmbeddedWatchLaterUiState())
    val watchLaterState: StateFlow<DynamicEmbeddedWatchLaterUiState> = _watchLaterState.asStateFlow()

    private val _historyState = MutableStateFlow(DynamicEmbeddedHistoryUiState())
    val historyState: StateFlow<DynamicEmbeddedHistoryUiState> = _historyState.asStateFlow()

    private var watchLaterAccountKey: String = ""
    private var watchLaterPage: Int = 0
    private var watchLaterGeneration: Long = 0L

    private var historyAccountKey: String = ""
    private var historyCursor: HistoryCursor? = null
    private var historyGeneration: Long = 0L

    init {
        viewModelScope.launch {
            WatchLaterRefreshBus.changes.collect {
                if (_watchLaterState.value.loaded) {
                    refreshWatchLater(showIndicator = false)
                }
            }
        }
    }

    private fun currentWatchLaterAccountKey(): String =
        TokenManager.accountIdentity.value.toString()

    private fun currentHistoryAccountKey(): String {
        val historyAccount = purposeAccount(AccountPurpose.WATCH_HISTORY)
        return historyAccount?.let { "purpose:${it.mid}:${it.sessData.hashCode()}" }
            ?: "main:${TokenManager.accountIdentity.value}"
    }

    private fun isWatchLaterLoggedIn(): Boolean = !TokenManager.sessDataCache.isNullOrBlank()

    private fun isHistoryLoggedIn(): Boolean {
        val historyAccount = purposeAccount(AccountPurpose.WATCH_HISTORY)
        return !historyAccount?.sessData.isNullOrBlank() || !TokenManager.sessDataCache.isNullOrBlank()
    }

    fun ensureWatchLaterLoaded() {
        val accountKey = currentWatchLaterAccountKey()
        val current = _watchLaterState.value
        if (current.loaded && watchLaterAccountKey == accountKey && !current.requiresLogin) return
        if (current.isLoading && watchLaterAccountKey == accountKey) return
        refreshWatchLater(showIndicator = false)
    }

    fun refreshWatchLater(showIndicator: Boolean = true) {
        val accountKey = currentWatchLaterAccountKey()
        if (watchLaterAccountKey != accountKey) {
            watchLaterAccountKey = accountKey
            watchLaterPage = 0
            _watchLaterState.value = DynamicEmbeddedWatchLaterUiState()
        }
        if (!isWatchLaterLoggedIn()) {
            watchLaterGeneration += 1L
            _watchLaterState.value = DynamicEmbeddedWatchLaterUiState(
                loaded = true,
                hasMore = false,
                requiresLogin = true,
            )
            return
        }
        val gen = ++watchLaterGeneration
        _watchLaterState.update {
            it.copy(
                isLoading = it.items.isEmpty() && !showIndicator,
                isRefreshing = showIndicator,
                isLoadingMore = false,
                requiresLogin = false,
                error = null,
            )
        }
        viewModelScope.launch {
            try {
                val result = WatchLaterRepository.getPage(
                    page = 1,
                    viewed = 0,
                    keyword = "",
                    ascending = false,
                )
                if (gen != watchLaterGeneration || accountKey != currentWatchLaterAccountKey()) return@launch
                result.onSuccess { page ->
                    watchLaterPage = 1
                    _watchLaterState.value = DynamicEmbeddedWatchLaterUiState(
                        items = page.items,
                        totalCount = page.totalCount,
                        hasMore = page.hasMore,
                        loaded = true,
                    )
                }.onFailure { err ->
                    _watchLaterState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            loaded = true,
                            error = err.message ?: "稍后再看加载失败",
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun loadMoreWatchLater() {
        val state = _watchLaterState.value
        if (state.isLoading || state.isRefreshing || state.isLoadingMore || !state.hasMore || state.requiresLogin) {
            return
        }
        val accountKey = watchLaterAccountKey
        val nextPage = (watchLaterPage + 1).coerceAtLeast(2)
        val gen = watchLaterGeneration
        _watchLaterState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            try {
                val result = WatchLaterRepository.getPage(
                    page = nextPage,
                    viewed = 0,
                    keyword = "",
                    ascending = false,
                )
                if (gen != watchLaterGeneration || accountKey != currentWatchLaterAccountKey()) return@launch
                result.onSuccess { page ->
                    watchLaterPage = nextPage
                    _watchLaterState.update { prev ->
                        val existingKeys = prev.items.mapTo(HashSet()) { it.bvid.ifBlank { it.id.toString() } }
                        val appended = page.items.filter { existingKeys.add(it.bvid.ifBlank { it.id.toString() }) }
                        prev.copy(
                            items = prev.items + appended,
                            totalCount = page.totalCount,
                            isLoadingMore = false,
                            hasMore = page.hasMore && appended.isNotEmpty(),
                        )
                    }
                }.onFailure {
                    _watchLaterState.update { it.copy(isLoadingMore = false) }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun removeWatchLaterItem(aid: Long, onResult: (String) -> Unit) {
        if (aid <= 0L) return
        val accountKey = currentWatchLaterAccountKey()
        val gen = watchLaterGeneration
        viewModelScope.launch {
            try {
                val result = WatchLaterRepository.remove(aid)
                if (gen != watchLaterGeneration || accountKey != currentWatchLaterAccountKey()) return@launch
                result.onSuccess {
                    _watchLaterState.update { prev ->
                        val remaining = prev.items.filterNot { it.id == aid }
                        prev.copy(
                            items = remaining,
                            totalCount = prev.totalCount?.let { (it - 1).coerceAtLeast(remaining.size) },
                        )
                    }
                    WatchLaterRefreshBus.notifyChanged()
                    onResult("已移出稍后再看")
                }.onFailure { err ->
                    onResult(err.message ?: "移出失败")
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun ensureHistoryLoaded() {
        val accountKey = currentHistoryAccountKey()
        val current = _historyState.value
        if (current.loaded && historyAccountKey == accountKey && !current.requiresLogin) return
        if (current.isLoading && historyAccountKey == accountKey) return
        refreshHistory(showIndicator = false)
    }

    fun refreshHistory(showIndicator: Boolean = true) {
        val accountKey = currentHistoryAccountKey()
        if (historyAccountKey != accountKey) {
            historyAccountKey = accountKey
            historyCursor = null
            _historyState.value = DynamicEmbeddedHistoryUiState()
        }
        if (!isHistoryLoggedIn()) {
            historyGeneration += 1L
            _historyState.value = DynamicEmbeddedHistoryUiState(
                loaded = true,
                hasMore = false,
                requiresLogin = true,
            )
            return
        }
        val gen = ++historyGeneration
        _historyState.update {
            it.copy(
                isLoading = it.items.isEmpty() && !showIndicator,
                isRefreshing = showIndicator,
                isLoadingMore = false,
                requiresLogin = false,
                error = null,
            )
        }
        viewModelScope.launch {
            try {
                val result = HistoryRepository.getHistoryList(ps = 30, max = 0, viewAt = 0)
                if (gen != historyGeneration || accountKey != currentHistoryAccountKey()) return@launch
                result.onSuccess { page ->
                    historyCursor = page.cursor
                    val items = page.list.map { it.toHistoryItem() }
                    val cursor = page.cursor
                    _historyState.value = DynamicEmbeddedHistoryUiState(
                        items = items,
                        hasMore = items.isNotEmpty() && cursor != null && (cursor.max > 0L || cursor.view_at > 0L),
                        loaded = true,
                    )
                }.onFailure { err ->
                    _historyState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            loaded = true,
                            error = err.message ?: "历史记录加载失败",
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun loadMoreHistory() {
        val state = _historyState.value
        val cursor = historyCursor
        if (
            state.isLoading ||
            state.isRefreshing ||
            state.isLoadingMore ||
            !state.hasMore ||
            state.requiresLogin ||
            cursor == null
        ) return
        val accountKey = historyAccountKey
        val gen = historyGeneration
        _historyState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            try {
                val result = HistoryRepository.getHistoryList(
                    ps = 30,
                    max = cursor.max,
                    viewAt = cursor.view_at,
                    business = cursor.business.takeIf { it.isNotBlank() },
                )
                if (gen != historyGeneration || accountKey != currentHistoryAccountKey()) return@launch
                result.onSuccess { page ->
                    historyCursor = page.cursor
                    val nextItems = page.list.map { it.toHistoryItem() }
                    val nextCursor = page.cursor
                    _historyState.update { prev ->
                        val existing = prev.items.mapTo(HashSet()) { historyItemKey(it) }
                        val appended = nextItems.filter { existing.add(historyItemKey(it)) }
                        prev.copy(
                            items = prev.items + appended,
                            isLoadingMore = false,
                            hasMore = appended.isNotEmpty() && nextCursor != null &&
                                (nextCursor.max > 0L || nextCursor.view_at > 0L),
                        )
                    }
                }.onFailure {
                    _historyState.update { it.copy(isLoadingMore = false) }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }
}

private fun historyItemKey(item: HistoryItem): String =
    "${item.business.value}:${item.videoItem.bvid}:${item.videoItem.id}:${item.epid}:${item.roomId}:${item.videoItem.view_at}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DynamicEmbeddedWatchLaterPane(
    viewModel: DynamicEmbeddedCollectionViewModel,
    isActiveTab: Boolean,
    listState: LazyStaggeredGridState,
    statusBarHeight: Dp,
    topPaddingExtra: Dp,
    bottomPadding: Dp,
    onVideoClick: (String) -> Unit,
    onLoginClick: () -> Unit,
    onOpenFullPage: (() -> Unit)?,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.watchLaterState.collectAsState()
    LaunchedEffect(isActiveTab) {
        if (isActiveTab) {
            viewModel.ensureWatchLaterLoaded()
        }
    }
    val shouldLoadMore by remember(listState, uiState.items.size, uiState.hasMore, uiState.isLoadingMore) {
        derivedStateOf {
            val total = uiState.items.size
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && uiState.hasMore && !uiState.isLoadingMore && lastVisible >= total - 6
        }
    }
    LaunchedEffect(shouldLoadMore, isActiveTab) {
        if (isActiveTab && shouldLoadMore) {
            viewModel.loadMoreWatchLater()
        }
    }
    val pullRefreshState = rememberPullToRefreshState()
    AdaptivePullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = { viewModel.refreshWatchLater(showIndicator = true) },
        state = pullRefreshState,
        indicatorTopInset = statusBarHeight + topPaddingExtra,
        modifier = modifier.fillMaxSize(),
    ) {
        FeedVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(1),
            state = listState,
            contentPadding = PaddingValues(
                start = AppSpacingTokens.Large,
                end = AppSpacingTokens.Large,
                top = statusBarHeight + topPaddingExtra,
                bottom = bottomPadding,
            ),
            verticalItemSpacing = AppSpacingTokens.Small,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(
                key = "dynamic_embedded_watch_later_header",
                contentType = "dynamic_embedded_header",
                span = StaggeredGridItemSpan.FullLine,
            ) {
                DynamicEmbeddedCollectionHeaderRow(
                    title = uiState.totalCount?.let {
                        "${stringResource(R.string.bottom_nav_watch_later)} ($it)"
                    } ?: stringResource(R.string.bottom_nav_watch_later),
                    onOpenFullPage = onOpenFullPage,
                )
            }
            when {
                uiState.isLoading && uiState.items.isEmpty() -> {
                    item(key = "wl_loading", contentType = "loading", span = StaggeredGridItemSpan.FullLine) {
                        DynamicEmbeddedCenteredStatus {
                            AdaptiveLoadingIndicator()
                        }
                    }
                }
                uiState.requiresLogin -> {
                    item(key = "wl_login", contentType = "login", span = StaggeredGridItemSpan.FullLine) {
                        DynamicEmbeddedCenteredStatus {
                            AppText(
                                text = "登录后查看稍后再看",
                                style = MaterialTheme.typography.bodyLarge,
                                color = AppContentColors.secondaryText(),
                            )
                            Spacer(Modifier.height(10.dp))
                            AppTextButton(onClick = onLoginClick) {
                                AppText("去登录", color = AppContentColors.accent())
                            }
                        }
                    }
                }
                uiState.error != null && uiState.items.isEmpty() -> {
                    item(key = "wl_error", contentType = "error", span = StaggeredGridItemSpan.FullLine) {
                        DynamicEmbeddedCenteredStatus {
                            AppText(
                                text = uiState.error ?: "加载失败",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppContentColors.secondaryText(),
                            )
                            Spacer(Modifier.height(8.dp))
                            AppTextButton(onClick = { viewModel.refreshWatchLater(showIndicator = false) }) {
                                AppText("重试", color = AppContentColors.accent())
                            }
                        }
                    }
                }
                uiState.loaded && uiState.items.isEmpty() -> {
                    item(key = "wl_empty", contentType = "empty", span = StaggeredGridItemSpan.FullLine) {
                        DynamicEmbeddedCenteredStatus {
                            AppText(
                                text = "稍后再看列表为空",
                                style = MaterialTheme.typography.bodyLarge,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                }
                else -> {
                    items(
                        count = uiState.items.size,
                        key = { index ->
                            val item = uiState.items[index]
                            "wl:${item.bvid.ifBlank { item.id.toString() }}:$index"
                        },
                        contentType = { "watch_later_card" },
                    ) { index ->
                        val item = uiState.items[index]
                        DynamicEmbeddedMediaRowCard(
                            title = item.title,
                            coverUrl = item.pic,
                            subtitle = item.owner.name,
                            badgeText = item.duration.takeIf { it > 0 }?.let { FormatUtils.formatDuration(it) },
                            metaText = item.stat.view.takeIf { it > 0 }?.let { "${FormatUtils.formatStat(it.toLong())}播放" },
                            onClick = {
                                if (item.bvid.isNotBlank()) onVideoClick(item.bvid)
                            },
                            onRemoveClick = if (item.id > 0L) {
                                { viewModel.removeWatchLaterItem(item.id, onFeedback) }
                            } else null,
                        )
                    }
                    if (uiState.isLoadingMore) {
                        item(key = "wl_loading_more", contentType = "loading_more", span = StaggeredGridItemSpan.FullLine) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AdaptiveLoadingIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DynamicEmbeddedHistoryPane(
    viewModel: DynamicEmbeddedCollectionViewModel,
    isActiveTab: Boolean,
    listState: LazyStaggeredGridState,
    statusBarHeight: Dp,
    topPaddingExtra: Dp,
    bottomPadding: Dp,
    onVideoClick: (String) -> Unit,
    onBangumiClick: (Long, Long) -> Unit,
    onLiveClick: (Long, String, String) -> Unit,
    onArticleClick: ((Long, String) -> Unit)?,
    onLoginClick: () -> Unit,
    onOpenFullPage: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.historyState.collectAsState()
    LaunchedEffect(isActiveTab) {
        if (isActiveTab) {
            viewModel.ensureHistoryLoaded()
        }
    }
    val shouldLoadMore by remember(listState, uiState.items.size, uiState.hasMore, uiState.isLoadingMore) {
        derivedStateOf {
            val total = uiState.items.size
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && uiState.hasMore && !uiState.isLoadingMore && lastVisible >= total - 6
        }
    }
    LaunchedEffect(shouldLoadMore, isActiveTab) {
        if (isActiveTab && shouldLoadMore) {
            viewModel.loadMoreHistory()
        }
    }
    val pullRefreshState = rememberPullToRefreshState()
    AdaptivePullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = { viewModel.refreshHistory(showIndicator = true) },
        state = pullRefreshState,
        indicatorTopInset = statusBarHeight + topPaddingExtra,
        modifier = modifier.fillMaxSize(),
    ) {
        FeedVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(1),
            state = listState,
            contentPadding = PaddingValues(
                start = AppSpacingTokens.Large,
                end = AppSpacingTokens.Large,
                top = statusBarHeight + topPaddingExtra,
                bottom = bottomPadding,
            ),
            verticalItemSpacing = AppSpacingTokens.Small,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(
                key = "dynamic_embedded_history_header",
                contentType = "dynamic_embedded_header",
                span = StaggeredGridItemSpan.FullLine,
            ) {
                DynamicEmbeddedCollectionHeaderRow(
                    title = stringResource(R.string.bottom_nav_history),
                    onOpenFullPage = onOpenFullPage,
                )
            }
            when {
                uiState.isLoading && uiState.items.isEmpty() -> {
                    item(key = "hist_loading", contentType = "loading", span = StaggeredGridItemSpan.FullLine) {
                        DynamicEmbeddedCenteredStatus {
                            AdaptiveLoadingIndicator()
                        }
                    }
                }
                uiState.requiresLogin -> {
                    item(key = "hist_login", contentType = "login", span = StaggeredGridItemSpan.FullLine) {
                        DynamicEmbeddedCenteredStatus {
                            AppText(
                                text = "登录后查看历史记录",
                                style = MaterialTheme.typography.bodyLarge,
                                color = AppContentColors.secondaryText(),
                            )
                            Spacer(Modifier.height(10.dp))
                            AppTextButton(onClick = onLoginClick) {
                                AppText("去登录", color = AppContentColors.accent())
                            }
                        }
                    }
                }
                uiState.error != null && uiState.items.isEmpty() -> {
                    item(key = "hist_error", contentType = "error", span = StaggeredGridItemSpan.FullLine) {
                        DynamicEmbeddedCenteredStatus {
                            AppText(
                                text = uiState.error ?: "加载失败",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppContentColors.secondaryText(),
                            )
                            Spacer(Modifier.height(8.dp))
                            AppTextButton(onClick = { viewModel.refreshHistory(showIndicator = false) }) {
                                AppText("重试", color = AppContentColors.accent())
                            }
                        }
                    }
                }
                uiState.loaded && uiState.items.isEmpty() -> {
                    item(key = "hist_empty", contentType = "empty", span = StaggeredGridItemSpan.FullLine) {
                        DynamicEmbeddedCenteredStatus {
                            AppText(
                                text = "暂无观看历史",
                                style = MaterialTheme.typography.bodyLarge,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                }
                else -> {
                    items(
                        count = uiState.items.size,
                        key = { index -> "${historyItemKey(uiState.items[index])}:$index" },
                        contentType = { "history_card" },
                    ) { index ->
                        val item = uiState.items[index]
                        val video = item.videoItem
                        val progressLabel = when {
                            item.business == HistoryBusiness.LIVE -> "直播"
                            item.business == HistoryBusiness.ARTICLE -> "专栏"
                            item.progress == -1 -> "已看完"
                            item.progress > 0 && video.duration > 0 ->
                                "看到 ${FormatUtils.formatDuration(item.progress)} / ${FormatUtils.formatDuration(video.duration)}"
                            video.duration > 0 -> FormatUtils.formatDuration(video.duration)
                            else -> null
                        }
                        DynamicEmbeddedMediaRowCard(
                            title = video.title,
                            coverUrl = video.pic,
                            subtitle = video.owner.name,
                            badgeText = video.duration.takeIf { it > 0 }?.let { FormatUtils.formatDuration(it) },
                            metaText = progressLabel,
                            onClick = {
                                when (item.business) {
                                    HistoryBusiness.PGC, HistoryBusiness.CHEESE ->
                                        onBangumiClick(item.seasonId, item.epid)
                                    HistoryBusiness.LIVE ->
                                        if (item.roomId > 0L) onLiveClick(item.roomId, video.title, video.owner.name)
                                    HistoryBusiness.ARTICLE ->
                                        if (video.id > 0L) onArticleClick?.invoke(video.id, video.title)
                                    HistoryBusiness.ARCHIVE, HistoryBusiness.UNKNOWN ->
                                        if (video.bvid.isNotBlank()) onVideoClick(video.bvid)
                                }
                            },
                            onRemoveClick = null,
                        )
                    }
                    if (uiState.isLoadingMore) {
                        item(key = "hist_loading_more", contentType = "loading_more", span = StaggeredGridItemSpan.FullLine) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AdaptiveLoadingIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DynamicEmbeddedCollectionHeaderRow(
    title: String,
    onOpenFullPage: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        AppText(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = AppContentColors.secondaryText(),
        )
        if (onOpenFullPage != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(AppSurfaceTokens.cardContainer().copy(alpha = 0.72f))
                    .appActionClickable(onClick = onOpenFullPage)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AppText(
                    text = "完整管理",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.accent(),
                )
                AppIcon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun DynamicEmbeddedCenteredStatus(
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 56.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        content()
    }
}

@Composable
private fun DynamicEmbeddedMediaRowCard(
    title: String,
    coverUrl: String,
    subtitle: String,
    badgeText: String?,
    metaText: String?,
    onClick: () -> Unit,
    onRemoveClick: (() -> Unit)?,
) {
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .appActionClickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(128.dp)
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppSurfaceTokens.cardContainer()),
            ) {
                PageAwareAsyncImage(
                    model = coverUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (!badgeText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        AppText(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AppText(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    AppText(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!metaText.isNullOrBlank()) {
                    AppText(
                        text = metaText,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText().copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (onRemoveClick != null) {
                AppIconButton(
                    onClick = onRemoveClick,
                    modifier = Modifier.size(44.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "移出稍后再看",
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
