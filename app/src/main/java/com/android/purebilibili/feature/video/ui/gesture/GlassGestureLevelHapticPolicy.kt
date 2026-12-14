package com.android.purebilibili.feature.video.ui.gesture

import kotlin.math.abs
import kotlin.math.ceil

internal const val GLASS_TICK_RULER_COUNT = 21
internal const val GLASS_TICK_RULER_MAJOR_INTERVAL = 4
private const val LAST_TICK = GLASS_TICK_RULER_COUNT - 1

internal enum class GlassLevelFeedback { Tick, Major, Boundary }

/** Only the active gesture owns this history. There is no pending pulse after release. */
internal class GlassGestureLevelHapticPolicy {
    private var previous: Float? = null
    private var lastCrossedTick = -1
    private var lastPulseTick = -1
    private var lastPulseMillis: Long? = null
    private var latchedLimit: Float? = null

    fun update(progress: Float, nowMillis: Long): GlassLevelFeedback? {
        val current = progress.coerceIn(0f, 1f)
        val from = previous
        previous = current
        val atLimit = current == 0f || current == 1f
        if (from == null) {
            if (atLimit) latchedLimit = current
            return null
        }
        if (from == current) return null
        if (current in 0.03f..0.97f) latchedLimit = null
        if (atLimit) {
            if (latchedLimit == current) return null
            latchedLimit = current
            lastCrossedTick = if (current == 0f) 0 else LAST_TICK
            lastPulseTick = lastCrossedTick
            lastPulseMillis = nowMillis
            return GlassLevelFeedback.Boundary
        }

        // Count arrival at a mark, never departure. A jump emits at most one pulse.
        val up = current > from
        val position = current * LAST_TICK
        val index = if (up) position.toInt() else ceil(position).toInt()
        val mark = index.toFloat() / LAST_TICK
        if (index == lastCrossedTick || (up && mark <= from) || (!up && mark >= from)) return null
        lastCrossedTick = index

        // A coarse volume step can cross a long mark and land beyond the next short one.
        val interval = GLASS_TICK_RULER_MAJOR_INTERVAL
        val nearestMajor = if (up) index / interval * interval
            else (index + interval - 1) / interval * interval
        val majorMark = nearestMajor.toFloat() / LAST_TICK
        val major = if (up) majorMark > from else majorMark < from
        val skipped = abs(index - lastPulseTick) > 1
        val minInterval = if (major || skipped) 44L else 64L
        if (lastPulseMillis?.let { nowMillis - it < minInterval } == true) return null
        lastPulseTick = index
        lastPulseMillis = nowMillis
        return if (major) GlassLevelFeedback.Major else GlassLevelFeedback.Tick
    }
}
