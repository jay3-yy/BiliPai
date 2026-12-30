package com.android.purebilibili.feature.bangumi.ui.player

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BangumiPlayerForegroundRecoveryTest {

    @Test
    fun shortPauseWithoutStopOrOutputLoss_skipsUnnecessaryRebind() {
        val decision = resolveBangumiForegroundResumeDecision(
            hasPlayerView = true,
            isDirectVideoActive = true,
            isInPipMode = false,
            needsMiniPlayerSurfaceRecovery = false,
            stoppedInBackground = false,
            outputLost = false,
            playWhenReady = true,
            videoWidth = 1920,
            videoHeight = 1080,
        )

        assertFalse(decision.shouldRebindImmediately)
        assertFalse(decision.shouldRunDelayedRecovery)
        assertFalse(decision.isPausedRecovery)
        assertTrue(decision.preserveDanmakuTimeline)
    }

    @Test
    fun miniPlayerHeavyBackgroundClearSurface_triggersImmediateRebindAndTimelineResync() {
        val decision = resolveBangumiForegroundResumeDecision(
            hasPlayerView = true,
            isDirectVideoActive = true,
            isInPipMode = false,
            needsMiniPlayerSurfaceRecovery = true,
            stoppedInBackground = true,
            outputLost = false,
            playWhenReady = true,
            videoWidth = 1920,
            videoHeight = 1080,
        )

        assertTrue(decision.shouldRebindImmediately)
        assertTrue(decision.shouldRunDelayedRecovery)
        assertFalse(decision.isPausedRecovery)
        assertFalse(decision.preserveDanmakuTimeline)
    }

    @Test
    fun shortBackgroundAppSwitchWithStop_rebindsSurfaceWhilePreservingDanmakuTimeline() {
        val decision = resolveBangumiForegroundResumeDecision(
            hasPlayerView = true,
            isDirectVideoActive = true,
            isInPipMode = false,
            needsMiniPlayerSurfaceRecovery = false,
            stoppedInBackground = true,
            outputLost = true,
            playWhenReady = true,
            videoWidth = 1920,
            videoHeight = 1080,
        )

        assertTrue(decision.shouldRebindImmediately)
        assertTrue(decision.shouldRunDelayedRecovery)
        assertFalse(decision.isPausedRecovery)
        assertTrue(decision.preserveDanmakuTimeline)
    }

    @Test
    fun pausedPlaybackReturningFromBackground_marksPausedRecovery() {
        val decision = resolveBangumiForegroundResumeDecision(
            hasPlayerView = true,
            isDirectVideoActive = true,
            isInPipMode = false,
            needsMiniPlayerSurfaceRecovery = false,
            stoppedInBackground = true,
            outputLost = true,
            playWhenReady = false,
            videoWidth = 1920,
            videoHeight = 1080,
        )

        assertTrue(decision.shouldRebindImmediately)
        assertTrue(decision.shouldRunDelayedRecovery)
        assertTrue(decision.isPausedRecovery)
    }

    @Test
    fun pipAudioOnlyOrAnime4k_neverRebindsDirectSurface() {
        val pipDecision = resolveBangumiForegroundResumeDecision(
            hasPlayerView = true,
            isDirectVideoActive = true,
            isInPipMode = true,
            needsMiniPlayerSurfaceRecovery = true,
            stoppedInBackground = true,
            outputLost = true,
            playWhenReady = true,
            videoWidth = 1920,
            videoHeight = 1080,
        )
        val nonDirectDecision = resolveBangumiForegroundResumeDecision(
            hasPlayerView = true,
            isDirectVideoActive = false,
            isInPipMode = false,
            needsMiniPlayerSurfaceRecovery = true,
            stoppedInBackground = true,
            outputLost = true,
            playWhenReady = true,
            videoWidth = 1920,
            videoHeight = 1080,
        )

        assertFalse(pipDecision.shouldRebindImmediately)
        assertFalse(pipDecision.shouldRunDelayedRecovery)
        assertFalse(nonDirectDecision.shouldRebindImmediately)
        assertFalse(nonDirectDecision.shouldRunDelayedRecovery)
    }
}
