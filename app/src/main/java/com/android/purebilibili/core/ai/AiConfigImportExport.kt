package com.android.purebilibili.core.ai

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal data class AiImportedProfileCandidate(
    val name: String,
    val provider: AiModelProvider,
    val apiFormat: AiApiFormat = AiApiFormat.OPENAI_CHAT,
    val endpoint: String = "",
    val fallbackEndpoints: List<String> = emptyList(),
    val apiKey: String = "",
    val model: String = "",
    val savedModels: List<String> = emptyList(),
    val customHeaders: Map<String, String> = emptyMap(),
    val customTemperature: Double? = null,
    val topP: Double? = null,
    val maxOutputTokens: Int? = null,
    val timeoutSeconds: Int? = null,
    val extraBodyJson: String = "",
    val notes: String = "",
    val sourceLabel: String = "文本",
) {
    val canDirectSave: Boolean
        get() = endpoint.isNotBlank() &&
            model.isNotBlank() &&
            (apiKey.isNotBlank() || !requiresApiKeyForEndpoint(endpoint))
}

internal data class AiImportBatchResult(
    val sourceLabel: String,
    val items: List<AiImportedProfileCandidate>,
)

internal enum class AiExportFormat(
    val label: String,
    val description: String,
) {
    BILIPAI_LINK("BiliPai 链接", "bilipai://ai/import，完整保留协议、模型列表与自定义参数"),
    CC_SWITCH_LINK("CC Switch 链接", "ccswitch://v1/import，可直接导入 CC Switch"),
    MAGPIE_LINK("Magpie 链接", "magpie://import，可直接导入 Magpie 网关"),
    JSON_CONFIG("通用 JSON", "完整结构化 JSON，支持批量导出与导入"),
}

private val magpieLinkRegex = Regex(
    """(?:magpie://[^\s"'`<>]+|https?://usemagpie\.ai/import[^\s"'`<>]+)""",
    RegexOption.IGNORE_CASE,
)
private val ccSwitchOrBiliPaiLinkRegex = Regex(
    """(?:ccswitch|bilipai)://[^\s"'`<>]+""",
    RegexOption.IGNORE_CASE,
)
private val genericUrlRegex = Regex("""https?://[^\s"'`<>()\[\]{},;]+""", RegexOption.IGNORE_CASE)
private val genericLabeledKeyRegex = Regex(
    """(?i)(?:(?:openai|anthropic|deepseek|gemini|google|qwen|zhipu|moonshot|kimi|xai|openrouter|siliconflow|groq|mistral)_)?(?:api[_ -]?key|apikey|auth[_ -]?token|bearer[_ -]?token|token|bearer)\s*[:=\s]\s*["'`]?([A-Za-z0-9._-]{12,256})["'`]?"""
)
private val genericPrefixedKeyRegex = Regex(
    """\b((?:sk-ant-|sk-or-v1-|sk-proj-|sk-|xai-|gsk_|AIza)[A-Za-z0-9._-]{10,256})\b"""
)
private val genericModelRegex = Regex(
    """(?i)(?:^|[\s,;{])(?:(?:openai|anthropic|deepseek|gemini|google|default)_)?model(?:_id|_name)?\s*[:=]\s*["'`]?([A-Za-z0-9._:/-]{2,120})["'`]?"""
)

internal fun isSupportedAiImportDeepLink(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return false
    return trimmed.startsWith("ccswitch://", ignoreCase = true) ||
        trimmed.startsWith("magpie://", ignoreCase = true) ||
        trimmed.startsWith("https://usemagpie.ai/import", ignoreCase = true) ||
        trimmed.startsWith("http://usemagpie.ai/import", ignoreCase = true) ||
        trimmed.startsWith("bilipai://ai/import", ignoreCase = true) ||
        trimmed.startsWith("bilipai://ai-import", ignoreCase = true)
}

internal fun extractSupportedAiImportDeepLink(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.length > 32_768) return null
    magpieLinkRegex.find(trimmed)?.value?.let { return it }
    ccSwitchOrBiliPaiLinkRegex.find(trimmed)?.value?.takeIf { link ->
        link.startsWith("ccswitch://", ignoreCase = true) ||
            link.startsWith("bilipai://ai/import", ignoreCase = true) ||
            link.startsWith("bilipai://ai-import", ignoreCase = true)
    }?.let { return it }
    return null
}

private fun urlDecode(raw: String): String =
    runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)

private fun urlEncode(raw: String): String =
    URLEncoder.encode(raw, "UTF-8").replace("+", "%20")

private fun decodeBase64Flexible(encoded: String): String? {
    val clean = encoded.trim()
        .replace('-', '+')
        .replace('_', '/')
        .let { s ->
            val mod = s.length % 4
            if (mod == 0) s else s + "=".repeat(4 - mod)
        }
    return runCatching {
        String(Base64.getDecoder().decode(clean), StandardCharsets.UTF_8)
    }.getOrNull()
}

private fun parseQueryOrFragmentParams(rawParamString: String): Map<String, String> = buildMap {
    for (pair in rawParamString.split('&')) {
        if (pair.isBlank()) continue
        val idx = pair.indexOf('=')
        if (idx <= 0) continue
        val key = urlDecode(pair.substring(0, idx)).trim().lowercase(Locale.ROOT)
        val value = urlDecode(pair.substring(idx + 1)).trim()
        if (key.isNotEmpty() && value.isNotEmpty()) {
            put(key, value)
        }
    }
}

private fun splitCsvList(raw: String?): List<String> =
    raw.orEmpty()
        .split(',', '\n', ';')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

private fun inferProviderHint(
    nameHint: String?,
    endpoint: String?,
    apiKey: String?,
    format: AiApiFormat = AiApiFormat.OPENAI_CHAT,
): AiModelProvider {
    val lower = nameHint?.trim()?.lowercase(Locale.ROOT).orEmpty()
    val fromName = when {
        lower.contains("deepseek") -> AiModelProvider.DEEPSEEK
        lower.contains("openai") || lower.contains("chatgpt") || lower == "codex" -> AiModelProvider.OPEN_AI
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
    if (fromName != null) return fromName

    if (!endpoint.isNullOrBlank()) {
        val exact = AiModelProvider.forEndpoint(endpoint)
        if (exact != AiModelProvider.CUSTOM) return exact
        val host = endpoint.toHttpUrlOrNull()?.host.orEmpty()
        val byHost = AiModelProvider.entries.firstOrNull {
            it != AiModelProvider.CUSTOM &&
                it.endpoint.toHttpUrlOrNull()?.host.equals(host, ignoreCase = true)
        }
        if (byHost != null) return byHost
    }

    if (!apiKey.isNullOrBlank()) {
        when {
            apiKey.startsWith("sk-ant-") -> return AiModelProvider.CLAUDE
            apiKey.startsWith("sk-or-") -> return AiModelProvider.OPEN_ROUTER
            apiKey.startsWith("AIza") -> return AiModelProvider.GEMINI
            apiKey.startsWith("xai-") -> return AiModelProvider.XAI
        }
    }

    return when (format) {
        AiApiFormat.ANTHROPIC_MESSAGES -> AiModelProvider.CLAUDE
        AiApiFormat.GEMINI_NATIVE -> AiModelProvider.GEMINI
        else -> AiModelProvider.CUSTOM
    }
}

private fun defaultDisplayName(
    explicitName: String?,
    provider: AiModelProvider,
    endpoint: String,
    format: AiApiFormat,
): String {
    val clean = explicitName?.trim().orEmpty()
    if (clean.isNotEmpty()) return clean
    val host = endpoint.toHttpUrlOrNull()?.host.orEmpty()
    if (provider != AiModelProvider.CUSTOM) {
        val base = provider.toVendor().displayName
        return if (host.isNotEmpty() && !provider.endpoint.contains(host, ignoreCase = true)) {
            "$base ($host)"
        } else {
            base
        }
    }
    if (host.isNotEmpty()) {
        val port = endpoint.toHttpUrlOrNull()?.port
        return when {
            isLocalOrPrivateAiHost(host) && port == 11434 -> "Ollama ($host)"
            isLocalOrPrivateAiHost(host) && port == 3425 -> "Magpie 网关 ($host)"
            isLocalOrPrivateAiHost(host) && port == 1234 -> "LM Studio ($host)"
            else -> "$host (${format.shortLabel})"
        }
    }
    return "自定义模型配置"
}

/**
 * 解析 Magpie 导入链接：
 * - `magpie://import?name=...&chat=...&responses=...&anthropic=...&gemini=...&key=...&models=m1,m2`
 * - `https://usemagpie.ai/import#name=...&chat=...&anthropic=...&key=...&models=...`
 * 若同一条链接同时携带多个协议族地址（如 `chat=` + `anthropic=`），自动拆分为可多选的批量导入项。
 */
private fun parseMagpieImportLink(trimmed: String): AiImportBatchResult? {
    val link = magpieLinkRegex.find(trimmed)?.value ?: return null
    val hashIdx = link.indexOf('#')
    val queryIdx = link.indexOf('?')
    val mergedParams = linkedMapOf<String, String>()
    if (queryIdx >= 0) {
        val queryPart = if (hashIdx > queryIdx) link.substring(queryIdx + 1, hashIdx) else link.substring(queryIdx + 1)
        mergedParams.putAll(parseQueryOrFragmentParams(queryPart))
    }
    if (hashIdx >= 0 && hashIdx < link.lastIndex) {
        mergedParams.putAll(parseQueryOrFragmentParams(link.substring(hashIdx + 1)))
    }
    if (mergedParams.isEmpty()) return null

    val baseName = mergedParams["name"] ?: mergedParams["provider"] ?: ""
    val apiKey = mergedParams["key"] ?: mergedParams["apikey"] ?: mergedParams["api_key"] ?: mergedParams["token"] ?: ""
    val models = splitCsvList(mergedParams["models"] ?: mergedParams["model"])

    val familySpecs = listOf(
        "chat" to AiApiFormat.OPENAI_CHAT,
        "openai" to AiApiFormat.OPENAI_CHAT,
        "responses" to AiApiFormat.OPENAI_RESPONSES,
        "anthropic" to AiApiFormat.ANTHROPIC_MESSAGES,
        "gemini" to AiApiFormat.GEMINI_NATIVE,
    )
    val resolvedFamilies = mutableListOf<Pair<AiApiFormat, String>>()
    for ((paramKey, format) in familySpecs) {
        val rawUrl = mergedParams[paramKey] ?: continue
        val normalized = previewNormalizedAiEndpointForFormat(rawUrl, format) ?: continue
        if (resolvedFamilies.none { it.first == format && it.second == normalized }) {
            resolvedFamilies += format to normalized
        }
    }

    // 兜底：若用户用了 endpoint= / url=
    if (resolvedFamilies.isEmpty()) {
        val fallbackUrl = mergedParams["endpoint"] ?: mergedParams["base_url"] ?: mergedParams["url"]
        if (!fallbackUrl.isNullOrBlank()) {
            val fmt = AiApiFormat.fromWireKey(mergedParams["apiformat"] ?: mergedParams["api_format"])
                ?: inferAiApiFormatFromEndpoint(fallbackUrl)
            previewNormalizedAiEndpointForFormat(fallbackUrl, fmt)?.let {
                resolvedFamilies += fmt to it
            }
        }
    }

    if (resolvedFamilies.isEmpty() && apiKey.isBlank() && models.isEmpty()) return null

    val multi = resolvedFamilies.size > 1
    val candidates = if (resolvedFamilies.isEmpty()) {
        val provider = inferProviderHint(baseName, null, apiKey, AiApiFormat.OPENAI_CHAT)
        val defaultModel = models.firstOrNull() ?: provider.defaultModel
        listOf(
            AiImportedProfileCandidate(
                name = defaultDisplayName(baseName, provider, "", AiApiFormat.OPENAI_CHAT),
                provider = provider,
                apiFormat = AiApiFormat.OPENAI_CHAT,
                endpoint = provider.endpoint,
                apiKey = apiKey,
                model = defaultModel,
                savedModels = models,
                sourceLabel = "Magpie 链接",
            )
        )
    } else {
        resolvedFamilies.map { (format, normalizedEndpoint) ->
            val provider = inferProviderHint(baseName, normalizedEndpoint, apiKey, format)
            val filteredModels = if (multi && models.isNotEmpty()) {
                val matched = models.filter { m ->
                    val lower = m.lowercase(Locale.ROOT)
                    when (format) {
                        AiApiFormat.ANTHROPIC_MESSAGES -> lower.contains("claude")
                        AiApiFormat.GEMINI_NATIVE -> lower.contains("gemini")
                        AiApiFormat.OPENAI_RESPONSES -> lower.contains("gpt") || lower.contains("o3") || lower.contains("o4") || lower.contains("codex")
                        AiApiFormat.OPENAI_CHAT -> true
                    }
                }
                matched.ifEmpty { models }
            } else {
                models
            }
            val profileName = when {
                baseName.isNotBlank() && multi -> "$baseName (${format.shortLabel})"
                else -> defaultDisplayName(baseName, provider, normalizedEndpoint, format)
            }
            AiImportedProfileCandidate(
                name = profileName,
                provider = provider,
                apiFormat = format,
                endpoint = normalizedEndpoint,
                apiKey = apiKey,
                model = filteredModels.firstOrNull() ?: provider.defaultModel,
                savedModels = filteredModels,
                sourceLabel = "Magpie 链接",
            )
        }
    }

    return AiImportBatchResult(
        sourceLabel = "Magpie 链接",
        items = candidates,
    )
}

/**
 * 解析 CC Switch 与 BiliPai 快捷导入深链：
 * - `ccswitch://v1/import?resource=provider&app=claude&name=...&apiKey=...&bearerToken=...&endpoint=url1,url2&apiFormat=anthropic&model=...&haikuModel=...&sonnetModel=...&opusModel=...&config=<base64>`
 * - `bilipai://ai/import?name=...&endpoint=...&apiKey=...&model=...&models=...&apiFormat=...` 或 `bilipai://ai/import?payload=<base64>`
 */
private fun parseCcSwitchOrBiliPaiDeepLink(trimmed: String): AiImportBatchResult? {
    val link = ccSwitchOrBiliPaiLinkRegex.find(trimmed)?.value ?: return null
    val isCcSwitch = link.startsWith("ccswitch://", ignoreCase = true)
    val queryStart = link.indexOf('?')
    if (queryStart < 0 || queryStart >= link.lastIndex) return null
    val params = parseQueryOrFragmentParams(link.substring(queryStart + 1))
    val resource = params["resource"].orEmpty()
    if (isCcSwitch && resource.isNotEmpty() && !resource.equals("provider", ignoreCase = true)) {
        return null
    }
    val sourceLabel = if (isCcSwitch) "CC Switch 链接" else "BiliPai 导入链接"

    // 优先检查 Base64 payload / config
    val encodedConfig = params["payload"] ?: params["config"]
    if (!encodedConfig.isNullOrBlank()) {
        val decoded = decodeBase64Flexible(encodedConfig)
        if (!decoded.isNullOrBlank()) {
            val inner = parseUniversalAiImport(decoded)
            if (inner != null && inner.items.isNotEmpty()) {
                val overrideName = params["name"]
                val overrideKey = params["apikey"] ?: params["api_key"] ?: params["bearertoken"] ?: params["key"]
                val adjusted = inner.items.mapIndexed { idx, item ->
                    item.copy(
                        name = if (idx == 0 && !overrideName.isNullOrBlank()) overrideName else item.name,
                        apiKey = if (item.apiKey.isBlank() && !overrideKey.isNullOrBlank()) overrideKey else item.apiKey,
                        sourceLabel = sourceLabel,
                    )
                }
                return AiImportBatchResult(sourceLabel = sourceLabel, items = adjusted)
            }
        }
    }

    val appSlot = params["app"].orEmpty().lowercase(Locale.ROOT)
    val explicitFormat = AiApiFormat.fromWireKey(params["apiformat"] ?: params["api_format"] ?: params["format"])
    val inferredFormatFromApp = when (appSlot) {
        "claude", "claude-desktop" -> AiApiFormat.ANTHROPIC_MESSAGES
        "gemini" -> AiApiFormat.GEMINI_NATIVE
        "codex" -> AiApiFormat.OPENAI_RESPONSES
        else -> null
    }

    val rawEndpoints = splitCsvList(params["endpoint"] ?: params["baseurl"] ?: params["base_url"] ?: params["url"])
    val firstRawEndpoint = rawEndpoints.firstOrNull()
    val apiFormat = explicitFormat
        ?: firstRawEndpoint?.let { url ->
            val byUrl = inferAiApiFormatFromEndpoint(url)
            if (byUrl != AiApiFormat.OPENAI_CHAT) byUrl else inferredFormatFromApp ?: AiApiFormat.OPENAI_CHAT
        }
        ?: inferredFormatFromApp
        ?: AiApiFormat.OPENAI_CHAT

    val normalizedEndpoints = rawEndpoints.mapNotNull { previewNormalizedAiEndpointForFormat(it, apiFormat) }
    val primaryEndpoint = normalizedEndpoints.firstOrNull().orEmpty()
    val fallbackEndpoints = normalizedEndpoints.drop(1) +
        splitCsvList(params["fallbacks"] ?: params["fallback_endpoints"])
            .mapNotNull { previewNormalizedAiEndpointForFormat(it, apiFormat) }
            .filter { it != primaryEndpoint }

    val apiKey = params["apikey"] ?: params["api_key"] ?: params["bearertoken"] ?: params["bearer_token"]
        ?: params["key"] ?: params["token"] ?: ""

    val extraModels = buildList {
        params["model"]?.let(::add)
        params["default_model"]?.let(::add)
        params["model_id"]?.let(::add)
        params["sonnetmodel"]?.let(::add)
        params["opusmodel"]?.let(::add)
        params["haikumodel"]?.let(::add)
        addAll(splitCsvList(params["models"]))
    }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    if (primaryEndpoint.isBlank() && apiKey.isBlank() && extraModels.isEmpty()) return null

    val nameHint = params["provider"] ?: params["name"] ?: params["app"]
    val provider = inferProviderHint(nameHint, primaryEndpoint.ifBlank { null }, apiKey.ifBlank { null }, apiFormat)
    val activeModel = extraModels.firstOrNull() ?: provider.defaultModel
    val profileName = defaultDisplayName(params["name"], provider, primaryEndpoint, apiFormat)

    return AiImportBatchResult(
        sourceLabel = sourceLabel,
        items = listOf(
            AiImportedProfileCandidate(
                name = profileName,
                provider = provider,
                apiFormat = apiFormat,
                endpoint = primaryEndpoint,
                fallbackEndpoints = fallbackEndpoints.distinct(),
                apiKey = apiKey,
                model = activeModel,
                savedModels = extraModels,
                notes = params["notes"].orEmpty(),
                sourceLabel = sourceLabel,
            )
        ),
    )
}

private fun JsonObject.firstString(vararg keys: String): String? = keys.firstNotNullOfOrNull { k ->
    (this[k] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotEmpty() }
}

private fun JsonObject.extractStringList(vararg keys: String): List<String> {
    for (k in keys) {
        val el = this[k] ?: continue
        when (el) {
            is JsonArray -> {
                val list = el.mapNotNull { item ->
                    when (item) {
                        is JsonPrimitive -> item.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                        is JsonObject -> item.firstString("id", "model", "name")
                        else -> null
                    }
                }.distinct()
                if (list.isNotEmpty()) return list
            }
            is JsonObject -> {
                val keysList = el.keys.map { it.trim() }.filter { it.isNotEmpty() }
                if (keysList.isNotEmpty()) return keysList
            }
            is JsonPrimitive -> {
                val list = splitCsvList(el.contentOrNull)
                if (list.isNotEmpty()) return list
            }
        }
    }
    return emptyList()
}

private fun JsonObject.extractHeaders(): Map<String, String> {
    val obj = (this["customHeaders"] as? JsonObject)
        ?: (this["custom_headers"] as? JsonObject)
        ?: (this["headers"] as? JsonObject)
        ?: return emptyMap()
    return buildMap {
        for ((k, v) in obj) {
            val valStr = (v as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (k.isNotBlank() && valStr.isNotEmpty()) put(k.trim(), valStr)
        }
    }
}

private fun parseSingleProviderJsonObject(
    obj: JsonObject,
    fallbackName: String = "",
    sourceLabel: String = "JSON 配置",
): AiImportedProfileCandidate? {
    // Claude Code settings.json: { "env": { "ANTHROPIC_API_KEY": ..., "ANTHROPIC_BASE_URL": ... } }
    val envObj = obj["env"] as? JsonObject
    if (envObj != null) {
        val anthropicKey = envObj.firstString("ANTHROPIC_AUTH_TOKEN", "ANTHROPIC_API_KEY")
        val anthropicBase = envObj.firstString("ANTHROPIC_BASE_URL")
        val anthropicModels = listOfNotNull(
            envObj.firstString("ANTHROPIC_MODEL"),
            envObj.firstString("ANTHROPIC_DEFAULT_SONNET_MODEL"),
            envObj.firstString("ANTHROPIC_DEFAULT_OPUS_MODEL"),
            envObj.firstString("ANTHROPIC_DEFAULT_HAIKU_MODEL"),
            envObj.firstString("ANTHROPIC_SMALL_FAST_MODEL"),
        ).distinct()
        if (anthropicKey != null || anthropicBase != null || anthropicModels.isNotEmpty()) {
            val endpoint = anthropicBase?.let { previewNormalizedAiEndpointForFormat(it, AiApiFormat.ANTHROPIC_MESSAGES) }
                ?: normalizeAiEndpointForFormat("https://api.anthropic.com", AiApiFormat.ANTHROPIC_MESSAGES)
            val name = obj.firstString("name") ?: fallbackName.ifBlank { "Claude Code 导入" }
            return AiImportedProfileCandidate(
                name = name,
                provider = AiModelProvider.CLAUDE,
                apiFormat = AiApiFormat.ANTHROPIC_MESSAGES,
                endpoint = endpoint,
                apiKey = anthropicKey.orEmpty(),
                model = anthropicModels.firstOrNull() ?: AiModelProvider.CLAUDE.defaultModel,
                savedModels = anthropicModels,
                sourceLabel = "Claude Code 配置",
            )
        }
    }

    // Nested settingsConfig (CC Switch SQLite/JSON export style)
    val settingsConfig = obj["settingsConfig"] as? JsonObject
        ?: obj["settings_config"] as? JsonObject
        ?: obj["options"] as? JsonObject

    val nestedEnv = settingsConfig?.get("env") as? JsonObject
    if (nestedEnv != null) {
        val merged = JsonObject(
            mapOf(
                "name" to JsonPrimitive(obj.firstString("name") ?: fallbackName),
                "env" to nestedEnv,
            )
        )
        parseSingleProviderJsonObject(merged, fallbackName, "CC Switch JSON")?.let { return it }
    }

    val rawEndpoint = obj.firstString("endpoint", "base_url", "baseUrl", "api_base", "apiBase", "url")
        ?: settingsConfig?.firstString("endpoint", "base_url", "baseUrl", "baseURL", "api_base", "url")
    val apiKey = obj.firstString("api_key", "apiKey", "key", "token", "bearerToken", "bearer_token")
        ?: settingsConfig?.firstString("api_key", "apiKey", "key", "token", "OPENAI_API_KEY", "GEMINI_API_KEY")
        ?: ""
    val explicitFormat = AiApiFormat.fromWireKey(
        obj.firstString("apiFormat", "api_format", "format", "wire_api", "wireApi", "protocol")
            ?: settingsConfig?.firstString("apiFormat", "api_format", "wire_api")
    )
    val apiFormat = explicitFormat
        ?: rawEndpoint?.let(::inferAiApiFormatFromEndpoint)
        ?: AiApiFormat.OPENAI_CHAT

    val normalizedEndpoint = rawEndpoint?.let { previewNormalizedAiEndpointForFormat(it, apiFormat) }.orEmpty()
    val fallbackEndpoints = obj.extractStringList("fallbackEndpoints", "fallback_endpoints", "fallbacks")
        .mapNotNull { previewNormalizedAiEndpointForFormat(it, apiFormat) }
        .filter { it != normalizedEndpoint }

    val primaryModel = obj.firstString("model", "model_id", "modelId", "default_model", "defaultModel")
        ?: settingsConfig?.firstString("model", "default_model", "GEMINI_MODEL")
        ?: ""
    val savedModels = buildList {
        if (primaryModel.isNotBlank()) add(primaryModel)
        addAll(obj.extractStringList("savedModels", "saved_models", "models"))
        settingsConfig?.let { addAll(it.extractStringList("models")) }
    }.distinct()

    if (normalizedEndpoint.isBlank() && apiKey.isBlank() && savedModels.isEmpty()) return null

    val nameHint = obj.firstString("name", "provider", "id") ?: fallbackName
    val provider = inferProviderHint(
        nameHint = obj.firstString("provider") ?: nameHint,
        endpoint = normalizedEndpoint.ifBlank { null },
        apiKey = apiKey.ifBlank { null },
        format = apiFormat,
    )
    val displayName = defaultDisplayName(
        explicitName = obj.firstString("name") ?: fallbackName.takeIf { it.isNotBlank() },
        provider = provider,
        endpoint = normalizedEndpoint,
        format = apiFormat,
    )

    val customTemp = (obj["customTemperature"] as? JsonPrimitive)?.doubleOrNull
        ?: (obj["temperature"] as? JsonPrimitive)?.doubleOrNull
    val topP = (obj["topP"] as? JsonPrimitive)?.doubleOrNull
        ?: (obj["top_p"] as? JsonPrimitive)?.doubleOrNull
    val maxOutput = (obj["maxOutputTokens"] as? JsonPrimitive)?.intOrNull
        ?: (obj["max_output_tokens"] as? JsonPrimitive)?.intOrNull
    val timeoutSec = (obj["timeoutSeconds"] as? JsonPrimitive)?.intOrNull
        ?: (obj["timeout_seconds"] as? JsonPrimitive)?.intOrNull
    val extraBody = obj.firstString("extraBodyJson", "extra_body_json")
        ?: (obj["extraBody"] as? JsonObject)?.toString()
        ?: (obj["extra_body"] as? JsonObject)?.toString()
        ?: ""

    return AiImportedProfileCandidate(
        name = displayName,
        provider = provider,
        apiFormat = apiFormat,
        endpoint = normalizedEndpoint,
        fallbackEndpoints = fallbackEndpoints,
        apiKey = apiKey,
        model = savedModels.firstOrNull() ?: provider.defaultModel,
        savedModels = savedModels,
        customHeaders = obj.extractHeaders().ifEmpty { settingsConfig?.extractHeaders().orEmpty() },
        customTemperature = customTemp,
        topP = topP,
        maxOutputTokens = maxOutput,
        timeoutSeconds = timeoutSec,
        extraBodyJson = extraBody,
        notes = obj.firstString("notes", "note", "description").orEmpty(),
        sourceLabel = sourceLabel,
    )
}

private fun parseJsonImportBatch(trimmed: String): AiImportBatchResult? {
    if (!(trimmed.startsWith("{") && trimmed.endsWith("}")) &&
        !(trimmed.startsWith("[") && trimmed.endsWith("]"))
    ) return null
    val root = runCatching { Json.parseToJsonElement(trimmed) }.getOrNull() ?: return null

    if (root is JsonArray) {
        val items = root.mapNotNull { el ->
            (el as? JsonObject)?.let { parseSingleProviderJsonObject(it, sourceLabel = "JSON 批量配置") }
        }
        return items.takeIf { it.isNotEmpty() }?.let { AiImportBatchResult("JSON 批量配置", it) }
    }

    val obj = root as? JsonObject ?: return null

    // Multi-provider containers: BiliPai / CC Switch / Magpie / OpenCode ("profiles", "providers", "provider")
    for (containerKey in listOf("profiles", "providers", "provider")) {
        val container = obj[containerKey] ?: continue
        val label = when {
            obj.firstString("schema")?.contains("bilipai", ignoreCase = true) == true -> "BiliPai 配置包"
            containerKey == "provider" -> "OpenCode 配置"
            else -> "JSON 批量配置"
        }
        when (container) {
            is JsonArray -> {
                val items = container.mapNotNull { el ->
                    (el as? JsonObject)?.let { parseSingleProviderJsonObject(it, sourceLabel = label) }
                }
                if (items.isNotEmpty()) return AiImportBatchResult(label, items)
            }
            is JsonObject -> {
                val items = container.entries.mapNotNull { (key, el) ->
                    (el as? JsonObject)?.let { parseSingleProviderJsonObject(it, fallbackName = key, sourceLabel = label) }
                }
                if (items.isNotEmpty()) return AiImportBatchResult(label, items)
            }
            else -> Unit
        }
    }

    // Single provider object (or Claude Code settings.json)
    val single = parseSingleProviderJsonObject(obj) ?: return null
    return AiImportBatchResult(single.sourceLabel, listOf(single))
}

/**
 * 解析 Codex `config.toml`（支持 top-level `model` / `model_provider` 与 `[model_providers.<id>]` 表）。
 */
private fun parseCodexTomlImport(trimmed: String): AiImportBatchResult? {
    if (!trimmed.contains("[model_providers.") && !trimmed.contains("model_provider")) return null
    var topModel = ""
    var topProvider = ""
    val providerBlocks = linkedMapOf<String, MutableMap<String, String>>()
    var currentProviderId: String? = null
    val kvRegex = Regex("""^([A-Za-z0-9_.-]+)\s*=\s*["']([^"']*)["']""")
    val sectionRegex = Regex("""^\[model_providers\.([^\]]+)]$""")

    for (rawLine in trimmed.lineSequence()) {
        val line = rawLine.substringBefore('#').trim()
        if (line.isEmpty()) continue
        if (line.startsWith("[")) {
            val sec = sectionRegex.matchEntire(line)
            currentProviderId = sec?.groupValues?.get(1)?.trim()?.trim('"', '\'')
            if (currentProviderId != null) {
                providerBlocks.getOrPut(currentProviderId) { linkedMapOf() }
            }
            continue
        }
        val kv = kvRegex.matchEntire(line) ?: continue
        val key = kv.groupValues[1].trim()
        val value = kv.groupValues[2].trim()
        if (currentProviderId == null) {
            when (key) {
                "model" -> topModel = value
                "model_provider" -> topProvider = value
            }
        } else {
            providerBlocks.getOrPut(currentProviderId) { linkedMapOf() }[key] = value
        }
    }

    if (providerBlocks.isEmpty()) return null
    val candidates = providerBlocks.mapNotNull { (id, fields) ->
        val rawUrl = fields["base_url"] ?: fields["endpoint"] ?: return@mapNotNull null
        val format = AiApiFormat.fromWireKey(fields["wire_api"]) ?: AiApiFormat.OPENAI_RESPONSES
        val endpoint = previewNormalizedAiEndpointForFormat(rawUrl, format) ?: return@mapNotNull null
        val apiKey = fields["api_key"] ?: fields["experimental_bearer_token"] ?: ""
        val name = fields["name"] ?: id
        val model = fields["model"] ?: if (topProvider.isEmpty() || topProvider == id) topModel else ""
        val provider = inferProviderHint(name, endpoint, apiKey, format)
        AiImportedProfileCandidate(
            name = name,
            provider = provider,
            apiFormat = format,
            endpoint = endpoint,
            apiKey = apiKey,
            model = model.ifBlank { provider.defaultModel },
            savedModels = listOfNotNull(model.takeIf { it.isNotBlank() }),
            sourceLabel = "Codex TOML",
        )
    }
    return candidates.takeIf { it.isNotEmpty() }?.let { AiImportBatchResult("Codex TOML", it) }
}

private fun parseEnvStyleImport(trimmed: String): AiImportBatchResult? {
    val env = linkedMapOf<String, String>()
    val envLineRegex = Regex("""^(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.+)$""")
    for (rawLine in trimmed.lineSequence()) {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("#")) continue
        val m = envLineRegex.matchEntire(line) ?: continue
        val k = m.groupValues[1].uppercase(Locale.ROOT)
        val v = m.groupValues[2].trim().trim('"', '\'', '`')
        if (v.isNotEmpty()) env[k] = v
    }
    if (env.isEmpty()) return null

    val items = mutableListOf<AiImportedProfileCandidate>()

    // Anthropic env vars
    val antKey = env["ANTHROPIC_AUTH_TOKEN"] ?: env["ANTHROPIC_API_KEY"]
    val antBase = env["ANTHROPIC_BASE_URL"]
    if (antKey != null || antBase != null) {
        val fmt = AiApiFormat.ANTHROPIC_MESSAGES
        val ep = antBase?.let { previewNormalizedAiEndpointForFormat(it, fmt) }
            ?: normalizeAiEndpointForFormat("https://api.anthropic.com", fmt)
        val mdl = env["ANTHROPIC_MODEL"] ?: AiModelProvider.CLAUDE.defaultModel
        items += AiImportedProfileCandidate(
            name = defaultDisplayName("Claude", AiModelProvider.CLAUDE, ep, fmt),
            provider = AiModelProvider.CLAUDE,
            apiFormat = fmt,
            endpoint = ep,
            apiKey = antKey.orEmpty(),
            model = mdl,
            savedModels = listOfNotNull(env["ANTHROPIC_MODEL"]),
            sourceLabel = "环境变量",
        )
    }

    // Gemini env vars
    val gemKey = env["GEMINI_API_KEY"] ?: env["GOOGLE_API_KEY"]
    val gemBase = env["GOOGLE_GEMINI_BASE_URL"] ?: env["GEMINI_BASE_URL"]
    if (gemKey != null || gemBase != null) {
        val fmt = AiApiFormat.GEMINI_NATIVE
        val ep = gemBase?.let { previewNormalizedAiEndpointForFormat(it, fmt) }
            ?: normalizeAiEndpointForFormat("https://generativelanguage.googleapis.com/v1beta", fmt)
        val mdl = env["GEMINI_MODEL"] ?: AiModelProvider.GEMINI.defaultModel
        items += AiImportedProfileCandidate(
            name = defaultDisplayName("Gemini", AiModelProvider.GEMINI, ep, fmt),
            provider = AiModelProvider.GEMINI,
            apiFormat = fmt,
            endpoint = ep,
            apiKey = gemKey.orEmpty(),
            model = mdl,
            savedModels = listOfNotNull(env["GEMINI_MODEL"]),
            sourceLabel = "环境变量",
        )
    }

    // OpenAI / DeepSeek / OpenRouter / Ollama env vars
    val oaKey = env["OPENAI_API_KEY"] ?: env["DEEPSEEK_API_KEY"] ?: env["OPENROUTER_API_KEY"] ?: env["API_KEY"]
    val oaBase = env["OPENAI_BASE_URL"] ?: env["OPENAI_API_BASE"] ?: env["DEEPSEEK_BASE_URL"]
        ?: env["OLLAMA_HOST"] ?: env["BASE_URL"]
    if (oaKey != null || oaBase != null) {
        val ep = oaBase?.let { previewNormalizedAiEndpointForFormat(it, AiApiFormat.OPENAI_CHAT) }.orEmpty()
        val provider = when {
            env.containsKey("DEEPSEEK_API_KEY") && ep.isBlank() -> AiModelProvider.DEEPSEEK
            env.containsKey("OPENROUTER_API_KEY") && ep.isBlank() -> AiModelProvider.OPEN_ROUTER
            else -> inferProviderHint(null, ep.ifBlank { null }, oaKey, AiApiFormat.OPENAI_CHAT)
        }
        val finalEp = ep.ifBlank { provider.endpoint }
        val mdl = env["OPENAI_MODEL"] ?: env["MODEL"] ?: provider.defaultModel
        items += AiImportedProfileCandidate(
            name = defaultDisplayName(null, provider, finalEp, AiApiFormat.OPENAI_CHAT),
            provider = provider,
            apiFormat = AiApiFormat.OPENAI_CHAT,
            endpoint = finalEp,
            apiKey = oaKey.orEmpty(),
            model = mdl,
            savedModels = listOfNotNull(env["OPENAI_MODEL"] ?: env["MODEL"]),
            sourceLabel = "环境变量",
        )
    }

    return items.takeIf { it.isNotEmpty() }?.let { AiImportBatchResult("环境变量", it) }
}

/**
 * 统一智能解析入口（支持 Magpie 链接、CC Switch 链接、BiliPai 链接、Claude Code JSON、
 * Codex TOML、OpenCode JSON、JSON 批量备份、.env 环境变量以及自由剪贴板文本）。
 */
internal fun parseUniversalAiImport(rawText: String): AiImportBatchResult? {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty() || trimmed.length > 256_000) return null

    parseMagpieImportLink(trimmed)?.let { return it }
    parseCcSwitchOrBiliPaiDeepLink(trimmed)?.let { return it }
    parseJsonImportBatch(trimmed)?.let { return it }
    parseCodexTomlImport(trimmed)?.let { return it }
    parseEnvStyleImport(trimmed)?.let { return it }

    // Plain text fallback (relay dashboard copy-paste)
    val matchedUrl = genericUrlRegex.findAll(trimmed)
        .map { it.value.trimEnd('.', ',', ';', ')', ']', '}', '"', '\'', '`') }
        .firstNotNullOfOrNull { candidate ->
            val fmt = inferAiApiFormatFromEndpoint(candidate)
            previewNormalizedAiEndpointForFormat(candidate, fmt)?.let { fmt to it }
        }
    val matchedKey = genericPrefixedKeyRegex.find(trimmed)?.groupValues?.get(1)
        ?: genericLabeledKeyRegex.find(trimmed)?.groupValues?.get(1)
            ?.takeUnless { it.startsWith("http", ignoreCase = true) }
    val matchedModel = genericModelRegex.find(trimmed)?.groupValues?.get(1)
        ?.takeUnless { it.startsWith("http", ignoreCase = true) }

    if (matchedUrl == null && matchedKey == null && matchedModel == null) return null

    val format = matchedUrl?.first ?: AiApiFormat.OPENAI_CHAT
    val endpoint = matchedUrl?.second.orEmpty()
    val provider = inferProviderHint(null, endpoint.ifBlank { null }, matchedKey, format)
    return AiImportBatchResult(
        sourceLabel = "剪贴板文本",
        items = listOf(
            AiImportedProfileCandidate(
                name = defaultDisplayName(null, provider, endpoint, format),
                provider = provider,
                apiFormat = format,
                endpoint = endpoint,
                apiKey = matchedKey.orEmpty(),
                model = matchedModel ?: provider.defaultModel,
                savedModels = listOfNotNull(matchedModel),
                sourceLabel = "剪贴板文本",
            )
        ),
    )
}

/**
 * 导出单个配置为 BiliPai / CC Switch / Magpie 快捷链接或通用 JSON。
 * 默认不包含 API Key 与敏感请求头；仅在用户显式勾选 [includeSecrets] 时附带。
 */
internal fun exportAiProfile(
    profile: AiProviderProfile,
    apiKey: String = "",
    format: AiExportFormat,
    includeSecrets: Boolean = false,
): String {
    val exportedKey = if (includeSecrets) apiKey.trim() else ""
    return when (format) {
        AiExportFormat.BILIPAI_LINK -> buildString {
            append("bilipai://ai/import?")
            val params = mutableListOf<Pair<String, String>>()
            if (profile.name.isNotBlank()) params += "name" to profile.name
            params += "apiFormat" to profile.apiFormat.wireKey
            if (profile.endpoint.isNotBlank()) {
                val allEps = listOf(profile.endpoint) + profile.fallbackEndpoints
                params += "endpoint" to allEps.joinToString(",")
            }
            if (profile.model.isNotBlank()) params += "model" to profile.model
            val allModels = profile.savedModels.filter { it.isNotBlank() }.distinct()
            if (allModels.isNotEmpty()) params += "models" to allModels.joinToString(",")
            if (exportedKey.isNotEmpty()) params += "apiKey" to exportedKey
            if (profile.notes.isNotBlank()) params += "notes" to profile.notes
            append(params.joinToString("&") { (k, v) -> "$k=${urlEncode(v)}" })
        }
        AiExportFormat.CC_SWITCH_LINK -> buildString {
            append("ccswitch://v1/import?resource=provider&")
            val app = when (profile.apiFormat) {
                AiApiFormat.ANTHROPIC_MESSAGES -> "claude"
                AiApiFormat.GEMINI_NATIVE -> "gemini"
                AiApiFormat.OPENAI_RESPONSES -> "codex"
                AiApiFormat.OPENAI_CHAT -> "opencode"
            }
            val params = mutableListOf(
                "app" to app,
                "name" to profile.name.ifBlank { profile.provider.toVendor().displayName },
                "apiFormat" to profile.apiFormat.wireKey,
            )
            if (profile.endpoint.isNotBlank()) {
                val allEps = listOf(profile.endpoint) + profile.fallbackEndpoints
                params += "endpoint" to allEps.joinToString(",")
            }
            if (profile.model.isNotBlank()) params += "model" to profile.model
            val allModels = profile.savedModels.filter { it.isNotBlank() }.distinct()
            if (allModels.isNotEmpty()) params += "models" to allModels.joinToString(",")
            if (exportedKey.isNotEmpty()) params += "apiKey" to exportedKey
            append(params.joinToString("&") { (k, v) -> "$k=${urlEncode(v)}" })
        }
        AiExportFormat.MAGPIE_LINK -> buildString {
            append("magpie://import?")
            val params = mutableListOf<Pair<String, String>>()
            params += "name" to profile.name.ifBlank { profile.provider.toVendor().displayName }
            val familyKey = when (profile.apiFormat) {
                AiApiFormat.OPENAI_CHAT -> "chat"
                AiApiFormat.OPENAI_RESPONSES -> "responses"
                AiApiFormat.ANTHROPIC_MESSAGES -> "anthropic"
                AiApiFormat.GEMINI_NATIVE -> "gemini"
            }
            if (profile.endpoint.isNotBlank()) {
                val magpieBase = when (profile.apiFormat) {
                    AiApiFormat.OPENAI_CHAT -> profile.endpoint.removeSuffix("/chat/completions")
                    AiApiFormat.OPENAI_RESPONSES -> profile.endpoint.removeSuffix("/responses")
                    AiApiFormat.ANTHROPIC_MESSAGES -> profile.endpoint.removeSuffix("/v1/messages").removeSuffix("/messages")
                    AiApiFormat.GEMINI_NATIVE -> profile.endpoint
                }
                params += familyKey to magpieBase
            }
            val models = (listOf(profile.model) + profile.savedModels).filter { it.isNotBlank() }.distinct()
            if (models.isNotEmpty()) params += "models" to models.joinToString(",")
            if (exportedKey.isNotEmpty()) params += "key" to exportedKey
            append(params.joinToString("&") { (k, v) -> "$k=${urlEncode(v)}" })
        }
        AiExportFormat.JSON_CONFIG -> exportAiProfilesJson(
            profiles = listOf(profile to exportedKey),
            includeSecrets = includeSecrets,
        )
    }
}

internal fun exportAiProfilesJson(
    profiles: List<Pair<AiProviderProfile, String>>,
    includeSecrets: Boolean = false,
): String {
    val json = Json { prettyPrint = true }
    val root = buildJsonObject {
        put("schema", "bilipai.ai.providers.v1")
        putJsonArray("providers") {
            for ((profile, rawKey) in profiles) {
                addJsonObject {
                    put("name", profile.name.ifBlank { profile.provider.toVendor().displayName })
                    put("provider", profile.provider.name.lowercase(Locale.ROOT))
                    put("apiFormat", profile.apiFormat.wireKey)
                    put("endpoint", profile.endpoint)
                    if (profile.fallbackEndpoints.isNotEmpty()) {
                        putJsonArray("fallbackEndpoints") { profile.fallbackEndpoints.forEach { add(it) } }
                    }
                    put("model", profile.model)
                    if (profile.savedModels.isNotEmpty()) {
                        putJsonArray("savedModels") { profile.savedModels.forEach { add(it) } }
                    }
                    if (includeSecrets && rawKey.isNotBlank()) {
                        put("apiKey", rawKey.trim())
                    }
                    if (profile.customHeaders.isNotEmpty()) {
                        putJsonObject("customHeaders") {
                            for ((k, v) in profile.customHeaders) {
                                val sensitive = k.contains("key", true) ||
                                    k.contains("token", true) ||
                                    k.contains("auth", true) ||
                                    k.contains("secret", true)
                                if (includeSecrets || !sensitive) {
                                    put(k, v)
                                }
                            }
                        }
                    }
                    profile.customTemperature?.let { put("customTemperature", it) }
                    profile.topP?.let { put("topP", it) }
                    profile.maxOutputTokens?.let { put("maxOutputTokens", it) }
                    profile.timeoutSeconds?.let { put("timeoutSeconds", it) }
                    if (profile.extraBodyJson.isNotBlank()) put("extraBodyJson", profile.extraBodyJson)
                    if (profile.notes.isNotBlank()) put("notes", profile.notes)
                }
            }
        }
    }
    return json.encodeToString(JsonObject.serializer(), root)
}
