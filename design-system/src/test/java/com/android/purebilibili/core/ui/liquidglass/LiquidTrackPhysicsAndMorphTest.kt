package com.android.purebilibili.core.ui.liquidglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.android.purebilibili.core.ui.liquidglass.optical.resolveDownscaleAlignedPaddingPx
import com.android.purebilibili.core.ui.liquidglass.optical.resolveUnifiedLensRefractionHeight
import com.android.purebilibili.core.ui.liquidglass.physics.LiquidTrackHapticTracker
import com.android.purebilibili.core.ui.liquidglass.physics.SlotWidthMode
import com.android.purebilibili.core.ui.liquidglass.physics.buildSlotGeometryTable
import com.android.purebilibili.core.ui.liquidglass.physics.resolveBoundedHorizontalStretchScale
import com.android.purebilibili.core.ui.liquidglass.physics.resolveEdgeAutoScrollFraction
import com.android.purebilibili.core.ui.liquidglass.physics.resolveLiquidBodyTransform
import com.android.purebilibili.core.ui.liquidglass.physics.resolvePixelSpaceDragReleaseIndex
import com.android.purebilibili.core.ui.liquidglass.popup.AnchorMorphPhase
import com.android.purebilibili.core.ui.liquidglass.popup.AnchorMorphStateMachine
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.primitives.GLASS_FEED_SCROLL_ENTER_MILLIS
import com.android.purebilibili.core.ui.liquidglass.primitives.GLASS_FEED_SCROLL_EXIT_MILLIS
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LiquidTrackPhysicsAndMorphTest {

    @Test
    fun `pixel-space fling projection stays uniform across mismatched slot widths and respects step cap`() {
        val geometry = buildSlotGeometryTable(
            mode = SlotWidthMode.VARIABLE,
            measuredContentWidthsPx = listOf(24f, 24f, 180f, 30f),
            preferredSlotHorizontalPaddingPx = 12f,
            compactSlotHorizontalPaddingPx = 6f,
            trackHorizontalPaddingPx = 4f,
            minSlotWidthPx = 48f,
            availableWidthPx = 500f,
        )
        // 轻微向右甩动：从 0 落到 1，不会因短槽被无限放大直接飞到末尾。
        val gentleFling = resolvePixelSpaceDragReleaseIndex(
            currentPosition = 0.1f,
            velocityPxPerSecond = 650f,
            geometry = geometry,
            flingProjectionSeconds = 0.085f,
            maxReleaseStepCount = 2,
        )
        assertEquals(1, gentleFling)

        // 强力向右甩动受 maxReleaseStepCount = 2 限制。
        val strongFling = resolvePixelSpaceDragReleaseIndex(
            currentPosition = 0f,
            velocityPxPerSecond = 5000f,
            geometry = geometry,
            flingProjectionSeconds = 0.085f,
            maxReleaseStepCount = 2,
        )
        assertEquals(2, strongFling)
    }

    @Test
    fun `horizontal stretch scale enforces absolute pixel bloom ceiling on wide capsules`() {
        val narrowScale = resolveBoundedHorizontalStretchScale(
            capsuleWidthPx = 60f,
            baseScaleX = 1.1f,
            velocityPxPerSecond = 2000f,
            referenceVelocityPxPerSecond = 1500f,
            maxVelocityScaleRatio = 0.25f,
            maxAdditionalBloomPx = 16f,
        )
        val wideScale = resolveBoundedHorizontalStretchScale(
            capsuleWidthPx = 320f,
            baseScaleX = 1.1f,
            velocityPxPerSecond = 2000f,
            referenceVelocityPxPerSecond = 1500f,
            maxVelocityScaleRatio = 0.25f,
            maxAdditionalBloomPx = 16f,
        )
        assertTrue(wideScale < narrowScale)
        // 宽胶囊的额外单侧膨胀不超过 16px。
        val extraOneSidePx = (wideScale - 1.1f) * 320f * 0.5f
        assertTrue(extraOneSidePx <= 16.01f)
    }

    @Test
    fun `haptic tracker fires strictly once per discrete crossing`() {
        val tracker = LiquidTrackHapticTracker(initialIndex = 1)
        assertFalse(tracker.onPositionChanged(2, itemCount = 4))
        tracker.begin(1)
        assertFalse(tracker.onPositionChanged(1, itemCount = 4))
        assertTrue(tracker.onPositionChanged(2, itemCount = 4))
        assertFalse(tracker.onPositionChanged(2, itemCount = 4))
        assertTrue(tracker.onPositionChanged(1, itemCount = 4))
        tracker.end()
        assertFalse(tracker.onPositionChanged(3, itemCount = 4))
    }

    @Test
    fun `edge auto scroll stays zero in center and ramps symmetrically near edges`() {
        assertEquals(0f, resolveEdgeAutoScrollFraction(150f, 300f, 48f), 0.001f)
        assertTrue(resolveEdgeAutoScrollFraction(12f, 300f, 48f) < -0.5f)
        assertTrue(resolveEdgeAutoScrollFraction(288f, 300f, 48f) > 0.5f)
    }

    @Test
    fun `liquid body transform stays identity at rest and preserves bounded inverse scales`() {
        val idle = resolveLiquidBodyTransform(Size(100f, 48f), 0f, Offset.Zero, 8f)
        assertEquals(1f, idle.scaleX, 0.001f)
        assertEquals(1f, idle.scaleY, 0.001f)

        val dragged = resolveLiquidBodyTransform(Size(100f, 48f), 1f, Offset(60f, 0f), 8f)
        assertTrue(dragged.scaleX > 1.1f)
        assertEquals(1f, dragged.scaleX * dragged.inverseScaleX, 0.001f)
        assertEquals(1f, dragged.scaleY * dragged.inverseScaleY, 0.001f)
    }

    @Test
    fun `anchor morph state machine always restores source visibility on interrupted close and reset`() {
        val machine = AnchorMorphStateMachine()
        assertTrue(machine.snapshot.sourceControlVisible)
        assertFalse(machine.snapshot.overlayMounted)

        // 开到 30% 时被打断关闭
        machine.requestOpen()
        assertFalse(machine.snapshot.sourceControlVisible)
        machine.onProgress(0.3f)
        val closing = machine.requestClose()
        assertEquals(AnchorMorphPhase.CLOSING, closing.phase)
        assertTrue(closing.interrupted)
        assertEquals(0.3f, closing.progress, 0.001f)

        // 关到 15% 时又重开
        machine.onProgress(0.15f)
        val reopening = machine.requestOpen()
        assertEquals(AnchorMorphPhase.OPENING, reopening.phase)
        assertTrue(reopening.interrupted)
        assertEquals(0.15f, reopening.progress, 0.001f)

        // 正常展开后完整关闭，源按钮恢复可见
        machine.onProgress(1f)
        assertEquals(AnchorMorphPhase.OPEN, machine.snapshot.phase)
        machine.requestClose()
        machine.onProgress(0f)
        assertEquals(AnchorMorphPhase.CLOSED, machine.snapshot.phase)
        assertTrue(machine.snapshot.sourceControlVisible)
        assertFalse(machine.snapshot.overlayMounted)

        // 异常旋转/宿主销毁强制重置，源按钮立刻恢复可见
        machine.requestOpen()
        machine.onProgress(0.5f)
        machine.forceReset()
        assertTrue(machine.snapshot.sourceControlVisible)
        assertFalse(machine.snapshot.overlayMounted)
    }

    @Test
    fun `optical lens clamps refraction height to half short side and aligns padding to downscale grid`() {
        assertEquals(20f, resolveUnifiedLensRefractionHeight(30f, widthPx = 120f, heightPx = 40f), 0.01f)
        assertEquals(16f, resolveDownscaleAlignedPaddingPx(14.2f, downscaleFactor = 2f), 0.01f)
        assertEquals(16f, resolveDownscaleAlignedPaddingPx(13f, downscaleFactor = 4f), 0.01f)
    }

    @Test
    fun `vertical equal-slot geometry shares exact pixel-space drag and scroll timing contract`() {
        val verticalTable = buildSlotGeometryTable(
            mode = SlotWidthMode.EQUAL,
            measuredContentWidthsPx = List(5) { 56f },
            preferredSlotHorizontalPaddingPx = 0f,
            compactSlotHorizontalPaddingPx = 0f,
            trackHorizontalPaddingPx = 6f,
            minSlotWidthPx = 56f,
            availableWidthPx = Float.POSITIVE_INFINITY,
        )
        assertEquals(6f + 5 * 56f + 6f, verticalTable.totalTrackWidthPx, 0.01f)
        assertEquals(2f, verticalTable.pxToPosition(verticalTable.indicatorRectAt(2f).centerPx), 0.001f)
        assertEquals(GLASS_FEED_SCROLL_ENTER_MILLIS, 140)
        assertEquals(GLASS_FEED_SCROLL_EXIT_MILLIS, 420)
    }

    @Test
    fun `quality tier flags step down dispersion refraction and realtime backdrop cleanly`() {
        assertTrue(GlassQualityTier.T3_FULL.allowsRealtimeBackdrop)
        assertTrue(GlassQualityTier.T3_FULL.allowsRefraction)
        assertTrue(GlassQualityTier.T3_FULL.allowsDispersion)
        assertFalse(GlassQualityTier.T3_FULL.usesFastDispersion)

        assertTrue(GlassQualityTier.T2_FAST.allowsRefraction)
        assertTrue(GlassQualityTier.T2_FAST.usesFastDispersion)

        assertTrue(GlassQualityTier.T1_LIGHT.allowsRealtimeBackdrop)
        assertFalse(GlassQualityTier.T1_LIGHT.allowsRefraction)
        assertFalse(GlassQualityTier.T1_LIGHT.allowsDispersion)
        assertEquals(4f, GlassQualityTier.T1_LIGHT.blurDownscaleFactor)

        assertFalse(GlassQualityTier.T0_SAFE.allowsRealtimeBackdrop)
        assertFalse(GlassQualityTier.T0_SAFE.allowsRefraction)
    }
}
