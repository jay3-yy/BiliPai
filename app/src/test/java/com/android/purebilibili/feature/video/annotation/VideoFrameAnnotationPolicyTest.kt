package com.android.purebilibili.feature.video.annotation

import androidx.compose.ui.input.pointer.PointerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoFrameAnnotationPolicyTest {

    @Test
    fun pointerHoverPreviewActivatesOnlyForStylusOrMouseWhenIdle() {
        assertTrue(shouldActivatePointerHoverPreview(isStylusOrMouse = true, isSeekScrubbing = false, durationMs = 60_000L))
        assertFalse(shouldActivatePointerHoverPreview(isStylusOrMouse = false, isSeekScrubbing = false, durationMs = 60_000L))
        assertFalse(shouldActivatePointerHoverPreview(isStylusOrMouse = true, isSeekScrubbing = true, durationMs = 60_000L))
        assertFalse(shouldActivatePointerHoverPreview(isStylusOrMouse = true, isSeekScrubbing = false, durationMs = 0L))
    }

    @Test
    fun stylusPressureScaleClampsAndFallsBackToUnity() {
        assertEquals(1f, resolveStylusStrokeWidthScale(null), 0.001f)
        assertEquals(1f, resolveStylusStrokeWidthScale(0f), 0.001f)
        assertEquals(1f, resolveStylusStrokeWidthScale(Float.NaN), 0.001f)
        assertTrue(resolveStylusStrokeWidthScale(0.1f) < resolveStylusStrokeWidthScale(0.9f))
        assertEquals(1.55f, resolveStylusStrokeWidthScale(2.5f), 0.001f)
    }

    @Test
    fun segmentWidthReflectsPerSegmentPressureChanges() {
        val lightWidth = resolveAnnotationSegmentWidthPx(
            widthRatio = 0.011f,
            minSidePx = 1000f,
            startPressure = 0.1f,
            endPressure = 0.2f,
        )
        val heavyWidth = resolveAnnotationSegmentWidthPx(
            widthRatio = 0.011f,
            minSidePx = 1000f,
            startPressure = 0.9f,
            endPressure = 1.0f,
        )
        assertTrue(lightWidth < heavyWidth)
        assertTrue(lightWidth >= 2f)
    }

    @Test
    fun palmRejectionIgnoresTouchOnlyDuringStylusCooldown() {
        assertFalse(
            shouldIgnoreAnnotationTouchForPalmRejection(
                pointerType = PointerType.Touch,
                lastStylusActivityUptimeMs = 0L,
                nowUptimeMs = 5_000L,
            ),
        )
        assertTrue(
            shouldIgnoreAnnotationTouchForPalmRejection(
                pointerType = PointerType.Touch,
                lastStylusActivityUptimeMs = 4_000L,
                nowUptimeMs = 4_800L,
            ),
        )
        assertFalse(
            shouldIgnoreAnnotationTouchForPalmRejection(
                pointerType = PointerType.Touch,
                lastStylusActivityUptimeMs = 4_000L,
                nowUptimeMs = 6_000L,
            ),
        )
        assertFalse(
            shouldIgnoreAnnotationTouchForPalmRejection(
                pointerType = PointerType.Stylus,
                lastStylusActivityUptimeMs = 4_000L,
                nowUptimeMs = 4_100L,
            ),
        )
    }

    @Test
    fun eraserInputRecognizesEraserTipSideButtonAndToolbarMode() {
        assertTrue(
            isAnnotationEraserInput(
                pointerType = PointerType.Eraser,
                isStylusSideButtonPressed = false,
                eraserModeEnabled = false,
            ),
        )
        assertTrue(
            isAnnotationEraserInput(
                pointerType = PointerType.Stylus,
                isStylusSideButtonPressed = true,
                eraserModeEnabled = false,
            ),
        )
        assertTrue(
            isAnnotationEraserInput(
                pointerType = PointerType.Touch,
                isStylusSideButtonPressed = false,
                eraserModeEnabled = true,
            ),
        )
        assertFalse(
            isAnnotationEraserInput(
                pointerType = PointerType.Stylus,
                isStylusSideButtonPressed = false,
                eraserModeEnabled = false,
            ),
        )
    }

    @Test
    fun eraseStrokesRemovesOnlyIntersectingStroke() {
        val topStroke = VideoAnnotationStroke(
            colorArgb = 0xFFFF0000.toInt(),
            widthRatio = 0.011f,
            points = listOf(
                NormalizedStrokePoint(0.1f, 0.2f),
                NormalizedStrokePoint(0.9f, 0.2f),
            ),
        )
        val bottomStroke = VideoAnnotationStroke(
            colorArgb = 0xFF00FF00.toInt(),
            widthRatio = 0.011f,
            points = listOf(
                NormalizedStrokePoint(0.1f, 0.8f),
                NormalizedStrokePoint(0.9f, 0.8f),
            ),
        )
        val remaining = eraseStrokesIntersectingPoint(
            strokes = listOf(topStroke, bottomStroke),
            normalizedX = 0.5f,
            normalizedY = 0.21f,
        )
        assertEquals(listOf(bottomStroke), remaining)
    }
}
