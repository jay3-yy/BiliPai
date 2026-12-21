package com.android.purebilibili.feature.video.playback.policy

import com.android.purebilibili.feature.video.playback.next.NextWatchSuggestion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NextContinuationPreheaterTest {

    @Test
    fun `explicit continuation filter allows next part, season episode, and playlist item but excludes speculative recommendation`() {
        val nextPart = NextWatchSuggestion(
            sourceBvid = "BV1source",
            sourceCid = 100L,
            bvid = "BV1source",
            cid = 200L,
            title = "P2",
            cover = "",
            label = "下一分 P",
            pageIndex = 1,
        )
        val nextSeason = NextWatchSuggestion(
            sourceBvid = "BV1source",
            sourceCid = 100L,
            bvid = "BV1nextSeason",
            cid = 300L,
            title = "Ep2",
            cover = "",
            label = "合集下一集",
        )
        val nextPlaylist = NextWatchSuggestion(
            sourceBvid = "BV1source",
            sourceCid = 100L,
            bvid = "BV1queue",
            cid = 0L,
            title = "Queue 2",
            cover = "",
            label = "接下来观看",
            playlistIndex = 2,
        )
        val relatedRecommendation = NextWatchSuggestion(
            sourceBvid = "BV1source",
            sourceCid = 100L,
            bvid = "BV1related",
            cid = 0L,
            title = "Related",
            cover = "",
            label = "推荐观看",
        )
        val sameItem = NextWatchSuggestion(
            sourceBvid = "BV1source",
            sourceCid = 100L,
            bvid = "BV1source",
            cid = 100L,
            title = "Same",
            cover = "",
            label = "Same",
            pageIndex = 0,
        )

        assertTrue(isExplicitContinuationSuggestion(nextPart))
        assertTrue(isExplicitContinuationSuggestion(nextSeason))
        assertTrue(isExplicitContinuationSuggestion(nextPlaylist))
        assertFalse(isExplicitContinuationSuggestion(relatedRecommendation))
        assertFalse(isExplicitContinuationSuggestion(sameItem))
    }

    @Test
    fun `prewarm delay scales with playback speed and skips too-short or finished items`() {
        assertEquals(
            35_000L,
            resolveNextContinuationPrewarmDelayMs(
                durationMs = 60_000L,
                positionMs = 0L,
                playbackSpeed = 1.0f,
                leadMs = 25_000L,
            )
        )
        assertEquals(
            17_500L,
            resolveNextContinuationPrewarmDelayMs(
                durationMs = 60_000L,
                positionMs = 0L,
                playbackSpeed = 2.0f,
                leadMs = 25_000L,
            )
        )
        assertEquals(
            0L,
            resolveNextContinuationPrewarmDelayMs(
                durationMs = 60_000L,
                positionMs = 45_000L,
                playbackSpeed = 1.0f,
                leadMs = 25_000L,
            )
        )
        assertNull(
            resolveNextContinuationPrewarmDelayMs(
                durationMs = 8_000L,
                positionMs = 0L,
                playbackSpeed = 1.0f,
            )
        )
        assertNull(
            resolveNextContinuationPrewarmDelayMs(
                durationMs = 60_000L,
                positionMs = 59_500L,
                playbackSpeed = 1.0f,
            )
        )
    }

    @Test
    fun `shouldPrewarmNextContinuation enforces wifi, data saver, user toggle, and foreground mode`() {
        val nextPart = NextWatchSuggestion(
            sourceBvid = "BV1source",
            sourceCid = 100L,
            bvid = "BV1source",
            cid = 200L,
            title = "P2",
            cover = "",
            label = "下一分 P",
            pageIndex = 1,
        )

        assertTrue(
            shouldPrewarmNextContinuation(
                prefetchVideoEnabled = true,
                isOnWifiWithoutCellular = true,
                isDataSaverActive = false,
                isAudioOnlyMode = false,
                isPortraitPlaybackSessionActive = false,
                suggestion = nextPart,
            )
        )
        assertFalse(
            shouldPrewarmNextContinuation(
                prefetchVideoEnabled = false,
                isOnWifiWithoutCellular = true,
                isDataSaverActive = false,
                isAudioOnlyMode = false,
                isPortraitPlaybackSessionActive = false,
                suggestion = nextPart,
            )
        )
        assertFalse(
            shouldPrewarmNextContinuation(
                prefetchVideoEnabled = true,
                isOnWifiWithoutCellular = false,
                isDataSaverActive = false,
                isAudioOnlyMode = false,
                isPortraitPlaybackSessionActive = false,
                suggestion = nextPart,
            )
        )
        assertFalse(
            shouldPrewarmNextContinuation(
                prefetchVideoEnabled = true,
                isOnWifiWithoutCellular = true,
                isDataSaverActive = true,
                isAudioOnlyMode = false,
                isPortraitPlaybackSessionActive = false,
                suggestion = nextPart,
            )
        )
        assertFalse(
            shouldPrewarmNextContinuation(
                prefetchVideoEnabled = true,
                isOnWifiWithoutCellular = true,
                isDataSaverActive = false,
                isAudioOnlyMode = true,
                isPortraitPlaybackSessionActive = false,
                suggestion = nextPart,
            )
        )
        assertFalse(
            shouldPrewarmNextContinuation(
                prefetchVideoEnabled = true,
                isOnWifiWithoutCellular = true,
                isDataSaverActive = false,
                isAudioOnlyMode = false,
                isPortraitPlaybackSessionActive = true,
                suggestion = nextPart,
            )
        )
        assertFalse(
            shouldPrewarmNextContinuation(
                prefetchVideoEnabled = true,
                isOnWifiWithoutCellular = true,
                isDataSaverActive = false,
                isAudioOnlyMode = false,
                isPortraitPlaybackSessionActive = false,
                suggestion = nextPart,
                isSlowNetwork = true,
            )
        )
    }
}
