// File: feature/video/usecase/VideoPlaybackUseCase.kt
@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.usecase

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.dash.DefaultDashChunkSource
import androidx.media3.exoplayer.dash.DashMediaSource
import com.android.purebilibili.core.cooldown.CooldownStatus
import com.android.purebilibili.core.cooldown.PlaybackCooldownManager
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.player.VideoDecoderDiagnostics
import com.android.purebilibili.core.store.PlayerSettingsCache
import com.android.purebilibili.core.player.PlaybackMediaCache
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.MediaUtils
import com.android.purebilibili.data.model.VideoLoadError
import com.android.purebilibili.data.model.response.*
import com.android.purebilibili.core.player.dash.AdaptiveDashPlaybackSource
import com.android.purebilibili.core.player.dash.buildLocalDashManifest
import com.android.purebilibili.feature.video.playback.dash.IN_MEMORY_DASH_MANIFEST_URI
import com.android.purebilibili.feature.video.playback.dash.createInMemoryDashManifestDataSourceFactory
import com.android.purebilibili.feature.video.playback.audio.AudioFallbackReason
import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.playback.audio.collectAudioStreamCandidates
import com.android.purebilibili.feature.video.playback.audio.resolveAudioStreamSelection
import com.android.purebilibili.core.player.policy.PlaybackQualityMode
import com.android.purebilibili.feature.video.playback.policy.buildAdaptiveDashTrackSet
import com.android.purebilibili.data.repository.ActionRepository
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.repository.advertisedVideoQualityIds
import com.android.purebilibili.data.repository.playableVideoQualityIds
import com.android.purebilibili.data.repository.vipVideoQualityIds
import com.android.purebilibili.core.player.PlaybackProgressManager
import com.android.purebilibili.core.player.resolvePlaybackCompletionPositionMs
import com.android.purebilibili.feature.video.controller.QualityManager
import com.android.purebilibili.feature.video.playback.session.PlaybackUserActionTracker
import com.android.purebilibili.feature.video.ui.overlay.PlaybackUserActionType
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Video Playback UseCase
 * 
 * Handles video loading, playback, quality switching, and page switching.
 */

/**
 * Video playback result
 */
sealed class VideoLoadResult {
    data class Success(
        val info: ViewInfo,
        val playUrl: String,
        val audioUrl: String?,
        val related: List<RelatedVideo>,
        val quality: Int,
        val resolvedTargetQuality: Int = quality,
        val qualityIds: List<Int>,
        val qualityLabels: List<String>,
        val switchableQualityIds: List<Int> = emptyList(),
        val cachedDashVideos: List<DashVideo>,
        val cachedDashAudios: List<DashAudio>,
        val cachedDash: Dash? = null,
        val requestedAudioQuality: Int = -1,
        val selectedAudioQuality: Int = -1,
        val availableAudioQualities: List<AudioQualityOption> = emptyList(),
        val audioFallbackReason: AudioFallbackReason? = null,
        val emoteMap: Map<String, String>,
        val isLoggedIn: Boolean,
        val isVip: Boolean,
        val isFollowing: Boolean,
        val isFavorited: Boolean,
        val isLiked: Boolean,
        val coinCount: Int,
        val likeStatusKnown: Boolean = false,
        val followStatusKnown: Boolean = false,
        // 播放时长（毫秒）：优先播放地址，缺失时回退详情页分集时长。
        val duration: Long = 0,
        // [New] Codec Info for UI display
        val videoCodecId: Int = 0,
        val audioCodecId: Int = 0,
        // [New] AI Translation Info
        val aiAudio: AiAudioInfo? = null,
        val curAudioLang: String? = null,
        val adaptiveDashSource: AdaptiveDashPlaybackSource? = null,
        // 上次播放分 P：多 P 视频用于「上次看到第 N P」提示。
        val lastPlayCid: Long = 0,
        // null 表示服务端未提供当前分 P 的进度；0 是有效的从头播放记录。
        val serverPositionMs: Long? = null,
        val vipQualityIds: Set<Int> = emptySet(),
        val qualitySupplement: Deferred<PlayUrlData?>? = null,
        val vibrationFileUrl: String? = null,
    ) : VideoLoadResult()
    
    data class Error(
        val error: VideoLoadError,
        val canRetry: Boolean = true
    ) : VideoLoadResult()
}

internal fun resolveVideoLoadDurationMs(
    playUrlDurationMs: Long,
    info: ViewInfo
): Long {
    val safePlayUrlDurationMs = playUrlDurationMs.coerceAtLeast(0L)
    if (safePlayUrlDurationMs > 0L) return safePlayUrlDurationMs

    val pageDurationSeconds = info.pages.firstOrNull { it.cid == info.cid }?.duration ?: 0L
    return pageDurationSeconds.coerceAtLeast(0L) * 1000L
}

/** 已到看完位置的缓存从 0 开始，否则沿用缓存位置。 */
internal fun resolveRestoredPlaybackPositionMs(
    cachedPositionMs: Long,
    videoDurationMs: Long
): Long {
    if (cachedPositionMs <= 0L) return 0L
    if (videoDurationMs > 0L && cachedPositionMs >= resolvePlaybackCompletionPositionMs(videoDurationMs)) return 0L
    return cachedPositionMs
}

/**
 * Quality switch result
 */
data class QualitySwitchResult(
    val videoUrl: String,
    val audioUrl: String?,
    val actualQuality: Int,
    val wasFallback: Boolean,
    val adaptiveDashSource: AdaptiveDashPlaybackSource? = null,
    val cachedDashVideos: List<DashVideo>,
    val cachedDashAudios: List<DashAudio>,
    val cachedDash: Dash? = null,
    val requestedAudioQuality: Int = -1,
    val selectedAudioQuality: Int = -1,
    val availableAudioQualities: List<AudioQualityOption> = emptyList(),
    val audioFallbackReason: AudioFallbackReason? = null,
    val switchableQualityIds: List<Int> = emptyList(),
    val qualityIds: List<Int> = emptyList(),
    val qualityLabels: List<String> = emptyList(),
    val vipQualityIds: Set<Int> = emptySet(),
)

data class PlaybackSelectionResult(
    val videoUrl: String,
    val audioUrl: String?,
    val actualQuality: Int,
    val isDashPlayback: Boolean,
    val adaptiveDashSource: AdaptiveDashPlaybackSource? = null,
    val cachedDashVideos: List<DashVideo>,
    val cachedDashAudios: List<DashAudio>,
    val cachedDash: Dash? = null,
    val requestedAudioQuality: Int = -1,
    val selectedAudioQuality: Int = -1,
    val availableAudioQualities: List<AudioQualityOption> = emptyList(),
    val audioFallbackReason: AudioFallbackReason? = null,
    val switchableQualityIds: List<Int>,
    val qualityIds: List<Int>,
    val qualityLabels: List<String>,
    val videoCodec: String? = null,
    val videoBandwidth: Int? = null,
    val audioBandwidth: Int? = null,
    val targetQuality: Int = actualQuality,
    val vipQualityIds: Set<Int> = emptySet(),
)

internal fun shouldPreparePlayerOnLoad(playWhenReady: Boolean): Boolean = true

internal enum class PlaybackBootstrapMode {
    DETAIL_ONLY,
    DETAIL_AND_PLAYURL_PARALLEL
}

internal fun resolvePlaybackBootstrapMode(
    bvid: String,
    cid: Long
): PlaybackBootstrapMode {
    return if (bvid.trim().startsWith("BV", ignoreCase = true) && cid > 0L) {
        PlaybackBootstrapMode.DETAIL_AND_PLAYURL_PARALLEL
    } else {
        PlaybackBootstrapMode.DETAIL_ONLY
    }
}

internal fun resolvePlaybackBootstrapCid(requestCid: Long, cachedCid: Long): Long =
    requestCid.takeIf { it > 0L } ?: cachedCid.coerceAtLeast(0L)

internal fun shouldFetchRelatedVideosAfterVideoDetail(bvid: String): Boolean {
    val normalized = bvid.trim()
    return normalized.isBlank() || normalized.startsWith("av", ignoreCase = true)
}

internal fun resolveRelatedVideosRequestBvid(
    requestBvid: String,
    canonicalBvid: String
): String {
    val normalizedRequest = requestBvid.trim()
    val normalizedCanonical = canonicalBvid.trim()
    if (normalizedRequest.startsWith("BV", ignoreCase = true)) return normalizedRequest
    return normalizedCanonical.takeIf { it.startsWith("BV", ignoreCase = true) }.orEmpty()
}

internal fun applyPlaybackIntentAfterSourceChange(
    player: Player,
    playWhenReady: Boolean
) {
    player.playWhenReady = playWhenReady
    if (playWhenReady) {
        player.play()
    }
}

internal fun shouldUseAdaptiveDashPlayback(
    adaptiveDashSource: AdaptiveDashPlaybackSource?,
    audioUrl: String?,
    dashSegmentRequestsEnabled: Boolean = true
): Boolean {
    val source = adaptiveDashSource ?: return false
    if (!dashSegmentRequestsEnabled) return false
    if (source.videoTracks.isEmpty()) return false
    if (!audioUrl.isNullOrBlank() && source.audioTracks.isEmpty()) return false

    return source.videoTracks.all { it.segmentBase.hasCompleteDashByteRanges() } &&
        source.audioTracks.all { it.segmentBase.hasCompleteDashByteRanges() }
}

private fun SegmentBase?.hasCompleteDashByteRanges(): Boolean {
    return this?.initialization?.isNotBlank() == true &&
        this.indexRange?.isNotBlank() == true
}

internal fun shouldPreparePlayerBeforeExplicitPlay(
    playbackState: Int,
    hasMediaItems: Boolean
): Boolean {
    return hasMediaItems && playbackState == Player.STATE_IDLE
}

internal fun playPlayerFromUserAction(player: Player) {
    Logger.d("VideoInputTrace") {
        "play_callback state=${player.playbackState} playing=${player.isPlaying} playWhenReady=${player.playWhenReady}"
    }
    // 播放结束后 play() 不会重新起播，必须先把位置拉回开头。
    if (player.playbackState == Player.STATE_ENDED) {
        Logger.d("VideoPlaybackUseCase", "USER_DBG playPlayerFromUserAction restart from beginning")
        player.seekTo(0L)
    }
    playPlayerForUserIntent(player, trackUserAction = true)
}

internal fun pausePlayerFromUserAction(player: Player) {
    Logger.d("VideoInputTrace") {
        "pause_callback state=${player.playbackState} playing=${player.isPlaying} playWhenReady=${player.playWhenReady}"
    }
    PlaybackUserActionTracker.recordAction(
        player = player,
        type = PlaybackUserActionType.PAUSE
    )
    player.pause()
}

internal fun applyPlaybackButtonUserAction(
    player: Player,
) {
    // Resolve from the player's current state instead of a UI snapshot that can lag one event.
    val shouldPause = shouldPauseForPlaybackToggle(
        isPlaying = player.isPlaying,
        playWhenReady = player.playWhenReady,
        playbackState = player.playbackState,
    )
    if (shouldPause && player.playbackState != Player.STATE_ENDED) {
        pausePlayerFromUserAction(player)
    } else {
        playPlayerFromUserAction(player)
    }
}

private fun playPlayerForUserIntent(
    player: Player,
    trackUserAction: Boolean,
    ensurePlayWhenReady: Boolean = true
) {
    if (trackUserAction) {
        PlaybackUserActionTracker.recordAction(
            player = player,
            type = PlaybackUserActionType.PLAY
        )
    }
    Logger.d(
        "VideoPlaybackUseCase",
        "USER_DBG playPlayerFromUserAction before: " +
            "state=${player.playbackState}, isPlaying=${player.isPlaying}, " +
            "playWhenReady=${player.playWhenReady}, mediaItemCount=${player.mediaItemCount}, pos=${player.currentPosition}"
    )
    val hasMediaItems = player.mediaItemCount > 0
    if (shouldPreparePlayerBeforeExplicitPlay(player.playbackState, hasMediaItems)) {
        player.prepare()
    }
    if (ensurePlayWhenReady && !player.playWhenReady) {
        player.playWhenReady = true
    }
    player.play()
    Logger.d(
        "VideoPlaybackUseCase",
        "USER_DBG playPlayerFromUserAction after: " +
            "state=${player.playbackState}, isPlaying=${player.isPlaying}, " +
            "playWhenReady=${player.playWhenReady}, pos=${player.currentPosition}"
    )
}

internal fun shouldResumePlaybackAfterUserSeek(
    playWhenReadyBeforeSeek: Boolean,
    playbackStateBeforeSeek: Int
): Boolean {
    return playWhenReadyBeforeSeek || playbackStateBeforeSeek == Player.STATE_ENDED
}

internal fun seekPlayerFromUserAction(
    player: Player,
    positionMs: Long,
    shouldResumePlaybackOverride: Boolean? = null,
    seekExactly: Boolean = false,
) {
    val shouldResume = shouldResumePlaybackOverride ?: shouldResumePlaybackAfterUserSeek(
        playWhenReadyBeforeSeek = player.playWhenReady,
        playbackStateBeforeSeek = player.playbackState
    )
    Logger.d(
        "VideoPlaybackUseCase",
        "USER_DBG seekPlayerFromUserAction: target=$positionMs, shouldResume=$shouldResume, " +
            "beforeState=${player.playbackState}, beforePlaying=${player.isPlaying}, beforePwr=${player.playWhenReady}"
    )
    PlaybackMediaCache.logSeek(
        targetPositionMs = positionMs,
        currentPositionMs = player.currentPosition,
        bufferedPositionMs = player.bufferedPosition,
        durationMs = player.duration.coerceAtLeast(0L)
    )
    if (shouldResume) {
        player.playWhenReady = true
    }
    val exactPlayer = (player as? ExoPlayer).takeIf { seekExactly }
    if (exactPlayer == null) {
        player.seekTo(positionMs)
    } else {
        val previous = exactPlayer.seekParameters
        exactPlayer.setSeekParameters(SeekParameters.EXACT)
        try {
            exactPlayer.seekTo(positionMs)
        } finally {
            exactPlayer.setSeekParameters(previous)
        }
    }
    if (shouldResume) {
        playPlayerForUserIntent(
            player = player,
            trackUserAction = false,
            ensurePlayWhenReady = false
        )
    }
}

internal fun shouldPauseForPlaybackToggle(
    isPlaying: Boolean,
    playWhenReady: Boolean,
    playbackState: Int
): Boolean {
    return playWhenReady && (isPlaying || playbackState == Player.STATE_BUFFERING)
}

internal fun togglePlayerPlaybackFromUserAction(player: Player) {
    Logger.d(
        "VideoPlaybackUseCase",
        "USER_DBG togglePlayerPlaybackFromUserAction before: " +
            "state=${player.playbackState}, isPlaying=${player.isPlaying}, playWhenReady=${player.playWhenReady}, pos=${player.currentPosition}"
    )
    if (player.playbackState == Player.STATE_ENDED) {
        Logger.d(
            "VideoPlaybackUseCase",
            "USER_DBG togglePlayerPlaybackFromUserAction restart from beginning"
        )
        player.seekTo(0L)
        playPlayerFromUserAction(player)
        return
    }
    if (
        shouldPauseForPlaybackToggle(
            isPlaying = player.isPlaying,
            playWhenReady = player.playWhenReady,
            playbackState = player.playbackState
        )
    ) {
        pausePlayerFromUserAction(player)
        Logger.d(
            "VideoPlaybackUseCase",
            "USER_DBG togglePlayerPlaybackFromUserAction paused: " +
                "state=${player.playbackState}, isPlaying=${player.isPlaying}, playWhenReady=${player.playWhenReady}, pos=${player.currentPosition}"
        )
        return
    }
    playPlayerFromUserAction(player)
}

class VideoPlaybackUseCase(
    private var progressManager: PlaybackProgressManager = PlaybackProgressManager(),
    private val qualityManager: QualityManager = QualityManager(),
    private val videoTrackFilter: (List<DashVideo>) -> List<DashVideo> = { tracks ->
        com.android.purebilibili.core.util.VideoTrackCapabilities.filterForPlayback(
            checkNotNull(NetworkModule.appContext), tracks,
        )
    },
) {

    companion object {
        private const val API_ONLY_VISIBLE_QUALITY_FLOOR = 80
        private const val PREMIUM_API_ONLY_QUALITY_FLOOR = 112
    }

    internal data class QualityMergeResult(
        val switchableQualities: List<Int>,
        val apiOnlyHighQualities: List<Int>,
        val mergedQualityIds: List<Int>
    )

    internal data class QualitySelectionState(
        val qualityIds: List<Int>,
        val qualityLabels: List<String>,
        val switchableQualityIds: List<Int>
    )
    
    private var exoPlayer: ExoPlayer? = null
    private var appContext: Context? = null
    
    /**
     * Initialize with context for persistent progress storage
     */
    fun initWithContext(context: android.content.Context) {
        appContext = context.applicationContext
        progressManager = PlaybackProgressManager.getInstance(context)
    }
    
    /**
     * Attach ExoPlayer instance
     */
    fun attachPlayer(player: ExoPlayer) {
        exoPlayer = player
        com.android.purebilibili.core.player.PlayerVolumeController.applyPreferredVolume(player)
    }
    
    private suspend fun loadPlaybackHistory(info: ViewInfo): PlayerInfoData? =
        com.android.purebilibili.data.repository.HistoryRepository
            .getPlaybackHistory(info.bvid, info.cid)
            .onFailure { Logger.w("VideoPlaybackUseCase", "播放历史读取失败", it) }
            .getOrNull()

    /**
     * Load video data
     * 
     * @param defaultQuality 网络感知的默认清晰度 (WiFi=80/1080P, Mobile=64/720P)
     * @param aid [修复] 视频 aid，用于移动端推荐流（可能只返回 aid）
     */
    suspend fun loadVideo(
        bvid: String,
        aid: Long = 0,  // [修复] 新增 aid 参数
        cid: Long = 0L,
        defaultQuality: Int = 64,
        audioQualityPreference: Int = -1,

        videoCodecPreference: String = "hev1",
        videoSecondCodecPreference: String = "avc1",
        audioLang: String? = null, // [New] AI Translation Language

        playWhenReady: Boolean = true,  // [Added] Control auto-play
        isAv1SupportedOverride: Boolean? = null,
        isHdrSupportedOverride: Boolean? = null,
        isDolbyVisionSupportedOverride: Boolean? = null,
        onProgress: (String) -> Unit = {},
        onVideoInfo: (ViewInfo) -> Unit = {},
        videoInfoLoader: (suspend () -> Result<ViewInfo>)? = null,
        onPlaybackSelectionReady: suspend (Long, PlaybackSelectionResult) -> Unit = { _, _ -> },
        playbackSpeedOverride: Float? = null,
        onDataLoadStage: (PlaybackDataLoadStage) -> Unit = {},
    ): VideoLoadResult {
        try {
            //  [风控冷却] 检查是否处于冷却期
            val videoIdentifier = bvid.ifEmpty { "aid:$aid" }
            when (val cooldownStatus = PlaybackCooldownManager.getCooldownStatus(videoIdentifier)) {
                is CooldownStatus.GlobalCooldown -> {
                    Logger.w("VideoPlaybackUseCase", "⏳ 全局冷却中，跳过请求: ${cooldownStatus.remainingMinutes}分${cooldownStatus.remainingSeconds}秒")
                    return VideoLoadResult.Error(
                        error = VideoLoadError.GlobalCooldown(
                            cooldownStatus.remainingMs, 
                            PlaybackCooldownManager.getConsecutiveFailures()
                        ),
                        canRetry = false
                    )
                }
                is CooldownStatus.VideoCooldown -> {
                    Logger.w("VideoPlaybackUseCase", "⏳ 视频冷却中: $videoIdentifier，剩余 ${cooldownStatus.remainingMinutes}分${cooldownStatus.remainingSeconds}秒")
                    return VideoLoadResult.Error(
                        error = VideoLoadError.RateLimited(cooldownStatus.remainingMs, videoIdentifier),
                        canRetry = false
                    )
                }
                is CooldownStatus.Ready -> {
                    // 可以继续请求
                }
            }
            
            onProgress("Loading video info...")
            
            // 起播链路仅获取播放所需信息和地址，相关推荐由 ViewModel 独立加载。
            // 表情映射在首帧链路中跳过，避免自动播放起播被非关键请求阻塞。
            val (detailResult, emoteMap) = coroutineScope {
                val bootstrapCid = resolvePlaybackBootstrapCid(
                    requestCid = cid,
                    cachedCid = VideoRepository.cachedVideoCid(bvid, aid)
                )
                val bootstrapMode = resolvePlaybackBootstrapMode(
                    bvid = bvid,
                    cid = bootstrapCid
                )
                val emoteMap = if (com.android.purebilibili.data.repository.shouldFetchCommentEmoteMapOnVideoLoad()) {
                    com.android.purebilibili.data.repository.CommentRepository.getEmoteMap()
                } else {
                    emptyMap()
                }

                val earlyPlayUrl = if (bootstrapMode == PlaybackBootstrapMode.DETAIL_AND_PLAYURL_PARALLEL) {
                    async {
                        VideoRepository.getInitialPlayback(
                            bvid = bvid,
                            cid = bootstrapCid,
                            targetQuality = defaultQuality,
                            audioLang = audioLang,
                        )
                    }
                } else null
                val detail = videoInfoLoader?.invoke() ?: VideoRepository.getVideoInfoOnly(
                    bvid = bvid,
                    aid = aid,
                    requestedCid = cid,
                )
                val confirmed = detail.fold(
                    onSuccess = { info ->
                        onVideoInfo(info)
                        loadConfirmedPlaybackData(
                            info = info,
                            loadPlayData = {
                                if (earlyPlayUrl != null && info.bvid == bvid && info.cid == bootstrapCid) {
                                    earlyPlayUrl.await()
                                } else {
                                    earlyPlayUrl?.cancel()
                                    VideoRepository.getInitialPlayback(
                                        bvid = info.bvid,
                                        cid = info.cid,
                                        targetQuality = defaultQuality,
                                        audioLang = audioLang,
                                    )
                                }
                            },
                            loadHistory = ::loadPlaybackHistory,
                            selectPlayback = { data ->
                                withContext(Dispatchers.Default) {
                                    resolveInitialPlaybackSelection(
                                        data = data,
                                        defaultQuality = defaultQuality,
                                        audioQuality = audioQualityPreference,
                                        speed = playbackSpeedOverride ?: 1f,
                                        codec = videoCodecPreference,
                                        secondCodec = videoSecondCodecPreference,
                                        av1Supported = isAv1SupportedOverride,
                                        hdrSupported = isHdrSupportedOverride,
                                        dolbyVisionSupported = isDolbyVisionSupportedOverride,
                                    )
                                }
                            },
                            onStage = onDataLoadStage,
                            onPlaybackSelectionReady = onPlaybackSelectionReady,
                        )
                    },
                    onFailure = {
                        earlyPlayUrl?.cancel()
                        Result.failure(it)
                    },
                )
                confirmed to emoteMap
            }

            return detailResult.fold(
                onSuccess = { (info, playData, history, selection, qualitySupplement) ->
                    PlaybackCooldownManager.recordSuccess(bvid)
                    
                    val isLogin = VideoRepository.isPlaybackLoggedIn()
                    val isVip = VideoRepository.isPlaybackVip()
                    Logger.d("VideoPlaybackUseCase") {
                        buildPlaybackSelectionSummary(
                            bvid = info.bvid.ifBlank { bvid },
                            cid = info.cid,
                            defaultQuality = defaultQuality,
                            targetQuality = selection.targetQuality,
                            returnedQuality = playData.quality,
                            selectedDashQuality = selection.actualQuality.takeIf { selection.isDashPlayback },
                            selectedDashCodec = selection.videoCodec,
                            selectedDashBandwidth = selection.videoBandwidth,
                            selectedAudioBandwidth = selection.audioBandwidth,
                            mergedQualityIds = selection.qualityIds,
                            isLoggedIn = isLogin,
                            isVip = isVip
                        )
                    }
                    
                    // 首屏只同步读取主账号会话缓存，不等待交互网络请求。
                    val cachedFollow = if (isLogin) ActionRepository.cachedFollowStatus(info.owner.mid) else false
                    val cachedLike = if (isLogin) ActionRepository.cachedLikeStatus(info.aid) else false
                    val isFollowing = cachedFollow ?: false
                    val isLiked = cachedLike ?: false
                    val isFavorited = false
                    val coinCount = 0
                    
                    VideoLoadResult.Success(
                        info = info,
                        playUrl = selection.videoUrl,
                        audioUrl = selection.audioUrl,
                        related = emptyList(),
                        quality = selection.actualQuality,
                        resolvedTargetQuality = selection.targetQuality,
                        qualityIds = selection.qualityIds,
                        qualityLabels = selection.qualityLabels,
                        vipQualityIds = selection.vipQualityIds,
                        switchableQualityIds = selection.switchableQualityIds,
                        cachedDashVideos = selection.cachedDashVideos,
                        cachedDashAudios = selection.cachedDashAudios,
                        cachedDash = selection.cachedDash,
                        requestedAudioQuality = selection.requestedAudioQuality,
                        selectedAudioQuality = selection.selectedAudioQuality,
                        availableAudioQualities = selection.availableAudioQualities,
                        audioFallbackReason = selection.audioFallbackReason,
                        emoteMap = emoteMap,
                        isLoggedIn = isLogin,
                        isVip = isVip,
                        isFollowing = isFollowing,
                        isFavorited = isFavorited,
                        isLiked = isLiked,
                        likeStatusKnown = cachedLike != null,
                        followStatusKnown = cachedFollow != null,

                        coinCount = coinCount,
                        duration = resolveVideoLoadDurationMs(
                            playUrlDurationMs = playData.timelength,
                            info = info
                        ),
                        aiAudio = playData.aiAudio,
                        curAudioLang = playData.curLanguage,
                        adaptiveDashSource = selection.adaptiveDashSource,
                        lastPlayCid = history?.lastPlayCid ?: playData.lastPlayCid ?: 0L,
                        qualitySupplement = qualitySupplement,
                        serverPositionMs = history?.resumePositionMs(info.cid),
                        vibrationFileUrl = playData.vibrationFileUrl ?: history?.vibrationFileUrl,
                    )
                },
                onFailure = { e ->
                    val error = if (e is NoPlayableStreamException) VideoLoadError.PlayUrlEmpty
                        else VideoLoadError.fromException(e)
                    // 内容跳转及已确认的观看限制不属于请求风控失败。
                    if (error.isRetryable()) {
                        PlaybackCooldownManager.recordFailure(bvid, e.message ?: "unknown")
                    }
                    VideoLoadResult.Error(
                        error = error,
                        canRetry = error.isRetryable()
                    )
                }
            )

        } catch (e: kotlinx.coroutines.CancellationException) {
            Logger.d("VideoPlaybackUseCase", "🚫 加载已取消: $bvid")
            throw e
        } catch (e: Exception) {
            val error = VideoLoadError.fromException(e)
            if (error.isRetryable()) {
                PlaybackCooldownManager.recordFailure(bvid, e.message ?: "exception")
            }
            return VideoLoadResult.Error(
                error = error,
                canRetry = error.isRetryable()
            )
        }
    }
    
    /**
     * Get cached position for video
     */
    fun getCachedPosition(bvid: String, cid: Long = 0L): Long {
        return progressManager.getCachedPosition(bvid, cid)
    }
    
    /**
     * Save current playback position
     */
    fun savePosition(bvid: String, cid: Long = 0L) {
        val player = exoPlayer ?: return
        if (bvid.isNotEmpty() && player.currentPosition > 0) {
            progressManager.savePosition(
                bvid = bvid,
                cid = cid,
                positionMs = player.currentPosition,
                // 传时长才能按阈值清掉片尾进度。
                durationMs = player.duration.coerceAtLeast(0L)
            )
        }
    }
    
    /**
     * Play video with DASH format
     */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun playDashVideo(
        videoUrl: String,
        audioUrl: String?,
        seekTo: Long = 0L,
        playWhenReady: Boolean = true,
        cdnCacheKeysByUrl: Map<String, String> = emptyMap()
    ) {
        playDashVideo(
            videoUrl = videoUrl,
            audioUrl = audioUrl,
            adaptiveDashSource = null,
            seekTo = seekTo,
            playWhenReady = playWhenReady,
            cdnCacheKeysByUrl = cdnCacheKeysByUrl
        )
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun playDashVideo(
        videoUrl: String,
        audioUrl: String?,
        adaptiveDashSource: AdaptiveDashPlaybackSource?,
        seekTo: Long = 0L,
        playWhenReady: Boolean = true,
        cdnCacheKeysByUrl: Map<String, String> = emptyMap()
    ) {
        val player = exoPlayer ?: return
        com.android.purebilibili.core.player.PlayerVolumeController.applyPreferredVolume(player)

        val dashSegmentRequestsEnabled = resolveDashSegmentRequestsEnabled()
        val finalSource = if (
            shouldUseAdaptiveDashPlayback(
                adaptiveDashSource = adaptiveDashSource,
                audioUrl = audioUrl,
                dashSegmentRequestsEnabled = dashSegmentRequestsEnabled
            )
        ) {
            createAdaptiveDashMediaSource(adaptiveDashSource, cdnCacheKeysByUrl)
                ?: createLegacyDashMediaSource(videoUrl, audioUrl, cdnCacheKeysByUrl)
        } else {
            createLegacyDashMediaSource(videoUrl, audioUrl, cdnCacheKeysByUrl)
        }

        releaseVideoDecoderIfPreferenceChanged(player)
        player.setMediaSource(finalSource)
        player.playWhenReady = playWhenReady
        if (seekTo > 0) {
            player.seekTo(seekTo)
        }
        if (shouldPreparePlayerOnLoad(playWhenReady)) {
            player.prepare()
        }
        applyPlaybackIntentAfterSourceChange(
            player = player,
            playWhenReady = playWhenReady
        )
    }
    
    /** 复用的播放器在硬解开关变更后先释放旧解码器，随后 prepare 时按新偏好重新选择。 */
    private fun releaseVideoDecoderIfPreferenceChanged(player: ExoPlayer) {
        val context = appContext ?: NetworkModule.appContext ?: return
        val preferHardware = PlayerSettingsCache.isHwDecodeEnabled(context)
        if (VideoDecoderDiagnostics.observe(player).value.decoderPreferenceDiffersFrom(preferHardware)) {
            player.stop()
        }
    }

    /**
     * Play simple video URL
     */
    fun playVideo(url: String, seekTo: Long = 0L, playWhenReady: Boolean = true) {
        val player = exoPlayer ?: return
        com.android.purebilibili.core.player.PlayerVolumeController.applyPreferredVolume(player)
        
        val mediaItem = MediaItem.fromUri(url)
        releaseVideoDecoderIfPreferenceChanged(player)
        player.setMediaItem(mediaItem)
        player.playWhenReady = playWhenReady
        if (seekTo > 0) {
            player.seekTo(seekTo)
        }
        if (shouldPreparePlayerOnLoad(playWhenReady)) {
            player.prepare()
        }
        applyPlaybackIntentAfterSourceChange(
            player = player,
            playWhenReady = playWhenReady
        )
    }
    
    /**
     * Change quality using cached DASH streams
     */
    fun changeQualityFromCache(
        qualityId: Int,
        cachedVideos: List<DashVideo>,
        cachedAudios: List<DashAudio>,
        cachedDash: Dash? = null,
        currentPos: Long,
        durationMs: Long = 0L,
        playbackQualityMode: PlaybackQualityMode = PlaybackQualityMode.AUTO,
        audioQualityPreference: Int = -1, // [新增] 传入音频偏好
        playbackSpeed: Float = 1.0f,
        videoCodecPreference: String = "hev1",
        videoSecondCodecPreference: String = "avc1",
        isHevcSupported: Boolean = MediaUtils.isHevcSupportedForPlayback(
            appContext ?: NetworkModule.appContext
        ),
        isAv1Supported: Boolean = MediaUtils.isAv1SupportedForPlayback(
            appContext ?: NetworkModule.appContext
        ),
        isDolbyVisionSupported: Boolean = MediaUtils.isDolbyVisionSupported(
            appContext ?: NetworkModule.appContext
        ),
        isDolbyAudioSupported: Boolean =
            MediaUtils.isDolbyAtmosAudioSupported(),
        isDolbyAudioSoftwareDecoded: Boolean =
            MediaUtils.isDolbySoftwareAudioDecoderRequired(),
        playWhenReady: Boolean = true,
        applyToPlayer: Boolean = true
    ): QualitySwitchResult? {
        if (cachedVideos.isEmpty()) {
            Logger.d("VideoPlaybackUseCase", " changeQualityFromCache: cache is EMPTY, returning null")
            return null
        }
        val effectivePlaybackQualityMode = if (
            playbackQualityMode is PlaybackQualityMode.AUTO && qualityId > 0
        ) {
            PlaybackQualityMode.LOCKED(qualityId)
        } else {
            playbackQualityMode
        }
        
        //  [调试] 输出缓存中的所有画质
        val availableIds = cachedVideos.filter { it.getValidUrl().isNotBlank() }
            .map { it.id }.distinct().sortedDescending()
        Logger.d("VideoPlaybackUseCase", " changeQualityFromCache: target=$qualityId, available=$availableIds")

        val requestedQuality = qualityId.takeIf { it > 0 } ?: availableIds.firstOrNull() ?: return null
        val playableVideos = videoTrackFilter(cachedVideos)
        val exactQualityVideos = if (effectivePlaybackQualityMode is PlaybackQualityMode.AUTO) {
            playableVideos
        } else {
            playableVideos.filter { it.id == requestedQuality }
        }
        if (exactQualityVideos.isEmpty()) {
            Logger.d("VideoPlaybackUseCase", " Cache exact match missing for $qualityId, fallback to API")
            return null
        }

        val dvCodecPredicate = MediaUtils.dolbyVisionCodecPredicate(appContext ?: NetworkModule.appContext)
        val match = Dash(video = exactQualityVideos).getBestVideo(
            targetQn = requestedQuality,
            preferCodec = videoCodecPreference,
            secondPreferCodec = videoSecondCodecPreference,
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            isDolbyVisionSupported = isDolbyVisionSupported,
            isDolbyVisionCodecSupported = dvCodecPredicate,
        ) ?: run {
            Logger.d("VideoPlaybackUseCase", " Cache exact match has no playable URL for $qualityId")
            return null
        }

        Logger.d(
            "VideoPlaybackUseCase",
            " Match found in cache: quality=${match.id}, codec=${match.codecs.ifBlank { "unknown" }}"
        )
        val videoUrl = match.getValidUrl()
        
        val dashCatalog = cachedDash ?: Dash(video = cachedVideos, audio = cachedAudios)
        val candidates = collectAudioStreamCandidates(dashCatalog, isDolbyAudioSupported, isDolbyAudioSoftwareDecoded)
        val audioSelection = resolveAudioStreamSelection(candidates, audioQualityPreference, playbackSpeed)
        val dashAudio = audioSelection.selected?.track
         
        val audioUrl = dashAudio?.getValidUrl()
        val adaptiveDashSource = buildAdaptiveDashPlaybackSource(
            durationMs = durationMs,
            minBufferTimeMs = 1500L,
            dash = dashCatalog.copy(video = playableVideos),
            targetQuality = requestedQuality,
            audioQualityPreference = audioSelection.effectivePreferenceId,
            videoCodecPreference = videoCodecPreference,
            videoSecondCodecPreference = videoSecondCodecPreference,
            playbackQualityMode = effectivePlaybackQualityMode,
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            isDolbyVisionSupported = isDolbyVisionSupported,
            isDolbyAudioSupported = isDolbyAudioSupported,
            isDolbyVisionCodecSupported = dvCodecPredicate,
        )
        if (videoUrl.isNotEmpty()) {
            if (applyToPlayer) {
                playDashVideo(
                    videoUrl = videoUrl,
                    audioUrl = audioUrl,
                    adaptiveDashSource = adaptiveDashSource,
                    seekTo = currentPos,
                    playWhenReady = playWhenReady
                )
            }
            return QualitySwitchResult(
                videoUrl = videoUrl,
                audioUrl = audioUrl,
                actualQuality = match.id,
                wasFallback = false,
                adaptiveDashSource = adaptiveDashSource,
                cachedDashVideos = cachedVideos,
                cachedDashAudios = candidates.map { it.track },
                cachedDash = dashCatalog,
                requestedAudioQuality = audioSelection.requestedPreferenceId,
                selectedAudioQuality = audioSelection.selectedPreferenceId,
                availableAudioQualities = audioSelection.availableOptions,
                audioFallbackReason = audioSelection.fallbackReason,
                switchableQualityIds = availableIds
            )
        }
        
        //  [降级逻辑] 缓存中没有目标画质，需要返回 null 让调用者请求 API
        Logger.d("VideoPlaybackUseCase", " Target quality $qualityId not in cache, returning null to trigger API request")
        return null
    }
    
    /**
     * Change quality via API request
     */
    suspend fun changeQualityFromApi(
        bvid: String,
        cid: Long,
        qualityId: Int,
        currentPos: Long,
        playbackQualityMode: PlaybackQualityMode = PlaybackQualityMode.AUTO,
        audioQualityPreference: Int = -1, // [新增] 传入音频偏好
        playbackSpeed: Float = 1.0f,
        videoCodecPreference: String = "hev1",
        videoSecondCodecPreference: String = "avc1",
        isHevcSupported: Boolean = MediaUtils.isHevcSupportedForPlayback(
            appContext ?: NetworkModule.appContext
        ),
        isAv1Supported: Boolean = MediaUtils.isAv1SupportedForPlayback(
            appContext ?: NetworkModule.appContext
        ),
        isDolbyVisionSupported: Boolean = MediaUtils.isDolbyVisionSupported(
            appContext ?: NetworkModule.appContext
        ),
        isDolbyAudioSupported: Boolean =
            MediaUtils.isDolbyAtmosAudioSupported(),
        isDolbyAudioSoftwareDecoded: Boolean =
            MediaUtils.isDolbySoftwareAudioDecoderRequired(),
        playWhenReady: Boolean = true,
        applyToPlayer: Boolean = true
    ): QualitySwitchResult? {
        Logger.d("VideoPlaybackUseCase", " changeQualityFromApi: bvid=$bvid, cid=$cid, target=$qualityId")
        val effectivePlaybackQualityMode = if (
            playbackQualityMode is PlaybackQualityMode.AUTO && qualityId > 0
        ) {
            PlaybackQualityMode.LOCKED(qualityId)
        } else {
            playbackQualityMode
        }
        
        val playUrlData = VideoRepository.getPlayUrlData(bvid, cid, qualityId) ?: run {
            Logger.d("VideoPlaybackUseCase", " getPlayUrlData returned null")
            return null
        }
        
        //  [调试] 输出 API 返回的画质信息
        val returnedQuality = playUrlData.quality
        val acceptQualities = playUrlData.accept_quality
        val dashVideoIds = playUrlData.dash?.video?.map { it.id }?.distinct()?.sortedDescending()
        Logger.d("VideoPlaybackUseCase", " API returned: quality=$returnedQuality, accept_quality=$acceptQualities")
        Logger.d("VideoPlaybackUseCase", " DASH videos available: $dashVideoIds")

        val selection = resolvePlaybackSelection(
            playUrlData = playUrlData,
            targetQuality = qualityId,
            audioQualityPreference = audioQualityPreference,
            playbackSpeed = playbackSpeed,
            videoCodecPreference = videoCodecPreference,
            videoSecondCodecPreference = videoSecondCodecPreference,
            playbackQualityMode = effectivePlaybackQualityMode,
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            isDolbyVisionSupported = isDolbyVisionSupported,
            isDolbyAudioSupported = isDolbyAudioSupported,
            isDolbyAudioSoftwareDecoded = isDolbyAudioSoftwareDecoded
        ) ?: run {
            Logger.d("VideoPlaybackUseCase", " Video URL is empty")
            return null
        }
        
        if (applyToPlayer && selection.isDashPlayback) {
            playDashVideo(
                videoUrl = selection.videoUrl,
                audioUrl = selection.audioUrl,
                adaptiveDashSource = selection.adaptiveDashSource,
                seekTo = currentPos,
                playWhenReady = playWhenReady
            )
        } else if (applyToPlayer) {
            playVideo(selection.videoUrl, currentPos, playWhenReady = playWhenReady)
        }
        
        Logger.d("VideoPlaybackUseCase", " Quality switch result: target=$qualityId, actual=${selection.actualQuality}")
        
        return QualitySwitchResult(
            videoUrl = selection.videoUrl,
            audioUrl = selection.audioUrl,
            actualQuality = selection.actualQuality,
            wasFallback = selection.actualQuality != qualityId,
            adaptiveDashSource = selection.adaptiveDashSource,
            cachedDashVideos = selection.cachedDashVideos,
            cachedDashAudios = selection.cachedDashAudios,
            cachedDash = selection.cachedDash,
            requestedAudioQuality = selection.requestedAudioQuality,
            selectedAudioQuality = selection.selectedAudioQuality,
            availableAudioQualities = selection.availableAudioQualities,
            audioFallbackReason = selection.audioFallbackReason,
            switchableQualityIds = selection.switchableQualityIds,
            qualityIds = selection.qualityIds,
            qualityLabels = selection.qualityLabels,
            vipQualityIds = selection.vipQualityIds,
        )
    }
    
    /**
     * Get player current position
     */
    fun getCurrentPosition(): Long = exoPlayer?.currentPosition ?: 0L
    
    /**
     * Get player duration
     */
    fun getDuration(): Long {
        val duration = exoPlayer?.duration ?: 0L
        return if (duration < 0) 0L else duration
    }
    
    /**
     * Seek to position
     */
    fun seekTo(position: Long, resumePlayback: Boolean = false) {
        val player = exoPlayer ?: return
        if (resumePlayback) {
            seekPlayerFromUserAction(
                player = player,
                positionMs = position,
                shouldResumePlaybackOverride = true
            )
        } else {
            PlaybackMediaCache.logSeek(
                targetPositionMs = position,
                currentPositionMs = player.currentPosition,
                bufferedPositionMs = player.bufferedPosition,
                durationMs = player.duration.coerceAtLeast(0L)
            )
            player.seekTo(position)
        }
    }

    internal suspend fun resolveDownloadPlaybackSelection(
        playUrlData: PlayUrlData,
        targetQuality: Int,
        audioQualityPreference: Int,
    ): PlaybackSelectionResult? = withContext(Dispatchers.Default) {
        val context = appContext ?: NetworkModule.appContext
        val supportsDolbyVision = MediaUtils.isDolbyVisionSupported(context)
        if (targetQuality == 126 && !supportsDolbyVision) return@withContext null
        resolvePlaybackSelection(
            playUrlData = playUrlData,
            targetQuality = targetQuality,
            audioQualityPreference = audioQualityPreference,
            isDolbyVisionSupported = supportsDolbyVision,
        )?.takeIf { it.isDashPlayback && it.actualQuality == targetQuality && !it.audioUrl.isNullOrBlank() }
    }

    private fun resolveInitialPlaybackSelection(
        data: PlayUrlData,
        defaultQuality: Int,
        audioQuality: Int,
        speed: Float,
        codec: String,
        secondCodec: String,
        av1Supported: Boolean?,
        hdrSupported: Boolean?,
        dolbyVisionSupported: Boolean?,
    ): PlaybackSelectionResult? {
        val context = appContext ?: NetworkModule.appContext
        val dolbyVision = dolbyVisionSupported ?: MediaUtils.isDolbyVisionSupported(context)
        val target = when {
            defaultQuality >= 127 -> resolveAutoHighestTargetQuality(
                playableQualities = data.playableVideoQualityIds().ifEmpty { listOf(data.quality) },
                isHdrSupported = hdrSupported ?: MediaUtils.isHdrSupported(context),
                isDolbyVisionSupported = dolbyVision,
            )
            defaultQuality > 0 -> defaultQuality
            else -> data.quality
        }
        return resolvePlaybackSelection(
            playUrlData = data,
            targetQuality = target,
            audioQualityPreference = audioQuality,
            playbackSpeed = speed,
            videoCodecPreference = codec,
            videoSecondCodecPreference = secondCodec,
            isAv1Supported = av1Supported ?: MediaUtils.isAv1SupportedForPlayback(context),
            isDolbyVisionSupported = dolbyVision,
            lockSelectedQuality = true,
        )
    }

    fun resolvePlaybackSelection(
        playUrlData: PlayUrlData,
        targetQuality: Int,
        audioQualityPreference: Int = -1,
        playbackSpeed: Float = 1.0f,
        videoCodecPreference: String = "hev1",
        videoSecondCodecPreference: String = "avc1",
        playbackQualityMode: PlaybackQualityMode = PlaybackQualityMode.AUTO,
        isHevcSupported: Boolean = MediaUtils.isHevcSupportedForPlayback(
            appContext ?: NetworkModule.appContext
        ),
        isAv1Supported: Boolean = MediaUtils.isAv1SupportedForPlayback(
            appContext ?: NetworkModule.appContext
        ),
        isDolbyVisionSupported: Boolean = MediaUtils.isDolbyVisionSupported(
            appContext ?: NetworkModule.appContext
        ),
        isDolbyAudioSupported: Boolean =
            MediaUtils.isDolbyAtmosAudioSupported(),
        isDolbyAudioSoftwareDecoded: Boolean =
            MediaUtils.isDolbySoftwareAudioDecoderRequired(),
        allowPremiumApiOnlyQualities: Boolean = !VideoRepository.isAppApiCoolingDown(),
        lockSelectedQuality: Boolean = false,
    ): PlaybackSelectionResult? {
        val playableDash = playUrlData.dash?.let { dash ->
            val tracks = videoTrackFilter(dash.video)
            if (dash.video.isNotEmpty() && tracks.isEmpty()) return null
            dash.copy(video = tracks)
        }
        val dvCodecPredicate = MediaUtils.dolbyVisionCodecPredicate(appContext ?: NetworkModule.appContext)
        val dashVideo = playableDash?.getBestVideo(
            targetQuality,
            preferCodec = videoCodecPreference,
            secondPreferCodec = videoSecondCodecPreference,
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            isDolbyVisionSupported = isDolbyVisionSupported,
            isDolbyVisionCodecSupported = dvCodecPredicate,
        )
        val candidates = playUrlData.dash?.let { dash ->
            collectAudioStreamCandidates(dash, isDolbyAudioSupported, isDolbyAudioSoftwareDecoded)
        }
        val audioSelection = candidates?.let {
            resolveAudioStreamSelection(it, audioQualityPreference, playbackSpeed)
        }
        val dashAudio = audioSelection?.selected?.track
        val videoUrl = getValidVideoUrl(dashVideo, playUrlData)
        if (videoUrl.isBlank()) return null

        val qualitySelectionState = buildQualitySelectionState(
            apiQualities = playUrlData.advertisedVideoQualityIds(),
            dashVideoIds = playUrlData.playableVideoQualityIds(),
            allowPremiumApiOnlyQualities = allowPremiumApiOnlyQualities
        )
        val adaptiveDashSource = buildAdaptiveDashPlaybackSource(
            durationMs = playUrlData.timelength,
            minBufferTimeMs = playUrlData.dash?.minBufferTime?.times(1000f)?.toLong() ?: 1500L,
            dash = playableDash,
            targetQuality = targetQuality,
            audioQualityPreference = audioSelection?.effectivePreferenceId ?: audioQualityPreference,
            videoCodecPreference = videoCodecPreference,
            videoSecondCodecPreference = videoSecondCodecPreference,
            playbackQualityMode = if (lockSelectedQuality && dashVideo != null) {
                PlaybackQualityMode.LOCKED(dashVideo.id)
            } else playbackQualityMode,
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            isDolbyVisionSupported = isDolbyVisionSupported,
            isDolbyAudioSupported = isDolbyAudioSupported,
            isDolbyVisionCodecSupported = dvCodecPredicate,
        )
        return PlaybackSelectionResult(
            targetQuality = targetQuality,
            videoUrl = videoUrl,
            audioUrl = dashAudio?.getValidUrl(),
            actualQuality = dashVideo?.id ?: playUrlData.quality,
            isDashPlayback = dashVideo != null,
            adaptiveDashSource = adaptiveDashSource,
            cachedDashVideos = playUrlData.dash?.video ?: emptyList(),
            cachedDashAudios = candidates.orEmpty().map { it.track },
            cachedDash = playUrlData.dash,
            requestedAudioQuality = audioSelection?.requestedPreferenceId ?: audioQualityPreference,
            selectedAudioQuality = audioSelection?.selectedPreferenceId ?: -1,
            availableAudioQualities = audioSelection?.availableOptions.orEmpty(),
            audioFallbackReason = audioSelection?.fallbackReason,
            switchableQualityIds = qualitySelectionState.switchableQualityIds,
            qualityIds = qualitySelectionState.qualityIds,
            qualityLabels = qualitySelectionState.qualityLabels,
            vipQualityIds = playUrlData.vipVideoQualityIds(),
            videoCodec = dashVideo?.codecs,
            videoBandwidth = dashVideo?.bandwidth,
            audioBandwidth = dashAudio?.bandwidth
        )
    }

    private fun buildAdaptiveDashPlaybackSource(
        durationMs: Long,
        minBufferTimeMs: Long,
        dash: Dash?,
        targetQuality: Int,
        audioQualityPreference: Int,
        videoCodecPreference: String,
        videoSecondCodecPreference: String,
        playbackQualityMode: PlaybackQualityMode,
        isHevcSupported: Boolean,
        isAv1Supported: Boolean,
        isDolbyVisionSupported: Boolean,
        isDolbyAudioSupported: Boolean,
        isDolbyVisionCodecSupported: ((String) -> Boolean)? = null,
    ): AdaptiveDashPlaybackSource? {
        val adaptiveTrackSet = dash?.let { sourceDash ->
            buildAdaptiveDashTrackSet(
                dash = sourceDash,
                mode = playbackQualityMode,
                autoQualityCap = targetQuality,
                preferredAudioQuality = audioQualityPreference,
                preferredVideoCodec = videoCodecPreference,
                secondaryVideoCodec = videoSecondCodecPreference,
                isHevcSupported = isHevcSupported,
                isAv1Supported = isAv1Supported,
                isDolbyVisionSupported = isDolbyVisionSupported,
                isDolbyAudioSupported = isDolbyAudioSupported,
                isDolbyVisionCodecSupported = isDolbyVisionCodecSupported,
            )
        } ?: return null

        if (adaptiveTrackSet.videoTracks.isEmpty()) return null

        return AdaptiveDashPlaybackSource(
            manifest = buildLocalDashManifest(
                durationMs = durationMs,
                minBufferTimeMs = minBufferTimeMs,
                videoTracks = adaptiveTrackSet.videoTracks,
                audioTracks = adaptiveTrackSet.audioTracks
            ),
            videoTracks = adaptiveTrackSet.videoTracks,
            audioTracks = adaptiveTrackSet.audioTracks,
            playbackQualityMode = playbackQualityMode
        )
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun createLegacyDashMediaSource(
        videoUrl: String,
        audioUrl: String?,
        cdnCacheKeysByUrl: Map<String, String>
    ): MediaSource {
        val headers = mapOf(
            "Referer" to "https://www.bilibili.com",
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
        )
        val upstreamFactory = com.android.purebilibili.core.player.PlaybackHttpDataSourceFactory.create(
            headers = headers,
        )
        val dataSourceFactory = buildCachedPlaybackDataSourceFactory(upstreamFactory, cdnCacheKeysByUrl)

        val mediaSourceFactory = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(dataSourceFactory)
        val videoSource = mediaSourceFactory.createMediaSource(MediaItem.fromUri(videoUrl))

        return if (audioUrl != null) {
            val audioSource = mediaSourceFactory.createMediaSource(MediaItem.fromUri(audioUrl))
            androidx.media3.exoplayer.source.MergingMediaSource(videoSource, audioSource)
        } else {
            videoSource
        }
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun createAdaptiveDashMediaSource(
        adaptiveDashSource: AdaptiveDashPlaybackSource?,
        cdnCacheKeysByUrl: Map<String, String>
    ): MediaSource? {
        val source = adaptiveDashSource ?: return null
        val context = appContext ?: NetworkModule.appContext ?: return null
        val headers = mapOf(
            "Referer" to "https://www.bilibili.com",
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
        )
        val upstreamFactory = com.android.purebilibili.core.player.PlaybackHttpDataSourceFactory.create(
            headers = headers,
        )
        val dataSourceFactory = androidx.media3.datasource.DefaultDataSource.Factory(
            context,
            PlaybackMediaCache.buildCdnOptimizedDataSourceFactory(
                context = context,
                upstreamFactory = upstreamFactory,
                cacheKeysByUrl = cdnCacheKeysByUrl
            )
        )
        val mediaItem = MediaItem.Builder()
            .setUri(IN_MEMORY_DASH_MANIFEST_URI)
            .setMimeType(MimeTypes.APPLICATION_MPD)
            .build()
        // 清单从内存加载；分片仍使用原有 CDN 优化与缓存，不在起播线程读写清单文件。
        return DashMediaSource.Factory(
            DefaultDashChunkSource.Factory(dataSourceFactory),
            createInMemoryDashManifestDataSourceFactory(source.manifest),
        ).createMediaSource(mediaItem)
    }

    private fun buildCachedPlaybackDataSourceFactory(
        upstreamFactory: DataSource.Factory,
        cdnCacheKeysByUrl: Map<String, String> = emptyMap()
    ): DataSource.Factory {
        val context = appContext ?: NetworkModule.appContext ?: return upstreamFactory
        return PlaybackMediaCache.buildCdnOptimizedDataSourceFactory(
            context = context,
            upstreamFactory = upstreamFactory,
            cacheKeysByUrl = cdnCacheKeysByUrl
        )
    }

    private fun resolveDashSegmentRequestsEnabled(): Boolean {
        val context = appContext ?: NetworkModule.appContext ?: return true
        return PlayerSettingsCache.isDashSegmentRequestsEnabled(context)
    }

    private fun getValidVideoUrl(dashVideo: DashVideo?, playData: PlayUrlData): String {
        return dashVideo?.getValidUrl()?.takeIf { it.isNotEmpty() }
            ?: playData.dash?.video?.firstOrNull()?.getValidUrl()?.takeIf { it.isNotEmpty() }
            ?: playData.dash?.video?.firstOrNull()?.backupUrl?.firstOrNull()?.takeIf { it.isNotEmpty() }
            ?: playData.durl?.firstOrNull()?.getValidUrl()?.takeIf { it.isNotEmpty() }
            ?: ""
    }

    internal fun mergeQualityOptions(
        apiQualities: List<Int>,
        dashVideoIds: List<Int>,
        allowPremiumApiOnlyQualities: Boolean = true
    ): QualityMergeResult {
        val normalizedApi = apiQualities.distinct().sortedDescending()
        val normalizedDash = dashVideoIds.distinct().sortedDescending()

        // Keep API-advertised login-tier qualities visible so users can re-fetch 1080P+ even when
        // the first DASH payload is temporarily capped at 720P.
        val apiOnlyHighQualities = normalizedApi.filter { qualityId ->
            qualityId >= API_ONLY_VISIBLE_QUALITY_FLOOR &&
                qualityId !in normalizedDash &&
                (qualityId < PREMIUM_API_ONLY_QUALITY_FLOOR || allowPremiumApiOnlyQualities)
        }

        val mergedQualityIds = (normalizedApi + normalizedDash)
            .distinct()
            .sortedDescending()
            .filter { qualityId ->
                qualityId in normalizedDash ||
                    qualityId < PREMIUM_API_ONLY_QUALITY_FLOOR ||
                    allowPremiumApiOnlyQualities
            }
        val switchableQualities = normalizedDash

        return QualityMergeResult(
            switchableQualities = switchableQualities,
            apiOnlyHighQualities = apiOnlyHighQualities,
            mergedQualityIds = mergedQualityIds
        )
    }

    internal fun buildQualitySelectionState(
        apiQualities: List<Int>,
        dashVideoIds: List<Int>,
        allowPremiumApiOnlyQualities: Boolean = true
    ): QualitySelectionState {
        val qualityMergeResult = mergeQualityOptions(
            apiQualities = apiQualities,
            dashVideoIds = dashVideoIds,
            allowPremiumApiOnlyQualities = allowPremiumApiOnlyQualities
        )
        val mergedQualityIds = qualityMergeResult.mergedQualityIds
        return QualitySelectionState(
            qualityIds = mergedQualityIds,
            qualityLabels = mergedQualityIds.map(qualityManager::getQualityLabel),
            switchableQualityIds = qualityMergeResult.switchableQualities
        )
    }

    internal fun resolveAutoHighestTargetQuality(
        playableQualities: List<Int>,
        isHdrSupported: Boolean,
        isDolbyVisionSupported: Boolean
    ): Int {
        // Discovery already carries the authenticated account's actual streams.
        // Local VIP/login caches must not cap an exact playable representation.
        return playableQualities.filter { qn ->
            when (qn) {
                126 -> isDolbyVisionSupported
                125, 129 -> isHdrSupported
                else -> qn > 0
            }
        }.maxOrNull() ?: 64
    }

    internal fun buildPlaybackSelectionSummary(
        bvid: String,
        cid: Long,
        defaultQuality: Int,
        targetQuality: Int,
        returnedQuality: Int,
        selectedDashQuality: Int?,
        selectedDashCodec: String? = null,
        selectedDashBandwidth: Int? = null,
        selectedAudioBandwidth: Int? = null,
        mergedQualityIds: List<Int>,
        isLoggedIn: Boolean,
        isVip: Boolean
    ): String {
        val streamSummary = buildString {
            if (!selectedDashCodec.isNullOrBlank()) {
                append(" selectedCodec=$selectedDashCodec")
            }
            if (selectedDashBandwidth != null && selectedDashBandwidth > 0) {
                append(" selectedBandwidth=$selectedDashBandwidth")
            }
            if (selectedAudioBandwidth != null && selectedAudioBandwidth > 0) {
                append(" selectedAudioBandwidth=$selectedAudioBandwidth")
            }
        }
        return "PLAY_DIAG playback_selection bvid=$bvid cid=$cid default=$defaultQuality target=$targetQuality " +
            "returned=$returnedQuality selectedDash=${selectedDashQuality ?: "null"}$streamSummary " +
            "merged=$mergedQualityIds isLoggedIn=$isLoggedIn isVip=$isVip"
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
