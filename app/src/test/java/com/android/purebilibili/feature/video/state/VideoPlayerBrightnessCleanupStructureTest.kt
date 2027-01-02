package com.android.purebilibili.feature.video.state

import com.android.purebilibili.feature.video.playback.loader.PlaybackRequest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoPlayerBrightnessCleanupStructureTest {

    @Test
    fun `playback request disables resume suggestion by default and preserves in-flight dedupe`() {
        val inPageSwitch = PlaybackRequest.create(bvid = "BV1test", cid = 100L)
        val externalEntry = PlaybackRequest.create(
            bvid = "BV1test",
            cid = 100L,
            allowResumeSuggestion = true,
        )

        assertFalse(inPageSwitch.allowResumeSuggestion)
        assertTrue(externalEntry.allowResumeSuggestion)
        assertTrue(inPageSwitch.matchesInFlight(externalEntry, resolvedCid = 100L))
    }
}
