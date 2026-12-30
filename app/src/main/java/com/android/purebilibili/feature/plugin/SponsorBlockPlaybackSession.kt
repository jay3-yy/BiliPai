package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.SponsorBlockSessionApi
import com.android.purebilibili.core.plugin.SponsorSegmentDraft
import com.android.purebilibili.core.plugin.SponsorSubmissionOutcome
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.SponsorActionType
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.data.model.response.SponsorBlockMarkerMode
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.repository.SponsorBlockCidReplacement
import com.android.purebilibili.data.repository.SponsorBlockOtherPart
import com.android.purebilibili.data.repository.SponsorBlockPlaybackSegments
import com.android.purebilibili.data.repository.SponsorBlockRepository
import com.android.purebilibili.plugin.sdk.SkipAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

private const val TAG = "SponsorBlockPlaybackSession"

/** A single playback's configuration snapshot, segment cursor, and skip history. */
class SponsorBlockPlaybackSession : SponsorBlockSessionApi {
    private var currentBvid: String = ""
    private var currentCid: Long = 0L
    private var remoteSegments: List<SponsorSegment> = emptyList()
    private var otherParts: List<SponsorBlockOtherPart> = emptyList()
    private var cidReplacementRevision = 0L
    private var segments: List<SponsorSegment> = emptyList()
    private var progressMarkers: List<SponsorProgressMarker> = emptyList()
    private var nextSegmentIndex: Int = 0
    private var activeSegment: SponsorSegment? = null
    private var isCurrentUpWhitelisted: Boolean = false
    private val skippedIds = mutableSetOf<String>()
    private val skippedOnceIds = mutableSetOf<String>()
    private var config = SponsorBlockConfig.default().normalized()

    internal fun updateOfflineSegments(
        config: SponsorBlockConfig,
        segments: List<SponsorSegment>,
    ) {
        this.config = config
        applyResolvedSegments(segments)
    }

    override suspend fun onVideoLoad(bvid: String, cid: Long) {
        currentBvid = bvid
        currentCid = cid
        remoteSegments = emptyList()
        otherParts = emptyList()
        segments = emptyList()
        progressMarkers = emptyList()
        skippedIds.clear()
        skippedOnceIds.clear()
        nextSegmentIndex = 0
        activeSegment = null
        isCurrentUpWhitelisted = false
        lastPositionMs = 0
        lastAutoSkipTime = 0

        val loadedConfig = readConfig()
        val remote = loadRemoteSegments(bvid, cid, loadedConfig)
        val libraryRevision = LocalSponsorStore.revision.value
        val videoContext = LocalSponsorVideoContextCache.get(bvid, cid)
        refreshResolvedSegments(bvid, cid, loadedConfig, remote)
        if (loadedConfig.dataSourceMode != SponsorBlockDataSourceMode.REMOTE_ONLY &&
            (libraryRevision != LocalSponsorStore.revision.value ||
                videoContext != LocalSponsorVideoContextCache.get(bvid, cid))
        ) {
            refreshLocalSegments()
        }
        Logger.d(
            TAG,
            "Loaded ${segments.size} segments (mode=${config.dataSourceMode}) for $bvid/$cid, autoSkip=${config.autoSkip}"
        )
    }

    private suspend fun loadRemoteSegments(
        bvid: String,
        cid: Long,
        config: SponsorBlockConfig,
        refreshAfterMigration: Boolean = false,
    ): SponsorBlockPlaybackSegments {
        if (config.dataSourceMode == SponsorBlockDataSourceMode.LOCAL_ONLY) return SponsorBlockPlaybackSegments()
        return try {
            SponsorBlockRepository.loadPlaybackSegments(
                bvid = bvid,
                cid = cid,
                categories = config.requestedCategories,
                baseUrl = config.serverBaseUrl,
                includeOtherParts = !refreshAfterMigration && config.allowsCidReplacement(),
                refreshAfterMigration = refreshAfterMigration,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (refreshAfterMigration || config.dataSourceMode == SponsorBlockDataSourceMode.REMOTE_ONLY) throw error
            Logger.w(TAG, "Hybrid remote SponsorBlock load failed, falling back to local: ${error.message}")
            SponsorBlockPlaybackSegments()
        }
    }

    private suspend fun refreshResolvedSegments(
        bvid: String,
        cid: Long,
        config: SponsorBlockConfig,
        remote: SponsorBlockPlaybackSegments,
        canApply: (suspend () -> Boolean)? = null,
    ): Boolean {
        val appContext = runCatching { PluginManager.getContext() }.getOrNull()
        val videoContext = LocalSponsorVideoContextCache.get(bvid, cid)
        val upWhitelisted = if (appContext != null && (videoContext?.upMid ?: 0L) > 0L) {
            LocalSponsorStore.isUpWhitelisted(appContext, videoContext!!.upMid)
        } else {
            false
        }
        val localContext = appContext
            ?.takeUnless { config.dataSourceMode == SponsorBlockDataSourceMode.REMOTE_ONLY }
        val filteredRemote = if (localContext != null) {
            LocalSponsorStore.filterSuppressed(localContext, bvid, cid, remote.current)
        } else remote.current
        val local = if (localContext == null) {
            emptyList()
        } else if (filteredRemote.isEmpty()) {
            LocalSponsorDetector.resolveLocalSegments(localContext, bvid, cid, config)
        } else {
            LocalSponsorStore.queryLocalSegments(
                context = localContext,
                bvid = bvid,
                cid = cid,
                upMid = videoContext?.upMid ?: 0L,
                videoDurationSeconds = videoContext?.durationSeconds ?: 0f,
                includeCommunityBackup = false,
            )
        }
        val resolved = resolvePlaybackSponsorSegments(filteredRemote, local, config)

        currentCoroutineContext().ensureActive()
        if (canApply?.invoke() == false || currentBvid != bvid || currentCid != cid) return false
        this.config = config
        this.isCurrentUpWhitelisted = upWhitelisted
        remoteSegments = remote.current
        otherParts = remote.otherParts
        applyResolvedSegments(resolved)
        return true
    }

    private fun applyResolvedSegments(resolved: List<SponsorSegment>) {
        segments = resolved
        progressMarkers = resolveSponsorProgressMarkers(segments, config.markerMode, config.categoryColorHex)
        nextSegmentIndex = findCandidateSegmentIndex(lastPositionMs)
        activeSegment = findManualSegment(lastPositionMs)
    }

    override suspend fun refreshLocalSegments() = refreshSegments(forceRemote = false)

    override suspend fun refreshRemoteSegments() = refreshSegments(forceRemote = true)

    private suspend fun refreshSegments(forceRemote: Boolean) {
        val bvid = currentBvid
        val cid = currentCid
        if (bvid.isBlank()) return
        val replacementRevision = cidReplacementRevision
        val updatedConfig = readConfig()
        val remote = if (!forceRemote && config.dataSourceMode == updatedConfig.dataSourceMode &&
            config.serverBaseUrl == updatedConfig.serverBaseUrl &&
            config.requestedCategories == updatedConfig.requestedCategories &&
            config.allowsCidReplacement() == updatedConfig.allowsCidReplacement()
        ) {
            SponsorBlockPlaybackSegments(remoteSegments, otherParts)
        } else {
            loadRemoteSegments(bvid, cid, updatedConfig)
        }
        refreshResolvedSegments(bvid, cid, updatedConfig, remote) { cidReplacementRevision == replacementRevision }
    }

    internal fun cidReplacementCandidates(info: ViewInfo, playerDurationMs: Long): List<SponsorBlockCidReplacement> =
        if (info.bvid == currentBvid && info.cid == currentCid && otherParts.isNotEmpty()) {
            findSponsorBlockCidReplacements(info, playerDurationMs, otherParts)
        } else emptyList()

    internal suspend fun migrateCidReplacement(
        candidates: List<SponsorBlockCidReplacement>,
        isPlaybackCurrent: () -> Boolean,
    ): Boolean {
        val context = PluginManager.getContext()
        val initialConfig = config
        val bvid = currentBvid
        val cid = currentCid
        val configFlow = sponsorBlockPlaybackConfigFlow(context)
        suspend fun currentConfig(): SponsorBlockConfig? {
            if (!isPlaybackCurrent()) return null
            val latestConfig = configFlow.first()
            return latestConfig?.takeIf {
                isPlaybackCurrent() && it.serverBaseUrl == initialConfig.serverBaseUrl &&
                    it.userId == initialConfig.userId && it.allowsCidReplacement()
            }
        }

        if (!SponsorBlockCidReplacementReporter.report(context, initialConfig, candidates) { currentConfig() != null }) {
            return false
        }
        val latestConfig = currentConfig() ?: return false
        val refreshed = loadRemoteSegments(bvid, cid, latestConfig, refreshAfterMigration = true)
        val applied = refreshResolvedSegments(bvid, cid, latestConfig, refreshed) { currentConfig() == latestConfig }
        if (applied) cidReplacementRevision++
        return applied
    }

    // 记录上次播放位置，用于检测回拉
    private var lastPositionMs: Long = 0
    // 记录上次自动跳过的时间，用于防止跳过后的瞬间回拉误判
    private var lastAutoSkipTime: Long = 0

    override suspend fun onPositionUpdate(positionMs: Long): SkipAction? {
        if (segments.isEmpty()) return SkipAction.None

        // [修复] 检测用户回拉进度条
        // 增加防抖逻辑：如果是自动跳过后的 3 秒内，不进行回拉检测，且不更新 lastPositionMs（防止被异常值污染）
        val isGracePeriod = System.currentTimeMillis() - lastAutoSkipTime < 3000

        if (!isGracePeriod) {
            if (positionMs < lastPositionMs - 2000) {  // 回拉超过2秒
                val nextSkippedIds =
                    resetSkippedSegmentsForSeek(
                        segments = segments,
                        skippedIds = skippedIds.toSet(),
                        seekPositionMs = positionMs
                    )
                skippedIds.clear()
                skippedIds.addAll(nextSkippedIds)
                nextSegmentIndex = findCandidateSegmentIndex(positionMs)
            }
            // 只有在非 Grace Period 才更新 lastPositionMs
            // 这样如果出现跳过后的瞬间 0ms/149ms 异常值，会被忽略，保留上次的高位值
            lastPositionMs = positionMs
        } else {
            // Grace Period 内，如果 positionMs 这是正常的推移（比 lastPositionMs 大），也可以更新
            // 但如果变小了（疑似 glitch），则保持 lastPositionMs 不变
            if (positionMs > lastPositionMs) {
                lastPositionMs = positionMs
            }
        }

        while (nextSegmentIndex < segments.size) {
            val candidate = segments[nextSegmentIndex]
            if (candidate.UUID in skippedIds || candidate.UUID in skippedOnceIds ||
                candidate.isMarkerOnlyType || candidate.duration < config.minimumSegmentDurationSeconds ||
                config.behaviorFor(candidate.category) == SponsorBlockSegmentBehavior.MARKER_ONLY ||
                positionMs >= candidate.endTimeMs
            ) {
                nextSegmentIndex += 1
                continue
            }
            break
        }

        val segment = segments.getOrNull(nextSegmentIndex)
            ?.takeIf { candidate -> positionMs >= candidate.startTimeMs && positionMs < candidate.endTimeMs }
            ?: run {
                activeSegment = null
                return SkipAction.None
        }
        activeSegment = segment
        val behavior = effectiveBehavior(segment)
        if (behavior == SponsorBlockSegmentBehavior.DISABLED ||
            behavior == SponsorBlockSegmentBehavior.MARKER_ONLY || segment.isMarkerOnlyType
        ) {
            consumeActiveSegment(segment.UUID)
            return SkipAction.None
        }

        if (segment.isMuteType) {
            if (behavior == SponsorBlockSegmentBehavior.MANUAL) {
                return SkipAction.ShowButton(
                    skipToMs = segment.endTimeMs,
                    label = localizedString(R.string.w15_sb_skip_cat_fmt, "跳过${segment.categoryName}", segment.categoryName),
                    segmentId = segment.UUID,
                )
            }
            if (behavior == SponsorBlockSegmentBehavior.SKIP_ONCE) skippedOnceIds.add(segment.UUID)
            consumeActiveSegment(segment.UUID)
            return SkipAction.Mute(
                untilMs = segment.endTimeMs,
                reason = localizedString(R.string.w15_sb_muted_cat_fmt, "已静音: ${segment.categoryName}", segment.categoryName),
                segmentId = segment.UUID,
                showToast = config.skipToastEnabled,
            )
        }

        return when (behavior) {
            SponsorBlockSegmentBehavior.AUTOMATIC, SponsorBlockSegmentBehavior.SKIP_ONCE -> {
                val automatic = behavior == SponsorBlockSegmentBehavior.AUTOMATIC
                if (!automatic) skippedOnceIds.add(segment.UUID)
                consumeActiveSegment(segment.UUID)
                if (automatic) {
                    lastAutoSkipTime = System.currentTimeMillis()
                    com.android.purebilibili.core.util.AnalyticsHelper.logSponsorBlockSkip(
                        videoId = segment.UUID,
                        segmentType = segment.categoryName,
                    )
                }
                SkipAction.SkipTo(
                    positionMs = segment.endTimeMs,
                    reason = localizedString(R.string.w15_sb_skipped_cat_fmt, "已跳过: ${segment.categoryName}", segment.categoryName),
                    segmentId = segment.UUID,
                    startMs = segment.startTimeMs,
                    category = segment.category,
                    categoryName = segment.categoryName,
                    showToast = config.skipToastEnabled,
                )
            }
            SponsorBlockSegmentBehavior.MANUAL -> SkipAction.ShowButton(
                skipToMs = segment.endTimeMs,
                label = localizedString(R.string.w15_sb_skip_cat_fmt, "跳过${segment.categoryName}", segment.categoryName),
                segmentId = segment.UUID,
            )
            SponsorBlockSegmentBehavior.MARKER_ONLY, SponsorBlockSegmentBehavior.DISABLED -> SkipAction.None
        }
    }

    override fun onUserSeek(positionMs: Long) {
        val nextSkippedIds =
            resetSkippedSegmentsForSeek(
                segments = segments,
                skippedIds = skippedIds.toSet(),
                seekPositionMs = positionMs
            )
        skippedIds.clear()
        skippedIds.addAll(nextSkippedIds)
        nextSegmentIndex = findCandidateSegmentIndex(positionMs)
        activeSegment = findManualSegment(positionMs)
        lastPositionMs = positionMs
        if (positionMs >= 0L) {
            lastAutoSkipTime = 0L
        }
    }

    private fun consumeActiveSegment(segmentId: String) {
        skippedIds.add(segmentId)
        nextSegmentIndex += 1
        activeSegment = null
    }

    /** 手动跳过时调用，标记片段已跳过 */
    override fun markAsSkipped(segmentId: String): SponsorSegment? {
        val segment = segments.firstOrNull { it.UUID == segmentId } ?: return null
        skippedIds.add(segmentId)
        if (effectiveBehavior(segment) == SponsorBlockSegmentBehavior.SKIP_ONCE) skippedOnceIds.add(segmentId)
        Logger.d(TAG, " 手动跳过完成: $segmentId")
        return segment
    }

    override fun suppressAutoSkipForSession(segmentId: String) {
        if (segmentId.isBlank()) return
        skippedIds.add(segmentId)
        skippedOnceIds.add(segmentId)
        if (activeSegment?.UUID == segmentId) {
            activeSegment = null
        }
    }

    override fun isSkipUndoBannerEnabled(): Boolean = config.skipUndoBannerEnabled

    override fun getProgressMarkers(): List<SponsorProgressMarker> = progressMarkers
    override fun getSegmentInfo(): List<SponsorProgressMarker> =
        resolveSponsorProgressMarkers(segments, SponsorBlockMarkerMode.ALL_SKIPPABLE, config.categoryColorHex, includeWholeVideo = true)
    override fun getSegments(): List<SponsorSegment> = segments
    override fun getActiveSegment(): SponsorSegment? = activeSegment
    override fun isCommunityContributionEnabled(): Boolean =
        when (config.dataSourceMode) {
            SponsorBlockDataSourceMode.LOCAL_ONLY,
            SponsorBlockDataSourceMode.HYBRID -> true
            SponsorBlockDataSourceMode.REMOTE_ONLY -> config.communityContributionEnabled
        }

    override fun isLocalModeOnly(): Boolean =
        config.dataSourceMode == SponsorBlockDataSourceMode.LOCAL_ONLY

    override fun getCommunityServerBaseUrl(): String = config.serverBaseUrl

    /** Sends an optional, explicitly consented community view ping for a remote segment. */
    override suspend fun uploadViewedSegmentIfEnabled(segmentId: String) {
        if (!shouldUploadSponsorBlockView(config) || segmentId.isBlank()) return
        val segment = segments.firstOrNull { it.UUID == segmentId }
        if (segment?.isLocal == true) return
        SponsorBlockRepository.uploadViewedSegment(
            baseUrl = segment?.remoteServerBaseUrl ?: config.serverBaseUrl,
            segmentId = segmentId
        ).onFailure { error ->
            Logger.w(TAG, "空降助手社区跳过记录上传失败: ${error.message}")
        }
    }

    override fun sendsCommunitySubmissions(): Boolean =
        config.dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY && config.communityContributionEnabled

    override fun savesCommunitySubmissionsLocally(): Boolean =
        config.dataSourceMode != SponsorBlockDataSourceMode.REMOTE_ONLY

    override suspend fun submitCommunitySegment(
        bvid: String,
        cid: Long,
        videoDurationSeconds: Float,
        startMs: Long,
        endMs: Long,
        category: String,
        actionType: String,
    ): Result<List<SponsorSegment>> = submitCommunitySegments(
        bvid, cid, videoDurationSeconds, listOf(SponsorSegmentDraft(startMs, endMs, category, actionType)),
    ).map(SponsorSubmissionOutcome::segments)

    override suspend fun submitCommunitySegments(
        bvid: String,
        cid: Long,
        videoDurationSeconds: Float,
        drafts: List<SponsorSegmentDraft>,
    ): Result<SponsorSubmissionOutcome> {
        val submissionConfig = config
        val saveLocally = savesCommunitySubmissionsLocally()
        val sendToServer = sendsCommunitySubmissions()
        if (!saveLocally && !sendToServer) {
            return Result.failure(IllegalStateException(localizedString(R.string.w15_sb_allow_submit_first, "请先在空降助手设置中允许提交社区片段")))
        }

        val durationMs = (videoDurationSeconds * 1000f).toLong()
        if (bvid.isBlank() || drafts.isEmpty() || drafts.any { !isValidSponsorSegmentDraft(it, durationMs) }) {
            return Result.failure(IllegalArgumentException(localizedString(R.string.w15_sb_check_seg_params, "请检查片段时间、类别和动作")))
        }

        val local = if (saveLocally) {
            val context = PluginManager.getContext()
            val video = LocalSponsorVideoContextCache.get(bvid, cid)
            LocalSponsorStore.saveManualSegments(
                context = context,
                bvid = bvid,
                cid = cid,
                videoTitle = video?.title.orEmpty(),
                upMid = video?.upMid ?: 0L,
                upName = video?.upName.orEmpty(),
                drafts = drafts,
            ).map { it.toSponsorSegment(videoDurationSeconds) }
        } else emptyList()

        val remote = if (sendToServer) {
            SponsorBlockRepository.submitSegments(
                baseUrl = submissionConfig.serverBaseUrl,
                bvid = bvid,
                cid = cid,
                userId = submissionConfig.userId,
                videoDurationSeconds = videoDurationSeconds,
                segments = drafts.distinct().map {
                    SponsorBlockRepository.SegmentSubmission(
                        listOf(it.startMs / 1000f, it.endMs / 1000f), it.category, it.actionType,
                    )
                },
            )
        } else null
        val error = remote?.exceptionOrNull()
        if (error is CancellationException) throw error
        if (error != null && !saveLocally) return Result.failure(error)

        val uploaded = remote?.getOrNull()
        if (currentBvid == bvid && currentCid == cid && config.serverBaseUrl == submissionConfig.serverBaseUrl) {
            val posted = uploaded.orEmpty().map { it.copy(remoteServerBaseUrl = submissionConfig.serverBaseUrl) }
            remoteSegments = normalizeSponsorSegments(remoteSegments + posted)
            val shownRemote = segments.filterNot { it.isLocal } + posted
            val shownLocal = segments.filter { it.isLocal } + local
            applyResolvedSegments(resolvePlaybackSponsorSegments(shownRemote, shownLocal, config))
        }

        return Result.success(
            SponsorSubmissionOutcome(
                segments = uploaded ?: local,
                savedLocally = saveLocally,
                submittedRemotely = uploaded != null,
                remoteError = error?.let { it.message ?: localizedString(R.string.w15_sb_server_unreachable, "无法连接社区服务器") },
            )
        )
    }

    override suspend fun voteOnCommunitySegment(segmentId: String, voteType: Int): Result<Unit> {
        if (segmentId.isBlank()) return Result.failure(IllegalArgumentException(localizedString(R.string.w15_sb_invalid_seg_id, "片段标识无效")))
        val segment = segments.firstOrNull { it.UUID == segmentId }
        val context = runCatching { PluginManager.getContext() }.getOrNull()
        if (config.dataSourceMode == SponsorBlockDataSourceMode.LOCAL_ONLY || segment?.isLocal == true) {
            if (context == null || segment == null) {
                return Result.failure(IllegalStateException(localizedString(R.string.w15_sb_local_ctx_unavail, "本地片段不存在或上下文不可用")))
            }
            val videoCtx = LocalSponsorVideoContextCache.get(currentBvid, currentCid)
            if (voteType == 1) {
                LocalSponsorStore.confirmSegment(
                    context = context,
                    bvid = currentBvid,
                    cid = currentCid,
                    videoTitle = videoCtx?.title.orEmpty(),
                    upMid = videoCtx?.upMid ?: 0L,
                    upName = videoCtx?.upName.orEmpty(),
                    segment = segment,
                )
            } else {
                LocalSponsorStore.suppressOrDeleteSegment(
                    context = context,
                    bvid = currentBvid,
                    cid = currentCid,
                    segment = segment,
                )
                skippedIds.add(segmentId)
            }
            return Result.success(Unit)
        }
        return SponsorBlockRepository.voteOnSegment(
            segment?.remoteServerBaseUrl ?: config.serverBaseUrl, config.userId, segmentId, voteType = voteType,
        )
    }

    override suspend fun deleteOrSuppressSegment(segmentId: String): Result<Unit> {
        if (segmentId.isBlank()) return Result.failure(IllegalArgumentException(localizedString(R.string.w15_sb_invalid_seg_id, "片段标识无效")))
        val segment = segments.firstOrNull { it.UUID == segmentId }
            ?: return Result.failure(IllegalStateException(localizedString(R.string.w15_sb_seg_not_found, "未找到该片段")))
        val context = runCatching { PluginManager.getContext() }.getOrNull()
            ?: return Result.failure(IllegalStateException(localizedString(R.string.w15_sb_ctx_unavail, "上下文不可用")))
        LocalSponsorStore.suppressOrDeleteSegment(
            context = context,
            bvid = currentBvid,
            cid = currentCid,
            segment = segment,
        )
        skippedIds.add(segmentId)
        return Result.success(Unit)
    }

    override suspend fun updateLocalSegmentCategory(segmentId: String, category: String): Result<Unit> {
        if (segmentId.isBlank()) return Result.failure(IllegalArgumentException(localizedString(R.string.w15_sb_invalid_seg_id, "片段标识无效")))
        val segment = segments.firstOrNull { it.UUID == segmentId }
            ?: return Result.failure(IllegalStateException(localizedString(R.string.w15_sb_seg_not_found, "未找到该片段")))
        val context = runCatching { PluginManager.getContext() }.getOrNull()
            ?: return Result.failure(IllegalStateException(localizedString(R.string.w15_sb_ctx_unavail, "上下文不可用")))
        if (segment.isLocal) {
            LocalSponsorStore.updateLocalSegmentCategory(context, currentBvid, currentCid, segment, category)
            return Result.success(Unit)
        }
        return SponsorBlockRepository.voteOnSegment(
            baseUrl = segment.remoteServerBaseUrl ?: config.serverBaseUrl,
            userId = config.userId,
            segmentId = segmentId,
            category = category,
        )
    }

    private fun findCandidateSegmentIndex(positionMs: Long): Int {
        val index = segments.indexOfFirst { segment -> positionMs < segment.endTimeMs }
        return if (index >= 0) index else segments.size
    }

    private fun findManualSegment(positionMs: Long): SponsorSegment? = segments.firstOrNull { segment ->
        positionMs >= segment.startTimeMs && positionMs < segment.endTimeMs &&
            segment.UUID !in skippedIds && segment.UUID !in skippedOnceIds && !segment.isMarkerOnlyType &&
            effectiveBehavior(segment) == SponsorBlockSegmentBehavior.MANUAL
    }

    private fun effectiveBehavior(segment: SponsorSegment): SponsorBlockSegmentBehavior {
        val behavior = config.behaviorFor(segment.category)
        if (segment.duration < config.minimumSegmentDurationSeconds && !segment.isMarkerOnlyType) {
            return SponsorBlockSegmentBehavior.MARKER_ONLY
        }
        if (isCurrentUpWhitelisted &&
            (behavior == SponsorBlockSegmentBehavior.AUTOMATIC || behavior == SponsorBlockSegmentBehavior.SKIP_ONCE)
        ) {
            return SponsorBlockSegmentBehavior.MANUAL
        }
        return if ((behavior == SponsorBlockSegmentBehavior.AUTOMATIC || behavior == SponsorBlockSegmentBehavior.SKIP_ONCE) &&
            segment.isLocal && segment.locked == 0 && segment.confidence < 0.85f && config.localLowConfidenceManualOnly
        ) SponsorBlockSegmentBehavior.MANUAL else behavior
    }

    override fun onVideoEnd() {
        currentBvid = ""
        currentCid = 0L
        remoteSegments = emptyList()
        otherParts = emptyList()
        segments = emptyList()
        progressMarkers = emptyList()
        skippedIds.clear()
        skippedOnceIds.clear()
        lastPositionMs = 0
        nextSegmentIndex = 0
        activeSegment = null
        isCurrentUpWhitelisted = false
    }

    private suspend fun readConfig(): SponsorBlockConfig = try {
        loadSponsorBlockConfig(PluginManager.getContext(), config)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Logger.e(TAG, "Failed to load config", error)
        config
    }
}
