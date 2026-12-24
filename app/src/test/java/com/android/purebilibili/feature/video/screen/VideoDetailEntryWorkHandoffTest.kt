package com.android.purebilibili.feature.video.screen

import androidx.compose.animation.core.Animatable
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
    fun manualEntryKeepsTheResidentCoverUntilPlayerMediaIsDrawn() {
        fun coverAlpha(ready: Boolean, failed: Boolean = false) =
            resolveVideoDetailEntryCoverAlpha(
                autoPlay = false, playerMediaReady = ready, playbackFailed = failed, firstFrameReveal = 0f,
            )

        kotlin.test.assertEquals(1f, coverAlpha(ready = false))
        kotlin.test.assertEquals(0f, coverAlpha(ready = true))
        kotlin.test.assertEquals(0f, coverAlpha(ready = false, failed = true))
    }

    @Test
    fun autoplayKeepsCoverUntilPlayerCanDrawAndFadesAcrossTheFirstFrame() {
        fun coverAlpha(reveal: Float, ready: Boolean = true, failed: Boolean = false) =
            resolveVideoDetailEntryCoverAlpha(
                autoPlay = true, playerMediaReady = ready, playbackFailed = failed, firstFrameReveal = reveal,
            )

        kotlin.test.assertEquals(1f, coverAlpha(0f))
        kotlin.test.assertEquals(1f, coverAlpha(1f, ready = false))
        kotlin.test.assertEquals(0.5f, coverAlpha(0.5f))
        kotlin.test.assertEquals(0f, coverAlpha(1f))
        kotlin.test.assertEquals(0f, coverAlpha(0f, failed = true))
    }

    @Test
    fun firstFrameFadeDoesNotRunBehindAnUndrawnPlayer() = runTest {
        for (reduceMotion in listOf(false, true)) {
            val ready = mutableStateOf(false)
            val clock = BroadcastFrameClock()
            val reveal = Animatable(0f)
            val job = launch(clock, start = CoroutineStart.UNDISPATCHED) {
                revealVideoDetailFirstFrame(reveal, { ready.value }, reduceMotion)
            }
            fun frame(ms: Long) {
                clock.sendFrame(ms * 1_000_000L)
                runCurrent()
            }
            frame(1)
            frame(500)
            kotlin.test.assertEquals(0f, reveal.value)
            Snapshot.withMutableSnapshot { ready.value = true }
            runCurrent()
            frame(510)
            frame(550)
            assertTrue(reveal.value > 0f && reveal.value < 1f)
            frame(710)
            kotlin.test.assertEquals(1f, reveal.value)
            assertTrue(job.isCompleted)
        }
    }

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
        assertTrue(events.isEmpty())
        clock.sendFrame(++timestamp)
        runCurrent()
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

    @Test
    fun mountedCompanionHostSkipsOpeningPreviewAndRePrepareOnInPageVideoSwitch() {
        // Fresh entry with no reused or prepared player shows the opening preview and prepares a player.
        kotlin.test.assertTrue(
            shouldShowVideoDetailOpeningPreview(
                hasMountedStateHolder = false,
                reuseAtEntry = false,
                hasPreparedPlayer = false,
            ),
        )
        kotlin.test.assertFalse(
            shouldSkipVideoDetailEntryPlayerPrepare(
                hasMountedStateHolder = false,
                reuseAtEntry = false,
            ),
        )

        // Once StateHolder is mounted (e.g., tablet split-screen companion pane), switching to a new bvid
        // must keep StateHolder mounted without falling back to VideoDetailOpeningPreview or creating a new ExoPlayer.
        kotlin.test.assertFalse(
            shouldShowVideoDetailOpeningPreview(
                hasMountedStateHolder = true,
                reuseAtEntry = false,
                hasPreparedPlayer = false,
            ),
        )
        kotlin.test.assertTrue(
            shouldSkipVideoDetailEntryPlayerPrepare(
                hasMountedStateHolder = true,
                reuseAtEntry = false,
            ),
        )
    }
}
