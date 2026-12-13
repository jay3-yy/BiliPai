package com.android.purebilibili.feature.video

import kotlin.test.Test
import kotlin.test.assertEquals

class VideoEntryHandoffTest {
    @Test
    fun onlyTheFirstCompletedHandoffIsReportedRegardlessOfSignalOrder() {
        for (surfaceFirst in listOf(true, false)) {
            val events = mutableListOf<String>()
            val handoff = VideoEntryHandoff { events.add(it) }
            if (surfaceFirst) handoff.surfaceReady() else handoff.coverReleased()
            assertEquals(0, events.count { it == "entry_media_ready" })
            handoff.surfaceReady()
            handoff.coverReleased()
            handoff.surfaceReady()
            handoff.coverReleased()
            assertEquals(1, events.count { it == "entry_media_ready" })
            assertEquals("entry_media_ready", events.last())
        }
    }
}
