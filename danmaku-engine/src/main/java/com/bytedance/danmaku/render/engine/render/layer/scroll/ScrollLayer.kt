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
package com.bytedance.danmaku.render.engine.render.layer.scroll

import android.graphics.Canvas
import android.view.MotionEvent
import com.bytedance.danmaku.render.engine.control.ConfigChangeListener
import com.bytedance.danmaku.render.engine.control.DanmakuConfig
import com.bytedance.danmaku.render.engine.control.DanmakuController
import com.bytedance.danmaku.render.engine.control.Events
import com.bytedance.danmaku.render.engine.data.DanmakuData
import com.bytedance.danmaku.render.engine.render.IRenderLayer
import com.bytedance.danmaku.render.engine.render.cache.IDrawCachePool
import com.bytedance.danmaku.render.engine.render.cache.LayerBuffer
import com.bytedance.danmaku.render.engine.render.draw.DrawItem
import com.bytedance.danmaku.render.engine.touch.ITouchDelegate
import com.bytedance.danmaku.render.engine.touch.ITouchTarget
import com.bytedance.danmaku.render.engine.utils.EVENT_DANMAKU_DISMISS
import com.bytedance.danmaku.render.engine.utils.EVENT_DANMAKU_SHOW
import com.bytedance.danmaku.render.engine.utils.LAYER_TYPE_SCROLL
import com.bytedance.danmaku.render.engine.utils.LAYER_Z_INDEX_SCROLL
import java.util.*

/**
 * Created by dss886 on 2018/11/8.
 */
class ScrollLayer : IRenderLayer, ITouchDelegate, ConfigChangeListener {

    private lateinit var mController: DanmakuController
    private lateinit var mCachePool: IDrawCachePool
    private lateinit var mBuffer: LayerBuffer
    private lateinit var mConfig: DanmakuConfig
    private val mLines = ArrayList<ScrollLine>()
    private val mPreDrawItems = ArrayList<DrawItem<DanmakuData>>()
    private var mTotalDanmakuCountInLayer = 0
    private var mWidth = 0
    private var mHeight = 0

    override fun init(controller: DanmakuController, cachePool: IDrawCachePool) {
        mController = controller
        mCachePool = cachePool
        mConfig = mController.config
        mBuffer = LayerBuffer(mConfig, mCachePool, mConfig.scroll.bufferSize, mConfig.scroll.bufferMaxTime)
        mConfig.addListener(this)
    }

    override fun getLayerType(): Int {
        return LAYER_TYPE_SCROLL
    }

    override fun getLayerZIndex(): Int {
        return LAYER_Z_INDEX_SCROLL
    }

    override fun onLayoutSizeChanged(width: Int, height: Int) {
        mWidth = width
        mHeight = height
        configLines()
    }

    override fun addItems(playTime: Long, list: List<DrawItem<DanmakuData>>) {
        mBuffer.addItems(list)
        mBuffer.trimBuffer(playTime)
    }

    override fun addData(
        playTime: Long,
        list: List<DanmakuData>,
        createItem: (DanmakuData) -> DrawItem<DanmakuData>,
    ) = mBuffer.addData(playTime, list, createItem)

    override fun prefillItems(
        playTime: Long,
        list: List<DanmakuData>,
        createItem: (DanmakuData) -> DrawItem<DanmakuData>,
    ) {
        if (mWidth <= 0 || mLines.isEmpty() || list.isEmpty()) return
        val moveTime = mConfig.scroll.moveTime
        if (moveTime <= 0L) return
        val playSpeed = mConfig.common.playSpeed.coerceAtLeast(1)
        val viewportWidth = mWidth.toFloat()
        for (data in list) {
            if (!data.isVisible) continue
            val videoElapsedMs = playTime - data.showAtTime
            if (videoElapsedMs <= 0L) continue
            val elapsedRealMs = videoElapsedMs * 100L / playSpeed
            if (elapsedRealMs <= 0L || elapsedRealMs >= moveTime) continue
            val item = createItem(data)
            val speed = (item.width + viewportWidth) / moveTime.toFloat()
            val timelineX = viewportWidth - speed * elapsedRealMs
            val targetX = if (data.isLocalPreview) {
                timelineX.coerceAtMost(previewStartX(item))
            } else timelineX
            var placed = false
            for (index in 0 until mLines.size) {
                if (mLines[index].addPrefilledItem(item, targetX, data.showAtTime, elapsedRealMs)) {
                    mController.dispatchEventIfObserved(EVENT_DANMAKU_SHOW, item.data)
                    placed = true
                    break
                }
            }
            if (!placed) {
                mCachePool.release(item)
            }
        }
    }

    override fun releaseItem(item: DrawItem<DanmakuData>) {
        mController.dispatchEventIfObserved(EVENT_DANMAKU_DISMISS, item.data)
        mCachePool.release(item)
    }

    override fun typesetting(playTime: Long, isPlaying: Boolean, configChanged: Boolean): Int {
        mBuffer.forEach {
            distributeItemToLines(playTime, it, isPlaying)
        }
        mTotalDanmakuCountInLayer = 0
        for (index in 0 until mLines.size) {
            mTotalDanmakuCountInLayer += mLines[index].typesetting(playTime, isPlaying, configChanged)
        }
        if (configChanged) {
            mBuffer.measureItems()
        }
        return mTotalDanmakuCountInLayer
    }

    override fun drawBounds(canvas: Canvas) {
        mLines.forEach { line ->
            line.drawBounds(canvas)
        }
    }

    override fun getPreDrawItems(): List<DrawItem<DanmakuData>> {
        mPreDrawItems.clear()
        mLines.forEach { line ->
            mPreDrawItems.addAll(line.getPreDrawItems())
        }
        return mPreDrawItems
    }

    override fun forEachDrawingItem(action: (DrawItem<DanmakuData>) -> Unit) {
        for (line in mLines) {
            val items = line.getPreDrawItems()
            for (index in 0 until items.size) {
                action(items[index])
            }
        }
    }

    override fun forEachActiveData(action: (DanmakuData) -> Unit) {
        mBuffer.forEachItem { it.data?.let(action) }
        mLines.forEach { line ->
            line.getPreDrawItems().forEach { it.data?.let(action) }
        }
    }

    override fun clear() {
        mLines.forEach { line ->
            line.clearRender()
        }
        mBuffer.clear()
    }

    override fun findTouchTarget(event: MotionEvent): ITouchTarget? {
        var bestLine: ScrollLine? = null
        var bestDistSq = Float.POSITIVE_INFINITY
        for (line in mLines) {
            val hit = line.findBestHitItem(event.x, event.y) ?: continue
            if (hit.second == 0f) {
                if (line.onTouchEvent(event)) return line
            } else if (hit.second < bestDistSq) {
                bestDistSq = hit.second
                bestLine = line
            }
        }
        val target = bestLine ?: return null
        return if (target.onTouchEvent(event)) target else null
    }

    override fun onConfigChanged(type: Int) {
        when (type) {
            DanmakuConfig.TYPE_SCROLL_LINE_HEIGHT,
            DanmakuConfig.TYPE_SCROLL_LINE_COUNT,
            DanmakuConfig.TYPE_SCROLL_LINE_MARGIN,
            DanmakuConfig.TYPE_SCROLL_MARGIN_TOP -> configLines()
            DanmakuConfig.TYPE_SCROLL_BUFFER_MAX_TIME,
            DanmakuConfig.TYPE_SCROLL_BUFFER_SIZE -> {
                mBuffer.onBufferChanged(mConfig.scroll.bufferSize, mConfig.scroll.bufferMaxTime)
            }
        }
    }

    /**
     * Try add item to lines.
     * Return true if find a line has enough space to add, return false otherwise.
     */
    private fun distributeItemToLines(playTime: Long, item: DrawItem<DanmakuData>, isPlaying: Boolean): Boolean {
        // A paused frame never advances an item from the off-screen entry point.
        val preview = !isPlaying && item.data?.isLocalPreview == true
        for (index in 0 until mLines.size) {
            val line = mLines[index]
            val placed = if (preview) {
                line.addPrefilledItem(item, previewStartX(item), playTime, 0L)
            } else {
                line.addItem(playTime, item)
            }
            if (placed) {
                mController.dispatchEventIfObserved(EVENT_DANMAKU_SHOW, item.data)
                return true
            }
        }
        return false
    }

    private fun previewStartX(item: DrawItem<DanmakuData>): Float =
        (mWidth - item.width).coerceAtLeast(0f)

    private fun configLines() {
        val lineCount = mConfig.scroll.lineCount
        val lineHeight = mConfig.scroll.lineHeight
        val lineSpace = mConfig.scroll.lineMargin
        val marginTop = mConfig.scroll.marginTop
        if (lineCount > mLines.size) {
            for (i in 1..(lineCount - mLines.size)) {
                mLines.add(ScrollLine(mController, this).apply {
                    mController.registerCmdMonitor(this)
                })
            }
        } else if (lineCount < mLines.size) {
            for (i in 1..(mLines.size - lineCount)) {
                mLines.removeAt(mLines.size - 1).let { line ->
                    line.clearRender()
                    mController.unRegisterCmdMonitor(line)
                }
            }
        }
        mLines.forEachIndexed { index, line ->
            line.onLayoutChanged(mWidth.toFloat(), lineHeight, 0F, marginTop + index * (lineSpace + lineHeight))
        }
    }

}
