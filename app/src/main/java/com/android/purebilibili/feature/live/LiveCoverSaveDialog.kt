package com.android.purebilibili.feature.live
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.download.DownloadManager
import kotlinx.coroutines.launch
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun LiveCoverSaveDialog(card: LiveRoomCardUiModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w12_live_save_cover)) },
        text = { AppText(card.title) },
        confirmButton = {
            AppDialogAction(onClick = {
                scope.launch {
                    val saved = DownloadManager.saveImageToGallery(context, card.coverUrl, card.title)
                    AppStatusPillBus.showOrToast(context, context.getString(if (saved) R.string.w12_live_cover_saved else R.string.w12_live_cover_save_failed))
                    onDismiss()
                }
            }) { AppText(stringResource(R.string.w12_save)) }
        },
        dismissButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w12_cancel)) } },
    )
}
