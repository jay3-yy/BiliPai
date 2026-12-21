package com.android.purebilibili.core.store.home

import com.android.purebilibili.core.ui.wallpaper.WallpaperTransform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeWallpaperSelectionTest {
    private val lightMobile = WallpaperTransform(scale = 1.2f, offsetX = 10f, offsetY = 20f)
    private val lightTablet = WallpaperTransform(scale = 1.4f, offsetX = 30f, offsetY = 40f)
    private val darkMobile = WallpaperTransform(scale = 1.8f, offsetX = -15f, offsetY = -25f)
    private val darkTablet = WallpaperTransform(scale = 2.0f, offsetX = -35f, offsetY = -45f)

    @Test
    fun `dark theme falls back to default wallpaper and transform when unset`() {
        val selection = HomeWallpaperSelection(
            uri = "file:///light.jpg",
            mobileTransform = lightMobile,
            tabletTransform = lightTablet,
        )

        assertFalse(selection.hasDarkWallpaper)
        assertEquals("file:///light.jpg", selection.activeUri(isDarkTheme = false))
        assertEquals("file:///light.jpg", selection.activeUri(isDarkTheme = true))
        assertEquals(lightMobile, selection.activeTransform(isDarkTheme = true, isTablet = false))
        assertEquals(lightTablet, selection.activeTransform(isDarkTheme = true, isTablet = true))
        assertEquals(selection, selection.resolveForTheme(isDarkTheme = true))
    }

    @Test
    fun `dark theme switches uri and both device transforms when dark wallpaper is set`() {
        val selection = HomeWallpaperSelection(
            uri = "file:///light.jpg",
            mobileTransform = lightMobile,
            tabletTransform = lightTablet,
            darkUri = "file:///dark.jpg",
            darkMobileTransform = darkMobile,
            darkTabletTransform = darkTablet,
        )

        assertTrue(selection.hasDarkWallpaper)
        assertEquals("file:///light.jpg", selection.activeUri(isDarkTheme = false))
        assertEquals("file:///dark.jpg", selection.activeUri(isDarkTheme = true))
        assertEquals(lightMobile, selection.activeTransform(isDarkTheme = false, isTablet = false))
        assertEquals(lightTablet, selection.activeTransform(isDarkTheme = false, isTablet = true))
        assertEquals(darkMobile, selection.activeTransform(isDarkTheme = true, isTablet = false))
        assertEquals(darkTablet, selection.activeTransform(isDarkTheme = true, isTablet = true))

        val resolvedDark = selection.resolveForTheme(isDarkTheme = true)
        assertEquals("file:///dark.jpg", resolvedDark.uri)
        assertEquals(darkMobile, resolvedDark.mobileTransform)
        assertEquals(darkTablet, resolvedDark.tabletTransform)
        assertEquals("file:///dark.jpg", resolvedDark.darkUri)
    }
}
