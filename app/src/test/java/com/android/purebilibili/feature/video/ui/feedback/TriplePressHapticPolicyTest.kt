package com.android.purebilibili.feature.video.ui.feedback

import com.android.purebilibili.core.ui.resolveRichHapticEnvelopeSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TriplePressHapticPolicyTest {

    @Test
    fun `tracker emits charge tick once per crossed checkpoint and complete once at end`() {
        val tracker = TriplePressHapticCadenceTracker(floatArrayOf(0.25f, 0.6f, 0.9f))

        assertNull(tracker.onProgress(0.10f))
        assertEquals(TriplePressHapticCue.ChargeTick, tracker.onProgress(0.25f))
        assertNull(tracker.onProgress(0.40f))
        assertEquals(TriplePressHapticCue.ChargeTick, tracker.onProgress(0.62f))
        assertEquals(TriplePressHapticCue.ChargeTick, tracker.onProgress(0.95f))
        assertEquals(TriplePressHapticCue.Complete, tracker.onProgress(1.0f))
        assertNull(tracker.onProgress(1.0f))
    }

    @Test
    fun `tracker skips intermediate checkpoints cleanly on fast frame jumps and resets on cancel`() {
        val tracker = TriplePressHapticCadenceTracker(floatArrayOf(0.2f, 0.5f, 0.8f))

        assertEquals(TriplePressHapticCue.ChargeTick, tracker.onProgress(0.65f))
        assertNull(tracker.onProgress(0.75f))

        tracker.reset()
        assertEquals(TriplePressHapticCue.ChargeTick, tracker.onProgress(0.22f))
        assertEquals(TriplePressHapticCue.Complete, tracker.onProgress(1.0f))
    }

    @Test
    fun `default charge checkpoints leave enough headroom for API 36 envelopes at 900ms hold`() {
        val points = TRIPLE_PRESS_CHARGE_CHECKPOINTS
        var prev = 0f
        for (index in points.indices) {
            val current = points[index]
            if (index > 0) {
                val gapMs = (current - prev) * VIDEO_TRIPLE_HOLD_MILLIS
                val prevEnvelopeMs = resolveRichHapticEnvelopeSpec(
                    resolveTripleChargeRichPattern(prev),
                )!!.points.sumOf { it.durationMs }
                assertTrue(gapMs > prevEnvelopeMs, "gap $gapMs ms must exceed envelope $prevEnvelopeMs ms")
            }
            prev = current
        }
        val finalGapMs = (1f - points.last()) * VIDEO_TRIPLE_HOLD_MILLIS
        val lastEnvelopeMs = resolveRichHapticEnvelopeSpec(
            resolveTripleChargeRichPattern(points.last()),
        )!!.points.sumOf { it.durationMs }
        assertTrue(finalGapMs > lastEnvelopeMs, "final gap $finalGapMs ms must exceed envelope $lastEnvelopeMs ms")

        assertTrue(resolveTripleChargeIntensityMultiplier(0.16f) < resolveTripleChargeIntensityMultiplier(0.51f))
        assertTrue(resolveTripleChargeIntensityMultiplier(0.51f) < resolveTripleChargeIntensityMultiplier(0.91f))
        assertEquals(1f, resolveTripleChargeIntensityMultiplier(1f), 0.001f)
    }
}
