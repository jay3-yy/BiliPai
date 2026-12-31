package com.android.purebilibili.feature.live.components

import com.android.purebilibili.app.StatusBarScrollToTopHandler
import com.android.purebilibili.core.util.animateScrollToTop
import com.android.purebilibili.navigation.tabSelectedPage
import com.android.purebilibili.navigation.tabIndicatorPosition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.feature.live.AnchorInfo
import com.android.purebilibili.feature.live.RoomInfo
import com.android.purebilibili.data.model.response.LiveContributionRankItem
import com.android.purebilibili.data.repository.LiveContributionRankType
import com.android.purebilibili.data.repository.LiveRepository
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveContributionRankSheet(
    roomTitle: String,
    anchorInfo: AnchorInfo,
    roomInfo: RoomInfo,
    initialRankType: LiveContributionRankType = LiveContributionRankType.ONLINE,
    onDismiss: () -> Unit,
    onUserClick: (Long) -> Unit = {},
    onOnlineTopViewersLoaded: ((List<LiveContributionRankItem>) -> Unit)? = null,
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val rankTypes = remember { LiveContributionRankType.entries.toList() }
    val initialPage = remember(initialRankType) {
        rankTypes.indexOf(initialRankType).coerceAtLeast(0)
    }
    val pager = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = initialPage,
        pageCount = { rankTypes.size },
    )
    val pageStates = remember(roomInfo.roomId) { rankTypes.associateWith { LiveRankPageState() } }
    val listStates = remember(roomInfo.roomId) { rankTypes.map { androidx.compose.foundation.lazy.LazyListState() } }
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val panelHeight = (configuration.screenHeightDp * if (
        configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    ) 1f else 0.7f).dp
    fun scrollRankToTop(index: Int) {
        val state = listStates[index]
        if (state.canScrollBackward) scope.launch { state.animateScrollToTop() }
    }
    AppModalBottomSheet(onDismissRequest = onDismiss) {
        StatusBarScrollToTopHandler(overlay = true) {
            if (!pager.isScrollInProgress) scrollRankToTop(pager.settledPage)
        }
        Column(Modifier.fillMaxWidth().height(panelHeight)) {
            AppText(stringResource(R.string.w12_live_high_energy_rank), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(12.dp))
            AppThemeAdaptiveTabRow(
                // Glass indicator fills the measured slot; native geometry keeps its defaults.
                liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
                options = rankTypes.mapIndexed { index, type -> AppSegmentOption(index, type.title) },
                selectedValue = pager.tabSelectedPage,
                onSelectionChange = { index ->
                    if (index == pager.currentPage) scrollRankToTop(index)
                    else scope.launch { com.android.purebilibili.navigation.animatePagerSelection(pager, index) }
                },
                indicatorPositionProvider = { pager.tabIndicatorPosition },
                isScrollInProgressProvider = { pager.isScrollInProgress },
                modifier = Modifier.fillMaxWidth(),
            )
            com.android.purebilibili.core.ui.components.AppHorizontalPager(
                state = pager,
                userScrollEnabled = false,
                modifier = Modifier.weight(1f)
                    .verticalPriorityHorizontalPagerSwipe(pager),
            ) { page ->
                LiveRankPage(
                    roomId = roomInfo.roomId,
                    anchorId = anchorInfo.uid,
                    type = rankTypes[page],
                    state = pageStates.getValue(rankTypes[page]),
                    listState = listStates[page],
                    onUserClick = onUserClick,
                    onOnlineTopViewersLoaded = onOnlineTopViewersLoaded,
                )
            }
        }
    }
}

private class LiveRankPageState {
    var items by mutableStateOf<List<LiveContributionRankItem>>(emptyList())
    var loading by mutableStateOf(false)
    var loadingMore by mutableStateOf(false)
    var hasMore by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var initialized = false
    val requests = com.android.purebilibili.feature.live.LiveBrowseRequestPolicy()
}

@Composable
private fun LiveRankPage(
    roomId: Long,
    anchorId: Long,
    type: LiveContributionRankType,
    state: LiveRankPageState,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onUserClick: (Long) -> Unit,
    onOnlineTopViewersLoaded: ((List<LiveContributionRankItem>) -> Unit)? = null,
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun load(reset: Boolean) {
        val request = if (reset) state.requests.refresh(replace = true) else state.requests.loadMore(state.hasMore)
        if (request == null) return
        state.loading = reset
        state.loadingMore = !reset
        state.error = null
        scope.launch {
            try {
                LiveRepository.getLiveContributionRank(roomId, anchorId, type, request.page).onSuccess { next ->
                    if (!state.requests.succeed(request)) return@onSuccess
                    if (type == LiveContributionRankType.ONLINE && request.page == 1 && next.isNotEmpty()) {
                        onOnlineTopViewersLoaded?.invoke(next)
                    }
                    val previous = if (reset) emptyList() else state.items
                    state.hasMore = next.isNotEmpty() && next.any { candidate -> previous.none { it.uid == candidate.uid } }
                    state.items = (previous + next).distinctBy { it.uid }
                    state.initialized = true
                    state.loading = false
                    state.loadingMore = false
                }.onFailure {
                    if (!state.requests.fail(request)) return@onFailure
                    state.error = it.message ?: localizedString(R.string.w12_live_rank_fetch_failed, "获取高能榜失败")
                    state.loading = false
                    state.loadingMore = false
                }
            } finally {
                if (state.requests.owns(request)) {
                    state.requests.fail(request)
                    state.loading = false
                    state.loadingMore = false
                }
            }
        }
    }
    LaunchedEffect(roomId, type) { if (!state.initialized) load(true) }
    com.android.purebilibili.core.ui.AdaptivePullToRefreshBox(isRefreshing = state.loading, onRefresh = { load(true) }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            if (state.items.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(24.dp)) {
                    AppText(if (state.loading) stringResource(R.string.w12_live_rank_loading) else state.error ?: stringResource(R.string.w12_live_rank_empty))
                    if (!state.loading) com.android.purebilibili.core.ui.components.AppTextButton(onClick = { load(true) }) { AppText(stringResource(R.string.w12_reload)) }
                }
            }
            items(state.items, key = { it.uid }, contentType = { "live_contribution" }) { item -> RankItemRow(item) { onUserClick(item.uid) } }
            if (state.items.isNotEmpty()) item {
                com.android.purebilibili.feature.live.LiveHomeLoadMoreFooter(state.loadingMore, state.items.size, state.hasMore, state.error) { load(false) }
            }
        }
    }
}

@Composable
private fun RankItemRow(
    item: LiveContributionRankItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                horizontal = AppSpacingTokens.Large,
                vertical = AppSpacingTokens.Small
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = item.rank.takeIf { it > 0 }?.toString() ?: "-",
                color = AppSurfaceTokens.primary(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 24.dp),
            )
            LiveViewerAvatar(item.face, Modifier.size(34.dp))
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = item.name.ifBlank { stringResource(R.string.w12_user) },
                    color = AppSurfaceTokens.onSurface(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val medal = item.medalInfo
                if (medal != null && medal.medalName.isNotBlank()) {
                    AppText(
                        text = "${medal.medalName} Lv.${medal.level}",
                        color = AppSurfaceTokens.onSurfaceVariantSummary(),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
        AppText(
            text = item.score.takeIf { it > 0 }?.toString() ?: "-",
            color = AppSurfaceTokens.onSurface(),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = AppSpacingTokens.Small)
        )
    }
}
