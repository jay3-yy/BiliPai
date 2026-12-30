package com.android.purebilibili.feature.video.ui.section

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.feature.screenshot.AppScreenshotGestureBlockState
import com.android.purebilibili.feature.video.playback.session.PlaybackSeekSessionState
import com.android.purebilibili.feature.video.playback.session.SEEK_PLAYBACK_RECOVERY_DELAY_MS
import com.android.purebilibili.feature.video.playback.session.expirePendingPlaybackSeek
import com.android.purebilibili.feature.video.playback.session.shouldAttemptPlaybackRecoveryAfterSeek
import com.android.purebilibili.feature.video.playback.session.syncPlaybackSeekSession
import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.feature.video.ui.components.resolveEndScreenCountdownSeconds
import com.android.purebilibili.feature.video.ui.overlay.observeVideoPlayerProgress
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

@Composable
internal fun VideoPlayerEndScreenCountdownEffect(
    player: Player,
    bvid: String,
    endScreenNextCountdownEnabled: Boolean,
    endScreenCountdownDismissed: Boolean,
    endScreenNextVideo: RelatedVideo?,
    isInPipMode: Boolean,
    playerPlaybackWorkAllowed: Boolean,
    lifecycleOwner: LifecycleOwner,
    playbackMinimumLifecycle: Lifecycle.State,
    onCountdownSecondsChange: (Int?) -> Unit,
) {
    LaunchedEffect(
        player,
        bvid,
        endScreenNextCountdownEnabled,
        endScreenCountdownDismissed,
        endScreenNextVideo,
        isInPipMode,
        playerPlaybackWorkAllowed,
        lifecycleOwner,
        playbackMinimumLifecycle,
    ) {
        if (!endScreenNextCountdownEnabled ||
            endScreenCountdownDismissed ||
            endScreenNextVideo == null ||
            isInPipMode ||
            !playerPlaybackWorkAllowed
        ) {
            onCountdownSecondsChange(null)
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(playbackMinimumLifecycle) {
            val events = Channel<Unit>(Channel.CONFLATED)
            val listener = object : Player.Listener {
                override fun onEvents(player: Player, playerEvents: Player.Events) {
                    events.trySend(Unit)
                }
            }
            player.addListener(listener)
            try {
                while (true) {
                    val duration = player.duration
                    val pos = player.currentPosition
                    val playing = player.isPlaying
                    val nextSeconds = if (playing) {
                        resolveEndScreenCountdownSeconds(
                            positionMs = pos,
                            durationMs = duration,
                        )
                    } else {
                        null
                    }
                    onCountdownSecondsChange(nextSeconds)
                    val sleepMs = when {
                        !playing || duration <= 0L -> null
                        nextSeconds != null -> 500L
                        else -> {
                            val remaining = (duration - pos.coerceAtLeast(0L)).coerceAtLeast(0L)
                            val speed = player.playbackParameters.speed
                                .takeIf { it.isFinite() && it > 0f }?.coerceIn(0.25f, 4f) ?: 1f
                            ((remaining - 10_000L) / speed).toLong().coerceIn(500L, 60_000L)
                        }
                    }
                    if (sleepMs == null) {
                        events.receive()
                    } else {
                        withTimeoutOrNull(sleepMs) { events.receive() }
                    }
                }
            } finally {
                player.removeListener(listener)
                events.close()
                onCountdownSecondsChange(null)
            }
        }
    }
}

@Composable
internal fun VideoPlayerPlaybackObservationEffect(
    player: Player,
    onBufferingChange: (Boolean) -> Unit,
    bufferingStartedAtMsProvider: () -> Long,
    onBufferingStartedAtMsChange: (Long) -> Unit,
    onObservedPlayWhenReadyChange: (Boolean) -> Unit,
    onObservedIsPlayingChange: (Boolean) -> Unit,
    onKeepVideoPlaybackAwakeChange: (Boolean) -> Unit,
    onObservedPlaybackSpeedChange: (Float) -> Unit,
) {
    DisposableEffect(player) {
        fun syncPlayerObservation() {
            onObservedPlayWhenReadyChange(player.playWhenReady)
            onObservedIsPlayingChange(player.isPlaying)
            onKeepVideoPlaybackAwakeChange(
                shouldKeepVideoPlaybackAwake(
                    playWhenReady = player.playWhenReady,
                    isPlaying = player.isPlaying,
                    playbackState = player.playbackState,
                )
            )
        }
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                onBufferingChange(playbackState == Player.STATE_BUFFERING)
                syncPlayerObservation()
                val now = SystemClock.elapsedRealtime()
                val startedAt = bufferingStartedAtMsProvider()
                if (playbackState == Player.STATE_BUFFERING) {
                    if (startedAt == 0L) {
                        onBufferingStartedAtMsChange(now)
                        Logger.d("VideoPlayerSection") {
                            "🎬 Playback buffering started: pos=${player.currentPosition}, " +
                                "buffered=${player.bufferedPosition}, playWhenReady=${player.playWhenReady}"
                        }
                    }
                } else if (startedAt != 0L) {
                    val bufferingDurationMs = (now - startedAt).coerceAtLeast(0L)
                    if (shouldLogPlaybackStall(
                            bufferingDurationMs = bufferingDurationMs,
                            playWhenReady = player.playWhenReady,
                            currentPositionMs = player.currentPosition,
                        )
                    ) {
                        val stateLabel = when (playbackState) {
                            Player.STATE_IDLE -> "空闲"
                            Player.STATE_BUFFERING -> "缓冲中"
                            Player.STATE_READY -> "就绪"
                            Player.STATE_ENDED -> "已结束"
                            else -> "未知"
                        }
                        Logger.w(
                            "VideoPlayerSection",
                            "播放卡顿已恢复：卡顿 ${bufferingDurationMs}ms, 状态=$stateLabel($playbackState), " +
                                "进度=${player.currentPosition}ms, 缓冲至=${player.bufferedPosition}ms, 倍速=${player.playbackParameters.speed}x",
                        )
                    }
                    onBufferingStartedAtMsChange(0L)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncPlayerObservation()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                syncPlayerObservation()
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                onObservedPlaybackSpeedChange(playbackParameters.speed)
            }
        }
        player.addListener(listener)
        onBufferingChange(player.playbackState == Player.STATE_BUFFERING)
        onObservedPlaybackSpeedChange(player.playbackParameters.speed)
        syncPlayerObservation()
        onDispose {
            player.removeListener(listener)
        }
    }
}

@Composable
internal fun VideoPlayerSpeedSafetyEffects(
    player: Player,
    observedPlaybackSpeed: Float,
    longPressSpeedLocked: Boolean,
    lockedLongPressSpeed: Float,
    isLongPressing: Boolean,
    currentAudioQuality: Int,
    onPlaybackSpeedChange: (Float) -> Boolean,
) {
    LaunchedEffect(observedPlaybackSpeed, longPressSpeedLocked, lockedLongPressSpeed, isLongPressing) {
        if (shouldReapplyLockedLongPressSpeed(
                longPressSpeedLocked = longPressSpeedLocked,
                isLongPressing = isLongPressing,
                observedPlaybackSpeed = observedPlaybackSpeed,
                lockedLongPressSpeed = lockedLongPressSpeed,
            )
        ) {
            if (!onPlaybackSpeedChange(lockedLongPressSpeed)) {
                player.playbackParameters = resolveSpeedSafePlaybackParameters(
                    requestedSpeed = lockedLongPressSpeed,
                    currentAudioQuality = currentAudioQuality,
                )
            }
        }
    }

    LaunchedEffect(player, currentAudioQuality) {
        val currentParameters = player.playbackParameters
        val safeParameters = resolveSpeedSafePlaybackParameters(
            requestedSpeed = currentParameters.speed,
            currentAudioQuality = currentAudioQuality,
        )
        if (
            abs(currentParameters.speed - safeParameters.speed) > 0.001f ||
            abs(currentParameters.pitch - safeParameters.pitch) > 0.001f
        ) {
            player.playbackParameters = safeParameters
        }
    }
}

@Composable
internal fun VideoPlayerScreenLockEffects(
    context: Context,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    isPortraitFullscreen: Boolean,
    isScreenLocked: Boolean,
    showControlsState: MutableState<Boolean>,
    latestFullscreenForOrientationRestoreProvider: () -> Boolean,
    onClearScreenLock: () -> Unit,
    onDismissFullscreenRelatedDrawer: () -> Unit,
) {
    LaunchedEffect(isFullscreen, isInPipMode, isPortraitFullscreen, isScreenLocked) {
        if (shouldClearPlayerScreenLock(
                isFullscreen = isFullscreen,
                isInPipMode = isInPipMode,
                isPortraitFullscreen = isPortraitFullscreen,
            ) && isScreenLocked
        ) {
            onClearScreenLock()
        }
        if (!isFullscreen || isInPipMode || isScreenLocked) {
            onDismissFullscreenRelatedDrawer()
        }
    }
    LaunchedEffect(isScreenLocked, showControlsState) {
        if (!isScreenLocked) return@LaunchedEffect
        snapshotFlow { showControlsState.value }.collectLatest { visible ->
            if (visible) {
                delay(2_000L)
                showControlsState.value = false
            }
        }
    }
    val latestInPipMode by rememberUpdatedState(isInPipMode)
    val latestPortraitFullscreen by rememberUpdatedState(isPortraitFullscreen)
    DisposableEffect(isFullscreen, isScreenLocked) {
        val shouldBlockAppScreenshot = isFullscreen && isScreenLocked
        val lockedActivity = if (shouldBlockAppScreenshot) {
            generateSequence(context) { current ->
                (current as? ContextWrapper)?.baseContext
            }.filterIsInstance<Activity>().firstOrNull()
        } else {
            null
        }
        val previousRequestedOrientation = lockedActivity?.requestedOrientation

        if (shouldBlockAppScreenshot) {
            lockedActivity?.applyPlayerRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED)
        }
        AppScreenshotGestureBlockState.fullscreenPlayerLocked = shouldBlockAppScreenshot
        onDispose {
            // 因退出全屏或切入 PiP/竖屏全屏而 dispose 时不得恢复快照的横屏方向：退出路径刚写入
            // PORTRAIT，恢复 SENSOR_LANDSCAPE 会让界面跳回横屏。只有仍在全屏内
            // （用户仅关闭锁定）才回滚到锁定前的方向。
            if (
                lockedActivity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LOCKED &&
                previousRequestedOrientation != null &&
                latestFullscreenForOrientationRestoreProvider() &&
                !latestInPipMode &&
                !latestPortraitFullscreen
            ) {
                lockedActivity.applyPlayerRequestedOrientation(previousRequestedOrientation)
            }
            if (shouldBlockAppScreenshot) {
                AppScreenshotGestureBlockState.fullscreenPlayerLocked = false
            }
        }
    }
}

@Composable
internal fun VideoPlayerSeekProgressAndRecoveryEffects(
    player: Player,
    bvid: String,
    currentSeekSessionCid: Long,
    lifecycleOwner: LifecycleOwner,
    playerPlaybackWorkAllowed: Boolean,
    playbackMinimumLifecycle: Lifecycle.State,
    showControlsState: MutableState<Boolean>,
    sharedSeekSessionState: MutableState<PlaybackSeekSessionState>,
    pendingSeekPosition: Long?,
    latestSuppressTransientOverlays: State<Boolean>,
    latestGestureVisible: State<Boolean>,
) {
    LaunchedEffect(
        player,
        bvid,
        currentSeekSessionCid,
        lifecycleOwner,
        playerPlaybackWorkAllowed,
        playbackMinimumLifecycle,
        showControlsState,
    ) {
        if (!playerPlaybackWorkAllowed) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(playbackMinimumLifecycle) {
            snapshotFlow {
                val session = sharedSeekSessionState.value
                val pending = session.pendingSeekPositionMs != null
                val needed = !latestSuppressTransientOverlays.value && shouldPollVideoPlayerProgress(
                    controlsVisible = showControlsState.value,
                    gestureVisible = latestGestureVisible.value,
                    isSliderMoving = session.isSliderMoving,
                    hasPendingSeek = pending,
                )
                needed to pending
            }.collectLatest { (needed, pending) ->
                if (!needed) return@collectLatest
                // A pending seek needs temporary recovery ticks even while paused. Ordinary
                // paused controls wait for player events; hidden controls own no sampler.
                observeVideoPlayerProgress(
                    player = player,
                    videoDuration = 0L,
                    pollingIntervalMs = 200L,
                    pollWhilePaused = pending,
                ) { progress ->
                    sharedSeekSessionState.value = syncPlaybackSeekSession(
                        state = sharedSeekSessionState.value,
                        playbackPositionMs = progress.current,
                        hasPlaybackResumedAfterPendingSeek = player.isPlaying,
                        playbackEnded = player.playbackState == Player.STATE_ENDED,
                    )
                }
            }
        }
    }

    LaunchedEffect(
        pendingSeekPosition,
        player.playWhenReady,
        player.isPlaying,
        player.playbackState,
    ) {
        if (!shouldAttemptPlaybackRecoveryAfterSeek(
                state = sharedSeekSessionState.value,
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying,
                playbackState = player.playbackState,
            )
        ) {
            return@LaunchedEffect
        }

        repeat(3) { attempt ->
            delay(SEEK_PLAYBACK_RECOVERY_DELAY_MS)
            if (!shouldAttemptPlaybackRecoveryAfterSeek(
                    state = sharedSeekSessionState.value,
                    playWhenReady = player.playWhenReady,
                    isPlaying = player.isPlaying,
                    playbackState = player.playbackState,
                )
            ) {
                return@LaunchedEffect
            }
            if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
                player.prepare()
            }
            player.playWhenReady = true
            player.play()
            Logger.d("VideoPlayerSection") {
                "▶️ Seek recovery attempt=${attempt + 1}: state=${player.playbackState}, " +
                    "playWhenReady=${player.playWhenReady}, playing=${player.isPlaying}, pos=${player.currentPosition}"
            }
        }
        if (sharedSeekSessionState.value.pendingSeekPositionMs != null && !player.isPlaying) {
            sharedSeekSessionState.value = expirePendingPlaybackSeek(
                state = sharedSeekSessionState.value,
                playbackPositionMs = player.currentPosition,
            )
        }
    }
}

@Composable
internal fun VideoPlayerEndDrawerEffects(
    endDrawerRequestKey: Int,
    isFullscreen: Boolean,
    orientation: Int,
    showEndDrawer: Boolean,
    landscapeCommentPanelVisible: Boolean,
    onOpenEndDrawerWithDefaultTab: () -> Unit,
    onDismissEndDrawer: () -> Unit,
    onHideControls: () -> Unit,
) {
    LaunchedEffect(endDrawerRequestKey) {
        if (endDrawerRequestKey > 0) {
            onOpenEndDrawerWithDefaultTab()
        }
    }
    LaunchedEffect(isFullscreen, orientation) {
        val isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE
        if (!isFullscreen || !isLandscape) {
            onDismissEndDrawer()
        }
    }
    // 两种材质共用：横屏侧栏打开时收起控件，保留之后手动唤出控件的能力。
    LaunchedEffect(isFullscreen, orientation, showEndDrawer, landscapeCommentPanelVisible) {
        if (isFullscreen &&
            orientation == Configuration.ORIENTATION_LANDSCAPE &&
            (showEndDrawer || landscapeCommentPanelVisible)
        ) {
            onHideControls()
        }
    }
}

@Composable
internal fun VideoPlayerSmoothCoverRevealEffects(
    currentPlaybackIdentity: String,
    player: Player,
    bvid: String,
    canRevealFirstFrame: Boolean,
    isFirstFrameRenderedProvider: () -> Boolean,
    hasStartedSmoothReveal: Boolean,
    onHasStartedSmoothRevealChange: (Boolean) -> Unit,
    hasSurfaceRevealSettled: Boolean,
    onHasSurfaceRevealSettledChange: (Boolean) -> Unit,
    isPlayerSurfaceReady: Boolean,
    forceCoverDuringReturnAnimation: Boolean,
    keepCoverForManualStart: Boolean,
    playerSurfaceAlpha: State<Float>,
) {
    val latestCanRevealFirstFrame by rememberUpdatedState(canRevealFirstFrame)
    LaunchedEffect(
        currentPlaybackIdentity,
        player,
        canRevealFirstFrame,
        forceCoverDuringReturnAnimation,
        keepCoverForManualStart,
    ) {
        if (
            shouldResetSmoothCoverReveal(
                forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
                shouldKeepCoverForManualStart = keepCoverForManualStart,
            )
        ) {
            onHasStartedSmoothRevealChange(false)
            return@LaunchedEffect
        }
        if (!canRevealFirstFrame || hasStartedSmoothReveal) return@LaunchedEffect
        // Let the rendered first frame reach a draw boundary instead of adding an
        // arbitrary 96ms hold on top of the card's spatial motion.
        withFrameNanos { }
        if (latestCanRevealFirstFrame && isFirstFrameRenderedProvider()) {
            onHasStartedSmoothRevealChange(true)
            android.util.Log.d("VideoPlayerCover", "✨ Smooth cover reveal committed for bvid=$bvid")
        }
    }
    // Observe the animated alpha rather than a parallel timer. Cancellation, duration-scale
    // changes and a late animation start must never uncover a partially transparent plane.
    LaunchedEffect(
        currentPlaybackIdentity,
        player,
        hasStartedSmoothReveal,
        isPlayerSurfaceReady,
        forceCoverDuringReturnAnimation,
        keepCoverForManualStart,
    ) {
        if (!hasStartedSmoothReveal || !isPlayerSurfaceReady ||
            forceCoverDuringReturnAnimation || keepCoverForManualStart
        ) {
            onHasSurfaceRevealSettledChange(false)
            return@LaunchedEffect
        }
        if (hasSurfaceRevealSettled) return@LaunchedEffect
        snapshotFlow {
            shouldFinishVideoPlayerSurfaceReveal(
                hasStartedSmoothReveal = hasStartedSmoothReveal,
                isPlayerSurfaceReady = isPlayerSurfaceReady,
                surfaceAlpha = playerSurfaceAlpha.value,
            )
        }.first { it }
        // Keep the underlay through the draw boundary that applies the opaque endpoint.
        withFrameNanos { }
        onHasSurfaceRevealSettledChange(true)
    }
}
