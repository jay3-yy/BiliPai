package com.android.purebilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashExitAnimationSpecTest {

    @Test
    fun usesExpectedTimingAndGeometry() {
        assertEquals(180L, splashSystemFadeDurationMs())
        assertEquals(900L, splashBrandIntroDurationMs())
        assertEquals(350L, splashBrandDwellDurationMs())
        assertEquals(480L, splashBrandExitDurationMs())
        assertEquals(180L, splashExitDurationMs())
        assertEquals(600L, splashContentRevealDurationMs())
        assertEquals(splashExitDurationMs() + 500L, splashExitWaitTimeoutMs())
        assertEquals(
            splashExitWaitTimeoutMs() + splashHomeReadyTimeoutMs() +
                splashBrandIntroDurationMs() + splashBrandDwellDurationMs() + splashBrandExitDurationMs(),
            splashContentRevealWaitTimeoutMs()
        )
        assertEquals(0.97f, SPLASH_CONTENT_REVEAL_START_SCALE, 0.001f)
        assertEquals(0.06f, SPLASH_OVERLAY_FADE_ZOOM, 0.001f)
        assertEquals(72, SPLASH_DUST_COUNT)
        assertEquals(0.44f, SPLASH_DUST_CENTER_Y_RATIO, 0.001f)
        assertEquals(0.57f, SPLASH_BRAND_WORDMARK_CENTER_Y_RATIO, 0.001f)
        assertEquals(0.58f, SPLASH_DUST_SPREAD_RATIO, 0.001f)
        assertEquals(0.42f, SPLASH_DUST_CORE_RADIUS_RATIO, 0.001f)
        assertEquals(0.60f, SPLASH_BRAND_CORE_START_SCALE, 0.001f)
        assertEquals(1.10f, SPLASH_BRAND_CORE_END_SCALE, 0.001f)
        assertEquals(12f, SPLASH_BRAND_WORDMARK_RISE_DP, 0.001f)
        assertEquals(0.96f, SPLASH_BRAND_WORDMARK_START_SCALE, 0.001f)
        assertEquals(0.05f, SPLASH_BRAND_EXIT_ZOOM, 0.001f)
    }

    @Test
    fun dustGathersToCenterThenScattersGently() {
        assertEquals(0f, splashDustGather(0f), 0.001f)
        assertEquals(1f, splashDustGather(0.52f), 0.001f)
        assertEquals(1f, splashDustGather(1f), 0.001f)
        val gathers = (0..100).map { splashDustGather(it / 100f) }
        assertTrue(gathers.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })

        assertEquals(0f, splashDustScatter(0f), 0.001f)
        assertEquals(0f, splashDustScatter(0.55f), 0.001f)
        assertEquals(1f, splashDustScatter(1f), 0.001f)
        val scatters = (0..100).map { splashDustScatter(it / 100f) }
        assertTrue(scatters.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })

        // 汇聚前半径系数 1.0，完全汇聚时收缩到 0.08；散开阶段半径增大
        assertEquals(1f, splashDustRadiusScale(0f, 0f, 1f), 0.001f)
        assertEquals(0.08f, splashDustRadiusScale(1f, 0f, 1f), 0.001f)
        assertTrue(splashDustRadiusScale(1f, 1f, 1f) > splashDustRadiusScale(1f, 0f, 1f))
        assertTrue(splashDustRadiusScale(0.5f, 0f, 1f) in 0.08f..1f)
    }

    @Test
    fun dustFadesInAndOutWithBoundedTwinkle() {
        assertEquals(0f, splashDustAlpha(0f), 0.001f)
        assertEquals(1f, splashDustAlpha(0.45f), 0.001f)
        assertEquals(0f, splashDustAlpha(1f), 0.001f)
        val alphas = (0..100).map { splashDustAlpha(it / 100f) }
        assertTrue(alphas.all { it in 0f..1.0001f })
        assertTrue(alphas[5] < alphas[20])
        assertTrue(alphas[90] < alphas[70])

        for (weight in listOf(0.4f, 0.7f, 1f)) {
            for (phase in listOf(0f, 1.3f, 3.7f, 6.1f)) {
                val values = (0..100).map { splashDustTwinkle(it / 100f, weight, phase) }
                assertTrue(values.all { it in 0.1f..1.0001f })
            }
        }
    }

    @Test
    fun coreGlowRisesHoldsThenFadesOut() {
        assertEquals(0f, splashBrandCoreAlpha(0f), 0.001f)
        assertEquals(1f, splashBrandCoreAlpha(0.42f), 0.001f)
        assertEquals(1f, splashBrandCoreAlpha(0.62f), 0.001f)
        assertEquals(0f, splashBrandCoreAlpha(0.94f), 0.001f)
        assertEquals(0f, splashBrandCoreAlpha(1f), 0.001f)
        val alphas = (0..100).map { splashBrandCoreAlpha(it / 100f) }
        assertTrue(alphas.all { it in 0f..1.0001f })
        assertTrue(alphas[15] < alphas[35])
        assertTrue(alphas[80] < alphas[65])

        assertEquals(SPLASH_BRAND_CORE_START_SCALE, splashBrandCoreScale(0f), 0.001f)
        assertEquals(SPLASH_BRAND_CORE_END_SCALE, splashBrandCoreScale(0.80f), 0.001f)
        assertEquals(SPLASH_BRAND_CORE_END_SCALE, splashBrandCoreScale(1f), 0.001f)
        val scales = (0..100).map { splashBrandCoreScale(it / 100f) }
        assertTrue(scales.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
    }

    @Test
    fun dwellBreathingRisesAndReturnsToRest() {
        assertEquals(0f, splashBrandBreathWave(0f), 0.001f)
        assertEquals(1f, splashBrandBreathWave(0.5f), 0.001f)
        assertEquals(0f, splashBrandBreathWave(1f), 0.001f)
        val waves = (0..100).map { splashBrandBreathWave(it / 100f) }
        assertTrue(waves.all { it in 0f..1.0001f })
    }

    @Test
    fun brandWordmarkRisesAndFadesInAfterGather() {
        assertEquals(0f, splashBrandWordmarkAlpha(0.30f), 0.001f)
        assertEquals(1f, splashBrandWordmarkAlpha(0.78f), 0.001f)
        assertEquals(1f, splashBrandWordmarkAlpha(1f), 0.001f)

        assertEquals(1f, splashBrandWordmarkRise(0f), 0.001f)
        assertEquals(1f, splashBrandWordmarkRise(0.30f), 0.001f)
        assertEquals(0f, splashBrandWordmarkRise(0.78f), 0.001f)
        assertEquals(0f, splashBrandWordmarkRise(1f), 0.001f)

        assertEquals(SPLASH_BRAND_WORDMARK_START_SCALE, splashBrandWordmarkScale(0f), 0.001f)
        assertEquals(1f, splashBrandWordmarkScale(0.78f), 0.001f)
        assertEquals(1f, splashBrandWordmarkScale(1f), 0.001f)

        val alphas = (0..100).map { splashBrandWordmarkAlpha(it / 100f) }
        assertTrue(alphas.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
        val rises = (0..100).map { splashBrandWordmarkRise(it / 100f) }
        assertTrue(rises.zipWithNext().all { (previous, next) -> next <= previous + 0.0001f })
        val scales = (0..100).map { splashBrandWordmarkScale(it / 100f) }
        assertTrue(scales.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
        assertTrue(scales.all { it in SPLASH_BRAND_WORDMARK_START_SCALE..1.0001f })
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
