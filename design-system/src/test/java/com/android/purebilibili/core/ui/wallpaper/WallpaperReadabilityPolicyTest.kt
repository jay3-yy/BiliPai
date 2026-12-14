package com.android.purebilibili.core.ui.wallpaper

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.android.purebilibili.core.ui.blur.ProgressiveFadeDefaults
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WallpaperReadabilityPolicyTest {
    @Test
    fun darkWallpaperGetsLocalLightProtectionForDarkText() {
        val alpha = resolveWallpaperProtectionAlpha(WallpaperLuminanceBand(0f, 0f, 0f), Color.White, Color.Black, false)
        val painted = Color.White.copy(alpha = alpha).compositeOver(Color.Black)
        assertTrue((painted.luminance() + 0.05f) / 0.05f >= 4.49f)
        val alreadyReadable = resolveWallpaperProtectionAlpha(WallpaperLuminanceBand(1f, 1f, 1f), Color.White, Color.Black, false)
        assertTrue(alpha > alreadyReadable)
    }

    @Test
    fun brightHighlightsStillReceiveProtectionEvenWhenAverageIsDark() {
        val mixed = WallpaperLuminanceBand(0f, 0.08f, 1f)
        val alpha = resolveWallpaperProtectionAlpha(mixed, Color.Black, Color.White, true)
        val painted = Color.Black.copy(alpha = alpha).compositeOver(Color.White)
        assertTrue(1.05f / (painted.luminance() + 0.05f) >= 4.49f)
        val dark = resolveWallpaperProtectionAlpha(WallpaperLuminanceBand(0f, 0f, 0f), Color.Black, Color.White, true)
        assertTrue(alpha > dark)
        assertTrue(dark <= 0.1f)
    }

    @Test
    fun wallpaperFadeProtectsControlsThenEndsFullyTransparent() {
        val stops = ProgressiveFadeDefaults.createStops(Color.White.copy(alpha = 0.6f), protectedFraction = 0.65f)
        assertEquals(0f, stops.first().first)
        assertEquals(0.65f, stops[1].first)
        assertEquals(stops.first().second.alpha, stops[1].second.alpha)
        assertEquals(1f, stops.last().first)
        assertEquals(0f, stops.last().second.alpha)
        stops.zipWithNext().forEach { (a, b) ->
            assertTrue(a.first < b.first)
            assertTrue(a.second.alpha >= b.second.alpha)
        }
    }

    @Test
    fun bodyKeepsMoreImageDetailWhileStrongProtectionStaysLocal() {
        assertTrue(resolveWallpaperBodyTintAlpha(0.5f) < 0.5f)
        assertTrue(resolveWallpaperBodyTintAlpha(1f) <= 0.28f)
        assertEquals(0f, resolveWallpaperBodyTintAlpha(0f))
    }

    @Test
    fun darkThemeAdaptsDimmingForBrightWallpapersWhilePreservingDarkOnes() {
        val darkProfile = WallpaperReadabilityProfile(
            List(5) { WallpaperLuminanceBand(low = 0.03f, mean = 0.08f, high = 0.16f) }
        )
        val brightProfile = WallpaperReadabilityProfile(
            listOf(
                WallpaperLuminanceBand(low = 0.25f, mean = 0.48f, high = 0.85f),
                WallpaperLuminanceBand(low = 0.35f, mean = 0.62f, high = 0.94f),
                WallpaperLuminanceBand(low = 0.20f, mean = 0.52f, high = 0.88f),
                WallpaperLuminanceBand(low = 0.10f, mean = 0.28f, high = 0.50f),
                WallpaperLuminanceBand(low = 0.06f, mean = 0.18f, high = 0.34f),
            )
        )
        val darkSpec = resolveWallpaperBackdropOverlaySpec(
            readability = darkProfile,
            isDarkTheme = true,
            baseBackgroundAlpha = 0.34f,
            scrimAlpha = 0.24f,
            bottomScrimAlpha = 0.34f,
            baseColor = Color(0xFF141416),
            foregroundColor = Color.White,
            blurred = true,
        )
        val brightSpec = resolveWallpaperBackdropOverlaySpec(
            readability = brightProfile,
            isDarkTheme = true,
            baseBackgroundAlpha = 0.34f,
            scrimAlpha = 0.24f,
            bottomScrimAlpha = 0.34f,
            baseColor = Color(0xFF141416),
            foregroundColor = Color.White,
            blurred = true,
        )
        // Bright daytime wallpaper in dark mode gets noticeably stronger attenuation and top protection.
        assertTrue(brightSpec.bodyAlpha > darkSpec.bodyAlpha + 0.08f)
        assertTrue(brightSpec.scrimAlpha > darkSpec.scrimAlpha + 0.10f)
        assertTrue(brightSpec.topScrimAlpha > darkSpec.topScrimAlpha + 0.10f)
        // Dark wallpaper stays vibrant without heavy crushing.
        assertTrue(darkSpec.bodyAlpha <= 0.20f)
        assertTrue(darkSpec.scrimAlpha <= 0.12f)
        assertTrue(darkSpec.topScrimAlpha in 0.14f..0.22f)
    }

    @Test
    fun lightThemeOverlaySpecKeepsExistingBehaviorWithoutExtraTopScrim() {
        val brightProfile = WallpaperReadabilityProfile(
            List(5) { WallpaperLuminanceBand(low = 0.4f, mean = 0.65f, high = 0.92f) }
        )
        val spec = resolveWallpaperBackdropOverlaySpec(
            readability = brightProfile,
            isDarkTheme = false,
            baseBackgroundAlpha = 0.22f,
            scrimAlpha = 0.06f,
            bottomScrimAlpha = 0.18f,
            baseColor = Color.White,
            foregroundColor = Color.Black,
            blurred = true,
        )
        assertEquals(resolveWallpaperBodyTintAlpha(0.22f), spec.bodyAlpha)
        assertEquals(0.06f * 0.35f, spec.scrimAlpha)
        assertEquals(0f, spec.topScrimAlpha)
    }
}
