package com.android.purebilibili.feature.dynamic.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ZoomableImageScalePolicyTest {

    @Test
    fun fitImage_isCenteredInUntransformedViewport() {
        assertEquals(
            Rect(0f, 300f, 400f, 500f),
            resolveZoomableImageLocalDisplayRect(IntSize(1000, 500), IntSize(400, 800)),
        )
    }

    @Test
    fun zoomedImage_appliesOnlyItsOwnScaleAndPan() {
        assertEquals(
            Rect(-190f, 170f, 610f, 570f),
            resolveZoomableImageLocalDisplayRect(
                imageSize = IntSize(1000, 500),
                containerSize = IntSize(400, 800),
                scale = 2f,
                offsetX = 10f,
                offsetY = -30f,
            ),
        )
    }

    @Test
    fun localDisplayRect_waitsForValidImageAndViewportSizes() {
        assertNull(resolveZoomableImageLocalDisplayRect(IntSize.Zero, IntSize(400, 800)))
        assertNull(resolveZoomableImageLocalDisplayRect(IntSize(1000, 500), IntSize.Zero))
        assertNull(resolveZoomableImageLocalDisplayRect(IntSize(0, 500), IntSize(400, 800)))
    }

    @Test
    fun regularImage_keepsExistingZoomLevels() {
        val limits = resolveZoomableImageScaleLimits(
            imageWidth = 1920,
            imageHeight = 1080,
            containerWidth = 390,
            containerHeight = 844
        )

        assertEquals(2.5f, limits.doubleTapScale)
        assertEquals(5f, limits.maxScale)
    }

    @Test
    fun tallImage_canFillViewportWidthAndZoomFurther() {
        val limits = resolveZoomableImageScaleLimits(
            imageWidth = 1000,
            imageHeight = 20_000,
            containerWidth = 390,
            containerHeight = 844
        )

        assertTrue(limits.doubleTapScale > 9f)
        assertTrue(limits.maxScale >= limits.doubleTapScale * 2f)
    }

    @Test
    fun wideImage_canFillViewportHeightAndZoomFurther() {
        val limits = resolveZoomableImageScaleLimits(
            imageWidth = 20_000,
            imageHeight = 1000,
            containerWidth = 844,
            containerHeight = 390
        )

        assertTrue(limits.doubleTapScale > 9f)
        assertTrue(limits.maxScale >= limits.doubleTapScale * 2f)
    }

    @Test
    fun extremeAspectRatio_detectsTallAndWideImages() {
        assertTrue(isExtremeAspectRatio(imageWidth = 1000, imageHeight = 4000))
        assertTrue(isExtremeAspectRatio(imageWidth = 4000, imageHeight = 1000))
        assertFalse(isExtremeAspectRatio(imageWidth = 1000, imageHeight = 3000))
    }

    @Test
    fun rubberBandScaleAndPan_approachAsymptotesWithoutHardClampAndReturnCleanly() {
        val under = resolveZoomableRubberBandScale(oldScale = 1f, rawScale = 0.5f, maxScale = 4f, allowRubberBand = true)
        assertTrue(under > 0.82f && under < 1f)
        val over = resolveZoomableRubberBandScale(oldScale = 4f, rawScale = 6f, maxScale = 4f, allowRubberBand = true)
        assertTrue(over > 4f && over < 4f * 1.18f)
        assertEquals(1f, resolveZoomableRubberBandScale(oldScale = 1f, rawScale = 0.5f, maxScale = 4f, allowRubberBand = false))

        val stretched = resolveZoomableRubberBandPan(current = 100f, delta = 80f, limit = 100f, maxOverPanPx = 72f)
        assertTrue(stretched > 100f && stretched < 172f)
        val unwound = resolveZoomableRubberBandPan(current = stretched, delta = -120f, limit = 100f, maxOverPanPx = 72f)
        assertEquals(60f, unwound, 0.05f)
    }

    @Test
    fun doubleTapDragScale_zoomsInDownwardAndOutUpwardWithRubberBandBounds() {
        val zoomedIn = resolveZoomableDoubleTapDragScale(
            baseScale = 1f,
            totalDragYPx = 180f,
            density = 1f,
            maxScale = 5f,
        )
        assertTrue(zoomedIn > 2.5f && zoomedIn < 3.0f, "180dp downward drag should scale ~e (~2.72x): $zoomedIn")

        val zoomedOut = resolveZoomableDoubleTapDragScale(
            baseScale = 3f,
            totalDragYPx = -180f,
            density = 1f,
            maxScale = 5f,
        )
        assertTrue(zoomedOut > 1.0f && zoomedOut < 1.2f, "180dp upward drag from 3x should scale down smoothly: $zoomedOut")

        val overMax = resolveZoomableDoubleTapDragScale(
            baseScale = 4f,
            totalDragYPx = 600f,
            density = 1f,
            maxScale = 5f,
        )
        assertTrue(overMax > 5f && overMax < 5f * 1.18f, "over-zoom should respect rubber-band ceiling: $overMax")
    }

    @Test
    fun edgePagerHandoff_triggersOnlyWhenOverPanExceedsThresholdTowardAvailablePage() {
        // At right edge (offsetX = -panLimitX - 45), pushing left toward available next page -> +1.
        assertEquals(
            1,
            resolveZoomableEdgePagerHandoffDirection(
                offsetX = -145f,
                panLimitX = 100f,
                deltaX = -12f,
                deltaY = 2f,
                handoffOverPanPx = 42f,
                hasPreviousPage = true,
                hasNextPage = true,
            ),
        )
        // At left edge (offsetX = +panLimitX + 45), pushing right toward available previous page -> -1.
        assertEquals(
            -1,
            resolveZoomableEdgePagerHandoffDirection(
                offsetX = 145f,
                panLimitX = 100f,
                deltaX = 12f,
                deltaY = -2f,
                handoffOverPanPx = 42f,
                hasPreviousPage = true,
                hasNextPage = true,
            ),
        )
        // Missing adjacent page never flips.
        assertEquals(
            0,
            resolveZoomableEdgePagerHandoffDirection(
                offsetX = -145f,
                panLimitX = 100f,
                deltaX = -12f,
                deltaY = 0f,
                handoffOverPanPx = 42f,
                hasPreviousPage = true,
                hasNextPage = false,
            ),
        )
        // Below threshold or vertical-dominant drag stays inside image pan.
        assertEquals(
            0,
            resolveZoomableEdgePagerHandoffDirection(
                offsetX = -130f,
                panLimitX = 100f,
                deltaX = -12f,
                deltaY = 0f,
                handoffOverPanPx = 42f,
                hasPreviousPage = true,
                hasNextPage = true,
            ),
        )
        assertEquals(
            0,
            resolveZoomableEdgePagerHandoffDirection(
                offsetX = -150f,
                panLimitX = 100f,
                deltaX = -8f,
                deltaY = 10f,
                handoffOverPanPx = 42f,
                hasPreviousPage = true,
                hasNextPage = true,
            ),
        )
    }
}
