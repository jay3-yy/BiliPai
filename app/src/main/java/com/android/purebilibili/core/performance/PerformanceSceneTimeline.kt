package com.android.purebilibili.core.performance

internal data class PerformanceScene(
    val page: String,
    val interaction: String,
    val homeSignals: List<PerformanceHomeSignal> = emptyList(),
) {
    val key: String get() = "$page/$interaction"
}

internal enum class PerformanceHomeSignal(val reportKey: String) {
    TOP_PAGER("home:top_pager"),
    VERTICAL_SCROLL("home:vertical_scroll"),
    FEED_REFRESH("home:feed_refresh"),
}

/** 只保留边界与滚动区间，不启动帧循环。使用与 HWUI vsync 相同的单调纳秒时钟。 */
internal class PerformanceSceneTimeline(startNs: Long, page: String, transitioning: Boolean) {
    private data class Boundary(val timeNs: Long, val page: String, val transitioning: Boolean)
    private data class Interval(val startNs: Long, var endNs: Long) {
        fun overlaps(startNs: Long, endNs: Long): Boolean =
            this.startNs <= endNs && this.endNs >= startNs
    }
    private val boundaries = ArrayDeque<Boundary>().apply { add(Boundary(startNs, page, transitioning)) }
    @Volatile
    private var currentPage = page
    // 只保护输入区间。滚动回调不等待逐帧聚合、导航统计或报告快照。
    private val interactionLock = Any()
    private val scrolls = ArrayDeque<Interval>()
    private val verticalScrolls = ArrayDeque<Interval>()
    private val homePager = ArrayDeque<Interval>()
    private val feedRefresh = ArrayDeque<Interval>()

    fun boundary(timeNs: Long, page: String, transitioning: Boolean) {
        val previous = boundaries.last()
        if (previous.page == page && previous.transitioning == transitioning) return
        boundaries.addLast(Boundary(timeNs, page, transitioning))
        if (boundaries.size > 256) boundaries.removeFirst()
        currentPage = page
    }

    fun scroll(timeNs: Long, vertical: Boolean = false): Unit = synchronized(interactionLock) {
        // 覆盖惯性滚动事件之间的间隔，并明确把最后一次实际位移后的 120ms 计入滚动尾段。
        val end = timeNs + 120_000_000L
        scrolls.extendScroll(timeNs, end)
        if (vertical && currentPage == "home") verticalScrolls.extendScroll(timeNs, end)
    }

    private fun ArrayDeque<Interval>.extendScroll(timeNs: Long, end: Long) {
        val previous = lastOrNull()
        if (previous != null && previous.endNs >= timeNs) previous.endNs = end
        else append(timeNs, end)
    }

    fun homeInteraction(signal: PerformanceHomeSignal, active: Boolean, timeNs: Long) {
        val intervals = when (signal) {
            PerformanceHomeSignal.TOP_PAGER -> homePager
            PerformanceHomeSignal.VERTICAL_SCROLL -> verticalScrolls
            PerformanceHomeSignal.FEED_REFRESH -> feedRefresh
        }
        synchronized<Unit>(interactionLock) {
            val openInterval = intervals.lastOrNull()?.takeIf { it.endNs == Long.MAX_VALUE }
            if (active && openInterval == null) intervals.append(timeNs, Long.MAX_VALUE)
            if (!active && openInterval != null) openInterval.endNs = timeNs
        }
    }

    private fun ArrayDeque<Interval>.append(startNs: Long, endNs: Long) {
        addLast(Interval(startNs, endNs))
        if (size > 256) removeFirst()
    }

    private fun ArrayDeque<Interval>.hasOverlap(startNs: Long, endNs: Long): Boolean {
        for (index in lastIndex downTo 0) {
            val interval = this[index]
            if (interval.endNs < startNs) return false
            if (interval.overlaps(startNs, endNs)) return true
        }
        return false
    }

    fun sceneAt(startNs: Long, endNs: Long): PerformanceScene {
        val atStart = boundaries.lastOrNull { it.timeNs <= startNs }
        val atEnd = boundaries.lastOrNull { it.timeNs <= endNs }
            ?: return PerformanceScene("unknown", "unknown")
        val transitioning = atStart?.transitioning == true ||
            boundaries.any { it.timeNs in startNs..endNs && it.transitioning }
        return synchronized(interactionLock) {
            val scrolling = scrolls.hasOverlap(startNs, endNs)
            val homeSignals = if (atEnd.page == "home") buildList {
                if (homePager.hasOverlap(startNs, endNs)) add(PerformanceHomeSignal.TOP_PAGER)
                if (verticalScrolls.hasOverlap(startNs, endNs)) add(PerformanceHomeSignal.VERTICAL_SCROLL)
                if (feedRefresh.hasOverlap(startNs, endNs)) add(PerformanceHomeSignal.FEED_REFRESH)
            } else emptyList()
            PerformanceScene(atEnd.page, when {
                transitioning -> "transition"
                scrolling -> "scroll"
                atStart == null -> "unknown"
                else -> "idle"
            }, homeSignals)
        }
    }
}
