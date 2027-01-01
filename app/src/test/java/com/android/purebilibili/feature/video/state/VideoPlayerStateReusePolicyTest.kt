package com.android.purebilibili.feature.video.state

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoPlayerStateReusePolicyTest {

    @Test
    fun `decoded orientation only belongs to the matching video and primary part can update cache`() {
        val primary = DecodedVideoOrientation("B", 11L, vertical = true)
        val otherPart = DecodedVideoOrientation("B", 22L, vertical = false)
        val detail = com.android.purebilibili.data.model.response.ViewInfo(
            bvid = "B", cid = 11L, pages = listOf(
                com.android.purebilibili.data.model.response.Page(cid = 11L, page = 1, part = "P1"),
                com.android.purebilibili.data.model.response.Page(cid = 22L, page = 2, part = "P2"),
            ),
        )
        assertFalse(primary.isPrimaryPage(null))
        assertFalse(primary.isPrimaryPage(detail.copy(bvid = "A")))
        assertFalse(primary.matches(detail.copy(cid = 22L)))
        assertTrue(primary.isPrimaryPage(detail))
        assertTrue(otherPart.matches(detail.copy(cid = 22L)))
        assertFalse(otherPart.isPrimaryPage(detail.copy(cid = 22L)))
    }


    @Test
    fun `does not reuse mini player when route cid mismatches current cid`() {
        assertFalse(
            shouldReuseMiniPlayerAtEntry(
                isMiniPlayerActive = true,
                miniPlayerBvid = "BV1same",
                miniPlayerCid = 1001L,
                hasMiniPlayerInstance = true,
                requestBvid = "BV1same",
                requestCid = 2002L
            )
        )
    }

    @Test
    fun sessionInactive_suspendsLocalPlayback() {
        assertTrue(shouldSuspendLocalPlaybackWhenSessionInactive(playbackSessionActive = false))
        assertFalse(shouldSuspendLocalPlaybackWhenSessionInactive(playbackSessionActive = true))
        assertFalse(
            shouldSuspendLocalPlaybackWhenSessionInactive(
                playbackSessionActive = false,
                isOwnedByPlaybackHandoff = true,
            )
        )
        assertTrue(
            shouldTreatPlayerAsOwnedByPlaybackHandoff(
                isMiniPlayerActive = true,
                isPlayerManaged = true,
                isMiniMode = true,
            )
        )
        assertFalse(
            shouldTreatPlayerAsOwnedByPlaybackHandoff(
                isMiniPlayerActive = true,
                isPlayerManaged = true,
                isMiniMode = false,
            )
        )
    }

    @Test
    fun audioBarHandoffKeepsTheTransferredPlayerAfterDetailBecomesInactive() {
        val ownedByHandoff = shouldTreatPlayerAsOwnedByPlaybackHandoff(
            isMiniPlayerActive = true,
            isPlayerManaged = true,
            isMiniMode = false,
            isLeavingByNavigation = true,
            isAudioNowPlayingActive = true,
        )
        assertTrue(ownedByHandoff)
        assertFalse(
            shouldSuspendLocalPlaybackWhenSessionInactive(
                playbackSessionActive = false,
                isOwnedByPlaybackHandoff = ownedByHandoff,
            )
        )
        assertTrue(
            shouldResumeSuspendedLocalPlayback(
                playbackSessionActive = false,
                entryTransitionFinished = false,
                isOwnedByPlaybackHandoff = ownedByHandoff,
            )
        )
    }

    @Test
    fun suspendedPlaybackResumesOnlyWhenActiveReadyOrOwnedByHandoffOrAudioMode() {
        assertFalse(
            shouldResumeSuspendedLocalPlayback(
                playbackSessionActive = false,
                entryTransitionFinished = true,
                isOwnedByPlaybackHandoff = false,
                isOwnedByAudioMode = false,
            )
        )
        assertFalse(
            shouldResumeSuspendedLocalPlayback(
                playbackSessionActive = true,
                entryTransitionFinished = false,
                isOwnedByPlaybackHandoff = false,
                isOwnedByAudioMode = false,
            )
        )
        assertTrue(
            shouldResumeSuspendedLocalPlayback(
                playbackSessionActive = true,
                entryTransitionFinished = true,
                isOwnedByPlaybackHandoff = false,
                isOwnedByAudioMode = false,
            )
        )
        assertTrue(
            shouldResumeSuspendedLocalPlayback(
                playbackSessionActive = false,
                entryTransitionFinished = false,
                isOwnedByPlaybackHandoff = true,
                isOwnedByAudioMode = false,
            )
        )
        assertTrue(
            shouldResumeSuspendedLocalPlayback(
                playbackSessionActive = false,
                entryTransitionFinished = false,
                isOwnedByPlaybackHandoff = false,
                isOwnedByAudioMode = true,
            )
        )
    }

    @Test
    fun audioModeKeepsTheSharedPlayerWhenTheSourceDetailBecomesInactive() {
        assertFalse(
            shouldSuspendLocalPlaybackWhenSessionInactive(
                playbackSessionActive = false,
                isOwnedByAudioMode = true,
            )
        )
        assertTrue(
            shouldSuspendLocalPlaybackWhenSessionInactive(
                playbackSessionActive = false,
                isOwnedByAudioMode = false,
            )
        )
    }

    @Test
    fun audioSessionDoesNotKeepCoveredOrReplacedDetailPlaying() {
        assertFalse(
            shouldTreatPlayerAsOwnedByPlaybackHandoff(
                isMiniPlayerActive = true,
                isPlayerManaged = true,
                isMiniMode = false,
                isLeavingByNavigation = false,
                isAudioNowPlayingActive = true,
            )
        )
        assertFalse(
            shouldTreatPlayerAsOwnedByPlaybackHandoff(
                isMiniPlayerActive = true,
                isPlayerManaged = false,
                isMiniMode = false,
                isLeavingByNavigation = true,
                isAudioNowPlayingActive = true,
            )
        )
    }

    @Test
    fun foreignPlayback_haltsOnlyWhenIncomingDiffersAndActive() {
        assertTrue(
            shouldHaltForeignPlaybackOnVideoEntry(
                incomingBvid = "BV_new",
                activeBvid = "BV_old",
                isPlaybackLikelyActive = true
            )
        )
        assertFalse(
            shouldHaltForeignPlaybackOnVideoEntry(
                incomingBvid = "BV_same",
                activeBvid = "BV_same",
                isPlaybackLikelyActive = true
            )
        )
        assertFalse(
            shouldHaltForeignPlaybackOnVideoEntry(
                incomingBvid = "BV_new",
                activeBvid = "BV_old",
                isPlaybackLikelyActive = false
            )
        )
        assertFalse(
            shouldHaltForeignPlaybackOnVideoEntry(
                incomingBvid = "BV_new",
                activeBvid = null,
                isPlaybackLikelyActive = true
            )
        )
    }

    @Test
    fun `reuses mini player when route cid is missing but bvid matches active player`() {
        assertTrue(
            shouldReuseMiniPlayerAtEntry(
                isMiniPlayerActive = true,
                miniPlayerBvid = "BV1same",
                miniPlayerCid = 1001L,
                hasMiniPlayerInstance = true,
                requestBvid = "BV1same",
                requestCid = 0L
            )
        )
    }

    @Test
    fun `does not restore cached state when requested cid differs`() {
        assertFalse(
            shouldRestoreCachedUiState(
                cachedBvid = "BV1same",
                cachedCid = 1001L,
                requestBvid = "BV1same",
                requestCid = 2002L
            )
        )
    }

    @Test
    fun `restores cached state when request cid is unknown but bvid matches`() {
        assertTrue(
            shouldRestoreCachedUiState(
                cachedBvid = "BV1same",
                cachedCid = 1001L,
                requestBvid = "BV1same",
                requestCid = 0L
            )
        )
    }
}
