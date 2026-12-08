package com.android.purebilibili.core.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.AppIconStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AppPreferenceIconVisualsTest {
    @Test
    fun `explicit neutral styles cannot be overridden by the settings color provider`() {
        for (theme in AppUiStyle.entries) {
            for (style in listOf(AppIconStyle.THEME_CONTAINER, AppIconStyle.MD3_STANDARD)) {
                assertFalse(resolveUsesColorfulPreferenceIcons(style, theme, settingsScope = true))
            }
        }
    }

    @Test
    fun `explicit colorful choices apply globally while auto preserves native md3`() {
        for (theme in AppUiStyle.entries) {
            for (style in listOf(AppIconStyle.SOFT_COLORFUL, AppIconStyle.VIVID_COLORFUL)) {
                assertTrue(resolveUsesColorfulPreferenceIcons(style, theme, settingsScope = false))
            }
        }
        assertFalse(resolveUsesColorfulPreferenceIcons(AppIconStyle.AUTO, AppUiStyle.MATERIAL3, true))
        assertFalse(resolveUsesColorfulPreferenceIcons(AppIconStyle.AUTO, AppUiStyle.MIUIX, false))
        assertTrue(resolveUsesColorfulPreferenceIcons(AppIconStyle.AUTO, AppUiStyle.MIUIX, true))
    }

    @Test
    fun `soft colorful uses translucent tonal container and theme-adapted glyph while vivid uses opaque gradient and white glyph`() {
        val sampleHue = AppPreferenceIconPalette.first()
        val softLightSpec = resolveColorfulPreferenceBackgroundSpec(
            color = sampleHue,
            style = AppIconStyle.SOFT_COLORFUL,
            isDark = false,
            glassBorder = false,
        )
        val softDarkSpec = resolveColorfulPreferenceBackgroundSpec(
            color = sampleHue.copy(alpha = 1f),
            style = AppIconStyle.SOFT_COLORFUL,
            isDark = true,
            glassBorder = false,
        )
        val vividSpec = resolveColorfulPreferenceBackgroundSpec(
            color = sampleHue,
            style = AppIconStyle.VIVID_COLORFUL,
            isDark = true,
            glassBorder = false,
        )

        assertTrue(softLightSpec.topColor.alpha in 0.10f..0.20f)
        assertTrue(softDarkSpec.topColor.alpha in 0.18f..0.28f)
        assertEquals(1f, vividSpec.topColor.alpha)
        assertNotEquals(vividSpec.topColor, vividSpec.bottomColor)

        val softLightGlyph = resolveColorfulPreferenceGlyphColor(sampleHue, AppIconStyle.SOFT_COLORFUL, isDark = false)
        val softDarkGlyph = resolveColorfulPreferenceGlyphColor(sampleHue, AppIconStyle.SOFT_COLORFUL, isDark = true)
        val vividGlyph = resolveColorfulPreferenceGlyphColor(sampleHue, AppIconStyle.VIVID_COLORFUL, isDark = true)

        assertTrue(softLightGlyph.luminance() < 0.35f)
        assertTrue(softDarkGlyph.luminance() > 0.45f)
        assertEquals(Color.White, vividGlyph)
    }
}
