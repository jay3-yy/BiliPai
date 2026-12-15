package com.android.purebilibili.feature.dynamic

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.globalWallpaperAwareBackground
import com.android.purebilibili.core.ui.resolveGlobalWallpaperProtectiveColor
import com.android.purebilibili.core.ui.wallpaper.WallpaperLuminanceBand
import com.android.purebilibili.core.ui.wallpaper.WallpaperReadabilityProfile
import com.android.purebilibili.core.ui.wallpaper.resolveWallpaperProtectionAlpha
import com.android.purebilibili.feature.home.LocalRootOwnsMovingWallpaper
import com.android.purebilibili.feature.home.components.cards.LocalWallpaperPalette

@Composable
internal fun Modifier.dynamicPageBackground(): Modifier =
    if (LocalRootOwnsMovingWallpaper.current) background(AppSurfaceTokens.background().copy(alpha = 0.24f))
    else globalWallpaperAwareBackground()

// 视频壁纸已由页面底层保护，列表不再叠加第二层遮罩。静态底图仍参与顶栏采样。
@Composable
internal fun Modifier.dynamicFeedBackground(): Modifier =
    if (LocalRootOwnsMovingWallpaper.current) this
    else globalWallpaperAwareBackground(AppSurfaceTokens.background())

@Composable
internal fun rememberDynamicWallpaperColor(sidebar: Boolean = false): Color? {
    if (!LocalGlobalWallpaperBackdropVisible.current) return null
    val profile = LocalWallpaperPalette.current?.readability
    val surface = if (sidebar) AppSurfaceTokens.surface() else AppSurfaceTokens.chromeBackground()
    val text = AppContentColors.primaryText()
    val glass = LocalAppThemeConfig.current.liquidGlassEnabled
    return remember(profile, surface, text, glass, sidebar) {
        resolveDynamicWallpaperColor(surface, text, profile, glass, sidebar)
    }
}

// 列表共享整张壁纸的亮度范围，滚动时不对每张卡片重新采样。
internal fun resolveDynamicWallpaperColor(
    surface: Color,
    text: Color,
    profile: WallpaperReadabilityProfile?,
    glass: Boolean,
    sidebar: Boolean = false,
): Color {
    val bands = profile?.bands.orEmpty()
    val range = WallpaperLuminanceBand(
        low = bands.minOfOrNull { it.low } ?: 0f,
        high = bands.maxOfOrNull { it.high } ?: 1f,
        mean = 0.5f,
    )
    val minimum = when {
        sidebar -> resolveGlobalWallpaperProtectiveColor(surface, lightAlpha = 0.36f, darkAlpha = 0.30f)
        glass -> resolveGlobalWallpaperProtectiveColor(surface, lightAlpha = 0.55f, darkAlpha = 0.48f)
        else -> resolveGlobalWallpaperProtectiveColor(surface, lightAlpha = 0.64f, darkAlpha = 0.60f)
    }
    val protection = resolveWallpaperProtectionAlpha(range, surface, text, blurred = false)
    return surface.copy(alpha = maxOf(minimum.alpha, protection))
}
