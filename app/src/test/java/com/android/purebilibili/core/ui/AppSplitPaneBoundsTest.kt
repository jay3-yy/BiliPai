package com.android.purebilibili.core.ui

import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSplitPaneBoundsTest {
    @Test
    fun collapsingPaneNeverMeasuresNegativeBoundsDuringRetargeting() {
        val animation = TargetBasedAnimation(
            animationSpec = AppSplitPaneBoundsSpec,
            typeConverter = Rect.VectorConverter,
            initialValue = Rect(300f, 40f, 900f, 900f),
            targetValue = Rect.Zero,
            initialVelocityVector = AnimationVector4D(0f, 0f, -2000f, -2800f),
        )

        for (frameTime in 0L..animation.durationNanos step 1_000_000L) {
            val bounds = animation.getValueFromNanos(frameTime)
            assertTrue(bounds.width >= 0f)
            assertTrue(bounds.height >= 0f)
        }
        assertEquals(Rect.Zero, animation.getValueFromNanos(animation.durationNanos))
    }
}
