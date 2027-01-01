@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.ui.section

import com.android.purebilibili.feature.video.viewmodel.SponsorContributionPhase
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.feature.video.viewmodel.SponsorContributionEditorAction
import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.provider.Settings
import android.view.Surface
import android.view.View
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.PlaybackParameters
import androidx.media3.ui.PlayerView
import com.android.purebilibili.R
import com.android.purebilibili.core.input.gamepad.GamepadControlEngine
import com.android.purebilibili.core.input.gamepad.GamepadPlayerAction
import com.android.purebilibili.core.input.gamepad.GamepadScene
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed
import com.android.purebilibili.core.ui.adaptive.CustomShortcutOverrides
import com.android.purebilibili.feature.video.playback.policy.VideoHdrPresentationState
import com.android.purebilibili.feature.video.playback.policy.createDanmakuBrightnessRenderEffect
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.IdUtils
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.toUserFriendlyMessage
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.repository.DanmakuRepository
import com.android.purebilibili.data.repository.DynamicVoteRepository
import com.android.purebilibili.feature.anime4k.gl.Anime4KDisplayScaleMode
import com.android.purebilibili.feature.anime4k.gl.Anime4KGLSurfaceView
import com.android.purebilibili.feature.audio.player.SleepTimerFinishedEvent
import com.android.purebilibili.feature.video.danmaku.CommandDanmakuItem
import com.android.purebilibili.feature.video.ambient.LocalAmbientPresentation
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.danmaku.VoteDanmakuKind
import com.android.purebilibili.feature.video.danmaku.rememberPlayerDanmakuTargetFrameRateHz
import com.android.purebilibili.feature.video.danmaku.resolveHotDanmakuSlotHeightPx
import com.android.purebilibili.feature.video.danmaku.shouldUseIndependentDanmakuSurface
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.PlayerKeyAction
import com.android.purebilibili.feature.video.player.calculateSeekTargetPositionMs
import com.android.purebilibili.feature.video.player.resolvePlayerKeyAction
import com.android.purebilibili.feature.video.postcard.VideoPostcardDraft
import com.android.purebilibili.feature.video.screen.TabletTheaterModeController
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.ui.components.SleepTimerGoodnightOverlay
import com.android.purebilibili.feature.video.ui.components.SponsorContributionOverlay
import com.android.purebilibili.feature.video.ui.components.SponsorMuteBanner
import com.android.purebilibili.feature.video.ui.components.SponsorSkipButton
import com.android.purebilibili.feature.video.ui.components.SponsorUndoSkipBanner
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.resolvePlayerViewportAspectRatio
import com.android.purebilibili.feature.video.ui.components.resolveVideoViewportLayout
import com.android.purebilibili.feature.video.ui.gesture.PlayerGestureInputSurface
import com.android.purebilibili.feature.video.ui.overlay.AdvancedDanmakuOverlay
import com.android.purebilibili.feature.video.ui.overlay.BasDanmakuOverlay
import com.android.purebilibili.feature.video.ui.overlay.CommandDanmakuOverlay
import com.android.purebilibili.feature.video.ui.overlay.CommandDanmakuOverlayState
import com.android.purebilibili.feature.video.ui.overlay.HotDanmakuBar
import com.android.purebilibili.feature.video.ui.overlay.hotDanmakuBarMinHeightPx
import com.android.purebilibili.feature.video.ui.overlay.resolveCommandDanmakuBottomInsetPx
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction
import com.android.purebilibili.feature.video.viewmodel.SponsorContributionUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.danmaku.parser.AdvancedDanmakuData
import com.android.purebilibili.danmaku.parser.bas.BasDanmaku
import com.android.purebilibili.plugin.sdk.Anime4KConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.AppDialogAction

/**
 * 拆出手柄/键盘事件分发、Anime4K 独立渲染面、弹幕复合层与尾部浮层宿主，
 * 降低 VideoPlayerSectionContent 单方法 DEX 指令规模以稳定落在 ART 16,384 上限内。
 */
@Composable
internal fun VideoPlayerGamepadControllerEffect(
    context: Context,
    playerState: VideoPlayerState,
    danmakuManager: DanmakuManager,
    audioManager: AudioManager,
    settingsScope: CoroutineScope,
    uiState: VideoPlaybackUiState,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    isScreenLocked: Boolean,
    likeStatusKnown: Boolean,
    currentAudioQuality: Int,
    getActivity: () -> Activity?,
    onShowControls: () -> Unit,
    onToggleControls: () -> Unit,
    onToggleScreenLock: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleLike: () -> Unit,
    onTriple: () -> Unit,
    onPageSelect: (Int) -> Unit,
    showPlayerFeedback: (String) -> Unit,
) {
    val gamepadSceneToken = remember { Any() }
    var gamepadSavedSpeedParams by remember { mutableStateOf<PlaybackParameters?>(null) }
    val latestGamepadUiState by rememberUpdatedState(uiState)
    val latestGamepadInPip by rememberUpdatedState(isInPipMode)
    val latestGamepadLocked by rememberUpdatedState(isScreenLocked)
    val latestGamepadToggleFullscreen by rememberUpdatedState(onToggleFullscreen)
    val latestGamepadToggleLike by rememberUpdatedState(onToggleLike)
    val latestGamepadTriple by rememberUpdatedState(onTriple)
    val latestGamepadLikeKnown by rememberUpdatedState(likeStatusKnown)
    val latestGamepadPageSelect by rememberUpdatedState(onPageSelect)
    val latestGamepadAudioQuality by rememberUpdatedState(currentAudioQuality)
    val latestShowControls by rememberUpdatedState(onShowControls)
    val latestToggleControls by rememberUpdatedState(onToggleControls)
    val latestToggleScreenLock by rememberUpdatedState(onToggleScreenLock)
    val latestShowFeedback by rememberUpdatedState(showPlayerFeedback)

    DisposableEffect(gamepadSceneToken, isFullscreen, isInPipMode) {
        if (!isInPipMode) {
            GamepadControlEngine.registerScene(
                token = gamepadSceneToken,
                scene = if (isFullscreen) {
                    GamepadScene.VIDEO_FULLSCREEN
                } else {
                    GamepadScene.VIDEO_DETAIL
                },
            )
        } else {
            GamepadControlEngine.unregisterScene(gamepadSceneToken)
        }
        onDispose {
            gamepadSavedSpeedParams?.let { saved ->
                playerState.player.playbackParameters = saved
                gamepadSavedSpeedParams = null
            }
            GamepadControlEngine.unregisterScene(gamepadSceneToken)
        }
    }

    LaunchedEffect(gamepadSceneToken) {
        GamepadControlEngine.playerActions.collect { action ->
            if (!GamepadControlEngine.isTopScene(gamepadSceneToken)) {
                return@collect
            }
            if (latestGamepadInPip) return@collect
            if (latestGamepadLocked && action !is GamepadPlayerAction.ToggleScreenLock) {
                return@collect
            }
            val player = playerState.player
            when (action) {
                GamepadPlayerAction.PlayPause -> {
                    togglePlayerPlaybackFromUserAction(player)
                    latestShowControls()
                }
                is GamepadPlayerAction.SeekRelative -> {
                    val target = calculateSeekTargetPositionMs(
                        currentPositionMs = player.currentPosition,
                        durationMs = player.duration,
                        action = PlayerKeyAction.SeekRelative(action.deltaMs),
                    ) ?: return@collect
                    seekPlayerFromUserAction(player, target)
                    danmakuManager.seekTo(target)
                    latestShowControls()
                }
                is GamepadPlayerAction.AdjustVolume -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        if (action.direction >= 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI,
                    )
                }
                is GamepadPlayerAction.AdjustBrightness -> {
                    val window = getActivity()?.window ?: return@collect
                    val params = window.attributes
                    val base = if (params.screenBrightness >= 0f) {
                        params.screenBrightness
                    } else {
                        com.android.purebilibili.core.util.SystemBrightnessController
                            .readSystemBrightnessFraction(context)
                    }
                    params.screenBrightness = (base + action.deltaFraction).coerceIn(0.02f, 1.0f)
                    window.attributes = params
                }
                GamepadPlayerAction.ToggleMute -> {
                    val muted = com.android.purebilibili.core.player.PlayerVolumeController.toggleMuted(player)
                    latestShowFeedback(context.getString(if (muted) R.string.w9v_mute_state_on else R.string.w9v_mute_state_off))
                }
                GamepadPlayerAction.ToggleDanmaku -> {
                    val newState = !danmakuManager.isEnabled
                    danmakuManager.isEnabled = newState
                    if (!newState) danmakuManager.clear()
                    settingsScope.launch {
                        SettingsManager.setDanmakuEnabled(context, newState)
                    }
                    latestShowFeedback(context.getString(if (newState) R.string.w10v_danmaku_is_on else R.string.w10v_danmaku_is_off))
                }
                GamepadPlayerAction.ToggleFullscreen -> {
                    latestGamepadToggleFullscreen()
                }
                GamepadPlayerAction.ToggleLike -> {
                    latestGamepadToggleLike()
                }
                GamepadPlayerAction.TripleAction -> {
                    if (latestGamepadLikeKnown) latestGamepadTriple()
                }
                GamepadPlayerAction.ToggleScreenLock -> {
                    latestToggleScreenLock()
                }
                GamepadPlayerAction.PreviousPart -> {
                    val pages = (latestGamepadUiState as? VideoPlaybackUiState.Success)?.info?.pages.orEmpty()
                    val currentCid = (latestGamepadUiState as? VideoPlaybackUiState.Success)?.info?.cid ?: 0L
                    val currentIndex = pages.indexOfFirst { it.cid == currentCid }
                    if (currentIndex > 0) {
                        latestGamepadPageSelect(currentIndex - 1)
                        latestShowFeedback(context.getString(R.string.w10v_prev_part))
                    } else {
                        latestShowFeedback(context.getString(R.string.w10v_first_part_already))
                    }
                }
                GamepadPlayerAction.NextPart -> {
                    val pages = (latestGamepadUiState as? VideoPlaybackUiState.Success)?.info?.pages.orEmpty()
                    val currentCid = (latestGamepadUiState as? VideoPlaybackUiState.Success)?.info?.cid ?: 0L
                    val currentIndex = pages.indexOfFirst { it.cid == currentCid }
                    if (currentIndex in 0 until pages.lastIndex) {
                        latestGamepadPageSelect(currentIndex + 1)
                        latestShowFeedback(context.getString(R.string.w10v_next_part))
                    } else {
                        latestShowFeedback(context.getString(R.string.w10v_last_part_already))
                    }
                }
                GamepadPlayerAction.ToggleControls -> {
                    latestToggleControls()
                }
                is GamepadPlayerAction.SpeedBoostChanged -> {
                    if (action.active) {
                        if (gamepadSavedSpeedParams == null) {
                            gamepadSavedSpeedParams = player.playbackParameters
                        }
                        player.playbackParameters = resolveSpeedSafePlaybackParameters(
                            requestedSpeed = action.speed,
                            currentAudioQuality = latestGamepadAudioQuality,
                        )
                    } else {
                        gamepadSavedSpeedParams?.let { saved ->
                            player.playbackParameters = saved
                            gamepadSavedSpeedParams = null
                        }
                    }
                }
            }
        }
    }
}

internal fun handleVideoPlayerKeyEvent(
    event: KeyEvent,
    context: Context,
    playerState: VideoPlayerState,
    danmakuManager: DanmakuManager,
    audioManager: AudioManager,
    settingsScope: CoroutineScope,
    uiState: VideoPlaybackUiState,
    isFullscreen: Boolean,
    isScreenLocked: Boolean,
    isInPipMode: Boolean,
    danmakuComposerVisible: Boolean,
    keyboardShortcutOverrides: CustomShortcutOverrides,
    theaterModeController: TabletTheaterModeController?,
    likeStatusKnown: Boolean,
    playerViewRef: PlayerView?,
    videoSizeState: Pair<Int, Int>,
    onShowControls: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleLike: () -> Unit,
    onCoin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTriple: () -> Unit,
    onToggleScreenLock: () -> Unit,
    onPageSelect: (Int) -> Unit,
    onApplyPlaybackSpeed: (Float) -> Unit,
    captureScreenshot: (PlayerView, Int, Int, String) -> Unit,
    showPlayerFeedback: (String) -> Unit,
): Boolean {
    val action = resolvePlayerKeyAction(
        event = event,
        isScreenLocked = isScreenLocked,
        isInPipMode = isInPipMode,
        isTextInputActive = danmakuComposerVisible,
        overrides = keyboardShortcutOverrides,
    ) ?: return false

    return when (action) {
        PlayerKeyAction.PlayPause -> {
            togglePlayerPlaybackFromUserAction(playerState.player)
            onShowControls()
            true
        }
        is PlayerKeyAction.SeekRelative -> {
            val player = playerState.player ?: return false
            val target = calculateSeekTargetPositionMs(
                currentPositionMs = player.currentPosition,
                durationMs = player.duration,
                action = action,
            ) ?: return false
            seekPlayerFromUserAction(player, target)
            danmakuManager.seekTo(target)
            onShowControls()
            true
        }
        is PlayerKeyAction.SeekPercent -> {
            val player = playerState.player ?: return false
            val target = calculateSeekTargetPositionMs(
                currentPositionMs = player.currentPosition,
                durationMs = player.duration,
                action = action,
            ) ?: return false
            seekPlayerFromUserAction(player, target)
            danmakuManager.seekTo(target)
            onShowControls()
            true
        }
        PlayerKeyAction.VolumeUp -> {
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_RAISE,
                AudioManager.FLAG_SHOW_UI,
            )
            true
        }
        PlayerKeyAction.VolumeDown -> {
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_LOWER,
                AudioManager.FLAG_SHOW_UI,
            )
            true
        }
        PlayerKeyAction.ToggleMute -> {
            val muted = com.android.purebilibili.core.player.PlayerVolumeController.toggleMuted(playerState.player)
            showPlayerFeedback(context.getString(if (muted) R.string.w9v_mute_state_on else R.string.w9v_mute_state_off))
            true
        }
        PlayerKeyAction.ToggleTheaterMode -> {
            if (!isFullscreen && theaterModeController != null) {
                theaterModeController.toggle()
                true
            } else {
                false
            }
        }
        PlayerKeyAction.ToggleFullscreen -> {
            onToggleFullscreen()
            true
        }
        PlayerKeyAction.ToggleDanmaku -> {
            val newState = !danmakuManager.isEnabled
            danmakuManager.isEnabled = newState
            if (!newState) {
                danmakuManager.clear()
            }
            // 弹幕开关由横竖屏共用；快捷键与按钮一样保存，换片后继续沿用。
            settingsScope.launch {
                SettingsManager.setDanmakuEnabled(context, newState)
            }
            showPlayerFeedback(context.getString(if (newState) R.string.w10v_danmaku_is_on else R.string.w10v_danmaku_is_off))
            true
        }
        PlayerKeyAction.ToggleLike -> {
            onToggleLike()
            true
        }
        PlayerKeyAction.Coin -> {
            onCoin()
            true
        }
        PlayerKeyAction.ToggleFavorite -> {
            onToggleFavorite()
            true
        }
        PlayerKeyAction.TripleAction -> {
            if (likeStatusKnown) onTriple()
            true
        }
        PlayerKeyAction.TakeScreenshot -> {
            if (playerViewRef != null) {
                captureScreenshot(
                    playerViewRef,
                    videoSizeState.first,
                    videoSizeState.second,
                    (uiState as? VideoPlaybackUiState.Success)?.info?.title.orEmpty(),
                )
            }
            true
        }
        PlayerKeyAction.ToggleScreenLock -> {
            onToggleScreenLock()
            true
        }
        PlayerKeyAction.PreviousPart -> {
            val pages = (uiState as? VideoPlaybackUiState.Success)?.info?.pages.orEmpty()
            val currentCid = (uiState as? VideoPlaybackUiState.Success)?.info?.cid ?: 0L
            val currentIndex = pages.indexOfFirst { it.cid == currentCid }
            if (currentIndex > 0) {
                onPageSelect(currentIndex - 1)
                showPlayerFeedback(context.getString(R.string.w10v_prev_part))
            } else {
                showPlayerFeedback(context.getString(R.string.w10v_first_part_already))
            }
            true
        }
        PlayerKeyAction.NextPart -> {
            val pages = (uiState as? VideoPlaybackUiState.Success)?.info?.pages.orEmpty()
            val currentCid = (uiState as? VideoPlaybackUiState.Success)?.info?.cid ?: 0L
            val currentIndex = pages.indexOfFirst { it.cid == currentCid }
            if (currentIndex in 0 until pages.lastIndex) {
                onPageSelect(currentIndex + 1)
                showPlayerFeedback(context.getString(R.string.w10v_next_part))
            } else {
                showPlayerFeedback(context.getString(R.string.w10v_last_part_already))
            }
            true
        }
        is PlayerKeyAction.SetSpeed -> {
            onApplyPlaybackSpeed(action.speed)
            showPlayerFeedback(context.getString(R.string.w10v_speed_toast_fmt, action.speed.toString()))
            true
        }
    }
}

@Composable
internal fun VideoPlayerAnime4kSurfaceHost(
    playerState: VideoPlayerState,
    anime4kConfig: Anime4KConfig,
    videoSizeState: Pair<Int, Int>,
    effectiveFlippedHorizontal: Boolean,
    effectiveFlippedVertical: Boolean,
    displayScaleMode: Anime4KDisplayScaleMode,
    sharedSurfaceVisible: Boolean,
    viewportWidthPx: Int,
    viewportHeightPx: Int,
    scaleProvider: () -> Float,
    panXProvider: () -> Float,
    panYProvider: () -> Float,
    currentSurfaceViewRef: () -> Anime4KGLSurfaceView?,
    onSurfaceViewRefChange: (Anime4KGLSurfaceView?) -> Unit,
    onInputSurfaceChanged: (Surface?) -> Unit,
    onFirstFrameRendered: () -> Unit,
    onPipelineFailed: () -> Unit,
    onReleaseSurfaceView: (Anime4KGLSurfaceView) -> Unit,
) {
    val density = LocalDensity.current
    val lastAnime4kDisplayState = remember(playerState.player) {
        arrayOfNulls<Any>(6)
    }
    AndroidView(
        factory = { ctx ->
            Anime4KGLSurfaceView(ctx, initialConfig = anime4kConfig).apply {
                onSurfaceViewRefChange(this)
                this.onInputSurfaceChanged = { surface ->
                    if (currentSurfaceViewRef() === this) {
                        onInputSurfaceChanged(surface)
                    }
                }
                this.onFirstFrameRendered = {
                    if (currentSurfaceViewRef() === this) onFirstFrameRendered()
                }
                this.onPipelineError = { error ->
                    if (currentSurfaceViewRef() === this) {
                        Logger.e("VideoPlayerSection", "Anime4K 管线不可用，已回退原始视频输出", error)
                        onPipelineFailed()
                    }
                }
                updateConfig(anime4kConfig)
                updateInputSize(videoSizeState.first, videoSizeState.second)
                updateFlip(effectiveFlippedHorizontal, effectiveFlippedVertical)
                updateDisplayScaleMode(displayScaleMode)
                lastAnime4kDisplayState[0] = anime4kConfig
                lastAnime4kDisplayState[1] = videoSizeState.first
                lastAnime4kDisplayState[2] = videoSizeState.second
                lastAnime4kDisplayState[3] = effectiveFlippedHorizontal
                lastAnime4kDisplayState[4] = effectiveFlippedVertical
                lastAnime4kDisplayState[5] = displayScaleMode
                visibility = View.VISIBLE
            }
        },
        update = { surfaceView ->
            onSurfaceViewRefChange(surfaceView)
            if (lastAnime4kDisplayState[0] != anime4kConfig) {
                surfaceView.updateConfig(anime4kConfig)
                lastAnime4kDisplayState[0] = anime4kConfig
            }
            if (lastAnime4kDisplayState[1] != videoSizeState.first ||
                lastAnime4kDisplayState[2] != videoSizeState.second
            ) {
                surfaceView.updateInputSize(videoSizeState.first, videoSizeState.second)
                lastAnime4kDisplayState[1] = videoSizeState.first
                lastAnime4kDisplayState[2] = videoSizeState.second
            }
            if (lastAnime4kDisplayState[3] != effectiveFlippedHorizontal ||
                lastAnime4kDisplayState[4] != effectiveFlippedVertical
            ) {
                surfaceView.updateFlip(effectiveFlippedHorizontal, effectiveFlippedVertical)
                lastAnime4kDisplayState[3] = effectiveFlippedHorizontal
                lastAnime4kDisplayState[4] = effectiveFlippedVertical
            }
            if (lastAnime4kDisplayState[5] != displayScaleMode) {
                surfaceView.updateDisplayScaleMode(displayScaleMode)
                lastAnime4kDisplayState[5] = displayScaleMode
            }
            val targetVisibility = if (sharedSurfaceVisible) View.VISIBLE else View.INVISIBLE
            if (surfaceView.visibility != targetVisibility) {
                surfaceView.visibility = targetVisibility
            }
            val targetAlpha = if (sharedSurfaceVisible) 1f else 0f
            if (surfaceView.alpha != targetAlpha) {
                surfaceView.alpha = targetAlpha
            }
        },
        onRelease = { surfaceView ->
            surfaceView.onInputSurfaceChanged = {}
            surfaceView.onFirstFrameRendered = {}
            surfaceView.onPipelineError = {}
            onReleaseSurfaceView(surfaceView)
        },
        modifier = with(density) {
            Modifier
                .requiredSize(
                    width = viewportWidthPx.toDp(),
                    height = viewportHeightPx.toDp(),
                )
                .graphicsLayer {
                    val currentScale = scaleProvider()
                    scaleX = currentScale
                    scaleY = currentScale
                    translationX = panXProvider()
                    translationY = panYProvider()
                }
        },
    )
}

@Composable
internal fun VideoPlayerDanmakuLayerHost(
    bvid: String,
    uiState: VideoPlaybackUiState,
    playerState: VideoPlayerState,
    danmakuManager: DanmakuManager,
    settingsScope: CoroutineScope,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    observedIsPlaying: Boolean,
    videoSurfaceView: View? = null,
    useTextureVideoSurface: Boolean,
    anime4kActive: Boolean,
    currentAspectRatio: VideoAspectRatio,
    videoSizeState: Pair<Int, Int>,
    playerContentModifier: Modifier,
    pageBackdropCapture: PlayerPageBackdropCapture?,
    shouldShowDanmakuLayer: Boolean,
    danmakuRenderWorkActive: Boolean,
    pauseDanmakuForTransition: Boolean,
    hdrPresentation: State<VideoHdrPresentationState>,
    danmakuHotBarEnabled: Boolean,
    danmakuFontScale: Float,
    danmakuLineHeight: Float,
    danmakuFontWeight: Int,
    danmakuTextColor: Int,
    danmakuDisplayArea: Float,
    useFullscreenDanmakuBaseline: Boolean,
    advancedDanmakuList: List<AdvancedDanmakuData>,
    basDanmakuList: List<BasDanmaku>,
    commandState: CommandDanmakuOverlayState,
    visibleCommandDanmakuList: List<CommandDanmakuItem>,
    measuredBottomControlsHeightPx: Int,
    bottomGestureExclusionHeightDp: Int,
    isFollowed: Boolean,
    followStatusKnown: Boolean,
    likeStatusKnown: Boolean,
    isLiked: Boolean,
    isCoined: Boolean,
    isFavorited: Boolean,
    isFollowSubmitting: Boolean,
    isTripleSubmitting: Boolean,
    isSendingDanmakuComposer: Boolean,
    likedDanmakuIdsFlow: StateFlow<Set<Long>>,
    onLikeDanmakuToggle: (Long, Boolean) -> Unit,
    onSendSameDanmaku: ((String, (Result<Unit>) -> Unit) -> Unit)?,
    onFollow: () -> Unit,
    onToggleLike: () -> Unit,
    onCoin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRelatedVideoClick: (String, Bundle?) -> Unit,
    showPlayerFeedback: (String) -> Unit,
) {
    val hostContext = androidx.compose.ui.platform.LocalContext.current
    val danmakuBrightnessFactorState =
        com.android.purebilibili.feature.video.playback.policy.rememberHdrDanmakuBrightnessFactor(hdrPresentation)
    val danmakuBrightnessFactor = danmakuBrightnessFactorState.value
    val hdrDanmakuComposeRenderEffect = remember(danmakuBrightnessFactor) {
        createDanmakuBrightnessRenderEffect(danmakuBrightnessFactor)
    }
    // 独立弹幕 SurfaceView 会挖空窗口中弹幕视口覆盖的区域。全屏自动比例或视频比例与视口不一致时，
    // 弹幕视口会覆盖视频外留白区域，需留在窗口绘制层避免切后台/旋转露出窗口底色白块。
    val fullscreenAmbientGlowEnabled = isFullscreen &&
        LocalAmbientPresentation.current?.layoutEnabled == true
    val renderingPaused = !shouldShowDanmakuLayer ||
        !danmakuRenderWorkActive ||
        pauseDanmakuForTransition
    val targetFrameRateHz = rememberPlayerDanmakuTargetFrameRateHz(
        danmakuRenderLoad = danmakuManager.danmakuRenderLoad,
        player = playerState.player,
        isPlaying = observedIsPlaying && !renderingPaused,
        videoSurfaceView = videoSurfaceView,
    )
    val hotBarCid = (uiState as? VideoPlaybackUiState.Success)?.info?.cid ?: 0L
    val canShowHotBar = danmakuHotBarEnabled && shouldShowDanmakuLayer
    val canSendHotBarDanmaku = canShowHotBar && !isInPipMode && LocalVisualWorkAllowed.current
    val hotDanmakuSendFailureMessage = stringResource(R.string.hot_danmaku_send_error)
    var sendingHotDanmaku by remember(danmakuManager, bvid, hotBarCid, canSendHotBarDanmaku) {
        mutableStateOf(false)
    }
    var pendingCommandLinkItem by remember {
        mutableStateOf<CommandDanmakuItem?>(null)
    }

    // 玻璃、MD3 与 Miuix 共用弹幕视口和渲染层选择。
    val viewportAspectRatio = resolvePlayerViewportAspectRatio(
        isFullscreen = isFullscreen,
        selectedAspectRatio = currentAspectRatio,
    )
    BoxWithConstraints(
        modifier = playerContentModifier
            .then(pageBackdropCapture?.danmakuModifier ?: Modifier)
            .graphicsLayer { alpha = if (shouldShowDanmakuLayer) 1f else 0f }
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val viewportLayout = remember(maxWidth, maxHeight, viewportAspectRatio, videoSizeState) {
            with(density) {
                resolveVideoViewportLayout(
                    containerWidth = maxWidth.roundToPx(),
                    containerHeight = maxHeight.roundToPx(),
                    aspectRatio = viewportAspectRatio,
                    videoWidth = videoSizeState.first,
                    videoHeight = videoSizeState.second,
                )
            }
        }
        val exposesLetterboxOutsideVideo = com.android.purebilibili.feature.video.danmaku
            .doesDanmakuViewportExposeLetterbox(
                viewportWidth = viewportLayout.width,
                viewportHeight = viewportLayout.height,
                videoWidth = videoSizeState.first,
                videoHeight = videoSizeState.second,
                aspectRatio = viewportAspectRatio,
            )
        val useIndependentSurface = shouldUseIndependentDanmakuSurface(
            useTextureVideoSurface = useTextureVideoSurface,
            anime4kActive = anime4kActive,
            isInPipMode = isInPipMode,
            fullscreenAmbientGlowEnabled = fullscreenAmbientGlowEnabled,
            exposesLetterboxOutsideVideo = exposesLetterboxOutsideVideo,
        )
        val danmakuContainerHeightPx = with(density) { maxHeight.roundToPx() }
        val hotDanmakuBarMinHeight = hotDanmakuBarMinHeightPx()
        val danmakuSurfaceModifier = with(density) {
            Modifier.requiredSize(
                width = viewportLayout.width.toDp(),
                height = viewportLayout.height.toDp(),
            )
        }
        DanmakuViewportHost(danmakuSurfaceModifier) { viewport ->
            // 计数条显隐只改变内容，不改变引擎槽位；槽位仅在功能、视口或字号变化时更新。
            val hotDanmakuSlotHeightPx = remember(
                danmakuHotBarEnabled,
                viewport,
                danmakuFontScale,
                danmakuLineHeight,
                useFullscreenDanmakuBaseline,
                hotDanmakuBarMinHeight,
            ) {
                resolveHotDanmakuSlotHeightPx(
                    enabled = danmakuHotBarEnabled,
                    viewport = viewport,
                    fontScale = danmakuFontScale,
                    lineHeightMultiplier = danmakuLineHeight,
                    isFullscreen = useFullscreenDanmakuBaseline,
                    barMinHeightPx = hotDanmakuBarMinHeight,
                )
            }
            SideEffect {
                danmakuManager.updateHotDanmakuSlotHeight(hotDanmakuSlotHeightPx)
            }
            val adaptiveLightBackground = com.android.purebilibili.feature.video.danmaku.rememberDanmakuAdaptiveLightBackground(
                enabled = shouldShowDanmakuLayer &&
                    !renderingPaused &&
                    com.android.purebilibili.feature.video.danmaku.isDanmakuAutoContrastColor(danmakuTextColor),
                videoSurfaceView = videoSurfaceView,
                displayAreaRatio = danmakuDisplayArea,
            )
            SideEffect {
                danmakuManager.updateAdaptiveLightBackground(adaptiveLightBackground)
            }
            VideoDanmakuRenderSurface(
                manager = danmakuManager,
                viewport = viewport,
                useFullscreenTextSize = useFullscreenDanmakuBaseline,
                renderingPaused = renderingPaused,
                preserveFrameOnPause = shouldShowDanmakuLayer,
                brightnessFactor = danmakuBrightnessFactor,
                useIndependentSurface = useIndependentSurface,
                surfaceVisible = shouldShowDanmakuLayer,
                targetFrameRateHz = targetFrameRateHz,
                modifier = Modifier.fillMaxSize(),
            )
            // Above the passive renderer, below BAS links and interactive command danmaku.
            PlayerGestureInputSurface(modifier = Modifier.fillMaxSize())
            AdvancedDanmakuOverlay(
                viewport = viewport,
                danmakuList = advancedDanmakuList,
                player = playerState.player,
                opacity = danmakuManager.liveOpacity,
                fontScale = danmakuFontScale,
                fontWeight = danmakuFontWeight,
                renderingPaused = renderingPaused,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        renderEffect = hdrDanmakuComposeRenderEffect
                    },
            )
            BasDanmakuOverlay(
                items = basDanmakuList,
                player = playerState.player,
                viewport = viewport,
                opacity = danmakuManager.liveOpacity,
                fontScale = danmakuFontScale,
                fontWeight = danmakuFontWeight,
                renderingPaused = renderingPaused,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        renderEffect = hdrDanmakuComposeRenderEffect
                    },
            )
            // 控件测量前使用共享高度种子，避免玻璃切换引起互动弹幕避让跳变。
            val commandControlsReservePx = measuredBottomControlsHeightPx.takeIf { it > 0 }
                ?: with(density) { bottomGestureExclusionHeightDp.dp.roundToPx() }
            CommandDanmakuOverlay(
                viewport = viewport,
                bottomInsetPx = resolveCommandDanmakuBottomInsetPx(
                    viewportHeightPx = viewport.heightPx,
                    surfaceHeightPx = danmakuContainerHeightPx,
                    controlsReserveHeightPx = commandControlsReservePx,
                ),
                state = commandState,
                visible = shouldShowDanmakuLayer && danmakuRenderWorkActive,
                fontScale = danmakuFontScale,
                items = visibleCommandDanmakuList,
                player = playerState.player,
                onFollowClick = onFollow,
                onLikeClick = onToggleLike,
                onCoinClick = onCoin,
                onFavoriteClick = onToggleFavorite,
                onLinkClick = { item ->
                    val targetBvid = item.linkBvid.ifBlank {
                        if (item.linkAid > 0L) IdUtils.av2bv(item.linkAid) else ""
                    }
                    if (targetBvid.isBlank()) {
                        showPlayerFeedback(hostContext.getString(R.string.w10v_linked_video_missing))
                    } else {
                        pendingCommandLinkItem = item
                    }
                },
                onVoteSubmit = { item, option, optionIndex ->
                    val success = uiState as? VideoPlaybackUiState.Success
                    if (item.voteKind == VoteDanmakuKind.GRADE) {
                        val gradeScore = option.score
                        if (success == null || success.info.aid <= 0L || success.info.cid <= 0L ||
                            item.voteId.toLongOrNull() == null || gradeScore == null
                        ) {
                            commandState.endSubmission(item.id)
                            showPlayerFeedback(hostContext.getString(if (success == null) R.string.w10v_rate_no_playback_info else R.string.w10v_rate_missing_info))
                        } else {
                            // Enter the finally block even if this UI scope is already cancelled.
                            settingsScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                var accepted = false
                                try {
                                    val result = DanmakuRepository.submitGradeDanmaku(
                                        aid = success.info.aid,
                                        cid = success.info.cid,
                                        progress = item.startTimeMs,
                                        gradeId = item.voteId,
                                        gradeScore = gradeScore,
                                    )
                                    if (result.isSuccess) {
                                        accepted = true
                                        commandState.completeGradeSubmission(item, option)
                                        val summary = DanmakuRepository.getGradeDanmakuSummary(
                                            cid = success.info.cid,
                                            aid = success.info.aid,
                                            gradeId = item.voteId,
                                        )
                                        summary.onSuccess { commandState.updateGradeSummary(item.id, it) }
                                            .onFailure {
                                                showPlayerFeedback(hostContext.getString(R.string.w10v_rate_ok_no_stats))
                                            }
                                    } else {
                                        showPlayerFeedback(
                                            result.exceptionOrNull()?.toUserFriendlyMessage(hostContext.getString(R.string.w10v_rate_failed)) ?: hostContext.getString(R.string.w10v_rate_failed)
                                        )
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    showPlayerFeedback(
                                        if (accepted) hostContext.getString(R.string.w10v_rate_ok_no_stats) else e.toUserFriendlyMessage(hostContext.getString(R.string.w10v_rate_failed))
                                    )
                                } finally {
                                    // This only releases pending work; an accepted score remains confirmed.
                                    commandState.endSubmission(item.id)
                                }
                            }
                        }
                    } else {
                        val voteId = item.voteId.toLongOrNull()
                        if (success == null || voteId == null) {
                            commandState.endSubmission(item.id)
                            showPlayerFeedback(hostContext.getString(R.string.w10v_vote_missing_info))
                        } else {
                            settingsScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                try {
                                    val result = DynamicVoteRepository.submitVote(
                                        voteId = voteId,
                                        optionIndexes = listOf(optionIndex),
                                    )
                                    result.onSuccess { commandState.completeVoteSubmission(item, option) }
                                        .onFailure {
                                            showPlayerFeedback(it.toUserFriendlyMessage(hostContext.getString(R.string.w10v_vote_failed)))
                                        }
                                } finally {
                                    commandState.endSubmission(item.id)
                                }
                            }
                        }
                    }
                },
                isFollowing = isFollowed,
                followStatusKnown = followStatusKnown,
                likeStatusKnown = likeStatusKnown,
                isLiked = isLiked,
                isCoined = isCoined,
                isFavorited = isFavorited,
                isFollowSubmitting = isFollowSubmitting,
                isTripleSubmitting = isTripleSubmitting,
                renderingPaused = renderingPaused,
                modifier = Modifier.fillMaxSize(),
            )
            // 关联视频命令弹幕：跳转前确认
            pendingCommandLinkItem?.let { linkItem ->
                val dialogTargetBvid = linkItem.linkBvid.ifBlank {
                    if (linkItem.linkAid > 0L) IdUtils.av2bv(linkItem.linkAid) else ""
                }
                AppAlertDialog(
                    onDismissRequest = { pendingCommandLinkItem = null },
                    title = { AppText(stringResource(R.string.w10v_jump_linked_title)) },
                    text = {
                        AppText(stringResource(R.string.w10v_jump_linked_confirm_fmt, linkItem.linkTitle.ifBlank { linkItem.content }))
                    },
                    confirmButton = {
                        AppDialogAction(onClick = {
                            val item = pendingCommandLinkItem
                            pendingCommandLinkItem = null
                            if (item != null) {
                                commandState.dismiss(item.id)
                                onRelatedVideoClick(dialogTargetBvid, null)
                            }
                        }) {
                            AppText(stringResource(R.string.w10v_jump))
                        }
                    },
                    dismissButton = {
                        AppDialogAction(onClick = { pendingCommandLinkItem = null }) {
                            AppText(stringResource(R.string.w10v_cancel))
                        }
                    },
                )
            }
            // 3.1 高赞弹幕悬浮条：当前时间窗内点赞 Top-N，支持一键跟发
            if (canShowHotBar && danmakuRenderWorkActive) {
                val hotBarLikedDanmakuIds by likedDanmakuIdsFlow.collectAsStateWithLifecycle()
                key(danmakuManager, hotBarCid) {
                    HotDanmakuBar(
                        getDanmakuIndex = { danmakuManager.getHotDanmakuIndex(hotBarCid) },
                        onPresentationChange = danmakuManager::updateHotDanmakuPresentation,
                        player = playerState.player,
                        likedDanmakuIds = hotBarLikedDanmakuIds,
                        onLikeDanmaku = onLikeDanmakuToggle,
                        isSending = sendingHotDanmaku || isSendingDanmakuComposer,
                        opacity = danmakuManager.liveOpacity,
                        slotHeight = with(density) { hotDanmakuSlotHeightPx.toDp() },
                        onSendSame = onSendSameDanmaku?.takeIf { canSendHotBarDanmaku }?.let { send ->
                            { message: String ->
                                if (!sendingHotDanmaku && !isSendingDanmakuComposer) {
                                    sendingHotDanmaku = true
                                    send(message) { result ->
                                        sendingHotDanmaku = false
                                        result.onFailure {
                                            showPlayerFeedback(it.toUserFriendlyMessage(hotDanmakuSendFailureMessage))
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
internal fun BoxScope.VideoPlayerSuccessPostOverlayHost(
    bvid: String,
    uiState: VideoPlaybackUiState.Success,
    playerState: VideoPlayerState,
    danmakuManager: DanmakuManager,
    activeDanmakuScope: com.android.purebilibili.core.store.DanmakuSettingsScope,
    sponsorSegment: SponsorSegment?,
    showSponsorSkipButton: Boolean,
    sponsorUndoSkipState: com.android.purebilibili.feature.video.viewmodel.SponsorUndoSkipUiState?,
    sponsorMuteBannerState: com.android.purebilibili.feature.video.viewmodel.SponsorMuteBannerUiState?,
    suppressTransientOverlaysForTransition: Boolean,
    onSponsorSkip: () -> Unit,
    onSponsorDismiss: () -> Unit,
    onSponsorVote: (Int) -> Unit,
    onSponsorUndoSkip: () -> Unit,
    onSponsorUndoSkipDismiss: () -> Unit,
    onSponsorUndoSkipDownvote: () -> Unit,
    onSponsorUnmuteNow: () -> Unit,
    sponsorContributionState: SponsorContributionUiState,
    onSponsorContributionEdit: (SponsorContributionEditorAction) -> Unit,
    onSponsorContributionSubmit: () -> Unit,
    onSponsorContributionCancel: () -> Unit,
    pendingPostcardHintDraft: VideoPostcardDraft?,
    onClearPendingPostcardHint: () -> Unit,
    onSavePostcardToNote: ((String, String, Long) -> Unit)?,
    showPlayerFeedback: (String) -> Unit,
    sleepTimerFinishedEvent: SleepTimerFinishedEvent?,
    miniPlayerManagerForOverlay: MiniPlayerManager,
    showDanmakuPoolSheet: Boolean,
    likedDanmakuIdsFlow: StateFlow<Set<Long>>,
    onSeekTo: (Long) -> Unit,
    onLikeDanmaku: (Long, Boolean) -> Unit,
    onRecallDanmaku: (Long) -> Unit,
    onReportDanmaku: (Long, Int) -> Unit,
    onDismissDanmakuPoolSheet: () -> Unit,
) {
    Column(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(bottom = 60.dp, end = 16.dp),
        horizontalAlignment = Alignment.End,
    ) {
        SponsorMuteBanner(
            state = sponsorMuteBannerState,
            visible = !suppressTransientOverlaysForTransition,
            onUnmute = onSponsorUnmuteNow,
        )
        SponsorUndoSkipBanner(
            state = sponsorUndoSkipState,
            visible = !suppressTransientOverlaysForTransition,
            onUndo = onSponsorUndoSkip,
            onDownvote = onSponsorUndoSkipDownvote,
            onDismiss = onSponsorUndoSkipDismiss,
        )
        SponsorSkipButton(
            segment = sponsorSegment,
            visible = showSponsorSkipButton && !suppressTransientOverlaysForTransition,
            onSkip = onSponsorSkip,
            onDismiss = onSponsorDismiss,
            onVote = onSponsorVote,
        )
    }
    if (sponsorContributionState.phase == SponsorContributionPhase.PREVIEWING) {
        AppSurface(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp),
            shape = AppShapes.container(ContainerLevel.Chip),
        ) {
            AppTextButton(onClick = onSponsorContributionCancel) { AppText(stringResource(R.string.w10v_stop_segment_preview)) }
        }
    }
    SponsorContributionOverlay(
        state = sponsorContributionState,
        onEdit = onSponsorContributionEdit,
        onSubmit = onSponsorContributionSubmit,
        onCancel = onSponsorContributionCancel,
    )
    VideoPlayerFrameCaptureHost(
        bvid = bvid,
        pendingPostcardHintDraft = pendingPostcardHintDraft,
        onClearPendingHint = onClearPendingPostcardHint,
        onSavePostcardToNote = onSavePostcardToNote,
        showPlayerFeedback = showPlayerFeedback,
    )
    if (showDanmakuPoolSheet) {
        VideoPlayerDanmakuPoolHost(
            bvid = uiState.info.bvid,
            cid = uiState.info.cid,
            danmakuManager = danmakuManager,
            activeDanmakuScope = activeDanmakuScope,
            currentPositionMs = playerState.player?.currentPosition ?: 0L,
            likedDanmakuIdsFlow = likedDanmakuIdsFlow,
            onSeekTo = onSeekTo,
            onLikeDanmaku = onLikeDanmaku,
            onRecallDanmaku = onRecallDanmaku,
            onReportDanmaku = onReportDanmaku,
            onDismiss = onDismissDanmakuPoolSheet,
        )
    }
}
