package com.android.purebilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashExitAnimationSpecTest {

    @Test
    fun usesExpectedTimingAndGeometry() {
        assertEquals(240L, splashSystemFadeDurationMs())
        assertEquals(820L, splashBrandIntroDurationMs())
        assertEquals(220L, splashBrandDwellDurationMs())
        assertEquals(480L, splashBrandExitDurationMs())
        assertEquals(240L, splashExitDurationMs())
        assertEquals(600L, splashContentRevealDurationMs())
        assertEquals(splashExitDurationMs() + 500L, splashExitWaitTimeoutMs())
        assertEquals(
            splashExitWaitTimeoutMs() + splashHomeReadyTimeoutMs() +
                splashBrandIntroDurationMs() + splashBrandDwellDurationMs() + splashBrandExitDurationMs(),
            splashContentRevealWaitTimeoutMs()
        )
        assertEquals(0.97f, SPLASH_CONTENT_REVEAL_START_SCALE, 0.001f)
        assertEquals(0.06f, SPLASH_OVERLAY_FADE_ZOOM, 0.001f)
        assertEquals(0.88f, SPLASH_BRAND_LOGO_START_SCALE, 0.001f)
        assertEquals(14f, SPLASH_BRAND_WORDMARK_RISE_DP, 0.001f)
        assertEquals(0.012f, SPLASH_BRAND_BREATH_SCALE, 0.001f)
        assertEquals(0.04f, SPLASH_BRAND_EXIT_ZOOM, 0.001f)
        assertEquals(0.72f, SPLASH_BRAND_SPOTLIGHT_START_SCALE, 0.001f)
        assertEquals(1.06f, SPLASH_BRAND_SPOTLIGHT_END_SCALE, 0.001f)
        assertEquals(104, SPLASH_BRAND_LOGO_SIZE_DP)
        assertEquals(24, SPLASH_BRAND_LOGO_CORNER_DP)
    }

    @Test
    fun brandLogoScalesUpSmoothlyWithoutBounce() {
        assertEquals(SPLASH_BRAND_LOGO_START_SCALE, splashBrandLogoScale(0f), 0.001f)
        assertEquals(1f, splashBrandLogoScale(0.62f), 0.001f)
        assertEquals(1f, splashBrandLogoScale(1f), 0.001f)
        val scales = (0..100).map { splashBrandLogoScale(it / 100f) }
        assertTrue(scales.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
        assertTrue(scales.all { it in SPLASH_BRAND_LOGO_START_SCALE..1.0001f })
        assertTrue(splashBrandLogoScale(0.3f) > splashBrandLogoScale(0.1f))
    }

    @Test
    fun brandLogoFadesInWithinFirstQuarter() {
        assertEquals(0f, splashBrandLogoAlpha(0f), 0.001f)
        assertEquals(1f, splashBrandLogoAlpha(0.24f), 0.001f)
        assertEquals(1f, splashBrandLogoAlpha(1f), 0.001f)
        val alphas = (0..100).map { splashBrandLogoAlpha(it / 100f) }
        assertTrue(alphas.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
    }

    @Test
    fun spotlightFadesInAndExpandsSmoothly() {
        assertEquals(0f, splashBrandSpotlightAlpha(0f), 0.001f)
        assertEquals(1f, splashBrandSpotlightAlpha(0.55f), 0.001f)
        assertEquals(1f, splashBrandSpotlightAlpha(1f), 0.001f)
        val alphas = (0..100).map { splashBrandSpotlightAlpha(it / 100f) }
        assertTrue(alphas.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })

        assertEquals(SPLASH_BRAND_SPOTLIGHT_START_SCALE, splashBrandSpotlightScale(0f), 0.001f)
        assertEquals(SPLASH_BRAND_SPOTLIGHT_END_SCALE, splashBrandSpotlightScale(0.90f), 0.001f)
        assertEquals(SPLASH_BRAND_SPOTLIGHT_END_SCALE, splashBrandSpotlightScale(1f), 0.001f)
        val scales = (0..100).map { splashBrandSpotlightScale(it / 100f) }
        assertTrue(scales.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
    }

    @Test
    fun dwellBreathingRisesAndReturnsToRest() {
        assertEquals(0f, splashBrandBreathWave(0f), 0.001f)
        assertEquals(1f, splashBrandBreathWave(0.5f), 0.001f)
        assertEquals(0f, splashBrandBreathWave(1f), 0.001f)
        assertEquals(1f, splashBrandBreathScale(0f), 0.001f)
        assertEquals(1f + SPLASH_BRAND_BREATH_SCALE, splashBrandBreathScale(0.5f), 0.001f)
        assertEquals(1f, splashBrandBreathScale(1f), 0.001f)
        val waves = (0..100).map { splashBrandBreathWave(it / 100f) }
        assertTrue(waves.all { it in 0f..1.0001f })
    }

    @Test
    fun logoShineSweepsAcrossOnceAndFadesAtEdges() {
        assertEquals(-1f, splashBrandShineTranslation(0f), 0.001f)
        assertEquals(-1f, splashBrandShineTranslation(0.42f), 0.001f)
        assertEquals(1f, splashBrandShineTranslation(0.95f), 0.001f)
        assertEquals(1f, splashBrandShineTranslation(1f), 0.001f)
        val translations = (0..100).map { splashBrandShineTranslation(it / 100f) }
        assertTrue(translations.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })

        assertEquals(0f, splashBrandShineAlpha(0f), 0.001f)
        assertEquals(0f, splashBrandShineAlpha(0.42f), 0.001f)
        assertEquals(0f, splashBrandShineAlpha(0.95f), 0.001f)
        assertEquals(1f, splashBrandShineAlpha(0.685f), 0.01f)
        assertTrue(splashBrandShineAlpha(0.50f) in 0.01f..1f)
        assertTrue(splashBrandShineAlpha(0.85f) in 0.01f..1f)
    }

    @Test
    fun brandWordmarkRisesAndFadesInAfterLogo() {
        assertEquals(0f, splashBrandWordmarkAlpha(0.32f), 0.001f)
        assertEquals(1f, splashBrandWordmarkAlpha(0.92f), 0.001f)
        assertEquals(1f, splashBrandWordmarkAlpha(1f), 0.001f)

        assertEquals(1f, splashBrandWordmarkRise(0f), 0.001f)
        assertEquals(1f, splashBrandWordmarkRise(0.32f), 0.001f)
        assertEquals(0f, splashBrandWordmarkRise(0.92f), 0.001f)
        assertEquals(0f, splashBrandWordmarkRise(1f), 0.001f)

        val alphas = (0..100).map { splashBrandWordmarkAlpha(it / 100f) }
        assertTrue(alphas.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
        val rises = (0..100).map { splashBrandWordmarkRise(it / 100f) }
        assertTrue(rises.zipWithNext().all { (previous, next) -> next <= previous + 0.0001f })
    }

    @Test
    fun brandExitFadesOutGentlyWithEaseInOutZoom() {
        assertEquals(1f, splashBrandExitAlpha(0f), 0.001f)
        assertEquals(0f, splashBrandExitAlpha(1f), 0.001f)
        assertTrue(splashBrandExitAlpha(0.5f) in 0.2f..0.8f)
        val alphas = (0..100).map { splashBrandExitAlpha(it / 100f) }
        assertTrue(alphas.zipWithNext().all { (previous, next) -> next <= previous + 0.0001f })

        assertEquals(1f, splashBrandExitScale(0f), 0.001f)
        assertEquals(1f + SPLASH_BRAND_EXIT_ZOOM, splashBrandExitScale(1f), 0.001f)
        // 缓入缓出：中点正好走完一半缩放
        assertEquals(1f + SPLASH_BRAND_EXIT_ZOOM * 0.5f, splashBrandExitScale(0.5f), 0.001f)
        val scales = (0..100).map { splashBrandExitScale(it / 100f) }
        assertTrue(scales.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
    }

    @Test
    fun contentRevealZoomsInAndFadesInSmoothly() {
        assertEquals(0f, splashContentRevealAlpha(0f), 0.001f)
        assertEquals(1f, splashContentRevealAlpha(1f), 0.001f)
        // 缓入缓出：前段不会瞬间亮起，后段收尾柔和
        assertTrue(splashContentRevealAlpha(0.35f) in 0.1f..0.45f)
        assertTrue(splashContentRevealAlpha(0.7f) > 0.8f)
        val alphas = (0..100).map { splashContentRevealAlpha(it / 100f) }
        assertTrue(alphas.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })

        assertEquals(SPLASH_CONTENT_REVEAL_START_SCALE, splashContentRevealScale(0f), 0.001f)
        assertEquals(1f, splashContentRevealScale(1f), 0.001f)
        assertTrue(splashContentRevealScale(0.5f) > 0.99f)
        val scales = (0..100).map { splashContentRevealScale(it / 100f) }
        assertTrue(scales.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
        assertTrue(scales.all { it <= 1f })
    }

    @Test
    fun overlayFadeZoomsInAsItBecomesTransparent() {
        assertEquals(1f, splashOverlayFadeScale(1f), 0.001f)
        assertEquals(1f + SPLASH_OVERLAY_FADE_ZOOM, splashOverlayFadeScale(0f), 0.001f)
        assertTrue(splashOverlayFadeScale(0.5f) > 1f)
        assertTrue(splashOverlayFadeScale(0.2f) > splashOverlayFadeScale(0.8f))
    }

    @Test
    fun progressAfterRemapsLinearlyFromStart() {
        assertEquals(0f, splashProgressAfter(0.2f, 0.2f), 0.001f)
        assertEquals(1f, splashProgressAfter(1f, 0.2f), 0.001f)
        assertEquals(0.5f, splashProgressAfter(0.6f, 0.2f), 0.001f)
        assertEquals(0f, splashProgressAfter(0.1f, 0.2f), 0.001f)
    }
}
