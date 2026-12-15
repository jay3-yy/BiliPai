package com.android.purebilibili.feature.dynamic

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.android.purebilibili.core.theme.ACCESSIBLE_TEXT_MIN_CONTRAST
import com.android.purebilibili.core.theme.calculateContrastRatio
import com.android.purebilibili.core.ui.wallpaper.WallpaperLuminanceBand
import com.android.purebilibili.core.ui.wallpaper.WallpaperReadabilityProfile
import kotlin.test.Test
import kotlin.test.assertTrue

class DynamicWallpaperPolicyTest {
    private val dark = WallpaperLuminanceBand(0f, 0.04f, 0.1f)
    private val bright = WallpaperLuminanceBand(0.9f, 0.96f, 1f)

    @Test
    fun mixedAndUnknownWallpapersKeepTextReadableInBothThemes() {
        val mixed = WallpaperReadabilityProfile(listOf(dark, bright))
        for (profile in listOf(mixed, null)) {
            for ((text, surface) in listOf(Color.White to Color.Black, Color.Black to Color.White)) {
                for (glass in listOf(true, false)) {
                    for (sidebar in listOf(false, true)) {
                        val fill = resolveDynamicWallpaperColor(surface, text, profile, glass, sidebar)
                        val contrast = calculateContrastRatio(text, fill.compositeOver(text))
                        assertTrue(contrast >= ACCESSIBLE_TEXT_MIN_CONTRAST, "contrast=$contrast")
                        assertTrue(fill.alpha < 1f)
                    }
                }
            }
        }
    }

    @Test
    fun darkGlassRevealsMoreOfDarkWallpaperButProtectsBrightAreas() {
        fun fill(vararg bands: WallpaperLuminanceBand) = resolveDynamicWallpaperColor(
            Color.Black, Color.White, WallpaperReadabilityProfile(bands.toList()), glass = true,
        )
        assertTrue(fill(dark).alpha < fill(dark, bright).alpha)
    }
}
