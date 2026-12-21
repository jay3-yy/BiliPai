package com.android.purebilibili.core.store.home

import com.android.purebilibili.core.ui.wallpaper.WallpaperTransform

/** URI and device transforms for default (light) and optional dark-theme wallpapers. */
data class HomeWallpaperSelection(
    val uri: String = "",
    val mobileTransform: WallpaperTransform = WallpaperTransform(),
    val tabletTransform: WallpaperTransform = WallpaperTransform(),
    val darkUri: String = "",
    val darkMobileTransform: WallpaperTransform = WallpaperTransform(),
    val darkTabletTransform: WallpaperTransform = WallpaperTransform(),
) {
    val hasDarkWallpaper: Boolean
        get() = darkUri.isNotBlank()

    fun activeUri(isDarkTheme: Boolean): String =
        if (isDarkTheme && darkUri.isNotBlank()) darkUri else uri

    fun activeTransform(isDarkTheme: Boolean, isTablet: Boolean): WallpaperTransform =
        if (isDarkTheme && darkUri.isNotBlank()) {
            if (isTablet) darkTabletTransform else darkMobileTransform
        } else {
            if (isTablet) tabletTransform else mobileTransform
        }

    fun resolveForTheme(isDarkTheme: Boolean): HomeWallpaperSelection =
        if (isDarkTheme && darkUri.isNotBlank()) {
            copy(
                uri = darkUri,
                mobileTransform = darkMobileTransform,
                tabletTransform = darkTabletTransform,
            )
        } else {
            this
        }
}
