package com.android.purebilibili.feature.list

import com.android.purebilibili.data.model.response.FavoriteSection
import com.android.purebilibili.data.model.response.FavoriteSearchScope
import com.android.purebilibili.feature.personal.resolvePersonalListColumnCount

internal fun resolveFavoriteCategoryColumnCount(
    section: FavoriteSection,
    availableWidthDp: Float,
): Int = when (section) {
    FavoriteSection.BANGUMI, FavoriteSection.CINEMA ->
        (availableWidthDp / 180f).toInt().coerceIn(2, 6)
    else -> resolvePersonalListColumnCount(availableWidthDp)
}

internal fun resolveSubscribedFolderColumnCount(availableWidthDp: Float): Int = when {
    availableWidthDp >= 1360f -> 3
    availableWidthDp >= 840f -> 2
    else -> 1
}

internal fun supportsFavoriteCategoryBatchSelection(section: FavoriteSection): Boolean =
    section == FavoriteSection.BANGUMI ||
        section == FavoriteSection.CINEMA ||
        section == FavoriteSection.NOTE

internal fun opensFavoriteCategoryInNativeScreen(section: FavoriteSection): Boolean = when (section) {
    FavoriteSection.VIDEO,
    FavoriteSection.BANGUMI,
    FavoriteSection.CINEMA,
    FavoriteSection.ARTICLE,
    FavoriteSection.TOPIC,
    FavoriteSection.COURSE -> true
    FavoriteSection.NOTE -> false
}

internal fun resolveFavoriteSearchApiType(scope: FavoriteSearchScope): Int = when (scope) {
    FavoriteSearchScope.CURRENT_FOLDER -> 0
    FavoriteSearchScope.ALL_VIDEO_FOLDERS -> 1
}

/**
 * 收藏页是否具备发起视频搜索的前提条件。
 *
 * 与搜索入口无关：搜索目标页和底栏 scoped 搜索共用这套条件；追更收藏与非视频分区
 * 仍然走各自的列表，不进入收藏视频搜索。
 */
internal fun supportsFavoriteVideoSearch(
    favoriteViewModelAvailable: Boolean,
    isSubscribedBrowse: Boolean,
    favoriteSection: FavoriteSection,
): Boolean = favoriteViewModelAvailable &&
    !isSubscribedBrowse &&
    favoriteSection == FavoriteSection.VIDEO

/**
 * 是否真正发起收藏视频搜索并展示搜索结果。
 *
 * 关键词为空白时返回 false，让页面自然回落到收藏夹列表；[ListViewModel.searchVideos]
 * 的空白分支仍负责清空上一次的搜索结果。
 */
internal fun shouldRunFavoriteVideoSearch(
    favoriteViewModelAvailable: Boolean,
    isSubscribedBrowse: Boolean,
    favoriteSection: FavoriteSection,
    searchQuery: String,
): Boolean = supportsFavoriteVideoSearch(
    favoriteViewModelAvailable = favoriteViewModelAvailable,
    isSubscribedBrowse = isSubscribedBrowse,
    favoriteSection = favoriteSection,
) && searchQuery.isNotBlank()

/**
 * 搜索目标页保留用户自己选择的收藏范围；底栏列表内搜索固定搜「全部视频收藏夹」，
 * 否则在收藏页只会搜当前收藏夹的视频，用户预期的"全部收藏"结果会缺失。
 */
internal fun resolveFavoriteVideoSearchScope(
    isSearchDestination: Boolean,
    selectedScope: FavoriteSearchScope,
): FavoriteSearchScope = if (isSearchDestination) {
    selectedScope
} else {
    FavoriteSearchScope.ALL_VIDEO_FOLDERS
}

/**
 * 通用列表的视频卡片形态。普通收藏列表保留精简卡（拖选、批量、取消收藏入口），
 * 收藏搜索结果与历史页搜索结果共用 HistoryPersonalCard 的默认形态（无播放/弹幕统计行），
 * 其余列表沿用通用卡片。
 */
internal enum class CommonListVideoCardVariant {
    FAVORITE_PERSONAL,
    FAVORITE_SEARCH_RESULT,
    DEFAULT,
}

/**
 * 解析卡片形态：只有收藏页需要区分普通列表与搜索结果，
 * 搜索结果复用历史页搜索结果卡片，其他列表保持原有卡片。
 */
internal fun resolveCommonListVideoCardVariant(
    isFavoritePersonalList: Boolean,
    useSearchResultCard: Boolean,
): CommonListVideoCardVariant = when {
    isFavoritePersonalList && useSearchResultCard -> CommonListVideoCardVariant.FAVORITE_SEARCH_RESULT
    isFavoritePersonalList -> CommonListVideoCardVariant.FAVORITE_PERSONAL
    else -> CommonListVideoCardVariant.DEFAULT
}
