package com.android.purebilibili.core.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BiliPaiThemeIconPaletteTest {
    @Test
    fun exactPaletteColorsRoundTripWithoutColorLoss() {
        for (index in 0 until BILIPAI_THEME_ICON_PALETTE_SIZE) {
            assertEquals(
                index,
                resolveBiliPaiThemeIconIndex(
                    biliPaiThemeIconColor(index),
                    biliPaiThemeIconBackground(index),
                ),
            )
        }
    }

    @Test
    fun automaticBackgroundUsesExactPresetContrastAndIgnoresAlpha() {
        for (foreground in biliPaiIconForegroundChoices) {
            val index = resolveBiliPaiThemeIconIndex(foreground)
            assertEquals(foreground, biliPaiThemeIconColor(index))
            assertEquals(automaticBiliPaiIconBackground(foreground), biliPaiThemeIconBackground(index))
            assertTrue(isBiliPaiThemeIconExactMatch(foreground, null, index))
        }
        assertEquals(
            resolveBiliPaiThemeIconIndex(0xFF00A1D6.toInt()),
            resolveBiliPaiThemeIconIndex(0x0000A1D6),
        )
    }

    @Test
    fun backgroundSelectionDoesNotReplaceTheChosenMarkColor() {
        val foreground = biliPaiIconForegroundChoices.first()
        for (background in biliPaiIconBackgroundChoices) {
            val index = resolveBiliPaiThemeIconIndex(foreground, background)
            assertEquals(foreground, biliPaiThemeIconColor(index))
            assertEquals(background, biliPaiThemeIconBackground(index))
        }
    }

    @Test
    fun themeSelectionPersistsAcrossPaletteAndSplashChanges() {
        val managed = allManagedAppIconLauncherAliases("com.android.purebilibili")
        assertEquals(BILIPAI_THEME_ICON_KEY, normalizeAppIconKey(BILIPAI_THEME_ICON_KEY))
        for (index in 0 until BILIPAI_THEME_ICON_PALETTE_SIZE) {
            for (splash in listOf(false, true)) {
                val alias = resolveAppIconLauncherAlias(
                    "com.android.purebilibili.debug", BILIPAI_THEME_ICON_KEY,
                    splashIconVisible = splash, themeIconIndex = index,
                )
                assertTrue(alias in managed)
                assertEquals(
                    "com.android.purebilibili.MainActivityAliasBiliPaiTheme" +
                        index.toString().padStart(3, '0') + if (splash) "" else "NoIcon",
                    alias,
                )
            }
        }
    }

    @Test
    fun legacyOutOfRangePaletteIndicesNormalizeToDefault() {
        assertEquals(DEFAULT_BILIPAI_THEME_ICON_INDEX, normalizeBiliPaiThemeIconIndex(-1))
        assertEquals(DEFAULT_BILIPAI_THEME_ICON_INDEX, normalizeBiliPaiThemeIconIndex(BILIPAI_THEME_ICON_PALETTE_SIZE))
        assertEquals(DEFAULT_BILIPAI_THEME_ICON_INDEX, normalizeBiliPaiThemeIconIndex(719))
        assertEquals(
            biliPaiThemeAliasSuffix(DEFAULT_BILIPAI_THEME_ICON_INDEX, true),
            biliPaiThemeAliasSuffix(719, true),
        )
    }

    @Test
    fun exactMatchDetectionDistinguishesZeroDiffFromNearestPreset() {
        val exactFg = biliPaiIconForegroundChoices.first()
        val exactBg = biliPaiIconBackgroundChoices.first()
        val exactIndex = resolveBiliPaiThemeIconIndex(exactFg, exactBg)
        assertTrue(isBiliPaiThemeIconExactMatch(exactFg, exactBg, exactIndex))

        val approxFg = 0xFF123456.toInt()
        val approxIndex = resolveBiliPaiThemeIconIndex(approxFg, exactBg)
        assertFalse(isBiliPaiThemeIconExactMatch(approxFg, exactBg, approxIndex))
    }

    @Test
    fun migrateOutOfRangeIndexRematchesSavedColorBeforeFallingBackToDefault() {
        val targetFg = biliPaiIconForegroundChoices.last()
        val targetBg = biliPaiIconBackgroundChoices.last()
        val expected = resolveBiliPaiThemeIconIndex(targetFg, targetBg)

        assertEquals(
            expected,
            migrateBiliPaiThemeIconIndex(
                storedIndex = 719,
                customForeground = targetFg,
                customBackground = targetBg,
            ),
        )
        assertEquals(
            expected,
            migrateBiliPaiThemeIconIndex(
                storedIndex = expected,
                customForeground = null,
                customBackground = null,
            ),
        )
        assertEquals(
            DEFAULT_BILIPAI_THEME_ICON_INDEX,
            migrateBiliPaiThemeIconIndex(
                storedIndex = 719,
                customForeground = null,
                customBackground = null,
                fallbackPrimaryArgb = null,
            ),
        )
    }
}
