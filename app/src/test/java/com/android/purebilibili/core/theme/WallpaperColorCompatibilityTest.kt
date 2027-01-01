package com.android.purebilibili.core.theme

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WallpaperColorCompatibilityTest {
    @Test
    fun `red wallpaper and blue system palette use compatibility only for primary home wallpaper palette`() {
        val red = 0xFFF04444.toInt()
        val blue = 0xFF6476A5.toInt()
        assertTrue(shouldUseWallpaperColorFallback(red, blue, "home_wallpaper", "0"))
        assertFalse(shouldUseWallpaperColorFallback(red, blue, "preset", "0"))
        assertFalse(shouldUseWallpaperColorFallback(red, blue, null, "0"))
        assertFalse(shouldUseWallpaperColorFallback(red, blue, "lock_wallpaper", "0"))
    }

    @Test
    fun `related hues and neutral wallpapers preserve system palette`() {
        assertFalse(shouldUseWallpaperColorFallback(0xFFFF4444.toInt(), 0xFF995555.toInt(), "home_wallpaper", "0"))
        assertFalse(shouldUseWallpaperColorFallback(0xFF888888.toInt(), 0xFF6476A5.toInt(), "home_wallpaper", "0"))
        assertFalse(shouldUseWallpaperColorFallback(0xFFFF4444.toInt(), 0xFF888888.toInt(), "home_wallpaper", "0"))
    }

    @Test
    fun `manual seed expires on wallpaper change and cannot bind to unknown wallpaper`() {
        assertTrue(isManualWallpaperSeedCurrent(4, 4))
        assertFalse(isManualWallpaperSeedCurrent(5, 4))
        assertFalse(isManualWallpaperSeedCurrent(-1, -1))
        assertFalse(isManualWallpaperSeedCurrent(4, null))
    }

    @Test
    fun `non-default system color_index preserves system wallpaper palette`() {
        val pinkPrimary = 0xFFF85973.toInt()
        val cyanSystemAccent = 0xFF4D807B.toInt()
        assertFalse(
            shouldUseWallpaperColorFallback(
                wallpaperArgb = pinkPrimary,
                systemArgb = cyanSystemAccent,
                colorSource = "home_wallpaper",
                colorIndex = "1",
            )
        )
        assertTrue(
            shouldUseWallpaperColorFallback(
                wallpaperArgb = pinkPrimary,
                systemArgb = cyanSystemAccent,
                colorSource = "home_wallpaper",
                colorIndex = "0",
            )
        )
    }

    @Test
    fun `unknown missing blank invalid or negative color_index keeps system palette`() {
        val red = 0xFFF04444.toInt()
        val blue = 0xFF6476A5.toInt()
        assertFalse(shouldUseWallpaperColorFallback(red, blue, "home_wallpaper", "2"))
        assertFalse(shouldUseWallpaperColorFallback(red, blue, "home_wallpaper", null))
        assertFalse(shouldUseWallpaperColorFallback(red, blue, "home_wallpaper", ""))
        assertFalse(shouldUseWallpaperColorFallback(red, blue, "home_wallpaper", "invalid"))
        assertFalse(shouldUseWallpaperColorFallback(red, blue, "home_wallpaper", "-1"))
    }

    @Test
    fun `matching secondary wallpaper candidate preserves system palette`() {
        val pinkPrimary = 0xFFF85973.toInt()
        val cyanSecondary = 0xFF36D8D8.toInt()
        val cyanSystemAccent = 0xFF4D807B.toInt()
        assertFalse(
            shouldUseWallpaperColorFallback(
                wallpaperArgb = pinkPrimary,
                systemArgb = cyanSystemAccent,
                colorSource = "home_wallpaper",
                colorIndex = "0",
                wallpaperCandidatesArgb = listOf(pinkPrimary, cyanSecondary),
            )
        )
    }
}
