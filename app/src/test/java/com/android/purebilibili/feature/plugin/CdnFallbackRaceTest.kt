package com.android.purebilibili.feature.plugin

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class CdnFallbackRaceTest {
    @Test
    fun verifiedRangeWinsAndClosesStalledProbe() = runTest {
        var released = false
        val choice = firstVerifiedCdn(listOf("stalled", "rejected", "valid"), 2_000) {
            when (it) {
                "stalled" -> try { awaitCancellation() } finally { released = true }
                "rejected" -> throw IOException("invalid range")
                else -> delay(75)
            }
        }
        assertEquals("valid", choice)
        assertEquals(75L, testScheduler.currentTime)
        assertTrue(released)
    }

    @Test
    fun timeoutAndRejectedRangesReturnNoCandidateButCancellationPropagates() = runTest {
        assertNull(firstVerifiedCdn(listOf(1, 2), 500) { if (it == 1) throw IOException() else awaitCancellation() })
        assertEquals(500L, testScheduler.currentTime)
        assertFailsWith<CancellationException> {
            firstVerifiedCdn(listOf(1), 500) { throw CancellationException("left page") }
        }
    }
}
