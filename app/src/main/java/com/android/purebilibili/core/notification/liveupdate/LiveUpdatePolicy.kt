package com.android.purebilibili.core.notification.liveupdate

import android.os.Build

internal data class LiveUpdateDownloadState(
    val title: String,
    val progressPercent: Int,
    val remainingCount: Int = 0,
    val paused: Boolean = false,
)

internal data class LiveUpdateSleepTimerState(
    val title: String,
    val deadlineEpochMs: Long,
    val remainingMinutes: Int,
    val fadingOut: Boolean = false,
)

internal data class LiveUpdateCastState(
    val title: String,
    val deviceLabel: String,
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val currentPositionMs: Long,
    val durationMs: Long,
    val sessionId: String? = null,
)

internal data class LiveUpdateLiveReserveState(
    val title: String,
    val startAtMillis: Long,
    val timeoutMs: Long,
)

internal fun formatLiveUpdateDownloadShortText(
    progressPercent: Int,
    paused: Boolean,
    pausedLabel: String = "已暂停",
): String {
    if (paused) return pausedLabel.take(7)
    val clamped = progressPercent.coerceIn(0, 100)
    return if (clamped <= 0) "准备中" else "$clamped%"
}

internal fun formatLiveUpdateDownloadContentText(
    progressPercent: Int,
    remainingCount: Int,
    paused: Boolean,
): String {
    val clamped = progressPercent.coerceIn(0, 100)
    val base = if (paused) "已暂停 · $clamped%" else "下载中 $clamped%"
    return if (remainingCount > 1) "$base · 队列剩余 $remainingCount 项" else base
}

internal fun formatLiveUpdateSleepShortText(
    remainingMinutes: Int,
    fadingOut: Boolean,
): String = when {
    fadingOut -> "淡出中"
    remainingMinutes <= 1 -> "<1分"
    else -> "${remainingMinutes.coerceAtMost(999)}分"
}

internal fun resolveLiveUpdateShouldPromote(
    sdkInt: Int = Build.VERSION.SDK_INT,
    canPostPromoted: Boolean,
): Boolean = sdkInt >= Build.VERSION_CODES.BAKLAVA && canPostPromoted

internal fun resolveLiveUpdateCastProgressPercent(
    currentPositionMs: Long,
    durationMs: Long,
): Int? {
    if (durationMs <= 0L) return null
    val clamped = currentPositionMs.coerceIn(0L, durationMs)
    return ((clamped * 100L) / durationMs).toInt().coerceIn(0, 100)
}

internal fun formatLiveUpdateCastShortText(state: LiveUpdateCastState): String = when {
    state.isBuffering -> "缓冲中"
    !state.isPlaying -> "已暂停"
    else -> resolveLiveUpdateCastProgressPercent(state.currentPositionMs, state.durationMs)
        ?.let { "$it%" }
        ?: "投屏中"
}

internal fun formatLiveUpdateCastContentText(state: LiveUpdateCastState): String {
    val device = state.deviceLabel.trim().ifEmpty { "投屏设备" }
    val status = when {
        state.isBuffering -> "缓冲中"
        state.isPlaying -> "正在投屏"
        else -> "已暂停"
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
        previous.isBuffering != current.isBuffering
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
