package com.android.purebilibili.feature.space

import androidx.paging.PagingSource
import com.android.purebilibili.core.paging.ForwardPage
import com.android.purebilibili.core.paging.ForwardPagingSource
import com.android.purebilibili.data.model.response.FavoriteInfo
import com.android.purebilibili.data.model.response.VideoItem
import kotlin.random.Random
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal const val FAVORITE_RANDOM_BATCH_PAGE_COUNT = 2

internal data class FavoriteRandomPageSlot(val mediaId: Long, val pageNumber: Int)
internal data class CollectionDetailPageKey(val serverPage: Int? = null)
internal data class CollectionDetailServerPage(
    val items: List<VideoItem>,
    val hasMore: Boolean,
    val info: FavoriteInfo? = null,
    val invalidCount: Int = 0,
)
internal data class CollectionDetailPageChunk(val number: Int, val page: CollectionDetailServerPage)

/** 最早优先先读取收藏夹总数，再从末页向前翻页；随机漫游将全部分页洗牌后按批预加载并页内打乱。 */
internal fun collectionDetailPagingSource(
    ordinaryFavorite: Boolean,
    oldestFirst: Boolean,
    randomBrowse: Boolean = false,
    randomBatchPageCount: Int = FAVORITE_RANDOM_BATCH_PAGE_COUNT,
    random: Random = Random.Default,
    loadPage: suspend (Int) -> CollectionDetailServerPage,
): PagingSource<CollectionDetailPageKey, CollectionDetailPageChunk> {
    val seen = mutableSetOf<String>()
    var randomPageOrder: List<Int>? = null
    var cachedFirstPage: CollectionDetailServerPage? = null
    val effectiveBatchPages = randomBatchPageCount.coerceAtLeast(1)
    return ForwardPagingSource(CollectionDetailPageKey()) { key ->
        if (ordinaryFavorite && randomBrowse) {
            val initial = key.serverPage == null
            val firstPage = if (initial) loadPage(1) else cachedFirstPage
            val header = if (initial) requireNotNull(firstPage?.info) { localizedString(R.string.w14_spc_no_folder_info, "无法获取收藏夹信息") } else null
            val order = if (initial) {
                val totalPages = favoriteLastServerPage(requireNotNull(header).media_count)
                (1..totalPages).toList().shuffled(random)
            } else {
                checkNotNull(randomPageOrder) { localizedString(R.string.w14_spc_rand_not_init, "随机漫游页序未初始化") }
            }
            var cursor = key.serverPage ?: 0
            val batchSeen = mutableSetOf<String>()
            val batchItems = mutableListOf<VideoItem>()
            var batchInvalidCount = 0
            var collectedPages = 0
            var lastLoadedPage = 1
            while (cursor < order.size && collectedPages < effectiveBatchPages) {
                val pageNumber = order[cursor++]
                val response = if (pageNumber == 1 && firstPage != null) firstPage else loadPage(pageNumber)
                lastLoadedPage = pageNumber
                batchInvalidCount += response.invalidCount
                val fresh = response.items.filter { item ->
                    val itemKey = item.bvid.ifBlank { item.id.toString() }
                    itemKey !in seen && batchSeen.add(itemKey)
                }
                if (fresh.isNotEmpty()) {
                    batchItems += fresh
                    collectedPages += 1
                }
            }
            batchItems.shuffle(random)
            if (initial) {
                randomPageOrder = order
                cachedFirstPage = firstPage
            }
            seen += batchSeen
            val more = cursor < order.size
            val chunk = CollectionDetailPageChunk(
                number = lastLoadedPage,
                page = CollectionDetailServerPage(
                    items = batchItems,
                    hasMore = more,
                    info = header,
                    invalidCount = batchInvalidCount,
                ),
            )
            return@ForwardPagingSource ForwardPage(
                items = listOf(chunk),
                nextKey = if (more) CollectionDetailPageKey(cursor) else null,
            )
        }
        val initial = key.serverPage == null
        var number = key.serverPage ?: 1
        val first = loadPage(number)
        val header = if (initial && ordinaryFavorite) requireNotNull(first.info) { localizedString(R.string.w14_spc_no_folder_info, "无法获取收藏夹信息") } else null
        if (initial && oldestFirst) number = favoriteLastServerPage(requireNotNull(header).media_count)
        val response = if (number == (key.serverPage ?: 1)) first else loadPage(number)
        val items = (if (oldestFirst) response.items.asReversed() else response.items)
            .filter { seen.add(it.bvid.ifBlank { it.id.toString() }) }
        val more = items.isNotEmpty() && if (oldestFirst) number > 1 else response.hasMore
        val chunk = CollectionDetailPageChunk(number, response.copy(items = items, info = header ?: response.info, hasMore = more))
        ForwardPage(listOf(chunk), if (more) CollectionDetailPageKey(number + if (oldestFirst) -1 else 1) else null)
    }
}

/** 跨收藏夹随机漫游：将所有非空收藏夹的 (mediaId, pn) 统一洗牌，按批串行预加载并跨夹去重。 */
internal fun favoriteRandomAllPagingSource(
    randomBatchPageCount: Int = FAVORITE_RANDOM_BATCH_PAGE_COUNT,
    random: Random = Random.Default,
    loadFolders: suspend () -> List<Pair<Long, Int>>,
    loadSlot: suspend (FavoriteRandomPageSlot) -> CollectionDetailServerPage,
): PagingSource<CollectionDetailPageKey, CollectionDetailPageChunk> {
    val seen = mutableSetOf<String>()
    var randomSlots: List<FavoriteRandomPageSlot>? = null
    val effectiveBatchPages = randomBatchPageCount.coerceAtLeast(1)
    return ForwardPagingSource(CollectionDetailPageKey()) { key ->
        val initial = key.serverPage == null
        var expectedCount: Int? = null
        val slots = if (initial) {
            val folders = loadFolders().filter { (mediaId, count) -> mediaId > 0L && count > 0 }
            expectedCount = folders.sumOf { it.second }
            folders.flatMap { (mediaId, count) ->
                (1..favoriteLastServerPage(count)).map { pn -> FavoriteRandomPageSlot(mediaId, pn) }
            }.shuffled(random)
        } else {
            checkNotNull(randomSlots) { localizedString(R.string.w14_spc_cross_rand_not_init, "跨收藏夹随机队列未初始化") }
        }
        var cursor = key.serverPage ?: 0
        val batchSeen = mutableSetOf<String>()
        val batchItems = mutableListOf<VideoItem>()
        var batchInvalidCount = 0
        var collectedPages = 0
        while (cursor < slots.size && collectedPages < effectiveBatchPages) {
            val slot = slots[cursor++]
            val response = loadSlot(slot)
            batchInvalidCount += response.invalidCount
            val fresh = response.items.filter { item ->
                val itemKey = item.bvid.ifBlank { item.id.toString() }
                itemKey !in seen && batchSeen.add(itemKey)
            }
            if (fresh.isNotEmpty()) {
                batchItems += fresh
                collectedPages += 1
            }
        }
        batchItems.shuffle(random)
        if (initial) {
            randomSlots = slots
        }
        seen += batchSeen
        val more = cursor < slots.size
        val chunk = CollectionDetailPageChunk(
            number = cursor.coerceAtLeast(1),
            page = CollectionDetailServerPage(
                items = batchItems,
                hasMore = more,
                info = expectedCount?.let { FavoriteInfo(media_count = it) },
                invalidCount = batchInvalidCount,
            ),
        )
        ForwardPage(
            items = listOf(chunk),
            nextKey = if (more) CollectionDetailPageKey(cursor) else null,
        )
    }
}
