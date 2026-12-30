package com.android.purebilibili.core.ai

import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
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
import okio.BufferedSource

private val openAiFunctionNameRegex = Regex("^[a-zA-Z0-9_-]{1,64}$")

internal const val MAX_TOOL_CALLS_PER_RESPONSE = 6
internal const val MAX_TOOL_ARGUMENTS_CHARS = 4_096
internal const val MAX_TOOL_RESULT_CHARS = 3_600

internal enum class AiCapabilitySupport {
    SUPPORTED,
    UNSUPPORTED,
    UNKNOWN,
}

internal data class AiEndpointCapabilityProfile(
    val supportsText: Boolean = true,
    val supportsStreaming: Boolean = true,
    val supportsVision: AiCapabilitySupport = AiCapabilitySupport.UNKNOWN,
    val supportsTools: AiCapabilitySupport = AiCapabilitySupport.UNKNOWN,
    val supportsReasoningParam: AiCapabilitySupport = AiCapabilitySupport.UNKNOWN,
    val supportsStructuredOutput: AiCapabilitySupport = AiCapabilitySupport.UNKNOWN,
)

/**
 * 按 (endpoint, model) 记录运行时探测到的能力支持情况。
 * 能力未知时保留文本问答与本地操作卡；探测到不支持工具、思考参数或视觉时不再重复发送对应载荷。
 */
internal object AiEndpointCapabilityCache {
    private val profiles = ConcurrentHashMap<Pair<String, String>, AiEndpointCapabilityProfile>()
    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    fun get(endpoint: String, model: String): AiEndpointCapabilityProfile =
        profiles[endpoint.trim() to model.trim()] ?: AiEndpointCapabilityProfile()

    fun recordToolsSupport(endpoint: String, model: String, support: AiCapabilitySupport) {
        val key = endpoint.trim() to model.trim()
        profiles.compute(key) { _, existing ->
            (existing ?: AiEndpointCapabilityProfile()).copy(supportsTools = support)
        }
        _revision.update { it + 1L }
    }

    fun recordReasoningParamSupport(endpoint: String, model: String, support: AiCapabilitySupport) {
        val key = endpoint.trim() to model.trim()
        profiles.compute(key) { _, existing ->
            (existing ?: AiEndpointCapabilityProfile()).copy(supportsReasoningParam = support)
        }
        _revision.update { it + 1L }
    }

    fun recordVisionSupport(endpoint: String, model: String, support: AiCapabilitySupport) {
        val key = endpoint.trim() to model.trim()
        profiles.compute(key) { _, existing ->
            (existing ?: AiEndpointCapabilityProfile()).copy(supportsVision = support)
        }
        _revision.update { it + 1L }
    }

    fun reset(endpoint: String, model: String) {
        profiles.remove(endpoint.trim() to model.trim())
        _revision.update { it + 1L }
    }

    fun clearForTesting() {
        profiles.clear()
        _revision.value = 0L
    }
}

internal data class AiToolNameBinding(
    val internalId: String,
    val adapterName: String,
)

/**
 * 内部工具名（如 `settings.query`）与 OpenAI Chat Completions 函数名（如 `settings_query`）的显式双向映射。
 * 严格遵循 OpenAI 函数名 1..64 字符及 `[a-zA-Z0-9_-]` 限制，注册时即检测重名冲突，未知名称一律拒绝。
 */
internal class AiToolNameMapper(bindings: List<AiToolNameBinding>) {
    private val internalToAdapter: Map<String, String>
    private val adapterToInternal: Map<String, String>

    init {
        val forward = LinkedHashMap<String, String>(bindings.size)
        val reverse = LinkedHashMap<String, String>(bindings.size)
        for (binding in bindings) {
            val internalId = binding.internalId.trim()
            val adapterName = binding.adapterName.trim()
            require(internalId.isNotEmpty()) { "Tool internalId must not be blank" }
            require(openAiFunctionNameRegex.matches(adapterName)) {
                "Invalid OpenAI tool adapter name: $adapterName"
            }
            require(internalId !in forward) { "Duplicate internal tool ID: $internalId" }
            require(adapterName !in reverse) { "Duplicate adapter tool name: $adapterName" }
            forward[internalId] = adapterName
            reverse[adapterName] = internalId
        }
        internalToAdapter = forward
        adapterToInternal = reverse
    }

    fun toAdapterName(internalId: String): String? = internalToAdapter[internalId]

    fun toInternalId(adapterName: String): String? = adapterToInternal[adapterName]

    companion object {
        fun defaultAdapterName(internalId: String): String {
            val candidate = internalId.trim().replace('.', '_')
            require(openAiFunctionNameRegex.matches(candidate)) {
                "Cannot derive valid adapter name from $internalId"
            }
            return candidate
        }
    }
}

internal enum class AiToolArgType {
    STRING,
    INT,
    BOOLEAN,
}

internal data class AiToolArgRule(
    val name: String,
    val type: AiToolArgType,
    val required: Boolean = false,
    val maxLength: Int = 200,
    val minInt: Int = Int.MIN_VALUE,
    val maxInt: Int = Int.MAX_VALUE,
    val allowedValues: Set<String>? = null,
)

internal data class AiToolCallRequest(
    val callId: String,
    val adapterName: String,
    val rawArgumentsJson: String,
)

internal enum class AiToolCallValidationError {
    TRUNCATED_RESPONSE,
    TOO_MANY_CALLS,
    EMPTY_CALL_ID,
    DUPLICATE_CALL_ID,
    UNKNOWN_TOOL,
    MALFORMED_ARGUMENTS,
    UNALLOWED_FIELD,
    MISSING_REQUIRED_FIELD,
    INVALID_FIELD_TYPE,
    VALUE_OUT_OF_RANGE,
    SECRET_DETECTED,
}

internal sealed interface AiToolValidationResult {
    data class Valid(
        val callId: String,
        val internalId: String,
        val adapterName: String,
        val normalizedArgs: Map<String, JsonPrimitive>,
        val normalizedArgsJson: String,
    ) : AiToolValidationResult

    data class Invalid(
        val callId: String?,
        val adapterName: String?,
        val error: AiToolCallValidationError,
        val detail: String,
    ) : AiToolValidationResult
}

internal data class AiToolStreamResponse(
    val text: String,
    val toolCalls: List<AiToolCallRequest>,
    val truncated: Boolean,
    val finishReason: String?,
    val reasoning: String = "",
    val leakedToolMarkup: Boolean = false,
    val usage: AiTokenUsage? = null,
)

private val completeLeakedToolBlockPatterns = listOf(
    Regex("""[<\uFF1C]\s*[\uFF5C|]{1,2}\s*DSML\s*[\uFF5C|]{1,2}\s*(?:function_)?calls\s*[>\uFF1E][\s\S]*?[<\uFF1C]\s*/\s*[\uFF5C|]{1,2}\s*DSML\s*[\uFF5C|]{1,2}\s*(?:function_)?calls\s*[>\uFF1E]""", RegexOption.IGNORE_CASE),
    Regex("""[<\uFF1C]\s*[\uFF5C|]{1,2}\s*tool[\u2581_\s]?calls[\u2581_\s]?begin\s*[\uFF5C|]{1,2}\s*[>\uFF1E][\s\S]*?[<\uFF1C]\s*[\uFF5C|]{1,2}\s*tool[\u2581_\s]?calls[\u2581_\s]?end\s*[\uFF5C|]{1,2}\s*[>\uFF1E]""", RegexOption.IGNORE_CASE),
    Regex("""<\|tool_calls_section_begin\|>[\s\S]*?<\|tool_calls_section_end\|>""", RegexOption.IGNORE_CASE),
    Regex("""<tool_call>[\s\S]*?</tool_call>""", RegexOption.IGNORE_CASE),
    Regex("""<function_calls>[\s\S]*?</function_calls>""", RegexOption.IGNORE_CASE),
)

private val standaloneLeakedToolTagPattern = Regex(
    """[<\uFF1C]\s*/?\s*[\uFF5C|]{1,2}\s*(?:DSML\s*[\uFF5C|]{1,2}[^>\uFF1E]*|tool[\u2581_\s]?(?:calls|call|sep)[^>\uFF1E]*)[>\uFF1E]""",
    RegexOption.IGNORE_CASE,
)

private val unclosedLeakedToolStartPattern = Regex(
    """[<\uFF1C]\s*/?\s*(?:[\uFF5C|]{1,2}\s*(?:DSML|tool[\u2581_\s]?calls|tool_calls_section_begin)|(?:tool_call|function_calls)\b)""",
    RegexOption.IGNORE_CASE,
)

private val trailingPartialLeakedTagPattern = Regex(
    """[<\uFF1C]\s*/?\s*(?:[\uFF5C|]{1,2}\s*(?:D(?:S(?:M(?:L)?)?)?|tool[\u2581_\s]?(?:c(?:a(?:l(?:l(?:s)?)?)?)?)?)?|tool_cal|function_cal)\s*$""",
    RegexOption.IGNORE_CASE,
)

/**
 * 清洗部分模型（如 DeepSeek DSML、Qwen/Kimi tool_call 等）在工具协议切换或异常时泄漏到正文中的内部控制标签。
 * - `isStreaming = true` 时同时隐藏尚未闭合的标签前缀，避免流式输出阶段在界面上闪烁穿帮；
 * - 正常 Markdown、代码块和普通 `<` / `|` 比较运算符不受影响。
 */
internal fun sanitizeLeakedAiToolMarkup(
    raw: String,
    isStreaming: Boolean = false,
): String {
    if (raw.isEmpty()) return ""
    if (!raw.contains('<') && !raw.contains('\uFF1C')) return raw

    var cleaned = raw
    for (pattern in completeLeakedToolBlockPatterns) {
        cleaned = pattern.replace(cleaned, "")
    }
    cleaned = standaloneLeakedToolTagPattern.replace(cleaned, "")

    val unclosed = unclosedLeakedToolStartPattern.find(cleaned)
    if (unclosed != null) {
        cleaned = cleaned.substring(0, unclosed.range.first)
    }
    if (isStreaming) {
        val partial = trailingPartialLeakedTagPattern.find(cleaned)
        if (partial != null) {
            cleaned = cleaned.substring(0, partial.range.first)
        }
    }
    return if (isStreaming) cleaned.trimStart('\r', '\n') else cleaned.trim()
}

internal fun validateAiToolCalls(
    response: AiToolStreamResponse,
    mapper: AiToolNameMapper,
    argRulesByInternalId: Map<String, List<AiToolArgRule>>,
    previouslySeenCallIds: Set<String> = emptySet(),
): List<AiToolValidationResult> {
    if (response.toolCalls.isEmpty()) return emptyList()
    if (response.truncated) {
        return response.toolCalls.map { call ->
            AiToolValidationResult.Invalid(
                callId = call.callId.ifBlank { null },
                adapterName = call.adapterName.ifBlank { null },
                error = AiToolCallValidationError.TRUNCATED_RESPONSE,
                detail = "模型响应被截断，拒绝执行不完整的工具调用",
            )
        }
    }
    if (response.toolCalls.size > MAX_TOOL_CALLS_PER_RESPONSE) {
        return listOf(
            AiToolValidationResult.Invalid(
                callId = null,
                adapterName = null,
                error = AiToolCallValidationError.TOO_MANY_CALLS,
                detail = "单轮工具调用数超出上限（${response.toolCalls.size} > $MAX_TOOL_CALLS_PER_RESPONSE）",
            )
        )
    }

    val seenIds = previouslySeenCallIds.toMutableSet()
    return response.toolCalls.map { call ->
        val callId = call.callId.trim()
        if (callId.isEmpty() || callId.length > 128) {
            return@map AiToolValidationResult.Invalid(
                callId = null,
                adapterName = call.adapterName,
                error = AiToolCallValidationError.EMPTY_CALL_ID,
                detail = "缺少合法的 tool_call_id",
            )
        }
        if (!seenIds.add(callId)) {
            return@map AiToolValidationResult.Invalid(
                callId = callId,
                adapterName = call.adapterName,
                error = AiToolCallValidationError.DUPLICATE_CALL_ID,
                detail = "检测到重复的 tool_call_id: $callId",
            )
        }
        val internalId = mapper.toInternalId(call.adapterName)
            ?: return@map AiToolValidationResult.Invalid(
                callId = callId,
                adapterName = call.adapterName,
                error = AiToolCallValidationError.UNKNOWN_TOOL,
                detail = "未知工具名称：${call.adapterName}",
            )
        if (call.rawArgumentsJson.length > MAX_TOOL_ARGUMENTS_CHARS) {
            return@map AiToolValidationResult.Invalid(
                callId = callId,
                adapterName = call.adapterName,
                error = AiToolCallValidationError.MALFORMED_ARGUMENTS,
                detail = "工具参数超出长度限制",
            )
        }
        if (containsSensitiveAiSecret(call.rawArgumentsJson)) {
            return@map AiToolValidationResult.Invalid(
                callId = callId,
                adapterName = call.adapterName,
                error = AiToolCallValidationError.SECRET_DETECTED,
                detail = "工具参数疑似包含敏感凭据",
            )
        }
        val parsedObj = try {
            val raw = call.rawArgumentsJson.trim().ifEmpty { "{}" }
            val element = Json.parseToJsonElement(raw)
            element as? JsonObject
        } catch (_: Exception) {
            null
        } ?: return@map AiToolValidationResult.Invalid(
            callId = callId,
            adapterName = call.adapterName,
            error = AiToolCallValidationError.MALFORMED_ARGUMENTS,
            detail = "工具参数 JSON 不完整或不是对象",
        )

        val rules = argRulesByInternalId[internalId].orEmpty()
        val rulesByName = rules.associateBy { it.name }
        for (key in parsedObj.keys) {
            if (key !in rulesByName) {
                return@map AiToolValidationResult.Invalid(
                    callId = callId,
                    adapterName = call.adapterName,
                    error = AiToolCallValidationError.UNALLOWED_FIELD,
                    detail = "包含未声明参数字段：$key",
                )
            }
        }

        val normalized = linkedMapOf<String, JsonPrimitive>()
        for (rule in rules) {
            val rawValue: JsonElement? = parsedObj[rule.name]
            if (rawValue == null || rawValue.toString() == "null") {
                if (rule.required) {
                    return@map AiToolValidationResult.Invalid(
                        callId = callId,
                        adapterName = call.adapterName,
                        error = AiToolCallValidationError.MISSING_REQUIRED_FIELD,
                        detail = "缺少必填参数：${rule.name}",
                    )
                }
                continue
            }
            val primitive = rawValue as? JsonPrimitive
                ?: return@map AiToolValidationResult.Invalid(
                    callId = callId,
                    adapterName = call.adapterName,
                    error = AiToolCallValidationError.INVALID_FIELD_TYPE,
                    detail = "参数类型无效：${rule.name}",
                )
            when (rule.type) {
                AiToolArgType.STRING -> {
                    if (!primitive.isString) {
                        return@map AiToolValidationResult.Invalid(
                            callId = callId,
                            adapterName = call.adapterName,
                            error = AiToolCallValidationError.INVALID_FIELD_TYPE,
                            detail = "参数 ${rule.name} 必须为字符串",
                        )
                    }
                    val trimmed = primitive.content.trim()
                    if (rule.required && trimmed.isEmpty()) {
                        return@map AiToolValidationResult.Invalid(
                            callId = callId,
                            adapterName = call.adapterName,
                            error = AiToolCallValidationError.MISSING_REQUIRED_FIELD,
                            detail = "必填字符串参数为空：${rule.name}",
                        )
                    }
                    if (trimmed.length > rule.maxLength) {
                        return@map AiToolValidationResult.Invalid(
                            callId = callId,
                            adapterName = call.adapterName,
                            error = AiToolCallValidationError.VALUE_OUT_OF_RANGE,
                            detail = "参数 ${rule.name} 长度超出 ${rule.maxLength}",
                        )
                    }
                    if (rule.allowedValues != null && trimmed !in rule.allowedValues) {
                        return@map AiToolValidationResult.Invalid(
                            callId = callId,
                            adapterName = call.adapterName,
                            error = AiToolCallValidationError.VALUE_OUT_OF_RANGE,
                            detail = "参数 ${rule.name} 取值不在白名单内",
                        )
                    }
                    normalized[rule.name] = JsonPrimitive(trimmed)
                }
                AiToolArgType.INT -> {
                    val number = if (!primitive.isString) primitive.intOrNull else null
                    if (number == null) {
                        return@map AiToolValidationResult.Invalid(
                            callId = callId,
                            adapterName = call.adapterName,
                            error = AiToolCallValidationError.INVALID_FIELD_TYPE,
                            detail = "参数 ${rule.name} 必须为整数",
                        )
                    }
                    if (number < rule.minInt || number > rule.maxInt) {
                        return@map AiToolValidationResult.Invalid(
                            callId = callId,
                            adapterName = call.adapterName,
                            error = AiToolCallValidationError.VALUE_OUT_OF_RANGE,
                            detail = "参数 ${rule.name} 超出范围 [${rule.minInt}, ${rule.maxInt}]",
                        )
                    }
                    normalized[rule.name] = JsonPrimitive(number)
                }
                AiToolArgType.BOOLEAN -> {
                    val bool = if (!primitive.isString) primitive.content.toBooleanStrictOrNull() else null
                    if (bool == null) {
                        return@map AiToolValidationResult.Invalid(
                            callId = callId,
                            adapterName = call.adapterName,
                            error = AiToolCallValidationError.INVALID_FIELD_TYPE,
                            detail = "参数 ${rule.name} 必须为布尔值",
                        )
                    }
                    normalized[rule.name] = JsonPrimitive(bool)
                }
            }
        }

        val normalizedJson = buildJsonObject {
            for ((k, v) in normalized) {
                put(k, v)
            }
        }.toString()
        AiToolValidationResult.Valid(
            callId = callId,
            internalId = internalId,
            adapterName = call.adapterName,
            normalizedArgs = normalized,
            normalizedArgsJson = normalizedJson,
        )
    }
}

/**
 * 裁剪并脱敏准备回喂给模型的工具输出，阻断凭据外泄和上下文膨胀。
 */
internal fun sanitizeAiToolResultForModel(
    rawResult: String,
    maxChars: Int = MAX_TOOL_RESULT_CHARS,
): String {
    val trimmed = rawResult.trim()
    if (trimmed.isEmpty()) return "{}"
    if (containsSensitiveAiSecret(trimmed)) {
        return """{"error":"tool_result_redacted_sensitive"}"""
    }
    return if (trimmed.length <= maxChars) trimmed else trimmed.take(maxChars) + "…(truncated)"
}

private class MutableToolCallAccumulator(
    var callId: String = "",
    var adapterName: String = "",
    val arguments: StringBuilder = StringBuilder(),
)

private fun extractToolChoice(payload: String): JsonObject? {
    val json = Json.parseToJsonElement(payload).jsonObject
    if ("error" in json) throw IOException("Provider error")
    return json["choices"]?.jsonArray?.firstOrNull()?.jsonObject
}

private fun JsonObject.strField(parent: String, key: String): String =
    ((get(parent) as? JsonObject)?.get(key) as? JsonPrimitive)
        ?.takeIf { it.isString }?.content.orEmpty()

private fun JsonObject.reasoningField(parent: String): String =
    strField(parent, "reasoning_content").ifEmpty { strField(parent, "reasoning") }

private fun JsonObject.hasReasoningField(parent: String): Boolean =
    reasoningField(parent).isNotEmpty()

private fun accumulateToolCalls(
    container: JsonObject?,
    accumulators: MutableMap<Int, MutableToolCallAccumulator>,
    maxArgChars: Int = MAX_TOOL_ARGUMENTS_CHARS,
) {
    val callsArray = container?.get("tool_calls")?.jsonArray ?: return
    for ((fallbackIndex, element) in callsArray.withIndex()) {
        val obj = element as? JsonObject ?: continue
        val index = (obj["index"] as? JsonPrimitive)?.intOrNull ?: fallbackIndex
        if (accumulators.size >= MAX_TOOL_CALLS_PER_RESPONSE + 2 && index !in accumulators) {
            continue
        }
        val acc = accumulators.getOrPut(index) { MutableToolCallAccumulator() }
        val idChunk = (obj["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
        if (idChunk.isNotEmpty()) acc.callId = idChunk
        val fnObj = obj["function"] as? JsonObject
        if (fnObj != null) {
            val nameChunk = (fnObj["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
            if (nameChunk.isNotEmpty()) acc.adapterName += nameChunk
            val argChunk = (fnObj["arguments"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
            if (argChunk.isNotEmpty()) {
                if (acc.arguments.length + argChunk.length > maxArgChars + 1) {
                    throw IOException("Oversized tool arguments")
                }
                acc.arguments.append(argChunk)
            }
        }
    }
}

/**
 * 解析支持 OpenAI `tool_calls` 分片组装的 SSE/JSON 响应。
 * 保留流式文本回调；若响应因 length/content_filter 截断或流中断，调用方必须拒绝执行任何未完整工具调用。
 */
internal fun readAiResponseWithTools(
    source: BufferedSource,
    isJson: Boolean,
    budget: AiTextBudget = AiTextBudget(),
    onReasoning: () -> Unit = {},
    onReasoningText: (String) -> Unit = {},
    onText: (String) -> Unit = {},
): AiToolStreamResponse {
    val maxEventBytes = budget.maxEventBytes
    val maxAnswerChars = budget.maxAnswerChars
    val accumulators = linkedMapOf<Int, MutableToolCallAccumulator>()

    if (isJson || source.peek().readByte() == '{'.code.toByte()) {
        if (source.request(maxEventBytes + 1)) throw IOException("Oversized response")
        val root = Json.parseToJsonElement(source.readUtf8()).jsonObject
        if ("error" in root) throw IOException("Provider error")
        val usage = extractAiTokenUsage(root)
        val choice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
        val messageObj = choice?.get("message") as? JsonObject
        val rawText = choice?.strField("message", "content").orEmpty()
        val text = sanitizeLeakedAiToolMarkup(rawText, isStreaming = false)
        val leakedMarkup = rawText.trim() != text
        val reasoning = choice?.reasoningField("message").orEmpty().take(maxAnswerChars)
        accumulateToolCalls(messageObj, accumulators)
        val finishReason = choice?.get("finish_reason")?.jsonPrimitive?.contentOrNull
        val truncated = finishReason == "length" || finishReason == "content_filter"
        val calls = accumulators.entries.sortedBy { it.key }.map { (_, acc) ->
            AiToolCallRequest(
                callId = acc.callId,
                adapterName = acc.adapterName,
                rawArgumentsJson = acc.arguments.toString(),
            )
        }
        if (rawText.isBlank() && calls.isEmpty()) throw AiEmptyAnswerException()
        if (rawText.length > maxAnswerChars) throw IOException("Oversized answer")
        if (reasoning.isNotEmpty()) {
            onReasoning()
            onReasoningText(reasoning)
        }
        if (text.isNotEmpty()) onText(text)
        return AiToolStreamResponse(
            text = text,
            toolCalls = calls,
            truncated = truncated,
            finishReason = finishReason,
            reasoning = reasoning,
            leakedToolMarkup = leakedMarkup,
            usage = usage,
        )
    }

    val answer = StringBuilder()
    val reasoningBuilder = StringBuilder()
    val event = StringBuilder()
    var seenFinishReason = false
    var truncated = false
    var finalReason: String? = null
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
                    val root = Json.parseToJsonElement(payload).jsonObject
                    if ("error" in root) throw IOException("Provider error")
                    extractAiTokenUsage(root)?.let { usage = it }
                    val choice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                    if (choice != null) {
                        val deltaObj = choice["delta"] as? JsonObject
                        val msgObj = choice["message"] as? JsonObject
                        accumulateToolCalls(deltaObj ?: msgObj, accumulators)
                        val reasoningDelta = choice.reasoningField("delta").ifEmpty { choice.reasoningField("message") }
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
                        val delta = choice.strField("delta", "content").ifEmpty { choice.strField("message", "content") }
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
                        if (!reason.isNullOrEmpty()) {
                            finalReason = reason
                            when (reason) {
                                "stop", "tool_calls" -> seenFinishReason = true
                                "length", "content_filter" -> {
                                    truncated = true
                                    seenFinishReason = true
                                }
                                else -> seenFinishReason = true
                            }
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
    val calls = accumulators.entries.sortedBy { it.key }.map { (_, acc) ->
        AiToolCallRequest(
            callId = acc.callId,
            adapterName = acc.adapterName,
            rawArgumentsJson = acc.arguments.toString(),
        )
    }
    val rawAnswer = answer.toString()
    val sanitizedAnswer = sanitizeLeakedAiToolMarkup(rawAnswer, isStreaming = false)
    val leakedMarkup = rawAnswer.trim() != sanitizedAnswer
    if (rawAnswer.isBlank() && calls.isEmpty()) throw AiEmptyAnswerException()
    return AiToolStreamResponse(
        text = sanitizedAnswer,
        toolCalls = calls,
        truncated = truncated,
        finishReason = finalReason,
        reasoning = reasoningBuilder.toString(),
        leakedToolMarkup = leakedMarkup,
        usage = usage,
    )
}

internal fun buildOpenAiToolDefinitionsJson(
    descriptors: List<AiToolDescriptor>,
): JsonObject = buildJsonObject {
    putJsonArray("tools") {
        for (descriptor in descriptors) {
            addJsonObject {
                put("type", "function")
                put("function", buildJsonObject {
                    put("name", descriptor.adapterName)
                    put("description", descriptor.description)
                    put("parameters", descriptor.parametersSchema)
                })
            }
        }
    }
}
