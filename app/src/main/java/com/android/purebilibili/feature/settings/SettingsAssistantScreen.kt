package com.android.purebilibili.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.android.purebilibili.core.ui.components.AppCheckbox
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.R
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
import com.android.purebilibili.feature.plugin.bpx.formatBpxMarkdown
import com.android.purebilibili.feature.settings.screen.rememberSettingsSearchResults
import com.android.purebilibili.feature.settings.ui.LocalSettingsBottomContentPadding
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
) {
    val enabled = assistantEnabled()
    val assistant = if (enabled == true) viewModel<SettingsAssistantViewModel>() else null
    val state = assistant?.state?.collectAsStateWithLifecycle()?.value
    var confirmNewChat by remember(state?.generation, state?.config, enabled) { mutableStateOf(false) }
    var showCatalog by rememberSaveable { mutableStateOf(false) }
    val configTarget = BiliPaiNavKey.BuiltinPluginSettings(BuiltinPluginIds.SETTINGS_ASSISTANT)
    val foldable = rememberFoldableUnfoldEffectSupported(adaptiveInfo = LocalAppWindowAdaptiveInfo.current)
    SettingsPageScaffold(
        title = stringResource(R.string.settings_ai_assistant_title),
        onBack = onBack,
        backContentDescription = stringResource(R.string.common_back),
        bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        scrollHost = SettingsPageScrollHost.External,
        modifier = Modifier.imePadding(),
        actions = {
            AppIconButton(onClick = { showCatalog = true }, modifier = Modifier.size(48.dp)) {
                AppIcon(
                    rememberSettingsVector(R.drawable.ph_book_open_24, R.drawable.ms_list_alt_24),
                    stringResource(R.string.settings_ai_catalog_title),
                )
            }
            if (state != null) {
                if (state.turns.isNotEmpty()) {
                    AppIconButton(onClick = { confirmNewChat = true }, modifier = Modifier.size(48.dp)) {
                        AppIcon(
                            rememberSettingsVector(R.drawable.ph_plus_24, R.drawable.ms_add_24),
                            stringResource(R.string.settings_ai_assistant_new_chat),
                        )
                    }
                }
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
            val settingsState by settings.state.collectAsStateWithLifecycle()
            AssistantChat(
                state = state,
                settingsState = settingsState,
                modifier = inset,
                onEdit = assistant::edit,
                onStop = assistant::stop,
                onAsk = { question, results ->
                    assistant.ask(question, results, results.toContextEntries(settingsState))
                },
                onRetry = { turn, results, entries ->
                    assistant.retry(turn.id, results, entries)
                },
                onPreviewToggle = { actionId, target ->
                    assistant.requestPlan(actionId, target)
                },
                onUndoPlan = assistant::undoLastPlan,
                onDismissPlanFeedback = assistant::dismissPlanFeedback,
                onOpenCatalog = { showCatalog = true },
                onConfigure = { onNavigate(configTarget) },
                onNavigate = onNavigate,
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
    state?.preview?.let { preview ->
        if (assistant != null) {
            AssistantSendDialog(preview, assistant::dismissPreview, assistant::confirmSend)
        }
    }
    state?.pendingPlan?.let { plan ->
        if (assistant != null) {
            AssistantSettingPlanDialog(
                plan = plan,
                busy = state.planBusy,
                onDismiss = assistant::dismissPendingPlan,
                onConfirm = assistant::confirmPendingPlan,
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
private fun AssistantSettingPlanDialog(
    plan: AssistantSettingPlan,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val title = stringResource(plan.actionId.titleRes)
    val oldLabel = stringResource(if (plan.expectedValue) R.string.pb_sub_opt_on else R.string.pb_sub_opt_off)
    val newLabel = stringResource(if (plan.targetValue) R.string.pb_sub_opt_on else R.string.pb_sub_opt_off)
    val hasChange = plan.expectedValue != plan.targetValue
    val effect = stringResource(if (plan.targetValue) plan.actionId.enableEffectRes else plan.actionId.disableEffectRes)
    AppAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { AppText(stringResource(R.string.settings_ai_action_preview_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(title, style = MaterialTheme.typography.titleSmall)
                if (hasChange) {
                    AppText("$oldLabel → $newLabel", color = AppContentColors.accent())
                    AppText(effect, style = MaterialTheme.typography.bodyMedium, color = AppContentColors.secondaryText())
                    if (plan.actionId == AssistantToggleActionId.BACKGROUND_PLAYBACK && plan.targetValue && plan.coupledStopExitValue == true) {
                        AppText(
                            stringResource(R.string.settings_ai_action_bg_play_coupled_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                } else {
                    AppText(
                        stringResource(R.string.settings_ai_action_already_state_fmt, newLabel),
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        },
        confirmButton = {
            if (hasChange) {
                AppDialogAction(onClick = onConfirm, enabled = !busy) {
                    AppText(stringResource(R.string.settings_ai_action_apply))
                }
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss, enabled = !busy) {
                AppText(stringResource(if (hasChange) R.string.common_cancel else R.string.settings_ai_action_dismiss))
            }
        },
    )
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
private fun AssistantSendDialog(
    preview: AssistantSendPreview,
    dismiss: () -> Unit,
    confirm: (AssistantSendPreview, Boolean, Boolean) -> Unit,
) {
    var history by remember(preview) { mutableStateOf(preview.history.isNotEmpty()) }
    var plugins by remember(preview) { mutableStateOf(false) }
    val blocked = remember(preview, history, plugins) {
        containsAssistantSecret(
            preview.question, if (history) preview.history else emptyList(),
            preview.entries, if (plugins) preview.pluginSummary else "",
        )
    }
    AppAlertDialog(
        onDismissRequest = dismiss,
        title = { AppText(stringResource(R.string.settings_ai_preview_title)) },
        text = {
            Column(
                Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (blocked) {
                    AppText(stringResource(R.string.settings_ai_preview_secret), color = MaterialTheme.colorScheme.error)
                }
                AppText(preview.config.endpoint, style = MaterialTheme.typography.bodySmall)
                AppText(preview.config.model)
                if (!blocked) AppText(preview.question)
                if (preview.history.isNotEmpty()) {
                    AssistantPreviewOption(
                        stringResource(R.string.settings_ai_preview_history, preview.history.size), history,
                    ) { history = it }
                }
                if (preview.pluginSummary.isNotBlank()) {
                    AssistantPreviewOption(stringResource(R.string.settings_ai_preview_plugins), plugins) { plugins = it }
                    if (plugins && !blocked) AppText(preview.pluginSummary, style = MaterialTheme.typography.bodySmall)
                }
                if (!blocked && preview.entries.isNotEmpty()) {
                    AppText(stringResource(R.string.settings_ai_preview_settings))
                    preview.entries.forEach {
                        AppText(listOf(it.title, it.currentValue, it.subtitle).filter(String::isNotBlank).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = { confirm(preview, history, plugins) }, enabled = !blocked) {
                AppText(stringResource(R.string.settings_ai_assistant_ask))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = dismiss) { AppText(stringResource(R.string.common_cancel)) }
        },
    )
}

@Composable
private fun AssistantPreviewOption(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppCheckbox(checked = checked, onCheckedChange = null)
        AppText(label, modifier = Modifier.padding(start = 8.dp))
    }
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

@Composable
private fun AssistantChat(
    state: SettingsAssistantUiState,
    settingsState: SettingsUiState,
    modifier: Modifier,
    onEdit: (String) -> Unit,
    onStop: () -> Unit,
    onAsk: (String, List<SettingsSearchResult>) -> Unit,
    onRetry: (AssistantTurn, List<SettingsSearchResult>, List<SettingsAssistantContextEntry>) -> Unit,
    onPreviewToggle: (AssistantToggleActionId, Boolean?) -> Unit,
    onUndoPlan: () -> Unit,
    onDismissPlanFeedback: () -> Unit,
    onOpenCatalog: () -> Unit,
    onConfigure: () -> Unit,
    onNavigate: (BiliPaiNavKey) -> Unit,
) {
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
    val configured = state.config?.hasApiKey == true
    val typing = question.isNotEmpty()
    val canSend = configured && typing && !state.generating && results != null
    var expanded by rememberSaveable(last?.id) { mutableStateOf(false) }
    val showDockMatches = last != null && (typing || (expanded && !state.generating))
    val isMcp = search.contains("mcp", true) || search.contains("模型上下文")
    val send: () -> Unit = {
        if (canSend) {
            keyboard?.hide()
            onAsk(question, results.orEmpty())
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
    // Only follow a newly started turn; never jump away when typing a follow-up question.
    var visibleTurn by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(last?.id) {
        if (last != null && visibleTurn != last.id) list.scrollToItem(0)
        visibleTurn = last?.id
    }
    Column(modifier.fillMaxSize().padding(bottom = LocalSettingsBottomContentPadding.current)) {
        AssistantPreviewLine(state.config)
        AppLazyColumn(
            state = list,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            reverseLayout = last != null,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top),
        ) {
            if (last != null) {
                items(state.turns.asReversed(), key = { it.id }, contentType = { "turn" }) { turn ->
                    AssistantTurnCard(
                        turn = turn,
                        canRetry = configured && !state.generating,
                        planBusy = state.planBusy,
                        onRetry = { retryTurn(turn) },
                        onRestore = if (!state.generating && state.draft.isBlank()) onEdit else null,
                        onOpenSetting = { result -> openResult(result) },
                        onPreviewToggle = onPreviewToggle,
                    )
                }
            } else {
                if (typing) {
                    if (isMcp) {
                        item(key = "mcp", contentType = "hint") {
                            AppText(stringResource(R.string.settings_ai_assistant_mcp_summary))
                        }
                    }
                    if (results == null || (results.isEmpty() && !isMcp)) {
                        item(key = "search", contentType = "hint") {
                            AppText(
                                stringResource(
                                    if (results == null) R.string.w16a_calculating_dots
                                    else R.string.settings_ai_assistant_empty,
                                ),
                            )
                        }
                    }
                    items(results.orEmpty(), key = { it.settingId }, contentType = { "setting" }) { result ->
                        SettingsSearchResultRow(result, settingsState, search) { openResult(result) }
                    }
                } else {
                    item(key = "intro", contentType = "intro") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            AppText(
                                stringResource(R.string.settings_ai_assistant_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppContentColors.secondaryText(),
                            )
                            AssistantSuggestions(onEdit)
                            AppPreferenceGroup {
                                AppPreference(
                                    title = stringResource(R.string.settings_ai_catalog_title),
                                    subtitle = stringResource(R.string.settings_ai_catalog_entry_summary),
                                    onClick = onOpenCatalog,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (last != null && !typing && !state.generating && (!results.isNullOrEmpty() || isMcp)) {
            AppTextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.padding(horizontal = 12.dp).heightIn(min = 48.dp),
            ) {
                AppText(
                    stringResource(
                        if (expanded) R.string.settings_ai_assistant_collapse
                        else R.string.settings_ai_assistant_related,
                    ),
                )
            }
        }
        if (showDockMatches) {
            AssistantDockedMatches(
                results = results,
                settingsState = settingsState,
                query = search,
                isMcp = isMcp,
                onOpen = openResult,
            )
        }
        if (typing && last == null && configured) {
            AppText(
                stringResource(R.string.settings_ai_assistant_subtitle),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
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
        AssistantComposer(
            draft = state.draft,
            generating = state.generating,
            configured = configured,
            canSend = canSend,
            onEdit = onEdit,
            onSend = send,
            onStop = onStop,
            onConfigure = onConfigure,
        )
    }
}

@Composable
private fun AssistantDockedMatches(
    results: List<SettingsSearchResult>?,
    settingsState: SettingsUiState,
    query: String,
    isMcp: Boolean,
    onOpen: (SettingsSearchResult) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 220.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isMcp) {
            AppText(
                stringResource(R.string.settings_ai_assistant_mcp_summary),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
        when {
            results == null -> AppText(
                stringResource(R.string.w16a_calculating_dots),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
            results.isEmpty() && !isMcp -> AppText(
                stringResource(R.string.settings_ai_assistant_empty),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
            else -> results.forEach { result ->
                SettingsSearchResultRow(result, settingsState, query) { onOpen(result) }
            }
        }
    }
}

@Composable
private fun AssistantPreviewLine(config: SettingsAssistantModelConfig?) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppText(
            stringResource(R.string.settings_ai_assistant_preview),
            color = AppContentColors.accent(),
            style = MaterialTheme.typography.labelLarge,
        )
        if (config?.hasApiKey == true) {
            val provider = AssistantProvider.forEndpoint(config.endpoint)
            AppText(
                "${provider.displayName()} · ${config.model}",
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium, color = AppContentColors.secondaryText(),
            )
        }
    }
}

@Composable
private fun AssistantComposer(
    draft: String,
    generating: Boolean,
    configured: Boolean,
    canSend: Boolean,
    onEdit: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onConfigure: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppOutlinedTextField(
            value = draft, onValueChange = onEdit, modifier = Modifier.weight(1f),
            placeholderText = stringResource(R.string.settings_ai_assistant_placeholder),
            maxLines = 3,
            keyboardOptions = KeyboardOptions(imeAction = if (configured) ImeAction.Send else ImeAction.Done),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
        )
        when {
            generating -> AppTextButton(onClick = onStop, modifier = Modifier.heightIn(min = 48.dp)) {
                AppText(stringResource(R.string.settings_ai_assistant_stop), color = AppContentColors.error())
            }
            !configured -> AppTextButton(onClick = onConfigure, modifier = Modifier.heightIn(min = 48.dp)) {
                AppText(stringResource(R.string.settings_ai_assistant_configure))
            }
            else -> AppButton(onClick = onSend, enabled = canSend, modifier = Modifier.heightIn(min = 48.dp)) {
                AppText(stringResource(R.string.settings_ai_assistant_ask))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantPlanFeedbackBanner(
    feedback: AssistantPlanFeedback,
    busy: Boolean,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppText(
            stringResource(feedback.messageRes),
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodySmall,
            color = if (feedback.isError) AppContentColors.error() else AppContentColors.accent(),
        )
        if (feedback.canUndo) {
            AppTextButton(onClick = onUndo, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                AppText(stringResource(R.string.settings_ai_action_undo))
            }
        }
        AppTextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
            AppText(stringResource(R.string.settings_ai_action_dismiss))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantTurnCard(
    turn: AssistantTurn,
    canRetry: Boolean,
    planBusy: Boolean,
    onRetry: () -> Unit,
    onRestore: ((String) -> Unit)?,
    onOpenSetting: (SettingsSearchResult) -> Unit,
    onPreviewToggle: (AssistantToggleActionId, Boolean?) -> Unit,
) {
    val context = LocalContext.current
    val accent = AppContentColors.accent()
    val codeBg = AppSurfaceTokens.surfaceContainer()
    var copied by remember(turn.id, turn.answer) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }
    val formattedAnswer = remember(turn.answer, accent, codeBg) {
        if (turn.answer.isEmpty()) null else formatBpxMarkdown(turn.answer, accent, codeBg)
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppContentCard(
            modifier = Modifier.align(Alignment.End).widthIn(max = 480.dp),
            containerColor = AppSurfaceTokens.primaryContainer(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            AppText(turn.question, color = AppSurfaceTokens.onPrimaryContainer())
        }
        AppPreferenceGroup {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val statusRes = when {
                    turn.status == AssistantStatus.GENERATING && turn.thinking && turn.answer.isEmpty() ->
                        R.string.settings_ai_assistant_thinking
                    turn.status == AssistantStatus.GENERATING -> R.string.settings_ai_assistant_asking
                    turn.status == AssistantStatus.STOPPED -> R.string.settings_ai_assistant_stopped
                    turn.status == AssistantStatus.FAILED -> R.string.settings_ai_assistant_interrupted
                    else -> R.string.settings_ai_assistant_answer_title
                }
                AppText(
                    stringResource(statusRes),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                )
                if (formattedAnswer != null) {
                    SelectionContainer { AppText(formattedAnswer) }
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
                turn.errorRes?.let { AppText(stringResource(it), color = AppContentColors.error()) }
                if (turn.status != AssistantStatus.GENERATING && turn.relatedActions.isNotEmpty()) {
                    AssistantTurnActionsRow(
                        question = turn.question,
                        actions = turn.relatedActions,
                        planBusy = planBusy,
                        onOpenSetting = onOpenSetting,
                        onPreviewToggle = onPreviewToggle,
                    )
                }
                val showCopy = turn.answer.isNotEmpty() && turn.status != AssistantStatus.GENERATING
                val showRetry = canRetry && (turn.status == AssistantStatus.FAILED || turn.status == AssistantStatus.STOPPED)
                val showRestore = onRestore != null && (turn.status == AssistantStatus.FAILED || turn.status == AssistantStatus.STOPPED)
                if (showCopy || showRetry || showRestore) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (showCopy) {
                            AppTextButton(
                                onClick = {
                                    if (copyAssistantAnswer(context, turn.answer)) copied = true
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                AppText(
                                    stringResource(
                                        if (copied) R.string.settings_ai_assistant_copied
                                        else R.string.settings_ai_assistant_copy,
                                    ),
                                )
                            }
                        }
                        if (showRetry) {
                            AppTextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                                AppText(stringResource(R.string.settings_ai_assistant_retry))
                            }
                        }
                        if (showRestore) {
                            AppTextButton(
                                onClick = { onRestore?.invoke(turn.question) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                AppText(stringResource(R.string.settings_ai_assistant_restore))
                            }
                        }
                    }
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
    planBusy: Boolean,
    onOpenSetting: (SettingsSearchResult) -> Unit,
    onPreviewToggle: (AssistantToggleActionId, Boolean?) -> Unit,
) {
    val intent = remember(question) { detectAssistantToggleIntent(question) }
    val primaryToggle = remember(actions) {
        actions.firstNotNullOfOrNull { resolveAssistantToggleAction(it.settingId) }
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (primaryToggle != null) {
            AppButton(
                enabled = !planBusy,
                onClick = { onPreviewToggle(primaryToggle, intent) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                AppText(stringResource(R.string.settings_ai_action_preview_button), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        actions.take(3).forEach { result ->
            AppOutlinedButton(
                onClick = { onOpenSetting(result) },
                modifier = Modifier.heightIn(min = 48.dp),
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

@Composable
private fun AssistantSuggestions(onSelect: (String) -> Unit) {
    AppText(stringResource(R.string.settings_ai_assistant_local_hint), style = MaterialTheme.typography.titleSmall)
    AppPreferenceGroup {
        for (id in listOf(
            R.string.settings_ai_assistant_suggestion_playback, R.string.settings_ai_assistant_suggestion_theme,
            R.string.settings_ai_assistant_suggestion_plugin, R.string.settings_ai_assistant_suggestion_mcp,
        )) {
            val suggestion = stringResource(id)
            AppPreference(title = suggestion, onClick = { onSelect(suggestion) })
        }
    }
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
