package com.android.purebilibili.feature.home

import androidx.compose.runtime.mutableStateOf
import com.android.purebilibili.data.model.response.VideoItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomeCoverLoadRangeTest {
    @Test
    fun onlyVisibleKeysLoadWhenWaterfallHasGapsOrTheFeedIsReordered() {
        val keys = resolveHomeCategoryVideoGridKeys(listOf("A", "B", "A", "C").map { VideoItem(bvid = "BV$it") })
        val visible = mutableStateOf<Set<Any>>(emptySet())
        val allowed = keys.map { homeCoverInViewport(visible, it) }

        for (mask in 0 until (1 shl keys.size)) {
            val indices = keys.indices.filter { mask and (1 shl it) != 0 }
            visible.value = indices.map { keys[it] }.reversed().toSet() + "home_hero_carousel"
            assertEquals(indices, keys.indices.filter { allowed[it].value }, "visible mask=$mask")
        }
        visible.value = setOf("home_hero_carousel")
        assertEquals(emptyList(), keys.indices.filter { allowed[it].value })
    }

    @Test
    fun individualCardsPreloadAfterTheLastVisibleVideo() {
        val keys = resolveHomeCategoryVideoGridKeys(List(30) { VideoItem(bvid = "BV$it") })
        val ranges = resolveHomeFeedVideoRangesByLazyKey(keys)
        val visible = resolveHomeVisibleVideoRange(setOf(keys[8], keys[9], "home_hero_carousel"), ranges)!!
        assertEquals(8..9, visible)
        assertEquals(10..11, resolveHomeCoverPreloadRange(false, false, visible.last, keys.size, 2))
    }

    @Test
    fun waterfallUsesDisplayedOrderAfterCarouselItemsAreExcluded() {
        val displayed = listOf(8, 2, 12, 4, 9).map { VideoItem(bvid = "BV$it") }
        val keys = resolveHomeCategoryVideoGridKeys(displayed)
        val ranges = resolveHomeFeedVideoRangesByLazyKey(keys)
        val visible = resolveHomeVisibleVideoRange(setOf(keys[2], keys[0]), ranges)!!

        assertEquals(0..2, visible)
        val preload = resolveHomeCoverPreloadRange(false, false, visible.last, displayed.size, 2)!!
        assertEquals(listOf("BV4", "BV9"), preload.map { displayed[it].bvid })
        assertNull(resolveHomeVisibleVideoRange(setOf("home_hero_carousel", "feed_chrome_top_inset"), ranges))
    }
}
