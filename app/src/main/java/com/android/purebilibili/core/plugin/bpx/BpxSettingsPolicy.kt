package com.android.purebilibili.core.plugin.bpx

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.security.MessageDigest
import kotlin.math.roundToLong

/**
 * 纯策略层：负责 BPX 声明式设置项的默认值解析、条件显隐、校验、强类型序列化与敏感字段脱敏。
 */
object BpxSettingsPolicy {

    val supportedFieldTypes = setOf(
        "header",
        "divider",
        "switch",
        "segment",
        "select",
        "slider",
        "text",
        "secret",
        "url",
        "stringList",
    )

    fun isEditableField(field: BpxSettingField): Boolean =
        field.type != "header" && field.type != "divider"

    fun defaultStringValue(field: BpxSettingField): String {
        if (field.type == "secret" || field.type == "url") return ""
        val rawDefault = field.default
        if (rawDefault != null) {
            return when (rawDefault) {
                is JsonPrimitive -> rawDefault.contentOrNull.orEmpty()
                is JsonArray -> rawDefault.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                    .joinToString("\n")
                else -> rawDefault.toString()
            }
        }
        return when (field.type) {
            "switch" -> "false"
            "slider" -> formatNumber(field.min ?: 0.0)
            "segment", "select" -> field.options.firstOrNull()?.value.orEmpty()
            else -> ""
        }
    }

    fun resolveEffectiveValues(
        fields: List<BpxSettingField>,
        savedValues: Map<String, String>,
    ): Map<String, String> {
        val resolved = LinkedHashMap<String, String>()
        for (field in fields) {
            if (!isEditableField(field)) continue
            val saved = savedValues[field.key]
            resolved[field.key] = when {
                saved != null -> normalizeValue(field, saved)
                else -> normalizeValue(field, defaultStringValue(field))
            }
        }
        return resolved
    }

    fun resetToDefaults(fields: List<BpxSettingField>): Map<String, String> {
        val defaults = LinkedHashMap<String, String>()
        for (field in fields) {
            if (!isEditableField(field)) continue
            defaults[field.key] = normalizeValue(field, defaultStringValue(field))
        }
        return defaults
    }

    fun isFieldVisible(
        field: BpxSettingField,
        currentValues: Map<String, String>,
    ): Boolean {
        val cond = field.visibleWhen ?: return true
        val actual = currentValues[cond.key]?.trim().orEmpty()
        return actual.equals(cond.equals.trim(), ignoreCase = true)
    }

    fun validate(
        fields: List<BpxSettingField>,
        values: Map<String, String>,
    ): Map<String, String> {
        val errors = LinkedHashMap<String, String>()
        for (field in fields) {
            if (!isEditableField(field)) continue
            if (!isFieldVisible(field, values)) continue
            val raw = values[field.key]?.trim().orEmpty()
            if (field.required && raw.isEmpty()) {
                errors[field.key] = "请填写「${field.title.ifBlank { field.key }}」"
                continue
            }
            if (raw.isEmpty()) continue
            when (field.type) {
                "slider" -> {
                    val num = raw.toDoubleOrNull()
                    if (num == null || !num.isFinite()) {
                        errors[field.key] = "请输入有效数值"
                    } else {
                        val min = field.min
                        val max = field.max
                        if (min != null && num < min) {
                            errors[field.key] = "不能小于 ${formatNumber(min)}"
                        } else if (max != null && num > max) {
                            errors[field.key] = "不能大于 ${formatNumber(max)}"
                        }
                    }
                }
                "segment", "select" -> {
                    if (field.options.isNotEmpty() && field.options.none { it.value == raw }) {
                        errors[field.key] = "所选项不在允许范围内"
                    }
                }
                "url" -> {
                    runCatching { BpxNetworkGuard.extractValidatedPublicHttpsHost(raw) }
                        .onFailure { err ->
                            errors[field.key] = err.message ?: "请填写有效的公网 HTTPS 地址"
                        }
                }
            }
        }
        return errors
    }

    /**
     * 提取用户在可见 `url` 设置项中主动填写并校验通过的公网 HTTPS 域名。
     * 仅在扩展声明 `permissions.userDomains = true` 时由宿主纳入有效联网白名单。
     */
    fun extractAuthorizedUserDomains(
        fields: List<BpxSettingField>,
        savedValues: Map<String, String>,
    ): Set<String> {
        val effective = resolveEffectiveValues(fields, savedValues)
        val hosts = LinkedHashSet<String>()
        for (field in fields) {
            if (field.type != "url" || !isFieldVisible(field, effective)) continue
            val raw = effective[field.key]?.trim().orEmpty()
            if (raw.isEmpty()) continue
            runCatching { BpxNetworkGuard.extractValidatedPublicHttpsHost(raw) }
                .getOrNull()
                ?.let { hosts.add(it) }
        }
        return hosts
    }

    /**
     * 按字段声明类型构建注入 QuickJS 的 `settings` JSON 对象：
     * `switch` -> Boolean、`slider` -> Number、`stringList` -> Array<String>、其余 -> String。
     */
    fun buildTypedSettingsJson(
        fields: List<BpxSettingField>,
        savedValues: Map<String, String>,
    ): JsonObject {
        val effective = resolveEffectiveValues(fields, savedValues)
        val fieldByKey = fields.filter(::isEditableField).associateBy { it.key }
        return buildJsonObject {
            effective.forEach { (key, rawValue) ->
                val field = fieldByKey[key]
                if (field != null && isFieldVisible(field, effective)) {
                    put(key, toTypedJsonElement(field, rawValue))
                }
            }
        }
    }

    fun parseStringList(raw: String): List<String> =
        raw.split('\n', ',', '，')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun formatSliderValue(field: BpxSettingField, value: Double): String {
        val formatted = formatNumber(value)
        val unit = field.unit?.trim().orEmpty()
        return if (unit.isNotEmpty()) "$formatted $unit" else formatted
    }

    fun redactSensitive(
        fields: List<BpxSettingField>,
        values: Map<String, String>,
    ): Map<String, String> {
        val secretKeys = fields.filter { it.type == "secret" }.map { it.key }.toSet()
        return values.mapValues { (k, v) ->
            if (k in secretKeys && v.isNotBlank()) "••••••" else v
        }
    }

    /** 导出/跨设备迁移时物理剔除全部 secret 字段，避免 API Key 随备份或二维码泄漏。 */
    fun stripSensitiveForExport(
        fields: List<BpxSettingField>,
        values: Map<String, String>,
    ): Map<String, String> {
        val secretKeys = fields.filter { it.type == "secret" }.map { it.key }.toSet()
        val declared = fields.filter(::isEditableField).mapTo(hashSetOf()) { it.key }
        return values.filterKeys { it in declared && it !in secretKeys }
    }

    fun settingsFingerprint(values: Map<String, String>): String {
        val canonical = values.entries
            .sortedBy { it.key }
            .joinToString("\u0000") { "${it.key}=${it.value}" }
        return MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(16)
    }

    private fun normalizeValue(field: BpxSettingField, raw: String): String = when (field.type) {
        "switch" -> if (raw.equals("true", ignoreCase = true) || raw == "1") "true" else "false"
        "slider" -> {
            val num = raw.toDoubleOrNull() ?: field.default?.let { (it as? JsonPrimitive)?.doubleOrNull } ?: field.min ?: 0.0
            val min = field.min ?: Double.NEGATIVE_INFINITY
            val max = field.max ?: Double.POSITIVE_INFINITY
            formatNumber(num.coerceIn(min, max))
        }
        else -> raw
    }

    private fun toTypedJsonElement(field: BpxSettingField?, raw: String): JsonElement = when (field?.type) {
        "switch" -> JsonPrimitive(raw.equals("true", ignoreCase = true) || raw == "1")
        "slider" -> {
            val num = raw.toDoubleOrNull() ?: 0.0
            if (num % 1.0 == 0.0) JsonPrimitive(num.roundToLong()) else JsonPrimitive(num)
        }
        "stringList" -> buildJsonArray {
            parseStringList(raw).forEach { add(JsonPrimitive(it)) }
        }
        else -> {
            // 若旧字段未声明 type 但默认是 boolean，兜底字符串传递
            val boolFallback = (field?.default as? JsonPrimitive)?.booleanOrNull
            if (field?.type == "boolean" && boolFallback != null) {
                JsonPrimitive(raw.equals("true", ignoreCase = true))
            } else {
                JsonPrimitive(raw)
            }
        }
    }

    internal fun formatNumber(value: Double): String {
        if (!value.isFinite()) return "0"
        return if (value % 1.0 == 0.0) value.roundToLong().toString() else "%.2f".format(java.util.Locale.ROOT, value).trimEnd('0').trimEnd('.')
    }
}
