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
}
