package com.android.purebilibili.feature.dynamic

import com.android.purebilibili.core.store.home.DynamicSettingsStore

internal fun resolveDynamicReturnAutoRefreshThresholdMs(minutes: Int): Long? {
    val normalized = DynamicSettingsStore.normalizeReturnAutoRefreshMinutes(minutes)
    return if (normalized <= 0) null else normalized * 60_000L
}

/**
 * 离开动态页达到设定时长后，回到主时间线时先做轻量更新检测；
 * 浏览特定 UP 主筛选流、未登录、未完成首次真实加载或正在刷新时跳过。
 */
internal fun shouldCheckDynamicUpdatesOnReturn(
    hasLoadedInitialContent: Boolean,
    isLoggedIn: Boolean,
    selectedUserId: Long?,
    isRefreshing: Boolean,
    isLoading: Boolean,
    leftPageAtElapsedMs: Long?,
    nowElapsedMs: Long,
    thresholdMs: Long?,
): Boolean {
    if (!hasLoadedInitialContent || !isLoggedIn) return false
    if (selectedUserId != null) return false
    if (isRefreshing || isLoading) return false
    if (leftPageAtElapsedMs == null || thresholdMs == null) return false
    return (nowElapsedMs - leftPageAtElapsedMs) >= thresholdMs
}

/**
 * 更新检测返回后再次核对页面活跃度、账号会话与筛选状态，
 * 仅在确认有新动态（updateCount > 0）时自动回顶并刷新。
 */
internal fun shouldAutoRefreshAndScrollToTopOnReturn(
    updateCount: Int,
    isPageActive: Boolean,
    selectedUserId: Long?,
    isRefreshing: Boolean,
    isLoading: Boolean,
    sameAccountSession: Boolean,
): Boolean {
    if (!sameAccountSession || !isPageActive) return false
    if (selectedUserId != null) return false
    if (isRefreshing || isLoading) return false
    return updateCount > 0
}
