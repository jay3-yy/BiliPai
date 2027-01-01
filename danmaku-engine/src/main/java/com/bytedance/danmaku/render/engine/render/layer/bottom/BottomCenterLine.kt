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
package com.bytedance.danmaku.render.engine.render.layer.bottom

import com.bytedance.danmaku.render.engine.control.DanmakuController
import com.bytedance.danmaku.render.engine.data.DanmakuData
import com.bytedance.danmaku.render.engine.render.IRenderLayer
import com.bytedance.danmaku.render.engine.render.draw.DrawItem
import com.bytedance.danmaku.render.engine.render.layer.line.BaseRenderLine

/**
 * Created by dss886 on 2019/9/22.
 */
class BottomCenterLine(controller: DanmakuController,
                       private val mLayer: IRenderLayer) : BaseRenderLine(controller, mLayer) {

    override fun onLayoutChanged(width: Float, height: Float, x: Float, y: Float) {
        super.onLayoutChanged(width, height, x, y)
        measureAndLayout()
    }

    override fun addItem(playTime: Long, item: DrawItem<DanmakuData>): Boolean {
        mDrawingItems.takeIf { it.isNotEmpty() }?.get(0)?.let {
            if (it.isPaused) {
                return false
            }
            if (it.showDuration < mConfig.bottom.showTimeMin && item.data?.isLocalPreview != true) {
                return false
            }
            mDrawingItems.clear()
            mLayer.releaseItem(it)
        }
        item.x = (width - item.width) / 2
        item.y = this.y
        item.showTime = playTime
        beginItemTiming(item)
        mDrawingItems.clear()
        mDrawingItems.add(item)
        return true
    }

    fun addPrefilledItem(
        item: DrawItem<DanmakuData>,
        showTimeMs: Long,
        elapsedRealMs: Long,
    ): Boolean {
        if (width <= 0f || mDrawingItems.isNotEmpty() || elapsedRealMs >= mConfig.bottom.showTimeMax) {
            return false
        }
        item.x = (width - item.width) / 2
        item.y = this.y
        item.showTime = showTimeMs
        item.showDuration = elapsedRealMs
        beginItemTiming(item)
        mDrawingItems.add(item)
        return true
    }

    /**
     * Return the duration the item has been showed. The longer the duration, the easier it is
     * to be replaced by new item. If there is no item showing, return the [Long.MAX_VALUE]
     */
    fun getCurrentItemShowDuration(): Long {
        return mDrawingItems.takeIf { it.isNotEmpty() }?.get(0)?.showDuration ?: Long.MAX_VALUE
    }

    override fun typesetting(playTime: Long, isPlaying: Boolean, configChanged: Boolean): Int {
        if (isPlaying) {
            val item = mDrawingItems.takeIf { it.isNotEmpty() }?.get(0) ?: return 0
            item.showDuration += itemElapsedTimeMs(item)
            // remove items that has shown enough time
            if (item.showDuration >= mConfig.bottom.showTimeMax) {
                mLayer.releaseItem(item)
                mDrawingItems.clear()
            }
        }
        if (configChanged) {
            measureAndLayout()
        }
        return mDrawingItems.size
    }

    /**
     * Re-measure and re-layout current drawing items
     */
    private fun measureAndLayout() {
        mDrawingItems.forEach { item ->
            item.measure(mConfig)
            item.y = y
            item.x = (width - item.width) / 2
        }
    }

}
