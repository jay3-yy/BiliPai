package com.android.purebilibili.feature.video.screen

import android.content.pm.ActivityInfo
import com.android.purebilibili.core.store.AppOrientationPolicy
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.resolvePlayerPresentationPolicy
import com.android.purebilibili.feature.bangumi.resolveBangumiToggleOrientationTarget
import com.android.purebilibili.feature.download.OfflineRequestedOrientationMode
import com.android.purebilibili.feature.download.resolveOfflineRequestedOrientationMode
import com.android.purebilibili.feature.live.LiveRequestedOrientationMode
import com.android.purebilibili.feature.live.shouldPresentLiveFullscreen
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerRotationSequenceTest {
    private val follow = AppOrientationPolicy.FOLLOW_SYSTEM

    @Test
    fun videoManualExpansionRequiresEntryAngleEvenWhenWindowAlreadyRotated() {
        for (landscape in listOf(false, true)) {
            fun target(angle: Int) = resolvePhoneAutoRotateRequestedOrientation(
                orientationDegrees = angle,
                isCurrentlyLandscape = landscape,
                manualFullscreenRequested = true,
                allowPortraitTransitions = false,
                landscapeHoldEnabled = true,
            )
            for (angle in listOf(0, 45, 59, 121, 180, 225, 239, 301)) assertNull(target(angle))
            for (angle in listOf(60, 120, 240, 300)) {
                assertTrue(shouldReleaseManualFullscreenRequestAfterSensorTarget(
                    true, target(angle), shouldHandManualFullscreenBackToSystem(follow, true, true),
                ))
            }
        }
        // 已经确认过横持的正常播放仍使用保持范围。
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
            resolvePhoneAutoRotateRequestedOrientation(45, isCurrentlyLandscape = true))
    }

    @Test
    fun bangumiManualLandscapeHandsBackToWindowAndShrinkHoldsUntilUpright() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            resolveBangumiToggleOrientationTarget(false, false, false, appOrientationPolicy = follow))
        val phone = AppDisplayContext(390, 844)
        fun fullscreen(landscape: Boolean) = resolvePlayerPresentationPolicy(
            phone, landscape, userFullscreenIntent = false, prefersManualFullscreen = false,
            isInMultiWindowMode = false, appOrientationPolicy = follow,
        ).isFullscreen
        assertTrue(shouldHandManualFullscreenBackToSystem(follow, true, true))
        assertTrue(fullscreen(true))
        assertTrue(shouldHoldPortraitAfterPhoneExit(follow, true))
        assertFalse(shouldReleasePhoneManualPortraitHold(270))
        assertTrue(shouldReleasePhoneManualPortraitHold(0))
        assertFalse(fullscreen(false))
    }

    @Test
    fun liveWindowFollowsRotationAfterManualRequestAndRespectsLock() {
        fun overrideFor(manual: Boolean, locked: Boolean) =
            resolveSystemPlayerOrientationOverride(follow, true, true, manual, false, locked)
        assertNull(overrideFor(true, false))
        assertTrue(shouldPresentLiveFullscreen(true, true, LiveRequestedOrientationMode.SensorLandscape))
        assertNull(overrideFor(false, true))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, overrideFor(false, false))
        assertFalse(shouldPresentLiveFullscreen(true, false, LiveRequestedOrientationMode.SensorLandscape))
    }

    @Test
    fun offlineShrinkOverridesTheSystemOnlyUntilUpright() {
        assertEquals(OfflineRequestedOrientationMode.Unspecified, resolveOfflineRequestedOrientationMode(
            isFullscreen = false, usesInWindowFullscreen = false, appOrientationPolicy = follow,
        ))
        fun overrideAt(angle: Int) = resolveSystemPlayerOrientationOverride(
            follow, true, true, manualFullscreenRequested = false,
            manualPortraitHoldActive = !shouldReleasePhoneManualPortraitHold(angle), isScreenLocked = false,
        )
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, overrideAt(90))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, overrideAt(180))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, overrideAt(0))
    }

    @Test
    fun quickReturnAppliesAtDeadlineWithoutAnotherSensorEvent() = runTest {
        val applied = mutableListOf<Int?>()
        val settler = PhoneRotationSettler(this) { angle ->
            applied += resolvePhoneAutoRotateRequestedOrientation(angle, isCurrentlyLandscape = true)
        }
        advanceTimeBy(300)
        assertTrue(settler.deferIfNeeded(0, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            testScheduler.currentTime, 0L, null))
        advanceTimeBy(199)
        assertTrue(applied.isEmpty())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf<Int?>(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT), applied)
    }

    @Test
    fun latestLandscapeSideWinsWithoutRestartingTheSettleWindow() = runTest {
        val applied = mutableListOf<Int?>()
        val settler = PhoneRotationSettler(this) { angle ->
            applied += resolvePhoneAutoRotateRequestedOrientation(angle, isCurrentlyLandscape = false)
        }
        fun tilt(angle: Int) = settler.deferIfNeeded(angle,
            resolvePhoneAutoRotateRequestedOrientation(angle, false), testScheduler.currentTime, null, 0L)
        assertTrue(tilt(90))
        advanceTimeBy(400)
        assertTrue(tilt(270))
        advanceTimeBy(100)
        runCurrent()
        assertEquals(listOf<Int?>(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE), applied)
    }

    @Test
    fun manualLandscapeDuringPortraitCooldownStillAllowsAnImmediateReturn() = runTest {
        val settler = PhoneRotationSettler(this) { error("Stale landscape request") }
        val side = resolvePhoneAutoRotateRequestedOrientation(
            90, isCurrentlyLandscape = true, manualFullscreenRequested = true,
        )
        assertTrue(shouldReleaseManualFullscreenRequestAfterSensorTarget(true, side, true))
        assertTrue(settler.deferIfNeeded(90, side, 0L, null, 0L))
        advanceTimeBy(200)
        val upright = resolvePhoneAutoRotateRequestedOrientation(
            0, isCurrentlyLandscape = true, manualFullscreenRequested = false,
        )
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, upright)
        assertFalse(settler.deferIfNeeded(0, upright, testScheduler.currentTime, null, 0L))
        advanceTimeBy(400)
    }

    @Test
    fun reversalNeutralPostureOrDisposalCancelsPendingExit() = runTest {
        val settler = PhoneRotationSettler(this) { error("Unexpected late rotation to $it") }
        for (angle in listOf(90, 33, null)) {
            val start = testScheduler.currentTime
            assertTrue(settler.deferIfNeeded(0, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, start, start, null))
            advanceTimeBy(100)
            if (angle == null) settler.cancel()
            else assertFalse(settler.deferIfNeeded(angle, resolvePhoneAutoRotateRequestedOrientation(angle, true),
                testScheduler.currentTime, start, null))
            advanceTimeBy(500)
        }
    }
}
