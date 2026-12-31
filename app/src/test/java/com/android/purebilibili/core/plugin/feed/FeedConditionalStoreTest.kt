package com.android.purebilibili.core.plugin.feed

import kotlin.test.Test
import kotlin.test.assertEquals

class FeedConditionalStoreTest {

    private fun source(id: String, url: String = "https://example.com/$id.xml") = FeedSource(
        id = id,
        title = "Source $id",
        url = url,
    )

    private fun item(sourceId: String, id: String) = ParsedFeedItem(
        id = id,
        sourceId = sourceId,
        sourceTitle = "Source $sourceId",
        title = "Article $id",
        link = "https://example.com/$id",
        author = "",
        publishedEpochSec = 1_700_000_000L,
        summary = "",
        htmlContent = "",
        imageUrl = null,
    )

    @Test
    fun `manual refresh without startedAt returns all enabled sources`() {
        val s1 = source("a")
        val s2 = source("b")
        val now = 1_000_000L
        val validators = mapOf(
            s1.url to FeedConditionalValidators(lastFetchedAtMs = now - 1_000L),
            s2.url to FeedConditionalValidators(lastFetchedAtMs = now - 1_000L),
        )

        val due = selectSourcesDueForRefresh(
            sources = listOf(s1, s2),
            validators = validators,
            cachedItems = listOf(item("a", "1"), item("b", "2")),
            nowMs = now,
            manualRefresh = true,
        )

        assertEquals(listOf(s1, s2), due)
    }

    @Test
    fun `resumed manual refresh skips sources already fetched in the same run`() {
        val s1 = source("a")
        val s2 = source("b")
        val s3 = source("c")
        val startedAt = 1_000_000L
        val validators = mapOf(
            s1.url to FeedConditionalValidators(lastFetchedAtMs = startedAt + 500L),
            s2.url to FeedConditionalValidators(lastFetchedAtMs = startedAt - 5_000L),
            s3.url to FeedConditionalValidators(lastFetchedAtMs = startedAt - 5_000L, lastFailedAtMs = startedAt + 200L),
        )

        val due = selectSourcesDueForRefresh(
            sources = listOf(s1, s2, s3),
            validators = validators,
            cachedItems = listOf(item("a", "1"), item("b", "2")),
            nowMs = startedAt + 1_000L,
            manualRefresh = true,
            manualRefreshStartedAtMs = startedAt,
        )

        assertEquals(listOf(s2, s3), due)
    }

    @Test
    fun `auto refresh respects failure backoff and refresh interval`() {
        val recentOk = source("ok")
        val recentFail = source("fail")
        val stale = source("stale")
        val now = 2_000_000L
        val validators = mapOf(
            recentOk.url to FeedConditionalValidators(lastFetchedAtMs = now - 30_000L),
            recentFail.url to FeedConditionalValidators(lastFailedAtMs = now - 30_000L),
            stale.url to FeedConditionalValidators(lastFetchedAtMs = now - AUTO_FEED_REFRESH_INTERVAL_MS - 1L),
        )

        val due = selectSourcesDueForRefresh(
            sources = listOf(recentOk, recentFail, stale),
            validators = validators,
            cachedItems = listOf(item("ok", "1"), item("stale", "2")),
            nowMs = now,
            manualRefresh = false,
        )

        assertEquals(listOf(stale), due)
    }
}
