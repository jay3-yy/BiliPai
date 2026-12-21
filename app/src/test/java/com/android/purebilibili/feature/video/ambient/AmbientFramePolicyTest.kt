package com.android.purebilibili.feature.video.ambient

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AmbientFramePolicyTest {
    @Test fun samplePreservesLandscapePortraitAndSquareAspect() {
        assertEquals(96 to 54, ambientSampleSize(1920, 1080))
        assertEquals(54 to 96, ambientSampleSize(1080, 1920))
        assertEquals(96 to 96, ambientSampleSize(1, 1))
        assertEquals(1 to 96, ambientSampleSize(1, 10000))
    }

    @Test fun glassBoostIsLimitedToVisibleConsumersAndRespectsPowerSaving() {
        val edge = ambientSampleEdge(glass = true, glow = false, saving = false)
        assertEquals(160 to 90, ambientSampleSize(1920, 1080, edge))
        assertEquals(160, ambientSampleEdge(glass = true, glow = true, saving = false))
        assertEquals(240, ambientSampleEdge(glass = true, glow = false, saving = false, interactive = true))
        assertEquals(240, ambientSampleEdge(glass = true, glow = true, saving = false, interactive = true))
        assertEquals(96, ambientSampleEdge(glass = false, glow = false, saving = false))
        assertEquals(96, ambientSampleEdge(glass = true, glow = false, saving = true))
        assertEquals(96, ambientSampleEdge(glass = true, glow = true, saving = true, interactive = true))
        for (glow in listOf(true, false)) {
            assertEquals(64L, ambientIntervalMs(glow, saving = false, static = false, glass = true))
            assertEquals(250L, ambientIntervalMs(glow, saving = true, static = false, glass = true))
            assertEquals(250L, ambientIntervalMs(glow, saving = false, static = true, glass = true))
        }
    }

    @Test fun interactiveGlassFollowsPlaybackRateWithinCaptureBudget() {
        fun interval(rate: Float?, cost: Long = 5L) = ambientIntervalMs(
            glow = false, saving = false, static = false, glass = true,
            interactionRateHz = rate, sampleCostMs = cost,
        )
        assertEquals(64L, interval(null))
        assertEquals(42L, interval(0f))
        assertEquals(42L, interval(23.976f))
        assertEquals(40L, interval(25f))
        assertEquals(83L, interval(12f))
        assertEquals(33L, interval(60f))
        assertEquals(80L, interval(30f, cost = 40L))
        assertEquals(33L, ambientIntervalMs(true, false, false, glass = true, interactionRateHz = 30f))
        assertEquals(250L, ambientIntervalMs(false, true, false, glass = true, interactionRateHz = 30f))
        assertEquals(250L, ambientIntervalMs(false, false, true, glass = true, interactionRateHz = 30f))
    }

    @Test fun defaultsAndIntervalsKeepLegacySamplingAndLimitGlow() {
        assertFalse(AmbientSettings().enabled)
        assertEquals(0.30f, AmbientSettings().opacity)
        // 模糊条在动态画面下及时更新，静态或省电时降低频率。
        assertEquals(125L, ambientIntervalMs(false, false, false))
        assertEquals(250L, ambientIntervalMs(false, false, true))
        assertEquals(250L, ambientIntervalMs(false, true, false))
        assertEquals(125L, ambientIntervalMs(true, false, false))
        assertEquals(250L, ambientIntervalMs(true, true, false))
        assertEquals(250L, ambientIntervalMs(true, false, true))
        assertEquals(500L, ambientIntervalMs(true, true, true))
        assertFalse(shouldSampleAmbientFrame(false, 2, 2))
        assertTrue(shouldSampleAmbientFrame(false, 3, 2))
    }

    @Test fun largeChangesUseShortTransitionsWithoutHardSwitching() {
        assertEquals(180L, ambientTransitionMs(0.005f))
        assertEquals(140L, ambientTransitionMs(0.12f))
        assertEquals(96L, ambientTransitionMs(0.40f))
        val analyzer = AmbientFrameAnalyzer()
        val dark = IntArray(96 * 54) { 0xff000000.toInt() }
        analyzer.analyze(dark, 96, 54, 0)
        assertEquals(120L, analyzer.transitionMs)
        analyzer.analyze(IntArray(dark.size) { 0xffffffff.toInt() }, 96, 54, 125)
        assertEquals(96L, analyzer.transitionMs)
        analyzer.analyze(IntArray(dark.size) { 0xffffffff.toInt() }, 96, 54, 250)
        assertEquals(180L, analyzer.transitionMs)
    }

    @Test fun establishedCropUsesHysteresisToAvoidBorderJitter() {
        val analyzer = AmbientFrameAnalyzer()
        val width = 96; val height = 54
        val solidBars = IntArray(width * height) {
            if (it / width < 8 || it / width >= 46) 0xff000000.toInt() else 0xffffffff.toInt()
        }
        val expected = AmbientCrop(0, 8, width, 46)
        analyzer.analyze(solidBars, width, height, 0)
        analyzer.analyze(solidBars, width, height, 1000)
        assertEquals(expected, analyzer.analyze(solidBars, width, height, 2000))
        // 亮度 16（介于进入阈值 12 和保持阈值 18 之间）不应导致已确立的黑边抖回全帧。
        val nearThresholdBars = IntArray(width * height) {
            if (it / width < 8 || it / width >= 46) 0xff101010.toInt() else 0xffffffff.toInt()
        }
        analyzer.analyze(nearThresholdBars, width, height, 3000)
        analyzer.analyze(nearThresholdBars, width, height, 4000)
        assertEquals(expected, analyzer.analyze(nearThresholdBars, width, height, 5000))
    }

    @Test fun barsRequireThreeDetectionsAndDarkSceneCannotChangeCrop() {
        val analyzer = AmbientFrameAnalyzer()
        val width = 96; val height = 54
        val pixels = IntArray(width * height) { if (it / width < 8 || it / width >= 46) 0xff000000.toInt() else 0xffffffff.toInt() }
        val full = AmbientCrop(0, 0, width, height)
        assertEquals(full, analyzer.analyze(pixels, width, height, 0))
        assertEquals(full, analyzer.analyze(pixels, width, height, 1000))
        val cropped = AmbientCrop(0, 8, width, 46)
        assertEquals(cropped, analyzer.analyze(pixels, width, height, 2000))
        assertEquals(cropped, analyzer.analyze(IntArray(pixels.size) { 0xff000000.toInt() }, width, height, 3000))
    }

    @Test fun staticDetectionRecoversImmediatelyOnMotion() {
        val analyzer = AmbientFrameAnalyzer()
        val pixels = IntArray(96 * 54) { 0xff777777.toInt() }
        analyzer.analyze(pixels, 96, 54, 0)
        analyzer.analyze(pixels, 96, 54, 125)
        analyzer.analyze(pixels, 96, 54, 3125)
        assertTrue(analyzer.static)
        analyzer.analyze(IntArray(pixels.size) { 0xffffffff.toInt() }, 96, 54, 3250)
        assertFalse(analyzer.static)
    }

    @Test fun blurKeepsSpatialColorAndRemovesEmbeddedBlackEdges() {
        val analyzer = AmbientFrameAnalyzer()
        val w = 96; val h = 54
        val pixels = IntArray(w * h) { i ->
            when { i / w < 8 -> 0xff000000.toInt(); i % w < w / 2 -> 0xff0000ff.toInt(); else -> 0xffff8800.toInt() }
        }
        val blurred = analyzer.blur(pixels, w, h, AmbientCrop(0, 8, w, h))
        assertEquals(0xff0000ff.toInt(), blurred[10])
        assertEquals(0xffff8800.toInt(), blurred[85])
        // σ=6 spreads a sharp center boundary far enough that nearby pixels blend smoothly.
        val nearBoundaryRed = (blurred[w / 2 - 4] shr 16) and 255
        assertTrue(nearBoundaryRed in 20..200, "expected blended red channel near boundary, got $nearBoundaryRed")
    }
}
