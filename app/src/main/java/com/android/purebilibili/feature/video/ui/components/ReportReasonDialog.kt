// 文件路径: feature/video/ui/components/ReportReasonDialog.kt
package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppDialogAction

/**
 * 举报原因选择对话框。
 *
 * 原定义随已删除的 CommentInputBar.kt 一起被移除，但 ReplyComponents 仍在使用。
 */
@Composable
fun ReportReasonDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onReport: (Int) -> Unit
) {
    if (!visible) return

    val reasons = listOf(
        1 to stringResource(R.string.w10v_report_spam),
        2 to stringResource(R.string.w10v_report_porn),
        3 to stringResource(R.string.w10v_report_flood),
        4 to stringResource(R.string.w10v_report_bait),
        5 to stringResource(R.string.w10v_report_spoiler),
        7 to stringResource(R.string.w10v_report_attack),
        8 to stringResource(R.string.w10v_report_offtopic),
        0 to stringResource(R.string.w10v_report_other)
    )

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w10v_report_reason_title), fontWeight = FontWeight.Bold) },
        text = {
            Column {
                reasons.forEach { (code, label) ->
                    AppTextButton(
                        onClick = { onReport(code) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppText(
                            text = label,
                            modifier = Modifier.fillMaxWidth(),
                            color = AppContentColors.primaryText()
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.w10v_cancel))
            }
        }
    )
}
