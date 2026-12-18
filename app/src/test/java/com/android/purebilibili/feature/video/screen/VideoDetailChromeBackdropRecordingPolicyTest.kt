package com.android.purebilibili.feature.video.screen

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoDetailChromeBackdropRecordingPolicyTest {

    @Test
    fun allowsRecordingWhenSettledAndParentAllows() {
        assertTrue(
            shouldAllowVideoDetailChromeBackdropRecording(
                parentAllowed = true,
                isTransitionFinished = true,
                predictiveBackFrozen = false,
                navigationTransitionRunning = false,
                navigationGestureActive = false,
                navigationRemoving = false,
            ),
        )
    }

    @Test
    fun pausesRecordingDuringPredictiveBackGestureAndCoveredReturnSettle() {
        assertFalse(
            shouldAllowVideoDetailChromeBackdropRecording(
                parentAllowed = true,
                isTransitionFinished = true,
                predictiveBackFrozen = true,
                navigationTransitionRunning = false,
                navigationGestureActive = false,
                navigationRemoving = false,
            ),
        )
        assertFalse(
            shouldAllowVideoDetailChromeBackdropRecording(
                parentAllowed = true,
                isTransitionFinished = true,
                predictiveBackFrozen = false,
                navigationTransitionRunning = false,
                navigationGestureActive = true,
                navigationRemoving = false,
            ),
        )
        assertFalse(
            shouldAllowVideoDetailChromeBackdropRecording(
                parentAllowed = true,
                isTransitionFinished = true,
                predictiveBackFrozen = false,
                navigationTransitionRunning = true,
                navigationGestureActive = false,
                navigationRemoving = false,
            ),
        )
        assertFalse(
            shouldAllowVideoDetailChromeBackdropRecording(
                parentAllowed = true,
                isTransitionFinished = true,
                predictiveBackFrozen = false,
                navigationTransitionRunning = false,
                navigationGestureActive = false,
                navigationRemoving = true,
            ),
        )
    }

    @Test
    fun respectsParentGateAndEntryTransitionCompletion() {
        assertFalse(
            shouldAllowVideoDetailChromeBackdropRecording(
                parentAllowed = false,
                isTransitionFinished = true,
                predictiveBackFrozen = false,
                navigationTransitionRunning = false,
                navigationGestureActive = false,
                navigationRemoving = false,
            ),
        )
        assertFalse(
            shouldAllowVideoDetailChromeBackdropRecording(
                parentAllowed = true,
                isTransitionFinished = false,
                predictiveBackFrozen = false,
                navigationTransitionRunning = false,
                navigationGestureActive = false,
                navigationRemoving = false,
            ),
        )
    }
}
