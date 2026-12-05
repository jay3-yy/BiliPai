package com.android.purebilibili.feature.video.ui.section

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SponsorVideoLinkTest {
    @Test
    fun extractsTheVideoIdFromYouTubeVideoLinks() {
        val id = "dQw4w9WgXcQ"
        assertEquals(id, youtubeSponsorVideoId("https://www.youtube.com/watch?v=$id&t=30"))
        assertEquals(id, youtubeSponsorVideoId("https://youtu.be/$id?si=share"))
        assertEquals(id, youtubeSponsorVideoId("https://m.youtube.com/shorts/$id"))
    }

    @Test
    fun ignoresOtherHostsAndNonVideoLinks() {
        assertNull(youtubeSponsorVideoId("https://youtube.com.example.org/watch?v=dQw4w9WgXcQ"))
        assertNull(youtubeSponsorVideoId("https://www.youtube.com/playlist?list=dQw4w9WgXcQ"))
        assertNull(youtubeSponsorVideoId("https://youtu.be/not-an-id"))
    }
}
