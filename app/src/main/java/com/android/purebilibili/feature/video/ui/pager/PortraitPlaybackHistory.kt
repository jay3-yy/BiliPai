package com.android.purebilibili.feature.video.ui.pager

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.media3.common.Player
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.refresh.HistoryRefreshBus
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.data.repository.HistoryRepository
import com.android.purebilibili.data.repository.WatchHistoryAccountScope
import com.android.purebilibili.data.repository.watchHistoryAccountScope
import com.android.purebilibili.feature.video.playback.session.PlaybackHistorySession
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Composable
internal fun rememberPortraitPlaybackHistory(context: Context, player: Player): PortraitPlaybackHistory {
    val history = remember(context, player) { PortraitPlaybackHistory(context.applicationContext, player) }
    DisposableEffect(player, history) {
        player.addListener(history)
        onDispose {
            history.flush()
            player.removeListener(history)
        }
    }
    return history
}

/** Tracks only media committed by the portrait pager. Call on the player thread. */
internal class PortraitPlaybackHistory(
    private val context: Context,
    private val player: Player,
) : Player.Listener {
    private class Entry(
        val bvid: String,
        val cid: Long,
        val aid: Long,
        val mediaId: String,
        val account: WatchHistoryAccountScope,
    ) {
        var startTsSec = 0L
        var lastSubmittedPositionMs: Long? = null
    }

    private val session = PlaybackHistorySession()
    private val reportLock = Mutex()
    private var entry: Entry? = null

    fun bind(bvid: String, cid: Long, aid: Long, mediaId: String) {
        if (SettingsManager.isPrivacyModeEnabledSync(context)) {
            entry = null
            return
        }
        val account = watchHistoryAccountScope()
        val previous = entry
        if (previous != null && previous.mediaId == mediaId && previous.account == account) return
        entry = Entry(bvid, cid, aid, mediaId, account)
        session.bindMedia(bvid, cid)
    }

    override fun onEvents(player: Player, events: Player.Events) {
        val current = entry ?: return
        if (player.currentMediaItem?.mediaId != current.mediaId) return
        if (player.isPlaying) {
            if (current.startTsSec == 0L) current.startTsSec = System.currentTimeMillis() / 1000L
            session.onIsPlayingChanged(true)
        } else if (events.contains(Player.EVENT_IS_PLAYING_CHANGED) || player.playbackState == Player.STATE_ENDED) {
            flush()
        }
    }

    fun flush() {
        val current = entry ?: return
        if (player.currentMediaItem?.mediaId != current.mediaId ||
            SettingsManager.isPrivacyModeEnabledSync(context) || watchHistoryAccountScope() != current.account
        ) return
        val progress = session.captureProgress(
            current.bvid, current.cid, player.currentPosition, player.duration,
            playbackEnded = player.playbackState == Player.STATE_ENDED,
        ) ?: return
        if (current.lastSubmittedPositionMs == progress.positionMs) return
        current.lastSubmittedPositionMs = progress.positionMs
        val startTsSec = current.startTsSec
        AppScope.mainScope.launch {
            reportLock.withLock {
                HistoryRepository.reportVideoProgress(
                    aid = current.aid,
                    cid = progress.cid,
                    progressMs = progress.positionMs,
                    durationMs = progress.durationMs,
                    startTsSec = startTsSec,
                    expectedAccount = current.account,
                ).onSuccess {
                    HistoryRefreshBus.notifyChanged()
                }.onFailure {
                    if (current.lastSubmittedPositionMs == progress.positionMs) {
                        current.lastSubmittedPositionMs = null
                    }
                }
            }
        }
    }
}
