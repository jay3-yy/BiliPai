package com.android.purebilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashExitAnimationSpecTest {

    @Test
    fun usesExpectedDefaultAnimationSpecValues() {
        assertEquals(300L, splashExitDurationMs())
        assertEquals(220f, splashExitTranslateYDp(), 0.001f)
        assertEquals(splashExitBlurRadiusPx(112) * 2, splashExitBlurRadiusPx(224), 0.001f)
    }

    @Test
    fun iconApproachesThenTiltsAndAcceleratesAwayWhileVisible() {
        assertEquals(1f, splashFlightScale(0f), 0.001f)
        assertEquals(0f, splashFlightTilt(0f), 0.001f)
        assertEquals(0f, splashFlightDistance(0f), 0.001f)
        assertTrue(splashFlightScale(0.28f) > 1f)
        assertTrue(splashFlightScale(0.6f) < splashFlightScale(0.28f))
        assertTrue(splashFlightScale(1f) < 1f)
        assertTrue(splashFlightTilt(0.5f) > 0.5f)
        assertTrue(splashExitIconAlpha(0.5f) * splashExitBackgroundAlpha(0.5f) > 0.4f)
        assertTrue(splashFlightDistance(0.5f) < 0.5f)
        assertEquals(1f, splashFlightDistance(1f), 0.001f)
    }

    @Test
    fun keepsIconOpaqueAtAnimationStartThenFadesOut() {
        assertEquals(1f, splashExitIconAlpha(0f), 0.001f)
        assertTrue(splashExitIconAlpha(0.2f) < 1f)
        assertTrue(splashExitIconAlpha(0.2f) > 0.8f)
        assertEquals(0f, splashExitIconAlpha(1f), 0.001f)
    }

    @Test
    fun keepsBackgroundOpaqueLongerAndFadesOutNearEnd() {
        assertEquals(1f, splashExitBackgroundAlpha(0f), 0.001f)
        assertTrue(splashExitBackgroundAlpha(0.24f) > 0.9f)
        assertTrue(splashExitBackgroundAlpha(0.6f) > 0.45f)
        assertEquals(0f, splashExitBackgroundAlpha(1f), 0.001f)
    }

    @Test
    fun appliesBlurMoreGentlyAtBeginning() {
        assertEquals(0f, splashExitBlurProgress(0.1f), 0.001f)
        assertTrue(splashExitBlurProgress(0.25f) < 0.25f)
        assertEquals(1f, splashExitBlurProgress(1f), 0.001f)
    }

    @Test
    fun trailsFadeInFromZeroAndFadeOutCompletely() {
        assertEquals(0f, splashTrailPrimaryAlpha(0.08f), 0.001f)
        assertEquals(0f, splashTrailSecondaryAlpha(0.16f), 0.001f)
        assertTrue(splashTrailPrimaryAlpha(0.09f) in 0.0001f..0.01f)
        assertTrue(splashTrailSecondaryAlpha(0.17f) in 0.0001f..0.01f)
        assertTrue(splashTrailPrimaryAlpha(0.22f) > splashTrailSecondaryAlpha(0.22f))
        assertEquals(0f, splashTrailPrimaryAlpha(1f), 0.001f)
        assertEquals(0f, splashTrailSecondaryAlpha(1f), 0.001f)
    }

    @Test
    fun usesDynamicTravelDistanceToFlyOutOfScreen() {
        val minTravel = 220f
        val dynamic = splashExitTravelDistancePx(
            iconCenterYPx = 1200f,
            targetSizePx = 224,
            minTravelPx = minTravel
        )
        assertTrue(dynamic > minTravel)
        assertEquals(minTravel, splashExitTravelDistancePx(0f, 224, minTravel), 0.001f)
    }
}
