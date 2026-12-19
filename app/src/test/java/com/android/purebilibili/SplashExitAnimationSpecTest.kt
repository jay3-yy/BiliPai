package com.android.purebilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashExitAnimationSpecTest {

    @Test
    fun usesExpectedTimingAndGeometry() {
        assertEquals(180L, splashSystemFadeDurationMs())
        assertEquals(800L, splashBrandIntroDurationMs())
        assertEquals(320L, splashBrandDwellDurationMs())
        assertEquals(560L, splashBrandExitDurationMs())
        assertEquals(180L, splashExitDurationMs())
        assertEquals(600L, splashContentRevealDurationMs())
        assertEquals(splashExitDurationMs() + 500L, splashExitWaitTimeoutMs())
        assertEquals(
            splashExitWaitTimeoutMs() + splashHomeReadyTimeoutMs() +
                splashBrandIntroDurationMs() + splashBrandDwellDurationMs() + splashBrandExitDurationMs(),
            splashContentRevealWaitTimeoutMs()
        )
        assertEquals(1.04f, SPLASH_CONTENT_REVEAL_START_SCALE, 0.001f)
        assertEquals(12f, SPLASH_CONTENT_REVEAL_RISE_DP, 0.001f)
        assertEquals(0.06f, SPLASH_OVERLAY_FADE_ZOOM, 0.001f)

        assertEquals(7, SPLASH_WAVE_LETTER_COUNT)
        assertEquals("bilipai", SPLASH_WAVE_TEXT)
        assertEquals(4, SPLASH_WAVE_PINK_START_INDEX)
        assertEquals(52f, SPLASH_WAVE_LETTER_STAGGER_MS, 0.001f)
        assertEquals(430f, SPLASH_WAVE_LETTER_DURATION_MS, 0.001f)
        assertEquals(20f, SPLASH_WAVE_LETTER_DROP_DP, 0.001f)
        assertEquals(-15f, SPLASH_WAVE_LETTER_RISE_DP, 0.001f)
        assertEquals(3f, SPLASH_WAVE_LETTER_OVERSHOOT_DP, 0.001f)

        assertEquals(5, SPLASH_EQUALIZER_BAR_COUNT)
        assertEquals(0.44f, SPLASH_WORDMARK_TOP_RATIO, 0.001f)
        assertEquals(1.02f, SPLASH_CURTAIN_LIFT_FRACTION, 0.001f)
        assertEquals(88, SPLASH_CURTAIN_HANDLE_WIDTH_DP)
        assertEquals(5, SPLASH_CURTAIN_HANDLE_HEIGHT_DP)
    }

    @Test
    fun lettersJumpInSequenceAndSettleBackToRest() {
        // 依次起跳：第 0 个字母从 0ms 起跳，后面的字母按 52ms 延迟
        assertEquals(0f, splashWaveLetterProgress(0f, 0), 0.001f)
        assertEquals(1f, splashWaveLetterProgress(1f, 0), 0.001f)
        assertEquals(0f, splashWaveLetterProgress(0f, 1), 0.001f)
        val firstStart = 52f / splashBrandIntroDurationMs()
        assertTrue(splashWaveLetterProgress(firstStart - 0.01f, 1) == 0f)
        assertTrue(splashWaveLetterProgress(firstStart + 0.01f, 1) > 0f)
        for (index in 0 until SPLASH_WAVE_LETTER_COUNT) {
            val values = (0..100).map { splashWaveLetterProgress(it / 100f, index) }
            assertTrue(values.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
            assertTrue(values.all { it in 0f..1f })
        }

        // 透明度：局部进度前 16% 淡入
        assertEquals(0f, splashWaveLetterOpacity(0f), 0.001f)
        assertEquals(1f, splashWaveLetterOpacity(0.16f), 0.001f)
        assertEquals(1f, splashWaveLetterOpacity(1f), 0.001f)
        val opacities = (0..100).map { splashWaveLetterOpacity(it / 100f) }
        assertTrue(opacities.all { it in 0f..1f })
        assertTrue(opacities.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })

        // 位移：20 → -15（弹起）→ +3（回落过冲）→ 0（落稳）
        assertEquals(SPLASH_WAVE_LETTER_DROP_DP, splashWaveLetterOffsetDp(0f), 0.001f)
        assertEquals(SPLASH_WAVE_LETTER_RISE_DP, splashWaveLetterOffsetDp(0.42f), 0.001f)
        assertEquals(SPLASH_WAVE_LETTER_OVERSHOOT_DP, splashWaveLetterOffsetDp(0.72f), 0.001f)
        assertEquals(0f, splashWaveLetterOffsetDp(1f), 0.001f)
        val offsets = (0..100).map { splashWaveLetterOffsetDp(it / 100f) }
        assertTrue(offsets.all { it in SPLASH_WAVE_LETTER_RISE_DP..SPLASH_WAVE_LETTER_DROP_DP })
        val rise = (0..42).map { splashWaveLetterOffsetDp(it / 100f) }
        assertTrue(rise.zipWithNext().all { (previous, next) -> next <= previous + 0.0001f })
        val fall = (42..72).map { splashWaveLetterOffsetDp(it / 100f) }
        assertTrue(fall.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
        val settle = (72..100).map { splashWaveLetterOffsetDp(it / 100f) }
        assertTrue(settle.zipWithNext().all { (previous, next) -> next <= previous + 0.0001f })
    }

    @Test
    fun equalizerFadesInAndKeepsBouncingWithinBounds() {
        val introMs = splashBrandIntroDurationMs().toFloat()
        assertEquals(0f, splashEqualizerAlpha(0f), 0.001f)
        assertEquals(0f, splashEqualizerAlpha(120f / introMs), 0.001f)
        assertEquals(1f, splashEqualizerAlpha(320f / introMs), 0.001f)
        assertEquals(1f, splashEqualizerAlpha(1f), 0.001f)
        val alphas = (0..100).map { splashEqualizerAlpha(it / 100f) }
        assertTrue(alphas.all { it in 0f..1.0001f })
        assertTrue(alphas.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })

        for (barIndex in 0 until SPLASH_EQUALIZER_BAR_COUNT) {
            val scales = (0..1440).map { splashEqualizerBarScaleAt(it.toFloat(), barIndex) }
            assertTrue(scales.all { it in 0.2999f..1.0001f })
            assertTrue(scales.any { it > 0.9f })
            assertTrue(scales.any { it < 0.4f })
            val introScales = (0..100).map { splashEqualizerBarScale(it / 100f, barIndex) }
            assertEquals(
                splashEqualizerBarScaleAt(splashWaveElapsedMs(1f), barIndex),
                introScales.last(),
                0.001f,
            )
        }
        // 不同音浪条周期不同，同一时刻不会完全同步
        assertTrue(
            (0..50).any { step ->
                val t = step * 17f
                kotlin.math.abs(
                    splashEqualizerBarScaleAt(t, 0) - splashEqualizerBarScaleAt(t, 2)
                ) > 0.05f
            }
        )
    }

    @Test
    fun curtainHandleFadesInThenCurtainLiftsAway() {
        val introMs = splashBrandIntroDurationMs().toFloat()
        assertEquals(0f, splashCurtainHandleAlpha(0f), 0.001f)
        assertEquals(0f, splashCurtainHandleAlpha(260f / introMs), 0.001f)
        assertEquals(0.9f, splashCurtainHandleAlpha(460f / introMs), 0.001f)
        assertEquals(0.9f, splashCurtainHandleAlpha(1f), 0.001f)
        val handleAlphas = (0..100).map { splashCurtainHandleAlpha(it / 100f) }
        assertTrue(handleAlphas.all { it in 0f..0.9001f })
        assertTrue(handleAlphas.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })

        assertEquals(0f, splashCurtainLiftFraction(0f), 0.001f)
        assertEquals(1f, splashCurtainLiftFraction(1f), 0.001f)
        // 缓入缓出：中点走完一半，前段慢起
        assertEquals(0.5f, splashCurtainLiftFraction(0.5f), 0.001f)
        assertTrue(splashCurtainLiftFraction(0.1f) < 0.1f)
        assertTrue(splashCurtainLiftFraction(0.9f) > 0.9f)
        val lifts = (0..100).map { splashCurtainLiftFraction(it / 100f) }
        assertTrue(lifts.all { it in 0f..1.0001f })
        assertTrue(lifts.zipWithNext().all { (previous, next) -> next >= previous - 0.0001f })
    }

    @Test
    fun contentRevealStaysOpaqueAndSettlesFromZoomAndRise() {
        // 首页在幕布下方始终不透明，由幕布上移负责露出
        assertEquals(1f, splashContentRevealAlpha(0f), 0.001f)
        assertEquals(1f, splashContentRevealAlpha(0.5f), 0.001f)
        assertEquals(1f, splashContentRevealAlpha(1f), 0.001f)

        assertEquals(SPLASH_CONTENT_REVEAL_START_SCALE, splashContentRevealScale(0f), 0.001f)
        assertEquals(1f, splashContentRevealScale(1f), 0.001f)
        assertTrue(splashContentRevealScale(0.5f) > 0.99f)
        val scales = (0..100).map { splashContentRevealScale(it / 100f) }
        assertTrue(scales.all { it in 1f..SPLASH_CONTENT_REVEAL_START_SCALE + 0.0001f })
        assertTrue(scales.zipWithNext().all { (previous, next) -> next <= previous + 0.0001f })

        assertEquals(SPLASH_CONTENT_REVEAL_RISE_DP, splashContentRevealTranslationDp(0f), 0.001f)
        assertEquals(0f, splashContentRevealTranslationDp(1f), 0.001f)
        val rises = (0..100).map { splashContentRevealTranslationDp(it / 100f) }
        assertTrue(rises.all { it in 0f..SPLASH_CONTENT_REVEAL_RISE_DP + 0.0001f })
        assertTrue(rises.zipWithNext().all { (previous, next) -> next <= previous + 0.0001f })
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
