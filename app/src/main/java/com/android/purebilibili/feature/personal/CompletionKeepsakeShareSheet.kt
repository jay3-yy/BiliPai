package com.android.purebilibili.feature.personal

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import com.android.purebilibili.core.util.rememberStoragePermissionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CompletionKeepsakeShareSheet(
    record: CompletionKeepsakeRecord,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberAppHapticFeedback(AppHapticScene.RESULTS)
    val payload = remember(record) { buildCompletionKeepsakeCardPayload(record) }
    val initialTheme = if (isAppInDarkTheme()) CompletionKeepsakeCardTheme.NIGHT_FILM else CompletionKeepsakeCardTheme.WARM_PAPER
    var selectedTheme by remember(record.id) { mutableStateOf(initialTheme) }
    var previewBitmap by remember(record.id) { mutableStateOf<Bitmap?>(null) }
    var rendering by remember(record.id) { mutableStateOf(true) }
    var busy by remember(record.id) { mutableStateOf(false) }

    LaunchedEffect(payload, selectedTheme) {
        rendering = true
        previewBitmap = renderCompletionKeepsakeCardBitmap(context, payload, selectedTheme)
        rendering = false
    }
    val preparedShareUri = rememberImageDragShareUri(previewBitmap.takeUnless { rendering }) {
        writeCompletionKeepsakeShareFile(context, it)
    }

    suspend fun saveCard() {
        val current = previewBitmap ?: return
        if (busy) return
        busy = true
        try {
            val saved = saveCompletionKeepsakeCardToGallery(context, current)
            if (saved != null) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                Toast.makeText(context, context.getString(R.string.w14_ks_saved_album), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, context.getString(R.string.w14_save_failed_retry), Toast.LENGTH_SHORT).show()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            busy = false
        }
    }

    val storagePermission = rememberStoragePermissionState { granted ->
        if (granted) scope.launch { saveCard() }
    }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.86f).dp

    AppModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        dismissOnBackPress = !busy,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .navigationBarsPadding()
                .appVerticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppText(
                text = stringResource(R.string.w14_ks_card_label),
                style = MaterialTheme.typography.titleMedium,
                color = AppContentColors.primaryText(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 380.dp)
                    .externalImageDragSource(
                        uri = preparedShareUri,
                        label = stringResource(R.string.w14_ks_card_label),
                        previewTitle = stringResource(R.string.w14_ks_card_label),
                        enabled = !busy,
                    )
                    .clip(AppShapes.container(ContainerLevel.Card)),
                contentAlignment = Alignment.Center,
            ) {
                val bitmap = previewBitmap
                if (bitmap != null && !bitmap.isRecycled) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.w14_ks_card_preview_cd),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(
                                (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat())
                                    .coerceIn(0.6f, 1.8f)
                            ),
                    )
                }
                if (rendering) AdaptiveLoadingIndicator(size = 24.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompletionKeepsakeCardTheme.entries.forEach { theme ->
                    AppFilterChip(
                        selected = selectedTheme == theme,
                        onClick = { selectedTheme = theme },
                        label = { AppText(theme.label) },
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppOutlinedButton(
                    enabled = !busy && previewBitmap != null,
                    onClick = {
                        val current = previewBitmap ?: return@AppOutlinedButton
                        scope.launch {
                            busy = true
                            try {
                                val uri = preparedShareUri ?: writeCompletionKeepsakeShareFile(context, current)
                                if (uri != null) {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        clipData = ClipData.newRawUri(context.getString(R.string.w14_ks_card_label), uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, context.getString(R.string.w14_ks_share_chooser)))
                                } else {
                                    Toast.makeText(context, context.getString(R.string.w14_ks_share_gen_err), Toast.LENGTH_SHORT).show()
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                Toast.makeText(context, context.getString(R.string.w14_ks_share_open_err), Toast.LENGTH_SHORT).show()
                            } finally {
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { AppText(stringResource(R.string.w14_share)) }
                AppButton(
                    enabled = !busy && previewBitmap != null,
                    onClick = {
                        if (storagePermission.isGranted) scope.launch { saveCard() }
                        else storagePermission.request()
                    },
                    modifier = Modifier.weight(1f),
                ) { AppText(stringResource(if (busy) R.string.w14_processing_ellipsis else R.string.w14_save_to_gallery)) }
            }
        }
    }
}
