package com.android.purebilibili.feature.home

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomePublishTimePrefetchPolicyTest {
    @Test
    fun prefetchesOneRowAfterVisibleRange() {
        assertEquals(6..7, resolveHomePublishTimePrefetchRange(4..5, 20, columns = 2, backward = false))
        assertEquals(6..8, resolveHomePublishTimePrefetchRange(4..5, 20, columns = 3, backward = false))
        assertEquals(6..7, resolveHomePublishTimePrefetchRange(4..5, 10, columns = 2, backward = false))
    }

    @Test
    fun prefetchesOneRowBeforeVisibleRangeWhenScrollingBack() {
        assertEquals(2..3, resolveHomePublishTimePrefetchRange(4..5, 20, columns = 2, backward = true))
        assertEquals(0..1, resolveHomePublishTimePrefetchRange(2..3, 20, columns = 2, backward = true))
        assertNull(resolveHomePublishTimePrefetchRange(0..1, 20, columns = 2, backward = true))
    }

    @Test
    fun emptyOrTerminalRangesDoNotPrefetch() {
        assertNull(resolveHomePublishTimePrefetchRange(null, 20, columns = 2, backward = false))
        assertNull(resolveHomePublishTimePrefetchRange(0..0, 0, columns = 2, backward = false))
        assertNull(resolveHomePublishTimePrefetchRange(18..19, 20, columns = 2, backward = false))
    }
}
