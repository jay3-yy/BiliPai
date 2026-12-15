package com.android.purebilibili.core.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TodayWatchCollectionTest {
    private val account = AccountSessionIdentity(mid = 12L, generation = 1L)
    private val collection = TodayWatchCollection()
    private val progress = TodayWatchProgress()

    private fun session() = collection.session(true, account) { 12L }

    @Test
    fun disabledOrNotYetPublishedDoesNotEvenReadHistoryAccount() {
        assertNull(collection.session(true, account) { error("not enabled") })
        collection.setEnabled(true)
        assertNull(collection.session(false, account) { error("registration pending") })
        collection.setEnabled(false)
        assertNull(collection.session(true, account) { error("disable pending") })
    }

    @Test
    fun offThenOnBetweenHeartbeatsSkipsDisabledPlaybackAndRejectsQueuedSnapshot() {
        collection.setEnabled(true)
        val first = assertNotNull(session())
        progress.reset(first, 20L)
        assertEquals(30L, progress.advance(session(), 50L))
        collection.setEnabled(false)
        assertNull(session())
        collection.setEnabled(true)
        assertNotEquals(first, session())
        assertEquals(0L, progress.advance(session(), 80L))
        assertEquals(10L, progress.advance(session(), 90L))
    }

    @Test
    fun clearInvalidatesPendingWritesWithoutTurningLearningOn() {
        collection.invalidate()
        assertNull(session())
        collection.setEnabled(true)
        val pending = assertNotNull(session())
        progress.reset(pending, 0L)
        collection.invalidate()
        assertNotEquals(pending, session())
        assertEquals(0L, progress.advance(session(), 30L))
        assertEquals(15L, progress.advance(session(), 45L))
        collection.setEnabled(false)
        collection.invalidate()
        assertNull(session())
    }

    @Test
    fun switchingHistoryAccountOrReturningToSameAccountStartsANewBaseline() {
        collection.setEnabled(true)
        progress.reset(session(), 0L)
        val other = collection.session(true, account) { 99L }
        assertEquals(0L, progress.advance(other, 25L))
        assertEquals(10L, progress.advance(other, 35L))
        val returned = collection.session(true, account.copy(generation = 3L)) { 99L }
        assertEquals(0L, progress.advance(returned, 50L))
        assertEquals(0L, progress.advance(returned, 45L))
        assertEquals(45L, progress.advance(returned, 200L))
    }
}
