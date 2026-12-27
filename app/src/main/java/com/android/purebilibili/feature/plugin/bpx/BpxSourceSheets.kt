@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.plugin.bpx.BpxActionMenuResult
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
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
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
                onClick = { activeChannel = entry },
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
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.84f
    var items by remember(record.manifest.id, mount.id) { mutableStateOf<List<BpxFeedItem>>(emptyList()) }
    var page by remember(record.manifest.id, mount.id) { mutableIntStateOf(1) }
    var nextCursor by remember(record.manifest.id, mount.id) { mutableStateOf<String?>(null) }
    var hasMore by remember(record.manifest.id, mount.id) { mutableStateOf(false) }
    var loading by remember(record.manifest.id, mount.id) { mutableStateOf(false) }
    var error by remember(record.manifest.id, mount.id) { mutableStateOf<String?>(null) }
    var emptyHint by remember(record.manifest.id, mount.id) { mutableStateOf<String?>(null) }

    fun loadPage(targetPage: Int, cursor: String?, append: Boolean) {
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
            ).onSuccess { result ->
                items = if (append) items + result.items else result.items
                page = targetPage
                nextCursor = result.nextCursor
                hasMore = result.hasMore
                emptyHint = result.emptyHint
            }.onFailure { err ->
                error = err.message ?: "频道加载失败"
            }
            loading = false
        }
    }

    LaunchedEffect(record.manifest.id, mount.id) {
        loadPage(1, null, append = false)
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
                if (loading) AppCircularProgressIndicator(modifier = Modifier.size(18.dp))
                else AppTextButton(onClick = { loadPage(1, null, append = false) }) {
                    AppText("刷新")
                }
            }
            BpxFeedListBody(
                record = record,
                items = items,
                loading = loading,
                error = error,
                emptyHint = emptyHint ?: "暂无内容",
                hasMore = hasMore,
                onLoadMore = { loadPage(page + 1, nextCursor, append = true) },
                onOpenVideo = onOpenVideo,
                onDismiss = onDismiss,
                modifier = Modifier.weight(1f, fill = false),
            )
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                AppTextButton(onClick = onDismiss) { AppText("关闭") }
            }
        }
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
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.84f
    var query by remember(record.manifest.id, mount.id, initialQuery) { mutableStateOf(initialQuery) }
    var items by remember(record.manifest.id, mount.id, initialQuery) { mutableStateOf<List<BpxFeedItem>>(emptyList()) }
    var page by remember(record.manifest.id, mount.id, initialQuery) { mutableIntStateOf(1) }
    var hasMore by remember(record.manifest.id, mount.id, initialQuery) { mutableStateOf(false) }
    var loading by remember(record.manifest.id, mount.id, initialQuery) { mutableStateOf(false) }
    var error by remember(record.manifest.id, mount.id, initialQuery) { mutableStateOf<String?>(null) }
    var searched by remember(record.manifest.id, mount.id, initialQuery) { mutableStateOf(false) }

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
                    loading = loading,
                    error = error,
                    emptyHint = "没有找到匹配内容",
                    hasMore = hasMore,
                    onLoadMore = { executeSearch(page + 1, append = true) },
                    onOpenVideo = onOpenVideo,
                    onDismiss = onDismiss,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                AppTextButton(onClick = onDismiss) { AppText("关闭") }
            }
        }
    }
}

@Composable
private fun BpxFeedListBody(
    record: InstalledBpxRecord,
    items: List<BpxFeedItem>,
    loading: Boolean,
    error: String?,
    emptyHint: String,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    onOpenVideo: (bvid: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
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
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(
            items = items,
            key = { index, item -> "${item.id.ifBlank { item.bvid ?: item.title }}:$index" },
            contentType = { _, _ -> "bpx_feed_item" },
        ) { _, item ->
            AppSurface(
                onClick = {
                    val bvid = item.bvid?.takeIf { it.isNotBlank() }
                    val uri = item.openUri?.takeIf { it.isNotBlank() }
                    when {
                        bvid != null -> {
                            onDismiss()
                            onOpenVideo(bvid)
                        }
                        uri != null -> {
                            val allowed = runCatching {
                                record.manifest.permissions.checkAction(BpxActionMenuResult(openUri = uri))
                            }.isSuccess
                            if (allowed) openBpxLink(context, uri)
                            else AppStatusPillBus.showOrToast(context, "该扩展未获准打开外部链接")
                        }
                    }
                },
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
                        PageAwareAsyncImage(
                            model = item.coverUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(104.dp)
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        AppText(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = AppContentColors.primaryText(),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                        item.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                            AppText(
                                text = sub,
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
