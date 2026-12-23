package com.android.purebilibili.core.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import com.android.purebilibili.core.ui.effect.LiquidLensEdgePull
import com.android.purebilibili.core.ui.liquidglass.primitives.scaledGlassOutline
import com.android.purebilibili.core.ui.liquidglass.primitives.setGlassRoundRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassContourTest {
    private val density = Density(1f)

    private fun Shape.contour(size: Size, direction: LayoutDirection = LayoutDirection.Ltr) =
        (createOutline(size, direction, density) as Outline.Generic).path

    @Test
    fun capsuleEndsRemainConvexAndWithinBoundsWhileResizing() {
        for (width in listOf(8f, 47.5f, 47.99f, 48.01f, 60f, 320f, 2048f)) {
            val size = Size(width, 48f)
            val path = GlassCapsuleShape.contour(size)
            assertTrue("width=$width", path.isConvex)
            assertEquals(Rect(0f, 0f, width, 48f), path.getBounds())
        }
        val square = Size(48f, 48f)
        assertEquals(
            CircleShape.createOutline(square, LayoutDirection.Ltr, density),
            GlassCapsuleShape.createOutline(square, LayoutDirection.Ltr, density),
        )
    }

    @Test
    fun horizontalCapsuleStartsBeyondTheCircularTangent() {
        val path = GlassCapsuleShape.contour(Size(240f, 48f))
        val measure = PathMeasure().apply { setPath(path, false) }
        val start = measure.getPosition(0f)
        assertTrue(start.x > 24f)
        assertEquals(0f, start.y, 0.001f)
        assertEquals(24f, AppShapes.transitionCornerRadiusPx(
            GlassCapsuleShape, Size(240f, 48f), LayoutDirection.Ltr, density,
        ), 0.001f)
    }

    @Test
    fun directionalCornersMirrorWithoutRoundingTheJoiningEdge() {
        val shape = RoundedCornerShape(topStart = 20.dp).withGlassCorners()
        val size = Size(160f, 64f)
        val measure = PathMeasure()
        measure.setPath(shape.contour(size), false)
        assertTrue(measure.getPosition(0f).x > 20f)
        measure.setPath(shape.contour(size, LayoutDirection.Rtl), false)
        assertEquals(0f, measure.getPosition(0f).x, 0.001f)
    }

    @Test
    fun viewportReuseClearsPreviousOffsetsAndKeepsSidePullInsideTheCornerTangents() {
        val path = androidx.compose.ui.graphics.Path()
        val rect = Rect(10f, 20f, 150f, 320f)
        path.setGlassRoundRect(rect, 32f, LiquidLensEdgePull(170f, 48f, 8f))
        assertEquals(rect, path.getBounds())
        val measure = PathMeasure().apply { setPath(path, false) }
        val leftAtPull = (0..512).map { measure.getPosition(it * measure.length / 512f) }
            .minBy { kotlin.math.abs(it.y - 170f) + if (it.x > 80f) 500f else 0f }
        assertEquals(18f, leftAtPull.x, 0.1f)
        val viewport = Rect(-4f, -9f, 180f, 57f)
        path.setGlassRoundRect(viewport, 24f)
        assertEquals(viewport, path.getBounds())
        path.setGlassRoundRect(Rect.Zero, 0f)
        assertTrue(path.isEmpty)
    }

    @Test
    fun inverseScaledTransitionKeepsTheScreenSpaceBounds() {
        val outline = scaledGlassOutline(240f, 80f, 20f, 16f, 0f, 0f, 2f, 0.5f)
        assertEquals(Rect(0f, 0f, 120f, 160f), (outline as Outline.Generic).path.getBounds())
    }
}
