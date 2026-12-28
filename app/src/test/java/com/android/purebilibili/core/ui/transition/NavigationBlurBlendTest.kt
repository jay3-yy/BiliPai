package com.android.purebilibili.core.ui.transition

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.ui.adaptive.MotionTier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigationBlurBlendTest {
    @Test
    fun smallRadiusPreviewUsesHalfSizeUntilTheFinalTwoPixels() {
        val viewport = Size(1081f, 2401f)
        val scales = listOf(8f, 6f, 2.5f, 2f, 1f, 2f, 2.5f, 6f, 8f).map {
            navigationBlurRasterScale(it, viewport, preview = true)
        }
        assertEquals(listOf(0.5f, 0.5f, 0.5f, 1f, 1f, 1f, 0.5f, 0.5f, 0.5f), scales)
        assertEquals(1f, navigationBlurRasterScale(6f, viewport, preview = false))
    }

    @Test
    fun lockedDownsampledPreviewFadesSmoothlyIntoClearTailWithoutResolutionSnap() {
        assertEquals(1f, resolveNavigationBlurDisplayAlpha(1f, radiusPx = 12f, fineRadiusSteps = true, rasterScale = 0.5f))
        assertEquals(1f, resolveNavigationBlurDisplayAlpha(1f, radiusPx = 3f, fineRadiusSteps = true, rasterScale = 0.5f))
        val mid = resolveNavigationBlurDisplayAlpha(1f, radiusPx = 1.5f, fineRadiusSteps = true, rasterScale = 0.5f)
        assertEquals(0.5f, mid, 0.001f)
        assertEquals(0f, resolveNavigationBlurDisplayAlpha(1f, radiusPx = 0f, fineRadiusSteps = true, rasterScale = 0.5f))
        // Full-res or non-preview keeps original alpha unchanged.
        assertEquals(1f, resolveNavigationBlurDisplayAlpha(1f, radiusPx = 1.5f, fineRadiusSteps = true, rasterScale = 1f))
        assertEquals(1f, resolveNavigationBlurDisplayAlpha(1f, radiusPx = 1.5f, fineRadiusSteps = false, rasterScale = 0.5f))
    }

    @Test
    fun freeDragShrinksTheRadiusAndOnlyFadesBelowOnePixel() {
        fun at(step: Int) = resolveQuantizedNavigationBlurBlendFrame(
            progress = step / 108f, density = 3f, sdkInt = 35, fineRadiusSteps = true,
        )
        val frames = (108 downTo 0).map { at(it) }
        assertEquals(54f, frames.first().radiusPx)
        assertEquals(27f, at(54).radiusPx)
        assertEquals(26.5f, at(53).radiusPx)
        assertEquals(1f, at(2).radiusPx)
        assertTrue(frames.dropLast(2).all { it.alpha == 1f })
        assertTrue(at(1).alpha in 0.49f..0.51f)
        assertEquals(0f, frames.last().radiusPx)
        assertEquals(0f, frames.last().alpha)
        assertTrue(frames.zipWithNext().all { (a, b) -> a.radiusPx >= b.radiusPx })
        assertEquals(frames.reversed(), (0..108).map { at(it) })
    }

    @Test
    fun subtleBlurReversesWithTheSamePivotAndReachesTheConfiguredPeak() {
        val pivot = androidx.compose.ui.geometry.Offset(0.15f, 0.8f)
        fun at(progress: Float) = resolveQuantizedNavigationBlurBlendFrame(
            progress, density = 3f, sdkInt = 35, radiusScale = 0.55f, pivotFraction = pivot,
        )
        val frames = (0..120).map { at(it / 120f) }
        assertEquals(54f * 0.55f, frames.last().radiusPx, 0.001f)
        assertTrue(frames.all { it.pivotFraction == pivot })
        assertTrue(frames.zipWithNext().all { (a, b) -> a.radiusPx <= b.radiusPx && a.alpha <= b.alpha })
        assertEquals(frames.reversed(), (120 downTo 0).map { at(it / 120f) })
    }

    @Test
    fun downsampledNavigationCoversTheSameViewportWhenReversingAcrossBlurLevels() {
        for (viewport in listOf(Size(1081f, 2401f), Size(2561f, 1601f), Size(3001f, 2001f), Size(613f, 1019f))) {
            for (radius in listOf(4f, 8f, 12f, 24f, 12f, 8f, 4f)) {
                val target = NavigationBlurRaster(viewport, resolveVideoCardBlurRasterScale(radius, viewport))
                assertEquals(viewport.width, target.size.width / target.scaleX, 0.001f)
                assertEquals(viewport.height, target.size.height / target.scaleY, 0.001f)
                if (radius <= 6f) {
                    assertEquals(IntSize(viewport.width.toInt(), viewport.height.toInt()), target.size)
                } else {
                    assertTrue(target.size.width <= (viewport.width.toInt() + 1) / 2)
                    assertTrue(target.size.height <= (viewport.height.toInt() + 1) / 2)
                }
            }
        }
    }

    @Test
    fun coveredPageProgressNeverReversesBlurOrExceedsItsBudget() {
        for (density in listOf(1f, 2.625f, 3f, 4f, 5f)) {
            for (light in listOf(false, true)) {
                var previous = 0f
                for (step in 0..200) {
                    val frame = resolveQuantizedNavigationBlurBlendFrame(
                        progress = step / 200f, density = density, isLightBackground = light, sdkInt = 35,
                    )
                    assertTrue(frame.radiusPx in previous..72f)
                    assertTrue(frame.alpha in 0f..1f)
                    previous = frame.radiusPx
                }
            }
        }
    }

    @Test
    fun smallGestureChangesVaryBlendContinuouslyWithoutChangingEffectRadius() {
        for (light in listOf(false, true)) {
            val full = resolveNavigationBlurBlendFrame(1f, isLightBackground = light, sdkInt = 35)
            assertTrue(full.radiusPx > 0f)
            assertEquals(1f, full.alpha)
            // 细小手势变化直接改变混合权重，不再等待半径跨过量化阈值。
            val before = resolveNavigationBlurBlendFrame(0.0714f, isLightBackground = light, sdkInt = 35)
            val after = resolveNavigationBlurBlendFrame(0.0715f, isLightBackground = light, sdkInt = 35)
            assertEquals(0.0001f, after.alpha - before.alpha, 0.000001f)
            assertEquals(full.radiusPx, before.radiusPx)
            assertEquals(full.radiusPx, after.radiusPx)
            assertEquals(0f, resolveNavigationBlurBlendFrame(0f, isLightBackground = light, sdkInt = 35).alpha)
        }
    }

    @Test
    fun reducedMotionAndOlderSystemsKeepTheClearPathAndOvershootStaysBounded() {
        for (frame in listOf(
            resolveNavigationBlurBlendFrame(1f, motionTier = MotionTier.Reduced, sdkInt = 35),
            resolveNavigationBlurBlendFrame(1f, sdkInt = 30),
            resolveNavigationBlurBlendFrame(-0.1f, sdkInt = 35),
        )) {
            assertEquals(0f, frame.alpha)
            assertEquals(0f, frame.radiusPx)
        }
        assertEquals(1f, resolveNavigationBlurBlendFrame(1.1f, sdkInt = 35).alpha)
    }

    @Test
    fun quantizedNavigationBlurScalesWithDensityAndKeepsFullOpacityAboveMinimumStep() {
        val density = 3f
        val midDark = resolveQuantizedNavigationBlurBlendFrame(
            progress = 0.8f,
            density = density,
            isLightBackground = false,
            sdkInt = 35,
        )
        assertEquals(1f, midDark.alpha)
        assertEquals(42f, midDark.radiusPx)

        val fullDark = resolveQuantizedNavigationBlurBlendFrame(
            progress = 1f,
            density = density,
            isLightBackground = false,
            sdkInt = 35,
        )
        assertEquals(1f, fullDark.alpha)
        assertEquals(54f, fullDark.radiusPx)

        val tail = resolveQuantizedNavigationBlurBlendFrame(
            progress = 0.05f,
            density = density,
            isLightBackground = false,
            sdkInt = 35,
        )
        assertEquals(6f, tail.radiusPx)
        assertTrue(tail.alpha in 0.4f..0.5f)

        val reduced = resolveQuantizedNavigationBlurBlendFrame(
            progress = 0.8f,
            density = density,
            motionTier = MotionTier.Reduced,
            sdkInt = 35,
        )
        assertEquals(0f, reduced.alpha)
        assertEquals(0f, reduced.radiusPx)
    }

    @Test
    fun opaqueMidFlightFrozenSourceSkipsRedundantRecordingUntilTailOrViewportChange() {
        // Default live mode always records.
        assertTrue(
            shouldRecordNavigationBlurSourceFrame(
                hasSourceSnapshot = true,
                hasFullAlphaSnapshot = true,
                frameAlpha = 1f,
                viewportChanged = false,
                freezeOpaqueSource = false,
            ),
        )
        // First opaque frame records once.
        assertTrue(
            shouldRecordNavigationBlurSourceFrame(
                hasSourceSnapshot = false,
                hasFullAlphaSnapshot = false,
                frameAlpha = 1f,
                viewportChanged = false,
                freezeOpaqueSource = true,
            ),
        )
        // Subsequent full-alpha frames skip re-recording while viewport is unchanged.
        assertFalse(
            shouldRecordNavigationBlurSourceFrame(
                hasSourceSnapshot = true,
                hasFullAlphaSnapshot = true,
                frameAlpha = 1f,
                viewportChanged = false,
                freezeOpaqueSource = true,
            ),
        )
        // Viewport resize invalidates frozen snapshot.
        assertTrue(
            shouldRecordNavigationBlurSourceFrame(
                hasSourceSnapshot = true,
                hasFullAlphaSnapshot = true,
                frameAlpha = 1f,
                viewportChanged = true,
                freezeOpaqueSource = true,
            ),
        )
        // Near-clear reveal tail refreshes live content for normal transitions.
        assertTrue(
            shouldRecordNavigationBlurSourceFrame(
                hasSourceSnapshot = true,
                hasFullAlphaSnapshot = true,
                frameAlpha = 0.65f,
                viewportChanged = false,
                freezeOpaqueSource = true,
            ),
        )
        // Free-drag preview keeps reusing the first snapshot even in the sub-pixel reveal tail
        // until the viewport resizes.
        assertFalse(
            shouldRecordNavigationBlurSourceFrame(
                hasSourceSnapshot = true,
                hasFullAlphaSnapshot = false,
                frameAlpha = 0.50f,
                viewportChanged = false,
                freezeOpaqueSource = true,
                freezeDuringPreview = true,
            ),
        )
        assertTrue(
            shouldRecordNavigationBlurSourceFrame(
                hasSourceSnapshot = true,
                hasFullAlphaSnapshot = true,
                frameAlpha = 0.50f,
                viewportChanged = true,
                freezeOpaqueSource = true,
                freezeDuringPreview = true,
            ),
        )
    }

    @Test
    fun blurRegistryReleasesActiveHandlesAndIgnoresUnregisteredOnes() {
        var activeReleases = 0
        var removedReleases = 0
        val active = NavigationBlurBlendReleaseHandle { activeReleases++ }
        val removed = NavigationBlurBlendReleaseHandle { removedReleases++ }

        NavigationBlurBlendRegistry.register(active)
        NavigationBlurBlendRegistry.register(removed)
        try {
            NavigationBlurBlendRegistry.releaseAll()
            assertEquals(1, activeReleases)
            assertEquals(1, removedReleases)

            NavigationBlurBlendRegistry.unregister(removed)
            NavigationBlurBlendRegistry.releaseAll()
            assertEquals(2, activeReleases)
            assertEquals(1, removedReleases)
        } finally {
            NavigationBlurBlendRegistry.unregister(active)
            NavigationBlurBlendRegistry.unregister(removed)
        }
    }

    @Test
    fun effectRadiusPreservesNearClearPrecisionAndQuantizesHeavyBlurToHalfTexel() {
        // Near-clear tail (effectRadius <= 3px) stays exact for smooth reveal.
        assertEquals(0f, resolveNavigationBlurEffectRadius(0f, 0.5f))
        assertEquals(0f, resolveNavigationBlurEffectRadius(Float.NaN, 0.5f))
        assertEquals(1.25f, resolveNavigationBlurEffectRadius(2.5f, 0.5f), 0.0001f)
        assertEquals(2.75f, resolveNavigationBlurEffectRadius(5.5f, 0.5f), 0.0001f)
        assertEquals(3f, resolveNavigationBlurEffectRadius(6f, 0.5f), 0.0001f)

        // Heavy blur on 0.5x / 0.33x downsampled textures quantizes to 0.5-texel steps
        // monotonically while cutting redundant RenderEffect churn.
        for (rasterScale in listOf(0.5f, 0.375f, 0.33f)) {
            val radii = (1..108).map { step ->
                resolveNavigationBlurEffectRadius(step * 0.5f, rasterScale)
            }
            assertTrue(radii.zipWithNext().all { (a, b) -> a <= b }, "monotonic for $rasterScale")
            val heavyDistinct = (13..108).map { step ->
                resolveNavigationBlurEffectRadius(step * 0.5f, rasterScale)
            }.toSet().size
            assertTrue(heavyDistinct < 60, "expected reduced distinct radii for $rasterScale, got $heavyDistinct")
        }
    }

    @Test
    fun blurLayersStayWarmAcrossClearEdgeWhileSessionAliveAndReleaseOnSettle() {
        // Active blur never releases while visible.
        assertFalse(
            shouldReleaseNavigationBlurLayers(
                useBlur = true,
                settledCovered = false,
                keepSessionAlive = true,
            ),
        )
        // Dipping into clear edge during active gesture keeps snapshots warm for reversal.
        assertFalse(
            shouldReleaseNavigationBlurLayers(
                useBlur = false,
                settledCovered = false,
                keepSessionAlive = true,
            ),
        )
        // Settling in clear state releases immediately.
        assertTrue(
            shouldReleaseNavigationBlurLayers(
                useBlur = false,
                settledCovered = false,
                keepSessionAlive = false,
            ),
        )
        // Settled covered always releases regardless of flags.
        assertTrue(
            shouldReleaseNavigationBlurLayers(
                useBlur = false,
                settledCovered = true,
                keepSessionAlive = true,
            ),
        )
        assertTrue(
            shouldReleaseNavigationBlurLayers(
                useBlur = true,
                settledCovered = true,
                keepSessionAlive = false,
            ),
        )
    }
}
