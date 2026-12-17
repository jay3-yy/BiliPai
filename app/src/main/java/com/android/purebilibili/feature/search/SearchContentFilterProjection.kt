package com.android.purebilibili.feature.search

import com.android.purebilibili.core.filter.ContentListProjection
import com.android.purebilibili.core.filter.contentFiltered
import com.android.purebilibili.core.filter.keepsVideo
import com.android.purebilibili.data.model.response.SearchType
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.model.response.SearchUpItem
import com.android.purebilibili.data.model.response.LiveRoomSearchItem
import com.android.purebilibili.data.model.response.SearchLiveUserItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

internal fun StateFlow<SearchUiState>.filteredSearchContent(scope: CoroutineScope): StateFlow<SearchUiState> {
    val videos = mutableMapOf<SearchType, ContentListProjection<VideoItem>>()
    val usersCache = mutableMapOf<SearchType, ContentListProjection<SearchUpItem>>()
    val roomsCache = mutableMapOf<SearchType, ContentListProjection<LiveRoomSearchItem>>()
    val liveUsersCache = mutableMapOf<SearchType, ContentListProjection<SearchLiveUserItem>>()
    return contentFiltered(scope) { state, rules ->
        fun filter(type: SearchType, page: SearchResultPageUiState): SearchResultPageUiState {
            val filtered = videos.getOrPut(type) { ContentListProjection() }.filter(page.searchResults, rules) {
                rules.keepsVideo(it, com.android.purebilibili.plugin.sdk.FeedKind.SEARCH)
            }
            val users = usersCache.getOrPut(type) { ContentListProjection() }.project(page.upResults, rules) { up ->
                if (rules.blocksUser(up.mid)) null else {
                val nested = up.res?.filterNot {
                    !rules.keepsVideo(
                        it.bvid, it.id, it.title, it.mid, it.author,
                        com.android.purebilibili.core.store.ContentVideoSurface.SEARCH,
                    )
                }
                if (nested == up.res) up else up.copy(res = nested)
                }
            }
            val rooms = roomsCache.getOrPut(type) { ContentListProjection() }.filter(page.liveResults, rules) { !rules.blocksUser(it.uid) }
            val liveUsers = liveUsersCache.getOrPut(type) { ContentListProjection() }.filter(page.liveUserResults, rules) { !rules.blocksUser(it.uid) }
            val visible = filtered.size + users.size + page.bangumiResults.size + page.matchResults.size +
                page.activityResults.size + rooms.size + liveUsers.size +
                page.articleResults.size + page.topicResults.size + page.photoResults.size
            val raw = page.searchResults.size + page.upResults.size + page.bangumiResults.size + page.matchResults.size +
                page.activityResults.size + page.liveResults.size + page.liveUserResults.size + page.articleResults.size + page.topicResults.size + page.photoResults.size
            return page.copy(
                searchResults = filtered, upResults = users,
                liveResults = rooms, liveUserResults = liveUsers,
                emptyStateReason = if (raw > 0) resolveSearchEmptyStateReason(raw, visible) else page.emptyStateReason,
            )
        }
        val pages = state.resultPages.mapValues { (type, page) -> filter(type, page) }
        val current = filter(state.searchType, state.toCurrentSearchResultPage())
        state.copy(resultPages = pages).withSearchResultPageMirrored(state.searchType, current)
    }
}

internal fun SearchUiState.videoItemsForTagBackfill(): List<VideoItem> {
    val pages = buildList {
        addAll(resultPages.values)
        add(toCurrentSearchResultPage())
    }
    return pages.flatMap { page ->
        buildList {
            addAll(page.searchResults)
            page.upResults.forEach { up ->
                up.res.orEmpty().forEach { add(it.toVideoItem()) }
            }
        }
    }.filter { it.bvid.isNotBlank() }.distinctBy { it.bvid }
}

internal fun SearchUiState.withoutBlockedVideoTags(
    blockedBvids: Set<String>,
): SearchUiState {
    if (blockedBvids.isEmpty()) return this
    val updatedPages = resultPages.mapValues { (_, page) ->
        page.withoutBlockedVideoTags(blockedBvids)
    }
    val currentPage = updatedPages[searchType]
    if (currentPage != null) {
        return copy(resultPages = updatedPages)
            .withSearchResultPageMirrored(searchType, currentPage)
    }
    val filteredSearchResults = searchResults.filterNot { it.bvid in blockedBvids }
    val filteredUpResults = upResults.withoutBlockedVideoTags(blockedBvids)
    if (filteredSearchResults.size == searchResults.size && filteredUpResults == upResults) {
        return this
    }
    val beforeVisibleCount = visibleResultCount()
    val visibleCount = filteredSearchResults.size + filteredUpResults.size +
        bangumiResults.size + matchResults.size + activityResults.size + liveResults.size +
        liveUserResults.size + articleResults.size + topicResults.size + photoResults.size
    return copy(
        resultPages = updatedPages,
        searchResults = filteredSearchResults,
        upResults = filteredUpResults,
        emptyStateReason = when {
            visibleCount > 0 -> SearchEmptyStateReason.NONE
            beforeVisibleCount > 0 -> SearchEmptyStateReason.FILTERED_OUT
            else -> emptyStateReason
        },
    )
}

internal fun SearchResultPageUiState.withoutBlockedVideoTags(
    blockedBvids: Set<String>,
): SearchResultPageUiState {
    if (blockedBvids.isEmpty()) return this
    val filteredSearchResults = searchResults.filterNot { it.bvid in blockedBvids }
    val filteredUpResults = upResults.withoutBlockedVideoTags(blockedBvids)
    if (filteredSearchResults.size == searchResults.size && filteredUpResults == upResults) {
        return this
    }
    val beforeVisibleCount = visibleResultCount()
    val visibleCount = filteredSearchResults.size + filteredUpResults.size +
        bangumiResults.size + matchResults.size + activityResults.size + liveResults.size +
        liveUserResults.size + articleResults.size + topicResults.size + photoResults.size
    return copy(
        searchResults = filteredSearchResults,
        upResults = filteredUpResults,
        totalCount = visibleCount,
        emptyStateReason = when {
            visibleCount > 0 -> SearchEmptyStateReason.NONE
            beforeVisibleCount > 0 -> SearchEmptyStateReason.FILTERED_OUT
            else -> emptyStateReason
        },
    )
}

private fun List<SearchUpItem>.withoutBlockedVideoTags(
    blockedBvids: Set<String>,
): List<SearchUpItem> = map { up ->
    val nested = up.res ?: return@map up
    val filtered = nested.filterNot { it.bvid in blockedBvids }
    if (filtered.size == nested.size) up else up.copy(res = filtered)
}

private fun SearchResultPageUiState.visibleResultCount(): Int =
    searchResults.size + upResults.size + bangumiResults.size + matchResults.size +
        activityResults.size + liveResults.size + liveUserResults.size + articleResults.size +
        topicResults.size + photoResults.size

private fun SearchUiState.visibleResultCount(): Int =
    searchResults.size + upResults.size + bangumiResults.size + matchResults.size +
        activityResults.size + liveResults.size + liveUserResults.size + articleResults.size +
        topicResults.size + photoResults.size
