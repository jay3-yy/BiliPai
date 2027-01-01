package com.android.purebilibili.danmaku.engine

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
import com.bytedance.danmaku.render.engine.render.layer.line.BaseRenderLine
import com.bytedance.danmaku.render.engine.touch.ITouchDelegate
import com.bytedance.danmaku.render.engine.touch.ITouchTarget
import com.bytedance.danmaku.render.engine.utils.EVENT_DANMAKU_DISMISS
import com.bytedance.danmaku.render.engine.utils.EVENT_DANMAKU_SHOW
import java.util.LinkedList

internal const val REVERSE_LAYER_TYPE = DANMAKU_LAYER_REVERSE
private const val REVERSE_LAYER_Z_INDEX = 1050

/** Mode-6 track moving from left to right. */
internal class ReverseScrollLayer : IRenderLayer, ITouchDelegate, ConfigChangeListener {
    private lateinit var controller: DanmakuController
    private lateinit var cachePool: IDrawCachePool
    private lateinit var buffer: LayerBuffer
    private lateinit var config: DanmakuConfig
    private val lines = ArrayList<ReverseScrollLine>()
    private val preDrawItems = ArrayList<DrawItem<DanmakuData>>()
    private var width = 0
    private var height = 0

    override fun init(controller: DanmakuController, cachePool: IDrawCachePool) {
        this.controller = controller
        this.cachePool = cachePool
        config = controller.config
        buffer = LayerBuffer(config, cachePool, config.scroll.bufferSize, config.scroll.bufferMaxTime)
        config.addListener(this)
    }

    override fun getLayerType(): Int = REVERSE_LAYER_TYPE

    override fun getLayerZIndex(): Int = REVERSE_LAYER_Z_INDEX

    override fun onLayoutSizeChanged(width: Int, height: Int) {
        this.width = width
        this.height = height
        configureLines()
    }

    override fun addItems(playTime: Long, list: List<DrawItem<DanmakuData>>) {
        buffer.addItems(list)
        buffer.trimBuffer(playTime)
    }

    override fun addData(
        playTime: Long,
        list: List<DanmakuData>,
        createItem: (DanmakuData) -> DrawItem<DanmakuData>,
    ) = buffer.addData(playTime, list, createItem)

    override fun prefillItems(
        playTime: Long,
        list: List<DanmakuData>,
        createItem: (DanmakuData) -> DrawItem<DanmakuData>,
    ) {
        if (width <= 0 || lines.isEmpty() || list.isEmpty()) return
        val moveTime = config.scroll.moveTime
        if (moveTime <= 0L) return
        val playSpeed = config.common.playSpeed.coerceAtLeast(1)
        val viewportWidth = width.toFloat()
        for (data in list) {
            if (!data.isVisible) continue
            val videoElapsedMs = playTime - data.showAtTime
            if (videoElapsedMs <= 0L) continue
            val elapsedRealMs = videoElapsedMs * 100L / playSpeed
            if (elapsedRealMs <= 0L || elapsedRealMs >= moveTime) continue
            val item = createItem(data)
            val speed = (item.width + viewportWidth) / moveTime.toFloat()
            val targetX = -item.width + speed * elapsedRealMs
            var placed = false
            for (index in 0 until lines.size) {
                if (lines[index].addPrefilledItem(item, targetX, data.showAtTime, elapsedRealMs)) {
                    controller.dispatchEventIfObserved(EVENT_DANMAKU_SHOW, item.data)
                    placed = true
                    break
                }
            }
            if (!placed) {
                cachePool.release(item)
            }
        }
    }

    override fun releaseItem(item: DrawItem<DanmakuData>) {
        controller.dispatchEventIfObserved(EVENT_DANMAKU_DISMISS, item.data)
        cachePool.release(item)
    }

    override fun typesetting(playTime: Long, isPlaying: Boolean, configChanged: Boolean): Int {
        buffer.forEach { item ->
            var accepted = false
            for (index in 0 until lines.size) {
                if (lines[index].addItem(playTime, item)) {
                    controller.dispatchEventIfObserved(EVENT_DANMAKU_SHOW, item.data)
                    accepted = true
                    break
                }
            }
            accepted
        }
        if (configChanged) buffer.measureItems()
        var total = 0
        for (index in 0 until lines.size) {
            total += lines[index].typesetting(playTime, isPlaying, configChanged)
        }
        return total
    }

    override fun drawBounds(canvas: Canvas) = lines.forEach { it.drawBounds(canvas) }

    override fun getPreDrawItems(): List<DrawItem<DanmakuData>> {
        preDrawItems.clear()
        lines.forEach { preDrawItems.addAll(it.getPreDrawItems()) }
        return preDrawItems
    }

    override fun forEachDrawingItem(action: (DrawItem<DanmakuData>) -> Unit) {
        for (line in lines) {
            val items = line.getPreDrawItems()
            for (index in 0 until items.size) {
                action(items[index])
            }
        }
    }

    override fun forEachActiveData(action: (DanmakuData) -> Unit) {
        buffer.forEachItem { it.data?.let(action) }
        lines.forEach { line ->
            line.getPreDrawItems().forEach { it.data?.let(action) }
        }
    }

    override fun clear() {
        lines.forEach { it.clearRender() }
        buffer.clear()
    }

    override fun findTouchTarget(event: MotionEvent): ITouchTarget? {
        var bestLine: ReverseScrollLine? = null
        var bestDistSq = Float.POSITIVE_INFINITY
        for (line in lines) {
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
            DanmakuConfig.TYPE_SCROLL_MARGIN_TOP -> configureLines()
            DanmakuConfig.TYPE_SCROLL_BUFFER_MAX_TIME,
            DanmakuConfig.TYPE_SCROLL_BUFFER_SIZE ->
                buffer.onBufferChanged(config.scroll.bufferSize, config.scroll.bufferMaxTime)
        }
    }

    private fun configureLines() {
        val lineCount = config.scroll.lineCount
        while (lines.size < lineCount) {
            lines += ReverseScrollLine(controller, this).also(controller::registerCmdMonitor)
        }
        while (lines.size > lineCount) {
            lines.removeAt(lines.lastIndex).also { line ->
                line.clearRender()
                controller.unRegisterCmdMonitor(line)
            }
        }
        lines.forEachIndexed { index, line ->
            line.onLayoutChanged(
                width.toFloat(),
                config.scroll.lineHeight,
                0f,
                config.scroll.marginTop + index * (config.scroll.lineMargin + config.scroll.lineHeight)
            )
        }
    }
}

private class ReverseScrollLine(
    controller: DanmakuController,
    layer: IRenderLayer
) : BaseRenderLine(controller, layer) {
    override fun onLayoutChanged(width: Float, height: Float, x: Float, y: Float) {
        super.onLayoutChanged(width, height, x, y)
        measureAndLayout()
    }

    override fun addItem(playTime: Long, item: DrawItem<DanmakuData>): Boolean {
        var leftmost: DrawItem<DanmakuData>? = null
        var leftmostX = Float.POSITIVE_INFINITY
        for (index in 0 until mDrawingItems.size) {
            val existing = mDrawingItems[index]
            if (existing.isPaused) return false
            if (existing.x < leftmostX) {
                leftmostX = existing.x
                leftmost = existing
            }
        }
        if (leftmost != null && !hasEnoughSpace(leftmost, item)) return false
        item.x = -item.width
        item.y = y
        item.showTime = playTime
        beginItemTiming(item)
        mDrawingItems += item
        return true
    }

    fun addPrefilledItem(
        item: DrawItem<DanmakuData>,
        targetX: Float,
        showTimeMs: Long,
        elapsedRealMs: Long,
    ): Boolean {
        if (width <= 0f || targetX >= width || targetX + item.width <= 0f) return false
        val margin = mConfig.scroll.itemMargin
        for (index in 0 until mDrawingItems.size) {
            val existing = mDrawingItems[index]
            if (existing.isPaused) return false
            val overlapsNow = targetX < existing.x + existing.width + margin &&
                existing.x < targetX + item.width + margin
            if (overlapsNow) return false
        }
        item.x = targetX
        item.y = y
        item.showTime = showTimeMs
        item.showDuration = elapsedRealMs
        beginItemTiming(item)
        mDrawingItems += item
        return true
    }

    override fun typesetting(playTime: Long, isPlaying: Boolean, configChanged: Boolean): Int {
        if (isPlaying) {
            val size = mDrawingItems.size
            var write = 0
            for (read in 0 until size) {
                val item = mDrawingItems[read]
                val elapsedMs = itemElapsedTimeMs(item)
                item.x += itemSpeed(item) * elapsedMs
                item.showDuration += elapsedMs
                if (item.x >= width) {
                    super.clearRenderItem(item)
                } else {
                    if (write != read) mDrawingItems[write] = item
                    write++
                }
            }
            if (write < size) {
                mDrawingItems.subList(write, size).clear()
            }
        }
        if (configChanged) measureAndLayout()
        return mDrawingItems.size
    }

    private fun hasEnoughSpace(previous: DrawItem<DanmakuData>, incoming: DrawItem<DanmakuData>): Boolean {
        val space = previous.x
        if (space < mConfig.scroll.itemMargin) return false
        val previousSpeed = itemSpeed(previous)
        val incomingSpeed = itemSpeed(incoming)
        return previousSpeed >= incomingSpeed ||
            space - (incomingSpeed - previousSpeed) * mConfig.scroll.moveTime >= mConfig.scroll.itemMargin
    }

    private fun itemSpeed(item: DrawItem<DanmakuData>): Float =
        (item.width + width) / mConfig.scroll.moveTime

    private fun measureAndLayout() {
        mDrawingItems.forEach { item ->
            item.y = y
            item.measure(mConfig)
        }
    }
}
