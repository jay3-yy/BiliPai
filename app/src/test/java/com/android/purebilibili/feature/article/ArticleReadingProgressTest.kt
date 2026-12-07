package com.android.purebilibili.feature.article

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArticleReadingProgressTest {

    @Test
    fun readingProgress_hidesAtTopAndReachesOneAtBodyEnd() {
        assertEquals(
            0f,
            resolveArticleReadingProgress(
                firstVisibleIndex = 0,
                firstVisibleOffsetPx = 0,
                lastVisibleIndex = 2,
                lastVisibleEndOffsetPx = 1200,
                viewportEndOffsetPx = 1000,
                bodyItemCount = 10,
            ),
        )

        val middle = resolveArticleReadingProgress(
            firstVisibleIndex = 5,
            firstVisibleOffsetPx = 200,
            lastVisibleIndex = 7,
            lastVisibleEndOffsetPx = 1400,
            viewportEndOffsetPx = 1000,
            bodyItemCount = 10,
        )
        assertTrue(middle > 0.45f && middle < 0.65f)

        assertEquals(
            1f,
            resolveArticleReadingProgress(
                firstVisibleIndex = 7,
                firstVisibleOffsetPx = 100,
                lastVisibleIndex = 9,
                lastVisibleEndOffsetPx = 950,
                viewportEndOffsetPx = 1000,
                bodyItemCount = 10,
            ),
        )
    }
}
