package com.android.purebilibili.feature.video.state

import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VideoPlayerMetadataTest {
    @Test
    fun `engagement and playback detail updates do not republish media metadata`() = runTest {
        val initial = VideoPlaybackUiState.Success(
            info = ViewInfo(bvid = "BV1", cid = 1, title = "同名视频", pic = "https://example.com/cover.jpg"),
            playUrl = "https://example.com/video",
        )
        val events = flowOf<VideoPlaybackUiState>(
            initial,
            initial.copy(isLiked = true),
            initial.copy(currentQuality = 80),
            initial.copy(relatedLoadState = VideoPlaybackUiState.RelatedLoadState.LOADING),
            initial.copy(info = initial.info.copy(cid = 2)),
            initial.copy(info = initial.info.copy(bvid = "BV2")),
            initial.copy(info = initial.info.copy(title = "新标题")),
            initial.copy(info = initial.info.copy(pic = "https://example.com/new-cover.jpg")),
            VideoPlaybackUiState.Loading.Initial,
            initial,
        ).playerMetadataUpdates().toList()
        assertEquals(7, events.size)
        assertEquals(initial.playerMetadata(), events[0])
        assertEquals(2L, events[1]!!.cid)
        assertEquals("BV2", events[2]!!.bvid)
        assertEquals("新标题", events[3]!!.title)
        assertEquals("https://example.com/new-cover.jpg", events[4]!!.coverUrl)
        assertNull(events[5])
        assertEquals(initial.playerMetadata(), events[6])
    }

    @Test
    fun `multi-part videos resolve active part title and update on page switch`() = runTest {
        val pages = listOf(
            Page(cid = 101L, page = 1, part = "P1 第一首"),
            Page(cid = 102L, page = 2, part = "P2 第二首"),
            Page(cid = 103L, page = 3, part = "   "),
        )
        val p1 = VideoPlaybackUiState.Success(
            info = ViewInfo(
                bvid = "BVMulti",
                cid = 101L,
                title = "音乐合集主标题",
                pic = "https://example.com/cover.jpg",
                pages = pages,
            ),
            playUrl = "https://example.com/p1",
        )
        val p2 = p1.copy(info = p1.info.copy(cid = 102L))
        val p3BlankPart = p1.copy(info = p1.info.copy(cid = 103L))

        assertEquals("P1 第一首", resolvePlaybackNotificationTitle(p1.info))
        assertEquals("P2 第二首", resolvePlaybackNotificationTitle(p2.info))
        assertEquals("音乐合集主标题", resolvePlaybackNotificationTitle(p3BlankPart.info))

        val events = flowOf<VideoPlaybackUiState>(p1, p2, p3BlankPart)
            .playerMetadataUpdates()
            .toList()
        assertEquals(listOf("P1 第一首", "P2 第二首", "音乐合集主标题"), events.map { it?.title })
    }

    @Test
    fun `single-part video keeps main video title`() {
        val singlePart = ViewInfo(
            bvid = "BVSingle",
            cid = 201L,
            title = "单P主标题",
            pages = listOf(Page(cid = 201L, page = 1, part = "原始文件名.mp4")),
        )
        assertEquals("单P主标题", resolvePlaybackNotificationTitle(singlePart))
    }
}
