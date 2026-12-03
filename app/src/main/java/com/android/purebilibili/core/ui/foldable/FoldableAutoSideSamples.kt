package com.android.purebilibili.core.ui.foldable

import kotlin.math.abs

internal data class FoldableAutoSideMotionSample(
    val hingeDeltaDegrees: Float,
    val gyroIntegratedRad: Float,
)

/** Measures both sensors over the same interval using their SensorEvent timestamps. */
internal class FoldableAutoSideSamples {
    private val gyroTimes = LongArray(32)
    private val gyroRates = FloatArray(gyroTimes.size)
    private val gyroIntegrals = DoubleArray(gyroTimes.size)
    private var gyroHead = 0
    private var gyroCount = 0
    private var lastHingeTime = 0L
    private var lastHingeAngle = 0f
    private var hingeStartTime = 0L
    private var hingeStartAngle = 0f
    private var gyroStartIntegral: Double? = null

    fun recordGyro(timestampNanos: Long, rate: Float) {
        if (timestampNanos <= 0L || !rate.isFinite()) return
        val previous = (gyroHead - 1 + gyroTimes.size) % gyroTimes.size
        val elapsedNanos = if (gyroCount > 0) timestampNanos - gyroTimes[previous] else 0L
        if (gyroCount > 0 && elapsedNanos <= 0L) return
        if (elapsedNanos > 80_000_000L) clear()
        gyroTimes[gyroHead] = timestampNanos
        gyroRates[gyroHead] = rate
        gyroIntegrals[gyroHead] = if (gyroCount == 0) 0.0 else {
            gyroIntegrals[previous] + (gyroRates[previous] + rate) * 0.5 * elapsedNanos / 1_000_000_000.0
        }
        gyroHead = (gyroHead + 1) % gyroTimes.size
        gyroCount = (gyroCount + 1).coerceAtMost(gyroTimes.size)
    }

    fun recordHinge(timestampNanos: Long, angle: Float, decision: FoldableHingeSampleDecision) {
        if (timestampNanos <= lastHingeTime) return
        val previousTime = lastHingeTime
        val previousAngle = lastHingeAngle
        lastHingeTime = timestampNanos
        lastHingeAngle = angle

        if (decision.isBaselineEstablishment || decision.nextAtRestPose ||
            decision.nextStalled || decision.crossedOppositeRestPose
        ) {
            clearHingeWindow()
            return
        }
        if (gyroCount == 0) return
        if (hingeStartTime == 0L) {
            if (!decision.moved) return
            val firstGyroTime = gyroTimes[(gyroHead - gyroCount + gyroTimes.size) % gyroTimes.size]
            if (timestampNanos < firstGyroTime) return
            if (previousTime >= firstGyroTime) {
                hingeStartTime = previousTime
                hingeStartAngle = previousAngle
            } else {
                hingeStartTime = timestampNanos
                hingeStartAngle = angle
            }
        } else if (abs(angle - previousAngle) >= FOLDABLE_UNFOLD_MOVEMENT_THRESHOLD_DEGREES &&
            (angle - previousAngle) * (previousAngle - hingeStartAngle) < 0f
        ) {
            hingeStartTime = previousTime
            hingeStartAngle = previousAngle
            gyroStartIntegral = null
        }
    }

    fun motionSample(): FoldableAutoSideMotionSample? {
        if (hingeStartTime == 0L) return null
        val start = gyroStartIntegral ?: gyroIntegralAt(hingeStartTime) ?: return null
        gyroStartIntegral = start
        if (abs(lastHingeAngle - hingeStartAngle) < FOLDABLE_UNFOLD_AUTO_MIN_DECISION_DEGREES) return null
        val end = gyroIntegralAt(lastHingeTime) ?: return null
        return FoldableAutoSideMotionSample(lastHingeAngle - hingeStartAngle, (end - start).toFloat())
    }

    fun clearHingeWindow() {
        hingeStartTime = 0L
        gyroStartIntegral = null
    }

    fun clear() {
        clearHingeWindow()
        lastHingeTime = 0L
        gyroHead = 0
        gyroCount = 0
    }

    private fun gyroIntegralAt(timestampNanos: Long): Double? {
        val first = (gyroHead - gyroCount + gyroTimes.size) % gyroTimes.size
        if (gyroCount == 0 || timestampNanos < gyroTimes[first]) return null
        if (timestampNanos == gyroTimes[first]) return gyroIntegrals[first]
        for (offset in 1 until gyroCount) {
            val end = (first + offset) % gyroTimes.size
            if (timestampNanos > gyroTimes[end]) continue
            val start = (end - 1 + gyroTimes.size) % gyroTimes.size
            val elapsed = timestampNanos - gyroTimes[start]
            val fraction = elapsed.toDouble() / (gyroTimes[end] - gyroTimes[start])
            val rate = gyroRates[start] + (gyroRates[end] - gyroRates[start]) * fraction
            return gyroIntegrals[start] + (gyroRates[start] + rate) * 0.5 * elapsed / 1_000_000_000.0
        }
        return null
    }
}
