package com.android.purebilibili.feature.settings

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.store.TokenManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class AssistantPlanFeedback(
    @StringRes val messageRes: Int,
    val isError: Boolean = false,
    val canUndo: Boolean = false,
)

internal data class AssistantSendPreview(
    val config: SettingsAssistantModelConfig,
    val question: String,
    val results: List<SettingsSearchResult>,
    val entries: List<SettingsAssistantContextEntry>,
    val history: List<AssistantTurn>,
    val baseTurns: List<AssistantTurn>,
    val clearDraft: Boolean,
    val pluginSummary: String,
)

internal data class SettingsAssistantUiState(
    val preview: AssistantSendPreview? = null,
    val config: SettingsAssistantModelConfig? = null,
    val loadFailed: Boolean = false,
    val draft: String = "",
    val turns: List<AssistantTurn> = emptyList(),
    val generation: Long = TokenManager.accountIdentity.value.generation,
    val pendingPlan: AssistantSettingPlan? = null,
    val lastAppliedPlan: AssistantSettingPlan? = null,
    val planBusy: Boolean = false,
    val planFeedback: AssistantPlanFeedback? = null,
) {
    val generating get() = turns.lastOrNull()?.status == AssistantStatus.GENERATING
}

internal class SettingsAssistantViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(SettingsAssistantUiState())
    val state = _state.asStateFlow()
    private var askJob: Job? = null
    private var planJob: Job? = null
    private var nextId = 0L

    init {
        viewModelScope.launch {
            PluginManager.pluginsFlow.map { settingsAssistantEnabled(it) }
                .distinctUntilChanged().collect { if (it != true) reset() }
        }
        viewModelScope.launch {
            TokenManager.accountIdentity.collect { identity ->
                if (_state.value.generation != identity.generation) reset(identity.generation)
            }
        }
        viewModelScope.launch {
            SettingsAssistantStore.configFlow(application)
                .catch {
                    reset()
                    _state.update { it.copy(config = null, loadFailed = true) }
                }
                .collect { config ->
                    val old = _state.value.config
                    if (old != null && old != config) reset(keepDraft = true)
                    _state.update { it.copy(config = config, loadFailed = false) }
                }
        }
    }

    fun edit(text: String) {
        _state.update { it.copy(draft = text.take(1000)) }
    }

    fun ask(
        question: String,
        results: List<SettingsSearchResult>,
        entries: List<SettingsAssistantContextEntry>,
    ) {
        val before = _state.value
        if (question.isBlank() || before.draft.trim() != question) return
        launchQuestion(
            question = question,
            results = results,
            entries = entries,
            history = before.turns,
            baseTurns = before.turns,
            clearDraft = true,
        )
    }

    fun retry(
        turnId: Long,
        results: List<SettingsSearchResult>,
        entries: List<SettingsAssistantContextEntry>,
    ) {
        val before = _state.value
        val index = before.turns.indexOfFirst { it.id == turnId }
        if (index < 0) return
        val target = before.turns[index]
        if (target.status != AssistantStatus.FAILED && target.status != AssistantStatus.STOPPED) return
        val replaceLast = index == before.turns.lastIndex
        val history = if (replaceLast) before.turns.dropLast(1) else before.turns
        val baseTurns = if (replaceLast) before.turns.dropLast(1) else before.turns
        launchQuestion(
            question = target.question,
            results = results,
            entries = entries,
            history = history,
            baseTurns = baseTurns,
            clearDraft = false,
        )
    }

    fun requestPlan(actionId: AssistantToggleActionId, requestedTarget: Boolean? = null) {
        val before = _state.value
        if (before.planBusy) return
        val generation = before.generation
        if (!PluginManager.isEnabled(BuiltinPluginIds.SETTINGS_ASSISTANT)) return
        planJob?.cancel()
        planJob = viewModelScope.launch {
            _state.update { it.copy(planBusy = true, planFeedback = null) }
            try {
                val plan = createAssistantSettingPlan(getApplication(), actionId, requestedTarget)
                if (isSessionCurrent(generation)) {
                    _state.update { it.copy(pendingPlan = plan, planBusy = false) }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(generation)) {
                    _state.update {
                        it.copy(
                            planBusy = false,
                            planFeedback = AssistantPlanFeedback(R.string.settings_ai_action_read_error, isError = true),
                        )
                    }
                }
            }
        }
    }

    fun dismissPendingPlan() {
        _state.update { it.copy(pendingPlan = null) }
    }

    fun confirmPendingPlan() {
        val plan = _state.value.pendingPlan ?: return
        executePlan(plan, recordUndo = true)
    }

    fun undoLastPlan() {
        val previous = _state.value.lastAppliedPlan ?: return
        executePlan(previous.toUndoPlan(), recordUndo = false)
    }

    fun dismissPlanFeedback() {
        _state.update { it.copy(planFeedback = null) }
    }

    private fun executePlan(plan: AssistantSettingPlan, recordUndo: Boolean) {
        val before = _state.value
        if (before.planBusy) return
        val generation = before.generation
        planJob?.cancel()
        planJob = viewModelScope.launch {
            _state.update { it.copy(planBusy = true, pendingPlan = null, planFeedback = null) }
            try {
                val result = applyAssistantSettingPlan(
                    context = getApplication(),
                    plan = plan,
                    isCurrent = { isSessionCurrent(generation) },
                )
                if (!isSessionCurrent(generation)) return@launch
                when (result) {
                    is AssistantApplyResult.Applied -> _state.update {
                        it.copy(
                            planBusy = false,
                            lastAppliedPlan = if (recordUndo) result.plan else null,
                            planFeedback = AssistantPlanFeedback(
                                messageRes = if (recordUndo) R.string.settings_ai_action_applied else R.string.settings_ai_action_undone,
                                canUndo = recordUndo,
                            ),
                        )
                    }
                    is AssistantApplyResult.Stale -> _state.update {
                        it.copy(
                            planBusy = false,
                            lastAppliedPlan = null,
                            planFeedback = AssistantPlanFeedback(R.string.settings_ai_action_stale_error, isError = true),
                        )
                    }
                    is AssistantApplyResult.ReadbackMismatch -> _state.update {
                        it.copy(
                            planBusy = false,
                            lastAppliedPlan = null,
                            planFeedback = AssistantPlanFeedback(R.string.settings_ai_action_verify_error, isError = true),
                        )
                    }
                    AssistantApplyResult.Cancelled -> _state.update { it.copy(planBusy = false) }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(generation)) {
                    _state.update {
                        it.copy(
                            planBusy = false,
                            planFeedback = AssistantPlanFeedback(R.string.settings_ai_action_apply_error, isError = true),
                        )
                    }
                }
            }
        }
    }

    private fun isSessionCurrent(generation: Long): Boolean =
        PluginManager.isEnabled(BuiltinPluginIds.SETTINGS_ASSISTANT) &&
            TokenManager.accountIdentity.value.generation == generation

    private fun launchQuestion(
        question: String,
        results: List<SettingsSearchResult>,
        entries: List<SettingsAssistantContextEntry>,
        history: List<AssistantTurn>,
        baseTurns: List<AssistantTurn>,
        clearDraft: Boolean,
    ) {
        val before = _state.value
        val config = before.config ?: return
        if (!config.hasApiKey || before.generating || question.isBlank()) return
        if (config.identity != TokenManager.accountIdentity.value || before.preview != null) return
        fun current(): Boolean = isSessionCurrent(before.generation) && _state.value.config == config
        if (!current()) return
        val pluginSummary = if (shouldAttachPluginSummary(question)) {
            buildPluginPermissionSummary(
                builtinPlugins = PluginManager.pluginsFlow.value,
                bpxRecords = BpxInstaller.extensionsFlow.value,
            )
        } else {
            ""
        }
        askJob?.cancel()
        askJob = viewModelScope.launch {
            val snapshot = try {
                entries.take(6).map { it.withLiveValue(getApplication()).copy(subtitle = it.subtitle.take(300)) }
            } catch (error: java.io.IOException) {
                entries.take(6).map { it.copy(subtitle = it.subtitle.take(300)) }
            }
            if (!current() || _state.value.draft != before.draft) return@launch
            val preview = AssistantSendPreview(
                config, question, results, snapshot, assistantHistory(history), baseTurns, clearDraft, pluginSummary,
            )
            _state.update { it.copy(preview = preview) }
        }
    }

    fun dismissPreview() {
        _state.update { it.copy(preview = null) }
    }

    fun confirmSend(preview: AssistantSendPreview, includeHistory: Boolean, includePlugins: Boolean) {
        val before = _state.value
        val (config, question, results, entries, recent, baseTurns, clearDraft, summary) = preview
        fun current() = isSessionCurrent(before.generation) && _state.value.config == config &&
            config.identity == TokenManager.accountIdentity.value
        if (before.preview !== preview || !current() || before.generating) return
        val history = if (includeHistory) recent else emptyList()
        val pluginSummary = if (includePlugins) summary else ""
        if (containsAssistantSecret(question, history, entries, pluginSummary)) return
        val id = ++nextId
        val initialActions = rankAssistantSettingActions(results, answer = "", maxActions = 3)
        _state.update {
            it.copy(
                preview = null,
                draft = if (clearDraft) "" else it.draft,
                turns = baseTurns + AssistantTurn(
                    id = id,
                    question = question,
                    relatedActions = initialActions,
                    includedPluginSummary = pluginSummary.isNotBlank(),
                ),
            )
        }
        askJob = viewModelScope.launch {
            try {
                val response = SettingsAssistantStore(config.identity).ask(
                    context = getApplication(),
                    config = config,
                    question = question,
                    history = history,
                    entries = entries,
                    pluginSummary = pluginSummary,
                    current = ::current,
                    onReasoning = {
                        if (current()) updateTurn(id) { it.copy(thinking = true) }
                    },
                    onText = { partial ->
                        if (current()) updateTurn(id) { it.copy(answer = partial, thinking = false) }
                    },
                )
                if (current()) {
                    val rankedActions = rankAssistantSettingActions(results, answer = response.answer, maxActions = 3)
                    updateTurn(id) {
                        it.copy(
                            answer = response.answer,
                            status = AssistantStatus.COMPLETE,
                            thinking = false,
                            truncated = response.truncated,
                            relatedActions = rankedActions,
                        )
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                val message = assistantErrorMessageRes(error)
                if (current()) {
                    updateTurn(id) {
                        it.copy(status = AssistantStatus.FAILED, errorRes = message, thinking = false)
                    }
                }
            }
        }
    }

    private fun updateTurn(id: Long, transform: (AssistantTurn) -> AssistantTurn) {
        _state.update { state ->
            val changed = state.turns.updateGenerating(id, transform)
            if (changed === state.turns) state else state.copy(turns = changed)
        }
    }

    fun stop() {
        val last = _state.value.turns.lastOrNull() ?: return
        if (last.status != AssistantStatus.GENERATING) return
        updateTurn(last.id) { it.copy(status = AssistantStatus.STOPPED, thinking = false) }
        askJob?.cancel()
    }

    fun newChat() = reset()

    private fun reset(generation: Long = TokenManager.accountIdentity.value.generation, keepDraft: Boolean = false) {
        askJob?.cancel()
        askJob = null
        planJob?.cancel()
        planJob = null
        _state.update {
            it.copy(
                preview = null,
                turns = emptyList(),
                draft = if (keepDraft) it.draft else "",
                generation = generation,
                pendingPlan = null,
                lastAppliedPlan = null,
                planBusy = false,
                planFeedback = null,
            )
        }
    }
}
