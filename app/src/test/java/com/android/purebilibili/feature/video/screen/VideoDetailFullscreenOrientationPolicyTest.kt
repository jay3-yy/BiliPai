package com.android.purebilibili.feature.video.screen

import android.app.Activity
import android.content.pm.ActivityInfo
import com.android.purebilibili.core.store.AppOrientationPolicy
import com.android.purebilibili.core.store.FullscreenMode
import com.android.purebilibili.core.util.AppDisplayContext
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoDetailFullscreenOrientationPolicyTest {

    private fun followSystemOrientation(manual: Boolean, hold: Boolean) =
        resolvePhoneVideoRequestedOrientation(
            autoRotateEnabled = false,
            systemAutoRotateEnabled = true,
            fullscreenMode = FullscreenMode.HORIZONTAL,
            isCompactDevice = true,
            isOrientationDrivenFullscreen = true,
            isFullscreenMode = !hold,
            isCurrentlyLandscape = true,
            manualFullscreenRequested = manual,
            manualPortraitHoldActive = hold,
            appOrientationPolicy = AppOrientationPolicy.FOLLOW_SYSTEM,
        )

    @Test
    fun followSystemShrinkOverridesLandscapeUntilUpright() {
        val hold = shouldHoldPortraitAfterPhoneExit(AppOrientationPolicy.FOLLOW_SYSTEM, true)
        assertTrue(hold)
        assertFalse(resolveVideoDetailFullscreenMode(
            isOrientationDrivenFullscreen = true,
            isLandscape = true,
            userRequestedFullscreen = false,
            isInMultiWindowMode = false,
            manualPortraitHoldActive = hold,
        ))
        assertFalse(shouldReleasePhoneManualPortraitHold(90))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, followSystemOrientation(false, hold))
        assertTrue(shouldReleasePhoneManualPortraitHold(0))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, followSystemOrientation(false, false))
    }

    @Test
    fun followSystemManualExpansionReleasesOnlyAfterPhysicalLandscape() {
        val handBack = shouldHandManualFullscreenBackToSystem(
            AppOrientationPolicy.FOLLOW_SYSTEM, systemAutoRotateEnabled = true,
            manualFullscreenRequested = true,
        )
        assertTrue(handBack)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, followSystemOrientation(true, false))
        fun releasesAt(degrees: Int): Boolean {
            val target = resolvePhoneAutoRotateRequestedOrientation(
                orientationDegrees = degrees,
                isCurrentlyLandscape = true,
                manualFullscreenRequested = true,
                allowPortraitTransitions = false,
            )
            return shouldReleaseManualFullscreenRequestAfterSensorTarget(true, target, handBack)
        }
        assertFalse(releasesAt(0))
        assertFalse(releasesAt(45))
        assertFalse(releasesAt(225))
        assertTrue(releasesAt(90))
        assertTrue(releasesAt(270))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, followSystemOrientation(false, false))
    }

    @Test
    fun liveAndOfflineReleaseTheWindowOnlyAfterManualRequestsEnd() {
        fun orientation(
            manual: Boolean = false,
            hold: Boolean = false,
            isScreenLocked: Boolean = false,
            phone: Boolean = true,
            systemRotation: Boolean = true,
        ) = resolveSystemPlayerOrientationOverride(
            policy = AppOrientationPolicy.FOLLOW_SYSTEM,
            systemAutoRotateEnabled = systemRotation,
            orientationDriven = phone,
            manualFullscreenRequested = manual,
            manualPortraitHoldActive = hold,
            isScreenLocked = isScreenLocked,
        )

        assertNull(orientation(manual = true))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, orientation())
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, orientation(hold = true))
        assertNull(orientation(isScreenLocked = true))
        assertNull(orientation(phone = false, hold = true))
        assertNull(orientation(systemRotation = false))
    }

    @Test
    fun systemLockAndNonSystemPoliciesDoNotHandBackManualFullscreen() {
        val follow = AppOrientationPolicy.FOLLOW_SYSTEM
        assertFalse(shouldHoldPortraitAfterPhoneExit(follow, false))
        assertFalse(shouldHandManualFullscreenBackToSystem(follow, false, true))
        assertTrue(shouldHandManualFullscreenBackToSystem(follow, true, true))
        assertFalse(shouldHandManualFullscreenBackToSystem(follow, true, false))
        assertFalse(shouldHandManualFullscreenBackToSystem(AppOrientationPolicy.AUTO, true, true))
        assertFalse(shouldHoldPortraitAfterPhoneExit(AppOrientationPolicy.LOCK_LANDSCAPE, true))
    }

    @Test
    fun nearSquareFullscreenStillProvidesCommentsOutsidePortraitPager() {
        assertTrue(shouldProvideFullscreenCommentPanel(
            isFullscreenMode = true,
            isPipMode = false,
            isPortraitFullscreen = false,
        ))
        assertFalse(shouldProvideFullscreenCommentPanel(
            isFullscreenMode = true,
            isPipMode = false,
            isPortraitFullscreen = true,
        ))
        assertFalse(shouldProvideFullscreenCommentPanel(
            isFullscreenMode = false,
            isPipMode = false,
            isPortraitFullscreen = false,
        ))
    }

    @Test
    fun portraitPagerExcludesLandscapeFullscreenEvenBeforeConfigurationRotates() {
        for (orientationDriven in listOf(false, true)) {
            for (manualRequest in listOf(false, true)) {
                for (smallWindow in listOf(false, true)) {
                    assertFalse(resolveVideoDetailFullscreenMode(
                        isOrientationDrivenFullscreen = orientationDriven,
                        isLandscape = true,
                        userRequestedFullscreen = manualRequest,
                        isInMultiWindowMode = smallWindow,
                        isPortraitFullscreen = true,
                    ))
                }
            }
        }
    }

    @Test
    fun `phone small window detail entry stays portrait despite stale landscape bounds`() {
        for (autoRotate in listOf(false, true)) {
            for (mode in listOf(FullscreenMode.AUTO, FullscreenMode.HORIZONTAL)) {
                assertEquals(
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                    resolvePhoneVideoRequestedOrientation(
                        autoRotateEnabled = autoRotate,
                        fullscreenMode = mode,
                        isCompactDevice = true,
                        isOrientationDrivenFullscreen = true,
                        isFullscreenMode = false,
                        manualFullscreenRequested = false,
                        isInMultiWindowMode = true,
                        isCurrentlyLandscape = true,
                        currentRequestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
                    )
                )
            }
        }
    }

    @Test
    fun `explicit fullscreen still requests landscape inside a phone small window`() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            resolvePhoneVideoRequestedOrientation(
                autoRotateEnabled = true,
                fullscreenMode = FullscreenMode.HORIZONTAL,
                isCompactDevice = true,
                isOrientationDrivenFullscreen = true,
                isFullscreenMode = false,
                manualFullscreenRequested = true,
                isInMultiWindowMode = true,
                currentRequestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            )
        )
    }

    @Test
    fun `right landscape entry remains exact before fullscreen configuration arrives`() {
        for (appAutoRotate in listOf(false, true)) {
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
                resolvePhoneVideoRequestedOrientation(
                    autoRotateEnabled = appAutoRotate,
                    systemAutoRotateEnabled = true,
                    fullscreenMode = FullscreenMode.HORIZONTAL,
                    isCompactDevice = true,
                    isOrientationDrivenFullscreen = true,
                    isFullscreenMode = false,
                    manualFullscreenRequested = true,
                    currentRequestedOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
                )
            )
        }
    }

    @Test
    fun `manual fullscreen tracks both sides with app auto rotate off and system rotation on`() {
        assertTrue(shouldObservePhoneAutoRotate(
            autoRotateEnabled = false,
            systemAutoRotateEnabled = true,
            isCompactDevice = true,
            isOrientationDrivenFullscreen = true,
            fullscreenMode = FullscreenMode.HORIZONTAL,
            manualPortraitHoldActive = false,
            manualFullscreenRequested = true,
            isFullscreenMode = false,
        ))
        var request = requireNotNull(resolvePhoneVideoRequestedOrientation(
            autoRotateEnabled = false,
            systemAutoRotateEnabled = true,
            fullscreenMode = FullscreenMode.HORIZONTAL,
            isCompactDevice = true,
            isOrientationDrivenFullscreen = true,
            isFullscreenMode = false,
            manualFullscreenRequested = true,
            currentRequestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
        ))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, request)
        for ((degrees, expected) in listOf(
            90 to ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
            270 to ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            90 to ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
        )) {
            request = requireNotNull(resolvePhoneAutoRotateRequestedOrientation(
                orientationDegrees = degrees,
                isCurrentlyLandscape = true,
                allowPortraitTransitions = false,
            ))
            assertFalse(shouldReleaseManualFullscreenRequestAfterSensorTarget(
                manualFullscreenRequested = true,
                sensorTargetOrientation = request,
                autoRotateEnabled = false,
            ))
            // Configuration can still report portrait while the first request is pending.
            for (fullscreen in listOf(false, true)) {
                request = requireNotNull(resolvePhoneVideoRequestedOrientation(
                    autoRotateEnabled = false,
                    systemAutoRotateEnabled = true,
                    fullscreenMode = FullscreenMode.HORIZONTAL,
                    isCompactDevice = true,
                    isOrientationDrivenFullscreen = true,
                    isFullscreenMode = fullscreen,
                    manualFullscreenRequested = true,
                    currentRequestedOrientation = request,
                ))
                assertEquals(expected, request)
            }
        }
        assertNull(resolvePhoneAutoRotateRequestedOrientation(
            orientationDegrees = 0,
            isCurrentlyLandscape = true,
            allowPortraitTransitions = false,
        ))
    }

    @Test
    fun `landscape hold suppresses tilt back to portrait while landscape`() {
        // 关闭保持：横屏中倾到正上退出到竖屏（既有行为）。
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            resolvePhoneAutoRotateRequestedOrientation(
                orientationDegrees = 0,
                isCurrentlyLandscape = true,
            )
        )
        // 开启保持：同一姿态不再产生竖屏请求，窗口维持横屏，仅手动退出。
        assertNull(
            resolvePhoneAutoRotateRequestedOrientation(
                orientationDegrees = 0,
                isCurrentlyLandscape = true,
                landscapeHoldEnabled = true,
            )
        )
        // 尚未进入横屏时保持不生效：竖屏稳定姿态仍按原路径进入横屏。
        val entry = requireNotNull(
            resolvePhoneAutoRotateRequestedOrientation(
                orientationDegrees = 90,
                isCurrentlyLandscape = false,
                landscapeHoldEnabled = true,
            )
        )
        assertTrue(isLandscapeRequestedOrientation(entry))
    }

    @Test
    fun `app auto rotate remains available under system rotation lock`() {
        for (appAutoRotate in listOf(false, true)) {
            assertEquals(appAutoRotate, shouldObservePhoneAutoRotate(
                autoRotateEnabled = appAutoRotate,
                systemAutoRotateEnabled = false,
                isCompactDevice = true,
                isOrientationDrivenFullscreen = true,
                fullscreenMode = FullscreenMode.HORIZONTAL,
                manualPortraitHoldActive = false,
                manualFullscreenRequested = true,
                isFullscreenMode = true,
            ))
        }
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            resolvePhoneVideoRequestedOrientation(
                autoRotateEnabled = false,
                systemAutoRotateEnabled = false,
                fullscreenMode = FullscreenMode.HORIZONTAL,
                isCompactDevice = true,
                isOrientationDrivenFullscreen = true,
                isFullscreenMode = false,
                manualFullscreenRequested = true,
            )
        )
    }

    @Test
    fun `manual fullscreen keeps the exact landscape side when auto rotate is off`() {
        for (side in listOf(
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
        )) {
            assertEquals(side,
                resolvePhoneVideoRequestedOrientation(
                    autoRotateEnabled = false,
                    systemAutoRotateEnabled = false,
                    fullscreenMode = FullscreenMode.HORIZONTAL,
                    isCompactDevice = true,
                    isOrientationDrivenFullscreen = true,
                    isFullscreenMode = true,
                    manualFullscreenRequested = true,
                    currentRequestedOrientation = side,
                )
            )
        }
    }

    @Test
    fun `auto rotate target protects against oscillation in both directions`() {
        val nowMs = 1000L

        // 1. Just switched to landscape -> portrait request is suppressed during settle window
        assertNull(
            resolvePhoneAutoRotateTargetToApply(
                candidateOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                lastLandscapeAppliedAtMs = 800L,
                nowMs = nowMs,
                landscapeSettleMs = 500L,
            )
        )

        // 2. Just switched to portrait -> landscape request is suppressed during settle window (fixes #782 loop)
        assertNull(
            resolvePhoneAutoRotateTargetToApply(
                candidateOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                lastLandscapeAppliedAtMs = null,
                nowMs = nowMs,
                lastPortraitAppliedAtMs = 800L,
                portraitSettleMs = 500L,
            )
        )

        // 3. Reverse landscape is also suppressed during portrait settle window
        assertNull(
            resolvePhoneAutoRotateTargetToApply(
                candidateOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
                lastLandscapeAppliedAtMs = null,
                nowMs = nowMs,
                lastPortraitAppliedAtMs = 800L,
                portraitSettleMs = 500L,
            )
        )

        // 4. After settle window passes, requests are granted
        assertEquals(
            300L,
            resolvePhoneAutoRotateRemainingSettleMs(
                candidateOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                lastLandscapeAppliedAtMs = 800L,
                nowMs = nowMs,
                landscapeSettleMs = 500L,
            )
        )
        assertEquals(
            300L,
            resolvePhoneAutoRotateRemainingSettleMs(
                candidateOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
                lastLandscapeAppliedAtMs = null,
                nowMs = nowMs,
                lastPortraitAppliedAtMs = 800L,
                portraitSettleMs = 500L,
            )
        )
        assertEquals(
            0L,
            resolvePhoneAutoRotateRemainingSettleMs(
                candidateOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                lastLandscapeAppliedAtMs = 400L,
                nowMs = nowMs,
                landscapeSettleMs = 500L,
            )
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            resolvePhoneAutoRotateTargetToApply(
                candidateOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                lastLandscapeAppliedAtMs = 400L,
                nowMs = nowMs,
                landscapeSettleMs = 500L,
            )
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            resolvePhoneAutoRotateTargetToApply(
                candidateOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                lastLandscapeAppliedAtMs = null,
                nowMs = nowMs,
                lastPortraitAppliedAtMs = 400L,
                portraitSettleMs = 500L,
            )
        )
    }

    @Test
    fun `exact landscape orientation resolution extracts specific horizontal side`() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            resolveCurrentExactLandscapeOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
            resolveCurrentExactLandscapeOrientation(ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE)
        )
        assertNull(
            resolveCurrentExactLandscapeOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
        )
        assertNull(
            resolveCurrentExactLandscapeOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        )
    }

    @Test
    fun `continuous transition awaiting portrait does not rearm landscape on repeated toggle`() {
        val decision = reduceContinuousPlayerTransition(
            phase = ContinuousPlayerTransitionPhase.AwaitingPortrait,
            event = ContinuousPlayerTransitionEvent.Toggle,
        )

        assertEquals(ContinuousPlayerTransitionPhase.AwaitingPortrait, decision.phase)
        assertEquals(ContinuousPlayerOrientationRequest.Portrait, decision.orientationRequest)
    }

    @Test
    fun `manual fullscreen toggle reports applied portrait and landscape orientations for settle cooldown`() {
        var requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val activity = mockk<Activity>(relaxed = true)
        every { activity.isInMultiWindowMode } returns false
        every { activity.isInPictureInPictureMode } returns false
        every { activity.requestedOrientation } answers { requestedOrientation }
        every { activity.requestedOrientation = any() } answers {
            requestedOrientation = firstArg()
        }

        val phoneDisplayContext = AppDisplayContext(
            currentWindowWidthDp = 412,
            currentWindowHeightDp = 915,
            maximumWindowWidthDp = 412,
            maximumWindowHeightDp = 915,
        )
        val applied = mutableListOf<Int>()
        toggleVideoDetailFullscreen(
            activity = activity,
            isOrientationDrivenFullscreen = true,
            isFullscreenMode = false,
            isCompactDevice = true,
            fullscreenMode = FullscreenMode.HORIZONTAL,
            systemAutoRotateEnabled = true,
            isVerticalVideo = false,
            appOrientationPolicy = AppOrientationPolicy.FOLLOW_SYSTEM,
            displayContext = phoneDisplayContext,
            onFullscreenRequestChange = {},
            onManualPortraitHoldActiveChange = {},
            onOrientationApplied = { applied += it },
        )
        assertEquals(listOf(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE), applied)

        // Follow-system with system auto-rotate off exits via UNSPECIFIED, still reporting PORTRAIT cooldown.
        toggleVideoDetailFullscreen(
            activity = activity,
            isOrientationDrivenFullscreen = true,
            isFullscreenMode = true,
            isCompactDevice = true,
            fullscreenMode = FullscreenMode.HORIZONTAL,
            systemAutoRotateEnabled = false,
            isVerticalVideo = false,
            appOrientationPolicy = AppOrientationPolicy.FOLLOW_SYSTEM,
            displayContext = phoneDisplayContext,
            onFullscreenRequestChange = {},
            onManualPortraitHoldActiveChange = {},
            onOrientationApplied = { applied += it },
        )
        assertEquals(
            listOf(
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            ),
            applied,
        )
    }

    @Test
    fun `known vertical video prefers decoded player size over API dimension and route hint`() {
        val portraitApi = com.android.purebilibili.data.model.response.Dimension(width = 1080, height = 1920)
        val landscapeApi = com.android.purebilibili.data.model.response.Dimension(width = 1920, height = 1080)

        // Decoded landscape frame overrides both stale route hint and mismatched portrait API metadata.
        assertEquals(
            false,
            resolveKnownVerticalVideo(
                decodedPlayerVertical = false,
                apiDimension = portraitApi,
                isRouteInitialVideo = true,
                initialVerticalFromRoute = true,
            ),
        )
        // Valid landscape API dimension overrides stale route hint before first decoded frame.
        assertEquals(
            false,
            resolveKnownVerticalVideo(
                decodedPlayerVertical = null,
                apiDimension = landscapeApi,
                isRouteInitialVideo = true,
                initialVerticalFromRoute = true,
            ),
        )
        // Route hint still applies before API/player dimensions arrive for the initial route video.
        assertEquals(
            true,
            resolveKnownVerticalVideo(
                decodedPlayerVertical = null,
                apiDimension = null,
                isRouteInitialVideo = true,
                initialVerticalFromRoute = true,
            ),
        )
        // Route hint never leaks to a different video after in-page switching.
        assertNull(
            resolveKnownVerticalVideo(
                decodedPlayerVertical = null,
                apiDimension = null,
                isRouteInitialVideo = false,
                initialVerticalFromRoute = true,
            ),
        )
    }

    @Test
    fun `active video dimension resolves selected part dimension before top-level dimension`() {
        val landscape = com.android.purebilibili.data.model.response.Dimension(width = 1920, height = 1080)
        val portrait = com.android.purebilibili.data.model.response.Dimension(width = 1080, height = 1920)
        val info = com.android.purebilibili.data.model.response.ViewInfo(
            bvid = "BV1test",
            cid = 101L,
            dimension = portrait,
            pages = listOf(
                com.android.purebilibili.data.model.response.Page(cid = 101L, page = 1, dimension = portrait),
                com.android.purebilibili.data.model.response.Page(cid = 102L, page = 2, dimension = landscape),
                com.android.purebilibili.data.model.response.Page(cid = 103L, page = 3, dimension = null),
            ),
        )

        assertEquals(landscape, resolveActiveVideoDimension(info, targetCid = 102L))
        assertEquals(portrait, resolveActiveVideoDimension(info, targetCid = 103L))
        assertEquals(portrait, resolveActiveVideoDimension(info, targetCid = 0L))
    }

    @Test
    fun `decoded video size accounts for unapplied rotation degrees`() {
        assertFalse(
            com.android.purebilibili.feature.video.state.resolveDecodedVideoSizeIsVertical(
                width = 1920,
                height = 1080,
                unappliedRotationDegrees = 0,
            )
        )
        assertTrue(
            com.android.purebilibili.feature.video.state.resolveDecodedVideoSizeIsVertical(
                width = 1920,
                height = 1080,
                unappliedRotationDegrees = 90,
            )
        )
        assertFalse(
            com.android.purebilibili.feature.video.state.resolveDecodedVideoSizeIsVertical(
                width = 1080,
                height = 1920,
                unappliedRotationDegrees = 270,
            )
        )
        assertFalse(
            com.android.purebilibili.feature.video.state.resolveDecodedVideoSizeIsVertical(
                width = 0,
                height = 1920,
                unappliedRotationDegrees = 0,
            )
        )
    }
}
