package com.android.purebilibili.core.plugin.feed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleBookmarkAndBatchStorePolicyTest {

    private fun sampleItem(id: String) = ParsedFeedItem(
        id = id,
        sourceId = "s1",
        sourceTitle = "技术博客",
        title = "文章 $id",
        link = "https://example.com/$id",
        author = "作者",
        publishedEpochSec = 1000L,
        summary = "摘要",
        htmlContent = "<p>正文</p>",
        imageUrl = null,
    )

    @Test
    fun `toggling favorite and read later preserves independent flags and prunes when both off`() {
        val item = sampleItem("1")
        val afterFav = toggleArticleBookmarkList(emptyList(), item, toggleFavorite = true, fullBodyHtml = "<p>全文</p>")
        assertEquals(1, afterFav.size)
        assertTrue(afterFav[0].isFavorite)
        assertFalse(afterFav[0].isReadLater)
        assertEquals("<p>全文</p>", afterFav[0].fullBodyHtml)

        val afterLater = toggleArticleBookmarkList(afterFav, item, toggleReadLater = true)
        assertTrue(afterLater[0].isFavorite)
        assertTrue(afterLater[0].isReadLater)
        assertEquals("<p>全文</p>", afterLater[0].fullBodyHtml)

        val afterUnfav = toggleArticleBookmarkList(afterLater, item, toggleFavorite = true)
        assertFalse(afterUnfav[0].isFavorite)
        assertTrue(afterUnfav[0].isReadLater)

        val afterUnlater = toggleArticleBookmarkList(afterUnfav, item, toggleReadLater = true)
        assertTrue(afterUnlater.isEmpty())
    }

    @Test
    fun `group and batch feed updates only modify matching feeds`() {
        val feeds = listOf(
            SavedSubscriptionFeed(id = "1", title = "A", url = "https://a.com/rss", enabled = true, group = "技术"),
            SavedSubscriptionFeed(id = "2", title = "B", url = "https://b.com/rss", enabled = false, group = "技术"),
            SavedSubscriptionFeed(id = "3", title = "C", url = "https://c.com/rss", enabled = true, group = "设计"),
        )
        val disabledTech = applyGroupEnabled(feeds, "技术", false)
        assertEquals(listOf(false, false, true), disabledTech.map { it.enabled })

        val batchEnabled = applyBatchEnabled(disabledTech, setOf("1", "3"), true)
        assertEquals(listOf(true, false, true), batchEnabled.map { it.enabled })

        val regrouped = applyBatchGroup(batchEnabled, setOf("2"), "设计")
        assertEquals(listOf("技术", "设计", "设计"), regrouped.map { it.group })
    }
}
