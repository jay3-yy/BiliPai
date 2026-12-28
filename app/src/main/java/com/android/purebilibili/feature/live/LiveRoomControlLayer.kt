package com.android.purebilibili.feature.live

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.components.AppGlassMenuSource
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.feature.live.components.LivePlayerControls
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.section.PlayerPageBackdropCapture
import kotlinx.coroutines.launch

@Stable
internal class LiveRoomControlState(
    savedScale: MutableState<Float>,
    savedInteraction: MutableState<Boolean>,
) {
    var visible by mutableStateOf(true)
    var backdropRequired by mutableStateOf(true)
    var interactionRequested by savedInteraction
    var locked by mutableStateOf(false)
    var danmakuInteractive by mutableStateOf(true)
    var captureTap by mutableStateOf<((Offset) -> com.android.purebilibili.danmaku.engine.DanmakuClickCapture?)?>(null)
    var aspectRatio by mutableStateOf(VideoAspectRatio.FIT)
    var scale by savedScale
        private set
    var translation by mutableStateOf(Offset.Zero)
        private set

    fun zoom(factor: Float) {
        val next = (scale * factor).coerceIn(0.5f, 3f)
        val returning = (scale > 1f && next <= scale) || (scale < 1f && next >= scale)
        scale = if (returning && kotlin.math.abs(next - 1f) < 0.04f) 1f else next
        if (scale <= 1f) translation = Offset.Zero
    }

    fun pan(delta: Offset, size: IntSize) {
        val extra = (scale - 1f).coerceAtLeast(0f) / 2f
        val next = translation + delta
        translation = Offset(
            next.x.coerceIn(-size.width * extra, size.width * extra),
            next.y.coerceIn(-size.height * extra, size.height * extra),
        )
    }

    fun resetZoom() {
        scale = 1f
        translation = Offset.Zero
    }
}

@Composable
internal fun rememberLiveRoomControlState(roomId: String, siteId: String): LiveRoomControlState {
    val scale = rememberSaveable(roomId, siteId) { mutableFloatStateOf(1f) }
    val interaction = rememberSaveable(roomId, siteId) { mutableStateOf(false) }
    return remember(roomId, siteId) { LiveRoomControlState(scale, interaction) }
}

@OptIn(UnstableApi::class)
@Composable
internal fun BoxScope.LiveRoomPlayerControls(
    controls: LiveRoomControlState,
    panels: LiveRoomPanels,
    viewModel: LivePlayerViewModel,
    exoPlayer: ExoPlayer,
    mediaKey: String,
    successState: LivePlayerState.Success?,
    livePlayerBackdrop: PlayerPageBackdropCapture,
    livePageGlassSupported: Boolean,
    playback: LivePlaybackSignals,
    isFullscreen: Boolean,
    fullscreenRequested: Boolean,
    liveLayoutMode: LiveRoomLayoutMode,
    liveRoomTitle: String,
    hostName: String,
    durationClock: State<Long>,
    currentQualityDesc: String,
    liveDanmakuSettingsSource: AppGlassMenuSource,
    liveInteractionWindowSource: AppGlassMenuSource,
    landscapeInteractionAvailable: Boolean,
    landscapeInteractionVisible: Boolean,
    switchingAudioOnly: Boolean,
    backgroundSession: com.android.purebilibili.feature.video.player.PlayerBackgroundPlaybackSession,
    showLiveFeedback: (String) -> Unit,
    roomScope: kotlinx.coroutines.CoroutineScope,
    showLivePipButton: Boolean,
    canEnterLivePip: Boolean,
    showFollowButton: Boolean,
    isFollowing: Boolean,
    onToggleFollow: () -> Unit,
    onOpenMoreRooms: (() -> Unit)?,
    shareLiveUrl: () -> Unit,
    toggleFullscreen: () -> Unit,
    exitLiveRoom: () -> Unit,
    toggleLiveDanmaku: () -> Unit,
    openBlockSettings: () -> Unit,
    openDanmakuInput: () -> Unit,
    enterLivePip: () -> Unit,
    captureLiveScreenshot: () -> Unit,
) {
    val context = LocalContext.current
    val savedBackgroundPlaybackEnabled by remember(context) { SettingsManager.effectiveBackgroundPlayback(context) }
        .collectAsStateWithLifecycle(initialValue = remember(context) { !SettingsManager.getStopPlaybackOnExitSync(context) && SettingsManager.getBackgroundPlaybackEnabledSync(context) })
    val selectedBackground by backgroundSession.selection.collectAsStateWithLifecycle()
    val backgroundPlaybackEnabled = selectedBackground ?: savedBackgroundPlaybackEnabled
    val roomInfo = successState?.roomInfo ?: RoomInfo()
    val fullscreenGestureReverse by remember(context) {
        SettingsManager.getFullscreenGestureReverse(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val slideVolumeBrightnessEnabled by remember(context) {
        SettingsManager.getSlideVolumeBrightnessEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    CompositionLocalProvider(
        com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop provides
            livePlayerBackdrop.readyBackdrop,
    ) {
        LivePlayerControls(
            glassEnabled = livePageGlassSupported,
            onControlsVisibilityChange = { controls.visible = it },
            onControlMenuChange = { panels.controlMenuOpen = it },
            onBackdropRequiredChange = { controls.backdropRequired = it },
            gestureGlassVisible = livePlayerBackdrop.gestureGlassVisible,
            isPlaying = playback.playWhenReady,
            isFullscreen = isFullscreen,
            gesturePolicy = LivePlayerGesturePolicy.Shared,
            fullscreenRequested = fullscreenRequested,
            fullscreenGestureReverse = fullscreenGestureReverse,
            slideVolumeBrightnessEnabled = slideVolumeBrightnessEnabled,
            captureDanmakuTap = { controls.captureTap?.invoke(it) },
            onDanmakuInteractionEnabledChange = { controls.danmakuInteractive = it },
            showTopBar = shouldShowLivePlayerControlsTopBar(
                layoutMode = liveLayoutMode,
                isFullscreen = isFullscreen
            ),
            showBackButton = shouldShowLivePlayerBackInTopBar(
                layoutMode = liveLayoutMode,
                isFullscreen = isFullscreen,
            ),
            showFollowButton = showFollowButton,
            isFollowing = isFollowing,
            onToggleFollow = onToggleFollow,
            title = liveRoomTitle,
            subtitleContent = {
                LiveControlsSubtitle(viewModel, roomInfo, hostName, durationClock)
            },
            onOpenRank = {
                panels.contributionRankInitialType = com.android.purebilibili.data.repository.LiveContributionRankType.ONLINE
                panels.showContributionRankSheet = true
            },
            onOpenMoreRooms = onOpenMoreRooms,
            onShareRoom = if (isFullscreen) shareLiveUrl else null,
            onPlayPause = {
                if (exoPlayer.playWhenReady) exoPlayer.pause() else exoPlayer.play()
            },
            onToggleFullscreen = { toggleFullscreen() },
            onBack = {
                when {
                    landscapeInteractionVisible -> controls.interactionRequested = false
                    fullscreenRequested -> toggleFullscreen()
                    else -> exitLiveRoom()
                }
            },
            // 弹幕开关
            isDanmakuEnabled = successState?.isDanmakuEnabled ?: true,
            onToggleDanmaku = { toggleLiveDanmaku() },
            onOpenDanmakuSettings = { panels.showDanmakuSettingsDialog = true },
            danmakuSettingsSource = liveDanmakuSettingsSource,
            danmakuSettingsVisible = panels.showDanmakuSettingsDialog,
            onOpenBlockSettings = openBlockSettings,
            // [新增] 刷新
            onRefresh = { viewModel.retry() },
            isAudioOnly = successState?.isAudioOnly ?: false,
            switchingAudioOnly = switchingAudioOnly,
            onToggleAudioOnly = { viewModel.toggleAudioOnly() },
            isBackgroundPlaybackEnabled = backgroundPlaybackEnabled,
            onToggleBackgroundPlayback = {
                val enabled = !backgroundSession.effective(savedBackgroundPlaybackEnabled)
                backgroundSession.select(enabled)
                roomScope.launch { backgroundSession.saveIfRemembered(context, enabled) }
                showLiveFeedback(context.getString(if (enabled) R.string.sm_live_bg_play_on else R.string.sm_live_bg_play_off))
            },
            onOpenShutdownTimer = { panels.showShutdownTimerDialog = true },
            onOpenPlayerInfo = { panels.showPlayerInfoDialog = true },
            onOpenVolume = { panels.showVolumeDialog = true },
            onOpenPlaybackPreferences = { panels.showPlaybackPreferences = true },
            onOpenSend = { openDanmakuInput() },
            showInteractionToggle = landscapeInteractionAvailable,
            interactionWindowVisible = landscapeInteractionVisible,
            interactionWindowSource = liveInteractionWindowSource,
            onToggleInteractionWindow = { controls.interactionRequested = !controls.interactionRequested },
            videoFitDesc = localizedVideoAspectRatioLabel(controls.aspectRatio),
            videoFitOptions = remember(controls.aspectRatio) {
                listOf(VideoAspectRatio.STRETCH, VideoAspectRatio.FIT, VideoAspectRatio.FILL,
                    VideoAspectRatio.FIT_WIDTH, VideoAspectRatio.FIT_HEIGHT, VideoAspectRatio.ORIGINAL,
                    VideoAspectRatio.SCALE_DOWN, VideoAspectRatio.RATIO_4_3, VideoAspectRatio.RATIO_16_9).map { mode ->
                    AppWindowAction(mode.displayName, selected = mode == controls.aspectRatio,
                        onClick = { controls.aspectRatio = mode })
                }
            },
            currentQualityDesc = currentQualityDesc,
            qualityOptions = remember(successState?.qualityList, successState?.currentQuality) {
                successState?.qualityList.orEmpty().map { quality ->
                    AppWindowAction(quality.desc, selected = quality.qn == successState?.currentQuality,
                        onClick = { viewModel.changeQuality(quality.qn) })
                }
            },
            onSourceClick = { panels.showStreamSourceSheet = true },
            videoScale = { controls.scale },
            onScale = controls::zoom,
            onPan = controls::pan,
            onResetScale = controls::resetZoom,
            showPipButton = showLivePipButton,
            canEnterPip = canEnterLivePip,
            onEnterPip = { enterLivePip() },
            showLockButton = isFullscreen,
            externalLocked = controls.locked,
            onLockedChange = { controls.locked = it },
            onCaptureScreenshot = { captureLiveScreenshot() },
            applyTopSystemBarPadding = shouldApplyLiveTopControlSystemInsets(
                layoutMode = liveLayoutMode,
                isFullscreen = isFullscreen
            ),
            applyBottomSystemBarPadding = shouldApplyLiveBottomControlSystemInsets(
                layoutMode = liveLayoutMode,
                isFullscreen = isFullscreen,
                hasReservedBottomOverlay = !isFullscreen && liveLayoutMode == LiveRoomLayoutMode.PortraitVerticalOverlay,
            ),
            bottomControlsBottomPadding = resolveLiveControlsBottomPaddingDp(
                layoutMode = liveLayoutMode,
                isFullscreen = isFullscreen,
            ).dp,
        )
        if (successState != null && !successState.isAudioOnly) {
            val liveQualityIds = remember(successState.qualityList) {
                successState.qualityList.map { it.qn }
            }
            val liveQualityLabels = remember(successState.qualityList) {
                successState.qualityList.map { it.desc }
            }
            com.android.purebilibili.feature.video.ui.overlay.WeakNetworkDegradeOverlayHost(
                player = exoPlayer,
                mediaKey = mediaKey,
                currentQuality = successState.currentQuality,
                qualityIds = liveQualityIds,
                qualityLabels = liveQualityLabels,
                onSelectLowerQuality = { target -> viewModel.changeQuality(target.qualityId) },
                secondaryActionLabel = stringResource(R.string.sm_live_switch_route),
                onSecondaryAction = { panels.showStreamSourceSheet = true },
                useGlass = livePageGlassSupported,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .then(
                        if (!isFullscreen && liveLayoutMode == LiveRoomLayoutMode.PortraitVerticalOverlay) {
                            Modifier.statusBarsPadding()
                        } else Modifier
                    )
                    .padding(
                        top = if (isFullscreen || liveLayoutMode == LiveRoomLayoutMode.PortraitVerticalOverlay) 56.dp else 44.dp,
                        start = 12.dp,
                        end = 12.dp,
                    ),
            )
        }
    }
}
