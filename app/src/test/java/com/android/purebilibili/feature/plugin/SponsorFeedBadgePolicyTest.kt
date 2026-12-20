package com.android.purebilibili.feature.plugin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class SponsorFeedBadgePolicyTest {
    @Test
    fun sponsorBadgeRetry_usesBoundedExponentialBackoff() {
        assertEquals(5_000L, sponsorFeedBadgeRetryDelayMs(1))
        assertEquals(10_000L, sponsorFeedBadgeRetryDelayMs(2))
        assertEquals(20_000L, sponsorFeedBadgeRetryDelayMs(3))
        assertEquals(40_000L, sponsorFeedBadgeRetryDelayMs(4))
        assertEquals(60_000L, sponsorFeedBadgeRetryDelayMs(5))
        assertEquals(60_000L, sponsorFeedBadgeRetryDelayMs(100))
    }

    @Test
    fun sponsorBadge_preservesExistingLabelsAndDoesNotDuplicateServerBadge() {
        val existing = listOf("充电专属", "合作")
        assertSame(existing, mergeFeedStatusLabels(existing, null))
        val merged = mergeFeedStatusLabels(existing, SPONSOR_FEED_BADGE_LABEL)
        assertEquals(listOf("充电专属", "合作", "恰饭"), merged)
        assertSame(merged, mergeFeedStatusLabels(merged, SPONSOR_FEED_BADGE_LABEL))
        assertEquals(listOf("恰饭"), mergeFeedStatusLabels(emptyList(), SPONSOR_FEED_BADGE_LABEL))
    }
}
