package com.android.purebilibili.feature.home

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import com.android.purebilibili.core.util.BackgroundLane
import com.android.purebilibili.core.util.ImageLoadPriority
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeCoverPreloadSchedulerTest {
    @Test
    fun reversingWithinTheSameRowAndStoppingBypassesTheScrollThrottle() = runTest {
        val visible = mutableStateOf<IntRange?>(10..13)
        val motion = mutableStateOf(HomeCoverScrollMotion(true, HomeScrollDirection.FORWARD))
        val windows = MutableStateFlow(HomeCoverPreloadWindow())
        val producer = launch {
            produceHomeCoverPreloadWindows(
                motion = { motion.value }, visibleVideoRange = visible, visibleItemCount = { 4 },
                totalItemCount = 30, columns = 2, isLowRamDevice = false, isMeteredNetwork = false,
                maxItems = 12, windowFlow = windows,
            )
        }
        runCurrent()
        assertEquals(14..15, windows.value.near)
        Snapshot.withMutableSnapshot { motion.value = HomeCoverScrollMotion(true, HomeScrollDirection.BACKWARD) }
        runCurrent()
        assertEquals(8..9, windows.value.near)
        assertTrue(windows.value.backward)
        assertEquals(null, windows.value.far)
        Snapshot.withMutableSnapshot { motion.value = motion.value.copy(scrolling = false) }
        runCurrent()
        assertEquals(4..7, windows.value.far)
        assertEquals(0L, testScheduler.currentTime)
        Snapshot.withMutableSnapshot { visible.value = null }
        runCurrent()
        assertTrue(windows.value.isEmpty)
        producer.cancelAndJoin()
    }

    @Test
    fun backwardScrollLoadsClosestFirstAndRefreshesRecentlyUsedCovers() = runTest {
        val windows = MutableStateFlow(resolveHomeCoverPreloadWindow(
            visibleVideoRange = 10..13, totalItemCount = 30, columns = 2, visibleRowCount = 2,
            direction = HomeScrollDirection.BACKWARD, isScrolling = false,
            isDataSaverActive = false, isLowRamDevice = false,
        ))
        val ledger = HomeCoverPrefetchLedger(capacity = 2)
        ledger.recordPrefetched("9")
        ledger.recordPrefetched("old")
        val started = mutableListOf<Int>()
        val page = launch {
            consumeHomeCoverPreloadWindows(windows, ImageLoadPriority(), { !ledger.isPrefetched(it.toString()) }) { _, index, _ ->
                started += index
                ledger.recordPrefetched(index.toString())
            }
        }
        runCurrent()
        assertEquals(listOf(8), started)
        assertTrue(ledger.isPrefetched("9"))
        assertFalse(ledger.isPrefetched("old"))
        advanceTimeBy(1_000)
        assertEquals(listOf(8, 7, 6, 5, 4), started)
        page.cancelAndJoin()
    }

    @Test
    fun nearLaneProgressesWhileFarLaneWaitsAndLoads() = runTest {
        val windows = MutableStateFlow(HomeCoverPreloadWindow(far = 3..3))
        val started = mutableListOf<Pair<BackgroundLane, Int>>()
        val page = launch {
            consumeHomeCoverPreloadWindows(windows, ImageLoadPriority()) { lane, index, _ ->
                started += lane to index
                if (lane == BackgroundLane.FAR) awaitCancellation()
            }
        }
        runCurrent()
        windows.value = HomeCoverPreloadWindow(near = 1..1, far = 3..3)
        runCurrent()
        assertEquals(listOf(BackgroundLane.NEAR to 1), started)
        advanceTimeBy(220)
        runCurrent()
        assertTrue((BackgroundLane.FAR to 3) in started)
        windows.value = HomeCoverPreloadWindow(near = 5..5)
        runCurrent()
        assertTrue((BackgroundLane.NEAR to 5) in started)
        page.cancelAndJoin()
    }

    @Test
    fun cachedCoversDoNotConsumeFarQuietWindows() = runTest {
        val windows = MutableStateFlow(HomeCoverPreloadWindow(far = 3..4))
        val started = mutableListOf<Int>()
        val page = launch {
            consumeHomeCoverPreloadWindows(
                windowFlow = windows,
                priority = ImageLoadPriority(),
                needsPreload = { it != 3 },
            ) { _, index, _ -> started += index }
        }
        advanceTimeBy(220)
        runCurrent()
        assertEquals(listOf(4), started)
        page.cancelAndJoin()
    }

    @Test
    fun scrollingDiscardsFarRequestStillWaitingForQuiet() = runTest {
        val windows = MutableStateFlow(HomeCoverPreloadWindow(far = 3..5))
        val started = mutableListOf<Int>()
        val page = launch {
            consumeHomeCoverPreloadWindows(windows, ImageLoadPriority()) { _, index, _ -> started += index }
        }
        runCurrent()
        advanceTimeBy(100)
        windows.value = HomeCoverPreloadWindow(near = 8..8)
        runCurrent()
        advanceTimeBy(500)
        runCurrent()
        assertEquals(listOf(8), started)
        page.cancelAndJoin()
    }

    @Test
    fun windowChangeFinishesActiveRequestThenSkipsOldTail() = runTest {
        val windows = MutableStateFlow(HomeCoverPreloadWindow(near = 1..2))
        val finishFirst = CompletableDeferred<Unit>()
        val started = mutableListOf<Int>()
        var firstFinished = false
        val page = launch {
            consumeHomeCoverPreloadWindows(windows, ImageLoadPriority()) { _, index, _ ->
                started += index
                if (index == 1) {
                    finishFirst.await()
                    firstFinished = true
                }
            }
        }
        runCurrent()
        windows.value = HomeCoverPreloadWindow(near = 10..11)
        runCurrent()
        assertEquals(listOf(1), started)
        assertFalse(firstFinished)
        finishFirst.complete(Unit)
        runCurrent()
        assertTrue(firstFinished)
        assertEquals(listOf(1, 10, 11), started)
        page.cancelAndJoin()
    }

    @Test
    fun leavingPageCancelsBothLanesAndDoesNotStartQueuedRequests() = runTest {
        val windows = MutableStateFlow(HomeCoverPreloadWindow(near = 1..2, far = 3..4))
        val started = mutableListOf<Int>()
        val cancelled = mutableListOf<Int>()
        val page = launch {
            consumeHomeCoverPreloadWindows(windows, ImageLoadPriority()) { _, index, _ ->
                started += index
                try { awaitCancellation() } finally { cancelled += index }
            }
        }
        advanceTimeBy(220)
        runCurrent()
        assertEquals(setOf(1, 3), started.toSet())
        page.cancelAndJoin()
        windows.value = HomeCoverPreloadWindow(near = 8..8)
        advanceTimeBy(500)
        runCurrent()
        assertEquals(setOf(1, 3), cancelled.toSet())
        assertEquals(2, started.size)
    }
}
