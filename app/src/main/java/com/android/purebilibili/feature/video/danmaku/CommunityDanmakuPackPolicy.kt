package com.android.purebilibili.feature.video.danmaku

import androidx.compose.runtime.Immutable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

internal const val COMMUNITY_DANMAKU_PACK_BASE_URL = "https://harrynull.tech/bilibili"
internal const val MAX_COMMUNITY_PACK_RULES = 500
internal const val MAX_COMMUNITY_REGEX_LENGTH = 240

private val COMMUNITY_PACK_JSON = Json { ignoreUnknownKeys = true }
private val PACK_ID_PATTERN = Regex("^[A-Za-z0-9_-]{8,64}$")

enum class CommunityDanmakuSort(val apiValue: String) {
    USAGE("usage"),
    TIME("time"),
}

@Immutable
data class CommunityDanmakuFilterEntry(
    val type: Int,
    val filter: String,
)

@Immutable
data class CommunityDanmakuPack(
    val id: String,
    val name: String,
    val description: String = "",
    val authorUid: String = "",
    val tags: List<String> = emptyList(),
    val usageCount: Int = 0,
    val safeLevel: Int? = null,
    val timeMillis: Long? = null,
    val filters: List<CommunityDanmakuFilterEntry> = emptyList(),
) {
    val keywordCount: Int get() = filters.count { it.type == 0 }
    val regexCount: Int get() = filters.count { it.type == 1 }
    val userHashCount: Int get() = filters.count { it.type == 2 }
}

@Immutable
data class CommunityDanmakuPackPage(
    val items: List<CommunityDanmakuPack> = emptyList(),
    val currentPage: Int = 1,
    val lastPage: Int = 1,
    val total: Int = 0,
) {
    val hasMore: Boolean get() = currentPage < lastPage
}

internal fun buildCommunityDanmakuPackWebUrl(packId: String): String =
    "$COMMUNITY_DANMAKU_PACK_BASE_URL/#/list/$packId"

/**
 * 从分享链接或纯 ID 中提取词包 ID。
 * 支持：
 * - `https://harrynull.tech/bilibili/#/list/<id>`
 * - `https://harrynull.tech/bilibili/list?id=<id>`
 * - `https://harrynull.tech/bilibili/export_list?id=<id>`
 * - 纯词包 ID（如 `5cd5a42a2e5e063ef30f418d`）
 */
internal fun extractCommunityDanmakuPackId(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    if (PACK_ID_PATTERN.matches(trimmed)) return trimmed

    val schemeIndex = trimmed.indexOf("://")
    if (schemeIndex >= 0) {
        val host = trimmed.substring(schemeIndex + 3)
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .lowercase()
        if (host != "harrynull.tech" && !host.endsWith(".harrynull.tech")) {
            return null
        }
    }

    val hashMarker = "#/list/"
    val hashIndex = trimmed.indexOf(hashMarker)
    if (hashIndex >= 0) {
        val tail = trimmed.substring(hashIndex + hashMarker.length)
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore('/')
            .trim()
        val decoded = runCatching {
            URLDecoder.decode(tail, StandardCharsets.UTF_8.name())
        }.getOrDefault(tail).trim()
        if (PACK_ID_PATTERN.matches(decoded)) return decoded
    }

    val listPathMarker = "/list/"
    val listPathIndex = trimmed.indexOf(listPathMarker)
    if (listPathIndex >= 0) {
        val tail = trimmed.substring(listPathIndex + listPathMarker.length)
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore('/')
            .trim()
        val decoded = runCatching {
            URLDecoder.decode(tail, StandardCharsets.UTF_8.name())
        }.getOrDefault(tail).trim()
        if (PACK_ID_PATTERN.matches(decoded)) return decoded
    }

    val queryIndex = trimmed.indexOf('?')
    if (queryIndex >= 0) {
        val query = trimmed.substring(queryIndex + 1).substringBefore('#')
        for (pair in query.split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val key = pair.substring(0, eq).trim()
            if (key == "id") {
                val rawValue = pair.substring(eq + 1).trim()
                val decoded = runCatching {
                    URLDecoder.decode(rawValue, StandardCharsets.UTF_8.name())
                }.getOrDefault(rawValue).trim()
                if (PACK_ID_PATTERN.matches(decoded)) return decoded
            }
        }
    }
    return null
}

internal fun parseCommunityDanmakuTagsJson(raw: String): List<String> {
    val array = COMMUNITY_PACK_JSON.parseToJsonElement(raw).jsonArray
    return array.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
}

internal fun parseCommunityDanmakuPackPageJson(raw: String): CommunityDanmakuPackPage {
    val root = COMMUNITY_PACK_JSON.parseToJsonElement(raw).jsonObject
    val items = root["data"]?.jsonArrayOrNull()
        ?.mapNotNull { element ->
            (element as? JsonObject)?.let(::parseCommunityDanmakuPackObject)
        }
        ?.filter { it.filters.isNotEmpty() }
        .orEmpty()
    return CommunityDanmakuPackPage(
        items = items,
        currentPage = root["current_page"]?.intOrNullCompat() ?: 1,
        lastPage = root["last_page"]?.intOrNullCompat() ?: 1,
        total = root["total"]?.intOrNullCompat() ?: items.size,
    )
}

internal fun parseCommunityDanmakuPackJson(raw: String): CommunityDanmakuPack? {
    val root = COMMUNITY_PACK_JSON.parseToJsonElement(raw) as? JsonObject ?: return null
    val packObj = (root["data"] as? JsonObject) ?: root
    return parseCommunityDanmakuPackObject(packObj)
}

private fun parseCommunityDanmakuPackObject(obj: JsonObject): CommunityDanmakuPack? {
    val id = obj["_id"]?.stringOrNullCompat()?.trim().orEmpty()
    if (id.isEmpty()) return null
    val name = obj["name"]?.stringOrNullCompat()?.trim().orEmpty().ifEmpty { id }
    val description = obj["description"]?.stringOrNullCompat()?.trim().orEmpty()
    val authorUid = obj["username"]?.stringOrNullCompat()?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: obj["uid"]?.stringOrNullCompat()?.trim().orEmpty()
    val tags = obj["tags"]?.jsonArrayOrNull()
        ?.mapNotNull { it.stringOrNullCompat()?.trim() }
        ?.filter { it.isNotEmpty() }
        ?.distinct()
        .orEmpty()
    val usageCount = obj["usage"]?.intOrNullCompat() ?: 0
    val safeLevel = obj["safe-level"]?.intOrNullCompat()
    val timeMillis = obj["time"]?.longOrNullCompat()
    val filters = obj["filters"]?.jsonArrayOrNull()
        ?.mapNotNull { entry ->
            val entryObj = entry as? JsonObject ?: return@mapNotNull null
            val type = entryObj["type"]?.intOrNullCompat() ?: return@mapNotNull null
            val filter = entryObj["filter"]?.stringOrNullCompat()?.trim().orEmpty()
            if (filter.isEmpty() || type !in 0..2) return@mapNotNull null
            CommunityDanmakuFilterEntry(type = type, filter = filter)
        }
        .orEmpty()
    return CommunityDanmakuPack(
        id = id,
        name = name,
        description = description,
        authorUid = authorUid,
        tags = tags,
        usageCount = usageCount,
        safeLevel = safeLevel,
        timeMillis = timeMillis,
        filters = filters,
    )
}

/**
 * 粗粒度拦截明显具备指数级回溯风险的嵌套量词正则（如 `(.*)*`、`(.+)+`、`([^x]+)+`），
 * 保护高频弹幕匹配线程不被第三方社区正则拖垮。
 */
internal fun hasNestedQuantifierRisk(pattern: String): Boolean {
    var escaped = false
    var inCharClass = false
    val groupHasUnboundedQuantifier = ArrayDeque<Boolean>()

    var index = 0
    while (index < pattern.length) {
        val ch = pattern[index]
        if (escaped) {
            escaped = false
            index++
            continue
        }
        if (ch == '\\') {
            escaped = true
            index++
            continue
        }
        if (inCharClass) {
            if (ch == ']') inCharClass = false
            index++
            continue
        }
        when (ch) {
            '[' -> inCharClass = true
            '(' -> groupHasUnboundedQuantifier.addLast(false)
            ')' -> {
                val innerUnbounded = if (groupHasUnboundedQuantifier.isNotEmpty()) {
                    groupHasUnboundedQuantifier.removeLast()
                } else false
                val nextIndex = index + 1
                val hasOuterQuantifier = nextIndex < pattern.length &&
                    pattern[nextIndex] in charArrayOf('*', '+', '?') ||
                    (nextIndex < pattern.length && pattern[nextIndex] == '{')
                if (innerUnbounded && hasOuterQuantifier) {
                    return true
                }
                if (groupHasUnboundedQuantifier.isNotEmpty() && (
                    innerUnbounded ||
                        (hasOuterQuantifier && (
                            pattern[nextIndex] == '*' ||
                                pattern[nextIndex] == '+' ||
                                isUnboundedBraceQuantifier(pattern, nextIndex)
                            ))
                    )
                ) {
                    groupHasUnboundedQuantifier[groupHasUnboundedQuantifier.lastIndex] = true
                }
            }
            '*', '+' -> {
                if (groupHasUnboundedQuantifier.isNotEmpty()) {
                    groupHasUnboundedQuantifier[groupHasUnboundedQuantifier.lastIndex] = true
                }
            }
            '{' -> {
                if (groupHasUnboundedQuantifier.isNotEmpty() && isUnboundedBraceQuantifier(pattern, index)) {
                    groupHasUnboundedQuantifier[groupHasUnboundedQuantifier.lastIndex] = true
                }
            }
        }
        index++
    }
    return false
}

private fun isUnboundedBraceQuantifier(pattern: String, startIndex: Int): Boolean {
    if (startIndex >= pattern.length || pattern[startIndex] != '{') return false
    val closeIndex = pattern.indexOf('}', startIndex + 1)
    if (closeIndex < 0) return false
    val body = pattern.substring(startIndex + 1, closeIndex)
    val comma = body.indexOf(',')
    if (comma < 0) return false
    val upper = body.substring(comma + 1).trim()
    return upper.isEmpty() || (upper.toIntOrNull()?.let { it >= 8 } == true)
}

internal fun convertCommunityDanmakuPackToImportResult(
    pack: CommunityDanmakuPack,
    maxRules: Int = MAX_COMMUNITY_PACK_RULES,
    maxRegexLength: Int = MAX_COMMUNITY_REGEX_LENGTH,
): DanmakuBlockRuleImportResult {
    val validRules = LinkedHashSet<String>()
    val invalidEntries = LinkedHashSet<String>()
    var truncatedCount = 0

    for (entry in pack.filters) {
        if (validRules.size >= maxRules) {
            truncatedCount++
            continue
        }
        val raw = entry.filter.trim()
        if (raw.isEmpty()) continue
        if (raw.contains('\n') || raw.contains('\r')) {
            val prefix = when (entry.type) {
                1 -> "r="
                2 -> "u="
                else -> ""
            }
            invalidEntries.add("$prefix$raw")
            continue
        }
        when (entry.type) {
            0 -> {
                val conflictsWithLocalSyntax = isDanmakuRegexRule(raw) ||
                    isDanmakuRegexRuleCandidate(raw) ||
                    isDanmakuUserRuleCandidate(raw)
                val localRule = if (conflictsWithLocalSyntax) {
                    null
                } else {
                    DanmakuCloudRuleSyncPolicy.cloudRuleToLocalRule(0, raw)
                }
                if (localRule != null && resolveDanmakuBlockRuleMatcher(localRule) != null) {
                    validRules.add(localRule)
                } else {
                    invalidEntries.add(raw)
                }
            }
            1 -> {
                val safeRegex = raw.length <= maxRegexLength &&
                    !hasNestedQuantifierRisk(raw) &&
                    runCatching { Regex(raw) }.isSuccess
                val localRule = if (safeRegex) "regex:$raw" else null
                if (localRule != null && resolveDanmakuBlockRuleMatcher(localRule) != null) {
                    validRules.add(localRule)
                } else {
                    invalidEntries.add("r=$raw")
                }
            }
            2 -> {
                val localRule = DanmakuCloudRuleSyncPolicy.cloudRuleToLocalRule(2, raw)
                if (localRule != null && resolveDanmakuBlockRuleMatcher(localRule) != null) {
                    validRules.add(localRule)
                } else {
                    invalidEntries.add("u=$raw")
                }
            }
            else -> invalidEntries.add(raw)
        }
    }

    return DanmakuBlockRuleImportResult(
        rules = validRules.toList(),
        invalidEntries = invalidEntries.toList(),
        skippedDisabledCount = truncatedCount,
    )
}

private fun JsonElement.jsonArrayOrNull(): JsonArray? = this as? JsonArray
private fun JsonElement.stringOrNullCompat(): String? = (this as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
private fun JsonElement.intOrNullCompat(): Int? = (this as? kotlinx.serialization.json.JsonPrimitive)?.let {
    it.intOrNull ?: it.contentOrNull?.toIntOrNull()
}
private fun JsonElement.longOrNullCompat(): Long? = (this as? kotlinx.serialization.json.JsonPrimitive)?.let {
    it.longOrNull ?: it.contentOrNull?.toLongOrNull()
}
