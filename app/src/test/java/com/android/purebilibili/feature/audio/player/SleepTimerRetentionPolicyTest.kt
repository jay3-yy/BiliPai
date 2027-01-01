package com.android.purebilibili.feature.audio.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SleepTimerRetentionPolicyTest {

    @Test
    fun countdownSurvivesDetachAndRebindsToNextPlayerWithoutResettingDeadline() {
        val playerA = Any()
        val playerB = Any()
        val countdown = PlaybackSleepTimer.Countdown(minutes = 30, deadlineMs = 1_800_000L)

        val detached = resolveSleepTimerAfterPlayerDetach(
            currentOwner = playerA,
            currentTimer = countdown,
            detachedOwner = playerA,
            nowElapsedMs = 600_000L,
        )
        assertEquals(null to countdown, detached)

        val reattached = resolveSleepTimerAfterPlayerAttach(
            currentOwner = detached?.first,
            currentTimer = detached?.second,
            incomingOwner = playerB,
            nowElapsedMs = 605_000L,
        )
        assertSame(playerB, reattached?.first)
        assertEquals(countdown, reattached?.second)
        assertEquals(
            countdown,
            resolveLocalSleepTimerForPlayer(
                activeOwner = reattached?.first,
                activeTimer = reattached?.second,
                queriedOwner = playerB,
            ),
        )
    }

    @Test
    fun expiredCountdownClearsOnDetachOrAttach() {
        val playerA = Any()
        val playerB = Any()
        val expired = PlaybackSleepTimer.Countdown(minutes = 15, deadlineMs = 900_000L)

        assertNull(
            resolveSleepTimerAfterPlayerDetach(
                currentOwner = playerA,
                currentTimer = expired,
                detachedOwner = playerA,
                nowElapsedMs = 900_000L,
            )
        )
        assertNull(
            resolveSleepTimerAfterPlayerAttach(
                currentOwner = null,
                currentTimer = expired,
                incomingOwner = playerB,
                nowElapsedMs = 901_000L,
            )
        )
    }

    @Test
    fun afterCurrentClearsOnlyWhenItsOwningPlayerDetaches() {
        val playerA = Any()
        val playerB = Any()
        val afterCurrent = PlaybackSleepTimer.AfterCurrent(bvid = "BV1test", cid = 42L)

        // Unrelated old player detaching must not disturb playerB's timer.
        val afterUnrelatedDetach = resolveSleepTimerAfterPlayerDetach(
            currentOwner = playerB,
            currentTimer = afterCurrent,
            detachedOwner = playerA,
            nowElapsedMs = 1_000L,
        )
        assertSame(playerB, afterUnrelatedDetach?.first)
        assertEquals(afterCurrent, afterUnrelatedDetach?.second)

        // Owning player detaching clears AfterCurrent.
        assertNull(
            resolveSleepTimerAfterPlayerDetach(
                currentOwner = playerB,
                currentTimer = afterCurrent,
                detachedOwner = playerB,
                nowElapsedMs = 1_000L,
            )
        )
    }

    @Test
    fun afterCurrentOnlyVisibleToOwningPlayerWhileCountdownIsVisibleAcrossPlayers() {
        val playerA = Any()
        val playerB = Any()
        val countdown = PlaybackSleepTimer.Countdown(minutes = 20, deadlineMs = 1_200_000L)
        val afterCurrent = PlaybackSleepTimer.AfterCurrent(bvid = "BV1test", cid = 42L)

        assertEquals(
            countdown,
            resolveLocalSleepTimerForPlayer(activeOwner = playerA, activeTimer = countdown, queriedOwner = playerB),
        )
        assertEquals(
            countdown,
            resolveLocalSleepTimerForPlayer(activeOwner = null, activeTimer = countdown, queriedOwner = playerB),
        )
        assertEquals(
            afterCurrent,
            resolveLocalSleepTimerForPlayer(activeOwner = playerA, activeTimer = afterCurrent, queriedOwner = playerA),
        )
        assertNull(
            resolveLocalSleepTimerForPlayer(activeOwner = playerA, activeTimer = afterCurrent, queriedOwner = playerB),
        )
    }

    @Test
    fun remoteResumeRestoresUnexpiredCountdownAcrossVideosButAfterCurrentOnlyForSameVideo() {
        val countdown = PlaybackSleepTimer.Countdown(minutes = 30, deadlineMs = 2_000_000L)
        val expiredCountdown = PlaybackSleepTimer.Countdown(minutes = 30, deadlineMs = 1_000_000L)
        val afterCurrent = PlaybackSleepTimer.AfterCurrent(bvid = "BV1same", cid = 1L)

        assertTrue(shouldRestoreRemoteSleepTimerOnVideoResume(countdown, isSameVideo = false, nowElapsedMs = 1_500_000L))
        assertFalse(shouldRestoreRemoteSleepTimerOnVideoResume(expiredCountdown, isSameVideo = true, nowElapsedMs = 1_500_000L))
        assertTrue(shouldRestoreRemoteSleepTimerOnVideoResume(afterCurrent, isSameVideo = true, nowElapsedMs = 1_500_000L))
        assertFalse(shouldRestoreRemoteSleepTimerOnVideoResume(afterCurrent, isSameVideo = false, nowElapsedMs = 1_500_000L))
    }

    @Test
    fun countdownRearmsWhenFadeInterruptedOrTimerJobInactive() {
        val countdown = PlaybackSleepTimer.Countdown(minutes = 15, deadlineMs = 2_000_000L)
        val afterCurrent = PlaybackSleepTimer.AfterCurrent(bvid = "BV1test", cid = 7L)

        assertTrue(
            shouldRearmCountdownSleepTimerJob(
                wasFadingInterrupted = true,
                isTimerJobActive = true,
                timer = countdown,
            )
        )
        assertTrue(
            shouldRearmCountdownSleepTimerJob(
                wasFadingInterrupted = false,
                isTimerJobActive = false,
                timer = countdown,
            )
        )
        assertFalse(
            shouldRearmCountdownSleepTimerJob(
                wasFadingInterrupted = false,
                isTimerJobActive = true,
                timer = countdown,
            )
        )
        assertFalse(
            shouldRearmCountdownSleepTimerJob(
                wasFadingInterrupted = true,
                isTimerJobActive = false,
                timer = afterCurrent,
            )
        )
        assertFalse(
            shouldRearmCountdownSleepTimerJob(
                wasFadingInterrupted = true,
                isTimerJobActive = false,
                timer = null,
            )
        )
    }

    @Test
    fun onlyAfterCurrentSuppressesNextWatchSuggestion() {
        val countdown = PlaybackSleepTimer.Countdown(minutes = 60, deadlineMs = 3_600_000L)
        val afterCurrent = PlaybackSleepTimer.AfterCurrent(bvid = "BV1test", cid = 7L)

        assertFalse(shouldSuppressNextWatchSuggestionForSleepTimer(null))
        assertFalse(shouldSuppressNextWatchSuggestionForSleepTimer(countdown))
        assertTrue(shouldSuppressNextWatchSuggestionForSleepTimer(afterCurrent))
    }
}
