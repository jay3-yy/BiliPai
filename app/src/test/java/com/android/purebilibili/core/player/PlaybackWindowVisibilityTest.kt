package com.android.purebilibili.core.player

import androidx.lifecycle.Lifecycle
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackWindowVisibilityTest {
    @Test
    fun pipWindowKeepsPlaybackActiveWhileStarted() {
        assertEquals(
            Lifecycle.State.STARTED,
            playbackWindowMinimumLifecycle(inMultiWindowPlayback = false, isInPipMode = true),
        )
    }

    @Test
    fun multiWindowKeepsPlaybackActiveWhileStarted() {
        assertEquals(
            Lifecycle.State.STARTED,
            playbackWindowMinimumLifecycle(inMultiWindowPlayback = true, isInPipMode = false),
        )
    }

    @Test
    fun fullscreenWindowStillRequiresResumed() {
        assertEquals(
            Lifecycle.State.RESUMED,
            playbackWindowMinimumLifecycle(inMultiWindowPlayback = false, isInPipMode = false),
        )
    }
}
