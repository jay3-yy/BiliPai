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
package com.bytedance.danmaku.render.engine.data

import android.os.Looper
import android.os.SystemClock
import androidx.annotation.UiThread
import com.bytedance.danmaku.render.engine.render.sortOnlyIfOutOfOrder
import com.bytedance.danmaku.render.engine.render.draw.mask.MaskData
import com.bytedance.danmaku.render.engine.control.DanmakuConfig
import com.bytedance.danmaku.render.engine.control.DanmakuController
import com.bytedance.danmaku.render.engine.render.cache.LayerBuffer
import kotlin.math.max
import com.bytedance.danmaku.render.engine.utils.LAYER_TYPE_MASK
import java.util.function.LongSupplier

private fun isMainThreadOrNoAndroidLooper(): Boolean {
    val mainLooper = try {
        Looper.getMainLooper()
    } catch (_: Throwable) {
        null
    } ?: return true
    return Looper.myLooper() === mainLooper
}

/**
 * Created by dss886 on 2018/11/6.
 * DataManager is the timeline controller for the danmakus
 */
class DataManager(
    private val mConfig: DanmakuConfig,
    private val clockMs: () -> Long = { SystemClock.uptimeMillis() },
    private val canQueryPositionProviderOnCurrentThread: () -> Boolean = ::isMainThreadOrNoAndroidLooper,
) {
    constructor(controller: DanmakuController) : this(controller.config)

    // The upstream implementation used LinkedList but indexed it from the frame loop.
    // ArrayList keeps cursor access O(1) for long timelines.
    private val mList = ArrayList<DanmakuData>()
    private val mQueryList = ArrayList<DanmakuData>()
    /**
     * The next playing or paused frame drains these items exactly once.
     * Even so, there is no guarantee that them will be displayed 100%,
     * as the render layers will discard data when the amount of data is too large.
     * See [LayerBuffer]
     */
    private val mFakeList = ArrayList<DanmakuData>()
    private val pausedPreviews = HashSet<DanmakuData>()
    private val mMaskQueryList = ArrayList<DanmakuData>()
    private val mMasks = ArrayList<DanmakuData>()
    private var mMaskIndex = 0
    private val timeOrder = compareBy(DanmakuData::showAtTime)

    private data class PlaybackAnchor(
        val playTimeMs: Long,
        val wallTimeMs: Long,
        val epoch: Long,
    )

    @Volatile
    private var mIsPlaying = false
    private var mCurrentIndex = 0
    private var mStartPlayTime = 0L
    private var mStartTimestamp = 0L
    private var mCurrentPlayTime = 0L
    private var mPlaySpeed = mConfig.common.playSpeed
    @Volatile
    private var mPositionProvider: LongSupplier? = null
    @Volatile
    private var mAnchorEpoch: Long = 0L
    @Volatile
    private var mPendingAnchor: PlaybackAnchor? = null

    fun hasPlaybackPositionProvider(): Boolean = mPositionProvider != null

    /**
     * 仅在主线程触发：无锁采样外部播放器位置锚点，供后台弹幕渲染线程在下一帧
     * 消费并平滑外推时间轴，避免渲染线程持锁绘制时阻塞主线程。
     */
    @UiThread
    fun refreshPlaybackAnchorFromProvider() {
        val provider = mPositionProvider ?: return
        if (!mIsPlaying || !canQueryPositionProviderOnCurrentThread()) return
        val epoch = mAnchorEpoch
        val anchored = provider.asLong.coerceAtLeast(0L)
        val sampledAt = clockMs()
        if (mIsPlaying && mAnchorEpoch == epoch) {
            mPendingAnchor = PlaybackAnchor(anchored, sampledAt, epoch)
        }
    }

    @UiThread
    fun setPlaybackPositionProvider(provider: LongSupplier?) {
        if (mPositionProvider === provider) return
        // Preserve the last authoritative position when an owner detaches.
        queryPlayTime()
        mAnchorEpoch++
        mPendingAnchor = null
        mPositionProvider = provider
        mStartPlayTime = mCurrentPlayTime
        mStartTimestamp = clockMs()
    }

    @UiThread
    fun setData(dataList: List<DanmakuData>) {
        // A replacement timeline owns replay, including any locally cached sends.
        mFakeList.clear()
        pausedPreviews.clear()
        mList.clear()
        mMasks.clear()
        for (item in dataList) {
            if (item.layerType == LAYER_TYPE_MASK) mMasks.add(item) else mList.add(item)
        }
        sortOnlyIfOutOfOrder(mList, timeOrder)
        sortOnlyIfOutOfOrder(mMasks, timeOrder)
        mCurrentIndex = lowerBound(mCurrentPlayTime)
        mMaskIndex = maskIndexForTime(mCurrentPlayTime)
    }

    @UiThread
    fun appendData(dataList: List<DanmakuData>) {
        if (dataList.isEmpty()) return
        var previousTextTime = mList.lastOrNull()?.showAtTime ?: Long.MIN_VALUE
        var previousMaskTime = mMasks.lastOrNull()?.showAtTime ?: Long.MIN_VALUE
        var textOutOfOrder = false
        var masksOutOfOrder = false
        var needsReindex = false
        for (item in dataList) {
            if (item.layerType == LAYER_TYPE_MASK) {
                masksOutOfOrder = masksOutOfOrder || item.showAtTime < previousMaskTime
                previousMaskTime = item.showAtTime
                mMasks.add(item)
            } else {
                textOutOfOrder = textOutOfOrder || item.showAtTime < previousTextTime
                needsReindex = needsReindex || item.showAtTime < mCurrentPlayTime
                previousTextTime = item.showAtTime
                mList.add(item)
            }
        }
        // Chronological segment/live appends do not rescan the retained timeline.
        if (textOutOfOrder) mList.sortWith(timeOrder)
        if (masksOutOfOrder) {
            mMasks.sortWith(timeOrder)
            mMaskIndex = maskIndexForTime(mCurrentPlayTime)
        }
        if (needsReindex) mCurrentIndex = lowerBound(mCurrentPlayTime)
    }

    /** Updating mask prefetch must not copy, sort or reset the ordinary timeline. */
    @UiThread
    fun replaceMasks(dataList: List<DanmakuData>, playTime: Long) {
        mMasks.clear()
        mMasks.addAll(dataList)
        sortOnlyIfOutOfOrder(mMasks, timeOrder)
        mMaskIndex = maskIndexForTime(playTime)
    }

    /** Explicit seeks reset both cursors; soft sync never replays consumed ordinary items. */
    @UiThread
    fun seekTo(playTime: Long) {
        mAnchorEpoch++
        mPendingAnchor = null
        mStartPlayTime = max(0, playTime)
        mCurrentPlayTime = mStartPlayTime
        mStartTimestamp = clockMs()
        mCurrentIndex = lowerBound(mCurrentPlayTime)
        mMaskIndex = maskIndexForTime(mCurrentPlayTime)
    }

    /**
     * Removes already-consumed history while preserving the active render layers and clock.
     * This is used by unbounded live streams to keep memory independent of stream duration.
     */
    @UiThread
    fun discardBefore(playTime: Long) {
        val firstRetained = lowerBound(playTime)
        if (firstRetained > 0) {
            mList.subList(0, firstRetained).clear()
            mCurrentIndex = (mCurrentIndex - firstRetained).coerceAtLeast(0)
        }
        val firstMaskRetained = maskIndexForTime(playTime)
        if (firstMaskRetained > 0) {
            mMasks.subList(0, firstMaskRetained).clear()
            mMaskIndex = (mMaskIndex - firstMaskRetained).coerceAtLeast(0)
        }
    }

    @UiThread
    fun addFakeData(data: DanmakuData) {
        mFakeList.add(data)
    }

    @UiThread
    fun getData() : List<DanmakuData>{
        return mList
    }

    @UiThread
    internal fun getFakeData(): List<DanmakuData> = mFakeList

    @UiThread
    fun onPlay(playTime: Long) {
        mIsPlaying = true
        seekTo(playTime)
    }

    /**
     * Corrects small clock drift without replaying consumed data or touching render layers.
     * Large jumps continue to use the explicit seek path.
     */
    @UiThread
    fun synchronizePlayTime(playTime: Long) {
        mAnchorEpoch++
        mPendingAnchor = null
        val safePlayTime = max(0, playTime)
        mStartPlayTime = safePlayTime
        mStartTimestamp = clockMs()
        mCurrentPlayTime = safePlayTime
        mCurrentIndex = max(mCurrentIndex, lowerBound(safePlayTime))
        mMaskIndex = maskIndexForTime(safePlayTime)
    }

    @UiThread
    fun onPlaySpeedChanged() {
        val now = clockMs()
        // Config already contains the new speed. Settle the unsampled interval using
        // the previous speed, even when the blank renderer has not drawn for seconds.
        if (mIsPlaying) {
            val provider = mPositionProvider
            mCurrentPlayTime = if (provider != null && canQueryPositionProviderOnCurrentThread()) {
                provider.asLong.coerceAtLeast(0L)
            } else {
                playTimeAt(now)
            }
        }
        mStartPlayTime = mCurrentPlayTime
        mStartTimestamp = now
        mPlaySpeed = mConfig.common.playSpeed
    }

    fun queryPlayTime(): Long {
        if (!mIsPlaying) {
            return mCurrentPlayTime
        }
        val now = clockMs()
        val provider = mPositionProvider
        mCurrentPlayTime = if (provider != null && canQueryPositionProviderOnCurrentThread()) {
            mPendingAnchor = null
            val anchored = provider.asLong.coerceAtLeast(0L)
            // 主线程每次读取播放器位置时同步刷新锚点，后台渲染线程则基于该锚点平滑外推。
            mStartPlayTime = anchored
            mStartTimestamp = now
            anchored
        } else {
            val anchor = mPendingAnchor
            if (anchor != null) {
                mPendingAnchor = null
                if (anchor.epoch == mAnchorEpoch) {
                    mStartPlayTime = anchor.playTimeMs
                    mStartTimestamp = anchor.wallTimeMs
                }
            }
            playTimeAt(now)
        }
        return mCurrentPlayTime
    }

    private fun playTimeAt(now: Long): Long =
        mStartPlayTime + ((now - mStartTimestamp) * mPlaySpeed / 100.0).toLong()

    @UiThread
    internal fun queryPausedPreviews(): List<DanmakuData> {
        mQueryList.clear()
        if (mFakeList.isNotEmpty()) {
            mQueryList.addAll(mFakeList)
            mFakeList.clear()
        }
        // Backfill stops strictly before the playhead. A replacement timeline can
        // contain local sends exactly at it, interleaved with unconsumed ordinary text.
        var index = mCurrentIndex
        while (index < mList.size) {
            val item = mList[index++]
            if (item.showAtTime != mCurrentPlayTime) break
            if (item.isLocalPreview && pausedPreviews.add(item)) mQueryList.add(item)
        }
        return mQueryList
    }

    internal fun clearPausedPreviews() = pausedPreviews.clear()

    @UiThread
    fun queryDanmaku(): List<DanmakuData> {
        if (!mIsPlaying) {
            return mQueryList.apply { clear() }
        }
        mQueryList.clear()
        mQueryList.addAll(mFakeList)
        mFakeList.clear()
        while (true) {
            if (mCurrentIndex < 0 || mCurrentIndex >= mList.size) {
                break
            }
            val item = mList[mCurrentIndex]
            if (item.showAtTime > mCurrentPlayTime) {
                break
            }
            if (!item.isLocalPreview || item !in pausedPreviews) mQueryList.add(item)
            mCurrentIndex++
        }
        if (pausedPreviews.isNotEmpty() && pausedPreviews.first().showAtTime < mCurrentPlayTime) {
            pausedPreviews.clear()
        }
        mQueryList.addAll(queryMasks(mCurrentPlayTime))
        return mQueryList
    }

    @UiThread
    fun queryMasks(playTime: Long): List<DanmakuData> {
        mMaskQueryList.clear()
        while (mMaskIndex < mMasks.size && mMasks[mMaskIndex].showAtTime <= playTime) {
            mMaskQueryList.add(mMasks[mMaskIndex++])
        }
        return mMaskQueryList
    }

    /**
     * Queries items whose `showAtTime` falls inside `[playTime - maxLookBehindMs, playTime)`
     * so seek / hard-resync immediately populates active in-flight danmakus instead of showing
     * a blank screen until future items arrive from the screen edge.
     */
    @UiThread
    fun queryActiveBackfill(
        playTime: Long,
        maxLookBehindMs: Long,
        maxCount: Int = 96,
    ): List<DanmakuData> {
        if (playTime <= 0L || maxLookBehindMs <= 0L || maxCount <= 0 || mList.isEmpty()) {
            return emptyList()
        }
        val windowStart = (playTime - maxLookBehindMs).coerceAtLeast(0L)
        val startIndex = lowerBound(windowStart)
        val endIndex = lowerBound(playTime)
        if (endIndex <= startIndex) return emptyList()
        val total = endIndex - startIndex
        val result = ArrayList<DanmakuData>(minOf(total, maxCount))
        if (total <= maxCount) {
            for (index in startIndex until endIndex) {
                result.add(mList[index])
            }
        } else {
            // 均匀抽样覆盖整个在途时间窗，让左中右屏均有自然分布且不超时。
            val step = total.toDouble() / maxCount.toDouble()
            for (slot in 0 until maxCount) {
                val index = (startIndex + (slot * step).toInt()).coerceIn(startIndex, endIndex - 1)
                result.add(mList[index])
            }
        }
        return result
    }

    @UiThread
    fun getRemainDanmakuCount(): Int {
        return mList.size - mCurrentIndex + mMasks.size - mMaskIndex
    }

    @UiThread
    fun nextDanmakuShowAfter(includeMask: Boolean = true): Long {
        val nextText = mList.getOrNull(mCurrentIndex)?.showAtTime
        val nextMask = if (includeMask) mMasks.getOrNull(mMaskIndex)?.showAtTime else null
        val next = when {
            nextText == null -> nextMask
            nextMask == null -> nextText
            else -> minOf(nextText, nextMask)
        }
        return next?.minus(mCurrentPlayTime) ?: -1L
    }

    @UiThread
    fun onPause() {
        queryPlayTime()
        mAnchorEpoch++
        mPendingAnchor = null
        mIsPlaying = false
    }

    @UiThread
    fun onStop() {
        mAnchorEpoch++
        mPendingAnchor = null
        mIsPlaying = false
        mList.clear()
        mMasks.clear()
        mMaskQueryList.clear()
        mMaskIndex = 0
        mQueryList.clear()
        mFakeList.clear()
        pausedPreviews.clear()
        mCurrentIndex = 0
        mStartPlayTime = 0L
        mStartTimestamp = 0L
        mCurrentPlayTime = 0L
    }

    private fun maskIndexForTime(playTime: Long): Int {
        val next = lowerBound(mMasks, playTime)
        val previous = mMasks.getOrNull(next - 1) as? MaskData
        return if (previous != null && previous.end >= playTime) next - 1 else next
    }

    private fun lowerBound(playTime: Long): Int = lowerBound(mList, playTime)

    private fun lowerBound(items: List<DanmakuData>, playTime: Long): Int {
        var low = 0
        var high = items.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (items[middle].showAtTime < playTime) low = middle + 1 else high = middle
        }
        return low
    }

}
