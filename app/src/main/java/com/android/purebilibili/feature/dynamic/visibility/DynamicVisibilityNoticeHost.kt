package com.android.purebilibili.feature.dynamic.visibility

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.window.DialogProperties
import com.android.purebilibili.feature.comment.visibility.VISIBILITY_APPEAL_URL
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppDialogAction

/** 发布入口共用结果提示，账号变化时丢弃旧结果，后台不弹出。 */
@Composable
internal fun DynamicVisibilityNoticeHost() {
    val identity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val notices by DynamicVisibilityFeedback.notices.collectAsStateWithLifecycle()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(identity) { DynamicVisibilityFeedback.retainAccount(identity) }
    val notice = notices.firstOrNull { it.identity == identity }
    if (notice != null && lifecycle.isAtLeast(Lifecycle.State.RESUMED)) {
        AppAlertDialog(
            onDismissRequest = { DynamicVisibilityFeedback.dismiss(notice) },
            properties = DialogProperties(dismissOnClickOutside = notice.manual),
            title = { AppText(stringResource(R.string.w11_vis_result_title)) },
            text = {
                Column {
                    AppText(notice.status.localizedMessage())
                    notice.text?.takeIf { it.isNotBlank() }?.let { AppText(stringResource(R.string.w11_vis_content_fmt, it)) }
                }
            },
            confirmButton = {
                AppDialogAction(onClick = { DynamicVisibilityFeedback.dismiss(notice) }) { AppText(stringResource(R.string.w11_got_it)) }
            },
            dismissButton = if (notice.status == DynamicVisibilityStatus.UNAVAILABLE) {
                {
                    AppTextButton(onClick = {
                        clipboard.setText(AnnotatedString("https://www.bilibili.com/opus/${notice.dynamicId}"))
                        DynamicVisibilityFeedback.dismiss(notice)
                        uriHandler.openUri(VISIBILITY_APPEAL_URL)
                    }) { AppText(stringResource(R.string.w11_appeal)) }
                }
            } else null,
        )
    }
}
