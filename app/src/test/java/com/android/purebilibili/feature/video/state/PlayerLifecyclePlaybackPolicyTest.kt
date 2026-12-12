package com.android.purebilibili.feature.video.state

import androidx.media3.common.Player
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerLifecyclePlaybackPolicyTest {

    @Test
    fun bufferingWithPlayWhenReadyIsTreatedAsActivePlayback() {
        assertTrue(
            isPlaybackActiveForLifecycle(
                isPlaying = false,
                playWhenReady = true,
                playbackState = Player.STATE_BUFFERING
            )
        )
    }

    @Test
    fun readyWithPlayWhenReadyIsTreatedAsActivePlayback() {
        assertTrue(
            isPlaybackActiveForLifecycle(
                isPlaying = false,
                playWhenReady = true,
                playbackState = Player.STATE_READY
            )
        )
    }

    @Test
    fun pausedReadyStateIsNotActivePlayback() {
        assertFalse(
            isPlaybackActiveForLifecycle(
                isPlaying = false,
                playWhenReady = false,
                playbackState = Player.STATE_READY
            )
        )
    }

    @Test
    fun endedWithPlayWhenReadyIsNotActivePlayback() {
        assertFalse(
            isPlaybackActiveForLifecycle(
                isPlaying = false,
                playWhenReady = true,
                playbackState = Player.STATE_ENDED
            )
        )
    }

    @Test
    fun resumeNeededWhenWasActiveButNowInactive() {
        assertTrue(
            shouldResumeAfterLifecyclePause(
                wasPlaybackActive = true,
                isPlaying = false,
                playWhenReady = false,
                playbackState = Player.STATE_READY
            )
        )
    }

    @Test
    fun resumeNotNeededWhenReadyPlaybackIntentStillExists() {
        assertFalse(
            shouldResumeAfterLifecyclePause(
                wasPlaybackActive = true,
                isPlaying = false,
                playWhenReady = true,
                playbackState = Player.STATE_READY
            )
        )
    }

    @Test
    fun resumeNotNeededWhenStillBuffering() {
        assertFalse(
            shouldResumeAfterLifecyclePause(
                wasPlaybackActive = true,
                isPlaying = false,
                playWhenReady = true,
                playbackState = Player.STATE_BUFFERING
            )
        )
    }

    @Test
    fun bufferingWithPlaybackIntentRemembersResumeIntent() {
        assertTrue(
            shouldRememberResumeIntentForBuffering(
                hasPendingResumeIntent = false,
                isPlaying = false,
                playWhenReady = true,
                playbackState = Player.STATE_BUFFERING
            )
        )
    }

    @Test
    fun sourceReplacementIdleKeepsResumeIntentWhenPlaybackWasActive() {
        assertTrue(
            shouldRememberResumeIntentForBuffering(
                hasPendingResumeIntent = false,
                isPlaying = false,
                playWhenReady = true,
                playbackState = Player.STATE_IDLE
            )
        )
    }

    @Test
    fun sourceReplacementIdleKeepsExistingResumeIntentEvenAfterPlayIntentDrops() {
        assertTrue(
            shouldRememberResumeIntentForBuffering(
                hasPendingResumeIntent = true,
                isPlaying = false,
                playWhenReady = false,
                playbackState = Player.STATE_IDLE
            )
        )
    }

    @Test
    fun pausedBufferingDoesNotCreateResumeIntent() {
        assertFalse(
            shouldRememberResumeIntentForBuffering(
                hasPendingResumeIntent = false,
                isPlaying = false,
                playWhenReady = false,
                playbackState = Player.STATE_BUFFERING
            )
        )
    }

    @Test
    fun pausesDuringBufferingCancelTheOldPlaybackRequest() {
        for (reason in listOf(
            Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
            Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE,
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY,
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS,
            Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM,
        )) {
            assertTrue(shouldClearResumeIntentForPlayWhenReadyChange(false, reason))
            assertFalse(shouldClearResumeIntentForPlayWhenReadyChange(true, reason))
        }
    }

    @Test
    fun temporaryFocusLossDoesNotTriggerPlaybackRecovery() {
        assertFalse(shouldAutoResumeAfterBufferingRecovery(
            hasPendingResumeIntent = true, isPlaying = false, playWhenReady = true,
            playbackState = Player.STATE_READY,
            suppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS,
        ))
    }

    @Test
    fun bufferingRecoveryAutoResumesOnlyWhenIntentWasLost() {
        assertTrue(
            shouldAutoResumeAfterBufferingRecovery(
                hasPendingResumeIntent = true,
                isPlaying = false,
                playWhenReady = false,
                playbackState = Player.STATE_READY
            )
        )
    }

    @Test
    fun bufferingRecoveryStillAutoResumesWhenReadyStateIsSilent() {
        assertTrue(
            shouldAutoResumeAfterBufferingRecovery(
                hasPendingResumeIntent = true,
                isPlaying = false,
                playWhenReady = true,
                playbackState = Player.STATE_READY
            )
        )
    }

    @Test
    fun volumeShouldRestoreWhenLifecycleResumesAndPlayerWasMutedByPauseFlow() {
        assertTrue(
            shouldRestorePlayerVolumeOnResume(
                shouldResume = true,
                currentVolume = 0f
            )
        )
    }

    @Test
    fun volumeShouldNotRestoreWhenLifecycleResumeIsNotNeeded() {
        assertFalse(
            shouldRestorePlayerVolumeOnResume(
                shouldResume = false,
                currentVolume = 0f,
                shouldEnsureAudible = false
            )
        )
    }

    @Test
    fun volumeShouldRestoreWhenPlayerIsMutedButForegroundNeedsAudiblePlayback() {
        assertTrue(
            shouldRestorePlayerVolumeOnResume(
                shouldResume = false,
                currentVolume = 0f,
                shouldEnsureAudible = true
            )
        )
    }
}
