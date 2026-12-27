package com.android.purebilibili.feature.settings

import android.app.Application
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.TokenManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginInfo
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogActionTone
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.plugin.sdk.PluginCapability
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun settingsAssistantEnabled(plugins: List<PluginInfo>): Boolean? =
    plugins.firstOrNull { it.plugin.id == BuiltinPluginIds.SETTINGS_ASSISTANT }?.enabled

@StringRes
internal fun assistantErrorMessageRes(error: Throwable): Int = when (error) {
    is AssistantConfigException -> assistantConfigErrorMessageRes(error.kind)
    else -> when (classifyAssistantError(error)) {
        AssistantErrorKind.AUTH -> R.string.settings_ai_assistant_auth_error
        AssistantErrorKind.RATE_LIMIT -> R.string.settings_ai_assistant_limit_error
        AssistantErrorKind.NOT_FOUND -> R.string.settings_ai_assistant_not_found_error
        AssistantErrorKind.BAD_REQUEST -> R.string.settings_ai_assistant_bad_request_error
        AssistantErrorKind.SERVER -> R.string.settings_ai_assistant_server_error
        AssistantErrorKind.REDIRECT -> R.string.settings_ai_assistant_redirect_error
        AssistantErrorKind.TIMEOUT -> R.string.settings_ai_assistant_timeout_error
        AssistantErrorKind.EMPTY_ANSWER -> R.string.settings_ai_assistant_empty_answer_error
        AssistantErrorKind.GENERIC -> R.string.settings_ai_assistant_ask_error
    }
}

@StringRes
internal fun assistantConfigErrorMessageRes(kind: AssistantConfigErrorKind): Int = when (kind) {
    AssistantConfigErrorKind.INVALID_URL -> R.string.settings_ai_assistant_url_error
    AssistantConfigErrorKind.INSECURE_PUBLIC_HTTP -> R.string.settings_ai_assistant_https_required_error
    AssistantConfigErrorKind.EMPTY_MODEL -> R.string.settings_ai_assistant_model_required_error
    AssistantConfigErrorKind.EMPTY_KEY -> R.string.settings_ai_assistant_key_required_error
    AssistantConfigErrorKind.KEYSTORE_FAILED -> R.string.settings_ai_assistant_keystore_error
}

internal object SettingsAssistantPlugin : BuiltinPlugin {
    override val id = BuiltinPluginIds.SETTINGS_ASSISTANT
    override val name get() = "BiliPai AI"
    override val description get() = "导入自己的 API Key，不限话题自由对话并支持自定义提示词；按需自动查改 BiliPai 设置，视频页可直接附带视频上下文自由提问。"
    override val version = "2.0.0"
    override val capabilityManifest: com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
        get() = super<BuiltinPlugin>.capabilityManifest.copy(capabilities = setOf(PluginCapability.NETWORK))

    @Composable
    override fun SettingsContent(modifier: Modifier) {
        SettingsContent(modifier = modifier, onOpenAssistantChat = null)
    }

    @Composable
    fun SettingsContent(
        modifier: Modifier = Modifier,
        onOpenAssistantChat: (() -> Unit)? = null,
    ) {
        val app = LocalContext.current.applicationContext as Application
        val identity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
        androidx.compose.runtime.key(identity) {
            AssistantAccountForm(app, modifier, onOpenAssistantChat)
        }
    }

    @Composable
    private fun AssistantAccountForm(
        app: Application,
        modifier: Modifier,
        onOpenAssistantChat: (() -> Unit)?,
    ) {
        var loaded by remember(app) {
            mutableStateOf<Pair<SettingsAssistantModelConfig, Map<AssistantProvider, com.android.purebilibili.core.ai.AiProviderSlotSnapshot>>?>(null)
        }
        var failed by remember { mutableStateOf(false) }
        LaunchedEffect(app) {
            try {
                SettingsAssistantStore.slotsFlow(app).collect { pair ->
                    loaded = pair
                    failed = false
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                failed = true
            }
        }
        if (failed && loaded == null) {
            AppText(stringResource(R.string.settings_ai_assistant_load_error), modifier = modifier)
        }
        loaded?.let { (active, slots) ->
            AssistantModelForm(
                app = app,
                saved = active,
                slots = slots,
                modifier = modifier,
                onOpenAssistantChat = onOpenAssistantChat,
            )
        }
    }
}

@Composable
private fun AssistantModelForm(
    app: Application,
    saved: SettingsAssistantModelConfig,
    slots: Map<AssistantProvider, com.android.purebilibili.core.ai.AiProviderSlotSnapshot>,
    modifier: Modifier,
    onOpenAssistantChat: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val store = remember(saved.identity) { SettingsAssistantStore(saved.identity) }
    var provider by rememberSaveable(saved.identity) { mutableStateOf(saved.provider) }
    var endpoint by rememberSaveable(saved.identity) { mutableStateOf(saved.endpoint) }
    var model by rememberSaveable(saved.identity) { mutableStateOf(saved.model) }
    var apiKey by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var fetchingModels by remember { mutableStateOf(false) }
    var fetchedModels by remember(provider, endpoint) { mutableStateOf<List<String>>(emptyList()) }
    var showAllModelsDialog by remember { mutableStateOf(false) }
    var showPresetPicker by remember { mutableStateOf(false) }
    var showImportPasteDialog by remember { mutableStateOf(false) }
    var importPasteInitialText by remember { mutableStateOf("") }
    var importPasteError by remember { mutableStateOf<String?>(null) }
    var pendingImportPreview by remember { mutableStateOf<PendingAiImportPreview?>(null) }
    var latencyByProvider by remember(saved.identity) {
        mutableStateOf<Map<AssistantProvider, AiProviderLatencyState>>(emptyMap())
    }
    var confirmClearKey by remember { mutableStateOf(false) }
    var affectedScenesForClear by remember { mutableStateOf<List<com.android.purebilibili.core.ai.AiSceneId>>(emptyList()) }
    var feedback by remember { mutableStateOf<AssistantFormFeedback?>(null) }

    fun selectProviderForEdit(selected: AssistantProvider) {
        provider = selected
        val slot = slots[selected]
        endpoint = slot?.endpoint?.ifBlank { selected.endpoint } ?: selected.endpoint
        model = slot?.model?.ifBlank { selected.defaultModel } ?: selected.defaultModel
        apiKey = ""
        showApiKey = false
        feedback = null
    }

    fun tryOpenImportPreview(raw: String): Boolean {
        val parsed = com.android.purebilibili.core.ai.parseClipboardAiImport(raw) ?: return false
        val targetProvider = parsed.provider ?: provider
        val existingSlot = slots[targetProvider]
        val resolvedEndpoint = parsed.endpoint
            ?: existingSlot?.endpoint?.ifBlank { targetProvider.endpoint }
            ?: targetProvider.endpoint
        val resolvedModel = parsed.model
            ?: existingSlot?.model?.ifBlank { targetProvider.defaultModel }
            ?: targetProvider.defaultModel
        pendingImportPreview = PendingAiImportPreview(
            suggestion = parsed,
            targetProvider = targetProvider,
            resolvedEndpoint = resolvedEndpoint,
            resolvedModel = resolvedModel,
            resolvedApiKey = parsed.apiKey.orEmpty(),
            willOverwriteExisting = existingSlot?.isReady == true,
        )
        showImportPasteDialog = false
        importPasteError = null
        return true
    }

    val selectedSlot = slots[provider]
    val normalizedPreview = remember(endpoint) {
        com.android.purebilibili.core.ai.previewNormalizedAiChatEndpoint(endpoint)
    }
    val effectiveEndpoint = normalizedPreview ?: endpoint.trim()
    val isLocalLoopback = !com.android.purebilibili.core.ai.requiresApiKeyForEndpoint(effectiveEndpoint)
    val slotHasKey = selectedSlot?.hasApiKey == true
    val keepKey = slotHasKey && effectiveEndpoint == selectedSlot?.endpoint
    val busy = saving || testing || fetchingModels
    val hasAuthOrLocal = keepKey || apiKey.isNotBlank() || isLocalLoopback
    val canFetchModels = !busy && normalizedPreview != null && hasAuthOrLocal
    val canSubmit = canFetchModels && model.isNotBlank()
    val isSwitchingSavedProvider = provider != saved.provider &&
        selectedSlot?.isReady == true &&
        effectiveEndpoint == selectedSlot.endpoint &&
        model.trim() == selectedSlot.model &&
        apiKey.isBlank()

    Column(modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 统一 BiliPai AI 入口卡片：配好自己的 API Key 后即可在任意场景自由使用
        if (onOpenAssistantChat != null) {
            AppPreferenceGroup {
                AppPreference(
                    title = if (saved.isReady) "打开 BiliPai AI 对话" else "BiliPai AI（尚未配置模型）",
                    subtitle = if (saved.isReady) {
                        "当前模型：${saved.provider.displayName()} · ${saved.model}。不限话题自由发挥，随口即可查/改 BiliPai 设置，视频页点右上角 ✨ 也可直接结合视频提问。"
                    } else {
                        "在下方导入或配置自己的 API Key 即可全应用通用（支持自由对话、查改设置与视频页自由提问）。"
                    },
                    onClick = onOpenAssistantChat,
                )
            }
        }
        // CC Switch 风格服务商切换面板：已配置卡片一键启用、实时测速、智能导入预览与预设添加
        AiProviderSwitchboardSection(
            slots = slots,
            editingProvider = provider,
            latencyByProvider = latencyByProvider,
            busy = busy,
            onQuickSwitch = { target ->
                saving = true
                feedback = null
                scope.launch {
                    try {
                        val updated = withContext(Dispatchers.IO) {
                            store.switchActiveProvider(app, target)
                        }
                        provider = updated.provider
                        endpoint = updated.endpoint
                        model = updated.model
                        apiKey = ""
                        showApiKey = false
                        feedback = AssistantFormFeedback(
                            messageRes = 0,
                            isSuccess = true,
                            rawMessage = "已切换当前服务商为 ${target.displayName(context)}（${updated.model}）",
                        )
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (error: Exception) {
                        val res = (error as? AssistantConfigException)?.let { assistantConfigErrorMessageRes(it.kind) }
                            ?: R.string.settings_ai_assistant_save_error
                        feedback = AssistantFormFeedback(res, isSuccess = false)
                    } finally {
                        saving = false
                    }
                }
            },
            onTestSlot = { target ->
                val slot = slots[target] ?: return@AiProviderSwitchboardSection
                latencyByProvider = latencyByProvider + (target to AiProviderLatencyState.Testing)
                scope.launch {
                    try {
                        val latencyMs = store.measureConnectionLatencyMs(
                            context = app,
                            endpoint = slot.endpoint,
                            model = slot.model,
                            apiKey = "",
                            provider = target,
                        )
                        latencyByProvider = latencyByProvider + (target to AiProviderLatencyState.Success(latencyMs))
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (error: Exception) {
                        latencyByProvider = latencyByProvider + (target to AiProviderLatencyState.Failed(assistantErrorMessageRes(error)))
                    }
                }
            },
            onEditSlot = { target ->
                if (provider != target) {
                    selectProviderForEdit(target)
                }
            },
            onOpenImport = {
                val clip = readClipboardText(context).orEmpty().trim()
                if (clip.isNotEmpty() && tryOpenImportPreview(clip)) {
                    // 剪贴板已直接命中有效配置，直接弹出预览确认框
                } else {
                    importPasteInitialText = clip
                    importPasteError = null
                    showImportPasteDialog = true
                }
            },
            onOpenPresetPicker = { showPresetPicker = true },
        )

        // ① 服务商与接口地址（所有预设均支持编辑中转 Base URL 并实时预览最终路径）
        AssistantProviderSection(
            provider = provider,
            slots = slots,
            endpoint = endpoint,
            model = model,
            normalizedPreview = normalizedPreview,
            busy = busy,
            showLocalHttpHint = isLocalLoopback,
            onProviderChange = { selected ->
                if (provider != selected) {
                    selectProviderForEdit(selected)
                }
            },
            onEndpointChange = { next ->
                val prevNormalized = com.android.purebilibili.core.ai.previewNormalizedAiChatEndpoint(endpoint)
                val nextNormalized = com.android.purebilibili.core.ai.previewNormalizedAiChatEndpoint(next)
                if (nextNormalized != prevNormalized && next.trim() != endpoint.trim()) {
                    apiKey = ""
                    showApiKey = false
                }
                endpoint = next
                feedback = null
            },
            onResetDefaultEndpoint = {
                if (provider != AssistantProvider.CUSTOM) {
                    endpoint = provider.endpoint
                    apiKey = ""
                    showApiKey = false
                    feedback = null
                }
            },
            onCopyEndpoint = {
                if (copyText(context, effectiveEndpoint)) {
                    feedback = AssistantFormFeedback(R.string.settings_ai_assistant_endpoint_copied, isSuccess = true)
                }
            },
        )

        // ② API Key（按主流依赖顺序紧跟地址之后，填完立即解锁下方拉取模型；本地回环可留空）
        AssistantKeySection(
            apiKey = apiKey,
            showApiKey = showApiKey,
            keepKey = keepKey,
            savedHasKey = slotHasKey,
            isLocalLoopback = isLocalLoopback,
            configChanged = slotHasKey && (!keepKey || selectedSlot?.model != model.trim() || apiKey.isNotBlank()),
            busy = busy,
            onApiKeyChange = {
                apiKey = it
                feedback = null
            },
            onToggleVisible = { showApiKey = !showApiKey },
            onPasteKey = {
                val pasted = readClipboardText(context)?.trim().orEmpty()
                if (pasted.isNotEmpty()) {
                    apiKey = pasted
                    feedback = null
                }
            },
        )

        // ③ 模型选择（已解锁拉取模型，且预设更换中转站时仍保留推荐芯片）
        AssistantModelSection(
            provider = provider,
            endpoint = effectiveEndpoint,
            model = model,
            fetchedModels = fetchedModels,
            busy = busy,
            fetchingModels = fetchingModels,
            canFetchModels = canFetchModels,
            onModelChange = {
                model = it
                feedback = null
            },
            onFetchModels = {
                val targetEndpoint = endpoint.trim()
                val key = apiKey.trim()
                fetchingModels = true
                feedback = null
                scope.launch {
                    try {
                        val list = store.fetchModels(app, targetEndpoint, key, provider)
                        fetchedModels = list
                        if (list.isEmpty()) {
                            feedback = AssistantFormFeedback(R.string.settings_ai_assistant_models_empty, isSuccess = false)
                        } else {
                            if (model.isBlank()) model = list.first()
                            val sampleIds = list.take(3).joinToString("、")
                            val moreSuffix = if (list.size > 3) " 等" else ""
                            feedback = AssistantFormFeedback(
                                messageRes = 0,
                                isSuccess = true,
                                rawMessage = "已获取 ${list.size} 个模型（具体编号：$sampleIds$moreSuffix）",
                            )
                        }
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (error: Exception) {
                        feedback = AssistantFormFeedback(assistantErrorMessageRes(error), isSuccess = false)
                    } finally {
                        fetchingModels = false
                    }
                }
            },
            onShowAllModels = { showAllModelsDialog = true },
        )

        feedback?.let {
            val text = when {
                !it.rawMessage.isNullOrBlank() -> it.rawMessage
                it.formatArg != null -> stringResource(it.messageRes, it.formatArg)
                else -> stringResource(it.messageRes)
            }
            AppText(
                text = text,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = if (it.isSuccess) AppContentColors.accent() else AppContentColors.error(),
            )
        }

        // ④ 测试与保存 / 一键切换已配置服务商
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppOutlinedButton(
                enabled = canSubmit,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                onClick = {
                    val targetEndpoint = endpoint.trim()
                    val targetModel = model.trim()
                    val key = apiKey.trim()
                    testing = true
                    feedback = null
                    latencyByProvider = latencyByProvider + (provider to AiProviderLatencyState.Testing)
                    scope.launch {
                        try {
                            val latencyMs = store.measureConnectionLatencyMs(app, targetEndpoint, targetModel, key, provider)
                            latencyByProvider = latencyByProvider + (provider to AiProviderLatencyState.Success(latencyMs))
                            feedback = AssistantFormFeedback(
                                messageRes = 0,
                                isSuccess = true,
                                rawMessage = "连接成功（延迟 ${latencyMs} ms）",
                            )
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (error: Exception) {
                            val errRes = assistantErrorMessageRes(error)
                            latencyByProvider = latencyByProvider + (provider to AiProviderLatencyState.Failed(errRes))
                            feedback = AssistantFormFeedback(errRes, isSuccess = false)
                        } finally {
                            testing = false
                        }
                    }
                },
            ) {
                AppText(
                    stringResource(
                        if (testing) R.string.settings_ai_assistant_testing
                        else R.string.settings_ai_assistant_test_connection,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AppButton(
                enabled = canSubmit,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                onClick = {
                    val targetEndpoint = endpoint.trim()
                    val targetModel = model.trim()
                    val key = apiKey.trim()
                    saving = true
                    feedback = null
                    scope.launch {
                        try {
                            val updated = withContext(Dispatchers.IO) {
                                store.saveForProvider(app, provider, targetEndpoint, targetModel, key)
                            }
                            endpoint = updated.endpoint
                            model = updated.model
                            apiKey = ""
                            showApiKey = false
                            feedback = AssistantFormFeedback(R.string.settings_ai_assistant_saved, isSuccess = true)
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (error: Exception) {
                            val res = (error as? AssistantConfigException)?.let { assistantConfigErrorMessageRes(it.kind) }
                                ?: R.string.settings_ai_assistant_save_error
                            feedback = AssistantFormFeedback(res, isSuccess = false)
                        } finally {
                            saving = false
                        }
                    }
                },
            ) {
                AppText(
                    if (isSwitchingSavedProvider) "切换并生效"
                    else stringResource(R.string.settings_ai_assistant_save_config),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (slotHasKey) {
            AppTextButton(
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                onClick = {
                    scope.launch {
                        affectedScenesForClear = try {
                            if (provider == saved.provider) {
                                store.listAffectedScenesForKeyClear(app)
                            } else {
                                emptyList()
                            }
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            feedback = AssistantFormFeedback(R.string.settings_ai_assistant_load_error, isSuccess = false)
                            return@launch
                        }
                        confirmClearKey = true
                    }
                },
            ) {
                AppText(stringResource(R.string.settings_ai_assistant_clear_key), color = AppContentColors.error())
            }
        }

        // ⑤ 模型能力与生成参数（按厂商官方文档控制思考强度 + 创意度，默认留空兼容全部推理模型）
        AssistantModelCapabilitiesSection(
            model = model.trim().ifBlank { saved.model },
            endpoint = effectiveEndpoint.ifBlank { saved.endpoint },
            reasoningEffort = saved.reasoningEffort,
            temperaturePreset = saved.temperaturePreset,
            busy = busy,
            provider = provider,
            onChangePrefs = { nextEffort, nextTemp ->
                saving = true
                feedback = null
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            store.saveGenerationPrefs(app, nextEffort, nextTemp)
                        }
                        feedback = AssistantFormFeedback(
                            messageRes = 0,
                            isSuccess = true,
                            rawMessage = "已更新生成参数（${nextEffort.label} · ${nextTemp.label}）",
                        )
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        feedback = AssistantFormFeedback(R.string.settings_ai_assistant_save_error, isSuccess = false)
                    } finally {
                        saving = false
                    }
                }
            },
        )

        // ⑥ Skills 技能管理（内置场景技能 + 粘贴导入标准 SKILL.md）
        AssistantSkillsManagerSection(
            app = app,
            identity = saved.identity,
            busy = busy,
            onFeedback = { msg, ok ->
                feedback = AssistantFormFeedback(messageRes = 0, isSuccess = ok, rawMessage = msg)
            },
        )

        // ⑦ 自定义系统提示词（自由定制 AI 风格与行为，全应用通用）
        AssistantCustomPromptSection(
            savedPrompt = saved.customSystemPrompt,
            busy = busy,
            onSavePrompt = { nextPrompt ->
                saving = true
                feedback = null
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            store.saveCustomSystemPrompt(app, nextPrompt)
                        }
                        feedback = AssistantFormFeedback(
                            messageRes = 0,
                            isSuccess = true,
                            rawMessage = if (nextPrompt.isBlank()) "已恢复默认自由提示词" else "已保存自定义系统提示词",
                        )
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (error: Exception) {
                        feedback = AssistantFormFeedback(
                            messageRes = 0,
                            isSuccess = false,
                            rawMessage = error.message ?: "保存提示词失败",
                        )
                    } finally {
                        saving = false
                    }
                }
            },
        )
    }

    if (showPresetPicker) {
        AiProviderPresetPickerDialog(
            slots = slots,
            onDismiss = { showPresetPicker = false },
            onSelectProvider = { chosen ->
                showPresetPicker = false
                selectProviderForEdit(chosen)
            },
            onSelectOllamaLocal = {
                showPresetPicker = false
                provider = AssistantProvider.CUSTOM
                endpoint = "http://127.0.0.1:11434/v1"
                model = ""
                apiKey = ""
                showApiKey = false
                feedback = AssistantFormFeedback(
                    messageRes = 0,
                    isSuccess = true,
                    rawMessage = "已填入 Ollama 本地地址，点击「获取模型」即可拉取本机已安装模型。",
                )
            },
        )
    }

    if (showImportPasteDialog) {
        AiImportPasteDialog(
            initialText = importPasteInitialText,
            errorText = importPasteError,
            onReadClipboard = { readClipboardText(context).orEmpty().trim() },
            onDismiss = {
                showImportPasteDialog = false
                importPasteError = null
            },
            onParse = { raw ->
                if (!tryOpenImportPreview(raw)) {
                    importPasteError = "未识别到有效的接口地址、API Key 或 ccswitch:// 链接，请检查粘贴内容。"
                }
            },
        )
    }

    pendingImportPreview?.let { preview ->
        AiImportConfirmDialog(
            preview = preview,
            onDismiss = { pendingImportPreview = null },
            onFillIntoFormOnly = {
                provider = preview.targetProvider
                endpoint = preview.resolvedEndpoint
                model = preview.resolvedModel
                apiKey = preview.resolvedApiKey
                showApiKey = false
                pendingImportPreview = null
                feedback = AssistantFormFeedback(
                    messageRes = 0,
                    isSuccess = true,
                    rawMessage = "已将导入内容预填到表单，核对后点击保存即可生效。",
                )
            },
            onConfirmSave = { activateImmediately ->
                pendingImportPreview = null
                saving = true
                feedback = null
                scope.launch {
                    try {
                        val updated = withContext(Dispatchers.IO) {
                            store.saveForProvider(
                                context = app,
                                provider = preview.targetProvider,
                                endpoint = preview.resolvedEndpoint,
                                model = preview.resolvedModel,
                                apiKey = preview.resolvedApiKey,
                                activate = activateImmediately,
                            )
                        }
                        if (activateImmediately) {
                            provider = updated.provider
                            endpoint = updated.endpoint
                            model = updated.model
                            apiKey = ""
                            showApiKey = false
                        }
                        feedback = AssistantFormFeedback(
                            messageRes = 0,
                            isSuccess = true,
                            rawMessage = if (activateImmediately) {
                                "已导入并切换至 ${preview.targetProvider.displayName(context)}（${preview.resolvedModel}）"
                            } else {
                                "已将 ${preview.targetProvider.displayName(context)} 加入服务商列表（当前使用保持不变）"
                            },
                        )
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (error: Exception) {
                        val res = (error as? AssistantConfigException)?.let { assistantConfigErrorMessageRes(it.kind) }
                            ?: R.string.settings_ai_assistant_save_error
                        feedback = AssistantFormFeedback(res, isSuccess = false)
                    } finally {
                        saving = false
                    }
                }
            },
        )
    }

    if (showAllModelsDialog && fetchedModels.isNotEmpty()) {
        AssistantModelPickerDialog(
            provider = provider,
            endpoint = effectiveEndpoint,
            models = fetchedModels,
            selectedModel = model.trim(),
            onDismiss = { showAllModelsDialog = false },
            onSelect = { chosen ->
                model = chosen
                feedback = null
                showAllModelsDialog = false
            },
        )
    }

    if (confirmClearKey) {
        val sceneSummary = affectedScenesForClear.joinToString("、") { it.displayName }
        AppAlertDialog(
            onDismissRequest = { confirmClearKey = false },
            title = { AppText(stringResource(R.string.settings_ai_assistant_clear_key)) },
            text = {
                val baseHint = stringResource(R.string.settings_ai_assistant_clear_key_hint)
                val fullHint = when {
                    provider != saved.provider -> "仅清除 ${provider.displayName()} 已保存的密钥，不影响当前正在使用的服务商。"
                    affectedScenesForClear.size > 1 -> "$baseHint\n\n将同时影响已授权场景：$sceneSummary，并立即取消正在进行的请求。"
                    else -> "$baseHint\n\n将取消正在进行的请求。"
                }
                AppText(fullHint)
            },
            confirmButton = {
                AppDialogAction(
                    tone = AppDialogActionTone.DESTRUCTIVE,
                    onClick = {
                        confirmClearKey = false
                        saving = true
                        feedback = null
                        scope.launch {
                            try {
                                store.clearApiKey(app, provider)
                                apiKey = ""
                                showApiKey = false
                                feedback = AssistantFormFeedback(R.string.settings_ai_assistant_key_cleared, isSuccess = true)
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (_: Exception) {
                                feedback = AssistantFormFeedback(R.string.settings_ai_assistant_save_error, isSuccess = false)
                            } finally {
                                saving = false
                            }
                        }
                    },
                ) { AppText(stringResource(R.string.common_clear)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { confirmClearKey = false }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun AssistantProviderSection(
    provider: AssistantProvider,
    slots: Map<AssistantProvider, com.android.purebilibili.core.ai.AiProviderSlotSnapshot>,
    endpoint: String,
    model: String,
    normalizedPreview: String?,
    busy: Boolean,
    showLocalHttpHint: Boolean,
    onProviderChange: (AssistantProvider) -> Unit,
    onEndpointChange: (String) -> Unit,
    onResetDefaultEndpoint: () -> Unit,
    onCopyEndpoint: () -> Unit,
) {
    val isModifiedPreset = provider != AssistantProvider.CUSTOM &&
        endpoint.trim().isNotEmpty() &&
        (normalizedPreview ?: endpoint.trim()) != provider.endpoint
    val showPreviewLine = normalizedPreview != null && normalizedPreview != endpoint.trim()

    AppPreferenceGroup {
        SettingsSingleChoicePreference(
            title = stringResource(R.string.settings_ai_assistant_provider),
            subtitle = "各服务商独立保存密钥，支持随时切换或填写兼容中转站 Base URL",
            leadingContent = {
                AiProviderLogoBadge(
                    vendor = com.android.purebilibili.core.ai.inferAiProviderSlotVendor(provider, endpoint, model),
                    size = 24.dp,
                )
            },
            optionLeading = { entry ->
                val slot = slots[entry]
                AiProviderLogoBadge(
                    vendor = com.android.purebilibili.core.ai.inferAiProviderSlotVendor(
                        entry,
                        slot?.endpoint?.ifBlank { entry.endpoint } ?: entry.endpoint,
                        slot?.model.orEmpty(),
                    ),
                    size = 22.dp,
                )
            },
            options = AssistantProvider.entries.map { entry ->
                val slot = slots[entry]
                val suffix = when {
                    slot?.isActive == true && slot.isReady -> " · 当前"
                    slot?.isReady == true -> " · 已配置"
                    else -> ""
                }
                AppSegmentOption(entry, "${entry.displayName()}$suffix")
            },
            selectedValue = provider,
            enabled = !busy,
            onSelectionChange = onProviderChange,
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
                            AppText("恢复默认")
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
                placeholderText = provider.endpoint.ifBlank { "https://api.example.com/v1（支持仅填 Base URL）" },
                enabled = !busy,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            if (showPreviewLine) {
                AppText(
                    text = "实际请求地址：$normalizedPreview（末尾加 # 可保留原路径）",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.accent(),
                )
            }
            if (showLocalHttpHint) {
                AppText(
                    stringResource(R.string.settings_ai_assistant_local_http_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantModelSection(
    provider: AssistantProvider,
    endpoint: String,
    model: String,
    fetchedModels: List<String>,
    busy: Boolean,
    fetchingModels: Boolean,
    canFetchModels: Boolean,
    onModelChange: (String) -> Unit,
    onFetchModels: () -> Unit,
    onShowAllModels: () -> Unit,
) {
    val chips = remember(provider, fetchedModels) {
        (fetchedModels.ifEmpty { provider.recommendedModels }).distinct()
    }
    val visibleChips = remember(chips, model) {
        val current = model.trim()
        val head = chips.take(8)
        if (current.isNotEmpty() && current in chips && current !in head) {
            listOf(current) + head.take(7)
        } else {
            head
        }
    }
    AppPreferenceGroup {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    stringResource(R.string.settings_ai_assistant_model),
                    style = MaterialTheme.typography.titleSmall,
                )
                AppTextButton(
                    enabled = canFetchModels,
                    onClick = onFetchModels,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 40.dp),
                ) {
                    AppIcon(
                        rememberSettingsVector(R.drawable.ph_arrows_clockwise_24, R.drawable.ms_refresh_24),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    AppText(
                        stringResource(
                            if (fetchingModels) R.string.settings_ai_assistant_fetching_models
                            else R.string.settings_ai_assistant_fetch_models,
                        ),
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
            AppOutlinedTextField(
                value = model,
                onValueChange = onModelChange,
                placeholderText = provider.defaultModel.ifBlank { "model-id" },
                enabled = !busy,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (visibleChips.isNotEmpty()) {
                if (fetchedModels.isNotEmpty()) {
                    AppText(
                        text = "已拉取 ${fetchedModels.size} 个模型，点击芯片即可填入具体模型编号：",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    visibleChips.forEach { option ->
                        val chipSpec = rememberAiModelNativeSpec(
                            modelId = option,
                            provider = provider,
                            endpoint = endpoint,
                        )
                        AppFilterChip(
                            selected = model.trim() == option,
                            enabled = !busy,
                            onClick = { onModelChange(option) },
                            leadingIcon = {
                                AiProviderLogoBadge(vendor = chipSpec.vendor, size = 16.dp)
                            },
                            label = {
                                AppText(
                                    formatAiModelChipLabel(option, chipSpec),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                    if (fetchedModels.size > visibleChips.size) {
                        AppTextButton(
                            enabled = !busy,
                            onClick = onShowAllModels,
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) {
                            AppText(stringResource(R.string.settings_ai_assistant_more_models_fmt, fetchedModels.size))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantKeySection(
    apiKey: String,
    showApiKey: Boolean,
    keepKey: Boolean,
    savedHasKey: Boolean,
    isLocalLoopback: Boolean,
    configChanged: Boolean,
    busy: Boolean,
    onApiKeyChange: (String) -> Unit,
    onToggleVisible: () -> Unit,
    onPasteKey: () -> Unit,
) {
    AppPreferenceGroup {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    stringResource(R.string.settings_ai_assistant_api_key),
                    style = MaterialTheme.typography.titleSmall,
                )
                AppTextButton(
                    enabled = !busy,
                    onClick = onPasteKey,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 40.dp),
                ) {
                    AppText(stringResource(R.string.settings_ai_assistant_paste_key))
                }
            }
            AppOutlinedTextField(
                value = apiKey,
                onValueChange = onApiKeyChange,
                placeholderText = when {
                    isLocalLoopback -> "本地回环服务可留空（如 Ollama / llama.cpp）"
                    keepKey -> stringResource(R.string.settings_ai_assistant_api_key_hint)
                    else -> stringResource(R.string.settings_ai_assistant_api_key_placeholder)
                },
                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    if (apiKey.isNotEmpty()) {
                        AppIconButton(onClick = onToggleVisible, modifier = Modifier.size(48.dp)) {
                            AppIcon(
                                imageVector = if (showApiKey) {
                                    rememberSettingsVector(R.drawable.ph_eye_slash_24, R.drawable.ms_visibility_off_24)
                                } else {
                                    rememberSettingsVector(R.drawable.ph_eye_24, R.drawable.ms_visibility_24)
                                },
                                contentDescription = stringResource(
                                    if (showApiKey) R.string.settings_ai_assistant_hide_key
                                    else R.string.settings_ai_assistant_show_key,
                                ),
                            )
                        }
                    }
                },
                enabled = !busy,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (isLocalLoopback) {
                AppText(
                    "检测到本地回环地址：如服务未启用鉴权可直接留空，并直接拉取模型或保存。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            } else if (savedHasKey && !keepKey) {
                AppText(
                    stringResource(R.string.settings_ai_assistant_rekey),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            if (configChanged || (!savedHasKey && !isLocalLoopback)) {
                AppText(
                    stringResource(R.string.settings_ai_assistant_config_change),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
        }
    }
}

@Composable
private fun AssistantModelPickerDialog(
    provider: AssistantProvider,
    endpoint: String,
    models: List<String>,
    selectedModel: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(models, filter) {
        val q = filter.trim()
        if (q.isEmpty()) models else models.filter { it.contains(q, ignoreCase = true) }
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText("${stringResource(R.string.settings_ai_assistant_select_model)}（${models.size}）") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppOutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholderText = stringResource(R.string.settings_ai_assistant_filter_models),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                ) {
                    filtered.forEach { option ->
                        val spec = rememberAiModelNativeSpec(
                            modelId = option,
                            provider = provider,
                            endpoint = endpoint,
                        )
                        val nativeSummary = remember(spec) {
                            com.android.purebilibili.core.ai.formatAiModelNativeInlineSummary(
                                spec = spec,
                                includeOutput = true,
                                maxFeatureCount = 4,
                            )
                        }
                        val currentLabel = if (option == selectedModel) " · 当前已选" else ""
                        val subtitle = buildString {
                            append(spec.vendor.displayName)
                            if (nativeSummary.isNotEmpty()) append(" · ").append(nativeSummary)
                            append(currentLabel)
                        }
                        AppPreference(
                            title = option,
                            subtitle = subtitle,
                            leadingContent = {
                                AiProviderLogoBadge(vendor = spec.vendor, size = 22.dp)
                            },
                            onClick = { onSelect(option) },
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.settings_ai_action_dismiss))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantCustomPromptSection(
    savedPrompt: String,
    busy: Boolean,
    onSavePrompt: (String) -> Unit,
) {
    var draft by rememberSaveable(savedPrompt) { mutableStateOf(savedPrompt) }
    val dirty = draft.trim() != savedPrompt.trim()
    val presets = remember {
        listOf(
            "简明直接" to "回答直接给结论，少说客套话，优先用短列表表达。",
            "技术深度" to "偏技术与原理视角，给出准确术语、边界条件和可验证结论。",
            "轻松口语" to "用轻松自然的聊天语气回答，像懂数码的朋友一样交流。",
        )
    }
    AppPreferenceGroup {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText("自定义提示词（可选）", style = MaterialTheme.typography.titleSmall)
                AppText(
                    text = "${draft.length}/2000",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            AppText(
                text = "留空即默认自由对话模式；填写后会在对话与视频页 AI 提问中生效。",
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
            AppOutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(2000) },
                placeholderText = "例如：用简洁中文回答、先给结论再给步骤…",
                enabled = !busy,
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { (label, promptText) ->
                    AppFilterChip(
                        selected = draft.trim() == promptText,
                        enabled = !busy,
                        onClick = { draft = promptText },
                        label = { AppText(label) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (draft.isNotBlank() || savedPrompt.isNotBlank()) {
                    AppOutlinedButton(
                        enabled = !busy,
                        onClick = {
                            draft = ""
                            if (savedPrompt.isNotBlank()) onSavePrompt("")
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    ) {
                        AppText("清空")
                    }
                }
                AppButton(
                    enabled = !busy && dirty,
                    onClick = { onSavePrompt(draft) },
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                ) {
                    AppText("保存提示词")
                }
            }
        }
    }
}

private fun copyText(context: Context, text: String): Boolean {
    if (text.isBlank()) return false
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    clipboard.setPrimaryClip(ClipData.newPlainText("BiliPai AI", text))
    return true
}

private fun readClipboardText(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

private data class AssistantFormFeedback(
    @StringRes val messageRes: Int,
    val isSuccess: Boolean,
    val formatArg: Int? = null,
    val rawMessage: String? = null,
)

@Composable
internal fun AssistantProvider.displayName(): String = displayName(LocalContext.current)

internal fun AssistantProvider.displayName(context: Context): String = when (this) {
    AssistantProvider.DEEPSEEK -> "DeepSeek"
    AssistantProvider.OPEN_AI -> "OpenAI"
    AssistantProvider.CLAUDE -> "Claude (Anthropic)"
    AssistantProvider.GEMINI -> "Google Gemini"
    AssistantProvider.OPEN_ROUTER -> "OpenRouter"
    AssistantProvider.QWEN -> context.getString(R.string.settings_ai_assistant_qwen)
    AssistantProvider.ZHIPU -> context.getString(R.string.settings_ai_assistant_zhipu)
    AssistantProvider.KIMI -> "Kimi (Moonshot)"
    AssistantProvider.XAI -> "Grok (xAI)"
    AssistantProvider.SILICON_FLOW -> context.getString(R.string.settings_ai_assistant_siliconflow)
    AssistantProvider.CUSTOM -> context.getString(R.string.settings_ai_assistant_custom)
}
