package com.android.purebilibili

import android.os.Build
import kotlin.math.max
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

internal fun splashExitDurationMs(): Long = 300L
internal fun splashExitTranslateYDp(): Float = 220f
internal fun splashExitScaleEnd(): Float = 0.74f
internal fun splashExitBlurRadiusPx(sizePx: Int): Float = sizePx * 0.085f
internal fun splashExitWaitTimeoutMs(): Long = splashExitDurationMs() + 500L

internal const val SPLASH_BLUR_STEPS = 8

internal fun splashBlurLevel(progress: Float): Int =
    (splashExitBlurProgress(progress) * SPLASH_BLUR_STEPS).roundToInt()

internal fun splashExitTravelDistancePx(
    iconCenterYPx: Float,
    targetSizePx: Int,
    minTravelPx: Float
): Float {
    if (iconCenterYPx <= 0f) return minTravelPx
    val dynamicTravel = iconCenterYPx + targetSizePx + 24f
    return max(minTravelPx, dynamicTravel)
}

internal fun splashExitBlurProgress(progress: Float): Float {
    val normalized = progress.coerceIn(0f, 1f)
    val sharpHoldProgress = 0.10f
    if (normalized <= sharpHoldProgress) return 0f
    return splashSmoothStep((normalized - sharpHoldProgress) / 0.62f)
}

internal fun splashExitIconAlpha(progress: Float): Float {
    if (progress <= 0.12f) return 1f
    val normalized = ((progress - 0.12f) / 0.88f).coerceIn(0f, 1f)
    return (1f - normalized.pow(1.6f)).coerceIn(0f, 1f)
}

internal fun splashExitBackgroundAlpha(progress: Float): Float {
    if (progress <= 0.18f) return 1f
    val normalized = ((progress - 0.18f) / 0.82f).coerceIn(0f, 1f)
    return (1f - normalized.pow(1.1f)).coerceIn(0f, 1f)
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
    val fadeIn = (trailProgress / 0.18f).coerceIn(0f, 1f)
    return peakAlpha * fadeIn * fadeIn * (1f - trailProgress).pow(fadePower)
}

internal fun splashProgressAfter(progress: Float, start: Float): Float =
    ((progress - start) / (1f - start)).coerceIn(0f, 1f)

internal fun splashTrailPrimaryAlpha(progress: Float): Float =
    splashTrailAlpha(splashProgressAfter(progress, 0.08f), peakAlpha = 0.24f, fadePower = 1.15f)

internal fun splashTrailSecondaryAlpha(progress: Float): Float =
    splashTrailAlpha(splashProgressAfter(progress, 0.16f), peakAlpha = 0.13f, fadePower = 1.22f)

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

// 用同一条线性时间轴分别计算位移和姿态，图标在离开屏幕前完成倾转。
internal fun splashFlightDistance(t: Float): Float = t * t

internal fun splashFlightTilt(t: Float): Float = splashSmoothStep(t / 0.78f)

internal fun splashFlightScale(t: Float): Float {
    val approach = splashSmoothStep(t / 0.28f)
    val retreat = splashSmoothStep(splashProgressAfter(t, 0.28f))
    return 1f + 0.12f * approach - (1.12f - splashExitScaleEnd()) * retreat
}
