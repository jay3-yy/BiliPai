package com.android.purebilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashExitAnimationSpecTest {

    @Test
    fun usesExpectedDefaultAnimationSpecValues() {
        assertEquals(320L, splashExitDurationMs())
        assertEquals(4.8f, splashExitScaleEnd(), 0.001f)
        assertEquals(splashExitBlurRadiusPx(112) * 2, splashExitBlurRadiusPx(224), 0.001f)
        assertTrue(splashFlyoutBlurPaddingPx(224) > splashExitBlurRadiusPx(224))
    }

    @Test
    fun iconZoomsTowardCameraAlongDepthAxisWhileVisible() {
        assertEquals(1f, splashFlightScale(0f), 0.001f)
        assertEquals(0f, splashDepthProgress(0f), 0.001f)
        assertTrue(splashFlightScale(0.25f) > 1.4f)
        assertTrue(splashFlightScale(0.45f) > splashFlightScale(0.25f))
        assertTrue(splashFlightScale(0.65f) > splashFlightScale(0.45f))
        assertEquals(splashExitScaleEnd(), splashFlightScale(SPLASH_ICON_EXIT_END), 0.001f)
        assertEquals(splashExitScaleEnd(), splashFlightScale(1f), 0.001f)
        assertTrue(splashExitIconAlpha(0.4f) * splashExitBackgroundAlpha(0.4f) > 0.4f)
    }

    @Test
    fun keepsIconOpaqueAtAnimationStartThenFadesOutBeforeBackdropEnds() {
        assertEquals(1f, splashExitIconAlpha(0f), 0.001f)
        assertEquals(1f, splashExitIconAlpha(0.14f), 0.001f)
        assertTrue(splashExitIconAlpha(0.35f) in 0.7f..0.95f)
        assertEquals(0f, splashExitIconAlpha(SPLASH_ICON_EXIT_END), 0.001f)
        assertEquals(0f, splashExitIconAlpha(1f), 0.001f)
    }

    @Test
    fun revealsBackdropSmoothlyWhileDefocusedIconPassesThrough() {
        assertEquals(1f, splashExitBackgroundAlpha(0f), 0.001f)
        assertTrue(splashExitBackgroundAlpha(0.25f) in 0.75f..0.95f)
        assertTrue(splashExitBackgroundAlpha(0.55f) in 0.40f..0.65f)
        assertTrue(splashExitBackgroundAlpha(SPLASH_ICON_EXIT_END) > 0.15f)
        assertEquals(0f, splashExitBackgroundAlpha(1f), 0.001f)
    }

    @Test
    fun appliesOpticalDefocusBlurGentlyAtLaunchThenReachesFullDepth() {
        assertEquals(0f, splashExitBlurProgress(0.06f), 0.001f)
        assertTrue(splashExitBlurProgress(0.20f) < 0.20f)
        assertTrue(splashExitBlurProgress(0.40f) > 0.50f)
        assertEquals(1f, splashExitBlurProgress(0.65f), 0.001f)
        assertEquals(1f, splashExitBlurProgress(1f), 0.001f)
    }

    @Test
    fun defocusHalosExpandBeyondMainIconAndFadeOutCleanly() {
        assertEquals(0f, splashTrailPrimaryAlpha(0.05f), 0.001f)
        assertEquals(0f, splashTrailSecondaryAlpha(0.10f), 0.001f)
        assertTrue(splashTrailPrimaryAlpha(0.25f) > splashTrailSecondaryAlpha(0.25f))
        assertTrue(splashDefocusHaloScale(0.4f, 0.12f) > splashFlightScale(0.4f))
        assertTrue(splashDefocusHaloScale(0.4f, 0.24f) > splashDefocusHaloScale(0.4f, 0.12f))
        assertEquals(0f, splashTrailPrimaryAlpha(SPLASH_ICON_EXIT_END), 0.001f)
        assertEquals(0f, splashTrailSecondaryAlpha(SPLASH_ICON_EXIT_END), 0.001f)
        assertEquals(0f, splashTrailPrimaryAlpha(1f), 0.001f)
        assertEquals(0f, splashTrailSecondaryAlpha(1f), 0.001f)
    }
}
