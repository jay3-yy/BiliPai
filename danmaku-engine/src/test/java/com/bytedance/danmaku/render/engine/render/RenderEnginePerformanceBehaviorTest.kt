package com.bytedance.danmaku.render.engine.render

import android.graphics.Canvas
import android.view.View
import com.bytedance.danmaku.render.engine.control.DanmakuConfig
import com.bytedance.danmaku.render.engine.control.DanmakuController
import com.bytedance.danmaku.render.engine.data.DanmakuData
import com.bytedance.danmaku.render.engine.data.DataManager
import com.bytedance.danmaku.render.engine.render.cache.IDrawCachePool
import com.bytedance.danmaku.render.engine.render.draw.DrawItem
import java.util.function.LongSupplier
import kotlin.test.Test
import kotlin.test.assertEquals

class RenderEnginePerformanceBehaviorTest {

    private class ProbeData(
        val id: String,
        order: Int = 1,
    ) : DanmakuData() {
        init {
            drawOrder = order
        }
    }

    private class ProbeDrawItem(
        private val directAlphaSupported: Boolean,
        private val drawLog: MutableList<String>,
        private val alphaLog: MutableList<Int>,
    ) : DrawItem<DanmakuData>() {
        override fun getDrawType(): Int = 1
        override fun onBindData(data: DanmakuData) = Unit
        override fun onMeasure(config: DanmakuConfig) = Unit
        override fun supportsDirectAlpha(canvas: Canvas): Boolean = directAlphaSupported
        override fun onDraw(canvas: Canvas, config: DanmakuConfig) = onDraw(canvas, config, 255)
        override fun onDraw(canvas: Canvas, config: DanmakuConfig, itemAlpha: Int) {
            drawLog.add((data as ProbeData).id)
            alphaLog.add(itemAlpha)
        }
    }

    private class RecordingCanvas : Canvas() {
        var saveLayerAlphaCalls = 0
        override fun saveLayerAlpha(
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            alpha: Int,
        ): Int {
            saveLayerAlphaCalls++
            return 1
        }
    }

    private fun testLayer(
        type: Int,
        zIndex: Int,
        items: List<DrawItem<DanmakuData>>,
    ): IRenderLayer = object : IRenderLayer {
        override fun init(controller: DanmakuController, cachePool: IDrawCachePool) = Unit
        override fun getLayerType(): Int = type
        override fun getLayerZIndex(): Int = zIndex
        override fun onLayoutSizeChanged(width: Int, height: Int) = Unit
        override fun addItems(playTime: Long, list: List<DrawItem<DanmakuData>>) = Unit
        override fun releaseItem(item: DrawItem<DanmakuData>) = Unit
        override fun typesetting(playTime: Long, isPlaying: Boolean, configChanged: Boolean): Int = items.size
        override fun drawBounds(canvas: Canvas) = Unit
        override fun getPreDrawItems(): List<DrawItem<DanmakuData>> = items
        override fun forEachDrawingItem(action: (DrawItem<DanmakuData>) -> Unit) = items.forEach(action)
        override fun clear() = Unit
    }

    @Test
    fun directAlphaItemsWithoutMask_skipOffscreenSaveLayerAlpha() {
        val controller = DanmakuController(View(null))
        val engine = RenderEngine(controller)
        engine.onLayoutSizeChanged(1080, 720)
        val drawLog = mutableListOf<String>()
        val alphaLog = mutableListOf<Int>()
        val item = ProbeDrawItem(directAlphaSupported = true, drawLog = drawLog, alphaLog = alphaLog).apply {
            bindData(ProbeData("a"))
            x = 20f; y = 30f; width = 100f; height = 40f
        }
        engine.addRenderLayer(testLayer(2500, 2500, listOf(item)))

        val canvas = RecordingCanvas()
        engine.draw(canvas, contentAlpha = 180)

        assertEquals(0, canvas.saveLayerAlphaCalls)
        assertEquals(listOf("a"), drawLog)
        assertEquals(listOf(180), alphaLog)
    }

    @Test
    fun nonDirectAlphaItem_fallsBackToSaveLayerAlpha() {
        val controller = DanmakuController(View(null))
        val engine = RenderEngine(controller)
        engine.onLayoutSizeChanged(1080, 720)
        val drawLog = mutableListOf<String>()
        val alphaLog = mutableListOf<Int>()
        val item = ProbeDrawItem(directAlphaSupported = false, drawLog = drawLog, alphaLog = alphaLog).apply {
            bindData(ProbeData("legacy"))
            x = 20f; y = 30f; width = 100f; height = 40f
        }
        engine.addRenderLayer(testLayer(2500, 2500, listOf(item)))

        val canvas = RecordingCanvas()
        engine.draw(canvas, contentAlpha = 180)

        assertEquals(1, canvas.saveLayerAlphaCalls)
        assertEquals(listOf("legacy"), drawLog)
        assertEquals(listOf(255), alphaLog)
    }

    @Test
    fun customDrawOrder_stillSortsAndSelectedItemDrawsLast() {
        val controller = DanmakuController(View(null))
        val engine = RenderEngine(controller)
        engine.onLayoutSizeChanged(1080, 720)
        val drawLog = mutableListOf<String>()
        val alphaLog = mutableListOf<Int>()
        val highOrder = ProbeDrawItem(true, drawLog, alphaLog).apply {
            bindData(ProbeData("high", order = 5))
            x = 10f; y = 10f; width = 80f; height = 40f
        }
        val lowOrder = ProbeDrawItem(true, drawLog, alphaLog).apply {
            bindData(ProbeData("low", order = 0))
            x = 10f; y = 60f; width = 80f; height = 40f
        }
        val selected = ProbeDrawItem(true, drawLog, alphaLog).apply {
            bindData(ProbeData("selected", order = 0))
            x = 10f; y = 110f; width = 80f; height = 40f
        }
        engine.addRenderLayer(testLayer(2500, 2500, listOf(highOrder, lowOrder, selected)))
        engine.selectedData = selected.data

        engine.draw(RecordingCanvas(), contentAlpha = 255)

        assertEquals(listOf("low", "high", "selected"), drawLog)
    }

    @Test
    fun lockFreePlaybackAnchor_isConsumedOnRenderThreadAndInvalidatedBySeek() {
        var nowMs = 1_000L
        var onMainThread = true
        var playerPosMs = 5_000L
        val dataManager = DataManager(
            mConfig = DanmakuConfig(),
            clockMs = { nowMs },
            canQueryPositionProviderOnCurrentThread = { onMainThread },
        )
        dataManager.setPlaybackPositionProvider(LongSupplier { playerPosMs })
        dataManager.onPlay(5_000L)

        // Main thread publishes a fresh anchor while background thread renders 50ms later.
        playerPosMs = 5_200L
        nowMs = 1_200L
        dataManager.refreshPlaybackAnchorFromProvider()

        onMainThread = false
        nowMs = 1_250L
        assertEquals(5_250L, dataManager.queryPlayTime())

        // Publish another anchor, then seek before background consumes it: seek must win.
        onMainThread = true
        playerPosMs = 6_000L
        nowMs = 2_000L
        dataManager.refreshPlaybackAnchorFromProvider()
        dataManager.seekTo(20_000L)

        onMainThread = false
        nowMs = 2_040L
        assertEquals(20_040L, dataManager.queryPlayTime())
    }
}
