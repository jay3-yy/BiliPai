package com.android.purebilibili.core.ui.liquidglass

import androidx.compose.ui.geometry.Rect
import com.android.purebilibili.core.ui.liquidglass.optical.UnifiedGlassLensSpec
import com.android.purebilibili.core.ui.liquidglass.optical.needsLensPass
import com.android.purebilibili.core.ui.liquidglass.optical.shadowPaddingPx
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.primitives.trackLensRequested
import com.android.purebilibili.core.ui.liquidglass.primitives.resolveTrackLensStrength
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LiquidGlassOpticalPolicyTest {
    private val bounds = Rect(0f, 0f, 240f, 48f)

    private fun lens(
        tier: GlassQualityTier,
        height: Float = 8f,
        amount: Float = 12f,
        mask: Boolean = false,
        rim: Float = 0f,
    ) = UnifiedGlassLensSpec(
        primaryBounds = bounds,
        primaryRadiusPx = 24f,
        refractionHeightPx = height,
        refractionAmountPx = amount,
        rimHighlightAlpha = rim,
        maskToShape = mask,
        qualityTier = tier,
    )

    @Test
    fun lightTierSkipsTheExpensiveRefractionShaderWhenNoVisibleLensRemains() {
        assertFalse(lens(GlassQualityTier.T1_LIGHT).needsLensPass())
        assertTrue(lens(GlassQualityTier.T2_FAST).needsLensPass())
        assertTrue(lens(GlassQualityTier.T1_LIGHT, mask = true).needsLensPass())
        assertTrue(lens(GlassQualityTier.T1_LIGHT, height = 0f, amount = 0f, rim = 0.1f).needsLensPass())
        assertFalse(lens(GlassQualityTier.T0_SAFE, mask = true, rim = 0.2f).needsLensPass())
    }

    @Test
    fun shadowPaddingOnlyExistsForTheFullResolutionMetaballMask() {
        val plain = lens(GlassQualityTier.T3_FULL).copy(
            sourceBounds = bounds,
            smoothBlendPx = 12f,
            shadowBlurPx = 12f,
            shadowOffsetYPx = 4f,
            shadowAlpha = 0.2f,
        )
        assertFalse(plain.shadowPaddingPx(2f) > 0f)
        assertTrue(plain.copy(maskToShape = true).shadowPaddingPx(2f) > 0f)
        assertFalse(plain.copy(maskToShape = true, sourceBounds = null).shadowPaddingPx(2f) > 0f)
    }

    @Test
    fun lensIsIdleOnlyAtARoundedRestPosition() {
        assertFalse(trackLensRequested(position = 1f, press = 0f, interacting = false))
        assertTrue(trackLensRequested(position = 1.1f, press = 0f, interacting = false))
        assertTrue(trackLensRequested(position = 1f, press = 0.02f, interacting = false))
        assertTrue(trackLensRequested(position = 1f, press = 0f, interacting = true))
        assertFalse(trackLensRequested(position = Float.NaN, press = Float.NaN, interacting = false))
        assertTrue(resolveTrackLensStrength(Float.NaN, Float.NaN) == 0f)
    }
}
