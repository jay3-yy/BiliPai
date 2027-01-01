package com.android.purebilibili.feature.list

import com.android.purebilibili.feature.home.alignedVideoRows
import com.android.purebilibili.core.ui.components.appActionWithFeedback

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.CompatibleStaggeredGridStateSaver
import com.android.purebilibili.core.ui.createCompatibleStaggeredGridState

import android.app.Application
import androidx.compose.foundation.ExperimentalFoundationApi
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import com.android.purebilibili.core.ui.components.AppLazyVerticalStaggeredGrid as LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import com.android.purebilibili.core.ui.components.AppFloatingToolbar
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppAssistChip
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppGlassMenuAnchor
import com.android.purebilibili.core.ui.components.AppSnackbarHost
import com.android.purebilibili.core.ui.rememberAppMoreIcon
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.FavoritePgcStatus
import com.android.purebilibili.data.model.response.FavoriteSection
import com.android.purebilibili.data.repository.BangumiRepository
import com.android.purebilibili.data.repository.FavoriteCategoryItem
import com.android.purebilibili.data.repository.FavoriteCategoryPage
import com.android.purebilibili.data.repository.PersonalFavoriteRepository
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.MediaContrastPalette
import com.android.purebilibili.core.ui.skeleton.ContentSkeletonBlock
import com.android.purebilibili.core.ui.skeleton.rememberContentSkeletonBlockColor
import com.android.purebilibili.core.ui.skeleton.rememberSkeletonSweepState
import com.android.purebilibili.feature.personal.PERSONAL_LIST_POSTER_ASPECT_RATIO
import com.android.purebilibili.feature.personal.PersonalCardCoverTopScrim
import com.android.purebilibili.feature.personal.PersonalMediaCardFrame
import com.android.purebilibili.feature.personal.PersonalMediaCardSkeleton
import com.android.purebilibili.core.coroutines.AccountScopedRequests
import com.android.purebilibili.core.store.TokenManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString

@androidx.compose.runtime.Immutable
data class FavoriteCategoryUiState(
    val section: FavoriteSection = FavoriteSection.BANGUMI,
    val items: ImmutableList<FavoriteCategoryItem> = persistentListOf(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val page: Int = 0,
    val hasMore: Boolean = false,
    val pgcStatus: FavoritePgcStatus = FavoritePgcStatus.WATCHING,
    val publishedNotes: Boolean = false,
    val selectedIds: ImmutableSet<Long> = persistentSetOf(),
    val isSelectingPgc: Boolean = false,
    val isUpdatingPgc: Boolean = false,
) {
    val isPgc: Boolean get() = section == FavoriteSection.BANGUMI || section == FavoriteSection.CINEMA
    val isSelecting: Boolean get() = isSelectingPgc || selectedIds.isNotEmpty()
}

class FavoriteCategoryViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(FavoriteCategoryUiState(isLoading = true))
    val uiState = _uiState.asStateFlow()
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages = _messages.asSharedFlow()
    private val accountRequests = AccountScopedRequests(viewModelScope)
    private var hasSelectedSection = false
    private var loadGeneration = 0L
    private var loadJob: Job? = null
    private val pgcLists = mutableMapOf<FavoritePgcStatus, FavoriteCategoryUiState>()
    // Moving or removing entries shifts server page boundaries, even when the loaded cards stay visible.
    private val pgcListsWithShiftedPages = mutableSetOf<FavoritePgcStatus>()

    init {
        accountRequests.observe {
            loadGeneration += 1L
            pgcLists.clear()
            pgcListsWithShiftedPages.clear()
            _uiState.update { FavoriteCategoryUiState(section = it.section) }
            if (hasSelectedSection) load(reset = true)
        }
    }

    fun selectSection(section: FavoriteSection) {
        val current = _uiState.value
        if (hasSelectedSection && current.section == section && (current.isPgc || current.items.isNotEmpty())) return
        hasSelectedSection = true
        pgcLists.clear()
        pgcListsWithShiftedPages.clear()
        _uiState.update {
            FavoriteCategoryUiState(
                section = section,
                pgcStatus = it.pgcStatus,
                publishedNotes = it.publishedNotes,
                isLoading = true,
            )
        }
        load(reset = true)
    }

    fun selectPgcStatus(status: FavoritePgcStatus) {
        val state = _uiState.value
        if (state.pgcStatus == status || state.isUpdatingPgc) return
        loadJob?.cancel()
        loadGeneration++
        if (state.page > 0) {
            pgcLists[state.pgcStatus] = state.copy(
                isLoadingMore = false,
                isRefreshing = false,
                selectedIds = persistentSetOf(),
                isSelectingPgc = false,
            )
        }
        val cached = pgcLists.remove(status)
        _uiState.value = cached ?: FavoriteCategoryUiState(section = state.section, pgcStatus = status)
        when {
            cached == null -> load(reset = true)
            cached.items.isEmpty() && cached.hasMore -> loadMore()
        }
    }

    fun selectPublishedNotes(published: Boolean) {
        if (_uiState.value.publishedNotes == published) return
        _uiState.update { it.copy(publishedNotes = published, selectedIds = persistentSetOf()) }
        load(reset = true)
    }

    fun retry() {
        if (!_uiState.value.isUpdatingPgc) load(reset = true)
    }

    fun refreshPgc() {
        val state = _uiState.value
        if (state.isLoading || state.isRefreshing || state.isUpdatingPgc) return
        load(reset = true, refresh = true)
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.hasMore || state.isLoading || state.isLoadingMore || state.isRefreshing || state.isUpdatingPgc) return
        load(reset = false)
    }

    fun toggleSelection(id: Long) {
        if (id <= 0L || _uiState.value.isUpdatingPgc) return
        _uiState.update { state ->
            state.copy(
                selectedIds = (if (id in state.selectedIds) state.selectedIds - id else state.selectedIds + id).toImmutableSet(),
                isSelectingPgc = state.isPgc,
            )
        }
    }

    fun toggleAllPgcSelection(visibleIds: Set<Long>) {
        if (_uiState.value.isUpdatingPgc) return
        _uiState.update { state ->
            state.copy(
                selectedIds = (if (state.selectedIds.containsAll(visibleIds)) {
                    state.selectedIds - visibleIds
                } else state.selectedIds + visibleIds).toImmutableSet(),
            )
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = persistentSetOf(), isSelectingPgc = false) }
    }

    fun remove(item: FavoriteCategoryItem) {
        if (_uiState.value.isPgc) {
            val shortLabel = if (item.section == FavoriteSection.CINEMA) localizedString(R.string.w13_follow_show, "追剧") else localizedString(R.string.w13_follow_anime, "追番")
            updatePgc(
                ids = setOf(item.id),
                successMessage = if (item.section == FavoriteSection.CINEMA) localizedString(R.string.w13_unfollowed_show, "已取消追剧") else localizedString(R.string.w13_unfollowed_anime, "已取消追番"),
                request = { BangumiRepository.unfollowBangumi(item.id) },
            )
            return
        }
        val generation = loadGeneration
        val identity = accountRequests.identity
        accountRequests.launch {
            val state = _uiState.value
            val result = PersonalFavoriteRepository.remove(item, state.publishedNotes)
            ensureActive()
            if (!accountRequests.isCurrent(identity) || generation != loadGeneration) return@launch
            if (result.isSuccess) {
                _uiState.update { it.copy(items = it.items.filterNot { candidate -> candidate.id == item.id }.toImmutableList()) }
            } else {
                val message = result.exceptionOrNull()?.message ?: localizedString(R.string.w13_remove_failed, "移除失败")
                _messages.tryEmit(message)
            }
        }
    }

    fun removeSelected() {
        val state = _uiState.value
        if (state.selectedIds.isEmpty()) return
        val generation = loadGeneration
        val identity = accountRequests.identity
        accountRequests.launch {
            val selected = state.items.filter { it.id in state.selectedIds }
            val succeededIds = mutableSetOf<Long>()
            for (item in selected) {
                ensureActive()
                if (!accountRequests.isCurrent(identity)) return@launch
                val res = when (item.section) {
                    FavoriteSection.BANGUMI, FavoriteSection.CINEMA ->
                        BangumiRepository.unfollowBangumi(item.id).map { Unit }
                    else -> PersonalFavoriteRepository.remove(item, state.publishedNotes)
                }
                if (res.isSuccess) succeededIds.add(item.id)
            }
            ensureActive()
            if (!accountRequests.isCurrent(identity) || generation != loadGeneration) return@launch
            val failures = selected.size - succeededIds.size
            if (failures == 0) {
                _uiState.update {
                    it.copy(
                        items = it.items.filterNot { item -> item.id in succeededIds }.toImmutableList(),
                        selectedIds = persistentSetOf(),
                    )
                }
            } else {
                if (succeededIds.isNotEmpty()) {
                    _uiState.update {
                        it.copy(
                            items = it.items.filterNot { item -> item.id in succeededIds }.toImmutableList(),
                            selectedIds = (it.selectedIds - succeededIds).toImmutableSet(),
                        )
                    }
                }
                _messages.tryEmit(
                    localizedString(
                        R.string.w13_partial_remove_failed_fmt,
                        "部分内容移除失败：${succeededIds.size}/${selected.size}",
                        succeededIds.size,
                        selected.size,
                    )
                )
            }
        }
    }

    fun updateSelectedPgcStatus(status: FavoritePgcStatus) {
        val state = _uiState.value
        if (status == state.pgcStatus) return
        updatePgc(state.selectedIds, localizedString(R.string.w13_marked_as_fmt, "已标记为${status.label}", localizedPgcStatus(status)), targetStatus = status) {
            BangumiRepository.updateBangumiFollowStatuses(state.selectedIds, status.value)
        }
    }

    fun updatePgcStatus(item: FavoriteCategoryItem, status: FavoritePgcStatus) {
        if (status == _uiState.value.pgcStatus) return
        updatePgc(setOf(item.id), localizedString(R.string.w13_marked_as_fmt, "已标记为${status.label}", localizedPgcStatus(status)), targetStatus = status) {
            BangumiRepository.updateBangumiFollowStatus(item.id, status.value)
        }
    }

    private fun updatePgc(
        ids: Set<Long>,
        successMessage: String,
        targetStatus: FavoritePgcStatus? = null,
        request: suspend () -> Result<*>,
    ) {
        val state = _uiState.value
        if (ids.isEmpty() || !state.isPgc || state.isUpdatingPgc) return
        val identity = accountRequests.identity
        _uiState.update { it.copy(isUpdatingPgc = true) }
        accountRequests.launch {
            val result = try {
                request()
            } catch (e: CancellationException) {
                if (accountRequests.isCurrent(identity)) {
                    _uiState.update { current -> current.copy(isUpdatingPgc = false) }
                }
                throw e
            }
            ensureActive()
            if (!accountRequests.isCurrent(identity)) return@launch
            result.fold(
                onSuccess = {
                    loadJob?.cancel()
                    loadGeneration++
                    val movedItems = state.items.filter { it.id in ids }
                    val target = targetStatus?.let(pgcLists::get)
                    if (target != null) {
                        pgcLists[target.pgcStatus] = target.copy(
                            items = (movedItems + target.items.filterNot { it.id in ids }).toImmutableList(),
                            error = null,
                        )
                        if (target.hasMore) pgcListsWithShiftedPages.add(target.pgcStatus)
                    }
                    val currentSnapshot = _uiState.value
                    if (currentSnapshot.hasMore) pgcListsWithShiftedPages.add(currentSnapshot.pgcStatus)
                    _uiState.update { latest ->
                        val remaining = latest.items.filterNot { it.id in ids }.toImmutableList()
                        latest.copy(
                            items = remaining,
                            isLoading = false,
                            isLoadingMore = false,
                            isRefreshing = false,
                            error = null,
                            selectedIds = persistentSetOf(),
                            isSelectingPgc = false,
                            isUpdatingPgc = false,
                        )
                    }
                    val after = _uiState.value
                    if (after.items.isEmpty() && after.hasMore) loadMore()
                    _messages.emit(successMessage)
                },
                onFailure = {
                    if (it is CancellationException) throw it
                    _uiState.update { current -> current.copy(isUpdatingPgc = false) }
                    _messages.emit(it.message ?: localizedString(R.string.w13_update_status_failed, "更新状态失败"))
                },
            )
        }
    }

    private fun load(reset: Boolean, refresh: Boolean = false) {
        if (TokenManager.sessDataCache.isNullOrEmpty()) {
            _uiState.update { FavoriteCategoryUiState(section = it.section) }
            return
        }
        loadJob?.cancel()
        val generation = ++loadGeneration
        val identity = accountRequests.identity
        val requestState = _uiState.value
        val requestPage = if (reset) 1 else requestState.page + 1
        val rebase = !reset && requestState.isPgc && requestState.pgcStatus in pgcListsWithShiftedPages
        _uiState.update {
            if (reset) it.copy(
                items = if (refresh) it.items else persistentListOf(),
                selectedIds = persistentSetOf(),
                isSelectingPgc = false,
                isLoading = !refresh,
                isLoadingMore = false,
                isRefreshing = refresh,
                error = null,
                page = if (refresh) it.page else 0,
                hasMore = if (refresh) it.hasMore else false,
            )
            else it.copy(isLoadingMore = true, error = null)
        }
        loadJob = accountRequests.launch {
            val result = when (requestState.section) {
                FavoriteSection.BANGUMI, FavoriteSection.CINEMA -> if (rebase) {
                    reloadPgcPages(requestState.section, requestState.pgcStatus, requestPage)
                } else {
                    loadPgc(requestState.section, requestState.pgcStatus, requestPage)
                }
                FavoriteSection.ARTICLE -> PersonalFavoriteRepository.getArticles(requestPage)
                FavoriteSection.NOTE -> PersonalFavoriteRepository.getNotes(requestPage, requestState.publishedNotes)
                FavoriteSection.TOPIC -> PersonalFavoriteRepository.getTopics(requestPage)
                FavoriteSection.COURSE -> PersonalFavoriteRepository.getCourses(requestPage)
                FavoriteSection.VIDEO -> Result.success(
                    FavoriteCategoryPage(emptyList(), false)
                )
            }
            ensureActive()
            if (!accountRequests.isCurrent(identity) || generation != loadGeneration) return@launch
            result.fold(
                onSuccess = { page ->
                    if (reset || rebase) pgcListsWithShiftedPages.remove(requestState.pgcStatus)
                    _uiState.update { current ->
                        current.copy(
                            items = (if (reset || rebase) page.items
                            else (current.items + page.items).distinctBy { it.id }).toImmutableList(),
                            isLoading = false,
                            isLoadingMore = false,
                            isRefreshing = false,
                            page = requestPage,
                            hasMore = page.hasMore,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            isRefreshing = false,
                            error = if (refresh && it.items.isNotEmpty()) null else error.message ?: localizedString(R.string.w13_load_failed, "加载失败"),
                        )
                    }
                    if (refresh && _uiState.value.items.isNotEmpty()) {
                        _messages.emit(error.message ?: localizedString(R.string.w13_refresh_failed, "刷新失败"))
                    }
                },
            )
        }
    }

    private suspend fun reloadPgcPages(
        section: FavoriteSection,
        status: FavoritePgcStatus,
        lastPage: Int,
    ): Result<FavoriteCategoryPage> {
        val items = mutableListOf<FavoriteCategoryItem>()
        var hasMore = true
        for (page in 1..lastPage) {
            val response = loadPgc(section, status, page).getOrElse { return Result.failure(it) }
            items += response.items
            hasMore = response.hasMore
            if (!hasMore) break
        }
        return Result.success(FavoriteCategoryPage(items.distinctBy { it.id }, hasMore))
    }

    private suspend fun loadPgc(
        section: FavoriteSection,
        status: FavoritePgcStatus,
        page: Int,
    ): Result<FavoriteCategoryPage> {
        val pageSize = 30
        return BangumiRepository.getMyFollowBangumi(
            type = if (section == FavoriteSection.CINEMA) 2 else 1,
            followStatus = status.value,
            page = page,
            pageSize = pageSize,
        ).map { data ->
            val items = data.list.orEmpty()
                .map { pgc ->
                    FavoriteCategoryItem(
                        id = pgc.seasonId,
                        title = pgc.title,
                        subtitle = pgc.progress.ifBlank { pgc.evaluate },
                        cover = pgc.cover,
                        url = pgc.url,
                        badge = listOf(pgc.badge, pgc.newEp?.indexShow.orEmpty())
                            .filter(String::isNotBlank)
                            .joinToString(" · "),
                        section = section,
                    )
                }
            FavoriteCategoryPage(
                items = items,
                hasMore = data.hasNextPage(page),
            )
        }
    }
}

private val FavoritePgcGridStatesSaver: Saver<MutableMap<String, LazyStaggeredGridState>, Any> = mapSaver(
    save = { states ->
        states.mapValues { (_, state) ->
            with(CompatibleStaggeredGridStateSaver) { save(state) }
        }
    },
    restore = { saved ->
        saved.mapNotNull { (name, value) ->
            value?.let(CompatibleStaggeredGridStateSaver::restore)?.let { name to it }
        }.toMap(mutableMapOf())
    },
)

@Composable
internal fun rememberFavoritePgcGridState(
    section: FavoriteSection,
    status: FavoritePgcStatus,
    accountMid: Long?,
    accountGeneration: Long,
): LazyStaggeredGridState? {
    val states = key(accountMid, accountGeneration) {
        rememberSaveable(saver = FavoritePgcGridStatesSaver) { mutableMapOf() }
    }
    return when (section) {
        FavoriteSection.BANGUMI, FavoriteSection.CINEMA ->
            states.getOrPut("${section.name}:${status.name}") { createCompatibleStaggeredGridState() }
        else -> null
    }
}

@Composable
internal fun FavoriteCategoryRoute(
    state: FavoriteCategoryUiState,
    viewModel: FavoriteCategoryViewModel,
    pageActive: Boolean,
    query: String,
    contentPadding: androidx.compose.foundation.layout.PaddingValues,
    onBangumiClick: (Long) -> Unit,
    onArticleClick: (Long, String) -> Unit,
    onTopicClick: (Long) -> Unit,
    onWebClick: (String, String) -> Unit,
    onCheeseClick: ((Long) -> Unit)? = null,
    gridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState =
        com.android.purebilibili.core.ui.rememberCompatibleStaggeredGridState(),
) {
    val snackbarHostState = remember(viewModel) { SnackbarHostState() }
    val bulletinController = com.android.purebilibili.core.ui.components.LocalAppBulletinController.current
    LaunchedEffect(viewModel, state.section) { viewModel.selectSection(state.section) }
    LaunchedEffect(viewModel, pageActive, bulletinController) {
        if (pageActive) {
            viewModel.messages.collect { message ->
                if (bulletinController != null) {
                    bulletinController.show(message = message)
                } else {
                    snackbarHostState.showSnackbar(message)
                }
            }
        }
    }
    FavoriteCategoryContent(
        state = state,
        snackbarHostState = snackbarHostState,
        pageActive = pageActive,
        query = query,
        contentPadding = contentPadding,
        gridState = gridState,
        onRetry = viewModel::retry,
        onRefreshPgc = viewModel::refreshPgc,
        onLoadMore = viewModel::loadMore,
        onToggleSelection = viewModel::toggleSelection,
        onClearSelection = viewModel::clearSelection,
        onToggleAllPgcSelection = viewModel::toggleAllPgcSelection,
        onRemoveSelected = viewModel::removeSelected,
        onUpdateSelectedPgcStatus = viewModel::updateSelectedPgcStatus,
        onRemove = viewModel::remove,
        onUpdatePgcStatus = viewModel::updatePgcStatus,
        onBangumiClick = onBangumiClick,
        onArticleClick = onArticleClick,
        onTopicClick = onTopicClick,
        onWebClick = onWebClick,
        onCheeseClick = onCheeseClick,
    )
}

@Composable
private fun FavoriteCategoryContent(
    state: FavoriteCategoryUiState,
    snackbarHostState: SnackbarHostState,
    pageActive: Boolean,
    query: String,
    contentPadding: androidx.compose.foundation.layout.PaddingValues,
    gridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState,
    onRetry: () -> Unit,
    onRefreshPgc: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleSelection: (Long) -> Unit,
    onClearSelection: () -> Unit,
    onToggleAllPgcSelection: (Set<Long>) -> Unit,
    onRemoveSelected: () -> Unit,
    onUpdateSelectedPgcStatus: (FavoritePgcStatus) -> Unit,
    onRemove: (FavoriteCategoryItem) -> Unit,
    onUpdatePgcStatus: (FavoriteCategoryItem, FavoritePgcStatus) -> Unit,
    onBangumiClick: (Long) -> Unit,
    onArticleClick: (Long, String) -> Unit,
    onTopicClick: (Long) -> Unit,
    onWebClick: (String, String) -> Unit,
    onCheeseClick: ((Long) -> Unit)? = null,
) {
    val visibleItems = remember(state.items, query) {
        if (query.isBlank()) {
            state.items
        } else {
            state.items.filter { item ->
                item.title.contains(query, ignoreCase = true) ||
                    item.subtitle.contains(query, ignoreCase = true)
            }.toImmutableList()
        }
    }
    var pendingRemoveItem by remember(state.section) { mutableStateOf<FavoriteCategoryItem?>(null) }
    var showBatchRemoveConfirm by remember(state.section) { mutableStateOf(false) }

    LaunchedEffect(
        pageActive,
        query,
        state.items.size,
        visibleItems.size,
        state.hasMore,
        state.isLoading,
        state.isLoadingMore,
        state.isRefreshing,
        state.error,
    ) {
        if (
            pageActive &&
            query.isNotBlank() &&
            visibleItems.isEmpty() &&
            state.hasMore &&
            !state.isLoading &&
            !state.isLoadingMore &&
            !state.isRefreshing &&
            state.error == null
        ) {
            onLoadMore()
        }
    }

    val headerInset = contentPadding.calculateTopPadding()
    Box(modifier = Modifier.fillMaxSize()) {
        AdaptivePullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefreshPgc,
            enabled = pageActive && !state.isUpdatingPgc,
            indicatorTopInset = headerInset,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                (state.isLoading || state.isLoadingMore) && state.items.isEmpty() -> FavoriteCategoryLoadingSkeleton(
                    section = state.section,
                    topPadding = headerInset,
                    bottomPadding = contentPadding.calculateBottomPadding(),
                )
                state.error != null && state.items.isEmpty() -> Column(
                    Modifier.fillMaxSize().padding(top = headerInset),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    AppText(state.error, color = AppContentColors.error())
                    AppButton(onClick = onRetry) { AppText(stringResource(R.string.w13_retry)) }
                }
                visibleItems.isEmpty() -> Box(
                    Modifier.fillMaxSize().padding(top = headerInset),
                    contentAlignment = Alignment.Center,
                ) {
                    AppText(
                        if (query.isBlank()) stringResource(R.string.w13_no_section_fav_fmt, localizedFavoriteSectionLabel(state.section)) else stringResource(R.string.w13_no_matching_content),
                        color = AppContentColors.secondaryText(),
                    )
                }
                else -> FavoriteCategoryGrid(
                    state = state,
                    items = visibleItems,
                    gridState = gridState,
                    topPadding = headerInset,
                    bottomPadding = contentPadding.calculateBottomPadding() +
                        if (state.isSelecting) 80.dp else 0.dp,
                    pageActive = pageActive,
                    onLoadMore = onLoadMore,
                    onToggleSelection = onToggleSelection,
                    onRemove = { item -> pendingRemoveItem = item },
                    onUpdatePgcStatus = onUpdatePgcStatus,
                    onBangumiClick = onBangumiClick,
                    onArticleClick = onArticleClick,
                    onTopicClick = onTopicClick,
                    onWebClick = onWebClick,
                    onCheeseClick = onCheeseClick,
                )
            }
        }
        if (state.isSelecting) {
            val visibleIds = remember(visibleItems) { visibleItems.mapTo(mutableSetOf()) { it.id } }
            val otherPgcStatuses = remember(state.pgcStatus) {
                FavoritePgcStatus.entries.filter { it != state.pgcStatus }
            }
            AppFloatingToolbar(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(start = 12.dp, end = 12.dp, bottom = contentPadding.calculateBottomPadding() + 12.dp),
            ) {
                if (state.isPgc) {
                    val allSelected = visibleIds.isNotEmpty() && state.selectedIds.containsAll(visibleIds)
                    AppTextButton(
                        onClick = { onToggleAllPgcSelection(visibleIds) },
                        enabled = !state.isUpdatingPgc && visibleIds.isNotEmpty(),
                    ) {
                        AppText(stringResource(if (allSelected) R.string.w13_deselect_all else R.string.w13_select_all))
                    }
                    otherPgcStatuses.forEach { status ->
                        AppTextButton(
                            onClick = { onUpdateSelectedPgcStatus(status) },
                            enabled = !state.isUpdatingPgc && state.selectedIds.isNotEmpty(),
                        ) {
                            AppText(stringResource(R.string.w13_mark_as_fmt, stringResource(pgcStatusRes(status))))
                        }
                    }
                } else {
                    AppTextButton(onClick = { showBatchRemoveConfirm = true }) {
                        AppText(
                            stringResource(R.string.w13_delete_count_fmt, state.selectedIds.size),
                            color = AppContentColors.error(),
                        )
                    }
                }
                AppTextButton(onClick = onClearSelection, enabled = !state.isUpdatingPgc) { AppText(stringResource(R.string.w13_cancel_selection)) }
            }
        }
        if (com.android.purebilibili.core.ui.components.LocalAppBulletinController.current == null) {
            AppSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter).padding(
                    bottom = contentPadding.calculateBottomPadding() + if (state.isSelecting) 80.dp else 0.dp,
                ),
            )
        }
    }

    pendingRemoveItem?.let { target ->
        val confirmMessage = when (target.section) {
            FavoriteSection.BANGUMI -> stringResource(R.string.w13_fav_cat_unfollow_anime_fmt, target.title)
            FavoriteSection.CINEMA -> stringResource(R.string.w13_fav_cat_unfollow_show_fmt, target.title)
            else -> stringResource(R.string.w13_fav_cat_remove_single_fmt, target.title)
        }
        AppAlertDialog(
            onDismissRequest = { pendingRemoveItem = null },
            title = { AppText(stringResource(R.string.w13_fav_cat_remove_title)) },
            text = { AppText(confirmMessage) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        pendingRemoveItem = null
                        onRemove(target)
                    },
                ) {
                    AppText(stringResource(R.string.w13_remove))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingRemoveItem = null }) {
                    AppText(stringResource(R.string.w13_cancel))
                }
            },
        )
    }

    if (showBatchRemoveConfirm && state.selectedIds.isNotEmpty()) {
        AppAlertDialog(
            onDismissRequest = { showBatchRemoveConfirm = false },
            title = { AppText(stringResource(R.string.w13_fav_cat_remove_title)) },
            text = { AppText(stringResource(R.string.w13_fav_cat_remove_batch_fmt, state.selectedIds.size)) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        showBatchRemoveConfirm = false
                        onRemoveSelected()
                    },
                ) {
                    AppText(stringResource(R.string.w13_remove))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showBatchRemoveConfirm = false }) {
                    AppText(stringResource(R.string.w13_cancel))
                }
            },
        )
    }
}

@Composable
private fun FavoriteCategoryLoadingSkeleton(
    section: FavoriteSection,
    topPadding: Dp,
    bottomPadding: Dp,
) {
    val animationGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate(
        respectComponentMotion = false,
    )
    val blockColor = rememberContentSkeletonBlockColor(
        rememberSkeletonSweepState(animated = animationGate.active),
    )
    val isPgc = section == FavoriteSection.BANGUMI || section == FavoriteSection.CINEMA
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(animationGate.modifier),
    ) {
        val columns = resolveFavoriteCategoryColumnCount(section, maxWidth.value)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(
                start = AppSpacingTokens.Medium,
                end = AppSpacingTokens.Medium,
                top = topPadding + AppSpacingTokens.Small,
                bottom = bottomPadding + AppSpacingTokens.Medium,
            ),
            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
            verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize(),
        ) {
            items(
                count = columns * 4,
                key = { index -> "favorite_category_skeleton_${section.name}_$index" },
                contentType = { "favorite_category_skeleton" },
            ) {
                if (isPgc) {
                    AppSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = AppSurfaceTokens.cardContainer(),
                    ) {
                        Column {
                            ContentSkeletonBlock(
                                color = blockColor,
                                shape = AppShapes.mediaCover(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(PERSONAL_LIST_POSTER_ASPECT_RATIO),
                            )
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = AppSpacingTokens.Small + AppSpacingTokens.Micro,
                                    vertical = AppSpacingTokens.Small,
                                ),
                                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
                            ) {
                                ContentSkeletonBlock(
                                    color = blockColor,
                                    modifier = Modifier.fillMaxWidth(0.86f).height(14.dp),
                                )
                                ContentSkeletonBlock(
                                    color = blockColor,
                                    modifier = Modifier.fillMaxWidth(0.55f).height(12.dp),
                                )
                            }
                        }
                    }
                } else {
                    PersonalMediaCardSkeleton(
                        blockColor = blockColor,
                        stacked = false,
                        horizontalCoverMaxWidthDp = com.android.purebilibili.feature.home.components.cards.WIDE_LIST_COVER_MAX_WIDTH_DP,
                    )
                }
            }
        }
    }
}

@Composable
internal fun FavoriteCategoryHeaderFilters(
    state: FavoriteCategoryUiState,
    onPgcStatusSelected: (FavoritePgcStatus) -> Unit,
    onPublishedNotesSelected: (Boolean) -> Unit,
    height: Dp,
    labelFontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    if (state.isPgc) {
        val labels = FavoritePgcStatus.entries.map { stringResource(pgcStatusRes(it)) }
        FavoriteCategoryFilterRow(
            labels = labels,
            selectedIndex = FavoritePgcStatus.entries.indexOf(state.pgcStatus),
            enabled = !state.isUpdatingPgc,
            onSelected = { onPgcStatusSelected(FavoritePgcStatus.entries[it]) },
            modifier = modifier,
            height = height,
            labelFontSize = labelFontSize,
        )
    } else if (state.section == FavoriteSection.NOTE) {
        val labels = listOf(stringResource(R.string.w13_notes_unpublished), stringResource(R.string.w13_notes_public))
        FavoriteCategoryFilterRow(
            labels = labels,
            selectedIndex = if (state.publishedNotes) 1 else 0,
            onSelected = { onPublishedNotesSelected(it == 1) },
            modifier = modifier,
            height = height,
            labelFontSize = labelFontSize,
        )
    }
}

@Composable
private fun FavoriteCategoryFilterRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier,
    height: Dp,
    labelFontSize: TextUnit,
    enabled: Boolean = true,
) {
    val options = remember(labels) {
        labels.mapIndexed { index, label -> AppSegmentOption(index, label) }
    }
    val uiStyle = LocalAppUiStyle.current
    val liquidGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    val isScrollable = labels.size > 4
    val horizontalPadding = if (uiStyle == AppUiStyle.MATERIAL3 && isScrollable) 0.dp else AppSpacingTokens.Medium
    val minTabWidth = if (labels.size <= 3) {
        // Only tighten the glass PGC status dock. Native MD3/Miuix and the two-option
        // notes filter retain their original slots; measured text still supports large fonts.
        if (liquidGlassEnabled && labels.size == 3) 64.dp else 84.dp
    } else if (uiStyle == AppUiStyle.MATERIAL3) {
        AppChromeSizeTokens.MinimumTouchTarget
    } else {
        Dp.Unspecified
    }
    AppThemeAdaptiveTabRow(
        // Glass indicator fills the measured slot; native geometry keeps its defaults.
        liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
        role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
        options = options,
        selectedValue = selectedIndex.coerceIn(0, labels.lastIndex.coerceAtLeast(0)),
        onSelectionChange = onSelected,
        height = height,
        labelFontSize = labelFontSize,
        enabled = enabled,
        scrollable = isScrollable,
        minTabWidth = minTabWidth,
        dragSelectionEnabled = labels.size > 1,
        tapPressRefractionEnabled = true,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .then(
                if (isScrollable) Modifier else Modifier.wrapContentWidth(Alignment.CenterHorizontally)
            ),
    )
}

@Composable
private fun FavoriteCategoryGrid(
    state: FavoriteCategoryUiState,
    items: ImmutableList<FavoriteCategoryItem>,
    gridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState,
    topPadding: Dp,
    bottomPadding: Dp,
    pageActive: Boolean,
    onLoadMore: () -> Unit,
    onToggleSelection: (Long) -> Unit,
    onRemove: (FavoriteCategoryItem) -> Unit,
    onUpdatePgcStatus: (FavoriteCategoryItem, FavoritePgcStatus) -> Unit,
    onBangumiClick: (Long) -> Unit,
    onArticleClick: (Long, String) -> Unit,
    onTopicClick: (Long) -> Unit,
    onWebClick: (String, String) -> Unit,
    onCheeseClick: ((Long) -> Unit)? = null,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = resolveFavoriteCategoryColumnCount(state.section, maxWidth.value)
        val alignRows = columns > 1 && !com.android.purebilibili.core.ui.LocalFullVideoCardContentVisible.current
        LazyVerticalStaggeredGrid(
            state = gridState,
            columns = StaggeredGridCells.Fixed(columns),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = AppSpacingTokens.Medium,
                end = AppSpacingTokens.Medium,
                top = topPadding + AppSpacingTokens.Small,
                bottom = bottomPadding + AppSpacingTokens.Medium,
            ),
            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
            verticalItemSpacing = AppSpacingTokens.Medium,
        ) {
            val itemKeys = items.map { "${it.section}_${it.id}" }
            val renderCard: @Composable (Int, Modifier) -> Unit = { index, cardModifier ->
                val item = items[index]
                if (
                    index == items.lastIndex && pageActive && state.hasMore &&
                    !state.isLoadingMore && !state.isRefreshing && !state.isUpdatingPgc &&
                    (!state.isPgc || state.error == null)
                ) {
                    LaunchedEffect(gridState, state.page, items.size) { onLoadMore() }
                }
                when (state.section) {
                    FavoriteSection.BANGUMI, FavoriteSection.CINEMA -> FavoritePgcCard(
                        item = item,
                        modifier = cardModifier,
                        selected = item.id in state.selectedIds,
                        batchMode = state.isSelectingPgc,
                        selectedStatus = state.pgcStatus,
                        updating = state.isUpdatingPgc,
                        onClick = {
                            if (state.isSelectingPgc) onToggleSelection(item.id)
                            else onBangumiClick(item.id)
                        },
                        onLongClick = if (state.isSelectingPgc) null else {
                            { onToggleSelection(item.id) }
                        },
                        onStatusSelected = { onUpdatePgcStatus(item, it) },
                        onRemove = { onRemove(item) },
                    )
                    FavoriteSection.TOPIC -> AppAssistChip(
                        onClick = { onTopicClick(item.id) },
                        label = { AppText("# ${item.title}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = null,
                        modifier = cardModifier.fillMaxWidth(),
                    )
                    else -> FavoriteGenericCategoryCard(
                        item = item,
                        modifier = cardModifier,
                        selected = item.id in state.selectedIds,
                        batchMode = state.selectedIds.isNotEmpty(),
                        onClick = {
                            when (item.section) {
                                FavoriteSection.ARTICLE -> onArticleClick(item.id, item.title)
                                FavoriteSection.COURSE -> {
                                    if (onCheeseClick != null) {
                                        onCheeseClick(item.id)
                                    } else {
                                        onBangumiClick(item.id)
                                    }
                                }
                                FavoriteSection.NOTE -> onWebClick(item.url, item.title)
                                else -> Unit
                            }
                        },
                        onLongClick = if (item.section == FavoriteSection.NOTE) {
                            { onToggleSelection(item.id) }
                        } else null,
                        onRemove = { onRemove(item) },
                    )
                }
            }
            if (!alignRows) {
                itemsIndexed(
                    items,
                    key = { index, _ -> itemKeys[index] },
                    contentType = { _, item -> item.section },
                ) { index, _ ->
                    renderCard(index, Modifier)
                }
            } else {
                alignedVideoRows(
                    itemKeys = itemKeys,
                    columns = columns,
                    keyPrefix = "favorite_category_row_",
                    contentType = "favorite_category_row",
                    horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
                    content = renderCard,
                )
            }
            if (state.isPgc && state.error != null) {
                item(key = "favorite_category_error", span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AppText(state.error, color = AppContentColors.error())
                        AppTextButton(onClick = onLoadMore) { AppText(stringResource(R.string.w13_retry)) }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun FavoritePgcCard(
    item: FavoriteCategoryItem,
    modifier: Modifier = Modifier,
    selected: Boolean,
    batchMode: Boolean,
    selectedStatus: FavoritePgcStatus,
    updating: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onStatusSelected: (FavoritePgcStatus) -> Unit,
    onRemove: () -> Unit,
) {
    val container = if (!batchMode) {
        com.android.purebilibili.core.ui.rememberNativeCardContainerTransition(
            com.android.purebilibili.navigation3.BiliPaiNavKey.BangumiPlayer(seasonId = item.id, epId = 0L), onClick,
        )
    } else null
    AppSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(container?.modifier ?: Modifier)
            .appCombinedClickable(onClick = appActionWithFeedback(container?.onClick ?: onClick), onLongClick = onLongClick),
        shape = AppShapes.container(ContainerLevel.Card),
        color = AppSurfaceTokens.cardContainer(),
    ) {
        Column {
            Box {
                PageAwareAsyncImage(
                    dimInDarkTheme = true,
                    model = FormatUtils.fixImageUrl(item.cover),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(PERSONAL_LIST_POSTER_ASPECT_RATIO),
                )
                if (item.badge.isNotBlank()) {
                    PersonalCardCoverTopScrim()
                    AppText(
                        text = item.badge,
                        modifier = Modifier.align(Alignment.TopStart).padding(AppSpacingTokens.Small),
                        color = com.android.purebilibili.core.ui.MediaContrastPalette.Foreground,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (!batchMode) {
                    var expanded by remember { mutableStateOf(false) }
                    AppGlassMenuAnchor(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(AppSpacingTokens.ExtraSmall),
                        onOpen = { expanded = true },
                        enabled = !updating,
                    ) {
                        AppIconButton(
                            onClick = { expanded = true },
                            enabled = !updating,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MediaContrastPalette.Scrim.copy(alpha = 0.46f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppIcon(
                                    rememberAppMoreIcon(),
                                    contentDescription = stringResource(if (item.section == FavoriteSection.CINEMA) R.string.w13_follow_show_status else R.string.w13_follow_anime_status),
                                    tint = MediaContrastPalette.Foreground,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        AppDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            FavoritePgcStatus.entries.asReversed().forEach { status ->
                                AppDropdownMenuItem(
                                    text = { AppText(stringResource(pgcStatusRes(status))) },
                                    selected = status == selectedStatus,
                                    enabled = status != selectedStatus,
                                    onClick = {
                                        expanded = false
                                        onStatusSelected(status)
                                    },
                                )
                            }
                            AppDropdownMenuItem(
                                text = { AppText(stringResource(if (item.section == FavoriteSection.CINEMA) R.string.w13_unfollow_show else R.string.w13_unfollow_anime)) },
                                onClick = {
                                    expanded = false
                                    onRemove()
                                },
                            )
                        }
                    }
                } else {
                    AppCheckbox(
                        checked = selected,
                        onCheckedChange = null,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(AppSpacingTokens.Small),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(
                    horizontal = AppSpacingTokens.Small + AppSpacingTokens.Micro,
                    vertical = AppSpacingTokens.Small,
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
            ) {
                AppText(item.title, style = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography().title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                AppText(
                    item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FavoriteGenericCategoryCard(
    item: FavoriteCategoryItem,
    modifier: Modifier = Modifier,
    selected: Boolean,
    batchMode: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onRemove: () -> Unit,
) {
    val container = if (item.section == FavoriteSection.ARTICLE && !batchMode && item.id > 0L) {
        com.android.purebilibili.core.ui.rememberNativeCardContainerTransition(
            com.android.purebilibili.navigation3.BiliPaiNavKey.DynamicDetail(item.id.toString()), onClick,
        )
    } else null
    PersonalMediaCardFrame(
        modifier = modifier.then(container?.modifier ?: Modifier),
        coverAspectRatio = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio(),
        horizontalCoverMaxWidthDp = com.android.purebilibili.feature.home.components.cards.WIDE_LIST_COVER_MAX_WIDTH_DP,
        selected = selected,
        headlineContent = {
            AppText(
                item.title,
                style = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography().title,
                maxLines = com.android.purebilibili.core.ui.videoCardTitleMaxLines(),
                overflow = com.android.purebilibili.core.ui.videoCardTitleOverflow(),
            )
        },
        overlineContent = item.badge.takeIf(String::isNotBlank)?.let { badge ->
            { AppText(badge, color = AppContentColors.accent(), style = MaterialTheme.typography.labelSmall) }
        },
        supportingContent = item.subtitle.takeIf(String::isNotBlank)?.let { subtitle ->
            {
                AppText(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        coverContent = {
            PageAwareAsyncImage(
                dimInDarkTheme = true,
                model = FormatUtils.fixImageUrl(item.cover),
                contentDescription = item.title,
                contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(
                    com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
                ),
                modifier = Modifier.fillMaxSize(),
            )
        },
        trailingContent = if (batchMode) null else {
            {
                AppIconButton(onClick = onRemove) {
                    AppIcon(Icons.Rounded.Close, contentDescription = stringResource(R.string.w13_remove_favorite_cd))
                }
            }
        },
        onClick = if (batchMode) ({ onLongClick?.invoke(); Unit }) else container?.onClick ?: onClick,
        onLongClick = onLongClick,
    )
}

private fun pgcStatusRes(status: FavoritePgcStatus): Int = when (status) {
    FavoritePgcStatus.WANT -> com.android.purebilibili.R.string.w12_pgm_status_want
    FavoritePgcStatus.WATCHING -> com.android.purebilibili.R.string.w12_pgm_status_watching
    FavoritePgcStatus.WATCHED -> com.android.purebilibili.R.string.w12_pgm_status_watched
}

private fun localizedPgcStatus(status: FavoritePgcStatus): String =
    localizedString(pgcStatusRes(status), status.label)
