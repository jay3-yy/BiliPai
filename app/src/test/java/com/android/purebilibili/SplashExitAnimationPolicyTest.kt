package com.android.purebilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashExitAnimationPolicyTest {

    @Test
    fun clipsSplashFlyoutToLauncherStyleRoundedSquare() {
        assertEquals(24f, splashFlyoutCornerRadiusPx(sizePx = 100), 0.001f)
        assertEquals(48f, splashFlyoutCornerRadiusPx(sizePx = 200), 0.001f)
    }

    @Test
    fun enablesRealtimeBlurFromAndroid12() {
        assertTrue(shouldUseRealtimeSplashBlur(31))
        assertTrue(shouldUseRealtimeSplashBlur(33))
        assertTrue(shouldUseRealtimeSplashBlur(34))
        assertTrue(shouldUseRealtimeSplashBlur(36))
    }

    @Test
    fun disablesRealtimeBlurOnSamsungAndroid13() {
        assertFalse(shouldUseRealtimeSplashBlur(sdkInt = 33, manufacturer = "samsung"))
        assertFalse(shouldUseRealtimeSplashBlur(sdkInt = 33, manufacturer = "SAMSUNG"))
        assertTrue(shouldUseRealtimeSplashBlur(sdkInt = 34, manufacturer = "samsung"))
        assertTrue(shouldUseRealtimeSplashBlur(sdkInt = 33, manufacturer = "Xiaomi"))
        assertTrue(shouldUseRealtimeSplashBlur(sdkInt = 33, manufacturer = "Google"))
    }

    @Test
    fun android16AndLaterOnlyBlurADedicatedIcon() {
        assertEquals(SplashBlurMode.ICON, resolveSplashBlurMode(35, "Google", true, false))
        for (sdk in listOf(36, 37)) {
            assertEquals(SplashBlurMode.DEDICATED_ICON, resolveSplashBlurMode(sdk, "Google", true, false))
            assertEquals(SplashBlurMode.NONE, resolveSplashBlurMode(sdk, "Google", true, true))
            assertEquals(SplashBlurMode.TRAILS, resolveSplashBlurMode(sdk, "Google", false, false))
        }
        assertEquals(SplashBlurMode.TRAILS, resolveSplashBlurMode(33, "Samsung", true, false))
    }

    @Test
    fun disablesRealtimeBlurBelowAndroid12() {
        assertFalse(shouldUseRealtimeSplashBlur(30))
    }

    @Test
    fun flyoutTargetSize_acceptsNormalSquareSystemIcon() {
        assertEquals(
            224,
            resolveSplashFlyoutTargetSizePx(
                systemIconWidthPx = 224,
                systemIconHeightPx = 224,
                density = 2f,
            )
        )
    }

    @Test
    fun flyoutTargetSize_rejectsOemFullscreenRectangleAndUsesSquareFallback() {
        assertEquals(
            224,
            resolveSplashFlyoutTargetSizePx(
                systemIconWidthPx = 700,
                systemIconHeightPx = 1536,
                density = 2f,
            )
        )
    }

    @Test
    fun allowsCustomSplashOverlayWhenFlyoutEnabledAndDataPresent() {
        assertTrue(
            shouldShowCustomSplashOverlay(
                customSplashEnabled = true,
                splashUri = "content://splash.jpg"
            )
        )
    }

    @Test
    fun allowsCustomSplashOverlayWhenFlyoutDisabledAndDataPresent() {
        assertTrue(
            shouldShowCustomSplashOverlay(
                customSplashEnabled = true,
                splashUri = "content://splash.jpg"
            )
        )
    }

    @Test
    fun blurStepsStaySharpAtLaunchAndReachFullStrengthBeforeExit() {
        assertEquals(0, splashBlurLevel(0.1f))
        assertTrue(splashBlurLevel(0.5f) in 1 until SPLASH_BLUR_STEPS)
        assertEquals(SPLASH_BLUR_STEPS, splashBlurLevel(0.75f))
        val levels = (0..100).map { splashBlurLevel(it / 100f) }
        assertTrue(levels.zipWithNext().all { (previous, next) -> next >= previous })
        assertTrue(levels.distinct().size <= SPLASH_BLUR_STEPS + 1)
    }
}
