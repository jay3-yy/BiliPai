package com.android.purebilibili.feature.video.ui.section

import com.android.purebilibili.feature.video.note.VideoNoteBlock
import com.android.purebilibili.feature.video.note.VideoNoteEditorDocument
import kotlin.test.Test
import kotlin.test.assertEquals

class VideoNoteTimestampRoundTripTest {
    @Test
    fun formattedIntroAndIdenticalTimesInDifferentPartsKeepTheirOwners() {
        val first = VideoNoteBlock.Timestamp(30, 101, 0, 2)
        val second = VideoNoteBlock.Timestamp(30, 202, 1, 2)
        val doc = VideoNoteEditorDocument("伴读", listOf(
            VideoNoteBlock.Text("标题", bold = true), first, VideoNoteBlock.Quote("原文"), second,
        ))
        val html = documentToHtml(doc)
        val stamps = listOf(first, second)
        assertEquals(stamps, htmlToDocument(doc.title, html, stamps).blocks.filterIsInstance<VideoNoteBlock.Timestamp>())
        val edited = html.replace(first.editorMarker(), "")
        assertEquals(listOf(second), htmlToDocument(doc.title, edited, stamps).blocks.filterIsInstance<VideoNoteBlock.Timestamp>())
    }
}
