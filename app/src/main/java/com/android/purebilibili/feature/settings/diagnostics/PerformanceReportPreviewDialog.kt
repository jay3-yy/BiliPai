package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.performance.PERFORMANCE_PREVIEW_TITLE
import com.android.purebilibili.core.performance.PerformanceReportPreview
import com.android.purebilibili.core.performance.formatPreviewClipboardText
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.common.rememberClipboardCopyHandler
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.resolveAppExpandedContentDialogLayoutPolicy
import com.android.purebilibili.core.util.localizedString

/** 内容区滚动，标题与操作区由共用弹窗保留；同一布局适配玻璃、MD3 与 Miuix。 */
@Composable
internal fun PerformanceReportPreviewDialog(
    preview: PerformanceReportPreview,
    onDismiss: () -> Unit,
    onShareClick: (() -> Unit)? = null,
) {
    val copy = rememberClipboardCopyHandler()
    val text = remember(preview) { formatPreviewClipboardText(preview) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(PERFORMANCE_PREVIEW_TITLE) },
        contentLayout = resolveAppExpandedContentDialogLayoutPolicy(),
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onShareClick != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        AppTextButton(onClick = onShareClick) {
                            AppText(stringResource(R.string.perf_edit_feedback_and_share))
                        }
                    }
                }
                AppText(text, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
            }
        },
        confirmButton = { AppDialogAction(onClick = onDismiss) { AppText(localizedString(R.string.w15_off, "关闭")) } },
        dismissButton = { AppDialogAction(onClick = { copy(text, localizedString(R.string.w16b_perf_summary, "性能摘要")) }) { AppText(localizedString(R.string.w16b_copy_summary, "复制摘要")) } },
    )
}
