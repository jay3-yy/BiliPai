package com.android.purebilibili.feature.download

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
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
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString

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
            text = stringResource(R.string.w13_dl_original_video),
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
            else -> localizedString(R.string.w13_dl_ep_spaced_fmt, "第 ${fallbackIndex + 1} 集", fallbackIndex + 1)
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
    val unitSuffix = stringResource(if (group.isCollectionGroup) R.string.w13_dl_unit_ep else R.string.w13_dl_unit_part)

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
                    PageAwareAsyncImage(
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
                            stringResource(R.string.w13_dl_group_total_fmt, group.groupTypeBadge, group.tasks.size, unitSuffix)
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
                        append(if (group.isCollectionGroup) localizedString(R.string.w13_dl_group_collection_fmt, "${group.groupTypeBadge}合集", group.groupTypeBadge) else localizedString(R.string.w13_dl_group_parts_title, "分P合集"))
                        append(" · ${group.tasks.size} ")
                        append(if (group.isCollectionGroup) localizedString(R.string.w13_dl_count_items_unit, "个内容") else localizedString(R.string.w13_dl_count_parts_unit, "个分P"))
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
                    append(localizedString(R.string.w13_dl_cached_total_fmt, "已缓存 ${group.tasks.size} $unitSuffix", group.tasks.size, unitSuffix))
                } else {
                    append(localizedString(R.string.w13_dl_cached_progress_fmt, "已缓存 ${completedParts.size}/${group.tasks.size} $unitSuffix", completedParts.size, group.tasks.size, unitSuffix))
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
                                        label = stringResource(R.string.w13_dl_pause_all),
                                        icon = Icons.Outlined.Pause,
                                        onClick = onPauseGroup,
                                    )
                                )
                            }
                            if (hasResumableTasks) {
                                add(
                                    AppWindowAction(
                                        label = stringResource(R.string.w13_dl_resume_all),
                                        icon = Icons.Outlined.PlayArrow,
                                        onClick = onResumeGroup,
                                    )
                                )
                            }
                            if (hasFailedTasks) {
                                add(
                                    AppWindowAction(
                                        label = stringResource(R.string.w13_dl_retry_failed_items),
                                        icon = Icons.Outlined.Refresh,
                                        onClick = onRetryFailedGroup,
                                    )
                                )
                            }
                            if (supportsSupplement && onSupplementGroup != null) {
                                add(
                                    AppWindowAction(
                                        label = stringResource(R.string.w13_dl_complete_missing),
                                        icon = Icons.Outlined.Download,
                                        onClick = onSupplementGroup,
                                    )
                                )
                            }
                            if (completedParts.isNotEmpty()) {
                                add(
                                    AppWindowAction(
                                        label = stringResource(if (isRefreshingDanmakuAny) R.string.w13_dl_updating_danmaku else R.string.w13_dl_update_all_danmaku),
                                        icon = Icons.Outlined.Refresh,
                                        enabled = !isRefreshingDanmakuAny,
                                        onClick = onRefreshGroupDanmaku,
                                    )
                                )
                            }
                            if (hasCompletedVideoParts) {
                                add(
                                    AppWindowAction(
                                        label = stringResource(if (isRefreshingSubtitleAny) R.string.w13_dl_updating_subtitles else R.string.w13_dl_update_all_subtitles),
                                        icon = Icons.Outlined.Subtitles,
                                        enabled = !isRefreshingSubtitleAny,
                                        onClick = onRefreshGroupSubtitle,
                                    )
                                )
                            }
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w13_dl_delete_all_parts),
                                    icon = Icons.Outlined.Delete,
                                    iconTint = AppContentColors.error(),
                                    onClick = onDeleteGroup,
                                )
                            )
                        }
                    ),
                ) {
                    AppIcon(rememberAppMoreIcon(), contentDescription = stringResource(R.string.w13_dl_group_actions_cd))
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
                            text = stringResource(if (isRefreshingDanmakuAny) R.string.w13_dl_updating_danmaku else R.string.w13_dl_updating_subtitles),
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
                                text = stringResource(if (isRefreshingDanmakuAny) R.string.w13_dl_updating_danmaku else R.string.w13_dl_updating_subtitles),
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
                                contentDescription = stringResource(if (expanded) R.string.w13_dl_collapse_parts_cd else R.string.w13_dl_expand_parts_cd),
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
        isRefreshingDanmaku -> localizedString(R.string.w13_dl_updating_danmaku, "正在更新弹幕…")
        isRefreshingSubtitle -> localizedString(R.string.w13_dl_updating_subtitles, "正在更新字幕…")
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
                append(localizedString(R.string.w13_dl_dot_subtitle, " · 字幕"))
            } else if (task.assetState(DownloadAssetKind.SUBTITLE)?.status == DownloadAssetStatus.FAILED) {
                append(localizedString(R.string.w13_dl_dot_subtitle_failed, " · 字幕失败"))
            }
            if (task.localDanmakuSegmentPaths.isNotEmpty()) {
                append(localizedString(R.string.w13_dl_dot_danmaku, " · 弹幕"))
            } else if (task.assetState(DownloadAssetKind.DANMAKU)?.status == DownloadAssetStatus.FAILED) {
                append(localizedString(R.string.w13_dl_dot_danmaku_failed, " · 弹幕失败"))
            }
        }
        task.status == DownloadStatus.DOWNLOADING -> buildString {
            append(localizedString(R.string.w13_dl_downloading_pct_fmt, "下载中 ${resolveDownloadTaskProgressPercent(task)}%", resolveDownloadTaskProgressPercent(task)))
            if (speedBytesPerSecond > 0L) {
                append(" · ")
                append(formatDownloadStorageBytes(speedBytesPerSecond))
                append("/s")
            }
        }
        task.status == DownloadStatus.PAUSED -> localizedString(R.string.w13_dl_paused, "已暂停")
        task.status == DownloadStatus.FAILED -> task.errorMessage ?: localizedString(R.string.w13_dl_failed, "下载失败")
        task.status == DownloadStatus.MERGING -> localizedString(R.string.w13_dl_merging, "处理中...")
        else -> localizedString(R.string.w13_dl_queued, "排队中...")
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
                                    label = stringResource(R.string.w13_dl_open_original),
                                    icon = Icons.Outlined.OpenInNew,
                                    onClick = onOpenOriginalVideo,
                                )
                            )
                        }
                        add(
                            AppWindowAction(
                                label = stringResource(if (isRefreshingDanmaku) R.string.w13_dl_updating_danmaku else R.string.w13_dl_update_danmaku),
                                icon = Icons.Outlined.Refresh,
                                enabled = !isRefreshingDanmaku,
                                onClick = onRefreshDanmaku,
                            )
                        )
                        if (!task.isAudioOnly) {
                            add(
                                AppWindowAction(
                                    label = stringResource(if (isRefreshingSubtitle) R.string.w13_dl_updating_subtitles else R.string.w13_dl_update_subtitle),
                                    icon = Icons.Outlined.Subtitles,
                                    enabled = !isRefreshingSubtitle,
                                    onClick = onRefreshSubtitle,
                                )
                            )
                        }
                        add(
                            AppWindowAction(
                                label = stringResource(R.string.w13_dl_cache_details),
                                icon = Icons.Outlined.Info,
                                onClick = onShowTaskDetail,
                            )
                        )
                        add(
                            AppWindowAction(
                                label = stringResource(R.string.w13_dl_delete_cache),
                                icon = Icons.Outlined.Delete,
                                iconTint = AppContentColors.error(),
                                onClick = onDelete,
                            )
                        )
                    }
                ),
            ) {
                AppIcon(rememberAppMoreIcon(), contentDescription = stringResource(R.string.w13_dl_part_actions_cd))
            }
        } else {
            val canPause = task.isDownloading || task.isWaitingForRetry
            if (task.status == DownloadStatus.QUEUED || task.canResume) {
                AppIconButton(onClick = onPrioritize, modifier = Modifier.size(36.dp)) {
                    AppIcon(
                        imageVector = Icons.Outlined.VerticalAlignTop,
                        contentDescription = stringResource(R.string.w13_dl_priority_download_cd),
                        tint = AppContentColors.accent(),
                    )
                }
            }
            if (canPause || task.canResume) {
                AppIconButton(onClick = onPauseResume, modifier = Modifier.size(36.dp)) {
                    AppIcon(
                        imageVector = if (canPause) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = stringResource(if (canPause) R.string.w13_pause else R.string.w13_resume),
                        tint = AppContentColors.accent(),
                    )
                }
            }
            AppIconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                AppIcon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.w13_delete),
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
                    val unit = stringResource(if (group.isCollectionGroup) R.string.w13_dl_unit_ep else R.string.w13_dl_count_parts_unit)
                    AppText(
                        text = stringResource(R.string.w13_dl_group_total_fmt, group.groupTypeBadge, group.tasks.size, unit),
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
                                    contentDescription = stringResource(R.string.w13_dl_pause_all),
                                    tint = AppContentColors.accent(),
                                )
                            }
                        } else if (hasResumableTasks) {
                            AppIconButton(onClick = onResumeGroup, modifier = Modifier.size(40.dp)) {
                                AppIcon(
                                    imageVector = Icons.Outlined.PlayArrow,
                                    contentDescription = stringResource(R.string.w13_dl_resume_all),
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
                                    contentDescription = stringResource(R.string.w13_dl_complete_missing),
                                    tint = AppContentColors.accent(),
                                )
                            }
                        }
                        if (hasFailedTasks) {
                            AppTextButton(onClick = onRetryFailedGroup) {
                                AppText(stringResource(R.string.w13_dl_retry_failed_short))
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
                                    contentDescription = stringResource(R.string.w13_dl_update_all_danmaku),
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
                                    contentDescription = stringResource(R.string.w13_dl_update_all_subtitles),
                                    tint = AppContentColors.accent(),
                                )
                            }
                        }
                    }
                    if (group.tasks.size > 6) {
                        AppLiquidAwareSearchField(
                            query = sheetQuery,
                            onQueryChange = { sheetQuery = it },
                            placeholder = stringResource(R.string.w13_dl_search_group_hint),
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
