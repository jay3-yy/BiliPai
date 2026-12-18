package com.android.purebilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashExitAnimationSpecTest {

    @Test
    fun usesExpectedTimingAndGeometry() {
        assertEquals(200L, splashSystemFadeDurationMs())
        assertEquals(460L, splashBrandIntroDurationMs())
        assertEquals(80L, splashBrandDwellDurationMs())
        assertEquals(340L, splashBrandExitDurationMs())
        assertEquals(200L, splashExitDurationMs())
        assertEquals(380L, splashContentRevealDurationMs())
        assertEquals(splashExitDurationMs() + 500L, splashExitWaitTimeoutMs())
        assertEquals(
            splashExitWaitTimeoutMs() + splashHomeReadyTimeoutMs() +
                splashBrandIntroDurationMs() + splashBrandDwellDurationMs() + splashBrandExitDurationMs(),
            splashContentRevealWaitTimeoutMs()
        )
        assertEquals(0.96f, SPLASH_CONTENT_REVEAL_START_SCALE, 0.001f)
        assertEquals(0.06f, SPLASH_OVERLAY_FADE_ZOOM, 0.001f)
        assertEquals(0.86f, SPLASH_BRAND_LOGO_START_SCALE, 0.001f)
        assertEquals(12f, SPLASH_BRAND_WORDMARK_RISE_DP, 0.001f)
        assertEquals(0.08f, SPLASH_BRAND_EXIT_ZOOM, 0.001f)
    }

    @Test
    fun brandLogoScalesUpAndSettlesMonotonically() {
        assertEquals(SPLASH_BRAND_LOGO_START_SCALE, splashBrandLogoScale(0f), 0.001f)
        assertEquals(1f, splashBrandLogoScale(0.62f), 0.001f)
        assertEquals(1f, splashBrandLogoScale(1f), 0.001f)
        assertTrue(splashBrandLogoScale(0.2f) > splashBrandLogoScale(0.05f))
        val scales = (0..100).map { splashBrandLogoScale(it / 100f) }
        assertTrue(scales.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
        assertTrue(scales.all { it in SPLASH_BRAND_LOGO_START_SCALE..1.0001f })
    }

    @Test
    fun brandLogoFadesInWithinFirstThird() {
        assertEquals(0f, splashBrandLogoAlpha(0f), 0.001f)
        assertEquals(1f, splashBrandLogoAlpha(0.30f), 0.001f)
        assertEquals(1f, splashBrandLogoAlpha(1f), 0.001f)
        val alphas = (0..100).map { splashBrandLogoAlpha(it / 100f) }
        assertTrue(alphas.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
    }

    @Test
    fun brandAuroraGlowAndHaloExpandSmoothly() {
        assertEquals(0f, splashBrandGlowAlpha(0f), 0.001f)
        assertEquals(1f, splashBrandGlowAlpha(0.65f), 0.001f)
        assertEquals(1f, splashBrandGlowAlpha(1f), 0.001f)

        assertEquals(SPLASH_BRAND_GLOW_START_SCALE, splashBrandGlowScale(0f), 0.001f)
        assertEquals(SPLASH_BRAND_GLOW_END_SCALE, splashBrandGlowScale(0.85f), 0.001f)
        assertEquals(SPLASH_BRAND_GLOW_END_SCALE, splashBrandGlowScale(1f), 0.001f)

        assertEquals(SPLASH_BRAND_HALO_START_SCALE, splashBrandHaloScale(0f), 0.001f)
        assertEquals(SPLASH_BRAND_HALO_END_SCALE, splashBrandHaloScale(1f), 0.001f)

        val glowScales = (0..100).map { splashBrandGlowScale(it / 100f) }
        assertTrue(glowScales.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
        val haloScales = (0..100).map { splashBrandHaloScale(it / 100f) }
        assertTrue(haloScales.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
    }

    @Test
    fun brandWordmarkRisesAndFadesInAfterLogo() {
        assertEquals(0f, splashBrandWordmarkAlpha(0.28f), 0.001f)
        assertEquals(1f, splashBrandWordmarkAlpha(0.90f), 0.001f)
        assertEquals(1f, splashBrandWordmarkAlpha(1f), 0.001f)

        assertEquals(1f, splashBrandWordmarkRise(0f), 0.001f)
        assertEquals(1f, splashBrandWordmarkRise(0.28f), 0.001f)
        assertEquals(0f, splashBrandWordmarkRise(0.90f), 0.001f)
        assertEquals(0f, splashBrandWordmarkRise(1f), 0.001f)

        val alphas = (0..100).map { splashBrandWordmarkAlpha(it / 100f) }
        assertTrue(alphas.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
        val rises = (0..100).map { splashBrandWordmarkRise(it / 100f) }
        assertTrue(rises.zipWithNext().all { (previous, next) -> next <= previous + 0.0001f })
    }

    @Test
    fun brandExitZoomsThroughAndFadesOutCompletely() {
        assertEquals(1f, splashBrandExitAlpha(0f), 0.001f)
        assertEquals(0f, splashBrandExitAlpha(1f), 0.001f)
        assertTrue(splashBrandExitAlpha(0.5f) in 0.2f..0.8f)
        val alphas = (0..100).map { splashBrandExitAlpha(it / 100f) }
        assertTrue(alphas.zipWithNext().all { (previous, next) -> next <= previous + 0.0001f })

        assertEquals(1f, splashBrandExitScale(0f), 0.001f)
        assertEquals(1f + SPLASH_BRAND_EXIT_ZOOM, splashBrandExitScale(1f), 0.001f)
        // 加速推近：前半段缩放变化小于后半段
        assertTrue(
            splashBrandExitScale(0.5f) - 1f <
                1f + SPLASH_BRAND_EXIT_ZOOM - splashBrandExitScale(0.5f)
        )
        val scales = (0..100).map { splashBrandExitScale(it / 100f) }
        assertTrue(scales.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
    }

    @Test
    fun contentRevealZoomsInAndFadesInMonotonically() {
        assertEquals(0f, splashContentRevealAlpha(0f), 0.001f)
        assertEquals(1f, splashContentRevealAlpha(1f), 0.001f)
        assertTrue(splashContentRevealAlpha(0.35f) > 0.5f)

        assertEquals(SPLASH_CONTENT_REVEAL_START_SCALE, splashContentRevealScale(0f), 0.001f)
        assertEquals(1f, splashContentRevealScale(1f), 0.001f)
        // 起势快、收尾稳：过半时已接近最终比例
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
