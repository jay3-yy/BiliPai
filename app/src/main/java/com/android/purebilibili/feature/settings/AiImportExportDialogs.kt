package com.android.purebilibili.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiExportFormat
import com.android.purebilibili.core.ai.AiImportBatchResult
import com.android.purebilibili.core.ai.AiImportedProfileCandidate
import com.android.purebilibili.core.ai.AiProviderProfileSnapshot
import com.android.purebilibili.core.ai.exportAiProfile
import com.android.purebilibili.core.ai.exportAiProfilesJson
import com.android.purebilibili.core.ai.inferAiProviderSlotVendor
import com.android.purebilibili.core.ai.maskAiApiKeyForPreview
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun AiUniversalImportDialog(
    initialText: String,
    errorText: String?,
    onReadClipboard: () -> String,
    onDismiss: () -> Unit,
    onParse: (String) -> Unit,
) {
    val context = LocalContext.current
    var rawText by remember(initialText) { mutableStateOf(initialText) }
    var fileReadError by remember { mutableStateOf<String?>(null) }
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                if (bytes.size > 256_000) {
                    fileReadError = "配置文件超过 256 KB，请精简后再导入。"
                } else {
                    val content = bytes.toString(Charsets.UTF_8)
                    rawText = content
                    fileReadError = null
                    onParse(content)
                }
            }
        }.onFailure {
            fileReadError = "读取文件失败，请确认文件可读。"
        }
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText("导入 AI 模型配置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppText(
                    text = "全面兼容 Magpie（magpie:// / usemagpie.ai）、CC Switch（ccswitch://）、BiliPai 链接、Claude Code settings.json、Codex config.toml、OpenCode / JSON 批量备份、.env 与中转站配置文本。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                AppOutlinedTextField(
                    value = rawText,
                    onValueChange = {
                        rawText = it
                        fileReadError = null
                    },
                    placeholderText = "粘贴链接、JSON、TOML、.env 或 Base URL + API Key",
                    minLines = 3,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppTextButton(
                        onClick = {
                            val clip = onReadClipboard()
                            if (clip.isNotBlank()) {
                                rawText = clip
                                fileReadError = null
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        AppText("从剪贴板粘贴")
                    }
                    AppTextButton(
                        onClick = {
                            filePicker.launch(
                                arrayOf(
                                    "application/json",
                                    "text/plain",
                                    "application/octet-stream",
                                    "*/*",
                                )
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        AppText("导入本地文件")
                    }
                }
                val displayedError = fileReadError ?: errorText
                if (!displayedError.isNullOrBlank()) {
                    AppText(
                        text = displayedError,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error(),
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = rawText.isNotBlank(),
                onClick = { onParse(rawText) },
            ) {
                AppText("解析并预览")
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
internal fun AiBatchImportConfirmDialog(
    batch: AiImportBatchResult,
    onDismiss: () -> Unit,
    onConfirmImport: (selected: List<AiImportedProfileCandidate>, activateFirst: Boolean) -> Unit,
    onFillSingleIntoForm: (AiImportedProfileCandidate) -> Unit,
) {
    var selectedIndices by remember(batch) {
        mutableStateOf(batch.items.indices.toSet())
    }
    var activateFirst by remember(batch) { mutableStateOf(true) }
    val selectedItems = remember(batch, selectedIndices) {
        batch.items.filterIndexed { idx, _ -> idx in selectedIndices }
    }
    val saveableSelected = remember(selectedItems) {
        selectedItems.filter { it.canDirectSave }
    }
    val isSingle = batch.items.size == 1

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            AppText(
                if (isSingle) "确认导入（${batch.sourceLabel}）"
                else "确认批量导入 ${batch.items.size} 项（${batch.sourceLabel}）"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                batch.items.forEachIndexed { idx, item ->
                    val checked = idx in selectedIndices
                    val vendor = inferAiProviderSlotVendor(item.provider, item.endpoint, item.model)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AppSurfaceTokens.surfaceContainer(),
                        border = BorderStroke(
                            width = if (checked) 1.dp else 0.75.dp,
                            color = if (checked) AppContentColors.accent().copy(alpha = 0.5f)
                            else AppSurfaceTokens.outline().copy(alpha = 0.2f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isSingle) {
                                selectedIndices = if (checked) selectedIndices - idx else selectedIndices + idx
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!isSingle) {
                                AppCheckbox(
                                    checked = checked,
                                    onCheckedChange = { next ->
                                        selectedIndices = if (next) selectedIndices + idx else selectedIndices - idx
                                    },
                                )
                            }
                            AiProviderLogoBadge(vendor = vendor, size = 26.dp)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    AppText(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    AppText(
                                        text = item.apiFormat.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.accent(),
                                    )
                                }
                                AppText(
                                    text = "模型：${item.model.ifBlank { "待填写" }}" +
                                        if (item.savedModels.size > 1) "（含 ${item.savedModels.size} 个模型）" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.primaryText(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                AppText(
                                    text = "地址：${item.endpoint.ifBlank { "未提供" }}" +
                                        if (item.fallbackEndpoints.isNotEmpty()) "（+${item.fallbackEndpoints.size} 备用）" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                AppText(
                                    text = "Key：${maskAiApiKeyForPreview(item.apiKey)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.secondaryText(),
                                )
                                if (!item.canDirectSave) {
                                    AppText(
                                        text = "缺少地址、模型或 API Key，需预填后手动补全",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.error(),
                                    )
                                }
                            }
                        }
                    }
                }

                if (saveableSelected.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activateFirst = !activateFirst },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppCheckbox(
                            checked = activateFirst,
                            onCheckedChange = { activateFirst = it },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = if (saveableSelected.size == 1) "导入后立即切换为当前使用" else "导入后立即启用第一项配置",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            AppText(
                                text = "每项将作为独立配置档案保存，不会覆盖其他已有配置。",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (saveableSelected.isNotEmpty()) {
                AppDialogAction(onClick = { onConfirmImport(saveableSelected, activateFirst) }) {
                    AppText(
                        when {
                            saveableSelected.size > 1 -> "导入 ${saveableSelected.size} 项"
                            activateFirst -> "导入并启用"
                            else -> "加入配置列表"
                        }
                    )
                }
            } else if (isSingle) {
                AppDialogAction(onClick = { onFillSingleIntoForm(batch.items.first()) }) {
                    AppText("预填到表单")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isSingle && saveableSelected.isNotEmpty()) {
                    AppDialogAction(onClick = { onFillSingleIntoForm(batch.items.first()) }) {
                        AppText("仅预填")
                    }
                }
                AppDialogAction(onClick = onDismiss) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiExportConfigDialog(
    targetProfiles: List<AiProviderProfileSnapshot>,
    onReadKeyForProfile: suspend (String) -> String,
    onCopyResult: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val isBatch = targetProfiles.size > 1
    var format by remember(isBatch) {
        mutableStateOf(if (isBatch) AiExportFormat.JSON_CONFIG else AiExportFormat.BILIPAI_LINK)
    }
    var includeSecrets by remember { mutableStateOf(false) }
    var exportedText by remember { mutableStateOf("") }

    LaunchedEffect(targetProfiles, format, includeSecrets) {
        exportedText = withContext(Dispatchers.IO) {
            suspend fun safeReadKey(id: String): String = try {
                onReadKeyForProfile(id)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                ""
            }
            if (isBatch) {
                val pairs = targetProfiles.map { snap ->
                    val key = if (includeSecrets) safeReadKey(snap.id) else ""
                    snap.profile to key
                }
                exportAiProfilesJson(pairs, includeSecrets = includeSecrets)
            } else {
                val single = targetProfiles.firstOrNull() ?: return@withContext ""
                val key = if (includeSecrets) safeReadKey(single.id) else ""
                exportAiProfile(single.profile, apiKey = key, format = format, includeSecrets = includeSecrets)
            }
        }
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            AppText(
                if (isBatch) "批量导出 ${targetProfiles.size} 项配置"
                else "导出配置（${targetProfiles.firstOrNull()?.displayName.orEmpty()}）"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isBatch) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AiExportFormat.entries.forEach { option ->
                            AppFilterChip(
                                selected = format == option,
                                onClick = { format = option },
                                label = { AppText(option.label, maxLines = 1) },
                            )
                        }
                    }
                    AppText(
                        text = format.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { includeSecrets = !includeSecrets },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppCheckbox(
                        checked = includeSecrets,
                        onCheckedChange = { includeSecrets = it },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        AppText("包含 API Key 与敏感请求头", style = MaterialTheme.typography.bodyMedium)
                        AppText(
                            text = if (includeSecrets) "注意：导出文本包含明文密钥，请仅用于本人跨设备或同步至 CC Switch / Magpie。"
                            else "默认已剥离 API Key，适合安全分享模板。",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (includeSecrets) AppContentColors.error() else AppContentColors.secondaryText(),
                        )
                    }
                }
                AppOutlinedTextField(
                    value = exportedText,
                    onValueChange = {},
                    readOnly = true,
                    minLines = 3,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = exportedText.isNotBlank(),
                onClick = {
                    onCopyResult(exportedText)
                    onDismiss()
                },
            ) {
                AppText("复制配置")
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
    )
}
