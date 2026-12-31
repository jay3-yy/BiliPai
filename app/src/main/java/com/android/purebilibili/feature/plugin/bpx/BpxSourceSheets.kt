@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.plugin.bpx.BpxActionMenuResult
import com.android.purebilibili.core.plugin.bpx.BpxChannelCategory
import com.android.purebilibili.core.plugin.bpx.BpxFeedItem
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.plugin.bpx.BpxMount
import com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.plugin.bpx.checkAction
import com.android.purebilibili.core.plugin.web.PluginSafety
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.rememberAppGridLayoutIcon
import com.android.purebilibili.core.ui.rememberAppListLayoutIcon
import com.android.purebilibili.core.ui.rememberAppSearchIcon
import kotlinx.coroutines.launch

/**
 * 返回当前已启用且可展示的 BPX v2 `channel.feed` 扩展挂载列表；无启用扩展或已暂停时为空列表。
 */
@Composable
internal fun rememberEnabledBpxChannelFeeds(): List<Pair<InstalledBpxRecord, BpxMount>> {
    val context = LocalContext.current
    LaunchedEffect(context) { BpxInstaller.ensureLoaded(context) }
    val paused by PluginSafety.paused.collectAsState()
    val extensions by BpxInstaller.extensionsFlow.collectAsState()
    return remember(extensions, paused) {
        if (paused) emptyList()
        else extensions.flatMap { rec ->
            if (!rec.enabled || rec.format != "js" || rec.manifest.bpxVersion != 2) emptyList()
            else rec.manifest.mounts
                .filter { it.slot == "channel.feed" }
                .sortedByDescending { it.priority }
                .map { mount -> rec to mount }
        }
    }
}

/**
 * 首页独立频道扩展入口条：仅在存在启用中的 `channel.feed` 扩展时渲染。
 */
@Composable
internal fun BpxChannelFeedsEntryBar(
    channels: List<Pair<InstalledBpxRecord, BpxMount>>,
    onOpenVideo: (bvid: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (channels.isEmpty()) return
    val channelLauncher = LocalBpxChannelLauncher.current
    var activeChannel by remember { mutableStateOf<Pair<InstalledBpxRecord, BpxMount>?>(null) }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(
            items = channels,
            key = { (rec, mount) -> "${rec.manifest.id}:${mount.id}" },
            contentType = { "bpx_channel_feed_chip" },
        ) { entry ->
            val (rec, mount) = entry
            val label = mount.title.ifBlank { rec.manifest.name }
            AppSurface(
                onClick = {
                    if (channelLauncher != null) {
                        channelLauncher(rec.manifest.id, mount.id)
                    } else {
                        activeChannel = entry
                    }
                },
                shape = AppShapes.container(ContainerLevel.Chip),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
            ) {
                AppText(
                    text = "频道 · $label",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }

    activeChannel?.let { (rec, mount) ->
        BpxChannelFeedSheet(
            record = rec,
            mount = mount,
            onDismiss = { activeChannel = null },
            onOpenVideo = onOpenVideo,
        )
    }
}

@Composable
internal fun BpxChannelFeedSheet(
    record: InstalledBpxRecord,
    mount: BpxMount,
    onDismiss: () -> Unit,
    onOpenVideo: (bvid: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.88f
    var items by remember(record.manifest.id, mount.id) { mutableStateOf<List<BpxFeedItem>>(emptyList()) }
    var categories by remember(record.manifest.id, mount.id) { mutableStateOf<List<BpxChannelCategory>>(emptyList()) }
    var activeFilter by remember(record.manifest.id, mount.id) { mutableStateOf<String?>(null) }
    var layoutMode by remember(record.manifest.id, mount.id) { mutableStateOf("list") }
    var userPinnedLayout by remember(record.manifest.id, mount.id) { mutableStateOf(false) }
    var page by remember(record.manifest.id, mount.id) { mutableIntStateOf(1) }
    var nextCursor by remember(record.manifest.id, mount.id) { mutableStateOf<String?>(null) }
    var hasMore by remember(record.manifest.id, mount.id) { mutableStateOf(false) }
    var loading by remember(record.manifest.id, mount.id) { mutableStateOf(false) }
    var error by remember(record.manifest.id, mount.id) { mutableStateOf<String?>(null) }
    var emptyHint by remember(record.manifest.id, mount.id) { mutableStateOf<String?>(null) }
    var activeDetailItem by remember(record.manifest.id, mount.id) { mutableStateOf<BpxFeedItem?>(null) }
    var showInChannelSearch by remember(record.manifest.id, mount.id) { mutableStateOf(false) }

    val searchMount = remember(record) { record.manifest.mounts.firstOrNull { it.slot == "search.source" } }
    val detailMount = remember(record) { record.manifest.mounts.firstOrNull { it.slot == "media.detail" } }

    fun loadPage(targetPage: Int, cursor: String?, append: Boolean, filterOverride: String? = activeFilter) {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            BpxSandboxRuntime.runChannelFeed(
                context = context,
                record = record,
                mount = mount,
                page = targetPage,
                cursor = cursor,
                filter = filterOverride,
            ).onSuccess { result ->
                items = if (append) items + result.items else result.items
                page = targetPage
                nextCursor = result.nextCursor
                hasMore = result.hasMore
                emptyHint = result.emptyHint
                if (result.categories.isNotEmpty()) {
                    categories = result.categories
                    if (activeFilter == null) activeFilter = result.categories.first().id
                }
                if (!userPinnedLayout && !result.layout.isNullOrBlank()) {
                    layoutMode = result.layout.lowercase()
                }
            }.onFailure { err ->
                error = err.message ?: "频道加载失败"
            }
            loading = false
        }
    }

    LaunchedEffect(record.manifest.id, mount.id) {
        loadPage(1, null, append = false, filterOverride = null)
    }

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = mount.title.ifBlank { record.manifest.name },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = "独立频道（channel.feed）· ${record.manifest.name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (searchMount != null) {
                        AppIconButton(onClick = { showInChannelSearch = true }) {
                            AppIcon(rememberAppSearchIcon(), contentDescription = "频道内搜索")
                        }
                    }
                    AppIconButton(
                        onClick = {
                            userPinnedLayout = true
                            layoutMode = if (layoutMode == "list") "grid" else "list"
                        },
                    ) {
                        AppIcon(
                            if (layoutMode == "list") rememberAppGridLayoutIcon() else rememberAppListLayoutIcon(),
                            contentDescription = "切换布局",
                        )
                    }
                    if (loading) AppCircularProgressIndicator(modifier = Modifier.size(18.dp))
                    else AppTextButton(onClick = { loadPage(1, null, append = false) }) {
                        AppText("刷新")
                    }
                }
            }
            if (categories.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        items = categories,
                        key = { it.id },
                        contentType = { "bpx_channel_cat" },
                    ) { cat ->
                        AppFilterChip(
                            selected = activeFilter == cat.id,
                            onClick = {
                                if (activeFilter != cat.id) {
                                    activeFilter = cat.id
                                    loadPage(1, null, append = false, filterOverride = cat.id)
                                }
                            },
                            label = { AppText(cat.title.ifBlank { cat.id }) },
                        )
                    }
                }
            }
            BpxFeedListBody(
                record = record,
                items = items,
                layoutMode = layoutMode,
                loading = loading,
                error = error,
                emptyHint = emptyHint ?: "暂无内容",
                hasMore = hasMore,
                onLoadMore = { loadPage(page + 1, nextCursor, append = true) },
                onOpenVideo = onOpenVideo,
                onOpenDetail = if (detailMount != null) { item -> activeDetailItem = item } else null,
                onDismiss = onDismiss,
                modifier = Modifier.weight(1f, fill = false),
            )
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                AppTextButton(onClick = onDismiss) { AppText("关闭") }
            }
        }
    }

    val currentDetail = activeDetailItem
    if (currentDetail != null && detailMount != null) {
        BpxMediaDetailSheet(
            record = record,
            detailMount = detailMount,
            seedItem = currentDetail,
            onDismiss = { activeDetailItem = null },
            onOpenVideo = onOpenVideo,
            onOpenNestedDetail = { next -> activeDetailItem = next },
        )
    }

    if (showInChannelSearch && searchMount != null) {
        BpxSearchSourceSheet(
            record = record,
            mount = searchMount,
            initialQuery = "",
            onDismiss = { showInChannelSearch = false },
            onOpenVideo = onOpenVideo,
        )
    }
}

/**
 * 主搜索页聚合扩展源入口条：
 * - 无启用中的 `search.source` 扩展或搜索词为空时零占用直接返回；
 * - 点击任一扩展源立即带上当前搜索词执行分页检索。
 */
@Composable
internal fun BpxSearchSourcesEntryBar(
    query: String,
    onOpenVideo: (bvid: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LaunchedEffect(context) { BpxInstaller.ensureLoaded(context) }
    val paused by PluginSafety.paused.collectAsState()
    val extensions by BpxInstaller.extensionsFlow.collectAsState()
    val sources = remember(extensions, paused) {
        if (paused) emptyList()
        else extensions.flatMap { rec ->
            if (!rec.enabled || rec.format != "js" || rec.manifest.bpxVersion != 2) emptyList()
            else rec.manifest.mounts
                .filter { it.slot == "search.source" }
                .sortedByDescending { it.priority }
                .map { mount -> rec to mount }
        }
    }
    val trimmedQuery = query.trim()
    if (sources.isEmpty() || trimmedQuery.isEmpty()) return

    var activeSource by remember { mutableStateOf<Pair<InstalledBpxRecord, BpxMount>?>(null) }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(
            items = sources,
            key = { (rec, mount) -> "${rec.manifest.id}:${mount.id}" },
            contentType = { "bpx_search_source_chip" },
        ) { source ->
            val (rec, mount) = source
            val label = mount.title.ifBlank { rec.manifest.name }
            AppSurface(
                onClick = { activeSource = source },
                shape = AppShapes.container(ContainerLevel.Chip),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
            ) {
                AppText(
                    text = "扩展搜 · $label",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }

    activeSource?.let { (rec, mount) ->
        BpxSearchSourceSheet(
            record = rec,
            mount = mount,
            initialQuery = trimmedQuery,
            onDismiss = { activeSource = null },
            onOpenVideo = onOpenVideo,
        )
    }
}

@Composable
internal fun BpxSearchSourceSheet(
    record: InstalledBpxRecord,
    mount: BpxMount,
    initialQuery: String = "",
    onDismiss: () -> Unit,
    onOpenVideo: (bvid: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.88f
    var query by remember(record.manifest.id, mount.id, initialQuery) { mutableStateOf(initialQuery) }
    var items by remember(record.manifest.id, mount.id, initialQuery) { mutableStateOf<List<BpxFeedItem>>(emptyList()) }
    var layoutMode by remember(record.manifest.id, mount.id) { mutableStateOf("list") }
    var page by remember(record.manifest.id, mount.id, initialQuery) { mutableIntStateOf(1) }
    var hasMore by remember(record.manifest.id, mount.id, initialQuery) { mutableStateOf(false) }
    var loading by remember(record.manifest.id, mount.id, initialQuery) { mutableStateOf(false) }
    var error by remember(record.manifest.id, mount.id, initialQuery) { mutableStateOf<String?>(null) }
    var searched by remember(record.manifest.id, mount.id, initialQuery) { mutableStateOf(false) }
    var activeDetailItem by remember(record.manifest.id, mount.id) { mutableStateOf<BpxFeedItem?>(null) }
    val detailMount = remember(record) { record.manifest.mounts.firstOrNull { it.slot == "media.detail" } }

    fun executeSearch(targetPage: Int, append: Boolean, explicitQuery: String = query) {
        val trimmed = explicitQuery.trim()
        if (trimmed.isEmpty() || loading) return
        loading = true
        error = null
        searched = true
        scope.launch {
            BpxSandboxRuntime.runSearchSource(
                context = context,
                record = record,
                mount = mount,
                query = trimmed,
                page = targetPage,
            ).onSuccess { result ->
                items = if (append) items + result.items else result.items
                page = targetPage
                hasMore = result.hasMore
                result.layout?.takeIf { it.isNotBlank() }?.let { layoutMode = it.lowercase() }
            }.onFailure { err ->
                error = err.message ?: "搜索失败"
            }
            loading = false
        }
    }

    LaunchedEffect(record.manifest.id, mount.id, initialQuery) {
        if (initialQuery.isNotBlank()) {
            executeSearch(1, append = false, explicitQuery = initialQuery)
        }
    }

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column {
                AppText(
                    text = mount.title.ifBlank { record.manifest.name },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AppContentColors.primaryText(),
                )
                AppText(
                    text = "聚合搜索源（search.source）· ${record.manifest.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppOutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    labelText = "关键词",
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                AppPrimaryButton(
                    text = "搜索",
                    enabled = query.isNotBlank() && !loading,
                    isLoading = loading,
                    onClick = { executeSearch(1, append = false) },
                )
            }
            if (searched) {
                BpxFeedListBody(
                    record = record,
                    items = items,
                    layoutMode = layoutMode,
                    loading = loading,
                    error = error,
                    emptyHint = "没有找到匹配内容",
                    hasMore = hasMore,
                    onLoadMore = { executeSearch(page + 1, append = true) },
                    onOpenVideo = onOpenVideo,
                    onOpenDetail = if (detailMount != null) { item -> activeDetailItem = item } else null,
                    onDismiss = onDismiss,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                AppTextButton(onClick = onDismiss) { AppText("关闭") }
            }
        }
    }

    val currentDetail = activeDetailItem
    if (currentDetail != null && detailMount != null) {
        BpxMediaDetailSheet(
            record = record,
            detailMount = detailMount,
            seedItem = currentDetail,
            onDismiss = { activeDetailItem = null },
            onOpenVideo = onOpenVideo,
            onOpenNestedDetail = { next -> activeDetailItem = next },
        )
    }
}

@Composable
private fun BpxFeedListBody(
    record: InstalledBpxRecord,
    items: List<BpxFeedItem>,
    layoutMode: String,
    loading: Boolean,
    error: String?,
    emptyHint: String,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    onOpenVideo: (bvid: String) -> Unit,
    onOpenDetail: ((BpxFeedItem) -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val externalMediaLauncher = LocalExternalMediaLauncher.current

    fun handleItemClick(item: BpxFeedItem) {
        val bvid = item.bvid?.takeIf { it.isNotBlank() }
        val uri = item.openUri?.takeIf { it.isNotBlank() }
        when {
            bvid != null -> {
                onDismiss()
                onOpenVideo(bvid)
            }
            item.hasExternalDetail && onOpenDetail != null -> {
                onOpenDetail(item)
            }
            item.isExternalPlayable -> {
                val launcher = externalMediaLauncher
                if (launcher == null) {
                    AppStatusPillBus.showOrToast(context, "当前页面不支持站内外部媒体播放")
                } else {
                    val launched = launchBpxFeedItemPlayback(
                        record = record,
                        target = item,
                        siblingItems = items,
                        onLaunch = { launchId ->
                            onDismiss()
                            launcher(launchId)
                        },
                    )
                    if (!launched) {
                        AppStatusPillBus.showOrToast(context, "该扩展未获准站内外部播放或缺少播放解析器")
                    }
                }
            }
            uri != null -> {
                val allowed = runCatching {
                    record.manifest.permissions.checkAction(BpxActionMenuResult(openUri = uri))
                }.isSuccess
                if (allowed) openBpxLink(context, uri)
                else AppStatusPillBus.showOrToast(context, "该扩展未获准打开外部链接")
            }
        }
    }

    if (error != null) {
        AppSurface(
            shape = AppShapes.container(ContainerLevel.Card),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AppText(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp),
            )
        }
    }
    if (items.isEmpty() && !loading && error == null) {
        AppText(
            text = emptyHint,
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.padding(vertical = 18.dp),
        )
        return
    }
    if (layoutMode == "grid" || layoutMode == "poster") {
        val isPoster = layoutMode == "poster"
        val columns = if (isPoster) 3 else 2
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            gridItemsIndexed(
                items = items,
                key = { index, item -> "${item.id.ifBlank { item.bvid ?: item.title }}:$index" },
                contentType = { _, _ -> "bpx_feed_grid_item" },
            ) { _, item ->
                BpxFeedGridCard(
                    item = item,
                    isPoster = isPoster,
                    onClick = { handleItemClick(item) },
                )
            }
            if (hasMore) {
                item(key = "bpx-feed-load-more", span = { GridItemSpan(columns) }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        AppTextButton(enabled = !loading, onClick = onLoadMore) {
                            AppText(if (loading) "加载中…" else "加载更多")
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(
            items = items,
            key = { index, item -> "${item.id.ifBlank { item.bvid ?: item.title }}:$index" },
            contentType = { _, _ -> "bpx_feed_item" },
        ) { _, item ->
            BpxFeedListRowCard(item = item, onClick = { handleItemClick(item) })
        }
        if (hasMore) {
            item(key = "bpx-feed-load-more") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    AppTextButton(enabled = !loading, onClick = onLoadMore) {
                        AppText(if (loading) "加载中…" else "加载更多")
                    }
                }
            }
        }
    }
}

@Composable
private fun BpxFeedListRowCard(
    item: BpxFeedItem,
    onClick: () -> Unit,
) {
    AppSurface(
        onClick = onClick,
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!item.coverUrl.isNullOrBlank()) {
                Box {
                    PageAwareAsyncImage(
                        model = item.coverUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(108.dp)
                            .aspectRatio(16f / 10f)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    BpxFeedCoverBadge(item = item, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (item.isLive || item.mediaKind == "live") {
                        AppSurface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFFE53935),
                        ) {
                            AppText(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    AppText(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.primaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                val metaLine = listOfNotNull(
                    item.badge?.takeIf { it.isNotBlank() },
                    item.authorName?.takeIf { it.isNotBlank() },
                    item.publishedAt?.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (metaLine.isNotBlank()) {
                    AppText(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val subLine = item.epgNow?.takeIf { it.isNotBlank() }?.let { "正在播出：$it" }
                    ?: item.subtitle?.takeIf { it.isNotBlank() }
                if (subLine != null) {
                    AppText(
                        text = subLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun BpxFeedGridCard(
    item: BpxFeedItem,
    isPoster: Boolean,
    onClick: () -> Unit,
) {
    AppSurface(
        onClick = onClick,
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!item.coverUrl.isNullOrBlank()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    PageAwareAsyncImage(
                        model = item.coverUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(if (isPoster) 2f / 3f else 16f / 10f)
                            .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)),
                    )
                    BpxFeedCoverBadge(item = item, modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))
                }
            }
            Column(
                modifier = Modifier.padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                AppText(
                    text = item.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val info = item.epgNow?.takeIf { it.isNotBlank() }
                    ?: item.authorName?.takeIf { it.isNotBlank() }
                    ?: item.badge?.takeIf { it.isNotBlank() }
                if (info != null) {
                    AppText(
                        text = info,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun BpxFeedCoverBadge(
    item: BpxFeedItem,
    modifier: Modifier = Modifier,
) {
    val text = when {
        item.isLive || item.mediaKind == "live" -> "LIVE"
        item.durationSec != null && item.durationSec > 0L -> formatMediaDuration(item.durationSec)
        !item.badge.isNullOrBlank() -> item.badge
        else -> null
    } ?: return
    val bg = if (item.isLive || item.mediaKind == "live") Color(0xFFE53935) else Color.Black.copy(alpha = 0.68f)
    AppSurface(
        shape = RoundedCornerShape(4.dp),
        color = bg,
        modifier = modifier,
    ) {
        AppText(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}
