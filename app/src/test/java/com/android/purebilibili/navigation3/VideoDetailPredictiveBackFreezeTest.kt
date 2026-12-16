package com.android.purebilibili.navigation3

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoDetailPredictiveBackFreezeTest {
    @Test
    fun videoAndBangumiPlayersShareThePredictiveBackFreeze() {
        assertTrue(
            shouldFreezeVideoDetailPredictiveBack(
                BiliPaiNavKey.VideoDetail(bvid = "BV1TEST"),
            )
        )
        assertTrue(
            shouldFreezeVideoDetailPredictiveBack(
                BiliPaiNavKey.BangumiPlayer(seasonId = 1L, epId = 2L),
            )
        )
        assertFalse(shouldFreezeVideoDetailPredictiveBack(BiliPaiNavKey.MainHost))
    }

    @Test
    fun predictiveGestureLatchesThroughSettleAndReleasesAfterCancel() {
        assertTrue(
            shouldLatchVideoDetailPredictiveBackFreeze(
                gestureActive = true,
                settleActive = false,
                wasLatched = false,
            )
        )
        assertTrue(
            shouldLatchVideoDetailPredictiveBackFreeze(
                gestureActive = false,
                settleActive = true,
                wasLatched = true,
            )
        )
        assertFalse(
            shouldLatchVideoDetailPredictiveBackFreeze(
                gestureActive = false,
                settleActive = false,
                wasLatched = true,
            )
        )
    }

    @Test
    fun ordinaryNavigationSettleDoesNotStartPredictiveFreeze() {
        assertFalse(
            shouldLatchVideoDetailPredictiveBackFreeze(
                gestureActive = false,
                settleActive = true,
                wasLatched = false,
            )
        )
    }
}
