package com.android.purebilibili.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiClipboardImportSuggestion
import com.android.purebilibili.core.ai.AiModelProvider
import com.android.purebilibili.core.ai.AiModelVendor
import com.android.purebilibili.core.ai.AiProviderSlotSnapshot
import com.android.purebilibili.core.ai.formatAiModelNativeInlineSummary
import com.android.purebilibili.core.ai.inferAiProviderSlotVendor
import com.android.purebilibili.core.ai.isLocalAiHttpEndpoint
import com.android.purebilibili.core.ai.maskAiApiKeyForPreview
import com.android.purebilibili.core.ai.requiresApiKeyForEndpoint
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppContentCard
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal sealed interface AiProviderLatencyState {
    data object Idle : AiProviderLatencyState
    data object Testing : AiProviderLatencyState
    data class Success(val latencyMs: Long) : AiProviderLatencyState
    data class Failed(@StringRes val messageRes: Int) : AiProviderLatencyState
}

internal data class PendingAiImportPreview(
    val suggestion: AiClipboardImportSuggestion,
    val targetProvider: AssistantProvider,
    val resolvedEndpoint: String,
    val resolvedModel: String,
    val resolvedApiKey: String,
    val willOverwriteExisting: Boolean,
)

@Composable
internal fun AiProviderSwitchboardSection(
    slots: Map<AssistantProvider, AiProviderSlotSnapshot>,
    editingProvider: AssistantProvider,
    latencyByProvider: Map<AssistantProvider, AiProviderLatencyState>,
    busy: Boolean,
    onQuickSwitch: (AssistantProvider) -> Unit,
    onTestSlot: (AssistantProvider) -> Unit,
    onEditSlot: (AssistantProvider) -> Unit,
    onOpenImport: () -> Unit,
    onOpenPresetPicker: () -> Unit,
) {
    val configuredSlots = remember(slots) {
        slots.values
            .filter { it.isReady }
            .sortedWith(compareByDescending<AiProviderSlotSnapshot> { it.isActive }.thenBy { it.provider.ordinal })
    }

    AppPreferenceGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = if (configuredSlots.isEmpty()) "服务商管理" else "已配置服务商（${configuredSlots.size}）",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppTextButton(
                        enabled = !busy,
                        onClick = onOpenImport,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) {
                        AppText("导入配置")
                    }
                    AppTextButton(
                        enabled = !busy,
                        onClick = onOpenPresetPicker,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) {
                        AppText("+ 添加预设")
                    }
                }
            }

            if (configuredSlots.isEmpty()) {
                AppContentCard(
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppText(
                            text = "尚未配置可用服务商",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        )
                        AppText(
                            text = "支持一键导入剪贴板 / JSON / .env / ccswitch:// 链接，或直接选择官方预设并在下方填写密钥。",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppButton(
                                enabled = !busy,
                                onClick = onOpenImport,
                                modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                            ) {
                                AppText("智能导入", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            AppOutlinedButton(
                                enabled = !busy,
                                onClick = onOpenPresetPicker,
                                modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                            ) {
                                AppText("选择预设", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            } else {
                configuredSlots.forEach { slot ->
                    AiProviderSwitchboardCard(
                        slot = slot,
                        isEditing = slot.provider == editingProvider,
                        latencyState = latencyByProvider[slot.provider] ?: AiProviderLatencyState.Idle,
                        busy = busy,
                        onQuickSwitch = { onQuickSwitch(slot.provider) },
                        onTest = { onTestSlot(slot.provider) },
                        onEdit = { onEditSlot(slot.provider) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AiProviderSwitchboardCard(
    slot: AiProviderSlotSnapshot,
    isEditing: Boolean,
    latencyState: AiProviderLatencyState,
    busy: Boolean,
    onQuickSwitch: () -> Unit,
    onTest: () -> Unit,
    onEdit: () -> Unit,
) {
    val vendor = remember(slot.provider, slot.endpoint, slot.model) {
        inferAiProviderSlotVendor(slot.provider, slot.endpoint, slot.model)
    }
    val hostSummary = remember(slot.endpoint, slot.isCustomEndpoint) {
        val host = slot.endpoint.toHttpUrlOrNull()?.host.orEmpty()
        when {
            isLocalAiHttpEndpoint(slot.endpoint) -> "本地 · $host"
            slot.isCustomEndpoint -> "中转 · $host"
            slot.provider == AiModelProvider.CUSTOM -> "自定义 · $host"
            else -> "官方 · $host"
        }
    }
    val nativeSpec = rememberAiModelNativeSpec(
        modelId = slot.model,
        provider = slot.provider,
        endpoint = slot.endpoint,
    )
    val nativeSummary = remember(nativeSpec) {
        formatAiModelNativeInlineSummary(nativeSpec, includeOutput = true, maxFeatureCount = 4)
    }

    AppContentCard(
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !busy, onClick = onEdit),
        containerColor = if (slot.isActive) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AiProviderLogoBadge(vendor = vendor, size = 32.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppText(
                            text = slot.provider.displayName(),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (slot.isActive) {
                            AppText(
                                text = "当前使用",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AppContentColors.accent(),
                            )
                        } else if (isEditing) {
                            AppText(
                                text = "编辑中",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                    AppText(
                        text = slot.model,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (nativeSummary.isNotEmpty()) {
                        AppText(
                            text = nativeSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.accent(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val latencyText = when (latencyState) {
                        AiProviderLatencyState.Idle -> null
                        AiProviderLatencyState.Testing -> "测速中…"
                        is AiProviderLatencyState.Success -> "${latencyState.latencyMs} ms"
                        is AiProviderLatencyState.Failed -> stringResource(latencyState.messageRes)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppText(
                            text = hostSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (latencyText != null) {
                            AppText(
                                text = "· $latencyText",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = when (latencyState) {
                                    is AiProviderLatencyState.Success -> AppContentColors.accent()
                                    is AiProviderLatencyState.Failed -> AppContentColors.error()
                                    else -> AppContentColors.secondaryText()
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!slot.isActive) {
                    AppButton(
                        enabled = !busy,
                        onClick = onQuickSwitch,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) {
                        AppText("一键启用", maxLines = 1)
                    }
                }
                AppOutlinedButton(
                    enabled = !busy && latencyState !is AiProviderLatencyState.Testing,
                    onClick = onTest,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    AppText(
                        if (latencyState is AiProviderLatencyState.Testing) "测速中…" else "测速",
                        maxLines = 1,
                    )
                }
                AppTextButton(
                    enabled = !busy,
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    AppText(if (isEditing) "下方编辑中" else "编辑", maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun AiProviderPresetPickerDialog(
    slots: Map<AssistantProvider, AiProviderSlotSnapshot>,
    onDismiss: () -> Unit,
    onSelectProvider: (AssistantProvider) -> Unit,
    onSelectOllamaLocal: () -> Unit,
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText("选择或添加服务商预设") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                AssistantProvider.entries.forEach { entry ->
                    val slot = slots[entry]
                    val statusSuffix = when {
                        slot?.isActive == true && slot.isReady -> "当前使用 · ${slot.model}"
                        slot?.isReady == true -> "已配置 · ${slot.model}"
                        entry == AssistantProvider.CUSTOM -> "兼容 OpenAI 协议的任意中转或自建服务"
                        else -> entry.defaultModel
                    }
                    AppPreference(
                        title = entry.displayName(),
                        subtitle = statusSuffix,
                        leadingContent = {
                            AiProviderLogoBadge(
                                vendor = inferAiProviderSlotVendor(entry, slot?.endpoint ?: entry.endpoint, slot?.model.orEmpty()),
                                size = 26.dp,
                            )
                        },
                        onClick = { onSelectProvider(entry) },
                    )
                }
                AppPreference(
                    title = "Ollama 本地服务（免 Key）",
                    subtitle = "http://127.0.0.1:11434/v1 · 适合本机或局域网开源模型",
                    leadingContent = {
                        AiProviderLogoBadge(vendor = AiModelVendor.OLLAMA, size = 26.dp)
                    },
                    onClick = onSelectOllamaLocal,
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
internal fun AiImportPasteDialog(
    initialText: String,
    errorText: String?,
    onReadClipboard: () -> String,
    onDismiss: () -> Unit,
    onParse: (String) -> Unit,
) {
    var rawText by remember(initialText) { mutableStateOf(initialText) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText("导入 AI 服务商配置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppText(
                    text = "支持粘贴中转站配置文本、JSON、.env 环境变量，或 ccswitch:// / bilipai:// 快捷导入链接。解析后将先预览确认，不会自动覆盖。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                AppOutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholderText = "粘贴 Base URL + API Key、JSON 或 ccswitch:// 链接",
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextButton(
                    onClick = {
                        val clip = onReadClipboard()
                        if (clip.isNotBlank()) rawText = clip
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    AppText("从剪贴板粘贴")
                }
                if (!errorText.isNullOrBlank()) {
                    AppText(
                        text = errorText,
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
internal fun AiImportConfirmDialog(
    preview: PendingAiImportPreview,
    onDismiss: () -> Unit,
    onConfirmSave: (activateImmediately: Boolean) -> Unit,
    onFillIntoFormOnly: () -> Unit,
) {
    var activateImmediately by remember(preview) { mutableStateOf(true) }
    val needsKey = requiresApiKeyForEndpoint(preview.resolvedEndpoint)
    val canDirectSave = preview.resolvedEndpoint.isNotBlank() &&
        preview.resolvedModel.isNotBlank() &&
        (preview.resolvedApiKey.isNotBlank() || !needsKey)
    val vendor = remember(preview) {
        inferAiProviderSlotVendor(preview.targetProvider, preview.resolvedEndpoint, preview.resolvedModel)
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText("确认导入配置（${preview.suggestion.sourceLabel}）") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AiProviderLogoBadge(vendor = vendor, size = 28.dp)
                    Column {
                        AppText(
                            text = preview.targetProvider.displayName(),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                        AppText(
                            text = "模型：${preview.resolvedModel.ifBlank { "待填写" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
                AppText(
                    text = "请求地址：${preview.resolvedEndpoint.ifBlank { "未识别（请在表单中补充）" }}\nAPI Key：${maskAiApiKeyForPreview(preview.resolvedApiKey)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                if (preview.willOverwriteExisting) {
                    AppText(
                        text = "冲突提醒：${preview.targetProvider.displayName()} 已有已保存配置，确认后将覆盖该服务商的旧配置（其他服务商不受影响）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error(),
                    )
                }
                if (canDirectSave) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activateImmediately = !activateImmediately },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppCheckbox(
                            checked = activateImmediately,
                            onCheckedChange = { activateImmediately = it },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = "导入后立即切换为当前使用",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            AppText(
                                text = if (activateImmediately) {
                                    "后续 AI 设置助手与视频伴读请求将路由至上述地址"
                                } else {
                                    "仅加入服务商列表，保持当前正在使用的服务商不变"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                } else {
                    AppText(
                        text = "提示：导入内容缺少必填项（如 API Key 或模型编号），点击「预填到表单」后可补充完整再保存。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.accent(),
                    )
                }
            }
        },
        confirmButton = {
            if (canDirectSave) {
                AppDialogAction(onClick = { onConfirmSave(activateImmediately) }) {
                    AppText(if (activateImmediately) "导入并启用" else "加入列表")
                }
            } else {
                AppDialogAction(onClick = onFillIntoFormOnly) {
                    AppText("预填到表单")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (canDirectSave) {
                    AppDialogAction(onClick = onFillIntoFormOnly) {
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
