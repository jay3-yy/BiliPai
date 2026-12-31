package com.android.purebilibili.feature.home.subscription

import com.android.purebilibili.core.plugin.feed.FeedSource
import com.android.purebilibili.core.plugin.feed.ParsedFeedItem
import com.android.purebilibili.core.plugin.feed.SavedArticleBookmark
import com.android.purebilibili.core.plugin.feed.SavedSubscriptionFeed
import com.android.purebilibili.core.plugin.feed.feedItemKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionFeedFilterPolicyTest {

    private fun sampleSource(id: String, title: String, group: String = "") = FeedSource(
        id = id,
        title = title,
        url = "https://example.com/$id/feed.xml",
        group = group,
    )

    private fun sampleItem(
        id: String,
        sourceId: String,
        title: String = "标题 $id",
        summary: String = "摘要 $id",
        author: String = "作者",
    ) = ParsedFeedItem(
        id = id,
        sourceId = sourceId,
        sourceTitle = "源 $sourceId",
        title = title,
        link = "https://example.com/$sourceId/$id",
        author = author,
        publishedEpochSec = 1000L,
        summary = summary,
        htmlContent = "<p>$summary</p>",
        imageUrl = null,
    )

    @Test
    fun `unread and bookmark counts aggregate accurately`() {
        val sources = listOf(
            sampleSource("s1", "Tech1", group = "技术"),
            sampleSource("s2", "Tech2", group = "技术"),
            sampleSource("s3", "Life", group = ""),
        )
        val items = listOf(
            sampleItem("1", "s1"),
            sampleItem("2", "s1"),
            sampleItem("3", "s2"),
            sampleItem("4", "s3"),
        )
        val readKeys = setOf(feedItemKey(items[0]))
        val bookmarks = listOf(
            SavedArticleBookmark(key = feedItemKey(items[1]), item = items[1], isFavorite = true, isReadLater = true),
            SavedArticleBookmark(key = feedItemKey(items[2]), item = items[2], isFavorite = false, isReadLater = true),
        )

        val counts = computeSubscriptionUnreadCounts(sources, items, readKeys, bookmarks)
        assertEquals(3, counts.totalUnread)
        assertEquals(2, counts.readLaterCount)
        assertEquals(1, counts.favoritesCount)
        assertEquals(1, counts.unreadBySource["s1"])
        assertEquals(1, counts.unreadBySource["s2"])
        assertEquals(1, counts.unreadBySource["s3"])
        assertEquals(2, counts.unreadByGroup["技术"])
        assertEquals(1, counts.unreadByGroup[""])
    }

    @Test
    fun `collection filter pulls saved favorites and read later items`() {
        val a1 = sampleItem("1", "s1")
        val oldSaved = sampleItem("old", "s2")
        val bookmarks = listOf(
            SavedArticleBookmark(key = feedItemKey(oldSaved), item = oldSaved, isFavorite = true, isReadLater = false),
            SavedArticleBookmark(key = feedItemKey(a1), item = a1, isFavorite = false, isReadLater = true),
        )

        assertEquals(
            listOf(a1),
            resolveSubscriptionCollectionItems(listOf(a1), bookmarks, SubscriptionFeedCollectionFilter.READ_LATER),
        )
        assertEquals(
            listOf(oldSaved),
            resolveSubscriptionCollectionItems(listOf(a1), bookmarks, SubscriptionFeedCollectionFilter.FAVORITES),
        )
    }

    @Test
    fun `filter matches group source unread search query and keeps opened article`() {
        val sources = listOf(
            sampleSource("s1", "Kotlin Blog", group = "技术"),
            sampleSource("s2", "Daily News", group = "新闻"),
        )
        val a1 = sampleItem("1", "s1", title = "Compose 性能优化", summary = "延迟读取与稳定性")
        val a2 = sampleItem("2", "s1", title = "Coroutines 指南", summary = "结构化并发")
        val b1 = sampleItem("3", "s2", title = "Compose 新闻", summary = "今日快讯")
        val items = listOf(a1, a2, b1)
        val readKeys = setOf(feedItemKey(a1))

        val filtered = filterSubscriptionFeedItems(
            items = items,
            sources = sources,
            selectedGroup = "技术",
            selectedSourceId = null,
            unreadOnly = true,
            searchQuery = "compose",
            readKeys = readKeys,
            openedKey = feedItemKey(a1),
        )
        assertEquals(listOf(a1), filtered)

        val unreadTech = filterSubscriptionFeedItems(
            items = items,
            sources = sources,
            selectedGroup = "技术",
            selectedSourceId = null,
            unreadOnly = true,
            searchQuery = "",
            readKeys = readKeys,
            openedKey = null,
        )
        assertEquals(listOf(a2), unreadTech)

        val retainedAfterReturn = filterSubscriptionFeedItems(
            items = items,
            sources = sources,
            selectedGroup = "技术",
            selectedSourceId = null,
            unreadOnly = true,
            searchQuery = "",
            readKeys = readKeys,
            openedKey = null,
            retainedReadKeys = setOf(feedItemKey(a1)),
        )
        assertEquals(listOf(a1, a2), retainedAfterReturn)
    }

    @Test
    fun `group summaries sort named groups before ungrouped and track enabled counts`() {
        val feeds = listOf(
            SavedSubscriptionFeed(id = "1", title = "A", url = "https://a.com/rss", enabled = true, group = ""),
            SavedSubscriptionFeed(id = "2", title = "B", url = "https://b.com/rss", enabled = true, group = "技术"),
            SavedSubscriptionFeed(id = "3", title = "C", url = "https://c.com/rss", enabled = false, group = "技术"),
        )
        val summaries = computeSubscriptionGroupSummaries(feeds)
        assertEquals(listOf("技术", ""), summaries.map { it.group })
        assertEquals(2, summaries[0].totalCount)
        assertEquals(1, summaries[0].enabledCount)
        assertFalse(summaries[0].allEnabled)
        assertTrue(summaries[1].allEnabled)

        val orderedWithEmpty = computeSubscriptionGroupSummaries(
            feeds = feeds,
            savedCategories = listOf("AI", "技术"),
        )
        assertEquals(listOf("AI", "技术", ""), orderedWithEmpty.map { it.group })
        assertEquals(0, orderedWithEmpty[0].totalCount)
    }

    @Test
    fun `category chip items preserve saved order include empty categories and validate selected group on sync`() {
        val sources = listOf(
            sampleSource("s1", "Tech1", group = "技术"),
            sampleSource("s2", "Life", group = ""),
        )
        val chips = buildSubscriptionCategoryChipItems(
            sources = sources,
            savedCategories = listOf("AI", "技术"),
            unreadByGroup = mapOf("技术" to 4, "" to 2),
            totalUnread = 6,
        )
        assertEquals(listOf(null, "AI", "技术", ""), chips.map { it.group })
        assertEquals(listOf(6, 0, 4, 2), chips.map { it.unreadCount })
        assertEquals(listOf(2, 0, 1, 1), chips.map { it.sourceCount })

        // Newly created empty category stays selected after sync
        assertEquals("AI", resolveSelectedGroupAfterSync("AI", sources, listOf("AI", "技术")))
        // Removed category falls back to null (All)
        assertEquals(null, resolveSelectedGroupAfterSync("已删", sources, listOf("AI", "技术")))
        // Ungrouped stays valid only when both named categories and ungrouped sources exist
        assertEquals("", resolveSelectedGroupAfterSync("", sources, listOf("AI", "技术")))
        assertEquals(
            null,
            resolveSelectedGroupAfterSync(
                "",
                listOf(sampleSource("s1", "Tech1", group = "技术")),
                listOf("技术"),
            ),
        )
    }

    @Test
    fun `reading minutes estimate scales up cleanly`() {
        assertEquals(1, estimateReadingMinutes(0))
        assertEquals(1, estimateReadingMinutes(350))
        assertEquals(2, estimateReadingMinutes(351))
    }

    @Test
    fun `subscription ai messages include article or feed context when attached and omit when disabled`() {
        val article = sampleItem("a1", "s1", title = "深度解析 RSS 缓存", summary = "简短摘要")
        val articleCtx = SubscriptionAiContext.Article(item = article, plainText = "这是完整的正文内容。")
        val withArticle = buildSubscriptionAiMessages(
            question = "总结要点",
            history = emptyList(),
            context = articleCtx,
            attachContext = true,
        )
        assertEquals("system", withArticle.first().role)
        assertTrue(withArticle.first().content.contains("深度解析 RSS 缓存"))
        assertTrue(withArticle.first().content.contains("这是完整的正文内容。"))
        assertEquals("总结要点", withArticle.last().content)

        val withoutContext = buildSubscriptionAiMessages(
            question = "自由提问",
            history = emptyList(),
            context = articleCtx,
            attachContext = false,
        )
        assertFalse(withoutContext.first().content.contains("这是完整的正文内容。"))

        val listCtx = SubscriptionAiContext.FeedList(
            items = listOf(article, sampleItem("a2", "s2", title = "第二篇资讯")),
            filterLabel = "仅未读",
        )
        val withList = buildSubscriptionAiMessages(
            question = "挑重点",
            history = emptyList(),
            context = listCtx,
            attachContext = true,
        )
        assertTrue(withList.first().content.contains("仅未读"))
        assertTrue(withList.first().content.contains("第二篇资讯"))
    }
}
