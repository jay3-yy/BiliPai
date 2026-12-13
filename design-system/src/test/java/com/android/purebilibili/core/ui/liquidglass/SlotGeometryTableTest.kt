package com.android.purebilibili.core.ui.liquidglass

import com.android.purebilibili.core.ui.liquidglass.physics.SlotWidthBasis
import com.android.purebilibili.core.ui.liquidglass.physics.SlotWidthMode
import com.android.purebilibili.core.ui.liquidglass.physics.buildSlotGeometryTable
import com.android.purebilibili.core.ui.liquidglass.physics.resolveSlotMeasurementLabels
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SlotGeometryTableTest {

    @Test
    fun `variable slots pack tightly without endpoint slack and keep exact slot hit alignment`() {
        val table = buildSlotGeometryTable(
            mode = SlotWidthMode.VARIABLE,
            measuredContentWidthsPx = listOf(24f, 120f, 32f),
            preferredSlotHorizontalPaddingPx = 12f,
            compactSlotHorizontalPaddingPx = 6f,
            trackHorizontalPaddingPx = 4f,
            minSlotWidthPx = 48f,
            availableWidthPx = 400f,
        )
        assertFalse(table.needsHorizontalScroll)
        assertEquals(48f, table.slotWidthPx[0], 0.01f)
        assertEquals(144f, table.slotWidthPx[1], 0.01f)
        assertEquals(56f, table.slotWidthPx[2], 0.01f)
        // 总宽严格等于两端 4px 内边距 + 3 个真实槽宽之和（无需首尾裁壳或负偏移）。
        assertEquals(4f + 48f + 144f + 56f + 4f, table.totalTrackWidthPx, 0.01f)
        assertEquals(0, table.hitTestSlotIndex(10f))
        assertEquals(1, table.hitTestSlotIndex(100f))
        assertEquals(2, table.hitTestSlotIndex(210f))
    }

    @Test
    fun `variable slots try compact padding before falling back to horizontal scroll`() {
        val compactFit = buildSlotGeometryTable(
            mode = SlotWidthMode.VARIABLE,
            measuredContentWidthsPx = listOf(60f, 90f, 70f),
            preferredSlotHorizontalPaddingPx = 14f,
            compactSlotHorizontalPaddingPx = 6f,
            trackHorizontalPaddingPx = 4f,
            minSlotWidthPx = 48f,
            // preferred sum = (88 + 118 + 98) = 304; compact sum = (72 + 102 + 82) = 256
            availableWidthPx = 280f,
        )
        assertFalse(compactFit.needsHorizontalScroll)
        assertTrue(compactFit.totalTrackWidthPx <= 281f)
        assertTrue(compactFit.appliedSlotHorizontalPaddingPx in 6f..14f)

        val overflowScroll = buildSlotGeometryTable(
            mode = SlotWidthMode.VARIABLE,
            measuredContentWidthsPx = listOf(80f, 150f, 120f, 110f),
            preferredSlotHorizontalPaddingPx = 12f,
            compactSlotHorizontalPaddingPx = 6f,
            trackHorizontalPaddingPx = 4f,
            minSlotWidthPx = 48f,
            availableWidthPx = 260f,
        )
        assertTrue(overflowScroll.needsHorizontalScroll)
        assertTrue(overflowScroll.totalTrackWidthPx > 260f)
    }

    @Test
    fun `indicatorRectAt and pxToPosition form a monotonic round-trip across unequal slots`() {
        val table = buildSlotGeometryTable(
            mode = SlotWidthMode.VARIABLE,
            measuredContentWidthsPx = listOf(20f, 160f, 36f, 110f),
            preferredSlotHorizontalPaddingPx = 12f,
            compactSlotHorizontalPaddingPx = 6f,
            trackHorizontalPaddingPx = 4f,
            minSlotWidthPx = 48f,
            availableWidthPx = 600f,
        )
        var prevCenter = Float.NEGATIVE_INFINITY
        var step = 0
        while (step <= 30) {
            val pos = step / 10f
            val rect = table.indicatorRectAt(pos)
            assertTrue(rect.centerPx > prevCenter)
            prevCenter = rect.centerPx
            val roundTrip = table.pxToPosition(rect.centerPx)
            assertEquals(pos, roundTrip, 0.002f)
            step++
        }
    }

    @Test
    fun `overlapCoverage smoothly transitions dual-layer text alpha without ghosting`() {
        val table = buildSlotGeometryTable(
            mode = SlotWidthMode.VARIABLE,
            measuredContentWidthsPx = listOf(30f, 140f),
            preferredSlotHorizontalPaddingPx = 10f,
            compactSlotHorizontalPaddingPx = 6f,
            trackHorizontalPaddingPx = 4f,
            minSlotWidthPx = 50f,
            availableWidthPx = 400f,
        )
        val at0 = table.indicatorRectAt(0f)
        assertEquals(1f, table.overlapCoverage(0, at0.leftPx, at0.rightPx), 0.001f)
        assertEquals(0f, table.overlapCoverage(1, at0.leftPx, at0.rightPx), 0.001f)

        val mid = table.indicatorRectAt(0.5f)
        val cov0 = table.overlapCoverage(0, mid.leftPx, mid.rightPx)
        val cov1 = table.overlapCoverage(1, mid.leftPx, mid.rightPx)
        assertTrue(cov0 in 0.01f..0.99f)
        assertTrue(cov1 in 0.01f..0.99f)

        val at1 = table.indicatorRectAt(1f)
        assertEquals(0f, table.overlapCoverage(0, at1.leftPx, at1.rightPx), 0.001f)
        assertEquals(1f, table.overlapCoverage(1, at1.leftPx, at1.rightPx), 0.001f)
    }

    @Test
    fun `reconcileScrollOffsetPx keeps target slot visible after mode hot switch`() {
        val table = buildSlotGeometryTable(
            mode = SlotWidthMode.VARIABLE,
            measuredContentWidthsPx = listOf(60f, 80f, 110f, 90f, 120f),
            preferredSlotHorizontalPaddingPx = 12f,
            compactSlotHorizontalPaddingPx = 6f,
            trackHorizontalPaddingPx = 4f,
            minSlotWidthPx = 48f,
            availableWidthPx = 220f,
        )
        assertTrue(table.needsHorizontalScroll)
        val scrollForLast = table.reconcileScrollOffsetPx(
            targetIndex = 4,
            viewportWidthPx = 220f,
            currentScrollPx = 0f,
            edgePaddingPx = 12f,
        )
        val lastSpan = table.slotSpan(4)
        assertTrue(lastSpan.rightPx <= scrollForLast + 220f + 0.5f)
        assertTrue(lastSpan.leftPx >= scrollForLast - 0.5f)

        val scrollBackToFirst = table.reconcileScrollOffsetPx(
            targetIndex = 0,
            viewportWidthPx = 220f,
            currentScrollPx = scrollForLast,
            edgePaddingPx = 12f,
        )
        assertEquals(0f, scrollBackToFirst, 0.5f)
    }

    @Test
    fun `reserved measurement labels keep stable geometry across async count transitions`() {
        val reserved = SlotWidthBasis.ReservedLabels(listOf("简介", "评论 999+"))
        val unknownLabels = resolveSlotMeasurementLabels(listOf("简介", "评论"), reserved)
        val zeroLabels = resolveSlotMeasurementLabels(listOf("简介", "评论 0"), reserved)
        val tenLabels = resolveSlotMeasurementLabels(listOf("简介", "评论 10"), reserved)
        assertEquals(unknownLabels, zeroLabels)
        assertEquals(zeroLabels, tenLabels)
    }

    @Test
    fun `rtl visual conversion mirrors slots inside track bounds`() {
        val table = buildSlotGeometryTable(
            mode = SlotWidthMode.VARIABLE,
            measuredContentWidthsPx = listOf(40f, 100f),
            preferredSlotHorizontalPaddingPx = 8f,
            compactSlotHorizontalPaddingPx = 4f,
            trackHorizontalPaddingPx = 4f,
            minSlotWidthPx = 48f,
            availableWidthPx = 300f,
        )
        val first = table.slotSpan(0)
        assertEquals(first.leftPx, table.toVisualLeftPx(first.leftPx, first.widthPx, isLtr = true), 0.01f)
        assertEquals(
            table.totalTrackWidthPx - first.rightPx,
            table.toVisualLeftPx(first.leftPx, first.widthPx, isLtr = false),
            0.01f,
        )
    }
}
