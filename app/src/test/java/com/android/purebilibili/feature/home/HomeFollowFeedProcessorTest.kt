package com.android.purebilibili.feature.home

import com.android.purebilibili.data.model.response.ArchiveMajor
import com.android.purebilibili.data.model.response.ArchiveStat
import com.android.purebilibili.data.model.response.DynamicAuthorModule
import com.android.purebilibili.data.model.response.DynamicContentModule
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.model.response.DynamicMajor
import com.android.purebilibili.data.model.response.DynamicModules
import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeFollowFeedProcessorTest {
    @Test
    fun followCardsRecognizeExclusiveFieldsAndExactServerBadgesWithoutDuplicateLabels() {
        fun labels(payload: String): List<String> {
            val archive = Json.decodeFromString<ArchiveMajor>(payload).copy(bvid = "BV42")
            val item = DynamicItem(
                modules = DynamicModules(
                    module_dynamic = DynamicContentModule(major = DynamicMajor(archive = archive)),
                ),
            )
            return mapHomeFollowDynamicItemsToVideos(listOf(item), emptySet()).single().statusLabels
        }
        listOf(
            """{"is_charging_arc":1}""",
            """{"is_upower_exclusive":true}""",
            """{"is_upower_exclusive_with_qa":"1"}""",
            """{"elec_arc_type":"1"}""",
            """{"is_ugcpay":1}""",
            """{"ugc_pay":1}""",
            """{"ugc_pay_preview":"1"}""",
            """{"badge":{"text":" 充电 "}}""",
            """{"badge":{"text":"充电专属"}}""",
            """{"badge":{"text":"充电专属"},"is_charging_arc":true}""",
        ).forEach { fields -> assertEquals(listOf("充电专属"), labels(fields), fields) }
        assertTrue(labels("""{"title":"充电专属介绍","badge":{"text":"投稿视频"}}""").isEmpty())
        assertTrue(labels("""{"badge":{"text":"充电专属抽奖"},"elec_arc_type":0}""").isEmpty())
    }

    @Test
    fun overlapUpdatesOnlyMatchingChargeStatusWithoutReorderingOrCountingNewCards() {
        val first = video(1).copy(progress = 42)
        val other = first.copy(dynamicId = "other")
        val exclusive = video(1).copy(isChargingArc = true)
        val refresh = merge(listOf(first, other), listOf(exclusive))
        assertEquals(0, refresh.insertedCount)
        assertEquals(listOf(first.copy(isChargingArc = true), other), refresh.videos)
        assertEquals(listOf(first, other), merge(refresh.videos, listOf(video(1))).videos)
        val page = merge(listOf(first), listOf(exclusive.copy(bvid = "BV2")), isLoadMore = true)
        assertEquals(listOf(first), page.videos)
    }

    @Test
    fun mappingKeepsVideoIdentityAndStatsWhileExcludingBlockedAndNonVideoItems() {
        val archive = ArchiveMajor(aid = "42", bvid = "BV42", duration_text = "01:02:03", stat = ArchiveStat(play = "1.2万", danmaku = "23"))
        val item = DynamicItem(
            id_str = " dynamic-42 ",
            modules = DynamicModules(
                module_author = DynamicAuthorModule(mid = 7, name = "author"),
                module_dynamic = DynamicContentModule(major = DynamicMajor(archive = archive)),
            ),
        )
        val blockedItem = item.copy(modules = item.modules.copy(module_author = DynamicAuthorModule(mid = 8)))
        val videos = mapHomeFollowDynamicItemsToVideos(listOf(item, blockedItem, DynamicItem()), setOf(8L))
        assertEquals(1, videos.size)
        with(videos.single()) {
            assertEquals("dynamic-42", dynamicId)
            assertEquals(42L, aid)
            assertEquals("BV42", bvid)
            assertEquals(7L, owner.mid)
            assertEquals(3723, duration)
            assertEquals(12000, stat.view)
            assertEquals(23, stat.danmaku)
        }
    }

    @Test
    fun incrementalRefreshPrependsAndDeduplicatesByDynamicIdentity() {
        val old = video(1)
        val new = video(2)
        val merge = merge(listOf(old), listOf(new, old, new))
        assertTrue(merge.canPrepend)
        assertEquals(listOf(new, old), merge.videos)
        assertEquals(1, merge.insertedCount)
    }

    @Test
    fun disconnectedTimelineAndForcedReplacementDiscardOldContent() {
        val old = video(1)
        val new = video(2)
        val disconnected = merge(listOf(old), listOf(new))
        assertFalse(disconnected.canPrepend)
        assertEquals(listOf(new), disconnected.videos)
        val replacement = merge(listOf(old, new), listOf(old), forceReplace = true)
        assertFalse(replacement.canPrepend)
        assertEquals(listOf(old), replacement.videos)
    }

    @Test
    fun paginationAppendsWithoutDroppingRetainedItems() {
        val old = video(1)
        val new = video(2)
        assertEquals(listOf(old, new), merge(listOf(old), listOf(old, new), isLoadMore = true).videos)
    }

    @Test
    fun aDismissedCardDoesNotReturnWhenTheRequestFinishes() {
        val dismissed = video(1)
        val retained = video(2)
        val result = mergeHomeFollowFeed(
            currentVideos = listOf(retained), incomingVideos = listOf(dismissed, retained),
            isLoadMore = false, incrementalRefreshEnabled = false,
            usedUpdateBaseline = false, forceReplace = true,
            requestVideos = listOf(dismissed, retained),
        )
        assertEquals(listOf(retained), result.videos)
    }

    @Test
    fun differentDynamicsSharingAVideoRemainSeparateCards() {
        val first = video(1)
        val second = first.copy(dynamicId = "another-dynamic")
        assertEquals(listOf(first, second), merge(listOf(first), listOf(second), isLoadMore = true).videos)
    }

    private fun video(id: Long) = VideoItem(id = id, bvid = "BV$id", dynamicId = "dynamic-$id")

    private fun merge(
        current: List<VideoItem>, incoming: List<VideoItem>,
        forceReplace: Boolean = false, isLoadMore: Boolean = false,
    ) = mergeHomeFollowFeed(current, incoming, isLoadMore, true, false, forceReplace)
}
