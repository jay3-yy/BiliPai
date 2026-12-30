package com.android.purebilibili.feature.settings

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiPendingImportBus
import com.android.purebilibili.core.ai.AiProviderProfile
import com.android.purebilibili.core.ai.AiProviderProfileSnapshot
import com.android.purebilibili.core.ai.AiSceneId
import com.android.purebilibili.core.ai.newAiProfileId
import com.android.purebilibili.core.ai.previewNormalizedAiEndpointForFormat
import com.android.purebilibili.core.ai.requiresApiKeyForEndpoint
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginInfo
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogActionTone
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.transition.SharedCardContainerHost
import com.android.purebilibili.core.ui.transition.sharedCardContainerBounds
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.plugin.sdk.PluginCapability
import kotlinx.coroutines.CancellationException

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
    override val description get() = "全面开放多服务商、多协议与模型导入配置（兼容 Magpie / CC Switch / JSON / TOML / 局域网模型）；支持分场景独立绑定与批量并发测速。"
    override val version = "2.1.0"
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
            mutableStateOf<Triple<SettingsAssistantModelConfig, List<AiProviderProfileSnapshot>, Map<AiSceneId, String>>?>(null)
        }
        var failed by remember { mutableStateOf(false) }
        LaunchedEffect(app) {
            try {
                SettingsAssistantStore.profilesWithBindingsFlow(app).collect { triple ->
                    loaded = triple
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
        loaded?.let { (active, profiles, sceneBindings) ->
            AssistantModelForm(
                app = app,
                saved = active,
                profiles = profiles,
                sceneBindings = sceneBindings,
                modifier = modifier,
                onOpenAssistantChat = onOpenAssistantChat,
            )
        }
    }
}

@Composable
internal fun AiModelSettingsHostScreen(
    onBack: () -> Unit,
    onOpenAssistantChat: (() -> Unit)? = null,
) {
    val app = LocalContext.current.applicationContext as Application
    val identity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    androidx.compose.runtime.key(identity) {
        AiModelSettingsAccountHost(
            app = app,
            onBack = onBack,
            onOpenAssistantChat = onOpenAssistantChat,
        )
    }
}

@Composable
private fun AiModelSettingsAccountHost(
    app: Application,
    onBack: () -> Unit,
    onOpenAssistantChat: (() -> Unit)?,
) {
    var loaded by remember(app) {
        mutableStateOf<Triple<SettingsAssistantModelConfig, List<AiProviderProfileSnapshot>, Map<AiSceneId, String>>?>(null)
    }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(app) {
        try {
            SettingsAssistantStore.profilesWithBindingsFlow(app).collect { triple ->
                loaded = triple
                failed = false
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            failed = true
        }
    }
    val bottomContentPadding = LocalBottomBarContentPadding.current
    val currentLoaded = loaded
    if (currentLoaded == null) {
        SettingsPageScaffold(
            title = SettingsAssistantPlugin.name,
            onBack = onBack,
            backContentDescription = stringResource(R.string.common_back),
            bottomContentPadding = bottomContentPadding + 16.dp,
            scrollHost = SettingsPageScrollHost.External,
        ) {
            AppText(
                text = if (failed) stringResource(R.string.settings_ai_assistant_load_error)
                else stringResource(R.string.w16a_calculating_dots),
                modifier = Modifier.padding(16.dp),
                color = AppContentColors.secondaryText(),
            )
        }
        return
    }

    val (saved, profiles, sceneBindings) = currentLoaded
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val store = remember(saved.identity) { SettingsAssistantStore(saved.identity) }
    val controller = remember(saved.identity) {
        val initial = profiles.firstOrNull { it.isActive }?.profile
            ?: profiles.firstOrNull()?.profile
            ?: AiProviderProfile(
                id = saved.activeProfileId.ifBlank { newAiProfileId() },
                name = saved.profileName.ifBlank { saved.provider.displayName(context) },
                provider = saved.provider,
                apiFormat = saved.apiFormat,
                endpoint = saved.endpoint,
                fallbackEndpoints = saved.fallbackEndpoints,
                model = saved.model,
                savedModels = saved.savedModels,
                customHeaders = saved.customHeaders,
                timeoutSeconds = saved.timeoutSeconds,
                customTemperature = saved.customTemperature,
                topP = saved.topP,
                maxOutputTokens = saved.maxOutputTokens,
                extraBodyJson = saved.extraBodyJson,
            )
        AiModelConfigFormController(app, context, scope, store, initial)
    }

    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }

    val openDetailRef = remember { arrayOfNulls<(AiSettingsSubDestination) -> Unit>(1) }
    val closeDetailRef = remember { arrayOfNulls<() -> Unit>(1) }
    val replaceDetailRef = remember { arrayOfNulls<(AiSettingsSubDestination) -> Unit>(1) }

    val incomingDeepLink by AiPendingImportBus.pendingRawImport.collectAsStateWithLifecycle()
    LaunchedEffect(incomingDeepLink) {
        val raw = AiPendingImportBus.consume() ?: return@LaunchedEffect
        closeDetailRef[0]?.invoke()
        if (!controller.tryOpenImportPreview(raw)) {
            controller.importInitialText = raw
            controller.importError = "未能从链接中解析出有效配置，请检查后重试。"
            controller.showImportDialog = true
        }
    }

    val normalizedPreview = remember(controller.endpoint, controller.apiFormat) {
        previewNormalizedAiEndpointForFormat(controller.endpoint, controller.apiFormat)
    }
    val effectiveEndpoint = normalizedPreview ?: controller.endpoint.trim()

    SharedCardContainerHost(
        saver = aiSettingsSubDestinationSaver,
        keyOf = { it.sourceKey },
        content = { openDetail, _ ->
            openDetailRef[0] = openDetail
            AiModelOverviewPage(
                app = app,
                context = context,
                saved = saved,
                profiles = profiles,
                sceneBindings = sceneBindings,
                controller = controller,
                bottomContentPadding = bottomContentPadding,
                onBack = onBack,
                onOpenAssistantChat = onOpenAssistantChat,
                onOpenPresetPicker = { sourceKey ->
                    openDetail(AiSettingsSubDestination(AiSettingsSubPage.PRESET_PICKER, sourceKey))
                },
                onOpenProfileEditor = { target ->
                    controller.loadProfile(target)
                    openDetail(
                        AiSettingsSubDestination(
                            page = AiSettingsSubPage.PROFILE_EDITOR,
                            sourceKey = aiProfileCardSharedKey(target.id),
                        ),
                    )
                },
                onDuplicateAndEdit = { snap ->
                    controller.duplicateProfile(snap)
                    openDetail(
                        AiSettingsSubDestination(
                            page = AiSettingsSubPage.PROFILE_EDITOR,
                            sourceKey = aiProfileCardSharedKey(snap.id),
                        ),
                    )
                },
            )
        },
        destination = { target, closeDetail, replaceDetail, _, destinationModifier ->
            closeDetailRef[0] = closeDetail
            replaceDetailRef[0] = replaceDetail
            when (target.page) {
                AiSettingsSubPage.PRESET_PICKER -> AiPresetPickerPage(
                    bottomContentPadding = bottomContentPadding,
                    onBack = closeDetail,
                    onSelectPreset = { preset ->
                        controller.applyPreset(preset)
                        replaceDetail(
                            AiSettingsSubDestination(
                                page = AiSettingsSubPage.PROFILE_EDITOR,
                                sourceKey = target.sourceKey,
                                cameFromPresetPicker = true,
                            ),
                        )
                    },
                    onCreateBlankCustom = {
                        controller.createBlankCustom()
                        replaceDetail(
                            AiSettingsSubDestination(
                                page = AiSettingsSubPage.PROFILE_EDITOR,
                                sourceKey = target.sourceKey,
                                cameFromPresetPicker = true,
                            ),
                        )
                    },
                    onOpenImport = {
                        val clip = readClipboardText(context).orEmpty().trim()
                        if (clip.isEmpty() || !controller.tryOpenImportPreview(clip)) {
                            controller.importInitialText = clip
                            controller.importError = null
                            controller.showImportDialog = true
                        }
                    },
                    modifier = destinationModifier,
                )

                AiSettingsSubPage.PROFILE_EDITOR, AiSettingsSubPage.OVERVIEW -> {
                    val backFromEditor: () -> Unit = {
                        if (target.cameFromPresetPicker) {
                            replaceDetail(
                                AiSettingsSubDestination(
                                    page = AiSettingsSubPage.PRESET_PICKER,
                                    sourceKey = target.sourceKey,
                                ),
                            )
                        } else {
                            controller.feedback = null
                            closeDetail()
                        }
                    }
                    BackHandler(enabled = target.cameFromPresetPicker) {
                        backFromEditor()
                    }
                    AiProfileEditorPage(
                        context = context,
                        saved = saved,
                        profiles = profiles,
                        controller = controller,
                        bottomContentPadding = bottomContentPadding,
                        onBack = backFromEditor,
                        onOpenPresetPicker = {
                            replaceDetail(
                                AiSettingsSubDestination(
                                    page = AiSettingsSubPage.PRESET_PICKER,
                                    sourceKey = target.sourceKey,
                                ),
                            )
                        },
                        onSavedAndDone = closeDetail,
                        onCopyEndpoint = { ep ->
                            if (copyText(context, ep)) {
                                controller.feedback = AssistantFormFeedback(
                                    R.string.settings_ai_assistant_endpoint_copied,
                                    isSuccess = true,
                                )
                            }
                        },
                        onReadClipboard = { readClipboardText(context).orEmpty() },
                        modifier = destinationModifier,
                    )
                }
            }
        },
    )

    AssistantModelFormDialogs(
        app = app,
        context = context,
        store = store,
        saved = saved,
        profiles = profiles,
        effectiveEndpoint = effectiveEndpoint,
        controller = controller,
        onPrefillOpenEditor = {
            val dest = AiSettingsSubDestination(
                page = AiSettingsSubPage.PROFILE_EDITOR,
                sourceKey = AI_SETTINGS_SHARED_KEY_BOTTOM_ADD,
            )
            openDetailRef[0]?.invoke(dest) ?: replaceDetailRef[0]?.invoke(dest)
        },
        onImportCompleted = { closeDetailRef[0]?.invoke() },
    )
}

@Composable
private fun AiModelOverviewPage(
    app: Application,
    context: Context,
    saved: SettingsAssistantModelConfig,
    profiles: List<AiProviderProfileSnapshot>,
    sceneBindings: Map<AiSceneId, String>,
    controller: AiModelConfigFormController,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onOpenAssistantChat: (() -> Unit)?,
    onOpenPresetPicker: (String) -> Unit,
    onOpenProfileEditor: (AiProviderProfile) -> Unit,
    onDuplicateAndEdit: (AiProviderProfileSnapshot) -> Unit,
) {
    SettingsPageScaffold(
        title = SettingsAssistantPlugin.name,
        onBack = onBack,
        backContentDescription = stringResource(R.string.plug_back_to_plugins),
        bottomContentPadding = bottomContentPadding + 16.dp,
        scrollHost = SettingsPageScrollHost.LazyColumn,
        actions = {
            AppIconButton(
                enabled = !controller.busy,
                onClick = { onOpenPresetPicker(AI_SETTINGS_SHARED_KEY_TOP_ADD) },
                modifier = sharedCardContainerBounds(
                    modifier = Modifier.size(48.dp),
                    key = AI_SETTINGS_SHARED_KEY_TOP_ADD,
                ),
            ) {
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_plus_24, R.drawable.ms_add_24),
                    contentDescription = "新建服务商配置",
                )
            }
        },
        lazyListContent = {
            item(key = "overview_body", contentType = "overview_body") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (onOpenAssistantChat != null) {
                        AppPreferenceGroup {
                            val activeLabel = saved.profileName.ifBlank { saved.provider.displayName() }
                            AppPreference(
                                title = if (saved.isReady) "打开 BiliPai AI 对话" else "BiliPai AI（尚未配置模型）",
                                subtitle = if (saved.isReady) {
                                    "全局默认：$activeLabel（${saved.apiFormat.shortLabel}）· ${saved.model}。不限话题自由发挥，支持分场景独立绑定与视频页伴读。"
                                } else {
                                    "点击下方「导入」或「+ 新建」配置自己的模型（支持 Magpie / CC Switch / JSON / TOML / 局域网模型）。"
                                },
                                onClick = onOpenAssistantChat,
                            )
                        }
                    }

                    controller.feedback?.let { fb ->
                        val text = when {
                            !fb.rawMessage.isNullOrBlank() -> fb.rawMessage
                            fb.formatArg != null -> stringResource(fb.messageRes, fb.formatArg)
                            else -> stringResource(fb.messageRes)
                        }
                        AppText(
                            text = text,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (fb.isSuccess) AppContentColors.accent() else AppContentColors.error(),
                        )
                    }

                    AiProfileSwitchboardSection(
                        profiles = profiles,
                        sceneBindings = sceneBindings,
                        editingProfileId = "",
                        latencyByProfileId = controller.latencyByProfileId,
                        sortMode = controller.sortMode,
                        batchTesting = controller.batchTesting,
                        batchTestDone = controller.batchTestDone,
                        batchTestTotal = controller.batchTestTotal,
                        busy = controller.busy,
                        onSortModeChange = { controller.sortMode = it },
                        onBatchTestToggle = { controller.toggleBatchSpeedTest(profiles) },
                        onQuickSwitch = controller::quickSwitch,
                        onTestProfile = controller::testSingleProfile,
                        onEditProfile = { snap -> onOpenProfileEditor(snap.profile) },
                        onMoveProfile = controller::moveProfile,
                        onDuplicateProfile = onDuplicateAndEdit,
                        onExportProfile = { controller.exportTargets = listOf(it) },
                        onDeleteProfile = { controller.deleteTarget = it },
                        onOpenImport = {
                            val clip = readClipboardText(context).orEmpty().trim()
                            if (clip.isEmpty() || !controller.tryOpenImportPreview(clip)) {
                                controller.importInitialText = clip
                                controller.importError = null
                                controller.showImportDialog = true
                            }
                        },
                        onOpenPresetPicker = { onOpenPresetPicker(AI_SETTINGS_SHARED_KEY_BOTTOM_ADD) },
                        onExportAll = { if (profiles.isNotEmpty()) controller.exportTargets = profiles },
                    )

                    AiSceneBindingsSection(
                        globalActive = saved,
                        profiles = profiles,
                        sceneBindings = sceneBindings,
                        busy = controller.busy,
                        onBindScene = controller::bindScene,
                    )

                    AssistantModelCapabilitiesSection(
                        model = saved.model,
                        endpoint = saved.endpoint,
                        reasoningEffort = saved.reasoningEffort,
                        temperaturePreset = saved.temperaturePreset,
                        busy = controller.busy,
                        provider = saved.provider,
                        onChangePrefs = controller::updateGenerationPrefs,
                    )

                    AssistantSkillsManagerSection(
                        app = app,
                        identity = saved.identity,
                        busy = controller.busy,
                        onFeedback = { msg, ok ->
                            controller.feedback = AssistantFormFeedback(messageRes = 0, isSuccess = ok, rawMessage = msg)
                        },
                    )

                    AssistantCustomPromptSection(
                        savedPrompt = saved.customSystemPrompt,
                        busy = controller.busy,
                        onSavePrompt = controller::saveCustomPrompt,
                    )
                }
            }
        },
    )
}

@Composable
private fun AssistantModelForm(
    app: Application,
    saved: SettingsAssistantModelConfig,
    profiles: List<AiProviderProfileSnapshot>,
    sceneBindings: Map<AiSceneId, String>,
    modifier: Modifier,
    onOpenAssistantChat: (() -> Unit)? = null,
) {
    // 兼容旧嵌入式调用方：渲染精简入口
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val store = remember(saved.identity) { SettingsAssistantStore(saved.identity) }
    val controller = remember(saved.identity) {
        val initial = profiles.firstOrNull { it.isActive }?.profile
            ?: profiles.firstOrNull()?.profile
            ?: AiProviderProfile(
                id = saved.activeProfileId.ifBlank { newAiProfileId() },
                name = saved.profileName.ifBlank { saved.provider.displayName(context) },
                provider = saved.provider,
                apiFormat = saved.apiFormat,
                endpoint = saved.endpoint,
                model = saved.model,
            )
        AiModelConfigFormController(app, context, scope, store, initial)
    }
    DisposableEffect(controller) { onDispose { controller.dispose() } }
    Column(modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (onOpenAssistantChat != null) {
            AppPreferenceGroup {
                AppPreference(
                    title = if (saved.isReady) "打开 BiliPai AI 对话" else "BiliPai AI（尚未配置模型）",
                    subtitle = saved.model,
                    onClick = onOpenAssistantChat,
                )
            }
        }
    }
}

@Composable
internal fun AssistantFormActionFooter(
    feedback: AssistantFormFeedback?,
    canSubmit: Boolean,
    testing: Boolean,
    busy: Boolean,
    hasExistingSnapshot: Boolean,
    canSaveAsNew: Boolean,
    slotHasKey: Boolean,
    onTest: () -> Unit,
    onSave: () -> Unit,
    onSaveAsNew: () -> Unit,
    onRequestClearKey: () -> Unit,
) {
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppOutlinedButton(
            enabled = canSubmit,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            onClick = onTest,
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
            onClick = onSave,
        ) {
            AppText(
                stringResource(R.string.settings_ai_assistant_save_config),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (hasExistingSnapshot) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppOutlinedButton(
                enabled = canSaveAsNew,
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                onClick = onSaveAsNew,
            ) {
                AppText("另存为新配置", maxLines = 1)
            }
            if (slotHasKey) {
                AppTextButton(
                    enabled = !busy,
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    onClick = onRequestClearKey,
                ) {
                    AppText(stringResource(R.string.settings_ai_assistant_clear_key), color = AppContentColors.error())
                }
            }
        }
    }
}

@Composable
private fun AssistantModelFormDialogs(
    app: Application,
    context: Context,
    store: SettingsAssistantStore,
    saved: SettingsAssistantModelConfig,
    profiles: List<AiProviderProfileSnapshot>,
    effectiveEndpoint: String,
    controller: AiModelConfigFormController,
    onPrefillOpenEditor: () -> Unit = {},
    onImportCompleted: () -> Unit = {},
) {
    if (controller.showImportDialog) {
        AiUniversalImportDialog(
            initialText = controller.importInitialText,
            errorText = controller.importError,
            onReadClipboard = { readClipboardText(context).orEmpty().trim() },
            onDismiss = {
                controller.showImportDialog = false
                controller.importError = null
            },
            onParse = { raw ->
                if (!controller.tryOpenImportPreview(raw)) {
                    controller.importError = "未识别到有效的 Magpie / CC Switch 链接、JSON、TOML、.env 或接口地址与 API Key。"
                }
            },
        )
    }

    controller.pendingImportBatch?.let { batch ->
        AiBatchImportConfirmDialog(
            batch = batch,
            onDismiss = { controller.pendingImportBatch = null },
            onFillSingleIntoForm = { item ->
                controller.fillImportedCandidate(item)
                onPrefillOpenEditor()
            },
            onConfirmImport = { selected, activateFirst ->
                controller.confirmImportBatch(selected, activateFirst)
                onImportCompleted()
            },
        )
    }

    controller.exportTargets?.let { targets ->
        AiExportConfigDialog(
            targetProfiles = targets,
            onReadKeyForProfile = { id -> store.readProfileApiKeyForExport(app, id) },
            onCopyResult = { exported ->
                if (copyText(context, exported)) {
                    controller.feedback = AssistantFormFeedback(0, true, rawMessage = "已复制导出配置到剪贴板")
                }
            },
            onDismiss = { controller.exportTargets = null },
        )
    }

    controller.deleteTarget?.let { target ->
        AppAlertDialog(
            onDismissRequest = { controller.deleteTarget = null },
            title = { AppText("删除配置「${target.displayName}」？") },
            text = {
                AppText(
                    if (target.isActive) {
                        "将永久删除该配置及其加密保存的 API Key，若存在其他可用配置将自动回退，否则清空当前启用状态。"
                    } else {
                        "将永久删除该配置及其加密保存的 API Key，不影响当前正在使用的其他配置。"
                    }
                )
            },
            confirmButton = {
                AppDialogAction(
                    tone = AppDialogActionTone.DESTRUCTIVE,
                    onClick = { controller.deleteProfileConfirmed(target, profiles) },
                ) { AppText("删除") }
            },
            dismissButton = {
                AppDialogAction(onClick = { controller.deleteTarget = null }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    if (controller.showAllModelsDialog && controller.fetchedModels.isNotEmpty()) {
        AssistantModelPickerDialog(
            provider = controller.provider,
            endpoint = effectiveEndpoint,
            models = controller.fetchedModels,
            selectedModel = controller.model.trim(),
            savedModels = controller.savedModels,
            onDismiss = { controller.showAllModelsDialog = false },
            onSelect = { chosen ->
                controller.model = chosen
                if (chosen !in controller.savedModels) {
                    controller.savedModels = (listOf(chosen) + controller.savedModels).distinct()
                }
                controller.feedback = null
                controller.showAllModelsDialog = false
            },
            onTogglePin = controller::togglePinModel,
        )
    }

    if (controller.confirmClearKey) {
        val sceneSummary = controller.affectedScenesForClear.joinToString("、") { it.displayName }
        AppAlertDialog(
            onDismissRequest = { controller.confirmClearKey = false },
            title = { AppText(stringResource(R.string.settings_ai_assistant_clear_key)) },
            text = {
                val baseHint = stringResource(R.string.settings_ai_assistant_clear_key_hint)
                val fullHint = when {
                    controller.editingProfileId != saved.activeProfileId ->
                        "仅清除当前编辑配置已保存的密钥，不影响正在使用的其他配置。"
                    controller.affectedScenesForClear.size > 1 ->
                        "$baseHint\n\n将同时影响已授权场景：$sceneSummary，并立即取消正在进行的请求。"
                    else -> "$baseHint\n\n将取消正在进行的请求。"
                }
                AppText(fullHint)
            },
            confirmButton = {
                AppDialogAction(
                    tone = AppDialogActionTone.DESTRUCTIVE,
                    onClick = controller::clearKeyConfirmed,
                ) { AppText(stringResource(R.string.common_clear)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { controller.confirmClearKey = false }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AssistantModelSection(
    provider: AssistantProvider,
    endpoint: String,
    model: String,
    savedModels: List<String>,
    fetchedModels: List<String>,
    busy: Boolean,
    fetchingModels: Boolean,
    canFetchModels: Boolean,
    onModelChange: (String) -> Unit,
    onPinCurrentModel: () -> Unit,
    onRemoveSavedModel: (String) -> Unit,
    onFetchModels: () -> Unit,
    onShowAllModels: () -> Unit,
) {
    val chips = remember(provider, savedModels, fetchedModels) {
        (savedModels + fetchedModels + provider.recommendedModels)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    val visibleChips = remember(chips, model) {
        val current = model.trim()
        val head = chips.take(10)
        if (current.isNotEmpty() && current in chips && current !in head) {
            listOf(current) + head.take(9)
        } else {
            head
        }
    }
    val canPinCurrent = model.trim().isNotEmpty() && model.trim() !in savedModels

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
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canPinCurrent) {
                        AppTextButton(
                            enabled = !busy,
                            onClick = onPinCurrentModel,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 38.dp),
                        ) {
                            AppText("+ 收藏模型")
                        }
                    }
                    AppTextButton(
                        enabled = canFetchModels,
                        onClick = onFetchModels,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 38.dp),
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
            }
            AppOutlinedTextField(
                value = model,
                onValueChange = onModelChange,
                placeholderText = provider.defaultModel.ifBlank { "自由输入任意模型 ID，如 claude-sonnet-4-5 / gpt-5 / qwen3:14b" },
                enabled = !busy,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (visibleChips.isNotEmpty()) {
                val hint = when {
                    fetchedModels.isNotEmpty() -> "已拉取 ${fetchedModels.size} 个远端模型，点选即可切换："
                    savedModels.isNotEmpty() -> "已保存模型与推荐模型（对话页可一键快切）："
                    else -> "推荐模型（也可自由输入任意模型编号）："
                }
                AppText(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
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
                        val isSavedPin = option in savedModels && option != model.trim()
                        AppFilterChip(
                            selected = model.trim() == option,
                            enabled = !busy,
                            onClick = { onModelChange(option) },
                            leadingIcon = {
                                AiProviderLogoBadge(vendor = chipSpec.vendor, size = 16.dp)
                            },
                            trailingIcon = if (isSavedPin) {
                                {
                                    AppIconButton(
                                        onClick = { onRemoveSavedModel(option) },
                                        modifier = Modifier.size(18.dp),
                                    ) {
                                        AppIcon(
                                            rememberSettingsVector(R.drawable.ph_x_24, R.drawable.ms_close_24),
                                            contentDescription = "移除模型 $option",
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            } else null,
                            label = {
                                AppText(
                                    formatAiModelChipLabel(option, chipSpec),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                    if (fetchedModels.isNotEmpty()) {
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
internal fun AssistantKeySection(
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
                    isLocalLoopback -> "本地 / 局域网服务可留空（如 Ollama / LM Studio / Magpie）"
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
                    "检测到本机或局域网地址：如服务未启用鉴权可直接留空，直接拉取模型或保存。",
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
    savedModels: List<String>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onTogglePin: (String) -> Unit,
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
                    modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp).verticalScroll(rememberScrollState()),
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
                        val pinned = option in savedModels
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
                            trailingContent = {
                                AppTextButton(
                                    onClick = { onTogglePin(option) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    AppText(if (pinned) "已收藏" else "收藏")
                                }
                            },
                            showChevron = false,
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

internal data class AssistantFormFeedback(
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
