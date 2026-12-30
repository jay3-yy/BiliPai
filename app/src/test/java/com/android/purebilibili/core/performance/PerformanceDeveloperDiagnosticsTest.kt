package com.android.purebilibili.core.performance

import org.json.JSONArray
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PerformanceDeveloperDiagnosticsTest {
    @Test
    fun `stall stack summary prefers app frame and skips generic looper frames`() {
        val withApp = summarizeStallStack(
            arrayOf(
                StackTraceElement("android.os.BinderProxy", "transactNative", "BinderProxy.java", -2),
                StackTraceElement("androidx.compose.ui.layout.MeasureNode", "measure", "MeasureNode.kt", 88),
                StackTraceElement("com.android.purebilibili.feature.home.HomeScreenKt", "HomeFeedGrid", "HomeScreen.kt", 412),
                StackTraceElement("android.os.Looper", "loop", "Looper.java", 288),
            )
        )
        assertEquals("HomeScreenKt.HomeFeedGrid:412", withApp.topAppFrame)
        assertEquals("HomeScreenKt.HomeFeedGrid:412", withApp.stackSignature)
        assertEquals(4, withApp.frames.size)
        assertTrue(withApp.frames.first().contains("Native Method"))

        val frameworkOnly = summarizeStallStack(
            arrayOf(
                StackTraceElement("android.os.MessageQueue", "nativePollOnce", "MessageQueue.java", -2),
                StackTraceElement("android.os.Looper", "loopOnce", "Looper.java", 205),
                StackTraceElement("android.graphics.RenderNode", "endRecording", "RenderNode.java", 142),
            )
        )
        assertNull(frameworkOnly.topAppFrame)
        assertEquals("RenderNode.endRecording:142", frameworkOnly.stackSignature)
    }

    @Test
    fun `developer diagnostics correlates hwui stages, stalls, gc, and marker lookback window`() {
        val report = richSchema6Report()
        val diag = buildDeveloperDiagnostics(report)

        val flags = diag.getJSONObject("triageFlags")
        assertTrue(flags.getBoolean("hasLongFrames100Ms"))
        assertTrue(flags.getBoolean("hasMainThreadStalls"))
        assertTrue(flags.getBoolean("hasBlockingGc"))
        assertTrue(flags.getBoolean("hasThermalThrottling"))
        assertTrue(flags.getBoolean("hasPowerSave"))
        assertTrue(flags.getBoolean("hasVisualGuardDowngrade"))
        assertEquals("layoutMeasure", flags.getString("dominantHwuiStage"))

        val bottlenecks = diag.getJSONArray("hwuiBottlenecks")
        assertEquals("layoutMeasure", bottlenecks.getJSONObject(0).getString("stage"))
        assertEquals("gpu", bottlenecks.getJSONObject(1).getString("stage"))

        val stalls = diag.getJSONArray("mainThreadStallHotspots")
        assertEquals(1, stalls.length())
        assertEquals("HomeScreenKt.HomeFeedGrid:412", stalls.getJSONObject(0).getString("stackSignature"))
        assertEquals(2, stalls.getJSONObject(0).getInt("count"))
        assertEquals(240.0, stalls.getJSONObject(0).getDouble("maxDurationMs"), 0.01)

        val gcMem = diag.getJSONObject("gcAndMemory")
        assertEquals(3L, gcMem.getLong("totalBlockingGcCount"))
        assertEquals(145L, gcMem.getLong("totalBlockingGcTimeMs"))
        assertEquals(2, gcMem.getInt("maxThermalStatus"))
        assertEquals(1, gcMem.getInt("visualGuardDowngradedSamples"))
        assertTrue(gcMem.getDouble("peakGraphicsMemoryMb") > 90.0)

        val markers = diag.getJSONArray("markerCorrelations")
        assertEquals(1, markers.length())
        val m0 = markers.getJSONObject(0)
        // Only the events inside [20_000, 50_000] should be correlated; the event at 5_000 is excluded.
        assertEquals(1, m0.getInt("slowUiFramesCount"))
        assertEquals(1, m0.getInt("slowHwuiFramesCount"))
        assertEquals("layoutMeasure", m0.getString("dominantSlowHwuiStage"))
        assertEquals(2, m0.getInt("mainThreadStallsCount"))
        assertEquals(1, m0.getInt("navigationsCount"))
        assertTrue(m0.getString("slowNavigationWorkLabel").contains("player_view_create"))

        val summary = savedPerformanceSummary(report)!!
        assertTrue(summary.contains("开发者排查速览"))
        assertTrue(summary.contains("列表滚动卡顿"))
        assertTrue(summary.contains("刷首页推荐点进视频再返回时卡住"))
        assertTrue(summary.contains("HomeScreenKt.HomeFeedGrid:412"))
        assertTrue(summary.contains("阻塞 GC 3 次（145ms）"))
        assertTrue(summary.contains("标记 #1"))

        val shareText = buildDeveloperShareText(report)
        assertTrue(shareText.contains("BiliPai 性能排查报告"))
        assertTrue(shareText.contains("0.9.0"))
        assertTrue(shareText.contains("列表滚动卡顿"))
        assertTrue(shareText.contains("刷首页推荐点进视频再返回时卡住"))
        assertTrue(shareText.contains("layoutMeasure"))
        assertTrue(shareText.contains("HomeScreenKt.HomeFeedGrid:412"))
        assertTrue(shareText.contains("阻塞GC 3次/145ms"))
    }

    @Test
    fun `legacy schema 4 report stays compatible and does not fabricate missing gc metrics`() {
        val legacy = historyReportFixture(schema = 4)
        val diag = buildDeveloperDiagnostics(legacy)
        val gcMem = diag.getJSONObject("gcAndMemory")
        assertTrue(gcMem.isNull("totalBlockingGcCount"))
        assertTrue(gcMem.isNull("peakGraphicsMemoryMb"))
        assertFalse(diag.getJSONObject("triageFlags").getBoolean("hasMainThreadStalls"))
        assertFalse(diag.getJSONObject("triageFlags").getBoolean("hasBlockingGc"))
    }

    @Test
    fun `export filename sanitizes version and timer formats cleanly`() {
        val report = JSONObject()
            .put("startedWallMs", 1_767_100_000_000L)
            .put("environment", JSONObject().put("version", "7.0.1 beta/1"))
        val name = buildPerformanceExportFileName(report)
        assertTrue(name.startsWith("bilipai-perf-v7.0.1_beta_1-"))
        assertTrue(name.endsWith(".json"))
        assertFalse(name.contains('/'))
        assertFalse(name.contains(' '))

        assertEquals("00:00", formatElapsedTimer(0))
        assertEquals("01:05", formatElapsedTimer(65))
        assertEquals("15:00", formatElapsedTimer(900))
    }

    private fun richSchema6Report(): JSONObject {
        val ui = JSONObject()
            .put("frames", 500)
            .put("jankyFrames", 25)
            .put("longFrames100Ms", 3)
            .put("p95UiMsUpperBound", 28)
            .put("maxUiMs", 215.4)
        val hwui = JSONObject()
            .put("frames", 500)
            .put("deadlineAvailableFrames", 500)
            .put("missedDeadlineFrames", 18)
            .put(
                "stages",
                JSONObject()
                    .put("layoutMeasure", JSONObject().put("availableFrames", 500).put("p95MsUpperBound", 22).put("p99MsUpperBound", 40).put("maxMs", 155.0))
                    .put("gpu", JSONObject().put("availableFrames", 500).put("p95MsUpperBound", 14).put("p99MsUpperBound", 26).put("maxMs", 62.5))
                    .put("draw", JSONObject().put("availableFrames", 500).put("p95MsUpperBound", 6).put("p99MsUpperBound", 12).put("maxMs", 24.0))
                    .put("total", JSONObject().put("availableFrames", 500).put("p95MsUpperBound", 35).put("p99MsUpperBound", 90).put("maxMs", 220.0))
            )
        val navRecord = JSONObject()
            .put("id", 1)
            .put("fromPage", "home")
            .put("toPage", "video")
            .put("kind", "push")
            .put("outcome", "settled")
            .put("completeMotionBoundaries", true)
            .put("startedOffsetMs", 32_000.0)
            .put("endedOffsetMs", 32_500.0)
            .put("durationMs", 500.0)
            .put("ui", ui)
            .put("hwui", JSONObject().put("deadlineAvailableFrames", 20).put("missedDeadlineFrames", 3))
        val window = JSONObject()
            .put("id", 1)
            .put("kind", "main")
            .put("uiFrameSource", "raw_frame_metrics")
            .put("frames", ui)
            .put("hwui", hwui)
            .put("navigation", JSONArray().put(navRecord))
        val sample = JSONObject()
            .put("offsetMs", 35_000.0)
            .put("sampleIntervalMs", 5_000L)
            .put("pssKb", 420_000L)
            .put("javaHeapUsedBytes", 120_000_000L)
            .put("nativeHeapAllocatedBytes", 85_000_000L)
            .put("graphicsMemoryKb", 96_000L)
            .put("gcCountDelta", 5L)
            .put("gcTimeMsDelta", 40L)
            .put("blockingGcCountDelta", 3L)
            .put("blockingGcTimeMsDelta", 145L)
            .put("bytesAllocatedDelta", 50L * 1024L * 1024L)
            .put("thermalStatus", 2)
            .put("powerSave", true)
            .put("visualGuardDowngraded", true)
            .put("display", JSONObject().put("panelRefreshRateHz", 120.0))
        val stalls = JSONArray()
            .put(
                JSONObject()
                    .put("offsetMs", 31_000.0)
                    .put("durationMs", 240.0)
                    .put("windowId", 1)
                    .put("page", "home")
                    .put("interaction", "scroll")
                    .put("threadState", "RUNNABLE")
                    .put("topAppFrame", "HomeScreenKt.HomeFeedGrid:412")
                    .put("stackSignature", "HomeScreenKt.HomeFeedGrid:412")
                    .put("stackFrames", JSONArray().put("com.android.purebilibili.feature.home.HomeScreenKt.HomeFeedGrid(HomeScreen.kt:412)"))
            )
            .put(
                JSONObject()
                    .put("offsetMs", 42_000.0)
                    .put("durationMs", 160.0)
                    .put("windowId", 1)
                    .put("page", "home")
                    .put("interaction", "scroll")
                    .put("threadState", "RUNNABLE")
                    .put("topAppFrame", "HomeScreenKt.HomeFeedGrid:412")
                    .put("stackSignature", "HomeScreenKt.HomeFeedGrid:412")
                    .put("stackFrames", JSONArray().put("com.android.purebilibili.feature.home.HomeScreenKt.HomeFeedGrid(HomeScreen.kt:412)"))
            )
        val slowUi = JSONArray()
            .put(JSONObject().put("offsetMs", 5_000.0).put("page", "settings").put("uiDurationMs", 120.0))
            .put(JSONObject().put("offsetMs", 33_000.0).put("page", "home").put("uiDurationMs", 215.4))
        val slowHwui = JSONArray()
            .put(
                JSONObject()
                    .put("offsetMs", 33_000.0)
                    .put("page", "home")
                    .put("stagesMs", JSONObject().put("total", 220.0).put("layoutMeasure", 155.0).put("gpu", 20.0))
            )
        val navWorks = JSONArray()
            .put(JSONObject().put("offsetMs", 32_100.0).put("stage", "player_view_create").put("isMainThread", true).put("durationMs", 48.5))
        val marker = JSONObject()
            .put("offsetMs", 50_000.0)
            .put("reviewFromOffsetMs", 20_000.0)
            .put("windowId", 1)
            .put("page", "home")
        return JSONObject()
            .put("schema", 6)
            .put("startedWallMs", 1_767_100_000_000L)
            .put("startedMonotonicNs", 1_000_000_000L)
            .put("elapsedMs", 60_000L)
            .put("foregroundMs", 58_000L)
            .put("stopReason", "user")
            .put(
                "environment",
                JSONObject()
                    .put("version", "0.9.0")
                    .put("buildType", "release")
                    .put("debug", false)
                    .put("manufacturer", "OnePlus")
                    .put("model", "CPH2691")
                    .put("socModel", "SM8750")
                    .put("totalRamMb", 16384L)
                    .put("sdk", 36)
                    .put("uiStyle", "MATERIAL3")
                    .put("liquidGlass", true)
                    .put(
                        "visualConfig",
                        JSONObject()
                            .put("headerBlur", true)
                            .put("cardTransition", true)
                            .put("cardTransitionMethod", "SHARED_TRANSITION")
                    )
            )
            .put(
                "userFeedback",
                PerformanceUserFeedback(
                    tags = listOf(PerformanceSymptomTag.SCROLL_JANK.key),
                    note = "刷首页推荐点进视频再返回时卡住",
                ).toJson()
            )
            .put(
                "analysis",
                JSONObject()
                    .put(
                        "pageRanking",
                        JSONArray().put(
                            JSONObject()
                                .put("windowId", 1)
                                .put("page", "home")
                                .put("interactions", JSONArray().put("scroll"))
                                .put("ui", ui)
                        )
                    )
                    .put("problemIntervals", JSONArray())
                    .put(
                        "markedWindows",
                        JSONArray().put(
                            JSONObject()
                                .put("markerOffsetMs", 50_000.0)
                                .put("reviewFromOffsetMs", 20_000.0)
                                .put("markerWindowId", 1)
                                .put("overlappingIntervals", JSONArray())
                        )
                    )
                    .put("navigationRanking", JSONArray().put(navRecord.put("windowId", 1)))
            )
            .put("frames", ui)
            .put("hwui", hwui)
            .put("scenes", JSONObject().put("1/home/scroll", ui))
            .put("hwuiScenes", JSONObject().put("1/home/scroll", hwui))
            .put("windows", JSONArray().put(window))
            .put("samples", JSONArray().put(sample))
            .put("markers", JSONArray().put(marker))
            .put("latest100SlowUiFrames", slowUi)
            .put("latest100SlowHwuiFrames", slowHwui)
            .put("latest100NavigationWork", navWorks)
            .put("latest40MainThreadStalls", stalls)
    }
}
