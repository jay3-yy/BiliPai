package com.android.purebilibili.feature.settings

import android.app.Application
import com.android.purebilibili.core.ai.AiApiFormat
import com.android.purebilibili.core.ai.AiCapabilitySupport
import com.android.purebilibili.core.ai.AiConfigException
import com.android.purebilibili.core.ai.AiEndpointCapabilityCache
import com.android.purebilibili.core.ai.AiHttpError
import com.android.purebilibili.core.ai.AiImageAttachment
import com.android.purebilibili.core.ai.AiImportedProfileCandidate
import com.android.purebilibili.core.ai.AiModelConfigStore
import com.android.purebilibili.core.ai.AiModelProvider
import com.android.purebilibili.core.ai.AiProviderProfile
import com.android.purebilibili.core.ai.AiProviderProfileSnapshot
import com.android.purebilibili.core.ai.AiProviderSlotSnapshot
import com.android.purebilibili.core.ai.AiReasoningEffort
import com.android.purebilibili.core.ai.AiSceneId
import com.android.purebilibili.core.ai.AiSharedModelConfig
import com.android.purebilibili.core.ai.AiSkill
import com.android.purebilibili.core.ai.AiTaskLease
import com.android.purebilibili.core.ai.AiTaskSessionSnapshot
import com.android.purebilibili.core.ai.AiTemperaturePreset
import com.android.purebilibili.core.ai.AiTextBudget
import com.android.purebilibili.core.ai.AiTokenUsage
import com.android.purebilibili.core.ai.AiToolDescriptor
import com.android.purebilibili.core.ai.AiToolEntrySurface
import com.android.purebilibili.core.ai.AiToolGateRequest
import com.android.purebilibili.core.ai.AiToolStreamResponse
import com.android.purebilibili.core.ai.requiresApiKeyForEndpoint
import com.android.purebilibili.core.ai.sanitizeLeakedAiToolMarkup
import com.android.purebilibili.core.store.AccountSessionIdentity
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal const val SETTINGS_ASSISTANT_MAX_TOOL_ROUNDS = 5
internal const val SETTINGS_ASSISTANT_MAX_TOOL_STEPS = 24
private const val TOOL_WRAP_UP_NUDGE = "【系统提示】本轮工具调用次数已达上限，请停止调用任何工具，直接基于以上已查到的结果用自然语言给用户清晰、完整的最终回答（禁止输出任何 DSML 或工具调用标签）。"

internal data class SettingsAssistantModelConfig(
    val identity: AccountSessionIdentity,
    val endpoint: String = AssistantProvider.DEEPSEEK.endpoint,
    val model: String = AssistantProvider.DEEPSEEK.defaultModel,
    val hasApiKey: Boolean = false,
    val revision: Long = 0,
    val provider: AssistantProvider = AssistantProvider.forEndpoint(endpoint),
    val customSystemPrompt: String = "",
    val reasoningEffort: AiReasoningEffort = AiReasoningEffort.AUTO,
    val temperaturePreset: AiTemperaturePreset = AiTemperaturePreset.DEFAULT,
    val activeProfileId: String = "",
    val profileName: String = "",
    val apiFormat: AiApiFormat = AiApiFormat.OPENAI_CHAT,
    val fallbackEndpoints: List<String> = emptyList(),
    val savedModels: List<String> = emptyList(),
    val customHeaders: Map<String, String> = emptyMap(),
    val timeoutSeconds: Int? = null,
    val customTemperature: Double? = null,
    val topP: Double? = null,
    val maxOutputTokens: Int? = null,
    val extraBodyJson: String = "",
) {
    val isReady: Boolean
        get() = hasApiKey || !requiresApiKeyForEndpoint(endpoint)

    internal fun toSharedConfig(): AiSharedModelConfig = AiSharedModelConfig(
        identity = identity,
        endpoint = endpoint,
        model = model,
        hasApiKey = hasApiKey,
        revision = revision,
        provider = provider,
        customSystemPrompt = customSystemPrompt,
        reasoningEffort = reasoningEffort,
        temperaturePreset = temperaturePreset,
        activeProfileId = activeProfileId,
        profileName = profileName,
        apiFormat = apiFormat,
        fallbackEndpoints = fallbackEndpoints,
        savedModels = savedModels,
        customHeaders = customHeaders,
        timeoutSeconds = timeoutSeconds,
        customTemperature = customTemperature,
        topP = topP,
        maxOutputTokens = maxOutputTokens,
        extraBodyJson = extraBodyJson,
    )

    companion object {
        internal fun fromSharedConfig(config: AiSharedModelConfig): SettingsAssistantModelConfig =
            SettingsAssistantModelConfig(
                identity = config.identity,
                endpoint = config.endpoint,
                model = config.model,
                hasApiKey = config.hasApiKey,
                revision = config.revision,
                provider = config.provider,
                customSystemPrompt = config.customSystemPrompt,
                reasoningEffort = config.reasoningEffort,
                temperaturePreset = config.temperaturePreset,
                activeProfileId = config.activeProfileId,
                profileName = config.profileName,
                apiFormat = config.apiFormat,
                fallbackEndpoints = config.fallbackEndpoints,
                savedModels = config.savedModels,
                customHeaders = config.customHeaders,
                timeoutSeconds = config.timeoutSeconds,
                customTemperature = config.customTemperature,
                topP = config.topP,
                maxOutputTokens = config.maxOutputTokens,
                extraBodyJson = config.extraBodyJson,
            )
    }
}

/**
 * 原生多轮工具循环引擎（纯挂起逻辑，便于 JVM 单元测试与端到端复用）：
 * - 优先携带 BiliPai 原生设置工具集发起流式对话；
 * - 若端点/模型首轮返回 400/422（不支持 tools），自动写入能力缓存并无缝降级为纯文本流式回答；
 * - 工具调用全部经宿主校验、授权门禁与去重；
 * - `settings_propose_change` 只聚合为待确认的 `AssistantChangePlan`，绝不在循环内落盘。
 */
internal suspend fun runSettingsAssistantToolLoop(
    endpoint: String,
    model: String,
    initialMessages: List<JsonObject>,
    tools: List<AiToolDescriptor>,
    lease: AiTaskLease,
    currentSessionProvider: () -> AiTaskSessionSnapshot,
    isCurrent: () -> Boolean,
    handlers: NativeSettingsToolHandlers,
    privacyLocked: Boolean = false,
    provider: AiModelProvider = AiModelProvider.forEndpoint(endpoint),
    reasoningEffort: AiReasoningEffort = AiReasoningEffort.AUTO,
    temperaturePreset: AiTemperaturePreset = AiTemperaturePreset.DEFAULT,
    callModel: suspend (requestBody: JsonObject, onText: (String) -> Unit) -> AiToolStreamResponse,
    onToolActivity: (String) -> Unit = {},
    onLiveWidget: (IntelligentUiSpec) -> Unit = {},
    onFinalTextStream: (String) -> Unit = {},
): AssistantResponse {
    val messages = initialMessages.toMutableList()
    val seenCallIds = linkedSetOf<String>()
    val proposedByProfile = linkedMapOf<String, LinkedHashMap<String, AssistantSettingChangeItem>>()
    val explicitPlansByName = linkedMapOf<String, AssistantChangePlan>()
    val proposedOrgByKey = linkedMapOf<String, PersonalOrganizationItem>()
    var pendingPersonalRequest: PendingPersonalContextAuthRequest? = null
    val liveWidgets = mutableListOf<IntelligentUiSpec>()
    val discoveredSettingIds = linkedSetOf<String>()
    val loadedSkills = linkedSetOf<String>()
    val activities = mutableListOf<String>()
    val reasoningParts = mutableListOf<String>()
    var totalStepsUsed = 0
    var usedNativeTools = false
    var totalUsage: AiTokenUsage? = null

    val cachedProfile = AiEndpointCapabilityCache.get(endpoint, model)
    var effectiveEffort = if (cachedProfile.supportsReasoningParam == AiCapabilitySupport.UNSUPPORTED) {
        AiReasoningEffort.AUTO
    } else {
        reasoningEffort
    }
    val enableTools = tools.isNotEmpty() && cachedProfile.supportsTools != AiCapabilitySupport.UNSUPPORTED

    if (!enableTools) {
        if (!isCurrent()) throw CancellationException("Session invalidated")
        val plainBody = assistantToolRequestBody(
            model = model,
            messages = messages,
            tools = emptyList(),
            stream = true,
            reasoningEffort = effectiveEffort,
            temperaturePreset = temperaturePreset,
            provider = provider,
            endpoint = endpoint,
        )
        var streamedPlain = false
        val resp = try {
            callModel(plainBody) { partial ->
                if (partial.isNotEmpty()) streamedPlain = true
                onFinalTextStream(partial)
            }
        } catch (http: AiHttpError) {
            if (!streamedPlain && effectiveEffort != AiReasoningEffort.AUTO && (http.code == 400 || http.code == 422)) {
                AiEndpointCapabilityCache.recordReasoningParamSupport(endpoint, model, AiCapabilitySupport.UNSUPPORTED)
                effectiveEffort = AiReasoningEffort.AUTO
                if (!isCurrent()) throw CancellationException("Session invalidated")
                val retryPlain = assistantToolRequestBody(
                    model = model,
                    messages = messages,
                    tools = emptyList(),
                    stream = true,
                    reasoningEffort = AiReasoningEffort.AUTO,
                    temperaturePreset = temperaturePreset,
                    provider = provider,
                    endpoint = endpoint,
                )
                callModel(retryPlain, onFinalTextStream)
            } else {
                throw http
            }
        }
        return AssistantResponse(
            answer = resp.text,
            truncated = resp.truncated,
            reasoning = resp.reasoning,
            usedNativeTools = false,
            usage = resp.usage,
        )
    }

    var latestResponse: AiToolStreamResponse? = null
    for (round in 0 until SETTINGS_ASSISTANT_MAX_TOOL_ROUNDS) {
        if (!isCurrent()) throw CancellationException("Session invalidated")
        val body = assistantToolRequestBody(
            model = model,
            messages = messages,
            tools = tools,
            stream = true,
            reasoningEffort = effectiveEffort,
            temperaturePreset = temperaturePreset,
            provider = provider,
            endpoint = endpoint,
        )
        var streamedAnyText = false
        val response = try {
            callModel(body) { partial ->
                if (partial.isNotEmpty()) streamedAnyText = true
                onFinalTextStream(partial)
            }
        } catch (http: AiHttpError) {
            if (round == 0 && !streamedAnyText && (http.code == 400 || http.code == 422)) {
                // 先尝试回退思考强度参数（保留原生工具）；若仍 400/422 再回退工具定义
                if (effectiveEffort != AiReasoningEffort.AUTO) {
                    AiEndpointCapabilityCache.recordReasoningParamSupport(endpoint, model, AiCapabilitySupport.UNSUPPORTED)
                    effectiveEffort = AiReasoningEffort.AUTO
                    if (!isCurrent()) throw CancellationException("Session invalidated")
                    val retryWithTools = assistantToolRequestBody(
                        model = model,
                        messages = messages,
                        tools = tools,
                        stream = true,
                        reasoningEffort = AiReasoningEffort.AUTO,
                        temperaturePreset = temperaturePreset,
                        provider = provider,
                        endpoint = endpoint,
                    )
                    try {
                        callModel(retryWithTools) { partial ->
                            if (partial.isNotEmpty()) streamedAnyText = true
                            onFinalTextStream(partial)
                        }
                    } catch (http2: AiHttpError) {
                        if (!streamedAnyText && (http2.code == 400 || http2.code == 422)) {
                            AiEndpointCapabilityCache.recordToolsSupport(endpoint, model, AiCapabilitySupport.UNSUPPORTED)
                            if (!isCurrent()) throw CancellationException("Session invalidated")
                            val fallbackBody = assistantToolRequestBody(
                                model = model,
                                messages = messages,
                                tools = emptyList(),
                                stream = true,
                                reasoningEffort = AiReasoningEffort.AUTO,
                                temperaturePreset = temperaturePreset,
                                provider = provider,
                                endpoint = endpoint,
                            )
                            val fallbackResp = callModel(fallbackBody, onFinalTextStream)
                            return AssistantResponse(
                                answer = fallbackResp.text,
                                truncated = fallbackResp.truncated,
                                reasoning = fallbackResp.reasoning,
                                usedNativeTools = false,
                                usage = fallbackResp.usage,
                            )
                        }
                        throw http2
                    }
                } else {
                    AiEndpointCapabilityCache.recordToolsSupport(endpoint, model, AiCapabilitySupport.UNSUPPORTED)
                    if (!isCurrent()) throw CancellationException("Session invalidated")
                    val fallbackBody = assistantToolRequestBody(
                        model = model,
                        messages = messages,
                        tools = emptyList(),
                        stream = true,
                        reasoningEffort = AiReasoningEffort.AUTO,
                        temperaturePreset = temperaturePreset,
                        provider = provider,
                        endpoint = endpoint,
                    )
                    val fallbackResp = callModel(fallbackBody, onFinalTextStream)
                    return AssistantResponse(
                        answer = fallbackResp.text,
                        truncated = fallbackResp.truncated,
                        reasoning = fallbackResp.reasoning,
                        usedNativeTools = false,
                        usage = fallbackResp.usage,
                    )
                }
            } else {
                throw http
            }
        }
        latestResponse = response
        response.usage?.let { roundUsage ->
            totalUsage = totalUsage?.let { it + roundUsage } ?: roundUsage
        }
        if (response.reasoning.isNotBlank()) reasoningParts += response.reasoning

        if (response.toolCalls.isEmpty()) {
            val cleanedAnswer = sanitizeLeakedAiToolMarkup(response.text, isStreaming = false)
            if (cleanedAnswer.isNotBlank() || !response.leakedToolMarkup) {
                return buildFinalAssistantResponse(
                    answer = cleanedAnswer.ifBlank {
                        fallbackAnswerIfStructuredPresent(
                            hasProposedPlans = proposedByProfile.isNotEmpty() || explicitPlansByName.isNotEmpty(),
                            proposedOrgByKey = proposedOrgByKey,
                            liveWidgets = liveWidgets,
                            pendingPersonalRequest = pendingPersonalRequest,
                        )
                    },
                    truncated = response.truncated,
                    reasoning = reasoningParts.joinToString("\n\n"),
                    proposedByProfile = proposedByProfile,
                    explicitPlansByName = explicitPlansByName,
                    proposedOrgByKey = proposedOrgByKey,
                    pendingPersonalContextRequest = pendingPersonalRequest,
                    liveWidgets = liveWidgets,
                    discoveredSettingIds = discoveredSettingIds,
                    loadedSkills = loadedSkills,
                    activities = activities,
                    usedNativeTools = usedNativeTools,
                    usage = totalUsage,
                )
            }
            // 模型把原始工具标签（如 DSML）当正文输出且无有效文本时，立刻转入收尾无工具总结
            break
        }

        AiEndpointCapabilityCache.recordToolsSupport(endpoint, model, AiCapabilitySupport.SUPPORTED)
        usedNativeTools = true

        if (!isCurrent()) throw CancellationException("Session invalidated")
        onToolActivity("正在调用 BiliPai 原生能力…")

        val outcomes = executeNativeSettingsAssistantToolCalls(
            response = response,
            previouslySeenCallIds = seenCallIds,
            stepsAlreadyUsed = totalStepsUsed,
            baseGateRequest = { toolId, stepIdx ->
                AiToolGateRequest(
                    toolInternalId = toolId,
                    surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
                    callerAuthorized = isCurrent(),
                    privacyLocked = privacyLocked,
                    stepsUsedInTask = stepIdx,
                    maxStepsInTask = SETTINGS_ASSISTANT_MAX_TOOL_STEPS,
                    lease = lease,
                    currentSession = currentSessionProvider(),
                )
            },
            handlers = handlers,
        )

        messages += buildAssistantToolCallMessage(
            assistantText = response.text,
            toolCalls = response.toolCalls,
            reasoningContent = response.reasoning,
        )
        for (outcome in outcomes) {
            if (outcome.callId.isNotBlank()) seenCallIds += outcome.callId
            if (outcome.executed) totalStepsUsed += 1
            outcome.proposedChange?.let { change ->
                val profileKey = outcome.proposedProfileName.trim()
                if (profileKey in proposedByProfile || proposedByProfile.size < MAX_ASSISTANT_PROPOSED_PLANS) {
                    proposedByProfile.getOrPut(profileKey) { linkedMapOf() }[change.settingId] = change
                }
            }
            for (plan in outcome.proposedPlans) {
                val key = plan.title.ifBlank { plan.planId }
                if (key in explicitPlansByName || explicitPlansByName.size < MAX_ASSISTANT_PROPOSED_PLANS) {
                    explicitPlansByName[key] = plan
                }
            }
            outcome.personalContextRequest?.let { req ->
                if (pendingPersonalRequest == null) {
                    pendingPersonalRequest = req
                }
            }
            outcome.proposedOrganizationItem?.let { orgItem ->
                if (proposedOrgByKey.size < MAX_PERSONAL_ORG_ITEMS_PER_PLAN || orgItem.itemKey in proposedOrgByKey) {
                    proposedOrgByKey[orgItem.itemKey] = orgItem
                }
            }
            outcome.liveWidget?.let { widget ->
                if (liveWidgets.size < 4) {
                    liveWidgets += widget
                    onLiveWidget(widget)
                }
            }
            outcome.loadedSkillName?.let { loadedSkills += it }
            discoveredSettingIds += outcome.discoveredSettingIds
            if (outcome.activitySummary.isNotBlank()) {
                activities += outcome.activitySummary
                onToolActivity(outcome.activitySummary)
            }
            if (outcome.callId.isNotBlank()) {
                messages += buildAssistantToolResultMessage(
                    callId = outcome.callId,
                    adapterName = outcome.adapterName,
                    content = outcome.contentForModel,
                )
            }
        }
    }

    if (!isCurrent()) throw CancellationException("Session invalidated")
    messages += buildJsonObject {
        put("role", "user")
        put("content", TOOL_WRAP_UP_NUDGE)
    }
    // 收尾轮优先保留 tools 定义并设 tool_choice="none"（避免 DeepSeek 等模型在缺少 tools 时把 DSML 原样吐成正文）；
    // 若端点拒绝 tool_choice="none"（400/422），自动降级为无 tools 纯文本总结。
    var wrapUpStreamed = false
    val wrapUpWithToolChoiceNone = assistantToolRequestBody(
        model = model,
        messages = messages,
        tools = tools,
        stream = true,
        reasoningEffort = effectiveEffort,
        temperaturePreset = temperaturePreset,
        provider = provider,
        endpoint = endpoint,
        toolChoice = "none",
    )
    var finalResp = try {
        callModel(wrapUpWithToolChoiceNone) { partial ->
            if (partial.isNotEmpty()) wrapUpStreamed = true
            onFinalTextStream(partial)
        }
    } catch (http: AiHttpError) {
        if (!wrapUpStreamed && (http.code == 400 || http.code == 422)) {
            if (!isCurrent()) throw CancellationException("Session invalidated")
            val plainWrapUp = assistantToolRequestBody(
                model = model,
                messages = messages,
                tools = emptyList(),
                stream = true,
                reasoningEffort = effectiveEffort,
                temperaturePreset = temperaturePreset,
                provider = provider,
                endpoint = endpoint,
            )
            callModel(plainWrapUp, onFinalTextStream)
        } else {
            throw http
        }
    }
    if (finalResp.reasoning.isNotBlank()) reasoningParts += finalResp.reasoning
    var cleanedFinal = sanitizeLeakedAiToolMarkup(finalResp.text, isStreaming = false)
    if (cleanedFinal.isBlank() && (finalResp.leakedToolMarkup || finalResp.toolCalls.isNotEmpty())) {
        // 个别模型忽略 tool_choice="none" 仍输出 DSML/tool_calls 时，做一次无 tools 纯文本兜底
        if (!isCurrent()) throw CancellationException("Session invalidated")
        val plainRetry = assistantToolRequestBody(
            model = model,
            messages = messages,
            tools = emptyList(),
            stream = true,
            reasoningEffort = AiReasoningEffort.AUTO,
            temperaturePreset = temperaturePreset,
            provider = provider,
            endpoint = endpoint,
        )
        finalResp = callModel(plainRetry, onFinalTextStream)
        if (finalResp.reasoning.isNotBlank()) reasoningParts += finalResp.reasoning
        cleanedFinal = sanitizeLeakedAiToolMarkup(finalResp.text, isStreaming = false)
    }
    val fallbackText = sanitizeLeakedAiToolMarkup(latestResponse?.text.orEmpty(), isStreaming = false)
        .ifBlank {
            fallbackAnswerIfStructuredPresent(
                hasProposedPlans = proposedByProfile.isNotEmpty() || explicitPlansByName.isNotEmpty(),
                proposedOrgByKey = proposedOrgByKey,
                liveWidgets = liveWidgets,
                pendingPersonalRequest = pendingPersonalRequest,
            )
        }
    finalResp.usage?.let { roundUsage ->
        totalUsage = totalUsage?.let { it + roundUsage } ?: roundUsage
    }
    return buildFinalAssistantResponse(
        answer = cleanedFinal.ifBlank { fallbackText },
        truncated = finalResp.truncated,
        reasoning = reasoningParts.joinToString("\n\n"),
        proposedByProfile = proposedByProfile,
        explicitPlansByName = explicitPlansByName,
        proposedOrgByKey = proposedOrgByKey,
        pendingPersonalContextRequest = pendingPersonalRequest,
        liveWidgets = liveWidgets,
        discoveredSettingIds = discoveredSettingIds,
        loadedSkills = loadedSkills,
        activities = activities,
        usedNativeTools = usedNativeTools,
        usage = totalUsage,
    )
}

private fun fallbackAnswerIfStructuredPresent(
    hasProposedPlans: Boolean,
    proposedOrgByKey: Map<String, PersonalOrganizationItem>,
    liveWidgets: List<IntelligentUiSpec>,
    pendingPersonalRequest: PendingPersonalContextAuthRequest?,
): String = when {
    hasProposedPlans -> "已为你整理好设置配置方案，请在下方查看并确认应用。"
    proposedOrgByKey.isNotEmpty() -> "已为你整理好 B 站收藏/关注分组方案，请在下方查看并确认执行。"
    liveWidgets.isNotEmpty() -> "已为你整理好当前信息，请查看下方卡片。"
    pendingPersonalRequest != null -> "请在下方授权卡片中选择要附带的个人数据粒度并确认。"
    else -> ""
}

private fun buildFinalAssistantResponse(
    answer: String,
    truncated: Boolean,
    reasoning: String,
    proposedByProfile: Map<String, Map<String, AssistantSettingChangeItem>>,
    explicitPlansByName: Map<String, AssistantChangePlan> = emptyMap(),
    proposedOrgByKey: Map<String, PersonalOrganizationItem> = emptyMap(),
    pendingPersonalContextRequest: PendingPersonalContextAuthRequest? = null,
    liveWidgets: List<IntelligentUiSpec>,
    discoveredSettingIds: Set<String>,
    loadedSkills: Set<String>,
    activities: List<String>,
    usedNativeTools: Boolean,
    usage: AiTokenUsage? = null,
): AssistantResponse {
    val mergedPlans = linkedMapOf<String, AssistantChangePlan>()
    for ((key, plan) in explicitPlansByName) {
        if (plan.items.isNotEmpty() && mergedPlans.size < MAX_ASSISTANT_PROPOSED_PLANS) {
            mergedPlans[key] = plan
        }
    }
    for ((profileName, itemsMap) in proposedByProfile) {
        val items = itemsMap.values.toList()
        if (items.isEmpty()) continue
        if (profileName in mergedPlans) {
            val existing = mergedPlans.getValue(profileName)
            val combined = linkedMapOf<String, AssistantSettingChangeItem>()
            existing.items.forEach { combined[it.settingId] = it }
            items.forEach { combined[it.settingId] = it }
            mergedPlans[profileName] = existing.copy(items = combined.values.toList())
        } else if (mergedPlans.size < MAX_ASSISTANT_PROPOSED_PLANS) {
            mergedPlans[profileName] = AssistantChangePlan(
                planId = UUID.randomUUID().toString(),
                items = items,
                summary = if (items.size == 1) {
                    "修改「${items.first().title}」"
                } else {
                    "批量调整 ${items.size} 项 BiliPai 设置"
                },
                title = profileName,
            )
        }
    }
    val plans = mergedPlans.values.toList()
    val primaryPlan = plans.firstOrNull()
    val orgItems = proposedOrgByKey.values.toList()
    val orgPlan = if (orgItems.isNotEmpty()) {
        PersonalOrganizationPlan(
            planId = UUID.randomUUID().toString(),
            items = orgItems,
            summary = if (orgItems.size == 1) {
                "${orgItems.first().kind.title}：${orgItems.first().targetLabel}"
            } else {
                "整理 ${orgItems.size} 项 B 站收藏/关注分组"
            },
        )
    } else {
        null
    }
    return AssistantResponse(
        answer = answer,
        truncated = truncated,
        reasoning = reasoning,
        proposedPlan = primaryPlan,
        proposedPlans = plans,
        pendingPersonalContextRequest = pendingPersonalContextRequest,
        proposedOrganizationPlan = orgPlan,
        liveWidgets = liveWidgets,
        discoveredSettingIds = discoveredSettingIds.toList(),
        toolActivities = activities.toList(),
        loadedSkills = loadedSkills.toList(),
        usedNativeTools = usedNativeTools,
        usage = usage,
    )
}

internal class SettingsAssistantStore(private val identity: AccountSessionIdentity) {
    private val shared = AiModelConfigStore(identity)

    companion object {
        fun configFlow(context: Application): Flow<SettingsAssistantModelConfig> =
            AiModelConfigStore.configFlow(context).map(SettingsAssistantModelConfig::fromSharedConfig)

        fun slotsFlow(
            context: Application,
        ): Flow<Pair<SettingsAssistantModelConfig, Map<AiModelProvider, AiProviderSlotSnapshot>>> =
            AiModelConfigStore.slotsFlow(context).map { (active, slots) ->
                SettingsAssistantModelConfig.fromSharedConfig(active) to slots
            }

        fun profilesFlow(
            context: Application,
        ): Flow<Pair<SettingsAssistantModelConfig, List<AiProviderProfileSnapshot>>> =
            AiModelConfigStore.profilesFlow(context).map { (active, profiles) ->
                SettingsAssistantModelConfig.fromSharedConfig(active) to profiles
            }

        fun profilesWithBindingsFlow(
            context: Application,
            scene: AiSceneId? = null,
        ): Flow<Triple<SettingsAssistantModelConfig, List<AiProviderProfileSnapshot>, Map<AiSceneId, String>>> =
            AiModelConfigStore.profilesWithBindingsFlow(context, scene).map { (active, profiles, bindings) ->
                Triple(SettingsAssistantModelConfig.fromSharedConfig(active), profiles, bindings)
            }
    }

    suspend fun saveSceneProfileBinding(
        context: Application,
        scene: AiSceneId,
        profileId: String?,
    ): SettingsAssistantModelConfig = try {
        SettingsAssistantModelConfig.fromSharedConfig(
            shared.saveSceneProfileBinding(context, scene, profileId)
        )
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun switchActiveProfileForScene(
        context: Application,
        scene: AiSceneId,
        profileId: String,
    ): SettingsAssistantModelConfig = try {
        SettingsAssistantModelConfig.fromSharedConfig(
            shared.switchActiveProfileForScene(context, scene, profileId)
        )
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun switchActiveModelForScene(
        context: Application,
        scene: AiSceneId,
        model: String,
    ): SettingsAssistantModelConfig = try {
        SettingsAssistantModelConfig.fromSharedConfig(
            shared.switchActiveModelForScene(context, scene, model)
        )
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun moveProfileOrder(
        context: Application,
        profileId: String,
        delta: Int,
    ): List<AiProviderProfile> = shared.moveProfileOrder(context, profileId, delta)

    suspend fun saveProfile(
        context: Application,
        profile: AiProviderProfile,
        apiKey: String,
        activate: Boolean = true,
    ): SettingsAssistantModelConfig = try {
        SettingsAssistantModelConfig.fromSharedConfig(
            shared.saveProfile(context, profile, apiKey, activate)
        )
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun importProfilesBatch(
        context: Application,
        candidates: List<AiImportedProfileCandidate>,
        activateFirst: Boolean = true,
    ): SettingsAssistantModelConfig = try {
        SettingsAssistantModelConfig.fromSharedConfig(
            shared.importProfilesBatch(context, candidates, activateFirst)
        )
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun switchActiveProfile(
        context: Application,
        profileId: String,
    ): SettingsAssistantModelConfig = try {
        SettingsAssistantModelConfig.fromSharedConfig(
            shared.switchActiveProfile(context, profileId)
        )
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun duplicateProfile(
        context: Application,
        profileId: String,
    ): AiProviderProfile = try {
        shared.duplicateProfile(context, profileId)
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun deleteProfile(
        context: Application,
        profileId: String,
    ): SettingsAssistantModelConfig =
        SettingsAssistantModelConfig.fromSharedConfig(shared.deleteProfile(context, profileId))

    suspend fun clearProfileApiKey(
        context: Application,
        profileId: String,
    ): SettingsAssistantModelConfig =
        SettingsAssistantModelConfig.fromSharedConfig(shared.clearProfileApiKey(context, profileId))

    suspend fun readProfileApiKeyForExport(
        context: Application,
        profileId: String,
    ): String = shared.readProfileApiKeyForExport(context, profileId)

    suspend fun save(
        context: Application,
        endpoint: String,
        model: String,
        apiKey: String,
    ): SettingsAssistantModelConfig = try {
        SettingsAssistantModelConfig.fromSharedConfig(
            shared.save(context, endpoint, model, apiKey)
        )
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun saveForProvider(
        context: Application,
        provider: AssistantProvider,
        endpoint: String,
        model: String,
        apiKey: String,
        activate: Boolean = true,
    ): SettingsAssistantModelConfig = try {
        SettingsAssistantModelConfig.fromSharedConfig(
            shared.saveForProvider(context, provider, endpoint, model, apiKey, activate)
        )
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun switchActiveProvider(
        context: Application,
        provider: AssistantProvider,
    ): SettingsAssistantModelConfig = try {
        SettingsAssistantModelConfig.fromSharedConfig(
            shared.switchActiveProvider(context, provider)
        )
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun switchActiveModel(
        context: Application,
        model: String,
    ): SettingsAssistantModelConfig = try {
        SettingsAssistantModelConfig.fromSharedConfig(
            shared.switchActiveModel(context, model)
        )
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun listAffectedScenesForKeyClear(context: Application): List<AiSceneId> =
        shared.listAffectedScenesForKeyClear(context)

    suspend fun saveCustomSystemPrompt(
        context: Application,
        prompt: String,
    ): SettingsAssistantModelConfig =
        SettingsAssistantModelConfig.fromSharedConfig(shared.saveCustomSystemPrompt(context, prompt))

    suspend fun saveGenerationPrefs(
        context: Application,
        reasoningEffort: AiReasoningEffort,
        temperaturePreset: AiTemperaturePreset,
    ): SettingsAssistantModelConfig =
        SettingsAssistantModelConfig.fromSharedConfig(
            shared.saveGenerationPrefs(context, reasoningEffort, temperaturePreset)
        )

    suspend fun clearApiKey(
        context: Application,
        provider: AssistantProvider? = null,
    ): SettingsAssistantModelConfig =
        SettingsAssistantModelConfig.fromSharedConfig(shared.clearApiKey(context, provider))

    suspend fun fetchModels(
        context: Application,
        endpoint: String,
        apiKey: String,
        provider: AssistantProvider? = null,
        apiFormat: AiApiFormat = AiApiFormat.OPENAI_CHAT,
        customHeaders: Map<String, String> = emptyMap(),
        profileId: String? = null,
    ): List<String> = try {
        shared.fetchModels(context, endpoint, apiKey, provider, apiFormat, customHeaders, profileId)
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun testConnection(
        context: Application,
        endpoint: String,
        model: String,
        apiKey: String,
        provider: AssistantProvider? = null,
        apiFormat: AiApiFormat = AiApiFormat.OPENAI_CHAT,
        customHeaders: Map<String, String> = emptyMap(),
        profileId: String? = null,
    ): Unit = try {
        shared.testConnection(context, endpoint, model, apiKey, provider, apiFormat, customHeaders, profileId)
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun measureConnectionLatencyMs(
        context: Application,
        endpoint: String,
        model: String,
        apiKey: String,
        provider: AssistantProvider? = null,
        apiFormat: AiApiFormat = AiApiFormat.OPENAI_CHAT,
        customHeaders: Map<String, String> = emptyMap(),
        profileId: String? = null,
    ): Long = try {
        shared.measureConnectionLatencyMs(context, endpoint, model, apiKey, provider, apiFormat, customHeaders, profileId)
    } catch (error: AiConfigException) {
        throw error.toAssistantConfigException()
    }

    suspend fun ask(
        context: Application,
        config: SettingsAssistantModelConfig,
        question: String,
        history: List<AssistantTurn>,
        entries: List<SettingsAssistantContextEntry>,
        pluginSummary: String = "",
        personalContextBlock: String = "",
        availableSkills: List<AiSkill> = emptyList(),
        pinnedSkill: AiSkill? = null,
        attachments: List<AiImageAttachment> = emptyList(),
        allowProposeChanges: Boolean = true,
        privacyLocked: Boolean = false,
        lease: AiTaskLease,
        currentSessionProvider: () -> AiTaskSessionSnapshot,
        handlers: NativeSettingsToolHandlers,
        current: () -> Boolean,
        onReasoning: () -> Unit,
        onReasoningText: (String) -> Unit = {},
        onToolActivity: (String) -> Unit,
        onLiveWidget: (IntelligentUiSpec) -> Unit = {},
        onText: (String) -> Unit,
    ): AssistantResponse {
        require(!containsAssistantSecret(question, history, entries, pluginSummary, personalContextBlock))
        val initialMessages = buildInitialAssistantMessages(
            question = question,
            history = history,
            entries = entries,
            pluginSummary = pluginSummary,
            personalContextBlock = personalContextBlock,
            customSystemPrompt = config.customSystemPrompt,
            availableSkills = availableSkills,
            pinnedSkill = pinnedSkill,
            attachments = attachments,
        )
        val activeTools = if (allowProposeChanges) {
            BiliPaiHostAiTools.settingsAssistantTools
        } else {
            BiliPaiHostAiTools.settingsAssistantTools.filterNot {
                it.internalId == SETTINGS_PROPOSE_CHANGE_TOOL_INTERNAL_ID
            }
        }
        return try {
            var committedReasoning = ""
            runSettingsAssistantToolLoop(
                endpoint = config.endpoint,
                model = config.model,
                initialMessages = initialMessages,
                tools = activeTools,
                lease = lease,
                currentSessionProvider = currentSessionProvider,
                isCurrent = current,
                handlers = handlers,
                privacyLocked = privacyLocked,
                provider = config.provider,
                reasoningEffort = config.reasoningEffort,
                temperaturePreset = config.temperaturePreset,
                callModel = { requestBody, textCallback ->
                    val roundResp = shared.streamRawRequestWithTools(
                        context = context,
                        config = config.toSharedConfig(),
                        requestBody = requestBody,
                        scene = AiSceneId.SETTINGS_ASSISTANT,
                        budget = AiTextBudget(),
                        current = current,
                        onReasoning = onReasoning,
                        onReasoningText = { partial ->
                            val combined = if (committedReasoning.isEmpty()) partial else "$committedReasoning\n\n$partial"
                            onReasoningText(combined)
                        },
                        onText = textCallback,
                    )
                    if (roundResp.reasoning.isNotBlank()) {
                        committedReasoning = if (committedReasoning.isEmpty()) {
                            roundResp.reasoning
                        } else {
                            "$committedReasoning\n\n${roundResp.reasoning}"
                        }
                        onReasoningText(committedReasoning)
                    }
                    roundResp
                },
                onToolActivity = onToolActivity,
                onLiveWidget = onLiveWidget,
                onFinalTextStream = onText,
            )
        } catch (error: AiConfigException) {
            throw error.toAssistantConfigException()
        }
    }
}
