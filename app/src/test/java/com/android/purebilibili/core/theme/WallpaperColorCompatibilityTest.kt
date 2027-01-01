package com.android.purebilibili.core.theme

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WallpaperColorCompatibilityTest {
    @Test
    fun `red wallpaper and blue system palette use compatibility only for primary home wallpaper palette`() {
        val red = 0xFFF04444.toInt()
        val blue = 0xFF6476A5.toInt()
        assertTrue(shouldUseWallpaperColorFallback(red, blue, "home_wallpaper", 0))
        assertFalse(shouldUseWallpaperColorFallback(red, blue, "preset", 0))
        assertFalse(shouldUseWallpaperColorFallback(red, blue, null, 0))
        assertFalse(shouldUseWallpaperColorFallback(red, blue, "lock_wallpaper", 0))
    }

    @Test
    fun `non primary home wallpaper index keeps teal system palette instead of pink primary`() {
        val pink = 0xFFF85973.toInt()
        val teal = 0xFF4D807B.toInt()
        assertTrue(shouldUseWallpaperColorFallback(pink, teal, "home_wallpaper", 0))
        assertFalse(shouldUseWallpaperColorFallback(pink, teal, "home_wallpaper", 1))
    }

    @Test
    fun `unknown missing or negative color index keeps system palette`() {
        val red = 0xFFF04444.toInt()
        val blue = 0xFF6476A5.toInt()
        assertFalse(shouldUseWallpaperColorFallback(red, blue, "home_wallpaper", 2))
        assertFalse(shouldUseWallpaperColorFallback(red, blue, "home_wallpaper", null))
        assertFalse(shouldUseWallpaperColorFallback(red, blue, "home_wallpaper", -1))
    }

    @Test
    fun `related hues and neutral wallpapers preserve system palette`() {
        assertFalse(shouldUseWallpaperColorFallback(0xFFFF4444.toInt(), 0xFF995555.toInt(), "home_wallpaper", 0))
        assertFalse(shouldUseWallpaperColorFallback(0xFF888888.toInt(), 0xFF6476A5.toInt(), "home_wallpaper", 0))
        assertFalse(shouldUseWallpaperColorFallback(0xFFFF4444.toInt(), 0xFF888888.toInt(), "home_wallpaper", 0))
    }

    @Test
    fun `manual seed expires on wallpaper change and cannot bind to unknown wallpaper`() {
        assertTrue(isManualWallpaperSeedCurrent(4, 4))
        assertFalse(isManualWallpaperSeedCurrent(5, 4))
        assertFalse(isManualWallpaperSeedCurrent(-1, -1))
        assertFalse(isManualWallpaperSeedCurrent(4, null))
    }
}
