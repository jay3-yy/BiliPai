// File: feature/video/VideoPlaybackViewModel.kt
//  [重构] 简化版 VideoPlaybackViewModel - 使用 UseCase 层
package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.feature.video.playback.next.PlaybackSwitchKind
import com.android.purebilibili.feature.video.playback.next.PlaybackSwitch
import com.android.purebilibili.feature.video.playback.next.playbackStep

import com.android.purebilibili.core.filter.keepsVideo
import com.android.purebilibili.feature.download.downloadAudioBackupUrls
import com.android.purebilibili.feature.download.downloadAudioForBatch
import com.android.purebilibili.feature.download.downloadVideoBackupUrls
import com.android.purebilibili.core.filter.contentFiltered
import kotlinx.collections.immutable.toImmutableList

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import android.annotation.SuppressLint
import com.android.purebilibili.feature.download.observeDownloadStreamResolution

import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.core.cache.PlayUrlCache
import com.android.purebilibili.core.cooldown.PlaybackCooldownManager
import com.android.purebilibili.core.lifecycle.BackgroundManager
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.plugin.sdk.SkipAction
import com.android.purebilibili.core.plugin.PlayerPluginSessionEntry
import com.android.purebilibili.core.plugin.PlayerPluginSessionHost
import com.android.purebilibili.core.plugin.PluginVideoKey
import com.android.purebilibili.core.plugin.SponsorBlockSessionApi
import com.android.purebilibili.feature.plugin.sponsorBlockAllowedActionTypes
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.store.TodayWatchFeedbackSnapshot
import com.android.purebilibili.core.store.TodayWatchFeedbackStore
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.store.TodayWatchProgress
import com.android.purebilibili.core.store.TodayWatchProfileStore
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.AnalyticsHelper
import com.android.purebilibili.core.util.CrashReporter
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.toUserFriendlyMessage
import com.android.purebilibili.core.util.NetworkUtils
import com.android.purebilibili.data.model.VideoLoadError
import com.android.purebilibili.data.model.response.*
import com.android.purebilibili.data.repository.DanmakuThumbupState
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.repository.VideoNoteRepository
import com.android.purebilibili.data.repository.VideoNoteSavePayload
import com.android.purebilibili.data.repository.ViewGrpcRepository
import com.android.purebilibili.data.repository.resolveVideoPlaybackAuthState
import com.android.purebilibili.data.repository.advertisedVideoQualityIds
import com.android.purebilibili.data.repository.isExactRequestedQualitySelected
import com.android.purebilibili.data.repository.mergeSupplementedDashVideos
import com.android.purebilibili.data.repository.resolveHdrAutoUpgradeCandidates
import com.android.purebilibili.data.repository.shouldScheduleHdrAutoUpgrade
import com.android.purebilibili.data.repository.vipVideoQualityIds
import com.android.purebilibili.feature.plugin.CdnTransferRuntime
import com.android.purebilibili.feature.video.state.PlaybackDiagnosticEvent
import com.android.purebilibili.plugin.sdk.CdnHealthEvent
import com.android.purebilibili.feature.plugin.CdnDashPrefetchRequest
import com.android.purebilibili.feature.plugin.CdnDashSegmentPrefetcher
import com.android.purebilibili.plugin.sdk.CdnLineDiagnostic
import com.android.purebilibili.plugin.sdk.PlaybackCdnPlugin
import com.android.purebilibili.feature.plugin.PlaybackCdnPreference
import com.android.purebilibili.feature.plugin.applyPlaybackCdnPreference
import com.android.purebilibili.feature.plugin.rebindAdaptiveDashSourceForCdnSelection
import com.android.purebilibili.feature.plugin.buildPlaybackCdnCacheKeys
import com.android.purebilibili.feature.plugin.buildCdnLineDiagnostics
import com.android.purebilibili.feature.plugin.buildCdnTrackCacheKey
import com.android.purebilibili.feature.plugin.CDN_HEAD_PROBE_BYTES
import com.android.purebilibili.feature.plugin.CdnByteRange
import com.android.purebilibili.feature.plugin.hostFromCdnUrl
import com.android.purebilibili.feature.plugin.isRiskyCdnUrl
import com.android.purebilibili.feature.plugin.measurePlaybackCdnFallback
import com.android.purebilibili.feature.plugin.normalizeBiliCdnHost
import com.android.purebilibili.feature.plugin.parseCdnByteRange
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate
import com.android.purebilibili.feature.plugin.SponsorBlockInsightStore
import com.android.purebilibili.feature.plugin.SponsorBlockPlaybackSession
import com.android.purebilibili.feature.plugin.SponsorBlockSkipTrigger
import com.android.purebilibili.feature.plugin.SponsorBlockVideoSnapshot
import com.android.purebilibili.feature.plugin.buildSponsorBlockSkipRecord
import com.android.purebilibili.feature.video.controller.QualityManager
import com.android.purebilibili.feature.video.controller.QualityPermissionResult
import com.android.purebilibili.feature.video.note.VideoNoteBlock
import com.android.purebilibili.feature.video.note.VideoNoteContentCodec
import com.android.purebilibili.feature.video.note.VideoNoteEditorDocument
import com.android.purebilibili.feature.video.note.VideoNoteLoadStatus
import com.android.purebilibili.feature.video.note.VideoNotePublicPreview
import com.android.purebilibili.feature.video.note.VideoNoteUiState
import com.android.purebilibili.feature.video.note.afterPrivateNoteDeleted
import com.android.purebilibili.feature.video.note.canSubmitVideoNote
import com.android.purebilibili.feature.video.companion.CompanionTrack
import com.android.purebilibili.feature.video.companion.companionChapters
import com.android.purebilibili.feature.video.note.resolveVideoNoteConflictMessage
import com.android.purebilibili.feature.video.note.resolveVideoNoteEditableDocument
import com.android.purebilibili.feature.video.note.resolveVideoNoteSaveFeedback
import com.android.purebilibili.feature.video.note.shouldLoadVideoNote
import com.android.purebilibili.feature.video.usecase.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.android.purebilibili.feature.audio.player.PlaybackSleepTimer
import com.android.purebilibili.feature.video.player.PlayerBackgroundPlaybackSessions
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.ExternalPlaylistSource
import com.android.purebilibili.feature.video.player.PlaylistManager
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.playback.coordinator.PlaybackCoordinator
import com.android.purebilibili.feature.video.playback.loader.PlaybackRequest
import com.android.purebilibili.feature.video.playback.loader.PlaybackLoadConfig
import com.android.purebilibili.feature.video.playback.loader.PlaybackLoadResult
import com.android.purebilibili.feature.video.playback.loader.PlaybackLoader
import com.android.purebilibili.feature.video.playback.loader.readPlaybackLoadPreferences
import com.android.purebilibili.feature.video.playback.loader.resolveAudioQualityForPlaybackLoad
import com.android.purebilibili.core.player.audio.AudioOutputDeviceInfo
import com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor
import com.android.purebilibili.core.player.audio.resolveRouteAwareAudioQualityPreference
import com.android.purebilibili.core.player.dash.AdaptiveDashPlaybackSource
import com.android.purebilibili.core.player.dash.buildLocalDashManifest
import com.android.purebilibili.core.store.player.PiliPlayerMenuStore
import com.android.purebilibili.feature.video.playback.audio.AudioFallbackReason
import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.playback.audio.AUDIO_QUALITY_AUTO
import com.android.purebilibili.feature.video.playback.audio.AudioStreamKind
import com.android.purebilibili.feature.video.playback.audio.isPremiumAudioPlaybackFailure
import com.android.purebilibili.feature.video.playback.audio.resolveAudioStreamSelection
import com.android.purebilibili.feature.video.playback.audio.resolveRequestedAudioQuality
import com.android.purebilibili.feature.video.playback.policy.PlaybackPostLoadTask
import com.android.purebilibili.feature.video.playback.policy.standardAdaptiveDashAudioTracks
import com.android.purebilibili.feature.video.playback.policy.VideoUiWorkConsumer
import com.android.purebilibili.feature.video.playback.policy.VideoUiWorkKind
import com.android.purebilibili.feature.video.playback.policy.VideoUiWorkMedia
import com.android.purebilibili.feature.video.playback.policy.resolveVideoUiWorkPermission
import com.android.purebilibili.feature.video.playback.policy.runVisibleVideoUiWork
import com.android.purebilibili.core.player.policy.PlaybackQualityMode
import com.android.purebilibili.feature.video.playback.policy.PlaybackHeartbeatSnapshot
import com.android.purebilibili.feature.video.playback.policy.OnlineCountMediaKey
import com.android.purebilibili.feature.video.playback.policy.OnlineCountRequest
import com.android.purebilibili.feature.video.playback.policy.observeOnlineCountRequests
import com.android.purebilibili.core.lifecycle.backgroundStateFlow
import com.android.purebilibili.feature.video.playback.policy.buildPlaybackPostLoadPlan
import com.android.purebilibili.feature.video.playback.policy.resolvePlaybackHeartbeatSessionStartTsSec
import com.android.purebilibili.feature.video.playback.policy.resolvePlaybackHeartbeatSnapshot
import com.android.purebilibili.feature.video.playback.policy.shouldHoldPlaybackResumeTransitionPosition
import com.android.purebilibili.feature.video.playback.policy.resolvePluginPollingIntervalMs
import com.android.purebilibili.feature.video.playback.policy.resolvePlaybackSamplingIntervalMs
import com.android.purebilibili.feature.video.playback.policy.runPlaybackTaskLoop
import com.android.purebilibili.feature.video.playback.policy.visibleOnlineCountRequest
import com.android.purebilibili.feature.video.playback.policy.shouldSendInitialPlaybackHeartbeat
import com.android.purebilibili.feature.video.playback.policy.shouldSendPlaybackHeartbeat
import com.android.purebilibili.feature.video.playback.policy.shouldFlushPlaybackHeartbeatSnapshot
import com.android.purebilibili.feature.video.playback.policy.shouldDispatchPluginPositionUpdate
import com.android.purebilibili.feature.video.playback.resolver.AudioNextPlaybackStrategy
import com.android.purebilibili.feature.video.playback.resolver.PlaybackNavigationTarget
import com.android.purebilibili.feature.video.playback.resolver.PlayInOrderNextSource
import com.android.purebilibili.feature.video.playback.resolver.resolveAudioNextPlaybackStrategy
import com.android.purebilibili.feature.video.playback.resolver.resolvePlaybackNavigationTargets
import com.android.purebilibili.feature.video.playback.resolver.resolvePlayInOrderNextSource
import com.android.purebilibili.feature.video.playback.resolver.resolvePlayInOrderPreviousSource
import com.android.purebilibili.feature.video.playback.resolver.shouldExternalPlaylistBlockSeason
import com.android.purebilibili.feature.video.playback.next.NextWatchSuggestion
import com.android.purebilibili.feature.video.playback.next.inPublishOrder
import com.android.purebilibili.feature.video.playback.next.isSeasonEpisode
import com.android.purebilibili.feature.video.playback.next.resolveCollectionNextWatch
import com.android.purebilibili.feature.video.playback.next.resolvePageWatchTarget
import com.android.purebilibili.feature.video.playback.next.resolveSeasonWatchTarget
import com.android.purebilibili.feature.video.playback.session.PlaybackPauseOwner
import com.android.purebilibili.feature.video.playback.session.PlaybackSessionStore
import com.android.purebilibili.feature.video.playback.session.PlayerHistorySessions
import com.android.purebilibili.feature.video.playback.session.PlaybackHistoryProgress
import com.android.purebilibili.feature.video.state.isPlaybackActiveForLifecycle
import com.android.purebilibili.feature.video.interaction.InteractiveChoicePanelUiState
import com.android.purebilibili.feature.video.interaction.InteractiveChoiceUiModel
import com.android.purebilibili.feature.video.interaction.normalizeInteractiveCountdownMs
import com.android.purebilibili.feature.video.interaction.resolveInteractiveAutoChoice
import com.android.purebilibili.feature.video.interaction.resolveInteractiveChoiceCid
import com.android.purebilibili.feature.video.interaction.resolveInteractiveChoiceEdgeId
import com.android.purebilibili.feature.video.interaction.resolveInteractiveCountdownUpdateIntervalMs
import com.android.purebilibili.feature.video.interaction.resolveInteractiveQuestionPollingIntervalMs
import com.android.purebilibili.feature.video.interaction.resolveInteractiveQuestionTriggerMsOrNull
import com.android.purebilibili.feature.video.interaction.applyInteractiveNativeAction
import com.android.purebilibili.feature.video.interaction.evaluateInteractiveChoiceCondition
import com.android.purebilibili.feature.video.interaction.shouldTriggerInteractiveQuestion
import com.android.purebilibili.feature.video.policy.resolveFavoriteFolderMediaId
import com.android.purebilibili.feature.video.progress.PbpProgressData
import com.android.purebilibili.feature.video.subtitle.SubtitleCue
import com.android.purebilibili.feature.video.subtitle.SubtitleTrackMeta
import com.android.purebilibili.feature.video.subtitle.isSubtitleFeatureEnabledForUser
import com.android.purebilibili.feature.video.subtitle.isLikelyAiSubtitleTrack
import com.android.purebilibili.feature.video.subtitle.mapPlayerInfoSubtitleTracks
import com.android.purebilibili.feature.video.subtitle.normalizeBilibiliSubtitleUrl
import com.android.purebilibili.feature.video.subtitle.resolveDefaultSubtitleLanguages
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.R

// ========== ViewModel ==========
class VideoPlaybackViewModel(application: Application) : AndroidViewModel(application) {
    // UseCases
    private val playbackUseCase = VideoPlaybackUseCase()
    private val playbackLoader = PlaybackLoader.from(playbackUseCase)
    private val playbackSessionStore = PlaybackSessionStore()
    private val playbackCoordinator = PlaybackCoordinator(playbackSessionStore)
    internal val playbackReturnState =
        com.android.purebilibili.feature.video.playback.session.PlaybackReturnState()
    private val interactionUseCase = VideoInteractionUseCase()
    private val qualityManager = QualityManager()
    private val playbackCdnPreference = SettingsManager
        .getPlaybackCdnPreference(application.applicationContext)
        .map { PlaybackCdnPreference.fromStorageValue(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlaybackCdnPreference.DEFAULT)

    // HDR auto-upgrade state
    private val attemptedUpgradeKeys = mutableSetOf<String>()
    private val explicitQualitySelectionKeys = mutableSetOf<String>()
    private var explicitQualitySelectionGeneration: Long = 0L
    private var hdrAutoUpgradeJob: Job? = null

    //  插件系统（替代旧的SponsorBlockUseCase）
    private var pluginCheckJob: Job? = null
    private val pluginCheckChanges = Channel<Unit>(Channel.CONFLATED)
    private var playbackSamplingJob: Job? = null
    private val playbackSamplingChanges = Channel<Unit>(Channel.CONFLATED)
    private var qualityTelemetryTimeoutJob: Job? = null
    private var playbackCdnFallbackJob: Job? = null
    private var playbackSourceRecoveryJob: Job? = null
    private var playbackCdnPrefetchJob: Job? = null
    private var playbackCdnFallbackState: PlaybackCdnFallbackState = PlaybackCdnFallbackState.Inactive
    private var refreshedPlaybackSource: Pair<String, Long>? = null
    private var recoveryMedia: Triple<String, Long, String>? = null
    private val failedRecoveryTrackUrls = mutableSetOf<String>()
    private val missingMediaFiles = mutableSetOf<String>()
    private var recoveryQualityAttempted = false
    private var mediaCacheRepairAttempted = false
    private val _playbackRecoveryUpdate = MutableStateFlow<PlaybackRecoveryUpdate?>(null)
    internal val playbackRecoveryUpdate = _playbackRecoveryUpdate.asStateFlow()
    private var playbackStallRecoveryJob: Job? = null
    private var playbackStallRecoveryFirstFrameRendered = false
    private var playbackStallRecoveryMediaKey = ""
    private val attemptedPlaybackStallRecoveryCdnIndexes = mutableSetOf<Int>()
    
    // State
    private val _uiState = MutableStateFlow<VideoPlaybackUiState>(VideoPlaybackUiState.Loading.Initial)
    // A stale playback snapshot must not overwrite metadata already loaded for this video.
    // Keep labels per bvid/cid, independently of the shared plugin's mutable playback data.
    private val sponsorVideoLabels = MutableStateFlow<Map<Pair<String, Long>, String>>(emptyMap())

    private fun updateSponsorVideoLabel(
        bvid: String,
        cid: Long,
        segments: List<com.android.purebilibili.data.model.response.SponsorSegment>,
        allowClear: Boolean = false,
    ) {
        val label = segments.resolveSponsorVideoLabel()
        val videoKey = bvid to cid
        // Preserve known metadata during reloads; disabling or explicit local removal clears it.
        sponsorVideoLabels.update { labels ->
            if ((!allowClear && label.isEmpty()) || labels[videoKey] == label) {
                labels
            } else if (label.isEmpty()) {
                labels - videoKey
            } else {
                (labels - videoKey + (videoKey to label)).entries.toList().takeLast(16)
                    .associate { it.key to it.value }
            }
        }
        val retainedLabel = sponsorVideoLabels.value[videoKey].orEmpty()
        // 原子 RMW：label 写入慢（插件网络返回后），与其它 uiState 更新交错时
        // 先读后写的 copy 会互相覆盖，表现为徽标概率性丢失。
        _uiState.update { current ->
            if (current is VideoPlaybackUiState.Success &&
                current.info.bvid == bvid && current.info.cid == cid &&
                current.sponsorVideoLabel != retainedLabel
            ) {
                current.copy(sponsorVideoLabel = retainedLabel)
            } else {
                current
            }
        }
    }
    private val relatedUiProjection = com.android.purebilibili.core.filter.ContentListProjection<RelatedVideo>()
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<VideoPlaybackUiState> = combine(
        _uiState, sponsorVideoLabels, com.android.purebilibili.core.store.ContentFilterRules.current
    ) { state, labels, rules -> Triple(state, labels, rules) }.mapLatest { (state, labels, rules) ->
        withContext(Dispatchers.Default) {
            if (state is VideoPlaybackUiState.Success) {
                val label = labels[state.info.bvid to state.info.cid].orEmpty()
                val related = if (rules == null) emptyList() else relatedUiProjection.filter(state.related, rules) {
                    rules.keepsVideo(
                        it.bvid, it.aid, it.title, it.owner.mid, it.owner.name,
                        com.android.purebilibili.core.store.ContentVideoSurface.RELATED,
                    )
                }
                if (state.sponsorVideoLabel == label && related === state.related) state
                else state.copy(sponsorVideoLabel = label, related = related)
            } else state
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, _uiState.value)

    private val _subjectSnapshot = MutableStateFlow<VideoSubjectSnapshot?>(null)
    val subjectSnapshot = _subjectSnapshot.asStateFlow()
    private val _detailState = MutableStateFlow(VideoDetailUiState())
    private val relatedDetailProjection = com.android.purebilibili.core.filter.ContentListProjection<RelatedVideo>()
    val detailState = _detailState.contentFiltered(viewModelScope) { state, rules ->
        state.copy(related = relatedDetailProjection.filter(state.related, rules) {
            rules.keepsVideo(
                it.bvid, it.aid, it.title, it.owner.mid, it.owner.name,
                com.android.purebilibili.core.store.ContentVideoSurface.RELATED,
            )
        }.toImmutableList())
    }
    private val playbackPreparationAllowed = MutableStateFlow(true)
    private val playbackStartAllowed = MutableStateFlow(true)
    private val relatedPublicationAllowed = MutableStateFlow(true)
    private val videoUiWorkConsumers = MutableStateFlow<Map<Any, VideoUiWorkConsumer>>(emptyMap())

    internal fun setVideoUiWorkConsumer(owner: Any, consumer: VideoUiWorkConsumer?) {
        videoUiWorkConsumers.update { if (consumer == null) it - owner else it + (owner to consumer) }
        if (consumer != null && consumer.kind != VideoUiWorkKind.DETAIL) requestDemandedVideoUiWork()
    }

    private fun requestDemandedVideoUiWork() {
        val success = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val media = VideoUiWorkMedia(success.info.bvid, success.info.cid)
        val kinds = videoUiWorkConsumers.value.values.filter { it.media == media }.map { it.kind }
        if (VideoUiWorkKind.AI_SUMMARY in kinds && success.aiSummary == null &&
            success.aiSummaryPrompt == null && aiSummaryJob?.isActive != true
        ) loadAiSummary(media.bvid, media.cid, success.info.owner.mid)
        if (VideoUiWorkKind.SEEK_PREVIEW in kinds && success.videoshotData == null) {
            loadVideoshot(media.bvid, media.cid)
        }
    }

    private suspend fun <T> visibleVideoUiWork(
        requestToken: Long,
        media: VideoUiWorkMedia,
        kind: VideoUiWorkKind? = null,
        work: suspend () -> T,
    ): T = runVisibleVideoUiWork(
        permissions = combine(videoUiWorkConsumers, backgroundStateFlow(), playbackSessionStore.state) { consumers, background, session ->
            resolveVideoUiWorkPermission(
                media, requestToken,
                VideoUiWorkMedia(session.currentBvid, session.currentCid), session.currentLoadRequestToken,
                consumers.values, background, kind,
            )
        }.distinctUntilChanged(),
        work = work,
    )
    private var relatedLoadJob: Job? = null
    private var relatedPreloadJob: Job? = null
    private var relatedPlaybackPreparedToken = -1L
    private var pendingPlaybackResumeNotice: PlaybackResumeNotice? = null
    private var initialPartResumeNoticeCid: Long = 0L
    private var dismissedPartResumeNoticeToken: Long = -1L
    private val videoLoadTimeline = VideoLoadTimeline(android.os.SystemClock::elapsedRealtime)

    private fun logVideoLoadStage(stage: VideoLoadStage, requestToken: Long) {
        val elapsedMs = videoLoadTimeline.mark(stage, requestToken) ?: return
        videoLoadTimeline.clickFor(requestToken)?.let {
            com.android.purebilibili.core.performance.PerformanceCapture.recordDataEvent("video_detail", stage.name, it)
        }
        Logger.d("VideoLoadTiming", "bvid=$currentBvid token=$requestToken stage=$stage elapsedMs=$elapsedMs")
    }

    fun setPlaybackPreparationAllowed(allowed: Boolean) {
        playbackPreparationAllowed.value = allowed
        if (!allowed) playbackSourceRecoveryJob?.cancel()
    }

    fun setPlaybackStartAllowed(allowed: Boolean) {
        playbackStartAllowed.value = allowed
    }

    internal fun capturePlaybackIntentBeforeRelatedNavigation(bvid: String, cid: Long) {
        val player = exoPlayer ?: return
        if (player.mediaItemCount == 0) return
        playbackReturnState.suspend(
            bvid = bvid,
            cid = cid,
            playing = isPlaybackActiveForLifecycle(
                isPlaying = player.isPlaying,
                playWhenReady = player.playWhenReady,
                playbackState = player.playbackState,
            ),
            owner = PlaybackPauseOwner.NAVIGATION,
        )
    }

    fun setRelatedPublicationAllowed(allowed: Boolean) {
        relatedPublicationAllowed.value = allowed
    }

    fun cancelPendingVideoLoad() {
        pendingPlaybackResumeNotice = null
        activeLoadJob?.cancel()
        activeLoadJob = null
        relatedLoadJob?.cancel()
        relatedLoadJob = null
        cancelRelatedPreload()
        cancelNextContinuationPrewarm()
    }

    fun cancelRelatedPreload() {
        relatedPreloadJob?.cancel()
        relatedPreloadJob = null
    }

    private fun publishVideoDetailInfo(info: ViewInfo, requestBvid: String, requestToken: Long, primaryLoad: Job?) {
        if (currentLoadRequestToken != requestToken) return
        logVideoLoadStage(VideoLoadStage.DETAILS_READY, requestToken)
        _detailState.update { state ->
            if (state.requestToken == requestToken) {
                state.copy(
                    info = info,
                    isLoggedIn = VideoRepository.isPlaybackLoggedIn(),
                    isVip = VideoRepository.isPlaybackVip()
                )
            } else state
        }
        publishSubjectSnapshot(
            VideoPlaybackUiState.Success(
                info = info,
                playUrl = "",
                videoDurationMs = resolveVideoLoadDurationMs(0L, info)
            )
        )
        if (!requestBvid.startsWith("BV", ignoreCase = true) && relatedLoadJob == null) {
            loadRelatedVideosForRequest(info.bvid, requestToken, primaryLoad)
        }
    }
    private var subjectGeneration: Long = 0L
    
    private val _toastEvent = Channel<PlayerToastMessage>(Channel.BUFFERED)
    val toastEvent = _toastEvent.receiveAsFlow()
    private val _qualitySwitchFailureDialog = MutableStateFlow<QualitySwitchFailureDialogState?>(null)
    internal val qualitySwitchFailureDialog = _qualitySwitchFailureDialog.asStateFlow()

    val resumePlaybackSuggestion = playbackSessionStore.state
        .map { session -> session.resumeSuggestion }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    

    fun dismissQualitySwitchFailureDialog() {
        _qualitySwitchFailureDialog.value = null
    }

    fun applyPlaybackSpeedFromUi(speed: Float): Boolean {
        val player = exoPlayer ?: return false
        val normalizedSpeed = speed.coerceAtLeast(0.1f)
        player.playbackParameters = PlaybackParameters(normalizedSpeed, 1.0f)

        // 倍速只更新渲染参数；重建音视频源会清掉缓冲和首帧，使封面重新盖住视频。
        // 音质兼容选择留在加载/显式切换音质时，实际解码失败仍走已有音频回退。
        return true
    }

    private fun observePlaybackAudioRoutes(context: android.content.Context) {
        val media = _uiState.map { state ->
            (state as? VideoPlaybackUiState.Success)
                ?.takeIf { it.audioUrl != null && !it.isQualitySwitching && it.currentAudioLang.isNullOrBlank() }
                ?.let { it.info.bvid to it.info.cid }
        }.distinctUntilChanged()
        viewModelScope.launch {
            combine(
                AudioOutputRouteMonitor.observeRouteForSession(playbackAudioSessionId),
                PiliPlayerMenuStore.bluetoothHeadphoneHiResPolicyEnabled(context),
                media,
            ) { route, enabled, identity -> Triple(route, enabled, identity) }
                .collectLatest { (route, enabled, identity) ->
                    if (route == AudioOutputDeviceInfo.UNKNOWN || identity == null) return@collectLatest
                    // App and platform callbacks can report several intermediate routes during a handover.
                    delay(150)
                    manualAudioQualitySwitchJob?.join()
                    val player = exoPlayer ?: return@collectLatest
                    if (AudioOutputRouteMonitor.currentForSession(player.audioSessionId) != route) return@collectLatest
                    val current = _uiState.value as? VideoPlaybackUiState.Success ?: return@collectLatest
                    if (current.info.bvid != identity.first || current.info.cid != identity.second ||
                        current.isQualitySwitching || !current.currentAudioLang.isNullOrBlank() ||
                        !PlayerHistorySessions.forPlayer(player).isBoundTo(identity.first, identity.second) ||
                        !player.playWhenReady || player.playbackState == Player.STATE_ENDED ||
                        premiumAudioFallbackInProgress
                    ) return@collectLatest
                    applyAudioQualityForRoute(player, current, route, enabled)
                    val updated = _uiState.value as? VideoPlaybackUiState.Success
                    if (updated != null && updated !== current && updated.info.bvid == identity.first &&
                        updated.info.cid == identity.second
                    ) {
                        MiniPlayerManager.getInstance(context).syncCurrentVideoInfo(updated, expectedPlayer = player)
                    }
                }
        }
    }

    private fun applyAudioQualityForRoute(
        player: ExoPlayer,
        current: VideoPlaybackUiState.Success,
        route: AudioOutputDeviceInfo,
        enabled: Boolean,
    ) {
        val preferredAudioQuality = current.preferredAudioQuality ?: return
        // An explicit choice takes effect immediately and holds for the current output.
        val manualDeviceId = current.manualAudioQualityOutputDeviceId
        if (manualDeviceId == route.deviceId) return
        if (manualDeviceId != null) {
            _uiState.update { state ->
                val latest = state as? VideoPlaybackUiState.Success ?: return@update state
                if (latest.info.bvid != current.info.bvid || latest.info.cid != current.info.cid) return@update state
                latest.copy(manualAudioQualityOutputDeviceId = route.deviceId.takeIf { manualDeviceId == 0 })
            }
            if (manualDeviceId == 0) return
        }
        val requested = resolveRouteAwareAudioQualityPreference(preferredAudioQuality, route, enabled)
        if (requested == current.requestedAudioQuality) return
        val dash = current.cachedDash ?: Dash(video = current.cachedDashVideos, audio = current.cachedDashAudios)
        val dolbyOption = current.availableAudioQualities.firstOrNull { it.kind == AudioStreamKind.DOLBY }
        val selection = resolveAudioStreamSelection(
            dash = dash,
            requestedAudioQuality = requested,
            playbackSpeed = player.playbackParameters.speed,
            isDolbyAudioSupported = dolbyOption != null,
            isDolbyAudioSoftwareDecoded = dolbyOption?.isSoftwareDecoded == true,
        )
        val audioTrack = selection.selected?.track ?: return
        fun updateSelection(state: VideoPlaybackUiState.Success): VideoPlaybackUiState.Success =
            state.copy(
                requestedAudioQuality = selection.requestedPreferenceId,
                selectedAudioQuality = selection.selectedPreferenceId,
                availableAudioQualities = selection.availableOptions,
                audioFallbackReason = selection.fallbackReason,
            )
        if (selection.selectedPreferenceId == current.selectedAudioQuality) {
            _uiState.update { state ->
                val latest = state as? VideoPlaybackUiState.Success ?: return@update state
                if (latest.info.bvid != current.info.bvid || latest.info.cid != current.info.cid) return@update state
                updateSelection(latest)
            }
            return
        }

        val audioTracks = if (selection.effectivePreferenceId == AUDIO_QUALITY_AUTO) {
            standardAdaptiveDashAudioTracks(dash)
        } else {
            listOf(audioTrack)
        }
        val audioUrl = audioTrack.getValidUrl()
        val source = current.adaptiveDashSource?.let {
            it.copy(
                manifest = buildLocalDashManifest(
                    durationMs = current.videoDurationMs,
                    minBufferTimeMs = current.cachedDash?.minBufferTime?.times(1000f)?.toLong() ?: 1500L,
                    videoTracks = it.videoTracks,
                    audioTracks = audioTracks,
                ),
                audioTracks = audioTracks,
            )
        }
        val cdnSelection = resolvePlaybackCdnCandidateSelection(
            videoUrl = current.playUrl,
            audioUrl = audioUrl,
            quality = current.currentQuality,
            cachedDashVideos = current.cachedDashVideos,
            cachedDashAudios = current.cachedDashAudios,
            adaptiveDashSource = source,
        )
        playResolvedPlayback(
            videoUrl = cdnSelection.playUrl,
            audioUrl = cdnSelection.audioUrl,
            adaptiveDashSource = cdnSelection.adaptiveDashSource,
            startPositionMs = player.currentPosition.coerceAtLeast(0L),
            playWhenReady = player.playWhenReady,
            cdnFallbackState = cdnSelection.fallbackState,
            cdnCacheKeysByUrl = cdnSelection.cdnCacheKeysByUrl,
            mediaCid = current.info.cid,
        )
        _uiState.update { state ->
            val latest = state as? VideoPlaybackUiState.Success ?: return@update state
            if (latest.info.bvid != current.info.bvid || latest.info.cid != current.info.cid) return@update state
            updateSelection(latest).copy(
                playUrl = cdnSelection.playUrl,
                audioUrl = cdnSelection.audioUrl,
                adaptiveDashSource = cdnSelection.adaptiveDashSource,
                allVideoUrls = cdnSelection.allVideoUrls,
                allAudioUrls = cdnSelection.allAudioUrls,
                cdnCandidateSources = cdnSelection.candidateSources,
                cdnLineDiagnostics = cdnSelection.lineDiagnostics,
                currentCdnIndex = 0,
            )
        }
    }

    private suspend fun refreshPlaybackAudio(
        current: VideoPlaybackUiState.Success,
        audioPreference: Int,
        currentPos: Long,
        playWhenReady: Boolean
    ): Boolean {
        val player = exoPlayer ?: return false
        val recoveryGeneration = playbackRecoveryGeneration
        val initialPlayWhenReady = player.playWhenReady
        val sessionBlockedCodecs = playbackSessionStore.state.value.blockedVideoCodecs
        val videoCodecPreference = resolveEffectiveVideoCodecPreference(
            requestCodecOverride = null,
            settingsCodecPreference = _videoCodecPreference.value,
            sessionBlockedCodecs = sessionBlockedCodecs
        )
        val videoSecondCodecPreference = _videoSecondCodecPreference.value
        val isHevcSupported = com.android.purebilibili.core.util.MediaUtils.isHevcSupportedForPlayback(appContext)
        val isAv1Supported = resolveEffectiveAv1Support(
            deviceSupportsAv1 = com.android.purebilibili.core.util.MediaUtils.isAv1SupportedForPlayback(appContext),
            sessionBlockedCodecs = sessionBlockedCodecs
        )
        val currentPlaybackSpeed = player.playbackParameters.speed
        val result = playbackUseCase.changeQualityFromCache(
            qualityId = current.currentQuality,
            cachedVideos = current.cachedDashVideos,
            cachedAudios = current.cachedDashAudios,
            cachedDash = current.cachedDash,
            currentPos = currentPos,
            durationMs = current.videoDurationMs,
            playbackQualityMode = current.playbackQualityMode,
            audioQualityPreference = audioPreference,
            playbackSpeed = currentPlaybackSpeed,
            videoCodecPreference = videoCodecPreference,
            videoSecondCodecPreference = videoSecondCodecPreference,
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            applyToPlayer = false,
        ) ?: playbackUseCase.changeQualityFromApi(
            bvid = current.info.bvid,
            cid = current.info.cid,
            qualityId = current.currentQuality,
            currentPos = currentPos,
            playbackQualityMode = current.playbackQualityMode,
            audioQualityPreference = audioPreference,
            playbackSpeed = currentPlaybackSpeed,
            videoCodecPreference = videoCodecPreference,
            videoSecondCodecPreference = videoSecondCodecPreference,
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            applyToPlayer = false,
        ) ?: return false
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        if (exoPlayer !== player || recoveryGeneration != playbackRecoveryGeneration ||
            !isCurrentPlaybackSnapshot(current)
        ) return false

        val nextCachedDashVideos = result.cachedDashVideos.ifEmpty { current.cachedDashVideos }
        val nextCachedDashAudios = result.cachedDashAudios.ifEmpty { current.cachedDashAudios }
        val nextCachedDash = result.cachedDash ?: current.cachedDash
        val cdnSelection = resolvePlaybackCdnCandidateSelection(
            videoUrl = result.videoUrl,
            audioUrl = result.audioUrl,
            quality = result.actualQuality,
            cachedDashVideos = nextCachedDashVideos,
            cachedDashAudios = nextCachedDashAudios,
            adaptiveDashSource = result.adaptiveDashSource
        )
        playResolvedPlayback(
            videoUrl = cdnSelection.playUrl,
            audioUrl = cdnSelection.audioUrl,
            adaptiveDashSource = cdnSelection.adaptiveDashSource,
            startPositionMs = player.currentPosition.coerceAtLeast(0L),
            playWhenReady = if (player.playWhenReady == initialPlayWhenReady) playWhenReady else player.playWhenReady,
            cdnFallbackState = cdnSelection.fallbackState,
            cdnCacheKeysByUrl = cdnSelection.cdnCacheKeysByUrl,
            mediaCid = current.info.cid,
        )
        _uiState.update { state ->
            val latest = state as? VideoPlaybackUiState.Success ?: return@update state
            if (latest.info.bvid != current.info.bvid || latest.info.cid != current.info.cid) return@update latest
            latest.copy(
                playUrl = cdnSelection.playUrl,
                audioUrl = cdnSelection.audioUrl,
                currentQuality = result.actualQuality,
                adaptiveDashSource = cdnSelection.adaptiveDashSource,
                cachedDashVideos = nextCachedDashVideos,
                cachedDashAudios = nextCachedDashAudios,
                cachedDash = nextCachedDash,
                requestedAudioQuality = result.requestedAudioQuality,
                selectedAudioQuality = result.selectedAudioQuality,
                availableAudioQualities = result.availableAudioQualities
                    .ifEmpty { latest.availableAudioQualities },
                audioFallbackReason = result.audioFallbackReason,
                allVideoUrls = cdnSelection.allVideoUrls,
                allAudioUrls = cdnSelection.allAudioUrls,
                cdnCandidateSources = cdnSelection.candidateSources,
                cdnLineDiagnostics = cdnSelection.lineDiagnostics,
                currentCdnIndex = 0,
                qualityIds = result.qualityIds.ifEmpty { latest.qualityIds },
                qualityLabels = result.qualityLabels.ifEmpty { latest.qualityLabels },
                vipQualityIds = if (result.qualityIds.isEmpty()) latest.vipQualityIds else result.vipQualityIds,
                switchableQualityIds = result.switchableQualityIds.ifEmpty { latest.switchableQualityIds }
            )
        }
        return true
    }
    
    //  SponsorBlock (via Plugin)
    private val _showSkipButton = MutableStateFlow(false)
    val showSkipButton = _showSkipButton.asStateFlow()
    private val _currentSkipReason = MutableStateFlow<String?>( null)
    val currentSkipReason = _currentSkipReason.asStateFlow()
    private val _currentSponsorSegment = MutableStateFlow<SponsorSegment?>(null)
    val currentSponsorSegment = _currentSponsorSegment.asStateFlow()
    private val _sponsorSkipUiState = MutableStateFlow(SponsorSkipUiState())
    private val _sponsorUndoSkipUiState = MutableStateFlow<SponsorUndoSkipUiState?>(null)
    val sponsorUndoSkipUiState = _sponsorUndoSkipUiState.asStateFlow()
    private val _sponsorMuteBannerUiState = MutableStateFlow<SponsorMuteBannerUiState?>(null)
    val sponsorMuteBannerUiState = _sponsorMuteBannerUiState.asStateFlow()
    private var sponsorUndoSkipDismissJob: Job? = null
    private val _sponsorProgressMarkers =
        MutableStateFlow<List<com.android.purebilibili.data.model.response.SponsorProgressMarker>>(emptyList())
    val sponsorProgressMarkers = _sponsorProgressMarkers.asStateFlow()
    private val _sponsorSegmentInfo = MutableStateFlow<List<SponsorProgressMarker>>(emptyList())
    val sponsorSegmentInfo = _sponsorSegmentInfo.asStateFlow()
    private var sponsorBlockRetryJob: Job? = null
    private var sponsorCidReplacementJob: Job? = null
    private var sponsorCidReplacementEntry: PlayerPluginSessionEntry? = null
    private var localSponsorRefreshJob: Job? = null
    private var sponsorRefreshForcesRemote = false
    private var sponsorBlockLoadFailures = 0
    private var playerPluginVideoKey: PluginVideoKey? = null
    private val playerPluginSessionHost = PlayerPluginSessionHost(
        scope = viewModelScope,
        onLoaded = ::onPlayerPluginSessionLoaded,
        onLoadFailed = ::onPlayerPluginSessionLoadFailed,
        onEnded = ::onPlayerPluginSessionEnded,
    )

    private val _sponsorContributionUiState = MutableStateFlow(SponsorContributionUiState())
    val sponsorContributionUiState = _sponsorContributionUiState.asStateFlow()
    private var sponsorContributionRequest: SponsorContributionRequest? = null
    private val sponsorContributionDraftMemory = SponsorContributionDraftMemory().apply {
        bindAccount(TokenManager.accountIdentity.value)
    }
    private val sponsorContributionExplicitStarts = mutableSetOf<Int>()
    private val sponsorContributionExplicitEnds = mutableSetOf<Int>()
    private var sponsorPreviewJob: Job? = null
    private var sponsorMuteRestoreAtMs: Long? = null
    private var sponsorMutedOriginalVolume: Float? = null
    
    //  Download state
    private val _downloadProgress = MutableStateFlow(-1f)
    /** 当前下载进度监听任务；新下载会替换旧监听，避免每次下载都残留一个收集器 */
    private var downloadProgressJob: kotlinx.coroutines.Job? = null

    private fun watchDownloadProgress(taskId: String) {
        downloadProgressJob?.cancel()
        downloadProgressJob = viewModelScope.launch {
            com.android.purebilibili.feature.download.DownloadManager.tasks.collect { tasks ->
                val downloadTask = tasks[taskId]
                _downloadProgress.value = downloadTask?.progress ?: -1f
            }
        }
    }
    val downloadProgress = _downloadProgress.asStateFlow()
    
    //  [新增] 视频章节/看点数据
    private data class CompanionSource(
        val bvid: String,
        val cid: Long,
        val account: AccountSessionIdentity,
        val tracks: List<SubtitleItem>,
        val chapters: List<ViewPoint>,
    )
    private var companionSource: CompanionSource? = null
    private val _viewPoints = MutableStateFlow<List<ViewPoint>>(emptyList())
    val viewPoints = _viewPoints.asStateFlow()
    private data class BpxSubtitleKey(
        val bvid: String,
        val cid: Long,
        val accountGeneration: Long = TokenManager.accountIdentity.value.generation,
        val safetyGeneration: Long = com.android.purebilibili.core.plugin.web.PluginSafety.generation,
        val revision: Long = com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime.trackRevision,
    )
    private val bpxExternalSubtitleCuesByVideo = java.util.concurrent.ConcurrentHashMap<BpxSubtitleKey, List<SubtitleCue>>()
    private val bpxPlayerControlHost = com.android.purebilibili.feature.plugin.bpx.BpxPlayerControlHost()
    private var bpxPlayerPositionJob: Job? = null
    private val _pbpProgressData = MutableStateFlow<PbpProgressData?>(null)
    val pbpProgressData = _pbpProgressData.asStateFlow()
    /** 本地弹幕密度兜底的进行中任务与已构建 cid 记录。 */
    private var densityFallbackJob: Job? = null
    private var densityFallbackLoadedCid: Long = 0L

    private val _interactiveChoicePanel = MutableStateFlow(InteractiveChoicePanelUiState())
    val interactiveChoicePanel = _interactiveChoicePanel.asStateFlow()

    private var interactiveGraphVersion: Long = 0L
    private var interactiveCurrentEdgeId: Long = 0L
    private var interactiveQuestionMonitorJob: Job? = null
    private var interactiveCountdownJob: Job? = null
    private var isApplyingInteractiveChoice = false
    private var interactivePausedByQuestion = false
    private val interactiveHiddenVariables = mutableMapOf<String, Double>()
    private val interactiveEdgeStartPositionMs = mutableMapOf<Long, Long>()
    
    private val _completionKeepsakePrompt = MutableStateFlow<com.android.purebilibili.feature.personal.CompletionKeepsakePrompt?>(null)
    val completionKeepsakePrompt = _completionKeepsakePrompt.asStateFlow()

    fun dismissCompletionKeepsake() {
        val prompt = _completionKeepsakePrompt.value ?: return
        _completionKeepsakePrompt.value = null
        val context = appContext ?: return
        viewModelScope.launch {
            com.android.purebilibili.feature.personal.CompletionKeepsakeStore.markDismissed(context, prompt.id)
        }
    }

    fun saveCompletionKeepsake(reflection: String) {
        val prompt = _completionKeepsakePrompt.value ?: return
        _completionKeepsakePrompt.value = null
        val context = appContext ?: return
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
                    bvid = prompt.bvid,
                    seasonId = prompt.seasonId,
                ),
            )
            toast(w10bStr(R.string.w10b_added_keepsake, "已收进完结纪念"))
        }
    }
    
    // [New] Danmaku Input Dialog State (Kept)

    // [New] Danmaku Input Dialog State
    private val _showDanmakuInputDialog = MutableStateFlow(false)
    val showDanmakuInputDialog = _showDanmakuInputDialog.asStateFlow()

    fun showDanmakuInputDialog() {
        _showDanmakuInputDialog.value = true
    }

    fun dismissDanmakuInputDialog() {
        _showDanmakuInputDialog.value = false
    }

    fun dismissInteractiveChoicePanel() {
        interactiveQuestionMonitorJob?.cancel()
        interactiveCountdownJob?.cancel()
        _interactiveChoicePanel.update { it.copy(visible = false, remainingMs = null) }
        if (interactivePausedByQuestion) {
            exoPlayer?.play()
            interactivePausedByQuestion = false
        }
    }

    fun selectInteractiveChoice(edgeId: Long, cid: Long) {
        if (cid <= 0L || isApplyingInteractiveChoice) return
        val selectedChoice = _interactiveChoicePanel.value.choices
            .firstOrNull { it.edgeId == edgeId && it.cid == cid }
        val resolvedEdgeId = selectedChoice?.edgeId ?: edgeId
        if (resolvedEdgeId <= 0L) return
        isApplyingInteractiveChoice = true
        interactiveQuestionMonitorJob?.cancel()
        interactiveCountdownJob?.cancel()
        _interactiveChoicePanel.update { it.copy(visible = false, remainingMs = null) }
        viewModelScope.launch {
            try {
                selectedChoice?.nativeAction
                    ?.takeIf { it.isNotBlank() }
                    ?.let { action ->
                        applyInteractiveNativeAction(
                            nativeAction = action,
                            variables = interactiveHiddenVariables
                        )
                    }
                interactiveCurrentEdgeId = resolvedEdgeId
                val switched = switchToInteractiveCid(
                    targetCid = cid,
                    targetEdgeId = resolvedEdgeId
                )
                if (switched) {
                    exoPlayer?.let { player ->
                        if (interactivePausedByQuestion || player.playbackState == Player.STATE_ENDED || !player.playWhenReady) {
                            player.playWhenReady = true
                            player.play()
                        }
                    }
                } else {
                    toast(w10bStr(R.string.w10b_branch_switch_failed, "互动分支切换失败"))
                }
            } finally {
                interactivePausedByQuestion = false
                isApplyingInteractiveChoice = false
            }
        }
    }
    
    // Internal state
    private val playbackSessionState: com.android.purebilibili.feature.video.playback.session.PlaybackSessionState
        get() = playbackSessionStore.state.value

    private var currentBvid: String
        get() = playbackSessionState.currentBvid
        set(value) {
            playbackSessionStore.updateCurrentMedia(
                bvid = value,
                cid = playbackSessionState.currentCid
            )
        }

    private var currentCid: Long
        get() = playbackSessionState.currentCid
        set(value) {
            playbackSessionStore.updateCurrentMedia(
                bvid = playbackSessionState.currentBvid,
                cid = value
            )
        }

    private var exoPlayer: ExoPlayer? = null
    // Invalidates delayed error recovery as soon as a replacement is requested,
    // including switches whose network request has not completed yet.
    internal var playbackRecoveryGeneration: Long = 0L
        private set
    private data class PendingQualityTelemetry(
        val bvid: String,
        val cid: Long,
        val requestToken: Long,
        val collectionGeneration: Long,
        val attempt: com.android.purebilibili.core.util.QualitySwitchTelemetryAttempt
    )
    private var pendingQualityTelemetry: PendingQualityTelemetry? = null
    private val playbackAnalyticsTracker = com.android.purebilibili.core.util.PlaybackAnalyticsTracker()
    private var nextContinuationPrewarmJob: Job? = null
    private var lastPrewarmedContinuationKey: com.android.purebilibili.feature.video.playback.policy.NextContinuationPrewarmKey? = null

    private fun cancelNextContinuationPrewarm() {
        nextContinuationPrewarmJob?.cancel()
        nextContinuationPrewarmJob = null
    }

    private fun scheduleNextContinuationPrewarm() {
        cancelNextContinuationPrewarm()
        val context = appContext ?: return
        val player = exoPlayer ?: return
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        if (!player.isPlaying || _isInAudioMode.value || isPortraitPlaybackSessionActive) return
        val suggestion = resolveNextWatchSuggestion() ?: return
        if (!com.android.purebilibili.feature.video.playback.policy.isExplicitContinuationSuggestion(suggestion)) return
        val durationMs = player.duration.takeIf { it > 0L } ?: current.videoDurationMs
        val delayMs = com.android.purebilibili.feature.video.playback.policy.resolveNextContinuationPrewarmDelayMs(
            durationMs = durationMs,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            playbackSpeed = player.playbackParameters.speed,
        ) ?: return
        val accountScope = com.android.purebilibili.data.repository.videoPlaybackAccountScope()
        val targetQuality = current.requestedQuality?.takeIf { it > 0 } ?: current.currentQuality
        val key = com.android.purebilibili.feature.video.playback.policy.NextContinuationPrewarmKey(
            accountScope = accountScope,
            sourceBvid = suggestion.sourceBvid,
            sourceCid = suggestion.sourceCid,
            targetBvid = suggestion.bvid,
            targetCid = suggestion.cid,
            targetQuality = targetQuality,
        )
        if (lastPrewarmedContinuationKey == key) return
        val audioPref = current.requestedAudioQuality
        val speed = player.playbackParameters.speed
        val codec = _videoCodecPreference.value
        val secondCodec = _videoSecondCodecPreference.value
        nextContinuationPrewarmJob = viewModelScope.launch {
            if (delayMs > 0L) kotlinx.coroutines.delay(delayMs)
            val latestPlayer = exoPlayer ?: return@launch
            if (!latestPlayer.isPlaying || resolveNextWatchSuggestion() != suggestion) return@launch
            val prewarmed = com.android.purebilibili.feature.video.playback.policy.prewarmNextContinuationPlayback(
                context = context,
                suggestion = suggestion,
                targetQuality = targetQuality,
                audioQualityPreference = audioPref,
                playbackSpeed = speed,
                videoCodecPreference = codec,
                videoSecondCodecPreference = secondCodec,
                expectedAccountScope = accountScope,
                playbackUseCase = playbackUseCase,
            )
            if (prewarmed) {
                lastPrewarmedContinuationKey = key
            }
        }
    }

    private var heartbeatJob: Job? = null
    private var heartbeatSessionStartTsSec: Long = 0L
    /** 最近一次成功上报的观看进度；-2 表示已经报过「看完」。 */
    private var lastReportedHistoryProgressMs: Long = -1L
    /** 本次播放会话内达到过的最大进度，官方心跳的 max_play_progress_time。 */
    private var heartbeatMaxProgressMs: Long = 0L
    private var heartbeatAccumulatedPlayMs: Long = 0L
    private var heartbeatActivePlayStartElapsedMs: Long? = null
    private var lastReportedHeartbeatSnapshot: PlaybackHeartbeatSnapshot? = null
    private var lastPluginDispatchPositionMs: Long? = null
    private var appContext: android.content.Context? = null  //  [新增] 保存 Context 用于网络检测
    private var registeredNavigateNextCallback: (() -> Boolean)? = null
    private var registeredNavigatePreviousCallback: (() -> Boolean)? = null
    private var registeredHasNextNavigationCallback: (() -> Boolean)? = null
    private var registeredHasPreviousNavigationCallback: (() -> Boolean)? = null
    private var hasUserStartedPlayback = false  // 🛡️ [修复] 用户是否主动开始播放（用于区分“加载已看完视频”和“自然播放结束”）
    private var isPortraitPlaybackSessionActive = false
    @Volatile
    private var isCommentInteractionActive = false
    private val followStatusCheckInFlight = mutableSetOf<Long>()
    private var cachedFollowingSession: Any? = null
    private var cachedFollowingRevision: Long = -1L
    private var followingMidsRequest: Pair<Any, Long>? = null
    private var cachedFollowingOwnerMid: Long = 0L
    private var cachedFollowingMids: Set<Long> = emptySet()
    private var cachedFollowingLoadedAtMs: Long = 0L
    private var hasFollowingCache: Boolean = false
    private var isFollowingMidsLoading: Boolean = false
    private val followingMidsCacheTtlMs: Long = 10 * 60 * 1000L
    private val creatorWatchProgress = TodayWatchProgress()

    private var subtitleLoadToken: Long
        get() = playbackSessionState.subtitleLoadToken
        set(value) {
            playbackSessionStore.setSubtitleLoadToken(value)
        }

    private var currentLoadRequestToken: Long
        get() = playbackSessionState.currentLoadRequestToken
        set(value) {
            playbackSessionStore.setCurrentLoadRequestToken(value)
        }

    private var activeLoadJob: Job? = null
    private var activeLoadAutoPlay: Boolean? = null
    private var pageSwitchJob: Job? = null
    private var pageSwitchGeneration: Long = 0L
    private var pendingPageSwitchCid: Long? = null
    private var onPageIdentityCommitted: ((PlaybackSwitch) -> Unit)? = null

    /**
     * 最近一次由播放器内部发起的原地换片身份（bvid to cid，如合集/队列自动连播）。
     * 详情页 presentation 守卫用它区分“VM 自己推进了身份”（预期错位：既不重载旧视频，
     * 也不同步 presentation，保持与直开场景一致的陈旧 identity）
     * 与“presentation 领先于 VM”（如从子详情页返回，应恢复旧视频）。
     * UI 发起的切换（合集面板选集等）在调用 loadVideo 前已同步 presentation，不打此标记。
     */
    private val _playerAdvance = MutableStateFlow<PlaybackSwitch?>(null)
    internal val playerAdvance = _playerAdvance.asStateFlow()

    internal fun peekInPageInitiatedPlaybackIdentityBvid(): String? = _playerAdvance.value?.bvid

    private fun markInPageInitiatedPlayback(
        bvid: String,
        cid: Long,
        cover: String = "",
        forward: Boolean = true,
    ) {
        _playerAdvance.value = PlaybackSwitch(bvid, cid, playbackStep(forward), cover)
    }

    internal fun clearPlayerAdvance() {
        _playerAdvance.value = null
    }

    private var playerInfoJob: Job? = null
    private val officialVibrationTrackPlayer =
        com.android.purebilibili.feature.video.haptics.OfficialVibrationTrackPlayer(
            context = application.applicationContext,
            scope = viewModelScope,
            positionProvider = { exoPlayer?.currentPosition },
            isPlayingProvider = { exoPlayer?.isPlaying == true },
        )
    private var aiSummaryJob: Job? = null
    private var videoshotJob: Job? = null
    private var videoshotRequest: VideoUiWorkMedia? = null
    private var videoNoteJob: Job? = null
    private var noteAccount = TokenManager.accountIdentity.value
    
    //  Public Player Accessor
    val currentPlayer: Player?
        get() = exoPlayer
        
    /**
     *  UI 仅音频模式状态
     * 
     * 注意：这与 SettingsManager.MiniPlayerMode.BACKGROUND 是两个不同的概念：
     * - isInAudioMode: UI 层的仅音频显示模式，用户主动切换，显示音频播放界面
     * - MiniPlayerMode.BACKGROUND: 设置层的后台音频模式，应用退到后台时的行为
     * 
     * isInAudioMode 控制 UI 显示，MiniPlayerMode.BACKGROUND 控制后台行为
     */
    private val _isInAudioMode = MutableStateFlow(false)
    val isInAudioMode = _isInAudioMode.asStateFlow()
    
    private var audioProgressJob: Job? = null

    fun setAudioMode(enabled: Boolean) {
        if (_isInAudioMode.value && !enabled) saveCurrentPosition()
        if (enabled && audioProgressJob?.isActive != true) {
            audioProgressJob = viewModelScope.launch {
                while (kotlinx.coroutines.currentCoroutineContext().isActive) {
                    delay(5_000L)
                    if (exoPlayer?.isPlaying == true) saveCurrentPosition()
                }
            }
        } else if (!enabled) {
            audioProgressJob?.cancel()
            audioProgressJob = null
        }
        _isInAudioMode.value = enabled
        if (enabled) {
            appContext?.let { ctx ->
                viewModelScope.launch {
                    val before = com.android.purebilibili.core.store.ListenVideoBlacklistStore.currentBlockedBvids()
                    com.android.purebilibili.core.store.ListenVideoBlacklistStore.ensureLoaded(ctx)
                    val after = com.android.purebilibili.core.store.ListenVideoBlacklistStore.currentBlockedBvids()
                    if (after != before && _isInAudioMode.value) {
                        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return@launch
                        updatePlaylist(current.info, current.related)
                    }
                }
            }
            val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
            updatePlaylist(current.info, current.related)
        }
    }

    fun setPortraitPlaybackSessionActive(active: Boolean) {
        isPortraitPlaybackSessionActive = active
    }

    fun setCommentInteractionActive(active: Boolean) {
        isCommentInteractionActive = active
    }

    private val sleepTimerManager = MiniPlayerManager.getInstance(application)
    private val sleepTimerPlayer = MutableStateFlow<ExoPlayer?>(null)
    private val playerSleepTimer = combine(sleepTimerManager.sleepTimer, sleepTimerPlayer) { local, player ->
        local?.resolveForPlayer(player)
    }
    val sleepTimerMinutes = playerSleepTimer
        .map { (it as? PlaybackSleepTimer.Countdown)?.minutes }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val sleepAfterCurrent = playerSleepTimer
        .map { it is PlaybackSleepTimer.AfterCurrent }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setSleepTimer(minutes: Int?) {
        val player = exoPlayer ?: return
        val timer = minutes?.let {
            PlaybackSleepTimer.Countdown(it, android.os.SystemClock.elapsedRealtime() + it * 60_000L)
        }
        sleepTimerManager.setSleepTimer(player, timer)
        toast(if (minutes == null) w10bStr(R.string.w10b_sleep_timer_cancelled, "定时关闭已取消") else w10bStr(R.string.w10b_sleep_timer_minutes_fmt, "将在 ${minutes} 分钟后停止播放", minutes))
    }

    fun setSleepAfterCurrent(enabled: Boolean) {
        val player = exoPlayer ?: return
        val timer = currentBvid.takeIf { enabled && it.isNotBlank() }
            ?.let { PlaybackSleepTimer.AfterCurrent(it, currentCid) }
        sleepTimerManager.setSleepTimer(player, timer)
        toast(if (timer != null) w10bStr(R.string.w10b_sleep_timer_after_current, "播完当前内容后暂停") else w10bStr(R.string.w10b_sleep_timer_cancelled, "定时关闭已取消"))
    }

    private fun cancelSleepAfterCurrentForSwitch(bvid: String, cid: Long) {
        exoPlayer?.let { sleepTimerManager.cancelSleepAfterCurrentForSwitch(it, bvid, cid) }
    }

    private fun finishSleepAfterCurrent(): Boolean {
        val player = exoPlayer ?: return false
        if (!sleepTimerManager.finishSleepAfterCurrent(player, currentBvid, currentCid)) return false
        return true
    }

    // ========== 收藏夹相关状态 ==========
    private val _favoriteFolderDialogVisible = MutableStateFlow(false)
    val favoriteFolderDialogVisible = _favoriteFolderDialogVisible.asStateFlow()
    
    private val _favoriteFolders = MutableStateFlow<List<com.android.purebilibili.data.model.response.FavFolder>>(emptyList())
    val favoriteFolders = _favoriteFolders.asStateFlow()
    
    private val _isFavoriteFoldersLoading = MutableStateFlow(false)
    val isFavoriteFoldersLoading = _isFavoriteFoldersLoading.asStateFlow()

    private val _favoriteSelectedFolderIds = MutableStateFlow<Set<Long>>(emptySet())
    val favoriteSelectedFolderIds = _favoriteSelectedFolderIds.asStateFlow()

    private val _isSavingFavoriteFolders = MutableStateFlow(false)
    val isSavingFavoriteFolders = _isSavingFavoriteFolders.asStateFlow()

    private val _favoriteFolderSaveEvent = MutableStateFlow<FavoriteFolderSaveEvent?>(null)
    internal val favoriteFolderSaveEvent = _favoriteFolderSaveEvent.asStateFlow()

    internal fun consumeFavoriteFolderSaveEvent(version: Long) {
        _favoriteFolderSaveEvent.update { if (it?.version == version) null else it }
    }

    private var lastSavedFavoriteFolderIds: Set<Long> = emptySet()
    private var favoriteFoldersBoundAid: Long? = null
    private var favoriteFolderSaveEventVersion: Long = 0L

    private val _followGroupDialogVisible = MutableStateFlow(false)
    val followGroupDialogVisible = _followGroupDialogVisible.asStateFlow()

    private val _followGroupTags = MutableStateFlow<List<com.android.purebilibili.data.model.response.RelationTagItem>>(emptyList())
    val followGroupTags = _followGroupTags.asStateFlow()

    private val _followGroupSelectedTagIds = MutableStateFlow<Set<Long>>(emptySet())
    val followGroupSelectedTagIds = _followGroupSelectedTagIds.asStateFlow()

    private val _isFollowGroupsLoading = MutableStateFlow(false)
    val isFollowGroupsLoading = _isFollowGroupsLoading.asStateFlow()

    private val _isSavingFollowGroups = MutableStateFlow(false)
    val isSavingFollowGroups = _isSavingFollowGroups.asStateFlow()

    private var followGroupTargetMid: Long = 0L
    
    fun showFavoriteFolderDialog(requestedAid: Long? = null) {
        val currentAid = (_uiState.value as? VideoPlaybackUiState.Success)?.info?.aid
        val targetAid = resolveFavoriteFolderDialogTargetAid(
            requestedAid = requestedAid,
            currentAid = currentAid
        ) ?: return
        if (favoriteFoldersBoundAid != null && favoriteFoldersBoundAid != targetAid) {
            lastSavedFavoriteFolderIds = emptySet()
            _favoriteSelectedFolderIds.value = emptySet()
            _favoriteFolders.value = emptyList()
        }
        _favoriteFolderDialogVisible.value = true
        _favoriteSelectedFolderIds.value = lastSavedFavoriteFolderIds
        val hasCacheForCurrentAid =
            favoriteFoldersBoundAid == targetAid && _favoriteFolders.value.isNotEmpty()
        if (!hasCacheForCurrentAid) {
            loadFavoriteFolders(aid = targetAid)
        }
    }
    
    fun dismissFavoriteFolderDialog() {
        _favoriteFolderDialogVisible.value = false
    }

    fun invalidateFavoriteFolderCache() {
        favoriteFoldersBoundAid = null
        lastSavedFavoriteFolderIds = emptySet()
        _favoriteFolders.value = emptyList()
        _favoriteSelectedFolderIds.value = emptySet()
    }
    
    private fun loadFavoriteFolders(aid: Long? = null, keepCurrentSelection: Boolean = false) {
        viewModelScope.launch {
            favoriteFoldersBoundAid = aid
            _isFavoriteFoldersLoading.value = true
            val result = interactionUseCase.getFavoriteFolders(aid)
            result.fold(
                onSuccess = { folders ->
                    _favoriteFolders.value = folders
                    val selectedFromServer = folders
                        .asSequence()
                        .filter { it.fav_state == 1 }
                        .map { resolveFavoriteFolderMediaId(it) }
                        .filter { it > 0L }
                        .toSet()

                    lastSavedFavoriteFolderIds = selectedFromServer

                    _favoriteSelectedFolderIds.value = if (keepCurrentSelection) {
                        val availableFolderIds = folders
                            .asSequence()
                            .map { resolveFavoriteFolderMediaId(it) }
                            .filter { it > 0L }
                            .toSet()
                        val keptSelection = _favoriteSelectedFolderIds.value.intersect(availableFolderIds)
                        if (keptSelection.isEmpty() && selectedFromServer.isNotEmpty()) {
                            selectedFromServer
                        } else {
                            keptSelection
                        }
                    } else {
                        selectedFromServer
                    }

                    updateFavoriteUiState(
                        targetAid = aid,
                        selectedFolderIds = lastSavedFavoriteFolderIds
                    )
                },
                onFailure = { e ->
                    val detail = e.toUserFriendlyMessage(w10bStr(R.string.w10b_please_retry_later, "请稍后重试"))
                    toast(w10bStr(R.string.w10b_fav_folders_failed_fmt, "加载收藏夹失败: $detail", detail))
                }
            )
            _isFavoriteFoldersLoading.value = false
        }
    }

    fun toggleFavoriteFolderSelection(folderId: Long) {
        if (folderId <= 0L) return
        _favoriteSelectedFolderIds.update { selected ->
            if (selected.contains(folderId)) {
                selected - folderId
            } else {
                selected + folderId
            }
        }
    }

    fun toggleFavoriteFolderSelection(folder: com.android.purebilibili.data.model.response.FavFolder) {
        toggleFavoriteFolderSelection(resolveFavoriteFolderMediaId(folder))
    }

    fun saveFavoriteFolderSelection() {
        if (_isSavingFavoriteFolders.value) return
        val currentAid = (_uiState.value as? VideoPlaybackUiState.Success)?.info?.aid
        val targetAid = resolveFavoriteFolderDialogTargetAid(
            requestedAid = favoriteFoldersBoundAid,
            currentAid = currentAid
        ) ?: return

        val selectedFolderIds = _favoriteSelectedFolderIds.value
        val originalFolderIds = lastSavedFavoriteFolderIds
        val mutation = resolveFavoriteFolderMutation(
            original = originalFolderIds,
            selected = selectedFolderIds
        )

        if (mutation.addFolderIds.isEmpty() && mutation.removeFolderIds.isEmpty()) {
            dismissFavoriteFolderDialog()
            toast(w10bStr(R.string.w10b_fav_folders_unchanged, "收藏夹未变更"))
            return
        }

        viewModelScope.launch {
            _isSavingFavoriteFolders.value = true
            val result = interactionUseCase.updateFavoriteFolders(
                aid = targetAid,
                addFolderIds = mutation.addFolderIds,
                removeFolderIds = mutation.removeFolderIds
            )

            result.onSuccess {
                lastSavedFavoriteFolderIds = selectedFolderIds
                _favoriteFolders.update { folders ->
                    folders.map { folder ->
                        folder.copy(
                            fav_state = if (selectedFolderIds.contains(resolveFavoriteFolderMediaId(folder))) 1 else 0
                        )
                    }
                }
                if (shouldSyncFavoriteFolderUiState(targetAid = targetAid, currentAid = currentAid)) {
                    applyFavoriteSaveUiState(
                        originalFolderIds = originalFolderIds,
                        selectedFolderIds = selectedFolderIds
                    )
                }
                favoriteFolderSaveEventVersion += 1L
                _favoriteFolderSaveEvent.value = FavoriteFolderSaveEvent(
                    aid = targetAid,
                    isFavorited = selectedFolderIds.isNotEmpty(),
                    version = favoriteFolderSaveEventVersion
                )
                dismissFavoriteFolderDialog()
                toast(if (selectedFolderIds.isEmpty()) w10bStr(R.string.w10b_unfavorited, "已取消收藏") else w10bStr(R.string.w10b_fav_saved, "收藏设置已保存"))
            }.onFailure { e ->
                val detail = e.toUserFriendlyMessage(w10bStr(R.string.w10b_please_retry_later, "请稍后重试"))
                toast(w10bStr(R.string.w10b_fav_failed_fmt, "收藏失败: $detail", detail))
            }
            _isSavingFavoriteFolders.value = false
        }
    }

    private fun applyFavoriteSaveUiState(
        originalFolderIds: Set<Long>,
        selectedFolderIds: Set<Long>
    ) {
        _uiState.update { state ->
            if (state is VideoPlaybackUiState.Success) {
                val resolvedState = resolveFavoriteSaveUiState(
                    originalFolderIds = originalFolderIds,
                    selectedFolderIds = selectedFolderIds,
                    currentFavoriteCount = state.info.stat.favorite
                )
                state.copy(
                    isFavorited = resolvedState.isFavorited,
                    info = state.info.copy(
                        stat = state.info.stat.copy(favorite = resolvedState.favoriteCount)
                    )
                )
            } else {
                state
            }
        }
    }

    private fun updateFavoriteUiState(targetAid: Long?, selectedFolderIds: Set<Long>) {
        val currentAid = (_uiState.value as? VideoPlaybackUiState.Success)?.info?.aid
        if (!shouldSyncFavoriteFolderUiState(targetAid = targetAid, currentAid = currentAid)) {
            return
        }
        _uiState.update { state ->
            if (state is VideoPlaybackUiState.Success) {
                state.copy(isFavorited = selectedFolderIds.isNotEmpty())
            } else {
                state
            }
        }
    }

    fun createFavoriteFolder(title: String, intro: String = "", isPrivate: Boolean = false) {
        viewModelScope.launch {
            val result = com.android.purebilibili.data.repository.ActionRepository.createFavFolder(title, intro, isPrivate)
            result.onSuccess {
                toast(w10bStr(R.string.w10b_folder_created, "创建收藏夹成功"))
                loadFavoriteFolders(aid = favoriteFoldersBoundAid, keepCurrentSelection = true)
            }.onFailure { e ->
                val detail = e.toUserFriendlyMessage(w10bStr(R.string.w10b_please_retry_later, "请稍后重试"))
                toast(w10bStr(R.string.w10b_create_failed_fmt, "创建失败: $detail", detail))
            }
        }
    }

    fun showFollowGroupDialogForUser(mid: Long) {
        if (mid <= 0L) return
        followGroupTargetMid = mid
        _followGroupDialogVisible.value = true
        loadFollowGroupsForTarget()
    }

    fun dismissFollowGroupDialog() {
        _followGroupDialogVisible.value = false
    }

    fun toggleFollowGroupSelection(tagId: Long) {
        if (tagId == 0L) return
        _followGroupSelectedTagIds.update { selected ->
            if (selected.contains(tagId)) selected - tagId else selected + tagId
        }
    }

    fun saveFollowGroupSelection() {
        if (_isSavingFollowGroups.value || followGroupTargetMid <= 0L) return
        val selected = _followGroupSelectedTagIds.value
        viewModelScope.launch {
            _isSavingFollowGroups.value = true
            com.android.purebilibili.data.repository.ActionRepository
                .overwriteFollowGroupIds(
                    targetMids = setOf(followGroupTargetMid),
                    selectedTagIds = selected
                )
                .onSuccess {
                    dismissFollowGroupDialog()
                    toast(w10bStr(R.string.w10b_group_saved, "分组设置已保存"))
                }
                .onFailure { e ->
                    val detail = e.toUserFriendlyMessage(w10bStr(R.string.w10b_please_retry_later, "请稍后重试"))
                    toast(w10bStr(R.string.w10b_group_save_failed_fmt, "分组设置失败: $detail", detail))
                }
            _isSavingFollowGroups.value = false
        }
    }

    private fun loadFollowGroupsForTarget() {
        val targetMid = followGroupTargetMid
        if (targetMid <= 0L) return
        viewModelScope.launch {
            _isFollowGroupsLoading.value = true
            val tagsResult = com.android.purebilibili.data.repository.ActionRepository.getFollowGroupTags()
            val userGroupResult = com.android.purebilibili.data.repository.ActionRepository.getUserFollowGroupIds(targetMid)

            tagsResult.onSuccess { tags ->
                _followGroupTags.value = tags.filter { it.tagid != 0L }
            }.onFailure { e ->
                _followGroupTags.value = emptyList()
                val detail = e.toUserFriendlyMessage(w10bStr(R.string.w10b_please_retry_later, "请稍后重试"))
                toast(w10bStr(R.string.w10b_group_load_failed_fmt, "加载分组失败: $detail", detail))
            }

            userGroupResult.onSuccess { groupIds ->
                _followGroupSelectedTagIds.value = groupIds.filterNot { it == 0L }.toSet()
            }.onFailure {
                _followGroupSelectedTagIds.value = emptySet()
            }

            _isFollowGroupsLoading.value = false
        }
    }
    
    // ========== Public API ==========
    
    /**
     * 初始化持久化存储（需要在使用前调用一次）
     */
    fun initWithContext(context: android.content.Context) {
        val applicationContext = context.applicationContext
        if (appContext === applicationContext) return

        appContext = applicationContext  //  [新增] 保存应用 Context
        observeOnlineCount(applicationContext)
        observePlaybackAudioRoutes(applicationContext)
        playbackUseCase.initWithContext(context)

        val miniPlayerManager = MiniPlayerManager.getInstance(applicationContext)
        val navigateNextCallback: () -> Boolean = {
            playNextPageOrRecommended(ignoreSavedProgress = false)
        }
        val navigatePreviousCallback: () -> Boolean = {
            playPreviousPageOrRecommended(ignoreSavedProgress = false)
        }
        val hasNextCallback: () -> Boolean = {
            hasNextPageOrRecommended()
        }
        val hasPreviousCallback: () -> Boolean = {
            hasPreviousPageOrRecommended()
        }
        registeredNavigateNextCallback = navigateNextCallback
        registeredNavigatePreviousCallback = navigatePreviousCallback
        registeredHasNextNavigationCallback = hasNextCallback
        registeredHasPreviousNavigationCallback = hasPreviousCallback
        miniPlayerManager.onNavigateNextCallback = navigateNextCallback
        miniPlayerManager.onNavigatePreviousCallback = navigatePreviousCallback
        miniPlayerManager.onHasNextNavigationCallback = hasNextCallback
        miniPlayerManager.onHasPreviousNavigationCallback = hasPreviousCallback
        
        // 🎧 Start observing settings preferences
        viewModelScope.launch {
            // Observe Video Codec
            com.android.purebilibili.core.store.SettingsManager.getVideoCodec(context)
                .collect { _videoCodecPreference.value = it }
        }

        viewModelScope.launch {
            com.android.purebilibili.core.store.SettingsManager.getVideoSecondCodec(context)
                .collect { _videoSecondCodecPreference.value = it }
        }
        
        viewModelScope.launch {
            com.android.purebilibili.core.store.SettingsManager.getAudioQuality(context)
                .collect { 
                    com.android.purebilibili.core.util.Logger.d("VideoPlaybackViewModel", "🎵 Audio preference updated from Settings to: $it")
                    _audioQualityPreference.value = it 
                }
        }
    }

    /**
     * Stop audio immediately when a different video is requested.
     * Keep the last frame if the surface still has content; media is replaced when load succeeds.
     */
    private fun haltPlaybackForPendingMediaSwitch() {
        val player = exoPlayer ?: return
        player.playWhenReady = false
        if (player.isPlaying) {
            player.pause()
        }
        Logger.d("PlayerVM", "Halt playback for pending media switch: current=$currentBvid/$currentCid")
    }

    private fun bootstrapContextIfNeeded() {
        val globalContext = com.android.purebilibili.core.network.NetworkModule.appContext
        if (shouldBootstrapPlayerContext(
                hasBoundContext = appContext != null,
                hasGlobalContext = globalContext != null
            )
        ) {
            initWithContext(requireNotNull(globalContext))
            Logger.d("PlayerVM", "♻️ Bootstrapped VideoPlaybackViewModel context from NetworkModule")
        }
    }
    
    @SuppressLint("UnsafeOptInUsageError")
    fun attachPlayer(player: ExoPlayer) {
        if (exoPlayer === player) {
            // 重进活跃会话仍需解除临时静音，已有的监听器和历史会话继续使用。
            com.android.purebilibili.core.player.PlayerVolumeController.applyPreferredVolume(player)
            signalPlaybackTaskChanges()
            return
        }
        com.android.purebilibili.core.ui.transition.VideoCardTransitionDiagnostics.measureWork("player_attach") {
            attachPlayerInternal(player)
        }
    }

    @SuppressLint("UnsafeOptInUsageError")
    private fun attachPlayerInternal(player: ExoPlayer) {
        playbackRecoveryGeneration++
        val previousPlayer = exoPlayer

        if (previousPlayer != null) {
            cancelPlaybackStallRecovery()
            playbackStallRecoveryFirstFrameRendered = false
            flushPlaybackHeartbeatSnapshot(reason = "replace_player")
            saveCurrentPosition()
            // 切换播放器时立即停止旧实例，避免转场期间双播；倒计时定时关闭跨视频保留
            sleepTimerManager.detachSleepTimerPlayer(previousPlayer)
            previousPlayer.removeListener(playbackEndListener)
            previousPlayer.playWhenReady = false
            previousPlayer.pause()
        }

        exoPlayer = player
        sleepTimerPlayer.value = player
        sleepTimerManager.attachSleepTimerPlayer(player)
        playbackAudioSessionId.value = player.audioSessionId
        playbackUseCase.attachPlayer(player)
        PlayerHistorySessions.forPlayer(player)
        player.addListener(playbackEndListener)
        signalPlaybackTaskChanges()
    }

    private fun keepServiceForPlaybackContinuation(load: Job?) {
        val player = exoPlayer ?: return
        val context = appContext ?: return
        if (load != null && player.playbackState == Player.STATE_ENDED) {
            MiniPlayerManager.getInstance(context).keepServiceForVideoContinuation(player, load)
        }
    }

    private val _playbackEnds = MutableSharedFlow<PlaybackEndResult<Pair<String, Long>>>(extraBufferCapacity = 1)
    internal val playbackEnds = _playbackEnds.asSharedFlow()

    //  [新增] 播放完成监听器
    private val playbackEndListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            playbackAudioSessionId.value = audioSessionId
        }

        override fun onEvents(player: Player, events: Player.Events) {
            signalPlaybackTaskChanges()
            refreshSponsorContributionAvailability()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            pollQualitySwitchTelemetry()
            if (playbackState == Player.STATE_READY) {
                val accountScope = com.android.purebilibili.data.repository.videoPlaybackAccountScope()
                val readyAtMs = android.os.SystemClock.elapsedRealtime()
                _playbackRecoveryUpdate.update { update ->
                    update?.takeIf {
                        !it.finished && it.bvid == currentBvid && it.cid == currentCid && it.accountScope == accountScope
                    }
                        ?.let {
                            it.advance(it.successMessage, readyAtMs, finished = true)
                        } ?: update
                }
                recoveryQualityAttempted = false
                refreshedPlaybackSource = null
                clearMediaSourceFailure()
                // 播放就绪后同步当前媒体的实际时长，补齐加载阶段缺少分 P 时长的情况。
                syncPlaybackDurationFromPlayer()
                maybeAnnounceRestoredPlaybackPosition()
                cancelPlaybackStallRecovery()
                markPlaybackCdnReadyIfMediaReady()
                recordCurrentCdnHealthEvent(CdnHealthEvent.PLAYBACK_READY)
                scheduleCdnDashPrefetch()
            } else if (playbackState == Player.STATE_BUFFERING) {
                playbackCdnPrefetchJob?.cancel()
                playbackCdnPrefetchJob = null
                if (playbackStallRecoveryFirstFrameRendered) {
                    recordCurrentCdnHealthEvent(CdnHealthEvent.BUFFERING)
                }
                schedulePlaybackStallRecovery()
            } else if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
                playbackCdnPrefetchJob?.cancel()
                playbackCdnPrefetchJob = null
                cancelPlaybackStallRecovery()
            }
            if (playbackState == Player.STATE_ENDED) {
                dispatchBpxPlayerEvent("player.ended")
                bpxPlayerPositionJob?.cancel()
                bpxPlayerPositionJob = null
                playbackTransitionMonitorJob?.cancel()
                playbackTransitionMonitorJob = null
                _uiState.update { state ->
                    if (state is VideoPlaybackUiState.Success) {
                        state.copy(pendingPlaybackTransitionPositionMs = null)
                    } else {
                        state
                    }
                }
                samplePlaybackAnalytics(ended = true)
                val endedIdentity = currentBvid to currentCid
                // 对齐 PiliPlus：互动视频播完时若有待选剧情分支，直接展示选项并拦截自动连播/循环。
                val pendingInteractive = _interactiveChoicePanel.value
                if (pendingInteractive.choices.isNotEmpty()) {
                    interactiveQuestionMonitorJob?.cancel()
                    if (!pendingInteractive.visible) {
                        showInteractiveChoicePanel(
                            durationMs = pendingInteractive.remainingMs,
                            pauseVideo = false
                        )
                    }
                    _playbackEnds.tryEmit(PlaybackEndResult(endedIdentity, false))
                    return
                }
                if (finishSleepAfterCurrent()) {
                    _playbackEnds.tryEmit(PlaybackEndResult(endedIdentity, false))
                    return
                }
                if (shouldSuppressPlaybackCompletionForCommentInteraction(isCommentInteractionActive)) {
                    _playbackEnds.tryEmit(PlaybackEndResult(endedIdentity, false))
                    Logger.d("PlayerVM", "评论交互进行中，保持当前视频结束态")
                    return
                }

                // �️ [修复] 仅当用户主动开始播放后才触发自动连播
                // 防止从历史记录加载已看完视频时立即跳转
                if (!hasUserStartedPlayback) {
                    _playbackEnds.tryEmit(PlaybackEndResult(endedIdentity, false))
                    Logger.d("PlayerVM", "🛡️ STATE_ENDED but user hasn't started playback, skip auto-play")
                    return
                }
                
                // �🔧 [修复] 检查自动播放设置 - 使用 SettingsManager 同步读取
                val context = appContext ?: return
                val autoPlayEnabled = com.android.purebilibili.core.store.SettingsManager
                    .getAutoPlaySync(context)
                val externalPlaylistAutoContinueEnabled =
                    com.android.purebilibili.core.store.SettingsManager
                        .getExternalPlaylistAutoContinueSync(context)

                if (isPortraitPlaybackSessionActive) {
                    _playbackEnds.tryEmit(PlaybackEndResult(endedIdentity, false))
                    Logger.d("PlayerVM", "📱 STATE_ENDED in portrait session, handled by portrait pager")
                    return
                }

                if (_isInAudioMode.value) {
                    _playbackEnds.tryEmit(PlaybackEndResult(endedIdentity, false))
                    handleAudioModePlaybackEnded(ignoreSavedProgress = true)
                    return
                }

                val behavior = com.android.purebilibili.core.store.SettingsManager
                    .getPlaybackCompletionBehaviorSync(context)
                // 与 UI/Flow 同源策略对齐后，再写回 ExoPlayer，避免残留 REPEAT_MODE_ONE。
                exoPlayer?.repeatMode = resolvePlaybackCompletionRepeatMode(behavior)
                val info = (_uiState.value as? VideoPlaybackUiState.Success)?.info
                val blocksSeason = shouldExternalPlaylistBlockSeason(
                    isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
                    externalPlaylistSource = PlaylistManager.externalPlaylistSource.value
                )
                val hasNextPage = info?.let { resolvePageWatchTarget(it) } != null
                val hasNextSeasonEpisode = !hasNextPage && !blocksSeason && info?.let {
                    resolveSeasonWatchTarget(it, respectDisplayOrder = false)
                } != null
                val action = playbackCoordinator.resolvePlaybackEnded(
                    behavior = behavior,
                    autoPlayEnabled = autoPlayEnabled,
                    isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
                    externalPlaylistAutoContinueEnabled = externalPlaylistAutoContinueEnabled,
                    hasNextPage = hasNextPage,
                    hasNextSeasonEpisode = hasNextSeasonEpisode
                )
                val continued = playbackCoordinator.executePlaybackEndAction(
                    action = action,
                    repeatCurrent = {
                        exoPlayer?.seekTo(0)
                        exoPlayer?.playWhenReady = true
                        exoPlayer?.play()
                    },
                    playNextInOrder = { ignoreSavedProgress, autoPlay ->
                        playNextInOrder(ignoreSavedProgress = ignoreSavedProgress, autoPlay = autoPlay)
                    },
                    playNextFromPlaylistLoop = { ignoreSavedProgress, autoPlay ->
                        playNextInOrder(
                            loopAtEnd = true,
                            autoPlay = autoPlay,
                            ignoreSavedProgress = ignoreSavedProgress
                        )
                    },
                    autoContinue = { ignoreSavedProgress, autoPlay ->
                        playNextInOrder(ignoreSavedProgress = ignoreSavedProgress, autoPlay = autoPlay)
                    }
                )
                _playbackEnds.tryEmit(PlaybackEndResult(endedIdentity, continued))
                if (!hasNextPage && !hasNextSeasonEpisode) {
                    if (info != null) {
                        val season = info.ugc_season
                        val seasonEpisodeBvids = season?.sections
                            ?.flatMap { it.episodes }
                            .orEmpty()
                            .map { it.bvid }
                        val keepsakePrompt = com.android.purebilibili.feature.personal.resolveVideoSeriesCompletionKeepsake(
                            bvid = info.bvid,
                            title = info.title,
                            coverUrl = info.pic,
                            cid = info.cid,
                            pageCids = info.pages.map { it.cid },
                            seasonId = season?.id,
                            seasonTitle = season?.title,
                            seasonEpisodeBvids = seasonEpisodeBvids,
                        )
                        if (keepsakePrompt != null) {
                            viewModelScope.launch {
                                val promptEnabled = com.android.purebilibili.core.store.SettingsManager
                                    .isCompletionKeepsakePromptEnabled(context)
                                if (
                                    com.android.purebilibili.feature.personal.shouldAttemptCompletionKeepsakePrompt(
                                        promptEnabled = promptEnabled,
                                        prompt = keepsakePrompt,
                                    ) &&
                                    com.android.purebilibili.feature.personal.CompletionKeepsakeStore.shouldPrompt(context, keepsakePrompt.id)
                                ) {
                                    _completionKeepsakePrompt.value = keepsakePrompt
                                }
                            }
                        }
                    }
                }
            }
        }
        
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying && _isInAudioMode.value) saveCurrentPosition()
            samplePlaybackAnalytics()
            syncHeartbeatPlaybackTracking(
                isActivelyPlaying = isPlaying && !BackgroundManager.isInBackground
            )
            if (isPlaying) {
                // 🛡️ [修复] 用户开始播放时设置标志
                hasUserStartedPlayback = true
                scheduleSponsorCidReplacement()
                scheduleNextContinuationPrewarm()
                dispatchBpxPlayerEvent("player.started")
                startBpxPlayerPositionPollingIfNeeded()
            } else {
                cancelNextContinuationPrewarm()
                bpxPlayerPositionJob?.cancel()
                bpxPlayerPositionJob = null
                dispatchBpxPlayerEvent("player.paused")
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            playbackReturnState.recordPlaybackIntent(currentBvid, currentCid, playWhenReady)
            if (!playWhenReady) {
                cancelPlaybackStallRecovery()
            } else if (exoPlayer?.playbackState == Player.STATE_BUFFERING) {
                schedulePlaybackStallRecovery()
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            dispatchBpxPlayerEvent("player.rateChanged")
        }

        override fun onRenderedFirstFrame() {
            maybeAnnounceRestoredPlaybackPosition()
            scheduleSponsorCidReplacement()
            playbackStallRecoveryFirstFrameRendered = true
            if (_uiState.value is VideoPlaybackUiState.Success) {
                logVideoLoadStage(VideoLoadStage.FIRST_FRAME, currentLoadRequestToken)
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION && finishSleepAfterCurrent()) return
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION &&
                exoPlayer?.repeatMode == Player.REPEAT_MODE_ONE
            ) {
                samplePlaybackAnalytics(ended = true, positionMs = oldPosition.positionMs)
            }
            if (reason == Player.DISCONTINUITY_REASON_SEEK && _isInAudioMode.value) saveCurrentPosition()
            // seek 后即使位移小于常规采样阈值，也立即让插件检查新的位置。
            lastPluginDispatchPositionMs = null
            // Rebase on every position jump, including source replacement and plugin skips.
            samplePlaybackAnalytics(discontinuity = true, positionMs = newPosition.positionMs)
            if (exoPlayer?.isPlaying == true) scheduleNextContinuationPrewarm()
        }

        override fun onMediaItemTransition(
            mediaItem: androidx.media3.common.MediaItem?,
            reason: Int
        ) {
            cancelPlaybackStallRecovery()
            cancelNextContinuationPrewarm()
            playbackStallRecoveryFirstFrameRendered = false
        }

        override fun onTracksChanged(tracks: Tracks) {
            markPlaybackCdnReadyIfMediaReady()
        }

        // ExoPlaybackException 的 rendererName/rendererFormat 属 media3 unstable API：错误回退处理在应用层封装，opt-in 标记会级联污染整个 Listener。
        @SuppressLint("UnsafeOptInUsageError")
        override fun onPlayerError(error: PlaybackException) {
            cancelPlaybackStallRecovery()
            Logger.w("PlayerVM", "Playback error: ${error.errorCodeName}, message=${error.message}")
            val current = _uiState.value as? VideoPlaybackUiState.Success
            val exoPlaybackError = error as? ExoPlaybackException
            val errorCategory = com.android.purebilibili.core.util.playbackErrorCategory(error.errorCode)
            AnalyticsHelper.logVideoError(errorCategory, "playback", error.errorCode)
            finishQualitySwitchTelemetry("failed", errorCategory)
            if (
                current != null &&
                isPremiumAudioPlaybackFailure(
                    errorCode = error.errorCode,
                    selectedAudioQuality = current.selectedAudioQuality,
                    rendererName = exoPlaybackError?.rendererName,
                    rendererSampleMimeType = exoPlaybackError?.rendererFormat?.sampleMimeType
                )
            ) {
                Logger.w(
                    "PlayerVM",
                    "Hi-Res audio decoder failed; switching current playback to AAC"
                )
                fallbackFromPremiumAudioPlaybackError()
                return
            }
            if (
                com.android.purebilibili.core.player.isDecoderLikeFailure(
                    errorMessage = error.message,
                    causeClassName = error.cause?.javaClass?.name,
                    errorCode = error.errorCode,
                )
            ) {
                Logger.w(
                    "PlayerVM",
                    "Decoder error (${error.errorCodeName}), skipping CDN fallback so safe codec fallback can run"
                )
                return
            }
            if (
                com.android.purebilibili.core.player.isPlayerTimeoutFailure(
                    errorMessage = error.message,
                    causeClassName = error.cause?.javaClass?.name,
                    causeMessage = error.cause?.message,
                    errorCode = error.errorCode,
                )
            ) {
                Logger.w(
                    "PlayerVM",
                    "Player timeout error (${error.errorCodeName}: ${error.cause?.message ?: error.message}), skipping CDN fallback"
                )
                return
            }
            if (
                com.android.purebilibili.core.player.isNetworkPlaybackError(error.errorCode) ||
                isTruncatedMediaCacheFailure(error)
            ) {
                recoverPlaybackSource(error)
            } else {
                fallbackFromCdnRewrite(reason = "player_error")
            }
        }
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun recoverPlaybackSource(error: PlaybackException) {
        val player = exoPlayer ?: return
        val mediaItem = player.currentMediaItem
        val generation = playbackRecoveryGeneration
        val accountScope = com.android.purebilibili.data.repository.videoPlaybackAccountScope()
        fun isCurrentFailure(): Boolean =
            playbackPreparationAllowed.value && generation == playbackRecoveryGeneration && exoPlayer === player &&
                player.currentMediaItem === mediaItem && player.playerError === error &&
                com.android.purebilibili.data.repository.videoPlaybackAccountScope() == accountScope

        // 在本轮监听器通知结束后切源，防止旧媒体的回调覆盖新状态。
        playbackSourceRecoveryJob?.cancel()
        playbackSourceRecoveryJob = viewModelScope.launch(Dispatchers.Main) {
            if (!isCurrentFailure()) return@launch
            val current = _uiState.value as? VideoPlaybackUiState.Success ?: return@launch
            if (pendingPageSwitchCid != null || current.isQualitySwitching) return@launch
            val recoveryKey = Triple(current.info.bvid, current.info.cid, accountScope)
            if (recoveryMedia != recoveryKey) {
                refreshedPlaybackSource = null
                resetNetworkRecoveryAttempts()
                recoveryMedia = recoveryKey
            }
            playbackCdnFallbackJob?.cancel()
            if (!mediaCacheRepairAttempted && isTruncatedMediaCacheFailure(error)) {
                mediaCacheRepairAttempted = true
                Logger.w("PlayerVM", "Playback cache is shorter than the media, clearing cached tracks: ${error.errorCodeName}")
                removeCachedTracks(current)
                // A plain reload resets mediaCacheRepairAttempted, which would let a still-failing repair loop.
                if (isCurrentFailure()) retryPlayback(refreshingMediaSource = true)
                return@launch
            }
            val media = current.info.bvid to current.info.cid
            val responseFailure = generateSequence(error.cause) { it.cause }
                .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                .firstOrNull()
            // 长时间后台后签名地址过期：403 时直接重取 playurl，不先试同样过期的备用线路。
            val expiredPlaybackUrl = responseFailure?.responseCode == 403 &&
                com.android.purebilibili.core.cache.isPlayUrlDeadlineExpired(
                    listOfNotNull(current.playUrl, current.audioUrl)
                )
            if (expiredPlaybackUrl && refreshedPlaybackSource != media) {
                refreshedPlaybackSource = media
                publishPlaybackRecovery(current, w10bStr(R.string.w10b_recovery_url_expired, "播放地址已过期，正在重新获取"))
                Logger.w("PlayerVM", "Playback URL expired (HTTP 403), refreshing playurl")
                retryPlayback(refreshingMediaSource = true)
                return@launch
            }
            val failedRequest = generateSequence(error.cause) { it.cause }
                .filterIsInstance<HttpDataSource.HttpDataSourceException>()
                .firstOrNull()
                ?.dataSpec
                ?.takeIf { it.httpMethod == DataSpec.HTTP_METHOD_GET }
            if (!expiredPlaybackUrl) {
                responseFailure
                    ?.takeIf { isMissingMediaFileStatus(it.responseCode) }
                    ?.let { mediaFileKey(it.dataSpec.uri.toString()) }
                    ?.let(missingMediaFiles::add)
            }
            if (failedRequest != null && recoverFailedTrack(current, failedRequest.uri.toString())) return@launch
            if (failedRequest != null && playbackCdnFallbackState.usesCdnRewrite) {
                publishPlaybackRecovery(current, w10bStr(R.string.w10b_recovery_checking_backup, "播放请求失败，正在检查备用线路"))
            }
            val measured = failedRequest?.let {
                measureCurrentPlaybackFallback(it.uri.toString(), it.position, it.length, playbackCdnFallbackState)
            }
            if (!isCurrentFailure()) return@launch
            if (fallbackFromCdnRewrite(reason = "player_error", measured = measured)) return@launch

            if (refreshedPlaybackSource != media) {
                refreshedPlaybackSource = media
                publishPlaybackRecovery(current, w10bStr(R.string.w10b_recovery_refetching, "备用线路未能恢复，正在重新获取播放地址"))
                Logger.w("PlayerVM", "Playback CDN candidates exhausted, refreshing playurl")
                retryPlayback(refreshingMediaSource = true)
            } else {
                val lowerQuality = current.switchableQualityIds
                    .ifEmpty { current.cachedDashVideos.filter { it.getValidUrl().isNotBlank() }.map { it.id } }
                    .filter { it > 0 && it < current.currentQuality }
                    .maxOrNull()
                if (!recoveryQualityAttempted && lowerQuality != null) {
                    recoveryQualityAttempted = true
                    publishPlaybackRecovery(current, w10bStr(R.string.w10b_recovery_trying_fmt, "正在尝试 ${qualityManager.getQualityLabel(lowerQuality)}", qualityManager.getQualityLabel(lowerQuality)))
                    requestQuality(lowerQuality, source = "network_recovery")
                    return@launch
                }
                Logger.w("PlayerVM", "Playback CDN candidates exhausted after playurl refresh")
                finishNetworkRecoveryFailure(current)
            }
        }
    }

    private fun resetNetworkRecoveryAttempts() {
        recoveryMedia = null
        failedRecoveryTrackUrls.clear()
        recoveryQualityAttempted = false
        mediaCacheRepairAttempted = false
    }

    private suspend fun removeCachedTracks(current: VideoPlaybackUiState.Success) {
        val context = appContext ?: return
        val keysByUrl = buildPlaybackCdnCacheKeys(
            listOf(PlaybackCdnCandidate(current.playUrl, current.audioUrl, com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource.ORIGINAL)),
            current.adaptiveDashSource,
        )
        // Explicit track keys come from the CDN path, URL-derived keys from the other players and prefetch.
        val keys = keysByUrl.values + keysByUrl.keys.map { com.android.purebilibili.core.player.buildPlaybackCacheKey(rawUri = it, explicitKey = null) }
        withContext(Dispatchers.IO) { com.android.purebilibili.core.player.PlaybackMediaCache.removeResources(context, keys) }
    }

    private fun publishPlaybackRecovery(
        current: VideoPlaybackUiState.Success,
        message: String,
        finished: Boolean = false,
        successMessage: String = w10bStr(R.string.w10b_resumed_playback, "已恢复播放"),
    ) {
        val bvid = current.info.bvid
        val cid = current.info.cid
        val account = com.android.purebilibili.data.repository.videoPlaybackAccountScope()
        val now = android.os.SystemClock.elapsedRealtime()
        _playbackRecoveryUpdate.update { previous ->
            if (previous != null && previous.bvid == bvid && previous.cid == cid && previous.accountScope == account) {
                previous.advance(message, now, finished).copy(successMessage = successMessage)
            } else {
                PlaybackRecoveryUpdate(bvid, cid, account, message, finished, successMessage, now)
            }
        }
    }

    private fun finishNetworkRecoveryFailure(
        current: VideoPlaybackUiState.Success,
        message: String = w10bStr(R.string.w10b_recovery_backups_exhausted, "可用的备用线路已试完"),
    ) {
        publishPlaybackRecovery(current, message, finished = true)
        _uiState.update {
            (it as? VideoPlaybackUiState.Success)?.copy(mediaSourceFailed = true) ?: it
        }
    }

    private fun recoverFailedTrack(current: VideoPlaybackUiState.Success, failedUrl: String): Boolean {
        val audioFailed = when (failedUrl) {
            current.audioUrl -> true
            current.playUrl -> false
            else -> return false
        }
        val alternatives = if (audioFailed) {
            buildPlaybackAudioUrlCandidates(current.audioUrl, current.cachedDashAudios)
        } else {
            buildPlaybackVideoUrlCandidates(current.playUrl, current.currentQuality, current.cachedDashVideos)
        }
        failedRecoveryTrackUrls += failedUrl
        val backup = alternatives.firstOrNull {
            it !in failedRecoveryTrackUrls && !isMissingMediaFile(it, missingMediaFiles) && it.startsWith("https://") &&
                normalizeBiliCdnHost(hostFromCdnUrl(it)) != null && !isRiskyCdnUrl(it)
        } ?: return false
        val videoUrl = if (audioFailed) current.playUrl else backup
        val audioUrl = if (audioFailed) backup else current.audioUrl
        val adaptive = rebindAdaptiveDashSourceForCdnSelection(
            current.adaptiveDashSource, current.playUrl, current.audioUrl, videoUrl, audioUrl
        )
        val player = exoPlayer ?: return false
        val trackLabel = if (audioFailed) w10bStr(R.string.w10b_track_audio, "音频") else w10bStr(R.string.w10b_track_video, "视频")
        publishPlaybackRecovery(
            current, w10bStr(R.string.w10b_recovery_track_switching_fmt, "${trackLabel}请求失败，正在切换${trackLabel}线路", trackLabel, trackLabel),
            successMessage = w10bStr(R.string.w10b_recovery_track_switched_fmt, "${trackLabel}线路已切换，播放已恢复", trackLabel),
        )
        val fallback = playbackCdnFallbackState
        playResolvedPlayback(
            videoUrl = videoUrl,
            audioUrl = audioUrl,
            adaptiveDashSource = adaptive,
            startPositionMs = player.currentPosition.coerceAtLeast(0L),
            playWhenReady = resolvePlaybackIntentForSourceReplacement(player.playWhenReady, player.isPlaying),
            cdnFallbackState = fallback.copy(selectedVideoUrl = videoUrl, selectedAudioUrl = audioUrl),
            cdnCacheKeysByUrl = buildPlaybackCdnCacheKeys(
                fallback.fallbackCandidates + PlaybackCdnCandidate(
                    videoUrl, audioUrl, com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource.ORIGINAL
                ),
                adaptive,
            ),
        )
        _uiState.update {
            (it as? VideoPlaybackUiState.Success)?.copy(playUrl = videoUrl, audioUrl = audioUrl, adaptiveDashSource = adaptive) ?: it
        }
        return true
    }

    private suspend fun measureCurrentPlaybackFallback(
        failedUrl: String,
        position: Long,
        requestedLength: Long,
        state: PlaybackCdnFallbackState,
    ): PlaybackCdnCandidate? {
        if (!state.usesCdnRewrite || playbackCdnPreference.value != PlaybackCdnPreference.AUTO ||
            BackgroundManager.isInBackground
        ) return null
        val useAudio = when (failedUrl) {
            state.selectedVideoUrl -> false
            state.selectedAudioUrl -> true
            else -> return null
        }
        val alternatives = state.fallbackCandidates.mapNotNull { candidate ->
            if (candidate.videoUrl in failedRecoveryTrackUrls ||
                candidate.audioUrl?.let { it in failedRecoveryTrackUrls } == true ||
                isMissingMediaFile(candidate.videoUrl, missingMediaFiles) ||
                isMissingMediaFile(candidate.audioUrl, missingMediaFiles)
            ) return@mapNotNull null
            val url = if (useAudio) candidate.audioUrl else candidate.videoUrl
            url?.takeIf {
                it != failedUrl && it.startsWith("https://") && !isRiskyCdnUrl(it) &&
                    normalizeBiliCdnHost(hostFromCdnUrl(it)) != null
            }?.let { candidate to it }
        }.distinctBy { hostFromCdnUrl(it.second) }.take(2)
        if (alternatives.size < 2) return null

        val connectivity = appContext?.getSystemService(ConnectivityManager::class.java) ?: return null
        val network = connectivity.activeNetwork ?: return null
        if (connectivity.getNetworkCapabilities(network)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) != true
        ) return null
        val length = if (requestedLength == C.LENGTH_UNSET.toLong()) {
            CDN_HEAD_PROBE_BYTES
        } else {
            minOf(requestedLength, CDN_HEAD_PROBE_BYTES)
        }
        if (length <= 0 || position > Long.MAX_VALUE - (length - 1)) return null
        val range = CdnByteRange(position, position + (length - 1))
        val measured = measurePlaybackCdnFallback(
            client = com.android.purebilibili.feature.plugin.CdnPlaybackDataSource.rangeClient,
            candidates = alternatives,
            range = range,
        )
        return measured?.takeIf {
            connectivity.activeNetwork == network && playbackCdnPreference.value == PlaybackCdnPreference.AUTO
        }
    }

    private fun clearMediaSourceFailure() {
        _uiState.update {
            if (it is VideoPlaybackUiState.Success && it.mediaSourceFailed) {
                it.copy(mediaSourceFailed = false)
            } else {
                it
            }
        }
    }

    private fun schedulePlaybackStallRecovery() {
        val scheduledPlayer = exoPlayer ?: return
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        if (scheduledPlayer.playbackState != Player.STATE_BUFFERING || !scheduledPlayer.playWhenReady) return
        val mediaKey = "${current.info.bvid}:${current.info.cid}"
        if (playbackStallRecoveryMediaKey != mediaKey) {
            playbackStallRecoveryMediaKey = mediaKey
            attemptedPlaybackStallRecoveryCdnIndexes.clear()
        }
        if (playbackStallRecoveryJob?.isActive == true) return
        val ticket = playbackRecoveryGeneration

        playbackStallRecoveryJob = viewModelScope.launch {
            delay(if (playbackStallRecoveryFirstFrameRendered) {
                PLAYBACK_STALL_RECOVERY_TIMEOUT_MS
            } else {
                PLAYBACK_STARTUP_RECOVERY_TIMEOUT_MS
            })
            val latestPlayer = exoPlayer ?: return@launch
            val latest = _uiState.value as? VideoPlaybackUiState.Success ?: return@launch
            if (ticket != playbackRecoveryGeneration || latestPlayer !== scheduledPlayer ||
                "${latest.info.bvid}:${latest.info.cid}" != mediaKey
            ) {
                return@launch
            }
            val fallbackState = playbackCdnFallbackState
            if (fallbackState.fallbackConsumed) return@launch

            attemptedPlaybackStallRecoveryCdnIndexes += latest.currentCdnIndex
            val decision = resolvePlaybackStallRecoveryDecision(
                playbackState = latestPlayer.playbackState,
                playWhenReady = latestPlayer.playWhenReady,
                firstFrameRendered = playbackStallRecoveryFirstFrameRendered,
                forwardBufferDurationMs = (latestPlayer.bufferedPosition - latestPlayer.currentPosition)
                    .coerceAtLeast(0L),
                currentCdnIndex = latest.currentCdnIndex,
                cdnCandidateCount = latest.allVideoUrls.size,
                attemptedCdnIndexes = attemptedPlaybackStallRecoveryCdnIndexes,
                usesAdaptivePlayback = latest.playbackQualityMode == PlaybackQualityMode.AUTO &&
                    latest.adaptiveDashSource != null
            )
            val nextCdnIndex = decision.nextCdnIndex ?: return@launch
            playbackStallRecoveryJob = null
            if (fallbackState.usesCdnRewrite) {
                val reason = if (playbackStallRecoveryFirstFrameRendered) "buffering_timeout" else "first_frame_timeout"
                fallbackFromCdnRewrite(reason)
                return@launch
            }
            attemptedPlaybackStallRecoveryCdnIndexes += nextCdnIndex
            Logger.w(
                "PlayerVM",
                "Playback stall recovery: media=$playbackStallRecoveryMediaKey, " +
                    "cdn=${latest.currentCdnIndex + 1}->${nextCdnIndex + 1}, " +
                    "position=${latestPlayer.currentPosition}"
            )
            switchCdnTo(nextCdnIndex, announce = false)
        }
    }

    private fun cancelPlaybackStallRecovery() {
        playbackStallRecoveryJob?.cancel()
        playbackStallRecoveryJob = null
    }
    
    /**
     * 获取下一个视频的 BVID (用于导航)
     * Side effect: Updates PlaylistManager index
     */
    fun getNextVideoId(): String? {
        val nextItem = PlaylistManager.playNext()
        return nextItem?.bvid
    }

    /**
     * 获取上一个视频的 BVID (用于导航)
     * Side effect: Updates PlaylistManager index
     */
    fun getPreviousVideoId(): String? {
        val prevItem = PlaylistManager.playPrevious()
        return prevItem?.bvid
    }

    /**
     *  [新增] 自动播放推荐视频（使用 PlaylistManager）
     */
    /** Read-only lookahead. Explicit order/loop behavior matches the existing end coordinator. */
    internal fun resolveNextWatchSuggestion(): NextWatchSuggestion? {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return null
        val context = appContext ?: return null
        if (
            isPortraitPlaybackSessionActive ||
            _isInAudioMode.value ||
            com.android.purebilibili.feature.audio.player.shouldSuppressNextWatchSuggestionForSleepTimer(
                exoPlayer?.let(sleepTimerManager::sleepTimerFor)
            )
        ) return null
        val behavior = SettingsManager.getPlaybackCompletionBehaviorSync(context)
        if (behavior == com.android.purebilibili.core.store.PlaybackCompletionBehavior.REPEAT_ONE) return null
        val info = current.info
        val external = PlaylistManager.isExternalPlaylist.value
        val blocksSeason = shouldExternalPlaylistBlockSeason(external, PlaylistManager.externalPlaylistSource.value)
        val loopAtEnd = behavior == com.android.purebilibili.core.store.PlaybackCompletionBehavior.LOOP_PLAYLIST
        fun suggestion(bvid: String, cid: Long, title: String, cover: String, label: String,
                       page: Int? = null, queue: Int? = null) =
            NextWatchSuggestion(
                info.bvid, info.cid, bvid, cid, title, cover, label, page, queue)
        // 片尾提示与自动续播共用合集的发布时间顺序，收藏夹等外部队列仍拥有跨视频的顺序。
        resolvePageWatchTarget(info)?.let { return it }
        var continuingSpaceAfterSeason = false
        if (!blocksSeason && info.isSeasonEpisode()) {
            val seasonTarget = resolveSeasonWatchTarget(info, loopAtEnd = loopAtEnd, respectDisplayOrder = false)
            if (seasonTarget != null) return seasonTarget
            continuingSpaceAfterSeason = external &&
                PlaylistManager.externalPlaylistSource.value == ExternalPlaylistSource.SPACE &&
                SettingsManager.getSpaceCollectionContinueToUploadsSync(context)
            if (!continuingSpaceAfterSeason) return null
        }
        if (external || behavior == com.android.purebilibili.core.store.PlaybackCompletionBehavior.PLAY_IN_ORDER ||
            loopAtEnd) {
            val items = PlaylistManager.playlist.value
            val index = resolveCurrentPlaylistIndex(items)
            // Do not guess a future item before the queue has adopted this playback identity.
            val currentQueuedBvid = items.getOrNull(index)?.bvid
            val isAdoptedInSeason = continuingSpaceAfterSeason &&
                !currentQueuedBvid.isNullOrBlank() &&
                info.ugc_season?.sections?.any { section ->
                    section.episodes.any { it.bvid == currentQueuedBvid }
                } == true
            if (currentQueuedBvid != info.bvid && !isAdoptedInSeason) return null
            val nextIndex = resolveNextPlaylistIndexForContinuation(
                items = items,
                currentIndex = index,
                info = info,
                loopAtEnd = loopAtEnd,
                skipSeasonBvids = continuingSpaceAfterSeason,
            )
            val next = items.getOrNull(nextIndex) ?: return null
            if (next.isBangumi || next.bvid.isBlank() || (next.bvid == info.bvid && next.cid == info.cid)) return null
            return suggestion(next.bvid, next.cid, next.title, next.cover, w10bStr(R.string.w10b_up_next, "接下来观看"), queue = nextIndex)
        }
        // Ordinary single videos do not auto-play recommendations; this is an explicit click offer.
        val feedback = com.android.purebilibili.core.store.TodayWatchFeedbackStore.getSnapshot(context)
        val next = current.related.firstOrNull {
            it.bvid.isNotBlank() && it.bvid != info.bvid && it.bvid !in feedback.dislikedBvids &&
                it.owner.mid !in feedback.dislikedCreatorMids &&
                feedback.dislikedKeywords.none { keyword -> keyword.isNotBlank() && it.title.contains(keyword, ignoreCase = true) }
        } ?: return null
        return suggestion(next.bvid, 0L, next.title, next.pic, w10bStr(R.string.w10b_rec_watch, "推荐观看"))
    }

    internal fun playNextWatchSuggestion(target: NextWatchSuggestion): Boolean {
        if (resolveNextWatchSuggestion() != target) return false
        if (target.pageIndex != null) {
            switchPageWithIntent(target.pageIndex, PlaybackSwitchKind.Forward, ignoreSavedProgress = true)
        } else {
            target.playlistIndex?.let { if (PlaylistManager.playAt(it) == null) return false }
            markInPageInitiatedPlayback(target.bvid, target.cid, target.cover)
            loadVideo(target.bvid, cid = target.cid, autoPlay = true, ignoreSavedProgress = true)
        }
        return true
    }

    fun playNextRecommended(ignoreSavedProgress: Boolean = false, autoPlay: Boolean = true): Boolean {
        // 使用 PlaylistManager 获取下一曲
        val nextItem = PlaylistManager.playNext()
        
        if (nextItem != null) {
            viewModelScope.launch {
                toast(w10bStr(R.string.w10b_now_playing_fmt, "正在播放: ${nextItem.title}", nextItem.title))
            }
            // 续播和用户主动切换都由调用方指定是否立即播放。
            markInPageInitiatedPlayback(nextItem.bvid, nextItem.cid, nextItem.cover)
            loadVideo(
                nextItem.bvid,
                cid = nextItem.cid,
                autoPlay = autoPlay,
                ignoreSavedProgress = ignoreSavedProgress
            )
            return true
        } else {
            // 根据播放模式显示不同提示
            val mode = PlaylistManager.playMode.value
            when (mode) {
                PlayMode.SEQUENTIAL -> toast(w10bStr(R.string.w10b_playlist_ended, "播放列表结束"))
                PlayMode.REPEAT_ONE -> {
                    // 单曲循环：重新播放当前视频
                    exoPlayer?.seekTo(0)
                    exoPlayer?.play()
                }
                else -> toast(w10bStr(R.string.w10b_no_more_videos, "没有更多视频"))
            }
            return false
        }
    }

    private fun resolveCurrentPlaylistIndex(items: List<PlaylistItem>): Int {
        val currentInfo = (_uiState.value as? VideoPlaybackUiState.Success)?.info
        return PlaylistManager.currentIndex.value
            .takeIf { it in items.indices }
            ?: currentInfo?.let { info ->
                items.indexOfFirst { it.bvid == info.bvid && info.cid > 0L && it.cid == info.cid }
                    .takeIf { it >= 0 }
                    ?: items.indexOfFirst { it.bvid == info.bvid }.takeIf { it >= 0 }
            }
            ?: 0
    }

    private fun resolveNextPlaylistIndexForContinuation(
        items: List<PlaylistItem>,
        currentIndex: Int,
        info: ViewInfo?,
        loopAtEnd: Boolean,
        skipSeasonBvids: Boolean,
    ): Int {
        if (items.isEmpty() || currentIndex !in items.indices) return -1
        if (!skipSeasonBvids) {
            return if (currentIndex < items.lastIndex) currentIndex + 1 else if (loopAtEnd) 0 else -1
        }
        val seasonBvids = info?.ugc_season?.sections
            ?.flatMap { it.episodes }
            ?.mapTo(HashSet()) { it.bvid }
            .orEmpty()
        return ((currentIndex + 1)..items.lastIndex).firstOrNull { candidate ->
            items[candidate].bvid.isNotBlank() && items[candidate].bvid !in seasonBvids
        } ?: if (loopAtEnd) {
            (0..currentIndex).firstOrNull { candidate ->
                items[candidate].bvid.isNotBlank() && items[candidate].bvid !in seasonBvids
            } ?: -1
        } else -1
    }

    private fun hasNextInPlaylist(
        loopAtEnd: Boolean,
        skipSeasonBvids: Boolean = false,
    ): Boolean {
        val items = PlaylistManager.playlist.value
        if (items.isEmpty()) return false

        val currentIndex = resolveCurrentPlaylistIndex(items)
        val info = (_uiState.value as? VideoPlaybackUiState.Success)?.info
        return resolveNextPlaylistIndexForContinuation(
            items = items,
            currentIndex = currentIndex,
            info = info,
            loopAtEnd = loopAtEnd,
            skipSeasonBvids = skipSeasonBvids,
        ) >= 0
    }

    private fun playNextFromPlaylist(
        loopAtEnd: Boolean,
        ignoreSavedProgress: Boolean = false,
        autoPlay: Boolean = true,
        skipSeasonBvids: Boolean = false,
    ): Boolean {
        val items = PlaylistManager.playlist.value
        if (items.isEmpty()) return false

        val currentIndex = resolveCurrentPlaylistIndex(items)
        val info = (_uiState.value as? VideoPlaybackUiState.Success)?.info
        val nextIndex = resolveNextPlaylistIndexForContinuation(
            items = items,
            currentIndex = currentIndex,
            info = info,
            loopAtEnd = loopAtEnd,
            skipSeasonBvids = skipSeasonBvids,
        )
        if (nextIndex !in items.indices) return false

        val target = PlaylistManager.playAt(nextIndex) ?: return false
        markInPageInitiatedPlayback(target.bvid, target.cid, target.cover)
        loadVideo(
            target.bvid,
            cid = target.cid,
            autoPlay = autoPlay,
            ignoreSavedProgress = ignoreSavedProgress
        )
        return true
    }

    private fun hasPreviousInPlaylist(): Boolean {
        val items = PlaylistManager.playlist.value
        if (items.isEmpty()) return false

        val currentIndex = resolveCurrentPlaylistIndex(items)
        return currentIndex > 0
    }

    private fun playPreviousFromPlaylist(ignoreSavedProgress: Boolean = false): Boolean {
        val items = PlaylistManager.playlist.value
        if (items.isEmpty()) return false

        val currentIndex = resolveCurrentPlaylistIndex(items)
        val previousIndex = currentIndex - 1
        if (previousIndex !in items.indices) return false

        val target = PlaylistManager.playAt(previousIndex) ?: return false
        markInPageInitiatedPlayback(target.bvid, target.cid, target.cover, forward = false)
        loadVideo(
            target.bvid,
            cid = target.cid,
            autoPlay = true,
            ignoreSavedProgress = ignoreSavedProgress
        )
        return true
    }

    private fun resolveCurrentNextAvailability(): Triple<Boolean, Boolean, Boolean> {
        val current = _uiState.value as? VideoPlaybackUiState.Success
        val blocksSeason = shouldExternalPlaylistBlockSeason(
            isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
            externalPlaylistSource = PlaylistManager.externalPlaylistSource.value
        )
        val hasNextPage = current?.info?.let {
            com.android.purebilibili.feature.video.playback.next.resolvePageWatchTarget(it)
        } != null
        val hasNextSeasonEpisode = !hasNextPage && !blocksSeason && current?.info?.let {
            com.android.purebilibili.feature.video.playback.next.resolveSeasonWatchTarget(it)
        } != null

        return Triple(hasNextPage, hasNextSeasonEpisode, hasNextInPlaylist(loopAtEnd = false))
    }

    private fun resolveCurrentPreviousAvailability(): Triple<Boolean, Boolean, Boolean> {
        val current = _uiState.value as? VideoPlaybackUiState.Success
        val blocksSeason = shouldExternalPlaylistBlockSeason(
            isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
            externalPlaylistSource = PlaylistManager.externalPlaylistSource.value
        )
        val hasPreviousPage = current?.info?.let {
            com.android.purebilibili.feature.video.playback.next.resolvePageWatchTarget(it, forward = false)
        } != null
        val hasPreviousSeasonEpisode = !hasPreviousPage && !blocksSeason && current?.info?.let {
            com.android.purebilibili.feature.video.playback.next.resolveSeasonWatchTarget(it, forward = false)
        } != null

        return Triple(hasPreviousPage, hasPreviousSeasonEpisode, hasPreviousInPlaylist())
    }

    internal fun playNextInOrder(
        ignoreSavedProgress: Boolean = false,
        autoPlay: Boolean = true,
        loopAtEnd: Boolean = false,
    ): Boolean {
        val info = (_uiState.value as? VideoPlaybackUiState.Success)?.info ?: return false
        val external = PlaylistManager.isExternalPlaylist.value
        val externalSource = PlaylistManager.externalPlaylistSource.value
        val blocksSeason = shouldExternalPlaylistBlockSeason(external, externalSource)
        val inSeason = !blocksSeason && info.isSeasonEpisode()
        val continueSpaceAfterSeason = inSeason &&
            external &&
            externalSource == ExternalPlaylistSource.SPACE &&
            appContext?.let { SettingsManager.getSpaceCollectionContinueToUploadsSync(it) } == true
        val target = if (inSeason) {
            resolveCollectionNextWatch(info, loopAtEnd = loopAtEnd, respectSeasonDisplayOrder = false)
        } else {
            resolvePageWatchTarget(info)
        }
        return when (resolvePlayInOrderNextSource(
            isExternalPlaylist = external,
            externalPlaylistSource = externalSource,
            hasNextPage = target?.pageIndex != null,
            hasNextSeasonEpisode = target != null && target.pageIndex == null,
            hasNextPlaylistItem = (!inSeason || continueSpaceAfterSeason) &&
                hasNextInPlaylist(loopAtEnd = loopAtEnd, skipSeasonBvids = continueSpaceAfterSeason),
        )) {
            PlayInOrderNextSource.PAGE_OR_SEASON ->
                playPageOrSeasonTarget(requireNotNull(target), ignoreSavedProgress, autoPlay)
            PlayInOrderNextSource.PLAYLIST ->
                playNextFromPlaylist(
                    loopAtEnd = loopAtEnd,
                    ignoreSavedProgress = ignoreSavedProgress,
                    autoPlay = autoPlay,
                    skipSeasonBvids = continueSpaceAfterSeason,
                )
            PlayInOrderNextSource.NONE -> false
        }
    }

    private fun playNextPageOrSeason(
        ignoreSavedProgress: Boolean = false,
        autoPlay: Boolean = true,
    ): Boolean {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return false
        val blocksSeason = shouldExternalPlaylistBlockSeason(
            isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
            externalPlaylistSource = PlaylistManager.externalPlaylistSource.value
        )
        val target = if (blocksSeason) {
            resolvePageWatchTarget(current.info)
        } else {
            resolveCollectionNextWatch(current.info)
        }
        return target?.let { playPageOrSeasonTarget(it, ignoreSavedProgress, autoPlay) } ?: false
    }

    private fun playPageOrSeasonTarget(
        target: NextWatchSuggestion,
        ignoreSavedProgress: Boolean,
        autoPlay: Boolean,
    ): Boolean {
        if (target.pageIndex != null) {
            switchPageWithIntent(target.pageIndex, PlaybackSwitchKind.Forward, ignoreSavedProgress, autoPlay)
        } else {
            markInPageInitiatedPlayback(target.bvid, target.cid, target.cover)
            loadVideo(target.bvid, cid = target.cid, autoPlay = autoPlay, ignoreSavedProgress = ignoreSavedProgress)
        }
        return true
    }

    private fun playPreviousInOrder(ignoreSavedProgress: Boolean = false): Boolean {
        val (hasPreviousPage, hasPreviousSeasonEpisode, hasPreviousPlaylistItem) =
            resolveCurrentPreviousAvailability()
        return when (
            resolvePlayInOrderPreviousSource(
                isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
                externalPlaylistSource = PlaylistManager.externalPlaylistSource.value,
                hasPreviousPage = hasPreviousPage,
                hasPreviousSeasonEpisode = hasPreviousSeasonEpisode,
                hasPreviousPlaylistItem = hasPreviousPlaylistItem
            )
        ) {
            PlayInOrderNextSource.PAGE_OR_SEASON ->
                playPreviousPageOrSeason(ignoreSavedProgress = ignoreSavedProgress)
            PlayInOrderNextSource.PLAYLIST ->
                playPreviousFromPlaylist(ignoreSavedProgress = ignoreSavedProgress)
            PlayInOrderNextSource.NONE -> false
        }
    }

    private fun playPreviousPageOrSeason(ignoreSavedProgress: Boolean = false): Boolean {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return false
        val blocksSeason = shouldExternalPlaylistBlockSeason(
            isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
            externalPlaylistSource = PlaylistManager.externalPlaylistSource.value
        )
        val target = com.android.purebilibili.feature.video.playback.next.resolvePageWatchTarget(current.info, forward = false)
            ?: if (!blocksSeason) {
                com.android.purebilibili.feature.video.playback.next.resolveSeasonWatchTarget(current.info, forward = false)
            } else null
        if (target == null) return false
        if (target.pageIndex != null) {
            switchPageWithIntent(target.pageIndex, PlaybackSwitchKind.Backward, ignoreSavedProgress)
        } else {
            markInPageInitiatedPlayback(target.bvid, target.cid, target.cover, forward = false)
            loadVideo(target.bvid, cid = target.cid, autoPlay = true, ignoreSavedProgress = ignoreSavedProgress)
        }
        return true
    }

    private inline fun executePlaybackNavigationTargets(
        targets: List<PlaybackNavigationTarget>,
        playPageOrSeason: () -> Boolean,
        playPlaylist: () -> Boolean,
        playDirectQueue: () -> Boolean
    ): Boolean {
        targets.forEach { target ->
            val handled = when (target) {
                PlaybackNavigationTarget.PAGE_OR_SEASON -> playPageOrSeason()
                PlaybackNavigationTarget.PLAYLIST -> playPlaylist()
                PlaybackNavigationTarget.DIRECT_QUEUE -> playDirectQueue()
            }
            if (handled) {
                return true
            }
        }
        return false
    }

    private fun hasNextPageOrRecommended(): Boolean {
        val (hasNextPage, hasNextSeasonEpisode, hasNextPlaylistItem) = resolveCurrentNextAvailability()
        val blocksSeason = shouldExternalPlaylistBlockSeason(
            isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
            externalPlaylistSource = PlaylistManager.externalPlaylistSource.value
        )
        return hasNextPage || (!blocksSeason && hasNextSeasonEpisode) || hasNextPlaylistItem
    }

    private fun hasPreviousPageOrRecommended(): Boolean {
        val (hasPreviousPage, hasPreviousSeasonEpisode, hasPreviousPlaylistItem) =
            resolveCurrentPreviousAvailability()
        val blocksSeason = shouldExternalPlaylistBlockSeason(
            isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
            externalPlaylistSource = PlaylistManager.externalPlaylistSource.value
        )
        return hasPreviousPage || (!blocksSeason && hasPreviousSeasonEpisode) || hasPreviousPlaylistItem
    }

    /**
     * 🎵 [新增] 优先播放下一个分P，如果没有分P则检查合集，最后播放推荐视频
     * 用于分集视频（如音乐合集）的连续播放
     * 优先级: 分P > 合集下一集 > 推荐视频
     */
    fun playNextPageOrRecommended(ignoreSavedProgress: Boolean = false, autoPlay: Boolean = true): Boolean {
        val nextStrategy = resolveAudioNextPlaybackStrategy(
            isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
            externalPlaylistSource = PlaylistManager.externalPlaylistSource.value
        )
        if (nextStrategy == AudioNextPlaybackStrategy.PLAY_EXTERNAL_PLAYLIST) {
            Logger.d(
                "PlayerVM",
                "🔒 外部播放队列模式：下一首按队列播放 source=${PlaylistManager.externalPlaylistSource.value}"
            )
        }
        val (hasNextPage, hasNextSeasonEpisode, hasNextPlaylistItem) = resolveCurrentNextAvailability()
        return executePlaybackNavigationTargets(
            targets = resolvePlaybackNavigationTargets(
                strategy = nextStrategy,
                hasPageTarget = hasNextPage,
                hasSeasonTarget = hasNextSeasonEpisode,
                hasPlaylistTarget = hasNextPlaylistItem
            ),
            playPageOrSeason = {
                playNextPageOrSeason(ignoreSavedProgress = ignoreSavedProgress, autoPlay = autoPlay)
            },
            playPlaylist = {
                playNextFromPlaylist(
                    loopAtEnd = false,
                    autoPlay = autoPlay,
                    ignoreSavedProgress = ignoreSavedProgress
                )
            },
            playDirectQueue = {
                Logger.d("PlayerVM", "🎵 播放推荐视频")
                playNextRecommended(ignoreSavedProgress = ignoreSavedProgress, autoPlay = autoPlay)
            }
        )
    }
    
    /**
     *  [新增] 播放上一个视频，优先分P/合集，最后回退到推荐队列
     */
    fun playPreviousPageOrRecommended(ignoreSavedProgress: Boolean = false): Boolean {
        if (shouldExternalPlaylistBlockSeason(
                isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
                externalPlaylistSource = PlaylistManager.externalPlaylistSource.value
            )
        ) {
            return playPreviousInOrder(ignoreSavedProgress = ignoreSavedProgress)
        }
        val previousStrategy = resolveAudioNextPlaybackStrategy(
            isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
            externalPlaylistSource = PlaylistManager.externalPlaylistSource.value
        )
        val (hasPreviousPage, hasPreviousSeasonEpisode, hasPreviousPlaylistItem) =
            resolveCurrentPreviousAvailability()
        return executePlaybackNavigationTargets(
            targets = resolvePlaybackNavigationTargets(
                strategy = previousStrategy,
                hasPageTarget = hasPreviousPage,
                hasSeasonTarget = hasPreviousSeasonEpisode,
                hasPlaylistTarget = hasPreviousPlaylistItem
            ),
            playPageOrSeason = {
                playPreviousPageOrSeason(ignoreSavedProgress = ignoreSavedProgress)
            },
            playPlaylist = {
                playPreviousFromPlaylist(ignoreSavedProgress = ignoreSavedProgress)
            },
            playDirectQueue = {
                playPreviousFromRecommendedQueue(ignoreSavedProgress = ignoreSavedProgress)
            }
        )
    }

    fun playPreviousRecommended(ignoreSavedProgress: Boolean = false): Boolean {
        return playPreviousPageOrRecommended(ignoreSavedProgress = ignoreSavedProgress)
    }

    fun playNextAudioModeTrack(ignoreSavedProgress: Boolean = false): Boolean =
        stepAudioModeTrack(forward = true, ignoreSavedProgress = ignoreSavedProgress)

    fun playPreviousAudioModeTrack(ignoreSavedProgress: Boolean = false): Boolean =
        stepAudioModeTrack(forward = false, ignoreSavedProgress = ignoreSavedProgress)

    private fun stepAudioModeTrack(
        forward: Boolean,
        ignoreSavedProgress: Boolean
    ): Boolean {
        val currentInfo = (_uiState.value as? VideoPlaybackUiState.Success)?.info
        val shouldCheckPartFirst = currentInfo != null &&
            !(forward && PlaylistManager.hasQueuedNext) &&
            PlaylistManager.playMode.value != PlayMode.REPEAT_ONE &&
            PlaylistManager.playMode.value != PlayMode.SHUFFLE &&
            !PlaylistManager.shuffleEnabled.value
        if (shouldCheckPartFirst && currentInfo != null) {
            val pageTarget = resolvePageWatchTarget(currentInfo, forward = forward)
            if (pageTarget?.pageIndex != null) {
                switchPage(pageTarget.pageIndex, ignoreSavedProgress = ignoreSavedProgress, autoPlay = true)
                return true
            }
        }
        return playAudioModePlaylistItem(
            item = if (forward) PlaylistManager.playNext() else PlaylistManager.playPrevious(),
            emptyMessage = if (forward) w10bStr(R.string.w10b_playlist_ended, "播放列表结束") else w10bStr(R.string.w10b_no_prev_video, "没有上一个视频"),
            ignoreSavedProgress = ignoreSavedProgress
        )
    }

    private fun handleAudioModePlaybackEnded(ignoreSavedProgress: Boolean): Boolean {
        if (PlaylistManager.playMode.value == PlayMode.REPEAT_ONE && !PlaylistManager.hasQueuedNext) {
            exoPlayer?.seekTo(0)
            exoPlayer?.playWhenReady = true
            exoPlayer?.play()
            return exoPlayer != null
        }
        return playNextAudioModeTrack(ignoreSavedProgress = ignoreSavedProgress)
    }

    private fun playAudioModePlaylistItem(
        item: PlaylistItem?,
        emptyMessage: String,
        ignoreSavedProgress: Boolean
    ): Boolean {
        if (item == null) {
            toast(emptyMessage)
            return false
        }
        val currentInfo = (_uiState.value as? VideoPlaybackUiState.Success)?.info
        if (currentInfo != null && item.bvid == currentInfo.bvid && item.cid > 0L && item.cid != currentInfo.cid) {
            val pageIndex = currentInfo.pages.indexOfFirst { it.cid == item.cid }
            if (pageIndex >= 0) {
                switchPage(pageIndex, ignoreSavedProgress = ignoreSavedProgress, autoPlay = true)
                return true
            }
        }
        viewModelScope.launch {
            toast(w10bStr(R.string.w10b_now_playing_fmt, "正在播放: ${item.title}", item.title))
        }
        markInPageInitiatedPlayback(item.bvid, item.cid, item.cover)
        loadVideo(
            bvid = item.bvid,
            cid = item.cid,
            autoPlay = true,
            ignoreSavedProgress = ignoreSavedProgress
        )
        return true
    }

    private fun playPreviousFromRecommendedQueue(ignoreSavedProgress: Boolean = false): Boolean {
        val prevItem = PlaylistManager.playPrevious()

        if (prevItem != null) {
            viewModelScope.launch {
                toast(w10bStr(R.string.w10b_now_playing_fmt, "正在播放: ${prevItem.title}", prevItem.title))
            }
            markInPageInitiatedPlayback(prevItem.bvid, prevItem.cid, prevItem.cover, forward = false)
            loadVideo(
                prevItem.bvid,
                cid = prevItem.cid,
                autoPlay = true,
                ignoreSavedProgress = ignoreSavedProgress
            )
            return true
        }

        toast(w10bStr(R.string.w10b_no_prev_video, "没有上一个视频"))
        return false
    }
    
    fun reloadVideo() {
        val bvid = currentBvid.takeIf { it.isNotBlank() } ?: return
        val current = _uiState.value
        val retryingMediaSource = (current is VideoPlaybackUiState.Success && current.mediaSourceFailed) ||
            (current is VideoPlaybackUiState.Error && current.mediaSourceRefreshFailed)
        refreshedPlaybackSource = null
        val currentPos = exoPlayer?.currentPosition ?: 0L

        // 💾 [修复] 在清除状态前明确保存进度，防止 loadVideo 读取到 0
        if (currentPos > 0) {
            saveCurrentPosition()
        }

        Logger.d("PlayerVM", "🔄 Reloading video (forced)...")
        // 设置标志位，确保 loadVideo 不会跳过
        loadVideo(
            bvid, force = true, autoPlay = true, cid = currentCid,
            fallbackResumePositionMs = currentPos.coerceAtLeast(0L),
            refreshingMediaSource = retryingMediaSource,
        )
    }

    fun retryAiSummary() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        if (current.aiSummary != null) return
        loadAiSummary(
            bvid = current.info.bvid,
            cid = current.info.cid,
            upMid = current.info.owner.mid
        )
    }
    
    private var hasAppliedLinkStartPosition = false

    private fun loadLocalAudioTrack(
        trackId: String,
        force: Boolean,
        autoPlay: Boolean?,
        ignoreSavedProgress: Boolean,
        fallbackResumePositionMs: Long,
    ) {
        cancelSleepAfterCurrentForSwitch(trackId, 0L)
        bootstrapContextIfNeeded()
        val context = appContext ?: com.android.purebilibili.core.network.NetworkModule.appContext
        val player = exoPlayer
        val currentSuccess = _uiState.value as? VideoPlaybackUiState.Success
        val miniPlayerManager = context?.let { MiniPlayerManager.getInstance(it) }
        val isPlayerHealthy = player != null &&
            player.playbackState in listOf(Player.STATE_READY, Player.STATE_BUFFERING) &&
            player.playerError == null
        val reuseActiveLocalPlayback = shouldReuseActiveLocalAudioPlayback(
            trackId = trackId,
            force = force,
            ignoreSavedProgress = ignoreSavedProgress,
            isPlayerHealthy = isPlayerHealthy,
            currentBvid = currentBvid,
            uiBvid = currentSuccess?.info?.bvid,
            miniPlayerBvid = miniPlayerManager?.currentBvid,
            miniPlayerActive = miniPlayerManager?.isActive == true,
            isRemoteBackgroundAudioActive = miniPlayerManager?.isRemoteAudioActive == true,
        )
        if (reuseActiveLocalPlayback && currentSuccess != null && currentSuccess.info.bvid == trackId &&
            currentBvid == trackId && player != null
        ) {
            val shouldAutoPlay = autoPlay ?: (player.playWhenReady || player.isPlaying)
            com.android.purebilibili.core.player.PlayerVolumeController.applyPreferredVolume(player)
            if (shouldAutoPlay && !player.isPlaying) player.play() else if (!shouldAutoPlay) player.pause()
            return
        }

        if (currentBvid.isNotEmpty() && currentBvid != trackId) {
            flushPlaybackHeartbeatSnapshot(reason = "switch_video")
            recordCreatorWatchProgressSnapshot()
            saveCurrentPosition()
        }
        if (currentBvid != trackId && !reuseActiveLocalPlayback) {
            haltPlaybackForPendingMediaSwitch()
        }

        playbackRecoveryGeneration++
        playbackSourceRecoveryJob?.cancel()
        pageSwitchJob?.cancel()
        pageSwitchJob = null
        pendingPageSwitchCid = null
        aiSummaryJob?.cancel()
        videoshotJob?.cancel()
        videoNoteJob?.cancel()
        relatedLoadJob?.cancel()
        relatedLoadJob = null
        cancelRelatedPreload()
        playerInfoJob?.cancel()
        activeLoadJob?.cancel()

        val playbackRequest = PlaybackRequest.create(
            bvid = trackId,
            aid = 0L,
            cid = 0L,
            force = force,
            autoPlay = autoPlay,
            ignoreSavedProgress = ignoreSavedProgress,
        )
        val requestContext = playbackSessionStore.beginLoadRequest(playbackRequest)
        val requestToken = requestContext.requestToken
        currentBvid = trackId
        currentCid = 0L
        _detailState.update { details ->
            details.forNewRequest(
                bvid = trackId,
                cid = 0L,
                token = requestToken,
                playbackState = _uiState.value,
            )
        }

        activeLoadJob = viewModelScope.launch {
            _uiState.value = VideoPlaybackUiState.Loading.Initial
            val queueMatch = com.android.purebilibili.feature.video.player.PlaylistManager.playlist.value
                .firstOrNull { it.bvid == trackId }
            val storedTrack = context?.let {
                com.android.purebilibili.feature.audio.local.LocalAudioRepository.getTrackById(it, trackId)
            }
            if (currentLoadRequestToken != requestToken) return@launch

            val contentUri = storedTrack?.contentUri?.takeIf { it.isNotBlank() }
                ?: queueMatch?.localAudioUri?.takeIf { it.isNotBlank() }
                ?: ""
            val readable = context != null && contentUri.isNotBlank() &&
                com.android.purebilibili.feature.audio.local.LocalAudioRepository.isUriReadable(context, contentUri)
            if (currentLoadRequestToken != requestToken) return@launch

            if (!readable) {
                val msg = context?.getString(R.string.local_audio_file_unreadable)
                    ?: "本地音频文件无法读取，可能已被移动、删除或权限已失效"
                _uiState.value = VideoPlaybackUiState.Error(
                    error = com.android.purebilibili.data.model.VideoLoadError.UnknownError(IllegalStateException(msg)),
                    canRetry = true,
                )
                return@launch
            }

            val title = storedTrack?.title?.ifBlank { null }
                ?: queueMatch?.title?.ifBlank { null }
                ?: trackId
            val artist = storedTrack?.artist?.ifBlank { null }
                ?: queueMatch?.owner.orEmpty()
            val album = storedTrack?.album?.ifBlank { null }
                ?: queueMatch?.localAlbum.orEmpty()
            val durationMs = storedTrack?.durationMs?.takeIf { it > 0L }
                ?: (queueMatch?.duration?.times(1_000L) ?: 0L)
            val coverUri = storedTrack?.displayCoverModel
                ?: queueMatch?.cover?.takeIf { it.isNotBlank() }
                ?: com.android.purebilibili.core.store.buildLocalAudioCoverUri(trackId)
            val formatLabel = storedTrack?.formatLabel.orEmpty()
            val desc = com.android.purebilibili.feature.audio.local.formatLocalAudioSubtitle(
                artist = artist,
                album = album,
                formatLabel = formatLabel,
                durationMs = durationMs,
                unknownArtistLabel = context.getString(R.string.local_audio_unknown_artist),
            )
            val syntheticInfo = ViewInfo(
                bvid = trackId,
                aid = 0L,
                cid = 0L,
                title = title,
                desc = desc,
                pic = coverUri,
                owner = Owner(mid = 0L, name = artist, face = ""),
            )
            val activePlayer = exoPlayer
            val stillReusingActiveLocalPlayback = reuseActiveLocalPlayback &&
                activePlayer != null &&
                activePlayer.playbackState in listOf(Player.STATE_READY, Player.STATE_BUFFERING) &&
                activePlayer.playerError == null &&
                miniPlayerManager?.isActive == true &&
                miniPlayerManager.currentBvid == trackId &&
                !miniPlayerManager.isRemoteAudioActive
            val cachedPosition = if (ignoreSavedProgress) 0L else playbackUseCase.getCachedPosition(trackId, 0L)
            val startPos = if (stillReusingActiveLocalPlayback && activePlayer != null) {
                activePlayer.currentPosition.coerceAtLeast(0L)
            } else if (ignoreSavedProgress) {
                0L
            } else {
                fallbackResumePositionMs.takeIf { it > 0L } ?: cachedPosition.coerceAtLeast(0L)
            }
            val shouldAutoPlay = autoPlay ?: true
            val successState = VideoPlaybackUiState.Success(
                info = syntheticInfo,
                playUrl = contentUri,
                audioUrl = null,
                startPosition = startPos,
                videoDurationMs = durationMs,
            )
            relatedPlaybackPreparedToken = requestToken
            _detailState.update { state ->
                if (state.requestToken == requestToken) state.copy(info = syntheticInfo) else state
            }
            publishSubjectSnapshot(successState)
            _uiState.value = successState
            if (activePlayer != null) {
                PlayerHistorySessions.forPlayer(activePlayer).bindMedia(trackId, 0L, preserveStarted = true)
            }
            if (stillReusingActiveLocalPlayback && activePlayer != null) {
                com.android.purebilibili.core.player.PlayerVolumeController.applyPreferredVolume(activePlayer)
                val keepPlaying = autoPlay ?: (activePlayer.playWhenReady || activePlayer.isPlaying)
                if (keepPlaying && !activePlayer.isPlaying) {
                    activePlayer.play()
                }
            } else {
                playbackUseCase.playVideo(
                    url = contentUri,
                    seekTo = startPos,
                    playWhenReady = shouldAutoPlay,
                )
            }
        }
        keepServiceForPlaybackContinuation(activeLoadJob)
    }

    // [修复] 添加 aid 参数支持，用于移动端推荐流（可能只返回 aid）
    // [Added] autoPlay override: null = use settings, true/false = force
    fun loadVideo(
        bvid: String,
        aid: Long = 0,
        force: Boolean = false,
        autoPlay: Boolean? = null,
        ignoreSavedProgress: Boolean = false,
        audioLang: String? = null,
        videoCodecOverride: String? = null,
        cid: Long = 0L,
        fallbackResumePositionMs: Long = 0L,
        linkStartPositionMs: Long? = null,
        refreshingMediaSource: Boolean = false,
        entryClickNs: Long? = null,
        allowResumeSuggestion: Boolean = false,
    ) {
        if (bvid.isBlank()) return
        if (com.android.purebilibili.core.store.isLocalAudioId(bvid)) {
            loadLocalAudioTrack(
                trackId = bvid,
                force = force,
                autoPlay = autoPlay,
                ignoreSavedProgress = ignoreSavedProgress,
                fallbackResumePositionMs = fallbackResumePositionMs,
            )
            return
        }
        // 详情恢复和转场解锁可能再次加载同一媒体，链接定位只消费一次。
        val explicitStartPosition = linkStartPositionMs.takeUnless { hasAppliedLinkStartPosition }
        cancelSleepAfterCurrentForSwitch(bvid, cid)
        if (bvid != currentBvid || (cid > 0L && cid != currentCid)) {
            cancelPlaybackStallRecovery()
            playbackStallRecoveryFirstFrameRendered = false
            playbackStallRecoveryMediaKey = "$bvid:$cid"
            attemptedPlaybackStallRecoveryCdnIndexes.clear()
        }
        val playbackRequest = PlaybackRequest.create(
            bvid = bvid,
            aid = aid,
            cid = cid,
            force = force,
            autoPlay = autoPlay,
            ignoreSavedProgress = ignoreSavedProgress || explicitStartPosition != null,
            audioLang = audioLang,
            videoCodecOverride = videoCodecOverride,
            allowResumeSuggestion = allowResumeSuggestion,
        )
        loadVideoAttempt(
            playbackRequest, explicitStartPosition, ignoreSavedProgress, fallbackResumePositionMs,
            refreshingMediaSource, entryClickNs, retriedScopeChange = false,
        )
    }

    private fun loadVideoAttempt(
        playbackRequest: PlaybackRequest,
        explicitStartPosition: Long?,
        ignoreSavedProgress: Boolean,
        fallbackResumePositionMs: Long,
        refreshingMediaSource: Boolean,
        entryClickNs: Long?,
        retriedScopeChange: Boolean,
    ) {
        playbackCoordinator.dismissResumeSuggestion()
        bootstrapContextIfNeeded()
        Logger.d(
            "PlayerVM",
            "SUB_DBG loadVideo start: request=${playbackRequest.bvid}/${playbackRequest.cid}, aid=${playbackRequest.aid}, force=${playbackRequest.force}, current=$currentBvid/$currentCid, ui=${(_uiState.value as? VideoPlaybackUiState.Success)?.info?.bvid}/${(_uiState.value as? VideoPlaybackUiState.Success)?.info?.cid}"
        )
        
        //  防止重复加载：只有在正在加载同一视频时才跳过 (且语言未改变)
        val resolvedLoadingCid = _detailState.value.info
            ?.takeIf { it.bvid == playbackRequest.bvid }?.cid ?: 0L
        if (playbackSessionState.currentRequest?.matchesInFlight(playbackRequest, resolvedLoadingCid) == true &&
            activeLoadJob?.isActive == true
        ) {
            playbackRequest.autoPlay?.let { activeLoadAutoPlay = it }
            Logger.d("PlayerVM", " Already loading ${playbackRequest.bvid}, skip")
            return
        }
        //  [修复] 更智能的重复检测：只有播放器真正在播放同一视频时才跳过
        // 如果播放器已停止、出错或处于空闲状态，应该重新加载
        val player = exoPlayer
        val isPlayerHealthy = player != null && 
            player.playbackState in listOf(Player.STATE_READY, Player.STATE_BUFFERING) &&
            player.playerError == null // 没有播放错误
        
        val currentSuccess = _uiState.value as? VideoPlaybackUiState.Success
        val miniPlayerManager = appContext?.let { MiniPlayerManager.getInstance(it) }
        val isSamePlaybackRequest = shouldTreatAsSamePlaybackRequest(
            requestBvid = playbackRequest.bvid,
            requestCid = playbackRequest.cid,
            currentBvid = currentBvid,
            currentCid = currentCid,
            uiBvid = currentSuccess?.info?.bvid,
            uiCid = currentSuccess?.info?.cid ?: 0L,
            miniPlayerBvid = miniPlayerManager?.currentBvid,
            miniPlayerCid = miniPlayerManager?.currentCid ?: 0L,
            miniPlayerActive = miniPlayerManager?.isActive == true,
            allowUnknownCidForActiveMiniPlayer = player != null && miniPlayerManager?.player === player,
        )
        Logger.d(
            "PlayerVM",
            "SUB_DBG same-playback check: request=${playbackRequest.bvid}/${playbackRequest.cid}, current=$currentBvid/$currentCid, mini=${miniPlayerManager?.currentBvid}/${miniPlayerManager?.currentCid}, miniActive=${miniPlayerManager?.isActive == true}, result=$isSamePlaybackRequest"
        )
        
        // 🎯 [关键修复] 即使 currentBvid 为空（新 ViewModel），如果播放器已经在播放这个视频，也不要重新加载
        // 这种情况发生在 Notification -> MainActivity (New Activity/VM) -> VideoDetailScreen -> reuse attached player
        val isPlayerPlayingSameVideo = isPlayerHealthy && isSamePlaybackRequest
        val isUiLoaded = currentSuccess != null &&
            currentSuccess.info.bvid == playbackRequest.bvid &&
            (playbackRequest.cid <= 0L || currentSuccess.info.cid == playbackRequest.cid)

        val keepLoadedUi = currentSuccess != null &&
            shouldKeepLoadedVideoDetailUiWithoutSkeletonReload(
                force = playbackRequest.force,
                requestBvid = playbackRequest.bvid,
                requestCid = playbackRequest.cid,
                requestAudioLang = playbackRequest.audioLang,
                ignoreSavedProgress = playbackRequest.ignoreSavedProgress,
                videoCodecOverride = playbackRequest.videoCodecOverride,
                loadedBvid = currentSuccess.info.bvid,
                loadedCid = currentSuccess.info.cid,
                loadedAudioLang = currentSuccess.currentAudioLang,
                loadedDirectPlayUrlAvailable = currentSuccess.playUrl.isNotBlank(),
                loadedAdaptiveDashSourceAvailable = currentSuccess.adaptiveDashSource != null,
            )
        Logger.d(
            "VideoReturnTrace",
            "加载视频请求：request=${playbackRequest.bvid}/${playbackRequest.cid}, " +
                "loaded=${currentSuccess?.info?.bvid}/${currentSuccess?.info?.cid}, " +
                "复用已加载界面=$keepLoadedUi, 已绑定播放器=${player != null}"
        )

        if (keepLoadedUi) {
            if (currentSuccess.relatedLoadState == VideoPlaybackUiState.RelatedLoadState.LOADING &&
                relatedLoadJob?.isActive != true
            ) {
                _detailState.update { it.copy(requestToken = currentLoadRequestToken) }
                loadRelatedVideosForRequest(currentSuccess.info.bvid, currentLoadRequestToken)
            }
            Logger.d("VideoReturnTrace", "复用已加载的视频界面：bvid=${playbackRequest.bvid}")
            // 小横条可能缓存了标签请求完成前的详情；快速恢复不会执行完整的后加载计划。
            if (currentSuccess.videoTags.isEmpty()) {
                loadVideoTags(playbackRequest.bvid)
            }
            currentBvid = playbackRequest.bvid
            if (currentCid <= 0L && currentSuccess.info.cid > 0L) {
                currentCid = currentSuccess.info.cid
            } else if (currentSuccess.info.cid > 0L) {
                currentCid = currentSuccess.info.cid
            }
            if (player != null) {
                val shouldSoftRestorePlayer =
                    shouldRestoreAttachedPlayerFromLoadedUi(
                        force = playbackRequest.force,
                        requestBvid = playbackRequest.bvid,
                        requestCid = playbackRequest.cid,
                        requestAudioLang = playbackRequest.audioLang,
                        ignoreSavedProgress = playbackRequest.ignoreSavedProgress,
                        videoCodecOverride = playbackRequest.videoCodecOverride,
                        loadedBvid = currentSuccess.info.bvid,
                        loadedCid = currentSuccess.info.cid,
                        loadedAudioLang = currentSuccess.currentAudioLang,
                        loadedDirectPlayUrlAvailable = currentSuccess.playUrl.isNotBlank(),
                        loadedAdaptiveDashSourceAvailable = currentSuccess.adaptiveDashSource != null,
                        attachedPlayerMediaItemCount = player.mediaItemCount,
                    ) ||
                        // 已有 media 但会话不健康（从子详情返回常见）：仍保留 Success UI，只重绑播放器
                        !isPlayerHealthy ||
                        !isPlayerPlayingSameVideo

                if (shouldSoftRestorePlayer) {
                    val restorePositionMs = resolveRestoredPlaybackPositionMs(
                        cachedPositionMs = playbackUseCase.getCachedPosition(currentBvid, currentCid),
                        videoDurationMs = currentSuccess.videoDurationMs,
                    )
                    val shouldAutoPlay = playbackRequest.autoPlay ?: appContext?.let {
                        com.android.purebilibili.core.store.SettingsManager.getClickToPlaySync(it)
                    } ?: true
                    relatedPlaybackPreparedToken = currentLoadRequestToken
                    playResolvedPlayback(
                        videoUrl = currentSuccess.playUrl,
                        audioUrl = currentSuccess.audioUrl,
                        adaptiveDashSource = currentSuccess.adaptiveDashSource,
                        startPositionMs = restorePositionMs,
                        playWhenReady = shouldAutoPlay,
                    )
                    Logger.d(
                        "PlayerVM",
                        "Restored player for ${playbackRequest.bvid} keeping loaded detail UI (no skeleton)"
                    )
                } else {
                    relatedPlaybackPreparedToken = currentLoadRequestToken
                    com.android.purebilibili.core.player.PlayerVolumeController.applyPreferredVolume(player)
                    val shouldAutoPlay = playbackRequest.autoPlay ?: appContext?.let {
                        com.android.purebilibili.core.store.SettingsManager.getClickToPlaySync(it)
                    } ?: true
                    if (shouldAutoPlay && !player.isPlaying) {
                        player.play()
                    } else if (!shouldAutoPlay) {
                        player.pause()
                    }
                    Logger.d(
                        "PlayerVM",
                        "🎯 ${playbackRequest.bvid} UI already loaded and player healthy, skip reload autoPlay=$shouldAutoPlay"
                    )
                }
            } else {
                Logger.d(
                    "PlayerVM",
                    "Keep loaded detail UI for ${playbackRequest.bvid}; player not attached yet"
                )
            }
            restoreSponsorPlaybackState(currentSuccess)
            return
        }

        if (!playbackRequest.force && explicitStartPosition == null && isPlayerPlayingSameVideo && isUiLoaded) {
            Logger.d("PlayerVM", "🎯 ${playbackRequest.bvid} already playing healthy + UI loaded, skip reload")
            if (currentSuccess.videoTags.isEmpty()) {
                loadVideoTags(playbackRequest.bvid)
            }
            // 补全 ViewModel 状态：currentBvid 可能为空，需要同步
            if (currentBvid.isEmpty()) {
                currentBvid = playbackRequest.bvid
            }
            if (currentCid <= 0L && currentSuccess.info.cid > 0L) {
                currentCid = currentSuccess.info.cid
            }
            
            //  确保音量正常
            com.android.purebilibili.core.player.PlayerVolumeController.applyPreferredVolume(player)
            val shouldAutoPlay = playbackRequest.autoPlay ?: player.playWhenReady
            if (shouldAutoPlay && !player.isPlaying) {
                player.play()
            } else if (!shouldAutoPlay) {
                player.pause()
            }
            restoreSponsorPlaybackState(currentSuccess)
            return
        }

        // 仅真正开始整片加载时取代分 P 切换；CID 提交后的页面同步不能取消切换任务。
        if (!refreshingMediaSource) {
            resetNetworkRecoveryAttempts()
            _playbackRecoveryUpdate.value = null
        }
        playbackRecoveryGeneration++
        playbackSourceRecoveryJob?.cancel()
        val refreshedMedia = refreshedPlaybackSource
        if (refreshedMedia != null &&
            (refreshedMedia.first != playbackRequest.bvid ||
                (playbackRequest.cid > 0L && refreshedMedia.second != playbackRequest.cid))
        ) {
            refreshedPlaybackSource = null
        }
        pageSwitchJob?.cancel()
        pageSwitchJob = null
        pendingPageSwitchCid = null
        pageSwitchGeneration += 1L
        aiSummaryJob?.cancel()
        videoshotJob?.cancel()
        videoNoteJob?.cancel()

        // 如果播放器正在播放目标视频，但 UI 未加载（新 ViewModel），我们需要获取信息但跳过播放器重置
        val shouldSkipPlayerPrepare = !playbackRequest.force && explicitStartPosition == null && isPlayerPlayingSameVideo
        if (shouldSkipPlayerPrepare) {
            Logger.d("PlayerVM", "🎯 ${playbackRequest.bvid} already playing but UI missing (New VM). Fetching info, skipping player prepare.")
        }
        
        if (currentBvid.isNotEmpty() && currentBvid != playbackRequest.bvid) {
            flushPlaybackHeartbeatSnapshot(reason = "switch_video")
            recordCreatorWatchProgressSnapshot()
            saveCurrentPosition()
        }

        // 合集/页内换片：在异步 load 完成前立刻停掉旧音频，避免黑屏仍播上一集声音。
        if (
            shouldHaltPlaybackForPendingMediaSwitch(
                force = playbackRequest.force,
                skipPlayerPrepare = shouldSkipPlayerPrepare,
                requestBvid = playbackRequest.bvid,
                requestCid = playbackRequest.cid,
                currentBvid = currentBvid,
                currentCid = currentCid,
                uiBvid = currentSuccess?.info?.bvid,
                uiCid = currentSuccess?.info?.cid ?: 0L
            )
        ) {
            haltPlaybackForPendingMediaSwitch()
        }
        
        // 🛡️ [修复] 加载新视频时重置标志
        hasUserStartedPlayback = false
        
        val progressCid = playbackRequest.resolveProgressCid(
            currentBvid = currentBvid,
            currentCid = currentCid,
            uiBvid = currentSuccess?.info?.bvid,
            uiCid = currentSuccess?.info?.cid ?: 0L
        )
        Logger.d(
            "PlayerVM",
            "SUB_DBG loadVideo request resolved progressCid=$progressCid for request=${playbackRequest.bvid}/${playbackRequest.cid}"
        )
        val cachedPosition = playbackUseCase.getCachedPosition(playbackRequest.bvid, progressCid)
        val requestedStartPositionMs = explicitStartPosition ?: resolveRequestedStartPositionMs(
            cachedPositionMs = cachedPosition,
            fallbackResumePositionMs = fallbackResumePositionMs
        )
        clearInteractiveChoiceRuntime()
        creatorWatchProgress.reset(TodayWatchProfileStore.currentSession(), requestedStartPositionMs / 1000L)
        onlineCountRequest.value = null
        if (_playerAdvance.value?.bvid != playbackRequest.bvid) clearPlayerAdvance()
        val loadRequestContext = playbackSessionStore.beginLoadRequest(playbackRequest)
        val requestToken = loadRequestContext.requestToken
        val loadAccount = com.android.purebilibili.data.repository.videoPlaybackAccountScope()
        pendingPlaybackResumeNotice = null
        videoLoadTimeline.start(requestToken, entryClickNs)
        entryClickNs?.let {
            com.android.purebilibili.core.performance.PerformanceCapture.recordDataEvent("video_detail", "load_started", it)
        }
        relatedPlaybackPreparedToken = -1L
        playerInfoJob?.cancel()
        activeLoadJob?.cancel()
        activeLoadAutoPlay = playbackRequest.autoPlay
        val timerVersionAtLoadStart = exoPlayer?.let(PlayerBackgroundPlaybackSessions::timerPauseVersion) ?: 0L
        relatedLoadJob?.cancel()
        relatedLoadJob = null
        cancelRelatedPreload()
        if (playbackRequest.force && !retriedScopeChange) {
            VideoRepository.invalidateVideoLoadCaches(playbackRequest.bvid, playbackRequest.aid, playbackRequest.cid)
        }
        _detailState.update { details ->
            details.forNewRequest(
                bvid = playbackRequest.bvid,
                cid = playbackRequest.cid,
                token = requestToken,
                playbackState = _uiState.value
            )
        }
        val canStartDataLoad = PlaybackCooldownManager.getCooldownStatus(playbackRequest.bvid) is
            com.android.purebilibili.core.cooldown.CooldownStatus.Ready
        
        // 先登记任务再启动，缓存同步返回时也能准确识别当前请求。
        val loadJob = viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            if (!shouldApplyVideoLoadResult(
                    activeRequestToken = currentLoadRequestToken,
                    resultRequestToken = requestToken,
                    expectedBvid = playbackRequest.bvid,
                    currentBvid = currentBvid
                )
            ) {
                Logger.d("PlayerVM", "⏭️ Skip stale load request before start: bvid=${playbackRequest.bvid} token=$requestToken")
                return@launch
            }
            Logger.d("VideoReturnTrace", "显示首次加载状态：bvid=${playbackRequest.bvid}")
            _uiState.value = VideoPlaybackUiState.Loading.Initial
            val primaryLoad = coroutineContext[Job]
            val videoInfoDeferred = async {
                if (!canStartDataLoad) {
                    return@async Result.failure<ViewInfo>(IllegalStateException("Playback request is in cooldown"))
                }
                VideoRepository.getVideoInfoOnly(
                    bvid = playbackRequest.bvid,
                    aid = playbackRequest.aid,
                    requestedCid = playbackRequest.cid
                ).also { result ->
                    result.onSuccess { info ->
                        publishVideoDetailInfo(info, playbackRequest.bvid, requestToken, primaryLoad)
                    }
                }
            }
            if (canStartDataLoad && playbackRequest.bvid.startsWith("BV", ignoreCase = true)) {
                loadRelatedVideosForRequest(playbackRequest.bvid, requestToken, primaryLoad)
            }
            var provisionalCid = 0L
            var provisionalPlayer: ExoPlayer? = null
            var provisionalMediaItem: androidx.media3.common.MediaItem? = null
            var provisionalVideoUrl: String? = null
            var provisionalAudioUrl: String? = null
            var provisionalSource: AdaptiveDashPlaybackSource? = null
            var provisionalConfirmed = false
            val preparationGeneration = TokenManager.accountIdentity.value.generation
            val preparationAccount = loadAccount
            val playbackMid = VideoRepository.playbackAccount()?.mid
            
            try {
                val loadPreferences = appContext?.let {
                    readPlaybackLoadPreferences(it, exoPlayer?.audioSessionId ?: C.AUDIO_SESSION_ID_UNSET)
                }
                val isLoggedIn = com.android.purebilibili.data.repository.VideoRepository.isPlaybackLoggedIn()
                val storedQualityForWarning = loadPreferences?.storedQuality ?: 64
                val autoHighestQualityEnabledForLoad = loadPreferences?.autoHighestQuality ?: false
                val defaultQuality = loadPreferences?.let { preferences ->
                    // 首帧前只读取当前账号缓存；实际可用画质由取流结果决定。
                    val effectiveVip = VideoRepository.isPlaybackVip()
                    com.android.purebilibili.core.util.resolvePlaybackDefaultQualityId(
                        storedQuality = preferences.storedQuality,
                        autoHighestEnabled = preferences.autoHighestQuality,
                        isLoggedIn = isLoggedIn,
                        isVip = effectiveVip
                    )
                } ?: 64
                //  [新增] 获取音频/视频偏好
                val audioQualityPreference = loadPreferences?.routeAudioQuality ?: AUDIO_QUALITY_AUTO
                val settingsCodecPreference = loadPreferences?.videoCodec ?: HEVC_CODEC_KEY
                val sessionBlockedCodecs = playbackSessionStore.state.value.blockedVideoCodecs
                val videoCodecPreference = resolveEffectiveVideoCodecPreference(
                    requestCodecOverride = playbackRequest.videoCodecOverride,
                    settingsCodecPreference = settingsCodecPreference,
                    sessionBlockedCodecs = sessionBlockedCodecs
                )
                val settingsSecondCodecPreference = loadPreferences?.secondVideoCodec ?: AVC_CODEC_KEY
                val videoSecondCodecPreference = resolveEffectiveVideoSecondCodecPreference(
                    requestCodecOverride = playbackRequest.videoCodecOverride,
                    settingsSecondCodecPreference = settingsSecondCodecPreference
                )
                
                // [Added] Determine auto-play behavior
                // If autoPlay arg is present, use it. Otherwise reset to "Click to Play" setting
                val shouldAutoPlay = playbackRequest.autoPlay ?: loadPreferences?.clickToPlay ?: true
                
                Logger.d(
                    "VideoPlaybackViewModel",
                    "⏯️ AutoPlay Decision: arg=${playbackRequest.autoPlay}, setting=${shouldAutoPlay}, Final=$shouldAutoPlay, codec=$videoCodecPreference, blocked=$sessionBlockedCodecs"
                )
            
            // 📉 [省流量] 省流量模式逻辑：
            // - ALWAYS: 任何网络都限制 480P
            // - MOBILE_ONLY: 仅移动数据时限制 480P（WiFi不受限）
            val isOnMobileNetwork = loadPreferences?.isOnMobileNetwork ?: false
            val dataSaverMode = loadPreferences?.dataSaverMode
                ?: com.android.purebilibili.core.store.SettingsManager.DataSaverMode.MOBILE_ONLY
            
            //  判断是否应该限制画质
            val shouldLimitQuality = when (dataSaverMode) {
                com.android.purebilibili.core.store.SettingsManager.DataSaverMode.OFF -> false
                com.android.purebilibili.core.store.SettingsManager.DataSaverMode.ALWAYS -> true  // 任何网络都限制
                com.android.purebilibili.core.store.SettingsManager.DataSaverMode.MOBILE_ONLY -> isOnMobileNetwork  // 仅移动数据
            }
            
            var finalQuality = defaultQuality
            val dataSaverLimitedQuality = shouldLimitQuality && finalQuality > 32
            if (dataSaverLimitedQuality) {
                finalQuality = 32
                com.android.purebilibili.core.util.Logger.d("VideoPlaybackViewModel", "📉 省流量模式(${dataSaverMode.label}): 限制画质为480P")
            }
            
                val capabilityContext = appContext
                val loadQuality = finalQuality
                val playbackSpeed = exoPlayer?.playbackParameters?.speed ?: loadPreferences?.preferredPlaybackSpeed
                // 设备/显示能力仅在当前请求内共享，提前准备与正式选流使用同一份结果。
                val (isAv1Supported, isHdrSupported, isDolbyVisionSupported) = withContext(Dispatchers.Default) {
                    Triple(
                        resolveEffectiveAv1Support(
                            deviceSupportsAv1 = com.android.purebilibili.core.util.MediaUtils.isAv1SupportedForPlayback(capabilityContext),
                            sessionBlockedCodecs = sessionBlockedCodecs,
                        ),
                        com.android.purebilibili.core.util.MediaUtils.isHdrSupported(capabilityContext),
                        com.android.purebilibili.core.util.MediaUtils.isDolbyVisionSupported(capabilityContext),
                    )
                }
                val loadConfig = PlaybackLoadConfig(
                    defaultQuality = loadQuality,
                    audioQualityPreference = audioQualityPreference,
                    videoCodecPreference = videoCodecPreference,
                    videoSecondCodecPreference = videoSecondCodecPreference,
                    playWhenReady = shouldAutoPlay,
                    isAv1Supported = isAv1Supported,
                    isHdrSupported = isHdrSupported,
                    isDolbyVisionSupported = isDolbyVisionSupported,
                    onDataLoadStage = { stage ->
                        val timelineStage = when (stage) {
                            PlaybackDataLoadStage.PLAY_URL_READY -> VideoLoadStage.PLAY_URL_READY
                            PlaybackDataLoadStage.HISTORY_REQUEST_STARTED -> VideoLoadStage.HISTORY_REQUEST_STARTED
                            PlaybackDataLoadStage.HISTORY_REQUEST_FINISHED -> VideoLoadStage.HISTORY_REQUEST_FINISHED
                        }
                        logVideoLoadStage(timelineStage, requestToken)
                    },
                    // videoInfoDeferred publishes as soon as metadata arrives.
                    videoInfoLoader = { videoInfoDeferred.await() },
                    onPlaybackSelectionReady = { preparedCid, selection ->
                        // 仅当前请求可暂停准备，等待入场期间仍可能离页、切片或切账号。
                        if (!shouldSkipPlayerPrepare && !_isInAudioMode.value && preparedCid > 0L) {
                            withContext(Dispatchers.Main.immediate) provisional@{
                                playbackPreparationAllowed.first { it }
                                if (!playbackPreparationAllowed.value || shouldSkipPlayerPrepare ||
                                    _isInAudioMode.value || currentLoadRequestToken != requestToken ||
                                    preparationAccount != com.android.purebilibili.data.repository.videoPlaybackAccountScope()
                                ) return@provisional
                                val player = exoPlayer ?: return@provisional
                                val cdn = resolvePlaybackCdnCandidateSelection(
                                    videoUrl = selection.videoUrl, audioUrl = selection.audioUrl,
                                    quality = selection.actualQuality,
                                    cachedDashVideos = selection.cachedDashVideos,
                                    cachedDashAudios = selection.cachedDashAudios,
                                    adaptiveDashSource = selection.adaptiveDashSource,
                                )
                                provisionalCid = preparedCid
                                provisionalPlayer = player
                                provisionalVideoUrl = cdn.playUrl
                                provisionalAudioUrl = cdn.audioUrl
                                provisionalSource = cdn.adaptiveDashSource
                                playResolvedPlayback(cdn.playUrl, cdn.audioUrl, cdn.adaptiveDashSource,
                                    if (ignoreSavedProgress) 0L else requestedStartPositionMs,
                                    playWhenReady = false,
                                    cdnCacheKeysByUrl = cdn.cdnCacheKeysByUrl,
                                    mediaCid = preparedCid)
                                provisionalMediaItem = player.currentMediaItem
                                logVideoLoadStage(VideoLoadStage.PLAYER_PREBUFFER_REQUESTED, requestToken)
                            }
                        }
                    },
                    playbackSpeed = playbackSpeed
                )
                // 🛡️ [修复] 增加超时保护，防止加载无限挂起
                val initialLoadResult = kotlinx.coroutines.withTimeout(15000L) {
                    playbackLoader.load(
                        request = playbackRequest,
                        cachedPositionMs = cachedPosition,
                        config = loadConfig
                    )
                }

                val loadResult = if (initialLoadResult is PlaybackLoadResult.Success &&
                    _isInAudioMode.value && fallbackResumePositionMs <= 0L && !playbackRequest.ignoreSavedProgress &&
                    initialLoadResult.payload.serverPositionMs == null
                ) {
                    val info = initialLoadResult.payload.info
                    val checkpoint = appContext?.let { context ->
                        try {
                            com.android.purebilibili.core.store.AudioPlaybackProgressStore.read(
                                context, com.android.purebilibili.core.store.TokenManager.midCache ?: 0L,
                                info.bvid, info.cid,
                            )
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            Logger.w("PlayerVM", "Audio resume checkpoint unavailable", error)
                            null
                        }
                    }
                    if (checkpoint != null) initialLoadResult.copy(cachedPositionMs = checkpoint.positionMs)
                    else initialLoadResult
                } else initialLoadResult
                when (loadResult) {
                    is PlaybackLoadResult.Success -> {
                        val result = loadResult.payload
                        logVideoLoadStage(VideoLoadStage.PLAYBACK_DATA_READY, requestToken)
                        val cdnSelection = resolvePlaybackCdnCandidateSelection(
                            videoUrl = result.playUrl,
                            audioUrl = result.audioUrl,
                            quality = result.quality,
                            cachedDashVideos = result.cachedDashVideos,
                            cachedDashAudios = result.cachedDashAudios,
                            adaptiveDashSource = result.adaptiveDashSource
                        )
                        // 媒体已经暂停准备；进度确认后仍等待入场许可，避免转场中出声。
                        // 若未走 provisional 预缓冲且仍在等待入场动画结束，趁飞行窗口把首段码流
                        // 预拉进 SimpleCache；动画结束或离页时立刻取消，不与正式播放抢带宽。
                        if (!shouldSkipPlayerPrepare) {
                            val prefetchTargets = appContext?.let { context ->
                                com.android.purebilibili.feature.video.playback.policy
                                    .resolveEntryPlaybackHeadPrefetchTargets(
                                        videoUrl = cdnSelection.playUrl,
                                        audioUrl = cdnSelection.audioUrl,
                                        cdnCacheKeysByUrl = cdnSelection.cdnCacheKeysByUrl,
                                        hasProvisionalPlayer = provisionalPlayer != null,
                                        playbackStartAllowed = playbackStartAllowed.value,
                                        isDataSaverActive = com.android.purebilibili.core.store.SettingsManager
                                            .isDataSaverActive(context),
                                        isAudioOnlyMode = _isInAudioMode.value,
                                    )
                            }.orEmpty()
                            val entryHeadPrefetchJob = if (prefetchTargets.isNotEmpty()) {
                                val context = appContext
                                if (context != null) {
                                    launch(Dispatchers.IO) {
                                        com.android.purebilibili.feature.video.playback.policy
                                            .prefetchEntryPlaybackHead(context, prefetchTargets, entryHead = true)
                                    }
                                } else null
                            } else null
                            try {
                                playbackStartAllowed.first { it }
                            } finally {
                                entryHeadPrefetchJob?.cancel()
                            }
                            // 与 PLAYBACK_DATA_READY 的差值表示数据就绪后等待起播许可的时间。
                            logVideoLoadStage(VideoLoadStage.ENTRY_PREPARATION_RELEASED, requestToken)
                        }
                        if (!shouldApplyVideoLoadResult(
                                activeRequestToken = currentLoadRequestToken,
                                resultRequestToken = requestToken,
                                expectedBvid = playbackRequest.bvid,
                                currentBvid = currentBvid
                            )
                        ) {
                            Logger.d("PlayerVM", "⏭️ Ignore stale load success: bvid=${playbackRequest.bvid} token=$requestToken")
                            return@launch
                        }
                        currentCid = result.info.cid
                        if (preparationAccount != com.android.purebilibili.data.repository.videoPlaybackAccountScope()) {
                            throw CancellationException("Playback account changed")
                        }
                        exoPlayer?.let {
                            PlayerHistorySessions.forPlayer(it).bindMedia(
                                result.info.bvid, result.info.cid, preserveStarted = shouldSkipPlayerPrepare
                            )
                        }
                        Logger.d(
                            "PlayerVM",
                            "SUB_DBG loadVideo success: requested=${playbackRequest.bvid}/${playbackRequest.cid}, loaded=${result.info.bvid}/${result.info.cid}, token=$requestToken"
                        )
                        
                        // 🛠️ [修复] 检查是否已播放结束 (余量 < 5秒)
                        // 若上次已看完，则从头开始播放，避免立即触发 STATE_ENDED 导致循环跳转
                        val videoDuration = result.duration
                        var startPos = when {
                            explicitStartPosition != null -> explicitStartPosition
                            playbackRequest.ignoreSavedProgress -> 0L
                            fallbackResumePositionMs > 0L -> fallbackResumePositionMs
                            else -> loadResult.cachedPositionMs
                        }
                        if (explicitStartPosition == null && videoDuration > 0 && startPos >= videoDuration - 5000) {
                             Logger.d("PlayerVM", "🛡️ Previous position at end ($startPos / $videoDuration), restarting from 0")
                             startPos = 0
                        }

                        // A timer may have expired while the media request was in flight.
                        if (refreshingMediaSource && loadAccount ==
                            com.android.purebilibili.data.repository.videoPlaybackAccountScope()
                        ) {
                            val loadedAtMs = android.os.SystemClock.elapsedRealtime()
                            _playbackRecoveryUpdate.update { update ->
                                if (update != null && update.bvid == result.info.bvid &&
                                    update.cid == result.info.cid && update.accountScope == loadAccount && !update.finished
                                ) {
                                    update.advance(w10bStr(R.string.w10b_recovery_got_new_url, "已获取新的播放地址，正在尝试播放"), loadedAtMs)
                                } else update
                            }
                        }
                        val startPlayback = (activeLoadAutoPlay ?: shouldAutoPlay) &&
                            (exoPlayer?.let(PlayerBackgroundPlaybackSessions::timerPauseVersion) ?: 0L) == timerVersionAtLoadStart
                        if (!shouldSkipPlayerPrepare) {
                            relatedPlaybackPreparedToken = requestToken
                            val prepared = provisionalPlayer
                            if (prepared != null && prepared === exoPlayer &&
                                result.info.cid == provisionalCid &&
                                preparationAccount == com.android.purebilibili.data.repository.videoPlaybackAccountScope() &&
                                provisionalVideoUrl == cdnSelection.playUrl && provisionalAudioUrl == cdnSelection.audioUrl &&
                                provisionalSource == cdnSelection.adaptiveDashSource &&
                                prepared.currentMediaItem === provisionalMediaItem &&
                                prepared.playerError == null && prepared.mediaItemCount > 0
                            ) {
                                if (prepared.currentPosition != startPos) {
                                    com.android.purebilibili.feature.video.playback.session.PlaybackFirstFrameTracker
                                        .resetForStartupSeek(prepared)
                                    prepared.seekTo(startPos)
                                }
                                armPlaybackCdnFallback(
                                    cdnSelection.fallbackState,
                                    startPlayback,
                                )
                                prepared.playWhenReady = startPlayback
                            } else playResolvedPlayback(
                                videoUrl = cdnSelection.playUrl,
                                audioUrl = cdnSelection.audioUrl,
                                adaptiveDashSource = cdnSelection.adaptiveDashSource,
                                startPositionMs = startPos,
                                playWhenReady = startPlayback,
                                cdnFallbackState = cdnSelection.fallbackState,
                                cdnCacheKeysByUrl = cdnSelection.cdnCacheKeysByUrl
                            )
                            logVideoLoadStage(VideoLoadStage.PLAYER_PREPARE_REQUESTED, requestToken)
                            provisionalConfirmed = true
                            if (explicitStartPosition != null) hasAppliedLinkStartPosition = true
                        } else {
                             relatedPlaybackPreparedToken = requestToken
                             Logger.d("PlayerVM", "🎯 Skipping player preparation (reuse intent=$shouldAutoPlay)")
                             exoPlayer?.let { p ->
                                 PlayerHistorySessions.forPlayer(p).onIsPlayingChanged(p.isPlaying)
                                 com.android.purebilibili.core.player.PlayerVolumeController.applyPreferredVolume(p)
                                 if (startPlayback && !p.isPlaying) p.play()
                                 else if (!startPlayback) p.pause()
                             }
                        }
                        
                        Logger.d(
                            "PlayerVM",
                            "📡 CDN 线路: 视频${cdnSelection.allVideoUrls.size}个, 音频${cdnSelection.allAudioUrls.size}个" +
                                (cdnSelection.regionLabel?.let { ", 属地优选=$it" } ?: "")
                        )
                        
                        pendingPlaybackResumeNotice = if (shouldAnnounceSavedPlaybackPosition(
                                cachedPositionMs = loadResult.cachedPositionMs,
                                startPositionMs = startPos,
                                fallbackResumePositionMs = fallbackResumePositionMs,
                                ignoreSavedProgress = playbackRequest.ignoreSavedProgress,
                                skipPlayerPrepare = shouldSkipPlayerPrepare,
                            )
                        ) {
                            PlaybackResumeNotice(requestToken, result.info.bvid, result.info.cid, startPos)
                        } else null

                        initialPartResumeNoticeCid = result.info.cid
                        val partResumeNotice = resolvePartResumeNotice(
                            requestToken = requestToken,
                            info = result.info,
                            lastPlayCid = result.lastPlayCid,
                            requestedCid = playbackRequest.cid,
                            noticeEnabled = appContext?.let {
                                com.android.purebilibili.core.store.SettingsManager
                                    .getShowContinuePartNoticeSync(it)
                            } ?: true,
                        )

                        val readyState = VideoPlaybackUiState.Success(
                            info = result.info,
                            playUrl = cdnSelection.playUrl,
                            audioUrl = cdnSelection.audioUrl,
                            partResumeNotice = partResumeNotice,
                            related = _detailState.value.related,
                            relatedLoadState = _detailState.value.relatedLoadState,
                            currentQuality = result.quality,
                            playbackQualityMode = resolveInitialPlaybackQualityMode(result.quality),
                            adaptiveDashSource = cdnSelection.adaptiveDashSource,
                            qualityIds = result.qualityIds,
                            qualityLabels = result.qualityLabels,
                            vipQualityIds = result.vipQualityIds,
                            switchableQualityIds = result.switchableQualityIds,
                            cachedDashVideos = result.cachedDashVideos,
                            cachedDashAudios = result.cachedDashAudios,
                            cachedDash = result.cachedDash,
                            preferredAudioQuality = loadPreferences?.preferredAudioQuality ?: AUDIO_QUALITY_AUTO,
                            requestedAudioQuality = result.requestedAudioQuality,
                            selectedAudioQuality = result.selectedAudioQuality,
                            availableAudioQualities = result.availableAudioQualities,
                            audioFallbackReason = result.audioFallbackReason,
                            emoteMap = result.emoteMap,
                            isLoggedIn = result.isLoggedIn,
                            isVip = result.isVip,
                            isFollowing = result.isFollowing,
                            isFavorited = result.isFavorited,
                            isLiked = result.isLiked,
                            likeStatusKnown = result.likeStatusKnown,
                            followStatusKnown = result.followStatusKnown,
                            coinCount = result.coinCount,
                            //  CDN 线路
                            currentCdnIndex = 0,
                            allVideoUrls = cdnSelection.allVideoUrls,

                            allAudioUrls = cdnSelection.allAudioUrls,
                            cdnCandidateSources = cdnSelection.candidateSources,
                            cdnLineDiagnostics = cdnSelection.lineDiagnostics,

                            // [New] Codec/Audio info
                            videoCodecId = result.videoCodecId,
                            audioCodecId = result.audioCodecId,
                            // [New] AI Audio
                            aiAudio = result.aiAudio,
                            currentAudioLang = result.curAudioLang,
                            videoDurationMs = result.duration
                        )
                        _uiState.value = readyState
                        result.vibrationFileUrl?.let { vibrationUrl ->
                            officialVibrationTrackPlayer.load(
                                bvid = result.info.bvid,
                                cid = result.info.cid,
                                rawUrl = vibrationUrl,
                            )
                        }
                        result.qualitySupplement?.let { supplement ->
                            applyQualitySupplement(supplement, requestToken, preparationAccount, preparationGeneration, readyState)
                        }
                        // 同一预缓冲媒体可能在进度确认前已出帧，启动跳转会先清除旧帧标记。
                        if (!shouldSkipPlayerPrepare && provisionalPlayer != null &&
                            provisionalPlayer === exoPlayer && provisionalPlayer?.currentMediaItem === provisionalMediaItem &&
                            provisionalMediaItem != null &&
                            com.android.purebilibili.feature.video.playback.session.PlaybackFirstFrameTracker
                                .observe(requireNotNull(provisionalPlayer)).value
                        ) {
                            logVideoLoadStage(VideoLoadStage.FIRST_FRAME, requestToken)
                        }
                        // prepare 的 BUFFERING 回调可能早于 Success 发布，补齐首次起播保护。
                        schedulePlaybackStallRecovery()
                        publishSubjectSnapshot(readyState)
                        maybeAnnounceRestoredPlaybackPosition()
                        // Do not wait for the foreground Compose collector to mirror this state.
                        // Background collection is lifecycle-paused, while playback can still
                        // advance through a UGC season.
                        appContext?.let { context ->
                            exoPlayer?.let { player ->
                                MiniPlayerManager.getInstance(context).syncCurrentVideoInfo(
                                    readyState,
                                    expectedPlayer = player,
                                )
                            }
                        }

                        // Schedule non-blocking HDR auto-upgrade after SDR fast-start
                        val hasToken = !VideoRepository.playbackAccessToken().isNullOrBlank()
                        val premiumAutoUpgradeScheduled = scheduleHdrAutoUpgradeIfNeeded(
                            bvid = result.info.bvid,
                            cid = result.info.cid,
                            audioLang = result.curAudioLang,
                            advertisedQualityIds = result.qualityIds,
                            isAutoHighestQuality = autoHighestQualityEnabledForLoad,
                            isVip = result.isVip,
                            isMobileData = isOnMobileNetwork,
                            hasAccessToken = hasToken,
                            isHdrSupported = isHdrSupported,
                            isDolbyVisionSupported = isDolbyVisionSupported,
                            initialQuality = result.quality
                        )

                        val requestedQualityForWarning = if (autoHighestQualityEnabledForLoad) {
                            defaultQuality
                        } else {
                            storedQualityForWarning
                        }
                        val initialQualityWarningTarget = resolveInitialQualityWarningTarget(
                            requestedQualityId = requestedQualityForWarning,
                            isLoggedIn = result.isLoggedIn,
                            isVip = result.isVip,
                            resolvedTargetQuality = result.resolvedTargetQuality,
                            dataSaverLimited = dataSaverLimitedQuality
                        )
                        val initialQualityUnavailableReason = resolveInitialQualityUnavailableReason(
                            requestedQualityId = initialQualityWarningTarget,
                            actualQualityId = result.quality,
                            isLoggedIn = result.isLoggedIn,
                            isVip = result.isVip,
                            dataSaverLimited = dataSaverLimitedQuality
                        )
                        // A fast-start payload may legitimately be upgraded in the background.
                        // Do not report it as a terminal failure before that exact-track request finishes.
                        if (shouldShowInitialQualityUnavailableDialog(
                                unavailableReason = initialQualityUnavailableReason,
                                premiumAutoUpgradeScheduled = premiumAutoUpgradeScheduled
                            )
                        ) {
                            showQualitySwitchFailureDialog(
                                requestedQualityId = initialQualityWarningTarget,
                                hasCachedDashTracks = result.cachedDashVideos.isNotEmpty(),
                                cacheContainsRequestedQuality = result.cachedDashVideos.any { it.id == initialQualityWarningTarget },
                                initialUnavailableReason = initialQualityUnavailableReason
                            )
                        }
                        if (playbackRequest.allowResumeSuggestion) {
                            maybeEmitResumePlaybackSuggestion(
                                requestCid = playbackRequest.cid,
                                loadedInfo = result.info
                            )
                        }

                        scheduleDeferredPostLoadWork(
                            loadedBvid = result.info.bvid,
                            loadedCid = result.info.cid,
                            loadedAid = result.info.aid,
                            loadedOwnerMid = result.info.owner.mid,
                            isLoggedIn = result.isLoggedIn,
                            requestToken = requestToken
                        )
                        val videoNoteEnabled = appContext?.let {
                            com.android.purebilibili.core.store.SettingsManager.getVideoNoteEnabledSync(it)
                        } ?: true
                        if (shouldLoadVideoNote(videoNoteEnabled, result.info.aid)) {
                            loadVideoNote(
                                loadedBvid = result.info.bvid,
                                loadedAid = result.info.aid
                            )
                        }

                        //  [新增] 更新播放列表
                        updatePlaylist(result.info, readyState.related)
                        samplePlaybackAnalytics()
                    }
                    is PlaybackLoadResult.Error -> {
                        if (!shouldApplyVideoLoadResult(
                                activeRequestToken = currentLoadRequestToken,
                                resultRequestToken = requestToken,
                                expectedBvid = playbackRequest.bvid,
                                currentBvid = currentBvid
                            )
                        ) {
                            Logger.d("PlayerVM", "⏭️ Ignore stale load error: bvid=${playbackRequest.bvid} token=$requestToken")
                            return@launch
                        }
                        if (loadResult.error !is VideoLoadError.BangumiRedirect) {
                            AnalyticsHelper.logVideoError(
                                com.android.purebilibili.core.util.loadErrorCategory(loadResult.error), "load"
                            )
                            CrashReporter.reportVideoError(
                                playbackRequest.bvid,
                                "load_failed",
                                loadResult.error.toUserMessage()
                            )
                        }
                        Logger.d(
                            "PlayerVM",
                            "SUB_DBG loadVideo error: requested=${playbackRequest.bvid}/${playbackRequest.cid}, token=$requestToken, error=${loadResult.error}"
                        )
                        _uiState.value = VideoPlaybackUiState.Error(
                            error = loadResult.error,
                            canRetry = loadResult.canRetry,
                            mediaSourceRefreshFailed = refreshingMediaSource &&
                                loadResult.error !is VideoLoadError.BangumiRedirect,
                        )
                    }
                }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                if (!shouldApplyVideoLoadResult(
                        activeRequestToken = currentLoadRequestToken,
                        resultRequestToken = requestToken,
                        expectedBvid = playbackRequest.bvid,
                        currentBvid = currentBvid
                    )
                ) {
                    Logger.d("PlayerVM", "⏭️ Ignore stale timeout: bvid=${playbackRequest.bvid} token=$requestToken")
                    return@launch
                }
                AnalyticsHelper.logVideoError("timeout", "load")
                Logger.e("PlayerVM", "⚠️ Video load timed out for ${playbackRequest.bvid}")
                PlaybackCooldownManager.recordFailure(playbackRequest.bvid, "timeout")
                _uiState.value = VideoPlaybackUiState.Error(
                    VideoLoadError.Timeout,
                    mediaSourceRefreshFailed = refreshingMediaSource,
                )
            } catch (e: CancellationException) {
                Logger.d("PlayerVM", "loadVideo canceled: bvid=${playbackRequest.bvid} token=$requestToken")
                if (primaryLoad?.isActive != true || activeLoadJob !== primaryLoad ||
                    currentLoadRequestToken != requestToken || _uiState.value !is VideoPlaybackUiState.Loading
                ) throw e

                val retry = playbackRequest.retryAfterScopeChange(
                    scopeChanged = preparationAccount != com.android.purebilibili.data.repository.videoPlaybackAccountScope(),
                    sameSession = preparationGeneration == TokenManager.accountIdentity.value.generation &&
                        playbackMid == VideoRepository.playbackAccount()?.mid,
                    alreadyRetried = retriedScopeChange,
                    latestAutoPlay = activeLoadAutoPlay,
                )
                if (retry != null) {
                    Logger.w("PlayerVM", "Playback account scope changed during load, reloading token=$requestToken")
                    loadVideoAttempt(
                        retry, explicitStartPosition, ignoreSavedProgress, fallbackResumePositionMs,
                        refreshingMediaSource, entryClickNs, retriedScopeChange = true,
                    )
                    return@launch
                }
                // 当前任务仍活跃，但内部取流已取消。保留手动重试入口，继续传递取消。
                _uiState.value = VideoPlaybackUiState.Error(
                    error = VideoLoadError.UnknownError(e),
                    canRetry = true,
                    mediaSourceRefreshFailed = refreshingMediaSource,
                )
                throw e
            } catch (e: Exception) {
                if (!shouldApplyVideoLoadResult(
                        activeRequestToken = currentLoadRequestToken,
                        resultRequestToken = requestToken,
                        expectedBvid = playbackRequest.bvid,
                        currentBvid = currentBvid
                    )
                ) {
                    Logger.d("PlayerVM", "⏭️ Ignore stale exception: bvid=${playbackRequest.bvid} token=$requestToken")
                    return@launch
                }
                AnalyticsHelper.logVideoError(
                    com.android.purebilibili.core.util.loadErrorCategory(VideoLoadError.fromException(e)), "load"
                )
                Logger.e("PlayerVM", "⚠️ Unexpected load exception", e)
                _uiState.value = VideoPlaybackUiState.Error(
                    VideoLoadError.UnknownError(e),
                    mediaSourceRefreshFailed = refreshingMediaSource,
                )
            } finally {
                if (refreshingMediaSource && currentLoadRequestToken == requestToken &&
                    loadAccount == com.android.purebilibili.data.repository.videoPlaybackAccountScope() &&
                    (_uiState.value as? VideoPlaybackUiState.Error)?.mediaSourceRefreshFailed == true
                ) {
                    val failedAtMs = android.os.SystemClock.elapsedRealtime()
                    _playbackRecoveryUpdate.update { update ->
                        if (update != null && update.bvid == playbackRequest.bvid &&
                            update.accountScope == loadAccount &&
                            (playbackRequest.cid <= 0 || update.cid == playbackRequest.cid)
                        ) {
                            update.advance(w10bStr(R.string.w10b_recovery_refetching, "重新获取播放地址失败"), failedAtMs, finished = true)
                        } else update
                    }
                }
                if (!provisionalConfirmed && provisionalPlayer != null &&
                    provisionalPlayer === exoPlayer && provisionalMediaItem != null &&
                    provisionalPlayer?.currentMediaItem === provisionalMediaItem
                ) {
                    provisionalPlayer?.stop()
                    provisionalPlayer?.clearMediaItems()
                }
                videoInfoDeferred.cancel()
                if (activeLoadJob === kotlinx.coroutines.currentCoroutineContext()[Job]) {
                    activeLoadJob = null
                }
            }
        }
        activeLoadJob = loadJob
        loadJob.start()
        keepServiceForPlaybackContinuation(activeLoadJob)
    }

    private fun applyQualitySupplement(
        supplement: kotlinx.coroutines.Deferred<PlayUrlData?>,
        requestToken: Long,
        accountScope: String,
        generation: Long,
        initial: VideoPlaybackUiState.Success,
    ) {
        viewModelScope.launch {
            val data = try {
                supplement.await()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("PlayerVM", "Quality supplement failed", error)
                null
            } ?: return@launch
            if (currentLoadRequestToken != requestToken ||
                generation != TokenManager.accountIdentity.value.generation ||
                accountScope != com.android.purebilibili.data.repository.videoPlaybackAccountScope()
            ) return@launch
            val videos = data.dash?.video.orEmpty()
            val allowPremium = !VideoRepository.isAppApiCoolingDown()
            _uiState.update { state ->
                val current = state as? VideoPlaybackUiState.Success ?: return@update state
                if (current.info.bvid != initial.info.bvid || current.info.cid != initial.info.cid ||
                    current.currentAudioLang != initial.currentAudioLang
                ) return@update state
                val merged = mergeSupplementedDashVideos(current.cachedDashVideos, videos)
                if (merged == current.cachedDashVideos) return@update state
                val selection = playbackUseCase.buildQualitySelectionState(
                    apiQualities = (current.qualityIds + data.advertisedVideoQualityIds()).distinct(),
                    dashVideoIds = merged.map { it.id },
                    allowPremiumApiOnlyQualities = allowPremium,
                )
                current.copy(
                    cachedDashVideos = merged,
                    cachedDash = (current.cachedDash ?: data.dash)?.copy(video = merged),
                    qualityIds = selection.qualityIds,
                    qualityLabels = selection.qualityLabels,
                    switchableQualityIds = selection.switchableQualityIds,
                    vipQualityIds = current.vipQualityIds + data.vipVideoQualityIds(),
                )
            }
        }
    }

    /**
     * Schedule a non-blocking HDR auto-upgrade after SDR fast-start playback.
     *
     * Only invoked for INITIAL requests. Exact play URL lookups run after SDR playback starts.
     *
     * Per the plan: same video & same page & same audio language → at most once.
     */
    private fun scheduleHdrAutoUpgradeIfNeeded(
        bvid: String,
        cid: Long,
        audioLang: String?,
        advertisedQualityIds: List<Int>,
        isAutoHighestQuality: Boolean,
        isVip: Boolean,
        isMobileData: Boolean,
        hasAccessToken: Boolean,
        isHdrSupported: Boolean,
        isDolbyVisionSupported: Boolean,
        initialQuality: Int
    ): Boolean {
        val playbackKey = buildPremiumAutoUpgradePlaybackKey(bvid, cid, audioLang)
        hdrAutoUpgradeJob?.cancel()
        hdrAutoUpgradeJob = null

        if (!shouldScheduleHdrAutoUpgrade(
                isInitialRequest = true,
                isAutoHighestQuality = isAutoHighestQuality,
                isVip = isVip,
                isMobileData = isMobileData,
                hasAccessToken = hasAccessToken,
                initialQuality = initialQuality,
                userHasExplicitQualitySelection = hasExplicitQualitySelectionForPlayback(
                    playbackKey = playbackKey,
                    explicitSelectionKeys = explicitQualitySelectionKeys
                ),
                upgradeAlreadyAttempted = attemptedUpgradeKeys.contains(playbackKey),
                isHdrSupported = isHdrSupported,
                isDolbyVisionSupported = isDolbyVisionSupported,
            )
        ) {
            return false
        }

        val candidateQualities = resolveHdrAutoUpgradeCandidates(
            advertisedQualityIds = advertisedQualityIds,
            isHdrSupported = isHdrSupported,
            isDolbyVisionSupported = isDolbyVisionSupported,
        )
        if (candidateQualities.isEmpty()) return false

        attemptedUpgradeKeys.add(playbackKey)

        Logger.d(
            "PlayerVM",
            "PLAY_DIAG premium_upgrade_schedule playbackKey=$playbackKey " +
                "targets=$candidateQualities currentActual=$initialQuality " +
                "hasAccessToken=$hasAccessToken reason=INITIAL_SDR_FAST_START"
        )

        val selectionGenerationAtStart = explicitQualitySelectionGeneration
        val playbackAccountScope = com.android.purebilibili.data.repository.videoPlaybackAccountScope()
        hdrAutoUpgradeJob = viewModelScope.launch {
            for (targetQn in candidateQualities) {
                val hdrData = VideoRepository.getExactPremiumPlayUrl(bvid, cid, targetQn, audioLang)
                if (playbackAccountScope != com.android.purebilibili.data.repository.videoPlaybackAccountScope() ||
                    !isUpgradeResultStillApplicable(playbackKey, selectionGenerationAtStart)
                ) return@launch
                if (hdrData != null && applyHdrUpgrade(playbackKey, targetQn, hdrData, isDolbyVisionSupported)) {
                    return@launch
                }
            }
        }
        return true
    }

    /**
     * Validate that the async HDR result is still applicable to the current playback.
     *
     * Guards against:
     * - User navigating to a different video/page
     * - User making an explicit quality selection
     */
    private fun isUpgradeResultStillApplicable(
        playbackKey: String,
        selectionGenerationAtStart: Long
    ): Boolean {
        val currentAudioLang = (_uiState.value as? VideoPlaybackUiState.Success)?.currentAudioLang
        val currentKey = buildPremiumAutoUpgradePlaybackKey(
            currentBvid,
            currentCid,
            currentAudioLang
        )

        if (currentKey != playbackKey) {
            Logger.d(
                "PlayerVM",
                "PLAY_DIAG premium_upgrade_cancel playbackKey=$playbackKey " +
                    "reason=PLAYBACK_KEY_CHANGED current=$currentKey"
            )
            return false
        }

        if (selectionGenerationAtStart != explicitQualitySelectionGeneration) {
            Logger.d(
                "PlayerVM",
                "PLAY_DIAG premium_upgrade_cancel playbackKey=$playbackKey " +
                    "reason=USER_EXPLICIT_QUALITY_CHANGE " +
                    "genAtStart=$selectionGenerationAtStart current=$explicitQualitySelectionGeneration"
            )
            return false
        }

        return true
    }

    /**
     * Apply the HDR upgrade result to the player without restarting playback.
     *
     * Preserves current position and play/pause state.
     * Reuses the existing [playResolvedPlayback] infrastructure.
     */
    private fun applyHdrUpgrade(
        playbackKey: String,
        targetQn: Int,
        hdrData: PlayUrlData,
        isDolbyVisionSupported: Boolean,
    ): Boolean {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return false
        val currentPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val wasPlaying = exoPlayer?.isPlaying ?: false

        val dash = hdrData.dash
        if (dash == null || dash.video.isEmpty()) {
            Logger.d(
                "PlayerVM",
                "PLAY_DIAG premium_upgrade_failed playbackKey=$playbackKey " +
                    "reason=NO_DASH_VIDEO_DATA"
            )
            return false
        }

        val videoCodecPreference = _videoCodecPreference.value
        val videoSecondCodecPreference = _videoSecondCodecPreference.value
        val isHevcSupported = com.android.purebilibili.core.util.MediaUtils.isHevcSupportedForPlayback(appContext)
        val isAv1Supported = com.android.purebilibili.core.util.MediaUtils.isAv1SupportedForPlayback(appContext)
        val audioQualityPreference = current.requestedAudioQuality
        val hdrPlaybackQualityMode = PlaybackQualityMode.LOCKED(targetQn)

        val selection = playbackUseCase.resolvePlaybackSelection(
            playUrlData = hdrData,
            targetQuality = targetQn,
            audioQualityPreference = audioQualityPreference,
            playbackSpeed = exoPlayer?.playbackParameters?.speed ?: 1.0f,
            videoCodecPreference = videoCodecPreference,
            videoSecondCodecPreference = videoSecondCodecPreference,
            playbackQualityMode = hdrPlaybackQualityMode,
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            isDolbyVisionSupported = isDolbyVisionSupported,
        ) ?: run {
            Logger.d(
                "PlayerVM",
                "PLAY_DIAG premium_upgrade_failed playbackKey=$playbackKey " +
                    "reason=RESOLVE_SELECTION_NULL"
            )
            return false
        }

        if (!isExactRequestedQualitySelected(targetQn, selection.actualQuality)) {
            Logger.d(
                "PlayerVM",
                "PLAY_DIAG premium_upgrade_failed playbackKey=$playbackKey " +
                    "reason=ACTUAL_QUALITY_MISMATCH actual=${selection.actualQuality}"
            )
            return false
        }
        if (!current.audioUrl.isNullOrBlank() && selection.audioUrl.isNullOrBlank()) return false

        val cdnSelection = resolvePlaybackCdnCandidateSelection(
            videoUrl = selection.videoUrl,
            audioUrl = selection.audioUrl,
            quality = selection.actualQuality,
            cachedDashVideos = selection.cachedDashVideos,
            cachedDashAudios = selection.cachedDashAudios,
            adaptiveDashSource = selection.adaptiveDashSource
        )

        val playWhenReady = exoPlayer?.let { player ->
            resolvePlaybackIntentForSourceReplacement(
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying
            )
        } ?: true

        applyQualityChangeResult(
            payload = QualityChangePayload(
                playUrl = selection.videoUrl,
                audioUrl = selection.audioUrl,
                actualQuality = selection.actualQuality,
                adaptiveDashSource = selection.adaptiveDashSource,
                cachedDashVideos = selection.cachedDashVideos,
                cachedDashAudios = selection.cachedDashAudios,
                cachedDash = selection.cachedDash,
                requestedAudioQuality = selection.requestedAudioQuality,
                selectedAudioQuality = selection.selectedAudioQuality,
                availableAudioQualities = selection.availableAudioQualities,
                audioFallbackReason = selection.audioFallbackReason,
                qualityIds = selection.qualityIds,
                qualityLabels = selection.qualityLabels,
                vipQualityIds = selection.vipQualityIds,
                switchableQualityIds = selection.switchableQualityIds,
                wasFallback = false,
                currentPos = currentPos,
                playWhenReady = playWhenReady,
                playbackQualityMode = hdrPlaybackQualityMode
            ),
            reason = QualityChangeReason.INITIAL_AUTO_UPGRADE,
            cdnSelection = cdnSelection
        )

        Logger.d(
            "PlayerVM",
            "PLAY_DIAG premium_upgrade_applied playbackKey=$playbackKey " +
                "quality=$targetQn position=$currentPos wasPlaying=$wasPlaying"
        )
        return true
    }
    
    /**
     * [New] Change Audio Language (AI Translation)
     */
    fun changeAudioLanguage(lang: String?) {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        if (current.currentAudioLang == lang) return
        
        Logger.d("PlayerVM", "🗣️ Changing audio language to: $lang")
        
        // Reload video with new language
        // We set force=true to ensure it reloads even if bvid is same
        // 🛠️ [修复] 切换语言时，不要自动连播，只是重新加载当前分P
        loadVideo(current.info.bvid, current.info.aid, force = true, autoPlay = true, audioLang = lang)
    }

    /**
     * 点赞弹幕
     */
    fun likeDanmaku(dmid: Long) {
        if (dmid <= 0L) {
            toast(w10bStr(R.string.w10b_danmaku_like_unsupported, "当前弹幕不支持点赞"), PlayerToastPresentation.LikeFeedback)
            return
        }

        val menuState = _danmakuMenuState.value
        val shouldLike = if (menuState.visible && menuState.dmid == dmid && menuState.canVote) {
            !menuState.hasLiked
        } else {
            dmid !in _likedDanmakuIds.value
        }
        likeDanmaku(dmid = dmid, like = shouldLike)
    }

    /**
     * 举报弹幕
     */
    fun reportDanmaku(dmid: Long, reason: Int) {
        reportDanmaku(dmid = dmid, reason = reason, content = "")
    }
    
    /**
     *  [新增] 更新播放列表
     */
    private fun updatePlaylist(currentInfo: com.android.purebilibili.data.model.response.ViewInfo, related: List<com.android.purebilibili.data.model.response.RelatedVideo>) {
        val currentPlaylist = PlaylistManager.playlist.value
        if (_isInAudioMode.value && PlaylistManager.userEdited) {
            val selected = PlaylistManager.currentIndex.value.takeIf { index ->
                currentPlaylist.getOrNull(index)?.let { item ->
                    item.bvid == currentInfo.bvid && (item.cid <= 0L || item.cid == currentInfo.cid)
                } == true
            } ?: currentPlaylist.indexOfFirst { item ->
                item.bvid == currentInfo.bvid && (item.cid <= 0L || item.cid == currentInfo.cid)
            }
            if (selected in currentPlaylist.indices) {
                if (PlaylistManager.currentIndex.value != selected) PlaylistManager.playAt(selected)
                return
            }
        }
        val externalDecision = resolveExternalPlaylistSyncDecision(
            isExternalPlaylist = PlaylistManager.isExternalPlaylist.value,
            playlist = currentPlaylist,
            currentBvid = currentInfo.bvid
        )
        val yieldSpaceToAudioCollection = shouldYieldSpaceQueueToAudioModeCollection(
            isInAudioMode = _isInAudioMode.value,
            externalPlaylistSource = PlaylistManager.externalPlaylistSource.value,
            info = currentInfo
        )
        val keepExternalPlaylist = externalDecision.keepExternalPlaylist && !yieldSpaceToAudioCollection

        // 🔒 收藏夹、稍后再看等外部队列优先；来自 UP 主空间的视频在听视频且含分P/合集时优先播分P与合集。
        if (keepExternalPlaylist) {
            val matchIndex = externalDecision.matchedIndex
            if (matchIndex in currentPlaylist.indices) {
                PlaylistManager.playAt(matchIndex)
                Logger.d("PlayerVM", "🔒 外部播放列表模式: 更新索引到 $matchIndex/${currentPlaylist.size}")
            }
            return
        }

        if (shouldApplyAudioModeCollectionPlaylist(
                isInAudioMode = _isInAudioMode.value,
                keepExternalPlaylist = false
            )
        ) {
            val blockedListenBvids = com.android.purebilibili.core.store.ListenVideoBlacklistStore.currentBlockedBvids()
            val seasonEpisodes = currentInfo.ugc_season?.sections?.flatMap { it.episodes }.orEmpty()
            val audioPlaylist = buildAudioModeCollectionAndPagePlaylist(
                episodes = seasonEpisodes,
                pages = currentInfo.pages,
                currentBvid = currentInfo.bvid,
                currentCid = currentInfo.cid,
                videoTitle = currentInfo.title,
                cover = currentInfo.pic,
                owner = currentInfo.owner.name,
                excludedBvids = blockedListenBvids,
            )
            if (audioPlaylist != null) {
                val includeRemainingSpaceUploads = yieldSpaceToAudioCollection &&
                    appContext?.let { SettingsManager.getSpaceCollectionContinueToUploadsSync(it) } == true
                val resolvedItems = appendRemainingSpaceItemsAfterAudioCollection(
                    collectionItems = audioPlaylist.items,
                    spacePlaylist = currentPlaylist,
                    currentBvid = currentInfo.bvid,
                    includeRemainingSpaceUploads = includeRemainingSpaceUploads,
                    excludedBvids = blockedListenBvids,
                )
                val keepAsSpaceExternal = includeRemainingSpaceUploads &&
                    resolvedItems.size > audioPlaylist.items.size
                if (keepAsSpaceExternal) {
                    PlaylistManager.setExternalPlaylist(
                        items = resolvedItems,
                        startIndex = audioPlaylist.startIndex,
                        source = ExternalPlaylistSource.SPACE,
                    )
                } else if (!PlaylistManager.isExternalPlaylist.value && currentPlaylist == resolvedItems) {
                    if (PlaylistManager.currentIndex.value != audioPlaylist.startIndex) {
                        PlaylistManager.playAt(audioPlaylist.startIndex)
                    }
                } else {
                    PlaylistManager.setPlaylist(
                        items = resolvedItems,
                        startIndex = audioPlaylist.startIndex
                    )
                }
                Logger.d(
                    "PlayerVM",
                    "🎵 听视频分集队列: ${resolvedItems.size} 项, 当前=${audioPlaylist.startIndex}"
                )
                return
            }

            val currentQueuedItem = currentPlaylist.getOrNull(PlaylistManager.currentIndex.value)
            if (
                currentQueuedItem != null &&
                currentQueuedItem.bvid == currentInfo.bvid &&
                (currentQueuedItem.cid <= 0L || currentQueuedItem.cid == currentInfo.cid)
            ) {
                return
            }
        }

        if (PlaylistManager.isExternalPlaylist.value) {
            Logger.d("PlayerVM", "🔓 外部播放列表模式: 当前视频 ${currentInfo.bvid} 不在外部列表，重建为普通队列")
        }

        val currentIndex = PlaylistManager.currentIndex.value
        val currentItemInList = currentPlaylist.getOrNull(currentIndex)

        // 转换推荐视频为播放项
        val rawRelatedItems = related.map { video ->
            PlaylistItem(
                bvid = video.bvid,
                cid = video.cid,
                title = video.title,
                cover = video.pic,
                owner = video.owner.name,
                ownerFace = video.owner.face,
                duration = video.duration.toLong()
            )
        }
        val relatedItems = if (_isInAudioMode.value) {
            com.android.purebilibili.core.store.filterBlacklistedPlaylistItems(
                items = rawRelatedItems,
                blockedBvids = com.android.purebilibili.core.store.ListenVideoBlacklistStore.currentBlockedBvids(),
                preserveBvid = currentInfo.bvid,
            )
        } else {
            rawRelatedItems
        }
        
        // 创建当前视频的播放项 (updated with full info)
        val currentFullItem = PlaylistItem(
            bvid = currentInfo.bvid,
            cid = currentInfo.cid,
            title = currentInfo.title,
            cover = currentInfo.pic,
            owner = currentInfo.owner.name,
            ownerFace = currentInfo.owner.face,
            duration = 0L // ViewInfo 暂无 duration 字段，暂置为 0
        )

        if (currentItemInList != null && currentItemInList.bvid == currentInfo.bvid) {
             // 命中当前播放列表逻辑：保留历史，更新未来
             // 1. 获取当前索引及之前的列表 (历史 + 当前)
             val history = currentPlaylist.take(currentIndex) // 0 .. currentIndex-1
             
             // 2. 组合新列表: 历史 + 当前(更新详情) + 新推荐
             val newPlaylist = history + currentFullItem + relatedItems
             
             // 3. 更新列表，保持当前索引不变
             PlaylistManager.setPlaylist(newPlaylist, currentIndex)
             Logger.d("PlayerVM", "🎵 播放列表已扩展: 保留 ${history.size} 项历史, 更新后续 ${relatedItems.size} 项")
        } else {
            // 新播放逻辑：当前 + 推荐
            val playlist = listOf(currentFullItem) + relatedItems
            PlaylistManager.setPlaylist(playlist, 0)
            Logger.d("PlayerVM", "🎵 播放列表已重置: 1 + ${relatedItems.size} 项")
        }
        
        val isWifi = appContext?.let { com.android.purebilibili.core.store.DataSaverState.get(it).isOnWifi } ?: false
        val preloadCount = resolveRelatedPlayUrlPreloadCount(
            relatedCount = related.size,
            isWifi = isWifi
        )
        if (preloadCount > 0) {
            preloadRelatedPlayUrls(related.take(preloadCount))
        }
    }
    
    /**
     * 🚀 [新增] 预加载推荐视频的 PlayUrl
     * 异步获取视频详情（获取 cid）并缓存 PlayUrl，切换视频时更快
     */
    private fun preloadRelatedPlayUrls(videos: List<com.android.purebilibili.data.model.response.RelatedVideo>) {
        cancelRelatedPreload()
        if (videos.isEmpty()) return
        val context = appContext ?: return
        if (!com.android.purebilibili.core.store.DataSaverState.get(context).isOnWifi) {
            Logger.d("PlayerVM", "🚀 Skip preload on non-WiFi")
            return
        }
        
        relatedPreloadJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            // 仅在批次开始前解析一次默认画质，并通过 getVideoDetails(targetQuality) 复用
            // OnDemandRequestCache 在途合并与 PlayUrlCache 写入，避免每个相关视频请求两次 playurl。
            val isLoggedIn = com.android.purebilibili.data.repository.VideoRepository.isPlaybackLoggedIn()
            val storedQuality = com.android.purebilibili.core.util.NetworkUtils
                .getDefaultQualityId(context)
            val autoHighestEnabled = com.android.purebilibili.core.store.SettingsManager
                .getAutoHighestQualitySync(context)
            val effectiveVip = com.android.purebilibili.data.repository.VideoRepository
                .refreshVipStatusForPreferredQualityIfNeeded(
                    isLoggedIn = isLoggedIn,
                    cachedIsVip = com.android.purebilibili.data.repository.VideoRepository.isPlaybackVip(),
                    storedQuality = storedQuality,
                    autoHighestEnabled = autoHighestEnabled
                )
            val baseDefaultQuality = com.android.purebilibili.core.util.resolvePlaybackDefaultQualityId(
                storedQuality = storedQuality,
                autoHighestEnabled = autoHighestEnabled,
                isLoggedIn = isLoggedIn,
                isVip = effectiveVip
            )
            val defaultQuality = if (
                com.android.purebilibili.core.store.SettingsManager.isDataSaverActive(context) &&
                baseDefaultQuality > 32
            ) {
                32
            } else {
                baseDefaultQuality
            }
            for (video in videos) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                try {
                    com.android.purebilibili.data.repository.VideoRepository.getVideoDetails(
                        bvid = video.bvid,
                        targetQuality = defaultQuality
                    )
                    Logger.d("PlayerVM", "🚀 Preloaded PlayUrl: ${video.bvid}")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // 预加载失败不影响正常播放，静默忽略
                    Logger.d("PlayerVM", "🚀 Preload failed (ignored): ${video.bvid}")
                }
            }
        }
    }
    
    fun retry() {
        refreshedPlaybackSource = null
        retryPlayback()
    }

    private fun retryPlayback(refreshingMediaSource: Boolean = false) {
        val currentSuccess = _uiState.value as? VideoPlaybackUiState.Success
        val bvid = currentSuccess?.info?.bvid?.takeIf { it.isNotBlank() }
            ?: currentBvid.takeIf { it.isNotBlank() }
            ?: return
        // 403 可能来自旧播放器实例，优先用当前成功态的 cid。
        val targetCid = currentSuccess?.info?.cid?.takeIf { it > 0L }
            ?: currentCid.takeIf { it > 0L }
            ?: _detailState.value.info?.cid?.takeIf { it > 0L }
            ?: 0L
        val fallbackResumePositionMs = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val resumePlaybackAfterRetry = exoPlayer?.let { player ->
            resolvePlaybackIntentForSourceReplacement(
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying
            )
        } ?: true
        val currentAudioLang = currentSuccess?.currentAudioLang
        
        //  检查当前错误类型，如果是全局冷却则清除所有冷却
        val currentState = _uiState.value
        if (currentState is VideoPlaybackUiState.Error && 
            currentState.error is VideoLoadError.GlobalCooldown) {
            PlaybackCooldownManager.clearAll()
        } else {
            // 清除该视频的冷却状态，允许用户强制重试
            PlaybackCooldownManager.clearForVideo(bvid)
        }
        
        PlayUrlCache.invalidate(bvid, targetCid)
        playbackSessionStore.clearCurrentMedia()
        loadVideo(
            bvid = bvid,
            autoPlay = resumePlaybackAfterRetry,
            cid = targetCid,
            audioLang = currentAudioLang,
            fallbackResumePositionMs = fallbackResumePositionMs,
            force = true,
            refreshingMediaSource = refreshingMediaSource,
        )
    }

    /**
     * 解码类错误时按用户的次选编码重试，次选不可用或再次失败时再使用 AVC。
     */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun retryWithCodecFallback() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: run {
            retry()
            return
        }

        val bvid = current.info.bvid.takeIf { it.isNotBlank() } ?: return
        val fallbackResumePositionMs = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val resumePlaybackAfterRetry = exoPlayer?.let { player ->
            resolvePlaybackIntentForSourceReplacement(
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying
            )
        } ?: true
        val activeVideoFormat = exoPlayer?.videoFormat
        val failedCodec = resolvePlaybackVideoCodec(
            videoUrl = current.playUrl,
            cachedDashVideos = current.cachedDashVideos
        ) ?: normalizeCodecFamilyKey(activeVideoFormat?.codecs)
            ?: normalizeCodecFamilyKey(activeVideoFormat?.sampleMimeType?.substringAfter('/'))
            ?: normalizeCodecFamilyKey(_videoCodecPreference.value)
        val sessionBlockedCodecs = playbackSessionStore.state.value.blockedVideoCodecs
        val secondaryCodecPreference = appContext?.let { context ->
            com.android.purebilibili.core.store.SettingsManager.getVideoSecondCodecSync(context)
        } ?: _videoSecondCodecPreference.value
        val fallbackCodec = resolveNextVideoCodecFallback(
            failedCodec = failedCodec,
            secondaryCodecPreference = secondaryCodecPreference,
            isHevcSupported = com.android.purebilibili.core.util.MediaUtils.isHevcSupportedForPlayback(appContext),
            isAv1Supported = resolveEffectiveAv1Support(
                deviceSupportsAv1 = com.android.purebilibili.core.util.MediaUtils.isAv1SupportedForPlayback(appContext),
                sessionBlockedCodecs = sessionBlockedCodecs
            )
        ) ?: run {
            Logger.w(
                "PlayerVM",
                "Codec fallback unavailable: failed=${failedCodec ?: "unknown"}"
            )
            return
        }
        if (failedCodec == AV1_CODEC_KEY) {
            playbackSessionStore.blockVideoCodec(AV1_CODEC_KEY)
        }
        PlaybackCooldownManager.clearForVideo(bvid)
        PlayUrlCache.invalidate(bvid, current.info.cid)
        playbackSessionStore.clearCurrentMedia()
        // 先安全停止异常的解码器实例，避免在后台无有效 Surface 时带着损坏状态继续切换流。
        exoPlayer?.let { player ->
            if (player.playerError != null) {
                val isInPip = appContext?.let { MiniPlayerManager.getInstance(it).isSystemPipActive } == true
                if (BackgroundManager.isInBackground && !isInPip) {
                    player.clearVideoSurface()
                }
                player.stop()
            }
        }
        Logger.w(
            "PlayerVM",
            "Codec fallback: ${failedCodec ?: "unknown"} -> $fallbackCodec, reason=decoder_error"
        )
        loadVideo(
            bvid = bvid,
            aid = current.info.aid,
            force = true,
            autoPlay = resumePlaybackAfterRetry,
            audioLang = current.currentAudioLang,
            videoCodecOverride = fallbackCodec,
            cid = current.info.cid,
            fallbackResumePositionMs = fallbackResumePositionMs
        )
    }
    
    /**
     *  重载视频 - 保持当前播放位置
     * 用于设置面板的"重载视频"功能
     */

    
    /**
     *  切换 CDN 线路
     * 在当前画质下切换到下一个 CDN
     */
    fun switchCdn() {
        playbackRecoveryGeneration++
        cancelPlaybackStallRecovery()
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return

        if (playbackCdnFallbackState.usesCdnRewrite) {
            fallbackFromCdnRewrite(reason = "player_error")
            return
        }
        
        if (current.cdnCount <= 1) {
            viewModelScope.launch { toast(w10bStr(R.string.w10b_no_other_cdn, "没有其他可用线路")) }
            return
        }
        
        // 计算下一个 CDN 索引（循环）
        val nextIndex = (current.currentCdnIndex + 1) % current.cdnCount
        val nextVideoUrl = current.allVideoUrls.getOrNull(nextIndex) ?: return
        val nextAudioUrl = current.allAudioUrls.getOrNull(nextIndex)
        
        val currentPos = exoPlayer?.currentPosition ?: 0L
        val playWhenReadyAfterSwitch = exoPlayer?.let { player ->
            resolvePlaybackIntentForSourceReplacement(
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying
            )
        } ?: true
        
        val expectedBvid = current.info.bvid
        val expectedCid = current.info.cid
        viewModelScope.launch {
            Logger.d("PlayerVM", "📡 切换线路: ${current.currentCdnIndex + 1} → ${nextIndex + 1}")
            
            // 使用新的 URL 播放
            playResolvedPlayback(
                videoUrl = nextVideoUrl,
                audioUrl = nextAudioUrl,
                adaptiveDashSource = null,
                startPositionMs = currentPos,
                playWhenReady = playWhenReadyAfterSwitch
            )
            
            // 基于最新状态原子更新，避免覆盖挂起期间并发写入的点赞/字幕/相关视频字段
            _uiState.update { state ->
                val latest = state as? VideoPlaybackUiState.Success ?: return@update state
                if (latest.info.bvid != expectedBvid || latest.info.cid != expectedCid) {
                    state
                } else {
                    latest.copy(
                        playUrl = nextVideoUrl,
                        audioUrl = nextAudioUrl,
                        adaptiveDashSource = null,
                        currentCdnIndex = nextIndex
                    )
                }
            }
            
            toast(w10bStr(R.string.w10b_switched_to_line_fmt, "已切换到线路${nextIndex + 1}", nextIndex + 1))
        }
    }
    
    /**
     *  切换到指定 CDN 线路
     */
    fun switchCdnTo(index: Int) {
        switchCdnTo(index, announce = true)
    }

    private fun switchCdnTo(index: Int, announce: Boolean) {
        cancelPlaybackStallRecovery()
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        
        if (index < 0 || index >= current.cdnCount) return
        if (index == current.currentCdnIndex) {
            viewModelScope.launch { toast(w10bStr(R.string.w10b_already_current_line, "已是当前线路")) }
            return
        }
        
        val nextVideoUrl = current.allVideoUrls.getOrNull(index) ?: return
        val nextAudioUrl = current.allAudioUrls.getOrNull(index)?.takeIf { it.isNotBlank() }
        val generation = ++playbackRecoveryGeneration
        val account = com.android.purebilibili.data.repository.videoPlaybackAccountScope()
        
        val currentPos = exoPlayer?.currentPosition ?: 0L
        val playWhenReadyAfterSwitch = exoPlayer?.let { player ->
            resolvePlaybackIntentForSourceReplacement(
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying
            )
        } ?: true
        
        val expectedBvid = current.info.bvid
        val expectedCid = current.info.cid
        viewModelScope.launch {
            if (generation != playbackRecoveryGeneration || !isCurrentPlaybackSnapshot(current) ||
                account != com.android.purebilibili.data.repository.videoPlaybackAccountScope()
            ) return@launch
            if (!announce) {
                publishPlaybackRecovery(current, w10bStr(R.string.w10b_recovery_line_unavail_switch_fmt, "播放线路不可用，正在切换到线路${index + 1}", index + 1))
            }
            Logger.d("PlayerVM", "📡 切换到线路: ${index + 1}")
            
            playResolvedPlayback(
                videoUrl = nextVideoUrl,
                audioUrl = nextAudioUrl,
                adaptiveDashSource = null,
                startPositionMs = currentPos,
                playWhenReady = playWhenReadyAfterSwitch
            )
            
            _uiState.update { state ->
                val latest = state as? VideoPlaybackUiState.Success ?: return@update state
                if (latest.info.bvid != expectedBvid || latest.info.cid != expectedCid) {
                    state
                } else {
                    latest.copy(
                        playUrl = nextVideoUrl,
                        audioUrl = nextAudioUrl,
                        adaptiveDashSource = null,
                        currentCdnIndex = index
                    )
                }
            }
            
            if (announce) toast(w10bStr(R.string.w10b_switched_to_line_fmt, "已切换到线路${index + 1}", index + 1))
        }
    }
    
    /** Applies menu edits only to the media identity that opened the dialog. */
    fun replacePlaybackSourcesForMenu(
        expectedBvid: String,
        expectedCid: Long,
        videoUrl: String,
        audioUrl: String
    ): Boolean {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return false
        if (!com.android.purebilibili.feature.video.ui.overlay.matchesPiliPlaybackIdentity(
                expectedBvid, expectedCid, current.info.bvid, current.info.cid
            )
        ) return false
        require(com.android.purebilibili.feature.video.ui.overlay.isEditablePlaybackUrl(videoUrl))
        require(com.android.purebilibili.feature.video.ui.overlay.isEditablePlaybackUrl(audioUrl, allowEmpty = true))
        val player = exoPlayer ?: return false
        check(!current.isQualitySwitching) { w10bStr(R.string.w10b_editing_while_quality_switching, "正在切换画质，请稍后再编辑播放地址") }
        explicitQualitySelectionGeneration++
        hdrAutoUpgradeJob?.cancel()
        val position = player.currentPosition.coerceAtLeast(0L)
        val normalizedVideoUrl = videoUrl.trim()
        val normalizedAudioUrl = audioUrl.trim().takeIf { it.isNotEmpty() }
        playResolvedPlayback(
            videoUrl = normalizedVideoUrl,
            audioUrl = normalizedAudioUrl,
            adaptiveDashSource = null,
            startPositionMs = position,
            playWhenReady = player.playWhenReady
        )
        _uiState.update { state ->
            val latest = state as? VideoPlaybackUiState.Success ?: return@update state
            if (!com.android.purebilibili.feature.video.ui.overlay.matchesPiliPlaybackIdentity(
                    expectedBvid, expectedCid, latest.info.bvid, latest.info.cid
                )
            ) return@update latest
            latest.copy(
                playUrl = normalizedVideoUrl,
                audioUrl = normalizedAudioUrl,
                adaptiveDashSource = null,
                startPosition = position,
                isQualitySwitching = false,
                requestedQuality = null,
                currentCdnIndex = 0,
                allVideoUrls = listOf(normalizedVideoUrl),
                allAudioUrls = listOf(normalizedAudioUrl.orEmpty()),
                cdnCandidateSources = emptyList(),
                cdnLineDiagnostics = emptyList(),
                isCdnProbing = false
            )
        }
        return true
    }

    // ========== State Restoration ==========
    
    /**
     * [修复] 从缓存恢复 UI 状态，避免在返回前台时重复请求网络导致错误
     */
    fun restoreUiState(state: VideoPlaybackUiState.Success) {
        // 只有当前是非成功状态，或者虽然是成功状态但 BVID 不同时，才允许恢复
        // 这样可以避免覆盖当前可能更新的状态
        if (_uiState.value !is VideoPlaybackUiState.Success || 
            (_uiState.value as? VideoPlaybackUiState.Success)?.info?.bvid != state.info.bvid) {
            
            Logger.d("PlayerVM", "♻️ Restoring UI state from cache: ${state.info.title}")
            _uiState.value = state
            currentBvid = state.info.bvid
            currentCid = state.info.cid
            
            // 恢复播放器引用
            // 注意：restoreUiState 通常伴随着 setVideoInfo/MiniPlayerManager 的恢复
            // 这里主要负责 UI 数据的恢复
            
            // 重新绑定监听器等（如果是全新的 ViewModel）
            // ...
        } else {
            Logger.d("PlayerVM", "♻️ Skipping state restoration, already has valid state")
        }
        (_uiState.value as? VideoPlaybackUiState.Success)?.let(::restoreSponsorPlaybackState)
    }

    // ========== Interaction ==========
    
    fun toggleFollow() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        viewModelScope.launch {
            interactionUseCase.toggleFollow(current.info.owner.mid, current.isFollowing)
                .onSuccess {
                    _uiState.update { state ->
                        if (state is VideoPlaybackUiState.Success) {
                            val newSet = state.followingMids.toMutableSet()
                            if (it) newSet.add(state.info.owner.mid) else newSet.remove(state.info.owner.mid)
                            state.copy(isFollowing = it, followingMids = newSet)
                        } else {
                            state
                        }
                    }
                    if (it) {
                        showFollowGroupDialogForUser(current.info.owner.mid)
                    }
                }
                .onFailure {
                    if (it is CancellationException) throw it
                    toast(it.message ?: "\u64cd\u4f5c\u5931\u8d25")
                }
        }
    }

    fun toggleFollow(mid: Long, currentlyFollowing: Boolean) {
        viewModelScope.launch {
            interactionUseCase.toggleFollow(mid, currentlyFollowing)
                .onSuccess { isFollowing ->
                    // 更新全局关注列表 cache
                    _uiState.update { state ->
                        if (state is VideoPlaybackUiState.Success) {
                            val newSet = state.followingMids.toMutableSet()
                            if (isFollowing) newSet.add(mid) else newSet.remove(mid)
                            
                            // 如果是当前播放视频的作者，同步更新 isFollowing 状态
                            val newIsFollowing = if (state.info.owner.mid == mid) isFollowing else state.isFollowing
                            
                            state.copy(followingMids = newSet, isFollowing = newIsFollowing)
                        } else state
                    }
                    if (isFollowing) {
                        showFollowGroupDialogForUser(mid)
                    }
                }
                .onFailure {
                    if (it is CancellationException) throw it
                    toast(it.message ?: w10bStr(R.string.w10b_op_failed, "操作失败"))
                }
        }
    }
    
    fun toggleFavorite() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val targetAid = current.info.aid
        val currentlyFavorited = current.isFavorited
        viewModelScope.launch {
            interactionUseCase.toggleFavorite(
                aid = targetAid,
                currentlyFavorited = currentlyFavorited,
                bvid = current.info.bvid
            ).onSuccess { favorited ->
                _uiState.update { state ->
                    if (state is VideoPlaybackUiState.Success) {
                        val updatedFavoriteCount = (state.info.stat.favorite + if (favorited) 1 else -1)
                            .coerceAtLeast(0)
                        state.copy(
                            isFavorited = favorited,
                            info = state.info.copy(
                                stat = state.info.stat.copy(favorite = updatedFavoriteCount)
                            )
                        )
                    } else {
                        state
                    }
                }
                // 收藏状态已变化，清空缓存，确保下次打开收藏夹弹窗时拉取最新远端选中状态。
                favoriteFoldersBoundAid = null
                _favoriteFolders.value = emptyList()
                if (!favorited) {
                    lastSavedFavoriteFolderIds = emptySet()
                    _favoriteSelectedFolderIds.value = emptySet()
                }
                favoriteFolderSaveEventVersion += 1L
                _favoriteFolderSaveEvent.value = FavoriteFolderSaveEvent(
                    aid = targetAid,
                    isFavorited = favorited,
                    version = favoriteFolderSaveEventVersion
                )
                toast(if (favorited) w10bStr(R.string.w10b_favorited, "已收藏") else w10bStr(R.string.w10b_unfavorited, "已取消收藏"))
            }.onFailure { e ->
                if (e is CancellationException) throw e
                toast(e.message ?: w10bStr(R.string.w10b_favorite_failed, "收藏操作失败"))
            }
        }
    }
    
    fun toggleLike() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        toggleLikeForVideo(
            aid = current.info.aid,
            bvid = current.info.bvid,
            currentlyLiked = current.isLiked
        )
    }

    fun toggleLikeForVideo(
        aid: Long,
        bvid: String,
        currentlyLiked: Boolean,
        onResult: ((Boolean) -> Unit)? = null
    ) {
        if (aid <= 0L || bvid.isBlank()) return
        viewModelScope.launch {
            interactionUseCase.toggleLike(aid, currentlyLiked, bvid)
                .onSuccess { liked ->
                    _uiState.update { state ->
                        val current = state as? VideoPlaybackUiState.Success ?: return@update state
                        if (current.info.aid != aid || current.info.bvid != bvid) return@update current
                        val newStat = current.info.stat.copy(
                            like = (current.info.stat.like + if (liked) 1 else -1).coerceAtLeast(0)
                        )
                        current.copy(
                            info = current.info.copy(stat = newStat),
                            isLiked = liked
                        )
                    }
                    onResult?.invoke(liked)
                    if (appContext?.let(com.android.purebilibili.core.store.SettingsManager::isLikeFeedbackBannerEnabledSync) == true) {
                        //  彩蛋：使用趣味消息（如果设置开启）
                        val message = if (liked && appContext?.let { ctx -> com.android.purebilibili.core.store.SettingsManager.isEasterEggEnabledSync(ctx) } == true) {
                            com.android.purebilibili.core.util.EasterEggs.getLikeMessage()
                        } else {
                            if (liked) w10bStr(R.string.w10b_liked, "已点赞") else w10bStr(R.string.w10b_unliked, "已取消点赞")
                        }
                        toast(message, PlayerToastPresentation.LikeFeedback)
                    }
                }
                .onFailure {
                    if (it is CancellationException) throw it
                    toast(it.message ?: w10bStr(R.string.w10b_op_failed, "操作失败"), PlayerToastPresentation.LikeFeedback)
                }
        }
    }

    fun markVideoNotInterested() {
        val current = _uiState.value as? VideoPlaybackUiState.Success
        if (current == null) {
            toast(w10bStr(R.string.w10b_video_not_loaded, "视频未加载"))
            return
        }
        val context = appContext
        if (context == null) {
            toast(w10bStr(R.string.w10b_feedback_unavail_temp, "暂时无法记录反馈"))
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            val oldSnapshot = TodayWatchFeedbackStore.getSnapshot(context)
            val mergedKeywords = oldSnapshot.dislikedKeywords + extractDislikeKeywords(current.info.title)
            val snapshot = TodayWatchFeedbackSnapshot(
                dislikedBvids = oldSnapshot.dislikedBvids + current.info.bvid,
                dislikedCreatorMids = oldSnapshot.dislikedCreatorMids + current.info.owner.mid,
                dislikedKeywords = mergedKeywords
            )
            TodayWatchFeedbackStore.saveSnapshot(context, snapshot)
            Logger.d(
                "VideoPlaybackViewModel",
                "Recorded not interested feedback: bvid=${current.info.bvid}, mid=${current.info.owner.mid}"
            )
            withContext(Dispatchers.Main.immediate) {
                toast(w10bStr(R.string.w10b_feedback_reduced_similar, "已减少此类推荐"))
            }
        }
    }

    private fun extractDislikeKeywords(title: String): Set<String> {
        if (title.isBlank()) return emptySet()
        val normalized = title.lowercase()
        val stopWords = setOf("视频", "合集", "最新", "一个", "我们", "你们", "今天", "真的", "这个")
        val zhTokens = Regex("[\\u4e00-\\u9fa5]{2,6}")
            .findAll(normalized)
            .map { it.value }
            .filter { it !in stopWords }
            .take(6)
            .toList()
        val enTokens = Regex("[a-z0-9]{3,}")
            .findAll(normalized)
            .map { it.value }
            .take(4)
            .toList()
        return (zhTokens + enTokens).toSet()
    }

    // ========== 评论发送对话框 ==========
    
    private val _showCommentDialog = MutableStateFlow(false)
    val showCommentDialog = _showCommentDialog.asStateFlow()
    private val _composerDrafts = MutableStateFlow(VideoComposerDraftState())
    val composerDrafts = _composerDrafts.asStateFlow()

    private fun ensureComposerDraftVideo() {
        val videoId = (_uiState.value as? VideoPlaybackUiState.Success)?.info?.bvid.orEmpty()
        _composerDrafts.update { it.forVideo(videoId) }
    }

    // 表情包数据
    private val _emotePackages = MutableStateFlow<List<com.android.purebilibili.data.model.response.EmotePackage>>(emptyList())
    val emotePackages = _emotePackages.asStateFlow()
    private var isEmotesLoaded = false

    private fun loadEmotes() {
        if (isEmotesLoaded) return
        viewModelScope.launch {
            com.android.purebilibili.data.repository.CommentRepository.getEmotePackages()
                .onSuccess { 
                    _emotePackages.value = it 
                    isEmotesLoaded = true
                    android.util.Log.d("VideoPlaybackViewModel", "📦 Emotes loaded: ${it.size} packages")
                }
                .onFailure { Logger.e("VideoPlaybackViewModel", "Failed to load emotes", it) }
        }
    }
    
    fun showCommentInputDialog() {
        android.util.Log.d("VideoPlaybackViewModel", "📝 showCommentInputDialog called")
        ensureComposerDraftVideo()
        _composerDrafts.update { it.copy(comments = it.comments.open()) }
        _showCommentDialog.value = true
        // 懒加载表情包
        loadEmotes()
    }

    fun openRootCommentComposer() {
        clearReplyingTo()
        showCommentInputDialog()
    }
    
    fun hideCommentInputDialog() {
        _showCommentDialog.value = false
        clearReplyingTo()
        clearCommentMentionSearch()
    }

    // ========== 弹幕发送 ==========
    
    private val _showDanmakuDialog = MutableStateFlow(false)
    /** 发弹幕面板打开前是否正在播放，用于关闭后恢复 */
    private var wasPlayingBeforeDanmakuComposer = false
    val showDanmakuDialog = _showDanmakuDialog.asStateFlow()
    
    private val _isSendingDanmaku = MutableStateFlow(false)
    val isSendingDanmaku = _isSendingDanmaku.asStateFlow()
    
    fun showDanmakuSendDialog(): Boolean {
        val current = _uiState.value as? VideoPlaybackUiState.Success
        if (current?.isLoggedIn != true) {
            viewModelScope.launch {
                toast(
                    com.android.purebilibili.feature.video.ui.components
                        .resolveDanmakuComposerLoginBlockedMessage()
                )
            }
            return false
        }
        if (com.android.purebilibili.data.repository.DanmakuRepository
                .isDanmakuServerDisabled(currentCid)
        ) {
            viewModelScope.launch { toast(w10bStr(R.string.w10b_up_disabled_danmaku, "UP主已关闭弹幕")) }
            return false
        }
        // 对齐 PiliPlus：发弹幕时暂停播放，关闭后恢复
        wasPlayingBeforeDanmakuComposer = exoPlayer?.isPlaying == true
        if (wasPlayingBeforeDanmakuComposer) {
            exoPlayer?.pause()
        }
        ensureComposerDraftVideo()
        _showDanmakuDialog.value = true
        return true
    }
    
    fun hideDanmakuSendDialog() {
        _showDanmakuDialog.value = false
        if (wasPlayingBeforeDanmakuComposer) {
            wasPlayingBeforeDanmakuComposer = false
            exoPlayer?.play()
        }
    }

    fun updateDanmakuDraft(text: String, attentionCommand: Boolean) {
        ensureComposerDraftVideo()
        _composerDrafts.update {
            it.copy(danmaku = DanmakuComposerDraft(text, attentionCommand))
        }
    }

    fun updateCommentDraft(
        videoId: String,
        sessionId: Long,
        replyRpid: Long?,
        text: String,
        imageUris: List<Uri>,
        syncToDynamic: Boolean,
        mentions: List<CommentMention> = emptyList(),
    ) {
        val currentVideoId = (_uiState.value as? VideoPlaybackUiState.Success)?.info?.bvid.orEmpty()
        if (videoId.isBlank() || (currentVideoId.isNotBlank() && currentVideoId != videoId)) return
        ensureComposerDraftVideo()
        _composerDrafts.update { state ->
            if (
                state.videoId != videoId ||
                state.comments.sessionId != sessionId ||
                sessionId <= state.comments.completedSessionId
            ) state
            else state.copy(
                comments = state.comments.update(
                    sessionId,
                    replyRpid,
                    CommentComposerDraft(text, imageUris, syncToDynamic, mentions)
                )
            )
        }
    }
    
    /**
     * 发送弹幕
     * 
     * @param message 弹幕内容
     * @param color 颜色 (十进制 RGB)
     * @param mode 模式: 1=滚动, 4=底部, 5=顶部
     * @param fontSize 字号: 18=小, 25=中, 36=大
     */
    fun sendDanmaku(
        message: String,
        color: Int = 16777215,
        mode: Int = 1,
        fontSize: Int = 25,
        attentionCommand: Boolean = false
    ) = submitDanmaku(message, color, mode, fontSize, attentionCommand)

    fun sendSameDanmaku(message: String, onResult: (Result<Unit>) -> Unit) =
        submitDanmaku(message, 16777215, 1, 25, attentionCommand = false, onResult = onResult)

    private fun submitDanmaku(
        message: String,
        color: Int,
        mode: Int,
        fontSize: Int,
        attentionCommand: Boolean,
        onResult: ((Result<Unit>) -> Unit)? = null,
    ) {
        fun reject(reason: String) {
            if (onResult != null) onResult(Result.failure(IllegalStateException(reason)))
            else toast(reason)
        }
        if (_isSendingDanmaku.value) {
            if (onResult != null) reject(w10bStr(R.string.w10b_sending_danmaku, "正在发送弹幕"))
            return
        }
        val requestCid = currentCid
        val current = _uiState.value as? VideoPlaybackUiState.Success
        if (current == null || requestCid == 0L) {
            reject(w10bStr(R.string.w10b_video_not_loaded, "视频未加载"))
            return
        }

        if (com.android.purebilibili.data.repository.DanmakuRepository.isDanmakuServerDisabled(requestCid)) {
            reject(w10bStr(R.string.w10b_up_disabled_danmaku, "UP主已关闭弹幕"))
            return
        }
        
        val progress = exoPlayer?.currentPosition ?: 0L
        val isVipGradualColor =
            color == com.android.purebilibili.feature.video.ui.components.DANMAKU_SEND_VIP_GRADUAL_COLOR
        val actualColor = if (isVipGradualColor) 16777215 else color
        
        val sendAccount = TokenManager.accountIdentity.value
        _isSendingDanmaku.value = true
        viewModelScope.launch {
            val outcome = try {
                val result = if (attentionCommand) {
                    com.android.purebilibili.data.repository.DanmakuRepository
                        .sendAttentionCommandDanmaku(
                            aid = current.info.aid,
                            cid = requestCid,
                            progress = progress
                        )
                        .map { Unit }
                } else {
                    com.android.purebilibili.data.repository.DanmakuRepository
                        .sendDanmaku(
                            aid = current.info.aid,
                            cid = requestCid,
                            message = message,
                            progress = progress,
                            color = actualColor,
                            fontSize = fontSize,
                            mode = mode,
                            colorful = isVipGradualColor,
                            upIdentity = false
                        )
                        .map { Unit }
                }
                result
                    .onSuccess {
                        if (currentCid != requestCid || sendAccount != TokenManager.accountIdentity.value) return@onSuccess
                        toast(w10bStr(R.string.w10b_send_success, "发送成功"))
                        if (onResult == null) {
                            hideDanmakuSendDialog()
                            _composerDrafts.update {
                                it.copy(danmaku = DanmakuComposerDraft())
                            }
                        }
                    
                        // 本地即时显示弹幕
                        // 注意：这需要在 Composable 中通过 DanmakuManager 调用
                        // 这里只发送事件通知
                        if (!attentionCommand) {
                            _danmakuSentEvent.trySend(
                                DanmakuSentData(requestCid, sendAccount, message, actualColor, mode, fontSize, isVipGradualColor)
                            )
                        }
                    }
                    .onFailure { error ->
                        if (onResult == null) toast(error.message ?: w10bStr(R.string.w10b_send_failed, "发送失败"))
                    }
            
            } finally {
                _isSendingDanmaku.value = false
            }
            onResult?.invoke(outcome)
        }
    }
    
    // 弹幕发送成功事件（用于本地显示）
    data class DanmakuSentData(
        val cid: Long,
        val account: AccountSessionIdentity,
        val text: String,
        val color: Int,
        val mode: Int,
        val fontSize: Int,
        val isVipGradualColor: Boolean = false,
    )
    private val _danmakuSentEvent = Channel<DanmakuSentData>(
        capacity = resolvePlayerTransientEventChannelCapacity()
    )
    val danmakuSentEvent = _danmakuSentEvent.receiveAsFlow()
    
    // ========== 弹幕上下文菜单 ==========
    data class DanmakuMenuState(
        val visible: Boolean = false,
        val text: String = "",
        val dmid: Long = 0,
        val userHash: String = "", // 发送者标识 (可能不是纯数字 UID)
        val isSelf: Boolean = false, // 是否是自己发送的
        val voteCount: Int = 0,
        val hasLiked: Boolean = false,
        val voteLoading: Boolean = false,
        val canVote: Boolean = false,
        val tapAnchor: com.android.purebilibili.feature.video.danmaku.DanmakuTapAnchor? = null,
        val expandedActions: Boolean = false,
    )
    
    private val _danmakuMenuState = MutableStateFlow(DanmakuMenuState())
    val danmakuMenuState = _danmakuMenuState.asStateFlow()
    
    fun showDanmakuMenu(dmid: Long, text: String, userHash: String = "", isSelf: Boolean = false,
        tapAnchor: com.android.purebilibili.feature.video.danmaku.DanmakuTapAnchor? = null) {
        val supportsVote = dmid > 0L && currentCid > 0L
        danmakuThumbupJob?.cancel()
        val cachedVote = danmakuThumbupStates[currentCid to dmid]
        _danmakuMenuState.value = DanmakuMenuState(
            visible = true,
            text = text,
            dmid = dmid,
            userHash = userHash,
            isSelf = isSelf,
            voteCount = cachedVote?.likes ?: tapAnchor?.likeCount ?: 0,
            hasLiked = cachedVote?.liked ?: (dmid in _likedDanmakuIds.value),
            voteLoading = (currentCid to dmid) in pendingDanmakuLikes,
            canVote = supportsVote,
            tapAnchor = tapAnchor,
        )
        if (supportsVote && (currentCid to dmid) !in pendingDanmakuLikes) {
            refreshDanmakuThumbupState(dmid)
        }
        // 暂停播放 (可选，防止弹幕飘走)
        // if (exoPlayer?.isPlaying == true) exoPlayer?.pause()
    }
    
    fun expandDanmakuMenu() {
        _danmakuMenuState.update { it.copy(expandedActions = true) }
    }

    fun hideDanmakuMenu() {
        _danmakuMenuState.update { it.copy(visible = false) }
        // 恢复播放?
    }

    /** 已点赞弹幕的会话级集合，供点按菜单与弹幕列表共享点赞状态 */
    private var danmakuThumbupJob: Job? = null
    private val danmakuThumbupStates = mutableMapOf<Pair<Long, Long>, DanmakuThumbupState>()
    private val pendingDanmakuLikes = mutableSetOf<Pair<Long, Long>>()
    private val _likedDanmakuIds = MutableStateFlow<Set<Long>>(emptySet())
    val likedDanmakuIds = _likedDanmakuIds.asStateFlow()

    private fun refreshDanmakuThumbupState(dmid: Long) {
        if (dmid <= 0L || currentCid <= 0L) return

        val requestCid = currentCid
        danmakuThumbupJob?.cancel()
        danmakuThumbupJob = viewModelScope.launch {
            com.android.purebilibili.data.repository.DanmakuRepository
                .getDanmakuThumbupState(cid = requestCid, dmid = dmid)
                .onSuccess { thumbupState ->
                    if (currentCid != requestCid) return@onSuccess
                    danmakuThumbupStates[requestCid to dmid] = thumbupState
                    _likedDanmakuIds.update { if (thumbupState.liked) it + dmid else it - dmid }
                    _danmakuMenuState.update { current ->
                        if (!current.visible || current.dmid != dmid) current
                        else current.copy(
                            voteCount = thumbupState.likes,
                            hasLiked = thumbupState.liked,
                            voteLoading = false,
                            canVote = true
                        )
                    }
                }
                // 查询仅补充票数和已赞状态，失败不能判定该弹幕不支持点赞。
                .onFailure {
                    if (currentCid != requestCid) return@onFailure
                    _danmakuMenuState.update { current ->
                        if (!current.visible || current.dmid != dmid) current
                        else current.copy(voteLoading = false, canVote = true)
                    }
                }
        }
    }

    /**
     * 撤回弹幕
     * 仅能撤回自己 2 分钟内的弹幕，每天 3 次机会
     * 
     * @param dmid 弹幕 ID
     */
    fun recallDanmaku(dmid: Long) {
        if (currentCid == 0L) {
            viewModelScope.launch { toast(w10bStr(R.string.w10b_video_not_loaded, "视频未加载")) }
            return
        }
        
        viewModelScope.launch {
            com.android.purebilibili.data.repository.DanmakuRepository
                .recallDanmaku(cid = currentCid, dmid = dmid)
                .onSuccess { message ->
                    toast(message.ifEmpty { w10bStr(R.string.w10b_recall_success, "撤回成功") })
                }
                .onFailure { error ->
                    toast(error.message ?: w10bStr(R.string.w10b_recall_failed, "撤回失败"))
                }
        }
    }

    /**
     * 点赞弹幕
     * 
     * @param dmid 弹幕 ID
     * @param like true=点赞, false=取消点赞
     */
    fun likeDanmaku(dmid: Long, like: Boolean = true) {
        if (currentCid == 0L) {
            toast(w10bStr(R.string.w10b_video_not_loaded, "视频未加载"), PlayerToastPresentation.LikeFeedback)
            return
        }
        if (dmid <= 0L) {
            toast(w10bStr(R.string.w10b_danmaku_like_unsupported, "当前弹幕不支持点赞"), PlayerToastPresentation.LikeFeedback)
            return
        }

        val requestCid = currentCid
        val requestKey = requestCid to dmid
        if (!pendingDanmakuLikes.add(requestKey)) return
        // 停止旧状态查询，避免请求返回后覆盖这次点赞的结果。
        danmakuThumbupJob?.cancel()
        val wasLiked = dmid in _likedDanmakuIds.value
        _likedDanmakuIds.update { if (like) it + dmid else it - dmid }
        _danmakuMenuState.update { current ->
            if (!current.visible || current.dmid != dmid) current
            else current.copy(voteLoading = true)
        }
        
        viewModelScope.launch {
            try {
                com.android.purebilibili.data.repository.DanmakuRepository
                    .likeDanmaku(cid = requestCid, dmid = dmid, like = like)
                    .onSuccess { confirmedLike ->
                        if (currentCid != requestCid) return@onSuccess
                        val cachedVote = danmakuThumbupStates[requestKey]
                        val menu = _danmakuMenuState.value
                        val previousCount = cachedVote?.likes
                            ?: menu.takeIf { it.visible && it.dmid == dmid }?.voteCount ?: 0
                        val previousLike = cachedVote?.liked ?: wasLiked
                        val delta = when {
                            confirmedLike && !previousLike -> 1
                            !confirmedLike && previousLike -> -1
                            else -> 0
                        }
                        val updatedVote = DanmakuThumbupState(
                            likes = (previousCount + delta).coerceAtLeast(0),
                            liked = confirmedLike
                        )
                        danmakuThumbupStates[requestKey] = updatedVote
                        _likedDanmakuIds.update { if (confirmedLike) it + dmid else it - dmid }
                        _danmakuMenuState.update { current ->
                            if (!current.visible || current.dmid != dmid) current
                            else {
                                current.copy(
                                    hasLiked = updatedVote.liked,
                                    voteCount = updatedVote.likes,
                                    voteLoading = false,
                                    canVote = true
                                )
                            }
                        }
                        if (appContext?.let(com.android.purebilibili.core.store.SettingsManager::isLikeFeedbackBannerEnabledSync) == true) {
                            toast(
                                if (confirmedLike) w10bStr(R.string.w10b_liked, "已点赞") else w10bStr(R.string.w10b_unliked, "已取消点赞"),
                                PlayerToastPresentation.LikeFeedback,
                            )
                        }
                    }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        if (currentCid != requestCid) return@onFailure
                        _likedDanmakuIds.update { if (wasLiked) it + dmid else it - dmid }
                        _danmakuMenuState.update { current ->
                            if (!current.visible || current.dmid != dmid) current
                            else current.copy(voteLoading = false)
                        }
                        toast(error.message ?: w10bStr(R.string.w10b_op_failed, "操作失败"), PlayerToastPresentation.LikeFeedback)
                    }
            } finally {
                pendingDanmakuLikes.remove(requestKey)
            }
        }
    }

    /**
     * 举报弹幕
     * 
     * @param dmid 弹幕 ID
     * @param reason 举报原因: 1=违法/2=色情/3=广告/4=引战/5=辱骂/6=剧透/7=刷屏/8=其他
     */
    fun reportDanmaku(dmid: Long, reason: Int, content: String = "") {
        if (currentCid == 0L) {
            viewModelScope.launch { toast(w10bStr(R.string.w10b_video_not_loaded, "视频未加载")) }
            return
        }
        
        viewModelScope.launch {
            com.android.purebilibili.data.repository.DanmakuRepository
                .reportDanmaku(cid = currentCid, dmid = dmid, reason = reason, content = content)
                .onSuccess {
                    toast(w10bStr(R.string.w10b_report_success, "举报成功"))
                }
                .onFailure { error ->
                    toast(error.message ?: w10bStr(R.string.w10b_report_failed, "举报失败"))
                }
        }
    }
    
    // ========== 评论发送 ==========
    
    private val _commentInput = MutableStateFlow("")
    val commentInput = _commentInput.asStateFlow()
    
    private val _isSendingComment = MutableStateFlow(false)
    val isSendingComment = _isSendingComment.asStateFlow()
    
    private val _replyingToComment = MutableStateFlow<com.android.purebilibili.data.model.response.ReplyItem?>(null)
    val replyingToComment = _replyingToComment.asStateFlow()

    private val _commentMentionSearchState = MutableStateFlow(CommentMentionSearchUiState())
    val commentMentionSearchState = _commentMentionSearchState.asStateFlow()

    private var commentMentionSearchJob: Job? = null
    
    fun setCommentInput(text: String) {
        _commentInput.value = text
    }
    
    fun setReplyingTo(comment: com.android.purebilibili.data.model.response.ReplyItem?) {
        _replyingToComment.value = comment
    }
    
    fun clearReplyingTo() {
        _replyingToComment.value = null
    }

    fun searchCommentMentionUsers(query: String) {
        if (_commentMentionSearchState.value.query == query && commentMentionSearchJob?.isActive == true) return

        commentMentionSearchJob?.cancel()
        _commentMentionSearchState.update {
            it.copy(query = query, isLoading = true, errorMessage = null)
        }
        commentMentionSearchJob = viewModelScope.launch {
            if (query.isNotBlank()) {
                delay(250L)
            }
            com.android.purebilibili.data.repository.CommentRepository
                .searchMentionUsers(query)
                .onSuccess { users ->
                    _commentMentionSearchState.update {
                        if (it.query == query) {
                            it.copy(users = users, isLoading = false, errorMessage = null)
                        } else {
                            it
                        }
                    }
                }
                .onFailure { error ->
                    _commentMentionSearchState.update {
                        if (it.query == query) {
                            it.copy(
                                users = emptyList(),
                                isLoading = false,
                                errorMessage = error.message ?: w10bStr(R.string.w10b_search_friends_failed, "搜索@好友失败")
                            )
                        } else {
                            it
                        }
                    }
                }
        }
    }

    fun clearCommentMentionSearch() {
        commentMentionSearchJob?.cancel()
        _commentMentionSearchState.value = CommentMentionSearchUiState()
    }
    
    /**
     * 发送评论
     * @param inputMessage 可选直接传入的内容，如果不传则使用 state 中的内容
     */
    fun sendComment(
        inputMessage: String? = null,
        imageUris: List<Uri> = emptyList(),
        syncToDynamic: Boolean = false,
        targetAid: Long? = null
    ) {
        if (_isSendingComment.value) return
        if (inputMessage != null) {
            _commentInput.value = inputMessage
        }
        val current = _uiState.value as? VideoPlaybackUiState.Success
        val sendAid = resolveCommentSendTargetAid(
            requestedAid = targetAid,
            currentAid = current?.info?.aid
        ) ?: return
        val message = _commentInput.value.trim()
        
        if (message.isEmpty() && imageUris.isEmpty()) {
            viewModelScope.launch { toast(w10bStr(R.string.w10b_enter_comment_content, "请输入评论内容")) }
            return
        }

        // Capture before launching. The dialog can be dismissed/recomposed immediately after
        // this call; reading the StateFlow later used to lose the reply target and publish a
        // new root comment instead.
        val replyTo = _replyingToComment.value
        val sendAccount = com.android.purebilibili.core.store.TokenManager.accountIdentity.value
        ensureComposerDraftVideo()
        val draftState = _composerDrafts.value
        val sendVideoId = draftState.videoId
        val sendSessionId = draftState.comments.sessionId
        val sentDraft = draftState.comments.drafts[commentComposerDraftKey(replyTo?.rpid)]
        val outgoingMessage = resolveCommentReplyMessage(
            message = message,
            replyName = replyTo?.member?.uname,
            replyRoot = replyTo?.root
        )

        if (!_isSendingComment.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val (root, parent) = resolveCommentReplyTargets(
                    replyRpid = replyTo?.rpid,
                    replyRoot = replyTo?.root
                )
                val picturesResult = uploadCommentPictures(imageUris)
                if (sendAccount != com.android.purebilibili.core.store.TokenManager.accountIdentity.value) return@launch
                val pictures = picturesResult.getOrElse { uploadError ->
                    Logger.e(
                        "PlayerVM",
                        "Comment image upload failed: aid=$sendAid, imageCount=${imageUris.size}, message=${uploadError.message}",
                        uploadError
                    )
                    toast(uploadError.message ?: w10bStr(R.string.w10b_image_upload_failed, "图片上传失败"))
                    return@launch
                }

                com.android.purebilibili.data.repository.CommentRepository
                    .addComment(
                        aid = sendAid,
                        atNameToMid = sentDraft.mentionIdsFor(message),
                        message = outgoingMessage,
                        root = root,
                        parent = parent,
                        pictures = pictures,
                        syncToDynamic = syncToDynamic
                    )
                    .onSuccess { reply ->
                        if (sendAccount != com.android.purebilibili.core.store.TokenManager.accountIdentity.value) return@onSuccess
                        toast(if (replyTo != null) w10bStr(R.string.w10b_reply_success, "回复成功") else w10bStr(R.string.w10b_comment_success, "评论成功"))
                        val currentVideoId = (_uiState.value as? VideoPlaybackUiState.Success)
                            ?.info?.bvid.orEmpty()
                        val isSameVideo = currentVideoId.isBlank() || currentVideoId == sendVideoId
                        _composerDrafts.update { state ->
                            if (!isSameVideo || state.videoId != sendVideoId) state
                            else state.copy(
                                comments = state.comments.complete(
                                    sendSessionId,
                                    replyTo?.rpid,
                                    sentDraft
                                )
                            )
                        }
                        val activeDraftState = _composerDrafts.value
                        if (
                            isSameVideo &&
                            activeDraftState.videoId == sendVideoId &&
                            activeDraftState.comments.sessionId == sendSessionId
                        ) {
                            _commentInput.value = ""
                            _replyingToComment.value = null
                            _showCommentDialog.value = false
                            clearCommentMentionSearch()
                        }

                        // 通知 UI 刷新评论列表
                        _commentSentEvent.trySend(CommentSentEvent(
                            aid = sendAid,
                            account = sendAccount,
                            reply = reply?.let {
                                if (root > 0L) resolveSentSubReply(
                                    it, root, parent, replyTo, oid = sendAid, replyType = 1
                                ) else it.copy(oid = sendAid, replyType = 1)
                            }
                        ))
                    }
                    .onFailure { error ->
                        if (sendAccount != com.android.purebilibili.core.store.TokenManager.accountIdentity.value) return@onFailure
                        Logger.e(
                            "PlayerVM",
                            "Comment send failed: aid=$sendAid, root=$root, parent=$parent, pictureCount=${pictures.size}, message=${error.message}",
                            error
                        )
                        toast(error.message ?: w10bStr(R.string.w10b_send_failed, "发送失败"))
                    }
            } finally {
                _isSendingComment.value = false
            }
        }
    }

    private suspend fun uploadCommentPictures(imageUris: List<Uri>): Result<List<ReplyPicture>> {
        if (imageUris.isEmpty()) return Result.success(emptyList())
        val context = appContext ?: return Result.failure(Exception(w10bStr(R.string.w10b_app_context_unavailable, "应用上下文不可用")))
        val selectedUris = imageUris.take(9)
        return withContext(Dispatchers.IO) {
            runCatching {
                selectedUris.mapIndexed { index, uri ->
                    val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val fileName = queryDisplayName(context, uri)
                        ?: "comment_${System.currentTimeMillis()}_${index + 1}.jpg"

                    // 流式上传:空/15MB 校验在 CommentRepository 内完成,不再整文件读入内存。
                    val uploadResult = com.android.purebilibili.data.repository.CommentRepository
                        .uploadCommentImage(
                            fileName = fileName,
                            mimeType = mimeType,
                            resolver = context.contentResolver,
                            uri = uri
                        )
                    uploadResult.getOrElse { throw it }
                }
            }
        }
    }

    private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
                }
        }.getOrNull()
    }
    
    data class CommentSentEvent(
        val aid: Long,
        val account: com.android.purebilibili.core.store.AccountSessionIdentity,
        val reply: ReplyItem?
    )

    private val _commentSentEvent = Channel<CommentSentEvent>(
        capacity = resolvePlayerTransientEventChannelCapacity()
    )
    val commentSentEvent = _commentSentEvent.receiveAsFlow()

    
    // ========== Settings: Codec & Audio ==========
    
    // ========== Settings: Codec & Audio ==========
    
    // Preferences StateFlows (Initialized in initWithContext)
    private val _videoCodecPreference = MutableStateFlow("hev1")
    val videoCodecPreference = _videoCodecPreference.asStateFlow()

    private val _videoSecondCodecPreference = MutableStateFlow("avc1")
    val videoSecondCodecPreference = _videoSecondCodecPreference.asStateFlow()
    
    private val _audioQualityPreference = MutableStateFlow(-1)
    val audioQualityPreference = _audioQualityPreference.asStateFlow()
    private var premiumAudioFallbackInProgress = false
    private val playbackAudioSessionId = MutableStateFlow(C.AUDIO_SESSION_ID_UNSET)
    private var manualAudioQualitySwitchJob: Job? = null
    
    fun setVideoCodec(codec: String) {
        _videoCodecPreference.value = codec // Optimistic update
        viewModelScope.launch {
            appContext?.let { 
                com.android.purebilibili.core.store.SettingsManager.setVideoCodec(it, codec)
                // Reload to apply changes if playing
                reloadVideo()
            }
        }
    }

    fun setVideoSecondCodec(codec: String) {
        _videoSecondCodecPreference.value = codec // Optimistic update
        viewModelScope.launch {
            appContext?.let {
                com.android.purebilibili.core.store.SettingsManager.setVideoSecondCodec(it, codec)
                reloadVideo()
            }
        }
    }

    fun setAudioQuality(audioQuality: Int) {
        playbackRecoveryGeneration++
        manualAudioQualitySwitchJob?.cancel()
        val previousAudioQuality = _audioQualityPreference.value
        _audioQualityPreference.value = audioQuality
        Logger.d("VideoPlaybackViewModel", "🎵 setAudioQuality called with: $audioQuality")
        manualAudioQualitySwitchJob = viewModelScope.launch {
            val recoveryGeneration = playbackRecoveryGeneration
            val current = _uiState.value as? VideoPlaybackUiState.Success
            val player = exoPlayer
            if (current == null || player == null) {
                appContext?.let {
                    com.android.purebilibili.core.store.SettingsManager.setAudioQuality(it, audioQuality)
                }
                return@launch
            }

            val selectedOnRoute = AudioOutputRouteMonitor.currentForSession(player.audioSessionId)
            val switched = refreshPlaybackAudio(
                current = current,
                audioPreference = audioQuality,
                currentPos = player.currentPosition.coerceAtLeast(0L),
                playWhenReady = player.playWhenReady
            )
            if (!switched) {
                _audioQualityPreference.value = previousAudioQuality
                if (recoveryGeneration != playbackRecoveryGeneration || !isCurrentPlaybackSnapshot(current)) return@launch
                toast(w10bStr(R.string.w10b_audio_quality_switch_failed, "音质切换失败，请稍后重试"))
                return@launch
            }

            _uiState.update { state ->
                val latest = state as? VideoPlaybackUiState.Success ?: return@update state
                if (latest.info.bvid != current.info.bvid || latest.info.cid != current.info.cid) return@update state
                latest.copy(
                    preferredAudioQuality = audioQuality,
                    manualAudioQualityOutputDeviceId = selectedOnRoute.deviceId,
                )
            }
            appContext?.let {
                val updated = _uiState.value as? VideoPlaybackUiState.Success
                if (updated != null && updated.info.bvid == current.info.bvid && updated.info.cid == current.info.cid) {
                    MiniPlayerManager.getInstance(it).syncCurrentVideoInfo(updated, expectedPlayer = player)
                }
                com.android.purebilibili.core.store.SettingsManager.setAudioQuality(it, audioQuality)
            }
            val nextState = _uiState.value as? VideoPlaybackUiState.Success
            val selectedLabel = nextState?.availableAudioQualities
                ?.firstOrNull { it.preferenceId == nextState.selectedAudioQuality }
                ?.label
                ?: when (nextState?.selectedAudioQuality) {
                    30250, 30255 -> w10bStr(R.string.w10b_audio_atmos, "杜比全景声")
                    30251 -> w10bStr(R.string.w10b_audio_hires, "Hi-Res 无损")
                    else -> "AAC"
                }
            val message = when (nextState?.audioFallbackReason) {
                AudioFallbackReason.SPEED_INCOMPATIBLE ->
                    w10bStr(R.string.w10b_audio_fallback_speed_fmt, "当前倍速暂不支持所选音质，已临时使用 $selectedLabel", selectedLabel)
                AudioFallbackReason.REQUESTED_UNAVAILABLE ->
                    w10bStr(R.string.w10b_audio_fallback_video_fmt, "当前视频不支持所选音质，已使用 $selectedLabel", selectedLabel)
                AudioFallbackReason.DECODER_ERROR ->
                    w10bStr(R.string.w10b_audio_fallback_device_fmt, "当前设备无法稳定解码所选音质，已临时使用 $selectedLabel", selectedLabel)
                AudioFallbackReason.NO_PLAYABLE_AUDIO ->
                    w10bStr(R.string.w10b_no_audio_track, "当前视频没有可用音轨")
                null -> w10bStr(R.string.w10b_switched_badge_fmt, "✓ 已切换至 $selectedLabel", selectedLabel)
            }
            toast(message, PlayerToastPresentation.CenteredHighlight)
        }
    }

    internal fun fallbackFromPremiumAudioPlaybackError() {
        if (premiumAudioFallbackInProgress) return

        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val player = exoPlayer ?: return
        val hasStandardAudio = current.availableAudioQualities.any { option ->
            option.kind == AudioStreamKind.STANDARD
        }
        if (!hasStandardAudio) {
            player.pause()
            viewModelScope.launch {
                toast(w10bStr(R.string.w10b_hires_decode_no_aac, "当前设备无法解码该 Hi-Res 音轨，且没有可回退的 AAC 音轨"))
            }
            return
        }

        val requestedAudioQuality = current.requestedAudioQuality
        val recoveryGeneration = playbackRecoveryGeneration
        val currentPos = player.currentPosition.coerceAtLeast(0L)
        val playWhenReady = resolvePlaybackIntentForSourceReplacement(
            playWhenReady = player.playWhenReady,
            isPlaying = player.isPlaying
        )
        premiumAudioFallbackInProgress = true
        playbackCdnFallbackJob?.cancel()
        playbackCdnFallbackJob = null
        playbackCdnFallbackState = PlaybackCdnFallbackState.Inactive

        viewModelScope.launch {
            try {
                val switched = refreshPlaybackAudio(
                    current = current,
                    audioPreference = AUDIO_QUALITY_AUTO,
                    currentPos = currentPos,
                    playWhenReady = playWhenReady
                )
                var fallbackSucceeded = false
                if (switched) {
                    _uiState.update { state ->
                        val updated = state as? VideoPlaybackUiState.Success ?: return@update state
                        val selectedKind = updated.availableAudioQualities
                            .firstOrNull { it.preferenceId == updated.selectedAudioQuality }?.kind
                        if (selectedKind == AudioStreamKind.STANDARD) {
                            fallbackSucceeded = true
                            updated.copy(
                                requestedAudioQuality = requestedAudioQuality,
                                audioFallbackReason = AudioFallbackReason.DECODER_ERROR
                            )
                        } else {
                            updated
                        }
                    }
                }
                if (fallbackSucceeded) {
                    toast(
                        w10bStr(R.string.w10b_hires_fallback_aac, "当前设备无法稳定解码 Hi-Res，已临时切换至 AAC"),
                        PlayerToastPresentation.CenteredHighlight
                    )
                } else if ((switched || recoveryGeneration == playbackRecoveryGeneration) && isCurrentPlaybackSnapshot(current)) {
                    player.pause()
                    toast(w10bStr(R.string.w10b_hires_aac_both_failed, "Hi-Res 解码失败，AAC 回退也未能完成"))
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("PlayerVM", "Hi-Res audio fallback failed: ${error.message}")
                if (recoveryGeneration == playbackRecoveryGeneration && isCurrentPlaybackSnapshot(current)) {
                    player.pause()
                    toast(w10bStr(R.string.w10b_hires_aac_both_failed, "Hi-Res 解码失败，AAC 回退也未能完成"))
                }
            } finally {
                premiumAudioFallbackInProgress = false
            }
        }
    }

    //  相互作用
    
    //  稍后再看
    fun toggleWatchLater() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val requestToken = currentLoadRequestToken
        viewModelScope.launch {
            interactionUseCase.toggleWatchLater(current.info.aid, current.isInWatchLater, current.info.bvid)
                .onSuccess { inWatchLater ->
                    _uiState.update { latest ->
                        if (latest is VideoPlaybackUiState.Success && currentLoadRequestToken == requestToken &&
                            latest.info.bvid == current.info.bvid && latest.info.cid == current.info.cid) {
                            latest.copy(isInWatchLater = inWatchLater)
                        } else latest
                    }
                    toast(if (inWatchLater) w10bStr(R.string.w10b_watch_later_added, "已添加到稍后再看") else w10bStr(R.string.w10b_removed_watch_later, "已从稍后再看移除"))
                }
                .onFailure { toast(it.message ?: w10bStr(R.string.w10b_op_failed, "操作失败")) }
        }
    }

    /**
     * 首帧优先：播放启动后异步补齐交互态与 VIP 状态，避免阻塞自动播放。
     */
    private fun refreshDeferredPlaybackSignals(
        bvid: String,
        aid: Long,
        ownerMid: Long,
        requestToken: Long
    ) {
        if (currentLoadRequestToken != requestToken) return
        val repository = com.android.purebilibili.data.repository.ActionRepository
        val session = repository.interactionSession()
        val followVersion = repository.followStatusVersion(ownerMid)
        val likeVersion = repository.likeStatusVersion(aid)
        viewModelScope.launch(Dispatchers.IO) {
            launch {
                queryVideoInteractionStatusWithRetry(
                    isCurrent = {
                        currentLoadRequestToken == requestToken && repository.interactionSession() == session &&
                            repository.followStatusVersion(ownerMid) == followVersion
                    },
                    query = { repository.queryFollowStatus(ownerMid) },
                ).onSuccess { following ->
                    withContext(Dispatchers.Main.immediate) {
                        if (currentLoadRequestToken != requestToken || repository.interactionSession() != session ||
                            repository.followStatusVersion(ownerMid) != followVersion) return@withContext
                        _uiState.update { state ->
                            val success = state as? VideoPlaybackUiState.Success ?: return@update state
                            if (success.info.bvid != bvid || success.info.aid != aid || success.info.owner.mid != ownerMid) return@update state
                            success.copy(isFollowing = following, followStatusKnown = true,
                                followingMids = if (following) success.followingMids + ownerMid else success.followingMids - ownerMid)
                        }
                    }
                }
            }
            launch {
                queryVideoInteractionStatusWithRetry(
                    isCurrent = {
                        currentLoadRequestToken == requestToken && repository.interactionSession() == session &&
                            repository.likeStatusVersion(aid) == likeVersion
                    },
                    query = { repository.queryLikeStatus(aid) },
                ).onSuccess { liked ->
                    withContext(Dispatchers.Main.immediate) {
                        if (currentLoadRequestToken != requestToken || repository.interactionSession() != session ||
                            repository.likeStatusVersion(aid) != likeVersion) return@withContext
                        _uiState.update { state ->
                            val success = state as? VideoPlaybackUiState.Success ?: return@update state
                            if (success.info.bvid != bvid || success.info.aid != aid || success.info.owner.mid != ownerMid) state else success.copy(isLiked = liked, likeStatusKnown = true)
                        }
                    }
                }
            }
            val relationshipDeferred = async {
                com.android.purebilibili.feature.video.usecase.queryVideoEngagementRelationship(aid, bvid)
            }
            val watchLaterDeferred = async { com.android.purebilibili.data.repository.ActionRepository.checkWatchLaterStatus(aid) }
            val vipDeferred = async {
                if (com.android.purebilibili.data.repository.VideoRepository.isPlaybackVip()) {
                    true
                } else {
                    com.android.purebilibili.data.repository.VideoRepository.getPlaybackNavInfo()
                        .getOrNull()
                        ?.vip
                        ?.status == 1
                }
            }

            val relationship = relationshipDeferred.await().getOrNull()
            val fetchedWatchLater = watchLaterDeferred.await()
            val fetchedVip = vipDeferred.await()

            if (fetchedVip && !com.android.purebilibili.data.repository.VideoRepository.isUsingDedicatedPlaybackAccount()) {
                com.android.purebilibili.core.store.TokenManager.isVipCache = true
            }

            withContext(Dispatchers.Main.immediate) {
                _uiState.update { state ->
                    val success = state as? VideoPlaybackUiState.Success ?: return@update state
                    if (success.info.bvid != bvid || success.info.aid != aid || success.info.owner.mid != ownerMid) return@update state

                    if (currentLoadRequestToken != requestToken || repository.interactionSession() != session) return@update state

                    val updated = success.copy(
                        isVip = success.isVip || fetchedVip,
                        isInWatchLater = success.isInWatchLater || fetchedWatchLater,
                    )
                    if (relationship == null) updated else updated.copy(
                        relationshipStatusKnown = true,
                        interactionAccountSession = videoEngagementAccountScope(session),
                        isFavorited = relationship.favorite,
                        isDisliked = relationship.dislike,
                        coinCount = relationship.coin,
                        isLiked = if (repository.likeStatusVersion(aid) == likeVersion) relationship.like else success.isLiked,
                        likeStatusKnown = success.likeStatusKnown || repository.likeStatusVersion(aid) == likeVersion,
                        isFollowing = if (repository.followStatusVersion(ownerMid) == followVersion) relationship.attention else success.isFollowing,
                        followStatusKnown = success.followStatusKnown || repository.followStatusVersion(ownerMid) == followVersion,
                    )
                }
            }
        }
    }
    
    /**
     *  [新增] 检查特定用户的关注状态
     *  解决 loadFollowingMids 分页限制导致的状态不准问题
     */
    fun ensureFollowStatus(mid: Long, force: Boolean = false) {
        if (mid == 0L) return

        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        if (com.android.purebilibili.core.store.TokenManager.sessDataCache.isNullOrEmpty()) return
        if (!force && mid == current.info.owner.mid && current.followStatusKnown) return

        synchronized(followStatusCheckInFlight) {
            if (!force && followStatusCheckInFlight.contains(mid)) return
            followStatusCheckInFlight.add(mid)
        }

        val repository = com.android.purebilibili.data.repository.ActionRepository
        val requestToken = currentLoadRequestToken
        val session = repository.interactionSession()
        val version = repository.followStatusVersion(mid)
        val bvid = current.info.bvid
        viewModelScope.launch {
            try {
                repository.queryFollowStatus(mid).onSuccess { following ->
                    _uiState.update { state ->
                        val success = state as? VideoPlaybackUiState.Success ?: return@update state
                        if (currentLoadRequestToken != requestToken || success.info.bvid != bvid ||
                            success.info.aid != current.info.aid || success.info.owner.mid != current.info.owner.mid ||
                            repository.interactionSession() != session ||
                            repository.followStatusVersion(mid) != version) return@update state
                        val isOwner = success.info.owner.mid == mid
                        success.copy(
                            followingMids = if (following) success.followingMids + mid else success.followingMids - mid,
                            isFollowing = if (isOwner) following else success.isFollowing,
                            followStatusKnown = if (isOwner) true else success.followStatusKnown
                        )
                    }
                }.onFailure { error ->
                    Logger.e("PlayerVM", "Failed to check relation for mid=$mid", error)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } finally {
                synchronized(followStatusCheckInFlight) {
                    followStatusCheckInFlight.remove(mid)
                }
            }
        }
    }

    //  异步加载关注列表（用于推荐视频的已关注标签）
    private fun loadFollowingMids() {
        val repository = com.android.purebilibili.data.repository.ActionRepository
        val loginMid = com.android.purebilibili.core.store.TokenManager.midCache ?: return
        if (com.android.purebilibili.core.store.TokenManager.sessDataCache.isNullOrEmpty()) return
        val session = repository.interactionSession()
        val requestToken = currentLoadRequestToken
        val media = VideoUiWorkMedia(currentBvid, currentCid)
        val request = session to requestToken
        val followingRevision = repository.followingStatusRevision(session) ?: return
        if (followingMidsRequest == request) return
        val now = System.currentTimeMillis()
        val cacheValid = hasFollowingCache && cachedFollowingSession == session &&
            cachedFollowingRevision == followingRevision &&
            cachedFollowingOwnerMid == loginMid &&
            (now - cachedFollowingLoadedAtMs) in 0 until followingMidsCacheTtlMs

        fun applyMids(mids: Set<Long>) {
            repository.acceptFollowingSnapshot(session, followingRevision) {
                _uiState.update { state ->
                    if (state !is VideoPlaybackUiState.Success || currentLoadRequestToken != requestToken ||
                        repository.interactionSession() != session) state
                    else state.copy(followingMids = repository.mergeKnownFollowingMids(session, mids))
                }
            }
        }
        if (cacheValid) {
            applyMids(cachedFollowingMids)
            return
        }

        followingMidsRequest = request
        isFollowingMidsLoading = true
        viewModelScope.launch {
            try {
                val allMids = mutableSetOf<Long>()
                val pageSize = 50
                for (page in 1..4) {
                    if (currentLoadRequestToken != requestToken || repository.interactionSession() != session ||
                        repository.followingStatusRevision(session) != followingRevision) return@launch
                    val result = visibleVideoUiWork(requestToken, media) {
                        com.android.purebilibili.core.network.NetworkModule.api.getFollowings(loginMid, page, pageSize)
                    }
                    if (result.code != 0 || result.data == null) return@launch
                    val list = requireNotNull(result.data).list.orEmpty()
                    allMids.addAll(list.map { it.mid })
                    if (list.size < pageSize) break
                }
                if (currentLoadRequestToken != requestToken || repository.interactionSession() != session ||
                    repository.followingStatusRevision(session) != followingRevision) return@launch
                repository.acceptFollowingSnapshot(session, followingRevision) {
                    if (currentLoadRequestToken == requestToken && repository.interactionSession() == session) {
                        cachedFollowingOwnerMid = loginMid
                        cachedFollowingRevision = followingRevision
                        cachedFollowingSession = session
                        cachedFollowingMids = allMids.toSet()
                        cachedFollowingLoadedAtMs = System.currentTimeMillis()
                        hasFollowingCache = true
                        applyMids(allMids)
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.d("PlayerVM", " Failed to load following mids: ${e.message}")
            } finally {
                if (followingMidsRequest == request) {
                    followingMidsRequest = null
                    isFollowingMidsLoading = false
                }
            }
        }
    }
    
    //  异步加载视频标签
    private val _coverSavedShareEvents = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 4)
    val coverSavedShareEvents: SharedFlow<Pair<String, String>> = _coverSavedShareEvents.asSharedFlow()

    fun notifyCoverSaved(title: String, coverUrl: String) {
        _coverSavedShareEvents.tryEmit(title to coverUrl)
    }

    /**
     *  保存封面到相册
     */
    fun saveCover(context: android.content.Context) {
        val current = _uiState.value as? VideoPlaybackUiState.Success
        val coverUrl = current?.info?.pic ?: return
        val title = current.info.title
        
        viewModelScope.launch {
            val success = com.android.purebilibili.feature.download.DownloadManager.saveImageToGallery(context, coverUrl, title)
            if (success) notifyCoverSaved(title, coverUrl)
            else toast(w10bStr(R.string.w10b_save_failed, "保存失败"))
        }
    }

    /**
     *  下载音频
     */
    fun downloadAudio(context: android.content.Context) {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: run {
            toast(w10bStr(R.string.w10b_video_info_unavailable, "无法获取视频信息"))
            return
        }
        val audioUrl = current.audioUrl
        if (audioUrl.isNullOrEmpty()) {
            toast(w10bStr(R.string.w10b_audio_url_missing, "无法获取音频地址"))
            return
        }
        
        val candidate = com.android.purebilibili.feature.download.resolveBatchDownloadCandidate(
            info = current.info,
            targetBvid = current.info.bvid,
            targetCid = current.info.cid,
        )
        val task = com.android.purebilibili.feature.download.DownloadTask(
            aid = current.info.aid,
            bvid = current.info.bvid,
            cid = current.info.cid,
            title = current.info.title,
            episodeLabel = candidate?.label?.takeIf { it.isNotBlank() && it != current.info.title },
            groupKey = candidate?.groupKey?.takeIf { it.isNotBlank() }?.let { "$it:audio" },
            groupTitle = candidate?.groupTitle?.takeIf { it.isNotBlank() },
            episodeSortIndex = candidate?.episodeSortIndex ?: 0,
            episodeCount = candidate?.episodeCount ?: 1,
            cover = current.info.pic,
            ownerName = current.info.owner.name,
            ownerFace = current.info.owner.face,
            duration = candidate?.durationSeconds
                ?: exoPlayer?.duration?.toInt()?.div(1000)?.coerceAtLeast(0)
                ?: 0,
            quality = 0,
            qualityDesc = w10bStr(R.string.w10b_track_audio, "音频"),
            videoUrl = "",
            audioUrl = audioUrl,
            audioBackupUrls = current.cachedDashAudios.downloadAudioBackupUrls(audioUrl),
            isAudioOnly = true,
            isVerticalVideo = current.info.dimension?.isVertical == true,
            options = com.android.purebilibili.feature.download.DownloadOptions(
                includeDanmaku = false,
                includeSubtitle = false,
            ),
        )
        
        enqueueAudioDownload(task)
    }

    internal fun enqueueAudioDownload(task: com.android.purebilibili.feature.download.DownloadTask) {
        viewModelScope.launch {
            val started = com.android.purebilibili.feature.download.DownloadManager.addTask(task)
            if (started) {
                toast(w10bStr(R.string.w10b_audio_download_started, "已开始下载音频"))
            } else {
                toast(w10bStr(R.string.w10b_download_already_running_or_done, "该任务已在下载中或已完成"))
            }
        }
    }

    private fun loadOwnerStats(
        bvid: String,
        ownerMid: Long
    ) {
        if (ownerMid <= 0L) return
        val requestToken = currentLoadRequestToken
        val media = VideoUiWorkMedia(bvid, currentCid)
        viewModelScope.launch {
            visibleVideoUiWork(requestToken, media) {
                VideoRepository.getCreatorCardStats(ownerMid)
            }.onSuccess { stats ->
                _uiState.update { current ->
                    if (current is VideoPlaybackUiState.Success && current.info.bvid == bvid &&
                        current.info.owner.mid == ownerMid && currentLoadRequestToken == requestToken) {
                        current.copy(
                            ownerFollowerCount = stats.followerCount,
                            ownerVideoCount = stats.videoCount
                        )
                    } else {
                        current
                    }
                }
            }
        }
    }

    private fun loadVideoTags(bvid: String) {
        val requestToken = currentLoadRequestToken
        val media = VideoUiWorkMedia(bvid, currentCid)
        viewModelScope.launch {
            try {
                val response = visibleVideoUiWork(requestToken, media) {
                    com.android.purebilibili.core.network.NetworkModule.api.getVideoTags(
                        bvid = bvid,
                        cid = currentCid.takeIf { it > 0L },
                    )
                }
                if (response.code == 0 && response.data != null) {
                    val checkedResponseData = requireNotNull(response.data)
                    _uiState.update { current ->
                        if (current is VideoPlaybackUiState.Success && current.info.bvid == bvid) {
                            current.copy(videoTags = checkedResponseData)
                        } else current
                    }
                    MiniPlayerManager.getInstance(getApplication<Application>()).updateCachedVideoTags(bvid, checkedResponseData)
                    Logger.d("PlayerVM", "🏷️ Loaded ${checkedResponseData.size} video tags")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.d("PlayerVM", " Failed to load video tags: ${e.message}")
            }
        }
    }
    
    // 🖼️ 异步加载视频预览图数据（用于进度条拖动预览）
    private fun loadVideoshot(bvid: String, cid: Long) {
        val media = VideoUiWorkMedia(bvid, cid)
        if (videoshotRequest == media && videoshotJob?.isActive == true) return
        videoshotJob?.cancel()
        videoshotRequest = media
        val requestToken = currentLoadRequestToken
        videoshotJob = viewModelScope.launch {
            try {
                val videoshotData = visibleVideoUiWork(requestToken, media, VideoUiWorkKind.SEEK_PREVIEW) {
                    VideoRepository.getVideoshot(bvid, cid)
                }
                if (videoshotData != null && videoshotData.isValid) {
                    _uiState.update { current ->
                        if (current is VideoPlaybackUiState.Success &&
                            currentLoadRequestToken == requestToken &&
                            shouldApplyVideoshotResult(
                                currentState = current,
                                videoshotBvid = bvid,
                                videoshotCid = cid
                            )
                        ) {
                            current.copy(videoshotData = videoshotData)
                        } else current
                    }
                    Logger.d("PlayerVM", "🖼️ Loaded videoshot: ${videoshotData.image.size} images, ${videoshotData.index.size} frames")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.d("PlayerVM", "🖼️ Failed to load videoshot: ${e.message}")
            }
        }
    }
    
    private var onlineCountJob: Job? = null
    private val onlineCountRequest = MutableStateFlow<OnlineCountRequest?>(null)
    private val onlineCountConsumers = MutableStateFlow<Map<Any, OnlineCountMediaKey>>(emptyMap())
    private var playbackTransitionMonitorJob: Job? = null

    internal fun setOnlineCountConsumer(owner: Any, media: OnlineCountMediaKey?) {
        onlineCountConsumers.update { consumers ->
            if (media == null) consumers - owner else consumers + (owner to media)
        }
    }

    /** 后加载预算到期后才允许发起人数请求；开关关闭时仍保留当前内容身份。 */
    private fun bindOnlineCountRequest(bvid: String, cid: Long) {
        onlineCountRequest.value = OnlineCountRequest(OnlineCountMediaKey(bvid, cid), currentLoadRequestToken)
    }

    private fun observeOnlineCount(context: android.content.Context) {
        onlineCountJob?.cancel()
        onlineCountJob = viewModelScope.launch {
            SettingsManager.getShowOnlineCount(context).distinctUntilChanged().collectLatest { enabled ->
                if (!enabled) {
                    _uiState.update { state ->
                        if (state is VideoPlaybackUiState.Success) state.copy(onlineCount = "") else state
                    }
                    return@collectLatest
                }
                val visibleRequests = combine(
                    onlineCountRequest, onlineCountConsumers, backgroundStateFlow(), playbackSessionStore.state,
                ) { request, consumers, inBackground, session ->
                    visibleOnlineCountRequest(
                        request = request,
                        currentSession = OnlineCountRequest(
                            OnlineCountMediaKey(session.currentBvid, session.currentCid),
                            session.currentLoadRequestToken,
                        ),
                        visibleMedia = consumers.values,
                        isInBackground = inBackground,
                    )
                }
                observeOnlineCountRequests(
                    requests = visibleRequests,
                    load = { request ->
                        val response = com.android.purebilibili.core.network.NetworkModule.api.getOnlineCount(
                            request.media.bvid, request.media.cid,
                        )
                        val total = response.data?.total
                        if (response.code == 0 && !total.isNullOrBlank()) {
                            w10bStr(R.string.w10b_watching_now_fmt, "${total}人正在看", total.toString())
                        } else {
                            Logger.d("PlayerVM", "Online count unavailable: code=${response.code}")
                            null
                        }
                    },
                    onCount = { request, count ->
                        _uiState.update { state ->
                            if (state is VideoPlaybackUiState.Success &&
                                state.info.bvid == request.media.bvid && state.info.cid == request.media.cid &&
                                currentLoadRequestToken == request.requestToken &&
                                onlineCountConsumers.value.containsValue(request.media) &&
                                !BackgroundManager.isInBackground
                            ) state.copy(onlineCount = count) else state
                        }
                    },
                    onFailure = { error -> Logger.d("PlayerVM", "Failed to fetch online count: ${error.message}") },
                )
            }
        }
    }

    //  [新增] 异步加载播放器额外信息 (章节/看点 + BGM + 互动剧情图)
    /**
     * 官方 pbp 热度接口失效（404/空数据）时的兜底：用全部分段弹幕本地聚合密度曲线。
     * 仅在进度条热度曲线开关开启时执行；同一 cid 只构建一次。
     */
    private fun loadDanmakuDensityFallback(
        bvid: String,
        cid: Long,
        requestToken: Long,
    ) {
        if (densityFallbackLoadedCid == cid) return
        val state = _uiState.value as? VideoPlaybackUiState.Success ?: return
        if (state.info.bvid != bvid || state.info.cid != cid) return
        val durationSeconds = state.info.pages.firstOrNull { it.cid == cid }?.duration
            ?: state.info.pages.maxOfOrNull { it.duration } ?: 0L
        if (durationSeconds <= 0L) return
        densityFallbackJob?.cancel()
        densityFallbackJob = viewModelScope.launch {
            val appContextRef = appContext ?: getApplication<Application>()
            val enabled = SettingsManager.getProgressPeakDanmakuEnabled(appContextRef).first()
            if (!enabled) return@launch
            VideoRepository.getDanmakuDensityProgressData(cid = cid, durationSeconds = durationSeconds)
                .onSuccess { localData ->
                    if (shouldApplyPlayerInfoResult(
                            activeRequestToken = currentLoadRequestToken,
                            resultRequestToken = requestToken,
                            expectedBvid = bvid,
                            expectedCid = cid,
                            currentBvid = currentBvid,
                            currentCid = currentCid
                        )
                    ) {
                        densityFallbackLoadedCid = cid
                        _pbpProgressData.value = localData
                        Logger.d(
                            "PlayerVM",
                            "📈 Loaded local danmaku density: step=${localData.stepSeconds}s points=${localData.values.size}"
                        )
                    }
                }
                .onFailure { error ->
                    Logger.d("PlayerVM", "📈 Local danmaku density failed: ${error.message}")
                }
        }
    }

    private fun loadPlayerInfo(
        bvid: String,
        cid: Long,
        preferredEdgeId: Long? = null,
        requestToken: Long = currentLoadRequestToken
    ) {
        Logger.d(
            "PlayerVM",
            "SUB_DBG loadPlayerInfo start: request=$bvid/$cid, token=$requestToken, current=$currentBvid/$currentCid"
        )
        playerInfoJob?.cancel()
        officialVibrationTrackPlayer.clear()
        _pbpProgressData.value = null
        densityFallbackJob?.cancel()
        densityFallbackLoadedCid = 0L
        playerInfoJob = viewModelScope.launch {
            try {
                val account = TokenManager.accountIdentity.value
                val result = VideoRepository.getPlayerInfo(bvid, cid)

                result.onSuccess { data ->
                    if (!shouldApplyPlayerInfoResult(
                            activeRequestToken = currentLoadRequestToken,
                            resultRequestToken = requestToken,
                            expectedBvid = bvid,
                            expectedCid = cid,
                            currentBvid = currentBvid,
                            currentCid = currentCid
                        )
                    ) {
                        Logger.d("PlayerVM", "📖 Ignore stale player info by token/context: bvid=$bvid cid=$cid")
                        return@onSuccess
                    }

                    val currentState = _uiState.value as? VideoPlaybackUiState.Success
                    if (currentState == null ||
                        currentState.info.bvid != bvid ||
                        currentState.info.cid != cid
                    ) {
                        Logger.d("PlayerVM", "📖 Ignore stale player info by ui state: bvid=$bvid cid=$cid")
                        return@onSuccess
                    }

                    // 单曲和多曲属于同一展示槽，等曲目齐备后一次发布。
                    launch {
                        val bgmList = if (currentState.info.aid > 0L) {
                            ViewGrpcRepository.getBgmList(currentState.info.aid, bvid, cid)
                                .getOrDefault(emptyList())
                        } else emptyList()
                        _uiState.update { state ->
                            if (currentLoadRequestToken == requestToken &&
                                state is VideoPlaybackUiState.Success &&
                                state.info.bvid == bvid && state.info.cid == cid
                            ) {
                                state.copy(
                                    bgmInfo = data.bgmInfo ?: state.bgmInfo,
                                    bgmInfoList = bgmList.ifEmpty { state.bgmInfoList },
                                )
                            } else state
                        }
                    }

                    // 已有人数作为首帧种子；晚到的详情只补未知值，不覆盖人数接口的新结果。
                    data.onlineCount?.let { count ->
                        if (appContext?.let(SettingsManager::getShowOnlineCountSync) == true) {
                            _uiState.update { state ->
                                if (state is VideoPlaybackUiState.Success && state.info.bvid == bvid &&
                                    state.info.cid == cid && state.onlineCount.isBlank()
                                ) state.copy(onlineCount = w10bStr(R.string.w10b_watching_now_fmt, "${count}人正在看", count.toString())) else state
                            }
                        }
                    }

                    // 观看分 P 记录由播放器信息补齐，异步到达不能恢复已关闭或已切分 P 的提示。
                    val lastPlayCid = data.lastPlayCid
                    if (lastPlayCid != null && cid == initialPartResumeNoticeCid &&
                        dismissedPartResumeNoticeToken != requestToken
                    ) {
                        val notice = resolvePartResumeNotice(
                            requestToken = requestToken,
                            info = currentState.info,
                            lastPlayCid = lastPlayCid,
                            requestedCid = playbackSessionState.currentRequest?.cid ?: 0L,
                            noticeEnabled = appContext?.let {
                                SettingsManager.getShowContinuePartNoticeSync(it)
                            } ?: true,
                        )
                        _uiState.update { latest ->
                            if (latest is VideoPlaybackUiState.Success &&
                                latest.info.bvid == bvid && latest.info.cid == cid
                            ) latest.copy(partResumeNotice = notice) else latest
                        }
                    }

                    data.vibrationFileUrl?.let { vibrationUrl ->
                        officialVibrationTrackPlayer.load(bvid, cid, vibrationUrl)
                    }

                    // 1. 处理章节信息
                    val points = data.viewPoints
                    companionSource = CompanionSource(bvid, cid, account, data.subtitle?.subtitles.orEmpty(), points)
                    _viewPoints.value = points
                    if (points.isNotEmpty()) {
                        Logger.d("PlayerVM", "📖 Loaded ${points.size} chapter points")
                    }
                    if (account == TokenManager.accountIdentity.value) {
                        publishLocalSponsorVideoContext(currentState.info, viewPoints = points, account = account)
                        refreshActiveLocalSponsorSession()
                    }

                    VideoRepository.getPbpProgressData(
                        bvid = bvid,
                        cid = cid,
                        aid = currentState.info.aid
                    ).onSuccess { pbpData ->
                        if (shouldApplyPlayerInfoResult(
                                activeRequestToken = currentLoadRequestToken,
                                resultRequestToken = requestToken,
                                expectedBvid = bvid,
                                expectedCid = cid,
                                currentBvid = currentBvid,
                                currentCid = currentCid
                            ) && pbpData.values.isNotEmpty()
                        ) {
                            _pbpProgressData.value = pbpData
                            Logger.d(
                                "PlayerVM",
                                "📈 Loaded PBP progress: step=${pbpData.stepSeconds}s points=${pbpData.values.size}"
                            )
                        } else if (shouldApplyPlayerInfoResult(
                                activeRequestToken = currentLoadRequestToken,
                                resultRequestToken = requestToken,
                                expectedBvid = bvid,
                                expectedCid = cid,
                                currentBvid = currentBvid,
                                currentCid = currentCid
                            )
                        ) {
                            // 官方 pbp 接口已 404 / 返回空数据：回落到本地弹幕密度聚合
                            loadDanmakuDensityFallback(
                                bvid = bvid,
                                cid = cid,
                                requestToken = requestToken,
                            )
                        }
                    }.onFailure { e ->
                        if (shouldApplyPlayerInfoResult(
                                activeRequestToken = currentLoadRequestToken,
                                resultRequestToken = requestToken,
                                expectedBvid = bvid,
                                expectedCid = cid,
                                currentBvid = currentBvid,
                                currentCid = currentCid
                            )
                        ) {
                            _pbpProgressData.value = null
                            Logger.d("PlayerVM", "📈 PBP unavailable (${e.message}), falling back to local danmaku density")
                            loadDanmakuDensityFallback(
                                bvid = bvid,
                                cid = cid,
                                requestToken = requestToken,
                            )
                        } else {
                            Logger.d("PlayerVM", "📈 Failed to load PBP progress: ${e.message}")
                        }
                    }

                    // 字幕信息（优先中文主字幕 + 英文副字幕）
                    if (isSubtitleFeatureEnabledForUser()) {
                        loadSubtitleTracksFromPlayerInfo(
                            bvid = bvid,
                            cid = cid,
                            subtitles = data.subtitle?.subtitles.orEmpty(),
                            preferredPrimaryLanguage = data.subtitle?.lan,
                            requestToken = requestToken
                        )
                    } else {
                        clearSubtitleTracksForCurrentVideo(bvid = bvid, cid = cid)
                    }

                    // 3.5 BPX player.track 扩展：并行拉取外挂章节标记与外挂字幕轨（防过期串台）
                    loadBpxPlayerTrackExtensions(
                        bvid = bvid,
                        aid = currentState.info.aid,
                        cid = cid,
                        title = currentState.info.title,
                        desc = currentState.info.desc,
                        durationSec = (currentState.info.pages.firstOrNull { it.cid == cid }?.duration ?: 0).toLong(),
                        requestToken = requestToken,
                    )

                    // 4. 互动剧情图（对齐 PiliPlus：同一互动视频切换分支 cid 时保留已有 graphVersion）
                    val current = _uiState.value as? VideoPlaybackUiState.Success
                    val reportedGraphVersion = data.interaction?.graphVersion?.takeIf { it > 0L }
                    if (reportedGraphVersion != null) {
                        interactiveGraphVersion = reportedGraphVersion
                    } else if (current?.info?.bvid != bvid || current.info.isInteractiveVideo != true) {
                        interactiveGraphVersion = 0L
                    }
                    val shouldEnableInteractive = current != null &&
                        current.info.bvid == bvid &&
                        current.info.isInteractiveVideo &&
                        interactiveGraphVersion > 0L
                    if (shouldEnableInteractive) {
                        val edgeId = preferredEdgeId ?: interactiveCurrentEdgeId.takeIf { it > 0L }
                        loadInteractiveEdgeInfo(edgeId = edgeId)
                    } else {
                        clearInteractiveChoiceRuntime()
                    }
                }.onFailure { e ->
                    if (!shouldApplyPlayerInfoResult(
                            activeRequestToken = currentLoadRequestToken,
                            resultRequestToken = requestToken,
                            expectedBvid = bvid,
                            expectedCid = cid,
                            currentBvid = currentBvid,
                            currentCid = currentCid
                        )
                    ) {
                        Logger.d("PlayerVM", "📖 Ignore stale player info failure: bvid=$bvid cid=$cid")
                        return@onFailure
                    }
                    Logger.d("PlayerVM", "📖 Failed to load player info: ${e.message}")
                    Logger.d(
                        "PlayerVM",
                        "SUB_DBG playerInfo failed: bvid=$bvid, cid=$cid, token=$requestToken, err=${e.message}"
                    )
                    _viewPoints.value = emptyList()
                    _pbpProgressData.value = null
                    clearSubtitleTracksForCurrentVideo(bvid = bvid, cid = cid)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (!shouldApplyPlayerInfoResult(
                        activeRequestToken = currentLoadRequestToken,
                        resultRequestToken = requestToken,
                        expectedBvid = bvid,
                        expectedCid = cid,
                        currentBvid = currentBvid,
                        currentCid = currentCid
                    )
                ) {
                    Logger.d("PlayerVM", "📖 Ignore stale player info exception: bvid=$bvid cid=$cid")
                    return@launch
                }
                Logger.d("PlayerVM", "📖 Exception loading player info: ${e.message}")
                Logger.d(
                    "PlayerVM",
                    "SUB_DBG playerInfo exception: bvid=$bvid, cid=$cid, token=$requestToken, err=${e.message}"
                )
                _viewPoints.value = emptyList()
                _pbpProgressData.value = null
                clearSubtitleTracksForCurrentVideo(bvid = bvid, cid = cid)
            }
        }
    }

    private fun clearSubtitleTracksForCurrentVideo(bvid: String, cid: Long) {
        if (currentBvid == bvid && currentCid == cid) {
            subtitleLoadToken += 1
        }
        _uiState.update { current ->
            if (current is VideoPlaybackUiState.Success &&
                current.info.bvid == bvid &&
                current.info.cid == cid
            ) {
                current.copy(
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
            } else {
                current
            }
        }
    }

    private fun dispatchBpxPlayerEvent(eventName: String) {
        if (!bpxPlayerControlHost.hasEnabledControllers()) return
        val context = appContext ?: return
        val player = exoPlayer ?: return
        val info = (_uiState.value as? VideoPlaybackUiState.Success)?.info ?: return
        val expectedBvid = info.bvid
        val expectedCid = info.cid
        val expectedToken = currentLoadRequestToken
        val durationSec = (info.pages.firstOrNull { it.cid == expectedCid }?.duration ?: 0).toLong()
        val posMs = player.currentPosition.coerceAtLeast(0L)
        val rate = player.playbackParameters.speed
        val playing = player.isPlaying
        viewModelScope.launch {
            bpxPlayerControlHost.dispatch(
                context = context,
                eventName = eventName,
                bvid = expectedBvid,
                aid = info.aid,
                cid = expectedCid,
                durationSec = durationSec,
                positionMs = posMs,
                rate = rate,
                isPlaying = playing,
                isStillCurrent = {
                    currentLoadRequestToken == expectedToken &&
                        currentBvid == expectedBvid &&
                        currentCid == expectedCid
                },
                onSeekMs = { targetMs -> exoPlayer?.seekTo(targetMs) },
                onSetRate = { targetRate -> exoPlayer?.setPlaybackSpeed(targetRate) },
                onPause = { exoPlayer?.pause() },
            )
        }
    }

    private fun startBpxPlayerPositionPollingIfNeeded() {
        if (!bpxPlayerControlHost.hasEnabledControllers()) return
        bpxPlayerPositionJob?.cancel()
        bpxPlayerPositionJob = viewModelScope.launch {
            while (exoPlayer?.isPlaying == true && bpxPlayerControlHost.hasEnabledControllers()) {
                kotlinx.coroutines.delay(com.android.purebilibili.core.plugin.bpx.BpxPlayerControlPolicy.POSITION_EVENT_INTERVAL_MS)
                dispatchBpxPlayerEvent("player.position")
            }
        }
    }

    private fun loadBpxPlayerTrackExtensions(
        bvid: String,
        aid: Long,
        cid: Long,
        title: String,
        desc: String,
        durationSec: Long,
        requestToken: Long,
    ) {
        val appContext = getApplication<Application>().applicationContext
        val key = BpxSubtitleKey(bvid, cid)
        viewModelScope.launch {
            val trackResult = com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime.runPlayerTracksFull(
                context = appContext,
                bvid = bvid,
                aid = aid,
                cid = cid,
                title = title,
                durationSec = durationSec,
                desc = desc,
            )
            if (!shouldApplyPlayerInfoResult(
                    activeRequestToken = currentLoadRequestToken,
                    resultRequestToken = requestToken,
                    expectedBvid = bvid,
                    expectedCid = cid,
                    currentBvid = currentBvid,
                    currentCid = currentCid,
                )
            ) {
                return@launch
            }

            if (key != BpxSubtitleKey(bvid, cid)) return@launch
            if (trackResult.markers.isNotEmpty()) {
                _viewPoints.update { existing ->
                    mergeBpxMarkersIntoViewPoints(
                        officialViewPoints = existing,
                        markers = trackResult.markers,
                        durationSec = durationSec,
                    )
                }
                Logger.d("PlayerVM", "✦ Merged ${trackResult.markers.size} BPX chapter markers for $bvid")
            }

            val bpxCues = mapBpxSubtitlesToCues(trackResult.subtitles)
            if (bpxCues.isNotEmpty()) {
                if (bpxExternalSubtitleCuesByVideo.size >= 4) {
                    bpxExternalSubtitleCuesByVideo.keys
                        .firstOrNull { it != key }
                        ?.let { bpxExternalSubtitleCuesByVideo.remove(it) }
                }
                bpxExternalSubtitleCuesByVideo[key] = bpxCues
                if (isSubtitleFeatureEnabledForUser()) {
                    val bpxTrack = buildBpxExternalSubtitleTrackMeta()
                    val bpxTrackKey = buildSubtitleTrackBindingKey(
                        subtitleId = bpxTrack.id,
                        subtitleIdStr = bpxTrack.idStr,
                        languageCode = bpxTrack.lan,
                        subtitleUrl = bpxTrack.subtitleUrl,
                    )
                    _uiState.update { state ->
                        if (state is VideoPlaybackUiState.Success &&
                            state.info.bvid == bvid &&
                            state.info.cid == cid
                        ) {
                            val mergedTracks = mergeBpxExternalSubtitleTrack(
                                existingTracks = state.subtitleTracks,
                                hasExternalCues = true,
                            )
                            val hasOfficialTracks = state.subtitleTracks.any {
                                it.subtitleUrl != BPX_EXTERNAL_SUBTITLE_URL
                            }
                            if (!hasOfficialTracks) {
                                state.copy(
                                    subtitleEnabled = true,
                                    subtitleOwnerBvid = bvid,
                                    subtitleOwnerCid = cid,
                                    subtitlePrimaryLanguage = bpxTrack.lan,
                                    subtitlePrimaryTrackKey = bpxTrackKey,
                                    subtitlePrimaryLikelyAi = false,
                                    subtitlePrimaryCues = bpxCues,
                                    subtitleTracks = mergedTracks,
                                )
                            } else {
                                state.copy(subtitleTracks = mergedTracks)
                            }
                        } else {
                            state
                        }
                    }
                    Logger.d("PlayerVM", "✦ Attached ${bpxCues.size} BPX external subtitle cues for $bvid")
                }
            }
        }
    }

    private fun mapSubtitleTracksForPlayback(subtitles: List<SubtitleItem>): List<SubtitleTrackMeta> {
        val tracks = mapPlayerInfoSubtitleTracks(subtitles)
        val dropped = subtitles.size - tracks.size
        if (dropped > 0) {
            Logger.d("PlayerVM", "SUB_DBG ignored $dropped invalid/untrusted subtitle tracks")
        }
        return tracks
    }

    private fun resolveSecondarySubtitleTrack(
        tracks: List<SubtitleTrackMeta>,
        primaryTrack: SubtitleTrackMeta
    ): SubtitleTrackMeta? {
        return tracks.firstOrNull { track ->
            track.lan.startsWith("en", ignoreCase = true) && track.trackKey != primaryTrack.trackKey
        } ?: tracks.firstOrNull { track ->
            track.trackKey != primaryTrack.trackKey
        }
    }

    fun selectSubtitleTrack(trackKey: String) {
        val current = _uiState.value as? VideoPlaybackUiState.Success
        val normalizedTrackKey = trackKey.trim()
        if (current == null || normalizedTrackKey.isBlank() || current.subtitleTracks.isEmpty() ||
            current.subtitleOwnerBvid != current.info.bvid || current.subtitleOwnerCid != current.info.cid) {
            return
        }

        loadSubtitleTracksFromPlayerInfo(
            bvid = current.info.bvid,
            cid = current.info.cid,
            subtitles = emptyList(),
            preferredPrimaryLanguage = null,
            requestToken = currentLoadRequestToken,
            precomputedTracks = current.subtitleTracks,
            selectedPrimaryTrackKey = normalizedTrackKey
        )
    }

    private fun loadSubtitleTracksFromPlayerInfo(
        bvid: String,
        cid: Long,
        subtitles: List<SubtitleItem>,
        preferredPrimaryLanguage: String? = null,
        requestToken: Long = currentLoadRequestToken,
        precomputedTracks: List<SubtitleTrackMeta>? = null,
        selectedPrimaryTrackKey: String? = null
    ) {
        val current = _uiState.value as? VideoPlaybackUiState.Success
        if (current == null || current.info.bvid != bvid || current.info.cid != cid) {
            return
        }
        if (!shouldApplyPlayerInfoResult(
                activeRequestToken = currentLoadRequestToken,
                resultRequestToken = requestToken,
                expectedBvid = bvid,
                expectedCid = cid,
                currentBvid = currentBvid,
                currentCid = currentCid
            )
        ) {
            return
        }

        val baseTracks = precomputedTracks ?: mapSubtitleTracksForPlayback(subtitles)
        val hasBpxCues = !bpxExternalSubtitleCuesByVideo[BpxSubtitleKey(bvid, cid)].isNullOrEmpty()
        val trackMetas = mergeBpxExternalSubtitleTrack(baseTracks, hasExternalCues = hasBpxCues)
        if (trackMetas.isEmpty()) {
            clearSubtitleTracksForCurrentVideo(bvid = bvid, cid = cid)
            return
        }

        val selectedPrimaryTrack = selectedPrimaryTrackKey
            ?.let { key -> trackMetas.firstOrNull { it.trackKey == key } }
        if (selectedPrimaryTrackKey != null && selectedPrimaryTrack == null) {
            AppStatusPillBus.showOrToast(getApplication(), w10bStr(R.string.w10b_subtitle_track_expired, "字幕轨道已失效，请重新选择"))
            return
        }
        val selection = resolveDefaultSubtitleLanguages(
            tracks = trackMetas,
            preferredPrimaryLanguage = preferredPrimaryLanguage
        )
        var primaryTrack = selectedPrimaryTrack
            ?: trackMetas.firstOrNull { it.lan == selection.primaryLanguage }
            ?: trackMetas.first()
        var secondaryTrack = if (selectedPrimaryTrack != null) {
            resolveSecondarySubtitleTrack(trackMetas, primaryTrack)
        } else {
            selection.secondaryLanguage
                ?.let { targetLan ->
                    trackMetas.firstOrNull { it.lan == targetLan && it.trackKey != primaryTrack.trackKey }
                }
                ?: resolveSecondarySubtitleTrack(trackMetas, primaryTrack)
        }
        var primaryTrackKey = buildSubtitleTrackBindingKey(
            subtitleId = primaryTrack.id,
            subtitleIdStr = primaryTrack.idStr,
            languageCode = primaryTrack.lan,
            subtitleUrl = primaryTrack.subtitleUrl
        )
        var secondaryTrackKey = secondaryTrack?.let {
            buildSubtitleTrackBindingKey(
                subtitleId = it.id,
                subtitleIdStr = it.idStr,
                languageCode = it.lan,
                subtitleUrl = it.subtitleUrl
            )
        }
        subtitleLoadToken += 1
        val currentToken = subtitleLoadToken

        if (!shouldApplySubtitleLoadResult(
                activeSubtitleToken = subtitleLoadToken,
                resultSubtitleToken = currentToken,
                expectedBvid = bvid,
                expectedCid = cid,
                currentBvid = currentBvid,
                currentCid = currentCid
            )
        ) {
            return
        }

        _uiState.update { state ->
            if (state is VideoPlaybackUiState.Success &&
                state.info.bvid == bvid &&
                state.info.cid == cid
            ) {
                state.copy(
                    subtitleEnabled = true,
                    subtitleOwnerBvid = bvid,
                    subtitleOwnerCid = cid,
                    subtitlePrimaryLanguage = primaryTrack.lan,
                    subtitleSecondaryLanguage = secondaryTrack?.lan,
                    subtitlePrimaryTrackKey = primaryTrackKey,
                    subtitleSecondaryTrackKey = secondaryTrackKey,
                    subtitleTracks = trackMetas,
                    subtitlePrimaryLikelyAi = isLikelyAiSubtitleTrack(primaryTrack),
                    subtitleSecondaryLikelyAi = secondaryTrack?.let(::isLikelyAiSubtitleTrack) ?: false,
                    subtitlePrimaryCues = emptyList(),
                    subtitleSecondaryCues = emptyList()
                )
            } else {
                state
            }
        }

        viewModelScope.launch {
            suspend fun fetchTrackCues(track: SubtitleTrackMeta): Result<List<SubtitleCue>> {
                if (track.subtitleUrl == BPX_EXTERNAL_SUBTITLE_URL) {
                    return Result.success(bpxExternalSubtitleCuesByVideo[BpxSubtitleKey(bvid, cid)].orEmpty())
                }
                return VideoRepository.getSubtitleCues(
                    subtitleUrl = track.subtitleUrl,
                    bvid = bvid,
                    cid = cid,
                    subtitleId = track.id,
                    subtitleIdStr = track.idStr,
                    subtitleLan = track.lan
                )
            }
            val initialSecondaryTrack = secondaryTrack
            val secondaryDeferred = async {
                initialSecondaryTrack?.let { track -> fetchTrackCues(track) } ?: Result.success(emptyList())
            }
            var primaryResult = fetchTrackCues(primaryTrack)
            var activeTrackMetas = trackMetas

            // 主轨就绪即可阅读；副轨下载或鉴权重试不阻塞主轨首次显示。
            fun publishPrimaryIfReady() {
                val cues = primaryResult.getOrNull()?.takeIf { it.isNotEmpty() } ?: return
                _uiState.update { state ->
                    if (state is VideoPlaybackUiState.Success &&
                        state.info.bvid == bvid && state.info.cid == cid &&
                        shouldApplySubtitleLoadResult(
                            activeSubtitleToken = subtitleLoadToken,
                            resultSubtitleToken = currentToken,
                            expectedBvid = bvid,
                            expectedCid = cid,
                            currentBvid = currentBvid,
                            currentCid = currentCid
                        )
                    ) {
                        state.copy(
                            subtitleEnabled = true,
                            subtitleOwnerBvid = bvid,
                            subtitleOwnerCid = cid,
                            subtitlePrimaryTrackKey = primaryTrackKey,
                            subtitlePrimaryLanguage = primaryTrack.lan,
                            subtitlePrimaryLikelyAi = isLikelyAiSubtitleTrack(primaryTrack),
                            subtitlePrimaryCues = cues,
                            subtitleTracks = activeTrackMetas
                        )
                    } else state
                }
            }
            publishPrimaryIfReady()
            var secondaryResult = secondaryDeferred.await()

            val shouldRetryWithFreshPlayerInfo = shouldRetrySubtitleLoadWithPlayerInfo(
                primaryResult.exceptionOrNull()?.message
            ) || shouldRetrySubtitleLoadWithPlayerInfo(
                secondaryResult.exceptionOrNull()?.message
            )
            if (shouldRetryWithFreshPlayerInfo) {
                Logger.d(
                    "PlayerVM",
                    "SUB_DBG subtitle load got auth-like failure, retry with refreshed player info: bvid=$bvid cid=$cid"
                )
                val refreshedTracks = VideoRepository.getPlayerInfo(bvid, cid)
                    .getOrNull()
                    ?.subtitle
                    ?.subtitles
                    .orEmpty()
                    .let(::mapSubtitleTracksForPlayback)
                if (refreshedTracks.isNotEmpty()) {
                    activeTrackMetas = refreshedTracks
                    val retryPrimaryTrack = refreshedTracks.firstOrNull { track ->
                        buildSubtitleTrackBindingKey(
                            subtitleId = track.id,
                            subtitleIdStr = track.idStr,
                            languageCode = track.lan,
                            subtitleUrl = track.subtitleUrl
                        ) == primaryTrackKey
                    } ?: refreshedTracks.firstOrNull { it.lan == primaryTrack.lan }
                    if (retryPrimaryTrack != null && primaryResult.isFailure) {
                        primaryTrack = retryPrimaryTrack
                        primaryTrackKey = buildSubtitleTrackBindingKey(
                            subtitleId = primaryTrack.id,
                            subtitleIdStr = primaryTrack.idStr,
                            languageCode = primaryTrack.lan,
                            subtitleUrl = primaryTrack.subtitleUrl
                        )
                        primaryResult = VideoRepository.getSubtitleCues(
                            subtitleUrl = primaryTrack.subtitleUrl,
                            bvid = bvid,
                            cid = cid,
                            subtitleId = primaryTrack.id,
                            subtitleIdStr = primaryTrack.idStr,
                            subtitleLan = primaryTrack.lan
                        )
                        publishPrimaryIfReady()
                    }

                    if (secondaryTrack != null) {
                        val retrySecondaryTrack = refreshedTracks.firstOrNull { track ->
                            buildSubtitleTrackBindingKey(
                                subtitleId = track.id,
                                subtitleIdStr = track.idStr,
                                languageCode = track.lan,
                                subtitleUrl = track.subtitleUrl
                            ) == secondaryTrackKey
                        } ?: refreshedTracks.firstOrNull { track ->
                            track.lan == secondaryTrack?.lan && track.trackKey != primaryTrack.trackKey
                        }
                        if (retrySecondaryTrack != null && secondaryResult.isFailure) {
                            secondaryTrack = retrySecondaryTrack
                            secondaryTrackKey = buildSubtitleTrackBindingKey(
                                subtitleId = retrySecondaryTrack.id,
                                subtitleIdStr = retrySecondaryTrack.idStr,
                                languageCode = retrySecondaryTrack.lan,
                                subtitleUrl = retrySecondaryTrack.subtitleUrl
                            )
                            secondaryResult = VideoRepository.getSubtitleCues(
                                subtitleUrl = retrySecondaryTrack.subtitleUrl,
                                bvid = bvid,
                                cid = cid,
                                subtitleId = retrySecondaryTrack.id,
                                subtitleIdStr = retrySecondaryTrack.idStr,
                                subtitleLan = retrySecondaryTrack.lan
                            )
                        }
                    }
                }
            }

            if (!shouldApplySubtitleLoadResult(
                    activeSubtitleToken = subtitleLoadToken,
                    resultSubtitleToken = currentToken,
                    expectedBvid = bvid,
                    expectedCid = cid,
                    currentBvid = currentBvid,
                    currentCid = currentCid
                )
            ) {
                return@launch
            }

            _uiState.update { state ->
                if (state is VideoPlaybackUiState.Success &&
                    state.info.bvid == bvid &&
                    state.info.cid == cid
                ) {
                    state.copy(
                        subtitlePrimaryTrackKey = primaryTrackKey,
                        subtitleSecondaryTrackKey = secondaryTrackKey,
                        subtitleTracks = activeTrackMetas,
                        subtitlePrimaryLikelyAi = isLikelyAiSubtitleTrack(primaryTrack),
                        subtitleSecondaryLikelyAi = secondaryTrack?.let(::isLikelyAiSubtitleTrack) ?: false
                    )
                } else {
                    state
                }
            }

            if (selectedPrimaryTrackKey != null && (primaryResult.isFailure || primaryResult.getOrNull().isNullOrEmpty())) {
                AppStatusPillBus.showOrToast(getApplication(), w10bStr(R.string.w10b_subtitle_load_retry, "字幕加载失败，请重新选择重试"))
            }
            val primaryCues = primaryResult.getOrElse {
                emptyList()
            }
            val secondaryCues = secondaryResult.getOrElse {
                emptyList()
            }

            val subtitleDecision = if (selectedPrimaryTrackKey != null) SubtitleTrackLoadDecision(
                primaryLanguage = primaryTrack.lan,
                secondaryLanguage = secondaryTrack?.lan,
                primaryLikelyAi = isLikelyAiSubtitleTrack(primaryTrack),
                secondaryLikelyAi = secondaryTrack?.let(::isLikelyAiSubtitleTrack) ?: false,
                primaryCues = primaryCues,
                secondaryCues = secondaryCues
            ) else resolveSubtitleTrackLoadDecision(
                primaryLanguage = primaryTrack.lan,
                primaryCues = primaryCues,
                primaryLikelyAi = isLikelyAiSubtitleTrack(primaryTrack),
                secondaryLanguage = secondaryTrack?.lan,
                secondaryCues = secondaryCues,
                secondaryLikelyAi = secondaryTrack?.let(::isLikelyAiSubtitleTrack) ?: false
            )

            var subtitleLogMessage: String? = null
            _uiState.update { state ->
                subtitleLogMessage = null
                val primaryMismatchReason = if (state is VideoPlaybackUiState.Success) {
                    resolveSubtitleTrackBindingMismatchReason(
                        expectedTrackKey = primaryTrackKey,
                        currentTrackKey = state.subtitlePrimaryTrackKey,
                        expectedLanguage = primaryTrack.lan,
                        currentLanguage = state.subtitlePrimaryLanguage
                    )
                } else {
                    "ui-not-success"
                }
                val secondaryMismatchReason = if (state is VideoPlaybackUiState.Success) {
                    resolveSubtitleTrackBindingMismatchReason(
                        expectedTrackKey = secondaryTrackKey,
                        currentTrackKey = state.subtitleSecondaryTrackKey,
                        expectedLanguage = secondaryTrack?.lan,
                        currentLanguage = state.subtitleSecondaryLanguage
                    )
                } else {
                    "ui-not-success"
                }
                if (state is VideoPlaybackUiState.Success &&
                    state.info.bvid == bvid &&
                    state.info.cid == cid &&
                    primaryMismatchReason == null &&
                    secondaryMismatchReason == null
                ) {
                    subtitleLogMessage = "SUB_DBG apply subtitle: owner=$bvid/$cid primaryLang=${subtitleDecision.primaryLanguage} secondaryLang=${subtitleDecision.secondaryLanguage} primaryCues=${subtitleDecision.primaryCues.size} secondaryCues=${subtitleDecision.secondaryCues.size}"
                    state.copy(
                        subtitleEnabled = subtitleDecision.primaryCues.isNotEmpty() ||
                            subtitleDecision.secondaryCues.isNotEmpty(),
                        subtitleOwnerBvid = bvid,
                        subtitleOwnerCid = cid,
                        subtitlePrimaryLanguage = subtitleDecision.primaryLanguage,
                        subtitleSecondaryLanguage = subtitleDecision.secondaryLanguage,
                        subtitlePrimaryTrackKey = if (subtitleDecision.primaryCues === secondaryCues && secondaryCues.isNotEmpty()) secondaryTrackKey else primaryTrackKey,
                        subtitleSecondaryTrackKey = if (subtitleDecision.secondaryLanguage == null) null else secondaryTrackKey,
                        subtitlePrimaryLikelyAi = subtitleDecision.primaryLikelyAi,
                        subtitleSecondaryLikelyAi = subtitleDecision.secondaryLikelyAi,
                        subtitlePrimaryCues = subtitleDecision.primaryCues,
                        subtitleSecondaryCues = subtitleDecision.secondaryCues
                    )
                } else {
                    if (state is VideoPlaybackUiState.Success &&
                        state.info.bvid == bvid &&
                        state.info.cid == cid
                    ) {
                        subtitleLogMessage = "SUB_DBG drop subtitle apply by binding: bvid=$bvid cid=$cid primary=${primaryMismatchReason ?: "ok"} secondary=${secondaryMismatchReason ?: "ok"}"
                    }
                    state
                }
            }
            subtitleLogMessage?.let { Logger.d("PlayerVM", it) }
        }
    }

    private fun clearInteractiveChoiceRuntime() {
        interactiveQuestionMonitorJob?.cancel()
        interactiveCountdownJob?.cancel()
        interactiveGraphVersion = 0L
        interactiveCurrentEdgeId = 0L
        interactivePausedByQuestion = false
        interactiveHiddenVariables.clear()
        interactiveEdgeStartPositionMs.clear()
        _interactiveChoicePanel.value = InteractiveChoicePanelUiState()
    }

    private suspend fun loadInteractiveEdgeInfo(edgeId: Long?) {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        if (!current.info.isInteractiveVideo || interactiveGraphVersion <= 0L) {
            clearInteractiveChoiceRuntime()
            return
        }

        VideoRepository.getInteractEdgeInfo(
            bvid = current.info.bvid,
            graphVersion = interactiveGraphVersion,
            edgeId = edgeId
        ).onSuccess { data ->
            processInteractiveEdgeData(current, data)
        }.onFailure { e ->
            Logger.w("PlayerVM", "Interactive edge load failed: ${e.message}")
        }
    }

    private fun processInteractiveEdgeData(
        current: VideoPlaybackUiState.Success,
        data: InteractEdgeInfoData
    ) {
        interactiveCurrentEdgeId = data.edgeId.takeIf { it > 0L } ?: interactiveCurrentEdgeId
        data.hiddenVars.forEach { variable ->
            val key = variable.idV2.ifBlank { variable.id }
            if (key.isNotBlank()) {
                interactiveHiddenVariables[key] = variable.value
            }
        }
        data.storyList.forEach { node ->
            if (node.edgeId > 0L && node.startPos >= 0L) {
                interactiveEdgeStartPositionMs[node.edgeId] = node.startPos
            }
        }

        if (data.isLeaf == 1) {
            _interactiveChoicePanel.value = InteractiveChoicePanelUiState()
            return
        }

        val questionWithChoices = data.edges?.questions
            ?.asSequence()
            ?.map { question -> question to buildInteractiveChoices(question, current.info.cid) }
            ?.firstOrNull { (_, choices) -> choices.isNotEmpty() }
            ?: run {
                _interactiveChoicePanel.value = InteractiveChoicePanelUiState()
                return
            }
        val question = questionWithChoices.first
        val uiChoices = questionWithChoices.second

        val resolvedEdgeId = data.edgeId.takeIf { it > 0L } ?: interactiveCurrentEdgeId
        val edgeStartMs = resolveInteractiveEdgeStartPositionMs(data, resolvedEdgeId)
        val absoluteTriggerMs = resolveInteractiveQuestionTriggerMsOrNull(edgeStartMs, question.startTimeR)
        val dimension = data.edges?.dimension

        scheduleInteractiveQuestion(
            edgeId = resolvedEdgeId,
            questionId = question.id,
            title = if (question.title.isBlank()) w10bStr(R.string.w10b_story_branch_title, "剧情分支") else question.title,
            questionType = question.type,
            triggerMs = absoluteTriggerMs,
            durationMs = normalizeInteractiveCountdownMs(question.duration),
            pauseVideo = question.pauseVideo == 1,
            sourceVideoWidth = dimension?.width ?: 0,
            sourceVideoHeight = dimension?.height ?: 0,
            choices = uiChoices
        )
    }

    private fun buildInteractiveChoices(
        question: InteractQuestion,
        currentCid: Long
    ): List<InteractiveChoiceUiModel> {
        return question.choices
            .filter { choice ->
                val resolvedEdgeId = resolveInteractiveChoiceEdgeId(
                    choiceEdgeId = choice.id,
                    platformAction = choice.platformAction
                )
                resolvedEdgeId != null &&
                    choice.isHidden != 1 &&
                    evaluateInteractiveChoiceCondition(
                        condition = choice.condition,
                        variables = interactiveHiddenVariables
                    )
            }
            .mapNotNull { choice ->
                val resolvedEdgeId = resolveInteractiveChoiceEdgeId(
                    choiceEdgeId = choice.id,
                    platformAction = choice.platformAction
                ) ?: return@mapNotNull null
                val resolvedCid = resolveInteractiveChoiceCid(
                    choiceCid = choice.cid,
                    platformAction = choice.platformAction,
                    currentCid = currentCid
                ) ?: return@mapNotNull null
                InteractiveChoiceUiModel(
                    edgeId = resolvedEdgeId,
                    cid = resolvedCid,
                    text = choice.option.ifBlank { w10bStr(R.string.w10b_continue_label, "继续") },
                    isDefault = choice.isDefault == 1,
                    nativeAction = choice.nativeAction,
                    x = choice.x.takeIf { it > 0 },
                    y = choice.y.takeIf { it > 0 },
                    textAlign = choice.textAlign
                )
            }
    }

    private fun resolveInteractiveEdgeStartPositionMs(
        data: InteractEdgeInfoData,
        edgeId: Long
    ): Long {
        val currentNodeStart = data.storyList
            .firstOrNull { it.isCurrent == 1 && it.startPos >= 0L }
            ?.startPos
        if (currentNodeStart != null) return currentNodeStart

        val edgeNodeStart = data.storyList
            .firstOrNull { it.edgeId == edgeId && it.startPos >= 0L }
            ?.startPos
        if (edgeNodeStart != null) return edgeNodeStart

        return interactiveEdgeStartPositionMs[edgeId]?.coerceAtLeast(0L) ?: 0L
    }

    private fun scheduleInteractiveQuestion(
        edgeId: Long,
        questionId: Long,
        title: String,
        questionType: Int,
        triggerMs: Long?,
        durationMs: Long?,
        pauseVideo: Boolean,
        sourceVideoWidth: Int,
        sourceVideoHeight: Int,
        choices: List<InteractiveChoiceUiModel>
    ) {
        interactiveQuestionMonitorJob?.cancel()
        interactiveCountdownJob?.cancel()
        _interactiveChoicePanel.value = InteractiveChoicePanelUiState(
            visible = false,
            title = title,
            edgeId = edgeId,
            questionId = questionId,
            questionType = questionType,
            choices = choices,
            remainingMs = durationMs,
            pauseVideo = pauseVideo,
            sourceVideoWidth = sourceVideoWidth,
            sourceVideoHeight = sourceVideoHeight
        )

        if (triggerMs == null) {
            // start_time_r < 0：等待播放到达 STATE_ENDED 时由结束事件触发显示。
            if (exoPlayer?.playbackState == Player.STATE_ENDED) {
                showInteractiveChoicePanel(durationMs = durationMs, pauseVideo = false)
            }
            return
        }

        interactiveQuestionMonitorJob = viewModelScope.launch {
            while (true) {
                val current = _uiState.value as? VideoPlaybackUiState.Success ?: return@launch
                if (current.info.cid != currentCid) return@launch
                val currentPosition = playbackUseCase.getCurrentPosition().coerceAtLeast(0L)
                if (shouldTriggerInteractiveQuestion(currentPosition, triggerMs)) {
                    showInteractiveChoicePanel(durationMs = durationMs, pauseVideo = pauseVideo)
                    return@launch
                }
                delay(
                    resolveInteractiveQuestionPollingIntervalMs(
                        currentPositionMs = currentPosition,
                        triggerTimeMs = triggerMs,
                        isPlaying = exoPlayer?.isPlaying == true
                    )
                )
            }
        }
    }

    private fun showInteractiveChoicePanel(durationMs: Long?, pauseVideo: Boolean) {
        if (pauseVideo) {
            exoPlayer?.pause()
            interactivePausedByQuestion = true
        } else {
            interactivePausedByQuestion = false
        }
        _interactiveChoicePanel.update { panel ->
            panel.copy(visible = true, remainingMs = durationMs)
        }

        if (durationMs == null) return
        interactiveCountdownJob?.cancel()
        interactiveCountdownJob = viewModelScope.launch {
            val startAt = System.currentTimeMillis()
            while (true) {
                val elapsed = System.currentTimeMillis() - startAt
                val remaining = (durationMs - elapsed).coerceAtLeast(0L)
                _interactiveChoicePanel.update { panel ->
                    if (!panel.visible) panel else panel.copy(remainingMs = remaining)
                }
                if (remaining <= 0L) break
                delay(resolveInteractiveCountdownUpdateIntervalMs(remainingMs = remaining).coerceAtMost(remaining))
            }

            val panel = _interactiveChoicePanel.value
            if (!panel.visible) return@launch
            val autoChoice = resolveInteractiveAutoChoice(panel.choices)
            if (autoChoice != null) {
                selectInteractiveChoice(autoChoice.edgeId, autoChoice.cid)
            } else {
                dismissInteractiveChoicePanel()
            }
        }
    }

    // [新增] 加载 AI 视频总结
    private fun loadAiSummary(
        bvid: String,
        cid: Long,
        upMid: Long
    ) {
        aiSummaryJob?.cancel()
        val requestToken = currentLoadRequestToken
        val media = VideoUiWorkMedia(bvid, cid)
        aiSummaryJob = viewModelScope.launch {
            var queuedRetryCount = 0
            var requestRetryCount = 0
            val loadingPrompt = initialAiSummaryPromptState()
            _uiState.update { current ->
                if (
                    current is VideoPlaybackUiState.Success &&
                    current.info.bvid == bvid && current.info.cid == cid && currentLoadRequestToken == requestToken &&
                    current.aiSummary?.modelResult == null
                ) {
                    current.copy(aiSummaryPrompt = loadingPrompt)
                } else current
            }

            while (true) {
                try {
                    val account = TokenManager.accountIdentity.value
                    val result = visibleVideoUiWork(requestToken, media, VideoUiWorkKind.AI_SUMMARY) {
                        VideoRepository.getAiSummary(bvid, cid, upMid)
                    }
                    var shouldPollAgain = false
                    var nextDelayMs = 0L
                    var completedQueuedRetry = false
                    var completedRequestRetry = false

                    result.onSuccess { response ->
                        val diagnosis =
                            com.android.purebilibili.data.repository.diagnoseAiSummaryResponse(response)
                        when {
                            diagnosis.status ==
                                com.android.purebilibili.data.repository.AiSummaryFetchStatus.AVAILABLE &&
                                response.data != null -> {
                                _uiState.update { current ->
                                    if (current is VideoPlaybackUiState.Success && current.info.bvid == bvid && current.info.cid == cid && currentLoadRequestToken == requestToken) {
                                        current.copy(
                                            aiSummary = response.data,
                                            aiSummaryPrompt = null
                                        )
                                    } else current
                                }
                                (_uiState.value as? VideoPlaybackUiState.Success)?.info?.let { info ->
                                    if (info.bvid == bvid && info.cid == cid &&
                                        currentLoadRequestToken == requestToken && account == TokenManager.accountIdentity.value
                                    ) {
                                        publishLocalSponsorVideoContext(info, aiSummary = response.data, account = account)
                                        refreshActiveLocalSponsorSession()
                                    }
                                }
                                Logger.i(
                                    "PlayerVM",
                                    "🤖 Loaded AI Summary: bvid=$bvid cid=$cid status=${diagnosis.status}"
                                )
                            }

                            shouldContinueAiSummaryAutoRetry(
                                status = diagnosis.status,
                                queuedRetryCount = queuedRetryCount
                            ) && diagnosis.shouldRetryLater -> {
                                val prompt = resolveAiSummaryPromptState(diagnosis)
                                _uiState.update { current ->
                                    if (current is VideoPlaybackUiState.Success && current.info.bvid == bvid && current.info.cid == cid && currentLoadRequestToken == requestToken) {
                                        current.copy(aiSummaryPrompt = prompt)
                                    } else current
                                }
                                nextDelayMs = resolveAiSummaryRetryDelayMs(
                                    queuedRetryCount = queuedRetryCount,
                                    isInBackground = BackgroundManager.isInBackground
                                )
                                shouldPollAgain = true
                                completedQueuedRetry = true
                                Logger.i(
                                    "PlayerVM",
                                    "🤖 AI Summary queued, retry later: bvid=$bvid cid=$cid stid=${diagnosis.stid ?: ""} retryInMs=$nextDelayMs retryCount=$queuedRetryCount"
                                )
                            }

                            diagnosis.status ==
                                com.android.purebilibili.data.repository.AiSummaryFetchStatus.QUEUED -> {
                                val prompt = queuedAiSummaryPendingPromptState()
                                _uiState.update { current ->
                                    if (current is VideoPlaybackUiState.Success && current.info.bvid == bvid && current.info.cid == cid && currentLoadRequestToken == requestToken) {
                                        current.copy(aiSummaryPrompt = prompt)
                                    } else current
                                }
                                Logger.i(
                                    "PlayerVM",
                                    "🤖 AI Summary still queued after auto retries: bvid=$bvid cid=$cid stid=${diagnosis.stid ?: ""} retryCount=$queuedRetryCount"
                                )
                            }

                            else -> {
                                val prompt = resolveAiSummaryPromptState(diagnosis)
                                _uiState.update { current ->
                                    if (current is VideoPlaybackUiState.Success && current.info.bvid == bvid && current.info.cid == cid && currentLoadRequestToken == requestToken) {
                                        current.copy(aiSummaryPrompt = prompt)
                                    } else current
                                }
                                Logger.i(
                                    "PlayerVM",
                                    "🤖 AI Summary unavailable: bvid=$bvid cid=$cid status=${diagnosis.status} reason=${diagnosis.reason} rootCode=${diagnosis.rootCode} dataCode=${diagnosis.dataCode} stid=${diagnosis.stid ?: ""}"
                                )
                            }
                        }
                    }.onFailure { throwable ->
                        val diagnosis =
                            com.android.purebilibili.data.repository.diagnoseAiSummaryFailure(throwable)
                        if (shouldRetryAiSummaryRequestFailure(diagnosis.status, requestRetryCount)) {
                            nextDelayMs = resolveAiSummaryRetryDelayMs(
                                queuedRetryCount = requestRetryCount,
                                isInBackground = BackgroundManager.isInBackground
                            )
                            shouldPollAgain = true
                            completedRequestRetry = true
                            Logger.i(
                                "PlayerVM",
                                "🤖 AI Summary retryable failure, retry scheduled: bvid=$bvid cid=$cid retryInMs=$nextDelayMs retryCount=$requestRetryCount"
                            )
                            return@onFailure
                        }
                        val prompt = resolveAiSummaryPromptState(diagnosis)
                        _uiState.update { current ->
                            if (current is VideoPlaybackUiState.Success && current.info.bvid == bvid && current.info.cid == cid && currentLoadRequestToken == requestToken) {
                                current.copy(aiSummaryPrompt = prompt)
                            } else current
                        }
                        Logger.w(
                            "PlayerVM",
                            "🤖 Failed to load AI Summary: bvid=$bvid cid=$cid status=${diagnosis.status} reason=${diagnosis.reason}"
                        )
                    }

                    if (!shouldPollAgain) {
                        return@launch
                    }

                    if (completedQueuedRetry) queuedRetryCount += 1
                    if (completedRequestRetry) requestRetryCount += 1
                    delay(nextDelayMs)
                    val currentSuccess = _uiState.value as? VideoPlaybackUiState.Success
                    if (
                        currentSuccess?.info?.bvid != bvid ||
                        currentSuccess.info.cid != cid ||
                        currentLoadRequestToken != requestToken ||
                        currentSuccess.aiSummary?.modelResult != null
                    ) {
                        return@launch
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.d("PlayerVM", "🤖 Failed to load AI Summary: ${e.message}")
                    return@launch
                }
            }
        }
    }

    private fun syncNoteAccount(owner: AccountSessionIdentity) {
        if (noteAccount == owner) return
        val sameUser = noteAccount.mid != null && owner.mid == noteAccount.mid
        noteAccount = owner
        videoNoteJob?.cancel()
        _uiState.update { state ->
            val success = state as? VideoPlaybackUiState.Success ?: return@update state
            val previous = success.videoNoteState
            val next = if (sameUser) previous.copy(
                saving = false,
                deleting = false,
                publicNotesLoadingMore = false,
                saveResultUnverified = previous.saveResultUnverified || previous.saving,
            ) else VideoNoteUiState()
            success.copy(videoNoteState = next)
        }
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        loadVideoNote(current.info.bvid, current.info.aid)
    }

    private fun loadVideoNote(
        loadedBvid: String,
        loadedAid: Long
    ) {
        val videoNoteEnabled = appContext?.let {
            com.android.purebilibili.core.store.SettingsManager.getVideoNoteEnabledSync(it)
        } ?: true
        val target = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val verify = target.videoNoteState.saveResultUnverified
        if (!shouldLoadVideoNote(videoNoteEnabled || verify, loadedAid)) return
        if (target.videoNoteState.saving || target.videoNoteState.deleting) return
        val owner = noteAccount
        videoNoteJob?.cancel()
        videoNoteJob = viewModelScope.launch {
            _uiState.update { state ->
                val success = state as? VideoPlaybackUiState.Success ?: return@update state
                if (success.info.bvid != loadedBvid) return@update state
                success.copy(
                    videoNoteState = success.videoNoteState.copy(
                        status = VideoNoteLoadStatus.LOADING,
                        errorMessage = null,
                        feedbackMessage = null
                    )
                )
            }

            VideoNoteRepository.getVideoNoteSnapshot(loadedAid, verifyPrivateNote = verify)
                .onSuccess { snapshot ->
                    if (owner != TokenManager.accountIdentity.value) return@onSuccess
                    _uiState.update { state ->
                        val success = state as? VideoPlaybackUiState.Success ?: return@update state
                        if (success.info.bvid != loadedBvid || success.info.aid != loadedAid) return@update state
                        val privateNote = snapshot.privateNote
                        val privateDocument = privateNote?.let {
                            VideoNoteContentCodec.decode(
                                title = it.title.ifBlank { success.info.title },
                                content = it.content
                            )
                        }
                        val existingNoteState = success.videoNoteState
                        val preserveLocalDraft = existingNoteState.editorVisible ||
                            existingNoteState.hasLocalDraftEdit ||
                            com.android.purebilibili.feature.video.note.hasUnsavedVideoNoteDraft(existingNoteState)
                        success.copy(
                            videoNoteState = VideoNoteUiState(
                                status = VideoNoteLoadStatus.READY,
                                forbidNoteEntrance = snapshot.forbidNoteEntrance,
                                privateNoteId = snapshot.privateNoteId,
                                privateNoteTitle = privateNote?.title.orEmpty(),
                                privateNoteSummary = privateNote?.summary.orEmpty(),
                                privateNoteDocument = privateDocument,
                                publicNoteCount = snapshot.publicNoteTotal,
                                publicNotes = snapshot.publicNotes.map { note ->
                                    VideoNotePublicPreview(
                                        cvid = note.cvid,
                                        title = note.title,
                                        summary = note.summary,
                                        authorName = note.author?.name.orEmpty(),
                                        authorMid = note.author?.mid ?: 0L,
                                        authorFace = note.author?.face.orEmpty(),
                                        authorLevel = note.author?.level ?: 0,
                                        authorSenior = (note.author?.isSeniorMember ?: 0) == 1,
                                        pubtime = note.pubtime,
                                        webUrl = note.webUrl,
                                        likes = note.likes
                                    )
                                },
                                publicNotesEnd = snapshot.publicNotes.size >= snapshot.publicNoteTotal,
                                editorVisible = existingNoteState.editorVisible,
                                editorDocument = if (preserveLocalDraft) {
                                    existingNoteState.editorDocument
                                } else {
                                    privateDocument ?: VideoNoteEditorDocument()
                                },
                                hasLocalDraftEdit = preserveLocalDraft &&
                                    existingNoteState.editorDocument != privateDocument,
                                editorFromAiSummary = preserveLocalDraft && existingNoteState.editorFromAiSummary,
                                pendingAppendUndo = if (preserveLocalDraft) existingNoteState.pendingAppendUndo else null,
                                appliedAppendTokens = if (preserveLocalDraft) existingNoteState.appliedAppendTokens else emptySet(),
                                saveResultUnverified = false,
                                feedbackMessage = if (verify) {
                                    when {
                                        privateDocument == null -> "刷新后未发现已保存的笔记，请核对后再决定是否提交。"
                                        privateDocument == existingNoteState.editorDocument -> "已核对，B 站笔记与当前草稿一致。"
                                        else -> "远端笔记与当前草稿不同。更新会覆盖远端内容，请先核对。"
                                    }
                                } else existingNoteState.feedbackMessage,
                            )
                        )
                    }
                }
                .onFailure { throwable ->
                    if (owner != TokenManager.accountIdentity.value) return@onFailure
                    _uiState.update { state ->
                        val success = state as? VideoPlaybackUiState.Success ?: return@update state
                        if (success.info.bvid != loadedBvid || success.info.aid != loadedAid) return@update state
                        success.copy(
                            videoNoteState = success.videoNoteState.copy(
                                status = VideoNoteLoadStatus.ERROR,
                                errorMessage = throwable.message ?: w10bStr(R.string.w10b_note_load_failed, "笔记加载失败")
                            )
                        )
                    }
                }
        }
    }

    fun retryVideoNote() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        loadVideoNote(loadedBvid = current.info.bvid, loadedAid = current.info.aid)
    }

    fun loadMorePublicVideoNotes() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val noteState = current.videoNoteState
        if (noteState.publicNotesLoadingMore || noteState.publicNotesEnd) return
        val nextPage = noteState.publicNotes.size / PUBLIC_VIDEO_NOTE_PAGE_SIZE + 1
        _uiState.update { state ->
            val success = state as? VideoPlaybackUiState.Success ?: return@update state
            success.copy(
                videoNoteState = success.videoNoteState.copy(publicNotesLoadingMore = true)
            )
        }
        viewModelScope.launch {
            VideoNoteRepository.getPublicVideoNotePage(current.info.aid, nextPage)
                .onSuccess { page ->
                    _uiState.update { state ->
                        val success = state as? VideoPlaybackUiState.Success ?: return@update state
                        if (success.info.aid != current.info.aid) return@update state
                        val existing = success.videoNoteState.publicNotes
                        val knownCvids = existing.mapTo(mutableSetOf()) { it.cvid }
                        val appended = page.notes
                            .filter { it.cvid !in knownCvids }
                            .map { note ->
                                VideoNotePublicPreview(
                                    cvid = note.cvid,
                                    title = note.title,
                                    summary = note.summary,
                                    authorName = note.author?.name.orEmpty(),
                                    authorMid = note.author?.mid ?: 0L,
                                    authorFace = note.author?.face.orEmpty(),
                                    authorLevel = note.author?.level ?: 0,
                                    pubtime = note.pubtime,
                                    webUrl = note.webUrl,
                                    likes = note.likes
                                )
                            }
                        val merged = existing + appended
                        success.copy(
                            videoNoteState = success.videoNoteState.copy(
                                publicNotes = merged,
                                publicNoteCount = page.total,
                                publicNotesLoadingMore = false,
                                publicNotesEnd = merged.size >= page.total || page.notes.isEmpty()
                            )
                        )
                    }
                }
                .onFailure {
                    _uiState.update { state ->
                        val success = state as? VideoPlaybackUiState.Success ?: return@update state
                        success.copy(
                            videoNoteState = success.videoNoteState.copy(publicNotesLoadingMore = false)
                        )
                    }
                }
        }
    }

    fun openVideoNoteEditor() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        if (current.videoNoteState.forbidNoteEntrance) return
        val noteState = current.videoNoteState
        val document = resolveVideoNoteEditableDocument(
            noteState = noteState,
            defaultTitle = current.info.title
        )
        _uiState.update { state ->
            val success = state as? VideoPlaybackUiState.Success ?: return@update state
            success.copy(
                videoNoteState = success.videoNoteState.copy(
                    editorVisible = true,
                    editorDocument = document,
                    editorFromAiSummary = noteState.editorFromAiSummary && noteState.privateNoteDocument != document,
                    errorMessage = null,
                    feedbackMessage = null
                )
            )
        }
    }

    fun closeVideoNoteEditor() {
        _uiState.update { state ->
            val success = state as? VideoPlaybackUiState.Success ?: return@update state
            success.copy(videoNoteState = success.videoNoteState.copy(editorVisible = false))
        }
    }

    fun updateVideoNoteEditorDocument(document: VideoNoteEditorDocument) {
        _uiState.update { state ->
            val success = state as? VideoPlaybackUiState.Success ?: return@update state
            val noteState = success.videoNoteState
            val keepUndo = noteState.pendingAppendUndo?.takeIf { undo ->
                document == undo.expectedMergedDocument ||
                    (undo.appendedBlocks.isNotEmpty() &&
                        document.blocks.size >= undo.appendedBlocks.size &&
                        document.blocks.subList(
                            document.blocks.size - undo.appendedBlocks.size,
                            document.blocks.size
                        ) == undo.appendedBlocks)
            }
            success.copy(
                videoNoteState = noteState.copy(
                    editorDocument = document,
                    hasLocalDraftEdit = document != noteState.privateNoteDocument,
                    pendingAppendUndo = keepUndo,
                )
            )
        }
    }

    fun currentVideoNoteTimestamp(): VideoNoteBlock.Timestamp? {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return null
        val positionSeconds = ((exoPlayer?.currentPosition ?: 0L) / 1000L).coerceAtLeast(0L)
        val pageIndex = current.info.pages.indexOfFirst { it.cid == current.info.cid }.coerceAtLeast(0)
        return VideoNoteBlock.Timestamp(
            seconds = positionSeconds,
            cid = current.info.cid,
            index = pageIndex,
            cidCount = current.info.pages.size.coerceAtLeast(1)
        )
    }

    /**
     * 主线程一次性读取当前分 P 的播放位置、已加载字幕轨及账号作用域快照，供 AI 视频伴读按需触发，
     * 不持续订阅播放进度，切换分 P 时严格核对 subtitleOwnerBvid/Cid 避免跨分 P 串轨。
     */
    internal fun captureVideoCompanionSnapshot(): com.android.purebilibili.feature.video.companion.VideoCompanionPlaybackSnapshot? {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return null
        if (pendingPageSwitchCid != null || currentBvid != current.info.bvid || currentCid != current.info.cid) return null
        val positionMs = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: return null
        val pageIndex = current.info.pages.indexOfFirst { it.cid == current.info.cid }.coerceAtLeast(0)
        val pageTitle = current.info.pages.getOrNull(pageIndex)?.part.orEmpty()
        val bvid = current.info.bvid
        val cid = current.info.cid
        val owner = TokenManager.accountIdentity.value
        val source = companionSource?.takeIf {
            it.bvid == bvid && it.cid == cid && it.account == owner
        }
        val duration = exoPlayer?.duration?.takeIf { it > 0 }
            ?: (current.info.pages.firstOrNull { it.cid == cid }?.duration ?: 0L) * 1000L
        val subtitleMatchesPage = source != null && current.subtitleOwnerBvid == current.info.bvid &&
            current.subtitleOwnerCid == current.info.cid
        val selectedTrack = if (subtitleMatchesPage) {
            current.subtitleTracks.firstOrNull { it.trackKey == current.subtitlePrimaryTrackKey }
        } else {
            null
        }
        val activeCues = if (selectedTrack != null) current.subtitlePrimaryCues else emptyList()
        val available = (if (subtitleMatchesPage) current.subtitleTracks else emptyList()) +
            mapSubtitleTracksForPlayback(source?.tracks.orEmpty())
        val tracks = available.distinctBy { it.trackKey }.map { track ->
            val cached = when (track.trackKey) {
                current.subtitlePrimaryTrackKey -> activeCues
                current.subtitleSecondaryTrackKey -> if (subtitleMatchesPage) current.subtitleSecondaryCues else emptyList()
                else -> emptyList()
            }
            CompanionTrack(track.trackKey, track.lanDoc.ifBlank { track.lan }) {
                when {
                    cached.isNotEmpty() -> cached
                    track.subtitleUrl == BPX_EXTERNAL_SUBTITLE_URL ->
                        bpxExternalSubtitleCuesByVideo[BpxSubtitleKey(bvid, cid)].orEmpty()
                    else -> VideoRepository.getSubtitleCues(
                        track.subtitleUrl, bvid, cid, track.id, track.idStr, track.lan
                    ).getOrThrow()
                }
            }
        }
        return com.android.purebilibili.feature.video.companion.VideoCompanionPlaybackSnapshot(
            aid = current.info.aid,
            upMid = current.info.owner.mid,
            bvid = current.info.bvid,
            cid = current.info.cid,
            pageIndex = pageIndex,
            cidCount = current.info.pages.size.coerceAtLeast(1),
            pageTitle = pageTitle,
            videoTitle = current.info.title,
            videoDescription = current.info.desc,
            positionMs = positionMs,
            trackKey = selectedTrack?.trackKey.orEmpty(),
            trackLabel = selectedTrack?.lanDoc?.ifBlank { selectedTrack.lan }.orEmpty(),
            cues = activeCues,
            hasAlternateSubtitleTracks = tracks.size > 1,
            tracks = tracks,
            durationMs = duration,
            chapters = companionChapters(duration, source?.chapters.orEmpty().map { it.fromMs to it.content }),
            loadSource = if (source != null) null else suspend {
                val info = VideoRepository.getPlayerInfo(bvid, cid).getOrThrow()
                if (owner == TokenManager.accountIdentity.value && currentBvid == bvid && currentCid == cid) {
                    companionSource = CompanionSource(bvid, cid, owner, info.subtitle?.subtitles.orEmpty(), info.viewPoints)
                }
                Unit
            },
            hasOfficialSummary = com.android.purebilibili.feature.video.ui.section.hasAiSummaryContent(current.aiSummary),
            dataAccountScope = com.android.purebilibili.data.repository.videoMetadataAccountScope(),
        )
    }

    internal fun hasActiveCompanionPlayer(): Boolean = exoPlayer != null

    /**
     * 按需截取当前详情页播放画面并缩放压缩为 JPEG Base64 附件（供用户显式开启多模态视觉伴读时使用）。
     * 音频模式或画面未就绪时安全返回 null，并在后台线程释放原始截图位图。
     */
    internal suspend fun captureVideoCompanionFrame(): com.android.purebilibili.core.ai.AiImageAttachment? {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return null
        val player = exoPlayer ?: return null
        val view = com.android.purebilibili.feature.video.companion.ActiveDetailPlayerViewRegistry.current() ?: return null
        val videoSize = player.videoSize
        val rawBitmap = com.android.purebilibili.feature.video.util.captureVideoScreenshot(
            playerView = view,
            videoWidth = videoSize.width,
            videoHeight = videoSize.height,
        ) ?: return null
        return try {
            val posSec = ((player.currentPosition).coerceAtLeast(0L)) / 1000L
            com.android.purebilibili.core.ai.encodeBitmapToAiImageAttachment(
                source = rawBitmap,
                label = "${current.info.bvid} @ ${com.android.purebilibili.feature.video.note.formatVideoNoteTimestamp(posSec)}",
            )
        } finally {
            if (!rawBitmap.isRecycled) rawBitmap.recycle()
        }
    }

    fun createVideoNoteDraftFromAiSummary() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val aiSummary = current.aiSummary ?: return
        val pageIndex = current.info.pages.indexOfFirst { it.cid == current.info.cid }.coerceAtLeast(0)
        val generatedBlocks = com.android.purebilibili.feature.video.note.buildAiSummaryNoteBlocks(
            aiSummary = aiSummary,
            cid = current.info.cid,
            pageIndex = pageIndex,
            cidCount = current.info.pages.size.coerceAtLeast(1),
        )
        val appendToken = com.android.purebilibili.core.ai.AiSessionRuntime.allocateTaskId()
        appendBlocksToCurrentVideoNoteDraft(
            appendedBlocks = generatedBlocks,
            bannerText = com.android.purebilibili.feature.video.note.resolveAiSummaryDraftBannerText(),
            appendToken = appendToken,
            markFromAiSummary = true,
            feedbackProvider = { hadExisting ->
                resolveVideoNoteConflictMessage(hasExistingPrivateNote = hadExisting)
            }
        )
    }

    fun appendBlocksToCurrentVideoNoteDraft(
        appendedBlocks: List<VideoNoteBlock>,
        bannerText: String? = null,
        appendToken: Long = com.android.purebilibili.core.ai.AiSessionRuntime.allocateTaskId(),
        markFromAiSummary: Boolean = true,
        feedbackProvider: (hadExistingContent: Boolean) -> String = { hadExisting ->
            if (hadExisting) {
                "已追加到当前草稿末尾，尚未保存到 B 站。"
            } else {
                "已生成笔记草稿，确认后再保存到 B 站。"
            }
        },
    ): Boolean {
        val target = (_uiState.value as? VideoPlaybackUiState.Success)?.info ?: return false
        val owner = noteAccount
        while (true) {
            val success = _uiState.value as? VideoPlaybackUiState.Success ?: return false
            if (owner != TokenManager.accountIdentity.value ||
                success.info.bvid != target.bvid || success.info.cid != target.cid
            ) return false
            val noteState = success.videoNoteState
            if (noteState.forbidNoteEntrance || noteState.saving || noteState.deleting) return false
            val hadExisting = com.android.purebilibili.feature.video.note.resolveVideoNoteDraftBaseDocument(noteState) != null
            val outcome = com.android.purebilibili.feature.video.note.appendBlocksToVideoNoteDraft(
                noteState = noteState,
                defaultTitle = success.info.title,
                appendedBlocks = appendedBlocks,
                appendToken = appendToken,
                bannerText = bannerText,
                markFromAiSummary = markFromAiSummary,
                feedbackMessage = feedbackProvider(hadExisting),
            ) as? com.android.purebilibili.feature.video.note.VideoNoteAppendOutcome.Appended ?: return false
            if (_uiState.compareAndSet(success, success.copy(videoNoteState = outcome.updatedState))) return true
        }
    }

    fun undoLastVideoNoteAppend() {
        _uiState.update { state ->
            val success = state as? VideoPlaybackUiState.Success ?: return@update state
            when (
                val outcome = com.android.purebilibili.feature.video.note.undoLastVideoNoteAppend(
                    noteState = success.videoNoteState
                )
            ) {
                is com.android.purebilibili.feature.video.note.VideoNoteUndoOutcome.Restored -> {
                    success.copy(videoNoteState = outcome.updatedState)
                }
                com.android.purebilibili.feature.video.note.VideoNoteUndoOutcome.NotRecognizable -> {
                    success.copy(
                        videoNoteState = success.videoNoteState.copy(
                            pendingAppendUndo = null,
                            feedbackMessage = "追加内容已被手动修改，无法自动撤销该次追加。"
                        )
                    )
                }
                com.android.purebilibili.feature.video.note.VideoNoteUndoOutcome.NothingToUndo -> state
            }
        }
    }

    /** 将台词明信片的时间点、引用台词与心情短注追加进当前视频私有笔记草稿并打开编辑。 */
    fun openVideoNoteWithPostcard(quote: String, moodNote: String, positionMs: Long) {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        if (current.videoNoteState.forbidNoteEntrance) return
        val pageIndex = current.info.pages.indexOfFirst { it.cid == current.info.cid }.coerceAtLeast(0)
        val appendedBlocks = com.android.purebilibili.feature.video.postcard.buildPostcardNoteBlocks(
            quote = quote,
            moodNote = moodNote,
            positionMs = positionMs,
            cid = current.info.cid,
            pageIndex = pageIndex,
            cidCount = current.info.pages.size.coerceAtLeast(1),
        )
        appendBlocksToCurrentVideoNoteDraft(
            appendedBlocks = appendedBlocks,
            bannerText = null,
            markFromAiSummary = false,
            feedbackProvider = {
                w10bStr(R.string.w10b_postcard_added_to_note_draft, "已将台词明信片摘录加入笔记草稿")
            }
        )
    }

    fun saveVideoNote(updatedDocument: VideoNoteEditorDocument? = null) {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val owner = noteAccount
        if (owner != TokenManager.accountIdentity.value) return
        val noteState = current.videoNoteState
        if (!noteState.canSubmitVideoNote()) return
        val sourceDocument = updatedDocument ?: noteState.editorDocument
        val document = sourceDocument.copy(
            title = sourceDocument.title.ifBlank { current.info.title }
        )
        val encoded = VideoNoteContentCodec.encode(document)
        if (encoded.contentLength <= 0) {
            _uiState.update { state ->
                val success = state as? VideoPlaybackUiState.Success ?: return@update state
                success.copy(videoNoteState = success.videoNoteState.copy(errorMessage = w10bStr(R.string.w10b_note_empty_warning, "先写一点内容再保存。")))
            }
            return
        }
        _uiState.update { state ->
            val success = state as? VideoPlaybackUiState.Success ?: return@update state
            success.copy(videoNoteState = success.videoNoteState.copy(saving = true, errorMessage = null))
        }
        viewModelScope.launch {
            VideoNoteRepository.savePrivateNote(
                VideoNoteSavePayload(
                    aid = current.info.aid,
                    noteId = noteState.privateNoteId,
                    title = document.title,
                    summary = encoded.summary,
                    content = encoded.content,
                    tags = encoded.tags,
                    contentLength = encoded.contentLength
                ),
                owner = owner,
            ).onSuccess { noteId ->
                _uiState.update { state ->
                    val success = state as? VideoPlaybackUiState.Success ?: return@update state
                    if (owner != TokenManager.accountIdentity.value || success.info.bvid != current.info.bvid ||
                        success.info.aid != current.info.aid || !success.videoNoteState.saving
                    ) return@update state
                    success.copy(
                        videoNoteState = success.videoNoteState.copy(
                            status = VideoNoteLoadStatus.READY,
                            privateNoteId = noteId,
                            privateNoteTitle = document.title,
                            privateNoteSummary = encoded.summary,
                            privateNoteDocument = document,
                            editorDocument = document,
                            hasLocalDraftEdit = false,
                            pendingAppendUndo = null,
                            appliedAppendTokens = emptySet(),
                            saveResultUnverified = false,
                            editorVisible = false,
                            saving = false,
                            feedbackMessage = resolveVideoNoteSaveFeedback(noteState.editorFromAiSummary),
                            errorMessage = null
                        )
                    )
                }
            }.onFailure { throwable ->
                val timedOut = com.android.purebilibili.feature.video.note.isVideoNoteSaveTimeout(throwable)
                _uiState.update { state ->
                    val success = state as? VideoPlaybackUiState.Success ?: return@update state
                    if (owner != TokenManager.accountIdentity.value || success.info.bvid != current.info.bvid ||
                        success.info.aid != current.info.aid || !success.videoNoteState.saving
                    ) return@update state
                    success.copy(
                        videoNoteState = success.videoNoteState.copy(
                            saving = false,
                            saveResultUnverified = timedOut,
                            errorMessage = if (timedOut) {
                                "保存请求超时，保存结果待核对。草稿已保留，请先刷新远端笔记确认后再决定是否重试。"
                            } else {
                                throwable.message ?: w10bStr(R.string.w10b_note_save_failed, "笔记保存失败")
                            }
                        )
                    )
                }
            }
        }
    }

    fun deleteVideoNote() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val owner = noteAccount
        if (owner != TokenManager.accountIdentity.value) return
        val noteId = current.videoNoteState.privateNoteId ?: return
        if (current.videoNoteState.deleting || current.videoNoteState.saving) return
        _uiState.update { state ->
            val success = state as? VideoPlaybackUiState.Success ?: return@update state
            success.copy(videoNoteState = success.videoNoteState.copy(deleting = true, errorMessage = null))
        }
        viewModelScope.launch {
            VideoNoteRepository.deletePrivateNote(aid = current.info.aid, noteId = noteId, owner = owner)
                .onSuccess {
                    _uiState.update { state ->
                        val success = state as? VideoPlaybackUiState.Success ?: return@update state
                        if (owner != TokenManager.accountIdentity.value || success.info.bvid != current.info.bvid ||
                            success.info.aid != current.info.aid || !success.videoNoteState.deleting
                        ) return@update state
                        success.copy(
                            videoNoteState = success.videoNoteState.afterPrivateNoteDeleted().copy(
                                feedbackMessage = w10bStr(R.string.w10b_note_deleted, "笔记已删除。")
                            )
                        )
                    }
                }
                .onFailure { throwable ->
                    _uiState.update { state ->
                        val success = state as? VideoPlaybackUiState.Success ?: return@update state
                        if (owner != TokenManager.accountIdentity.value || success.info.bvid != current.info.bvid ||
                            success.info.aid != current.info.aid || !success.videoNoteState.deleting
                        ) return@update state
                        success.copy(
                            videoNoteState = success.videoNoteState.copy(
                                deleting = false,
                                errorMessage = throwable.message ?: w10bStr(R.string.w10b_note_delete_failed, "笔记删除失败")
                            )
                        )
                    }
                }
        }
    }
    
    
    // ========== Download ==========
    
    //  下载对话框状态
    private val _showDownloadDialog = MutableStateFlow(false)
    val showDownloadDialog = _showDownloadDialog.asStateFlow()
    
    fun openDownloadDialog() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        _showDownloadDialog.value = true
    }
    
    fun closeDownloadDialog() {
        _showDownloadDialog.value = false
    }

    private fun resolveDownloadQualityDescription(
        current: VideoPlaybackUiState.Success,
        qualityId: Int
    ): String {
        return current.qualityLabels.getOrNull(
            current.qualityIds.indexOf(qualityId)
        ) ?: "${qualityId}P"
    }

    private fun resolveBatchDownloadTaskTitle(
        rootTitle: String,
        candidateTitle: String,
        candidateLabel: String
    ): String {
        val normalizedRootTitle = rootTitle.trim()
        val normalizedCandidateTitle = candidateTitle.trim()
        val normalizedCandidateLabel = candidateLabel.trim()
        return when {
            normalizedCandidateTitle.isBlank() -> normalizedRootTitle
            normalizedCandidateTitle == normalizedRootTitle && normalizedCandidateLabel.isNotBlank() ->
                "$normalizedRootTitle - $normalizedCandidateLabel"
            else -> normalizedCandidateTitle
        }
    }

    private suspend fun buildAudioBatchDownloadTask(
        current: VideoPlaybackUiState.Success,
        targetBvid: String,
        targetCid: Long,
        targetTitle: String,
        targetLabel: String,
        targetCover: String,
        options: com.android.purebilibili.feature.download.DownloadOptions,
        candidateOverride: com.android.purebilibili.feature.download.BatchDownloadCandidate?,
    ): com.android.purebilibili.feature.download.DownloadTask? {
        val isCurrentTarget = targetBvid == currentBvid && targetCid == currentCid
        val candidate = candidateOverride ?: com.android.purebilibili.feature.download.resolveBatchDownloadCandidate(
            info = current.info,
            targetBvid = targetBvid,
            targetCid = targetCid,
        )
        val effectiveLabel = candidate?.label?.takeIf { it.isNotBlank() } ?: targetLabel
        val resolvedTitle = resolveBatchDownloadTaskTitle(
            rootTitle = current.info.title,
            candidateTitle = targetTitle,
            candidateLabel = effectiveLabel,
        )
        val reusedAudio = if (isCurrentTarget) current.audioUrl?.takeIf { it.isNotBlank() } else null
        val resolvedAudio = if (reusedAudio != null) {
            reusedAudio to current.cachedDashAudios.downloadAudioBackupUrls(reusedAudio)
        } else {
            val dash = VideoRepository.getPlayUrlDataForDownload(
                targetBvid,
                targetCid,
                80,
            )?.dash ?: return null
            dash.downloadAudioForBatch(
                com.android.purebilibili.core.util.MediaUtils.isDolbyAtmosAudioSupported(),
            ) ?: return null
        }
        val (audioUrl, audioBackups) = resolvedAudio
        return com.android.purebilibili.feature.download.DownloadTask(
            aid = candidate?.aid?.takeIf { it > 0L }
                ?: current.info.aid.takeIf { targetBvid == current.info.bvid } ?: 0L,
            bvid = targetBvid,
            cid = targetCid,
            title = resolvedTitle,
            episodeLabel = effectiveLabel.takeIf { it.isNotBlank() && it != resolvedTitle },
            groupKey = candidate?.groupKey?.takeIf { it.isNotBlank() }?.let { "$it:audio" },
            groupTitle = candidate?.groupTitle?.takeIf { it.isNotBlank() },
            episodeSortIndex = candidate?.episodeSortIndex ?: 0,
            episodeCount = candidate?.episodeCount ?: 1,
            cover = targetCover.ifBlank { current.info.pic },
            ownerName = candidate?.ownerName?.takeIf { it.isNotBlank() } ?: current.info.owner.name,
            ownerFace = candidate?.ownerFace?.takeIf { it.isNotBlank() } ?: current.info.owner.face,
            duration = candidate?.durationSeconds?.takeIf { it > 0 }
                ?: current.info.pages.firstOrNull { it.cid == targetCid }?.duration?.toInt()?.coerceAtLeast(0)
                ?: 0,
            quality = com.android.purebilibili.feature.download.BATCH_DOWNLOAD_AUDIO_QUALITY_ID,
            qualityDesc = w10bStr(R.string.w10b_track_audio, "音频"),
            videoUrl = "",
            audioUrl = audioUrl,
            audioBackupUrls = audioBackups,
            isAudioOnly = true,
            isVerticalVideo = candidate?.isVerticalVideo ?: (current.info.dimension?.isVertical == true),
            options = options,
        )
    }

    private suspend fun buildDownloadTaskForTarget(
        current: VideoPlaybackUiState.Success,
        targetBvid: String,
        targetCid: Long,
        targetTitle: String,
        targetLabel: String,
        targetCover: String,
        qualityId: Int,
        options: com.android.purebilibili.feature.download.DownloadOptions = com.android.purebilibili.feature.download.DownloadOptions(),
        candidateOverride: com.android.purebilibili.feature.download.BatchDownloadCandidate? = null,
    ): com.android.purebilibili.feature.download.DownloadTask? = observeDownloadStreamResolution {
        if (com.android.purebilibili.feature.download.isBatchAudioDownloadQuality(qualityId)) {
            return@observeDownloadStreamResolution buildAudioBatchDownloadTask(
                current = current,
                targetBvid = targetBvid,
                targetCid = targetCid,
                targetTitle = targetTitle,
                targetLabel = targetLabel,
                targetCover = targetCover,
                options = options,
                candidateOverride = candidateOverride,
            )
        }
        val qualityDesc = resolveDownloadQualityDescription(current, qualityId)
        val isCurrentTarget = targetBvid == currentBvid && targetCid == currentCid
        val candidate = candidateOverride ?: com.android.purebilibili.feature.download.resolveBatchDownloadCandidate(
            info = current.info,
            targetBvid = targetBvid,
            targetCid = targetCid
        )
        val effectiveLabel = candidate?.label?.takeIf { it.isNotBlank() } ?: targetLabel
        val resolvedTitle = resolveBatchDownloadTaskTitle(
            rootTitle = current.info.title,
            candidateTitle = targetTitle,
            candidateLabel = effectiveLabel
        )

        val videoUrl: String
        val audioUrl: String
        val videoBackups: List<String>
        val audioBackups: List<String>
        if (isCurrentTarget && qualityId == current.currentQuality &&
            current.playUrl.isNotBlank() && !current.audioUrl.isNullOrBlank()
        ) {
            videoUrl = current.playUrl
            audioUrl = current.audioUrl
            videoBackups = current.cachedDashVideos.downloadVideoBackupUrls(videoUrl)
            audioBackups = current.cachedDashAudios.downloadAudioBackupUrls(audioUrl)
        } else {
            val cachedSelection = current.cachedDash?.takeIf { isCurrentTarget }?.let { dash ->
                playbackUseCase.resolveDownloadPlaybackSelection(
                    PlayUrlData(dash = dash, timelength = current.videoDurationMs),
                    qualityId,
                    current.requestedAudioQuality,
                )
            }
            val selection = cachedSelection ?: VideoRepository.getPlayUrlData(
                targetBvid, targetCid, qualityId, retainOriginalUrls = true,
            )?.let { playbackUseCase.resolveDownloadPlaybackSelection(it, qualityId, current.requestedAudioQuality) }
                ?: return@observeDownloadStreamResolution null
            videoUrl = selection.videoUrl
            audioUrl = checkNotNull(selection.audioUrl)
            videoBackups = selection.cachedDashVideos.downloadVideoBackupUrls(videoUrl)
            audioBackups = selection.cachedDashAudios.downloadAudioBackupUrls(audioUrl)
        }

        com.android.purebilibili.feature.download.DownloadTask(
            aid = candidate?.aid?.takeIf { it > 0L }
                ?: current.info.aid.takeIf { targetBvid == current.info.bvid } ?: 0L,
            bvid = targetBvid,
            cid = targetCid,
            title = resolvedTitle,
            episodeLabel = effectiveLabel.takeIf { it.isNotBlank() && it != resolvedTitle },
            groupKey = candidate?.groupKey,
            groupTitle = candidate?.groupTitle,
            episodeSortIndex = candidate?.episodeSortIndex ?: 0,
            episodeCount = candidate?.episodeCount ?: 1,
            cover = targetCover.ifBlank { current.info.pic },
            ownerName = candidate?.ownerName?.takeIf { it.isNotBlank() } ?: current.info.owner.name,
            ownerFace = candidate?.ownerFace?.takeIf { it.isNotBlank() } ?: current.info.owner.face,
            duration = candidate?.durationSeconds?.takeIf { it > 0 }
                ?: current.info.pages.firstOrNull { it.cid == targetCid }?.duration?.toInt()?.coerceAtLeast(0)
                ?: 0,
            quality = qualityId,
            qualityDesc = qualityDesc,
            videoUrl = videoUrl,
            audioUrl = audioUrl,
            videoBackupUrls = videoBackups,
            audioBackupUrls = audioBackups,
            isVerticalVideo = candidate?.isVerticalVideo ?: (current.info.dimension?.isVertical == true),
            options = options
        )
    }
    
    fun downloadWithQuality(
        qualityId: Int,
        options: com.android.purebilibili.feature.download.DownloadOptions = com.android.purebilibili.feature.download.DownloadOptions()
    ) {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        _showDownloadDialog.value = false
        
        viewModelScope.launch {
            val task = buildDownloadTaskForTarget(
                current = current,
                targetBvid = currentBvid,
                targetCid = currentCid,
                targetTitle = current.info.title,
                targetLabel = current.info.title,
                targetCover = current.info.pic,
                qualityId = qualityId,
                options = options
            )
            
            if (task == null) {
                toast(w10bStr(R.string.w10b_download_url_missing, "无法获取下载地址"))
                return@launch
            }

            val added = com.android.purebilibili.feature.download.DownloadManager.addTask(task)
            if (added) {
                toast(w10bStr(R.string.w10b_download_started_fmt, "开始下载: ${task.title} [${task.qualityDesc}]", task.title, task.qualityDesc))
                watchDownloadProgress(task.id)
            } else {
                toast(w10bStr(R.string.w10b_download_exists, "下载任务已存在"))
            }
        }
    }

    private var batchDownloadEnqueueJob: Job? = null

    internal fun downloadBatchWithQuality(
        qualityId: Int,
        options: com.android.purebilibili.feature.download.DownloadOptions = com.android.purebilibili.feature.download.DownloadOptions(),
        candidates: List<com.android.purebilibili.feature.download.BatchDownloadCandidate>
    ) {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        _showDownloadDialog.value = false
        val selectedCandidates = candidates.filter { it.selected }.distinctBy { it.id }
        if (selectedCandidates.isEmpty()) return
        if (batchDownloadEnqueueJob?.isActive == true) {
            toast(getApplication<Application>().getString(R.string.w13_dl_enqueueing))
            return
        }

        val pillKey = "video_batch_download_enqueue"
        val total = selectedCandidates.size
        batchDownloadEnqueueJob = viewModelScope.launch {
            var completed = false
            AppStatusPillBus.loading(
                message = getApplication<Application>().getString(R.string.w13_dl_enqueueing_progress_fmt, 0, total),
                replaceKey = pillKey,
            )
            try {
                val audioOnly = com.android.purebilibili.feature.download.isBatchAudioDownloadQuality(qualityId)
                val limiter = kotlinx.coroutines.sync.Semaphore(3)
                val resolvedCount = java.util.concurrent.atomic.AtomicInteger(0)
                val resolved = kotlinx.coroutines.coroutineScope {
                    selectedCandidates.map { candidate ->
                        async {
                            limiter.withPermit {
                                try {
                                    val existingTask = com.android.purebilibili.feature.download.DownloadManager.findActiveDownload(
                                        candidate.bvid,
                                        candidate.cid,
                                        audioOnly,
                                    )
                                    if (existingTask != null) {
                                        return@withPermit Pair<com.android.purebilibili.feature.download.DownloadTask?, Boolean>(null, true)
                                    }
                                    val task = buildDownloadTaskForTarget(
                                        current = current,
                                        targetBvid = candidate.bvid,
                                        targetCid = candidate.cid,
                                        targetTitle = candidate.title,
                                        targetLabel = candidate.label,
                                        targetCover = candidate.cover,
                                        qualityId = qualityId,
                                        options = options,
                                        candidateOverride = candidate,
                                    )
                                    Pair(task, false)
                                } finally {
                                    val done = resolvedCount.incrementAndGet()
                                    AppStatusPillBus.loading(
                                        message = getApplication<Application>().getString(
                                            R.string.w13_dl_enqueueing_progress_fmt,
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
                var skippedExistingCount = resolved.count { it.second }
                val failedCount = resolved.count { it.first == null && !it.second }

                val (addedCount, duplicateCount) = com.android.purebilibili.feature.download.DownloadManager
                    .addTasks(tasksToEnqueue)
                skippedExistingCount += duplicateCount
                completed = true

                AppStatusPillBus.showOrToast(
                    getApplication(),
                    com.android.purebilibili.feature.download.summarizeBatchDownloadQueueResult(
                        com.android.purebilibili.feature.download.BatchDownloadQueueResult(
                            addedCount = addedCount,
                            skippedExistingCount = skippedExistingCount,
                            failedCount = failedCount,
                        )
                    ),
                    replaceKey = pillKey,
                )
            } finally {
                if (!completed) AppStatusPillBus.dismiss()
            }
        }
    }
    
    // ========== Quality ==========

    private fun monitorPlaybackTransitionPosition(targetPositionMs: Long) {
        playbackTransitionMonitorJob?.cancel()
        playbackTransitionMonitorJob = viewModelScope.launch {
            while (true) {
                val current = _uiState.value as? VideoPlaybackUiState.Success ?: return@launch
                val pendingPositionMs = current.pendingPlaybackTransitionPositionMs ?: return@launch
                if (pendingPositionMs != targetPositionMs) return@launch
                val playerPositionMs = playbackUseCase.getCurrentPosition().coerceAtLeast(0L)
                if (!shouldHoldPlaybackResumeTransitionPosition(playerPositionMs, targetPositionMs)) {
                    _uiState.update { state ->
                        val success = state as? VideoPlaybackUiState.Success ?: return@update state
                        if (success.pendingPlaybackTransitionPositionMs != targetPositionMs) {
                            state
                        } else {
                            success.copy(pendingPlaybackTransitionPositionMs = null)
                        }
                    }
                    return@launch
                }
                delay(50)
            }
        }
    }
    
    fun changeQuality(qualityId: Int) = requestQuality(qualityId, source = "user")

    private fun requestQuality(qualityId: Int, source: String) {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val recoveringNetwork = source == "network_recovery"
        if (current.isQualitySwitching || pendingPageSwitchCid != null) {
            toast(w10bStr(R.string.w10b_switching_dots, "正在切换中..."), PlayerToastPresentation.CenteredHighlight)
            return
        }
        if (current.currentQuality == qualityId) {
            toast(w10bStr(R.string.w10b_already_current_quality, "已是当前清晰度"), PlayerToastPresentation.CenteredHighlight)
            return
        }
        finishQualitySwitchTelemetry("canceled", "superseded")
        val requestBvid = current.info.bvid
        val requestCid = current.info.cid
        val requestToken = currentLoadRequestToken
        val requestAccount = com.android.purebilibili.data.repository.videoPlaybackAccountScope()
        val telemetryAttempt = if (AnalyticsHelper.isCollectionEnabled()) {
            com.android.purebilibili.core.util.QualitySwitchTelemetryAttempt(
                current.currentQuality, qualityId, source, android.os.SystemClock.elapsedRealtime()
            ).also { attempt ->
                pendingQualityTelemetry = PendingQualityTelemetry(
                    requestBvid, requestCid, requestToken, AnalyticsHelper.collectionGeneration(), attempt
                )
                scheduleQualitySwitchTelemetryTimeout(attempt)
                AnalyticsHelper.logQualitySwitchRequest(current.currentQuality, qualityId, source)
            }
        } else null
        fun finishAttempt(outcome: String, reason: String) {
            if (pendingQualityTelemetry?.attempt === telemetryAttempt) {
                finishQualitySwitchTelemetry(outcome, reason)
            }
        }
        fun isCurrentRequest(): Boolean {
            val latest = _uiState.value as? VideoPlaybackUiState.Success ?: return false
            return com.android.purebilibili.data.repository.videoPlaybackAccountScope() == requestAccount &&
                (!recoveringNetwork || pendingPageSwitchCid == null) &&
                currentLoadRequestToken == requestToken && currentBvid == requestBvid &&
                currentCid == requestCid && latest.info.bvid == requestBvid && latest.info.cid == requestCid
        }
        fun clearQualitySwitchPendingState() {
            _uiState.update { latest ->
                if (latest is VideoPlaybackUiState.Success && currentLoadRequestToken == requestToken &&
                    latest.info.bvid == requestBvid && latest.info.cid == requestCid) {
                    latest.copy(isQualitySwitching = false, requestedQuality = null,
                        pendingPlaybackTransitionPositionMs = null,
                        playbackQualityMode = if (recoveringNetwork) current.playbackQualityMode else latest.playbackQualityMode)
                } else latest
            }
        }
        playbackRecoveryGeneration++
        if (!recoveringNetwork) _playbackRecoveryUpdate.value = null

        // Cancel only the current playback's pending auto-upgrade. Other videos remain eligible.
        explicitQualitySelectionKeys += buildPremiumAutoUpgradePlaybackKey(
            currentBvid,
            currentCid,
            current.currentAudioLang
        )
        explicitQualitySelectionGeneration++
        hdrAutoUpgradeJob?.cancel()

        val isHdrSupported = appContext?.let {
            com.android.purebilibili.core.util.MediaUtils.isHdrSupported(it)
        } ?: com.android.purebilibili.core.util.MediaUtils.isHdrSupported()
        val isDolbyVisionSupported = appContext?.let {
            com.android.purebilibili.core.util.MediaUtils.isDolbyVisionSupported(it)
        } ?: com.android.purebilibili.core.util.MediaUtils.isDolbyVisionSupported()
        
        //  [新增] 权限检查
        val permissionResult = qualityManager.checkQualityPermission(
            qualityId = qualityId,
            isLoggedIn = current.isLoggedIn,
            isVip = current.isVip,
            isHdrSupported = isHdrSupported,
            isDolbyVisionSupported = isDolbyVisionSupported,
            serverPlayableQualities = current.cachedDashVideos
                .filter { it.getValidUrl().isNotEmpty() }
                .map { it.id }
                .distinct()
        )

        val currentPos = playbackUseCase.getCurrentPosition().coerceAtLeast(0L)
        val playWhenReadyAfterSwitch = exoPlayer?.let { player ->
            resolvePlaybackIntentForSourceReplacement(
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying
            )
        } ?: true

        if (recoveringNetwork && permissionResult !is QualityPermissionResult.Permitted) {
            finishAttempt("blocked", "unavailable_quality")
            finishNetworkRecoveryFailure(current, w10bStr(R.string.w10b_next_quality_unavailable, "下一档清晰度当前不可用"))
            return
        }
        when (permissionResult) {
            is QualityPermissionResult.RequiresVip -> {
                finishAttempt("blocked", "vip_required")
                showQualitySwitchFailureDialog(
                    requestedQualityId = qualityId,
                    permissionResult = permissionResult
                )
                // 自动降级到最高可用画质
                val fallbackQuality = qualityManager.getMaxAvailableQuality(
                    availableQualities = current.qualityIds,
                    isLoggedIn = current.isLoggedIn,
                    isVip = current.isVip,
                    isHdrSupported = isHdrSupported,
                    isDolbyVisionSupported = isDolbyVisionSupported
                )
                if (fallbackQuality != current.currentQuality) {
                    requestQuality(fallbackQuality, source = "permission_fallback")
                }
                return
            }
            is QualityPermissionResult.RequiresLogin -> {
                finishAttempt("blocked", "login_required")
                showQualitySwitchFailureDialog(
                    requestedQualityId = qualityId,
                    permissionResult = permissionResult
                )
                return
            }
            is QualityPermissionResult.UnsupportedByDevice -> {
                finishAttempt("blocked", "unsupported_device")
                showQualitySwitchFailureDialog(
                    requestedQualityId = qualityId,
                    permissionResult = permissionResult
                )
                val fallbackQuality = qualityManager.getMaxAvailableQuality(
                    availableQualities = current.qualityIds,
                    isLoggedIn = current.isLoggedIn,
                    isVip = current.isVip,
                    isHdrSupported = isHdrSupported,
                    isDolbyVisionSupported = isDolbyVisionSupported
                )
                if (fallbackQuality != current.currentQuality && fallbackQuality != qualityId) {
                    requestQuality(fallbackQuality, source = "permission_fallback")
                }
                return
            }
            is QualityPermissionResult.Permitted -> {
                // 继续切换
            }
        }

        val hasCachedDashTracks = current.cachedDashVideos.isNotEmpty()
        val cacheContainsRequestedQuality = current.cachedDashVideos.any { it.id == qualityId }
        val appApiCooldownRemainingMs = VideoRepository.getAppApiCooldownRemainingMs()
        if (
            shouldBlockPremiumQualitySwitchDuringCooldown(
                requestedQualityId = qualityId,
                cacheContainsRequestedQuality = cacheContainsRequestedQuality,
                appApiCooldownRemainingMs = appApiCooldownRemainingMs
            )
        ) {
            finishAttempt("blocked", "cooldown")
            if (recoveringNetwork) {
                finishNetworkRecoveryFailure(current, w10bStr(R.string.w10b_next_quality_fetch_failed, "暂时无法获取下一档清晰度"))
                return
            }
            showQualitySwitchFailureDialog(
                requestedQualityId = qualityId,
                hasCachedDashTracks = hasCachedDashTracks,
                cacheContainsRequestedQuality = cacheContainsRequestedQuality,
                qualityRefetchCooldownRemainingMs = appApiCooldownRemainingMs
            )
            return
        }

        val transitionPositionMs = currentPos.coerceAtLeast(0L)
        val playbackQualityMode = resolvePlaybackQualityModeForQualitySelection(qualityId)
        _qualitySwitchFailureDialog.value = null
        _uiState.update { state ->
            val latest = state as? VideoPlaybackUiState.Success ?: return@update state
            if (latest.info.bvid != requestBvid || latest.info.cid != requestCid) return@update latest
            latest.copy(
                isQualitySwitching = true,
                requestedQuality = qualityId,
                playbackQualityMode = playbackQualityMode,
                pendingPlaybackTransitionPositionMs = transitionPositionMs
            )
        }
        
        viewModelScope.launch {
            try {
                val audioPref = current.requestedAudioQuality
                val sessionBlockedCodecs = playbackSessionStore.state.value.blockedVideoCodecs
                val videoCodecPreference = resolveEffectiveVideoCodecPreference(
                    requestCodecOverride = null,
                    settingsCodecPreference = _videoCodecPreference.value,
                    sessionBlockedCodecs = sessionBlockedCodecs
                )
                val videoSecondCodecPreference = _videoSecondCodecPreference.value
                val isHevcSupported = com.android.purebilibili.core.util.MediaUtils.isHevcSupportedForPlayback(appContext)
                val isAv1Supported = resolveEffectiveAv1Support(
                    deviceSupportsAv1 = com.android.purebilibili.core.util.MediaUtils.isAv1SupportedForPlayback(appContext),
                    sessionBlockedCodecs = sessionBlockedCodecs
                )

                val currentPlaybackSpeed = exoPlayer?.playbackParameters?.speed ?: 1.0f
                val result = playbackUseCase.changeQualityFromCache(
                    qualityId = qualityId,
                    cachedVideos = current.cachedDashVideos,
                    cachedAudios = current.cachedDashAudios,
                    cachedDash = current.cachedDash,
                    currentPos = currentPos,
                    durationMs = current.videoDurationMs,
                    playbackQualityMode = playbackQualityMode,
                    audioQualityPreference = audioPref,
                    playbackSpeed = currentPlaybackSpeed,
                    videoCodecPreference = videoCodecPreference,
                    videoSecondCodecPreference = videoSecondCodecPreference,
                    isHevcSupported = isHevcSupported,
                    isAv1Supported = isAv1Supported,
                    isDolbyVisionSupported = isDolbyVisionSupported,
                    playWhenReady = playWhenReadyAfterSwitch,
                    applyToPlayer = false
                ) ?: playbackUseCase.changeQualityFromApi(
                    bvid = requestBvid,
                    cid = requestCid,
                    qualityId = qualityId,
                    currentPos = currentPos,
                    playbackQualityMode = playbackQualityMode,
                    audioQualityPreference = audioPref,
                    playbackSpeed = currentPlaybackSpeed,
                    videoCodecPreference = videoCodecPreference,
                    videoSecondCodecPreference = videoSecondCodecPreference,
                    isHevcSupported = isHevcSupported,
                    isAv1Supported = isAv1Supported,
                    isDolbyVisionSupported = isDolbyVisionSupported,
                    playWhenReady = playWhenReadyAfterSwitch,
                    applyToPlayer = false
                )
                
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                if (!isCurrentRequest()) {
                    finishAttempt("canceled", "media_changed")
                    return@launch
                }
                if (result != null && (!recoveringNetwork || result.actualQuality < current.currentQuality)) {
                    if (recoveringNetwork) {
                        val label = qualityManager.getQualityLabel(result.actualQuality)
                        publishPlaybackRecovery(current, w10bStr(R.string.w10b_recovering_with_quality_fmt, "正在以 $label 恢复播放", label), successMessage = w10bStr(R.string.w10b_switched_quality_resumed_fmt, "已切换至 $label，播放已恢复", label))
                    }
                    val nextCachedDashVideos = result.cachedDashVideos.ifEmpty { current.cachedDashVideos }
                    val nextCachedDashAudios = result.cachedDashAudios.ifEmpty { current.cachedDashAudios }
                    val nextCachedDash = result.cachedDash ?: current.cachedDash
                    val cdnSelection = resolvePlaybackCdnCandidateSelection(
                        videoUrl = result.videoUrl,
                        audioUrl = result.audioUrl,
                        quality = result.actualQuality,
                        cachedDashVideos = nextCachedDashVideos,
                        cachedDashAudios = nextCachedDashAudios,
                        adaptiveDashSource = result.adaptiveDashSource
                    )
                    applyQualityChangeResult(
                        payload = QualityChangePayload(
                            playUrl = result.videoUrl,
                            audioUrl = result.audioUrl,
                            actualQuality = result.actualQuality,
                            adaptiveDashSource = result.adaptiveDashSource,
                            cachedDashVideos = nextCachedDashVideos,
                            cachedDashAudios = nextCachedDashAudios,
                            cachedDash = nextCachedDash,
                            requestedAudioQuality = result.requestedAudioQuality,
                            selectedAudioQuality = result.selectedAudioQuality,
                            availableAudioQualities = result.availableAudioQualities,
                            audioFallbackReason = result.audioFallbackReason,
                            qualityIds = result.qualityIds,
                            qualityLabels = result.qualityLabels,
                            vipQualityIds = result.vipQualityIds,
                            switchableQualityIds = result.switchableQualityIds,
                            wasFallback = result.wasFallback,
                            currentPos = currentPos,
                            playWhenReady = playWhenReadyAfterSwitch,
                            playbackQualityMode = playbackQualityMode
                        ),
                        reason = if (recoveringNetwork) QualityChangeReason.NETWORK_RECOVERY else QualityChangeReason.USER_EXPLICIT,
                        cdnSelection = cdnSelection,
                        sourceAlreadyApplied = false
                    )
                    telemetryAttempt?.applied(result.actualQuality, result.wasFallback)
                    pollQualitySwitchTelemetry()
                } else {
                    finishAttempt("failed", "no_playable_quality")
                    clearQualitySwitchPendingState()
                    if (recoveringNetwork) {
                        finishNetworkRecoveryFailure(current, w10bStr(R.string.w10b_next_quality_unplayable, "下一档清晰度也无法播放"))
                        return@launch
                    }
                    showQualitySwitchFailureDialog(
                        requestedQualityId = qualityId,
                        hasCachedDashTracks = hasCachedDashTracks,
                        cacheContainsRequestedQuality = cacheContainsRequestedQuality
                    )
                }
            } catch (e: CancellationException) {
                finishAttempt("canceled", "request_canceled")
                if (isCurrentRequest()) {
                    clearQualitySwitchPendingState()
                }
                throw e
            } catch (e: Exception) {
                finishAttempt("failed", com.android.purebilibili.core.util.loadErrorCategory(VideoLoadError.fromException(e)))
                if (!isCurrentRequest()) return@launch
                clearQualitySwitchPendingState()
                if (recoveringNetwork) {
                    finishNetworkRecoveryFailure(current, w10bStr(R.string.w10b_try_next_quality_failed, "尝试下一档清晰度失败"))
                    return@launch
                }
                showQualitySwitchFailureDialog(
                    requestedQualityId = qualityId,
                    loadError = VideoLoadError.fromException(e)
                )
            }
        }
    }
    
    // ========== Page Switch ==========

    internal fun setPageIdentityCommitListener(listener: ((PlaybackSwitch) -> Unit)?) {
        onPageIdentityCommitted = listener
    }

    internal fun hasPendingPageSwitch(): Boolean =
        pendingPageSwitchCid != null && pageSwitchJob?.isActive == true

    /** uiState 的筛选投影异步发布；旧分 P 快照不能再驱动加载或覆盖媒体缓存。 */
    internal fun isCurrentPlaybackSnapshot(snapshot: VideoPlaybackUiState.Success): Boolean {
        val committed = _uiState.value as? VideoPlaybackUiState.Success ?: return false
        return committed.info.bvid == snapshot.info.bvid && committed.info.cid == snapshot.info.cid
    }
    
    fun switchPage(
        pageIndex: Int,
        ignoreSavedProgress: Boolean = false,
        autoPlay: Boolean = true,
    ) = switchPageWithIntent(pageIndex, null, ignoreSavedProgress, autoPlay)

    internal fun switchPageWithIntent(
        pageIndex: Int,
        kind: PlaybackSwitchKind?,
        ignoreSavedProgress: Boolean = false,
        autoPlay: Boolean = true,
    ) {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val page = current.info.pages.getOrNull(pageIndex) ?: return
        cancelSleepAfterCurrentForSwitch(current.info.bvid, page.cid)
        // The playurl API identifies a part by the bvid/cid pair. Keep both values from the
        // same detail snapshot so a stale mutable session field cannot request another video's
        // stream while the UI is already showing the newly loaded detail.
        val targetBvid = current.info.bvid
        // currentCid used to be changed before the play-url request completed. A second tap was
        // then mistaken for the current page, while concurrent requests could commit/rollback in
        // any order. Keep the committed identity unchanged and allow only the latest request to win.
        if (page.cid == current.info.cid && pendingPageSwitchCid == null) {
            toast("\u5df2\u662f\u5f53\u524d\u5206P")
            return
        }
        if (page.cid == pendingPageSwitchCid && pageSwitchJob?.isActive == true) return
        resetNetworkRecoveryAttempts()
        _playbackRecoveryUpdate.value = null
        playbackRecoveryGeneration++
        pageSwitchJob?.cancel()
        val switchGeneration = ++pageSwitchGeneration
        pendingPageSwitchCid = page.cid
        pendingPlaybackResumeNotice = null
        playbackCoordinator.dismissResumeSuggestion()
        subtitleLoadToken += 1
        val previousCid = currentCid
        if (targetBvid.isNotEmpty() && previousCid > 0L) {
            flushPlaybackHeartbeatSnapshot(reason = "switch_page")
            saveCurrentPosition()
        }
        _uiState.update { state ->
            val latest = state as? VideoPlaybackUiState.Success ?: return@update state
            if (latest.info.bvid != targetBvid) return@update latest
            clearTransientPlaybackPreviewData(clearSubtitleFields(latest)).copy(
                // 取目标分 P 的播放地址期间保留当前画面，不进入整页加载或清晰度切换。
                isQualitySwitching = false,
                requestedQuality = null,
                partResumeNotice = null,
                pendingPlaybackTransitionPositionMs = null
            )
        }
        
        pageSwitchJob = viewModelScope.launch {
            try {
                val playUrlData = VideoRepository.getPlayUrlDataForPlaybackTransition(
                    bvid = targetBvid,
                    cid = page.cid,
                    qn = current.currentQuality,
                    audioLang = current.currentAudioLang
                )
                if (playUrlData != null) {
                    playUrlData.vibrationFileUrl?.let { vibrationUrl ->
                        officialVibrationTrackPlayer.load(targetBvid, page.cid, vibrationUrl)
                    }
                    //  [新增] 获取音频/视频偏好
                    val settingsCodecPreference = appContext?.let { 
                        com.android.purebilibili.core.store.SettingsManager.getVideoCodecSync(it) 
                    } ?: HEVC_CODEC_KEY
                    val sessionBlockedCodecs = playbackSessionStore.state.value.blockedVideoCodecs
                    val videoCodecPreference = resolveEffectiveVideoCodecPreference(
                        requestCodecOverride = null,
                        settingsCodecPreference = settingsCodecPreference,
                        sessionBlockedCodecs = sessionBlockedCodecs
                    )
                    val videoSecondCodecPreference = appContext?.let {
                        com.android.purebilibili.core.store.SettingsManager.getVideoSecondCodecSync(it)
                    } ?: AVC_CODEC_KEY
                    val preferredAudioQuality = appContext?.let { context ->
                        resolveRequestedAudioQuality(
                            defaultAudioQuality = com.android.purebilibili.core.store.player.PlayerSettingsStore
                                .getCachedDefaultAudioQuality(context),
                            rememberedAudioQuality = com.android.purebilibili.core.store.player.PlayerSettingsStore
                                .getCachedLastSelectedAudioQuality(context)
                        )
                    } ?: AUDIO_QUALITY_AUTO
                    val audioQualityPreference = appContext?.let { context ->
                        resolveAudioQualityForPlaybackLoad(
                            context, preferredAudioQuality, exoPlayer?.audioSessionId ?: C.AUDIO_SESSION_ID_UNSET,
                        )
                    } ?: preferredAudioQuality
                    
                    val isHevcSupported = com.android.purebilibili.core.util.MediaUtils.isHevcSupportedForPlayback(appContext)
                    val isAv1Supported = resolveEffectiveAv1Support(
                        deviceSupportsAv1 = com.android.purebilibili.core.util.MediaUtils.isAv1SupportedForPlayback(appContext),
                        sessionBlockedCodecs = sessionBlockedCodecs
                    )
                    val isDolbyVisionSupported = com.android.purebilibili.core.util.MediaUtils.isDolbyVisionSupported(appContext)
                    
                    val selection = playbackUseCase.resolvePlaybackSelection(
                        playUrlData = playUrlData,
                        targetQuality = current.currentQuality,
                        audioQualityPreference = audioQualityPreference,
                        playbackSpeed = exoPlayer?.playbackParameters?.speed ?: 1.0f,
                        videoCodecPreference = videoCodecPreference,
                        videoSecondCodecPreference = videoSecondCodecPreference,
                        playbackQualityMode = current.playbackQualityMode,
                        isHevcSupported = isHevcSupported,
                        isAv1Supported = isAv1Supported,
                        isDolbyVisionSupported = isDolbyVisionSupported,
                    )
                    val serverHistory = if (!ignoreSavedProgress) {
                        com.android.purebilibili.data.repository.HistoryRepository
                            .getPlaybackHistory(targetBvid, page.cid)
                            .onFailure { Logger.w("PlayerVM", "分 P 播放历史读取失败", it) }
                            .getOrNull()
                    } else null
                    val serverPosition = serverHistory?.resumePositionMs(page.cid)
                    val sharedAudioPosition = if (_isInAudioMode.value && !ignoreSavedProgress && serverPosition == null) {
                        appContext?.let { context ->
                            try {
                                com.android.purebilibili.core.store.AudioPlaybackProgressStore.read(
                                    context, com.android.purebilibili.core.store.TokenManager.midCache ?: 0L,
                                    targetBvid, page.cid,
                                )?.positionMs
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                Logger.w("PlayerVM", "Audio part checkpoint unavailable", error)
                                null
                            }
                        }
                    } else null
                    val restoredPosition = resolvePageSwitchStartPositionMs(
                        cachedPositionMs = serverPosition ?: sharedAudioPosition ?: playbackUseCase.getCachedPosition(targetBvid, page.cid),
                        pageDurationSeconds = page.duration,
                        ignoreSavedProgress = ignoreSavedProgress
                    )
                    
                    if (selection != null) {
                        if (switchGeneration != pageSwitchGeneration) return@launch
                        val cdnSelection = resolvePlaybackCdnCandidateSelection(
                            videoUrl = selection.videoUrl,
                            audioUrl = selection.audioUrl,
                            quality = selection.actualQuality,
                            cachedDashVideos = selection.cachedDashVideos,
                            cachedDashAudios = selection.cachedDashAudios,
                            adaptiveDashSource = selection.adaptiveDashSource
                        )
                        var committedState: VideoPlaybackUiState.Success? = null
                        // Commit both the media identity and its UI state before replacing the
                        // player source. Media3 may dispatch synchronous source callbacks; those
                        // callbacks must already observe the target page rather than stale P1.
                        // Automatic continuation and media controls also call switchPage directly.
                        // Notify the mounted detail screen for every successful switch, otherwise
                        // its internal-CID guard can reload the previous part after auto-advance.
                        currentCid = page.cid
                        aiSummaryJob?.cancel()
                        _uiState.update { state ->
                            val latest = (state as? VideoPlaybackUiState.Success)?.takeIf { it.info.bvid == targetBvid }
                                ?: current
                            val base = clearTransientPlaybackPreviewData(clearSubtitleFields(latest))
                            base.copy(
                                info = latest.info.copy(cid = page.cid),
                                playUrl = cdnSelection.playUrl,
                                audioUrl = cdnSelection.audioUrl,
                                startPosition = restoredPosition,
                                isQualitySwitching = false,
                                requestedQuality = null,
                                partResumeNotice = null,
                                pendingPlaybackTransitionPositionMs = restoredPosition.coerceAtLeast(0L),
                                currentQuality = selection.actualQuality,
                                adaptiveDashSource = cdnSelection.adaptiveDashSource,
                                qualityIds = selection.qualityIds,
                                qualityLabels = selection.qualityLabels,
                                vipQualityIds = selection.vipQualityIds,
                                switchableQualityIds = selection.switchableQualityIds,
                                cachedDashVideos = selection.cachedDashVideos,
                                cachedDashAudios = selection.cachedDashAudios,
                                cachedDash = selection.cachedDash,
                                preferredAudioQuality = preferredAudioQuality,
                                manualAudioQualityOutputDeviceId = null,
                                requestedAudioQuality = selection.requestedAudioQuality,
                                selectedAudioQuality = selection.selectedAudioQuality,
                                availableAudioQualities = selection.availableAudioQualities,
                                audioFallbackReason = selection.audioFallbackReason,
                                currentCdnIndex = 0,
                                allVideoUrls = cdnSelection.allVideoUrls,
                                allAudioUrls = cdnSelection.allAudioUrls,
                                cdnCandidateSources = cdnSelection.candidateSources,
                                cdnLineDiagnostics = cdnSelection.lineDiagnostics
                            ).also { committedState = it }
                        }
                        val switchedState = committedState ?: return@launch
                        _detailState.update { details ->
                            details.copy(
                                requestBvid = targetBvid,
                                requestCid = page.cid,
                                info = switchedState.info,
                            )
                        }
                        // 只提交获胜请求的动作，取消或失败不能影响下一次选择。
                        clearPlayerAdvance()
                        onPageIdentityCommitted?.invoke(PlaybackSwitch(targetBvid, page.cid, kind))
                        val matchedPlaylistIndex = PlaylistManager.playlist.value.indexOfFirst { item ->
                            item.bvid == targetBvid && item.cid == page.cid
                        }
                        if (matchedPlaylistIndex >= 0 && PlaylistManager.currentIndex.value != matchedPlaylistIndex) {
                            PlaylistManager.playAt(matchedPlaylistIndex)
                        }
                        exoPlayer?.let { PlayerHistorySessions.forPlayer(it).bindMedia(targetBvid, page.cid) }
                        playResolvedPlayback(
                            videoUrl = cdnSelection.playUrl,
                            audioUrl = cdnSelection.audioUrl,
                            adaptiveDashSource = cdnSelection.adaptiveDashSource,
                            startPositionMs = restoredPosition,
                            playWhenReady = autoPlay,
                            cdnFallbackState = cdnSelection.fallbackState,
                            cdnCacheKeysByUrl = cdnSelection.cdnCacheKeysByUrl
                        )
                        publishSubjectSnapshot(switchedState)
                        appContext?.let { context ->
                            exoPlayer?.let { player ->
                                MiniPlayerManager.getInstance(context).syncCurrentVideoInfo(
                                    switchedState,
                                    expectedPlayer = player,
                                )
                            }
                        }
                        monitorPlaybackTransitionPosition(restoredPosition.coerceAtLeast(0L))
                        startHeartbeat()
                        interactiveCurrentEdgeId = 0L
                        loadPlayerInfo(targetBvid, page.cid)
                        requestDemandedVideoUiWork()
                        toast("\u5df2\u5207\u6362\u81f3 P${pageIndex + 1}")
                        return@launch
                    }
                }
                if (switchGeneration != pageSwitchGeneration) return@launch
                currentCid = previousCid
                _uiState.update { state ->
                    val latest = state as? VideoPlaybackUiState.Success ?: return@update state
                    if (latest.info.bvid != targetBvid) return@update latest
                    latest.copy(
                        isQualitySwitching = false,
                        pendingPlaybackTransitionPositionMs = null
                    )
                }
                toast("\u5206P\u5207\u6362\u5931\u8d25")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (switchGeneration != pageSwitchGeneration) return@launch
                currentCid = previousCid
                _uiState.update { state ->
                    val latest = state as? VideoPlaybackUiState.Success ?: return@update state
                    if (latest.info.bvid != targetBvid) return@update latest
                    latest.copy(
                        isQualitySwitching = false,
                        pendingPlaybackTransitionPositionMs = null
                    )
                }
                toast("\u5206P\u5207\u6362\u5931\u8d25")
            } finally {
                if (switchGeneration == pageSwitchGeneration) {
                    pendingPageSwitchCid = null
                    pageSwitchJob = null
                }
            }
        }
        keepServiceForPlaybackContinuation(pageSwitchJob)
    }

    private fun maybeAnnounceRestoredPlaybackPosition() {
        val notice = pendingPlaybackResumeNotice ?: return
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        if (notice.requestToken != currentLoadRequestToken ||
            notice.bvid != currentBvid || notice.cid != currentCid
        ) {
            pendingPlaybackResumeNotice = null
            return
        }
        if (current.info.bvid != notice.bvid || current.info.cid != notice.cid) return
        val player = exoPlayer ?: return
        if (!hasReachedSavedPlaybackPosition(
                targetPositionMs = notice.positionMs,
                currentPositionMs = player.currentPosition,
                playerReady = player.playbackState == Player.STATE_READY,
            )
        ) return
        // Clear before sending so READY/first-frame callbacks cannot show the same notice twice.
        pendingPlaybackResumeNotice = null
        viewModelScope.launch {
            if (notice.requestToken == currentLoadRequestToken) {
                _toastEvent.send(
                    PlayerToastMessage(
                        message = buildPlaybackResumeNoticeMessage(notice.positionMs),
                        presentation = PlayerToastPresentation.PlaybackResume,
                        mediaKey = notice.mediaKey,
                    ),
                )
            }
        }
    }

    fun dismissResumePlaybackSuggestion() {
        playbackCoordinator.dismissResumeSuggestion()
    }

    /** 用户关闭「上次看到第 N P」提示（点击跳转或左滑移除后调用）。 */
    fun dismissPartResumeNotice() {
        var hadNotice = false
        _uiState.update { state ->
            val current = state as? VideoPlaybackUiState.Success ?: return@update state
            if (current.partResumeNotice != null) {
                hadNotice = true
                current.copy(partResumeNotice = null)
            } else {
                current
            }
        }
        if (hadNotice) {
            dismissedPartResumeNoticeToken = currentLoadRequestToken
        }
    }

    /** 「上次看到第 N P」提示点击跳转：仅当提示仍绑定当前加载与视频时生效。 */
    fun jumpToLastPlayedPart() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val notice = current.partResumeNotice ?: return
        val stale = notice.requestToken != currentLoadRequestToken ||
            notice.bvid != current.info.bvid ||
            notice.currentCid != current.info.cid
        if (stale) {
            dismissPartResumeNotice()
            return
        }
        dismissPartResumeNotice()
        switchPage(notice.partIndex)
    }

    fun continueResumePlaybackSuggestion() {
        val suggestion = playbackCoordinator.consumeResumeSuggestion() ?: return

        val current = _uiState.value as? VideoPlaybackUiState.Success
        if (current != null &&
            current.info.bvid == suggestion.targetBvid &&
            current.info.pages.isNotEmpty()
        ) {
            val pageIndex = current.info.pages.indexOfFirst { page ->
                page.cid == suggestion.targetCid
            }
            if (pageIndex >= 0) {
                switchPage(pageIndex)
                return
            }
        }

        markInPageInitiatedPlayback(suggestion.targetBvid, suggestion.targetCid)
        loadVideo(
            bvid = suggestion.targetBvid,
            cid = suggestion.targetCid,
            autoPlay = true
        )
    }

    private fun maybeEmitResumePlaybackSuggestion(
        requestCid: Long,
        loadedInfo: ViewInfo
    ) {
        val context = appContext
        val promptEnabled = context?.let {
            com.android.purebilibili.core.store.SettingsManager.getResumePlaybackPromptEnabledSync(it)
        } ?: true

        playbackCoordinator.refreshResumeSuggestion(
            requestCid = requestCid,
            loadedInfo = loadedInfo,
            promptEnabled = promptEnabled,
            hasPromptedBefore = { key ->
                context?.let {
                    com.android.purebilibili.core.store.SettingsManager.hasResumePlaybackPromptShown(it, key)
                } ?: false
            },
            markPromptShown = { promptKey ->
                context?.let {
                    com.android.purebilibili.core.store.SettingsManager.markResumePlaybackPromptShown(
                        context = it,
                        promptKey = promptKey
                    )
                }
            },
            progressLookup = { bvid, cid ->
                playbackUseCase.getCachedPosition(bvid, cid)
            }
        )
    }

    private suspend fun switchToInteractiveCid(targetCid: Long, targetEdgeId: Long? = null): Boolean {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return false
        if (targetCid <= 0L) return false
        if (targetCid == currentCid) {
            val edgeId = targetEdgeId?.takeIf { it > 0L } ?: interactiveCurrentEdgeId.takeIf { it > 0L }
            if (edgeId == null || interactiveGraphVersion <= 0L || !current.info.isInteractiveVideo) return false

            var applied = false
            VideoRepository.getInteractEdgeInfo(
                bvid = current.info.bvid,
                graphVersion = interactiveGraphVersion,
                edgeId = edgeId
            ).onSuccess { data ->
                val resolvedEdgeId = data.edgeId.takeIf { it > 0L } ?: edgeId
                val startPositionMs = resolveInteractiveEdgeStartPositionMs(data, resolvedEdgeId)
                if (startPositionMs >= 0L) {
                    playbackUseCase.seekTo(startPositionMs)
                }
                processInteractiveEdgeData(current, data)
                applied = true
            }.onFailure { e ->
                Logger.w("PlayerVM", "Interactive same-cid edge load failed: ${e.message}")
            }
            return applied
        }

        return try {
            val expectedBvid = current.info.bvid
            val playUrlData = VideoRepository.getPlayUrlData(
                bvid = expectedBvid,
                cid = targetCid,
                qn = current.currentQuality,
                audioLang = current.currentAudioLang
            ) ?: VideoRepository.getPlayUrlDataForDownload(
                bvid = expectedBvid,
                cid = targetCid,
                qn = current.currentQuality,
                audioLang = current.currentAudioLang
            ) ?: return false
            playUrlData.vibrationFileUrl?.let { vibrationUrl ->
                officialVibrationTrackPlayer.load(expectedBvid, targetCid, vibrationUrl)
            }

            val settingsCodecPreference = appContext?.let {
                com.android.purebilibili.core.store.SettingsManager.getVideoCodecSync(it)
            } ?: HEVC_CODEC_KEY
            val sessionBlockedCodecs = playbackSessionStore.state.value.blockedVideoCodecs
            val videoCodecPreference = resolveEffectiveVideoCodecPreference(
                requestCodecOverride = null,
                settingsCodecPreference = settingsCodecPreference,
                sessionBlockedCodecs = sessionBlockedCodecs
            )
            val videoSecondCodecPreference = appContext?.let {
                com.android.purebilibili.core.store.SettingsManager.getVideoSecondCodecSync(it)
            } ?: AVC_CODEC_KEY
            val audioQualityPreference = current.requestedAudioQuality

            val isHevcSupported = com.android.purebilibili.core.util.MediaUtils.isHevcSupportedForPlayback(appContext)
            val isAv1Supported = resolveEffectiveAv1Support(
                deviceSupportsAv1 = com.android.purebilibili.core.util.MediaUtils.isAv1SupportedForPlayback(appContext),
                sessionBlockedCodecs = sessionBlockedCodecs
            )
            val isDolbyVisionSupported = com.android.purebilibili.core.util.MediaUtils.isDolbyVisionSupported(appContext)

            val selection = playbackUseCase.resolvePlaybackSelection(
                playUrlData = playUrlData,
                targetQuality = current.currentQuality,
                audioQualityPreference = audioQualityPreference,
                playbackSpeed = exoPlayer?.playbackParameters?.speed ?: 1.0f,
                videoCodecPreference = videoCodecPreference,
                videoSecondCodecPreference = videoSecondCodecPreference,
                playbackQualityMode = current.playbackQualityMode,
                isHevcSupported = isHevcSupported,
                isAv1Supported = isAv1Supported,
                isDolbyVisionSupported = isDolbyVisionSupported,
            ) ?: return false

            val cdnSelection = resolvePlaybackCdnCandidateSelection(
                videoUrl = selection.videoUrl,
                audioUrl = selection.audioUrl,
                quality = selection.actualQuality,
                cachedDashVideos = selection.cachedDashVideos,
                cachedDashAudios = selection.cachedDashAudios,
                adaptiveDashSource = selection.adaptiveDashSource
            )

            // 与 switchPage 一致：在替换播放器源之前提交媒体身份与 UI 状态，并通知详情页同步
            // playback identity，避免详情页的 internal-CID guard 误判回退并重播旧分支。
            // 同时清空上一分支的选项面板，对齐 PiliPlus onReset(isStein: true)。
            _interactiveChoicePanel.value = InteractiveChoicePanelUiState()
            currentCid = targetCid
            aiSummaryJob?.cancel()
            subtitleLoadToken += 1
            var committedState: VideoPlaybackUiState.Success? = null
            _uiState.update { state ->
                val latest = (state as? VideoPlaybackUiState.Success)
                    ?.takeIf { it.info.bvid == expectedBvid }
                    ?: current
                clearTransientPlaybackPreviewData(clearSubtitleFields(latest)).copy(
                    info = latest.info.copy(cid = targetCid),
                    playUrl = cdnSelection.playUrl,
                    audioUrl = cdnSelection.audioUrl,
                    startPosition = 0L,
                    pendingPlaybackTransitionPositionMs = 0L,
                    currentQuality = selection.actualQuality,
                    adaptiveDashSource = cdnSelection.adaptiveDashSource,
                    videoDurationMs = playUrlData.timelength.coerceAtLeast(0L),
                    qualityIds = selection.qualityIds,
                    qualityLabels = selection.qualityLabels,
                    vipQualityIds = selection.vipQualityIds,
                    switchableQualityIds = selection.switchableQualityIds,
                    cachedDashVideos = selection.cachedDashVideos,
                    cachedDashAudios = selection.cachedDashAudios,
                    cachedDash = selection.cachedDash,
                    manualAudioQualityOutputDeviceId = null,
                    requestedAudioQuality = selection.requestedAudioQuality,
                    selectedAudioQuality = selection.selectedAudioQuality,
                    availableAudioQualities = selection.availableAudioQualities,
                    audioFallbackReason = selection.audioFallbackReason,
                    currentCdnIndex = 0,
                    allVideoUrls = cdnSelection.allVideoUrls,
                    allAudioUrls = cdnSelection.allAudioUrls,
                    cdnCandidateSources = cdnSelection.candidateSources,
                    cdnLineDiagnostics = cdnSelection.lineDiagnostics
                ).also { committedState = it }
            }
            val switchedState = committedState ?: return false
            _detailState.update { details ->
                details.copy(
                    requestBvid = expectedBvid,
                    requestCid = targetCid,
                    info = switchedState.info,
                )
            }
            clearPlayerAdvance()
            onPageIdentityCommitted?.invoke(PlaybackSwitch(expectedBvid, targetCid, null))
            exoPlayer?.let { PlayerHistorySessions.forPlayer(it).bindMedia(expectedBvid, targetCid) }
            playResolvedPlayback(
                videoUrl = cdnSelection.playUrl,
                audioUrl = cdnSelection.audioUrl,
                adaptiveDashSource = cdnSelection.adaptiveDashSource,
                startPositionMs = 0L,
                playWhenReady = true,
                cdnFallbackState = cdnSelection.fallbackState,
                cdnCacheKeysByUrl = cdnSelection.cdnCacheKeysByUrl,
                mediaCid = targetCid
            )
            publishSubjectSnapshot(switchedState)
            appContext?.let { context ->
                exoPlayer?.let { player ->
                    MiniPlayerManager.getInstance(context).syncCurrentVideoInfo(
                        switchedState,
                        expectedPlayer = player,
                    )
                }
            }
            monitorPlaybackTransitionPosition(0L)
            startHeartbeat()
            loadPlayerInfo(
                expectedBvid,
                targetCid,
                preferredEdgeId = targetEdgeId ?: interactiveCurrentEdgeId.takeIf { it > 0L }
            )
            requestDemandedVideoUiWork()
            true
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Logger.w("PlayerVM", "switchToInteractiveCid failed: ${e.message}")
            false
        }
    }
    
    // ==========  Plugin System (SponsorBlock等) ==========

    private fun currentPluginVideoKey(): PluginVideoKey? {
        val key = playerPluginVideoKey ?: return null
        val state = _uiState.value as? VideoPlaybackUiState.Success ?: return null
        return key.takeIf { state.info.bvid == it.bvid && state.info.cid == it.cid }
    }

    private fun isActivePlayerPluginSession(entry: PlayerPluginSessionEntry): Boolean =
        playerPluginSessionHost.isCurrent(entry) &&
            currentPluginVideoKey() == entry.videoKey &&
            PluginManager.isEnabled(entry.definition.id)

    private fun currentReadyPlayerSessions(): List<PlayerPluginSessionEntry> =
        currentPluginVideoKey()?.let(playerPluginSessionHost::readySessions) ?: emptyList()

    private fun currentSponsorSessionEntry(): PlayerPluginSessionEntry? =
        currentReadyPlayerSessions().firstOrNull {
            it.session is SponsorBlockSessionApi && isActivePlayerPluginSession(it)
        }

    private fun onPlayerPluginSessionLoaded(entry: PlayerPluginSessionEntry) {
        if (!isActivePlayerPluginSession(entry)) return
        val session = entry.session as? SponsorBlockSessionApi
        if (session != null) {
            sponsorBlockRetryJob?.cancel()
            sponsorBlockRetryJob = null
            sponsorBlockLoadFailures = 0
            publishSponsorSegments(session)
            updateSponsorVideoLabel(entry.videoKey.bvid, entry.videoKey.cid, session.getSegments())
            refreshSponsorContributionAvailability()
            scheduleSponsorCidReplacement(entry)
        }
        lastPluginDispatchPositionMs = null
        signalPlaybackTaskChanges()
    }

    private fun onPlayerPluginSessionLoadFailed(entry: PlayerPluginSessionEntry, error: Exception) {
        if (!isActivePlayerPluginSession(entry)) return
        if (entry.session is SponsorBlockSessionApi) {
            sponsorBlockLoadFailures += 1
            val retryDelayMs = (2_000L shl (sponsorBlockLoadFailures - 1).coerceAtMost(4))
                .coerceAtMost(30_000L)
            sponsorBlockRetryJob?.cancel()
            sponsorBlockRetryJob = viewModelScope.launch {
                delay(retryDelayMs)
                if (isActivePlayerPluginSession(entry)) {
                    playerPluginSessionHost.retryLoad(entry.definition.id)
                }
            }
            Logger.e("PlayerVM", "${entry.definition.name} load failed; retry in ${retryDelayMs}ms", error)
        } else {
            Logger.e("PlayerVM", "${entry.definition.name} onVideoLoad failed", error)
        }
    }

    private fun publishSponsorSegments(session: SponsorBlockSessionApi) {
        _sponsorProgressMarkers.value = session.getProgressMarkers()
        _sponsorSegmentInfo.value = session.getSegmentInfo()
    }

    private fun scheduleSponsorCidReplacement(entry: PlayerPluginSessionEntry? = currentSponsorSessionEntry()) {
        if (entry == null) return
        val session = entry.session as? SponsorBlockPlaybackSession ?: return
        if (sponsorCidReplacementEntry === entry) return
        val player = exoPlayer ?: return
        val mediaItem = player.currentMediaItem ?: return
        val info = (_uiState.value as? VideoPlaybackUiState.Success)?.info ?: return
        val token = currentLoadRequestToken
        fun isCurrent(): Boolean = currentLoadRequestToken == token && exoPlayer === player &&
            player.currentMediaItem === mediaItem && isActivePlayerPluginSession(entry) &&
            PlayerHistorySessions.forPlayer(player).isBoundTo(info.bvid, info.cid)

        if (!player.isPlaying || !isCurrent()) return
        val candidates = session.cidReplacementCandidates(info, player.duration)
        if (candidates.isEmpty()) return

        sponsorCidReplacementEntry = entry
        sponsorCidReplacementJob = viewModelScope.launch {
            try {
                if (session.migrateCidReplacement(candidates, ::isCurrent) && isCurrent()) {
                    publishRefreshedSponsorSegments(entry, session)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Logger.w("PlayerVM", "CID replacement check failed")
            }
        }
    }

    private fun restoreSponsorMutedVolume() {
        sponsorMutedOriginalVolume?.let {
            exoPlayer?.volume = com.android.purebilibili.core.player.PlayerVolumeController
                .resolveRestoredVolume(it)
        }
        sponsorMutedOriginalVolume = null
        sponsorMuteRestoreAtMs = null
        _sponsorMuteBannerUiState.value = null
    }

    private fun clearSponsorUndoSkipUi() {
        sponsorUndoSkipDismissJob?.cancel()
        sponsorUndoSkipDismissJob = null
        _sponsorUndoSkipUiState.value = null
    }

    private fun showSponsorUndoSkipBanner(state: SponsorUndoSkipUiState) {
        sponsorUndoSkipDismissJob?.cancel()
        _sponsorUndoSkipUiState.value = state
        sponsorUndoSkipDismissJob = viewModelScope.launch {
            delay(5_000L)
            if (_sponsorUndoSkipUiState.value?.segmentId == state.segmentId) {
                _sponsorUndoSkipUiState.value = null
            }
        }
    }

    private fun onPlayerPluginSessionEnded(entry: PlayerPluginSessionEntry) {
        lastPluginDispatchPositionMs = null
        signalPlaybackTaskChanges()
        if (entry.session !is SponsorBlockSessionApi) return
        if (sponsorCidReplacementEntry === entry) {
            sponsorCidReplacementJob?.cancel()
            sponsorCidReplacementJob = null
            sponsorCidReplacementEntry = null
        }
        localSponsorRefreshJob?.cancel()
        localSponsorRefreshJob = null
        sponsorBlockRetryJob?.cancel()
        sponsorBlockRetryJob = null
        sponsorBlockLoadFailures = 0
        _sponsorProgressMarkers.value = emptyList()
        _sponsorSegmentInfo.value = emptyList()
        clearSponsorSkipUi()
        clearSponsorUndoSkipUi()
        sponsorVideoLabels.value = emptyMap()
        _uiState.update { state ->
            if (state is VideoPlaybackUiState.Success && state.sponsorVideoLabel.isNotEmpty()) {
                state.copy(sponsorVideoLabel = "")
            } else state
        }
        sponsorContributionRequest = null
        sponsorPreviewJob?.cancel()
        sponsorPreviewJob = null
        sponsorContributionDraftMemory.clear()
        _sponsorContributionUiState.value = SponsorContributionUiState()
        restoreSponsorMutedVolume()
    }

    /** Cached detail restoration bypasses the normal post-load plugin plan. */
    private fun restoreSponsorPlaybackState(state: VideoPlaybackUiState.Success) {
        bindOnlineCountRequest(state.info.bvid, state.info.cid)
        val sponsorEnabled = currentSponsorSessionEntry() != null
        if (sponsorEnabled && state.sponsorVideoLabel.isNotEmpty()) {
            val key = state.info.bvid to state.info.cid
            sponsorVideoLabels.update { labels ->
                if (labels.containsKey(key)) labels else {
                    (labels + (key to state.sponsorVideoLabel)).entries.toList().takeLast(16)
                        .associate { it.key to it.value }
                }
            }
        }
        // Repeated reconciliation must not cancel an in-flight segment request.
        if (pluginCheckJob?.isActive != true) startPlaybackTasks()
    }

    private fun loadRelatedVideosForRequest(
        bvid: String,
        requestToken: Long,
        primaryLoad: Job? = activeLoadJob,
    ) {
        relatedLoadJob?.cancel()
        relatedLoadJob = viewModelScope.launch {
            if (!awaitRelatedVideoRequest(primaryLoad) {
                    currentLoadRequestToken == requestToken
                }
            ) return@launch
            repeat(2) { attempt ->
                if (currentLoadRequestToken != requestToken) return@launch
                // 详情和取流结束后请求列表元数据，不额外等待首帧；
                // 入场发布仍受下方门控约束，切换视频会取消等待及请求。
                logVideoLoadStage(VideoLoadStage.RELATED_REQUEST_STARTED, requestToken)
                val result = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                    VideoRepository.getRelatedVideosResult(bvid)
                } ?: Result.failure(IllegalStateException(w10bStr(R.string.w10b_related_timeout, "相关推荐请求超时")))
                if (result.isFailure && attempt == 0) {
                    delay(500L)
                    return@repeat
                }
                // Tag metadata is opt-in ancillary work, not part of the related API's timeout.
                val related = filterRelatedVideoRecommendations(
                    result.getOrDefault(emptyList()),
                )
                val loadState = if (result.isSuccess) VideoPlaybackUiState.RelatedLoadState.READY
                    else VideoPlaybackUiState.RelatedLoadState.FAILED
                // Keep the request concurrent with entry, but publish its UI and playlist work
                // only after the entry work gate opens, even if playback fails.
                if (!awaitRelatedVideoPublication(relatedPublicationAllowed) {
                        currentLoadRequestToken == requestToken
                    }
                ) return@launch
                val immutableRelated = related.toImmutableList()
                _detailState.update { state ->
                    if (state.requestToken == requestToken) {
                        state.copy(related = immutableRelated, relatedLoadState = loadState)
                    } else state
                }
                logVideoLoadStage(VideoLoadStage.RELATED_RESULT, requestToken)
                _uiState.update { state ->
                    if (state is VideoPlaybackUiState.Success &&
                        state.info.bvid == bvid &&
                        currentLoadRequestToken == requestToken
                    ) state.copy(related = related, relatedLoadState = loadState) else state
                }
                val latest = _uiState.value as? VideoPlaybackUiState.Success ?: return@launch
                if (latest.info.bvid == bvid &&
                    currentLoadRequestToken == requestToken && result.isSuccess
                ) {
                    val rules = com.android.purebilibili.core.store.ContentFilterRules.current.value
                    updatePlaylist(latest.info, related.filter {
                        rules?.blocksVideo(it.title, it.owner.mid, surface = com.android.purebilibili.core.store.ContentVideoSurface.RELATED) != true
                    })
                }
                return@launch
            }
        }
    }

    private fun scheduleDeferredPostLoadWork(
        loadedBvid: String,
        loadedCid: Long,
        loadedAid: Long,
        loadedOwnerMid: Long,
        isLoggedIn: Boolean,
        requestToken: Long
    ) {
        // 首次发布或换 P 时，只有当前已打开的面板/拖动预览才需要这些内容。
        requestDemandedVideoUiWork()
        buildPlaybackPostLoadPlan(isLoggedIn = isLoggedIn)
            .groupBy { spec -> spec.delayMs }
            .toSortedMap()
            .forEach { (delayMs, tasks) ->
                viewModelScope.launch {
                    delay(delayMs)
                    val currentSuccess = _uiState.value as? VideoPlaybackUiState.Success ?: return@launch
                    if (currentLoadRequestToken != requestToken ||
                        currentSuccess.info.bvid != loadedBvid || currentSuccess.info.cid != loadedCid) {
                        return@launch
                    }
                    tasks.forEach { spec ->
                        when (spec.task) {
                            PlaybackPostLoadTask.PLAYER_INFO -> loadPlayerInfo(
                                bvid = loadedBvid,
                                cid = loadedCid,
                                requestToken = requestToken
                            )
                            PlaybackPostLoadTask.REFRESH_DEFERRED_SIGNALS -> refreshDeferredPlaybackSignals(
                                bvid = loadedBvid,
                                aid = loadedAid,
                                ownerMid = loadedOwnerMid,
                                requestToken = requestToken
                            )
                            PlaybackPostLoadTask.LOAD_FOLLOWING_MIDS -> loadFollowingMids()
                            PlaybackPostLoadTask.OWNER_STATS -> loadOwnerStats(
                                bvid = loadedBvid,
                                ownerMid = loadedOwnerMid
                            )
                            PlaybackPostLoadTask.VIDEO_TAGS -> loadVideoTags(loadedBvid)
                            PlaybackPostLoadTask.ONLINE_COUNT -> bindOnlineCountRequest(
                                loadedBvid,
                                loadedCid
                            )
                            PlaybackPostLoadTask.HEARTBEAT -> startHeartbeat()
                            PlaybackPostLoadTask.PLUGIN_ON_VIDEO_LOAD -> {
                                sponsorContributionRequest = null
                                sponsorPreviewJob?.cancel()
                                sponsorPreviewJob = null
                                sponsorContributionDraftMemory.clear()
                                _sponsorContributionUiState.value = SponsorContributionUiState()
                                refreshSponsorContributionAvailability()
                            }
                            PlaybackPostLoadTask.START_PLUGIN_CHECK -> startPlaybackTasks()
                        }
                    }
                }
            }
    }

    private fun finishQualitySwitchTelemetry(outcome: String, reason: String) {
        qualityTelemetryTimeoutJob?.cancel()
        qualityTelemetryTimeoutJob = null
        val pending = pendingQualityTelemetry ?: return
        pendingQualityTelemetry = null
        if (!AnalyticsHelper.isCollectionEnabled() ||
            pending.collectionGeneration != AnalyticsHelper.collectionGeneration()
        ) return
        val isCurrent = pending.bvid == currentBvid && pending.cid == currentCid &&
            pending.requestToken == currentLoadRequestToken
        pending.attempt.finish(
            if (isCurrent) outcome else "canceled",
            if (isCurrent) reason else "media_changed",
            android.os.SystemClock.elapsedRealtime()
        )?.let(AnalyticsHelper::logQualitySwitchResult)
    }

    private fun pollQualitySwitchTelemetry() {
        val pending = pendingQualityTelemetry ?: return
        if (!AnalyticsHelper.isCollectionEnabled() ||
            pending.collectionGeneration != AnalyticsHelper.collectionGeneration()
        ) {
            pendingQualityTelemetry = null
            qualityTelemetryTimeoutJob?.cancel()
            qualityTelemetryTimeoutJob = null
            return
        }
        val result = pending.attempt.poll(
            nowMs = android.os.SystemClock.elapsedRealtime(),
            isCurrent = pending.bvid == currentBvid && pending.cid == currentCid &&
                pending.requestToken == currentLoadRequestToken,
            ready = exoPlayer?.playbackState == Player.STATE_READY && exoPlayer?.playerError == null
        ) ?: return
        pendingQualityTelemetry = null
        qualityTelemetryTimeoutJob?.cancel()
        qualityTelemetryTimeoutJob = null
        AnalyticsHelper.logQualitySwitchResult(result)
    }

    private fun scheduleQualitySwitchTelemetryTimeout(
        attempt: com.android.purebilibili.core.util.QualitySwitchTelemetryAttempt,
    ) {
        qualityTelemetryTimeoutJob?.cancel()
        qualityTelemetryTimeoutJob = viewModelScope.launch {
            delay((attempt.timeoutAtMs - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            if (pendingQualityTelemetry?.attempt === attempt) pollQualitySwitchTelemetry()
        }
    }

    /** 用播放器实际时长补齐 uiState，覆盖加载阶段拿不到分 P 时长的情况。 */
    private fun syncPlaybackDurationFromPlayer() {
        val playerDurationMs = exoPlayer?.duration ?: return
        if (playerDurationMs <= 0L || playerDurationMs == C.TIME_UNSET) return
        _uiState.update { state ->
            if (state is VideoPlaybackUiState.Success &&
                state.videoDurationMs != playerDurationMs
            ) {
                state.copy(videoDurationMs = playerDurationMs)
            } else {
                state
            }
        }
    }

    /** Sample locally using existing player callbacks and the plugin polling tick. */
    private fun samplePlaybackAnalytics(
        discontinuity: Boolean = false,
        ended: Boolean = false,
        positionMs: Long? = null
    ) {
        if (!AnalyticsHelper.isCollectionEnabled()) {
            playbackAnalyticsTracker.reset()
            return
        }
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        if (current.info.bvid != currentBvid || current.info.cid != currentCid) return
        val player = exoPlayer ?: return
        val durationMs = player.duration
        val update = playbackAnalyticsTracker.sample(
            key = "${current.info.bvid}:${current.info.cid}",
            positionMs = positionMs ?: player.currentPosition,
            durationMs = durationMs,
            isPlaying = player.isPlaying,
            nowMs = android.os.SystemClock.elapsedRealtime(),
            discontinuity = discontinuity,
            ended = ended
        )
        if (update.started) {
            AnalyticsHelper.logVideoPlay(
                videoId = current.info.bvid,
                title = "",
                duration = durationMs / 1000L
            )
        }
        update.checkpoints.forEach { checkpoint ->
            AnalyticsHelper.logVideoProgress(
                videoId = "${current.info.bvid}:${current.info.cid}",
                progress = checkpoint,
                watchTime = update.watchTimeSeconds
            )
        }
        if (update.completed) {
            AnalyticsHelper.logVideoComplete(current.info.bvid, update.watchTimeSeconds)
        }
    }

    private fun signalPlaybackTaskChanges() {
        pluginCheckChanges.trySend(Unit)
        playbackSamplingChanges.trySend(Unit)
    }

    private fun startPlaybackTasks() {
        if (playbackSamplingJob?.isActive != true) {
            playbackSamplingJob = viewModelScope.launch {
                runPlaybackTaskLoop(
                    changes = playbackSamplingChanges,
                    pollingIntervalMs = {
                        resolvePlaybackSamplingIntervalMs(
                            isPlaying = exoPlayer?.isPlaying == true,
                            isLoading = exoPlayer?.isLoading == true,
                            analyticsEnabled = AnalyticsHelper.isCollectionEnabled(),
                            cdnEnabled = CdnTransferRuntime.enabled,
                        )
                    },
                ) {
                    val player = exoPlayer
                    if (player?.isPlaying == true) samplePlaybackAnalytics()
                    if (player != null && CdnTransferRuntime.enabled) {
                        CdnTransferRuntime.playback(
                            (player.bufferedPosition - player.currentPosition).coerceAtLeast(0),
                            (player.videoFormat?.bitrate?.coerceAtLeast(0)?.toLong() ?: 0L) +
                                (player.audioFormat?.bitrate?.coerceAtLeast(0)?.toLong() ?: 0L),
                        )
                    }
                }
            }
        }
        if (pluginCheckJob?.isActive == true) {
            signalPlaybackTaskChanges()
            return
        }
        lastPluginDispatchPositionMs = null
        pluginCheckJob = viewModelScope.launch {
            runPlaybackTaskLoop(
                changes = pluginCheckChanges,
                pollingIntervalMs = {
                    resolvePluginPollingIntervalMs(
                        hasPlugins = currentReadyPlayerSessions().isNotEmpty(),
                        isPlaying = exoPlayer?.isPlaying == true,
                    )
                },
            ) {
                val player = exoPlayer?.takeIf { it.isPlaying } ?: return@runPlaybackTaskLoop
                val plugins = currentReadyPlayerSessions()
                if (plugins.isEmpty()) return@runPlaybackTaskLoop
                val currentPos = playbackUseCase.getCurrentPosition()
                val restoreAt = sponsorMuteRestoreAtMs
                if (restoreAt != null && currentPos >= restoreAt) {
                    restoreSponsorMutedVolume()
                }
                if (!shouldDispatchPluginPositionUpdate(
                        lastDispatchedPositionMs = lastPluginDispatchPositionMs,
                        currentPositionMs = currentPos
                    )
                ) {
                    return@runPlaybackTaskLoop
                }
                lastPluginDispatchPositionMs = currentPos
                
                for (entry in plugins) {
                    if (!isActivePlayerPluginSession(entry)) continue
                    val plugin = entry.session
                    if (plugin is SponsorBlockSessionApi &&
                        _sponsorContributionUiState.value.phase == SponsorContributionPhase.PREVIEWING
                    ) continue
                    try {
                        val action = plugin.onPositionUpdate(currentPos)
                        if (exoPlayer !== player || !player.isPlaying) return@runPlaybackTaskLoop
                        if (!isActivePlayerPluginSession(entry)) continue
                        when (action) {
                            is SkipAction.SkipTo -> {
                                val snapshot = buildSponsorBlockVideoSnapshot(_uiState.value)
                                val playerDurationMs = playbackUseCase.getDuration()
                                val resolvedTargetPositionMs = resolveSponsorBlockSkipTargetPositionMs(
                                    requestedPositionMs = action.positionMs,
                                    durationMs = playerDurationMs,
                                )
                                clearSponsorSkipUi()
                                playbackUseCase.seekTo(position = resolvedTargetPositionMs)
                                recordSponsorBlockSkip(
                                    snapshot = snapshot,
                                    segmentId = action.segmentId,
                                    segmentCategoryName = action.categoryName,
                                    startMs = action.startMs,
                                    endMs = resolvedTargetPositionMs,
                                    trigger = SponsorBlockSkipTrigger.AUTO
                                )
                                val showUndoBanner = (plugin as? SponsorBlockSessionApi)?.isSkipUndoBannerEnabled() == true
                                val undoState = if (showUndoBanner) {
                                    buildSponsorUndoSkipUiState(
                                        segmentId = action.segmentId,
                                        categoryName = action.categoryName,
                                        startMs = action.startMs,
                                        endMs = resolvedTargetPositionMs,
                                    )
                                } else null
                                if (undoState != null) {
                                    showSponsorUndoSkipBanner(undoState)
                                } else if (action.showToast) {
                                    toast(action.reason)
                                }
                                Logger.d(
                                    "PlayerVM",
                                    "Plugin ${entry.definition.name} skip: requested=${action.positionMs}ms, " +
                                        "resolved=${resolvedTargetPositionMs}ms, duration=${playerDurationMs}ms, " +
                                        "category=${action.category}, state=${exoPlayer?.playbackState}, " +
                                        "playWhenReady=${exoPlayer?.playWhenReady}"
                                )
                            }
                            is SkipAction.ShowButton -> {
                                val nextUiState = reduceSponsorSkipUiState(
                                    previous = _sponsorSkipUiState.value,
                                    action = action
                                )
                                _sponsorSkipUiState.value = nextUiState
                                _showSkipButton.value = nextUiState.visible
                                _currentSkipReason.value = action.label
                                if (plugin is SponsorBlockSessionApi) {
                                    _currentSponsorSegment.value = plugin.getActiveSegment()
                                }
                            }
                            is SkipAction.Mute -> {
                                if (sponsorMutedOriginalVolume == null) {
                                    sponsorMutedOriginalVolume = exoPlayer?.volume
                                    exoPlayer?.volume = 0f
                                }
                                sponsorMuteRestoreAtMs = action.untilMs
                                val mutedSegment = (plugin as? SponsorBlockSessionApi)?.getSegments()
                                    ?.firstOrNull { it.UUID == action.segmentId }
                                val label = mutedSegment?.categoryName
                                    ?: action.reason.substringAfter(":", action.reason).trim().ifBlank { "广告/恰饭" }
                                _sponsorMuteBannerUiState.value = SponsorMuteBannerUiState(
                                    segmentId = action.segmentId.orEmpty(),
                                    categoryName = label,
                                    untilMs = action.untilMs,
                                )
                            }
                            SkipAction.None -> {
                                clearSponsorSkipUi()
                            }
                            else -> {}
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Logger.e("PlayerVM", "Plugin ${entry.definition.name} onPositionUpdate failed", e)
                    }
                }
            }
        }
    }
    
    fun dismissSponsorSkipButton() {
        val segmentId = _sponsorSkipUiState.value.segmentId
        if (segmentId != null) {
            (currentSponsorSessionEntry()?.session as? SponsorBlockSessionApi)?.markAsSkipped(segmentId)
        }
        clearSponsorSkipUi()
    }

    fun undoLastSponsorSkip() {
        val undoState = _sponsorUndoSkipUiState.value ?: return
        clearSponsorUndoSkipUi()
        val plugin = currentSponsorSessionEntry()?.session as? SponsorBlockSessionApi
        plugin?.suppressAutoSkipForSession(undoState.segmentId)
        playbackUseCase.seekTo(
            position = undoState.startMs,
            resumePlayback = shouldResumePlaybackAfterSponsorBlockSkip(
                playWhenReadyBeforeSkip = exoPlayer?.playWhenReady == true
            ),
        )
        notifyPluginsOfExplicitSeek(undoState.startMs)
        toast(w10bStr(R.string.w9v_sponsor_undo_done, "已撤销跳过，回到片段起点"))
    }

    fun dismissSponsorUndoSkip() {
        clearSponsorUndoSkipUi()
    }

    fun voteSponsorUndoSkip(voteType: Int) {
        val segmentId = _sponsorUndoSkipUiState.value?.segmentId ?: return
        clearSponsorUndoSkipUi()
        voteSponsorSegmentById(segmentId, voteType)
    }

    fun unmuteSponsorSegmentNow() {
        val muteState = _sponsorMuteBannerUiState.value
        restoreSponsorMutedVolume()
        if (muteState != null && muteState.segmentId.isNotBlank()) {
            (currentSponsorSessionEntry()?.session as? SponsorBlockSessionApi)
                ?.suppressAutoSkipForSession(muteState.segmentId)
        }
        toast(w10bStr(R.string.w9v_sponsor_unmuted_done, "已恢复本段声音"))
    }

    /** Explicit voting is only available for the segment the user is currently reviewing. */
    fun voteCurrentSponsorSegment(voteType: Int) {
        val segmentId = _sponsorSkipUiState.value.segmentId ?: return
        voteSponsorSegmentById(segmentId, voteType)
    }

    private fun voteSponsorSegmentById(segmentId: String, voteType: Int) {
        val entry = currentSponsorSessionEntry() ?: return
        val plugin = entry.session as SponsorBlockSessionApi
        val isLocalSegment = plugin.isLocalModeOnly() ||
            plugin.getSegments().firstOrNull { it.UUID == segmentId }?.isLocal == true
        viewModelScope.launch {
            if (!isActivePlayerPluginSession(entry)) return@launch
            val result = try {
                plugin.voteOnCommunitySegment(segmentId, voteType)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
            if (!isActivePlayerPluginSession(entry)) return@launch
            result.onSuccess {
                publishSponsorSegments(plugin)
                updateSponsorVideoLabel(
                    entry.videoKey.bvid,
                    entry.videoKey.cid,
                    plugin.getSegments(),
                    allowClear = true,
                )
                if (voteType == 0 && _sponsorSkipUiState.value.segmentId == segmentId) {
                    clearSponsorSkipUi()
                }
                toast(
                    when {
                        isLocalSegment && voteType == 1 -> w10bStr(R.string.w10b_sponsor_confirmed_local, "已确认此本地空降片段")
                        isLocalSegment && voteType == 0 -> w10bStr(R.string.w10b_sponsor_blocked_segment, "已屏蔽此片段")
                        else -> w10bStr(R.string.w10b_sponsor_voted_community, "已提交社区投票")
                    }
                )
            }.onFailure { error ->
                toast(error.message ?: w10bStr(R.string.w10b_feedback_submit_failed, "反馈提交失败"))
            }
        }
    }

    private fun publishLocalSponsorVideoContext(
        info: ViewInfo,
        viewPoints: List<ViewPoint>? = null,
        aiSummary: AiSummaryData? = null,
        account: AccountSessionIdentity = TokenManager.accountIdentity.value,
    ) {
        if (info.bvid.isBlank() || info.cid <= 0L) return
        val pageDurationSec = resolveVideoLoadDurationMs(playUrlDurationMs = 0L, info = info) / 1000f
        com.android.purebilibili.feature.plugin.LocalSponsorVideoContextCache.publish(
            com.android.purebilibili.feature.plugin.LocalSponsorVideoContext(
                bvid = info.bvid,
                cid = info.cid,
                aid = info.aid,
                title = info.title,
                upMid = info.owner.mid,
                upName = info.owner.name,
                durationSeconds = pageDurationSec,
                isFirstPart = info.pages.firstOrNull()?.let { it.cid == info.cid },
                viewPoints = viewPoints,
                aiSummary = aiSummary,
            ),
            account = account,
        )
    }

    private fun refreshActiveLocalSponsorSession(forceRemote: Boolean = false) {
        if (!forceRemote && sponsorRefreshForcesRemote && localSponsorRefreshJob?.isActive == true) return
        localSponsorRefreshJob?.cancel()
        val entry = currentSponsorSessionEntry() ?: return
        val plugin = entry.session as? SponsorBlockSessionApi ?: return
        sponsorRefreshForcesRemote = forceRemote
        localSponsorRefreshJob = viewModelScope.launch {
            if (!isActivePlayerPluginSession(entry)) return@launch
            try {
                if (forceRemote) plugin.refreshRemoteSegments() else plugin.refreshLocalSegments()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("PlayerVM", "Failed to refresh local SponsorBlock segments", error)
                return@launch
            }
            if (isActivePlayerPluginSession(entry)) publishRefreshedSponsorSegments(entry, plugin)
        }
    }

    private fun publishRefreshedSponsorSegments(entry: PlayerPluginSessionEntry, plugin: SponsorBlockSessionApi) {
        publishSponsorSegments(plugin)
        val segments = plugin.getSegments()
        val skipId = _sponsorSkipUiState.value.segmentId
        if (skipId != null && segments.none { it.UUID == skipId }) clearSponsorSkipUi()
        lastPluginDispatchPositionMs = null
        updateSponsorVideoLabel(entry.videoKey.bvid, entry.videoKey.cid, segments, allowClear = true)
        signalPlaybackTaskChanges()
    }

    fun skipCurrentSponsorSegment() {
        _sponsorSkipUiState.value.segmentId?.let(::skipSponsorSegment)
    }

    fun skipSponsorSegment(segmentId: String) {
        val snapshot = buildSponsorBlockVideoSnapshot(_uiState.value)
        val entry = currentSponsorSessionEntry() ?: return
        val plugin = entry.session as SponsorBlockSessionApi
        val segment = plugin.markAsSkipped(segmentId) ?: return
        val targetPosition = segment.endTimeMs
        restoreSponsorMutedVolume()
        recordSponsorBlockSkip(
            snapshot = snapshot,
            segmentId = segment.UUID,
            segmentCategoryName = segment.categoryName,
            startMs = segment.startTimeMs,
            endMs = targetPosition,
            trigger = SponsorBlockSkipTrigger.MANUAL
        )
        val resolvedTargetPosition = resolveSponsorBlockSkipTargetPositionMs(
            requestedPositionMs = targetPosition,
            durationMs = playbackUseCase.getDuration(),
        )
        if (resolvedTargetPosition < playbackUseCase.getCurrentPosition()) {
            plugin.onUserSeek(resolvedTargetPosition)
            plugin.markAsSkipped(segmentId)
        }
        playbackUseCase.seekTo(
            position = resolvedTargetPosition,
            resumePlayback = shouldResumePlaybackAfterSponsorBlockSkip(
                playWhenReadyBeforeSkip = exoPlayer?.playWhenReady == true
            )
        )
        clearSponsorSkipUi()
    }

    private fun recordSponsorBlockSkip(
        snapshot: SponsorBlockVideoSnapshot?,
        segmentId: String?,
        segmentCategoryName: String?,
        startMs: Long?,
        endMs: Long,
        trigger: SponsorBlockSkipTrigger
    ) {
        val context = appContext ?: return
        val capturedSnapshot = snapshot ?: return
        val capturedSegmentId = segmentId ?: return
        val record = buildSponsorBlockSkipRecord(
            snapshot = capturedSnapshot,
            segmentId = capturedSegmentId,
            segmentCategoryName = segmentCategoryName.orEmpty().ifBlank { w10bStr(R.string.w10b_sponsor_skippable_segment, "可跳过片段") },
            startMs = startMs ?: 0L,
            endMs = endMs,
            trigger = trigger,
            timestampMs = System.currentTimeMillis()
        )
        val entry = currentSponsorSessionEntry()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    SponsorBlockInsightStore.appendRecord(context, record)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Logger.w("PlayerVM", "记录空降助手跳过历史失败: ${error.message}")
                }
            }
            if (entry != null && isActivePlayerPluginSession(entry)) {
                withContext(Dispatchers.IO) {
                    (entry.session as SponsorBlockSessionApi).uploadViewedSegmentIfEnabled(capturedSegmentId)
                }
            }
        }
    }

    fun notifyPluginsOfExplicitSeek(positionMs: Long) {
        restoreSponsorMutedVolume()
        lastPluginDispatchPositionMs = null
        currentReadyPlayerSessions().forEach { entry ->
            if (!isActivePlayerPluginSession(entry)) return@forEach
            val plugin = entry.session
            try {
                plugin.onUserSeek(positionMs)
            } catch (error: Exception) {
                Logger.e("PlayerVM", "${entry.definition.name} onUserSeek failed", error)
            }
            if (plugin is SponsorBlockSessionApi) {
                _currentSponsorSegment.value = plugin.getActiveSegment()
            }
        }
        val currentSegment = _currentSponsorSegment.value
        if (currentSegment != null) {
            val action = SkipAction.ShowButton(
                skipToMs = currentSegment.endTimeMs,
                label = w10bStr(R.string.w10b_skip_segment_fmt, "跳过${currentSegment.categoryName}", currentSegment.categoryName),
                segmentId = currentSegment.UUID
            )
            _sponsorSkipUiState.update { reduceSponsorSkipUiState(it, action) }
            _showSkipButton.value = _sponsorSkipUiState.value.visible
            _currentSkipReason.value = action.label
        } else {
            clearSponsorSkipUi()
        }
        signalPlaybackTaskChanges()
    }

    private fun clearSponsorSkipUi() {
        _sponsorSkipUiState.update { reduceSponsorSkipUiState(it, SkipAction.None) }
        _showSkipButton.value = false
        _currentSkipReason.value = null
        _currentSponsorSegment.value = null
    }

    fun openSponsorContributionEditor() = openSponsorContributionEditor(wholeVideo = false)

    fun markWholeVideoAsSponsor() = openSponsorContributionEditor(wholeVideo = true)

    private fun syncSponsorContributionAccount() {
        if (!sponsorContributionDraftMemory.bindAccount(TokenManager.accountIdentity.value)) return
        sponsorContributionExplicitStarts.clear()
        sponsorContributionExplicitEnds.clear()
        if (sponsorContributionRequest == null) return
        sponsorPreviewJob?.cancel()
        sponsorContributionRequest = null
        _sponsorContributionUiState.value = SponsorContributionUiState()
        refreshSponsorContributionAvailability()
    }

    private fun openSponsorContributionEditor(wholeVideo: Boolean) {
        syncSponsorContributionAccount()
        val request = resolveSponsorContributionContext() ?: return
        if (_sponsorContributionUiState.value.phase != SponsorContributionPhase.READY) return
        sponsorContributionRequest = request
        val position = playbackUseCase.getCurrentPosition().coerceIn(0L, request.durationMs)
        val defaultStart = formatSponsorContributionTime(0L)
        val defaultEnd = if (position > 0L) formatSponsorContributionTime(position) else ""
        val remembered = if (wholeVideo) null
        else sponsorContributionDraftMemory.restore(request.bvid, request.cid)
        sponsorContributionExplicitStarts.clear()
        sponsorContributionExplicitEnds.clear()
        remembered?.forEach { entry ->
            entry.start?.let { sponsorContributionExplicitStarts += entry.id }
            entry.end?.let { sponsorContributionExplicitEnds += entry.id }
        }
        _sponsorContributionUiState.value = SponsorContributionUiState(
            phase = SponsorContributionPhase.REVIEW,
            drafts = remembered?.let { resolveRestoredSponsorContributionDrafts(it, defaultStart, defaultEnd) }
                ?: listOf(
                    SponsorContributionDraftFields(
                        id = 0,
                        start = defaultStart,
                        end = defaultEnd,
                        actionType = if (wholeVideo) SponsorActionType.FULL else SponsorActionType.SKIP,
                    )
                ),
            durationMs = request.durationMs,
            serverBaseUrl = request.plugin.getCommunityServerBaseUrl(),
            savesLocally = request.plugin.savesCommunitySubmissionsLocally(),
            sendsRemotely = request.plugin.sendsCommunitySubmissions(),
        )
    }

    fun editSponsorContribution(action: SponsorContributionEditorAction) {
        syncSponsorContributionAccount()
        val request = sponsorContributionRequest ?: return
        if (!isActivePlayerPluginSession(request.entry)) return
        if (action is SponsorContributionEditorAction.Preview) {
            previewSponsorContribution(request, action.id)
            return
        }
        val currentPosition = when (action) {
            SponsorContributionEditorAction.Add -> playbackUseCase.getCurrentPosition()
            is SponsorContributionEditorAction.SetBoundary -> if (action.useCurrentPosition) {
                playbackUseCase.getCurrentPosition()
            } else if (action.start) 0L else request.durationMs
            else -> null
        }?.coerceIn(0L, request.durationMs)
        val time = currentPosition?.let(::formatSponsorContributionTime)
        if (_sponsorContributionUiState.value.phase != SponsorContributionPhase.REVIEW) return
        _sponsorContributionUiState.update { state ->
            if (state.phase != SponsorContributionPhase.REVIEW) return@update state
            val drafts = when (action) {
                SponsorContributionEditorAction.Add -> state.drafts + SponsorContributionDraftFields(
                    id = (state.drafts.maxOfOrNull { it.id } ?: -1) + 1,
                    start = formatSponsorContributionTime(0L),
                    end = time.orEmpty(),
                )
                is SponsorContributionEditorAction.Remove -> state.drafts.filterNot { it.id == action.id }
                is SponsorContributionEditorAction.SetTime -> state.drafts.map { draft ->
                    if (draft.id != action.id) draft
                    else if (action.start) draft.copy(start = action.value) else draft.copy(end = action.value)
                }
                is SponsorContributionEditorAction.SetBoundary -> state.drafts.map { draft ->
                    if (draft.id != action.id) draft
                    else if (action.start) draft.copy(start = time.orEmpty()) else draft.copy(end = time.orEmpty())
                }
                is SponsorContributionEditorAction.SetCategory -> state.drafts.map { draft ->
                    if (draft.id != action.id) draft else {
                        val allowed = sponsorBlockAllowedActionTypes(action.value)
                        draft.copy(category = action.value, actionType = draft.actionType.takeIf { it in allowed } ?: allowed.first())
                    }
                }
                is SponsorContributionEditorAction.SetActionType -> state.drafts.map { draft ->
                    if (draft.id == action.id && action.value in sponsorBlockAllowedActionTypes(draft.category)) {
                        draft.copy(actionType = action.value)
                    } else draft
                }
                is SponsorContributionEditorAction.Preview -> state.drafts
            }
            state.copy(drafts = drafts, message = null)
        }
        when (action) {
            is SponsorContributionEditorAction.SetTime -> markSponsorContributionBoundaryExplicit(action.id, action.start)
            is SponsorContributionEditorAction.SetBoundary -> markSponsorContributionBoundaryExplicit(action.id, action.start)
            is SponsorContributionEditorAction.Remove -> {
                sponsorContributionExplicitStarts -= action.id
                sponsorContributionExplicitEnds -= action.id
            }
            else -> Unit
        }
        sponsorContributionDraftMemory.remember(
            bvid = request.bvid,
            cid = request.cid,
            // 整段标记不是时间草稿，不进记忆。
            entries = buildSponsorContributionMemoryEntries(
                drafts = _sponsorContributionUiState.value.drafts
                    .filterNot { it.actionType == SponsorActionType.FULL },
                explicit = SponsorContributionExplicitBoundaries(
                    starts = sponsorContributionExplicitStarts.toSet(),
                    ends = sponsorContributionExplicitEnds.toSet(),
                ),
            ),
        )
    }

    private fun markSponsorContributionBoundaryExplicit(id: Int, start: Boolean) {
        if (start) sponsorContributionExplicitStarts += id else sponsorContributionExplicitEnds += id
    }

    private fun previewSponsorContribution(request: SponsorContributionRequest, id: Int) {
        val state = _sponsorContributionUiState.value
        if (state.phase != SponsorContributionPhase.REVIEW) return
        val draft = state.drafts.firstOrNull { it.id == id }?.validatedDraft(request.durationMs) ?: return
        if (draft.actionType != SponsorActionType.SKIP) return
        val player = exoPlayer ?: return
        val wasPlaying = player.playWhenReady
        clearSponsorSkipUi()
        restoreSponsorMutedVolume()
        _sponsorContributionUiState.update { it.copy(phase = SponsorContributionPhase.PREVIEWING) }
        sponsorPreviewJob = viewModelScope.launch {
            try {
                val leadIn = (draft.startMs - 2_000L).coerceAtLeast(0L)
                if (leadIn < draft.startMs) {
                    playbackUseCase.seekTo(leadIn, resumePlayback = true)
                    val reachedStart = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                        while (isActivePlayerPluginSession(request.entry) && player.currentPosition < draft.startMs) {
                            delay(80L)
                        }
                        isActivePlayerPluginSession(request.entry)
                    }
                    if (reachedStart != true) {
                        if (isActivePlayerPluginSession(request.entry)) {
                            _sponsorContributionUiState.update { it.copy(message = w10bStr(R.string.w10b_sponsor_preview_timeout, "预览等待视频加载超时")) }
                        }
                        return@launch
                    }
                }
                if (!isActivePlayerPluginSession(request.entry)) return@launch
                val target = resolveSponsorBlockSkipTargetPositionMs(draft.endMs, request.durationMs)
                playbackUseCase.seekTo(target, resumePlayback = true)
                delay(1_250L)
            } finally {
                if (sponsorContributionRequest === request && isActivePlayerPluginSession(request.entry)) {
                    if (!wasPlaying) player.pause()
                    notifyPluginsOfExplicitSeek(player.currentPosition)
                    _sponsorContributionUiState.update { it.copy(phase = SponsorContributionPhase.REVIEW) }
                }
            }
        }
    }

    fun submitSponsorContribution() {
        syncSponsorContributionAccount()
        val request = sponsorContributionRequest ?: return
        if (!isActivePlayerPluginSession(request.entry)) return
        val current = _sponsorContributionUiState.value
        if (current.phase != SponsorContributionPhase.REVIEW &&
            !(current.phase == SponsorContributionPhase.SUCCESS && current.remoteSyncFailed)
        ) return
        val drafts = current.drafts.mapNotNull { it.validatedDraft(request.durationMs) }
        if (drafts.isEmpty() || drafts.size != current.drafts.size) {
            _sponsorContributionUiState.update { it.copy(message = w10bStr(R.string.w10b_sponsor_fix_invalid_times, "请修正无效的片段时间")) }
            return
        }
        _sponsorContributionUiState.update {
            it.copy(phase = SponsorContributionPhase.SUBMITTING, message = null, remoteSyncFailed = false)
        }
        viewModelScope.launch {
            if (!sponsorContributionDraftMemory.belongsTo(TokenManager.accountIdentity.value) ||
                sponsorContributionRequest !== request || !isActivePlayerPluginSession(request.entry)
            ) return@launch
            val result = try {
                request.plugin.submitCommunitySegments(
                    bvid = request.bvid,
                    cid = request.cid,
                    videoDurationSeconds = request.durationMs / 1_000f,
                    drafts = drafts,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
            if (!sponsorContributionDraftMemory.belongsTo(TokenManager.accountIdentity.value) ||
                sponsorContributionRequest !== request || !isActivePlayerPluginSession(request.entry)
            ) return@launch
            result.onSuccess { outcome ->
                publishSponsorSegments(request.plugin)
                updateSponsorVideoLabel(request.bvid, request.cid, request.plugin.getSegments(), allowClear = true)
                signalPlaybackTaskChanges()
                // 提交成功后草稿作废，下次标记从当前播放位置重新开始。
                sponsorContributionDraftMemory.clear()
                val detail = outcome.remoteError
                _sponsorContributionUiState.update {
                    it.copy(
                        phase = SponsorContributionPhase.SUCCESS,
                        message = when {
                            detail != null -> w10bStr(R.string.w10b_sponsor_saved_local_remote_fail_fmt, "已保存到本地，社区提交失败：$detail", detail)
                            outcome.submittedRemotely && outcome.savedLocally -> w10bStr(R.string.w10b_sponsor_submitted_and_saved_local, "已提交到社区并保存本地副本")
                            outcome.submittedRemotely -> w10bStr(R.string.w10b_sponsor_submitted_community, "已提交到社区")
                            else -> w10bStr(R.string.w10b_sponsor_saved_local, "已保存到本地空降库")
                        },
                        remoteSyncFailed = detail != null,
                    )
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _sponsorContributionUiState.update {
                    it.copy(
                        phase = SponsorContributionPhase.REVIEW,
                        message = if (!current.sendsRemotely) {
                            w10bStr(R.string.w10b_sponsor_save_local_failed_fmt, "保存本地片段失败：${error.message.orEmpty()}", error.message.orEmpty())
                        } else error.message ?: w10bStr(R.string.w10b_submit_failed_retry, "提交失败，请重试"),
                    )
                }
            }
        }
    }

    fun cancelSponsorContribution() {
        if (_sponsorContributionUiState.value.phase == SponsorContributionPhase.PREVIEWING) {
            sponsorPreviewJob?.cancel()
            return
        }
        // 关面板只延长有效期，计时从关闭算起。
        val state = _sponsorContributionUiState.value
        if (state.phase == SponsorContributionPhase.REVIEW && state.drafts.any { it.actionType != SponsorActionType.FULL }) {
            sponsorContributionRequest?.let { request ->
                sponsorContributionDraftMemory.touch(request.bvid, request.cid)
            }
        }
        sponsorContributionRequest = null
        _sponsorContributionUiState.value = SponsorContributionUiState()
        refreshSponsorContributionAvailability()
    }

    private fun refreshSponsorContributionAvailability() {
        val current = _sponsorContributionUiState.value
        if (current.phase != SponsorContributionPhase.HIDDEN && current.phase != SponsorContributionPhase.READY) return
        val phase = if (resolveSponsorContributionContext() == null) SponsorContributionPhase.HIDDEN
        else SponsorContributionPhase.READY
        _sponsorContributionUiState.update { it.copy(phase = phase) }
    }

    private fun resolveSponsorContributionContext(): SponsorContributionRequest? {
        val entry = currentSponsorSessionEntry() ?: return null
        val plugin = entry.session as SponsorBlockSessionApi
        if (!plugin.isCommunityContributionEnabled()) return null
        val snapshot = buildSponsorBlockVideoSnapshot(_uiState.value) ?: return null
        val durationMs = playbackUseCase.getDuration()
        if (snapshot.bvid.isBlank() || snapshot.cid <= 0L || durationMs <= 0L) return null
        return SponsorContributionRequest(
            plugin = plugin,
            entry = entry,
            bvid = snapshot.bvid,
            cid = snapshot.cid,
            durationMs = durationMs,
        )
    }
    
    // ========== Playback Control ==========
    
    fun seekTo(pos: Long) { playbackUseCase.seekTo(pos) }
    fun getPlayerCurrentPosition() = playbackUseCase.getCurrentPosition()
    fun getPlayerDuration() = playbackUseCase.getDuration()
    private fun hasPlaybackHistoryStarted(): Boolean = exoPlayer?.let { player ->
        PlayerHistorySessions.forPlayer(player).canWriteHistory(currentBvid, currentCid)
    } == true

    fun saveCurrentPosition() {
        if (!hasPlaybackHistoryStarted()) return
        playbackUseCase.savePosition(currentBvid, currentCid)
        // 普通视频的离场保存也更新共享断点，避免再次听视频时恢复更早的音频记录。
        val context = appContext ?: return
        val player = exoPlayer ?: return
        val info = (_uiState.value as? VideoPlaybackUiState.Success)?.info ?: return
        if (info.bvid != currentBvid || info.cid != currentCid ||
            relatedPlaybackPreparedToken != currentLoadRequestToken || pendingPageSwitchCid != null ||
            player.playbackState == Player.STATE_IDLE
        ) return
        // 在挂起前采样身份和位置，切歌后不再读取新播放器状态写回旧内容。
        val checkpoint = com.android.purebilibili.core.store.AudioPlaybackCheckpoint(
            accountMid = com.android.purebilibili.core.store.TokenManager.midCache ?: 0L,
            bvid = info.bvid, cid = info.cid,
            positionMs = if (player.playbackState == Player.STATE_ENDED) 0L else player.currentPosition.coerceAtLeast(0L),
        )
        com.android.purebilibili.core.store.AudioPlaybackProgressStore.capture(checkpoint)
        viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            try {
                // 有界的本地写入在页面销毁后也完成；不在此执行网络操作。
                withContext(kotlinx.coroutines.NonCancellable) {
                    com.android.purebilibili.core.store.AudioPlaybackProgressStore.save(context, checkpoint)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("PlayerVM", "Audio checkpoint save failed", error)
            }
        }
    }
    fun flushPlaybackHeartbeatSnapshot(reason: String = "manual") {
        if (com.android.purebilibili.core.store.isLocalAudioId(currentBvid)) return
        if (!hasPlaybackHistoryStarted()) return
        val player = exoPlayer ?: return
        val info = (_uiState.value as? VideoPlaybackUiState.Success)?.info ?: return
        if (info.bvid != currentBvid || info.cid != currentCid) return
        // Capture both identity and progress before either network call can suspend and a
        // video/part switch can commit. The old part must never report the new part's seek.
        val progress = PlayerHistorySessions.forPlayer(player).captureProgress(
            currentBvid, currentCid, player.currentPosition, player.duration,
            playbackEnded = player.playbackState == Player.STATE_ENDED
        )
        val startTsSec = heartbeatSessionStartTsSec
        val requestToken = currentLoadRequestToken
        val partGeneration = pageSwitchGeneration
        viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            reportPlaybackHeartbeatSnapshot(forceFlush = true, reason = reason)
        }
        if (progress != null && info.aid > 0L) {
            viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                reportVideoWatchProgress(
                    scene = if (reason == "background") "background" else "front",
                    aid = info.aid,
                    progress = progress,
                    startTsSec = startTsSec,
                    requestToken = requestToken,
                    partGeneration = partGeneration
                )
            }
        }
    }

    /** A flush remains authorized after pausing, but only for the media actually watched. */
    private suspend fun reportVideoWatchProgress(
        scene: String,
        aid: Long,
        progress: PlaybackHistoryProgress,
        startTsSec: Long,
        requestToken: Long,
        partGeneration: Long
    ) {
        val positionMs = progress.positionMs
        val durationMs = progress.durationMs
        val previous = lastReportedHistoryProgressMs
        if (previous == HISTORY_PROGRESS_FINISHED) return
        val finished = positionMs + HISTORY_FINISH_THRESHOLD_MS >= durationMs
        if (!finished && previous >= 0L && kotlin.math.abs(positionMs - previous) <= 1000L) return
        val result = com.android.purebilibili.data.repository.HistoryRepository.reportVideoProgress(
            aid = aid,
            cid = progress.cid,
            progressMs = positionMs,
            durationMs = durationMs,
            startTsSec = startTsSec,
            scene = scene,
        )
        if (result.isSuccess) {
            if (currentBvid == progress.bvid && currentCid == progress.cid &&
                currentLoadRequestToken == requestToken && pageSwitchGeneration == partGeneration
            ) {
                lastReportedHistoryProgressMs = if (finished) HISTORY_PROGRESS_FINISHED else positionMs
            }
        } else {
            Logger.d(
                "HistoryReport",
                "failed aid=$aid error=${result.exceptionOrNull()?.message}",
            )
        }
    }

    private fun beginHeartbeatSession(nowEpochSec: Long = System.currentTimeMillis() / 1000L) {
        heartbeatSessionStartTsSec = resolvePlaybackHeartbeatSessionStartTsSec(
            existingStartTsSec = 0L,
            nowEpochSec = nowEpochSec
        )
        heartbeatAccumulatedPlayMs = 0L
        heartbeatActivePlayStartElapsedMs = null
        lastReportedHeartbeatSnapshot = null
        // 换视频/换分P 后重新开始记录观看进度上报。
        lastReportedHistoryProgressMs = -1L
        heartbeatMaxProgressMs = 0L
    }

    private fun clearHeartbeatSession() {
        heartbeatSessionStartTsSec = 0L
        heartbeatAccumulatedPlayMs = 0L
        heartbeatActivePlayStartElapsedMs = null
        lastReportedHeartbeatSnapshot = null
    }

    private fun syncHeartbeatPlaybackTracking(
        isActivelyPlaying: Boolean,
        nowElapsedMs: Long = android.os.SystemClock.elapsedRealtime()
    ) {
        if (isActivelyPlaying) {
            if (heartbeatActivePlayStartElapsedMs == null) {
                heartbeatActivePlayStartElapsedMs = nowElapsedMs
            }
            return
        }

        val activePlayStartElapsedMs = heartbeatActivePlayStartElapsedMs ?: return
        heartbeatAccumulatedPlayMs += (nowElapsedMs - activePlayStartElapsedMs).coerceAtLeast(0L)
        heartbeatActivePlayStartElapsedMs = null
    }

    private suspend fun reportPlaybackHeartbeatSnapshot(
        forceFlush: Boolean,
        reason: String
    ): Boolean {
        if (!hasPlaybackHistoryStarted()) return false
        if (currentBvid.isBlank() || currentCid <= 0L) return false

        val nowEpochSec = System.currentTimeMillis() / 1000L
        val nowElapsedMs = android.os.SystemClock.elapsedRealtime()
        val isActivelyPlaying = exoPlayer?.isPlaying == true && !BackgroundManager.isInBackground
        syncHeartbeatPlaybackTracking(
            isActivelyPlaying = isActivelyPlaying,
            nowElapsedMs = nowElapsedMs
        )

        if (heartbeatSessionStartTsSec <= 0L) {
            heartbeatSessionStartTsSec = resolvePlaybackHeartbeatSessionStartTsSec(
                existingStartTsSec = heartbeatSessionStartTsSec,
                nowEpochSec = nowEpochSec
            )
        }

        val snapshot = resolvePlaybackHeartbeatSnapshot(
            currentPositionMs = playbackUseCase.getCurrentPosition(),
            accumulatedPlayMs = heartbeatAccumulatedPlayMs,
            activePlayStartElapsedMs = heartbeatActivePlayStartElapsedMs,
            nowElapsedMs = nowElapsedMs
        )

        val shouldSend = if (forceFlush) {
            shouldFlushPlaybackHeartbeatSnapshot(
                hasStartedPlayback = hasPlaybackHistoryStarted(),
                currentBvid = currentBvid,
                currentCid = currentCid,
                snapshot = snapshot,
                lastReportedSnapshot = lastReportedHeartbeatSnapshot
            )
        } else {
            shouldSendPlaybackHeartbeat(
                isPlaying = exoPlayer?.isPlaying == true,
                isInBackground = BackgroundManager.isInBackground,
                currentBvid = currentBvid,
                currentCid = currentCid
            )
        }
        if (!shouldSend) return false
        val reportedBvid = currentBvid
        val reportedCid = currentCid
        val reportedRequestToken = currentLoadRequestToken
        val reportedPartGeneration = pageSwitchGeneration
        val reportedSessionStartTsSec = heartbeatSessionStartTsSec

        try {
            // 补上官方心跳里的进度/时长字段，缺了服务端只能算 VV。
            val heartbeatPlayer = exoPlayer
            val heartbeatDurationMs = heartbeatPlayer?.duration
                ?.takeIf { it != androidx.media3.common.C.TIME_UNSET && it > 0L } ?: 0L
            val heartbeatPositionMs = heartbeatPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
            if (heartbeatPositionMs > heartbeatMaxProgressMs) heartbeatMaxProgressMs = heartbeatPositionMs
            Logger.d(
                "Heartbeat",
                "request bvid=$currentBvid cid=$currentCid " +
                    "played=${snapshot.playedTimeSec}s real=${snapshot.realPlayedTimeSec}s " +
                    "duration=${heartbeatDurationMs / 1000}s " +
                    "last=${heartbeatPositionMs / 1000}s " +
                    "max=${heartbeatMaxProgressMs / 1000}s " +
                    "session=$heartbeatSessionStartTsSec reason=$reason",
            )
            val reported = VideoRepository.reportPlayHeartbeat(
                bvid = currentBvid,
                cid = currentCid,
                aid = (_uiState.value as? VideoPlaybackUiState.Success)?.info?.aid ?: 0L,
                playedTime = snapshot.playedTimeSec,
                realPlayedTime = snapshot.realPlayedTimeSec,
                startTsSec = heartbeatSessionStartTsSec,
                videoDurationSec = heartbeatDurationMs / 1000L,
                lastProgressSec = heartbeatPositionMs / 1000L,
                maxProgressSec = heartbeatMaxProgressMs / 1000L,
                session = heartbeatSessionStartTsSec.toString(),
            )
            if (reported) {
                if (currentBvid == reportedBvid && currentCid == reportedCid &&
                    currentLoadRequestToken == reportedRequestToken &&
                    pageSwitchGeneration == reportedPartGeneration &&
                    heartbeatSessionStartTsSec == reportedSessionStartTsSec
                ) lastReportedHeartbeatSnapshot = snapshot
                Logger.d(
                    "PlayerVM",
                        "🔴 Heartbeat snapshot sent: reason=$reason, bvid=$currentBvid, cid=$currentCid, " +
                            "played=${snapshot.playedTimeSec}, real=${snapshot.realPlayedTimeSec}, startTs=$heartbeatSessionStartTsSec"
                )
            }
            return reported
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Logger.d("PlayerVM", " Heartbeat snapshot failed($reason): ${e.message}")
            return false
        }
    }

    private data class PlaybackCdnCandidateSelection(
        val playUrl: String,
        val audioUrl: String?,
        val adaptiveDashSource: AdaptiveDashPlaybackSource?,
        val allVideoUrls: List<String>,
        val allAudioUrls: List<String>,
        val cdnCacheKeysByUrl: Map<String, String>,
        val candidateSources: List<com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource>,
        val regionLabel: String?,
        val lineDiagnostics: List<CdnLineDiagnostic>,
        val fallbackState: PlaybackCdnFallbackState
    )

    /**
     * Payload for [applyQualityChangeResult] — the minimal set of fields needed to
     * apply a quality change (manual switch or auto-upgrade) to the player and UI state.
     */
    private data class QualityChangePayload(
        val playUrl: String,
        val audioUrl: String?,
        val actualQuality: Int,
        val adaptiveDashSource: AdaptiveDashPlaybackSource?,
        val cachedDashVideos: List<DashVideo>,
        val cachedDashAudios: List<DashAudio>,
        val cachedDash: Dash? = null,
        val requestedAudioQuality: Int = -1,
        val selectedAudioQuality: Int = -1,
        val availableAudioQualities: List<AudioQualityOption> = emptyList(),
        val audioFallbackReason: AudioFallbackReason? = null,
        val qualityIds: List<Int>,
        val qualityLabels: List<String>,
        val vipQualityIds: Set<Int>,
        val switchableQualityIds: List<Int>,
        val wasFallback: Boolean = false,
        val currentPos: Long,
        val playWhenReady: Boolean,
        val playbackQualityMode: PlaybackQualityMode
    )

    private fun resolvePlaybackCdnCandidateSelection(
        videoUrl: String,
        audioUrl: String?,
        quality: Int,
        cachedDashVideos: List<DashVideo>,
        cachedDashAudios: List<DashAudio>,
        adaptiveDashSource: AdaptiveDashPlaybackSource?
    ): PlaybackCdnCandidateSelection {
        val rawVideoUrls = buildPlaybackVideoUrlCandidates(
            videoUrl = videoUrl,
            quality = quality,
            cachedDashVideos = cachedDashVideos
        )

        val rawAudioUrls = buildPlaybackAudioUrlCandidates(
            audioUrl = audioUrl,
            cachedDashAudios = cachedDashAudios
        )
        val originalCandidates = com.android.purebilibili.feature.plugin.buildPlaybackCdnCandidates(
            videoUrls = rawVideoUrls,
            audioUrls = rawAudioUrls
        )

        val cdnPlugin = PluginManager
            .getEnabledPlugins(PlaybackCdnPlugin::class)
            .firstOrNull()
        val cdnRewrite = cdnPlugin?.rewritePlaybackCandidates(rawVideoUrls, rawAudioUrls)
        val preference = playbackCdnPreference.value

        val preferredCandidates = excludeMissingMediaFileCandidates(applyPlaybackCdnPreference(
            candidates = cdnRewrite?.candidates ?: originalCandidates,
            preference = preference,
            pluginApplied = cdnRewrite != null,
            measuredPreference = if (cdnRewrite == null && preference == PlaybackCdnPreference.AUTO) {
                com.android.purebilibili.feature.plugin.CdnSpeedTest.recommendedPreference()
            } else null,
        ), missingMediaFiles)
        val allVideoUrls = preferredCandidates.map { it.videoUrl }
        val allAudioUrls = preferredCandidates.map { it.audioUrl.orEmpty() }
        val selectedVideoUrl = allVideoUrls.firstOrNull() ?: videoUrl
        val selectedAudioUrl = allAudioUrls.firstOrNull()?.takeIf { it.isNotBlank() } ?: audioUrl
        val selectedAdaptiveDashSource = rebindAdaptiveDashSourceForCdnSelection(
            source = adaptiveDashSource,
            originalVideoUrl = videoUrl,
            originalAudioUrl = audioUrl,
            selectedVideoUrl = selectedVideoUrl,
            selectedAudioUrl = selectedAudioUrl,
        )
        if (CdnTransferRuntime.enabled) {
            val extraVideoUrls = selectedAdaptiveDashSource?.videoTracks
                ?.flatMap { listOf(it.baseUrl) + it.backupUrl.orEmpty() }
                .orEmpty()
            val extraAudioUrls = selectedAdaptiveDashSource?.audioTracks
                ?.flatMap { listOf(it.baseUrl) + it.backupUrl.orEmpty() }
                .orEmpty()
            CdnTransferRuntime.registerAdaptiveTracks(
                video = (listOf(selectedVideoUrl) + extraVideoUrls).distinct(),
                audio = (listOfNotNull(selectedAudioUrl) + extraAudioUrls).distinct(),
            )
        }

        return PlaybackCdnCandidateSelection(
            playUrl = selectedVideoUrl,
            audioUrl = selectedAudioUrl,
            adaptiveDashSource = selectedAdaptiveDashSource,
            allVideoUrls = allVideoUrls,
            allAudioUrls = allAudioUrls,
            cdnCacheKeysByUrl = buildPlaybackCdnCacheKeys(preferredCandidates, selectedAdaptiveDashSource),
            candidateSources = preferredCandidates.map { it.source },
            regionLabel = cdnRewrite?.regionLabel,
            lineDiagnostics = cdnPlugin?.buildPlaybackCdnDiagnostics(
                videoUrls = allVideoUrls,
                sources = preferredCandidates.map { it.source }
            ).orEmpty().ifEmpty {
                buildCdnLineDiagnostics(
                    urls = allVideoUrls,
                    healthByHost = emptyMap(),
                    sources = preferredCandidates.map { it.source }
                )
            },
            fallbackState = buildPlaybackCdnFallbackState(
                selectedVideoUrl = selectedVideoUrl,
                selectedAudioUrl = selectedAudioUrl,
                originalVideoUrl = videoUrl,
                originalAudioUrl = audioUrl,
                regionLabel = cdnRewrite?.regionLabel,
                audioFallbackUrl = rawAudioUrls.drop(1).firstOrNull(),
                fallbackCandidates = preferredCandidates,
                usesCustomRule = cdnRewrite?.sources?.firstOrNull() ==
                    com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource.CUSTOM
            )
        )
    }

    private fun playResolvedPlayback(
        videoUrl: String,
        audioUrl: String?,
        adaptiveDashSource: AdaptiveDashPlaybackSource?,
        startPositionMs: Long,
        playWhenReady: Boolean = true,
        cdnFallbackState: PlaybackCdnFallbackState = PlaybackCdnFallbackState.Inactive,
        cdnCacheKeysByUrl: Map<String, String> = emptyMap(),
        mediaCid: Long = currentCid
    ) {
        exoPlayer?.let {
            PlayerHistorySessions.forPlayer(it).bindMedia(currentBvid, mediaCid, preserveStarted = true)
        }
        playbackRecoveryGeneration++
        cancelPlaybackStallRecovery()
        playbackSourceRecoveryJob?.cancel()
        clearMediaSourceFailure()
        armPlaybackCdnFallback(cdnFallbackState, playWhenReady)
        if (adaptiveDashSource != null || audioUrl != null) {
            playbackUseCase.playDashVideo(
                videoUrl = videoUrl,
                audioUrl = audioUrl,
                adaptiveDashSource = adaptiveDashSource,
                seekTo = startPositionMs,
                playWhenReady = playWhenReady,
                cdnCacheKeysByUrl = cdnCacheKeysByUrl
            )
        } else {
            playbackUseCase.playVideo(videoUrl, startPositionMs, playWhenReady = playWhenReady)
        }
    }

    private fun armPlaybackCdnFallback(
        state: PlaybackCdnFallbackState,
        playWhenReady: Boolean
    ) {
        playbackCdnFallbackJob?.cancel()
        playbackCdnFallbackState = state
        if (!playWhenReady || !state.usesCdnRewrite) return
        val ticket = playbackRecoveryGeneration
        val scheduledPlayer = exoPlayer
        val accountScope = com.android.purebilibili.data.repository.videoPlaybackAccountScope()

        playbackCdnFallbackJob = viewModelScope.launch {
            delay(PLAYBACK_CDN_FIRST_FRAME_FALLBACK_TIMEOUT_MS)
            if (!playbackPreparationAllowed.value || ticket != playbackRecoveryGeneration ||
                exoPlayer !== scheduledPlayer ||
                com.android.purebilibili.data.repository.videoPlaybackAccountScope() != accountScope
            ) return@launch
            val player = exoPlayer ?: return@launch
            val playbackReady = player.playbackState == Player.STATE_READY
            if (!player.playWhenReady || (!playbackReady && player.playbackState != Player.STATE_BUFFERING)) {
                return@launch
            }
            val expectedAudioTrack = playbackCdnFallbackState.selectedAudioUrl != null
            val hasSelectedAudioTrack = hasSelectedAudioTrack(exoPlayer)
            if (shouldFallbackFromCdnRewrite(
                    state = playbackCdnFallbackState,
                    playbackReady = playbackReady,
                    expectedAudioTrack = expectedAudioTrack,
                    hasSelectedAudioTrack = hasSelectedAudioTrack,
                    audioRendererError = false
                )
            ) {
                val reason = if (playbackReady && expectedAudioTrack && !hasSelectedAudioTrack) {
                    "audio_track_timeout"
                } else {
                    "first_frame_timeout"
                }
                val measured = if (reason == "first_frame_timeout") {
                    measureCurrentPlaybackFallback(state.selectedVideoUrl, 0L, CDN_HEAD_PROBE_BYTES, state)
                } else {
                    null
                }
                if (ticket != playbackRecoveryGeneration || exoPlayer !== scheduledPlayer ||
                    !playbackPreparationAllowed.value || !player.playWhenReady ||
                    com.android.purebilibili.data.repository.videoPlaybackAccountScope() != accountScope ||
                    (reason == "first_frame_timeout" && player.playbackState != Player.STATE_BUFFERING)
                ) return@launch
                fallbackFromCdnRewrite(reason = reason, measured = measured)
            }
        }
    }

    private fun markPlaybackCdnReadyIfMediaReady() {
        val state = playbackCdnFallbackState
        if (state.usesCdnRewrite && state.selectedAudioUrl != null && !hasSelectedAudioTrack(exoPlayer)) {
            recordCurrentCdnHealthEvent(CdnHealthEvent.AUDIO_TRACK_MISSING)
            Logger.d(
                "PlayerVM",
                "CDN fallback remains armed: region=${state.regionLabel ?: "unknown"}, " +
                    "audio=${hostForPlaybackLog(state.selectedAudioUrl)}, fallbackAudio=${hostForPlaybackLog(state.fallbackAudioUrl)}"
            )
            return
        }
        playbackCdnFallbackJob?.cancel()
        playbackCdnFallbackJob = null
    }

    private fun scheduleCdnDashPrefetch() {
        playbackCdnPrefetchJob?.cancel()
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val player = exoPlayer ?: return
        val plugin = PluginManager.getEnabledPlugins(PlaybackCdnPlugin::class).firstOrNull() ?: return
        if (!plugin.isAdaptivePrefetchEnabled()) return
        val bufferedDurationMs = (player.bufferedPosition - player.currentPosition).coerceAtLeast(0L)
        val track = current.cachedDashVideos.firstOrNull { video ->
            video.id == current.currentQuality &&
                (video.baseUrl == current.playUrl || video.backupUrl.orEmpty().contains(current.playUrl))
        } ?: return
        val indexRange = parseCdnByteRange(track.segmentBase?.indexRange) ?: return
        val context = appContext ?: return
        // 蜂窝网络下不做后台整段预取：跳看的视频每跳一次就会预取一批新分段，
        // 是「流量机制太激进」反馈的主要来源。正常播放的随播缓存不受影响。
        if (!com.android.purebilibili.core.store.DataSaverState.get(context).isOnWifi) return
        val candidates = current.allVideoUrls.ifEmpty { listOf(current.playUrl) }
            .filter { it.isNotBlank() }
        if (candidates.isEmpty()) return
        playbackCdnPrefetchJob = viewModelScope.launch {
            CdnDashSegmentPrefetcher(
                context = context,
                client = com.android.purebilibili.feature.plugin.CdnPlaybackDataSource.rangeClient
            ).prefetch(
                CdnDashPrefetchRequest(
                    candidates = candidates,
                    indexRange = indexRange,
                    trackCacheKey = buildCdnTrackCacheKey("video", candidates.first()),
                    bufferedDurationMs = bufferedDurationMs,
                    frontierPositionMs = player.bufferedPosition
                )
            )
        }
    }

    private fun fallbackFromCdnRewrite(reason: String, measured: PlaybackCdnCandidate? = null): Boolean {
        val saved = playbackCdnFallbackState
        val previous = if (saved.usesCdnRewrite && (failedRecoveryTrackUrls.isNotEmpty() || missingMediaFiles.isNotEmpty())) {
            val remaining = saved.fallbackCandidates.filter {
                (it.videoUrl != saved.selectedVideoUrl || it.audioUrl != saved.selectedAudioUrl) &&
                    it.videoUrl !in failedRecoveryTrackUrls &&
                    it.audioUrl?.let { url -> url in failedRecoveryTrackUrls } != true &&
                    !isMissingMediaFile(it.videoUrl, missingMediaFiles) &&
                    !isMissingMediaFile(it.audioUrl, missingMediaFiles)
            }
            saved.copy(
                fallbackVideoUrl = remaining.firstOrNull()?.videoUrl,
                fallbackAudioUrl = remaining.firstOrNull()?.audioUrl,
                fallbackCandidates = remaining,
                fallbackConsumed = remaining.isEmpty(),
            )
        } else saved
        val state = if (measured == null) previous else previous.copy(
            fallbackVideoUrl = measured.videoUrl,
            fallbackAudioUrl = measured.audioUrl,
        )
        if (!shouldFallbackFromCdnRewrite(state, playbackReady = false)) {
            if (reason == "player_error") {
                recordCurrentCdnHealthEvent(CdnHealthEvent.PLAYER_ERROR)
                // 已走完配对候选时，按索引换线会重新选中失败的地址。
                if (state.fallbackConsumed) return false
                val current = _uiState.value as? VideoPlaybackUiState.Success ?: return false
                attemptedPlaybackStallRecoveryCdnIndexes += current.currentCdnIndex
                val next = current.allVideoUrls.indices.firstOrNull {
                    it !in attemptedPlaybackStallRecoveryCdnIndexes &&
                        current.allVideoUrls[it] !in failedRecoveryTrackUrls &&
                        !isMissingMediaFile(current.allVideoUrls[it], missingMediaFiles) &&
                        !isMissingMediaFile(current.allAudioUrls.getOrNull(it), missingMediaFiles) &&
                        current.allAudioUrls.getOrNull(it)?.let { url -> url in failedRecoveryTrackUrls } != true
                } ?: return false
                attemptedPlaybackStallRecoveryCdnIndexes += next
                switchCdnTo(next, announce = false)
                return true
            }
            return false
        }
        val event = when (reason) {
            "first_frame_timeout" -> CdnHealthEvent.FIRST_FRAME_TIMEOUT
            "buffering_timeout" -> CdnHealthEvent.BUFFERING
            else -> CdnHealthEvent.PLAYER_ERROR
        }
        recordCurrentCdnHealthEvent(event)
        val fallbackVideoUrl = state.fallbackVideoUrl ?: return false
        (_uiState.value as? VideoPlaybackUiState.Success)?.let {
            publishPlaybackRecovery(it, w10bStr(R.string.w10b_recovery_switching_backup_line, "播放线路不可用，正在切换备用线路"))
        }
        val currentPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val playWhenReadyAfterFallback = exoPlayer?.let { player ->
            resolvePlaybackIntentForSourceReplacement(
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying
            )
        } ?: true
        val nextState = state.advanceFallback(
            currentFallbackVideoUrl = fallbackVideoUrl,
            currentFallbackAudioUrl = state.fallbackAudioUrl
        )
        playbackCdnFallbackState = nextState
        playbackCdnFallbackJob?.cancel()
        playbackCdnFallbackJob = null

        val reasonLabel = when (reason) {
            "first_frame_timeout" -> "首帧超时"
            "playback_error" -> "播放错误"
            "buffering_timeout" -> "缓冲超时"
            else -> reason
        }
        val audioQualityLabel = if (_audioQualityPreference.value < 0) "自动(${_audioQualityPreference.value})" else _audioQualityPreference.value.toString()
        Logger.w(
            "PlayerVM",
            "触发CDN回退：原因=$reasonLabel($reason), 已测速=${measured != null}, 区域=${state.regionLabel ?: "unknown"}, " +
                "原视频线路=${hostForPlaybackLog(state.selectedVideoUrl)}, 回退视频线路=${hostForPlaybackLog(fallbackVideoUrl)}, " +
                "原音频线路=${hostForPlaybackLog(state.selectedAudioUrl)}, 回退音频线路=${hostForPlaybackLog(state.fallbackAudioUrl)}, " +
                "音质偏好=$audioQualityLabel"
        )
        playResolvedPlayback(
            videoUrl = fallbackVideoUrl,
            audioUrl = state.fallbackAudioUrl,
            adaptiveDashSource = null,
            startPositionMs = currentPos,
            playWhenReady = playWhenReadyAfterFallback,
            cdnFallbackState = nextState,
            cdnCacheKeysByUrl = com.android.purebilibili.feature.plugin
                .buildPlaybackCdnCacheKeys(state.fallbackCandidates)
        )
        _uiState.update { current ->
            if (current is VideoPlaybackUiState.Success) {
                val fallbackIndex = current.allVideoUrls.indices.firstOrNull { index ->
                    current.allVideoUrls[index] == fallbackVideoUrl &&
                        current.allAudioUrls.getOrNull(index).orEmpty() == state.fallbackAudioUrl.orEmpty()
                } ?: current.currentCdnIndex
                current.copy(
                    playUrl = fallbackVideoUrl,
                    audioUrl = state.fallbackAudioUrl,
                    adaptiveDashSource = null,
                    currentCdnIndex = fallbackIndex
                )
            } else {
                current
            }
        }
        if (state.usesCustomRule) {
            viewModelScope.launch { toast(w10bStr(R.string.w10b_custom_line_fallback_original, "自定义线路不可用，已切换至原始线路")) }
        }
        return true
    }

    private fun hasSelectedAudioTrack(player: Player?): Boolean {
        return player?.currentTracks?.groups.orEmpty().any { group ->
            group.type == C.TRACK_TYPE_AUDIO && group.isSelected
        }
    }

    private fun recordCurrentCdnHealthEvent(event: CdnHealthEvent) {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val plugin = PluginManager.getEnabledPlugins(PlaybackCdnPlugin::class).firstOrNull() ?: return
        plugin.recordPlaybackCdnEvent(current.playUrl, event)
        val diagnostics = plugin.buildPlaybackCdnDiagnostics(
            videoUrls = current.allVideoUrls,
            sources = current.cdnCandidateSources
        )
        if (diagnostics.isNotEmpty()) {
            _uiState.update { state ->
                (state as? VideoPlaybackUiState.Success)?.takeIf {
                    it.info.bvid == current.info.bvid && it.info.cid == current.info.cid
                }?.copy(cdnLineDiagnostics = diagnostics) ?: state
            }
        }
    }

    fun probeCurrentCdnCandidates() {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val plugin = PluginManager.getEnabledPlugins(PlaybackCdnPlugin::class).firstOrNull() ?: run {
            viewModelScope.launch { toast(w10bStr(R.string.w10b_cdn_optimizer_disabled, "CDN 优选插件未启用")) }
            return
        }
        if (current.allVideoUrls.isEmpty()) {
            viewModelScope.launch { toast(w10bStr(R.string.w10b_no_lines_to_probe, "没有可检测的线路")) }
            return
        }
        _uiState.update { state ->
            (state as? VideoPlaybackUiState.Success)?.takeIf {
                it.info.bvid == current.info.bvid && it.info.cid == current.info.cid
            }?.copy(isCdnProbing = true) ?: state
        }
        viewModelScope.launch {
            val diagnostics = withContext(Dispatchers.IO) {
                plugin.probePlaybackCdnCandidates(
                    videoUrls = current.allVideoUrls,
                    sources = current.cdnCandidateSources
                )
            }
            _uiState.update { state ->
                if (state is VideoPlaybackUiState.Success) {
                    state.copy(
                        cdnLineDiagnostics = diagnostics,
                        isCdnProbing = false
                    )
                } else {
                    state
                }
            }
            toast(w10bStr(R.string.w10b_line_probe_done, "线路检测完成"))
        }
    }

    private fun showQualitySwitchFailureDialog(
        requestedQualityId: Int,
        permissionResult: QualityPermissionResult? = null,
        loadError: VideoLoadError? = null,
        hasCachedDashTracks: Boolean = true,
        cacheContainsRequestedQuality: Boolean = true,
        qualityRefetchCooldownRemainingMs: Long? = null,
        initialUnavailableReason: InitialQualityUnavailableReason? = null
    ) {
        val requestedQualityLabel = if (requestedQualityId > 0) {
            qualityManager.getQualityLabel(requestedQualityId)
        } else {
            w10bStr(R.string.w10b_auto, "自动")
        }
        val dialogState = buildQualitySwitchFailureDialogState(
            requestedQualityId = requestedQualityId,
            requestedQualityLabel = requestedQualityLabel,
            permissionResult = permissionResult,
            loadError = loadError,
            hasCachedDashTracks = hasCachedDashTracks,
            cacheContainsRequestedQuality = cacheContainsRequestedQuality,
            qualityRefetchCooldownRemainingMs = qualityRefetchCooldownRemainingMs,
            initialUnavailableReason = initialUnavailableReason
        )
        val isExpectedRestriction = initialUnavailableReason == InitialQualityUnavailableReason.DATA_SAVER &&
            loadError == null &&
            permissionResult == null
        val qualityLogMessage =
            if (isExpectedRestriction) {
                "画质受省流模式限制：目标=$requestedQualityLabel($requestedQualityId), 原因=$initialUnavailableReason, 提示=${dialogState.message}"
            } else {
                "画质切换未生效：目标=$requestedQualityLabel($requestedQualityId), permission=$permissionResult, " +
                    "error=$loadError, hasCache=$hasCachedDashTracks, containsRequested=$cacheContainsRequestedQuality, " +
                    "cooldownMs=${qualityRefetchCooldownRemainingMs ?: 0L}, initialReason=$initialUnavailableReason, " +
                    "message=${dialogState.message}"
            }
        if (isExpectedRestriction) {
            Logger.i("PlayerVM", qualityLogMessage)
        } else {
            Logger.w("PlayerVM", qualityLogMessage)
        }
        _qualitySwitchFailureDialog.value = dialogState
    }
    
    fun restoreFromCache(cachedState: VideoPlaybackUiState.Success, startPosition: Long = -1L) {
        relatedPlaybackPreparedToken = -1L
        currentBvid = cachedState.info.bvid
        currentCid = cachedState.info.cid
        val restoredState = if (startPosition >= 0) {
            cachedState.copy(startPosition = startPosition)
        } else {
            cachedState
        }
        _uiState.value = restoredState
        _detailState.value = VideoDetailUiState(
            requestBvid = restoredState.info.bvid,
            requestCid = restoredState.info.cid,
            requestToken = currentLoadRequestToken,
            info = restoredState.info,
            related = restoredState.related.toImmutableList(),
            relatedLoadState = restoredState.relatedLoadState,
            isLoggedIn = restoredState.isLoggedIn,
            isVip = restoredState.isVip
        )
        publishSubjectSnapshot(restoredState)
        restoreSponsorPlaybackState(restoredState)
        if (restoredState.relatedLoadState == VideoPlaybackUiState.RelatedLoadState.LOADING) {
            loadRelatedVideosForRequest(restoredState.info.bvid, currentLoadRequestToken)
        }
    }

    private fun publishSubjectSnapshot(state: VideoPlaybackUiState.Success) {
        val previous = _subjectSnapshot.value
        if (shouldAdvanceVideoSubjectGeneration(previous, state)) {
            subjectGeneration += 1L
        }
        val next = state.toSubjectSnapshot(subjectGeneration)
        if (next != previous) {
            _subjectSnapshot.value = next
        }
    }
    
    // ========== Private ==========
    
    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        beginHeartbeatSession()
        heartbeatJob = viewModelScope.launch {
            if (hasPlaybackHistoryStarted() && shouldSendInitialPlaybackHeartbeat(
                    isActivelyPlaying = exoPlayer?.isPlaying == true,
                    isInBackground = BackgroundManager.isInBackground,
                    currentBvid = currentBvid,
                    currentCid = currentCid
                )
            ) {
                // Resumed playback starts at its restored position, not an artificial zero
                // that could overwrite a newer cross-device progress checkpoint.
                reportPlaybackHeartbeatSnapshot(forceFlush = false, reason = "initial")
            }
            syncHeartbeatPlaybackTracking(isActivelyPlaying = exoPlayer?.isPlaying == true)
            
            while (true) {
                delay(30_000)
                if (reportPlaybackHeartbeatSnapshot(forceFlush = false, reason = "interval")) {
                    recordCreatorWatchProgressSnapshot()
                }
            }
        }
    }

    private fun recordCreatorWatchProgressSnapshot() {
        if (!hasPlaybackHistoryStarted()) return
        val session = TodayWatchProfileStore.currentSession() ?: return
        val context = appContext ?: return
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return
        val owner = current.info.owner
        if (owner.mid <= 0L) return
        val position = playbackUseCase.getCurrentPosition() / 1000L
        if (position <= 0L) return
        val delta = creatorWatchProgress.advance(session, position)
        if (delta <= 0L) return

        // 退出播放页时 ViewModel 已清理，短时落盘由应用作用域完成，写入前复核采集期。
        AppScope.ioScope.launch {
            try {
                TodayWatchProfileStore.recordWatchProgress(
                    session = session,
                    context = context,
                    mid = owner.mid,
                    creatorName = owner.name,
                    deltaWatchSec = delta,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: RuntimeException) {
                Logger.w("VideoPlaybackViewModel", "Failed to save Today Watch profile", error)
            }
        }
    }
    
    fun toast(
        msg: String,
        presentation: PlayerToastPresentation = PlayerToastPresentation.Standard
    ) {
        viewModelScope.launch {
            val payload = when (presentation) {
                PlayerToastPresentation.CenteredHighlight -> buildQualityToastMessage(msg)
                PlayerToastPresentation.LikeFeedback -> PlayerToastMessage(message = msg, presentation = presentation)
                PlayerToastPresentation.Standard,
                PlayerToastPresentation.PlaybackResume -> buildPlayerToastMessage(msg)
            }
            _toastEvent.send(payload)
        }
    }

    init {
        viewModelScope.launch {
            TokenManager.accountIdentity.collect { identity ->
                syncNoteAccount(identity)
                syncSponsorContributionAccount()
            }
        }
        viewModelScope.launch {
            combine(
                PluginManager.pluginsFlow,
                _uiState.map { state ->
                    (state as? VideoPlaybackUiState.Success)?.info?.let { info ->
                        if (info.bvid.isBlank() || info.cid <= 0L) null else {
                            playerPluginVideoKey?.takeIf { it.bvid == info.bvid && it.cid == info.cid }
                                ?: PluginVideoKey(info.bvid, info.cid)
                        }
                    }
                }.distinctUntilChanged(),
            ) { _, key -> key }.collect { key ->
                (_uiState.value as? VideoPlaybackUiState.Success)?.info?.let { info ->
                    if (key != null && info.bvid == key.bvid && info.cid == key.cid) {
                        publishLocalSponsorVideoContext(info)
                    }
                }
                playerPluginVideoKey = key
                playerPluginSessionHost.update(PluginManager.getEnabledPlayerPlugins(), key)
                refreshSponsorContributionAvailability()
                signalPlaybackTaskChanges()
            }
        }
        viewModelScope.launch {
            com.android.purebilibili.feature.plugin.LocalSponsorStore.revision
                .drop(1)
                .collect {
                    refreshActiveLocalSponsorSession()
                }
        }
        viewModelScope.launch {
            com.android.purebilibili.data.repository.SponsorBlockRepository.linkedVideos.collect { (bvid, cid) ->
                val key = currentSponsorSessionEntry()?.videoKey
                if (key != null && key.bvid == bvid && key.cid == cid) {
                    refreshActiveLocalSponsorSession(forceRemote = true)
                }
            }
        }
        viewModelScope.launch {
            combine(AnalyticsHelper.collectionEnabled, CdnTransferRuntime.enabledFlow) { analytics, cdn ->
                analytics to cdn
            }.collect {
                samplePlaybackAnalytics()
                pollQualitySwitchTelemetry()
                playbackSamplingChanges.trySend(Unit)
            }
        }
        viewModelScope.launch {
            com.android.purebilibili.feature.plugin.videoTagLookupUpdates.collectLatest {
                reFilterResolvedRelatedVideos()
            }
        }
    }

    private suspend fun reFilterResolvedRelatedVideos() {
        if (!com.android.purebilibili.feature.plugin.hasAnyEnabledVideoTagRules()) return
        val current = _detailState.value.related
        if (current.isEmpty()) return
        val candidates = current.distinctBy { it.bvid }
        val visible = withContext(Dispatchers.Default) {
            filterRelatedVideoRecommendationsFromCache(candidates)
        }
        if (visible.size == candidates.size) return
        val allowed = visible.mapTo(hashSetOf()) { it.bvid }
        val blocked: Set<String> = candidates.asSequence()
            .filter { it.bvid !in allowed }
            .mapTo(hashSetOf()) { it.bvid }
        if (blocked.isEmpty()) return
        _detailState.update { state ->
            val filtered = state.related.filterNot { it.bvid in blocked }
            if (filtered.size == state.related.size) {
                state
            } else {
                state.copy(related = filtered.toImmutableList())
            }
        }
        _uiState.update { state ->
            if (state is VideoPlaybackUiState.Success) {
                val filtered = state.related.filterNot { it.bvid in blocked }
                if (filtered.size == state.related.size) state else state.copy(related = filtered)
            } else {
                state
            }
        }
    }
    
    @SuppressLint("UnsafeOptInUsageError")
    override fun onCleared() {
        finishQualitySwitchTelemetry("canceled", "screen_closed")
        cancelPendingVideoLoad()
        // A player retained for listening must not retain this cleared screen through its listener.
        exoPlayer?.removeListener(playbackEndListener)
        playerPluginSessionHost.close()
        super.onCleared()
        onPageIdentityCommitted = null
        recordCreatorWatchProgressSnapshot()
        heartbeatJob?.cancel()
        clearHeartbeatSession()
        pluginCheckJob?.cancel()
        playbackSamplingJob?.cancel()
        sponsorBlockRetryJob?.cancel()
        playbackCdnFallbackJob?.cancel()
        onlineCountJob?.cancel()  // 👀 取消在线人数轮询
        playbackTransitionMonitorJob?.cancel()
        aiSummaryJob?.cancel()
        videoshotJob?.cancel()
        videoNoteJob?.cancel()
        activeLoadJob?.cancel()
        playerInfoJob?.cancel()
        officialVibrationTrackPlayer.release()
        appContext?.let { context ->
            val miniPlayerManager = MiniPlayerManager.getInstance(context)
            if (miniPlayerManager.onNavigateNextCallback === registeredNavigateNextCallback) {
                miniPlayerManager.onNavigateNextCallback = null
            }
            if (miniPlayerManager.onNavigatePreviousCallback === registeredNavigatePreviousCallback) {
                miniPlayerManager.onNavigatePreviousCallback = null
            }
            if (miniPlayerManager.onHasNextNavigationCallback === registeredHasNextNavigationCallback) {
                miniPlayerManager.onHasNextNavigationCallback = null
            }
            if (miniPlayerManager.onHasPreviousNavigationCallback === registeredHasPreviousNavigationCallback) {
                miniPlayerManager.onHasPreviousNavigationCallback = null
            }
        }
        registeredNavigateNextCallback = null
        registeredNavigatePreviousCallback = null
        registeredHasNextNavigationCallback = null
        registeredHasPreviousNavigationCallback = null
        
        
        exoPlayer = null
    }

    /**
     * Apply a quality change result to the player and UI state.
     *
     * Shared path for both:
     * - [QualityChangeReason.USER_EXPLICIT] (manual quality switch from [changeQuality])
     * - [QualityChangeReason.INITIAL_AUTO_UPGRADE] (HDR auto-upgrade)
     *
     * Preserves playback position and state. CDN selection, fallback arming,
     * UI state update, and transition position monitoring are all handled here.
     * Callers are responsible for pre-validation and for their own post-apply
     * UI feedback (toast, analytics, logging).
     */
    private fun applyQualityChangeResult(
        payload: QualityChangePayload,
        reason: QualityChangeReason,
        cdnSelection: PlaybackCdnCandidateSelection,
        sourceAlreadyApplied: Boolean = true
    ) {
        val current = _uiState.value as? VideoPlaybackUiState.Success ?: return

        val cdnSelectionChangedUrl =
            cdnSelection.playUrl != payload.playUrl || cdnSelection.audioUrl != payload.audioUrl
        // Manual requests select first, validate media identity, then apply the source once here.
        if (!sourceAlreadyApplied || shouldReplacePlaybackSourceForQualityChange(reason, cdnSelectionChangedUrl)) {
            playResolvedPlayback(
                videoUrl = cdnSelection.playUrl,
                audioUrl = cdnSelection.audioUrl,
                adaptiveDashSource = cdnSelection.adaptiveDashSource,
                startPositionMs = payload.currentPos,
                playWhenReady = payload.playWhenReady,
                cdnFallbackState = cdnSelection.fallbackState,
                cdnCacheKeysByUrl = cdnSelection.cdnCacheKeysByUrl
            )
        } else {
            armPlaybackCdnFallback(cdnSelection.fallbackState, payload.playWhenReady)
        }

        _qualitySwitchFailureDialog.value = null

        _uiState.update { state ->
            val latest = state as? VideoPlaybackUiState.Success ?: return@update state
            if (latest.info.bvid != current.info.bvid || latest.info.cid != current.info.cid) return@update latest
            latest.copy(
                playUrl = cdnSelection.playUrl,
                audioUrl = cdnSelection.audioUrl,
                currentQuality = payload.actualQuality,
                isQualitySwitching = false,
                requestedQuality = null,
                playbackQualityMode = payload.playbackQualityMode,
                adaptiveDashSource = cdnSelection.adaptiveDashSource,
                pendingPlaybackTransitionPositionMs = payload.currentPos,
                qualityIds = payload.qualityIds.ifEmpty { latest.qualityIds },
                qualityLabels = payload.qualityLabels.ifEmpty { latest.qualityLabels },
                vipQualityIds = if (payload.qualityIds.isEmpty()) latest.vipQualityIds else payload.vipQualityIds,
                switchableQualityIds = payload.switchableQualityIds
                    .ifEmpty { latest.switchableQualityIds },
                cachedDashVideos = payload.cachedDashVideos,
                cachedDashAudios = payload.cachedDashAudios,
                cachedDash = payload.cachedDash ?: latest.cachedDash,
                requestedAudioQuality = payload.requestedAudioQuality,
                selectedAudioQuality = payload.selectedAudioQuality,
                availableAudioQualities = payload.availableAudioQualities
                    .ifEmpty { latest.availableAudioQualities },
                audioFallbackReason = payload.audioFallbackReason,
                currentCdnIndex = 0,
                allVideoUrls = cdnSelection.allVideoUrls,
                allAudioUrls = cdnSelection.allAudioUrls,
                cdnCandidateSources = cdnSelection.candidateSources,
                cdnLineDiagnostics = cdnSelection.lineDiagnostics
            )
        }

        monitorPlaybackTransitionPosition(payload.currentPos)

        when (reason) {
            QualityChangeReason.USER_EXPLICIT -> {
                val label = payload.qualityLabels.getOrNull(
                    payload.qualityIds.indexOf(payload.actualQuality)
                ) ?: qualityManager.getQualityLabel(payload.actualQuality)
                toast(
                    if (payload.wasFallback) {
                        w10bStr(R.string.w10b_target_quality_fallback_fmt, "目标清晰度不可用，已切换至 $label", label)
                    } else {
                        w10bStr(R.string.w10b_switched_badge_fmt, "✓ 已切换至 $label", label)
                    },
                    PlayerToastPresentation.CenteredHighlight
                )
            }

            QualityChangeReason.NETWORK_RECOVERY -> Unit
            QualityChangeReason.INITIAL_AUTO_UPGRADE -> {
                Logger.d(
                    "PlayerVM",
                    "PLAY_DIAG premium_upgrade_applied " +
                        "quality=${payload.actualQuality} position=${payload.currentPos} " +
                        "wasFallback=${payload.wasFallback}"
                )
                // Silent upgrade — no toast, no user-visible analytics event
            }
        }
    }
}
