package com.android.purebilibili.core.ui.liquidglass.optical

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleRectShape
import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.liquidglass.primitives.glassVerticalCornerSpan
import kotlin.test.assertSame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GlassOpticalGeometryTest {
    private val density = Density(2f)

    @Test
    fun movingLensAndRimUseTheSameLocalProfileAcrossRotations() {
        for (size in listOf(Size(160f, 40f), Size(40f, 160f), Size(40f, 40f))) {
            val rect = Rect(17.5f, 13f, 17.5f + size.width, 13f + size.height)
            val lens = assertNotNull(GlassCapsuleRectShape(rect).glassGeometry(size, LayoutDirection.Ltr, density))
            val rim = assertNotNull(GlassCapsuleShape.glassGeometry(size, LayoutDirection.Ltr, density))
            assertEquals(lens.topLeft, rim.topLeft)
            assertEquals(size.width > size.height, rim.topLeft.smoothingX > 0f)
            assertEquals(size.height > size.width, rim.topLeft.smoothingY > 0f)
            assertEquals(20f, rim.topLeft.radius)
        }
    }

    @Test
    fun asymmetricGlassUsesNormalizedPhysicalCornersAndSquareJoins() {
        val shape = RoundedCornerShape(topStart = 30.dp, bottomStart = 10.dp).withGlassCorners()
        val size = Size(180f, 48f)
        val ltr = assertNotNull(shape.glassGeometry(size, LayoutDirection.Ltr, density))
        val rtl = assertNotNull(shape.glassGeometry(size, LayoutDirection.Rtl, density))
        assertEquals(24f, ltr.topLeft.radius)
        assertEquals(12f, ltr.bottomLeft.radius)
        assertEquals(0f, ltr.topRight.width)
        assertEquals(ltr.topLeft, rtl.topRight)
        assertEquals(ltr.bottomLeft, rtl.bottomRight)
        assertTrue(rtl.bottomRight.smoothingY > 0f)
    }

    @Test
    fun ordinaryShapesAndEmptyBoundsDoNotInheritThePreviousGlassProfile() {
        val size = Size(240f, 40f)
        assertNotNull(GlassCapsuleShape.glassGeometry(size, LayoutDirection.Ltr, density))
        assertNull(CircleShape.glassGeometry(size, LayoutDirection.Ltr, density))
        assertNull(GlassCapsuleShape.glassGeometry(Size.Zero, LayoutDirection.Rtl, density))
    }

    @Test
    fun glassConversionPreservesThemeRadiiAndLeavesDisabledScenesAlone() {
        for (style in listOf(AppUiStyle.MATERIAL3, AppUiStyle.MIUIX)) {
            val original = AppShapes.resolveContainerShape(ContainerLevel.Card, style, false)
            assertSame(original, original.withGlassCorners(false))
            val glass = original.withGlassCorners()
            assertSame(glass, glass.withGlassCorners())
            val size = Size(360f, 180f)
            val expected = AppShapes.transitionCornerRadiusPx(original, size, LayoutDirection.Ltr, density)
            assertEquals(expected, assertNotNull(glass.glassGeometry(size, LayoutDirection.Ltr, density)).topLeft.radius)
        }
    }

    @Test
    fun sidePullStopsAtTheVerticalTangentOfTheLens() {
        for (size in listOf(Size(240f, 60f), Size(60f, 240f), Size(64f, 64f))) {
            val rect = Rect(20f, 10f, 20f + size.width, 10f + size.height)
            val lens = assertNotNull(GlassCapsuleShape.glassGeometry(size, LayoutDirection.Ltr, density))
            assertEquals(lens.topRight.height, glassVerticalCornerSpan(rect, size.minDimension / 2f))
        }
    }
}
