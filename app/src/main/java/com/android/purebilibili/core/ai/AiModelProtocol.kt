package com.android.purebilibili.core.ai

import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okio.BufferedSource

/**
 * 宿主内部共享 AI 场景标识。先保留在 `:app` 内部，避免扩大传统 JS 插件的公开能力枚举。
 */
internal enum class AiSceneId(
    val storageKey: String,
    val displayName: String,
) {
    SETTINGS_ASSISTANT(storageKey = "settings_assistant", displayName = "AI 设置助手"),
    VIDEO_COMPANION(storageKey = "ai_video_companion", displayName = "AI 视频伴读"),
    BPX_MANAGED_AI(storageKey = "bpx_managed_ai", displayName = "BPX 托管摘要"),
}

internal enum class AiModelProvider(
    val endpoint: String,
    val defaultModel: String,
    val recommendedModels: List<String>,
) {
    DEEPSEEK(
        endpoint = "https://api.deepseek.com/chat/completions",
        defaultModel = "deepseek-flash",
        recommendedModels = listOf("deepseek-flash", "deepseek-v4-pro"),
    ),
    OPEN_AI(
        endpoint = "https://api.openai.com/v1/chat/completions",
        defaultModel = "gpt-5.4-mini",
        recommendedModels = listOf("gpt-5.4-mini", "gpt-5-mini", "gpt-6.2-sol"),
    ),
    CLAUDE(
        endpoint = "https://api.anthropic.com/v1/chat/completions",
        defaultModel = "claude-sonnet-5-5",
        recommendedModels = listOf("claude-sonnet-5-5", "claude-haiku-5-5", "claude-opus-5-5"),
    ),
    GEMINI(
        endpoint = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        defaultModel = "gemini-helium",
        recommendedModels = listOf("gemini-helium", "gemini-4-hydrogen", "gemini-3.8-flash"),
    ),
    OPEN_ROUTER(
        endpoint = "https://openrouter.ai/api/v1/chat/completions",
        defaultModel = "deepseek/deepseek-v4.1-flash",
        recommendedModels = listOf(
            "deepseek/deepseek-v4.1-flash",
            "anthropic/claude-sonnet-5-5",
            "openai/gpt-5.4-mini",
        ),
    ),
    QWEN(
        endpoint = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions",
        defaultModel = "qwen-plus",
        recommendedModels = listOf("qwen-plus", "qwen-flash", "qwen4-max"),
    ),
    ZHIPU(
        endpoint = "https://open.bigmodel.cn/api/paas/v4/chat/completions",
        defaultModel = "glm-5.3-flash",
        recommendedModels = listOf("glm-5.3-flash", "glm-5.3", "glm-5.4"),
    ),
    KIMI(
        endpoint = "https://api.moonshot.ai/v1/chat/completions",
        defaultModel = "kimi-k3.1-pro",
        recommendedModels = listOf("kimi-k3.1-pro", "kimi-k3.1-pro-highspeed", "kimi-k3"),
    ),
    XAI(
        endpoint = "https://api.x.ai/v1/chat/completions",
        defaultModel = "grok-4.7",
        recommendedModels = listOf("grok-4.7", "grok-4.6", "grok-4.20"),
    ),
    SILICON_FLOW(
        endpoint = "https://api.siliconflow.cn/v1/chat/completions",
        defaultModel = "Pro/zai-org/GLM-5.1",
        recommendedModels = listOf("Pro/zai-org/GLM-5.1", "deepseek-ai/DeepSeek-V4.1-Flash", "Qwen/Qwen3.5-4B"),
    ),
    CUSTOM(
        endpoint = "",
        defaultModel = "",
        recommendedModels = emptyList(),
    );

    companion object {
        fun forEndpoint(url: String): AiModelProvider =
            entries.firstOrNull { it.endpoint == url.trim() } ?: CUSTOM
    }
}

internal enum class AiRequestErrorKind {
    AUTH,
    RISK_CONTROL,
    RATE_LIMIT,
    NOT_FOUND,
    BAD_REQUEST,
    SERVER,
    REDIRECT,
    TIMEOUT,
    EMPTY_ANSWER,
    BUDGET_EXCEEDED,
    GENERIC,
}

internal enum class AiConfigErrorKind {
    INVALID_URL,
    INSECURE_PUBLIC_HTTP,
    EMPTY_MODEL,
    EMPTY_KEY,
    KEYSTORE_FAILED,
}

internal class AiConfigException(val kind: AiConfigErrorKind) : IllegalArgumentException(kind.name)

internal class AiHttpError(val code: Int, val businessCode: Int? = null) : IOException("HTTP $code")

internal class AiEmptyAnswerException : IOException("Empty answer")

internal class AiBudgetExceededException(message: String) : IllegalArgumentException(message)

internal data class AiImageAttachment(
    val mimeType: String = "image/jpeg",
    val base64Data: String,
    val width: Int,
    val height: Int,
    val byteSize: Int,
    val label: String = "",
) {
    fun toDataUrl(): String = "data:$mimeType;base64,$base64Data"
}

internal data class AiChatMessage(
    val role: String,
    val content: String,
    val attachments: List<AiImageAttachment> = emptyList(),
)

internal data class AiTextBudget(
    val maxInputChars: Int = 24_000,
    val maxAnswerChars: Int = 16_384,
    val maxEventBytes: Long = 256L * 1024,
    val maxOutputTokens: Int? = null,
    val maxImages: Int = 2,
    val maxSingleImageBytes: Int = 400 * 1024,
    val maxTotalImageBytes: Int = 700 * 1024,
)

internal enum class AiModelVendor(
    val displayName: String,
    val shortBadge: String,
    val brandColorArgb: Long,
) {
    DEEPSEEK("DeepSeek", "DS", 0xFF4D6BFE),
    OPENAI("OpenAI", "OA", 0xFF10A37F),
    ANTHROPIC("Anthropic", "CL", 0xFFD97757),
    GOOGLE("Google", "GM", 0xFF4285F4),
    OPENROUTER("OpenRouter", "OR", 0xFF6366F1),
    QWEN("通义千问", "QW", 0xFF615CED),
    ZHIPU("智谱 AI", "ZP", 0xFF2563EB),
    MOONSHOT("Moonshot", "KM", 0xFF1F2937),
    XAI("xAI", "xA", 0xFF111827),
    SILICONFLOW("硅基流动", "SF", 0xFF7C3AED),
    META("Meta", "MT", 0xFF0668E1),
    MISTRAL("Mistral", "MS", 0xFFF97316),
    OLLAMA("Ollama", "OL", 0xFF18181B),
    CUSTOM("自定义", "AI", 0xFF64748B),
}

internal fun AiModelProvider.toVendor(): AiModelVendor = when (this) {
    AiModelProvider.DEEPSEEK -> AiModelVendor.DEEPSEEK
    AiModelProvider.OPEN_AI -> AiModelVendor.OPENAI
    AiModelProvider.CLAUDE -> AiModelVendor.ANTHROPIC
    AiModelProvider.GEMINI -> AiModelVendor.GOOGLE
    AiModelProvider.OPEN_ROUTER -> AiModelVendor.OPENROUTER
    AiModelProvider.QWEN -> AiModelVendor.QWEN
    AiModelProvider.ZHIPU -> AiModelVendor.ZHIPU
    AiModelProvider.KIMI -> AiModelVendor.MOONSHOT
    AiModelProvider.XAI -> AiModelVendor.XAI
    AiModelProvider.SILICON_FLOW -> AiModelVendor.SILICONFLOW
    AiModelProvider.CUSTOM -> AiModelVendor.CUSTOM
}

/**
 * 根据模型编号（含 OpenRouter / SiliconFlow 等带命名空间的编号）推断真实厂商，用于展示厂家 Logo 与归属。
 */
internal fun inferAiModelVendor(
    modelId: String,
    fallbackProvider: AiModelProvider = AiModelProvider.CUSTOM,
): AiModelVendor {
    val raw = modelId.trim().lowercase(Locale.ROOT)
    if (raw.isEmpty()) return fallbackProvider.toVendor()
    val slashParts = raw.split('/')
    val namespace = if (slashParts.size >= 2) slashParts[slashParts.size - 2] else ""
    val leaf = slashParts.last()

    return when {
        namespace.contains("openai") || leaf.startsWith("gpt-") || leaf.startsWith("chatgpt") ||
            leaf.startsWith("o1") || leaf.startsWith("o3") || leaf.startsWith("o4") -> AiModelVendor.OPENAI
        namespace.contains("anthropic") || leaf.startsWith("claude") -> AiModelVendor.ANTHROPIC
        namespace.contains("google") || leaf.startsWith("gemini") || leaf.startsWith("gemma") -> AiModelVendor.GOOGLE
        namespace.contains("deepseek") || leaf.startsWith("deepseek") -> AiModelVendor.DEEPSEEK
        namespace.contains("qwen") || leaf.startsWith("qwen") || leaf.startsWith("qwq") -> AiModelVendor.QWEN
        namespace.contains("zhipu") || namespace.contains("zai-org") || namespace.contains("thudm") ||
            leaf.startsWith("glm-") || leaf.startsWith("cogvlm") -> AiModelVendor.ZHIPU
        namespace.contains("moonshot") || leaf.startsWith("kimi") || leaf.startsWith("moonshot") -> AiModelVendor.MOONSHOT
        namespace.contains("x-ai") || namespace.contains("xai") || leaf.startsWith("grok") -> AiModelVendor.XAI
        namespace.contains("meta") || leaf.startsWith("llama") -> AiModelVendor.META
        namespace.contains("mistral") || leaf.startsWith("mistral") || leaf.startsWith("pixtral") || leaf.startsWith("ministral") -> AiModelVendor.MISTRAL
        namespace.contains("ollama") || leaf.contains("ollama") -> AiModelVendor.OLLAMA
        else -> fallbackProvider.toVendor()
    }
}

/**
 * 结合端点地址（如本地 Ollama 11434 端口）与模型编号推断厂商，供服务商卡片展示准确 Logo。
 */
internal fun inferAiProviderSlotVendor(
    provider: AiModelProvider,
    endpoint: String,
    modelId: String = "",
): AiModelVendor {
    if (provider == AiModelProvider.CUSTOM && isLocalAiHttpEndpoint(endpoint)) {
        val port = endpoint.trim().removeSuffix("#").toHttpUrlOrNull()?.port
        if (port == 11434) return AiModelVendor.OLLAMA
    }
    return if (provider == AiModelProvider.CUSTOM && modelId.isNotBlank()) {
        inferAiModelVendor(modelId, provider)
    } else {
        provider.toVendor()
    }
}

/**
 * 启发式判断常见模型编号是否支持多模态视觉输入；返回 null 表示未知（允许用户尝试并由服务端决定）。
 */
internal fun inferModelSupportsVision(modelId: String): Boolean? {
    val lower = modelId.trim().lowercase(Locale.ROOT)
    if (lower.isEmpty()) return null
    val leaf = lower.substringAfterLast('/')
    return when {
        leaf.contains("-vl") || leaf.contains("vision") || leaf.contains("omni") ||
            leaf.startsWith("pixtral") || leaf.startsWith("llava") || leaf.startsWith("cogvlm") ||
            leaf.startsWith("gpt-4o") || leaf.startsWith("gpt-4.1") || leaf.startsWith("gpt-5") || leaf.startsWith("gpt-6") ||
            leaf.startsWith("claude-3") || leaf.startsWith("claude-4") || leaf.startsWith("claude-sonnet") ||
            leaf.startsWith("claude-opus") || leaf.startsWith("claude-haiku") ||
            leaf.startsWith("gemini") || leaf.startsWith("grok-4") || leaf.startsWith("glm-4v") || leaf.startsWith("glm-5") -> true
        leaf.startsWith("deepseek-chat") || leaf.startsWith("deepseek-reasoner") ||
            leaf.startsWith("deepseek-r1") || leaf.startsWith("deepseek-v3") ||
            leaf.startsWith("o1-mini") || leaf.startsWith("text-embedding") -> false
        else -> null
    }
}

internal enum class AiReasoningEffort(
    val wireValue: String?,
    val label: String,
    val shortLabel: String,
    val description: String,
) {
    AUTO(null, "模型默认", "默认", "不附加额外思考参数，完全由服务端决定"),
    OFF("none", "关闭思考", "关闭", "关闭显式推理链，响应更快且更省 Token"),
    LOW("low", "轻度思考", "轻度", "简短思考后快速给出回答"),
    MEDIUM("medium", "均衡思考", "均衡", "兼顾推理质量与响应速度"),
    HIGH("high", "深度思考", "深度", "更充分地拆解复杂问题与多步规划"),
    MAX("max", "极深思考", "极深", "分配最高思考预算，适合高难度分析"),
}

internal enum class AiReasoningWireDialect {
    OPENAI_EFFORT,
    DEEPSEEK_THINKING,
    ANTHROPIC_COMPAT_EFFORT,
    GEMINI_COMPAT_EFFORT,
    OPENROUTER_REASONING_OBJ,
    DASHSCOPE_ENABLE_THINKING,
    ZHIPU_THINKING,
    MOONSHOT_KIMI,
    XAI_EFFORT,
    SILICONFLOW_ENABLE_THINKING,
    OLLAMA_THINK,
}

internal data class AiReasoningControlProfile(
    val dialect: AiReasoningWireDialect,
    val supportedEfforts: List<AiReasoningEffort>,
    val officialParamSummary: String,
    val supportsOff: Boolean,
)

private fun isKimiAlwaysThinkingModel(modelId: String): Boolean {
    val leaf = modelId.trim().lowercase(Locale.ROOT).substringAfterLast('/')
    return leaf.startsWith("kimi-k3")
}

internal fun resolveAiReasoningDialect(
    provider: AiModelProvider,
    endpoint: String,
    modelId: String = "",
): AiReasoningWireDialect {
    val host = endpoint.trim().removeSuffix("#").toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT).orEmpty()
    return when {
        host.contains("deepseek.com") -> AiReasoningWireDialect.DEEPSEEK_THINKING
        host.contains("openai.com") -> AiReasoningWireDialect.OPENAI_EFFORT
        host.contains("anthropic.com") -> AiReasoningWireDialect.ANTHROPIC_COMPAT_EFFORT
        host.contains("generativelanguage.googleapis.com") -> AiReasoningWireDialect.GEMINI_COMPAT_EFFORT
        host.contains("openrouter.ai") -> AiReasoningWireDialect.OPENROUTER_REASONING_OBJ
        host.contains("dashscope.aliyuncs.com") -> AiReasoningWireDialect.DASHSCOPE_ENABLE_THINKING
        host.contains("bigmodel.cn") -> AiReasoningWireDialect.ZHIPU_THINKING
        host.contains("moonshot.") -> AiReasoningWireDialect.MOONSHOT_KIMI
        host.contains("api.x.ai") || host == "x.ai" -> AiReasoningWireDialect.XAI_EFFORT
        host.contains("siliconflow.") -> AiReasoningWireDialect.SILICONFLOW_ENABLE_THINKING
        isLocalAiHttpEndpoint(endpoint) && endpoint.trim().removeSuffix("#").toHttpUrlOrNull()?.port == 11434 ->
            AiReasoningWireDialect.OLLAMA_THINK
        else -> when (provider) {
            AiModelProvider.DEEPSEEK -> AiReasoningWireDialect.DEEPSEEK_THINKING
            AiModelProvider.OPEN_AI -> AiReasoningWireDialect.OPENAI_EFFORT
            AiModelProvider.CLAUDE -> AiReasoningWireDialect.ANTHROPIC_COMPAT_EFFORT
            AiModelProvider.GEMINI -> AiReasoningWireDialect.GEMINI_COMPAT_EFFORT
            AiModelProvider.OPEN_ROUTER -> AiReasoningWireDialect.OPENROUTER_REASONING_OBJ
            AiModelProvider.QWEN -> AiReasoningWireDialect.DASHSCOPE_ENABLE_THINKING
            AiModelProvider.ZHIPU -> AiReasoningWireDialect.ZHIPU_THINKING
            AiModelProvider.KIMI -> AiReasoningWireDialect.MOONSHOT_KIMI
            AiModelProvider.XAI -> AiReasoningWireDialect.XAI_EFFORT
            AiModelProvider.SILICON_FLOW -> AiReasoningWireDialect.SILICONFLOW_ENABLE_THINKING
            AiModelProvider.CUSTOM -> when (inferAiModelVendor(modelId, provider)) {
                AiModelVendor.DEEPSEEK -> AiReasoningWireDialect.DEEPSEEK_THINKING
                AiModelVendor.ANTHROPIC -> AiReasoningWireDialect.ANTHROPIC_COMPAT_EFFORT
                AiModelVendor.GOOGLE -> AiReasoningWireDialect.GEMINI_COMPAT_EFFORT
                AiModelVendor.QWEN -> AiReasoningWireDialect.DASHSCOPE_ENABLE_THINKING
                AiModelVendor.ZHIPU -> AiReasoningWireDialect.ZHIPU_THINKING
                AiModelVendor.MOONSHOT -> AiReasoningWireDialect.MOONSHOT_KIMI
                AiModelVendor.XAI -> AiReasoningWireDialect.XAI_EFFORT
                AiModelVendor.OLLAMA -> AiReasoningWireDialect.OLLAMA_THINK
                else -> AiReasoningWireDialect.OPENAI_EFFORT
            }
        }
    }
}

/**
 * 依据各服务商官方文档返回该模型支持的思考强度选项与底层协议参数说明。
 */
internal fun resolveAiReasoningControlProfile(
    provider: AiModelProvider,
    endpoint: String,
    modelId: String = "",
): AiReasoningControlProfile {
    val dialect = resolveAiReasoningDialect(provider, endpoint, modelId)
    val all = AiReasoningEffort.entries
    val noOff = listOf(
        AiReasoningEffort.AUTO,
        AiReasoningEffort.LOW,
        AiReasoningEffort.MEDIUM,
        AiReasoningEffort.HIGH,
        AiReasoningEffort.MAX,
    )
    return when (dialect) {
        AiReasoningWireDialect.DEEPSEEK_THINKING -> AiReasoningControlProfile(
            dialect = dialect,
            supportedEfforts = all,
            officialParamSummary = "DeepSeek 官方参数：thinking.type / reasoning_effort (low/high/max)",
            supportsOff = true,
        )
        AiReasoningWireDialect.OPENAI_EFFORT -> AiReasoningControlProfile(
            dialect = dialect,
            supportedEfforts = all,
            officialParamSummary = "OpenAI 官方参数：reasoning_effort (none/low/medium/high/xhigh)",
            supportsOff = true,
        )
        AiReasoningWireDialect.ANTHROPIC_COMPAT_EFFORT -> AiReasoningControlProfile(
            dialect = dialect,
            supportedEfforts = noOff,
            officialParamSummary = "Anthropic 兼容参数：reasoning_effort (low/medium/high/max)",
            supportsOff = false,
        )
        AiReasoningWireDialect.GEMINI_COMPAT_EFFORT -> AiReasoningControlProfile(
            dialect = dialect,
            supportedEfforts = listOf(
                AiReasoningEffort.AUTO,
                AiReasoningEffort.OFF,
                AiReasoningEffort.LOW,
                AiReasoningEffort.MEDIUM,
                AiReasoningEffort.HIGH,
            ),
            officialParamSummary = "Google Gemini 兼容参数：reasoning_effort (none/low/medium/high)",
            supportsOff = true,
        )
        AiReasoningWireDialect.OPENROUTER_REASONING_OBJ -> AiReasoningControlProfile(
            dialect = dialect,
            supportedEfforts = all,
            officialParamSummary = "OpenRouter 官方参数：reasoning.effort (none/low/medium/high/xhigh)",
            supportsOff = true,
        )
        AiReasoningWireDialect.DASHSCOPE_ENABLE_THINKING -> AiReasoningControlProfile(
            dialect = dialect,
            supportedEfforts = all,
            officialParamSummary = "阿里云百炼 DashScope 官方参数：enable_thinking + thinking_budget",
            supportsOff = true,
        )
        AiReasoningWireDialect.ZHIPU_THINKING -> AiReasoningControlProfile(
            dialect = dialect,
            supportedEfforts = all,
            officialParamSummary = "智谱 BigModel 官方参数：thinking.type + reasoning_effort",
            supportsOff = true,
        )
        AiReasoningWireDialect.MOONSHOT_KIMI -> {
            val alwaysOn = isKimiAlwaysThinkingModel(modelId)
            AiReasoningControlProfile(
                dialect = dialect,
                supportedEfforts = if (alwaysOn) noOff else all,
                officialParamSummary = if (alwaysOn) {
                    "Moonshot Kimi K3 官方参数：reasoning_effort (low/medium/high/max)"
                } else {
                    "Moonshot Kimi 官方参数：thinking.type / reasoning_effort"
                },
                supportsOff = !alwaysOn,
            )
        }
        AiReasoningWireDialect.XAI_EFFORT -> AiReasoningControlProfile(
            dialect = dialect,
            supportedEfforts = noOff,
            officialParamSummary = "xAI Grok 官方参数：reasoning_effort (low/medium/high/xhigh)",
            supportsOff = false,
        )
        AiReasoningWireDialect.SILICONFLOW_ENABLE_THINKING -> AiReasoningControlProfile(
            dialect = dialect,
            supportedEfforts = all,
            officialParamSummary = "硅基流动官方参数：enable_thinking + thinking_budget",
            supportsOff = true,
        )
        AiReasoningWireDialect.OLLAMA_THINK -> AiReasoningControlProfile(
            dialect = dialect,
            supportedEfforts = all,
            officialParamSummary = "Ollama 本地参数：think (true/false) + reasoning_effort",
            supportsOff = true,
        )
    }
}

/**
 * 按对应服务商官方文档将用户选择的思考强度写入 Chat Completions 请求体；
 * 返回 true 表示实际写入了思考控制字段（供 400/422 兼容自动回退判断）。
 */
internal fun JsonObjectBuilder.appendProviderReasoningParams(
    provider: AiModelProvider,
    endpoint: String,
    model: String,
    effort: AiReasoningEffort,
): Boolean {
    if (effort == AiReasoningEffort.AUTO) return false
    val dialect = resolveAiReasoningDialect(provider, endpoint, model)
    when (dialect) {
        AiReasoningWireDialect.DEEPSEEK_THINKING -> when (effort) {
            AiReasoningEffort.OFF -> putJsonObject("thinking") { put("type", "disabled") }
            AiReasoningEffort.LOW -> put("reasoning_effort", "low")
            AiReasoningEffort.MEDIUM -> putJsonObject("thinking") { put("type", "enabled") }
            AiReasoningEffort.HIGH -> put("reasoning_effort", "high")
            AiReasoningEffort.MAX -> put("reasoning_effort", "max")
            AiReasoningEffort.AUTO -> return false
        }
        AiReasoningWireDialect.OPENAI_EFFORT -> when (effort) {
            AiReasoningEffort.OFF -> put("reasoning_effort", "none")
            AiReasoningEffort.LOW -> put("reasoning_effort", "low")
            AiReasoningEffort.MEDIUM -> put("reasoning_effort", "medium")
            AiReasoningEffort.HIGH -> put("reasoning_effort", "high")
            AiReasoningEffort.MAX -> put("reasoning_effort", "xhigh")
            AiReasoningEffort.AUTO -> return false
        }
        AiReasoningWireDialect.ANTHROPIC_COMPAT_EFFORT -> when (effort) {
            AiReasoningEffort.OFF -> return false
            AiReasoningEffort.LOW -> put("reasoning_effort", "low")
            AiReasoningEffort.MEDIUM -> put("reasoning_effort", "medium")
            AiReasoningEffort.HIGH -> put("reasoning_effort", "high")
            AiReasoningEffort.MAX -> put("reasoning_effort", "max")
            AiReasoningEffort.AUTO -> return false
        }
        AiReasoningWireDialect.GEMINI_COMPAT_EFFORT -> when (effort) {
            AiReasoningEffort.OFF -> put("reasoning_effort", "none")
            AiReasoningEffort.LOW -> put("reasoning_effort", "low")
            AiReasoningEffort.MEDIUM -> put("reasoning_effort", "medium")
            AiReasoningEffort.HIGH, AiReasoningEffort.MAX -> put("reasoning_effort", "high")
            AiReasoningEffort.AUTO -> return false
        }
        AiReasoningWireDialect.OPENROUTER_REASONING_OBJ -> putJsonObject("reasoning") {
            when (effort) {
                AiReasoningEffort.OFF -> {
                    put("effort", "none")
                    put("exclude", true)
                }
                AiReasoningEffort.LOW -> put("effort", "low")
                AiReasoningEffort.MEDIUM -> put("effort", "medium")
                AiReasoningEffort.HIGH -> put("effort", "high")
                AiReasoningEffort.MAX -> put("effort", "xhigh")
                AiReasoningEffort.AUTO -> Unit
            }
        }
        AiReasoningWireDialect.DASHSCOPE_ENABLE_THINKING -> when (effort) {
            AiReasoningEffort.OFF -> put("enable_thinking", false)
            AiReasoningEffort.LOW -> {
                put("enable_thinking", true)
                put("thinking_budget", 2048)
            }
            AiReasoningEffort.MEDIUM -> {
                put("enable_thinking", true)
                put("thinking_budget", 8192)
            }
            AiReasoningEffort.HIGH -> {
                put("enable_thinking", true)
                put("thinking_budget", 24576)
            }
            AiReasoningEffort.MAX -> {
                put("enable_thinking", true)
                put("thinking_budget", 38912)
            }
            AiReasoningEffort.AUTO -> return false
        }
        AiReasoningWireDialect.ZHIPU_THINKING -> when (effort) {
            AiReasoningEffort.OFF -> putJsonObject("thinking") { put("type", "disabled") }
            AiReasoningEffort.LOW -> {
                putJsonObject("thinking") { put("type", "enabled") }
                put("reasoning_effort", "low")
            }
            AiReasoningEffort.MEDIUM -> {
                putJsonObject("thinking") { put("type", "enabled") }
                put("reasoning_effort", "medium")
            }
            AiReasoningEffort.HIGH -> {
                putJsonObject("thinking") { put("type", "enabled") }
                put("reasoning_effort", "high")
            }
            AiReasoningEffort.MAX -> {
                putJsonObject("thinking") { put("type", "enabled") }
                put("reasoning_effort", "max")
            }
            AiReasoningEffort.AUTO -> return false
        }
        AiReasoningWireDialect.MOONSHOT_KIMI -> {
            val alwaysOn = isKimiAlwaysThinkingModel(model)
            when (effort) {
                AiReasoningEffort.OFF -> {
                    if (alwaysOn) put("reasoning_effort", "low")
                    else putJsonObject("thinking") { put("type", "disabled") }
                }
                AiReasoningEffort.LOW -> put("reasoning_effort", "low")
                AiReasoningEffort.MEDIUM -> put("reasoning_effort", "medium")
                AiReasoningEffort.HIGH -> put("reasoning_effort", "high")
                AiReasoningEffort.MAX -> put("reasoning_effort", "max")
                AiReasoningEffort.AUTO -> return false
            }
        }
        AiReasoningWireDialect.XAI_EFFORT -> when (effort) {
            AiReasoningEffort.OFF -> return false
            AiReasoningEffort.LOW -> put("reasoning_effort", "low")
            AiReasoningEffort.MEDIUM -> put("reasoning_effort", "medium")
            AiReasoningEffort.HIGH -> put("reasoning_effort", "high")
            AiReasoningEffort.MAX -> put("reasoning_effort", "xhigh")
            AiReasoningEffort.AUTO -> return false
        }
        AiReasoningWireDialect.SILICONFLOW_ENABLE_THINKING -> when (effort) {
            AiReasoningEffort.OFF -> put("enable_thinking", false)
            AiReasoningEffort.LOW -> {
                put("enable_thinking", true)
                put("thinking_budget", 2048)
            }
            AiReasoningEffort.MEDIUM -> {
                put("enable_thinking", true)
                put("thinking_budget", 8192)
            }
            AiReasoningEffort.HIGH -> {
                put("enable_thinking", true)
                put("thinking_budget", 16384)
            }
            AiReasoningEffort.MAX -> {
                put("enable_thinking", true)
                put("thinking_budget", 32768)
            }
            AiReasoningEffort.AUTO -> return false
        }
        AiReasoningWireDialect.OLLAMA_THINK -> when (effort) {
            AiReasoningEffort.OFF -> put("think", false)
            AiReasoningEffort.LOW -> {
                put("think", true)
                put("reasoning_effort", "low")
            }
            AiReasoningEffort.MEDIUM -> {
                put("think", true)
                put("reasoning_effort", "medium")
            }
            AiReasoningEffort.HIGH, AiReasoningEffort.MAX -> {
                put("think", true)
                put("reasoning_effort", "high")
            }
            AiReasoningEffort.AUTO -> return false
        }
    }
    return true
}

internal fun shouldOmitTemperatureForReasoning(
    provider: AiModelProvider,
    endpoint: String,
    model: String,
    effort: AiReasoningEffort,
): Boolean {
    if (usesMaxCompletionTokensForModel(model)) return true
    val dialect = resolveAiReasoningDialect(provider, endpoint, model)
    if (dialect == AiReasoningWireDialect.DEEPSEEK_THINKING && effort != AiReasoningEffort.OFF) {
        return true
    }
    return false
}

internal enum class AiTemperaturePreset(
    val temperature: Double?,
    val label: String,
) {
    DEFAULT(null, "模型默认"),
    PRECISE(0.2, "精准严谨"),
    BALANCED(0.7, "均衡自然"),
    CREATIVE(1.0, "发散创意"),
}

internal fun inferModelSupportsReasoning(modelId: String): Boolean {
    val leaf = modelId.trim().lowercase(Locale.ROOT).substringAfterLast('/')
    if (leaf.isEmpty()) return false
    return leaf.contains("reasoner") || leaf.contains("-r1") || leaf.contains("thinking") ||
        leaf.startsWith("o1") || leaf.startsWith("o3") || leaf.startsWith("o4") ||
        leaf.startsWith("gpt-5") || leaf.startsWith("gpt-6") ||
        leaf.startsWith("qwq") || leaf.contains("qwen3") || leaf.contains("qwen4") ||
        leaf.startsWith("claude-sonnet-4") || leaf.startsWith("claude-sonnet-5") ||
        leaf.startsWith("claude-opus-4") || leaf.startsWith("claude-opus-5") ||
        leaf.startsWith("gemini-2.5") || leaf.startsWith("gemini-3") || leaf.startsWith("gemini-4") ||
        leaf.startsWith("gemini-helium") || leaf.startsWith("grok-4") ||
        leaf.startsWith("deepseek-flash") || leaf.startsWith("deepseek-v4") ||
        leaf.startsWith("kimi-k3") || leaf.startsWith("glm-5")
}

internal fun describeAiModelCapabilities(
    modelId: String,
    endpoint: String = "",
    provider: AiModelProvider = AiModelProvider.forEndpoint(endpoint),
): List<String> = buildList {
    val spec = resolveAiModelNativeSpec(modelId = modelId, provider = provider, endpoint = endpoint)
    spec.contextWindowLabel?.let { add("${it} 上下文") }
    if (AiModelFeature.VISION in spec.features) add("视觉多模态")
    if (AiModelFeature.REASONING in spec.features) add("深度思考")
    if (AiModelFeature.TOOLS in spec.features) add("原生工具")
    if (AiModelFeature.AUDIO in spec.features) add("音频理解")
    if (AiModelFeature.VIDEO in spec.features) add("视频理解")
    if (AiModelFeature.DOCUMENT in spec.features) add("文档理解")
    if (AiModelFeature.STRUCTURED_OUTPUT in spec.features) add("结构化输出")
    if (AiModelFeature.CONTEXT_CACHING in spec.features) add("上下文缓存")
    if (AiModelFeature.WEB_SEARCH in spec.features) add("原生联网")
}

@Serializable
internal data class AiTokenUsage(
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = 0,
    val cachedPromptTokens: Int = 0,
    val cacheCreationTokens: Int = 0,
    val reasoningTokens: Int = 0,
    val hasCacheMetrics: Boolean = false,
) {
    val effectiveTotalTokens: Int
        get() = if (totalTokens > 0) totalTokens else promptTokens + completionTokens

    val hasAnyData: Boolean
        get() = promptTokens > 0 || completionTokens > 0 || totalTokens > 0

    /** 提示词缓存命中率（0..100）。仅当有 promptTokens 且服务端返回缓存指标或命中数 > 0 时非空。 */
    val cacheHitRatePercent: Int?
        get() = when {
            promptTokens <= 0 -> null
            cachedPromptTokens > 0 -> ((cachedPromptTokens.toLong() * 100L) / promptTokens.toLong()).toInt().coerceIn(0, 100)
            hasCacheMetrics -> 0
            else -> null
        }

    operator fun plus(other: AiTokenUsage?): AiTokenUsage {
        if (other == null || !other.hasAnyData) return this
        if (!hasAnyData) return other
        return AiTokenUsage(
            promptTokens = promptTokens + other.promptTokens,
            completionTokens = completionTokens + other.completionTokens,
            totalTokens = effectiveTotalTokens + other.effectiveTotalTokens,
            cachedPromptTokens = cachedPromptTokens + other.cachedPromptTokens,
            cacheCreationTokens = cacheCreationTokens + other.cacheCreationTokens,
            reasoningTokens = reasoningTokens + other.reasoningTokens,
            hasCacheMetrics = hasCacheMetrics || other.hasCacheMetrics,
        )
    }
}

internal fun extractAiTokenUsage(root: JsonObject): AiTokenUsage? {
    val usageObj = root["usage"] as? JsonObject ?: return null
    fun JsonObject.intField(key: String): Int? =
        (get(key) as? JsonPrimitive)?.intOrNull?.takeIf { it >= 0 }

    val prompt = usageObj.intField("prompt_tokens")
        ?: usageObj.intField("input_tokens")
        ?: 0
    val completion = usageObj.intField("completion_tokens")
        ?: usageObj.intField("output_tokens")
        ?: 0
    val total = usageObj.intField("total_tokens") ?: (prompt + completion)

    val promptDetails = usageObj["prompt_tokens_details"] as? JsonObject
        ?: usageObj["input_tokens_details"] as? JsonObject
    val completionDetails = usageObj["completion_tokens_details"] as? JsonObject
        ?: usageObj["output_tokens_details"] as? JsonObject

    val cachedFromDetails = promptDetails?.intField("cached_tokens")
    val cachedDeepSeek = usageObj.intField("prompt_cache_hit_tokens")
    val cachedAnthropic = usageObj.intField("cache_read_input_tokens")
    val cacheMissDeepSeek = usageObj.intField("prompt_cache_miss_tokens")
    val cacheCreation = usageObj.intField("cache_creation_input_tokens") ?: 0
    val reasoning = completionDetails?.intField("reasoning_tokens") ?: 0

    val cached = cachedFromDetails ?: cachedDeepSeek ?: cachedAnthropic ?: 0
    val hasCacheMetrics = cachedFromDetails != null ||
        cachedDeepSeek != null ||
        cachedAnthropic != null ||
        cacheMissDeepSeek != null ||
        cacheCreation > 0

    val result = AiTokenUsage(
        promptTokens = prompt,
        completionTokens = completion,
        totalTokens = total,
        cachedPromptTokens = cached,
        cacheCreationTokens = cacheCreation,
        reasoningTokens = reasoning,
        hasCacheMetrics = hasCacheMetrics,
    )
    return result.takeIf { it.hasAnyData }
}

internal data class AiTextResponse(
    val answer: String,
    val truncated: Boolean = false,
    val reasoning: String = "",
    val usage: AiTokenUsage? = null,
)

internal fun classifyAiRequestError(error: Throwable): AiRequestErrorKind = when (error) {
    is AiHttpError -> when {
        error.businessCode == -352 || error.code == 412 -> AiRequestErrorKind.RISK_CONTROL
        error.code == 401 || error.code == 403 -> AiRequestErrorKind.AUTH
        error.code == 429 -> AiRequestErrorKind.RATE_LIMIT
        error.code == 404 -> AiRequestErrorKind.NOT_FOUND
        error.code == 400 || error.code == 422 -> AiRequestErrorKind.BAD_REQUEST
        error.code in 300..399 -> AiRequestErrorKind.REDIRECT
        error.code in 500..599 -> AiRequestErrorKind.SERVER
        else -> AiRequestErrorKind.GENERIC
    }
    is SocketTimeoutException, is InterruptedIOException -> AiRequestErrorKind.TIMEOUT
    is AiEmptyAnswerException -> AiRequestErrorKind.EMPTY_ANSWER
    is AiBudgetExceededException -> AiRequestErrorKind.BUDGET_EXCEEDED
    else -> AiRequestErrorKind.GENERIC
}

internal fun isLocalAiHost(rawHost: String): Boolean {
    return rawHost == "localhost" || rawHost == "::1" || rawHost == "127.0.0.1"
}

internal fun isLocalAiHttpEndpoint(endpoint: String): Boolean {
    val raw = endpoint.trim().let { if (it.endsWith("#") && it.indexOf('#') == it.lastIndex) it.dropLast(1) else it }
    val url = raw.toHttpUrlOrNull() ?: return false
    return !url.isHttps && url.scheme == "http" && isLocalAiHost(url.host)
}

internal fun requiresApiKeyForEndpoint(endpoint: String): Boolean = !isLocalAiHttpEndpoint(endpoint)

internal fun validateAiEndpoint(endpoint: String): String {
    val trimmed = endpoint.trim()
    val url = trimmed.toHttpUrlOrNull() ?: throw AiConfigException(AiConfigErrorKind.INVALID_URL)
    if (url.username.isNotEmpty() || url.password.isNotEmpty() || url.fragment != null || url.query != null) {
        throw AiConfigException(AiConfigErrorKind.INVALID_URL)
    }
    if (!url.isHttps && !isLocalAiHost(url.host)) {
        throw AiConfigException(AiConfigErrorKind.INSECURE_PUBLIC_HTTP)
    }
    return trimmed
}

private val versionedBasePathSuffixRegex = Regex("""(?:/v\d+(?:beta)?(?:/openai)?|/openai)$""", RegexOption.IGNORE_CASE)

/**
 * 将用户输入的 Base URL 或完整聊天地址规范化为最终 Chat Completions 请求地址：
 * - 末尾带单个 `#` 时按主流中转约定原样保留路径（去掉 `#`）；
 * - 已以 `/chat/completions` 或 `/completions` 结尾时原样保留；
 * - 根路径（如 `https://api.xxx.com`）自动补全 `/v1/chat/completions`；
 * - 版本化基路径（如 `/v1`、`/v1beta/openai`、`/paas/v4`）自动补全 `/chat/completions`；
 * - 其他自定义基路径自动补全 `/v1/chat/completions`。
 */
internal fun normalizeAiChatEndpoint(rawInput: String): String {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) throw AiConfigException(AiConfigErrorKind.INVALID_URL)
    val forceExact = trimmed.endsWith("#") && trimmed.indexOf('#') == trimmed.lastIndex
    val stripped = if (forceExact) trimmed.dropLast(1).trimEnd() else trimmed
    val validated = validateAiEndpoint(stripped)
    if (forceExact) return validated

    val url = validated.toHttpUrlOrNull() ?: throw AiConfigException(AiConfigErrorKind.INVALID_URL)
    val path = url.encodedPath.trimEnd('/')
    val normalizedPath = when {
        path.endsWith("/chat/completions") || path.endsWith("/completions") -> path
        path.isEmpty() -> "/v1/chat/completions"
        versionedBasePathSuffixRegex.containsMatchIn(path) -> "$path/chat/completions"
        else -> "$path/v1/chat/completions"
    }
    if (normalizedPath == url.encodedPath) return validated
    return url.newBuilder().encodedPath(normalizedPath).query(null).fragment(null).build().toString()
}

internal fun previewNormalizedAiChatEndpoint(rawInput: String): String? =
    runCatching { normalizeAiChatEndpoint(rawInput) }.getOrNull()

internal fun resolveAiModelsEndpoint(chatEndpoint: String): String {
    val trimmed = chatEndpoint.trim()
    val forceExact = trimmed.endsWith("#") && trimmed.indexOf('#') == trimmed.lastIndex
    val cleanInput = if (forceExact) trimmed.dropLast(1).trimEnd() else trimmed
    val validated = validateAiEndpoint(cleanInput)
    val url = validated.toHttpUrlOrNull() ?: throw AiConfigException(AiConfigErrorKind.INVALID_URL)
    val path = url.encodedPath.trimEnd('/')
    val modelsPath = when {
        path.endsWith("/chat/completions") -> path.removeSuffix("/chat/completions") + "/models"
        path.endsWith("/completions") -> path.removeSuffix("/completions") + "/models"
        path.endsWith("/models") -> path
        path.isEmpty() -> "/v1/models"
        versionedBasePathSuffixRegex.containsMatchIn(path) -> "$path/models"
        else -> "$path/v1/models"
    }
    return url.newBuilder().encodedPath(modelsPath).query(null).fragment(null).build().toString()
}

internal data class AiClipboardImportSuggestion(
    val provider: AiModelProvider? = null,
    val endpoint: String? = null,
    val apiKey: String? = null,
    val model: String? = null,
    val sourceLabel: String = "文本",
)

private val clipboardUrlRegex = Regex("""https?://[^\s"'`<>()\[\]{},;]+""", RegexOption.IGNORE_CASE)
private val clipboardLabeledKeyRegex = Regex(
    """(?i)(?:(?:openai|anthropic|deepseek|gemini|qwen|zhipu|moonshot|kimi|xai|openrouter|siliconflow)_)?(?:api[_ -]?key|apikey|token|bearer)\s*[:=\s]\s*["'`]?([A-Za-z0-9._-]{12,256})["'`]?"""
)
private val clipboardPrefixedKeyRegex = Regex(
    """\b((?:sk-ant-|sk-or-v1-|sk-proj-|sk-|xai-|gsk_|AIza)[A-Za-z0-9._-]{10,256})\b"""
)
private val clipboardModelRegex = Regex(
    """(?i)(?:^|[\s,;{])(?:(?:openai|anthropic|deepseek|gemini)_)?model(?:_id|_name)?\s*[:=]\s*["'`]?([A-Za-z0-9._:/-]{2,120})["'`]?"""
)
private val deepLinkRegex = Regex("""(?:ccswitch|bilipai)://[^\s"'`<>]+""", RegexOption.IGNORE_CASE)

internal fun maskAiApiKeyForPreview(apiKey: String): String {
    val trimmed = apiKey.trim()
    if (trimmed.isEmpty()) return "未提供（本地回环可留空）"
    if (trimmed.length <= 8) return "${trimmed.take(2)}••••"
    return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
}

private fun decodeQueryComponent(raw: String): String =
    runCatching { java.net.URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)

private fun parseQueryParams(query: String): Map<String, String> = buildMap {
    for (pair in query.split('&')) {
        if (pair.isBlank()) continue
        val idx = pair.indexOf('=')
        if (idx <= 0) continue
        val key = decodeQueryComponent(pair.substring(0, idx)).trim().lowercase(Locale.ROOT)
        val value = decodeQueryComponent(pair.substring(idx + 1)).trim()
        if (key.isNotEmpty() && value.isNotEmpty()) {
            put(key, value)
        }
    }
}

private fun inferProviderFromNameHint(rawName: String?): AiModelProvider? {
    val lower = rawName?.trim()?.lowercase(Locale.ROOT).orEmpty()
    if (lower.isEmpty()) return null
    return when {
        lower.contains("deepseek") -> AiModelProvider.DEEPSEEK
        lower.contains("openai") || lower.contains("chatgpt") -> AiModelProvider.OPEN_AI
        lower.contains("claude") || lower.contains("anthropic") -> AiModelProvider.CLAUDE
        lower.contains("gemini") || lower.contains("google") -> AiModelProvider.GEMINI
        lower.contains("openrouter") -> AiModelProvider.OPEN_ROUTER
        lower.contains("qwen") || lower.contains("dashscope") || lower.contains("通义") -> AiModelProvider.QWEN
        lower.contains("zhipu") || lower.contains("glm") || lower.contains("智谱") -> AiModelProvider.ZHIPU
        lower.contains("kimi") || lower.contains("moonshot") -> AiModelProvider.KIMI
        lower.contains("grok") || lower.contains("xai") -> AiModelProvider.XAI
        lower.contains("silicon") || lower.contains("硅基") -> AiModelProvider.SILICON_FLOW
        else -> null
    }
}

private fun parseDeepLinkAiImport(trimmed: String): AiClipboardImportSuggestion? {
    val link = deepLinkRegex.find(trimmed)?.value ?: return null
    val queryStart = link.indexOf('?')
    if (queryStart < 0 || queryStart >= link.lastIndex) return null
    val params = parseQueryParams(link.substring(queryStart + 1))
    val rawEndpoint = params["endpoint"] ?: params["baseurl"] ?: params["base_url"] ?: params["url"]
    val normalizedEndpoint = rawEndpoint?.let(::previewNormalizedAiChatEndpoint)
    val apiKey = params["apikey"] ?: params["api_key"] ?: params["key"] ?: params["token"]
    val model = params["model"] ?: params["default_model"] ?: params["model_id"]
    if (normalizedEndpoint == null && apiKey == null && model == null) return null
    val nameHint = params["provider"] ?: params["name"] ?: params["app"]
    val inferredProvider = inferProviderFromNameHint(nameHint)
        ?: inferProviderFromEndpointOrKey(normalizedEndpoint, apiKey)
    val schemeLabel = if (link.startsWith("ccswitch://", ignoreCase = true)) "CC Switch 链接" else "快捷导入链接"
    return AiClipboardImportSuggestion(
        provider = inferredProvider,
        endpoint = normalizedEndpoint,
        apiKey = apiKey,
        model = model,
        sourceLabel = schemeLabel,
    )
}

private fun parseJsonAiImport(trimmed: String): AiClipboardImportSuggestion? {
    if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null
    val root = runCatching { Json.parseToJsonElement(trimmed).jsonObject }.getOrNull() ?: return null
    fun firstString(vararg keys: String): String? = keys.firstNotNullOfOrNull { k ->
        (root[k] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotEmpty() }
    }
    val rawEndpoint = firstString("endpoint", "base_url", "baseUrl", "api_base", "apiBase", "url")
    val normalizedEndpoint = rawEndpoint?.let(::previewNormalizedAiChatEndpoint)
    val apiKey = firstString("api_key", "apiKey", "key", "token")
    val model = firstString("model", "model_id", "modelId", "default_model")
    if (normalizedEndpoint == null && apiKey == null && model == null) return null
    val nameHint = firstString("provider", "name")
    val inferredProvider = inferProviderFromNameHint(nameHint)
        ?: inferProviderFromEndpointOrKey(normalizedEndpoint, apiKey)
    return AiClipboardImportSuggestion(
        provider = inferredProvider,
        endpoint = normalizedEndpoint,
        apiKey = apiKey,
        model = model,
        sourceLabel = "JSON 配置",
    )
}

private fun inferProviderFromEndpointOrKey(
    matchedUrl: String?,
    matchedKey: String?,
): AiModelProvider? = when {
    matchedUrl != null -> {
        val preset = AiModelProvider.forEndpoint(matchedUrl)
        if (preset != AiModelProvider.CUSTOM) {
            preset
        } else {
            val host = matchedUrl.toHttpUrlOrNull()?.host.orEmpty()
            AiModelProvider.entries.firstOrNull {
                it != AiModelProvider.CUSTOM &&
                    it.endpoint.toHttpUrlOrNull()?.host.equals(host, ignoreCase = true)
            } ?: AiModelProvider.CUSTOM
        }
    }
    matchedKey != null -> when {
        matchedKey.startsWith("sk-ant-") -> AiModelProvider.CLAUDE
        matchedKey.startsWith("sk-or-") -> AiModelProvider.OPEN_ROUTER
        matchedKey.startsWith("AIza") -> AiModelProvider.GEMINI
        matchedKey.startsWith("xai-") -> AiModelProvider.XAI
        else -> null
    }
    else -> null
}

/**
 * 从剪贴板文本、JSON、.env 或 ccswitch:// / bilipai:// 深链中智能提取 Base URL / API Key / 可选 Model，
 * 仅用于弹出预览确认，绝不自动保存或外发。
 */
internal fun parseClipboardAiImport(rawText: String): AiClipboardImportSuggestion? {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty() || trimmed.length > 8_192) return null

    parseDeepLinkAiImport(trimmed)?.let { return it }
    parseJsonAiImport(trimmed)?.let { return it }

    val matchedUrl = clipboardUrlRegex.findAll(trimmed)
        .map { it.value.trimEnd('.', ',', ';', ')', ']', '}', '"', '\'', '`') }
        .firstNotNullOfOrNull { candidate -> previewNormalizedAiChatEndpoint(candidate) }

    val matchedKey = clipboardPrefixedKeyRegex.find(trimmed)?.groupValues?.get(1)
        ?: clipboardLabeledKeyRegex.find(trimmed)?.groupValues?.get(1)
            ?.takeUnless { it.startsWith("http", ignoreCase = true) }

    val matchedModel = clipboardModelRegex.find(trimmed)?.groupValues?.get(1)
        ?.takeUnless { it.startsWith("http", ignoreCase = true) }

    if (matchedUrl == null && matchedKey == null && matchedModel == null) return null

    val isEnvStyle = trimmed.contains("_API_KEY=", ignoreCase = true) ||
        trimmed.contains("_BASE_URL=", ignoreCase = true) ||
        trimmed.lines().any { it.trimStart().startsWith("export ", ignoreCase = true) }

    return AiClipboardImportSuggestion(
        provider = inferProviderFromEndpointOrKey(matchedUrl, matchedKey),
        endpoint = matchedUrl,
        apiKey = matchedKey,
        model = matchedModel,
        sourceLabel = if (isEnvStyle) "环境变量" else "剪贴板文本",
    )
}

internal fun parseAiModelsResponse(payload: String, maxCount: Int = 120): List<String> =
    parseAiModelsWithMetadata(payload, maxCount).map { it.id }

internal fun usesMaxCompletionTokensForModel(model: String): Boolean {
    val normalized = model.trim().lowercase(Locale.ROOT)
    return normalized.startsWith("gpt-5") ||
        normalized.startsWith("gpt-6") ||
        normalized.startsWith("o1") ||
        normalized.startsWith("o3") ||
        normalized.startsWith("o4")
}

internal fun buildAiPingRequestBody(model: String): JsonObject = buildJsonObject {
    put("model", model)
    put("stream", false)
    if (usesMaxCompletionTokensForModel(model)) {
        put("max_completion_tokens", 16)
    } else {
        put("max_tokens", 16)
    }
    putJsonArray("messages") {
        addJsonObject {
            put("role", "user")
            put("content", "ping")
        }
    }
}

internal fun buildAiChatRequestBody(
    model: String,
    messages: List<AiChatMessage>,
    stream: Boolean = true,
    maxOutputTokens: Int? = null,
    reasoningEffort: AiReasoningEffort = AiReasoningEffort.AUTO,
    temperaturePreset: AiTemperaturePreset = AiTemperaturePreset.DEFAULT,
    provider: AiModelProvider = AiModelProvider.CUSTOM,
    endpoint: String = "",
): JsonObject = buildJsonObject {
    put("model", model)
    put("stream", stream)
    if (stream) {
        putJsonObject("stream_options") {
            put("include_usage", true)
        }
    }
    appendProviderReasoningParams(
        provider = provider,
        endpoint = endpoint,
        model = model,
        effort = reasoningEffort,
    )
    if (temperaturePreset.temperature != null &&
        !shouldOmitTemperatureForReasoning(provider, endpoint, model, reasoningEffort)
    ) {
        put("temperature", temperaturePreset.temperature)
    }
    if (maxOutputTokens != null && maxOutputTokens > 0) {
        if (usesMaxCompletionTokensForModel(model)) {
            put("max_completion_tokens", maxOutputTokens)
        } else {
            put("max_tokens", maxOutputTokens)
        }
    }
    putJsonArray("messages") {
        for (message in messages) {
            addJsonObject {
                put("role", message.role)
                if (message.attachments.isEmpty()) {
                    put("content", message.content)
                } else {
                    putJsonArray("content") {
                        if (message.content.isNotBlank()) {
                            addJsonObject {
                                put("type", "text")
                                put("text", message.content)
                            }
                        }
                        for (image in message.attachments) {
                            addJsonObject {
                                put("type", "image_url")
                                put("image_url", buildJsonObject {
                                    put("url", image.toDataUrl())
                                    put("detail", "auto")
                                })
                            }
                        }
                    }
                }
            }
        }
    }
}

private val aiCredentialPattern = Regex(
    """(?i)(?:(?<![a-z0-9_])(?:sessdata|bili_jct|cookie|authorization|access[_-]?(?:token|key)|refresh[_-]?token|api[_ -]?key|password|token)["']?\s*[:=]\s*["']?[^\s"']+|(?<![a-z0-9_])bearer\s+\S+|(?<![a-z0-9_])sk-[a-z0-9_-]{10,}|-----BEGIN [A-Z ]*PRIVATE KEY-----)"""
)

internal fun containsSensitiveAiSecret(vararg texts: String): Boolean =
    texts.any { it.isNotEmpty() && aiCredentialPattern.containsMatchIn(it) }

internal fun containsSensitiveAiSecret(texts: Iterable<String>): Boolean =
    texts.any { it.isNotEmpty() && aiCredentialPattern.containsMatchIn(it) }

internal fun validateAiInputBudget(
    messages: List<AiChatMessage>,
    budget: AiTextBudget,
) {
    val totalChars = messages.sumOf { it.content.length }
    if (totalChars > budget.maxInputChars) {
        throw AiBudgetExceededException("请求输入超出预算（$totalChars / ${budget.maxInputChars} 字符）")
    }
    val allImages = messages.flatMap { it.attachments }
    if (allImages.size > budget.maxImages) {
        throw AiBudgetExceededException("单次最多附带 ${budget.maxImages} 张图片（当前 ${allImages.size} 张）")
    }
    var totalImageBytes = 0
    for (img in allImages) {
        if (img.byteSize > budget.maxSingleImageBytes) {
            throw AiBudgetExceededException("单张图片体积超出限制（${img.byteSize / 1024} KB）")
        }
        totalImageBytes += img.byteSize
    }
    if (totalImageBytes > budget.maxTotalImageBytes) {
        throw AiBudgetExceededException("图片总体积超出预算（${totalImageBytes / 1024} KB）")
    }
}

private fun parseAiPayloadRoot(payload: String): JsonObject {
    val json = Json.parseToJsonElement(payload).jsonObject
    if ("error" in json) throw IOException("Provider error")
    return json
}

private fun extractChoice(root: JsonObject): JsonObject? =
    root["choices"]?.jsonArray?.firstOrNull()?.jsonObject

private fun JsonObject.textField(objectField: String, key: String): String =
    ((get(objectField) as? JsonObject)?.get(key) as? JsonPrimitive)
        ?.takeIf { it.isString }?.content.orEmpty()

private fun JsonObject.answerText(field: String): String = textField(field, "content")

private fun JsonObject.reasoningText(field: String): String =
    textField(field, "reasoning_content").ifEmpty { textField(field, "reasoning") }

private fun JsonObject.hasReasoning(field: String): Boolean =
    reasoningText(field).isNotEmpty()

private fun isTruncatedFinishReason(reason: String?): Boolean =
    reason == "length" || reason == "content_filter"

/** Receives a single response on the OkHttp dispatcher. Never replay a billable request. */
internal fun readAiTextResponse(
    source: BufferedSource,
    isJson: Boolean,
    budget: AiTextBudget = AiTextBudget(),
    onReasoning: () -> Unit = {},
    onReasoningText: (String) -> Unit = {},
    onText: (String) -> Unit,
): AiTextResponse {
    val maxEventBytes = budget.maxEventBytes
    val maxAnswerChars = budget.maxAnswerChars
    if (isJson || source.peek().readByte() == '{'.code.toByte()) {
        if (source.request(maxEventBytes + 1)) throw IOException("Oversized response")
        val root = parseAiPayloadRoot(source.readUtf8())
        val choice = extractChoice(root)
        val usage = extractAiTokenUsage(root)
        val rawText = choice?.answerText("message").orEmpty()
        val text = sanitizeLeakedAiToolMarkup(rawText, isStreaming = false)
        val reasoning = choice?.reasoningText("message").orEmpty().take(maxAnswerChars)
        val finishReason = choice?.get("finish_reason")?.jsonPrimitive?.contentOrNull
        if (text.isBlank()) throw AiEmptyAnswerException()
        if (rawText.length > maxAnswerChars) throw IOException("Oversized answer")
        if (reasoning.isNotEmpty()) {
            onReasoning()
            onReasoningText(reasoning)
        }
        onText(text)
        return AiTextResponse(
            answer = text,
            truncated = isTruncatedFinishReason(finishReason),
            reasoning = reasoning,
            usage = usage,
        )
    }

    val answer = StringBuilder()
    val reasoningBuilder = StringBuilder()
    val event = StringBuilder()
    var seenFinishReason = false
    var truncated = false
    var usage: AiTokenUsage? = null
    var notifiedReasoning = false
    var lastUpdate = 0L
    var lastPublishedText = ""
    var publishedReasoning = 0
    var lastReasoningUpdate = 0L
    try {
        while (true) {
            val eof = source.exhausted()
            val line = when {
                eof -> ""
                source.indexOf(10.toByte(), 0L, maxEventBytes) >= 0 -> source.readUtf8Line().orEmpty()
                source.request(maxEventBytes) -> throw IOException("Oversized event")
                else -> source.readUtf8()
            }.removePrefix("\uFEFF")
            if (line.startsWith(":")) {
                if (eof) {
                    if (seenFinishReason) break else throw IOException("Interrupted stream")
                }
                continue
            }
            if (line.startsWith("data:")) {
                if (event.isNotEmpty()) event.append('\n')
                event.append(line.substring(5).removePrefix(" "))
                if (event.length > maxEventBytes) throw IOException("Oversized event")
            }
            if (line.isEmpty() && event.isNotEmpty()) {
                val payload = event.toString().trim()
                event.clear()
                if (payload == "[DONE]") break
                if (payload.isNotEmpty()) {
                    val root = parseAiPayloadRoot(payload)
                    extractAiTokenUsage(root)?.let { usage = it }
                    val choice = extractChoice(root)
                    if (choice != null) {
                        val reasoningDelta = choice.reasoningText("delta").ifEmpty { choice.reasoningText("message") }
                        if (reasoningDelta.isNotEmpty()) {
                            if (!notifiedReasoning) {
                                notifiedReasoning = true
                                onReasoning()
                            }
                            if (reasoningBuilder.length < maxAnswerChars) {
                                val remaining = maxAnswerChars - reasoningBuilder.length
                                reasoningBuilder.append(reasoningDelta.take(remaining))
                                val nowR = System.nanoTime()
                                if (reasoningBuilder.length > publishedReasoning && (publishedReasoning == 0 || nowR - lastReasoningUpdate >= 24_000_000L)) {
                                    onReasoningText(reasoningBuilder.toString())
                                    publishedReasoning = reasoningBuilder.length
                                    lastReasoningUpdate = nowR
                                }
                            }
                        }
                        val delta = choice.answerText("delta").ifEmpty { choice.answerText("message") }
                        if (answer.length + delta.length > maxAnswerChars) throw IOException("Oversized answer")
                        answer.append(delta)
                        val now = System.nanoTime()
                        if (delta.isNotEmpty() && (lastPublishedText.isEmpty() || now - lastUpdate >= 24_000_000L)) {
                            val sanitized = sanitizeLeakedAiToolMarkup(answer.toString(), isStreaming = true)
                            if (sanitized != lastPublishedText) {
                                onText(sanitized)
                                lastPublishedText = sanitized
                                lastUpdate = now
                            }
                        }
                        val reason = choice["finish_reason"]?.jsonPrimitive?.contentOrNull
                        when {
                            reason.isNullOrEmpty() -> Unit
                            reason == "stop" -> seenFinishReason = true
                            isTruncatedFinishReason(reason) -> {
                                truncated = true
                                seenFinishReason = true
                            }
                            else -> seenFinishReason = true
                        }
                    }
                }
            }
            if (eof) {
                if (seenFinishReason) break else throw IOException("Interrupted stream")
            }
        }
    } finally {
        if (reasoningBuilder.length > publishedReasoning) onReasoningText(reasoningBuilder.toString())
        val finalSanitized = sanitizeLeakedAiToolMarkup(answer.toString(), isStreaming = false)
        if (finalSanitized != lastPublishedText && (finalSanitized.isNotEmpty() || lastPublishedText.isNotEmpty())) {
            onText(finalSanitized)
        }
    }
    val finalAnswer = sanitizeLeakedAiToolMarkup(answer.toString(), isStreaming = false)
    if (finalAnswer.isBlank()) throw AiEmptyAnswerException()
    return AiTextResponse(
        answer = finalAnswer,
        truncated = truncated,
        reasoning = reasoningBuilder.toString(),
        usage = usage,
    )
}
