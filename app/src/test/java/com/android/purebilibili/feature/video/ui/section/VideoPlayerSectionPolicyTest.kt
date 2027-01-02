package com.android.purebilibili.feature.video.ui.section

import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.AppFoldableDisplayRole
import com.android.purebilibili.feature.video.playback.session.PlaybackSeekSessionState
import com.android.purebilibili.feature.video.playback.session.startPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.syncPlaybackSeekSession
import com.android.purebilibili.feature.video.playback.session.updatePlaybackSeekInteraction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VideoPlayerSectionPolicyTest {
    @Test
    fun predictiveBackCancelKeepsTheRenderedSurfaceUntilItsGenerationChanges() {
        val output = RenderedVideoOutput()
        val first = 42 to 1L
        assertTrue(output.needsRebind(true, true, first))
        output.identity = first
        assertFalse(output.needsRebind(true, true, 42 to 1L))
        assertTrue(output.needsRebind(true, true, 42 to 3L))
        assertTrue(output.needsRebind(true, true, null))
        assertTrue(output.needsRebind(false, true, first))
        assertTrue(output.needsRebind(true, false, first))
    }

    @Test
    fun predictiveBackCancelRetainsAPausedTextureButRecoversAReplacedTexture() {
        val output = RenderedVideoOutput().apply { identity = 51 }
        assertFalse(output.needsRebind(true, true, 51))
        assertTrue(output.needsRebind(true, true, 52))
    }

    @Test
    fun danmakuPausesForTransitionOnlyWhenTheLiveSurfaceIsNotVisible() {
        assertFalse(
            shouldPauseDanmakuForTransition(
                suppressOverlayControlsForTransition = true,
                effectiveSharedSurfaceVisible = true,
            )
        )
        assertTrue(
            shouldPauseDanmakuForTransition(
                suppressOverlayControlsForTransition = true,
                effectiveSharedSurfaceVisible = false,
            )
        )
        assertFalse(
            shouldPauseDanmakuForTransition(
                suppressOverlayControlsForTransition = false,
                effectiveSharedSurfaceVisible = false,
            )
        )
    }


    @Test
    fun `paused video recovers after stop or output replacement even with known dimensions`() {
        for ((stopped, lost) in listOf(true to false, false to true, true to true)) {
            val recover = shouldRestorePausedVideo(
                directVideo = true, playWhenReady = false, stopped = stopped, outputLost = lost,
            )
            assertTrue(shouldStartForegroundSurfaceRecovery(
                hasPlayerView = true, shouldBindInlinePlayerView = true, isInPipMode = false,
                needsSurfaceRecovery = recover, videoWidth = 1920, videoHeight = 1080,
            ))
        }
        assertFalse(shouldRestorePausedVideo(true, false, stopped = false, outputLost = false))
        assertFalse(shouldRestorePausedVideo(false, false, stopped = true, outputLost = true))
        assertFalse(shouldRestorePausedVideo(true, true, stopped = true, outputLost = true))
    }

    @Test
    fun `only advancing playback without a frame on the same output needs another bind`() {
        assertTrue(shouldRecoverMissingPausedOutput(true, false, true, true))
        assertFalse(shouldRecoverMissingPausedOutput(false, false, true, true))
        assertFalse(shouldRecoverMissingPausedOutput(true, true, true, true))
        assertFalse(shouldRecoverMissingPausedOutput(true, false, false, true))
        assertFalse(shouldRecoverMissingPausedOutput(true, false, true, false))
    }

    @Test
    fun `portrait preview accepts shared entry and exact pager part but rejects stale selections`() {
        assertTrue(matchesPortraitExitMedia("BV1", 12L, "BV1"))
        assertTrue(matchesPortraitExitMedia("BV1", 12L, "BV1#12"))
        assertFalse(matchesPortraitExitMedia("BV1", 12L, "BV1#13"))
        assertFalse(matchesPortraitExitMedia("BV1", 12L, "BV2#12"))
        assertFalse(matchesPortraitExitMedia("BV1", 0L, "BV1"))
        assertFalse(matchesPortraitExitMedia("BV1", 12L, null))
    }


    @Test
    fun inlineAmbientCapture_stopsWhenPortraitFullscreenOwnsPlayback() {
        assertTrue(
            shouldCaptureInlineStatusBarAmbientFrame(
                contentTopInsetPx = 48f,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                hostLifecycleStarted = true,
                statusBarHazeEnabled = true,
            )
        )
        assertFalse(
            shouldCaptureInlineStatusBarAmbientFrame(
                contentTopInsetPx = 48f,
                isFullscreen = false,
                isPortraitFullscreen = true,
                isInPipMode = false,
                hostLifecycleStarted = true,
                statusBarHazeEnabled = true,
            )
        )
        assertFalse(
            shouldCaptureInlineStatusBarAmbientFrame(
                contentTopInsetPx = 0f,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                hostLifecycleStarted = true,
                statusBarHazeEnabled = true,
            )
        )
    }

    @Test
    fun inlinePlayerGestures_disabledWhilePortraitFullscreenOwnsTouch() {
        assertTrue(shouldEnableInlinePlayerGestures(isPortraitFullscreen = false))
        assertFalse(shouldEnableInlinePlayerGestures(isPortraitFullscreen = true))
    }

    @Test
    fun inlineDanmakuHostEffects_stoppedDuringPortraitFullscreen() {
        assertTrue(
            shouldRunVideoPlayerDanmakuHostEffects(
                danmakuHostActive = true,
                hostLifecycleStarted = true,
                isPortraitFullscreen = false,
            )
        )
        assertFalse(
            shouldRunVideoPlayerDanmakuHostEffects(
                danmakuHostActive = true,
                hostLifecycleStarted = true,
                isPortraitFullscreen = true,
            )
        )
    }


    @Test
    fun progressPolling_stopsWhenPlayerChromeAndSeekInteractionsAreIdle() {
        assertFalse(
            shouldPollVideoPlayerProgress(
                controlsVisible = false,
                gestureVisible = false,
                isSliderMoving = false,
                hasPendingSeek = false
            )
        )
        assertTrue(
            shouldPollVideoPlayerProgress(
                controlsVisible = true,
                gestureVisible = false,
                isSliderMoving = false,
                hasPendingSeek = false
            )
        )
        assertTrue(
            shouldPollVideoPlayerProgress(
                controlsVisible = false,
                gestureVisible = false,
                isSliderMoving = true,
                hasPendingSeek = false
            )
        )
        assertTrue(
            shouldPollVideoPlayerProgress(
                controlsVisible = false,
                gestureVisible = false,
                isSliderMoving = false,
                hasPendingSeek = true
            )
        )
    }


    @Test
    fun coverCorner_sharedReturnKeepsFrozenSourceCardCorner() {
        assertEquals(
            18,
            resolveVideoPlayerCoverCornerDp(
                sourceCornerDp = 18,
                playerCornerDp = 12,
                preserveSourceCardCornerDuringSharedReturn = true,
            )
        )
    }

    @Test
    fun coverCorner_normalPlayerKeepsPlayerCorner() {
        assertEquals(
            12,
            resolveVideoPlayerCoverCornerDp(
                sourceCornerDp = 18,
                playerCornerDp = 12,
                preserveSourceCardCornerDuringSharedReturn = false,
            )
        )
    }

    @Test
    fun playerControls_areHiddenWhenEnteringVideo() {
        assertFalse(INITIAL_PLAYER_CONTROLS_VISIBLE)
        assertTrue(INITIAL_PLAYER_CHROME_AUTO_HIDE_HANDLED)
    }

    @Test
    fun playerInteractionIdentity_tracksActualMediaAcrossAutoAdvance() {
        assertEquals(
            "BV-next_202",
            resolvePlayerInteractionIdentity(
                routeBvid = "BV-route",
                playbackBvid = "BV-next",
                playbackCid = 202L
            )
        )
        assertEquals(
            "BV-route_303",
            resolvePlayerInteractionIdentity(
                routeBvid = "BV-route",
                playbackBvid = "",
                playbackCid = 303L
            )
        )
    }

    @Test
    fun dragStart_ignoresBottomControlZone() {
        assertTrue(
            shouldIgnoreVideoPlayerDragStart(
                offsetY = 940f,
                containerHeightPx = 1_000f,
                topGestureExclusionPx = 48f,
                bottomGestureExclusionPx = 120f
            )
        )
    }

    @Test
    fun dragStart_allowsCenterZoneAboveBottomControls() {
        assertFalse(
            shouldIgnoreVideoPlayerDragStart(
                offsetY = 700f,
                containerHeightPx = 1_000f,
                topGestureExclusionPx = 48f,
                bottomGestureExclusionPx = 120f
            )
        )
    }

    @Test
    fun fullscreenDragStart_ignoresHorizontalSystemGestureEdges() {
        assertTrue(shouldIgnoreVideoPlayerHorizontalEdgeDragStart(20f, 1_000f, true, 48f))
        assertTrue(shouldIgnoreVideoPlayerHorizontalEdgeDragStart(980f, 1_000f, true, 48f))
        assertFalse(shouldIgnoreVideoPlayerHorizontalEdgeDragStart(500f, 1_000f, true, 48f))
        assertFalse(shouldIgnoreVideoPlayerHorizontalEdgeDragStart(20f, 1_000f, false, 48f))
    }

    @Test
    fun fullscreenHiddenControls_appliesDedicatedBottomSystemGestureExclusion() {
        val exclusions = resolveVideoPlayerGestureVerticalExclusions(
            containerHeightPx = 400f,
            isFullscreen = true,
            controlsVisible = false,
            requestedBottomControlsExclusionPx = 0f,
            inlineTopExclusionPx = INLINE_PLAYER_TOP_GESTURE_EXCLUSION_DP.toFloat(),
            inlineBottomExclusionPx = INLINE_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.toFloat(),
            fullscreenEdgeExclusionPx = FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.toFloat(),
            fullscreenBottomExclusionPx = FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.toFloat(),
        )
        assertEquals(FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.toFloat(), exclusions.topPx, 0.001f)
        assertEquals(FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.toFloat(), exclusions.bottomPx, 0.001f)
        assertTrue(
            shouldIgnoreVideoPlayerDragStart(
                offsetY = 348f,
                containerHeightPx = 400f,
                topGestureExclusionPx = exclusions.topPx,
                bottomGestureExclusionPx = exclusions.bottomPx,
            )
        )
        assertFalse(
            shouldIgnoreVideoPlayerDragStart(
                offsetY = 320f,
                containerHeightPx = 400f,
                topGestureExclusionPx = exclusions.topPx,
                bottomGestureExclusionPx = exclusions.bottomPx,
            )
        )
    }


    @Test
    fun dragStart_ignoresProgressPreviewZoneAboveBottomControls() {
        assertTrue(
            shouldIgnoreVideoPlayerDragStart(
                offsetY = 830f,
                containerHeightPx = 1_000f,
                topGestureExclusionPx = 48f,
                bottomGestureExclusionPx = 186f
            )
        )
    }

    @Test
    fun inlineGestureExclusions_allowLowerVideoZoneWhileKeepingHalfOfShortPlayerInteractive() {
        val defaultInlineExclusions = resolveVideoPlayerGestureVerticalExclusions(
            containerHeightPx = 220f,
            isFullscreen = false,
            controlsVisible = false,
            requestedBottomControlsExclusionPx = 0f,
            inlineTopExclusionPx = INLINE_PLAYER_TOP_GESTURE_EXCLUSION_DP.toFloat(),
            inlineBottomExclusionPx = INLINE_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.toFloat(),
            fullscreenEdgeExclusionPx = FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.toFloat()
        )
        assertFalse(
            shouldIgnoreVideoPlayerDragStart(
                offsetY = 200f,
                containerHeightPx = 220f,
                topGestureExclusionPx = defaultInlineExclusions.topPx,
                bottomGestureExclusionPx = defaultInlineExclusions.bottomPx
            )
        )
        assertTrue(
            shouldIgnoreVideoPlayerDragStart(
                offsetY = 212f,
                containerHeightPx = 220f,
                topGestureExclusionPx = defaultInlineExclusions.topPx,
                bottomGestureExclusionPx = defaultInlineExclusions.bottomPx
            )
        )

        val shortPlayerExclusions = resolveVideoPlayerGestureVerticalExclusions(
            containerHeightPx = 60f,
            isFullscreen = false,
            controlsVisible = true,
            requestedBottomControlsExclusionPx = 100f,
            inlineTopExclusionPx = INLINE_PLAYER_TOP_GESTURE_EXCLUSION_DP.toFloat(),
            inlineBottomExclusionPx = INLINE_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.toFloat(),
            fullscreenEdgeExclusionPx = FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.toFloat()
        )
        assertEquals(20f, shortPlayerExclusions.topPx, 0.001f)
        assertEquals(10f, shortPlayerExclusions.bottomPx, 0.001f)
    }

    @Test
    fun gestureSeekDuration_usesFallbackWhenPlayerDurationIsUnset() {
        assertEquals(
            120_000L,
            resolveGestureSeekableDurationMs(
                playbackDurationMs = 0L,
                fallbackDurationMs = 120_000L
            )
        )
    }

    @Test
    fun relativeSeekTarget_clampsBackwardAtZero() {
        assertEquals(
            0L,
            resolveRelativeSeekTargetPosition(
                currentPositionMs = 3_000L,
                deltaMs = -10_000L,
                durationMs = 120_000L
            )
        )
    }

    @Test
    fun relativeSeekTarget_clampsForwardAtKnownDuration() {
        assertEquals(
            120_000L,
            resolveRelativeSeekTargetPosition(
                currentPositionMs = 118_000L,
                deltaMs = 10_000L,
                durationMs = 120_000L
            )
        )
    }

    @Test
    fun relativeSeekTarget_keepsOpenEndedStreamsUnclamped() {
        assertEquals(
            65_000L,
            resolveRelativeSeekTargetPosition(
                currentPositionMs = 55_000L,
                deltaMs = 10_000L,
                durationMs = 0L
            )
        )
    }

    @Test
    fun systemStreamVolumeFromGesture_increasesOnUpwardDrag() {
        assertEquals(
            9,
            resolveSystemStreamVolumeFromGesture(
                startVolumeStep = 5,
                maxVolumeStep = 15,
                totalDragDistanceY = -300f,
                screenHeightPx = 1_200f,
                gestureSensitivity = 1.0f
            )
        )
    }

    @Test
    fun systemStreamVolumeFromGesture_decreasesOnDownwardDrag() {
        assertEquals(
            2,
            resolveSystemStreamVolumeFromGesture(
                startVolumeStep = 5,
                maxVolumeStep = 15,
                totalDragDistanceY = 240f,
                screenHeightPx = 1_200f,
                gestureSensitivity = 1.0f
            )
        )
    }

    @Test
    fun systemStreamVolumeFromGesture_clampsToSystemRange() {
        assertEquals(
            15,
            resolveSystemStreamVolumeFromGesture(
                startVolumeStep = 14,
                maxVolumeStep = 15,
                totalDragDistanceY = -1_200f,
                screenHeightPx = 1_200f,
                gestureSensitivity = 2.0f
            )
        )
        assertEquals(
            0,
            resolveSystemStreamVolumeFromGesture(
                startVolumeStep = 1,
                maxVolumeStep = 15,
                totalDragDistanceY = 1_200f,
                screenHeightPx = 1_200f,
                gestureSensitivity = 2.0f
            )
        )
    }

    @Test
    fun systemStreamVolumeFromGesture_returnsZeroForInvalidSystemRange() {
        assertEquals(
            0,
            resolveSystemStreamVolumeFromGesture(
                startVolumeStep = 5,
                maxVolumeStep = 0,
                totalDragDistanceY = -300f,
                screenHeightPx = 1_200f,
                gestureSensitivity = 1.0f
            )
        )
    }

    @Test
    fun incrementalLevelGestureValue_tracksContinuouslyAndReversesImmediatelyAtBounds() {
        val pushedPastMax = resolveIncrementalLevelGestureValue(
            currentFraction = 0.90f,
            dragDeltaY = -500f,
            gestureHeightPx = 1_000f,
            gestureSensitivity = 1.0f,
        )
        assertEquals(1f, pushedPastMax, 0.0001f)

        // Reversing downward from 100% responds immediately with zero dead air.
        val reversedDown = resolveIncrementalLevelGestureValue(
            currentFraction = pushedPastMax,
            dragDeltaY = 20f,
            gestureHeightPx = 1_000f,
            gestureSensitivity = 1.0f,
        )
        assertEquals(0.98f, reversedDown, 0.0001f)

        val pushedPastMin = resolveIncrementalLevelGestureValue(
            currentFraction = 0.05f,
            dragDeltaY = 400f,
            gestureHeightPx = 1_000f,
            gestureSensitivity = 1.0f,
        )
        assertEquals(0f, pushedPastMin, 0.0001f)

        val reversedUp = resolveIncrementalLevelGestureValue(
            currentFraction = pushedPastMin,
            dragDeltaY = -15f,
            gestureHeightPx = 1_000f,
            gestureSensitivity = 1.0f,
        )
        assertEquals(0.015f, reversedUp, 0.0001f)
    }

    @Test
    fun continuousVolumeFraction_alignsMuteIconZeroAndAudibleOnePercent() {
        assertEquals(0, resolveVolumeStreamStepFromContinuousFraction(0f, maxVolumeStep = 15))
        assertEquals(0, resolveVolumeStreamStepFromContinuousFraction(0.004f, maxVolumeStep = 15))
        assertEquals(1, resolveVolumeStreamStepFromContinuousFraction(0.006f, maxVolumeStep = 15))
        assertEquals(10, resolveVolumeStreamStepFromContinuousFraction(0.65f, maxVolumeStep = 15))
        assertEquals(15, resolveVolumeStreamStepFromContinuousFraction(1f, maxVolumeStep = 15))
        assertEquals(0, resolveVolumeStreamStepFromContinuousFraction(0.65f, maxVolumeStep = 0))
    }

    @Test
    fun volumeGestureCap_clampsUpwardDragAndUnlocksOnReenterOrDarkModeOverride() {
        assertEquals(
            0.5f,
            resolveEffectiveVolumeGestureCapFraction(
                maxPercent = 80,
                darkCapEnabled = true,
                darkMaxPercent = 50,
                isDarkTheme = true,
            ),
            0.0001f,
        )
        assertEquals(
            0.8f,
            resolveEffectiveVolumeGestureCapFraction(
                maxPercent = 80,
                darkCapEnabled = true,
                darkMaxPercent = 50,
                isDarkTheme = false,
            ),
            0.0001f,
        )

        // 首次从低于上限处上滑超上限 -> 钳位并标记 hitCap
        val clamped = resolveCappedVolumeGestureFraction(
            currentFraction = 0.4f,
            proposedFraction = 0.72f,
            startFraction = 0.4f,
            capFraction = 0.6f,
            isUnlockedForGesture = false,
            nowMs = 10_000L,
            lastCapHitAtMs = 0L,
        )
        assertEquals(0.6f, clamped.appliedFraction, 0.0001f)
        assertTrue(clamped.hitCap)
        assertFalse(clamped.unlockedByReenter)

        // 3 秒内再次上滑 -> 解锁放行
        val reenterUnlocked = resolveCappedVolumeGestureFraction(
            currentFraction = 0.6f,
            proposedFraction = 0.75f,
            startFraction = 0.6f,
            capFraction = 0.6f,
            isUnlockedForGesture = false,
            nowMs = 12_500L,
            lastCapHitAtMs = 10_000L,
        )
        assertEquals(0.75f, reenterUnlocked.appliedFraction, 0.0001f)
        assertFalse(reenterUnlocked.hitCap)
        assertTrue(reenterUnlocked.unlockedByReenter)

        // 超过 3 秒后再次上滑 -> 重新拦截
        val relocked = resolveCappedVolumeGestureFraction(
            currentFraction = 0.6f,
            proposedFraction = 0.75f,
            startFraction = 0.6f,
            capFraction = 0.6f,
            isUnlockedForGesture = false,
            nowMs = 14_000L,
            lastCapHitAtMs = 10_000L,
        )
        assertEquals(0.6f, relocked.appliedFraction, 0.0001f)
        assertTrue(relocked.hitCap)

        // 起滑时已高于上限 -> 不强制拉低
        val startedAboveCap = resolveCappedVolumeGestureFraction(
            currentFraction = 0.8f,
            proposedFraction = 0.85f,
            startFraction = 0.8f,
            capFraction = 0.6f,
            isUnlockedForGesture = false,
            nowMs = 20_000L,
            lastCapHitAtMs = 0L,
        )
        assertEquals(0.85f, startedAboveCap.appliedFraction, 0.0001f)
        assertFalse(startedAboveCap.hitCap)

        // 向下调音量永远不拦截
        val downward = resolveCappedVolumeGestureFraction(
            currentFraction = 0.6f,
            proposedFraction = 0.3f,
            startFraction = 0.6f,
            capFraction = 0.6f,
            isUnlockedForGesture = false,
            nowMs = 20_000L,
            lastCapHitAtMs = 0L,
        )
        assertEquals(0.3f, downward.appliedFraction, 0.0001f)
        assertFalse(downward.hitCap)
    }

    @Test
    fun brightnessWriteGate_throttlesNoiseButAlwaysCommitsZeroAndFullEndpoints() {
        assertFalse(shouldApplyGestureBrightnessUpdate(targetFraction = 0.504f, lastAppliedFraction = 0.50f))
        assertTrue(shouldApplyGestureBrightnessUpdate(targetFraction = 0.511f, lastAppliedFraction = 0.50f))
        assertTrue(shouldApplyGestureBrightnessUpdate(targetFraction = 0f, lastAppliedFraction = 0.004f))
        assertFalse(shouldApplyGestureBrightnessUpdate(targetFraction = 0f, lastAppliedFraction = 0f))
        assertTrue(shouldApplyGestureBrightnessUpdate(targetFraction = 1f, lastAppliedFraction = 0.996f))
        assertFalse(shouldApplyGestureBrightnessUpdate(targetFraction = 1f, lastAppliedFraction = 1f))
    }

    @Test
    fun pinchExitFullscreen_onlyTriggersForInwardPinchWithoutConflictingGestures() {
        assertTrue(
            shouldTriggerPinchExitFullscreen(
                isFullscreen = true,
                isScreenLocked = false,
                twoFingerSpeedAxisLocked = false,
                currentViewportScale = 1.0f,
                cumulativeZoom = 0.78f,
                minExitZoom = 0.82f
            )
        )
        assertFalse(
            shouldTriggerPinchExitFullscreen(
                isFullscreen = true,
                isScreenLocked = false,
                twoFingerSpeedAxisLocked = true,
                currentViewportScale = 1.0f,
                cumulativeZoom = 0.78f,
                minExitZoom = 0.82f
            )
        )
        assertFalse(
            shouldTriggerPinchExitFullscreen(
                isFullscreen = true,
                isScreenLocked = false,
                twoFingerSpeedAxisLocked = false,
                currentViewportScale = 1.4f,
                cumulativeZoom = 0.78f,
                minExitZoom = 0.82f
            )
        )
    }

    @Test
    fun keepScreenAwake_onlyWhilePlaybackIsActiveOrStarting() {
        assertTrue(
            shouldKeepVideoPlaybackAwake(
                playWhenReady = true,
                isPlaying = true,
                playbackState = Player.STATE_READY
            )
        )
        assertTrue(
            shouldKeepVideoPlaybackAwake(
                playWhenReady = true,
                isPlaying = false,
                playbackState = Player.STATE_BUFFERING
            )
        )
    }

    @Test
    fun keepScreenAwake_releasesWhileReadyPlaybackIsSuppressed() {
        assertFalse(
            shouldKeepVideoPlaybackAwake(
                playWhenReady = true,
                isPlaying = false,
                playbackState = Player.STATE_READY
            )
        )
    }

    @Test
    fun keepScreenAwake_allowsSleepBeforeStartPausedAndEnded() {
        assertFalse(
            shouldKeepVideoPlaybackAwake(
                playWhenReady = false,
                isPlaying = false,
                playbackState = Player.STATE_IDLE
            )
        )
        assertFalse(
            shouldKeepVideoPlaybackAwake(
                playWhenReady = false,
                isPlaying = false,
                playbackState = Player.STATE_READY
            )
        )
        assertFalse(
            shouldKeepVideoPlaybackAwake(
                playWhenReady = true,
                isPlaying = false,
                playbackState = Player.STATE_ENDED
            )
        )
    }

    @Test
    fun danmakuSettingsScope_usesFullscreenFontProfileForBothFullscreenRoutes() {
        assertEquals(
            com.android.purebilibili.core.store.DanmakuSettingsScope.LANDSCAPE,
            resolveVideoPlayerDanmakuSettingsScope(
                isFullscreen = true,
                isPortraitFullscreen = false
            )
        )
        assertEquals(
            com.android.purebilibili.core.store.DanmakuSettingsScope.LANDSCAPE,
            resolveVideoPlayerDanmakuSettingsScope(
                isFullscreen = true,
                isPortraitFullscreen = true
            )
        )
        assertEquals(
            com.android.purebilibili.core.store.DanmakuSettingsScope.PORTRAIT,
            resolveVideoPlayerDanmakuSettingsScope(
                isFullscreen = false,
                isPortraitFullscreen = false
            )
        )
        assertEquals(
            com.android.purebilibili.core.store.DanmakuSettingsScope.LANDSCAPE,
            resolveVideoPlayerDanmakuSettingsScope(
                isFullscreen = false,
                isPortraitFullscreen = true
            )
        )
    }

    @Test
    fun tabletEmbeddedDanmaku_usesSameProfileAsFullscreenRegardlessOfOrientation() {
        for (isFullscreen in listOf(false, true)) {
            for (isPortraitFullscreen in listOf(false, true)) {
                assertEquals(
                    com.android.purebilibili.core.store.DanmakuSettingsScope.LANDSCAPE,
                    resolveVideoPlayerDanmakuSettingsScope(
                        isFullscreen = isFullscreen,
                        isPortraitFullscreen = isPortraitFullscreen,
                        useTabletLayout = true,
                    ),
                )
            }
        }
        assertEquals(
            com.android.purebilibili.core.store.DanmakuSettingsScope.PORTRAIT,
            resolveVideoPlayerDanmakuSettingsScope(
                isFullscreen = false,
                isPortraitFullscreen = false,
                useTabletLayout = false,
            ),
        )
    }

    @Test
    fun inlinePlayerTakeover_disablesKeepingLastFrame_whenPortraitFullscreenOwnsPlayback() {
        assertFalse(
            shouldKeepInlinePlayerContentOnReset(
                isPortraitFullscreen = true,
                forceCoverDuringReturnAnimation = false
            )
        )
        assertTrue(
            shouldKeepInlinePlayerContentOnReset(
                isPortraitFullscreen = false,
                forceCoverDuringReturnAnimation = false
            )
        )
    }

    @Test
    fun inlinePlayerTakeover_hidesInlinePlayerView_whenPortraitFullscreenOwnsPlayback() {
        assertFalse(
            shouldShowInlinePlayerView(
                isPortraitFullscreen = true,
                forceCoverDuringReturnAnimation = false
            )
        )
        assertTrue(
            shouldShowInlinePlayerView(
                isPortraitFullscreen = false,
                forceCoverDuringReturnAnimation = false
            )
        )
    }

    @Test
    fun forcedReturnTakeover_hidesInlinePlayerButKeepsItsSurfaceBound() {
        assertFalse(
            shouldKeepInlinePlayerContentOnReset(
                isPortraitFullscreen = false,
                forceCoverDuringReturnAnimation = true
            )
        )
        assertFalse(
            shouldShowInlinePlayerView(
                isPortraitFullscreen = false,
                forceCoverDuringReturnAnimation = true
            )
        )
        assertTrue(
            shouldBindInlinePlayerViewToPlayer(
                isPortraitFullscreen = false,
                hostLifecycleStarted = true,
                isInPipMode = false
            )
        )
    }

    @Test
    fun danmakuLayers_hidden_whenHostLifecycleStopped() {
        assertFalse(
            shouldShowDanmakuLayers(
                isInPipMode = false,
                danmakuEnabled = true,
                isPortraitFullscreen = false,
                pipNoDanmakuEnabled = false,
                hostLifecycleStarted = false
            )
        )
        assertTrue(
            shouldShowDanmakuLayers(
                isInPipMode = false,
                danmakuEnabled = true,
                isPortraitFullscreen = false,
                pipNoDanmakuEnabled = false,
                hostLifecycleStarted = true
            )
        )
    }

    @Test
    fun danmakuKeepsRenderingInVisibleSplitScreenAndPip() {
        assertTrue(shouldRunDanmakuRenderWork(true, Lifecycle.State.RESUMED, false, false))
        assertTrue(shouldRunDanmakuRenderWork(true, Lifecycle.State.STARTED, false, true))
        assertTrue(shouldRunDanmakuRenderWork(true, Lifecycle.State.STARTED, true, false))
    }

    @Test
    fun danmakuStopsWhenCoveredInSingleWindowOrOffscreen() {
        assertFalse(shouldRunDanmakuRenderWork(true, Lifecycle.State.STARTED, false, false))
        assertFalse(shouldRunDanmakuRenderWork(true, Lifecycle.State.CREATED, false, true))
        assertFalse(shouldRunDanmakuRenderWork(true, Lifecycle.State.CREATED, true, false))
        assertFalse(shouldRunDanmakuRenderWork(false, Lifecycle.State.STARTED, false, true))
    }

    @Test
    fun livePlayerSharedElement_enabledOnlyWhenAllGuardsPass() {
        assertTrue(
            shouldEnableLivePlayerSharedElement(
                transitionEnabled = true,
                allowLivePlayerSharedElement = true,
                hasSharedTransitionScope = true,
                hasAnimatedVisibilityScope = true
            )
        )
    }

    @Test
    fun livePlayerSharedElement_disabledWhenPredictiveBackRequiresStability() {
        assertFalse(
            shouldEnableLivePlayerSharedElement(
                transitionEnabled = true,
                allowLivePlayerSharedElement = false,
                hasSharedTransitionScope = true,
                hasAnimatedVisibilityScope = true
            )
        )
    }

    @Test
    fun livePlayerSharedElement_disabledWhenTransitionSwitchOff() {
        assertFalse(
            shouldEnableLivePlayerSharedElement(
                transitionEnabled = false,
                allowLivePlayerSharedElement = true,
                hasSharedTransitionScope = true,
                hasAnimatedVisibilityScope = true
            )
        )
    }

    @Test
    fun livePlayerSharedElement_disabledWhenReturnCoverTakesOverSharedBounds() {
        assertFalse(
            shouldEnableLivePlayerSharedElement(
                transitionEnabled = true,
                allowLivePlayerSharedElement = true,
                hasSharedTransitionScope = true,
                hasAnimatedVisibilityScope = true,
                forceCoverDuringReturnAnimation = true
            )
        )
    }

    @Test
    fun livePlayerSharedElement_disabledUnderHdrSurfaceOutput() {
        assertFalse(
            shouldEnableLivePlayerSharedElement(
                transitionEnabled = true,
                allowLivePlayerSharedElement = true,
                hasSharedTransitionScope = true,
                hasAnimatedVisibilityScope = true,
                requiresHdrSurfaceOutput = true
            )
        )
    }

    @Test
    fun playerSurfaceRebind_onlyWhenForegroundVideoSurfaceNeedsRecovery() {
        assertTrue(
            shouldRebindPlayerSurfaceOnForeground(
                hasPlayerView = true,
                isInPipMode = false,
                videoWidth = 0,
                videoHeight = 0,
                needsSurfaceRecovery = true
            )
        )
        assertFalse(
            shouldRebindPlayerSurfaceOnForeground(
                hasPlayerView = true,
                isInPipMode = false,
                videoWidth = 1920,
                videoHeight = 1080,
                needsSurfaceRecovery = false
            )
        )
        assertTrue(
            shouldRebindPlayerSurfaceOnForeground(
                hasPlayerView = true,
                isInPipMode = false,
                videoWidth = 1920,
                videoHeight = 1080,
                needsSurfaceRecovery = true
            )
        )
    }

    @Test
    fun playerSurfaceRebind_skipsOnlyWhenPipOrPlayerViewMissingOrSurfaceHealthy() {
        assertFalse(
            shouldRebindPlayerSurfaceOnForeground(
                hasPlayerView = true,
                isInPipMode = true,
                videoWidth = 1920,
                videoHeight = 1080,
                needsSurfaceRecovery = true
            )
        )
        assertTrue(
            shouldRebindPlayerSurfaceOnForeground(
                hasPlayerView = true,
                isInPipMode = false,
                videoWidth = 0,
                videoHeight = 1080,
                needsSurfaceRecovery = false
            )
        )
        assertFalse(
            shouldRebindPlayerSurfaceOnForeground(
                hasPlayerView = false,
                isInPipMode = false,
                videoWidth = 1920,
                videoHeight = 1080,
                needsSurfaceRecovery = true
            )
        )
    }

    @Test
    fun foregroundSurfaceRecovery_skipsRetryWhenSurfaceAlreadyHealthy() {
        assertFalse(
            shouldStartForegroundSurfaceRecovery(
                hasPlayerView = true,
                shouldBindInlinePlayerView = true,
                isInPipMode = false,
                needsSurfaceRecovery = false,
                videoWidth = 1920,
                videoHeight = 1080
            )
        )
        assertTrue(
            shouldStartForegroundSurfaceRecovery(
                hasPlayerView = true,
                shouldBindInlinePlayerView = true,
                isInPipMode = false,
                needsSurfaceRecovery = true,
                videoWidth = 0,
                videoHeight = 0
            )
        )
    }

    @Test
    fun foregroundSurfaceRecovery_runsOnlyForInlineForegroundPlayerView() {
        assertTrue(
            shouldStartForegroundSurfaceRecovery(
                hasPlayerView = true,
                shouldBindInlinePlayerView = true,
                isInPipMode = false
            )
        )
        assertFalse(
            shouldStartForegroundSurfaceRecovery(
                hasPlayerView = false,
                shouldBindInlinePlayerView = true,
                isInPipMode = false
            )
        )
        assertFalse(
            shouldStartForegroundSurfaceRecovery(
                hasPlayerView = true,
                shouldBindInlinePlayerView = false,
                isInPipMode = false
            )
        )
        assertFalse(
            shouldStartForegroundSurfaceRecovery(
                hasPlayerView = true,
                shouldBindInlinePlayerView = true,
                isInPipMode = true
            )
        )
    }

    @Test
    fun foregroundSurfaceRecovery_kicksPlaybackOnlyWhenRenderChainLooksStuck() {
        assertFalse(
            shouldKickPlaybackAfterSurfaceRecovery(
                playWhenReady = true,
                isPlaying = false,
                playbackState = Player.STATE_READY,
                suppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS,
            )
        )
        assertTrue(
            shouldKickPlaybackAfterSurfaceRecovery(
                playWhenReady = true,
                isPlaying = false,
                playbackState = androidx.media3.common.Player.STATE_READY
            )
        )
        assertTrue(
            shouldKickPlaybackAfterSurfaceRecovery(
                playWhenReady = true,
                isPlaying = false,
                playbackState = androidx.media3.common.Player.STATE_BUFFERING
            )
        )
        assertFalse(
            shouldKickPlaybackAfterSurfaceRecovery(
                playWhenReady = false,
                isPlaying = false,
                playbackState = androidx.media3.common.Player.STATE_READY
            )
        )
        assertFalse(
            shouldKickPlaybackAfterSurfaceRecovery(
                playWhenReady = true,
                isPlaying = true,
                playbackState = androidx.media3.common.Player.STATE_READY
            )
        )
        assertFalse(
            shouldKickPlaybackAfterSurfaceRecovery(
                playWhenReady = true,
                isPlaying = false,
                playbackState = androidx.media3.common.Player.STATE_READY,
                hasPlaybackResumeIntent = false
            )
        )
    }

    @Test
    fun foregroundRecoveryWatchdog_logsOnlyWhenNoFrameReturns() {
        assertTrue(
            shouldLogForegroundSurfaceRecoveryTimeout(
                hasRenderedFirstFrameSinceRecovery = false,
                playWhenReady = true,
                playbackState = androidx.media3.common.Player.STATE_READY
            )
        )
        assertTrue(
            shouldLogForegroundSurfaceRecoveryTimeout(
                hasRenderedFirstFrameSinceRecovery = false,
                playWhenReady = true,
                playbackState = androidx.media3.common.Player.STATE_BUFFERING
            )
        )
        assertFalse(
            shouldLogForegroundSurfaceRecoveryTimeout(
                hasRenderedFirstFrameSinceRecovery = true,
                playWhenReady = true,
                playbackState = androidx.media3.common.Player.STATE_READY
            )
        )
        assertFalse(
            shouldLogForegroundSurfaceRecoveryTimeout(
                hasRenderedFirstFrameSinceRecovery = false,
                playWhenReady = false,
                playbackState = androidx.media3.common.Player.STATE_READY
            )
        )
    }

    @Test
    fun playbackStallLogging_requiresMeaningfulDelayDuringActivePlayback() {
        assertTrue(
            shouldLogPlaybackStall(
                bufferingDurationMs = 900L,
                playWhenReady = true,
                currentPositionMs = 12_000L
            )
        )
        assertFalse(
            shouldLogPlaybackStall(
                bufferingDurationMs = 300L,
                playWhenReady = true,
                currentPositionMs = 12_000L
            )
        )
        assertFalse(
            shouldLogPlaybackStall(
                bufferingDurationMs = 900L,
                playWhenReady = false,
                currentPositionMs = 12_000L
            )
        )
        assertFalse(
            shouldLogPlaybackStall(
                bufferingDurationMs = 900L,
                playWhenReady = true,
                currentPositionMs = 0L
            )
        )
    }

    @Test
    fun inlinePlayerBinding_keepsSurfaceAttached_onlyWhenForegroundOrPip() {
        assertTrue(
            shouldBindInlinePlayerViewToPlayer(
                isPortraitFullscreen = false,
                hostLifecycleStarted = true,
                isInPipMode = false
            )
        )
        assertTrue(
            shouldBindInlinePlayerViewToPlayer(
                isPortraitFullscreen = false,
                hostLifecycleStarted = false,
                isInPipMode = true
            )
        )
    }

    @Test
    fun inlinePlayerBinding_detachesSurface_whenBackgroundedOrPortraitFullscreenOwnsPlayback() {
        assertFalse(
            shouldBindInlinePlayerViewToPlayer(
                isPortraitFullscreen = false,
                hostLifecycleStarted = false,
                isInPipMode = false
            )
        )
        assertFalse(
            shouldBindInlinePlayerViewToPlayer(
                isPortraitFullscreen = true,
                hostLifecycleStarted = true,
                isInPipMode = false
            )
        )
    }

    @Test
    fun inlinePlayerBinding_attachesBackgroundTarget_forLiveBackPreview() {
        assertTrue(
            shouldBindInlinePlayerViewToPlayer(
                isPortraitFullscreen = false,
                hostLifecycleStarted = false,
                isInPipMode = false,
                liveBackPreview = true
            )
        )
        assertFalse(
            shouldBindInlinePlayerViewToPlayer(
                isPortraitFullscreen = true,
                hostLifecycleStarted = false,
                isInPipMode = false,
                liveBackPreview = true
            )
        )
    }

    @Test
    fun inlinePlayerBinding_retainsExistingOutputDuringForegroundCardReturnOnly() {
        val retain = shouldRetainInlineSurfaceForCardReturn(
            cardMorphEnabled = true,
            entryRemoving = true,
            windowStarted = true,
            hasBoundPlayer = true,
        )
        assertTrue(retain)
        // 导航退场已把 entry 降为 CREATED，但前台原输出继续参与卡片交接。
        assertTrue(shouldBindInlinePlayerViewToPlayer(
            isPortraitFullscreen = false,
            hostLifecycleStarted = false,
            isInPipMode = false,
            retainBoundSurfaceForReturn = retain,
        ))
        // 竖屏播放器接管时，不能因外层卡片退场继续占用内联输出。
        assertFalse(shouldBindInlinePlayerViewToPlayer(
            isPortraitFullscreen = true,
            hostLifecycleStarted = false,
            isInPipMode = false,
            retainBoundSurfaceForReturn = retain,
        ))
        assertFalse(shouldRetainInlineSurfaceForCardReturn(true, true, false, true))
        assertFalse(shouldRetainInlineSurfaceForCardReturn(true, true, true, false))
        assertFalse(shouldRetainInlineSurfaceForCardReturn(true, false, true, true))
        assertFalse(shouldRetainInlineSurfaceForCardReturn(false, true, true, true))
    }

    @Test
    fun predictiveBackCancelRecovery_runsOnlyForTheCurrentBoundInlinePlayer() {
        assertTrue(
            shouldRecoverInlinePlayerAfterPredictiveBackCancel(
                recoveryGeneration = 1,
                hasPlayerView = true,
                shouldBindInlinePlayerView = true,
                isInPipMode = false
            )
        )
        assertFalse(
            shouldRecoverInlinePlayerAfterPredictiveBackCancel(
                recoveryGeneration = 1,
                hasPlayerView = true,
                shouldBindInlinePlayerView = false,
                isInPipMode = false
            )
        )
    }

    @Test
    fun danmakuReload_runsOnlyWhenForegroundHostCanActuallyLoad() {
        assertTrue(
            shouldLoadDanmakuForForegroundHost(
                hostLifecycleStarted = true,
                shouldLoadImmediately = true
            )
        )
        assertFalse(
            shouldLoadDanmakuForForegroundHost(
                hostLifecycleStarted = false,
                shouldLoadImmediately = true
            )
        )
        assertFalse(
            shouldLoadDanmakuForForegroundHost(
                hostLifecycleStarted = true,
                shouldLoadImmediately = false
            )
        )
    }

    @Test
    fun longPressSpeed_keepsHiResAtConfiguredSpeed() {
        val effective = resolveEffectiveLongPressSpeed(
            requestedSpeed = 3.0f,
            currentAudioQuality = 30251
        )

        assertEquals(3.0f, effective)
    }

    @Test
    fun longPressSpeed_honorsConfiguredSpeedForHiResAudio() {
        val effective = resolveEffectiveLongPressSpeed(
            requestedSpeed = 2.5f,
            currentAudioQuality = 30251
        )

        assertEquals(2.5f, effective)
    }

    @Test
    fun longPressSpeed_keepsStandardAudioAtRequestedHighSpeed() {
        val effective = resolveEffectiveLongPressSpeed(
            requestedSpeed = 3.0f,
            currentAudioQuality = 30280
        )

        assertTrue(effective == 3.0f)
    }

    @Test
    fun longPressSpeed_keepsRequestedLowSpeed() {
        val effective = resolveEffectiveLongPressSpeed(
            requestedSpeed = 1.25f,
            currentAudioQuality = 30280
        )

        assertTrue(effective == 1.25f)
    }

    @Test
    fun longPressPlaybackParameters_forceNaturalPitch() {
        val parameters = resolveLongPressPlaybackParameters(
            requestedSpeed = 1.25f,
            currentAudioQuality = 30280
        )

        assertEquals(1.25f, parameters.speed)
        assertEquals(1.0f, parameters.pitch)
    }

    @Test
    fun longPressPlaybackParameters_keepHiResConfiguredSpeedWithNaturalPitch() {
        val parameters = resolveLongPressPlaybackParameters(
            requestedSpeed = 3.0f,
            currentAudioQuality = 30251
        )

        assertEquals(PlaybackParameters(3.0f, 1.0f), parameters)
    }

    @Test
    fun explicitPlaybackParameters_keepHiResSpeedWithNaturalPitch() {
        val parameters = resolveSpeedSafePlaybackParameters(
            requestedSpeed = 2.0f,
            currentAudioQuality = 30251
        )

        assertEquals(PlaybackParameters(2.0f, 1.0f), parameters)
    }

    @Test
    fun longPressPlaybackParameters_keepStandardAudioRequestedHighSpeed() {
        val parameters = resolveLongPressPlaybackParameters(
            requestedSpeed = 3.0f,
            currentAudioQuality = 30280
        )

        assertEquals(PlaybackParameters(3.0f, 1.0f), parameters)
    }

    @Test
    fun longPressStart_capturesCurrentPlaybackParameters_whenNoLockIsActive() {
        val decision = resolveLongPressSpeedStartDecision(
            currentPlaybackParameters = PlaybackParameters(1.25f, 1.0f),
            previousOriginalPlaybackParameters = PlaybackParameters.DEFAULT,
            longPressSpeedLocked = false,
            requestedSpeed = 2.0f,
            currentAudioQuality = 30280
        )

        assertEquals(PlaybackParameters(1.25f, 1.0f), decision.originalPlaybackParameters)
        assertEquals(PlaybackParameters(2.0f, 1.0f), decision.targetPlaybackParameters)
        assertFalse(decision.clearExistingLock)
    }

    @Test
    fun longPressStart_preservesPreLockOriginalPlaybackParameters_whenLockAlreadyActive() {
        val decision = resolveLongPressSpeedStartDecision(
            currentPlaybackParameters = PlaybackParameters(2.0f, 1.0f),
            previousOriginalPlaybackParameters = PlaybackParameters(1.0f, 1.0f),
            longPressSpeedLocked = true,
            requestedSpeed = 2.0f,
            currentAudioQuality = 30280
        )

        assertEquals(PlaybackParameters(1.0f, 1.0f), decision.originalPlaybackParameters)
        assertEquals(PlaybackParameters(2.0f, 1.0f), decision.targetPlaybackParameters)
        assertFalse(decision.clearExistingLock)
    }

    @Test
    fun longPressStart_keepsLockedCustomSpeed_whenLockAlreadyActive() {
        val decision = resolveLongPressSpeedStartDecision(
            currentPlaybackParameters = PlaybackParameters(3.0f, 1.0f),
            previousOriginalPlaybackParameters = PlaybackParameters(1.0f, 1.0f),
            longPressSpeedLocked = true,
            requestedSpeed = 2.0f,
            currentAudioQuality = 30280
        )

        assertEquals(PlaybackParameters(1.0f, 1.0f), decision.originalPlaybackParameters)
        assertEquals(PlaybackParameters(3.0f, 1.0f), decision.targetPlaybackParameters)
        assertFalse(decision.clearExistingLock)
    }

    @Test
    fun longPressCompatHint_showsOnlyWhenRuntimeSpeedIsReducedFirstTime() {
        assertTrue(
            shouldShowHiResLongPressCompatHint(
                requestedSpeed = 3.0f,
                effectiveSpeed = 1.5f,
                hasShownHint = false
            )
        )
    }

    @Test
    fun longPressCompatHint_staysSilentAfterFirstReminderOrWithoutRuntimeReduction() {
        assertFalse(
            shouldShowHiResLongPressCompatHint(
                requestedSpeed = 3.0f,
                effectiveSpeed = 1.5f,
                hasShownHint = true
            )
        )
        assertFalse(
            shouldShowHiResLongPressCompatHint(
                requestedSpeed = 1.5f,
                effectiveSpeed = 1.5f,
                hasShownHint = false
            )
        )
        assertFalse(
            shouldShowHiResLongPressCompatHint(
                requestedSpeed = 3.0f,
                effectiveSpeed = 3.0f,
                hasShownHint = false
            )
        )
        assertFalse(
            shouldShowHiResLongPressCompatHint(
                requestedSpeed = 1.5004f,
                effectiveSpeed = 1.5f,
                hasShownHint = false
            )
        )
    }

    @Test
    fun autoFullscreenRequiresANewPlaybackEventAndOnlyEntersOnce() {
        fun enter(changed: Boolean = true, state: Int = Player.STATE_READY, play: Boolean = true,
                  enabled: Boolean = true, fullscreen: Boolean = false, entered: Boolean = false) =
            shouldEnterFullscreenOnPlaybackEvent(changed, state, play, enabled, fullscreen, entered)
        assertTrue(enter())
        assertFalse(enter(changed = false))
        assertFalse(enter(state = Player.STATE_BUFFERING))
        assertFalse(enter(play = false))
        assertFalse(enter(enabled = false))
        assertFalse(enter(fullscreen = true))
        assertFalse(enter(entered = true))
    }

    @Test
    fun autoExitFullscreen_allPartsKeepsFullscreenWhenNextPartWillPlay() {
        assertFalse(
            shouldAutoExitFullscreenOnPlaybackEnded(
                mode = com.android.purebilibili.core.store.AutoExitFullscreenMode.ALL_PARTS,
                isFullscreen = true,
                playbackState = Player.STATE_ENDED,
                willContinueToNextItem = true,
            )
        )
        assertTrue(
            shouldAutoExitFullscreenOnPlaybackEnded(
                mode = com.android.purebilibili.core.store.AutoExitFullscreenMode.ALL_PARTS,
                isFullscreen = true,
                playbackState = Player.STATE_ENDED,
                willContinueToNextItem = false,
            )
        )
        assertTrue(
            shouldAutoExitFullscreenOnPlaybackEnded(
                mode = com.android.purebilibili.core.store.AutoExitFullscreenMode.CURRENT_PART,
                isFullscreen = true,
                playbackState = Player.STATE_ENDED,
                willContinueToNextItem = true,
            )
        )
    }

    @Test
    fun autoplayChromeAutoHide_triggersOnceAfterFirstFrameWhilePlaying() {
        assertTrue(
            shouldAutoHidePlayerChromeOnPlaybackStart(
                showControls = true,
                hasAutoHiddenForCurrentVideo = false,
                isPlaying = true,
                isFirstFrameRendered = true,
                forceCoverDuringReturnAnimation = false,
                isSeekScrubbing = false
            )
        )
    }

    @Test
    fun autoplayChromeAutoHide_staysOffWhileSeekScrubbing() {
        assertFalse(
            shouldAutoHidePlayerChromeOnPlaybackStart(
                showControls = true,
                hasAutoHiddenForCurrentVideo = false,
                isPlaying = true,
                isFirstFrameRendered = true,
                forceCoverDuringReturnAnimation = false,
                isSeekScrubbing = true
            )
        )
    }

    @Test
    fun autoplayChromeAutoHide_staysOffForPausedForcedOrAlreadyHandledStates() {
        assertFalse(
            shouldAutoHidePlayerChromeOnPlaybackStart(
                showControls = false,
                hasAutoHiddenForCurrentVideo = false,
                isPlaying = true,
                isFirstFrameRendered = true,
                forceCoverDuringReturnAnimation = false,
                isSeekScrubbing = false
            )
        )
        assertFalse(
            shouldAutoHidePlayerChromeOnPlaybackStart(
                showControls = true,
                hasAutoHiddenForCurrentVideo = true,
                isPlaying = true,
                isFirstFrameRendered = true,
                forceCoverDuringReturnAnimation = false,
                isSeekScrubbing = false
            )
        )
        assertFalse(
            shouldAutoHidePlayerChromeOnPlaybackStart(
                showControls = true,
                hasAutoHiddenForCurrentVideo = false,
                isPlaying = false,
                isFirstFrameRendered = true,
                forceCoverDuringReturnAnimation = false,
                isSeekScrubbing = false
            )
        )
        assertFalse(
            shouldAutoHidePlayerChromeOnPlaybackStart(
                showControls = true,
                hasAutoHiddenForCurrentVideo = false,
                isPlaying = true,
                isFirstFrameRendered = false,
                forceCoverDuringReturnAnimation = false,
                isSeekScrubbing = false
            )
        )
        assertFalse(
            shouldAutoHidePlayerChromeOnPlaybackStart(
                showControls = true,
                hasAutoHiddenForCurrentVideo = false,
                isPlaying = true,
                isFirstFrameRendered = true,
                forceCoverDuringReturnAnimation = true,
                isSeekScrubbing = false
            )
        )
    }

    @Test
    fun longPressSpeedLock_triggersOnlyInTopOrBottomTargetZone() {
        assertTrue(
            shouldLockLongPressSpeedInTargetZone(
                longPressSpeedLockEnabled = true,
                isLongPressing = true,
                alreadyLocked = false,
                currentPointerY = 72f,
                containerHeightPx = 1_000f,
                lockZoneHeightPx = 120f
            )
        )
        assertTrue(
            shouldLockLongPressSpeedInTargetZone(
                longPressSpeedLockEnabled = true,
                isLongPressing = true,
                alreadyLocked = false,
                currentPointerY = 928f,
                containerHeightPx = 1_000f,
                lockZoneHeightPx = 120f
            )
        )
        assertFalse(
            shouldLockLongPressSpeedInTargetZone(
                longPressSpeedLockEnabled = false,
                isLongPressing = true,
                alreadyLocked = false,
                currentPointerY = 72f,
                containerHeightPx = 1_000f,
                lockZoneHeightPx = 120f
            )
        )
        assertFalse(
            shouldLockLongPressSpeedInTargetZone(
                isLongPressing = true,
                alreadyLocked = false,
                currentPointerY = 260f,
                containerHeightPx = 1_000f,
                lockZoneHeightPx = 120f
            )
        )
        assertFalse(
            shouldLockLongPressSpeedInTargetZone(
                isLongPressing = true,
                alreadyLocked = true,
                currentPointerY = 80f,
                containerHeightPx = 1_000f,
                lockZoneHeightPx = 120f
            )
        )
        assertFalse(
            shouldLockLongPressSpeedInTargetZone(
                isLongPressing = false,
                alreadyLocked = false,
                currentPointerY = 80f,
                containerHeightPx = 1_000f,
                lockZoneHeightPx = 120f
            )
        )
        assertFalse(
            shouldLockLongPressSpeedInTargetZone(
                isLongPressing = true,
                alreadyLocked = false,
                currentPointerY = 80f,
                containerHeightPx = 0f,
                lockZoneHeightPx = 120f
            )
        )
    }

    @Test
    fun longPressSpeedLock_requiresConfiguredDragDistanceBeforeLocking() {
        assertFalse(
            shouldLockLongPressSpeedInTargetZone(
                isLongPressing = true,
                alreadyLocked = false,
                currentPointerY = 72f,
                containerHeightPx = 1_000f,
                lockZoneHeightPx = 120f,
                accumulatedDragYPx = 20f,
                minDragDistancePx = 56f
            )
        )
        assertTrue(
            shouldLockLongPressSpeedInTargetZone(
                isLongPressing = true,
                alreadyLocked = false,
                currentPointerY = 72f,
                containerHeightPx = 1_000f,
                lockZoneHeightPx = 120f,
                accumulatedDragYPx = -80f,
                minDragDistancePx = 56f
            )
        )
    }

    @Test
    fun longPressSpeedLock_usesLowerSensitivityOutsideFullscreen() {
        val fullscreen = resolveLongPressSpeedLockSensitivityPolicy(isFullscreen = true)
        val inline = resolveLongPressSpeedLockSensitivityPolicy(isFullscreen = false)

        assertEquals(LONG_PRESS_SPEED_LOCK_ZONE_HEIGHT_DP, fullscreen.lockZoneHeightDp)
        assertTrue(fullscreen.minDragDistanceDp > 0)
        assertTrue(inline.lockZoneHeightDp < fullscreen.lockZoneHeightDp)
        assertTrue(inline.minDragDistanceDp > fullscreen.minDragDistanceDp)
    }

    @Test
    fun longPressSpeedLock_visualSeparatesMarkerFromPlaybackProgress() {
        val visual = resolveLongPressSpeedLockZoneVisualPolicy()

        assertEquals(0f, visual.zoneFillAlpha)
        assertEquals(0f, visual.borderAlpha)
        assertTrue(visual.edgeGradientAlpha > 0f)
        assertTrue(visual.centerMarkerAlpha > visual.edgeGradientAlpha)
        assertEquals(4, visual.centerMarkerHeightDp)
        assertEquals(0.22f, visual.centerMarkerWidthFraction)
        assertEquals(0, visual.bottomVisualOffsetDp)
    }

    @Test
    fun subtitleBottomOffset_tracksChromeAndSafeInsetsAcrossScreenShapes() {
        val density = 3f
        val hidden = resolveSubtitleBottomOffsetPx(
            isFullscreen = true,
            controlsVisible = false,
            navigationInsetPx = 0,
            bottomControlsHeightPx = 180,
            density = density
        )
        val visible = resolveSubtitleBottomOffsetPx(
            isFullscreen = true,
            controlsVisible = true,
            navigationInsetPx = 24,
            bottomControlsHeightPx = 132,
            density = density
        )

        assertEquals(72, hidden)
        assertEquals(180, visible)
        assertEquals(
            96,
            resolveSubtitleBottomOffsetPx(
                isFullscreen = false,
                controlsVisible = false,
                navigationInsetPx = 0,
                bottomControlsHeightPx = 0,
                density = density
            )
        )
        assertEquals(
            204,
            resolveSubtitleBottomOffsetPx(
                isFullscreen = false,
                controlsVisible = true,
                navigationInsetPx = 96,
                bottomControlsHeightPx = 180,
                density = density,
            ),
        )
        assertEquals(
            144,
            resolveSubtitleBottomOffsetPx(
                isFullscreen = false,
                controlsVisible = false,
                navigationInsetPx = 0,
                bottomControlsHeightPx = 0,
                density = density,
                persistentBottomOverlayHeightPx = 120,
            ),
        )
    }

    @Test
    fun subtitleBottomOffset_staysFixedWhenPositionIsLocked() {
        val hidden = resolveSubtitleBottomOffsetPx(
            isFullscreen = true,
            controlsVisible = false,
            positionLocked = true,
            navigationInsetPx = 12,
            bottomControlsHeightPx = 80,
            density = 2f
        )
        val visible = resolveSubtitleBottomOffsetPx(
            isFullscreen = true,
            controlsVisible = true,
            positionLocked = true,
            navigationInsetPx = 12,
            bottomControlsHeightPx = 80,
            density = 2f
        )

        assertEquals(hidden, visible)
    }

    @Test
    fun longPressSpeedLockHint_waitsUntilAccelerationEnds() {
        assertFalse(
            shouldShowLongPressSpeedLockHint(
                hintRequested = true,
                isLongPressing = true,
                isInPipMode = false,
            )
        )
        assertTrue(
            shouldShowLongPressSpeedLockHint(
                hintRequested = true,
                isLongPressing = false,
                isInPipMode = false,
            )
        )
    }

    @Test
    fun longPressSpeedFeedback_canBeDismissedWithoutChangingGestureState() {
        assertTrue(
            shouldShowLongPressSpeedFeedback(
                isLongPressing = true,
                isPlaybackSurfaceActive = true,
                hintDismissed = false,
                hintHidden = false,
            )
        )
        assertFalse(
            shouldShowLongPressSpeedFeedback(
                isLongPressing = true,
                isPlaybackSurfaceActive = true,
                hintDismissed = true,
                hintHidden = false,
            )
        )
        assertFalse(
            shouldShowLongPressSpeedFeedback(
                isLongPressing = true,
                isPlaybackSurfaceActive = false,
                hintDismissed = false,
                hintHidden = false,
            )
        )
        assertFalse(
            shouldShowLongPressSpeedFeedback(
                isLongPressing = true,
                isPlaybackSurfaceActive = true,
                hintDismissed = false,
                hintHidden = true,
            )
        )
    }


    @Test
    fun longPressExclusiveDrag_onlyConsumesBeforeSpeedIsLocked() {
        assertTrue(
            shouldConsumeExclusiveLongPressSpeedDrag(
                isLongPressing = true,
                longPressSpeedLocked = false
            )
        )
        assertFalse(
            shouldConsumeExclusiveLongPressSpeedDrag(
                isLongPressing = true,
                longPressSpeedLocked = true
            )
        )
        assertFalse(
            shouldConsumeExclusiveLongPressSpeedDrag(
                isLongPressing = false,
                longPressSpeedLocked = false
            )
        )
    }

    @Test
    fun lockedLongPressSpeedUnlock_requiresRightSideHoldAndDownwardDrag() {
        assertTrue(
            shouldUnlockLockedLongPressSpeedFromRightDownDrag(
                longPressSpeedLocked = true,
                isLongPressing = true,
                lockedAtGestureStart = true,
                startX = 720f,
                startY = 300f,
                currentY = 380f,
                containerWidthPx = 1_000f,
                holdDurationMs = 1_100L,
                minDownDragPx = 56f
            )
        )
        assertFalse(
            shouldUnlockLockedLongPressSpeedFromRightDownDrag(
                longPressSpeedLocked = true,
                isLongPressing = true,
                lockedAtGestureStart = false,
                startX = 720f,
                startY = 300f,
                currentY = 380f,
                containerWidthPx = 1_000f,
                holdDurationMs = 1_100L,
                minDownDragPx = 56f
            )
        )
        assertFalse(
            shouldUnlockLockedLongPressSpeedFromRightDownDrag(
                longPressSpeedLocked = true,
                isLongPressing = true,
                lockedAtGestureStart = true,
                startX = 420f,
                startY = 300f,
                currentY = 380f,
                containerWidthPx = 1_000f,
                holdDurationMs = 1_100L,
                minDownDragPx = 56f
            )
        )
        assertFalse(
            shouldUnlockLockedLongPressSpeedFromRightDownDrag(
                longPressSpeedLocked = true,
                isLongPressing = true,
                lockedAtGestureStart = true,
                startX = 720f,
                startY = 300f,
                currentY = 340f,
                containerWidthPx = 1_000f,
                holdDurationMs = 1_100L,
                minDownDragPx = 56f
            )
        )
        assertFalse(
            shouldUnlockLockedLongPressSpeedFromRightDownDrag(
                longPressSpeedLocked = true,
                isLongPressing = true,
                lockedAtGestureStart = true,
                startX = 720f,
                startY = 300f,
                currentY = 380f,
                containerWidthPx = 1_000f,
                holdDurationMs = 900L,
                minDownDragPx = 56f
            )
        )
    }

    @Test
    fun lockedLongPressSpeedUnlock_allowsSymmetricEdgeSwipeFromEitherSideWithoutOneSecondWait() {
        // 新一次长按（左半屏、未满 1 秒）上滑进入顶部锁速区即可对称解锁
        assertTrue(
            shouldUnlockLockedLongPressSpeed(
                longPressSpeedLocked = true,
                isLongPressing = true,
                lockedAtGestureStart = true,
                startX = 240f,
                startY = 400f,
                currentY = 120f,
                containerWidthPx = 1_000f,
                containerHeightPx = 1_000f,
                lockZoneHeightPx = 200f,
                accumulatedDragYPx = -280f,
                holdDurationMs = 200L,
                minDragDistancePx = 56f,
            )
        )
        // 新一次长按下滑进入底部锁速区即可对称解锁
        assertTrue(
            shouldUnlockLockedLongPressSpeed(
                longPressSpeedLocked = true,
                isLongPressing = true,
                lockedAtGestureStart = true,
                startX = 240f,
                startY = 500f,
                currentY = 860f,
                containerWidthPx = 1_000f,
                containerHeightPx = 1_000f,
                lockZoneHeightPx = 200f,
                accumulatedDragYPx = 360f,
                holdDurationMs = 150L,
                minDragDistancePx = 56f,
            )
        )
        // 同一次长按刚触发锁速（lockedAtGestureStart=false）不能立即误解锁（防 #1492 回归）
        assertFalse(
            shouldUnlockLockedLongPressSpeed(
                longPressSpeedLocked = true,
                isLongPressing = true,
                lockedAtGestureStart = false,
                startX = 240f,
                startY = 400f,
                currentY = 100f,
                containerWidthPx = 1_000f,
                containerHeightPx = 1_000f,
                lockZoneHeightPx = 200f,
                accumulatedDragYPx = -300f,
                holdDurationMs = 1_500L,
                minDragDistancePx = 56f,
            )
        )
        // 未滑入边缘区且不满足右侧满 1 秒下滑条件时，不解锁
        assertFalse(
            shouldUnlockLockedLongPressSpeed(
                longPressSpeedLocked = true,
                isLongPressing = true,
                lockedAtGestureStart = true,
                startX = 240f,
                startY = 500f,
                currentY = 620f,
                containerWidthPx = 1_000f,
                containerHeightPx = 1_000f,
                lockZoneHeightPx = 200f,
                accumulatedDragYPx = 120f,
                holdDurationMs = 300L,
                minDragDistancePx = 56f,
            )
        )
        // 解锁提示仅在锁定态非手动切速反馈时可见
        assertTrue(shouldShowLongPressSpeedUnlockHint(visible = true, longPressSpeedLocked = true, isManualSwitchFeedback = false))
        assertFalse(shouldShowLongPressSpeedUnlockHint(visible = true, longPressSpeedLocked = false, isManualSwitchFeedback = false))
        assertFalse(shouldShowLongPressSpeedUnlockHint(visible = true, longPressSpeedLocked = true, isManualSwitchFeedback = true))
    }


    @Test
    fun lockedLongPressSpeed_reappliesWhenPlaybackSpeedUnexpectedlyResets() {
        assertTrue(
            shouldReapplyLockedLongPressSpeed(
                longPressSpeedLocked = true,
                isLongPressing = false,
                observedPlaybackSpeed = 1.0f,
                lockedLongPressSpeed = 2.0f
            )
        )
        assertFalse(
            shouldReapplyLockedLongPressSpeed(
                longPressSpeedLocked = true,
                isLongPressing = true,
                observedPlaybackSpeed = 1.0f,
                lockedLongPressSpeed = 2.0f
            )
        )
        assertFalse(
            shouldReapplyLockedLongPressSpeed(
                longPressSpeedLocked = false,
                isLongPressing = false,
                observedPlaybackSpeed = 1.0f,
                lockedLongPressSpeed = 2.0f
            )
        )
    }

    @Test
    fun explicitPlaybackSpeedChange_clearsLockedLongPressSpeedBeforeApplyingUserSpeed() {
        assertTrue(
            shouldClearLockedLongPressSpeedForExplicitSpeedChange(
                longPressSpeedLocked = true,
                isLongPressing = false
            )
        )
        assertFalse(
            shouldClearLockedLongPressSpeedForExplicitSpeedChange(
                longPressSpeedLocked = true,
                isLongPressing = true
            )
        )
        assertFalse(
            shouldClearLockedLongPressSpeedForExplicitSpeedChange(
                longPressSpeedLocked = false,
                isLongPressing = false
            )
        )
    }

    @Test
    fun longPressRelease_restoresOriginalSpeedOnlyWhenNotLocked() {
        assertTrue(
            shouldRestorePlaybackParametersAfterLongPressRelease(
                wasLongPressing = true,
                longPressSpeedLocked = false,
                gestureEnded = true
            )
        )
        assertFalse(
            shouldRestorePlaybackParametersAfterLongPressRelease(
                wasLongPressing = true,
                longPressSpeedLocked = true,
                gestureEnded = true
            )
        )
        assertFalse(
            shouldRestorePlaybackParametersAfterLongPressRelease(
                wasLongPressing = false,
                longPressSpeedLocked = false,
                gestureEnded = true
            )
        )
        assertFalse(
            shouldRestorePlaybackParametersAfterLongPressRelease(
                wasLongPressing = true,
                longPressSpeedLocked = false,
                gestureEnded = false
            )
        )
    }

    @Test
    fun longPressSpeedGesture_disabledWhenScreenLockedOrMultipleFingersAreDown() {
        assertFalse(
            shouldEnableLongPressSpeedGesture(
                isScreenLocked = true,
                isMultiTouchActive = false
            )
        )
        assertFalse(
            shouldEnableLongPressSpeedGesture(
                isScreenLocked = false,
                isMultiTouchActive = true
            )
        )
        assertTrue(
            shouldEnableLongPressSpeedGesture(
                isScreenLocked = false,
                isMultiTouchActive = false
            )
        )
    }

    @Test
    fun viewportTransformGesture_supportsFullscreenAndVerticalVideoOnlyWhenUnlocked() {
        assertTrue(
            shouldEnableViewportTransformGesture(
                isScreenLocked = false,
                isFullscreen = true,
                isPortraitFullscreen = false,
                isVerticalVideo = false,
            )
        )
        assertTrue(
            shouldEnableViewportTransformGesture(false, false, true, false)
        )
        assertTrue(
            shouldEnableViewportTransformGesture(false, false, false, true)
        )
        assertFalse(
            shouldEnableViewportTransformGesture(
                isScreenLocked = true,
                isFullscreen = true,
                isPortraitFullscreen = false,
                isVerticalVideo = true,
            )
        )
        assertFalse(shouldEnableViewportTransformGesture(false, false, false, false))
    }

    @Test
    fun playerScreenLock_clearsOutsideLandscapeFullscreenAndDuringPip() {
        assertFalse(
            shouldClearPlayerScreenLock(
                isFullscreen = true,
                isInPipMode = false,
                isPortraitFullscreen = false,
            )
        )
        assertTrue(
            shouldClearPlayerScreenLock(
                isFullscreen = false,
                isInPipMode = false,
                isPortraitFullscreen = false,
            )
        )
        assertTrue(
            shouldClearPlayerScreenLock(
                isFullscreen = true,
                isInPipMode = true,
                isPortraitFullscreen = false,
            )
        )
        assertTrue(
            shouldClearPlayerScreenLock(
                isFullscreen = true,
                isInPipMode = false,
                isPortraitFullscreen = true,
            )
        )
    }

    @Test
    fun progressOverride_bypassesFrozenSeekSessionDuringLongPressSpeed() {
        val frozenSeekSession = updatePlaybackSeekInteraction(
            state = startPlaybackSeekInteraction(
                state = syncPlaybackSeekSession(
                    state = PlaybackSeekSessionState(),
                    playbackPositionMs = 8_000L
                ),
                positionMs = 8_000L
            ),
            positionMs = 12_000L
        )

        assertNull(
            resolveProgressDisplayOverridePositionMs(
                seekSession = frozenSeekSession,
                pendingPlaybackTransitionPositionMs = null,
                isLongPressing = true,
                longPressSpeedLocked = false
            )
        )
        assertNull(
            resolveProgressDisplayOverridePositionMs(
                seekSession = frozenSeekSession,
                pendingPlaybackTransitionPositionMs = null,
                isLongPressing = false,
                longPressSpeedLocked = true
            )
        )
        assertEquals(
            12_000L,
            resolveProgressDisplayOverridePositionMs(
                seekSession = frozenSeekSession,
                pendingPlaybackTransitionPositionMs = null,
                isLongPressing = false,
                longPressSpeedLocked = false
            )
        )
    }

    @Test
    fun progressOverride_prefersPendingTransitionWhenLongPressSpeedBypassesSeekSession() {
        assertEquals(
            18_000L,
            resolveProgressDisplayOverridePositionMs(
                seekSession = PlaybackSeekSessionState(sliderPositionMs = 12_000L, isSliderMoving = true),
                pendingPlaybackTransitionPositionMs = 18_000L,
                isLongPressing = true,
                longPressSpeedLocked = false
            )
        )
    }

    @Test
    fun gestureSeekStart_usesLivePlaybackPositionWhenSeekSessionIsIdle() {
        assertEquals(
            26_000L,
            resolveGestureSeekStartPositionMs(
                seekSession = PlaybackSeekSessionState(
                    playbackPositionMs = 8_000L,
                    sliderPositionMs = 8_000L
                ),
                playbackPositionMs = 26_000L
            )
        )
    }

    @Test
    fun gestureSeekStart_usesSliderPositionWhileSeekInteractionIsActive() {
        assertEquals(
            12_000L,
            resolveGestureSeekStartPositionMs(
                seekSession = PlaybackSeekSessionState(
                    playbackPositionMs = 8_000L,
                    sliderPositionMs = 12_000L,
                    isSliderMoving = true
                ),
                playbackPositionMs = 26_000L
            )
        )
    }


    @Test
    fun returnCoverPresentation_usesSharedBoundsDuringForcedReturn() {
        val spec = resolveVideoPlayerEntryPresentationSpec(
            shouldKeepCoverForManualStart = false,
            forceCoverDuringReturnAnimation = true,
            isVerticalVideo = false,
            targetMode = com.android.purebilibili.core.ui.transition.VideoSharedTransitionTargetMode.InlinePlayer
        )

        assertTrue(spec.coverUsesSharedBounds)
        assertFalse(spec.fillCoverViewport)
        assertFalse(spec.showManualStartPlayButton)
    }

    @Test
    fun returnCoverPresentation_usesSharedBoundsForManualStart() {
        val spec = resolveVideoPlayerEntryPresentationSpec(
            shouldKeepCoverForManualStart = true,
            forceCoverDuringReturnAnimation = false,
            isVerticalVideo = false,
            targetMode = com.android.purebilibili.core.ui.transition.VideoSharedTransitionTargetMode.InlinePlayer
        )

        assertTrue(spec.coverUsesSharedBounds)
        assertTrue(spec.fillCoverViewport)
        assertEquals(VideoPlayerCoverContentScaleMode.Crop, spec.coverContentScaleMode)
        assertTrue(spec.showManualStartPlayButton)
    }

    @Test
    fun returnCoverPresentation_doesNotUseSharedBoundsForNormalPlayback() {
        val spec = resolveVideoPlayerEntryPresentationSpec(
            shouldKeepCoverForManualStart = false,
            forceCoverDuringReturnAnimation = false,
            isVerticalVideo = false,
            targetMode = com.android.purebilibili.core.ui.transition.VideoSharedTransitionTargetMode.InlinePlayer
        )

        assertFalse(spec.coverUsesSharedBounds)
        assertFalse(spec.showManualStartPlayButton)
    }

    @Test
    fun `swipe hint fraction follows trigger direction and clamps to threshold`() {
        // 非全屏上滑(负距离)推进进度;下滑钳为 0。
        assertEquals(
            0.5f,
            resolveSwipeToFullscreenHintFraction(
                isFullscreen = false,
                reverseGesture = false,
                totalDragDistanceY = -25f,
                thresholdPx = 50f,
            ),
        )
        assertEquals(
            0f,
            resolveSwipeToFullscreenHintFraction(
                isFullscreen = false,
                reverseGesture = false,
                totalDragDistanceY = 25f,
                thresholdPx = 50f,
            ),
        )
        // 全屏退出路径方向相反:下滑推进,上滑钳为 0。
        assertEquals(
            1f,
            resolveSwipeToFullscreenHintFraction(
                isFullscreen = true,
                reverseGesture = false,
                totalDragDistanceY = 80f,
                thresholdPx = 50f,
            ),
        )
        assertEquals(
            0f,
            resolveSwipeToFullscreenHintFraction(
                isFullscreen = true,
                reverseGesture = false,
                totalDragDistanceY = -80f,
                thresholdPx = 50f,
            ),
        )
        // reverseGesture 翻转有效方向。
        assertEquals(
            1f,
            resolveSwipeToFullscreenHintFraction(
                isFullscreen = false,
                reverseGesture = true,
                totalDragDistanceY = 60f,
                thresholdPx = 50f,
            ),
        )
        assertEquals(
            0f,
            resolveSwipeToFullscreenHintFraction(
                isFullscreen = false,
                reverseGesture = true,
                totalDragDistanceY = -60f,
                thresholdPx = 0f,
            ),
        )
    }

    @Test
    fun `portrait fullscreen exit triggers inline surface rebind only on transition`() {
        // 进入竖屏全屏与全屏期间不触发；退出瞬间(上一帧全屏、当前帧内联)才触发。
        assertTrue(
            shouldRebindInlineSurfaceAfterPortraitFullscreenExit(
                wasPortraitFullscreen = true,
                isPortraitFullscreen = false,
                shouldBindInlinePlayerView = true,
                hasPlayerView = true,
            )
        )
        assertFalse(
            shouldRebindInlineSurfaceAfterPortraitFullscreenExit(
                wasPortraitFullscreen = false,
                isPortraitFullscreen = false,
                shouldBindInlinePlayerView = true,
                hasPlayerView = true,
            )
        )
        assertFalse(
            shouldRebindInlineSurfaceAfterPortraitFullscreenExit(
                wasPortraitFullscreen = true,
                isPortraitFullscreen = true,
                shouldBindInlinePlayerView = true,
                hasPlayerView = true,
            )
        )
        // 内联未接入播放(全屏期间)或 view 已卸载时不重绑。
        assertFalse(
            shouldRebindInlineSurfaceAfterPortraitFullscreenExit(
                wasPortraitFullscreen = true,
                isPortraitFullscreen = false,
                shouldBindInlinePlayerView = false,
                hasPlayerView = true,
            )
        )
        assertFalse(
            shouldRebindInlineSurfaceAfterPortraitFullscreenExit(
                wasPortraitFullscreen = true,
                isPortraitFullscreen = false,
                shouldBindInlinePlayerView = true,
                hasPlayerView = false,
            )
        )
    }

    @Test
    fun `landscape tablet fullscreen takes the placed viewport while phone and multiwindow use native layout`() {
        val tablet = AppDisplayContext(
            currentWindowWidthDp = 1164,
            currentWindowHeightDp = 777,
            maximumWindowWidthDp = 1163,
            maximumWindowHeightDp = 776,
            smallestScreenWidthDp = 776,
        )
        val phone = AppDisplayContext(
            currentWindowWidthDp = 850,
            currentWindowHeightDp = 400,
            smallestScreenWidthDp = 400,
        )

        assertTrue(shouldUsePlacedLandscapeFullscreenViewport(tablet, isLandscape = true))
        assertFalse(shouldUsePlacedLandscapeFullscreenViewport(tablet, isLandscape = false))
        assertFalse(shouldUsePlacedLandscapeFullscreenViewport(phone, isLandscape = true))
        assertFalse(
            shouldUsePlacedLandscapeFullscreenViewport(
                tablet.copy(isInMultiWindowMode = true),
                isLandscape = true,
            )
        )
        assertFalse(
            shouldUsePlacedLandscapeFullscreenViewport(
                tablet.copy(foldableDisplayRole = AppFoldableDisplayRole.Cover),
                isLandscape = true,
            )
        )
    }

    @Test
    fun `companion fullscreen and return reject the previous host even when it has a nonzero size`() {
        val pane = IntSize(1024, 658)
        val window = IntSize(1893, 1280)
        for (entering in listOf(true, false)) {
            val oldSize = if (entering) pane else window
            val target = if (entering) window else pane
            val pending = PlayerViewportPlacement(
                resolvePlayerViewportSource(
                    isFullscreen = entering,
                    companionFillsWindow = !entering,
                    usePlacedLandscapeViewport = true,
                )
            )
            assertEquals(PlayerViewportSource.AwaitingPane, pending.source)
            pending.onPlaced(oldSize)
            assertEquals(IntSize.Zero, pending.size)

            val settled = PlayerViewportPlacement(
                resolvePlayerViewportSource(
                    isFullscreen = entering,
                    companionFillsWindow = entering,
                    usePlacedLandscapeViewport = false,
                )
            )
            assertEquals(PlayerViewportSource.Placed, settled.source)
            settled.onPlaced(IntSize(0, target.height))
            assertEquals(IntSize.Zero, settled.size)
            settled.onPlaced(target)
            pending.onPlaced(oldSize)
            assertEquals(target, settled.size)
            val resized = IntSize(target.width - 80, target.height)
            settled.onPlaced(resized)
            assertEquals(resized, settled.size)
        }
    }

    @Test
    fun `vertical video uses independent placements on entry and return`() {
        fun source(fullscreen: Boolean, companion: Boolean? = null) = resolvePlayerViewportSource(
            isFullscreen = fullscreen,
            companionFillsWindow = companion,
            usePlacedLandscapeViewport = false,
            usePlacedPortraitViewport = true,
        )
        val inline = PlayerViewportPlacement(source(false))
        assertEquals(PlayerViewportSource.Placed, inline.source)
        assertEquals(PlayerViewportSource.AwaitingPane, source(false, true))
        assertEquals(PlayerViewportSource.AwaitingPane, source(true, false))
        val viewport = PlayerViewportPlacement(source(true))
        assertEquals(PlayerViewportSource.Placed, viewport.source)
        viewport.onPlaced(IntSize(922, 0))
        assertEquals(IntSize.Zero, viewport.size)
        viewport.onPlaced(IntSize(922, 2048))
        assertEquals(IntSize(922, 2048), viewport.size)
        viewport.onPlaced(IntSize(922, 1840))
        assertEquals(IntSize(922, 1840), viewport.size)
        inline.onPlaced(IntSize(922, 1331))
        viewport.onPlaced(IntSize(922, 2048))
        assertEquals(IntSize(922, 1331), inline.size)
    }

    @Test
    fun `landscape placement remains limited to eligible fullscreen hosts`() {
        assertEquals(PlayerViewportSource.Native, resolvePlayerViewportSource(false, null, true))
        assertEquals(PlayerViewportSource.Native, resolvePlayerViewportSource(true, null, false))
        assertEquals(PlayerViewportSource.Placed, resolvePlayerViewportSource(true, null, true))
    }

    @Test
    fun `fullscreen toggle triggers surface rebind only on active transition`() {
        assertTrue(
            shouldRebindInlineSurfaceAfterFullscreenToggle(
                wasFullscreen = true,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                shouldBindInlinePlayerView = true,
                hasPlayerView = true,
            )
        )
        assertTrue(
            shouldRebindInlineSurfaceAfterFullscreenToggle(
                wasFullscreen = false,
                isFullscreen = true,
                isPortraitFullscreen = false,
                isInPipMode = false,
                shouldBindInlinePlayerView = true,
                hasPlayerView = true,
            )
        )
        assertFalse(
            shouldRebindInlineSurfaceAfterFullscreenToggle(
                wasFullscreen = false,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                shouldBindInlinePlayerView = true,
                hasPlayerView = true,
            )
        )
        assertFalse(
            shouldRebindInlineSurfaceAfterFullscreenToggle(
                wasFullscreen = true,
                isFullscreen = false,
                isPortraitFullscreen = true,
                isInPipMode = false,
                shouldBindInlinePlayerView = true,
                hasPlayerView = true,
            )
        )
        assertFalse(
            shouldRebindInlineSurfaceAfterFullscreenToggle(
                wasFullscreen = true,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = true,
                shouldBindInlinePlayerView = true,
                hasPlayerView = true,
            )
        )
        assertFalse(
            shouldRebindInlineSurfaceAfterFullscreenToggle(
                wasFullscreen = true,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                shouldBindInlinePlayerView = false,
                hasPlayerView = true,
            )
        )
        assertFalse(
            shouldRebindInlineSurfaceAfterFullscreenToggle(
                wasFullscreen = true,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                shouldBindInlinePlayerView = true,
                hasPlayerView = false,
            )
        )
    }

    @Test
    fun resolveVerticalGestureMode_switchesToSwipeSwitchEpisodeOnlyInFullscreenWhenCollectionAvailable() {
        assertEquals(
            VideoGestureMode.SwipeSwitchEpisode,
            resolveVerticalGestureMode(
                isFullscreen = true,
                isSwipeUp = true,
                startX = 500f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = true,
                centerSwipeToFullscreenEnabled = true,
                fullscreenCollectionSwipeSwitchAvailable = true,
            )
        )
        // Portrait inline keeps SwipeToFullscreen even when collection swipe is enabled.
        assertEquals(
            VideoGestureMode.SwipeToFullscreen,
            resolveVerticalGestureMode(
                isFullscreen = false,
                isSwipeUp = true,
                startX = 500f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = true,
                centerSwipeToFullscreenEnabled = true,
                fullscreenCollectionSwipeSwitchAvailable = true,
            )
        )
        // Fullscreen single video (no collection/multi-P) keeps SwipeToFullscreen.
        assertEquals(
            VideoGestureMode.SwipeToFullscreen,
            resolveVerticalGestureMode(
                isFullscreen = true,
                isSwipeUp = false,
                startX = 500f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = true,
                centerSwipeToFullscreenEnabled = true,
                fullscreenCollectionSwipeSwitchAvailable = false,
            )
        )
        // Side zones remain Brightness / Volume.
        assertEquals(
            VideoGestureMode.Brightness,
            resolveVerticalGestureMode(
                isFullscreen = true,
                isSwipeUp = true,
                startX = 100f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = true,
                centerSwipeToFullscreenEnabled = true,
                fullscreenCollectionSwipeSwitchAvailable = true,
            )
        )
        assertEquals(
            VideoGestureMode.Volume,
            resolveVerticalGestureMode(
                isFullscreen = true,
                isSwipeUp = true,
                startX = 900f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = true,
                centerSwipeToFullscreenEnabled = true,
                fullscreenCollectionSwipeSwitchAvailable = true,
            )
        )
    }

    @Test
    fun resolveFullscreenSwipeEpisodeTarget_traversesMultiPageBeforeSeasonAndRespectsReverseOrder() {
        val pages = listOf(
            com.android.purebilibili.data.model.response.Page(cid = 201L, page = 1, part = "Part 1"),
            com.android.purebilibili.data.model.response.Page(cid = 202L, page = 2, part = "Part 2"),
        )
        val season = com.android.purebilibili.data.model.response.UgcSeason(
            id = 1L,
            title = "My Season",
            sections = listOf(
                com.android.purebilibili.data.model.response.UgcSection(
                    episodes = listOf(
                        com.android.purebilibili.data.model.response.UgcEpisode(bvid = "BV_EP1", cid = 100L, title = "Episode 1"),
                        com.android.purebilibili.data.model.response.UgcEpisode(bvid = "BV_EP2", cid = 201L, title = "Episode 2"),
                        com.android.purebilibili.data.model.response.UgcEpisode(bvid = "BV_EP3", cid = 300L, title = "Episode 3"),
                    )
                )
            )
        )

        // From EP2 P1, swipe up goes to EP2 P2.
        val nextPart = resolveFullscreenSwipeEpisodeTarget(
            pages = pages,
            ugcSeason = season,
            currentBvid = "BV_EP2",
            currentCid = 201L,
            reverseSeason = false,
            hasExternalPlaylist = false,
            isSwipeUp = true,
        )
        assertEquals(1, nextPart?.entry?.pageIndex)
        assertEquals("P2 · Part 2", nextPart?.displayLabel)

        // From EP2 P2, swipe up crosses into EP3.
        val nextSeason = resolveFullscreenSwipeEpisodeTarget(
            pages = pages,
            ugcSeason = season,
            currentBvid = "BV_EP2",
            currentCid = 202L,
            reverseSeason = false,
            hasExternalPlaylist = false,
            isSwipeUp = true,
        )
        assertEquals("BV_EP3", nextSeason?.entry?.bvid)
        assertEquals("Episode 3", nextSeason?.displayLabel)

        // With reverseSeason=true, from EP2 P2, swipe up crosses into EP1.
        val reversedNext = resolveFullscreenSwipeEpisodeTarget(
            pages = pages,
            ugcSeason = season,
            currentBvid = "BV_EP2",
            currentCid = 202L,
            reverseSeason = true,
            hasExternalPlaylist = false,
            isSwipeUp = true,
        )
        assertEquals("BV_EP1", reversedNext?.entry?.bvid)

        // At last episode with no next, returns null.
        val atEnd = resolveFullscreenSwipeEpisodeTarget(
            pages = emptyList(),
            ugcSeason = season,
            currentBvid = "BV_EP3",
            currentCid = 300L,
            reverseSeason = false,
            hasExternalPlaylist = false,
            isSwipeUp = true,
        )
        assertEquals(null, atEnd)

        // External playlist takes precedence and disables collection swipe target.
        val externalBlocked = resolveFullscreenSwipeEpisodeTarget(
            pages = pages,
            ugcSeason = season,
            currentBvid = "BV_EP2",
            currentCid = 201L,
            reverseSeason = false,
            hasExternalPlaylist = true,
            isSwipeUp = true,
        )
        assertEquals(null, externalBlocked)

        // Preserves original pages index even if an invalid cid=0 entry precedes the target page.
        val sparsePages = listOf(
            com.android.purebilibili.data.model.response.Page(cid = 0L, page = 0, part = "Invalid"),
            com.android.purebilibili.data.model.response.Page(cid = 201L, page = 1, part = "Part 1"),
            com.android.purebilibili.data.model.response.Page(cid = 202L, page = 2, part = "Part 2"),
        )
        val sparseNext = resolveFullscreenSwipeEpisodeTarget(
            pages = sparsePages,
            ugcSeason = null,
            currentBvid = "BV_EP2",
            currentCid = 201L,
            reverseSeason = false,
            hasExternalPlaylist = false,
            isSwipeUp = true,
        )
        assertEquals(2, sparseNext?.entry?.pageIndex)
        assertEquals("P2 · Part 2", sparseNext?.displayLabel)
    }

    @Test
    fun resolveSwipeSwitchEpisodeTranslationYPx_followsDirectionWithTighterBoundaryResistance() {
        val upWithTarget = resolveSwipeSwitchEpisodeTranslationYPx(
            totalDragDistanceY = -200f,
            containerHeightPx = 1000f,
            hasTarget = true,
        )
        val downWithTarget = resolveSwipeSwitchEpisodeTranslationYPx(
            totalDragDistanceY = 200f,
            containerHeightPx = 1000f,
            hasTarget = true,
        )
        val upAtBoundary = resolveSwipeSwitchEpisodeTranslationYPx(
            totalDragDistanceY = -200f,
            containerHeightPx = 1000f,
            hasTarget = false,
        )
        assertEquals(-200f, upWithTarget, 0.01f)
        assertEquals(200f, downWithTarget, 0.01f)
        assertTrue(kotlin.math.abs(upAtBoundary) < kotlin.math.abs(upWithTarget))
        assertTrue(kotlin.math.abs(upAtBoundary) <= 80f)
        assertTrue(shouldCommitFullscreenSwipeEpisode(-210f, 1000f, 100f))
        assertFalse(shouldCommitFullscreenSwipeEpisode(-150f, 1000f, 100f))
    }
}
