package com.android.purebilibili.feature.space

import androidx.paging.PagingSource
import com.android.purebilibili.core.paging.ForwardPage
import com.android.purebilibili.core.paging.ForwardPagingSource
import com.android.purebilibili.data.model.response.FavoriteInfo
import com.android.purebilibili.data.model.response.VideoItem
import kotlin.random.Random

internal data class CollectionDetailPageKey(val serverPage: Int? = null)
internal data class CollectionDetailServerPage(
    val items: List<VideoItem>,
    val hasMore: Boolean,
    val info: FavoriteInfo? = null,
    val invalidCount: Int = 0,
)
internal data class CollectionDetailPageChunk(val number: Int, val page: CollectionDetailServerPage)

/**
 * 收藏/合集详情分页源。
 *
 * - 普通收藏夹随机排序时传入 [shuffle] = true，走客户端“打乱服务器页再分批拉取”的随机分页；
 * - 其余情况（默认、最早优先、最多播放、最近投稿、合集/系列）仍走顺序分页。
 */
internal fun collectionDetailPagingSource(
    ordinaryFavorite: Boolean,
    oldestFirst: Boolean,
    shuffle: Boolean = false,
    random: Random = Random.Default,
    loadPage: suspend (Int) -> CollectionDetailServerPage,
): PagingSource<CollectionDetailPageKey, CollectionDetailPageChunk> =
    if (shuffle && ordinaryFavorite) {
        randomCollectionDetailPagingSource(loadPage, random)
    } else {
        sequentialCollectionDetailPagingSource(ordinaryFavorite, oldestFirst, loadPage)
    }

/** 最早优先先读取收藏夹总数，再从末页向前翻页；初始请求与服务端第 1 页独立标识。 */
private fun sequentialCollectionDetailPagingSource(
    ordinaryFavorite: Boolean,
    oldestFirst: Boolean,
    loadPage: suspend (Int) -> CollectionDetailServerPage,
): PagingSource<CollectionDetailPageKey, CollectionDetailPageChunk> {
    val seen = mutableSetOf<String>()
    return ForwardPagingSource(CollectionDetailPageKey()) { key ->
        val initial = key.serverPage == null
        var number = key.serverPage ?: 1
        val first = loadPage(number)
        val header = if (initial && ordinaryFavorite) requireNotNull(first.info) { "无法获取收藏夹信息" } else null
        if (initial && oldestFirst) number = favoriteLastServerPage(requireNotNull(header).media_count)
        val response = if (number == (key.serverPage ?: 1)) first else loadPage(number)
        val items = (if (oldestFirst) response.items.asReversed() else response.items)
            .filter { seen.add(it.bvid.ifBlank { it.id.toString() }) }
        val more = items.isNotEmpty() && if (oldestFirst) number > 1 else response.hasMore
        val chunk = CollectionDetailPageChunk(number, response.copy(items = items, info = header ?: response.info, hasMore = more))
        ForwardPage(listOf(chunk), if (more) CollectionDetailPageKey(number + if (oldestFirst) -1 else 1) else null)
    }
}

/**
 * 随机排序分页源：把收藏夹的全部服务器页号打乱成一个随机访问序列，按批次（每批
 * [FAVORITE_RANDOM_BATCH_PAGES] 页 ≈ 60 条）顺序拉取。批次按需加载，滑到底再取下一批，
 * 与“每次随机预加载几十个、下滑时继续预加载”的诉求一致，且不会一次性全量请求触发风控。
 *
 * 分页 key 的 [CollectionDetailPageKey.serverPage] 在这里表示“批次游标”而非真实服务端页码。
 */
private fun randomCollectionDetailPagingSource(
    loadPage: suspend (Int) -> CollectionDetailServerPage,
    random: Random,
): PagingSource<CollectionDetailPageKey, CollectionDetailPageChunk> {
    val seen = mutableSetOf<String>()
    var pageOrder: List<Int>? = null
    var probedFirstPage: CollectionDetailServerPage? = null
    return ForwardPagingSource(CollectionDetailPageKey()) { key ->
        val cursor = key.serverPage ?: 0
        // 首次加载先用第 1 页探测收藏夹总条数，据此生成随机页序列；探测页结果缓存复用，避免重复请求。
        if (pageOrder == null) {
            val probe = loadPage(1)
            probedFirstPage = probe
            pageOrder = shuffledFavoriteServerPages(
                favoriteLastServerPage(probe.info?.media_count ?: 0),
                random,
            )
        }
        val order = pageOrder!!
        val end = minOf(cursor + FAVORITE_RANDOM_BATCH_PAGES, order.size)
        val batch = if (cursor < end) order.subList(cursor, end) else emptyList()

        val collected = mutableListOf<VideoItem>()
        // 先攒到局部集合，整批成功后再并入 [seen]；单批中途失败重试时不会因已去重而导致条目丢失。
        val newlySeen = mutableListOf<String>()
        var invalidCount = 0
        for (pageNumber in batch) {
            val response = if (pageNumber == 1 && probedFirstPage != null) probedFirstPage!! else loadPage(pageNumber)
            invalidCount += response.invalidCount
            response.items.forEach { item ->
                val identity = item.bvid.ifBlank { item.id.toString() }
                if (identity !in seen && identity !in newlySeen) {
                    collected += item
                    newlySeen += identity
                }
            }
        }
        seen.addAll(newlySeen)

        val hasMore = end < order.size
        val chunk = CollectionDetailPageChunk(
            number = batch.lastOrNull() ?: cursor,
            page = CollectionDetailServerPage(
                items = collected.shuffled(random),
                hasMore = hasMore,
                // 仅首批携带收藏夹信息，供上层取 media_count / 标题。
                info = if (cursor == 0) probedFirstPage?.info else null,
                invalidCount = invalidCount,
            ),
        )
        ForwardPage(listOf(chunk), if (hasMore) CollectionDetailPageKey(end) else null)
    }
}
