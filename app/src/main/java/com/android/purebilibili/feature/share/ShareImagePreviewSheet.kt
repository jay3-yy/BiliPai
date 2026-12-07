package com.android.purebilibili.feature.share

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import com.android.purebilibili.core.ui.LocalNavigationBackHandler
import com.android.purebilibili.core.ui.LocalPredictiveBackGestureEnabled
import com.android.purebilibili.core.ui.ModalWindowBackHandler
import com.android.purebilibili.core.ui.adaptive.externalImageDragSource
import com.android.purebilibili.core.ui.motion.rememberExpandablePreviewMotion
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.util.rememberStoragePermissionState
import com.android.purebilibili.feature.screenshot.saveAppScreenshotBitmapToGallery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShareImagePreviewSheet(document: ShareImageDocument, onDismiss: () -> Unit, modifier: Modifier = Modifier, capturedFiles: List<File> = emptyList(), loadDocument: (suspend () -> ShareImageDocument)? = null) {
    val context = LocalContext.current
    val isDarkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val scope = rememberCoroutineScope()
    var footer by remember(document.key) { mutableStateOf(true) }
    var files by remember(document.key) { mutableStateOf<List<File>>(emptyList()) }
    var loading by remember(document.key) { mutableStateOf(true) }
    var busy by remember(document.key) { mutableStateOf(false) }
    var error by remember(document.key) { mutableStateOf<String?>(null) }
    var status by remember(document.key) { mutableStateOf<String?>(null) }
    val savedFiles = remember(document.key) { mutableSetOf<String>() }
    var retry by remember(document.key) { mutableIntStateOf(0) }
    suspend fun save() {
        if (busy || loading || files.isEmpty()) return
        busy = true
        error = null
        try {
            files.forEach { file ->
                if (file.absolutePath in savedFiles) return@forEach
                val saved = withContext(Dispatchers.IO) {
                    val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: kotlin.error(context.getString(R.string.w15_shr_read_img_err))
                    try { saveAppScreenshotBitmapToGallery(context, bitmap, "BiliPai_${file.name}") } finally { bitmap.recycle() }
                }
                check(saved) { context.getString(R.string.w15_shr_saved_partial_fmt, savedFiles.size, files.size) }
                savedFiles += file.absolutePath
            }
            status = context.getString(R.string.w15_shr_saved_all_fmt, files.size)
        } catch (cancelled: CancellationException) { throw cancelled } catch (failure: Exception) { error = failure.message ?: context.getString(R.string.w15_save_failed) } finally { busy = false }
    }
    val permission = rememberStoragePermissionState { granted -> if (granted) scope.launch { save() } }
    LaunchedEffect(document, footer, retry, isDarkTheme) {
        loading = true
        files = emptyList()
        error = null
        status = null
        savedFiles.clear()
        try { files = capturedFiles.ifEmpty { renderShareImages(context, loadDocument?.invoke() ?: document, footer, isDarkTheme) } } catch (cancelled: CancellationException) { throw cancelled } catch (failure: Exception) { error = failure.message ?: context.getString(R.string.w15_shr_gen_img_retry) } finally { loading = false }
    }
    // 生成结果变更后重建预览会话，旧图片及其几何锚点不跨内容复用。
    val motion = key(document.key, files) { rememberExpandablePreviewMotion() }
    var selectedPath by rememberSaveable(document.key, files) { mutableStateOf<String?>(null) }
    val selected = files.firstOrNull { it.absolutePath == selectedPath }
    var selectedPainter by remember(document.key, files) { mutableStateOf<AsyncImagePainter?>(null) }
    // 点击时沿用已加载的缩略图 Painter，避免过渡首帧重新请求图片。
    val painter = selected?.let { selectedPainter ?: rememberAsyncImagePainter(it) }
    val scroll = rememberScrollState()
    val previewActive = motion.expanded && selected != null
    AppModalBottomSheet(
        modifier = modifier,
        onDismissRequest = { if (!busy) onDismiss() },
        dismissOnBackPress = !previewActive && !busy,
    ) {
        ModalWindowBackHandler(
            enabled = previewActive,
            predictive = motion.predictive && LocalPredictiveBackGestureEnabled.current,
            onStarted = motion.onBackStarted,
            onProgress = motion.onBackProgress,
            onCancelled = motion.onBackCancelled,
            onCompleted = motion.close,
        )
        LocalNavigationBackHandler(
            enabled = previewActive && Build.VERSION.SDK_INT < 33,
            onBackCompleted = motion.close,
        )
        ShareImagePreviewContainer(
            progress = { motion.progress.value },
            expanded = previewActive,
            painter = painter,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.85f).dp),
            compact = { imageModifier, viewportModifier ->
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppText(stringResource(R.string.w15_shr_img_preview_fmt, document.title))
                    if (loading) AppText(stringResource(R.string.w15_shr_loading_render))
                    if (files.size > 1) AppText(stringResource(R.string.w15_shr_multi_page_note_fmt, files.size))
                    if (files.isNotEmpty()) AppText(stringResource(R.string.w15_shr_tap_img_expand))
                    AppLazyColumn(
                        Modifier.fillMaxWidth().weight(1f, fill = false).then(viewportModifier),
                        userScrollEnabled = !previewActive,
                    ) {
                        items(files, key = { it.absolutePath }) { file ->
                            val bounds = remember(file) { shareImageAspectRatio(file) }
                            val thumbnailPainter = rememberAsyncImagePainter(file)
                            val shareUri = remember(context, file) {
                                runCatching {
                                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                }.getOrNull()
                            }
                            val image = Modifier
                                .fillMaxWidth()
                                .aspectRatio(bounds)
                                .externalImageDragSource(
                                    uri = shareUri,
                                    label = document.title.ifBlank { "BiliPai" },
                                    previewTitle = document.title.ifBlank { stringResource(R.string.w15_shr_share_image) },
                                    mimeType = if (file.extension.equals("jpg", ignoreCase = true) ||
                                        file.extension.equals("jpeg", ignoreCase = true)
                                    ) "image/jpeg" else "image/png",
                                    enabled = !busy && !previewActive,
                                )
                                .clickable(
                                    enabled = !busy && !previewActive,
                                    role = Role.Button,
                                    onClickLabel = stringResource(R.string.w15_shr_expand_img_cd),
                                ) {
                                    selectedPainter = thumbnailPainter
                                    selectedPath = file.absolutePath
                                    scope.launch { scroll.scrollTo(0) }
                                    motion.open()
                                }
                                .then(if (file == selected) imageModifier else Modifier)
                            if (file == selected && painter != null) {
                                Image(painter, stringResource(R.string.w15_shr_share_img_n_cd_fmt, files.indexOf(file) + 1), modifier = image)
                            } else {
                                Image(thumbnailPainter, stringResource(R.string.w15_shr_share_img_n_cd_fmt, files.indexOf(file) + 1), modifier = image)
                            }
                        }
                    }
                    if (capturedFiles.isEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                        AppCheckbox(checked = footer, onCheckedChange = { if (!busy && !loading) footer = it })
                        AppText(stringResource(R.string.w15_shr_show_qr_footer))
                    }
                    error?.let { AppText(it); AppTextButton(onClick = { retry++ }, enabled = !loading && !busy) { AppText(stringResource(R.string.w15_shr_regen)) } }
                    status?.let { AppText(it) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.weight(1f)) { AppText(stringResource(R.string.w15_close)) }
                        AppButton(onClick = {
                            try { shareImageFiles(context, files) } catch (_: Exception) { error = context.getString(R.string.w15_shr_open_img_share_err) }
                        }, enabled = !loading && !busy && files.isNotEmpty(), modifier = Modifier.weight(1f)) { AppText(stringResource(R.string.w15_share)) }
                        AppButton(onClick = { if (permission.isGranted) scope.launch { save() } else permission.request() }, enabled = !loading && !busy && files.isNotEmpty(), modifier = Modifier.weight(1f)) { AppText(stringResource(if (busy) R.string.w15_saving else R.string.w15_save)) }
                    }
                }
            },
            preview = { imageModifier, viewportModifier ->
                Column(Modifier.fillMaxSize().navigationBarsPadding().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        AppText(stringResource(R.string.w15_shr_img_page_fmt, files.indexOf(selected) + 1, files.size), modifier = Modifier.weight(1f))
                        AppTextButton(onClick = motion.close, enabled = previewActive) { AppText(stringResource(R.string.w15_collapse)) }
                    }
                    Box(
                        Modifier.fillMaxWidth().weight(1f).clipToBounds().then(viewportModifier)
                            .verticalScroll(scroll, enabled = previewActive),
                    ) {
                        if (selected != null && painter != null) {
                            val ratio = remember(selected) { shareImageAspectRatio(selected) }
                            Image(
                                painter,
                                stringResource(R.string.w15_shr_img_scroll_cd_fmt, files.indexOf(selected) + 1),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().aspectRatio(ratio).then(imageModifier),
                            )
                        }
                    }
                }
            },
        )
    }
}

private fun shareImageAspectRatio(file: File): Float {
    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        BitmapFactory.decodeFile(file.absolutePath, this)
    }
    return if (bounds.outWidth > 0 && bounds.outHeight > 0) {
        bounds.outWidth.toFloat() / bounds.outHeight
    } else 1f
}
