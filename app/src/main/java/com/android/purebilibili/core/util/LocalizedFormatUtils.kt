package com.android.purebilibili.core.util

import android.content.Context
import com.android.purebilibili.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

internal interface LocalizedFormatStrings {
    val thousandPattern: String
    val tenThousandPattern: String
    val millionPattern: String
    val hundredMillionPattern: String
    val billionPattern: String
    val progressWatched: String
    val progressUnwatched: String
    val progressFinished: String
    val progressPercentPattern: String
    val justNow: String
    val minutesAgoPattern: String
    val hoursAgoPattern: String
    val yesterdayPattern: String
    val daysAgoPattern: String
    val todayPattern: String
}

// 只读取当前分支使用的资源，不跨配置或页面持有 Context。
private class ResourceFormatStrings(private val context: Context) : LocalizedFormatStrings {
    override val thousandPattern get() = context.getString(R.string.fmt_stat_thousand)
    override val tenThousandPattern get() = context.getString(R.string.fmt_stat_ten_thousand)
    override val millionPattern get() = context.getString(R.string.fmt_stat_million)
    override val hundredMillionPattern get() = context.getString(R.string.fmt_stat_hundred_million)
    override val billionPattern get() = context.getString(R.string.fmt_stat_billion)
    override val progressWatched get() = context.getString(R.string.fmt_progress_watched)
    override val progressUnwatched get() = context.getString(R.string.fmt_progress_unwatched)
    override val progressFinished get() = context.getString(R.string.fmt_progress_finished)
    override val progressPercentPattern get() = context.getString(R.string.fmt_progress_percent)
    override val justNow get() = context.getString(R.string.fmt_time_just_now)
    override val minutesAgoPattern get() = context.getString(R.string.fmt_time_minutes_ago)
    override val hoursAgoPattern get() = context.getString(R.string.fmt_time_hours_ago)
    override val yesterdayPattern get() = context.getString(R.string.fmt_time_yesterday)
    override val daysAgoPattern get() = context.getString(R.string.fmt_time_days_ago)
    override val todayPattern get() = context.getString(R.string.fmt_time_today)
}

private class CalendarFormats(val locale: Locale) {
    val clock = DateTimeFormatter.ofPattern("HH:mm", locale)
    val monthDay = DateTimeFormatter.ofPattern("MM-dd", locale)
    val yearMonthDay = DateTimeFormatter.ofPattern("yyyy-MM-dd", locale)
    val monthDayTime = DateTimeFormatter.ofPattern("MM-dd HH:mm", locale)
    val yearMonthDayTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", locale)
}

/**
 * Locale-aware display formatters backed by `strings_format_utils.xml`.
 *
 * Pure formatting logic in [core-data]'s [FormatUtils] stays untouched to preserve
 * existing API/unit-test contracts.
 */
object LocalizedFormatUtils {
    @Volatile private var lastFormats: CalendarFormats? = null

    private fun calendarFormats(locale: Locale): CalendarFormats =
        lastFormats?.takeIf { it.locale == locale } ?: CalendarFormats(locale).also { lastFormats = it }

    private val detailedCommentTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)

    fun formatStat(context: Context, count: Long): String {
        if (count < 1_000L) return count.toString()
        return formatStat(
            count = count,
            locale = resolveLocale(context),
            strings = ResourceFormatStrings(context),
        )
    }

    fun formatStat(context: Context, count: Int): String = formatStat(context, count.toLong())

    internal fun formatStat(
        count: Long,
        locale: Locale,
        strings: LocalizedFormatStrings,
    ): String {
        if (locale.language == "zh") {
            return when {
                count >= 100_000_000L -> String.format(locale, strings.hundredMillionPattern, count / 100_000_000.0)
                count >= 10_000L -> String.format(locale, strings.tenThousandPattern, count / 10_000.0)
                else -> count.toString()
            }
        }
        return when {
            count >= 1_000_000_000L -> String.format(locale, strings.billionPattern, count / 1_000_000_000.0)
            count >= 1_000_000L -> String.format(locale, strings.millionPattern, count / 1_000_000.0)
            count >= 1_000L -> String.format(locale, strings.thousandPattern, count / 1_000.0)
            else -> count.toString()
        }
    }

    fun formatProgress(context: Context, progress: Int, duration: Int): String {
        return formatProgress(
            progress = progress,
            duration = duration,
            locale = resolveLocale(context),
            strings = ResourceFormatStrings(context),
        )
    }

    internal fun formatProgress(
        progress: Int,
        duration: Int,
        locale: Locale,
        strings: LocalizedFormatStrings,
    ): String {
        if (duration <= 0) return strings.progressWatched
        if (progress == -1) return strings.progressWatched
        if (progress == 0) return strings.progressUnwatched
        val percent = (progress.toFloat() / duration.toFloat() * 100).toInt()
        return if (percent >= 99) {
            strings.progressFinished
        } else {
            String.format(locale, strings.progressPercentPattern, percent)
        }
    }

    fun formatPublishTime(
        context: Context,
        timestampSeconds: Long,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        return formatPublishTime(
            timestampSeconds = timestampSeconds,
            nowMs = nowMs,
            zoneId = zoneId,
            locale = resolveLocale(context),
            strings = ResourceFormatStrings(context),
        )
    }

    internal fun formatPublishTime(
        timestampSeconds: Long,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale,
        strings: LocalizedFormatStrings,
    ): String {
        if (timestampSeconds <= 0L) return ""

        val published = Instant.ofEpochSecond(timestampSeconds).atZone(zoneId)
        val now = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val elapsedMinutes = ChronoUnit.MINUTES.between(published, now).coerceAtLeast(0L)
        if (elapsedMinutes < 1L) return strings.justNow
        if (elapsedMinutes < 60L) return String.format(locale, strings.minutesAgoPattern, elapsedMinutes)

        val elapsedHours = ChronoUnit.HOURS.between(published, now).coerceAtLeast(0L)
        if (elapsedHours < 24L) return String.format(locale, strings.hoursAgoPattern, elapsedHours)

        val elapsedDays = ChronoUnit.DAYS.between(published.toLocalDate(), now.toLocalDate()).coerceAtLeast(0L)
        if (elapsedDays == 1L) {
            val time = calendarFormats(locale).clock.format(published)
            return String.format(locale, strings.yesterdayPattern, time)
        }
        if (elapsedDays < 4L) return String.format(locale, strings.daysAgoPattern, elapsedDays)

        val formats = calendarFormats(locale)
        return (if (published.year == now.year) formats.monthDay else formats.yearMonthDay).format(published)
    }

    fun formatCommentTime(
        context: Context,
        timestampSeconds: Long,
        detailedTimeEnabled: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        return formatCommentTime(
            timestampSeconds = timestampSeconds,
            detailedTimeEnabled = detailedTimeEnabled,
            nowMs = nowMs,
            zoneId = zoneId,
            locale = resolveLocale(context),
            strings = ResourceFormatStrings(context),
        )
    }

    internal fun formatCommentTime(
        timestampSeconds: Long,
        detailedTimeEnabled: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale,
        strings: LocalizedFormatStrings,
    ): String {
        if (timestampSeconds <= 0L) return ""
        if (!detailedTimeEnabled) {
            return formatPublishTime(
                timestampSeconds = timestampSeconds,
                nowMs = nowMs,
                zoneId = zoneId,
                locale = locale,
                strings = strings,
            )
        }
        return detailedCommentTimeFormatter.format(
            Instant.ofEpochSecond(timestampSeconds).atZone(zoneId)
        )
    }

    fun formatHistoryViewTime(
        context: Context,
        timestampSeconds: Long,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        return formatHistoryViewTime(
            timestampSeconds = timestampSeconds,
            nowMs = nowMs,
            zoneId = zoneId,
            locale = resolveLocale(context),
            strings = ResourceFormatStrings(context),
        )
    }

    internal fun formatHistoryViewTime(
        timestampSeconds: Long,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale,
        strings: LocalizedFormatStrings,
    ): String {
        if (timestampSeconds <= 0L) return ""

        val viewed = Instant.ofEpochSecond(timestampSeconds).atZone(zoneId)
        val now = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val formats = calendarFormats(locale)
        val today = now.toLocalDate()
        return when (viewed.toLocalDate()) {
            today -> String.format(locale, strings.todayPattern, formats.clock.format(viewed))
            today.minusDays(1) -> String.format(locale, strings.yesterdayPattern, formats.clock.format(viewed))
            else -> (if (viewed.year == now.year) formats.monthDayTime else formats.yearMonthDayTime).format(viewed)
        }
    }

    internal fun resolveLocale(context: Context): Locale {
        val locales = context.resources.configuration.locales
        return if (!locales.isEmpty) locales[0] else Locale.getDefault()
    }
}
