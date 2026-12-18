package com.android.purebilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SplashExitAnimationPolicyTest {

    @Test
    fun clipsSplashFallbackIconToLauncherStyleRoundedSquare() {
        assertEquals(24f, splashFlyoutCornerRadiusPx(sizePx = 100), 0.001f)
        assertEquals(48f, splashFlyoutCornerRadiusPx(sizePx = 200), 0.001f)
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
    fun systemSplashExitAvoidsExpensiveRenderEffects() {
        // 系统开屏退场只允许修改 View.alpha（整窗淡出与全屏开屏交叉溶解）：
        // 不使用 RenderEffect 实时模糊、不强制硬件层、不做 3D 旋转，避免开屏阶段掉帧。
        val source = File("src/main/java/com/android/purebilibili/SplashFlyout.kt").readText()
        assertFalse(source.contains("RenderEffect."))
        assertFalse(source.contains("setRenderEffect("))
        assertFalse(source.contains("setLayerType("))
        assertFalse(source.contains("rotationX"))
        assertFalse(source.contains("rotationY"))
        assertFalse(source.contains("createBlurEffect("))
        assertTrue(source.contains("splashSystemFadeDurationMs("))
        assertTrue(source.contains("onBackgroundFade()"))
    }

    @Test
    fun splashMotionSpecContainsNoBlurOrTrailMachinery() {
        val source = File("src/main/java/com/android/purebilibili/SplashFlyoutMotion.kt").readText()
        assertFalse(source.contains("RenderEffect."))
        assertFalse(source.contains("BlurMode"))
        assertFalse(source.contains("Trail"))
        assertTrue(source.contains("splashBrandLogoScale("))
        assertTrue(source.contains("splashBrandExitAlpha("))
        assertTrue(source.contains("splashBrandShineTranslation("))
    }

    @Test
    fun brandSplashOverlayIsFullScreenComposeLayerWithCachedGradients() {
        val overlay = File("src/main/java/com/android/purebilibili/BrandSplashOverlay.kt").readText()
        // 全屏 Compose 开屏层：渐变用 drawWithCache 缓存，动画只走 graphicsLayer 的 RenderNode 属性。
        assertFalse(overlay.contains("RenderEffect."))
        assertFalse(overlay.contains("Modifier.blur("))
        assertFalse(overlay.contains("animateFloatAsState"))
        // 开屏图标是 layer-list / adaptive-icon XML，Compose painterResource 不支持，必须走 Drawable→Bitmap。
        assertFalse(overlay.contains("painterResource("))
        assertTrue(overlay.contains("loadSplashBrandLogoBitmap("))
        assertTrue(overlay.contains("drawWithCache"))
        assertTrue(overlay.contains("graphicsLayer"))
        assertTrue(overlay.contains("splashBrandLogoScale("))
        assertTrue(overlay.contains("splashBrandExitAlpha("))
        assertTrue(overlay.contains("splashBrandWordmarkAlpha("))
        assertTrue(overlay.contains("splashBrandShineTranslation("))
        assertTrue(overlay.contains("splashBrandSpotlightAlpha("))

        val activity = File("src/main/java/com/android/purebilibili/MainActivity.kt").readText()
        assertTrue(activity.contains("BrandSplashOverlay("))
        assertTrue(activity.contains("brandSplashActiveAtCreate"))
        assertTrue(activity.contains("brandSplashExitStarted"))
    }

    @Test
    fun darkSplashBackgroundIsPureBlack() {
        val nightThemes = File("src/main/res/values-night/themes.xml").readText()
        assertTrue(
            "Dark splash background should be pure black for a clean full-screen dark splash",
            nightThemes.contains("""<color name="splash_background">#000000</color>""")
        )
    }
}
