@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.ui.section

import android.content.res.Configuration
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.IntSize
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.screen.LargeScreenFullscreenMorphDirection
import com.android.purebilibili.feature.video.screen.LocalCompanionVideoFillsWindow
import com.android.purebilibili.feature.video.screen.LocalLargeScreenInWindowFullscreenMotion
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.ui.components.cancelPlayerViewViewportRefresh
import com.android.purebilibili.feature.video.ui.components.hasPausedSurfaceSize
import com.android.purebilibili.feature.video.ui.components.schedulePlayerViewViewportRefresh
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive

// Success 状态可能先于 ExoPlayer.setMediaItem 可见；暂停态切合集时等待输出绑定就绪，
// 避免一次性检查 mediaItemCount=0 后永远错过 Surface 重绑。
private const val MEDIA_SWITCH_SURFACE_REBIND_ATTEMPTS = 40
private const val MEDIA_SWITCH_SURFACE_REBIND_INTERVAL_MS = 50L
private const val MEDIA_SWITCH_SURFACE_RETRY_ATTEMPTS = 2
private const val MEDIA_SWITCH_SURFACE_RETRY_INTERVAL_MS = 750L

internal class PlayerViewportPlacement(val source: PlayerViewportSource) {
    var size by mutableStateOf(IntSize.Zero)
        private set

    fun onPlaced(measured: IntSize) {
        if (source == PlayerViewportSource.Placed && measured.width > 0 && measured.height > 0) {
            size = measured
        }
    }
}

@Composable
internal fun rememberPlayerViewportPlacement(
    isFullscreen: Boolean,
    isVerticalVideo: Boolean,
    enabled: Boolean,
): PlayerViewportPlacement {
    val companionFillsWindow = LocalCompanionVideoFillsWindow.current
    val source = if (enabled) {
        val orientation = LocalConfiguration.current.orientation
        val display = LocalAppWindowAdaptiveInfo.current.displayContext
        resolvePlayerViewportSource(
            isFullscreen = isFullscreen,
            companionFillsWindow = companionFillsWindow,
            usePlacedLandscapeViewport = shouldUsePlacedLandscapeFullscreenViewport(
                display, orientation == Configuration.ORIENTATION_LANDSCAPE,
            ),
            usePlacedPortraitViewport = (isVerticalVideo || isFullscreen) &&
                orientation == Configuration.ORIENTATION_PORTRAIT && !display.isInMultiWindowMode,
        )
    } else PlayerViewportSource.Native
    // 新布局单独接收放置结果，旧宿主的回调不能唤醒新宿主的输出恢复。
    return remember(isFullscreen, companionFillsWindow, source) { PlayerViewportPlacement(source) }
}

/**
 * 暂停后解码器没有下一帧可提交。固定已显示的缓冲区尺寸，让 SurfaceView 仅通过
 * 父层变换适配新视口。全屏切换不改变这个绑定，恢复播放或切换媒体时解除。
 */
@Composable
internal fun PausedVideoSurfaceSizeEffect(player: Player, view: PlayerView?, identity: String) {
    val surface = view?.videoSurfaceView as? SurfaceView ?: return
    DisposableEffect(player, surface, identity) {
        val holder = surface.holder
        val tag = com.android.purebilibili.R.id.video_player_paused_surface_size
        fun releaseSize() {
            if (!surface.hasPausedSurfaceSize()) return
            surface.setTag(tag, null)
            holder.setSizeFromLayout()
        }
        fun updateSize() {
            if (player.playWhenReady || player.playbackState != Player.STATE_READY) {
                releaseSize()
                return
            }
            if (surface.hasPausedSurfaceSize() || !holder.surface.isValid) return
            val frame = holder.surfaceFrame
            if (frame.width() <= 0 || frame.height() <= 0) return
            surface.setTag(tag, true)
            holder.setFixedSize(frame.width(), frame.height())
        }
        val listener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = updateSize()
            override fun onPlaybackStateChanged(playbackState: Int) = updateSize()
            override fun onRenderedFirstFrame() = updateSize()
        }
        val callback = object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) = Unit
            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = updateSize()
            override fun surfaceDestroyed(holder: SurfaceHolder) = releaseSize()
        }
        player.addListener(listener)
        holder.addCallback(callback)
        updateSize()
        onDispose {
            holder.removeCallback(callback)
            player.removeListener(listener)
            releaseSize()
        }
    }
}

internal const val FULLSCREEN_TEXTURE_NATURAL_RENDER_GRACE_PLAYING_MS = 450L
internal const val FULLSCREEN_TEXTURE_NATURAL_RENDER_GRACE_PAUSED_MS = 180L

internal fun resolveFullscreenTextureNaturalRenderGraceMs(
    playWhenReady: Boolean,
): Long = if (playWhenReady) {
    FULLSCREEN_TEXTURE_NATURAL_RENDER_GRACE_PLAYING_MS
} else {
    FULLSCREEN_TEXTURE_NATURAL_RENDER_GRACE_PAUSED_MS
}

internal fun shouldSkipRedundantFullscreenTextureRebind(
    isTextureSurface: Boolean,
    isSurfaceAvailable: Boolean,
    playerAlreadyBound: Boolean,
    hasCurrentOutputFrame: Boolean,
    isPlaybackBufferingOrIdle: Boolean = false,
): Boolean {
    if (!isTextureSurface || !playerAlreadyBound) return false
    return hasCurrentOutputFrame || !isSurfaceAvailable || isPlaybackBufferingOrIdle
}

@Composable
internal fun VideoPlayerOutputRebindEffects(
    bvid: String,
    uiState: VideoPlaybackUiState,
    playerState: VideoPlayerState,
    playerViewState: State<PlayerView?>,
    videoOutputRouter: VideoOutputRouter,
    anime4kInputSurfaceState: State<Surface?>,
    shouldBindInlinePlayerView: Boolean,
    shouldUseAnime4kPipeline: Boolean,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    isPortraitFullscreen: Boolean,
    viewportPlacement: PlayerViewportPlacement,
    hasCurrentOutputFrameState: State<Boolean>? = null,
) {
    val playerViewRef by playerViewState
    val anime4kInputSurface by anime4kInputSurfaceState
    // 同片竖屏返回与换片共用一次决策，避免再次替换刚接管的纹理。
    var returningFromPortrait by remember(playerState.player, bvid) { mutableStateOf(isPortraitFullscreen) }
    // 小窗或输出宿主变化时恢复绑定。横竖屏只修改视口，由现有 PlayerView 保持输出。
    LaunchedEffect(
        isInPipMode,
        playerViewRef,
        shouldBindInlinePlayerView
    ) {
        val player = playerState.player
        if (!shouldBindInlinePlayerView) {
            playerViewRef?.player = null
            return@LaunchedEffect
        }
        if (returningFromPortrait && !isInPipMode) return@LaunchedEffect
        // 短后台跳过只作用于 ON_RESUME 恢复路径。
        val shouldRebindSurface = shouldRebindPlayerSurfaceOnForeground(
            hasPlayerView = playerViewRef != null,
            isInPipMode = isInPipMode,
            videoWidth = player.videoSize.width,
            videoHeight = player.videoSize.height,
            needsSurfaceRecovery = false
        )
        if (shouldRebindSurface) {
            playerViewRef?.let { playerView ->
                videoOutputRouter.rebindDirectSurfaceIfNeeded()
                Logger.d("VideoPlayerSection") {
                    "🎬 Foreground surface rebind applied to avoid audio-only resume"
                }
            }
        }
    }

    // 内联与全屏宿主通过 movableContentOf 原地迁移同一 PlayerView：
    // 脱离旧宿主会清空 ExoPlayer 输出，重新挂载后 playerView.player 仍为同一引用导致 update 跳过。
    // 待新宿主完成当前帧布局、挂载与全屏缩放落定后再显式重绑 surface，避免退出/切换全屏后黑屏或停在旧尺寸。
    val fullscreenMotion = LocalLargeScreenInWindowFullscreenMotion.current
    var wasFullscreenForSurfaceRebind by remember { mutableStateOf(isFullscreen) }
    LaunchedEffect(
        isFullscreen,
        isPortraitFullscreen,
        isInPipMode,
        playerViewRef,
        shouldBindInlinePlayerView,
        viewportPlacement,
        fullscreenMotion,
    ) {
        val previousFullscreen = wasFullscreenForSurfaceRebind
        if (previousFullscreen == isFullscreen) return@LaunchedEffect
        val playerView = playerViewRef
        if (playerView == null) {
            if (!shouldBindInlinePlayerView || isPortraitFullscreen || isInPipMode) {
                wasFullscreenForSurfaceRebind = isFullscreen
            }
            return@LaunchedEffect
        }
        if (!shouldRebindInlineSurfaceAfterFullscreenToggle(
                wasFullscreen = previousFullscreen,
                isFullscreen = isFullscreen,
                isPortraitFullscreen = isPortraitFullscreen,
                isInPipMode = isInPipMode,
                shouldBindInlinePlayerView = shouldBindInlinePlayerView,
                hasPlayerView = true,
            )
        ) {
            wasFullscreenForSurfaceRebind = isFullscreen
            return@LaunchedEffect
        }
        if (viewportPlacement.source == PlayerViewportSource.AwaitingPane) return@LaunchedEffect
        if (viewportPlacement.source == PlayerViewportSource.Placed) {
            snapshotFlow { viewportPlacement.size }.first { it != IntSize.Zero }
        }
        fullscreenMotion?.let { motion ->
            snapshotFlow { motion.direction }.first { it == LargeScreenFullscreenMorphDirection.None }
        }
        withFrameNanos { }
        val activeView = playerViewState.value?.takeIf { it === playerView } ?: return@LaunchedEffect
        val expectedViewport = viewportPlacement.size
        wasFullscreenForSurfaceRebind = isFullscreen
        val pausedSurface = activeView.videoSurfaceView as? SurfaceView
        if (pausedSurface != null && pausedSurface.hasPausedSurfaceSize() &&
            pausedSurface.holder.surface.isValid && activeView.player === playerState.player
        ) {
            // 同一暂停输出无需先清空再挂载，视口同步仍由 VideoPlayerViewportSyncEffect 处理。
            playerState.player.setVideoSurfaceView(pausedSurface)
            return@LaunchedEffect
        }
        if (shouldUseAnime4kPipeline) {
            videoOutputRouter.rebindDirectSurfaceIfNeeded(expectedViewport)
        } else {
            val activeTexture = activeView.videoSurfaceView as? TextureView
            val playerAlreadyBound = activeView.player === playerState.player
            if (activeTexture != null && playerAlreadyBound && hasCurrentOutputFrameState != null) {
                // TextureView 随 movableContentOf 迁入新宿主时，先刷新目标视口，再等待 PlayerView 内部
                // onSurfaceTextureAvailable 自动交接新纹理并自然出帧；即使刚 reattach 时 isAvailable
                // 仍为 false 也不抢跑调用 setVideoTextureView，避免把刚接上或即将出帧的解码输出打黑。
                schedulePlayerViewViewportRefresh(
                    playerView = activeView,
                    resizeMode = activeView.resizeMode,
                    expectedWidth = expectedViewport.width,
                    expectedHeight = expectedViewport.height,
                    videoWidth = playerState.player.videoSize.width,
                    videoHeight = playerState.player.videoSize.height,
                    force = true,
                )
                val graceTimeoutMs = resolveFullscreenTextureNaturalRenderGraceMs(
                    playWhenReady = playerState.player.playWhenReady,
                )
                val textureSurfaceUsable = activeTexture.isAvailable &&
                    activeTexture.surfaceTexture?.isReleased != true
                val renderedNaturally = (textureSurfaceUsable && hasCurrentOutputFrameState.value) ||
                    withTimeoutOrNull(graceTimeoutMs) {
                        snapshotFlow {
                            hasCurrentOutputFrameState.value &&
                                activeTexture.isAvailable &&
                                activeTexture.surfaceTexture?.isReleased != true
                        }.first { it }
                    } == true
                val latestPlayer = playerState.player
                if (shouldSkipRedundantFullscreenTextureRebind(
                        isTextureSurface = true,
                        isSurfaceAvailable = activeTexture.isAvailable,
                        playerAlreadyBound = activeView.player === latestPlayer,
                        hasCurrentOutputFrame = renderedNaturally,
                        isPlaybackBufferingOrIdle = latestPlayer.playbackState == Player.STATE_BUFFERING ||
                            latestPlayer.playbackState == Player.STATE_IDLE,
                    )
                ) {
                    return@LaunchedEffect
                }
            }
            rebindPlayerSurfaceIfNeeded(
                playerView = activeView,
                player = playerState.player,
                expectedViewport = expectedViewport,
            )
        }
        val player = playerState.player
        if (shouldKickPlaybackAfterSurfaceRecovery(
                suppressionReason = player.playbackSuppressionReason,
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying,
                playbackState = player.playbackState,
                hasPlaybackResumeIntent = player.playWhenReady,
            )
        ) {
            player.play()
        }
        Logger.d("VideoPlayerSection") {
            "🎬 Fullscreen transition surface rebind: $previousFullscreen -> $isFullscreen, " +
                "surface=${activeView.videoSurfaceView?.javaClass?.simpleName}, viewport=$expectedViewport"
        }
    }

    // 合集/页内换片：bvid 或 Success 媒体就绪后强制重绑 surface，避免只听声音、画面黑屏。
    val successPlaybackIdentity = (uiState as? VideoPlaybackUiState.Success)?.let { success ->
        "${success.info.bvid}_${success.info.cid}_${success.playUrl.hashCode()}"
    }
    LaunchedEffect(
        bvid,
        successPlaybackIdentity,
        isPortraitFullscreen,
        playerState.player,
        videoOutputRouter,
        playerViewRef,
        shouldBindInlinePlayerView,
        isInPipMode
    ) {
        if (isPortraitFullscreen) {
            returningFromPortrait = true
            return@LaunchedEffect
        }
        if (returningFromPortrait) {
            val info = (uiState as? VideoPlaybackUiState.Success)?.info
            returningFromPortrait = !isInPipMode && info != null && matchesPortraitExitMedia(
                info.bvid, info.cid, playerState.player.currentMediaItem?.mediaId,
            )
        }
        if (shouldRebindInlineSurfaceAfterPortraitFullscreenExit(
                wasPortraitFullscreen = returningFromPortrait,
                isPortraitFullscreen = isPortraitFullscreen,
                shouldBindInlinePlayerView = shouldBindInlinePlayerView,
                hasPlayerView = playerViewRef != null,
            )
        ) {
            // AndroidView.update 已将共享播放器交给详情。等本次布局提交，仅补上未完成的绑定。
            withFrameNanos { }
            val view = playerViewState.value?.takeIf { it === playerViewRef } ?: return@LaunchedEffect
            returningFromPortrait = false
            if (!shouldUseAnime4kPipeline && view.player !== playerState.player) {
                rebindPlayerSurfaceIfNeeded(view, playerState.player, expectedViewport = viewportPlacement.size)
            }
            return@LaunchedEffect
        }
        var waitAttempts = 0
        while (isActive) {
            val player = playerState.player
            when (
                resolveMediaSwitchSurfaceRebindAction(
                    hasSuccessPlaybackIdentity = !successPlaybackIdentity.isNullOrBlank(),
                    shouldBindInlinePlayerView = shouldBindInlinePlayerView,
                    isInPipMode = isInPipMode,
                    hasPlayerView = playerViewRef != null,
                    mediaItemCount = player.mediaItemCount
                )
            ) {
                MediaSwitchSurfaceRebindAction.SKIP -> return@LaunchedEffect
                MediaSwitchSurfaceRebindAction.WAIT_FOR_OUTPUT -> {
                    if (waitAttempts >= MEDIA_SWITCH_SURFACE_REBIND_ATTEMPTS) {
                        Logger.w(
                            "VideoPlayerSection",
                            "⚠️ Media switch surface rebind timed out: " +
                                "bvid=$bvid identity=$successPlaybackIdentity"
                        )
                        return@LaunchedEffect
                    }
                    waitAttempts += 1
                    delay(MEDIA_SWITCH_SURFACE_REBIND_INTERVAL_MS)
                }
                MediaSwitchSurfaceRebindAction.REBIND -> break
            }
        }
        val player = playerState.player
        videoOutputRouter.update(
            playerView = playerViewRef,
            inputSurface = anime4kInputSurface,
            shouldBindDirectPlayerView = shouldBindInlinePlayerView,
            shouldUseAnime4K = shouldUseAnime4kPipeline
        )
        videoOutputRouter.rebindDirectSurfaceIfNeeded()
        if (
            shouldKickPlaybackAfterSurfaceRecovery(
                suppressionReason = player.playbackSuppressionReason,
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying,
                playbackState = player.playbackState,
                hasPlaybackResumeIntent = player.playWhenReady
            )
        ) {
            player.play()
        }
        Logger.d("VideoPlayerSection") {
            "🎬 In-page media switch surface rebind: bvid=$bvid identity=$successPlaybackIdentity"
        }

        // Some ROMs accept the first rebind while the new decoder output is not ready yet.
        // Audio and Compose gestures then continue normally, but no frame reaches PlayerView.
        // Retry only while the same keyed media identity is READY and still has no first-frame
        // callback. A new identity cancels this effect before it can touch the next video.
        repeat(MEDIA_SWITCH_SURFACE_RETRY_ATTEMPTS) { retryIndex ->
            delay(MEDIA_SWITCH_SURFACE_RETRY_INTERVAL_MS)
            val currentPlayer = playerState.player
            val hasRenderedFirstFrame = playerState.hasRenderedFirstFrame.value
            if (
                !hasRenderedFirstFrame &&
                currentPlayer.playWhenReady &&
                currentPlayer.playbackState == Player.STATE_BUFFERING
            ) {
                return@repeat
            }
            if (!shouldRetryMediaSwitchSurfaceRebind(
                    hasRenderedFirstFrame = hasRenderedFirstFrame,
                    shouldBindInlinePlayerView = shouldBindInlinePlayerView,
                    isInPipMode = isInPipMode,
                    hasPlayerView = playerViewRef != null,
                    playWhenReady = currentPlayer.playWhenReady,
                    playbackState = currentPlayer.playbackState
                )
            ) {
                return@LaunchedEffect
            }
            videoOutputRouter.update(
                playerView = playerViewRef,
                inputSurface = anime4kInputSurface,
                shouldBindDirectPlayerView = shouldBindInlinePlayerView,
                shouldUseAnime4K = shouldUseAnime4kPipeline
            )
            videoOutputRouter.rebindDirectSurfaceIfNeeded()
            Logger.w(
                "VideoPlayerSection",
                "⚠️ Retrying media-switch surface rebind ${retryIndex + 1}/" +
                    "$MEDIA_SWITCH_SURFACE_RETRY_ATTEMPTS: identity=$successPlaybackIdentity"
            )
        }
    }
}

/** 只在直出首帧时记录。SurfaceView 的底层缓冲区重建后，同一个 View 也需要重新确认。 */
internal class RenderedVideoOutput {
    var identity: Any? = null

    fun needsRebind(attachedToPlayer: Boolean, hasFrame: Boolean, current: Any?): Boolean =
        !attachedToPlayer || !hasFrame || current == null || identity != current
}

@Composable
internal fun VideoPlayerForegroundRecoveryEffects(
    ownsDirectOutput: Boolean,
    renderedOutput: RenderedVideoOutput,
    hasOutputFrame: State<Boolean>,
    bvid: String,
    playerState: VideoPlayerState,
    playerViewState: State<PlayerView?>,
    videoOutputRouter: VideoOutputRouter,
    danmakuManager: DanmakuManager,
    shouldBindInlinePlayerView: Boolean,
    isInPipMode: Boolean,
    predictiveBackCancelRecoveryGeneration: Int,
    foregroundRecoveryGeneration: Int,
    playbackIdentity: String,
    directVideoActive: Boolean,
    foregroundRecoveryNeedsSurface: () -> Boolean,
    hasRenderedFirstFrameSinceForegroundRecovery: () -> Boolean,
    foregroundRecoveryStartedAtMs: () -> Long,
    foregroundRecoveryStartPositionMs: () -> Long,
) {
    val playerViewRef by playerViewState
    // 取消事件属于当时的输出。重建宿主或同页换片不重放旧事件。
    var handledBackCancelRecovery by remember(bvid, playerState, playbackIdentity) {
        mutableIntStateOf(predictiveBackCancelRecoveryGeneration)
    }
    LaunchedEffect(
        predictiveBackCancelRecoveryGeneration,
        ownsDirectOutput,
        directVideoActive,
        playbackIdentity,
        playerViewRef,
        shouldBindInlinePlayerView,
        isInPipMode
    ) {
        if (predictiveBackCancelRecoveryGeneration == handledBackCancelRecovery) return@LaunchedEffect
        if (!shouldRecoverInlinePlayerAfterPredictiveBackCancel(
                recoveryGeneration = predictiveBackCancelRecoveryGeneration,
                hasPlayerView = playerViewRef != null,
                shouldBindInlinePlayerView = shouldBindInlinePlayerView,
                isInPipMode = isInPipMode,
            )
        ) {
            if (isInPipMode || !shouldBindInlinePlayerView) {
                handledBackCancelRecovery = predictiveBackCancelRecoveryGeneration
            }
            return@LaunchedEffect
        }
        // 直出等待当前页恢复活跃。增强管线和听视频只同步时间线，不把事件留给之后的直出。
        if (ownsDirectOutput && !directVideoActive) return@LaunchedEffect
        val view = playerViewRef ?: return@LaunchedEffect
        val player = playerState.player
        handledBackCancelRecovery = predictiveBackCancelRecoveryGeneration
        val rebind = ownsDirectOutput && renderedOutput.needsRebind(
            attachedToPlayer = view.isAttachedToWindow && view.player === player,
            hasFrame = hasOutputFrame.value,
            current = view.outputIdentity(),
        )
        if (rebind) {
            videoOutputRouter.rebindDirectSurfaceIfNeeded()
            if (shouldKickPlaybackAfterSurfaceRecovery(
                    suppressionReason = player.playbackSuppressionReason,
                    playWhenReady = player.playWhenReady,
                    isPlaying = player.isPlaying,
                    playbackState = player.playbackState,
                    hasPlaybackResumeIntent = true,
                )
            ) player.play()
        }
        danmakuManager.recoverAfterForeground(
            positionMs = player.currentPosition.coerceAtLeast(0L),
            playWhenReady = player.playWhenReady,
            playbackState = player.playbackState,
            preserveTimeline = true
        )
        Logger.d("VideoPlayerSection") {
            "↩️ Predictive back cancel: rebind=$rebind, " +
                "generation=$predictiveBackCancelRecoveryGeneration, pos=${player.currentPosition}"
        }
    }

    var handledGeneration by remember { mutableIntStateOf(0) }
    val directActive by rememberUpdatedState(directVideoActive)
    val currentIdentity by rememberUpdatedState(playbackIdentity)
    val currentPlayer by rememberUpdatedState(playerState.player)
    LaunchedEffect(
        foregroundRecoveryGeneration,
        playerViewRef,
        shouldBindInlinePlayerView,
        isInPipMode
    ) {
        if (foregroundRecoveryGeneration <= 0 || handledGeneration == foregroundRecoveryGeneration) return@LaunchedEffect
        if (!shouldStartForegroundSurfaceRecovery(
                hasPlayerView = playerViewRef != null,
                shouldBindInlinePlayerView = shouldBindInlinePlayerView,
                isInPipMode = isInPipMode,
                needsSurfaceRecovery = foregroundRecoveryNeedsSurface(),
                videoWidth = playerState.player.videoSize.width,
                videoHeight = playerState.player.videoSize.height
            )
        ) {
            return@LaunchedEffect
        }

        val player = playerState.player
        val pausedAtResume = !player.playWhenReady && directActive
        if (pausedAtResume) handledGeneration = foregroundRecoveryGeneration
        val media = player.currentMediaItem
        delay(FOREGROUND_SURFACE_RECOVERY_DELAY_MS)
        if (pausedAtResume) {
            val view = playerViewRef ?: return@LaunchedEffect
            if (!directActive || currentIdentity != playbackIdentity || currentPlayer !== player ||
                hasRenderedFirstFrameSinceForegroundRecovery() ||
                player.currentMediaItem != media
            ) return@LaunchedEffect
            recoverPausedVideoOutput(
                player = player,
                view = view,
                active = {
                    directActive && playerViewState.value === view &&
                        currentIdentity == playbackIdentity && currentPlayer === player
                },
                rebind = { videoOutputRouter.rebindDirectSurfaceIfNeeded() },
            )
            return@LaunchedEffect
        }
        playerViewRef?.let { playerView ->
            videoOutputRouter.rebindDirectSurfaceIfNeeded()
            Logger.d("VideoPlayerSection") {
                "🎬 Foreground recovery retry: surface=${playerView.videoSurfaceView?.javaClass?.simpleName}, " +
                    "pos=${player.currentPosition}, state=${player.playbackState}, playing=${player.isPlaying}"
            }
        }
        if (shouldKickPlaybackAfterSurfaceRecovery(
                suppressionReason = player.playbackSuppressionReason,
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying,
                playbackState = player.playbackState,
                hasPlaybackResumeIntent = true
            )
        ) {
            player.play()
            Logger.d("VideoPlayerSection") {
                "▶️ Foreground recovery kicked playback to rebuild render chain"
            }
        }
        danmakuManager.recoverAfterForeground(
            positionMs = player.currentPosition.coerceAtLeast(0L),
            playWhenReady = player.playWhenReady,
            playbackState = player.playbackState,
            preserveTimeline = !foregroundRecoveryNeedsSurface()
        )

        delay(FOREGROUND_SURFACE_RECOVERY_TIMEOUT_MS)
        if (!shouldLogForegroundSurfaceRecoveryTimeout(
                hasRenderedFirstFrameSinceRecovery = hasRenderedFirstFrameSinceForegroundRecovery(),
                playWhenReady = player.playWhenReady,
                playbackState = player.playbackState
            )
        ) {
            return@LaunchedEffect
        }

        val elapsedMs = (android.os.SystemClock.elapsedRealtime() - foregroundRecoveryStartedAtMs())
            .coerceAtLeast(0L)
        val advancedPositionMs = (player.currentPosition - foregroundRecoveryStartPositionMs())
            .coerceAtLeast(0L)
        Logger.w(
            "VideoPlayerSection",
            "⚠️ Foreground recovery still missing first frame after ${elapsedMs}ms: " +
                "state=${player.playbackState}, playing=${player.isPlaying}, playWhenReady=${player.playWhenReady}, " +
                "pos=${player.currentPosition}, advanced=${advancedPositionMs}, buffered=${player.bufferedPosition}, " +
                "surface=${playerViewRef?.videoSurfaceView?.javaClass?.simpleName}, viewAttached=${playerViewRef?.isAttachedToWindow}"
        )

        playerViewRef?.let { playerView ->
            videoOutputRouter.rebindDirectSurfaceIfNeeded()
        }
        if (shouldKickPlaybackAfterSurfaceRecovery(
                suppressionReason = player.playbackSuppressionReason,
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying,
                playbackState = player.playbackState,
                hasPlaybackResumeIntent = true
            )
        ) {
            player.play()
        }
    }
}

@Composable
internal fun VideoPlayerViewportSyncEffect(
    playerViewRef: PlayerView?,
    player: Player,
    viewportWidth: Int,
    viewportHeight: Int,
    targetResizeMode: Int,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    videoWidth: Int,
    videoHeight: Int,
    measuredPlayerViewportSize: State<IntSize>,
    viewportPlacement: PlayerViewportPlacement,
    isTransitionActive: Boolean,
) {
    DisposableEffect(playerViewRef, viewportPlacement) {
        val view = playerViewRef
        onDispose { view?.let(::cancelPlayerViewViewportRefresh) }
    }

    val fullscreenMotion = LocalLargeScreenInWindowFullscreenMotion.current
    val isLargeScreenFullscreenMorphActive = fullscreenMotion != null &&
        fullscreenMotion.direction != LargeScreenFullscreenMorphDirection.None
    val usesMeasuredFullscreenViewport =
        fullscreenMotion != null && isFullscreen && !isLargeScreenFullscreenMorphActive
    var wasLargeScreenFullscreenMorphActive by remember { mutableStateOf(false) }

    // 上滑全屏 / 比例切换 / 平板窗口内全屏缩放落定：容器尺寸与 resizeMode 可能不同步。
    // Media3 仅在 mode 变化时 remeasure；FILL 右下黑边多为旧 measure 或缩放层同步残留。
    LaunchedEffect(
        playerViewRef,
        player,
        viewportWidth,
        viewportHeight,
        targetResizeMode,
        isFullscreen,
        isPortraitFullscreen,
        videoWidth,
        videoHeight,
        measuredPlayerViewportSize,
        viewportPlacement,
        isTransitionActive,
        isLargeScreenFullscreenMorphActive,
        usesMeasuredFullscreenViewport,
    ) {
        val settledFromFullscreenMorph =
            wasLargeScreenFullscreenMorphActive && !isLargeScreenFullscreenMorphActive
        wasLargeScreenFullscreenMorphActive = isLargeScreenFullscreenMorphActive
        val playerView = playerViewRef ?: return@LaunchedEffect
        // Card morph / in-window fullscreen morph changes the visual bounds, not the playback viewport.
        // Recover once the gesture/animation settles, including cancelled back.
        if (isPortraitFullscreen || viewportPlacement.source == PlayerViewportSource.AwaitingPane ||
            isTransitionActive || isLargeScreenFullscreenMorphActive
        ) {
            cancelPlayerViewViewportRefresh(playerView)
            return@LaunchedEffect
        }
        var forceRefresh = settledFromFullscreenMorph
        // 分栏与全屏按播放区域实际放置尺寸同步，保留比例、黑边和侧栏避让。
        val usePlacement = viewportPlacement.source == PlayerViewportSource.Placed
        snapshotFlow {
            if (usePlacement) viewportPlacement.size else measuredPlayerViewportSize.value
        }.collect { measured ->
            val expectedViewport = when {
                usePlacement -> {
                    if (measured == IntSize.Zero) return@collect
                    measured
                }
                usesMeasuredFullscreenViewport -> IntSize(viewportWidth, viewportHeight)
                else -> IntSize.Zero
            }
            schedulePlayerViewViewportRefresh(
                playerView = playerView,
                resizeMode = targetResizeMode,
                expectedWidth = expectedViewport.width,
                expectedHeight = expectedViewport.height,
                videoWidth = videoWidth,
                videoHeight = videoHeight,
                force = forceRefresh,
            )
            forceRefresh = false
        }
    }
}

private class SurfaceOutputGenerationTracker : SurfaceHolder.Callback {
    var generation: Long = 0L
        private set

    override fun surfaceCreated(holder: SurfaceHolder) {
        generation += 1L
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        generation += 1L
    }
}

private fun SurfaceView.outputSurfaceGeneration(): Long {
    val tagId = com.android.purebilibili.R.id.video_player_surface_output_generation
    val existing = getTag(tagId) as? SurfaceOutputGenerationTracker
    if (existing != null) return existing.generation
    val created = SurfaceOutputGenerationTracker()
    setTag(tagId, created)
    holder.addCallback(created)
    return created.generation
}

// SurfaceView 的 Java 对象可以复用，通过公开 SurfaceHolder.Callback 追踪底层 Surface 重建代次。
internal fun PlayerView.outputIdentity(): Any? = when (val view = videoSurfaceView) {
    is SurfaceView -> view.holder.surface.takeIf { it.isValid }?.let {
        System.identityHashCode(it) to view.outputSurfaceGeneration()
    }
    is android.view.TextureView -> view.surfaceTexture?.takeUnless { it.isReleased }?.let { System.identityHashCode(it) }
    else -> null
}

internal fun shouldRestorePausedVideo(
    directVideo: Boolean,
    playWhenReady: Boolean,
    stopped: Boolean,
    outputLost: Boolean,
): Boolean = directVideo && !playWhenReady && (stopped || outputLost)

internal fun shouldRecoverMissingPausedOutput(
    sameOutput: Boolean,
    hasFrame: Boolean,
    playing: Boolean,
    advanced: Boolean,
): Boolean = sameOutput && !hasFrame && playing && advanced

/** 主线程调用。只观察本次输出，暂停和缓冲不计入首帧超时。 */
internal suspend fun recoverPausedVideoOutput(
    player: Player,
    view: PlayerView,
    active: () -> Boolean,
    rebind: () -> Unit,
) {
    if (!active()) return
    val media = player.currentMediaItem
    var playing by mutableStateOf(player.isPlaying)
    var finished by mutableStateOf(false)
    val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
        override fun onRenderedFirstFrame() {
            if (view.player === player && view.isAttachedToWindow) finished = true
        }
        override fun onMediaItemTransition(item: androidx.media3.common.MediaItem?, reason: Int) {
            finished = true
        }
    }
    player.addListener(listener)
    try {
        rebind()
        while (!finished && active()) {
            snapshotFlow { playing || finished || !active() }.first { it }
            if (finished || !active()) return
            val start = player.currentPosition
            val interrupted = withTimeoutOrNull(FOREGROUND_SURFACE_RECOVERY_TIMEOUT_MS) {
                snapshotFlow { !playing || finished || !active() }.first { it }
            }
            if (interrupted == true) continue
            if (shouldRecoverMissingPausedOutput(
                    sameOutput = active() && view.player === player && view.isShown &&
                        player.currentMediaItem == media,
                    hasFrame = finished,
                    playing = player.isPlaying,
                    advanced = player.currentPosition > start,
                )
            ) rebind()
            return
        }
    } finally {
        player.removeListener(listener)
    }
}
