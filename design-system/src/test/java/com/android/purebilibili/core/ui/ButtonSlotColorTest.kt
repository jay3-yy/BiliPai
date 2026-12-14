package com.android.purebilibili.core.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.theme.ACCESSIBLE_TEXT_MIN_CONTRAST
import com.android.purebilibili.core.theme.calculateContrastRatio
import com.android.purebilibili.core.theme.opaqueCompositeOver
import com.android.purebilibili.core.ui.renderer.glass.resolveGlassDialogActionContentColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ButtonSlotColorTest {
    private val scheme = darkColorScheme(surface = Color(0xFF111111), onSurface = Color.White)

    @Test
    fun glassConfirmLabelStaysReadableEvenWhenThePageRequestsItsOwnAccent() {
        for (theme in listOf(scheme, lightColorScheme())) {
            for (accent in listOf(Color(0xFFB9C7EF), Color(0xFF314568))) {
                val fill = accent.copy(alpha = 0.88f)
                val background = opaqueCompositeOver(fill, theme.surface)
                val foreground = resolveGlassDialogActionContentColor(fill, Color.White, true, theme)
                val palette = AppButtonSlotPalette(fill, foreground, enabled = true)
                assertTrue(calculateContrastRatio(foreground, background) >= ACCESSIBLE_TEXT_MIN_CONTRAST)
                val explicit = resolveButtonSlotColor(accent, palette, theme)
                assertTrue(calculateContrastRatio(explicit, background) >= ACCESSIBLE_TEXT_MIN_CONTRAST)
            }
        }
    }

    @Test
    fun disabledGlassActionResolvesItsLabelAgainstTheDimmedContainer() {
        val fill = Color(0xFFB9C7EF).copy(alpha = 0.88f * 0.45f)
        val label = resolveGlassDialogActionContentColor(fill, Color.White, false, scheme)
        val background = opaqueCompositeOver(fill, scheme.surface)
        assertTrue(label.alpha < 1f)
        assertTrue(calculateContrastRatio(opaqueCompositeOver(label, background), background) >= 3f)
    }

    @Test
    fun transparentButtonPreservesCallerForegroundForItsActualBackdrop() {
        val requested = Color(0xFF222222)
        val palette = AppButtonSlotPalette(Color.Transparent, Color.White, true)
        assertTrue(calculateContrastRatio(requested, scheme.surface) < ACCESSIBLE_TEXT_MIN_CONTRAST)
        assertEquals(requested, resolveButtonSlotColor(requested, palette, scheme))
    }

    @Test
    fun transparentButtonPreservesCustomAccentEvenWhenItFailsPageTextContrast() {
        val customAccent = Color(0xFFFF9DB5)
        val lightScheme = lightColorScheme(surface = Color.White, primary = customAccent)
        assertTrue(calculateContrastRatio(customAccent, lightScheme.surface) < ACCESSIBLE_TEXT_MIN_CONTRAST)
        for (container in listOf(Color.Transparent, Color.Unspecified)) {
            val palette = AppButtonSlotPalette(container, Color.Black, true)
            assertEquals(customAccent, resolveButtonSlotColor(customAccent, palette, lightScheme))
        }
    }

    @Test
    fun filledButtonStillCorrectsUnreadableForegroundAgainstItsContainer() {
        val requested = Color(0xFF222222)
        val palette = AppButtonSlotPalette(scheme.surface, Color.White, true)
        val actual = resolveButtonSlotColor(requested, palette, scheme)
        assertTrue(calculateContrastRatio(actual, scheme.surface) >= ACCESSIBLE_TEXT_MIN_CONTRAST)
    }

    @Test
    fun readableSemanticColorIsPreserved() {
        val requested = Color(0xFFFFB4AB)
        val palette = AppButtonSlotPalette(Color.Transparent, Color.White, true)
        assertEquals(requested, resolveButtonSlotColor(requested, palette, scheme))
    }

    @Test
    fun disabledButtonUsesDisabledContentInsteadOfPageAccent() {
        val disabled = Color.White.copy(alpha = 0.38f)
        val palette = AppButtonSlotPalette(Color.Transparent, disabled, false)
        assertEquals(disabled, resolveButtonSlotColor(Color.Red, palette, scheme))
        assertEquals(Color.Transparent, resolveButtonSlotColor(Color.Transparent, palette, scheme))
    }
}
