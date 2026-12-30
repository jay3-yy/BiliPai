package com.android.purebilibili.feature.settings

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiConfirmationExecutionResult
import com.android.purebilibili.core.ai.AiConfirmationRegistry
import com.android.purebilibili.core.ai.AiImageAttachment
import com.android.purebilibili.core.ai.AiProviderProfileSnapshot
import com.android.purebilibili.core.ai.AiProviderSlotSnapshot
import com.android.purebilibili.core.ai.AiReasoningEffort
import com.android.purebilibili.core.ai.AiSceneId
import com.android.purebilibili.core.ai.AiSessionRuntime
import com.android.purebilibili.core.ai.AiSkill
import com.android.purebilibili.core.ai.AiSkillStore
import com.android.purebilibili.core.ai.AiTaskLease
import com.android.purebilibili.core.ai.AiTaskSessionSnapshot
import com.android.purebilibili.core.ai.AiToolEntrySurface
import com.android.purebilibili.core.ai.encodeUriToAiImageAttachment
import com.android.purebilibili.core.ai.inferModelSupportsVision
import com.android.purebilibili.core.ai.matchAutoTriggeredSkill
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.store.AccountPurpose
import com.android.purebilibili.core.store.AccountSessionStore
import com.android.purebilibili.core.store.TokenManager
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class AssistantPlanFeedback(
    @StringRes val messageRes: Int = 0,
    val rawMessage: String? = null,
    val isError: Boolean = false,
    val canUndo: Boolean = false,
)

internal data class PendingChangePlanDialogState(
    val turnId: Long?,
    val plan: AssistantChangePlan,
    val confirmationId: String,
)

internal data class PendingOrganizationDialogState(
    val turnId: Long?,
    val plan: PersonalOrganizationPlan,
    val confirmationId: String,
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
    val settingsStateSnapshot: SettingsUiState,
)

internal data class SettingsAssistantUiState(
    val config: SettingsAssistantModelConfig? = null,
    val configuredSlots: List<AiProviderSlotSnapshot> = emptyList(),
    val configuredProfiles: List<AiProviderProfileSnapshot> = emptyList(),
    val fetchedModelsByProvider: Map<AssistantProvider, List<String>> = emptyMap(),
    val fetchedModelsByProfileId: Map<String, List<String>> = emptyMap(),
    val fetchingModels: Boolean = false,
    val switchingProvider: Boolean = false,
    val loadFailed: Boolean = false,
    val draft: String = "",
    val activeSessionId: String? = null,
    val sessions: List<AssistantSessionRecord> = emptyList(),
    val turns: List<AssistantTurn> = emptyList(),
    val skills: List<AiSkill> = emptyList(),
    val pinnedSkillId: String? = null,
    val attachedImages: List<AiImageAttachment> = emptyList(),
    val attachingImage: Boolean = false,
    val privacyLocked: Boolean = false,
    val personalContext: PersonalContextAttachment? = null,
    val loadingPersonalContext: Boolean = false,
    val personalContextError: String? = null,
    val ephemeralSession: Boolean = false,
    val publicFavoriteFolders: List<PersonalFavoriteFolderOption> = emptyList(),
    val loadingFavoriteFolders: Boolean = false,
    val generation: Long = TokenManager.accountIdentity.value.generation,
    val pluginGeneration: Long = AiSessionRuntime.currentPluginGeneration(BuiltinPluginIds.SETTINGS_ASSISTANT),
    val keyClearEpoch: Long = AiSessionRuntime.keyClearEpoch.value,
    val pendingChangeDialog: PendingChangePlanDialogState? = null,
    val pendingOrgDialog: PendingOrganizationDialogState? = null,
    val lastUndoPlan: AssistantChangePlan? = null,
    val lastUndoTurnId: Long? = null,
    val lastUndoPlanId: String? = null,
    val lastUndoOrgItems: List<PersonalOrganizationItem> = emptyList(),
    val lastUndoOrgTurnId: Long? = null,
    val planBusy: Boolean = false,
    val planFeedback: AssistantPlanFeedback? = null,
    val inlineWarning: String? = null,
) {
    val generating get() = turns.lastOrNull()?.status == AssistantStatus.GENERATING
    val pinnedSkill: AiSkill? get() = pinnedSkillId?.let { id -> skills.firstOrNull { it.id == id && it.enabled } }
}

internal class SettingsAssistantViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(SettingsAssistantUiState())
    val state = _state.asStateFlow()
    private val confirmationRegistry = AiConfirmationRegistry()
    private var askJob: Job? = null
    private var planJob: Job? = null
    private var personalContextJob: Job? = null
    private var favoriteFoldersJob: Job? = null
    private var deferredEntryRequest: AssistantPersonalContextEntryRequest? = null
    private var nextId = 0L

    init {
        viewModelScope.launch {
            PluginManager.pluginsFlow.map { settingsAssistantEnabled(it) }
                .distinctUntilChanged().collect { if (it != true) reset() }
        }
        viewModelScope.launch {
            AiSessionRuntime.pluginGenerationFlow
                .map { it[BuiltinPluginIds.SETTINGS_ASSISTANT] ?: 0L }
                .distinctUntilChanged()
                .collect { nextGen ->
                    if (_state.value.pluginGeneration != nextGen) {
                        reset(pluginGeneration = nextGen)
                    }
                }
        }
        viewModelScope.launch {
            AiSessionRuntime.keyClearEpoch
                .collect { nextEpoch ->
                    if (_state.value.keyClearEpoch != nextEpoch) {
                        reset(keyClearEpoch = nextEpoch)
                    }
                }
        }
        viewModelScope.launch {
            TokenManager.accountIdentity.collect { identity ->
                if (_state.value.generation != identity.generation) {
                    reset(identity.generation, clearSessions = true)
                }
                loadHistoryForIdentity(identity)
            }
        }
        viewModelScope.launch {
            SettingsAssistantHistoryStore.archiveRevision.collect { rev ->
                if (rev > 0L) {
                    loadHistoryForIdentity(TokenManager.accountIdentity.value)
                }
            }
        }
        viewModelScope.launch {
            SettingsAssistantStore.profilesWithBindingsFlow(application, AiSceneId.SETTINGS_ASSISTANT)
                .catch {
                    reset()
                    _state.update {
                        it.copy(
                            config = null,
                            configuredSlots = emptyList(),
                            configuredProfiles = emptyList(),
                            loadFailed = true,
                        )
                    }
                }
                .collect { (config, profiles, _) ->
                    val old = _state.value.config
                    if (old != null && old.identity != config.identity) {
                        reset(keepDraft = false, clearSessions = true)
                    } else if (old != null && (old.endpoint != config.endpoint || old.revision != config.revision)) {
                        // 同账号切换服务商或更新密钥：取消在途请求，保留当前对话以便多模型对比
                        askJob?.cancel()
                        askJob = null
                        planJob?.cancel()
                        planJob = null
                        _state.update { it.copy(pendingChangeDialog = null, planBusy = false) }
                    }
                    val readyProfiles = profiles.filter { it.isReady }
                    val readySlots = readyProfiles.map { snap ->
                        AiProviderSlotSnapshot(
                            provider = snap.profile.provider,
                            endpoint = snap.profile.endpoint,
                            model = snap.profile.model,
                            hasApiKey = snap.hasApiKey,
                            isActive = snap.isActive,
                        )
                    }
                    _state.update {
                        it.copy(
                            config = config,
                            configuredSlots = readySlots,
                            configuredProfiles = readyProfiles,
                            loadFailed = false,
                        )
                    }
                }
        }
        viewModelScope.launch {
            AiSkillStore.skillsFlow(application)
                .catch { /* keep empty on read error */ }
                .collect { list ->
                    _state.update { state ->
                        val keepPinned = state.pinnedSkillId?.takeIf { id -> list.any { it.id == id && it.enabled } }
                        state.copy(skills = list, pinnedSkillId = keepPinned)
                    }
                }
        }
    }

    fun edit(text: String) {
        _state.update { it.copy(draft = text.take(2000), inlineWarning = null) }
    }

    fun togglePinnedSkill(skillId: String) {
        _state.update { state ->
            val next = if (state.pinnedSkillId == skillId) null else skillId
            state.copy(pinnedSkillId = next, inlineWarning = null)
        }
    }

    fun attachImageFromUri(uri: Uri) {
        val before = _state.value
        if (before.attachingImage || before.generating) return
        if (before.attachedImages.size >= 2) {
            _state.update { it.copy(inlineWarning = "单次最多附带 2 张图片。") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(attachingImage = true, inlineWarning = null) }
            try {
                val encoded = encodeUriToAiImageAttachment(getApplication(), uri)
                if (encoded == null) {
                    _state.update { it.copy(attachingImage = false, inlineWarning = "读取或压缩图片失败，请换一张图片重试。") }
                } else {
                    val modelName = _state.value.config?.model.orEmpty()
                    val visionHint = if (inferModelSupportsVision(modelName) == false) {
                        "提示：当前模型「$modelName」可能不支持视觉识别，如报错可切换支持视觉的模型。"
                    } else null
                    _state.update {
                        it.copy(
                            attachingImage = false,
                            attachedImages = (it.attachedImages + encoded).take(2),
                            inlineWarning = visionHint,
                        )
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                _state.update { it.copy(attachingImage = false, inlineWarning = "读取图片失败。") }
            }
        }
    }

    fun removeAttachedImage(index: Int) {
        _state.update { state ->
            if (index !in state.attachedImages.indices) state
            else state.copy(attachedImages = state.attachedImages.filterIndexed { i, _ -> i != index })
        }
    }

    fun updatePrivacyLocked(locked: Boolean) {
        if (_state.value.privacyLocked == locked) return
        if (locked) {
            if (_state.value.turns.lastOrNull()?.attachedPersonalContextLabel != null) stop()
            personalContextJob?.cancel()
            personalContextJob = null
            favoriteFoldersJob?.cancel()
            favoriteFoldersJob = null
        }
        _state.update { state ->
            if (locked) {
                val invalidatedTurns = state.turns.map { existing ->
                    val turn = if (existing.videoCard?.personal == true) existing.copy(videoCard = null) else existing
                    val pending = turn.pendingPersonalContextRequest
                    if (pending != null && (pending.status == PersonalContextAuthStatus.PENDING || pending.status == PersonalContextAuthStatus.LOADING)) {
                        turn.copy(
                            pendingPersonalContextRequest = pending.copy(
                                status = PersonalContextAuthStatus.EXPIRED_OR_INVALID,
                                statusDetail = "隐私内容验证已锁定，原读取请求已失效",
                            )
                        )
                    } else {
                        turn
                    }
                }
                state.copy(
                    privacyLocked = true,
                    personalContext = null,
                    loadingPersonalContext = false,
                    personalContextError = null,
                    publicFavoriteFolders = emptyList(),
                    loadingFavoriteFolders = false,
                    pendingOrgDialog = null,
                    lastUndoOrgItems = emptyList(),
                    lastUndoOrgTurnId = null,
                    turns = invalidatedTurns,
                )
            } else {
                state.copy(privacyLocked = false, personalContextError = null)
            }
        }
        if (!locked) {
            val deferred = deferredEntryRequest
            if (deferred != null) {
                deferredEntryRequest = null
                val identity = TokenManager.accountIdentity.value
                if (deferred.accountGeneration == identity.generation) {
                    attachPersonalContext(
                        source = deferred.source,
                        granularity = PersonalContextGranularity.SUMMARY_ONLY,
                        historyWindow = deferred.historyWindow,
                        selectedFolderId = deferred.selectedFolderId,
                    )
                }
            }
        }
    }

    fun consumePendingEntryRequest() {
        val identity = TokenManager.accountIdentity.value
        val req = AssistantPersonalContextEntryBus.consumeIfValid(identity.generation) ?: return
        if (_state.value.privacyLocked) {
            deferredEntryRequest = req
            _state.update {
                it.copy(
                    inlineWarning = "已开启隐私内容验证，请先点击下方「个人数据」解锁后再加载${req.source.title}。",
                )
            }
            return
        }
        attachPersonalContext(
            source = req.source,
            granularity = PersonalContextGranularity.SUMMARY_ONLY,
            historyWindow = req.historyWindow,
            selectedFolderId = req.selectedFolderId,
        )
    }

    private fun readPersonalContextAuthStateSnapshot(): Map<String, String> {
        val identity = TokenManager.accountIdentity.value
        val historyPurposeMid = AccountSessionStore.getPurposeAccountMid(getApplication(), AccountPurpose.WATCH_HISTORY)
        return mapOf(
            "privacyLocked" to _state.value.privacyLocked.toString(),
            "accountMid" to (identity.mid?.toString() ?: "guest"),
            "watchHistoryPurposeMid" to (historyPurposeMid?.toString() ?: "follow_main"),
        )
    }

    fun cancelPersonalContextAuthRequest(turnId: Long) {
        val turn = _state.value.turns.firstOrNull { it.id == turnId } ?: return
        val pending = turn.pendingPersonalContextRequest ?: return
        if (pending.status != PersonalContextAuthStatus.PENDING) return
        if (pending.confirmationId.isNotBlank()) {
            viewModelScope.launch {
                confirmationRegistry.revoke(pending.confirmationId)
            }
        }
        _state.update { state ->
            state.copy(
                turns = state.turns.updateTurnById(turnId) { current ->
                    current.copy(
                        pendingPersonalContextRequest = pending.copy(
                            status = PersonalContextAuthStatus.CANCELLED,
                            statusDetail = "已取消，未读取任何个人数据",
                        )
                    )
                }
            )
        }
    }

    fun approvePersonalContextAuthRequest(
        turnId: Long,
        granularity: PersonalContextGranularity,
        previewBeforeSend: Boolean,
        settingsState: SettingsUiState,
        onOpenPreview: () -> Unit,
    ) {
        val before = _state.value
        if (before.generating) return
        val turn = before.turns.firstOrNull { it.id == turnId } ?: return
        val pending = turn.pendingPersonalContextRequest ?: return
        if (pending.status != PersonalContextAuthStatus.PENDING) return
        val identity = TokenManager.accountIdentity.value
        when (
            evaluatePersonalContextAccess(
                isLoggedIn = identity.mid?.let { it > 0L } == true,
                privacyLocked = before.privacyLocked,
            )
        ) {
            PersonalContextAccessStatus.PRIVACY_LOCKED -> {
                _state.update { it.copy(inlineWarning = "隐私验证已锁定，请先解锁后再授权读取个人数据。") }
                return
            }
            PersonalContextAccessStatus.NOT_LOGGED_IN -> {
                _state.update { it.copy(inlineWarning = "请先登录 B 站账号后再读取个人数据。") }
                return
            }
            PersonalContextAccessStatus.ALLOWED -> Unit
        }
        personalContextJob?.cancel()
        _state.update { state ->
            state.copy(
                inlineWarning = null,
                turns = state.turns.updateTurnById(turnId) { current ->
                    current.copy(
                        pendingPersonalContextRequest = pending.copy(
                            status = PersonalContextAuthStatus.LOADING,
                            statusDetail = "正在本地聚合并脱敏…",
                        )
                    )
                },
            )
        }
        personalContextJob = viewModelScope.launch {
            val execResult = try {
                withContext(Dispatchers.IO) {
                    confirmationRegistry.consumeAndExecute(
                        confirmationId = pending.confirmationId,
                        surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
                        toolInternalId = PERSONAL_REQUEST_CONTEXT_TOOL_INTERNAL_ID,
                        targetId = pending.requestId,
                        currentAccountGeneration = TokenManager.accountIdentity.value.generation,
                        readCurrentStateSnapshot = { readPersonalContextAuthStateSnapshot() },
                        execute = {
                            AssistantPersonalContextLoader.loadContext(
                                app = getApplication(),
                                expectedIdentity = identity,
                                source = pending.source,
                                granularity = granularity,
                                historyWindow = pending.historyWindow,
                                selectedFolderId = pending.selectedFolderId,
                                historyQuery = pending.historyQuery,
                            )
                        },
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                AiConfirmationExecutionResult.Executed(Result.failure<PersonalContextAttachment>(error))
            }
            if (!isSessionCurrent(before) || _state.value.privacyLocked || TokenManager.accountIdentity.value != identity) {
                return@launch
            }
            when (execResult) {
                is AiConfirmationExecutionResult.Rejected -> {
                    val reasonText = when (execResult.reason) {
                        com.android.purebilibili.core.ai.AiConfirmationConsumeFailure.EXPIRED ->
                            "本次授权卡已过期，请重新提问或点击下方「个人数据」附带。"
                        com.android.purebilibili.core.ai.AiConfirmationConsumeFailure.ACCOUNT_CHANGED,
                        com.android.purebilibili.core.ai.AiConfirmationConsumeFailure.STATE_STALE ->
                            "账号、用途账号或隐私锁状态已变化，本次授权已失效，未读取任何数据。"
                        else ->
                            "授权凭据已失效或已使用，未重复读取个人数据。"
                    }
                    _state.update { state ->
                        state.copy(
                            turns = state.turns.updateTurnById(turnId) { current ->
                                current.copy(
                                    pendingPersonalContextRequest = pending.copy(
                                        status = PersonalContextAuthStatus.EXPIRED_OR_INVALID,
                                        statusDetail = reasonText,
                                    )
                                )
                            }
                        )
                    }
                }
                is AiConfirmationExecutionResult.Executed -> {
                    execResult.value.fold(
                        onSuccess = { attachment ->
                            val detail = "已仅本次授权 · ${attachment.chipLabel}"
                            _state.update { state ->
                                state.copy(
                                    turns = state.turns.updateTurnById(turnId) { current ->
                                        current.copy(
                                            pendingPersonalContextRequest = pending.copy(
                                                status = PersonalContextAuthStatus.AUTHORIZED_COMPLETED,
                                                statusDetail = detail,
                                            )
                                        )
                                    }
                                )
                            }
                            val effectiveQuestion = pending.originalQuestion
                                .trim()
                                .ifBlank { attachment.source.defaultPrompt }
                            if (previewBeforeSend) {
                                _state.update { state ->
                                    state.copy(
                                        personalContext = attachment,
                                        draft = state.draft.ifBlank { effectiveQuestion },
                                    )
                                }
                                onOpenPreview()
                            } else {
                                val latest = _state.value
                                launchQuestion(
                                    question = effectiveQuestion,
                                    results = emptyList(),
                                    entries = emptyList(),
                                    history = latest.turns,
                                    baseTurns = latest.turns,
                                    clearDraft = false,
                                    settingsState = settingsState,
                                    explicitPersonalContext = attachment,
                                )
                            }
                        },
                        onFailure = { error ->
                            _state.update { state ->
                                state.copy(
                                    turns = state.turns.updateTurnById(turnId) { current ->
                                        current.copy(
                                            pendingPersonalContextRequest = pending.copy(
                                                status = PersonalContextAuthStatus.EXPIRED_OR_INVALID,
                                                statusDetail = error.message?.takeIf { msg -> msg.isNotBlank() }
                                                    ?: "读取${pending.source.title}失败，请重试。",
                                            )
                                        )
                                    }
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    fun toggleEphemeralSession() {
        _state.update { state ->
            state.copy(ephemeralSession = !state.ephemeralSession, inlineWarning = null)
        }
    }

    fun clearPersonalContext() {
        personalContextJob?.cancel()
        personalContextJob = null
        _state.update {
            it.copy(
                personalContext = null,
                loadingPersonalContext = false,
                personalContextError = null,
            )
        }
    }

    fun updatePersonalContextGranularity(granularity: PersonalContextGranularity) {
        _state.update { state ->
            val current = state.personalContext ?: return@update state
            state.copy(personalContext = current.withGranularity(granularity))
        }
    }

    fun togglePersonalContextSampleItem(itemId: String) {
        _state.update { state ->
            val current = state.personalContext ?: return@update state
            state.copy(personalContext = current.toggleSampleItem(itemId))
        }
    }

    fun setAllPersonalContextSampleItems(included: Boolean) {
        _state.update { state ->
            val current = state.personalContext ?: return@update state
            state.copy(personalContext = current.setAllSampleItemsIncluded(included))
        }
    }

    fun loadPublicFavoriteFolders() {
        val before = _state.value
        val identity = TokenManager.accountIdentity.value
        val access = evaluatePersonalContextAccess(
            isLoggedIn = (identity.mid ?: 0L) > 0L,
            privacyLocked = before.privacyLocked,
        )
        if (access != PersonalContextAccessStatus.ALLOWED || before.loadingFavoriteFolders) return
        favoriteFoldersJob?.cancel()
        favoriteFoldersJob = viewModelScope.launch {
            _state.update { it.copy(loadingFavoriteFolders = true) }
            val result = AssistantPersonalContextLoader.loadPublicFavoriteFolders(getApplication(), identity)
            if (_state.value.generation != identity.generation || _state.value.privacyLocked) return@launch
            _state.update { state ->
                state.copy(
                    loadingFavoriteFolders = false,
                    publicFavoriteFolders = result.getOrElse { state.publicFavoriteFolders },
                )
            }
        }
    }

    fun attachPersonalContext(
        source: PersonalContextSource,
        granularity: PersonalContextGranularity = PersonalContextGranularity.SUMMARY_ONLY,
        historyWindow: PersonalContextHistoryWindow = PersonalContextHistoryWindow.LAST_30_DAYS,
        selectedFolderId: Long? = null,
        historyQuery: String = "",
        onAttached: (() -> Unit)? = null,
    ) {
        val before = _state.value
        if (before.generating) return
        val identity = TokenManager.accountIdentity.value
        when (
            evaluatePersonalContextAccess(
                isLoggedIn = (identity.mid ?: 0L) > 0L,
                privacyLocked = before.privacyLocked,
            )
        ) {
            PersonalContextAccessStatus.PRIVACY_LOCKED -> {
                _state.update { it.copy(personalContextError = "隐私验证已锁定，请先解锁后再读取个人数据。") }
                return
            }
            PersonalContextAccessStatus.NOT_LOGGED_IN -> {
                _state.update { it.copy(personalContextError = "请先登录 B 站账号后再读取个人数据。") }
                return
            }
            PersonalContextAccessStatus.ALLOWED -> Unit
        }
        personalContextJob?.cancel()
        personalContextJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    loadingPersonalContext = true,
                    personalContextError = null,
                    inlineWarning = null,
                )
            }
            val result = AssistantPersonalContextLoader.loadContext(
                app = getApplication(),
                expectedIdentity = identity,
                source = source,
                granularity = granularity,
                historyWindow = historyWindow,
                selectedFolderId = selectedFolderId,
                historyQuery = historyQuery,
            )
            if (!isSessionCurrent(before) || _state.value.privacyLocked || TokenManager.accountIdentity.value != identity) {
                return@launch
            }
            result.fold(
                onSuccess = { attachment ->
                    _state.update {
                        it.copy(
                            personalContext = attachment,
                            loadingPersonalContext = false,
                            personalContextError = null,
                        )
                    }
                    onAttached?.invoke()
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(
                            loadingPersonalContext = false,
                            personalContextError = error.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "读取${source.title}失败，请稍后重试。",
                        )
                    }
                },
            )
        }
    }

    fun ask(
        question: String,
        results: List<SettingsSearchResult>,
        entries: List<SettingsAssistantContextEntry>,
        settingsState: SettingsUiState = SettingsUiState(),
    ) {
        val before = _state.value
        val draftTrimmed = before.draft.trim()
        val effectiveQuestion = when {
            question.isNotBlank() && draftTrimmed == question -> question
            draftTrimmed.isEmpty() && before.personalContext != null && question == before.personalContext.source.defaultPrompt -> question
            else -> return
        }
        launchQuestion(
            question = effectiveQuestion,
            results = results,
            entries = entries,
            history = before.turns,
            baseTurns = before.turns,
            clearDraft = true,
            settingsState = settingsState,
        )
    }

    fun askPrompt(
        question: String,
        results: List<SettingsSearchResult>,
        entries: List<SettingsAssistantContextEntry>,
        settingsState: SettingsUiState = SettingsUiState(),
    ) {
        val trimmed = question.trim()
        val before = _state.value
        if (trimmed.isBlank() || before.generating) return
        launchQuestion(
            question = trimmed,
            results = results,
            entries = entries,
            history = before.turns,
            baseTurns = before.turns,
            clearDraft = true,
            settingsState = settingsState,
        )
    }

    fun switchProvider(target: AssistantProvider) {
        val before = _state.value
        val config = before.config ?: return
        if (before.generating || before.switchingProvider || config.provider == target) return
        if (before.configuredSlots.none { it.provider == target && it.isReady }) return
        viewModelScope.launch {
            _state.update { it.copy(switchingProvider = true, inlineWarning = null) }
            try {
                withContext(Dispatchers.IO) {
                    SettingsAssistantStore(config.identity).switchActiveProvider(getApplication(), target)
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
                    _state.update { it.copy(inlineWarning = "切换服务商失败，请重试或在设置页核对配置。") }
                }
            } finally {
                _state.update { it.copy(switchingProvider = false) }
            }
        }
    }

    fun switchProfile(profileId: String) {
        val before = _state.value
        val config = before.config ?: return
        if (before.generating || before.switchingProvider || config.activeProfileId == profileId) return
        if (before.configuredProfiles.none { it.id == profileId && it.isReady }) return
        viewModelScope.launch {
            _state.update { it.copy(switchingProvider = true, inlineWarning = null) }
            try {
                withContext(Dispatchers.IO) {
                    SettingsAssistantStore(config.identity).switchActiveProfileForScene(
                        getApplication(),
                        AiSceneId.SETTINGS_ASSISTANT,
                        profileId,
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
                    _state.update { it.copy(inlineWarning = "切换配置失败，请重试或在设置页核对配置。") }
                }
            } finally {
                _state.update { it.copy(switchingProvider = false) }
            }
        }
    }

    fun updateReasoningEffort(effort: AiReasoningEffort) {
        val before = _state.value
        val config = before.config ?: return
        if (before.generating || config.reasoningEffort == effort) return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    SettingsAssistantStore(config.identity).saveGenerationPrefs(
                        context = getApplication(),
                        reasoningEffort = effort,
                        temperaturePreset = config.temperaturePreset,
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
                    _state.update { it.copy(inlineWarning = "保存思考强度设置失败，请重试。") }
                }
            }
        }
    }

    fun switchModel(targetModel: String) {
        val trimmed = targetModel.trim()
        val before = _state.value
        val config = before.config ?: return
        if (trimmed.isBlank() || before.generating || before.switchingProvider || config.model == trimmed) return
        viewModelScope.launch {
            _state.update { it.copy(switchingProvider = true, inlineWarning = null) }
            try {
                withContext(Dispatchers.IO) {
                    SettingsAssistantStore(config.identity).switchActiveModelForScene(
                        getApplication(),
                        AiSceneId.SETTINGS_ASSISTANT,
                        trimmed,
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
                    _state.update { it.copy(inlineWarning = "切换模型失败，请重试。") }
                }
            } finally {
                _state.update { it.copy(switchingProvider = false) }
            }
        }
    }

    fun fetchModelsForCurrentProvider() {
        val before = _state.value
        val config = before.config ?: return
        if (!config.isReady || before.fetchingModels) return
        viewModelScope.launch {
            _state.update { it.copy(fetchingModels = true, inlineWarning = null) }
            try {
                val list = withContext(Dispatchers.IO) {
                    SettingsAssistantStore(config.identity).fetchModels(
                        context = getApplication(),
                        endpoint = config.endpoint,
                        apiKey = "",
                        provider = config.provider,
                        apiFormat = config.apiFormat,
                        customHeaders = config.customHeaders,
                        profileId = config.activeProfileId.ifBlank { null },
                    )
                }
                if (isSessionCurrent(before)) {
                    _state.update { state ->
                        val nextByProfile = if (config.activeProfileId.isNotBlank()) {
                            state.fetchedModelsByProfileId + (config.activeProfileId to list)
                        } else state.fetchedModelsByProfileId
                        state.copy(
                            fetchingModels = false,
                            fetchedModelsByProvider = state.fetchedModelsByProvider + (config.provider to list),
                            fetchedModelsByProfileId = nextByProfile,
                        )
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
                    _state.update {
                        it.copy(fetchingModels = false, inlineWarning = "拉取模型列表失败，可直接选用已保存或推荐模型。")
                    }
                }
            }
        }
    }

    fun regenerate(
        turnId: Long,
        results: List<SettingsSearchResult>,
        entries: List<SettingsAssistantContextEntry>,
        settingsState: SettingsUiState = SettingsUiState(),
        overrideProvider: AssistantProvider? = null,
        overrideModel: String? = null,
        overrideProfileId: String? = null,
    ) {
        val before = _state.value
        val baseConfig = before.config ?: return
        if (before.generating || before.switchingProvider) return
        val index = before.turns.indexOfFirst { it.id == turnId }
        if (index < 0) return
        val target = before.turns[index]
        val replaceInPlace = index == before.turns.lastIndex &&
            overrideProvider == null &&
            overrideModel == null &&
            overrideProfileId == null
        val history = before.turns.take(index)
        val baseTurns = if (replaceInPlace) before.turns.dropLast(1) else before.turns

        val needsProfileSwitch = !overrideProfileId.isNullOrBlank() && overrideProfileId != baseConfig.activeProfileId
        val needsProviderSwitch = !needsProfileSwitch && overrideProvider != null && overrideProvider != baseConfig.provider
        val needsModelSwitch = !needsProfileSwitch && !needsProviderSwitch && !overrideModel.isNullOrBlank() && overrideModel.trim() != baseConfig.model
        if (!needsProfileSwitch && !needsProviderSwitch && !needsModelSwitch) {
            launchQuestion(
                question = target.question,
                results = results,
                entries = entries,
                history = history,
                baseTurns = baseTurns,
                clearDraft = false,
                settingsState = settingsState,
            )
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(switchingProvider = true, inlineWarning = null) }
            try {
                val store = SettingsAssistantStore(baseConfig.identity)
                val updated = withContext(Dispatchers.IO) {
                    var cfg = when {
                        needsProfileSwitch && !overrideProfileId.isNullOrBlank() ->
                            store.switchActiveProfileForScene(getApplication(), AiSceneId.SETTINGS_ASSISTANT, overrideProfileId)
                        needsProviderSwitch && overrideProvider != null ->
                            store.switchActiveProvider(getApplication(), overrideProvider)
                        else -> baseConfig
                    }
                    if (!overrideModel.isNullOrBlank() && overrideModel.trim() != cfg.model) {
                        cfg = store.switchActiveModelForScene(getApplication(), AiSceneId.SETTINGS_ASSISTANT, overrideModel.trim())
                    }
                    cfg
                }
                if (!isSessionCurrent(before)) return@launch
                _state.update { it.copy(config = updated, switchingProvider = false) }
                launchQuestion(
                    question = target.question,
                    results = results,
                    entries = entries,
                    history = history,
                    baseTurns = baseTurns,
                    clearDraft = false,
                    settingsState = settingsState,
                    explicitConfig = updated,
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
                    _state.update {
                        it.copy(switchingProvider = false, inlineWarning = "切换模型重答失败，请检查该服务商配置。")
                    }
                }
            }
        }
    }

    fun openSession(sessionId: String) {
        val before = _state.value
        if (before.generating) return
        val target = before.sessions.firstOrNull { it.id == sessionId } ?: return
        askJob?.cancel()
        askJob = null
        planJob?.cancel()
        planJob = null
        val restoredTurns = target.turns.map { it.toLiveTurn() }
        nextId = maxOf(nextId, restoredTurns.maxOfOrNull { it.id } ?: 0L)
        _state.update {
            it.copy(
                activeSessionId = target.id,
                turns = restoredTurns,
                pendingChangeDialog = null,
                pendingOrgDialog = null,
                lastUndoPlan = null,
                lastUndoTurnId = null,
                lastUndoPlanId = null,
                lastUndoOrgItems = emptyList(),
                lastUndoOrgTurnId = null,
                planBusy = false,
                planFeedback = null,
                inlineWarning = null,
            )
        }
    }

    fun renameSession(sessionId: String, newTitle: String) {
        val identity = TokenManager.accountIdentity.value
        viewModelScope.launch {
            try {
                val updated = SettingsAssistantHistoryStore(identity)
                    .renameSession(getApplication(), sessionId, newTitle)
                if (_state.value.generation == identity.generation) {
                    _state.update { it.copy(sessions = updated) }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                Unit
            }
        }
    }

    fun togglePinSession(sessionId: String) {
        val identity = TokenManager.accountIdentity.value
        viewModelScope.launch {
            try {
                val updated = SettingsAssistantHistoryStore(identity)
                    .togglePinSession(getApplication(), sessionId)
                if (_state.value.generation == identity.generation) {
                    _state.update { it.copy(sessions = updated) }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                Unit
            }
        }
    }

    fun deleteSession(sessionId: String) {
        val identity = TokenManager.accountIdentity.value
        viewModelScope.launch {
            try {
                val updated = SettingsAssistantHistoryStore(identity)
                    .deleteSession(getApplication(), sessionId)
                if (_state.value.generation == identity.generation) {
                    _state.update { state ->
                        if (state.activeSessionId == sessionId) {
                            state.copy(
                                sessions = updated,
                                activeSessionId = null,
                                turns = emptyList(),
                            )
                        } else {
                            state.copy(sessions = updated)
                        }
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                Unit
            }
        }
    }

    private fun loadHistoryForIdentity(identity: com.android.purebilibili.core.store.AccountSessionIdentity) {
        viewModelScope.launch {
            try {
                val loaded = SettingsAssistantHistoryStore(identity).loadSessions(getApplication())
                if (_state.value.generation == identity.generation) {
                    _state.update { it.copy(sessions = loaded) }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                Unit
            }
        }
    }

    private fun persistActiveSessionAsync() {
        val snapshot = _state.value
        if (snapshot.ephemeralSession) return
        val identity = TokenManager.accountIdentity.value
        if (snapshot.generation != identity.generation) return
        val turnsSnapshot = snapshot.turns
        val sessionIdSnapshot = snapshot.activeSessionId
        viewModelScope.launch {
            try {
                val saved = SettingsAssistantHistoryStore(identity)
                    .upsertSession(getApplication(), sessionIdSnapshot, turnsSnapshot)
                if (saved != null && _state.value.generation == identity.generation) {
                    val (resolvedId, updatedList) = saved
                    _state.update { state ->
                        val nextActive = if (state.turns.isNotEmpty() && (state.activeSessionId == null || state.activeSessionId == sessionIdSnapshot)) {
                            resolvedId
                        } else {
                            state.activeSessionId
                        }
                        state.copy(activeSessionId = nextActive, sessions = updatedList)
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                Unit
            }
        }
    }

    fun retry(
        turnId: Long,
        results: List<SettingsSearchResult>,
        entries: List<SettingsAssistantContextEntry>,
        settingsState: SettingsUiState = SettingsUiState(),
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
            settingsState = settingsState,
        )
    }

    /**
     * 打开任意原生可修改设置的预览确认弹窗（供快捷操作按钮与降级路径复用）。
     */
    fun requestNativeSettingPreview(
        settingId: String,
        requestedTargetRaw: String? = null,
        turnId: Long? = null,
    ) {
        val control = NativeSettingsAssistantRegistry.findControl(settingId) ?: return
        val before = _state.value
        if (before.planBusy || !isSessionCurrent(before)) return
        planJob?.cancel()
        planJob = viewModelScope.launch {
            _state.update { it.copy(planBusy = true, planFeedback = null) }
            try {
                val item = withContext(Dispatchers.IO) {
                    val currentRaw = control.readRaw(getApplication())
                    val targetRaw = requestedTargetRaw?.takeIf { it.isNotBlank() } ?: when (val kind = control.valueKind) {
                        is NativeSettingValueKind.BooleanKind -> if (currentRaw == "true") "false" else "true"
                        is NativeSettingValueKind.ChoiceKind -> {
                            val idx = kind.options.indexOfFirst { it.rawValue.equals(currentRaw, ignoreCase = true) }
                            kind.options[(idx + 1) % kind.options.size].rawValue
                        }
                        is NativeSettingValueKind.IntRangeKind,
                        is NativeSettingValueKind.FloatRangeKind,
                        is NativeSettingValueKind.BezierKind,
                        -> currentRaw
                    }
                    buildAssistantSettingChangeItem(
                        control = control,
                        requestedRawValue = targetRaw,
                        sdkInt = Build.VERSION.SDK_INT,
                        readRawById = { id ->
                            NativeSettingsAssistantRegistry.findControl(id)?.readRaw(getApplication()).orEmpty()
                        },
                    )
                }
                if (!isSessionCurrent(before) || item == null) {
                    _state.update { it.copy(planBusy = false) }
                    return@launch
                }
                val plan = AssistantChangePlan(
                    planId = UUID.randomUUID().toString(),
                    items = listOf(item),
                    summary = "修改「${item.title}」",
                )
                openChangePlanDialogInternal(before, turnId, plan)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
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

    /**
     * 审核并打开 AI 生成的单项/多项变更计划确认框（始终在打开前重新签发宿主一次性确认票据）。
     */
    fun openProposedPlanPreview(turnId: Long, plan: AssistantChangePlan) {
        val before = _state.value
        if (before.planBusy || !isSessionCurrent(before)) return
        planJob?.cancel()
        planJob = viewModelScope.launch {
            _state.update { it.copy(planBusy = true, planFeedback = null) }
            try {
                // 重新读取实时值刷新计划快照，确保弹窗展示的是此时此刻的真实状态
                val refreshedItems = withContext(Dispatchers.IO) {
                    plan.items.mapNotNull { item ->
                        val control = NativeSettingsAssistantRegistry.findControl(item.settingId) ?: return@mapNotNull null
                        buildAssistantSettingChangeItem(
                            control = control,
                            requestedRawValue = item.targetRawValue,
                            reason = item.reason,
                            sdkInt = Build.VERSION.SDK_INT,
                            readRawById = { id ->
                                NativeSettingsAssistantRegistry.findControl(id)?.readRaw(getApplication()).orEmpty()
                            },
                        )
                    }
                }
                if (!isSessionCurrent(before)) return@launch
                if (refreshedItems.isEmpty()) {
                    _state.update { it.copy(planBusy = false) }
                    return@launch
                }
                val refreshedPlan = plan.copy(
                    items = refreshedItems,
                )
                openChangePlanDialogInternal(before, turnId, refreshedPlan)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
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

    private suspend fun openChangePlanDialogInternal(
        before: SettingsAssistantUiState,
        turnId: Long?,
        plan: AssistantChangePlan,
    ) {
        val expectedSnapshot = buildExpectedStateSnapshot(plan)
        val token = confirmationRegistry.issue(
            surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
            toolInternalId = SETTINGS_PROPOSE_CHANGE_TOOL_INTERNAL_ID,
            normalizedArgsJson = plan.actionableItems.joinToString(",") { "${it.settingId}=${it.targetRawValue}" },
            targetId = plan.planId,
            expectedStateSnapshot = expectedSnapshot,
            accountGeneration = before.generation,
            ttlMs = 300_000L,
        )
        if (isSessionCurrent(before)) {
            _state.update {
                it.copy(
                    planBusy = false,
                    pendingChangeDialog = PendingChangePlanDialogState(
                        turnId = turnId,
                        plan = plan,
                        confirmationId = token.confirmationId,
                    ),
                )
            }
        }
    }

    fun dismissPendingChangePlan() {
        val current = _state.value.pendingChangeDialog
        _state.update { it.copy(pendingChangeDialog = null) }
        if (current != null) {
            viewModelScope.launch {
                confirmationRegistry.revoke(current.confirmationId)
            }
        }
    }

    fun confirmPendingChangePlan() {
        val dialog = _state.value.pendingChangeDialog ?: return
        val before = _state.value
        if (before.planBusy || !isSessionCurrent(before)) return
        planJob?.cancel()
        planJob = viewModelScope.launch {
            _state.update { it.copy(planBusy = true, pendingChangeDialog = null, planFeedback = null) }
            try {
                val execResult = withContext(Dispatchers.IO) {
                    confirmationRegistry.consumeAndExecute(
                        confirmationId = dialog.confirmationId,
                        surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
                        toolInternalId = SETTINGS_PROPOSE_CHANGE_TOOL_INTERNAL_ID,
                        targetId = dialog.plan.planId,
                        currentAccountGeneration = TokenManager.accountIdentity.value.generation,
                        readCurrentStateSnapshot = { readLiveStateSnapshot(dialog.plan) },
                        execute = {
                            applyAssistantChangePlan(
                                context = getApplication(),
                                plan = dialog.plan,
                                undoPlanId = UUID.randomUUID().toString(),
                                isCurrent = { isSessionCurrent(before) },
                            )
                        },
                    )
                }
                if (!isSessionCurrent(before)) return@launch
                when (execResult) {
                    is AiConfirmationExecutionResult.Rejected -> {
                        val msg = when (execResult.reason) {
                            com.android.purebilibili.core.ai.AiConfirmationConsumeFailure.STATE_STALE ->
                                AssistantPlanFeedback(R.string.settings_ai_action_stale_error, isError = true)
                            com.android.purebilibili.core.ai.AiConfirmationConsumeFailure.EXPIRED ->
                                AssistantPlanFeedback(rawMessage = "确认已过期，请重新预览设置修改。", isError = true)
                            else ->
                                AssistantPlanFeedback(rawMessage = "确认凭据已失效，未修改任何设置。", isError = true)
                        }
                        _state.update { it.copy(planBusy = false, planFeedback = msg) }
                    }
                    is AiConfirmationExecutionResult.Executed -> {
                        handleBatchApplyResult(
                            result = execResult.value,
                            turnId = dialog.turnId,
                            appliedPlanId = dialog.plan.planId,
                            isUndo = false,
                        )
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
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

    fun undoLastChangePlan() {
        val before = _state.value
        if (before.lastUndoOrgItems.isNotEmpty() && before.lastUndoPlan == null) {
            undoLastOrganizationPlan()
            return
        }
        val undoPlan = before.lastUndoPlan ?: return
        val turnId = before.lastUndoTurnId
        val undonePlanId = before.lastUndoPlanId
        if (before.planBusy || !isSessionCurrent(before)) return
        planJob?.cancel()
        planJob = viewModelScope.launch {
            _state.update { it.copy(planBusy = true, planFeedback = null) }
            try {
                val result = withContext(Dispatchers.IO) {
                    applyAssistantChangePlan(
                        context = getApplication(),
                        plan = undoPlan,
                        undoPlanId = UUID.randomUUID().toString(),
                        isCurrent = { isSessionCurrent(before) },
                    )
                }
                if (!isSessionCurrent(before)) return@launch
                handleBatchApplyResult(
                    result = result,
                    turnId = turnId,
                    appliedPlanId = undonePlanId,
                    isUndo = true,
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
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

    fun openOrganizationPlanPreview(turnId: Long, plan: PersonalOrganizationPlan) {
        val before = _state.value
        if (before.planBusy || !isSessionCurrent(before)) return
        if (before.privacyLocked) {
            _state.update {
                it.copy(
                    planFeedback = AssistantPlanFeedback(
                        rawMessage = "隐私内容验证已锁定，请先解锁后再执行账号整理。",
                        isError = true,
                    )
                )
            }
            return
        }
        if (plan.actionableItems.isEmpty()) {
            _state.update {
                it.copy(
                    planFeedback = AssistantPlanFeedback(
                        rawMessage = "该整理方案中的项目均已处于目标状态，无需重复执行。",
                        isError = false,
                    )
                )
            }
            return
        }
        planJob?.cancel()
        planJob = viewModelScope.launch {
            _state.update { it.copy(planBusy = true, planFeedback = null) }
            try {
                val stateSnap = withContext(Dispatchers.IO) { readPersonalContextAuthStateSnapshot() }
                val token = confirmationRegistry.issue(
                    surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
                    toolInternalId = PERSONAL_PROPOSE_ORG_TOOL_INTERNAL_ID,
                    normalizedArgsJson = plan.actionableItems.joinToString(",") { it.itemKey },
                    targetId = plan.planId,
                    expectedStateSnapshot = stateSnap,
                    accountGeneration = before.generation,
                    ttlMs = 300_000L,
                )
                if (isSessionCurrent(before)) {
                    _state.update {
                        it.copy(
                            planBusy = false,
                            pendingOrgDialog = PendingOrganizationDialogState(
                                turnId = turnId,
                                plan = plan,
                                confirmationId = token.confirmationId,
                            ),
                        )
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
                    _state.update {
                        it.copy(
                            planBusy = false,
                            planFeedback = AssistantPlanFeedback(rawMessage = "准备整理确认单失败，请重试。", isError = true),
                        )
                    }
                }
            }
        }
    }

    fun dismissPendingOrganizationPlan() {
        val current = _state.value.pendingOrgDialog
        _state.update { it.copy(pendingOrgDialog = null) }
        if (current != null) {
            viewModelScope.launch {
                confirmationRegistry.revoke(current.confirmationId)
            }
        }
    }

    fun confirmPendingOrganizationPlan() {
        val dialog = _state.value.pendingOrgDialog ?: return
        val before = _state.value
        val identity = TokenManager.accountIdentity.value
        if (before.planBusy || !isSessionCurrent(before)) return
        planJob?.cancel()
        planJob = viewModelScope.launch {
            _state.update { it.copy(planBusy = true, pendingOrgDialog = null, planFeedback = null) }
            try {
                val execResult = withContext(Dispatchers.IO) {
                    confirmationRegistry.consumeAndExecute(
                        confirmationId = dialog.confirmationId,
                        surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
                        toolInternalId = PERSONAL_PROPOSE_ORG_TOOL_INTERNAL_ID,
                        targetId = dialog.plan.planId,
                        currentAccountGeneration = TokenManager.accountIdentity.value.generation,
                        readCurrentStateSnapshot = { readPersonalContextAuthStateSnapshot() },
                        execute = {
                            applyPersonalOrganizationPlan(
                                plan = dialog.plan,
                                isCurrent = { isSessionCurrent(before) && !_state.value.privacyLocked && TokenManager.accountIdentity.value == identity },
                                executeItem = { item ->
                                    AssistantPersonalOrganizationExecutor.executeItem(identity, item)
                                },
                            )
                        },
                    )
                }
                if (!isSessionCurrent(before)) return@launch
                when (execResult) {
                    is AiConfirmationExecutionResult.Rejected -> {
                        val msg = when (execResult.reason) {
                            com.android.purebilibili.core.ai.AiConfirmationConsumeFailure.EXPIRED ->
                                "整理确认单已过期，未执行任何修改，请重新点击查看并确认。"
                            com.android.purebilibili.core.ai.AiConfirmationConsumeFailure.ACCOUNT_CHANGED,
                            com.android.purebilibili.core.ai.AiConfirmationConsumeFailure.STATE_STALE ->
                                "账号或隐私锁状态已变化，已中止整理，未写入任何数据。"
                            else ->
                                "确认凭据已失效或已使用，未执行任何修改。"
                        }
                        _state.update {
                            it.copy(
                                planBusy = false,
                                planFeedback = AssistantPlanFeedback(rawMessage = msg, isError = true),
                            )
                        }
                    }
                    is AiConfirmationExecutionResult.Executed -> {
                        val res = execResult.value
                        val applied = res.appliedItems
                        val failed = res.failedItems
                        val nextTurns = if (applied.isNotEmpty() && dialog.turnId != null) {
                            _state.value.turns.updateTurnById(dialog.turnId) { t ->
                                t.copy(organizationPlanStatus = PersonalOrganizationPlanStatus.APPLIED)
                            }
                        } else {
                            _state.value.turns
                        }
                        val feedback = when {
                            res.isFullSuccess -> AssistantPlanFeedback(
                                rawMessage = "已完成 ${applied.size} 项 B 站整理（可一键撤销）",
                                isError = false,
                                canUndo = true,
                            )
                            applied.isNotEmpty() -> AssistantPlanFeedback(
                                rawMessage = "已成功 ${applied.size} 项，失败 ${failed.size} 项（可撤销已成功项）",
                                isError = true,
                                canUndo = true,
                            )
                            else -> AssistantPlanFeedback(
                                rawMessage = failed.firstOrNull()?.second ?: "整理执行失败，未完成任何修改。",
                                isError = true,
                            )
                        }
                        _state.update {
                            it.copy(
                                planBusy = false,
                                turns = nextTurns,
                                lastUndoPlan = if (applied.isNotEmpty()) null else it.lastUndoPlan,
                                lastUndoTurnId = if (applied.isNotEmpty()) null else it.lastUndoTurnId,
                                lastUndoOrgItems = applied,
                                lastUndoOrgTurnId = if (applied.isNotEmpty()) dialog.turnId else null,
                                planFeedback = feedback,
                            )
                        }
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
                    _state.update {
                        it.copy(
                            planBusy = false,
                            planFeedback = AssistantPlanFeedback(rawMessage = "执行整理时发生错误。", isError = true),
                        )
                    }
                }
            }
        }
    }

    fun undoLastOrganizationPlan() {
        val before = _state.value
        val items = before.lastUndoOrgItems
        if (items.isEmpty() || before.planBusy || !isSessionCurrent(before)) return
        val identity = TokenManager.accountIdentity.value
        val turnId = before.lastUndoOrgTurnId
        planJob?.cancel()
        planJob = viewModelScope.launch {
            _state.update { it.copy(planBusy = true, planFeedback = null) }
            try {
                val res = withContext(Dispatchers.IO) {
                    undoPersonalOrganizationItems(
                        items = items,
                        isCurrent = { isSessionCurrent(before) && TokenManager.accountIdentity.value == identity },
                        undoItem = { item ->
                            AssistantPersonalOrganizationExecutor.undoItem(identity, item)
                        },
                    )
                }
                if (!isSessionCurrent(before)) return@launch
                val nextTurns = if (res.isFullSuccess && turnId != null) {
                    _state.value.turns.updateTurnById(turnId) { t ->
                        t.copy(organizationPlanStatus = PersonalOrganizationPlanStatus.UNDONE)
                    }
                } else {
                    _state.value.turns
                }
                _state.update {
                    it.copy(
                        planBusy = false,
                        turns = nextTurns,
                        lastUndoOrgItems = if (res.isFullSuccess) emptyList() else it.lastUndoOrgItems,
                        lastUndoOrgTurnId = if (res.isFullSuccess) null else it.lastUndoOrgTurnId,
                        planFeedback = if (res.isFullSuccess) {
                            AssistantPlanFeedback(rawMessage = "已撤销刚刚的 ${res.appliedItems.size} 项整理。", isError = false)
                        } else {
                            AssistantPlanFeedback(
                                rawMessage = "已撤销 ${res.appliedItems.size} 项，${res.failedItems.size} 项撤销失败。",
                                isError = true,
                            )
                        },
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (isSessionCurrent(before)) {
                    _state.update {
                        it.copy(
                            planBusy = false,
                            planFeedback = AssistantPlanFeedback(rawMessage = "撤销整理失败，请稍后重试。", isError = true),
                        )
                    }
                }
            }
        }
    }

    private fun handleBatchApplyResult(
        result: AssistantBatchApplyResult,
        turnId: Long?,
        appliedPlanId: String?,
        isUndo: Boolean,
    ) {
        when (result) {
            is AssistantBatchApplyResult.Applied -> _state.update { state ->
                val updatedTurns = if (turnId != null) {
                    state.turns.updateTurnById(turnId) { turn ->
                        val nextStatus = if (isUndo) AssistantChangePlanStatus.UNDONE else AssistantChangePlanStatus.APPLIED
                        val nextMap = if (!appliedPlanId.isNullOrBlank()) {
                            buildMap {
                                turn.planStatusesById.forEach { (id, status) ->
                                    put(
                                        id,
                                        if (!isUndo && status == AssistantChangePlanStatus.APPLIED && id != appliedPlanId) {
                                            AssistantChangePlanStatus.PROPOSED
                                        } else {
                                            status
                                        },
                                    )
                                }
                                put(appliedPlanId, nextStatus)
                            }
                        } else {
                            turn.planStatusesById
                        }
                        val nextSingleStatus = if (appliedPlanId == null || turn.proposedPlan?.planId == appliedPlanId) {
                            nextStatus
                        } else if (!isUndo && turn.planStatus == AssistantChangePlanStatus.APPLIED) {
                            AssistantChangePlanStatus.PROPOSED
                        } else {
                            turn.planStatus
                        }
                        turn.copy(
                            planStatus = nextSingleStatus,
                            planStatusesById = nextMap,
                        )
                    }
                } else {
                    state.turns
                }
                val planTitle = result.appliedPlan.title.trim()
                val summaryMsg = if (isUndo) {
                    when {
                        planTitle.isNotBlank() -> "已撤销「${planTitle.removePrefix("撤销：")}」（${result.appliedCount} 项设置）"
                        result.appliedCount > 1 -> "已撤销最近 ${result.appliedCount} 项设置修改"
                        else -> null
                    }
                } else {
                    when {
                        planTitle.isNotBlank() -> "已应用「$planTitle」并回读确认（${result.appliedCount} 项设置）"
                        result.appliedCount > 1 -> "已应用并回读确认 ${result.appliedCount} 项设置修改"
                        else -> null
                    }
                }
                state.copy(
                    planBusy = false,
                    turns = updatedTurns,
                    lastUndoPlan = if (isUndo) null else result.undoPlan,
                    lastUndoTurnId = if (isUndo) null else turnId,
                    lastUndoPlanId = if (isUndo) null else appliedPlanId,
                    planFeedback = AssistantPlanFeedback(
                        messageRes = if (isUndo) R.string.settings_ai_action_undone else R.string.settings_ai_action_applied,
                        rawMessage = summaryMsg,
                        canUndo = !isUndo,
                    ),
                )
            }
            is AssistantBatchApplyResult.Stale -> _state.update {
                it.copy(
                    planBusy = false,
                    lastUndoPlan = null,
                    lastUndoTurnId = null,
                    lastUndoPlanId = null,
                    planFeedback = AssistantPlanFeedback(
                        rawMessage = "「${result.settingTitle}」或关联设置已被手动修改，已取消操作以避免覆盖最新选择。",
                        isError = true,
                    ),
                )
            }
            is AssistantBatchApplyResult.ReadbackMismatch -> _state.update {
                it.copy(
                    planBusy = false,
                    lastUndoPlan = null,
                    lastUndoTurnId = null,
                    lastUndoPlanId = null,
                    planFeedback = AssistantPlanFeedback(
                        rawMessage = "回读「${result.settingTitle}」时发现与目标不一致，请进入对应设置页核对。",
                        isError = true,
                    ),
                )
            }
            AssistantBatchApplyResult.NothingToApply -> _state.update {
                it.copy(
                    planBusy = false,
                    planFeedback = AssistantPlanFeedback(rawMessage = "目标设置已处于预期状态，无需修改。"),
                )
            }
            AssistantBatchApplyResult.Cancelled -> _state.update { it.copy(planBusy = false) }
        }
    }

    fun dismissPlanFeedback() {
        _state.update { it.copy(planFeedback = null) }
    }

    private fun buildExpectedStateSnapshot(plan: AssistantChangePlan): Map<String, String> = buildMap {
        for (item in plan.actionableItems) {
            put(item.settingId, item.currentRawValue)
            for ((coupledId, expectedVal) in item.coupledExpectedValues) {
                put(coupledId, expectedVal)
            }
        }
    }

    private suspend fun readLiveStateSnapshot(plan: AssistantChangePlan): Map<String, String> {
        val keys = linkedSetOf<String>()
        for (item in plan.actionableItems) {
            keys += item.settingId
            keys += item.coupledExpectedValues.keys
        }
        return buildMap {
            for (key in keys) {
                val control = NativeSettingsAssistantRegistry.findControl(key) ?: continue
                put(key, control.readRaw(getApplication()))
            }
        }
    }

    private fun isSessionCurrent(expected: SettingsAssistantUiState): Boolean =
        PluginManager.isEnabled(BuiltinPluginIds.SETTINGS_ASSISTANT) &&
            TokenManager.accountIdentity.value.generation == expected.generation &&
            AiSessionRuntime.currentPluginGeneration(BuiltinPluginIds.SETTINGS_ASSISTANT) == expected.pluginGeneration &&
            AiSessionRuntime.keyClearEpoch.value == expected.keyClearEpoch

    private fun currentTaskSessionSnapshot(
        config: SettingsAssistantModelConfig,
        state: SettingsAssistantUiState,
        dataAccountScope: String = "settings_local",
    ): AiTaskSessionSnapshot = AiTaskSessionSnapshot(
        sessionRestored = true,
        accountIdentity = TokenManager.accountIdentity.value,
        dataAccountScope = dataAccountScope,
        configRevision = config.revision,
        endpoint = config.endpoint,
        pluginEnabled = PluginManager.isEnabled(BuiltinPluginIds.SETTINGS_ASSISTANT),
        pluginEnableGeneration = AiSessionRuntime.currentPluginGeneration(BuiltinPluginIds.SETTINGS_ASSISTANT),
        consentGranted = true,
        consentVersion = 1L,
        keyClearEpoch = AiSessionRuntime.keyClearEpoch.value,
    )

    private fun launchQuestion(
        question: String,
        results: List<SettingsSearchResult>,
        entries: List<SettingsAssistantContextEntry>,
        history: List<AssistantTurn>,
        baseTurns: List<AssistantTurn>,
        clearDraft: Boolean,
        settingsState: SettingsUiState,
        explicitConfig: SettingsAssistantModelConfig? = null,
        explicitPersonalContext: PersonalContextAttachment? = null,
    ) {
        val before = _state.value
        val config = explicitConfig ?: before.config ?: return
        if (!config.isReady || before.generating || question.isBlank()) return
        if (config.identity != TokenManager.accountIdentity.value) return
        if (!isSessionCurrent(before) || before.config != config) return
        val recentHistory = assistantHistory(history).filterNot { before.privacyLocked && it.attachedPersonalContextLabel != null }
        val pluginSummary = if (shouldAttachPluginSummary(question)) {
            buildPluginPermissionSummary(
                builtinPlugins = PluginManager.pluginsFlow.value,
                bpxRecords = BpxInstaller.extensionsFlow.value,
            )
        } else {
            ""
        }
        val attachedPersonal = when {
            before.privacyLocked -> null
            explicitPersonalContext != null -> explicitPersonalContext.takeIf { it.accountGeneration == before.generation }
            clearDraft -> before.personalContext?.takeIf { it.accountGeneration == before.generation }
            else -> null
        }
        // The history loader has already initialized the in-memory purpose account snapshot.
        fun historyScopeCurrent(): Boolean = attachedPersonal?.source != PersonalContextSource.WATCH_HISTORY ||
            AccountSessionStore.getPurposeAccountMid(getApplication(), AccountPurpose.WATCH_HISTORY) == attachedPersonal.historyPurposeMid
        if (!historyScopeCurrent()) {
            _state.update { it.copy(personalContext = null, inlineWarning = "观看历史账号已变化，请重新选择历史记录。") }
            return
        }
        fun current(): Boolean = isSessionCurrent(before) && _state.value.config == config &&
            config.identity == TokenManager.accountIdentity.value && historyScopeCurrent() &&
            (attachedPersonal == null || !_state.value.privacyLocked)
        val personalContextBlock = attachedPersonal?.let { renderPersonalContextForModel(it) }.orEmpty()
        val initialEntries = entries.take(6).map { it.copy(subtitle = it.subtitle.take(300)) }
        if (containsAssistantSecret(question, recentHistory, initialEntries, pluginSummary, personalContextBlock)) {
            _state.update {
                it.copy(inlineWarning = "检测到疑似 API Key、Cookie 或登录凭据，已阻止发送，请先移除敏感文本。")
            }
            return
        }

        val id = ++nextId
        val initialActions = rankAssistantSettingActions(results, answer = "", maxActions = 3)
        val taskDataScope = attachedPersonal?.dataAccountScope ?: "settings_local"
        val initialSnap = currentTaskSessionSnapshot(config, before, dataAccountScope = taskDataScope)
        val lease = AiTaskLease(
            taskId = AiSessionRuntime.allocateTaskId(),
            scene = AiSceneId.SETTINGS_ASSISTANT,
            snapshot = initialSnap,
        )
        val activeSkills = before.skills.filter { it.enabled }
        val pinnedSkill = before.pinnedSkill
            ?: if (com.android.purebilibili.core.ai.AiEndpointCapabilityCache.get(config.endpoint, config.model).supportsTools ==
                com.android.purebilibili.core.ai.AiCapabilitySupport.UNSUPPORTED
            ) {
                matchAutoTriggeredSkill(question, activeSkills)
            } else {
                null
            }
        val attachments = if (clearDraft) before.attachedImages else emptyList()
        val videoSession = AssistantVideoSession(
            attachment = attachedPersonal,
            question = question,
            previousPublicVideos = recentHistory.lastOrNull()?.videoCard?.takeUnless { it.personal }?.videos.orEmpty(),
            search = { request -> searchAssistantVideos(config.identity, request) },
        )
        val handlers = buildNativeToolHandlers(settingsState, activeSkills, videoSession)

        _state.update {
            it.copy(
                inlineWarning = null,
                draft = if (clearDraft) "" else it.draft,
                attachedImages = if (clearDraft) emptyList() else it.attachedImages,
                personalContext = if (clearDraft) null else it.personalContext,
                personalContextError = null,
                turns = baseTurns + AssistantTurn(
                    id = id,
                    question = question,
                    modelLabel = "${config.provider.displayName(getApplication())} · ${config.model}",
                    relatedActions = initialActions,
                    includedPluginSummary = pluginSummary.isNotBlank(),
                    attachedImageCount = attachments.size,
                    attachedPersonalContextLabel = attachedPersonal?.turnBadgeLabel,
                    loadedSkills = listOfNotNull(pinnedSkill?.name),
                ),
            )
        }
        askJob?.cancel()
        askJob = viewModelScope.launch {
            try {
                val liveEntries = withContext(Dispatchers.IO) {
                    initialEntries.map { entry ->
                        val live = readSafeLiveSettingValue(getApplication(), entry.settingId, settingsState)
                        entry.copy(currentValue = live.ifBlank { entry.currentValue })
                    }
                }
                if (!current()) return@launch
                if (containsAssistantSecret(question, recentHistory, liveEntries, pluginSummary, personalContextBlock)) {
                    updateTurn(id) {
                        it.copy(status = AssistantStatus.FAILED, errorRes = R.string.settings_ai_preview_secret, thinking = false)
                    }
                    return@launch
                }
                val response = SettingsAssistantStore(config.identity).ask(
                    context = getApplication(),
                    config = config,
                    question = question,
                    history = recentHistory,
                    entries = liveEntries,
                    pluginSummary = pluginSummary,
                    personalContextBlock = personalContextBlock,
                    availableSkills = activeSkills,
                    pinnedSkill = pinnedSkill,
                    attachments = attachments,
                    allowProposeChanges = true,
                    privacyLocked = _state.value.privacyLocked,
                    lease = lease,
                    currentSessionProvider = { currentTaskSessionSnapshot(config, before, dataAccountScope = taskDataScope) },
                    handlers = handlers,
                    current = ::current,
                    onReasoning = {
                        if (current()) updateTurn(id) { it.copy(thinking = true) }
                    },
                    onReasoningText = { reasoningPartial ->
                        if (current()) updateTurn(id) { it.copy(reasoning = reasoningPartial, thinking = true) }
                    },
                    onToolActivity = { activity ->
                        if (current()) updateTurn(id) { turn ->
                            val nextActivities = if (activity.startsWith("正在调用") || turn.toolActivities.lastOrNull() == activity) {
                                turn.toolActivities
                            } else {
                                turn.toolActivities + activity
                            }
                            turn.copy(
                                activeToolHint = activity,
                                toolActivities = nextActivities,
                                thinking = false,
                            )
                        }
                    },
                    onLiveWidget = { widget ->
                        if (current()) updateTurn(id) { turn ->
                            if (turn.liveWidgets.size >= 4) turn
                            else turn.copy(liveWidgets = turn.liveWidgets + widget)
                        }
                    },
                    onText = { partial ->
                        if (current()) updateTurn(id) { it.copy(answer = partial, thinking = false, activeToolHint = null) }
                    },
                )
                if (current()) {
                    val discoveredResults = withContext(Dispatchers.Default) {
                        resolveDiscoveredSearchResults(results, response.discoveredSettingIds)
                    }
                    val rankedActions = rankAssistantSettingActions(discoveredResults, answer = response.answer, maxActions = 4)
                    val combinedSkills = (listOfNotNull(pinnedSkill?.name) + response.loadedSkills).distinct()
                    val issuedPersonalRequest = response.pendingPersonalContextRequest
                        ?.takeIf { !_state.value.privacyLocked }
                        ?.let { req ->
                            val stateSnap = withContext(Dispatchers.IO) { readPersonalContextAuthStateSnapshot() }
                            val token = confirmationRegistry.issue(
                                surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
                                toolInternalId = PERSONAL_REQUEST_CONTEXT_TOOL_INTERNAL_ID,
                                normalizedArgsJson = "${req.source.name}:${req.historyWindow.name}:${req.selectedFolderId ?: "all"}:${req.historyQuery}",
                                targetId = req.requestId,
                                expectedStateSnapshot = stateSnap,
                                accountGeneration = before.generation,
                                ttlMs = 300_000L,
                            )
                            req.copy(
                                originalQuestion = question,
                                accountGeneration = before.generation,
                                confirmationId = token.confirmationId,
                                status = PersonalContextAuthStatus.PENDING,
                            )
                        }
                    if (!current()) return@launch
                    updateTurn(id) {
                        it.copy(
                            answer = response.answer.ifBlank {
                                if (videoSession.card != null) "请查看视频卡片。" else ""
                            },
                            reasoning = response.reasoning.ifBlank { it.reasoning },
                            status = AssistantStatus.COMPLETE,
                            thinking = false,
                            activeToolHint = null,
                            truncated = response.truncated,
                            relatedActions = rankedActions,
                            proposedPlan = response.proposedPlan,
                            proposedPlans = response.proposedPlans,
                            pendingPersonalContextRequest = issuedPersonalRequest,
                            proposedOrganizationPlan = response.proposedOrganizationPlan?.takeUnless { _state.value.privacyLocked },
                            organizationPlanStatus = PersonalOrganizationPlanStatus.PROPOSED,
                            liveWidgets = response.liveWidgets.ifEmpty { it.liveWidgets },
                            videoCard = videoSession.card?.takeUnless { card -> card.personal && _state.value.privacyLocked },
                            planStatus = AssistantChangePlanStatus.PROPOSED,
                            planStatusesById = emptyMap(),
                            toolActivities = response.toolActivities,
                            loadedSkills = combinedSkills,
                            usedNativeTools = response.usedNativeTools,
                            usage = response.usage,
                        )
                    }
                    persistActiveSessionAsync()
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                val message = assistantErrorMessageRes(error)
                if (current()) {
                    updateTurn(id) {
                        it.copy(
                            status = AssistantStatus.FAILED,
                            errorRes = message,
                            thinking = false,
                            videoCard = videoSession.card?.takeUnless { card -> card.personal && _state.value.privacyLocked },
                            activeToolHint = null,
                        )
                    }
                }
            } finally {
                if (!historyScopeCurrent()) {
                    updateTurn(id) {
                        it.copy(status = AssistantStatus.STOPPED, thinking = false, activeToolHint = null, videoCard = null)
                    }
                }
            }
        }
    }

    private fun buildNativeToolHandlers(
        settingsState: SettingsUiState,
        activeSkills: List<AiSkill>,
        videoSession: AssistantVideoSession,
    ): NativeSettingsToolHandlers {
        val app = getApplication<Application>()
        return NativeSettingsToolHandlers(
            videoSession = videoSession,
            querySettings = { query, rawCategory, limit ->
                withContext(Dispatchers.IO) {
                    val categoryFilter = resolveSettingsCategoryFilter(rawCategory)
                    val hits = searchNativeSettingsEntries(
                        query = query,
                        categoryFilter = categoryFilter,
                        limit = limit,
                    )
                    hits.map { result ->
                        val control = NativeSettingsAssistantRegistry.findControl(result.settingId)
                        val liveVal = readSafeLiveSettingValue(app, result.settingId, settingsState)
                        NativeSettingsQueryItem(
                            settingId = control?.settingId ?: result.settingId,
                            title = control?.title ?: result.title,
                            category = control?.category?.title ?: result.section,
                            currentValue = liveVal.ifBlank { "未知" },
                            subtitle = result.subtitle,
                            writable = control != null,
                            options = control?.valueKind?.optionsSummary().orEmpty(),
                            coupledWith = control?.coupledSettingIds.orEmpty(),
                        )
                    }
                }
            },
            inspectSettings = { settingId, rawCategory ->
                withContext(Dispatchers.IO) {
                    if (!settingId.isNullOrBlank()) {
                        if (isSensitiveSettingId(settingId)) return@withContext emptyList()
                        val expandedIds = resolveExpandableControlGroupIds(settingId)
                        if (expandedIds.isNotEmpty()) {
                            return@withContext expandedIds.mapNotNull { id ->
                                val control = NativeSettingsAssistantRegistry.findControl(id) ?: return@mapNotNull null
                                val liveVal = runCatching { control.valueKind.displayLabel(control.readRaw(app)) }
                                    .getOrDefault("未知")
                                NativeSettingsQueryItem(
                                    settingId = control.settingId,
                                    title = control.title,
                                    category = control.category.title,
                                    currentValue = liveVal,
                                    subtitle = settingSearchDescription(control.settingId),
                                    writable = true,
                                    options = control.valueKind.optionsSummary(),
                                    coupledWith = control.coupledSettingIds,
                                )
                            }
                        }
                        val control = NativeSettingsAssistantRegistry.findControl(settingId)
                        val dirItem = settingsItemById(settingId)
                        val liveVal = readSafeLiveSettingValue(app, settingId, settingsState)
                        if (control == null && dirItem == null) return@withContext emptyList()
                        listOf(
                            NativeSettingsQueryItem(
                                settingId = control?.settingId ?: settingId,
                                title = control?.title ?: dirItem?.title ?: settingId,
                                category = control?.category?.title ?: dirItem?.page?.title.orEmpty(),
                                currentValue = liveVal.ifBlank { "未知" },
                                subtitle = settingSearchDescription(settingId),
                                writable = control != null,
                                options = control?.valueKind?.optionsSummary().orEmpty(),
                                coupledWith = control?.coupledSettingIds.orEmpty(),
                            )
                        )
                    } else {
                        val categoryFilter = resolveSettingsCategoryFilter(rawCategory)
                        val controls = NativeSettingsAssistantRegistry.listByCategory(categoryFilter).take(24)
                        controls.map { control ->
                            val liveVal = runCatching { control.valueKind.displayLabel(control.readRaw(app)) }
                                .getOrDefault("未知")
                            NativeSettingsQueryItem(
                                settingId = control.settingId,
                                title = control.title,
                                category = control.category.title,
                                currentValue = liveVal,
                                subtitle = "",
                                writable = true,
                                options = control.valueKind.optionsSummary(),
                                coupledWith = control.coupledSettingIds,
                            )
                        }
                    }
                }
            },
            listWritableSettings = { rawCategory ->
                withContext(Dispatchers.IO) {
                    val categoryFilter = resolveSettingsCategoryFilter(rawCategory)
                    NativeSettingsAssistantRegistry.listByCategory(categoryFilter).map { control ->
                        val liveVal = runCatching { control.valueKind.displayLabel(control.readRaw(app)) }
                            .getOrDefault("未知")
                        NativeSettingsQueryItem(
                            settingId = control.settingId,
                            title = control.title,
                            category = control.category.title,
                            currentValue = liveVal,
                            subtitle = "",
                            writable = true,
                            options = control.valueKind.optionsSummary(),
                            coupledWith = control.coupledSettingIds,
                        )
                    }
                }
            },
            proposeChange = { settingId, value, reason ->
                withContext(Dispatchers.IO) {
                    if (isSensitiveSettingId(settingId)) {
                        return@withContext NativeProposeChangeOutcome.Rejected(
                            "SENSITIVE_SETTING_FORBIDDEN",
                            "安全策略禁止 AI 修改隐私、凭据或账号类设置",
                        )
                    }
                    val control = NativeSettingsAssistantRegistry.findControl(settingId)
                        ?: return@withContext NativeProposeChangeOutcome.Rejected(
                            "NOT_WRITABLE",
                            "设置 $settingId 暂不支持 AI 直接生成修改方案，请引导用户前往对应设置页手动调整",
                        )
                    val changeItem = buildAssistantSettingChangeItem(
                        control = control,
                        requestedRawValue = value,
                        reason = reason,
                        sdkInt = Build.VERSION.SDK_INT,
                        readRawById = { id ->
                            NativeSettingsAssistantRegistry.findControl(id)?.readRaw(app).orEmpty()
                        },
                    ) ?: return@withContext NativeProposeChangeOutcome.Rejected(
                        "INVALID_VALUE",
                        "目标值 '$value' 不在合法选项内：${control.valueKind.optionsSummary().joinToString(" / ")}",
                    )
                    NativeProposeChangeOutcome.Proposed(changeItem)
                }
            },
            proposeOrganization = { action, targetId, targetLabel, destinationId, reason ->
                if (_state.value.privacyLocked) {
                    ProposePersonalOrganizationOutcome.Rejected(
                        "PRIVACY_LOCKED",
                        "隐私内容验证已锁定，禁止生成账号整理方案",
                    )
                } else {
                    AssistantPersonalOrganizationExecutor.propose(
                        expectedIdentity = TokenManager.accountIdentity.value,
                        actionRaw = action,
                        targetIdRaw = targetId,
                        targetLabel = targetLabel,
                        destinationIdRaw = destinationId,
                        reason = reason,
                    )
                }
            },
            loadSkill = { skillId ->
                activeSkills.firstOrNull { it.id.equals(skillId.trim(), ignoreCase = true) && it.enabled }
            },
        )
    }

    private fun resolveDiscoveredSearchResults(
        initial: List<SettingsSearchResult>,
        discoveredIds: List<String>,
    ): List<SettingsSearchResult> {
        if (discoveredIds.isEmpty()) return initial
        val merged = linkedMapOf<String, SettingsSearchResult>()
        val catalogById = listSettingsSearchCatalog().associateBy { it.settingId }
        for (id in discoveredIds) {
            if (isSensitiveSettingId(id)) continue
            val direct = catalogById[id]
            if (direct != null) {
                merged.putIfAbsent(direct.settingId, direct)
                continue
            }
            val parentFallbackId = when {
                id.startsWith("$CARD_TRANSITION_MOTION_SETTING_ID.") -> CARD_TRANSITION_MOTION_SETTING_ID
                id.startsWith("glass.") -> "appearance.effective_liquid_glass_enabled"
                else -> null
            }
            val parentHit = parentFallbackId?.let { catalogById[it] }
            if (parentHit != null) {
                merged.putIfAbsent(parentHit.settingId, parentHit)
                continue
            }
            val control = NativeSettingsAssistantRegistry.findControl(id)
            if (control != null) {
                val legacyHit = control.legacyIds.firstNotNullOfOrNull { catalogById[it] }
                if (legacyHit != null) {
                    merged.putIfAbsent(legacyHit.settingId, legacyHit)
                }
            }
        }
        for (item in initial) {
            merged.putIfAbsent(item.settingId, item)
        }
        return merged.values.toList()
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
        updateTurn(last.id) { it.copy(status = AssistantStatus.STOPPED, thinking = false, activeToolHint = null) }
        askJob?.cancel()
        persistActiveSessionAsync()
    }

    fun newChat() {
        if (_state.value.turns.any { it.status != AssistantStatus.GENERATING }) {
            persistActiveSessionAsync()
        }
        reset()
    }

    private fun reset(
        generation: Long = TokenManager.accountIdentity.value.generation,
        pluginGeneration: Long = AiSessionRuntime.currentPluginGeneration(BuiltinPluginIds.SETTINGS_ASSISTANT),
        keyClearEpoch: Long = AiSessionRuntime.keyClearEpoch.value,
        keepDraft: Boolean = false,
        clearSessions: Boolean = false,
    ) {
        val prevGen = _state.value.generation
        askJob?.cancel()
        askJob = null
        planJob?.cancel()
        planJob = null
        personalContextJob?.cancel()
        personalContextJob = null
        favoriteFoldersJob?.cancel()
        favoriteFoldersJob = null
        deferredEntryRequest = null
        viewModelScope.launch {
            confirmationRegistry.revokeAllForAccount(prevGen)
        }
        _state.update {
            it.copy(
                activeSessionId = null,
                sessions = if (clearSessions) emptyList() else it.sessions,
                turns = emptyList(),
                draft = if (keepDraft) it.draft else "",
                attachedImages = emptyList(),
                attachingImage = false,
                personalContext = null,
                loadingPersonalContext = false,
                personalContextError = null,
                ephemeralSession = false,
                publicFavoriteFolders = if (clearSessions) emptyList() else it.publicFavoriteFolders,
                loadingFavoriteFolders = false,
                generation = generation,
                pluginGeneration = pluginGeneration,
                keyClearEpoch = keyClearEpoch,
                pendingChangeDialog = null,
                pendingOrgDialog = null,
                lastUndoPlan = null,
                lastUndoTurnId = null,
                lastUndoPlanId = null,
                lastUndoOrgItems = emptyList(),
                lastUndoOrgTurnId = null,
                planBusy = false,
                planFeedback = null,
                inlineWarning = null,
            )
        }
    }
}
