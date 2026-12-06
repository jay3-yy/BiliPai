package com.android.purebilibili.feature.video.screen

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VideoDetailEntryWorkHandoffTest {
    @Test
    fun frameCallbacksCannotReleaseWorkBeforeThePreviousLayout() = runTest {
        val clock = BroadcastFrameClock()
        val bodyPlaced = mutableStateOf(false)
        val playerPlaced = mutableStateOf(false)
        val events = mutableListOf<String>()
        var timestamp = 0L
        fun advanceFrames() {
            repeat(2) {
                clock.sendFrame(++timestamp)
                runCurrent()
            }
        }

        val job = launch(clock, start = CoroutineStart.UNDISPATCHED) {
            runVideoDetailEntryWorkHandoff(
                onPlaybackReady = { events += "playback" },
                onCommentsReady = { events += "comments" },
                onRelatedReady = { events += "related" },
                bodyPlaced = bodyPlaced,
                playerPlaced = playerPlaced,
            )
        }

        advanceFrames()
        assertTrue(events.isEmpty())
        Snapshot.withMutableSnapshot { bodyPlaced.value = true }
        runCurrent()
        advanceFrames()
        assertEquals(listOf("playback"), events)

        advanceFrames()
        assertEquals(listOf("playback"), events)
        Snapshot.withMutableSnapshot { playerPlaced.value = true }
        runCurrent()
        advanceFrames()
        assertEquals(listOf("playback", "comments"), events)
        advanceFrames()
        assertEquals(listOf("playback", "comments", "related"), events)
        assertTrue(job.isCompleted)
    }

    @Test
    fun resumedEntryOnlyReleasesItsRemainingPhases() = runTest {
        for (start in listOf(VideoDetailEntryWorkPhase.Playback, VideoDetailEntryWorkPhase.Comments)) {
            val clock = BroadcastFrameClock()
            val events = mutableListOf<String>()
            val job = launch(clock, start = CoroutineStart.UNDISPATCHED) {
                runVideoDetailEntryWorkHandoff(
                    onPlaybackReady = { events += "playback" },
                    onCommentsReady = { events += "comments" },
                    onRelatedReady = { events += "related" },
                    startPhase = start,
                )
            }
            clock.sendFrame(1L)
            runCurrent()
            assertTrue(events.isEmpty())
            clock.sendFrame(2L)
            runCurrent()
            if (start == VideoDetailEntryWorkPhase.Playback) {
                assertEquals(listOf("comments"), events)
                clock.sendFrame(3L)
                runCurrent()
                assertEquals(listOf("comments"), events)
                clock.sendFrame(4L)
                runCurrent()
                assertEquals(listOf("comments", "related"), events)
            } else {
                assertEquals(listOf("related"), events)
            }
            assertTrue(job.isCompleted)
        }
    }

    @Test
    fun completedEntryDoesNotWaitForFramesOrReplayPlaybackOnReturn() = runTest {
        val clock = BroadcastFrameClock()
        val events = mutableListOf<String>()
        val job = launch(clock, start = CoroutineStart.UNDISPATCHED) {
            runVideoDetailEntryWorkHandoff(
                onPlaybackReady = { events += "playback" },
                onCommentsReady = { events += "comments" },
                onRelatedReady = { events += "related" },
                startPhase = VideoDetailEntryWorkPhase.Related,
            )
        }
        runCurrent()
        assertTrue(events.isEmpty())
        assertTrue(job.isCompleted)
    }

    @Test
    fun commentsAndRecommendationsAreReleasedByFramesWithoutWaitingForPlayback() = runTest {
        val clock = BroadcastFrameClock()
        val events = mutableListOf<String>()
        val job = launch(clock, start = CoroutineStart.UNDISPATCHED) {
            runVideoDetailEntryWorkHandoff(
                onPlaybackReady = { events += "playback" },
                onCommentsReady = { events += "comments" },
                onRelatedReady = { events += "related" },
            )
        }
        clock.sendFrame(1L)
        runCurrent()
        assertTrue(events.isEmpty())
        clock.sendFrame(2L)
        runCurrent()
        assertEquals(listOf("playback"), events)
        clock.sendFrame(3L)
        runCurrent()
        assertEquals(listOf("playback"), events)
        clock.sendFrame(4L)
        runCurrent()
        assertEquals(listOf("playback", "comments"), events)
        clock.sendFrame(5L)
        runCurrent()
        assertEquals(listOf("playback", "comments"), events)
        clock.sendFrame(6L)
        runCurrent()
        assertEquals(listOf("playback", "comments", "related"), events)
        assertTrue(job.isCompleted)
    }

    @Test
    fun leavingBeforeBodyFrameDoesNotStartMediaOrComments() = runTest {
        val clock = BroadcastFrameClock()
        val events = mutableListOf<String>()
        val job = launch(clock, start = CoroutineStart.UNDISPATCHED) {
            runVideoDetailEntryWorkHandoff(
                onPlaybackReady = { events += "playback" },
                onCommentsReady = { events += "comments" },
                onRelatedReady = { events += "related" },
            )
        }
        clock.sendFrame(1L)
        runCurrent()
        job.cancel()
        runCurrent()
        clock.sendFrame(2L)
        runCurrent()
        assertTrue(events.isEmpty())
    }

    @Test
    fun leavingAfterMediaReleaseCancelsPendingCommentWork() = runTest {
        val clock = BroadcastFrameClock()
        val events = mutableListOf<String>()
        val job = launch(clock, start = CoroutineStart.UNDISPATCHED) {
            runVideoDetailEntryWorkHandoff(
                onPlaybackReady = { events += "playback" },
                onCommentsReady = { events += "comments" },
                onRelatedReady = { events += "related" },
            )
        }
        repeat(2) { index ->
            clock.sendFrame(index.toLong() + 1L)
            runCurrent()
        }
        job.cancel()
        runCurrent()
        repeat(2) { index ->
            clock.sendFrame(index.toLong() + 3L)
            runCurrent()
        }
        assertEquals(listOf("playback"), events)
    }
    @Test
    fun leavingAfterCommentReleaseCancelsRecommendationMount() = runTest {
        val clock = BroadcastFrameClock()
        val events = mutableListOf<String>()
        val job = launch(clock, start = CoroutineStart.UNDISPATCHED) {
            runVideoDetailEntryWorkHandoff(
                onPlaybackReady = { events += "playback" },
                onCommentsReady = { events += "comments" },
                onRelatedReady = { events += "related" },
            )
        }
        repeat(4) { index ->
            clock.sendFrame(index.toLong() + 1L)
            runCurrent()
        }
        job.cancel()
        runCurrent()
        repeat(2) { index ->
            clock.sendFrame(index.toLong() + 5L)
            runCurrent()
        }
        assertEquals(listOf("playback", "comments"), events)
    }

    @Test
    fun phoneSkeletonRevealWaitsForStaggeredRelatedOnlyWhenAlreadyLoadedAndVisible() {
        // 推荐数据已就绪且推荐区可见时，等待 entryRelatedReady 再一次性淡入，避免二次骨架闪切。
        kotlin.test.assertFalse(
            shouldRevealPhoneDetailContentFromSkeleton(
                hasDetailContent = true,
                detailContentVisible = true,
                entryRelatedReady = false,
                relatedAlreadyLoaded = true,
                showRelatedSection = true,
            ),
        )
        kotlin.test.assertTrue(
            shouldRevealPhoneDetailContentFromSkeleton(
                hasDetailContent = true,
                detailContentVisible = true,
                entryRelatedReady = true,
                relatedAlreadyLoaded = true,
                showRelatedSection = true,
            ),
        )
        // 推荐仍在网络加载或用户关闭推荐区时，不阻塞正文立即揭开。
        kotlin.test.assertTrue(
            shouldRevealPhoneDetailContentFromSkeleton(
                hasDetailContent = true,
                detailContentVisible = true,
                entryRelatedReady = false,
                relatedAlreadyLoaded = false,
                showRelatedSection = true,
            ),
        )
        kotlin.test.assertTrue(
            shouldRevealPhoneDetailContentFromSkeleton(
                hasDetailContent = true,
                detailContentVisible = true,
                entryRelatedReady = false,
                relatedAlreadyLoaded = true,
                showRelatedSection = false,
            ),
        )
        // 正文一旦开始揭开，骨架立即停止扫光，避免在淡出期闪一下高光。
        kotlin.test.assertFalse(
            shouldAnimateVideoDetailSkeleton(
                deferEntryContent = true,
                entryTransitionFinished = true,
                contentRevealStarted = true,
            ),
        )
        kotlin.test.assertTrue(
            shouldAnimateVideoDetailSkeleton(
                deferEntryContent = true,
                entryTransitionFinished = true,
                contentRevealStarted = false,
            ),
        )
        // 关闭一镜到底 + 自动播放时启用常驻封面首帧平滑淡出；手动候播仍交给播放器。
        kotlin.test.assertTrue(
            shouldUseResidentCoverFirstFrameFadeForPlainEntry(
                transitionEnabled = false,
                deferInlinePlayerHost = true,
                autoPlayOnOpenEnabled = true,
                isFullscreenMode = false,
                isPipMode = false,
            ),
        )
        kotlin.test.assertFalse(
            shouldUseResidentCoverFirstFrameFadeForPlainEntry(
                transitionEnabled = false,
                deferInlinePlayerHost = true,
                autoPlayOnOpenEnabled = false,
                isFullscreenMode = false,
                isPipMode = false,
            ),
        )
    }
}
