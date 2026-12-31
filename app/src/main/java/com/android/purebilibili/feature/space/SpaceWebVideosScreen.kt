package com.android.purebilibili.feature.space

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.ui.*
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.home.components.cards.HomeStyleSingleColumnVideoCard
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

private fun resolveSpaceWebSortIcon(order: String): ImageVector = when (order) {
    "pubdate", "desc" -> Icons.Outlined.Schedule
    "asc" -> Icons.Outlined.History
    "click" -> Icons.Outlined.PlayCircleOutline
    "stow" -> Icons.Outlined.StarBorder
    else -> Icons.Outlined.Schedule
}

@Composable
internal fun SpaceWebVideosScreen(
    mid: Long,
    ownerName: String,
    collectionType: String,
    collectionId: Long,
    onBack: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    viewModel: SpaceWebVideosViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val account by com.android.purebilibili.core.store.TokenManager.accountIdentity.collectAsStateWithLifecycle()
    LaunchedEffect(mid, collectionType, collectionId, account) {
        viewModel.initialize(mid, ownerName, collectionType, collectionId)
    }
    val grid = rememberLazyGridState()
    var displayedRevision by rememberSaveable(mid, collectionType, collectionId) { mutableIntStateOf(0) }
    LaunchedEffect(state.listRevision) {
        if (state.listRevision != displayedRevision) {
            if (state.listRevision > 0) grid.scrollToItem(0)
            displayedRevision = state.listRevision
        }
    }
    LaunchedEffect(grid, viewModel) {
        snapshotFlow {
            val layout = grid.layoutInfo
            layout.totalItemsCount to (layout.totalItemsCount > 1 &&
                (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 3)
        }.distinctUntilChanged().collect { (_, nearEnd) -> if (nearEnd) viewModel.append() }
    }
    var showJump by rememberSaveable { mutableStateOf(false) }
    var pageInput by rememberSaveable { mutableStateOf("") }
    val orders = if (collectionType.isEmpty()) listOf(
        "pubdate" to stringResource(R.string.w14_spc_sort_newest_pub), "click" to stringResource(R.string.w14_spc_sort_most_played), "stow" to stringResource(R.string.w14_spc_sort_most_fav),
    ) else listOf("desc" to stringResource(R.string.w14_default), "asc" to stringResource(R.string.w14_spc_sort_reverse))

    AppScaffold(
        topBar = {
            AppTopBar(
                title = ownerName,
                subtitle = stringResource(R.string.w14_spc_web_uploads),
                navigationIcon = {
                    AppIconButton(onClick = onBack) { AppIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.w14_back)) }
                },
                actions = {
                    AppWindowActionMenu(groups = listOf(orders.map { (order, label) ->
                        AppWindowAction(
                            label = label,
                            icon = resolveSpaceWebSortIcon(order),
                            selected = state.order == order,
                            onClick = { viewModel.sort(order) },
                        )
                    })) {
                        AppIcon(
                            rememberPlatformIcon(resolveSpaceWebSortIcon(state.order)),
                            stringResource(R.string.w14_sort),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                AppText(state.count?.let { stringResource(R.string.w14_spc_total_videos_fmt, it) } ?: stringResource(R.string.w14_spc_count_pending), Modifier.weight(1f))
                if (state.tags.isNotEmpty()) {
                    AppWindowActionMenu(groups = listOf(state.tags.map { tag ->
                        AppWindowAction(
                            label = tag.name,
                            summary = tag.count?.let { stringResource(R.string.w14_spc_videos_summary_fmt, it) },
                            selected = tag.tid == state.tag.tid && tag.specialType == state.tag.specialType,
                            onClick = { viewModel.filter(tag) },
                        )
                    })) { AppText(state.tag.name, Modifier.padding(8.dp)) }
                }
            }
            // 翻页栏按可用宽度分配文本空间，手机窄分屏也不挤占卡片宽度。
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AppTextButton(onClick = { viewModel.jump(state.page - 1) }, enabled = !state.isLoading && state.page > 1) { AppText(stringResource(R.string.w14_prev_page)) }
                AppTextButton(
                    modifier = Modifier.weight(1f),
                    onClick = { pageInput = state.page.toString(); showJump = true },
                    enabled = !state.isLoading && (state.totalPages ?: 0) > 0,
                ) { AppText(state.totalPages?.let { if (it == 0) "0 / 0" else "${state.page} / $it" } ?: "— / —") }
                AppTextButton(onClick = { viewModel.jump(state.page + 1) }, enabled = !state.isLoading && state.hasMore) { AppText(stringResource(R.string.w14_next_page)) }
            }
            AdaptivePullToRefreshBox(
                isRefreshing = state.isLoading && state.items.isEmpty(),
                onRefresh = viewModel::refresh,
                modifier = Modifier.weight(1f),
            ) {
                val webSortTransitionModifier =
                    com.android.purebilibili.core.ui.components.rememberListSortBlurTransitionModifier(
                        sortKey = state.order,
                        scopeKey = Triple(mid, collectionType, collectionId),
                        direction = com.android.purebilibili.core.ui.components.resolveListSortDirection(
                            descending = state.order == "asc",
                        ),
                        loading = state.isLoading,
                    )
                AppLazyVerticalGrid(
                    columns = GridCells.Adaptive(360.dp),
                    state = grid,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(webSortTransitionModifier),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.items, key = { it.bvid }, contentType = { "space_video" }) { video ->
                        HomeStyleSingleColumnVideoCard(
                            video = video, sourceRoute = "space_web_videos/$mid",
                            transitionEnabled = false, showPublishTime = true,
                            onClick = { onVideoClick(video) },
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            when {
                                state.isLoading && state.items.isNotEmpty() -> AppCircularProgressIndicator()
                                state.isLoading -> Unit
                                state.error != null -> AppErrorState(
                                    title = stringResource(R.string.w14_load_failed),
                                    message = state.error,
                                    presentation = AppContentStatePresentation.INLINE,
                                    primaryAction = AppContentStateAction(stringResource(R.string.w14_retry), viewModel::retry),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                state.count == 0 -> AppEmptyState(
                                    title = stringResource(R.string.w14_no_uploads),
                                    presentation = AppContentStatePresentation.INLINE,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                state.hasMore -> AppTextButton(onClick = viewModel::append) { AppText(stringResource(R.string.w14_load_more)) }
                                state.count != null -> AppText(
                                    stringResource(R.string.w14_last_page),
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (showJump) {
        val page = pageInput.toIntOrNull()
        val valid = page != null && page in 1..(state.totalPages ?: 0)
        AppAlertDialog(
            onDismissRequest = { showJump = false },
            title = { AppText(stringResource(R.string.w14_jump_page_title)) },
            text = {
                AppOutlinedTextField(
                    value = pageInput, onValueChange = { pageInput = it }, singleLine = true,
                    labelText = "1–${state.totalPages}", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = pageInput.isNotEmpty() && !valid,
                )
            },
            confirmButton = {
                AppDialogAction(onClick = { viewModel.jump(checkNotNull(page)); showJump = false }, enabled = valid) { AppText(stringResource(R.string.w14_jump)) }
            },
            dismissButton = { AppDialogAction(onClick = { showJump = false }) { AppText(stringResource(R.string.w14_cancel)) } },
        )
    }
}
