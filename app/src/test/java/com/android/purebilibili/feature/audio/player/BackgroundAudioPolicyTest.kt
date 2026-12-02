package com.android.purebilibili.feature.audio.player

import com.android.purebilibili.data.model.response.Owner
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundAudioPolicyTest {
    private val request = BackgroundAudioSnapshot(
        queue = listOf(PlaylistItem("BV1", 1, "Title", "", "Author")), index = 0,
        positionMs = 5000, playing = true, speed = 1f, accountMid = 10,
        playMode = PlayMode.SEQUENTIAL, audioUrl = "https://example.com/audio.m4s"
    )

    private fun accepts(
        listening: Boolean = true, page: Boolean = false, video: Boolean = false,
        separateAccount: Boolean = false, state: BackgroundAudioSnapshot = request
    ) = canTransferBackgroundAudio(listening, page, video, separateAccount, state)

    @Test
    fun onlyDetachedListenVideoCanTransfer() {
        assertTrue(accepts())
        assertFalse(accepts(listening = false))
        assertFalse(accepts(page = true))
        assertFalse(accepts(video = true))
        assertFalse(accepts(separateAccount = true))
    }

    @Test
    fun invalidAndUnsupportedQueuesStayOnTheNativePath() {
        assertFalse(accepts(state = request.copy(queue = emptyList())))
        assertFalse(accepts(state = request.copy(index = -1)))
        assertFalse(accepts(state = request.copy(queue = request.queue + request.queue)))
        assertTrue(accepts(state = request.copy(queue = listOf(
            PlaylistItem("BV1", 1L, "P1", "", "Author"),
            PlaylistItem("BV1", 2L, "P2", "", "Author"),
        ))))
        assertFalse(accepts(state = request.copy(queue = List(129) { request.queue.first() })))
        assertFalse(accepts(state = request.copy(queue = listOf(request.queue.first().copy(isBangumi = true)))))
        assertFalse(accepts(state = request.copy(audioUrl = "")))
        assertFalse(accepts(state = request.copy(audioUrl = "file:///private/audio")))
        assertFalse(accepts(state = request.copy(speed = Float.NaN)))
    }

    @Test
    fun sequentialPlaybackStopsAtTheEndAndRepeatAllWraps() {
        assertEquals(1, nextBackgroundAudioIndex(3, 0, PlayMode.SEQUENTIAL, false))
        assertNull(nextBackgroundAudioIndex(3, 2, PlayMode.SEQUENTIAL, false))
        assertEquals(0, nextBackgroundAudioIndex(3, 2, PlayMode.REPEAT_ALL, false))
        assertNull(nextBackgroundAudioIndex(0, 0, PlayMode.SEQUENTIAL, false))
    }

    @Test
    fun repeatOneAndShuffleRespectTheirTransportSemantics() {
        assertEquals(1, nextBackgroundAudioIndex(3, 1, PlayMode.REPEAT_ONE, false))
        assertEquals(0, nextBackgroundAudioIndex(1, 0, PlayMode.REPEAT_ALL, false))
        repeat(50) {
            val next = nextBackgroundAudioIndex(4, 2, PlayMode.REPEAT_ALL, true)
            assertTrue(next != null && next in 0..3)
            assertFalse(next == 2)
        }
    }

    @Test
    fun queueSnapshotRoundTripRetainsPositionAndPlaybackIntent() {
        val restored = backgroundAudioJson.decodeFromString(
            BackgroundAudioSnapshot.serializer(),
            backgroundAudioJson.encodeToString(BackgroundAudioSnapshot.serializer(), request)
        )
        assertEquals(request, restored)
        assertFalse(restored.reportHistory)
    }

    @Test
    fun acknowledgmentWaitResumesOnlyAfterTheFutureCompletes() = runTest {
        val future = SettableFuture.create<String>()
        val waiting = async { future.awaitBackgroundAudio() }
        yield()
        assertFalse(waiting.isCompleted)
        future.set("ready")
        assertEquals("ready", waiting.await())
    }

    @Test
    fun canceledHandoffCancelsItsPendingAcknowledgment() = runTest {
        val future = SettableFuture.create<String>()
        val waiting = async { future.awaitBackgroundAudio() }
        yield()
        waiting.cancelAndJoin()
        assertTrue(future.isCancelled)
    }

    @Test
    fun externalSingleEntryExpandsCurrentVideoPagesForBackgroundTransfer() {
        val queue = listOf(
            PlaylistItem("BV1", 0L, "合集视频", "cover", "UP"),
            PlaylistItem("BV2", 0L, "下一个视频", "cover2", "UP")
        )
        val info = ViewInfo(
            bvid = "BV1",
            cid = 22L,
            title = "合集视频",
            pic = "cover",
            owner = Owner(name = "UP"),
            pages = listOf(
                Page(cid = 11L, page = 1, part = "P1", duration = 60L),
                Page(cid = 22L, page = 2, part = "P2", duration = 90L),
                Page(cid = 33L, page = 3, part = "P3", duration = 120L)
            )
        )

        val (expandedQueue, expandedIndex) = expandCurrentVideoPagesForBackgroundTransfer(
            queue = queue,
            index = 0,
            info = info,
            currentBvid = "BV1",
            currentCid = 22L
        )

        assertEquals(
            listOf("BV1" to 11L, "BV1" to 22L, "BV1" to 33L, "BV2" to 0L),
            expandedQueue.map { it.bvid to it.cid }
        )
        assertEquals(1, expandedIndex)
    }
}
