package com.android.purebilibili.feature.home

import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale

internal const val SLEEP_REMINDER_AUTO_DISMISS_DELAY_MS = 5_000L

internal fun sleepReminderRemainingFraction(elapsedMs: Long, timeoutMs: Long): Float =
    if (timeoutMs <= 0L) 0f else 1f - elapsedMs.coerceIn(0L, timeoutMs).toFloat() / timeoutMs

internal const val SLEEP_REMINDER_WINDOW_END_HOUR = 5
internal const val SLEEP_REMINDER_DEFAULT_START_MINUTES = 22 * 60 + 30

internal val SLEEP_REMINDER_PRESET_MINUTES = listOf(
    -1, // 默认深夜时段 (22:30)
    22 * 60 + 30,
    23 * 60,
    23 * 60 + 30,
    0,
    30,
    60,
)

/** 首页深夜睡眠提醒配置。 */
data class SleepReminderConfig(
    val enabled: Boolean = false,
    val bedtimeMinutesOfDay: Int = -1,
    val dismissedNightKey: String = "",
)

internal fun resolveSleepReminderNightKey(
    now: LocalDateTime = LocalDateTime.now(),
): String {
    val logicalDate = if (now.hour < SLEEP_REMINDER_WINDOW_END_HOUR) {
        now.toLocalDate().minusDays(1)
    } else {
        now.toLocalDate()
    }
    return logicalDate.toString()
}

internal fun resolveSleepReminderStartMinutes(bedtimeMinutesOfDay: Int): Int =
    if (bedtimeMinutesOfDay in 0 until 24 * 60) bedtimeMinutesOfDay else SLEEP_REMINDER_DEFAULT_START_MINUTES

internal fun isWithinSleepReminderWindow(
    config: SleepReminderConfig,
    now: LocalTime = LocalTime.now(),
): Boolean {
    if (!config.enabled) return false
    val startMinutes = resolveSleepReminderStartMinutes(config.bedtimeMinutesOfDay)
    val endMinutes = SLEEP_REMINDER_WINDOW_END_HOUR * 60
    val nowMinutes = now.hour * 60 + now.minute
    return if (startMinutes >= endMinutes) {
        nowMinutes >= startMinutes || nowMinutes < endMinutes
    } else {
        nowMinutes in startMinutes until endMinutes
    }
}

internal fun shouldShowHomeSleepReminderBanner(
    config: SleepReminderConfig,
    now: LocalDateTime = LocalDateTime.now(),
): Boolean {
    if (!isWithinSleepReminderWindow(config, now.toLocalTime())) return false
    return config.dismissedNightKey != resolveSleepReminderNightKey(now)
}

internal fun formatSleepReminderTime(minutesOfDay: Int): String {
    val normalized = ((minutesOfDay % (24 * 60)) + 24 * 60) % (24 * 60)
    return String.format(Locale.US, "%02d:%02d", normalized / 60, normalized % 60)
}
