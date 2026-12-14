package com.android.purebilibili.feature.video.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.core.player.rememberVisiblePlaybackWorkActive
import com.android.purebilibili.feature.video.player.PlayerBackgroundPlaybackSessions

/** Layout changes and restored positions are never playback commands. */
@Composable
internal fun PlayerCollapsePlaybackEffect(
    state: InlinePortraitPlayerCollapseState,
    player: ExoPlayer,
    enabled: Boolean,
) {
    val visible = rememberVisiblePlaybackWorkActive()
    val active by rememberUpdatedState(enabled && visible)
    DisposableEffect(player, state) {
        val listener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                state.gestureGeneration++
                if (playWhenReady) state.autoPaused = false
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                state.autoPaused = false
                state.gestureGeneration++
            }
        }
        if (player.playWhenReady) state.autoPaused = false
        player.addListener(listener)
        state.onSettled = { collapsed ->
            if (shouldAutoPauseOnPlayerCollapse(active, collapsed, player.isPlaying)) {
                state.timerVersion = PlayerBackgroundPlaybackSessions.timerPauseVersion(player)
                state.autoPaused = true
                player.pause()
            } else if (!collapsed) {
                val resume = shouldAutoResumeOnPlayerExpand(
                    autoPauseEnabled = active,
                    isPlayerCollapsed = false,
                    wasAutoPausedByCollapse = state.autoPaused && !player.playWhenReady &&
                        player.playbackState != Player.STATE_ENDED &&
                        state.timerVersion == PlayerBackgroundPlaybackSessions.timerPauseVersion(player),
                )
                state.autoPaused = false
                if (resume) player.play()
            }
        }
        onDispose {
            state.onSettled = null
            player.removeListener(listener)
        }
    }
}
