package com.android.purebilibili.feature.home.components

import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProgressiveTopChromePolicyTest {
    @Test
    fun wallpaperRemainsWhenProgressiveBackdropDropsAndRecovers() {
        val states = listOf(true, false, true).map { ready ->
            resolveTopChromeFallback(
                progressiveBlurActive = shouldUseBiliPaiProgressiveTopBlur(true, ready, sdkInt = 33),
                headerBlurActive = false,
                wallpaperVisible = true,
            )
        }
        assertEquals(listOf(TopChromeFallback.NONE, TopChromeFallback.WALLPAPER, TopChromeFallback.NONE), states)
    }

    @Test
    fun fallbackOnlyCoversInactiveChrome() {
        assertEquals(TopChromeFallback.THEME, resolveTopChromeFallback(false, false))
        assertEquals(TopChromeFallback.WALLPAPER, resolveTopChromeFallback(false, false, wallpaperVisible = true))
        for (wallpaper in listOf(false, true)) {
            assertEquals(TopChromeFallback.NONE, resolveTopChromeFallback(true, false, wallpaperVisible = wallpaper))
            assertEquals(TopChromeFallback.NONE, resolveTopChromeFallback(false, true, wallpaperVisible = wallpaper))
            assertEquals(TopChromeFallback.NONE, resolveTopChromeFallback(true, true, wallpaperVisible = wallpaper))
            assertEquals(TopChromeFallback.NONE, resolveTopChromeFallback(false, false, liquidGlassActive = true, wallpaperVisible = wallpaper))
        }
    }

    @Test
    fun sharedProgressiveBlurUsesTheSoftTopEdgePreset() {
        assertEquals(10f, BILIPAI_PROGRESSIVE_TOP_BLUR_RADIUS_DP)
        assertEquals(0f, BILIPAI_PROGRESSIVE_TOP_BLUR_START_FRACTION)
        assertEquals(1.25f, BILIPAI_PROGRESSIVE_TOP_BLUR_FALLOFF_CURVE)
        assertEquals(0f, BILIPAI_PROGRESSIVE_TOP_BLUR_DEFAULT_GRADIENT.startFraction)
        assertEquals(1.25f, BILIPAI_PROGRESSIVE_TOP_BLUR_DEFAULT_GRADIENT.curve)
        val source = loadSource("feature/home/components/ProgressiveTopChrome.kt")
        assertTrue(source.contains("gradient = ProgressiveBlur.Top"))
        assertTrue(source.contains("bottomStart = 28.dp"))
        assertTrue(source.contains("bottomEnd = 28.dp"))
    }

    @Test
    fun progressiveBlurRequiresEnabledBackdropAndAndroid13() {
        assertTrue(shouldUseBiliPaiProgressiveTopBlur(true, true, sdkInt = 33))
        assertFalse(shouldUseBiliPaiProgressiveTopBlur(false, true, sdkInt = 33))
        assertFalse(shouldUseBiliPaiProgressiveTopBlur(true, false, sdkInt = 33))
        assertFalse(shouldUseBiliPaiProgressiveTopBlur(true, true, sdkInt = 32))
    }

    @Test
    fun progressiveBlurDoesNotNeedSamplingWithoutAValidRadius() {
        for (radius in listOf(0f, -1f, 0.001f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertFalse(
                shouldUseBiliPaiProgressiveTopBlur(true, true, sdkInt = 33, blurRadiusDp = radius),
                "Invalid radius must not request a backdrop: $radius",
            )
        }
        assertTrue(shouldUseBiliPaiProgressiveTopBlur(true, true, sdkInt = 33, blurRadiusDp = 0.01f))
        assertTrue(shouldUseBiliPaiProgressiveTopBlur(true, true, sdkInt = 33, blurRadiusDp = 40f))
    }

    @Test
    fun progressiveBlurExtendsBelowTheTopDock() {
        assertEquals(20.dp, resolveProgressiveTopBlurBottomExtension(true, 0f))
        assertEquals(41.dp, resolveProgressiveTopBlurBottomExtension(true, 0.75f))
        assertEquals(48.dp, resolveProgressiveTopBlurBottomExtension(true, 1f))
        assertEquals(0.dp, resolveProgressiveTopBlurBottomExtension(false, 1f))
    }

    @Test
    fun includedTabRowDoesNotLeaveProgressiveBlurExtensionBelowDock() {
        assertFalse(
            shouldExtendProgressiveTopBlurBelowTabs(
                progressiveBlurEnabled = true,
                tabRowIncludedInBlur = true,
            )
        )
        assertTrue(
            shouldExtendProgressiveTopBlurBelowTabs(
                progressiveBlurEnabled = true,
                tabRowIncludedInBlur = false,
            )
        )
    }

    @Test
    fun immersiveLayerExtendsItsDrawingWithoutIncreasingHeaderLayoutHeight() {
        val source = loadSource("feature/home/components/ProgressiveTopChrome.kt")
        assertTrue(source.contains(".matchParentSize()"))
        assertTrue(source.contains("minHeight = constraints.minHeight + extension"))
        assertTrue(source.contains("LocalImmersiveTopChromeActive provides"))
        assertTrue(source.contains("(active || headerBlurActive)"))
    }

    private fun loadSource(relativePath: String): String {
        return listOf(
            File("app/src/main/java/com/android/purebilibili/$relativePath"),
            File("src/main/java/com/android/purebilibili/$relativePath"),
        ).first { it.exists() }.readText()
    }
}
