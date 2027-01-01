package com.android.purebilibili.feature.audio.screen

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.android.purebilibili.core.theme.calculateContrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MusicPlayerContentColorPolicyTest {

    private val onLight = Color(0xFF1C1B1F) // typical MD3 onSurface
    private val onDark = Color(0xFFE6E1E5) // typical MD3 inverseOnSurface

    @Test
    fun lightPaletteUsesThemeOnSurfaceToken() {
        assertEquals(
            onLight,
            resolveMusicPlayerContentColor(
                backgroundColor = Color(0xFFF5F5F5),
                onLightBackground = onLight,
                onDarkBackground = onDark,
            )
        )
    }

    @Test
    fun darkPaletteUsesThemeInverseOnSurfaceToken() {
        assertEquals(
            onDark,
            resolveMusicPlayerContentColor(
                backgroundColor = Color(0xFF342B42),
                onLightBackground = onLight,
                onDarkBackground = onDark,
            )
        )
    }

    @Test
    fun borderlineLightBackgroundStillPrefersOnSurface() {
        assertEquals(
            onLight,
            resolveMusicPlayerContentColor(
                backgroundColor = Color(0xFFBDBDBD),
                onLightBackground = onLight,
                onDarkBackground = onDark,
            )
        )
    }

    @Test
    fun accentUsesTheReadableThemeVariantOnTheImmersiveFloor() {
        val primary = Color(0xFF503077)
        val inversePrimary = Color(0xFFD7C6F4)
        val accent = resolveMusicPlayerAccentColor(primary, inversePrimary)

        assertEquals(inversePrimary, accent)
        assertTrue(calculateContrastRatio(accent, Color(0xFF4D4D4D)) >= 4.5f)
    }

    @Test
    fun accentFallsBackToWhiteWhenBothThemeVariantsAreMuted() {
        assertEquals(
            Color.White,
            resolveMusicPlayerAccentColor(Color(0xFF777777), Color(0xFF888888)),
        )
    }

    @Test
    fun artworkScrimKeepsWhiteTextLegibleOverBrightArtwork() {
        val top = MusicArtworkScrimColors.first().compositeOver(Color.White)
        val middle = MusicArtworkScrimColors[1].compositeOver(Color.White)
        val bottom = MusicArtworkScrimColors.last().compositeOver(Color.White)

        assertTrue(calculateContrastRatio(Color.White, top) >= 4.5f)
        assertTrue(calculateContrastRatio(Color.White.copy(alpha = 0.78f).compositeOver(middle), middle) >= 4.5f)
        assertTrue(calculateContrastRatio(Color.White.copy(alpha = 0.72f).compositeOver(bottom), bottom) >= 4.5f)
    }

    @Test
    fun darkBackgroundCanUseHighContrastWhite() {
        assertEquals(
            Color.White,
            resolveMusicPlayerContentColor(
                backgroundColor = Color(0xFF2A2A2A),
                onLightBackground = onLight,
                onDarkBackground = Color.White,
            )
        )
    }

    @Test
    fun immersivePanelKeepsArtworkHueOnADarkReadableFloor() {
        val artworkColor = Color(0xFF9CA9F5)
        val panelColor = resolveMusicImmersivePanelColor(artworkColor, Color.Black)

        assertTrue(panelColor.luminance() < 0.45f)
        assertEquals(
            Color.White,
            resolveMusicPlayerContentColor(
                backgroundColor = panelColor,
                onLightBackground = onLight,
                onDarkBackground = Color.White,
            ),
        )
    }

    @Test
    fun immersivePanelKeepsWhiteTextReadableForTheBrightestArtwork() {
        val panelColor = resolveMusicImmersivePanelColor(Color.White, Color.Black)

        assertTrue(calculateContrastRatio(Color.White, panelColor) >= 4.5f)
    }

    @Test
    fun themeContentColorsProvideReadableTextInBothLightAndDarkSchemes() {
        val lightScheme = androidx.compose.material3.lightColorScheme()
        val darkScheme = androidx.compose.material3.darkColorScheme()

        val (lightSchemeOnLight, lightSchemeOnDark) = resolveMusicPlayerThemeContentColors(lightScheme)
        val (darkSchemeOnLight, darkSchemeOnDark) = resolveMusicPlayerThemeContentColors(darkScheme)

        assertTrue(calculateContrastRatio(lightSchemeOnLight, Color(0xFFF5F5F5)) >= 4.5f)
        assertTrue(calculateContrastRatio(darkSchemeOnLight, Color(0xFFF5F5F5)) >= 4.5f)

        assertTrue(calculateContrastRatio(lightSchemeOnDark, Color(0xFF1C1B1F)) >= 4.5f)
        assertTrue(calculateContrastRatio(darkSchemeOnDark, Color(0xFF1C1B1F)) >= 4.5f)
    }

    @Test
    fun contrastProtectionPicksHigherContrastEvenWhenTokensAreSwapped() {
        val darkBackground = Color(0xFF221A2E)
        val lightForeground = Color(0xFFE6E1E5)
        val darkForeground = Color(0xFF1C1B1F)

        val result = resolveMusicPlayerContentColor(
            backgroundColor = darkBackground,
            onLightBackground = lightForeground,
            onDarkBackground = darkForeground,
        )
        assertEquals(lightForeground, result)
        assertTrue(calculateContrastRatio(result, darkBackground) >= 4.5f)
    }

    @Test
    fun glassTextButtonUsesDarkGlassBaseEvenWhenSelectedInLiquidGlassMode() {
        val tuning = com.android.purebilibili.feature.home.components.resolveLiquidGlassTuning(progress = 0.5f)
        val expectedDarkGlass = com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarContainerColor(
            darkTheme = true,
            liquidGlassTuning = tuning,
        )
        val unselected = resolveMusicGlassTextButtonContainerColor(
            useLiquidGlass = true,
            isSelected = false,
            isDarkEnvironment = true,
            accentColor = Color.White,
            unselectedFallbackColor = Color.Black.copy(alpha = 0.42f),
            liquidGlassTuning = tuning,
        )
        val selected = resolveMusicGlassTextButtonContainerColor(
            useLiquidGlass = true,
            isSelected = true,
            isDarkEnvironment = true,
            accentColor = Color.White,
            unselectedFallbackColor = Color.Black.copy(alpha = 0.42f),
            liquidGlassTuning = tuning,
        )
        assertEquals(expectedDarkGlass, unselected)
        assertEquals(expectedDarkGlass, selected)

        val nonGlassSelected = resolveMusicGlassTextButtonContainerColor(
            useLiquidGlass = false,
            isSelected = true,
            isDarkEnvironment = true,
            accentColor = Color.White,
            unselectedFallbackColor = Color.Black.copy(alpha = 0.42f),
            liquidGlassTuning = tuning,
        )
        assertEquals(Color.White.copy(alpha = 0.26f), nonGlassSelected)
    }
}
