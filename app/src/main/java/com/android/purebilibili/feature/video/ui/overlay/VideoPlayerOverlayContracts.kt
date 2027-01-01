package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.android.purebilibili.core.store.DanmakuPanelWidthMode
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.PortraitDanmakuDisplayAreaMode
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.data.model.response.AiAudioInfo
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.data.model.response.UgcSeason
import com.android.purebilibili.data.model.response.VideoshotData
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.anime4k.Anime4KBypassReason
import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.playback.session.PendingPlaybackUserAction
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.progress.PbpRidgeSample
import com.android.purebilibili.feature.video.subtitle.SubtitleTrackMeta
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.plugin.sdk.Anime4KPreset
import com.android.purebilibili.plugin.sdk.CdnLineDiagnostic
import com.android.purebilibili.plugin.sdk.DEFAULT_FSR_SHARPNESS
import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import dev.chrisbanes.haze.HazeState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.StateFlow

/**
 * Subtitle presentation and track acquisition snapshot for the overlay.
 * Kept separate from high-frequency playback/diagnostic values so subtitle state survives
 * unrelated playback ticks without re-converting track lists.
 */
@Immutable
data class PlayerOverlaySubtitleState(
    val controlState: SubtitleControlUiState = SubtitleControlUiState(),
    val tracks: ImmutableList<SubtitleTrackMeta> = persistentListOf(),
    val acquireNativeSubtitles: Boolean = false,
    val nativeSubtitleTracksKnown: Boolean = false,
    val nativeSubtitleAcquisitionActive: Boolean = true,
)

@Composable
internal fun rememberPlayerOverlaySubtitleState(
    controlState: SubtitleControlUiState = SubtitleControlUiState(),
    tracks: List<SubtitleTrackMeta> = emptyList(),
    acquireNativeSubtitles: Boolean = false,
    nativeSubtitleTracksKnown: Boolean = false,
    nativeSubtitleAcquisitionActive: Boolean = true,
): PlayerOverlaySubtitleState {
    val frozenTracks = remember(tracks) {
        if (tracks is ImmutableList<SubtitleTrackMeta>) tracks else tracks.toImmutableList()
    }
    return remember(
        controlState,
        frozenTracks,
        acquireNativeSubtitles,
        nativeSubtitleTracksKnown,
        nativeSubtitleAcquisitionActive,
    ) {
        PlayerOverlaySubtitleState(
            controlState = controlState,
            tracks = frozenTracks,
            acquireNativeSubtitles = acquireNativeSubtitles,
            nativeSubtitleTracksKnown = nativeSubtitleTracksKnown,
            nativeSubtitleAcquisitionActive = nativeSubtitleAcquisitionActive,
        )
    }
}

/** Episode, season, and related-video selection snapshot with immutable list boundaries. */
@Immutable
data class PlayerOverlayPlaylistState(
    val pages: ImmutableList<Page> = persistentListOf(),
    val currentPageIndex: Int = 0,
    val relatedVideos: ImmutableList<RelatedVideo> = persistentListOf(),
    val ugcSeason: UgcSeason? = null,
    val hasExternalPlaylist: Boolean = false,
    val currentPlayMode: PlayMode = PlayMode.SEQUENTIAL,
)

@Composable
internal fun rememberPlayerOverlayPlaylistState(
    pages: List<Page> = emptyList(),
    currentPageIndex: Int = 0,
    relatedVideos: List<RelatedVideo> = emptyList(),
    ugcSeason: UgcSeason? = null,
    hasExternalPlaylist: Boolean = false,
    currentPlayMode: PlayMode = PlayMode.SEQUENTIAL,
): PlayerOverlayPlaylistState {
    val frozenPages = remember(pages) {
        if (pages is ImmutableList<Page>) pages else pages.toImmutableList()
    }
    val frozenRelated = remember(relatedVideos) {
        if (relatedVideos is ImmutableList<RelatedVideo>) relatedVideos else relatedVideos.toImmutableList()
    }
    return remember(
        frozenPages,
        currentPageIndex,
        frozenRelated,
        ugcSeason,
        hasExternalPlaylist,
        currentPlayMode,
    ) {
        PlayerOverlayPlaylistState(
            pages = frozenPages,
            currentPageIndex = currentPageIndex,
            relatedVideos = frozenRelated,
            ugcSeason = ugcSeason,
            hasExternalPlaylist = hasExternalPlaylist,
            currentPlayMode = currentPlayMode,
        )
    }
}

/** Author follow, like/coin/favorite, and count snapshot for overlay engagement controls. */
@Immutable
data class PlayerOverlayEngagementState(
    val isLoggedIn: Boolean = false,
    val isVip: Boolean = false,
    val isFollowed: Boolean = false,
    val followStatusKnown: Boolean = false,
    val isLiked: Boolean = false,
    val isDisliked: Boolean = false,
    val likeStatusKnown: Boolean = false,
    val isCoined: Boolean = false,
    val isFavorited: Boolean = false,
    val commentCount: Long? = null,
    val engagementCountsKnown: Boolean = false,
    val likeCount: Long = 0L,
    val favoriteCount: Long = 0L,
    val totalCoinCount: Long = 0L,
    val shareCount: Long = 0L,
    val coinCount: Int = 0,
    val showDislikeAction: Boolean = true,
    val doubleTapLikeEnabled: Boolean = true,
)

/** Codec, audio track, CDN, and timeline marker metadata with immutable list boundaries. */
@Immutable
data class PlayerOverlayMediaMetaState(
    val currentCodec: String = "hev1",
    val availableCodecIds: ImmutableList<String> = persistentListOf(),
    val currentSecondCodec: String = "avc1",
    val currentAudioQuality: Int = -1,
    val selectedAudioQuality: Int = -1,
    val availableAudioQualities: ImmutableList<AudioQualityOption> = persistentListOf(),
    val currentCdnIndex: Int = 0,
    val cdnCount: Int = 1,
    val cdnLineDiagnostics: ImmutableList<CdnLineDiagnostic> = persistentListOf(),
    val isCdnProbing: Boolean = false,
    val aiAudioInfo: AiAudioInfo? = null,
    val currentAudioLang: String? = null,
    val videoshotData: VideoshotData? = null,
    val viewPoints: ImmutableList<ViewPoint> = persistentListOf(),
    val sponsorMarkers: ImmutableList<SponsorProgressMarker> = persistentListOf(),
    val sponsorSegmentInfo: ImmutableList<SponsorProgressMarker> = persistentListOf(),
    val pbpRidgeSamples: ImmutableList<PbpRidgeSample> = persistentListOf(),
)

@Composable
internal fun rememberPlayerOverlayMediaMetaState(
    currentCodec: String = "hev1",
    availableCodecIds: List<String> = emptyList(),
    currentSecondCodec: String = "avc1",
    currentAudioQuality: Int = -1,
    selectedAudioQuality: Int = -1,
    availableAudioQualities: List<AudioQualityOption> = emptyList(),
    currentCdnIndex: Int = 0,
    cdnCount: Int = 1,
    cdnLineDiagnostics: List<CdnLineDiagnostic> = emptyList(),
    isCdnProbing: Boolean = false,
    aiAudioInfo: AiAudioInfo? = null,
    currentAudioLang: String? = null,
    videoshotData: VideoshotData? = null,
    viewPoints: List<ViewPoint> = emptyList(),
    sponsorMarkers: List<SponsorProgressMarker> = emptyList(),
    sponsorSegmentInfo: List<SponsorProgressMarker> = emptyList(),
    pbpRidgeSamples: List<PbpRidgeSample> = emptyList(),
): PlayerOverlayMediaMetaState {
    val frozenCodecs = remember(availableCodecIds) {
        if (availableCodecIds is ImmutableList<String>) availableCodecIds else availableCodecIds.toImmutableList()
    }
    val frozenAudio = remember(availableAudioQualities) {
        if (availableAudioQualities is ImmutableList<AudioQualityOption>) {
            availableAudioQualities
        } else {
            availableAudioQualities.toImmutableList()
        }
    }
    val frozenCdn = remember(cdnLineDiagnostics) {
        if (cdnLineDiagnostics is ImmutableList<CdnLineDiagnostic>) {
            cdnLineDiagnostics
        } else {
            cdnLineDiagnostics.toImmutableList()
        }
    }
    val frozenViewPoints = remember(viewPoints) {
        if (viewPoints is ImmutableList<ViewPoint>) viewPoints else viewPoints.toImmutableList()
    }
    val frozenSponsorMarkers = remember(sponsorMarkers) {
        if (sponsorMarkers is ImmutableList<SponsorProgressMarker>) {
            sponsorMarkers
        } else {
            sponsorMarkers.toImmutableList()
        }
    }
    val frozenSponsorInfo = remember(sponsorSegmentInfo) {
        if (sponsorSegmentInfo is ImmutableList<SponsorProgressMarker>) {
            sponsorSegmentInfo
        } else {
            sponsorSegmentInfo.toImmutableList()
        }
    }
    val frozenPbp = remember(pbpRidgeSamples) {
        if (pbpRidgeSamples is ImmutableList<PbpRidgeSample>) {
            pbpRidgeSamples
        } else {
            pbpRidgeSamples.toImmutableList()
        }
    }
    return remember(
        currentCodec,
        frozenCodecs,
        currentSecondCodec,
        currentAudioQuality,
        selectedAudioQuality,
        frozenAudio,
        currentCdnIndex,
        cdnCount,
        frozenCdn,
        isCdnProbing,
        aiAudioInfo,
        currentAudioLang,
        videoshotData,
        frozenViewPoints,
        frozenSponsorMarkers,
        frozenSponsorInfo,
        frozenPbp,
    ) {
        PlayerOverlayMediaMetaState(
            currentCodec = currentCodec,
            availableCodecIds = frozenCodecs,
            currentSecondCodec = currentSecondCodec,
            currentAudioQuality = currentAudioQuality,
            selectedAudioQuality = selectedAudioQuality,
            availableAudioQualities = frozenAudio,
            currentCdnIndex = currentCdnIndex,
            cdnCount = cdnCount,
            cdnLineDiagnostics = frozenCdn,
            isCdnProbing = isCdnProbing,
            aiAudioInfo = aiAudioInfo,
            currentAudioLang = currentAudioLang,
            videoshotData = videoshotData,
            viewPoints = frozenViewPoints,
            sponsorMarkers = frozenSponsorMarkers,
            sponsorSegmentInfo = frozenSponsorInfo,
            pbpRidgeSamples = frozenPbp,
        )
    }
}

/**
 * Keep the Compose entry point small: the previous 220-parameter API consumed 257 DEX
 * argument registers after wide values and Compose masks, overflowing invoke-range's 255.
 * Cohesive sub-contracts isolate subtitle, playlist, engagement, and media-track boundaries,
 * while live diagnostics stay behind StateFlow handles so HUD ticks do not invalidate controls.
 */
@Stable
data class VideoPlayerOverlayState(
    val player: Player,
    val title: String,
    val isVisible: Boolean,
    val isFullscreen: Boolean,
    val currentQualityLabel: String,
    val qualityOptions: PlayerQualityOptions,
    val subtitleState: PlayerOverlaySubtitleState = PlayerOverlaySubtitleState(),
    val playlistState: PlayerOverlayPlaylistState = PlayerOverlayPlaylistState(),
    val engagementState: PlayerOverlayEngagementState = PlayerOverlayEngagementState(),
    val mediaMetaState: PlayerOverlayMediaMetaState = PlayerOverlayMediaMetaState(),
    val landscapeCommentPanelVisible: Boolean = false,
    val landscapeCommentViewportAlreadyReserved: Boolean = false,
    val landscapeCommentPanelOnLeft: Boolean = true,
    val landscapeCommentCloseProgressProvider: () -> Float = { 0f },
    val bvid: String = "",
    val cid: Long = 0L,
    val videoOwnerName: String = "",
    val videoOwnerFace: String = "",
    val videoOwnerMid: Long = 0L,
    val videoDuration: Long = 0L,
    val videoTitle: String = "",
    val currentAid: Long = 0L,
    val currentEpId: Long = 0L,
    val currentQuality: Int = 80,
    val currentVideoUrl: String = "",
    val currentAudioUrl: String = "",
    val isScreenLocked: Boolean = false,
    val insightMode: PlayerSettingsStore.PlayerInsightMode = PlayerSettingsStore.PlayerInsightMode.OFF,
    val debugInfo: PlaybackDebugInfo = PlaybackDebugInfo(),
    val debugInfoFlow: StateFlow<PlaybackDebugInfo>? = null,
    val playerViewportSize: IntSize = IntSize.Zero,
    val viewportWidthDpOverride: Int? = null,
    val diagnosticEvents: StateFlow<List<String>>? = null,
    val pendingUserAction: PendingPlaybackUserAction? = null,
    val pendingUserActionFlow: StateFlow<PendingPlaybackUserAction?>? = null,
    val hasPendingSeekResume: Boolean = false,
    val playerDiagnosticLoggingEnabled: Boolean = true,
    val realResolution: String = "",
    val isQualitySwitching: Boolean = false,
    val isBuffering: Boolean = false,
    /** section 起播加载层正在显示时，控制层不重复显示缓冲。 */
    val startupLoadingActive: Boolean = false,
    /** 首帧是否已渲染。进场前的 BUFFERING 不应叠转圈：加载表达由封面承担。 */
    val hasRenderedFirstFrame: Boolean = true,
    /** 转场/返回动画期间抑制瞬时 overlay（缓冲圈等），与 section 的门控同语义。 */
    val suppressTransientOverlaysForTransition: Boolean = false,
    val sponsorContributionAvailable: Boolean = false,
    val danmakuEnabled: Boolean = true,
    val danmakuComposerVisible: Boolean = false,
    val isSendingDanmakuComposer: Boolean = false,
    val danmakuComposerInitialText: String = "",
    val danmakuComposerInitialAttentionCommand: Boolean = false,
    val danmakuComposerInitialColor: Int = 16777215,
    val danmakuComposerInitialMode: Int = 1,
    val danmakuComposerInitialFontSize: Int = 25,
    val danmakuOpacity: Float = 0.85f,
    val danmakuFontScale: Float = 1.0f,
    val danmakuFontWeight: Int = 5,
    val danmakuSpeed: Float = 1.0f,
    val danmakuTimeOffsetMs: Long = 0L,
    val danmakuDisplayArea: Float = 0.5f,
    val danmakuStrokeWidth: Float = 1.5f,
    val danmakuTextColor: Int = 0,
    val danmakuLineHeight: Float = 1.6f,
    val danmakuScrollDurationSeconds: Float = 7.0f,
    val danmakuStaticDurationSeconds: Float = 4.0f,
    val danmakuScrollFixedVelocity: Boolean = false,
    val danmakuStaticToScroll: Boolean = false,
    val danmakuMassiveMode: Boolean = false,
    val danmakuMergeDuplicates: Boolean = true,
    val danmakuDuplicateMergeWindowMs: Int = 500,
    val danmakuDuplicateMergeCountThreshold: Int = 2,
    val danmakuAllowScroll: Boolean = true,
    val danmakuAllowTop: Boolean = true,
    val danmakuAllowBottom: Boolean = true,
    val danmakuAllowColorful: Boolean = true,
    val danmakuAllowSpecial: Boolean = true,
    val danmakuWeightFilterLevel: Int = 0,
    val danmakuHideInteractiveCommands: Boolean = false,
    val danmakuBlockRulesRaw: String = "",
    val danmakuSmartOcclusion: Boolean = true,
    val danmakuFullscreenPanelWidthMode: DanmakuPanelWidthMode = DanmakuPanelWidthMode.THIRD,
    val portraitDanmakuDisplayAreaMode: PortraitDanmakuDisplayAreaMode =
        PortraitDanmakuDisplayAreaMode.SCREEN_TOP,
    val danmakuSettingsScope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT,
    val currentAspectRatio: VideoAspectRatio = VideoAspectRatio.FIT,
    val coverUrl: String = "",
    val videoSharePlayCountText: String = "",
    val sleepTimerMinutes: Int? = null,
    val abLoopState: com.android.purebilibili.feature.video.playback.policy.VideoAbLoopState =
        com.android.purebilibili.feature.video.playback.policy.VideoAbLoopState(),
    val isFlippedHorizontal: Boolean = false,
    val isFlippedVertical: Boolean = false,
    val videoScale: Float = 1f,
    val isAudioOnly: Boolean = false,
    val isVerticalVideo: Boolean = false,
    val singleVideoFullscreen: Boolean = false,
    val isSeekScrubbing: Boolean = false,
    val progressDisplayOverridePositionMs: Long? = null,
    val isPlaybackTransitionPending: Boolean = false,
    val highFrequencyProgressActive: Boolean = false,
    // 竖屏页持有采样快照；原生和玻璃控制层只消费，不重复监听或轮询。
    val progressSource: State<PlayerProgress>? = null,
    val progressSamplingActive: Boolean = true,
    val anime4kEnabled: Boolean = false,
    val anime4kAvailable: Boolean = false,
    val anime4kBypassReason: Anime4KBypassReason = Anime4KBypassReason.DISABLED,
    val videoEnhancementAlgorithm: VideoEnhancementAlgorithm = VideoEnhancementAlgorithm.ANIME4K,
    val anime4kPreset: Anime4KPreset = Anime4KPreset.FAST,
    val fsrSharpness: Float = DEFAULT_FSR_SHARPNESS,
    val onlineCount: String = "",
    val endDrawerVisible: Boolean = false,
    val endDrawerInitialTab: Int = 0,
    val endDrawerReservedWidth: androidx.compose.ui.unit.Dp = 0.dp,
    val endDrawerCloseProgress: androidx.compose.runtime.MutableFloatState? = null,
    val endDrawerReservedWidthProvider: () -> androidx.compose.ui.unit.Dp = { endDrawerReservedWidth },
    val aiSummary: com.android.purebilibili.data.model.response.AiSummaryData? = null,
    val aiSummaryPrompt: com.android.purebilibili.feature.video.viewmodel.AiSummaryPromptState? = null,
    val drawerHazeState: HazeState? = null,
    val statusBarBackdropHeight: androidx.compose.ui.unit.Dp = 0.dp,
    val moreMenuRequested: Boolean = false,
    val portraitSingleTapAction: com.android.purebilibili.core.store.PortraitSingleTapAction =
        com.android.purebilibili.core.store.PortraitSingleTapAction.TOGGLE_CONTROLS,
) {
    val qualityLabels get() = qualityOptions.labels
    val qualityIds get() = qualityOptions.ids
    val switchableQualityIds get() = qualityOptions.switchableIds

    val subtitleControlState get() = subtitleState.controlState
    val subtitleTracks get() = subtitleState.tracks
    val acquireNativeSubtitles get() = subtitleState.acquireNativeSubtitles
    val nativeSubtitleTracksKnown get() = subtitleState.nativeSubtitleTracksKnown
    val nativeSubtitleAcquisitionActive get() = subtitleState.nativeSubtitleAcquisitionActive

    val pages get() = playlistState.pages
    val currentPageIndex get() = playlistState.currentPageIndex
    val relatedVideos get() = playlistState.relatedVideos
    val ugcSeason get() = playlistState.ugcSeason
    val hasExternalPlaylist get() = playlistState.hasExternalPlaylist
    val currentPlayMode get() = playlistState.currentPlayMode

    val isLoggedIn get() = engagementState.isLoggedIn
    val isVip get() = engagementState.isVip
    val isFollowed get() = engagementState.isFollowed
    val followStatusKnown get() = engagementState.followStatusKnown
    val isLiked get() = engagementState.isLiked
    val isDisliked get() = engagementState.isDisliked
    val likeStatusKnown get() = engagementState.likeStatusKnown
    val isCoined get() = engagementState.isCoined
    val isFavorited get() = engagementState.isFavorited
    val commentCount get() = engagementState.commentCount
    val engagementCountsKnown get() = engagementState.engagementCountsKnown
    val likeCount get() = engagementState.likeCount
    val favoriteCount get() = engagementState.favoriteCount
    val totalCoinCount get() = engagementState.totalCoinCount
    val shareCount get() = engagementState.shareCount
    val coinCount get() = engagementState.coinCount
    val showDislikeAction get() = engagementState.showDislikeAction
    val doubleTapLikeEnabled get() = engagementState.doubleTapLikeEnabled

    val currentCodec get() = mediaMetaState.currentCodec
    val availableCodecIds get() = mediaMetaState.availableCodecIds
    val currentSecondCodec get() = mediaMetaState.currentSecondCodec
    val currentAudioQuality get() = mediaMetaState.currentAudioQuality
    val selectedAudioQuality get() = mediaMetaState.selectedAudioQuality
    val availableAudioQualities get() = mediaMetaState.availableAudioQualities
    val currentCdnIndex get() = mediaMetaState.currentCdnIndex
    val cdnCount get() = mediaMetaState.cdnCount
    val cdnLineDiagnostics get() = mediaMetaState.cdnLineDiagnostics
    val isCdnProbing get() = mediaMetaState.isCdnProbing
    val aiAudioInfo get() = mediaMetaState.aiAudioInfo
    val currentAudioLang get() = mediaMetaState.currentAudioLang
    val videoshotData get() = mediaMetaState.videoshotData
    val viewPoints get() = mediaMetaState.viewPoints
    val sponsorMarkers get() = mediaMetaState.sponsorMarkers
    val sponsorSegmentInfo get() = mediaMetaState.sponsorSegmentInfo
    val pbpRidgeSamples get() = mediaMetaState.pbpRidgeSamples
}

/** Freeze the three parallel menu inputs together, retaining server order and unavailable entries. */
@Immutable
data class PlayerQualityOptions(
    val labels: ImmutableList<String>,
    val ids: ImmutableList<Int>,
    val switchableIds: ImmutableList<Int>,
)

@Composable
internal fun rememberPlayerQualityOptions(
    labels: List<String>,
    ids: List<Int>,
    switchableIds: List<Int>,
): PlayerQualityOptions = remember(labels, ids, switchableIds) {
    PlayerQualityOptions(labels.toImmutableList(), ids.toImmutableList(), switchableIds.toImmutableList())
}

@Stable
data class VideoPlayerOverlayActions(
    // 竖屏分页由画面手势管理显隐，传 null 时覆盖层不启动超时计时。
    val onToggleVisible: (() -> Unit)?,
    val onQualitySelected: (Int) -> Unit,
    val onBack: () -> Unit,
    val onLandscapeCommentClick: (() -> Unit)? = null,
    val onHomeClick: () -> Unit = onBack,
    val onToggleFullscreen: () -> Unit,
    val onLockToggle: () -> Unit = {},
    val onBottomControlsSizeChanged: (Int) -> Unit = {},
    val onPersistentChapterBarHeightChanged: (Int) -> Unit = {},
    val onOpenSponsorContributionEditor: () -> Unit = {},
    val onSponsorSegmentSkip: ((String) -> Unit)? = null,
    val onSponsorContributionMarkWholeVideo: () -> Unit = {},
    val onDanmakuToggle: () -> Unit = {},
    val onDanmakuInputClick: () -> Unit = {},
    val onDismissDanmakuComposer: () -> Unit = {},
    val onSendDanmakuComposer: (
        message: String,
        color: Int,
        mode: Int,
        fontSize: Int,
        attentionCommand: Boolean
    ) -> Unit = { _, _, _, _, _ -> },
    val onDanmakuComposerDraftChange: (String, Boolean) -> Unit = { _, _ -> },
    val onDanmakuComposerSelectionChange: (Int, Int, Int) -> Unit = { _, _, _ -> },
    val onDanmakuSliderPreview: ((com.android.purebilibili.feature.video.ui.components.DanmakuSliderParameter, Float) -> Unit)? = null,
    val onDanmakuOpacityChange: (Float) -> Unit = {},
    val onDanmakuFontScaleChange: (Float) -> Unit = {},
    val onDanmakuFontWeightChange: (Int) -> Unit = {},
    val onDanmakuSpeedChange: (Float) -> Unit = {},
    val onDanmakuTimeOffsetMsChange: (Long) -> Unit = {},
    val onExportDanmaku: ((com.android.purebilibili.feature.video.danmaku.DanmakuExportFormat) -> Unit)? = null,
    val onDanmakuDisplayAreaChange: (Float) -> Unit = {},
    val onDanmakuStrokeWidthChange: (Float) -> Unit = {},
    val onDanmakuTextColorChange: (Int) -> Unit = {},
    val onDanmakuLineHeightChange: (Float) -> Unit = {},
    val onDanmakuScrollDurationSecondsChange: (Float) -> Unit = {},
    val onDanmakuStaticDurationSecondsChange: (Float) -> Unit = {},
    val onDanmakuScrollFixedVelocityChange: (Boolean) -> Unit = {},
    val onDanmakuStaticToScrollChange: (Boolean) -> Unit = {},
    val onDanmakuMassiveModeChange: (Boolean) -> Unit = {},
    val onDanmakuMergeDuplicatesChange: (Boolean) -> Unit = {},
    val onDanmakuDuplicateMergeWindowMsChange: (Int) -> Unit = {},
    val onDanmakuDuplicateMergeCountThresholdChange: (Int) -> Unit = {},
    val onDanmakuAllowScrollChange: (Boolean) -> Unit = {},
    val onDanmakuAllowTopChange: (Boolean) -> Unit = {},
    val onDanmakuAllowBottomChange: (Boolean) -> Unit = {},
    val onDanmakuAllowColorfulChange: (Boolean) -> Unit = {},
    val onDanmakuAllowSpecialChange: (Boolean) -> Unit = {},
    val onDanmakuWeightFilterLevelChange: (Int) -> Unit = {},
    val onDanmakuHideInteractiveCommandsChange: (Boolean) -> Unit = {},
    val onDanmakuBlockRulesRawChange: (String) -> Unit = {},
    val onDanmakuSmartOcclusionChange: (Boolean) -> Unit = {},
    val onDanmakuFullscreenPanelWidthModeChange: (DanmakuPanelWidthMode) -> Unit = {},
    val onPortraitDanmakuDisplayAreaModeChange: (PortraitDanmakuDisplayAreaMode) -> Unit = {},
    val subtitleControlCallbacks: SubtitleControlCallbacks = SubtitleControlCallbacks(),
    val onDoubleTapLike: () -> Unit = {},
    val onAspectRatioChange: (VideoAspectRatio) -> Unit = {},
    val onShare: (() -> Unit)? = null,
    val shareMenuSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
    val onReloadVideo: () -> Unit = {},
    val onSleepTimerChange: (Int?) -> Unit = {},
    val onSetAbLoopPointA: () -> Unit = {},
    val onSetAbLoopPointB: () -> Unit = {},
    val onClearAbLoop: () -> Unit = {},
    val onFlipHorizontal: () -> Unit = {},
    val onFlipVertical: () -> Unit = {},
    val onVideoScaleChange: (Float) -> Unit = {},
    val onAudioOnlyToggle: () -> Unit = {},
    val onQualityChange: (Int) -> Unit = {},
    val onSwitchCdn: () -> Unit = {},
    val onSwitchCdnTo: (Int) -> Unit = {},
    val onProbeCdnCandidates: () -> Unit = {},
    val onPortraitFullscreen: (() -> Unit)? = null,
    val onPipClick: () -> Unit = {},
    val onSeekStart: () -> Unit = {},
    val onSeekDragStart: (Long) -> Unit = {},
    val onSeekDragUpdate: (Long) -> Unit = {},
    val onSeekDragCancel: () -> Unit = {},
    val onSeekTo: ((Long) -> Unit)? = null,
    val onChapterSeekTo: ((Long) -> Unit)? = null,
    val progressDisplayOverridePositionProvider: (() -> Long?)? = null,
    val onCodecChange: (String) -> Unit = {},
    val onSecondCodecChange: (String) -> Unit = {},
    val onAudioQualityChange: (Int) -> Unit = {},
    val onAnime4kToggle: (Boolean) -> Unit = {},
    val onVideoEnhancementAlgorithmChange: (VideoEnhancementAlgorithm) -> Unit = {},
    val onAnime4kPresetChange: (Anime4KPreset) -> Unit = {},
    val onFsrSharpnessChange: (Float) -> Unit = {},
    val onAudioLangChange: (String) -> Unit = {},
    val onSaveCover: () -> Unit = {},
    val onCaptureScreenshot: () -> Unit = {},
    val onDownloadAudio: () -> Unit = {},
    val onPlayModeClick: () -> Unit = {},
    val onPlaybackSpeedChange: ((Float) -> Unit)? = null,
    val onShowEndDrawer: (Int) -> Unit = {},
    val onDismissEndDrawer: () -> Unit = {},
    val onToggleFollow: () -> Unit = {},
    val onToggleLike: () -> Unit = {},
    val onDislike: () -> Unit = {},
    val onNotInterested: (() -> Unit)? = null,
    val onCoin: () -> Unit = {},
    val onToggleFavorite: () -> Unit = {},
    val onDrawerVideoClick: (String, android.os.Bundle?) -> Unit = { _, _ -> },
    val onPageSelect: (Int) -> Unit = {},
    val onPageStep: ((index: Int, forward: Boolean) -> Unit)? = null,
    val onExternalPlaylistClick: () -> Unit = {},
    val onShowDanmakuPool: (() -> Unit)? = null,
    val menuActions: PiliPlayerMenuActions = PiliPlayerMenuActions(),
    val onTripleAction: () -> Unit = {},
    val onQuickFavorite: () -> Unit = {},
    val onFloatingPanelVisibilityChange: (Boolean) -> Unit = {},
    val onMoreMenuRequestConsumed: () -> Unit = {},
    val moreMenuSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
    val onEnterCleanScreen: (() -> Unit)? = null,
    val onTogglePortraitSingleTapAction: (() -> Unit)? = null,
    val onOpenVideoDetails: (() -> Unit)? = null,
    val onOpenAuthorPreview: (() -> Unit)? = null,
    val onOpenLiveRoom: ((String) -> Unit)? = null,
)
