package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.performance.PERFORMANCE_PREVIEW_TITLE
import com.android.purebilibili.core.performance.PerformanceReportPreview
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.common.rememberClipboardCopyHandler
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.resolveAppExpandedContentDialogLayoutPolicy
import java.text.DateFormat
import java.util.Date
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/** 内容区滚动，标题与操作区由共用弹窗保留；同一布局适配玻璃、MD3 与 Miuix。 */
@Composable
internal fun PerformanceReportPreviewDialog(preview: PerformanceReportPreview, onDismiss: () -> Unit) {
    val copy = rememberClipboardCopyHandler()
    val text = remember(preview) {
        buildString {
            appendLine(localizedString(R.string.w16b_perf_dlg_ver_fmt, "版本：${preview.version}（${preview.buildType}）", preview.version, preview.buildType))
            appendLine(localizedString(R.string.w16b_perf_dlg_dev_fmt, "设备：${preview.device}", preview.device))
            appendLine(localizedString(R.string.w16b_perf_dlg_start_fmt, "开始时间：${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(preview.startedWallMs))}", DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(preview.startedWallMs))))
            appendLine(localizedString(R.string.w16b_perf_dlg_dur_fmt, "采集时长：${preview.elapsedMs / 60_000} 分 ${preview.elapsedMs / 1_000 % 60} 秒（包含后台时间）", preview.elapsedMs / 60_000, preview.elapsedMs / 1_000 % 60))
            val state = when (preview.stopReason) {
                "user" -> localizedString(R.string.w16b_perf_stop_user, "用户结束并保存")
                "time_limit" -> localizedString(R.string.w16b_perf_stop_limit, "达到采集时限")
                "checkpoint_unfinished" -> localizedString(R.string.w16b_perf_stop_ckpt, "检查点，采集尚未正常结束")
                "storage_error" -> localizedString(R.string.w16b_perf_stop_err, "保存报告时遇到错误")
                else -> localizedString(R.string.w16b_perf_stop_unknown, "未知结束状态")
            }
            appendLine(localizedString(R.string.w16b_perf_dlg_status_fmt, "状态：$state", state))
            appendLine()
            append(preview.summary ?: localizedString(R.string.w16b_perf_no_summary, "这份报告未包含摘要。"))
        }
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(PERFORMANCE_PREVIEW_TITLE) },
        contentLayout = resolveAppExpandedContentDialogLayoutPolicy(),
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                AppText(text, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
            }
        },
        confirmButton = { AppDialogAction(onClick = onDismiss) { AppText(localizedString(R.string.w15_off, "关闭")) } },
        dismissButton = { AppDialogAction(onClick = { copy(text, localizedString(R.string.w16b_perf_summary, "性能摘要")) }) { AppText(localizedString(R.string.w16b_copy_summary, "复制摘要")) } },
    )
}
