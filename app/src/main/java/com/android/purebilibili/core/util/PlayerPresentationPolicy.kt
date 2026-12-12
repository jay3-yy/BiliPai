package com.android.purebilibili.core.util

import android.content.pm.ActivityInfo
import androidx.compose.runtime.compositionLocalOf
import com.android.purebilibili.core.store.AppOrientationPolicy

internal val LocalAppOrientationPolicy = compositionLocalOf { AppOrientationPolicy.AUTO }

internal fun resolveAppBaseRequestedOrientation(
    appOrientationPolicy: AppOrientationPolicy,
): Int = when (appOrientationPolicy) {
    AppOrientationPolicy.LOCK_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    AppOrientationPolicy.AUTO,
    AppOrientationPolicy.FOLLOW_SYSTEM -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
}

internal fun resolveEffectiveHorizontalAdaptationEnabled(
    horizontalAdaptationEnabled: Boolean,
    appOrientationPolicy: AppOrientationPolicy,
): Boolean = horizontalAdaptationEnabled || appOrientationPolicy == AppOrientationPolicy.LOCK_LANDSCAPE

internal fun resolveEffectiveAutoRotateSensorEnabled(
    autoRotateEnabled: Boolean,
    appOrientationPolicy: AppOrientationPolicy,
): Boolean = autoRotateEnabled && appOrientationPolicy == AppOrientationPolicy.AUTO

/**
 * Shared player presentation for ordinary video, bangumi, live, offline, and the
 * standalone player activity.
 *
 * Window size classes decide layout. Foldable display role decides cover-orientation
 * safety. Fullscreen is split into user intent, orientation-generated state, and the
 * final in-window presentation so a fold/unfold never promotes an auto landscape
 * fullscreen into a sticky user request.
 */
data class PlayerPresentationPolicy(
    val userFullscreenIntent: Boolean,
    val orientationGeneratedFullscreen: Boolean,
    val usesInWindowFullscreen: Boolean,
    val isOrientationDriven: Boolean,
    val isFullscreen: Boolean,
    val shouldHandleBackAsExitFullscreen: Boolean,
    val shouldSuppressAxisOrientationRequest: Boolean,
    val foldableDisplayRole: AppFoldableDisplayRole,
)

internal fun shouldUsePhonePlayerOrientation(
    displayContext: AppDisplayContext,
): Boolean {
    if (displayContext.usesInWindowFullscreen) return false
    return when (displayContext.foldableDisplayRole) {
        AppFoldableDisplayRole.UnknownFoldable -> false
        AppFoldableDisplayRole.Cover -> true
        AppFoldableDisplayRole.Inner,
        AppFoldableDisplayRole.Standard -> {
            // 方向策略按稳定设备短边识别大屏（平板与横折大内屏 >= 600dp）；
            // 竖折小折叠（如 MIX Flip 系列）展开后的内屏短边仍小于 600dp，必须走手机横屏全屏。
            if (displayContext.smallestScreenWidthDp >= LARGE_SCREEN_SMALLEST_WIDTH_DP) return false
            val maxShortSideDp = if (
                displayContext.maximumWindowWidthDp != null &&
                displayContext.maximumWindowHeightDp != null
            ) {
                minOf(
                    displayContext.maximumWindowWidthDp,
                    displayContext.maximumWindowHeightDp,
                )
            } else {
                minOf(
                    displayContext.currentWindowWidthDp,
                    displayContext.currentWindowHeightDp,
                )
            }
            maxShortSideDp < LARGE_SCREEN_SMALLEST_WIDTH_DP
        }
    }
}

internal fun resolvePlayerPresentationPolicy(
    displayContext: AppDisplayContext,
    isLandscape: Boolean,
    userFullscreenIntent: Boolean,
    prefersManualFullscreen: Boolean,
    isInMultiWindowMode: Boolean,
    horizontalAdaptationEnabled: Boolean = false,
    appOrientationPolicy: AppOrientationPolicy = AppOrientationPolicy.AUTO,
): PlayerPresentationPolicy {
    val effectiveHorizontalAdaptation = resolveEffectiveHorizontalAdaptationEnabled(
        horizontalAdaptationEnabled = horizontalAdaptationEnabled,
        appOrientationPolicy = appOrientationPolicy,
    )
    val usesInWindowFullscreen = displayContext.usesInWindowFullscreen
    val isTabletopPosture = displayContext.foldPosture == AppFoldPosture.Tabletop
    val isOrientationDriven = !prefersManualFullscreen &&
        !effectiveHorizontalAdaptation &&
        !usesInWindowFullscreen &&
        !isTabletopPosture &&
        shouldUsePhonePlayerOrientation(displayContext)
    val isFullscreen = if (!isOrientationDriven) {
        userFullscreenIntent
    } else {
        isLandscape || (isInMultiWindowMode && userFullscreenIntent)
    }
    val orientationGeneratedFullscreen = isOrientationDriven &&
        isLandscape &&
        !userFullscreenIntent
    return PlayerPresentationPolicy(
        userFullscreenIntent = userFullscreenIntent,
        orientationGeneratedFullscreen = orientationGeneratedFullscreen,
        usesInWindowFullscreen = usesInWindowFullscreen,
        isOrientationDriven = isOrientationDriven,
        isFullscreen = isFullscreen,
        shouldHandleBackAsExitFullscreen = isFullscreen,
        shouldSuppressAxisOrientationRequest = usesInWindowFullscreen || isTabletopPosture,
        foldableDisplayRole = displayContext.foldableDisplayRole,
    )
}

internal fun resolveUserFullscreenIntentAfterDisplayRoleChange(
    previousRole: AppFoldableDisplayRole?,
    nextRole: AppFoldableDisplayRole,
    previousUserFullscreenIntent: Boolean,
): Boolean {
    if (previousRole == null || previousRole == nextRole) {
        return previousUserFullscreenIntent
    }
    return previousUserFullscreenIntent
}

internal fun shouldReleaseOrientationLockOnDisplayRoleChange(
    previousRole: AppFoldableDisplayRole?,
    nextRole: AppFoldableDisplayRole,
): Boolean = previousRole != null && previousRole != nextRole

internal fun resolvePlayerBackConsumption(
    isFullscreen: Boolean,
): Boolean = isFullscreen

internal fun resolvePlayerAxisOrientationRequest(
    requestedOrientation: Int,
    usesInWindowFullscreen: Boolean,
): Int = resolveEffectivePlayerRequestedOrientation(
    requestedOrientation = requestedOrientation,
    usesInWindowFullscreen = usesInWindowFullscreen,
)

internal fun isPlayerAxisOrientationRequestValue(requestedOrientation: Int): Boolean {
    return requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED &&
        requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_LOCKED &&
        requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_BEHIND
}
