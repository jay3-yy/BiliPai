package com.android.purebilibili.core.ui.popup

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.PathMeasure
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassFusionOutlineTest {
    @Test
    fun vectorStrokeTracksTheLocalFieldThroughFusionAndSettlement() {
        val cache = PopupSurfaceOutlineCache()
        val origin = Offset(32f, 56f)
        val body = Rect(80f, 160f, 320f, 440f)
        val frame = AppGlassPopupFrame(
            body, 36f, 1f, 1f, 0f,
            sourceRect = Rect(112f, 108f, 232f, 156f),
            surfaceBlend = 28f,
        )
        for (current in listOf(frame, frame.copy(sourceRect = null, surfaceBlend = 0f))) {
            val contour = cache.geometry(current, origin)
            val outline = cache.outline(current, origin, 1f) as Outline.Generic
            assertSame(outline, cache.outline(current.copy(contentAlpha = 0.5f), origin, 1f))
            val bounds = outline.path.getBounds()
            val source = current.sourceRect
            if (source != null) {
                assertEquals(source.top - origin.y, bounds.top, 0.25f)
            } else {
                assertEquals(body.translate(-origin), bounds)
            }
            val measure = PathMeasure().apply { setPath(outline.path, true) }
            assertTrue(measure.length > 0f)
            for (i in 0 until 512) {
                val point = measure.getPosition(measure.length * i / 512f)
                val error = abs(contour.distance(point.x, point.y))
                assertTrue("Distance at $point was $error px", error < 0.5f)
            }
        }
    }
}
