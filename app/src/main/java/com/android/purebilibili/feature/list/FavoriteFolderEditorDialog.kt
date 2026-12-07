package com.android.purebilibili.feature.list

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.util.PickGalleryVisualMedia
import com.android.purebilibili.data.model.response.FavoriteInfo
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.AppStatusPillBus

private const val MAX_DECODE_DIMENSION_PX = 2560

@Composable
internal fun FavoriteFolderEditorDialog(
    folder: FavoriteInfo,
    accountKey: AccountSessionIdentity,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean, Uri?) -> Unit,
) {
    var title by rememberSaveable(folder.id, accountKey) { mutableStateOf(folder.title) }
    var intro by rememberSaveable(folder.id, accountKey) { mutableStateOf(folder.intro) }
    var isPrivate by rememberSaveable(folder.id, accountKey) {
        mutableStateOf(isFavoriteFolderPrivate(folder.attr))
    }
    var sourceCoverUriString by rememberSaveable(folder.id, accountKey) { mutableStateOf<String?>(null) }
    var coverUriString by rememberSaveable(folder.id, accountKey) { mutableStateOf<String?>(null) }
    var pendingCropUriString by rememberSaveable(folder.id, accountKey) { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(isSaving) {
        if (isSaving) focusManager.clearFocus(force = true)
    }
    val coverPicker = rememberLauncherForActivityResult(PickGalleryVisualMedia()) { uri ->
        if (!isSaving && uri != null) {
            sourceCoverUriString = uri.toString()
            pendingCropUriString = uri.toString()
        }
    }
    val fieldModifier = Modifier
        .fillMaxWidth()
        .focusProperties { canFocus = !isSaving }

    AppAlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isSaving,
            dismissOnClickOutside = !isSaving,
        ),
        title = { AppText(stringResource(R.string.w13_edit_info)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.55f).dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
            ) {
                AppTextField(
                    value = title,
                    onValueChange = { if (!isSaving) title = it },
                    modifier = fieldModifier,
                    label = stringResource(R.string.w13_name),
                    placeholder = stringResource(R.string.w13_folder_name_hint),
                )
                AppText(stringResource(R.string.w13_cover))
                val cover = coverUriString ?: folder.cover
                if (cover.isNotBlank()) {
                    AsyncImage(
                        model = cover,
                        contentDescription = stringResource(R.string.w13_folder_cover_cd),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(FAVORITE_COVER_ASPECT_RATIO)
                            .clip(AppShapes.mediaCover()),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTextButton(
                        enabled = !isSaving,
                        onClick = {
                            coverPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    ) {
                        AppText(stringResource(R.string.w13_pick_cover_gallery))
                    }
                    if (sourceCoverUriString != null) {
                        AppTextButton(
                            enabled = !isSaving,
                            onClick = { pendingCropUriString = sourceCoverUriString },
                        ) {
                            AppText(stringResource(R.string.release648_cover_adjust))
                        }
                    }
                }
                AppTextField(
                    value = intro,
                    onValueChange = { if (!isSaving) intro = it },
                    modifier = fieldModifier,
                    label = stringResource(R.string.w13_intro),
                    placeholder = stringResource(R.string.w13_optional),
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AppText(stringResource(if (isPrivate) R.string.w13_private_folder else R.string.w13_public_folder))
                    AppSwitch(
                        checked = isPrivate,
                        onCheckedChange = { if (!isSaving) isPrivate = it },
                        enabled = !isSaving,
                    )
                }
            }
        },
        confirmButton = {
            AppTextButton(
                enabled = !isSaving && title.isNotBlank(),
                onClick = {
                    if (!isSaving && title.isNotBlank()) {
                        focusManager.clearFocus(force = true)
                        onSave(title, intro, isPrivate, coverUriString?.let(Uri::parse))
                    }
                },
            ) {
                AppText(stringResource(if (isSaving) R.string.w13_saving else R.string.w13_save))
            }
        },
        dismissButton = {
            AppTextButton(enabled = !isSaving, onClick = onDismiss) {
                AppText(stringResource(R.string.w13_cancel))
            }
        },
    )

    pendingCropUriString?.let { rawUri ->
        FavoriteCoverCropDialog(
            sourceUri = Uri.parse(rawUri),
            onDismiss = { pendingCropUriString = null },
            onCropped = { croppedUri ->
                coverUriString = croppedUri.toString()
                pendingCropUriString = null
            },
        )
    }
}

@Composable
private fun FavoriteCoverCropDialog(
    sourceUri: Uri,
    onDismiss: () -> Unit,
    onCropped: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var decodedBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(sourceUri) { mutableStateOf<String?>(null) }
    var isCropping by remember(sourceUri) { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var transform by remember(sourceUri) { mutableStateOf(FavoriteCoverCropTransform()) }

    LaunchedEffect(sourceUri) {
        loadError = null
        decodedBitmap = null
        try {
            val loaded = withContext(Dispatchers.IO) {
                decodeCoverBitmapForCrop(context, sourceUri)
            }
            if (loaded == null) {
                loadError = context.getString(R.string.release648_cover_read_error)
            } else {
                decodedBitmap = loaded
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            loadError = e.message ?: context.getString(R.string.release648_cover_read_error)
        }
    }

    AppAlertDialog(
        onDismissRequest = { if (!isCropping) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isCropping,
            dismissOnClickOutside = !isCropping,
        ),
        title = { AppText(stringResource(R.string.release648_cover_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(FAVORITE_COVER_ASPECT_RATIO)
                        .clip(AppShapes.mediaCover())
                        .background(Color.Black)
                        .clipToBounds()
                        .onSizeChanged { size ->
                            viewportSize = size
                            val bmp = decodedBitmap
                            if (bmp != null && size.width > 0 && size.height > 0) {
                                transform = clampFavoriteCoverCropTransform(
                                    transform = transform,
                                    imageWidth = bmp.width,
                                    imageHeight = bmp.height,
                                    viewportWidth = size.width.toFloat(),
                                    viewportHeight = size.height.toFloat(),
                                )
                            }
                        }
                        .pointerInput(decodedBitmap, viewportSize, isCropping) {
                            val bmp = decodedBitmap ?: return@pointerInput
                            if (isCropping || viewportSize.width <= 0 || viewportSize.height <= 0) return@pointerInput
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (transform.scale * zoom).coerceIn(1f, FAVORITE_COVER_MAX_SCALE)
                                val scaleRatio = if (transform.scale > 0f) nextScale / transform.scale else 1f
                                transform = clampFavoriteCoverCropTransform(
                                    transform = FavoriteCoverCropTransform(
                                        scale = nextScale,
                                        offsetX = transform.offsetX * scaleRatio + pan.x,
                                        offsetY = transform.offsetY * scaleRatio + pan.y,
                                    ),
                                    imageWidth = bmp.width,
                                    imageHeight = bmp.height,
                                    viewportWidth = viewportSize.width.toFloat(),
                                    viewportHeight = viewportSize.height.toFloat(),
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val bitmap = decodedBitmap
                    when {
                        bitmap != null -> {
                            val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
                            Image(
                                bitmap = imageBitmap,
                                contentDescription = stringResource(R.string.release648_cover_preview),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = transform.scale
                                        scaleY = transform.scale
                                        translationX = transform.offsetX
                                        translationY = transform.offsetY
                                    },
                            )
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val gridColor = Color.White.copy(alpha = 0.42f)
                                val strokePx = 1.dp.toPx()
                                val thirdW = size.width / 3f
                                val thirdH = size.height / 3f
                                drawLine(gridColor, Offset(thirdW, 0f), Offset(thirdW, size.height), strokeWidth = strokePx)
                                drawLine(gridColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), strokeWidth = strokePx)
                                drawLine(gridColor, Offset(0f, thirdH), Offset(size.width, thirdH), strokeWidth = strokePx)
                                drawLine(gridColor, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), strokeWidth = strokePx)
                                drawRect(
                                    color = Color.White.copy(alpha = 0.75f),
                                    style = Stroke(width = 1.5.dp.toPx()),
                                )
                            }
                        }
                        loadError != null -> {
                            AppText(
                                text = loadError.orEmpty(),
                                color = Color.White,
                            )
                        }
                        else -> {
                            AdaptiveLoadingIndicator()
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AppText(
                        text = stringResource(R.string.release648_cover_hint),
                        color = AppContentColors.secondaryText(),
                    )
                    AppTextButton(
                        enabled = !isCropping && decodedBitmap != null && transform != FavoriteCoverCropTransform(),
                        onClick = { transform = FavoriteCoverCropTransform() },
                    ) {
                        AppText(stringResource(R.string.release648_cover_reset))
                    }
                }
            }
        },
        confirmButton = {
            AppTextButton(
                enabled = !isCropping && decodedBitmap != null && viewportSize.width > 0 && viewportSize.height > 0,
                onClick = {
                    val bmp = decodedBitmap ?: return@AppTextButton
                    if (isCropping) return@AppTextButton
                    isCropping = true
                    scope.launch {
                        try {
                            val cropRect = resolveFavoriteCoverCropRect(
                                transform = transform,
                                imageWidth = bmp.width,
                                imageHeight = bmp.height,
                                viewportWidth = viewportSize.width.toFloat(),
                                viewportHeight = viewportSize.height.toFloat(),
                            )
                            val savedUri = withContext(Dispatchers.IO) {
                                saveCroppedFavoriteCover(context, bmp, cropRect)
                            }
                            onCropped(savedUri)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Toast.makeText(context, e.message ?: context.getString(R.string.release648_cover_error), Toast.LENGTH_SHORT).show()
                        } finally {
                            isCropping = false
                        }
                    }
                },
            ) {
                AppText(stringResource(if (isCropping) R.string.release648_cover_processing else R.string.common_confirm))
            }
        },
        dismissButton = {
            AppTextButton(enabled = !isCropping, onClick = onDismiss) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
    )

    pendingCropUriString?.let { rawUri ->
        FavoriteCoverCropDialog(
            sourceUri = Uri.parse(rawUri),
            onDismiss = { pendingCropUriString = null },
            onCropped = { croppedUri ->
                coverUriString = croppedUri.toString()
                pendingCropUriString = null
            },
        )
    }
}

@Composable
private fun FavoriteCoverCropDialog(
    sourceUri: Uri,
    onDismiss: () -> Unit,
    onCropped: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var decodedBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(sourceUri) { mutableStateOf<String?>(null) }
    var isCropping by remember(sourceUri) { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var transform by remember(sourceUri) { mutableStateOf(FavoriteCoverCropTransform()) }

    LaunchedEffect(sourceUri) {
        loadError = null
        decodedBitmap = null
        try {
            val loaded = withContext(Dispatchers.IO) {
                decodeCoverBitmapForCrop(context, sourceUri)
            }
            if (loaded == null) {
                loadError = "无法读取所选图片"
            } else {
                decodedBitmap = loaded
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            loadError = e.message ?: "无法读取所选图片"
        }
    }

    AppAlertDialog(
        onDismissRequest = { if (!isCropping) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isCropping,
            dismissOnClickOutside = !isCropping,
        ),
        title = { AppText("裁切封面") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(FAVORITE_COVER_ASPECT_RATIO)
                        .clip(AppShapes.mediaCover())
                        .background(Color.Black)
                        .clipToBounds()
                        .onSizeChanged { size ->
                            viewportSize = size
                            val bmp = decodedBitmap
                            if (bmp != null && size.width > 0 && size.height > 0) {
                                transform = clampFavoriteCoverCropTransform(
                                    transform = transform,
                                    imageWidth = bmp.width,
                                    imageHeight = bmp.height,
                                    viewportWidth = size.width.toFloat(),
                                    viewportHeight = size.height.toFloat(),
                                )
                            }
                        }
                        .pointerInput(decodedBitmap, viewportSize, isCropping) {
                            val bmp = decodedBitmap ?: return@pointerInput
                            if (isCropping || viewportSize.width <= 0 || viewportSize.height <= 0) return@pointerInput
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (transform.scale * zoom).coerceIn(1f, FAVORITE_COVER_MAX_SCALE)
                                val scaleRatio = if (transform.scale > 0f) nextScale / transform.scale else 1f
                                transform = clampFavoriteCoverCropTransform(
                                    transform = FavoriteCoverCropTransform(
                                        scale = nextScale,
                                        offsetX = transform.offsetX * scaleRatio + pan.x,
                                        offsetY = transform.offsetY * scaleRatio + pan.y,
                                    ),
                                    imageWidth = bmp.width,
                                    imageHeight = bmp.height,
                                    viewportWidth = viewportSize.width.toFloat(),
                                    viewportHeight = viewportSize.height.toFloat(),
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val bitmap = decodedBitmap
                    when {
                        bitmap != null -> {
                            val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
                            Image(
                                bitmap = imageBitmap,
                                contentDescription = "封面裁切预览",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = transform.scale
                                        scaleY = transform.scale
                                        translationX = transform.offsetX
                                        translationY = transform.offsetY
                                    },
                            )
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val gridColor = Color.White.copy(alpha = 0.42f)
                                val strokePx = 1.dp.toPx()
                                val thirdW = size.width / 3f
                                val thirdH = size.height / 3f
                                drawLine(gridColor, Offset(thirdW, 0f), Offset(thirdW, size.height), strokeWidth = strokePx)
                                drawLine(gridColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), strokeWidth = strokePx)
                                drawLine(gridColor, Offset(0f, thirdH), Offset(size.width, thirdH), strokeWidth = strokePx)
                                drawLine(gridColor, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), strokeWidth = strokePx)
                                drawRect(
                                    color = Color.White.copy(alpha = 0.75f),
                                    style = Stroke(width = 1.5.dp.toPx()),
                                )
                            }
                        }
                        loadError != null -> {
                            AppText(
                                text = loadError.orEmpty(),
                                color = Color.White,
                            )
                        }
                        else -> {
                            AdaptiveLoadingIndicator()
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AppText(
                        text = "拖动或双指缩放以调整 16:9 封面区域",
                        color = AppContentColors.secondaryText(),
                    )
                    AppTextButton(
                        enabled = !isCropping && decodedBitmap != null && transform != FavoriteCoverCropTransform(),
                        onClick = { transform = FavoriteCoverCropTransform() },
                    ) {
                        AppText("重置")
                    }
                }
            }
        },
        confirmButton = {
            AppTextButton(
                enabled = !isCropping && decodedBitmap != null && viewportSize.width > 0 && viewportSize.height > 0,
                onClick = {
                    val bmp = decodedBitmap ?: return@AppTextButton
                    if (isCropping) return@AppTextButton
                    isCropping = true
                    scope.launch {
                        try {
                            val cropRect = resolveFavoriteCoverCropRect(
                                transform = transform,
                                imageWidth = bmp.width,
                                imageHeight = bmp.height,
                                viewportWidth = viewportSize.width.toFloat(),
                                viewportHeight = viewportSize.height.toFloat(),
                            )
                            val savedUri = withContext(Dispatchers.IO) {
                                saveCroppedFavoriteCover(context, bmp, cropRect)
                            }
                            onCropped(savedUri)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            AppStatusPillBus.showOrToast(context, e.message ?: "裁切封面失败")
                        } finally {
                            isCropping = false
                        }
                    }
                },
            ) {
                AppText(if (isCropping) "处理中…" else "确定")
            }
        },
        dismissButton = {
            AppTextButton(enabled = !isCropping, onClick = onDismiss) {
                AppText("取消")
            }
        },
    )
}

private fun decodeCoverBitmapForCrop(context: Context, uri: Uri): Bitmap? {
    val resolver = context.contentResolver
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(resolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val maxSide = maxOf(info.size.width, info.size.height)
            if (maxSide > MAX_DECODE_DIMENSION_PX) {
                val ratio = MAX_DECODE_DIMENSION_PX.toFloat() / maxSide.toFloat()
                decoder.setTargetSize(
                    (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                    (info.size.height * ratio).roundToInt().coerceAtLeast(1),
                )
            }
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxSide > 0 && maxSide / sampleSize > MAX_DECODE_DIMENSION_PX) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }
}

private fun saveCroppedFavoriteCover(
    context: Context,
    source: Bitmap,
    rect: FavoriteCoverCropRect,
): Uri {
    val safeLeft = rect.left.coerceIn(0, (source.width - 1).coerceAtLeast(0))
    val safeTop = rect.top.coerceIn(0, (source.height - 1).coerceAtLeast(0))
    val safeWidth = rect.width.coerceIn(1, (source.width - safeLeft).coerceAtLeast(1))
    val safeHeight = rect.height.coerceIn(1, (source.height - safeTop).coerceAtLeast(1))

    val cropped = Bitmap.createBitmap(source, safeLeft, safeTop, safeWidth, safeHeight)
    val outputBitmap = try {
        if (cropped.width > FAVORITE_COVER_MAX_OUTPUT_WIDTH) {
            val targetHeight = (cropped.height.toFloat() * FAVORITE_COVER_MAX_OUTPUT_WIDTH / cropped.width.toFloat())
                .roundToInt()
                .coerceAtLeast(1)
            Bitmap.createScaledBitmap(cropped, FAVORITE_COVER_MAX_OUTPUT_WIDTH, targetHeight, true)
        } else {
            cropped
        }
    } finally {
        // cropped is recycled below if a scaled copy was created
    }

    try {
        val dir = File(context.cacheDir, "favorite_cover_crop").apply { mkdirs() }
        dir.listFiles()?.forEach { old -> old.delete() }
        val outFile = File(dir, "favorite_cover_${System.currentTimeMillis()}.jpg")
        outFile.outputStream().use { stream ->
            check(outputBitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)) { "保存裁切封面失败" }
        }
        return Uri.fromFile(outFile)
    } finally {
        if (outputBitmap !== cropped && outputBitmap !== source) outputBitmap.recycle()
        if (cropped !== source) cropped.recycle()
    }
}

private fun decodeCoverBitmapForCrop(context: Context, uri: Uri): Bitmap? {
    val resolver = context.contentResolver
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(resolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val maxSide = maxOf(info.size.width, info.size.height)
            if (maxSide > MAX_DECODE_DIMENSION_PX) {
                val ratio = MAX_DECODE_DIMENSION_PX.toFloat() / maxSide.toFloat()
                decoder.setTargetSize(
                    (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                    (info.size.height * ratio).roundToInt().coerceAtLeast(1),
                )
            }
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxSide > 0 && maxSide / sampleSize > MAX_DECODE_DIMENSION_PX) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }
}

private fun saveCroppedFavoriteCover(
    context: Context,
    source: Bitmap,
    rect: FavoriteCoverCropRect,
): Uri {
    val safeLeft = rect.left.coerceIn(0, (source.width - 1).coerceAtLeast(0))
    val safeTop = rect.top.coerceIn(0, (source.height - 1).coerceAtLeast(0))
    val safeWidth = rect.width.coerceIn(1, (source.width - safeLeft).coerceAtLeast(1))
    val safeHeight = rect.height.coerceIn(1, (source.height - safeTop).coerceAtLeast(1))

    val cropped = Bitmap.createBitmap(source, safeLeft, safeTop, safeWidth, safeHeight)
    val outputBitmap = try {
        if (cropped.width > FAVORITE_COVER_MAX_OUTPUT_WIDTH) {
            val targetHeight = (cropped.height.toFloat() * FAVORITE_COVER_MAX_OUTPUT_WIDTH / cropped.width.toFloat())
                .roundToInt()
                .coerceAtLeast(1)
            Bitmap.createScaledBitmap(cropped, FAVORITE_COVER_MAX_OUTPUT_WIDTH, targetHeight, true)
        } else {
            cropped
        }
    } finally {
        // cropped is recycled below if a scaled copy was created
    }

    try {
        val dir = File(context.cacheDir, "favorite_cover_crop").apply { mkdirs() }
        dir.listFiles()?.forEach { old -> old.delete() }
        val outFile = File(dir, "favorite_cover_${System.currentTimeMillis()}.jpg")
        outFile.outputStream().use { stream ->
            check(outputBitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)) { context.getString(R.string.release648_cover_save_error) }
        }
        return Uri.fromFile(outFile)
    } finally {
        if (outputBitmap !== cropped && outputBitmap !== source) outputBitmap.recycle()
        if (cropped !== source) cropped.recycle()
    }
}
