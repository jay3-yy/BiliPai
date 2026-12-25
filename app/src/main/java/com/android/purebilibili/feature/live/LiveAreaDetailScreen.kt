package com.android.purebilibili.feature.live

import com.android.purebilibili.core.util.toUserFriendlyMessage

import com.android.purebilibili.app.StatusBarScrollToTopHandler

import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import com.android.purebilibili.navigation.tabSelectedPage
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.android.purebilibili.core.ui.*
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import com.android.purebilibili.core.ui.ImmersiveAppScaffold as AppScaffold
import com.android.purebilibili.core.ui.skeleton.ContentVideoGridSkeletonFixedColumns
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.animateScrollToTop
import com.android.purebilibili.data.model.response.LiveRoom
import com.android.purebilibili.data.model.response.LiveAreaNavigationTab
import com.android.purebilibili.data.model.response.LiveSecondSortTag
import com.android.purebilibili.core.store.LiveBlockField
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.data.repository.LiveRepository
import com.android.purebilibili.navigation.animatePagerSelection
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.NavigationControlMotionGroup
import com.android.purebilibili.navigation3.rememberSystemWindowControlNeighborModifier
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import kotlinx.coroutines.launch
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private data class LiveAreaTab(val id: Int, val parentId: Int, val title: String, val cover: String = "")

private class LiveAreaRoomPageState {
    val grid = LazyGridState()
    var rooms by mutableStateOf<List<LiveRoom>>(emptyList())
    var tags by mutableStateOf<List<LiveSecondSortTag>>(emptyList())
    var sortType by mutableStateOf<String?>(null)
    var loading by mutableStateOf(true)
    var loadingMore by mutableStateOf(false)
    var hasMore by mutableStateOf(false)
    var nextPage by mutableIntStateOf(1)
    var error by mutableStateOf<String?>(null)
    var moreError by mutableStateOf<String?>(null)
    var initialized = false
    val requests = LiveBrowseRequestPolicy()
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LiveAreaDetailScreen(
    parentAreaId: Int,
    areaId: Int,
    title: String,
    onBack: () -> Unit,
    onAreaClick: (Int, Int, String) -> Unit,
    onLiveClick: (Long, String, String) -> Unit,
    onSearchClick: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var navigation by remember(parentAreaId) { mutableStateOf<Result<List<LiveAreaNavigationTab>>?>(null) }
    var reload by remember(parentAreaId) { mutableIntStateOf(0) }
    val entries = navigation?.getOrNull().orEmpty()
    val parentTitle = entries.firstNotNullOfOrNull { it.parentName.takeIf(String::isNotBlank) } ?: title
    val tabs = remember(parentAreaId, entries) {
        entries.distinctBy { it.id }.map { entry ->
            LiveAreaTab(
                id = entry.id,
                parentId = entry.parentId.takeIf { it > 0 } ?: parentAreaId,
                title = entry.name,
                cover = entry.pic,
            )
        }
    }
    var showFirstFrame by rememberSaveable(parentAreaId) { mutableStateOf(false) }
    var showMenu by remember(parentAreaId, areaId) { mutableStateOf(false) }
    val hasTabs = tabs.isNotEmpty()
    // Mount the ready pager at its actual destination; never expose page zero first.
    val pager = key(parentAreaId, areaId, hasTabs) {
        rememberPagerState(
            initialPage = tabs.indexOfFirst { it.id == areaId }.coerceAtLeast(0),
            pageCount = { tabs.size.coerceAtLeast(1) },
        )
    }
    val pageStates = remember(parentAreaId) { object : LinkedHashMap<Int, LiveAreaRoomPageState>(12, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, LiveAreaRoomPageState>?): Boolean = size > 8
    } }
    suspend fun scrollAreaToTop(areaId: Int) {
        val grid = pageStates[areaId]?.grid ?: return
        if (grid.canScrollBackward) grid.animateScrollToTop()
    }
    StatusBarScrollToTopHandler(enabled = hasTabs && !showMenu) {
        if (!pager.isScrollInProgress) {
            tabs.getOrNull(pager.settledPage)?.let { tab ->
                scope.launch { scrollAreaToTop(tab.id) }
            }
        }
    }
    val spec = resolveLiveVisualSpec(rememberAppTopChromePolicy().tabPresentation)
    LaunchedEffect(parentAreaId, reload) {
        navigation = LiveRepository.getLiveAreaNavigation(parentAreaId)
    }
    AppScaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                NavigationControlMotionGroup {
                    val search = rememberSystemWindowNavigationControl(BiliPaiNavKey.LiveSearch, CircleShape, onSearchClick)
                    AppTopBar(
                        title = parentTitle,
                        navigationIcon = {
                            AppIconButton(onClick = onBack, modifier = rememberSystemWindowControlNeighborModifier()) {
                                AppIcon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.w12_back))
                            }
                        },
                        actions = {
                            AppIconButton(onClick = search.onClick, modifier = search.modifier) {
                                AppIcon(Icons.Outlined.Search, stringResource(R.string.w12_live_search_title))
                            }
                        },
                    )
                }
                if (hasTabs) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        AppThemeAdaptiveTabRow(
                            liquidGlassAdaptIndicatorToLabel = true,
                            liquidGlassAnimateLabelWidthChanges = true,
                            role = AppTabRowRole.FILTER,
                            minTabWidth = 40.dp,
                            liquidGlassLabelHorizontalPadding = 4.dp,
                            options = remember(tabs) { tabs.mapIndexed { index, tab -> AppSegmentOption(index, tab.title) } },
                            selectedValue = pager.tabSelectedPage,
                            scrollable = true,
                            centerContent = false,
                            onSelectionChange = { target ->
                                scope.launch {
                                    if (target == pager.settledPage && !pager.isScrollInProgress) {
                                        scrollAreaToTop(tabs[target].id)
                                    } else {
                                        animatePagerSelection(pager, target)
                                    }
                                }
                            },
                            indicatorPositionProvider = { pager.tabIndicatorPosition },
                            isScrollInProgressProvider = { pager.isScrollInProgress },
                            modifier = Modifier.weight(1f),
                        )
                        AppIconButton(onClick = { showFirstFrame = !showFirstFrame }) {
                            AppIcon(
                                if (showFirstFrame) LiveFirstFrameIcon else Icons.Outlined.Image,
                                stringResource(if (showFirstFrame) R.string.w12_live_show_cover else R.string.w12_live_show_first_frame),
                            )
                        }
                        AppIconButton(onClick = { showMenu = true }) { AppIcon(Icons.Outlined.Menu, stringResource(R.string.w12_live_show_area_menu)) }
                    }
                }
            }
        },
    ) { padding ->
        if (hasTabs) {
            AppHorizontalPager(
                state = pager,
                userScrollEnabled = false,
                modifier = Modifier.fillMaxSize().padding(padding)
                    .verticalPriorityHorizontalPagerSwipe(pager),
            ) { page ->
                tabs.getOrNull(page)?.let { tab ->
                    LiveAreaRoomPage(
                        tab = tab,
                        state = pageStates.getOrPut(tab.id) { LiveAreaRoomPageState() },
                        showFirstFrame = showFirstFrame,
                        active = page == pager.settledPage,
                        onLiveClick = onLiveClick,
                    )
                }
            }
        } else if (navigation == null) {
            val window = LocalWindowSizeClass.current
            ContentVideoGridSkeletonFixedColumns(
                columns = resolveLiveBiliPaiGridColumns(window.widthDp.value.toInt(), window.isTablet),
                modifier = Modifier.fillMaxSize().padding(padding),
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AppText(navigation?.exceptionOrNull()?.toUserFriendlyMessage(stringResource(R.string.w12_load_failed)) ?: stringResource(R.string.w12_live_area_no_tags))
                AppTextButton(onClick = {
                    navigation = null
                    reload++
                }) { AppText(stringResource(R.string.w12_reload)) }
            }
        }
    }
    if (showMenu) {
        LiveAreaMenuSheet(
            title = parentTitle,
            tabs = tabs,
            selectedIndex = pager.tabSelectedPage,
            onSelect = { target -> scope.launch { animatePagerSelection(pager, target) } },
            onDismiss = { showMenu = false },
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun LiveAreaMenuSheet(
    title: String,
    tabs: List<LiveAreaTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var visible by remember { mutableStateOf(true) }
    var pendingIndex by remember { mutableStateOf<Int?>(null) }
    val latestSelect by rememberUpdatedState(onSelect)
    val latestDismiss by rememberUpdatedState(onDismiss)
    val gridState = rememberLazyGridState(initialFirstVisibleItemIndex = selectedIndex.coerceIn(0, tabs.lastIndex.coerceAtLeast(0)))
    AppModalBottomSheet(
        visible = visible,
        presentationOverride = AppModalPresentation.BottomSheet,
        windowInsets = WindowInsets.safeDrawing,
        onDismissRequest = {
            latestDismiss()
            pendingIndex?.let(latestSelect)
        },
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.size(40.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    AppText(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                AppIconButton(onClick = { visible = false }, modifier = Modifier.size(40.dp)) {
                    AppIcon(Icons.Outlined.Close, stringResource(R.string.w12_live_close_area_menu))
                }
            }
            LazyVerticalGrid(
                columns = LiveRoomGridCells(100.dp),
                state = gridState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 100.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(tabs, key = { _, tab -> tab.id }, contentType = { _, _ -> "area_tab" }) { index, tab ->
                    Column(
                        modifier = Modifier.fillMaxWidth().height(80.dp)
                            .semantics { selected = index == selectedIndex }
                            .clickable(role = Role.Button) { pendingIndex = index; visible = false },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        PageAwareAsyncImage(
                            colorFilter = rememberContentImageDimFilter(),
                            model = tab.cover, contentDescription = null,
                            modifier = Modifier.size(45.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        )
                        Spacer(Modifier.height(4.dp))
                        AppText(tab.title, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveAreaRoomPage(
    tab: LiveAreaTab,
    state: LiveAreaRoomPageState,
    showFirstFrame: Boolean,
    active: Boolean,
    onLiveClick: (Long, String, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val grid = state.grid
    val context = LocalContext.current
    val filterSnapshot by ContentFilterRules.current.collectAsStateWithLifecycle()
    val visibleRooms = remember(state.rooms, filterSnapshot) {
        val rules = filterSnapshot ?: return@remember state.rooms
        state.rooms.filter { room ->
            rules.liveBlockMatch(room.title, room.uname, room.areaName, ignoreAreas = rules.liveAreaBlocksRecommendOnly) == null
        }
    }
    LaunchedEffect(state.rooms, filterSnapshot) {
        val rules = filterSnapshot ?: return@LaunchedEffect
        state.rooms.forEach { room ->
            val match = rules.liveBlockMatch(
                room.title,
                room.uname,
                room.areaName,
                ignoreAreas = rules.liveAreaBlocksRecommendOnly,
            ) ?: return@forEach
            recordFilteredLiveRoom(room, match.first.reason, match.second)
        }
    }
    val spec = resolveLiveVisualSpec(rememberAppTopChromePolicy().tabPresentation)
    val window = LocalWindowSizeClass.current
    val columns = resolveLiveBiliPaiGridColumns(window.widthDp.value.toInt(), window.isTablet)
    var actionCard by remember { mutableStateOf<LiveRoomCardUiModel?>(null) }
    var actionCardBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var editingBlockField by remember { mutableStateOf<LiveBlockField?>(null) }
    var editingBlockValue by remember { mutableStateOf("") }
    var saveCover by remember { mutableStateOf<LiveRoomCardUiModel?>(null) }
    fun load(reset: Boolean) {
        val request = if (reset) state.requests.refresh(replace = true) else state.requests.loadMore(state.hasMore)
        if (request == null) return
        state.loading = reset
        state.loadingMore = !reset
        state.error = null
        state.moreError = null
        val sort = state.sortType
        scope.launch {
            try {
                LiveRepository.getLiveSecondHome(tab.parentId, tab.id, request.page, sort)
                    .onSuccess { result ->
                        if (!state.requests.succeed(request)) return@onSuccess
                        state.rooms = (if (reset) result.rooms else state.rooms + result.rooms).distinctBy { it.roomid }
                        if (result.sortTags.isNotEmpty()) state.tags = result.sortTags
                        state.hasMore = result.hasMore
                        state.nextPage = request.page + 1
                        state.loading = false
                        state.loadingMore = false
                        state.initialized = true
                    }.onFailure {
                        if (!state.requests.fail(request)) return@onFailure
                        if (reset) state.error = it.toUserFriendlyMessage(localizedString(R.string.w12_load_failed, "加载失败")) else state.moreError = it.toUserFriendlyMessage(localizedString(R.string.w12_load_more_failed, "加载更多失败"))
                        state.loading = false
                        state.loadingMore = false
                    }
            } finally {
                // Pager can dispose offscreen pages; release the request so returning can retry.
                if (state.requests.owns(request)) {
                    state.requests.fail(request)
                    state.loading = false
                    state.loadingMore = false
                }
            }
        }
    }
    LaunchedEffect(tab, active) {
        if (active && !state.initialized && state.error == null) load(true)
    }
    LiveGridPagination(
        grid = grid,
        enabled = active && state.hasMore && !state.loading && !state.loadingMore &&
            state.error == null && state.moreError == null,
        nextPage = state.nextPage,
        onLoadMore = { load(false) },
    )
    AdaptivePullToRefreshBox(
        isRefreshing = state.loading,
        onRefresh = { load(true) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyVerticalGrid(
            columns = LiveRoomGridCells(),
            state = grid,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = spec.homeMetrics.safeSpaceDp.dp,
                end = spec.homeMetrics.safeSpaceDp.dp,
                top = AppSpacingTokens.Small,
                bottom = maxOf(LocalBottomBarContentPadding.current, AppSpacingTokens.Large),
            ),
            horizontalArrangement = Arrangement.spacedBy(spec.homeMetrics.cardSpaceDp.dp),
            verticalArrangement = Arrangement.spacedBy(spec.homeMetrics.cardSpaceDp.dp),
        ) {
            if (state.tags.isNotEmpty()) {
                stickyHeader(key = "area_sort_tags") {
                    val background = rememberLiveChromePalette().backgroundTop
                    val surface = if (com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible.current) {
                        com.android.purebilibili.core.ui.resolveGlobalWallpaperProtectiveColor(background, lightAlpha = 0.82f, darkAlpha = 0.86f)
                    } else background
                    Box(Modifier.fillMaxWidth().background(surface)) {
                        LiveSortTagChipRow(state.tags, state.sortType) { sort ->
                            if (sort != state.sortType) {
                                state.sortType = sort
                                state.rooms = emptyList()
                                state.initialized = false
                                state.hasMore = false
                                load(true)
                                grid.requestScrollToItem(0)
                            }
                        }
                    }
                }
            }
            when {
                state.loading && state.rooms.isEmpty() -> item(key = "live_area_loading", contentType = "live_area_loading", span = { GridItemSpan(maxLineSpan) }) {
                    ContentVideoGridSkeletonFixedColumns(columns, modifier = Modifier.fillMaxWidth().height(560.dp))
                }
                state.error != null || visibleRooms.isEmpty() -> item(key = "live_area_status", contentType = "live_area_status", span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        AppText(state.error ?: stringResource(R.string.w12_live_area_no_streams), color = AppContentColors.secondaryText())
                        AppTextButton(onClick = { load(true) }) { AppText(stringResource(R.string.w12_reload)) }
                    }
                }
                else -> items(visibleRooms, key = { it.roomid }, contentType = { "live_room" }) { room ->
                    val card = remember(room, showFirstFrame) {
                        LiveRoomCardUiModel(room.roomid, room.title, room.displayCover(showFirstFrame), room.uname, room.viewerCount(), room.areaName, room.watchedShow?.textLarge.orEmpty())
                    }
                    LiveRoomCard(
                        model = card,
                        enableSharedCoverTransition = true,
                        onClick = { onLiveClick(room.roomid, room.title, room.uname) },
                        onLongPress = { bounds ->
                            actionCardBounds = bounds
                            actionCard = card
                        },
                    )
                }
            }
            if (state.error == null && (state.hasMore || state.moreError != null)) {
                item(key = LIVE_GRID_LOAD_MORE_KEY, contentType = "live_grid_footer", span = { GridItemSpan(maxLineSpan) }) {
                    LiveHomeLoadMoreFooter(state.loadingMore, visibleRooms.size, state.hasMore, state.moreError, autoLoad = false) { load(false) }
                }
            }
        }
    }
    actionCard?.let { card ->
        LiveCardActionMenu(
            card = card,
            anchorBounds = actionCardBounds,
            onDismiss = { actionCard = null },
            onBlock = { field ->
                actionCard = null
                editingBlockValue = field.prefill(card)
                editingBlockField = field
            },
            onSaveCover = { actionCard = null; saveCover = card },
        )
    }
    editingBlockField?.let { field ->
        LiveBlockEditor(field, editingBlockValue, quick = true) {
            editingBlockField = null
            editingBlockValue = ""
        }
    }
    saveCover?.let { card -> LiveCoverSaveDialog(card) { saveCover = null } }
}
