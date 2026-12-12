package com.android.purebilibili.data.repository

import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SuggestionRequestsTest {
    @Test
    fun concurrentReadersShareOnlyWhileRunningAndCancelIndependently() = runTest {
        val requests = SuggestionRequests<String>(3_000)
        val release = CompletableDeferred<Unit>()
        var calls = 0
        suspend fun read() = requests.load("abc", 1, "A", { true }) {
            calls++
            release.await()
            Result.success(listOf("abc"))
        }
        val first = async { read() }
        val second = async { read() }
        yield()
        first.cancelAndJoin()
        release.complete(Unit)
        assertEquals(listOf("abc"), second.await().getOrThrow())
        assertEquals(1, calls)
        read()
        assertEquals(2, calls)
    }

    @Test
    fun identicalQueriesInDifferentSessionsNeverShareResults() = runTest {
        val requests = SuggestionRequests<String>(3_000)
        val release = CompletableDeferred<Unit>()
        val pending = async {
            requests.load("abc", 1, "A", { true }) {
                release.await()
                Result.success(listOf("first"))
            }
        }
        yield()
        try {
            for ((generation, scope) in listOf(2L to "A", 1L to "B")) {
                val result = requests.load("abc", generation, scope, { true }) { Result.success(listOf("new")) }
                assertEquals(listOf("new"), result.getOrThrow())
            }
        } finally {
            release.complete(Unit)
        }
        assertEquals(listOf("first"), pending.await().getOrThrow())
    }

    @Test
    fun changedSessionRejectsLateResultsAndTimeoutIsLocal() = runTest {
        val requests = SuggestionRequests<String>(50)
        var current = true
        assertFailsWith<CancellationException> {
            requests.load("abc", 1, "A", { current }) {
                current = false
                Result.success(listOf("old"))
            }
        }
        val expired = requests.load("abc", 2, "B", { true }) { awaitCancellation() }
        assertTrue(expired.exceptionOrNull() is SocketTimeoutException)
    }
}
