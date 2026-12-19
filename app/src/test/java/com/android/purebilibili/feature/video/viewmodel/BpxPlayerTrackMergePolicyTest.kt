package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.core.plugin.bpx.BpxExternalSubtitleCue
import com.android.purebilibili.core.plugin.bpx.BpxPlayerMarkerItem
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.subtitle.SubtitleTrackMeta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BpxPlayerTrackMergePolicyTest {

    @Test
    fun mergeBpxMarkersIntoViewPoints_fillsEndTimesDeduplicatesNearOfficialAndSorts() {
        val official = listOf(
            ViewPoint(content = "官方开场", from = 0, to = 30),
        )
        val markers = listOf(
            BpxPlayerMarkerItem(startSec = 1.0, endSec = 15.0, label = "重复起点应忽略"),
            BpxPlayerMarkerItem(startSec = 120.0, endSec = null, label = "高能片段"),
            BpxPlayerMarkerItem(startSec = 45.0, endSec = 90.0, label = "核心原理"),
            BpxPlayerMarkerItem(startSec = 500.0, endSec = 520.0, label = "超出时长应过滤"),
        )

        val merged = mergeBpxMarkersIntoViewPoints(
            officialViewPoints = official,
            markers = markers,
            durationSec = 300L,
        )

        assertEquals(3, merged.size)
        assertEquals(listOf(0, 45, 120), merged.map { it.from })
        assertEquals(listOf("官方开场", "✦ 核心原理", "✦ 高能片段"), merged.map { it.content })
        assertEquals(90, merged[1].to)
        assertEquals(300, merged[2].to)
    }

    @Test
    fun mapBpxSubtitlesToCues_filtersInvalidAndSortsByStartMs() {
        val cues = mapBpxSubtitlesToCues(
            listOf(
                BpxExternalSubtitleCue(fromSec = 12.5, toSec = 15.0, content = "第二句"),
                BpxExternalSubtitleCue(fromSec = 5.0, toSec = 5.0, content = "零时长丢弃"),
                BpxExternalSubtitleCue(fromSec = 2.0, toSec = 4.2, content = "  第一句  "),
                BpxExternalSubtitleCue(fromSec = 8.0, toSec = 9.0, content = "   "),
            )
        )

        assertEquals(2, cues.size)
        assertEquals(2_000L, cues[0].startMs)
        assertEquals(4_200L, cues[0].endMs)
        assertEquals("第一句", cues[0].content)
        assertEquals(12_500L, cues[1].startMs)
        assertEquals("第二句", cues[1].content)
    }

    @Test
    fun mergeBpxExternalSubtitleTrack_appendsAndDeduplicatesTrackMeta() {
        val official = listOf(
            SubtitleTrackMeta(id = 1L, lan = "zh-CN", lanDoc = "中文", subtitleUrl = "https://example.com/zh.json")
        )
        val withExt = mergeBpxExternalSubtitleTrack(official, hasExternalCues = true)
        assertEquals(2, withExt.size)
        assertTrue(withExt.any { it.subtitleUrl == BPX_EXTERNAL_SUBTITLE_URL && it.lan == BPX_EXTERNAL_SUBTITLE_LAN })

        val idempotent = mergeBpxExternalSubtitleTrack(withExt, hasExternalCues = true)
        assertEquals(2, idempotent.size)

        val removed = mergeBpxExternalSubtitleTrack(idempotent, hasExternalCues = false)
        assertEquals(1, removed.size)
    }
}
