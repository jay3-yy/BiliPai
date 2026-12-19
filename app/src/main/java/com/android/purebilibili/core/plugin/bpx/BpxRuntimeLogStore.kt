package com.android.purebilibili.core.plugin.bpx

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
 * - 按扩展 ID 保留最近 80 条日志和最近 30 条结构化执行记录（耗时、输入摘要、返回数据、错误）；
 * - 含密钥配置时自动脱敏，切换账号或会话时整体清空，绝不落盘敏感凭据。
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
            message = message.trim().take(MAX_MESSAGE_CHARS),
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
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        if (extensionId.isBlank()) return
        val trace = BpxExecutionTrace(
            id = sequence.incrementAndGet(),
            timestampMs = timestampMs,
            extensionId = extensionId,
            slot = slot,
            entryFunction = entryFunction,
            durationMs = durationMs.coerceAtLeast(0L),
            ok = ok,
            inputSummary = if (redacted) "[已脱敏：含密钥配置]" else inputSummary.trim().take(MAX_SUMMARY_CHARS),
            outputPreview = if (redacted) "[已脱敏：含密钥配置]" else outputPreview.trim().take(MAX_OUTPUT_CHARS),
            errorMessage = errorMessage?.trim()?.take(MAX_MESSAGE_CHARS),
            redacted = redacted,
        )
        _tracesByExtension.update { current ->
            val prev = current[extensionId].orEmpty()
            val next = (prev + trace).takeLast(MAX_TRACES_PER_EXTENSION)
            current + (extensionId to next)
        }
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
