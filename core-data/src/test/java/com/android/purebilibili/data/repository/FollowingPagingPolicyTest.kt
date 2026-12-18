package com.android.purebilibili.data.repository

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FollowingPagingPolicyTest {

    @Test
    fun `single page user completes in one request without scheduling extra pages`() = runTest {
        val requestedPages = mutableListOf<Int>()
        val result = fetchFollowingMidsPaged(pageSize = 50, maxConcurrency = 3) { page ->
            requestedPages += page
            FollowingPageResult(mids = listOf(101L, 102L, 103L), total = 3)
        }
        assertEquals(listOf(1), requestedPages)
        assertEquals(setOf(101L, 102L, 103L), result.mids)
        assertTrue(result.complete)
    }

    @Test
    fun `multi-page following fetches remaining pages with bounded concurrency`() = runTest {
        val active = AtomicInteger(0)
        val peakActive = AtomicInteger(0)
        val requestedPages = mutableListOf<Int>()

        val result = fetchFollowingMidsPaged(pageSize = 2, maxConcurrency = 3, maxPages = 10) { page ->
            requestedPages += page
            val now = active.incrementAndGet()
            peakActive.accumulateAndGet(now, ::maxOf)
            try {
                delay(50)
                FollowingPageResult(
                    mids = listOf(page * 10L + 1L, page * 10L + 2L),
                    total = 14, // 7 pages total
                )
            } finally {
                active.decrementAndGet()
            }
        }

        assertEquals((1..7).toSet(), requestedPages.toSet())
        assertEquals(14, result.mids.size)
        assertTrue(result.complete)
        assertTrue(peakActive.get() in 2..3, "Expected bounded concurrency 2..3, got ${peakActive.get()}")
    }

    @Test
    fun `missing total falls back to sequential paging and stops on short page`() = runTest {
        val requestedPages = mutableListOf<Int>()
        val result = fetchFollowingMidsPaged(pageSize = 2, maxConcurrency = 3, maxPages = 10) { page ->
            requestedPages += page
            when (page) {
                1 -> FollowingPageResult(listOf(1L, 2L), total = 0)
                2 -> FollowingPageResult(listOf(3L, 4L), total = 0)
                3 -> FollowingPageResult(listOf(5L), total = 0)
                else -> error("should have stopped after short page 3")
            }
        }
        assertEquals(listOf(1, 2, 3), requestedPages)
        assertEquals(setOf(1L, 2L, 3L, 4L, 5L), result.mids)
        assertTrue(result.complete)
    }

    @Test
    fun `account change cancellation propagates without swallowing`() = runTest {
        var generation = 1
        assertFailsWith<CancellationException> {
            fetchFollowingMidsPaged(
                pageSize = 2,
                maxConcurrency = 2,
                ensureSessionValid = {
                    currentCoroutineContext().ensureActive()
                    if (generation != 1) throw CancellationException("Account switched")
                },
            ) { page ->
                if (page == 2) generation = 2
                FollowingPageResult(listOf(page.toLong(), page.toLong() + 100L), total = 6)
            }
        }
    }

    @Test
    fun `maxPages caps runaway total values`() = runTest {
        val requestedPages = mutableListOf<Int>()
        val result = fetchFollowingMidsPaged(pageSize = 2, maxConcurrency = 2, maxPages = 3) { page ->
            requestedPages += page
            FollowingPageResult(listOf(page * 10L + 1L, page * 10L + 2L), total = 10_000)
        }
        assertEquals(setOf(1, 2, 3), requestedPages.toSet())
        assertEquals(6, result.mids.size)
        assertFalse(result.complete)
    }

    @Test
    fun `failed page preserves other pages without marking the snapshot complete`() = runTest {
        val result = fetchFollowingMidsPaged(pageSize = 1) { page ->
            if (page == 2) null else FollowingPageResult(listOf(page.toLong()), total = 3)
        }
        assertEquals(setOf(1L, 3L), result.mids)
        assertFalse(result.complete)
        assertFalse(fetchFollowingMidsPaged { null }.complete)
        assertTrue(fetchFollowingMidsPaged { FollowingPageResult(emptyList(), 0) }.complete)
    }

    @Test
    fun `unknown total requires a successful final page and exact totals do not overfetch`() = runTest {
        val failed = fetchFollowingMidsPaged(pageSize = 1) { page ->
            if (page == 1) FollowingPageResult(listOf(1L), 0) else null
        }
        assertFalse(failed.complete)
        val full = fetchFollowingMidsPaged(pageSize = 1) { page ->
            assertEquals(1, page)
            FollowingPageResult(listOf(1L), 1)
        }
        assertTrue(full.complete)
    }
}
