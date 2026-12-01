package com.android.purebilibili.feature.home.subscription

import androidx.compose.runtime.Immutable
import com.android.purebilibili.core.plugin.feed.FeedSource
import com.android.purebilibili.core.plugin.feed.ParsedFeedItem
import com.android.purebilibili.core.plugin.feed.SavedArticleBookmark
import com.android.purebilibili.core.plugin.feed.SavedSubscriptionFeed
import com.android.purebilibili.core.plugin.feed.feedItemKey

internal enum class SubscriptionFeedCollectionFilter {
    ALL,
    UNREAD,
    READ_LATER,
    FAVORITES,
}

@Immutable
internal data class SubscriptionFeedFilterCounts(
    val totalUnread: Int,
    val readLaterCount: Int,
    val favoritesCount: Int,
    val unreadBySource: Map<String, Int>,
    val unreadByGroup: Map<String, Int>,
)

internal data class SubscriptionGroupSummary(
    val group: String,
    val totalCount: Int,
    val enabledCount: Int,
) {
    val allEnabled: Boolean get() = totalCount > 0 && enabledCount == totalCount
}

internal fun computeSubscriptionGroupSummaries(
    feeds: List<SavedSubscriptionFeed>,
): List<SubscriptionGroupSummary> {
    if (feeds.isEmpty()) return emptyList()
    return feeds.groupBy { it.group.trim() }
        .entries
        .sortedWith(compareBy<Map.Entry<String, List<SavedSubscriptionFeed>>> { it.key.isEmpty() }.thenBy { it.key })
        .map { (group, groupFeeds) ->
            SubscriptionGroupSummary(
                group = group,
                totalCount = groupFeeds.size,
                enabledCount = groupFeeds.count { it.enabled },
            )
        }
}

internal fun computeSubscriptionUnreadCounts(
    sources: List<FeedSource>,
    items: List<ParsedFeedItem>,
    readKeys: Set<String>,
    bookmarks: List<SavedArticleBookmark> = emptyList(),
): SubscriptionFeedFilterCounts {
    val groupBySource = sources.associate { it.id to it.group }
    val unreadBySource = mutableMapOf<String, Int>()
    val unreadByGroup = mutableMapOf<String, Int>()
    var totalUnread = 0
    items.forEach { item ->
        if (feedItemKey(item) !in readKeys) {
            totalUnread += 1
            unreadBySource[item.sourceId] = (unreadBySource[item.sourceId] ?: 0) + 1
            val group = groupBySource[item.sourceId].orEmpty()
            unreadByGroup[group] = (unreadByGroup[group] ?: 0) + 1
        }
    }
    return SubscriptionFeedFilterCounts(
        totalUnread = totalUnread,
        readLaterCount = bookmarks.count { it.isReadLater },
        favoritesCount = bookmarks.count { it.isFavorite },
        unreadBySource = unreadBySource,
        unreadByGroup = unreadByGroup,
    )
}

internal fun resolveSubscriptionCollectionItems(
    feedItems: List<ParsedFeedItem>,
    bookmarks: List<SavedArticleBookmark>,
    collectionFilter: SubscriptionFeedCollectionFilter,
): List<ParsedFeedItem> = when (collectionFilter) {
    SubscriptionFeedCollectionFilter.ALL,
    SubscriptionFeedCollectionFilter.UNREAD -> feedItems
    SubscriptionFeedCollectionFilter.READ_LATER -> bookmarks.filter { it.isReadLater }.map { it.item }
    SubscriptionFeedCollectionFilter.FAVORITES -> bookmarks.filter { it.isFavorite }.map { it.item }
}

internal fun filterSubscriptionFeedItems(
    items: List<ParsedFeedItem>,
    sources: List<FeedSource>,
    selectedGroup: String?,
    selectedSourceId: String?,
    unreadOnly: Boolean,
    searchQuery: String,
    readKeys: Set<String>,
    openedKey: String?,
): List<ParsedFeedItem> {
    val groupSourceIds = if (selectedGroup == null) {
        null
    } else {
        sources.asSequence().filter { it.group == selectedGroup }.map { it.id }.toSet()
    }
    val query = searchQuery.trim()
    return items.filter { item ->
        val key = feedItemKey(item)
        val matchesSource = selectedSourceId == null || item.sourceId == selectedSourceId
        val matchesGroup = groupSourceIds == null || item.sourceId in groupSourceIds
        val matchesUnread = !unreadOnly || key !in readKeys || key == openedKey
        val matchesQuery = query.isEmpty() ||
            item.title.contains(query, ignoreCase = true) ||
            item.summary.contains(query, ignoreCase = true) ||
            item.sourceTitle.contains(query, ignoreCase = true) ||
            item.author.contains(query, ignoreCase = true)
        matchesSource && matchesGroup && matchesUnread && matchesQuery
    }
}

internal fun estimateReadingMinutes(plainTextLength: Int): Int {
    if (plainTextLength <= 0) return 1
    return ((plainTextLength + 349) / 350).coerceAtLeast(1)
}
