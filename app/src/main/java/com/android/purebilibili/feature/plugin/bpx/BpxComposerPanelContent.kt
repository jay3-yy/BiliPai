package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as lazyRowItemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.plugin.bpx.BpxComposerChoice
import com.android.purebilibili.core.plugin.bpx.BpxComposerKey
import com.android.purebilibili.core.plugin.bpx.BpxComposerPolicy
import com.android.purebilibili.core.plugin.bpx.BpxLocalStickerPackImporter
import com.android.purebilibili.core.plugin.bpx.ResolvedBpxComposerTab
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppLazyRow
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.appDesktopFocusableItemVisuals

internal data class BpxComposerPendingPreview(
    val sourceLabel: String,
    val replacementText: String,
    val toast: String? = null,
)

internal data class BpxComposerPendingChoices(
    val sourceTab: ResolvedBpxComposerTab,
    val sourceLabel: String,
    val choices: List<BpxComposerChoice>,
    val toast: String? = null,
)

@Composable
internal fun BpxComposerPanelContent(
    resolvedTab: ResolvedBpxComposerTab,
    enabled: Boolean,
    allowImageAttachment: Boolean,
    loadingStickerUrl: String?,
    runningScriptLabel: String?,
    statusMessage: String?,
    stickerError: String?,
    pendingPreview: BpxComposerPendingPreview?,
    pendingChoices: BpxComposerPendingChoices?,
    canUndo: Boolean,
    onKeyClick: (ResolvedBpxComposerTab, BpxComposerKey) -> Unit,
    onStickerClick: (ResolvedBpxComposerTab, BpxComposerKey) -> Unit,
    onApplyPreview: () -> Unit,
    onDismissPreview: () -> Unit,
    onSelectChoice: (ResolvedBpxComposerTab, BpxComposerChoice) -> Unit,
    onDismissChoices: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (pendingPreview != null) {
            BpxComposerPreviewBanner(
                preview = pendingPreview,
                onApply = onApplyPreview,
                onDismiss = onDismissPreview,
            )
        } else if (pendingChoices != null && pendingChoices.choices.isNotEmpty()) {
            BpxComposerChoicesBanner(
                pending = pendingChoices,
                enabled = enabled && loadingStickerUrl == null,
                onSelect = { choice -> onSelectChoice(pendingChoices.sourceTab, choice) },
                onDismiss = onDismissChoices,
            )
        } else if (!stickerError.isNullOrBlank()) {
            AppText(
                text = stickerError,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else if (!runningScriptLabel.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                AppCircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.5.dp,
                    color = AppContentColors.accent(),
                )
                AppText(
                    text = "正在运行「$runningScriptLabel」…",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else if (!statusMessage.isNullOrBlank()) {
            AppText(
                text = statusMessage,
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.accent(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        if (resolvedTab.tab.keys.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val emptyText = if (!resolvedTab.tab.settingsKey.isNullOrBlank()) {
                    "暂无常用语，可在插件中心的扩展设置中添加（每行一条）"
                } else {
                    "当前扩展面板暂无可用按键"
                }
                AppText(
                    text = emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            return@Column
        }
        val keyInteractionEnabled = enabled && runningScriptLabel == null
        when (resolvedTab.tab.layout) {
            "kaomoji" -> BpxComposerKaomojiGrid(
                stableKey = resolvedTab.stableKey,
                keys = resolvedTab.tab.keys,
                enabled = keyInteractionEnabled,
                canUndo = canUndo,
                onKeyClick = { key -> onKeyClick(resolvedTab, key) },
                modifier = Modifier.weight(1f),
            )
            "stickers" -> BpxComposerStickerGrid(
                resolvedTab = resolvedTab,
                enabled = keyInteractionEnabled,
                allowImageAttachment = allowImageAttachment,
                loadingStickerUrl = loadingStickerUrl,
                onStickerClick = onStickerClick,
                modifier = Modifier.weight(1f),
            )
            else -> BpxComposerKeyboardGrid(
                stableKey = resolvedTab.stableKey,
                columns = resolvedTab.tab.columns,
                keys = resolvedTab.tab.keys,
                enabled = keyInteractionEnabled,
                canUndo = canUndo,
                onKeyClick = { key -> onKeyClick(resolvedTab, key) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BpxComposerChoicesBanner(
    pending: BpxComposerPendingChoices,
    enabled: Boolean,
    onSelect: (BpxComposerChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    AppSurface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
        shape = AppShapes.container(ContainerLevel.Card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = pending.toast?.takeIf { it.isNotBlank() } ?: "「${pending.sourceLabel}」候选结果（点选使用）",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                AppTextButton(onClick = onDismiss) {
                    AppText("收起", maxLines = 1, softWrap = false)
                }
            }
            AppLazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                lazyRowItemsIndexed(
                    items = pending.choices,
                    key = { idx, item -> "${pending.sourceTab.stableKey}:choice:$idx:${item.label}" },
                    contentType = { _, _ -> "bpx_composer_choice" },
                ) { _, choice ->
                    val hasImage = !choice.imageUrl.isNullOrBlank()
                    AppSurface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = if (enabled) 0.96f else 0.5f),
                        shape = AppShapes.container(ContainerLevel.Card),
                        modifier = Modifier
                            .height(if (hasImage) 52.dp else 36.dp)
                            .clip(AppShapes.container(ContainerLevel.Card))
                            .appDesktopFocusableItemVisuals()
                            .semantics { contentDescription = choice.hint ?: choice.label }
                            .clickable(enabled = enabled, role = Role.Button) { onSelect(choice) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp),
                        ) {
                            if (hasImage) {
                                val imgContext = LocalContext.current
                                val rawImg = choice.imageUrl.orEmpty()
                                val model: Any = remember(rawImg) {
                                    if (BpxLocalStickerPackImporter.isLocalStickerUri(rawImg)) {
                                        BpxLocalStickerPackImporter.resolveLocalStickerFile(imgContext, rawImg) ?: rawImg
                                    } else {
                                        rawImg
                                    }
                                }
                                PageAwareAsyncImage(
                                    model = model,
                                    contentDescription = choice.label,
                                    modifier = Modifier.size(36.dp),
                                )
                            }
                            AppText(
                                text = choice.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.primaryText(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BpxComposerPreviewBanner(
    preview: BpxComposerPendingPreview,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppSurface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f),
        shape = AppShapes.container(ContainerLevel.Card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AppText(
                    text = preview.toast?.takeIf { it.isNotBlank() } ?: "「${preview.sourceLabel}」建议改写预览",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AppText(
                    text = preview.replacementText.replace('\n', ' '),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AppTextButton(onClick = onDismiss) {
                AppText("取消", maxLines = 1, softWrap = false)
            }
            AppTextButton(onClick = onApply) {
                AppText("采纳", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun BpxComposerKeyboardGrid(
    stableKey: String,
    columns: Int,
    keys: List<BpxComposerKey>,
    enabled: Boolean,
    canUndo: Boolean,
    onKeyClick: (BpxComposerKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeCols = columns.coerceIn(2, 8)
    val rows = remember(keys, safeCols) { BpxComposerPolicy.packKeyboardRows(keys, safeCols) }
    AppLazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(bottom = 4.dp),
    ) {
        itemsIndexed(
            items = rows,
            key = { rowIndex, _ -> "$stableKey:row:$rowIndex" },
            contentType = { _, _ -> "bpx_composer_keyboard_row" },
        ) { _, rowItems ->
            val usedSpan = rowItems.sumOf { it.value.span.coerceIn(1, safeCols) }
            val remainingSpan = (safeCols - usedSpan).coerceAtLeast(0)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                rowItems.forEach { indexedKey ->
                    val keyItem = indexedKey.value
                    val keyEnabled = enabled && (keyItem.action != "undo" || canUndo)
                    BpxComposerKeyButton(
                        item = keyItem,
                        enabled = keyEnabled,
                        onKeyClick = onKeyClick,
                        modifier = Modifier
                            .weight(keyItem.span.coerceIn(1, safeCols).toFloat())
                            .height(44.dp),
                    )
                }
                if (remainingSpan > 0) {
                    Spacer(modifier = Modifier.weight(remainingSpan.toFloat()))
                }
            }
        }
    }
}

@Composable
private fun BpxComposerKaomojiGrid(
    stableKey: String,
    keys: List<BpxComposerKey>,
    enabled: Boolean,
    canUndo: Boolean,
    onKeyClick: (BpxComposerKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    AppLazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(bottom = 4.dp),
    ) {
        items(
            count = keys.size,
            key = { idx -> "$stableKey:k:$idx" },
            contentType = { "bpx_composer_kaomoji" },
        ) { idx ->
            val keyItem = keys[idx]
            val keyEnabled = enabled && (keyItem.action != "undo" || canUndo)
            BpxComposerKeyButton(
                item = keyItem,
                enabled = keyEnabled,
                onKeyClick = onKeyClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
            )
        }
    }
}

@Composable
private fun BpxComposerStickerGrid(
    resolvedTab: ResolvedBpxComposerTab,
    enabled: Boolean,
    allowImageAttachment: Boolean,
    loadingStickerUrl: String?,
    onStickerClick: (ResolvedBpxComposerTab, BpxComposerKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!allowImageAttachment) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            AppText(
                text = "当前评论区暂不支持附加图片表情",
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
        return
    }
    val columns = resolvedTab.tab.columns.coerceIn(2, 6)
    val keys = resolvedTab.tab.keys
    AppLazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 4.dp),
    ) {
        items(
            count = keys.size,
            key = { idx -> "${resolvedTab.stableKey}:s:$idx" },
            contentType = { "bpx_composer_sticker" },
        ) { idx ->
            val item = keys[idx]
            val imageUrl = item.imageUrl?.trim().orEmpty()
            val isLoading = loadingStickerUrl == imageUrl && imageUrl.isNotEmpty()
            val clickable = enabled && loadingStickerUrl == null && imageUrl.isNotEmpty()
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.container(ContainerLevel.Card))
                    .appDesktopFocusableItemVisuals()
                    .semantics { contentDescription = item.hint ?: item.label }
                    .clickable(enabled = clickable, role = Role.Button) {
                        onStickerClick(resolvedTab, item)
                    }
                    .padding(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    val imgContext = LocalContext.current
                    val imageModel: Any = remember(imageUrl) {
                        if (BpxLocalStickerPackImporter.isLocalStickerUri(imageUrl)) {
                            BpxLocalStickerPackImporter.resolveLocalStickerFile(imgContext, imageUrl) ?: imageUrl
                        } else {
                            imageUrl
                        }
                    }
                    PageAwareAsyncImage(
                        model = imageModel,
                        contentDescription = item.label,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (isLoading) {
                        AppCircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = AppContentColors.accent(),
                        )
                    }
                }
                AppText(
                    text = item.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BpxComposerKeyButton(
    item: BpxComposerKey,
    enabled: Boolean,
    onKeyClick: (BpxComposerKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = when (item.style) {
        "accent" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (enabled) 0.9f else 0.4f)
        "muted" -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (enabled) 0.72f else 0.35f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (enabled) 0.92f else 0.42f)
    }
    val textColor = when (item.style) {
        "accent" -> MaterialTheme.colorScheme.onPrimaryContainer
        "muted" -> AppContentColors.secondaryText()
        else -> AppContentColors.primaryText()
    }.copy(alpha = if (enabled) 1f else 0.45f)

    var showVariants by remember(item) { mutableStateOf(false) }
    val hasVariants = item.variants.isNotEmpty()
    Box(modifier = modifier) {
        val clickModifier = if (hasVariants) {
            Modifier.combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onLongClickLabel = "展开更多变体",
                onClick = { onKeyClick(item) },
                onLongClick = { showVariants = true },
            )
        } else {
            Modifier.clickable(enabled = enabled, role = Role.Button, onClick = { onKeyClick(item) })
        }
        AppSurface(
            color = containerColor,
            shape = AppShapes.container(ContainerLevel.Card),
            modifier = Modifier
                .fillMaxSize()
                .clip(AppShapes.container(ContainerLevel.Card))
                .appDesktopFocusableItemVisuals()
                .semantics {
                    val base = item.hint ?: item.label
                    contentDescription = if (hasVariants) "$base（长按查看更多）" else base
                }
                .then(clickModifier),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
            ) {
                AppText(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (item.style == "accent") FontWeight.SemiBold else FontWeight.Medium,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (hasVariants) {
            AppDropdownMenu(
                expanded = showVariants,
                onDismissRequest = { showVariants = false },
            ) {
                item.variants.forEach { variant ->
                    AppDropdownMenuItem(
                        text = {
                            AppText(
                                text = variant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        onClick = {
                            showVariants = false
                            onKeyClick(BpxComposerKey(label = variant, insert = variant, action = "insert"))
                        },
                    )
                }
            }
        }
    }
}
