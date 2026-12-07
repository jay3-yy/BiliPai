package com.android.purebilibili.feature.list

import com.android.purebilibili.data.model.response.HistoryBusiness
import com.android.purebilibili.data.model.response.HistoryItem
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal enum class HistoryContentFilter(val label: String, val labelRes: Int) {
    ALL("全部", R.string.w13_all),
    VIDEO("视频", R.string.w13_video),
    PGC("番剧", R.string.w13_bangumi),
    LIVE("直播", R.string.w13_live),
    ARTICLE("专栏", R.string.w13_article);

    fun localizedLabel(): String = localizedString(labelRes, label)
}

internal fun resolveHistoryListType(filter: HistoryContentFilter): String? {
    return when (filter) {
        HistoryContentFilter.ALL -> null
        HistoryContentFilter.VIDEO -> "archive"
        HistoryContentFilter.PGC -> null
        HistoryContentFilter.LIVE -> "live"
        HistoryContentFilter.ARTICLE -> "article"
    }
}

internal fun filterHistoryItemsByContent(
    items: List<VideoItem>,
    filter: HistoryContentFilter,
    resolveHistoryItem: (VideoItem) -> HistoryItem?
): List<VideoItem> {
    if (filter == HistoryContentFilter.ALL) return items

    return items.filter { video ->
        when (resolveHistoryItem(video)?.business) {
            HistoryBusiness.PGC -> filter == HistoryContentFilter.PGC
            HistoryBusiness.LIVE -> filter == HistoryContentFilter.LIVE
            HistoryBusiness.ARTICLE -> filter == HistoryContentFilter.ARTICLE
            HistoryBusiness.CHEESE,
            HistoryBusiness.ARCHIVE,
            HistoryBusiness.UNKNOWN,
            null -> filter == HistoryContentFilter.VIDEO
        }
    }
}

internal fun shouldLoadMoreHistoryFilterResults(
    filter: HistoryContentFilter,
    filteredItemCount: Int,
    hasMore: Boolean,
    isLoading: Boolean
): Boolean {
    return filter != HistoryContentFilter.ALL &&
        filteredItemCount == 0 &&
        hasMore &&
        !isLoading
}
