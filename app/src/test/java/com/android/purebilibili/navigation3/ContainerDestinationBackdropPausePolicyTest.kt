package com.android.purebilibili.navigation3

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContainerDestinationBackdropPausePolicyTest {

    @Test
    fun pausesDuringContainerExpansionGestureAndRemovalUntilSettledNearFullScreen() {
        assertTrue(
            shouldPauseContainerDestinationBackdropRecording(
                ownsContainerPresentation = true,
                isRemoving = false,
                hasActiveGesture = false,
                relativeDepth = -0.35f,
            ),
        )
        assertTrue(
            shouldPauseContainerDestinationBackdropRecording(
                ownsContainerPresentation = true,
                isRemoving = false,
                hasActiveGesture = true,
                relativeDepth = -0.005f,
            ),
        )
        assertTrue(
            shouldPauseContainerDestinationBackdropRecording(
                ownsContainerPresentation = true,
                isRemoving = true,
                hasActiveGesture = false,
                relativeDepth = 0f,
            ),
        )
        assertFalse(
            shouldPauseContainerDestinationBackdropRecording(
                ownsContainerPresentation = true,
                isRemoving = false,
                hasActiveGesture = false,
                relativeDepth = -0.01f,
            ),
        )
        assertFalse(
            shouldPauseContainerDestinationBackdropRecording(
                ownsContainerPresentation = true,
                isRemoving = false,
                hasActiveGesture = false,
                relativeDepth = 0f,
            ),
        )
    }

    @Test
    fun neverPausesNonContainerHostsSuchAsMainHost() {
        assertFalse(
            shouldPauseContainerDestinationBackdropRecording(
                ownsContainerPresentation = false,
                isRemoving = true,
                hasActiveGesture = true,
                relativeDepth = -0.5f,
            ),
        )
        assertFalse(
            shouldPauseContainerDestinationBackdropRecording(
                ownsContainerPresentation = true,
                isRemoving = false,
                hasActiveGesture = false,
                relativeDepth = Float.NaN,
            ),
        )
    }
}
