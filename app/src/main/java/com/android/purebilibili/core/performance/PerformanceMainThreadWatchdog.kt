package com.android.purebilibili.core.performance

import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

internal const val PERFORMANCE_STALL_THRESHOLD_MS = 120L
internal const val PERFORMANCE_MAX_MAIN_THREAD_STALLS = 40
private const val PERFORMANCE_WATCHDOG_PING_INTERVAL_MS = 100L
private const val PERFORMANCE_WATCHDOG_RESOLVE_POLL_MS = 40L
private const val PERFORMANCE_WATCHDOG_MAX_WAIT_MS = 5_000L
private const val PERFORMANCE_WATCHDOG_MAX_STACK_FRAMES = 24
private const val APP_PACKAGE_PREFIX = "com.android.purebilibili."

internal data class PerformanceWatchdogContext(
    val sessionStartNs: Long,
    val windowId: Int?,
    val page: String,
    val interaction: String,
)

internal data class PerformanceStallStackSummary(
    val topAppFrame: String?,
    val stackSignature: String,
    val frames: List<String>,
)

internal data class PerformanceMainThreadStall(
    val offsetMs: Double,
    val durationMs: Double,
    val resolved: Boolean,
    val windowId: Int?,
    val page: String,
    val interaction: String,
    val threadState: String,
    val topAppFrame: String?,
    val stackSignature: String,
    val stackFrames: List<String>,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("offsetMs", offsetMs)
        .put("durationMs", durationMs)
        .put("resolved", resolved)
        .put("windowId", windowId ?: JSONObject.NULL)
        .put("page", page)
        .put("interaction", interaction)
        .put("threadState", threadState)
        .put("topAppFrame", topAppFrame ?: JSONObject.NULL)
        .put("stackSignature", stackSignature)
        .put("stackFrames", JSONArray(stackFrames))
}

/**
 * 仅保留类、方法与行号，不包含参数、变量或用户内容。
 * 优先定位应用自身帧（com.android.purebilibili.*），便于开发者直接对齐代码位置。
 */
internal fun summarizeStallStack(
    elements: Array<StackTraceElement>,
    maxFrames: Int = PERFORMANCE_WATCHDOG_MAX_STACK_FRAMES,
): PerformanceStallStackSummary {
    val frames = elements.take(maxFrames).map(::formatStackElement)
    val topApp = elements.firstOrNull { it.className.startsWith(APP_PACKAGE_PREFIX) }
        ?.let(::formatShortFrame)
    val fallbackFrame = elements.firstOrNull { !isGenericMainLooperFrame(it.className) }
        ?.let(::formatShortFrame)
        ?: elements.firstOrNull()?.let(::formatShortFrame)
        ?: "unknown"
    return PerformanceStallStackSummary(
        topAppFrame = topApp,
        stackSignature = topApp ?: fallbackFrame,
        frames = frames,
    )
}

private fun formatStackElement(element: StackTraceElement): String {
    val location = when {
        element.isNativeMethod -> "Native Method"
        element.fileName != null && element.lineNumber >= 0 -> "${element.fileName}:${element.lineNumber}"
        element.fileName != null -> element.fileName
        else -> "Unknown Source"
    }
    return "${element.className}.${element.methodName}($location)"
}

private fun formatShortFrame(element: StackTraceElement): String {
    val simpleClass = element.className.substringAfterLast('.')
    val lineSuffix = if (element.lineNumber > 0) ":${element.lineNumber}" else ""
    return "$simpleClass.${element.methodName}$lineSuffix"
}

private fun isGenericMainLooperFrame(className: String): Boolean =
    className == "android.os.MessageQueue" ||
        className == "android.os.Looper" ||
        className == "android.os.Handler" ||
        className == "android.app.ActivityThread" ||
        className == "java.lang.reflect.Method" ||
        className.startsWith("com.android.internal.os.RuntimeInit") ||
        className.startsWith("com.android.internal.os.ZygoteInit")

/**
 * 轻量主线程卡顿采样器：仅在专项采集开启且前台活跃时运行。
 * 正常流畅期间每 100ms 投递同一个预分配 Runnable，主线程迅速响应时不触发任何堆栈抓取。
 * 仅当主线程超过 120ms 未响应时抓取一次主线程堆栈，并在其恢复后回填实际阻塞耗时。
 */
internal class PerformanceMainThreadWatchdog(
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
    private val mainThread: Thread = Looper.getMainLooper().thread,
    private val stallThresholdMs: Long = PERFORMANCE_STALL_THRESHOLD_MS,
    private val pingIntervalMs: Long = PERFORMANCE_WATCHDOG_PING_INTERVAL_MS,
) {
    private val pingSeq = AtomicLong(0L)
    private val ackSeq = AtomicLong(0L)
    private val ackNs = AtomicLong(0L)
    private val pingRunnable = Runnable {
        ackNs.set(System.nanoTime())
        ackSeq.set(pingSeq.get())
    }

    suspend fun runWhileActive(
        isRecording: () -> Boolean,
        contextProvider: () -> PerformanceWatchdogContext?,
        onStall: (PerformanceMainThreadStall) -> Unit,
    ) = withContext(Dispatchers.Default) {
        try {
            while (currentCoroutineContext().isActive && isRecording()) {
                val seq = pingSeq.incrementAndGet()
                val postedNs = System.nanoTime()
                if (!mainHandler.post(pingRunnable)) {
                    delay(pingIntervalMs)
                    continue
                }
                delay(stallThresholdMs)
                if (!isRecording()) break
                if (ackSeq.get() >= seq) {
                    val remainingWait = (pingIntervalMs - stallThresholdMs).coerceAtLeast(0L)
                    if (remainingWait > 0L) delay(remainingWait)
                    continue
                }
                // 主线程已阻塞至少 stallThresholdMs：抓取一次堆栈，不重复打断主线程。
                val captureContext = contextProvider()
                val state = mainThread.state.name
                val stackSummary = runCatching { summarizeStallStack(mainThread.stackTrace) }
                    .getOrElse {
                        PerformanceStallStackSummary(
                            topAppFrame = null,
                            stackSignature = "stack_unavailable",
                            frames = emptyList(),
                        )
                    }
                // 等待主线程恢复以获得接近真实的卡顿时长（最多等待 5s）。
                var waitedMs = stallThresholdMs
                while (
                    currentCoroutineContext().isActive &&
                    isRecording() &&
                    ackSeq.get() < seq &&
                    waitedMs < PERFORMANCE_WATCHDOG_MAX_WAIT_MS
                ) {
                    delay(PERFORMANCE_WATCHDOG_RESOLVE_POLL_MS)
                    waitedMs += PERFORMANCE_WATCHDOG_RESOLVE_POLL_MS
                }
                val resolved = ackSeq.get() >= seq
                val endNs = if (resolved) ackNs.get().coerceAtLeast(postedNs) else System.nanoTime()
                val durationMs = (endNs - postedNs) / 1_000_000.0
                if (captureContext != null && durationMs >= stallThresholdMs) {
                    onStall(
                        PerformanceMainThreadStall(
                            offsetMs = ((postedNs - captureContext.sessionStartNs) / 1_000_000.0).coerceAtLeast(0.0),
                            durationMs = durationMs,
                            resolved = resolved,
                            windowId = captureContext.windowId,
                            page = captureContext.page,
                            interaction = captureContext.interaction,
                            threadState = state,
                            topAppFrame = stackSummary.topAppFrame,
                            stackSignature = stackSummary.stackSignature,
                            stackFrames = stackSummary.frames,
                        )
                    )
                }
                delay(pingIntervalMs)
            }
        } finally {
            mainHandler.removeCallbacks(pingRunnable)
        }
    }
}
