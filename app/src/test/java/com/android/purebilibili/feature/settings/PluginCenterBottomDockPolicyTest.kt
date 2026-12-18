package com.android.purebilibili.feature.settings

import com.android.purebilibili.feature.home.components.FloatingBottomBarMode
import com.android.purebilibili.feature.home.components.shouldUsePlainMiuixFloatingBar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PluginCenterBottomDockPolicyTest {

    @Test
    fun retainsLiquidGlassModeAndAvoidsPlainMiuixFallbackWhenBackdropPaused() {
        val mode = resolvePluginCenterFloatingBottomBarMode(
            effectiveGlassEnabled = true,
            blurEnabled = false,
            hasBackdrop = false,
        )
        assertEquals(FloatingBottomBarMode.LiquidGlass, mode)
        assertFalse(
            shouldUsePlainMiuixFloatingBar(
                glassEnabled = true,
                blurEnabled = false,
            ),
        )
    }

    @Test
    fun keepsBlurAndNativeFallbacksUnchangedWhenGlassDisabled() {
        assertEquals(
            FloatingBottomBarMode.Blur,
            resolvePluginCenterFloatingBottomBarMode(
                effectiveGlassEnabled = false,
                blurEnabled = true,
                hasBackdrop = true,
            ),
        )
        assertEquals(
            FloatingBottomBarMode.None,
            resolvePluginCenterFloatingBottomBarMode(
                effectiveGlassEnabled = false,
                blurEnabled = true,
                hasBackdrop = false,
            ),
        )
        assertTrue(
            shouldUsePlainMiuixFloatingBar(
                glassEnabled = false,
                blurEnabled = false,
            ),
        )
    }
}
