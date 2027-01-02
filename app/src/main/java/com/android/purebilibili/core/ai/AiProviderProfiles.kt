package com.android.purebilibili.core.ai

import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * 自由命名的 AI 服务商配置档案（参考 CC Switch / Magpie 多配置槽架构）：
 * - 支持无限新建、重命名、复制、删除与一键切换，不再受限于固定枚举槽位；
 * - API Key 绝不序列化到此结构中，统一通过 `SessionStorageCipher` 独立加密落盘；
 * - 支持多协议（OpenAI Chat / Responses / Anthropic / Gemini）、备用故障转移地址、
 *   自定义请求头、已保存模型清单以及自定义 Temperature / Top-P / Max Output / Extra Body JSON。
 */
@Serializable
internal data class AiProviderProfile(
    val id: String = newAiProfileId(),
    val name: String = "",
    val provider: AiModelProvider = AiModelProvider.CUSTOM,
    val apiFormat: AiApiFormat = AiApiFormat.OPENAI_CHAT,
    val endpoint: String = "",
    val fallbackEndpoints: List<String> = emptyList(),
    val model: String = "",
    val savedModels: List<String> = emptyList(),
    val customHeaders: Map<String, String> = emptyMap(),
    val timeoutSeconds: Int? = null,
    val customTemperature: Double? = null,
    val topP: Double? = null,
    val maxOutputTokens: Int? = null,
    val extraBodyJson: String = "",
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val allCandidateModels: List<String>
        get() = buildList {
            if (model.isNotBlank()) add(model.trim())
            savedModels.forEach { m ->
                val clean = m.trim()
                if (clean.isNotEmpty() && clean !in this) add(clean)
            }
            if (provider != AiModelProvider.CUSTOM) {
                provider.recommendedModels.forEach { m ->
                    if (m !in this) add(m)
                }
            }
        }
}

internal data class AiProviderProfileSnapshot(
    val profile: AiProviderProfile,
    val hasApiKey: Boolean,
    val isActive: Boolean,
) {
    val id: String get() = profile.id
    val displayName: String
        get() = profile.name.trim().ifBlank {
            if (profile.provider != AiModelProvider.CUSTOM) {
                profile.provider.toVendor().displayName
            } else {
                inferAiProviderSlotVendor(profile.provider, profile.endpoint, profile.model).displayName
            }
        }

    val isReady: Boolean
        get() = profile.endpoint.isNotBlank() &&
            profile.model.isNotBlank() &&
            (hasApiKey || !requiresApiKeyForEndpoint(profile.endpoint))

    val isCustomEndpoint: Boolean
        get() = profile.provider != AiModelProvider.CUSTOM &&
            profile.endpoint.isNotBlank() &&
            profile.endpoint != profile.provider.endpoint
}

internal fun newAiProfileId(): String = "prof_${UUID.randomUUID().toString().replace("-", "").take(12)}"

internal fun legacySlotProfileId(provider: AiModelProvider): String = "legacy_${provider.name.lowercase()}"

internal enum class AiPresetCategory(val label: String) {
    OFFICIAL("官方直连"),
    AGGREGATOR_CLOUD("聚合 / 云平台 / 中转"),
    LOCAL_GATEWAY("本地 / 局域网网关（免 Key）"),
}

internal data class AiProviderPresetTemplate(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val category: AiPresetCategory,
    val provider: AiModelProvider,
    val apiFormat: AiApiFormat,
    val endpoint: String,
    val defaultModel: String,
    val recommendedModels: List<String>,
    val vendorHint: AiModelVendor = provider.toVendor(),
)

internal object AiProviderPresetCatalog {
    val presets: List<AiProviderPresetTemplate> = listOf(
        // 官方直连
        AiProviderPresetTemplate(
            id = "deepseek_official",
            displayName = "DeepSeek 官方",
            subtitle = "api.deepseek.com",
            category = AiPresetCategory.OFFICIAL,
            provider = AiModelProvider.DEEPSEEK,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = AiModelProvider.DEEPSEEK.endpoint,
            defaultModel = AiModelProvider.DEEPSEEK.defaultModel,
            recommendedModels = AiModelProvider.DEEPSEEK.recommendedModels,
        ),
        AiProviderPresetTemplate(
            id = "openai_chat",
            displayName = "OpenAI (Chat Completions)",
            subtitle = "api.openai.com/v1/chat/completions",
            category = AiPresetCategory.OFFICIAL,
            provider = AiModelProvider.OPEN_AI,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = AiModelProvider.OPEN_AI.endpoint,
            defaultModel = AiModelProvider.OPEN_AI.defaultModel,
            recommendedModels = AiModelProvider.OPEN_AI.recommendedModels,
        ),
        AiProviderPresetTemplate(
            id = "openai_responses",
            displayName = "OpenAI (Responses API)",
            subtitle = "api.openai.com/v1/responses · Codex / 新一代协议",
            category = AiPresetCategory.OFFICIAL,
            provider = AiModelProvider.OPEN_AI,
            apiFormat = AiApiFormat.OPENAI_RESPONSES,
            endpoint = "https://api.openai.com/v1/responses",
            defaultModel = AiModelProvider.OPEN_AI.defaultModel,
            recommendedModels = AiModelProvider.OPEN_AI.recommendedModels,
        ),
        AiProviderPresetTemplate(
            id = "anthropic_native",
            displayName = "Claude (Anthropic 原生)",
            subtitle = "api.anthropic.com/v1/messages · 适配 Claude 中转",
            category = AiPresetCategory.OFFICIAL,
            provider = AiModelProvider.CLAUDE,
            apiFormat = AiApiFormat.ANTHROPIC_MESSAGES,
            endpoint = "https://api.anthropic.com/v1/messages",
            defaultModel = AiModelProvider.CLAUDE.defaultModel,
            recommendedModels = AiModelProvider.CLAUDE.recommendedModels,
        ),
        AiProviderPresetTemplate(
            id = "anthropic_openai_compat",
            displayName = "Claude (OpenAI 兼容)",
            subtitle = "api.anthropic.com/v1/chat/completions",
            category = AiPresetCategory.OFFICIAL,
            provider = AiModelProvider.CLAUDE,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = AiModelProvider.CLAUDE.endpoint,
            defaultModel = AiModelProvider.CLAUDE.defaultModel,
            recommendedModels = AiModelProvider.CLAUDE.recommendedModels,
        ),
        AiProviderPresetTemplate(
            id = "gemini_native",
            displayName = "Google Gemini (原生 API)",
            subtitle = "generativelanguage.googleapis.com/v1beta",
            category = AiPresetCategory.OFFICIAL,
            provider = AiModelProvider.GEMINI,
            apiFormat = AiApiFormat.GEMINI_NATIVE,
            endpoint = "https://generativelanguage.googleapis.com/v1beta",
            defaultModel = AiModelProvider.GEMINI.defaultModel,
            recommendedModels = AiModelProvider.GEMINI.recommendedModels,
        ),
        AiProviderPresetTemplate(
            id = "gemini_openai_compat",
            displayName = "Google Gemini (OpenAI 兼容)",
            subtitle = "generativelanguage.googleapis.com/v1beta/openai",
            category = AiPresetCategory.OFFICIAL,
            provider = AiModelProvider.GEMINI,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = AiModelProvider.GEMINI.endpoint,
            defaultModel = AiModelProvider.GEMINI.defaultModel,
            recommendedModels = AiModelProvider.GEMINI.recommendedModels,
        ),
        AiProviderPresetTemplate(
            id = "xai_grok",
            displayName = "xAI Grok",
            subtitle = "api.x.ai/v1",
            category = AiPresetCategory.OFFICIAL,
            provider = AiModelProvider.XAI,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = AiModelProvider.XAI.endpoint,
            defaultModel = AiModelProvider.XAI.defaultModel,
            recommendedModels = AiModelProvider.XAI.recommendedModels,
        ),
        AiProviderPresetTemplate(
            id = "qwen_dashscope",
            displayName = "通义千问 (阿里云百炼)",
            subtitle = "dashscope.aliyuncs.com/compatible-mode/v1",
            category = AiPresetCategory.OFFICIAL,
            provider = AiModelProvider.QWEN,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = AiModelProvider.QWEN.endpoint,
            defaultModel = AiModelProvider.QWEN.defaultModel,
            recommendedModels = AiModelProvider.QWEN.recommendedModels,
        ),
        AiProviderPresetTemplate(
            id = "zhipu_glm",
            displayName = "智谱 GLM (BigModel)",
            subtitle = "open.bigmodel.cn/api/paas/v4",
            category = AiPresetCategory.OFFICIAL,
            provider = AiModelProvider.ZHIPU,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = AiModelProvider.ZHIPU.endpoint,
            defaultModel = AiModelProvider.ZHIPU.defaultModel,
            recommendedModels = AiModelProvider.ZHIPU.recommendedModels,
        ),
        AiProviderPresetTemplate(
            id = "moonshot_kimi",
            displayName = "Kimi (Moonshot AI)",
            subtitle = "api.moonshot.ai/v1",
            category = AiPresetCategory.OFFICIAL,
            provider = AiModelProvider.KIMI,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = AiModelProvider.KIMI.endpoint,
            defaultModel = AiModelProvider.KIMI.defaultModel,
            recommendedModels = AiModelProvider.KIMI.recommendedModels,
        ),

        // 聚合 / 云平台 / 中转
        AiProviderPresetTemplate(
            id = "openrouter",
            displayName = "OpenRouter",
            subtitle = "openrouter.ai/api/v1 · 全球多厂商聚合",
            category = AiPresetCategory.AGGREGATOR_CLOUD,
            provider = AiModelProvider.OPEN_ROUTER,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = AiModelProvider.OPEN_ROUTER.endpoint,
            defaultModel = AiModelProvider.OPEN_ROUTER.defaultModel,
            recommendedModels = AiModelProvider.OPEN_ROUTER.recommendedModels,
        ),
        AiProviderPresetTemplate(
            id = "siliconflow",
            displayName = "硅基流动 (SiliconFlow)",
            subtitle = "api.siliconflow.cn/v1 · 开源模型高速托管",
            category = AiPresetCategory.AGGREGATOR_CLOUD,
            provider = AiModelProvider.SILICON_FLOW,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = AiModelProvider.SILICON_FLOW.endpoint,
            defaultModel = AiModelProvider.SILICON_FLOW.defaultModel,
            recommendedModels = AiModelProvider.SILICON_FLOW.recommendedModels,
        ),
        AiProviderPresetTemplate(
            id = "aiapi_network",
            displayName = "AI API (aiapi.network)",
            subtitle = "api.aiapi.network/v1 · 多厂商模型聚合",
            category = AiPresetCategory.AGGREGATOR_CLOUD,
            provider = AiModelProvider.CUSTOM,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = "https://api.aiapi.network/v1/chat/completions",
            defaultModel = "glm-5.3-flash",
            recommendedModels = listOf("glm-5.3-flash", "glm-5.4", "gpt-6.1-terra"),
        ),
        AiProviderPresetTemplate(
            id = "volcengine_ark",
            displayName = "火山引擎方舟 (豆包 / Ark)",
            subtitle = "ark.cn-beijing.volces.com/api/v3",
            category = AiPresetCategory.AGGREGATOR_CLOUD,
            provider = AiModelProvider.CUSTOM,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = "https://ark.cn-beijing.volces.com/api/v3/chat/completions",
            defaultModel = "doubao-seed-1-6-250615",
            recommendedModels = listOf("doubao-seed-1-6-250615", "deepseek-r1-250528"),
        ),
        AiProviderPresetTemplate(
            id = "groq",
            displayName = "Groq",
            subtitle = "api.groq.com/openai/v1 · 超快推理",
            category = AiPresetCategory.AGGREGATOR_CLOUD,
            provider = AiModelProvider.CUSTOM,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = "https://api.groq.com/openai/v1/chat/completions",
            defaultModel = "llama-3.3-70b-versatile",
            recommendedModels = listOf("llama-3.3-70b-versatile", "qwen/qwen3-32b"),
            vendorHint = AiModelVendor.META,
        ),
        AiProviderPresetTemplate(
            id = "mistral",
            displayName = "Mistral AI",
            subtitle = "api.mistral.ai/v1",
            category = AiPresetCategory.AGGREGATOR_CLOUD,
            provider = AiModelProvider.CUSTOM,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = "https://api.mistral.ai/v1/chat/completions",
            defaultModel = "mistral-large-latest",
            recommendedModels = listOf("mistral-large-latest", "pixtral-large-latest"),
            vendorHint = AiModelVendor.MISTRAL,
        ),
        AiProviderPresetTemplate(
            id = "together",
            displayName = "Together AI",
            subtitle = "api.together.xyz/v1",
            category = AiPresetCategory.AGGREGATOR_CLOUD,
            provider = AiModelProvider.CUSTOM,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = "https://api.together.xyz/v1/chat/completions",
            defaultModel = "deepseek-ai/DeepSeek-V3",
            recommendedModels = listOf("deepseek-ai/DeepSeek-V3", "meta-llama/Llama-4-Maverick-17B-128E-Instruct-FP8"),
        ),
        AiProviderPresetTemplate(
            id = "new_api_relay",
            displayName = "New API / One API 中转站",
            subtitle = "自由填写中转 Base URL、协议与自定义名称",
            category = AiPresetCategory.AGGREGATOR_CLOUD,
            provider = AiModelProvider.CUSTOM,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = "",
            defaultModel = "",
            recommendedModels = emptyList(),
        ),

        // 本地 / 局域网网关
        AiProviderPresetTemplate(
            id = "ollama_local",
            displayName = "Ollama 本机服务",
            subtitle = "http://127.0.0.1:11434/v1 · 免 Key",
            category = AiPresetCategory.LOCAL_GATEWAY,
            provider = AiModelProvider.CUSTOM,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = "http://127.0.0.1:11434/v1/chat/completions",
            defaultModel = "",
            recommendedModels = listOf("qwen3:8b", "deepseek-r1:8b", "gemma3:12b"),
            vendorHint = AiModelVendor.OLLAMA,
        ),
        AiProviderPresetTemplate(
            id = "ollama_lan",
            displayName = "Ollama 局域网主机",
            subtitle = "http://192.168.x.x:11434/v1 · 支持内网/Tailscale",
            category = AiPresetCategory.LOCAL_GATEWAY,
            provider = AiModelProvider.CUSTOM,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = "http://192.168.1.100:11434/v1",
            defaultModel = "",
            recommendedModels = listOf("qwen3:14b", "deepseek-r1:14b"),
            vendorHint = AiModelVendor.OLLAMA,
        ),
        AiProviderPresetTemplate(
            id = "lm_studio",
            displayName = "LM Studio",
            subtitle = "http://127.0.0.1:1234/v1 · 支持改填局域网 IP",
            category = AiPresetCategory.LOCAL_GATEWAY,
            provider = AiModelProvider.CUSTOM,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = "http://127.0.0.1:1234/v1/chat/completions",
            defaultModel = "",
            recommendedModels = emptyList(),
        ),
        AiProviderPresetTemplate(
            id = "vllm_sglang",
            displayName = "vLLM / SGLang / llama.cpp",
            subtitle = "http://127.0.0.1:8000/v1 · OpenAI 兼容推理服务",
            category = AiPresetCategory.LOCAL_GATEWAY,
            provider = AiModelProvider.CUSTOM,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = "http://127.0.0.1:8000/v1/chat/completions",
            defaultModel = "",
            recommendedModels = emptyList(),
        ),
        AiProviderPresetTemplate(
            id = "magpie_gateway",
            displayName = "Magpie 本地/局域网网关",
            subtitle = "http://127.0.0.1:3425/v1 · 可改填电脑局域网 IP",
            category = AiPresetCategory.LOCAL_GATEWAY,
            provider = AiModelProvider.CUSTOM,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = "http://127.0.0.1:3425/v1/chat/completions",
            defaultModel = "",
            recommendedModels = emptyList(),
        ),
    )

    fun filter(
        query: String,
        category: AiPresetCategory? = null,
    ): List<AiProviderPresetTemplate> {
        val q = query.trim()
        return presets.filter { preset ->
            val matchCategory = category == null || preset.category == category
            if (!matchCategory) return@filter false
            if (q.isEmpty()) return@filter true
            preset.displayName.contains(q, ignoreCase = true) ||
                preset.subtitle.contains(q, ignoreCase = true) ||
                preset.endpoint.contains(q, ignoreCase = true) ||
                preset.apiFormat.displayName.contains(q, ignoreCase = true) ||
                preset.apiFormat.shortLabel.contains(q, ignoreCase = true) ||
                preset.vendorHint.displayName.contains(q, ignoreCase = true) ||
                preset.recommendedModels.any { it.contains(q, ignoreCase = true) }
        }
    }
}

/**
 * 接收系统深链（ccswitch://、magpie://、https://usemagpie.ai/import#...、bilipai://ai/import）
 * 或系统分享文本中的 AI 配置载荷；仅暂存在内存中等待用户进入配置页确认，绝不打印日志或自动保存。
 */
internal object AiPendingImportBus {
    private val _pendingRawImport = MutableStateFlow<String?>(null)
    val pendingRawImport: StateFlow<String?> = _pendingRawImport.asStateFlow()

    fun offer(rawPayload: String) {
        val trimmed = rawPayload.trim()
        if (trimmed.isNotEmpty()) {
            _pendingRawImport.value = trimmed
        }
    }

    fun consume(): String? {
        val current = _pendingRawImport.value
        if (current != null) {
            _pendingRawImport.value = null
        }
        return current
    }
}

internal fun parseCustomHeadersText(raw: String): Map<String, String> {
    val result = linkedMapOf<String, String>()
    for (line in raw.lineSequence()) {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
        val colonIdx = trimmed.indexOf(':')
        val eqIdx = trimmed.indexOf('=')
        val splitIdx = when {
            colonIdx > 0 && (eqIdx < 0 || colonIdx < eqIdx) -> colonIdx
            eqIdx > 0 -> eqIdx
            else -> continue
        }
        val key = trimmed.substring(0, splitIdx).trim()
        val value = trimmed.substring(splitIdx + 1).trim()
        if (key.isNotEmpty() && value.isNotEmpty() &&
            !key.contains('\r') && !key.contains('\n') &&
            !value.contains('\r') && !value.contains('\n')
        ) {
            result[key] = value
        }
    }
    return result
}

internal fun formatCustomHeadersText(headers: Map<String, String>): String =
    headers.entries.joinToString("\n") { (k, v) -> "$k: $v" }

internal fun parseFallbackEndpointsText(
    raw: String,
    format: AiApiFormat,
): List<String> = raw
    .split('\n', ',', ';')
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .mapNotNull { candidate -> previewNormalizedAiEndpointForFormat(candidate, format) }
    .distinct()

internal fun validateExtraBodyJson(raw: String): JsonObject? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val parsed = try {
        Json.parseToJsonElement(trimmed)
    } catch (_: Exception) {
        throw IllegalArgumentException("额外请求参数不是合法的 JSON 格式")
    }
    return parsed as? JsonObject
        ?: throw IllegalArgumentException("额外请求参数必须是 JSON 对象（以 { 开头、} 结尾）")
}

internal enum class AiProfileSortMode(
    val label: String,
) {
    MANUAL("手动 / 当前优先"),
    LATENCY_ASC("延迟最快"),
    NAME_ASC("按名称"),
    UPDATED_DESC("最近更新"),
}

internal data class AiProfileLatencySortKey(
    val successLatencyMs: Long? = null,
    val failed: Boolean = false,
)

/**
 * 纯函数排序：支持「手动 / 当前优先」、「延迟最快」、「按名称」与「最近更新」。
 * 按延迟排序时，测速成功的按毫秒升序排在最前，未测速居中，测速失败垫底。
 */
internal fun sortAiProviderProfiles(
    profiles: List<AiProviderProfileSnapshot>,
    mode: AiProfileSortMode,
    latencyById: Map<String, AiProfileLatencySortKey> = emptyMap(),
): List<AiProviderProfileSnapshot> = when (mode) {
    AiProfileSortMode.MANUAL -> profiles.sortedWith(
        compareByDescending<AiProviderProfileSnapshot> { it.isActive }
            .thenByDescending { it.isReady }
    )
    AiProfileSortMode.LATENCY_ASC -> profiles.sortedWith(
        compareBy<AiProviderProfileSnapshot> { snap ->
            val l = latencyById[snap.id]
            when {
                l?.successLatencyMs != null -> 0
                l?.failed == true -> 2
                else -> 1
            }
        }.thenBy { snap ->
            latencyById[snap.id]?.successLatencyMs ?: Long.MAX_VALUE
        }.thenByDescending { it.isActive }
            .thenBy { it.displayName.lowercase() }
    )
    AiProfileSortMode.NAME_ASC -> profiles.sortedWith(
        compareBy<AiProviderProfileSnapshot> { it.displayName.lowercase() }
            .thenByDescending { it.isActive }
    )
    AiProfileSortMode.UPDATED_DESC -> profiles.sortedWith(
        compareByDescending<AiProviderProfileSnapshot> { it.profile.updatedAtMs }
            .thenByDescending { it.isActive }
    )
}

