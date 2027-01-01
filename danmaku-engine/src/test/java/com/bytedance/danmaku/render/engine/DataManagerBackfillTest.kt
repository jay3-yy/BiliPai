package com.bytedance.danmaku.render.engine

import com.bytedance.danmaku.render.engine.control.DanmakuConfig
import com.bytedance.danmaku.render.engine.data.DanmakuData
import com.bytedance.danmaku.render.engine.data.DataManager
import com.bytedance.danmaku.render.engine.render.draw.text.TextData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DataManagerBackfillTest {

    private fun textItem(showAtTimeMs: Long, text: String = "dm_$showAtTimeMs"): DanmakuData =
        TextData().apply {
            this.showAtTime = showAtTimeMs
            this.text = text
        }

    @Test
    fun `queryActiveBackfill returns only in-flight items strictly before target playTime`() {
        val manager = DataManager(DanmakuConfig())
        manager.setData(
            listOf(
                textItem(1_000L),
                textItem(4_500L),
                textItem(7_000L),
                textItem(9_900L),
                textItem(10_000L),
                textItem(12_000L),
            )
        )

        val backfill = manager.queryActiveBackfill(
            playTime = 10_000L,
            maxLookBehindMs = 6_000L,
        )

        assertEquals(listOf(4_500L, 7_000L, 9_900L), backfill.map { it.showAtTime })
    }

    @Test
    fun `queryActiveBackfill downsamples dense windows evenly within maxCount`() {
        val manager = DataManager(DanmakuConfig())
        manager.setData((0 until 200).map { index -> textItem(10_000L + index * 20L) })

        val backfill = manager.queryActiveBackfill(
            playTime = 15_000L,
            maxLookBehindMs = 6_000L,
            maxCount = 24,
        )

        assertEquals(24, backfill.size)
        assertTrue(backfill.first().showAtTime >= 10_000L)
        assertTrue(backfill.last().showAtTime < 15_000L)
        assertEquals(backfill.map { it.showAtTime }.sorted(), backfill.map { it.showAtTime })
    }

    @Test
    fun `queryActiveBackfill returns empty at timeline start or non-positive window`() {
        val manager = DataManager(DanmakuConfig())
        manager.setData(listOf(textItem(500L), textItem(1_500L)))

        assertTrue(manager.queryActiveBackfill(playTime = 0L, maxLookBehindMs = 5_000L).isEmpty())
        assertTrue(manager.queryActiveBackfill(playTime = 2_000L, maxLookBehindMs = 0L).isEmpty())
    }
}
