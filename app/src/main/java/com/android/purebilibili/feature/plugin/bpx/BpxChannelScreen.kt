@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.bpx.BpxActionMenuResult
import com.android.purebilibili.core.plugin.bpx.BpxChannelCategory
import com.android.purebilibili.core.plugin.bpx.BpxExternalMediaStore
import com.android.purebilibili.core.plugin.bpx.BpxFavoriteMediaItem
import com.android.purebilibili.core.plugin.bpx.BpxFeedItem
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.plugin.bpx.BpxMediaProgressRecord
import com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.plugin.bpx.checkAction
import com.android.purebilibili.core.plugin.js.ExternalMediaBpxResolver
import com.android.purebilibili.core.plugin.js.ExternalMediaLaunchStore
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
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
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppBookmarkIcon
import com.android.purebilibili.core.ui.rememberAppClearIcon
import com.android.purebilibili.core.ui.rememberAppGridLayoutIcon
import com.android.purebilibili.core.ui.rememberAppListLayoutIcon
import com.android.purebilibili.core.ui.rememberAppRefreshIcon
import com.android.purebilibili.core.ui.rememberAppSearchIcon
import com.android.purebilibili.core.ui.rememberAppSettingsIcon
import com.android.purebilibili.core.util.LocalWindowSizeClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 全屏原生 BPX 频道页：
 * - 支持分类筛选、频道内实时检索、列表 / 网格 / 海报布局切换与无限分页；
 * - 集成当前扩展的「常看收藏」与「继续观看（断点续播）」快捷入口；
 * - 点击条目无缝进入站内通用外部播放器（自动带入频道/剧集列表）、媒体详情页或 B 站视频页。
 */
@Composable
fun BpxChannelScreen(
    extensionId: String,
    mountId: String,
    onBack: () -> Unit,
    onOpenVideo: (bvid: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val externalMediaLauncher = LocalExternalMediaLauncher.current
    val windowSizeClass = LocalWindowSizeClass.current
    val uiStyle = LocalAppUiStyle.current
    val menuHaptic = rememberAppHapticFeedback(AppHapticScene.MENUS)
    val controlHaptic = rememberAppHapticFeedback(AppHapticScene.CONTROLS)
    val actionHaptic = rememberAppHapticFeedback(AppHapticScene.VIDEO_ACTIONS)
    val refreshHaptic = rememberAppHapticFeedback(AppHapticScene.REFRESH)

    LaunchedEffect(context) {
        withContext(Dispatchers.IO) {
            BpxInstaller.ensureLoaded(context)
            BpxExternalMediaStore.ensureLoaded(context)
        }
    }
    val extensions by BpxInstaller.extensionsFlow.collectAsState()
    val mediaState by BpxExternalMediaStore.stateFlow.collectAsState()
    val record = remember(extensions, extensionId) {
        extensions.firstOrNull { it.manifest.id == extensionId && it.enabled }
    }
    val mount = remember(record, mountId) {
        record?.manifest?.mounts?.firstOrNull { m ->
            m.slot == "channel.feed" && (mountId.isBlank() || m.id == mountId)
        } ?: record?.manifest?.mounts?.firstOrNull { it.slot == "channel.feed" }
    }
    val searchMount = remember(record) { record?.manifest?.mounts?.firstOrNull { it.slot == "search.source" } }
    val detailMount = remember(record) { record?.manifest?.mounts?.firstOrNull { it.slot == "media.detail" } }

    val extensionFavorites = remember(mediaState.favorites, extensionId) {
        mediaState.favorites.filter { it.extensionId == extensionId }
    }
    val extensionProgress = remember(mediaState.progress, extensionId) {
        mediaState.progress.filter { it.extensionId == extensionId }.take(10)
    }

    var items by remember(extensionId, mountId) { mutableStateOf<List<BpxFeedItem>>(emptyList()) }
    var categories by remember(extensionId, mountId) { mutableStateOf<List<BpxChannelCategory>>(emptyList()) }
    var activeFilter by remember(extensionId, mountId) { mutableStateOf<String?>(null) }
    var layoutMode by remember(extensionId, mountId) { mutableStateOf("list") }
    var userPinnedLayout by remember(extensionId, mountId) { mutableStateOf(false) }
    var page by remember(extensionId, mountId) { mutableIntStateOf(1) }
    var nextCursor by remember(extensionId, mountId) { mutableStateOf<String?>(null) }
    var hasMore by remember(extensionId, mountId) { mutableStateOf(false) }
    var loading by remember(extensionId, mountId) { mutableStateOf(false) }
    var error by remember(extensionId, mountId) { mutableStateOf<String?>(null) }
    var emptyHint by remember(extensionId, mountId) { mutableStateOf<String?>(null) }
    var activeDetailItem by remember(extensionId, mountId) { mutableStateOf<BpxFeedItem?>(null) }
    var showSettingsSheet by remember(extensionId, mountId) { mutableStateOf(false) }

    var searchExpanded by remember(extensionId, mountId) { mutableStateOf(false) }
    var searchQuery by remember(extensionId, mountId) { mutableStateOf("") }
    var isSearchMode by remember(extensionId, mountId) { mutableStateOf(false) }

    fun loadFeedPage(targetPage: Int, cursor: String?, append: Boolean, filterOverride: String? = activeFilter) {
        val rec = record ?: return
        val m = mount ?: return
        if (loading) return
        loading = true
        error = null
        isSearchMode = false
        scope.launch {
            BpxSandboxRuntime.runChannelFeed(
                context = context,
                record = rec,
                mount = m,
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

    fun executeChannelSearch(targetPage: Int, append: Boolean) {
        val rec = record ?: return
        val sm = searchMount ?: return
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty() || loading) return
        loading = true
        error = null
        isSearchMode = true
        scope.launch {
            BpxSandboxRuntime.runSearchSource(
                context = context,
                record = rec,
                mount = sm,
                query = trimmed,
                page = targetPage,
            ).onSuccess { result ->
                items = if (append) items + result.items else result.items
                page = targetPage
                hasMore = result.hasMore
                emptyHint = "没有找到与「$trimmed」匹配的内容"
                if (!userPinnedLayout && !result.layout.isNullOrBlank()) {
                    layoutMode = result.layout.lowercase()
                }
            }.onFailure { err ->
                error = err.message ?: "搜索失败"
            }
            loading = false
        }
    }

    LaunchedEffect(record?.manifest?.id, mount?.id) {
        if (record != null && mount != null) {
            loadFeedPage(1, null, append = false, filterOverride = null)
        }
    }

    fun handleItemClick(item: BpxFeedItem) {
        val rec = record ?: return
        val bvid = item.bvid?.takeIf { it.isNotBlank() }
        val uri = item.openUri?.takeIf { it.isNotBlank() }
        when {
            bvid != null -> onOpenVideo(bvid)
            item.hasExternalDetail && detailMount != null -> activeDetailItem = item
            item.isExternalPlayable -> {
                val launcher = externalMediaLauncher
                if (launcher == null) {
                    AppStatusPillBus.showOrToast(context, "当前页面不支持站内外部播放")
                } else {
                    val launched = launchBpxFeedItemPlayback(
                        record = rec,
                        target = item,
                        siblingItems = items,
                        onLaunch = launcher,
                    )
                    if (!launched) {
                        AppStatusPillBus.showOrToast(context, "该扩展未获准站内播放或缺少播放解析器")
                    }
                }
            }
            uri != null -> {
                val allowed = runCatching {
                    rec.manifest.permissions.checkAction(BpxActionMenuResult(openUri = uri))
                }.isSuccess
                if (allowed) openBpxLink(context, uri)
                else AppStatusPillBus.showOrToast(context, "该扩展未获准打开外部链接")
            }
        }
    }

    fun launchFavoriteItem(fav: BpxFavoriteMediaItem) {
        val rec = record ?: return
        if (!fav.detailId.isNullOrBlank() && detailMount != null) {
            activeDetailItem = BpxFeedItem(
                id = fav.itemId,
                detailId = fav.detailId,
                mediaId = fav.mediaId,
                title = fav.title,
                subtitle = fav.subtitle,
                coverUrl = fav.coverUrl,
                mediaKind = fav.mediaKind,
                isLive = fav.isLive,
                meta = fav.meta,
            )
            return
        }
        val matchingInFeed = items.firstOrNull {
            it.id == fav.itemId || (fav.mediaId != null && it.mediaId == fav.mediaId)
        }
        if (matchingInFeed != null) {
            handleItemClick(matchingInFeed)
            return
        }
        val launcher = externalMediaLauncher ?: return
        val resolveMount = rec.manifest.mounts.firstOrNull { it.slot == "media.resolve" } ?: run {
            AppStatusPillBus.showOrToast(context, "该收藏项需先在列表中加载后播放")
            return
        }
        val launchId = ExternalMediaLaunchStore.putUniversal(
            title = fav.title,
            subtitle = fav.subtitle,
            coverUrl = fav.coverUrl,
            isLive = fav.isLive,
            mediaKind = fav.mediaKind,
            bpxResolver = ExternalMediaBpxResolver(rec.manifest.id, resolveMount.id),
            mediaId = fav.mediaId ?: fav.itemId,
            meta = fav.meta,
        )
        launcher(launchId)
    }

    fun launchResumeRecord(progress: BpxMediaProgressRecord) {
        val rec = record ?: return
        val launcher = externalMediaLauncher ?: return
        val resolveMount = rec.manifest.mounts.firstOrNull { it.slot == "media.resolve" } ?: run {
            AppStatusPillBus.showOrToast(context, "该扩展缺少播放解析器")
            return
        }
        val launchId = ExternalMediaLaunchStore.putUniversal(
            title = progress.title,
            subtitle = progress.subtitle,
            coverUrl = progress.coverUrl,
            isLive = false,
            mediaKind = progress.mediaKind,
            bpxResolver = ExternalMediaBpxResolver(rec.manifest.id, resolveMount.id),
            mediaId = progress.mediaId,
            episodeId = progress.episodeId.takeIf { it.isNotBlank() },
            meta = progress.meta,
        )
        launcher(launchId)
    }

    val pageTitle = mount?.title?.takeIf { it.isNotBlank() } ?: record?.manifest?.name ?: "扩展频道"

    AppScaffold(
        topBar = {
            AppTopBar(
                title = pageTitle,
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        AppIcon(rememberAppBackIcon(), contentDescription = stringResource(R.string.w15_back))
                    }
                },
                actions = {
                    if (searchMount != null) {
                        AppIconButton(
                            onClick = {
                                searchExpanded = !searchExpanded
                                if (!searchExpanded && isSearchMode) {
                                    searchQuery = ""
                                    loadFeedPage(1, null, append = false)
                                }
                            },
                        ) {
                            AppIcon(
                                if (searchExpanded) rememberAppClearIcon() else rememberAppSearchIcon(),
                                contentDescription = if (searchExpanded) "关闭搜索" else "频道内搜索",
                            )
                        }
                    }
                    AppIconButton(
                        onClick = {
                            controlHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            userPinnedLayout = true
                            layoutMode = when (layoutMode) {
                                "list" -> "grid"
                                "grid" -> "poster"
                                else -> "list"
                            }
                        },
                    ) {
                        AppIcon(
                            if (layoutMode == "list") rememberAppGridLayoutIcon() else rememberAppListLayoutIcon(),
                            contentDescription = "切换布局",
                        )
                    }
                    if (record != null && record.manifest.settings.isNotEmpty()) {
                        AppIconButton(onClick = { showSettingsSheet = true }) {
                            AppIcon(rememberAppSettingsIcon(), contentDescription = "扩展配置")
                        }
                    }
                    AppIconButton(
                        onClick = {
                            refreshHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            if (isSearchMode) executeChannelSearch(1, append = false)
                            else loadFeedPage(1, null, append = false)
                        },
                    ) {
                        AppIcon(rememberAppRefreshIcon(), contentDescription = "刷新")
                    }
                },
            )
        },
    ) { padding ->
        if (record == null || mount == null) {
            Box(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                AppText(
                    text = "扩展频道不可用或已停用",
                    color = AppContentColors.secondaryText(),
                )
            }
            return@AppScaffold
        }

        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            if (searchExpanded && searchMount != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppOutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        labelText = "搜索 ${record.manifest.name}",
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    AppPrimaryButton(
                        text = "搜索",
                        enabled = searchQuery.isNotBlank() && !loading,
                        isLoading = loading && isSearchMode,
                        onClick = { executeChannelSearch(1, append = false) },
                    )
                }
            }

            if (extensionFavorites.isNotEmpty() && !isSearchMode) {
                BpxChannelQuickFavoritesStrip(
                    favorites = extensionFavorites,
                    onOpenFavorite = ::launchFavoriteItem,
                )
            }

            if (extensionProgress.isNotEmpty() && !isSearchMode) {
                BpxChannelResumeStrip(
                    records = extensionProgress,
                    onResume = ::launchResumeRecord,
                )
            }

            if (categories.isNotEmpty() && !isSearchMode) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = categories,
                        key = { it.id },
                        contentType = { "bpx_full_cat" },
                    ) { cat ->
                        AppFilterChip(
                            selected = activeFilter == cat.id,
                            onClick = {
                                if (activeFilter != cat.id) {
                                    menuHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeFilter = cat.id
                                    loadFeedPage(1, null, append = false, filterOverride = cat.id)
                                }
                            },
                            label = { AppText(cat.title.ifBlank { cat.id }) },
                        )
                    }
                }
            }

            if (error != null) {
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    AppText(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (loading && items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AppCircularProgressIndicator(modifier = Modifier.size(32.dp))
                }
            } else if (items.isEmpty() && error == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AppText(
                        text = emptyHint ?: "暂无内容",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText(),
                    )
                }
            } else {
                val favoriteIds = remember(extensionFavorites) { extensionFavorites.map { it.itemId }.toSet() }
                val onToggleFavorite: (BpxFeedItem) -> Unit = { item ->
                    actionHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    val itemId = item.id.ifBlank { item.mediaId ?: item.detailId ?: item.title }
                    scope.launch(Dispatchers.IO) {
                        val added = BpxExternalMediaStore.toggleFavorite(
                            context = context,
                            item = BpxFavoriteMediaItem(
                                extensionId = record.manifest.id,
                                itemId = itemId,
                                mediaId = item.mediaId,
                                detailId = item.detailId,
                                title = item.title,
                                subtitle = item.epgNow ?: item.subtitle,
                                coverUrl = item.coverUrl,
                                mediaKind = item.mediaKind,
                                isLive = item.isLive || item.mediaKind == "live",
                                meta = item.meta,
                                savedAtMs = System.currentTimeMillis(),
                            ),
                        )
                        withContext(Dispatchers.Main) {
                            AppStatusPillBus.showOrToast(context, if (added) "已收藏「${item.title}」" else "已取消收藏")
                        }
                    }
                }
                val isWide = windowSizeClass.isExpandedScreen
                val layoutAnimSpec = remember(uiStyle) { AppMotionTokens.resolveStandardSpec<Float>(uiStyle) }
                AnimatedContent(
                    targetState = layoutMode,
                    transitionSpec = { fadeIn(layoutAnimSpec) togetherWith fadeOut(layoutAnimSpec) },
                    label = "bpx_channel_layout_switch",
                    modifier = Modifier.weight(1f),
                ) { currentLayout ->
                    BpxChannelFullFeedContent(
                        items = items,
                        layoutMode = currentLayout,
                        isWideScreen = isWide,
                        favoriteIds = favoriteIds,
                        canFavorite = record.manifest.permissions.externalPlayback,
                        hasMore = hasMore,
                        loading = loading,
                        onItemClick = ::handleItemClick,
                        onToggleFavorite = onToggleFavorite,
                        onLoadMore = {
                            if (isSearchMode) executeChannelSearch(page + 1, append = true)
                            else loadFeedPage(page + 1, nextCursor, append = true)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    val currentDetail = activeDetailItem
    if (currentDetail != null && record != null && detailMount != null) {
        BpxMediaDetailSheet(
            record = record,
            detailMount = detailMount,
            seedItem = currentDetail,
            onDismiss = { activeDetailItem = null },
            onOpenVideo = onOpenVideo,
            onOpenNestedDetail = { next -> activeDetailItem = next },
        )
    }

    if (showSettingsSheet && record != null) {
        BpxSettingsModalSheet(
            record = record,
            onDismiss = { showSettingsSheet = false },
            onSave = { nextValues ->
                scope.launch {
                    runCatching {
                        BpxInstaller.updateSettings(context, record, nextValues)
                    }.onSuccess {
                        showSettingsSheet = false
                        AppStatusPillBus.showOrToast(context, "配置已保存，正在刷新频道…")
                        loadFeedPage(1, null, append = false)
                    }.onFailure { err ->
                        AppStatusPillBus.showOrToast(context, err.message ?: "配置保存失败")
                    }
                }
            },
        )
    }
}

@Composable
private fun BpxChannelQuickFavoritesStrip(
    favorites: List<BpxFavoriteMediaItem>,
    onOpenFavorite: (BpxFavoriteMediaItem) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AppText(
            text = "常看收藏",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = favorites,
                key = { "fav:${it.compositeKey}" },
                contentType = { "bpx_fav_chip" },
            ) { fav ->
                AppSurface(
                    onClick = { onOpenFavorite(fav) },
                    shape = AppShapes.container(ContainerLevel.Chip),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (fav.isLive) {
                            AppText(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE53935),
                            )
                        }
                        AppText(
                            text = fav.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BpxChannelResumeStrip(
    records: List<BpxMediaProgressRecord>,
    onResume: (BpxMediaProgressRecord) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AppText(
            text = "继续观看",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = records,
                key = { "res:${it.compositeKey}" },
                contentType = { "bpx_resume_card" },
            ) { rec ->
                AppSurface(
                    onClick = { onResume(rec) },
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.width(196.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        AppText(
                            text = rec.title,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = AppContentColors.primaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppText(
                            text = "已看 ${formatMediaDuration(rec.positionMs / 1000L)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.accent(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BpxChannelFullFeedContent(
    items: List<BpxFeedItem>,
    layoutMode: String,
    isWideScreen: Boolean,
    favoriteIds: Set<String>,
    canFavorite: Boolean,
    hasMore: Boolean,
    loading: Boolean,
    onItemClick: (BpxFeedItem) -> Unit,
    onToggleFavorite: (BpxFeedItem) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (layoutMode == "grid" || layoutMode == "poster") {
        val isPoster = layoutMode == "poster"
        val columns = when {
            isPoster && isWideScreen -> 5
            isPoster -> 3
            isWideScreen -> 4
            else -> 2
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            gridItemsIndexed(
                items = items,
                key = { index, item -> "${item.id.ifBlank { item.bvid ?: item.title }}:$index" },
                contentType = { _, _ -> "bpx_channel_grid_card" },
            ) { _, item ->
                BpxChannelGridTile(
                    item = item,
                    isPoster = isPoster,
                    onClick = { onItemClick(item) },
                )
            }
            if (hasMore) {
                item(key = "bpx-channel-load-more", span = { GridItemSpan(columns) }) {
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(
            items = items,
            key = { index, item -> "${item.id.ifBlank { item.bvid ?: item.title }}:$index" },
            contentType = { _, _ -> "bpx_channel_list_row" },
        ) { _, item ->
            val itemKey = item.id.ifBlank { item.mediaId ?: item.detailId ?: item.title }
            val favorited = itemKey in favoriteIds
            AppSurface(
                onClick = { onItemClick(item) },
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
                                .width(112.dp)
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(8.dp)),
                        )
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
                            item.durationSec?.takeIf { it > 0L }?.let(::formatMediaDuration),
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
                    if (canFavorite && (item.isExternalPlayable || item.hasExternalDetail)) {
                        AppIconButton(onClick = { onToggleFavorite(item) }) {
                            AppIcon(
                                rememberAppBookmarkIcon(),
                                contentDescription = if (favorited) "取消收藏" else "收藏",
                                tint = if (favorited) AppContentColors.accent() else AppContentColors.secondaryText(),
                            )
                        }
                    }
                }
            }
        }
        if (hasMore) {
            item(key = "bpx-channel-load-more") {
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
private fun BpxChannelGridTile(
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
                    val tag = when {
                        item.isLive || item.mediaKind == "live" -> "LIVE"
                        item.durationSec != null && item.durationSec > 0L -> formatMediaDuration(item.durationSec)
                        !item.badge.isNullOrBlank() -> item.badge
                        else -> null
                    }
                    if (tag != null) {
                        val badgeBg = when {
                            item.isLive || item.mediaKind == "live" || item.badgeTone == "live" -> Color(0xFFE53935)
                            item.badgeTone == "accent" -> MaterialTheme.colorScheme.primary
                            item.badgeTone == "warning" -> Color(0xFFEF6C00)
                            item.badgeTone == "success" -> Color(0xFF2E7D32)
                            else -> Color.Black.copy(alpha = 0.68f)
                        }
                        AppSurface(
                            shape = RoundedCornerShape(4.dp),
                            color = badgeBg,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                        ) {
                            AppText(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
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
