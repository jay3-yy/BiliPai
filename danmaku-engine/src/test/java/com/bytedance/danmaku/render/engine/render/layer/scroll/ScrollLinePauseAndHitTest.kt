package com.bytedance.danmaku.render.engine.render.layer.scroll

import android.graphics.Canvas
import android.view.View
import com.bytedance.danmaku.render.engine.control.DanmakuConfig
import com.bytedance.danmaku.render.engine.control.DanmakuController
import com.bytedance.danmaku.render.engine.data.DanmakuData
import com.bytedance.danmaku.render.engine.render.IRenderLayer
import com.bytedance.danmaku.render.engine.render.RenderEngine
import com.bytedance.danmaku.render.engine.render.cache.IDrawCachePool
import com.bytedance.danmaku.render.engine.render.draw.DrawItem
import com.bytedance.danmaku.render.engine.utils.LAYER_TYPE_SCROLL
import com.bytedance.danmaku.render.engine.utils.LAYER_Z_INDEX_SCROLL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ScrollLinePauseAndHitTest {

    private class FakeData(
        time: Long = 0L,
        var visible: Boolean = true,
    ) : DanmakuData() {
        init {
            showAtTime = time
            layerType = LAYER_TYPE_SCROLL
        }

        override val isVisible: Boolean
            get() = visible
    }

    private class FakeDrawItem(
        private val measuredWidth: Float = 120f,
        private val measuredHeight: Float = 48f,
    ) : DrawItem<DanmakuData>() {
        override fun getDrawType(): Int = 1

        override fun onBindData(data: DanmakuData) = Unit

        override fun onMeasure(config: DanmakuConfig) {
            width = measuredWidth
            height = measuredHeight
        }

        override fun onDraw(canvas: Canvas, config: DanmakuConfig) = Unit
    }

    private class NoopLayer : IRenderLayer {
        override fun init(controller: DanmakuController, cachePool: IDrawCachePool) = Unit
        override fun getLayerType(): Int = LAYER_TYPE_SCROLL
        override fun getLayerZIndex(): Int = LAYER_Z_INDEX_SCROLL
        override fun onLayoutSizeChanged(width: Int, height: Int) = Unit
        override fun addItems(playTime: Long, list: List<DrawItem<DanmakuData>>) = Unit
        override fun releaseItem(item: DrawItem<DanmakuData>) = Unit
        override fun typesetting(playTime: Long, isPlaying: Boolean, configChanged: Boolean): Int = 0
        override fun drawBounds(canvas: Canvas) = Unit
        override fun getPreDrawItems(): List<DrawItem<DanmakuData>> = emptyList()
        override fun clear() = Unit
    }

    private fun newItem(x: Float, y: Float, width: Float = 120f, height: Float = 48f, visible: Boolean = true): FakeDrawItem =
        FakeDrawItem(width, height).apply {
            bindData(FakeData(visible = visible))
            this.x = x
            this.y = y
            this.width = width
            this.height = height
        }

    @Test
    fun pausedItemOnScrollLine_blocksIncomingCollisionUntilResumed() {
        val controller = DanmakuController(View(null))
        val line = ScrollLine(controller, NoopLayer())
        line.onLayoutChanged(width = 1000f, height = 56f, x = 0f, y = 20f)

        val first = newItem(x = 0f, y = 20f, width = 100f, height = 48f)
        assertTrue(line.addItem(playTime = 0L, item = first))
        // Move first far enough left that an unpaused item would easily allow a second item.
        first.x = 200f
        first.isPaused = true

        val blocked = newItem(x = 0f, y = 20f, width = 100f, height = 48f)
        assertFalse(line.addItem(playTime = 500L, item = blocked))

        first.isPaused = false
        assertTrue(line.addItem(playTime = 600L, item = blocked))
    }

    @Test
    fun renderEngineHitTest_supportsLineGapSlopAndLiftedSelectedItem() {
        val controller = DanmakuController(View(null))
        val engine = RenderEngine(controller)
        val itemA = newItem(x = 100f, y = 40f, width = 160f, height = 48f)
        val itemB = newItem(x = 100f, y = 104f, width = 160f, height = 48f)
        val hidden = newItem(x = 100f, y = 40f, width = 160f, height = 48f, visible = false)

        val customLayer = object : IRenderLayer {
            private val items = mutableListOf<DrawItem<DanmakuData>>(itemA, itemB, hidden)
            override fun init(controller: DanmakuController, cachePool: IDrawCachePool) = Unit
            override fun getLayerType(): Int = 2500
            override fun getLayerZIndex(): Int = 2500
            override fun onLayoutSizeChanged(width: Int, height: Int) = Unit
            override fun addItems(playTime: Long, list: List<DrawItem<DanmakuData>>) = Unit
            override fun releaseItem(item: DrawItem<DanmakuData>) = Unit
            override fun typesetting(playTime: Long, isPlaying: Boolean, configChanged: Boolean): Int = items.size
            override fun drawBounds(canvas: Canvas) = Unit
            override fun getPreDrawItems(): List<DrawItem<DanmakuData>> = items
            override fun clear() = items.clear()
        }
        engine.addRenderLayer(customLayer)

        // Tap inside gap (y=93 is 5px below itemA bottom=88, 11px above itemB top=104)
        assertSame(itemA, engine.findHitItem(150f, 93f))
        // Tap inside gap closer to itemB (y=99 is 5px above itemB top=104)
        assertSame(itemB, engine.findHitItem(150f, 99f))
        // Tap far outside slop returns null
        assertNull(engine.findHitItem(150f, 220f))

        // Overlapping selected item wins re-tap due to visual z-lift
        val overlapping = newItem(x = 100f, y = 40f, width = 160f, height = 48f)
        val topLayer = object : IRenderLayer {
            private val items = mutableListOf<DrawItem<DanmakuData>>(overlapping)
            override fun init(controller: DanmakuController, cachePool: IDrawCachePool) = Unit
            override fun getLayerType(): Int = 2600
            override fun getLayerZIndex(): Int = 2600
            override fun onLayoutSizeChanged(width: Int, height: Int) = Unit
            override fun addItems(playTime: Long, list: List<DrawItem<DanmakuData>>) = Unit
            override fun releaseItem(item: DrawItem<DanmakuData>) = Unit
            override fun typesetting(playTime: Long, isPlaying: Boolean, configChanged: Boolean): Int = items.size
            override fun drawBounds(canvas: Canvas) = Unit
            override fun getPreDrawItems(): List<DrawItem<DanmakuData>> = items
            override fun clear() = items.clear()
        }
        engine.addRenderLayer(topLayer)
        assertSame(overlapping, engine.findHitItem(150f, 60f))

        engine.selectedData = itemA.data
        assertSame(itemA, engine.findHitItem(150f, 60f))

        assertEquals(4, engine.typesetting(0L, false))
        assertEquals(4, engine.activeItemCount)
        engine.clear()
        assertEquals(0, engine.activeItemCount)
        assertNull(engine.selectedData)
    }
}
