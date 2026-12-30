package com.android.purebilibili.feature.settings

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiApiFormat
import com.android.purebilibili.core.ai.AiImportBatchResult
import com.android.purebilibili.core.ai.AiImportedProfileCandidate
import com.android.purebilibili.core.ai.AiProfileSortMode
import com.android.purebilibili.core.ai.AiProviderPresetTemplate
import com.android.purebilibili.core.ai.AiProviderProfile
import com.android.purebilibili.core.ai.AiProviderProfileSnapshot
import com.android.purebilibili.core.ai.AiReasoningEffort
import com.android.purebilibili.core.ai.AiSceneId
import com.android.purebilibili.core.ai.AiTemperaturePreset
import com.android.purebilibili.core.ai.formatCustomHeadersText
import com.android.purebilibili.core.ai.newAiProfileId
import com.android.purebilibili.core.ai.parseCustomHeadersText
import com.android.purebilibili.core.ai.parseFallbackEndpointsText
import com.android.purebilibili.core.ai.parseUniversalAiImport
import com.android.purebilibili.core.ai.previewNormalizedAiEndpointForFormat
import com.android.purebilibili.core.ai.requiresApiKeyForEndpoint
import com.android.purebilibili.core.ai.validateExtraBodyJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * 并发测速纯挂起引擎（可独立单测，限制并发数防止触发本地或中转连接风暴）。
 */
internal suspend fun runBatchProfileLatencyTests(
    targets: List<AiProviderProfileSnapshot>,
    maxConcurrency: Int = 4,
    measure: suspend (AiProviderProfileSnapshot) -> Long,
    onItemFinished: (profileId: String, state: AiProviderLatencyState) -> Unit,
): List<Pair<AiProviderProfileSnapshot, AiProviderLatencyState>> = coroutineScope {
    val semaphore = Semaphore(permits = maxConcurrency.coerceAtLeast(1))
    targets.map { snap ->
        async {
            semaphore.withPermit {
                val state = try {
                    AiProviderLatencyState.Success(measure(snap))
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    AiProviderLatencyState.Failed(assistantErrorMessageRes(error))
                }
                onItemFinished(snap.id, state)
                snap to state
            }
        }
    }.awaitAll()
}

@Stable
internal class AiModelConfigFormController(
    private val app: Application,
    private val context: Context,
    private val scope: CoroutineScope,
    private val store: SettingsAssistantStore,
    initialProfile: AiProviderProfile,
) {
    var editingProfileId by mutableStateOf(initialProfile.id)
    var profileName by mutableStateOf(initialProfile.name)
    var provider by mutableStateOf(initialProfile.provider)
    var apiFormat by mutableStateOf(initialProfile.apiFormat)
    var endpoint by mutableStateOf(initialProfile.endpoint)
    var fallbackEndpointsText by mutableStateOf(initialProfile.fallbackEndpoints.joinToString("\n"))
    var model by mutableStateOf(initialProfile.model)
    var savedModels by mutableStateOf(initialProfile.savedModels)
    var apiKey by mutableStateOf("")
    var showApiKey by mutableStateOf(false)
    var customHeadersText by mutableStateOf(formatCustomHeadersText(initialProfile.customHeaders))
    var customTemperatureText by mutableStateOf(initialProfile.customTemperature?.toString().orEmpty())
    var topPText by mutableStateOf(initialProfile.topP?.toString().orEmpty())
    var maxOutputTokensText by mutableStateOf(initialProfile.maxOutputTokens?.toString().orEmpty())
    var timeoutSeconds by mutableStateOf(initialProfile.timeoutSeconds)
    var extraBodyJson by mutableStateOf(initialProfile.extraBodyJson)
    var notes by mutableStateOf(initialProfile.notes)

    var saving by mutableStateOf(false)
    var testing by mutableStateOf(false)
    var fetchingModels by mutableStateOf(false)
    var fetchedModels by mutableStateOf<List<String>>(emptyList())
    var showAllModelsDialog by mutableStateOf(false)
    var showPresetPicker by mutableStateOf(false)
    var showImportDialog by mutableStateOf(false)
    var importInitialText by mutableStateOf("")
    var importError by mutableStateOf<String?>(null)
    var pendingImportBatch by mutableStateOf<AiImportBatchResult?>(null)
    var exportTargets by mutableStateOf<List<AiProviderProfileSnapshot>?>(null)
    var deleteTarget by mutableStateOf<AiProviderProfileSnapshot?>(null)
    var latencyByProfileId by mutableStateOf<Map<String, AiProviderLatencyState>>(emptyMap())
    var sortMode by mutableStateOf(AiProfileSortMode.MANUAL)
    var batchTesting by mutableStateOf(false)
    var batchTestDone by mutableIntStateOf(0)
    var batchTestTotal by mutableIntStateOf(0)
    var confirmClearKey by mutableStateOf(false)
    var affectedScenesForClear by mutableStateOf<List<AiSceneId>>(emptyList())
    var feedback by mutableStateOf<AssistantFormFeedback?>(null)

    private var batchTestJob: Job? = null

    val busy: Boolean get() = saving || testing || fetchingModels

    fun dispose() {
        batchTestJob?.cancel()
        batchTestJob = null
    }

    fun loadProfile(target: AiProviderProfile) {
        editingProfileId = target.id
        profileName = target.name
        provider = target.provider
        apiFormat = target.apiFormat
        endpoint = target.endpoint
        fallbackEndpointsText = target.fallbackEndpoints.joinToString("\n")
        model = target.model
        savedModels = target.savedModels
        apiKey = ""
        showApiKey = false
        fetchedModels = emptyList()
        customHeadersText = formatCustomHeadersText(target.customHeaders)
        customTemperatureText = target.customTemperature?.toString().orEmpty()
        topPText = target.topP?.toString().orEmpty()
        maxOutputTokensText = target.maxOutputTokens?.toString().orEmpty()
        timeoutSeconds = target.timeoutSeconds
        extraBodyJson = target.extraBodyJson
        notes = target.notes
        feedback = null
    }

    fun applyPreset(preset: AiProviderPresetTemplate) {
        showPresetPicker = false
        loadProfile(
            AiProviderProfile(
                id = newAiProfileId(),
                name = preset.displayName,
                provider = preset.provider,
                apiFormat = preset.apiFormat,
                endpoint = preset.endpoint,
                model = preset.defaultModel,
                savedModels = preset.recommendedModels,
            )
        )
        feedback = AssistantFormFeedback(
            messageRes = 0,
            isSuccess = true,
            rawMessage = "已新建「${preset.displayName}」草稿，填好信息后点击保存即可加入配置列表。",
        )
    }

    fun createBlankCustom() {
        showPresetPicker = false
        loadProfile(
            AiProviderProfile(
                id = newAiProfileId(),
                name = "",
                provider = AssistantProvider.CUSTOM,
                apiFormat = AiApiFormat.OPENAI_CHAT,
                endpoint = "",
                model = "",
            )
        )
        feedback = AssistantFormFeedback(
            messageRes = 0,
            isSuccess = true,
            rawMessage = "已新建空白自定义配置，支持任意协议与中转/本地地址。",
        )
    }

    fun onEndpointChanged(next: String) {
        val prevNorm = previewNormalizedAiEndpointForFormat(endpoint, apiFormat)
        val nextNorm = previewNormalizedAiEndpointForFormat(next, apiFormat)
        if (nextNorm != prevNorm && next.trim() != endpoint.trim()) {
            apiKey = ""
            showApiKey = false
            fetchedModels = emptyList()
        }
        endpoint = next
        feedback = null
    }

    fun resetDefaultEndpoint() {
        if (provider != AssistantProvider.CUSTOM) {
            endpoint = provider.endpoint
            apiFormat = AiApiFormat.OPENAI_CHAT
            apiKey = ""
            showApiKey = false
            fetchedModels = emptyList()
            feedback = null
        }
    }

    fun tryOpenImportPreview(raw: String): Boolean {
        val parsed = parseUniversalAiImport(raw) ?: return false
        pendingImportBatch = parsed
        showImportDialog = false
        importError = null
        return true
    }

    fun fillImportedCandidate(item: AiImportedProfileCandidate) {
        loadProfile(
            AiProviderProfile(
                id = newAiProfileId(),
                name = item.name,
                provider = item.provider,
                apiFormat = item.apiFormat,
                endpoint = item.endpoint,
                fallbackEndpoints = item.fallbackEndpoints,
                model = item.model,
                savedModels = item.savedModels,
                customHeaders = item.customHeaders,
                customTemperature = item.customTemperature,
                topP = item.topP,
                maxOutputTokens = item.maxOutputTokens,
                timeoutSeconds = item.timeoutSeconds,
                extraBodyJson = item.extraBodyJson,
                notes = item.notes,
            )
        )
        apiKey = item.apiKey
        pendingImportBatch = null
        feedback = AssistantFormFeedback(
            messageRes = 0,
            isSuccess = true,
            rawMessage = "已将导入内容预填到表单，补充核对后点击保存即可。",
        )
    }

    fun pinCurrentModel() {
        val clean = model.trim()
        if (clean.isNotEmpty() && clean !in savedModels) {
            savedModels = (listOf(clean) + savedModels).distinct()
            feedback = AssistantFormFeedback(0, true, rawMessage = "已将「$clean」加入备选模型列表（点击保存生效）")
        }
    }

    fun removeSavedModel(targetModel: String) {
        savedModels = savedModels.filterNot { it == targetModel }
    }

    fun togglePinModel(candidate: String) {
        savedModels = if (candidate in savedModels) {
            savedModels.filterNot { it == candidate }
        } else {
            (savedModels + candidate).distinct()
        }
    }

    fun buildDraftProfile(forceNewId: Boolean = false): AiProviderProfile {
        val id = if (forceNewId) newAiProfileId() else editingProfileId.ifBlank { newAiProfileId() }
        val parsedTemp = customTemperatureText.trim().toDoubleOrNull()?.coerceIn(0.0, 2.0)
        val parsedTopP = topPText.trim().toDoubleOrNull()?.coerceIn(0.0, 1.0)
        val parsedMaxTokens = maxOutputTokensText.trim().toIntOrNull()?.takeIf { it > 0 }
        val cleanModel = model.trim()
        val combinedModels = (listOf(cleanModel) + savedModels).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val headers = parseCustomHeadersText(customHeadersText)
        val fallbacks = parseFallbackEndpointsText(fallbackEndpointsText, apiFormat)
        return AiProviderProfile(
            id = id,
            name = profileName.trim().ifBlank { provider.displayName(context) },
            provider = provider,
            apiFormat = apiFormat,
            endpoint = endpoint.trim(),
            fallbackEndpoints = fallbacks,
            model = cleanModel,
            savedModels = combinedModels,
            customHeaders = headers,
            timeoutSeconds = timeoutSeconds,
            customTemperature = parsedTemp,
            topP = parsedTopP,
            maxOutputTokens = parsedMaxTokens,
            extraBodyJson = extraBodyJson.trim(),
            notes = notes.trim(),
        )
    }

    fun toggleBatchSpeedTest(profiles: List<AiProviderProfileSnapshot>) {
        if (batchTesting) {
            batchTestJob?.cancel()
            batchTestJob = null
            batchTesting = false
            latencyByProfileId = latencyByProfileId.mapValues { (_, st) ->
                if (st is AiProviderLatencyState.Testing) AiProviderLatencyState.Idle else st
            }
            feedback = AssistantFormFeedback(0, true, rawMessage = "已停止批量测速")
            return
        }
        val targets = profiles.filter { it.isReady }
        if (targets.isEmpty()) return
        batchTesting = true
        batchTestDone = 0
        batchTestTotal = targets.size
        feedback = null
        latencyByProfileId = latencyByProfileId + targets.associate { it.id to AiProviderLatencyState.Testing }
        batchTestJob?.cancel()
        batchTestJob = scope.launch {
            try {
                val results = runBatchProfileLatencyTests(
                    targets = targets,
                    maxConcurrency = 4,
                    measure = { snap ->
                        val p = snap.profile
                        store.measureConnectionLatencyMs(
                            context = app,
                            endpoint = p.endpoint,
                            model = p.model,
                            apiKey = "",
                            provider = p.provider,
                            apiFormat = p.apiFormat,
                            customHeaders = p.customHeaders,
                            profileId = snap.id,
                        )
                    },
                    onItemFinished = { id, state ->
                        latencyByProfileId = latencyByProfileId + (id to state)
                        batchTestDone += 1
                    },
                )
                val successes = results.mapNotNull { (snap, st) ->
                    (st as? AiProviderLatencyState.Success)?.let { snap to it.latencyMs }
                }
                val fastest = successes.minByOrNull { it.second }
                feedback = if (fastest != null) {
                    AssistantFormFeedback(
                        messageRes = 0,
                        isSuccess = true,
                        rawMessage = "批量测速完成：${successes.size}/${targets.size} 可用，最快「${fastest.first.displayName}」（${fastest.second} ms）",
                    )
                } else {
                    AssistantFormFeedback(
                        messageRes = 0,
                        isSuccess = false,
                        rawMessage = "批量测速完成：0/${targets.size} 可用，请检查网络或密钥配置。",
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } finally {
                batchTesting = false
                batchTestJob = null
            }
        }
    }

    fun quickSwitch(snap: AiProviderProfileSnapshot) {
        saving = true
        feedback = null
        scope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    store.switchActiveProfile(app, snap.id)
                }
                loadProfile(snap.profile.copy(model = updated.model))
                feedback = AssistantFormFeedback(
                    messageRes = 0,
                    isSuccess = true,
                    rawMessage = "已切换全局默认配置为 ${snap.displayName}（${updated.model}）",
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
    }

    fun testSingleProfile(snap: AiProviderProfileSnapshot) {
        val p = snap.profile
        latencyByProfileId = latencyByProfileId + (snap.id to AiProviderLatencyState.Testing)
        scope.launch {
            try {
                val latencyMs = store.measureConnectionLatencyMs(
                    context = app,
                    endpoint = p.endpoint,
                    model = p.model,
                    apiKey = "",
                    provider = p.provider,
                    apiFormat = p.apiFormat,
                    customHeaders = p.customHeaders,
                    profileId = snap.id,
                )
                latencyByProfileId = latencyByProfileId + (snap.id to AiProviderLatencyState.Success(latencyMs))
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                latencyByProfileId = latencyByProfileId + (snap.id to AiProviderLatencyState.Failed(assistantErrorMessageRes(error)))
            }
        }
    }

    fun moveProfile(snap: AiProviderProfileSnapshot, delta: Int) {
        scope.launch {
            try {
                store.moveProfileOrder(app, snap.id, delta)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                Unit
            }
        }
    }

    fun duplicateProfile(snap: AiProviderProfileSnapshot) {
        saving = true
        feedback = null
        scope.launch {
            try {
                val copy = withContext(Dispatchers.IO) {
                    store.duplicateProfile(app, snap.id)
                }
                loadProfile(copy)
                feedback = AssistantFormFeedback(
                    messageRes = 0,
                    isSuccess = true,
                    rawMessage = "已复制为新配置「${copy.name}」，可自由修改后保存。",
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                feedback = AssistantFormFeedback(R.string.settings_ai_assistant_save_error, isSuccess = false)
            } finally {
                saving = false
            }
        }
    }

    fun bindScene(scene: AiSceneId, targetProfileId: String?) {
        saving = true
        feedback = null
        scope.launch {
            try {
                val resolved = withContext(Dispatchers.IO) {
                    store.saveSceneProfileBinding(app, scene, targetProfileId)
                }
                val label = if (targetProfileId == null) {
                    "「${scene.displayName}」已恢复跟随全局默认档案"
                } else {
                    val name = resolved.profileName.ifBlank { resolved.provider.displayName(context) }
                    "「${scene.displayName}」已独立绑定至 $name（${resolved.model}）"
                }
                feedback = AssistantFormFeedback(0, true, rawMessage = label)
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
    }

    fun fetchModels() {
        val targetEndpoint = endpoint.trim()
        val key = apiKey.trim()
        val headers = parseCustomHeadersText(customHeadersText)
        fetchingModels = true
        feedback = null
        scope.launch {
            try {
                val list = store.fetchModels(
                    context = app,
                    endpoint = targetEndpoint,
                    apiKey = key,
                    provider = provider,
                    apiFormat = apiFormat,
                    customHeaders = headers,
                    profileId = editingProfileId,
                )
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
                        rawMessage = "已获取 ${list.size} 个模型（$sampleIds$moreSuffix）",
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
    }

    fun testEditorConnection() {
        val targetEndpoint = endpoint.trim()
        val targetModel = model.trim()
        val key = apiKey.trim()
        val headers = parseCustomHeadersText(customHeadersText)
        testing = true
        feedback = null
        latencyByProfileId = latencyByProfileId + (editingProfileId to AiProviderLatencyState.Testing)
        scope.launch {
            try {
                val latencyMs = store.measureConnectionLatencyMs(
                    context = app,
                    endpoint = targetEndpoint,
                    model = targetModel,
                    apiKey = key,
                    provider = provider,
                    apiFormat = apiFormat,
                    customHeaders = headers,
                    profileId = editingProfileId,
                )
                latencyByProfileId = latencyByProfileId + (editingProfileId to AiProviderLatencyState.Success(latencyMs))
                feedback = AssistantFormFeedback(
                    messageRes = 0,
                    isSuccess = true,
                    rawMessage = "连接成功（${apiFormat.shortLabel} · 延迟 ${latencyMs} ms）",
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                val errRes = assistantErrorMessageRes(error)
                latencyByProfileId = latencyByProfileId + (editingProfileId to AiProviderLatencyState.Failed(errRes))
                feedback = AssistantFormFeedback(errRes, isSuccess = false)
            } finally {
                testing = false
            }
        }
    }

    fun saveEditorProfile(asNew: Boolean, onSaved: () -> Unit = {}) {
        val draft = buildDraftProfile(forceNewId = asNew)
        val key = apiKey.trim()
        saving = true
        feedback = null
        scope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    store.saveProfile(app, draft, key, activate = true)
                }
                editingProfileId = updated.activeProfileId.ifBlank { draft.id }
                endpoint = updated.endpoint
                model = updated.model
                savedModels = updated.savedModels
                apiKey = ""
                showApiKey = false
                feedback = if (asNew) {
                    AssistantFormFeedback(0, true, rawMessage = "已另存为独立新配置「${draft.name}」并启用。")
                } else {
                    AssistantFormFeedback(R.string.settings_ai_assistant_saved, isSuccess = true)
                }
                onSaved()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                val res = (error as? AssistantConfigException)?.let { assistantConfigErrorMessageRes(it.kind) }
                    ?: R.string.settings_ai_assistant_save_error
                feedback = AssistantFormFeedback(res, isSuccess = false, rawMessage = (error as? IllegalArgumentException)?.message)
            } finally {
                saving = false
            }
        }
    }

    fun confirmImportBatch(selected: List<AiImportedProfileCandidate>, activateFirst: Boolean) {
        pendingImportBatch = null
        saving = true
        feedback = null
        scope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    store.importProfilesBatch(app, selected, activateFirst)
                }
                if (activateFirst) {
                    val first = selected.first()
                    loadProfile(
                        AiProviderProfile(
                            id = updated.activeProfileId,
                            name = updated.profileName.ifBlank { first.name },
                            provider = updated.provider,
                            apiFormat = updated.apiFormat,
                            endpoint = updated.endpoint,
                            fallbackEndpoints = updated.fallbackEndpoints,
                            model = updated.model,
                            savedModels = updated.savedModels,
                            customHeaders = updated.customHeaders,
                            customTemperature = updated.customTemperature,
                            topP = updated.topP,
                            maxOutputTokens = updated.maxOutputTokens,
                            timeoutSeconds = updated.timeoutSeconds,
                            extraBodyJson = updated.extraBodyJson,
                            notes = first.notes,
                        )
                    )
                }
                feedback = AssistantFormFeedback(
                    messageRes = 0,
                    isSuccess = true,
                    rawMessage = if (selected.size == 1) {
                        "已成功导入「${selected.first().name}」${if (activateFirst) "并切换启用" else ""}"
                    } else {
                        "已批量导入 ${selected.size} 项配置${if (activateFirst) "并启用第一项" else ""}"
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
    }

    fun deleteProfileConfirmed(
        target: AiProviderProfileSnapshot,
        remainingProfiles: List<AiProviderProfileSnapshot>,
    ) {
        deleteTarget = null
        saving = true
        feedback = null
        scope.launch {
            try {
                store.deleteProfile(app, target.id)
                if (editingProfileId == target.id) {
                    val nextFallback = remainingProfiles.firstOrNull { it.id != target.id }?.profile
                    if (nextFallback != null) {
                        loadProfile(nextFallback)
                    } else {
                        loadProfile(
                            AiProviderProfile(
                                id = newAiProfileId(),
                                name = "",
                                provider = AssistantProvider.CUSTOM,
                                apiFormat = AiApiFormat.OPENAI_CHAT,
                                endpoint = "",
                                model = "",
                            )
                        )
                    }
                }
                feedback = AssistantFormFeedback(0, true, rawMessage = "已删除配置「${target.displayName}」")
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                feedback = AssistantFormFeedback(R.string.settings_ai_assistant_save_error, isSuccess = false)
            } finally {
                saving = false
            }
        }
    }

    fun requestClearKey(savedActiveProfileId: String) {
        scope.launch {
            affectedScenesForClear = try {
                if (editingProfileId == savedActiveProfileId) {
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
    }

    fun clearKeyConfirmed() {
        confirmClearKey = false
        saving = true
        feedback = null
        scope.launch {
            try {
                store.clearProfileApiKey(app, editingProfileId)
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
    }

    fun updateGenerationPrefs(nextEffort: AiReasoningEffort, nextTemp: AiTemperaturePreset) {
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
    }

    fun saveCustomPrompt(nextPrompt: String) {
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
    }

    fun canSubmitEditor(editingSnapshot: AiProviderProfileSnapshot?): Boolean {
        val normalizedPreview = previewNormalizedAiEndpointForFormat(endpoint, apiFormat) ?: return false
        val isLocal = !requiresApiKeyForEndpoint(normalizedPreview)
        val slotHasKey = editingSnapshot?.hasApiKey == true
        val keepKey = slotHasKey && normalizedPreview == editingSnapshot?.profile?.endpoint
        val hasAuth = keepKey || apiKey.isNotBlank() || isLocal
        val extraOk = extraBodyJson.isBlank() || runCatching { validateExtraBodyJson(extraBodyJson) }.isSuccess
        return !busy && hasAuth && model.isNotBlank() && extraOk
    }
}
