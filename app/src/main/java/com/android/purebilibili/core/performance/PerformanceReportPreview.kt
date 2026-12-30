package com.android.purebilibili.core.performance

import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import org.json.JSONObject
import java.io.File

internal const val PERFORMANCE_PREVIEW_SETTING_ID = "diagnostics.performance_preview"
internal val PERFORMANCE_PREVIEW_TITLE: String get() = localizedString(R.string.w17_perf_view_summary, "查看性能摘要")

internal data class PerformanceReportPreview(
    val version: String,
    val buildType: String,
    val device: String,
    val startedWallMs: Long,
    val elapsedMs: Long,
    val stopReason: String,
    val summary: String?,
    val historyId: String? = null,
    val foregroundMs: Long? = null,
    val totalFrames: Long? = null,
    val jankyFrames: Long? = null,
    val longFrames100Ms: Long? = null,
    val stallCount: Int = 0,
    val markerCount: Int = 0,
    val quickHeadline: String? = null,
    val userFeedback: PerformanceUserFeedback = PerformanceUserFeedback(),
)

internal data class PerformanceExportBundle(
    val file: File,
    val fileName: String,
    val subject: String,
    val shareText: String,
    val preview: PerformanceReportPreview,
)

internal fun buildPerformanceReportPreview(report: JSONObject): PerformanceReportPreview {
    val environment = report.getJSONObject("environment")
    val framesObj = report.optJSONObject("frames")
    val historyId = if (report.has("startedWallMs") && report.has("startedMonotonicNs")) {
        performanceHistoryId(report)
    } else {
        null
    }
    return PerformanceReportPreview(
        version = environment.getString("version"),
        buildType = environment.getString("buildType"),
        device = "${environment.getString("manufacturer")} ${environment.getString("model")}",
        startedWallMs = report.getLong("startedWallMs"),
        elapsedMs = report.getLong("elapsedMs"),
        stopReason = report.getString("stopReason"),
        summary = savedPerformanceSummary(report),
        historyId = historyId,
        foregroundMs = if (report.has("foregroundMs")) report.optLong("foregroundMs") else null,
        totalFrames = framesObj?.optLong("frames"),
        jankyFrames = framesObj?.optLong("jankyFrames"),
        longFrames100Ms = if (framesObj == null || framesObj.isNull("longFrames100Ms")) null else framesObj.optLong("longFrames100Ms"),
        stallCount = report.optJSONArray("latest40MainThreadStalls")?.length() ?: 0,
        markerCount = report.optJSONArray("markers")?.length()
            ?: report.optJSONObject("analysis")?.optJSONArray("markedWindows")?.length()
            ?: 0,
        quickHeadline = if (framesObj != null) buildQuickDiagnosisHeadline(report) else null,
        userFeedback = parsePerformanceUserFeedback(report),
    )
}
