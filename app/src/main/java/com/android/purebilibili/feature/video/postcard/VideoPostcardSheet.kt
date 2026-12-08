package com.android.purebilibili.feature.video.postcard

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.adaptive.externalImageDragSource
import com.android.purebilibili.core.ui.adaptive.rememberImageDragShareUri
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import com.android.purebilibili.core.util.rememberStoragePermissionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillBus

/**
 * 原生截图保存后在安全角落浮现 4 秒的轻量化提示胶囊：
 * 既不打断一键直存截图节奏，又能一键进入「台词明信片」或直接分享原图。
 */
@Composable
internal fun PostcardCaptureHintPill(
    draft: VideoPostcardDraft?,
    onOpenPostcard: (VideoPostcardDraft) -> Unit,
    onExtractText: ((VideoPostcardDraft) -> Unit)? = null,
    onAnnotateFrame: ((VideoPostcardDraft) -> Unit)? = null,
    onShareRawImage: (Uri) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberSystemReduceMotion()
    val haptics = rememberAppHapticFeedback(AppHapticScene.RESULTS)

    LaunchedEffect(draft?.imageUri) {
        if (draft != null) {
            delay(4_500L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = draft != null,
        enter = if (reduceMotion) fadeIn() else fadeIn() + slideInVertically { it / 2 },
        exit = if (reduceMotion) fadeOut() else fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        val active = draft ?: return@AnimatedVisibility
        AppSurface(
            shape = AppShapes.container(ContainerLevel.Card),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PageAwareAsyncImage(
                    model = active.imageUri,
                    contentDescription = stringResource(R.string.w10b_postcard_saved_preview_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 52.dp, height = 34.dp)
                        .clip(AppShapes.container(ContainerLevel.Chip)),
                )
                AppTextButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenPostcard(active)
                    },
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    AppText(stringResource(R.string.w10b_postcard_pill_label))
                }
                if (onExtractText != null) {
                    AppTextButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onExtractText(active)
                        },
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.EditNote,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        AppText(stringResource(R.string.w10b_ocr_pill_label))
                    }
                }
                if (onAnnotateFrame != null) {
                    AppTextButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAnnotateFrame(active)
                        },
                    ) {
                        AppText(stringResource(R.string.w10b_annot_pill_label))
                    }
                }
                AppIconButton(
                    onClick = { onShareRawImage(active.imageUri) },
                    modifier = Modifier.size(34.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.w10b_share_screenshot_cd),
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(17.dp),
                    )
                }
                AppIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(30.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.w10b_dismiss_hint_cd),
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoPostcardSheet(
    draft: VideoPostcardDraft,
    onDismiss: () -> Unit,
    onSaveToPrivateNote: ((quote: String, moodNote: String, positionMs: Long) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberAppHapticFeedback(AppHapticScene.RESULTS)
    var template by remember(draft.imageUri) { mutableStateOf(VideoPostcardTemplate.CINEMA) }
    var quoteText by remember(draft.imageUri) { mutableStateOf(draft.initialQuote) }
    var moodNote by remember(draft.imageUri) { mutableStateOf("") }
    var showMetadata by remember(draft.imageUri) { mutableStateOf(true) }
    var previewBitmap by remember(draft.imageUri) { mutableStateOf<Bitmap?>(null) }
    var rendering by remember(draft.imageUri) { mutableStateOf(true) }
    var busy by remember(draft.imageUri) { mutableStateOf(false) }

    LaunchedEffect(draft.imageUri, template, quoteText, moodNote, showMetadata) {
        rendering = true
        delay(160L)
        previewBitmap = renderVideoPostcardBitmap(
            context = context,
            draft = draft,
            config = VideoPostcardRenderConfig(
                template = template,
                quoteText = quoteText,
                moodNote = moodNote,
                showMetadata = showMetadata,
            ),
        )
        rendering = false
    }
    val preparedShareUri = rememberImageDragShareUri(previewBitmap.takeUnless { rendering }) {
        writeVideoPostcardShareFile(context, it)
    }

    suspend fun performSaveToGallery() {
        val currentBitmap = previewBitmap ?: return
        if (busy) return
        busy = true
        try {
            val savedUri = saveVideoPostcardToGallery(context, currentBitmap, draft.videoTitle)
            if (savedUri != null) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                AppStatusPillBus.showOrToast(context, context.getString(R.string.w10b_postcard_saved_toast))
            } else {
                AppStatusPillBus.showOrToast(context, context.getString(R.string.w10b_save_failed_retry))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            busy = false
        }
    }

    val storagePermission = rememberStoragePermissionState { granted ->
        if (granted) scope.launch { performSaveToGallery() }
    }

    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp
    AppModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        dismissOnBackPress = !busy,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = stringResource(R.string.w10b_postcard_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = AppContentColors.primaryText(),
                )
                AppText(
                    text = formatPostcardTimestamp(draft.positionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText(),
                )
            }

            // 预览区
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 340.dp)
                    .externalImageDragSource(
                        uri = preparedShareUri,
                        label = stringResource(R.string.w10b_postcard_title),
                        previewTitle = draft.videoTitle.ifBlank { stringResource(R.string.w10b_postcard_title) },
                        enabled = !busy,
                    )
                    .clip(AppShapes.container(ContainerLevel.Card)),
                contentAlignment = Alignment.Center,
            ) {
                val bitmap = previewBitmap
                if (bitmap != null && !bitmap.isRecycled) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.w10b_postcard_preview_cd),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(
                                (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat())
                                    .coerceIn(0.6f, 2.2f)
                            ),
                    )
                }
                if (rendering) {
                    AdaptiveLoadingIndicator(size = 24.dp)
                }
            }

            // 版式切换
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VideoPostcardTemplate.entries.forEach { option ->
                    AppFilterChip(
                        selected = template == option,
                        onClick = { template = option },
                        label = { AppText(option.localizedLabel()) },
                    )
                }
            }

            // 附近神弹幕快捷选取
            if (draft.danmakuCandidates.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppText(
                        text = stringResource(R.string.w10b_postcard_pick_danmaku),
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.secondaryText(),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        draft.danmakuCandidates.forEach { danmaku ->
                            AppFilterChip(
                                selected = quoteText == danmaku,
                                onClick = { quoteText = danmaku },
                                label = {
                                    AppText(
                                        text = danmaku,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            AppOutlinedTextField(
                value = quoteText,
                onValueChange = { quoteText = it.take(120) },
                label = { AppText(stringResource(R.string.w10b_postcard_quote_label)) },
                placeholder = { AppText(stringResource(R.string.w10b_postcard_quote_hint)) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            AppOutlinedTextField(
                value = moodNote,
                onValueChange = { moodNote = it.take(100) },
                label = { AppText(stringResource(R.string.w10b_postcard_mood_label)) },
                placeholder = { AppText(stringResource(R.string.w10b_postcard_mood_hint)) },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = stringResource(R.string.w10b_postcard_show_meta),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.primaryText(),
                )
                AppSwitch(
                    checked = showMetadata,
                    onCheckedChange = { showMetadata = it },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onSaveToPrivateNote != null) {
                    AppOutlinedButton(
                        onClick = {
                            onSaveToPrivateNote(quoteText, moodNote, draft.positionMs)
                            onDismiss()
                        },
                        enabled = !busy && (quoteText.isNotBlank() || moodNote.isNotBlank()),
                        modifier = Modifier.weight(1f),
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.EditNote,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        AppText(stringResource(R.string.w10b_save_note_pill_label))
                    }
                }
                AppOutlinedButton(
                    onClick = {
                        val currentBitmap = previewBitmap ?: return@AppOutlinedButton
                        scope.launch {
                            busy = true
                            try {
                                val shareUri = preparedShareUri ?: writeVideoPostcardShareFile(context, currentBitmap)
                                if (shareUri != null) {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, shareUri)
                                        clipData = ClipData.newRawUri(context.getString(R.string.w10b_postcard_title), shareUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, context.getString(R.string.w10b_postcard_share_title)))
                                } else {
                                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w10b_postcard_gen_failed))
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                AppStatusPillBus.showOrToast(context, context.getString(R.string.w10b_share_open_failed_retry))
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy && previewBitmap != null,
                    modifier = Modifier.weight(1f),
                ) {
                    AppText(stringResource(R.string.w10b_share))
                }
                AppButton(
                    onClick = {
                        if (storagePermission.isGranted) {
                            scope.launch { performSaveToGallery() }
                        } else {
                            storagePermission.request()
                        }
                    },
                    enabled = !busy && previewBitmap != null,
                    modifier = Modifier.weight(1f),
                ) {
                    AppText(stringResource(if (busy) R.string.w10b_processing_dots else R.string.w10b_save_to_gallery))
                }
            }
        }
    }
}
