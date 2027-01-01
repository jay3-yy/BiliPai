@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.viewmodel

import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.android.purebilibili.plugin.sdk.SkipAction
import com.android.purebilibili.core.plugin.PlayerPluginSessionEntry
import com.android.purebilibili.core.plugin.SponsorBlockSessionApi
import com.android.purebilibili.data.model.VideoLoadError
import com.android.purebilibili.data.model.response.*
import com.android.purebilibili.feature.video.state.PlaybackDiagnosticEvent
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate
import com.android.purebilibili.feature.plugin.SponsorBlockVideoSnapshot
import com.android.purebilibili.feature.video.controller.QualityPermissionResult
import com.android.purebilibili.feature.video.usecase.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.android.purebilibili.feature.video.player.ExternalPlaylistSource
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.core.player.policy.PlaybackQualityMode
import com.android.purebilibili.feature.video.playback.next.inPublishOrder
import com.android.purebilibili.feature.video.subtitle.SubtitleCue
import com.android.purebilibili.R

internal fun w10bStr(@androidx.annotation.StringRes id: Int, fallback: String, vararg args: Any): String {
    val ctx = com.android.purebilibili.core.network.NetworkModule.appContext ?: return fallback
    return if (args.isEmpty()) ctx.getString(id) else ctx.getString(id, *args)
}

internal const val PLAYBACK_CDN_FIRST_FRAME_FALLBACK_TIMEOUT_MS = 2_500L
internal const val PLAYBACK_STALL_RECOVERY_TIMEOUT_MS = 10_000L
internal const val PLAYBACK_STARTUP_RECOVERY_TIMEOUT_MS = 5_000L

/** 官方客户端把「剩最后 5 秒」也算看完（TfCode.MOBILE_TF_RULES_NO_MATCH_VALUE）。 */
internal const val HISTORY_FINISH_THRESHOLD_MS = 5_000L
/** 已经上报过「看完」的哨兵值，避免重复请求。 */
internal const val HISTORY_PROGRESS_FINISHED = -2L

internal data class PlaybackStallRecoveryDecision(
    val nextCdnIndex: Int? = null
) {
    val shouldSwitchCdn: Boolean get() = nextCdnIndex != null
}

internal fun resolvePlaybackStallRecoveryDecision(
    playbackState: Int,
    playWhenReady: Boolean,
    firstFrameRendered: Boolean,
    forwardBufferDurationMs: Long,
    currentCdnIndex: Int,
    cdnCandidateCount: Int,
    attemptedCdnIndexes: Set<Int>,
    usesAdaptivePlayback: Boolean
): PlaybackStallRecoveryDecision {
    if (
        playbackState != Player.STATE_BUFFERING ||
        !playWhenReady ||
        forwardBufferDurationMs > (if (firstFrameRendered) 0L else 500L) ||
        cdnCandidateCount <= 1 ||
        usesAdaptivePlayback
    ) {
        return PlaybackStallRecoveryDecision()
    }

    val nextIndex = (1 until cdnCandidateCount)
        .asSequence()
        .map { offset -> (currentCdnIndex + offset) % cdnCandidateCount }
        .firstOrNull { candidate -> candidate !in attemptedCdnIndexes }
    return PlaybackStallRecoveryDecision(nextCdnIndex = nextIndex)
}

data class CommentMentionSearchUiState(
    val query: String = "",
    val users: List<MentionSearchUser> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

data class SponsorSkipUiState(
    val visible: Boolean = false,
    val segmentId: String? = null,
    val skipToMs: Long = 0L,
    val label: String? = null
)

data class SponsorUndoSkipUiState(
    val segmentId: String,
    val categoryName: String,
    val startMs: Long,
    val endMs: Long,
    val savedSeconds: Int,
)

data class SponsorMuteBannerUiState(
    val segmentId: String,
    val categoryName: String,
    val untilMs: Long,
)

internal fun buildSponsorUndoSkipUiState(
    segmentId: String?,
    categoryName: String?,
    startMs: Long?,
    endMs: Long,
): SponsorUndoSkipUiState? {
    val id = segmentId?.takeIf { it.isNotBlank() } ?: return null
    val start = startMs?.coerceAtLeast(0L) ?: return null
    if (endMs <= start) return null
    val savedSeconds = ((endMs - start) / 1_000L).coerceAtLeast(1L).toInt()
    return SponsorUndoSkipUiState(
        segmentId = id,
        categoryName = categoryName.orEmpty().ifBlank { "广告/恰饭" },
        startMs = start,
        endMs = endMs,
        savedSeconds = savedSeconds,
    )
}

internal data class SponsorContributionRequest(
    val plugin: SponsorBlockSessionApi,
    val entry: PlayerPluginSessionEntry,
    val bvid: String,
    val cid: Long,
    val durationMs: Long,
)

internal fun reduceSponsorSkipUiState(
    previous: SponsorSkipUiState,
    action: SkipAction?
): SponsorSkipUiState {
    return when (action) {
        null -> previous
        is SkipAction.ShowButton -> SponsorSkipUiState(
            visible = true,
            segmentId = action.segmentId,
            skipToMs = action.skipToMs,
            label = action.label
        )

        else -> previous.copy(
            visible = false,
            segmentId = null,
            skipToMs = 0L,
            label = null
        )
    }
}

internal fun shouldResumePlaybackAfterSponsorBlockSkip(
    playWhenReadyBeforeSkip: Boolean
): Boolean {
    // 空降助手跳过是用户启用的连续播放能力；跳过后保持暂停会让每个片段都需要再点一次播放。
    return true
}

internal const val PUBLIC_VIDEO_NOTE_PAGE_SIZE = 10

internal fun resolveSponsorBlockSkipTargetPositionMs(
    requestedPositionMs: Long,
    durationMs: Long,
): Long {
    val safeRequestedPositionMs = requestedPositionMs.coerceAtLeast(0L)
    if (durationMs <= 0L) return safeRequestedPositionMs

    // 所有类别都可能覆盖视频末尾。跳到实际结尾以进入正常完成流程，
    // 不再拉回结尾前一秒，避免重播已跳过的尾段或将短视频跳回开头。
    return safeRequestedPositionMs.coerceAtMost(durationMs)
}

internal fun buildSponsorBlockVideoSnapshot(currentState: VideoPlaybackUiState): SponsorBlockVideoSnapshot? {
    val success = currentState as? VideoPlaybackUiState.Success ?: return null
    val info = success.info
    return SponsorBlockVideoSnapshot(
        videoTitle = info.title,
        bvid = info.bvid,
        cid = info.cid,
        videoCoverUrl = info.pic,
        upName = info.owner.name,
        upFaceUrl = info.owner.face,
        upMid = info.owner.mid
    )
}

internal data class AudioModePlaylist(
    val items: List<PlaylistItem>,
    val startIndex: Int
)

internal fun resolveUgcSeasonEpisodeIndex(
    episodes: List<UgcEpisode>,
    currentBvid: String,
    currentCid: Long
): Int {
    if (currentBvid.isBlank()) return -1

    if (currentCid > 0L) {
        val exactIndex = episodes.indexOfFirst { episode ->
            episode.bvid == currentBvid && episode.cid == currentCid
        }
        if (exactIndex >= 0) return exactIndex
    }

    return episodes.indexOfFirst { it.bvid == currentBvid }
}

internal fun buildAudioModeCollectionPlaylist(
    episodes: List<UgcEpisode>,
    currentBvid: String,
    currentCid: Long
): AudioModePlaylist? {
    val playableEpisodes = episodes.filter { it.bvid.isNotBlank() }.inPublishOrder()
    val items = playableEpisodes
        .map { episode ->
            PlaylistItem(
                bvid = episode.bvid,
                cid = episode.cid,
                title = episode.title.ifBlank {
                    episode.arc?.title?.takeIf { title -> title.isNotBlank() } ?: episode.bvid
                },
                cover = episode.arc?.pic.orEmpty(),
                owner = "",
                duration = episode.arc?.duration?.toLong() ?: 0L
            )
        }
    if (items.isEmpty()) return null

    val exactIndex = playableEpisodes.indexOfFirst { episode ->
        episode.bvid == currentBvid &&
            currentCid > 0L &&
            episode.cid == currentCid
    }
    val fallbackIndex = playableEpisodes.indexOfFirst { it.bvid == currentBvid }
    val startIndex = when {
        exactIndex >= 0 -> exactIndex
        fallbackIndex >= 0 -> fallbackIndex
        else -> 0
    }.coerceIn(0, items.lastIndex)

    return AudioModePlaylist(
        items = items,
        startIndex = startIndex
    )
}

internal fun buildAudioModePagePlaylist(
    pages: List<com.android.purebilibili.data.model.response.Page>,
    currentBvid: String,
    currentCid: Long,
    videoTitle: String,
    cover: String,
    owner: String
): AudioModePlaylist? {
    if (pages.size <= 1 || currentBvid.isBlank()) return null

    val items = pages.mapIndexed { index, page ->
        PlaylistItem(
            bvid = currentBvid,
            cid = page.cid,
            title = page.part.ifBlank { if (index == 0) videoTitle else "P${index + 1}" },
            cover = cover,
            owner = owner,
            duration = page.duration
        )
    }
    val startIndex = pages.indexOfFirst { it.cid == currentCid }
        .takeIf { it >= 0 }
        ?: 0
    return AudioModePlaylist(items = items, startIndex = startIndex)
}

/** 听视频模式下，收藏夹/稍后再看等外部队列优先于视频自带合集队列。 */
internal fun shouldApplyAudioModeCollectionPlaylist(
    isInAudioMode: Boolean,
    keepExternalPlaylist: Boolean
): Boolean {
    return isInAudioMode && !keepExternalPlaylist
}

internal fun shouldYieldSpaceQueueToAudioModeCollection(
    isInAudioMode: Boolean,
    externalPlaylistSource: ExternalPlaylistSource,
    info: ViewInfo
): Boolean {
    if (!isInAudioMode || externalPlaylistSource != ExternalPlaylistSource.SPACE) return false
    val playableSeasonCount = info.ugc_season?.sections
        ?.flatMap { it.episodes }
        ?.count { it.bvid.isNotBlank() }
        ?: 0
    return info.pages.size > 1 || playableSeasonCount > 1
}

internal fun buildAudioModeCollectionAndPagePlaylist(
    episodes: List<UgcEpisode>,
    pages: List<com.android.purebilibili.data.model.response.Page>,
    currentBvid: String,
    currentCid: Long,
    videoTitle: String,
    cover: String,
    owner: String,
    excludedBvids: Set<String> = emptySet(),
): AudioModePlaylist? {
    val trimmedCurrentBvid = currentBvid.trim()
    val playableEpisodes = episodes
        .filter { episode ->
            val bvid = episode.bvid.trim()
            bvid.isNotEmpty() && (bvid == trimmedCurrentBvid || bvid !in excludedBvids)
        }
        .inPublishOrder()
    if (playableEpisodes.isEmpty()) {
        return buildAudioModePagePlaylist(
            pages = pages,
            currentBvid = currentBvid,
            currentCid = currentCid,
            videoTitle = videoTitle,
            cover = cover,
            owner = owner
        )
    }
    if (pages.size <= 1) {
        return buildAudioModeCollectionPlaylist(
            episodes = playableEpisodes,
            currentBvid = currentBvid,
            currentCid = currentCid
        )
    }
    val pagePlaylist = buildAudioModePagePlaylist(
        pages = pages,
        currentBvid = currentBvid,
        currentCid = currentCid,
        videoTitle = videoTitle,
        cover = cover,
        owner = owner
    ) ?: return buildAudioModeCollectionPlaylist(
        episodes = playableEpisodes,
        currentBvid = currentBvid,
        currentCid = currentCid
    )

    var expandedCurrent = false
    val items = buildList {
        playableEpisodes.forEach { episode ->
            if (!expandedCurrent && episode.bvid == currentBvid) {
                expandedCurrent = true
                addAll(pagePlaylist.items)
            } else {
                add(
                    PlaylistItem(
                        bvid = episode.bvid,
                        cid = episode.cid,
                        title = episode.title.ifBlank {
                            episode.arc?.title?.takeIf { title -> title.isNotBlank() } ?: episode.bvid
                        },
                        cover = episode.arc?.pic.orEmpty(),
                        owner = owner.takeIf { episode.bvid == currentBvid }.orEmpty(),
                        duration = episode.arc?.duration?.toLong() ?: 0L
                    )
                )
            }
        }
        if (!expandedCurrent) {
            addAll(pagePlaylist.items)
        }
    }
    val startIndex = items.indexOfFirst {
        it.bvid == currentBvid && (currentCid <= 0L || it.cid == currentCid)
    }.takeIf { it >= 0 } ?: 0
    return AudioModePlaylist(items = items, startIndex = startIndex)
}

internal fun appendRemainingSpaceItemsAfterAudioCollection(
    collectionItems: List<PlaylistItem>,
    spacePlaylist: List<PlaylistItem>,
    currentBvid: String,
    includeRemainingSpaceUploads: Boolean,
    excludedBvids: Set<String> = emptySet(),
): List<PlaylistItem> {
    if (!includeRemainingSpaceUploads || collectionItems.isEmpty() || spacePlaylist.isEmpty()) {
        return collectionItems
    }
    val collectionBvids = collectionItems.mapTo(HashSet(collectionItems.size)) { it.bvid }
    val currentIndex = spacePlaylist.indexOfFirst { it.bvid == currentBvid }
    val tailCandidates = if (currentIndex >= 0) {
        spacePlaylist.drop(currentIndex + 1)
    } else {
        spacePlaylist
    }
    val remaining = tailCandidates.filter { item ->
        val bvid = item.bvid.trim()
        bvid.isNotEmpty() && bvid !in excludedBvids && collectionBvids.add(item.bvid)
    }
    return if (remaining.isEmpty()) collectionItems else collectionItems + remaining
}

/** Media ended earlier than its index says: the cache recorded a short total length, which no CDN switch can fix. */
internal fun isTruncatedMediaCacheFailure(error: PlaybackException): Boolean =
    error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ||
        // Only the extractor's own EOF: OkHttp wraps a dropped connection's EOFException in HttpDataSourceException.
        error.cause is java.io.EOFException

internal data class PlaybackCdnFallbackState(
    val selectedVideoUrl: String = "",
    val selectedAudioUrl: String? = null,
    val fallbackVideoUrl: String? = null,
    val fallbackAudioUrl: String? = null,
    val fallbackCandidates: List<com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate> = emptyList(),
    val regionLabel: String? = null,
    val usesCustomRule: Boolean = false,
    val fallbackConsumed: Boolean = false
) {
    val usesCdnRewrite: Boolean
        get() = !fallbackConsumed &&
            !fallbackVideoUrl.isNullOrBlank() &&
            (selectedVideoUrl != fallbackVideoUrl || selectedAudioUrl != fallbackAudioUrl)

    fun markFallbackConsumed(): PlaybackCdnFallbackState = copy(fallbackConsumed = true)

    fun advanceFallback(
        currentFallbackVideoUrl: String,
        currentFallbackAudioUrl: String?
    ): PlaybackCdnFallbackState {
        val remaining = fallbackCandidates.filterNot { candidate ->
            (candidate.videoUrl == selectedVideoUrl && candidate.audioUrl == selectedAudioUrl) ||
                (candidate.videoUrl == currentFallbackVideoUrl && candidate.audioUrl == currentFallbackAudioUrl)
        }
        val next = remaining.firstOrNull()
        return copy(
            selectedVideoUrl = currentFallbackVideoUrl,
            selectedAudioUrl = currentFallbackAudioUrl,
            fallbackVideoUrl = next?.videoUrl,
            fallbackAudioUrl = next?.audioUrl,
            fallbackCandidates = remaining,
            usesCustomRule = false,
            fallbackConsumed = next == null
        )
    }

    companion object {
        val Inactive = PlaybackCdnFallbackState()
    }
}

internal fun buildPlaybackCdnFallbackState(
    selectedVideoUrl: String,
    selectedAudioUrl: String?,
    originalVideoUrl: String,
    originalAudioUrl: String?,
    regionLabel: String?,
    audioFallbackUrl: String? = null,
    fallbackCandidates: List<com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate> = emptyList(),
    usesCustomRule: Boolean = false
): PlaybackCdnFallbackState {
    val fallbackAudioUrl = when {
        selectedAudioUrl != originalAudioUrl -> originalAudioUrl
        !audioFallbackUrl.isNullOrBlank() -> audioFallbackUrl
        else -> originalAudioUrl
    }
    val candidates = fallbackCandidates.ifEmpty {
        listOf(
            com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate(
                videoUrl = originalVideoUrl,
                audioUrl = fallbackAudioUrl,
                source = com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource.ORIGINAL
            )
        )
    }
    // 首选与回退共用已完成选线的候选顺序。
    val firstFallback = candidates.firstOrNull { candidate ->
        candidate.videoUrl != selectedVideoUrl || candidate.audioUrl != selectedAudioUrl
    }
    return PlaybackCdnFallbackState(
        selectedVideoUrl = selectedVideoUrl,
        selectedAudioUrl = selectedAudioUrl,
        fallbackVideoUrl = firstFallback?.videoUrl,
        fallbackAudioUrl = firstFallback?.audioUrl,
        fallbackCandidates = candidates,
        regionLabel = regionLabel,
        usesCustomRule = usesCustomRule,
        fallbackConsumed = firstFallback == null
    )
}

internal fun buildPlaybackAudioUrlCandidates(
    audioUrl: String?,
    cachedDashAudios: List<DashAudio>
): List<String> {
    val selectedAudio = audioUrl
        ?.takeIf { it.isNotBlank() }
        ?.let { selectedUrl ->
            cachedDashAudios.firstOrNull { audio ->
                audio.baseUrl == selectedUrl || audio.getValidUrl() == selectedUrl ||
                    audio.backupUrl.orEmpty().any { backupUrl -> backupUrl == selectedUrl }
            }
        }

    val raw = if (selectedAudio != null) {
        // 使用所选音轨的原始签名地址，避免携带 getValidUrl 的合成 host。
        (listOf(selectedAudio.baseUrl) + selectedAudio.backupUrl.orEmpty())
            .filter { it.isNotBlank() }.distinct()
    } else {
        listOfNotNull(audioUrl?.takeIf { it.isNotBlank() })
    }
    // 原始候选全是 PCDN 路径时，把 getValidUrl 选出的可换 host 地址放到前面。
    return if (raw.any { com.android.purebilibili.feature.plugin.isHostPortableCdnUrl(it) }) {
        raw
    } else {
        (listOfNotNull(audioUrl?.takeIf { com.android.purebilibili.feature.plugin.isHostPortableCdnUrl(it) }) + raw)
            .distinct()
    }
}

internal fun buildPlaybackVideoUrlCandidates(
    videoUrl: String,
    quality: Int,
    cachedDashVideos: List<DashVideo>
): List<String> {
    val selectedVideo = cachedDashVideos.firstOrNull { video ->
        video.id == quality && (
            video.baseUrl == videoUrl || video.getValidUrl() == videoUrl ||
                video.backupUrl.orEmpty().any { backupUrl -> backupUrl == videoUrl }
            )
    }

    val raw = if (selectedVideo != null) {
        // 编码与画质已经选定，只展开该轨道的原始地址。
        (listOf(selectedVideo.baseUrl) + selectedVideo.backupUrl.orEmpty())
            .filter { it.isNotBlank() }.distinct()
    } else {
        listOf(videoUrl).filter { it.isNotBlank() }
    }
    // 原始候选全是 PCDN 路径时，把 getValidUrl 选出的可换 host 地址放到前面。
    return if (raw.any { com.android.purebilibili.feature.plugin.isHostPortableCdnUrl(it) }) {
        raw
    } else {
        (listOfNotNull(videoUrl.takeIf { com.android.purebilibili.feature.plugin.isHostPortableCdnUrl(it) }) + raw)
            .distinct()
    }
}

/** 镜像没有同步到冷门文件时返回这些状态码；同一文件换签名重取仍会失败。 */
internal fun isMissingMediaFileStatus(code: Int): Boolean = code == 403 || code == 404 || code == 567

/** 同一媒体文件在各镜像上路径相同，用 host + path 标识「某镜像缺某文件」，不受签名参数变化影响。 */
internal fun mediaFileKey(url: String): String? {
    val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return null
    val host = uri.host?.lowercase() ?: return null
    return host + uri.rawPath.orEmpty()
}

internal fun isMissingMediaFile(url: String?, missingMediaFiles: Set<String>): Boolean =
    url?.let(::mediaFileKey)?.let { it in missingMediaFiles } == true

/** 排除已知缺文件的线路；全部命中时保留原列表，交给后续重取或报错流程。 */
internal fun excludeMissingMediaFileCandidates(
    candidates: List<PlaybackCdnCandidate>,
    missingMediaFiles: Set<String>,
): List<PlaybackCdnCandidate> {
    if (missingMediaFiles.isEmpty()) return candidates
    return candidates.filterNot {
        isMissingMediaFile(it.videoUrl, missingMediaFiles) || isMissingMediaFile(it.audioUrl, missingMediaFiles)
    }.ifEmpty { candidates }
}

internal fun shouldFallbackFromCdnRewrite(
    state: PlaybackCdnFallbackState,
    playbackReady: Boolean
): Boolean {
    return state.usesCdnRewrite && !playbackReady
}

internal data class PlaybackRecoveryUpdate(
    val bvid: String,
    val cid: Long,
    val accountScope: String,
    val message: String,
    val finished: Boolean = false,
    val successMessage: String = w10bStr(R.string.w10b_resumed_playback, "已恢复播放"),
    val updatedAtMs: Long = android.os.SystemClock.elapsedRealtime(),
    val steps: List<PlaybackDiagnosticEvent> = listOf(PlaybackDiagnosticEvent(updatedAtMs, message)),
) {
    fun advance(message: String, elapsedMs: Long, finished: Boolean = false): PlaybackRecoveryUpdate =
        copy(
            message = message, finished = finished, updatedAtMs = elapsedMs,
            steps = steps.takeLast(31) + PlaybackDiagnosticEvent(elapsedMs, message),
        )
}

internal fun shouldFallbackFromCdnRewrite(
    state: PlaybackCdnFallbackState,
    playbackReady: Boolean,
    expectedAudioTrack: Boolean,
    hasSelectedAudioTrack: Boolean,
    audioRendererError: Boolean
): Boolean {
    if (!state.usesCdnRewrite) return false
    if (!playbackReady) return true
    if (audioRendererError) return true
    return expectedAudioTrack && !hasSelectedAudioTrack
}

internal fun hostForPlaybackLog(url: String?): String {
    val value = url?.takeIf { it.isNotBlank() } ?: return ""
    return runCatching { java.net.URI(value).host.orEmpty() }.getOrDefault("")
}


internal fun resolveCommentReplyTargets(replyRpid: Long?, replyRoot: Long?): Pair<Long, Long> {
    val parent = replyRpid?.takeIf { it > 0L } ?: 0L
    if (parent == 0L) return 0L to 0L
    val root = replyRoot?.takeIf { it > 0L } ?: parent
    return root to parent
}

internal fun resolveCommentReplyMessage(
    message: String,
    replyName: String?,
    replyRoot: Long?
): String {
    val normalizedMessage = message.trim()
    val normalizedName = replyName?.trim().orEmpty()
    return if ((replyRoot ?: 0L) > 0L && normalizedName.isNotEmpty()) {
        " 回复 @$normalizedName : $normalizedMessage"
    } else {
        normalizedMessage
    }
}

internal fun resolvePlayerTransientEventChannelCapacity(): Int = Channel.BUFFERED

internal data class FavoriteFolderMutation(
    val addFolderIds: Set<Long>,
    val removeFolderIds: Set<Long>
)

internal data class FavoriteFolderSaveEvent(
    val aid: Long,
    val isFavorited: Boolean,
    val version: Long
)

internal data class ExternalPlaylistSyncDecision(
    val keepExternalPlaylist: Boolean,
    val matchedIndex: Int = -1
)

internal fun resolveFavoriteFolderMutation(
    original: Set<Long>,
    selected: Set<Long>
): FavoriteFolderMutation {
    return FavoriteFolderMutation(
        addFolderIds = selected - original,
        removeFolderIds = original - selected
    )
}

internal fun shouldBootstrapPlayerContext(
    hasBoundContext: Boolean,
    hasGlobalContext: Boolean
): Boolean {
    return !hasBoundContext && hasGlobalContext
}

internal fun resolveFavoriteFolderDialogTargetAid(
    requestedAid: Long?,
    currentAid: Long?
): Long? {
    return requestedAid?.takeIf { it > 0L } ?: currentAid?.takeIf { it > 0L }
}

internal fun resolveCommentSendTargetAid(
    requestedAid: Long?,
    currentAid: Long?
): Long? {
    return requestedAid?.takeIf { it > 0L } ?: currentAid?.takeIf { it > 0L }
}

internal fun shouldSyncFavoriteFolderUiState(
    targetAid: Long?,
    currentAid: Long?
): Boolean {
    return targetAid != null && currentAid != null && targetAid > 0L && targetAid == currentAid
}

internal fun shouldApplyVideoLoadResult(
    activeRequestToken: Long,
    resultRequestToken: Long,
    expectedBvid: String,
    currentBvid: String
): Boolean {
    return activeRequestToken == resultRequestToken && expectedBvid == currentBvid
}

/**
 * When loading a different media identity, halt the attached player immediately so the previous
 * video's audio cannot keep playing under a black/loading surface (collection in-page switch).
 */
internal fun shouldHaltPlaybackForPendingMediaSwitch(
    force: Boolean,
    skipPlayerPrepare: Boolean,
    requestBvid: String,
    requestCid: Long,
    currentBvid: String,
    currentCid: Long,
    uiBvid: String?,
    uiCid: Long
): Boolean {
    if (skipPlayerPrepare) return false
    val effectiveBvid = currentBvid.takeIf { it.isNotBlank() }
        ?: uiBvid?.takeIf { it.isNotBlank() }
        ?: return false
    if (effectiveBvid != requestBvid) return true
    if (force && requestCid > 0L) {
        val effectiveCid = when {
            currentCid > 0L -> currentCid
            uiCid > 0L -> uiCid
            else -> 0L
        }
        if (effectiveCid > 0L && effectiveCid != requestCid) return true
    }
    return false
}

internal fun resolveRequestedStartPositionMs(
    cachedPositionMs: Long,
    fallbackResumePositionMs: Long
): Long {
    val safeCachedPositionMs = cachedPositionMs.coerceAtLeast(0L)
    if (safeCachedPositionMs > 0L) return safeCachedPositionMs
    return fallbackResumePositionMs.coerceAtLeast(0L)
}

internal fun resolvePageSwitchStartPositionMs(
    cachedPositionMs: Long,
    pageDurationSeconds: Long,
    ignoreSavedProgress: Boolean,
    endedRestartThresholdMs: Long = 5_000L
): Long {
    if (ignoreSavedProgress) return 0L
    val safeCachedPositionMs = cachedPositionMs.coerceAtLeast(0L)
    val durationMs = pageDurationSeconds.coerceAtLeast(0L) * 1000L
    val restartBoundaryMs = (durationMs - endedRestartThresholdMs.coerceAtLeast(0L)).coerceAtLeast(0L)
    if (durationMs > 0L && safeCachedPositionMs >= restartBoundaryMs) {
        return 0L
    }
    return safeCachedPositionMs
}

internal fun resolveInitialPlaybackQualityMode(qualityId: Int): PlaybackQualityMode =
    PlaybackQualityMode.fromQualityId(qualityId)

internal fun resolvePlaybackQualityModeForQualitySelection(qualityId: Int): PlaybackQualityMode {
    return PlaybackQualityMode.fromQualityId(qualityId)
}

internal fun resolveRelatedPlayUrlPreloadCount(
    relatedCount: Int,
    isWifi: Boolean
): Int {
    if (relatedCount <= 0 || !isWifi) return 0
    // Avoid speculative playurl/detail requests for videos the user has not opened.
    return 0
}

internal fun resolvePlaybackIntentForSourceReplacement(
    playWhenReady: Boolean,
    isPlaying: Boolean
): Boolean {
    return playWhenReady || isPlaying
}

internal data class QualitySwitchFailureDialogState(
    val requestedQualityId: Int,
    val requestedQualityLabel: String,
    val title: String,
    val message: String
)

internal enum class InitialQualityUnavailableReason {
    DATA_SAVER,
    LOGIN_REQUIRED,
    VIP_REQUIRED,
    SERVER_DOWNGRADED
}

internal fun resolveInitialQualityUnavailableReason(
    requestedQualityId: Int,
    actualQualityId: Int,
    isLoggedIn: Boolean,
    isVip: Boolean,
    dataSaverLimited: Boolean
): InitialQualityUnavailableReason? {
    if (dataSaverLimited && requestedQualityId > 32) {
        return InitialQualityUnavailableReason.DATA_SAVER
    }
    if (requestedQualityId < 80 || actualQualityId >= requestedQualityId) {
        return null
    }
    if (requestedQualityId >= 112 && !isVip) {
        return InitialQualityUnavailableReason.VIP_REQUIRED
    }
    if (requestedQualityId >= 80 && !isLoggedIn) {
        return InitialQualityUnavailableReason.LOGIN_REQUIRED
    }
    return InitialQualityUnavailableReason.SERVER_DOWNGRADED
}

internal fun resolveInitialQualityWarningTarget(
    requestedQualityId: Int,
    isLoggedIn: Boolean,
    isVip: Boolean,
    resolvedTargetQuality: Int? = null,
    dataSaverLimited: Boolean = false
): Int {
    if (!dataSaverLimited) {
        resolvedTargetQuality?.takeIf { it > 0 }?.let { return it }
    }
    if (requestedQualityId < 127) return requestedQualityId
    return when {
        isVip -> 120
        isLoggedIn -> 80
        else -> 64
    }
}

internal fun shouldShowInitialQualityUnavailableDialog(
    unavailableReason: InitialQualityUnavailableReason?,
    premiumAutoUpgradeScheduled: Boolean
): Boolean = unavailableReason != null && !premiumAutoUpgradeScheduled


internal fun shouldBlockPremiumQualitySwitchDuringCooldown(
    requestedQualityId: Int,
    cacheContainsRequestedQuality: Boolean,
    appApiCooldownRemainingMs: Long
): Boolean {
    return requestedQualityId >= 112 &&
        !cacheContainsRequestedQuality &&
        appApiCooldownRemainingMs > 0L
}

internal fun formatQualitySwitchCooldownMessage(
    requestedQualityLabel: String,
    remainingMs: Long
): String {
    val totalSeconds = (remainingMs / 1000L).coerceAtLeast(1L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val waitHint = if (minutes > 0L) {
        w10bStr(R.string.w10b_wait_min_sec_fmt, "大约 ${minutes} 分 ${seconds} 秒后", minutes, seconds)
    } else {
        w10bStr(R.string.w10b_wait_sec_fmt, "大约 ${seconds} 秒后", seconds)
    }
    return w10bStr(R.string.w10b_q_fail_risk_fmt, "$requestedQualityLabel 当前受接口风控影响，暂时拿不到可切换轨道。请 $waitHint 再试，或切换网络后重试。", requestedQualityLabel, waitHint)
}

internal fun resolveQualitySwitchFailureMessage(
    requestedQualityLabel: String,
    permissionResult: QualityPermissionResult? = null,
    loadError: VideoLoadError? = null,
    hasCachedDashTracks: Boolean = true,
    cacheContainsRequestedQuality: Boolean = true,
    qualityRefetchCooldownRemainingMs: Long? = null,
    initialUnavailableReason: InitialQualityUnavailableReason? = null
): String {
    initialUnavailableReason?.let { reason ->
        return when (reason) {
            InitialQualityUnavailableReason.DATA_SAVER ->
                w10bStr(R.string.w10b_q_fail_data_saver_fmt, "本次加载受省流量模式限制，已按 480P 请求。关闭应用内的省流量模式后，可在播放器中重新选择 $requestedQualityLabel。", requestedQualityLabel)
            InitialQualityUnavailableReason.LOGIN_REQUIRED ->
                w10bStr(R.string.w10b_q_fail_auth_cookie_fmt, "$requestedQualityLabel 需要有效登录 Cookie，当前取流接口没有通过登录鉴权，所以服务端只返回了低画质。", requestedQualityLabel)
            InitialQualityUnavailableReason.VIP_REQUIRED ->
                w10bStr(R.string.w10b_q_fail_vip_auto_fmt, "$requestedQualityLabel 属于大会员画质，当前账号不是大会员，已自动使用可播放的较低画质。", requestedQualityLabel)
            InitialQualityUnavailableReason.SERVER_DOWNGRADED ->
                w10bStr(R.string.w10b_q_fail_no_track_server_fmt, "服务端没有返回 $requestedQualityLabel 的可播放轨道，可能是该分P不支持、接口临时降档或当前 Cookie 已失效。", requestedQualityLabel)
        }
    }

    permissionResult?.let { permission ->
        return when (permission) {
            is QualityPermissionResult.RequiresVip -> w10bStr(R.string.w10b_q_fail_requires_vip_fmt, "$requestedQualityLabel 需要大会员，当前账号暂时不能切换到这个画质。", requestedQualityLabel)
            is QualityPermissionResult.RequiresLogin -> w10bStr(R.string.w10b_q_fail_requires_login_fmt, "$requestedQualityLabel 需要先登录，登录后再试一次就好。", requestedQualityLabel)
            is QualityPermissionResult.UnsupportedByDevice -> w10bStr(R.string.w10b_q_fail_unsupported_dev_fmt, "$requestedQualityLabel 需要当前设备支持对应的显示能力或解码能力。", requestedQualityLabel)
            is QualityPermissionResult.Permitted -> ""
        }
    }

    loadError?.let { error ->
        return when (error) {
            is VideoLoadError.Timeout -> w10bStr(R.string.w10b_q_fail_timeout_fmt, "请求 $requestedQualityLabel 超时了，网络或 CDN 可能正在抖动。", requestedQualityLabel)
            is VideoLoadError.NetworkError -> w10bStr(R.string.w10b_q_fail_network_fmt, "请求 $requestedQualityLabel 失败，当前网络连接不稳定。", requestedQualityLabel)
            is VideoLoadError.VipRequired -> w10bStr(R.string.w10b_q_fail_vip_server_fmt, "$requestedQualityLabel 需要大会员，服务端没有返回可播放地址。", requestedQualityLabel)
            is VideoLoadError.RegionRestricted -> w10bStr(R.string.w10b_q_fail_region_fmt, "$requestedQualityLabel 在当前地区不可用。", requestedQualityLabel)
            is VideoLoadError.PlayUrlEmpty -> w10bStr(R.string.w10b_q_fail_empty_url_fmt, "服务端没有返回 $requestedQualityLabel 的可播放地址，可能是接口临时降档。", requestedQualityLabel)
            else -> error.toUserMessage()
        }
    }

    qualityRefetchCooldownRemainingMs?.takeIf { it > 0L }?.let { remainingMs ->
        return formatQualitySwitchCooldownMessage(
            requestedQualityLabel = requestedQualityLabel,
            remainingMs = remainingMs
        )
    }

    if (!hasCachedDashTracks) {
        return w10bStr(R.string.w10b_q_fail_no_cached_track, "当前页面没有缓存到可切换轨道，重新请求目标画质时也没有拿到结果。")
    }
    if (!cacheContainsRequestedQuality) {
        return w10bStr(R.string.w10b_q_fail_no_track_part_fmt, "当前视频没有返回 $requestedQualityLabel 的可播放轨道，可能是该分P暂不支持或接口临时降档。", requestedQualityLabel)
    }
    return w10bStr(R.string.w10b_q_fail_switch_incomplete_fmt, "$requestedQualityLabel 的轨道已经找到，但播放器没能完成切换。", requestedQualityLabel)
}

internal fun buildQualitySwitchFailureDialogState(
    requestedQualityId: Int,
    requestedQualityLabel: String,
    permissionResult: QualityPermissionResult? = null,
    loadError: VideoLoadError? = null,
    hasCachedDashTracks: Boolean = true,
    cacheContainsRequestedQuality: Boolean = true,
    qualityRefetchCooldownRemainingMs: Long? = null,
    initialUnavailableReason: InitialQualityUnavailableReason? = null
): QualitySwitchFailureDialogState {
    return QualitySwitchFailureDialogState(
        requestedQualityId = requestedQualityId,
        requestedQualityLabel = requestedQualityLabel,
        title = if (initialUnavailableReason != null) {
            w10bStr(R.string.w10b_q_fail_unable_title_fmt, "未能使用 $requestedQualityLabel", requestedQualityLabel)
        } else {
            w10bStr(R.string.w10b_q_fail_switch_title_fmt, "切换到 $requestedQualityLabel 失败", requestedQualityLabel)
        },
        message = resolveQualitySwitchFailureMessage(
            requestedQualityLabel = requestedQualityLabel,
            permissionResult = permissionResult,
            loadError = loadError,
            hasCachedDashTracks = hasCachedDashTracks,
            cacheContainsRequestedQuality = cacheContainsRequestedQuality,
            qualityRefetchCooldownRemainingMs = qualityRefetchCooldownRemainingMs,
            initialUnavailableReason = initialUnavailableReason
        )
    )
}

internal fun shouldApplyPlayerInfoResult(
    activeRequestToken: Long,
    resultRequestToken: Long,
    expectedBvid: String,
    expectedCid: Long,
    currentBvid: String,
    currentCid: Long
): Boolean {
    return activeRequestToken == resultRequestToken &&
        expectedBvid == currentBvid &&
        expectedCid == currentCid
}

internal fun shouldApplySubtitleLoadResult(
    activeSubtitleToken: Long,
    resultSubtitleToken: Long,
    expectedBvid: String,
    expectedCid: Long,
    currentBvid: String,
    currentCid: Long
): Boolean {
    return activeSubtitleToken == resultSubtitleToken &&
        expectedBvid == currentBvid &&
        expectedCid == currentCid
}

internal fun buildSubtitleTrackBindingKey(
    subtitleId: Long,
    subtitleIdStr: String,
    languageCode: String,
    subtitleUrl: String = ""
): String {
    return com.android.purebilibili.core.subtitle.buildSubtitleTrackKey(
        subtitleId, subtitleIdStr, languageCode, subtitleUrl
    )
}

internal fun shouldApplySubtitleTrackBinding(
    expectedTrackKey: String?,
    currentTrackKey: String?,
    expectedLanguage: String?,
    currentLanguage: String?
): Boolean {
    return resolveSubtitleTrackBindingMismatchReason(
        expectedTrackKey = expectedTrackKey,
        currentTrackKey = currentTrackKey,
        expectedLanguage = expectedLanguage,
        currentLanguage = currentLanguage
    ) == null
}

internal fun resolveSubtitleTrackBindingMismatchReason(
    expectedTrackKey: String?,
    currentTrackKey: String?,
    expectedLanguage: String?,
    currentLanguage: String?
): String? {
    val languageMatched = expectedLanguage.isNullOrBlank() || expectedLanguage == currentLanguage
    if (!languageMatched) {
        return "language-mismatch expected=$expectedLanguage current=$currentLanguage"
    }
    if (expectedTrackKey.isNullOrBlank()) return null
    if (expectedTrackKey == currentTrackKey) return null
    return "track-key-mismatch expected=$expectedTrackKey current=$currentTrackKey"
}

internal fun shouldRetrySubtitleLoadWithPlayerInfo(errorMessage: String?): Boolean {
    val msg = errorMessage?.lowercase().orEmpty()
    if (msg.isBlank()) return false
    return msg.contains("http 401") ||
        msg.contains("http 403") ||
        msg.contains("http 404") ||
        msg.contains("http 410") ||
        msg.contains("http 412")
}

internal fun shouldTreatAsSamePlaybackRequest(
    requestBvid: String,
    requestCid: Long,
    currentBvid: String,
    currentCid: Long,
    uiBvid: String?,
    uiCid: Long,
    miniPlayerBvid: String?,
    miniPlayerCid: Long,
    miniPlayerActive: Boolean,
    allowUnknownCidForActiveMiniPlayer: Boolean = false,
): Boolean {
    if (requestCid <= 0L) {
        if (!allowUnknownCidForActiveMiniPlayer) return false
        return miniPlayerActive &&
            !miniPlayerBvid.isNullOrBlank() &&
            miniPlayerBvid == requestBvid &&
            miniPlayerCid > 0L &&
            (currentBvid.isBlank() || currentBvid == requestBvid) &&
            (currentCid <= 0L || currentCid == miniPlayerCid) &&
            (uiBvid.isNullOrBlank() || uiBvid == requestBvid) &&
            (uiCid <= 0L || uiCid == miniPlayerCid)
    }

    val effectiveBvid = currentBvid.takeIf { it.isNotBlank() }
        ?: uiBvid?.takeIf { it.isNotBlank() }
        ?: miniPlayerBvid?.takeIf { miniPlayerActive && it.isNotBlank() }
        ?: return false

    if (effectiveBvid != requestBvid) return false

    val effectiveCid = when {
        currentCid > 0L -> currentCid
        uiCid > 0L -> uiCid
        miniPlayerActive && miniPlayerCid > 0L -> miniPlayerCid
        else -> 0L
    }

    return effectiveCid > 0L && effectiveCid == requestCid
}

internal fun shouldReuseActiveLocalAudioPlayback(
    trackId: String,
    force: Boolean,
    ignoreSavedProgress: Boolean,
    isPlayerHealthy: Boolean,
    currentBvid: String,
    uiBvid: String?,
    miniPlayerBvid: String?,
    miniPlayerActive: Boolean,
    isRemoteBackgroundAudioActive: Boolean,
): Boolean {
    if (trackId.isBlank() || force || ignoreSavedProgress || !isPlayerHealthy || isRemoteBackgroundAudioActive) {
        return false
    }
    val effectiveBvid = currentBvid.takeIf { it.isNotBlank() }
        ?: uiBvid?.takeIf { it.isNotBlank() }
        ?: miniPlayerBvid?.takeIf { miniPlayerActive && it.isNotBlank() }
        ?: return false
    return effectiveBvid == trackId
}

internal fun shouldRestoreAttachedPlayerFromLoadedUi(
    force: Boolean,
    requestBvid: String,
    requestCid: Long,
    requestAudioLang: String?,
    ignoreSavedProgress: Boolean,
    videoCodecOverride: String?,
    loadedBvid: String?,
    loadedCid: Long,
    loadedAudioLang: String?,
    loadedDirectPlayUrlAvailable: Boolean,
    loadedAdaptiveDashSourceAvailable: Boolean,
    attachedPlayerMediaItemCount: Int,
): Boolean {
    return shouldKeepLoadedVideoDetailUiWithoutSkeletonReload(
        force = force,
        requestBvid = requestBvid,
        requestCid = requestCid,
        requestAudioLang = requestAudioLang,
        ignoreSavedProgress = ignoreSavedProgress,
        videoCodecOverride = videoCodecOverride,
        loadedBvid = loadedBvid,
        loadedCid = loadedCid,
        loadedAudioLang = loadedAudioLang,
        loadedDirectPlayUrlAvailable = loadedDirectPlayUrlAvailable,
        loadedAdaptiveDashSourceAvailable = loadedAdaptiveDashSourceAvailable,
    ) && attachedPlayerMediaItemCount == 0
}

/**
 * 父详情 → 相关视频 → 返回父详情时，ViewModel 往往仍持有 Success，
 * 但播放器被换新实例。此时禁止再走 Loading.Initial 骨架，否则简介/相关列表
 * 被卸掉，滚动位置无法按直觉恢复。
 */
internal fun shouldKeepLoadedVideoDetailUiWithoutSkeletonReload(
    force: Boolean,
    requestBvid: String,
    requestCid: Long,
    requestAudioLang: String?,
    ignoreSavedProgress: Boolean,
    videoCodecOverride: String?,
    loadedBvid: String?,
    loadedCid: Long,
    loadedAudioLang: String?,
    loadedDirectPlayUrlAvailable: Boolean = true,
    loadedAdaptiveDashSourceAvailable: Boolean = false,
): Boolean {
    return !force &&
        !ignoreSavedProgress &&
        videoCodecOverride == null &&
        (loadedDirectPlayUrlAvailable || loadedAdaptiveDashSourceAvailable) &&
        loadedBvid == requestBvid &&
        (requestCid <= 0L || loadedCid == requestCid) &&
        (requestAudioLang == null || loadedAudioLang == requestAudioLang)
}

internal fun resolveExternalPlaylistSyncDecision(
    isExternalPlaylist: Boolean,
    playlist: List<PlaylistItem>,
    currentBvid: String
): ExternalPlaylistSyncDecision {
    if (!isExternalPlaylist || currentBvid.isBlank()) {
        return ExternalPlaylistSyncDecision(keepExternalPlaylist = false)
    }

    val matchIndex = playlist.indexOfFirst { it.bvid == currentBvid }
    return if (matchIndex >= 0) {
        ExternalPlaylistSyncDecision(
            keepExternalPlaylist = true,
            matchedIndex = matchIndex
        )
    } else {
        ExternalPlaylistSyncDecision(keepExternalPlaylist = false)
    }
}

internal fun clearSubtitleFields(state: VideoPlaybackUiState.Success): VideoPlaybackUiState.Success {
    return state.copy(
        subtitleEnabled = false,
        subtitleOwnerBvid = null,
        subtitleOwnerCid = 0L,
        subtitlePrimaryLanguage = null,
        subtitleSecondaryLanguage = null,
        subtitlePrimaryTrackKey = null,
        subtitleSecondaryTrackKey = null,
        subtitleTracks = emptyList(),
        subtitlePrimaryLikelyAi = false,
        subtitleSecondaryLikelyAi = false,
        subtitlePrimaryCues = emptyList(),
        subtitleSecondaryCues = emptyList()
    )
}

internal fun clearTransientPlaybackPreviewData(state: VideoPlaybackUiState.Success): VideoPlaybackUiState.Success {
    return if (state.videoshotData == null && state.aiSummary == null && state.aiSummaryPrompt == null) state
    else state.copy(videoshotData = null, aiSummary = null, aiSummaryPrompt = null)
}

internal fun shouldApplyVideoshotResult(
    currentState: VideoPlaybackUiState.Success,
    videoshotBvid: String,
    videoshotCid: Long
): Boolean {
    return currentState.info.bvid == videoshotBvid && currentState.info.cid == videoshotCid
}

internal data class SubtitleTrackLoadDecision(
    val primaryLanguage: String?,
    val secondaryLanguage: String?,
    val primaryLikelyAi: Boolean,
    val secondaryLikelyAi: Boolean,
    val primaryCues: List<SubtitleCue>,
    val secondaryCues: List<SubtitleCue>
)

internal fun isLikelyLowQualitySubtitleTrack(
    cues: List<SubtitleCue>,
    otherTrackCueCount: Int
): Boolean {
    if (cues.isEmpty()) return true
    if (otherTrackCueCount < 8) return false

    if (cues.size <= 2 && otherTrackCueCount >= 8) {
        return true
    }

    if (cues.size == 1) {
        val only = cues.first()
        val durationMs = (only.endMs - only.startMs).coerceAtLeast(0L)
        if (durationMs >= 20_000L && otherTrackCueCount >= 6) {
            return true
        }
    }

    return false
}

internal fun resolveSubtitleTrackLoadDecision(
    primaryLanguage: String,
    primaryCues: List<SubtitleCue>,
    primaryLikelyAi: Boolean = false,
    secondaryLanguage: String?,
    secondaryCues: List<SubtitleCue>,
    secondaryLikelyAi: Boolean = false
): SubtitleTrackLoadDecision {
    if (secondaryLanguage.isNullOrBlank()) {
        return SubtitleTrackLoadDecision(
            primaryLanguage = primaryLanguage.takeIf { primaryCues.isNotEmpty() },
            secondaryLanguage = null,
            primaryLikelyAi = primaryLikelyAi,
            secondaryLikelyAi = false,
            primaryCues = primaryCues,
            secondaryCues = emptyList()
        )
    }

    val primaryLowQuality = isLikelyLowQualitySubtitleTrack(
        cues = primaryCues,
        otherTrackCueCount = secondaryCues.size
    )
    val secondaryLowQuality = isLikelyLowQualitySubtitleTrack(
        cues = secondaryCues,
        otherTrackCueCount = primaryCues.size
    )

    return when {
        !primaryLowQuality && !secondaryLowQuality -> SubtitleTrackLoadDecision(
            primaryLanguage = primaryLanguage.takeIf { primaryCues.isNotEmpty() },
            secondaryLanguage = secondaryLanguage.takeIf { secondaryCues.isNotEmpty() },
            primaryLikelyAi = primaryLikelyAi,
            secondaryLikelyAi = secondaryLikelyAi,
            primaryCues = primaryCues,
            secondaryCues = secondaryCues
        )
        primaryLowQuality && !secondaryLowQuality -> SubtitleTrackLoadDecision(
            primaryLanguage = secondaryLanguage.takeIf { secondaryCues.isNotEmpty() },
            secondaryLanguage = null,
            primaryLikelyAi = secondaryLikelyAi,
            secondaryLikelyAi = false,
            primaryCues = secondaryCues,
            secondaryCues = emptyList()
        )
        !primaryLowQuality && secondaryLowQuality -> SubtitleTrackLoadDecision(
            primaryLanguage = primaryLanguage.takeIf { primaryCues.isNotEmpty() },
            secondaryLanguage = null,
            primaryLikelyAi = primaryLikelyAi,
            secondaryLikelyAi = false,
            primaryCues = primaryCues,
            secondaryCues = emptyList()
        )
        else -> {
            val usePrimary = primaryCues.size >= secondaryCues.size
            if (usePrimary) {
                SubtitleTrackLoadDecision(
                    primaryLanguage = primaryLanguage.takeIf { primaryCues.isNotEmpty() },
                    secondaryLanguage = null,
                    primaryLikelyAi = primaryLikelyAi,
                    secondaryLikelyAi = false,
                    primaryCues = primaryCues,
                    secondaryCues = emptyList()
                )
            } else {
                SubtitleTrackLoadDecision(
                    primaryLanguage = secondaryLanguage.takeIf { secondaryCues.isNotEmpty() },
                    secondaryLanguage = null,
                    primaryLikelyAi = secondaryLikelyAi,
                    secondaryLikelyAi = false,
                    primaryCues = secondaryCues,
                    secondaryCues = emptyList()
                )
            }
        }
    }
}

internal enum class QualityChangeReason {
    USER_EXPLICIT,
    INITIAL_AUTO_UPGRADE,
    NETWORK_RECOVERY,
}

internal fun buildPremiumAutoUpgradePlaybackKey(
    bvid: String,
    cid: Long,
    audioLang: String?
): String = "$bvid:$cid:${audioLang.orEmpty()}"

internal fun hasExplicitQualitySelectionForPlayback(
    playbackKey: String,
    explicitSelectionKeys: Set<String>
): Boolean = playbackKey in explicitSelectionKeys

internal fun shouldReplacePlaybackSourceForQualityChange(
    reason: QualityChangeReason,
    cdnSelectionChangedUrl: Boolean
): Boolean {
    return reason == QualityChangeReason.INITIAL_AUTO_UPGRADE || cdnSelectionChangedUrl
}
