@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.bangumi.ui.player

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.ui.section.FOREGROUND_SURFACE_RECOVERY_DELAY_MS
import com.android.purebilibili.feature.video.ui.section.FOREGROUND_SURFACE_RECOVERY_TIMEOUT_MS
import com.android.purebilibili.feature.video.ui.section.VideoOutputRouter
import com.android.purebilibili.feature.video.ui.section.outputIdentity
import com.android.purebilibili.feature.video.ui.section.recoverPausedVideoOutput
import com.android.purebilibili.feature.video.ui.section.shouldKickPlaybackAfterSurfaceRecovery
import com.android.purebilibili.feature.video.ui.section.shouldLogForegroundSurfaceRecoveryTimeout
import com.android.purebilibili.feature.video.ui.section.shouldRebindPlayerSurfaceOnForeground
import com.android.purebilibili.feature.video.ui.section.shouldRestorePausedVideo
import kotlinx.coroutines.delay

internal data class BangumiForegroundResumeDecision(
    val shouldRebindImmediately: Boolean,
    val shouldRunDelayedRecovery: Boolean,
    val isPausedRecovery: Boolean,
    val preserveDanmakuTimeline: Boolean,
)

internal fun resolveBangumiForegroundResumeDecision(
    hasPlayerView: Boolean,
    isDirectVideoActive: Boolean,
    isInPipMode: Boolean,
    needsMiniPlayerSurfaceRecovery: Boolean,
    stoppedInBackground: Boolean,
    outputLost: Boolean,
    playWhenReady: Boolean,
    videoWidth: Int,
    videoHeight: Int,
): BangumiForegroundResumeDecision {
    if (!hasPlayerView || !isDirectVideoActive || isInPipMode) {
        return BangumiForegroundResumeDecision(
            shouldRebindImmediately = false,
            shouldRunDelayedRecovery = false,
            isPausedRecovery = false,
            preserveDanmakuTimeline = true,
        )
    }
    val surfaceNeedsRecovery = needsMiniPlayerSurfaceRecovery || stoppedInBackground || outputLost
    val pausedRecovery = shouldRestorePausedVideo(
        directVideo = true,
        playWhenReady = playWhenReady,
        stopped = stoppedInBackground,
        outputLost = outputLost || needsMiniPlayerSurfaceRecovery,
    )
    val shouldRebind = shouldRebindPlayerSurfaceOnForeground(
        hasPlayerView = true,
        isInPipMode = false,
        videoWidth = videoWidth,
        videoHeight = videoHeight,
        needsSurfaceRecovery = surfaceNeedsRecovery,
    )
    return BangumiForegroundResumeDecision(
        shouldRebindImmediately = shouldRebind,
        shouldRunDelayedRecovery = shouldRebind || pausedRecovery,
        isPausedRecovery = pausedRecovery,
        preserveDanmakuTimeline = !needsMiniPlayerSurfaceRecovery,
    )
}

@Composable
internal fun BangumiPlayerForegroundRecoveryEffect(
    context: Context,
    lifecycleOwner: LifecycleOwner,
    exoPlayer: ExoPlayer,
    playbackIdentity: String,
    playerViewState: State<PlayerView?>,
    videoOutputRouter: VideoOutputRouter,
    danmakuManager: DanmakuManager,
    directVideoActive: Boolean,
    isInPipMode: Boolean,
) {
    val latestPlayer by rememberUpdatedState(exoPlayer)
    val latestIdentity by rememberUpdatedState(playbackIdentity)
    val latestDirectVideoActive by rememberUpdatedState(directVideoActive)
    val latestIsInPipMode by rememberUpdatedState(isInPipMode)
    val latestRouter by rememberUpdatedState(videoOutputRouter)
    val latestDanmakuManager by rememberUpdatedState(danmakuManager)

    var recoveryGeneration by remember { mutableIntStateOf(0) }
    var recoveryNeedsSurface by remember { mutableStateOf(false) }
    var recoveryPausedMode by remember { mutableStateOf(false) }
    var recoveryStartedAtMs by remember { mutableLongStateOf(0L) }
    var recoveryStartPositionMs by remember { mutableLongStateOf(0L) }
    var renderedFirstFrameSinceRecovery by remember { mutableStateOf(false) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                renderedFirstFrameSinceRecovery = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    DisposableEffect(lifecycleOwner) {
        var hasObservedPause = false
        var stoppedInBackground = false
        var pausedOutput: Any? = null
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    hasObservedPause = true
                    stoppedInBackground = false
                    pausedOutput = playerViewState.value?.outputIdentity()
                }
                Lifecycle.Event.ON_STOP -> {
                    stoppedInBackground = true
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (!hasObservedPause) return@LifecycleEventObserver
                    hasObservedPause = false
                    val wasStopped = stoppedInBackground
                    stoppedInBackground = false

                    val player = latestPlayer
                    val view = playerViewState.value
                    val needsMiniPlayerSurfaceRecovery = MiniPlayerManager.getInstance(context)
                        .consumeForegroundSurfaceRecoveryNeed()
                    val currentOutput = view?.outputIdentity()
                    val outputLost = pausedOutput == null ||
                        pausedOutput != currentOutput ||
                        view?.player !== player
                    val decision = resolveBangumiForegroundResumeDecision(
                        hasPlayerView = view != null,
                        isDirectVideoActive = latestDirectVideoActive,
                        isInPipMode = latestIsInPipMode,
                        needsMiniPlayerSurfaceRecovery = needsMiniPlayerSurfaceRecovery,
                        stoppedInBackground = wasStopped,
                        outputLost = outputLost,
                        playWhenReady = player.playWhenReady,
                        videoWidth = player.videoSize.width,
                        videoHeight = player.videoSize.height,
                    )
                    if (decision.shouldRebindImmediately && view != null) {
                        latestRouter.update(
                            playerView = view,
                            inputSurface = null,
                            shouldBindDirectPlayerView = true,
                            shouldUseAnime4K = false,
                        )
                        latestRouter.rebindDirectSurfaceIfNeeded()
                        Logger.d("BangumiPlayer") {
                            "🎬 ON_RESUME surface rebind applied (miniNeeds=$needsMiniPlayerSurfaceRecovery, " +
                                "stopped=$wasStopped, outputLost=$outputLost)"
                        }
                    }
                    if (decision.shouldRebindImmediately && shouldKickPlaybackAfterSurfaceRecovery(
                            suppressionReason = player.playbackSuppressionReason,
                            playWhenReady = player.playWhenReady,
                            isPlaying = player.isPlaying,
                            playbackState = player.playbackState,
                            hasPlaybackResumeIntent = true,
                        )
                    ) {
                        player.play()
                    }
                    if (decision.shouldRunDelayedRecovery) {
                        renderedFirstFrameSinceRecovery = false
                        recoveryNeedsSurface = needsMiniPlayerSurfaceRecovery || wasStopped || outputLost
                        recoveryPausedMode = decision.isPausedRecovery
                        recoveryStartedAtMs = SystemClock.elapsedRealtime()
                        recoveryStartPositionMs = player.currentPosition.coerceAtLeast(0L)
                        recoveryGeneration++
                    }
                    if (!latestIsInPipMode) {
                        latestDanmakuManager.recoverAfterForeground(
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            playWhenReady = player.playWhenReady,
                            playbackState = player.playbackState,
                            preserveTimeline = decision.preserveDanmakuTimeline,
                        )
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var handledGeneration by remember { mutableIntStateOf(0) }
    LaunchedEffect(recoveryGeneration, playerViewState.value, directVideoActive, isInPipMode) {
        if (recoveryGeneration <= 0 || handledGeneration == recoveryGeneration) return@LaunchedEffect
        if (!directVideoActive || isInPipMode) return@LaunchedEffect
        val view = playerViewState.value ?: return@LaunchedEffect
        val player = latestPlayer
        val capturedIdentity = latestIdentity
        val media = player.currentMediaItem
        handledGeneration = recoveryGeneration

        delay(FOREGROUND_SURFACE_RECOVERY_DELAY_MS)
        if (!latestDirectVideoActive || latestIsInPipMode ||
            playerViewState.value !== view || latestPlayer !== player ||
            latestIdentity != capturedIdentity || player.currentMediaItem != media
        ) {
            return@LaunchedEffect
        }

        if (recoveryPausedMode && !player.playWhenReady) {
            if (renderedFirstFrameSinceRecovery) return@LaunchedEffect
            recoverPausedVideoOutput(
                player = player,
                view = view,
                active = {
                    latestDirectVideoActive && !latestIsInPipMode &&
                        playerViewState.value === view &&
                        latestPlayer === player &&
                        latestIdentity == capturedIdentity
                },
                rebind = { latestRouter.rebindDirectSurfaceIfNeeded() },
            )
            return@LaunchedEffect
        }

        if (!renderedFirstFrameSinceRecovery && recoveryNeedsSurface) {
            latestRouter.rebindDirectSurfaceIfNeeded()
            if (shouldKickPlaybackAfterSurfaceRecovery(
                    suppressionReason = player.playbackSuppressionReason,
                    playWhenReady = player.playWhenReady,
                    isPlaying = player.isPlaying,
                    playbackState = player.playbackState,
                    hasPlaybackResumeIntent = true,
                )
            ) {
                player.play()
            }
        }

        delay(FOREGROUND_SURFACE_RECOVERY_TIMEOUT_MS)
        if (!latestDirectVideoActive || latestIsInPipMode ||
            playerViewState.value !== view || latestPlayer !== player ||
            latestIdentity != capturedIdentity || player.currentMediaItem != media
        ) {
            return@LaunchedEffect
        }
        if (!shouldLogForegroundSurfaceRecoveryTimeout(
                hasRenderedFirstFrameSinceRecovery = renderedFirstFrameSinceRecovery,
                playWhenReady = player.playWhenReady,
                playbackState = player.playbackState,
            )
        ) {
            return@LaunchedEffect
        }
        val elapsedMs = (SystemClock.elapsedRealtime() - recoveryStartedAtMs).coerceAtLeast(0L)
        val advancedMs = (player.currentPosition - recoveryStartPositionMs).coerceAtLeast(0L)
        Logger.w(
            "BangumiPlayer",
            "⚠️ Foreground recovery still missing first frame after ${elapsedMs}ms: " +
                "state=${player.playbackState}, playing=${player.isPlaying}, pos=${player.currentPosition}, " +
                "advanced=$advancedMs, surface=${view.videoSurfaceView?.javaClass?.simpleName}"
        )
        latestRouter.rebindDirectSurfaceIfNeeded()
        if (shouldKickPlaybackAfterSurfaceRecovery(
                suppressionReason = player.playbackSuppressionReason,
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying,
                playbackState = player.playbackState,
                hasPlaybackResumeIntent = true,
            )
        ) {
            player.play()
        }
    }
}
