package com.android.purebilibili.feature.home

import androidx.compose.material3.DrawerValue

/**
 * 首页抽屉关闭时由头像或分页边界发起打开，抽屉宿主不参与全屏手势竞争。
 * 抽屉已经打开或正在打开时保留横向拖拽，供用户自然地侧滑关闭。
 */
internal fun shouldEnableHomeDrawerGestures(
    currentValue: DrawerValue,
    targetValue: DrawerValue,
): Boolean {
    return currentValue == DrawerValue.Open || targetValue == DrawerValue.Open
}

/**
 * 首页首个分页支持右滑打开个人侧边栏，分类栏隐藏时也保留入口。
 */
internal fun shouldAllowHomeFirstTabSwipeToOpenDrawer(
    isSwipeDrawerEnabled: Boolean,
    isHomeDrawerAvailable: Boolean,
    isTopLevelActive: Boolean,
    currentPage: Int,
    isDrawerClosed: Boolean,
    isSubscriptionArticleOpen: Boolean = false,
): Boolean {
    return isSwipeDrawerEnabled &&
        isHomeDrawerAvailable &&
        isTopLevelActive &&
        currentPage == 0 &&
        isDrawerClosed &&
        !isSubscriptionArticleOpen
}
