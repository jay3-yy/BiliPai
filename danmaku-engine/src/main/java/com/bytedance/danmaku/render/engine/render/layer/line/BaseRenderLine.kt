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
package com.bytedance.danmaku.render.engine.render.layer.line

import android.graphics.*
import android.view.MotionEvent
import com.bytedance.danmaku.render.engine.control.DanmakuCommand
import com.bytedance.danmaku.render.engine.control.DanmakuController
import com.bytedance.danmaku.render.engine.control.Events
import com.bytedance.danmaku.render.engine.control.ICommandMonitor
import com.bytedance.danmaku.render.engine.data.DanmakuData
import com.bytedance.danmaku.render.engine.render.IRenderLayer
import com.bytedance.danmaku.render.engine.render.draw.DrawItem
import com.bytedance.danmaku.render.engine.touch.ITouchTarget
import com.bytedance.danmaku.render.engine.touch.drawItemHitDistanceSquared
import com.bytedance.danmaku.render.engine.utils.CMD_PAUSE_ITEM
import com.bytedance.danmaku.render.engine.utils.CMD_REMEASURE_ITEM
import com.bytedance.danmaku.render.engine.utils.CMD_RESUME_ITEM
import com.bytedance.danmaku.render.engine.utils.EVENT_DANMAKU_REMEASURE
import java.util.*

/**
 * Created by dss886 on 2019/9/22.
 */
abstract class BaseRenderLine(private val mController: DanmakuController,
                              private val mLayer: IRenderLayer): IRenderLine, ITouchTarget, ICommandMonitor {

    protected val mConfig = mController.config
    protected val mDrawingItems = ArrayList<DrawItem<DanmakuData>>()

    protected fun beginItemTiming(item: DrawItem<DanmakuData>) {
        item.lastRenderTimeMs = mController.renderTimeMs
    }

    /** Update even individually paused items so they never catch up their paused interval. */
    protected fun itemElapsedTimeMs(item: DrawItem<DanmakuData>): Long {
        val now = mController.renderTimeMs
        val elapsed = (now - item.lastRenderTimeMs).coerceAtLeast(0L)
        item.lastRenderTimeMs = now
        return if (item.isPaused) 0L else elapsed
    }

    private val mBoundsPaint: Paint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    }
    private var mCurrentTouchItem: DrawItem<DanmakuData>? = null
    private var mClickPositionRect = RectF()
    private var mClickPoint = PointF()

    var width: Float = 0F
    var height: Float = 0F
    @Suppress("MemberVisibilityCanBePrivate")
    var x: Float = 0F
    var y: Float = 0F

    override fun onLayoutChanged(width: Float, height: Float, x: Float, y: Float) {
        if (this.width > 0f && width != this.width) {
            val widthRatio = width / this.width
            mDrawingItems.forEach { item -> item.x *= widthRatio }
        }
        this.width = width
        this.height = height
        this.x = x
        this.y = y
    }

    override fun clearRender() {
        mDrawingItems.forEach {
            mLayer.releaseItem(it)
        }
        mDrawingItems.clear()
    }

    /** Release a single item while a custom line owns iterator removal. */
    protected fun clearRenderItem(item: DrawItem<DanmakuData>) {
        mLayer.releaseItem(item)
    }

    override fun getPreDrawItems(): List<DrawItem<DanmakuData>> {
        return mDrawingItems
    }

    override fun drawBounds(canvas: Canvas) {
        mBoundsPaint.color = Color.argb(50, 0, 255, 0)
        mBoundsPaint.style = Paint.Style.FILL
        canvas.drawRect(x, y, x + width, y + height, mBoundsPaint)
    }

    internal fun findBestHitItem(pointX: Float, pointY: Float): Pair<DrawItem<DanmakuData>, Float>? {
        var bestItem: DrawItem<DanmakuData>? = null
        var bestDistSq = Float.POSITIVE_INFINITY
        for (index in mDrawingItems.size - 1 downTo 0) {
            val item = mDrawingItems[index]
            val distSq = drawItemHitDistanceSquared(item, pointX, pointY)
            if (distSq == 0f) {
                return item to 0f
            }
            if (distSq < bestDistSq) {
                bestDistSq = distSq
                bestItem = item
            }
        }
        return bestItem?.let { it to bestDistSq }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                mCurrentTouchItem = findBestHitItem(event.x, event.y)?.first
                return mCurrentTouchItem != null
            }
            MotionEvent.ACTION_UP -> {
                val item = mCurrentTouchItem
                mCurrentTouchItem = null
                if (item != null) {
                    if (!item.isVisible) return false
                    if (touchValidate(event, item)) {
                        handleItemClick(item, event.x, event.y)
                    }
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                mCurrentTouchItem = null
                return false
            }
        }
        return false
    }

    /**
     * Do not handle click if touch event is out of item area
     */
    private fun touchValidate(event: MotionEvent, item: DrawItem<DanmakuData>): Boolean {
        return drawItemHitDistanceSquared(item, event.x, event.y).isFinite()
    }

    open fun handleItemClick(item: DrawItem<DanmakuData>, upX: Float, upY: Float) {
        if (!item.isVisible) return
        mController.itemClickListener?.let { listener ->
            item.data?.let { danmaku ->
                listener.onDanmakuClick(danmaku, mClickPositionRect.apply {
                    left = item.x
                    top = item.y
                    right = item.x + item.width
                    bottom = item.y + item.height
                }, mClickPoint.apply {
                    x = upX
                    y = upY
                })
            }
        }
    }

    override fun onCommand(cmd: DanmakuCommand) {
        when (cmd.what) {
            CMD_PAUSE_ITEM -> cmd.data?.let { pauseItem(it) }
            CMD_RESUME_ITEM -> cmd.data?.let { resumeItem(it) }
            CMD_REMEASURE_ITEM -> cmd.data?.let { measureItem(it) }
        }
    }

    private fun pauseItem(data: DanmakuData) {
        for (index in 0 until mDrawingItems.size) {
            val item = mDrawingItems[index]
            if (item.data == data) {
                item.lastRenderTimeMs = mController.renderTimeMs
                item.isPaused = true
            }
        }
    }

    private fun resumeItem(data: DanmakuData) {
        for (index in 0 until mDrawingItems.size) {
            val item = mDrawingItems[index]
            if (item.data == data) {
                item.lastRenderTimeMs = mController.renderTimeMs
                item.isPaused = false
            }
        }
    }

    private fun measureItem(data: DanmakuData) {
        for (index in 0 until mDrawingItems.size) {
            val item = mDrawingItems[index]
            if (item.data == data) {
                item.bindData(data)
                item.measure(mConfig)
                mController.dispatchEventIfObserved(
                    EVENT_DANMAKU_REMEASURE,
                    data,
                    mClickPositionRect.apply {
                        left = item.x
                        top = item.y
                        right = item.x + item.width
                        bottom = item.y + item.height
                    },
                )
            }
        }
    }

}
