/*
 * Copyright (C) 2022 ByteDance Inc
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.bytedance.danmaku.render.engine.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import com.bytedance.danmaku.render.engine.control.DanmakuController
import com.bytedance.danmaku.render.engine.data.DanmakuData
import com.bytedance.danmaku.render.engine.render.cache.DrawCachePool
import com.bytedance.danmaku.render.engine.render.draw.DrawItem
import com.bytedance.danmaku.render.engine.render.draw.IDrawItemFactory
import com.bytedance.danmaku.render.engine.render.draw.bitmap.BitmapDrawItemFactory
import com.bytedance.danmaku.render.engine.render.draw.mask.MaskDrawItem
import com.bytedance.danmaku.render.engine.render.draw.mask.MaskDanmakuFactory
import com.bytedance.danmaku.render.engine.render.draw.text.TextDrawItemFactory
import com.bytedance.danmaku.render.engine.render.draw.text.scaleDanmakuColorRgb
import com.bytedance.danmaku.render.engine.render.layer.bottom.BottomCenterLayer
import com.bytedance.danmaku.render.engine.render.layer.mask.MaskLayer
import com.bytedance.danmaku.render.engine.render.layer.scroll.ScrollLayer
import com.bytedance.danmaku.render.engine.render.layer.top.TopCenterLayer
import com.bytedance.danmaku.render.engine.touch.ITouchDelegate
import com.bytedance.danmaku.render.engine.touch.ITouchTarget
import com.bytedance.danmaku.render.engine.touch.drawItemHitDistanceSquared
import com.bytedance.danmaku.render.engine.utils.DRAW_ORDER_DEFAULT
import com.bytedance.danmaku.render.engine.utils.LAYER_TYPE_UNDEFINE
import com.bytedance.danmaku.render.engine.utils.LAYER_TYPE_MASK
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Created by dss886 on 2018/11/6.
 */
class RenderEngine(private val mController: DanmakuController) : ITouchDelegate {

    private val mRenderLayers = CopyOnWriteArrayList<IRenderLayer>()
    private val mDrawCachePool = DrawCachePool()
    private var mWidth = 0
    private var mHeight = 0
    private val mDrawItems = ArrayList<DrawItem<DanmakuData>>()
    private val mIncomingData = ArrayList<DanmakuData>()
    private val mDrawOrderComparator = Comparator<DrawItem<DanmakuData>> { left, right ->
        val leftOrder = left.data?.drawOrder
        val rightOrder = right.data?.drawOrder
        val orderDiff = when {
            leftOrder == rightOrder -> 0
            leftOrder == null -> -1
            rightOrder == null -> 1
            else -> leftOrder.compareTo(rightOrder)
        }
        if (orderDiff != 0) return@Comparator orderDiff
        val layerDiff = left.layerZIndex.compareTo(right.layerZIndex)
        if (layerDiff != 0) return@Comparator layerDiff
        left.showTime.compareTo(right.showTime)
    }

    @Volatile
    private var onDrawingDanmakuCount = 0

    internal val activeItemCount: Int get() = onDrawingDanmakuCount

    internal val hasValidLayoutSize: Boolean get() = mWidth > 0 && mHeight > 0

    internal var selectedData: DanmakuData? = null

    private val mSelectionFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val mSelectionStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val mSelectionRect = RectF()

    init {
        mRenderLayers.add(ScrollLayer().apply { init(mController, mDrawCachePool) })
        mRenderLayers.add(TopCenterLayer().apply { init(mController, mDrawCachePool) })
        mRenderLayers.add(BottomCenterLayer().apply { init(mController, mDrawCachePool) })
        mRenderLayers.add(MaskLayer().apply { init(mController, mDrawCachePool) })
        registerDrawItemFactory(TextDrawItemFactory())
        registerDrawItemFactory(BitmapDrawItemFactory())
        registerDrawItemFactory(MaskDanmakuFactory())
    }

    fun addRenderLayer(layer: IRenderLayer) {
        if (mRenderLayers.contains(layer)) {
            return
        }
        mRenderLayers.add(layer.apply { init(mController, mDrawCachePool) })
        sortRenderLayers()
    }

    private fun sortRenderLayers() {
        val renderLayers = mutableListOf<IRenderLayer>()
        renderLayers.addAll(mRenderLayers)
        renderLayers.sortBy { it.getLayerZIndex() }
        mRenderLayers.clear()
        mRenderLayers.addAll(renderLayers)
    }

    fun registerDrawItemFactory(factory: IDrawItemFactory) {
        mDrawCachePool.registerFactory(factory)
    }

    fun onLayoutSizeChanged(width: Int, height: Int) {
        mRenderLayers.forEach {
            it.onLayoutSizeChanged(width, height)
        }
        mWidth = width
        mHeight = height
    }

    fun addItems(playTime: Long, items: List<DanmakuData>) {
        if (items.isEmpty()) return
        for (layer in mRenderLayers) {
            try {
                for (data in items) {
                    if (data.layerType == layer.getLayerType()) mIncomingData.add(data)
                }
                if (mIncomingData.isNotEmpty()) {
                    layer.addData(playTime, mIncomingData) { wrapData(layer, it) }
                }
            } finally {
                mIncomingData.clear()
            }
        }
    }

    fun prefillItems(playTime: Long, items: List<DanmakuData>): Int {
        if (!hasValidLayoutSize || items.isEmpty()) return 0
        for (layer in mRenderLayers) {
            try {
                for (data in items) {
                    if (data.layerType == layer.getLayerType()) mIncomingData.add(data)
                }
                if (mIncomingData.isNotEmpty()) {
                    layer.prefillItems(playTime, mIncomingData) { wrapData(layer, it) }
                }
            } finally {
                mIncomingData.clear()
            }
        }
        var active = 0
        for (layer in mRenderLayers) {
            if (layer.getLayerType() != LAYER_TYPE_MASK) {
                active += layer.getPreDrawItems().size
            }
        }
        onDrawingDanmakuCount = active
        return active
    }

    fun typesetting(playTime: Long, isPlaying: Boolean, configChanged: Boolean = false): Int {
        onDrawingDanmakuCount = 0
        mRenderLayers.forEach {
            val count = it.typesetting(playTime, isPlaying, configChanged)
            // A mask alone draws no visible danmaku and must not keep the overlay animating.
            if (it.getLayerType() != LAYER_TYPE_MASK) onDrawingDanmakuCount += count
        }
        return onDrawingDanmakuCount
    }

    internal fun forEachActiveData(action: (DanmakuData) -> Unit) {
        mRenderLayers.forEach { layer ->
            layer.forEachActiveData(action)
        }
    }

    fun draw(canvas: Canvas, contentAlpha: Int = 255) {
        val clampedAlpha = contentAlpha.coerceIn(0, 255)
        if (clampedAlpha == 0) return
        val showBounds = mController.config.debug.showBounds
        if (showBounds) {
            for (index in 0 until mRenderLayers.size) {
                mRenderLayers[index].drawBounds(canvas)
            }
        }
        mDrawItems.clear()
        var hasCustomDrawOrder = false
        for (layerIndex in 0 until mRenderLayers.size) {
            mRenderLayers[layerIndex].forEachDrawingItem { item ->
                val order = item.data?.drawOrder
                if (order != null && order != DRAW_ORDER_DEFAULT) {
                    hasCustomDrawOrder = true
                }
                mDrawItems.add(item)
            }
        }
        if (mDrawItems.isEmpty()) return

        // Layers are already sorted by layerZIndex and lines within a layer do not overlap;
        // skip sorting on the common path when every item uses DRAW_ORDER_DEFAULT.
        if (hasCustomDrawOrder) {
            sortOnlyIfOutOfOrder(mDrawItems, mDrawOrderComparator)
        }

        var hasVisibleDanmaku = false
        var activeMaskItem: MaskDrawItem? = null
        var selectedDrawItem: DrawItem<DanmakuData>? = null
        var allItemsSupportDirectAlpha = clampedAlpha < 255
        val selectedRef = selectedData
        var layerLeft = mWidth.toFloat()
        var layerTop = mHeight.toFloat()
        var layerRight = 0F
        var layerBottom = 0F
        val maskEnabled = mController.config.mask.enable
        val needsLayerBounds = maskEnabled || clampedAlpha < 255
        if (needsLayerBounds || selectedRef != null) {
            for (i in 0 until mDrawItems.size) {
                val item = mDrawItems[i]
                if (item.data?.layerType == LAYER_TYPE_MASK) {
                    val maskItem = item as? MaskDrawItem
                    if (maskItem?.hasMask == true) {
                        activeMaskItem = maskItem
                    }
                } else if (item.isVisible) {
                    val isSelected = selectedRef != null && item.data === selectedRef
                    if (isSelected) {
                        selectedDrawItem = item
                    }
                    if (allItemsSupportDirectAlpha && !item.supportsDirectAlpha(canvas)) {
                        allItemsSupportDirectAlpha = false
                    }
                    if (needsLayerBounds) {
                        hasVisibleDanmaku = true
                        val extraX = if (isSelected) selectionPadX(item.height) else 0f
                        val extraY = if (isSelected) selectionPadY(item.height) else 0f
                        if (item.x - extraX < layerLeft) layerLeft = item.x - extraX
                        if (item.y - extraY < layerTop) layerTop = item.y - extraY
                        val right = item.x + item.width + extraX
                        val bottom = item.y + item.height + extraY
                        if (right > layerRight) layerRight = right
                        if (bottom > layerBottom) layerBottom = bottom
                    }
                }
            }
        }
        val strokePad = if (hasVisibleDanmaku) {
            kotlin.math.ceil(
                maxOf(
                    mController.config.text.strokeWidth.coerceAtLeast(0f),
                    mController.config.underline.strokeWidth.coerceAtLeast(0f),
                ) + mController.config.underline.marginTop.coerceAtLeast(0f) +
                    mController.config.underline.width.coerceAtLeast(0f)
            ).coerceAtLeast(8f)
        } else {
            0f
        }
        val left = (layerLeft - strokePad).coerceIn(0F, mWidth.toFloat())
        val top = (layerTop - strokePad).coerceIn(0F, mHeight.toFloat())
        val right = (layerRight + strokePad).coerceIn(left, mWidth.toFloat())
        val bottom = (layerBottom + strokePad).coerceIn(top, mHeight.toFloat())
        val hasLayerArea = hasVisibleDanmaku && right > left && bottom > top
        val hasActiveMask = maskEnabled &&
            hasLayerArea &&
            activeMaskItem != null &&
            activeMaskItem.drawBounds.intersects(left, top, right, bottom)
        // Without an active mask, hardware RenderNodes and BitmapDrawItems apply alpha directly,
        // avoiding a per-frame offscreen saveLayerAlpha pass on SurfaceView overlays.
        val useDirectAlpha = !hasActiveMask && clampedAlpha < 255 && allItemsSupportDirectAlpha
        val saveLayerCount = when {
            hasActiveMask -> canvas.saveLayerAlpha(left, top, right, bottom, clampedAlpha)
            clampedAlpha < 255 && !useDirectAlpha && hasLayerArea ->
                canvas.saveLayerAlpha(left, top, right, bottom, clampedAlpha)
            else -> -1
        }
        val itemDrawAlpha = if (useDirectAlpha) clampedAlpha else 255

        var deferredMaskItem: DrawItem<DanmakuData>? = null
        for (i in 0 until mDrawItems.size) {
            val item = mDrawItems[i]
            if (item.data?.layerType == LAYER_TYPE_MASK) {
                if (hasActiveMask) deferredMaskItem = item
                continue
            }
            if (item === selectedDrawItem) continue
            item.draw(canvas, mController.config, itemDrawAlpha)
            if (showBounds) {
                item.drawBounds(canvas)
            }
        }
        if (selectedDrawItem != null && selectedDrawItem.isVisible) {
            drawSelectionHighlight(canvas, selectedDrawItem, itemDrawAlpha)
            selectedDrawItem.draw(canvas, mController.config, itemDrawAlpha)
            if (showBounds) {
                selectedDrawItem.drawBounds(canvas)
            }
        }
        if (deferredMaskItem != null) {
            deferredMaskItem.draw(canvas, mController.config, 255)
            if (showBounds) {
                deferredMaskItem.drawBounds(canvas)
            }
        }

        if (saveLayerCount >= 0) {
            canvas.restoreToCount(saveLayerCount)
        }
        mDrawItems.clear()
    }

    internal fun findHitItem(x: Float, y: Float): DrawItem<DanmakuData>? {
        var bestItem: DrawItem<DanmakuData>? = null
        var bestDistSq = Float.POSITIVE_INFINITY
        val selectedRef = selectedData
        // Check lifted selected item first so re-tapping it matches visual z-order.
        if (selectedRef != null) {
            for (layerIndex in mRenderLayers.size - 1 downTo 0) {
                val layer = mRenderLayers[layerIndex]
                if (layer.getLayerType() == LAYER_TYPE_MASK) continue
                layer.forEachDrawingItem { item ->
                    if (item.data === selectedRef) {
                        val distSq = drawItemHitDistanceSquared(item, x, y)
                        if (distSq < bestDistSq) {
                            bestDistSq = distSq
                            bestItem = item
                        }
                    }
                }
            }
            if (bestDistSq == 0f) return bestItem
        }
        for (layerIndex in mRenderLayers.size - 1 downTo 0) {
            val layer = mRenderLayers[layerIndex]
            if (layer.getLayerType() == LAYER_TYPE_MASK) continue
            layer.forEachDrawingItem { item ->
                val distSq = drawItemHitDistanceSquared(item, x, y)
                if (distSq < bestDistSq) {
                    bestDistSq = distSq
                    bestItem = item
                }
            }
            if (bestDistSq == 0f) return bestItem
        }
        return bestItem
    }

    override fun findTouchTarget(event: MotionEvent): ITouchTarget? {
        mRenderLayers.asReversed().forEach { layer ->
            (layer as? ITouchDelegate)?.findTouchTarget(event)?.let {
                return it
            }
        }
        return null
    }

    fun clear(layerType: Int = LAYER_TYPE_UNDEFINE) {
        if (layerType == LAYER_TYPE_UNDEFINE) {
            selectedData = null
            onDrawingDanmakuCount = 0
            for (layer in mRenderLayers) {
                layer.clear()
            }
        } else {
            mRenderLayers.forEach {
                if (it.getLayerType() == layerType) {
                    it.clear()
                }
            }
        }
    }

    fun trimCachePool() {
        mDrawCachePool.clear()
    }

    private fun selectionPadX(itemHeight: Float): Float = (itemHeight * 0.24f).coerceIn(6f, 16f)

    private fun selectionPadY(itemHeight: Float): Float = (itemHeight * 0.14f).coerceIn(3f, 10f)

    private fun drawSelectionHighlight(canvas: Canvas, item: DrawItem<DanmakuData>, itemAlpha: Int) {
        if (item.width <= 0f || item.height <= 0f || itemAlpha <= 0) return
        val padX = selectionPadX(item.height)
        val padY = selectionPadY(item.height)
        mSelectionRect.set(
            item.x - padX,
            item.y - padY,
            item.x + item.width + padX,
            item.y + item.height + padY,
        )
        val radius = (mSelectionRect.height() * 0.36f).coerceAtLeast(6f)
        val brightness = mController.config.common.brightnessFactor
        mSelectionFillPaint.color = scaleColorAlpha(
            scaleDanmakuColorRgb(SELECTION_PILL_FILL_COLOR, brightness),
            itemAlpha,
        )
        canvas.drawRoundRect(mSelectionRect, radius, radius, mSelectionFillPaint)
        mSelectionStrokePaint.color = scaleColorAlpha(
            scaleDanmakuColorRgb(SELECTION_PILL_STROKE_COLOR, brightness),
            itemAlpha,
        )
        mSelectionStrokePaint.strokeWidth = (item.height * 0.045f).coerceIn(1.5f, 2.5f)
        canvas.drawRoundRect(mSelectionRect, radius, radius, mSelectionStrokePaint)
    }

    private fun scaleColorAlpha(color: Int, alpha: Int): Int {
        if (alpha >= 255) return color
        val originalAlpha = color ushr 24
        val scaledAlpha = (originalAlpha * alpha + 127) / 255
        return (scaledAlpha shl 24) or (color and 0x00FFFFFF)
    }

    private companion object {
        const val SELECTION_PILL_FILL_COLOR = 0x8A10141C.toInt()
        const val SELECTION_PILL_STROKE_COLOR = 0xCCFFFFFF.toInt()
    }

    private fun wrapData(layer: IRenderLayer, data: DanmakuData): DrawItem<DanmakuData> {
        return mDrawCachePool.acquire(data.drawType).apply {
            layerZIndex = layer.getLayerZIndex()
            bindData(data)
            measure(mController.config)
        }
    }

}
