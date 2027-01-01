// 文件路径: feature/watchlater/WatchLaterScreen.kt
package com.android.purebilibili.feature.watchlater

import com.android.purebilibili.feature.home.alignedVideoRows
import com.android.purebilibili.app.StatusBarScrollToTopHandler

import com.android.purebilibili.core.util.animateScrollToTop

import com.android.purebilibili.core.ui.transition.videoCardSourceAnchor
import com.android.purebilibili.core.util.responsiveContentWidth

import com.android.purebilibili.navigation.tabSelectedPage
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.feature.home.effectiveGridColumnCountForWindow
import com.android.purebilibili.feature.home.effectiveGridColumnCountCompact
import com.android.purebilibili.feature.home.gridColumnPinchEnabled
import com.android.purebilibili.core.ui.components.VideoStatusBadges
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.rememberPlatformIcon

import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.components.AppLiquidGlassBackToTopButton
import com.android.purebilibili.feature.common.ListLoadError
import com.android.purebilibili.core.ui.rememberBackToTopButtonEnabled
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.store.WatchLaterDestination
import com.android.purebilibili.feature.list.TargetFavoriteFolderPickerDialog
import com.android.purebilibili.feature.list.WatchLaterDestinationDialog
import com.android.purebilibili.feature.list.resolveCommonListWideHeaderSearchMaxWidth
import com.android.purebilibili.feature.list.resolveFavoriteFolderMediaId
import com.android.purebilibili.feature.list.shouldShowCommonListBackToTop
import com.android.purebilibili.feature.list.shouldUseWideInlineListHeader
import com.android.purebilibili.feature.personal.rememberPersonalCardVideoTransition
import com.android.purebilibili.core.ui.components.AppFloatingToolbar
import android.os.Build
import com.android.purebilibili.core.ui.components.videoListItemModifier
import com.android.purebilibili.feature.home.GridPinchColumnHudPill
import com.android.purebilibili.feature.home.rememberFeedGridColumnPreference
import com.android.purebilibili.feature.home.homeFeedPinchZoom
import com.android.purebilibili.feature.home.resolveHomeFeedPinchColumnBounds
import com.android.purebilibili.core.util.LocalWindowSizeClass
import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSingleChoiceRow
import com.android.purebilibili.core.ui.components.AppLinearProgressIndicator
import com.android.purebilibili.core.ui.components.AppText

import com.android.purebilibili.feature.home.components.cards.VideoCardCoverDurationText
import com.android.purebilibili.feature.home.components.cards.PersonalVideoCardCoverMetadata

import android.app.Application
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.pager.HorizontalPager
import com.android.purebilibili.core.ui.common.rememberContentTabPager
import com.android.purebilibili.core.ui.common.contentTabPagerGestures
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import com.android.purebilibili.core.ui.components.AppLazyVerticalStaggeredGrid
import com.android.purebilibili.core.ui.rememberCompatibleStaggeredGridState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import com.android.purebilibili.core.store.CardRemovalDissolveMode
import com.android.purebilibili.core.ui.animation.animationPreset
import com.android.purebilibili.core.ui.animation.MaybeDissolvableVideoCard
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import dev.chrisbanes.haze.HazeState
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.blur.recoverableBlurEnabled
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.ui.LocalUpBadgeVisibility
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.UpBadgeName
import com.android.purebilibili.core.ui.feedContentTypography
import com.android.purebilibili.feature.home.components.cards.resolveVideoCardCoverOverlayTextShadow
import com.android.purebilibili.feature.list.resolvePersonalCardPlaybackStatPlacement
import com.android.purebilibili.feature.list.PersonalCardPlaybackStatPlacement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import coil3.request.ImageRequest
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.coroutines.AccountScopedRequests
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import kotlinx.coroutines.CancellationException
import com.android.purebilibili.core.refresh.WatchLaterRefreshBus
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.rememberAppTopChromePolicy
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.LocalSharedTransitionScope
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.videoCardTitleMaxLines
import com.android.purebilibili.core.ui.videoCardTitleOverflow
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.globalWallpaperAwareChromeColor
import com.android.purebilibili.core.ui.globalWallpaperAwareBackground
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.core.ui.components.AppWindowActionMenu
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.components.AppLiquidAwareSearchField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppWatchLaterIcon
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.VideoCardSourceChromeSnapshot
import com.android.purebilibili.core.ui.transition.VideoCardSourceCoverPresentation
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.ui.transition.rememberNativeVideoCardSnapshotController
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.shouldUseVideoCardShellSharedBounds
import com.android.purebilibili.core.ui.transition.withMeasuredCoverDecodeSize
import com.android.purebilibili.feature.home.components.cards.videoCardShellReturnChromeAlpha
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.repository.FavoriteRepository
import com.android.purebilibili.data.repository.WatchLaterRepository
import com.android.purebilibili.feature.list.resolveCommonListRenderKeys
import com.android.purebilibili.feature.list.resolveHistoryFilterTabChromeSpec
import com.android.purebilibili.feature.download.BatchDownloadReportDialog
import com.android.purebilibili.feature.download.FeedBatchDownloadModalHost
import com.android.purebilibili.feature.download.FeedBatchDownloadReport
import com.android.purebilibili.feature.download.FeedDownloadVideo
import com.android.purebilibili.feature.download.summarizeBatchDownloadQueueResult
import com.android.purebilibili.feature.download.supportsBatchVideoDownload
import com.android.purebilibili.feature.personal.PersonalCardCoverBottomScrim
import com.android.purebilibili.feature.personal.PersonalMediaCardFrame
import com.android.purebilibili.feature.personal.PersonalMediaCardSkeleton
import com.android.purebilibili.feature.home.components.cards.HorizontalVideoStatRow
import com.android.purebilibili.feature.home.components.BiliPaiImmersiveTopBar
import com.android.purebilibili.feature.home.components.shouldUseBiliPaiProgressiveTopBlur
import com.android.purebilibili.feature.plugin.rememberSponsorFeedBadgeLabel
import com.android.purebilibili.core.util.CardPositionManager
import com.android.purebilibili.feature.personal.PersonalCardBoundsHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Close
import com.android.purebilibili.feature.personal.MealtimeGachaSheet
import com.android.purebilibili.feature.personal.toMealtimeGachaCandidate
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.LocalizedFormatUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.animation.gl.isThanosEffectSupported
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.util.toUserFriendlyMessage
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction

// 辅助函数：格式化时长
private fun formatDuration(seconds: Int): String {
    return FormatUtils.formatDuration(seconds)
}

// 辅助函数：修复封面 URL 协议（B站API可能返回http或缺少协议的URL）
private fun fixCoverUrl(url: String?): String {
    if (url.isNullOrEmpty()) return ""
    return when {
        url.startsWith("//") -> "https:$url"
        url.startsWith("http://") -> url.replaceFirst("http://", "https://")
        else -> url
    }
}

private const val WATCH_LATER_DELETE_MAX_ATTEMPTS = 3
private const val WATCH_LATER_DELETE_RETRY_BASE_DELAY_MS = 850L

private fun resolveWatchLaterSortIcon(order: WatchLaterSortOrder): ImageVector = when (order) {
    WatchLaterSortOrder.FORWARD -> Icons.Outlined.Schedule
    WatchLaterSortOrder.REVERSE -> Icons.Outlined.History
    WatchLaterSortOrder.DURATION_ASC,
    WatchLaterSortOrder.DURATION_DESC -> Icons.Outlined.Timer
    WatchLaterSortOrder.PUBDATE_DESC -> Icons.Outlined.Schedule
    WatchLaterSortOrder.VIEW_DESC -> Icons.Outlined.PlayCircleOutline
}

internal fun isRetryableWatchLaterDeleteError(code: Int, message: String): Boolean {
    if (code in setOf(-412, -352, -509, 22015, 34004)) return true
    if (message.isBlank()) return false
    return message.contains("频繁") ||
        message.contains("过快") ||
        message.contains("风控") ||
        message.contains("稍后") ||
        message.contains("too many", ignoreCase = true) ||
        message.contains("rate", ignoreCase = true)
}

internal fun resolveWatchLaterPlayAllStartTarget(
    items: List<VideoItem>
): Pair<String, Long>? {
    val first = items.firstOrNull() ?: return null
    return first.bvid to first.cid
}

private fun resolveWatchLaterPlaybackTargetOrDefault(
    items: List<VideoItem>,
    bvid: String,
    fallbackCid: Long = 0L
): WatchLaterPlaybackTarget {
    return resolveWatchLaterPlaybackTarget(items, bvid)
        ?: WatchLaterPlaybackTarget(
            bvid = bvid,
            cid = fallbackCid.coerceAtLeast(0L),
            resumePositionMs = 0L
        )
}

internal fun resolveWatchLaterTitle(itemCount: Int): String {
    return localizedString(R.string.w13_wl_title_count_fmt, "稍后再看 ($itemCount)", itemCount)
}

/**
 * 稍后再看 UI 状态
 */
@androidx.compose.runtime.Immutable
data class WatchLaterUiState(
    val items: List<VideoItem> = emptyList(),
    val totalCount: Int? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isManaging: Boolean = false,
    val isLoadingMore: Boolean = false,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val filter: WatchLaterFilter = WatchLaterFilter.ALL,
    val query: String = "",
    val sortOrder: WatchLaterSortOrder = WatchLaterSortOrder.FORWARD,
    val favoriteFolders: List<FavFolder> = emptyList(),
    val isTransferLoading: Boolean = false,
    val error: String? = null,
    val loadMoreError: String? = null,
    val dissolvingIds: Set<String> = emptySet() // [新增] 用于已播放 Thanos Snap 动画的卡片
)

/**
 * 稍后再看 ViewModel
 */
class WatchLaterViewModel(application: Application) : AndroidViewModel(application) {
    private var isPageActive = false

    fun setPageActive(active: Boolean) {
        isPageActive = active
        if (active && needsAccountReload) loadData()
    }

    private val _uiState = MutableStateFlow(WatchLaterUiState(isLoading = true))
    val uiState = _uiState.asStateFlow()

    private val _undoRemovedItem = kotlinx.coroutines.flow.MutableSharedFlow<VideoItem>(extraBufferCapacity = 4)
    val undoRemovedItem: kotlinx.coroutines.flow.SharedFlow<VideoItem> = _undoRemovedItem.asSharedFlow()

    private data class WatchLaterManagementSnapshot(
        val state: WatchLaterUiState,
        val affectedCount: Int
    )
    private val tabCache = mutableMapOf<WatchLaterFilter, WatchLaterUiState>()
    private var loadGeneration = 0L
    private val accountRequests = AccountScopedRequests(viewModelScope)
    private var needsAccountReload = false
    private var backgroundTrimJob: kotlinx.coroutines.Job? = null

    private val backgroundMemoryTrimListener =
        object : com.android.purebilibili.core.lifecycle.BackgroundManager.BackgroundStateListener {
            override fun onEnterBackground() {
                backgroundTrimJob?.cancel()
                backgroundTrimJob = viewModelScope.launch {
                    kotlinx.coroutines.delay(com.android.purebilibili.core.lifecycle.DEEP_BACKGROUND_TRIM_DELAY_MS)
                    if (!com.android.purebilibili.core.lifecycle.BackgroundManager.isInBackground) return@launch
                    tabCache.clear()
                }
            }

            override fun onEnterForeground() {
                backgroundTrimJob?.cancel()
                backgroundTrimJob = null
            }
        }

    init {
        com.android.purebilibili.core.lifecycle.BackgroundManager.addListener(backgroundMemoryTrimListener)
        accountRequests.observe {
            loadGeneration++
            tabCache.clear()
            _uiState.value = WatchLaterUiState()
            needsAccountReload = true
            if (isPageActive) loadData()
        }
        observeWatchLaterRefresh()
    }

    override fun onCleared() {
        com.android.purebilibili.core.lifecycle.BackgroundManager.removeListener(backgroundMemoryTrimListener)
        backgroundTrimJob?.cancel()
        super.onCleared()
    }

    private fun observeWatchLaterRefresh() {
        viewModelScope.launch {
            WatchLaterRefreshBus.changes.collect {
                // The navigation host reloads when this page becomes active again.
                if (isPageActive) loadData(showLoading = false)
            }
        }
    }

    fun loadData(showLoading: Boolean = true) {
        needsAccountReload = false
        if (!showLoading && _uiState.value.items.isNotEmpty()) {
            refreshLoadedPages(userInitiated = false)
        } else {
            loadPage(reset = true, showLoading = showLoading)
        }
    }

    fun refresh() {
        needsAccountReload = false
        if (_uiState.value.items.isNotEmpty()) {
            refreshLoadedPages(userInitiated = true)
        } else {
            loadPage(reset = true, showLoading = true)
        }
    }

    fun retryLoadMore() {
        val state = _uiState.value
        if (!state.hasMore || state.isLoading || state.isLoadingMore) return
        loadPage(reset = false, showLoading = false)
    }

    private fun refreshLoadedPages(userInitiated: Boolean = false) {
        val request = _uiState.value
        val generation = ++loadGeneration
        val identity = accountRequests.identity
        _uiState.update {
            it.copy(
                isRefreshing = userInitiated,
                isLoadingMore = !userInitiated,
                error = null,
                loadMoreError = null,
            )
        }
        accountRequests.launch {
            val items = mutableListOf<VideoItem>()
            var lastPage: com.android.purebilibili.data.repository.WatchLaterPage? = null
            var loadedPage = 0
            for (pageNumber in 1..request.page.coerceAtLeast(1)) {
                val result = WatchLaterRepository.getPage(
                    page = pageNumber,
                    viewed = request.filter.viewed,
                    keyword = request.query,
                    ascending = request.sortOrder == WatchLaterSortOrder.REVERSE,
                )
                if (!accountRequests.isCurrent(identity) || generation != loadGeneration ||
                    _uiState.value.filter != request.filter
                ) return@launch
                val page = result.getOrElse { error ->
                    if (error is CancellationException) throw error
                    val message = error.message ?: localizedString(R.string.w13_load_failed, "加载失败")
                    _uiState.update { current ->
                        if (current.items.isEmpty()) {
                            current.copy(
                                isRefreshing = false,
                                isLoadingMore = false,
                                error = message,
                            )
                        } else {
                            current.copy(
                                isRefreshing = false,
                                isLoadingMore = false,
                                loadMoreError = message,
                            )
                        }
                    }
                    if (userInitiated && _uiState.value.items.isNotEmpty()) {
                        AppStatusPillBus.showOrToast(getApplication(), message)
                    }
                    return@launch
                }
                items.addAll(page.items)
                lastPage = page
                loadedPage = pageNumber
                if (!page.hasMore) break
            }
            val page = lastPage ?: run {
                _uiState.update { it.copy(isRefreshing = false, isLoadingMore = false) }
                return@launch
            }
            val distinctItems = items.distinctBy { it.aid }
            var cachedNext: WatchLaterUiState? = null
            _uiState.update { current ->
                // 管理操作可能在刷新期间修改列表，不能用较早的请求结果覆盖它。
                if (current.items != request.items) {
                    current.copy(isRefreshing = false, isLoadingMore = false)
                } else {
                    current.copy(
                        items = distinctItems,
                        totalCount = page.totalCount,
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        page = loadedPage,
                        hasMore = page.hasMore,
                        error = null,
                        loadMoreError = null,
                    ).also { cachedNext = it }
                }
            }
            cachedNext?.let { next ->
                tabCache.clear()
                tabCache[next.filter] = next
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.hasMore || state.isLoading || state.isLoadingMore || state.loadMoreError != null) return
        loadPage(reset = false, showLoading = false)
    }

    /** 仅供切页预览读取；未访问的筛选显示占位，手势落定后才请求数据。 */
    fun previewFilter(filter: WatchLaterFilter): WatchLaterUiState {
        val current = _uiState.value
        if (filter == current.filter) return current
        return tabCache[filter]?.takeIf {
            it.query == current.query &&
                it.sortOrder.requiresServerAscending == current.sortOrder.requiresServerAscending
        }?.copy(sortOrder = current.sortOrder, dissolvingIds = emptySet()) ?: WatchLaterUiState(
            filter = filter,
            query = current.query,
            sortOrder = current.sortOrder,
            isLoading = true,
        )
    }

    fun selectFilter(filter: WatchLaterFilter) {
        if (filter == _uiState.value.filter) return
        loadGeneration++
        val current = _uiState.value
        // 加载或失败状态不能缓存成成功的空页，快速切回时应重新请求。
        if (!current.isLoading && current.error == null) {
            tabCache[current.filter] = current.copy(isLoadingMore = false)
        } else {
            tabCache.remove(current.filter)
        }
        val cached = tabCache[filter]
        val cacheReusable = cached != null &&
            cached.query == current.query &&
            cached.sortOrder.requiresServerAscending == current.sortOrder.requiresServerAscending
        _uiState.value = if (cacheReusable) {
            cached.copy(filter = filter, sortOrder = current.sortOrder, dissolvingIds = emptySet())
        } else {
            WatchLaterUiState(
                isLoading = true,
                filter = filter,
                query = current.query,
                sortOrder = current.sortOrder,
                favoriteFolders = current.favoriteFolders,
            )
        }
        if (!cacheReusable) {
            loadPage(reset = true, showLoading = true)
        }
    }

    fun updateQuery(query: String) {
        var changed = false
        _uiState.update { current ->
            if (query == current.query) current
            else {
                changed = true
                current.copy(query = query)
            }
        }
        if (!changed) return
        tabCache.clear()
        loadPage(reset = true, showLoading = true)
    }

    fun updateSortOrder(order: WatchLaterSortOrder) {
        var previous = order
        var changed = false
        _uiState.update { current ->
            previous = current.sortOrder
            if (order == current.sortOrder) current
            else {
                changed = true
                current.copy(sortOrder = order)
            }
        }
        if (!changed) return
        if (order.requiresServerAscending != previous.requiresServerAscending) {
            tabCache.clear()
            loadPage(reset = true, showLoading = true)
        }
    }

    private fun loadPage(reset: Boolean, showLoading: Boolean) {
        val request = _uiState.value
        val requestPage = if (reset) 1 else request.page + 1
        val generation = ++loadGeneration
        _uiState.update { current ->
            if (reset) {
                current.copy(
                    isLoading = showLoading || current.items.isEmpty(),
                    isRefreshing = false,
                    isLoadingMore = false,
                    error = null,
                    loadMoreError = null,
                    page = 1,
                    hasMore = false,
                )
            } else {
                current.copy(isLoadingMore = true, loadMoreError = null)
            }
        }
        val identity = accountRequests.identity
        accountRequests.launch {
            val result = WatchLaterRepository.getPage(
                page = requestPage,
                viewed = request.filter.viewed,
                keyword = request.query,
                ascending = request.sortOrder == WatchLaterSortOrder.REVERSE,
            )
            if (!accountRequests.isCurrent(identity) ||
                generation != loadGeneration || _uiState.value.filter != request.filter
            ) return@launch
            result.fold(
                onSuccess = { page ->
                    var cachedNext: WatchLaterUiState? = null
                    _uiState.update { current ->
                        if (current.filter != request.filter) current
                        else current.copy(
                            items = if (reset) page.items else (current.items + page.items).distinctBy { it.aid },
                            totalCount = page.totalCount,
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            page = requestPage,
                            hasMore = page.hasMore,
                            error = null,
                            loadMoreError = null,
                        ).also { cachedNext = it }
                    }
                    cachedNext?.let { next -> tabCache[next.filter] = next }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    val message = error.message ?: localizedString(R.string.w13_load_failed, "加载失败")
                    _uiState.update { current ->
                        if (!reset && current.items.isNotEmpty()) {
                            current.copy(
                                isLoading = false,
                                isRefreshing = false,
                                isLoadingMore = false,
                                loadMoreError = message,
                            )
                        } else {
                            current.copy(
                                isLoading = false,
                                isRefreshing = false,
                                isLoadingMore = false,
                                error = message,
                            )
                        }
                    }
                },
            )
        }
    }

    // [新增] 开始消散动画
    fun startVideoDissolve(bvid: String) {
        _uiState.update { current ->
            current.copy(dissolvingIds = current.dissolvingIds + bvid)
        }
    }

    // [新增] 动画完成，执行删除
    fun completeVideoDissolve(bvid: String) {
        // Ignore duplicate/deferred completion after a filter change or another deletion.
        if (bvid !in _uiState.value.dissolvingIds) return
        // deleteItem removes both the item and its animation flag in one state update.
        val item = _uiState.value.items.find { it.bvid == bvid }
        item?.let { deleteItem(it.id) }
    }

    /**
     * 从稍后再看删除视频
     */
    fun deleteItem(aid: Long) {
        var snapshotState: WatchLaterUiState? = null
        var removedIndex = -1
        var removedItem: VideoItem? = null
        _uiState.update { current ->
            val idx = current.items.indexOfFirst { it.id == aid }
            if (idx == -1) current
            else {
                snapshotState = current
                removedIndex = idx
                val item = current.items[idx]
                removedItem = item
                val remainingItems = current.items.filterNot { it.id == aid }
                current.copy(
                    items = remainingItems,
                    totalCount = current.totalCount?.let { (it - 1).coerceAtLeast(remainingItems.size) },
                    dissolvingIds = current.dissolvingIds - item.bvid,
                )
            }
        }
        val capturedSnapshot = snapshotState ?: return
        val capturedItem = removedItem ?: return

        fun restoreRemovedItem() {
            tabCache.remove(capturedSnapshot.filter)
            val followingIds = capturedSnapshot.items.subList(removedIndex + 1, capturedSnapshot.items.size)
                .mapTo(mutableSetOf()) { it.id }
            val precedingIds = capturedSnapshot.items.subList(0, removedIndex)
                .mapTo(mutableSetOf()) { it.id }
            _uiState.update { current ->
                if (current.filter != capturedSnapshot.filter || current.query != capturedSnapshot.query ||
                    current.sortOrder != capturedSnapshot.sortOrder || current.items.any { it.id == aid }
                ) return@update current

                val nextIndex = current.items.indexOfFirst { it.id in followingIds }
                // Other removals may shift the original index while the request is pending.
                val insertionIndex = if (nextIndex >= 0) {
                    nextIndex
                } else {
                    current.items.indexOfLast { it.id in precedingIds } + 1
                }.coerceIn(0, current.items.size)
                current.copy(
                    items = current.items.toMutableList().apply { add(insertionIndex, capturedItem) },
                    totalCount = current.totalCount?.let { it + 1 },
                )
            }
        }

        val identity = accountRequests.identity
        val csrf = TokenManager.csrfCache.orEmpty()
        val session = TokenManager.sessDataCache
        accountRequests.launch {
            try {
                if (csrf.isEmpty()) {
                    restoreRemovedItem()
                    AppStatusPillBus.showOrToast(getApplication(), localizedString(R.string.w13_please_login, "请先登录"))
                    return@launch
                }
                val result = deleteWatchLaterAidWithRetry(aid, csrf, identity, session)
                if (!accountRequests.isCurrent(identity)) return@launch
                if (result.isSuccess) {
                    tabCache.clear()
                    _undoRemovedItem.tryEmit(capturedItem)
                } else {
                    result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
                    restoreRemovedItem()
                    val detail = result.exceptionOrNull()?.toUserFriendlyMessage(
                        localizedString(R.string.w13_retry_later, "请稍后重试")
                    ) ?: localizedString(R.string.w13_retry_later, "请稍后重试")
                    AppStatusPillBus.showOrToast(
                        getApplication(),
                        localizedString(R.string.w13_wl_remove_failed_fmt, "移除失败: $detail", detail))
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (!accountRequests.isCurrent(identity)) return@launch
                e.printStackTrace()
                restoreRemovedItem()
                val detail = e.toUserFriendlyMessage(localizedString(R.string.w13_retry_later, "请稍后重试"))
                AppStatusPillBus.showOrToast(getApplication(), localizedString(R.string.w13_wl_remove_failed_fmt, "移除失败: $detail", detail))
            }
        }
    }

    /**
     * 撤销移除：将刚移出的视频重新加回稍后再看
     */
    fun restoreItem(item: VideoItem) {
        _uiState.update { current ->
            if (current.items.none { it.id == item.id }) {
                current.copy(
                    items = listOf(item) + current.items,
                    totalCount = current.totalCount?.let { it + 1 },
                )
            } else {
                current
            }
        }
        val identity = accountRequests.identity
        accountRequests.launch {
            val result = com.android.purebilibili.data.repository.ActionRepository.updateOfficialWatchLater(
                aid = item.id,
                add = true,
            )
            result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            if (!accountRequests.isCurrent(identity)) return@launch
            if (result.isSuccess) {
                tabCache.clear()
            } else {
                _uiState.update { latest ->
                    latest.copy(
                        items = latest.items.filterNot { it.id == item.id },
                        totalCount = latest.totalCount?.let { (it - 1).coerceAtLeast(0) },
                    )
                }
                val detail = result.exceptionOrNull()?.toUserFriendlyMessage(
                    localizedString(R.string.w13_retry_later, "请稍后重试")
                ) ?: localizedString(R.string.w13_retry_later, "请稍后重试")
                AppStatusPillBus.showOrToast(
                    getApplication(),
                    localizedString(R.string.w13_wl_undo_failed_fmt, "撤销失败: $detail", detail)
                )
            }
        }
    }

    fun deleteItems(aids: List<Long>) {
        if (aids.isEmpty() || _uiState.value.isManaging) return
        val aidSet = aids.toSet()
        val identity = accountRequests.identity
        val csrf = TokenManager.csrfCache.orEmpty()
        val session = TokenManager.sessDataCache
        val snapshotState = _uiState.value
        val requestFilter = snapshotState.filter
        val snapshot = snapshotState.items
        val removedItems = snapshot.filter { it.id in aidSet }
        val removedBvids = removedItems.map { it.bvid }.toSet()
        _uiState.update { latest ->
            val optimisticItems = latest.items.filterNot { it.id in aidSet }
            latest.copy(
                items = optimisticItems,
                totalCount = latest.totalCount?.let { (it - removedItems.size).coerceAtLeast(optimisticItems.size) },
                isManaging = true,
                dissolvingIds = latest.dissolvingIds - removedBvids,
            )
        }

        val app = getApplication<android.app.Application>()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (!isCurrentSession(identity, csrf, session)) return@launch
                if (csrf.isEmpty()) {
                    withContext(Dispatchers.Main.immediate) {
                        if (!isCurrentSession(identity, csrf, session)) return@withContext
                        _uiState.update { latest ->
                            if (latest.filter != requestFilter) latest.copy(isManaging = false) else snapshotState.copy(isManaging = false)
                        }
                        AppStatusPillBus.showOrToast(app, localizedString(R.string.w13_please_login, "请先登录"))
                    }
                    return@launch
                }

                val successIds = deleteWatchLaterItemsInBackground(aids, csrf, identity, session)
                val failedItems = removedItems.filterNot { it.id in successIds }

                withContext(Dispatchers.Main.immediate) {
                    if (!isCurrentSession(identity, csrf, session)) return@withContext
                    val successCount = successIds.size
                    if (successCount > 0) tabCache.clear()
                    _uiState.update { latest ->
                        if (latest.filter != requestFilter) {
                            latest.copy(isManaging = false)
                        } else {
                            val existingIds = latest.items.map { it.id }.toSet()
                            val restoredItems = failedItems.filterNot { it.id in existingIds } +
                                latest.items.filterNot { it.id in successIds }
                            latest.copy(
                                items = restoredItems,
                                totalCount = latest.totalCount?.let { (it + failedItems.size).coerceAtLeast(restoredItems.size) },
                                isManaging = false,
                                dissolvingIds = latest.dissolvingIds -
                                    removedItems.filter { it.id in successIds }.map { it.bvid }.toSet()
                            )
                        }
                    }

                    if (successCount == aids.size) {
                        AppStatusPillBus.showOrToast(app, localizedString(R.string.w13_wl_deleted_videos_fmt, "已删除 ${aids.size} 个视频", aids.size))
                    } else {
                        AppStatusPillBus.showOrToast(
                            app,
                            localizedString(R.string.w13_list_batch_delete_summary_fmt, "批量删除完成：成功 $successCount / ${aids.size}", successCount, aids.size))
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                e.printStackTrace()
                withContext(Dispatchers.Main.immediate) {
                    if (!isCurrentSession(identity, csrf, session)) return@withContext
                    _uiState.update { latest ->
                        if (latest.filter != requestFilter) latest.copy(isManaging = false) else snapshotState.copy(isManaging = false)
                    }
                    val detail = e.toUserFriendlyMessage(localizedString(R.string.w13_retry_later, "请稍后重试"))
                    AppStatusPillBus.showOrToast(getApplication(), localizedString(R.string.w13_wl_batch_delete_failed_fmt, "批量删除失败: $detail", detail))
                }
            } finally {
                withContext(Dispatchers.Main.immediate) {
                    if (_uiState.value.isManaging) {
                        _uiState.update { it.copy(isManaging = false) }
                    }
                }
            }
        }
    }

    private fun isCurrentSession(
        identity: AccountSessionIdentity,
        csrf: String,
        session: String?,
    ): Boolean = accountRequests.isCurrent(identity) &&
        TokenManager.csrfCache.orEmpty() == csrf && TokenManager.sessDataCache == session

    private suspend fun deleteWatchLaterItemsInBackground(
        aids: List<Long>,
        csrf: String,
        identity: AccountSessionIdentity,
        session: String?,
    ): Set<Long> = withContext(Dispatchers.IO) {
        if (!isCurrentSession(identity, csrf, session)) return@withContext emptySet()
        val response = NetworkModule.api.deleteMultipleFromWatchLater(
            aids = aids.distinct().joinToString(","),
            csrf = csrf,
        )
        if (response.code == 0) aids.toSet() else emptySet()
    }

    internal fun runManagementAction(action: WatchLaterManagementAction) {
        val snapshot = applyWatchLaterManagementOptimisticState(action) ?: return

        val identity = accountRequests.identity
        val csrf = TokenManager.csrfCache.orEmpty()
        accountRequests.launch {
            if (csrf.isBlank()) {
                _uiState.update { latest ->
                    if (latest.filter != snapshot.state.filter) latest.copy(isManaging = false)
                    else snapshot.state
                }
                AppStatusPillBus.showOrToast(getApplication(), localizedString(R.string.w13_please_login, "请先登录"))
                return@launch
            }

            val result = executeWatchLaterManagementAction(action = action, csrf = csrf)
            result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            if (!accountRequests.isCurrent(identity)) return@launch
            handleWatchLaterManagementResult(action, snapshot, result)
        }
    }

    private fun applyWatchLaterManagementOptimisticState(
        action: WatchLaterManagementAction
    ): WatchLaterManagementSnapshot? {
        var captured: WatchLaterManagementSnapshot? = null
        _uiState.update { snapshotState ->
            if (snapshotState.isManaging) snapshotState
            else {
                val optimisticItems = resolveWatchLaterItemsAfterManagementAction(
                    items = snapshotState.items,
                    action = action
                )
                val affectedCount = (snapshotState.items.size - optimisticItems.size).coerceAtLeast(0)
                val optimisticBvids = optimisticItems.map { it.bvid }.toSet()
                val removedBvids = snapshotState.items.map { it.bvid }.filterNot { it in optimisticBvids }.toSet()
                captured = WatchLaterManagementSnapshot(snapshotState, affectedCount)
                snapshotState.copy(
                    items = optimisticItems,
                    totalCount = when (action) {
                        WatchLaterManagementAction.CLEAR_INVALID -> snapshotState.totalCount
                        WatchLaterManagementAction.CLEAR_VIEWED ->
                            snapshotState.totalCount?.let { (it - affectedCount).coerceAtLeast(optimisticItems.size) }
                        WatchLaterManagementAction.CLEAR_ALL -> 0
                    },
                    isManaging = true,
                    dissolvingIds = snapshotState.dissolvingIds - removedBvids
                )
            }
        }
        return captured
    }

    private fun handleWatchLaterManagementResult(
        action: WatchLaterManagementAction,
        snapshot: WatchLaterManagementSnapshot,
        result: Result<Unit>
    ) {
        if (result.isSuccess) {
            tabCache.clear()
            _uiState.update { it.copy(isManaging = false) }
            AppStatusPillBus.showOrToast(
                getApplication(),
                resolveWatchLaterManagementSuccessMessage(action, snapshot.affectedCount),
            )
            loadData()
        } else {
            _uiState.update { latest ->
                if (latest.filter != snapshot.state.filter) latest.copy(isManaging = false)
                else snapshot.state
            }
            AppStatusPillBus.showOrToast(
                getApplication(),
                localizedString(R.string.w13_wl_op_failed_fmt, "操作失败: ${result.exceptionOrNull()?.message ?: "请稍后重试"}", result.exceptionOrNull()?.message ?: localizedString(R.string.w13_retry_later, "请稍后重试")))
        }
    }

    private suspend fun executeWatchLaterManagementAction(
        action: WatchLaterManagementAction,
        csrf: String
    ): Result<Unit> {
        if (csrf.isBlank()) return Result.failure(Exception(localizedString(R.string.w13_please_login, "请先登录")))
        return WatchLaterRepository.clear(
            cleanType = when (action) {
                WatchLaterManagementAction.CLEAR_INVALID -> 1
                WatchLaterManagementAction.CLEAR_VIEWED -> 2
                WatchLaterManagementAction.CLEAR_ALL -> null
            }
        )
    }

    fun loadFavoriteFolders() {
        if (_uiState.value.isTransferLoading) return
        val identity = accountRequests.identity
        val mid = identity.mid
        accountRequests.launch {
            if (mid == null) {
                AppStatusPillBus.showOrToast(getApplication(), localizedString(R.string.w13_please_login, "请先登录"))
                return@launch
            }
            _uiState.update { it.copy(isTransferLoading = true) }
            try {
                val result = FavoriteRepository.getFavFolders(mid)
                if (!accountRequests.isCurrent(identity)) return@launch
                result.fold(
                    onSuccess = { folders ->
                        _uiState.update {
                            it.copy(
                                favoriteFolders = folders,
                                isTransferLoading = false,
                            )
                        }
                    },
                    onFailure = { error ->
                        if (error is CancellationException) throw error
                        _uiState.update { it.copy(isTransferLoading = false) }
                        AppStatusPillBus.showOrToast(
                            getApplication(),
                            error.message ?: localizedString(R.string.w13_aud_load_folder_failed, "收藏夹加载失败")
                        )
                    },
                )
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isTransferLoading = false) }
                throw e
            }
        }
    }

    fun copyOrMoveToFavorite(aids: Set<Long>, targetMediaId: Long, copy: Boolean) {
        if (aids.isEmpty()) return
        var snapshot: WatchLaterUiState? = null
        _uiState.update { current ->
            if (current.isTransferLoading) current
            else {
                snapshot = current
                if (!copy) {
                    val remaining = current.items.filterNot { it.aid in aids }
                    current.copy(
                        items = remaining,
                        totalCount = current.totalCount?.let { (it - (current.items.size - remaining.size)).coerceAtLeast(remaining.size) },
                        isTransferLoading = true,
                    )
                } else {
                    current.copy(isTransferLoading = true)
                }
            }
        }
        val capturedSnapshot = snapshot ?: return
        val removedItems = if (!copy) capturedSnapshot.items.filter { it.aid in aids } else emptyList()
        val identity = accountRequests.identity
        accountRequests.launch {
            try {
                val result = WatchLaterRepository.copyOrMoveToFavorite(targetMediaId, aids, copy)
                if (!accountRequests.isCurrent(identity)) return@launch
                result.fold(
                    onSuccess = {
                        tabCache.clear()
                        _uiState.update { it.copy(isTransferLoading = false) }
                        AppStatusPillBus.showOrToast(
                            getApplication(),
                            if (copy) localizedString(R.string.w13_wl_copy_success, "复制成功") else localizedString(R.string.w13_wl_move_success, "移动成功")
                        )
                        if (!copy) loadData(showLoading = false)
                    },
                    onFailure = { error ->
                        if (error is CancellationException) throw error
                        _uiState.update { latest ->
                            if (copy || latest.filter != capturedSnapshot.filter) {
                                latest.copy(isTransferLoading = false)
                            } else {
                                val existingAids = latest.items.mapTo(mutableSetOf()) { it.aid }
                                val missing = removedItems.filterNot { it.aid in existingAids }
                                latest.copy(
                                    items = missing + latest.items,
                                    totalCount = latest.totalCount?.let { it + missing.size },
                                    isTransferLoading = false,
                                )
                            }
                        }
                        AppStatusPillBus.showOrToast(
                            getApplication(),
                            error.message ?: if (copy) localizedString(R.string.w13_wl_copy_failed, "复制失败") else localizedString(R.string.w13_wl_move_failed, "移动失败")
                        )
                    },
                )
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isTransferLoading = false) }
                throw e
            }
        }
    }

    private suspend fun deleteWatchLaterAidWithRetry(
        aid: Long,
        csrf: String,
        identity: AccountSessionIdentity,
        session: String?,
    ): Result<Unit> {
        val api = NetworkModule.api
        repeat(WATCH_LATER_DELETE_MAX_ATTEMPTS) { attempt ->
            if (!isCurrentSession(identity, csrf, session)) throw CancellationException("Account changed")
            try {
                val response = api.deleteFromWatchLater(aid = aid, csrf = csrf)
                if (response.code == 0) {
                    return Result.success(Unit)
                }

                val retryable = isRetryableWatchLaterDeleteError(response.code, response.message)
                if (!retryable || attempt >= WATCH_LATER_DELETE_MAX_ATTEMPTS - 1) {
                    return Result.failure(
                        Exception(response.message.ifEmpty { localizedString(R.string.w13_wl_delete_code_fmt, "删除失败: ${response.code}", response.code) })
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (attempt >= WATCH_LATER_DELETE_MAX_ATTEMPTS - 1) {
                    return Result.failure(e)
                }
            }

            val backoffMs = WATCH_LATER_DELETE_RETRY_BASE_DELAY_MS * (attempt + 1)
            kotlinx.coroutines.delay(backoffMs)
        }
        return Result.failure(Exception(localizedString(R.string.w13_wl_delete_failed_retry, "删除失败，请稍后重试")))
    }
}

/**
 *  稍后再看页面
 */

// ... (existing imports)

/**
 *  稍后再看页面
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchLaterScreen(
    onBack: () -> Unit,
    onVideoClick: (String, Long, Long) -> Unit,
    onPlayAllAudioClick: ((String, Long, Long) -> Unit)? = null,
    onGoToLogin: (() -> Unit)? = null,
    initialSearchQuery: String = "",
    onOpenSearchDestination: ((String) -> Unit)? = null,
    isSearchDestination: Boolean = false,
    listScopedSearchChannel: Channel<String>? = null,
    viewModel: WatchLaterViewModel = viewModel(),
    globalHazeState: HazeState? = null, // [新增]
    scrollToTopChannel: Channel<Unit>? = null,
    isCurrentPage: Boolean = true
) {
    DisposableEffect(viewModel, isCurrentPage) {
        viewModel.setPageActive(isCurrentPage)
        onDispose { viewModel.setPageActive(false) }
    }
    LaunchedEffect(isCurrentPage) {
        if (isCurrentPage) {
            com.android.purebilibili.core.util.AnalyticsHelper.logScreenView("WatchLaterScreen")
        }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val accountIdentity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val initialAccountIdentity = remember { accountIdentity }
    // 手机默认单列，宽屏按卡宽自动增列；手动列数与双指缩放仍优先。
    val windowSizeClass = LocalWindowSizeClass.current
    val configuration = LocalConfiguration.current
    val pinchColumnBounds = remember(windowSizeClass.widthSizeClass, windowSizeClass.widthDp) {
        resolveHomeFeedPinchColumnBounds(
            widthSizeClass = windowSizeClass.widthSizeClass,
            contentWidthDp = windowSizeClass.widthDp.value.toInt(),
        )
    }
    val context = LocalContext.current
    val homeSettings by remember(context) { SettingsManager.getHomeSettings(context) }.collectAsStateWithLifecycle(
        initialValue = remember { SettingsManager.getInitialHomeSettings() },
        context = kotlin.coroutines.EmptyCoroutineContext
    )
    val gridColumnPreference = rememberFeedGridColumnPreference(
        settings = homeSettings,
        widthSizeClass = windowSizeClass.widthSizeClass,
        defaultColumns = com.android.purebilibili.feature.home.resolveHomeFeedStoredColumnCount(
            windowSizeClass.widthSizeClass, homeSettings.effectiveGridColumnCountCompact, homeSettings.effectiveGridColumnCountForWindow(windowSizeClass),
        ).takeIf { it > 0 } ?: com.android.purebilibili.feature.personal.resolvePersonalListDefaultColumns(
            contentWidthDp = (windowSizeClass.widthDp.value - 32f).toInt(),
            compactColumns = 1,
            cardWidthPreset = homeSettings.homeFeedCardWidthPreset,
            widthSizeClass = windowSizeClass.widthSizeClass,
        ),
        bounds = resolveHomeFeedPinchColumnBounds(
            windowSizeClass.widthSizeClass, windowSizeClass.widthDp.value.toInt(),
        ),
    )
    val pinchListColumns = gridColumnPreference.columns
    val appThemeConfig = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    val hazeState = if (
        appThemeConfig.headerBlurEnabled &&
            shouldAllowRenderEffectBackedHazeEffect(Build.VERSION.SDK_INT) &&
            !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    ) rememberRecoverableHazeState() else null
    val watchLaterChromeSource = if (appThemeConfig.progressiveTopBlurEnabled || appThemeConfig.liquidGlassEnabled) {
        com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource(
            progressiveTopBlur = appThemeConfig.progressiveTopBlurEnabled && !appThemeConfig.headerBlurEnabled,
        )
    } else {
        null
    }
    val watchLaterChromeBackdrop = watchLaterChromeSource?.takeIf { !state.isLoading && it.canDrawTopChrome }?.backdrop
    val progressiveChromeActive = shouldUseBiliPaiProgressiveTopBlur(
        enabled = appThemeConfig.progressiveTopBlurEnabled && !appThemeConfig.headerBlurEnabled,
        hasBackdrop = watchLaterChromeBackdrop != null,
    ) && !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    val fadeActive = appThemeConfig.progressiveTopFadeEnabled && !appThemeConfig.headerBlurEnabled
    val headerBlurActive = appThemeConfig.headerBlurEnabled &&
        hazeState?.let { recoverableBlurEnabled(it) } == true &&
        !progressiveChromeActive
    val topChromePolicy = rememberAppTopChromePolicy()
    val systemReduceMotion = rememberSystemReduceMotion()
    val dissolveMode = homeSettings.cardRemovalDissolveMode
    val watchLaterFilterChrome = remember(homeSettings, topChromePolicy) {
        resolveHistoryFilterTabChromeSpec(
            homeSettings = homeSettings,
            topChromePolicy = topChromePolicy,
            filterCount = WatchLaterFilter.entries.size,
        )
    }
    val watchLaterHeaderCollapseMode = homeSettings.commonListHeaderCollapseMode
    val scrollBehavior = when (watchLaterHeaderCollapseMode) {
        com.android.purebilibili.core.store.CommonListHeaderCollapseMode.ALWAYS_VISIBLE ->
            TopAppBarDefaults.pinnedScrollBehavior()
        com.android.purebilibili.core.store.CommonListHeaderCollapseMode.SHOW_ON_REVERSE_SCROLL ->
            TopAppBarDefaults.enterAlwaysScrollBehavior()
        com.android.purebilibili.core.store.CommonListHeaderCollapseMode.SHOW_AT_TOP_ONLY ->
            TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    }
    var isBatchMode by rememberSaveable(accountIdentity) { mutableStateOf(false) }
    var selectedBvids by rememberSaveable(accountIdentity) { mutableStateOf(setOf<String>()) }
    var showBatchDeleteConfirm by rememberSaveable(accountIdentity) { mutableStateOf(false) }
    var showMealtimeGacha by rememberSaveable(accountIdentity) { mutableStateOf(false) }
    var showDestinationDialog by rememberSaveable(accountIdentity) { mutableStateOf(false) }
    var watchLaterRedirectFolderId by remember(accountIdentity) { mutableStateOf<Long?>(null) }
    LaunchedEffect(accountIdentity, isCurrentPage) {
        if (!isCurrentPage || accountIdentity.mid == null) return@LaunchedEffect
        watchLaterRedirectFolderId = runCatching { WatchLaterDestination.read(accountIdentity) }.getOrNull()
        if (watchLaterRedirectFolderId != null && state.favoriteFolders.isEmpty()) {
            viewModel.loadFavoriteFolders()
        }
    }
    var pendingTransferCopy by rememberSaveable(accountIdentity) { mutableStateOf<Boolean?>(null) }
    var selectedTransferFolderId by rememberSaveable(accountIdentity) { mutableStateOf<Long?>(null) }
    var pendingManagementAction by rememberSaveable(accountIdentity) { mutableStateOf<WatchLaterManagementAction?>(null) }
    var watchLaterBatchDownloadRequest by remember { mutableStateOf<List<FeedDownloadVideo>?>(null) }
    var watchLaterBatchDownloadReport by remember { mutableStateOf<FeedBatchDownloadReport?>(null) }
    var searchQuery by rememberSaveable(accountIdentity) {
        mutableStateOf(if (accountIdentity == initialAccountIdentity) initialSearchQuery else "")
    }
    LaunchedEffect(listScopedSearchChannel) {
        listScopedSearchChannel?.receiveAsFlow()?.collect { query ->
            searchQuery = query
        }
    }
    val displayedItems = remember(state.items, state.sortOrder) {
        applyWatchLaterDisplaySort(state.items, state.sortOrder)
    }
    val filters = WatchLaterFilter.entries
    val filterGridStates = filters.associateWith { filter ->
        key(accountIdentity, filter) { rememberCompatibleStaggeredGridState() }
    }
    val gridState = filterGridStates.getValue(state.filter)
    com.android.purebilibili.core.ui.transition.StaggeredGridReturnScrollAnchorEffect(
        isActive = isCurrentPage,
        sessionGeneration = accountIdentity.generation,
        gridStateProvider = { gridState },
    )
    val filterPagerState = key(accountIdentity) {
        rememberContentTabPager(
            pageCount = filters.size,
            selectedPage = filters.indexOf(state.filter),
            onPageSelected = { page ->
                if (!isBatchMode) viewModel.selectFilter(filters[page])
            },
            prepareNeighbors = { },
        )
    }

    // 双指缩放列数：换档震动 + HUD 胶囊提示
    val interactionScope = rememberCoroutineScope()
    val hapticFeedback = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.REFRESH)
    var pinchPillVisible by remember { mutableStateOf(false) }
    var pinchPillDismissJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val onPinchColumnsChange: (Int) -> Unit = { newColumns ->
        gridColumnPreference.onChange(newColumns)
        hapticFeedback.performHapticFeedback(
            androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
        )
        pinchPillVisible = true
        pinchPillDismissJob?.cancel()
    }
    val onPinchColumnsEnd: (Int) -> Unit = { finalColumns ->
        gridColumnPreference.onGestureEnd(finalColumns)
        pinchPillDismissJob?.cancel()
        pinchPillDismissJob = interactionScope.launch {
            kotlinx.coroutines.delay(1000)
            pinchPillVisible = false
        }
    }

    // 分类 tab 行：下滑折叠隐藏，上滑/回顶重新出现
    var watchLaterTabsVisible by remember { mutableStateOf(true) }
    LaunchedEffect(gridState, watchLaterHeaderCollapseMode, scrollBehavior) {
        var lastFirstVisibleItem = 0
        var lastScrollOffset = 0
        snapshotFlow {
            gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
        }.collect { (firstVisibleItem, scrollOffset) ->
            val isAtTop = firstVisibleItem == 0 && scrollOffset == 0
            if (watchLaterHeaderCollapseMode == com.android.purebilibili.core.store.CommonListHeaderCollapseMode.ALWAYS_VISIBLE || isAtTop) {
                watchLaterTabsVisible = true
            } else if (watchLaterHeaderCollapseMode == com.android.purebilibili.core.store.CommonListHeaderCollapseMode.SHOW_AT_TOP_ONLY) {
                watchLaterTabsVisible = false
            } else {
                val isScrollingDown = when {
                    firstVisibleItem > lastFirstVisibleItem -> true
                    firstVisibleItem < lastFirstVisibleItem -> false
                    else -> scrollOffset > lastScrollOffset + 50
                }
                val isScrollingUp = when {
                    firstVisibleItem < lastFirstVisibleItem -> true
                    firstVisibleItem > lastFirstVisibleItem -> false
                    else -> scrollOffset < lastScrollOffset - 50
                }
                if (isScrollingDown) watchLaterTabsVisible = false
                if (isScrollingUp) watchLaterTabsVisible = true
            }
            lastFirstVisibleItem = firstVisibleItem
            lastScrollOffset = scrollOffset
        }
    }

    val latestGridState by rememberUpdatedState(gridState)
    suspend fun scrollWatchLaterToTop() {
        val activeGridState = latestGridState
        if (activeGridState.canScrollBackward) activeGridState.animateScrollToTop()
    }
    StatusBarScrollToTopHandler(enabled = isCurrentPage && !isBatchMode) {
        if (!filterPagerState.isScrollInProgress) {
            interactionScope.launch { scrollWatchLaterToTop() }
        }
    }
    LaunchedEffect(scrollToTopChannel) {
        scrollToTopChannel?.receiveAsFlow()?.collect {
            scrollWatchLaterToTop()
        }
    }

    // 与推荐页共用滚动偏移与「列表正在滑」信号，驱动底栏搜索胶囊展开/收起。
    val setBottomBarVisible = com.android.purebilibili.core.ui.LocalSetBottomBarVisible.current
    val bottomBarChromeScrollOffset = com.android.purebilibili.feature.home.LocalHomeScrollOffset.current
    val globalFeedScrollInProgress = com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress.current
    val appNavigationSettings by remember(context) { SettingsManager.getAppNavigationSettings(context) }
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.SettingsManager.getInitialAppNavigationSettings())
    val shouldAutoHideBottomBar = com.android.purebilibili.core.ui.shouldAutoHideBottomBarOnScroll(
        visibilityMode = appNavigationSettings.bottomBarVisibilityMode,
    )
    val liveWatchLaterBottomPadding = com.android.purebilibili.core.ui.LocalBottomBarContentPadding.current
    val isBottomBarVisibleForPadding = com.android.purebilibili.core.ui.LocalBottomBarVisible.current
    val watchLaterBottomPadding = com.android.purebilibili.core.ui.rememberStickyBottomBarContentPadding(
        autoHideEnabled = shouldAutoHideBottomBar,
        liveBottomPadding = liveWatchLaterBottomPadding,
        isBottomBarVisible = isBottomBarVisibleForPadding,
    )
    val bottomBarScrollHideConnection =
        com.android.purebilibili.core.ui.rememberBottomBarScrollHideConnection(
            chromeScrollOffset = bottomBarChromeScrollOffset,
            autoHideEnabled = shouldAutoHideBottomBar,
            isAtTop = {
                gridState.firstVisibleItemIndex == 0 &&
                    gridState.firstVisibleItemScrollOffset <
                    com.android.purebilibili.core.ui.BottomBarScrollHideTopRevealPx
            },
            isActivePage = isCurrentPage,
            onVisibilityIntent = { intent ->
                when (intent) {
                    com.android.purebilibili.core.ui.BottomBarScrollHideIntent.SHOW ->
                        setBottomBarVisible(true)
                    com.android.purebilibili.core.ui.BottomBarScrollHideIntent.HIDE ->
                        setBottomBarVisible(false)
                }
            },
        )
    val isListScrollInProgress by remember(gridState) {
        derivedStateOf { gridState.isScrollInProgress }
    }
    val isWatchLaterAtTop by remember(gridState) {
        derivedStateOf {
            gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
        }
    }
    val watchLaterHeaderRevealSpec = AppMotionTokens.standardSpec<Float>()
    LaunchedEffect(
        scrollBehavior,
        watchLaterHeaderCollapseMode,
        isWatchLaterAtTop,
        isListScrollInProgress,
    ) {
        // 滚动结束后从当前位移展开；新的滚动会取消此动画，交还原生滚动行为。
        if (!isListScrollInProgress && (isWatchLaterAtTop ||
                watchLaterHeaderCollapseMode == com.android.purebilibili.core.store.CommonListHeaderCollapseMode.ALWAYS_VISIBLE)) {
            animate(
                initialValue = scrollBehavior.state.heightOffset,
                targetValue = 0f,
                animationSpec = watchLaterHeaderRevealSpec,
            ) { value, _ ->
                scrollBehavior.state.heightOffset = value
            }
        }
    }
    if (isCurrentPage) {
        SideEffect {
            globalFeedScrollInProgress.value = isListScrollInProgress
        }
    }
    DisposableEffect(isCurrentPage) {
        if (!isCurrentPage) {
            globalFeedScrollInProgress.value = false
            bottomBarChromeScrollOffset.value = 0f
        }
        onDispose {
            if (isCurrentPage) {
                globalFeedScrollInProgress.value = false
                bottomBarChromeScrollOffset.value = 0f
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            setBottomBarVisible(true)
            bottomBarChromeScrollOffset.value = 0f
        }
    }
    LaunchedEffect(shouldAutoHideBottomBar) {
        if (!shouldAutoHideBottomBar) {
            setBottomBarVisible(true)
            bottomBarChromeScrollOffset.value = 0f
        }
    }

    LaunchedEffect(searchQuery) {
        kotlinx.coroutines.delay(350)
        viewModel.updateQuery(searchQuery)
    }

    LaunchedEffect(state.items) {
        val valid = state.items.map { it.bvid }.toSet()
        selectedBvids = selectedBvids.filter { it in valid }.toSet()
        if (isBatchMode && state.items.isEmpty()) {
            isBatchMode = false
        }
        if (state.items.isEmpty()) {
            pendingManagementAction = null
        }
    }

    // 仅当前活跃页拦截返回：先退出多选，再清空页内搜索词。
    val canInterceptWatchLaterBack = isBatchMode || (!isSearchDestination && searchQuery.isNotBlank())
    com.android.purebilibili.core.ui.LocalNavigationBackHandler(enabled = isCurrentPage && canInterceptWatchLaterBack) {
        if (isBatchMode) {
            isBatchMode = false
            selectedBvids = emptySet()
        } else if (!isSearchDestination && searchQuery.isNotBlank()) {
            searchQuery = ""
        }
    }

    val batchActions: @Composable () -> Unit = {
        val allSelected = selectedBvids.size == state.items.size
        AppTextButton(
            onClick = {
                selectedBvids = if (allSelected) emptySet() else state.items.map { it.bvid }.toSet()
            }
        ) {
            AppText(stringResource(if (allSelected) R.string.w13_deselect_all else R.string.w13_select_all))
        }
        // PiliPlus：批量操作平铺为文字按钮，移除为红色
        AppTextButton(
            enabled = selectedBvids.isNotEmpty() && !state.isTransferLoading,
            onClick = {
                pendingTransferCopy = true
                selectedTransferFolderId = null
                viewModel.loadFavoriteFolders()
            },
        ) {
            AppText(stringResource(R.string.w13_copy))
        }
        AppTextButton(
            enabled = selectedBvids.isNotEmpty() && !state.isTransferLoading,
            onClick = {
                pendingTransferCopy = false
                selectedTransferFolderId = null
                viewModel.loadFavoriteFolders()
            },
        ) {
            AppText(stringResource(R.string.w13_move))
        }
        AppTextButton(
            enabled = selectedBvids.isNotEmpty() && !state.isManaging,
            onClick = {
                val videos = state.items
                    .filter { it.bvid in selectedBvids && it.supportsBatchVideoDownload() }
                    .distinctBy { it.bvid }
                    .map { FeedDownloadVideo(bvid = it.bvid, title = it.title) }
                if (videos.isNotEmpty()) {
                    watchLaterBatchDownloadRequest = videos
                } else {
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_wl_unsupported_cache))
                }
            },
        ) {
            AppText(stringResource(R.string.w13_cache))
        }
        AppTextButton(
            enabled = selectedBvids.isNotEmpty() && !state.isManaging,
            onClick = { showBatchDeleteConfirm = true },
        ) {
            AppText(
                stringResource(R.string.w13_remove),
                color = AppContentColors.error(),
            )
        }
    }

    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val bulletinController = com.android.purebilibili.core.ui.components.LocalAppBulletinController.current
    val removedSnackMsg = stringResource(R.string.w13_wl_removed_snackbar)
    val undoActionLabel = stringResource(R.string.w13_undo)
    LaunchedEffect(viewModel, bulletinController) {
        viewModel.undoRemovedItem.collect { removedItem ->
            if (bulletinController != null) {
                bulletinController.show(
                    message = removedSnackMsg,
                    actionLabel = undoActionLabel,
                    durationMs = 4_000L,
                    showUndoProgress = true,
                    onAction = { viewModel.restoreItem(removedItem) },
                )
            } else {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = removedSnackMsg,
                    actionLabel = undoActionLabel,
                    duration = androidx.compose.material3.SnackbarDuration.Short,
                )
                if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                    viewModel.restoreItem(removedItem)
                }
            }
        }
    }

    AppScaffold(
        topBarBlurHandledExternally = true,
        topBarIconBackdropSource = watchLaterChromeSource,
        modifier = Modifier
            .nestedScroll(bottomBarScrollHideConnection)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = {
            if (bulletinController == null) {
                com.android.purebilibili.core.ui.components.AppSnackbarHost(hostState = snackbarHostState)
            }
        },
        topBar = {
            // 使用 Box 包裹实现毛玻璃背景
            BiliPaiImmersiveTopBar(
                backdrop = watchLaterChromeBackdrop,
                enabled = progressiveChromeActive,
                headerBlurActive = headerBlurActive,
                wallpaperBackgroundFallback = LocalGlobalWallpaperBackdropVisible.current,
                surfaceColor = globalWallpaperAwareChromeColor(AppSurfaceTokens.groupedListContainer()),
                fadeEnabled = fadeActive,
                extendBelowBounds = false,
                modifier = Modifier.fillMaxWidth().then(
                    if (headerBlurActive && hazeState != null) {
                        Modifier
                            .unifiedBlur(
                                hazeState = hazeState,
                                surfaceType = com.android.purebilibili.core.ui.blur.BlurSurfaceType.HEADER,
                            )
                            .background(
                                AppSurfaceTokens.cardContainer()
                                    .copy(alpha = AppSurfaceTokens.FrostedScrimAlpha)
                            )
                    } else Modifier
                ),
            ) {
                Column {
                AppTopBar(
                    title = if (isBatchMode) stringResource(R.string.w13_wl_selected_fmt, selectedBvids.size) else stringResource(R.string.w13_wl_title),
                    navigationIcon = {
                        com.android.purebilibili.core.ui.transition.AppTopBarBackCapsule(
                            onClick = {
                                if (isBatchMode) {
                                    isBatchMode = false
                                    selectedBvids = emptySet()
                                } else if (!isSearchDestination && searchQuery.isNotBlank()) {
                                    searchQuery = ""
                                } else {
                                    onBack()
                                }
                            },
                            contentDescription = stringResource(if (isBatchMode) R.string.w13_wl_exit_batch else R.string.w13_back),
                            allowAutoLabel = !isBatchMode,
                            icon = if (isBatchMode) Icons.Rounded.Close else rememberAppBackIcon(),
                            isCloseIcon = isBatchMode,
                        )
                    },
                    actions = {
                        if (state.items.isNotEmpty() && !isBatchMode) {
                            AppIconButton(
                                enabled = !state.isManaging,
                                onClick = { showMealtimeGacha = true },
                            ) {
                                AppIcon(
                                    imageVector = Icons.Outlined.CardGiftcard,
                                    contentDescription = stringResource(R.string.w13_wl_random_pick),
                                )
                            }
                            AppWindowActionMenu(
                                enabled = !state.isManaging,
                                groups = listOf(
                                    WatchLaterSortOrder.entries.map { order ->
                                        AppWindowAction(
                                            label = stringResource(order.labelRes),
                                            icon = resolveWatchLaterSortIcon(order),
                                            selected = state.sortOrder == order,
                                            onClick = { viewModel.updateSortOrder(order) },
                                        )
                                    }
                                ),
                            ) {
                                AppIcon(
                                    imageVector = rememberPlatformIcon(
                                        resolveWatchLaterSortIcon(state.sortOrder)
                                    ),
                                    contentDescription = stringResource(R.string.w13_wl_sort_cd_fmt, stringResource(state.sortOrder.labelRes)),
                                )
                            }
                        }
                        if (!isBatchMode && (state.items.isNotEmpty() || accountIdentity.mid != null)) {
                                AppWindowActionMenu(
                                    enabled = !state.isManaging,
                                    groups = listOf(
                                        buildList {
                                            if (accountIdentity.mid != null) {
                                                add(
                                                    AppWindowAction(
                                                        label = stringResource(R.string.w13_wl_dest_title),
                                                        onClick = {
                                                            if (state.favoriteFolders.isEmpty()) {
                                                                viewModel.loadFavoriteFolders()
                                                            }
                                                            showDestinationDialog = true
                                                        },
                                                    ),
                                                )
                                            }
                                            if (state.items.isNotEmpty()) {
                                                add(
                                                    AppWindowAction(
                                                        label = stringResource(R.string.w13_wl_manage),
                                                        onClick = {
                                                            selectedBvids = emptySet()
                                                            isBatchMode = true
                                                        },
                                                    ),
                                                )
                                                add(
                                                    AppWindowAction(
                                                        label = stringResource(R.string.w13_wl_listen_all),
                                                        enabled = !state.isManaging,
                                                        onClick = {
                                                            val externalPlaylist = buildExternalPlaylistFromWatchLater(
                                                                items = displayedItems,
                                                                clickedBvid = displayedItems.firstOrNull()?.bvid
                                                            )
                                                            if (externalPlaylist != null) {
                                                                com.android.purebilibili.feature.video.player.PlaylistManager.setExternalPlaylist(
                                                                    externalPlaylist.playlistItems,
                                                                    externalPlaylist.startIndex,
                                                                    source = com.android.purebilibili.feature.video.player.ExternalPlaylistSource.WATCH_LATER
                                                                )
                                                                com.android.purebilibili.feature.video.player.PlaylistManager
                                                                    .setPlayMode(com.android.purebilibili.feature.video.player.PlayMode.SEQUENTIAL)

                                                                resolveWatchLaterPlayAllStartTarget(displayedItems)?.let { target ->
                                                                    val playbackTarget = resolveWatchLaterPlaybackTargetOrDefault(
                                                                        items = displayedItems,
                                                                        bvid = target.first,
                                                                        fallbackCid = target.second
                                                                    )
                                                                    onPlayAllAudioClick?.invoke(
                                                                        playbackTarget.bvid,
                                                                        playbackTarget.cid,
                                                                        playbackTarget.resumePositionMs
                                                                    ) ?: onVideoClick(
                                                                        playbackTarget.bvid,
                                                                        playbackTarget.cid,
                                                                        playbackTarget.resumePositionMs
                                                                    )
                                                                }
                                                            }
                                                        },
                                                    ),
                                                )
                                                add(
                                                    AppWindowAction(
                                                        label = stringResource(R.string.w13_dl_batch_cache),
                                                        enabled = !state.isManaging && displayedItems.any { it.supportsBatchVideoDownload() },
                                                        onClick = {
                                                            watchLaterBatchDownloadRequest = displayedItems
                                                                .filter { it.supportsBatchVideoDownload() }
                                                                .distinctBy { it.bvid }
                                                                .map { FeedDownloadVideo(bvid = it.bvid, title = it.title) }
                                                        },
                                                    ),
                                                )
                                                add(
                                                    AppWindowAction(
                                                        label = stringResource(R.string.w13_wl_clear_invalid),
                                                        enabled = !state.isManaging,
                                                        onClick = {
                                                            pendingManagementAction = WatchLaterManagementAction.CLEAR_INVALID
                                                        },
                                                    ),
                                                )
                                                add(
                                                    AppWindowAction(
                                                        label = stringResource(R.string.w13_wl_clear_viewed),
                                                        enabled = !state.isManaging,
                                                        onClick = {
                                                            pendingManagementAction = WatchLaterManagementAction.CLEAR_VIEWED
                                                        },
                                                    ),
                                                )
                                                add(
                                                    AppWindowAction(
                                                        label = stringResource(R.string.w13_wl_clear_all),
                                                        enabled = !state.isManaging,
                                                        onClick = {
                                                            pendingManagementAction = WatchLaterManagementAction.CLEAR_ALL
                                                        },
                                                    ),
                                                )
                                            }
                                        },
                                    ),
                                ) {
                                    AppIcon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = stringResource(R.string.w13_wl_more_manage),
                                    )
                                }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = AppContentColors.primaryText(),
                        scrolledContainerColor = Color.Transparent
                    ),
                    scrollBehavior = scrollBehavior
                )
                val watchLaterFilterOptions = WatchLaterFilter.entries.map { filter ->
                    val filterLabel = stringResource(filter.labelRes)
                    val loadedCount = state.totalCount
                    AppSegmentOption(
                        value = filter,
                        label = if (filter == state.filter && loadedCount != null) {
                            "$filterLabel($loadedCount)"
                        } else {
                            filterLabel
                        },
                    )
                }
                val useWideInlineHeader = shouldUseWideInlineListHeader(windowSizeClass.widthDp.value.toInt())
                val wideSearchMaxWidth = resolveCommonListWideHeaderSearchMaxWidth(windowSizeClass.widthDp.value.toInt())
                AnimatedVisibility(
                    visible = watchLaterTabsVisible,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    if (useWideInlineHeader) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = AppSpacingTokens.Medium,
                                    vertical = AppSpacingTokens.ExtraSmall,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
                        ) {
                            AppThemeAdaptiveTabRow(
                                liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                                forceEqualWidth = true,
                                role = com.android.purebilibili.core.ui.components.AppTabRowRole.FILTER,
                                options = watchLaterFilterOptions,
                                selectedValue = filters[filterPagerState.tabSelectedPage],
                                onSelectionChange = viewModel::selectFilter,
                                indicatorPositionProvider = { filterPagerState.tabIndicatorPosition },
                                isScrollInProgressProvider = { filterPagerState.isScrollInProgress },
                                pagerTargetPositionProvider = { filterPagerState.targetPage.toFloat() },
                                enabled = !isBatchMode,
                                height = watchLaterFilterChrome.heightDp.dp,
                                indicatorHeight = watchLaterFilterChrome.indicatorHeightDp.dp,
                                labelFontSize = com.android.purebilibili.core.ui.appTabLabelFontSize(),
                                dragSelectionEnabled = !isBatchMode,
                                tapPressRefractionEnabled = true,
                                modifier = Modifier.widthIn(min = 240.dp, max = 360.dp),
                                miuixBackdrop = watchLaterChromeBackdrop,
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            AppLiquidAwareSearchField(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = stringResource(R.string.w13_wl_search_hint),
                                modifier = Modifier
                                    .widthIn(max = wideSearchMaxWidth ?: 360.dp)
                                    .fillMaxWidth(),
                                backdrop = watchLaterChromeBackdrop,
                                isScrollInProgressProvider = { isListScrollInProgress },
                            )
                        }
                    } else {
                        Column {
                            AppLiquidAwareSearchField(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = stringResource(R.string.w13_wl_search_hint),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = AppSpacingTokens.Medium,
                                        end = AppSpacingTokens.Medium,
                                        top = AppSpacingTokens.ExtraSmall,
                                    ),
                                backdrop = watchLaterChromeBackdrop,
                                isScrollInProgressProvider = { isListScrollInProgress },
                            )
                            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
                            AppThemeAdaptiveTabRow(
                                // Glass indicator fills the measured slot; native geometry keeps its defaults.
                                liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                                forceEqualWidth = true,
                                role = com.android.purebilibili.core.ui.components.AppTabRowRole.FILTER,
                                options = watchLaterFilterOptions,
                                selectedValue = filters[filterPagerState.tabSelectedPage],
                                onSelectionChange = viewModel::selectFilter,
                                // 同一连续页位置驱动玻璃与原生指示器，拖动、回弹和点击切页保持同步。
                                indicatorPositionProvider = {
                                    filterPagerState.tabIndicatorPosition
                                },
                                isScrollInProgressProvider = { filterPagerState.isScrollInProgress },
                                pagerTargetPositionProvider = { filterPagerState.targetPage.toFloat() },
                                enabled = !isBatchMode,
                                height = watchLaterFilterChrome.heightDp.dp,
                                indicatorHeight = watchLaterFilterChrome.indicatorHeightDp.dp,
                                labelFontSize = com.android.purebilibili.core.ui.appTabLabelFontSize(),
                                dragSelectionEnabled = !isBatchMode,
                                tapPressRefractionEnabled = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = watchLaterFilterChrome.horizontalPaddingDp.dp),
                                miuixBackdrop = watchLaterChromeBackdrop,
                            )
                        }
                    }
                }
                watchLaterRedirectFolderId?.let { redirectId ->
                    val folderName = state.favoriteFolders
                        .firstOrNull { resolveFavoriteFolderMediaId(it) == redirectId }
                        ?.title
                    AppSurface(
                        onClick = {
                            if (state.favoriteFolders.isEmpty()) viewModel.loadFavoriteFolders()
                            showDestinationDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = AppSpacingTokens.Medium,
                                vertical = AppSpacingTokens.ExtraSmall,
                            ),
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = AppSurfaceTokens.cardContainer(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = AppSpacingTokens.Medium,
                                    vertical = AppSpacingTokens.Small,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                        ) {
                            AppText(
                                text = if (!folderName.isNullOrBlank()) {
                                    stringResource(R.string.w13_wl_dest_redirect_banner_fmt, folderName)
                                } else {
                                    stringResource(R.string.w13_wl_dest_redirect_banner_generic)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            AppText(
                                text = stringResource(R.string.w13_wl_dest_change),
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.accent(),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                }
                // 分割线 (仅在滚动时显示? 这里简化一直显示细线或跟随滚动)
                // 暂时不加显式分割线，依靠毛玻璃效果
            }
        },
        containerColor = AppSurfaceTokens.groupedListContainer()
    ) { padding ->
        // LocalBottomBarContentPadding 已统一包含悬浮播放条避让高度。
        val bottomOverlayPadding = watchLaterBottomPadding
        val bottomContentPadding = bottomOverlayPadding + if (isBatchMode) 80.dp else 0.dp
        val pagerDensity = LocalDensity.current
        val activeState = state
        val parentVisualWorkAllowed = LocalVisualWorkAllowed.current
        val parentImageLoadingAllowed = LocalPageImageLoadingAllowed.current

        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = filterPagerState,
                key = { filters[it] },
                userScrollEnabled = false,
                modifier = Modifier
                    .fillMaxSize()
                    .then(watchLaterChromeSource?.modifier ?: Modifier)
                    .then(
                        if (hazeState != null &&
                            com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current
                        ) {
                            Modifier.hazeSourceCompat(state = hazeState)
                        } else {
                            Modifier
                        }
                    )
                    .globalWallpaperAwareBackground(AppSurfaceTokens.groupedListContainer())
                    .contentTabPagerGestures(
                        pager = filterPagerState,
                        enabled = isCurrentPage && !isBatchMode,
                        contentTopPx = { with(pagerDensity) { padding.calculateTopPadding().toPx() } },
                    ),
            ) { page ->
                val pageFilter = filters[page]
                val state = if (pageFilter == activeState.filter) activeState else viewModel.previewFilter(pageFilter)
                val pageActive = isCurrentPage && pageFilter == activeState.filter && page == filterPagerState.settledPage
                val gridState = filterGridStates.getValue(pageFilter)
                val displayedItems = remember(state.items, state.sortOrder) {
        applyWatchLaterDisplaySort(state.items, state.sortOrder)
    }
                CompositionLocalProvider(
                    LocalVisualWorkAllowed provides (parentVisualWorkAllowed && pageActive && !filterPagerState.isScrollInProgress),
                    LocalPageImageLoadingAllowed provides (parentImageLoadingAllowed && isCurrentPage &&
                        (page == filterPagerState.currentPage || page == filterPagerState.targetPage)),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        when {
                            state.isLoading && state.items.isEmpty() -> {
                                val skeletonAnimationGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate(
                                    respectComponentMotion = false,
                                )
                                BoxWithConstraints(modifier = Modifier.fillMaxSize().then(skeletonAnimationGate.modifier)) {
                                    val skeletonColumns = pinchListColumns
                                    val skeletonBlockColor = com.android.purebilibili.core.ui.skeleton
                                        .rememberContentSkeletonBlockColor(
                                            com.android.purebilibili.core.ui.skeleton.rememberSkeletonSweepState(animated = skeletonAnimationGate.active)
                                        )
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(skeletonColumns),
                                        contentPadding = PaddingValues(
                                            start = AppSpacingTokens.Medium,
                                            end = AppSpacingTokens.Medium,
                                            top = padding.calculateTopPadding() + AppSpacingTokens.Small,
                                            bottom = bottomContentPadding,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
                                        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
                                        userScrollEnabled = false,
                                        modifier = Modifier
                                            .then(if (skeletonColumns == 1) Modifier.responsiveContentWidth(com.android.purebilibili.core.util.resolveSingleColumnFeedMaxWidth()) else Modifier)
                                            .fillMaxSize(),
                                    ) {
                                        items(
                                            count = skeletonColumns * 6,
                                            key = { index -> "watch_later_skeleton_$index" },
                                            contentType = { "watch_later_skeleton" },
                                        ) {
                                            PersonalMediaCardSkeleton(
                                                blockColor = skeletonBlockColor,
                                                stacked = skeletonColumns > 1,
                                                horizontalCoverMaxWidthDp = com.android.purebilibili.feature.home.components.cards.WIDE_LIST_COVER_MAX_WIDTH_DP,
                                            )
                                        }
                                    }
                                }
                            }
                            state.error != null && state.items.isEmpty() -> {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = AppSpacingTokens.Large),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                                ) {
                                    AppText(
                                        text = state.error ?: stringResource(R.string.w13_unknown_error),
                                        color = AppContentColors.error()
                                    )
                                    if (accountIdentity.mid == null && onGoToLogin != null) {
                                        AppText(
                                            text = stringResource(R.string.w13_login_required_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppContentColors.secondaryText(),
                                        )
                                        AppButton(enabled = pageActive, onClick = onGoToLogin) {
                                            AppText(stringResource(R.string.w13_go_to_login))
                                        }
                                    } else {
                                        AppOutlinedButton(enabled = pageActive, onClick = { viewModel.loadData() }) {
                                            AppText(stringResource(R.string.w13_retry))
                                        }
                                    }
                                }
                            }
                            state.items.isEmpty() -> {
                                Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    AppIcon(
                                        rememberAppWatchLaterIcon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Large),
                                        tint = AppContentColors.secondaryText().copy(alpha = 0.5f)
                                    )
                                    Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
                                    AppText(
                                        text = stringResource(if (searchQuery.isBlank()) R.string.w13_wl_empty else R.string.w13_wl_no_matching),
                                        color = AppContentColors.secondaryText()
                                    )
                                }
                            }
                            else -> {
                                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                    val columns = pinchListColumns
                                    val showFullCardContent = com.android.purebilibili.core.ui.LocalFullVideoCardContentVisible.current
                                    val alignRows = columns > 1 && !showFullCardContent
                                    val renderKeys = remember(displayedItems) {
                                        resolveCommonListRenderKeys(displayedItems.map { item ->
                                            "watch_later_video_${item.bvid.ifBlank { "id_${item.id}" }}"
                                        })
                                    }
                                    val watchLaterSortDirection = when (state.sortOrder) {
                                        WatchLaterSortOrder.REVERSE,
                                        WatchLaterSortOrder.DURATION_ASC -> -1
                                        WatchLaterSortOrder.FORWARD,
                                        WatchLaterSortOrder.DURATION_DESC,
                                        WatchLaterSortOrder.PUBDATE_DESC,
                                        WatchLaterSortOrder.VIEW_DESC -> 1
                                    }
                                    val watchLaterSortTransitionModifier =
                                        com.android.purebilibili.core.ui.components.rememberListSortBlurTransitionModifier(
                                            sortKey = state.sortOrder,
                                            scopeKey = pageFilter,
                                            direction = watchLaterSortDirection,
                                            loading = state.isLoading,
                                        )
                                    AdaptivePullToRefreshBox(
                                        isRefreshing = state.isRefreshing,
                                        onRefresh = viewModel::refresh,
                                        enabled = pageActive && !isBatchMode && !state.isManaging,
                                        indicatorTopInset = padding.calculateTopPadding(),
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                    AppLazyVerticalStaggeredGrid(
                                        state = gridState,
                                        columns = StaggeredGridCells.Fixed(columns),
                                        contentPadding = PaddingValues(
                                            start = AppSpacingTokens.Medium,
                                            end = AppSpacingTokens.Medium,
                                            top = padding.calculateTopPadding() + AppSpacingTokens.Small,
                                            bottom = bottomContentPadding,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
                                        verticalItemSpacing = AppSpacingTokens.Medium,
                                        modifier = Modifier
                                            .then(if (columns == 1) Modifier.responsiveContentWidth(com.android.purebilibili.core.util.resolveSingleColumnFeedMaxWidth()) else Modifier)
                                            .fillMaxSize()
                                            .then(watchLaterSortTransitionModifier)
                                            .homeFeedPinchZoom(
                                                enabled = homeSettings.gridColumnPinchEnabled && !isBatchMode,
                                                currentColumns = columns,
                                                bounds = pinchColumnBounds,
                                                onColumnsChange = onPinchColumnsChange,
                                                onGestureEnd = onPinchColumnsEnd,
                                            ),
                                    ) {
                                        val renderCard: @Composable (Int, Modifier) -> Unit = { index, cardModifier ->
                                            val item = displayedItems[index]
                                            Box(modifier = cardModifier) {
                                                if (pageActive && index == displayedItems.lastIndex && state.hasMore && !state.isLoadingMore && state.loadMoreError == null) {
                                                    LaunchedEffect(state.page, displayedItems.size) { viewModel.loadMore() }
                                                }
                                                val isDissolving = item.bvid in state.dissolvingIds
                                                val isSelected = item.bvid in selectedBvids

                                                MaybeDissolvableVideoCard(
                                                    isDissolving = isDissolving,
                                                    onDissolveComplete = { viewModel.completeVideoDissolve(item.bvid) },
                                                    cardId = item.bvid,
                                                    preset = dissolveMode.animationPreset,
                                                    publishGlobalDissolveState = false,
                                                ) {
                                                    WatchLaterVideoCard(
                                                        item = item,
                                                        modifier = if (alignRows) Modifier.fillMaxHeight() else Modifier,
                                                        stacked = columns > 1,
                                                        compactStatsOnCover = homeSettings.compactVideoStatsOnCover,
                                                        enabled = pageActive && !filterPagerState.isScrollInProgress,
                                                        isBatchMode = isBatchMode,
                                                        isSelected = isSelected,
                                                        transitionEnabled = pageActive && homeSettings.cardTransitionEnabled,
                                                        onRemove = {
                                                            if (dissolveMode != CardRemovalDissolveMode.OFF &&
                                                                !systemReduceMotion && isThanosEffectSupported(context)
                                                            ) {
                                                                viewModel.startVideoDissolve(item.bvid)
                                                            } else {
                                                                viewModel.deleteItem(item.id)
                                                            }
                                                        },
                                                        onLongClick = {
                                                            isBatchMode = true
                                                            selectedBvids = selectedBvids + item.bvid
                                                        },
                                                        onClick = {
                                                            if (isBatchMode) {
                                                                selectedBvids = if (item.bvid in selectedBvids) {
                                                                    selectedBvids - item.bvid
                                                                } else {
                                                                    selectedBvids + item.bvid
                                                                }
                                                            } else {
                                                                val externalPlaylist = buildExternalPlaylistFromWatchLater(
                                                                    items = displayedItems,
                                                                    clickedBvid = item.bvid
                                                                )
                                                                if (externalPlaylist != null) {
                                                                    com.android.purebilibili.feature.video.player.PlaylistManager.setExternalPlaylist(
                                                                        externalPlaylist.playlistItems,
                                                                        externalPlaylist.startIndex,
                                                                        source = com.android.purebilibili.feature.video.player.ExternalPlaylistSource.WATCH_LATER
                                                                    )
                                                                    com.android.purebilibili.feature.video.player.PlaylistManager
                                                                        .setPlayMode(com.android.purebilibili.feature.video.player.PlayMode.SEQUENTIAL)
                                                                }

                                                                val target = resolveWatchLaterPlaybackTargetOrDefault(
                                                                    items = displayedItems,
                                                                    bvid = item.bvid,
                                                                    fallbackCid = item.cid
                                                                )
                                                                onVideoClick(target.bvid, target.cid, target.resumePositionMs)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        if (!alignRows) {
                                            itemsIndexed(
                                                displayedItems,
                                                key = { index, _ -> renderKeys[index] },
                                                contentType = { _, _ -> "watch_later_video" },
                                            ) { index, _ ->
                                                renderCard(index, videoListItemModifier(enabled = homeSettings.cardAnimationEnabled))
                                            }
                                        } else {
                                            alignedVideoRows(
                                                itemKeys = renderKeys,
                                                columns = columns,
                                                keyPrefix = "watch_later_row_",
                                                contentType = "watch_later_row",
                                                horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
                                                rowModifier = { videoListItemModifier(enabled = homeSettings.cardAnimationEnabled) },
                                                content = renderCard,
                                            )
                                        }
                                        if (state.loadMoreError != null) {
                                            item(
                                                key = "watch_later_load_more_error",
                                                span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine,
                                            ) {
                                                ListLoadError(
                                                    message = stringResource(R.string.pm_lst_load_more_err, state.loadMoreError),
                                                    onRetry = viewModel::retryLoadMore,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(AppSpacingTokens.Medium),
                                                )
                                            }
                                        }
                                    }
                                    }
                                }
                            }
                        }
                    } // 每个筛选的内容
                } // 后台页暂停视觉任务
            }
            val shouldShowWatchLaterBackToTop by remember(gridState) {
                derivedStateOf {
                    shouldShowCommonListBackToTop(
                        firstVisibleItemIndex = gridState.firstVisibleItemIndex,
                        firstVisibleItemScrollOffset = gridState.firstVisibleItemScrollOffset,
                    )
                }
            }
            AppLiquidGlassBackToTopButton(
                visible = !isBatchMode && rememberBackToTopButtonEnabled() && shouldShowWatchLaterBackToTop,
                statusBarCanScroll = { isCurrentPage && !isBatchMode && gridState.canScrollBackward },
                onClick = { interactionScope.launch { scrollWatchLaterToTop() } },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = AppSpacingTokens.Large + AppSpacingTokens.ExtraSmall,
                        bottom = bottomContentPadding + AppSpacingTokens.Medium,
                    ),
                backdrop = watchLaterChromeBackdrop,
            )
            GridPinchColumnHudPill(
                visible = pinchPillVisible,
                columns = pinchListColumns,
                backdrop = watchLaterChromeBackdrop,
                modifier = Modifier.align(Alignment.Center),
            )

            if (isBatchMode) {
                AppFloatingToolbar(
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(start = 12.dp, end = 12.dp, bottom = bottomOverlayPadding + 12.dp),
                ) {
                    batchActions()
                }
            }

        }
    }

    if (showMealtimeGacha && state.items.isNotEmpty()) {
        val gachaCandidates = remember(state.items) {
            state.items.mapNotNull { it.toMealtimeGachaCandidate() }
        }
        MealtimeGachaSheet(
            candidates = gachaCandidates,
            sourceLabel = stringResource(R.string.w13_wl_title),
            onPlay = { picked ->
                onVideoClick(picked.bvid, picked.cid, 0L)
            },
            onDismiss = { showMealtimeGacha = false },
        )
    }

    if (showBatchDeleteConfirm) {
        AppAlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            title = { AppText(stringResource(R.string.w13_wl_batch_delete)) },
            text = { AppText(stringResource(R.string.w13_wl_batch_delete_confirm_fmt, selectedBvids.size)) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        val aidList = state.items
                            .filter { it.bvid in selectedBvids }
                            .map { it.id }
                        viewModel.deleteItems(aidList)
                        selectedBvids = emptySet()
                        isBatchMode = false
                        showBatchDeleteConfirm = false
                    }
                ) {
                    AppText(stringResource(R.string.w13_delete))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showBatchDeleteConfirm = false }) {
                    AppText(stringResource(R.string.w13_cancel))
                }
            }
        )
    }

    if (showDestinationDialog) {
        WatchLaterDestinationDialog(
            identity = accountIdentity,
            folders = state.favoriteFolders,
            onDismiss = { showDestinationDialog = false },
            onDestinationSaved = { savedId -> watchLaterRedirectFolderId = savedId },
        )
    }

    pendingTransferCopy?.let { copy ->
        TargetFavoriteFolderPickerDialog(
            title = stringResource(if (copy) R.string.w13_wl_copy_to_folder else R.string.w13_wl_move_to_folder),
            folders = state.favoriteFolders,
            isLoading = state.isTransferLoading,
            selectedFolderId = selectedTransferFolderId,
            onSelectFolderId = { selectedTransferFolderId = it },
            onConfirm = { folderId ->
                val aids = state.items
                    .filter { it.bvid in selectedBvids }
                    .map { it.aid }
                    .filter { it > 0L }
                    .toSet()
                viewModel.copyOrMoveToFavorite(aids, folderId, copy)
                pendingTransferCopy = null
                selectedBvids = emptySet()
                isBatchMode = false
            },
            onDismiss = { pendingTransferCopy = null },
            confirmEnabled = !state.isTransferLoading,
        )
    }

    pendingManagementAction?.let { action ->
        val affectedCount = remember(action, state.items) {
            state.items.size - resolveWatchLaterItemsAfterManagementAction(
                items = state.items,
                action = action
            ).size
        }
        AppAlertDialog(
            onDismissRequest = { pendingManagementAction = null },
            title = {
                AppText(
                    when (action) {
                        WatchLaterManagementAction.CLEAR_INVALID -> stringResource(R.string.w13_wl_clear_invalid)
                        WatchLaterManagementAction.CLEAR_VIEWED -> stringResource(R.string.w13_wl_clear_viewed)
                        WatchLaterManagementAction.CLEAR_ALL -> stringResource(R.string.w13_wl_clear_all)
                    }
                )
            },
            text = { AppText(resolveWatchLaterManagementConfirmText(action, affectedCount)) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        viewModel.runManagementAction(action)
                        pendingManagementAction = null
                    }
                ) {
                    AppText(stringResource(R.string.w13_confirm))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingManagementAction = null }) {
                    AppText(stringResource(R.string.w13_cancel))
                }
            }
        )
    }

    FeedBatchDownloadModalHost(
        request = watchLaterBatchDownloadRequest,
        dialogTitle = stringResource(R.string.w13_wl_title),
        onDismissRequest = { watchLaterBatchDownloadRequest = null },
        onCompleted = { completed ->
            if (isBatchMode) {
                selectedBvids = emptySet()
                isBatchMode = false
            }
            if (completed.failures.isNotEmpty()) {
                watchLaterBatchDownloadReport = completed
            } else {
                AppStatusPillBus.showOrToast(
                    context,
                    summarizeBatchDownloadQueueResult(completed.result),
                )
            }
        },
    )

    watchLaterBatchDownloadReport?.let { completed ->
        BatchDownloadReportDialog(
            report = completed,
            onDismiss = { watchLaterBatchDownloadReport = null },
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun WatchLaterVideoCard(
    item: VideoItem,
    modifier: Modifier = Modifier,
    stacked: Boolean = false,
    compactStatsOnCover: Boolean = false,
    enabled: Boolean = true,
    isBatchMode: Boolean,
    isSelected: Boolean,
    transitionEnabled: Boolean,
    onLongClick: () -> Unit,
    onRemove: () -> Unit,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val (view, danmaku) = item.resolvePlaybackCounts()
    val playText = view?.let { LocalizedFormatUtils.formatStat(context, it) }.orEmpty()
    val danmakuText = danmaku?.let { LocalizedFormatUtils.formatStat(context, it) }.orEmpty()
    val statPlacement = resolvePersonalCardPlaybackStatPlacement(
        enabled = (view != null || danmaku != null) &&
            !LocalAppThemeConfig.current.focusViewingHideStatsEnabled,
        compactOnCover = compactStatsOnCover,
    )
    val coverStatStyle = feedContentTypography().coverBadge.merge(
        TextStyle(shadow = resolveVideoCardCoverOverlayTextShadow()),
    )
    val progressState = com.android.purebilibili.data.model.resolveWatchLaterDisplayProgressState(item)
    val durationText = if (progressState.progressSec == -1) {
        stringResource(R.string.w13_wl_watched)
    } else {
        formatDuration(item.duration)
    }
    val sponsorStatusLabel = rememberSponsorFeedBadgeLabel(item.bvid)
    val cardShellShape = AppShapes.container(ContainerLevel.Card)
    val transition = rememberPersonalCardVideoTransition(
        bvid = item.bvid,
        transitionEnabled = transitionEnabled,
        clipShape = cardShellShape,
        stacked = stacked,
    )
    val stationaryCoverUrl = remember(item.pic) { fixCoverUrl(item.pic) }
    val stationaryCoverRequest = remember(stationaryCoverUrl) {
        ImageRequest.Builder(context)
            .data(stationaryCoverUrl)
            .crossfade(false)
            .memoryCacheKey(stationaryCoverUrl)
            .diskCacheKey(stationaryCoverUrl)
            .build()
    }
    val cardCornerRadiusDp = AppShapes.containerCornerDp(ContainerLevel.Card).value.toInt()
    val cardClick = watchLaterCardClick@{
        if (isBatchMode) {
            onClick()
            return@watchLaterCardClick
        }
        transition.recordPosition(
            bvid = item.bvid,
            stacked = stacked,
            sourceCornerDp = cardCornerRadiusDp,
            chrome = VideoCardSourceChromeSnapshot(
                title = item.title,
                ownerName = item.owner.name.ifBlank { context.getString(R.string.w13_unknown_up) },
                ownerFaceUrl = item.owner.face,
                viewText = playText,
                danmakuText = danmakuText,
                durationText = durationText,
                infoPresentation = com.android.purebilibili.core.ui.transition
                    .resolveVideoCardSourceInfoPresentation(
                        publishTimeText = "",
                        showStatsInInfo = statPlacement == PersonalCardPlaybackStatPlacement.INFO,
                        showOverflowMenu = false,
                    ),
                coverPresentation = VideoCardSourceCoverPresentation(
                    showStatsOnCover = statPlacement == PersonalCardPlaybackStatPlacement.COVER,
                    usePersonalCoverMetadata = true,
                    keepStatsAtBottom = stacked,
                    showDurationOnCover = true,
                    showHistoryProgressBar = progressState.showProgressBar,
                    historyProgressFraction = progressState.progressFraction,
                ),
                coverUrl = stationaryCoverUrl,
                coverCacheKey = stationaryCoverUrl,
            ),
            onClick = onClick,
        )
    }

    PersonalMediaCardFrame(
        stacked = stacked,
        stackedSupportingContentAtBottom = stacked &&
            !com.android.purebilibili.core.ui.LocalFullVideoCardContentVisible.current,
        horizontalCoverMaxWidthDp = com.android.purebilibili.feature.home.components.cards.WIDE_LIST_COVER_MAX_WIDTH_DP,
        enabled = enabled,
        coverModifier = transition.bounds.coverModifier,
        selected = isSelected,
        modifier = modifier
            .then(transition.shellModifier)
            .then(transition.bounds.cardModifier),
        nativeSnapshotModifier = transition.nativeCardSnapshot.modifier,
        coverOverlayModifier = transition.nativeCardSnapshot.coverOverlayModifier,
        headlineContent = {
            AppText(
                text = item.title,
                style = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography().title,
                maxLines = videoCardTitleMaxLines(),
                overflow = videoCardTitleOverflow(),
                color = AppContentColors.primaryText(),
            )
        },
        overlineContent = item.contentType.takeIf(String::isNotBlank)?.let { badges ->
            {
                AppText(
                    badges,
                    style = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography().statistic,
                    color = AppContentColors.accent(),
                    overflow = TextOverflow.Visible,
                )
            }
        },
        supportingContent = {
            Column(
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
            ) {
                UpBadgeName(
                    name = item.owner.name,
                    nameStyle = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography().author,
                    nameColor = AppContentColors.secondaryText(),
                    spacing = 2.dp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                    leadingContent = if (
                        LocalUpBadgeVisibility.current.showAvatars && item.owner.face.isNotBlank()
                    ) {
                        { WatchLaterOwnerFace(item.owner.face) }
                    } else {
                        null
                    },
                )
                if (statPlacement == PersonalCardPlaybackStatPlacement.INFO) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HorizontalVideoStatRow(
                            playText = playText,
                            danmakuText = danmakuText,
                            modifier = Modifier.weight(1f),
                        )
                        if (!isBatchMode) {
                            AppIconButton(
                                onClick = onRemove,
                                enabled = enabled,
                                modifier = Modifier.size(44.dp),
                            ) {
                                AppIcon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.w13_wl_remove_item_cd),
                                    modifier = Modifier.size(18.dp),
                                    tint = AppContentColors.secondaryText(),
                                )
                            }
                        }
                    }
                }
            }
        },
        trailingContent = if (!isBatchMode && statPlacement != PersonalCardPlaybackStatPlacement.INFO) {
            {
                AppIconButton(
                    onClick = onRemove,
                    enabled = enabled,
                    modifier = Modifier.size(44.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.w13_wl_remove_item_cd),
                        modifier = Modifier.size(18.dp),
                        tint = AppContentColors.secondaryText(),
                    )
                }
            }
        } else null,
        coverContent = {
            PageAwareAsyncImage(
                dimInDarkTheme = true,
                model = stationaryCoverRequest,
                contentDescription = item.title,
                contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(
                    com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
                ),
                modifier = Modifier.fillMaxSize(),
            )
        },
        coverOverlayContent = {
            PersonalCardCoverBottomScrim()
            VideoStatusBadges(
                labels = item.statusLabels + listOfNotNull(sponsorStatusLabel),
                modifier = Modifier.align(Alignment.TopEnd).padding(AppSpacingTokens.ExtraSmall),
            )
            PersonalVideoCardCoverMetadata(
                playText = playText.takeIf { statPlacement == PersonalCardPlaybackStatPlacement.COVER }.orEmpty(),
                danmakuText = danmakuText.takeIf { statPlacement == PersonalCardPlaybackStatPlacement.COVER }.orEmpty(),
                textStyle = coverStatStyle,
                keepStatsAtBottom = stacked,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(AppSpacingTokens.ExtraSmall),
            ) {
                VideoCardCoverDurationText(text = durationText)
            }
            if (progressState.showProgressBar) {
                AppLinearProgressIndicator(
                    progress = { progressState.progressFraction },
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                    color = AppContentColors.accent(),
                    trackColor = Color.Transparent,
                )
            }
            com.android.purebilibili.feature.personal.PersonalCardSelectMask(selected = isSelected)
        },
        onClick = cardClick,
        onLongClick = onLongClick,
    )
}

@Composable
private fun WatchLaterOwnerFace(faceUrl: String) {
    val context = LocalContext.current
    val request = remember(faceUrl) {
        ImageRequest.Builder(context)
            .data(FormatUtils.fixImageUrl(faceUrl))
            .crossfade(false)
            .build()
    }
    PageAwareAsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}
