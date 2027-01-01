package com.android.purebilibili.danmaku.engine

import android.graphics.Canvas
import android.view.View
import com.bytedance.danmaku.render.engine.control.DanmakuConfig
import com.bytedance.danmaku.render.engine.control.DanmakuController
import com.bytedance.danmaku.render.engine.data.DanmakuData
import com.bytedance.danmaku.render.engine.render.IRenderLayer
import com.bytedance.danmaku.render.engine.render.cache.DrawCachePool
import com.bytedance.danmaku.render.engine.render.draw.DrawItem
import com.bytedance.danmaku.render.engine.render.layer.bottom.BottomCenterLayer
import com.bytedance.danmaku.render.engine.render.layer.scroll.ScrollLayer
import com.bytedance.danmaku.render.engine.render.layer.top.TopCenterLayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class LocalDanmakuPreviewTest {
    private fun item(local: Boolean) = object : DrawItem<DanmakuData>() {
        override fun getDrawType() = 1
        override fun onBindData(data: DanmakuData) = Unit
        override fun onMeasure(config: DanmakuConfig) = Unit
        override fun onDraw(canvas: Canvas, config: DanmakuConfig) = Unit
        init {
            bindData(object : DanmakuData() { override val isLocalPreview = local })
            width = 120f
            height = 40f
        }
    }

    @Test
    fun smallAreasRetainOnePinnedRowUnlessNoSpaceRemains() {
        assertEquals(listOf(0, 1, 1, 1, 1, 2, 3), (0..6).map(::pinnedLinesForArea))
    }

    @Test
    fun localPreviewCanReplaceAnOccupiedPinnedRowWhileOrdinaryTextWaits() {
        for (layer in listOf<IRenderLayer>(TopCenterLayer(), BottomCenterLayer())) {
            val controller = DanmakuController(View(null))
            controller.config.top.lineCount = 1
            controller.config.bottom.lineCount = 1
            layer.init(controller, DrawCachePool())
            layer.onLayoutSizeChanged(1000, 400)
            val first = item(false)
            val local = item(true)
            layer.addItems(0L, listOf(first))
            layer.typesetting(0L, false, false)
            layer.addItems(0L, listOf(item(false)))
            layer.typesetting(0L, false, false)
            assertSame(first, layer.getPreDrawItems().single())
            layer.addItems(0L, listOf(local))
            layer.typesetting(0L, false, false)
            assertSame(local, layer.getPreDrawItems().single())
        }
    }

    @Test
    fun rebuildingJustAfterSendKeepsTheScrollPreviewInsideTheViewport() {
        val controller = DanmakuController(View(null))
        val layer = ScrollLayer()
        layer.init(controller, DrawCachePool())
        layer.onLayoutSizeChanged(1000, 400)
        val local = item(true)
        layer.prefillItems(10L, listOf(requireNotNull(local.data))) { local }
        assertEquals(880f, layer.getPreDrawItems().single().x)
    }

    @Test
    fun pausedScrollPreviewIsVisibleAndStaysInPlaceAcrossRedraws() {
        val controller = DanmakuController(View(null))
        val layer = ScrollLayer()
        layer.init(controller, DrawCachePool())
        layer.onLayoutSizeChanged(1000, 400)
        val local = item(true)
        layer.addItems(0L, listOf(local))
        repeat(2) {
            layer.typesetting(0L, false, false)
            assertSame(local, layer.getPreDrawItems().single())
            assertEquals(880f, local.x)
        }
    }
}
