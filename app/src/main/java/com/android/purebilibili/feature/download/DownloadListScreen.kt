package com.android.purebilibili.feature.download

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.app.StatusBarScrollableContent
import com.android.purebilibili.core.util.responsiveContentWidth

import com.android.purebilibili.core.ui.components.AppTextButton as TextButton

import com.android.purebilibili.core.util.HapticType

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.rememberPlatformIcon
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.R
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppTextButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext

import com.android.purebilibili.core.ui.components.VideoListLayoutToggle
import com.android.purebilibili.core.ui.components.resolveVideoListColumns
import com.android.purebilibili.core.ui.components.rememberVideoListLayoutControl
import com.android.purebilibili.core.ui.components.videoListItemModifier
import com.android.purebilibili.core.ui.components.AnimatedVideoListItem
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders

import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppSpacingTokens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
//  Material Icons
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.ImmersiveAppScaffold as AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppMoreIcon
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.core.ui.components.AppWindowActionMenu
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.feature.home.components.cards.HorizontalVideoCardFrame
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLiquidAwareSearchField
import com.android.purebilibili.core.util.NetworkUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.LocalAppTopBarIconBackdrop
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.LocalNavigationControlMotionGroup
import com.android.purebilibili.navigation3.rememberNavigationControlMotionGroup
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogActionTone

private val downloadDeletionPersistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 *  离线缓存列表页面
 */
private fun resolveDownloadSortIcon(order: DownloadListSortOrder): ImageVector = when (order) {
    DownloadListSortOrder.RECENT_FIRST -> Icons.Outlined.Schedule
    DownloadListSortOrder.OLDEST_FIRST -> Icons.Outlined.History
    DownloadListSortOrder.SIZE_DESC -> Icons.Outlined.Folder
    DownloadListSortOrder.DURATION_DESC -> Icons.Outlined.Timer
    DownloadListSortOrder.TITLE_ASC -> Icons.Outlined.Sort
    DownloadListSortOrder.STATUS_FIRST -> Icons.Outlined.PlayCircleOutline
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadListScreen(
    onBack: () -> Unit,
    onVideoClick: (String) -> Unit,  // bvid - 在线播放
    onOfflineVideoClick: (String) -> Unit = {}  // 🔧 [新增] taskId - 离线播放
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        com.android.purebilibili.core.util.AnalyticsHelper.logScreenView("DownloadListScreen")
    }
    val actionScope = rememberCoroutineScope()
    val deleteDialogExitDelayMs = if (com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled) {
        com.android.purebilibili.core.ui.AppGlassPopupMotionSpec.UnanchoredExitMillis.toLong()
    } else 0L
    var deletingTaskId by remember { mutableStateOf<String?>(null) }
    val downloadHaptic = com.android.purebilibili.core.util.rememberVisibleHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.REFRESH)
    val listLayout = rememberVideoListLayoutControl(defaultSingleColumn = true)
    val gridState = rememberLazyGridState()
    StatusBarScrollableContent(gridState, enabled = deletingTaskId == null)
    val tasks by DownloadManager.tasks.collectAsStateWithLifecycle()
    val downloadsInitialized by DownloadManager.isInitialized.collectAsStateWithLifecycle()
    var isNetworkAvailable by remember(context) { mutableStateOf(NetworkUtils.isNetworkAvailable(context)) }
    val customDownloadPath by remember(context) {
        SettingsManager.getDownloadPath(context)
    }.collectAsStateWithLifecycle(initialValue = null)
    val downloadExportTreeUri by remember(context) {
        SettingsManager.getDownloadExportTreeUri(context)
    }.collectAsStateWithLifecycle(initialValue = null)
    val storedSortOrderKey by remember(context) {
        SettingsManager.getDownloadListSortOrder(context)
    }.collectAsStateWithLifecycle(initialValue = null)
    val sortOrder = remember(storedSortOrderKey) {
        DownloadListSortOrder.fromStorageKey(storedSortOrderKey)
    }
    val groupMultiPart by remember(context) {
        SettingsManager.getDownloadListGroupMultiPart(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val downloadWifiOnly by remember(context) {
        SettingsManager.getDownloadWifiOnly(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val maxConcurrentDownloads by remember(context) {
        SettingsManager.getDownloadMaxConcurrent(context)
    }.collectAsStateWithLifecycle(initialValue = DEFAULT_MAX_CONCURRENT_DOWNLOADS)
    val speedLimitKbps by remember(context) {
        SettingsManager.getDownloadSpeedLimitKbps(context)
    }.collectAsStateWithLifecycle(initialValue = 0)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterMode by rememberSaveable { mutableStateOf(DownloadListFilterMode.ALL) }
    val hasActiveSearch = searchQuery.isNotBlank()
    val hasActiveFilter = filterMode != DownloadListFilterMode.ALL
    val allTaskList = remember(tasks) { tasks.values.toList() }
    val taskList = remember(allTaskList, searchQuery, sortOrder) {
        filterAndSortDownloadTasks(
            tasks = allTaskList,
            query = searchQuery,
            sortOrder = sortOrder,
        )
    }
    val completedTasks = remember(allTaskList) { allTaskList.filter { it.isComplete } }
    val recentResumeTask by produceState<DownloadTask?>(null, completedTasks) {
        value = withContext(Dispatchers.IO) {
            resolveMostRecentOfflineResumeTask(completedTasks, isPlayable = ::isDownloadTaskPlayableOffline)
        }
    }
    val displayEntries = remember(taskList, allTaskList, groupMultiPart, filterMode) {
        filterDownloadListEntries(
            entries = buildDownloadListEntries(
                tasks = taskList,
                groupMultiPart = groupMultiPart,
            ),
            filterMode = filterMode,
            allTasks = allTaskList,
        )
    }
    var expandedGroupKeys by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var activeSheetGroupKey by remember { mutableStateOf<String?>(null) }
    var pendingDeleteTask by remember { mutableStateOf<com.android.purebilibili.feature.download.DownloadTask?>(null) }
    var pendingDeleteGroup by remember { mutableStateOf<DownloadListEntry.MultiPartGroup?>(null) }
    var dissolvingTaskIds by remember { mutableStateOf(setOf<String>()) }
    var refreshingDanmakuTaskIds by remember { mutableStateOf(emptySet<String>()) }
    var refreshingSubtitleTaskIds by remember { mutableStateOf(emptySet<String>()) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedTaskIds by remember { mutableStateOf(emptySet<String>()) }
    var pendingBatchDeleteIds by remember { mutableStateOf(emptySet<String>()) }
    var deletingBatch by remember { mutableStateOf(false) }
    var exportingBatch by remember { mutableStateOf(false) }
    var pendingClearFailedConfirm by remember { mutableStateOf(false) }
    var inspectingFailureTask by remember { mutableStateOf<DownloadTask?>(null) }
    var inspectingDetailTask by remember { mutableStateOf<DownloadTask?>(null) }
    var supplementTargetGroup by remember { mutableStateOf<DownloadListEntry.MultiPartGroup?>(null) }
    var supplementReport by remember { mutableStateOf<FeedBatchDownloadReport?>(null) }
    val exportDirectoryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        actionScope.launch {
            val message = if (DownloadManager.configureExportDirectory(context, uri)) {
                R.string.settings_download_folder_set
            } else {
                R.string.settings_download_folder_permission_failed
            }
            AppStatusPillBus.showOrToast(context, message)
        }
    }

    fun refreshAssetForTasks(
        targetTasks: List<DownloadTask>,
        isSubtitleRefresh: Boolean,
        assetLabel: String,
        activeIds: Set<String>,
        updateActiveIds: ((Set<String>) -> Set<String>) -> Unit,
        refreshAction: suspend (String) -> Result<Int>,
    ) {
        val candidates = targetTasks.filter {
            it.isComplete &&
                it.id !in activeIds &&
                (!isSubtitleRefresh || !it.isAudioOnly)
        }
        if (candidates.isEmpty()) return
        if (!NetworkUtils.isNetworkAvailable(context)) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.sm_dl_no_network_refresh, assetLabel))
            return
        }
        val pendingIds = candidates.map { it.id }.toMutableSet()
        updateActiveIds { it + pendingIds }
        val pillKey = "download_refresh_$assetLabel"
        AppStatusPillBus.loading(
            message = if (candidates.size == 1) "正在更新$assetLabel..." else "正在更新 ${candidates.size} 个视频$assetLabel...",
            replaceKey = pillKey,
        )
        actionScope.launch {
            var successCount = 0
            var lastError: String? = null
            var completed = false
            try {
                candidates.forEach { target ->
                    val result = refreshAction(target.id)
                    result.onSuccess {
                        successCount++
                    }.onFailure { error ->
                        lastError = error.message
                    }
                    pendingIds.remove(target.id)
                    updateActiveIds { it - target.id }
                }
                completed = true
            } finally {
                if (pendingIds.isNotEmpty()) updateActiveIds { it - pendingIds }
                if (!completed) AppStatusPillBus.dismiss()
            }
            val message = when {
                candidates.size == 1 && successCount == 1 -> context.getString(R.string.sm_dl_updated_single, assetLabel)
                candidates.size == 1 -> context.getString(R.string.sm_dl_update_failed, assetLabel, lastError ?: context.getString(R.string.sm_dl_retry_later))
                successCount == candidates.size -> context.getString(R.string.sm_dl_updated_all, successCount, assetLabel)
                successCount > 0 -> context.getString(R.string.sm_dl_updated_partial, successCount, candidates.size, assetLabel)
                else -> context.getString(R.string.sm_dl_update_failed, assetLabel, lastError ?: context.getString(R.string.sm_dl_retry_later))
            }
            AppStatusPillBus.showOrToast(context, message, replaceKey = pillKey)
        }
    }

    fun refreshDanmakuForTasks(targetTasks: List<DownloadTask>) {
        refreshAssetForTasks(
            targetTasks = targetTasks,
            isSubtitleRefresh = false,
            assetLabel = context.getString(R.string.sm_dl_asset_danmaku),
            activeIds = refreshingDanmakuTaskIds,
            updateActiveIds = { update -> refreshingDanmakuTaskIds = update(refreshingDanmakuTaskIds) },
            refreshAction = DownloadManager::refreshTaskDanmaku,
        )
    }

    fun refreshSubtitleForTasks(targetTasks: List<DownloadTask>) {
        refreshAssetForTasks(
            targetTasks = targetTasks,
            isSubtitleRefresh = true,
            assetLabel = context.getString(R.string.sm_dl_asset_subtitle),
            activeIds = refreshingSubtitleTaskIds,
            updateActiveIds = { update -> refreshingSubtitleTaskIds = update(refreshingSubtitleTaskIds) },
            refreshAction = DownloadManager::refreshTaskSubtitle,
        )
    }

    fun handlePauseResumeTask(task: DownloadTask) {
        actionScope.launch {
            val currentTask = DownloadManager.tasks.value[task.id] ?: return@launch
            if (currentTask.isDownloading || currentTask.isWaitingForRetry) {
                DownloadManager.pauseDownload(task.id)
            } else if (currentTask.canResume) {
                DownloadManager.startDownload(task.id)
            }
            val updatedStatus = DownloadManager.tasks.value[task.id]?.status
            if (updatedStatus != null && updatedStatus != currentTask.status) {
                downloadHaptic(HapticType.LIGHT)
            }
        }
    }
    val completedTaskIds = remember(allTaskList, dissolvingTaskIds) {
        allTaskList.filter { it.isComplete && it.id !in dissolvingTaskIds }.map { it.id }.toSet()
    }
    val visibleCompletedTaskIds = remember(displayEntries, dissolvingTaskIds) {
        displayEntries
            .flatMap { it.tasks }
            .filter { it.isComplete && it.id !in dissolvingTaskIds }
            .map { it.id }
            .toSet()
    }
    val selectedCompletedIds = remember(selectedTaskIds, completedTaskIds) {
        selectedTaskIds.intersect(completedTaskIds)
    }
    val exitSelection = {
        selectionMode = false
        selectedTaskIds = emptySet<String>()
        pendingBatchDeleteIds = emptySet<String>()
    }
    com.android.purebilibili.core.ui.LocalNavigationBackHandler(enabled = selectionMode || hasActiveSearch) {
        if (selectionMode) {
            if (!deletingBatch) exitSelection()
        } else if (hasActiveSearch) {
            searchQuery = ""
        }
    }
    LaunchedEffect(completedTaskIds) {
        selectedTaskIds = selectedTaskIds.intersect(completedTaskIds)
        if (completedTaskIds.isEmpty() && !deletingBatch) exitSelection()
    }
    val currentDir = resolveDisplayedDownloadLocation(
        defaultManagedPath = remember(context) { SettingsManager.getDefaultDownloadPath(context) },
        customManagedPath = customDownloadPath,
        exportTreeUri = downloadExportTreeUri
    )

    val pageWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    val hasIncompleteTasks = allTaskList.any { !it.isComplete }
    val hasDownloadingTasks = allTaskList.any { it.status == DownloadStatus.DOWNLOADING }
    LaunchedEffect(context, pageWorkActive, hasIncompleteTasks) {
        if (!pageWorkActive || !hasIncompleteTasks) return@LaunchedEffect
        while (true) {
            isNetworkAvailable = NetworkUtils.isNetworkAvailable(context)
            delay(1_500L)
        }
    }

    // Keep one sampling loop alive across progress emissions and reset each task's baseline independently.
    var downloadSpeedsByTask by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    val latestTasks by rememberUpdatedState(tasks)
    LaunchedEffect(pageWorkActive, hasDownloadingTasks) {
        if (!pageWorkActive || !hasDownloadingTasks) {
            downloadSpeedsByTask = emptyMap()
            return@LaunchedEffect
        }
        var previousSamples = latestTasks.values
            .filter { it.status == DownloadStatus.DOWNLOADING }
            .associate { task -> task.id to task.assets.sumOf { it.downloadedBytes.coerceAtLeast(0L) } }
        while (true) {
            delay(1_000L)
            val samples = latestTasks.values
                .filter { it.status == DownloadStatus.DOWNLOADING }
                .associate { task ->
                    task.id to task.assets.sumOf { it.downloadedBytes.coerceAtLeast(0L) }
                }
            downloadSpeedsByTask = samples.mapValues { (taskId, totalBytes) ->
                previousSamples[taskId]?.let { previous ->
                    (totalBytes - previous).coerceAtLeast(0L)
                } ?: 0L
            }
            previousSamples = samples
        }
    }

    AppScaffold(
        topBarSurfaceColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AppTopBar(
                    title = if (selectionMode) stringResource(R.string.sm_dl_selected_count, selectedCompletedIds.size) else stringResource(R.string.sm_dl_title),
                    navigationIcon = {
                        com.android.purebilibili.core.ui.transition.AppTopBarBackCapsule(
                            onClick = {
                                if (selectionMode) {
                                    if (!deletingBatch) exitSelection()
                                } else onBack()
                            },
                            contentDescription = stringResource(if (selectionMode) R.string.sm_dl_exit_selection else R.string.common_back),
                            allowAutoLabel = !selectionMode,
                            icon = if (selectionMode) Icons.Outlined.Close else rememberAppBackIcon(),
                            isCloseIcon = selectionMode,
                        )
                    },
                    actions = {
                        val hasActive = allTaskList.any(::shouldPauseAllInclude)
                        val hasResumable = allTaskList.any(::shouldContinueAllInclude)
                        if (selectionMode) {
                            AppTextButton(onClick = exitSelection, enabled = !deletingBatch) {
                                AppText(stringResource(R.string.common_done))
                            }
                        } else {
                            if (allTaskList.isNotEmpty()) {
                                AppWindowActionMenu(
                                    groups = listOf(
                                        DownloadListSortOrder.entries.map { order ->
                                            AppWindowAction(
                                                label = localizedDownloadSortLabel(order),
                                                icon = resolveDownloadSortIcon(order),
                                                selected = sortOrder == order,
                                                onClick = {
                                                    if (sortOrder != order) {
                                                        actionScope.launch {
                                                            SettingsManager.setDownloadListSortOrder(
                                                                context,
                                                                order.storageKey,
                                                            )
                                                            gridState.scrollToItem(0)
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    ),
                                ) {
                                    AppIcon(
                                        imageVector = rememberPlatformIcon(
                                            resolveDownloadSortIcon(sortOrder)
                                        ),
                                        contentDescription = stringResource(R.string.sm_dl_sort_desc, localizedDownloadSortLabel(sortOrder)),
                                    )
                                }
                            }
                            val canManage = visibleCompletedTaskIds.isNotEmpty()
                            val hasAnyTasks = allTaskList.isNotEmpty()
                            val failedTaskCount = allTaskList.count { it.isFailed }
                            val hasFailedTasks = failedTaskCount > 0
                            val unexportedCompletedCount = if (downloadExportTreeUri.isNullOrBlank()) {
                                0
                            } else {
                                allTaskList.count {
                                    it.isComplete &&
                                        !it.hasCompleteExport &&
                                        !it.filePath.isNullOrBlank()
                                }
                            }
                            AppWindowActionMenu(
                                groups = listOf(
                                    buildList {
                                        add(
                                            AppWindowAction(
                                                label = stringResource(R.string.sm_dl_wifi_only),
                                                selected = downloadWifiOnly,
                                                onClick = {
                                                    val nextWifiOnly = !downloadWifiOnly
                                                    actionScope.launch {
                                                        DownloadManager.setWifiOnly(nextWifiOnly)
                                                        AppStatusPillBus.showOrToast(
                                                            context,
                                                            context.getString(if (nextWifiOnly) R.string.sm_dl_wifi_only_on_toast else R.string.sm_dl_wifi_only_off_toast)
                                                        )
                                                    }
                                                },
                                            )
                                        )
                                        add(
                                            AppWindowAction(
                                                label = stringResource(R.string.sm_dl_max_concurrent, maxConcurrentDownloads),
                                                children = (1..4).map { count ->
                                                    AppWindowAction(
                                                        label = stringResource(R.string.sm_dl_concurrent_count, count),
                                                        selected = maxConcurrentDownloads == count,
                                                        onClick = {
                                                            if (maxConcurrentDownloads != count) {
                                                                actionScope.launch {
                                                                    SettingsManager.setDownloadMaxConcurrent(
                                                                        context,
                                                                        count,
                                                                    )
                                                                    DownloadManager.triggerQueueSchedule()
                                                                }
                                                            }
                                                        },
                                                    )
                                                },
                                            )
                                        )
                                        val speedLimitOptions = listOf(
                                            0 to stringResource(R.string.sm_dl_unlimited),
                                            2048 to "2 MB/s",
                                            5120 to "5 MB/s",
                                            10240 to "10 MB/s",
                                        )
                                        val speedLimitLabel = speedLimitOptions.firstOrNull { it.first == speedLimitKbps }?.second
                                            ?: "${(speedLimitKbps / 1024).coerceAtLeast(1)} MB/s"
                                        add(
                                            AppWindowAction(
                                                label = stringResource(R.string.sm_dl_speed_limit, speedLimitLabel),
                                                children = speedLimitOptions.map { (limitValue, optionLabel) ->
                                                    AppWindowAction(
                                                        label = optionLabel,
                                                        selected = speedLimitKbps == limitValue,
                                                        onClick = {
                                                            if (speedLimitKbps != limitValue) {
                                                                actionScope.launch {
                                                                    SettingsManager.setDownloadSpeedLimitKbps(
                                                                        context,
                                                                        limitValue,
                                                                    )
                                                                }
                                                            }
                                                        },
                                                    )
                                                },
                                            )
                                        )
                                        add(
                                            AppWindowAction(
                                                label = if (downloadExportTreeUri.isNullOrBlank()) {
                                                    stringResource(R.string.sm_dl_set_export_dir)
                                                } else {
                                                    stringResource(R.string.sm_dl_change_export_dir)
                                                },
                                                onClick = {
                                                    runCatching { exportDirectoryPicker.launch(null) }
                                                        .onFailure {
                                                            AppStatusPillBus.showOrToast(context, context.getString(R.string.sm_dl_dir_picker_failed))
                                                        }
                                                },
                                            )
                                        )
                                        if (!downloadExportTreeUri.isNullOrBlank()) {
                                            add(
                                                AppWindowAction(
                                                    label = stringResource(R.string.sm_dl_clear_export_dir),
                                                    onClick = {
                                                        actionScope.launch {
                                                            SettingsManager.setDownloadExportTreeUri(context, null)
                                                            AppStatusPillBus.showOrToast(context, context.getString(R.string.sm_dl_dir_cleared_toast))
                                                        }
                                                    },
                                                )
                                            )
                                        }
                                        if (!downloadExportTreeUri.isNullOrBlank() && allTaskList.any { it.isComplete }) {
                                            add(
                                                AppWindowAction(
                                                    label = when {
                                                        exportingBatch -> stringResource(R.string.sm_dl_exporting_dir)
                                                        unexportedCompletedCount > 0 ->
                                                            stringResource(R.string.sm_dl_backfill_export_count, unexportedCompletedCount)
                                                        else -> stringResource(R.string.sm_dl_verify_export_dir)
                                                    },
                                                    enabled = !exportingBatch,
                                                    onClick = {
                                                        if (!exportingBatch) {
                                                            exportingBatch = true
                                                            actionScope.launch {
                                                                try {
                                                                    val (exported, failed) =
                                                                        DownloadManager.exportCompletedTasksToUserDirectory()
                                                                    val msg = when {
                                                                        exported > 0 && failed > 0 ->
                                                                            context.getString(R.string.sm_dl_export_mixed, exported, failed)
                                                                        exported > 0 -> context.getString(R.string.sm_dl_export_ok_dir, exported)
                                                                        failed > 0 -> context.getString(R.string.sm_dl_export_failed_items, failed)
                                                                        else -> context.getString(R.string.sm_dl_export_none_needed)
                                                                    }
                                                                    AppStatusPillBus.showOrToast(context, msg)
                                                                } finally {
                                                                    exportingBatch = false
                                                                }
                                                            }
                                                        }
                                                    },
                                                )
                                            )
                                        }
                                        if (hasAnyTasks) {
                                            add(
                                                AppWindowAction(
                                                    label = stringResource(R.string.sm_dl_group_by_bvid),
                                                    selected = groupMultiPart,
                                                    onClick = {
                                                        actionScope.launch {
                                                            SettingsManager.setDownloadListGroupMultiPart(
                                                                context,
                                                                !groupMultiPart,
                                                            )
                                                        }
                                                    },
                                                )
                                            )
                                        }
                                        if (canManage) {
                                            add(AppWindowAction(label = stringResource(R.string.sm_dl_manage), onClick = { selectionMode = true }))
                                            add(
                                                AppWindowAction(
                                                    label = if (refreshingDanmakuTaskIds.isNotEmpty()) {
                                                        stringResource(R.string.sm_dl_updating_danmaku)
                                                    } else {
                                                        stringResource(R.string.sm_dl_update_all_danmaku)
                                                    },
                                                    enabled = refreshingDanmakuTaskIds.isEmpty(),
                                                    onClick = {
                                                        refreshDanmakuForTasks(
                                                            taskList.filter { it.isComplete && it.id !in dissolvingTaskIds }
                                                        )
                                                    },
                                                )
                                            )
                                            if (taskList.any { it.isComplete && !it.isAudioOnly && it.id !in dissolvingTaskIds }) {
                                                add(
                                                    AppWindowAction(
                                                        label = if (refreshingSubtitleTaskIds.isNotEmpty()) {
                                                            stringResource(R.string.sm_dl_updating_subtitle)
                                                        } else {
                                                            stringResource(R.string.sm_dl_update_all_subtitle)
                                                        },
                                                        enabled = refreshingSubtitleTaskIds.isEmpty(),
                                                        onClick = {
                                                            refreshSubtitleForTasks(
                                                                taskList.filter {
                                                                    it.isComplete && !it.isAudioOnly && it.id !in dissolvingTaskIds
                                                                }
                                                            )
                                                        },
                                                    )
                                                )
                                            }
                                        }
                                        if (hasFailedTasks) {
                                            add(
                                                AppWindowAction(
                                                    label = stringResource(R.string.sm_dl_retry_all_failed),
                                                    onClick = {
                                                        actionScope.launch {
                                                            val count = DownloadManager.retryFailedTasks()
                                                            if (count > 0) {
                                                                AppStatusPillBus.showOrToast(
                                                                    context,
                                                                    context.getString(R.string.sm_dl_requeued_count, count)
                                                                )
                                                            }
                                                        }
                                                    },
                                                )
                                            )
                                            add(
                                                AppWindowAction(
                                                    label = stringResource(R.string.sm_dl_clear_failed_count, failedTaskCount),
                                                    onClick = { pendingClearFailedConfirm = true },
                                                )
                                            )
                                        }
                                        if (hasActive || hasResumable) {
                                            add(
                                                AppWindowAction(
                                                    label = stringResource(if (hasActive) R.string.sm_dl_pause_all else R.string.sm_dl_resume_all),
                                                    onClick = {
                                                        actionScope.launch {
                                                            if (hasActive) {
                                                                allTaskList.filter(::shouldPauseAllInclude).forEach {
                                                                    DownloadManager.pauseDownload(it.id)
                                                                }
                                                            } else {
                                                                allTaskList.filter(::shouldContinueAllInclude).forEach {
                                                                    DownloadManager.startDownload(it.id)
                                                                }
                                                            }
                                                        }
                                                    },
                                                )
                                            )
                                        }
                                    }
                                ),
                            ) {
                                AppIcon(rememberAppMoreIcon(), contentDescription = stringResource(R.string.sm_dl_more_manage))
                            }
                            VideoListLayoutToggle(
                                singleColumn = listLayout.singleColumn,
                                onClick = listLayout.toggle,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                    )
                )
                AnimatedVisibility(
                    visible = downloadsInitialized && allTaskList.isNotEmpty() && !selectionMode,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .padding(
                                horizontal = AppSpacingTokens.Medium,
                                vertical = AppSpacingTokens.ExtraSmall,
                            ),
                        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                    ) {
                        AppLiquidAwareSearchField(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = stringResource(R.string.sm_dl_search_hint),
                            modifier = Modifier.fillMaxWidth(),
                            backdrop = LocalAppTopBarIconBackdrop.current,
                            isScrollInProgressProvider = { gridState.isScrollInProgress },
                        )
                        com.android.purebilibili.core.ui.components.AppLazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(
                                count = DownloadListFilterMode.entries.size,
                                key = { DownloadListFilterMode.entries[it].name },
                                contentType = { "download_filter" },
                            ) { index ->
                                val mode = DownloadListFilterMode.entries[index]
                                com.android.purebilibili.core.ui.components.AppFilterChip(
                                    selected = filterMode == mode,
                                    onClick = { filterMode = mode },
                                    label = { AppText(localizedDownloadFilterLabel(mode)) },
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        // 遮挡铰链时整页内容落入最大安全区，软折痕允许跨越（与首页/动态/搜索一致）。
        com.android.purebilibili.core.ui.adaptive.AppHingeSafeContent(
            modifier = Modifier.fillMaxSize(),
        ) {
        if (!downloadsInitialized) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                AppCircularProgressIndicator()
            }
        } else if (allTaskList.isEmpty()) {
            // 空状态
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                com.android.purebilibili.core.ui.EmptyState(
                    message = stringResource(R.string.sm_dl_empty_title),
                    subtitle = stringResource(R.string.sm_dl_empty_subtitle),
                )
            }
        } else if (displayEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                ) {
                    com.android.purebilibili.core.ui.EmptyState(
                        message = stringResource(if (hasActiveSearch) R.string.sm_dl_empty_search else R.string.sm_dl_empty_filter),
                        subtitle = if (hasActiveSearch) {
                            stringResource(R.string.sm_dl_empty_search_hint)
                        } else {
                            stringResource(R.string.sm_dl_empty_filter_hint)
                        },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hasActiveSearch) {
                            AppTextButton(onClick = { searchQuery = "" }) {
                                AppText(stringResource(R.string.sm_dl_clear_search))
                            }
                        }
                        if (hasActiveFilter) {
                            AppTextButton(onClick = { filterMode = DownloadListFilterMode.ALL }) {
                                AppText(stringResource(R.string.sm_dl_show_all))
                            }
                        }
                    }
                }
            }
        } else {
            val columns = resolveVideoListColumns(listLayout.singleColumn, maxWidth.value)
            val alignRows = columns > 1 && !com.android.purebilibili.core.ui.LocalFullVideoCardContentVisible.current
            val playbackMotionGroup = rememberNavigationControlMotionGroup()
            val allVisibleSelected = visibleCompletedTaskIds.isNotEmpty() &&
                visibleCompletedTaskIds.all { it in selectedCompletedIds }
            val resumeTask = recentResumeTask?.takeIf { it.id in completedTaskIds }
            val downloadSortTransitionModifier =
                com.android.purebilibili.core.ui.components.rememberListSortBlurTransitionModifier(
                    sortKey = sortOrder,
                    scopeKey = filterMode,
                    direction = com.android.purebilibili.core.ui.components.resolveListSortDirection(
                        descending = sortOrder == DownloadListSortOrder.OLDEST_FIRST,
                    ),
                )
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                state = gridState,
                horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
                modifier = Modifier
                    .then(if (columns == 1) Modifier.responsiveContentWidth(com.android.purebilibili.core.util.resolveSingleColumnFeedMaxWidth()) else Modifier)
                    .fillMaxSize()
                    .then(downloadSortTransitionModifier),
                contentPadding = PaddingValues(
                    start = AppSpacingTokens.Medium,
                    end = AppSpacingTokens.Medium,
                    top = padding.calculateTopPadding() + AppSpacingTokens.Small,
                    bottom = padding.calculateBottomPadding() + AppSpacingTokens.Large +
                        if (com.android.purebilibili.core.ui.rememberNowPlayingBarOverlayVisible()) {
                            // 听视频小横条悬浮时统一上浮避让（与首页/稍后再看一致）
                            com.android.purebilibili.core.ui.NowPlayingBarOverlayAvoidancePadding
                        } else {
                            0.dp
                        }
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium)
            ) {
                if (selectionMode) {
                    item(
                        key = "batch_management",
                        contentType = "batch_management",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppTextButton(
                                enabled = !deletingBatch && visibleCompletedTaskIds.isNotEmpty(),
                                onClick = {
                                    selectedTaskIds = resolveDownloadSelectionAllToggle(
                                        visibleCompletedIds = visibleCompletedTaskIds,
                                        currentSelected = selectedCompletedIds,
                                    )
                                },
                            ) {
                                AppText(stringResource(if (allVisibleSelected) R.string.sm_dl_unselect_all else R.string.sm_dl_select_all))
                            }
                            Spacer(Modifier.weight(1f))
                            if (!downloadExportTreeUri.isNullOrBlank()) {
                                AppTextButton(
                                    enabled = !exportingBatch && !deletingBatch && selectedCompletedIds.isNotEmpty(),
                                    onClick = {
                                        if (!exportingBatch && selectedCompletedIds.isNotEmpty()) {
                                            val targetIds = selectedCompletedIds.toSet()
                                            exportingBatch = true
                                            actionScope.launch {
                                                try {
                                                    val (exported, failed) =
                                                        DownloadManager.exportCompletedTasksToUserDirectory(targetIds)
                                                    val msg = when {
                                                        exported > 0 && failed > 0 ->
                                                            context.getString(R.string.sm_dl_export_mixed, exported, failed)
                                                        exported > 0 -> context.getString(R.string.sm_dl_export_complete_dir, exported)
                                                        else -> context.getString(R.string.sm_dl_export_incomplete_check)
                                                    }
                                                    AppStatusPillBus.showOrToast(context, msg)
                                                    if (exported > 0) exitSelection()
                                                } finally {
                                                    exportingBatch = false
                                                }
                                            }
                                        }
                                    },
                                ) {
                                    AppText(if (exportingBatch) stringResource(R.string.sm_dl_exporting_short) else stringResource(R.string.sm_dl_export_count, selectedCompletedIds.size))
                                }
                            }
                            AppTextButton(
                                enabled = !deletingBatch && !exportingBatch && selectedCompletedIds.isNotEmpty(),
                                onClick = { pendingBatchDeleteIds = selectedCompletedIds.toSet() },
                            ) {
                                AppText(if (deletingBatch) stringResource(R.string.sm_dl_deleting_short) else stringResource(R.string.sm_dl_delete_count, selectedCompletedIds.size))
                            }
                        }
                    }
                } else if (hasActiveSearch || sortOrder != DownloadListSortOrder.RECENT_FIRST) {
                    item(
                        key = "download_query_summary",
                        contentType = "download_query_summary",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppText(
                                text = if (hasActiveSearch) {
                                    stringResource(R.string.sm_dl_search_summary, taskList.size, allTaskList.size, localizedDownloadSortLabel(sortOrder))
                                } else {
                                    stringResource(R.string.sm_dl_sort_desc, localizedDownloadSortLabel(sortOrder))
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.secondaryText(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (hasActiveSearch) {
                                AppTextButton(onClick = { searchQuery = "" }) {
                                    AppText(stringResource(R.string.sm_dl_clear_search))
                                }
                            } else {
                                AppTextButton(
                                    onClick = {
                                        actionScope.launch {
                                            SettingsManager.setDownloadListSortOrder(
                                                context,
                                                DownloadListSortOrder.RECENT_FIRST.storageKey,
                                            )
                                            gridState.scrollToItem(0)
                                        }
                                    }
                                ) {
                                    AppText(stringResource(R.string.sm_dl_reset_default))
                                }
                            }
                        }
                    }
                }
                if (!selectionMode && !hasActiveSearch && filterMode == DownloadListFilterMode.ALL && resumeTask != null) {
                    item(
                        key = "download_resume_banner",
                        contentType = "download_resume_banner",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        val resumeTitle = remember(resumeTask.id, resumeTask.title, resumeTask.episodeLabel, resumeTask.groupTitle) {
                            resolveOfflinePlayerDisplayTitle(resumeTask)
                        }
                        val resumeTimeText = FormatUtils.formatDuration(
                            (resumeTask.lastPlaybackPositionMs / 1000L).toInt().coerceAtLeast(1)
                        )
                        AppSurface(
                            onClick = { onOfflineVideoClick(resumeTask.id) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = AppShapes.container(ContainerLevel.Card),
                            color = AppSurfaceTokens.cardContainer(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.Small),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                            ) {
                                AppIcon(
                                    imageVector = Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    tint = AppContentColors.accent(),
                                    modifier = Modifier.size(18.dp),
                                )
                                AppText(
                                    text = stringResource(R.string.sm_dl_resume_last, resumeTitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = AppContentColors.primaryText(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                AppText(
                                    text = resumeTimeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.accent(),
                                )
                            }
                        }
                    }
                }
                val renderEntry: @Composable (Int, Modifier) -> Unit = { index, cardModifier ->
                    when (val entry = displayEntries[index]) {
                        is DownloadListEntry.Single -> {
                            val task = entry.task
                            val isDissolving = task.id in dissolvingTaskIds
                            AnimatedVideoListItem(modifier = cardModifier, enabled = true, useLookaheadBounds = false) {
                                com.android.purebilibili.core.ui.animation.MaybeDissolvableVideoCard(
                                    isDissolving = isDissolving,
                                    onDissolveComplete = {
                                        val appContext = context.applicationContext
                                        val failText = context.getString(R.string.sm_dl_delete_failed_retry)
                                        // 已确认的删除不随页面退出取消，避免动画期间返回导致任务残留。
                                        downloadDeletionPersistenceScope.launch {
                                            try {
                                                DownloadManager.removeTask(task.id)
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (error: Exception) {
                                                android.util.Log.e("DownloadList", "Failed to delete cache task ${task.id}", error)
                                                withContext(Dispatchers.Main.immediate) {
                                                    AppStatusPillBus.showOrToast(appContext, failText)
                                                }
                                            } finally {
                                                withContext(Dispatchers.Main.immediate) {
                                                    dissolvingTaskIds = dissolvingTaskIds - task.id
                                                    deletingTaskId = null
                                                }
                                            }
                                        }
                                    },
                                    cardId = task.id,
                                    preset = com.android.purebilibili.core.ui.animation.DissolveAnimationPreset.TELEGRAM_FAST,
                                    // 删除只作用于当前卡片，避免相邻内容在磨砂背景中持续抖动。
                                    publishGlobalDissolveState = false,
                                    keepInvisibleAfterDissolve = true,
                                ) {
                                    val playableOffline by produceState<Boolean?>(
                                        null, task.filePath, task.localAudioTrackPath, task.status,
                                    ) {
                                        value = withContext(Dispatchers.IO) { isDownloadTaskPlayableOffline(task) }
                                    }
                                    val playbackTarget = if (!selectionMode && !isDissolving) {
                                        playableOffline?.let { resolveDownloadTaskClickTarget(task, isNetworkAvailable, it) }
                                    } else null
                                    val navigationTarget = when (playbackTarget) {
                                        DownloadTaskClickTarget.OfflinePlayer -> BiliPaiNavKey.OfflineVideoPlayer(task.id)
                                        DownloadTaskClickTarget.OnlinePlayer -> BiliPaiNavKey.VideoDetail(task.bvid)
                                        null -> null
                                    }
                                    fun openPlayback(target: DownloadTaskClickTarget?) {
                                        when (target) {
                                            DownloadTaskClickTarget.OfflinePlayer -> onOfflineVideoClick(task.id)
                                            DownloadTaskClickTarget.OnlinePlayer -> {
                                                AppStatusPillBus.showOrToast(context, context.getString(R.string.sm_dl_offline_missing_online))
                                                onVideoClick(task.bvid)
                                            }
                                            null -> Unit
                                        }
                                    }
                                    CompositionLocalProvider(LocalNavigationControlMotionGroup provides playbackMotionGroup) {
                                        val playback = rememberSystemWindowNavigationControl(
                                            navigationTarget, AppShapes.container(ContainerLevel.Card),
                                        ) { openPlayback(playbackTarget) }
                                        DownloadTaskItem(
                                            task = task,
                                            modifier = playback.modifier.then(if (alignRows) Modifier.fillMaxHeight() else Modifier),
                                            stacked = columns > 1,
                                            onClick = {
                                                if (selectionMode) {
                                                    if (!deletingBatch && task.id in completedTaskIds) {
                                                        selectedTaskIds = if (task.id in selectedTaskIds) {
                                                            selectedTaskIds - task.id
                                                        } else selectedTaskIds + task.id
                                                    }
                                                } else {
                                                    // 文件可能在列表显示后被清理，点击时按实际可用性决定去哪。
                                                    actionScope.launch {
                                                        val currentTarget = withContext(Dispatchers.IO) {
                                                            resolveDownloadTaskClickTarget(task, isNetworkAvailable)
                                                        }
                                                        if (currentTarget == playbackTarget) playback.onClick()
                                                        else openPlayback(currentTarget)
                                                    }
                                                }
                                            },
                                            onPauseResume = { handlePauseResumeTask(task) },
                                            onOpenOriginalVideo = { onVideoClick(task.bvid) },
                                            onRefreshDanmaku = { refreshDanmakuForTasks(listOf(task)) },
                                            isRefreshingDanmaku = task.id in refreshingDanmakuTaskIds,
                                            onRefreshSubtitle = { refreshSubtitleForTasks(listOf(task)) },
                                            isRefreshingSubtitle = task.id in refreshingSubtitleTaskIds,
                                            onSupplementSingle = if (
                                                !task.isAudioOnly &&
                                                (task.bvid.isNotBlank() || task.pgcSeasonId > 0L) &&
                                                task.groupKey?.startsWith("collection:") != true
                                            ) {
                                                {
                                                    val syntheticGroupKey = resolveDownloadGroupBucketKey(task)
                                                        ?: "bvid:${task.bvid.trim()}"
                                                    supplementTargetGroup = DownloadListEntry.MultiPartGroup(
                                                        bvid = task.bvid.trim(),
                                                        groupTitle = task.groupTitle?.takeIf(String::isNotBlank) ?: task.title,
                                                        tasks = listOf(task),
                                                        groupKey = syntheticGroupKey,
                                                        isCollectionGroup = task.pgcSeasonId > 0L ||
                                                            syntheticGroupKey.startsWith("ugc:"),
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            onShowErrorDetail = if (task.isFailed) {
                                                { inspectingFailureTask = task }
                                            } else {
                                                null
                                            },
                                            onShowTaskDetail = { inspectingDetailTask = task },
                                            onPrioritize = {
                                                actionScope.launch {
                                                    if (DownloadManager.prioritizeTask(task.id)) {
                                                        AppStatusPillBus.showOrToast(context, context.getString(R.string.sm_dl_prioritized_toast))
                                                    }
                                                }
                                            },
                                            onDelete = {
                                                if (deletingTaskId == null) pendingDeleteTask = task
                                            },
                                            selectionMode = selectionMode,
                                            selected = task.id in selectedCompletedIds,
                                            selectionEnabled = !deletingBatch && task.id in completedTaskIds,
                                            offlinePlayable = playableOffline != false,
                                            speedBytesPerSecond = if (task.status == DownloadStatus.DOWNLOADING) {
                                                downloadSpeedsByTask[task.id] ?: 0L
                                            } else {
                                                0L
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        is DownloadListEntry.MultiPartGroup -> {
                            AnimatedVideoListItem(modifier = cardModifier, enabled = true, useLookaheadBounds = false) {
                                DownloadMultiPartGroupItem(
                                    group = entry,
                                    expanded = entry.groupKey in expandedGroupKeys,
                                    stacked = columns > 1,
                                    selectionMode = selectionMode,
                                    selectedTaskIds = selectedCompletedIds,
                                    completedTaskIds = completedTaskIds,
                                    refreshingDanmakuTaskIds = refreshingDanmakuTaskIds,
                                    refreshingSubtitleTaskIds = refreshingSubtitleTaskIds,
                                    downloadSpeedsByTask = downloadSpeedsByTask,
                                    onToggleExpand = {
                                        if (columns > 1) {
                                            activeSheetGroupKey = entry.groupKey
                                        } else {
                                            expandedGroupKeys = if (entry.groupKey in expandedGroupKeys) {
                                                expandedGroupKeys - entry.groupKey
                                            } else {
                                                expandedGroupKeys + entry.groupKey
                                            }
                                        }
                                    },
                                    onToggleGroupSelection = {
                                        if (!deletingBatch) {
                                            val groupCompleted = entry.tasks.map { it.id }.filter { it in completedTaskIds }.toSet()
                                            if (groupCompleted.isNotEmpty()) {
                                                selectedTaskIds = if (groupCompleted.all { it in selectedTaskIds }) {
                                                    selectedTaskIds - groupCompleted
                                                } else {
                                                    selectedTaskIds + groupCompleted
                                                }
                                            }
                                        }
                                    },
                                    onOpenOriginalVideo = { onVideoClick(entry.bvid) },
                                    onRefreshGroupDanmaku = { refreshDanmakuForTasks(entry.tasks) },
                                    onRefreshGroupSubtitle = { refreshSubtitleForTasks(entry.tasks) },
                                    onPauseGroup = {
                                        actionScope.launch {
                                            entry.tasks.filter(::shouldPauseAllInclude).forEach {
                                                DownloadManager.pauseDownload(it.id)
                                            }
                                        }
                                    },
                                    onResumeGroup = {
                                        actionScope.launch {
                                            entry.tasks.filter(::shouldContinueAllInclude).forEach {
                                                DownloadManager.startDownload(it.id)
                                            }
                                        }
                                    },
                                    onRetryFailedGroup = {
                                        actionScope.launch {
                                            DownloadManager.retryFailedTasks(
                                                entry.tasks.filter { it.isFailed }.map { it.id }
                                            )
                                        }
                                    },
                                    onSupplementGroup = { supplementTargetGroup = entry },
                                    onDeleteGroup = { pendingDeleteGroup = entry },
                                    onPartClick = { part ->
                                        when (resolveDownloadTaskClickTarget(part, isNetworkAvailable)) {
                                            DownloadTaskClickTarget.OfflinePlayer -> onOfflineVideoClick(part.id)
                                            DownloadTaskClickTarget.OnlinePlayer -> {
                                                AppStatusPillBus.showOrToast(context, context.getString(R.string.sm_dl_offline_missing_online))
                                                onVideoClick(part.bvid)
                                            }
                                            null -> Unit
                                        }
                                    },
                                    onPartOpenOriginalVideo = { part ->
                                        if (part.bvid.isNotBlank()) onVideoClick(part.bvid)
                                    },
                                    onPartPauseResume = ::handlePauseResumeTask,
                                    onPartPrioritize = { part ->
                                        actionScope.launch {
                                            if (DownloadManager.prioritizeTask(part.id)) {
                                                AppStatusPillBus.showOrToast(context, context.getString(R.string.sm_dl_prioritized_toast))
                                            }
                                        }
                                    },
                                    onPartShowErrorDetail = { part -> inspectingFailureTask = part },
                                    onPartShowTaskDetail = { part -> inspectingDetailTask = part },
                                    onPartRefreshDanmaku = { part -> refreshDanmakuForTasks(listOf(part)) },
                                    onPartRefreshSubtitle = { part -> refreshSubtitleForTasks(listOf(part)) },
                                    onPartDelete = { part ->
                                        if (deletingTaskId == null) pendingDeleteTask = part
                                    },
                                    modifier = if (alignRows) Modifier.fillMaxHeight() else Modifier,
                                )
                            }
                        }
                    }
                }
                itemsIndexed(
                    items = displayEntries,
                    key = { _, entry -> entry.key },
                    contentType = { _, entry ->
                        when (entry) {
                            is DownloadListEntry.MultiPartGroup -> "download_multipart_group"
                            is DownloadListEntry.Single -> if (entry.task.isComplete) "download_complete" else "download_active"
                        }
                    },
                ) { index, _ ->
                    renderEntry(index, videoListItemModifier())
                }

                // [新增] 显示当前存储路径
                item(
                    key = "download_storage_footer",
                    contentType = "download_storage_footer",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    val totalStorageBytes = remember(allTaskList) {
                        allTaskList.sumOf { resolveDownloadTaskSortSizeBytes(it) }
                    }
                    val audioStorageBytes = remember(allTaskList) {
                        allTaskList.filter { it.isAudioOnly }.sumOf { resolveDownloadTaskSortSizeBytes(it) }
                    }
                    val completedTotalCount = remember(allTaskList) {
                        allTaskList.count { it.isComplete }
                    }
                    val exportedCompletedCount = remember(allTaskList) {
                        allTaskList.count { it.isComplete && it.hasCompleteExport }
                    }
                    val videoStorageBytes = (totalStorageBytes - audioStorageBytes).coerceAtLeast(0L)
                    val statsSearchPrefix = stringResource(R.string.sm_dl_stats_search_prefix, taskList.size, allTaskList.size)
                    val statsTotalPrefix = stringResource(R.string.sm_dl_stats_total_prefix, allTaskList.size)
                    val statsVideoPrefix = stringResource(R.string.sm_dl_stats_video_prefix)
                    val statsAudioPrefix = stringResource(R.string.sm_dl_stats_audio_prefix)
                    val storageSummary = buildString {
                        if (hasActiveSearch) {
                            append(statsSearchPrefix)
                        } else {
                            append(statsTotalPrefix)
                        }
                        append(formatDownloadStorageBytes(totalStorageBytes))
                        if (videoStorageBytes > 0L && audioStorageBytes > 0L) {
                            append(statsVideoPrefix)
                            append(formatDownloadStorageBytes(videoStorageBytes))
                            append(statsAudioPrefix)
                            append(formatDownloadStorageBytes(audioStorageBytes))
                            append("）")
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = AppSpacingTokens.Medium),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AppText(
                            text = storageSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText()
                        )
                        if (!downloadExportTreeUri.isNullOrBlank() && completedTotalCount > 0) {
                            Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                            AppText(
                                text = stringResource(R.string.sm_dl_export_sync_count, exportedCompletedCount, completedTotalCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                        Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                        AppText(
                            text = stringResource(R.string.sm_dl_storage_location),
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText()
                        )
                        Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                        AppText(
                            text = currentDir,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
        }
        }
    }

    if (pendingBatchDeleteIds.isNotEmpty()) {
        AppAlertDialog(
            onDismissRequest = { pendingBatchDeleteIds = emptySet() },
            title = { AppText(stringResource(R.string.sm_dl_batch_delete_title)) },
            text = {
                AppText(stringResource(R.string.sm_dl_batch_delete_msg, pendingBatchDeleteIds.size))
            },
            confirmButton = {
                AppDialogAction(enabled = !deletingBatch, onClick = {
                    if (deletingBatch || pendingBatchDeleteIds.isEmpty()) return@AppDialogAction
                    val idsToDelete = pendingBatchDeleteIds.toSet()
                    pendingBatchDeleteIds = emptySet()
                    deletingBatch = true
                    actionScope.launch {
                        // 批量删除直接处理全部选中项，不依赖可见卡片的消散回调。
                        withContext(NonCancellable) {
                            var failedCount = 0
                            try {
                                delay(deleteDialogExitDelayMs)
                                idsToDelete.forEach { id ->
                                    if (DownloadManager.tasks.value[id]?.isComplete == true) {
                                        try {
                                            DownloadManager.removeTask(id)
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (error: Exception) {
                                            android.util.Log.e("DownloadList", "Failed to delete cache task $id", error)
                                            failedCount++
                                        }
                                    }
                                }
                                if (failedCount == 0) exitSelection()
                                AppStatusPillBus.showOrToast(
                                    context,
                                    if (failedCount == 0) context.getString(R.string.sm_dl_batch_deleted_ok) else context.getString(R.string.sm_dl_batch_delete_partial_fail, failedCount)
                                )
                            } finally {
                                deletingBatch = false
                            }
                        }
                    }
                }, tone = AppDialogActionTone.DESTRUCTIVE) {
                    AppText(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingBatchDeleteIds = emptySet() }) { AppText(stringResource(R.string.common_cancel)) }
            },
        )
    }

    activeSheetGroupKey?.let { targetKey ->
        val sheetGroup = displayEntries.filterIsInstance<DownloadListEntry.MultiPartGroup>()
            .firstOrNull { it.groupKey == targetKey }
        if (sheetGroup == null) {
            activeSheetGroupKey = null
        } else {
            DownloadMultiPartGroupSheet(
                group = sheetGroup,
                refreshingDanmakuTaskIds = refreshingDanmakuTaskIds,
                refreshingSubtitleTaskIds = refreshingSubtitleTaskIds,
                downloadSpeedsByTask = downloadSpeedsByTask,
                onDismiss = { activeSheetGroupKey = null },
                onOpenOriginalVideo = { onVideoClick(sheetGroup.bvid) },
                onRefreshGroupDanmaku = { refreshDanmakuForTasks(sheetGroup.tasks) },
                onRefreshGroupSubtitle = { refreshSubtitleForTasks(sheetGroup.tasks) },
                onPauseGroup = {
                    actionScope.launch {
                        sheetGroup.tasks.filter(::shouldPauseAllInclude).forEach {
                            DownloadManager.pauseDownload(it.id)
                        }
                    }
                },
                onResumeGroup = {
                    actionScope.launch {
                        sheetGroup.tasks.filter(::shouldContinueAllInclude).forEach {
                            DownloadManager.startDownload(it.id)
                        }
                    }
                },
                onRetryFailedGroup = {
                    actionScope.launch {
                        DownloadManager.retryFailedTasks(
                            sheetGroup.tasks.filter { it.isFailed }.map { it.id }
                        )
                    }
                },
                onSupplementGroup = { supplementTargetGroup = sheetGroup },
                onPartClick = { part ->
                    when (resolveDownloadTaskClickTarget(part, isNetworkAvailable)) {
                        DownloadTaskClickTarget.OfflinePlayer -> onOfflineVideoClick(part.id)
                        DownloadTaskClickTarget.OnlinePlayer -> {
                            AppStatusPillBus.showOrToast(context, context.getString(R.string.sm_dl_offline_missing_online))
                            onVideoClick(part.bvid)
                        }
                        null -> Unit
                    }
                },
                onPartOpenOriginalVideo = { part ->
                    if (part.bvid.isNotBlank()) onVideoClick(part.bvid)
                },
                onPartPauseResume = ::handlePauseResumeTask,
                onPartPrioritize = { part ->
                    actionScope.launch {
                        if (DownloadManager.prioritizeTask(part.id)) {
                            AppStatusPillBus.showOrToast(context, context.getString(R.string.sm_dl_prioritized_toast))
                        }
                    }
                },
                onPartShowErrorDetail = { part -> inspectingFailureTask = part },
                onPartShowTaskDetail = { part -> inspectingDetailTask = part },
                onPartRefreshDanmaku = { part -> refreshDanmakuForTasks(listOf(part)) },
                onPartRefreshSubtitle = { part -> refreshSubtitleForTasks(listOf(part)) },
                onPartDelete = { part ->
                    if (deletingTaskId == null) pendingDeleteTask = part
                },
            )
        }
    }

    pendingDeleteGroup?.let { groupToDelete ->
        val groupNoun = if (groupToDelete.isCollectionGroup) stringResource(R.string.sm_dl_noun_collection_item, groupToDelete.groupTypeBadge) else stringResource(R.string.sm_dl_noun_part_cache)
        AppAlertDialog(
            onDismissRequest = { pendingDeleteGroup = null },
            title = { AppText(stringResource(R.string.sm_dl_delete_group_title, groupNoun)) },
            text = {
                AppText(
                    text = stringResource(R.string.sm_dl_delete_group_msg, groupToDelete.groupTitle, groupToDelete.tasks.size, groupNoun),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        val ids = groupToDelete.tasks.map { it.id }
                        pendingDeleteGroup = null
                        actionScope.launch {
                            withContext(NonCancellable) {
                                delay(deleteDialogExitDelayMs)
                                var failed = 0
                                ids.forEach { id ->
                                    try {
                                        DownloadManager.removeTask(id)
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (error: Exception) {
                                        android.util.Log.e("DownloadList", "Failed to delete group part $id", error)
                                        failed++
                                    }
                                }
                                AppStatusPillBus.showOrToast(
                                    context,
                                    if (failed == 0) context.getString(R.string.sm_dl_group_deleted_ok) else context.getString(R.string.sm_dl_group_delete_fail, failed)
                                )
                            }
                        }
                    },
                    modifier = Modifier.appElasticPress(),
                 tone = AppDialogActionTone.DESTRUCTIVE) {
                    AppText(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                    AppDialogAction(onClick = { pendingDeleteGroup = null }, modifier = Modifier.appElasticPress()) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    DownloadGroupSupplementModalHost(
        targetGroup = supplementTargetGroup,
        onDismissRequest = { supplementTargetGroup = null },
        onAllCached = { message ->
            AppStatusPillBus.showOrToast(context, message)
        },
        onCompleted = { completed ->
            if (completed.failures.isNotEmpty()) {
                supplementReport = completed
            } else {
                AppStatusPillBus.showOrToast(
                    context,
                    summarizeBatchDownloadQueueResult(completed.result),
                )
            }
        },
    )

    supplementReport?.let { completed ->
        BatchDownloadReportDialog(
            report = completed,
            onDismiss = { supplementReport = null },
        )
    }

    if (pendingClearFailedConfirm) {
        val failedCount = allTaskList.count { it.isFailed }
        AppAlertDialog(
            onDismissRequest = { pendingClearFailedConfirm = false },
            title = { AppText(stringResource(R.string.sm_dl_clear_failed_title)) },
            text = {
                AppText(stringResource(R.string.sm_dl_clear_failed_msg, failedCount))
            },
            confirmButton = {
                AppDialogAction(onClick = {
                    pendingClearFailedConfirm = false
                    actionScope.launch {
                        val removed = DownloadManager.removeFailedTasks()
                        if (removed > 0) {
                            AppStatusPillBus.showOrToast(context, context.getString(R.string.sm_dl_cleared_failed_toast, removed))
                        }
                    }
                }, tone = AppDialogActionTone.DESTRUCTIVE) {
                    AppText(stringResource(R.string.sm_dl_clear_btn))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingClearFailedConfirm = false }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    inspectingDetailTask?.let { detailTask ->
        AppAlertDialog(
            onDismissRequest = { inspectingDetailTask = null },
            title = { AppText(stringResource(R.string.sm_dl_detail_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppText(
                        text = detailTask.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    detailTask.groupTitle?.takeIf(String::isNotBlank)?.let { groupName ->
                        AppText(
                            text = stringResource(R.string.sm_dl_detail_collection, groupName),
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                    AppText(
                        text = stringResource(R.string.sm_dl_detail_quality_size, detailTask.qualityDesc, formatDownloadStorageBytes(resolveDownloadTaskSortSizeBytes(detailTask))),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                    AppText(
                        text = when {
                            !detailTask.hasCompleteExport -> stringResource(R.string.sm_dl_detail_export_none)
                            detailTask.exportedAsSplitArchive -> stringResource(R.string.sm_dl_detail_export_zip, detailTask.exportedSubtitleUris.size)
                            else -> stringResource(R.string.sm_dl_detail_export_synced, detailTask.exportedSubtitleUris.size)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                    DownloadAssetKind.entries.forEach { kind ->
                        val asset = detailTask.assetState(kind)
                        val kindLabel = when (kind) {
                            DownloadAssetKind.VIDEO -> stringResource(R.string.sm_dl_kind_video)
                            DownloadAssetKind.AUDIO -> stringResource(R.string.sm_dl_kind_audio)
                            DownloadAssetKind.COVER -> stringResource(R.string.sm_dl_kind_cover)
                            DownloadAssetKind.DANMAKU -> stringResource(R.string.sm_dl_asset_danmaku)
                            DownloadAssetKind.SUBTITLE -> stringResource(R.string.sm_dl_asset_subtitle)
                        }
                        val statusLabel = when (asset?.status) {
                            DownloadAssetStatus.COMPLETED -> stringResource(R.string.sm_dl_status_completed) + asset.totalBytes.takeIf { it > 0L }?.let { " (${formatDownloadStorageBytes(it)})" }.orEmpty()
                            DownloadAssetStatus.FAILED -> stringResource(R.string.sm_dl_status_failed) + asset.errorMessage?.takeIf(String::isNotBlank)?.let { "：$it" }.orEmpty()
                            DownloadAssetStatus.DOWNLOADING -> stringResource(R.string.sm_dl_status_downloading)
                            DownloadAssetStatus.SKIPPED -> stringResource(R.string.sm_dl_status_skipped)
                            else -> stringResource(R.string.sm_dl_status_not_started)
                        }
                        AppText(
                            text = "$kindLabel：$statusLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (asset?.status == DownloadAssetStatus.FAILED) {
                                AppContentColors.error()
                            } else {
                                AppContentColors.secondaryText()
                            },
                        )
                    }
                }
            },
            dismissButton = if (!downloadExportTreeUri.isNullOrBlank() &&
                detailTask.isComplete &&
                !detailTask.hasCompleteExport
            ) {
                {
                    AppTextButton(
                        enabled = !exportingBatch,
                        onClick = {
                            if (!exportingBatch) {
                                inspectingDetailTask = null
                                exportingBatch = true
                                actionScope.launch {
                                    try {
                                        val (exported, _) = DownloadManager.exportCompletedTasksToUserDirectory(listOf(detailTask.id))
                                        AppStatusPillBus.showOrToast(
                                            context,
                                            context.getString(if (exported > 0) R.string.sm_dl_backfill_single_ok else R.string.sm_dl_backfill_single_fail)
                                        )
                                    } finally {
                                        exportingBatch = false
                                    }
                                }
                            }
                        },
                    ) {
                        AppText(stringResource(R.string.sm_dl_backfill_btn))
                    }
                }
            } else {
                null
            },
            confirmButton = {
                AppDialogAction(onClick = { inspectingDetailTask = null }) {
                    AppText(stringResource(R.string.common_close))
                }
            },
        )
    }

    inspectingFailureTask?.let { failedTask ->
        AppAlertDialog(
            onDismissRequest = { inspectingFailureTask = null },
            title = { AppText(stringResource(R.string.sm_dl_fail_detail_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppText(
                        text = failedTask.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    AppText(
                        text = failedTask.errorMessage?.takeIf(String::isNotBlank) ?: stringResource(R.string.sm_dl_fail_unknown_msg),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error(),
                    )
                }
            },
            confirmButton = {
                AppDialogAction(onClick = {
                    inspectingFailureTask = null
                    actionScope.launch {
                        DownloadManager.startDownload(failedTask.id)
                    }
                }) {
                    AppText(stringResource(R.string.sm_dl_retry_now))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { inspectingFailureTask = null }) {
                    AppText(stringResource(R.string.common_close))
                }
            },
        )
    }

    // 删除确认：避免误触直接清掉已下载的文件
    pendingDeleteTask?.let { taskToDelete ->
        AppAlertDialog(
            onDismissRequest = { pendingDeleteTask = null },
            title = { AppText(stringResource(R.string.sm_dl_delete_single_title)) },
            text = {
                AppText(
                    text = stringResource(R.string.sm_dl_delete_single_msg, taskToDelete.title),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        if (deletingTaskId != null) return@AppDialogAction
                        val isSingleCardEntry = displayEntries.any {
                            it is DownloadListEntry.Single && it.task.id == taskToDelete.id
                        }
                        deletingTaskId = taskToDelete.id
                        pendingDeleteTask = null
                        actionScope.launch {
                            // 玻璃弹窗退场完成后再改变背景；原生弹窗关闭后直接开始。
                            delay(deleteDialogExitDelayMs)
                            if (isSingleCardEntry) {
                                dissolvingTaskIds = dissolvingTaskIds + taskToDelete.id
                            } else {
                                try {
                                    DownloadManager.removeTask(taskToDelete.id)
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (error: Exception) {
                                    android.util.Log.e("DownloadList", "Failed to delete cache task ${taskToDelete.id}", error)
                                    AppStatusPillBus.showOrToast(context, context.getString(R.string.sm_dl_delete_failed_retry))
                                } finally {
                                    deletingTaskId = null
                                }
                            }
                        }
                    }, modifier = Modifier.appElasticPress()
                , tone = AppDialogActionTone.DESTRUCTIVE) {
                    AppText(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingDeleteTask = null }, modifier = Modifier.appElasticPress()) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}


/** 下载占用容量摘要（B / KB / MB / GB 自适应） */
internal fun formatDownloadStorageBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(java.util.Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(java.util.Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(java.util.Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}


@Composable
private fun DownloadCacheNoticeText(
    notice: String,
    isRefreshing: Boolean,
    onRetry: (() -> Unit)?,
    style: androidx.compose.ui.text.TextStyle,
) {
    AppText(
        text = notice,
        modifier = if (onRetry != null) Modifier.appActionClickable(onClick = onRetry) else Modifier,
        style = style,
        color = when {
            isRefreshing -> AppContentColors.accent()
            onRetry != null -> AppContentColors.error()
            else -> AppContentColors.secondaryText()
        },
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun DownloadTaskItem(
    task: DownloadTask,
    onClick: () -> Unit,
    onPauseResume: () -> Unit,
    onDelete: () -> Unit,
    onOpenOriginalVideo: () -> Unit = {},
    onRefreshDanmaku: () -> Unit = {},
    isRefreshingDanmaku: Boolean = false,
    onRefreshSubtitle: () -> Unit = {},
    isRefreshingSubtitle: Boolean = false,
    onSupplementSingle: (() -> Unit)? = null,
    onShowErrorDetail: (() -> Unit)? = null,
    onShowTaskDetail: (() -> Unit)? = null,
    onPrioritize: () -> Unit = {},
    stacked: Boolean = false,
    offlinePlayable: Boolean,
    speedBytesPerSecond: Long = 0L,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    selectionEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val feedbackClick = appActionWithFeedback(onClick)
    val cardShape = AppShapes.container(ContainerLevel.Card)
    val cardSurface = if (stacked || !task.isComplete || selected) {
        AppSurfaceTokens.cardContainer()
    } else {
        Color.Transparent
    }
    val typography = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardSurface)
            .then(
                if (selectionMode) Modifier.toggleable(
                    value = selected,
                    enabled = selectionEnabled,
                    role = Role.Checkbox,
                    onValueChange = { feedbackClick() },
                ) else Modifier.appActionClickable(onClick = onClick)
            )
            .padding(
                horizontal = if (task.isComplete && !stacked) 0.dp else AppSpacingTokens.Medium,
                vertical = if (task.isComplete && !stacked) AppSpacingTokens.ExtraSmall else AppSpacingTokens.Medium,
            ),
        verticalArrangement = Arrangement.spacedBy(
            if (task.isComplete) AppSpacingTokens.ExtraSmall else AppSpacingTokens.Small
        ),
    ) {
        HorizontalVideoCardFrame(
            stacked = stacked,
            plainHorizontal = true,
            horizontalCoverMaxWidthDp = com.android.purebilibili.feature.home.components.cards.WIDE_LIST_COVER_MAX_WIDTH_DP,
            coverContent = {
                val coverContext = LocalContext.current
                val coverSource = remember(coverContext, task.localCoverPath, task.cover) {
                    val localCoverFile = task.localCoverPath?.let { java.io.File(it) }
                    if (localCoverFile?.exists() == true) {
                        coil3.request.ImageRequest.Builder(coverContext)
                            .data(localCoverFile)
                            .size(480, 300)
                            .crossfade(false)
                            .build()
                    } else {
                        val coverUrl = task.cover.let { url ->
                            if (url.startsWith("http://")) url.replace("http://", "https://")
                            else url
                        }
                        coil3.request.ImageRequest.Builder(coverContext)
                            .data(coverUrl)
                            .size(480, 300)
                            .httpHeaders(NetworkHeaders.Builder().set("Referer", "https://www.bilibili.com").build())
                            .crossfade(false)
                            .build()
                    }
                }
                PageAwareAsyncImage(
                    model = coverSource,
                    contentDescription = task.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            },
            coverOverlayContent = {
                if (!task.isComplete) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        when (task.status) {
                            DownloadStatus.QUEUED -> {
                                AppText(
                                    stringResource(if (task.isWaitingForRetry) R.string.sm_dl_waiting_retry else R.string.sm_dl_queued),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            DownloadStatus.DOWNLOADING, DownloadStatus.MERGING -> {
                                AppCircularProgressIndicator(
                                    progress = { resolveDownloadTaskProgress(task) },
                                    modifier = Modifier.size(32.dp),
                                    color = Color.White,
                                    strokeWidth = 3.dp
                                )
                            }
                            DownloadStatus.PAUSED -> {
                                AppText(stringResource(R.string.sm_dl_paused), color = Color.White, style = MaterialTheme.typography.labelMedium)
                            }
                            DownloadStatus.FAILED -> {
                                AppText(stringResource(R.string.sm_dl_status_failed), color = AppContentColors.error(), style = MaterialTheme.typography.labelMedium)
                            }
                            else -> {}
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(AppSpacingTokens.ExtraSmall)
                        .background(
                            Color.Black.copy(alpha = 0.7f),
                            AppShapes.container(ContainerLevel.Tag)
                        )
                        .padding(horizontal = AppSpacingTokens.ExtraSmall, vertical = AppSpacingTokens.Micro)
                ) {
                    AppText(text = task.qualityDesc, color = Color.White, style = typography.statistic)
                }
            },
            infoContent = {
                AppText(
                    text = task.title,
                    style = typography.title,
                    maxLines = com.android.purebilibili.core.ui.videoCardTitleMaxLines(),
                    overflow = com.android.purebilibili.core.ui.videoCardTitleOverflow(),
                    color = AppContentColors.primaryText()
                )
            },
            supportingContent = {
                resolveDownloadTaskSecondaryText(task)?.let { secondaryText ->
                    AppText(
                        text = secondaryText,
                        style = typography.author,
                        color = AppContentColors.accent(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AppText(
                    text = task.ownerName,
                    style = typography.author,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
        )

        if (task.isComplete) {
            val cachedAudioLabel = stringResource(R.string.sm_dl_cached_audio)
            val cachedLabel = stringResource(R.string.sm_dl_cached)
            val cacheSummary = buildString {
                append(if (task.isAudioOnly) cachedAudioLabel else cachedLabel)
                if (task.fileSize > 0L) {
                    append(" · ")
                    append(formatDownloadStorageBytes(task.fileSize))
                }
            }
            val danmakuAssetFailed = task.assetState(DownloadAssetKind.DANMAKU)?.status == DownloadAssetStatus.FAILED
            val subtitleAssetFailed = task.assetState(DownloadAssetKind.SUBTITLE)?.status == DownloadAssetStatus.FAILED
            val cacheNotice = when {
                isRefreshingDanmaku -> stringResource(R.string.sm_dl_updating_danmaku)
                isRefreshingSubtitle -> stringResource(R.string.sm_dl_updating_subtitle)
                !offlinePlayable && task.hasCompleteExport -> stringResource(R.string.sm_dl_missing_exported_hint)
                !offlinePlayable -> stringResource(R.string.sm_dl_missing_local_hint)
                danmakuAssetFailed -> stringResource(R.string.sm_dl_dm_failed_retry)
                subtitleAssetFailed -> stringResource(R.string.sm_dl_sub_failed_retry)
                else -> null
            }
            val cacheNoticeRetryAction: (() -> Unit)? = when {
                danmakuAssetFailed && !isRefreshingDanmaku -> onRefreshDanmaku
                subtitleAssetFailed && !isRefreshingSubtitle -> onRefreshSubtitle
                else -> null
            }
            val taskActionMenu: @Composable () -> Unit = {
                AppWindowActionMenu(
                    anchorModifier = Modifier.size(if (stacked) 34.dp else 36.dp),
                    groups = listOf(
                        buildList {
                            add(
                                AppWindowAction(
                                    label = stringResource(if (isRefreshingDanmaku) R.string.sm_dl_updating_danmaku else R.string.sm_dl_update_danmaku),
                                    icon = Icons.Outlined.Refresh,
                                    enabled = !isRefreshingDanmaku,
                                    onClick = onRefreshDanmaku,
                                )
                            )
                            if (!task.isAudioOnly) {
                                add(
                                    AppWindowAction(
                                        label = stringResource(if (isRefreshingSubtitle) R.string.sm_dl_updating_subtitle else R.string.sm_dl_update_subtitle),
                                        icon = Icons.Outlined.Subtitles,
                                        enabled = !isRefreshingSubtitle,
                                        onClick = onRefreshSubtitle,
                                    )
                                )
                            }
                            if (onSupplementSingle != null) {
                                add(
                                    AppWindowAction(
                                        label = stringResource(R.string.sm_dl_complete_group),
                                        icon = Icons.Outlined.Download,
                                        onClick = onSupplementSingle,
                                    )
                                )
                            }
                            if (onShowTaskDetail != null) {
                                add(
                                    AppWindowAction(
                                        label = stringResource(R.string.sm_dl_cache_details),
                                        icon = Icons.Outlined.Info,
                                        onClick = onShowTaskDetail,
                                    )
                                )
                            }
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.sm_dl_delete_single_title),
                                    icon = Icons.Outlined.Delete,
                                    iconTint = AppContentColors.error(),
                                    onClick = onDelete,
                                )
                            )
                        },
                    ),
                ) {
                    AppIcon(rememberAppMoreIcon(), contentDescription = stringResource(R.string.sm_dl_cache_actions))
                }
            }
            if (stacked) {
                // 多列窄卡将缓存摘要与操作区拆成两行，避免文字被挤成竖排。
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppText(
                        text = cacheSummary,
                        style = typography.statistic,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (cacheNotice != null) {
                        DownloadCacheNoticeText(
                            notice = cacheNotice,
                            isRefreshing = isRefreshingDanmaku || isRefreshingSubtitle,
                            onRetry = cacheNoticeRetryAction,
                            style = typography.statistic,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selectionMode) {
                            AppCheckbox(
                                checked = selected,
                                onCheckedChange = null,
                                enabled = selectionEnabled,
                                modifier = Modifier.size(36.dp),
                            )
                        } else {
                            if (task.bvid.isNotBlank()) {
                                OriginalVideoPageButton(onClick = onOpenOriginalVideo, compact = true)
                            }
                            taskActionMenu()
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
                        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
                    ) {
                        AppText(
                            text = cacheSummary,
                            style = typography.statistic,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (cacheNotice != null) {
                            DownloadCacheNoticeText(
                                notice = cacheNotice,
                                isRefreshing = isRefreshingDanmaku || isRefreshingSubtitle,
                                onRetry = cacheNoticeRetryAction,
                                style = typography.statistic,
                            )
                        }
                    }
                    if (selectionMode) {
                        AppCheckbox(
                            checked = selected,
                            onCheckedChange = null,
                            enabled = selectionEnabled,
                            modifier = Modifier.size(48.dp),
                        )
                    } else {
                        if (task.bvid.isNotBlank()) {
                            OriginalVideoPageButton(onClick = onOpenOriginalVideo)
                        }
                        taskActionMenu()
                    }
                }
            }
            return@Column
        }

        val assetSummary = resolveDownloadAssetSummary(task)
        val assetTexts = listOfNotNull(
            assetSummary.videoText,
            assetSummary.audioText,
            assetSummary.danmakuText,
            assetSummary.subtitleText,
        )
        val hasAssetSummary = assetTexts.isNotEmpty()
        val statusText = when (task.status) {
            DownloadStatus.QUEUED -> stringResource(if (task.isWaitingForRetry) R.string.sm_dl_waiting_auto_retry else R.string.sm_dl_queued_dots)
            DownloadStatus.PENDING -> stringResource(R.string.sm_dl_waiting_dots)
            DownloadStatus.DOWNLOADING -> {
                val downloadingPctText = stringResource(R.string.sm_dl_downloading_pct, resolveDownloadTaskProgressPercent(task))
                buildString {
                append(downloadingPctText)
                if (speedBytesPerSecond > 0L) {
                    append(" · ")
                    append(formatDownloadStorageBytes(speedBytesPerSecond))
                    append("/s")
                }
            }
            }
            DownloadStatus.MERGING -> stringResource(R.string.sm_dl_merging_dots)
            DownloadStatus.COMPLETED -> null
            DownloadStatus.PAUSED -> stringResource(R.string.sm_dl_paused)
            DownloadStatus.FAILED -> task.errorMessage ?: stringResource(R.string.sm_dl_download_failed)
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (statusText != null) {
                AppText(
                    text = statusText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (task.isFailed && onShowErrorDetail != null) {
                                Modifier.appActionClickable(onClick = onShowErrorDetail)
                            } else {
                                Modifier
                            }
                        ),
                    style = typography.statistic,
                    color = if (task.isFailed) AppContentColors.error() else AppContentColors.accent(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (hasAssetSummary) {
                AppText(
                    text = assetTexts.joinToString(" · "),
                    modifier = Modifier.fillMaxWidth(),
                    style = typography.statistic,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!selectionMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (stacked) 4.dp else 8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (task.bvid.isNotBlank()) {
                    OriginalVideoPageButton(onClick = onOpenOriginalVideo, compact = stacked)
                }
                val canPause = task.isDownloading || task.isWaitingForRetry
                if (task.status == DownloadStatus.QUEUED || task.canResume) {
                    AppIconButton(onClick = onPrioritize, modifier = Modifier.size(if (stacked) 36.dp else 44.dp)) {
                        AppIcon(
                            imageVector = Icons.Outlined.VerticalAlignTop,
                            contentDescription = stringResource(R.string.sm_dl_prioritize_desc),
                            tint = AppContentColors.accent()
                        )
                    }
                }
                if (canPause || task.canResume) {
                    AppIconButton(onClick = onPauseResume, modifier = Modifier.size(if (stacked) 36.dp else 44.dp)) {
                        AppIcon(
                            imageVector = if (canPause) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = stringResource(if (canPause) R.string.sm_dl_pause_btn else R.string.sm_dl_resume_btn),
                            tint = AppContentColors.accent()
                        )
                    }
                }
                AppIconButton(onClick = onDelete, modifier = Modifier.size(if (stacked) 36.dp else 44.dp)) {
                    AppIcon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.common_delete),
                        tint = AppContentColors.error()
                    )
                }
            }
        }
    }
}


@Composable
private fun localizedDownloadSortLabel(order: DownloadListSortOrder): String = when (order) {
    DownloadListSortOrder.RECENT_FIRST -> stringResource(R.string.sm_dl_sort_recent)
    DownloadListSortOrder.OLDEST_FIRST -> stringResource(R.string.sm_dl_sort_oldest)
    DownloadListSortOrder.SIZE_DESC -> stringResource(R.string.sm_dl_sort_size_desc)
    DownloadListSortOrder.DURATION_DESC -> stringResource(R.string.sm_dl_sort_duration_desc)
    DownloadListSortOrder.TITLE_ASC -> stringResource(R.string.sm_dl_sort_title_asc)
    DownloadListSortOrder.STATUS_FIRST -> stringResource(R.string.sm_dl_sort_status_first)
}

@Composable
private fun localizedDownloadFilterLabel(mode: DownloadListFilterMode): String = when (mode) {
    DownloadListFilterMode.ALL -> stringResource(R.string.sm_dl_filter_all)
    DownloadListFilterMode.IN_PROGRESS -> stringResource(R.string.sm_dl_filter_in_progress)
    DownloadListFilterMode.COMPLETED -> stringResource(R.string.sm_dl_filter_completed)
    DownloadListFilterMode.GROUPS -> stringResource(R.string.sm_dl_filter_groups)
    DownloadListFilterMode.AUDIO_ONLY -> stringResource(R.string.sm_dl_filter_audio_only)
}
