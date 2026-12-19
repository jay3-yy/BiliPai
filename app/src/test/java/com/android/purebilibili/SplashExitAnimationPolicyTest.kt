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
        assertTrue(source.contains("splashWaveLetterProgress("))
        assertTrue(source.contains("splashEqualizerBarScaleAt("))
        assertTrue(source.contains("splashCurtainLiftFraction("))
        assertTrue(source.contains("splashContentRevealTranslationDp("))
    }

    @Test
    fun brandSplashOverlayIsFullScreenComposeLayerDrivenByGraphicsLayer() {
        val overlay = File("src/main/java/com/android/purebilibili/BrandSplashOverlay.kt").readText()
        // 全屏 Compose 开屏层：纯色底 + 字标/音浪/把手，动画只走 graphicsLayer 的 RenderNode 属性。
        assertFalse(overlay.contains("RenderEffect."))
        assertFalse(overlay.contains("Modifier.blur("))
        assertFalse(overlay.contains("animateFloatAsState"))
        assertFalse(overlay.contains("drawWithCache"))
        assertFalse(overlay.contains("Canvas("))
        assertTrue(overlay.contains("graphicsLayer"))
        assertTrue(overlay.contains("splashWaveLetterProgress("))
        assertTrue(overlay.contains("splashWaveLetterOffsetDp("))
        assertTrue(overlay.contains("splashEqualizerBarScaleAt("))
        assertTrue(overlay.contains("splashCurtainLiftFraction("))
        assertTrue(overlay.contains("splashCurtainHandleAlpha("))

        val activity = File("src/main/java/com/android/purebilibili/MainActivity.kt").readText()
        assertTrue(activity.contains("BrandSplashOverlay("))
        assertTrue(activity.contains("brandSplashActiveAtCreate"))
        assertTrue(activity.contains("brandSplashExitStarted"))
    }

    @Test
    fun waveSplashRendersNoAppIcon() {
        val overlay = File("src/main/java/com/android/purebilibili/BrandSplashOverlay.kt").readText()
        // 无图标开屏：不加载任何图标资源、不渲染 Image/位图，也不使用 Compose painterResource。
        assertFalse(overlay.contains("iconResId"))
        assertFalse(overlay.contains("iconSizePx"))
        assertFalse(overlay.contains("painterResource("))
        assertFalse(overlay.contains("loadSplashBrandLogoBitmap("))
        assertFalse(overlay.contains("AppCompatResources"))
        assertFalse(overlay.contains("ic_launcher"))
        assertFalse(overlay.contains("Image("))
        assertFalse(overlay.contains("OPEN SOURCE"))
        assertTrue(overlay.contains("SPLASH_WAVE_TEXT"))
        assertTrue(overlay.contains("SPLASH_WAVE_PINK_START_INDEX"))

        val activity = File("src/main/java/com/android/purebilibili/MainActivity.kt").readText()
        assertFalse(activity.contains("brandSplashIconResIdAtCreate"))
        assertFalse(activity.contains("splashSystemIconSizePx"))
        assertFalse(activity.contains("onIconSizeMeasured"))
        assertTrue(activity.contains("BrandSplashOverlay("))

        val flyout = File("src/main/java/com/android/purebilibili/SplashFlyout.kt").readText()
        assertFalse(flyout.contains("resolveSplashSystemIconSizePx("))
        assertFalse(flyout.contains("onIconSizeMeasured("))
        // 先让 Compose 层的纯色底完成一帧绘制，再淡出系统开屏，避免闪一帧透明
        assertTrue(flyout.contains("splashView.post { start() }"))
    }

    @Test
    fun systemSplashShowsNoIconAndWaveSplashStartsImmediately() {
        // 所有系统开屏主题都不再显示任何 App 图标：系统开屏只是一块与 Compose 层同底色的纯色，
        // 视觉上等同于“没有系统开屏”，用户直接看到音浪跳字动画。
        listOf(
            "values/themes.xml",
            "values-night/themes.xml",
            "values/bilipai_theme_icon_palette.xml",
        ).forEach { path ->
            val text = File("src/main/res/$path").readText()
            assertFalse("$path should not show splash icon drawable", text.contains("@drawable/splash_icon_"))
            assertFalse("$path should not show launcher mipmap as splash icon", text.contains("@mipmap/ic_launcher"))
            assertFalse("$path should not show theme icon mipmap as splash icon", text.contains("@mipmap/ic_bilipai_theme"))
            assertFalse("$path should not show monet splash icon", text.contains("@mipmap/splash_icon_bilipai_monet"))
            assertTrue("$path should use transparent no-icon splash drawable", text.contains("@drawable/splash_no_icon"))
        }

        val activity = File("src/main/java/com/android/purebilibili/MainActivity.kt").readText()
        // 全屏开屏接管时不保持系统开屏等首页，Compose 层立刻上屏播放动画
        assertTrue(activity.contains("holdUntilHomeReady = holdSplashUntilHomeReady && !brandSplashActiveAtCreate"))
        // 音浪跳字入场不再等系统开屏退场后才开始（不再存在“等待系统开屏退场失败则跳过全屏开屏”的旧分支）
        assertFalse(activity.contains("Brand splash exit wait timed out; skipping brand splash"))
        assertTrue(activity.contains("brandSplashIntro.animateTo("))
        assertTrue(activity.contains("shouldExitBrandSplashForHome("))
        assertTrue(activity.contains("homeFeedSettled = homeFeedSettled"))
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
