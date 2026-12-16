package com.android.purebilibili.feature.video.playback.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackReleaseSchedulerPolicyTest {

    @Test
    fun waitsRemainingQuietWindowWhenDrawHappenedRecentlyAndIdle() {
        val delayMs = resolvePlaybackReleaseNextDelayMs(
            elapsedSinceStartMs = 150L,
            elapsedSinceLastDrawMs = 30L,
            interactionBusy = false,
        )
        assertEquals(RELEASE_QUIET_WINDOW_MS - 30L, delayMs)
    }

    @Test
    fun releasesImmediatelyOnceQuietWindowHasElapsedWhileIdle() {
        val delayMs = resolvePlaybackReleaseNextDelayMs(
            elapsedSinceStartMs = 200L,
            elapsedSinceLastDrawMs = RELEASE_QUIET_WINDOW_MS,
            interactionBusy = false,
        )
        assertEquals(0L, delayMs)
    }

    @Test
    fun defersPastIdleCeilingWhileFeedScrollIsActive() {
        val delayMs = resolvePlaybackReleaseNextDelayMs(
            elapsedSinceStartMs = MAX_RELEASE_DELAY_MS + 100L,
            elapsedSinceLastDrawMs = 300L,
            interactionBusy = true,
        )
        assertTrue(delayMs > 0L)
        assertEquals(RELEASE_QUIET_WINDOW_MS, delayMs)
    }

    @Test
    fun releasesImmediatelyWhenFeedBecomesIdlePastIdleCeiling() {
        val delayMs = resolvePlaybackReleaseNextDelayMs(
            elapsedSinceStartMs = MAX_RELEASE_DELAY_MS + 50L,
            elapsedSinceLastDrawMs = 200L,
            interactionBusy = false,
        )
        assertEquals(0L, delayMs)
    }

    @Test
    fun enforcesHardBusyCeilingToAvoidLeakingPlayerIndefinitely() {
        val delayMs = resolvePlaybackReleaseNextDelayMs(
            elapsedSinceStartMs = MAX_BUSY_RELEASE_DELAY_MS,
            elapsedSinceLastDrawMs = 0L,
            interactionBusy = true,
        )
        assertEquals(0L, delayMs)
    }
}
