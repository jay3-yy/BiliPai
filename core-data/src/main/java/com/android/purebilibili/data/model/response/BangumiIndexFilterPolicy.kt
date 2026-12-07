package com.android.purebilibili.data.model.response
import com.android.purebilibili.data.core.R
import com.android.purebilibili.core.util.coreDataLocalizedString

enum class BangumiIndexFilterGroupKey {
    ORDER,
    SEASON_VERSION,
    STYLE,
    PRODUCER,
    SPOKEN_LANGUAGE,
    COPYRIGHT,
    SEASON_MONTH,
    YEAR,
    SEASON_STATUS
}

data class BangumiIndexFilterOption(
    val label: String,
    val order: Int? = null,
    val sortDirection: Int? = null,
    val styleId: Int? = null,
    val producerId: Int? = null,
    val year: String? = null,
    val seasonStatus: String? = null,
    val seasonVersion: Int? = null,
    val spokenLanguageType: Int? = null,
    val copyright: String? = null,
    val seasonMonth: Int? = null
)

data class BangumiIndexFilterGroup(
    val key: BangumiIndexFilterGroupKey,
    val title: String,
    val options: List<BangumiIndexFilterOption>
)

data class BangumiIndexRequestFilter(
    val order: Int,
    val sortDirection: Int,
    val area: Int,
    val isFinish: Int,
    val year: String,
    val releaseDate: String,
    val styleId: Int,
    val producerId: Int,
    val seasonStatus: String,
    val seasonVersion: Int,
    val spokenLanguageType: Int,
    val copyright: String,
    val seasonMonth: Int
)

fun buildBangumiIndexRequestFilter(
    filter: BangumiFilter,
    seasonType: Int
): BangumiIndexRequestFilter {
    return BangumiIndexRequestFilter(
        order = filter.order,
        sortDirection = filter.sortDirection,
        area = filter.area,
        isFinish = filter.isFinish,
        year = filter.toApiYear(seasonType),
        releaseDate = filter.toApiReleaseDate(seasonType),
        styleId = filter.styleId,
        producerId = filter.producerId,
        seasonStatus = filter.seasonStatus,
        seasonVersion = filter.seasonVersion,
        spokenLanguageType = filter.spokenLanguageType,
        copyright = filter.copyright,
        seasonMonth = filter.seasonMonth
    )
}

fun resolveBangumiSearchTypeForSeasonType(seasonType: Int): SearchType {
    return when (seasonType) {
        BangumiType.ANIME.value, BangumiType.GUOCHUANG.value -> SearchType.BANGUMI
        else -> SearchType.MEDIA_FT
    }
}

fun resolveBangumiSearchPlaceholder(seasonType: Int): String {
    return when (resolveBangumiSearchTypeForSeasonType(seasonType)) {
        SearchType.MEDIA_FT -> coreDataLocalizedString(R.string.cd_bgm_srch_ft, "输入关键词搜索影视")
        else -> coreDataLocalizedString(R.string.cd_bgm_srch_anime, "输入关键词搜索番剧")
    }
}

fun resolveBangumiIndexFilterGroups(
    seasonType: Int,
    currentYear: Int
): List<BangumiIndexFilterGroup> {
    val groups = mutableListOf<BangumiIndexFilterGroup>()
    groups += BangumiIndexFilterGroup(
        key = BangumiIndexFilterGroupKey.ORDER,
        title = coreDataLocalizedString(R.string.cd_bgm_sort_comp, "综合排序"),
        options = listOf(
            BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_sort_comp, "综合排序"), order = 3, sortDirection = 0),
            BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_sort_views, "最多播放"), order = 2, sortDirection = 0),
            BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_sort_upd, "最近更新"), order = 0, sortDirection = 0),
            BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_sort_score, "最高评分"), order = 4, sortDirection = 0)
        )
    )

    groups += BangumiIndexFilterGroup(
        key = BangumiIndexFilterGroupKey.STYLE,
        title = coreDataLocalizedString(R.string.cd_bgm_all_styles, "全部风格"),
        options = resolveBangumiStyleOptions(seasonType)
    )

    groups += BangumiIndexFilterGroup(
        key = BangumiIndexFilterGroupKey.SEASON_VERSION,
        title = coreDataLocalizedString(R.string.cd_bgm_all_types, "全部类型"),
        options = SEASON_VERSION_OPTIONS
    )

    groups += BangumiIndexFilterGroup(
        key = BangumiIndexFilterGroupKey.SPOKEN_LANGUAGE,
        title = coreDataLocalizedString(R.string.cd_bgm_all_audio, "全部配音"),
        options = SPOKEN_LANGUAGE_OPTIONS
    )

    groups += BangumiIndexFilterGroup(
        key = BangumiIndexFilterGroupKey.COPYRIGHT,
        title = coreDataLocalizedString(R.string.cd_bgm_all_rights, "全部版权"),
        options = COPYRIGHT_OPTIONS
    )

    if (seasonType == BangumiType.ANIME.value || seasonType == BangumiType.GUOCHUANG.value) {
        groups += BangumiIndexFilterGroup(
            key = BangumiIndexFilterGroupKey.SEASON_MONTH,
            title = coreDataLocalizedString(R.string.cd_bgm_all_seasons, "全部季度"),
            options = SEASON_MONTH_OPTIONS
        )
    }

    if (seasonType == BangumiType.DOCUMENTARY.value) {
        groups += BangumiIndexFilterGroup(
            key = BangumiIndexFilterGroupKey.PRODUCER,
            title = coreDataLocalizedString(R.string.cd_bgm_all_producers, "全部出品"),
            options = DOCUMENTARY_PRODUCER_OPTIONS
        )
    }

    groups += BangumiIndexFilterGroup(
        key = BangumiIndexFilterGroupKey.YEAR,
        title = coreDataLocalizedString(R.string.cd_bgm_all_years, "全部年份"),
        options = resolveBangumiYearOptions(currentYear)
    )

    if (seasonType == BangumiType.MOVIE.value ||
        seasonType == BangumiType.DOCUMENTARY.value ||
        seasonType == BangumiType.TV_SHOW.value ||
        seasonType == BangumiType.VARIETY.value
    ) {
        groups += BangumiIndexFilterGroup(
            key = BangumiIndexFilterGroupKey.SEASON_STATUS,
            title = coreDataLocalizedString(R.string.cd_bgm_pay_type, "付费类型"),
            options = SEASON_STATUS_OPTIONS
        )
    }

    return groups
}

fun applyBangumiIndexFilterOption(
    filter: BangumiFilter,
    option: BangumiIndexFilterOption
): BangumiFilter {
    return filter.copy(
        order = option.order ?: filter.order,
        sortDirection = option.sortDirection ?: filter.sortDirection,
        styleId = option.styleId ?: filter.styleId,
        producerId = option.producerId ?: filter.producerId,
        year = option.year ?: filter.year,
        seasonStatus = option.seasonStatus ?: filter.seasonStatus,
        seasonVersion = option.seasonVersion ?: filter.seasonVersion,
        spokenLanguageType = option.spokenLanguageType ?: filter.spokenLanguageType,
        copyright = option.copyright ?: filter.copyright,
        seasonMonth = option.seasonMonth ?: filter.seasonMonth
    )
}

fun resolveBangumiIndexSelectedOption(
    filter: BangumiFilter,
    group: BangumiIndexFilterGroup
): BangumiIndexFilterOption {
    return group.options.firstOrNull { option ->
        when (group.key) {
            BangumiIndexFilterGroupKey.ORDER -> option.order == filter.order &&
                option.sortDirection == filter.sortDirection
            BangumiIndexFilterGroupKey.STYLE -> option.styleId == filter.styleId
            BangumiIndexFilterGroupKey.PRODUCER -> option.producerId == filter.producerId
            BangumiIndexFilterGroupKey.YEAR -> option.year == filter.year
            BangumiIndexFilterGroupKey.SEASON_STATUS -> option.seasonStatus == filter.seasonStatus
            BangumiIndexFilterGroupKey.SEASON_VERSION -> option.seasonVersion == filter.seasonVersion
            BangumiIndexFilterGroupKey.SPOKEN_LANGUAGE -> option.spokenLanguageType == filter.spokenLanguageType
            BangumiIndexFilterGroupKey.COPYRIGHT -> option.copyright == filter.copyright
            BangumiIndexFilterGroupKey.SEASON_MONTH -> option.seasonMonth == filter.seasonMonth
        }
    } ?: group.options.first()
}

fun resolveBangumiIndexFilterKey(
    seasonType: Int,
    filter: BangumiFilter
): String {
    return listOf(
        seasonType,
        filter.area,
        filter.styleId,
        filter.producerId,
        filter.year,
        filter.seasonStatus,
        filter.order,
        filter.sortDirection,
        filter.seasonVersion,
        filter.spokenLanguageType,
        filter.copyright,
        filter.seasonMonth
    ).joinToString("|")
}

private fun resolveBangumiStyleOptions(seasonType: Int): List<BangumiIndexFilterOption> {
    return when (seasonType) {
        BangumiType.DOCUMENTARY.value -> DOCUMENTARY_STYLE_OPTIONS
        else -> listOf(BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_all_styles, "全部风格"), styleId = -1))
    }
}

private fun resolveBangumiYearOptions(currentYear: Int): List<BangumiIndexFilterOption> {
    val safeCurrentYear = currentYear.coerceAtLeast(1980)
    val recentYears = (safeCurrentYear downTo 2016).map { year ->
        BangumiIndexFilterOption(
            label = year.toString(),
            year = "[$year,${year + 1})"
        )
    }
    return listOf(BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_all_years, "全部年份"), year = "-1")) +
        recentYears +
        listOf(
            BangumiIndexFilterOption(label = "2015-2010", year = "[2010,2016)"),
            BangumiIndexFilterOption(label = "2009-2005", year = "[2005,2010)"),
            BangumiIndexFilterOption(label = "2004-2000", year = "[2000,2005)"),
            BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_era_90s, "90年代"), year = "[1990,2000)"),
            BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_era_80s, "80年代"), year = "[1980,1990)"),
            BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_era_earlier, "更早"), year = "[,1980)")
        )
}

private val DOCUMENTARY_STYLE_OPTIONS
    get() = listOf(
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_all_styles, "全部风格"), styleId = -1),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_history, "历史"), styleId = 25),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_food, "美食"), styleId = 39),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_humanities, "人文"), styleId = 19),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_tech, "科技"), styleId = 27),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_adventure, "探险"), styleId = 29),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_space, "宇宙"), styleId = 1201),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_pets, "萌宠"), styleId = 1202),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_society, "社会"), styleId = 1203),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_animals, "动物"), styleId = 989),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_nature, "自然"), styleId = 34),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_medical, "医疗"), styleId = 1204),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_military, "军事"), styleId = 988),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_disaster, "灾难"), styleId = 1205),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_tag_travel, "旅行"), styleId = 31)
)

private val DOCUMENTARY_PRODUCER_OPTIONS
    get() = listOf(
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_all_producers, "全部出品"), producerId = -1),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_prod_cctv, "央视"), producerId = 4),
    BangumiIndexFilterOption(label = "BBC", producerId = 1),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_prod_discovery, "探索频道"), producerId = 7),
    BangumiIndexFilterOption(label = "NHK", producerId = 2),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_prod_history, "历史频道"), producerId = 6),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_prod_satellite, "卫视"), producerId = 8),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_prod_original, "自制"), producerId = 9),
    BangumiIndexFilterOption(label = "ITV", producerId = 5),
    BangumiIndexFilterOption(label = "SKY", producerId = 3),
    BangumiIndexFilterOption(label = "ZDF", producerId = 10),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_prod_partner, "合作机构"), producerId = 11),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_prod_cn_other, "国内其他"), producerId = 12),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_prod_intl_other, "国外其他"), producerId = 13)
)

private val SEASON_STATUS_OPTIONS
    get() = listOf(
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_all, "全部"), seasonStatus = "-1"),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_free, "免费"), seasonStatus = "1"),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_paid, "付费"), seasonStatus = "2,6"),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_vip_member, "大会员"), seasonStatus = "4,6")
)

private val SEASON_VERSION_OPTIONS
    get() = listOf(
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_all_types, "全部类型"), seasonVersion = -1),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_ver_feature, "正片"), seasonVersion = 1),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_ver_movie, "电影"), seasonVersion = 2),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_other, "其他"), seasonVersion = 3)
)

private val SPOKEN_LANGUAGE_OPTIONS
    get() = listOf(
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_all_audio, "全部配音"), spokenLanguageType = -1),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_lang_orig, "原声"), spokenLanguageType = 1),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_lang_zh, "中文配音"), spokenLanguageType = 2)
)

private val COPYRIGHT_OPTIONS
    get() = listOf(
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_all_rights, "全部版权"), copyright = "-1"),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_exclusive, "独家"), copyright = "3"),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_other, "其他"), copyright = "1,2,4")
)

private val SEASON_MONTH_OPTIONS
    get() = listOf(
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_bgm_all_seasons, "全部季度"), seasonMonth = -1),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_month_jan, "一月"), seasonMonth = 1),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_month_apr, "四月"), seasonMonth = 4),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_month_jul, "七月"), seasonMonth = 7),
    BangumiIndexFilterOption(label = coreDataLocalizedString(R.string.cd_month_oct, "十月"), seasonMonth = 10)
)
