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

/**
 * 内存环形日志存储：按扩展 ID 保留最近 80 条执行与脚本日志，
 * 供插件中心「诊断与日志」面板实时展示与排错，不落盘敏感凭据。
 */
object BpxRuntimeLogStore {
    private const val MAX_ENTRIES_PER_EXTENSION = 80
    private const val MAX_MESSAGE_CHARS = 800

    private val sequence = java.util.concurrent.atomic.AtomicLong(0L)
    private val _logsByExtension = MutableStateFlow<Map<String, List<BpxLogEntry>>>(emptyMap())
    val logsByExtension: StateFlow<Map<String, List<BpxLogEntry>>> = _logsByExtension.asStateFlow()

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

    fun logsFor(extensionId: String): List<BpxLogEntry> =
        _logsByExtension.value[extensionId].orEmpty()

    fun clear(extensionId: String) {
        _logsByExtension.update { current -> current - extensionId }
    }

    fun clearAll() {
        _logsByExtension.value = emptyMap()
    }
}
