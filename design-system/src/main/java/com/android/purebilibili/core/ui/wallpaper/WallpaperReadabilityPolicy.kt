package com.android.purebilibili.core.ui.wallpaper

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Luminance quantiles come from visible pixels, independently of the decorative palette. */
@Immutable
data class WallpaperLuminanceBand(val low: Float, val mean: Float, val high: Float)

@Immutable
data class WallpaperReadabilityProfile(val bands: List<WallpaperLuminanceBand>) {
    val top: WallpaperLuminanceBand? get() = bands.firstOrNull()
    val bottom: WallpaperLuminanceBand? get() = bands.lastOrNull()
}

/** Find a local protective fill for the current text color, rather than dimming the full image. */
fun resolveWallpaperProtectionAlpha(
    band: WallpaperLuminanceBand,
    surfaceColor: Color,
    foregroundColor: Color,
    blurred: Boolean,
): Float {
    val foreground = foregroundColor.luminance()
    val worst = (if (foreground < 0.5f) band.low else band.high)
        .takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0.5f
    val gray = if (worst <= 0.0031308f) worst * 12.92f
        else 1.055f * worst.pow(1f / 2.4f) - 0.055f
    val background = Color(gray, gray, gray)
    fun contrast(alpha: Float): Float {
        val painted = surfaceColor.copy(alpha = alpha).compositeOver(background).luminance()
        return (max(foreground, painted) + 0.05f) / (min(foreground, painted) + 0.05f)
    }
    val minimum = if (blurred) 0.08f else 0.16f
    if (contrast(minimum) >= 4.5f) return minimum
    var low = minimum
    var high = 0.90f
    repeat(12) {
        val midpoint = (low + high) / 2f
        if (contrast(midpoint) >= 4.5f) high = midpoint else low = midpoint
    }
    return high
}

fun resolveWallpaperBodyTintAlpha(originalAlpha: Float): Float =
    ((originalAlpha.takeIf(Float::isFinite) ?: 0.28f) * 0.55f).coerceIn(0f, 0.28f)

@Immutable
data class WallpaperBackdropOverlaySpec(
    val bodyAlpha: Float,
    val scrimAlpha: Float,
    val topScrimAlpha: Float,
    val bottomScrimAlpha: Float,
)

/**
 * Resolve full-canvas tint/scrim and local top/bottom protective gradients.
 *
 * Dark theme scales dimming with the sampled wallpaper luminance so dark wallpapers stay
 * vibrant while bright daytime wallpapers are brought into a comfortable dark-mode range,
 * paired with a soft top gradient matching the bottom dock protection.
 */
fun resolveWallpaperBackdropOverlaySpec(
    readability: WallpaperReadabilityProfile?,
    isDarkTheme: Boolean,
    baseBackgroundAlpha: Float,
    scrimAlpha: Float,
    bottomScrimAlpha: Float,
    baseColor: Color,
    foregroundColor: Color,
    blurred: Boolean,
): WallpaperBackdropOverlaySpec {
    val safeBase = (baseBackgroundAlpha.takeIf(Float::isFinite) ?: 0.28f).coerceIn(0f, 1f)
    val safeScrim = (scrimAlpha.takeIf(Float::isFinite) ?: 0.16f).coerceIn(0f, 1f)
    val safeBottom = (bottomScrimAlpha.takeIf(Float::isFinite) ?: 0.24f).coerceIn(0f, 1f)

    if (!isDarkTheme) {
        val resolvedBody = if (readability != null) resolveWallpaperBodyTintAlpha(safeBase) else safeBase
        val resolvedScrim = if (readability != null) safeScrim * 0.35f else safeScrim
        val resolvedBottom = readability?.bottom?.let {
            resolveWallpaperProtectionAlpha(it, baseColor, foregroundColor, blurred)
        } ?: safeBottom
        return WallpaperBackdropOverlaySpec(
            bodyAlpha = resolvedBody,
            scrimAlpha = resolvedScrim,
            topScrimAlpha = 0f,
            bottomScrimAlpha = resolvedBottom,
        )
    }

    val bands = readability?.bands.orEmpty()
    if (bands.isEmpty()) {
        return WallpaperBackdropOverlaySpec(
            bodyAlpha = safeBase,
            scrimAlpha = safeScrim,
            topScrimAlpha = (safeBottom * 0.65f).coerceIn(0f, 0.30f),
            bottomScrimAlpha = safeBottom,
        )
    }

    val meanLuminance = bands
        .map { it.mean.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0.5f }
        .average()
        .toFloat()
    val peakLuminance = bands
        .maxOf { it.high.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0.5f }
    val brightnessIndex = (meanLuminance * 0.65f + peakLuminance * 0.35f).coerceIn(0f, 1f)
    val brightFactor = ((brightnessIndex - 0.18f) / 0.62f).coerceIn(0f, 1f)

    val darkBodyLow = resolveWallpaperBodyTintAlpha(safeBase)
    val darkBodyHigh = max(safeBase, 0.36f).coerceAtMost(0.56f)
    val resolvedBody = darkBodyLow + (darkBodyHigh - darkBodyLow) * brightFactor

    val darkScrimLow = safeScrim * 0.45f
    val darkScrimHigh = max(safeScrim, 0.34f).coerceAtMost(0.42f)
    val resolvedScrim = darkScrimLow + (darkScrimHigh - darkScrimLow) * brightFactor

    val topBand = readability?.top
    val resolvedTop = if (topBand != null) {
        val topProtection = resolveWallpaperProtectionAlpha(topBand, baseColor, foregroundColor, blurred)
        (topProtection * 0.78f).coerceIn(0.14f, 0.54f)
    } else {
        (safeBottom * 0.65f).coerceIn(0f, 0.30f)
    }
    val resolvedBottom = readability?.bottom?.let {
        resolveWallpaperProtectionAlpha(it, baseColor, foregroundColor, blurred)
    } ?: safeBottom

    return WallpaperBackdropOverlaySpec(
        bodyAlpha = resolvedBody.coerceIn(0f, 1f),
        scrimAlpha = resolvedScrim.coerceIn(0f, 1f),
        topScrimAlpha = resolvedTop.coerceIn(0f, 1f),
        bottomScrimAlpha = resolvedBottom.coerceIn(0f, 1f),
    )
}
