package com.android.purebilibili.feature.video.ui.components

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.video.util.captureAndSaveVideoScreenshotUri
import com.android.purebilibili.feature.video.util.buildScreenshotFileName
import com.android.purebilibili.feature.video.util.saveScreenshotToGalleryUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction

/** Captures a frame, saves it first, then offers to share that exact saved image or invoke [onScreenshotSaved]. */
@Composable
internal fun rememberVideoScreenshotAction(
    captureBitmap: (suspend (PlayerView, Int, Int) -> Bitmap?)? = null,
    onScreenshotSaved: ((Uri) -> Unit)? = null,
): (PlayerView, Int, Int, String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingShareUri by remember { mutableStateOf<Uri?>(null) }
    var capturing by remember { mutableStateOf(false) }

    pendingShareUri?.let { uri ->
        AppAlertDialog(
            onDismissRequest = { pendingShareUri = null },
            title = { AppText(stringResource(R.string.w10v_screenshot_saved_title)) },
            text = { AppText(stringResource(R.string.w10v_screenshot_saved_body)) },
            confirmButton = {
                AppDialogAction(onClick = {
                    try {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            clipData = ClipData.newRawUri(context.getString(R.string.w10v_video_screenshot), uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, context.getString(R.string.w10v_share_video_screenshot)))
                        pendingShareUri = null
                    } catch (_: Exception) {
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w10v_share_open_failed))
                    }
                }) { AppText(stringResource(R.string.w10v_share_action)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingShareUri = null }) { AppText(stringResource(R.string.w10v_dont_share_now)) }
            },
        )
    }

    return { playerView, width, height, title ->
        if (!capturing && pendingShareUri == null) {
            capturing = true
            scope.launch {
                try {
                    val uri = if (captureBitmap == null) {
                        captureAndSaveVideoScreenshotUri(
                            context = context,
                            playerView = playerView,
                            videoWidth = width,
                            videoHeight = height,
                            videoTitle = title,
                        )
                    } else {
                        captureBitmap(playerView, width, height)?.let { bitmap ->
                            try {
                                saveScreenshotToGalleryUri(
                                    context, bitmap,
                                    buildScreenshotFileName(title, System.currentTimeMillis()),
                                )
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                    if (uri == null) {
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w10v_screenshot_failed))
                    } else if (onScreenshotSaved != null) {
                        onScreenshotSaved(uri)
                    } else {
                        pendingShareUri = uri
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w10v_screenshot_failed))
                } finally {
                    capturing = false
                }
            }
        }
    }
}
