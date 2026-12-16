package com.android.purebilibili.data.repository

import org.junit.Assert.*
import org.junit.Test
import com.android.purebilibili.data.model.response.LiveRoom
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield

class FollowedLivePaginationPolicyTest {
    @Test
    fun `stop once unique streaming rooms are collected even with many offline pages`() = runBlocking {
        val pages = mutableListOf<Int>()
        val result = collectFollowedLiveRooms({}) { page ->
            pages += page
            val ids = if (page == 1) 1L..9L else 9L..11L
            Result.success(LivePagedResult(ids.map { LiveRoom(roomid = it) }, true, page + 1, 11, 56))
        }.getOrThrow()
        assertEquals(listOf(1, 2), pages)
        assertEquals(11, result.items.size)
        assertFalse(result.hasMore)
    }

    @Test
    fun `batches are bounded and preserve server order`() = runBlocking {
        var active = 0
        var peak = 0
        val result = collectFollowedLiveRooms({}) { page ->
            active++
            peak = maxOf(active, peak)
            yield()
            active--
            val rooms = (1..9).map { LiveRoom(roomid = (page - 1) * 9L + it) }
            Result.success(LivePagedResult(rooms, true, page + 1, 45, 55))
        }.getOrThrow()
        assertEquals(3, peak)
        assertEquals((1L..45L).toList(), result.items.map { it.roomid })
    }

    @Test
    fun `ten returned rooms without metadata do not end pagination`() {
        assertTrue(hasMoreFollowedLivePages(1, 10, 0))
        assertTrue(hasMoreFollowedLivePages(2, 3, 0))
        assertFalse(hasMoreFollowedLivePages(3, 0, 0))
    }
    @Test
    fun `explicit last page and empty responses terminate`() {
        assertTrue(hasMoreFollowedLivePages(1, 10, 3))
        assertFalse(hasMoreFollowedLivePages(3, 10, 3))
        assertFalse(hasMoreFollowedLivePages(2, 0, 3))
    }
}
