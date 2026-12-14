package com.android.purebilibili.feature.video.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import com.android.purebilibili.R
import com.android.purebilibili.feature.video.ui.overlay.resolveOverlayPlaybackButtonPlayingState
import com.android.purebilibili.feature.video.usecase.pausePlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.playPlayerFromUserAction

/** 只控制画面与弹幕工作，不能改变播放器的生命周期或播放意图。 */
internal val LocalInlinePlayerCovered = compositionLocalOf { false }

internal enum class CollapsedToolbarStage { Hidden, Fading, Covered }

@Composable
internal fun rememberCollapsedToolbarStage(
    progress: State<Float>,
    heightDp: Float,
    blocked: Boolean,
): State<CollapsedToolbarStage> = remember(progress, heightDp, blocked) {
    derivedStateOf {
        when {
            !shouldShowCollapsedPlayerPlayToolbar(progress.value, heightDp, blocked) -> CollapsedToolbarStage.Hidden
            canInteractWithCollapsedPlayerPlayToolbar(progress.value) -> CollapsedToolbarStage.Covered
            else -> CollapsedToolbarStage.Fading
        }
    }
}

internal enum class CollapsedPlayerAction(val label: Int) {
    Pause(R.string.w10v_playing_now),
    Resume(R.string.w10v_continue_playing),
    Replay(R.string.w11_replay),
    Start(R.string.w10v_play_now),
}

internal fun resolveCollapsedPlayerAction(
    isPlaying: Boolean,
    playWhenReady: Boolean,
    playbackState: Int,
    positionMs: Long,
): CollapsedPlayerAction = when {
    playbackState == Player.STATE_ENDED -> CollapsedPlayerAction.Replay
    resolveOverlayPlaybackButtonPlayingState(isPlaying, playWhenReady, playbackState) -> CollapsedPlayerAction.Pause
    positionMs > 0L -> CollapsedPlayerAction.Resume
    else -> CollapsedPlayerAction.Start
}

private fun Player.collapsedAction() =
    resolveCollapsedPlayerAction(isPlaying, playWhenReady, playbackState, currentPosition)

@Composable
internal fun rememberCollapsedPlayerAction(player: Player): CollapsedPlayerAction {
    var action by remember(player) { mutableStateOf(player.collapsedAction()) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                action = player.collapsedAction()
            }
        }
        player.addListener(listener)
        action = player.collapsedAction()
        onDispose { player.removeListener(listener) }
    }
    return action
}

internal fun performCollapsedPlayerAction(player: Player, collapse: InlinePortraitPlayerCollapseState) {
    if (player.collapsedAction() == CollapsedPlayerAction.Pause) {
        pausePlayerFromUserAction(player)
    } else {
        collapse.restore()
        playPlayerFromUserAction(player)
    }
}
