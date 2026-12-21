package com.android.purebilibili.feature.video.ambient

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerAmbientGlowPolicyTest {

    @Test fun fullscreenPillarboxSamplesFullHeightOuterEdgesMirroredOutward() {
        val video = Rect(200f, 0f, 1800f, 900f)
        val spread = AmbientGlowInsets(left = 250f, top = 0f, right = 250f, bottom = 0f)

        val regions = computeAmbientEdgeGeometries(video, spread, fullscreen = true)

        assertEquals(2, regions.size)
        val left = regions[0]
        val right = regions[1]
        assertEquals(Rect(-50f, 0f, 200f, 900f), left.bounds)
        assertEquals(0f, left.source.left)
        assertEquals(0f, left.source.top)
        assertEquals(1f, left.source.bottom)
        assertTrue(left.flipX)
        assertFalse(left.flipY)

        assertEquals(Rect(1800f, 0f, 2050f, 900f), right.bounds)
        assertEquals(1f, right.source.right)
        assertEquals(0f, right.source.top)
        assertEquals(1f, right.source.bottom)
        assertTrue(right.flipX)
        assertFalse(right.flipY)
    }

    @Test fun fullscreenLetterboxAndCornersShareExactBorderCoordinates() {
        val video = Rect(100f, 80f, 1100f, 680f)
        val spread = AmbientGlowInsets(left = 125f, top = 100f, right = 125f, bottom = 100f)

        val regions = computeAmbientEdgeGeometries(video, spread, fullscreen = true)

        assertEquals(8, regions.size)
        val top = regions.first { it.bounds == Rect(100f, -20f, 1100f, 80f) }
        val left = regions.first { it.bounds == Rect(-25f, 80f, 100f, 680f) }
        val topLeft = regions.first { it.bounds == Rect(-25f, -20f, 100f, 80f) }
        val bottomRight = regions.first { it.bounds == Rect(1100f, 680f, 1225f, 780f) }

        assertEquals(0f, top.source.left)
        assertEquals(1f, top.source.right)
        assertEquals(0f, top.source.top)
        assertFalse(top.flipX)
        assertTrue(top.flipY)

        assertEquals(left.source.right, topLeft.source.right)
        assertEquals(top.source.bottom, topLeft.source.bottom)
        assertTrue(topLeft.flipX && topLeft.flipY)
        assertEquals(1f, bottomRight.source.right)
        assertEquals(1f, bottomRight.source.bottom)
        assertTrue(bottomRight.flipX && bottomRight.flipY)
    }

    @Test fun inlineKeepsOriginalInwardStripsWithoutMirroring() {
        val video = Rect(40f, 40f, 1040f, 600f)
        val spread = AmbientGlowInsets(left = 30f, top = 30f, right = 30f, bottom = 0f)

        val regions = computeAmbientEdgeGeometries(video, spread, fullscreen = false)

        val left = regions.first { it.bounds == Rect(10f, 40f, 40f, 600f) }
        assertEquals(Rect(0.10f, 0.22f, 0.22f, 0.78f), left.source)
        assertFalse(left.flipX)
        assertFalse(left.flipY)
    }

    @Test fun transitionProgressStartsAtZeroForNewFrameAndNeverJumpsBackwards() {
        // First frame (no previous) renders immediately at full opacity without needing a future drawTime.
        assertEquals(
            1f,
            computeAmbientTransitionProgress(
                drawTimeMs = 1000L,
                frameAtMs = 1000L,
                transitionMs = 180L,
                hasPrevious = false,
                motionAllowed = true,
            ),
        )
        // Next frame arrives at 1125ms while drawTime is still at 1000ms (never in the future):
        // progress starts cleanly at 0f, then advances monotonically on VSync ticks.
        val p0 = computeAmbientTransitionProgress(
            drawTimeMs = 1000L,
            frameAtMs = 1125L,
            transitionMs = 180L,
            hasPrevious = true,
            motionAllowed = true,
        )
        val p1 = computeAmbientTransitionProgress(
            drawTimeMs = 1158L,
            frameAtMs = 1125L,
            transitionMs = 180L,
            hasPrevious = true,
            motionAllowed = true,
        )
        val p2 = computeAmbientTransitionProgress(
            drawTimeMs = 1305L,
            frameAtMs = 1125L,
            transitionMs = 180L,
            hasPrevious = true,
            motionAllowed = true,
        )
        assertEquals(0f, p0)
        assertTrue(p1 > p0 && p1 < 1f)
        assertEquals(1f, p2)
    }

    @Test fun reducedMotionSkipsCrossfadeAndFailureFadeImmediately() {
        assertEquals(
            1f,
            computeAmbientTransitionProgress(
                drawTimeMs = 1130L,
                frameAtMs = 1125L,
                transitionMs = 180L,
                hasPrevious = true,
                motionAllowed = false,
            ),
        )
        assertEquals(
            0f,
            computeAmbientFailureFactor(
                drawTimeMs = 1130L,
                failureFadeAtMs = 1125L,
                motionAllowed = false,
            ),
        )
        assertEquals(
            1f,
            computeAmbientFailureFactor(
                drawTimeMs = 1130L,
                failureFadeAtMs = null,
                motionAllowed = true,
            ),
        )
        assertEquals(
            0.5f,
            computeAmbientFailureFactor(
                drawTimeMs = 1225L,
                failureFadeAtMs = 1125L,
                motionAllowed = true,
            ),
            absoluteTolerance = 1e-4f,
        )
    }
}
