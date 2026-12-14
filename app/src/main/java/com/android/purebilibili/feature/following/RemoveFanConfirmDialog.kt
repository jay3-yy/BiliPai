package com.android.purebilibili.feature.following

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun RemoveFanConfirmDialog(
    name: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppAlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w14_remove_fan)) },
        text = { AppText(stringResource(R.string.w14_remove_fan_confirm_fmt, name.ifBlank { stringResource(R.string.w14_that_user) })) },
        confirmButton = { AppDialogAction(onClick = onConfirm) { AppText(stringResource(R.string.w14_remove)) } },
        dismissButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w14_cancel)) } },
    )
}
