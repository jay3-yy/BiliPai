package com.android.purebilibili.feature.settings

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiApiFormat
import com.android.purebilibili.core.ai.AiCapabilitySupport
import com.android.purebilibili.core.ai.AiEndpointCapabilityCache
import com.android.purebilibili.core.ai.AiProviderProfileSnapshot
import com.android.purebilibili.core.ai.AiSceneId
import com.android.purebilibili.core.ai.inferAiProviderSlotVendor
import com.android.purebilibili.core.ai.isPrivateLanHttpEndpoint
import com.android.purebilibili.core.ai.validateExtraBodyJson
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiOpenEndpointEditorSection(
    profileName: String,
    provider: AssistantProvider,
    apiFormat: AiApiFormat,
    endpoint: String,
    fallbackEndpointsText: String,
    model: String,
    normalizedPreview: String?,
    busy: Boolean,
    showLocalHttpHint: Boolean,
    onProfileNameChange: (String) -> Unit,
    onApiFormatChange: (AiApiFormat) -> Unit,
    onEndpointChange: (String) -> Unit,
    onFallbackEndpointsChange: (String) -> Unit,
    onOpenPresetPicker: () -> Unit,
    onResetDefaultEndpoint: () -> Unit,
    onCopyEndpoint: () -> Unit,
) {
    val isModifiedPreset = provider != AssistantProvider.CUSTOM &&
        endpoint.trim().isNotEmpty() &&
        (normalizedPreview ?: endpoint.trim()) != provider.endpoint
    val showPreviewLine = normalizedPreview != null && normalizedPreview != endpoint.trim()
    val isLanHttp = isPrivateLanHttpEndpoint(normalizedPreview ?: endpoint)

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AiProviderLogoBadge(
                        vendor = inferAiProviderSlotVendor(provider, endpoint, model),
                        size = 24.dp,
                    )
                    AppText(
                        text = "配置档案与接口协议",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
                AppTextButton(
                    enabled = !busy,
                    onClick = onOpenPresetPicker,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    AppText("套用预设")
                }
            }

            AppOutlinedTextField(
                value = profileName,
                onValueChange = onProfileNameChange,
                placeholderText = "配置名称（如：公司 New API、家里 Ollama、官方 Claude）",
                enabled = !busy,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            AppText(
                text = "接口协议（参考 Magpie / CC Switch）",
                style = MaterialTheme.typography.labelLarge,
                color = AppContentColors.secondaryText(),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AiApiFormat.entries.forEach { fmt ->
                    AppFilterChip(
                        selected = apiFormat == fmt,
                        enabled = !busy,
                        onClick = { if (apiFormat != fmt) onApiFormatChange(fmt) },
                        label = { AppText(fmt.shortLabel, maxLines = 1) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    stringResource(R.string.settings_ai_assistant_endpoint),
                    style = MaterialTheme.typography.labelLarge,
                    color = AppContentColors.secondaryText(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isModifiedPreset) {
                        AppTextButton(
                            enabled = !busy,
                            onClick = onResetDefaultEndpoint,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 36.dp),
                        ) {
                            AppText("恢复官方地址")
                        }
                    }
                    AppIconButton(onClick = onCopyEndpoint, enabled = !busy, modifier = Modifier.size(40.dp)) {
                        AppIcon(
                            rememberSettingsVector(R.drawable.ph_copy_24, R.drawable.ms_content_copy_24),
                            stringResource(R.string.settings_ai_assistant_copy_endpoint),
                        )
                    }
                }
            }

            AppOutlinedTextField(
                value = endpoint,
                onValueChange = onEndpointChange,
                placeholderText = apiFormat.endpointHint,
                enabled = !busy,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )

            if (showPreviewLine) {
                AppText(
                    text = "实际请求地址：$normalizedPreview（末尾加 # 可原样保留路径）",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.accent(),
                )
            }
            if (isLanHttp) {
                AppText(
                    text = "已识别局域网 / Tailscale 地址：将自动直连并允许免 Key，支持 PC/Mac 上的 Ollama、LM Studio 或 Magpie 网关。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.accent(),
                )
            } else if (showLocalHttpHint) {
                AppText(
                    stringResource(R.string.settings_ai_assistant_local_http_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }

            AppOutlinedTextField(
                value = fallbackEndpointsText,
                onValueChange = onFallbackEndpointsChange,
                placeholderText = "备用故障转移地址（可选，逗号或换行分隔；主地址超时或 429/5xx 时自动切换）",
                enabled = !busy,
                minLines = 1,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiAdvancedParametersSection(
    endpoint: String,
    model: String,
    customTemperatureText: String,
    topPText: String,
    maxOutputTokensText: String,
    timeoutSeconds: Int?,
    customHeadersText: String,
    extraBodyJson: String,
    notes: String,
    busy: Boolean,
    onCustomTemperatureChange: (String) -> Unit,
    onTopPChange: (String) -> Unit,
    onMaxOutputTokensChange: (String) -> Unit,
    onTimeoutSecondsChange: (Int?) -> Unit,
    onCustomHeadersChange: (String) -> Unit,
    onExtraBodyJsonChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val activeOverrideCount = remember(
        customTemperatureText,
        topPText,
        maxOutputTokensText,
        timeoutSeconds,
        customHeadersText,
        extraBodyJson,
        notes,
    ) {
        listOf(
            customTemperatureText.isNotBlank(),
            topPText.isNotBlank(),
            maxOutputTokensText.isNotBlank(),
            timeoutSeconds != null,
            customHeadersText.isNotBlank(),
            extraBodyJson.isNotBlank(),
            notes.isNotBlank(),
        ).count { it }
    }
    val extraJsonError = remember(extraBodyJson) {
        if (extraBodyJson.isBlank()) null
        else runCatching { validateExtraBodyJson(extraBodyJson) }.exceptionOrNull()?.message
    }
    val capRevision by AiEndpointCapabilityCache.revision.collectAsStateWithLifecycle()
    val capProfile = remember(endpoint, model, capRevision) {
        if (endpoint.isNotBlank() && model.isNotBlank()) {
            AiEndpointCapabilityCache.get(endpoint, model)
        } else null
    }

    AppPreferenceGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AppText(
                        text = if (activeOverrideCount > 0) "高级参数与自定义请求（已设 $activeOverrideCount 项）" else "高级参数与自定义请求",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    AppText(
                        text = "自定义 Temperature、Top-P、最大输出、超时、HTTP 请求头、Extra JSON 与能力覆写",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AppText(
                    text = if (expanded) "收起" else "展开",
                    style = MaterialTheme.typography.labelLarge,
                    color = AppContentColors.accent(),
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppOutlinedTextField(
                            value = customTemperatureText,
                            onValueChange = onCustomTemperatureChange,
                            placeholderText = "Temperature (0~2)",
                            enabled = !busy,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        AppOutlinedTextField(
                            value = topPText,
                            onValueChange = onTopPChange,
                            placeholderText = "Top-P (0~1)",
                            enabled = !busy,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    AppText(
                        text = "最大输出 Token（留空跟随模型默认）",
                        style = MaterialTheme.typography.labelLarge,
                        color = AppContentColors.secondaryText(),
                    )
                    AppOutlinedTextField(
                        value = maxOutputTokensText,
                        onValueChange = onMaxOutputTokensChange,
                        placeholderText = "例如 4096、8192、16384",
                        enabled = !busy,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("" to "默认", "4096" to "4K", "8192" to "8K", "16384" to "16K", "32768" to "32K").forEach { (v, label) ->
                            AppFilterChip(
                                selected = maxOutputTokensText.trim() == v,
                                enabled = !busy,
                                onClick = { onMaxOutputTokensChange(v) },
                                label = { AppText(label) },
                            )
                        }
                    }

                    AppText(
                        text = "单次请求读取超时（适合长思考或本地慢速模型）",
                        style = MaterialTheme.typography.labelLarge,
                        color = AppContentColors.secondaryText(),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf<Pair<Int?, String>>(
                            null to "默认 (60s)",
                            30 to "30s",
                            90 to "90s",
                            180 to "180s",
                            300 to "300s",
                        ).forEach { (sec, label) ->
                            AppFilterChip(
                                selected = timeoutSeconds == sec,
                                enabled = !busy,
                                onClick = { onTimeoutSecondsChange(sec) },
                                label = { AppText(label) },
                            )
                        }
                    }

                    AppText(
                        text = "自定义 HTTP 请求头（每行一条 Header: Value）",
                        style = MaterialTheme.typography.labelLarge,
                        color = AppContentColors.secondaryText(),
                    )
                    AppOutlinedTextField(
                        value = customHeadersText,
                        onValueChange = onCustomHeadersChange,
                        placeholderText = "HTTP-Referer: https://bilipai.app\nX-Title: BiliPai",
                        enabled = !busy,
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    AppText(
                        text = "额外请求体 JSON（extra_body，合并到请求载荷）",
                        style = MaterialTheme.typography.labelLarge,
                        color = AppContentColors.secondaryText(),
                    )
                    AppOutlinedTextField(
                        value = extraBodyJson,
                        onValueChange = onExtraBodyJsonChange,
                        placeholderText = """{"presence_penalty": 0.2}""",
                        enabled = !busy,
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (extraJsonError != null) {
                        AppText(
                            text = extraJsonError,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.error(),
                        )
                    }

                    if (capProfile != null) {
                        AppText(
                            text = "模型能力手动覆写（当前端点 + 模型）",
                            style = MaterialTheme.typography.labelLarge,
                            color = AppContentColors.secondaryText(),
                        )
                        CapabilityOverrideRow(
                            label = "原生工具调用",
                            current = capProfile.supportsTools,
                            enabled = !busy,
                            onChange = { AiEndpointCapabilityCache.recordToolsSupport(endpoint, model, it) },
                        )
                        CapabilityOverrideRow(
                            label = "视觉识图输入",
                            current = capProfile.supportsVision,
                            enabled = !busy,
                            onChange = { AiEndpointCapabilityCache.recordVisionSupport(endpoint, model, it) },
                        )
                        CapabilityOverrideRow(
                            label = "思考强度参数",
                            current = capProfile.supportsReasoningParam,
                            enabled = !busy,
                            onChange = { AiEndpointCapabilityCache.recordReasoningParamSupport(endpoint, model, it) },
                        )
                    }

                    AppOutlinedTextField(
                        value = notes,
                        onValueChange = onNotesChange,
                        placeholderText = "配置备注（可选，例如额度到期日、适用场景）",
                        enabled = !busy,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CapabilityOverrideRow(
    label: String,
    current: AiCapabilitySupport,
    enabled: Boolean,
    onChange: (AiCapabilitySupport) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        AppText(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.primaryText(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                AiCapabilitySupport.UNKNOWN to "自动",
                AiCapabilitySupport.SUPPORTED to "开启",
                AiCapabilitySupport.UNSUPPORTED to "关闭",
            ).forEach { (state, text) ->
                AppFilterChip(
                    selected = current == state,
                    enabled = enabled,
                    onClick = { onChange(state) },
                    label = { AppText(text, maxLines = 1) },
                )
            }
        }
    }
}

@Composable
internal fun AiSceneBindingsSection(
    globalActive: SettingsAssistantModelConfig,
    profiles: List<AiProviderProfileSnapshot>,
    sceneBindings: Map<AiSceneId, String>,
    busy: Boolean,
    onBindScene: (AiSceneId, String?) -> Unit,
) {
    val readyProfiles = remember(profiles) { profiles.filter { it.isReady } }
    if (readyProfiles.isEmpty()) return
    var pickingScene by remember { mutableStateOf<AiSceneId?>(null) }

    AppPreferenceGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppText(
                text = "分场景默认模型绑定",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
            AppText(
                text = "可为设置助手、视频伴读与 BPX 托管摘要分别指定独立档案（如伴读用快速模型、助手用强推理模型），默认跟随全局配置。",
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
        AiSceneId.entries.forEach { scene ->
            val boundId = sceneBindings[scene]
            val boundSnap = boundId?.let { id -> profiles.firstOrNull { it.id == id } }
            val globalLabel = globalActive.profileName.ifBlank { globalActive.provider.displayName() }
            val subtitle = if (boundSnap != null) {
                "独立绑定：${boundSnap.displayName}（${boundSnap.profile.apiFormat.shortLabel}）· ${boundSnap.profile.model}"
            } else {
                "跟随全局默认（$globalLabel · ${globalActive.model}）"
            }
            val vendor = if (boundSnap != null) {
                inferAiProviderSlotVendor(boundSnap.profile.provider, boundSnap.profile.endpoint, boundSnap.profile.model)
            } else {
                inferAiProviderSlotVendor(globalActive.provider, globalActive.endpoint, globalActive.model)
            }
            val onRowClick: (() -> Unit)? = if (busy) null else ({ pickingScene = scene })
            AppPreference(
                title = scene.displayName,
                subtitle = subtitle,
                leadingContent = { AiProviderLogoBadge(vendor = vendor, size = 24.dp) },
                onClick = onRowClick,
            )
        }
    }

    pickingScene?.let { scene ->
        val currentBoundId = sceneBindings[scene]
        val globalLabel = globalActive.profileName.ifBlank { globalActive.provider.displayName() }
        AppAlertDialog(
            onDismissRequest = { pickingScene = null },
            title = { AppText("为「${scene.displayName}」选择默认档案") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    AppPreference(
                        title = "跟随全局默认档案",
                        subtitle = "当前全局：$globalLabel · ${globalActive.model}" +
                            if (currentBoundId == null) " · 当前已选" else "",
                        showChevron = false,
                        onClick = {
                            pickingScene = null
                            onBindScene(scene, null)
                        },
                    )
                    readyProfiles.forEach { snap ->
                        val p = snap.profile
                        val vendor = inferAiProviderSlotVendor(p.provider, p.endpoint, p.model)
                        AppPreference(
                            title = snap.displayName,
                            subtitle = buildString {
                                append(p.apiFormat.shortLabel)
                                append(" · ")
                                append(p.model)
                                if (currentBoundId == snap.id) append(" · 当前绑定")
                            },
                            leadingContent = { AiProviderLogoBadge(vendor = vendor, size = 24.dp) },
                            showChevron = false,
                            onClick = {
                                pickingScene = null
                                onBindScene(scene, snap.id)
                            },
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                AppDialogAction(onClick = { pickingScene = null }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}
