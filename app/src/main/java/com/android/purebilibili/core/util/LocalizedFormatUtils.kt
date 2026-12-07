package com.android.purebilibili.core.util

import android.content.Context
import com.android.purebilibili.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

internal data class LocalizedFormatStrings(
    val thousandPattern: String,
    val tenThousandPattern: String,
    val millionPattern: String,
    val hundredMillionPattern: String,
    val billionPattern: String,
    val progressWatched: String,
    val progressUnwatched: String,
    val progressFinished: String,
    val progressPercentPattern: String,
    val justNow: String,
    val minutesAgoPattern: String,
    val hoursAgoPattern: String,
    val yesterdayPattern: String,
    val daysAgoPattern: String,
    val todayPattern: String,
)

/**
 * Locale-aware display formatters backed by `strings_format_utils.xml`.
 *
 * Pure formatting logic in [core-data]'s [FormatUtils] stays untouched to preserve
 * existing API/unit-test contracts.
 */
object LocalizedFormatUtils {
    private val detailedCommentTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)

    fun formatStat(context: Context, count: Long): String {
        return formatStat(
            count = count,
            locale = resolveLocale(context),
            strings = fromContext(context),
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
            strings = fromContext(context),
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
            strings = fromContext(context),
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
            val time = DateTimeFormatter.ofPattern("HH:mm", locale).format(published)
            return String.format(locale, strings.yesterdayPattern, time)
        }
        if (elapsedDays < 4L) return String.format(locale, strings.daysAgoPattern, elapsedDays)

        val pattern = if (published.year == now.year) "MM-dd" else "yyyy-MM-dd"
        return DateTimeFormatter.ofPattern(pattern, locale).format(published)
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
            strings = fromContext(context),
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
            strings = fromContext(context),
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
        val clock = DateTimeFormatter.ofPattern("HH:mm", locale).format(viewed)
        return when (viewed.toLocalDate()) {
            now.toLocalDate() -> String.format(locale, strings.todayPattern, clock)
            now.toLocalDate().minusDays(1) -> String.format(locale, strings.yesterdayPattern, clock)
            else -> {
                val pattern = if (viewed.year == now.year) "MM-dd HH:mm" else "yyyy-MM-dd HH:mm"
                DateTimeFormatter.ofPattern(pattern, locale).format(viewed)
            }
        }
    }

    internal fun resolveLocale(context: Context): Locale {
        val locales = context.resources.configuration.locales
        return if (!locales.isEmpty) locales[0] else Locale.getDefault()
    }

    private fun fromContext(context: Context): LocalizedFormatStrings = LocalizedFormatStrings(
        thousandPattern = context.getString(R.string.fmt_stat_thousand),
        tenThousandPattern = context.getString(R.string.fmt_stat_ten_thousand),
        millionPattern = context.getString(R.string.fmt_stat_million),
        hundredMillionPattern = context.getString(R.string.fmt_stat_hundred_million),
        billionPattern = context.getString(R.string.fmt_stat_billion),
        progressWatched = context.getString(R.string.fmt_progress_watched),
        progressUnwatched = context.getString(R.string.fmt_progress_unwatched),
        progressFinished = context.getString(R.string.fmt_progress_finished),
        progressPercentPattern = context.getString(R.string.fmt_progress_percent),
        justNow = context.getString(R.string.fmt_time_just_now),
        minutesAgoPattern = context.getString(R.string.fmt_time_minutes_ago),
        hoursAgoPattern = context.getString(R.string.fmt_time_hours_ago),
        yesterdayPattern = context.getString(R.string.fmt_time_yesterday),
        daysAgoPattern = context.getString(R.string.fmt_time_days_ago),
        todayPattern = context.getString(R.string.fmt_time_today),
    )
}
