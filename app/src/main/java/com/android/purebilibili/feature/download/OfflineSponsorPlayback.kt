@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.download

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.feature.plugin.LocalSponsorStore
import com.android.purebilibili.feature.plugin.SponsorBlockConfig
import com.android.purebilibili.feature.plugin.SponsorBlockDataSourceMode
import com.android.purebilibili.feature.plugin.SponsorBlockPlaybackSession
import com.android.purebilibili.feature.plugin.detectSponsorSegmentsFromViewPoints
import com.android.purebilibili.feature.plugin.resolvePlaybackSponsorSegments
import com.android.purebilibili.feature.video.viewmodel.resolveSponsorBlockSkipTargetPositionMs
import com.android.purebilibili.plugin.sdk.SkipAction
import com.android.purebilibili.core.ui.AppStatusPillBus

internal suspend fun resolveOfflineSponsorSegments(
    context: Context,
    task: DownloadTask,
    config: SponsorBlockConfig,
): List<SponsorSegment> {
    val remote = task.sponsorSnapshot
        ?.takeIf { config.dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY && it.serverBaseUrl == config.serverBaseUrl }
        ?.segments.orEmpty()
    if (config.dataSourceMode == SponsorBlockDataSourceMode.REMOTE_ONLY) {
        return resolvePlaybackSponsorSegments(remote, emptyList(), config)
    }
    val filteredRemote = LocalSponsorStore.filterSuppressed(context, task.bvid, task.cid, remote)
    val local = LocalSponsorStore.queryLocalSegments(
        context = context,
        bvid = task.bvid,
        cid = task.cid,
        videoDurationSeconds = task.duration.toFloat(),
        includeCommunityBackup = filteredRemote.isEmpty(),
    )
    val chapters = if (filteredRemote.isEmpty() && config.localAutoDetectEnabled && config.localDetectChaptersEnabled) {
        val detected = detectSponsorSegmentsFromViewPoints(task.viewPoints.orEmpty(), task.duration.toFloat())
        LocalSponsorStore.filterSuppressed(context, task.bvid, task.cid, detected)
    } else emptyList()
    return resolvePlaybackSponsorSegments(filteredRemote, local + chapters, config)
}

/** Uses the offline player's existing position updates and stays on its application thread. */
internal class OfflineSponsorPlayback(private val player: Player) {
    private var taskId: String? = null
    private val session = SponsorBlockPlaybackSession()
    private var mutedUntilMs: Long = 0L
    private var mutedSegmentId: String? = null
    private var originalVolume: Float? = null

    var markers by mutableStateOf<List<SponsorProgressMarker>>(emptyList())
        private set
    var segmentInfo by mutableStateOf<List<SponsorProgressMarker>>(emptyList())
        private set
    var manualSegment by mutableStateOf<SponsorSegment?>(null)
        private set

    fun configure(taskId: String, config: SponsorBlockConfig, segments: List<SponsorSegment>) {
        if (this.taskId != taskId) {
            clear()
            this.taskId = taskId
        }
        session.updateOfflineSegments(config, segments)
        markers = session.getProgressMarkers()
        segmentInfo = session.getSegmentInfo()
        manualSegment = manualSegment?.takeIf { active -> segments.any { it.UUID == active.UUID } }
        val mutedId = mutedSegmentId
        if (mutedId != null && segments.none { it.UUID == mutedId }) restoreVolume()
    }

    suspend fun onPosition(context: Context, positionMs: Long) {
        if (taskId == null || taskId != player.currentMediaItem?.mediaId) {
            restoreVolume()
            return
        }
        if (positionMs >= mutedUntilMs) restoreVolume()
        if (!player.isPlaying) return
        when (val action = session.onPositionUpdate(positionMs)) {
            is SkipAction.SkipTo -> {
                manualSegment = null
                skipTo(action.positionMs)
                if (action.showToast) AppStatusPillBus.showOrToast(context, action.reason)
            }
            is SkipAction.ShowButton -> manualSegment = session.getActiveSegment()
            is SkipAction.Mute -> {
                manualSegment = null
                if (originalVolume == null) originalVolume = player.volume
                mutedSegmentId = action.segmentId
                mutedUntilMs = action.untilMs
                player.volume = 0f
                if (action.showToast) AppStatusPillBus.showOrToast(context, action.reason)
            }
            else -> manualSegment = null
        }
    }

    fun onUserSeek(positionMs: Long) {
        restoreVolume()
        session.onUserSeek(positionMs)
        manualSegment = session.getActiveSegment()
    }

    fun onMediaChanging(nextTaskId: String) {
        if (taskId != nextTaskId) clear()
    }

    fun skip(segmentId: String) {
        val target = session.markAsSkipped(segmentId)?.endTimeMs ?: return
        if (target < player.currentPosition) {
            onUserSeek(target)
            session.markAsSkipped(segmentId)
        }
        manualSegment = null
        skipTo(target)
    }

    fun dismissPrompt() {
        manualSegment?.UUID?.let(session::markAsSkipped)
        manualSegment = null
    }

    fun clear() {
        restoreVolume()
        session.onVideoEnd()
        taskId = null
        markers = emptyList()
        segmentInfo = emptyList()
        manualSegment = null
    }

    private fun skipTo(positionMs: Long) {
        restoreVolume()
        player.seekTo(resolveSponsorBlockSkipTargetPositionMs(positionMs, player.duration))
    }

    private fun restoreVolume() {
        originalVolume?.let {
            player.volume = com.android.purebilibili.core.player.PlayerVolumeController
                .resolveRestoredVolume(it)
        }
        originalVolume = null
        mutedSegmentId = null
        mutedUntilMs = 0L
    }
}
