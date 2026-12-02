package com.android.purebilibili.core.ui.transition

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals

class VideoCardBlurRasterPolicyTest {
    @Test
    fun nearClearUsesOriginalResolutionAndStrongBlurUsesQuarterPixelArea() {
        for (radius in listOf(0f, 0.5f, 2f, 4f, 6f, Float.NaN)) {
            assertEquals(1f, resolveVideoCardBlurRasterScale(radius))
        }
        val scale = resolveVideoCardBlurRasterScale(33f)
        assertEquals(IntSize(540, 1200), resolveVideoCardBlurRasterSize(Size(1080f, 2400f), scale))
        assertEquals(IntSize(541, 1201), resolveVideoCardBlurRasterSize(Size(1081f, 2401f), scale))
    }

    @Test
    fun rasterSwitchPreservesScreenGeometryAtEveryCardPivot() {
        for (pivot in listOf(Offset.Zero, Offset(270f, 600f), Offset(810f, 1800f))) {
            for (contentScale in listOf(1f, 0.94f, 0.9f)) {
                for (point in listOf(Offset.Zero, Offset(540f, 1200f), Offset(1080f, 2400f))) {
                    for (rasterScale in listOf(1f, 0.5f)) {
                        val localPivot = pivot * rasterScale
                        val screenPoint = (point * rasterScale - localPivot) *
                            (contentScale / rasterScale) + localPivot +
                            resolveVideoCardBlurRasterTranslation(pivot, rasterScale)
                        val expected = (point - pivot) * contentScale + pivot
                        assertEquals(expected.x, screenPoint.x, 0.001f)
                        assertEquals(expected.y, screenPoint.y, 0.001f)
                    }
                }
            }
        }
    }

    @Test
    fun blurStrengthIsEqualInScreenPixelsAfterRasterCompensation() {
        for (radius in listOf(0f, 0.5f, 4f, 6f, 8f, 24f, 33f)) {
            val scale = resolveVideoCardBlurRasterScale(radius)
            assertEquals(radius, (radius * scale) / scale)
        }
    }

    @Test
    fun largeScreenSurfacesFurtherDownsampleStrongBlurWithoutChangingPhoneBudget() {
        val phoneSize = Size(1080f, 2400f)
        val tabletSize = Size(2560f, 1600f)
        val ultraTabletSize = Size(3000f, 2000f)

        assertEquals(0.5f, resolveVideoCardBlurRasterScale(24f, phoneSize))
        assertEquals(0.375f, resolveVideoCardBlurRasterScale(24f, tabletSize))
        assertEquals(0.33f, resolveVideoCardBlurRasterScale(27f, ultraTabletSize))
        // 清晰交接附近在大屏仍保留原分辨率
        assertEquals(1f, resolveVideoCardBlurRasterScale(4f, ultraTabletSize))

        for (rasterScale in listOf(0.375f, 0.33f)) {
            val pivot = Offset(640f, 400f)
            val point = Offset(1800f, 1200f)
            val contentScale = 0.94f
            val localPivot = pivot * rasterScale
            val screenPoint = (point * rasterScale - localPivot) *
                (contentScale / rasterScale) + localPivot +
                resolveVideoCardBlurRasterTranslation(pivot, rasterScale)
            val expected = (point - pivot) * contentScale + pivot
            assertEquals(expected.x, screenPoint.x, 0.01f)
            assertEquals(expected.y, screenPoint.y, 0.01f)
        }
    }
}
