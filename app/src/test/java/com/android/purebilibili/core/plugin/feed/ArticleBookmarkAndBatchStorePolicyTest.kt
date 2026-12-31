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

    @Test
    fun `category ordering rename merge delete undo move and membership sync behave predictably`() {
        val feeds = listOf(
            SavedSubscriptionFeed(id = "1", title = "A", url = "https://a.com/rss", group = "技术"),
            SavedSubscriptionFeed(id = "2", title = "B", url = "https://b.com/rss", group = "设计"),
            SavedSubscriptionFeed(id = "3", title = "C", url = "https://c.com/rss", group = ""),
        )
        val ordered = resolveOrderedSubscriptionCategories(
            feedGroups = feeds.map { it.group },
            savedCategories = listOf("设计", "AI"),
        )
        assertEquals(listOf("设计", "AI", "技术"), ordered)

        // Move up/down respects bounds
        assertEquals(listOf("AI", "设计", "技术"), applyMoveSubscriptionCategory(ordered, "AI", -1))
        assertEquals(ordered, applyMoveSubscriptionCategory(ordered, "设计", -1))

        // Rename preserves position
        val (renamedFeeds, renamedCategories, renameResult) = applyRenameSubscriptionCategory(
            feeds = feeds,
            categories = ordered,
            oldName = "技术",
            newName = "工程",
        )
        assertFalse(renameResult.merged)
        assertEquals(1, renameResult.movedFeedCount)
        assertEquals(listOf("设计", "AI", "工程"), renamedCategories)
        assertEquals("工程", renamedFeeds.first { it.id == "1" }.group)

        // Rename into an existing category merges cleanly
        val (mergedFeeds, mergedCategories, mergeResult) = applyRenameSubscriptionCategory(
            feeds = renamedFeeds,
            categories = renamedCategories,
            oldName = "工程",
            newName = "设计",
        )
        assertTrue(mergeResult.merged)
        assertEquals(1, mergeResult.movedFeedCount)
        assertEquals(listOf("设计", "AI"), mergedCategories)
        assertEquals(listOf("设计", "设计", ""), mergedFeeds.map { it.group })

        // Delete dissolves category without removing feeds, and restore brings back both order and feeds
        val (afterDeleteFeeds, afterDeleteCategories, snapshot) = applyDeleteSubscriptionCategory(
            feeds = mergedFeeds,
            categories = mergedCategories,
            name = "设计",
        )
        assertEquals(listOf("AI"), afterDeleteCategories)
        assertEquals(listOf("", "", ""), afterDeleteFeeds.map { it.group })
        assertEquals(setOf("1", "2"), snapshot.affectedFeedIds)

        val (restoredFeeds, restoredCategories) = applyRestoreDeletedCategory(
            feeds = afterDeleteFeeds,
            categories = afterDeleteCategories,
            snapshot = snapshot,
        )
        assertEquals(listOf("设计", "AI"), restoredCategories)
        assertEquals(listOf("设计", "设计", ""), restoredFeeds.map { it.group })

        // Membership sync moves newly checked feeds in and unchecked previous members to ungrouped
        val syncedFeeds = applySetCategoryFeeds(
            feeds = restoredFeeds,
            category = "设计",
            selectedFeedIds = setOf("2", "3"),
        )
        assertEquals(listOf("", "设计", "设计"), syncedFeeds.map { it.group })
    }
}
