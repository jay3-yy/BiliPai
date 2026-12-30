package com.android.purebilibili.feature.video.ui.section

import com.android.purebilibili.core.store.LongPressSpeedHintStyle
import com.android.purebilibili.core.store.LongPressSpeedSlideMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LongPressSpeedSlideAndRingPolicyTest {

    @Test
    fun `bidirectional slide stays unlocked within threshold and locks dominant axis`() {
        val tremor = resolveLongPressSlideAxisAndDrag(
            currentAxis = LongPressSlideAxis.NONE,
            accumulatedDragXPx = 6f,
            accumulatedDragYPx = -8f,
            axisLockThresholdPx = 12f,
            allowVerticalSlide = true,
        )
        assertEquals(LongPressSlideAxis.NONE, tremor.axis)
        assertEquals(0f, tremor.signedDragPx)

        val upward = resolveLongPressSlideAxisAndDrag(
            currentAxis = LongPressSlideAxis.NONE,
            accumulatedDragXPx = -4f,
            accumulatedDragYPx = -24f,
            axisLockThresholdPx = 12f,
            allowVerticalSlide = true,
        )
        assertEquals(LongPressSlideAxis.VERTICAL, upward.axis)
        assertEquals(24f, upward.signedDragPx)

        val rightward = resolveLongPressSlideAxisAndDrag(
            currentAxis = LongPressSlideAxis.NONE,
            accumulatedDragXPx = 24f,
            accumulatedDragYPx = 5f,
            axisLockThresholdPx = 12f,
            allowVerticalSlide = true,
        )
        assertEquals(LongPressSlideAxis.HORIZONTAL, rightward.axis)
        assertEquals(24f, rightward.signedDragPx)
    }

    @Test
    fun `locked vertical axis keeps vertical sign even if thumb drifts horizontally`() {
        val upFast = resolveLongPressSlideAxisAndDrag(
            currentAxis = LongPressSlideAxis.VERTICAL,
            accumulatedDragXPx = -120f,
            accumulatedDragYPx = -90f,
            axisLockThresholdPx = 12f,
            allowVerticalSlide = true,
        )
        assertEquals(LongPressSlideAxis.VERTICAL, upFast.axis)
        assertEquals(90f, upFast.signedDragPx)

        val downSlow = resolveLongPressSlideAxisAndDrag(
            currentAxis = LongPressSlideAxis.VERTICAL,
            accumulatedDragXPx = 140f,
            accumulatedDragYPx = 80f,
            axisLockThresholdPx = 12f,
            allowVerticalSlide = true,
        )
        assertEquals(LongPressSlideAxis.VERTICAL, downSlow.axis)
        assertEquals(-80f, downSlow.signedDragPx)
    }

    @Test
    fun `diagonal drag waits briefly then picks dominant axis past fallback threshold`() {
        val ambiguous = resolveLongPressSlideAxisAndDrag(
            currentAxis = LongPressSlideAxis.NONE,
            accumulatedDragXPx = 14f,
            accumulatedDragYPx = -14f,
            axisLockThresholdPx = 12f,
            allowVerticalSlide = true,
        )
        assertEquals(LongPressSlideAxis.NONE, ambiguous.axis)

        val deliberateDiagonal = resolveLongPressSlideAxisAndDrag(
            currentAxis = LongPressSlideAxis.NONE,
            accumulatedDragXPx = 20f,
            accumulatedDragYPx = -22f,
            axisLockThresholdPx = 12f,
            allowVerticalSlide = true,
        )
        assertEquals(LongPressSlideAxis.VERTICAL, deliberateDiagonal.axis)
        assertEquals(22f, deliberateDiagonal.signedDragPx)
    }

    @Test
    fun `when speed lock reserves vertical axis only horizontal slide adjusts speed`() {
        val verticalWhileLockEnabled = resolveLongPressSlideAxisAndDrag(
            currentAxis = LongPressSlideAxis.NONE,
            accumulatedDragXPx = 8f,
            accumulatedDragYPx = 160f,
            axisLockThresholdPx = 12f,
            allowVerticalSlide = false,
        )
        assertEquals(LongPressSlideAxis.NONE, verticalWhileLockEnabled.axis)
        assertEquals(0f, verticalWhileLockEnabled.signedDragPx)

        val horizontalWhileLockEnabled = resolveLongPressSlideAxisAndDrag(
            currentAxis = LongPressSlideAxis.NONE,
            accumulatedDragXPx = 96f,
            accumulatedDragYPx = 18f,
            axisLockThresholdPx = 12f,
            allowVerticalSlide = false,
        )
        assertEquals(LongPressSlideAxis.HORIZONTAL, horizontalWhileLockEnabled.axis)
        assertEquals(96f, horizontalWhileLockEnabled.signedDragPx)

        val horizontalFollowedByDownLock = resolveLongPressSlideAxisAndDrag(
            currentAxis = LongPressSlideAxis.HORIZONTAL,
            accumulatedDragXPx = 96f,
            accumulatedDragYPx = 240f,
            axisLockThresholdPx = 12f,
            allowVerticalSlide = false,
        )
        assertEquals(LongPressSlideAxis.HORIZONTAL, horizontalFollowedByDownLock.axis)
        assertEquals(96f, horizontalFollowedByDownLock.signedDragPx)
        assertEquals(false, horizontalFollowedByDownLock.shouldUpdateSpeed)
    }

    @Test
    fun `vertical slide maps upward to faster and downward to slower for both modes`() {
        val upResolution = resolveLongPressSlideAxisAndDrag(
            currentAxis = LongPressSlideAxis.NONE,
            accumulatedDragXPx = 0f,
            accumulatedDragYPx = -100f,
            axisLockThresholdPx = 12f,
            allowVerticalSlide = true,
        )
        assertEquals(
            3.0f,
            resolveLongPressSlideSpeed(
                initialSpeed = 2.0f,
                accumulatedDragXPx = upResolution.signedDragPx,
                stepPx = 44f,
            ),
        )
        assertEquals(
            3.3f,
            resolveLongPressContinuousSlideSpeed(
                initialSpeed = 2.0f,
                accumulatedDragXPx = upResolution.signedDragPx,
                deadzonePx = 18f,
                stepPx = 6f,
            ),
        )

        val downResolution = resolveLongPressSlideAxisAndDrag(
            currentAxis = LongPressSlideAxis.VERTICAL,
            accumulatedDragXPx = 0f,
            accumulatedDragYPx = 100f,
            axisLockThresholdPx = 12f,
            allowVerticalSlide = true,
        )
        assertEquals(
            1.25f,
            resolveLongPressSlideSpeed(
                initialSpeed = 2.0f,
                accumulatedDragXPx = downResolution.signedDragPx,
                stepPx = 44f,
            ),
        )
        assertEquals(
            0.7f,
            resolveLongPressContinuousSlideSpeed(
                initialSpeed = 2.0f,
                accumulatedDragXPx = downResolution.signedDragPx,
                deadzonePx = 18f,
                stepPx = 6f,
            ),
        )
    }

    @Test
    fun `ring speed label compacts whole numbers and preserves decimals`() {
        assertEquals("1x", formatLongPressRingSpeedLabel(1.0f))
        assertEquals("2x", formatLongPressRingSpeedLabel(2.0f))
        assertEquals("3x", formatLongPressRingSpeedLabel(3.0f))
        assertEquals("5x", formatLongPressRingSpeedLabel(5.0f))
        assertEquals("0.5x", formatLongPressRingSpeedLabel(0.5f))
        assertEquals("1.5x", formatLongPressRingSpeedLabel(1.5f))
        assertEquals("1.25x", formatLongPressRingSpeedLabel(1.25f))
        assertEquals("2.3x", formatLongPressRingSpeedLabel(2.3000002f))
        assertEquals("1x", formatLongPressRingSpeedLabel(Float.NaN))
    }

    @Test
    fun `ring sweep fraction matches anchor visuals and increases monotonically`() {
        assertEquals(0.10f, resolveLongPressSpeedRingSweepFraction(0.5f), 0.001f)
        assertEquals(0.25f, resolveLongPressSpeedRingSweepFraction(1.0f), 0.001f)
        assertEquals(0.50f, resolveLongPressSpeedRingSweepFraction(2.0f), 0.001f)
        assertEquals(0.72f, resolveLongPressSpeedRingSweepFraction(3.0f), 0.001f)
        assertEquals(1.00f, resolveLongPressSpeedRingSweepFraction(5.0f), 0.001f)
        assertEquals(0.10f, resolveLongPressSpeedRingSweepFraction(0.1f), 0.001f)
        assertEquals(1.00f, resolveLongPressSpeedRingSweepFraction(9.0f), 0.001f)
        assertEquals(0.10f, resolveLongPressSpeedRingSweepFraction(Float.NaN), 0.001f)

        var previous = 0f
        for (tenths in 5..50) {
            val sweep = resolveLongPressSpeedRingSweepFraction(tenths / 10f)
            assertTrue(sweep > previous, "Expected sweep($tenths/10) > $previous, got $sweep")
            previous = sweep
        }
    }

    @Test
    fun `long press speed hint style storage parsing defaults to ring`() {
        assertEquals(LongPressSpeedHintStyle.PILL, LongPressSpeedHintStyle.fromStorageValue("pill"))
        assertEquals(LongPressSpeedHintStyle.RING, LongPressSpeedHintStyle.fromStorageValue("ring"))
        assertEquals(LongPressSpeedHintStyle.RING, LongPressSpeedHintStyle.fromStorageValue(null))
        assertEquals(LongPressSpeedHintStyle.RING, LongPressSpeedHintStyle.fromStorageValue("legacy"))
    }

    @Test
    fun `slide gesture hint only shows during unlocked long press when slide mode is active`() {
        assertTrue(
            shouldShowLongPressSlideGestureHint(
                visible = true,
                longPressSpeedLocked = false,
                isManualSwitchFeedback = false,
                slideMode = LongPressSpeedSlideMode.PRESETS,
            )
        )
        assertTrue(
            shouldShowLongPressSlideGestureHint(
                visible = true,
                longPressSpeedLocked = false,
                isManualSwitchFeedback = false,
                slideMode = LongPressSpeedSlideMode.CONTINUOUS,
            )
        )
        assertFalse(
            shouldShowLongPressSlideGestureHint(
                visible = true,
                longPressSpeedLocked = false,
                isManualSwitchFeedback = false,
                slideMode = LongPressSpeedSlideMode.OFF,
            )
        )
        assertFalse(
            shouldShowLongPressSlideGestureHint(
                visible = true,
                longPressSpeedLocked = true,
                isManualSwitchFeedback = false,
                slideMode = LongPressSpeedSlideMode.PRESETS,
            )
        )
        assertFalse(
            shouldShowLongPressSlideGestureHint(
                visible = true,
                longPressSpeedLocked = false,
                isManualSwitchFeedback = true,
                slideMode = LongPressSpeedSlideMode.PRESETS,
            )
        )
        assertFalse(
            shouldShowLongPressSlideGestureHint(
                visible = false,
                longPressSpeedLocked = false,
                isManualSwitchFeedback = false,
                slideMode = LongPressSpeedSlideMode.PRESETS,
            )
        )
        assertFalse(
            shouldShowLongPressSlideGestureHint(
                visible = true,
                longPressSpeedLocked = false,
                isManualSwitchFeedback = false,
                slideMode = LongPressSpeedSlideMode.PRESETS,
                hintAlreadyShown = true,
            )
        )
    }
}
