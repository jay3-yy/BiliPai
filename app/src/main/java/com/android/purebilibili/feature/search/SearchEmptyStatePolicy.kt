package com.android.purebilibili.feature.search

import com.android.purebilibili.data.model.response.SearchType
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class SearchEmptyStateReason {
    NONE,
    NO_RESULTS,
    FILTERED_OUT
}

data class SearchEmptyStateCopy(
    val title: String,
    val subtitle: String
)

internal fun resolveSearchEmptyStateReason(
    rawResultCount: Int,
    visibleResultCount: Int
): SearchEmptyStateReason {
    return when {
        visibleResultCount > 0 -> SearchEmptyStateReason.NONE
        rawResultCount > 0 -> SearchEmptyStateReason.FILTERED_OUT
        else -> SearchEmptyStateReason.NO_RESULTS
    }
}

internal fun resolveSearchEmptyStateCopy(
    reason: SearchEmptyStateReason,
    searchType: SearchType
): SearchEmptyStateCopy {
    if (reason == SearchEmptyStateReason.FILTERED_OUT) {
        return SearchEmptyStateCopy(
            title = localizedString(R.string.w14_srch_filtered_title, "结果已被过滤"),
            subtitle = localizedString(R.string.w14_srch_filtered_sub, "当前结果被屏蔽规则隐藏，请调整过滤设置后重试")
        )
    }

    val title = when (searchType) {
        SearchType.ALL -> localizedString(R.string.w14_srch_empty_all, "未找到相关内容")
        SearchType.VIDEO -> localizedString(R.string.w14_srch_empty_video, "未找到相关视频")
        SearchType.UP -> localizedString(R.string.w14_srch_empty_up, "未找到相关UP主")
        SearchType.BANGUMI -> localizedString(R.string.w14_srch_empty_bangumi, "未找到相关番剧")
        SearchType.MEDIA_FT -> localizedString(R.string.w14_srch_empty_cinema, "未找到相关影视")
        SearchType.LIVE -> localizedString(R.string.w14_srch_empty_live, "未找到相关直播间")
        SearchType.ARTICLE -> localizedString(R.string.w14_srch_empty_article, "未找到相关专栏")
        else -> localizedString(R.string.w14_srch_empty_all, "未找到相关内容")
    }
    return SearchEmptyStateCopy(
        title = title,
        subtitle = localizedString(R.string.w14_srch_empty_sub, "试试其他关键词或调整筛选条件")
    )
}

enum class SearchEmptyPrimaryAction {
    RETRY_SEARCH,
    RESET_FILTERS,
}

internal fun resolveSearchEmptyPrimaryAction(
    reason: SearchEmptyStateReason,
    searchType: SearchType,
    hasActiveVideoFilters: Boolean,
): SearchEmptyPrimaryAction {
    val supportsVideoFilters = searchType == SearchType.ALL || searchType == SearchType.VIDEO
    return if (supportsVideoFilters && hasActiveVideoFilters && reason != SearchEmptyStateReason.NONE) {
        SearchEmptyPrimaryAction.RESET_FILTERS
    } else {
        SearchEmptyPrimaryAction.RETRY_SEARCH
    }
}

internal fun externalVideoSearchUrl(reason: SearchEmptyStateReason, type: SearchType, query: String): String? {
    if (reason != SearchEmptyStateReason.NO_RESULTS || query.isBlank() ||
        (type != SearchType.ALL && type != SearchType.VIDEO)
    ) return null
    val encoded = java.net.URLEncoder.encode("site:www.bilibili.com/video/ ${query.trim()}", "UTF-8")
    return "https://www.bing.com/search?q=$encoded"
}
