package com.android.purebilibili.feature.list

/** 底栏搜索联动开启时，允许将关键词提交给当前底栏列表。 */
internal fun isListScopedSearchActive(
    bottomBarSearchEnabled: Boolean,
    listScopedSearchEnabled: Boolean,
): Boolean = bottomBarSearchEnabled && listScopedSearchEnabled

/** 页内搜索可接收关键词的通道类型；DYNAMIC 走关注 UP 过滤而非列表过滤。 */
internal enum class ListScopedSearchChannelKind {
    NONE,
    HISTORY,
    FAVORITE,
    WATCH_LATER,
    DYNAMIC,
}

/**
 * 把底栏条目名解析为页内搜索通道。以名字而非 BottomNavItem 类型入参，
 * 避免 list 策略层反向依赖 home 组件层；调用方传 [Enum.name] 即可。
 */
internal fun resolveListScopedSearchChannelKind(navItemName: String): ListScopedSearchChannelKind =
    when (navItemName) {
        "HISTORY" -> ListScopedSearchChannelKind.HISTORY
        "FAVORITE", "FAVORITE_SUBSCRIBED" -> ListScopedSearchChannelKind.FAVORITE
        "WATCHLATER" -> ListScopedSearchChannelKind.WATCH_LATER
        "DYNAMIC" -> ListScopedSearchChannelKind.DYNAMIC
        else -> ListScopedSearchChannelKind.NONE
    }
