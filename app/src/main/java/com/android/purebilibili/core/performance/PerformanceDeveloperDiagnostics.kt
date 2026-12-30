package com.android.purebilibili.core.performance

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal data class PerformanceHwuiBottleneck(
    val stage: String,
    val label: String,
    val availableFrames: Long,
    val p95MsUpperBound: Int?,
    val p99MsUpperBound: Int?,
    val maxMs: Double,
)

internal data class PerformanceStallHotspot(
    val stackSignature: String,
    val page: String,
    val count: Int,
    val maxDurationMs: Double,
    val avgDurationMs: Double,
    val threadStates: List<String>,
    val sampleFrames: List<String>,
)

internal data class PerformanceGcMemorySummary(
    val sampleCount: Int,
    val totalBlockingGcCount: Long?,
    val totalBlockingGcTimeMs: Long?,
    val totalGcCount: Long?,
    val totalGcTimeMs: Long?,
    val peakPssMb: Double?,
    val peakJavaHeapMb: Double?,
    val peakNativeHeapMb: Double?,
    val peakGraphicsMemoryMb: Double?,
    val peakAllocRateMbPerSec: Double?,
    val maxThermalStatus: Int?,
    val powerSaveObserved: Boolean,
    val visualGuardDowngradedSamples: Int,
)

internal data class PerformanceNavigationWorkHotspot(
    val stage: String,
    val count: Int,
    val mainThreadCount: Int,
    val maxDurationMs: Double,
    val avgDurationMs: Double,
)

internal data class PerformanceIdleAnomaly(
    val windowId: Int,
    val page: String,
    val idleFrames: Long,
    val idleSharePercent: Double,
    val idleJankyFrames: Long,
    val idleLongFrames100Ms: Long,
)

internal data class PerformanceMarkerCorrelation(
    val markerIndex: Int,
    val markerOffsetMs: Double,
    val reviewFromOffsetMs: Double,
    val slowUiFramesCount: Int,
    val maxSlowUiMs: Double?,
    val slowUiPages: List<String>,
    val slowHwuiFramesCount: Int,
    val maxSlowHwuiTotalMs: Double?,
    val dominantSlowHwuiStage: String?,
    val mainThreadStallsCount: Int,
    val maxStallMs: Double?,
    val topStallSignatures: List<String>,
    val navigationsCount: Int,
    val worstNavigationLabel: String?,
    val slowNavigationWorkLabel: String?,
)

private val HWUI_STAGE_LABELS = linkedMapOf(
    "unknownDelay" to "帧前主线程调度延迟",
    "input" to "输入事件处理",
    "animation" to "动画回调",
    "layoutMeasure" to "布局与测量",
    "draw" to "绘制命令记录",
    "sync" to "渲染树/位图同步",
    "commandIssue" to "GPU 命令提交",
    "swapBuffers" to "缓冲交换背压",
    "gpu" to "GPU 执行",
)

internal fun hwuiStageLabel(stage: String): String = HWUI_STAGE_LABELS[stage] ?: stage

internal fun thermalStatusLabel(status: Int): String = when (status) {
    0 -> "NONE"
    1 -> "LIGHT"
    2 -> "MODERATE"
    3 -> "SEVERE"
    4 -> "CRITICAL"
    5 -> "EMERGENCY"
    6 -> "SHUTDOWN"
    else -> "STATUS_$status"
}

/**
 * 从单份性能报告（兼容 schema 4/5/6）提取面向开发者的结构化诊断信息：
 * HWUI 阶段瓶颈、主线程卡顿聚合堆栈、GC/内存/温控压力、导航同步工作热点、静止页高绘制异常，以及人工标记 30 秒回看关联证据。
 * 只陈述报告中实际观测到的信号，不臆测未采集的根因。
 */
internal fun buildDeveloperDiagnostics(report: JSONObject): JSONObject {
    val hwuiBottlenecks = extractHwuiBottlenecks(report)
    val stallHotspots = extractMainThreadStallHotspots(report)
    val gcMemory = extractGcAndMemorySummary(report)
    val navWorkHotspots = extractNavigationWorkHotspots(report)
    val idleAnomalies = extractIdleFrameAnomalies(report)
    val markerCorrelations = extractMarkerCorrelations(report)

    val totalFrames = report.optJSONObject("frames")
    val hasLongFrames = (totalFrames?.optLong("longFrames100Ms", 0L) ?: 0L) > 0L
    val flags = JSONObject()
        .put("hasLongFrames100Ms", hasLongFrames)
        .put("hasMainThreadStalls", stallHotspots.isNotEmpty())
        .put("hasBlockingGc", (gcMemory.totalBlockingGcCount ?: 0L) > 0L)
        .put("hasThermalThrottling", (gcMemory.maxThermalStatus ?: 0) >= 2)
        .put("hasPowerSave", gcMemory.powerSaveObserved)
        .put("hasVisualGuardDowngrade", gcMemory.visualGuardDowngradedSamples > 0)
        .put("hasIdleHighFrames", idleAnomalies.isNotEmpty())
        .put("dominantHwuiStage", hwuiBottlenecks.firstOrNull()?.stage ?: JSONObject.NULL)

    return JSONObject()
        .put("triageFlags", flags)
        .put("hwuiBottlenecks", JSONArray(hwuiBottlenecks.map { it.toJson() }))
        .put("mainThreadStallHotspots", JSONArray(stallHotspots.map { it.toJson() }))
        .put("gcAndMemory", gcMemory.toJson())
        .put("navigationWorkHotspots", JSONArray(navWorkHotspots.map { it.toJson() }))
        .put("idleFrameAnomalies", JSONArray(idleAnomalies.map { it.toJson() }))
        .put("markerCorrelations", JSONArray(markerCorrelations.map { it.toJson() }))
}

internal fun extractHwuiBottlenecks(report: JSONObject): List<PerformanceHwuiBottleneck> {
    val stages = report.optJSONObject("hwui")?.optJSONObject("stages") ?: return emptyList()
    return HWUI_STAGE_LABELS.keys.mapNotNull { stageName ->
        val obj = stages.optJSONObject(stageName) ?: return@mapNotNull null
        val availableFrames = obj.optLong("availableFrames", 0L)
        if (availableFrames <= 0L) return@mapNotNull null
        val p95 = if (obj.isNull("p95MsUpperBound")) null else obj.optInt("p95MsUpperBound")
        val p99 = if (obj.isNull("p99MsUpperBound")) null else obj.optInt("p99MsUpperBound")
        val maxMs = obj.optDouble("maxMs", Double.NaN).takeUnless { it.isNaN() } ?: 0.0
        PerformanceHwuiBottleneck(
            stage = stageName,
            label = hwuiStageLabel(stageName),
            availableFrames = availableFrames,
            p95MsUpperBound = p95,
            p99MsUpperBound = p99,
            maxMs = maxMs,
        )
    }.sortedWith(
        compareByDescending<PerformanceHwuiBottleneck> { it.p95MsUpperBound ?: -1 }
            .thenByDescending { it.maxMs }
            .thenBy { it.stage }
    ).take(5)
}

internal fun extractMainThreadStallHotspots(report: JSONObject): List<PerformanceStallHotspot> {
    val stalls = report.optJSONArray("latest40MainThreadStalls") ?: return emptyList()
    if (stalls.length() == 0) return emptyList()
    data class RawStall(
        val signature: String,
        val page: String,
        val durationMs: Double,
        val threadState: String,
        val frames: List<String>,
    )
    val parsed = (0 until stalls.length()).mapNotNull { idx ->
        val item = stalls.optJSONObject(idx) ?: return@mapNotNull null
        val sig = item.optString("stackSignature", "").ifBlank { "unknown" }
        val page = item.optString("page", "unknown")
        val duration = item.optDouble("durationMs", 0.0)
        val state = item.optString("threadState", "UNKNOWN")
        val stackArr = item.optJSONArray("stackFrames")
        val frames = if (stackArr == null) emptyList() else (0 until stackArr.length()).mapNotNull {
            stackArr.optString(it).takeIf(String::isNotBlank)
        }
        RawStall(sig, page, duration, state, frames)
    }
    return parsed.groupBy { it.signature to it.page }
        .map { (key, list) ->
            val worst = list.maxBy { it.durationMs }
            PerformanceStallHotspot(
                stackSignature = key.first,
                page = key.second,
                count = list.size,
                maxDurationMs = worst.durationMs,
                avgDurationMs = list.sumOf { it.durationMs } / list.size,
                threadStates = list.map { it.threadState }.distinct().sorted(),
                sampleFrames = worst.frames.take(8),
            )
        }
        .sortedWith(
            compareByDescending<PerformanceStallHotspot> { it.maxDurationMs }
                .thenByDescending { it.count }
                .thenBy { it.stackSignature }
        )
        .take(8)
}

internal fun extractGcAndMemorySummary(report: JSONObject): PerformanceGcMemorySummary {
    val samples = report.optJSONArray("samples") ?: return PerformanceGcMemorySummary(
        sampleCount = 0,
        totalBlockingGcCount = null,
        totalBlockingGcTimeMs = null,
        totalGcCount = null,
        totalGcTimeMs = null,
        peakPssMb = null,
        peakJavaHeapMb = null,
        peakNativeHeapMb = null,
        peakGraphicsMemoryMb = null,
        peakAllocRateMbPerSec = null,
        maxThermalStatus = null,
        powerSaveObserved = false,
        visualGuardDowngradedSamples = 0,
    )
    var blockingGcCount = 0L
    var blockingGcTimeMs = 0L
    var hasBlockingGcData = false
    var gcCount = 0L
    var gcTimeMs = 0L
    var hasGcData = false
    var peakPssKb: Long? = null
    var peakJavaBytes: Long? = null
    var peakNativeBytes: Long? = null
    var peakGraphicsKb: Long? = null
    var peakAllocRate: Double? = null
    var maxThermal: Int? = null
    var powerSave = false
    var downgradedSamples = 0

    for (index in 0 until samples.length()) {
        val sample = samples.optJSONObject(index) ?: continue
        if (sample.has("blockingGcCountDelta") && !sample.isNull("blockingGcCountDelta")) {
            hasBlockingGcData = true
            blockingGcCount += sample.optLong("blockingGcCountDelta", 0L).coerceAtLeast(0L)
            blockingGcTimeMs += sample.optLong("blockingGcTimeMsDelta", 0L).coerceAtLeast(0L)
        }
        if (sample.has("gcCountDelta") && !sample.isNull("gcCountDelta")) {
            hasGcData = true
            gcCount += sample.optLong("gcCountDelta", 0L).coerceAtLeast(0L)
            gcTimeMs += sample.optLong("gcTimeMsDelta", 0L).coerceAtLeast(0L)
        }
        if (sample.has("pssKb") && !sample.isNull("pssKb")) {
            val v = sample.optLong("pssKb", 0L)
            peakPssKb = maxOf(peakPssKb ?: v, v)
        }
        if (sample.has("javaHeapUsedBytes") && !sample.isNull("javaHeapUsedBytes")) {
            val v = sample.optLong("javaHeapUsedBytes", 0L)
            peakJavaBytes = maxOf(peakJavaBytes ?: v, v)
        }
        if (sample.has("nativeHeapAllocatedBytes") && !sample.isNull("nativeHeapAllocatedBytes")) {
            val v = sample.optLong("nativeHeapAllocatedBytes", 0L)
            peakNativeBytes = maxOf(peakNativeBytes ?: v, v)
        }
        if (sample.has("graphicsMemoryKb") && !sample.isNull("graphicsMemoryKb")) {
            val v = sample.optLong("graphicsMemoryKb", 0L)
            peakGraphicsKb = maxOf(peakGraphicsKb ?: v, v)
        }
        if (sample.has("bytesAllocatedDelta") && !sample.isNull("bytesAllocatedDelta")) {
            val bytes = sample.optLong("bytesAllocatedDelta", 0L).coerceAtLeast(0L)
            val intervalMs = sample.optLong("sampleIntervalMs", 0L)
            if (intervalMs > 0L) {
                val mbPerSec = (bytes / (1024.0 * 1024.0)) / (intervalMs / 1000.0)
                peakAllocRate = maxOf(peakAllocRate ?: mbPerSec, mbPerSec)
            }
        }
        if (sample.has("thermalStatus") && !sample.isNull("thermalStatus")) {
            val v = sample.optInt("thermalStatus", 0)
            maxThermal = maxOf(maxThermal ?: v, v)
        }
        if (sample.optBoolean("powerSave", false)) powerSave = true
        if (sample.optBoolean("visualGuardDowngraded", false)) downgradedSamples++
    }

    return PerformanceGcMemorySummary(
        sampleCount = samples.length(),
        totalBlockingGcCount = if (hasBlockingGcData) blockingGcCount else null,
        totalBlockingGcTimeMs = if (hasBlockingGcData) blockingGcTimeMs else null,
        totalGcCount = if (hasGcData) gcCount else null,
        totalGcTimeMs = if (hasGcData) gcTimeMs else null,
        peakPssMb = peakPssKb?.let { it / 1024.0 },
        peakJavaHeapMb = peakJavaBytes?.let { it / (1024.0 * 1024.0) },
        peakNativeHeapMb = peakNativeBytes?.let { it / (1024.0 * 1024.0) },
        peakGraphicsMemoryMb = peakGraphicsKb?.let { it / 1024.0 },
        peakAllocRateMbPerSec = peakAllocRate,
        maxThermalStatus = maxThermal,
        powerSaveObserved = powerSave,
        visualGuardDowngradedSamples = downgradedSamples,
    )
}

internal fun extractNavigationWorkHotspots(report: JSONObject): List<PerformanceNavigationWorkHotspot> {
    val works = report.optJSONArray("latest100NavigationWork") ?: return emptyList()
    if (works.length() == 0) return emptyList()
    data class RawWork(val stage: String, val durationMs: Double, val mainThread: Boolean)
    val parsed = (0 until works.length()).mapNotNull { idx ->
        val item = works.optJSONObject(idx) ?: return@mapNotNull null
        val stage = item.optString("stage", "").ifBlank { return@mapNotNull null }
        val duration = item.optDouble("durationMs", 0.0)
        val mainThread = item.optBoolean("isMainThread", false)
        RawWork(stage, duration, mainThread)
    }
    return parsed.groupBy { it.stage }
        .map { (stage, list) ->
            PerformanceNavigationWorkHotspot(
                stage = stage,
                count = list.size,
                mainThreadCount = list.count { it.mainThread },
                maxDurationMs = list.maxOf { it.durationMs },
                avgDurationMs = list.sumOf { it.durationMs } / list.size,
            )
        }
        .sortedWith(
            compareByDescending<PerformanceNavigationWorkHotspot> { it.maxDurationMs }
                .thenByDescending { it.count }
                .thenBy { it.stage }
        )
        .take(8)
}

internal fun extractIdleFrameAnomalies(report: JSONObject): List<PerformanceIdleAnomaly> {
    val scenes = report.optJSONObject("scenes") ?: return emptyList()
    val pageTotals = mutableMapOf<Pair<Int, String>, Long>()
    val idleEntries = mutableListOf<Triple<Int, String, JSONObject>>()
    val keys = scenes.keys()
    while (keys.hasNext()) {
        val key = keys.next()
        if (key == "other") continue
        val parts = key.split('/')
        if (parts.size != 3) continue
        val windowId = parts[0].toIntOrNull() ?: continue
        val page = parts[1]
        val interaction = parts[2]
        val obj = scenes.optJSONObject(key) ?: continue
        val frames = obj.optLong("frames", 0L)
        pageTotals[windowId to page] = (pageTotals[windowId to page] ?: 0L) + frames
        if (interaction == "idle") idleEntries += Triple(windowId, page, obj)
    }
    return idleEntries.mapNotNull { (windowId, page, obj) ->
        val idleFrames = obj.optLong("frames", 0L)
        val total = pageTotals[windowId to page] ?: idleFrames
        if (total <= 0L) return@mapNotNull null
        val janky = obj.optLong("jankyFrames", 0L)
        val long100 = obj.optLong("longFrames100Ms", 0L)
        val share = idleFrames * 100.0 / total
        // 视频播放页停留时常伴随进度/弹幕刷新，但仍有长帧/卡顿时也保留；普通页静止大量提交更值得关注。
        val suspicious = (idleFrames >= 120L && share >= 45.0) || long100 > 0L || janky >= 10L
        if (!suspicious) return@mapNotNull null
        PerformanceIdleAnomaly(windowId, page, idleFrames, share, janky, long100)
    }.sortedWith(
        compareByDescending<PerformanceIdleAnomaly> { it.idleLongFrames100Ms }
            .thenByDescending { it.idleJankyFrames }
            .thenByDescending { it.idleFrames }
    ).take(5)
}

internal fun extractMarkerCorrelations(report: JSONObject): List<PerformanceMarkerCorrelation> {
    val markers = report.optJSONArray("markers")
        ?: report.optJSONObject("analysis")?.optJSONArray("markedWindows")
        ?: return emptyList()
    if (markers.length() == 0) return emptyList()
    val slowUi = report.optJSONArray("latest100SlowUiFrames")
    val slowHwui = report.optJSONArray("latest100SlowHwuiFrames")
    val stalls = report.optJSONArray("latest40MainThreadStalls")
    val navWorks = report.optJSONArray("latest100NavigationWork")
    val windows = report.optJSONArray("windows")

    return (0 until markers.length()).mapNotNull { idx ->
        val marker = markers.optJSONObject(idx) ?: return@mapNotNull null
        val offsetMs = when {
            marker.has("offsetMs") -> marker.optDouble("offsetMs", Double.NaN)
            marker.has("markerOffsetMs") -> marker.optDouble("markerOffsetMs", Double.NaN)
            else -> Double.NaN
        }
        if (offsetMs.isNaN()) return@mapNotNull null
        val fromMs = marker.optDouble("reviewFromOffsetMs", (offsetMs - 30_000.0).coerceAtLeast(0.0))

        var slowUiCount = 0
        var maxSlowUi: Double? = null
        val slowUiPages = linkedSetOf<String>()
        if (slowUi != null) {
            for (i in 0 until slowUi.length()) {
                val item = slowUi.optJSONObject(i) ?: continue
                val t = item.optDouble("offsetMs", -1.0)
                if (t in fromMs..offsetMs) {
                    slowUiCount++
                    val d = item.optDouble("uiDurationMs", 0.0)
                    maxSlowUi = maxOf(maxSlowUi ?: d, d)
                    item.optString("page", "").takeIf(String::isNotBlank)?.let(slowUiPages::add)
                }
            }
        }

        var slowHwuiCount = 0
        var maxSlowHwui: Double? = null
        val stageMaxes = mutableMapOf<String, Double>()
        if (slowHwui != null) {
            for (i in 0 until slowHwui.length()) {
                val item = slowHwui.optJSONObject(i) ?: continue
                val t = item.optDouble("offsetMs", -1.0)
                if (t in fromMs..offsetMs) {
                    slowHwuiCount++
                    val stages = item.optJSONObject("stagesMs") ?: continue
                    val total = stages.optDouble("total", Double.NaN)
                    if (!total.isNaN()) maxSlowHwui = maxOf(maxSlowHwui ?: total, total)
                    for (stageName in HWUI_STAGE_LABELS.keys) {
                        val value = stages.optDouble(stageName, Double.NaN)
                        if (!value.isNaN()) {
                            stageMaxes[stageName] = maxOf(stageMaxes[stageName] ?: value, value)
                        }
                    }
                }
            }
        }
        val dominantStage = stageMaxes.maxByOrNull { it.value }?.key

        var stallCount = 0
        var maxStall: Double? = null
        val stallSigs = linkedSetOf<String>()
        if (stalls != null) {
            for (i in 0 until stalls.length()) {
                val item = stalls.optJSONObject(i) ?: continue
                val t = item.optDouble("offsetMs", -1.0)
                if (t in fromMs..offsetMs) {
                    stallCount++
                    val d = item.optDouble("durationMs", 0.0)
                    maxStall = maxOf(maxStall ?: d, d)
                    item.optString("stackSignature", "").takeIf(String::isNotBlank)?.let(stallSigs::add)
                }
            }
        }

        var navCount = 0
        var worstNavScore = -1.0
        var worstNavLabel: String? = null
        if (windows != null) {
            for (w in 0 until windows.length()) {
                val navs = windows.optJSONObject(w)?.optJSONArray("navigation") ?: continue
                for (i in 0 until navs.length()) {
                    val nav = navs.optJSONObject(i) ?: continue
                    val start = nav.optDouble("startedOffsetMs", -1.0)
                    val end = if (nav.isNull("endedOffsetMs")) start else nav.optDouble("endedOffsetMs", start)
                    if (start <= offsetMs && end >= fromMs) {
                        navCount++
                        val ui = nav.optJSONObject("ui")
                        val maxUi = if (ui == null || ui.isNull("maxUiMs")) 0.0 else ui.optDouble("maxUiMs", 0.0)
                        val longFrames = ui?.optLong("longFrames100Ms", 0L) ?: 0L
                        val score = longFrames * 10_000.0 + maxUi
                        if (score > worstNavScore) {
                            worstNavScore = score
                            val fromP = performancePageLabel(nav.optString("fromPage", "unknown"))
                            val toP = performancePageLabel(nav.optString("toPage", "unknown"))
                            worstNavLabel = "$fromP → $toP（最长 ${fmt1(maxUi)}ms，长帧 $longFrames）"
                        }
                    }
                }
            }
        }

        var worstWorkDuration = -1.0
        var worstWorkLabel: String? = null
        if (navWorks != null) {
            for (i in 0 until navWorks.length()) {
                val work = navWorks.optJSONObject(i) ?: continue
                val t = work.optDouble("offsetMs", -1.0)
                val d = work.optDouble("durationMs", 0.0)
                if (t in fromMs..offsetMs && d >= 16.0 && d > worstWorkDuration) {
                    worstWorkDuration = d
                    val stage = work.optString("stage", "unknown")
                    val mainTag = if (work.optBoolean("isMainThread", false)) "主线程" else "后台线程"
                    worstWorkLabel = "$stage ${fmt1(d)}ms（$mainTag）"
                }
            }
        }

        PerformanceMarkerCorrelation(
            markerIndex = idx,
            markerOffsetMs = offsetMs,
            reviewFromOffsetMs = fromMs,
            slowUiFramesCount = slowUiCount,
            maxSlowUiMs = maxSlowUi,
            slowUiPages = slowUiPages.take(4),
            slowHwuiFramesCount = slowHwuiCount,
            maxSlowHwuiTotalMs = maxSlowHwui,
            dominantSlowHwuiStage = dominantStage,
            mainThreadStallsCount = stallCount,
            maxStallMs = maxStall,
            topStallSignatures = stallSigs.take(3),
            navigationsCount = navCount,
            worstNavigationLabel = worstNavLabel,
            slowNavigationWorkLabel = worstWorkLabel,
        )
    }
}

internal fun formatDeveloperDiagnosticsSection(report: JSONObject): String = buildString {
    val feedback = parsePerformanceUserFeedback(report)
    val hwuiBottlenecks = extractHwuiBottlenecks(report)
    val stallHotspots = extractMainThreadStallHotspots(report)
    val gcMemory = extractGcAndMemorySummary(report)
    val navWorks = extractNavigationWorkHotspots(report)
    val idleAnomalies = extractIdleFrameAnomalies(report)
    val markerCorrelations = extractMarkerCorrelations(report)
    val env = report.optJSONObject("environment")

    val hasAnyExtra = !feedback.isEmpty ||
        hwuiBottlenecks.isNotEmpty() ||
        stallHotspots.isNotEmpty() ||
        gcMemory.sampleCount > 0 ||
        navWorks.isNotEmpty() ||
        idleAnomalies.isNotEmpty() ||
        env?.optJSONObject("visualConfig") != null

    if (!hasAnyExtra) return@buildString

    appendLine()
    appendLine("开发者排查速览")

    if (!feedback.isEmpty) {
        appendLine()
        appendLine("用户反馈")
        if (feedback.tags.isNotEmpty()) {
            appendLine("症状标签：${feedback.tags.joinToString("、") { PerformanceSymptomTag.labelForKey(it) }}")
        }
        if (feedback.note.isNotBlank()) {
            appendLine("补充说明：${feedback.note}")
        }
    }

    env?.let { environment ->
        val configParts = buildList {
            environment.optString("socModel", "").takeIf(String::isNotBlank)?.let { add("SoC $it") }
            val ram = environment.optLong("totalRamMb", -1L)
            if (ram > 0L) add("RAM ${ram}MB")
            if (environment.optBoolean("lowRamDevice", false)) add("低内存设备")
            val w = environment.optInt("screenWidthPx", 0)
            val h = environment.optInt("screenHeightPx", 0)
            val sw = environment.optInt("smallestScreenWidthDp", 0)
            if (w > 0 && h > 0) add("${w}×${h}（sw${sw}dp）")
            val uiStyle = environment.optString("uiStyle", "").takeIf(String::isNotBlank)
            val glass = if (environment.has("liquidGlass")) {
                if (environment.optBoolean("liquidGlass")) "液态玻璃开" else "液态玻璃关"
            } else null
            if (uiStyle != null || glass != null) add(listOfNotNull(uiStyle, glass).joinToString(" / "))
            environment.optJSONObject("visualConfig")?.let { vc ->
                val enabledFx = buildList {
                    if (vc.optBoolean("headerBlur", false)) add("顶栏模糊")
                    if (vc.optBoolean("progressiveTopBlur", false)) add("渐进顶栏模糊")
                    if (vc.optBoolean("bottomBarBlur", false)) add("底栏模糊")
                    if (vc.optBoolean("cardTransition", false)) {
                        add("卡片转场(${vc.optString("cardTransitionMethod", "")})")
                    }
                    if (vc.optBoolean("cardAnimation", false)) add("卡片进场动效")
                }
                if (enabledFx.isNotEmpty()) add("视觉特性：${enabledFx.joinToString("、")}")
                if (vc.optBoolean("runtimeVisualGuardDowngraded", false)) add("视觉守卫已降档")
            }
            val animScale = environment.optDouble("animatorDurationScale", Double.NaN)
            if (!animScale.isNaN() && animScale != 1.0) add("系统动画缩放 ${fmt1(animScale)}x")
        }
        if (configParts.isNotEmpty()) {
            appendLine()
            appendLine("运行配置：${configParts.joinToString(" · ")}")
        }
    }

    if (hwuiBottlenecks.isNotEmpty()) {
        appendLine()
        appendLine("HWUI 渲染阶段分布（按 P95 与峰值排序，阶段可能重叠）")
        hwuiBottlenecks.forEachIndexed { idx, item ->
            val p95Text = when (item.p95MsUpperBound) {
                null -> "未采集"
                501 -> ">500ms"
                else -> "≤${item.p95MsUpperBound}ms"
            }
            appendLine("${idx + 1}. ${item.stage}（${item.label}）：P95 $p95Text · 峰值 ${fmt1(item.maxMs)}ms（${item.availableFrames} 帧）")
        }
    }

    if (stallHotspots.isNotEmpty()) {
        appendLine()
        appendLine("主线程阻塞热点（≥${PERFORMANCE_STALL_THRESHOLD_MS}ms Watchdog 堆栈采样）")
        stallHotspots.forEachIndexed { idx, item ->
            appendLine(
                "${idx + 1}. ${item.stackSignature} · ${performancePageLabel(item.page)} · ${item.count} 次（峰值 ${fmt1(item.maxDurationMs)}ms，均值 ${fmt1(item.avgDurationMs)}ms，状态 ${item.threadStates.joinToString("/")}）"
            )
            item.sampleFrames.take(5).forEach { frame ->
                appendLine("   at $frame")
            }
        }
    }

    if (gcMemory.sampleCount > 0) {
        val parts = buildList {
            gcMemory.totalBlockingGcCount?.let { count ->
                add("阻塞 GC ${count} 次（${gcMemory.totalBlockingGcTimeMs ?: 0L}ms）")
            }
            gcMemory.totalGcCount?.let { count ->
                add("总 GC ${count} 次（${gcMemory.totalGcTimeMs ?: 0L}ms）")
            }
            gcMemory.peakPssMb?.let { add("峰值 PSS ${fmt1(it)}MB") }
            gcMemory.peakGraphicsMemoryMb?.let { add("峰值 Graphics ${fmt1(it)}MB") }
            gcMemory.peakAllocRateMbPerSec?.let { add("峰值分配速率 ${fmt1(it)}MB/s") }
            gcMemory.maxThermalStatus?.let { add("最高温控 ${thermalStatusLabel(it)}") }
            if (gcMemory.powerSaveObserved) add("检测到省电模式")
            if (gcMemory.visualGuardDowngradedSamples > 0) add("视觉守卫降档 ${gcMemory.visualGuardDowngradedSamples} 次采样")
        }
        if (parts.isNotEmpty()) {
            appendLine()
            appendLine("GC / 内存 / 温控：${parts.joinToString(" · ")}")
        }
    }

    if (navWorks.isNotEmpty()) {
        appendLine()
        appendLine("导航与播放器同步工作耗时（按峰值排序）")
        navWorks.forEachIndexed { idx, item ->
            appendLine("${idx + 1}. ${item.stage}：${item.count} 次（主线程 ${item.mainThreadCount} 次），峰值 ${fmt1(item.maxDurationMs)}ms，均值 ${fmt1(item.avgDurationMs)}ms")
        }
    }

    if (idleAnomalies.isNotEmpty()) {
        appendLine()
        appendLine("停留态高绘制信号（排查隐藏动画或持续重组）")
        idleAnomalies.forEachIndexed { idx, item ->
            appendLine("${idx + 1}. ${performancePageLabel(item.page)} · 窗口 ${item.windowId}：停留帧 ${item.idleFrames}（占该页 ${fmt1(item.idleSharePercent)}%），卡顿 ${item.idleJankyFrames}，≥100ms 长帧 ${item.idleLongFrames100Ms}")
        }
    }

    val meaningfulMarkers = markerCorrelations.filter {
        it.slowUiFramesCount > 0 || it.slowHwuiFramesCount > 0 || it.mainThreadStallsCount > 0 ||
            it.navigationsCount > 0 || it.slowNavigationWorkLabel != null
    }
    if (meaningfulMarkers.isNotEmpty()) {
        appendLine()
        appendLine("标记回看关联证据（标记前 30 秒窗口）")
        meaningfulMarkers.forEach { item ->
            val range = "${fmt1(item.reviewFromOffsetMs / 1000.0)}～${fmt1(item.markerOffsetMs / 1000.0)} 秒"
            appendLine("标记 #${item.markerIndex + 1}（$range）：")
            if (item.slowUiFramesCount > 0) {
                val pages = item.slowUiPages.joinToString("、", transform = ::performancePageLabel)
                appendLine("  慢 UI 帧 ${item.slowUiFramesCount} 个（峰值 ${fmt1(item.maxSlowUiMs ?: 0.0)}ms，涉及 $pages）")
            }
            if (item.slowHwuiFramesCount > 0) {
                val stageText = item.dominantSlowHwuiStage?.let { "，主瓶颈 $it（${hwuiStageLabel(it)}）" }.orEmpty()
                appendLine("  慢 HWUI 帧 ${item.slowHwuiFramesCount} 个（峰值 ${fmt1(item.maxSlowHwuiTotalMs ?: 0.0)}ms$stageText）")
            }
            if (item.mainThreadStallsCount > 0) {
                appendLine("  主线程卡顿 ${item.mainThreadStallsCount} 次（峰值 ${fmt1(item.maxStallMs ?: 0.0)}ms，热点 ${item.topStallSignatures.joinToString("、")}）")
            }
            item.worstNavigationLabel?.let { appendLine("  关键转场：$it") }
            item.slowNavigationWorkLabel?.let { appendLine("  慢同步工作：$it") }
        }
    }
}

internal fun buildPerformanceExportFileName(report: JSONObject): String {
    val rawVersion = report.optJSONObject("environment")?.optString("version", "unknown").orEmpty()
    val safeVersion = rawVersion.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "unknown" }
    val startedWallMs = report.optLong("startedWallMs", System.currentTimeMillis())
    val formatter = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).apply {
        timeZone = TimeZone.getDefault()
    }
    return "bilipai-perf-v$safeVersion-${formatter.format(Date(startedWallMs))}.json"
}

/** 生成随分享附件发送的开发者速览文本，让开发者在聊天/Issue 预览即可掌握关键上下文。 */
internal fun buildDeveloperShareText(report: JSONObject): String = buildString {
    val env = report.optJSONObject("environment")
    val version = env?.optString("version", "unknown").orEmpty().ifBlank { "unknown" }
    val buildType = env?.optString("buildType", "unknown").orEmpty().ifBlank { "unknown" }
    val device = listOfNotNull(
        env?.optString("manufacturer", "")?.takeIf(String::isNotBlank),
        env?.optString("model", "")?.takeIf(String::isNotBlank),
    ).joinToString(" ").ifBlank { "Unknown" }
    val sdk = env?.optInt("sdk", 0) ?: 0
    val uiStyle = env?.optString("uiStyle", "").orEmpty()
    val glass = if (env?.optBoolean("liquidGlass", false) == true) "液态玻璃开" else "液态玻璃关"
    val fgSec = report.optLong("foregroundMs", report.optLong("elapsedMs", 0L)) / 1000L
    val framesObj = report.optJSONObject("frames")
    val frames = framesObj?.optLong("frames", 0L) ?: 0L
    val janky = framesObj?.optLong("jankyFrames", 0L) ?: 0L
    val long100 = if (framesObj == null || framesObj.isNull("longFrames100Ms")) null else framesObj.optLong("longFrames100Ms", 0L)
    val p95 = if (framesObj == null || framesObj.isNull("p95UiMsUpperBound")) null else framesObj.optInt("p95UiMsUpperBound")
    val maxUi = if (framesObj == null || framesObj.isNull("maxUiMs")) null else framesObj.optDouble("maxUiMs")

    val feedback = parsePerformanceUserFeedback(report)
    val bottlenecks = extractHwuiBottlenecks(report)
    val stalls = extractMainThreadStallHotspots(report)
    val gcMem = extractGcAndMemorySummary(report)
    val topPage = report.optJSONObject("analysis")?.optJSONArray("pageRanking")?.optJSONObject(0)

    appendLine("【BiliPai 性能排查报告】")
    appendLine("版本：$version ($buildType) | 设备：$device (API $sdk) | $uiStyle / $glass")
    if (!feedback.isEmpty) {
        if (feedback.tags.isNotEmpty()) {
            appendLine("问题标签：${feedback.tags.joinToString("、") { PerformanceSymptomTag.labelForKey(it) }}")
        }
        if (feedback.note.isNotBlank()) {
            appendLine("用户说明：${feedback.note}")
        }
    }
    val jankPct = if (frames > 0L) "${fmt1(janky * 100.0 / frames)}%" else "—"
    val p95Text = when (p95) {
        null -> "未采集"
        501 -> ">500ms"
        else -> "≤${p95}ms"
    }
    val maxUiText = maxUi?.let { "${fmt1(it)}ms" } ?: "—"
    val longText = long100?.toString() ?: "未知"
    appendLine("采样：前台 ${fgSec}s | 总帧 $frames | 卡顿 $janky ($jankPct) | ≥100ms长帧 $longText | P95 $p95Text / 最长 $maxUiText")
    topPage?.let { page ->
        val label = performancePageLabel(page.optString("page", "unknown"))
        val ui = page.optJSONObject("ui")
        val pLong = ui?.optLong("longFrames100Ms", 0L) ?: 0L
        val pMax = ui?.optDouble("maxUiMs", 0.0) ?: 0.0
        appendLine("首要问题页：$label（≥100ms长帧 $pLong，最长 ${fmt1(pMax)}ms）")
    }
    bottlenecks.firstOrNull()?.let { topStage ->
        appendLine("主要 HWUI 阶段：${topStage.stage}（${topStage.label}，峰值 ${fmt1(topStage.maxMs)}ms）")
    }
    if (stalls.isNotEmpty()) {
        val totalStalls = stalls.sumOf { it.count }
        val topStall = stalls.first()
        appendLine("主线程阻塞：$totalStalls 次（最重 ${topStall.stackSignature} · ${fmt1(topStall.maxDurationMs)}ms）")
    }
    val extraAlerts = buildList {
        if ((gcMem.totalBlockingGcCount ?: 0L) > 0L) {
            add("阻塞GC ${gcMem.totalBlockingGcCount}次/${gcMem.totalBlockingGcTimeMs ?: 0L}ms")
        }
        if ((gcMem.maxThermalStatus ?: 0) >= 2) {
            add("温控 ${thermalStatusLabel(gcMem.maxThermalStatus!!)}")
        }
        if (gcMem.powerSaveObserved) add("省电模式")
        gcMem.peakPssMb?.let { add("峰值PSS ${fmt1(it)}MB") }
    }
    if (extraAlerts.isNotEmpty()) {
        appendLine("资源告警：${extraAlerts.joinToString(" | ")}")
    }
    append("完整结构化数据见附件 JSON。")
}

internal fun buildQuickDiagnosisHeadline(report: JSONObject): String {
    val framesObj = report.optJSONObject("frames")
    val frames = framesObj?.optLong("frames", 0L) ?: 0L
    val long100 = if (framesObj == null || framesObj.isNull("longFrames100Ms")) null else framesObj.optLong("longFrames100Ms", 0L)
    val stalls = report.optJSONArray("latest40MainThreadStalls")?.length() ?: 0
    val topPage = report.optJSONObject("analysis")?.optJSONArray("pageRanking")?.optJSONObject(0)
        ?.optString("page", "")?.takeIf(String::isNotBlank)?.let(::performancePageLabel)
    val topStage = extractHwuiBottlenecks(report).firstOrNull()?.stage
    val parts = buildList {
        add("$frames 帧")
        long100?.let { add("≥100ms 长帧 $it") }
        if (stalls > 0) add("主线程阻塞 $stalls 次")
        topPage?.let { add("热点页 $it") }
        topStage?.let { add("HWUI $it") }
    }
    return parts.joinToString(" · ")
}

private fun PerformanceHwuiBottleneck.toJson(): JSONObject = JSONObject()
    .put("stage", stage)
    .put("label", label)
    .put("availableFrames", availableFrames)
    .put("p95MsUpperBound", p95MsUpperBound ?: JSONObject.NULL)
    .put("p99MsUpperBound", p99MsUpperBound ?: JSONObject.NULL)
    .put("maxMs", maxMs)

private fun PerformanceStallHotspot.toJson(): JSONObject = JSONObject()
    .put("stackSignature", stackSignature)
    .put("page", page)
    .put("count", count)
    .put("maxDurationMs", maxDurationMs)
    .put("avgDurationMs", avgDurationMs)
    .put("threadStates", JSONArray(threadStates))
    .put("sampleFrames", JSONArray(sampleFrames))

private fun PerformanceGcMemorySummary.toJson(): JSONObject = JSONObject()
    .put("sampleCount", sampleCount)
    .put("totalBlockingGcCount", totalBlockingGcCount ?: JSONObject.NULL)
    .put("totalBlockingGcTimeMs", totalBlockingGcTimeMs ?: JSONObject.NULL)
    .put("totalGcCount", totalGcCount ?: JSONObject.NULL)
    .put("totalGcTimeMs", totalGcTimeMs ?: JSONObject.NULL)
    .put("peakPssMb", peakPssMb ?: JSONObject.NULL)
    .put("peakJavaHeapMb", peakJavaHeapMb ?: JSONObject.NULL)
    .put("peakNativeHeapMb", peakNativeHeapMb ?: JSONObject.NULL)
    .put("peakGraphicsMemoryMb", peakGraphicsMemoryMb ?: JSONObject.NULL)
    .put("peakAllocRateMbPerSec", peakAllocRateMbPerSec ?: JSONObject.NULL)
    .put("maxThermalStatus", maxThermalStatus ?: JSONObject.NULL)
    .put("powerSaveObserved", powerSaveObserved)
    .put("visualGuardDowngradedSamples", visualGuardDowngradedSamples)

private fun PerformanceNavigationWorkHotspot.toJson(): JSONObject = JSONObject()
    .put("stage", stage)
    .put("count", count)
    .put("mainThreadCount", mainThreadCount)
    .put("maxDurationMs", maxDurationMs)
    .put("avgDurationMs", avgDurationMs)

private fun PerformanceIdleAnomaly.toJson(): JSONObject = JSONObject()
    .put("windowId", windowId)
    .put("page", page)
    .put("idleFrames", idleFrames)
    .put("idleSharePercent", idleSharePercent)
    .put("idleJankyFrames", idleJankyFrames)
    .put("idleLongFrames100Ms", idleLongFrames100Ms)

private fun PerformanceMarkerCorrelation.toJson(): JSONObject = JSONObject()
    .put("markerIndex", markerIndex)
    .put("markerOffsetMs", markerOffsetMs)
    .put("reviewFromOffsetMs", reviewFromOffsetMs)
    .put("slowUiFramesCount", slowUiFramesCount)
    .put("maxSlowUiMs", maxSlowUiMs ?: JSONObject.NULL)
    .put("slowUiPages", JSONArray(slowUiPages))
    .put("slowHwuiFramesCount", slowHwuiFramesCount)
    .put("maxSlowHwuiTotalMs", maxSlowHwuiTotalMs ?: JSONObject.NULL)
    .put("dominantSlowHwuiStage", dominantSlowHwuiStage ?: JSONObject.NULL)
    .put("mainThreadStallsCount", mainThreadStallsCount)
    .put("maxStallMs", maxStallMs ?: JSONObject.NULL)
    .put("topStallSignatures", JSONArray(topStallSignatures))
    .put("navigationsCount", navigationsCount)
    .put("worstNavigationLabel", worstNavigationLabel ?: JSONObject.NULL)
    .put("slowNavigationWorkLabel", slowNavigationWorkLabel ?: JSONObject.NULL)

private fun fmt1(value: Double): String = String.format(Locale.ROOT, "%.1f", value)
