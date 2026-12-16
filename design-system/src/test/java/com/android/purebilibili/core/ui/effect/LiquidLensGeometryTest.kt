package com.android.purebilibili.core.ui.effect

import com.android.purebilibili.core.ui.adaptive.DeviceThermalTier
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiquidLensGeometryTest {
    @Test
    fun lightAndSafeTiersSkipTheLensShaderWithoutChangingOtherThermalFallbacks() {
        assertTrue(shouldRunLiquidLens(8f, 12f, GlassQualityTier.T3_FULL))
        assertTrue(shouldRunLiquidLens(8f, 12f, GlassQualityTier.T2_FAST))
        assertFalse(shouldRunLiquidLens(8f, 12f, GlassQualityTier.T1_LIGHT))
        assertFalse(shouldRunLiquidLens(8f, 12f, GlassQualityTier.T0_SAFE))
        assertFalse(shouldRunLiquidLens(0f, 12f, GlassQualityTier.T3_FULL))
        assertFalse(shouldRunLiquidLens(8f, 0f, null))
    }

    @Test
    fun explicitQualityTierOwnsDispersionWhileLegacyCallersStillFollowThermalTier() {
        assertTrue(shouldUseFastLiquidLensDispersion(GlassQualityTier.T2_FAST, DeviceThermalTier.NORMAL))
        assertFalse(shouldUseFastLiquidLensDispersion(GlassQualityTier.T3_FULL, DeviceThermalTier.ELEVATED))
        assertTrue(shouldUseFastLiquidLensDispersion(null, DeviceThermalTier.ELEVATED))
        assertFalse(shouldUseFastLiquidLensDispersion(null, DeviceThermalTier.NORMAL))
        assertTrue(
            shouldUseFastLiquidLensDispersion(
                GlassQualityTier.T3_FULL,
                DeviceThermalTier.NORMAL,
                preferFastDispersion = true,
            ),
        )
    }

    @Test
    fun imperceptibleDispersionValuesStayOnSingleTapRefraction() {
        assertFalse(isLiquidLensDispersionEnabled(0f))
        assertFalse(isLiquidLensDispersionEnabled(0.00193f))
        assertFalse(isLiquidLensDispersionEnabled(0.01f))
        assertFalse(isLiquidLensDispersionEnabled(Float.NaN))
        assertTrue(isLiquidLensDispersionEnabled(0.02f))
        assertTrue(isLiquidLensDispersionEnabled(0.5f))
    }

    @Test
    fun smallConfiguredRefractionIsPreservedAndVerticalCapsulesUseTheirWidth() {
        assertEquals(8f, resolveLiquidLensRefractionHeight(8f, 260f, 46f))
        assertEquals(23f, resolveLiquidLensRefractionHeight(24f, 46f, 260f))
    }

    @Test
    fun refractionStaysOutsideCenterThroughoutCapsuleCollapse() {
        val collapsedSizes = listOf(46f to 23f, 42f to 21f, 32f to 16f, 16f to 8f, 1f to 0.5f, 0f to 0f)
        for ((shortSide, expectedBand) in collapsedSizes) {
            assertEquals(expectedBand, resolveLiquidLensRefractionHeight(24f, 260f, shortSide))
        }
    }
}
