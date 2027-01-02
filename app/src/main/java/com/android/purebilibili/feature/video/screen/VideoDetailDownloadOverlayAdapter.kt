// 文件路径: feature/video/screen/VideoDetailScreen.kt
package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.feature.download.downloadAudioBackupUrls
import com.android.purebilibili.core.ui.AppContentColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.rememberAppCollectionIcon
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.core.ui.rememberAppMusicIcon
import com.android.purebilibili.core.ui.rememberAppPhotoIcon
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackViewModel
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoDetailDownloadOverlayAdapter(
    viewModel: VideoPlaybackViewModel,
    uiState: VideoPlaybackUiState,
) {
    //  [新增] 下载选项菜单 & 画质选择
    val showDownloadDialog by viewModel.showDownloadDialog.collectAsStateWithLifecycle()
    val successForDownload = uiState as? VideoPlaybackUiState.Success

    // 本地状态控制画质选择弹窗
    var showQualitySelection by remember { mutableStateOf(false) }
    var showBatchDownloadDialog by remember(successForDownload?.info?.bvid, successForDownload?.info?.cid) {
        mutableStateOf(false)
    }

    if (showDownloadDialog && successForDownload != null) {
        val batchDownloadCandidates = remember(successForDownload.info) {
            com.android.purebilibili.feature.download.resolveBatchDownloadCandidates(
                successForDownload.info
            )
        }
        AppModalBottomSheet(
            onDismissRequest = { viewModel.closeDownloadDialog() },
        ) {
            val context = LocalContext.current // 获取 Context
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp)
            ) {
                AppText(
                    text = stringResource(R.string.w10v_download_options),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )

                // 1. 缓存视频
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            // 始终打开画质选择：同一 cid 已有非失败任务时由
                            // addTask 按「bvid_cid_画质」id 判重——不同画质允许重下
                            showQualitySelection = true
                            viewModel.closeDownloadDialog()
                        }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(
                        imageVector = rememberAppDownloadIcon(),
                        contentDescription = null,
                        tint = AppContentColors.accent()
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        AppText(
                            text = stringResource(R.string.w10v_cache_video),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AppContentColors.primaryText()
                        )
                        AppText(
                            text = stringResource(R.string.w10v_cache_video_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText()
                        )
                    }
                }

                if (batchDownloadCandidates.size > 1 ||
                    successForDownload.info.ugc_season?.sections.orEmpty()
                        .any { section -> section.episodes.any { it.bvid.isNotBlank() } }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showBatchDownloadDialog = true
                                viewModel.closeDownloadDialog()
                            }
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(
                            imageVector = rememberAppCollectionIcon(),
                            contentDescription = null,
                            tint = AppContentColors.accent()
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            AppText(
                                text = stringResource(R.string.w10v_batch_cache),
                                style = MaterialTheme.typography.bodyLarge,
                                color = AppContentColors.primaryText()
                            )
                            val batchSubtitle = when {
                                successForDownload.info.ugc_season != null -> {
                                    val seasonCount = successForDownload.info.ugc_season?.sections.orEmpty()
                                        .sumOf { it.episodes.size }
                                        .coerceAtLeast(batchDownloadCandidates.size)
                                    stringResource(R.string.w10v_batch_collection_desc_fmt, seasonCount)
                                }
                                else -> stringResource(R.string.w10v_batch_parts_desc_fmt, batchDownloadCandidates.size)
                            }
                            AppText(
                                text = batchSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                    }
                }

                // 2. 下载音频
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val candidate = com.android.purebilibili.feature.download.resolveBatchDownloadCandidate(
                                info = successForDownload.info,
                                targetBvid = successForDownload.info.bvid,
                                targetCid = successForDownload.info.cid,
                            )
                            val task = com.android.purebilibili.feature.download.DownloadTask(
                                aid = successForDownload.info.aid,
                                bvid = successForDownload.info.bvid,
                                cid = successForDownload.info.cid,
                                title = successForDownload.info.title,
                                episodeLabel = candidate?.label?.takeIf {
                                    it.isNotBlank() && it != successForDownload.info.title
                                },
                                groupKey = candidate?.groupKey?.takeIf { it.isNotBlank() }?.let { "$it:audio" },
                                groupTitle = candidate?.groupTitle?.takeIf { it.isNotBlank() },
                                episodeSortIndex = candidate?.episodeSortIndex ?: 0,
                                episodeCount = candidate?.episodeCount ?: 1,
                                cover = successForDownload.info.pic,
                                ownerName = successForDownload.info.owner.name,
                                ownerFace = successForDownload.info.owner.face,
                                duration = candidate?.durationSeconds ?: 0,
                                quality = 0,
                                qualityDesc = context.getString(R.string.w10v_audio),
                                videoUrl = "",
                                audioUrl = successForDownload.audioUrl.orEmpty(),
                                audioBackupUrls = successForDownload.cachedDashAudios
                                    .downloadAudioBackupUrls(successForDownload.audioUrl.orEmpty()),
                                isAudioOnly = true,
                                isVerticalVideo = successForDownload.info.dimension?.isVertical == true,
                                options = com.android.purebilibili.feature.download.DownloadOptions(
                                    includeDanmaku = false,
                                    includeSubtitle = false,
                                )
                            )
                            if (task.audioUrl.isNotEmpty()) {
                                viewModel.enqueueAudioDownload(task)
                            } else {
                                viewModel.toast(context.getString(R.string.w10v_audio_url_missing))
                            }
                            viewModel.closeDownloadDialog()
                        }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(
                        imageVector = rememberAppMusicIcon(),
                        contentDescription = null,
                        tint = AppContentColors.accent()
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        AppText(
                            text = stringResource(R.string.w10v_download_audio),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AppContentColors.primaryText()
                        )
                        AppText(
                            text = stringResource(R.string.w10v_download_audio_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText()
                        )
                    }
                }

                // 3. 保存封面
                val scope = rememberCoroutineScope()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val coverUrl = successForDownload.info.pic
                            val title = successForDownload.info.title
                            if (coverUrl.isNotEmpty()) {
                                scope.launch {
                                    val success = com.android.purebilibili.feature.download.DownloadManager.saveImageToGallery(
                                        context,
                                        coverUrl,
                                        title
                                    )
                                    // Toast 已经在 saveImageToGallery 内部或者需要外部调用?
                                    // VideoPlayerOverlay 是自己调用的。
                                    // context 是必要的。
                                    if (success) viewModel.notifyCoverSaved(title, coverUrl)
                                    else viewModel.toast(context.getString(R.string.w10v_save_failed))
                                }
                            } else {
                                viewModel.toast(context.getString(R.string.w10v_cover_url_missing))
                            }
                            viewModel.closeDownloadDialog()
                        }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(
                        imageVector = rememberAppPhotoIcon(),
                        contentDescription = null,
                        tint = AppContentColors.accent()
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        AppText(
                            text = stringResource(R.string.w10v_save_cover),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AppContentColors.primaryText()
                        )
                        AppText(
                            text = stringResource(R.string.w10v_save_cover_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText()
                        )
                    }
                }
            }
        }
    }

    // 缓存视频 - 画质选择弹窗 (当 showQualitySelection 为 true 时显示)
    if (showQualitySelection && successForDownload != null) {
        val sortedQualityOptions = remember(successForDownload.qualityIds, successForDownload.qualityLabels) {
            successForDownload.qualityIds
                .zip(successForDownload.qualityLabels)
                .sortedByDescending { it.first }
        }
        val highestQuality = sortedQualityOptions.firstOrNull()?.first ?: successForDownload.currentQuality

        com.android.purebilibili.feature.download.DownloadQualityDialog(
            title = successForDownload.info.title,
            qualityOptions = sortedQualityOptions,
            currentQuality = highestQuality,
            vipQualityIds = successForDownload.vipQualityIds,
            onQualitySelected = { quality, options ->
                viewModel.downloadWithQuality(quality, options)
                showQualitySelection = false
            },
            onDismiss = { showQualitySelection = false }
        )
    }

    if (showBatchDownloadDialog && successForDownload != null) {
        val downloadTasks by com.android.purebilibili.feature.download.DownloadManager.tasks.collectAsStateWithLifecycle()
        val batchInfo = remember(
            successForDownload.info.bvid,
            successForDownload.info.cid,
            successForDownload.info.ugc_season,
            successForDownload.info.pages,
        ) { successForDownload.info }
        val needsRemoteExpansion = remember(batchInfo) {
            com.android.purebilibili.feature.download.hasMissingBatchDownloadPages(batchInfo)
        }
        var loadedCandidates by remember(batchInfo) {
            mutableStateOf(com.android.purebilibili.feature.download.BatchDownloadCandidateLoadResult(
                candidates = com.android.purebilibili.feature.download.resolveBatchDownloadCandidates(batchInfo),
            ))
        }
        var isLoadingCandidates by remember(batchInfo) { mutableStateOf(needsRemoteExpansion) }
        var retryGeneration by remember(batchInfo) { mutableIntStateOf(0) }
        LaunchedEffect(batchInfo, retryGeneration) {
            if (!needsRemoteExpansion && retryGeneration == 0) {
                isLoadingCandidates = false
                return@LaunchedEffect
            }
            isLoadingCandidates = true
            loadedCandidates = com.android.purebilibili.feature.download.loadBatchDownloadCandidates(
                info = batchInfo,
                knownDetails = loadedCandidates.detailsByBvid,
                loadDetail = { targetBvid ->
                    com.android.purebilibili.data.repository.VideoRepository.getVideoInfoOnly(targetBvid)
                },
            )
            isLoadingCandidates = false
        }
        val batchDownloadCandidates = loadedCandidates.candidates
        val downloadedCandidateIds = remember(downloadTasks) {
            downloadTasks.values
                .filter { !it.isFailed && !it.isAudioOnly }
                .map { "${it.bvid}#${it.cid}" }
                .toSet()
        }
        val audioDownloadedIds = remember(downloadTasks) {
            downloadTasks.values
                .filter { !it.isFailed && it.isAudioOnly }
                .map { "${it.bvid}#${it.cid}" }
                .toSet()
        }
        val sortedQualityOptions = remember(successForDownload.qualityIds, successForDownload.qualityLabels) {
            successForDownload.qualityIds
                .zip(successForDownload.qualityLabels)
                .sortedByDescending { it.first }
        }
        val highestQuality = sortedQualityOptions.firstOrNull()?.first ?: successForDownload.currentQuality

        com.android.purebilibili.feature.download.BatchDownloadDialog(
            title = successForDownload.info.title,
            candidates = batchDownloadCandidates,
            isLoadingCandidates = isLoadingCandidates,
            failedExpansionCount = loadedCandidates.failedBvids.size,
            vipQualityIds = successForDownload.vipQualityIds,
            onRetryExpansion = {
                isLoadingCandidates = true
                retryGeneration += 1
            },
            qualityOptions = sortedQualityOptions,
            currentQuality = highestQuality,
            downloadedIds = downloadedCandidateIds,
            audioDownloadedIds = audioDownloadedIds,
            groupPartsByVideo = true,
            onConfirm = { quality, options, selectedCandidates ->
                viewModel.downloadBatchWithQuality(
                    qualityId = quality,
                    options = options,
                    candidates = selectedCandidates
                )
                showBatchDownloadDialog = false
            },
            onDismiss = { showBatchDownloadDialog = false }
        )
    }
}
