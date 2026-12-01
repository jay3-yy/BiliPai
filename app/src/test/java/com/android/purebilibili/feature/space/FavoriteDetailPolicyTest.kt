package com.android.purebilibili.feature.space

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FavoriteDetailPolicyTest {
    @Test
    fun `oldest first starts at final server page including partial pages`() {
        val cases = mapOf(0 to 1, 1 to 1, 20 to 1, 21 to 2, 40 to 2, 41 to 3)
        cases.forEach { (count, expectedPage) ->
            assertEquals(expectedPage, favoriteLastServerPage(count), "resource count $count")
        }
    }

    @Test
    fun `final server page arithmetic does not overflow`() {
        assertEquals(107374183, favoriteLastServerPage(Int.MAX_VALUE))
    }

    @Test
    fun `random sort shuffles every server page exactly once`() {
        val pages = shuffledFavoriteServerPages(totalPages = 10, random = Random(42))
        assertEquals((1..10).toList(), pages.sorted(), "每页都应且仅应出现一次")
        assertEquals(10, pages.size)

        val small = shuffledFavoriteServerPages(totalPages = 0)
        assertEquals(listOf(1), small, "空收藏夹至少有一个可探测页")
    }

    @Test
    fun `random sort batches cover all pages in order`() {
        val pages = listOf(7, 2, 9, 1, 5, 4, 8, 3, 6, 10)
        val batches = favoriteServerPageBatches(pages, batchSize = 3)
        assertEquals(listOf(listOf(7, 2, 9), listOf(1, 5, 4), listOf(8, 3, 6), listOf(10)), batches)
        assertTrue(batches.flatten() == pages, "分批不得丢页或改变顺序")
        assertEquals(pages.chunked(1), favoriteServerPageBatches(pages, batchSize = 0), "非法批大小回退为 1 页一批")
    }
}

