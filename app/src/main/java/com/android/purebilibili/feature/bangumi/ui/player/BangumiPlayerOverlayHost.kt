package com.android.purebilibili.feature.bangumi.ui.player

import com.android.purebilibili.feature.video.ui.overlay.rememberPlayerQualityOptions
import androidx.compose.runtime.Composable
import android.os.SystemClock
import com.android.purebilibili.core.player.SeekTickHapticPolicy
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.DanmakuSettings
import com.android.purebilibili.core.store.resolveDanmakuSettingsScope
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.feature.bangumi.BangumiOverlayUnsupportedAction
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.VideoshotData
import com.android.purebilibili.feature.bangumi.resolveBangumiQuickSeekTargetPosition
import com.android.purebilibili.feature.video.ui.overlay.PlayerQuickSeekForwardButton
import com.android.purebilibili.feature.bangumi.resolveBangumiOverlayQualityLabel
import com.android.purebilibili.feature.bangumi.resolveBangumiOverlayShareTitle
import com.android.purebilibili.feature.bangumi.resolveBangumiOverlaySwitchableQualityIds
import com.android.purebilibili.feature.bangumi.resolveBangumiUnsupportedOverlayActionMessage
import com.android.purebilibili.feature.bangumi.shouldShowBangumiOverlayDislikeAction
import com.android.purebilibili.core.util.ShareUtils
import com.android.purebilibili.feature.anime4k.Anime4KBypassReason
import com.android.purebilibili.plugin.sdk.Anime4KPreset
import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.overlay.PlaybackDebugInfo
import com.android.purebilibili.feature.video.ui.overlay.VideoPlayerOverlay
import com.android.purebilibili.feature.video.ui.overlay.VideoPlayerOverlayState
import com.android.purebilibili.feature.video.ui.overlay.VideoPlayerOverlayActions
import com.android.purebilibili.feature.video.ui.overlay.observeVideoPlayerProgress
import com.android.purebilibili.feature.video.ui.overlay.rememberPlayerProgressSamplingActive
import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.playback.session.PlaybackSeekSessionState
import com.android.purebilibili.feature.video.playback.session.cancelPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.commitPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.shouldUsePlaybackSeekSessionPosition
import com.android.purebilibili.feature.video.playback.session.startPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.syncPlaybackSeekSession
import com.android.purebilibili.feature.video.playback.session.updatePlaybackSeekInteraction
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.R

@Composable
internal fun BangumiPlayerOverlayHost(
    viewportWidthDp: Int,
    player: ExoPlayer,
    danmakuManager: DanmakuManager,
    features: BangumiPlayerFeatures,
    seasonId: Long,
    epId: Long,
    title: String,
    subtitle: String,
    bvid: String,
    aid: Long,
    cid: Long,
    videoshotData: VideoshotData?,
    coverUrl: String,
    currentVideoUrl: String,
    currentAudioUrl: String,
    debugInfo: PlaybackDebugInfo,
    isVisible: Boolean,
    onToggleVisible: () -> Unit,
    isFullscreen: Boolean,
    isScreenLocked: Boolean,
    onLockToggle: () -> Unit,
    currentQuality: Int,
    acceptQuality: List<Int>,
    acceptDescription: List<String>,
    isLoggedIn: Boolean,
    isVip: Boolean,
    onQualityChange: (Int) -> Unit,
    requestedAudioQuality: Int,
    selectedAudioQuality: Int,
    availableAudioQualities: List<AudioQualityOption>,
    onAudioQualityChange: (Int) -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    danmakuEnabled: Boolean,
    onDanmakuToggle: () -> Unit,
    danmakuOpacity: Float,
    danmakuFontScale: Float,
    danmakuSpeed: Float,
    danmakuDisplayArea: Float,
    danmakuMergeDuplicates: Boolean,
    danmakuDuplicateMergeWindowMs: Int,
    danmakuDuplicateMergeCountThreshold: Int,
    onDanmakuOpacityChange: (Float) -> Unit,
    onDanmakuFontScaleChange: (Float) -> Unit,
    onDanmakuSpeedChange: (Float) -> Unit,
    onDanmakuDisplayAreaChange: (Float) -> Unit,
    onDanmakuMergeDuplicatesChange: (Boolean) -> Unit,
    onDanmakuDuplicateMergeWindowMsChange: (Int) -> Unit,
    onDanmakuDuplicateMergeCountThresholdChange: (Int) -> Unit,
    currentAspectRatio: VideoAspectRatio,
    onAspectRatioChange: (VideoAspectRatio) -> Unit,
    pages: List<Page>,
    currentPageIndex: Int,
    onPageSelect: (Int) -> Unit,
    onPageStep: (Int, Boolean) -> Unit,
    isLiked: Boolean,
    likeStatusKnown: Boolean,
    coinCount: Int,
    onToggleLike: () -> Unit,
    onCoin: () -> Unit,
    onCaptureScreenshot: () -> Unit,
    onReloadVideo: () -> Unit,
    anime4kEnabled: Boolean,
    anime4kAvailable: Boolean,
    anime4kBypassReason: Anime4KBypassReason,
    videoEnhancementAlgorithm: VideoEnhancementAlgorithm,
    anime4kPreset: Anime4KPreset,
    fsrSharpness: Float,
    onAnime4kToggle: (Boolean) -> Unit,
    onVideoEnhancementAlgorithmChange: (VideoEnhancementAlgorithm) -> Unit,
    onAnime4kPresetChange: (Anime4KPreset) -> Unit,
    onFsrSharpnessChange: (Float) -> Unit,
    onShowMessage: (String) -> Unit,
    gestureSeekPositionProvider: () -> Long? = { null },
) {
    var pendingContentShare by androidx.compose.runtime.remember(epId) {
        androidx.compose.runtime.mutableStateOf<com.android.purebilibili.feature.share.ContentSharePayload?>(null)
    }
    pendingContentShare?.let { payload ->
        com.android.purebilibili.feature.share.ContentShareSheet(payload, onDismiss = { pendingContentShare = null })
    }
    val context = LocalContext.current
    val seekHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK)
    val seekAdaptiveTickHaptic = com.android.purebilibili.core.ui.rememberVelocityAdaptiveTickHaptic(
        scene = com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK,
        pattern = com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_TICK,
        minIntervalMs = com.android.purebilibili.feature.video.ui.overlay.SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS,
        crispIntervalMs = com.android.purebilibili.feature.video.ui.overlay.SEEK_ADAPTIVE_TICK_CRISP_INTERVAL_MS,
    )
    val seekHaptics = remember(player, epId, bvid, cid) {
        SeekTickHapticPolicy(
            minIntervalMs = com.android.purebilibili.feature.video.ui.overlay.SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS,
        )
    }
    val settingsScope = rememberCoroutineScope()
    val danmakuSettingsScope = resolveDanmakuSettingsScope(isFullscreen)
    val settings by SettingsManager.getDanmakuSettings(context, danmakuSettingsScope)
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
                .getCachedDanmakuSettings(danmakuSettingsScope)
                ?: DanmakuSettings()
        )
    val currentQualityLabel = resolveBangumiOverlayQualityLabel(
        currentQuality = currentQuality,
        acceptQuality = acceptQuality,
        acceptDescription = acceptDescription
    )
    val switchableQualityIds = remember(acceptQuality) { resolveBangumiOverlaySwitchableQualityIds(acceptQuality) }
    // 拖动与待落地进度绑定当前剧集，玻璃和原生控制栏共用同一会话。
    var seekSession by remember(player, epId, bvid, cid) {
        mutableStateOf(PlaybackSeekSessionState())
    }
    val samplingActive = rememberPlayerProgressSamplingActive()
    val seekNeedsSync = seekSession.isSliderMoving || seekSession.pendingSeekPositionMs != null
    LaunchedEffect(player, epId, bvid, cid, samplingActive, seekNeedsSync) {
        if (!samplingActive || !seekNeedsSync) return@LaunchedEffect
        observeVideoPlayerProgress(
            player = player,
            videoDuration = 0L,
            pollingIntervalMs = 100L,
            pollWhilePaused = true,
        ) { progress ->
            seekSession = syncPlaybackSeekSession(
                state = seekSession,
                playbackPositionMs = progress.current,
                hasPlaybackResumedAfterPendingSeek = player.isPlaying || !player.playWhenReady,
                playbackEnded = player.playbackState == Player.STATE_ENDED,
            )
        }
    }

    val commitSeek: (Long) -> Unit = { position ->
        seekHaptics.finish()
        val result = commitPlaybackSeekInteraction(
            state = seekSession.copy(playbackPositionMs = player.currentPosition),
            player = player,
            positionMs = position,
        )
        seekSession = result.state
        seekPlayerFromUserAction(
            player = player,
            positionMs = result.committedPositionMs,
            shouldResumePlaybackOverride = result.shouldResumePlayback,
        )
        danmakuManager.seekTo(result.committedPositionMs)
    }

    val bangumiSubtitleState = com.android.purebilibili.feature.video.ui.overlay.rememberPlayerOverlaySubtitleState(
        controlState = features.subtitle.controls,
    )
    val bangumiPlaylistState = com.android.purebilibili.feature.video.ui.overlay.rememberPlayerOverlayPlaylistState(
        pages = pages,
        currentPageIndex = currentPageIndex,
    )
    val bangumiEngagementState = com.android.purebilibili.feature.video.ui.overlay.PlayerOverlayEngagementState(
        isLoggedIn = isLoggedIn,
        isVip = isVip,
        isLiked = isLiked,
        likeStatusKnown = likeStatusKnown,
        isCoined = coinCount > 0,
        coinCount = coinCount,
        showDislikeAction = shouldShowBangumiOverlayDislikeAction(),
    )
    val bangumiMediaMetaState = com.android.purebilibili.feature.video.ui.overlay.rememberPlayerOverlayMediaMetaState(
        currentAudioQuality = requestedAudioQuality,
        selectedAudioQuality = selectedAudioQuality,
        availableAudioQualities = availableAudioQualities,
        videoshotData = videoshotData,
    )

    VideoPlayerOverlay(
        state = VideoPlayerOverlayState(
            viewportWidthDpOverride = viewportWidthDp,
            player = player,
            title = title,
            isVisible = isVisible,
            isFullscreen = isFullscreen,
            currentQualityLabel = currentQualityLabel,
            qualityOptions = rememberPlayerQualityOptions(
                acceptDescription,
                acceptQuality, switchableQualityIds,
            ),
            subtitleState = bangumiSubtitleState,
            playlistState = bangumiPlaylistState,
            engagementState = bangumiEngagementState,
            mediaMetaState = bangumiMediaMetaState,
            bvid = bvid,
            cid = cid,
            isSeekScrubbing = seekSession.isSliderMoving,
            videoOwnerName = title,
            videoSharePlayCountText = "",
            videoDuration = player.duration.coerceAtLeast(0L),
            videoTitle = subtitle.ifBlank { title },
            currentAid = aid,
            currentEpId = epId,
            currentQuality = currentQuality,
            currentVideoUrl = currentVideoUrl,
            currentAudioUrl = currentAudioUrl,
            debugInfo = debugInfo,
            isScreenLocked = isScreenLocked,
            danmakuEnabled = danmakuEnabled,
            danmakuOpacity = danmakuOpacity,
            danmakuFontScale = danmakuFontScale,
            danmakuSpeed = danmakuSpeed,
            danmakuDisplayArea = danmakuDisplayArea,
            danmakuFontWeight = settings.fontWeight,
            danmakuStrokeWidth = settings.strokeWidth,
            danmakuTextColor = settings.textColor,
            danmakuLineHeight = settings.lineHeight,
            danmakuScrollDurationSeconds = settings.scrollDurationSeconds,
            danmakuStaticDurationSeconds = settings.staticDurationSeconds,
            danmakuScrollFixedVelocity = settings.scrollFixedVelocity,
            danmakuStaticToScroll = settings.staticDanmakuToScroll,
            danmakuMassiveMode = settings.massiveMode,
            danmakuAllowScroll = settings.allowScroll,
            danmakuAllowTop = settings.allowTop,
            danmakuAllowBottom = settings.allowBottom,
            danmakuAllowColorful = settings.allowColorful,
            danmakuAllowSpecial = settings.allowSpecial,
            danmakuWeightFilterLevel = settings.weightFilterLevel,
            danmakuHideInteractiveCommands = settings.hideInteractiveCommands,
            danmakuBlockRulesRaw = settings.blockRulesRaw,
            danmakuSmartOcclusion = settings.smartOcclusion,
            danmakuFullscreenPanelWidthMode = settings.fullscreenPanelWidthMode,
            portraitDanmakuDisplayAreaMode = settings.portraitDisplayAreaMode,
            danmakuSettingsScope = danmakuSettingsScope,
            danmakuMergeDuplicates = danmakuMergeDuplicates,
            danmakuDuplicateMergeWindowMs = danmakuDuplicateMergeWindowMs,
            danmakuDuplicateMergeCountThreshold = danmakuDuplicateMergeCountThreshold,
            landscapeCommentPanelVisible = features.commentVisible,
            landscapeCommentViewportAlreadyReserved = true,
            landscapeCommentPanelOnLeft = features.commentOnLeft,
            landscapeCommentCloseProgressProvider = features.commentCloseProgressProvider,
            isAudioOnly = features.isAudioOnly,
            isFlippedHorizontal = features.isFlippedHorizontal,
            isFlippedVertical = features.isFlippedVertical,
            sleepTimerMinutes = features.sleepTimerMinutes,
            abLoopState = features.abLoopState,
            danmakuTimeOffsetMs = danmakuManager.timeOffsetMs,
            currentAspectRatio = currentAspectRatio,
            coverUrl = coverUrl,
            anime4kEnabled = anime4kEnabled,
            anime4kAvailable = anime4kAvailable,
            anime4kBypassReason = anime4kBypassReason,
            videoEnhancementAlgorithm = videoEnhancementAlgorithm,
            anime4kPreset = anime4kPreset,
            fsrSharpness = fsrSharpness,
        ),
        actions = VideoPlayerOverlayActions(
            onSeekStart = danmakuManager::prepareForSeekScrub,
            onSeekDragStart = { position ->
                if (seekHaptics.start(position, player.duration, SystemClock.uptimeMillis())) {
                    seekHaptic(HapticType.LIGHT)
                }
                seekSession = startPlaybackSeekInteraction(
                    state = seekSession.copy(playbackPositionMs = player.currentPosition),
                    player = player,
                    positionMs = position,
                )
            },
            onSeekDragUpdate = { position ->
                if (seekHaptics.update(position, SystemClock.uptimeMillis())) {
                    seekAdaptiveTickHaptic()
                }
                seekSession = updatePlaybackSeekInteraction(seekSession, position)
            },
            onSeekDragCancel = {
                seekHaptics.finish()
                seekSession = cancelPlaybackSeekInteraction(seekSession)
                danmakuManager.cancelSeekScrub()
            },
            onSeekTo = commitSeek,
            progressDisplayOverridePositionProvider = {
                gestureSeekPositionProvider()
                    ?: seekSession.sliderPositionMs.takeIf { shouldUsePlaybackSeekSessionPosition(seekSession) }
            },
            onToggleVisible = onToggleVisible,
            onQualitySelected = { index ->
                acceptQuality.getOrNull(index)?.let(onQualityChange)
            },
            onBack = onBack,
            onHomeClick = onBack,
            onToggleFullscreen = onToggleFullscreen,
            onAudioQualityChange = onAudioQualityChange,
            onPlaybackSpeedChange = onPlaybackSpeedChange,
            onLockToggle = onLockToggle,
            onDanmakuToggle = onDanmakuToggle,
            onDanmakuInputClick = features.onDanmakuInputClick,
            onLandscapeCommentClick = features.onCommentClick,
            onSleepTimerChange = features.onSleepTimerChange,
            onSetAbLoopPointA = features.onSetAbLoopPointA,
            onSetAbLoopPointB = features.onSetAbLoopPointB,
            onClearAbLoop = features.onClearAbLoop,
            onDanmakuOpacityChange = onDanmakuOpacityChange,
            onDanmakuFontScaleChange = onDanmakuFontScaleChange,
            onDanmakuSpeedChange = onDanmakuSpeedChange,
            onDanmakuTimeOffsetMsChange = { offsetMs -> danmakuManager.updateTimeOffsetMs(offsetMs) },
            onExportDanmaku = { format ->
                val (exportCid, items) = danmakuManager.snapshotExportableDanmaku()
                if (items.isEmpty()) {
                    onShowMessage(context.getString(R.string.w12_pgm_no_exportable_dm))
                } else {
                    val exportTitle = resolveBangumiOverlayShareTitle(title = title, subtitle = subtitle).ifBlank { "bangumi_$epId" }
                    settingsScope.launch {
                        val content = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                            when (format) {
                                com.android.purebilibili.feature.video.danmaku.DanmakuExportFormat.XML ->
                                    com.android.purebilibili.feature.video.danmaku.encodeDanmakuToBilibiliXml(exportCid, items)
                                com.android.purebilibili.feature.video.danmaku.DanmakuExportFormat.ASS ->
                                    com.android.purebilibili.feature.video.danmaku.encodeDanmakuToAss(exportTitle, items)
                            }
                        }
                        com.android.purebilibili.feature.video.danmaku.exportDanmakuToDownloads(
                            context = context,
                            fileNameBase = "${exportTitle}_ep${epId}",
                            format = format,
                            content = content,
                        ).onSuccess { path ->
                            onShowMessage(context.getString(R.string.w12_pgm_exported_dm_fmt, items.size, path))
                        }.onFailure { error ->
                            onShowMessage(context.getString(R.string.w12_pgm_export_dm_failed_fmt, error.message ?: context.getString(R.string.w12_unknown_error)))
                        }
                    }
                }
            },
            onDanmakuDisplayAreaChange = onDanmakuDisplayAreaChange,
            onDanmakuFontWeightChange = { value -> settingsScope.launch { SettingsManager.setDanmakuFontWeight(context, value, danmakuSettingsScope) } },
            onDanmakuStrokeWidthChange = { value -> settingsScope.launch { SettingsManager.setDanmakuStrokeWidth(context, value, danmakuSettingsScope) } },
            onDanmakuTextColorChange = { value -> settingsScope.launch { SettingsManager.setDanmakuTextColor(context, value, danmakuSettingsScope) } },
            onDanmakuLineHeightChange = { value -> settingsScope.launch { SettingsManager.setDanmakuLineHeight(context, value, danmakuSettingsScope) } },
            onDanmakuScrollDurationSecondsChange = { value -> settingsScope.launch { SettingsManager.setDanmakuScrollDurationSeconds(context, value, danmakuSettingsScope) } },
            onDanmakuStaticDurationSecondsChange = { value -> settingsScope.launch { SettingsManager.setDanmakuStaticDurationSeconds(context, value, danmakuSettingsScope) } },
            onDanmakuScrollFixedVelocityChange = { value -> settingsScope.launch { SettingsManager.setDanmakuScrollFixedVelocity(context, value, danmakuSettingsScope) } },
            onDanmakuStaticToScrollChange = { value -> settingsScope.launch { SettingsManager.setDanmakuStaticToScroll(context, value, danmakuSettingsScope) } },
            onDanmakuMassiveModeChange = { value -> settingsScope.launch { SettingsManager.setDanmakuMassiveMode(context, value, danmakuSettingsScope) } },
            onDanmakuAllowScrollChange = { value -> settingsScope.launch { SettingsManager.setDanmakuAllowScroll(context, value, danmakuSettingsScope) } },
            onDanmakuAllowTopChange = { value -> settingsScope.launch { SettingsManager.setDanmakuAllowTop(context, value, danmakuSettingsScope) } },
            onDanmakuAllowBottomChange = { value -> settingsScope.launch { SettingsManager.setDanmakuAllowBottom(context, value, danmakuSettingsScope) } },
            onDanmakuAllowColorfulChange = { value -> settingsScope.launch { SettingsManager.setDanmakuAllowColorful(context, value, danmakuSettingsScope) } },
            onDanmakuAllowSpecialChange = { value -> settingsScope.launch { SettingsManager.setDanmakuAllowSpecial(context, value, danmakuSettingsScope) } },
            onDanmakuWeightFilterLevelChange = { value ->
                danmakuManager.weightFilterLevel = value
                settingsScope.launch { SettingsManager.setDanmakuWeightFilterLevel(context, value) }
            },
            onDanmakuHideInteractiveCommandsChange = { value -> settingsScope.launch { SettingsManager.setDanmakuHideInteractiveCommands(context, value) } },
            onDanmakuBlockRulesRawChange = { value -> settingsScope.launch { SettingsManager.setDanmakuBlockRulesRaw(context, value, danmakuSettingsScope) } },
            onDanmakuSmartOcclusionChange = { value -> settingsScope.launch { SettingsManager.setDanmakuSmartOcclusion(context, value) } },
            onDanmakuFullscreenPanelWidthModeChange = { value -> settingsScope.launch { SettingsManager.setDanmakuFullscreenPanelWidthMode(context, value) } },
            onPortraitDanmakuDisplayAreaModeChange = { value -> settingsScope.launch { SettingsManager.setPortraitDanmakuDisplayAreaMode(context, value) } },
            onDoubleTapLike = { if (!isLiked) onToggleLike() },
            onDanmakuMergeDuplicatesChange = onDanmakuMergeDuplicatesChange,
            onDanmakuDuplicateMergeWindowMsChange = onDanmakuDuplicateMergeWindowMsChange,
            onDanmakuDuplicateMergeCountThresholdChange = onDanmakuDuplicateMergeCountThresholdChange,
            subtitleControlCallbacks = features.subtitle.callbacks,
            onAspectRatioChange = onAspectRatioChange,
            onShare = {
                if (epId <= 0L) {
                    onShowMessage(context.getString(R.string.w12_pgm_ep_share_unavailable))
                } else if (features.shareSeasonType == 10) {
                    val shareTitle = resolveBangumiOverlayShareTitle(title = title, subtitle = subtitle)
                    try {
                        context.startActivity(android.content.Intent.createChooser(
                            android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, "$shareTitle\nhttps://www.bilibili.com/cheese/play/ep$epId")
                            }, context.getString(R.string.w12_pgm_share_course)
                        ))
                    } catch (_: Exception) {
                        onShowMessage(context.getString(R.string.w12_pgm_share_sheet_unavailable))
                    }
                } else {
                    pendingContentShare = com.android.purebilibili.feature.share.buildBangumiContentSharePayload(
                        epId = epId,
                        title = resolveBangumiOverlayShareTitle(title = title, subtitle = subtitle),
                        cover = coverUrl,
                        seasonType = features.shareSeasonType,
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        aid = aid,
                    )
                }
            },
            onReloadVideo = onReloadVideo,
            onAnime4kToggle = onAnime4kToggle,
            onVideoEnhancementAlgorithmChange = onVideoEnhancementAlgorithmChange,
            onAnime4kPresetChange = onAnime4kPresetChange,
            onFsrSharpnessChange = onFsrSharpnessChange,
            onQualityChange = onQualityChange,
            onPipClick = features.onPipClick,
            onCaptureScreenshot = onCaptureScreenshot,
            onAudioOnlyToggle = features.onAudioOnlyToggle,
            onFlipHorizontal = features.onFlipHorizontal,
            onFlipVertical = features.onFlipVertical,
            onSaveCover = features.onSaveCover,
            onDownloadAudio = features.onDownloadAudio,
            onPageSelect = onPageSelect,
            onPageStep = onPageStep,
            onToggleLike = onToggleLike,
            onDislike = {
                onShowMessage(
                    resolveBangumiUnsupportedOverlayActionMessage(
                        BangumiOverlayUnsupportedAction.DISLIKE
                    )
                )
            },
            onCoin = onCoin,
        ),
        topBarExtraActions = if (isFullscreen && !features.isAudioOnly && !features.isInPipMode) {
            {
                PlayerQuickSeekForwardButton(onClick = {
                    resolveBangumiQuickSeekTargetPosition(player.currentPosition, player.duration)?.let(commitSeek)
                })
            }
        } else null,
    )
}
