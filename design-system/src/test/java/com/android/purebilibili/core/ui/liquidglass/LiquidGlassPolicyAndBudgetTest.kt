package com.android.purebilibili.core.ui.liquidglass

import com.android.purebilibili.core.ui.AppLiquidGlassScene
import com.android.purebilibili.core.ui.AppLiquidGlassSettings
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.adaptive.DeviceThermalTier
import com.android.purebilibili.core.ui.liquidglass.backdrop.BackdropRecordingController
import com.android.purebilibili.core.ui.liquidglass.physics.SlotWidthMode
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.policy.LIQUID_GLASS_MIN_SDK_INT
import com.android.purebilibili.core.ui.liquidglass.policy.resolveGlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.policy.resolveGlassSlotWidthMode
import com.android.purebilibili.core.ui.liquidglass.policy.resolveLiquidGlassDecision
import com.android.purebilibili.core.ui.liquidglass.policy.resolveSceneGlassEnabled
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LiquidGlassPolicyAndBudgetTest {

    @Test
    fun `reduce motion keeps glass surface enabled while turning off motion and elastic style`() {
        val decision = resolveLiquidGlassDecision(
            sdkInt = LIQUID_GLASS_MIN_SDK_INT,
            liquidGlassEnabled = true,
            sceneEnabled = true,
            componentMotionEnabled = true,
            systemReduceMotion = true,
            elasticStyle = true,
            dynamicLengthEnabled = true,
        )
        assertTrue(decision.useGlassSurface)
        assertFalse(decision.motionEnabled)
        assertFalse(decision.elasticStyle)
        assertTrue(decision.dynamicIndicatorLength)
    }

    @Test
    fun `sdk below Android 13 disables glass surface and dynamic glass length`() {
        val decision = resolveLiquidGlassDecision(
            sdkInt = LIQUID_GLASS_MIN_SDK_INT - 1,
            liquidGlassEnabled = true,
            sceneEnabled = true,
            dynamicLengthEnabled = true,
        )
        assertFalse(decision.useGlassSurface)
        assertFalse(decision.dynamicIndicatorLength)
    }

    @Test
    fun `slot width mode selects variable only for pure text glass tabs with dynamic length enabled`() {
        assertEquals(
            SlotWidthMode.VARIABLE,
            resolveGlassSlotWidthMode(
                useGlassSurface = true,
                dynamicLengthEnabled = true,
                forceEqualWidth = false,
                hasFixedIconLayout = false,
            ),
        )
        assertEquals(
            SlotWidthMode.EQUAL,
            resolveGlassSlotWidthMode(
                useGlassSurface = true,
                dynamicLengthEnabled = false,
                forceEqualWidth = false,
                hasFixedIconLayout = false,
            ),
        )
        assertEquals(
            SlotWidthMode.EQUAL,
            resolveGlassSlotWidthMode(
                useGlassSurface = true,
                dynamicLengthEnabled = true,
                forceEqualWidth = true,
                hasFixedIconLayout = false,
            ),
        )
        assertEquals(
            SlotWidthMode.EQUAL,
            resolveGlassSlotWidthMode(
                useGlassSurface = true,
                dynamicLengthEnabled = true,
                forceEqualWidth = false,
                hasFixedIconLayout = true,
            ),
        )
        assertEquals(
            SlotWidthMode.EQUAL,
            resolveGlassSlotWidthMode(
                useGlassSurface = false,
                dynamicLengthEnabled = true,
                forceEqualWidth = false,
                hasFixedIconLayout = false,
            ),
        )
    }

    @Test
    fun `scene switches isolate player popup and now playing independently`() {
        val config = AppThemeConfig(
            liquidGlassEnabled = true,
            playerGlassEnabled = false,
            popupGlassEnabled = true,
            nowPlayingGlassEnabled = false,
        )
        val settings = AppLiquidGlassSettings().withEnabled(AppLiquidGlassScene.HOME_SEARCH, false)
        assertFalse(resolveSceneGlassEnabled(config, settings, AppLiquidGlassScene.PLAYER_CONTROLS))
        assertTrue(resolveSceneGlassEnabled(config, settings, AppLiquidGlassScene.MENUS_DIALOGS))
        assertFalse(resolveSceneGlassEnabled(config, settings, AppLiquidGlassScene.NOW_PLAYING))
        assertFalse(resolveSceneGlassEnabled(config, settings, AppLiquidGlassScene.HOME_SEARCH))
        assertTrue(resolveSceneGlassEnabled(config, settings, AppLiquidGlassScene.BOTTOM_DOCK))
    }

    @Test
    fun `quality tier degrades monotonically from T3 full to T0 safe`() {
        assertEquals(
            GlassQualityTier.T3_FULL,
            resolveGlassQualityTier(
                runtimeShaderSupported = true,
                lowBlurBudgetForced = false,
                thermalTier = DeviceThermalTier.NORMAL,
            ),
        )
        assertEquals(
            GlassQualityTier.T2_FAST,
            resolveGlassQualityTier(
                runtimeShaderSupported = true,
                lowBlurBudgetForced = false,
                thermalTier = DeviceThermalTier.ELEVATED,
            ),
        )
        assertEquals(
            GlassQualityTier.T1_LIGHT,
            resolveGlassQualityTier(
                runtimeShaderSupported = true,
                lowBlurBudgetForced = true,
                thermalTier = DeviceThermalTier.NORMAL,
            ),
        )
        assertEquals(
            GlassQualityTier.T0_SAFE,
            resolveGlassQualityTier(
                runtimeShaderSupported = true,
                lowBlurBudgetForced = false,
                thermalTier = DeviceThermalTier.CRITICAL,
            ),
        )
        assertEquals(
            GlassQualityTier.T0_SAFE,
            resolveGlassQualityTier(
                runtimeShaderSupported = true,
                lowBlurBudgetForced = false,
                thermalTier = DeviceThermalTier.NORMAL,
                foldablePaused = true,
            ),
        )
        assertEquals(
            GlassQualityTier.T0_SAFE,
            resolveGlassQualityTier(
                runtimeShaderSupported = true,
                lowBlurBudgetForced = false,
                thermalTier = DeviceThermalTier.NORMAL,
                transitionSafe = false,
            ),
        )
    }

    @Test
    fun `backdrop recording controller stops immediately when last consumer releases or tier hits T0`() {
        val controller = BackdropRecordingController(drawContentToScreen = true)
        val c1 = Any()
        val c2 = Any()
        assertFalse(controller.shouldRecord)

        controller.acquire(c1)
        controller.acquire(c2)
        assertEquals(2, controller.activeConsumerCount)
        assertTrue(controller.shouldRecord)

        controller.release(c1)
        assertEquals(1, controller.activeConsumerCount)
        assertTrue(controller.shouldRecord)

        controller.updateEnvironment(
            recordingAllowed = true,
            foldablePaused = false,
            qualityTier = GlassQualityTier.T0_SAFE,
        )
        assertFalse(controller.shouldRecord)

        controller.updateEnvironment(
            recordingAllowed = true,
            foldablePaused = false,
            qualityTier = GlassQualityTier.T2_FAST,
        )
        assertTrue(controller.shouldRecord)

        controller.release(c2)
        assertEquals(0, controller.activeConsumerCount)
        assertFalse(controller.shouldRecord)
    }

    @Test
    fun `hidden label capture stays active during foldable screen backdrop pause`() {
        val hiddenCapture = BackdropRecordingController(drawContentToScreen = false)
        hiddenCapture.acquire(Any())
        hiddenCapture.updateEnvironment(
            recordingAllowed = true,
            foldablePaused = true,
            qualityTier = GlassQualityTier.T3_FULL,
        )
        assertTrue(hiddenCapture.shouldRecord)
    }
}
