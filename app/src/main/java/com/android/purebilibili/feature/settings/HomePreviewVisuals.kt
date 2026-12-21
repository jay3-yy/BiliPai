package com.android.purebilibili.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import coil3.size.Scale
import com.android.purebilibili.R
import com.android.purebilibili.core.store.DataSaverState
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.home.HomeWallpaperSelection
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.wallpaper.WallpaperMedia
import com.android.purebilibili.core.ui.wallpaper.WallpaperMediaLoadState
import com.android.purebilibili.core.ui.wallpaper.WallpaperTransform
import com.android.purebilibili.core.util.WindowSizeClass
import com.android.purebilibili.feature.home.HomeHeroCarouselLayout
import com.android.purebilibili.feature.home.HomeWallpaperBackdropAppearance
import com.android.purebilibili.feature.home.components.cards.WallpaperPalette
import com.android.purebilibili.feature.home.components.cards.WallpaperPaletteRequest
import com.android.purebilibili.feature.home.components.cards.WallpaperPaletteStore
import com.android.purebilibili.feature.home.components.cards.resolveVideoCardAmbientDrawSpec
import com.android.purebilibili.feature.home.resolveHomeWallpaperBackdropAppearance

internal data class PreviewWallpaper(
    val uri: String,
    val selection: HomeWallpaperSelection,
    val static: Boolean,
)

internal data class PreviewVisuals(
    val wallpaper: PreviewWallpaper,
    val transform: WallpaperTransform,
    val appearance: HomeWallpaperBackdropAppearance,
    val palette: WallpaperPalette?,
    val saver: Boolean,
    val loadAllowed: Boolean,
)

@Composable
internal fun rememberPreviewVisuals(
    settings: HomeSettings,
    window: WindowSizeClass,
    wallpaper: PreviewWallpaper,
): PreviewVisuals {
    val context = LocalContext.current
    val saver by remember(context) { DataSaverState.get(context).active }
    val lowBudget = LocalAppLowBlurBudgetForced.current.value
    val isDark = isAppInDarkTheme()
    val appearance = resolveHomeWallpaperBackdropAppearance(
        hasWallpaper = wallpaper.uri.isNotBlank(),
        effectMode = settings.homeWallpaperEffectMode,
        isDarkTheme = isDark,
        isDataSaverActive = saver,
        globalWallpaper = settings.homeWallpaperEffectScope.usesRootWallpaper,
        customBlurRadiusDp = settings.homeWallpaperCustomBlurDp,
        customDimPercent = settings.homeWallpaperDimPercent,
    )
    val transform = wallpaper.selection.activeTransform(isDarkTheme = isDark, isTablet = window.isTablet)
    val loadAllowed = wallpaper.static && appearance.visible && LocalPageImageLoadingAllowed.current &&
        (appearance.blurRadiusDp <= 0f || android.os.Build.VERSION.SDK_INT >= 31)
    val sample = loadAllowed && !saver && !lowBudget &&
        (settings.homeCardDynamicTintEnabled || settings.homeCardFixedBlurEnabled || settings.homeCardFrostedGlassEnabled)
    val request = if (sample) WallpaperPaletteRequest(
        wallpaper.uri, IntSize(window.widthDp.value.toInt(), window.heightDp.value.toInt()),
        transform, AppSurfaceTokens.background(), includeBlurredViewport = true,
    ) else null
    val palette = key(request) {
        produceState<WallpaperPalette?>(null) {
            if (request != null) value = WallpaperPaletteStore.loadWallpaperPalette(context, request)
        }.value
    }
    return PreviewVisuals(wallpaper, transform, appearance, palette, saver, loadAllowed)
}

@Composable
internal fun BoxScope.SampleWallpaper(visuals: PreviewVisuals, enlarged: Boolean, onFailure: (Boolean) -> Unit) {
    val appearance = visuals.appearance
    if (!visuals.loadAllowed) return
    val context = LocalContext.current
    val uri = visuals.wallpaper.uri
    val model = remember(context, uri, enlarged) {
        val edge = if (enlarged) 960 else 480
        ImageRequest.Builder(context).data(uri).size(edge, edge).scale(Scale.FIT).build()
    }
    val radius = appearance.blurRadiusDp
    WallpaperMedia(
        uri = uri,
        imageModel = model,
        playbackEnabled = false,
        transformProvider = { visuals.transform },
        onLoadState = { onFailure(it == WallpaperMediaLoadState.ERROR) },
        modifier = Modifier.matchParentSize().then(if (radius > 0f) Modifier.blur(radius.dp) else Modifier),
    )
    Box(Modifier.matchParentSize().background(AppSurfaceTokens.background().copy(alpha = appearance.baseBackgroundAlpha))
        .background(Color.Black.copy(alpha = appearance.scrimAlpha)))
}

@Composable
internal fun SampleInfoPlate(
    settings: HomeSettings,
    visuals: PreviewVisuals,
    index: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fixed = settings.homeCardFixedBlurEnabled
    val tint = settings.homeCardDynamicTintEnabled && !fixed
    val frost = settings.homeCardFrostedGlassEnabled || fixed
    val base = AppSurfaceTokens.cardContainer()
    val cover = if (index % 2 == 0) AppSurfaceTokens.primary() else MaterialTheme.colorScheme.tertiary
    val dark = isAppInDarkTheme()
    val spec = remember(visuals.palette, visuals.loadAllowed, visuals.saver, base, cover, dark, frost, tint) {
        resolveVideoCardAmbientDrawSpec(
            wallpaperPalette = visuals.palette,
            yFraction = 0.65f,
            coverTint = cover.takeIf { tint },
            wallpaperTintEnabled = visuals.loadAllowed,
            isDarkTheme = dark,
            defaultContainerColor = base,
            defaultBorderColor = Color.Transparent,
            isDataSaverActive = visuals.saver,
            frostedGlassEnabled = frost,
            dynamicTintEnabled = tint,
        )
    }
    Box(Modifier.fillMaxWidth().clip(AppShapes.container(ContainerLevel.Field))) {
        val sample = visuals.palette?.blurredViewport
        if (sample != null && (tint || frost)) {
            Image(sample.image, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        } else if (!visuals.loadAllowed && (fixed || tint)) {
            val ridge = MaterialTheme.colorScheme.tertiary
            // 用插画的两端色近似封面柔化，避免每张缩略卡片各建一个模糊图层。
            Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(cover, ridge))))
        }
        val color = when {
            fixed -> base.copy(alpha = 0.74f)
            !tint && (!frost || sample == null) -> base
            !tint -> base.copy(alpha = 0.64f)
            !visuals.loadAllowed -> androidx.compose.ui.graphics.lerp(base, spec.containerColor, 0.25f)
            else -> spec.containerColor
        }
        Column(
            Modifier.fillMaxWidth().background(color).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}

@Composable
internal fun PreviewHero(hero: HomeHeroCarouselLayout, page: Int) {
    val highlight = AppSurfaceTokens.primary()
    val ridge = MaterialTheme.colorScheme.tertiary
    Box(
        Modifier.size(hero.widthDp.dp, hero.heightDp.dp).clip(AppShapes.container(ContainerLevel.Card))
            .background(AppSurfaceTokens.primaryContainer()),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawThemePreviewCoverArt(Rect(Offset.Zero, size), page, highlight, ridge)
        }
        AppText(
            text = stringResource(if (page == 0) R.string.w16b_prev_video_1 else R.string.w16b_prev_video_2),
            color = AppSurfaceTokens.onPrimaryContainer(),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                .background(AppSurfaceTokens.primaryContainer().copy(alpha = 0.9f), AppShapes.container(ContainerLevel.Field))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
