package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.core.ai.containsSensitiveAiSecret
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class BpxLogLevel {
    DEBUG,
    INFO,
    WARN,
    ERROR,
}

enum class BpxTraceRedactionReason {
    NONE,
    HAS_SECRETS,
    SENSITIVE_CONTENT,
    MANAGED_AI_TASK,
}

private fun managedErrorCategory(value: String): String =
    com.android.purebilibili.core.ai.AiRequestErrorKind.entries
        .firstOrNull { it.name == value }?.name ?: "GENERIC"

private val BPX_SENSITIVE_CONTEXT_SCOPES = setOf("subtitles", "comments", "historySummary")

internal fun resolveBpxTraceRedactionReason(
    hasSecrets: Boolean,
    permissions: BpxPermissions,
    isManagedAiTask: Boolean = false,
): BpxTraceRedactionReason = when {
    isManagedAiTask || permissions.managedAi.isNotEmpty() -> BpxTraceRedactionReason.MANAGED_AI_TASK
    hasSecrets -> BpxTraceRedactionReason.HAS_SECRETS
    permissions.draftRead || permissions.videoContext.any { it in BPX_SENSITIVE_CONTEXT_SCOPES } ->
        BpxTraceRedactionReason.SENSITIVE_CONTENT
    else -> BpxTraceRedactionReason.NONE
}

internal fun sanitizeBpxLogText(raw: String, maxChars: Int = 800): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    if (containsSensitiveAiSecret(trimmed)) return "[已脱敏：检测到疑似凭据]"
    return trimmed.take(maxChars)
}

data class BpxLogEntry(
    val id: Long,
    val timestampMs: Long,
    val extensionId: String,
    val slot: String,
    val level: BpxLogLevel,
    val message: String,
    val durationMs: Long? = null,
)

data class BpxExecutionTrace(
    val id: Long,
    val timestampMs: Long,
    val extensionId: String,
    val slot: String,
    val entryFunction: String,
    val durationMs: Long,
    val ok: Boolean,
    val inputSummary: String = "",
    val outputPreview: String = "",
    val errorMessage: String? = null,
    val redacted: Boolean = false,
)

/**
 * 内存环形日志与执行轨迹存储：
 * - 按扩展 ID 保留最近 80 条日志和最近 30 条结构化执行记录；
 * - 含密钥配置、敏感内容权限（字幕/评论/历史/草稿）或托管 AI 任务时自动脱敏，不保留原文片段与密钥；
 * - 切换账号或会话时整体清空，绝不落盘敏感凭据。
 */
object BpxRuntimeLogStore {
    private const val MAX_ENTRIES_PER_EXTENSION = 80
    private const val MAX_TRACES_PER_EXTENSION = 30
    private const val MAX_MESSAGE_CHARS = 800
    private const val MAX_SUMMARY_CHARS = 600
    private const val MAX_OUTPUT_CHARS = 2400

    private val sequence = java.util.concurrent.atomic.AtomicLong(0L)
    private val _logsByExtension = MutableStateFlow<Map<String, List<BpxLogEntry>>>(emptyMap())
    val logsByExtension: StateFlow<Map<String, List<BpxLogEntry>>> = _logsByExtension.asStateFlow()

    private val _tracesByExtension = MutableStateFlow<Map<String, List<BpxExecutionTrace>>>(emptyMap())
    val tracesByExtension: StateFlow<Map<String, List<BpxExecutionTrace>>> = _tracesByExtension.asStateFlow()

    fun append(
        extensionId: String,
        slot: String,
        level: BpxLogLevel,
        message: String,
        durationMs: Long? = null,
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        if (extensionId.isBlank()) return
        val entry = BpxLogEntry(
            id = sequence.incrementAndGet(),
            timestampMs = timestampMs,
            extensionId = extensionId,
            slot = slot,
            level = level,
            message = sanitizeBpxLogText(message, MAX_MESSAGE_CHARS),
            durationMs = durationMs,
        )
        _logsByExtension.update { current ->
            val prev = current[extensionId].orEmpty()
            val next = (prev + entry).takeLast(MAX_ENTRIES_PER_EXTENSION)
            current + (extensionId to next)
        }
    }

    fun recordTrace(
        extensionId: String,
        slot: String,
        entryFunction: String,
        durationMs: Long,
        ok: Boolean,
        inputSummary: String = "",
        outputPreview: String = "",
        errorMessage: String? = null,
        redacted: Boolean = false,
        redactionReason: BpxTraceRedactionReason = if (redacted) BpxTraceRedactionReason.HAS_SECRETS else BpxTraceRedactionReason.NONE,
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        if (extensionId.isBlank()) return
        val effectiveRedacted = redacted || redactionReason != BpxTraceRedactionReason.NONE
        val placeholder = when (redactionReason) {
            BpxTraceRedactionReason.MANAGED_AI_TASK -> "[已脱敏：托管 AI 任务仅记录元数据]"
            BpxTraceRedactionReason.SENSITIVE_CONTENT -> "[已脱敏：含敏感内容权限]"
            BpxTraceRedactionReason.HAS_SECRETS -> "[已脱敏：含密钥配置]"
            BpxTraceRedactionReason.NONE -> ""
        }
        val safeError = errorMessage?.let { rawErr ->
            when {
                redactionReason == BpxTraceRedactionReason.MANAGED_AI_TASK -> managedErrorCategory(rawErr)
                effectiveRedacted -> "执行失败（已隐藏敏感信息）"
                else -> sanitizeBpxLogText(rawErr, MAX_MESSAGE_CHARS)
            }
        }
        val trace = BpxExecutionTrace(
            id = sequence.incrementAndGet(),
            timestampMs = timestampMs,
            extensionId = extensionId,
            slot = slot,
            entryFunction = entryFunction,
            durationMs = durationMs.coerceAtLeast(0L),
            ok = ok,
            inputSummary = if (effectiveRedacted) placeholder else sanitizeBpxLogText(inputSummary, MAX_SUMMARY_CHARS),
            outputPreview = if (effectiveRedacted) placeholder else sanitizeBpxLogText(outputPreview, MAX_OUTPUT_CHARS),
            errorMessage = safeError,
            redacted = effectiveRedacted,
        )
        _tracesByExtension.update { current ->
            val prev = current[extensionId].orEmpty()
            val next = (prev + trace).takeLast(MAX_TRACES_PER_EXTENSION)
            current + (extensionId to next)
        }
    }

    /**
     * 托管 AI 任务专用审计记录：仅记录任务类别、耗时、状态、字符用量与错误分类，
     * 绝不记录原始字幕、流式片段、模型原文或密钥（即使扩展未声明 secret 设置）。
     */
    fun recordManagedAiAudit(
        extensionId: String,
        slot: String,
        taskKind: String,
        durationMs: Long,
        ok: Boolean,
        inputChars: Int,
        outputChars: Int,
        errorCategory: String? = null,
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        if (extensionId.isBlank()) return
        val task = BpxManagedAiTaskKind.entries.firstOrNull { it.wireName == taskKind }?.wireName ?: "unknown"
        val category = errorCategory?.let(::managedErrorCategory)
        val statusLabel = if (ok) "ok" else "failed"
        val auditLine = buildString {
            append("task=").append(task)
            append(" status=").append(statusLabel)
            append(" inChars=").append(inputChars.coerceAtLeast(0))
            append(" outChars=").append(outputChars.coerceAtLeast(0))
            if (category != null) {
                append(" error=").append(category)
            }
        }
        append(
            extensionId = extensionId,
            slot = slot,
            level = if (ok) BpxLogLevel.INFO else BpxLogLevel.ERROR,
            message = auditLine,
            durationMs = durationMs.coerceAtLeast(0L),
            timestampMs = timestampMs,
        )
        recordTrace(
            extensionId = extensionId,
            slot = slot,
            entryFunction = "managed_ai:$task",
            durationMs = durationMs,
            ok = ok,
            errorMessage = category,
            redacted = true,
            redactionReason = BpxTraceRedactionReason.MANAGED_AI_TASK,
            timestampMs = timestampMs,
        )
    }

    fun logsFor(extensionId: String): List<BpxLogEntry> =
        _logsByExtension.value[extensionId].orEmpty()

    fun tracesFor(extensionId: String): List<BpxExecutionTrace> =
        _tracesByExtension.value[extensionId].orEmpty()

    fun clear(extensionId: String) {
        _logsByExtension.update { current -> current - extensionId }
        _tracesByExtension.update { current -> current - extensionId }
    }

    fun clearAll() {
        _logsByExtension.value = emptyMap()
        _tracesByExtension.value = emptyMap()
    }
}
