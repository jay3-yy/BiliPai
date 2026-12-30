package com.android.purebilibili.feature.settings

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiPresetCategory
import com.android.purebilibili.core.ai.AiProviderPresetCatalog
import com.android.purebilibili.core.ai.AiProviderPresetTemplate
import com.android.purebilibili.core.ai.AiProviderProfileSnapshot
import com.android.purebilibili.core.ai.previewNormalizedAiEndpointForFormat
import com.android.purebilibili.core.ai.requiresApiKeyForEndpoint
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold

internal const val AI_SETTINGS_SHARED_KEY_TOP_ADD = "ai_settings_top_add"
internal const val AI_SETTINGS_SHARED_KEY_BOTTOM_ADD = "ai_settings_bottom_add"

internal fun aiProfileCardSharedKey(profileId: String): String = "ai_settings_profile_$profileId"

internal enum class AiSettingsSubPage {
    OVERVIEW,
    PRESET_PICKER,
    PROFILE_EDITOR,
}

@Immutable
internal data class AiSettingsSubDestination(
    val page: AiSettingsSubPage,
    val sourceKey: String,
    val cameFromPresetPicker: Boolean = false,
)

internal val aiSettingsSubDestinationSaver: Saver<AiSettingsSubDestination?, String> = Saver(
    save = { dest ->
        if (dest == null) ""
        else "${dest.page.name}|${if (dest.cameFromPresetPicker) "1" else "0"}|${dest.sourceKey}"
    },
    restore = { raw ->
        if (raw.isBlank()) {
            null
        } else {
            val parts = raw.split("|", limit = 3)
            val page = parts.getOrNull(0)?.let { name ->
                AiSettingsSubPage.entries.firstOrNull { it.name == name }
            } ?: return@Saver null
            val fromPicker = parts.getOrNull(1) == "1"
            val sourceKey = parts.getOrNull(2).orEmpty().ifBlank { AI_SETTINGS_SHARED_KEY_TOP_ADD }
            AiSettingsSubDestination(page = page, sourceKey = sourceKey, cameFromPresetPicker = fromPicker)
        }
    },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiPresetPickerPage(
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onSelectPreset: (AiProviderPresetTemplate) -> Unit,
    onCreateBlankCustom: () -> Unit,
    onOpenImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<AiPresetCategory?>(null) }
    val filtered = remember(query, selectedCategory) {
        AiProviderPresetCatalog.filter(query = query, category = selectedCategory)
    }
    val grouped = remember(filtered) {
        AiPresetCategory.entries.mapNotNull { cat ->
            val items = filtered.filter { it.category == cat }
            if (items.isEmpty()) null else cat to items
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        SettingsPageScaffold(
        title = "新建服务商配置",
        onBack = onBack,
        backContentDescription = stringResource(R.string.common_back),
        bottomContentPadding = bottomContentPadding + 16.dp,
        scrollHost = SettingsPageScrollHost.LazyColumn,
        actions = {
            AppTextButton(
                onClick = onOpenImport,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 40.dp),
            ) {
                AppText("导入配置")
            }
        },
        lazyListContent = {
            item(key = "preset_search_filters", contentType = "search_filters") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppOutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholderText = "搜索服务商、协议或模型（如 Claude / Ollama / 火山 / Responses）",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppFilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { AppText("全部（${AiProviderPresetCatalog.presets.size}）", maxLines = 1) },
                        )
                        AiPresetCategory.entries.forEach { cat ->
                            AppFilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    selectedCategory = if (selectedCategory == cat) null else cat
                                },
                                label = { AppText(cat.label, maxLines = 1) },
                            )
                        }
                    }
                }
            }

            if (query.isBlank() && selectedCategory == null) {
                item(key = "blank_custom_entry", contentType = "custom_entry") {
                    AppPreferenceGroup(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        AppPreference(
                            title = "+ 空白自定义配置",
                            subtitle = "自由命名，支持 OpenAI / Responses / Anthropic / Gemini 与任意中转或局域网地址",
                            onClick = onCreateBlankCustom,
                        )
                    }
                }
            }

            if (grouped.isEmpty()) {
                item(key = "preset_empty", contentType = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppText(
                            text = "没有匹配「$query」的预设模板",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.secondaryText(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextButton(onClick = { query = ""; selectedCategory = null }) {
                                AppText("清空筛选")
                            }
                            AppTextButton(onClick = onCreateBlankCustom) {
                                AppText("直接空白新建")
                            }
                        }
                    }
                }
            } else {
                grouped.forEach { (category, templates) ->
                    item(key = "cat_hdr_${category.name}", contentType = "category_header") {
                        AppText(
                            text = category.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = AppContentColors.accent(),
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
                        )
                    }
                    item(key = "cat_grp_${category.name}", contentType = "category_group") {
                        AppPreferenceGroup(
                            modifier = Modifier.padding(horizontal = 16.dp),
                        ) {
                            templates.forEach { preset ->
                                AppPreference(
                                    title = preset.displayName,
                                    subtitle = preset.subtitle,
                                    leadingContent = {
                                        AiProviderLogoBadge(vendor = preset.vendorHint, size = 28.dp)
                                    },
                                    trailingContent = {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = AppSurfaceTokens.surfaceContainerHigh(),
                                            border = BorderStroke(0.5.dp, AppSurfaceTokens.outline().copy(alpha = 0.25f)),
                                        ) {
                                            AppText(
                                                text = preset.apiFormat.shortLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AppContentColors.secondaryText(),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    },
                                    onClick = { onSelectPreset(preset) },
                                )
                            }
                        }
                    }
                }
            }
        },
    )
    }
}

@Composable
internal fun AiProfileEditorPage(
    context: Context,
    saved: SettingsAssistantModelConfig,
    profiles: List<AiProviderProfileSnapshot>,
    controller: AiModelConfigFormController,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onOpenPresetPicker: () -> Unit,
    onSavedAndDone: () -> Unit,
    onCopyEndpoint: (String) -> Unit,
    onReadClipboard: () -> String,
    modifier: Modifier = Modifier,
) {
    val editingSnapshot = profiles.firstOrNull { it.id == controller.editingProfileId }
    val normalizedPreview = remember(controller.endpoint, controller.apiFormat) {
        previewNormalizedAiEndpointForFormat(controller.endpoint, controller.apiFormat)
    }
    val effectiveEndpoint = normalizedPreview ?: controller.endpoint.trim()
    val isLocalLoopback = !requiresApiKeyForEndpoint(effectiveEndpoint)
    val slotHasKey = editingSnapshot?.hasApiKey == true
    val keepKey = slotHasKey && effectiveEndpoint == editingSnapshot?.profile?.endpoint
    val hasAuthOrLocal = keepKey || controller.apiKey.isNotBlank() || isLocalLoopback
    val canFetchModels = !controller.busy && normalizedPreview != null && hasAuthOrLocal
    val canSubmit = controller.canSubmitEditor(editingSnapshot)
    val isExisting = editingSnapshot != null

    Box(modifier = modifier.fillMaxSize()) {
        SettingsPageScaffold(
        title = if (isExisting) "编辑服务商配置" else "新建服务商配置",
        onBack = onBack,
        backContentDescription = stringResource(R.string.common_back),
        bottomContentPadding = bottomContentPadding + 20.dp,
        scrollHost = SettingsPageScrollHost.LazyColumn,
        actions = {
            AppTextButton(
                enabled = !controller.busy,
                onClick = onOpenPresetPicker,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 40.dp),
            ) {
                AppText("套用预设")
            }
        },
        lazyListContent = {
            item(key = "editor_body", contentType = "editor_body") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AiOpenEndpointEditorSection(
                        profileName = controller.profileName,
                        provider = controller.provider,
                        apiFormat = controller.apiFormat,
                        endpoint = controller.endpoint,
                        fallbackEndpointsText = controller.fallbackEndpointsText,
                        model = controller.model,
                        normalizedPreview = normalizedPreview,
                        busy = controller.busy,
                        showLocalHttpHint = isLocalLoopback,
                        onProfileNameChange = { controller.profileName = it.take(48); controller.feedback = null },
                        onApiFormatChange = { controller.apiFormat = it; controller.feedback = null },
                        onEndpointChange = controller::onEndpointChanged,
                        onFallbackEndpointsChange = { controller.fallbackEndpointsText = it; controller.feedback = null },
                        onOpenPresetPicker = onOpenPresetPicker,
                        onResetDefaultEndpoint = controller::resetDefaultEndpoint,
                        onCopyEndpoint = { onCopyEndpoint(effectiveEndpoint) },
                    )

                    AssistantKeySection(
                        apiKey = controller.apiKey,
                        showApiKey = controller.showApiKey,
                        keepKey = keepKey,
                        savedHasKey = slotHasKey,
                        isLocalLoopback = isLocalLoopback,
                        configChanged = slotHasKey && (!keepKey || editingSnapshot?.profile?.model != controller.model.trim() || controller.apiKey.isNotBlank()),
                        busy = controller.busy,
                        onApiKeyChange = { controller.apiKey = it; controller.feedback = null },
                        onToggleVisible = { controller.showApiKey = !controller.showApiKey },
                        onPasteKey = {
                            val pasted = onReadClipboard().trim()
                            if (pasted.isNotEmpty()) {
                                controller.apiKey = pasted
                                controller.feedback = null
                            }
                        },
                    )

                    AssistantModelSection(
                        provider = controller.provider,
                        endpoint = effectiveEndpoint,
                        model = controller.model,
                        savedModels = controller.savedModels,
                        fetchedModels = controller.fetchedModels,
                        busy = controller.busy,
                        fetchingModels = controller.fetchingModels,
                        canFetchModels = canFetchModels,
                        onModelChange = { controller.model = it; controller.feedback = null },
                        onPinCurrentModel = controller::pinCurrentModel,
                        onRemoveSavedModel = controller::removeSavedModel,
                        onFetchModels = controller::fetchModels,
                        onShowAllModels = { controller.showAllModelsDialog = true },
                    )

                    AiAdvancedParametersSection(
                        endpoint = effectiveEndpoint,
                        model = controller.model.trim(),
                        customTemperatureText = controller.customTemperatureText,
                        topPText = controller.topPText,
                        maxOutputTokensText = controller.maxOutputTokensText,
                        timeoutSeconds = controller.timeoutSeconds,
                        customHeadersText = controller.customHeadersText,
                        extraBodyJson = controller.extraBodyJson,
                        notes = controller.notes,
                        busy = controller.busy,
                        onCustomTemperatureChange = { controller.customTemperatureText = it; controller.feedback = null },
                        onTopPChange = { controller.topPText = it; controller.feedback = null },
                        onMaxOutputTokensChange = { controller.maxOutputTokensText = it; controller.feedback = null },
                        onTimeoutSecondsChange = { controller.timeoutSeconds = it; controller.feedback = null },
                        onCustomHeadersChange = { controller.customHeadersText = it; controller.feedback = null },
                        onExtraBodyJsonChange = { controller.extraBodyJson = it; controller.feedback = null },
                        onNotesChange = { controller.notes = it.take(500); controller.feedback = null },
                    )

                    AssistantFormActionFooter(
                        feedback = controller.feedback,
                        canSubmit = canSubmit,
                        testing = controller.testing,
                        busy = controller.busy,
                        hasExistingSnapshot = isExisting,
                        canSaveAsNew = canSubmit && (controller.apiKey.isNotBlank() || isLocalLoopback),
                        slotHasKey = slotHasKey,
                        onTest = controller::testEditorConnection,
                        onSave = { controller.saveEditorProfile(asNew = false, onSaved = onSavedAndDone) },
                        onSaveAsNew = { controller.saveEditorProfile(asNew = true, onSaved = onSavedAndDone) },
                        onRequestClearKey = { controller.requestClearKey(saved.activeProfileId) },
                    )
                }
            }
        },
    )
    }
}
