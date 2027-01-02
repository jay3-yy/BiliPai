package com.android.purebilibili.feature.download

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.app.rememberStatusBarLazyListState
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppLazyRow
import com.android.purebilibili.core.ui.components.AppLiquidAwareSearchField
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.PinyinUtils
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.util.rememberHapticFeedback
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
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
    val audioQualityLabel = stringResource(R.string.w12_audio)
    val selectableQualities = remember(qualityOptions, audioQualityLabel) {
        appendBatchAudioDownloadOption(qualityOptions, audioQualityLabel)
    }
    val preferences = rememberDownloadPreferenceState(selectableQualities, currentQuality) ?: return

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        useWindowPredictiveBack = true,
    ) {
        BatchDownloadSheetContent(
            title = title,
            candidates = candidates,
            selectableQualities = selectableQualities,
            preferences = preferences,
            downloadedIds = downloadedIds,
            audioDownloadedIds = audioDownloadedIds,
            onConfirm = onConfirm,
            onDismiss = onDismiss,
            isLoadingCandidates = isLoadingCandidates,
            failedExpansionCount = failedExpansionCount,
            onRetryExpansion = onRetryExpansion,
            groupPartsByVideo = groupPartsByVideo,
            candidateLoadNotice = candidateLoadNotice,
            collectionExpandLabel = collectionExpandLabel,
            onExpandCollection = onExpandCollection,
            vipQualityIds = vipQualityIds,
        )
    }
}

@Composable
internal fun BatchDownloadSheetContent(
    title: String,
    candidates: List<BatchDownloadCandidate>,
    selectableQualities: List<Pair<Int, String>>,
    preferences: DownloadPreferenceState,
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

    val workingCandidates = remember(candidates, selectionOverrides) {
        candidates.map { candidate ->
            val override = selectionOverrides[candidate.id]
            if (override != null && override != candidate.selected) candidate.copy(selected = override) else candidate
        }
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
    val selectedCandidates = remember(workingCandidates) { workingCandidates.filter { it.selected } }
    val selectedCount = selectedCandidates.size
    val selectedDurationSeconds = remember(selectedCandidates) {
        selectedCandidates.sumOf { it.durationSeconds.coerceAtLeast(0) }
    }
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

    val activeDownloadedIds = if (isBatchAudioDownloadQuality(preferences.selectedQuality)) {
        audioDownloadedIds
    } else {
        downloadedIds
    }
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = configuration.screenHeightDp.dp),
    ) {
        val screenHeightDp = maxHeight.value.toInt().coerceAtLeast(1)
        val dialogMaxHeight = resolveBatchDownloadDialogMaxHeight(screenHeightDp).dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = dialogMaxHeight)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            BatchDownloadSheetHeader(
                title = title,
                totalCount = workingCandidates.size,
                selectedCount = selectedCount,
                selectedDurationSeconds = selectedDurationSeconds,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                isLoadingCandidates = isLoadingCandidates,
                failedExpansionCount = failedExpansionCount,
                onRetryExpansion = onRetryExpansion,
                candidateLoadNotice = candidateLoadNotice,
                collectionExpandLabel = collectionExpandLabel,
                onExpandCollection = onExpandCollection,
                onSelectAll = { updateCandidates(selectAllBatchDownloadCandidates(visibleCandidates)) },
                onInvertSelection = { updateCandidates(invertBatchDownloadCandidateSelection(visibleCandidates)) },
                onSelectOnlyUndownloaded = {
                    updateCandidates(
                        selectOnlyUndownloadedBatchCandidates(
                            candidates = visibleCandidates,
                            downloadedIds = activeDownloadedIds,
                        )
                    )
                },
                onClearSelection = { updateCandidates(clearBatchDownloadCandidateSelection(visibleCandidates)) },
            )

            Spacer(modifier = Modifier.height(8.dp))

            val defaultSectionLabel = stringResource(R.string.w13_dl_default_section)
            val sectionBuckets = remember(visibleCandidates, hasMultipleSections) {
                if (hasMultipleSections) {
                    visibleCandidates.groupBy { it.sectionId to it.sectionTitle.trim() }
                } else {
                    mapOf((0L to "") to visibleCandidates)
                }
            }

            // 单一垂直滚动容器，彻底避免外层 verticalScroll 与内层 LazyColumn 手势竞争。
            LazyColumn(
                state = rememberStatusBarLazyListState(overlay = true),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) {
                if (visibleCandidates.isEmpty() && searchQuery.isNotBlank()) {
                    item(key = "search_empty", contentType = "search_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AppText(
                                text = stringResource(R.string.w13_dl_search_parts_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppContentColors.secondaryText(),
                            )
                            AppTextButton(onClick = { searchQuery = "" }) {
                                AppText(stringResource(R.string.sm_dl_clear_search))
                            }
                        }
                    }
                } else {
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
                                                stringResource(
                                                    R.string.w13_dl_collapse_video_parts_fmt,
                                                    stringResource(if (collapsed) R.string.w13_expand else R.string.w13_collapse),
                                                    video.title,
                                                    group.size,
                                                ),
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
            }

            Spacer(modifier = Modifier.height(8.dp))
            AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.height(10.dp))

            BatchDownloadSheetFooter(
                selectableQualities = selectableQualities,
                vipQualityIds = vipQualityIds,
                preferences = preferences,
                selectedCount = selectedCount,
                confirmEnabled = !preferences.saving &&
                    !isLoadingCandidates &&
                    selectableQualities.any { it.first == preferences.selectedQuality } &&
                    canConfirmBatchDownload(workingCandidates),
                onDismiss = onDismiss,
                onConfirm = {
                    val confirmedCandidates = workingCandidates
                    scope.launch {
                        preferences.confirm(context) { quality, options ->
                            onConfirm(quality, options, confirmedCandidates)
                        }
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchDownloadSheetHeader(
    title: String,
    totalCount: Int,
    selectedCount: Int,
    selectedDurationSeconds: Int,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isLoadingCandidates: Boolean,
    failedExpansionCount: Int,
    onRetryExpansion: () -> Unit,
    candidateLoadNotice: String?,
    collectionExpandLabel: String?,
    onExpandCollection: (() -> Unit)?,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onSelectOnlyUndownloaded: () -> Unit,
    onClearSelection: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppText(
                text = stringResource(R.string.w13_dl_batch_cache),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            val summaryText = buildString {
                append(
                    localizedString(
                        R.string.w13_dl_selected_progress_fmt,
                        "已选 $selectedCount / $totalCount",
                        selectedCount,
                        totalCount,
                    )
                )
                if (selectedDurationSeconds > 0) {
                    append(" · ")
                    append(FormatUtils.formatDuration(selectedDurationSeconds))
                }
            }
            AppText(
                text = summaryText,
                style = MaterialTheme.typography.labelMedium,
                color = AppContentColors.accent(),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        AppText(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.secondaryText(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (isLoadingCandidates) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppCircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                AppText(stringResource(R.string.w13_dl_loading_parts), style = MaterialTheme.typography.bodySmall)
            }
        } else if (failedExpansionCount > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    stringResource(R.string.w13_dl_failed_expand_parts_fmt, failedExpansionCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.error(),
                    modifier = Modifier.weight(1f),
                )
                AppTextButton(onClick = onRetryExpansion) {
                    AppText(stringResource(R.string.w13_dl_retry_expand_parts))
                }
            }
        }

        candidateLoadNotice?.let { message ->
            Spacer(modifier = Modifier.height(6.dp))
            AppText(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
        if (!collectionExpandLabel.isNullOrBlank() && onExpandCollection != null) {
            Spacer(modifier = Modifier.height(8.dp))
            AppOutlinedButton(
                enabled = !isLoadingCandidates,
                onClick = onExpandCollection,
            ) {
                AppText(collectionExpandLabel)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppFilterChip(
                enabled = !isLoadingCandidates,
                selected = false,
                onClick = onSelectAll,
                label = {
                    AppText(
                        stringResource(
                            if (searchQuery.isBlank()) R.string.w13_select_all else R.string.w13_dl_select_matching
                        )
                    )
                },
            )
            AppFilterChip(
                enabled = !isLoadingCandidates,
                selected = false,
                onClick = onInvertSelection,
                label = { AppText(stringResource(R.string.w13_dl_invert_selection)) },
            )
            AppFilterChip(
                enabled = !isLoadingCandidates,
                selected = false,
                onClick = onSelectOnlyUndownloaded,
                label = { AppText(stringResource(R.string.w13_dl_only_undownloaded)) },
            )
            if (selectedCount > 0) {
                AppFilterChip(
                    enabled = !isLoadingCandidates,
                    selected = false,
                    onClick = onClearSelection,
                    label = { AppText(stringResource(R.string.w13_dl_clear_selection)) },
                )
            }
        }

        if (totalCount > 6) {
            Spacer(modifier = Modifier.height(8.dp))
            AppLiquidAwareSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = stringResource(R.string.w13_dl_search_parts_hint),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchDownloadSheetFooter(
    selectableQualities: List<Pair<Int, String>>,
    vipQualityIds: Set<Int>,
    preferences: DownloadPreferenceState,
    selectedCount: Int,
    confirmEnabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val isAudioSelected = isBatchAudioDownloadQuality(preferences.selectedQuality)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppText(
            text = stringResource(R.string.w13_dl_unified_quality),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = AppContentColors.primaryText(),
        )
        AppLazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                count = selectableQualities.size,
                key = { selectableQualities[it].first },
                contentType = { "quality_chip" },
            ) { index ->
                val (qualityId, qualityLabel) = selectableQualities[index]
                val selected = preferences.selectedQuality == qualityId
                AppFilterChip(
                    selected = selected,
                    onClick = { preferences.selectedQuality = qualityId },
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AppText(qualityLabel, maxLines = 1)
                            if (requiresDownloadVipQuality(qualityId, vipQualityIds)) {
                                DownloadVipBadge()
                            }
                        }
                    },
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppFilterChip(
                selected = preferences.includeDanmaku,
                onClick = { preferences.includeDanmaku = !preferences.includeDanmaku },
                label = { AppText(stringResource(R.string.w13_dl_pref_danmaku_short)) },
            )
            if (!isAudioSelected) {
                AppFilterChip(
                    selected = preferences.includeSubtitle,
                    onClick = { preferences.includeSubtitle = !preferences.includeSubtitle },
                    label = { AppText(stringResource(R.string.w13_dl_pref_subtitle_short)) },
                )
            }
            AppFilterChip(
                selected = preferences.rememberSelection,
                onClick = { preferences.rememberSelection = !preferences.rememberSelection },
                label = { AppText(stringResource(R.string.w13_dl_pref_remember_short)) },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppOutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            ) {
                AppText(stringResource(R.string.w13_cancel))
            }
            AppButton(
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                enabled = confirmEnabled,
            ) {
                AppText(
                    if (selectedCount > 0) {
                        stringResource(R.string.w13_dl_add_to_queue_count_fmt, selectedCount)
                    } else {
                        stringResource(R.string.w13_dl_add_to_queue)
                    }
                )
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
            .heightIn(min = 48.dp)
            .toggleable(
                value = candidate.selected,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppCheckbox(
            enabled = enabled,
            checked = candidate.selected,
            onCheckedChange = null,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            AppText(
                candidate.label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        AppShapes.container(ContainerLevel.Pill),
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                AppText(
                    stringResource(R.string.w13_dl_already_exists),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
            }
        }
    }
}
