package com.android.purebilibili.danmaku.engine

import android.graphics.Canvas
import android.view.View
import com.bytedance.danmaku.render.engine.control.DanmakuConfig
import com.bytedance.danmaku.render.engine.control.DanmakuController
import com.bytedance.danmaku.render.engine.data.DanmakuData
import com.bytedance.danmaku.render.engine.render.cache.DrawCachePool
import com.bytedance.danmaku.render.engine.render.draw.DrawItem
import kotlin.test.Test
import kotlin.test.assertEquals

class ReverseScrollLayerTest {

    private class FakeData(time: Long = 0L) : DanmakuData() {
        init {
            showAtTime = time
            layerType = REVERSE_LAYER_TYPE
        }
    }

    private class FakeDrawItem(
        private val measuredWidth: Float = 120f,
        private val measuredHeight: Float = 40f,
    ) : DrawItem<DanmakuData>() {
        override fun getDrawType(): Int = 1
        override fun onBindData(data: DanmakuData) = Unit
        override fun onMeasure(config: DanmakuConfig) {
            width = measuredWidth
            height = measuredHeight
        }
        override fun onDraw(canvas: Canvas, config: DanmakuConfig) = Unit
    }

    @Test
    fun shrinkingScrollLineCountRemovesTrailingLinesAndClearsTheirItems() {
        val controller = DanmakuController(View(null))
        val layer = ReverseScrollLayer()
        layer.init(controller, DrawCachePool())

        controller.config.scroll.lineHeight = 40f
        controller.config.scroll.lineMargin = 8f
        controller.config.scroll.lineCount = 4
        layer.onLayoutSizeChanged(width = 1000, height = 400)

        val items = List(4) { index ->
            FakeDrawItem().apply {
                bindData(FakeData(time = index * 10L))
                measure(controller.config)
            }
        }
        layer.addItems(playTime = 0L, list = items)
        assertEquals(4, layer.typesetting(playTime = 0L, isPlaying = true, configChanged = false))

        controller.config.scroll.lineCount = 2

        assertEquals(2, layer.getPreDrawItems().size)
    }
}
