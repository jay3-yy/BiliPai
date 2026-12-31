package com.android.purebilibili.core.util

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal data class PlayerWindowOrientationPolicy(
    val currentWindowWidthDp: Int,
    val currentWindowHeightDp: Int,
    val maximumWindowWidthDp: Int?,
    val maximumWindowHeightDp: Int?,
    val displayModeWidthPx: Int?,
    val displayModeHeightPx: Int?,
    val displayRotation: Int?,
    val isFoldableCoverWindow: Boolean,
    val isLandscapeNaturalDisplay: Boolean,
    val foldPosture: AppFoldPosture = AppFoldPosture.None,
) {
    val usesInWindowFullscreen: Boolean
        get() = isFoldableCoverWindow && isLandscapeNaturalDisplay

    val isTabletopPosture: Boolean
        get() = foldPosture == AppFoldPosture.Tabletop
}

internal fun AppDisplayContext.toPlayerWindowOrientationPolicy(): PlayerWindowOrientationPolicy {
    return PlayerWindowOrientationPolicy(
        currentWindowWidthDp = currentWindowWidthDp,
        currentWindowHeightDp = currentWindowHeightDp,
        maximumWindowWidthDp = maximumWindowWidthDp,
        maximumWindowHeightDp = maximumWindowHeightDp,
        displayModeWidthPx = displayModeWidthPx,
        displayModeHeightPx = displayModeHeightPx,
        displayRotation = displayRotation,
        isFoldableCoverWindow = isFoldableCoverWindow,
        isLandscapeNaturalDisplay =
            naturalOrientation == AppDisplayNaturalOrientation.Landscape,
        foldPosture = foldPosture,
    )
}

internal fun resolvePlayerWindowOrientationPolicy(
    displayContext: AppDisplayContext,
): PlayerWindowOrientationPolicy = displayContext.toPlayerWindowOrientationPolicy()

internal fun isFoldableCoverWindow(
    smallestScreenWidthDp: Int,
    currentWindowWidthDp: Int?,
    currentWindowHeightDp: Int?,
    maximumWidthDp: Int? = null,
    maximumHeightDp: Int? = null,
): Boolean {
    val isDeviceLargeScreen = smallestScreenWidthDp >= LARGE_SCREEN_SMALLEST_WIDTH_DP ||
        (maximumWidthDp != null && maximumHeightDp != null &&
            minOf(maximumWidthDp, maximumHeightDp) >= LARGE_SCREEN_SMALLEST_WIDTH_DP)
    return isDeviceLargeScreen &&
        currentWindowWidthDp != null && currentWindowHeightDp != null &&
        minOf(currentWindowWidthDp, currentWindowHeightDp) < LARGE_SCREEN_SMALLEST_WIDTH_DP
}

@Suppress("UNUSED_PARAMETER")
internal fun shouldRequestPhysicalPlayerOrientation(
    smallestScreenWidthDp: Int,
    currentWindowWidthDp: Int? = null,
    currentWindowHeightDp: Int? = null,
    maximumWidthDp: Int? = null,
    maximumHeightDp: Int? = null,
    configurationOrientation: Int? = null,
    displayRotation: Int? = null,
    displayModeWidthPx: Int? = null,
    displayModeHeightPx: Int? = null,
    platformIgnoresLargeScreenOrientationRequests: Boolean =
        Build.VERSION.SDK_INT >= 36,
): Boolean {
    // Preserve the user's intent on ordinary phones and large screens. A landscape-natural
    // foldable cover is the exception: its fullscreen is an in-window presentation, and axis
    // requests can create portrait letterboxing or an orientation loop on vendor ROMs.
    val isCoverWindow = isFoldableCoverWindow(
        smallestScreenWidthDp = smallestScreenWidthDp,
        currentWindowWidthDp = currentWindowWidthDp,
        currentWindowHeightDp = currentWindowHeightDp,
        maximumWidthDp = maximumWidthDp,
        maximumHeightDp = maximumHeightDp,
    )
    val isLandscapeNaturalCover = isCoverWindow &&
        configurationOrientation != null &&
        isLandscapeNaturalDisplay(
            configurationOrientation = configurationOrientation,
            displayRotation = displayRotation,
            displayModeWidthPx = displayModeWidthPx,
            displayModeHeightPx = displayModeHeightPx,
        )
    return !isLandscapeNaturalCover
}

internal fun resolvePlayerWindowOrientationPolicy(
    smallestScreenWidthDp: Int,
    currentWindowWidthDp: Int,
    currentWindowHeightDp: Int,
    maximumWidthDp: Int?,
    maximumHeightDp: Int?,
    configurationOrientation: Int,
    displayRotation: Int?,
    displayModeWidthPx: Int? = null,
    displayModeHeightPx: Int? = null,
    isKnownFoldableCoverWindow: Boolean = false,
): PlayerWindowOrientationPolicy {
    val isCoverWindow = isKnownFoldableCoverWindow || isFoldableCoverWindow(
        smallestScreenWidthDp = smallestScreenWidthDp,
        currentWindowWidthDp = currentWindowWidthDp,
        currentWindowHeightDp = currentWindowHeightDp,
        maximumWidthDp = maximumWidthDp,
        maximumHeightDp = maximumHeightDp,
    )
    return PlayerWindowOrientationPolicy(
        currentWindowWidthDp = currentWindowWidthDp,
        currentWindowHeightDp = currentWindowHeightDp,
        maximumWindowWidthDp = maximumWidthDp,
        maximumWindowHeightDp = maximumHeightDp,
        displayModeWidthPx = displayModeWidthPx,
        displayModeHeightPx = displayModeHeightPx,
        displayRotation = displayRotation,
        isFoldableCoverWindow = isCoverWindow,
        isLandscapeNaturalDisplay = isLandscapeNaturalDisplay(
            configurationOrientation = configurationOrientation,
            displayRotation = displayRotation,
            displayModeWidthPx = displayModeWidthPx,
            displayModeHeightPx = displayModeHeightPx,
        ),
    )
}

@Suppress("DEPRECATION")
internal fun Activity.resolvePlayerWindowOrientationPolicy(
    displayContext: AppDisplayContext? = null,
): PlayerWindowOrientationPolicy {
    // Do not call resolvePlayerWindowOrientationPolicy(...) from this Activity extension.
    // Kotlin would re-select this same overload via the implicit Activity receiver and
    // overflow the stack when opening video detail.
    return (displayContext ?: resolveAppDisplayContext()).toPlayerWindowOrientationPolicy()
}

private fun isPlayerAxisOrientationRequest(requestedOrientation: Int): Boolean {
    return requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED &&
        requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_LOCKED &&
        requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_BEHIND
}

internal fun resolveEffectivePlayerRequestedOrientation(
    requestedOrientation: Int,
    usesInWindowFullscreen: Boolean,
    isTabletopPosture: Boolean = false,
): Int {
    // Tabletop 姿态下设备物理半折，轴类旋转请求会把铰链转到竖向、撕裂上下分区，
    // 与横屏自然外屏同理：一律放回 UNSPECIFIED。
    return if ((usesInWindowFullscreen || isTabletopPosture) && isPlayerAxisOrientationRequest(requestedOrientation)) {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    } else {
        requestedOrientation
    }
}

internal fun resolvePlayerRotationAnimationMode(
    sdkInt: Int = Build.VERSION.SDK_INT,
    preferJumpcut: Boolean = false,
): Int? = when {
    preferJumpcut -> WindowManager.LayoutParams.ROTATION_ANIMATION_JUMPCUT
    sdkInt >= Build.VERSION_CODES.R -> WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS
    else -> null
}

/**
 * Android 16+ ignores orientation restrictions for target-36+ apps on large screens,
 * and target 37 removes the manifest opt-out. Older Android releases still honor
 * requestedOrientation on tablets, so do not discard a user's fullscreen request there.
 */
internal fun Activity.applyPlayerRequestedOrientation(
    requestedOrientation: Int,
    displayContext: AppDisplayContext? = null,
    preferJumpcutRotationAnimation: Boolean = false,
): Boolean {
    val policy = (displayContext ?: resolveAppDisplayContext()).toPlayerWindowOrientationPolicy()
    val effectiveOrientation = resolveEffectivePlayerRequestedOrientation(
        requestedOrientation = requestedOrientation,
        usesInWindowFullscreen = policy.usesInWindowFullscreen,
        isTabletopPosture = policy.isTabletopPosture,
    )
    if (effectiveOrientation != requestedOrientation) {
        Logger.d(
            "PlayerOrientationPolicy",
            "Suppress axis request=$requestedOrientation on landscape-natural cover " +
                "or tabletop posture: " +
                "current=${policy.currentWindowWidthDp}x${policy.currentWindowHeightDp}dp, " +
                "maximum=${policy.maximumWindowWidthDp}x${policy.maximumWindowHeightDp}dp, " +
                "mode=${policy.displayModeWidthPx}x${policy.displayModeHeightPx}px, " +
                "rotation=${policy.displayRotation}, posture=${policy.foldPosture}"
        )
    }
    if (this.requestedOrientation == effectiveOrientation) return false
    resolvePlayerRotationAnimationMode(preferJumpcut = preferJumpcutRotationAnimation)?.let { rotationAnim ->
        runCatching {
            val currentWindow = window ?: return@runCatching
            val attrs = currentWindow.attributes
            if (attrs.rotationAnimation != rotationAnim) {
                attrs.rotationAnimation = rotationAnim
                currentWindow.attributes = attrs
            }
        }
    }
    this.requestedOrientation = effectiveOrientation
    return true
}

/** 在 JUMPCUT 落地交接进入稳态后，将窗口旋转动画恢复回 SEAMLESS，避免影响后续物理旋屏。 */
internal fun Activity.restoreSeamlessRotationAnimationIfSupported() {
    val seamless = resolvePlayerRotationAnimationMode(preferJumpcut = false) ?: return
    runCatching {
        val currentWindow = window ?: return@runCatching
        val attrs = currentWindow.attributes
        if (attrs.rotationAnimation != seamless) {
            attrs.rotationAnimation = seamless
            currentWindow.attributes = attrs
        }
    }
}

/** 全屏播放器 tabletop 分区：上屏容纳画面与弹幕，下屏从铰链下缘起容纳控制条。 */
internal data class PlayerTabletopLayoutPolicy(
    val isTabletop: Boolean,
    /** 铰链上缘以上分区的 dp 高度；null 表示不分区（沿用整窗布局）。 */
    val videoHostHeightDp: Int?,
    /** 铰链下缘以下控制区的起始 dp 偏移；物理铰链时大于 videoHostHeightDp，软折痕时与之相等。 */
    val lowerControlTopDp: Int? = videoHostHeightDp,
)

internal const val PLAYER_TABLETOP_MIN_VIDEO_HOST_DP = 200
internal const val PLAYER_TABLETOP_MIN_BOTTOM_PANE_DP = 180

internal fun resolvePlayerTabletopLayoutPolicy(
    foldPosture: AppFoldPosture,
    hingeOrientation: AppHingeOrientation,
    hingeTopPx: Int?,
    windowWidthPx: Int,
    windowHeightPx: Int,
    density: Float,
    hingeBottomPx: Int? = hingeTopPx,
): PlayerTabletopLayoutPolicy {
    val postureUsable = foldPosture == AppFoldPosture.Tabletop &&
        hingeOrientation == AppHingeOrientation.Horizontal &&
        hingeTopPx != null && hingeTopPx > 0 &&
        windowWidthPx > 0 && windowHeightPx > 0 && density > 0f
    if (!postureUsable) {
        return PlayerTabletopLayoutPolicy(
            isTabletop = false,
            videoHostHeightDp = null,
            lowerControlTopDp = null,
        )
    }
    // FoldingFeature.bounds 位于窗口坐标系（px），铰链上缘即上屏高度上限，下缘即下屏控制区起点。
    val hingeTopDp = (hingeTopPx / density).toInt()
    val rawHingeBottomDp = ((hingeBottomPx ?: hingeTopPx) / density).toInt().coerceAtLeast(hingeTopDp)
    val windowHeightDp = (windowHeightPx / density).toInt()
    val videoHostHeightDp = hingeTopDp
        .coerceAtMost(windowHeightDp - PLAYER_TABLETOP_MIN_BOTTOM_PANE_DP)
        .takeIf { it >= PLAYER_TABLETOP_MIN_VIDEO_HOST_DP }
    val lowerControlTopDp = videoHostHeightDp?.let { upperDp ->
        rawHingeBottomDp
            .coerceAtLeast(upperDp)
            .coerceAtMost((windowHeightDp - PLAYER_TABLETOP_MIN_BOTTOM_PANE_DP).coerceAtLeast(upperDp))
    }
    return PlayerTabletopLayoutPolicy(
        isTabletop = videoHostHeightDp != null,
        videoHostHeightDp = videoHostHeightDp,
        lowerControlTopDp = lowerControlTopDp,
    )
}

/** 全屏悬停态（Tabletop）上屏媒体高度；null 表示非悬停态或沿用整窗布局。 */
internal val LocalTabletopVideoHostHeightDp = compositionLocalOf<Dp?> { null }

/** 全屏悬停态（Tabletop）下屏控制区起点（铰链下缘）；null 表示非悬停态。 */
internal val LocalTabletopLowerControlTopDp = compositionLocalOf<Dp?> { null }

/**
 * 将媒体或上屏浮层约束到铰链上方的上半屏区域，同时保持外层占位高度不变，
 * 供各播放器统一复用，避免画面、弹幕与手势/加载指示器横跨水平折痕。
 */
internal fun Modifier.tabletopUpperViewportLayout(
    enabled: Boolean,
    adaptiveInfo: AppWindowAdaptiveInfo,
    hostTopInWindowPxProvider: () -> Int = { 0 },
): Modifier = if (!enabled) this else this.layout { measurable, constraints ->
    val policy = resolvePlayerTabletopLayoutPolicy(
        foldPosture = adaptiveInfo.posture,
        hingeOrientation = adaptiveInfo.foldingFeature.hingeOrientation,
        hingeTopPx = adaptiveInfo.foldingFeature.hingeBounds?.top?.minus(hostTopInWindowPxProvider()),
        windowWidthPx = constraints.maxWidth,
        windowHeightPx = constraints.maxHeight,
        density = density,
    )
    val mediaHeight = policy.videoHostHeightDp?.dp?.roundToPx()
    val placeable = measurable.measure(
        if (mediaHeight != null) constraints.copy(minHeight = mediaHeight, maxHeight = mediaHeight)
        else constraints,
    )
    layout(placeable.width, constraints.maxHeight) { placeable.placeRelative(0, 0) }
}
