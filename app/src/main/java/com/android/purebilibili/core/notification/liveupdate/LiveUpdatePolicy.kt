package com.android.purebilibili.core.notification.liveupdate

import android.os.Build
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal object LiveUpdateColors {
    const val BILI_PINK: Int = 0xFFFB7299.toInt()
    const val BILI_BLUE: Int = 0xFF00AEEC.toInt()
    const val BUFFER_BLUE: Int = 0xFF7CCDF5.toInt()
    const val MERGE_AMBER: Int = 0xFFFF9800.toInt()
    const val SUCCESS_GREEN: Int = 0xFF2EBD85.toInt()
    const val SLEEP_INDIGO: Int = 0xFF7B61FF.toInt()
    const val FADE_CORAL: Int = 0xFFFF8A65.toInt()
    const val TRACK_MUTED: Int = 0x408A94A6
}

internal data class LiveUpdateProgressSegment(
    val length: Int,
    val colorArgb: Int,
)

internal data class LiveUpdateProgressPoint(
    val position: Int,
    val colorArgb: Int,
)

internal data class LiveUpdateDownloadState(
    val title: String,
    val progressPercent: Int,
    val remainingCount: Int = 0,
    val paused: Boolean = false,
    val taskId: String? = null,
    val merging: Boolean = false,
    val speedBytesPerSec: Long = 0L,
    val completed: Boolean = false,
)

internal enum class LiveUpdateClipStage {
    PREPARING,
    TRANSCODING,
    SAVING,
    COMPLETED,
}

internal data class LiveUpdateClipExportState(
    val title: String,
    val progressPercent: Int,
    val stage: LiveUpdateClipStage,
    val isAudioOnly: Boolean = false,
)

internal enum class LiveUpdateSleepMode {
    COUNTDOWN,
    AFTER_CURRENT,
}

internal data class LiveUpdateSleepTimerState(
    val title: String,
    val deadlineEpochMs: Long,
    val remainingMinutes: Int,
    val fadingOut: Boolean = false,
    val mode: LiveUpdateSleepMode = LiveUpdateSleepMode.COUNTDOWN,
    val totalMinutes: Int = remainingMinutes.coerceAtLeast(1),
    val remainingMs: Long = remainingMinutes.coerceAtLeast(0) * 60_000L,
    val mediaProgressPercent: Int? = null,
)

internal data class LiveUpdateCastState(
    val title: String,
    val deviceLabel: String,
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val currentPositionMs: Long,
    val durationMs: Long,
    val sessionId: String? = null,
    val bufferedPositionMs: Long = 0L,
    val canSeek: Boolean = true,
)

internal data class LiveUpdateLiveReserveState(
    val title: String,
    val startAtMillis: Long,
    val timeoutMs: Long,
)

internal data class LiveUpdatePreviewState(
    val progressPercent: Int,
    val remainingSeconds: Int,
    val totalSeconds: Int,
)

internal fun formatLiveUpdateDownloadShortText(
    progressPercent: Int,
    paused: Boolean,
    pausedLabel: String = localizedString(R.string.sm_dl_paused, "已暂停"),
    merging: Boolean = false,
    completed: Boolean = false,
): String {
    if (completed) return localizedString(R.string.live_update_download_short_done, "已完成").take(7)
    if (paused) return pausedLabel.take(7)
    if (merging) return localizedString(R.string.live_update_download_short_merging, "合并中").take(7)
    val clamped = progressPercent.coerceIn(0, 100)
    return if (clamped <= 0) localizedString(R.string.w17_preparing, "准备中") else "$clamped%"
}

internal fun formatLiveUpdateDownloadContentText(
    progressPercent: Int,
    remainingCount: Int,
    paused: Boolean,
    merging: Boolean = false,
    speedBytesPerSec: Long = 0L,
    completed: Boolean = false,
): String {
    if (completed) {
        return localizedString(R.string.live_update_download_completed_text, "离线缓存已完成，点击立即观看")
    }
    val clamped = progressPercent.coerceIn(0, 100)
    val base = when {
        paused -> localizedString(R.string.w17_lu_paused_pct_fmt, "已暂停 · $clamped%", clamped)
        merging -> localizedString(R.string.live_update_download_merging_text, "正在合并音视频 · $clamped%", clamped)
        else -> {
            val downloading = localizedString(R.string.w17_lu_dl_pct_fmt, "下载中 $clamped%", clamped)
            val speed = formatLiveUpdateTransferSpeed(speedBytesPerSec)
            if (speed != null) "$downloading · $speed" else downloading
        }
    }
    return if (remainingCount > 1) {
        localizedString(R.string.w17_lu_queue_rem_fmt, "$base · 队列剩余 $remainingCount 项", base, remainingCount)
    } else {
        base
    }
}

internal fun formatLiveUpdateTransferSpeed(bytesPerSec: Long): String? {
    if (bytesPerSec < 1_024L) return null
    val kb = bytesPerSec / 1_024.0
    if (kb < 1_024.0) {
        return "%.0f KB/s".format(kb)
    }
    val mb = kb / 1_024.0
    return if (mb >= 10.0) "%.1f MB/s".format(mb) else "%.2f MB/s".format(mb)
}

internal fun resolveDownloadProgressSegments(
    state: LiveUpdateDownloadState,
): Pair<List<LiveUpdateProgressSegment>, List<LiveUpdateProgressPoint>> {
    if (state.completed) {
        return listOf(LiveUpdateProgressSegment(100, LiveUpdateColors.SUCCESS_GREEN)) to emptyList()
    }
    val downloadColor = if (state.paused) LiveUpdateColors.TRACK_MUTED else LiveUpdateColors.BILI_BLUE
    val mergeColor = if (state.merging) LiveUpdateColors.MERGE_AMBER else LiveUpdateColors.BILI_PINK
    val segments = listOf(
        LiveUpdateProgressSegment(85, downloadColor),
        LiveUpdateProgressSegment(15, mergeColor),
    )
    val points = listOf(
        LiveUpdateProgressPoint(85, mergeColor),
    )
    return segments to points
}

internal fun resolveClipExportStage(progressPercent: Int, isSaving: Boolean = false, completed: Boolean = false): LiveUpdateClipStage =
    when {
        completed -> LiveUpdateClipStage.COMPLETED
        isSaving || progressPercent >= 95 -> LiveUpdateClipStage.SAVING
        progressPercent <= 5 -> LiveUpdateClipStage.PREPARING
        else -> LiveUpdateClipStage.TRANSCODING
    }

internal fun formatLiveUpdateClipShortText(state: LiveUpdateClipExportState): String = when (state.stage) {
    LiveUpdateClipStage.PREPARING -> localizedString(R.string.w17_preparing, "准备中").take(7)
    LiveUpdateClipStage.TRANSCODING -> "${state.progressPercent.coerceIn(1, 99)}%"
    LiveUpdateClipStage.SAVING -> localizedString(R.string.live_update_clip_short_saving, "保存中").take(7)
    LiveUpdateClipStage.COMPLETED -> localizedString(R.string.live_update_clip_short_done, "已保存").take(7)
}

internal fun formatLiveUpdateClipContentText(state: LiveUpdateClipExportState): String {
    val mediaKind = if (state.isAudioOnly) {
        localizedString(R.string.live_update_clip_kind_audio, "音频片段")
    } else {
        localizedString(R.string.live_update_clip_kind_video, "视频片段")
    }
    val clamped = state.progressPercent.coerceIn(0, 100)
    return when (state.stage) {
        LiveUpdateClipStage.PREPARING -> localizedString(R.string.live_update_clip_stage_preparing, "正在准备$mediaKind…", mediaKind)
        LiveUpdateClipStage.TRANSCODING -> localizedString(R.string.live_update_clip_stage_transcoding, "正在导出$mediaKind · $clamped%", mediaKind, clamped)
        LiveUpdateClipStage.SAVING -> localizedString(R.string.live_update_clip_stage_saving, "正在写入系统相册…")
        LiveUpdateClipStage.COMPLETED -> localizedString(R.string.live_update_clip_stage_completed, "${mediaKind}已保存到相册，点击查看或分享", mediaKind)
    }
}

internal fun resolveClipProgressSegments(
    state: LiveUpdateClipExportState,
): Pair<List<LiveUpdateProgressSegment>, List<LiveUpdateProgressPoint>> {
    if (state.stage == LiveUpdateClipStage.COMPLETED) {
        return listOf(LiveUpdateProgressSegment(100, LiveUpdateColors.SUCCESS_GREEN)) to emptyList()
    }
    val segments = listOf(
        LiveUpdateProgressSegment(12, LiveUpdateColors.BILI_BLUE),
        LiveUpdateProgressSegment(80, LiveUpdateColors.BILI_PINK),
        LiveUpdateProgressSegment(8, LiveUpdateColors.MERGE_AMBER),
    )
    val points = listOf(
        LiveUpdateProgressPoint(12, LiveUpdateColors.BILI_BLUE),
        LiveUpdateProgressPoint(92, LiveUpdateColors.MERGE_AMBER),
    )
    return segments to points
}

internal fun formatLiveUpdateSleepShortText(
    remainingMinutes: Int,
    fadingOut: Boolean,
    mode: LiveUpdateSleepMode = LiveUpdateSleepMode.COUNTDOWN,
): String = when {
    fadingOut -> localizedString(R.string.w17_lu_fading, "淡出中")
    mode == LiveUpdateSleepMode.AFTER_CURRENT -> localizedString(R.string.live_update_sleep_short_after_current, "本集停")
    remainingMinutes <= 1 -> localizedString(R.string.w17_lu_lt_1m, "<1分")
    else -> localizedString(R.string.w17_lu_min_fmt, "${remainingMinutes.coerceAtMost(999)}分", remainingMinutes.coerceAtMost(999))
}

internal fun resolveSleepTimerProgressPercent(state: LiveUpdateSleepTimerState): Int? {
    if (state.mode == LiveUpdateSleepMode.AFTER_CURRENT) {
        return state.mediaProgressPercent?.coerceIn(0, 100)
    }
    if (state.fadingOut) return 98
    val totalMs = (state.totalMinutes.coerceAtLeast(1) * 60_000L)
    val remaining = state.remainingMs.coerceIn(0L, totalMs)
    val elapsed = (totalMs - remaining).coerceIn(0L, totalMs)
    return ((elapsed * 100L) / totalMs).toInt().coerceIn(0, 100)
}

internal fun resolveSleepTimerNextTickDelayMs(remainingMs: Long): Long? {
    if (remainingMs <= 1_000L) return null
    val remainderInMinute = remainingMs % 60_000L
    return if (remainderInMinute == 0L) 60_000L else remainderInMinute.coerceAtLeast(1_000L)
}

internal fun resolveSleepTimerProgressSegments(
    state: LiveUpdateSleepTimerState,
): Pair<List<LiveUpdateProgressSegment>, List<LiveUpdateProgressPoint>> {
    if (state.mode == LiveUpdateSleepMode.AFTER_CURRENT) {
        return listOf(LiveUpdateProgressSegment(100, LiveUpdateColors.SLEEP_INDIGO)) to emptyList()
    }
    val segments = listOf(
        LiveUpdateProgressSegment(90, LiveUpdateColors.SLEEP_INDIGO),
        LiveUpdateProgressSegment(10, LiveUpdateColors.FADE_CORAL),
    )
    val points = listOf(
        LiveUpdateProgressPoint(90, LiveUpdateColors.FADE_CORAL),
    )
    return segments to points
}

internal fun resolveLiveUpdateShouldPromote(
    sdkInt: Int = Build.VERSION.SDK_INT,
    canPostPromoted: Boolean,
    preferenceEnabled: Boolean = true,
): Boolean = preferenceEnabled && sdkInt >= Build.VERSION_CODES.BAKLAVA && canPostPromoted

internal fun resolveLiveUpdateCastProgressPercent(
    currentPositionMs: Long,
    durationMs: Long,
): Int? {
    if (durationMs <= 0L) return null
    val clamped = currentPositionMs.coerceIn(0L, durationMs)
    return ((clamped * 100L) / durationMs).toInt().coerceIn(0, 100)
}

internal fun resolveCastSeekTargetMs(
    currentPositionMs: Long,
    durationMs: Long,
    deltaMs: Long,
): Long {
    val raw = currentPositionMs + deltaMs
    return if (durationMs > 0L) raw.coerceIn(0L, durationMs) else raw.coerceAtLeast(0L)
}

internal fun resolveCastProgressSegments(
    state: LiveUpdateCastState,
): List<LiveUpdateProgressSegment> {
    val played = resolveLiveUpdateCastProgressPercent(state.currentPositionMs, state.durationMs) ?: return listOf(
        LiveUpdateProgressSegment(100, LiveUpdateColors.BILI_PINK),
    )
    val buffered = resolveLiveUpdateCastProgressPercent(state.bufferedPositionMs, state.durationMs)
        ?.coerceAtLeast(played)
        ?: played
    val segments = mutableListOf<LiveUpdateProgressSegment>()
    if (played > 0) {
        segments += LiveUpdateProgressSegment(played, LiveUpdateColors.BILI_PINK)
    }
    val bufferAhead = (buffered - played).coerceAtLeast(0)
    if (bufferAhead > 0) {
        segments += LiveUpdateProgressSegment(bufferAhead, LiveUpdateColors.BUFFER_BLUE)
    }
    val remaining = (100 - played - bufferAhead).coerceAtLeast(0)
    if (remaining > 0) {
        segments += LiveUpdateProgressSegment(remaining, LiveUpdateColors.TRACK_MUTED)
    }
    return segments.ifEmpty { listOf(LiveUpdateProgressSegment(100, LiveUpdateColors.TRACK_MUTED)) }
}

internal fun formatLiveUpdateCastShortText(state: LiveUpdateCastState): String = when {
    state.isBuffering -> localizedString(R.string.w17_buffering, "缓冲中")
    !state.isPlaying -> localizedString(R.string.sm_dl_paused, "已暂停")
    else -> resolveLiveUpdateCastProgressPercent(state.currentPositionMs, state.durationMs)
        ?.let { "$it%" }
        ?: localizedString(R.string.w17_casting, "投屏中")
}

internal fun formatLiveUpdateCastContentText(state: LiveUpdateCastState): String {
    val device = state.deviceLabel.trim().ifEmpty { localizedString(R.string.w17_cast_device, "投屏设备") }
    val status = when {
        state.isBuffering -> localizedString(R.string.w17_buffering, "缓冲中")
        state.isPlaying -> localizedString(R.string.w17_lu_casting_now, "正在投屏")
        else -> localizedString(R.string.sm_dl_paused, "已暂停")
    }
    val durationMs = state.durationMs
    return if (durationMs > 0L) {
        val currentClock = formatLiveUpdateClock(state.currentPositionMs.coerceIn(0L, durationMs))
        val totalClock = formatLiveUpdateClock(durationMs)
        "$status · $device · $currentClock / $totalClock"
    } else {
        "$status · $device"
    }
}

internal fun shouldEmitCastLiveUpdateNotification(
    previous: LiveUpdateCastState?,
    current: LiveUpdateCastState,
    lastUpdatedElapsedMs: Long,
    nowElapsedMs: Long,
    minIntervalMs: Long = 2_000L,
): Boolean {
    if (previous == null) return true
    if (previous.sessionId != current.sessionId ||
        previous.title != current.title ||
        previous.deviceLabel != current.deviceLabel ||
        previous.isPlaying != current.isPlaying ||
        previous.isBuffering != current.isBuffering ||
        previous.canSeek != current.canSeek
    ) {
        return true
    }
    val elapsed = nowElapsedMs - lastUpdatedElapsedMs
    val prevPercent = resolveLiveUpdateCastProgressPercent(previous.currentPositionMs, previous.durationMs)
    val currPercent = resolveLiveUpdateCastProgressPercent(current.currentPositionMs, current.durationMs)
    if (prevPercent != currPercent && elapsed >= minIntervalMs) {
        return true
    }
    return elapsed >= 5_000L
}

internal fun resolveLiveUpdateLiveReserveTimeoutMs(
    startAtMillis: Long,
    nowMillis: Long,
): Long? = (startAtMillis - nowMillis).takeIf { it > 0L }

internal fun formatLiveUpdateReserveShortText(remainingMs: Long): String {
    if (remainingMs <= 60_000L) {
        return localizedString(R.string.w17_lu_lt_1m, "<1分")
    }
    val minutes = ((remainingMs + 59_999L) / 60_000L).coerceAtMost(999L)
    return localizedString(R.string.live_update_reserve_short_min_fmt, "${minutes}分后", minutes.toInt()).take(7)
}

internal fun formatLiveUpdatePreviewShortText(state: LiveUpdatePreviewState): String {
    val sec = state.remainingSeconds.coerceIn(0, 999)
    return if (sec <= 0) {
        localizedString(R.string.live_update_preview_short_done, "已完成").take(7)
    } else {
        localizedString(R.string.live_update_preview_short_sec_fmt, "${sec}秒", sec).take(7)
    }
}

internal fun resolvePreviewProgressSegments(): Pair<List<LiveUpdateProgressSegment>, List<LiveUpdateProgressPoint>> {
    val segments = listOf(
        LiveUpdateProgressSegment(25, LiveUpdateColors.BILI_BLUE),
        LiveUpdateProgressSegment(55, LiveUpdateColors.BILI_PINK),
        LiveUpdateProgressSegment(20, LiveUpdateColors.SUCCESS_GREEN),
    )
    val points = listOf(
        LiveUpdateProgressPoint(25, LiveUpdateColors.BILI_BLUE),
        LiveUpdateProgressPoint(80, LiveUpdateColors.SUCCESS_GREEN),
    )
    return segments to points
}

private fun formatLiveUpdateClock(ms: Long): String {
    val totalSeconds = (ms / 1_000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
