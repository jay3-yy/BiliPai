package com.bytedance.danmaku.render.engine.render.draw.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TextDrawItemStrokeColorTest {

    @Test
    fun disabledOptionAlwaysKeepsDefaultStroke() {
        val defaultBlack = 0xFF000000.toInt()
        assertEquals(
            defaultBlack,
            resolveAdaptiveDanmakuStrokeColor(0xFF000000.toInt(), null, defaultBlack, adaptiveEnabled = false),
        )
    }

    @Test
    fun lightAndStandardRedTextKeepDefaultDarkStroke() {
        val defaultBlack = 0xFF000000.toInt()
        assertEquals(defaultBlack, resolveAdaptiveDanmakuStrokeColor(0xFFFFFFFF.toInt(), null, defaultBlack, adaptiveEnabled = true))
        assertEquals(defaultBlack, resolveAdaptiveDanmakuStrokeColor(0xFFFFFF00.toInt(), null, defaultBlack, adaptiveEnabled = true))
        assertEquals(defaultBlack, resolveAdaptiveDanmakuStrokeColor(0xFF66CCFF.toInt(), null, defaultBlack, adaptiveEnabled = true))
        assertEquals(defaultBlack, resolveAdaptiveDanmakuStrokeColor(0xFFFF0000.toInt(), null, defaultBlack, adaptiveEnabled = true))
    }

    @Test
    fun darkTextSwitchesToWhiteStrokePreservingAlphaWhenEnabled() {
        val opaqueBlack = 0xFF000000.toInt()
        val translucentBlack = 0x61000000
        assertEquals(0xFFFFFFFF.toInt(), resolveAdaptiveDanmakuStrokeColor(0xFF000000.toInt(), null, opaqueBlack, adaptiveEnabled = true))
        assertEquals(0xFFFFFFFF.toInt(), resolveAdaptiveDanmakuStrokeColor(0xFF333333.toInt(), null, opaqueBlack, adaptiveEnabled = true))
        assertEquals(0xFFFFFFFF.toInt(), resolveAdaptiveDanmakuStrokeColor(0xFF1A237E.toInt(), null, opaqueBlack, adaptiveEnabled = true))
        assertEquals(0xFFFFFFFF.toInt(), resolveAdaptiveDanmakuStrokeColor(0xFF4A148C.toInt(), null, opaqueBlack, adaptiveEnabled = true))
        assertEquals(0x61FFFFFF, resolveAdaptiveDanmakuStrokeColor(0xFF000000.toInt(), null, translucentBlack, adaptiveEnabled = true))
    }

    @Test
    fun explicitStrokeColorIsAlwaysRespected() {
        val customStroke = 0xFFFF0000.toInt()
        assertEquals(
            customStroke,
            resolveAdaptiveDanmakuStrokeColor(0xFF000000.toInt(), customStroke, 0xFF000000.toInt(), adaptiveEnabled = true),
        )
    }

    @Test
    fun vipGradientColors_defaultToPinkBlueAndPreferCustomPalette() {
        assertEquals(
            listOf(0xFFF2509E.toInt(), 0xFF308BCD.toInt()),
            TextDrawItem.resolveVipGradientColors(null).toList(),
        )
        assertEquals(
            listOf(0xFFF2509E.toInt(), 0xFF308BCD.toInt()),
            TextDrawItem.resolveVipGradientColors(intArrayOf(0xFFFF0000.toInt())).toList(),
        )
        val serverPalette = intArrayOf(0xFFAA11CC.toInt(), 0xFF22BBEE.toInt())
        assertEquals(
            serverPalette.toList(),
            TextDrawItem.resolveVipGradientColors(serverPalette).toList(),
        )
    }
}
