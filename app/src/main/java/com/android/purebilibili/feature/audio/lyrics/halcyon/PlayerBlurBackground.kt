package com.android.purebilibili.feature.audio.lyrics.halcyon

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val BEAUTIFUL_LYRICS_NEUTRAL_FALLBACK_SHARE = 0.90f
private const val BEAUTIFUL_LYRICS_NEUTRAL_MAX_CHANNEL_SPREAD = 32
private const val BEAUTIFUL_LYRICS_BLUR_DOWNSCALE = 6f

/** Halcyon `PlayerBlurBackground`: cover blur + palette gradient washes. */
@Composable
internal fun PlayerBlurBackground(
    palette: PlayerPalette,
    coverBitmap: Bitmap?,
    animate: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isLight = palette.isLight
    val scrim = if (isLight) Color.White else Color.Black
    Box(modifier = modifier.background(palette.middle)) {
        if (coverBitmap != null) {
            val coverImage = remember(coverBitmap) { coverBitmap.asImageBitmap() }
            val lowBlurBudget = com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
            androidx.compose.foundation.Image(
                bitmap = coverImage,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 2.90f
                        scaleY = 2.90f
                        alpha = 0.78f
                    }
                    .then(if (lowBlurBudget) Modifier else Modifier.blur(48.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            palette.accent.copy(alpha = if (isLight) 0.18f else 0.28f),
                            palette.top.copy(alpha = if (isLight) 0.34f else 0.42f),
                            scrim.copy(alpha = 0.34f),
                        ),
                        start = Offset.Zero,
                        end = Offset.Infinite,
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.06f),
                            Color.Transparent,
                            scrim.copy(alpha = 0.32f),
                        ),
                    ),
                ),
        )
    }
}

/** Halcyon `FluidLyricBackground` (18s drift + optional playback pulse). */
@Composable
internal fun FluidLyricBackground(
    palette: PlayerPalette,
    positionMs: Long,
    isPlaying: Boolean,
    animate: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val animationGate = if (animate) {
        com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    } else null
    val animateActive = animate && LocalPlayerSurfaceActive.current && animationGate?.active == true
    val driftState = if (animateActive) {
        rememberInfiniteTransition(label = "fluid_lyric_background").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "fluid_lyric_background_drift",
        )
    } else {
        null
    }
    val pulse = if (animateActive && isPlaying) {
        0.5f + 0.5f * sin(positionMs / 900.0).toFloat()
    } else {
        0.28f
    }
    val currentPulseState = rememberUpdatedState(pulse)

    Spacer(
        modifier = modifier
            .background(palette.middle)
            .then(animationGate?.modifier ?: Modifier)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val minDim = minOf(w, h).coerceAtLeast(1f)
                val r0 = minDim * 0.34f
                val r1 = minDim * 0.395f
                val r2 = minDim * 0.45f
                val r3 = minDim * 0.505f
                val baseGradient = Brush.verticalGradient(
                    colors = listOf(
                        palette.top.copy(alpha = 0.98f),
                        palette.middle.copy(alpha = 0.98f),
                        palette.bottom.copy(alpha = 1f),
                    ),
                )
                val blob0 = Brush.radialGradient(
                    colors = listOf(palette.accent, Color.Transparent),
                    center = Offset.Zero,
                    radius = r0,
                )
                val blob1 = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset.Zero,
                    radius = r1,
                )
                val blob2 = Brush.radialGradient(
                    colors = listOf(palette.top.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset.Zero,
                    radius = r2,
                )
                val blob3 = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset.Zero,
                    radius = r3,
                )
                val vignetteGradient = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.10f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.42f),
                    ),
                )
                onDrawBehind {
                    val drift = driftState?.value ?: 0.36f
                    val t = drift * Math.PI.toFloat() * 2f
                    drawRect(brush = baseGradient)
                    translate(
                        left = (0.18f + 0.04f * sin(t)) * w,
                        top = (0.24f + 0.08f * cos(t * 0.7f)) * h,
                    ) {
                        drawCircle(
                            brush = blob0,
                            radius = r0,
                            center = Offset.Zero,
                            alpha = (0.22f + currentPulseState.value * 0.05f).coerceIn(0f, 1f),
                        )
                    }
                    translate(
                        left = (0.82f + 0.05f * cos(t * 0.8f)) * w,
                        top = (0.20f + 0.06f * sin(t)) * h,
                    ) {
                        drawCircle(brush = blob1, radius = r1, center = Offset.Zero)
                    }
                    translate(
                        left = (0.48f + 0.08f * sin(t * 0.55f)) * w,
                        top = (0.62f + 0.05f * cos(t * 0.9f)) * h,
                    ) {
                        drawCircle(brush = blob2, radius = r2, center = Offset.Zero)
                    }
                    translate(
                        left = (0.72f + 0.06f * sin(t * 0.95f)) * w,
                        top = (0.86f + 0.04f * cos(t * 0.6f)) * h,
                    ) {
                        drawCircle(brush = blob3, radius = r3, center = Offset.Zero)
                    }
                    drawRect(brush = vignetteGradient)
                }
            }
    )
}

/** Halcyon `BeautifulLyricsDynamicBackground` (sampled cover colors + drifting blobs). */
@Composable
internal fun BeautifulLyricsDynamicBackground(
    palette: PlayerPalette,
    coverBitmap: Bitmap? = null,
    positionMs: Long,
    isPlaying: Boolean,
    animate: Boolean = true,
    modifier: Modifier = Modifier,
    speed: Int = 25,
    blurPx: Int = 32,
    brightness: Int = 70,
) {
    val durationMs = (960_000 / speed.coerceIn(5, 60)).coerceIn(16_000, 192_000)
    val animationGate = if (animate) {
        com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    } else null
    val animateActive = animate && LocalPlayerSurfaceActive.current && animationGate?.active == true
    val activeDriftState = rememberSharedFlowProgressState(
        durationMillis = durationMs,
        animate = animateActive,
    )
    val pulse = if (animateActive && isPlaying) {
        0.5f + 0.5f * sin(positionMs / 760.0).toFloat()
    } else {
        0.36f
    }
    val currentPulseState = rememberUpdatedState(pulse)
    val brightnessAlpha = (brightness.coerceIn(30, 120) / 100f).coerceIn(0.3f, 1.2f)
    val fallbackColors = remember(palette) {
        beautifulLyricsSampleColors(null, palette)
    }
    val sampledColors by produceState(
        initialValue = fallbackColors,
        key1 = coverBitmap,
        key2 = palette,
    ) {
        value = if (coverBitmap == null || coverBitmap.isRecycled) {
            fallbackColors
        } else {
            withContext(Dispatchers.Default) {
                runCatching {
                    if (coverBitmap.isRecycled) fallbackColors
                    else beautifulLyricsSampleColors(coverBitmap, palette)
                }.getOrDefault(fallbackColors)
            }
        }
    }
    val lowBlurBudget = com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    val effectiveBlurDp = if (lowBlurBudget) 0.dp else blurPx.coerceIn(0, 80).dp
    val useDownscaledBlur = effectiveBlurDp > 0.dp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val offscreenLayer = rememberGraphicsLayer()
    DisposableEffect(offscreenLayer) {
        onDispose {
            if (!offscreenLayer.isReleased) {
                offscreenLayer.renderEffect = null
                offscreenLayer.record(Density(1f), LayoutDirection.Ltr, IntSize(1, 1)) {}
            }
        }
    }

    Spacer(
        modifier = modifier
            .background(palette.middle)
            .then(animationGate?.modifier ?: Modifier)
            .graphicsLayer {
                scaleX = 1.08f
                scaleY = 1.08f
            }
            .drawWithCache {
                val fullW = size.width
                val fullH = size.height
                val targetW = if (useDownscaledBlur) {
                    ceil(fullW / BEAUTIFUL_LYRICS_BLUR_DOWNSCALE).coerceAtLeast(1f)
                } else {
                    fullW
                }
                val targetH = if (useDownscaledBlur) {
                    ceil(fullH / BEAUTIFUL_LYRICS_BLUR_DOWNSCALE).coerceAtLeast(1f)
                } else {
                    fullH
                }
                val targetIntSize = IntSize(
                    targetW.toInt().coerceAtLeast(1),
                    targetH.toInt().coerceAtLeast(1),
                )
                val maxDim = maxOf(targetW, targetH).coerceAtLeast(1f)
                val r0 = maxDim * 0.70f
                val r1 = maxDim * 0.62f
                val r2 = maxDim * 0.58f
                val r3 = maxDim * 0.72f
                val baseGradient = Brush.linearGradient(
                    colors = listOf(
                        sampledColors[0].copy(alpha = 1f),
                        sampledColors[1].copy(alpha = (0.92f * brightnessAlpha).coerceIn(0.55f, 1f)),
                        sampledColors[2].copy(alpha = 1f),
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(targetW, targetH),
                )
                val blob0 = Brush.radialGradient(
                    colors = listOf(sampledColors[3].copy(alpha = 1f), Color.Transparent),
                    center = Offset.Zero,
                    radius = r0,
                )
                val blob1 = Brush.radialGradient(
                    colors = listOf(
                        sampledColors[4].copy(alpha = (0.66f * brightnessAlpha).coerceIn(0f, 1f)),
                        Color.Transparent,
                    ),
                    center = Offset.Zero,
                    radius = r1,
                )
                val blob2 = Brush.radialGradient(
                    colors = listOf(
                        sampledColors[5].copy(alpha = (0.58f * brightnessAlpha).coerceIn(0f, 1f)),
                        Color.Transparent,
                    ),
                    center = Offset.Zero,
                    radius = r2,
                )
                val blob3 = Brush.radialGradient(
                    colors = listOf(
                        sampledColors[6].copy(alpha = (0.72f * brightnessAlpha).coerceIn(0f, 1f)),
                        Color.Transparent,
                    ),
                    center = Offset.Zero,
                    radius = r3,
                )
                val vignetteGradient = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        0.68f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.14f),
                    ),
                )
                val downscaledBlurEffect = if (useDownscaledBlur) {
                    com.android.purebilibili.core.ui.transition.BlurRenderEffectCache
                        .resolveShared(effectiveBlurDp.toPx() / BEAUTIFUL_LYRICS_BLUR_DOWNSCALE)
                } else {
                    null
                }
                fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFluidContent(
                    w: Float,
                    h: Float,
                    t: Float,
                    blob0Alpha: Float,
                ) {
                    drawRect(brush = baseGradient)
                    translate(
                        left = (0.12f + 0.42f * sin(t)) * w,
                        top = (0.18f + 0.34f * cos(t)) * h,
                    ) {
                        drawCircle(
                            brush = blob0,
                            radius = r0,
                            center = Offset.Zero,
                            alpha = blob0Alpha,
                        )
                    }
                    translate(
                        left = (0.86f + 0.36f * cos(t * 2f + 0.35f)) * w,
                        top = (0.26f + 0.36f * sin(t + 0.8f)) * h,
                    ) {
                        drawCircle(brush = blob1, radius = r1, center = Offset.Zero)
                    }
                    translate(
                        left = (0.44f + 0.46f * sin(t * 2f + 1.4f)) * w,
                        top = (0.58f + 0.32f * cos(t * 3f + 0.25f)) * h,
                    ) {
                        drawCircle(brush = blob2, radius = r2, center = Offset.Zero)
                    }
                    translate(
                        left = (0.72f + 0.42f * cos(t + 2.1f)) * w,
                        top = (0.84f + 0.28f * sin(t * 2f + 1.1f)) * h,
                    ) {
                        drawCircle(brush = blob3, radius = r3, center = Offset.Zero)
                    }
                    drawRect(brush = vignetteGradient)
                }
                onDrawBehind {
                    val activeDrift = activeDriftState?.value ?: 0.42f
                    val t = activeDrift.coerceIn(0f, 1f) * Math.PI.toFloat() * 2f
                    val blob0Alpha = ((0.70f + currentPulseState.value * 0.18f) * brightnessAlpha)
                        .coerceIn(0f, 1f)
                    if (useDownscaledBlur && !offscreenLayer.isReleased && fullW > 0f && fullH > 0f) {
                        offscreenLayer.renderEffect = downscaledBlurEffect
                        offscreenLayer.record(this, layoutDirection, targetIntSize) {
                            drawFluidContent(targetW, targetH, t, blob0Alpha)
                        }
                        scale(
                            scaleX = fullW / targetIntSize.width,
                            scaleY = fullH / targetIntSize.height,
                            pivot = Offset.Zero,
                        ) {
                            drawLayer(offscreenLayer)
                        }
                    } else {
                        drawFluidContent(fullW, fullH, t, blob0Alpha)
                    }
                }
            },
    )
}

@Composable
private fun rememberSharedFlowProgressState(
    durationMillis: Int,
    animate: Boolean,
): androidx.compose.runtime.State<Float>? {
    if (!animate) return null
    val transition = rememberInfiniteTransition(label = "shared_flow_progress")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shared_flow_progress_value",
    )
}

internal fun beautifulLyricsBlobCenters(progress: Float): List<Offset> {
    val t = progress.coerceIn(0f, 1f) * Math.PI.toFloat() * 2f
    return listOf(
        Offset(0.12f + 0.42f * sin(t), 0.18f + 0.34f * cos(t)),
        Offset(0.86f + 0.36f * cos(t * 2f + 0.35f), 0.26f + 0.36f * sin(t + 0.8f)),
        Offset(0.44f + 0.46f * sin(t * 2f + 1.4f), 0.58f + 0.32f * cos(t * 3f + 0.25f)),
        Offset(0.72f + 0.42f * cos(t + 2.1f), 0.84f + 0.28f * sin(t * 2f + 1.1f)),
    )
}

private fun Color.beautifulLyricsVibrant(): Color {
    val r = (red * 255f).toInt().coerceIn(0, 255)
    val g = (green * 255f).toInt().coerceIn(0, 255)
    val b = (blue * 255f).toInt().coerceIn(0, 255)
    val hsv = FloatArray(3)
    AndroidColor.RGBToHSV(r, g, b, hsv)
    if (hsv[1] < 0.08f) return this
    hsv[1] = (hsv[1] * 1.55f).coerceIn(0.42f, 1f)
    hsv[2] = (hsv[2] * 1.18f).coerceIn(0.50f, 1f)
    return Color(AndroidColor.HSVToColor(hsv))
}

private fun beautifulLyricsSampleColors(bitmap: Bitmap?, palette: PlayerPalette): List<Color> {
    if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) {
        return listOf(
            palette.top,
            palette.accent,
            palette.bottom,
            palette.accent,
            palette.top,
            Color.White,
            palette.bottom,
        )
    }
    beautifulLyricsNeutralPalette(bitmap, palette)?.let { return it }
    val points = listOf(
        0.18f to 0.18f,
        0.78f to 0.20f,
        0.52f to 0.50f,
        0.22f to 0.78f,
        0.82f to 0.72f,
        0.50f to 0.28f,
        0.64f to 0.88f,
    )
    return points.map { (fx, fy) ->
        val x = (bitmap.width * fx).toInt().coerceIn(0, bitmap.width - 1)
        val y = (bitmap.height * fy).toInt().coerceIn(0, bitmap.height - 1)
        Color(bitmap.getPixel(x, y)).beautifulLyricsVibrant()
    }
}

private fun beautifulLyricsNeutralPalette(bitmap: Bitmap, palette: PlayerPalette): List<Color>? {
    val sampleStep = (minOf(bitmap.width, bitmap.height) / 42).coerceAtLeast(1)
    val hsv = FloatArray(3)
    var total = 0
    var strictNeutral = 0
    var brightNeutral = 0
    var midNeutral = 0
    var darkNeutral = 0
    var rSum = 0L
    var gSum = 0L
    var bSum = 0L

    var y = 0
    while (y < bitmap.height) {
        var x = 0
        while (x < bitmap.width) {
            val pixel = bitmap.getPixel(x, y)
            val alpha = AndroidColor.alpha(pixel)
            if (alpha > 24) {
                val r = AndroidColor.red(pixel)
                val g = AndroidColor.green(pixel)
                val b = AndroidColor.blue(pixel)
                AndroidColor.RGBToHSV(r, g, b, hsv)
                total++
                rSum += r.toLong()
                gSum += g.toLong()
                bSum += b.toLong()
                val channelSpread = maxOf(r, g, b) - minOf(r, g, b)
                val isStrictNeutral =
                    hsv[1] < 0.18f && channelSpread <= BEAUTIFUL_LYRICS_NEUTRAL_MAX_CHANNEL_SPREAD
                if (isStrictNeutral) {
                    strictNeutral++
                    when {
                        hsv[2] > 0.72f -> brightNeutral++
                        hsv[2] < 0.28f -> darkNeutral++
                        else -> midNeutral++
                    }
                }
            }
            x += sampleStep
        }
        y += sampleStep
    }
    if (total == 0) return null
    val strictNeutralShare = strictNeutral.toFloat() / total.toFloat()
    if (strictNeutralShare < BEAUTIFUL_LYRICS_NEUTRAL_FALLBACK_SHARE) return null

    val avgR = (rSum / total).toInt().coerceIn(0, 255)
    val avgG = (gSum / total).toInt().coerceIn(0, 255)
    val avgB = (bSum / total).toInt().coerceIn(0, 255)
    val luma = (avgR * 0.299f + avgG * 0.587f + avgB * 0.114f).toInt().coerceIn(0, 255)
    val base = Color(luma, luma, luma)
    val soft = when {
        brightNeutral > maxOf(midNeutral, darkNeutral) -> Color(210, 210, 210)
        darkNeutral > maxOf(brightNeutral, midNeutral) -> Color(42, 42, 42)
        luma >= 160 -> Color(210, 210, 210)
        luma <= 96 -> Color(42, 42, 42)
        else -> Color(126, 126, 126)
    }
    val accentGray = when {
        brightNeutral > maxOf(midNeutral, darkNeutral) -> Color(150, 150, 150)
        darkNeutral > maxOf(brightNeutral, midNeutral) -> Color(92, 92, 92)
        else -> Color(108, 108, 108)
    }
    return listOf(
        soft.lighten(0.10f),
        base,
        soft.darken(0.18f),
        soft,
        accentGray,
        base,
        soft.darken(0.28f),
    )
}
