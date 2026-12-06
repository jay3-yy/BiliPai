package com.android.purebilibili.core.performance
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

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
)
