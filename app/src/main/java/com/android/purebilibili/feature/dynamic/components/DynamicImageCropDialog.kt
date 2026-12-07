package com.android.purebilibili.feature.dynamic.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppPredictiveDialog as Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.toBitmap
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.feature.screenshot.AppScreenshotCropRect
import com.android.purebilibili.feature.screenshot.AppScreenshotRegionOverlay
import com.android.purebilibili.feature.screenshot.cropAppScreenshotBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@Composable
internal fun DynamicImageCropDialog(source: String, onDismiss: () -> Unit, onCropped: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember(source) { mutableStateOf<Bitmap?>(null) }
    var selected by remember(source) { mutableStateOf<AppScreenshotCropRect?>(null) }
    var error by remember(source) { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(source) {
        try {
            val result = SingletonImageLoader.get(context).execute(
                ImageRequest.Builder(context).data(source).size(4096, 4096).allowHardware(false)
                    .apply { if (source.startsWith("https://") || source.startsWith("http://")) {
                        httpHeaders(NetworkHeaders.Builder().set("Referer", "https://www.bilibili.com/").build())
                    } }.build()
            )
            bitmap = (result as? SuccessResult)?.image?.toBitmap()
            if (bitmap == null) error = context.getString(R.string.w11_img_load_failed_retry)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            error = context.getString(R.string.w11_img_load_failed_retry)
        }
    }
    if (error != null) {
        AppAlertDialog(
            onDismissRequest = onDismiss,
            title = { AppText(stringResource(R.string.w11_crop_image)) },
            text = { AppText(error.orEmpty()) },
            confirmButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w11_confirm)) } },
        )
    } else {
        Dialog(onDismissRequest = { if (!saving) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
                AppText(stringResource(R.string.w11_crop_hint), color = Color.White, modifier = Modifier.padding(16.dp))
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val image = bitmap
                    if (image == null) {
                        AppText(stringResource(R.string.w11_loading_image_dots), color = Color.White)
                    } else {
                        val ratio = image.width.toFloat() / image.height.coerceAtLeast(1)
                        val width = minOf(maxWidth, maxHeight * ratio)
                        val height = width / ratio
                        Box(Modifier.width(width).height(height)) {
                            AppScreenshotRegionOverlay(
                                bitmap = image,
                                saving = saving,
                                showControls = false,
                                adjustableSelection = true,
                                onSelectionChanged = { selected = it },
                                onCancel = onDismiss,
                                onSaveRegion = {},
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppOutlinedButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.weight(1f)) { AppText(stringResource(R.string.w11_cancel)) }
                    AppButton(onClick = {
                        val image = bitmap ?: return@AppButton
                        val rect = selected ?: return@AppButton
                        saving = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val cropped = cropAppScreenshotBitmap(image, rect) ?: error(context.getString(R.string.w11_cannot_crop_img))
                                    try {
                                        val directory = File(context.cacheDir, "dynamic_crops")
                                        check(directory.isDirectory || directory.mkdirs()) { context.getString(R.string.w11_cannot_save_crop_img) }
                                        directory.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 7L * 24 * 60 * 60 * 1000 }?.forEach { it.delete() }
                                        val file = File(directory, "${UUID.randomUUID()}.png")
                                        try {
                                            file.outputStream().use { check(cropped.compress(Bitmap.CompressFormat.PNG, 100, it)) { context.getString(R.string.w11_cannot_save_crop_img) } }
                                            check(file.length() <= 15L * 1024 * 1024) { context.getString(R.string.w11_crop_over_15mb) }
                                        } catch (e: Exception) {
                                            file.delete()
                                            throw e
                                        }
                                        Uri.fromFile(file).toString()
                                    } finally {
                                        if (cropped !== image) cropped.recycle()
                                    }
                                }
                            }
                            saving = false
                            result.fold(onSuccess = onCropped, onFailure = { error = it.message ?: context.getString(R.string.w11_crop_failed) })
                        }
                    }, enabled = selected != null && !saving, modifier = Modifier.weight(1f)) {
                        AppText(stringResource(if (saving) R.string.w11_saving_dots else R.string.w11_done))
                    }
                }
            }
        }
    }
}
