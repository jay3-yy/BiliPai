package com.android.purebilibili.core.ai

import java.io.IOException
import java.net.URLEncoder
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okio.BufferedSource

/**
 * 开放多协议接口族（参考 Magpie / CC Switch）：
 * 允许任意服务商或中转站显式选择底层协议，不再绑定单一 OpenAI Chat Completions 路径或硬编码域名。
 */
@Serializable
internal enum class AiApiFormat(
    val wireKey: String,
    val displayName: String,
    val shortLabel: String,
    val endpointHint: String,
) {
    OPENAI_CHAT(
        wireKey = "openai_chat",
        displayName = "OpenAI Chat Completions",
        shortLabel = "OpenAI Chat",
        endpointHint = "https://api.example.com/v1",
    ),
    OPENAI_RESPONSES(
        wireKey = "openai_responses",
        displayName = "OpenAI Responses API",
        shortLabel = "Responses",
        endpointHint = "https://api.openai.com/v1",
    ),
    ANTHROPIC_MESSAGES(
        wireKey = "anthropic",
        displayName = "Anthropic Messages",
        shortLabel = "Anthropic",
        endpointHint = "https://api.anthropic.com",
    ),
    GEMINI_NATIVE(
        wireKey = "gemini",
        displayName = "Google Gemini API",
        shortLabel = "Gemini",
        endpointHint = "https://generativelanguage.googleapis.com/v1beta",
    );

    companion object {
        fun fromWireKey(raw: String?): AiApiFormat? {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (normalized.isEmpty()) return null
            return when (normalized) {
                "openai_chat", "openai-chat", "openai", "chat", "chat_completions", "chat-completions" -> OPENAI_CHAT
                "openai_responses", "openai-responses", "responses", "response" -> OPENAI_RESPONSES
                "anthropic", "anthropic_messages", "anthropic-messages", "claude", "messages" -> ANTHROPIC_MESSAGES
                "gemini", "gemini_native", "gemini-native", "google", "google_gemini", "google-gemini" -> GEMINI_NATIVE
                else -> entries.firstOrNull { it.name.equals(normalized, ignoreCase = true) }
            }
        }
    }
}

private val ipv4Regex = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")

/**
 * 判断是否属于私有局域网 / Tailscale / 本地域名（用于放开 PC/Mac/NAS 上 Ollama、LM Studio、vLLM、Magpie 网关的 HTTP 接入）。
 */
internal fun isPrivateLanAiHost(rawHost: String): Boolean {
    val host = rawHost.trim().lowercase(Locale.ROOT).removePrefix("[").removeSuffix("]")
    if (host.isEmpty()) return false
    if (host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".home.arpa") || host.endsWith(".internal")) {
        return true
    }
    if (host.startsWith("fc") || host.startsWith("fd") || host.startsWith("fe80:")) {
        return host.contains(':')
    }
    val match = ipv4Regex.matchEntire(host) ?: return false
    val o1 = match.groupValues[1].toIntOrNull() ?: return false
    val o2 = match.groupValues[2].toIntOrNull() ?: return false
    val o3 = match.groupValues[3].toIntOrNull() ?: return false
    val o4 = match.groupValues[4].toIntOrNull() ?: return false
    if (o1 !in 0..255 || o2 !in 0..255 || o3 !in 0..255 || o4 !in 0..255) return false
    return when {
        o1 == 127 -> true
        o1 == 10 -> true
        o1 == 172 && o2 in 16..31 -> true
        o1 == 192 && o2 == 168 -> true
        o1 == 100 && o2 in 64..127 -> true // Tailscale / CGNAT RFC 6598
        else -> false
    }
}

internal fun isLocalOrPrivateAiHost(rawHost: String): Boolean =
    isLocalAiHost(rawHost) || isPrivateLanAiHost(rawHost)

internal fun isLocalOrPrivateAiHttpEndpoint(endpoint: String): Boolean {
    val raw = endpoint.trim().let {
        if (it.endsWith("#") && it.indexOf('#') == it.lastIndex) it.dropLast(1) else it
    }
    val url = raw.toHttpUrlOrNull() ?: return false
    return !url.isHttps && url.scheme == "http" && isLocalOrPrivateAiHost(url.host)
}

internal fun isPrivateLanHttpEndpoint(endpoint: String): Boolean {
    val raw = endpoint.trim().let {
        if (it.endsWith("#") && it.indexOf('#') == it.lastIndex) it.dropLast(1) else it
    }
    val url = raw.toHttpUrlOrNull() ?: return false
    return !url.isHttps && url.scheme == "http" && isPrivateLanAiHost(url.host) && !isLocalAiHost(url.host)
}

private val genericVersionedPathRegex = Regex("""(?:/v\d+(?:beta)?(?:/openai)?|/openai)$""", RegexOption.IGNORE_CASE)

private val sensitiveQueryParamNames = setOf(
    "key",
    "api_key",
    "apikey",
    "token",
    "access_token",
    "bearer",
    "secret",
    "password",
    "auth",
)

/**
 * 校验 AI 接口地址：
 * - 允许公网 HTTPS；
 * - 允许本机回环（localhost / 127.x / ::1）和私有局域网 / Tailscale / `.local` HTTP；
 * - 允许非敏感查询参数（如 Azure OpenAI `?api-version=...`），但拒绝内嵌用户名密码、敏感密钥查询参数与非法 fragment。
 */
internal fun validateOpenAiCompatibleEndpoint(endpoint: String): String {
    val trimmed = endpoint.trim()
    val url = trimmed.toHttpUrlOrNull() ?: throw AiConfigException(AiConfigErrorKind.INVALID_URL)
    if (url.username.isNotEmpty() || url.password.isNotEmpty() || url.fragment != null) {
        throw AiConfigException(AiConfigErrorKind.INVALID_URL)
    }
    for (paramName in url.queryParameterNames) {
        if (paramName.trim().lowercase(Locale.ROOT) in sensitiveQueryParamNames) {
            throw AiConfigException(AiConfigErrorKind.INVALID_URL)
        }
    }
    if (!url.isHttps && !isLocalOrPrivateAiHost(url.host)) {
        throw AiConfigException(AiConfigErrorKind.INSECURE_PUBLIC_HTTP)
    }
    return trimmed
}

internal fun normalizeAiEndpointForFormat(
    rawInput: String,
    format: AiApiFormat,
): String {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) throw AiConfigException(AiConfigErrorKind.INVALID_URL)
    val forceExact = trimmed.endsWith("#") && trimmed.indexOf('#') == trimmed.lastIndex
    val stripped = if (forceExact) trimmed.dropLast(1).trimEnd() else trimmed
    val validated = validateOpenAiCompatibleEndpoint(stripped)
    if (forceExact) return validated

    val url = validated.toHttpUrlOrNull() ?: throw AiConfigException(AiConfigErrorKind.INVALID_URL)
    val path = url.encodedPath.trimEnd('/')
    val normalizedPath = when (format) {
        AiApiFormat.OPENAI_CHAT -> when {
            path.endsWith("/chat/completions") || path.endsWith("/completions") -> path
            path.isEmpty() -> "/v1/chat/completions"
            genericVersionedPathRegex.containsMatchIn(path) -> "$path/chat/completions"
            else -> "$path/v1/chat/completions"
        }
        AiApiFormat.OPENAI_RESPONSES -> when {
            path.endsWith("/responses") -> path
            path.endsWith("/chat/completions") -> path.removeSuffix("/chat/completions") + "/responses"
            path.isEmpty() -> "/v1/responses"
            genericVersionedPathRegex.containsMatchIn(path) -> "$path/responses"
            else -> "$path/v1/responses"
        }
        AiApiFormat.ANTHROPIC_MESSAGES -> when {
            path.endsWith("/messages") -> path
            path.endsWith("/chat/completions") -> path.removeSuffix("/chat/completions") + "/messages"
            path.isEmpty() -> "/v1/messages"
            path.endsWith("/v1", ignoreCase = true) -> "$path/messages"
            else -> "$path/v1/messages"
        }
        AiApiFormat.GEMINI_NATIVE -> when {
            path.contains(":generateContent", ignoreCase = true) ||
                path.contains(":streamGenerateContent", ignoreCase = true) -> path
            path.endsWith("/v1beta/openai/chat/completions", ignoreCase = true) ->
                path.removeSuffix("/openai/chat/completions")
            path.endsWith("/v1beta/openai", ignoreCase = true) ->
                path.removeSuffix("/openai")
            path.isEmpty() -> "/v1beta"
            path.endsWith("/v1beta", ignoreCase = true) || path.endsWith("/v1", ignoreCase = true) -> path
            else -> "$path/v1beta"
        }
    }
    if (normalizedPath == url.encodedPath) return validated
    return url.newBuilder().encodedPath(normalizedPath).fragment(null).build().toString()
}

internal fun previewNormalizedAiEndpointForFormat(
    rawInput: String,
    format: AiApiFormat,
): String? = runCatching { normalizeAiEndpointForFormat(rawInput, format) }.getOrNull()

internal fun resolveAiModelsEndpointForFormat(
    rawEndpoint: String,
    format: AiApiFormat,
): String {
    val trimmed = rawEndpoint.trim()
    val forceExact = trimmed.endsWith("#") && trimmed.indexOf('#') == trimmed.lastIndex
    val cleanInput = if (forceExact) trimmed.dropLast(1).trimEnd() else trimmed
    val validated = validateOpenAiCompatibleEndpoint(cleanInput)
    val url = validated.toHttpUrlOrNull() ?: throw AiConfigException(AiConfigErrorKind.INVALID_URL)
    val path = url.encodedPath.trimEnd('/')
    val modelsPath = when (format) {
        AiApiFormat.OPENAI_CHAT -> when {
            path.endsWith("/chat/completions") -> path.removeSuffix("/chat/completions") + "/models"
            path.endsWith("/completions") -> path.removeSuffix("/completions") + "/models"
            path.endsWith("/models") -> path
            path.isEmpty() -> "/v1/models"
            genericVersionedPathRegex.containsMatchIn(path) -> "$path/models"
            else -> "$path/v1/models"
        }
        AiApiFormat.OPENAI_RESPONSES -> when {
            path.endsWith("/responses") -> path.removeSuffix("/responses") + "/models"
            path.endsWith("/models") -> path
            path.isEmpty() -> "/v1/models"
            genericVersionedPathRegex.containsMatchIn(path) -> "$path/models"
            else -> "$path/v1/models"
        }
        AiApiFormat.ANTHROPIC_MESSAGES -> when {
            path.endsWith("/messages") -> path.removeSuffix("/messages") + "/models"
            path.endsWith("/models") -> path
            path.isEmpty() -> "/v1/models"
            path.endsWith("/v1", ignoreCase = true) -> "$path/models"
            else -> "$path/v1/models"
        }
        AiApiFormat.GEMINI_NATIVE -> when {
            path.endsWith("/models") -> path
            path.contains("/models/") -> path.substringBefore("/models/") + "/models"
            path.isEmpty() -> "/v1beta/models"
            path.endsWith("/v1beta", ignoreCase = true) || path.endsWith("/v1", ignoreCase = true) -> "$path/models"
            else -> "$path/v1beta/models"
        }
    }
    return url.newBuilder().encodedPath(modelsPath).fragment(null).build().toString()
}

internal fun resolveAiRequestUrl(
    normalizedEndpoint: String,
    format: AiApiFormat,
    model: String,
    stream: Boolean,
): String {
    if (format != AiApiFormat.GEMINI_NATIVE) return normalizedEndpoint
    val url = normalizedEndpoint.toHttpUrlOrNull() ?: return normalizedEndpoint
    val path = url.encodedPath.trimEnd('/')
    if (path.contains(":generateContent", ignoreCase = true) ||
        path.contains(":streamGenerateContent", ignoreCase = true)
    ) {
        return normalizedEndpoint
    }
    val cleanModel = model.trim().removePrefix("models/")
    val encodedModel = URLEncoder.encode(cleanModel, "UTF-8").replace("+", "%20")
    val action = if (stream) "streamGenerateContent" else "generateContent"
    val builder = url.newBuilder()
        .encodedPath("$path/models/$encodedModel:$action")
    if (stream && url.queryParameter("alt") == null) {
        builder.addQueryParameter("alt", "sse")
    }
    return builder.build().toString()
}

internal fun inferAiApiFormatFromEndpoint(endpoint: String): AiApiFormat {
    val trimmed = endpoint.trim().removeSuffix("#").lowercase(Locale.ROOT)
    val path = trimmed.toHttpUrlOrNull()?.encodedPath?.trimEnd('/').orEmpty()
    return when {
        path.endsWith("/responses") -> AiApiFormat.OPENAI_RESPONSES
        path.endsWith("/messages") -> AiApiFormat.ANTHROPIC_MESSAGES
        path.contains(":generatecontent") || path.contains(":streamgeneratecontent") -> AiApiFormat.GEMINI_NATIVE
        trimmed.contains("generativelanguage.googleapis.com") && !path.contains("/openai") -> AiApiFormat.GEMINI_NATIVE
        else -> AiApiFormat.OPENAI_CHAT
    }
}

private val blockedCustomHeaderNames = setOf(
    "host",
    "content-length",
    "transfer-encoding",
    "connection",
    "accept-encoding",
    "cookie",
)

internal fun applyAiAuthHeaders(
    requestBuilder: Request.Builder,
    format: AiApiFormat,
    apiKey: String,
    targetUrl: String,
    customHeaders: Map<String, String> = emptyMap(),
) {
    val customLower = customHeaders.keys.mapTo(mutableSetOf()) { it.trim().lowercase(Locale.ROOT) }
    val cleanKey = apiKey.trim()
    if (cleanKey.isNotEmpty()) {
        when (format) {
            AiApiFormat.OPENAI_CHAT, AiApiFormat.OPENAI_RESPONSES -> {
                if ("authorization" !in customLower && "api-key" !in customLower) {
                    requestBuilder.header("Authorization", "Bearer $cleanKey")
                }
                if (targetUrl.startsWith("https://api.anthropic.com/", ignoreCase = true)) {
                    if ("x-api-key" !in customLower) requestBuilder.header("x-api-key", cleanKey)
                    if ("anthropic-version" !in customLower) requestBuilder.header("anthropic-version", "2023-06-01")
                }
            }
            AiApiFormat.ANTHROPIC_MESSAGES -> {
                if ("x-api-key" !in customLower) requestBuilder.header("x-api-key", cleanKey)
                if ("anthropic-version" !in customLower) requestBuilder.header("anthropic-version", "2023-06-01")
            }
            AiApiFormat.GEMINI_NATIVE -> {
                if ("x-goog-api-key" !in customLower) requestBuilder.header("x-goog-api-key", cleanKey)
            }
        }
    } else if (format == AiApiFormat.ANTHROPIC_MESSAGES && "anthropic-version" !in customLower) {
        requestBuilder.header("anthropic-version", "2023-06-01")
    }

    for ((rawName, rawValue) in customHeaders) {
        val name = rawName.trim()
        val value = rawValue.trim()
        if (name.isEmpty() || value.isEmpty()) continue
        if (name.lowercase(Locale.ROOT) in blockedCustomHeaderNames) continue
        if (name.any { it == '\r' || it == '\n' } || value.any { it == '\r' || it == '\n' }) continue
        requestBuilder.header(name, value)
    }
}

/**
 * 将用户的开放式生成参数（自定义 Temperature、Top-P、最大输出 Token）合并到 OpenAI 基准请求体。
 * 额外 JSON 字段（extraBodyJson）在协议适配后统一合并，确保对所有 4 种协议均生效。
 */
internal fun applyAiProfileRequestOverrides(
    requestBody: JsonObject,
    customTemperature: Double? = null,
    topP: Double? = null,
    maxOutputTokens: Int? = null,
    extraBodyJson: String = "",
): JsonObject {
    val parsedExtra = extraBodyJson.trim().takeIf { it.isNotEmpty() }?.let { raw ->
        runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
    }
    if (customTemperature == null && topP == null && maxOutputTokens == null && parsedExtra == null) {
        return requestBody
    }
    val model = (requestBody["model"] as? JsonPrimitive)?.contentOrNull.orEmpty()
    val merged = LinkedHashMap<String, JsonElement>(requestBody)
    if (customTemperature != null) {
        merged["temperature"] = JsonPrimitive(customTemperature.coerceIn(0.0, 2.0))
    }
    if (topP != null) {
        merged["top_p"] = JsonPrimitive(topP.coerceIn(0.0, 1.0))
    }
    if (maxOutputTokens != null && maxOutputTokens > 0) {
        val tokenKey = if (usesMaxCompletionTokensForModel(model)) "max_completion_tokens" else "max_tokens"
        merged.remove("max_tokens")
        merged.remove("max_completion_tokens")
        merged[tokenKey] = JsonPrimitive(maxOutputTokens)
    }
    if (parsedExtra != null) {
        val protectedKeys = setOf("model", "messages", "stream", "input", "contents")
        for ((k, v) in parsedExtra) {
            if (k !in protectedKeys) {
                merged[k] = v
            }
        }
    }
    return JsonObject(merged)
}

/**
 * 将用户自定义 extraBodyJson 合并到已适配为目标协议的最终请求体中，
 * 确保 OpenAI Responses / Anthropic Messages / Gemini Native 同样支持透传厂商专有字段。
 */
internal fun mergeAiExtraBodyIntoAdaptedRequest(
    adaptedBody: JsonObject,
    extraBodyJson: String,
): JsonObject {
    val parsedExtra = extraBodyJson.trim().takeIf { it.isNotEmpty() }?.let { raw ->
        runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
    } ?: return adaptedBody
    val protectedKeys = setOf("model", "messages", "stream", "input", "contents")
    val merged = LinkedHashMap<String, JsonElement>(adaptedBody)
    for ((k, v) in parsedExtra) {
        if (k !in protectedKeys) {
            merged[k] = v
        }
    }
    return JsonObject(merged)
}

internal fun buildAiPingRequestBodyForFormat(
    model: String,
    format: AiApiFormat,
): JsonObject {
    val openAiPing = buildAiPingRequestBody(model)
    return adaptAiRequestBodyForFormat(openAiPing, format)
}

private val ephemeralCacheControl = buildJsonObject {
    put("type", "ephemeral")
}

/**
 * 缓存友好的历史对话窗口裁剪：
 * 传统 `takeLast(N)` 在满 N 轮后每新增 1 轮都会左移整个历史前缀，导致每轮 Prompt Cache 全部失效。
 * 改为「滞回批次裁剪」：最多保留 [maxTurns] 轮，超出后按 [trimBatch] 整批裁掉最早轮次，
 * 令接下来的连续多轮保持前缀字节级一致。
 */
internal fun <T> selectCacheFriendlyHistoryWindow(
    items: List<T>,
    maxTurns: Int = 10,
    trimBatch: Int = 4,
): List<T> {
    if (items.size <= maxTurns || maxTurns <= 0) return items
    val batch = trimBatch.coerceAtLeast(1)
    val overflow = items.size - maxTurns
    val batchesToDrop = (overflow + batch - 1) / batch
    val dropCount = (batchesToDrop * batch).coerceAtMost(items.size)
    return items.drop(dropCount)
}

private fun JsonObject.withEphemeralCacheControl(): JsonObject = JsonObject(
    LinkedHashMap(this).apply {
        put("cache_control", ephemeralCacheControl)
    },
)

/**
 * 将宿主内部统一的 OpenAI Chat Completions 请求体适配为目标协议载荷（Chat / Responses / Anthropic / Gemini）。
 */
internal fun adaptAiRequestBodyForFormat(
    openAiBody: JsonObject,
    format: AiApiFormat,
): JsonObject = when (format) {
    AiApiFormat.OPENAI_CHAT -> openAiBody
    AiApiFormat.OPENAI_RESPONSES -> adaptOpenAiChatToResponses(openAiBody)
    AiApiFormat.ANTHROPIC_MESSAGES -> adaptOpenAiChatToAnthropic(openAiBody)
    AiApiFormat.GEMINI_NATIVE -> adaptOpenAiChatToGemini(openAiBody)
}

private fun parseDataUrl(url: String): Pair<String, String>? {
    if (!url.startsWith("data:", ignoreCase = true)) return null
    val comma = url.indexOf(',')
    if (comma <= 5) return null
    val header = url.substring(5, comma)
    if (!header.contains(";base64", ignoreCase = true)) return null
    val mime = header.substringBefore(';').ifBlank { "image/jpeg" }
    val data = url.substring(comma + 1)
    if (data.isBlank()) return null
    return mime to data
}

private fun extractTextFromContent(content: JsonElement?): String = when (content) {
    is JsonPrimitive -> content.contentOrNull.orEmpty()
    is JsonArray -> content.mapNotNull { part ->
        val obj = part as? JsonObject ?: return@mapNotNull null
        if ((obj["type"] as? JsonPrimitive)?.contentOrNull == "text") {
            (obj["text"] as? JsonPrimitive)?.contentOrNull
        } else null
    }.joinToString("\n")
    else -> ""
}

private fun adaptOpenAiChatToResponses(openAiBody: JsonObject): JsonObject {
    val messages = openAiBody["messages"] as? JsonArray ?: JsonArray(emptyList())
    val systemParts = mutableListOf<String>()
    val inputItems = mutableListOf<JsonObject>()

    for (element in messages) {
        val msg = element as? JsonObject ?: continue
        val role = (msg["role"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        when (role) {
            "system", "developer" -> {
                val txt = extractTextFromContent(msg["content"]).trim()
                if (txt.isNotEmpty()) systemParts += txt
            }
            "tool" -> {
                val callId = (msg["tool_call_id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val output = extractTextFromContent(msg["content"])
                inputItems += buildJsonObject {
                    put("type", "function_call_output")
                    put("call_id", callId)
                    put("output", output)
                }
            }
            "assistant" -> {
                val text = extractTextFromContent(msg["content"])
                if (text.isNotEmpty()) {
                    inputItems += buildJsonObject {
                        put("role", "assistant")
                        put("content", text)
                    }
                }
                val toolCalls = msg["tool_calls"] as? JsonArray
                if (toolCalls != null) {
                    for (tc in toolCalls) {
                        val tcObj = tc as? JsonObject ?: continue
                        val fn = tcObj["function"] as? JsonObject ?: continue
                        inputItems += buildJsonObject {
                            put("type", "function_call")
                            put("call_id", (tcObj["id"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                            put("name", (fn["name"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                            put("arguments", (fn["arguments"] as? JsonPrimitive)?.contentOrNull ?: "{}")
                        }
                    }
                }
            }
            else -> {
                val contentEl = msg["content"]
                if (contentEl is JsonArray) {
                    val convertedParts = buildJsonArray {
                        for (part in contentEl) {
                            val obj = part as? JsonObject ?: continue
                            when ((obj["type"] as? JsonPrimitive)?.contentOrNull) {
                                "text" -> addJsonObject {
                                    put("type", "input_text")
                                    put("text", (obj["text"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                                }
                                "image_url" -> {
                                    val url = ((obj["image_url"] as? JsonObject)?.get("url") as? JsonPrimitive)?.contentOrNull.orEmpty()
                                    if (url.isNotEmpty()) {
                                        addJsonObject {
                                            put("type", "input_image")
                                            put("image_url", url)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    inputItems += buildJsonObject {
                        put("role", "user")
                        put("content", convertedParts)
                    }
                } else {
                    inputItems += buildJsonObject {
                        put("role", "user")
                        put("content", extractTextFromContent(contentEl))
                    }
                }
            }
        }
    }

    return buildJsonObject {
        openAiBody["model"]?.let { put("model", it) }
        openAiBody["stream"]?.let { put("stream", it) }
        if (systemParts.isNotEmpty()) {
            put("instructions", systemParts.joinToString("\n\n"))
        }
        put("input", JsonArray(inputItems))
        openAiBody["temperature"]?.let { put("temperature", it) }
        openAiBody["top_p"]?.let { put("top_p", it) }
        val maxTokens = (openAiBody["max_completion_tokens"] as? JsonPrimitive)?.intOrNull
            ?: (openAiBody["max_tokens"] as? JsonPrimitive)?.intOrNull
        if (maxTokens != null && maxTokens > 0) {
            put("max_output_tokens", maxTokens)
        }
        val effort = (openAiBody["reasoning_effort"] as? JsonPrimitive)?.contentOrNull
        if (!effort.isNullOrBlank() && effort != "none") {
            putJsonObject("reasoning") { put("effort", effort) }
        }
        val tools = openAiBody["tools"] as? JsonArray
        if (tools != null && tools.isNotEmpty()) {
            putJsonArray("tools") {
                for (tool in tools) {
                    val fn = (tool as? JsonObject)?.get("function") as? JsonObject ?: continue
                    addJsonObject {
                        put("type", "function")
                        fn["name"]?.let { put("name", it) }
                        fn["description"]?.let { put("description", it) }
                        fn["parameters"]?.let { put("parameters", it) }
                    }
                }
            }
        }
        openAiBody["tool_choice"]?.let { put("tool_choice", it) }
    }
}

private fun adaptOpenAiChatToAnthropic(openAiBody: JsonObject): JsonObject {
    val messages = openAiBody["messages"] as? JsonArray ?: JsonArray(emptyList())
    val systemParts = mutableListOf<String>()
    val rawBlocksByRole = mutableListOf<Pair<String, MutableList<JsonObject>>>()

    fun appendBlock(role: String, block: JsonObject) {
        val last = rawBlocksByRole.lastOrNull()
        if (last != null && last.first == role) {
            last.second += block
        } else {
            rawBlocksByRole += role to mutableListOf(block)
        }
    }

    for (element in messages) {
        val msg = element as? JsonObject ?: continue
        val role = (msg["role"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        when (role) {
            "system", "developer" -> {
                val txt = extractTextFromContent(msg["content"]).trim()
                if (txt.isNotEmpty()) systemParts += txt
            }
            "tool" -> {
                val callId = (msg["tool_call_id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val content = extractTextFromContent(msg["content"])
                appendBlock(
                    "user",
                    buildJsonObject {
                        put("type", "tool_result")
                        put("tool_use_id", callId)
                        put("content", content)
                    },
                )
            }
            "assistant" -> {
                val text = extractTextFromContent(msg["content"])
                if (text.isNotEmpty()) {
                    appendBlock(
                        "assistant",
                        buildJsonObject {
                            put("type", "text")
                            put("text", text)
                        },
                    )
                }
                val toolCalls = msg["tool_calls"] as? JsonArray
                if (toolCalls != null) {
                    for (tc in toolCalls) {
                        val tcObj = tc as? JsonObject ?: continue
                        val fn = tcObj["function"] as? JsonObject ?: continue
                        val argsStr = (fn["arguments"] as? JsonPrimitive)?.contentOrNull ?: "{}"
                        val inputObj = runCatching { Json.parseToJsonElement(argsStr) as? JsonObject }
                            .getOrNull() ?: buildJsonObject {}
                        appendBlock(
                            "assistant",
                            buildJsonObject {
                                put("type", "tool_use")
                                put("id", (tcObj["id"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                                put("name", (fn["name"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                                put("input", inputObj)
                            },
                        )
                    }
                }
            }
            else -> {
                val contentEl = msg["content"]
                if (contentEl is JsonArray) {
                    for (part in contentEl) {
                        val obj = part as? JsonObject ?: continue
                        when ((obj["type"] as? JsonPrimitive)?.contentOrNull) {
                            "text" -> {
                                val t = (obj["text"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                                if (t.isNotEmpty()) {
                                    appendBlock("user", buildJsonObject {
                                        put("type", "text")
                                        put("text", t)
                                    })
                                }
                            }
                            "image_url" -> {
                                val url = ((obj["image_url"] as? JsonObject)?.get("url") as? JsonPrimitive)?.contentOrNull.orEmpty()
                                val parsed = parseDataUrl(url)
                                if (parsed != null) {
                                    appendBlock("user", buildJsonObject {
                                        put("type", "image")
                                        putJsonObject("source") {
                                            put("type", "base64")
                                            put("media_type", parsed.first)
                                            put("data", parsed.second)
                                        }
                                    })
                                }
                            }
                        }
                    }
                } else {
                    val t = extractTextFromContent(contentEl)
                    if (t.isNotEmpty()) {
                        appendBlock("user", buildJsonObject {
                            put("type", "text")
                            put("text", t)
                        })
                    }
                }
            }
        }
    }

    val maxTokens = (openAiBody["max_completion_tokens"] as? JsonPrimitive)?.intOrNull
        ?: (openAiBody["max_tokens"] as? JsonPrimitive)?.intOrNull
        ?: 4096
    val cacheableHistoryIndex = if (rawBlocksByRole.size >= 2) rawBlocksByRole.lastIndex - 1 else -1

    return buildJsonObject {
        openAiBody["model"]?.let { put("model", it) }
        put("max_tokens", maxTokens.coerceAtLeast(16))
        openAiBody["stream"]?.let { put("stream", it) }
        if (systemParts.isNotEmpty()) {
            putJsonArray("system") {
                addJsonObject {
                    put("type", "text")
                    put("text", systemParts.joinToString("\n\n"))
                    put("cache_control", ephemeralCacheControl)
                }
            }
        }
        putJsonArray("messages") {
            for ((msgIdx, entry) in rawBlocksByRole.withIndex()) {
                val (r, blocks) = entry
                val finalBlocks = if (msgIdx == cacheableHistoryIndex && blocks.isNotEmpty()) {
                    blocks.mapIndexed { blockIdx, block ->
                        if (blockIdx == blocks.lastIndex) block.withEphemeralCacheControl() else block
                    }
                } else {
                    blocks
                }
                addJsonObject {
                    put("role", r)
                    put("content", JsonArray(finalBlocks))
                }
            }
        }
        openAiBody["temperature"]?.let { put("temperature", it) }
        openAiBody["top_p"]?.let { put("top_p", it) }
        val tools = openAiBody["tools"] as? JsonArray
        val toolChoice = (openAiBody["tool_choice"] as? JsonPrimitive)?.contentOrNull
        if (tools != null && tools.isNotEmpty() && toolChoice != "none") {
            val validToolFns = tools.mapNotNull { (it as? JsonObject)?.get("function") as? JsonObject }
            if (validToolFns.isNotEmpty()) {
                putJsonArray("tools") {
                    for ((idx, fn) in validToolFns.withIndex()) {
                        addJsonObject {
                            fn["name"]?.let { put("name", it) }
                            fn["description"]?.let { put("description", it) }
                            put("input_schema", fn["parameters"] ?: buildJsonObject { put("type", "object") })
                            if (idx == validToolFns.lastIndex) {
                                put("cache_control", ephemeralCacheControl)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun adaptOpenAiChatToGemini(openAiBody: JsonObject): JsonObject {
    val messages = openAiBody["messages"] as? JsonArray ?: JsonArray(emptyList())
    val systemParts = mutableListOf<String>()
    val contents = mutableListOf<JsonObject>()
    val callIdToName = mutableMapOf<String, String>()

    for (element in messages) {
        val msg = element as? JsonObject ?: continue
        val role = (msg["role"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        when (role) {
            "system", "developer" -> {
                val txt = extractTextFromContent(msg["content"]).trim()
                if (txt.isNotEmpty()) systemParts += txt
            }
            "tool" -> {
                val callId = (msg["tool_call_id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val name = (msg["name"] as? JsonPrimitive)?.contentOrNull
                    ?: callIdToName[callId]
                    ?: "tool"
                val content = extractTextFromContent(msg["content"])
                val respObj = runCatching { Json.parseToJsonElement(content) as? JsonObject }
                    .getOrNull() ?: buildJsonObject { put("result", content) }
                contents += buildJsonObject {
                    put("role", "user")
                    putJsonArray("parts") {
                        addJsonObject {
                            putJsonObject("functionResponse") {
                                put("name", name)
                                put("response", respObj)
                            }
                        }
                    }
                }
            }
            "assistant" -> {
                val parts = mutableListOf<JsonObject>()
                val text = extractTextFromContent(msg["content"])
                if (text.isNotEmpty()) {
                    parts += buildJsonObject { put("text", text) }
                }
                val toolCalls = msg["tool_calls"] as? JsonArray
                if (toolCalls != null) {
                    for (tc in toolCalls) {
                        val tcObj = tc as? JsonObject ?: continue
                        val fn = tcObj["function"] as? JsonObject ?: continue
                        val id = (tcObj["id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                        val fnName = (fn["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                        if (id.isNotEmpty() && fnName.isNotEmpty()) callIdToName[id] = fnName
                        val argsStr = (fn["arguments"] as? JsonPrimitive)?.contentOrNull ?: "{}"
                        val argsObj = runCatching { Json.parseToJsonElement(argsStr) as? JsonObject }
                            .getOrNull() ?: buildJsonObject {}
                        parts += buildJsonObject {
                            putJsonObject("functionCall") {
                                put("name", fnName)
                                put("args", argsObj)
                            }
                        }
                    }
                }
                if (parts.isNotEmpty()) {
                    contents += buildJsonObject {
                        put("role", "model")
                        put("parts", JsonArray(parts))
                    }
                }
            }
            else -> {
                val parts = mutableListOf<JsonObject>()
                val contentEl = msg["content"]
                if (contentEl is JsonArray) {
                    for (part in contentEl) {
                        val obj = part as? JsonObject ?: continue
                        when ((obj["type"] as? JsonPrimitive)?.contentOrNull) {
                            "text" -> {
                                val t = (obj["text"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                                if (t.isNotEmpty()) parts += buildJsonObject { put("text", t) }
                            }
                            "image_url" -> {
                                val url = ((obj["image_url"] as? JsonObject)?.get("url") as? JsonPrimitive)?.contentOrNull.orEmpty()
                                val parsed = parseDataUrl(url)
                                if (parsed != null) {
                                    parts += buildJsonObject {
                                        putJsonObject("inlineData") {
                                            put("mimeType", parsed.first)
                                            put("data", parsed.second)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val t = extractTextFromContent(contentEl)
                    if (t.isNotEmpty()) parts += buildJsonObject { put("text", t) }
                }
                if (parts.isNotEmpty()) {
                    contents += buildJsonObject {
                        put("role", "user")
                        put("parts", JsonArray(parts))
                    }
                }
            }
        }
    }

    val temp = (openAiBody["temperature"] as? JsonPrimitive)?.doubleOrNull
    val topP = (openAiBody["top_p"] as? JsonPrimitive)?.doubleOrNull
    val maxTokens = (openAiBody["max_completion_tokens"] as? JsonPrimitive)?.intOrNull
        ?: (openAiBody["max_tokens"] as? JsonPrimitive)?.intOrNull

    return buildJsonObject {
        if (systemParts.isNotEmpty()) {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") {
                    addJsonObject { put("text", systemParts.joinToString("\n\n")) }
                }
            }
        }
        put("contents", JsonArray(contents))
        if (temp != null || topP != null || maxTokens != null) {
            putJsonObject("generationConfig") {
                temp?.let { put("temperature", it) }
                topP?.let { put("topP", it) }
                maxTokens?.let { put("maxOutputTokens", it) }
            }
        }
        val tools = openAiBody["tools"] as? JsonArray
        val toolChoice = (openAiBody["tool_choice"] as? JsonPrimitive)?.contentOrNull
        if (tools != null && tools.isNotEmpty() && toolChoice != "none") {
            putJsonArray("tools") {
                addJsonObject {
                    putJsonArray("functionDeclarations") {
                        for (tool in tools) {
                            val fn = (tool as? JsonObject)?.get("function") as? JsonObject ?: continue
                            addJsonObject {
                                fn["name"]?.let { put("name", it) }
                                fn["description"]?.let { put("description", it) }
                                fn["parameters"]?.let { put("parameters", it) }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun readAiTextResponseForFormat(
    source: BufferedSource,
    isJson: Boolean,
    format: AiApiFormat,
    budget: AiTextBudget = AiTextBudget(),
    onReasoning: () -> Unit = {},
    onReasoningText: (String) -> Unit = {},
    onText: (String) -> Unit = {},
): AiTextResponse {
    if (format == AiApiFormat.OPENAI_CHAT) {
        return readAiTextResponse(source, isJson, budget, onReasoning, onReasoningText, onText)
    }
    val resp = readAiResponseWithToolsForFormat(
        source = source,
        isJson = isJson,
        format = format,
        budget = budget,
        onReasoning = onReasoning,
        onReasoningText = onReasoningText,
        onText = onText,
    )
    if (resp.text.isBlank()) throw AiEmptyAnswerException()
    return AiTextResponse(
        answer = resp.text,
        truncated = resp.truncated,
        reasoning = resp.reasoning,
        usage = resp.usage,
    )
}

internal fun readAiResponseWithToolsForFormat(
    source: BufferedSource,
    isJson: Boolean,
    format: AiApiFormat,
    budget: AiTextBudget = AiTextBudget(),
    onReasoning: () -> Unit = {},
    onReasoningText: (String) -> Unit = {},
    onText: (String) -> Unit = {},
): AiToolStreamResponse = when (format) {
    AiApiFormat.OPENAI_CHAT -> readAiResponseWithTools(source, isJson, budget, onReasoning, onReasoningText, onText)
    AiApiFormat.OPENAI_RESPONSES -> readOpenAiResponsesStreamOrJson(source, isJson, budget, onReasoning, onReasoningText, onText)
    AiApiFormat.ANTHROPIC_MESSAGES -> readAnthropicMessagesStreamOrJson(source, isJson, budget, onReasoning, onReasoningText, onText)
    AiApiFormat.GEMINI_NATIVE -> readGeminiNativeStreamOrJson(source, isJson, budget, onReasoning, onReasoningText, onText)
}

private inline fun readSseEvents(
    source: BufferedSource,
    maxEventBytes: Long,
    onEvent: (eventType: String, dataPayload: String) -> Boolean,
) {
    var currentEventType = ""
    val dataBuilder = StringBuilder()
    while (true) {
        val eof = source.exhausted()
        val line = when {
            eof -> ""
            source.indexOf(10.toByte(), 0L, maxEventBytes) >= 0 -> source.readUtf8Line().orEmpty()
            source.request(maxEventBytes) -> throw IOException("Oversized event")
            else -> source.readUtf8()
        }.removePrefix("\uFEFF")

        if (line.startsWith(":")) {
            if (eof) break
            continue
        }
        if (line.startsWith("event:")) {
            currentEventType = line.substring(6).trim()
        } else if (line.startsWith("data:")) {
            if (dataBuilder.isNotEmpty()) dataBuilder.append('\n')
            dataBuilder.append(line.substring(5).removePrefix(" "))
            if (dataBuilder.length > maxEventBytes) throw IOException("Oversized event")
        }
        if (line.isEmpty() && dataBuilder.isNotEmpty()) {
            val payload = dataBuilder.toString().trim()
            val evType = currentEventType
            dataBuilder.clear()
            currentEventType = ""
            if (payload == "[DONE]") break
            if (payload.isNotEmpty()) {
                val shouldStop = onEvent(evType, payload)
                if (shouldStop) break
            }
        }
        if (eof) break
    }
}

private fun readAnthropicMessagesStreamOrJson(
    source: BufferedSource,
    isJson: Boolean,
    budget: AiTextBudget,
    onReasoning: () -> Unit,
    onReasoningText: (String) -> Unit,
    onText: (String) -> Unit,
): AiToolStreamResponse {
    val maxAnswerChars = budget.maxAnswerChars
    val maxEventBytes = budget.maxEventBytes
    val answer = StringBuilder()
    val reasoning = StringBuilder()
    val toolCallsByIdx = linkedMapOf<Int, Triple<String, String, StringBuilder>>()
    var usage: AiTokenUsage? = null
    var stopReason: String? = null

    if (isJson || source.peek().readByte() == '{'.code.toByte()) {
        if (source.request(maxEventBytes + 1)) throw IOException("Oversized response")
        val root = Json.parseToJsonElement(source.readUtf8()).jsonObject
        if ("error" in root) throw IOException("Provider error")
        usage = extractAiTokenUsage(root)
        stopReason = (root["stop_reason"] as? JsonPrimitive)?.contentOrNull
        val contentArr = root["content"] as? JsonArray ?: JsonArray(emptyList())
        for ((idx, item) in contentArr.withIndex()) {
            val block = item as? JsonObject ?: continue
            when ((block["type"] as? JsonPrimitive)?.contentOrNull) {
                "text" -> answer.append((block["text"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                "thinking" -> reasoning.append((block["thinking"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                "tool_use" -> {
                    val id = (block["id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val name = (block["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val input = block["input"]?.toString() ?: "{}"
                    toolCallsByIdx[idx] = Triple(id, name, StringBuilder(input))
                }
            }
        }
        val cleanText = sanitizeLeakedAiToolMarkup(answer.toString(), isStreaming = false)
        val calls = toolCallsByIdx.values.map { (id, name, args) ->
            AiToolCallRequest(id, name, args.toString())
        }
        if (cleanText.isBlank() && calls.isEmpty()) throw AiEmptyAnswerException()
        if (reasoning.isNotEmpty()) {
            onReasoning()
            onReasoningText(reasoning.toString().take(maxAnswerChars))
        }
        if (cleanText.isNotEmpty()) onText(cleanText)
        return AiToolStreamResponse(
            text = cleanText,
            toolCalls = calls,
            truncated = stopReason == "max_tokens",
            finishReason = stopReason,
            reasoning = reasoning.toString().take(maxAnswerChars),
            usage = usage,
        )
    }

    var notifiedReasoning = false
    var inputTokens = 0
    var outputTokens = 0
    var cacheReadTokens = 0
    var cacheCreateTokens = 0

    readSseEvents(source, maxEventBytes) { eventType, payload ->
        val root = Json.parseToJsonElement(payload).jsonObject
        val type = (root["type"] as? JsonPrimitive)?.contentOrNull ?: eventType
        if (type == "error" || "error" in root) throw IOException("Provider error")
        when (type) {
            "message_start" -> {
                val u = ((root["message"] as? JsonObject)?.get("usage")) as? JsonObject
                if (u != null) {
                    inputTokens = (u["input_tokens"] as? JsonPrimitive)?.intOrNull ?: inputTokens
                    cacheReadTokens = (u["cache_read_input_tokens"] as? JsonPrimitive)?.intOrNull ?: cacheReadTokens
                    cacheCreateTokens = (u["cache_creation_input_tokens"] as? JsonPrimitive)?.intOrNull ?: cacheCreateTokens
                }
            }
            "content_block_start" -> {
                val idx = (root["index"] as? JsonPrimitive)?.intOrNull ?: toolCallsByIdx.size
                val block = root["content_block"] as? JsonObject
                if ((block?.get("type") as? JsonPrimitive)?.contentOrNull == "tool_use") {
                    val id = (block["id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val name = (block["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    toolCallsByIdx[idx] = Triple(id, name, StringBuilder())
                }
            }
            "content_block_delta" -> {
                val idx = (root["index"] as? JsonPrimitive)?.intOrNull ?: 0
                val delta = root["delta"] as? JsonObject
                when ((delta?.get("type") as? JsonPrimitive)?.contentOrNull) {
                    "text_delta" -> {
                        val chunk = (delta["text"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                        if (answer.length + chunk.length > maxAnswerChars) throw IOException("Oversized answer")
                        answer.append(chunk)
                        if (chunk.isNotEmpty()) onText(sanitizeLeakedAiToolMarkup(answer.toString(), isStreaming = true))
                    }
                    "thinking_delta" -> {
                        val chunk = (delta["thinking"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                        if (chunk.isNotEmpty()) {
                            if (!notifiedReasoning) {
                                notifiedReasoning = true
                                onReasoning()
                            }
                            if (reasoning.length < maxAnswerChars) {
                                reasoning.append(chunk.take(maxAnswerChars - reasoning.length))
                                onReasoningText(reasoning.toString())
                            }
                        }
                    }
                    "input_json_delta" -> {
                        val chunk = (delta["partial_json"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                        val entry = toolCallsByIdx[idx]
                        if (entry != null && chunk.isNotEmpty()) {
                            if (entry.third.length + chunk.length > MAX_TOOL_ARGUMENTS_CHARS + 1) {
                                throw IOException("Oversized tool arguments")
                            }
                            entry.third.append(chunk)
                        }
                    }
                }
            }
            "message_delta" -> {
                val delta = root["delta"] as? JsonObject
                (delta?.get("stop_reason") as? JsonPrimitive)?.contentOrNull?.let { stopReason = it }
                val u = root["usage"] as? JsonObject
                if (u != null) {
                    outputTokens = (u["output_tokens"] as? JsonPrimitive)?.intOrNull ?: outputTokens
                }
            }
            "message_stop" -> return@readSseEvents true
        }
        false
    }

    if (inputTokens > 0 || outputTokens > 0) {
        usage = AiTokenUsage(
            promptTokens = inputTokens,
            completionTokens = outputTokens,
            totalTokens = inputTokens + outputTokens,
            cachedPromptTokens = cacheReadTokens,
            cacheCreationTokens = cacheCreateTokens,
            hasCacheMetrics = cacheReadTokens > 0 || cacheCreateTokens > 0,
        )
    }
    val finalText = sanitizeLeakedAiToolMarkup(answer.toString(), isStreaming = false)
    val calls = toolCallsByIdx.entries.sortedBy { it.key }.map { (_, triple) ->
        AiToolCallRequest(
            callId = triple.first,
            adapterName = triple.second,
            rawArgumentsJson = triple.third.toString().ifBlank { "{}" },
        )
    }
    if (finalText.isBlank() && calls.isEmpty()) throw AiEmptyAnswerException()
    if (finalText.isNotEmpty()) onText(finalText)
    return AiToolStreamResponse(
        text = finalText,
        toolCalls = calls,
        truncated = stopReason == "max_tokens",
        finishReason = stopReason,
        reasoning = reasoning.toString(),
        usage = usage,
    )
}

private fun readOpenAiResponsesStreamOrJson(
    source: BufferedSource,
    isJson: Boolean,
    budget: AiTextBudget,
    onReasoning: () -> Unit,
    onReasoningText: (String) -> Unit,
    onText: (String) -> Unit,
): AiToolStreamResponse {
    val maxAnswerChars = budget.maxAnswerChars
    val maxEventBytes = budget.maxEventBytes
    val answer = StringBuilder()
    val reasoning = StringBuilder()
    val toolCallsByItemId = linkedMapOf<String, Triple<String, String, StringBuilder>>()
    var usage: AiTokenUsage? = null
    var status: String? = null

    fun parseCompletedResponseObj(respObj: JsonObject) {
        extractAiTokenUsage(respObj)?.let { usage = it }
        status = (respObj["status"] as? JsonPrimitive)?.contentOrNull ?: status
        val outputArr = respObj["output"] as? JsonArray ?: return
        for (item in outputArr) {
            val obj = item as? JsonObject ?: continue
            when ((obj["type"] as? JsonPrimitive)?.contentOrNull) {
                "message" -> {
                    val contentArr = obj["content"] as? JsonArray ?: continue
                    for (part in contentArr) {
                        val pObj = part as? JsonObject ?: continue
                        val pType = (pObj["type"] as? JsonPrimitive)?.contentOrNull
                        if (pType == "output_text" || pType == "text") {
                            if (answer.isEmpty()) {
                                answer.append((pObj["text"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                            }
                        }
                    }
                }
                "function_call" -> {
                    val itemId = (obj["id"] as? JsonPrimitive)?.contentOrNull
                        ?: (obj["call_id"] as? JsonPrimitive)?.contentOrNull
                        ?: "fn_${toolCallsByItemId.size}"
                    val callId = (obj["call_id"] as? JsonPrimitive)?.contentOrNull ?: itemId
                    val name = (obj["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val args = (obj["arguments"] as? JsonPrimitive)?.contentOrNull ?: "{}"
                    if (itemId !in toolCallsByItemId) {
                        toolCallsByItemId[itemId] = Triple(callId, name, StringBuilder(args))
                    }
                }
            }
        }
    }

    if (isJson || source.peek().readByte() == '{'.code.toByte()) {
        if (source.request(maxEventBytes + 1)) throw IOException("Oversized response")
        val root = Json.parseToJsonElement(source.readUtf8()).jsonObject
        val errEl = root["error"]
        if (errEl != null && errEl !is JsonNull) throw IOException("Provider error")
        parseCompletedResponseObj(root)
        val cleanText = sanitizeLeakedAiToolMarkup(answer.toString(), isStreaming = false)
        val calls = toolCallsByItemId.values.map { (id, name, args) ->
            AiToolCallRequest(id, name, args.toString())
        }
        if (cleanText.isBlank() && calls.isEmpty()) throw AiEmptyAnswerException()
        if (cleanText.isNotEmpty()) onText(cleanText)
        return AiToolStreamResponse(
            text = cleanText,
            toolCalls = calls,
            truncated = status == "incomplete",
            finishReason = status,
            reasoning = reasoning.toString(),
            usage = usage,
        )
    }

    var notifiedReasoning = false
    readSseEvents(source, maxEventBytes) { eventType, payload ->
        val root = Json.parseToJsonElement(payload).jsonObject
        val type = (root["type"] as? JsonPrimitive)?.contentOrNull ?: eventType
        when (type) {
            "error", "response.failed" -> throw IOException("Provider error")
            "response.output_text.delta" -> {
                val delta = (root["delta"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                if (answer.length + delta.length > maxAnswerChars) throw IOException("Oversized answer")
                answer.append(delta)
                if (delta.isNotEmpty()) onText(sanitizeLeakedAiToolMarkup(answer.toString(), isStreaming = true))
            }
            "response.reasoning_summary_text.delta", "response.reasoning.delta" -> {
                val delta = (root["delta"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                if (delta.isNotEmpty()) {
                    if (!notifiedReasoning) {
                        notifiedReasoning = true
                        onReasoning()
                    }
                    if (reasoning.length < maxAnswerChars) {
                        reasoning.append(delta.take(maxAnswerChars - reasoning.length))
                        onReasoningText(reasoning.toString())
                    }
                }
            }
            "response.output_item.added" -> {
                val item = root["item"] as? JsonObject
                if ((item?.get("type") as? JsonPrimitive)?.contentOrNull == "function_call") {
                    val itemId = (item["id"] as? JsonPrimitive)?.contentOrNull
                        ?: (item["call_id"] as? JsonPrimitive)?.contentOrNull
                        ?: "fn_${toolCallsByItemId.size}"
                    val callId = (item["call_id"] as? JsonPrimitive)?.contentOrNull ?: itemId
                    val name = (item["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    toolCallsByItemId[itemId] = Triple(callId, name, StringBuilder())
                }
            }
            "response.function_call_arguments.delta" -> {
                val itemId = (root["item_id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val delta = (root["delta"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val entry = toolCallsByItemId[itemId]
                if (entry != null && delta.isNotEmpty()) {
                    if (entry.third.length + delta.length > MAX_TOOL_ARGUMENTS_CHARS + 1) {
                        throw IOException("Oversized tool arguments")
                    }
                    entry.third.append(delta)
                }
            }
            "response.completed", "response.incomplete" -> {
                val respObj = root["response"] as? JsonObject
                if (respObj != null) parseCompletedResponseObj(respObj)
                return@readSseEvents true
            }
        }
        false
    }

    val finalText = sanitizeLeakedAiToolMarkup(answer.toString(), isStreaming = false)
    val calls = toolCallsByItemId.values.map { (id, name, args) ->
        AiToolCallRequest(id, name, args.toString().ifBlank { "{}" })
    }
    if (finalText.isBlank() && calls.isEmpty()) throw AiEmptyAnswerException()
    if (finalText.isNotEmpty()) onText(finalText)
    return AiToolStreamResponse(
        text = finalText,
        toolCalls = calls,
        truncated = status == "incomplete",
        finishReason = status,
        reasoning = reasoning.toString(),
        usage = usage,
    )
}

private fun readGeminiNativeStreamOrJson(
    source: BufferedSource,
    isJson: Boolean,
    budget: AiTextBudget,
    onReasoning: () -> Unit,
    onReasoningText: (String) -> Unit,
    onText: (String) -> Unit,
): AiToolStreamResponse {
    val maxAnswerChars = budget.maxAnswerChars
    val maxEventBytes = budget.maxEventBytes
    val answer = StringBuilder()
    val reasoning = StringBuilder()
    val toolCalls = mutableListOf<AiToolCallRequest>()
    var usage: AiTokenUsage? = null
    var finishReason: String? = null
    var notifiedReasoning = false

    fun consumeGeminiChunk(root: JsonObject) {
        if ("error" in root) throw IOException("Provider error")
        val usageMeta = root["usageMetadata"] as? JsonObject
        if (usageMeta != null) {
            val prompt = (usageMeta["promptTokenCount"] as? JsonPrimitive)?.intOrNull ?: 0
            val candidates = (usageMeta["candidatesTokenCount"] as? JsonPrimitive)?.intOrNull ?: 0
            val total = (usageMeta["totalTokenCount"] as? JsonPrimitive)?.intOrNull ?: (prompt + candidates)
            val cached = (usageMeta["cachedContentTokenCount"] as? JsonPrimitive)?.intOrNull ?: 0
            val thought = (usageMeta["thoughtsTokenCount"] as? JsonPrimitive)?.intOrNull ?: 0
            if (prompt > 0 || candidates > 0 || total > 0) {
                usage = AiTokenUsage(
                    promptTokens = prompt,
                    completionTokens = candidates,
                    totalTokens = total,
                    cachedPromptTokens = cached,
                    reasoningTokens = thought,
                    hasCacheMetrics = cached > 0,
                )
            }
        }
        val candidate = (root["candidates"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return
        (candidate["finishReason"] as? JsonPrimitive)?.contentOrNull?.let { finishReason = it }
        val parts = ((candidate["content"] as? JsonObject)?.get("parts")) as? JsonArray ?: return
        for (partEl in parts) {
            val part = partEl as? JsonObject ?: continue
            val isThought = (part["thought"] as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() == true
            val textChunk = (part["text"] as? JsonPrimitive)?.contentOrNull
            if (!textChunk.isNullOrEmpty()) {
                if (isThought) {
                    if (!notifiedReasoning) {
                        notifiedReasoning = true
                        onReasoning()
                    }
                    if (reasoning.length < maxAnswerChars) {
                        reasoning.append(textChunk.take(maxAnswerChars - reasoning.length))
                        onReasoningText(reasoning.toString())
                    }
                } else {
                    if (answer.length + textChunk.length > maxAnswerChars) throw IOException("Oversized answer")
                    answer.append(textChunk)
                    onText(sanitizeLeakedAiToolMarkup(answer.toString(), isStreaming = true))
                }
            }
            val fnCall = part["functionCall"] as? JsonObject
            if (fnCall != null) {
                val name = (fnCall["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val args = fnCall["args"]?.toString() ?: "{}"
                if (name.isNotEmpty()) {
                    toolCalls += AiToolCallRequest(
                        callId = "gemini_call_${toolCalls.size + 1}",
                        adapterName = name,
                        rawArgumentsJson = args,
                    )
                }
            }
        }
    }

    if (isJson || source.peek().readByte() == '{'.code.toByte() || source.peek().readByte() == '['.code.toByte()) {
        if (source.request(maxEventBytes + 1)) throw IOException("Oversized response")
        val element = Json.parseToJsonElement(source.readUtf8())
        when (element) {
            is JsonObject -> consumeGeminiChunk(element)
            is JsonArray -> element.forEach { (it as? JsonObject)?.let(::consumeGeminiChunk) }
            else -> throw IOException("Unexpected Gemini response")
        }
    } else {
        readSseEvents(source, maxEventBytes) { _, payload ->
            val root = Json.parseToJsonElement(payload).jsonObject
            consumeGeminiChunk(root)
            false
        }
    }

    val finalText = sanitizeLeakedAiToolMarkup(answer.toString(), isStreaming = false)
    if (finalText.isBlank() && toolCalls.isEmpty()) throw AiEmptyAnswerException()
    if (finalText.isNotEmpty()) onText(finalText)
    return AiToolStreamResponse(
        text = finalText,
        toolCalls = toolCalls,
        truncated = finishReason == "MAX_TOKENS" || finishReason == "SAFETY",
        finishReason = finishReason,
        reasoning = reasoning.toString(),
        usage = usage,
    )
}
