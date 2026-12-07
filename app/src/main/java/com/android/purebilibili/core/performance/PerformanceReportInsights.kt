package com.android.purebilibili.core.performance

import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import java.util.Locale

internal data class PerformanceSceneInput(
    val windowId: Int, val page: String, val interaction: String, val frames: PerformanceFrameSummary,
)
internal data class PerformancePageInsight(
    val windowId: Int, val page: String, val frames: PerformanceFrameSummary, val interactions: List<String>,
)
internal data class PerformanceIntervalInsight(
    val startOffsetMs: Double, val endOffsetMs: Double, val windowIdAtEnd: Int?, val pageAtEnd: String?,
    val frames: Long, val jankyFrames: Long, val cpuPercentOneCore: Double,
    val hwuiDeadlineFrames: Long, val hwuiMissedDeadlines: Long,
    val longFrames100Ms: Long? = null,
)
internal data class PerformanceMarkerInput(val offsetMs: Double, val reviewFromMs: Double, val windowId: Int?)
internal data class PerformanceMarkerInsight(val marker: PerformanceMarkerInput, val intervals: List<PerformanceIntervalInsight>)
internal data class PerformanceReportInsights(
    val pages: List<PerformancePageInsight>, val intervals: List<PerformanceIntervalInsight>,
    val markers: List<PerformanceMarkerInsight>, val summaryText: String,
)

/** 按窗口、页面和采样时段汇总报告。 */
internal fun buildPerformanceReportInsights(
    scenes: List<PerformanceSceneInput>, intervals: List<PerformanceIntervalInsight>, markers: List<PerformanceMarkerInput>,
): PerformanceReportInsights {
    val pages = scenes
        .groupBy { it.windowId to it.page }
        .map { (identity, entries) ->
            val total = PerformanceFrameSummary()
            entries.forEach { total.merge(it.frames) }
            PerformancePageInsight(identity.first, identity.second, total, entries.map { it.interaction }.distinct().sorted())
        }
        .filter { it.frames.jankyFrames > 0 || it.frames.longFrames100Ms > 0 }
        .sortedWith(compareByDescending<PerformancePageInsight> { it.frames.longFrames100Ms }
            .thenByDescending { it.frames.jankyFrames }
            .thenByDescending { it.frames.jankyFrames.toDouble() / it.frames.frames }
            .thenByDescending { it.frames.maxDurationNanos }
            .thenBy { it.windowId }.thenBy { it.page })
        .take(10)
    val problemIntervals = intervals.filter { it.jankyFrames > 0 || it.hwuiMissedDeadlines > 0 || (it.longFrames100Ms ?: 0) > 0 }
        .sortedWith(compareByDescending<PerformanceIntervalInsight> { it.longFrames100Ms ?: 0 }
            .thenByDescending { it.jankyFrames }
            .thenByDescending { it.hwuiMissedDeadlines }.thenBy { it.startOffsetMs })
        .take(10)
    val marked = markers.map { marker ->
        PerformanceMarkerInsight(marker, intervals.filter {
            it.startOffsetMs < marker.offsetMs && it.endOffsetMs > marker.reviewFromMs
        })
    }
    val text = formatPerformanceSummary(
        pages.map { page ->
            PerformancePageSummaryRow(page.windowId, page.page, page.frames.frames, page.frames.jankyFrames,
                page.frames.percentileUpperBoundMs(.95), page.frames.maxDurationNanos / 1_000_000.0, page.interactions,
                page.frames.longFrames100Ms)
        },
        problemIntervals,
        marked,
    )
    return PerformanceReportInsights(pages, problemIntervals, marked, text)
}

internal data class PerformancePageSummaryRow(
    val windowId: Int, val page: String, val frames: Long, val jankyFrames: Long,
    val p95MsUpperBound: Int?, val maxUiMs: Double, val interactions: List<String>,
    val longFrames100Ms: Long? = null,
)

internal fun formatPerformanceSummary(
    pages: List<PerformancePageSummaryRow>, intervals: List<PerformanceIntervalInsight>, markers: List<PerformanceMarkerInsight>,
): String = buildString {
    appendLine(localizedString(R.string.w18_perf_summary_title, "页面性能摘要"))
    appendLine()
    appendLine(localizedString(R.string.w18_perf_jank_pages_title, "卡顿页面"))
    if (pages.isEmpty()) appendLine(localizedString(R.string.w18_perf_no_jank_pages, "本次未记录到卡顿页面。"))
    val sep = localizedString(R.string.w18_perf_list_sep, "、")
    pages.forEachIndexed { index, page ->
        val pageLabel = performancePageLabel(page.page)
        appendLine(localizedString(R.string.w18_perf_page_window_fmt, "${index + 1}. $pageLabel · 窗口 ${page.windowId}", index + 1, pageLabel, page.windowId))
        val pct = decimal(page.jankyFrames * 100.0 / page.frames)
        appendLine(localizedString(R.string.w18_perf_jank_frames_pct_fmt, "卡顿 ${page.jankyFrames}/${page.frames} 帧（$pct%）", page.jankyFrames, page.frames, pct))
        page.longFrames100Ms?.let { appendLine(localizedString(R.string.w18_perf_long_frames_threshold_fmt, "≥100ms 长帧：$it 帧（独立于系统卡顿阈值）", it)) }
        val p95Text = durationBucket(page.p95MsUpperBound)
        val maxUiText = decimal(page.maxUiMs)
        appendLine(localizedString(R.string.w18_perf_p95_max_fmt, "95% 的帧耗时：$p95Text；最长 ${maxUiText}ms", p95Text, maxUiText))
        val ops = page.interactions.joinToString(sep) { interactionLabel(it) }
        appendLine(localizedString(R.string.w18_perf_ops_fmt, "操作：$ops", ops))
    }
    appendLine()
    appendLine(localizedString(R.string.w18_perf_jank_intervals_title, "卡顿时段"))
    if (intervals.isEmpty()) appendLine(localizedString(R.string.w18_perf_no_jank_intervals, "本次未记录到卡顿采样时段。"))
    intervals.forEachIndexed { index, interval ->
        val hardware = if (interval.hwuiDeadlineFrames == 0L) localizedString(R.string.w18_perf_not_collected, "未采集")
        else localizedString(R.string.w18_perf_frames_ratio_fmt, "${interval.hwuiMissedDeadlines}/${interval.hwuiDeadlineFrames} 帧", interval.hwuiMissedDeadlines, interval.hwuiDeadlineFrames)
        appendLine("${index + 1}. ${timeRange(interval.startOffsetMs, interval.endOffsetMs)}")
        appendLine(uiFrameText(interval.frames, interval.jankyFrames))
        interval.longFrames100Ms?.let { appendLine(localizedString(R.string.w18_perf_long_frames_fmt, "≥100ms 长帧：$it 帧", it)) }
        appendLine(localizedString(R.string.w18_perf_hwui_fmt, "渲染超期（HWUI）：$hardware", hardware))
        val cpuText = decimal(interval.cpuPercentOneCore)
        appendLine(localizedString(R.string.w18_perf_cpu_fmt, "CPU：$cpuText%（单核为 100%）", cpuText))
        val position = interval.pageAtEnd?.let(::performancePageLabel) ?: localizedString(R.string.w18_perf_page_unrecorded, "页面未记录")
        val window = interval.windowIdAtEnd?.let { localizedString(R.string.w18_perf_window_suffix_fmt, " · 窗口 $it", it) }.orEmpty()
        appendLine(localizedString(R.string.w18_perf_end_pos_fmt, "采样结束时：$position$window", position, window))
    }
    appendLine()
    appendLine(localizedString(R.string.w18_perf_markers_title, "问题标记"))
    if (markers.isEmpty()) appendLine(localizedString(R.string.w18_perf_no_markers, "本次未添加问题标记。"))
    markers.forEachIndexed { index, item ->
        val markerSec = decimal(item.marker.offsetMs / 1_000)
        appendLine(localizedString(R.string.w18_perf_marker_sec_fmt, "${index + 1}. 标记 $markerSec 秒", index + 1, markerSec))
        val reviewRange = timeRange(item.marker.reviewFromMs, item.marker.offsetMs)
        appendLine(localizedString(R.string.w18_perf_review_range_fmt, "回看范围：$reviewRange", reviewRange))
        if (item.intervals.isEmpty()) appendLine(localizedString(R.string.w18_perf_marker_no_samples, "该时段没有采样记录。"))
        else {
            val sampleRange = timeRange(item.intervals.minOf { it.startOffsetMs }, item.intervals.maxOf { it.endOffsetMs })
            appendLine(localizedString(R.string.w18_perf_sample_range_cnt_fmt, "采样范围：$sampleRange，共 ${item.intervals.size} 段", sampleRange, item.intervals.size))
            appendLine(uiFrameText(item.intervals.sumOf { it.frames }, item.intervals.sumOf { it.jankyFrames }))
        }
    }
}

private fun uiFrameText(frames: Long, jankyFrames: Long) =
    if (frames == 0L) localizedString(R.string.w18_perf_ui_frames_uncollected, "界面帧：未采集")
    else localizedString(R.string.w18_perf_ui_jank_fmt, "界面卡顿：$jankyFrames/$frames 帧", jankyFrames, frames)

private fun interactionLabel(value: String) = when (value) {
    "idle" -> localizedString(R.string.w18_perf_op_idle, "页面停留（未标记滚动或切换）")
    "scroll" -> localizedString(R.string.w18_perf_op_scroll, "滚动")
    "transition" -> localizedString(R.string.w18_perf_op_transition, "页面切换")
    else -> value
}

internal fun performancePageLabel(value: String) = when (value) {
    "home" -> localizedString(R.string.w18_perf_page_home, "首页")
    "dynamic" -> localizedString(R.string.w18_perf_page_dynamic, "动态")
    "profile" -> localizedString(R.string.w18_perf_page_profile, "个人中心")
    "settings", "settings_category" -> localizedString(R.string.w18_perf_page_settings, "设置")
    "search" -> localizedString(R.string.w18_perf_page_search, "搜索")
    "search_trending" -> localizedString(R.string.w18_perf_page_search_trending, "热门搜索")
    "space" -> localizedString(R.string.w18_perf_page_space, "UP 主空间")
    "video", "video_player" -> localizedString(R.string.w18_perf_page_video, "视频详情")
    "history" -> localizedString(R.string.w18_perf_page_history, "历史记录")
    "favorite" -> localizedString(R.string.w18_perf_page_favorite, "收藏")
    "watch_later" -> localizedString(R.string.w18_perf_page_watch_later, "稍后再看")
    "listen_video" -> localizedString(R.string.w18_perf_page_listen_video, "听视频")
    "live_list" -> localizedString(R.string.w18_perf_page_live_list, "直播列表")
    "appearance_settings" -> com.android.purebilibili.feature.settings.SettingsRootCategory.APPEARANCE_THEME.title
    "playback_settings" -> localizedString(R.string.w18_perf_page_playback_settings, "播放设置")
    "animation_settings" -> com.android.purebilibili.feature.settings.SettingsRootCategory.ANIMATION_HAPTICS.title
    "home_settings" -> localizedString(R.string.w18_perf_page_home_settings, "首页与动态设置")
    "bottom_bar_settings" -> localizedString(R.string.w18_perf_page_bottom_bar_settings, "导航布局")
    "unknown" -> localizedString(R.string.w18_perf_page_unrecorded, "页面未记录")
    else -> value
}

private fun decimal(value: Double) = String.format(Locale.ROOT, "%.1f", value)
private fun durationBucket(ms: Int?) = when (ms) {
    null -> localizedString(R.string.w18_perf_not_collected, "未采集")
    501 -> localizedString(R.string.w18_perf_dur_gt500, ">500ms")
    else -> localizedString(R.string.w18_perf_dur_le_fmt, "≤${ms}ms", ms)
}
private fun timeRange(startMs: Double, endMs: Double): String {
    val startStr = decimal(startMs / 1_000)
    val endStr = decimal(endMs / 1_000)
    return localizedString(R.string.w18_perf_time_range_fmt, "$startStr～$endStr 秒", startStr, endStr)
}
