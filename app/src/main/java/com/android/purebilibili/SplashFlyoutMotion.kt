package com.android.purebilibili

import kotlin.math.pow

internal fun splashExitDurationMs(): Long = 220L
internal fun splashExitScaleEnd(): Float = 1.28f
internal fun splashExitWaitTimeoutMs(): Long = splashExitDurationMs() + 500L

internal const val SPLASH_ICON_EXIT_END = 0.78f

internal fun splashExitIconAlpha(progress: Float): Float {
    val clamped = progress.coerceIn(0f, 1f)
    if (clamped <= 0.12f) return 1f
    if (clamped >= SPLASH_ICON_EXIT_END) return 0f
    val normalized = ((clamped - 0.12f) / (SPLASH_ICON_EXIT_END - 0.12f)).coerceIn(0f, 1f)
    return (1f - normalized.pow(1.4f)).coerceIn(0f, 1f)
}

internal fun splashExitBackgroundAlpha(progress: Float): Float {
    val clamped = progress.coerceIn(0f, 1f)
    if (clamped <= 0.08f) return 1f
    val normalized = ((clamped - 0.08f) / 0.92f).coerceIn(0f, 1f)
    return (1f - normalized.pow(1.15f)).coerceIn(0f, 1f)
}

internal fun canAnimateSplashIcon(widthPx: Int, heightPx: Int, density: Float): Boolean {
    val safeDensity = density.coerceAtLeast(0.1f)
    val shortSidePx = minOf(widthPx, heightPx)
    if (shortSidePx <= 0) return false
    return maxOf(widthPx, heightPx) <= shortSidePx * 1.2f && shortSidePx / safeDensity in 72f..192f
}

internal enum class SplashFlyoutTargetType {
    SYSTEM_ICON,
    SPLASH_ROOT
}

internal fun resolveSplashFlyoutTargetType(hasSystemIcon: Boolean): SplashFlyoutTargetType {
    return if (hasSystemIcon) {
        SplashFlyoutTargetType.SYSTEM_ICON
    } else {
        SplashFlyoutTargetType.SPLASH_ROOT
    }
}

internal fun splashDepthProgress(t: Float): Float {
    val u = (t.coerceIn(0f, 1f) / SPLASH_ICON_EXIT_END).coerceIn(0f, 1f)
    return (1f - (1f - u).pow(2.2f)).coerceIn(0f, 1f)
}

internal fun splashFlightScale(t: Float): Float {
    val easeOut = splashDepthProgress(t)
    return 1f + (splashExitScaleEnd() - 1f) * easeOut
}
