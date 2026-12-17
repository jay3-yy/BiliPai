package com.android.purebilibili.feature.dynamic

import com.android.purebilibili.core.store.ContentFilterReason
import com.android.purebilibili.core.store.home.DynamicFeedTypeFilterPreferences
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.repository.recordFilteredDynamic

data class DynamicFeedFilterState(
    val selectedFollowGroupTagId: Long? = null,
    val hideForward: Boolean = false,
    val hideLottery: Boolean = false,
    val hideGoods: Boolean = false,
    val hideReserve: Boolean = false,
    val hideArticle: Boolean = false,
    val hideLiveRcmd: Boolean = false,
    val hideChargingExclusive: Boolean = false,
) {
    val hasTypeFilter: Boolean
        get() = hideForward ||
            hideLottery ||
            hideGoods ||
            hideReserve ||
            hideArticle ||
            hideLiveRcmd ||
            hideChargingExclusive

    val isActive: Boolean
        get() = selectedFollowGroupTagId != null || hasTypeFilter
}

internal fun DynamicFeedTypeFilterPreferences.toFilterState(
    selectedFollowGroupTagId: Long?,
): DynamicFeedFilterState = DynamicFeedFilterState(
    selectedFollowGroupTagId = selectedFollowGroupTagId,
    hideForward = hideForward,
    hideLottery = hideLottery,
    hideGoods = hideGoods,
    hideReserve = hideReserve,
    hideArticle = hideArticle,
    hideLiveRcmd = hideLiveRcmd,
    hideChargingExclusive = hideChargingExclusive,
)

internal fun DynamicFeedFilterState.toPreferences(): DynamicFeedTypeFilterPreferences =
    DynamicFeedTypeFilterPreferences(
        hideForward = hideForward,
        hideLottery = hideLottery,
        hideGoods = hideGoods,
        hideReserve = hideReserve,
        hideArticle = hideArticle,
        hideLiveRcmd = hideLiveRcmd,
        hideChargingExclusive = hideChargingExclusive,
    )

internal fun filterDynamicFeedItems(
    items: List<DynamicItem>,
    filter: DynamicFeedFilterState,
    selectedGroupMemberMids: Set<Long>?,
): List<DynamicItem> {
    if (!filter.isActive || items.isEmpty()) return items
    return items.filter { item ->
        shouldKeepDynamicFeedItem(
            item = item,
            filter = filter,
            selectedGroupMemberMids = selectedGroupMemberMids,
        )
    }
}

internal fun resolveDynamicTypeFilterReason(
    item: DynamicItem,
    filter: DynamicFeedFilterState,
): ContentFilterReason? {
    if (filter.hideForward && item.type == "DYNAMIC_TYPE_FORWARD") return ContentFilterReason.DYNAMIC_FORWARD
    if (filter.hideArticle && (item.type == "DYNAMIC_TYPE_ARTICLE" || item.orig?.type == "DYNAMIC_TYPE_ARTICLE")) {
        return ContentFilterReason.DYNAMIC_ARTICLE
    }
    if (filter.hideLiveRcmd && (item.type == "DYNAMIC_TYPE_LIVE_RCMD" || item.orig?.type == "DYNAMIC_TYPE_LIVE_RCMD")) {
        return ContentFilterReason.DYNAMIC_LIVE
    }
    if (filter.hideChargingExclusive && (isChargingExclusiveDynamic(item) || item.orig?.let(::isChargingExclusiveDynamic) == true)) {
        return ContentFilterReason.DYNAMIC_CHARGING_EXCLUSIVE
    }
    if (filter.hideGoods && (isGoodsDynamic(item) || item.orig?.let(::isGoodsDynamic) == true)) {
        return ContentFilterReason.GOODS_DYNAMIC
    }
    if (filter.hideReserve && (isReserveDynamic(item) || item.orig?.let(::isReserveDynamic) == true)) {
        return ContentFilterReason.DYNAMIC_RESERVE
    }
    if (filter.hideLottery && (isLotteryDynamic(item) || item.orig?.let(::isLotteryDynamic) == true)) {
        return ContentFilterReason.DYNAMIC_LOTTERY
    }
    return null
}

internal fun recordFilteredDynamicFeedTypeHits(
    items: List<DynamicItem>,
    filter: DynamicFeedFilterState,
) {
    if (!filter.hasTypeFilter || items.isEmpty()) return
    for (item in items) {
        val reason = resolveDynamicTypeFilterReason(item, filter) ?: continue
        recordFilteredDynamic(item, reason)
    }
}

internal fun shouldKeepDynamicFeedItem(
    item: DynamicItem,
    filter: DynamicFeedFilterState,
    selectedGroupMemberMids: Set<Long>?,
): Boolean {
    if (filter.selectedFollowGroupTagId != null && selectedGroupMemberMids != null) {
        val authorMid = item.modules.module_author?.mid ?: 0L
        if (authorMid !in selectedGroupMemberMids) return false
    }
    return resolveDynamicTypeFilterReason(item, filter) == null
}

internal fun extractDynamicFilterText(item: DynamicItem): String = buildString {
    appendDynamicOwnText(item)
    item.orig?.let { orig ->
        if (isNotEmpty()) append('\n')
        appendDynamicOwnText(orig)
    }
}

private fun isChargingExclusiveDynamic(item: DynamicItem): Boolean {
    // 视频/合集卡上的结构化标记，聚合 is_charging_arc / is_upower_exclusive / ugc_pay / badge。
    val major = item.modules.module_dynamic?.major
    if (major?.archive?.isChargingExclusive == true) return true
    if (major?.ugc_season?.archive?.isChargingExclusive == true) return true
    // 充电专属图文动态的 basic.is_only_fans 标记。
    return item.basic?.is_only_fans == true
}

private fun isGoodsDynamic(item: DynamicItem): Boolean {
    val additional = item.modules.module_dynamic?.additional ?: return false
    return additional.goods != null || additional.type == "ADDITIONAL_TYPE_GOODS"
}

private fun isReserveDynamic(item: DynamicItem): Boolean {
    val additional = item.modules.module_dynamic?.additional ?: return false
    return additional.reserve != null || additional.type == "ADDITIONAL_TYPE_RESERVE"
}

private fun isLotteryDynamic(item: DynamicItem): Boolean {
    val additional = item.modules.module_dynamic?.additional
    if (additional?.type == "ADDITIONAL_TYPE_LOTTERY") return true
    val desc = item.modules.module_dynamic?.desc?.text.orEmpty()
    return desc.contains("互动抽奖")
}

private fun StringBuilder.appendDynamicOwnText(item: DynamicItem) {
    val dynamic = item.modules.module_dynamic ?: return
    dynamic.desc?.text?.takeIf { it.isNotBlank() }?.let { append(it).append('\n') }
    dynamic.major?.archive?.title?.takeIf { it.isNotBlank() }?.let { append(it).append('\n') }
    dynamic.major?.opus?.title?.takeIf { it.isNotBlank() }?.let { append(it).append('\n') }
    dynamic.major?.opus?.summary?.text?.takeIf { it.isNotBlank() }?.let { append(it).append('\n') }
    dynamic.major?.article?.title?.takeIf { it.isNotBlank() }?.let { append(it).append('\n') }
}
