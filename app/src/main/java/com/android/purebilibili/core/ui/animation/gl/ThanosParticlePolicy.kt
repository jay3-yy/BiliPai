package com.android.purebilibili.core.ui.animation.gl

import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val THANOS_LONGEVITY = 1.5f
internal const val THANOS_TIME_SCALE = 1.15f
internal const val THANOS_TAIL_SECONDS = 0.9f
internal const val THANOS_DURATION_SECONDS = THANOS_LONGEVITY + THANOS_TAIL_SECONDS
internal const val THANOS_QUICK_TIME_SCALE = THANOS_DURATION_SECONDS / 0.7f
internal const val THANOS_PARTICLE_STRIDE_BYTES = 28
internal const val THANOS_MAX_DELTA_SECONDS = 0.05f
internal const val THANOS_DEFAULT_MAX_TEXTURE_SIZE = 4096

internal fun supportsThanosGlVersion(glEsVersion: Int): Boolean = glEsVersion >= 0x30000

internal data class ThanosParticleGrid(
    val columns: Int,
    val rows: Int,
    val pointSize: Float,
) {
    val count: Int get() = columns * rows
}

/** Port of ThanosEffect.Animation.calcParticlesGrid; budget replaces SharedConfig's tier. */
internal fun resolveThanosParticleGrid(
    width: Int,
    height: Int,
    density: Float,
    maxParticles: Int,
): ThanosParticleGrid {
    require(width > 0 && height > 0)
    val spacing = max(density * 0.4f, 1f)
    val count = (width.toDouble() * height / (spacing * spacing)).toInt()
        .coerceIn(10, maxParticles.coerceAtLeast(10))
    val aspect = width.toDouble() / height
    var rows = sqrt(count / aspect).roundToInt().coerceAtLeast(1)
    var columns = (count.toDouble() / rows).roundToInt().coerceAtLeast(1)
    while (columns * rows < count) {
        if (columns.toDouble() / rows < aspect) columns++ else rows++
    }
    return ThanosParticleGrid(columns, rows, max(width.toFloat() / columns, height.toFloat() / rows))
}

internal fun resolveThanosDeltaSeconds(
    frameNanos: Long,
    lastDrawNanos: Long,
): Float {
    if (lastDrawNanos < 0L) return 0f
    return ((frameNanos - lastDrawNanos) / 1_000_000_000f).coerceIn(0f, THANOS_MAX_DELTA_SECONDS)
}

internal fun resolveThanosDissolveOrigin(
    originX: Float,
    originY: Float,
    boundsLeft: Float,
    boundsTop: Float,
    boundsWidth: Float,
    boundsHeight: Float,
): Pair<Float, Float>? {
    if (!originX.isFinite() || !originY.isFinite() ||
        !boundsLeft.isFinite() || !boundsTop.isFinite() ||
        !boundsWidth.isFinite() || !boundsHeight.isFinite() ||
        boundsWidth <= 0f || boundsHeight <= 0f
    ) {
        return null
    }
    return ((originX - boundsLeft) / boundsWidth) to ((originY - boundsTop) / boundsHeight)
}

internal fun resolveThanosTextureDimensions(
    width: Int,
    height: Int,
    maxTextureSize: Int = THANOS_DEFAULT_MAX_TEXTURE_SIZE,
): Pair<Int, Int> {
    if (width <= 0 || height <= 0) return 1 to 1
    val limit = maxTextureSize.coerceAtLeast(1)
    if (width <= limit && height <= limit) return width to height
    val scale = limit.toDouble() / max(width, height).toDouble()
    val scaledWidth = (width * scale).roundToInt().coerceIn(1, limit)
    val scaledHeight = (height * scale).roundToInt().coerceIn(1, limit)
    return scaledWidth to scaledHeight
}

internal fun shouldNotifyParticleAnimationComplete(
    hasAnimationCompleted: Boolean,
    currentTimeSec: Float,
    animationDurationSec: Float,
): Boolean = !hasAnimationCompleted && currentTimeSec > animationDurationSec

// Begin UI reflow only during the final 180 ms; particle simulation remains unchanged.
internal const val THANOS_REFLOW_OVERLAP_SECONDS = 0.18f
internal fun shouldBeginThanosReflow(
    currentTimeSec: Float,
    timeScale: Float = THANOS_TIME_SCALE,
): Boolean = currentTimeSec >= THANOS_DURATION_SECONDS - THANOS_REFLOW_OVERLAP_SECONDS * timeScale
