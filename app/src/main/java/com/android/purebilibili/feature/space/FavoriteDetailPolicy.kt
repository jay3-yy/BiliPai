package com.android.purebilibili.feature.space

import kotlin.random.Random

internal enum class FavoriteDetailSortOrder(val label: String, val serverOrder: String = "mtime") {
    NEWEST_FIRST("最近收藏"),
    OLDEST_FIRST("最早收藏"),
    MOST_PLAYED("最多播放", "view"),
    LATEST_PUBLISHED("最近投稿", "pubtime"),

    /** 随机：服务端无随机序，需在客户端把服务器页打乱后分批拉取（见 [favoriteServerPageBatches]）。 */
    RANDOM("随机"),
}

internal fun favoriteLastServerPage(resourceCount: Int): Int =
    ((resourceCount.coerceAtLeast(0).toLong() + 19L) / 20L).coerceAtLeast(1L).toInt()

/** 随机模式单个加载批次抓取的服务器页数（每页 20 条，约 60 条），与收藏夹接口并发敏感度对齐。 */
internal const val FAVORITE_RANDOM_BATCH_PAGES = 3

/**
 * 生成 1..[totalPages] 的随机访问序列。
 *
 * 收藏夹接口 `x/v3/fav/resource/list` 只支持 mtime/view/pubtime，没有随机序，因此随机排序
 * 只能把“服务器页”当作抽样单位：先把全部页号打乱，再按批次顺序拉取。每次新建分页会话都会
 * 得到一个新的顺序，即“每次打开收藏夹都重新随机”。
 */
internal fun shuffledFavoriteServerPages(
    totalPages: Int,
    random: Random = Random.Default,
): List<Int> = (1..totalPages.coerceAtLeast(1)).shuffled(random)

/** 把随机页序列切成若干加载批次，每批 [FAVORITE_RANDOM_BATCH_PAGES] 页。 */
internal fun favoriteServerPageBatches(
    pages: List<Int>,
    batchSize: Int = FAVORITE_RANDOM_BATCH_PAGES,
): List<List<Int>> = pages.chunked(batchSize.coerceAtLeast(1))
