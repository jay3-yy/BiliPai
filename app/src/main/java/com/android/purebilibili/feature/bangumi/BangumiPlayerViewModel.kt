// 文件路径: feature/bangumi/BangumiPlayerViewModel.kt
package com.android.purebilibili.feature.bangumi

import com.android.purebilibili.feature.video.viewmodel.PlaybackEndResult
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.withPermit
import com.android.purebilibili.feature.download.allDownloadAudioTracks
import com.android.purebilibili.feature.download.downloadAudioBackupUrls
import com.android.purebilibili.feature.download.downloadVideoBackupUrls
import android.content.Context
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.feature.plugin.LocalSponsorVideoContext
import com.android.purebilibili.feature.plugin.LocalSponsorVideoContextCache
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.core.player.BasePlayerViewModel
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.core.util.MediaUtils
import com.android.purebilibili.core.util.NetworkUtils
import com.android.purebilibili.core.util.resolvePlaybackDefaultQualityId
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.data.model.response.*
import com.android.purebilibili.data.repository.ActionRepository
import com.android.purebilibili.data.repository.BangumiRepository
import com.android.purebilibili.feature.video.player.ExternalPlaylistSource
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.player.PlaylistManager
import com.android.purebilibili.feature.download.BatchDownloadCandidate
import com.android.purebilibili.feature.download.BatchDownloadQueueResult
import com.android.purebilibili.feature.download.DownloadManager
import com.android.purebilibili.feature.download.isBatchAudioDownloadQuality
import com.android.purebilibili.feature.download.DownloadOptions
import com.android.purebilibili.feature.download.DownloadTask
import com.android.purebilibili.feature.download.resolveBangumiEpisodeDownloadTask
import com.android.purebilibili.feature.download.summarizeBatchDownloadQueueResult
import com.android.purebilibili.core.player.PlaybackProgressManager
import com.android.purebilibili.feature.video.playback.audio.AudioFallbackReason
import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.playback.audio.resolveAudioStreamSelection
import com.android.purebilibili.feature.video.playback.audio.resolveRequestedAudioQuality
import com.android.purebilibili.feature.video.usecase.VideoInteractionUseCase
import com.android.purebilibili.feature.video.policy.resolveFavoriteFolderMediaId
import com.android.purebilibili.feature.video.viewmodel.resolveFavoriteFolderMutation
import com.android.purebilibili.plugin.sdk.PlaybackCdnPlugin
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.PlayerBackgroundPlaybackSessions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal fun resolveBangumiPlaybackAuthState(
    hasSessionCookie: Boolean,
    hasAccessToken: Boolean,
    cachedIsVip: Boolean,
    seasonUserVip: Boolean
): Pair<Boolean, Boolean> {
    val isLoggedIn = hasSessionCookie || hasAccessToken
    val isVip = isLoggedIn && (cachedIsVip || seasonUserVip)
    return isLoggedIn to isVip
}

internal fun shouldRestoreBangumiCachedPlayback(
    requestedSeasonId: Long,
    requestedEpisodeId: Long,
    loadedSeasonId: Long,
    loadedEpisodeId: Long,
    cachedVideoUrl: String?,
    cachedAudioUrl: String?,
    attachedPlayerMediaItemCount: Int
): Boolean {
    return requestedSeasonId == loadedSeasonId &&
        requestedEpisodeId == loadedEpisodeId &&
        cachedVideoUrl?.isNotBlank() == true &&
        cachedAudioUrl?.isNotBlank() == true &&
        attachedPlayerMediaItemCount == 0
}

/**
 * 番剧播放器 UI 状态
 */
sealed class BangumiPlayerState {
    object Loading : BangumiPlayerState()
    
    @androidx.compose.runtime.Immutable
    data class Success(
        val seasonDetail: BangumiDetail,
        val currentEpisode: BangumiEpisode,
        val currentEpisodeIndex: Int,
        val playUrl: String?,
        val audioUrl: String?,
        val quality: Int,
        val acceptQuality: List<Int>,
        val acceptDescription: List<String>,
        val cachedDash: Dash? = null,
        val requestedAudioQuality: Int = -1,
        val selectedAudioQuality: Int = -1,
        val availableAudioQualities: List<AudioQualityOption> = emptyList(),
        val audioFallbackReason: AudioFallbackReason? = null,
        val isPreview: Boolean = false,
        val hasPaid: Boolean = false,
        val playbackStatus: Int = 0,
        val playbackErrorMessage: String? = null,
        val isLoggedIn: Boolean = false,
        val isVip: Boolean = false,
        val isLiked: Boolean = false,
        val likeStatusKnown: Boolean = false,
        val coinCount: Int = 0,
        val isFavorited: Boolean? = null,
        val inWatchLater: Boolean? = null,
        val watchLaterBusy: Boolean = false,
        val tripleInProgress: Boolean = false,
        val videoshotData: VideoshotData? = null
    ) : BangumiPlayerState()
    
    data class Error(
        val message: String,
        val isVipRequired: Boolean = false,
        val isLoginRequired: Boolean = false,
        val canRetry: Boolean = true
    ) : BangumiPlayerState()
}

@androidx.compose.runtime.Immutable
data class BangumiFavoriteFoldersState(
    val episodeId: Long,
    val aid: Long,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val folders: List<FavFolder> = emptyList(),
    val original: Set<Long> = emptySet(),
    val selected: Set<Long> = emptySet(),
)

internal data class BangumiExternalPlaylist(
    val playlistItems: List<PlaylistItem>,
    val startIndex: Int
)

internal fun buildExternalPlaylistFromBangumi(
    detail: BangumiDetail,
    currentEpisodeId: Long
): BangumiExternalPlaylist? {
    val seasonId = detail.seasonId
    val episodes = resolveBangumiPlaybackEpisodes(detail, currentEpisodeId).filter { it.id > 0L }
    if (seasonId <= 0L || episodes.isEmpty()) return null

    val playlistItems = episodes.map { episode ->
        PlaylistItem(
            bvid = episode.bvid,
            title = episode.title.ifBlank { episode.longTitle.ifBlank { localizedString(R.string.w12_pgm_ep_number_fmt, "第${episode.id}集", episode.id) } },
            cover = episode.cover.ifBlank { detail.cover },
            owner = detail.title,
            duration = (episode.duration / 1000L).coerceAtLeast(0L),
            isBangumi = true,
            seasonId = seasonId,
            epId = episode.id
        )
    }

    val startIndex = episodes.indexOfFirst { it.id == currentEpisodeId }
        .takeIf { it >= 0 }
        ?: 0

    return BangumiExternalPlaylist(
        playlistItems = playlistItems,
        startIndex = startIndex
    )
}

/**
 * 番剧播放器 ViewModel
 * 
 *  [重构] 继承 BasePlayerViewModel，复用空降助手、DASH 播放、弹幕等公共功能
 */
class BangumiPlayerViewModel : BasePlayerViewModel() {
    private val interactionUseCase = VideoInteractionUseCase()
    
    private val _uiState = MutableStateFlow<BangumiPlayerState>(BangumiPlayerState.Loading)
    private val likeToggleMutex = Mutex()
    private var interactionRevision = 0L
    private var tripleEpisodeInFlight: Long? = null
    private var watchLaterRequestGeneration = 0L
    val uiState = _uiState.asStateFlow()
    
    //  Toast 事件通道
    private val _coinSuccessEvents = Channel<Pair<Long, com.android.purebilibili.core.store.AccountSessionIdentity>>(Channel.BUFFERED)
    val coinSuccessEvents = _coinSuccessEvents.receiveAsFlow()
    private val _toastEvent = Channel<String>(Channel.BUFFERED)
    val toastEvent = _toastEvent.receiveAsFlow()
    private val _likeFeedbackEvents = Channel<String>(Channel.BUFFERED)
    val likeFeedbackEvents = _likeFeedbackEvents.receiveAsFlow()

    private val _coinDialogVisible = MutableStateFlow(false)
    val coinDialogVisible = _coinDialogVisible.asStateFlow()
    private val _favoriteFolders = MutableStateFlow<BangumiFavoriteFoldersState?>(null)
    val favoriteFolders = _favoriteFolders.asStateFlow()
    private val _completionKeepsakePrompt = MutableStateFlow<com.android.purebilibili.feature.personal.CompletionKeepsakePrompt?>(null)
    val completionKeepsakePrompt = _completionKeepsakePrompt.asStateFlow()
    private var favoriteRequestGeneration = 0L

    private val _userCoinBalance = MutableStateFlow<Double?>(null)
    val userCoinBalance = _userCoinBalance.asStateFlow()

    private fun resolveConfiguredAudioQuality(): Int {
        val context = NetworkModule.appContext ?: return -1
        return resolveRequestedAudioQuality(
            defaultAudioQuality = PlayerSettingsStore.getCachedDefaultAudioQuality(context),
            rememberedAudioQuality = PlayerSettingsStore.getCachedLastSelectedAudioQuality(context)
        )
    }
    
    private var currentLoadAutoPlay = true
    private var currentSeasonId: Long = 0
    private var currentEpId: Long = 0
    private var currentMediaId: Long = 0
    private var isCourseMode: Boolean = false
    private var bangumiHeartbeatJob: Job? = null
    /** Only the latest episode request may update the player state. */
    private var playbackLoadJob: Job? = null
    private var videoshotLoadJob: Job? = null
    private var openingSkippedEpisodeId: Long = 0L
    private var endingSkippedEpisodeId: Long = 0L
    private var progressManager: PlaybackProgressManager? = null

    //  [修复] 与详情页保持一致的追番状态缓存
    private val followStatusCache = mutableMapOf<Long, Boolean>()
    private val followStatusValueCache = mutableMapOf<Long, Int>()
    private val followedSeasonIds = mutableSetOf<Long>()
    private var followVerificationJob: Job? = null
    private var followCacheSession = currentBangumiFollowSession()

    private fun ensureFollowCacheSession(): BangumiFollowSession {
        val session = currentBangumiFollowSession()
        if (followCacheSession != session) {
            followCacheSession = session
            favoriteRequestGeneration++
            watchLaterRequestGeneration++
            _favoriteFolders.value = null
            followVerificationJob?.cancel()
            followStatusCache.clear()
            followStatusValueCache.clear()
            followedSeasonIds.clear()
            _uiState.update { state ->
                val current = state as? BangumiPlayerState.Success ?: return@update state
                val status = (current.seasonDetail.userStatus ?: UserStatus()).copy(
                    follow = 0, followStatus = 0
                )
                current.copy(
                    seasonDetail = current.seasonDetail.copy(userStatus = status),
                    isLiked = false,
                    likeStatusKnown = false,
                    coinCount = 0,
                    isFavorited = null,
                    inWatchLater = null,
                    watchLaterBusy = false,
                    tripleInProgress = false,
                )
            }
        }
        return session
    }

    private fun acceptsFollowSession(session: BangumiFollowSession): Boolean =
        ensureFollowCacheSession() == session
    
    override fun onSponsorPlaybackFeedback(message: String) {
        viewModelScope.launch { _toastEvent.send(message) }
    }

    internal suspend fun runEpisodeSponsorPlayback(episode: BangumiEpisode) {
        LocalSponsorVideoContextCache.publish(
            LocalSponsorVideoContext(
                bvid = episode.bvid,
                cid = episode.cid,
                aid = episode.aid,
                title = episode.longTitle.ifBlank { episode.title },
                durationSeconds = episode.duration / 1000f,
            )
        )
        runSponsorPlayback(episode.bvid, episode.cid)
    }
    
    // 最近一次 STATE_ENDED 的真实续播结果，供全屏自动退出在任意监听顺序下保持一致。
    private val _playbackEnds = MutableSharedFlow<PlaybackEndResult<Long>>(extraBufferCapacity = 1)
    internal val playbackEnds = _playbackEnds.asSharedFlow()

    //  [新增] 播放完成监听器
    private val playbackEndListener = object : androidx.media3.common.Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                flushBangumiPlaybackHeartbeat()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == androidx.media3.common.Player.STATE_ENDED) {
                flushBangumiPlaybackHeartbeat()
                // 播放完成，自动播放下一集
                playNextEpisode()
            }
        }
    }

    private fun playNextEpisode() {
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return
        val episodes = resolveBangumiPlaybackEpisodes(currentState.seasonDetail, currentState.currentEpisode.id)
        val currentIndex = currentState.currentEpisodeIndex
        val endedEpisodeId = currentState.currentEpisode.id
        
        // 检查是否有下一集
        if (currentIndex < episodes.size - 1) {
            val player = exoPlayer ?: run {
                _playbackEnds.tryEmit(PlaybackEndResult(endedEpisodeId, false))
                return
            }
            if (MiniPlayerManager.getInstanceOrNull()?.finishSleepAfterCurrent(
                    player, currentState.currentEpisode.bvid, currentState.currentEpisode.cid
                ) == true || !player.playWhenReady
            ) {
                _playbackEnds.tryEmit(PlaybackEndResult(endedEpisodeId, false))
                return
            }
            val nextEpisode = episodes[currentIndex + 1]
            viewModelScope.launch {
                val episodeTitle = nextEpisode.title.ifBlank {
                    nextEpisode.longTitle.ifBlank { localizedString(R.string.w12_pgm_ep_number_fmt, "第${currentIndex + 2}集", currentIndex + 2) }
                }
                _toastEvent.send(localizedString(R.string.w12_pgm_playing_next_ep_fmt, "正在播放下一集: $episodeTitle", episodeTitle))
            }
            switchEpisode(nextEpisode, continuingPlayer = player)
            _playbackEnds.tryEmit(PlaybackEndResult(endedEpisodeId, true))
        } else {
            _playbackEnds.tryEmit(PlaybackEndResult(endedEpisodeId, false))
            // 已经是最后一集
            val keepsakePrompt = com.android.purebilibili.feature.personal.resolveBangumiCompletionKeepsake(
                seasonId = currentState.seasonDetail.seasonId,
                title = currentState.seasonDetail.title,
                coverUrl = currentState.seasonDetail.cover,
                episodeCount = episodes.size,
                currentEpisodeIndex = currentIndex,
            )
            viewModelScope.launch {
                val context = NetworkModule.appContext
                val promptEnabled = context != null &&
                    com.android.purebilibili.core.store.SettingsManager
                        .isCompletionKeepsakePromptEnabled(context)
                if (context != null &&
                    com.android.purebilibili.feature.personal.shouldAttemptCompletionKeepsakePrompt(
                        promptEnabled = promptEnabled,
                        prompt = keepsakePrompt,
                    ) &&
                    com.android.purebilibili.feature.personal.CompletionKeepsakeStore.shouldPrompt(context, keepsakePrompt!!.id)
                ) {
                    _completionKeepsakePrompt.value = keepsakePrompt
                } else {
                    _toastEvent.send(localizedString(R.string.w12_pgm_already_last_ep, "已是最后一集"))
                }
            }
        }
    }

    fun dismissCompletionKeepsake() {
        val prompt = _completionKeepsakePrompt.value ?: return
        _completionKeepsakePrompt.value = null
        val context = NetworkModule.appContext ?: return
        viewModelScope.launch {
            com.android.purebilibili.feature.personal.CompletionKeepsakeStore.markDismissed(
                context,
                prompt.id,
            )
        }
    }

    fun saveCompletionKeepsake(reflection: String) {
        val prompt = _completionKeepsakePrompt.value ?: return
        _completionKeepsakePrompt.value = null
        val context = NetworkModule.appContext ?: return
        viewModelScope.launch {
            com.android.purebilibili.feature.personal.CompletionKeepsakeStore.saveRecord(
                context = context,
                record = com.android.purebilibili.feature.personal.CompletionKeepsakeRecord(
                    id = prompt.id,
                    kind = prompt.kind,
                    title = prompt.title,
                    episodeCount = prompt.episodeCount,
                    coverUrl = prompt.coverUrl,
                    reflection = reflection,
                    completedAtMs = System.currentTimeMillis(),
                    seasonId = prompt.seasonId,
                ),
            )
            _toastEvent.send(localizedString(R.string.w12_pgm_collected_memorial, "已收进完结纪念"))
        }
    }

    fun checkAndSkipEpisodeOpEd() {
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return
        val player = exoPlayer?.takeIf { it.isPlaying } ?: return
        val episode = currentState.currentEpisode
        val action = resolveBangumiEpisodeSkipAction(
            currentPositionMs = player.currentPosition,
            durationMs = player.duration.takeIf { it > 0L } ?: episode.duration,
            skip = episode.skip,
            openingAlreadySkipped = openingSkippedEpisodeId == episode.id,
            endingAlreadySkipped = endingSkippedEpisodeId == episode.id
        ) ?: return
        when (action.kind) {
            BangumiEpisodeSkipKind.OPENING -> openingSkippedEpisodeId = episode.id
            BangumiEpisodeSkipKind.ENDING -> endingSkippedEpisodeId = episode.id
        }
        player.seekTo(action.seekToMs)
        _toastEvent.trySend(localizedString(R.string.w12_pgm_skipped_kind_fmt, "已跳过${action.kind.label}", action.kind.localizedLabel()))
    }
    
    private fun ensureProgressManager(): PlaybackProgressManager? {
        return progressManager ?: NetworkModule.appContext?.let { context ->
            PlaybackProgressManager.getInstance(context).also { progressManager = it }
        }
    }

    /**
     * 绑定播放器
     */
    override fun attachPlayer(player: ExoPlayer) {
        com.android.purebilibili.core.util.Logger.d("BangumiPlayerVM", "🔗 attachPlayer called, player hashCode: ${player.hashCode()}")
        this.exoPlayer?.takeIf { it !== player }?.removeListener(playbackEndListener)
        super.attachPlayer(player)
        ensureProgressManager()
        player.removeListener(playbackEndListener)
        player.addListener(playbackEndListener)
    }
    
    fun detachPlayer(player: ExoPlayer) {
        if (exoPlayer !== player) return
        restoreSponsorMutedVolume()
        flushBangumiPlaybackHeartbeat()
        playbackLoadJob?.cancel()
        bangumiHeartbeatJob?.cancel()
        player.removeListener(playbackEndListener)
        exoPlayer = null
    }

    private fun updateEpisodePlaybackMetadata(detail: BangumiDetail, episode: BangumiEpisode) {
        val player = exoPlayer ?: return
        MiniPlayerManager.getInstanceOrNull()?.updatePagePlaybackMetadata(
            expectedPlayer = player,
            bvid = episode.bvid,
            cid = episode.cid,
            aid = episode.aid,
            title = listOf(detail.title, episode.longTitle.ifBlank { episode.title })
                .filter { it.isNotBlank() }.joinToString(" · "),
            owner = localizedString(R.string.w12_pgm_channel_bangumi, "番剧"),
            coverUrl = detail.cover,
        )
    }

    /**
     *  [修复] 清理时必须移除监听器：MiniPlayerManager 可能继续持有共享 ExoPlayer，
     *  未移除会导致 BangumiPlayerViewModel 与整套番剧状态图常驻泄漏并在完播时触发僵尸回调。
     */
    override fun onCleared() {
        flushBangumiPlaybackHeartbeat()
        bangumiHeartbeatJob?.cancel()
        videoshotLoadJob?.cancel()
        exoPlayer?.removeListener(playbackEndListener)
        exoPlayer = null
        super.onCleared()
    }
    
    /**
     * 加载番剧播放（从详情页进入）
     */
    fun loadBangumiPlay(
        seasonId: Long,
        epId: Long,
        resumePositionMs: Long = 0L,
        isCourse: Boolean = false,
        preferredAid: Long = 0L,
        mediaId: Long = 0L,
        autoPlayOnEntry: Boolean = true,
        autoPlay: Boolean? = null,
    ) {
        val followSession = ensureFollowCacheSession()
        isCourseMode = isCourse
        val startPositionMs = resumePositionMs.coerceAtLeast(0L)
        val playOnOpen = autoPlay ?: autoPlayOnEntry
        com.android.purebilibili.core.util.Logger.d("BangumiPlayerVM", "📥 loadBangumiPlay: seasonId=$seasonId, epId=$epId, aid=$preferredAid, resume=${startPositionMs}ms, isCourse=$isCourse, exoPlayer=${exoPlayer?.hashCode()}")
        val cachedState = _uiState.value as? BangumiPlayerState.Success
        if (seasonId == currentSeasonId && epId == currentEpId && cachedState != null) {
            com.android.purebilibili.core.util.Logger.d("BangumiPlayerVM", "♻️ loadBangumiPlay: restore cached detail")
            val player = exoPlayer
            if (player != null && shouldRestoreBangumiCachedPlayback(
                    requestedSeasonId = seasonId,
                    requestedEpisodeId = epId,
                    loadedSeasonId = cachedState.seasonDetail.seasonId,
                    loadedEpisodeId = cachedState.currentEpisode.id,
                    cachedVideoUrl = cachedState.playUrl,
                    cachedAudioUrl = cachedState.audioUrl,
                    attachedPlayerMediaItemCount = player.mediaItemCount
                )
            ) {
                val restorePositionMs = resolveBangumiPlaybackStartPositionMs(
                    routeResumePositionMs = startPositionMs,
                    savedEpisodePositionMs = ensureProgressManager()?.getBangumiEpisodePosition(
                        epId = cachedState.currentEpisode.id,
                        bvid = cachedState.currentEpisode.bvid,
                        cid = cachedState.currentEpisode.cid,
                    ) ?: 0L,
                )
                val isCoursePlayback = isCourse || cachedState.seasonDetail.seasonType == 10
                val cachedReferer = if (isCoursePlayback) {
                    "https://www.bilibili.com/cheese/play/ep${cachedState.currentEpisode.id}"
                } else {
                    "https://www.bilibili.com/bangumi/play/ep${cachedState.currentEpisode.id}"
                }
                val cachedDashManifest = cachedState.cachedDash?.let { dash ->
                    val cachedVideo = dash.video.firstOrNull {
                        it.getValidUrl() == cachedState.playUrl
                    } ?: dash.getBestVideo(
                        cachedState.quality,
                        preferCodec = resolveBangumiPreferredCodec(isCoursePlayback),
                        isHevcSupported = MediaUtils.isHevcSupportedForPlayback(NetworkModule.appContext),
                        isAv1Supported = MediaUtils.isAv1SupportedForPlayback(NetworkModule.appContext),
                        isDolbyVisionSupported = MediaUtils.isDolbyVisionSupported(NetworkModule.appContext),
                        isDolbyVisionCodecSupported = MediaUtils.dolbyVisionCodecPredicate(NetworkModule.appContext),
                    )
                    val cachedAudio = dash.audio.orEmpty().firstOrNull {
                        it.getValidUrl() == cachedState.audioUrl
                    }
                    buildBangumiDashManifest(
                        dash = dash,
                        video = cachedVideo,
                        videoUrl = cachedState.playUrl,
                        audio = cachedAudio,
                        audioUrl = cachedState.audioUrl,
                        durationMs = dash.duration.toLong()
                            .times(1000L)
                            .takeIf { it > 0L }
                            ?: cachedState.currentEpisode.duration.toLong().coerceAtLeast(0L)
                    )
                }
                currentLoadAutoPlay = autoPlay ?: playOnOpen
                playDashVideo(
                    videoUrl = requireNotNull(cachedState.playUrl),
                    audioUrl = cachedState.audioUrl,
                    seekToMs = restorePositionMs,
                    referer = cachedReferer,
                    dashManifest = cachedDashManifest,
                    playWhenReady = currentLoadAutoPlay,
                )
                updateEpisodePlaybackMetadata(cachedState.seasonDetail, cachedState.currentEpisode)
                return
            }
            if (player?.mediaItemCount ?: 0 > 0) {
                player?.seekTo(startPositionMs)
                return
            }
            com.android.purebilibili.core.util.Logger.d(
                "BangumiPlayerVM",
                "Cached playback is incomplete; reload the episode source"
            )
        }
        
        currentSeasonId = seasonId
        currentEpId = epId
        currentMediaId = mediaId
        currentLoadAutoPlay = playOnOpen
        followVerificationJob?.cancel()
        playbackLoadJob?.cancel()
        videoshotLoadJob?.cancel()
        playbackLoadJob = viewModelScope.launch {
            _uiState.value = BangumiPlayerState.Loading
            
            // 1. 获取番剧/课程详情（包含剧集列表）
            val detailResult = if (mediaId > 0L && seasonId <= 0L && epId <= 0L) {
                BangumiRepository.getSeasonDetailByMediaId(mediaId)
            } else if (isCourse) {
                BangumiRepository.getPugvSeasonDetail(seasonId = seasonId, epId = epId)
            } else {
                BangumiRepository.getSeasonDetail(seasonId = seasonId, epId = epId)
            }
            
            detailResult.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            if (!acceptsFollowSession(followSession)) return@launch
            detailResult.onSuccess { detail ->
                val localLastEpId = ensureProgressManager()?.getBangumiLastEpisode(detail.seasonId) ?: 0L
                val resumeTarget = resolveBangumiInitialEpisode(
                    detail = detail,
                    preferredAid = preferredAid.takeIf { isCourse || detail.seasonType == 10 } ?: 0L,
                    routeEpId = epId,
                    autoResumeEnabled = true,
                    localLastEpisodeId = localLastEpId,
                )
                val targetEpId = resumeTarget?.epId ?: epId
                val serverResumeMs = resumeTarget?.resumePositionMs ?: 0L

                // 找到当前剧集 (优先精确匹配 targetEpId，否则首集)
                val episode = bangumiAllEpisodes(detail).find { it.matchesEpisodeId(targetEpId) }
                    ?: bangumiAllEpisodes(detail).firstOrNull()
                
                if (episode == null) {
                    _uiState.value = BangumiPlayerState.Error(localizedString(R.string.w12_pgm_no_playable_ep, "未找到可播放的剧集"))
                    return@onSuccess
                }
                
                val episodeIndex = resolveBangumiPlaybackEpisodes(detail, episode.resolvedEpId)
                    .indexOfFirst { it.matchesEpisodeId(episode.resolvedEpId) }
                
                // 2. 获取播放地址
                val playInitialEpisode = autoPlay ?: playOnOpen
                currentLoadAutoPlay = playInitialEpisode
                fetchPlayUrl(
                    detail = detail,
                    episode = episode,
                    episodeIndex = episodeIndex,
                    followSession = followSession,
                    startPositionMs = resolveBangumiPlaybackStartPositionMs(
                        routeResumePositionMs = startPositionMs,
                        savedEpisodePositionMs = ensureProgressManager()?.getBangumiEpisodePosition(
                            epId = episode.id,
                            bvid = episode.bvid,
                            cid = episode.cid,
                        ) ?: 0L,
                        serverResumePositionMs = serverResumeMs,
                    ),
                    shouldPlay = { playInitialEpisode },
                )
                
            }.onFailure { e ->
                _uiState.value = BangumiPlayerState.Error(
                    message = e.message ?: localizedString(R.string.w12_load_failed, "加载失败"),
                    canRetry = true
                )
            }
        }
    }
    
    /**
     * 番剧视频编码偏好：课程模式固定 avc1；普通番剧优先尊重用户设置的编码偏好（按设备能力校验），
     * 不支持时回退第二偏好或 avc1 保证可解码。
     */
    private fun resolveBangumiPreferredCodec(isCourse: Boolean = isCourseMode): String {
        if (isCourse) return "avc1"
        val context = NetworkModule.appContext
        val primary = context?.let { SettingsManager.getVideoCodecSync(it) } ?: "hev1"
        val secondary = context?.let { SettingsManager.getVideoSecondCodecSync(it) } ?: "avc1"
        fun isSupported(codec: String): Boolean = when (codec) {
            "av01" -> MediaUtils.isAv1SupportedForPlayback(context)
            "hev1" -> MediaUtils.isHevcSupportedForPlayback(context)
            else -> true
        }
        return when {
            isSupported(primary) -> primary
            isSupported(secondary) -> secondary
            else -> "avc1"
        }
    }

    /**
     * 与普通视频共用网络默认画质、自动最高画质、省流量限制及账号权限策略。
     */
    private suspend fun resolveBangumiInitialQuality(): Int {
        val context = NetworkModule.appContext ?: return 64
        val isLoggedIn = com.android.purebilibili.data.repository.VideoRepository.isPlaybackLoggedIn()
        val storedQuality = NetworkUtils.getDefaultQualityId(context)
        val autoHighestEnabled = SettingsManager.getAutoHighestQualitySync(context)
        val isVip = com.android.purebilibili.data.repository.VideoRepository
            .refreshVipStatusForPreferredQualityIfNeeded(
                isLoggedIn = isLoggedIn,
                cachedIsVip = com.android.purebilibili.data.repository.VideoRepository.isPlaybackVip(),
                storedQuality = storedQuality,
                autoHighestEnabled = autoHighestEnabled
            )
        val baseQuality = resolvePlaybackDefaultQualityId(
            storedQuality = storedQuality,
            autoHighestEnabled = autoHighestEnabled,
            isLoggedIn = isLoggedIn,
            isVip = isVip
        )
        return if (SettingsManager.isDataSaverActive(context) && baseQuality > 32) {
            32
        } else {
            baseQuality
        }
    }

    /**
     * 获取播放地址
     */
    private suspend fun fetchPlayUrl(
        detail: BangumiDetail,
        episode: BangumiEpisode,
        episodeIndex: Int,
        startPositionMs: Long = 0L,
        followSession: BangumiFollowSession = ensureFollowCacheSession(),
        shouldPlay: () -> Boolean = { true },
    ) {
        if (!acceptsFollowSession(followSession)) return
        com.android.purebilibili.core.util.Logger.d("BangumiPlayerVM", "🎬 fetchPlayUrl: epId=${episode.id}, cid=${episode.cid}, aid=${episode.aid}")
        _uiState.update { state ->
            val current = (state as? BangumiPlayerState.Success)?.takeIf { it.currentEpisode.id == episode.id }
            current?.copy(playUrl = null, audioUrl = null, playbackErrorMessage = null)
                ?: BangumiPlayerState.Success(
                    seasonDetail = detail,
                    currentEpisode = episode,
                    currentEpisodeIndex = episodeIndex,
                    playUrl = null,
                    audioUrl = null,
                    quality = 0,
                    acceptQuality = emptyList(),
                    acceptDescription = emptyList(),
                )
        }
        verifyPlaybackFollowStatus(detail)
        refreshEpisodeInteractionState(episode.aid, episode.id)
        val isCourse = detail.seasonType == 10
        var requestedQn = resolveBangumiInitialQuality()
        var playUrlResult = BangumiRepository.getBangumiPlayUrl(
            epId = episode.resolvedEpId,
            qn = requestedQn,
            cid = episode.cid,
            bvid = episode.bvid,
            seasonId = detail.seasonId,
            aid = episode.aid,
            isCourse = isCourse
        )
        // 高码率档（VIP 1080P 高码率/4K 等）可能下发 Widevine 加密流，而 B 站
        // license 接口未公开、本地无法解密（PiliPlus 同样不解密，靠低档拿清晰流）。
        // 拿到 is_drm 响应时直接预判降档到蓝光，避免黑屏报错后再回退。
        if (playUrlResult.getOrNull()?.isDrm == true && requestedQn > 80) {
            com.android.purebilibili.core.util.Logger.w(
                "BangumiPlayerVM",
                "🔒 qn=$requestedQn returned DRM stream, refetching with qn=80"
            )
            requestedQn = 80
            playUrlResult = BangumiRepository.getBangumiPlayUrl(
                epId = episode.resolvedEpId,
                qn = requestedQn,
                cid = episode.cid,
                bvid = episode.bvid,
                seasonId = detail.seasonId,
                aid = episode.aid,
                isCourse = isCourse
            )
        }
        
        playUrlResult.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        if (!acceptsFollowSession(followSession)) return
        playUrlResult.onSuccess { playData ->
            com.android.purebilibili.core.util.Logger.d("BangumiPlayerVM", "📡 PlayUrl success: quality=${playData.quality}, hasDash=${playData.dash != null}, hasDurl=${!playData.durl.isNullOrEmpty()}")
            
            // 解析播放地址
            var videoUrl: String? = null
            var audioUrl: String? = null
            var dashManifest: String? = null
            var durlSegmentUrls: List<String> = emptyList()
            var selectedQuality = playData.quality
            val requestedAudioQuality = resolveConfiguredAudioQuality()
            val audioSelection = playData.dash?.let { dash ->
                resolveAudioStreamSelection(
                    dash = dash,
                    requestedAudioQuality = requestedAudioQuality,
                    playbackSpeed = exoPlayer?.playbackParameters?.speed ?: 1.0f,
                    isDolbyAudioSupported = MediaUtils.isDolbyAtmosAudioSupported(),
                    isDolbyAudioSoftwareDecoded = MediaUtils.isDolbySoftwareAudioDecoderRequired()
                )
            }
            
            if (playData.dash != null) {
                val checkedPlayDataDash = requireNotNull(playData.dash)
                // DASH 格式
                val dash = checkedPlayDataDash.let { source ->
                    source.copy(video = com.android.purebilibili.core.util.VideoTrackCapabilities.filterForPlayback(
                        checkNotNull(NetworkModule.appContext), source.video,
                    ))
                }
                val targetQuality = if (requestedQn >= 127) {
                    dash.video.map { it.id }.filter { quality ->
                        when (quality) {
                            126 -> MediaUtils.isDolbyVisionSupported(NetworkModule.appContext)
                            125, 129 -> MediaUtils.isHdrSupported(NetworkModule.appContext)
                            else -> true
                        }
                    }.maxOrNull() ?: playData.quality
                } else {
                    requestedQn
                }
                //  设备支持 HEVC 时优先 hev1（HDR/杜比视界轨道基本为 HEVC），否则回退 avc1 保证可解码
                val video = dash.getBestVideo(
                    targetQuality,
                    preferCodec = resolveBangumiPreferredCodec(isCourse),
                    isHevcSupported = MediaUtils.isHevcSupportedForPlayback(NetworkModule.appContext),
                    isAv1Supported = MediaUtils.isAv1SupportedForPlayback(NetworkModule.appContext),
                    isDolbyVisionSupported = MediaUtils.isDolbyVisionSupported(NetworkModule.appContext),
                )
                selectedQuality = video?.id ?: playData.quality
                val audio = audioSelection?.selected?.track
                
                com.android.purebilibili.core.util.Logger.d("BangumiPlayerVM", "📹 DASH videos: ${dash.video.size}, audios: ${dash.audio?.size ?: 0}")
                
                //  [优化] 尝试主 URL，失败则使用备用 URL
                videoUrl = video?.getValidUrl()
                if (videoUrl.isNullOrEmpty() && video?.backupUrl?.isNotEmpty() == true) {
                    videoUrl = video?.backupUrl?.firstOrNull()
                    com.android.purebilibili.core.util.Logger.w("BangumiPlayerVM", " 主 URL 无效，使用备用 CDN: ${videoUrl?.take(60)}...")
                }
                
                audioUrl = audio?.getValidUrl()
                if (audioUrl.isNullOrEmpty() && audio?.backupUrl?.isNotEmpty() == true) {
                    audioUrl = audio?.backupUrl?.firstOrNull()
                }

                // 统一经过 CDN 插件与用户播放线路偏好（含海外节点与被动测速结果）
                val resolvedCdn = resolveBangumiCdnUrls(
                    video = video,
                    audio = audio,
                    fallbackVideoUrl = videoUrl,
                    fallbackAudioUrl = audioUrl,
                )
                videoUrl = resolvedCdn.first
                audioUrl = resolvedCdn.second

                dashManifest = buildBangumiDashManifest(
                    dash = dash,
                    video = video,
                    videoUrl = videoUrl,
                    audio = audio,
                    audioUrl = audioUrl,
                    durationMs = playData.timelength.takeIf { it > 0L }
                        ?: dash.duration.toLong() * 1000L
                )
                
                com.android.purebilibili.core.util.Logger.d("BangumiPlayerVM", " DASH: video=${videoUrl?.take(60)}..., audio=${audioUrl?.take(40)}...")
                
            } else {
                // FLV/MP4 格式
                durlSegmentUrls = collectPlayableDurlUrls(
                    when {
                        !playData.durl.isNullOrEmpty() -> playData.durl
                        !playData.durls.isNullOrEmpty() -> playData.durls
                        else -> null
                    }
                )
                if (durlSegmentUrls.isNotEmpty()) {
                    videoUrl = durlSegmentUrls.first()
                    audioUrl = null
                    com.android.purebilibili.core.util.Logger.d("BangumiPlayerVM", "📹 DURL: segments=${durlSegmentUrls.size}, first=${videoUrl.take(60)}...")
                } else {
                    com.android.purebilibili.core.util.Logger.e("BangumiPlayerVM", "❌ No dash or durl in response!")
                    if (isCourse) {
                        _uiState.value = BangumiPlayerState.Success(
                            seasonDetail = detail,
                            currentEpisode = episode,
                            currentEpisodeIndex = episodeIndex,
                            playUrl = null,
                            audioUrl = null,
                            quality = 0,
                            acceptQuality = emptyList(),
                            acceptDescription = emptyList(),
                            cachedDash = null,
                            playbackErrorMessage = localizedString(R.string.w12_pgm_course_purchase_required, "该课程需购买后观看")
                        )
                        return
                    }
                    publishEpisodePlaybackFailure(detail, episode, episodeIndex, localizedString(R.string.w12_pgm_playurl_no_stream, "无法获取播放地址：服务器未返回视频流"))
                    return
                }
            }
            
            if (videoUrl.isNullOrEmpty()) {
                if (isCourse) {
                    _uiState.value = BangumiPlayerState.Success(
                        seasonDetail = detail,
                        currentEpisode = episode,
                        currentEpisodeIndex = episodeIndex,
                        playUrl = null,
                        audioUrl = null,
                        quality = 0,
                        acceptQuality = emptyList(),
                        acceptDescription = emptyList(),
                        cachedDash = null,
                        playbackErrorMessage = localizedString(R.string.w12_pgm_course_purchase_required, "该课程需购买后观看")
                    )
                    return
                }
                publishEpisodePlaybackFailure(detail, episode, episodeIndex, localizedString(R.string.w12_pgm_playurl_unavailable, "无法获取播放地址"))
                return
            }
            
            val realSeasonId = detail.seasonId
            val mergedFollow = resolveBangumiMergedFollowStatus(
                realSeasonId, detail.userStatus, followStatusCache,
                followStatusValueCache, followedSeasonIds
            )
            val isFollowed = mergedFollow.isFollowing
            // 读取结果不写入操作覆盖缓存，避免临时未追状态挡住后台校验。
            val userStatus = detail.userStatus
            val correctedDetail = detail.copy(
                userStatus = userStatus?.copy(
                    follow = if (isFollowed) 1 else 0,
                    followStatus = mergedFollow.followStatus
                ) ?: UserStatus(
                    follow = if (isFollowed) 1 else 0,
                    followStatus = mergedFollow.followStatus
                )
            )
            val (isLoggedIn, isVip) = resolveBangumiPlaybackAuthState(
                hasSessionCookie = com.android.purebilibili.data.repository.VideoRepository.hasPlaybackSessionCookie(),
                hasAccessToken = !com.android.purebilibili.data.repository.VideoRepository.playbackAccessToken().isNullOrEmpty(),
                cachedIsVip = com.android.purebilibili.data.repository.VideoRepository.isPlaybackVip(),
                seasonUserVip = detail.userStatus?.vip == 1
            )
            val qualityOptions = resolveBangumiQualityOptions(playData)
            val retainedState = (_uiState.value as? BangumiPlayerState.Success)
                ?.takeIf {
                    it.currentEpisode.id == episode.id && it.currentEpisode.cid == episode.cid &&
                        it.currentEpisode.bvid == episode.bvid && it.currentEpisode.aid == episode.aid
                }

            _uiState.value = BangumiPlayerState.Success(
                seasonDetail = correctedDetail,
                currentEpisode = episode,
                currentEpisodeIndex = episodeIndex,
                playUrl = videoUrl,
                audioUrl = audioUrl,
                quality = selectedQuality,
                acceptQuality = qualityOptions.ids,
                acceptDescription = qualityOptions.labels,
                cachedDash = playData.dash,
                requestedAudioQuality = audioSelection?.requestedPreferenceId ?: requestedAudioQuality,
                selectedAudioQuality = audioSelection?.selectedPreferenceId ?: -1,
                availableAudioQualities = audioSelection?.availableOptions.orEmpty(),
                audioFallbackReason = audioSelection?.fallbackReason,
                isPreview = playData.isPreview,
                hasPaid = playData.hasPaid,
                playbackStatus = playData.status,
                isLoggedIn = isLoggedIn,
                isVip = isVip,
                isLiked = retainedState?.isLiked ?: false,
                likeStatusKnown = retainedState?.likeStatusKnown ?: false,
                coinCount = retainedState?.coinCount ?: 0,
                isFavorited = retainedState?.isFavorited,
                inWatchLater = retainedState?.inWatchLater,
                watchLaterBusy = retainedState?.watchLaterBusy ?: false,
                tripleInProgress = tripleEpisodeInFlight == episode.id,
                videoshotData = retainedState?.videoshotData,
            )

            loadEpisodeVideoshot(episode)

            buildExternalPlaylistFromBangumi(
                detail = correctedDetail,
                currentEpisodeId = episode.id
            )?.let { externalPlaylist ->
                PlaylistManager.setExternalPlaylist(
                    items = externalPlaylist.playlistItems,
                    startIndex = externalPlaylist.startIndex,
                    source = ExternalPlaylistSource.UNKNOWN
                )
            }
            
            //  [修复] 检查播放器是否已附加，添加调试日志
            com.android.purebilibili.core.util.Logger.d("BangumiPlayerVM", "🎯 About to call playDashVideo, exoPlayer attached: ${exoPlayer != null}")
            if (exoPlayer == null) {
                com.android.purebilibili.core.util.Logger.e("BangumiPlayerVM", "❌ exoPlayer is NULL when trying to play! Video URL: ${videoUrl.take(50)}...")
            }
            
            //  [修复] 构建番剧/课程专用 Referer，解决 CDN 403 播放失败问题
            val isCourse = detail.seasonType == 10
            val referer = if (isCourse) {
                "https://www.bilibili.com/cheese/play/ep${episode.id}"
            } else {
                "https://www.bilibili.com/bangumi/play/ep${episode.id}"
            }
            com.android.purebilibili.core.util.Logger.d("BangumiPlayerVM", "🔗 Using Referer: $referer")
            
            //  [修复] 多段 durl 使用拼接播放，避免只播第一段
            val playWhenReady = shouldPlay()
            currentLoadAutoPlay = playWhenReady
            if (audioUrl.isNullOrEmpty() && durlSegmentUrls.size > 1) {
                playSegmentedVideo(
                    segmentUrls = durlSegmentUrls,
                    seekToMs = startPositionMs,
                    referer = referer,
                    playWhenReady = playWhenReady,
                )
            } else {
                playDashVideo(
                    videoUrl = videoUrl,
                    audioUrl = audioUrl,
                    seekToMs = startPositionMs,
                    referer = referer,
                    dashManifest = dashManifest,
                    playWhenReady = playWhenReady,
                )
            }
            
            updateEpisodePlaybackMetadata(detail, episode)
            ensureProgressManager()?.saveBangumiLastEpisode(detail.seasonId, episode.id)

            //  [重构] 使用基类方法加载弹幕
            //  UI 层 (BangumiPlayerScreen) 已经通过 DanmakuManager 加载了弹幕，此处无需重复加载
            // loadDanmaku(episode.cid)
            
            startBangumiPlaybackHeartbeat(detail, episode)
            
        }.onFailure { e ->
            publishEpisodePlaybackFailure(detail, episode, episodeIndex, e.message ?: localizedString(R.string.w12_pgm_playurl_failed, "获取播放地址失败"))
        }
    }

    private fun publishEpisodePlaybackFailure(
        detail: BangumiDetail,
        episode: BangumiEpisode,
        episodeIndex: Int,
        message: String,
    ) {
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        val (loggedIn, vip) = resolveBangumiPlaybackAuthState(
            hasSessionCookie = com.android.purebilibili.data.repository.VideoRepository.hasPlaybackSessionCookie(),
            hasAccessToken = !com.android.purebilibili.data.repository.VideoRepository.playbackAccessToken().isNullOrEmpty(),
            cachedIsVip = com.android.purebilibili.data.repository.VideoRepository.isPlaybackVip(),
            seasonUserVip = detail.userStatus?.vip == 1,
        )
        val permissionRequired = message.contains("购买") || message.contains("权限")
        _uiState.update { state ->
            val current = state as? BangumiPlayerState.Success ?: return@update state
            current.copy(
                currentEpisode = episode,
                currentEpisodeIndex = episodeIndex,
                playUrl = null,
                audioUrl = null,
                quality = 0,
                acceptQuality = emptyList(),
                acceptDescription = emptyList(),
                cachedDash = null,
                playbackErrorMessage = message,
                isLoggedIn = loggedIn,
                isVip = vip,
                hasPaid = !permissionRequired,
                playbackStatus = if (permissionRequired) 1 else 0,
            )
        }
        _toastEvent.trySend(message)
    }

    private fun loadEpisodeVideoshot(episode: BangumiEpisode) {
        videoshotLoadJob?.cancel()
        if ((_uiState.value as? BangumiPlayerState.Success)?.videoshotData != null) return
        val previewBvid = episode.bvid.ifBlank {
            episode.aid.takeIf { it > 0L }?.let(com.android.purebilibili.core.util.IdUtils::av2bv).orEmpty()
        }
        if (previewBvid.isBlank() || episode.cid <= 0L) return
        videoshotLoadJob = viewModelScope.launch {
            val data = com.android.purebilibili.data.repository.VideoRepository
                .getVideoshot(previewBvid, episode.cid)
            ensureActive()
            _uiState.update { state ->
                val current = state as? BangumiPlayerState.Success ?: return@update state
                if (current.currentEpisode.id == episode.id &&
                    current.currentEpisode.bvid == episode.bvid && current.currentEpisode.cid == episode.cid &&
                    current.currentEpisode.aid == episode.aid
                ) {
                    current.copy(videoshotData = data)
                } else {
                    current
                }
            }
        }
    }

    /**
     * 切换剧集
     */
    fun switchEpisode(episode: BangumiEpisode) = switchEpisode(episode, continuingPlayer = null)

    private fun switchEpisode(episode: BangumiEpisode, continuingPlayer: ExoPlayer?) {
        val session = ensureFollowCacheSession()
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return
        
        if (episode.id == currentState.currentEpisode.id && currentState.playUrl != null) return
        resetSponsorState()
        favoriteRequestGeneration++
        watchLaterRequestGeneration++
        _favoriteFolders.value = null
        _coinDialogVisible.value = false
        
        flushBangumiPlaybackHeartbeat()
        followVerificationJob?.cancel()
        playbackLoadJob?.cancel()
        currentEpId = episode.id
        videoshotLoadJob?.cancel()
        currentLoadAutoPlay = true
        val seasonDetail = currentState.seasonDetail
        val newIndex = resolveBangumiPlaybackEpisodes(seasonDetail, episode.id).indexOfFirst { it.id == episode.id }
        
        _uiState.update { state ->
            val latest = state as? BangumiPlayerState.Success ?: return@update state
            latest.copy(
                currentEpisode = episode,
                currentEpisodeIndex = newIndex,
                playUrl = null,
                audioUrl = null,
                videoshotData = null,
                isLiked = false,
                likeStatusKnown = false,
                coinCount = 0,
                isFavorited = null,
                inWatchLater = null,
                watchLaterBusy = false,
                tripleInProgress = false,
                playbackErrorMessage = null
            )
        }
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()

        val timerVersion = continuingPlayer?.let(PlayerBackgroundPlaybackSessions::timerPauseVersion)
        val resumeForManualSwitchMs = if (continuingPlayer == null) {
            ensureProgressManager()?.getBangumiEpisodePosition(
                epId = episode.id,
                bvid = episode.bvid,
                cid = episode.cid,
            ) ?: 0L
        } else {
            0L
        }
        val load = viewModelScope.launch(start = CoroutineStart.LAZY) {
            fetchPlayUrl(
                detail = seasonDetail,
                episode = episode,
                episodeIndex = newIndex,
                followSession = session,
                startPositionMs = resumeForManualSwitchMs,
            ) {
                continuingPlayer == null ||
                    (exoPlayer === continuingPlayer && continuingPlayer.playWhenReady &&
                        PlayerBackgroundPlaybackSessions.timerPauseVersion(continuingPlayer) == timerVersion)
            }
        }
        playbackLoadJob = load
        exoPlayer?.let { player ->
            MiniPlayerManager.getInstanceOrNull()?.keepServiceForVideoContinuation(
                player, load, fromPlaybackEnd = continuingPlayer != null,
            )
        }
        load.start()
    }

    /**
     * 重新加载当前剧集
     */
    fun reloadCurrentEpisode() {
        val session = ensureFollowCacheSession()
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return
        followVerificationJob?.cancel()
        playbackLoadJob?.cancel()
        playbackLoadJob = viewModelScope.launch {
            fetchPlayUrl(
                currentState.seasonDetail, currentState.currentEpisode,
                currentState.currentEpisodeIndex, followSession = session,
                shouldPlay = { exoPlayer?.takeIf { it.mediaItemCount > 0 }?.playWhenReady ?: currentLoadAutoPlay },
            )
        }
    }

    /** Enqueue the currently loaded course episode in the existing offline manager. */
    fun downloadCurrentEpisode(context: Context) {
        val state = _uiState.value as? BangumiPlayerState.Success ?: return
        downloadEpisodeWithQuality(
            qualityId = state.quality,
            options = DownloadOptions(),
        )
    }

    fun downloadEpisodeWithQuality(
        qualityId: Int,
        options: DownloadOptions = DownloadOptions(),
    ) {
        val state = _uiState.value as? BangumiPlayerState.Success ?: return
        viewModelScope.launch {
            val episode = state.currentEpisode
            val episodes = resolveBangumiPlaybackEpisodes(state.seasonDetail, episode.id)
            val task = buildEpisodeDownloadTask(
                state = state,
                episode = episode,
                episodeSortIndex = state.currentEpisodeIndex.coerceAtLeast(0) + 1,
                episodeCount = episodes.size.coerceAtLeast(1),
                requestedQuality = qualityId,
                options = options,
            )
            if (task == null) {
                _toastEvent.send(state.playbackErrorMessage ?: localizedString(R.string.w12_pgm_ep_download_unavailable, "当前集暂时无法下载"))
                return@launch
            }
            val added = DownloadManager.addTask(task)
            val dlLabel = task.episodeLabel ?: task.title
            _toastEvent.send(if (added) localizedString(R.string.w12_pgm_added_download_fmt, "已加入下载：$dlLabel", dlLabel) else localizedString(R.string.w12_pgm_already_in_downloads, "该集已在下载列表"))
        }
    }

    private var batchDownloadEnqueueJob: kotlinx.coroutines.Job? = null

    internal fun downloadEpisodesBatch(
        qualityId: Int,
        options: DownloadOptions = DownloadOptions(),
        candidates: List<BatchDownloadCandidate>,
    ) {
        val state = _uiState.value as? BangumiPlayerState.Success ?: return
        val detail = state.seasonDetail
        val episodes = bangumiAllEpisodes(detail)
        val selected = candidates.filter { it.selected }.distinctBy { it.id }
        if (selected.isEmpty()) return
        if (batchDownloadEnqueueJob?.isActive == true) {
            _toastEvent.trySend(localizedString(R.string.w13_dl_enqueueing, "正在加入队列…"))
            return
        }
        val pillKey = "bangumi_batch_download_enqueue"
        val total = selected.size
        batchDownloadEnqueueJob = viewModelScope.launch {
            var completed = false
            com.android.purebilibili.core.ui.AppStatusPillBus.loading(
                message = localizedString(R.string.w13_dl_enqueueing_progress_fmt, "正在加入队列 (0/$total)…", 0, total),
                replaceKey = pillKey,
            )
            try {
                val audioOnly = isBatchAudioDownloadQuality(qualityId)
                val limiter = kotlinx.coroutines.sync.Semaphore(3)
                val resolvedCount = java.util.concurrent.atomic.AtomicInteger(0)
                val resolved = kotlinx.coroutines.coroutineScope {
                    selected.map { candidate ->
                        async {
                            limiter.withPermit {
                                try {
                                    val ep = episodes.firstOrNull { item ->
                                        item.cid == candidate.cid &&
                                            (item.bvid.ifBlank { "ep${item.id}" } == candidate.bvid)
                                    }
                                    if (ep == null) {
                                        return@withPermit Pair<DownloadTask?, Boolean>(null, false)
                                    }
                                    val existing = DownloadManager.findActiveDownload(candidate.bvid, candidate.cid, audioOnly)
                                    if (existing != null) {
                                        return@withPermit Pair(null, true)
                                    }
                                    val task = buildEpisodeDownloadTask(
                                        state = state,
                                        episode = ep,
                                        episodeSortIndex = candidate.episodeSortIndex,
                                        episodeCount = candidate.episodeCount,
                                        requestedQuality = qualityId,
                                        options = options,
                                        requireExactQuality = true,
                                    )
                                    Pair(task, false)
                                } finally {
                                    val done = resolvedCount.incrementAndGet()
                                    com.android.purebilibili.core.ui.AppStatusPillBus.loading(
                                        message = localizedString(
                                            R.string.w13_dl_enqueueing_progress_fmt,
                                            "正在加入队列 ($done/$total)…",
                                            done,
                                            total,
                                        ),
                                        replaceKey = pillKey,
                                    )
                                }
                            }
                        }
                    }.awaitAll()
                }
                val tasksToEnqueue = resolved.mapNotNull { it.first }
                var skippedExisting = resolved.count { it.second }
                val failed = resolved.count { it.first == null && !it.second }
                val (added, duplicates) = DownloadManager.addTasks(tasksToEnqueue)
                skippedExisting += duplicates
                completed = true
                val summary = summarizeBatchDownloadQueueResult(
                    BatchDownloadQueueResult(
                        addedCount = added,
                        skippedExistingCount = skippedExisting,
                        failedCount = failed,
                    )
                )
                com.android.purebilibili.core.ui.AppStatusPillBus.dismiss()
                _toastEvent.send(summary)
            } finally {
                if (!completed) com.android.purebilibili.core.ui.AppStatusPillBus.dismiss()
            }
        }
    }

    private suspend fun buildEpisodeDownloadTask(
        state: BangumiPlayerState.Success,
        episode: BangumiEpisode,
        episodeSortIndex: Int,
        episodeCount: Int,
        requestedQuality: Int,
        options: DownloadOptions,
        requireExactQuality: Boolean = false,
    ): DownloadTask? {
        val detail = state.seasonDetail
        val owner = detail.upInfo
        val isCourse = isCourseMode
        val normalizedBvid = episode.bvid.ifBlank { "ep${episode.id}" }
        val episodeLabel = listOf(episode.title, episode.longTitle)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { val n = episodeSortIndex.coerceAtLeast(1); localizedString(R.string.w12_pgm_ep_lec_fmt, "第${n}讲", n) }
        val groupPrefix = if (isCourse) "course" else "bangumi"
        if (isBatchAudioDownloadQuality(requestedQuality)) {
            return resolveBangumiEpisodeDownloadTask(
                detail = detail,
                episode = episode,
                episodeSortIndex = episodeSortIndex,
                episodeCount = episodeCount,
                requestedQuality = requestedQuality,
                isCourse = isCourse,
                options = options,
            )
        }
        val canReuseCurrent = episode.id == state.currentEpisode.id &&
            requestedQuality == state.quality &&
            !state.playUrl.isNullOrBlank() &&
            (!requireExactQuality || (!state.isPreview && !state.audioUrl.isNullOrBlank()))
        if (canReuseCurrent) {
            val qualityIndex = state.acceptQuality.indexOf(state.quality)
            val qualityDesc = state.acceptDescription.getOrNull(qualityIndex) ?: "${state.quality}P"
            val videoUrl = state.playUrl.orEmpty()
            val audioUrl = state.audioUrl.orEmpty()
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
                quality = state.quality,
                qualityDesc = qualityDesc,
                videoUrl = videoUrl,
                audioUrl = audioUrl,
                videoBackupUrls = state.cachedDash?.video.orEmpty().downloadVideoBackupUrls(videoUrl),
                audioBackupUrls = state.cachedDash?.allDownloadAudioTracks().orEmpty().downloadAudioBackupUrls(audioUrl),
                pgcEpisodeId = episode.id,
                pgcSeasonId = detail.seasonId,
                isCourse = isCourse,
                options = options,
            )
        }

        return resolveBangumiEpisodeDownloadTask(
            detail = detail,
            episode = episode,
            episodeSortIndex = episodeSortIndex,
            episodeCount = episodeCount,
            requestedQuality = requestedQuality,
            isCourse = isCourse,
            options = options,
            fallbackAcceptQuality = state.acceptQuality,
            fallbackAcceptDescription = state.acceptDescription,
            requireExactQuality = requireExactQuality,
        )
    }
    
    /**
     * 切换清晰度
     */
    /**
     * DRM 加密流（课程高码率档常见）当前播放器不支持解密。对齐 PiliPlus 的实际表现：
     * 低档清晰度（qn=80 蓝光）下发的是未加密流，因此收到 DRM 错误时自动降档重试一次。
     */
    fun handlePlaybackDrmError() {
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return
        if (currentState.quality > 80) {
            viewModelScope.launch {
                _toastEvent.send(localizedString(R.string.w12_pgm_drm_downgraded_bluray, "当前清晰度受版权保护，已切换为蓝光"))
                changeQuality(80)
            }
        } else {
            viewModelScope.launch {
                _toastEvent.send(localizedString(R.string.w12_pgm_drm_blocked, "该内容受版权保护，暂时无法播放"))
            }
        }
    }

    fun changeQuality(qualityId: Int) {
        val followSession = ensureFollowCacheSession()
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return
        val currentPos = getPlayerCurrentPosition()
        
        viewModelScope.launch {
            val isCourse = currentState.seasonDetail.seasonType == 10
            val playUrlResult = BangumiRepository.getBangumiPlayUrl(
                epId = currentState.currentEpisode.id,
                qn = qualityId,
                cid = currentState.currentEpisode.cid,
                bvid = currentState.currentEpisode.bvid,
                seasonId = currentState.seasonDetail.seasonId,
                aid = currentState.currentEpisode.aid,
                isCourse = isCourse
            )
            
            playUrlResult.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            if (!acceptsFollowSession(followSession)) return@launch
            playUrlResult.onSuccess { playData ->
                val videoUrl: String?
                val audioUrl: String?
                val dashManifest: String?
                val durlSegmentUrls: List<String>
                val dash = playData.dash?.let { source ->
                    source.copy(video = com.android.purebilibili.core.util.VideoTrackCapabilities.filterForPlayback(
                        checkNotNull(NetworkModule.appContext), source.video,
                    ))
                }
                val audioSelection = dash?.let {
                    resolveAudioStreamSelection(
                        dash = it,
                        requestedAudioQuality = currentState.requestedAudioQuality,
                        playbackSpeed = exoPlayer?.playbackParameters?.speed ?: 1.0f,
                        isDolbyAudioSupported = MediaUtils.isDolbyAtmosAudioSupported(),
                        isDolbyAudioSoftwareDecoded = MediaUtils.isDolbySoftwareAudioDecoderRequired()
                    )
                }
                
                if (dash != null) {
                    //  设备支持 HEVC 时优先 hev1（HDR/杜比视界轨道基本为 HEVC），否则回退 avc1 保证可解码
                    val video = dash.getBestVideo(
                        qualityId,
                        preferCodec = resolveBangumiPreferredCodec(isCourse),
                        isHevcSupported = MediaUtils.isHevcSupportedForPlayback(NetworkModule.appContext),
                        isAv1Supported = MediaUtils.isAv1SupportedForPlayback(NetworkModule.appContext),
                        isDolbyVisionSupported = MediaUtils.isDolbyVisionSupported(NetworkModule.appContext),
                        isDolbyVisionCodecSupported = MediaUtils.dolbyVisionCodecPredicate(NetworkModule.appContext),
                    )
                    val audio = audioSelection?.selected?.track
                    val resolvedCdn = resolveBangumiCdnUrls(
                        video = video,
                        audio = audio,
                        fallbackVideoUrl = video?.getValidUrl(),
                        fallbackAudioUrl = audio?.getValidUrl(),
                    )
                    videoUrl = resolvedCdn.first
                    audioUrl = resolvedCdn.second
                    dashManifest = buildBangumiDashManifest(
                        dash = dash,
                        video = video,
                        videoUrl = videoUrl,
                        audio = audio,
                        audioUrl = audioUrl,
                        durationMs = playData.timelength.takeIf { it > 0L }
                            ?: dash.duration.toLong() * 1000L
                    )
                    durlSegmentUrls = emptyList()
                } else {
                    durlSegmentUrls = collectPlayableDurlUrls(
                        when {
                            !playData.durl.isNullOrEmpty() -> playData.durl
                            !playData.durls.isNullOrEmpty() -> playData.durls
                            else -> null
                        }
                    )
                    videoUrl = durlSegmentUrls.firstOrNull()
                    audioUrl = null
                    dashManifest = null
                }
                
                if (videoUrl.isNullOrEmpty()) return@onSuccess
                val qualityOptions = resolveBangumiQualityOptions(playData)
                var applied = false
                _uiState.update { state ->
                    val latestState = state as? BangumiPlayerState.Success ?: return@update state
                    if (latestState.currentEpisode.id != currentState.currentEpisode.id) return@update latestState
                    applied = true
                    latestState.copy(
                        playUrl = videoUrl,
                        audioUrl = audioUrl,
                        quality = playData.quality,
                        acceptQuality = qualityOptions.ids.ifEmpty { latestState.acceptQuality },
                        acceptDescription = qualityOptions.labels.ifEmpty { latestState.acceptDescription },
                        cachedDash = dash,
                        requestedAudioQuality = latestState.requestedAudioQuality,
                        selectedAudioQuality = audioSelection?.selectedPreferenceId ?: -1,
                        availableAudioQualities = audioSelection?.availableOptions.orEmpty(),
                        audioFallbackReason = audioSelection?.fallbackReason
                    )
                }
                if (!applied) return@onSuccess
                
                //  [修复] 切换清晰度时使用 resetPlayer=false 减少闪烁，并传入正确业务 Referer
                val referer = if (isCourse) {
                    "https://www.bilibili.com/cheese/play/ep${currentState.currentEpisode.id}"
                } else {
                    "https://www.bilibili.com/bangumi/play/ep${currentState.currentEpisode.id}"
                }
                val playWhenReady = exoPlayer?.playWhenReady ?: currentLoadAutoPlay
                if (audioUrl.isNullOrEmpty() && durlSegmentUrls.size > 1) {
                    playSegmentedVideo(
                        segmentUrls = durlSegmentUrls,
                        seekToMs = currentPos,
                        resetPlayer = false,
                        referer = referer,
                        playWhenReady = playWhenReady,
                    )
                } else {
                    playDashVideo(
                        videoUrl = videoUrl,
                        audioUrl = audioUrl,
                        seekToMs = currentPos,
                        resetPlayer = false,
                        referer = referer,
                        dashManifest = dashManifest,
                        playWhenReady = playWhenReady,
                    )
                }
            }
        }
    }

    /** 统一应用 CDN 插件与设置页的播放线路偏好（使番剧/课程与普通视频共享一致的海外/测速选线能力）。 */
    private suspend fun resolveBangumiCdnUrls(
        video: DashVideo?,
        audio: DashAudio?,
        fallbackVideoUrl: String?,
        fallbackAudioUrl: String?,
    ): Pair<String?, String?> {
        val rawVideoUrls = buildList {
            fallbackVideoUrl?.takeIf { it.isNotBlank() }?.let(::add)
            video?.baseUrl?.takeIf { it.isNotBlank() }?.let(::add)
            video?.backupUrl.orEmpty().filter { it.isNotBlank() }.forEach(::add)
        }.distinct()
        if (rawVideoUrls.isEmpty()) return fallbackVideoUrl to fallbackAudioUrl
        val rawAudioUrls = buildList {
            fallbackAudioUrl?.takeIf { it.isNotBlank() }?.let(::add)
            audio?.baseUrl?.takeIf { it.isNotBlank() }?.let(::add)
            audio?.backupUrl.orEmpty().filter { it.isNotBlank() }.forEach(::add)
        }.distinct()
        val originalCandidates = com.android.purebilibili.feature.plugin.buildPlaybackCdnCandidates(
            videoUrls = rawVideoUrls,
            audioUrls = rawAudioUrls,
        )
        val cdnRewrite = PluginManager.getEnabledPlugins(PlaybackCdnPlugin::class)
            .firstOrNull()
            ?.rewritePlaybackCandidates(rawVideoUrls, rawAudioUrls)
        val preference = NetworkModule.appContext?.let { context ->
            runCatching {
                com.android.purebilibili.feature.plugin.PlaybackCdnPreference.fromStorageValue(
                    SettingsManager.getPlaybackCdnPreference(context).first()
                )
            }.getOrDefault(com.android.purebilibili.feature.plugin.PlaybackCdnPreference.DEFAULT)
        } ?: com.android.purebilibili.feature.plugin.PlaybackCdnPreference.DEFAULT
        val preferred = com.android.purebilibili.feature.plugin.applyPlaybackCdnPreference(
            candidates = cdnRewrite?.candidates ?: originalCandidates,
            preference = preference,
            pluginApplied = cdnRewrite != null,
            measuredPreference = if (cdnRewrite == null && preference == com.android.purebilibili.feature.plugin.PlaybackCdnPreference.AUTO) {
                com.android.purebilibili.feature.plugin.CdnSpeedTest.recommendedPreference()
            } else null,
        )
        val resolvedVideo = preferred.firstOrNull()?.videoUrl?.takeIf { it.isNotBlank() } ?: fallbackVideoUrl
        val resolvedAudio = preferred.firstOrNull()?.audioUrl?.takeIf { it.isNotBlank() } ?: fallbackAudioUrl
        return resolvedVideo to resolvedAudio
    }

    private fun resolveBangumiAudioCdnUrl(audio: DashAudio?, fallbackAudioUrl: String): String {
        val urls = buildList {
            add(fallbackAudioUrl)
            audio?.baseUrl?.takeIf { it.isNotBlank() }?.let(::add)
            audio?.backupUrl.orEmpty().filter { it.isNotBlank() }.forEach(::add)
        }.distinct()
        return com.android.purebilibili.feature.plugin.selectPlaybackCdnUrl(
            urls = urls,
            preference = com.android.purebilibili.feature.plugin.PlaybackCdnPreference.AUTO,
            measuredPreference = com.android.purebilibili.feature.plugin.CdnSpeedTest.recommendedPreference(),
        )
    }

    /**
     * 切换音质。只有播放器源成功替换后才写入长期记忆。
     */
    fun changeAudioQuality(audioQuality: Int) {
        viewModelScope.launch {
            val switched = switchAudioQuality(audioQuality)
            if (!switched) {
                _toastEvent.send(localizedString(R.string.w12_pgm_audio_switch_failed, "音质切换失败，请稍后重试"))
                return@launch
            }

            NetworkModule.appContext?.let { context ->
                SettingsManager.setAudioQuality(context, audioQuality)
            }
            sendAudioSelectionToast()
        }
    }

    /**
     * 仅更新倍速，保留当前音轨、视频缓冲和播放状态。
     */
    fun applyPlaybackSpeedFromUi(speed: Float) {
        val player = exoPlayer ?: return
        val normalizedSpeed = speed.coerceAtLeast(0.1f)
        player.setPlaybackSpeed(normalizedSpeed)
    }

    private fun switchAudioQuality(audioQuality: Int): Boolean {
        ensureFollowCacheSession()
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return false
        val player = exoPlayer ?: return false
        val dash = currentState.cachedDash ?: return false
        val videoUrl = currentState.playUrl?.takeIf { it.isNotBlank() } ?: return false
        val selection = resolveAudioStreamSelection(
            dash = dash,
            requestedAudioQuality = audioQuality,
            playbackSpeed = player.playbackParameters.speed,
            isDolbyAudioSupported = MediaUtils.isDolbyAtmosAudioSupported(),
            isDolbyAudioSoftwareDecoded = MediaUtils.isDolbySoftwareAudioDecoderRequired()
        )
        val rawAudioUrl = selection.selected?.track?.getValidUrl()
            ?.takeIf { it.isNotBlank() }
            ?: return false
        val audioUrl = resolveBangumiAudioCdnUrl(selection.selected?.track, rawAudioUrl)
        val selectedVideo = dash.video.firstOrNull { it.getValidUrl() == videoUrl }
            ?: dash.getBestVideo(
                currentState.quality,
                preferCodec = resolveBangumiPreferredCodec(currentState.seasonDetail.seasonType == 10),
                isHevcSupported = MediaUtils.isHevcSupportedForPlayback(NetworkModule.appContext),
                isAv1Supported = MediaUtils.isAv1SupportedForPlayback(NetworkModule.appContext),
                isDolbyVisionSupported = MediaUtils.isDolbyVisionSupported(NetworkModule.appContext),
            )
        val dashManifest = buildBangumiDashManifest(
            dash = dash,
            video = selectedVideo,
            videoUrl = videoUrl,
            audio = selection.selected?.track,
            audioUrl = audioUrl,
            durationMs = player.duration.takeIf { it > 0L } ?: 0L
        )
        val currentPosition = player.currentPosition.coerceAtLeast(0L)
        val playWhenReady = player.playWhenReady
        val referer = if (currentState.seasonDetail.seasonType == 10) {
            "https://www.bilibili.com/cheese/play/ep${currentState.currentEpisode.id}"
        } else {
            "https://www.bilibili.com/bangumi/play/ep${currentState.currentEpisode.id}"
        }

        playDashVideo(
            videoUrl = videoUrl,
            audioUrl = audioUrl,
            seekToMs = currentPosition,
            resetPlayer = false,
            referer = referer,
            dashManifest = dashManifest,
            playWhenReady = playWhenReady,
        )
        _uiState.update { state ->
            val latest = state as? BangumiPlayerState.Success ?: return@update state
            if (latest.currentEpisode.id != currentState.currentEpisode.id) return@update latest
            latest.copy(
                audioUrl = audioUrl,
                requestedAudioQuality = audioQuality,
                selectedAudioQuality = selection.selectedPreferenceId,
                availableAudioQualities = selection.availableOptions,
                audioFallbackReason = selection.fallbackReason
            )
        }
        return true
    }

    private suspend fun sendAudioSelectionToast() {
        val state = _uiState.value as? BangumiPlayerState.Success ?: return
        val selectedLabel = state.availableAudioQualities
            .firstOrNull { it.preferenceId == state.selectedAudioQuality }
            ?.label
            ?: "AAC"
        val message = when (state.audioFallbackReason) {
            AudioFallbackReason.SPEED_INCOMPATIBLE ->
                localizedString(R.string.w12_pgm_audio_fallback_speed_fmt, localizedString(R.string.w12_pgm_audio_fallback_speed_fmt, localizedString(R.string.w12_pgm_audio_fallback_speed_fmt, localizedString(R.string.w12_pgm_audio_fallback_speed_fmt, "当前倍速暂不支持所选音质，已临时使用 $selectedLabel", selectedLabel), selectedLabel), selectedLabel), selectedLabel)
            AudioFallbackReason.REQUESTED_UNAVAILABLE ->
                localizedString(R.string.w12_pgm_audio_fallback_video_fmt, localizedString(R.string.w12_pgm_audio_fallback_video_fmt, localizedString(R.string.w12_pgm_audio_fallback_video_fmt, localizedString(R.string.w12_pgm_audio_fallback_video_fmt, "当前视频不支持所选音质，已使用 $selectedLabel", selectedLabel), selectedLabel), selectedLabel), selectedLabel)
            AudioFallbackReason.DECODER_ERROR ->
                localizedString(R.string.w12_pgm_audio_fallback_codec_fmt, localizedString(R.string.w12_pgm_audio_fallback_codec_fmt, localizedString(R.string.w12_pgm_audio_fallback_codec_fmt, localizedString(R.string.w12_pgm_audio_fallback_codec_fmt, "当前设备无法稳定解码所选音质，已临时使用 $selectedLabel", selectedLabel), selectedLabel), selectedLabel), selectedLabel)
            AudioFallbackReason.NO_PLAYABLE_AUDIO -> localizedString(R.string.w12_pgm_audio_none_available, "当前视频没有可用音轨")
            null -> localizedString(R.string.w12_pgm_audio_switched_fmt, "✓ 已切换至 $selectedLabel", selectedLabel)
        }
        _toastEvent.send(message)
    }
    
    /**
     * 追番/取消追番
     */
    fun toggleFollow() {
        ensureFollowCacheSession()
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return
        val isFollowing = isBangumiFollowed(currentState.seasonDetail.userStatus)
        updateFollowStatus(
            status = if (isFollowing) {
                BANGUMI_FOLLOW_STATUS_UNFOLLOW
            } else {
                BANGUMI_FOLLOW_STATUS_WATCHING
            }
        )
    }

    fun updateFollowStatus(status: Int) {
        val session = ensureFollowCacheSession()
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return
        val seasonId = currentState.seasonDetail.seasonId
        val wasFollowing = resolveBangumiMergedFollowStatus(
            seasonId, currentState.seasonDetail.userStatus,
            followStatusCache, followStatusValueCache, followedSeasonIds
        ).isFollowing
        val isCourse = isCourseMode || currentState.seasonDetail.seasonType == 10
        
        viewModelScope.launch {
            if (!acceptsFollowSession(session)) return@launch
            val result = when {
                status == BANGUMI_FOLLOW_STATUS_UNFOLLOW -> {
                    BangumiRepository.unfollowBangumi(seasonId, isCourse = isCourse)
                }
                wasFollowing && !isCourse -> {
                    BangumiRepository.updateBangumiFollowStatus(seasonId, status)
                }
                status == BANGUMI_FOLLOW_STATUS_WATCHING || isCourse -> {
                    BangumiRepository.followBangumi(seasonId, isCourse = isCourse)
                }
                else -> {
                    val followResult = BangumiRepository.followBangumi(seasonId, isCourse = isCourse)
                    followResult.exceptionOrNull()?.let { if (it is CancellationException) throw it }
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    if (!acceptsFollowSession(session)) return@launch
                    if (followResult.isSuccess) {
                        BangumiRepository.updateBangumiFollowStatus(seasonId, status)
                    } else {
                        Result.failure(followResult.exceptionOrNull() ?: Exception(localizedString(R.string.w12_pgm_follow_failed, "追番失败")))
                    }
                }
            }
            
            result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            if (!acceptsFollowSession(session)) return@launch
            if (result.isSuccess) {
                //  [修复] 立即更新本地状态，不等待重新获取
                val newIsFollowing = status != BANGUMI_FOLLOW_STATUS_UNFOLLOW
                followStatusCache[seasonId] = newIsFollowing
                if (newIsFollowing) {
                    followedSeasonIds.add(seasonId)
                    followStatusValueCache[seasonId] = status
                } else {
                    followedSeasonIds.remove(seasonId)
                    followStatusValueCache.remove(seasonId)
                }
                var toastStatus: UserStatus? = null
                _uiState.update { state ->
                    val latestState = state as? BangumiPlayerState.Success ?: return@update state
                    if (latestState.seasonDetail.seasonId != seasonId) return@update latestState
                    val updatedUserStatus = (latestState.seasonDetail.userStatus ?: currentState.seasonDetail.userStatus)?.copy(
                        follow = if (newIsFollowing) 1 else 0,
                        followStatus = if (newIsFollowing) status else 0
                    ) ?: UserStatus(
                        follow = if (newIsFollowing) 1 else 0,
                        followStatus = if (newIsFollowing) status else 0
                    )
                    toastStatus = updatedUserStatus
                    val updatedDetail = latestState.seasonDetail.copy(userStatus = updatedUserStatus)
                    latestState.copy(seasonDetail = updatedDetail)
                }
                val resolvedToastStatus = toastStatus ?: UserStatus(
                    follow = if (newIsFollowing) 1 else 0,
                    followStatus = if (newIsFollowing) status else 0
                )
                
                //  显示 Toast 反馈
                _toastEvent.send(
                    if (newIsFollowing) {
                        if (isCourse) localizedString(R.string.w12_fav_success, "收藏成功") else localizedString(R.string.w12_pgm_marked_as_fmt, "已标记为${resolveBangumiFollowStatusLabel(resolvedToastStatus)}", resolveBangumiFollowStatusLabel(resolvedToastStatus))
                    } else {
                        if (isCourse) localizedString(R.string.w12_fav_removed, "已取消收藏") else localizedString(R.string.w12_pgm_unfollowed_anime, "已取消追番")
                    }
                )
            } else {
                _toastEvent.send(localizedString(R.string.w12_operation_failed_retry, "操作失败，请重试"))
            }
        }
    }

    fun toggleWatchLater() {
        val session = ensureFollowCacheSession()
        val state = _uiState.value as? BangumiPlayerState.Success ?: return
        val episode = state.currentEpisode
        if (TokenManager.csrfCache.isNullOrBlank()) { _toastEvent.trySend(localizedString(R.string.w12_please_login, "请先登录")); return }
        if (episode.aid <= 0L) { _toastEvent.trySend(localizedString(R.string.w12_pgm_ep_watchlater_unsupported, "当前剧集暂不支持稍后再看")); return }
        if (state.watchLaterBusy) return
        val generation = ++watchLaterRequestGeneration
        _uiState.update { current ->
            (current as? BangumiPlayerState.Success)?.takeIf { it.currentEpisode.id == episode.id }
                ?.copy(watchLaterBusy = true) ?: current
        }
        viewModelScope.launch {
            fun isCurrent(): Boolean {
                val current = _uiState.value as? BangumiPlayerState.Success
                return acceptsFollowSession(session) && generation == watchLaterRequestGeneration &&
                    current != null && current.currentEpisode.id == episode.id &&
                    current.currentEpisode.aid == episode.aid
            }
            try {
                if (!isCurrent()) return@launch
                val added = ActionRepository.toggleWatchLater(
                    episode.aid, state.inWatchLater?.not(), ::isCurrent
                ).getOrThrow()
                if (!isCurrent()) return@launch
                _uiState.update { current ->
                    (current as? BangumiPlayerState.Success)?.takeIf {
                        it.currentEpisode.id == episode.id && it.currentEpisode.aid == episode.aid
                    }?.copy(inWatchLater = added) ?: current
                }
                _toastEvent.trySend(if (added) localizedString(R.string.w12_watchlater_added, "已加入稍后再看") else localizedString(R.string.w12_watchlater_removed, "已移出稍后再看"))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (isCurrent()) _toastEvent.trySend(error.message ?: localizedString(R.string.w12_watchlater_failed, "稍后再看操作失败"))
            } finally {
                if (acceptsFollowSession(session) && generation == watchLaterRequestGeneration) {
                    _uiState.update { current ->
                        (current as? BangumiPlayerState.Success)?.takeIf {
                            it.currentEpisode.id == episode.id && it.currentEpisode.aid == episode.aid
                        }?.copy(watchLaterBusy = false) ?: current
                    }
                }
            }
        }
    }

    fun tripleEpisode() {
        val session = ensureFollowCacheSession()
        val state = _uiState.value as? BangumiPlayerState.Success ?: return
        val episodeId = state.currentEpisode.id
        val csrf = TokenManager.csrfCache.orEmpty()
        if (episodeId <= 0L || csrf.isBlank()) {
            _toastEvent.trySend(if (csrf.isBlank()) localizedString(R.string.w12_please_login, "请先登录") else localizedString(R.string.w12_pgm_ep_triple_unsupported, "当前剧集暂不支持三连"))
            return
        }
        if (tripleEpisodeInFlight != null || likeToggleMutex.isLocked || _coinDialogVisible.value || _favoriteFolders.value != null) {
            _toastEvent.trySend(localizedString(R.string.w12_wait_current_action, "请先完成当前操作"))
            return
        }
        interactionRevision++
        tripleEpisodeInFlight = episodeId
        _uiState.update { current ->
            (current as? BangumiPlayerState.Success)?.takeIf { it.currentEpisode.id == episodeId }
                ?.copy(tripleInProgress = true) ?: current
        }
        viewModelScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    NetworkModule.bangumiApi.tripleBangumiEpisode(
                        episodeId, csrf, "https://www.bilibili.com/bangumi/play/ep$episodeId"
                    )
                }
                if (!acceptsFollowSession(session)) return@launch
                if ((_uiState.value as? BangumiPlayerState.Success)?.currentEpisode?.id != episodeId) return@launch
                if (response.code != 0) {
                    _toastEvent.trySend(response.message.ifBlank { localizedString(R.string.w12_triple_failed, "三连失败") })
                } else {
                    val result = response.data
                    var applied = false
                    _uiState.update { current ->
                        val latest = current as? BangumiPlayerState.Success ?: return@update current
                        if (latest.currentEpisode.id != episodeId) return@update latest
                        applied = true
                        latest.copy(
                            isLiked = latest.isLiked || result?.like == 1,
                            likeStatusKnown = latest.likeStatusKnown || result?.like == 1,
                            coinCount = if (result?.coin == 1) maxOf(latest.coinCount, 2) else latest.coinCount,
                            isFavorited = if (result?.favorite == 1) true else latest.isFavorited,
                        )
                    }
                    if (!applied) return@launch
                    val completed = buildList {
                        if (result?.like == 1) add(localizedString(R.string.w12_like, "点赞"))
                        if (result?.coin == 1) add(localizedString(R.string.w12_coin, "投币"))
                        if (result?.favorite == 1) add(localizedString(R.string.w12_favorite, "收藏"))
                    }
                    val joined = completed.joinToString("、")
                    _toastEvent.trySend(if (completed.isEmpty()) localizedString(R.string.w12_pgm_triple_submitted, "操作已提交，请查看互动状态") else localizedString(R.string.w12_pgm_triple_completed_fmt, "已完成：$joined", joined))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (acceptsFollowSession(session)) _toastEvent.trySend(error.message ?: localizedString(R.string.w12_triple_failed, "三连失败"))
            } finally {
                if (tripleEpisodeInFlight == episodeId) tripleEpisodeInFlight = null
                if (acceptsFollowSession(session)) {
                    _uiState.update { current ->
                        (current as? BangumiPlayerState.Success)?.takeIf { it.currentEpisode.id == episodeId }
                            ?.copy(tripleInProgress = false) ?: current
                    }
                }
            }
        }
    }

    fun openFavoriteFolders() {
        val session = ensureFollowCacheSession()
        val current = _uiState.value as? BangumiPlayerState.Success ?: return
        val episode = current.currentEpisode
        if (TokenManager.csrfCache.isNullOrBlank()) { _toastEvent.trySend(localizedString(R.string.w12_please_login, "请先登录")); return }
        if (episode.aid <= 0L) { _toastEvent.trySend(localizedString(R.string.w12_pgm_ep_fav_unsupported, "当前剧集暂不支持收藏")); return }
        if (tripleEpisodeInFlight != null) return
        val generation = ++favoriteRequestGeneration
        _favoriteFolders.value = BangumiFavoriteFoldersState(episode.id, episode.aid)
        viewModelScope.launch { loadFavoriteFolders(session, generation, preserveSelection = false) }
    }

    private suspend fun loadFavoriteFolders(session: BangumiFollowSession, generation: Long, preserveSelection: Boolean) {
        val state = _favoriteFolders.value ?: return
        if (!acceptsFollowSession(session) || favoriteRequestGeneration != generation) return
        val result = interactionUseCase.getFavoriteFolders(state.aid)
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        if (!acceptsFollowSession(session) || favoriteRequestGeneration != generation) return
        if (_favoriteFolders.value == null) return
        result.onSuccess { folders ->
            val original = folders.filter { it.fav_state == 1 }.map(::resolveFavoriteFolderMediaId).filter { it > 0 }.toSet()
            val validFolderIds = folders.map(::resolveFavoriteFolderMediaId).toSet()
            var targetEpisodeId = 0L
            var targetAid = 0L
            _favoriteFolders.update { latest ->
                if (latest == null) null else {
                    targetEpisodeId = latest.episodeId
                    targetAid = latest.aid
                    val selected = if (preserveSelection) latest.selected.intersect(validFolderIds) else original
                    latest.copy(loading = false, folders = folders, original = original, selected = selected)
                }
            }
            if (targetEpisodeId > 0L) {
                _uiState.update { playerState ->
                    val player = playerState as? BangumiPlayerState.Success ?: return@update playerState
                    if (player.currentEpisode.id == targetEpisodeId && player.currentEpisode.aid == targetAid) {
                        player.copy(isFavorited = original.isNotEmpty())
                    } else player
                }
            }
        }.onFailure {
            if (it is CancellationException) throw it
            _favoriteFolders.update { latest ->
                if (preserveSelection) latest?.copy(loading = false) else null
            }
            _toastEvent.trySend(it.message ?: localizedString(R.string.w12_fav_folders_load_failed, "加载收藏夹失败"))
        }
    }

    fun toggleFavoriteFolder(folder: FavFolder) {
        val id = resolveFavoriteFolderMediaId(folder)
        if (id <= 0L) return
        _favoriteFolders.update { state ->
            if (state == null || state.loading || state.saving) state
            else state.copy(selected = if (id in state.selected) state.selected - id else state.selected + id)
        }
    }

    fun dismissFavoriteFolders() {
        if (_favoriteFolders.value?.saving == true) return
        favoriteRequestGeneration++
        _favoriteFolders.value = null
    }

    fun saveFavoriteFolders() {
        val session = ensureFollowCacheSession()
        var snapshot: BangumiFavoriteFoldersState? = null
        var shouldDismiss = false
        _favoriteFolders.update { current ->
            if (current == null || current.loading || current.saving) current
            else {
                val mutation = resolveFavoriteFolderMutation(current.original, current.selected)
                if (mutation.addFolderIds.isEmpty() && mutation.removeFolderIds.isEmpty()) {
                    shouldDismiss = true
                    current
                } else {
                    snapshot = current
                    current.copy(saving = true)
                }
            }
        }
        if (shouldDismiss) { dismissFavoriteFolders(); return }
        val state = snapshot ?: return
        val mutation = resolveFavoriteFolderMutation(state.original, state.selected)
        val generation = favoriteRequestGeneration
        viewModelScope.launch {
            if (!acceptsFollowSession(session) || generation != favoriteRequestGeneration) return@launch
            val result = interactionUseCase.updateFavoriteFolders(state.aid, mutation.addFolderIds, mutation.removeFolderIds)
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            if (!acceptsFollowSession(session) || generation != favoriteRequestGeneration) return@launch
            result.onSuccess {
                _uiState.update { playerState ->
                    val current = playerState as? BangumiPlayerState.Success ?: return@update playerState
                    if (current.currentEpisode.id == state.episodeId && current.currentEpisode.aid == state.aid) {
                        current.copy(isFavorited = state.selected.isNotEmpty())
                    } else current
                }
                _favoriteFolders.value = null
                _toastEvent.trySend(if (state.selected.isEmpty()) localizedString(R.string.w12_fav_removed, "已取消收藏") else localizedString(R.string.w12_fav_settings_saved, "收藏设置已保存"))
            }.onFailure {
                if (it is CancellationException) throw it
                _favoriteFolders.update { current -> current?.copy(saving = false) }
                _toastEvent.trySend(it.message ?: localizedString(R.string.w12_fav_failed, "收藏失败"))
            }
        }
    }

    fun createFavoriteFolder(title: String, intro: String, isPrivate: Boolean) {
        val session = ensureFollowCacheSession()
        var started = false
        _favoriteFolders.update { current ->
            if (current == null || current.loading || current.saving) current
            else {
                started = true
                current.copy(loading = true)
            }
        }
        if (!started) return
        val generation = favoriteRequestGeneration
        viewModelScope.launch {
            if (!acceptsFollowSession(session) || generation != favoriteRequestGeneration) return@launch
            val result = ActionRepository.createFavFolder(title, intro, isPrivate)
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            if (!acceptsFollowSession(session) || generation != favoriteRequestGeneration) return@launch
            result.onSuccess { loadFavoriteFolders(session, generation, preserveSelection = true) }
                .onFailure {
                    if (it is CancellationException) throw it
                    _favoriteFolders.update { current -> current?.copy(loading = false) }
                    _toastEvent.trySend(it.message ?: localizedString(R.string.w12_fav_folder_create_failed, "创建收藏夹失败"))
                }
        }
    }

    fun toggleLike() {
        val session = ensureFollowCacheSession()
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return
        if (tripleEpisodeInFlight == currentState.currentEpisode.id) return
        val aid = currentState.currentEpisode.aid
        if (aid <= 0L) {
            viewModelScope.launch {
                _likeFeedbackEvents.send(localizedString(R.string.w12_pgm_ep_like_unsupported, "当前剧集暂不支持点赞"))
            }
            return
        }

        viewModelScope.launch {
            likeToggleMutex.withLock {
                fun isCurrent(): Boolean = acceptsFollowSession(session) &&
                    (_uiState.value as? BangumiPlayerState.Success)?.currentEpisode?.id == currentState.currentEpisode.id
                if (!isCurrent()) return@withLock
                val before = _uiState.value as? BangumiPlayerState.Success ?: return@withLock
                val confirmedLike = if (before.likeStatusKnown) before.isLiked else {
                    com.android.purebilibili.feature.video.viewmodel.queryVideoInteractionStatusWithRetry(
                        isCurrent = { isCurrent() },
                        query = { ActionRepository.queryLikeStatus(aid) },
                    ).getOrElse {
                        if (it is kotlinx.coroutines.CancellationException) throw it
                        if (isCurrent()) _likeFeedbackEvents.trySend(localizedString(R.string.w12_pgm_like_status_failed, "点赞状态获取失败，请稍后重试"))
                        return@withLock
                    }
                }
                if (!isCurrent()) return@withLock
                var canProceed = false
                _uiState.update { state ->
                    val confirmed = state as? BangumiPlayerState.Success ?: return@update state
                    if (confirmed.currentEpisode.id != currentState.currentEpisode.id) return@update confirmed
                    canProceed = true
                    confirmed.copy(isLiked = confirmedLike, likeStatusKnown = true)
                }
                if (!canProceed) return@withLock
                val result = interactionUseCase.toggleLike(
                    aid = aid,
                    currentlyLiked = confirmedLike,
                    bvid = currentState.currentEpisode.bvid
                )
                result.onSuccess { liked ->
                    if (!acceptsFollowSession(session)) return@onSuccess
                    var applied = false
                    _uiState.update { state ->
                        val latestState = state as? BangumiPlayerState.Success ?: return@update state
                        if (latestState.currentEpisode.id != currentState.currentEpisode.id) return@update latestState
                        applied = true
                        updateBangumiSuccessInteractionState(
                            state = latestState,
                            isLiked = liked,
                            coinCount = latestState.coinCount
                        ).copy(likeStatusKnown = true)
                    }
                    if (applied && NetworkModule.appContext?.let(com.android.purebilibili.core.store.SettingsManager::isLikeFeedbackBannerEnabledSync) == true) {
                        _likeFeedbackEvents.trySend(if (liked) localizedString(R.string.w12_liked, "已点赞") else localizedString(R.string.w12_unliked, "已取消点赞"))
                    }
                }.onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    if (isCurrent()) _likeFeedbackEvents.trySend(error.message ?: localizedString(R.string.w12_like_failed, "点赞失败"))
                }
            }
        }
    }

    fun openCoinDialog() {
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return
        if (tripleEpisodeInFlight == currentState.currentEpisode.id) return
        if (currentState.currentEpisode.aid <= 0L) {
            viewModelScope.launch {
                _toastEvent.send(localizedString(R.string.w12_pgm_ep_coin_unsupported, "当前剧集暂不支持投币"))
            }
            return
        }
        if (currentState.coinCount >= 2) {
            viewModelScope.launch {
                _toastEvent.send(localizedString(R.string.w12_coin_limit_reached, "已投满2个硬币"))
            }
            return
        }
        _coinDialogVisible.value = true
        fetchUserCoins()
    }

    fun closeCoinDialog() {
        _coinDialogVisible.value = false
    }

    fun doCoin(count: Int, alsoLike: Boolean) {
        val session = ensureFollowCacheSession()
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return
        val aid = currentState.currentEpisode.aid
        if (aid <= 0L) {
            viewModelScope.launch {
                _toastEvent.send(localizedString(R.string.w12_pgm_ep_coin_unsupported, "当前剧集暂不支持投币"))
            }
            return
        }

        _coinDialogVisible.value = false
        viewModelScope.launch {
            val result = interactionUseCase.doCoin(
                aid = aid,
                count = count,
                alsoLike = alsoLike,
                bvid = currentState.currentEpisode.bvid
            )
            result.onSuccess {
                if (!acceptsFollowSession(session)) return@onSuccess
                var applied = false
                _uiState.update { state ->
                    val latestState = state as? BangumiPlayerState.Success ?: return@update state
                    if (latestState.currentEpisode.id != currentState.currentEpisode.id) return@update latestState
                    applied = true
                    applyBangumiCoinResult(
                        state = latestState,
                        coinDelta = count,
                        alsoLike = alsoLike
                    )
                }
                if (!applied) return@onSuccess
                _coinSuccessEvents.trySend(currentState.currentEpisode.id to TokenManager.accountIdentity.value)
                _toastEvent.trySend(localizedString(R.string.w12_coin_success, "投币成功"))
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _toastEvent.trySend(error.message ?: localizedString(R.string.w12_coin_failed, "投币失败"))
            }
        }
    }
    
    /**
     * 重试
     */
    suspend fun sendEpisodeDanmaku(message: String, color: Int, mode: Int, fontSize: Int): Result<Unit> {
        val state = _uiState.value as? BangumiPlayerState.Success
            ?: return Result.failure(IllegalStateException(localizedString(R.string.w12_pgm_ep_not_loaded, "剧集未加载")))
        if (!state.isLoggedIn) return Result.failure(IllegalStateException(localizedString(R.string.w12_please_login, "请先登录")))
        if (state.currentEpisode.aid <= 0 || state.currentEpisode.cid <= 0) {
            return Result.failure(IllegalStateException(localizedString(R.string.w12_pgm_ep_no_danmaku, "该剧集不支持发送弹幕")))
        }
        if (!canShowBangumiDanmaku(state.seasonDetail.rights) ||
            com.android.purebilibili.data.repository.DanmakuRepository.isDanmakuServerDisabled(state.currentEpisode.cid)) {
            return Result.failure(IllegalStateException(localizedString(R.string.w12_pgm_ep_danmaku_closed, "该剧集已关闭弹幕")))
        }
        val gradual = color == com.android.purebilibili.feature.video.ui.components.DANMAKU_SEND_VIP_GRADUAL_COLOR
        return com.android.purebilibili.data.repository.DanmakuRepository.sendDanmaku(
            aid = state.currentEpisode.aid, cid = state.currentEpisode.cid, message = message,
            progress = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L,
            color = if (gradual) 16777215 else color, colorful = gradual, mode = mode, fontSize = fontSize,
        ).map { Unit }
    }

    fun saveCover(context: android.content.Context) {
        val state = _uiState.value as? BangumiPlayerState.Success ?: return
        val cover = state.currentEpisode.cover.ifBlank { state.seasonDetail.cover }
        viewModelScope.launch {
            val saved = com.android.purebilibili.feature.download.DownloadManager.saveImageToGallery(
                context, cover, state.seasonDetail.title
            )
            _toastEvent.send(if (saved) localizedString(R.string.w12_live_cover_saved, "封面已保存到相册") else localizedString(R.string.w12_save_failed, "保存失败"))
        }
    }

    fun downloadAudio() {
        val state = _uiState.value as? BangumiPlayerState.Success ?: return
        val audioUrl = state.audioUrl?.takeIf { it.isNotBlank() }
        if (audioUrl == null) {
            viewModelScope.launch { _toastEvent.send(localizedString(R.string.w12_pgm_no_audio_track_download, "该剧集没有可下载的独立音频")) }
            return
        }
        val episode = state.currentEpisode
        val task = com.android.purebilibili.feature.download.DownloadTask(
            aid = episode.aid, bvid = episode.bvid.ifBlank { "ep${episode.id}" }, cid = episode.cid,
            title = state.seasonDetail.title,
            episodeLabel = listOf(episode.title, episode.longTitle).filter { it.isNotBlank() }.joinToString(" "),
            groupKey = "bangumi-audio:${state.seasonDetail.seasonId}",
            groupTitle = state.seasonDetail.title,
            episodeSortIndex = state.currentEpisodeIndex,
            episodeCount = resolveBangumiPlaybackEpisodes(state.seasonDetail, episode.id).size,
            cover = episode.cover.ifBlank { state.seasonDetail.cover },
            ownerName = state.seasonDetail.title, ownerFace = "",
            duration = (episode.duration / 1000L).toInt(), quality = 0, qualityDesc = localizedString(R.string.w12_audio, "音频"),
            videoUrl = "", audioUrl = audioUrl, isAudioOnly = true,
            audioBackupUrls = state.cachedDash?.allDownloadAudioTracks().orEmpty().downloadAudioBackupUrls(audioUrl),
            pgcEpisodeId = episode.id,
            pgcSeasonId = state.seasonDetail.seasonId,
            isCourse = isCourseMode,
        )
        viewModelScope.launch {
            val started = com.android.purebilibili.feature.download.DownloadManager.addTask(task)
            _toastEvent.send(if (started) localizedString(R.string.w12_audio_download_started, "已开始下载音频") else localizedString(R.string.w12_audio_already_downloaded, "该音频已在下载中或已完成"))
        }
    }

    fun retry() {
        val autoPlay = exoPlayer?.takeIf { it.mediaItemCount > 0 }?.playWhenReady ?: currentLoadAutoPlay
        loadBangumiPlay(
            currentSeasonId,
            currentEpId,
            isCourse = isCourseMode,
            mediaId = currentMediaId,
            autoPlay = autoPlay,
        )
    }

    private fun startBangumiPlaybackHeartbeat(
        detail: BangumiDetail,
        episode: BangumiEpisode
    ) {
        bangumiHeartbeatJob?.cancel()
        // 部分番剧集没有 bvid，历史/进度上报仍应进行（epid/sid 维度）
        val bvid = episode.bvid
        bangumiHeartbeatJob = viewModelScope.launch {
            while (isActive) {
                reportBangumiPlaybackHeartbeat(detail, episode, bvid)
                delay(BANGUMI_HEARTBEAT_INTERVAL_MS)
            }
        }
    }

    private data class BangumiHeartbeatSnapshot(
        val detail: BangumiDetail,
        val episode: BangumiEpisode,
        val bvid: String,
        val currentPositionMs: Long,
        val durationMs: Long,
        val isPlaying: Boolean,
        val writeScope: PlaybackProgressManager.WriteScope?,
    )

    private fun captureBangumiHeartbeatSnapshot(
        detail: BangumiDetail,
        episode: BangumiEpisode,
        bvid: String,
        requirePlaying: Boolean,
    ): BangumiHeartbeatSnapshot {
        val player = exoPlayer
        val posMs = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val durMs = player?.duration?.takeIf { it > 0L } ?: episode.duration.coerceAtLeast(0L)
        val playing = if (requirePlaying) player?.isPlaying == true else true
        return BangumiHeartbeatSnapshot(
            detail = detail,
            episode = episode,
            bvid = bvid,
            currentPositionMs = posMs,
            durationMs = durMs,
            isPlaying = playing,
            writeScope = ensureProgressManager()?.captureWriteScope(),
        )
    }

    private fun persistBangumiLocalProgress(
        snapshot: BangumiHeartbeatSnapshot,
        requirePlaying: Boolean,
    ) {
        val manager = ensureProgressManager() ?: return
        if (shouldSaveBangumiLocalProgressOnHeartbeat(
                bvid = snapshot.bvid,
                isPlaying = snapshot.isPlaying,
                requirePlaying = requirePlaying,
                currentPositionMs = snapshot.currentPositionMs,
                epId = snapshot.episode.id,
            )
        ) {
            manager.saveBangumiEpisodePosition(
                seasonId = snapshot.detail.seasonId,
                epId = snapshot.episode.id,
                bvid = snapshot.bvid,
                cid = snapshot.episode.cid,
                positionMs = snapshot.currentPositionMs,
                durationMs = snapshot.durationMs,
                expectedScope = snapshot.writeScope,
            )
        } else if (snapshot.detail.seasonId > 0L && snapshot.episode.id > 0L) {
            manager.saveBangumiLastEpisode(
                seasonId = snapshot.detail.seasonId,
                epId = snapshot.episode.id,
                expectedScope = snapshot.writeScope,
            )
        }
    }

    fun flushBangumiPlaybackHeartbeat() {
        val currentState = _uiState.value as? BangumiPlayerState.Success ?: return
        // 必须在主线程、exoPlayer 解绑或 onCleared 取消协程之前同步抓拍进度并落盘本地，
        // 避免异步执行时 exoPlayer 已置空或 viewModelScope 已取消导致本地进度丢失。
        val snapshot = captureBangumiHeartbeatSnapshot(
            detail = currentState.seasonDetail,
            episode = currentState.currentEpisode,
            bvid = currentState.currentEpisode.bvid,
            requirePlaying = false,
        )
        persistBangumiLocalProgress(snapshot, requirePlaying = false)
        viewModelScope.launch {
            sendBangumiPlaybackHeartbeat(snapshot)
        }
    }

    private suspend fun reportBangumiPlaybackHeartbeat(
        detail: BangumiDetail,
        episode: BangumiEpisode,
        bvid: String,
        requirePlaying: Boolean = true
    ) {
        val snapshot = captureBangumiHeartbeatSnapshot(
            detail = detail,
            episode = episode,
            bvid = bvid,
            requirePlaying = requirePlaying,
        )
        persistBangumiLocalProgress(snapshot, requirePlaying = requirePlaying)
        sendBangumiPlaybackHeartbeat(snapshot)
    }

    private suspend fun sendBangumiPlaybackHeartbeat(snapshot: BangumiHeartbeatSnapshot) {
        if (!shouldSendBangumiPlaybackHeartbeat(
                isPlaying = snapshot.isPlaying,
                bvid = snapshot.bvid,
                cid = snapshot.episode.cid,
                currentPositionMs = snapshot.currentPositionMs,
                epid = snapshot.episode.id,
                sid = snapshot.detail.seasonId
            )
        ) {
            return
        }
        try {
            com.android.purebilibili.data.repository.VideoRepository.reportPlayHeartbeat(
                bvid = snapshot.bvid,
                cid = snapshot.episode.cid,
                playedTime = snapshot.currentPositionMs.coerceAtLeast(0L) / 1000L,
                aid = snapshot.episode.aid,
                epid = snapshot.episode.id,
                sid = snapshot.detail.seasonId,
                videoType = 4,
                subType = snapshot.detail.seasonType.takeIf { it > 0 }
            )
            com.android.purebilibili.core.util.Logger.d("BangumiPlayerVM", "Heartbeat reported for bangumi: ${snapshot.bvid} cid=${snapshot.episode.cid}")
        } catch (e: Exception) {
            com.android.purebilibili.core.util.Logger.d("BangumiPlayerVM", "Heartbeat failed: ${e.message}")
        }
    }

    private fun verifyPlaybackFollowStatus(detail: BangumiDetail) {
        val session = ensureFollowCacheSession()
        followVerificationJob?.cancel()
        val seasonId = detail.seasonId
        if (detail.seasonType == 10 || followStatusCache.containsKey(seasonId) ||
            followStatusValueCache.containsKey(seasonId) ||
            seasonId in followedSeasonIds || isBangumiFollowed(detail.userStatus)) return
        if (session.session.isNullOrEmpty()) return
        followVerificationJob = viewModelScope.launch {
            if (!acceptsFollowSession(session)) return@launch
            val foundIds = mutableSetOf<Long>()
            val result = preloadFollowedSeasonsForType(
                type = defaultMyFollowTypeForSeasonType(detail.seasonType),
                followedSeasonIds = foundIds,
                targetSeasonId = seasonId
            )
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            if (!acceptsFollowSession(session)) return@launch
            if (!result.requestSucceeded) return@launch
            if ((_uiState.value as? BangumiPlayerState.Success)?.seasonDetail?.seasonId != seasonId) return@launch
            followedSeasonIds.addAll(foundIds)
            if (seasonId !in foundIds) return@launch
            _uiState.update { state ->
                val current = state as? BangumiPlayerState.Success ?: return@update state
                if (current.seasonDetail.seasonId != seasonId) return@update current
                val verifiedStatus = if (!followStatusCache.containsKey(seasonId) &&
                    !followStatusValueCache.containsKey(seasonId) && result.targetFollowStatus != null) {
                    (current.seasonDetail.userStatus ?: UserStatus()).copy(
                        follow = 1, followStatus = result.targetFollowStatus
                    )
                } else current.seasonDetail.userStatus
                val merged = resolveBangumiMergedFollowStatus(
                    seasonId, verifiedStatus, followStatusCache,
                    followStatusValueCache, followedSeasonIds
                )
                val status = (current.seasonDetail.userStatus ?: UserStatus()).copy(
                    follow = if (merged.isFollowing) 1 else 0,
                    followStatus = merged.followStatus
                )
                current.copy(
                    seasonDetail = current.seasonDetail.copy(userStatus = status)
                )
            }
        }
    }

    private fun refreshEpisodeInteractionState(
        episodeAid: Long,
        episodeId: Long
    ) {
        val session = ensureFollowCacheSession()
        val revision = interactionRevision

        val state = _uiState.value as? BangumiPlayerState.Success ?: return
        if (state.seasonDetail.seasonType != 10) {
            if (session.session.isNullOrEmpty()) {
                _uiState.update { current ->
                    (current as? BangumiPlayerState.Success)?.takeIf { it.currentEpisode.id == episodeId }
                        ?.copy(isLiked = false, likeStatusKnown = true, coinCount = 0, isFavorited = false) ?: current
                }
                return
            }
            viewModelScope.launch {
                try {
                    val response = NetworkModule.bangumiApi.getBangumiEpisodeCommunity(episodeId)
                    ensureActive()
                    if (!acceptsFollowSession(session) || revision != interactionRevision) return@launch
                    if ((_uiState.value as? BangumiPlayerState.Success)?.currentEpisode?.id != episodeId) return@launch
                    check(response.code == 0) { response.message.ifBlank { localizedString(R.string.w12_pgm_status_load_failed, "读取番剧互动状态失败") } }
                    val data = requireNotNull(response.data) { localizedString(R.string.w12_pgm_status_empty, "番剧互动状态为空") }
                    _uiState.update { state ->
                        val current = state as? BangumiPlayerState.Success ?: return@update state
                        if (current.currentEpisode.id != episodeId) return@update current
                        current.copy(
                            isLiked = data.like?.let { it == 1 } ?: current.isLiked,
                            likeStatusKnown = current.likeStatusKnown || data.like != null,
                            coinCount = data.coinNumber?.toInt() ?: current.coinCount,
                            isFavorited = data.favorite?.let { it == 1 } ?: current.isFavorited,
                        )
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (acceptsFollowSession(session) && revision == interactionRevision &&
                        (_uiState.value as? BangumiPlayerState.Success)?.currentEpisode?.id == episodeId
                    ) _toastEvent.trySend(error.message ?: localizedString(R.string.w12_pgm_status_load_failed, "读取番剧互动状态失败"))
                }
            }
            return
        }
        if (episodeAid <= 0L) return
        viewModelScope.launch {
            val likeResult = ActionRepository.queryLikeStatus(episodeAid)
            (likeResult.exceptionOrNull() as? kotlinx.coroutines.CancellationException)?.let { throw it }
            val coinCount = runCatching {
                ActionRepository.checkCoinStatus(episodeAid)
            }.onFailure { if (it is CancellationException) throw it }.getOrDefault(0)

            if (!acceptsFollowSession(session) || revision != interactionRevision) return@launch
            val resolvedLike = if (likeResult.isSuccess) {
                ActionRepository.cachedLikeStatus(episodeAid) ?: likeResult.getOrThrow()
            } else null

            _uiState.update { state ->
                val currentState = state as? BangumiPlayerState.Success ?: return@update state
                if (currentState.currentEpisode.id != episodeId || currentState.currentEpisode.aid != episodeAid) {
                    return@update currentState
                }
                updateBangumiSuccessInteractionState(
                    state = currentState,
                    isLiked = resolvedLike ?: currentState.isLiked,
                    coinCount = coinCount
                ).copy(likeStatusKnown = currentState.likeStatusKnown || likeResult.isSuccess)
            }
        }
    }

    private fun fetchUserCoins() {
        viewModelScope.launch {
            _userCoinBalance.value = null
            try {
                if (TokenManager.sessDataCache.isNullOrEmpty()) {
                    _userCoinBalance.value = -4.0
                    return@launch
                }

                val result = withContext(Dispatchers.IO) {
                    withTimeout(5_000L) {
                        NetworkModule.api.getNavInfo()
                    }
                }

                _userCoinBalance.value = when {
                    result.code == 0 && result.data?.isLogin == true -> requireNotNull(result.data).money
                    result.code == 0 -> -3.0
                    else -> -1.0
                }
            } catch (_: TimeoutCancellationException) {
                _userCoinBalance.value = -2.0
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _userCoinBalance.value = -2.0
            }
        }
    }
}
