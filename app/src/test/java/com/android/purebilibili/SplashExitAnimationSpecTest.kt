package com.android.purebilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashExitAnimationSpecTest {

    @Test
    fun usesExpectedOfficialShortAnimationSpecValues() {
        assertEquals(220L, splashExitDurationMs())
        assertEquals(1.28f, splashExitScaleEnd(), 0.001f)
        assertEquals(720L, splashExitWaitTimeoutMs())
    }

    @Test
    fun iconScalesGentlyWhileVisibleAndReachesEndScaleBeforeBackdropEnds() {
        assertEquals(1f, splashFlightScale(0f), 0.001f)
        assertEquals(0f, splashDepthProgress(0f), 0.001f)
        assertTrue(splashFlightScale(0.25f) > 1.05f)
        assertTrue(splashFlightScale(0.45f) > splashFlightScale(0.25f))
        assertTrue(splashFlightScale(0.65f) > splashFlightScale(0.45f))
        assertEquals(splashExitScaleEnd(), splashFlightScale(SPLASH_ICON_EXIT_END), 0.001f)
        assertEquals(splashExitScaleEnd(), splashFlightScale(1f), 0.001f)
    }

    @Test
    fun keepsIconOpaqueAtStartThenFadesOutBeforeBackdropEnds() {
        assertEquals(1f, splashExitIconAlpha(0f), 0.001f)
        assertEquals(1f, splashExitIconAlpha(0.12f), 0.001f)
        assertTrue(splashExitIconAlpha(0.35f) in 0.65f..0.95f)
        assertEquals(0f, splashExitIconAlpha(SPLASH_ICON_EXIT_END), 0.001f)
        assertEquals(0f, splashExitIconAlpha(1f), 0.001f)
    }

    @Test
    fun revealsBackdropSmoothlyThroughoutExit() {
        assertEquals(1f, splashExitBackgroundAlpha(0f), 0.001f)
        assertTrue(splashExitBackgroundAlpha(0.25f) in 0.75f..0.95f)
        assertTrue(splashExitBackgroundAlpha(0.55f) in 0.40f..0.65f)
        assertTrue(splashExitBackgroundAlpha(SPLASH_ICON_EXIT_END) > 0.15f)
        assertEquals(0f, splashExitBackgroundAlpha(1f), 0.001f)
    }
}
