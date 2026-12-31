@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.plugin.bpx.BpxExternalMediaStore
import com.android.purebilibili.core.plugin.bpx.BpxFavoriteMediaItem
import com.android.purebilibili.core.plugin.bpx.BpxFeedItem
import com.android.purebilibili.core.plugin.bpx.BpxMediaDetailResult
import com.android.purebilibili.core.plugin.bpx.BpxMount
import com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.rememberAppBookmarkIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BpxMediaDetailSheet(
    record: InstalledBpxRecord,
    detailMount: BpxMount,
    seedItem: BpxFeedItem,
    onDismiss: () -> Unit,
    onOpenVideo: (bvid: String) -> Unit,
    onOpenNestedDetail: (BpxFeedItem) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val externalMediaLauncher = LocalExternalMediaLauncher.current
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.88f
    val actionHaptic = rememberAppHapticFeedback(AppHapticScene.VIDEO_ACTIONS)
    val menuHaptic = rememberAppHapticFeedback(AppHapticScene.MENUS)

    var detail by remember(record.manifest.id, seedItem.detailId) { mutableStateOf<BpxMediaDetailResult?>(null) }
    var loading by remember(record.manifest.id, seedItem.detailId) { mutableStateOf(true) }
    var error by remember(record.manifest.id, seedItem.detailId) { mutableStateOf<String?>(null) }
    var selectedGroupIndex by remember(record.manifest.id, seedItem.detailId) { mutableIntStateOf(0) }
    val mediaStoreState by BpxExternalMediaStore.stateFlow.collectAsState()
    val favoriteKey = seedItem.detailId?.takeIf { it.isNotBlank() } ?: seedItem.id.ifBlank { seedItem.title }
    val isFavorited = remember(mediaStoreState.favorites, record.manifest.id, favoriteKey) {
        mediaStoreState.favorites.any { it.extensionId == record.manifest.id && it.itemId == favoriteKey }
    }

    fun loadDetail() {
        val targetDetailId = seedItem.detailId?.takeIf { it.isNotBlank() } ?: seedItem.id
        loading = true
        error = null
        scope.launch {
            BpxSandboxRuntime.runMediaDetail(
                context = context,
                record = record,
                mount = detailMount,
                detailId = targetDetailId,
                mediaId = seedItem.mediaId,
                itemTitle = seedItem.title,
                mediaKind = seedItem.mediaKind,
                meta = seedItem.meta,
            ).onSuccess { result ->
                detail = result
                selectedGroupIndex = 0
            }.onFailure { err ->
                error = err.message ?: "媒体详情加载失败"
            }
            loading = false
        }
    }

    LaunchedEffect(record.manifest.id, seedItem.detailId, seedItem.id) {
        loadDetail()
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
                        text = detail?.title?.ifBlank { seedItem.title } ?: seedItem.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AppContentColors.primaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = record.manifest.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                if (loading) {
                    AppCircularProgressIndicator(modifier = Modifier.size(18.dp))
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIconButton(
                            onClick = {
                                actionHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                val d = detail
                                scope.launch(Dispatchers.IO) {
                                    val added = BpxExternalMediaStore.toggleFavorite(
                                        context = context,
                                        item = BpxFavoriteMediaItem(
                                            extensionId = record.manifest.id,
                                            itemId = favoriteKey,
                                            mediaId = seedItem.mediaId,
                                            detailId = seedItem.detailId ?: d?.id,
                                            title = d?.title?.ifBlank { seedItem.title } ?: seedItem.title,
                                            subtitle = d?.statusText ?: d?.subtitle ?: seedItem.subtitle,
                                            coverUrl = d?.coverUrl ?: seedItem.coverUrl,
                                            mediaKind = d?.mediaKind ?: seedItem.mediaKind,
                                            isLive = d?.isLive ?: seedItem.isLive,
                                            meta = d?.meta?.takeIf { it.isNotEmpty() } ?: seedItem.meta,
                                            savedAtMs = System.currentTimeMillis(),
                                        ),
                                    )
                                    withContext(Dispatchers.Main) {
                                        AppStatusPillBus.showOrToast(context, if (added) "已收藏到常看" else "已取消收藏")
                                    }
                                }
                            },
                        ) {
                            AppIcon(
                                rememberAppBookmarkIcon(),
                                contentDescription = if (isFavorited) "取消收藏" else "收藏",
                                tint = if (isFavorited) AppContentColors.accent() else AppContentColors.secondaryText(),
                            )
                        }
                        AppTextButton(onClick = ::loadDetail) { AppText("刷新") }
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
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            val currentDetail = detail
            if (currentDetail != null) {
                val activeGroup = currentDetail.groups.getOrNull(selectedGroupIndex)
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "bpx_media_detail_hero") {
                        BpxMediaDetailHero(detail = currentDetail)
                    }

                    if (currentDetail.epgList.isNotEmpty()) {
                        item(key = "bpx_media_detail_epg") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppText(
                                    text = "节目单（EPG）",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppContentColors.primaryText(),
                                )
                                currentDetail.epgList.take(12).forEach { epg ->
                                    AppSurface(
                                        shape = AppShapes.container(ContainerLevel.Card),
                                        color = if (epg.isCurrent) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            AppText(
                                                text = epg.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (epg.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                                color = AppContentColors.primaryText(),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            val timeText = listOfNotNull(epg.startTime, epg.endTime)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" - ")
                                            if (timeText.isNotBlank()) {
                                                AppText(
                                                    text = timeText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AppContentColors.secondaryText(),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (currentDetail.groups.size > 1) {
                        item(key = "bpx_media_detail_groups") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(
                                    items = currentDetail.groups,
                                    key = { idx, g -> "${g.id}:$idx" },
                                ) { idx, group ->
                                    AppFilterChip(
                                        selected = idx == selectedGroupIndex,
                                        onClick = {
                                            if (selectedGroupIndex != idx) {
                                                menuHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedGroupIndex = idx
                                            }
                                        },
                                        label = { AppText(group.title.ifBlank { "分组 ${idx + 1}" }) },
                                    )
                                }
                            }
                        }
                    }

                    if (activeGroup != null && activeGroup.episodes.isNotEmpty()) {
                        item(key = "bpx_media_detail_ep_header") {
                            AppText(
                                text = "${activeGroup.title.ifBlank { "选集" }}（${activeGroup.episodes.size}）",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.primaryText(),
                            )
                        }
                        itemsIndexed(
                            items = activeGroup.episodes,
                            key = { idx, ep -> "${activeGroup.id}:${ep.id}:$idx" },
                            contentType = { _, _ -> "bpx_media_episode" },
                        ) { idx, ep ->
                            AppSurface(
                                onClick = {
                                    val launcher = externalMediaLauncher
                                    if (launcher == null) {
                                        AppStatusPillBus.showOrToast(context, "当前页面不支持站内播放")
                                        return@AppSurface
                                    }
                                    val launched = launchBpxEpisodePlayback(
                                        record = record,
                                        detail = currentDetail,
                                        episodes = activeGroup.episodes,
                                        episodeIndex = idx,
                                        onLaunch = { launchId ->
                                            onDismiss()
                                            launcher(launchId)
                                        },
                                    )
                                    if (!launched) {
                                        AppStatusPillBus.showOrToast(context, "该扩展未提供可播放地址或解析器")
                                    }
                                },
                                shape = AppShapes.container(ContainerLevel.Card),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        AppText(
                                            text = ep.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = AppContentColors.primaryText(),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        ep.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                                            AppText(
                                                text = sub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AppContentColors.secondaryText(),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    val trailing = ep.badge?.takeIf { it.isNotBlank() }
                                        ?: ep.durationSec?.takeIf { it > 0L }?.let { formatMediaDuration(it) }
                                        ?: if (ep.isLive || currentDetail.isLive) "LIVE" else "播放"
                                    AppText(
                                        text = trailing,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AppContentColors.accent(),
                                    )
                                }
                            }
                        }
                    }

                    if (currentDetail.related.isNotEmpty()) {
                        item(key = "bpx_media_detail_related_header") {
                            AppText(
                                text = "相关推荐",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.primaryText(),
                            )
                        }
                        items(
                            items = currentDetail.related,
                            key = { "rel:${it.id.ifBlank { it.title }}" },
                        ) { rel ->
                            AppSurface(
                                onClick = {
                                    when {
                                        !rel.bvid.isNullOrBlank() -> {
                                            onDismiss()
                                            onOpenVideo(rel.bvid)
                                        }
                                        rel.hasExternalDetail -> onOpenNestedDetail(rel)
                                        rel.isExternalPlayable -> {
                                            val launcher = externalMediaLauncher
                                            if (launcher != null) {
                                                launchBpxFeedItemPlayback(
                                                    record = record,
                                                    target = rel,
                                                    siblingItems = currentDetail.related,
                                                    onLaunch = { launchId ->
                                                        onDismiss()
                                                        launcher(launchId)
                                                    },
                                                )
                                            }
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
                                    if (!rel.coverUrl.isNullOrBlank()) {
                                        PageAwareAsyncImage(
                                            model = rel.coverUrl,
                                            contentDescription = rel.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(88.dp)
                                                .aspectRatio(16f / 10f)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        AppText(
                                            text = rel.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = AppContentColors.primaryText(),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        rel.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                                            AppText(
                                                text = sub,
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
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                AppTextButton(onClick = onDismiss) { AppText("关闭") }
            }
        }
    }
}

@Composable
private fun BpxMediaDetailHero(detail: BpxMediaDetailResult) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            val cover = detail.coverUrl?.takeIf { it.isNotBlank() } ?: detail.backdropUrl?.takeIf { it.isNotBlank() }
            if (cover != null) {
                val ratio = if (detail.mediaKind == "series") 2f / 3f else 16f / 10f
                val widthDp = if (detail.mediaKind == "series") 92.dp else 128.dp
                PageAwareAsyncImage(
                    model = cover,
                    contentDescription = detail.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(widthDp)
                        .aspectRatio(ratio)
                        .clip(RoundedCornerShape(10.dp)),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                detail.statusText?.takeIf { it.isNotBlank() }?.let { status ->
                    AppText(
                        text = status,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.accent(),
                    )
                }
                detail.authorName?.takeIf { it.isNotBlank() }?.let { author ->
                    AppText(
                        text = author,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                detail.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                    AppText(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (detail.tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        detail.tags.take(8).forEach { tag ->
                            AppSurface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            ) {
                                AppText(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        detail.description?.takeIf { it.isNotBlank() }?.let { desc ->
            AppText(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun formatMediaDuration(durationSec: Long): String {
    val total = durationSec.coerceAtLeast(0L)
    val hours = total / 3600L
    val minutes = (total % 3600L) / 60L
    val seconds = total % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}
