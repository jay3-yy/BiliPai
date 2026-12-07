package com.android.purebilibili.feature.search

import com.android.purebilibili.data.repository.SearchDuration
import com.android.purebilibili.data.repository.SearchOrder
import java.util.Calendar
import java.util.concurrent.TimeUnit
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/**
 * BiliPai-aligned video filter options and labels for the search result chrome.
 */
enum class SearchVideoPubTimeType(private val defaultLabel: String, val labelRes: Int) {
    ALL("不限", R.string.w14_srch_pub_all),
    DAY("最近一天", R.string.w14_srch_pub_day),
    WEEK("最近一周", R.string.w14_srch_pub_week),
    HALF_YEAR("最近半年", R.string.w14_srch_pub_half_year),
    CUSTOM("自定义", R.string.w14_srch_pub_custom);

    val label: String
        get() = localizedString(labelRes, defaultLabel)
}

data class SearchVideoZoneOption(
    val tid: Int,
    val label: String
)

data class SearchPubTimeRange(
    val beginEpochSeconds: Long?,
    val endEpochSeconds: Long?
)

fun resolveSearchLandingSectionOrder(): List<SearchLandingSection> {
    // Portrait order in BiliPai / official search: trending → history → discover.
    return listOf(
        SearchLandingSection.TRENDING,
        SearchLandingSection.HISTORY,
        SearchLandingSection.DISCOVER
    )
}

enum class SearchLandingSection {
    TRENDING,
    HISTORY,
    DISCOVER
}

fun resolveSearchOrderChipLabel(order: SearchOrder): String {
    return when (order) {
        SearchOrder.TOTALRANK -> localizedString(R.string.search_order_default, "默认排序")
        SearchOrder.CLICK -> localizedString(R.string.search_order_views, "播放多")
        SearchOrder.PUBDATE -> localizedString(R.string.search_order_newest, "新发布")
        SearchOrder.DM -> localizedString(R.string.search_order_danmaku, "弹幕多")
        SearchOrder.STOW -> localizedString(R.string.search_order_favorites, "收藏多")
        SearchOrder.SCORES -> localizedString(R.string.search_order_comments, "评论多")
        SearchOrder.ATTENTION -> localizedString(R.string.search_order_likes, "喜欢多")
    }
}

fun resolveSearchDurationChipLabel(duration: SearchDuration): String {
    return when (duration) {
        SearchDuration.ALL -> localizedString(R.string.search_duration_all, "全部时长")
        SearchDuration.UNDER_10MIN -> localizedString(R.string.search_duration_under_10, "0-10分钟")
        SearchDuration.TEN_TO_30MIN -> localizedString(R.string.search_duration_10_30, "10-30分钟")
        SearchDuration.THIRTY_TO_60MIN -> localizedString(R.string.search_duration_30_60, "30-60分钟")
        SearchDuration.OVER_60MIN -> localizedString(R.string.search_duration_over_60, "60分钟+")
    }
}

fun resolveSearchVideoOrderOptions(): List<SearchOrder> {
    return listOf(
        SearchOrder.TOTALRANK,
        SearchOrder.CLICK,
        SearchOrder.PUBDATE,
        SearchOrder.DM,
        SearchOrder.STOW,
        SearchOrder.SCORES
    )
}

fun resolveSearchVideoDurationOptions(): List<SearchDuration> {
    return SearchDuration.entries.toList()
}

/**
 * Full zone list aligned with BiliPai [VideoZoneType].
 */
fun resolveSearchVideoZoneOptions(): List<SearchVideoZoneOption> {
    return listOf(
        SearchVideoZoneOption(0, localizedString(R.string.w14_all, "全部")),
        SearchVideoZoneOption(1, localizedString(R.string.w14_zone_douga, "动画")),
        SearchVideoZoneOption(13, localizedString(R.string.w14_zone_anime, "番剧")),
        SearchVideoZoneOption(167, localizedString(R.string.w14_zone_guochuang, "国创")),
        SearchVideoZoneOption(3, localizedString(R.string.w14_zone_music, "音乐")),
        SearchVideoZoneOption(129, localizedString(R.string.w14_zone_dance, "舞蹈")),
        SearchVideoZoneOption(4, localizedString(R.string.w14_zone_game, "游戏")),
        SearchVideoZoneOption(36, localizedString(R.string.w14_zone_knowledge, "知识")),
        SearchVideoZoneOption(188, localizedString(R.string.w14_zone_tech, "科技")),
        SearchVideoZoneOption(234, localizedString(R.string.w14_zone_sports, "运动")),
        SearchVideoZoneOption(223, localizedString(R.string.w14_zone_car, "汽车")),
        SearchVideoZoneOption(160, localizedString(R.string.w14_zone_life, "生活")),
        SearchVideoZoneOption(221, localizedString(R.string.w14_zone_food, "美食")),
        SearchVideoZoneOption(217, localizedString(R.string.w14_zone_animal, "动物")),
        SearchVideoZoneOption(119, localizedString(R.string.w14_zone_kichiku, "鬼畜")),
        SearchVideoZoneOption(115, localizedString(R.string.w14_zone_fashion, "时尚")),
        SearchVideoZoneOption(202, localizedString(R.string.w14_zone_info, "资讯")),
        SearchVideoZoneOption(5, localizedString(R.string.w14_zone_ent, "娱乐")),
        SearchVideoZoneOption(181, localizedString(R.string.w14_zone_cinephile, "影视")),
        SearchVideoZoneOption(177, localizedString(R.string.w14_zone_doc, "记录")),
        SearchVideoZoneOption(23, localizedString(R.string.w14_zone_movie, "电影")),
        SearchVideoZoneOption(11, localizedString(R.string.w14_zone_tv, "电视"))
    )
}

fun resolveSearchVideoZoneLabel(tid: Int): String {
    return resolveSearchVideoZoneOptions().firstOrNull { it.tid == tid }?.label
        ?: if (tid == 0) localizedString(R.string.w14_all, "全部") else localizedString(R.string.w14_spc_zone_id_fmt, "分区$tid", tid)
}

/**
 * Resolve publish-time filter range. [nowMillis] is injectable for tests.
 * Custom range expects [customBeginEpochSeconds] / [customEndEpochSeconds] already normalized.
 */
fun resolveSearchPubTimeRange(
    type: SearchVideoPubTimeType,
    nowMillis: Long = System.currentTimeMillis(),
    customBeginEpochSeconds: Long? = null,
    customEndEpochSeconds: Long? = null
): SearchPubTimeRange {
    if (type == SearchVideoPubTimeType.ALL) {
        return SearchPubTimeRange(beginEpochSeconds = null, endEpochSeconds = null)
    }
    if (type == SearchVideoPubTimeType.CUSTOM) {
        return SearchPubTimeRange(
            beginEpochSeconds = customBeginEpochSeconds,
            endEpochSeconds = customEndEpochSeconds
        )
    }

    val calendar = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val end = calendar.run {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
        timeInMillis
    }
    val dayOffset = when (type) {
        SearchVideoPubTimeType.DAY -> 0
        SearchVideoPubTimeType.WEEK -> 6
        SearchVideoPubTimeType.HALF_YEAR -> 179
        else -> 0
    }
    calendar.timeInMillis = nowMillis
    calendar.add(Calendar.DAY_OF_YEAR, -dayOffset)
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    val begin = calendar.timeInMillis

    return SearchPubTimeRange(
        beginEpochSeconds = TimeUnit.MILLISECONDS.toSeconds(begin),
        endEpochSeconds = TimeUnit.MILLISECONDS.toSeconds(end)
    )
}

fun resolveSearchDurationSelection(
    selected: SearchDuration
): Set<SearchDuration> {
    return if (selected == SearchDuration.ALL) emptySet() else setOf(selected)
}

fun resolveSelectedSearchDuration(
    durations: Set<SearchDuration>
): SearchDuration {
    if (durations.isEmpty() || SearchDuration.ALL in durations) return SearchDuration.ALL
    return durations.firstOrNull { it != SearchDuration.ALL } ?: SearchDuration.ALL
}

fun hasActiveSearchVideoFilters(
    durations: Set<SearchDuration>,
    videoTid: Int,
    pubTimeType: SearchVideoPubTimeType
): Boolean {
    return durations.isNotEmpty() ||
        videoTid != 0 ||
        pubTimeType != SearchVideoPubTimeType.ALL
}

const val SEARCH_VIDEO_FILTER_MIN_VISIBLE_ITEM_COUNT = 3
const val SEARCH_VIDEO_FILTER_PREFERRED_FULL_ROW_MIN_WIDTH_DP = 80

fun shouldScrollSearchVideoFilter(
    itemCount: Int,
    viewportWidthDp: Int,
    preferredFullRowMinWidthDp: Int = SEARCH_VIDEO_FILTER_PREFERRED_FULL_ROW_MIN_WIDTH_DP,
): Boolean {
    if (itemCount <= 0 || viewportWidthDp <= 0) return false
    return (viewportWidthDp / itemCount) < preferredFullRowMinWidthDp
}

fun resolveSearchVideoFilterAdaptiveItemWidthDp(
    itemCount: Int,
    viewportWidthDp: Int,
    visibleItemCount: Int = SEARCH_VIDEO_FILTER_MIN_VISIBLE_ITEM_COUNT,
): Int {
    if (itemCount <= 0 || viewportWidthDp <= 0) return 80
    return (viewportWidthDp / visibleItemCount.coerceAtLeast(1)).coerceAtLeast(64)
}

fun resolveSearchVideoFilterDragScrollDeltaPx(
    indicatorPosition: Float,
    itemWidthPx: Float,
    viewportWidthPx: Float,
    currentScrollPx: Float,
    containerHorizontalPaddingPx: Float = 0f,
    edgePaddingPx: Float = 0f
): Float {
    if (itemWidthPx <= 0f || viewportWidthPx <= 0f) return 0f
    val indicatorLeftPx =
        containerHorizontalPaddingPx + indicatorPosition * itemWidthPx - currentScrollPx
    val indicatorRightPx = indicatorLeftPx + itemWidthPx
    return when {
        indicatorLeftPx < edgePaddingPx -> indicatorLeftPx - edgePaddingPx
        indicatorRightPx > viewportWidthPx - edgePaddingPx ->
            indicatorRightPx - (viewportWidthPx - edgePaddingPx)
        else -> 0f
    }
}

const val SEARCH_TYPE_TAB_MIN_VISIBLE_ITEM_COUNT = 5
const val SEARCH_TYPE_TAB_PREFERRED_FULL_ROW_MIN_WIDTH_DP = 64

fun shouldScrollSearchTypeTabs(
    itemCount: Int,
    viewportWidthDp: Int,
    preferredFullRowMinWidthDp: Int = SEARCH_TYPE_TAB_PREFERRED_FULL_ROW_MIN_WIDTH_DP,
): Boolean {
    if (itemCount <= 0 || viewportWidthDp <= 0) return false
    return (viewportWidthDp / itemCount) < preferredFullRowMinWidthDp
}

fun resolveSearchTypeTabAdaptiveItemWidthDp(
    itemCount: Int,
    viewportWidthDp: Int,
    visibleItemCount: Int = SEARCH_TYPE_TAB_MIN_VISIBLE_ITEM_COUNT,
): Int {
    if (itemCount <= 0 || viewportWidthDp <= 0) return 68
    val rawWidthDp = viewportWidthDp / visibleItemCount.coerceAtLeast(1)
    return rawWidthDp.coerceIn(60, 80)
}

fun resolveSearchTypeTabDragScrollDeltaPx(
    indicatorPosition: Float,
    itemWidthPx: Float,
    viewportWidthPx: Float,
    currentScrollPx: Float,
    containerHorizontalPaddingPx: Float = 0f,
    edgePaddingPx: Float = 0f
): Float = resolveSearchVideoFilterDragScrollDeltaPx(
    indicatorPosition = indicatorPosition,
    itemWidthPx = itemWidthPx,
    viewportWidthPx = viewportWidthPx,
    currentScrollPx = currentScrollPx,
    containerHorizontalPaddingPx = containerHorizontalPaddingPx,
    edgePaddingPx = edgePaddingPx,
)


