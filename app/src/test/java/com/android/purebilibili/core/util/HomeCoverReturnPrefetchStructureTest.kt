package com.android.purebilibili.core.util

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class HomeCoverReturnPrefetchStructureTest {
    @Test
    fun gestureAndCommitShareOneBatchAndCancellationAllowsTheNextReturn() = runTest {
        val work = HomeCoverReturnPrefetch()
        val events = mutableListOf<String>()
        work.start(this) {
            events += "preview"
            try {
                awaitCancellation()
            } finally {
                events += "cancel"
            }
        }
        runCurrent()
        work.start(this) { events += "duplicate" }
        runCurrent()
        assertEquals(listOf("preview"), events)
        work.cancel()
        runCurrent()
        work.start(this) { events += "next preview" }
        runCurrent()
        work.start(this) { events += "commit" }
        runCurrent()
        assertEquals(listOf("preview", "cancel", "next preview"), events)
        work.cancel()
        work.start(this) { events += "back button" }
        runCurrent()
        assertEquals("back button", events.last())
    }
}
