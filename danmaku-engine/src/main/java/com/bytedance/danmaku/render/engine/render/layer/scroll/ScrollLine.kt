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

import com.bytedance.danmaku.render.engine.control.DanmakuController
import com.bytedance.danmaku.render.engine.data.DanmakuData
import com.bytedance.danmaku.render.engine.render.IRenderLayer
import com.bytedance.danmaku.render.engine.render.draw.DrawItem
import com.bytedance.danmaku.render.engine.render.layer.line.BaseRenderLine

/**
 * Created by dss886 on 2018/11/8.
 */
class ScrollLine(controller: DanmakuController,
                 private val mLayer: IRenderLayer) : BaseRenderLine(controller, mLayer) {

    override fun onLayoutChanged(width: Float, height: Float, x: Float, y: Float) {
        super.onLayoutChanged(width, height, x, y)
        measureAndLayout()
    }

    override fun addItem(playTime: Long, item: DrawItem<DanmakuData>): Boolean {
        // Single pass: block tracks with a paused/selected item and find the rightmost item.
        var rightmost: DrawItem<DanmakuData>? = null
        var rightmostEdge = Float.NEGATIVE_INFINITY
        for (index in 0 until mDrawingItems.size) {
            val existing = mDrawingItems[index]
            if (existing.isPaused) return false
            val edge = existing.x + existing.width
            if (edge > rightmostEdge) {
                rightmostEdge = edge
                rightmost = existing
            }
        }
        if (rightmost != null && !hasEnoughSpace(rightmost, item)) {
            return false
        }
        item.x = this.width
        item.y = this.y
        item.showTime = playTime
        beginItemTiming(item)
        mDrawingItems.add(item)
        return true
    }

    /**
     * Places an already-in-flight danmaku directly at its pre-calculated [targetX] for seek
     * backfill, enforcing non-overlap and catch-up safety against existing items in this line.
     */
    fun addPrefilledItem(
        item: DrawItem<DanmakuData>,
        targetX: Float,
        showTimeMs: Long,
        elapsedRealMs: Long,
    ): Boolean {
        if (width <= 0f || targetX + item.width <= 0f || targetX > width) return false
        val margin = mConfig.scroll.itemMargin
        val moveTime = mConfig.scroll.moveTime.coerceAtLeast(1L)
        val remainingMs = (moveTime - elapsedRealMs).coerceAtLeast(0L)
        val incomingSpeed = getItemSpeed(item)
        for (index in 0 until mDrawingItems.size) {
            val existing = mDrawingItems[index]
            if (existing.isPaused) return false
            // 1. 当前位置不能重叠或间距不足
            val overlapsNow = targetX < existing.x + existing.width + margin &&
                existing.x < targetX + item.width + margin
            if (overlapsNow) return false
            // 2. 追及保护：右侧更晚出发的弹幕不能在离开屏幕前追上左侧更早出发的弹幕
            val existingRemainingMs = (moveTime - existing.showDuration).coerceAtLeast(0L)
            val overlapHorizonMs = minOf(remainingMs, existingRemainingMs)
            val existingSpeed = getItemSpeed(existing)
            if (targetX > existing.x) {
                val gapNow = targetX - (existing.x + existing.width)
                if (incomingSpeed > existingSpeed &&
                    gapNow - (incomingSpeed - existingSpeed) * overlapHorizonMs < margin
                ) {
                    return false
                }
            } else {
                val gapNow = existing.x - (targetX + item.width)
                if (existingSpeed > incomingSpeed &&
                    gapNow - (existingSpeed - incomingSpeed) * overlapHorizonMs < margin
                ) {
                    return false
                }
            }
        }
        item.x = targetX
        item.y = this.y
        item.showTime = showTimeMs
        item.showDuration = elapsedRealMs
        beginItemTiming(item)
        mDrawingItems.add(item)
        return true
    }

    /**
     * Do the typesetting work
     * @param isPlaying move item forward if is playing
     * @param configChanged need to re-measure and re-layout items if config changed
     */
    override fun typesetting(playTime: Long, isPlaying: Boolean, configChanged: Boolean): Int {
        if (isPlaying) {
            // Single-pass in-place compaction: advance items and evict offscreen ones with zero iterator allocations.
            val size = mDrawingItems.size
            var write = 0
            for (read in 0 until size) {
                val item = mDrawingItems[read]
                val elapsedMs = itemElapsedTimeMs(item)
                item.x -= getItemSpeed(item) * elapsedMs
                item.showDuration += elapsedMs
                if (item.x + item.width <= 0f) {
                    mLayer.releaseItem(item)
                } else {
                    if (write != read) mDrawingItems[write] = item
                    write++
                }
            }
            if (write < size) {
                mDrawingItems.subList(write, size).clear()
            }
        }

        if (configChanged) {
            measureAndLayout()
        }
        return mDrawingItems.size
    }

    private fun hasEnoughSpace(item: DrawItem<DanmakuData>, newItem: DrawItem<DanmakuData>): Boolean {
        val nowSpace = width - item.x - item.width
        if (nowSpace < mConfig.scroll.itemMargin) {
            return false
        }
        val speed = getItemSpeed(item)
        val newSpeed = getItemSpeed(newItem)
        return if (speed >= newSpeed) true else {
            nowSpace - (newSpeed - speed) * mConfig.scroll.moveTime >= mConfig.scroll.itemMargin
        }
    }

    private fun getItemSpeed(item: DrawItem<DanmakuData>): Float {
        return (item.width + width) / mConfig.scroll.moveTime
    }

    /**
     * Re-measure and re-layout current drawing items
     */
    private fun measureAndLayout() {
        var lastItem: DrawItem<DanmakuData>? = null
        var lastWidthDiff = 0F
        for (index in 0 until mDrawingItems.size) {
            val item = mDrawingItems[index]
            item.y = y
            val oldWidth = item.width
            item.measure(mConfig)
            val prev = lastItem
            // if width of the last item increased, check whether there is enough space
            if (lastWidthDiff > 0 && prev != null && !hasEnoughSpace(prev, item)) {
                item.x += lastWidthDiff
            }
            lastItem = item
            lastWidthDiff = item.width - oldWidth
        }
    }
}
