package com.android.purebilibili

import android.os.Build
import kotlin.math.pow
import kotlin.math.roundToInt

internal fun shouldUseRealtimeSplashBlur(
    sdkInt: Int,
    manufacturer: String = ""
): Boolean {
    // Samsung One UI 5 (Android 13 / API 33) has a known HWUI/Vulkan driver issue where dynamic
    // RenderEffect blur creation triggers SIGSEGV (status 11) in libhwui / vulkan.adreno.so.
    if (sdkInt == 33 && manufacturer.equals("samsung", ignoreCase = true)) {
        return false
    }
    return sdkInt >= Build.VERSION_CODES.S
}

internal enum class SplashBlurMode { NONE, TRAILS, ICON, DEDICATED_ICON }

internal fun resolveSplashBlurMode(
    sdkInt: Int,
    manufacturer: String,
    hardwareAccelerated: Boolean,
    lowBudget: Boolean,
): SplashBlurMode = when {
    lowBudget -> SplashBlurMode.NONE
    !hardwareAccelerated || !shouldUseRealtimeSplashBlur(sdkInt, manufacturer) -> SplashBlurMode.TRAILS
    // Android 16 曾在开屏多层模糊时发生渲染栈溢出，只允许独立图标承载效果。
    sdkInt >= 36 -> SplashBlurMode.DEDICATED_ICON
    else -> SplashBlurMode.ICON
}

internal fun splashExitDurationMs(): Long = 320L
internal fun splashExitScaleEnd(): Float = 4.8f
internal fun splashExitBlurRadiusPx(sizePx: Int): Float = sizePx * 0.11f
internal fun splashFlyoutBlurPaddingPx(sizePx: Int): Int =
    (splashExitBlurRadiusPx(sizePx) * 1.6f).roundToInt().coerceAtLeast(0)
internal fun splashExitWaitTimeoutMs(): Long = splashExitDurationMs() + 500L

internal const val SPLASH_BLUR_STEPS = 12
internal const val SPLASH_ICON_EXIT_END = 0.78f

internal fun splashBlurLevel(progress: Float): Int =
    (splashExitBlurProgress(progress) * SPLASH_BLUR_STEPS).roundToInt()

internal fun splashExitBlurProgress(progress: Float): Float {
    val normalized = progress.coerceIn(0f, 1f)
    val sharpHoldProgress = 0.06f
    if (normalized <= sharpHoldProgress) return 0f
    return splashSmoothStep((normalized - sharpHoldProgress) / 0.56f)
}

internal fun splashExitIconAlpha(progress: Float): Float {
    val clamped = progress.coerceIn(0f, 1f)
    if (clamped <= 0.14f) return 1f
    if (clamped >= SPLASH_ICON_EXIT_END) return 0f
    val normalized = ((clamped - 0.14f) / (SPLASH_ICON_EXIT_END - 0.14f)).coerceIn(0f, 1f)
    return (1f - normalized.pow(1.45f)).coerceIn(0f, 1f)
}

internal fun splashExitBackgroundAlpha(progress: Float): Float {
    val clamped = progress.coerceIn(0f, 1f)
    if (clamped <= 0.08f) return 1f
    val normalized = ((clamped - 0.08f) / 0.92f).coerceIn(0f, 1f)
    return (1f - normalized.pow(1.15f)).coerceIn(0f, 1f)
}

internal fun splashFlyoutCornerRadiusPx(sizePx: Int): Float {
    return sizePx.coerceAtLeast(0) * 0.24f
}

internal fun resolveSplashFlyoutTargetSizePx(
    systemIconWidthPx: Int,
    systemIconHeightPx: Int,
    density: Float,
): Int {
    val safeDensity = density.coerceAtLeast(0.1f)
    return if (hasSplashFlyoutIconSize(systemIconWidthPx, systemIconHeightPx, safeDensity)) {
        minOf(systemIconWidthPx, systemIconHeightPx)
    } else {
        (112f * safeDensity).roundToInt().coerceAtLeast(1)
    }
}

internal fun hasSplashFlyoutIconSize(widthPx: Int, heightPx: Int, density: Float): Boolean {
    val shortSidePx = minOf(widthPx, heightPx)
    return maxOf(widthPx, heightPx) <= shortSidePx * 1.2f && shortSidePx / density in 72f..160f
}

private fun splashTrailAlpha(trailProgress: Float, peakAlpha: Float, fadePower: Float): Float {
    val fadeIn = (trailProgress / 0.22f).coerceIn(0f, 1f)
    return peakAlpha * fadeIn * fadeIn * (1f - trailProgress).pow(fadePower)
}

internal fun splashProgressAfter(progress: Float, start: Float): Float =
    ((progress - start) / (1f - start)).coerceIn(0f, 1f)

internal fun splashTrailPrimaryAlpha(progress: Float): Float {
    val u = (progress.coerceIn(0f, 1f) / SPLASH_ICON_EXIT_END).coerceIn(0f, 1f)
    return splashTrailAlpha(splashProgressAfter(u, 0.08f), peakAlpha = 0.22f, fadePower = 1.25f)
}

internal fun splashTrailSecondaryAlpha(progress: Float): Float {
    val u = (progress.coerceIn(0f, 1f) / SPLASH_ICON_EXIT_END).coerceIn(0f, 1f)
    return splashTrailAlpha(splashProgressAfter(u, 0.16f), peakAlpha = 0.12f, fadePower = 1.35f)
}

internal enum class SplashFlyoutTargetType {
    SYSTEM_ICON,
    FALLBACK_ICON,
    SPLASH_ROOT
}

internal fun resolveSplashFlyoutTargetType(
    hasSystemIcon: Boolean,
    hasFallbackIcon: Boolean
): SplashFlyoutTargetType {
    return when {
        hasSystemIcon -> SplashFlyoutTargetType.SYSTEM_ICON
        hasFallbackIcon -> SplashFlyoutTargetType.FALLBACK_ICON
        else -> SplashFlyoutTargetType.SPLASH_ROOT
    }
}

private fun splashSmoothStep(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

// 3D 景深推进：沿 Z 轴向镜头加速逼近，按透视投影放大并同步虚化消散。
internal fun splashDepthProgress(t: Float): Float {
    val u = (t.coerceIn(0f, 1f) / SPLASH_ICON_EXIT_END).coerceIn(0f, 1f)
    return (1f - (1f - u).pow(1.75f)).coerceIn(0f, 1f)
}

internal fun splashFlightScale(t: Float): Float {
    val depth = splashDepthProgress(t)
    val focalFactor = 1f - 1f / splashExitScaleEnd()
    return 1f / (1f - focalFactor * depth)
}

internal fun splashDefocusHaloScale(t: Float, expansion: Float): Float {
    val depth = splashDepthProgress(t)
    return splashFlightScale(t) * (1f + expansion * depth)
}
