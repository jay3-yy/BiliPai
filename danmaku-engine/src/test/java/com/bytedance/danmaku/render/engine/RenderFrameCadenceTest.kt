package com.bytedance.danmaku.render.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class RenderFrameCadenceTest {
    @Test
    fun `native refresh cadence has no skipped vsyncs on 60 90 120 and 144Hz`() {
        listOf(60, 90, 120, 144).forEach { hz ->
            val cadence = RenderFrameCadence()
            var rendered = 0
            repeat(hz * 10) { tick ->
                val time = tick * 1_000_000_000L / hz
                if (cadence.shouldRender(time)) {
                    cadence.onFrame(time)
                    rendered++
                }
            }
            assertEquals(hz * 10, rendered, "display=$hz Hz")
        }
    }

    @Test
    fun `duplicate callbacks are suppressed and resume has no frame debt`() {
        val cadence = RenderFrameCadence()
        cadence.onFrame(1_000_000_000L)
        assertFalse(cadence.shouldRender(1_000_000_000L))
        assertTrue(cadence.shouldRender(1_008_333_333L))
        cadence.onFrame(9_000_000_000L)
        assertFalse(cadence.shouldRender(9_000_000_000L))
        cadence.reset()
        assertTrue(cadence.shouldRender(9_000_000_000L))
    }

    @Test
    fun `harmonic divisor targets cleanly divide high refresh panels without uneven drops`() {
        // 120Hz -> 60Hz (2:1)
        val cadence60 = RenderFrameCadence().apply { updateCadence(targetFps = 60f, displayHz = 120f) }
        var rendered60 = 0
        repeat(120 * 5) { tick ->
            val time = tick * 1_000_000_000L / 120
            if (cadence60.shouldRender(time)) {
                cadence60.onFrame(time)
                rendered60++
            }
        }
        assertEquals(60 * 5, rendered60)

        // 90Hz -> 30Hz (3:1)
        val cadence30 = RenderFrameCadence().apply { updateCadence(targetFps = 30f, displayHz = 90f) }
        var rendered30 = 0
        repeat(90 * 5) { tick ->
            val time = tick * 1_000_000_000L / 90
            if (cadence30.shouldRender(time)) {
                cadence30.onFrame(time)
                rendered30++
            }
        }
        assertEquals(30 * 5, rendered30)
    }

    @Test
    fun `non-divisor panels average 60 fps with bounded gaps`() {
        for (hz in listOf(90, 144)) {
            val cadence = RenderFrameCadence().apply { updateCadence(60f, hz.toFloat()) }
            val ticks = (0 until hz * 10).filter { tick ->
                val time = tick * 1_000_000_000L / hz
                cadence.shouldRender(time).also { if (it) cadence.onFrame(time) }
            }
            assertEquals(600, ticks.size)
            val gaps = ticks.zipWithNext { a, b -> b - a }.toSet()
            assertEquals(if (hz == 90) setOf(1, 2) else setOf(2, 3), gaps)
        }
    }

    @Test
    fun `switches release the cap and stalls do not accumulate catch-up frames`() {
        val cadence = RenderFrameCadence()
        cadence.updateCadence(60f, 120f)
        cadence.onFrame(0L)
        assertFalse(cadence.shouldRender(8_333_333L))
        cadence.updateCadence(120f, 120f)
        assertTrue(cadence.shouldRender(8_333_333L))
        cadence.updateCadence(60f, 60f)
        cadence.onFrame(20_000_000L)
        cadence.updateCadence(60f, 120f)
        cadence.onFrame(40_000_000L)
        assertFalse(cadence.shouldRender(48_333_333L))
        cadence.onFrame(2_000_000_000L)
        assertFalse(cadence.shouldRender(2_008_333_333L))
        cadence.updateCadence(0f, 120f)
        assertTrue(cadence.shouldRender(2_008_333_333L))
    }
}
