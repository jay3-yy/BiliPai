package com.android.purebilibili.feature.plugin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import com.android.purebilibili.core.ui.components.appCombinedClickable
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import com.android.purebilibili.core.util.FormatUtils
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.android.purebilibili.core.ui.AppDialogActionTone

private val INSIGHT_RECORD_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

internal fun computePeriodSkipRatio(skipCount: Int, maxSkipCount: Int): Float {
    if (skipCount <= 0 || maxSkipCount <= 0) return 0f
    return (skipCount.toFloat() / maxSkipCount.toFloat()).coerceIn(0.08f, 1f)
}

@Composable
internal fun SponsorBlockInsightPanel(
    summary: SponsorBlockInsightSummary,
    onShareClick: () -> Unit,
    onClearHistory: () -> Unit,
) {
    var showClearConfirm by remember { mutableStateOf(false) }

    if (showClearConfirm) {
        AppAlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { AppText(stringResource(R.string.w15_sb_clear_history_q)) },
            text = {
                AppText(
                    text = stringResource(R.string.w15_sb_clear_history_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                    textAlign = TextAlign.Start,
                )
            },
            dismissButton = {
                AppDialogAction(onClick = { showClearConfirm = false }) {
                    AppText(stringResource(R.string.w15_cancel))
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        showClearConfirm = false
                        onClearHistory()
                    },
                 tone = AppDialogActionTone.DESTRUCTIVE) {
                    AppText(
                        text = stringResource(R.string.w15_sb_clear_history),
                    )
                }
            },
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f))
            .padding(16.dp),
    ) {
        val useWideLayout = maxWidth >= 520.dp
        val hasRecords = summary.totalSkipCount > 0 || summary.recentRecords.isNotEmpty()
        if (useWideLayout) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier.widthIn(min = 210.dp, max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SponsorBlockInsightHeader(
                        hasRecords = hasRecords,
                        onShareClick = onShareClick,
                    )
                    SponsorBlockHeroMetrics(summary = summary)
                    AppHorizontalDivider()
                    SponsorBlockPeriodTrendSection(summary = summary)
                    AppHorizontalDivider()
                    SponsorBlockTopHitsSection(summary = summary)
                }
                SponsorBlockRecentSection(
                    summary = summary,
                    onRequestClear = if (hasRecords) ({ showClearConfirm = true }) else null,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SponsorBlockInsightHeader(
                    hasRecords = hasRecords,
                    onShareClick = onShareClick,
                )
                SponsorBlockHeroMetrics(summary = summary)
                AppHorizontalDivider()
                SponsorBlockPeriodTrendSection(summary = summary)
                AppHorizontalDivider()
                SponsorBlockTopHitsSection(summary = summary)
                AppHorizontalDivider()
                SponsorBlockRecentSection(
                    summary = summary,
                    onRequestClear = if (hasRecords) ({ showClearConfirm = true }) else null,
                )
            }
        }
    }
}

@Composable
private fun SponsorBlockInsightHeader(
    hasRecords: Boolean,
    onShareClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppText(
                text = stringResource(R.string.w15_sb_skip_stats),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )
            AppText(
                text = stringResource(R.string.w15_sb_local_records_only),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AppTextButton(
            enabled = hasRecords,
            onClick = appActionWithFeedback(AppHapticScene.MENUS, onShareClick),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AppIcon(
                    imageVector = Icons.Outlined.IosShare,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                AppText(stringResource(R.string.w15_sb_share_short))
            }
        }
    }
}

@Composable
private fun SponsorBlockHeroMetrics(summary: SponsorBlockInsightSummary) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AppText(
                text = stringResource(R.string.w15_sb_total_saved),
                style = MaterialTheme.typography.labelMedium,
                color = AppContentColors.secondaryText(),
            )
            AppText(
                text = summary.totalSavedText,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = AppContentColors.primaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SponsorBlockSecondaryMetric(
                label = stringResource(R.string.w15_today),
                value = summary.todaySavedText,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(26.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            )
            SponsorBlockSecondaryMetric(
                label = stringResource(R.string.w15_sb_skip_count_title),
                value = "${summary.totalSkipCount}",
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(26.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            )
            SponsorBlockSecondaryMetric(
                label = "UP",
                value = "${summary.uniqueUpCount}",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SponsorBlockSecondaryMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AppText(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = AppContentColors.primaryText(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText(),
            maxLines = 1,
        )
    }
}

@Composable
private fun SponsorBlockPeriodTrendSection(summary: SponsorBlockInsightSummary) {
    val maxSkipCount = remember(summary.periodStats) {
        summary.periodStats.maxOfOrNull { it.skipCount } ?: 0
    }
    val barColor = sponsorBlockInsightAccentColor()
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppText(
            text = stringResource(R.string.w15_sb_freq_compare),
            style = MaterialTheme.typography.labelMedium,
            color = AppContentColors.secondaryText(),
            fontWeight = FontWeight.Medium,
        )
        summary.periodStats.forEach { stat ->
            val ratio = computePeriodSkipRatio(stat.skipCount, maxSkipCount)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = stat.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.primaryText(),
                    )
                    val detail = buildString {
                        append(stringResource(R.string.w15_sb_cat_stat_fmt, stat.skipCount, stat.uniqueVideoCount))
                        if (stat.savedMs > 0L) {
                            append(" · ")
                            append(stat.savedText)
                        }
                    }
                    AppText(
                        text = detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(trackColor),
                ) {
                    if (ratio > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(barColor),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SponsorBlockTopHitsSection(summary: SponsorBlockInsightSummary) {
    val uriHandler = LocalUriHandler.current
    val topVideo = summary.topVideo
    val topUp = summary.topUp
    val topVideoUrl = topVideo?.bvid?.let(::sponsorBlockWrappedVideoUrl)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SponsorBlockTopHitRow(
            label = stringResource(R.string.w15_sb_top_vid_row),
            title = topVideo?.let { it.title.ifBlank { it.bvid } } ?: stringResource(R.string.w15_none),
            countText = topVideo?.let { stringResource(R.string.w15_times_fmt, it.skipCount) },
            trailingOpenIcon = topVideoUrl != null,
            onClick = topVideoUrl?.let { url ->
                appActionWithFeedback(AppHapticScene.MENUS) { uriHandler.openUri(url) }
            },
        )
        SponsorBlockTopHitRow(
            label = stringResource(R.string.w15_sb_top_up_row),
            title = topUp?.let { it.name.ifBlank { stringResource(R.string.w15_unknown_up_compact) } }
                ?: stringResource(R.string.w15_none),
            countText = topUp?.let { stringResource(R.string.w15_times_fmt, it.skipCount) },
            trailingOpenIcon = false,
            onClick = null,
        )
    }
}

@Composable
private fun SponsorBlockTopHitRow(
    label: String,
    title: String,
    countText: String?,
    trailingOpenIcon: Boolean,
    onClick: (() -> Unit)?,
) {
    val rowModifier = Modifier
        .fillMaxWidth()
        .clip(AppShapes.container(ContainerLevel.Chip))
        .then(
            if (onClick != null) {
                Modifier
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = AppSpacingTokens.Small, vertical = 4.dp)
            } else {
                Modifier.padding(horizontal = AppSpacingTokens.Small, vertical = 2.dp)
            }
        )

    Row(
        modifier = rowModifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppText(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
            )
            AppText(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = AppContentColors.primaryText(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (countText != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SponsorBlockInsightPill(text = countText)
                if (trailingOpenIcon) {
                    AppIcon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = stringResource(R.string.w15_sb_open_video),
                        modifier = Modifier.size(14.dp),
                        tint = AppContentColors.secondaryText(),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SponsorBlockRecentSection(
    summary: SponsorBlockInsightSummary,
    onRequestClear: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (summary.recentRecords.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                AppText(
                    text = stringResource(R.string.w15_sb_no_skips_yet),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(AppShapes.container(ContainerLevel.Chip))
                    .clickable(
                        role = Role.Button,
                        onClick = appActionWithFeedback(AppHapticScene.MENUS) { expanded = !expanded },
                    )
                    .padding(horizontal = AppSpacingTokens.Medium, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    AppText(
                        text = stringResource(R.string.w15_sb_recent_skips_fmt, summary.recentRecords.size),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.primaryText(),
                    )
                    if (expanded) {
                        AppText(
                            text = stringResource(R.string.w15_sb_tap_for_detail),
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    AppText(
                        text = stringResource(if (expanded) R.string.w15_sb_collapse_all else R.string.w15_sb_expand_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = sponsorBlockInsightAccentColor(),
                    )
                    AppIcon(
                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = sponsorBlockInsightAccentColor(),
                    )
                }
            }
            if (expanded) {
                summary.recentRecords.forEach { record ->
                    SponsorBlockCompactRecordRow(record = record)
                }
                if (onRequestClear != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        AppTextButton(
                            onClick = appActionWithFeedback(AppHapticScene.MENUS, onRequestClear),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                AppIcon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                                AppText(
                                    text = stringResource(R.string.w15_sb_clear_history),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SponsorBlockCompactRecordRow(record: SponsorBlockSkipRecord) {
    val context = LocalContext.current
    var showDetailDialog by remember(record.timestampMs, record.segmentId) { mutableStateOf(false) }

    if (showDetailDialog) {
        SponsorBlockRecordDetailDialog(
            record = record,
            onDismiss = { showDetailDialog = false },
        )
    }

    val openDetail = appActionWithFeedback(AppHapticScene.MENUS) { showDetailDialog = true }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.52f))
            .appCombinedClickable(
                onClick = openDetail,
                onLongClick = openDetail,
            )
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageAwareAsyncImage(
            model = ImageRequest.Builder(context)
                .data(FormatUtils.fixImageUrl(record.videoCoverUrl))
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(96.dp)
                .height(60.dp)
                .clip(AppShapes.container(ContainerLevel.Chip))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppText(
                text = record.videoTitle.ifBlank { stringResource(R.string.w15_unknown_video) },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = AppContentColors.primaryText(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PageAwareAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(FormatUtils.fixImageUrl(record.upFaceUrl))
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                AppText(
                    text = record.upName.ifBlank { stringResource(R.string.w15_unknown_up) },
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                SponsorBlockInsightPill(text = record.segmentCategoryName)
            }
            AppText(
                text = stringResource(R.string.w15_sb_saved_time_fmt, record.progressText, record.savedText),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SponsorBlockRecordDetailDialog(
    record: SponsorBlockSkipRecord,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val videoUrl = remember(record.bvid) { sponsorBlockWrappedVideoUrl(record.bvid) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w15_sb_skip_detail)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SponsorBlockInsightDetailLine(
                    label = stringResource(R.string.w15_video),
                    value = record.videoTitle.ifBlank { stringResource(R.string.w15_unknown_video) },
                )
                SponsorBlockInsightDetailLine(
                    label = stringResource(R.string.w15_up_spaced),
                    value = record.upName.ifBlank { stringResource(R.string.w15_unknown_up) },
                )
                SponsorBlockInsightDetailLine(
                    label = stringResource(R.string.w15_sb_seg_type),
                    value = "${record.segmentCategoryName} · ${record.triggerLabel}",
                )
                SponsorBlockInsightDetailLine(
                    label = stringResource(R.string.w15_sb_jump_range),
                    value = stringResource(R.string.w15_sb_saved_time_fmt, record.progressText, record.savedText),
                )
                SponsorBlockInsightDetailLine(
                    label = stringResource(R.string.w15_sb_skip_time),
                    value = INSIGHT_RECORD_TIME_FORMATTER.format(
                        Instant.ofEpochMilli(record.timestampMs).atZone(ZoneId.systemDefault())
                    ),
                )
                if (record.bvid.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SponsorBlockInsightDetailLine(label = "BVID", value = record.bvid)
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            AppTextButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("BVID", record.bvid))
                                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_sb_bvid_copied))
                                },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    AppIcon(Icons.Outlined.ContentCopy, null, Modifier.size(14.dp))
                                    AppText(stringResource(R.string.w15_copy))
                                }
                            }
                            if (videoUrl != null) {
                                AppTextButton(onClick = { uriHandler.openUri(videoUrl) }) {
                                    AppText(stringResource(R.string.w15_sb_open_video))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.w15_close))
            }
        },
    )
}

@Composable
private fun SponsorBlockInsightDetailLine(
    label: String,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText(),
        )
        AppText(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.primaryText(),
            textAlign = TextAlign.Start,
        )
    }
}

@Composable
private fun SponsorBlockInsightPill(text: String) {
    Box(
        modifier = Modifier
            .clip(AppShapes.container(ContainerLevel.Pill))
            .background(
                if (isMiuixNonGlassEnabled()) MaterialTheme.colorScheme.surfaceContainerHighest
                else AppContentColors.accent().copy(alpha = 0.12f)
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        AppText(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = sponsorBlockInsightAccentColor(),
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun sponsorBlockInsightAccentColor(): Color =
    if (isMiuixNonGlassEnabled()) AppContentColors.primaryText()
    else AppContentColors.accent()
