package com.android.purebilibili.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiImageAttachment
import com.android.purebilibili.core.ai.AiProviderSlotSnapshot
import com.android.purebilibili.core.ai.AiReasoningEffort
import com.android.purebilibili.core.ai.AiSkill
import com.android.purebilibili.core.ai.ClipboardImageHint
import com.android.purebilibili.core.ai.formatAiModelNativeInlineSummary
import com.android.purebilibili.core.ai.inferAiModelVendor
import com.android.purebilibili.core.ai.inferAiProviderSlotVendor
import com.android.purebilibili.core.ai.peekClipboardImageHint
import com.android.purebilibili.core.ai.readClipboardImageUri
import com.android.purebilibili.core.ai.resolveAiReasoningControlProfile
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogActionTone
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppContentCard
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.foldable.rememberFoldableUnfoldEffectSupported
import com.android.purebilibili.core.ui.rememberAppSettingsIcon
import com.android.purebilibili.core.ui.rememberAppSparklesIcon
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.feature.settings.screen.rememberSettingsSearchResults
import com.android.purebilibili.feature.settings.ui.LocalSettingsTopContentPadding
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.navigation3.BiliPaiNavKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun settingsAssistantIcon() = rememberSettingsVector(R.drawable.ph_sparkle_24) { rememberAppSparklesIcon() }

@Composable
private fun assistantEnabled(): Boolean? {
    val plugins by PluginManager.pluginsFlow.collectAsStateWithLifecycle()
    return settingsAssistantEnabled(plugins)
}

@Composable
internal fun SettingsAssistantAction() {
    val push = LocalSettingsSectionPush.current ?: return
    val target = BiliPaiNavKey.SettingsAssistant
    if (assistantEnabled() != true || LocalSettingsContainerOwner.current == target) return
    SettingsNavigationContainerOrigin(target = target, shape = CircleShape, onClick = { push(target) }) { source, open ->
        AppIconButton(onClick = open, modifier = source.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
            AppIcon(settingsAssistantIcon(), stringResource(R.string.settings_ai_assistant_label))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsAssistantScreen(
    settings: SettingsViewModel,
    onBack: () -> Unit,
    onNavigate: (BiliPaiNavKey) -> Unit,
    onNavigateToVideo: AssistantVideoNavigation? = null,
    privacyLocked: Boolean = false,
    onRequestPrivacyUnlock: ((onUnlocked: () -> Unit) -> Unit)? = null,
) {
    val enabled = assistantEnabled()
    val assistant = if (enabled == true) viewModel<SettingsAssistantViewModel>() else null
    LaunchedEffect(assistant, privacyLocked) {
        assistant?.updatePrivacyLocked(privacyLocked)
        assistant?.consumePendingEntryRequest()
    }
    val state = assistant?.state?.collectAsStateWithLifecycle()?.value
    var confirmNewChat by remember(state?.generation, state?.config, enabled) { mutableStateOf(false) }
    var showCatalog by rememberSaveable { mutableStateOf(false) }
    var showModelSwitcher by rememberSaveable { mutableStateOf(false) }
    var showSkillPicker by rememberSaveable { mutableStateOf(false) }
    var showReasoningPicker by rememberSaveable { mutableStateOf(false) }
    var showHistorySheet by rememberSaveable { mutableStateOf(false) }
    var showPersonalContextPicker by rememberSaveable { mutableStateOf(false) }
    var personalContextPickerInitialSource by rememberSaveable { mutableStateOf<PersonalContextSource?>(null) }
    var showPersonalContextPreview by rememberSaveable { mutableStateOf(false) }
    var regenerateTargetTurnId by rememberSaveable { mutableStateOf<Long?>(null) }
    var previewImageIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    val configTarget = BiliPaiNavKey.BuiltinPluginSettings(BuiltinPluginIds.SETTINGS_ASSISTANT)
    val foldable = rememberFoldableUnfoldEffectSupported(adaptiveInfo = LocalAppWindowAdaptiveInfo.current)
    val settingsState by settings.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    SettingsPageScaffold(
        title = "BiliPai AI",
        onBack = onBack,
        backContentDescription = stringResource(R.string.common_back),
        bottomContentPadding = 0.dp,
        scrollHost = SettingsPageScrollHost.External,
        actions = {
            if (state != null && state.turns.isNotEmpty()) {
                AppIconButton(
                    onClick = {
                        if (state.generating) confirmNewChat = true
                        else assistant?.newChat()
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    AppIcon(
                        rememberSettingsVector(R.drawable.ph_plus_24, R.drawable.ms_add_24),
                        stringResource(R.string.settings_ai_assistant_new_chat),
                    )
                }
            } else {
                AppIconButton(onClick = { showCatalog = true }, modifier = Modifier.size(48.dp)) {
                    AppIcon(
                        rememberSettingsVector(R.drawable.ph_book_open_24, R.drawable.ms_list_alt_24),
                        stringResource(R.string.settings_ai_catalog_title),
                    )
                }
            }
            if (state != null) {
                SettingsNavigationContainerOrigin(
                    target = configTarget, shape = CircleShape, onClick = { onNavigate(configTarget) },
                ) { source, open ->
                    AppIconButton(onClick = open, modifier = source.size(48.dp)) {
                        AppIcon(
                            rememberSettingsVector(R.drawable.ph_gear_24) { rememberAppSettingsIcon() },
                            stringResource(R.string.settings_ai_assistant_configure),
                        )
                    }
                }
            }
        },
    ) {
        val inset = Modifier.padding(top = LocalSettingsTopContentPadding.current)
        if (state != null && assistant != null) {
            AssistantChat(
                state = state,
                settingsState = settingsState,
                modifier = inset,
                onEdit = assistant::edit,
                onStop = assistant::stop,
                onAsk = { question, results ->
                    assistant.ask(question, results, results.toContextEntries(settingsState), settingsState)
                },
                onAskPrompt = { question, results ->
                    assistant.askPrompt(question, results, results.toContextEntries(settingsState), settingsState)
                },
                onRetry = { turn, results, entries ->
                    assistant.retry(turn.id, results, entries, settingsState)
                },
                onRegenerate = { turn, results, entries ->
                    assistant.regenerate(turn.id, results, entries, settingsState)
                },
                onOpenRegenerateModelSheet = { turn ->
                    regenerateTargetTurnId = turn.id
                },
                onPreviewNativeSetting = { settingId, targetRaw, turnId ->
                    assistant.requestNativeSettingPreview(settingId, targetRaw, turnId)
                },
                onOpenProposedPlan = { turnId, plan ->
                    assistant.openProposedPlanPreview(turnId, plan)
                },
                onOpenOrganizationPlan = { turnId, plan ->
                    assistant.openOrganizationPlanPreview(turnId, plan)
                },
                onTogglePinnedSkill = assistant::togglePinnedSkill,
                onOpenSkillPicker = { showSkillPicker = true },
                onOpenPersonalContextPicker = {
                    personalContextPickerInitialSource = null
                    showPersonalContextPicker = true
                },
                onOpenPersonalContextShortcut = { source, prompt ->
                    val loggedIn = com.android.purebilibili.core.store.TokenManager.accountIdentity.value.mid?.let { it > 0L } == true
                    if (source == PersonalContextSource.DYNAMIC_DIGEST &&
                        loggedIn && !state.privacyLocked && state.config?.isReady == true && !state.generating
                    ) {
                        assistant.edit(prompt)
                        assistant.attachPersonalContext(
                            source = PersonalContextSource.DYNAMIC_DIGEST,
                            granularity = PersonalContextGranularity.SCOPED_SAMPLE,
                            onAttached = { showPersonalContextPreview = true },
                        )
                    } else {
                        personalContextPickerInitialSource = source
                        showPersonalContextPicker = true
                    }
                },
                onOpenPersonalContextPreview = { showPersonalContextPreview = true },
                onClearPersonalContext = assistant::clearPersonalContext,
                onToggleEphemeralSession = assistant::toggleEphemeralSession,
                onApprovePersonalContextAuth = { turnId, granularity, previewFirst ->
                    assistant.approvePersonalContextAuthRequest(
                        turnId = turnId,
                        granularity = granularity,
                        previewBeforeSend = previewFirst,
                        settingsState = settingsState,
                        onOpenPreview = { showPersonalContextPreview = true },
                    )
                },
                onCancelPersonalContextAuth = assistant::cancelPersonalContextAuthRequest,
                onOpenReasoningPicker = { showReasoningPicker = true },
                onOpenHistorySheet = { showHistorySheet = true },
                onAttachImageUri = assistant::attachImageFromUri,
                onRemoveAttachedImage = assistant::removeAttachedImage,
                onPreviewAttachedImage = { idx -> previewImageIndex = idx },
                onUndoPlan = assistant::undoLastChangePlan,
                onDismissPlanFeedback = assistant::dismissPlanFeedback,
                onOpenModelSwitcher = {
                    if (state.configuredSlots.isNotEmpty() || state.config?.isReady == true) showModelSwitcher = true
                    else onNavigate(configTarget)
                },
                onOpenCatalog = { showCatalog = true },
                onConfigure = { onNavigate(configTarget) },
                onNavigate = onNavigate,
                onNavigateToVideo = onNavigateToVideo,
            )
        } else if (enabled == false) {
            Box(inset) {
                AppPreference(
                    title = stringResource(R.string.settings_ai_assistant_disabled),
                    subtitle = stringResource(R.string.plugins_center_title),
                    onClick = { onNavigate(BiliPaiNavKey.PluginsSettings()) },
                )
            }
        } else {
            AppText(stringResource(R.string.w16a_calculating_dots), modifier = inset.padding(20.dp))
        }
    }
    if (confirmNewChat && assistant != null && !state?.turns.isNullOrEmpty()) {
        AssistantResetDialog(
            onDismiss = { confirmNewChat = false },
            onConfirm = { confirmNewChat = false; assistant.newChat() },
        )
    }
    if (showModelSwitcher && assistant != null && state != null) {
        AssistantProviderQuickSwitchSheet(
            config = state.config,
            slots = state.configuredSlots,
            turns = state.turns,
            draft = state.draft,
            fetchedModels = state.config?.let { state.fetchedModelsByProvider[it.provider] }.orEmpty(),
            fetchingModels = state.fetchingModels,
            busy = state.generating || state.switchingProvider,
            onDismiss = { showModelSwitcher = false },
            onSwitchModel = { modelId ->
                showModelSwitcher = false
                assistant.switchModel(modelId)
            },
            onFetchModels = assistant::fetchModelsForCurrentProvider,
            onSwitchProvider = { provider ->
                showModelSwitcher = false
                assistant.switchProvider(provider)
            },
            onOpenCatalog = {
                showModelSwitcher = false
                showCatalog = true
            },
            onOpenFullConfig = {
                showModelSwitcher = false
                onNavigate(configTarget)
            },
        )
    }
    if (showHistorySheet && assistant != null && state != null) {
        AssistantHistorySheet(
            sessions = state.sessions,
            activeSessionId = state.activeSessionId,
            busy = state.generating,
            onDismiss = { showHistorySheet = false },
            onStartNewChat = {
                showHistorySheet = false
                assistant.newChat()
            },
            onOpenSession = { sessionId ->
                showHistorySheet = false
                assistant.openSession(sessionId)
            },
            onRenameSession = assistant::renameSession,
            onTogglePinSession = assistant::togglePinSession,
            onDeleteSession = assistant::deleteSession,
        )
    }
    val regenerateTurn = regenerateTargetTurnId?.let { id -> state?.turns?.firstOrNull { it.id == id } }
    if (regenerateTurn != null && assistant != null && state?.config != null) {
        val activeConfig = state.config
        AssistantRegenerateModelSheet(
            config = activeConfig,
            slots = state.configuredSlots,
            fetchedModels = state.fetchedModelsByProvider[activeConfig.provider].orEmpty(),
            busy = state.generating || state.switchingProvider,
            onDismiss = { regenerateTargetTurnId = null },
            onRegenerateWithModel = { targetModel ->
                regenerateTargetTurnId = null
                scope.launch {
                    val matched = withContext(Dispatchers.Default) {
                        resolveSettingsSearchResults(regenerateTurn.question, 6, foldable)
                            .filterNot { it.settingId == SETTINGS_ASSISTANT_SETTING_ID }
                    }
                    assistant.regenerate(
                        turnId = regenerateTurn.id,
                        results = matched,
                        entries = matched.toContextEntries(settingsState),
                        settingsState = settingsState,
                        overrideModel = targetModel,
                    )
                }
            },
            onRegenerateWithProvider = { targetProvider ->
                regenerateTargetTurnId = null
                scope.launch {
                    val matched = withContext(Dispatchers.Default) {
                        resolveSettingsSearchResults(regenerateTurn.question, 6, foldable)
                            .filterNot { it.settingId == SETTINGS_ASSISTANT_SETTING_ID }
                    }
                    assistant.regenerate(
                        turnId = regenerateTurn.id,
                        results = matched,
                        entries = matched.toContextEntries(settingsState),
                        settingsState = settingsState,
                        overrideProvider = targetProvider,
                    )
                }
            },
        )
    }
    val previewIdx = previewImageIndex
    val previewAttachment = previewIdx?.let { state?.attachedImages?.getOrNull(it) }
    if (previewIdx != null && previewAttachment != null && assistant != null && state != null) {
        AssistantImagePreviewDialog(
            attachment = previewAttachment,
            index = previewIdx,
            canRemove = !state.generating,
            onDismiss = { previewImageIndex = null },
            onRemove = { assistant.removeAttachedImage(previewIdx) },
        )
    }
    if (showSkillPicker && assistant != null && state != null) {
        AssistantSkillPickerSheet(
            skills = state.skills.filter { it.enabled },
            pinnedSkillId = state.pinnedSkillId,
            busy = state.generating,
            onDismiss = { showSkillPicker = false },
            onSelectSkill = { skillId ->
                assistant.togglePinnedSkill(skillId)
                showSkillPicker = false
            },
        )
    }
    if (showPersonalContextPicker && assistant != null && state != null) {
        val loggedIn = com.android.purebilibili.core.store.TokenManager.accountIdentity.value.mid?.let { it > 0L } == true
        AssistantPersonalContextPickerSheet(
            endpoint = state.config?.endpoint.orEmpty(),
            isLoggedIn = loggedIn,
            privacyLocked = state.privacyLocked,
            loading = state.loadingPersonalContext,
            errorMessage = state.personalContextError,
            ephemeralSession = state.ephemeralSession,
            currentAttachment = state.personalContext,
            initialSource = personalContextPickerInitialSource,
            publicFolders = state.publicFavoriteFolders,
            loadingFolders = state.loadingFavoriteFolders,
            onLoadPublicFolders = assistant::loadPublicFavoriteFolders,
            onToggleEphemeral = assistant::toggleEphemeralSession,
            onRequestPrivacyUnlock = onRequestPrivacyUnlock?.let { unlock ->
                { unlock { assistant.updatePrivacyLocked(false) } }
            },
            onAttach = { source, granularity, window, folderId, historyQuery ->
                assistant.attachPersonalContext(
                    source = source,
                    granularity = granularity,
                    historyWindow = window,
                    selectedFolderId = folderId,
                    historyQuery = historyQuery,
                    onAttached = {
                        showPersonalContextPicker = false
                        showPersonalContextPreview = true
                    },
                )
            },
            onOpenPreview = {
                showPersonalContextPicker = false
                showPersonalContextPreview = true
            },
            onDismiss = { showPersonalContextPicker = false },
        )
    }
    val attachedPersonal = state?.personalContext
    if (showPersonalContextPreview && attachedPersonal != null && assistant != null && state != null) {
        val canConfirmAndSend = state.config?.isReady == true && !state.generating
        AssistantPersonalContextPreviewDialog(
            attachment = attachedPersonal,
            endpoint = state.config?.endpoint.orEmpty(),
            canEdit = !state.generating,
            onChangeGranularity = assistant::updatePersonalContextGranularity,
            onToggleSampleItem = assistant::togglePersonalContextSampleItem,
            onSetAllSamples = assistant::setAllPersonalContextSampleItems,
            onRemove = assistant::clearPersonalContext,
            onConfirmAndSend = if (canConfirmAndSend) {
                {
                    showPersonalContextPreview = false
                    val effectiveQuestion = state.draft.trim().ifBlank { attachedPersonal.source.defaultPrompt }
                    assistant.askPrompt(effectiveQuestion, emptyList(), emptyList(), settingsState)
                }
            } else null,
            onDismiss = { showPersonalContextPreview = false },
        )
    }
    if (showReasoningPicker && assistant != null && state?.config != null) {
        AssistantReasoningEffortSheet(
            config = state.config,
            busy = state.generating,
            onDismiss = { showReasoningPicker = false },
            onSelectEffort = { effort ->
                assistant.updateReasoningEffort(effort)
                showReasoningPicker = false
            },
        )
    }
    state?.pendingChangeDialog?.let { pending ->
        if (assistant != null) {
            AssistantChangePlanDialog(
                plan = pending.plan,
                busy = state.planBusy,
                onDismiss = assistant::dismissPendingChangePlan,
                onConfirm = assistant::confirmPendingChangePlan,
            )
        }
    }
    state?.pendingOrgDialog?.let { pendingOrg ->
        if (assistant != null) {
            AssistantPersonalOrganizationDialog(
                plan = pendingOrg.plan,
                busy = state.planBusy,
                onDismiss = assistant::dismissPendingOrganizationPlan,
                onConfirm = assistant::confirmPendingOrganizationPlan,
            )
        }
    }
    if (showCatalog) {
        val settingsState by settings.state.collectAsStateWithLifecycle()
        val nearby = com.android.purebilibili.feature.nearby.LocalNearbyHandoff.current
        AssistantCatalogSheet(
            settingsState = settingsState,
            foldable = foldable,
            onDismiss = { showCatalog = false },
            onOpenResult = { result, query ->
                showCatalog = false
                if (result.target == SettingsSearchTarget.NEARBY_HANDOFF) {
                    nearby?.openDeviceManager?.invoke()
                } else {
                    openAssistantResult(result, query, onNavigate)
                }
            },
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AssistantCatalogSheet(
    settingsState: SettingsUiState,
    foldable: Boolean,
    onDismiss: () -> Unit,
    onOpenResult: (SettingsSearchResult, String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<SettingsRootCategory?>(null) }
    var loadedGroups by remember(foldable) { mutableStateOf<List<SettingsCatalogGroup>?>(null) }
    LaunchedEffect(foldable) {
        loadedGroups = withContext(Dispatchers.Default) {
            groupSettingsCatalogByCategory(listSettingsSearchCatalog(includeFoldableUnfoldSettings = foldable))
        }
    }
    val groups = loadedGroups
    val filteredGroups = remember(groups, selectedCategory, query) {
        groups?.let { filterSettingsCatalogGroups(it, selectedCategory, query) }.orEmpty()
    }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(stringResource(R.string.settings_ai_catalog_title), style = MaterialTheme.typography.titleMedium)
                AppTextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    AppText(stringResource(R.string.settings_ai_action_dismiss))
                }
            }
            AppText(
                stringResource(R.string.settings_ai_catalog_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
            AppOutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholderText = stringResource(R.string.settings_ai_catalog_filter_hint),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (groups != null) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "all", contentType = "cat_chip") {
                        AppFilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { AppText(stringResource(R.string.settings_ai_catalog_all)) },
                        )
                    }
                    items(groups, key = { it.category.name }, contentType = { "cat_chip" }) { group ->
                        AppFilterChip(
                            selected = selectedCategory == group.category,
                            onClick = { selectedCategory = group.category },
                            label = { AppText(group.category.title, maxLines = 1) },
                        )
                    }
                }
            }
            AppLazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                when {
                    groups == null -> item(key = "loading", contentType = "hint") {
                        AppText(stringResource(R.string.w16a_calculating_dots), color = AppContentColors.secondaryText())
                    }
                    filteredGroups.isEmpty() -> item(key = "empty", contentType = "hint") {
                        AppText(stringResource(R.string.settings_ai_assistant_empty), color = AppContentColors.secondaryText())
                    }
                    else -> filteredGroups.forEach { group ->
                        item(key = "hdr_${group.category.name}", contentType = "cat_header") {
                            Column(modifier = Modifier.padding(top = 6.dp)) {
                                AppText(
                                    group.category.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AppContentColors.accent(),
                                )
                                AppText(
                                    group.category.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                        }
                        items(
                            items = group.items,
                            key = { "item_${group.category.name}_${it.settingId}" },
                            contentType = { "setting" },
                        ) { result ->
                            SettingsSearchResultRow(result, settingsState, query) {
                                onOpenResult(result, query)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantChangePlanDialog(
    plan: AssistantChangePlan,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val actionableCount = plan.actionableItems.size
    AppAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            val titleText = if (actionableCount > 1) {
                "${stringResource(R.string.settings_ai_action_preview_title)}（$actionableCount 项）"
            } else {
                stringResource(R.string.settings_ai_action_preview_title)
            }
            AppText(titleText)
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                plan.items.forEach { item ->
                    AssistantChangeItemSummaryRow(item = item)
                }
                if (actionableCount > 0) {
                    AppText(
                        text = "应用后将自动回读校验真实值，并支持在底部一键撤销。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        },
        confirmButton = {
            if (actionableCount > 0) {
                AppDialogAction(onClick = onConfirm, enabled = !busy) {
                    AppText(
                        if (actionableCount > 1) "确认应用（$actionableCount 项）"
                        else stringResource(R.string.settings_ai_action_apply)
                    )
                }
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss, enabled = !busy) {
                AppText(stringResource(if (actionableCount > 0) R.string.common_cancel else R.string.settings_ai_action_dismiss))
            }
        },
    )
}

@Composable
private fun AssistantChangeItemSummaryRow(item: AssistantSettingChangeItem) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppText(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f),
            )
            if (item.categoryTitle.isNotBlank()) {
                AppText(
                    text = item.categoryTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
            }
        }
        when {
            item.unavailableReason != null -> AppText(
                text = "暂不可用：${item.unavailableReason}",
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.error(),
            )
            item.alreadyAtTarget -> AppText(
                text = "当前已为「${item.targetDisplayValue}」，无需修改",
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
            else -> {
                AppText(
                    text = "${item.currentDisplayValue} → ${item.targetDisplayValue}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = AppContentColors.accent(),
                )
                AppText(
                    text = item.effectDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                if (item.reason.isNotBlank() && item.reason != item.effectDescription) {
                    AppText(
                        text = "理由：${item.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                item.coupledHint?.let { hint ->
                    AppText(
                        text = "联动影响：$hint",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.accent(),
                    )
                }
            }
        }
    }
}

private fun List<SettingsSearchResult>.toContextEntries(
    settingsState: SettingsUiState,
): List<SettingsAssistantContextEntry> = map {
    SettingsAssistantContextEntry(
        title = it.title,
        subtitle = it.subtitle,
        currentValue = resolveSettingsAssistantContextValue(it, settingsState),
        settingId = it.settingId,
    )
}

@Composable
private fun AssistantResetDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.settings_ai_assistant_new_chat)) },
        text = { AppText(stringResource(R.string.settings_ai_assistant_reset_hint)) },
        confirmButton = {
            AppDialogAction(onClick = onConfirm, tone = AppDialogActionTone.DESTRUCTIVE) {
                AppText(stringResource(R.string.common_clear))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_cancel)) }
        },
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AssistantProviderQuickSwitchSheet(
    config: SettingsAssistantModelConfig?,
    slots: List<AiProviderSlotSnapshot>,
    turns: List<AssistantTurn>,
    draft: String,
    fetchedModels: List<String>,
    fetchingModels: Boolean,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSwitchModel: (String) -> Unit,
    onFetchModels: () -> Unit,
    onSwitchProvider: (AssistantProvider) -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenFullConfig: () -> Unit,
) {
    val activeModels = remember(config?.provider, config?.model, fetchedModels) {
        if (config == null) emptyList()
        else (listOf(config.model) + fetchedModels + config.provider.recommendedModels)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(10)
    }
    val activeSpec = if (config != null && config.isReady) {
        rememberAiModelNativeSpec(
            modelId = config.model,
            provider = config.provider,
            endpoint = config.endpoint,
        )
    } else null
    val contextUsage = remember(turns, draft, activeSpec?.contextWindowTokens) {
        if (activeSpec != null) {
            estimateAssistantSessionContextUsage(
                turns = turns,
                draft = draft,
                nativeContextWindowTokens = activeSpec.contextWindowTokens,
            )
        } else null
    }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = "切换模型与服务商",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                AppTextButton(
                    onClick = onOpenFullConfig,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    AppText("模型与密钥配置")
                }
            }
            if (activeSpec != null) {
                AiModelNativeSpecCard(
                    spec = activeSpec,
                    contextUsage = contextUsage,
                )
            }
            if (config != null && config.isReady && activeModels.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AppText(
                        text = "${config.provider.displayName()} 模型快切",
                        style = MaterialTheme.typography.labelLarge,
                        color = AppContentColors.secondaryText(),
                    )
                    AppTextButton(
                        enabled = !busy && !fetchingModels,
                        onClick = onFetchModels,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) {
                        AppIcon(
                            imageVector = rememberSettingsVector(R.drawable.ph_arrows_clockwise_24, R.drawable.ms_refresh_24),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        AppText(if (fetchingModels) "拉取中…" else "刷新列表", style = MaterialTheme.typography.labelMedium)
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    activeModels.forEach { modelId ->
                        val chipSpec = rememberAiModelNativeSpec(
                            modelId = modelId,
                            provider = config.provider,
                            endpoint = config.endpoint,
                        )
                        AppFilterChip(
                            selected = modelId == config.model,
                            enabled = !busy,
                            onClick = {
                                if (modelId == config.model) onDismiss()
                                else onSwitchModel(modelId)
                            },
                            leadingIcon = { AiProviderLogoBadge(vendor = chipSpec.vendor, size = 16.dp) },
                            label = {
                                AppText(
                                    formatAiModelChipLabel(modelId, chipSpec),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            }
            if (slots.isNotEmpty()) {
                AppText(
                    text = "已配置服务商",
                    style = MaterialTheme.typography.labelLarge,
                    color = AppContentColors.secondaryText(),
                )
                AppPreferenceGroup {
                    slots.forEach { slot ->
                        val vendor = inferAiProviderSlotVendor(slot.provider, slot.endpoint, slot.model)
                        val slotSpec = rememberAiModelNativeSpec(
                            modelId = slot.model,
                            provider = slot.provider,
                            endpoint = slot.endpoint,
                        )
                        val specSummary = remember(slotSpec) {
                            formatAiModelNativeInlineSummary(slotSpec, includeOutput = false, maxFeatureCount = 3)
                        }
                        val subtitle = buildString {
                            append(slot.model)
                            if (specSummary.isNotEmpty()) append(" · ").append(specSummary)
                            if (slot.isActive) append(" · 当前使用")
                        }
                        AppPreference(
                            title = slot.provider.displayName(),
                            subtitle = subtitle,
                            leadingContent = {
                                AiProviderLogoBadge(vendor = vendor, size = 26.dp)
                            },
                            trailingContent = if (slot.isActive) {
                                {
                                    AppIcon(
                                        imageVector = rememberSettingsVector(R.drawable.ph_check_24, R.drawable.ms_check_24),
                                        contentDescription = "当前使用",
                                        tint = AppContentColors.accent(),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            } else null,
                            showChevron = false,
                            onClick = if (busy) null else {
                                {
                                    if (slot.isActive) onDismiss()
                                    else onSwitchProvider(slot.provider)
                                }
                            },
                        )
                    }
                }
            }
            AppPreferenceGroup {
                AppPreference(
                    icon = rememberSettingsVector(R.drawable.ph_book_open_24, R.drawable.ms_list_alt_24),
                    title = stringResource(R.string.settings_ai_catalog_title),
                    subtitle = stringResource(R.string.settings_ai_catalog_entry_summary),
                    onClick = onOpenCatalog,
                )
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AssistantSkillPickerSheet(
    skills: List<AiSkill>,
    pinnedSkillId: String?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSelectSkill: (String) -> Unit,
) {
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = "选择对话技能（Skill）",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                AppTextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    AppText(stringResource(R.string.settings_ai_action_dismiss))
                }
            }
            AppText(
                text = "固定某项 Skill 后，AI 会优先按该技能的工作流回复；再次点击可取消固定。",
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
            AppPreferenceGroup {
                skills.forEach { skill ->
                    val selected = skill.id == pinnedSkillId
                    AppPreference(
                        title = skill.name,
                        subtitle = skill.description,
                        trailingContent = if (selected) {
                            {
                                AppIcon(
                                    imageVector = rememberSettingsVector(R.drawable.ph_check_24, R.drawable.ms_check_24),
                                    contentDescription = "已固定",
                                    tint = AppContentColors.accent(),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else null,
                        showChevron = false,
                        onClick = if (busy) null else {
                            { onSelectSkill(skill.id) }
                        },
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AssistantReasoningEffortSheet(
    config: SettingsAssistantModelConfig,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSelectEffort: (AiReasoningEffort) -> Unit,
) {
    val profile = remember(config.provider, config.endpoint, config.model) {
        resolveAiReasoningControlProfile(config.provider, config.endpoint, config.model)
    }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = "思考强度控制",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                AppTextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    AppText(stringResource(R.string.settings_ai_action_dismiss))
                }
            }
            AppText(
                text = profile.officialParamSummary,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
            AppPreferenceGroup {
                profile.supportedEfforts.forEach { effort ->
                    val selected = config.reasoningEffort == effort
                    AppPreference(
                        title = effort.label,
                        subtitle = effort.description,
                        trailingContent = if (selected) {
                            {
                                AppIcon(
                                    imageVector = rememberSettingsVector(R.drawable.ph_check_24, R.drawable.ms_check_24),
                                    contentDescription = "当前档位",
                                    tint = AppContentColors.accent(),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else null,
                        showChevron = false,
                        onClick = if (busy) null else {
                            { onSelectEffort(effort) }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantChat(
    state: SettingsAssistantUiState,
    settingsState: SettingsUiState,
    modifier: Modifier,
    onEdit: (String) -> Unit,
    onStop: () -> Unit,
    onAsk: (String, List<SettingsSearchResult>) -> Unit,
    onAskPrompt: (String, List<SettingsSearchResult>) -> Unit,
    onRetry: (AssistantTurn, List<SettingsSearchResult>, List<SettingsAssistantContextEntry>) -> Unit,
    onRegenerate: (AssistantTurn, List<SettingsSearchResult>, List<SettingsAssistantContextEntry>) -> Unit,
    onOpenRegenerateModelSheet: (AssistantTurn) -> Unit,
    onPreviewNativeSetting: (String, String?, Long?) -> Unit,
    onOpenProposedPlan: (Long, AssistantChangePlan) -> Unit,
    onOpenOrganizationPlan: (Long, PersonalOrganizationPlan) -> Unit,
    onTogglePinnedSkill: (String) -> Unit,
    onOpenSkillPicker: () -> Unit,
    onOpenPersonalContextPicker: () -> Unit,
    onOpenPersonalContextShortcut: (PersonalContextSource, String) -> Unit,
    onOpenPersonalContextPreview: () -> Unit,
    onClearPersonalContext: () -> Unit,
    onToggleEphemeralSession: () -> Unit,
    onApprovePersonalContextAuth: (Long, PersonalContextGranularity, Boolean) -> Unit,
    onCancelPersonalContextAuth: (Long) -> Unit,
    onOpenReasoningPicker: () -> Unit,
    onOpenHistorySheet: () -> Unit,
    onAttachImageUri: (Uri) -> Unit,
    onRemoveAttachedImage: (Int) -> Unit,
    onPreviewAttachedImage: (Int) -> Unit,
    onUndoPlan: () -> Unit,
    onDismissPlanFeedback: () -> Unit,
    onOpenModelSwitcher: () -> Unit,
    onOpenCatalog: () -> Unit,
    onConfigure: () -> Unit,
    onNavigate: (BiliPaiNavKey) -> Unit,
    onNavigateToVideo: AssistantVideoNavigation? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var clipboardImageHint by remember { mutableStateOf<ClipboardImageHint?>(null) }
    var dismissedClipboardTs by rememberSaveable { mutableStateOf(-1L) }
    DisposableEffect(lifecycleOwner, context) {
        val refresh: () -> Unit = {
            val hint = peekClipboardImageHint(context)
            clipboardImageHint = if (hint != null && hint.timestampMs != dismissedClipboardTs) hint else null
        }
        refresh()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val question = state.draft.trim()
    val last = state.turns.lastOrNull()
    val search = question.ifBlank { last?.question.orEmpty() }
    val foldable = rememberFoldableUnfoldEffectSupported(adaptiveInfo = LocalAppWindowAdaptiveInfo.current)
    val rawMatches = rememberSettingsSearchResults(search, foldable, maxResults = 6)
    val results = remember(rawMatches) {
        rawMatches?.filterNot { it.settingId == SETTINGS_ASSISTANT_SETTING_ID }
    }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val nearby = com.android.purebilibili.feature.nearby.LocalNearbyHandoff.current
    val configured = state.config?.isReady == true
    val typing = question.isNotEmpty()
    val hasPersonalContext = state.personalContext != null
    val canSend = configured && (typing || hasPersonalContext) && !state.generating
    val hasLocalMatches = !results.isNullOrEmpty()
    val showQuickSettingsStrip = typing && hasLocalMatches && !state.generating
    val send: () -> Unit = {
        if (canSend) {
            keyboard?.hide()
            val effectiveQuestion = question.ifBlank { state.personalContext?.source?.defaultPrompt.orEmpty() }
            if (effectiveQuestion.isNotBlank()) {
                onAsk(effectiveQuestion, results.orEmpty())
            }
        }
    }
    val sendStarterPrompt: (String) -> Unit = { prompt ->
        keyboard?.hide()
        if (configured && !state.generating) {
            scope.launch {
                val matched = withContext(Dispatchers.Default) {
                    resolveSettingsSearchResults(prompt, 6, foldable)
                        .filterNot { it.settingId == SETTINGS_ASSISTANT_SETTING_ID }
                }
                onAskPrompt(prompt, matched)
            }
        } else {
            onEdit(prompt)
        }
    }
    val openResult: (SettingsSearchResult) -> Unit = { result ->
        keyboard?.hide()
        if (result.target == SettingsSearchTarget.NEARBY_HANDOFF) {
            nearby?.openDeviceManager?.invoke()
        } else {
            openAssistantResult(result, search, onNavigate)
        }
    }
    val handleIntelligentUiAction: (Long, IntelligentUiAction) -> Unit = { turnId, action ->
        when (action) {
            is IntelligentUiAction.PreviewSetting -> {
                onPreviewNativeSetting(action.settingId, action.targetValue, turnId)
            }
            is IntelligentUiAction.OpenSetting -> {
                val targetItem = listSettingsSearchCatalog(includeFoldableUnfoldSettings = foldable)
                    .firstOrNull { it.settingId == action.settingId }
                if (targetItem != null) {
                    openResult(targetItem)
                }
            }
            is IntelligentUiAction.AskFollowup -> {
                sendStarterPrompt(action.prompt)
            }
            is IntelligentUiAction.SeekVideo -> {
                // 设置页对话无当前播放会话，忽略视频时间跳转动作。
            }
            is IntelligentUiAction.OpenVideo -> {
                keyboard?.hide()
                onNavigateToVideo?.invoke(action.bvid, 0L, "", null)
            }
            is IntelligentUiAction.OpenSpace -> {
                keyboard?.hide()
                onNavigate(BiliPaiNavKey.Space(action.mid))
            }
            is IntelligentUiAction.OpenPersonalPage -> {
                keyboard?.hide()
                val selfMid = com.android.purebilibili.core.store.TokenManager.accountIdentity.value.mid ?: 0L
                when (action.page) {
                    "history" -> onNavigate(BiliPaiNavKey.History)
                    "favorite" -> onNavigate(BiliPaiNavKey.Favorite)
                    "following" -> if (selfMid > 0L) onNavigate(BiliPaiNavKey.Following(selfMid))
                    "liked_videos" -> onNavigate(BiliPaiNavKey.LikedVideos(mid = selfMid))
                    "favorite_folder" -> {
                        val fid = action.folderId
                        if (fid != null && fid > 0L && selfMid > 0L) {
                            onNavigate(
                                BiliPaiNavKey.SeasonSeriesDetail(
                                    type = "favorite",
                                    id = fid,
                                    mid = selfMid,
                                    title = action.label,
                                )
                            )
                        }
                    }
                }
            }
        }
    }
    val retryTurn: (AssistantTurn) -> Unit = { turn ->
        if (configured && !state.generating) {
            keyboard?.hide()
            if (turn.question == search && results != null) {
                onRetry(turn, results, results.toContextEntries(settingsState))
            } else {
                scope.launch {
                    val matched = withContext(Dispatchers.Default) {
                        resolveSettingsSearchResults(turn.question, 6, foldable)
                            .filterNot { it.settingId == SETTINGS_ASSISTANT_SETTING_ID }
                    }
                    onRetry(turn, matched, matched.toContextEntries(settingsState))
                }
            }
        }
    }
    val regenerateTurn: (AssistantTurn) -> Unit = { turn ->
        if (configured && !state.generating) {
            keyboard?.hide()
            scope.launch {
                val matched = withContext(Dispatchers.Default) {
                    resolveSettingsSearchResults(turn.question, 6, foldable)
                        .filterNot { it.settingId == SETTINGS_ASSISTANT_SETTING_ID }
                }
                onRegenerate(turn, matched, matched.toContextEntries(settingsState))
            }
        }
    }
    var visibleTurn by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(last?.id) {
        if (last != null && visibleTurn != last.id) list.scrollToItem(0)
        visibleTurn = last?.id
    }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onAttachImageUri(uri)
    }
    val enabledSkills = remember(state.skills) { state.skills.filter { it.enabled } }
    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom)),
    ) {
        AssistantChatHeaderBar(
            config = state.config,
            turns = state.turns,
            draft = state.draft,
            configuredCount = state.configuredSlots.size,
            historyCount = state.sessions.size,
            switching = state.switchingProvider,
            onClickModel = onOpenModelSwitcher,
            onClickHistory = onOpenHistorySheet,
        )
        AppLazyColumn(
            state = list,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            reverseLayout = last != null,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.Top),
        ) {
            if (last != null) {
                val reversedTurns = state.turns.asReversed()
                itemsIndexed(reversedTurns, key = { _, t -> t.id }, contentType = { _, _ -> "turn" }) { idx, turn ->
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        AssistantTurnCard(
                            turn = turn,
                            config = state.config,
                            ephemeralSession = state.ephemeralSession,
                            canRetry = configured && !state.generating,
                            canSwitchModel = configured && !state.generating &&
                                (state.configuredSlots.size > 1 || (state.config?.provider?.recommendedModels?.size ?: 0) > 1),
                            planBusy = state.planBusy,
                            onRetry = { retryTurn(turn) },
                            onRegenerate = { regenerateTurn(turn) },
                            onSwitchModelRegenerate = { onOpenRegenerateModelSheet(turn) },
                            onRestore = if (!state.generating) onEdit else null,
                            onOpenSetting = { result -> openResult(result) },
                            onPreviewNativeSetting = { settingId, targetRaw ->
                                onPreviewNativeSetting(settingId, targetRaw, turn.id)
                            },
                            onOpenProposedPlan = { plan -> onOpenProposedPlan(turn.id, plan) },
                            onOpenOrganizationPlan = { plan -> onOpenOrganizationPlan(turn.id, plan) },
                            onToggleEphemeralSession = onToggleEphemeralSession,
                            onApprovePersonalContextAuth = { granularity, previewFirst ->
                                onApprovePersonalContextAuth(turn.id, granularity, previewFirst)
                            },
                            onCancelPersonalContextAuth = { onCancelPersonalContextAuth(turn.id) },
                            onPlayVideos = { videos, replaceQueue ->
                                keyboard?.hide()
                                onNavigateToVideo?.let { openAssistantVideos(videos, replaceQueue, state.generation, it) }
                            },
                            onIntelligentUiAction = { action -> handleIntelligentUiAction(turn.id, action) },
                        )
                        if (idx > 0) {
                            HorizontalDivider(
                                color = AppSurfaceTokens.divider().copy(alpha = 0.35f),
                                thickness = 0.75.dp,
                            )
                        }
                    }
                }
            } else {
                item(key = "welcome", contentType = "welcome") {
                    AssistantEmptyWelcomeState(
                        configured = configured,
                        onPickPrompt = sendStarterPrompt,
                        onPickPersonalShortcut = { source, prompt ->
                            keyboard?.hide()
                            if (configured && !state.generating) {
                                onOpenPersonalContextShortcut(source, prompt)
                            } else {
                                onEdit(prompt)
                            }
                        },
                        onConfigure = onConfigure,
                        onOpenCatalog = onOpenCatalog,
                    )
                }
            }
        }
        if (showQuickSettingsStrip) {
            AssistantQuickSettingsStrip(
                results = results.orEmpty(),
                settingsState = settingsState,
                onOpen = openResult,
            )
        }
        state.inlineWarning?.let { warn ->
            AppText(
                text = warn,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.error(),
            )
        }
        state.planFeedback?.let { feedback ->
            AssistantPlanFeedbackBanner(
                feedback = feedback,
                busy = state.planBusy,
                onUndo = onUndoPlan,
                onDismiss = onDismissPlanFeedback,
            )
        }
        if (state.loadFailed) {
            AppText(
                stringResource(R.string.settings_ai_assistant_load_error),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                color = AppContentColors.error(),
            )
        }
        val activeClipHint = clipboardImageHint
        if (activeClipHint != null && configured && !state.generating && state.attachedImages.size < 2) {
            AssistantClipboardImagePill(
                onAttach = {
                    val uri = readClipboardImageUri(context)
                    dismissedClipboardTs = activeClipHint.timestampMs
                    clipboardImageHint = null
                    if (uri != null) onAttachImageUri(uri)
                },
                onDismiss = {
                    dismissedClipboardTs = activeClipHint.timestampMs
                    clipboardImageHint = null
                },
            )
        }
        AssistantComposerCapsule(
            draft = state.draft,
            generating = state.generating,
            configured = configured,
            canSend = canSend,
            attachedImages = state.attachedImages,
            attachingImage = state.attachingImage,
            canAttachMoreImages = state.attachedImages.size < 2,
            personalContext = state.personalContext,
            loadingPersonalContext = state.loadingPersonalContext,
            ephemeralSession = state.ephemeralSession,
            reasoningEffort = state.config?.reasoningEffort ?: AiReasoningEffort.AUTO,
            hasSkills = enabledSkills.isNotEmpty(),
            pinnedSkill = state.pinnedSkill,
            onEdit = onEdit,
            onPickImage = {
                imagePicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onRemoveAttachedImage = onRemoveAttachedImage,
            onPreviewAttachedImage = onPreviewAttachedImage,
            onOpenPersonalContextPicker = onOpenPersonalContextPicker,
            onOpenPersonalContextPreview = onOpenPersonalContextPreview,
            onClearPersonalContext = onClearPersonalContext,
            onToggleEphemeralSession = onToggleEphemeralSession,
            onOpenReasoningPicker = onOpenReasoningPicker,
            onOpenSkillPicker = onOpenSkillPicker,
            onClearPinnedSkill = { state.pinnedSkill?.let { onTogglePinnedSkill(it.id) } },
            onSend = send,
            onStop = onStop,
            onConfigure = onConfigure,
        )
    }
}

@Composable
private fun AssistantClipboardImagePill(
    onAttach: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onAttach,
            shape = RoundedCornerShape(14.dp),
            color = AppContentColors.accent().copy(alpha = 0.12f),
            border = BorderStroke(0.75.dp, AppContentColors.accent().copy(alpha = 0.32f)),
            modifier = Modifier.heightIn(min = 36.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_image_24, R.drawable.ms_image_24),
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                    modifier = Modifier.size(16.dp),
                )
                AppText(
                    text = "粘贴剪贴板截图",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = AppContentColors.accent(),
                )
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_x_24, R.drawable.ms_close_24),
                    contentDescription = "忽略剪贴板图片",
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .padding(2.dp),
                )
            }
        }
    }
}

@Composable
private fun AssistantChatHeaderBar(
    config: SettingsAssistantModelConfig?,
    turns: List<AssistantTurn>,
    draft: String,
    configuredCount: Int,
    historyCount: Int,
    switching: Boolean,
    onClickModel: () -> Unit,
    onClickHistory: () -> Unit,
) {
    val ready = config?.isReady == true
    val vendor = remember(config?.provider, config?.endpoint, config?.model) {
        if (config != null) inferAiProviderSlotVendor(config.provider, config.endpoint, config.model) else null
    }
    val nativeSpec = if (ready && config != null) {
        rememberAiModelNativeSpec(
            modelId = config.model,
            provider = config.provider,
            endpoint = config.endpoint,
        )
    } else null
    val contextUsage = remember(turns, draft, nativeSpec?.contextWindowTokens) {
        if (nativeSpec != null && turns.isNotEmpty()) {
            estimateAssistantSessionContextUsage(
                turns = turns,
                draft = draft,
                nativeContextWindowTokens = nativeSpec.contextWindowTokens,
            )
        } else null
    }
    val specLine = remember(nativeSpec, contextUsage) {
        if (nativeSpec == null) {
            ""
        } else {
            val base = formatAiModelNativeInlineSummary(
                spec = nativeSpec,
                includeOutput = false,
                maxFeatureCount = 3,
            )
            if (contextUsage != null && contextUsage.activeHistoryTurns > 0) {
                if (nativeSpec.contextWindowLabel != null) {
                    val featOnly = nativeSpec.orderedFeatures.take(3).joinToString("/") { it.shortLabel }
                    buildString {
                        append("约 ${contextUsage.estimatedLabel}/${nativeSpec.contextWindowLabel} 上下文")
                        if (featOnly.isNotEmpty()) append(" · ").append(featOnly)
                    }
                } else if (base.isNotEmpty()) {
                    "约 ${contextUsage.estimatedLabel} · $base"
                } else {
                    "约 ${contextUsage.estimatedLabel} tokens"
                }
            } else {
                base
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            onClick = onClickModel,
            enabled = !switching,
            shape = RoundedCornerShape(14.dp),
            color = AppSurfaceTokens.surfaceContainer(),
            border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.25f)),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 42.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (ready && vendor != null) {
                    AiProviderLogoBadge(vendor = vendor, size = 20.dp)
                } else {
                    AppIcon(
                        imageVector = settingsAssistantIcon(),
                        contentDescription = null,
                        tint = AppContentColors.accent(),
                        modifier = Modifier.size(16.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f, fill = true),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    AppText(
                        text = when {
                            switching -> "切换模型中…"
                            ready && config != null -> "${config.provider.displayName()} · ${config.model}"
                            else -> "尚未配置模型 · 点此配置"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = if (ready) AppContentColors.primaryText() else AppContentColors.accent(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!switching && ready && specLine.isNotEmpty()) {
                        AppText(
                            text = specLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_caret_down_24, R.drawable.ms_keyboard_arrow_down_24),
                    contentDescription = if (configuredCount > 1) "切换模型或服务商" else "切换模型",
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Surface(
            onClick = onClickHistory,
            shape = RoundedCornerShape(14.dp),
            color = AppSurfaceTokens.surfaceContainer(),
            border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.22f)),
            modifier = Modifier.heightIn(min = 42.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_clock_counter_clockwise_24, R.drawable.ms_history_24),
                    contentDescription = null,
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(15.dp),
                )
                AppText(
                    text = if (historyCount > 0) "历史 $historyCount" else "历史",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                )
            }
        }
    }
}

private data class AssistantStarterPrompt(
    val title: String,
    val subtitle: String,
    val prompt: String,
    val phosphorIcon: Int,
    val fallbackIcon: Int,
    val personalShortcut: PersonalContextSource? = null,
)

@Composable
private fun AssistantEmptyWelcomeState(
    configured: Boolean,
    onPickPrompt: (String) -> Unit,
    onPickPersonalShortcut: (PersonalContextSource, String) -> Unit,
    onConfigure: () -> Unit,
    onOpenCatalog: () -> Unit,
) {
    val starters = remember {
        listOf(
            AssistantStarterPrompt(
                title = "查看当前外观与播放配置",
                subtitle = "读取本机真实设置值并汇总说明",
                prompt = "查一下我现在的外观和播放设置是怎么配的",
                phosphorIcon = R.drawable.ph_sliders_24,
                fallbackIcon = R.drawable.ms_tune_24,
            ),
            AssistantStarterPrompt(
                title = "智能搜索",
                subtitle = "按发布时间、时长和热度找视频",
                prompt = "搜一下最近 7 天发布的摄影教程，每条不超过 20 分钟，按收藏量排序",
                phosphorIcon = R.drawable.ph_magnifying_glass_24,
                fallbackIcon = R.drawable.ms_search_24,
            ),
            AssistantStarterPrompt(
                title = "历史寻回",
                subtitle = "在最近看过的视频里找标题或 UP 主",
                prompt = "帮我找近 30 天看过的标题里有「教程」的视频",
                phosphorIcon = R.drawable.ph_clock_counter_clockwise_24,
                fallbackIcon = R.drawable.ms_history_24,
                personalShortcut = PersonalContextSource.WATCH_HISTORY,
            ),
            AssistantStarterPrompt(
                title = "生成播放列表",
                subtitle = "预览后再替换当前队列",
                prompt = "站内搜索适合通勤听的科普视频，排成总时长不超过 40 分钟的播放列表",
                phosphorIcon = R.drawable.ph_play_circle_24,
                fallbackIcon = R.drawable.ms_video_settings_24,
            ),
            AssistantStarterPrompt(
                title = "动态日报",
                subtitle = "审阅今天的关注动态，归纳更新重点",
                prompt = "整理今天关注的 UP 主动态日报，按作者归纳图文和视频更新",
                phosphorIcon = R.drawable.ph_book_open_24,
                fallbackIcon = R.drawable.ms_list_alt_24,
                personalShortcut = PersonalContextSource.DYNAMIC_DIGEST,
            ),
            AssistantStarterPrompt(
                title = "切到纯黑夜间并精简动画",
                subtitle = "生成可一键确认与撤销的修改方案",
                prompt = "帮我切到夜间纯黑模式并关闭列表卡片动画",
                phosphorIcon = R.drawable.ph_sparkle_24,
                fallbackIcon = R.drawable.ms_settings_suggest_24,
            ),
            AssistantStarterPrompt(
                title = "开启后台播放与画中画",
                subtitle = "组合调整多条播放与小窗选项",
                prompt = "开启后台播放并把小窗模式改成画中画",
                phosphorIcon = R.drawable.ph_play_circle_24,
                fallbackIcon = R.drawable.ms_video_settings_24,
            ),
            AssistantStarterPrompt(
                title = "通俗讲讲什么是 AV1 编码",
                subtitle = "不限话题自由对话，随时发图或追问",
                prompt = "用通俗的话讲讲什么是 AV1 视频编码",
                phosphorIcon = R.drawable.ph_book_open_24,
                fallbackIcon = R.drawable.ms_list_alt_24,
            ),
        )
    }
    val useTwoColumns = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 360 &&
        androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.2f
    val starterRows = remember(starters, useTwoColumns) {
        if (useTwoColumns) starters.chunked(2) else starters.map { listOf(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppSurfaceTokens.primaryContainer()),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    imageVector = settingsAssistantIcon(),
                    contentDescription = null,
                    tint = AppSurfaceTokens.onPrimaryContainer(),
                    modifier = Modifier.size(26.dp),
                )
            }
            AppText(
                text = if (configured) "有什么我可以帮你的？" else "欢迎使用 BiliPai AI",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = AppContentColors.primaryText(),
                textAlign = TextAlign.Center,
            )
            AppText(
                text = "搜视频、找回观看历史、安排片单、读动态日报，也能看图问答和调整设置",
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }

        if (!configured) {
            AppContentCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = AppSurfaceTokens.surfaceContainer(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppText(
                        text = "尚未配置模型与 API Key",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    AppText(
                        text = "支持 DeepSeek、OpenAI、Claude、Gemini、OpenRouter、通义千问、智谱、Kimi、Grok、硅基流动及本地 Ollama，密钥仅保存在本机。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                    AppButton(
                        onClick = onConfigure,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    ) {
                        AppText("前往配置模型")
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = if (configured) "点一下直接开聊" else "你可以这样提问",
                    style = MaterialTheme.typography.labelLarge,
                    color = AppContentColors.secondaryText(),
                )
                AppTextButton(
                    onClick = onOpenCatalog,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    AppText(stringResource(R.string.settings_ai_catalog_title))
                }
            }
            starterRows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { starter ->
                        AssistantStarterPromptCard(
                            starter = starter,
                            compact = useTwoColumns,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val shortcut = starter.personalShortcut
                                if (shortcut != null) onPickPersonalShortcut(shortcut, starter.prompt)
                                else onPickPrompt(starter.prompt)
                            },
                        )
                    }
                    if (useTwoColumns && rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantStarterPromptCard(
    starter: AssistantStarterPrompt,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    AppContentCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = AppSurfaceTokens.surfaceContainer(),
        contentPadding = PaddingValues(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) 10.dp else 12.dp),
        onClick = onClick,
    ) {
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(AppSurfaceTokens.surfaceContainerHigh()),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            imageVector = rememberSettingsVector(starter.phosphorIcon, starter.fallbackIcon),
                            contentDescription = null,
                            tint = AppContentColors.accent(),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    AppText(
                        text = starter.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                AppText(
                    text = starter.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppSurfaceTokens.surfaceContainerHigh()),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = rememberSettingsVector(starter.phosphorIcon, starter.fallbackIcon),
                        contentDescription = null,
                        tint = AppContentColors.accent(),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AppText(
                        text = starter.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = AppContentColors.primaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = starter.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_caret_right_24, R.drawable.ms_keyboard_arrow_right_24),
                    contentDescription = null,
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun AssistantQuickSettingsStrip(
    results: List<SettingsSearchResult>,
    settingsState: SettingsUiState,
    onOpen: (SettingsSearchResult) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "quick_label", contentType = "label") {
            AppText(
                text = "直达设置",
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
            )
        }
        items(results, key = { "quick_${it.settingId}" }, contentType = { "quick_setting" }) { result ->
            AssistantQuickSettingChip(
                result = result,
                settingsState = settingsState,
                onClick = { onOpen(result) },
            )
        }
    }
}

@Composable
private fun AssistantQuickSettingChip(
    result: SettingsSearchResult,
    settingsState: SettingsUiState,
    onClick: () -> Unit,
) {
    val visual = rememberSettingsEntryVisual(result.target)
    val currentValue = rememberSettingsSearchCurrentValue(result, settingsState)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.22f)),
        modifier = Modifier.heightIn(min = 40.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            val iconResId = visual.iconResId
            val iconVector = visual.icon
            if (iconResId != null) {
                AppIcon(
                    painter = painterResource(id = iconResId),
                    contentDescription = null,
                    tint = visual.iconTint,
                    modifier = Modifier.size(16.dp),
                )
            } else if (iconVector != null) {
                AppIcon(
                    imageVector = iconVector,
                    contentDescription = null,
                    tint = visual.iconTint,
                    modifier = Modifier.size(16.dp),
                )
            }
            AppText(
                text = result.title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = AppContentColors.primaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (currentValue.isNotBlank()) {
                AppText(
                    text = "· $currentValue",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AppIcon(
                imageVector = rememberSettingsVector(R.drawable.ph_caret_right_24, R.drawable.ms_keyboard_arrow_right_24),
                contentDescription = null,
                tint = AppContentColors.secondaryText(),
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun AssistantAttachedImagesStrip(
    images: List<AiImageAttachment>,
    enabled: Boolean,
    onPreview: (Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(images, key = { idx, img -> "${idx}_${img.byteSize}_${img.width}" }) { index, attachment ->
            val bitmap = remember(attachment.base64Data) {
                runCatching {
                    val bytes = Base64.decode(attachment.base64Data, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
            Box(modifier = Modifier.size(56.dp)) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "预览已附带图片 ${index + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                            .border(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .clickable(role = Role.Image) { onPreview(index) },
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.68f))
                        .clickable(enabled = enabled, role = Role.Button, onClick = { onRemove(index) })
                        .semantics { contentDescription = "移除图片 ${index + 1}" },
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = rememberSettingsVector(R.drawable.ph_x_24, R.drawable.ms_close_24),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantComposerCapsule(
    draft: String,
    generating: Boolean,
    configured: Boolean,
    canSend: Boolean,
    attachedImages: List<AiImageAttachment>,
    attachingImage: Boolean,
    canAttachMoreImages: Boolean,
    personalContext: PersonalContextAttachment?,
    loadingPersonalContext: Boolean,
    ephemeralSession: Boolean,
    reasoningEffort: AiReasoningEffort,
    hasSkills: Boolean,
    pinnedSkill: AiSkill?,
    onEdit: (String) -> Unit,
    onPickImage: () -> Unit,
    onRemoveAttachedImage: (Int) -> Unit,
    onPreviewAttachedImage: (Int) -> Unit,
    onOpenPersonalContextPicker: () -> Unit,
    onOpenPersonalContextPreview: () -> Unit,
    onClearPersonalContext: () -> Unit,
    onToggleEphemeralSession: () -> Unit,
    onOpenReasoningPicker: () -> Unit,
    onOpenSkillPicker: () -> Unit,
    onClearPinnedSkill: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onConfigure: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val accent = AppContentColors.accent()
    val borderColor = if (focused) accent.copy(alpha = 0.65f) else AppSurfaceTokens.outline().copy(alpha = 0.24f)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = AppContentColors.primaryText())

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = AppSurfaceTokens.surfaceContainerHigh(),
        border = BorderStroke(if (focused) 1.25.dp else 0.75.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AssistantPersonalContextStrip(
                attachment = personalContext,
                loading = loadingPersonalContext,
                ephemeralSession = ephemeralSession,
                enabled = !generating,
                onPreview = onOpenPersonalContextPreview,
                onClearAttachment = onClearPersonalContext,
                onToggleEphemeral = onToggleEphemeralSession,
            )
            if (attachedImages.isNotEmpty()) {
                AssistantAttachedImagesStrip(
                    images = attachedImages,
                    enabled = !generating,
                    onPreview = onPreviewAttachedImage,
                    onRemove = onRemoveAttachedImage,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 15.dp, end = 15.dp, top = 11.dp, bottom = 2.dp),
            ) {
                if (draft.isEmpty()) {
                    AppText(
                        text = when {
                            !configured -> "先配置模型与 API Key 即可开始自由对话…"
                            personalContext != null -> "直接发送将解读「${personalContext.source.title}」，或输入你想问的…"
                            else -> "随便问、附带个人数据解读，或让我查改设置…"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppContentColors.secondaryText().copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onEdit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 24.dp)
                        .onFocusChanged { focused = it.isFocused },
                    textStyle = textStyle,
                    cursorBrush = SolidColor(accent),
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(
                        imeAction = if (configured) ImeAction.Send else ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 8.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (configured) {
                        AppIconButton(
                            onClick = onPickImage,
                            enabled = !generating && !attachingImage && canAttachMoreImages,
                            modifier = Modifier.size(40.dp),
                        ) {
                            AppIcon(
                                imageVector = rememberSettingsVector(R.drawable.ph_image_24, R.drawable.ms_image_24),
                                contentDescription = if (attachingImage) "正在处理图片" else "添加图片",
                                tint = if (!generating && canAttachMoreImages) AppContentColors.secondaryText() else AppContentColors.disabled(),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Surface(
                            onClick = onOpenPersonalContextPicker,
                            enabled = !generating,
                            shape = RoundedCornerShape(14.dp),
                            color = if (personalContext != null) {
                                accent.copy(alpha = 0.14f)
                            } else {
                                AppSurfaceTokens.surfaceContainer()
                            },
                            modifier = Modifier.heightIn(min = 32.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                AppIcon(
                                    imageVector = rememberSettingsVector(R.drawable.ph_user_circle_24, R.drawable.ms_person_24),
                                    contentDescription = null,
                                    tint = if (personalContext != null) accent else AppContentColors.secondaryText(),
                                    modifier = Modifier.size(14.dp),
                                )
                                AppText(
                                    text = personalContext?.source?.shortLabel ?: "个人数据",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (personalContext != null) accent else AppContentColors.secondaryText(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        val reasoningCustomized = reasoningEffort != AiReasoningEffort.AUTO
                        Surface(
                            onClick = onOpenReasoningPicker,
                            enabled = !generating,
                            shape = RoundedCornerShape(14.dp),
                            color = if (reasoningCustomized) {
                                accent.copy(alpha = 0.14f)
                            } else {
                                AppSurfaceTokens.surfaceContainer()
                            },
                            modifier = Modifier.heightIn(min = 32.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                AppIcon(
                                    imageVector = rememberSettingsVector(R.drawable.ph_sliders_24, R.drawable.ms_tune_24),
                                    contentDescription = null,
                                    tint = if (reasoningCustomized) accent else AppContentColors.secondaryText(),
                                    modifier = Modifier.size(14.dp),
                                )
                                AppText(
                                    text = "思考·${reasoningEffort.shortLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (reasoningCustomized) accent else AppContentColors.secondaryText(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (hasSkills) {
                            Surface(
                                onClick = onOpenSkillPicker,
                                enabled = !generating,
                                shape = RoundedCornerShape(14.dp),
                                color = if (pinnedSkill != null) {
                                    accent.copy(alpha = 0.14f)
                                } else {
                                    AppSurfaceTokens.surfaceContainer()
                                },
                                modifier = Modifier.heightIn(min = 32.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    AppIcon(
                                        imageVector = settingsAssistantIcon(),
                                        contentDescription = null,
                                        tint = if (pinnedSkill != null) accent else AppContentColors.secondaryText(),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    AppText(
                                        text = pinnedSkill?.name ?: "技能",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (pinnedSkill != null) accent else AppContentColors.secondaryText(),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (pinnedSkill != null && !generating) {
                                        AppIcon(
                                            imageVector = rememberSettingsVector(R.drawable.ph_x_24, R.drawable.ms_close_24),
                                            contentDescription = "取消固定技能",
                                            tint = accent,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable(role = Role.Button, onClick = onClearPinnedSkill),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (draft.isNotEmpty() && !generating) {
                        AppIconButton(
                            onClick = { onEdit("") },
                            modifier = Modifier.size(38.dp),
                        ) {
                            AppIcon(
                                imageVector = rememberSettingsVector(R.drawable.ph_x_24, R.drawable.ms_close_24),
                                contentDescription = "清空输入",
                                tint = AppContentColors.secondaryText(),
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
                when {
                    generating -> Surface(
                        onClick = onStop,
                        shape = RoundedCornerShape(20.dp),
                        color = AppContentColors.error().copy(alpha = 0.14f),
                        modifier = Modifier.heightIn(min = 38.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AppIcon(
                                imageVector = rememberSettingsVector(R.drawable.ph_stop_circle_24, R.drawable.ms_stop_circle_24),
                                contentDescription = null,
                                tint = AppContentColors.error(),
                                modifier = Modifier.size(18.dp),
                            )
                            AppText(
                                text = stringResource(R.string.settings_ai_assistant_stop),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = AppContentColors.error(),
                            )
                        }
                    }
                    !configured -> AppButton(
                        onClick = onConfigure,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        modifier = Modifier.heightIn(min = 38.dp),
                    ) {
                        AppText(stringResource(R.string.settings_ai_assistant_configure))
                    }
                    else -> Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = canSend,
                                role = Role.Button,
                                onClick = onSend,
                            )
                            .semantics { contentDescription = "发送" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) accent else AppSurfaceTokens.surfaceContainer(),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(
                                imageVector = rememberSettingsVector(R.drawable.ph_arrow_up_24, R.drawable.ms_keyboard_arrow_up_24),
                                contentDescription = null,
                                tint = if (canSend) AppContentColors.onAccent() else AppContentColors.disabled(),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantPlanFeedbackBanner(
    feedback: AssistantPlanFeedback,
    busy: Boolean,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val text = feedback.rawMessage?.takeIf { it.isNotBlank() }
        ?: if (feedback.messageRes != 0) stringResource(feedback.messageRes) else ""
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (feedback.isError) {
            AppContentColors.error().copy(alpha = 0.12f)
        } else {
            AppSurfaceTokens.surfaceContainer()
        },
        border = BorderStroke(
            0.75.dp,
            if (feedback.isError) AppContentColors.error().copy(alpha = 0.3f)
            else AppSurfaceTokens.outline().copy(alpha = 0.22f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppText(
                text = text,
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = if (feedback.isError) AppContentColors.error() else AppContentColors.primaryText(),
            )
            if (feedback.canUndo) {
                AppTextButton(
                    onClick = onUndo,
                    enabled = !busy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 40.dp),
                ) {
                    AppText(stringResource(R.string.settings_ai_action_undo))
                }
            }
            AppIconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_x_24, R.drawable.ms_close_24),
                    contentDescription = stringResource(R.string.settings_ai_action_dismiss),
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantTurnCard(
    turn: AssistantTurn,
    config: SettingsAssistantModelConfig?,
    ephemeralSession: Boolean,
    canRetry: Boolean,
    canSwitchModel: Boolean,
    planBusy: Boolean,
    onRetry: () -> Unit,
    onRegenerate: () -> Unit,
    onSwitchModelRegenerate: () -> Unit,
    onRestore: ((String) -> Unit)?,
    onOpenSetting: (SettingsSearchResult) -> Unit,
    onPreviewNativeSetting: (String, String?) -> Unit,
    onOpenProposedPlan: (AssistantChangePlan) -> Unit,
    onOpenOrganizationPlan: (PersonalOrganizationPlan) -> Unit,
    onToggleEphemeralSession: () -> Unit,
    onApprovePersonalContextAuth: (PersonalContextGranularity, Boolean) -> Unit,
    onCancelPersonalContextAuth: () -> Unit,
    onPlayVideos: (List<AssistantVideo>, Boolean) -> Unit,
    onIntelligentUiAction: (IntelligentUiAction) -> Unit,
) {
    val context = LocalContext.current
    val accent = AppContentColors.accent()
    val codeBg = AppSurfaceTokens.surfaceContainerHigh()
    var copied by remember(turn.id, turn.answer) { mutableStateOf(false) }
    var showToolTrace by remember(turn.id) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            modifier = Modifier.align(Alignment.End).widthIn(max = 460.dp),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
            color = AppSurfaceTokens.primaryContainer(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (turn.attachedImageCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AppIcon(
                            imageVector = rememberSettingsVector(R.drawable.ph_image_24, R.drawable.ms_image_24),
                            contentDescription = null,
                            tint = AppSurfaceTokens.onPrimaryContainer().copy(alpha = 0.78f),
                            modifier = Modifier.size(14.dp),
                        )
                        AppText(
                            text = "已附带 ${turn.attachedImageCount} 张图片",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppSurfaceTokens.onPrimaryContainer().copy(alpha = 0.78f),
                        )
                    }
                }
                turn.attachedPersonalContextLabel?.takeIf { it.isNotBlank() }?.let { personalLabel ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AppIcon(
                            imageVector = rememberSettingsVector(R.drawable.ph_shield_check_24, R.drawable.ms_shield_24),
                            contentDescription = null,
                            tint = AppSurfaceTokens.onPrimaryContainer().copy(alpha = 0.82f),
                            modifier = Modifier.size(14.dp),
                        )
                        AppText(
                            text = personalLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppSurfaceTokens.onPrimaryContainer().copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                AppText(
                    text = turn.question,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppSurfaceTokens.onPrimaryContainer(),
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AssistantReplyHeader(turn = turn, config = config)
            if (turn.reasoning.isNotBlank()) {
                AssistantReasoningBlock(
                    reasoning = turn.reasoning,
                    isStreamingReasoning = turn.status == AssistantStatus.GENERATING && turn.answer.isEmpty(),
                )
            }
            if (turn.toolActivities.isNotEmpty()) {
                AssistantToolTraceCard(
                    activities = turn.toolActivities,
                    expanded = showToolTrace,
                    onToggle = { showToolTrace = !showToolTrace },
                )
            }
            turn.videoCard?.let { card ->
                AssistantVideoResults(card, onPlayVideos)
            } ?: if (turn.personalVideoCardOmitted) {
                AppText(
                    text = "本轮个人明细视频卡片未写入本地历史",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
            } else Unit
            if (turn.liveWidgets.isNotEmpty()) {
                turn.liveWidgets.forEachIndexed { idx, spec ->
                    AssistantIntelligentUiCard(
                        spec = spec,
                        stateKey = "turn_${turn.id}_tool_widget_$idx",
                        planBusy = planBusy,
                        onAction = onIntelligentUiAction,
                    )
                }
            }
            if (turn.answer.isNotEmpty() || turn.status == AssistantStatus.GENERATING) {
                AssistantMarkdownContent(
                    markdown = turn.answer,
                    accentColor = accent,
                    codeBgColor = codeBg,
                    isStreaming = turn.status == AssistantStatus.GENERATING && turn.answer.isNotEmpty(),
                    turnStateKey = "turn_${turn.id}",
                    planBusy = planBusy,
                    onIntelligentUiAction = onIntelligentUiAction,
                )
            }
            if (turn.status != AssistantStatus.GENERATING && turn.proposedPlan != null) {
                AssistantProposedPlanCard(
                    plan = turn.proposedPlan,
                    planStatus = turn.planStatus,
                    planBusy = planBusy,
                    onOpenPlan = { onOpenProposedPlan(turn.proposedPlan) },
                )
            }
            if (turn.status != AssistantStatus.GENERATING && turn.proposedOrganizationPlan != null) {
                AssistantPersonalOrganizationPlanCard(
                    plan = turn.proposedOrganizationPlan,
                    status = turn.organizationPlanStatus,
                    busy = planBusy,
                    onOpenPlan = { onOpenOrganizationPlan(turn.proposedOrganizationPlan) },
                )
            }
            if (turn.status != AssistantStatus.GENERATING && turn.pendingPersonalContextRequest != null) {
                AssistantPersonalContextAuthCard(
                    request = turn.pendingPersonalContextRequest,
                    endpoint = config?.endpoint.orEmpty(),
                    ephemeralSession = ephemeralSession,
                    busy = planBusy || !canRetry,
                    onToggleEphemeral = onToggleEphemeralSession,
                    onApprove = onApprovePersonalContextAuth,
                    onCancel = onCancelPersonalContextAuth,
                )
            }
            if (turn.truncated) {
                AppText(
                    stringResource(R.string.settings_ai_assistant_truncated_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            if (turn.includedPluginSummary) {
                AppText(
                    stringResource(R.string.settings_ai_assistant_plugin_context_used),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            turn.errorRes?.let { AppText(stringResource(it), style = MaterialTheme.typography.bodySmall, color = AppContentColors.error()) }
            if (turn.status != AssistantStatus.GENERATING && turn.relatedActions.isNotEmpty()) {
                AssistantTurnActionsRow(
                    question = turn.question,
                    actions = turn.relatedActions,
                    hasProposedPlan = turn.proposedPlan != null,
                    planBusy = planBusy,
                    onOpenSetting = onOpenSetting,
                    onPreviewNativeSetting = onPreviewNativeSetting,
                )
            }
            AssistantTurnFooterBar(
                turn = turn,
                copied = copied,
                canRetry = canRetry,
                canSwitchModel = canSwitchModel,
                canRestore = onRestore != null,
                onCopy = {
                    if (copyAssistantAnswer(context, turn.answer)) copied = true
                },
                onRetry = onRetry,
                onRegenerate = onRegenerate,
                onSwitchModelRegenerate = onSwitchModelRegenerate,
                onRestore = { onRestore?.invoke(turn.question) },
            )
        }
    }
}

@Composable
private fun AssistantReplyHeader(
    turn: AssistantTurn,
    config: SettingsAssistantModelConfig?,
) {
    val accent = AppContentColors.accent()
    val vendor = remember(turn.modelLabel, config?.provider, config?.endpoint, config?.model) {
        val labelModel = turn.modelLabel.substringAfter("·", "").trim()
        when {
            labelModel.isNotEmpty() -> inferAiModelVendor(labelModel, config?.provider ?: AssistantProvider.CUSTOM)
            config?.isReady == true -> inferAiProviderSlotVendor(config.provider, config.endpoint, config.model)
            else -> null
        }
    }
    val statusLabel = when {
        turn.status == AssistantStatus.GENERATING && !turn.activeToolHint.isNullOrBlank() ->
            turn.activeToolHint
        turn.status == AssistantStatus.GENERATING && turn.thinking && turn.answer.isEmpty() ->
            stringResource(R.string.settings_ai_assistant_thinking)
        turn.status == AssistantStatus.GENERATING -> stringResource(R.string.settings_ai_assistant_asking)
        turn.status == AssistantStatus.STOPPED -> stringResource(R.string.settings_ai_assistant_stopped)
        turn.status == AssistantStatus.FAILED -> stringResource(R.string.settings_ai_assistant_interrupted)
        turn.modelLabel.isNotBlank() -> turn.modelLabel
        else -> "BiliPai AI"
    }
    val statusColor = when (turn.status) {
        AssistantStatus.FAILED -> AppContentColors.error()
        AssistantStatus.STOPPED -> AppContentColors.secondaryText()
        AssistantStatus.GENERATING -> accent
        AssistantStatus.COMPLETE -> AppContentColors.primaryText()
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (vendor != null) {
            AiProviderLogoBadge(vendor = vendor, size = 20.dp)
        } else {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(AppSurfaceTokens.primaryContainer()),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    imageVector = settingsAssistantIcon(),
                    contentDescription = null,
                    tint = AppSurfaceTokens.onPrimaryContainer(),
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        AppText(
            text = statusLabel,
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = statusColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (turn.loadedSkills.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = AppSurfaceTokens.surfaceContainerHigh(),
            ) {
                AppText(
                    text = turn.loadedSkills.joinToString("·"),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun AssistantToolTraceCard(
    activities: List<String>,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(12.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_sliders_24, R.drawable.ms_tune_24),
                    contentDescription = null,
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(15.dp),
                )
                AppText(
                    text = "原生设置工具已核对 ${activities.size} 步",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.weight(1f),
                )
                AppIcon(
                    imageVector = if (expanded) {
                        rememberSettingsVector(R.drawable.ph_caret_up_24, R.drawable.ms_keyboard_arrow_up_24)
                    } else {
                        rememberSettingsVector(R.drawable.ph_caret_down_24, R.drawable.ms_keyboard_arrow_down_24)
                    },
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(15.dp),
                )
            }
            if (expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    activities.forEach { step ->
                        AppText(
                            text = "· $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantTurnFooterBar(
    turn: AssistantTurn,
    copied: Boolean,
    canRetry: Boolean,
    canSwitchModel: Boolean,
    canRestore: Boolean,
    onCopy: () -> Unit,
    onRetry: () -> Unit,
    onRegenerate: () -> Unit,
    onSwitchModelRegenerate: () -> Unit,
    onRestore: () -> Unit,
) {
    val showCopy = turn.answer.isNotEmpty() && turn.status != AssistantStatus.GENERATING
    val showRetry = canRetry && (turn.status == AssistantStatus.FAILED || turn.status == AssistantStatus.STOPPED)
    val showRegenerate = canRetry && turn.status == AssistantStatus.COMPLETE
    val showSwitchModel = canSwitchModel && turn.status != AssistantStatus.GENERATING
    val showRestore = canRestore && turn.status != AssistantStatus.GENERATING
    if (!showCopy && !showRetry && !showRegenerate && !showSwitchModel && !showRestore) return
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (showCopy) {
            AssistantMiniActionButton(
                icon = if (copied) {
                    rememberSettingsVector(R.drawable.ph_check_24, R.drawable.ms_check_24)
                } else {
                    rememberSettingsVector(R.drawable.ph_copy_24, R.drawable.ms_content_copy_24)
                },
                label = stringResource(
                    if (copied) R.string.settings_ai_assistant_copied
                    else R.string.settings_ai_assistant_copy,
                ),
                tint = if (copied) AppContentColors.accent() else AppContentColors.secondaryText(),
                onClick = onCopy,
            )
        }
        if (showRetry) {
            AssistantMiniActionButton(
                icon = rememberSettingsVector(R.drawable.ph_arrows_clockwise_24, R.drawable.ms_refresh_24),
                label = stringResource(R.string.settings_ai_assistant_retry),
                tint = AppContentColors.accent(),
                onClick = onRetry,
            )
        }
        if (showRegenerate) {
            AssistantMiniActionButton(
                icon = rememberSettingsVector(R.drawable.ph_arrows_clockwise_24, R.drawable.ms_refresh_24),
                label = "重新生成",
                tint = AppContentColors.secondaryText(),
                onClick = onRegenerate,
            )
        }
        if (showSwitchModel) {
            AssistantMiniActionButton(
                icon = rememberSettingsVector(R.drawable.ph_arrows_left_right_24, R.drawable.ms_swap_horiz_24),
                label = "换模型重答",
                tint = AppContentColors.secondaryText(),
                onClick = onSwitchModelRegenerate,
            )
        }
        if (showRestore) {
            AssistantMiniActionButton(
                icon = rememberSettingsVector(R.drawable.ph_pencil_line_24, R.drawable.ms_edit_note_24),
                label = if (turn.status == AssistantStatus.COMPLETE) "重新编辑提问" else stringResource(R.string.settings_ai_assistant_restore),
                tint = AppContentColors.secondaryText(),
                onClick = onRestore,
            )
        }
    }
}

@Composable
private fun AssistantMiniActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    AppTextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = Modifier.heightIn(min = 36.dp),
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(5.dp))
        AppText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
    }
}

@Composable
private fun AssistantReasoningBlock(
    reasoning: String,
    isStreamingReasoning: Boolean,
) {
    var expanded by remember(isStreamingReasoning) { mutableStateOf(isStreamingReasoning) }
    Surface(
        onClick = { expanded = !expanded },
        shape = RoundedCornerShape(12.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppIcon(
                    imageVector = settingsAssistantIcon(),
                    contentDescription = null,
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(15.dp),
                )
                AppText(
                    text = if (isStreamingReasoning) "深度思考中…" else "思考过程（${reasoning.length} 字）",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.weight(1f),
                )
                AppIcon(
                    imageVector = if (expanded) {
                        rememberSettingsVector(R.drawable.ph_caret_up_24, R.drawable.ms_keyboard_arrow_up_24)
                    } else {
                        rememberSettingsVector(R.drawable.ph_caret_down_24, R.drawable.ms_keyboard_arrow_down_24)
                    },
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(15.dp),
                )
            }
            if (expanded) {
                SelectionContainer {
                    AppText(
                        text = reasoning,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantProposedPlanCard(
    plan: AssistantChangePlan,
    planStatus: AssistantChangePlanStatus,
    planBusy: Boolean,
    onOpenPlan: () -> Unit,
) {
    val actionableCount = plan.actionableItems.size
    val statusBadge = when (planStatus) {
        AssistantChangePlanStatus.PROPOSED -> if (actionableCount > 0) "待确认" else "无需变更"
        AssistantChangePlanStatus.APPLIED -> "已应用"
        AssistantChangePlanStatus.UNDONE -> "已撤销"
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = "建议的设置变更（${plan.items.size} 项）",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                AppText(
                    text = statusBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (planStatus == AssistantChangePlanStatus.APPLIED) AppContentColors.accent() else AppContentColors.secondaryText(),
                )
            }
            plan.items.forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val valueLine = when {
                        item.unavailableReason != null -> "${item.title} · 暂不可用（${item.unavailableReason}）"
                        item.alreadyAtTarget -> "${item.title} · 已是「${item.targetDisplayValue}」"
                        else -> "${item.title}：${item.currentDisplayValue} → ${item.targetDisplayValue}"
                    }
                    AppText(
                        text = valueLine,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (item.unavailableReason != null) AppContentColors.error() else AppContentColors.primaryText(),
                    )
                    item.coupledHint?.let { hint ->
                        AppText(
                            text = "联动：$hint",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.accent(),
                        )
                    }
                }
            }
            if (actionableCount > 0 && planStatus != AssistantChangePlanStatus.APPLIED) {
                AppButton(
                    enabled = !planBusy,
                    onClick = onOpenPlan,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                ) {
                    AppText(
                        if (actionableCount > 1) "确认并应用 $actionableCount 项设置"
                        else "确认并应用修改"
                    )
                }
            } else if (planStatus == AssistantChangePlanStatus.APPLIED) {
                AppOutlinedButton(
                    enabled = !planBusy,
                    onClick = onOpenPlan,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                ) {
                    AppText("查看当前设置差异")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantTurnActionsRow(
    question: String,
    actions: List<SettingsSearchResult>,
    hasProposedPlan: Boolean,
    planBusy: Boolean,
    onOpenSetting: (SettingsSearchResult) -> Unit,
    onPreviewNativeSetting: (String, String?) -> Unit,
) {
    val intentBool = remember(question) { detectAssistantToggleIntent(question) }
    val primaryNativeControl = remember(actions, hasProposedPlan) {
        if (hasProposedPlan) null
        else actions.firstNotNullOfOrNull { NativeSettingsAssistantRegistry.findControl(it.settingId) }
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (primaryNativeControl != null) {
            val targetRaw = if (primaryNativeControl.valueKind is NativeSettingValueKind.BooleanKind && intentBool != null) {
                intentBool.toString()
            } else {
                null
            }
            AppButton(
                enabled = !planBusy,
                onClick = { onPreviewNativeSetting(primaryNativeControl.settingId, targetRaw) },
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                AppText(
                    "修改「${primaryNativeControl.title}」",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions.take(3).forEach { result ->
            AppOutlinedButton(
                onClick = { onOpenSetting(result) },
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                AppText(
                    stringResource(R.string.settings_ai_action_open_fmt, result.title),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun copyAssistantAnswer(context: Context, text: String): Boolean {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    clipboard.setPrimaryClip(ClipData.newPlainText("BiliPai AI Assistant", text))
    return true
}

private fun openAssistantResult(result: SettingsSearchResult, question: String, navigate: (BiliPaiNavKey) -> Unit) {
    if (result.settingId == SETTINGS_ASSISTANT_SETTING_ID) return
    val target = resolveSettingsSearchNavigation(result) ?: return
    if (result.settingId == PROCESS_MEMORY_SETTING_ID) SettingsSearchFocusController.clear()
    else SettingsSearchFocusController.submit(
        result.target, result.focusId, result.settingId.takeUnless { it.startsWith("legacy.") }, query = question,
    )
    navigate(target)
}
