package com.android.purebilibili.feature.home.subscription

import android.content.Context
import com.android.purebilibili.core.plugin.feed.ArticleBookmarkStore
import com.android.purebilibili.core.plugin.feed.FeedReadingStore
import com.android.purebilibili.core.plugin.feed.ParsedFeedItem
import com.android.purebilibili.core.plugin.feed.feedItemKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class SubscriptionArticleRouteData(
    val item: ParsedFeedItem,
    val previousItem: ParsedFeedItem?,
    val nextItem: ParsedFeedItem?,
    val cachedBody: String?,
)

/**
 * 顶层 Navigation3 RSS 文章路由的轻量会话桥接：
 * - 让 `BiliPaiNavKey.SubscriptionArticle(articleKey)` 保持短小可序列化；
 * - 持有列表上下文（上下篇切换、跨篇纯净阅读开关、返回列表落点同步）；
 * - 若内存会话缺失（如进程重建），自动从本地缓存与收藏库兜底恢复文章。
 */
internal object SubscriptionArticleNavSession {
    private val lock = Any()
    private val itemsByKey = LinkedHashMap<String, ParsedFeedItem>()
    private var orderedKeys: List<String> = emptyList()
    private val cachedBodies = LinkedHashMap<String, String>()

    private val _pureReading = MutableStateFlow(false)
    val pureReading: StateFlow<Boolean> = _pureReading.asStateFlow()

    private val _lastVisitedKey = MutableStateFlow<String?>(null)
    val lastVisitedKey: StateFlow<String?> = _lastVisitedKey.asStateFlow()

    private val _readStateRevision = MutableStateFlow(0)
    val readStateRevision: StateFlow<Int> = _readStateRevision.asStateFlow()

    fun openFromList(
        target: ParsedFeedItem,
        visibleItems: List<ParsedFeedItem>,
        bodies: Map<String, String>,
    ) {
        val targetKey = feedItemKey(target)
        synchronized(lock) {
            itemsByKey.clear()
            val keys = ArrayList<String>(visibleItems.size + 1)
            visibleItems.forEach { item ->
                val key = feedItemKey(item)
                itemsByKey[key] = item
                keys.add(key)
            }
            if (targetKey !in itemsByKey) {
                itemsByKey[targetKey] = target
                keys.add(0, targetKey)
            }
            orderedKeys = keys
            bodies.forEach { (k, v) -> cachedBodies[k] = v }
        }
        _pureReading.value = false
        _lastVisitedKey.value = targetKey
    }

    fun recordAdjacentNavigation(target: ParsedFeedItem) {
        val key = feedItemKey(target)
        synchronized(lock) {
            itemsByKey[key] = target
        }
        _lastVisitedKey.value = key
    }

    fun updateCachedBody(articleKey: String, html: String) {
        synchronized(lock) {
            cachedBodies[articleKey] = html
        }
    }

    fun setPureReading(enabled: Boolean) {
        _pureReading.value = enabled
    }

    fun resetPureReading() {
        _pureReading.value = false
    }

    fun notifyReadStateChanged() {
        _readStateRevision.value += 1
    }

    fun resolveCached(articleKey: String): SubscriptionArticleRouteData? = synchronized(lock) {
        val item = itemsByKey[articleKey] ?: return null
        val index = orderedKeys.indexOf(articleKey)
        val prev = if (index > 0) itemsByKey[orderedKeys[index - 1]] else null
        val next = if (index in 0 until orderedKeys.lastIndex) itemsByKey[orderedKeys[index + 1]] else null
        SubscriptionArticleRouteData(
            item = item,
            previousItem = prev,
            nextItem = next,
            cachedBody = cachedBodies[articleKey],
        )
    }

    suspend fun resolveOrLoad(context: Context, articleKey: String): SubscriptionArticleRouteData? {
        resolveCached(articleKey)?.let { return it }
        val snapshot = FeedReadingStore.load(context)
        val fromCache = snapshot.items.firstOrNull { feedItemKey(it) == articleKey }
        val bookmarks = ArticleBookmarkStore.listAsync(context)
        val fromBookmark = bookmarks.firstOrNull { it.key == articleKey }
        val item = fromCache ?: fromBookmark?.item ?: return null
        val body = snapshot.fullBodies[articleKey] ?: fromBookmark?.fullBodyHtml
        synchronized(lock) {
            itemsByKey[articleKey] = item
            if (body != null) cachedBodies[articleKey] = body
        }
        return SubscriptionArticleRouteData(
            item = item,
            previousItem = null,
            nextItem = null,
            cachedBody = body,
        )
    }
}
