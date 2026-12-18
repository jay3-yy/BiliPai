package com.android.purebilibili.feature.video.usecase

import com.android.purebilibili.data.model.response.PlayUrlData
import com.android.purebilibili.data.model.response.PlayerInfoData
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.repository.VideoRepository.InitialPlayback
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ConfirmedPlaybackDataTest {
    private val info = ViewInfo(bvid = "BV1confirmed", cid = 22L)

    private fun selected(data: PlayUrlData) = PlaybackSelectionResult(
        videoUrl = "https://example.com/video.m4s",
        audioUrl = null,
        actualQuality = data.quality,
        isDashPlayback = true,
        cachedDashVideos = emptyList(),
        cachedDashAudios = emptyList(),
        switchableQualityIds = listOf(data.quality),
        qualityIds = listOf(data.quality),
        qualityLabels = listOf("HD"),
    )

    @Test
    fun historyOverlapsPlaybackAndPreservesConfirmedPageAndZeroProgress() = runTest {
        val playData = PlayUrlData(quality = 80)
        val history = PlayerInfoData(lastPlayCid = info.cid, lastPlayTime = 0L)
        val stages = mutableListOf<Pair<PlaybackDataLoadStage, Long>>()
        var selections = 0
        var prepared: PlaybackSelectionResult? = null
        var preparedAt: Long? = null
        val result = loadConfirmedPlaybackData(
            info = info,
            loadPlayData = { delay(100); InitialPlayback(playData) },
            loadHistory = { confirmed ->
                assertSame(info, confirmed)
                delay(300)
                history
            },
            onStage = { stages += it to testScheduler.currentTime },
            selectPlayback = { data ->
                assertSame(playData, data)
                selections++
                delay(50)
                selected(data)
            },
            onPlaybackSelectionReady = { confirmedCid, selection ->
                assertEquals(info.cid, confirmedCid)
                prepared = selection
                preparedAt = testScheduler.currentTime
            },
        ).getOrThrow()

        // 取流和选轨都可与历史读取重叠，预缓冲与正式播放必须拿到同一份结果。
        assertEquals(300L, testScheduler.currentTime)
        assertEquals(150L, preparedAt)
        assertEquals(1, selections)
        assertSame(prepared, result.selection)
        assertSame(playData, result.playData)
        assertSame(history, result.history)
        assertEquals(0L, result.history?.resumePositionMs(info.cid))
        assertEquals(
            listOf(
                PlaybackDataLoadStage.HISTORY_REQUEST_STARTED to 0L,
                PlaybackDataLoadStage.PLAY_URL_READY to 100L,
                PlaybackDataLoadStage.HISTORY_REQUEST_FINISHED to 300L,
            ),
            stages,
        )
    }

    @Test
    fun qualitySupplementSurvivesHistoryWaitWithoutHoldingUpPlayback() = runTest {
        for (delayMs in listOf(10L, 200L)) {
            val startedAt = testScheduler.currentTime
            val enriched = PlayUrlData(quality = 80)
            val supplement = async { delay(delayMs); enriched }
            val result = loadConfirmedPlaybackData(
                info = info,
                loadPlayData = { InitialPlayback(PlayUrlData(quality = 64), supplement) },
                loadHistory = { delay(100); null },
                selectPlayback = { selected(it) },
            ).getOrThrow()
            assertEquals(100L, testScheduler.currentTime - startedAt)
            assertEquals(64, result.selection.actualQuality)
            assertSame(enriched, result.qualitySupplement?.await())
        }
    }

    @Test
    fun unavailableHistoryKeepsPlayableDataAndUnknownProgress() = runTest {
        val playData = PlayUrlData(quality = 64)
        val result = loadConfirmedPlaybackData(
            info = info,
            loadPlayData = { delay(100); InitialPlayback(playData) },
            loadHistory = { null },
            selectPlayback = { selected(it) },
        ).getOrThrow()

        assertSame(playData, result.playData)
        assertNull(result.history)
    }

    @Test
    fun missingPlayUrlCancelsUnfinishedHistory() = runTest {
        val historyStarted = CompletableDeferred<Unit>()
        var historyCancelled = false
        var preparationStarted = false
        val result = loadConfirmedPlaybackData(
            info = info,
            loadPlayData = { historyStarted.await(); null },
            loadHistory = {
                try {
                    historyStarted.complete(Unit)
                    awaitCancellation()
                } finally {
                    historyCancelled = true
                }
            },
            selectPlayback = { error("No stream data to select") },
            onPlaybackSelectionReady = { _, _ -> preparationStarted = true },
        )

        assertTrue(result.isFailure)
        assertTrue(historyCancelled)
        assertFalse(preparationStarted)
    }

    @Test
    fun noPlayableTrackCancelsHistoryAndSkipsPreparation() = runTest {
        val started = CompletableDeferred<Unit>()
        var cancelled = false
        val result = loadConfirmedPlaybackData(
            info = info,
            loadPlayData = { started.await(); InitialPlayback(PlayUrlData()) },
            loadHistory = {
                try {
                    started.complete(Unit)
                    awaitCancellation()
                } finally {
                    cancelled = true
                }
            },
            selectPlayback = { null },
            onPlaybackSelectionReady = { _, _ -> error("No playable track") },
        )
        assertTrue(result.exceptionOrNull() is NoPlayableStreamException)
        assertTrue(cancelled)
    }

    @Test
    fun cancellingVideoLoadCancelsBothRequests() = runTest {
        val playStarted = CompletableDeferred<Unit>()
        val historyStarted = CompletableDeferred<Unit>()
        var playCancelled = false
        var historyCancelled = false
        val load = async {
            loadConfirmedPlaybackData(
                info = info,
                selectPlayback = { error("Cancelled load") },
                loadPlayData = {
                    try {
                        playStarted.complete(Unit)
                        awaitCancellation()
                    } finally {
                        playCancelled = true
                    }
                },
                loadHistory = {
                    try {
                        historyStarted.complete(Unit)
                        awaitCancellation()
                    } finally {
                        historyCancelled = true
                    }
                },
            )
        }
        playStarted.await()
        historyStarted.await()
        load.cancelAndJoin()

        assertTrue(playCancelled)
        assertTrue(historyCancelled)
        assertTrue(load.isCancelled)
    }
}
