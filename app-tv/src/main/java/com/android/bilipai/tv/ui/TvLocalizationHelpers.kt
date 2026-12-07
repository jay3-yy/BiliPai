package com.android.bilipai.tv.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.bilipai.tv.R
import com.android.purebilibili.data.model.VideoQuality
import com.android.purebilibili.data.repository.SearchDuration
import com.android.purebilibili.data.repository.SearchOrder
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
internal fun VideoQuality.tvLocalizedLabel(): String = stringResource(
    when (this) {
        VideoQuality.SPEED_240 -> R.string.tv_quality_240p
        VideoQuality.FLUENT_360 -> R.string.tv_quality_360p
        VideoQuality.CLEAR_480 -> R.string.tv_quality_480p
        VideoQuality.HIGH_720 -> R.string.tv_quality_720p
        VideoQuality.HIGH_720_60 -> R.string.tv_quality_720p60
        VideoQuality.HIGH_1080 -> R.string.tv_quality_1080p
        VideoQuality.HIGH_1080_PLUS -> R.string.tv_quality_1080p_plus
        VideoQuality.HIGH_1080_60 -> R.string.tv_quality_1080p60
        VideoQuality.SUPER_4K -> R.string.tv_quality_4k
        VideoQuality.HDR -> R.string.tv_quality_hdr
        VideoQuality.DOLBY_VISION -> R.string.tv_quality_dolby_vision
        VideoQuality.SUPER_8K -> R.string.tv_quality_8k
        VideoQuality.HDR_VIVID -> R.string.tv_quality_hdr_vivid
    }
)

@Composable
internal fun SearchOrder.tvLocalizedLabel(): String = stringResource(
    when (this) {
        SearchOrder.TOTALRANK -> R.string.tv_search_order_totalrank
        SearchOrder.PUBDATE -> R.string.tv_search_order_pubdate
        SearchOrder.CLICK -> R.string.tv_search_order_click
        SearchOrder.DM -> R.string.tv_search_order_dm
        SearchOrder.STOW -> R.string.tv_search_order_stow
        SearchOrder.SCORES -> R.string.tv_search_order_scores
        SearchOrder.ATTENTION -> R.string.tv_search_order_attention
    }
)

@Composable
internal fun SearchDuration.tvLocalizedLabel(): String = stringResource(
    when (this) {
        SearchDuration.ALL -> R.string.tv_search_duration_all
        SearchDuration.UNDER_10MIN -> R.string.tv_search_duration_under_10min
        SearchDuration.TEN_TO_30MIN -> R.string.tv_search_duration_10_to_30min
        SearchDuration.THIRTY_TO_60MIN -> R.string.tv_search_duration_30_to_60min
        SearchDuration.OVER_60MIN -> R.string.tv_search_duration_over_60min
    }
)

private fun resolveTvLocale(context: Context): Locale {
    val locales = context.resources.configuration.locales
    return if (!locales.isEmpty) locales[0] else Locale.getDefault()
}

internal fun tvFormatStat(context: Context, count: Long): String {
    val locale = resolveTvLocale(context)
    if (locale.language == "zh") {
        return when {
            count >= 100_000_000L -> String.format(locale, context.getString(R.string.tv_fmt_stat_hundred_million), count / 100_000_000.0)
            count >= 10_000L -> String.format(locale, context.getString(R.string.tv_fmt_stat_ten_thousand), count / 10_000.0)
            else -> count.toString()
        }
    }
    return when {
        count >= 1_000_000_000L -> String.format(locale, context.getString(R.string.tv_fmt_stat_billion), count / 1_000_000_000.0)
        count >= 1_000_000L -> String.format(locale, context.getString(R.string.tv_fmt_stat_million), count / 1_000_000.0)
        count >= 1_000L -> String.format(locale, context.getString(R.string.tv_fmt_stat_thousand), count / 1_000.0)
        else -> count.toString()
    }
}

internal fun tvFormatProgress(context: Context, progress: Int, duration: Int): String {
    if (duration <= 0) return context.getString(R.string.tv_fmt_progress_watched)
    if (progress == -1) return context.getString(R.string.tv_fmt_progress_watched)
    if (progress == 0) return context.getString(R.string.tv_fmt_progress_unwatched)
    val percent = (progress.toFloat() / duration.toFloat() * 100).toInt()
    val locale = resolveTvLocale(context)
    return if (percent >= 99) {
        context.getString(R.string.tv_fmt_progress_finished)
    } else {
        String.format(locale, context.getString(R.string.tv_fmt_progress_percent), percent)
    }
}

internal fun tvFormatCommentTime(
    context: Context,
    timestampSeconds: Long,
    nowMs: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    if (timestampSeconds <= 0L) return ""
    val locale = resolveTvLocale(context)
    val published = Instant.ofEpochSecond(timestampSeconds).atZone(zoneId)
    val now = Instant.ofEpochMilli(nowMs).atZone(zoneId)
    val elapsedMinutes = ChronoUnit.MINUTES.between(published, now).coerceAtLeast(0L)
    if (elapsedMinutes < 1L) return context.getString(R.string.tv_fmt_just_now)
    if (elapsedMinutes < 60L) {
        return String.format(locale, context.getString(R.string.tv_fmt_minutes_ago), elapsedMinutes)
    }
    val elapsedHours = ChronoUnit.HOURS.between(published, now).coerceAtLeast(0L)
    if (elapsedHours < 24L) {
        return String.format(locale, context.getString(R.string.tv_fmt_hours_ago), elapsedHours)
    }
    val elapsedDays = ChronoUnit.DAYS.between(published.toLocalDate(), now.toLocalDate()).coerceAtLeast(0L)
    if (elapsedDays == 1L) {
        val time = DateTimeFormatter.ofPattern("HH:mm", locale).format(published)
        return String.format(locale, context.getString(R.string.tv_fmt_yesterday), time)
    }
    if (elapsedDays < 4L) {
        return String.format(locale, context.getString(R.string.tv_fmt_days_ago), elapsedDays)
    }
    val pattern = if (published.year == now.year) "MM-dd" else "yyyy-MM-dd"
    return DateTimeFormatter.ofPattern(pattern, locale).format(published)
}
