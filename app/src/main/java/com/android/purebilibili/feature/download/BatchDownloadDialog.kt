package com.android.purebilibili.feature.download

import com.android.purebilibili.app.rememberStatusBarLazyListState

import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.core.util.HapticType

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppFilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppRadioButton
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppModalBottomSheet
import androidx.compose.ui.platform.LocalConfiguration
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppLiquidAwareSearchField
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.PinyinUtils
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun BatchDownloadDialog(
    title: String,
    candidates: List<BatchDownloadCandidate>,
    qualityOptions: List<Pair<Int, String>>,
    currentQuality: Int,
    downloadedIds: Set<String>,
    audioDownloadedIds: Set<String> = emptySet(),
    onConfirm: (Int, DownloadOptions, List<BatchDownloadCandidate>) -> Unit,
    onDismiss: () -> Unit,
    isLoadingCandidates: Boolean = false,
    failedExpansionCount: Int = 0,
    onRetryExpansion: () -> Unit = {},
    groupPartsByVideo: Boolean = false,
    candidateLoadNotice: String? = null,
    collectionExpandLabel: String? = null,
    onExpandCollection: (() -> Unit)? = null,
    vipQualityIds: Set<Int> = emptySet(),
) {
    var selectionOverrides by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var collapsedVideos by remember { mutableStateOf<Set<String>>(emptySet()) }
    var searchQuery by remember { mutableStateOf("") }
    val workingCandidates = candidates.map { candidate ->
        candidate.copy(selected = selectionOverrides[candidate.id] ?: candidate.selected)
    }
    val visibleCandidates = remember(workingCandidates, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            workingCandidates
        } else {
            workingCandidates.filter { candidate ->
                PinyinUtils.matches(candidate.label, trimmed) ||
                    PinyinUtils.matches(candidate.title, trimmed) ||
                    (candidate.sectionTitle.isNotBlank() && PinyinUtils.matches(candidate.sectionTitle, trimmed)) ||
                    candidate.bvid.contains(trimmed, ignoreCase = true)
            }
        }
    }
    val selectedCandidates = workingCandidates.filter { it.selected }
    val selectedCount = selectedCandidates.size
    val selectedDurationSeconds = selectedCandidates.sumOf { it.durationSeconds.coerceAtLeast(0) }
    val hasMultipleSections = remember(workingCandidates) {
        workingCandidates.map { it.sectionId to it.sectionTitle.trim() }.distinct().size > 1
    }
    val selectionHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.REFRESH)
    fun updateCandidates(next: List<BatchDownloadCandidate>) {
        val previousIds = workingCandidates.filter { it.selected }.map { it.id }.toSet()
        val nextMap = next.associate { it.id to it.selected }
        selectionOverrides = selectionOverrides + nextMap
        val updatedIds = workingCandidates.mapNotNull { candidate ->
            val selected = nextMap[candidate.id] ?: candidate.selected
            if (selected) candidate.id else null
        }.toSet()
        if (previousIds != updatedIds) selectionHaptic(HapticType.LIGHT)
    }
    val audioQualityLabel = stringResource(R.string.w12_audio)
    val selectableQualities = remember(qualityOptions, audioQualityLabel) {
        appendBatchAudioDownloadOption(qualityOptions, audioQualityLabel)
    }
    val preferences = rememberDownloadPreferenceState(selectableQualities, currentQuality) ?: return
    val activeDownloadedIds = if (isBatchAudioDownloadQuality(preferences.selectedQuality)) {
        audioDownloadedIds
    } else {
        downloadedIds
    }
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        useWindowPredictiveBack = true,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = configuration.screenHeightDp.dp),
        ) {
            val screenHeightDp = maxHeight.value.toInt().coerceAtLeast(1)
            val dialogMaxHeight = resolveBatchDownloadDialogMaxHeight(screenHeightDp).dp
            val candidateListMaxHeight = resolveBatchDownloadCandidateListMaxHeight(
                screenHeightDp = screenHeightDp,
                qualityOptionCount = selectableQualities.size
            ).dp

            Column(
                modifier = Modifier
                    .heightIn(max = dialogMaxHeight)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                AppText(
                    text = stringResource(R.string.w13_dl_batch_cache),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                AppText(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(16.dp))
                if (isLoadingCandidates) {
                    AppText(stringResource(R.string.w13_dl_loading_parts), style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(8.dp))
                } else if (failedExpansionCount > 0) {
                    AppText(
                        stringResource(R.string.w13_dl_failed_expand_parts_fmt, failedExpansionCount),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    AppOutlinedButton(onClick = onRetryExpansion) { AppText(stringResource(R.string.w13_dl_retry_expand_parts)) }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                candidateLoadNotice?.let { message ->
                    AppText(message, style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (!collectionExpandLabel.isNullOrBlank() && onExpandCollection != null) {
                    AppOutlinedButton(
                        enabled = !isLoadingCandidates,
                        onClick = onExpandCollection,
                    ) {
                        AppText(collectionExpandLabel)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppFilterChip(
                        enabled = !isLoadingCandidates,
                        selected = false,
                        onClick = {
                            updateCandidates(selectAllBatchDownloadCandidates(visibleCandidates))
                        },
                        label = { AppText(stringResource(if (searchQuery.isBlank()) R.string.w13_select_all else R.string.w13_dl_select_matching)) }
                    )
                    AppFilterChip(
                        enabled = !isLoadingCandidates,
                        selected = false,
                        onClick = {
                            updateCandidates(invertBatchDownloadCandidateSelection(visibleCandidates))
                        },
                        label = { AppText(stringResource(R.string.w13_dl_invert_selection)) }
                    )
                    AppFilterChip(
                        enabled = !isLoadingCandidates,
                        selected = false,
                        onClick = {
                            updateCandidates(selectOnlyUndownloadedBatchCandidates(
                                candidates = visibleCandidates,
                                downloadedIds = activeDownloadedIds
                            ))
                        },
                        label = { AppText(stringResource(R.string.w13_dl_only_undownloaded)) }
                    )
                }

                if (workingCandidates.size > 6) {
                    Spacer(modifier = Modifier.height(10.dp))
                    AppLiquidAwareSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = stringResource(R.string.w13_dl_search_parts_hint),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AppText(
                        text = stringResource(R.string.w13_dl_select_items),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val summaryText = buildString {
                        append(localizedString(R.string.w13_dl_selected_progress_fmt, "已选 $selectedCount / ${workingCandidates.size}", selectedCount, workingCandidates.size))
                        if (selectedDurationSeconds > 0) {
                            append(" · ")
                            append(FormatUtils.formatDuration(selectedDurationSeconds))
                        }
                    }
                    AppText(
                        text = summaryText,
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.secondaryText(),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                val defaultSectionLabel = stringResource(R.string.w13_dl_default_section)
                LazyColumn(
                    state = rememberStatusBarLazyListState(overlay = true),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = candidateListMaxHeight)
                ) {
                    val sectionBuckets = if (hasMultipleSections) {
                        visibleCandidates.groupBy { it.sectionId to it.sectionTitle.trim() }
                    } else {
                        mapOf((0L to "") to visibleCandidates)
                    }
                    sectionBuckets.forEach { (section, sectionCandidates) ->
                        val sectionLabel = section.second.ifBlank { defaultSectionLabel }
                        val sectionKey = "${section.first}:${section.second}"
                        if (hasMultipleSections) {
                            item(key = "section:$sectionKey", contentType = "section") {
                                val allSectionSelected = sectionCandidates.all { it.selected }
                                val sectionSelectedCount = sectionCandidates.count { it.selected }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    AppText(
                                        text = "$sectionLabel（$sectionSelectedCount/${sectionCandidates.size}）",
                                        style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                                        fontWeight = FontWeight.SemiBold,
                                        color = AppContentColors.accent(),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    AppTextButton(
                                        enabled = !isLoadingCandidates,
                                        onClick = {
                                            val nextSelected = !allSectionSelected
                                            updateCandidates(sectionCandidates.map { it.copy(selected = nextSelected) })
                                        },
                                    ) {
                                        AppText(stringResource(if (allSectionSelected) R.string.w13_dl_cancel_section else R.string.w13_dl_select_section))
                                    }
                                }
                            }
                        }
                        val groups = if (groupPartsByVideo) sectionCandidates.groupBy { it.bvid }.values
                        else listOf(sectionCandidates)
                        for (group in groups) {
                            val video = group.firstOrNull()
                            val partsKey = video?.let { "parts:$sectionKey:${it.bvid}" }
                            if (groupPartsByVideo && group.size > 1 && video != null && partsKey != null) {
                                item(key = partsKey, contentType = "parts_header") {
                                    val collapsed = partsKey in collapsedVideos
                                    val allPartsSelected = group.all { it.selected }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AppTextButton(
                                            onClick = {
                                                collapsedVideos = if (collapsed) collapsedVideos - partsKey
                                                else collapsedVideos + partsKey
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            AppText(
                                                stringResource(R.string.w13_dl_collapse_video_parts_fmt, stringResource(if (collapsed) R.string.w13_expand else R.string.w13_collapse), video.title, group.size),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        AppTextButton(
                                            enabled = !isLoadingCandidates,
                                            onClick = {
                                                val nextSelected = !allPartsSelected
                                                updateCandidates(group.map { it.copy(selected = nextSelected) })
                                            },
                                        ) {
                                            AppText(stringResource(if (allPartsSelected) R.string.w13_cancel else R.string.w13_select_all))
                                        }
                                    }
                                }
                            }
                            if (!groupPartsByVideo || partsKey == null || partsKey !in collapsedVideos || group.size == 1) {
                                items(group, key = { it.id }, contentType = { "candidate" }) { candidate ->
                                    CandidateRow(
                                        candidate = candidate,
                                        enabled = !isLoadingCandidates,
                                        exists = candidate.id in activeDownloadedIds,
                                        onCheckedChange = { checked ->
                                            updateCandidates(listOf(candidate.copy(selected = checked)))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                DownloadPreferenceControls(preferences, Modifier.fillMaxWidth())

                Spacer(modifier = Modifier.height(16.dp))

                AppText(
                    text = stringResource(R.string.w13_dl_unified_quality),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))

                selectableQualities.forEach { (qualityId, qualityLabel) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { preferences.selectedQuality = qualityId }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppRadioButton(
                            selected = preferences.selectedQuality == qualityId,
                            onClick = { preferences.selectedQuality = qualityId }
                        )
                        AppText(
                            text = qualityLabel,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        if (requiresDownloadVipQuality(qualityId, vipQualityIds)) {
                            Spacer(modifier = Modifier.width(8.dp))
                            DownloadVipBadge()
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppOutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        AppText(stringResource(R.string.w13_cancel))
                    }
                    AppButton(
                        onClick = {
                            val confirmedCandidates = workingCandidates
                            scope.launch {
                                preferences.confirm(context) { quality, options ->
                                    onConfirm(quality, options, confirmedCandidates)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !preferences.saving && !isLoadingCandidates &&
                            selectableQualities.any { it.first == preferences.selectedQuality } &&
                            canConfirmBatchDownload(workingCandidates)
                    ) {
                        AppText(if (selectedCount > 0) stringResource(R.string.w13_dl_add_to_queue_count_fmt, selectedCount) else stringResource(R.string.w13_dl_add_to_queue))
                    }
                }
            }
        }
    }
}

@Composable
private fun CandidateRow(
    candidate: BatchDownloadCandidate,
    enabled: Boolean,
    exists: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!candidate.selected) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppCheckbox(
            enabled = enabled,
            checked = candidate.selected,
            onCheckedChange = onCheckedChange,
        )
        Column(modifier = Modifier.weight(1f)) {
            AppText(candidate.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val subtitleParts = buildList {
                if (candidate.label != candidate.title) add(candidate.title)
                if (candidate.durationSeconds > 0) add(FormatUtils.formatDuration(candidate.durationSeconds))
            }
            if (subtitleParts.isNotEmpty()) {
                AppText(
                    subtitleParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (exists) {
            AppText(
                stringResource(R.string.w13_dl_already_exists),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, AppShapes.container(ContainerLevel.Pill))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}
