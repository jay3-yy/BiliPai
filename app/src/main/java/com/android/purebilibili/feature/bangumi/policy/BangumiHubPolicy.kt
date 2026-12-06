package com.android.purebilibili.feature.bangumi

import androidx.compose.runtime.Immutable
import com.android.purebilibili.data.model.response.BangumiIndexConditionData
import com.android.purebilibili.data.model.response.BangumiSearchItem
import com.android.purebilibili.data.model.response.TimelineDay
import com.android.purebilibili.data.model.response.TimelineEpisode
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

private val bangumiYearRangeLabel = Regex("""^(\d{4})\s*[-–~至]\s*(\d{4})(年?)$""")

internal fun resolveBangumiIndexChoiceDisplayLabel(
    group: BangumiIndexFilterGroupUi,
    choice: BangumiIndexChoice,
    liquidGlassEnabled: Boolean,
): String {
    if (!liquidGlassEnabled || (group.field != "year" && !group.label.contains("年"))) return choice.label
    val match = bangumiYearRangeLabel.matchEntire(choice.label) ?: return choice.label
    val firstYear = match.groupValues[1].toInt()
    val secondYear = match.groupValues[2].toInt()
    if (firstYear / 100 != secondYear / 100) return choice.label
    val startYear = minOf(firstYear, secondYear)
    val endYear = maxOf(firstYear, secondYear)
    return "$startYear–${(endYear % 100).toString().padStart(2, '0')}${match.groupValues[3]}"
}

enum class BangumiChannel(val followType: Int, val label: String, val labelRes: Int) {
    BANGUMI(MY_FOLLOW_TYPE_BANGUMI, "番剧", R.string.w12_pgm_channel_bangumi),
    CINEMA(MY_FOLLOW_TYPE_CINEMA, "影视", R.string.w12_pgm_channel_cinema);
    fun localizedLabel(): String = localizedString(labelRes, label)
}

enum class BangumiHubPage {
    HOME,
    INDEX,
    FOLLOW,
    SEARCH,
}

enum class BangumiFollowStatus(val value: Int, val label: String, val labelRes: Int) {
    WANT(1, "想看", R.string.w12_pgm_status_want),
    WATCHING(2, "在看", R.string.w12_pgm_status_watching),
    WATCHED(3, "看过", R.string.w12_pgm_status_watched);
    fun localizedLabel(): String = localizedString(labelRes, label)
}

enum class BangumiIndexCategory(
    val label: String,
    val labelRes: Int,
    val seasonType: Int? = null,
    val indexType: Int? = null,
) {
    BANGUMI(label = "番剧", labelRes = R.string.w12_pgm_channel_bangumi, seasonType = 1),
    GUOCHUANG(label = "国创", labelRes = R.string.w12_pgm_cat_guochuang, seasonType = 4),
    CINEMA_ALL(label = "全部", labelRes = R.string.w12_all, indexType = 102),
    MOVIE(label = "电影", labelRes = R.string.w12_pgm_cat_movie, indexType = 2),
    TV_SHOW(label = "电视剧", labelRes = R.string.w12_pgm_cat_tv, indexType = 5),
    DOCUMENTARY(label = "纪录片", labelRes = R.string.w12_pgm_cat_documentary, indexType = 3),
    VARIETY(label = "综艺", labelRes = R.string.w12_pgm_cat_variety, indexType = 7);
    fun localizedLabel(): String = localizedString(labelRes, label)
}

fun bangumiIndexCategoriesForChannel(
    channel: BangumiChannel,
): List<BangumiIndexCategory> = when (channel) {
    BangumiChannel.BANGUMI -> listOf(BangumiIndexCategory.BANGUMI)
    BangumiChannel.CINEMA -> listOf(
        BangumiIndexCategory.CINEMA_ALL,
        BangumiIndexCategory.MOVIE,
        BangumiIndexCategory.TV_SHOW,
        BangumiIndexCategory.DOCUMENTARY,
        BangumiIndexCategory.VARIETY,
    )
}

fun resolveBangumiSearchCategories(
    channel: BangumiChannel,
): List<BangumiIndexCategory> = when (channel) {
    BangumiChannel.BANGUMI -> listOf(BangumiIndexCategory.BANGUMI, BangumiIndexCategory.GUOCHUANG)
    BangumiChannel.CINEMA -> bangumiIndexCategoriesForChannel(channel)
}

fun resolveDefaultBangumiSearchCategory(
    channel: BangumiChannel,
    preferred: BangumiIndexCategory?,
): BangumiIndexCategory {
    val categories = resolveBangumiSearchCategories(channel)
    return preferred?.takeIf(categories::contains) ?: categories.first()
}

fun resolveBangumiSearchSeasonType(
    category: BangumiIndexCategory,
): Int = category.seasonType ?: category.indexType ?: 1

fun filterBangumiSearchItems(
    items: List<BangumiSearchItem>,
    category: BangumiIndexCategory,
): List<BangumiSearchItem> {
    if (category == BangumiIndexCategory.CINEMA_ALL) return items
    val targetType = resolveBangumiSearchSeasonType(category)
    return items.filter { item ->
        when {
            item.seasonType > 0 -> item.seasonType == targetType
            item.seasonTypeName.isNotBlank() -> item.seasonTypeName.contains(category.label)
            else -> false
        }
    }
}

@Immutable
data class BangumiIndexChoice(
    val label: String,
    val keyword: String,
    val sort: String? = null,
)

@Immutable
data class BangumiIndexFilterGroupUi(
    val field: String,
    val label: String,
    val choices: List<BangumiIndexChoice>,
)

enum class BangumiBackAction {
    CLEAR_SELECTION,
    CLOSE_SEARCH,
    SHOW_HOME,
    EXIT_SCREEN,
}

@Immutable
data class BangumiIndexQueryTarget(
    val seasonType: Int?,
    val indexType: Int?,
)

fun resolveBangumiChannel(initialType: Int): BangumiChannel = when (initialType) {
    1, 4 -> BangumiChannel.BANGUMI
    else -> BangumiChannel.CINEMA
}

fun resolveDefaultBangumiIndexCategory(channel: BangumiChannel): BangumiIndexCategory = when (channel) {
    BangumiChannel.BANGUMI -> BangumiIndexCategory.BANGUMI
    BangumiChannel.CINEMA -> BangumiIndexCategory.CINEMA_ALL
}

fun resolveBangumiIndexQueryTarget(category: BangumiIndexCategory): BangumiIndexQueryTarget =
    BangumiIndexQueryTarget(
        seasonType = category.seasonType,
        indexType = category.indexType,
    )

fun resolveBangumiBackAction(
    page: BangumiHubPage,
    hasSelection: Boolean,
): BangumiBackAction = when {
    hasSelection -> BangumiBackAction.CLEAR_SELECTION
    page == BangumiHubPage.SEARCH -> BangumiBackAction.CLOSE_SEARCH
    page != BangumiHubPage.HOME -> BangumiBackAction.SHOW_HOME
    else -> BangumiBackAction.EXIT_SCREEN
}

fun buildBangumiIndexFilterGroups(
    data: BangumiIndexConditionData,
): List<BangumiIndexFilterGroupUi> {
    val orderGroup = data.order.orEmpty().mapNotNull { option ->
        val keyword = option.field?.takeIf(String::isNotBlank) ?: return@mapNotNull null
        BangumiIndexChoice(
            label = option.name?.takeIf(String::isNotBlank) ?: keyword,
            keyword = keyword,
            sort = option.sort,
        )
    }.takeIf { it.isNotEmpty() }?.let { choices ->
        BangumiIndexFilterGroupUi(
            field = "order",
            label = localizedString(R.string.w12_pgm_sort_label, "排序"),
            choices = choices,
        )
    }
    val filterGroups = data.filter.orEmpty().mapNotNull { group ->
        val field = group.field?.takeIf(String::isNotBlank) ?: return@mapNotNull null
        val choices = group.values.orEmpty().mapNotNull { option ->
            val keyword = option.keyword?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            BangumiIndexChoice(
                label = option.name?.takeIf(String::isNotBlank) ?: keyword,
                keyword = keyword,
            )
        }
        if (choices.isEmpty()) return@mapNotNull null
        BangumiIndexFilterGroupUi(
            field = field,
            label = group.name?.takeIf(String::isNotBlank) ?: field,
            choices = choices,
        )
    }
    return listOfNotNull(orderGroup) + filterGroups
}

fun buildDefaultBangumiIndexParams(
    groups: List<BangumiIndexFilterGroupUi>,
): Map<String, String> = buildMap {
    groups.forEach { group ->
        val choice = group.choices.firstOrNull() ?: return@forEach
        put(group.field, choice.keyword)
        if (group.field == "order") {
            choice.sort?.takeIf(String::isNotBlank)?.let { put("sort", it) }
        }
    }
}

fun updateBangumiIndexParams(
    current: Map<String, String>,
    group: BangumiIndexFilterGroupUi,
    choice: BangumiIndexChoice,
): Map<String, String> = current.toMutableMap().apply {
    put(group.field, choice.keyword)
    if (group.field == "order") {
        choice.sort?.takeIf(String::isNotBlank)?.let { put("sort", it) }
    }
}

fun mergeBangumiTimelineDays(
    bangumiDays: List<TimelineDay>,
    guochuangDays: List<TimelineDay>,
): List<TimelineDay> {
    val daysByKey = linkedMapOf<String, TimelineDay>()
    (bangumiDays + guochuangDays)
        .sortedWith(compareBy<TimelineDay> { it.dateTs }.thenBy { it.date })
        .forEach { day ->
            val key = day.date.ifBlank { day.dateTs.toString() }
            val previous = daysByKey[key]
            if (previous == null) {
                daysByKey[key] = day.copy(
                    episodes = day.episodes.orEmpty().distinctBy { it.episodeId to it.seasonId },
                )
            } else {
                daysByKey[key] = previous.copy(
                    dateTs = listOf(previous.dateTs, day.dateTs).filter { it > 0L }.minOrNull() ?: 0L,
                    dayOfWeek = previous.dayOfWeek.takeIf { it != 0 } ?: day.dayOfWeek,
                    isToday = maxOf(previous.isToday, day.isToday),
                    episodes = (previous.episodes.orEmpty() + day.episodes.orEmpty())
                        .distinctBy { it.episodeId to it.seasonId }
                        .sortedBy { it.pubTs },
                )
            }
        }
    return daysByKey.values.toList()
}

fun resolveBangumiTimelineDayLabel(day: TimelineDay): String {
    val dateLabel = day.date
        .split('-')
        .takeIf { it.size >= 2 }
        ?.let { parts ->
            val month = parts[parts.lastIndex - 1].trimStart('0').ifBlank { "0" }
            val date = parts.last().trimStart('0').ifBlank { "0" }
            "$month-$date"
        }
        ?: day.date.takeLast(5)
    val weekday = if (day.isToday == 1) {
        localizedString(R.string.w12_today, "今天")
    } else {
        day.dayOfWeek
            .takeIf { it in 1..7 }
            ?.let { listOf(localizedString(R.string.w12_weekday_mon, "周一"), localizedString(R.string.w12_weekday_tue, "周二"), localizedString(R.string.w12_weekday_wed, "周三"), localizedString(R.string.w12_weekday_thu, "周四"), localizedString(R.string.w12_weekday_fri, "周五"), localizedString(R.string.w12_weekday_sat, "周六"), localizedString(R.string.w12_weekday_sun, "周日"))[it - 1] }
            .orEmpty()
    }
    return listOf(dateLabel, weekday).filter(String::isNotBlank).joinToString(" ")
}

fun resolveTimelineEpisodeCover(episode: TimelineEpisode, preferEpisodeCover: Boolean): String {
    val candidates = if (preferEpisodeCover) {
        listOf(episode.episodeCover, episode.cover, episode.squareCover)
    } else {
        listOf(episode.cover, episode.squareCover, episode.episodeCover)
    }
    return candidates.firstOrNull(String::isNotBlank).orEmpty()
}

fun resolveTimelineEpisodeUpdateLabel(episode: TimelineEpisode): String {
    return when {
        episode.delay == 1 && episode.delayIndex.isNotBlank() -> episode.delayIndex
        episode.pubIndex.isNotBlank() -> episode.pubIndex
        episode.published == 0 -> localizedString(R.string.w12_pgm_pending_update, "待更新")
        else -> ""
    }
}

fun resolveTimelineEpisodeScheduleLabel(episode: TimelineEpisode): String {
    return when {
        episode.delay == 1 && episode.delayReason.isNotBlank() -> episode.delayReason
        episode.delay == 1 -> localizedString(R.string.w12_pgm_delayed, "延期")
        episode.published == 0 && episode.pubTime.isNotBlank() -> localizedString(R.string.w12_pgm_expected_pub_fmt, "预计 ${episode.pubTime}", episode.pubTime)
        else -> episode.pubTime
    }
}

fun updateBangumiSelection(
    selectedIds: Set<Long>,
    seasonId: Long,
): Set<Long> = when {
    seasonId <= 0L -> selectedIds
    seasonId in selectedIds -> selectedIds - seasonId
    else -> selectedIds + seasonId
}

fun <T, K> mergeBangumiPagedItems(
    existing: List<T>,
    incoming: List<T>,
    reset: Boolean,
    keyOf: (T) -> K,
): List<T> = (if (reset) incoming else existing + incoming).distinctBy(keyOf)
