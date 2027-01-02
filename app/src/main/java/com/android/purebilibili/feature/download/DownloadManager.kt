package com.android.purebilibili.feature.download

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.buildAppDns
import com.android.purebilibili.core.store.NetworkProxyStore
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.isBilibiliMediaHost
import com.android.purebilibili.feature.plugin.PlaybackCdnPreference
import com.android.purebilibili.feature.plugin.SponsorBlockConfig
import com.android.purebilibili.feature.plugin.sponsorBlockPlaybackConfigFlow
import com.android.purebilibili.feature.plugin.rewriteBilivideoHost
import com.android.purebilibili.feature.plugin.isAkamaiCdnUrl
import com.android.purebilibili.data.repository.SubtitleContentRepository
import com.android.purebilibili.feature.video.subtitle.SubtitleDocumentFormat
import com.android.purebilibili.feature.video.subtitle.encodeSubtitleDocument
import kotlinx.coroutines.flow.first
import android.util.AtomicFile
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.android.purebilibili.data.model.response.biliMediaResourcePath
import com.android.purebilibili.data.model.response.getBestAudio
import com.android.purebilibili.data.model.response.getBestVideo
import com.android.purebilibili.data.model.response.isBiliMcdnTfResource
import com.android.purebilibili.data.model.response.preferredBiliMediaUrl
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.repository.BangumiRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.FileOutputStream
import java.util.UUID
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

private const val DEFAULT_MUXER_SAMPLE_BUFFER_SIZE_BYTES = 1024 * 1024
private val PARTIAL_CONTENT_RANGE_REGEX = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""")

internal fun isValidPartialContentResponse(
    responseCode: Int,
    contentRange: String?,
    requestedStart: Long,
    requestedEnd: Long,
    expectedTotal: Long? = null,
): Boolean {
    if (responseCode != 206) return false
    val match = PARTIAL_CONTENT_RANGE_REGEX.matchEntire(contentRange?.trim().orEmpty()) ?: return false
    val actualStart = match.groupValues[1].toLongOrNull() ?: return false
    val actualEnd = match.groupValues[2].toLongOrNull() ?: return false
    return actualStart == requestedStart && actualEnd == requestedEnd &&
        (expectedTotal == null || match.groupValues[3].toLongOrNull() == expectedTotal)
}

internal fun resolveMuxerSampleBufferSize(
    maxInputSizes: List<Int>,
    defaultBytes: Int = DEFAULT_MUXER_SAMPLE_BUFFER_SIZE_BYTES
): Int {
    val advertisedMax = maxInputSizes.filter { it > 0 }.maxOrNull() ?: 0
    return maxOf(defaultBytes, advertisedMax)
}

/**
 *  视频下载管理器
 * 
 * 功能：
 * - 管理下载任务队列
 * - 支持断点续传
 * - 音视频分离下载后合并
 * - 持久化存储下载状态
 */
object DownloadManager {
    
    private val json = Json { ignoreUnknownKeys = true }
    private val client by lazy {
        OkHttpClient.Builder()
            .dns(buildAppDns())
            .proxySelector(NetworkModule.buildAppProxySelector())
            .protocols(NetworkModule.resolveSharedNetworkProtocols())
            .followRedirects(true)
            .addNetworkInterceptor { chain ->
                val request = chain.request()
                val acceptsAccountCookie = request.url.isHttps && isBilibiliMediaHost(request.url.host)
                chain.proceed(if (acceptsAccountCookie) request else request.newBuilder().removeHeader("Cookie").build())
            }
            .build()
            .also { NetworkModule.registerIdleConnectionPool(it.connectionPool) }
    }

    // 复用下载专用 Cookie 规则。代理变更后仅让后续分片重新选路，不打断在途传输。
    private var mediaClient: Pair<Long, OkHttpClient>? = null

    @Synchronized
    private fun downloadMediaClient(): OkHttpClient {
        val revision = NetworkProxyStore.revision()
        mediaClient?.let { if (it.first == revision) return it.second }
        return NetworkModule.buildPlaybackOkHttpClient(client).also { mediaClient = revision to it }
    }

    private val assetDownloader = ResumableAssetDownloader(
        okhttp3.Call.Factory { request -> downloadMediaClient().newCall(request) }
    )
    
    private val initializationMutex = Mutex()
    private val initializationReady = CompletableDeferred<Unit>()
    private val persistenceMutex = Mutex()
    private val schedulingMutex = Mutex()
    private val taskControlMutex = Mutex()
    private val exportPublishMutex = Mutex()
    private val transferLocks = Array(32) { Mutex() }

    private fun transferLock(taskId: String): Mutex = transferLocks[(taskId.hashCode() and Int.MAX_VALUE) % transferLocks.size]
    private var lastPersistedTasks: Map<String, DownloadTask>? = null
    
    // 下载任务状态
    private val _tasks = MutableStateFlow<Map<String, DownloadTask>>(emptyMap())
    val tasks: StateFlow<Map<String, DownloadTask>> = _tasks.asStateFlow()
    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()
    
    // 🔧 [移除] downloadJobs 已被 WorkManager 替代
    
    // 下载目录
    @Volatile
    private var downloadDir: File? = null
    @Volatile
    private var cachedSpeedLimitBytesPerSec: Long = 0L
    private var tasksFile: File? = null
    private var appContext: Context? = null

    internal fun updateSpeedLimitKbps(kbps: Int) {
        cachedSpeedLimitBytesPerSec = kbps.coerceAtLeast(0).toLong() * 1024L
    }

    private fun safeExternalFilesRoot(context: Context): File? {
        return runCatching { context.getExternalFilesDir(null) }
            .onFailure { error ->
                com.android.purebilibili.core.util.Logger.w(
                    "DownloadManager",
                    "⚠️ External files dir unavailable, falling back to internal storage",
                    error
                )
            }
            .getOrNull()
    }
    
    /**
     * 初始化（在 Application 中调用）
     */
    suspend fun init(context: Context) {
        initializationMutex.withLock {
            if (!initializationReady.isCompleted) {
                withContext(Dispatchers.IO + NonCancellable) {
                    appContext = context.applicationContext
                    updateSpeedLimitKbps(
                        com.android.purebilibili.core.store.SettingsManager
                            .getDownloadSpeedLimitKbpsSync(context)
                    )
                    DownloadBandwidthLimiter.bytesPerSecLimitProvider = { cachedSpeedLimitBytesPerSec }
                    val initialPath = com.android.purebilibili.core.store.SettingsManager
                        .getDownloadPathSync(context)
                    try {
                        com.android.purebilibili.core.store.DownloadPreferencesStore.read(context)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        com.android.purebilibili.core.util.Logger.w("DownloadManager", "Preload download preferences failed", error)
                    }
                    downloadDir = resolveDownloadDir(context, initialPath)
                    tasksFile = File(context.filesDir, "download_tasks.json")
                    loadTasks()
                    // 恢复已保存的等待状态，WorkManager 保留原有的唤醒请求。
                    for (task in _tasks.value.values.filter { it.isWaitingForRetry }) {
                        enqueueRetryWakeup(task)
                    }
                    _isInitialized.value = true
                    initializationReady.complete(Unit)
                }
            }
        }
        scheduleNextQueuedDownload()
    }

    suspend fun awaitInitialization() {
        initializationReady.await()
    }

    /** Application owns this process-lifetime settings collection. */
    suspend fun observeDownloadPath(context: Context) {
        initializationReady.await()
        withContext(Dispatchers.IO) {
            coroutineScope {
                launch {
                    com.android.purebilibili.core.store.SettingsManager.getDownloadPath(context)
                        .collect { customPath ->
                            downloadDir = resolveDownloadDir(context, customPath)
                        }
                }
                launch {
                    com.android.purebilibili.core.store.SettingsManager.getDownloadSpeedLimitKbps(context)
                        .collect { kbps ->
                            updateSpeedLimitKbps(kbps)
                        }
                }
            }
        }
    }

    /**
     * 获取下载目录
     */
    fun getDownloadDir(): File = downloadDir ?: throw IllegalStateException("DownloadManager not initialized")

    /**
     * 为已缓存任务重新拉取并替换本地弹幕文件。
     * 仅在新弹幕分片写入成功后替换记录并清理多余旧分片，失败时保留原有本地弹幕。
     */
    suspend fun refreshTaskDanmaku(taskId: String): Result<Int> {
        val task = _tasks.value[taskId]
            ?: return Result.failure(IllegalStateException(localizedString(R.string.w13_dl_task_missing, localizedString(R.string.w13_dl_task_missing, "缓存任务不存在"))))
        if (!task.isComplete) {
            return Result.failure(IllegalStateException(localizedString(R.string.w13_dl_wait_video_for_dm, localizedString(R.string.w13_dl_wait_video_for_dm, "请等待视频缓存完成后再更新弹幕"))))
        }
        if (task.cid <= 0L) {
            return Result.failure(IllegalStateException(localizedString(R.string.w13_dl_missing_cid_for_dm, localizedString(R.string.w13_dl_missing_cid_for_dm, "缺少分P标识，无法更新弹幕"))))
        }
        val previousSegmentPaths = task.localDanmakuSegmentPaths
        return try {
            val danmakuResult = DownloadDanmakuAssetService.download(
                task = task,
                taskDir = getTaskDir(task.id),
                forceDownload = true,
                updateState = { state ->
                    updateTaskInMemory(task.id) { it.withAssetState(state) }
                },
            )
            if (danmakuResult.segmentPaths.isEmpty()) {
                return Result.failure(IllegalStateException(localizedString(R.string.w13_dl_no_danmaku_fetched, localizedString(R.string.w13_dl_no_danmaku_fetched, "未获取到弹幕"))))
            }
            val nextPathSet = danmakuResult.segmentPaths.toSet()
            previousSegmentPaths.forEach { oldPath ->
                if (oldPath !in nextPathSet) {
                    runCatching { File(oldPath).delete() }
                }
            }
            updateTask(task.id) {
                it.copy(
                    options = it.options.copy(includeDanmaku = true),
                    localDanmakuSegmentPaths = danmakuResult.segmentPaths,
                    localDanmakuMetadataPath = danmakuResult.metadataPath,
                )
            }
            Result.success(danmakuResult.segmentPaths.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            updateAssetState(task.id, DownloadAssetKind.DANMAKU) {
                it.copy(status = DownloadAssetStatus.FAILED, errorMessage = e.message ?: localizedString(R.string.w13_dl_dm_update_failed, "弹幕更新失败"))
            }
            Result.failure(e)
        }
    }

    /**
     * 为已缓存任务重新拉取并替换本地字幕文件。
     * 仅在新字幕写入成功后替换记录并清理多余旧文件，失败或无字幕时保留原有本地字幕。
     */
    suspend fun refreshTaskSubtitle(taskId: String): Result<Int> = withContext(Dispatchers.IO) {
        transferLock(taskId).withLock {
            val task = _tasks.value[taskId]
                ?: return@withLock Result.failure(IllegalStateException(localizedString(R.string.w13_dl_task_missing, localizedString(R.string.w13_dl_task_missing, "缓存任务不存在"))))
            if (!task.isComplete) {
                return@withLock Result.failure(IllegalStateException(localizedString(R.string.w13_dl_wait_video_for_sub, localizedString(R.string.w13_dl_wait_video_for_sub, "请等待视频缓存完成后再更新字幕"))))
            }
            if (task.isAudioOnly) {
                return@withLock Result.failure(IllegalStateException(localizedString(R.string.w13_dl_audio_only_no_sub, localizedString(R.string.w13_dl_audio_only_no_sub, "纯音频缓存不支持字幕"))))
            }
            if (task.bvid.isBlank() || task.cid <= 0L) {
                return@withLock Result.failure(IllegalStateException(localizedString(R.string.w13_dl_missing_vid_for_sub, localizedString(R.string.w13_dl_missing_vid_for_sub, "缺少视频标识，无法更新字幕"))))
            }

            try {
                val taskDir = task.filePath?.let { File(it).parentFile } ?: getTaskDir(taskId)
                val subtitles = DownloadSubtitleAssetService.download(task, taskDir, forceDownload = true)
                if (subtitles.manifestPath == null) {
                    val message = subtitles.state.errorMessage ?: localizedString(R.string.w13_dl_no_subtitles, "该视频暂无可用字幕")
                    return@withLock Result.failure(IllegalStateException(message))
                }
                val installed = installLocalSubtitles(task, subtitles, enableSubtitles = true) {
                    it.isComplete && it.createdAt == task.createdAt
                }
                if (!installed) return@withLock Result.failure(IllegalStateException(localizedString(R.string.w13_dl_task_deleted, localizedString(R.string.w13_dl_task_deleted, "缓存任务已删除"))))

                val context = appContext
                if (context != null && task.exportedFileUri != null) {
                    syncExportedSubtitles(context, subtitles.applyTo(task), missingOnly = false)
                }
                Result.success(subtitles.trackPaths.size)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (task.localSubtitleManifestPath == null) {
                    updateAssetState(taskId, DownloadAssetKind.SUBTITLE) {
                        it.copy(status = DownloadAssetStatus.FAILED, errorMessage = error.message ?: localizedString(R.string.w13_dl_sub_update_failed, "字幕更新失败"))
                    }
                }
                Result.failure(error)
            }
        }
    }

    private suspend fun installLocalSubtitles(
        previous: DownloadTask,
        subtitles: DownloadSubtitleAssetResult,
        enableSubtitles: Boolean = false,
        isCurrent: (DownloadTask) -> Boolean,
    ): Boolean {
        var installed = false
        try {
            currentCoroutineContext().ensureActive()
            return withContext(NonCancellable) {
                installed = updateTaskInMemory(previous.id, checkPersistence = true) { task ->
                    if (isCurrent(task)) {
                        val updated = subtitles.applyTo(task)
                        if (enableSubtitles) updated.copy(options = updated.options.copy(includeSubtitle = true))
                        else updated
                    } else {
                        task
                    }
                }
                if (!installed) return@withContext false
                if (!saveTasks()) {
                    updateTaskInMemory(previous.id) { task ->
                        if (task.localSubtitleManifestPath == subtitles.manifestPath) {
                            task.copy(
                                options = task.options.copy(includeSubtitle = previous.options.includeSubtitle),
                                localSubtitlePaths = previous.localSubtitlePaths,
                                localSubtitleManifestPath = previous.localSubtitleManifestPath,
                                assets = task.assets.filterNot { it.kind == DownloadAssetKind.SUBTITLE },
                            ).let { restored ->
                                previous.assetState(DownloadAssetKind.SUBTITLE)?.let(restored::withAssetState) ?: restored
                            }
                        } else {
                            task
                        }
                    }
                    installed = false
                    throw IOException(localizedString(R.string.w13_dl_save_sub_record_failed, "无法保存字幕缓存记录"))
                }
                DownloadSubtitleAssetService.deleteLocalFiles(
                    previous.localSubtitlePaths,
                    previous.localSubtitleManifestPath,
                )
                true
            }
        } finally {
            if (!installed) {
                DownloadSubtitleAssetService.deleteLocalFiles(subtitles.trackPaths, subtitles.manifestPath)
            }
        }
    }

    /**
     * 添加下载任务
     */
    suspend fun addTask(task: DownloadTask): Boolean {
        val telemetry = DownloadTelemetry()
        initializationReady.await()
        return withTaskControl {
            val newTask = task.copy(status = DownloadStatus.QUEUED, errorMessage = null)
            while (true) {
                val current = _tasks.value
                val existing = current[task.id]
                if (existing != null && existing.status != DownloadStatus.FAILED && existing.status != DownloadStatus.PAUSED) {
                    telemetry.record(DownloadStage.QUEUE, DownloadOutcome.DUPLICATE)
                    return@withTaskControl false
                }
                if (_tasks.compareAndSet(current, current + (task.id to newTask))) break
            }
            saveTasks()
            telemetry.record(DownloadStage.QUEUE, DownloadOutcome.ACCEPTED)
            scheduleNextQueuedDownload()
            true
        }
    }

    /**
     * 批量添加下载任务，合并持久化与调度以减少合集/分P批量入队开销。
     * @return (成功入队数, 已存在跳过数)
     */
    suspend fun addTasks(tasks: List<DownloadTask>): Pair<Int, Int> {
        if (tasks.isEmpty()) return 0 to 0
        val telemetry = DownloadTelemetry()
        initializationReady.await()
        return withTaskControl {
            var addedCount = 0
            var existingCount = 0
            while (true) {
                val current = _tasks.value
                val next = current.toMutableMap()
                addedCount = 0
                existingCount = 0
                tasks.forEach { task ->
                    val existing = next[task.id]
                    if (existing != null &&
                        existing.status != DownloadStatus.FAILED &&
                        existing.status != DownloadStatus.PAUSED
                    ) {
                        telemetry.record(DownloadStage.QUEUE, DownloadOutcome.DUPLICATE)
                        existingCount++
                    } else {
                        next[task.id] = task.copy(status = DownloadStatus.QUEUED, errorMessage = null)
                        telemetry.record(DownloadStage.QUEUE, DownloadOutcome.ACCEPTED)
                        addedCount++
                    }
                }
                if (_tasks.compareAndSet(current, next)) break
            }
            if (addedCount > 0) {
                saveTasks()
                scheduleNextQueuedDownload()
            }
            addedCount to existingCount
        }
    }
    
    internal suspend fun regroupCompletedSupplementCandidates(
        group: DownloadListEntry.MultiPartGroup,
        candidates: List<BatchDownloadCandidate>,
        account: AccountSessionIdentity,
    ) {
        initializationReady.await()
        withTaskControl {
            check(TokenManager.accountIdentity.value == account) { localizedString(R.string.w13_dl_account_switched_reopen, localizedString(R.string.w13_dl_account_switched_reopen, "账号已切换，请重新打开补全集数")) }
            while (true) {
                val current = _tasks.value
                val next = regroupCompletedDownloadCandidates(current, group, candidates)
                if (next == current) return@withTaskControl
                if (_tasks.compareAndSet(current, next)) {
                    if (saveTasks()) return@withTaskControl
                    _tasks.update { latest ->
                        latest.mapValues { (id, task) ->
                            val previous = current[id]
                            if (previous != null && previous != next[id]) {
                                task.copy(
                                    groupKey = previous.groupKey,
                                    groupTitle = previous.groupTitle,
                                    episodeSortIndex = previous.episodeSortIndex,
                                    episodeCount = previous.episodeCount,
                                )
                            } else {
                                task
                            }
                        }
                    }
                    throw IOException(localizedString(R.string.w13_dl_save_group_failed, "无法保存分集归组"))
                }
            }
        }
    }

    /**
     * 开始下载（使用 WorkManager 调度）
     */
    suspend fun startDownload(taskId: String) {
        initializationReady.await()
        withTaskControl {
            val task = _tasks.value[taskId] ?: return@withTaskControl
            if (isDownloadTaskActive(task) || task.status == DownloadStatus.QUEUED) return@withTaskControl
            updateTask(taskId) {
                it.copy(status = DownloadStatus.QUEUED, errorMessage = null, automaticRetries = 0)
            }
            scheduleNextQueuedDownload()
        }
    }

    /**
     * 批量开始/恢复指定任务，合并持久化与调度以减少多次全量写盘。
     */
    suspend fun startTasks(taskIds: Collection<String>): Int {
        if (taskIds.isEmpty()) return 0
        initializationReady.await()
        val idFilter = taskIds.toSet()
        return withTaskControl {
            var startedCount = 0
            while (true) {
                val current = _tasks.value
                var batchCount = 0
                val next = current.mapValues { (id, task) ->
                    if (id in idFilter && !task.isComplete && !isDownloadTaskActive(task) && task.status != DownloadStatus.QUEUED) {
                        batchCount++
                        task.copy(status = DownloadStatus.QUEUED, errorMessage = null, automaticRetries = 0)
                    } else {
                        task
                    }
                }
                if (_tasks.compareAndSet(current, next)) {
                    startedCount = batchCount
                    break
                }
            }
            if (startedCount > 0) {
                saveTasks()
                scheduleNextQueuedDownload()
            }
            startedCount
        }
    }

    /**
     * 批量重试失败任务（可限定到指定任务 ID 集合）
     */
    suspend fun retryFailedTasks(taskIds: Collection<String>? = null): Int {
        initializationReady.await()
        val idFilter = taskIds?.toSet()
        return withTaskControl {
            var retriedCount = 0
            while (true) {
                val current = _tasks.value
                var batchCount = 0
                val next = current.mapValues { (id, task) ->
                    if (task.status == DownloadStatus.FAILED && (idFilter == null || id in idFilter)) {
                        batchCount++
                        task.copy(
                            status = DownloadStatus.QUEUED,
                            errorMessage = null,
                            automaticRetries = 0,
                            retryNotBeforeMs = 0L
                        )
                    } else {
                        task
                    }
                }
                if (_tasks.compareAndSet(current, next)) {
                    retriedCount = batchCount
                    break
                }
            }
            if (retriedCount > 0) {
                saveTasks()
                scheduleNextQueuedDownload()
            }
            retriedCount
        }
    }

    /**
     * 并发配置更新后立即补充调度等待队列
     */
    suspend fun triggerQueueSchedule() {
        initializationReady.await()
        scheduleNextQueuedDownload()
    }

    /**
     * 将排队、暂停或失败任务置顶优先下载
     */
    suspend fun prioritizeTask(taskId: String): Boolean {
        initializationReady.await()
        return withTaskControl {
            val target = _tasks.value[taskId] ?: return@withTaskControl false
            if (target.isComplete || target.isDownloading) return@withTaskControl false
            val maxPriority = _tasks.value.values.maxOfOrNull { it.queuePriority } ?: 0L
            val nextPriority = maxOf(System.currentTimeMillis(), maxPriority + 1L)
            updateTask(taskId) { current ->
                if (current.isComplete || current.isDownloading) {
                    current
                } else {
                    current.copy(
                        status = DownloadStatus.QUEUED,
                        errorMessage = null,
                        automaticRetries = 0,
                        retryNotBeforeMs = 0L,
                        queuePriority = nextPriority,
                    )
                }
            }
            scheduleNextQueuedDownload()
            true
        }
    }

    internal suspend fun configureExportDirectory(context: Context, uri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: SecurityException) {
                return@withContext false
            }
            SettingsManager.setDownloadExportTreeUri(context, uri.toString())
            true
        }

    private fun isSafExportedFilePresent(context: Context, uri: String): Boolean =
        DocumentFile.fromSingleUri(context, Uri.parse(uri))?.isFile == true

    private fun isExportClaimedByAnotherTask(taskId: String, uri: String): Boolean =
        _tasks.value.values.any { it.id != taskId && (it.exportedFileUri == uri || uri in it.exportedSubtitleUris) }

    /** 将已完成的媒体补导出，或在已有媒体旁补齐缺失字幕。 */
    suspend fun exportCompletedTasksToUserDirectory(
        taskIds: Collection<String>? = null
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        initializationReady.await()
        val context = appContext ?: return@withContext 0 to 0
        val treeUri = SettingsManager.getDownloadExportTreeUriSync(context)?.let(Uri::parse)
            ?: return@withContext 0 to 0
        val idFilter = taskIds?.toSet()
        val targets = _tasks.value.values.filter { it.isComplete && (idFilter == null || it.id in idFilter) }

        var exportedCount = 0
        var failedCount = 0
        for (target in targets) {
            currentCoroutineContext().ensureActive()
            val exported = transferLock(target.id).withLock {
                val task = _tasks.value[target.id]?.takeIf { it.isComplete }
                    ?: return@withLock null
                val mediaUri = task.exportedFileUri?.takeIf { task.hasCompleteExport && isSafExportedFilePresent(context, it) }
                if (idFilter == null && mediaUri != null && !isExportClaimedByAnotherTask(task.id, mediaUri)) {
                    val needsSubtitles = task.localSubtitleManifestPath != null &&
                        (task.exportedSubtitleUris.distinct().size != task.localSubtitlePaths.size ||
                            task.exportedSubtitleUris.any {
                                isExportClaimedByAnotherTask(task.id, it) || !isSafExportedFilePresent(context, it)
                            })
                    if (needsSubtitles) return@withLock syncExportedSubtitles(context, task, missingOnly = true)
                    return@withLock null
                }

                val sourceFile = task.filePath?.let(::File)?.takeIf { it.isFile && it.length() > 0L }
                    ?: return@withLock false
                val assets = exportToUserSelectedDirectory(context, sourceFile, task, treeUri)
                    ?: return@withLock false

                withContext(NonCancellable) {
                    if (!assets.subtitlesComplete && mediaUri != null) {
                        deleteExportedFile(context, assets.mediaUri)
                        assets.subtitleUris.forEach { deleteExportedFile(context, it) }
                        return@withContext false
                    }
                    val updated = updateTaskInMemory(task.id, checkPersistence = true) {
                        it.copy(
                            exportedFileUri = assets.mediaUri,
                            exportedAsSplitArchive = assets.isSplitArchive,
                            exportedSubtitleUris = assets.subtitleUris,
                        )
                    }
                    if (updated && saveTasks()) {
                        task.exportedFileUri?.takeIf {
                            it != assets.mediaUri && !isExportClaimedByAnotherTask(task.id, it)
                        }?.let { deleteExportedFile(context, it) }
                        deleteSupersededSubtitleExports(context, task.id, task.exportedSubtitleUris, assets.subtitleUris)
                        assets.subtitlesComplete
                    } else {
                        if (updated) {
                            updateTaskInMemory(task.id) {
                                it.copy(
                                    exportedFileUri = task.exportedFileUri,
                                    exportedAsSplitArchive = task.exportedAsSplitArchive,
                                    exportedSubtitleUris = task.exportedSubtitleUris,
                                )
                            }
                        }
                        deleteExportedFile(context, assets.mediaUri)
                        assets.subtitleUris.forEach { deleteExportedFile(context, it) }
                        false
                    }
                }
            }
            when (exported) {
                true -> exportedCount++
                false -> failedCount++
                null -> Unit
            }
        }
        exportedCount to failedCount
    }

    /**
     * 保存下载网络设置并重新应用队列约束。
     */
    suspend fun setWifiOnly(wifiOnly: Boolean) {
        initializationReady.await()
        val context = appContext ?: return
        withTaskControl {
            schedulingMutex.withLock {
                SettingsManager.setDownloadWifiOnly(context, wifiOnly)
                val rescheduledTaskIds = requeueTasksForNetworkChange(wifiOnly)
                if (rescheduledTaskIds.isNotEmpty()) {
                    saveTasks()
                    rescheduledTaskIds.forEach { DownloadWorker.cancel(context, it) }
                }

                _tasks.value.values.filter { it.isWaitingForRetry }.forEach { task ->
                    enqueueRetryWakeup(task, replace = true)
                }
            }
            scheduleNextQueuedDownload()
        }
    }

    private fun requeueTasksForNetworkChange(wifiOnly: Boolean): List<String> {
        while (true) {
            val current = _tasks.value
            val affected = current.values.filter {
                it.status == DownloadStatus.PENDING ||
                    (wifiOnly && it.status == DownloadStatus.DOWNLOADING)
            }
            if (affected.isEmpty()) return emptyList()
            val next = current.toMutableMap()
            affected.forEach { task ->
                next[task.id] = task.copy(status = DownloadStatus.QUEUED, workToken = null)
            }
            if (_tasks.compareAndSet(current, next)) return affected.map { it.id }
        }
    }

    /**
     * 🔧 [新增] 执行下载（由 WorkManager 调用）
     * @throws Exception 下载失败时抛出异常
     */
    internal suspend fun beginWorkerAttempt(taskId: String, workToken: String?): Int? {
        updateWorkerTask(taskId, workToken) { it.copy(downloadAttempts = it.downloadAttempts + 1) }
        return _tasks.value[taskId]?.takeIf {
            it.workToken == workToken && isDownloadTaskActive(it)
        }?.downloadAttempts
    }

    internal suspend fun executeDownload(
        taskId: String,
        workToken: String?,
        onStage: (DownloadStage) -> Unit,
    ) {
        initializationReady.await()
        transferLock(taskId).withLock {
            updateWorkerTask(taskId, workToken) { it.copy(status = DownloadStatus.DOWNLOADING, errorMessage = null) }
            ensureTaskCanRun(taskId, workToken)
            downloadTask(taskId, workToken, onStage)
        }
    }

    internal fun ownsActiveWork(taskId: String, workToken: String?): Boolean =
        _tasks.value[taskId]?.let { it.workToken == workToken && isDownloadTaskActive(it) } == true

    internal suspend fun finishWorkerAttempt(
        taskId: String,
        workToken: String?,
        status: DownloadStatus,
        message: String,
    ) = withContext(NonCancellable) {
        updateWorkerTask(taskId, workToken) { it.copy(status = status, errorMessage = message) }
        if (status != DownloadStatus.PENDING) scheduleNextQueuedDownload()
    }

    internal suspend fun deferDownloadRetry(taskId: String, workToken: String?): Boolean = withTaskControl {
        val task = _tasks.value[taskId]?.takeIf { it.workToken == workToken && isDownloadTaskActive(it) }
            ?: return@withTaskControl false
        val waiting = task.deferAutomaticRetry(System.currentTimeMillis()) ?: return@withTaskControl false
        updateTask(taskId) {
            it.copy(
                status = waiting.status,
                automaticRetries = waiting.automaticRetries,
                retryNotBeforeMs = waiting.retryNotBeforeMs,
            )
        }
        val scheduled = enqueueRetryWakeup(waiting)
        scheduleNextQueuedDownload()
        scheduled
    }

    internal suspend fun makeDownloadRetryReady(taskId: String, workToken: String?) = withTaskControl {
        val task = _tasks.value[taskId] ?: return@withTaskControl
        val ready = task.makeRetryReady(workToken) ?: return@withTaskControl
        updateTask(taskId) { it.copy(retryNotBeforeMs = ready.retryNotBeforeMs) }
        scheduleNextQueuedDownload()
    }

    private suspend fun enqueueRetryWakeup(task: DownloadTask, replace: Boolean = false): Boolean {
        val telemetry = DownloadTelemetry()
        return try {
            DownloadWorker.enqueue(
                context = checkNotNull(appContext),
                taskId = task.id,
                workToken = checkNotNull(task.workToken),
                retryDelayMs = (task.retryNotBeforeMs - System.currentTimeMillis()).coerceAtLeast(0L),
                replaceRetryWakeup = replace,
            )
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            updateTask(task.id) {
                it.copy(
                    status = DownloadStatus.FAILED,
                    retryNotBeforeMs = 0L,
                    errorMessage = localizedString(R.string.w13_dl_schedule_retry_failed_fmt, localizedString(R.string.w13_dl_schedule_retry_failed_fmt, "无法安排下载重试：${error.message.orEmpty()}", error.message.orEmpty()), error.message.orEmpty()),
                )
            }
            telemetry.record(DownloadStage.SCHEDULING, DownloadOutcome.FAILED, error)
            false
        }
    }

    private suspend fun updateWorkerTask(
        taskId: String,
        workToken: String?,
        update: (DownloadTask) -> DownloadTask,
    ) = updateTask(taskId) { task ->
        if (task.workToken == workToken && isDownloadTaskActive(task)) update(task) else task
    }

    /**
     * 暂停下载
     */
    suspend fun pauseDownload(taskId: String) {
        initializationReady.await()
        val context = appContext ?: return
        withTaskControl {
            val task = _tasks.value[taskId] ?: return@withTaskControl
            if (task.status != DownloadStatus.QUEUED && !isDownloadTaskActive(task)) return@withTaskControl
            updateTask(taskId) { current ->
                if (current.status == DownloadStatus.QUEUED || isDownloadTaskActive(current)) {
                    current.copy(status = DownloadStatus.PAUSED, retryNotBeforeMs = 0L)
                } else current
            }
            // 先持久化用户暂停状态，再取消 Worker，避免系统取消回调误判为需要重试。
            DownloadWorker.cancel(context, taskId)
            scheduleNextQueuedDownload()
        }
    }
    
    /**
     * 批量暂停指定任务，合并持久化与调度。
     */
    suspend fun pauseTasks(taskIds: Collection<String>): Int {
        if (taskIds.isEmpty()) return 0
        initializationReady.await()
        val context = appContext ?: return 0
        val idFilter = taskIds.toSet()
        return withTaskControl {
            var pausedIds = emptyList<String>()
            while (true) {
                val current = _tasks.value
                val affected = mutableListOf<String>()
                val next = current.mapValues { (id, task) ->
                    if (id in idFilter && (task.status == DownloadStatus.QUEUED || isDownloadTaskActive(task))) {
                        affected += id
                        task.copy(status = DownloadStatus.PAUSED, retryNotBeforeMs = 0L)
                    } else {
                        task
                    }
                }
                if (_tasks.compareAndSet(current, next)) {
                    pausedIds = affected
                    break
                }
            }
            if (pausedIds.isNotEmpty()) {
                saveTasks()
                pausedIds.forEach { DownloadWorker.cancel(context, it) }
                scheduleNextQueuedDownload()
            }
            pausedIds.size
        }
    }

    /**
     * 删除任务
     */
    suspend fun removeTask(taskId: String) {
        removeTasks(listOf(taskId))
    }

    /**
     * 批量删除指定任务及其残留文件，合并持久化与队列调度。
     */
    suspend fun removeTasks(taskIds: Collection<String>): Int {
        if (taskIds.isEmpty()) return 0
        initializationReady.await()
        val context = appContext ?: return 0
        val targetIds = taskIds.toSet()
        return withTaskControl {
            var removedTasks = emptyList<DownloadTask>()
            _tasks.update { current ->
                removedTasks = targetIds.mapNotNull { current[it] }
                if (removedTasks.isEmpty()) current else current - targetIds
            }
            if (removedTasks.isEmpty()) return@withTaskControl 0
            saveTasks()
            removedTasks.forEach { task ->
                DownloadWorker.cancel(context, task.id)
                cleanupRemovedTaskFiles(context, task.id, task)
            }
            scheduleNextQueuedDownload()
            removedTasks.size
        }
    }

    /**
     * 批量清理全部失败任务及其残留文件
     */
    suspend fun removeFailedTasks(): Int {
        initializationReady.await()
        val context = appContext ?: return 0
        return withTaskControl {
            val failedTasks = _tasks.value.values.filter { it.status == DownloadStatus.FAILED }
            if (failedTasks.isEmpty()) return@withTaskControl 0
            val failedIds = failedTasks.map { it.id }.toSet()
            _tasks.update { current -> current - failedIds }
            saveTasks()
            failedTasks.forEach { task ->
                DownloadWorker.cancel(context, task.id)
                cleanupRemovedTaskFiles(context, task.id, task)
            }
            scheduleNextQueuedDownload()
            failedTasks.size
        }
    }

    private suspend fun cleanupRemovedTaskFiles(
        context: Context,
        taskId: String,
        task: DownloadTask,
    ) {
        transferLock(taskId).withLock {
            val cleanupTargets = resolveDownloadCleanupTargets(
                taskId = taskId,
                task = task,
                taskDirectoryPath = getTaskDir(taskId).absolutePath
            )
            invalidateVerifiedLocalCoverPath(task.localCoverPath)
            cleanupTargets.filePaths.forEach { path ->
                runCatching { File(path).delete() }
            }
            DownloadSubtitleAssetService.deleteLocalFiles(emptyList(), task.localSubtitleManifestPath)
            task.exportedFileUri?.takeUnless { isExportClaimedByAnotherTask(task.id, it) }
                ?.let { deleteExportedFile(context, it) }
            deleteSupersededSubtitleExports(context, task.id, task.exportedSubtitleUris, emptyList())
            val taskDir = File(cleanupTargets.taskDirectoryPath)
            if (taskDir.exists() && taskDir.isDirectory && taskDir.listFiles().isNullOrEmpty()) {
                taskDir.delete()
            }
        }
    }

    internal suspend fun cacheOfflineViewPoints(task: DownloadTask) {
        if (task.viewPoints != null || task.isAudioOnly || task.bvid.isBlank() || task.cid <= 0L) return
        val viewPoints = SubtitleContentRepository.playerInfo(task.bvid, task.cid).getOrNull()?.viewPoints ?: return
        updateTask(task.id) { current ->
            if (current.createdAt == task.createdAt && current.isComplete && current.viewPoints == null) {
                current.copy(viewPoints = viewPoints)
            } else {
                current
            }
        }
    }

    internal suspend fun cacheOfflineSponsorSegments(task: DownloadTask, config: SponsorBlockConfig) {
        val snapshot = fetchDownloadSponsorSnapshot(task, config) ?: return
        updateTask(task.id) { current ->
            if (current.createdAt == task.createdAt && current.isComplete &&
                current.sponsorSnapshot == task.sponsorSnapshot
            ) current.copy(sponsorSnapshot = snapshot) else current
        }
    }

    suspend fun updatePlaybackPosition(taskId: String, positionMs: Long) {
        initializationReady.await()
        val now = System.currentTimeMillis()
        updateTask(taskId) { current ->
            current.copy(
                lastPlaybackPositionMs = positionMs.coerceAtLeast(0L),
                lastPlayedAt = if (positionMs > 0L) now else current.lastPlayedAt,
            )
        }
    }
    
    fun findActiveDownload(bvid: String, cid: Long, audioOnly: Boolean): DownloadTask? {
        return _tasks.value.values.firstOrNull {
            it.isAudioOnly == audioOnly && !it.isFailed && it.bvid == bvid && it.cid == cid
        }
    }

    /**
     * 获取任务状态
     */
    fun getVideoTask(bvid: String, cid: Long): DownloadTask? {
        return _tasks.value.values
            .filter { !it.isAudioOnly && it.bvid == bvid && it.cid == cid }
            .sortedWith(
                compareByDescending<DownloadTask> { it.isComplete }
                    .thenByDescending { it.isDownloading }
                    .thenByDescending { it.createdAt }
            )
            .firstOrNull()
    }
    
    /**
     * 执行下载
     */
    private suspend fun downloadTask(taskId: String, workToken: String?, onStage: (DownloadStage) -> Unit) = coroutineScope {
        var task = _tasks.value[taskId]?.takeIf { it.workToken == workToken }
            ?: throw CancellationException(localizedString(R.string.w13_dl_task_cancelled, "下载任务已取消"))

        onStage(DownloadStage.PREPARATION)
        // 串行队列里排了很久的任务，入队时解析的 DASH 地址大概率已过期
        if (shouldRefreshStaleDownloadUrls(
                createdAtMs = maxOf(task.createdAt, task.urlsRefreshedAt),
                nowMs = System.currentTimeMillis()
            )
        ) {
            com.android.purebilibili.core.util.Logger.d(
                "DownloadManager",
                "🔄 Stale queued task, refreshing playurl before download: $taskId"
            )
            task = refreshTaskDownloadUrls(task)
        }
        
        val sponsorSnapshot = async {
            val context = appContext ?: return@async null
            try {
                withTimeoutOrNull(8_000L) {
                    sponsorBlockPlaybackConfigFlow(context).first()?.let { fetchDownloadSponsorSnapshot(task, it) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                com.android.purebilibili.core.util.Logger.w("DownloadManager", "读取空降助手配置失败", error)
                null
            }
        }

        val videoFile = getVideoFile(task.id)
        val audioFile = getAudioFile(task.id)
        val outputFile = getOutputFile(task.id)
        val coverFile = getCoverFile(task.id)
        val taskDir = getTaskDir(task.id)

        // 封面、弹幕、章节与字幕并发拉取，避免在开始传输音视频前额外串行等待多个网络往返。
        val coverJob = async {
            try {
                updateAssetState(task.id, DownloadAssetKind.COVER) {
                    it.copy(status = DownloadAssetStatus.DOWNLOADING, errorMessage = null)
                }
                if (!coverFile.exists() || coverFile.length() <= 0L) {
                    downloadCoverImage(task.cover, coverFile)
                    com.android.purebilibili.core.util.Logger.d("DownloadManager", "🖼️ Cover downloaded: ${coverFile.name}")
                }
                updateTask(task.id) {
                    it.copy(localCoverPath = coverFile.absolutePath)
                        .withAssetState(
                            DownloadAssetState(
                                kind = DownloadAssetKind.COVER,
                                status = DownloadAssetStatus.COMPLETED,
                                totalBytes = coverFile.length(),
                                downloadedBytes = coverFile.length(),
                                filePath = coverFile.absolutePath
                            )
                        )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateAssetState(task.id, DownloadAssetKind.COVER) {
                    it.copy(status = DownloadAssetStatus.FAILED, errorMessage = e.message)
                }
                com.android.purebilibili.core.util.Logger.w("DownloadManager", "⚠️ Cover download failed, will use network URL", e)
            }
        }

        val danmakuJob = async {
            try {
                val danmakuResult = DownloadDanmakuAssetService.download(
                    task = task,
                    taskDir = taskDir,
                    updateState = { state ->
                        updateTaskInMemory(task.id) { it.withAssetState(state) }
                    }
                )
                updateTask(task.id) {
                    it.copy(
                        localDanmakuSegmentPaths = danmakuResult.segmentPaths,
                        localDanmakuMetadataPath = danmakuResult.metadataPath
                    )
                }
                danmakuResult.segmentPaths to danmakuResult.metadataPath
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateAssetState(task.id, DownloadAssetKind.DANMAKU) {
                    it.copy(status = DownloadAssetStatus.FAILED, errorMessage = e.message ?: localizedString(R.string.w13_dl_dm_download_failed, "弹幕下载失败"))
                }
                com.android.purebilibili.core.util.Logger.w("DownloadManager", "⚠️ Danmaku download failed, video download continues", e)
                task.localDanmakuSegmentPaths to task.localDanmakuMetadataPath
            }
        }

        val viewPointsJob = async {
            if (task.viewPoints == null && !task.isAudioOnly && task.bvid.isNotBlank() && task.cid > 0L) {
                SubtitleContentRepository.playerInfo(task.bvid, task.cid).getOrNull()?.let { info ->
                    updateWorkerTask(task.id, workToken) { it.copy(viewPoints = info.viewPoints) }
                }
            }
        }

        val subtitleJob = async {
            if (task.localSubtitleManifestPath?.let { File(it).isFile } != true) {
                try {
                    if (task.options.includeSubtitle && !task.isAudioOnly) {
                        updateWorkerTask(taskId, workToken) {
                            it.withAssetState(DownloadAssetState(DownloadAssetKind.SUBTITLE, DownloadAssetStatus.DOWNLOADING))
                        }
                    }
                    val subtitles = DownloadSubtitleAssetService.download(task, taskDir)
                    if (subtitles.manifestPath != null) {
                        val installed = installLocalSubtitles(task, subtitles) {
                            it.workToken == workToken && isDownloadTaskActive(it)
                        }
                        if (!installed) throw CancellationException(localizedString(R.string.w13_dl_task_stopped_fmt, "下载任务已停止：$taskId", taskId))
                    } else {
                        updateWorkerTask(taskId, workToken) { it.withAssetState(subtitles.state) }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    updateWorkerTask(taskId, workToken) {
                        it.withAssetState(
                            DownloadAssetState(
                                kind = DownloadAssetKind.SUBTITLE,
                                status = DownloadAssetStatus.FAILED,
                                errorMessage = error.message ?: localizedString(R.string.w13_dl_sub_download_failed, "字幕下载失败"),
                            )
                        )
                    }
                    com.android.purebilibili.core.util.Logger.w(
                        "DownloadManager", "Subtitle download failed, video download continues", error,
                    )
                }
            }
        }

        if (!task.isAudioOnly) {
            onStage(DownloadStage.VIDEO_TRANSFER)
            downloadAndVerifyTrack(task, DownloadAssetKind.VIDEO, videoFile)
        } else {
            updateTaskInMemory(task.id) {
                it.copy(videoProgress = 1f)
                    .withAssetState(DownloadAssetState(kind = DownloadAssetKind.VIDEO, status = DownloadAssetStatus.SKIPPED))
            }
        }

        onStage(DownloadStage.AUDIO_TRANSFER)
        ensureTaskCanRun(taskId, workToken)
        val audioTask = _tasks.value[taskId]?.takeIf { it.workToken == workToken }
            ?: throw CancellationException(localizedString(R.string.w13_dl_audio_cancelled, "音频下载已取消"))
        downloadAndVerifyTrack(audioTask, DownloadAssetKind.AUDIO, audioFile)

        onStage(DownloadStage.MUX)
        currentCoroutineContext().ensureActive()
        updateWorkerTask(task.id, workToken) { it.copy(status = DownloadStatus.MERGING, progress = 0.95f) }
        ensureTaskCanRun(task.id, workToken)
        val splitAudioFile = getSplitAudioTrackFile(task.id)
        val usesSplitAudio = mergeDownloadTracks(
            video = videoFile.takeUnless { task.isAudioOnly },
            audio = audioFile,
            output = outputFile,
            splitAudioOutput = splitAudioFile.takeUnless { task.isAudioOnly },
        )
        val localAudioTrackPath = if (usesSplitAudio) splitAudioFile.absolutePath else null
        val totalOutputSize = outputFile.length() + (if (usesSplitAudio) splitAudioFile.length() else 0L)

        // 导出前等待字幕与元数据就绪，确保外挂字幕随媒体一同同步导出。
        coverJob.await()
        val (localDanmakuSegmentPaths, localDanmakuMetadataPath) = danmakuJob.await()
        viewPointsJob.await()
        subtitleJob.await()

        currentCoroutineContext().ensureActive()
        ensureTaskCanRun(task.id, workToken)
        onStage(DownloadStage.EXPORT)
        val exportTaskSnapshot = (_tasks.value[taskId]?.takeIf { it.workToken == workToken } ?: audioTask)
            .copy(localAudioTrackPath = localAudioTrackPath)
        val exportedAssets = appContext?.let { context ->
            SettingsManager.getDownloadExportTreeUriSync(context)?.let { treeUri ->
                exportToUserSelectedDirectory(
                    context, outputFile, exportTaskSnapshot, Uri.parse(treeUri),
                )
            }
        }

        val downloadedSponsorSnapshot = sponsorSnapshot.await()
        // 5. 更新状态
        updateWorkerTask(task.id, workToken) {
            it.copy(
                status = DownloadStatus.COMPLETED, 
                progress = 1f,
                filePath = outputFile.absolutePath,
                localAudioTrackPath = localAudioTrackPath,
                exportedFileUri = exportedAssets?.mediaUri,
                exportedAsSplitArchive = exportedAssets?.isSplitArchive == true,
                exportedSubtitleUris = exportedAssets?.subtitleUris.orEmpty(),
                fileSize = totalOutputSize,
                localDanmakuSegmentPaths = localDanmakuSegmentPaths,
                localDanmakuMetadataPath = localDanmakuMetadataPath,
                sponsorSnapshot = downloadedSponsorSnapshot ?: it.sponsorSnapshot,
            ) 
        }
        val completed = _tasks.value[task.id]?.takeIf {
            it.workToken == workToken && it.status == DownloadStatus.COMPLETED
        }
        if (completed != null) {
            onStage(DownloadStage.COMPLETE)
            videoFile.delete()
            audioFile.delete()
            downloadSourceFile(videoFile).delete()
            downloadSourceFile(audioFile).delete()
            com.android.purebilibili.core.events.BrandSuccessEvents.downloadCompleted(
                taskId = completed.id,
                createdAt = completed.createdAt,
                title = completed.title
            )
        } else if (exportedAssets != null) {
            appContext?.let { context ->
                deleteExportedFile(context, exportedAssets.mediaUri)
                exportedAssets.subtitleUris.forEach { deleteExportedFile(context, it) }
            }
        }
        scheduleNextQueuedDownload()
        
        com.android.purebilibili.core.util.Logger.d("DownloadManager", "✅ Download completed: ${task.title} (AudioOnly: ${task.isAudioOnly})")
    }
    
    private suspend fun downloadAndVerifyTrack(task: DownloadTask, kind: DownloadAssetKind, file: File) {
        val context = currentCoroutineContext()
        val checkActive = {
            context.ensureActive()
            ensureTaskCanRun(task.id, task.workToken)
        }
        checkActive()
        val saved = task.assetState(kind)
        val local = if (saved?.sha256 != null && file.isFile) {
            try {
                val sha256 = verifyDownloadTrackDigest(file, kind, saved.totalBytes, saved.sha256, checkActive)
                VerifiedDownloadTrack(saved.totalBytes, saved.segmentCount, sha256)
            } catch (error: DownloadTrackIntegrityException) {
                rejectDownloadedTrack(task, kind, file, error)
                null
            }
        } else null

        val verified = try {
            local ?: downloadFileWithUrlRefresh(task, kind, file) { downloadedBytes, totalBytes ->
                val progress = downloadedBytes.toFloat() / totalBytes.toFloat()
                updateTaskInMemory(task.id) {
                    if (it.workToken != task.workToken || !isDownloadTaskActive(it)) it
                    else it.withTrackProgress(kind, progress).withAssetState(
                        buildDownloadAssetProgressState(kind, file, downloadedBytes, totalBytes)
                    )
                }
            }
        } catch (error: DownloadTrackIntegrityException) {
            updateWorkerTask(task.id, task.workToken) {
                it.withAssetState(DownloadAssetState(kind, DownloadAssetStatus.FAILED, errorMessage = error.message))
            }
            throw error
        }
        checkActive()
        updateWorkerTask(task.id, task.workToken) {
            it.withTrackProgress(kind, 1f).withAssetState(
                DownloadAssetState(
                    kind = kind,
                    status = DownloadAssetStatus.COMPLETED,
                    totalBytes = verified.totalBytes,
                    downloadedBytes = verified.totalBytes,
                    filePath = file.absolutePath,
                    segmentCount = verified.segmentCount,
                    sha256 = verified.sha256,
                )
            )
        }
    }

    private fun DownloadTask.withTrackProgress(kind: DownloadAssetKind, fraction: Float): DownloadTask =
        if (kind == DownloadAssetKind.VIDEO) {
            copy(videoProgress = fraction, progress = (fraction + audioProgress) / 2)
        } else {
            copy(audioProgress = fraction, progress = if (isAudioOnly) fraction else (videoProgress + fraction) / 2)
        }

    private suspend fun rejectDownloadedTrack(
        task: DownloadTask,
        kind: DownloadAssetKind,
        file: File,
        error: DownloadTrackIntegrityException,
    ) {
        currentCoroutineContext().ensureActive()
        ensureTaskCanRun(task.id, task.workToken)
        DownloadTelemetry().record(DownloadStage.TRACK_INTEGRITY, DownloadOutcome.FAILED, error)
        assetDownloader.discardTrackFiles(file)
        updateWorkerTask(task.id, task.workToken) {
            it.withTrackProgress(kind, 0f).withAssetState(DownloadAssetState(kind))
        }
    }

    private suspend fun downloadVerifiedCandidate(
        url: String,
        file: File,
        task: DownloadTask,
        kind: DownloadAssetKind,
        onProgress: (Long, Long) -> Unit,
    ): VerifiedDownloadTrack {
        val context = currentCoroutineContext()
        suspend fun verify(result: HttpDownloadAssetResult): VerifiedDownloadTrack = try {
            requireReadableDownloadTrack(file, kind)
            val sha256 = verifyDownloadTrackDigest(file, kind, result.downloadedBytes, expectedSha256 = null) {
                context.ensureActive()
                ensureTaskCanRun(task.id, task.workToken)
            }
            VerifiedDownloadTrack(result.downloadedBytes, result.segmentCount, sha256)
        } catch (error: DownloadTrackIntegrityException) {
            rejectDownloadedTrack(task, kind, file, error)
            throw error
        }

        val result = downloadFile(url, file, task, onProgress)
        return try {
            verify(result)
        } catch (error: DownloadTrackIntegrityException) {
            // 旧任务的本地成品可能只核对过长度，清理后从相同地址完整下载一次。
            if (!result.reusedCompletedFile) throw error
            verify(downloadFile(url, file, task, onProgress))
        }
    }

    /**
     * 单线程下载单个文件，支持基于已有临时文件的续传。
     */
    private suspend fun downloadFile(
        url: String, 
        file: File, 
        task: DownloadTask,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): HttpDownloadAssetResult = withContext(Dispatchers.IO) {
        ensureTaskCanRun(task.id, task.workToken)
        val progressGate = DownloadProgressUpdateGate()
        assetDownloader.download(
            request = HttpDownloadAssetRequest(
                url = url,
                outputFile = file,
                headers = buildBilibiliDownloadHeaders()
            ),
            ensureActive = { ensureTaskCanRun(task.id, task.workToken) },
            onProgress = { downloadedBytes, totalBytes ->
                if (totalBytes > 0L) {
                    progressGate.emit(downloadedBytes, totalBytes, onProgress)
                }
            }
        )
    }

    /**
     * 应用设置里的「播放 CDN 偏好」。
     *
     * 常规线路沿用下载地址的改写策略，Akamai 从当前轨道的原始主备地址中选择。
     */
    private suspend fun applyCdnPreference(url: String, backups: List<String>): String {
        if (url.isBlank()) return url
        val candidates = (listOf(url) + backups).filter { it.isNotBlank() }
        val ctx = appContext ?: return com.android.purebilibili.feature.plugin.selectPlaybackCdnUrl(
            candidates,
            PlaybackCdnPreference.AUTO,
        )
        return try {
            val stored = SettingsManager.getPlaybackCdnPreference(ctx).first()
            val preference = PlaybackCdnPreference.fromStorageValue(stored)
            val measured = if (preference == PlaybackCdnPreference.AUTO) {
                com.android.purebilibili.feature.plugin.CdnSpeedTest.recommendedPreference()
            } else {
                null
            }
            com.android.purebilibili.feature.plugin.selectPlaybackCdnUrl(
                urls = candidates,
                preference = preference,
                measuredPreference = measured,
            )
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            preferredBiliMediaUrl(url, backups)
        }
    }

    private suspend fun downloadFileWithUrlRefresh(
        task: DownloadTask,
        kind: DownloadAssetKind,
        file: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): VerifiedDownloadTrack {
        val isVideoStream = kind == DownloadAssetKind.VIDEO
        val telemetry = DownloadTelemetry()
        val attempted = mutableSetOf<String>()
        var lastError: Exception? = null
        var retryableError: Exception? = null
        var integrityError: DownloadTrackIntegrityException? = null
        var activeTask = task
        var switchedCdn = false
        var needsFreshUrl = false

        try {
            for (round in 0..1) {
                val primary = if (isVideoStream) activeTask.videoUrl else activeTask.audioUrl
                val backups = if (isVideoStream) activeTask.videoBackupUrls else activeTask.audioBackupUrls
                val candidates = downloadCdnCandidates(applyCdnPreference(primary, backups), primary, backups)
                    .withIndex()
                    .filterNot { it.value in attempted }
                    .take(MAX_DOWNLOAD_CDN_CANDIDATES)

                for ((index, url) in candidates) {
                    currentCoroutineContext().ensureActive()
                    ensureTaskCanRun(task.id, task.workToken)
                    attempted.add(url)
                    if (index > 0) switchedCdn = true
                    try {
                        val result = downloadVerifiedCandidate(url, file, task, kind, onProgress)
                        if (switchedCdn) {
                            val outcome = if (index > 0) DownloadOutcome.COMPLETED else DownloadOutcome.FAILED
                            telemetry.record(
                                DownloadStage.CDN_FALLBACK, outcome,
                                error = lastError.takeIf { outcome == DownloadOutcome.FAILED },
                            )
                        }
                        return result
                    } catch (error: Exception) {
                        if (!shouldSwitchDownloadCdn(error)) throw error
                        lastError = error
                        if (error is DownloadTrackIntegrityException) integrityError = error
                        if (isRetryableDownloadFailure(error)) {
                            retryableError = error
                        } else {
                            needsFreshUrl = true
                        }
                    }
                }

                if (round == 0) {
                    // 旧任务未保存备用地址，刷新一次即可取得当前轨道的线路。
                    if (candidates.isNotEmpty() && backups.isNotEmpty() && !needsFreshUrl) break
                    currentCoroutineContext().ensureActive()
                    ensureTaskCanRun(task.id, task.workToken)
                    activeTask = refreshTaskDownloadUrls(activeTask, isVideoStream)
                }
            }
            throw retryableError ?: integrityError ?: lastError
                ?: DownloadStreamUnavailableException(if (isVideoStream) localizedString(R.string.w13_dl_video_url_empty, "视频地址为空") else localizedString(R.string.w13_dl_audio_url_empty, "音频地址为空"))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (switchedCdn) telemetry.record(DownloadStage.CDN_FALLBACK, DownloadOutcome.FAILED, error)
            throw error
        }
    }
    
    private fun getTaskDir(taskId: String): File {
        val task = _tasks.value[taskId]
        val externalRoot = appContext?.let(::safeExternalFilesRoot)
        val appScopedRoot = externalRoot?.absolutePath
        val legacyCustomPath = if (appScopedRoot != null) {
            sanitizeLegacyCustomPath(task?.customSaveDir, appScopedRoot)
        } else {
            null
        }

        val dir = legacyCustomPath?.let { File(it) } ?: getDownloadDir()
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun getVideoFile(taskId: String) = File(getTaskDir(taskId), "${taskId}_video.m4s")
    private fun getAudioFile(taskId: String) = File(getTaskDir(taskId), "${taskId}_audio.m4s")
    private fun getSplitAudioTrackFile(taskId: String) = File(getTaskDir(taskId), "${taskId}_audio_track.m4a")
    private fun getOutputFile(taskId: String): File {
        val task = _tasks.value[taskId]
        val extension = if (task?.isAudioOnly == true) "m4a" else "mp4"
        return File(getTaskDir(taskId), "${taskId}.$extension")
    }
    private fun getCoverFile(taskId: String) = File(getTaskDir(taskId), "${taskId}_cover.jpg")
    
    /**
     * 🖼️ [新增] 下载封面图片
     */
    private suspend fun downloadCoverImage(coverUrl: String, file: File) = withContext(Dispatchers.IO) {
        val url = coverUrl.let {
            if (it.startsWith("http://")) it.replace("http://", "https://") else it
        }
        
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Referer", "https://www.bilibili.com")
            .build()
        
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("HTTP ${response.code}")
            FileOutputStream(file).use { output -> response.body.byteStream().copyTo(output) }
        }
    }
    
    /** Once a control action changes memory, finish its persistence and scheduling together. */
    private suspend fun <T> withTaskControl(action: suspend () -> T): T =
        taskControlMutex.withLock {
            withContext(Dispatchers.IO + NonCancellable) { action() }
        }

    private suspend fun updateTask(
        taskId: String,
        update: (DownloadTask) -> DownloadTask
    ): Unit = withContext(NonCancellable) {
        if (updateTaskInMemory(taskId, checkPersistence = true, update = update)) saveTasks()
    }

    /** Callback-safe: progress updates never serialize or access the task file. */
    private fun updateTaskInMemory(
        taskId: String,
        checkPersistence: Boolean = false,
        update: (DownloadTask) -> DownloadTask
    ): Boolean {
        var shouldPersist = false
        _tasks.update { tasks ->
            val current = tasks[taskId] ?: return false
            val updated = sanitizeDownloadTask(update(current))
            shouldPersist = checkPersistence && shouldPersistDownloadTaskUpdate(current, updated)
            if (updated == current) tasks else tasks + (taskId to updated)
        }
        return shouldPersist
    }

    private suspend fun updateAssetState(
        taskId: String,
        kind: DownloadAssetKind,
        update: (DownloadAssetState) -> DownloadAssetState
    ) {
        updateTask(taskId) { task ->
            val current = task.assetState(kind) ?: DownloadAssetState(kind = kind)
            task.withAssetState(update(current))
        }
    }

    private fun buildDownloadAssetProgressState(
        kind: DownloadAssetKind,
        file: File,
        downloadedBytes: Long,
        totalBytes: Long
    ): DownloadAssetState {
        val partFile = File(file.parentFile, "${file.name}.part")
        return DownloadAssetState(
            kind = kind,
            status = DownloadAssetStatus.DOWNLOADING,
            totalBytes = totalBytes.coerceAtLeast(downloadedBytes),
            downloadedBytes = downloadedBytes.coerceAtLeast(0L),
            filePath = file.absolutePath,
            tempPath = partFile.absolutePath
        )
    }

    private suspend fun refreshTaskDownloadUrls(
        task: DownloadTask,
        isVideoStream: Boolean? = null,
    ): DownloadTask {
        val telemetry = DownloadTelemetry()
        return try {
            val requestedQuality = task.quality.takeIf { it > 0 } ?: 64
            val episodeId = task.pgcEpisodeId.takeIf { it > 0L }
                ?: task.bvid.takeIf { it.startsWith("ep") }?.substring(2)?.toLongOrNull()
            val dash = if (episodeId != null) {
                BangumiRepository.getBangumiPlayUrl(
                    epId = episodeId,
                    qn = requestedQuality,
                    cid = task.cid,
                    bvid = task.bvid.takeIf { it.startsWith("BV", ignoreCase = true) },
                    seasonId = task.pgcSeasonId.takeIf { it > 0L },
                    aid = task.aid,
                    isCourse = task.isCourse,
                ).getOrThrow().takeUnless { it.isDrm || it.isPreview }?.dash
            } else if (requestedQuality == 129) {
                VideoRepository.getPlayUrlData(task.bvid, task.cid, requestedQuality, retainOriginalUrls = true)?.dash
            } else {
                VideoRepository.getPlayUrlDataForDownload(task.bvid, task.cid, requestedQuality)?.dash
            }
            if (dash == null) {
                telemetry.record(DownloadStage.STREAM_REFRESH, DownloadOutcome.FAILED, unavailable = true)
                return task
            }
            val video = if (isVideoStream != false && !task.isAudioOnly) {
                val paths = (listOf(task.videoUrl) + task.videoBackupUrls).mapNotNull(::biliMediaResourcePath)
                val exactTracks = dash.video.filter { it.id == task.quality && it.getValidUrl().isNotBlank() }
                exactTracks.firstOrNull {
                    (listOf(it.getValidUrl()) + it.downloadBackupUrls()).any { url ->
                        biliMediaResourcePath(url)?.let(paths::contains) == true
                    }
                } ?: dash.copy(video = exactTracks).getBestVideo(task.quality)
            } else null
            val audio = if (isVideoStream != true) {
                val paths = (listOf(task.audioUrl) + task.audioBackupUrls).mapNotNull(::biliMediaResourcePath)
                dash.allDownloadAudioTracks().firstOrNull {
                    it.getValidUrl().isNotBlank() &&
                        (listOf(it.getValidUrl()) + it.downloadBackupUrls()).any { url ->
                            biliMediaResourcePath(url)?.let(paths::contains) == true
                        }
                } ?: dash.getBestAudio()
            } else null
            val refreshedTask = task.copy(
                videoUrl = video?.getValidUrl() ?: task.videoUrl,
                audioUrl = audio?.getValidUrl() ?: task.audioUrl,
                videoBackupUrls = video?.downloadBackupUrls() ?: task.videoBackupUrls,
                audioBackupUrls = audio?.downloadBackupUrls() ?: task.audioBackupUrls,
                urlsRefreshedAt = if (audio != null && (task.isAudioOnly || video != null)) {
                    System.currentTimeMillis()
                } else task.urlsRefreshedAt,
            )
            if (refreshedTask != task) {
                updateWorkerTask(task.id, task.workToken) {
                    it.copy(
                        videoUrl = refreshedTask.videoUrl,
                        audioUrl = refreshedTask.audioUrl,
                        videoBackupUrls = refreshedTask.videoBackupUrls,
                        audioBackupUrls = refreshedTask.audioBackupUrls,
                        urlsRefreshedAt = refreshedTask.urlsRefreshedAt,
                    )
                }
            }
            val resolved = video != null || audio != null
            telemetry.record(
                DownloadStage.STREAM_REFRESH,
                if (resolved) DownloadOutcome.COMPLETED else DownloadOutcome.FAILED,
                unavailable = !resolved,
            )
            refreshedTask
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            com.android.purebilibili.core.util.Logger.w(
                "DownloadManager",
                "⚠️ Failed to refresh download URLs for task=${task.id}",
                error
            )
            telemetry.record(DownloadStage.STREAM_REFRESH, DownloadOutcome.FAILED, error)
            task
        }
    }

    private suspend fun enqueueDownload(taskId: String): Boolean {
        val context = checkNotNull(appContext)
        val workToken = UUID.randomUUID().toString()
        updateTask(taskId) { current ->
            if (current.status == DownloadStatus.QUEUED && !current.isWaitingForRetry) {
                current.copy(status = DownloadStatus.PENDING, errorMessage = null, workToken = workToken)
            } else current
        }
        if (!ownsActiveWork(taskId, workToken)) return false
        val telemetry = DownloadTelemetry()
        return try {
            DownloadWorker.enqueue(context, taskId, workToken)
            telemetry.record(DownloadStage.SCHEDULING, DownloadOutcome.ACCEPTED)
            true
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            updateWorkerTask(taskId, workToken) {
                it.copy(status = DownloadStatus.FAILED, errorMessage = localizedString(R.string.w13_dl_schedule_failed_fmt, localizedString(R.string.w13_dl_schedule_failed_fmt, "无法调度下载：${error.message.orEmpty()}", error.message.orEmpty()), error.message.orEmpty()))
            }
            telemetry.record(DownloadStage.SCHEDULING, DownloadOutcome.FAILED, error)
            false
        }
    }

    private suspend fun scheduleNextQueuedDownload() = withContext(Dispatchers.IO + NonCancellable) {
        schedulingMutex.withLock {
            while (true) {
                val maxConcurrent = appContext
                    ?.let { SettingsManager.getDownloadMaxConcurrentSync(it) }
                    ?: DEFAULT_MAX_CONCURRENT_DOWNLOADS
                val next = resolveNextQueuedDownloadTaskIds(
                    tasks = _tasks.value.values,
                    maxConcurrent = maxConcurrent,
                )
                if (next.isEmpty()) break
                var deferred = false
                for (taskId in next) if (!enqueueDownload(taskId)) deferred = true
                if (!deferred) break
            }
        }
    }

    private fun ensureTaskCanRun(taskId: String, workToken: String?) {
        if (!ownsActiveWork(taskId, workToken)) throw CancellationException(localizedString(R.string.w13_dl_task_stopped_fmt, "下载任务已停止：$taskId", taskId))
    }

    private fun loadTasks() {
        try {
            val file = tasksFile ?: return
            val atomicFile = AtomicFile(file)
            // 旧备份也交给原子读取恢复，避免主文件缺失时丢掉可恢复的任务。
            if (file.exists() || File(file.path + ".bak").exists()) {
                val content = atomicFile.openRead().bufferedReader().use { it.readText() }
                val list = json.decodeFromString<List<DownloadTask>>(content)
                _tasks.value = list
                    .map(::normalizeRestoredDownloadTask)
                    .associateBy { it.id }
            }
        } catch (e: Exception) {
            com.android.purebilibili.core.util.Logger.e("DownloadManager", "Failed to load tasks", e)
        }
    }
    
    private suspend fun saveTasks(): Boolean = withContext(Dispatchers.IO + NonCancellable) {
        persistenceMutex.withLock {
            try {
                val file = tasksFile ?: return@withLock false
                // Read after acquiring the writer lock: queued saves cannot overwrite newer state.
                val snapshot = _tasks.value
                if (snapshot == lastPersistedTasks) return@withLock true
                val content = json.encodeToString(snapshot.values.toList())
                val parent = file.parentFile ?: return@withLock false
                if (!parent.exists()) parent.mkdirs()
                val atomicFile = AtomicFile(file)
                val output = atomicFile.startWrite()
                try {
                    output.write(content.toByteArray(Charsets.UTF_8))
                    atomicFile.finishWrite(output)
                } catch (failure: Throwable) {
                    atomicFile.failWrite(output)
                    throw failure
                }
                lastPersistedTasks = snapshot
                true
            } catch (e: Exception) {
                com.android.purebilibili.core.util.Logger.e("DownloadManager", "Failed to save tasks", e)
                false
            }
        }
    }

    /**
     * 解析下载目录 (已提取为辅助方法)
     */
    private fun resolveDownloadDir(context: Context, customPath: String?): File {
        return try {
            val resolvedDir = resolveManagedDownloadDirectory(
                filesDir = context.filesDir,
                externalFilesRoot = safeExternalFilesRoot(context),
                customPath = customPath
            )
            if (customPath.isNullOrBlank()) {
                com.android.purebilibili.core.util.Logger.d(
                    "DownloadManager",
                    "✅ Resolved managed dir: ${resolvedDir.absolutePath}"
                )
            } else if (resolvedDir.absolutePath == customPath) {
                com.android.purebilibili.core.util.Logger.d(
                    "DownloadManager",
                    "✅ Resolved custom dir: ${resolvedDir.absolutePath}"
                )
            } else {
                com.android.purebilibili.core.util.Logger.w(
                    "DownloadManager",
                    "⚠️ Custom path unavailable/writable, using fallback: $customPath -> ${resolvedDir.absolutePath}"
                )
            }
            resolvedDir
        } catch (e: Exception) {
            com.android.purebilibili.core.util.Logger.e("DownloadManager", "❌ Failed to resolve custom path: $customPath", e)
            File(context.filesDir, "downloads").apply { mkdirs() }
        }
    }
    
    /**
     * 🖼️ [新增] 保存图片到相册
     */
    suspend fun saveImageToGallery(context: Context, url: String, title: String): Boolean = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var insertedUri: Uri? = null
        var published = false
        try {
            val request = Request.Builder()
                .url(url.replace("http://", "https://"))
                .build()

            val bytes = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw java.io.IOException("HTTP ${response.code}")
                }
                response.body.bytes()
            }

            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "$title.jpg")
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BiliPai")
                }
            }

            val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false
            insertedUri = uri

            val outputStream = resolver.openOutputStream(uri)
                ?: throw java.io.IOException("Unable to open MediaStore output stream")
            outputStream.use { output ->
                output.write(bytes)
            }

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                values.clear()
                values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            published = true
            return@withContext true
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            com.android.purebilibili.core.util.Logger.e("DownloadManager", "Failed to save image", e)
            return@withContext false
        } finally {
            if (!published && insertedUri != null) {
                runCatching { resolver.delete(insertedUri, null, null) }
            }
        }
    }

    private fun deleteExportedFile(context: Context, exportedUri: String) {
        runCatching {
            DocumentFile.fromSingleUri(context, Uri.parse(exportedUri))?.delete()
        }.onFailure { e ->
            com.android.purebilibili.core.util.Logger.w(
                "DownloadManager",
                "⚠️ Failed to delete exported file: $exportedUri",
                e
            )
        }
    }

    private data class ExportedSafAssets(
        val mediaUri: String,
        val isSplitArchive: Boolean,
        val subtitleUris: List<String>,
        val subtitlesComplete: Boolean,
    )

    private fun findOrCreateSafDirectory(parent: DocumentFile, directoryName: String): DocumentFile {
        val existing = parent.findFile(directoryName)
        if (existing != null) {
            if (existing.isDirectory) return existing
            throw IOException("A file named '$directoryName' already exists where an export folder is needed")
        }
        return parent.createDirectory(directoryName)
            ?: parent.findFile(directoryName)?.takeIf { it.isDirectory }
            ?: throw IOException("Unable to create export folder '$directoryName'")
    }

    private fun resolveSafTargetDirectory(
        treeDoc: DocumentFile,
        task: DownloadTask
    ): DocumentFile {
        var target = treeDoc
        resolveExportAuthorFolderName(task)?.let { authorFolderName ->
            target = findOrCreateSafDirectory(target, authorFolderName)
        }
        resolveExportSubfolderName(task)?.let { groupFolderName ->
            target = findOrCreateSafDirectory(target, groupFolderName)
        }
        return target
    }

    private suspend fun syncExportedSubtitles(
        context: Context,
        task: DownloadTask,
        missingOnly: Boolean,
    ): Boolean = withContext(NonCancellable) {
        if (_tasks.value[task.id] == null) return@withContext false
        try {
            val exportedMediaUri = task.exportedFileUri?.takeIf { task.hasCompleteExport } ?: return@withContext false
            if (isExportClaimedByAnotherTask(task.id, exportedMediaUri)) return@withContext false
            val mediaUri = Uri.parse(exportedMediaUri)
            val media = DocumentFile.fromSingleUri(context, mediaUri) ?: return@withContext false
            val mediaName = media.name ?: return@withContext false
            val targetDir = resolveExportedMediaDirectory(context, task, mediaUri) ?: return@withContext false
            val previousUris = task.exportedSubtitleUris
            exportPublishMutex.withLock subtitleExport@{
                val subtitles = exportSubtitlesToDirectory(
                    context,
                    targetDir,
                    mediaName.substringBeforeLast('.'),
                    task,
                    missingOnly,
                    reuseOwnedFiles = true,
                ) ?: return@subtitleExport false
                val nextUris = subtitles.uris
                if (_tasks.value[task.id] == null) {
                    subtitles.rollback()
                    return@subtitleExport false
                }
                if (nextUris != previousUris) {
                    val updated = updateTaskInMemory(task.id, checkPersistence = true) {
                        it.copy(exportedSubtitleUris = nextUris)
                    }
                    if (!updated || !saveTasks()) {
                        if (updated) updateTaskInMemory(task.id) { it.copy(exportedSubtitleUris = previousUris) }
                        subtitles.rollback()
                        return@subtitleExport false
                    }
                }
                subtitles.commit()
                deleteSupersededSubtitleExports(context, task.id, previousUris, nextUris)
                true
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            com.android.purebilibili.core.util.Logger.w("DownloadManager", "Failed to sync exported subtitles", error)
            false
        }
    }

    private fun resolveExportedMediaDirectory(context: Context, task: DownloadTask, mediaUri: Uri): DocumentFile? {
        if (!DocumentsContract.isTreeUri(mediaUri)) return null
        // The media URI retains the original tree grant even after the export setting changes.
        val root = DocumentFile.fromTreeUri(context, mediaUri) ?: return null
        val rootChildren = root.listFiles()
        if (rootChildren.any { it.uri == mediaUri }) return root
        val groupName = resolveExportSubfolderName(task)
        val directories = rootChildren.filter { it.isDirectory }
        val authorName = resolveExportAuthorFolderName(task)
        val author = directories.firstOrNull { it.name == authorName }
        if (author != null && groupName != null) {
            val authorGroup = author.findFile(groupName)?.takeIf { it.isDirectory }
            if (authorGroup?.listFiles()?.any { it.uri == mediaUri } == true) return authorGroup
        }
        val group = directories.firstOrNull { it.name == groupName }
        if (group?.listFiles()?.any { it.uri == mediaUri } == true) return group

        // Single-level exports include standalone videos and older collections.
        val existingSubfolder = directories.firstOrNull { directory ->
            directory !== group && directory.listFiles().any { it.uri == mediaUri }
        }
        if (existingSubfolder != null) return existingSubfolder

        val path = DocumentsContract.findDocumentPath(context.contentResolver, mediaUri)?.path ?: return null
        if (path.size < 2 || path.first() != DocumentsContract.getTreeDocumentId(mediaUri)) return null
        var directory = root
        for (documentId in path.subList(1, path.lastIndex)) {
            directory = directory.listFiles().firstOrNull {
                it.isDirectory && DocumentsContract.getDocumentId(it.uri) == documentId
            } ?: return null
        }
        return directory.takeIf { it.listFiles().any { file -> file.uri == mediaUri } }
    }

    private fun deleteSupersededSubtitleExports(
        context: Context,
        taskId: String,
        previous: List<String>,
        current: List<String>,
    ) {
        val currentUris = current.toSet()
        previous.forEach { if (it !in currentUris && !isExportClaimedByAnotherTask(taskId, it)) deleteExportedFile(context, it) }
    }

    private suspend fun exportToUserSelectedDirectory(
        context: Context,
        sourceFile: File,
        task: DownloadTask,
        treeUri: Uri,
    ): ExportedSafAssets? {
        val exportContext = currentCoroutineContext()
        val telemetry = DownloadTelemetry()
        return runCatching {
            val splitAudioFile = task.localAudioTrackPath?.let { path ->
                File(path).takeIf { it.isFile && it.length() > 0L }
                    ?: throw IOException(localizedString(R.string.w13_dl_export_audio_missing, "分轨音频文件缺失，无法导出"))
            }
            val treeDoc = DocumentFile.fromTreeUri(context, treeUri)
                ?: throw IOException(localizedString(R.string.w13_dl_export_dir_unavailable, "导出目录不可用"))
            val targetDir = exportPublishMutex.withLock { resolveSafTargetDirectory(treeDoc, task) }
            val (extension, mimeType) = when {
                splitAudioFile != null -> "zip" to "application/zip"
                task.isAudioOnly -> "m4a" to "audio/mp4"
                else -> "mp4" to "video/mp4"
            }
            val baseName = buildStructuredExportBaseName(task)
            suspend fun writeMedia(target: DocumentFile) {
                if (splitAudioFile == null) {
                    copyToSafExport(context, sourceFile, target)
                } else {
                    val output = context.contentResolver.openOutputStream(target.uri, "w")
                        ?: throw IOException(localizedString(R.string.w13_dl_export_open_failed, "无法打开导出文件"))
                    writeSplitDownloadArchive(sourceFile, splitAudioFile, output) { exportContext.ensureActive() }
                }
            }
            val temporary = targetDir.createFile(mimeType, ".${UUID.randomUUID()}.$extension")
                ?: throw IOException(localizedString(R.string.w13_dl_export_create_failed, "无法创建导出文件"))
            var media = temporary
            var complete = false
            try {
                writeMedia(temporary)
                exportContext.ensureActive()
                exportPublishMutex.withLock {
                    val displayName = findAvailableExportName(targetDir, "$baseName.$extension")
                    if (!temporary.renameTo(displayName)) {
                        media = targetDir.createFile(mimeType, displayName)
                            ?: throw IOException(localizedString(R.string.w13_dl_export_publish_failed, "无法发布导出文件"))
                    }
                }
                if (media !== temporary) writeMedia(media)
                exportContext.ensureActive()

                val subtitles = if (task.localSubtitleManifestPath != null) {
                    val actualBaseName = media.name?.substringBeforeLast('.') ?: throw IOException(localizedString(R.string.w13_dl_export_read_name_failed, "无法读取导出文件名"))
                    exportPublishMutex.withLock {
                        exportSubtitlesToDirectory(
                            context, targetDir, actualBaseName, task, missingOnly = false, reuseOwnedFiles = false,
                        )
                    }
                } else {
                    null
                }
                subtitles?.commit()
                complete = true
                ExportedSafAssets(
                    mediaUri = media.uri.toString(),
                    isSplitArchive = splitAudioFile != null,
                    subtitleUris = subtitles?.uris.orEmpty(),
                    subtitlesComplete = subtitles != null || task.localSubtitleManifestPath == null,
                )
            } finally {
                if (!complete) media.delete()
                if (media !== temporary) temporary.delete()
            }
        }.onSuccess { assets ->
            telemetry.record(
                DownloadStage.EXPORT,
                if (assets.subtitlesComplete) DownloadOutcome.COMPLETED else DownloadOutcome.FAILED,
            )
        }.onFailure { error ->
            if (error is CancellationException) throw error
            telemetry.record(DownloadStage.EXPORT, DownloadOutcome.FAILED, error)
            com.android.purebilibili.core.util.Logger.w("DownloadManager", "Failed to export to SAF directory", error)
        }.getOrNull()
    }

    private suspend fun copyToSafExport(context: Context, source: File, target: DocumentFile) {
        val exportContext = currentCoroutineContext()
        source.inputStream().use { input ->
            val stream = context.contentResolver.openOutputStream(target.uri, "w")
                ?: throw IOException(localizedString(R.string.w13_dl_export_open_failed, "无法打开导出文件"))
            stream.use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    exportContext.ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                }
            }
        }
    }

    private fun findAvailableExportName(targetDir: DocumentFile, displayName: String): String {
        var name = displayName
        var suffix = 2
        while (targetDir.findFile(name) != null) {
            name = appendExportNameSuffix(displayName, suffix++)
        }
        return name
    }

    private fun appendExportNameSuffix(displayName: String, suffix: Int): String =
        "${displayName.substringBeforeLast('.')} ($suffix).${displayName.substringAfterLast('.')}"

    private class SafSubtitleWrite(
        val document: DocumentFile,
        private val previous: DocumentFile?,
        private val displayName: String,
    ) {
        fun commit() {
            previous?.delete()
        }

        fun rollback() {
            document.delete()
            if (previous != null && !previous.renameTo(displayName)) {
                com.android.purebilibili.core.util.Logger.w("DownloadManager", "Failed to restore subtitle: $displayName")
            }
        }
    }

    private data class ExportedSubtitles(val uris: List<String>, val writes: List<SafSubtitleWrite>) {
        fun commit() = writes.forEach { it.commit() }
        fun rollback() = writes.asReversed().forEach { it.rollback() }
    }

    private suspend fun exportSubtitlesToDirectory(
        context: Context,
        targetDir: DocumentFile,
        baseName: String,
        task: DownloadTask,
        missingOnly: Boolean,
        reuseOwnedFiles: Boolean,
    ): ExportedSubtitles? {
        val exportContext = currentCoroutineContext()
        val localSource = DownloadSubtitleAssetService.readLocalSource(task)
        if (localSource.tracks.size != task.localSubtitlePaths.size || localSource.tracks.isEmpty()) return null
        val uris = mutableListOf<String>()
        val writes = mutableListOf<SafSubtitleWrite>()
        val assignedNames = mutableSetOf<String>()
        val ownedUris = if (reuseOwnedFiles) {
            task.exportedSubtitleUris.filterNot { isExportClaimedByAnotherTask(task.id, it) }.toSet()
        } else {
            emptySet()
        }
        try {
            for (track in localSource.tracks) {
                exportContext.ensureActive()
                val cues = localSource.cuesByTrackKey.getValue(track.trackKey)
                val preferredName = buildSafeSubtitleExportDisplayName(
                    baseName = baseName,
                    languageCode = track.lan,
                    isOnlySubtitle = localSource.tracks.size == 1,
                )
                var name = preferredName
                var suffix = 2
                var previous = targetDir.findFile(name)
                while (name in assignedNames || (previous != null && previous.uri.toString() !in ownedUris)) {
                    name = appendExportNameSuffix(preferredName, suffix++)
                    previous = targetDir.findFile(name)
                }
                assignedNames += name
                if (missingOnly && previous != null && previous.isFile) {
                    uris += previous.uri.toString()
                } else {
                    val content = encodeSubtitleDocument(cues = cues, format = SubtitleDocumentFormat.SRT)
                    val write = writeExportedSubtitle(context, targetDir, name, previous, content)
                    writes += write
                    uris += write.document.uri.toString()
                }
            }
            exportContext.ensureActive()
            return ExportedSubtitles(uris, writes)
        } catch (error: Exception) {
            writes.asReversed().forEach { it.rollback() }
            if (error is CancellationException) throw error
            com.android.purebilibili.core.util.Logger.w("DownloadManager", "Failed to export subtitle files", error)
            return null
        }
    }

    private fun writeExportedSubtitle(
        context: Context,
        targetDir: DocumentFile,
        displayName: String,
        previous: DocumentFile?,
        content: String,
    ): SafSubtitleWrite {
        val writeName = if (previous == null) displayName else ".${UUID.randomUUID()}.srt"
        val document = targetDir.createFile("application/x-subrip", writeName)
            ?: targetDir.createFile("text/plain", writeName)
            ?: throw IOException(localizedString(R.string.w13_dl_export_sub_create_failed, "无法创建导出字幕文件"))
        var previousMoved = false
        try {
            val stream = context.contentResolver.openOutputStream(document.uri, "w")
                ?: throw IOException(localizedString(R.string.w13_dl_export_sub_open_failed, "无法打开导出字幕文件"))
            stream.bufferedWriter().use { it.write(content) }
            if (previous != null) {
                previousMoved = previous.renameTo(".${UUID.randomUUID()}.srt")
                if (!previousMoved) throw IOException(localizedString(R.string.w13_dl_export_sub_backup_failed, "无法备份导出字幕文件"))
            }
            if (document.name != displayName && !document.renameTo(displayName)) {
                throw IOException(localizedString(R.string.w13_dl_export_sub_publish_failed, "无法发布导出字幕文件"))
            }
            return SafSubtitleWrite(document, previous, displayName)
        } catch (error: Exception) {
            SafSubtitleWrite(document, previous.takeIf { previousMoved }, displayName).rollback()
            throw error
        }
    }
}
