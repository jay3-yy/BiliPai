package com.android.purebilibili.core.performance

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.view.FrameMetrics
import androidx.metrics.performance.FrameData
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.core.ui.performance.AppRuntimeVisualGuardTracker
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal const val PERFORMANCE_CAPTURE_SETTING_ID = "diagnostics.performance_capture"
internal const val PERFORMANCE_CAPTURE_TITLE = "性能专项测试"
internal const val PERFORMANCE_CAPTURE_SECTION = "performance_diagnostics"
internal const val PERFORMANCE_CAPTURE_SECTION_TITLE = "性能排查"
private const val PERFORMANCE_MEASUREMENT_NOTES = "offsetMs 相对 startedMonotonicNs，使用不含深度休眠的单调时钟；elapsedMs 包含休眠。API31+ 硬件窗口的 frames 与 hwui 同源，按原始 intended-vsync 去重；其他窗口的 UI 统计使用 JankStats。UI 卡顿采用截止时间两倍启发式，API31 以下沿用 JankStats 判定；≥100ms 长帧独立计数，不受截止时间放宽影响。uiFrameSource 标记每窗来源，duplicateHwuiCallbacks 记录重复回调。慢帧的 activeSignals 记录与帧时间区间相交的操作。homeInteractionFrames 汇总首页各操作的 UI 帧，同一帧可以计入多个操作。面板刷新率不代表应用提交帧率。百分位为 1ms 桶上界，501 表示超过 500ms。CPU 以单核 100% 计。资源约每 5 秒采样，包含 GC 增量、Graphics 内存与视觉守卫状态，恢复前台时重置区间。前台期间启用轻量主线程 Watchdog，仅在主线程阻塞 ≥120ms 时抓取精简调用栈（仅类/方法/行号，最多 40 条）。前台窗口分别记录，最多 32 个窗口，每窗保留最近 40 次转场。窗口恢复到首个 UI 帧记录应用生命周期响应时间。转场 startReason、outcome 和 completeMotionBoundaries 标记观察边界；转场时长包含手势停留，不等于页面加载耗时。导航排行只覆盖每窗保留的最近 40 次转场。滚动尾段为最后位移后的 120ms。GPU 和帧截止指标由 API31+ 系统提供，缺失项为 null。droppedMetricCallbacks 记录采集回调丢失数。检查点按采样周期保存。播放器解码、缓冲和媒体丢帧不在采集范围内。"
private const val PERFORMANCE_COVERAGE_NOTE = "页面排序包含停留、滚动和切换，优先按 ≥100ms 长帧数排序；sceneRanking 保留各操作独立分布，navigationRanking 保留单次转场；developerDiagnostics 汇总 HWUI 瓶颈阶段、主线程阻塞热点、GC/内存/温控与标记前 30 秒关联证据。pageAtEnd 和 windowIdAtEnd 仅记录采样结束时的位置。"
private const val MAX_CAPTURE_MS = 15 * 60 * 1000L
private val HWUI_UI_METRIC_IDS = intArrayOf(
    FrameMetrics.UNKNOWN_DELAY_DURATION, FrameMetrics.INPUT_HANDLING_DURATION,
    FrameMetrics.ANIMATION_DURATION, FrameMetrics.LAYOUT_MEASURE_DURATION,
    FrameMetrics.DRAW_DURATION, FrameMetrics.SYNC_DURATION,
)

internal data class PerformanceCaptureStatus(
    val recording: Boolean = false,
    val message: String = "尚未开始采集",
    val startedElapsedMs: Long? = null,
    val markerCount: Int = 0,
    val stallCount: Int = 0,
    val lastMarkedPage: String? = null,
    val lastMarkedAtMs: Long = 0L,
)
internal data class PerformanceWorkToken(
    val sessionStartNs: Long, val startedNs: Long, val stage: String, val windowId: Int, val page: String,
    val isMainThread: Boolean,
)

/** 用户主动开启的有界会话。只在 Activity RESUMED 时采样，不改变刷新率或视觉策略。 */
internal object PerformanceCapture {
    private val mutableStatus = MutableStateFlow(PerformanceCaptureStatus())
    val status = mutableStatus.asStateFlow()
    private var session: Session? = null
    private class WindowState(val id: Int, val kind: String, var page: String, val displaySnapshot: () -> JSONObject) {
        var resumed = false
        var lastResumeOrder = 0L
        val transitionOwners = mutableSetOf<Any>()
        var motionKind = "navigation"
        var phase: String? = null
        var destination: Any? = null
    }
    private data class WindowHandoff(
        val fromWindowId: Int?, val fromPage: String?, val toWindowId: Int, val toPage: String, val resumedNs: Long,
        var firstUiFrameNs: Long? = null, var outcome: String = "awaiting_ui_frame",
    )
    private class CapturedWindow(val id: Int, val kind: String, startNs: Long, page: String, transitioning: Boolean) {
        val timeline = PerformanceSceneTimeline(startNs, page, transitioning)
        val navigation = PerformanceNavigationTracker(page)
        val ui = PerformanceFrameSummary()
        val hwui = PerformanceHwuiSummary()
        val hwuiIdentity = PerformanceFrameIdentity()
        val fallbackUiIdentity = PerformanceFrameIdentity()
        var hwuiAvailable: Boolean? = null
        var closed = false
        var pendingHandoff: WindowHandoff? = null
    }
    private val registeredWindows = java.util.IdentityHashMap<Any, WindowState>()
    private val mutableInteractionTimelines = MutableStateFlow<Map<Any, PerformanceSceneTimeline>>(emptyMap())
    val interactionTimelines = mutableInteractionTimelines.asStateFlow()
    private var nextWindowId = 0
    private var resumeOrder = 0L
    private val samplingOwner = MutableStateFlow<Any?>(null)
    private val diagnosticSignalKeys = setOf(
        "VideoCardTransition", "home:pager_swipe", "home:header_transition",
        "video_detail:tab_swipe", "video_detail:intro_scroll", "video_detail:comment_scroll",
        "video_detail:player_swipe_collapse",
    )
    private val navigationWorkStages = setOf(
        "return_prepare", "player_construct", "player_create", "player_attach",
        "player_view_create", "player_release", "playback_exit_cleanup",
    )
    private data class NavigationWork(val token: PerformanceWorkToken, val durationNs: Long)
    private data class DataEvent(
        val timeNs: Long,
        val screen: String,
        val action: String,
        val windowId: Int,
        val page: String,
        val videoClickNs: Long?,
    )

    fun recordScreenCommit(owner: Any, screen: String, navigationReady: Boolean) {
        if (!status.value.recording) return
        synchronized(this) {
            val captured = recordingWindow(owner) ?: return
            session?.screenCommits?.record(captured.id, screen, navigationReady)
        }
    }

    /** 数据工作入口事件，不等同于 HTTP 请求；不保存查询词、账号或媒体身份。 */
    fun recordDataEvent(screen: String, action: String, videoClickNs: Long? = null) {
        if (!status.value.recording) return
        synchronized(this) {
            val current = session?.takeIf { status.value.recording } ?: return
            val window = registeredWindows.values.filter { it.resumed }.maxByOrNull { it.lastResumeOrder } ?: return
            if (videoClickNs != null && videoClickNs < current.startedNanoTime) return
            if (current.dataEvents.size == 100) current.dataEvents.removeFirst()
            current.dataEvents.addLast(DataEvent(System.nanoTime(), screen, action, window.id, window.page, videoClickNs))
        }
    }

    /** 仅专项开启时测量离散的导航同步工作；不采集逐帧录制，也不保存媒体身份。 */
    fun beginNavigationWork(stage: String): PerformanceWorkToken? {
        if (!status.value.recording || stage !in navigationWorkStages) return null
        return synchronized(this) {
            val current = session?.takeIf { status.value.recording } ?: return@synchronized null
            val window = registeredWindows.values.filter { it.resumed }.maxByOrNull { it.lastResumeOrder }
                ?: return@synchronized null
            PerformanceWorkToken(current.startedNanoTime, System.nanoTime(), stage, window.id, window.page,
                android.os.Looper.myLooper() == android.os.Looper.getMainLooper())
        }
    }

    fun finishNavigationWork(token: PerformanceWorkToken) {
        val durationNs = System.nanoTime() - token.startedNs
        synchronized(this) {
            val current = session?.takeIf { status.value.recording && it.startedNanoTime == token.sessionStartNs } ?: return
            if (current.navigationWork.size == 100) current.navigationWork.removeFirst()
            current.navigationWork.addLast(NavigationWork(token, durationNs))
        }
    }

    private data class SampleCounters(val frames: Long, val jankyFrames: Long, val longFrames: Long, val deadlineFrames: Long, val missedDeadlines: Long)

    private class Session(val environment: JSONObject) {
        val startedNanoTime = System.nanoTime()
        val windows = linkedMapOf<Int, CapturedWindow>()
        var omittedWindows = 0
        val handoffs = ArrayDeque<WindowHandoff>()
        var lastForeground: Pair<Int, String>? = null
        val scenes = linkedMapOf<String, PerformanceFrameSummary>()
        val homeInteractionFrames = linkedMapOf<PerformanceHomeSignal, PerformanceFrameSummary>()
        val hwui = PerformanceHwuiSummary()
        val hwuiScenes = linkedMapOf<String, PerformanceHwuiSummary>()
        val slowHwuiFrames = JSONArray()
        val startedWallMs = System.currentTimeMillis()
        val startedElapsedMs = SystemClock.elapsedRealtime()
        var nextResourceSampleAtMs = startedElapsedMs + 5_000
        val total = PerformanceFrameSummary()
        val pages = linkedMapOf<String, PerformanceFrameSummary>()
        val samples = JSONArray()
        val intervals = mutableListOf<PerformanceIntervalInsight>()
        val markers = JSONArray()
        val navigationWork = ArrayDeque<NavigationWork>()
        val screenCommits = PerformanceScreenCommitCounts()
        val dataEvents = ArrayDeque<DataEvent>()
        val slowFrames = JSONArray()
        val mainThreadStalls = ArrayDeque<PerformanceMainThreadStall>()
        var foregroundMs = 0L
        var foregroundSinceMs: Long? = null
        var stopReason: String? = null
        var stoppedElapsedMs: Long? = null
        var stoppedNanoTime: Long? = null
    }

    private fun Session.sampleCounters() = SampleCounters(total.frames, total.jankyFrames, total.longFrames100Ms, hwui.deadlineAvailableFrames, hwui.missedDeadlines)

    @Synchronized
    fun registerWindow(owner: Any, kind: String, initialRoute: String?, displaySnapshot: () -> JSONObject) {
        val state = WindowState(++nextWindowId, kind, pageName(initialRoute), displaySnapshot)
        registeredWindows[owner] = state
        session?.takeIf { status.value.recording }?.let { addWindow(it, state) }
    }

    @Synchronized
    fun unregisterWindow(owner: Any) {
        val state = registeredWindows.remove(owner) ?: return
        mutableInteractionTimelines.update { it - owner }
        session?.windows?.get(state.id)?.let {
            it.navigation.finish(System.nanoTime(), "window_destroyed")
            it.pendingHandoff?.outcome = "window_destroyed_before_ui_frame"
            it.pendingHandoff = null
            it.closed = true
        }
        selectSampler()
        if (registeredWindows.values.none { it.resumed }) session?.let(::closeForeground)
    }

    private fun publishInteractionTimelines(current: Session) {
        mutableInteractionTimelines.value = buildMap {
            for ((owner, state) in registeredWindows) {
                if (state.resumed) current.windows[state.id]?.let { put(owner, it.timeline) }
            }
        }
    }

    private fun pageName(route: String?) = route?.substringBefore('/')?.substringBefore('?') ?: "unknown"

    private fun addWindow(current: Session, state: WindowState) {
        if (current.windows.size == 32) { current.omittedWindows++; return }
        val now = System.nanoTime()
        current.windows[state.id] = CapturedWindow(state.id, state.kind, now, state.page, state.transitionOwners.isNotEmpty()).also {
            if (state.resumed && state.transitionOwners.isNotEmpty()) it.navigation.motion(now, true, state.motionKind, state.phase, "capture_started_mid_motion")
        }
    }

    private fun selectSampler() {
        samplingOwner.value = if (registeredWindows.values.any { it.resumed })
            registeredWindows.entries.minByOrNull { it.value.id }?.key else null
    }

    @Synchronized
    fun setPage(owner: Any, route: String?, destination: Any) {
        val state = registeredWindows[owner] ?: return
        val destinationChanged = state.destination !== destination
        state.destination = destination
        state.page = pageName(route)
        if (!status.value.recording) return
        session?.let { if (it.lastForeground?.first == state.id) it.lastForeground = state.id to state.page }
        session?.windows?.get(state.id)?.let {
            it.timeline.boundary(System.nanoTime(), state.page, state.transitionOwners.isNotEmpty())
            if (destinationChanged) it.navigation.pageChanged(state.page, System.nanoTime())
        }
    }

    private fun recordingWindow(owner: Any): CapturedWindow? {
        if (!status.value.recording) return null
        val state = registeredWindows[owner]?.takeIf { it.resumed } ?: return null
        return session?.windows?.get(state.id)
    }

    @Synchronized
    fun onFrame(owner: Any, frame: FrameData) {
        val current = session ?: return
        val captured = recordingWindow(owner) ?: return
        // API31+ 硬件窗口统一消费原始 FrameMetrics；JankStats 的起点可能被推至上一帧末尾，
        // 因而不能用它重建原始帧身份或再累计一份 UI 数据。
        if (Build.VERSION.SDK_INT >= 31 && captured.hwuiAvailable != false) return
        if (elapsed(current) >= MAX_CAPTURE_MS) {
            stop("time_limit")
            return
        }
        if (frame.frameStartNanos < current.startedNanoTime) return
        if (!captured.fallbackUiIdentity.accept(frame.frameStartNanos)) return
        val startNs = frame.frameStartNanos
        val durationNs = frame.frameDurationUiNanos
        val scene = captured.timeline.sceneAt(startNs, startNs + durationNs)
        recordUiFrame(current, captured, startNs, durationNs, frame.isJank, scene) {
            frame.states.map { it.key }.filter { it in diagnosticSignalKeys }
        }
    }

    private inline fun recordUiFrame(
        current: Session, captured: CapturedWindow, startNs: Long, durationNs: Long,
        isJank: Boolean, scene: PerformanceScene, extraSignals: () -> List<String> = { emptyList() },
    ) {
        val windowSceneKey = "${captured.id}/${scene.key}"
        val sceneKey = if (windowSceneKey in current.scenes || current.scenes.size < 64) windowSceneKey else "other"
        captured.pendingHandoff?.takeIf { startNs >= it.resumedNs }?.let {
            it.firstUiFrameNs = startNs
            it.outcome = "ui_frame_observed"
            captured.pendingHandoff = null
        }
        captured.ui.add(durationNs, isJank)
        captured.navigation.uiFrame(startNs, startNs + durationNs, durationNs, isJank)
        current.scenes.getOrPut(sceneKey) { PerformanceFrameSummary() }.add(durationNs, isJank)
        current.total.add(durationNs, isJank)
        val windowPage = "${captured.id}/${scene.page}"
        val pageKey = if (windowPage in current.pages || current.pages.size < 48) windowPage else "other"
        current.pages.getOrPut(pageKey) { PerformanceFrameSummary() }
            .add(durationNs, isJank)
        for (signal in scene.homeSignals) {
            current.homeInteractionFrames.getOrPut(signal) { PerformanceFrameSummary() }.add(durationNs, isJank)
        }
        if (durationNs >= 100_000_000L) {
            if (current.slowFrames.length() == 100) current.slowFrames.remove(0)
            current.slowFrames.put(JSONObject().put("offsetMs", (startNs - current.startedNanoTime) / 1_000_000.0)
                .put("windowId", captured.id).put("page", scene.page).put("interaction", scene.interaction).put("uiDurationMs", durationNs / 1_000_000.0)
                .put("activeSignals", JSONArray(scene.homeSignals.map { it.reportKey } + extraSignals())))
        }
    }

    fun onScroll(owner: Any, vertical: Boolean = false) {
        interactionTimelines.value[owner]?.scroll(System.nanoTime(), vertical)
    }

    @Synchronized
    fun setTransition(windowOwner: Any, owner: Any, active: Boolean, kind: String = "navigation", phase: String? = null, disposed: Boolean = false) {
        val state = registeredWindows[windowOwner] ?: return
        val wasRunning = state.transitionOwners.isNotEmpty()
        if (active) state.transitionOwners.add(owner) else state.transitionOwners.remove(owner)
        if (active) {
            if (!wasRunning) state.phase = null
            state.motionKind = kind
            if (phase != null) state.phase = phase
        }
        val running = state.transitionOwners.isNotEmpty()
        val motionPhase = state.phase
        if (!running) state.phase = null
        val captured = recordingWindow(windowOwner) ?: return
        val now = System.nanoTime()
        if (wasRunning != running) captured.timeline.boundary(now, state.page, running)
        if (disposed && !running) captured.navigation.finish(now, "entry_disposed")
        else captured.navigation.motion(now, running, state.motionKind, motionPhase)
    }

    @Synchronized
    fun setHwuiAvailable(owner: Any, available: Boolean) { recordingWindow(owner)?.hwuiAvailable = available }

    @Synchronized
    fun onHwuiFrame(owner: Any, metrics: FrameMetrics, droppedCallbacks: Int) {
        val current = session ?: return
        val captured = recordingWindow(owner) ?: return
        if (elapsed(current) >= MAX_CAPTURE_MS) { stop("time_limit"); return }
        val startNs = metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP)
        if (startNs < current.startedNanoTime || !captured.hwuiIdentity.accept(startNs)) return
        val uiDuration = HWUI_UI_METRIC_IDS.sumOf { metrics.getMetric(it).coerceAtLeast(0) }
        val scene = captured.timeline.sceneAt(startNs, startNs + uiDuration)
        val windowSceneKey = "${captured.id}/${scene.key}"
        val key = if (windowSceneKey in current.hwuiScenes || current.hwuiScenes.size < 32) windowSceneKey else "other"
        captured.hwui.add(metrics, droppedCallbacks)
        current.hwui.add(metrics, droppedCallbacks)
        current.hwuiScenes.getOrPut(key) { PerformanceHwuiSummary() }.add(metrics, droppedCallbacks)
        val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        val deadline = if (Build.VERSION.SDK_INT >= 31) metrics.getMetric(FrameMetrics.DEADLINE) else -1L
        if (Build.VERSION.SDK_INT >= 31) {
            recordUiFrame(current, captured, startNs, uiDuration, isPerformanceUiJank(uiDuration, deadline), scene)
        }
        val gpuDuration = if (Build.VERSION.SDK_INT >= 31) metrics.getMetric(FrameMetrics.GPU_DURATION) else -1L
        captured.navigation.hwuiFrame(startNs, startNs + uiDuration, total, metrics.getMetric(FrameMetrics.DRAW_DURATION), gpuDuration, deadline, droppedCallbacks)
        if (total >= 100_000_000 || (deadline >= 0 && total > deadline)) {
            if (current.slowHwuiFrames.length() == 100) current.slowHwuiFrames.remove(0)
            current.slowHwuiFrames.put(JSONObject()
                .put("offsetMs", (startNs - current.startedNanoTime) / 1_000_000.0)
                .put("intendedVsyncNs", startNs).put("windowId", captured.id).put("page", scene.page).put("interaction", scene.interaction)
                .put("activeSignals", JSONArray(scene.homeSignals.map { it.reportKey }))
                .put("deadlineMs", if (deadline < 0) JSONObject.NULL else deadline / 1_000_000.0)
                .put("stagesMs", JSONObject().apply {
                    for ((name, metric) in PerformanceHwuiSummary.BASE_STAGES) {
                        val duration = metrics.getMetric(metric)
                        put(name, if (duration < 0) JSONObject.NULL else duration / 1_000_000.0)
                    }
                    val gpu = if (Build.VERSION.SDK_INT >= 31) metrics.getMetric(FrameMetrics.GPU_DURATION) else -1L
                    put("gpu", if (gpu < 0) JSONObject.NULL else gpu / 1_000_000.0)
                }))
        }
    }

    suspend fun start(context: Context) {
        val environment = withContext(Dispatchers.IO) {
            buildPerformanceCaptureEnvironment(context)
        }
        synchronized(this) {
            val current = Session(environment).apply {
                registeredWindows.values.forEach { addWindow(this, it) }
                registeredWindows.values.filter { it.resumed }.maxByOrNull { it.lastResumeOrder }?.let {
                    lastForeground = it.id to it.page
                    foregroundSinceMs = SystemClock.elapsedRealtime()
                }
            }
            session = current
            publishInteractionTimelines(current)
            mutableStatus.value = PerformanceCaptureStatus(
                recording = true,
                message = localizedString(R.string.w17_perf_capturing_hint, "正在采集；请正常使用并复现问题，最长 15 分钟"),
                startedElapsedMs = current.startedElapsedMs,
            )
        }
        checkpoint(context)
    }

    @Synchronized
    fun fail(message: String) {
        stop("storage_error")
        mutableStatus.value = PerformanceCaptureStatus(false, message)
    }

    @Synchronized
    fun mark(owner: Any, note: String? = null) {
        val current = session ?: return
        if (!status.value.recording) return
        val windowState = registeredWindows[owner]
        if (current.markers.length() < 100) {
            val markerJson = JSONObject()
                .put("offsetMs", timelineOffset(current))
                .put("wallMs", System.currentTimeMillis())
                .put("reviewFromOffsetMs", (timelineOffset(current) - 30_000).coerceAtLeast(0))
                .put("windowId", windowState?.id ?: JSONObject.NULL)
                .put("page", windowState?.page ?: JSONObject.NULL)
            note?.trim()?.takeIf(String::isNotEmpty)?.let { markerJson.put("note", it.take(120)) }
            current.markers.put(markerJson)
            val markerCount = current.markers.length()
            mutableStatus.update {
                it.copy(
                    message = localizedString(R.string.w17_perf_marked_fmt, "已标记问题时间点（$markerCount）；采集继续", markerCount),
                    markerCount = markerCount,
                    lastMarkedPage = windowState?.page,
                    lastMarkedAtMs = SystemClock.elapsedRealtime(),
                )
            }
        } else {
            mutableStatus.update {
                it.copy(
                    message = localizedString(R.string.w17_perf_max_markers, "已保留 100 个问题标记；采集继续"),
                    markerCount = current.markers.length(),
                )
            }
        }
    }

    @Synchronized
    private fun recordMainThreadStall(stall: PerformanceMainThreadStall) {
        val current = session?.takeIf { status.value.recording } ?: return
        if (current.mainThreadStalls.size == PERFORMANCE_MAX_MAIN_THREAD_STALLS) {
            current.mainThreadStalls.removeFirst()
        }
        current.mainThreadStalls.addLast(stall)
        mutableStatus.update { it.copy(stallCount = current.mainThreadStalls.size) }
    }

    @Synchronized
    private fun watchdogContextSnapshot(): PerformanceWatchdogContext? {
        val current = session?.takeIf { status.value.recording } ?: return null
        val activeWindow = registeredWindows.values.filter { it.resumed }.maxByOrNull { it.lastResumeOrder }
            ?: return null
        val captured = current.windows[activeWindow.id]
        val now = System.nanoTime()
        val interaction = captured?.timeline?.sceneAt(now, now)?.interaction ?: "unknown"
        return PerformanceWatchdogContext(
            sessionStartNs = current.startedNanoTime,
            windowId = activeWindow.id,
            page = activeWindow.page,
            interaction = interaction,
        )
    }

    @Synchronized
    fun stop(reason: String = "user") {
        val current = session ?: return
        if (!status.value.recording) return
        closeForeground(current)
        current.windows.values.forEach {
            it.navigation.finish(System.nanoTime(), reason)
            it.pendingHandoff?.outcome = "capture_ended_before_ui_frame"
            it.pendingHandoff = null
        }
        current.stopReason = reason
        current.stoppedElapsedMs = SystemClock.elapsedRealtime()
        current.stoppedNanoTime = System.nanoTime()
        mutableInteractionTimelines.value = emptyMap()
        mutableStatus.value = PerformanceCaptureStatus(
            recording = false,
            message = localizedString(
                R.string.w17_perf_capture_done_fmt,
                "采集已结束：${current.windows.size} 个窗口，${current.windows.values.sumOf { it.navigation.observedMotions }} 次转场，${current.total.frames} 帧；可分享报告",
                current.windows.size,
                current.windows.values.sumOf { it.navigation.observedMotions },
                current.total.frames,
            ),
            markerCount = current.markers.length(),
            stallCount = current.mainThreadStalls.size,
        )
    }

    /** 统一停止、落盘并读取预览，供悬浮条与设置页共用。 */
    suspend fun stopAndSave(context: Context): PerformanceReportPreview {
        stop("user")
        checkpoint(context)
        return readPreview(context)
    }

    @Synchronized
    fun setWindowResumed(owner: Any, resumed: Boolean) {
        val state = registeredWindows[owner] ?: return
        state.resumed = resumed
        if (resumed) state.lastResumeOrder = ++resumeOrder
        selectSampler()
        val now = System.nanoTime()
        session?.windows?.get(state.id)?.let {
            if (resumed) {
                it.timeline.boundary(now, state.page, state.transitionOwners.isNotEmpty())
                if (status.value.recording && state.transitionOwners.isNotEmpty()) it.navigation.motion(now, true, state.motionKind, state.phase, "window_resumed_mid_motion")
                if (status.value.recording) session?.let { current ->
                    val from = current.lastForeground
                    val handoff = WindowHandoff(from?.first, from?.second, state.id, state.page, now)
                    current.handoffs.addLast(handoff)
                    if (current.handoffs.size > 100) current.handoffs.removeFirst()
                    it.pendingHandoff = handoff
                    current.lastForeground = state.id to state.page
                }
            } else {
                it.navigation.finish(now, "window_paused")
                it.pendingHandoff?.outcome = "window_paused_before_ui_frame"
                it.pendingHandoff = null
            }
        }
        session?.takeIf { status.value.recording }?.let {
            publishInteractionTimelines(it)
            if (registeredWindows.values.any { state -> state.resumed }) {
                if (it.foregroundSinceMs == null) it.foregroundSinceMs = SystemClock.elapsedRealtime()
            } else closeForeground(it)
        }
    }

    /** 各 Activity 提供生命周期作用域，但仅被选中的一个运行进程资源采样；无前台窗口时取消。 */
    suspend fun observeProcessSamples(context: Context, owner: Any) {
        try {
            combine(status.map { it.recording }, samplingOwner) { recording, sampler -> recording && sampler === owner }
                .distinctUntilChanged().collectLatest { sampling ->
                    if (!sampling) {
                        val ownsSampler = synchronized(this@PerformanceCapture) {
                            registeredWindows.entries.minByOrNull { it.value.id }?.key === owner
                        }
                        if (ownsSampler) checkpointObserved(context)
                        return@collectLatest
                    }
                    synchronized(this@PerformanceCapture) {
                        session?.let { if (elapsed(it) >= MAX_CAPTURE_MS) stop("time_limit") }
                    }
                    var previousTime = SystemClock.elapsedRealtime()
                    var previousNanoTime = System.nanoTime()
                    var previousCounters = synchronized(this@PerformanceCapture) { session?.sampleCounters() } ?: return@collectLatest
                    var previousCpu = Process.getElapsedCpuTime()
                    var previousGc = readGcRuntimeStats()
                    coroutineScope {
                        val watchdogJob = launch {
                            PerformanceMainThreadWatchdog().runWhileActive(
                                isRecording = { status.value.recording },
                                contextProvider = ::watchdogContextSnapshot,
                                onStall = ::recordMainThreadStall,
                            )
                        }
                        try {
                            while (status.value.recording) {
                                val waitMs = synchronized(this@PerformanceCapture) {
                                    ((session?.nextResourceSampleAtMs ?: SystemClock.elapsedRealtime()) - SystemClock.elapsedRealtime()).coerceIn(250L, 5_000L)
                                }
                                delay(waitMs)
                                val now = SystemClock.elapsedRealtime()
                                val cpu = Process.getElapsedCpuTime()
                                val sampleNanoTime = System.nanoTime()
                                val activeWindow = synchronized(this@PerformanceCapture) {
                                    registeredWindows.values.filter { it.resumed }.maxByOrNull { it.lastResumeOrder }
                                }
                                val display = activeWindow?.displaySnapshot?.invoke() ?: JSONObject()
                                val (frameCounts, hwuiCumulative) = synchronized(this@PerformanceCapture) {
                                    session?.let { it.sampleCounters() to it.hwui.cumulativeJson() }
                                } ?: break
                                val sampleWindow = synchronized(this@PerformanceCapture) {
                                    activeWindow?.let { it.id to it.page }
                                }
                                val gcBefore = previousGc
                                val (sample, gcAfter) = withContext(Dispatchers.Default) {
                                    val runtime = Runtime.getRuntime()
                                    val power = context.getSystemService(PowerManager::class.java)
                                    val memoryInfo = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
                                    val graphicsKb = memoryInfo.getMemoryStat("summary.graphics")?.toIntOrNull()
                                    val gcNow = readGcRuntimeStats()
                                    val visualGuard = AppRuntimeVisualGuardTracker.decision.value
                                    val json = JSONObject()
                                        .put("processCpuPercentOneCore", (cpu - previousCpu) * 100.0 / (now - previousTime).coerceAtLeast(1L))
                                        .put("javaHeapUsedBytes", runtime.totalMemory() - runtime.freeMemory())
                                        .put("nativeHeapAllocatedBytes", Debug.getNativeHeapAllocatedSize())
                                        .put("pssKb", memoryInfo.totalPss)
                                        .put("graphicsMemoryKb", graphicsKb ?: JSONObject.NULL)
                                        .put("gcCountDelta", gcDelta(gcBefore.gcCount, gcNow.gcCount) ?: JSONObject.NULL)
                                        .put("gcTimeMsDelta", gcDelta(gcBefore.gcTimeMs, gcNow.gcTimeMs) ?: JSONObject.NULL)
                                        .put("blockingGcCountDelta", gcDelta(gcBefore.blockingGcCount, gcNow.blockingGcCount) ?: JSONObject.NULL)
                                        .put("blockingGcTimeMsDelta", gcDelta(gcBefore.blockingGcTimeMs, gcNow.blockingGcTimeMs) ?: JSONObject.NULL)
                                        .put("bytesAllocatedDelta", gcDelta(gcBefore.bytesAllocated, gcNow.bytesAllocated) ?: JSONObject.NULL)
                                        .put("powerSave", power.isPowerSaveMode)
                                        .put("thermalStatus", if (Build.VERSION.SDK_INT >= 29) power.currentThermalStatus else JSONObject.NULL)
                                        .put("visualGuardDowngraded", visualGuard.downgraded)
                                        .put("visualGuardLowBlurForced", visualGuard.forceLowBlurBudget)
                                        .put("display", display)
                                    json to gcNow
                                }
                                val previousSampleTime = previousTime
                                previousTime = now
                                previousCpu = cpu
                                previousGc = gcAfter
                                synchronized(this@PerformanceCapture) {
                                    session?.let { current ->
                                        sample.put("offsetMs", (sampleNanoTime - current.startedNanoTime) / 1_000_000.0).put("windowId", sampleWindow?.first ?: JSONObject.NULL).put("page", sampleWindow?.second ?: JSONObject.NULL)
                                            .put("startOffsetMs", (previousNanoTime - current.startedNanoTime) / 1_000_000.0)
                                            .put("hwuiDeadlineFrames", frameCounts.deadlineFrames - previousCounters.deadlineFrames)
                                            .put("hwuiMissedDeadlines", if (frameCounts.deadlineFrames == previousCounters.deadlineFrames) JSONObject.NULL
                                                else frameCounts.missedDeadlines - previousCounters.missedDeadlines)
                                            .put("foregroundWindowIds", JSONArray(registeredWindows.values.filter { it.resumed }.map { it.id }))
                                            .put("hwuiCumulative", hwuiCumulative)
                                            .put("sampleIntervalMs", now - previousSampleTime)
                                            .put("observedUiFrames", frameCounts.frames - previousCounters.frames)
                                            .put("jankyUiFrames", frameCounts.jankyFrames - previousCounters.jankyFrames)
                                            .put("longUiFrames100Ms", frameCounts.longFrames - previousCounters.longFrames)
                                        current.nextResourceSampleAtMs = now + 5_000
                                        if (current.samples.length() < 180) {
                                            current.samples.put(sample)
                                            current.intervals.add(PerformanceIntervalInsight(
                                                (previousNanoTime - current.startedNanoTime) / 1_000_000.0,
                                                (sampleNanoTime - current.startedNanoTime) / 1_000_000.0,
                                                sampleWindow?.first, sampleWindow?.second,
                                                sample.getLong("observedUiFrames"), sample.getLong("jankyUiFrames"),
                                                sample.getDouble("processCpuPercentOneCore"),
                                                frameCounts.deadlineFrames - previousCounters.deadlineFrames,
                                                frameCounts.missedDeadlines - previousCounters.missedDeadlines,
                                                longFrames100Ms = frameCounts.longFrames - previousCounters.longFrames,
                                            ))
                                        }
                                        previousNanoTime = sampleNanoTime
                                        previousCounters = frameCounts
                                        if (elapsed(current) >= MAX_CAPTURE_MS) stop("time_limit")
                                    }
                                }
                                checkpointObserved(context)
                            }
                        } finally {
                            watchdogJob.cancel()
                        }
                    }
                }
        } finally {
            withContext(NonCancellable) { checkpointObserved(context) }
        }
    }

    private suspend fun checkpointObserved(context: Context) {
        if (synchronized(this) { session?.stopReason == "storage_error" }) return
        try {
            checkpoint(context)
        } catch (error: java.io.IOException) {
            fail(localizedString(R.string.w17_perf_save_fail_fmt, "报告保存失败：${error.localizedMessage}", error.localizedMessage.orEmpty()))
            com.android.purebilibili.core.util.Logger.e("PerformanceCapture", "性能报告写入失败", error)
        }
    }

    private fun closeForeground(current: Session) {
        current.foregroundSinceMs?.let { current.foregroundMs += SystemClock.elapsedRealtime() - it }
        current.foregroundSinceMs = null
    }

    private fun elapsed(current: Session) = (current.stoppedElapsedMs ?: SystemClock.elapsedRealtime()) - current.startedElapsedMs

    private fun timelineOffset(current: Session) = ((current.stoppedNanoTime ?: System.nanoTime()) - current.startedNanoTime) / 1_000_000L

    private fun PerformanceFrameSummary.json() = JSONObject().put("frames", frames)
        .put("jankyFrames", jankyFrames)
        .put("longFrames100Ms", longFrames100Ms)
        .put("jankPercent", if (frames == 0L) JSONObject.NULL else jankyFrames * 100.0 / frames)
        .put("p50UiMsUpperBound", percentileUpperBoundMs(.50) ?: JSONObject.NULL)
        .put("p95UiMsUpperBound", percentileUpperBoundMs(.95) ?: JSONObject.NULL)
        .put("p99UiMsUpperBound", percentileUpperBoundMs(.99) ?: JSONObject.NULL)
        .put("maxUiMs", if (frames == 0L) JSONObject.NULL else maxDurationNanos / 1_000_000.0)

    private fun PerformanceNavigationTracker.Record.json(originNs: Long) = JSONObject()
        .put("id", id).put("startReason", startReason)
        .put("completeMotionBoundaries", startReason == "motion_boundary" && outcome in setOf("settled", "cancelled"))
        .put("fromPage", fromPage).put("toPage", toPage).put("kind", kind).put("outcome", outcome)
        .put("startedOffsetMs", (startedNs - originNs) / 1_000_000.0)
        .put("endedOffsetMs", endedNs?.let { (it - originNs) / 1_000_000.0 } ?: JSONObject.NULL)
        .put("durationMs", endedNs?.let { (it - startedNs) / 1_000_000.0 } ?: JSONObject.NULL)
        .put("ui", ui.json()).put("hwui", JSONObject().put("frames", hwuiFrames)
            .put("deadlineAvailableFrames", deadlineAvailableFrames)
            .put("missedDeadlineFrames", if (deadlineAvailableFrames == 0L) JSONObject.NULL else missedDeadlineFrames)
            .put("droppedMetricCallbacks", droppedMetricCallbacks)
            .put("maxTotalMs", maxTotalNs?.let { it / 1_000_000.0 } ?: JSONObject.NULL)
            .put("maxDrawMs", maxDrawNs?.let { it / 1_000_000.0 } ?: JSONObject.NULL)
            .put("maxGpuMs", maxGpuNs?.let { it / 1_000_000.0 } ?: JSONObject.NULL))

    private fun PerformanceIntervalInsight.json() = JSONObject()
        .put("startOffsetMs", startOffsetMs).put("endOffsetMs", endOffsetMs)
        .put("windowIdAtEnd", windowIdAtEnd ?: JSONObject.NULL).put("pageAtEnd", pageAtEnd ?: JSONObject.NULL)
        .put("uiFrames", frames).put("jankyUiFrames", jankyFrames).put("cpuPercentOneCore", cpuPercentOneCore)
        .put("longUiFrames100Ms", longFrames100Ms ?: JSONObject.NULL)
        .put("hwuiDeadlineFrames", hwuiDeadlineFrames)
        .put("hwuiMissedDeadlines", if (hwuiDeadlineFrames == 0L) JSONObject.NULL else hwuiMissedDeadlines)

    @Synchronized
    private fun snapshot(): (() -> JSONObject)? = session?.let { current ->
        val environment = current.environment
        val startedWallMs = current.startedWallMs
        val startedNanoTime = current.startedNanoTime
        val elapsedMs = elapsed(current)
        val foregroundMs = current.foregroundMs + (current.foregroundSinceMs?.let { SystemClock.elapsedRealtime() - it } ?: 0)
        val stopReason = current.stopReason ?: "checkpoint_unfinished"
        val total = current.total.snapshot()
        val pages = current.pages.mapValues { it.value.snapshot() }
        val scenes = current.scenes.mapValues { it.value.snapshot() }
        val homeInteractionFrames = current.homeInteractionFrames.mapValues { it.value.snapshot() }
        val hwui = current.hwui.snapshot()
        val hwuiScenes = current.hwuiScenes.mapValues { it.value.snapshot() }
        val navigationInputs = mutableListOf<PerformanceNavigationInsight>()
        val windowReports = current.windows.values.map { captured ->
            val ui = captured.ui.snapshot()
            val hardware = captured.hwui.snapshot()
            val navigation = captured.navigation.snapshot()
            navigationInputs += navigation.map { PerformanceNavigationInsight(captured.id, it) }
            val observedMotions = captured.navigation.observedMotions
            val id = captured.id
            val kind = captured.kind
            val closed = captured.closed
            val available = captured.hwuiAvailable
            val duplicates = captured.hwuiIdentity.duplicateCallbacks
            val encodeWindow: () -> JSONObject = {
                JSONObject().put("id", id).put("kind", kind).put("closed", closed)
                    .put("hwuiAvailable", available ?: JSONObject.NULL).put("frames", ui.json()).put("hwui", hardware.json())
                    .put("uiFrameSource", if (available == true && Build.VERSION.SDK_INT >= 31) "raw_frame_metrics"
                        else if (available != null) "jankstats" else JSONObject.NULL)
                    .put("duplicateHwuiCallbacks", duplicates)
                    .put("observedNavigationMotions", observedMotions)
                    .put("navigation", JSONArray(navigation.map { it.json(startedNanoTime) }))
            }
            encodeWindow
        }
        val omittedWindows = current.omittedWindows
        val handoffs = current.handoffs.map { it.copy() }
        val samples = current.samples.copyEntries()
        val intervals = current.intervals.toList()
        val markers = current.markers.copyEntries()
        val slowFrames = current.slowFrames.copyEntries()
        val slowHwuiFrames = current.slowHwuiFrames.copyEntries()
        val navigationWork = current.navigationWork.toList()
        val screenCommits = current.screenCommits.snapshot()
        val dataEvents = current.dataEvents.toList()
        val mainThreadStalls = current.mainThreadStalls.toList()
        val encode: () -> JSONObject = {
            val sceneInputs = scenes.mapNotNull { (key, value) ->
                if (key == "other") null else {
                    val parts = key.split('/')
                    PerformanceSceneInput(parts[0].toInt(), parts[1], parts[2], value)
                }
            }
            val markerInputs = (0 until markers.length()).map { index ->
                val marker = markers.getJSONObject(index)
                PerformanceMarkerInput(marker.getDouble("offsetMs"), marker.getDouble("reviewFromOffsetMs"),
                    if (marker.isNull("windowId")) null else marker.getInt("windowId"))
            }
            val insights = buildPerformanceReportInsights(sceneInputs, intervals, markerInputs)
            val navigationRanking = rankPerformanceNavigation(navigationInputs)
            val sceneRanking = sceneInputs.filter { it.frames.longFrames100Ms > 0 || it.frames.jankyFrames > 0 }
                .sortedWith(compareByDescending<PerformanceSceneInput> { it.frames.longFrames100Ms }
                    .thenByDescending { it.frames.jankyFrames }.thenByDescending { it.frames.maxDurationNanos })
                .take(10)
            val report = JSONObject().put("schema", 6).put("scope", "page_scroll_and_navigation").put("environment", environment)
                .put("startedWallMs", startedWallMs).put("startedMonotonicNs", startedNanoTime).put("elapsedMs", elapsedMs)
                .put("foregroundMs", foregroundMs)
                .put("stopReason", stopReason)
                .put("measurementNotes", PERFORMANCE_MEASUREMENT_NOTES)
                .put("analysis", JSONObject()
                    .put("pageRankingMethod", "All interactions; UI frames >=100ms descending, then janky frames, jank ratio and max UI duration")
                    .put("coverageNote", PERFORMANCE_COVERAGE_NOTE)
                    .put("pageRanking", JSONArray(insights.pages.map {
                        JSONObject().put("windowId", it.windowId).put("page", it.page)
                            .put("interactions", JSONArray(it.interactions)).put("ui", it.frames.json())
                    }))
                    .put("sceneRanking", JSONArray(sceneRanking.map {
                        JSONObject().put("windowId", it.windowId).put("page", it.page)
                            .put("interaction", it.interaction).put("ui", it.frames.json())
                    }))
                    .put("homeInteractionFrames", JSONObject().apply {
                        for ((signal, frames) in homeInteractionFrames) put(signal.reportKey, frames.json())
                    })
                    .put("navigationRanking", JSONArray(navigationRanking.map {
                        it.record.json(startedNanoTime).put("windowId", it.windowId)
                    }))
                    .put("problemIntervals", JSONArray(insights.intervals.map { it.json() }))
                    .put("markedWindows", JSONArray(insights.markers.map {
                        JSONObject().put("markerOffsetMs", it.marker.offsetMs).put("reviewFromOffsetMs", it.marker.reviewFromMs)
                            .put("markerWindowId", it.marker.windowId ?: JSONObject.NULL)
                            .put("overlappingIntervals", JSONArray(it.intervals.map { interval -> interval.json() }))
                    }))
                    .put("summaryText", insights.summaryText + formatPerformanceNavigationSummary(navigationRanking.map { it.summaryRow() })))
                .put("frames", total.json())
                .put("scenes", JSONObject().apply { scenes.forEach { (key, value) -> put(key, value.json()) } })
                .put("windows", JSONArray(windowReports.map { it() })).put("omittedWindows", omittedWindows)
                .put("windowHandoffs", JSONArray(handoffs.map {
                    JSONObject().put("fromWindowId", it.fromWindowId ?: JSONObject.NULL).put("fromPage", it.fromPage ?: JSONObject.NULL)
                        .put("toWindowId", it.toWindowId).put("toPage", it.toPage).put("outcome", it.outcome)
                        .put("resumedOffsetMs", (it.resumedNs - startedNanoTime) / 1_000_000.0)
                        .put("resumeToFirstUiFrameMs", it.firstUiFrameNs?.let { frame -> (frame - it.resumedNs) / 1_000_000.0 } ?: JSONObject.NULL)
                }))
                .put("hwui", hwui.json())
                .put("hwuiScenes", JSONObject().apply { hwuiScenes.forEach { (key, value) -> put(key, value.json()) } })
                .put("latest100SlowHwuiFrames", slowHwuiFrames)
                .put("screenCommits", JSONArray(screenCommits.map { count ->
                    JSONObject().put("windowId", count.windowId).put("screen", count.screen)
                        .put("navigationReady", count.navigationReady).put("commits", count.commits)
                }))
                .put("latest100DataEvents", JSONArray(dataEvents.map { event ->
                    JSONObject().put("offsetMs", (event.timeNs - startedNanoTime) / 1_000_000.0)
                        .put("sourceScreen", event.screen).put("action", event.action)
                        .put("windowIdAtEvent", event.windowId).put("pageAtEvent", event.page)
                        .apply {
                            event.videoClickNs?.let { click ->
                                put("clickOffsetNs", click - startedNanoTime)
                                put("sinceClickMs", (event.timeNs - click) / 1_000_000.0)
                            }
                        }
                }))
                .put("latest100NavigationWork", JSONArray(navigationWork.map { work ->
                    JSONObject().put("stage", work.token.stage).put("windowIdAtStart", work.token.windowId)
                        .put("pageAtStart", work.token.page)
                        .put("isMainThread", work.token.isMainThread)
                        .put("offsetMs", (work.token.startedNs - startedNanoTime) / 1_000_000.0)
                        .put("durationMs", work.durationNs / 1_000_000.0)
                }))
                .put("latest40MainThreadStalls", JSONArray(mainThreadStalls.map { it.toJson() }))
                .put("pages", JSONObject().apply { pages.forEach { (key, value) -> put(key, value.json()) } })
                .put("samples", samples).put("markers", markers)
                .put("latest100SlowUiFrames", slowFrames)
            val analysisObj = report.getJSONObject("analysis")
            analysisObj.put("developerDiagnostics", buildDeveloperDiagnostics(report))
            savedPerformanceSummary(report)?.let { analysisObj.put("summaryText", it) }
            report
        }
        encode
    }

    private fun JSONArray.copyEntries() = JSONArray().also { copy ->
        for (index in 0 until length()) copy.put(get(index))
    }

    // 写入串行化，结束操作与周期检查点不会交错覆盖；磁盘操作始终在 IO 线程。
    private val fileMutex = kotlinx.coroutines.sync.Mutex()
    suspend fun checkpoint(context: Context) {
        fileMutex.lock()
        try {
            withContext(Dispatchers.IO) {
                val report = snapshot()?.invoke() ?: return@withContext
                PerformanceHistoryStore(reportFile(context).parentFile!!).writeCheckpoint(report)
            }
        } finally {
            fileMutex.unlock()
        }
    }

    fun reportFile(context: Context) = File(context.filesDir, "performance/latest.json")

    suspend fun readHistory(context: Context): List<PerformanceHistoryEntry> = withContext(Dispatchers.IO) {
        fileMutex.lock()
        try {
            PerformanceHistoryStore(reportFile(context).parentFile!!).read()
        } finally {
            fileMutex.unlock()
        }
    }

    /** 读取已保存报告，不重新采样、不修改检查点；旧版无摘要时显式返回未知。 */
    suspend fun readPreview(context: Context, historyId: String? = null): PerformanceReportPreview = withContext(Dispatchers.IO) {
        fileMutex.lock()
        try {
            val store = PerformanceHistoryStore(reportFile(context).parentFile!!)
            val report = store.readRaw(historyId)
                ?: throw IllegalStateException(localizedString(R.string.w17_perf_no_report_finish, "暂无性能报告，请先完成一次采集"))
            buildPerformanceReportPreview(report)
        } finally {
            fileMutex.unlock()
        }
    }

    /** 将用户选择的问题标签与补充说明写入报告本体，便于导出给开发者直接定位现象。 */
    suspend fun updateUserFeedback(
        context: Context,
        feedback: PerformanceUserFeedback,
        historyId: String? = null,
    ): PerformanceReportPreview = withContext(Dispatchers.IO) {
        fileMutex.lock()
        try {
            val store = PerformanceHistoryStore(reportFile(context).parentFile!!)
            val report = store.readRaw(historyId)
                ?: throw IllegalStateException(localizedString(R.string.w17_perf_no_report_finish, "暂无性能报告，请先完成一次采集"))
            val normalized = feedback.normalized()
            if (normalized.isEmpty) report.remove("userFeedback")
            else report.put("userFeedback", normalized.toJson())
            if (report.has("analysis")) {
                val analysis = report.getJSONObject("analysis")
                analysis.put("developerDiagnostics", buildDeveloperDiagnostics(report))
                savedPerformanceSummary(report)?.let { analysis.put("summaryText", it) }
            }
            store.writeUpdatedReport(report, historyId)
            buildPerformanceReportPreview(report)
        } finally {
            fileMutex.unlock()
        }
    }

    suspend fun exportBundle(context: Context, historyId: String? = null): PerformanceExportBundle = withContext(Dispatchers.IO) {
        fileMutex.lock()
        try {
            val store = PerformanceHistoryStore(reportFile(context).parentFile!!)
            val report = store.readRaw(historyId)
                ?: throw IllegalStateException(localizedString(R.string.w17_perf_no_report_start, "暂无性能报告，请先开始采集"))
            if (report.has("analysis")) {
                val analysis = report.getJSONObject("analysis")
                // 历史报告保留采样时的算法与口径，仅更新派生诊断与可读摘要。
                analysis.put("developerDiagnostics", buildDeveloperDiagnostics(report))
                savedPerformanceSummary(report)?.let { analysis.put("summaryText", it) }
            }
            val directory = File(context.cacheDir, "logs").apply { mkdirs() }
            val fileName = buildPerformanceExportFileName(report)
            val destination = File(directory, fileName)
            destination.writeText(report.toString(2))
            directory.listFiles { file ->
                file.isFile && file.name.startsWith("bilipai-perf-") && file.name.endsWith(".json") && file != destination
            }?.sortedByDescending { it.lastModified() }?.drop(4)?.forEach { it.delete() }
            val version = report.optJSONObject("environment")?.optString("version", "").orEmpty()
            val subject = if (version.isNotBlank()) "BiliPai v$version 性能排查报告"
            else localizedString(R.string.w16b_perf_share_subj, "BiliPai 性能问题反馈")
            PerformanceExportBundle(
                file = destination,
                fileName = fileName,
                subject = subject,
                shareText = buildDeveloperShareText(report),
                preview = buildPerformanceReportPreview(report),
            )
        } finally {
            fileMutex.unlock()
        }
    }

    suspend fun export(context: Context, historyId: String? = null): File = exportBundle(context, historyId).file
}

private data class GcRuntimeStats(
    val gcCount: Long?,
    val gcTimeMs: Long?,
    val blockingGcCount: Long?,
    val blockingGcTimeMs: Long?,
    val bytesAllocated: Long?,
)

private fun readGcRuntimeStats(): GcRuntimeStats = GcRuntimeStats(
    gcCount = Debug.getRuntimeStat("art.gc.gc-count")?.toLongOrNull(),
    gcTimeMs = Debug.getRuntimeStat("art.gc.gc-time")?.toLongOrNull(),
    blockingGcCount = Debug.getRuntimeStat("art.gc.blocking-gc-count")?.toLongOrNull(),
    blockingGcTimeMs = Debug.getRuntimeStat("art.gc.blocking-gc-time")?.toLongOrNull(),
    bytesAllocated = Debug.getRuntimeStat("art.gc.bytes-allocated")?.toLongOrNull(),
)

private fun gcDelta(before: Long?, after: Long?): Long? =
    if (before != null && after != null) (after - before).coerceAtLeast(0L) else null

private suspend fun buildPerformanceCaptureEnvironment(context: Context): JSONObject {
    val settings = com.android.purebilibili.core.store.SettingsManager
    val androidNativeLiquidGlass = settings.getAndroidNativeLiquidGlassEnabled(context).first()
    val legacyLiquidGlass = settings.getLiquidGlassEnabled(context).first()
    val headerBlur = settings.getHeaderBlurEnabled(context).first()
    val progressiveTopBlur = settings.getProgressiveTopBlurEnabled(context).first()
    val bottomBarBlur = settings.getBottomBarBlurEnabled(context).first()
    val blurIntensity = settings.getBlurIntensity(context).first().name
    val cardAnimation = settings.getCardAnimationEnabled(context).first()
    val cardTransition = settings.getCardTransitionEnabled(context).first()
    val cardTransitionMethod = settings.getCardTransitionMethod(context).first().name
    val runtimeVisualGuardEnabled = settings.getRuntimeVisualGuardEnabled(context).first()
    val visualGuardDecision = AppRuntimeVisualGuardTracker.decision.value
    val activityManager = context.getSystemService(ActivityManager::class.java)
    val memInfo = ActivityManager.MemoryInfo().also { activityManager?.getMemoryInfo(it) }
    val displayMetrics = context.resources.displayMetrics
    val animatorScale = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f).toDouble()
    }.getOrDefault(1.0)
    val socModel = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE
    return JSONObject()
        .put("version", BuildConfig.VERSION_NAME)
        .put("versionCode", BuildConfig.VERSION_CODE)
        .put("buildType", BuildConfig.BUILD_TYPE)
        .put("debug", BuildConfig.DEBUG)
        .put("manufacturer", Build.MANUFACTURER)
        .put("model", Build.MODEL)
        .put("socModel", socModel)
        .put("abi", Build.SUPPORTED_ABIS.firstOrNull().orEmpty())
        .put("sdk", Build.VERSION.SDK_INT)
        .put("android", Build.VERSION.RELEASE)
        .put("processors", Runtime.getRuntime().availableProcessors())
        .put("totalRamMb", if (memInfo.totalMem > 0L) memInfo.totalMem / (1024L * 1024L) else JSONObject.NULL)
        .put("lowRamDevice", activityManager?.isLowRamDevice ?: false)
        .put("screenWidthPx", displayMetrics.widthPixels)
        .put("screenHeightPx", displayMetrics.heightPixels)
        .put("densityDpi", displayMetrics.densityDpi)
        .put("smallestScreenWidthDp", context.resources.configuration.smallestScreenWidthDp)
        .put("animatorDurationScale", animatorScale)
        .put("uiStyle", settings.getUiStyle(context).first().name)
        .put(
            "liquidGlass",
            resolvePerformanceCaptureLiquidGlassEnabled(
                androidNativeLiquidGlassEnabled = androidNativeLiquidGlass,
                legacyLiquidGlassEnabled = legacyLiquidGlass,
            ),
        )
        .put("androidNativeLiquidGlass", androidNativeLiquidGlass)
        .put(
            "visualConfig",
            JSONObject()
                .put("headerBlur", headerBlur)
                .put("progressiveTopBlur", progressiveTopBlur)
                .put("bottomBarBlur", bottomBarBlur)
                .put("blurIntensity", blurIntensity)
                .put("cardAnimation", cardAnimation)
                .put("cardTransition", cardTransition)
                .put("cardTransitionMethod", cardTransitionMethod)
                .put("runtimeVisualGuardEnabled", runtimeVisualGuardEnabled)
                .put("runtimeVisualGuardDowngraded", visualGuardDecision.downgraded)
                .put("runtimeVisualGuardLowBlurForced", visualGuardDecision.forceLowBlurBudget),
        )
}

internal fun resolvePerformanceCaptureLiquidGlassEnabled(
    androidNativeLiquidGlassEnabled: Boolean,
    legacyLiquidGlassEnabled: Boolean,
): Boolean = androidNativeLiquidGlassEnabled || legacyLiquidGlassEnabled
