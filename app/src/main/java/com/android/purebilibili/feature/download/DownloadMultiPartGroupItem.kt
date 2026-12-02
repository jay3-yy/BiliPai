package com.android.purebilibili.feature.download

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.android.purebilibili.core.ui.components.AppLiquidAwareSearchField
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.PinyinUtils
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.crossfade
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.core.ui.components.AppWindowActionMenu
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import com.android.purebilibili.core.ui.rememberAppMoreIcon
import com.android.purebilibili.feature.home.components.cards.HorizontalVideoCardFrame

/** 缓存卡片右下角「回到原视频页面」入口。 */
@Composable
internal fun OriginalVideoPageButton(
    onClick: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .heightIn(min = if (compact) 28.dp else 30.dp)
            .clip(AppShapes.container(ContainerLevel.Pill))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f))
            .appActionClickable(onClick = onClick)
            .padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 4.dp else 5.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        AppIcon(
            imageVector = Icons.Outlined.OpenInNew,
            contentDescription = null,
            tint = AppContentColors.secondaryText(),
            modifier = Modifier.size(if (compact) 13.dp else 14.dp),
        )
        AppText(
            text = "原视频",
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.primaryText(),
            maxLines = 1,
            softWrap = false,
        )
    }
}

internal fun resolveMultiPartRowTitle(
    task: DownloadTask,
    fallbackIndex: Int,
    isCollectionGroup: Boolean = false,
): String {
    val label = task.episodeLabel?.trim().orEmpty()
    val rawTitle = task.title.trim()
    if (isCollectionGroup) {
        return when {
            label.isNotEmpty() && rawTitle.isNotEmpty() && label != rawTitle && !rawTitle.contains(label) ->
                "$rawTitle · $label"
            label.isNotEmpty() -> label
            rawTitle.isNotEmpty() -> rawTitle
            else -> "第 ${fallbackIndex + 1} 集"
        }
    }
    if (label.isNotEmpty()) return label
    val sortIdx = resolveOfflineEpisodeSortIndex(task)
    val prefix = if (sortIdx in 1 until Int.MAX_VALUE) "P$sortIdx" else "P${fallbackIndex + 1}"
    return "$prefix · $rawTitle"
}

private fun DownloadListEntry.MultiPartGroup.supportsSupplement(): Boolean =
    !primaryTask.isAudioOnly &&
        !groupKey.startsWith("collection:") &&
        (bvid.isNotBlank() || primaryTask.pgcSeasonId > 0L)

@Composable
internal fun DownloadMultiPartGroupItem(
    group: DownloadListEntry.MultiPartGroup,
    expanded: Boolean,
    stacked: Boolean,
    selectionMode: Boolean,
    selectedTaskIds: Set<String>,
    completedTaskIds: Set<String>,
    refreshingDanmakuTaskIds: Set<String>,
    refreshingSubtitleTaskIds: Set<String> = emptySet(),
    downloadSpeedsByTask: Map<String, Long>,
    onToggleExpand: () -> Unit,
    onToggleGroupSelection: () -> Unit,
    onOpenOriginalVideo: () -> Unit,
    onRefreshGroupDanmaku: () -> Unit,
    onRefreshGroupSubtitle: () -> Unit = {},
    onPauseGroup: () -> Unit = {},
    onResumeGroup: () -> Unit = {},
    onRetryFailedGroup: () -> Unit = {},
    onSupplementGroup: (() -> Unit)? = null,
    onDeleteGroup: () -> Unit,
    onPartClick: (DownloadTask) -> Unit,
    onPartOpenOriginalVideo: (DownloadTask) -> Unit = {},
    onPartPauseResume: (DownloadTask) -> Unit,
    onPartPrioritize: (DownloadTask) -> Unit = {},
    onPartShowErrorDetail: (DownloadTask) -> Unit = {},
    onPartShowTaskDetail: (DownloadTask) -> Unit = {},
    onPartRefreshDanmaku: (DownloadTask) -> Unit,
    onPartRefreshSubtitle: (DownloadTask) -> Unit = {},
    onPartDelete: (DownloadTask) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = group.primaryTask
    val completedParts = group.tasks.filter { it.isComplete }
    val groupCompletedIds = completedParts.map { it.id }.filter { it in completedTaskIds }
    val allGroupSelected = groupCompletedIds.isNotEmpty() && groupCompletedIds.all { it in selectedTaskIds }
    val selectionEnabled = groupCompletedIds.isNotEmpty()
    val totalSizeBytes = group.tasks.sumOf { resolveDownloadTaskSortSizeBytes(it) }
    val isRefreshingDanmakuAny = group.tasks.any { it.id in refreshingDanmakuTaskIds }
    val isRefreshingSubtitleAny = group.tasks.any { it.id in refreshingSubtitleTaskIds }
    val isRefreshingAny = isRefreshingDanmakuAny || isRefreshingSubtitleAny
    val hasCompletedVideoParts = completedParts.any { !it.isAudioOnly }
    val hasActiveDownload = group.tasks.any { it.isDownloading }
    val hasPausableTasks = group.tasks.any(::shouldPauseAllInclude)
    val hasResumableTasks = group.tasks.any(::shouldContinueAllInclude)
    val hasFailedTasks = group.tasks.any { it.isFailed }
    val supportsSupplement = group.supportsSupplement()
    val groupSpeedBytesPerSecond = group.tasks.sumOf { task ->
        if (task.status == DownloadStatus.DOWNLOADING) downloadSpeedsByTask[task.id] ?: 0L else 0L
    }
    val unitSuffix = if (group.isCollectionGroup) "集" else "P"

    val cardShape = AppShapes.container(ContainerLevel.Card)
    val cardSurface = if (stacked || expanded || allGroupSelected || hasActiveDownload) {
        AppSurfaceTokens.cardContainer()
    } else {
        Color.Transparent
    }
    val typography = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography()
    val feedbackToggle = appActionWithFeedback(onToggleGroupSelection)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardSurface)
            .padding(
                horizontal = if (!stacked && !expanded && !allGroupSelected && !hasActiveDownload) 0.dp else AppSpacingTokens.Medium,
                vertical = if (!stacked && !expanded && !allGroupSelected && !hasActiveDownload) AppSpacingTokens.ExtraSmall else AppSpacingTokens.Medium,
            ),
        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (selectionMode) Modifier.toggleable(
                        value = allGroupSelected,
                        enabled = selectionEnabled,
                        role = Role.Checkbox,
                        onValueChange = { feedbackToggle() },
                    ) else Modifier.appActionClickable(onClick = onToggleExpand)
                ),
            verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
        ) {
            HorizontalVideoCardFrame(
                stacked = stacked,
                plainHorizontal = true,
                horizontalCoverMaxWidthDp = com.android.purebilibili.feature.home.components.cards.WIDE_LIST_COVER_MAX_WIDTH_DP,
                coverContent = {
                    val coverContext = LocalContext.current
                    val coverSource = remember(coverContext, primary.localCoverPath, primary.cover) {
                        val localCoverFile = primary.localCoverPath?.let { java.io.File(it) }
                        if (localCoverFile?.exists() == true) {
                            coil3.request.ImageRequest.Builder(coverContext)
                                .data(localCoverFile)
                                .size(480, 300)
                                .crossfade(true)
                                .build()
                        } else {
                            val coverUrl = primary.cover.let { url ->
                                if (url.startsWith("http://")) url.replace("http://", "https://") else url
                            }
                            coil3.request.ImageRequest.Builder(coverContext)
                                .data(coverUrl)
                                .size(480, 300)
                                .httpHeaders(NetworkHeaders.Builder().set("Referer", "https://www.bilibili.com").build())
                                .crossfade(true)
                                .build()
                        }
                    }
                    AsyncImage(
                        model = coverSource,
                        contentDescription = group.groupTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
                coverOverlayContent = {
                    if (hasActiveDownload) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            val avgProgress = group.tasks.map { resolveDownloadTaskProgress(it) }.average().toFloat()
                            AppCircularProgressIndicator(
                                progress = { avgProgress.coerceIn(0f, 1f) },
                                modifier = Modifier.size(32.dp),
                                color = Color.White,
                                strokeWidth = 3.dp,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(AppSpacingTokens.ExtraSmall)
                            .background(
                                Color.Black.copy(alpha = 0.72f),
                                AppShapes.container(ContainerLevel.Tag),
                            )
                            .padding(horizontal = AppSpacingTokens.ExtraSmall, vertical = AppSpacingTokens.Micro),
                    ) {
                        val badgeText = if (completedParts.size == group.tasks.size) {
                            "${group.groupTypeBadge} · 共 ${group.tasks.size} $unitSuffix"
                        } else {
                            "${group.groupTypeBadge} · ${completedParts.size}/${group.tasks.size} $unitSuffix"
                        }
                        AppText(text = badgeText, color = Color.White, style = typography.statistic)
                    }
                },
                infoContent = {
                    AppText(
                        text = group.groupTitle,
                        style = typography.title,
                        maxLines = com.android.purebilibili.core.ui.videoCardTitleMaxLines(),
                        overflow = com.android.purebilibili.core.ui.videoCardTitleOverflow(),
                        color = AppContentColors.primaryText(),
                    )
                },
                supportingContent = {
                    val subtitleLine = buildString {
                        append(if (group.isCollectionGroup) "${group.groupTypeBadge}合集" else "分P合集")
                        append(" · ${group.tasks.size} ")
                        append(if (group.isCollectionGroup) "个内容" else "个分P")
                        if (groupSpeedBytesPerSecond > 0L) {
                            append(" · ${formatDownloadStorageBytes(groupSpeedBytesPerSecond)}/s")
                        }
                    }
                    AppText(
                        text = subtitleLine,
                        style = typography.author,
                        color = AppContentColors.accent(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = primary.ownerName,
                        style = typography.author,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )

            val summary = buildString {
                if (completedParts.size == group.tasks.size) {
                    append("已缓存 ${group.tasks.size} $unitSuffix")
                } else {
                    append("已缓存 ${completedParts.size}/${group.tasks.size} $unitSuffix")
                }
                if (totalSizeBytes > 0L) {
                    append(" · ")
                    append(formatDownloadStorageBytes(totalSizeBytes))
                }
            }
            val groupActionMenu: @Composable () -> Unit = {
                AppWindowActionMenu(
                    anchorModifier = Modifier.size(if (stacked) 34.dp else 36.dp),
                    groups = listOf(
                        buildList {
                            if (hasPausableTasks) {
                                add(
                                    AppWindowAction(
                                        label = "暂停全部",
                                        icon = Icons.Outlined.Pause,
                                        onClick = onPauseGroup,
                                    )
                                )
                            }
                            if (hasResumableTasks) {
                                add(
                                    AppWindowAction(
                                        label = "继续全部",
                                        icon = Icons.Outlined.PlayArrow,
                                        onClick = onResumeGroup,
                                    )
                                )
                            }
                            if (hasFailedTasks) {
                                add(
                                    AppWindowAction(
                                        label = "重试失败项",
                                        icon = Icons.Outlined.Refresh,
                                        onClick = onRetryFailedGroup,
                                    )
                                )
                            }
                            if (supportsSupplement && onSupplementGroup != null) {
                                add(
                                    AppWindowAction(
                                        label = "补全未缓存",
                                        icon = Icons.Outlined.Download,
                                        onClick = onSupplementGroup,
                                    )
                                )
                            }
                            if (completedParts.isNotEmpty()) {
                                add(
                                    AppWindowAction(
                                        label = if (isRefreshingDanmakuAny) "正在更新弹幕…" else "更新全部弹幕",
                                        icon = Icons.Outlined.Refresh,
                                        enabled = !isRefreshingDanmakuAny,
                                        onClick = onRefreshGroupDanmaku,
                                    )
                                )
                            }
                            if (hasCompletedVideoParts) {
                                add(
                                    AppWindowAction(
                                        label = if (isRefreshingSubtitleAny) "正在更新字幕…" else "更新全部字幕",
                                        icon = Icons.Outlined.Subtitles,
                                        enabled = !isRefreshingSubtitleAny,
                                        onClick = onRefreshGroupSubtitle,
                                    )
                                )
                            }
                            add(
                                AppWindowAction(
                                    label = "删除全部分P",
                                    icon = Icons.Outlined.Delete,
                                    iconTint = AppContentColors.error(),
                                    onClick = onDeleteGroup,
                                )
                            )
                        }
                    ),
                ) {
                    AppIcon(rememberAppMoreIcon(), contentDescription = "分P合集操作")
                }
            }
            if (stacked) {
                // 多列窄卡将摘要与操作拆成两行，避免缓存大小被挤压成竖排换行。
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppText(
                        text = summary,
                        style = typography.statistic,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isRefreshingAny) {
                        AppText(
                            text = if (isRefreshingDanmakuAny) "正在更新弹幕…" else "正在更新字幕…",
                            style = typography.statistic,
                            color = AppContentColors.accent(),
                            maxLines = 1,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selectionMode) {
                            AppCheckbox(
                                checked = allGroupSelected,
                                onCheckedChange = null,
                                enabled = selectionEnabled,
                                modifier = Modifier.size(36.dp),
                            )
                        } else {
                            if (group.bvid.isNotBlank()) {
                                OriginalVideoPageButton(onClick = onOpenOriginalVideo, compact = true)
                            }
                            groupActionMenu()
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        AppText(
                            text = summary,
                            style = typography.statistic,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isRefreshingAny) {
                            AppText(
                                text = if (isRefreshingDanmakuAny) "正在更新弹幕…" else "正在更新字幕…",
                                style = typography.statistic,
                                color = AppContentColors.accent(),
                                maxLines = 1,
                            )
                        }
                    }
                    if (selectionMode) {
                        AppCheckbox(
                            checked = allGroupSelected,
                            onCheckedChange = null,
                            enabled = selectionEnabled,
                            modifier = Modifier.size(48.dp),
                        )
                    } else {
                        if (group.bvid.isNotBlank()) {
                            OriginalVideoPageButton(onClick = onOpenOriginalVideo)
                        }
                        AppIconButton(onClick = onToggleExpand, modifier = Modifier.size(36.dp)) {
                            AppIcon(
                                imageVector = if (expanded) {
                                    Icons.Outlined.KeyboardArrowUp
                                } else {
                                    Icons.Outlined.KeyboardArrowDown
                                },
                                contentDescription = if (expanded) "收起分P" else "展开分P",
                                tint = AppContentColors.secondaryText(),
                            )
                        }
                        groupActionMenu()
                    }
                }
            }
        }

        if (!stacked && !selectionMode) {
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = AppSpacingTokens.ExtraSmall),
                ) {
                    AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    group.tasks.forEachIndexed { idx, part ->
                        DownloadMultiPartChildRow(
                            task = part,
                            index = idx,
                            isCollectionGroup = group.isCollectionGroup,
                            isRefreshingDanmaku = part.id in refreshingDanmakuTaskIds,
                            isRefreshingSubtitle = part.id in refreshingSubtitleTaskIds,
                            speedBytesPerSecond = if (part.status == DownloadStatus.DOWNLOADING) {
                                downloadSpeedsByTask[part.id] ?: 0L
                            } else 0L,
                            onClick = { onPartClick(part) },
                            onOpenOriginalVideo = { onPartOpenOriginalVideo(part) },
                            onPauseResume = { onPartPauseResume(part) },
                            onPrioritize = { onPartPrioritize(part) },
                            onShowErrorDetail = { onPartShowErrorDetail(part) },
                            onShowTaskDetail = { onPartShowTaskDetail(part) },
                            onRefreshDanmaku = { onPartRefreshDanmaku(part) },
                            onRefreshSubtitle = { onPartRefreshSubtitle(part) },
                            onDelete = { onPartDelete(part) },
                        )
                        if (idx < group.tasks.lastIndex) {
                            AppHorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DownloadMultiPartChildRow(
    task: DownloadTask,
    index: Int,
    isCollectionGroup: Boolean = false,
    isRefreshingDanmaku: Boolean,
    isRefreshingSubtitle: Boolean = false,
    speedBytesPerSecond: Long,
    onClick: () -> Unit,
    onOpenOriginalVideo: () -> Unit = {},
    onPauseResume: () -> Unit,
    onPrioritize: () -> Unit = {},
    onShowErrorDetail: () -> Unit = {},
    onShowTaskDetail: () -> Unit = {},
    onRefreshDanmaku: () -> Unit,
    onRefreshSubtitle: () -> Unit = {},
    onDelete: () -> Unit,
) {
    val rowTitle = resolveMultiPartRowTitle(task, index, isCollectionGroup = isCollectionGroup)
    val subtitle = when {
        isRefreshingDanmaku -> "正在更新弹幕…"
        isRefreshingSubtitle -> "正在更新字幕…"
        task.isComplete -> buildString {
            append(task.qualityDesc)
            if (task.duration > 0) {
                append(" · ")
                append(FormatUtils.formatDuration(task.duration))
            }
            if (task.fileSize > 0L) {
                append(" · ")
                append(formatDownloadStorageBytes(task.fileSize))
            }
            if (task.localSubtitlePaths.isNotEmpty()) {
                append(" · 字幕")
            } else if (task.assetState(DownloadAssetKind.SUBTITLE)?.status == DownloadAssetStatus.FAILED) {
                append(" · 字幕失败")
            }
            if (task.localDanmakuSegmentPaths.isNotEmpty()) {
                append(" · 弹幕")
            } else if (task.assetState(DownloadAssetKind.DANMAKU)?.status == DownloadAssetStatus.FAILED) {
                append(" · 弹幕失败")
            }
        }
        task.status == DownloadStatus.DOWNLOADING -> buildString {
            append("下载中 ${resolveDownloadTaskProgressPercent(task)}%")
            if (speedBytesPerSecond > 0L) {
                append(" · ")
                append(formatDownloadStorageBytes(speedBytesPerSecond))
                append("/s")
            }
        }
        task.status == DownloadStatus.PAUSED -> "已暂停"
        task.status == DownloadStatus.FAILED -> task.errorMessage ?: "下载失败"
        task.status == DownloadStatus.MERGING -> "处理中..."
        else -> "排队中..."
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .appActionClickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AppText(
                text = rowTitle,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = AppContentColors.primaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AppText(
                text = subtitle,
                modifier = if (task.isFailed) {
                    Modifier.appActionClickable(onClick = onShowErrorDetail)
                } else {
                    Modifier
                },
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    isRefreshingDanmaku || isRefreshingSubtitle || task.isDownloading -> AppContentColors.accent()
                    task.isFailed -> AppContentColors.error()
                    else -> AppContentColors.secondaryText()
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (task.isComplete) {
            AppWindowActionMenu(
                anchorModifier = Modifier.size(36.dp),
                groups = listOf(
                    buildList {
                        if (isCollectionGroup && task.bvid.isNotBlank()) {
                            add(
                                AppWindowAction(
                                    label = "打开原视频",
                                    icon = Icons.Outlined.OpenInNew,
                                    onClick = onOpenOriginalVideo,
                                )
                            )
                        }
                        add(
                            AppWindowAction(
                                label = if (isRefreshingDanmaku) "正在更新弹幕…" else "更新弹幕",
                                icon = Icons.Outlined.Refresh,
                                enabled = !isRefreshingDanmaku,
                                onClick = onRefreshDanmaku,
                            )
                        )
                        if (!task.isAudioOnly) {
                            add(
                                AppWindowAction(
                                    label = if (isRefreshingSubtitle) "正在更新字幕…" else "更新字幕",
                                    icon = Icons.Outlined.Subtitles,
                                    enabled = !isRefreshingSubtitle,
                                    onClick = onRefreshSubtitle,
                                )
                            )
                        }
                        add(
                            AppWindowAction(
                                label = "缓存详情",
                                icon = Icons.Outlined.Info,
                                onClick = onShowTaskDetail,
                            )
                        )
                        add(
                            AppWindowAction(
                                label = "删除缓存",
                                icon = Icons.Outlined.Delete,
                                iconTint = AppContentColors.error(),
                                onClick = onDelete,
                            )
                        )
                    }
                ),
            ) {
                AppIcon(rememberAppMoreIcon(), contentDescription = "分P操作")
            }
        } else {
            val canPause = task.isDownloading || task.isWaitingForRetry
            if (task.status == DownloadStatus.QUEUED || task.canResume) {
                AppIconButton(onClick = onPrioritize, modifier = Modifier.size(36.dp)) {
                    AppIcon(
                        imageVector = Icons.Outlined.VerticalAlignTop,
                        contentDescription = "优先下载",
                        tint = AppContentColors.accent(),
                    )
                }
            }
            if (canPause || task.canResume) {
                AppIconButton(onClick = onPauseResume, modifier = Modifier.size(36.dp)) {
                    AppIcon(
                        imageVector = if (canPause) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (canPause) "暂停" else "继续",
                        tint = AppContentColors.accent(),
                    )
                }
            }
            AppIconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                AppIcon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "删除",
                    tint = AppContentColors.error(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun DownloadMultiPartGroupSheet(
    group: DownloadListEntry.MultiPartGroup,
    refreshingDanmakuTaskIds: Set<String>,
    refreshingSubtitleTaskIds: Set<String> = emptySet(),
    downloadSpeedsByTask: Map<String, Long>,
    onDismiss: () -> Unit,
    onOpenOriginalVideo: () -> Unit,
    onRefreshGroupDanmaku: () -> Unit,
    onRefreshGroupSubtitle: () -> Unit = {},
    onPauseGroup: () -> Unit = {},
    onResumeGroup: () -> Unit = {},
    onRetryFailedGroup: () -> Unit = {},
    onSupplementGroup: (() -> Unit)? = null,
    onPartClick: (DownloadTask) -> Unit,
    onPartOpenOriginalVideo: (DownloadTask) -> Unit = {},
    onPartPauseResume: (DownloadTask) -> Unit,
    onPartPrioritize: (DownloadTask) -> Unit = {},
    onPartShowErrorDetail: (DownloadTask) -> Unit = {},
    onPartShowTaskDetail: (DownloadTask) -> Unit = {},
    onPartRefreshDanmaku: (DownloadTask) -> Unit,
    onPartRefreshSubtitle: (DownloadTask) -> Unit = {},
    onPartDelete: (DownloadTask) -> Unit,
) {
    val isRefreshingDanmakuAny = group.tasks.any { it.id in refreshingDanmakuTaskIds }
    val isRefreshingSubtitleAny = group.tasks.any { it.id in refreshingSubtitleTaskIds }
    val hasCompleted = group.tasks.any { it.isComplete }
    val hasCompletedVideos = group.tasks.any { it.isComplete && !it.isAudioOnly }
    val hasPausableTasks = group.tasks.any(::shouldPauseAllInclude)
    val hasResumableTasks = group.tasks.any(::shouldContinueAllInclude)
    val hasFailedTasks = group.tasks.any { it.isFailed }
    val supportsSupplement = group.supportsSupplement()
    var sheetQuery by remember(group.groupKey) { mutableStateOf("") }
    val visibleTasks = remember(group.tasks, sheetQuery) {
        val trimmed = sheetQuery.trim()
        if (trimmed.isEmpty()) {
            group.tasks
        } else {
            group.tasks.filter { task ->
                PinyinUtils.matches(task.title, trimmed) ||
                    (!task.episodeLabel.isNullOrBlank() && PinyinUtils.matches(task.episodeLabel, trimmed)) ||
                    task.bvid.contains(trimmed, ignoreCase = true)
            }
        }
    }
    AppModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            item(key = "group_header", contentType = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppText(
                        text = group.groupTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.primaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val unit = if (group.isCollectionGroup) "集" else "个分P"
                    AppText(
                        text = "${group.groupTypeBadge} · 共 ${group.tasks.size} $unit",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (group.bvid.isNotBlank()) {
                            OriginalVideoPageButton(
                                onClick = {
                                    onDismiss()
                                    onOpenOriginalVideo()
                                }
                            )
                        }
                        if (hasPausableTasks) {
                            AppIconButton(onClick = onPauseGroup, modifier = Modifier.size(40.dp)) {
                                AppIcon(
                                    imageVector = Icons.Outlined.Pause,
                                    contentDescription = "暂停全部",
                                    tint = AppContentColors.accent(),
                                )
                            }
                        } else if (hasResumableTasks) {
                            AppIconButton(onClick = onResumeGroup, modifier = Modifier.size(40.dp)) {
                                AppIcon(
                                    imageVector = Icons.Outlined.PlayArrow,
                                    contentDescription = "继续全部",
                                    tint = AppContentColors.accent(),
                                )
                            }
                        }
                        if (supportsSupplement && onSupplementGroup != null) {
                            AppIconButton(
                                onClick = {
                                    onDismiss()
                                    onSupplementGroup()
                                },
                                modifier = Modifier.size(40.dp),
                            ) {
                                AppIcon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = "补全未缓存",
                                    tint = AppContentColors.accent(),
                                )
                            }
                        }
                        if (hasFailedTasks) {
                            AppTextButton(onClick = onRetryFailedGroup) {
                                AppText("重试失败")
                            }
                        }
                        if (hasCompleted) {
                            AppIconButton(
                                enabled = !isRefreshingDanmakuAny,
                                onClick = onRefreshGroupDanmaku,
                                modifier = Modifier.size(40.dp),
                            ) {
                                AppIcon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "更新全部弹幕",
                                    tint = AppContentColors.accent(),
                                )
                            }
                        }
                        if (hasCompletedVideos) {
                            AppIconButton(
                                enabled = !isRefreshingSubtitleAny,
                                onClick = onRefreshGroupSubtitle,
                                modifier = Modifier.size(40.dp),
                            ) {
                                AppIcon(
                                    imageVector = Icons.Outlined.Subtitles,
                                    contentDescription = "更新全部字幕",
                                    tint = AppContentColors.accent(),
                                )
                            }
                        }
                    }
                    if (group.tasks.size > 6) {
                        AppLiquidAwareSearchField(
                            query = sheetQuery,
                            onQueryChange = { sheetQuery = it },
                            placeholder = "搜索合集/分P内条目",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            itemsIndexed(
                items = visibleTasks,
                key = { _, part -> part.id },
                contentType = { _, part -> if (part.isComplete) "part_complete" else "part_active" },
            ) { idx, part ->
                DownloadMultiPartChildRow(
                    task = part,
                    index = idx,
                    isCollectionGroup = group.isCollectionGroup,
                    isRefreshingDanmaku = part.id in refreshingDanmakuTaskIds,
                    isRefreshingSubtitle = part.id in refreshingSubtitleTaskIds,
                    speedBytesPerSecond = if (part.status == DownloadStatus.DOWNLOADING) {
                        downloadSpeedsByTask[part.id] ?: 0L
                    } else 0L,
                    onClick = {
                        onDismiss()
                        onPartClick(part)
                    },
                    onOpenOriginalVideo = {
                        onDismiss()
                        onPartOpenOriginalVideo(part)
                    },
                    onPauseResume = { onPartPauseResume(part) },
                    onPrioritize = { onPartPrioritize(part) },
                    onShowErrorDetail = { onPartShowErrorDetail(part) },
                    onShowTaskDetail = { onPartShowTaskDetail(part) },
                    onRefreshDanmaku = { onPartRefreshDanmaku(part) },
                    onRefreshSubtitle = { onPartRefreshSubtitle(part) },
                    onDelete = { onPartDelete(part) },
                )
                if (idx < visibleTasks.lastIndex) {
                    AppHorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}
