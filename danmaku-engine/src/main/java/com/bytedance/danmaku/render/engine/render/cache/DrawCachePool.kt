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
package com.bytedance.danmaku.render.engine.render.cache

import androidx.collection.SparseArrayCompat
import androidx.core.util.Pools
import com.bytedance.danmaku.render.engine.data.DanmakuData
import com.bytedance.danmaku.render.engine.render.draw.DrawItem
import com.bytedance.danmaku.render.engine.render.draw.IDrawItemFactory
import com.bytedance.danmaku.render.engine.utils.DRAW_TYPE_UNDEFINE

/**
 * Created by dss886 on 2019-08-15.
 * Cache Pools for multi-type DrawItem.
 */
class DrawCachePool : IDrawCachePool {

    private val mCachedPool = SparseArrayCompat<Pools.SimplePool<DrawItem<DanmakuData>>>()
    private val mFactoryMap = SparseArrayCompat<IDrawItemFactory>()

    fun registerFactory(factory: IDrawItemFactory) {
        mFactoryMap.put(factory.getDrawType(), factory)
    }

    override fun acquire(drawType: Int): DrawItem<DanmakuData> {
        if (drawType == DRAW_TYPE_UNDEFINE) {
            throw IllegalArgumentException("drawType is DRAW_TYPE_UNDEFINE! Did you forget to " +
                    "define the drawType in your custom DanmakuData?")
        }
        var pool = mCachedPool[drawType]
        if (pool == null) {
            pool = Pools.SimplePool(POOL_CAPACITY)
            mCachedPool.put(drawType, pool)
        }
        @Suppress("UNCHECKED_CAST")
        return pool.acquire()
            ?: mFactoryMap[drawType]?.generateDrawItem() as? DrawItem<DanmakuData>
            ?: throw IllegalArgumentException("Unknown drawType=${drawType}, did you forget to " +
                    "register your custom DanmakuFactory?")
    }

    override fun release(item: DrawItem<DanmakuData>) {
        var pool = mCachedPool[item.getDrawType()]
        if (pool == null) {
            pool = Pools.SimplePool(POOL_CAPACITY)
            mCachedPool.put(item.getDrawType(), pool)
        }
        pool.release(item.apply { recycle() })
    }

    override fun clear() {
        for (index in 0 until mCachedPool.size()) {
            val pool = mCachedPool.valueAt(index)
            while (pool.acquire() != null) {
                // Drain cached DrawItems so recycled RenderNode/Paint references can be collected.
            }
        }
        mCachedPool.clear()
    }

    private companion object {
        // Dense multi-track bursts routinely exceed 64 active items; trimCachePool()/stop()
        // still drains the pool on window replacement or playback stop.
        const val POOL_CAPACITY = 192
    }
}
