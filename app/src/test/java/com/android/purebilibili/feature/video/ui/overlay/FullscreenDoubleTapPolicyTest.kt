package com.android.purebilibili.feature.video.ui.overlay

import androidx.media3.common.Player
import kotlin.test.Test
import kotlin.test.assertEquals

class FullscreenDoubleTapPolicyTest {

    @Test
    fun seekDisabled_alwaysTogglePlayPause() {
        assertEquals(
            FullscreenDoubleTapAction.TogglePlayPause,
            resolveFullscreenDoubleTapAction(relativeX = 0.1f, doubleTapSeekEnabled = false)
        )
        assertEquals(
            FullscreenDoubleTapAction.TogglePlayPause,
            resolveFullscreenDoubleTapAction(relativeX = 0.9f, doubleTapSeekEnabled = false)
        )
    }

    @Test
    fun seekEnabled_leftZoneSeekBackward() {
        assertEquals(
            FullscreenDoubleTapAction.SeekBackward,
            resolveFullscreenDoubleTapAction(relativeX = 0.2f, doubleTapSeekEnabled = true)
        )
    }

    @Test
    fun seekEnabled_centerZoneTogglePlayPause() {
        assertEquals(
            FullscreenDoubleTapAction.TogglePlayPause,
            resolveFullscreenDoubleTapAction(relativeX = 0.5f, doubleTapSeekEnabled = true)
        )
    }

    @Test
    fun seekEnabled_rightZoneSeekForward() {
        assertEquals(
            FullscreenDoubleTapAction.SeekForward,
            resolveFullscreenDoubleTapAction(relativeX = 0.8f, doubleTapSeekEnabled = true)
        )
    }

    @Test
    fun seekEnabled_pausedPlaybackAlwaysTogglePlayPause() {
        assertEquals(
            FullscreenDoubleTapAction.TogglePlayPause,
            resolveFullscreenDoubleTapAction(
                relativeX = 0.1f,
                doubleTapSeekEnabled = true,
                playWhenReady = false
            )
        )
        assertEquals(
            FullscreenDoubleTapAction.TogglePlayPause,
            resolveFullscreenDoubleTapAction(
                relativeX = 0.9f,
                doubleTapSeekEnabled = true,
                playWhenReady = false
            )
        )
    }

    @Test
    fun seekEnabled_silentReadyPlaybackAlwaysTogglePlayPause() {
        assertEquals(
            FullscreenDoubleTapAction.TogglePlayPause,
            resolveFullscreenDoubleTapAction(
                relativeX = 0.1f,
                doubleTapSeekEnabled = true,
                playWhenReady = true,
                isPlaying = false,
                playbackState = Player.STATE_READY
            )
        )
        assertEquals(
            FullscreenDoubleTapAction.TogglePlayPause,
            resolveFullscreenDoubleTapAction(
                relativeX = 0.9f,
                doubleTapSeekEnabled = true,
                playWhenReady = true,
                isPlaying = false,
                playbackState = Player.STATE_READY
            )
        )
    }

    @Test
    fun seekFeedbackEvent_incrementsGenerationAndFormatsDirection() {
        val forward = nextFullscreenSeekFeedbackEvent(
            previousGeneration = 7L,
            deltaSeconds = 30
        )
        val backward = nextFullscreenSeekFeedbackEvent(
            previousGeneration = forward.generation,
            deltaSeconds = -15
        )

        assertEquals(8L, forward.generation)
        assertEquals("+30s", forward.text)
        assertEquals(true, forward.forward)
        assertEquals(9L, backward.generation)
        assertEquals("-15s", backward.text)
        assertEquals(false, backward.forward)
    }

    @Test
    fun seekBurst_accumulatesSameDirectionWithinWindowAndResetsOnFlipOrExpiry() {
        val first = resolveNextDoubleTapSeekBurst(
            previous = null,
            forward = true,
            deltaSeconds = 10,
            nowMs = 1_000L,
        )
        val second = resolveNextDoubleTapSeekBurst(
            previous = first,
            forward = true,
            deltaSeconds = 10,
            nowMs = 1_600L,
        )
        val flipped = resolveNextDoubleTapSeekBurst(
            previous = second,
            forward = false,
            deltaSeconds = 10,
            nowMs = 1_800L,
        )
        val expired = resolveNextDoubleTapSeekBurst(
            previous = flipped,
            forward = false,
            deltaSeconds = 10,
            nowMs = 3_000L,
        )

        assertEquals("+10s", first.label)
        assertEquals("+20s", second.label)
        assertEquals("-10s", flipped.label)
        assertEquals("-10s", expired.label)
        assertEquals(4L, expired.generation)
    }

    @Test
    fun seekDeltaSeconds_usesActualDistanceWhenDurationKnown() {
        assertEquals(
            5,
            resolveDoubleTapSeekDeltaSeconds(
                requestedSeconds = 10,
                previousPositionMs = 55_000L,
                newPositionMs = 60_000L,
                durationMs = 60_000L,
            ),
        )
        assertEquals(
            10,
            resolveDoubleTapSeekDeltaSeconds(
                requestedSeconds = 10,
                previousPositionMs = 12_000L,
                newPositionMs = 22_000L,
                durationMs = 0L,
            ),
        )
    }

    @Test
    fun seekWaveHelpers_clampDeltaAndComputeStaggeredAlphas() {
        assertEquals(0L, clampSeekWaveFrameDeltaMs(-5L))
        assertEquals(12L, clampSeekWaveFrameDeltaMs(12L))
        assertEquals(17L, clampSeekWaveFrameDeltaMs(250L))

        assertEquals(1f, resolveSeekWaveChevronAlpha(0.2f, index = 0), 0.001f)
        assertEquals(0f, resolveSeekWaveChevronAlpha(0.05f, index = 2), 0.001f)
        assertEquals(1f, resolveSeekWaveRippleAlpha(0.5f), 0.001f)
        assertEquals(0f, resolveSeekWaveRippleAlpha(1f), 0.001f)

        assertEquals(10, parseDirectionalSeekSeconds("+10s"))
        assertEquals(-15, parseDirectionalSeekSeconds("-15s"))
        assertEquals(null, parseDirectionalSeekSeconds("OP"))
        assertEquals(null, parseDirectionalSeekSeconds("+10s · 01:20"))
    }
}
