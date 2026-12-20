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
    override val name get() = localizedString(R.string.settings_ai_assistant_title, "AI 设置助手")
    override val description get() = localizedString(R.string.settings_ai_assistant_description, "早期预览 · 在设置首页查找设置或向模型提问。")
    override val version = "1.0.0"
    override val capabilityManifest: com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
        get() = super<BuiltinPlugin>.capabilityManifest.copy(capabilities = setOf(PluginCapability.NETWORK))

    @Composable
    override fun SettingsContent(modifier: Modifier) {
        val app = LocalContext.current.applicationContext as Application
        val identity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
        androidx.compose.runtime.key(identity) {
            AssistantAccountForm(app, modifier)
        }
    }

    @Composable
    private fun AssistantAccountForm(app: Application, modifier: Modifier) {
        var config by remember(app) { mutableStateOf<SettingsAssistantModelConfig?>(null) }
        var failed by remember { mutableStateOf(false) }
        LaunchedEffect(app) {
            try {
                config = SettingsAssistantStore.configFlow(app).first()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                failed = true
            }
        }
        if (failed) AppText(stringResource(R.string.settings_ai_assistant_load_error), modifier = modifier)
        config?.let { AssistantModelForm(app, it, modifier) }
    }
}

@Composable
private fun AssistantModelForm(app: Application, initial: SettingsAssistantModelConfig, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val store = remember(initial.identity) { SettingsAssistantStore(initial.identity) }
    var saved by remember { mutableStateOf(initial) }
    var provider by rememberSaveable { mutableStateOf(AssistantProvider.forEndpoint(initial.endpoint)) }
    var endpoint by rememberSaveable { mutableStateOf(initial.endpoint) }
    var model by rememberSaveable { mutableStateOf(initial.model) }
    var apiKey by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var fetchingModels by remember { mutableStateOf(false) }
    var fetchedModels by remember(endpoint) { mutableStateOf<List<String>>(emptyList()) }
    var showAllModelsDialog by remember { mutableStateOf(false) }
    var confirmClearKey by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<AssistantFormFeedback?>(null) }

    val busy = saving || testing || fetchingModels
    val keepKey = saved.hasApiKey && endpoint.trim() == saved.endpoint
    val canFetchModels = !busy && endpoint.isNotBlank() && (keepKey || apiKey.isNotBlank())
    val canSubmit = canFetchModels && model.isNotBlank()
    val showLocalHttpHint = provider == AssistantProvider.CUSTOM && isLocalHttpEndpoint(endpoint)

    Column(modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AssistantProviderSection(
            provider = provider,
            endpoint = endpoint,
            busy = busy,
            showLocalHttpHint = showLocalHttpHint,
            onProviderChange = { selected ->
                if (provider != selected) {
                    provider = selected
                    val restore = selected == AssistantProvider.forEndpoint(saved.endpoint)
                    endpoint = if (restore) saved.endpoint else selected.endpoint
                    model = if (restore) saved.model else selected.defaultModel
                    apiKey = ""
                    showApiKey = false
                    feedback = null
                }
            },
            onEndpointChange = { next ->
                if (next.trim() != endpoint.trim()) {
                    apiKey = ""
                    showApiKey = false
                }
                endpoint = next
                feedback = null
            },
            onCopyEndpoint = {
                if (copyText(context, endpoint.trim())) {
                    feedback = AssistantFormFeedback(R.string.settings_ai_assistant_endpoint_copied, isSuccess = true)
                }
            },
        )

        AssistantModelSection(
            provider = provider,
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
                        val list = store.fetchModels(app, targetEndpoint, key)
                        fetchedModels = list
                        if (list.isEmpty()) {
                            feedback = AssistantFormFeedback(R.string.settings_ai_assistant_models_empty, isSuccess = false)
                        } else {
                            if (model.isBlank()) model = list.first()
                            feedback = AssistantFormFeedback(
                                messageRes = R.string.settings_ai_assistant_models_loaded_fmt,
                                isSuccess = true,
                                formatArg = list.size,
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

        AssistantKeySection(
            apiKey = apiKey,
            showApiKey = showApiKey,
            keepKey = keepKey,
            savedHasKey = saved.hasApiKey,
            configChanged = saved.hasApiKey && (!keepKey || saved.model != model.trim() || apiKey.isNotBlank()),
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

        feedback?.let {
            val text = if (it.formatArg != null) {
                stringResource(it.messageRes, it.formatArg)
            } else {
                stringResource(it.messageRes)
            }
            AppText(
                text = text,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = if (it.isSuccess) AppContentColors.accent() else AppContentColors.error(),
            )
        }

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
                    scope.launch {
                        try {
                            store.testConnection(app, targetEndpoint, targetModel, key)
                            feedback = AssistantFormFeedback(R.string.settings_ai_assistant_test_success, isSuccess = true)
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (error: Exception) {
                            feedback = AssistantFormFeedback(assistantErrorMessageRes(error), isSuccess = false)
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
                            saved = withContext(Dispatchers.IO) {
                                store.save(app, targetEndpoint, targetModel, key)
                            }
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
                    stringResource(R.string.settings_ai_assistant_save_config),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (saved.hasApiKey) {
            AppTextButton(
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                onClick = { confirmClearKey = true },
            ) {
                AppText(stringResource(R.string.settings_ai_assistant_clear_key), color = AppContentColors.error())
            }
        }
    }

    if (showAllModelsDialog && fetchedModels.isNotEmpty()) {
        AssistantModelPickerDialog(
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
        AppAlertDialog(
            onDismissRequest = { confirmClearKey = false },
            title = { AppText(stringResource(R.string.settings_ai_assistant_clear_key)) },
            text = { AppText(stringResource(R.string.settings_ai_assistant_clear_key_hint)) },
            confirmButton = {
                AppDialogAction(
                    tone = AppDialogActionTone.DESTRUCTIVE,
                    onClick = {
                        confirmClearKey = false
                        saving = true
                        feedback = null
                        scope.launch {
                            try {
                                saved = store.clearApiKey(app)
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
    endpoint: String,
    busy: Boolean,
    showLocalHttpHint: Boolean,
    onProviderChange: (AssistantProvider) -> Unit,
    onEndpointChange: (String) -> Unit,
    onCopyEndpoint: () -> Unit,
) {
    AppPreferenceGroup {
        SettingsSingleChoicePreference(
            title = stringResource(R.string.settings_ai_assistant_provider),
            subtitle = if (provider != AssistantProvider.CUSTOM) {
                stringResource(R.string.settings_ai_assistant_preset_subtitle)
            } else {
                stringResource(R.string.settings_ai_assistant_custom_subtitle)
            },
            options = AssistantProvider.entries.map { AppSegmentOption(it, it.displayName()) },
            selectedValue = provider,
            enabled = !busy,
            onSelectionChange = onProviderChange,
        )
        if (provider == AssistantProvider.CUSTOM) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    stringResource(R.string.settings_ai_assistant_endpoint),
                    style = MaterialTheme.typography.labelLarge,
                    color = AppContentColors.secondaryText(),
                )
                AppOutlinedTextField(
                    value = endpoint,
                    onValueChange = onEndpointChange,
                    placeholderText = "https://example.com/v1/chat/completions",
                    enabled = !busy,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                if (showLocalHttpHint) {
                    AppText(
                        stringResource(R.string.settings_ai_assistant_local_http_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        } else {
            AppPreference(
                title = stringResource(R.string.settings_ai_assistant_endpoint),
                subtitle = endpoint,
                trailingContent = {
                    AppIconButton(onClick = onCopyEndpoint, modifier = Modifier.size(48.dp)) {
                        AppIcon(
                            rememberSettingsVector(R.drawable.ph_copy_24, R.drawable.ms_content_copy_24),
                            stringResource(R.string.settings_ai_assistant_copy_endpoint),
                        )
                    }
                },
                onClick = onCopyEndpoint,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantModelSection(
    provider: AssistantProvider,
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
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    visibleChips.forEach { option ->
                        AppFilterChip(
                            selected = model.trim() == option,
                            enabled = !busy,
                            onClick = { onModelChange(option) },
                            label = { AppText(option, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                placeholderText = stringResource(
                    if (keepKey) R.string.settings_ai_assistant_api_key_hint
                    else R.string.settings_ai_assistant_api_key_placeholder,
                ),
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
            if (savedHasKey && !keepKey) {
                AppText(
                    stringResource(R.string.settings_ai_assistant_rekey),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            if (configChanged || !savedHasKey) {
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
        title = { AppText(stringResource(R.string.settings_ai_assistant_select_model)) },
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
                        AppPreference(
                            title = option,
                            subtitle = if (option == selectedModel) stringResource(R.string.settings_ai_assistant_current_model) else null,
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
)

@Composable
internal fun AssistantProvider.displayName(): String = when (this) {
    AssistantProvider.DEEPSEEK -> "DeepSeek"
    AssistantProvider.OPEN_AI -> "OpenAI"
    AssistantProvider.CLAUDE -> "Claude (Anthropic)"
    AssistantProvider.GEMINI -> "Google Gemini"
    AssistantProvider.OPEN_ROUTER -> "OpenRouter"
    AssistantProvider.QWEN -> stringResource(R.string.settings_ai_assistant_qwen)
    AssistantProvider.ZHIPU -> stringResource(R.string.settings_ai_assistant_zhipu)
    AssistantProvider.KIMI -> "Kimi (Moonshot)"
    AssistantProvider.XAI -> "Grok (xAI)"
    AssistantProvider.SILICON_FLOW -> stringResource(R.string.settings_ai_assistant_siliconflow)
    AssistantProvider.CUSTOM -> stringResource(R.string.settings_ai_assistant_custom)
}
