package com.android.purebilibili.feature.message

import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import com.android.purebilibili.core.ui.adaptive.isSecondaryOrStylusActionPressed
import androidx.compose.ui.input.pointer.pointerInput
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppCompactInputField
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppDialogAction

internal data class MessageAction(val title: String, val run: () -> Unit)

@Composable
internal fun MessageActionDialog(actions: List<MessageAction>, onDismiss: () -> Unit) {
    AppAlertDialog(onDismissRequest = onDismiss, text = {
        Column { actions.forEach { action ->
            AppTextButton(onClick = { onDismiss(); action.run() }, modifier = Modifier.fillMaxWidth()) { AppText(action.title) }
        } }
    }, confirmButton = {})
}

/** 鼠标右键与触屏长按使用同一操作集合。 */
internal fun Modifier.messageSecondaryClick(onClick: () -> Unit): Modifier = pointerInput(onClick) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            val primaryChange = event.changes.firstOrNull()
            if (
                event.type == PointerEventType.Press &&
                isSecondaryOrStylusActionPressed(event.buttons, primaryChange?.type)
            ) {
                onClick()
                event.changes.forEach { it.consume() }
            }
        }
    }
}

internal val privateMessageReportReasons = linkedMapOf(1 to localizedString(R.string.w14_msg_reason_porn, "色情低俗"), 2 to localizedString(R.string.w14_msg_reason_politics, "政治敏感"), 3 to localizedString(R.string.w14_msg_reason_illegal, "违法有害"), 4 to localizedString(R.string.w14_msg_reason_spam, "广告骚扰"), 5 to localizedString(R.string.w14_msg_reason_abuse, "人身攻击"), 6 to localizedString(R.string.w14_msg_reason_scam, "诈骗"), 0 to localizedString(R.string.w14_msg_reason_other, "其他问题"))

@Composable
internal fun MessageReportDialog(
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSubmit: (Int, String) -> Unit,
) {
    var selected by remember { mutableIntStateOf(4) }
    var description by remember { mutableStateOf("") }
    AppAlertDialog(onDismissRequest = { if (!busy) onDismiss() }, title = { AppText(stringResource(R.string.w14_msg_report_dm_title)) }, text = {
        Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
            privateMessageReportReasons.forEach { (id, label) ->
                AppTextButton(onClick = { selected = id }, enabled = !busy) { AppText((if (selected == id) "✓  " else "") + label) }
            }
            AppCompactInputField(value = description, onValueChange = { description = it }, placeholder = stringResource(if (selected == 0) R.string.w14_msg_report_reason_req else R.string.w14_msg_report_reason_opt), readOnly = busy)
            error?.let { AppText(it) }
        }
    }, confirmButton = {
        AppDialogAction(onClick = { onSubmit(selected, description.trim().ifBlank { privateMessageReportReasons.getValue(selected) }) }, enabled = !busy && (selected != 0 || description.isNotBlank())) { AppText(stringResource(if (busy) R.string.w14_submitting else R.string.w14_submit)) }
    }, dismissButton = { AppDialogAction(onClick = onDismiss, enabled = !busy) { AppText(stringResource(R.string.w14_cancel)) } })
}
