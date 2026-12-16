package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.response.LiveRoom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** 接口可能限制实际页大小；不能用请求的 page_size 判断短页结束。 */
internal fun hasMoreFollowedLivePages(page: Int, returnedRoomCount: Int, totalPages: Int): Boolean =
    returnedRoomCount > 0 && (totalPages <= 0 || page < totalPages)

internal suspend fun collectFollowedLiveRooms(
    checkAccount: () -> Unit,
    load: suspend (Int) -> Result<LivePagedResult<LiveRoom>>,
): Result<LivePagedResult<LiveRoom>> {
    val rooms = linkedMapOf<Long, LiveRoom>()
    var total: Int? = null
    var page = 1
    var emptyPages = 0
    var lastPage = Int.MAX_VALUE
    while (true) {
        checkAccount()
        val count = total
        val estimated = if (count == null) 1 else ((count - rooms.size - 1) / 9 + 1).coerceIn(1, 3)
        val width = minOf(estimated, lastPage - page + 1)
        val results = coroutineScope {
            (page until page + width).map { async { load(it) } }.awaitAll()
        }
        checkAccount()
        for (result in results) {
            val data = result.getOrElse {
                if (it is CancellationException) throw it
                if (rooms.isEmpty()) return Result.failure(it)
                return Result.success(LivePagedResult(rooms.values.toList(), true, page, total))
            }
            if (data.totalPages > 0) lastPage = data.totalPages
            val before = rooms.size
            data.items.forEach { rooms[it.roomid] = it }
            emptyPages = if (rooms.size == before) emptyPages + 1 else 0
            total = data.totalCount ?: total
            page = data.nextPage
            if (!data.hasMore || page > lastPage || rooms.size >= (total ?: Int.MAX_VALUE) || emptyPages >= 2) {
                return Result.success(LivePagedResult(rooms.values.toList(), false, page, total))
            }
        }
    }
}
