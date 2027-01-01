package com.android.purebilibili.feature.video.ui.section

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VideoPlayerDesktopPointerPolicyTest {

    @Test
    fun `vertical scroll wheel adjusts volume in fullscreen and ignores inline mode`() {
        assertEquals(
            PlayerScrollWheelAction.VolumeUp,
            resolveVideoPlayerScrollWheelAction(
                scrollDeltaX = 0f,
                scrollDeltaY = -1f,
                isShiftPressed = false,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )
        assertEquals(
            PlayerScrollWheelAction.VolumeDown,
            resolveVideoPlayerScrollWheelAction(
                scrollDeltaX = 0f,
                scrollDeltaY = 1f,
                isShiftPressed = false,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )
        assertNull(
            resolveVideoPlayerScrollWheelAction(
                scrollDeltaX = 0f,
                scrollDeltaY = -1f,
                isShiftPressed = false,
                isFullscreen = false,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )
    }

    @Test
    fun `horizontal wheel or shift-scroll seeks playback and respects lock and drawers`() {
        assertEquals(
            PlayerScrollWheelAction.SeekRelative(5_000L),
            resolveVideoPlayerScrollWheelAction(
                scrollDeltaX = 1f,
                scrollDeltaY = 0f,
                isShiftPressed = false,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )
        assertEquals(
            PlayerScrollWheelAction.SeekRelative(-5_000L),
            resolveVideoPlayerScrollWheelAction(
                scrollDeltaX = 0f,
                scrollDeltaY = 1f,
                isShiftPressed = true,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )
        assertNull(
            resolveVideoPlayerScrollWheelAction(
                scrollDeltaX = 1f,
                scrollDeltaY = 0f,
                isShiftPressed = false,
                isFullscreen = true,
                isScreenLocked = true,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )
        assertNull(
            resolveVideoPlayerScrollWheelAction(
                scrollDeltaX = 0f,
                scrollDeltaY = -1f,
                isShiftPressed = false,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = true,
            ),
        )
        // Live streams disable horizontal/shift seek while keeping vertical wheel volume control.
        assertNull(
            resolveVideoPlayerScrollWheelAction(
                scrollDeltaX = 1f,
                scrollDeltaY = 0f,
                isShiftPressed = false,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
                allowSeek = false,
            ),
        )
        assertEquals(
            PlayerScrollWheelAction.VolumeUp,
            resolveVideoPlayerScrollWheelAction(
                scrollDeltaX = 0f,
                scrollDeltaY = -1f,
                isShiftPressed = false,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
                allowSeek = false,
            ),
        )
    }

    @Test
    fun `desktop hover move wakes hidden controls only past jitter and debounce thresholds`() {
        assertTrue(
            shouldWakeControlsOnDesktopHoverMove(
                controlsVisible = false,
                isInPipMode = false,
                isScreenLocked = false,
                hasActiveSidePanelOrComposer = false,
                distancePx = 10f,
                elapsedSinceLastWakeMs = 300L,
            ),
        )
        assertFalse(
            shouldWakeControlsOnDesktopHoverMove(
                controlsVisible = false,
                isInPipMode = false,
                isScreenLocked = false,
                hasActiveSidePanelOrComposer = false,
                distancePx = 2f,
                elapsedSinceLastWakeMs = 300L,
            ),
        )
        assertFalse(
            shouldWakeControlsOnDesktopHoverMove(
                controlsVisible = false,
                isInPipMode = false,
                isScreenLocked = false,
                hasActiveSidePanelOrComposer = false,
                distancePx = 10f,
                elapsedSinceLastWakeMs = 100L,
            ),
        )
        assertFalse(
            shouldWakeControlsOnDesktopHoverMove(
                controlsVisible = true,
                isInPipMode = false,
                isScreenLocked = false,
                hasActiveSidePanelOrComposer = false,
                distancePx = 10f,
                elapsedSinceLastWakeMs = 500L,
            ),
        )
    }

    @Test
    fun `scroll wheel accumulator fires immediately on discrete ticks and batches fractional trackpad deltas`() {
        val accumulator = ScrollWheelStepAccumulator()

        // Discrete standard wheel notch fires right away.
        assertEquals(
            PlayerScrollWheelAction.VolumeUp,
            accumulator.consume(
                scrollDeltaX = 0f,
                scrollDeltaY = -1f,
                isShiftPressed = false,
                eventTimeMs = 100L,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )

        // Small trackpad deltas accumulate until threshold.
        repeat(4) { index ->
            assertNull(
                accumulator.consume(
                    scrollDeltaX = 0f,
                    scrollDeltaY = 0.2f,
                    isShiftPressed = false,
                    eventTimeMs = 200L + index * 16L,
                    isFullscreen = true,
                    isScreenLocked = false,
                    isInPipMode = false,
                    hasActiveSidePanelOrComposer = false,
                ),
            )
        }
        assertEquals(
            PlayerScrollWheelAction.VolumeDown,
            accumulator.consume(
                scrollDeltaX = 0f,
                scrollDeltaY = 0.2f,
                isShiftPressed = false,
                eventTimeMs = 280L,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )

        // Direction reversal clears stale residual instead of fighting the new direction.
        assertNull(
            accumulator.consume(
                scrollDeltaX = 0f,
                scrollDeltaY = 0.6f,
                isShiftPressed = false,
                eventTimeMs = 400L,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )
        assertNull(
            accumulator.consume(
                scrollDeltaX = 0f,
                scrollDeltaY = -0.6f,
                isShiftPressed = false,
                eventTimeMs = 420L,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )
        assertEquals(
            PlayerScrollWheelAction.VolumeUp,
            accumulator.consume(
                scrollDeltaX = 0f,
                scrollDeltaY = -0.4f,
                isShiftPressed = false,
                eventTimeMs = 440L,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )

        // Single huge delta emits once without queueing residual phantom steps.
        assertEquals(
            PlayerScrollWheelAction.SeekRelative(5_000L),
            accumulator.consume(
                scrollDeltaX = 3.0f,
                scrollDeltaY = 0f,
                isShiftPressed = false,
                eventTimeMs = 500L,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )
        assertNull(
            accumulator.consume(
                scrollDeltaX = 0.1f,
                scrollDeltaY = 0f,
                isShiftPressed = false,
                eventTimeMs = 520L,
                isFullscreen = true,
                isScreenLocked = false,
                isInPipMode = false,
                hasActiveSidePanelOrComposer = false,
            ),
        )
    }
}
