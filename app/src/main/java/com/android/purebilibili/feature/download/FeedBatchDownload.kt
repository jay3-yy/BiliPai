package com.android.purebilibili.feature.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.util.MediaUtils
import com.android.purebilibili.core.util.VideoTrackCapabilities
import com.android.purebilibili.data.model.response.BangumiDetail
import com.android.purebilibili.data.model.response.BangumiEpisode
import com.android.purebilibili.data.model.response.PlayUrlData
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.model.response.getBestVideo
import com.android.purebilibili.data.repository.BangumiRepository
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.feature.bangumi.bangumiAllEpisodes
import com.android.purebilibili.feature.bangumi.resolveBangumiQualityOptions
import com.android.purebilibili.feature.bangumi.resolveBangumiPlaybackEpisodes
import com.android.purebilibili.feature.video.playback.audio.collectAudioStreamCandidates
import com.android.purebilibili.feature.video.playback.audio.resolveAudioStreamSelection
import com.android.purebilibili.feature.video.playback.audio.resolveRequestedAudioQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppDialogAction

internal data class FeedDownloadVideo(val bvid: String, val title: String)

internal data class FeedDownloadFailure(val title: String, val reason: String)

internal fun VideoItem.supportsBatchVideoDownload(): Boolean =
    bvid.startsWith("BV", ignoreCase = true) &&
        contentType != "bangumi" && contentType != "picture" && episodeId <= 0L

internal data class FeedBatchDownloadInput(
    val candidates: List<BatchDownloadCandidate>,
    val qualities: List<Pair<Int, String>>,
    val preferredQuality: Int,
    val failures: List<FeedDownloadFailure>,
    val collectionInfo: ViewInfo? = null,
)

internal data class FeedBatchDownloadReport(
    val result: BatchDownloadQueueResult,
    val failures: List<FeedDownloadFailure>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeedBatchDownloadModalHost(
    request: List<FeedDownloadVideo>?,
    onDismissRequest: () -> Unit,
    onCompleted: (FeedBatchDownloadReport) -> Unit,
    dialogTitle: String? = null,
    groupKeyOverride: String? = null,
    groupTitleOverride: String? = null,
) {
    var enqueueJob by remember { mutableStateOf<Job?>(null) }
    var enqueueCompletedCount by remember { mutableIntStateOf(0) }
    var enqueueTotalCount by remember { mutableIntStateOf(0) }
    val submitting = enqueueJob != null
    if (!submitting && request == null) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    var input by remember(request, groupKeyOverride, groupTitleOverride) {
        mutableStateOf<FeedBatchDownloadInput?>(null)
    }
    var retry by remember(request, groupKeyOverride, groupTitleOverride) { mutableIntStateOf(0) }
    var expandedCollectionResult by remember(request, groupKeyOverride, groupTitleOverride) {
        mutableStateOf<BatchDownloadCandidateLoadResult?>(null)
    }
    var isExpandingCollection by remember(request, groupKeyOverride, groupTitleOverride) {
        mutableStateOf(false)
    }
    LaunchedEffect(request, groupKeyOverride, groupTitleOverride, retry) {
        if (request == null) return@LaunchedEffect
        input = loadFeedBatchDownloadInput(
            videos = request,
            groupKeyOverride = groupKeyOverride,
            groupTitleOverride = groupTitleOverride,
        )
    }

    fun cancelEnqueue() {
        val activeJob = enqueueJob ?: return
        enqueueJob = null
        activeJob.cancel()
        AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_dl_enqueue_cancelled))
        onDismissRequest()
    }

    // 同一底部弹层内完成「加载 → 选集 → 入队进度」切换，避免多次销毁重建弹层的闪跳。
    AppModalBottomSheet(
        onDismissRequest = {
            if (submitting) cancelEnqueue() else onDismissRequest()
        },
        useWindowPredictiveBack = true,
    ) {
        if (submitting) {
            BatchDownloadQueueingSheetContent(
                completed = enqueueCompletedCount,
                total = enqueueTotalCount,
                onCancel = ::cancelEnqueue,
            )
        } else if (request != null) {
            val loaded = input
            if (loaded == null || loaded.qualities.isEmpty()) {
                BatchDownloadLoadingOrErrorSheetContent(
                    isLoading = loaded == null,
                    message = stringResource(
                        if (loaded == null) R.string.w13_dl_loading_parts_quality else R.string.w13_dl_no_download_quality
                    ),
                    failures = loaded?.failures.orEmpty(),
                    onRetry = {
                        input = null
                        retry++
                    },
                    onDismiss = onDismissRequest,
                )
            } else {
                val tasks by DownloadManager.tasks.collectAsStateWithLifecycle()
                val existingIds = remember(tasks) {
                    tasks.values.filter { !it.isFailed && !it.isAudioOnly }.map { "${it.bvid}#${it.cid}" }.toSet()
                }
                val audioDownloadedIds = remember(tasks) {
                    tasks.values.filter { !it.isFailed && it.isAudioOnly }.map { "${it.bvid}#${it.cid}" }.toSet()
                }
                val audioQualityLabel = stringResource(R.string.w12_audio)
                val selectableQualities = remember(loaded.qualities, audioQualityLabel) {
                    appendBatchAudioDownloadOption(loaded.qualities, audioQualityLabel)
                }
                val preferences = rememberDownloadPreferenceState(selectableQualities, loaded.preferredQuality)
                if (preferences == null) {
                    BatchDownloadLoadingOrErrorSheetContent(
                        isLoading = true,
                        message = stringResource(R.string.w13_dl_loading_parts_quality),
                        onRetry = {},
                        onDismiss = onDismissRequest,
                    )
                } else {
                    val collectionInfo = loaded.collectionInfo
                    val collectionSeason = collectionInfo?.ugc_season
                    val collectionEpisodeCount = collectionSeason?.sections.orEmpty().sumOf { it.episodes.size }
                    fun expandCollection() {
                        val targetInfo = collectionInfo ?: return
                        if (isExpandingCollection) return
                        scope.launch {
                            isExpandingCollection = true
                            try {
                                val knownDetails = expandedCollectionResult?.detailsByBvid.orEmpty() +
                                    (targetInfo.bvid to targetInfo)
                                expandedCollectionResult = loadBatchDownloadCandidates(
                                    info = targetInfo,
                                    knownDetails = knownDetails,
                                    loadDetail = VideoRepository::getVideoInfoOnly,
                                )
                            } finally {
                                isExpandingCollection = false
                            }
                        }
                    }
                    val resolvedTitle = expandedCollectionResult?.let {
                        collectionSeason?.title?.takeIf(String::isNotBlank)
                    } ?: dialogTitle?.takeIf(String::isNotBlank)
                        ?: request.singleOrNull()?.title
                        ?: stringResource(R.string.w13_dl_selected_videos_fmt, request.size)
                    val dialogCandidates = expandedCollectionResult?.candidates ?: loaded.candidates
                    BatchDownloadSheetContent(
                        title = resolvedTitle,
                        candidates = dialogCandidates,
                        selectableQualities = selectableQualities,
                        preferences = preferences,
                        downloadedIds = existingIds,
                        audioDownloadedIds = audioDownloadedIds,
                        isLoadingCandidates = isExpandingCollection,
                        failedExpansionCount = expandedCollectionResult?.failedBvids?.size ?: 0,
                        onRetryExpansion = ::expandCollection,
                        groupPartsByVideo = true,
                        collectionExpandLabel = if (
                            collectionInfo != null &&
                            expandedCollectionResult == null &&
                            !isExpandingCollection
                        ) {
                            val seasonName = collectionSeason?.title?.takeIf(String::isNotBlank)
                            if (seasonName != null) {
                                stringResource(R.string.w13_dl_expand_season_named_fmt, seasonName, collectionEpisodeCount)
                            } else {
                                stringResource(R.string.w13_dl_expand_season_fmt, collectionEpisodeCount)
                            }
                        } else {
                            null
                        },
                        onExpandCollection = if (
                            collectionInfo != null &&
                            expandedCollectionResult == null &&
                            !isExpandingCollection
                        ) {
                            ::expandCollection
                        } else {
                            null
                        },
                        candidateLoadNotice = loaded.failures.takeIf { it.isNotEmpty() }
                            ?.let { stringResource(R.string.w13_dl_failed_parts_partial_fmt, it.size) },
                        onDismiss = onDismissRequest,
                        onConfirm = { qualityId, options, candidates ->
                            if (enqueueJob == null) {
                                val selectedCount = candidates.count { it.selected }
                                enqueueCompletedCount = 0
                                enqueueTotalCount = selectedCount
                                val quality = resolveConfirmedBatchDownloadQuality(loaded.qualities, qualityId)
                                val job = scope.launch {
                                    try {
                                        val queued = enqueueFeedBatchDownload(
                                            quality = quality,
                                            options = options,
                                            candidates = candidates,
                                            onProgress = { completed, total ->
                                                enqueueCompletedCount = completed
                                                enqueueTotalCount = total
                                            },
                                        )
                                        val failures = loaded.failures + queued.failures
                                        val result = queued.result.copy(failedCount = failures.size)
                                        onDismissRequest()
                                        onCompleted(FeedBatchDownloadReport(result, failures))
                                    } finally {
                                        enqueueJob = null
                                    }
                                }
                                enqueueJob = job
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BatchDownloadLoadingOrErrorSheetContent(
    isLoading: Boolean,
    message: String,
    failures: List<FeedDownloadFailure> = emptyList(),
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isLoading) {
                AppCircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
            }
            AppText(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isLoading) AppContentColors.primaryText() else AppContentColors.error(),
                modifier = Modifier.weight(1f),
            )
        }
        if (!isLoading && failures.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                failures.forEach {
                    AppText(
                        text = "${it.title}：${it.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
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
            if (!isLoading) {
                AppButton(
                    onClick = onRetry,
                    modifier = Modifier.weight(1f),
                ) {
                    AppText(stringResource(R.string.w13_retry))
                }
            }
        }
    }
}

@Composable
private fun BatchDownloadQueueingSheetContent(
    completed: Int,
    total: Int,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppCircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
            AppText(
                text = if (total > 0) {
                    stringResource(R.string.w13_dl_enqueueing_progress_fmt, completed, total)
                } else {
                    stringResource(R.string.w13_dl_enqueueing)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = AppContentColors.primaryText(),
                modifier = Modifier.weight(1f),
            )
        }
        AppOutlinedButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth(),
        ) {
            AppText(stringResource(R.string.w13_cancel))
        }
    }
}

@Composable
internal fun BatchDownloadReportDialog(
    report: FeedBatchDownloadReport,
    onDismiss: () -> Unit,
    confirmLabel: String = stringResource(R.string.w13_ok),
    onConfirm: (() -> Unit)? = null,
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(summarizeBatchDownloadQueueResult(report.result)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 240.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                report.failures.forEach { AppText("${it.title}：${it.reason}") }
            }
        },
        dismissButton = if (onConfirm != null) {
            {
                AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w13_close)) }
            }
        } else {
            null
        },
        confirmButton = {
            AppDialogAction(onClick = onConfirm ?: onDismiss) {
                AppText(confirmLabel)
            }
        },
    )
}

internal data class PgcSupplementContext(
    val detail: BangumiDetail,
    val episodes: List<BangumiEpisode>,
    val isCourse: Boolean,
)

internal data class GroupSupplementInput(
    val title: String,
    val candidates: List<BatchDownloadCandidate>,
    val qualities: List<Pair<Int, String>>,
    val preferredQuality: Int,
    val failedExpansionCount: Int = 0,
    val allAlreadyCached: Boolean = false,
    val pgcContext: PgcSupplementContext? = null,
)

internal suspend fun resolveBangumiEpisodeDownloadTask(
    detail: BangumiDetail,
    episode: BangumiEpisode,
    episodeSortIndex: Int,
    episodeCount: Int,
    requestedQuality: Int,
    isCourse: Boolean,
    options: DownloadOptions,
    fallbackAcceptQuality: List<Int> = emptyList(),
    fallbackAcceptDescription: List<String> = emptyList(),
    requireExactQuality: Boolean = false,
): DownloadTask? {
    val owner = detail.upInfo
    val normalizedBvid = episode.bvid.ifBlank { "ep${episode.id}" }
    val fallbackLabel = if (isCourse) {
        localizedString(R.string.w13_dl_lec_fmt, localizedString(R.string.w13_dl_lec_fmt, "第${episodeSortIndex.coerceAtLeast(1)}讲", episodeSortIndex.coerceAtLeast(1)), episodeSortIndex.coerceAtLeast(1))
    } else {
        localizedString(R.string.w13_dl_ep_fmt, localizedString(R.string.w13_dl_ep_fmt, "第${episodeSortIndex.coerceAtLeast(1)}集", episodeSortIndex.coerceAtLeast(1)), episodeSortIndex.coerceAtLeast(1))
    }
    val episodeLabel = listOf(episode.title, episode.longTitle)
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .ifBlank { fallbackLabel }
    val groupPrefix = if (isCourse) "course" else "bangumi"
    if (isBatchAudioDownloadQuality(requestedQuality)) {
        val playResult = BangumiRepository.getBangumiPlayUrl(
            epId = episode.id,
            qn = 80,
            cid = episode.cid,
            bvid = episode.bvid,
            seasonId = detail.seasonId,
            aid = episode.aid,
            isCourse = isCourse,
        )
        playResult.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        val dash = playResult.getOrNull()?.dash ?: return null
        val dolbySupported = NetworkModule.appContext?.let { MediaUtils.isDolbyAtmosAudioSupported() } ?: true
        val (audioUrl, audioBackups) = dash.downloadAudioForBatch(dolbySupported) ?: return null
        return DownloadTask(
            aid = episode.aid,
            bvid = normalizedBvid,
            cid = episode.cid,
            title = detail.title.ifBlank { episode.title },
            episodeLabel = episodeLabel,
            groupKey = "bangumi-audio:${detail.seasonId}",
            groupTitle = detail.title,
            episodeSortIndex = episodeSortIndex,
            episodeCount = episodeCount,
            cover = episode.cover.ifBlank { detail.cover },
            ownerName = owner?.uname.orEmpty(),
            ownerFace = owner?.avatar.orEmpty(),
            duration = (episode.duration / 1000L).coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            quality = BATCH_DOWNLOAD_AUDIO_QUALITY_ID,
            qualityDesc = localizedString(R.string.w12_audio, "音频"),
            videoUrl = "",
            audioUrl = audioUrl,
            audioBackupUrls = audioBackups,
            isAudioOnly = true,
            pgcEpisodeId = episode.id,
            pgcSeasonId = detail.seasonId,
            isCourse = isCourse,
            options = options,
        )
    }
    var targetQn = requestedQuality.takeIf { it > 0 } ?: 80
    var playResult = BangumiRepository.getBangumiPlayUrl(
        epId = episode.id,
        qn = targetQn,
        cid = episode.cid,
        bvid = episode.bvid,
        seasonId = detail.seasonId,
        aid = episode.aid,
        isCourse = isCourse,
    )
    if (!requireExactQuality && playResult.getOrNull()?.isDrm == true && targetQn > 80) {
        targetQn = 80
        playResult = BangumiRepository.getBangumiPlayUrl(
            epId = episode.id,
            qn = targetQn,
            cid = episode.cid,
            bvid = episode.bvid,
            seasonId = detail.seasonId,
            aid = episode.aid,
            isCourse = isCourse,
        )
    }
    playResult.exceptionOrNull()?.let { if (it is CancellationException) throw it }
    val playData = playResult.getOrNull() ?: return null
    if (requireExactQuality && (playData.isDrm || playData.isPreview)) return null
    val dash = playData.dash ?: return null
    val context = NetworkModule.appContext ?: return null
    val supportsDolbyVision = MediaUtils.isDolbyVisionSupported(context)
    val eligibleVideos = dash.video.filter { track ->
        (!requireExactQuality || track.id == targetQn) && (track.id != 126 || supportsDolbyVision)
    }
    val availableVideo = dash.copy(video = withContext(Dispatchers.Default) {
        VideoTrackCapabilities.filterForPlayback(context, eligibleVideos)
    })
    val supportsHevc = MediaUtils.isHevcSupportedForPlayback(context)
    val preferCodec = if (!isCourse && supportsHevc) "hev1" else "avc1"
    val videoTrack = availableVideo.getBestVideo(
        targetQn,
        preferCodec = preferCodec,
        isHevcSupported = supportsHevc,
        isAv1Supported = MediaUtils.isAv1SupportedForPlayback(context),
        isDolbyVisionSupported = supportsDolbyVision,
    ) ?: return null
    val videoUrl = videoTrack.getValidUrl().takeIf { it.isNotBlank() }
        ?: videoTrack.backupUrl?.firstOrNull { it.isNotBlank() }
        ?: return null
    val requestedAudioQuality = withContext(Dispatchers.IO) {
        resolveRequestedAudioQuality(
            defaultAudioQuality = PlayerSettingsStore.getCachedDefaultAudioQuality(context),
            rememberedAudioQuality = PlayerSettingsStore.getCachedLastSelectedAudioQuality(context),
        )
    }
    val supportsDolbyAudio = MediaUtils.isDolbyAtmosAudioSupported()
    val audioTrack = resolveAudioStreamSelection(
        dash = dash,
        requestedAudioQuality = requestedAudioQuality,
        isDolbyAudioSupported = supportsDolbyAudio,
        isDolbyAudioSoftwareDecoded = MediaUtils.isDolbySoftwareAudioDecoderRequired(),
    ).selected?.track ?: collectAudioStreamCandidates(dash, isDolbyAudioSupported = supportsDolbyAudio)
        .firstOrNull()?.track ?: return null
    val audioUrl = audioTrack.getValidUrl()
    val resolvedQuality = videoTrack.id
    val qualityIndex = playData.acceptQuality.orEmpty().indexOf(resolvedQuality)
    val qualityDesc = playData.acceptDescription.orEmpty().getOrNull(qualityIndex)
        ?: fallbackAcceptDescription.getOrNull(fallbackAcceptQuality.indexOf(resolvedQuality))
        ?: "${resolvedQuality}P"
    return DownloadTask(
        aid = episode.aid,
        bvid = normalizedBvid,
        cid = episode.cid,
        title = detail.title.ifBlank { episode.title },
        episodeLabel = episodeLabel,
        groupKey = "$groupPrefix:${detail.seasonId}",
        groupTitle = detail.title,
        episodeSortIndex = episodeSortIndex,
        episodeCount = episodeCount,
        cover = episode.cover.ifBlank { detail.cover },
        ownerName = owner?.uname.orEmpty(),
        ownerFace = owner?.avatar.orEmpty(),
        duration = (episode.duration / 1000L).coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        quality = resolvedQuality,
        qualityDesc = qualityDesc,
        videoUrl = videoUrl,
        audioUrl = audioUrl,
        videoBackupUrls = dash.video.downloadVideoBackupUrls(videoUrl),
        audioBackupUrls = audioTrack.downloadBackupUrls(audioUrl),
        pgcEpisodeId = episode.id,
        pgcSeasonId = detail.seasonId,
        isCourse = isCourse,
        options = options,
    )
}

private suspend fun enqueueBangumiBatchDownload(
    pgcContext: PgcSupplementContext,
    quality: Pair<Int, String>,
    options: DownloadOptions,
    candidates: List<BatchDownloadCandidate>,
    onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
): FeedBatchDownloadReport = coroutineScope {
    val (qualityId, qualityLabel) = quality
    val selected = candidates.filter { it.selected }.distinctBy { it.id }
    val audioOnly = isBatchAudioDownloadQuality(qualityId)
    val limiter = Semaphore(3)
    val completedCount = AtomicInteger(0)

    val resolved = selected.map { candidate ->
        async {
            limiter.withPermit {
                try {
                    val ep = pgcContext.episodes.firstOrNull { item ->
                        item.cid == candidate.cid &&
                            (item.bvid.ifBlank { "ep${item.id}" } == candidate.bvid)
                    }
                    if (ep == null) {
                        return@withPermit Triple<DownloadTask?, Boolean, FeedDownloadFailure?>(
                            null,
                            false,
                            FeedDownloadFailure(candidate.label, localizedString(R.string.w13_dl_unmatched_episode, "未匹配到剧集信息")),
                        )
                    }
                    val existing = DownloadManager.findActiveDownload(candidate.bvid, candidate.cid, audioOnly)
                    if (existing != null) {
                        return@withPermit Triple(null, true, null)
                    }
                    val task = resolveBangumiEpisodeDownloadTask(
                        detail = pgcContext.detail,
                        episode = ep,
                        episodeSortIndex = candidate.episodeSortIndex,
                        episodeCount = candidate.episodeCount,
                        requestedQuality = qualityId,
                        isCourse = pgcContext.isCourse,
                        options = options,
                        requireExactQuality = true,
                    )
                    if (task == null) {
                        Triple(
                            null,
                            false,
                            FeedDownloadFailure(
                                candidate.label,
                                localizedString(R.string.w13_dl_no_av_stream_fmt, "未取得 $qualityLabel 的完整音视频流", qualityLabel),
                            ),
                        )
                    } else {
                        val normalized = if (task.isAudioOnly) {
                            task.copy(groupTitle = candidate.groupTitle.ifBlank { task.groupTitle.orEmpty() })
                        } else {
                            task.copy(groupKey = candidate.groupKey, groupTitle = candidate.groupTitle)
                        }
                        Triple(normalized, false, null)
                    }
                } finally {
                    onProgress(completedCount.incrementAndGet(), selected.size)
                }
            }
        }
    }.awaitAll()

    val tasksToEnqueue = resolved.mapNotNull { it.first }
    var skippedExisting = resolved.count { it.second }
    val failures = resolved.mapNotNull { it.third }
    val (added, duplicates) = DownloadManager.addTasks(tasksToEnqueue)
    skippedExisting += duplicates
    FeedBatchDownloadReport(
        result = BatchDownloadQueueResult(added, skippedExisting, failures.size),
        failures = failures,
    )
}

private fun BatchDownloadCandidate.forSupplementGroup(group: DownloadListEntry.MultiPartGroup): BatchDownloadCandidate =
    copy(groupKey = group.groupKey, groupTitle = group.groupTitle.ifBlank { groupTitle })

internal suspend fun loadGroupSupplementInput(
    group: DownloadListEntry.MultiPartGroup,
    existingDownloadedIds: Set<String>,
): Result<GroupSupplementInput> {
    val account = withContext(Dispatchers.IO) {
        TokenManager.awaitRestore()
        TokenManager.accountIdentity.value
    }
    val pgcSeasonId = group.primaryTask.pgcSeasonId
    if (pgcSeasonId > 0L) {
        return try {
            val isCourse = group.primaryTask.isCourse || group.groupKey.startsWith("course:")
            val detail = if (isCourse) {
                BangumiRepository.getPugvSeasonDetail(seasonId = pgcSeasonId).getOrThrow()
            } else {
                BangumiRepository.getSeasonDetail(seasonId = pgcSeasonId).getOrThrow()
            }
            val episodes = bangumiAllEpisodes(detail)
                .ifEmpty { resolveBangumiPlaybackEpisodes(detail, group.primaryTask.pgcEpisodeId) }
            val rawCandidates = buildBangumiBatchDownloadCandidates(
                detail = detail,
                episodes = episodes,
                isCourse = isCourse,
                selectedEpisodeId = 0L,
            )
            DownloadManager.regroupCompletedSupplementCandidates(group, rawCandidates, account)
            val candidates = selectOnlyUndownloadedBatchCandidates(
                candidates = rawCandidates.map { it.forSupplementGroup(group) },
                downloadedIds = existingDownloadedIds,
            )
            val undownloaded = candidates.filter { it.selected }
            if (rawCandidates.isNotEmpty() && undownloaded.isEmpty()) {
                return Result.success(
                    GroupSupplementInput(
                        title = group.groupTitle,
                        candidates = emptyList(),
                        qualities = emptyList(),
                        preferredQuality = 0,
                        allAlreadyCached = true,
                    )
                )
            }
            val probeCandidate = undownloaded.firstOrNull() ?: rawCandidates.firstOrNull()
                ?: return Result.failure(IllegalStateException(localizedString(R.string.w13_dl_no_downloadable_eps, localizedString(R.string.w13_dl_no_downloadable_eps, "未获取到可下载的分集"))))
            val probeEp = episodes.firstOrNull { ep ->
                ep.cid == probeCandidate.cid &&
                    (ep.bvid.ifBlank { "ep${ep.id}" } == probeCandidate.bvid)
            } ?: return Result.failure(IllegalStateException(localizedString(R.string.w13_dl_probe_ep_missing, localizedString(R.string.w13_dl_probe_ep_missing, "未能定位试探剧集"))))
            val probeStream = BangumiRepository.getBangumiPlayUrl(
                epId = probeEp.id,
                qn = group.primaryTask.quality.takeIf { it > 0 } ?: 80,
                cid = probeEp.cid,
                bvid = probeEp.bvid,
                seasonId = detail.seasonId,
                aid = probeEp.aid,
                isCourse = isCourse,
            ).getOrThrow()
            val qualityOptions = resolveBangumiQualityOptions(probeStream)
            val qualities = qualityOptions.ids.zip(qualityOptions.labels)
            if (qualities.isEmpty()) {
                return Result.failure(IllegalStateException(localizedString(R.string.w13_dl_no_available_quality, localizedString(R.string.w13_dl_no_available_quality, "未获取到可用下载画质"))))
            }
            val preferredQuality = qualities.firstOrNull { it.first == group.primaryTask.quality }?.first
                ?: qualities.first().first
            Result.success(
                GroupSupplementInput(
                    title = group.groupTitle.ifBlank { detail.title },
                    candidates = candidates,
                    qualities = qualities,
                    preferredQuality = preferredQuality,
                    pgcContext = PgcSupplementContext(
                        detail = detail,
                        episodes = episodes,
                        isCourse = isCourse,
                    ),
                )
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    if (group.bvid.isBlank()) {
        return Result.failure(IllegalStateException(localizedString(R.string.w13_dl_missing_bvid, localizedString(R.string.w13_dl_missing_bvid, "缺少视频 BV 号，无法补全分集"))))
    }
    return try {
        val detail = VideoRepository.getVideoInfoOnly(group.bvid).getOrThrow()
        val hasSeason = detail.ugc_season?.sections.orEmpty().sumOf { it.episodes.size } > 1
        val isSeasonGroup = when {
            group.groupKey.startsWith("ugc:") || group.groupKey.startsWith("season:") ->
                detail.ugc_season != null
            group.groupKey.startsWith("bvid:") -> detail.pages.size <= 1 && hasSeason
            else -> detail.pages.size <= 1 && hasSeason
        }
        val loadResult = if (isSeasonGroup) {
            loadBatchDownloadCandidates(
                info = detail,
                loadDetail = VideoRepository::getVideoInfoOnly,
            )
        } else {
            val parts = resolveBatchDownloadCandidates(detail.copy(ugc_season = null))
            BatchDownloadCandidateLoadResult(candidates = parts)
        }
        if (loadResult.failedBvids.isEmpty()) {
            DownloadManager.regroupCompletedSupplementCandidates(group, loadResult.candidates, account)
        }
        val candidates = selectOnlyUndownloadedBatchCandidates(
            candidates = loadResult.candidates.map { it.forSupplementGroup(group) },
            downloadedIds = existingDownloadedIds,
        )
        val undownloaded = candidates.filter { it.selected }
        if (loadResult.candidates.isNotEmpty() && undownloaded.isEmpty() && loadResult.failedBvids.isEmpty()) {
            return Result.success(
                GroupSupplementInput(
                    title = group.groupTitle,
                    candidates = emptyList(),
                    qualities = emptyList(),
                    preferredQuality = 0,
                    allAlreadyCached = true,
                )
            )
        }
        val probeCandidate = undownloaded.firstOrNull() ?: loadResult.candidates.firstOrNull()
            ?: return Result.failure(IllegalStateException(localizedString(R.string.w13_dl_no_downloadable_eps, localizedString(R.string.w13_dl_no_downloadable_eps, "未获取到可下载的分集"))))
        val stream = VideoRepository.getPlayUrlDataForDownload(probeCandidate.bvid, probeCandidate.cid)
        val qualities = stream?.downloadQualities().orEmpty().sortedByDescending { it.first }
        if (qualities.isEmpty()) {
            return Result.failure(IllegalStateException(localizedString(R.string.w13_dl_no_available_quality, localizedString(R.string.w13_dl_no_available_quality, "未获取到可用下载画质"))))
        }
        val preferredQuality = qualities.firstOrNull { it.first == group.primaryTask.quality }?.first
            ?: qualities.first().first
        Result.success(
            GroupSupplementInput(
                title = group.groupTitle.ifBlank { detail.title },
                candidates = candidates,
                qualities = qualities,
                preferredQuality = preferredQuality,
                failedExpansionCount = loadResult.failedBvids.size,
            )
        )
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadGroupSupplementModalHost(
    targetGroup: DownloadListEntry.MultiPartGroup?,
    onDismissRequest: () -> Unit,
    onCompleted: (FeedBatchDownloadReport) -> Unit,
    onAllCached: (String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var enqueueJob by remember { mutableStateOf<Job?>(null) }
    var enqueueCompletedCount by remember { mutableIntStateOf(0) }
    var enqueueTotalCount by remember { mutableIntStateOf(0) }
    val submitting = enqueueJob != null
    if (!submitting && targetGroup == null) return

    val tasks by DownloadManager.tasks.collectAsStateWithLifecycle()
    val existingIds = remember(tasks) {
        tasks.values.filter { !it.isFailed && !it.isAudioOnly }.map { "${it.bvid}#${it.cid}" }.toSet()
    }
    val audioDownloadedIds = remember(tasks) {
        tasks.values.filter { !it.isFailed && it.isAudioOnly }.map { "${it.bvid}#${it.cid}" }.toSet()
    }
    var loadResult by remember(targetGroup?.groupKey) {
        mutableStateOf<Result<GroupSupplementInput>?>(null)
    }
    var retry by remember(targetGroup?.groupKey) { mutableIntStateOf(0) }
    LaunchedEffect(targetGroup?.groupKey, retry) {
        val group = targetGroup ?: return@LaunchedEffect
        val result = loadGroupSupplementInput(group, existingIds)
        val value = result.getOrNull()
        if (value != null && value.allAlreadyCached) {
            onAllCached(context.getString(R.string.w13_dl_all_cached_fmt, group.groupTitle))
            onDismissRequest()
        } else {
            loadResult = result
        }
    }

    fun cancelEnqueue() {
        val activeJob = enqueueJob ?: return
        enqueueJob = null
        activeJob.cancel()
        AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_dl_enqueue_cancelled))
        onDismissRequest()
    }

    AppModalBottomSheet(
        onDismissRequest = {
            if (submitting) cancelEnqueue() else onDismissRequest()
        },
        useWindowPredictiveBack = true,
    ) {
        if (submitting) {
            BatchDownloadQueueingSheetContent(
                completed = enqueueCompletedCount,
                total = enqueueTotalCount,
                onCancel = ::cancelEnqueue,
            )
        } else if (targetGroup != null) {
            val currentResult = loadResult
            val loaded = currentResult?.getOrNull()
            if (currentResult == null || loaded == null) {
                val failureMessage = currentResult?.exceptionOrNull()?.message
                BatchDownloadLoadingOrErrorSheetContent(
                    isLoading = currentResult == null,
                    message = if (currentResult == null) {
                        stringResource(R.string.w13_dl_comparing_episodes)
                    } else {
                        failureMessage ?: stringResource(R.string.w13_dl_ep_list_failed)
                    },
                    onRetry = {
                        loadResult = null
                        retry++
                    },
                    onDismiss = onDismissRequest,
                )
            } else {
                val audioQualityLabel = stringResource(R.string.w12_audio)
                val selectableQualities = remember(loaded.qualities, audioQualityLabel) {
                    appendBatchAudioDownloadOption(loaded.qualities, audioQualityLabel)
                }
                val preferences = rememberDownloadPreferenceState(selectableQualities, loaded.preferredQuality)
                if (preferences == null) {
                    BatchDownloadLoadingOrErrorSheetContent(
                        isLoading = true,
                        message = stringResource(R.string.w13_dl_comparing_episodes),
                        onRetry = {},
                        onDismiss = onDismissRequest,
                    )
                } else {
                    BatchDownloadSheetContent(
                        title = loaded.title,
                        candidates = loaded.candidates,
                        selectableQualities = selectableQualities,
                        preferences = preferences,
                        downloadedIds = existingIds,
                        audioDownloadedIds = audioDownloadedIds,
                        failedExpansionCount = loaded.failedExpansionCount,
                        onRetryExpansion = {
                            loadResult = null
                            retry++
                        },
                        groupPartsByVideo = true,
                        onDismiss = onDismissRequest,
                        onConfirm = { qualityId, options, candidates ->
                            if (enqueueJob == null) {
                                enqueueCompletedCount = 0
                                enqueueTotalCount = candidates.count { it.selected }
                                val quality = resolveConfirmedBatchDownloadQuality(loaded.qualities, qualityId)
                                val job = scope.launch {
                                    try {
                                        val pgcContext = loaded.pgcContext
                                        val queued = if (pgcContext != null) {
                                            enqueueBangumiBatchDownload(
                                                pgcContext = pgcContext,
                                                quality = quality,
                                                options = options,
                                                candidates = candidates,
                                                onProgress = { completed, total ->
                                                    enqueueCompletedCount = completed
                                                    enqueueTotalCount = total
                                                },
                                            )
                                        } else {
                                            enqueueFeedBatchDownload(
                                                quality = quality,
                                                options = options,
                                                candidates = candidates,
                                                onProgress = { completed, total ->
                                                    enqueueCompletedCount = completed
                                                    enqueueTotalCount = total
                                                },
                                            )
                                        }
                                        onDismissRequest()
                                        onCompleted(queued)
                                    } finally {
                                        enqueueJob = null
                                    }
                                }
                                enqueueJob = job
                            }
                        },
                    )
                }
            }
        }
    }
}

private data class FeedDownloadDetails(
    val candidates: List<BatchDownloadCandidate>,
    val qualities: List<Pair<Int, String>>,
    val info: ViewInfo? = null,
    val failure: FeedDownloadFailure? = null,
)

internal suspend fun loadFeedBatchDownloadInput(
    videos: List<FeedDownloadVideo>,
    groupKeyOverride: String? = null,
    groupTitleOverride: String? = null,
): FeedBatchDownloadInput = coroutineScope {
    val limiter = Semaphore(4)
    val distinctVideos = videos.distinctBy { it.bvid }
    val results = distinctVideos.map { video ->
        async {
            limiter.withPermit {
                val detail = VideoRepository.getVideoInfoOnly(video.bvid).getOrElse {
                    if (it is CancellationException) throw it
                    return@withPermit FeedDownloadDetails(
                        candidates = emptyList(),
                        qualities = emptyList(),
                        failure = FeedDownloadFailure(video.title, it.message ?: localizedString(R.string.w13_dl_video_detail_failed, "无法获取视频详情")),
                    )
                }
                val candidates = resolveFeedDownloadParts(detail)
                val firstPart = candidates.firstOrNull()
                    ?: return@withPermit FeedDownloadDetails(
                        candidates = emptyList(),
                        qualities = emptyList(),
                        failure = FeedDownloadFailure(video.title, localizedString(R.string.w13_dl_no_downloadable_parts, localizedString(R.string.w13_dl_no_downloadable_parts, "未获取到可下载的分 P"))),
                    )
                val stream = try {
                    VideoRepository.getPlayUrlDataForDownload(firstPart.bvid, firstPart.cid)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                FeedDownloadDetails(candidates, stream?.downloadQualities().orEmpty(), info = detail)
            }
        }
    }.awaitAll()

    val qualities = results.flatMap { it.qualities }.distinctBy { it.first }.sortedByDescending { it.first }
    val probed = results.filter { it.qualities.isNotEmpty() }
    val preferred = qualities.firstOrNull { (id, _) ->
        probed.all { video -> video.qualities.any { it.first == id } }
    } ?: qualities.firstOrNull()
    val rawCandidates = results.flatMap { it.candidates }.distinctBy { it.id }
    val effectiveGroupKey = groupKeyOverride?.trim().orEmpty()
    val effectiveGroupTitle = groupTitleOverride?.trim().orEmpty()
    val finalCandidates = if (effectiveGroupKey.isNotEmpty()) {
        rawCandidates.mapIndexed { idx, candidate ->
            candidate.copy(
                groupKey = effectiveGroupKey,
                groupTitle = effectiveGroupTitle.ifBlank { candidate.groupTitle },
                episodeSortIndex = idx + 1,
                episodeCount = rawCandidates.size,
            )
        }
    } else {
        rawCandidates
    }
    val singleDetail = if (distinctVideos.size == 1 && effectiveGroupKey.isEmpty()) {
        results.singleOrNull()?.info?.takeIf { info ->
            info.ugc_season?.sections.orEmpty().sumOf { it.episodes.size } > 1
        }
    } else {
        null
    }
    FeedBatchDownloadInput(
        candidates = finalCandidates,
        qualities = qualities,
        preferredQuality = preferred?.first ?: 0,
        failures = results.mapNotNull { it.failure },
        collectionInfo = singleDetail,
    )
}

private fun resolveFeedDownloadParts(info: ViewInfo): List<BatchDownloadCandidate> {
    val parts = resolveBatchDownloadCandidates(info.copy(ugc_season = null))
    if (parts.isNotEmpty()) return parts.map { it.copy(selected = true, ownerFace = info.owner.face) }
    if (info.cid <= 0L) return emptyList()
    return listOf(
        BatchDownloadCandidate(
            id = "${info.bvid}#${info.cid}",
            bvid = info.bvid,
            cid = info.cid,
            aid = info.aid,
            title = info.title,
            label = info.title,
            cover = info.pic,
            ownerName = info.owner.name,
            ownerFace = info.owner.face,
            isVerticalVideo = info.dimension?.isVertical == true,
            selected = true,
        ),
    )
}

private fun PlayUrlData.downloadQualities(): List<Pair<Int, String>> =
    dash?.video.orEmpty()
        .filter { it.getValidUrl().isNotBlank() }
        .map { it.id }
        .distinct()
        .map { id ->
            id to (acceptDescription.getOrNull(acceptQuality.indexOf(id))
                ?: com.android.purebilibili.data.model.VideoQuality.fromCode(id)?.description
                ?: localizedString(R.string.w13_dl_quality_tier_fmt, "${id} 档", id))
        }

internal suspend fun enqueueFeedBatchDownload(
    quality: Pair<Int, String>,
    options: DownloadOptions,
    candidates: List<BatchDownloadCandidate>,
    onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
): FeedBatchDownloadReport = coroutineScope {
    val (qualityId, qualityLabel) = quality
    val audioOnly = isBatchAudioDownloadQuality(qualityId)
    val telemetry = DownloadTelemetry()
    val selected = candidates.filter { it.selected }.distinctBy { it.id }
    val limiter = Semaphore(3)
    val completedCount = AtomicInteger(0)

    val resolved = selected.map { candidate ->
        async {
            limiter.withPermit {
                val title = if (
                    candidate.episodeCount > 1 &&
                    candidate.label.isNotBlank() &&
                    candidate.label != candidate.title
                ) {
                    "${candidate.title} · ${candidate.label}"
                } else {
                    candidate.title
                }
                try {
                    if (DownloadManager.findActiveDownload(candidate.bvid, candidate.cid, audioOnly) != null) {
                        telemetry.record(DownloadStage.QUEUE, DownloadOutcome.DUPLICATE)
                        return@withPermit Triple<DownloadTask?, Boolean, FeedDownloadFailure?>(null, true, null)
                    }
                    val task = observeDownloadStreamResolution {
                        // 按所选档位取流，其他稿件可用画质不同，不能将降级的流标为用户选中的画质。
                        val stream = VideoRepository.getPlayUrlDataForDownload(
                            candidate.bvid,
                            candidate.cid,
                            if (audioOnly) 80 else qualityId,
                        ) ?: throw DownloadStreamUnavailableException(localizedString(R.string.w13_dl_url_fetch_check_net, "无法获取下载地址，请检查网络或视频权限"))
                        val resolvedAudio = if (audioOnly) {
                            val dolbySupported = NetworkModule.appContext?.let { MediaUtils.isDolbyAtmosAudioSupported() } ?: true
                            stream.dash?.downloadAudioForBatch(dolbySupported)
                                ?: throw DownloadStreamUnavailableException(localizedString(R.string.w13_dl_no_audio_stream, "未取得音频流"))
                        } else {
                            null
                        }
                        val video = if (audioOnly) {
                            null
                        } else {
                            stream.dash?.video.orEmpty().firstOrNull { track ->
                                track.id == qualityId && track.getValidUrl().isNotBlank()
                            } ?: throw DownloadStreamUnavailableException(localizedString(R.string.w13_dl_part_quality_unavail_fmt, "此分 P 无法下载 $qualityLabel", qualityLabel))
                        }
                        val audio = if (audioOnly) {
                            null
                        } else {
                            stream.dash?.audio.orEmpty().firstOrNull { it.getValidUrl().isNotBlank() }
                                ?: throw DownloadStreamUnavailableException(localizedString(R.string.w13_dl_no_audio_stream, "未取得音频流"))
                        }
                        DownloadTask(
                            aid = candidate.aid,
                            bvid = candidate.bvid,
                            cid = candidate.cid,
                            title = title,
                            episodeLabel = candidate.label.takeIf { candidate.episodeCount > 1 },
                            groupKey = candidate.groupKey.takeIf(String::isNotBlank)?.let { key ->
                                if (audioOnly && !key.endsWith(":audio") && !key.startsWith("bangumi-audio:")) {
                                    "$key:audio"
                                } else {
                                    key
                                }
                            },
                            groupTitle = candidate.groupTitle.takeIf(String::isNotBlank),
                            episodeSortIndex = candidate.episodeSortIndex,
                            episodeCount = candidate.episodeCount,
                            cover = candidate.cover,
                            ownerName = candidate.ownerName,
                            ownerFace = candidate.ownerFace,
                            duration = candidate.durationSeconds,
                            quality = qualityId,
                            qualityDesc = qualityLabel,
                            videoUrl = if (audioOnly) "" else video!!.getValidUrl(),
                            audioUrl = if (audioOnly) resolvedAudio!!.first else audio!!.getValidUrl(),
                            videoBackupUrls = if (audioOnly) emptyList() else video!!.downloadBackupUrls(),
                            audioBackupUrls = if (audioOnly) resolvedAudio!!.second else audio!!.downloadBackupUrls(),
                            isAudioOnly = audioOnly,
                            isVerticalVideo = candidate.isVerticalVideo,
                            options = options,
                        )
                    }
                    Triple(task, false, null)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Triple(
                        null,
                        false,
                        FeedDownloadFailure(title, error.message ?: localizedString(R.string.w13_dl_enqueue_failed, "无法加入下载队列")),
                    )
                } finally {
                    onProgress(completedCount.incrementAndGet(), selected.size)
                }
            }
        }
    }.awaitAll()

    val tasksToEnqueue = resolved.mapNotNull { it.first }
    var existing = resolved.count { it.second }
    val failures = resolved.mapNotNull { it.third }
    val (added, duplicates) = DownloadManager.addTasks(tasksToEnqueue)
    existing += duplicates
    FeedBatchDownloadReport(BatchDownloadQueueResult(added, existing, failures.size), failures)
}

private fun resolveConfirmedBatchDownloadQuality(
    qualities: List<Pair<Int, String>>,
    qualityId: Int,
): Pair<Int, String> {
    qualities.firstOrNull { it.first == qualityId }?.let { return it }
    check(isBatchAudioDownloadQuality(qualityId))
    return qualityId to localizedString(R.string.w12_audio, "音频")
}
