package com.android.purebilibili.feature.home

import com.android.purebilibili.core.util.IdUtils
import com.android.purebilibili.data.model.response.VideoContentBadge
import com.android.purebilibili.data.model.response.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRecommendDedupeEngineTest {

    @Test
    fun avAndBvResolveToSameAidAndShareImpressionCount() {
        val aid = 170001L
        val bvid = IdUtils.av2bv(aid)
        val mobileCard = VideoItem(bvid = "av$aid", aid = 0L, title = "mobile")
        val webCard = VideoItem(bvid = bvid, aid = 0L, title = "web")

        assertEquals(aid, HomeRecommendDedupeEngine.resolveVideoDedupeAid(mobileCard))
        assertEquals(aid, HomeRecommendDedupeEngine.resolveVideoDedupeAid(webCard))

        val engine = HomeRecommendDedupeEngine()
        val t0 = 1_700_000_000L
        engine.recordImpressions(listOf(mobileCard), maxImpressions = 2, cooldownDays = 7, nowSec = t0)
        assertEquals(1, engine.currentCount(aid, cooldownDays = 7, nowSec = t0 + 10))

        engine.recordImpressions(listOf(webCard), maxImpressions = 2, cooldownDays = 7, nowSec = t0 + 20)
        assertEquals(2, engine.currentCount(aid, cooldownDays = 7, nowSec = t0 + 30))

        val filtered = engine.filterCandidates(listOf(mobileCard, webCard), maxImpressions = 2, cooldownDays = 7, nowSec = t0 + 60)
        assertTrue(filtered.kept.isEmpty())
        assertEquals(2, filtered.hidden.size)
    }

    @Test
    fun expiredCooldownResetsCounterAndAllowsRecommendationAgain() {
        val aid = 1234567L
        val card = VideoItem(bvid = IdUtils.av2bv(aid), aid = aid, title = "demo")
        val engine = HomeRecommendDedupeEngine()
        val t0 = 1_700_000_000L

        repeat(3) { step ->
            engine.recordImpressions(listOf(card), maxImpressions = 3, cooldownDays = 5, nowSec = t0 + step * 10L)
        }
        val blocked = engine.filterCandidates(listOf(card), maxImpressions = 3, cooldownDays = 5, nowSec = t0 + 4 * HomeRecommendDedupeEngine.SECONDS_PER_DAY)
        assertTrue(blocked.kept.isEmpty())

        val afterExpiry = t0 + 5 * HomeRecommendDedupeEngine.SECONDS_PER_DAY + 60L
        val allowed = engine.filterCandidates(listOf(card), maxImpressions = 3, cooldownDays = 5, nowSec = afterExpiry)
        assertEquals(1, allowed.kept.size)
        assertEquals(0, engine.currentCount(aid, cooldownDays = 5, nowSec = afterExpiry))
    }

    @Test
    fun countBadgeAddsAndClearsCleanly() {
        val base = VideoItem(
            bvid = "BV1xx411c7mD",
            title = "test",
            badges = listOf(VideoContentBadge(text = "充电专属")),
        )
        val badged = HomeRecommendDedupeEngine.applyCountBadge(base, count = 4, showBadge = true)
        assertEquals(listOf("充电专属", "×4"), badged.badges.map { it.text })

        val updated = HomeRecommendDedupeEngine.applyCountBadge(badged, count = 5, showBadge = true)
        assertEquals(listOf("充电专属", "×5"), updated.badges.map { it.text })

        val cleared = HomeRecommendDedupeEngine.applyCountBadge(updated, count = 5, showBadge = false)
        assertEquals(listOf("充电专属"), cleared.badges.map { it.text })
    }
}
