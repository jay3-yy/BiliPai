package com.android.purebilibili.feature.video.annotation

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.feature.video.note.formatVideoNoteTimestamp
import com.android.purebilibili.feature.video.postcard.VideoPostcardDraft
import com.android.purebilibili.feature.video.util.buildScreenshotFileName
import com.android.purebilibili.feature.video.util.saveScreenshotToGalleryUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

/**
 * 面向平板手写笔（含笔压感动态线宽）与触屏的暂停画面批注弹层：
 * 支持多色圈画、撤销、清空、高清合成保存到相册并可一键带时间戳写入私有笔记。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoFrameAnnotationSheet(
    draft: VideoPostcardDraft,
    onDismiss: () -> Unit,
    onSaveToPrivateNote: ((quote: String, moodNote: String, positionMs: Long) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceBitmap by remember(draft.imageUri) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(draft.imageUri) { mutableStateOf(true) }
    var saving by remember(draft.imageUri) { mutableStateOf(false) }
    var savedUri by remember(draft.imageUri) { mutableStateOf<Uri?>(null) }
    var activeColorArgb by remember { mutableIntStateOf(defaultAnnotationColorArgb()) }
    var activeWidthRatio by remember { mutableFloatStateOf(0.011f) }
    val strokes = remember(draft.imageUri) { mutableStateListOf<VideoAnnotationStroke>() }
    val livePoints = remember(draft.imageUri) { mutableStateListOf<NormalizedStrokePoint>() }

    LaunchedEffect(draft.imageUri) {
        loading = true
        sourceBitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(draft.imageUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
        }
        loading = false
    }

    DisposableEffect(sourceBitmap) {
        val current = sourceBitmap
        onDispose { current?.recycle() }
    }

    val timestampLabel = remember(draft.positionMs) {
        formatVideoNoteTimestamp((draft.positionMs / 1000L).coerceAtLeast(0L))
    }

    AppModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        useWindowPredictiveBack = !saving,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AppText(stringResource(R.string.w10b_annot_title), style = MaterialTheme.typography.titleMedium)
                        AppText(
                            text = stringResource(R.string.w10b_annot_subtitle_fmt, timestampLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        AppTextButton(
                            onClick = {
                                if (strokes.isNotEmpty()) {
                                    strokes.removeAt(strokes.lastIndex)
                                    savedUri = null
                                }
                            },
                            enabled = strokes.isNotEmpty() && !saving,
                        ) { AppText(stringResource(R.string.w10b_undo)) }
                        AppTextButton(
                            onClick = {
                                strokes.clear()
                                savedUri = null
                            },
                            enabled = strokes.isNotEmpty() && !saving,
                        ) { AppText(stringResource(R.string.w10b_clear)) }
                    }
                }

                val bitmap = sourceBitmap
                when {
                    loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f),
                            contentAlignment = Alignment.Center,
                        ) {
                            AdaptiveLoadingIndicator()
                        }
                    }
                    bitmap == null -> {
                        AppText(
                            text = stringResource(R.string.w10b_annot_read_err),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    else -> {
                        val imageAspect = (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat())
                            .coerceIn(0.6f, 2.4f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(imageAspect)
                                .clip(AppShapes.container(ContainerLevel.Card))
                                .pointerInput(activeColorArgb, activeWidthRatio, saving) {
                                    if (saving) return@pointerInput
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        livePoints.clear()
                                        livePoints += NormalizedStrokePoint(
                                            x = (down.position.x / w).coerceIn(0f, 1f),
                                            y = (down.position.y / h).coerceIn(0f, 1f),
                                            pressure = down.pressure,
                                        )
                                        savedUri = null
                                        down.consume()
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) break
                                            livePoints += NormalizedStrokePoint(
                                                x = (change.position.x / w).coerceIn(0f, 1f),
                                                y = (change.position.y / h).coerceIn(0f, 1f),
                                                pressure = change.pressure,
                                            )
                                            change.consume()
                                        }
                                        if (livePoints.isNotEmpty()) {
                                            strokes += VideoAnnotationStroke(
                                                colorArgb = activeColorArgb,
                                                widthRatio = activeWidthRatio,
                                                points = livePoints.toList(),
                                            )
                                            livePoints.clear()
                                        }
                                    }
                                },
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.w10b_annot_frame_cd),
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val minSide = minOf(size.width, size.height).coerceAtLeast(1f)
                                fun drawStroke(colorArgb: Int, widthRatio: Float, points: List<NormalizedStrokePoint>) {
                                    if (points.isEmpty()) return
                                    val avgPressure = points.map { it.pressure }.average().toFloat()
                                    val strokeWidthPx = (widthRatio * minSide * resolveStylusStrokeWidthScale(avgPressure))
                                        .coerceIn(2f, minSide * 0.06f)
                                    val strokeColor = Color(colorArgb)
                                    if (points.size == 1) {
                                        drawCircle(
                                            color = strokeColor,
                                            radius = strokeWidthPx * 0.5f,
                                            center = Offset(points[0].x * size.width, points[0].y * size.height),
                                        )
                                    } else {
                                        val path = Path().apply {
                                            moveTo(points[0].x * size.width, points[0].y * size.height)
                                            for (i in 1 until points.size) {
                                                lineTo(points[i].x * size.width, points[i].y * size.height)
                                            }
                                        }
                                        drawPath(
                                            path = path,
                                            color = strokeColor,
                                            style = Stroke(
                                                width = strokeWidthPx,
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round,
                                            ),
                                        )
                                    }
                                }
                                strokes.forEach { drawStroke(it.colorArgb, it.widthRatio, it.points) }
                                if (livePoints.isNotEmpty()) {
                                    drawStroke(activeColorArgb, activeWidthRatio, livePoints)
                                }
                            }
                        }
                    }
                }

                // 笔色与粗细工具栏
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VIDEO_ANNOTATION_PALETTE.forEach { swatch ->
                            val argb = swatch.toArgb()
                            val selected = activeColorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape,
                                    )
                                    .clickable(enabled = !saving) { activeColorArgb = argb },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(stringResource(R.string.w10b_brush_thin) to 0.007f, stringResource(R.string.w10b_brush_medium) to 0.011f, stringResource(R.string.w10b_brush_thick) to 0.018f).forEach { (label, ratio) ->
                            val selected = kotlin.math.abs(activeWidthRatio - ratio) < 0.001f
                            AppTextButton(
                                onClick = { activeWidthRatio = ratio },
                                enabled = !saving,
                            ) {
                                AppText(
                                    text = if (selected) "[$label]" else label,
                                    color = if (selected) MaterialTheme.colorScheme.primary else AppContentColors.secondaryText(),
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val readyUri = savedUri
                if (readyUri != null) {
                    AppOutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, readyUri)
                                    clipData = ClipData.newRawUri(context.getString(R.string.w10b_annot_clip_label), readyUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, context.getString(R.string.w10b_annot_share_title)))
                            }.onFailure {
                                Toast.makeText(context, context.getString(R.string.w10b_share_open_failed), Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) { AppText(stringResource(R.string.w10b_share_annot_btn)) }
                } else {
                    AppOutlinedButton(
                        onClick = {
                            val bmp = sourceBitmap ?: return@AppOutlinedButton
                            saving = true
                            scope.launch {
                                try {
                                    val rendered = withContext(Dispatchers.Default) {
                                        renderAnnotatedBitmap(bmp, strokes.toList())
                                    }
                                    val uri = try {
                                        saveScreenshotToGalleryUri(
                                            context = context,
                                            bitmap = rendered,
                                            fileName = buildScreenshotFileName(
                                                "${draft.videoTitle}_note",
                                                System.currentTimeMillis(),
                                            ),
                                        )
                                    } finally {
                                        rendered.recycle()
                                    }
                                    if (uri != null) {
                                        savedUri = uri
                                        Toast.makeText(context, context.getString(R.string.w10b_annot_saved_toast), Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, context.getString(R.string.w10b_annot_save_failed), Toast.LENGTH_SHORT).show()
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } finally {
                                    saving = false
                                }
                            }
                        },
                        enabled = !saving && sourceBitmap != null,
                        modifier = Modifier.weight(1f),
                    ) { AppText(stringResource(if (saving) R.string.w10b_saving_dots else R.string.w10b_save_to_gallery)) }
                }

                if (onSaveToPrivateNote != null) {
                    AppButton(
                        onClick = {
                            onDismiss()
                            onSaveToPrivateNote(
                                draft.initialQuote.ifBlank { context.getString(R.string.w10b_annot_quote_fmt, timestampLabel) },
                                context.getString(R.string.w10b_annot_note_line_fmt, strokes.size),
                                draft.positionMs,
                            )
                        },
                        enabled = !saving && sourceBitmap != null,
                        modifier = Modifier.weight(1f),
                    ) { AppText(stringResource(R.string.w10b_add_to_private_note)) }
                }
            }
        }
    }
}
