package com.android.purebilibili.core.ai

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

internal enum class AiModelSpecSource(val label: String) {
    REMOTE_METADATA("接口实测"),
    VENDOR_OFFICIAL("厂家原生"),
    INFERRED("推断能力"),
}

internal enum class AiModelFeature(
    val label: String,
    val shortLabel: String,
) {
    VISION("视觉识图", "视觉"),
    REASONING("深度思考", "思考"),
    TOOLS("原生工具", "工具"),
    STRUCTURED_OUTPUT("结构化输出", "结构化"),
    CONTEXT_CACHING("上下文缓存", "缓存"),
    WEB_SEARCH("原生联网", "联网"),
    AUDIO("音频理解", "音频"),
    VIDEO("视频理解", "视频"),
    DOCUMENT("文档理解", "文档"),
}

internal data class AiRemoteModelMetadata(
    val id: String,
    val contextWindowTokens: Int? = null,
    val maxOutputTokens: Int? = null,
    val supportsVision: Boolean? = null,
    val supportsAudio: Boolean? = null,
    val supportsVideo: Boolean? = null,
    val supportsDocument: Boolean? = null,
    val supportsReasoning: Boolean? = null,
    val supportsTools: Boolean? = null,
    val supportsStructuredOutput: Boolean? = null,
    val supportsWebSearch: Boolean? = null,
    val supportsContextCaching: Boolean? = null,
) {
    val hasAnyNativeMetadata: Boolean
        get() = contextWindowTokens != null ||
            maxOutputTokens != null ||
            supportsVision != null ||
            supportsAudio != null ||
            supportsVideo != null ||
            supportsDocument != null ||
            supportsReasoning != null ||
            supportsTools != null ||
            supportsStructuredOutput != null ||
            supportsWebSearch != null ||
            supportsContextCaching != null
}

internal data class AiModelNativeSpec(
    val vendor: AiModelVendor,
    val modelId: String,
    val source: AiModelSpecSource,
    val contextWindowTokens: Int? = null,
    val maxOutputTokens: Int? = null,
    val features: Set<AiModelFeature> = emptySet(),
    val unsupportedByProbe: Set<AiModelFeature> = emptySet(),
    val reasoningToggleable: Boolean? = null,
    val reasoningParamUnsupportedByProbe: Boolean = false,
) {
    val contextWindowLabel: String?
        get() = formatAiTokenCount(contextWindowTokens)

    val maxOutputLabel: String?
        get() = formatAiTokenCount(maxOutputTokens)

    val orderedFeatures: List<AiModelFeature>
        get() = AiModelFeature.entries.filter { it in features }
}

/**
 * 缓存由服务商 `/models` 接口动态返回的模型原生元数据（上下文窗口、最大输出、多模态与支持参数）。
 * 键按 `(endpoint, modelId)` 隔离；通过 `revision` 触发 Compose 层刷新。
 */
internal object AiModelMetadataCache {
    private val metadataByKey = ConcurrentHashMap<Pair<String, String>, AiRemoteModelMetadata>()
    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    private fun normalizeKey(endpoint: String, modelId: String): Pair<String, String> =
        endpoint.trim() to modelId.trim().lowercase(Locale.ROOT)

    fun putAll(endpoint: String, items: List<AiRemoteModelMetadata>) {
        val cleanEndpoint = endpoint.trim()
        if (cleanEndpoint.isEmpty() || items.isEmpty()) return
        var changed = false
        for (item in items) {
            val id = item.id.trim()
            if (id.isEmpty() || !item.hasAnyNativeMetadata) continue
            metadataByKey[normalizeKey(cleanEndpoint, id)] = item
            changed = true
        }
        if (changed) {
            _revision.update { it + 1L }
        }
    }

    fun get(endpoint: String, modelId: String): AiRemoteModelMetadata? {
        val cleanEndpoint = endpoint.trim()
        val cleanModel = modelId.trim()
        if (cleanEndpoint.isEmpty() || cleanModel.isEmpty()) return null
        return metadataByKey[normalizeKey(cleanEndpoint, cleanModel)]
    }

    fun clearForTesting() {
        metadataByKey.clear()
        _revision.value = 0L
    }
}

/**
 * 将 token 数量格式化为厂家常用简写（如 `128K`、`200K`、`400K`、`1M`、`2M`）。
 * 未知或非正数返回 null，不伪造数值。
 */
internal fun formatAiTokenCount(tokens: Int?): String? {
    if (tokens == null || tokens <= 0) return null
    return when {
        tokens == 1_000_000 || tokens == 1_048_576 || tokens == 1_047_576 -> "1M"
        tokens == 2_000_000 || tokens == 2_097_152 -> "2M"
        tokens == 10_000_000 || tokens == 10_485_760 -> "10M"
        tokens >= 1_000_000 -> {
            val millions = when {
                tokens % 1_000_000 == 0 -> tokens / 1_000_000.0
                tokens % 1_048_576 == 0 -> tokens / 1_048_576.0
                else -> tokens / 1_000_000.0
            }
            if (millions == millions.toLong().toDouble()) {
                "${millions.toLong()}M"
            } else {
                String.format(Locale.ROOT, "%.1fM", millions)
            }
        }
        tokens >= 1_000 -> {
            // 优先匹配十进制整千（如 128_000 -> 128K），再匹配二进制 1024 倍数（如 131_072 -> 128K）
            val k = when {
                tokens % 1_000 == 0 -> tokens / 1_000
                tokens % 1_024 == 0 -> tokens / 1_024
                else -> tokens / 1_000
            }
            "${k}K"
        }
        else -> "$tokens"
    }
}

private data class OfficialVendorModelSpec(
    val contextWindowTokens: Int,
    val maxOutputTokens: Int?,
    val features: Set<AiModelFeature>,
    val reasoningToggleable: Boolean? = null,
)

private fun lookupOfficialVendorModelSpec(modelId: String): OfficialVendorModelSpec? {
    val leaf = modelId.trim().lowercase(Locale.ROOT).substringAfterLast('/')
    if (leaf.isEmpty()) return null

    // DeepSeek
    if (leaf.startsWith("deepseek")) {
        return when {
            leaf.startsWith("deepseek-flash") || leaf.startsWith("deepseek-v4") -> OfficialVendorModelSpec(
                contextWindowTokens = 128_000,
                maxOutputTokens = 64_000,
                features = setOf(
                    AiModelFeature.REASONING,
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                    AiModelFeature.CONTEXT_CACHING,
                ),
                reasoningToggleable = true,
            )
            leaf.contains("reasoner") || leaf.contains("-r1") -> OfficialVendorModelSpec(
                contextWindowTokens = 128_000,
                maxOutputTokens = 64_000,
                features = setOf(
                    AiModelFeature.REASONING,
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                    AiModelFeature.CONTEXT_CACHING,
                ),
                reasoningToggleable = false,
            )
            leaf.startsWith("deepseek-chat") || leaf.startsWith("deepseek-v3") -> OfficialVendorModelSpec(
                contextWindowTokens = 128_000,
                maxOutputTokens = 8_192,
                features = setOf(
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                    AiModelFeature.CONTEXT_CACHING,
                ),
            )
            else -> null
        }
    }

    // OpenAI
    if (leaf.startsWith("gpt-") || leaf.startsWith("o1") || leaf.startsWith("o3") || leaf.startsWith("o4")) {
        val hasAudio = leaf.contains("audio") || leaf.contains("realtime")
        val baseFeatures = buildSet {
            if (!leaf.startsWith("o1-mini") && !leaf.startsWith("gpt-3.5")) add(AiModelFeature.VISION)
            if (hasAudio) add(AiModelFeature.AUDIO)
            add(AiModelFeature.TOOLS)
            add(AiModelFeature.STRUCTURED_OUTPUT)
            add(AiModelFeature.CONTEXT_CACHING)
        }
        return when {
            leaf.startsWith("gpt-6") -> OfficialVendorModelSpec(
                contextWindowTokens = 1_000_000,
                maxOutputTokens = 128_000,
                features = baseFeatures + setOf(AiModelFeature.REASONING, AiModelFeature.WEB_SEARCH),
                reasoningToggleable = true,
            )
            leaf.startsWith("gpt-5") -> OfficialVendorModelSpec(
                contextWindowTokens = 400_000,
                maxOutputTokens = 128_000,
                features = baseFeatures + setOf(AiModelFeature.REASONING, AiModelFeature.WEB_SEARCH),
                reasoningToggleable = true,
            )
            leaf.startsWith("gpt-4.1") -> OfficialVendorModelSpec(
                contextWindowTokens = 1_047_576,
                maxOutputTokens = 32_768,
                features = baseFeatures,
            )
            leaf.startsWith("gpt-4o") -> OfficialVendorModelSpec(
                contextWindowTokens = 128_000,
                maxOutputTokens = 16_384,
                features = baseFeatures,
            )
            leaf.startsWith("o3") || leaf.startsWith("o4") -> OfficialVendorModelSpec(
                contextWindowTokens = 200_000,
                maxOutputTokens = 100_000,
                features = baseFeatures + setOf(AiModelFeature.REASONING),
                reasoningToggleable = false,
            )
            leaf.startsWith("o1-mini") -> OfficialVendorModelSpec(
                contextWindowTokens = 128_000,
                maxOutputTokens = 65_536,
                features = setOf(AiModelFeature.REASONING),
                reasoningToggleable = false,
            )
            leaf.startsWith("o1") -> OfficialVendorModelSpec(
                contextWindowTokens = 200_000,
                maxOutputTokens = 100_000,
                features = setOf(
                    AiModelFeature.VISION,
                    AiModelFeature.REASONING,
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                ),
                reasoningToggleable = false,
            )
            else -> null
        }
    }

    // Anthropic Claude
    if (leaf.startsWith("claude")) {
        val coreClaude = setOf(
            AiModelFeature.VISION,
            AiModelFeature.TOOLS,
            AiModelFeature.STRUCTURED_OUTPUT,
            AiModelFeature.CONTEXT_CACHING,
            AiModelFeature.DOCUMENT,
        )
        return when {
            leaf.startsWith("claude-opus-5") || leaf.startsWith("claude-sonnet-5") -> OfficialVendorModelSpec(
                contextWindowTokens = 1_000_000,
                maxOutputTokens = 128_000,
                features = coreClaude + AiModelFeature.REASONING,
                reasoningToggleable = true,
            )
            leaf.startsWith("claude-haiku-5") -> OfficialVendorModelSpec(
                contextWindowTokens = 200_000,
                maxOutputTokens = 64_000,
                features = coreClaude + AiModelFeature.REASONING,
                reasoningToggleable = true,
            )
            leaf.startsWith("claude-opus-4") || leaf.startsWith("claude-sonnet-4") ||
                leaf.startsWith("claude-haiku-4") || leaf.startsWith("claude-3-7") || leaf.startsWith("claude-3.7") ->
                OfficialVendorModelSpec(
                    contextWindowTokens = 200_000,
                    maxOutputTokens = 64_000,
                    features = coreClaude + AiModelFeature.REASONING,
                    reasoningToggleable = true,
                )
            leaf.startsWith("claude-3") -> OfficialVendorModelSpec(
                contextWindowTokens = 200_000,
                maxOutputTokens = 8_192,
                features = coreClaude,
            )
            else -> null
        }
    }

    // Google Gemini
    if (leaf.startsWith("gemini")) {
        val geminiMultimodal = setOf(
            AiModelFeature.VISION,
            AiModelFeature.AUDIO,
            AiModelFeature.VIDEO,
            AiModelFeature.DOCUMENT,
            AiModelFeature.TOOLS,
            AiModelFeature.STRUCTURED_OUTPUT,
            AiModelFeature.CONTEXT_CACHING,
            AiModelFeature.WEB_SEARCH,
        )
        return when {
            leaf.startsWith("gemini-helium") || leaf.startsWith("gemini-4") ||
                leaf.startsWith("gemini-3") || leaf.startsWith("gemini-2.5") -> OfficialVendorModelSpec(
                contextWindowTokens = 1_048_576,
                maxOutputTokens = 65_536,
                features = geminiMultimodal + AiModelFeature.REASONING,
                reasoningToggleable = true,
            )
            leaf.startsWith("gemini-2.0") || leaf.startsWith("gemini-2-") -> OfficialVendorModelSpec(
                contextWindowTokens = 1_048_576,
                maxOutputTokens = 8_192,
                features = geminiMultimodal,
            )
            leaf.startsWith("gemini-1.5-pro") -> OfficialVendorModelSpec(
                contextWindowTokens = 2_097_152,
                maxOutputTokens = 8_192,
                features = geminiMultimodal - AiModelFeature.WEB_SEARCH,
            )
            leaf.startsWith("gemini-1.5") -> OfficialVendorModelSpec(
                contextWindowTokens = 1_048_576,
                maxOutputTokens = 8_192,
                features = geminiMultimodal - AiModelFeature.WEB_SEARCH,
            )
            else -> null
        }
    }

    // Qwen (DashScope)
    if (leaf.startsWith("qwen") || leaf.startsWith("qwq")) {
        return when {
            leaf.contains("omni") -> OfficialVendorModelSpec(
                contextWindowTokens = 131_072,
                maxOutputTokens = 16_384,
                features = setOf(
                    AiModelFeature.VISION,
                    AiModelFeature.AUDIO,
                    AiModelFeature.VIDEO,
                    AiModelFeature.TOOLS,
                ),
            )
            leaf.contains("-vl") -> OfficialVendorModelSpec(
                contextWindowTokens = 131_072,
                maxOutputTokens = 8_192,
                features = setOf(AiModelFeature.VISION, AiModelFeature.TOOLS),
            )
            leaf.startsWith("qwen-flash") || leaf.startsWith("qwen-turbo") || leaf.startsWith("qwen-long") ->
                OfficialVendorModelSpec(
                    contextWindowTokens = 1_000_000,
                    maxOutputTokens = 16_384,
                    features = setOf(
                        AiModelFeature.REASONING,
                        AiModelFeature.TOOLS,
                        AiModelFeature.STRUCTURED_OUTPUT,
                        AiModelFeature.CONTEXT_CACHING,
                        AiModelFeature.WEB_SEARCH,
                    ),
                    reasoningToggleable = true,
                )
            leaf.startsWith("qwen4-max") -> OfficialVendorModelSpec(
                contextWindowTokens = 262_144,
                maxOutputTokens = 32_768,
                features = setOf(
                    AiModelFeature.REASONING,
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                    AiModelFeature.CONTEXT_CACHING,
                    AiModelFeature.WEB_SEARCH,
                ),
                reasoningToggleable = true,
            )
            leaf.startsWith("qwen-plus") || leaf.startsWith("qwen-max") -> OfficialVendorModelSpec(
                contextWindowTokens = 131_072,
                maxOutputTokens = 16_384,
                features = setOf(
                    AiModelFeature.REASONING,
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                    AiModelFeature.CONTEXT_CACHING,
                    AiModelFeature.WEB_SEARCH,
                ),
                reasoningToggleable = true,
            )
            leaf.startsWith("qwen3") || leaf.startsWith("qwq") -> OfficialVendorModelSpec(
                contextWindowTokens = 131_072,
                maxOutputTokens = 16_384,
                features = setOf(
                    AiModelFeature.REASONING,
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                ),
                reasoningToggleable = !leaf.startsWith("qwq"),
            )
            leaf.startsWith("qwen2.5") -> OfficialVendorModelSpec(
                contextWindowTokens = 131_072,
                maxOutputTokens = 8_192,
                features = setOf(AiModelFeature.TOOLS, AiModelFeature.STRUCTURED_OUTPUT),
            )
            else -> null
        }
    }

    // Zhipu GLM
    if (leaf.startsWith("glm-")) {
        return when {
            leaf.startsWith("glm-5") -> OfficialVendorModelSpec(
                contextWindowTokens = 128_000,
                maxOutputTokens = 32_768,
                features = setOf(
                    AiModelFeature.VISION,
                    AiModelFeature.REASONING,
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                    AiModelFeature.CONTEXT_CACHING,
                    AiModelFeature.WEB_SEARCH,
                ),
                reasoningToggleable = true,
            )
            leaf.startsWith("glm-4.5") -> OfficialVendorModelSpec(
                contextWindowTokens = 128_000,
                maxOutputTokens = 16_384,
                features = setOf(
                    AiModelFeature.REASONING,
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                    AiModelFeature.CONTEXT_CACHING,
                ),
                reasoningToggleable = true,
            )
            leaf.startsWith("glm-4v") -> OfficialVendorModelSpec(
                contextWindowTokens = 128_000,
                maxOutputTokens = 4_096,
                features = setOf(AiModelFeature.VISION, AiModelFeature.TOOLS),
            )
            leaf.startsWith("glm-4") -> OfficialVendorModelSpec(
                contextWindowTokens = 128_000,
                maxOutputTokens = 4_096,
                features = setOf(
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                    AiModelFeature.WEB_SEARCH,
                ),
            )
            else -> null
        }
    }

    // Moonshot Kimi
    if (leaf.startsWith("kimi") || leaf.startsWith("moonshot")) {
        return when {
            leaf.startsWith("kimi-k3") -> OfficialVendorModelSpec(
                contextWindowTokens = 256_000,
                maxOutputTokens = 32_768,
                features = setOf(
                    AiModelFeature.VISION,
                    AiModelFeature.REASONING,
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                    AiModelFeature.CONTEXT_CACHING,
                    AiModelFeature.WEB_SEARCH,
                ),
                reasoningToggleable = false,
            )
            leaf.startsWith("kimi-k2") -> OfficialVendorModelSpec(
                contextWindowTokens = 256_000,
                maxOutputTokens = 16_384,
                features = setOf(
                    AiModelFeature.REASONING,
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                    AiModelFeature.CONTEXT_CACHING,
                    AiModelFeature.WEB_SEARCH,
                ),
                reasoningToggleable = true,
            )
            leaf.contains("128k") -> OfficialVendorModelSpec(
                contextWindowTokens = 128_000,
                maxOutputTokens = 8_192,
                features = setOf(AiModelFeature.TOOLS, AiModelFeature.CONTEXT_CACHING),
            )
            leaf.contains("32k") -> OfficialVendorModelSpec(
                contextWindowTokens = 32_768,
                maxOutputTokens = 8_192,
                features = setOf(AiModelFeature.TOOLS, AiModelFeature.CONTEXT_CACHING),
            )
            leaf.contains("8k") -> OfficialVendorModelSpec(
                contextWindowTokens = 8_192,
                maxOutputTokens = 4_096,
                features = setOf(AiModelFeature.TOOLS),
            )
            else -> null
        }
    }

    // xAI Grok
    if (leaf.startsWith("grok")) {
        return when {
            leaf.startsWith("grok-4") -> OfficialVendorModelSpec(
                contextWindowTokens = 256_000,
                maxOutputTokens = 32_768,
                features = setOf(
                    AiModelFeature.VISION,
                    AiModelFeature.REASONING,
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                    AiModelFeature.CONTEXT_CACHING,
                    AiModelFeature.WEB_SEARCH,
                ),
                reasoningToggleable = false,
            )
            leaf.startsWith("grok-3") -> OfficialVendorModelSpec(
                contextWindowTokens = 131_072,
                maxOutputTokens = 16_384,
                features = setOf(
                    AiModelFeature.REASONING,
                    AiModelFeature.TOOLS,
                    AiModelFeature.STRUCTURED_OUTPUT,
                    AiModelFeature.WEB_SEARCH,
                ),
                reasoningToggleable = false,
            )
            else -> null
        }
    }

    // Meta Llama & Mistral
    return when {
        leaf.startsWith("llama-4") -> OfficialVendorModelSpec(
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 16_384,
            features = setOf(AiModelFeature.VISION, AiModelFeature.TOOLS),
        )
        leaf.startsWith("llama-3.3") || leaf.startsWith("llama-3.2") || leaf.startsWith("llama-3.1") ->
            OfficialVendorModelSpec(
                contextWindowTokens = 128_000,
                maxOutputTokens = 8_192,
                features = buildSet {
                    add(AiModelFeature.TOOLS)
                    if (leaf.contains("vision")) add(AiModelFeature.VISION)
                },
            )
        leaf.startsWith("pixtral") -> OfficialVendorModelSpec(
            contextWindowTokens = 128_000,
            maxOutputTokens = 8_192,
            features = setOf(AiModelFeature.VISION, AiModelFeature.TOOLS, AiModelFeature.STRUCTURED_OUTPUT),
        )
        leaf.startsWith("mistral-large") || leaf.startsWith("ministral") -> OfficialVendorModelSpec(
            contextWindowTokens = 128_000,
            maxOutputTokens = 8_192,
            features = setOf(AiModelFeature.TOOLS, AiModelFeature.STRUCTURED_OUTPUT),
        )
        else -> null
    }
}

/**
 * 汇总模型厂家原生上下文窗口、最大输出与原生能力：
 * 1) 优先叠加 `/models` 接口动态返回的原生元数据；
 * 2) 其次匹配内置厂家官方规格表；
 * 3) 对未知自定义模型仅做保守推断，不伪造上下文长度；
 * 4) 最后以运行时探测缓存（如实测不支持工具/视觉/思考参数）为准做诚实修正。
 */
internal fun resolveAiModelNativeSpec(
    modelId: String,
    provider: AiModelProvider = AiModelProvider.CUSTOM,
    endpoint: String = "",
): AiModelNativeSpec {
    val trimmedModel = modelId.trim()
    val vendor = inferAiModelVendor(trimmedModel, provider)
    val official = lookupOfficialVendorModelSpec(trimmedModel)
    val remote = if (endpoint.isNotBlank() && trimmedModel.isNotBlank()) {
        AiModelMetadataCache.get(endpoint, trimmedModel)
    } else {
        null
    }
    val runtime = if (endpoint.isNotBlank() && trimmedModel.isNotBlank()) {
        AiEndpointCapabilityCache.get(endpoint, trimmedModel)
    } else {
        null
    }

    val features = linkedSetOf<AiModelFeature>()
    if (official != null) {
        features += official.features
    } else if (trimmedModel.isNotEmpty()) {
        if (inferModelSupportsVision(trimmedModel) == true) features += AiModelFeature.VISION
        if (inferModelSupportsReasoning(trimmedModel)) features += AiModelFeature.REASONING
        features += AiModelFeature.TOOLS
    }

    fun applyOverride(feature: AiModelFeature, flag: Boolean?) {
        when (flag) {
            true -> features += feature
            false -> features -= feature
            null -> Unit
        }
    }

    if (remote != null) {
        applyOverride(AiModelFeature.VISION, remote.supportsVision)
        applyOverride(AiModelFeature.AUDIO, remote.supportsAudio)
        applyOverride(AiModelFeature.VIDEO, remote.supportsVideo)
        applyOverride(AiModelFeature.DOCUMENT, remote.supportsDocument)
        applyOverride(AiModelFeature.REASONING, remote.supportsReasoning)
        applyOverride(AiModelFeature.TOOLS, remote.supportsTools)
        applyOverride(AiModelFeature.STRUCTURED_OUTPUT, remote.supportsStructuredOutput)
        applyOverride(AiModelFeature.WEB_SEARCH, remote.supportsWebSearch)
        applyOverride(AiModelFeature.CONTEXT_CACHING, remote.supportsContextCaching)
    }

    val unsupportedByProbe = linkedSetOf<AiModelFeature>()
    if (runtime != null) {
        when (runtime.supportsVision) {
            AiCapabilitySupport.SUPPORTED -> features += AiModelFeature.VISION
            AiCapabilitySupport.UNSUPPORTED -> {
                features -= AiModelFeature.VISION
                unsupportedByProbe += AiModelFeature.VISION
            }
            AiCapabilitySupport.UNKNOWN -> Unit
        }
        when (runtime.supportsTools) {
            AiCapabilitySupport.SUPPORTED -> features += AiModelFeature.TOOLS
            AiCapabilitySupport.UNSUPPORTED -> {
                features -= AiModelFeature.TOOLS
                unsupportedByProbe += AiModelFeature.TOOLS
            }
            AiCapabilitySupport.UNKNOWN -> Unit
        }
    }

    val contextWindow = remote?.contextWindowTokens ?: official?.contextWindowTokens
    val maxOutput = remote?.maxOutputTokens ?: official?.maxOutputTokens
    val source = when {
        remote?.hasAnyNativeMetadata == true -> AiModelSpecSource.REMOTE_METADATA
        official != null -> AiModelSpecSource.VENDOR_OFFICIAL
        else -> AiModelSpecSource.INFERRED
    }
    val reasoningToggleable = if (AiModelFeature.REASONING in features) {
        official?.reasoningToggleable ?: resolveAiReasoningControlProfile(provider, endpoint, trimmedModel).supportsOff
    } else {
        null
    }

    return AiModelNativeSpec(
        vendor = vendor,
        modelId = trimmedModel,
        source = source,
        contextWindowTokens = contextWindow,
        maxOutputTokens = maxOutput,
        features = features,
        unsupportedByProbe = unsupportedByProbe,
        reasoningToggleable = reasoningToggleable,
        reasoningParamUnsupportedByProbe = runtime?.supportsReasoningParam == AiCapabilitySupport.UNSUPPORTED,
    )
}

/**
 * 单行简洁摘要（供顶栏、服务商卡片、模型列表副标题使用），例如：
 * `128K 上下文 · 视觉 · 思考 · 工具` 或 `1M 上下文 · 64K 输出 · 视觉/思考/工具`
 */
internal fun formatAiModelNativeInlineSummary(
    spec: AiModelNativeSpec,
    includeOutput: Boolean = false,
    maxFeatureCount: Int = 3,
): String = buildList {
    spec.contextWindowLabel?.let { add("${it} 上下文") }
    if (includeOutput) {
        spec.maxOutputLabel?.let { add("${it} 输出") }
    }
    val featSummary = spec.orderedFeatures
        .take(maxFeatureCount)
        .joinToString("/") { it.shortLabel }
    if (featSummary.isNotEmpty()) add(featSummary)
}.joinToString(" · ")

private fun JsonObject.firstPositiveInt(vararg keys: String): Int? =
    keys.firstNotNullOfOrNull { key ->
        (this[key] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 }
    }

private fun JsonElement?.extractLowerStringTokens(): Set<String> = when (this) {
    is JsonArray -> mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase(Locale.ROOT) }
        .filter { it.isNotEmpty() }
        .toSet()
    is JsonPrimitive -> contentOrNull
        ?.lowercase(Locale.ROOT)
        ?.split('+', ',', '/', '-', '>', ' ')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.toSet()
        .orEmpty()
    else -> emptySet()
}

private fun JsonObject.extractCapabilityBoolean(vararg keys: String): Boolean? {
    for (key in keys) {
        val value = this[key] ?: continue
        when (value) {
            is JsonPrimitive -> value.booleanOrNull?.let { return it }
            is JsonObject -> {
                (value["supported"] as? JsonPrimitive)?.booleanOrNull?.let { return it }
                (value["enabled"] as? JsonPrimitive)?.booleanOrNull?.let { return it }
            }
            else -> Unit
        }
    }
    return null
}

/**
 * 解析兼容 OpenAI / OpenRouter / Anthropic / Gemini / Ollama / SiliconFlow 的 `/models` 响应，
 * 保留模型 ID 与厂商返回的原生上下文窗口、最大输出与能力标记。
 */
internal fun parseAiModelsWithMetadata(
    payload: String,
    maxCount: Int = 120,
): List<AiRemoteModelMetadata> {
    val root = Json.parseToJsonElement(payload).jsonObject
    if ("error" in root) throw java.io.IOException("Provider error")
    val array = (root["data"] as? JsonArray) ?: (root["models"] as? JsonArray) ?: return emptyList()
    val seen = linkedSetOf<String>()
    val results = mutableListOf<AiRemoteModelMetadata>()

    for (element in array) {
        val obj = element as? JsonObject ?: continue
        val rawId = ((obj["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            ?: (obj["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.removePrefix("models/"))
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: continue
        if (!seen.add(rawId)) continue

        val topProvider = obj["top_provider"] as? JsonObject
        val limits = obj["limits"] as? JsonObject
        val architecture = obj["architecture"] as? JsonObject
        val capabilitiesObj = obj["capabilities"] as? JsonObject

        val contextWindow = obj.firstPositiveInt(
            "context_length",
            "context_window",
            "max_context_length",
            "max_input_tokens",
            "inputTokenLimit",
            "max_model_len",
        ) ?: topProvider?.firstPositiveInt("context_length", "max_context_length")
            ?: limits?.firstPositiveInt("context", "context_length", "input")

        val maxOutput = obj.firstPositiveInt(
            "max_output_tokens",
            "max_completion_tokens",
            "outputTokenLimit",
            "max_tokens",
        ) ?: topProvider?.firstPositiveInt("max_completion_tokens", "max_output_tokens")
            ?: limits?.firstPositiveInt("output", "max_output_tokens")

        val inputModalities = buildSet {
            addAll(architecture?.get("input_modalities").extractLowerStringTokens())
            addAll(obj["input_modalities"].extractLowerStringTokens())
            addAll(obj["modalities"].extractLowerStringTokens())
            val modalityExpr = (architecture?.get("modality") as? JsonPrimitive)?.contentOrNull
                ?.substringBefore("->")
            if (!modalityExpr.isNullOrBlank()) {
                addAll(JsonPrimitive(modalityExpr).extractLowerStringTokens())
            }
        }
        val supportedParams = obj["supported_parameters"].extractLowerStringTokens()
        val capabilityTags = buildSet {
            if (obj["capabilities"] is JsonArray) {
                addAll(obj["capabilities"].extractLowerStringTokens())
            }
            addAll(obj["tags"].extractLowerStringTokens())
        }

        val supportsVision = capabilitiesObj?.extractCapabilityBoolean("vision", "image_input", "images")
            ?: when {
                "image" in inputModalities || "vision" in inputModalities || "vision" in capabilityTags -> true
                inputModalities.isNotEmpty() && "text" in inputModalities -> false
                else -> null
            }
        val supportsAudio = capabilitiesObj?.extractCapabilityBoolean("audio", "audio_input")
            ?: ("audio" in inputModalities || "audio" in capabilityTags).takeIf { it }
        val supportsVideo = capabilitiesObj?.extractCapabilityBoolean("video", "video_input")
            ?: ("video" in inputModalities || "video" in capabilityTags).takeIf { it }
        val supportsDocument = capabilitiesObj?.extractCapabilityBoolean("pdf_input", "document", "files")
            ?: ("file" in inputModalities || "pdf" in inputModalities || "document" in inputModalities).takeIf { it }
        val supportsReasoning = capabilitiesObj?.extractCapabilityBoolean("thinking", "reasoning")
            ?: ("reasoning" in supportedParams || "include_reasoning" in supportedParams ||
                "reasoning_effort" in supportedParams || "thinking" in capabilityTags || "reasoning" in capabilityTags)
                .takeIf { it }
        val supportsTools = capabilitiesObj?.extractCapabilityBoolean("tools", "function_calling", "tool_use")
            ?: when {
                "tools" in supportedParams || "tool_choice" in supportedParams ||
                    "tools" in capabilityTags || "function_calling" in capabilityTags -> true
                supportedParams.isNotEmpty() -> false
                else -> null
            }
        val supportsStructuredOutput = capabilitiesObj?.extractCapabilityBoolean("structured_outputs", "json_mode")
            ?: ("structured_outputs" in supportedParams || "response_format" in supportedParams ||
                "structured_outputs" in capabilityTags).takeIf { it }
        val supportsWebSearch = capabilitiesObj?.extractCapabilityBoolean("web_search", "search")
            ?: ("web_search_options" in supportedParams || "web_search" in supportedParams ||
                "web_search" in capabilityTags).takeIf { it }
        val supportsContextCaching = capabilitiesObj?.extractCapabilityBoolean("context_caching", "prompt_caching")
            ?: ("prompt_caching" in capabilityTags || "context_caching" in capabilityTags).takeIf { it }

        results += AiRemoteModelMetadata(
            id = rawId,
            contextWindowTokens = contextWindow,
            maxOutputTokens = maxOutput,
            supportsVision = supportsVision,
            supportsAudio = supportsAudio,
            supportsVideo = supportsVideo,
            supportsDocument = supportsDocument,
            supportsReasoning = supportsReasoning,
            supportsTools = supportsTools,
            supportsStructuredOutput = supportsStructuredOutput,
            supportsWebSearch = supportsWebSearch,
            supportsContextCaching = supportsContextCaching,
        )
        if (results.size >= maxCount) break
    }
    return results
}

/**
 * 估算中英文混合文本的大致 Token 数，仅用于向用户展示当前对话上下文估算占用，不作为计费依据。
 */
internal fun estimateApproximateAiTokens(text: String): Int {
    if (text.isEmpty()) return 0
    var cjkChars = 0
    var otherChars = 0
    for (ch in text) {
        if (ch.code in 0x4E00..0x9FFF || ch.code in 0x3000..0x30FF || ch.code in 0xFF00..0xFFEF) {
            cjkChars++
        } else if (!ch.isWhitespace()) {
            otherChars++
        }
    }
    val cjkTokens = (cjkChars * 7 + 9) / 10
    val asciiTokens = (otherChars + 3) / 4
    return (cjkTokens + asciiTokens).coerceAtLeast(1)
}
