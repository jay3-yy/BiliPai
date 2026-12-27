package com.android.purebilibili.feature.video.danmaku

import android.graphics.Color
import com.android.purebilibili.core.store.danmaku.DANMAKU_TEXT_COLOR_AUTO_CONTRAST
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DanmakuAdaptiveContrastPolicyTest {

    @Test
    fun luminance_samplesOnlyConfiguredTopDisplayArea() {
        val width = 4
        val height = 4
        // Top half white, bottom half black.
        val pixels = IntArray(width * height) { index ->
            if (index < width * 2) Color.WHITE else Color.BLACK
        }

        val topHalfLuma = resolveDanmakuAdaptiveLuminance(pixels, width, height, displayAreaRatio = 0.5f)
        val fullFrameLuma = resolveDanmakuAdaptiveLuminance(pixels, width, height, displayAreaRatio = 1.0f)

        assertEquals(1f, topHalfLuma, 0.001f)
        assertEquals(0.5f, fullFrameLuma, 0.001f)
    }

    @Test
    fun hysteresis_preventsFlickerInMidToneBand() {
        assertFalse(resolveDanmakuAdaptiveLightBackground(luminance = 0.55f, previousLightBackground = false))
        assertTrue(resolveDanmakuAdaptiveLightBackground(luminance = 0.65f, previousLightBackground = false))
        assertTrue(resolveDanmakuAdaptiveLightBackground(luminance = 0.55f, previousLightBackground = true))
        assertFalse(resolveDanmakuAdaptiveLightBackground(luminance = 0.45f, previousLightBackground = true))
        assertTrue(resolveDanmakuAdaptiveLightBackground(luminance = Float.NaN, previousLightBackground = true))
    }

    @Test
    fun palette_switchesTextAndStrokeForAutoContrastAndLeavesOtherModesAlone() {
        val original = resolveDanmakuTextPalette(configuredTextColor = 0, lightBackground = true)
        assertEquals(0, original.textColorOverride)
        assertEquals(DANMAKU_DEFAULT_STROKE_COLOR, original.strokeColor)

        val custom = resolveDanmakuTextPalette(configuredTextColor = 0xFF66CCFF.toInt(), lightBackground = true)
        assertEquals(0xFF66CCFF.toInt(), custom.textColorOverride)
        assertEquals(DANMAKU_DEFAULT_STROKE_COLOR, custom.strokeColor)

        val autoDarkBg = resolveDanmakuTextPalette(
            configuredTextColor = DANMAKU_TEXT_COLOR_AUTO_CONTRAST,
            lightBackground = false,
        )
        assertEquals(DANMAKU_ADAPTIVE_LIGHT_TEXT_COLOR, autoDarkBg.textColorOverride)
        assertEquals(DANMAKU_DEFAULT_STROKE_COLOR, autoDarkBg.strokeColor)

        val autoLightBg = resolveDanmakuTextPalette(
            configuredTextColor = DANMAKU_TEXT_COLOR_AUTO_CONTRAST,
            lightBackground = true,
        )
        assertEquals(DANMAKU_ADAPTIVE_DARK_TEXT_COLOR, autoLightBg.textColorOverride)
        assertEquals(DANMAKU_ADAPTIVE_LIGHT_STROKE_COLOR, autoLightBg.strokeColor)
    }
}
