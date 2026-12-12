package com.android.purebilibili.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class HomeFeedCollectionTest {
    @Test
    fun slowSourceIsCancelledAndCanCatchUpOnNextPage() = runTest {
        var cancelled = false
        val sources = listOf("mobile", "web")
        val first = collectHomeFeeds(sources, initial = true) { source ->
            if (source == "mobile") try { awaitCancellation() } finally { cancelled = true }
            Result.success(listOf(source))
        }
        assertEquals(listOf("web"), first.map { it.first })
        assertTrue(cancelled)
        val next = collectHomeFeeds(sources, initial = false) { source ->
            if (source == "mobile") delay(900)
            Result.success(listOf(source))
        }
        assertEquals(sources, next.map { it.first })
    }

    @Test
    fun firstPageKeepsUserOrderWithoutRestartingTheWindowForEachArrival() = runTest {
        val responses = collectHomeFeeds(listOf(250L, 10L, 500L), initial = true) { latency ->
            delay(latency)
            Result.success(listOf(latency))
        }
        assertEquals(listOf(250L, 10L), responses.map { it.first })
    }

    @Test
    fun emptyAndFailedResultsDoNotStartTheMergeWindow() = runTest {
        val sources = listOf("mobile", "desktop", "web")
        val results = collectHomeFeeds(sources, initial = true) { source ->
            when (source) {
                "desktop" -> Result.failure(IllegalStateException())
                "web" -> Result.success(emptyList())
                else -> { delay(3_000); Result.success(listOf("video")) }
            }
        }
        assertEquals(sources, results.map { it.first })
        assertEquals(listOf("video"), results.first().second.getOrThrow())
    }

    @Test
    fun sessionCancellationCannotBecomeAPartialSuccess() = runTest {
        assertFailsWith<CancellationException> {
            collectHomeFeeds(listOf("web", "mobile"), initial = true) {
                if (it == "mobile") throw CancellationException("session changed")
                Result.success(listOf(it))
            }
        }
    }
}
