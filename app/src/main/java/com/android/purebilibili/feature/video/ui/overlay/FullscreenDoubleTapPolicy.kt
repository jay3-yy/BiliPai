package com.android.purebilibili.feature.video.ui.overlay

import androidx.media3.common.Player
import kotlin.math.abs
import kotlin.math.roundToInt

internal const val DOUBLE_TAP_SEEK_BURST_WINDOW_MS = 850L
internal const val DOUBLE_TAP_SEEK_WAVE_DURATION_MS = 800L
internal const val DOUBLE_TAP_SEEK_WAVE_MAX_FRAME_DELTA_MS = 17L

internal enum class FullscreenDoubleTapAction {
    SeekBackward,
    TogglePlayPause,
    SeekForward
}

internal data class FullscreenSeekFeedbackEvent(
    val generation: Long,
    val text: String,
    val forward: Boolean
)

internal data class FullscreenDoubleTapSeekBurst(
    val generation: Long,
    val forward: Boolean,
    val accumulatedSeconds: Int,
    val lastTriggerMs: Long,
) {
    val label: String
        get() = "${if (forward) "+" else "-"}${accumulatedSeconds}s"
}

internal fun resolveFullscreenDoubleTapAction(
    relativeX: Float,
    doubleTapSeekEnabled: Boolean,
    playWhenReady: Boolean = true,
    isPlaying: Boolean = playWhenReady,
    playbackState: Int = Player.STATE_READY
): FullscreenDoubleTapAction {
    if (!doubleTapSeekEnabled) return FullscreenDoubleTapAction.TogglePlayPause
    if (!shouldRouteDoubleTapToSeek(
            playWhenReady = playWhenReady,
            isPlaying = isPlaying,
            playbackState = playbackState
        )
    ) {
        return FullscreenDoubleTapAction.TogglePlayPause
    }

    return when {
        relativeX < 0.3f -> FullscreenDoubleTapAction.SeekBackward
        relativeX > 0.7f -> FullscreenDoubleTapAction.SeekForward
        else -> FullscreenDoubleTapAction.TogglePlayPause
    }
}

private fun shouldRouteDoubleTapToSeek(
    playWhenReady: Boolean,
    isPlaying: Boolean,
    playbackState: Int
): Boolean {
    return playWhenReady && (isPlaying || playbackState == Player.STATE_BUFFERING)
}

internal fun nextFullscreenSeekFeedbackEvent(
    previousGeneration: Long,
    deltaSeconds: Int
): FullscreenSeekFeedbackEvent {
    val forward = deltaSeconds >= 0
    val prefix = if (forward) "+" else "-"
    return FullscreenSeekFeedbackEvent(
        generation = previousGeneration + 1L,
        text = "$prefix${abs(deltaSeconds)}s",
        forward = forward
    )
}

internal fun resolveDoubleTapSeekDeltaSeconds(
    requestedSeconds: Int,
    previousPositionMs: Long,
    newPositionMs: Long,
    durationMs: Long,
): Int {
    val fallback = requestedSeconds.coerceAtLeast(0)
    if (durationMs <= 0L) return fallback
    val actualMs = abs(newPositionMs - previousPositionMs)
    return (actualMs / 1000f).roundToInt().coerceAtLeast(0)
}

internal fun resolveNextDoubleTapSeekBurst(
    previous: FullscreenDoubleTapSeekBurst?,
    forward: Boolean,
    deltaSeconds: Int,
    nowMs: Long,
    windowMs: Long = DOUBLE_TAP_SEEK_BURST_WINDOW_MS,
): FullscreenDoubleTapSeekBurst {
    val safeDelta = abs(deltaSeconds)
    val canAccumulate = previous != null &&
        previous.forward == forward &&
        nowMs - previous.lastTriggerMs in 0L..windowMs
    val accumulated = if (canAccumulate) {
        previous.accumulatedSeconds + safeDelta
    } else {
        safeDelta
    }
    return FullscreenDoubleTapSeekBurst(
        generation = (previous?.generation ?: 0L) + 1L,
        forward = forward,
        accumulatedSeconds = accumulated,
        lastTriggerMs = nowMs,
    )
}

internal fun clampSeekWaveFrameDeltaMs(rawDeltaMs: Long): Long =
    rawDeltaMs.coerceIn(0L, DOUBLE_TAP_SEEK_WAVE_MAX_FRAME_DELTA_MS)

internal fun resolveSeekWaveChevronAlpha(progress: Float, index: Int): Float {
    val start = index * 0.2f
    val local = progress - start
    if (local !in 0f..0.6f) return 0f
    return if (local < 0.4f) {
        (local / 0.2f).coerceIn(0f, 1f)
    } else {
        (1f - (local - 0.4f) / 0.2f).coerceIn(0f, 1f)
    }
}

internal fun resolveSeekWaveRippleAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return if (p <= 0.7f) {
        (p / 0.3f).coerceIn(0f, 1f)
    } else {
        (1f - (p - 0.7f) / 0.3f).coerceIn(0f, 1f)
    }
}

internal fun parseDirectionalSeekSeconds(text: String?): Int? {
    if (text.isNullOrBlank() || text.length < 3 || !text.endsWith('s')) return null
    val sign = when (text[0]) {
        '+' -> 1
        '-' -> -1
        else -> return null
    }
    val digits = text.substring(1, text.length - 1)
    if (digits.isEmpty() || digits.any { it !in '0'..'9' }) return null
    val magnitude = digits.toIntOrNull() ?: return null
    return sign * magnitude
}
