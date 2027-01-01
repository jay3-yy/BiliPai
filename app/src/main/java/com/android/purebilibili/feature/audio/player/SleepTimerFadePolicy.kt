package com.android.purebilibili.feature.audio.player

import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.cos
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal const val SLEEP_TIMER_FADE_DURATION_DEFAULT_SEC = 12
internal const val SLEEP_TIMER_FADE_DURATION_MIN_SEC = 3
internal const val SLEEP_TIMER_FADE_DURATION_MAX_SEC = 120
internal const val SLEEP_TIMER_FADE_DURATION_MS = SLEEP_TIMER_FADE_DURATION_DEFAULT_SEC * 1_000L
internal val SLEEP_TIMER_FADE_DURATION_PRESETS_SEC = listOf(5, 12, 20, 30)
internal const val SLEEP_TIMER_FADE_STEP_MS = 200L
internal const val SLEEP_TIMER_VOLUME_RESTORE_DELAY_MS = 120L
internal const val SLEEP_TIMER_QUICK_EXTEND_MINUTES = 15

internal fun normalizeSleepTimerFadeDurationSec(seconds: Int): Int =
    seconds.coerceIn(SLEEP_TIMER_FADE_DURATION_MIN_SEC, SLEEP_TIMER_FADE_DURATION_MAX_SEC)

internal fun parseSleepTimerFadeDurationInput(raw: String): Int? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val parsed = trimmed.toIntOrNull() ?: return null
    return parsed.takeIf { it in SLEEP_TIMER_FADE_DURATION_MIN_SEC..SLEEP_TIMER_FADE_DURATION_MAX_SEC }
}

/**
 * 计算倒计时最后阶段应执行的渐弱淡出时长。
 * 剩余时间不足配置时长时按实际剩余时长等比缩放，关闭渐弱或已到期返回 0。
 */
internal fun resolveSleepTimerFadeWindowMs(
    remainingMs: Long,
    fadeEnabled: Boolean,
    configuredFadeMs: Long = SLEEP_TIMER_FADE_DURATION_MS,
): Long {
    if (!fadeEnabled || remainingMs <= 0L || configuredFadeMs <= 0L) return 0L
    return minOf(remainingMs, configuredFadeMs)
}

internal data class SleepTimerFadeConfig(
    val fadeEnabled: Boolean,
    val fadeDurationSec: Int,
)

/**
 * 倒计时提前唤醒后（例如用户中途关闭淡出或缩短了淡出时长），
 * 计算在真正进入淡出或到期暂停前仍需补足的等待时长。
 */
internal fun resolveSleepTimerPostWakeDelayMs(
    remainingMs: Long,
    fadeWindowMs: Long,
): Long = (remainingMs - fadeWindowMs).coerceAtLeast(0L)

/**
 * 等待到定时倒计时真正进入淡出窗口（或到期）的时刻，并返回实际应执行的淡出时长（毫秒）。
 * 若等待期间 [configChanges] 发出不同于当前值的新配置（例如中途开启淡出或调长时长），
 * 会立即唤醒并按新配置重新计算等待时长。
 */
internal suspend fun awaitSleepTimerFadeWindowMs(
    deadlineMs: Long,
    initialConfig: SleepTimerFadeConfig,
    configChanges: Flow<SleepTimerFadeConfig>,
    nowElapsedMs: () -> Long,
    onEnterFade: suspend (Long) -> Unit = {},
): Long {
    var currentConfig = initialConfig
    while (true) {
        val remainingMs = (deadlineMs - nowElapsedMs()).coerceAtLeast(0L)
        val configuredFadeMs = normalizeSleepTimerFadeDurationSec(currentConfig.fadeDurationSec) * 1_000L
        val fadeWindowMs = resolveSleepTimerFadeWindowMs(
            remainingMs = remainingMs,
            fadeEnabled = currentConfig.fadeEnabled,
            configuredFadeMs = configuredFadeMs,
        )
        val waitMs = resolveSleepTimerPostWakeDelayMs(remainingMs, fadeWindowMs)
        if (waitMs <= 0L) {
            if (fadeWindowMs > 0L) onEnterFade(fadeWindowMs)
            return fadeWindowMs
        }
        val changed = withTimeoutOrNull(waitMs) {
            configChanges.first { next -> next != currentConfig }
        }
        if (changed != null) {
            currentConfig = changed
            continue
        }
        val afterWaitRemainingMs = (deadlineMs - nowElapsedMs()).coerceAtLeast(0L)
        val afterWaitFadeMs = resolveSleepTimerFadeWindowMs(
            remainingMs = afterWaitRemainingMs,
            fadeEnabled = currentConfig.fadeEnabled,
            configuredFadeMs = configuredFadeMs,
        )
        if (resolveSleepTimerPostWakeDelayMs(afterWaitRemainingMs, afterWaitFadeMs) > 0L) {
            continue
        }
        if (afterWaitFadeMs > 0L) onEnterFade(afterWaitFadeMs)
        return afterWaitFadeMs
    }
}

/**
 * 感知平方余弦平滑淡出系数，范围 [0f, 1f]，随时间单调递减，起点为 1f、终点为 0f。
 * 相比线性余弦更贴合人耳对数响度感知，避免后段骤降。
 */
internal fun computeSleepTimerFadeVolumeFactor(
    elapsedFadeMs: Long,
    totalFadeMs: Long,
): Float {
    if (totalFadeMs <= 0L) return 0f
    val progress = (elapsedFadeMs.toDouble() / totalFadeMs.toDouble()).coerceIn(0.0, 1.0)
    val cosine = 0.5 * (1.0 + cos(PI * progress))
    return (cosine * cosine).toFloat().coerceIn(0f, 1f)
}

/**
 * 深夜时段判定：22:30 至次日 05:00（不含 05:00）。
 */
internal fun isLateNightSleepSuggestionHour(
    hourOfDay: Int,
    minuteOfHour: Int = 0,
): Boolean {
    if (hourOfDay !in 0..23 || minuteOfHour !in 0..59) return false
    return hourOfDay > 22 || (hourOfDay == 22 && minuteOfHour >= 30) || hourOfDay < 5
}

internal fun isCurrentlyLateNightForSleepSuggestion(
    now: LocalTime = LocalTime.now(),
): Boolean = isLateNightSleepSuggestionHour(now.hour, now.minute)

internal fun resolveSleepTimerWindDownMessage(
    wasAfterCurrent: Boolean,
    isLateNight: Boolean,
): String = when {
    isLateNight && wasAfterCurrent -> localizedString(R.string.w13_sleep_late_after_current, "本集已播完，晚安好梦")
    isLateNight -> localizedString(R.string.w13_sleep_late_now, "晚安，今晚就先到这里啦")
    wasAfterCurrent -> localizedString(R.string.w13_sleep_after_current, "当前内容已播完，已暂停播放")
    else -> localizedString(R.string.w13_sleep_timer_ended, "定时结束，已轻柔暂停播放")
}

/**
 * 定时关闭到期事件，携带单调递增 ID 与上次定时时长，供到期弹窗支持按原时长一键重复。
 */
data class SleepTimerFinishedEvent(
    val id: Long,
    val message: String,
    val wasAfterCurrent: Boolean,
    val isLateNight: Boolean,
    val durationMinutes: Int? = null,
)

internal fun resolveSleepTimerRepeatMinutes(event: SleepTimerFinishedEvent): Int =
    event.durationMinutes?.takeIf { it > 0 } ?: SLEEP_TIMER_QUICK_EXTEND_MINUTES

internal fun resolveLocalSleepTimerForPlayer(
    activeOwner: Any?,
    activeTimer: PlaybackSleepTimer?,
    queriedOwner: Any?,
): PlaybackSleepTimer? = when (activeTimer) {
    null -> null
    is PlaybackSleepTimer.Countdown -> activeTimer
    is PlaybackSleepTimer.AfterCurrent -> activeTimer.takeIf { queriedOwner != null && activeOwner === queriedOwner }
}

internal fun resolveSleepTimerAfterPlayerDetach(
    currentOwner: Any?,
    currentTimer: PlaybackSleepTimer?,
    detachedOwner: Any,
    nowElapsedMs: Long,
): Pair<Any?, PlaybackSleepTimer>? = when (currentTimer) {
    null -> null
    is PlaybackSleepTimer.Countdown -> {
        if (currentTimer.deadlineMs <= nowElapsedMs) {
            null
        } else if (currentOwner === detachedOwner) {
            null to currentTimer
        } else {
            currentOwner to currentTimer
        }
    }
    is PlaybackSleepTimer.AfterCurrent -> {
        if (currentOwner === detachedOwner) null else currentOwner to currentTimer
    }
}

internal fun resolveSleepTimerAfterPlayerAttach(
    currentOwner: Any?,
    currentTimer: PlaybackSleepTimer?,
    incomingOwner: Any,
    nowElapsedMs: Long,
): Pair<Any?, PlaybackSleepTimer>? = when (currentTimer) {
    null -> null
    is PlaybackSleepTimer.Countdown -> {
        if (currentTimer.deadlineMs <= nowElapsedMs) null else incomingOwner to currentTimer
    }
    is PlaybackSleepTimer.AfterCurrent -> currentOwner to currentTimer
}

internal fun shouldRestoreRemoteSleepTimerOnVideoResume(
    timer: PlaybackSleepTimer?,
    isSameVideo: Boolean,
    nowElapsedMs: Long,
): Boolean = when (timer) {
    null -> false
    is PlaybackSleepTimer.Countdown -> timer.deadlineMs > nowElapsedMs
    is PlaybackSleepTimer.AfterCurrent -> isSameVideo
}

internal fun shouldRearmCountdownSleepTimerJob(
    wasFadingInterrupted: Boolean,
    isTimerJobActive: Boolean,
    timer: PlaybackSleepTimer?,
): Boolean = timer is PlaybackSleepTimer.Countdown && (wasFadingInterrupted || !isTimerJobActive)

internal fun shouldSuppressNextWatchSuggestionForSleepTimer(
    timer: PlaybackSleepTimer?,
): Boolean = timer is PlaybackSleepTimer.AfterCurrent
