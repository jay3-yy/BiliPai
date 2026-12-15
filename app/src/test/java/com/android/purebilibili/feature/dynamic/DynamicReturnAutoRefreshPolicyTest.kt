package com.android.purebilibili.feature.dynamic

import com.android.purebilibili.core.store.home.DynamicSettingsStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DynamicReturnAutoRefreshPolicyTest {

    @Test
    fun thresholdNormalization_mapsDisabledAndSupportedMinutes() {
        assertNull(resolveDynamicReturnAutoRefreshThresholdMs(0))
        assertEquals(3 * 60_000L, resolveDynamicReturnAutoRefreshThresholdMs(3))
        assertEquals(5 * 60_000L, resolveDynamicReturnAutoRefreshThresholdMs(5))
        assertEquals(10 * 60_000L, resolveDynamicReturnAutoRefreshThresholdMs(10))
        assertEquals(30 * 60_000L, resolveDynamicReturnAutoRefreshThresholdMs(30))
        // 未知值回退默认 5 分钟
        assertEquals(
            DynamicSettingsStore.DEFAULT_RETURN_AUTO_REFRESH_MINUTES * 60_000L,
            resolveDynamicReturnAutoRefreshThresholdMs(999),
        )
        assertEquals("关闭", DynamicSettingsStore.formatReturnAutoRefreshMinutesLabel(0))
        assertEquals("5 分钟", DynamicSettingsStore.formatReturnAutoRefreshMinutesLabel(5))
    }

    @Test
    fun returnCheck_requiresElapsedTimeAtLeastThreshold() {
        val thresholdMs = 5 * 60_000L
        assertFalse(
            shouldCheckDynamicUpdatesOnReturn(
                hasLoadedInitialContent = true,
                isLoggedIn = true,
                selectedUserId = null,
                isRefreshing = false,
                isLoading = false,
                leftPageAtElapsedMs = 10_000L,
                nowElapsedMs = 10_000L + thresholdMs - 1L,
                thresholdMs = thresholdMs,
            )
        )
        assertTrue(
            shouldCheckDynamicUpdatesOnReturn(
                hasLoadedInitialContent = true,
                isLoggedIn = true,
                selectedUserId = null,
                isRefreshing = false,
                isLoading = false,
                leftPageAtElapsedMs = 10_000L,
                nowElapsedMs = 10_000L + thresholdMs,
                thresholdMs = thresholdMs,
            )
        )
    }

    @Test
    fun returnCheck_skipsWhenDisabledUnloadedLoggedOutOrFilteringSingleUser() {
        val thresholdMs = 5 * 60_000L
        val leftAt = 1_000L
        val now = leftAt + thresholdMs + 1_000L

        assertFalse(
            shouldCheckDynamicUpdatesOnReturn(
                hasLoadedInitialContent = true,
                isLoggedIn = true,
                selectedUserId = null,
                isRefreshing = false,
                isLoading = false,
                leftPageAtElapsedMs = leftAt,
                nowElapsedMs = now,
                thresholdMs = null,
            )
        )
        assertFalse(
            shouldCheckDynamicUpdatesOnReturn(
                hasLoadedInitialContent = false,
                isLoggedIn = true,
                selectedUserId = null,
                isRefreshing = false,
                isLoading = false,
                leftPageAtElapsedMs = leftAt,
                nowElapsedMs = now,
                thresholdMs = thresholdMs,
            )
        )
        assertFalse(
            shouldCheckDynamicUpdatesOnReturn(
                hasLoadedInitialContent = true,
                isLoggedIn = false,
                selectedUserId = null,
                isRefreshing = false,
                isLoading = false,
                leftPageAtElapsedMs = leftAt,
                nowElapsedMs = now,
                thresholdMs = thresholdMs,
            )
        )
        assertFalse(
            shouldCheckDynamicUpdatesOnReturn(
                hasLoadedInitialContent = true,
                isLoggedIn = true,
                selectedUserId = 12345L,
                isRefreshing = false,
                isLoading = false,
                leftPageAtElapsedMs = leftAt,
                nowElapsedMs = now,
                thresholdMs = thresholdMs,
            )
        )
        assertFalse(
            shouldCheckDynamicUpdatesOnReturn(
                hasLoadedInitialContent = true,
                isLoggedIn = true,
                selectedUserId = null,
                isRefreshing = true,
                isLoading = false,
                leftPageAtElapsedMs = leftAt,
                nowElapsedMs = now,
                thresholdMs = thresholdMs,
            )
        )
    }

    @Test
    fun autoRefreshTrigger_requiresPositiveUpdatesActivePageAndSameAccountSession() {
        assertTrue(
            shouldAutoRefreshAndScrollToTopOnReturn(
                updateCount = 3,
                isPageActive = true,
                selectedUserId = null,
                isRefreshing = false,
                isLoading = false,
                sameAccountSession = true,
            )
        )
        // 无新动态时保留用户当前浏览位置
        assertFalse(
            shouldAutoRefreshAndScrollToTopOnReturn(
                updateCount = 0,
                isPageActive = true,
                selectedUserId = null,
                isRefreshing = false,
                isLoading = false,
                sameAccountSession = true,
            )
        )
        // 检测期间离开页面、切号或切到单个 UP 主，迟到响应不得触发回顶刷新
        assertFalse(
            shouldAutoRefreshAndScrollToTopOnReturn(
                updateCount = 5,
                isPageActive = false,
                selectedUserId = null,
                isRefreshing = false,
                isLoading = false,
                sameAccountSession = true,
            )
        )
        assertFalse(
            shouldAutoRefreshAndScrollToTopOnReturn(
                updateCount = 5,
                isPageActive = true,
                selectedUserId = null,
                isRefreshing = false,
                isLoading = false,
                sameAccountSession = false,
            )
        )
        assertFalse(
            shouldAutoRefreshAndScrollToTopOnReturn(
                updateCount = 5,
                isPageActive = true,
                selectedUserId = 42L,
                isRefreshing = false,
                isLoading = false,
                sameAccountSession = true,
            )
        )
    }
}
