package com.android.purebilibili.core.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

/** 可见阅读界面共用媒体时钟；暂停时只等待播放器事件，不持续轮询或创建逐帧任务。 */
@Composable
internal fun rememberPlaybackPosition(
    player: Player?,
    identity: Any,
    enabled: Boolean = true,
    timeline: PlaybackPositionTimeline? = null,
): State<Long> {
    // 字幕跟随可见窗口中的媒体时间，页面离屏或字幕关闭时撤销监听。
    val active = LocalVisualWorkAllowed.current && enabled
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val minimumLifecycle = rememberPlaybackWindowMinimumLifecycle()
    // 内容或播放器切换时重建 State，避免首帧沿用旧位置。
    val positionState = remember(player, identity) {
        mutableLongStateOf(player?.currentPosition?.coerceAtLeast(0L) ?: 0L)
    }
    LaunchedEffect(player, identity, active, lifecycle, minimumLifecycle, timeline) {
        positionState.longValue = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
        if (player == null || !active) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(minimumLifecycle) {
            val wake = Channel<Unit>(Channel.CONFLATED)
            val listener = object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    // 拖动、暂停/恢复、缓冲结束、倍速与媒体切换均立即重新取时。
                    positionState.longValue = player.currentPosition.coerceAtLeast(0L)
                    wake.trySend(Unit)
                }
            }
            player.addListener(listener)
            val startPosition = player.currentPosition
            var reportedAdvance = false
            Logger.d("PlaybackClock", "start identity=$identity position=$startPosition playing=${player.isPlaying} state=${player.playbackState}")
            try {
                while (isActive) {
                    val position = player.currentPosition.coerceAtLeast(0L)
                    positionState.longValue = position
                    if (!reportedAdvance && position > startPosition) {
                        reportedAdvance = true
                        Logger.d("PlaybackClock", "advancing identity=$identity position=$position")
                    }
                    if (player.isPlaying) {
                        val timeout = timeline?.updateDelayMs(position, player.playbackParameters.speed) ?: 100L
                        withTimeoutOrNull(timeout) { wake.receive() }
                    } else {
                        wake.receive()
                    }
                }
            } finally {
                Logger.d("PlaybackClock", "stop identity=$identity position=${player.currentPosition} advanced=$reportedAdvance")
                player.removeListener(listener)
                wake.close()
            }
        }
    }
    return positionState
}
