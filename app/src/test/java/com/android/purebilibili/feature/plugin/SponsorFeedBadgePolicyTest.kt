package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.util.IdUtils
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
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

    @Test
    fun resolveSponsorFeedBadgeBvid_convertsAppFeedAvIdsAndRejectsNonVideos() {
        val expectedBv = IdUtils.av2bv(170001L)
        assertEquals(expectedBv, resolveSponsorFeedBadgeBvid(expectedBv))
        assertEquals(expectedBv, resolveSponsorFeedBadgeBvid("  $expectedBv  "))
        assertEquals(expectedBv, resolveSponsorFeedBadgeBvid("bv" + expectedBv.substring(2)))
        assertEquals(expectedBv, resolveSponsorFeedBadgeBvid("av170001"))
        assertEquals(expectedBv, resolveSponsorFeedBadgeBvid("AV170001"))
        assertNull(resolveSponsorFeedBadgeBvid(""))
        assertNull(resolveSponsorFeedBadgeBvid("av0"))
        assertNull(resolveSponsorFeedBadgeBvid("av-1"))
        assertNull(resolveSponsorFeedBadgeBvid("avabc"))
        assertNull(resolveSponsorFeedBadgeBvid("av2251799813685248"))
        assertNull(resolveSponsorFeedBadgeBvid("bangumi:12345"))
        assertNull(resolveSponsorFeedBadgeBvid("dynamic:67890"))
    }
}
