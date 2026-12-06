package com.android.purebilibili.feature.space

import com.android.purebilibili.data.model.response.*
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class SpaceMainTab {
    HOME,
    DYNAMIC,
    CONTRIBUTION,
    FAVORITE,
    BANGUMI,
    COLLECTIONS,
    CHEESE,
    SHOP
}

@androidx.compose.runtime.Immutable
data class SpaceMainTabItem(
    val tab: SpaceMainTab,
    val title: String
)

@androidx.compose.runtime.Immutable
data class SpaceContributionTab(
    val id: String,
    val title: String,
    val subTab: SpaceSubTab,
    val param: String,
    val seasonId: Long = 0,
    val seriesId: Long = 0,
    val filters: List<SpaceOpusFilter> = emptyList(),
)

@androidx.compose.runtime.Immutable
data class SpaceTabContentState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val hasLoaded: Boolean = false
)

@androidx.compose.runtime.Immutable
data class SpaceTabShellState(
    val selectedTab: SpaceMainTab,
    val tabStates: Map<SpaceMainTab, SpaceTabContentState>
) {
    fun withUpdatedTab(tab: SpaceMainTab, transform: (SpaceTabContentState) -> SpaceTabContentState): SpaceTabShellState {
        val current = tabStates[tab] ?: SpaceTabContentState()
        return copy(
            tabStates = tabStates + (tab to transform(current))
        )
    }

    fun withSelectedTab(tab: SpaceMainTab): SpaceTabShellState {
        return if (tab == selectedTab) this else copy(selectedTab = tab)
    }
}

@androidx.compose.runtime.Immutable
data class SpaceHeaderState(
    val userInfo: SpaceUserInfo?,
    val relationStat: RelationStatData?,
    val upStat: UpStatData?,
    val topVideo: SpaceTopArcData?,
    val notice: String,
    val createdFavorites: List<FavFolder>,
    val collectedFavorites: List<FavFolder>
)

fun buildDefaultSpaceMainTabs(): List<SpaceMainTabItem> {
    return listOf(
        SpaceMainTabItem(SpaceMainTab.HOME, localizedString(R.string.w14_tab_home, "主页")),
        SpaceMainTabItem(SpaceMainTab.DYNAMIC, localizedString(R.string.w14_msg_type_dynamic, "动态")),
        SpaceMainTabItem(SpaceMainTab.CONTRIBUTION, localizedString(R.string.w14_tab_contribution, "投稿")),
    )
}

internal fun resolveSpacePrimaryTab(selectedTab: SpaceMainTab): SpaceMainTab {
    return when (selectedTab) {
        SpaceMainTab.FAVORITE,
        SpaceMainTab.BANGUMI,
        SpaceMainTab.COLLECTIONS -> SpaceMainTab.CONTRIBUTION
        else -> selectedTab
    }
}

internal fun shouldShowSpaceSecondarySwitch(selectedTab: SpaceMainTab): Boolean {
    return selectedTab == SpaceMainTab.CONTRIBUTION ||
        selectedTab == SpaceMainTab.FAVORITE ||
        selectedTab == SpaceMainTab.BANGUMI ||
        selectedTab == SpaceMainTab.COLLECTIONS
}

data class SpaceSecondarySwitchItem(
    val id: String,
    val title: String,
    val targetTab: SpaceMainTab,
    val contributionTabId: String? = null,
)

internal const val SPACE_SECONDARY_COLLECTIONS_ID = "library_collections"
internal const val SPACE_SECONDARY_FAVORITE_ID = "library_favorite"
internal const val SPACE_SECONDARY_BANGUMI_ID = "library_bangumi"
internal const val SPACE_SECONDARY_CHEESE_ID = "library_cheese"

internal fun resolveSpaceSecondarySwitchItems(
    contributionTabs: List<SpaceContributionTab>,
    hasCheese: Boolean = false,
    cheeseTitle: String = "课堂",
): List<SpaceSecondarySwitchItem> {
    val items = contributionTabs.map { tab ->
        SpaceSecondarySwitchItem(
            id = tab.id,
            title = tab.title,
            targetTab = SpaceMainTab.CONTRIBUTION,
            contributionTabId = tab.id,
        )
    }.toMutableList()
    if (items.none { it.targetTab == SpaceMainTab.COLLECTIONS }) {
        items += SpaceSecondarySwitchItem(
            id = SPACE_SECONDARY_COLLECTIONS_ID,
            title = localizedString(R.string.w14_tab_collection, "合集"),
            targetTab = SpaceMainTab.COLLECTIONS,
        )
    }
    items += SpaceSecondarySwitchItem(
        id = SPACE_SECONDARY_FAVORITE_ID,
        title = localizedString(R.string.w14_tab_favorites, "收藏"),
        targetTab = SpaceMainTab.FAVORITE,
    )
    items += SpaceSecondarySwitchItem(
        id = SPACE_SECONDARY_BANGUMI_ID,
        title = localizedString(R.string.w14_tab_follow_anime, "追番"),
        targetTab = SpaceMainTab.BANGUMI,
    )
    if (hasCheese) {
        items += SpaceSecondarySwitchItem(
            id = SPACE_SECONDARY_CHEESE_ID,
            title = cheeseTitle.ifBlank { localizedString(R.string.w14_tab_classroom, "课堂") },
            targetTab = SpaceMainTab.CHEESE,
        )
    }
    return items
}

internal fun resolveSelectedSpaceSecondarySwitchId(
    selectedTab: SpaceMainTab,
    selectedContributionTabId: String,
): String {
    return when (selectedTab) {
        SpaceMainTab.FAVORITE -> SPACE_SECONDARY_FAVORITE_ID
        SpaceMainTab.BANGUMI -> SPACE_SECONDARY_BANGUMI_ID
        SpaceMainTab.COLLECTIONS -> SPACE_SECONDARY_COLLECTIONS_ID
        SpaceMainTab.CHEESE -> SPACE_SECONDARY_CHEESE_ID
        else -> selectedContributionTabId
    }
}

/**
 * PiliPlus 一级栏保留 主页 / 动态 / 投稿，以及课堂 (若存在)。
 * 收藏、追番、合集进入投稿下的二级开关。
 */
internal fun resolveSpaceDisplayedMainTabs(
    tabs: List<SpaceMainTabItem>,
    selectedTab: SpaceMainTab,
    hasCheese: Boolean = false,
    cheeseTitle: String = "课堂",
): List<SpaceMainTabItem> {
    val defaults = buildDefaultSpaceMainTabs()
    val base = if (tabs.isEmpty()) defaults else {
        defaults.map { default ->
            tabs.firstOrNull { it.tab == default.tab } ?: default
        }
    }
    val result = base.toMutableList()
    val cheeseTab = tabs.firstOrNull { it.tab == SpaceMainTab.CHEESE }
    if (cheeseTab != null) {
        result.add(cheeseTab)
    } else if (hasCheese || selectedTab == SpaceMainTab.CHEESE) {
        result.add(SpaceMainTabItem(SpaceMainTab.CHEESE, cheeseTitle.ifBlank { localizedString(R.string.w14_tab_classroom, "课堂") }))
    }
    tabs.firstOrNull { it.tab == SpaceMainTab.SHOP }?.let { result.add(it) }
    return result
}

fun buildDefaultSpaceContributionTabs(): List<SpaceContributionTab> {
    return listOf(
        SpaceContributionTab(
            id = createSpaceContributionTabId(param = "video"),
            title = localizedString(R.string.w14_msg_type_video, "视频"),
            subTab = SpaceSubTab.VIDEO,
            param = "video"
        ),
        SpaceContributionTab(
            id = createSpaceContributionTabId(param = "article"),
            title = localizedString(R.string.w14_spc_article_opus, "图文"),
            subTab = SpaceSubTab.ARTICLE,
            param = "article"
        ),
        SpaceContributionTab(
            id = createSpaceContributionTabId(param = "audio"),
            title = localizedString(R.string.w14_tab_audio, "音频"),
            subTab = SpaceSubTab.AUDIO,
            param = "audio"
        )
    )
}

fun buildInitialTabShellState(selectedTab: SpaceMainTab = SpaceMainTab.HOME): SpaceTabShellState {
    val tabs = SpaceMainTab.values()
    return SpaceTabShellState(
        selectedTab = selectedTab,
        tabStates = tabs.associateWith { SpaceTabContentState() }
    )
}

fun tabIndexToMainTab(index: Int): SpaceMainTab {
    return when (index) {
        0 -> SpaceMainTab.HOME
        1 -> SpaceMainTab.DYNAMIC
        2 -> SpaceMainTab.CONTRIBUTION
        3 -> SpaceMainTab.FAVORITE
        4 -> SpaceMainTab.BANGUMI
        5 -> SpaceMainTab.COLLECTIONS
        6 -> SpaceMainTab.CHEESE
        7 -> SpaceMainTab.SHOP
        else -> SpaceMainTab.HOME
    }
}

fun mainTabToTabIndex(tab: SpaceMainTab): Int {
    return when (tab) {
        SpaceMainTab.HOME -> 0
        SpaceMainTab.DYNAMIC -> 1
        SpaceMainTab.CONTRIBUTION -> 2
        SpaceMainTab.FAVORITE -> 3
        SpaceMainTab.BANGUMI -> 4
        SpaceMainTab.COLLECTIONS -> 5
        SpaceMainTab.CHEESE -> 6
        SpaceMainTab.SHOP -> 7
    }
}

fun buildHeaderState(
    userInfo: SpaceUserInfo?,
    relationStat: RelationStatData?,
    upStat: UpStatData?,
    topVideo: SpaceTopArcData?,
    notice: String,
    createdFavorites: List<FavFolder>,
    collectedFavorites: List<FavFolder>
): SpaceHeaderState {
    return SpaceHeaderState(
        userInfo = userInfo,
        relationStat = relationStat,
        upStat = upStat,
        topVideo = topVideo,
        notice = notice,
        createdFavorites = createdFavorites,
        collectedFavorites = collectedFavorites
    )
}

internal fun resolveSpaceMainTabs(tab2: List<SpaceAggregateTab>): List<SpaceMainTabItem> {
    val defaults = buildDefaultSpaceMainTabs()
    if (tab2.isEmpty()) return defaults

    val resolved = tab2.mapNotNull { item ->
        when (item.param.lowercase()) {
            "home" -> SpaceMainTabItem(SpaceMainTab.HOME, item.title.ifBlank { localizedString(R.string.w14_tab_home, "主页") })
            "dynamic" -> SpaceMainTabItem(SpaceMainTab.DYNAMIC, item.title.ifBlank { localizedString(R.string.w14_msg_type_dynamic, "动态") })
            "contribute" -> SpaceMainTabItem(SpaceMainTab.CONTRIBUTION, item.title.ifBlank { localizedString(R.string.w14_tab_contribution, "投稿") })
            "favorite" -> SpaceMainTabItem(SpaceMainTab.FAVORITE, item.title.ifBlank { localizedString(R.string.w14_tab_favorites, "收藏") })
            "bangumi" -> SpaceMainTabItem(SpaceMainTab.BANGUMI, item.title.ifBlank { localizedString(R.string.w14_tab_follow_anime, "追番") })
            "channel", "collection", "collections", "series" ->
                SpaceMainTabItem(SpaceMainTab.COLLECTIONS, item.title.ifBlank { localizedString(R.string.w14_tab_collection, "合集") })
            "shop" -> SpaceMainTabItem(SpaceMainTab.SHOP, item.title.ifBlank { localizedString(R.string.w14_tab_shop, "小店") })
            "cheese" -> SpaceMainTabItem(SpaceMainTab.CHEESE, item.title.ifBlank { "课堂" })
            else -> null
        }
    }.distinctBy { it.tab }

    if (resolved.isEmpty()) return defaults

    val result = defaults.map { default ->
        resolved.firstOrNull { it.tab == default.tab } ?: default
    }.toMutableList()

    resolved.firstOrNull { it.tab == SpaceMainTab.CHEESE }?.let {
        result.add(it)
    }
    resolved.firstOrNull { it.tab == SpaceMainTab.SHOP }?.let { result.add(it) }

    return result
}

internal fun resolveSpaceContributionTabs(tab2: List<SpaceAggregateTab>): List<SpaceContributionTab> {
    val contributeTab = tab2.firstOrNull { it.param.equals("contribute", ignoreCase = true) }
    val resolved = contributeTab
        ?.items
        ?.mapNotNull { item ->
            val mappedSubTab = resolveSpaceContributionSubTab(item.param)
            mappedSubTab?.let {
                SpaceContributionTab(
                    id = createSpaceContributionTabId(
                        param = item.param,
                        seasonId = item.seasonId,
                        seriesId = item.seriesId
                    ),
                    title = item.title.ifBlank { resolveSpaceContributionTitleFallback(it) },
                    subTab = it,
                    param = item.param,
                    seasonId = item.seasonId,
                    seriesId = item.seriesId,
                    filters = item.filter,
                )
            }
        }
        .orEmpty()
        .distinctBy { it.id }

    return resolved.ifEmpty { buildDefaultSpaceContributionTabs() }
}

internal fun resolveSelectedContributionTab(
    tabs: List<SpaceContributionTab>,
    selectedTabId: String,
    selectedSubTab: SpaceSubTab
): SpaceContributionTab {
    return tabs.firstOrNull { it.id == selectedTabId }
        ?: tabs.firstOrNull { it.subTab == selectedSubTab }
        ?: tabs.firstOrNull()
        ?: buildDefaultSpaceContributionTabs().first()
}

internal fun mergeSpaceContributionTabsWithCollections(
    baseTabs: List<SpaceContributionTab>,
    seasons: List<SeasonItem>,
    series: List<SeriesItem>
): List<SpaceContributionTab> {
    val merged = mutableListOf<SpaceContributionTab>()
    val seenIds = HashSet<String>()

    fun add(tab: SpaceContributionTab) {
        if (seenIds.add(tab.id)) merged += tab
    }

    baseTabs.firstOrNull { it.subTab == SpaceSubTab.VIDEO }?.let(::add)
    baseTabs.filter { it.subTab == SpaceSubTab.ARTICLE || it.subTab == SpaceSubTab.OPUS }.forEach(::add)

    seasons.forEach { season ->
        val seasonId = season.meta.season_id
        if (seasonId > 0L && season.meta.name.isNotBlank()) {
            add(
                SpaceContributionTab(
                    id = createSpaceContributionTabId(param = "season_video", seasonId = seasonId),
                    title = season.meta.name,
                    subTab = SpaceSubTab.SEASON_VIDEO,
                    param = "season_video",
                    seasonId = seasonId
                )
            )
        }
    }

    series.forEach { seriesItem ->
        val seriesId = seriesItem.meta.series_id
        if (seriesId > 0L && seriesItem.meta.name.isNotBlank()) {
            add(
                SpaceContributionTab(
                    id = createSpaceContributionTabId(param = "series", seriesId = seriesId),
                    title = seriesItem.meta.name,
                    subTab = SpaceSubTab.SERIES,
                    param = "series",
                    seriesId = seriesId
                )
            )
        }
    }

    baseTabs.firstOrNull { it.subTab == SpaceSubTab.AUDIO }?.let(::add)
    baseTabs
        .filterNot {
            it.subTab in setOf(
                SpaceSubTab.VIDEO,
                SpaceSubTab.ARTICLE,
                SpaceSubTab.OPUS,
                SpaceSubTab.SEASON_VIDEO,
                SpaceSubTab.SERIES,
                SpaceSubTab.AUDIO
            )
        }
        .forEach(::add)

    return if (merged.isNotEmpty()) merged else baseTabs
}

internal fun resolveDisplayedSpaceContributionTabs(
    tabs: List<SpaceContributionTab>,
    totalAudios: Int
): List<SpaceContributionTab> {
    return tabs.filterNot { it.subTab == SpaceSubTab.AUDIO && totalAudios <= 0 }
}

internal fun ensureSpaceContributionTabsForAvailableContent(
    tabs: List<SpaceContributionTab>,
    hasArticles: Boolean,
    hasVideos: Boolean = false,
): List<SpaceContributionTab> {
    val result = tabs.toMutableList()
    val defaults = buildDefaultSpaceContributionTabs()

    fun addDefaultIfMissing(
        shouldAdd: Boolean,
        matches: (SpaceContributionTab) -> Boolean
    ) {
        if (!shouldAdd || result.any(matches)) return
        defaults.firstOrNull(matches)?.let { result += it }
    }

    if (hasVideos && result.none { it.subTab == SpaceSubTab.VIDEO }) {
        result.add(0, defaults.first { it.subTab == SpaceSubTab.VIDEO })
    }
    addDefaultIfMissing(hasArticles) {
        it.subTab == SpaceSubTab.ARTICLE || it.subTab == SpaceSubTab.OPUS
    }

    return result.distinctBy { it.id }
}

internal fun createSpaceContributionTabId(
    param: String,
    seasonId: Long = 0,
    seriesId: Long = 0
): String {
    return buildString {
        append(param.ifBlank { "video" })
        if (seasonId > 0L) {
            append(":season:")
            append(seasonId)
        }
        if (seriesId > 0L) {
            append(":series:")
            append(seriesId)
        }
    }
}

private fun resolveSpaceContributionSubTab(param: String): SpaceSubTab? {
    return when (param) {
        "video" -> SpaceSubTab.VIDEO
        "charging_video" -> SpaceSubTab.CHARGING_VIDEO
        "article" -> SpaceSubTab.ARTICLE
        "opus" -> SpaceSubTab.OPUS
        "audio" -> SpaceSubTab.AUDIO
        "season_video" -> SpaceSubTab.SEASON_VIDEO
        "series" -> SpaceSubTab.SERIES
        "ugcSeason" -> SpaceSubTab.UGC_SEASON
        "comic" -> SpaceSubTab.COMIC
        else -> null
    }
}

private fun resolveSpaceContributionTitleFallback(subTab: SpaceSubTab): String {
    return when (subTab) {
        SpaceSubTab.VIDEO -> localizedString(R.string.w14_msg_type_video, "视频")
        SpaceSubTab.CHARGING_VIDEO -> localizedString(R.string.w14_charging_exclusive, "充电专属")
        SpaceSubTab.ARTICLE -> localizedString(R.string.w14_spc_article_opus, "图文")
        SpaceSubTab.OPUS -> localizedString(R.string.w14_spc_article_opus, "图文")
        SpaceSubTab.AUDIO -> localizedString(R.string.w14_tab_audio, "音频")
        SpaceSubTab.SEASON_VIDEO -> localizedString(R.string.w14_tab_collection, "合集")
        SpaceSubTab.SERIES -> localizedString(R.string.w14_tab_series, "系列")
        SpaceSubTab.UGC_SEASON -> localizedString(R.string.w14_tab_collections_series, "合集和系列")
        SpaceSubTab.COMIC -> localizedString(R.string.w14_tab_comic, "漫画")
    }
}

internal fun shouldEnableSpaceTopPhotoPreview(topPhotoUrl: String): Boolean {
    return normalizeSpaceTopPhotoUrl(topPhotoUrl).isNotBlank()
}

internal fun resolveSpaceTopPhoto(
    topPhoto: String,
    cardLargePhoto: String,
    cardSmallPhoto: String
): String {
    return sequenceOf(topPhoto, cardLargePhoto, cardSmallPhoto)
        .map { normalizeSpaceTopPhotoUrl(it) }
        .firstOrNull { it.isNotEmpty() }
        .orEmpty()
}

internal fun normalizeSpaceTopPhotoUrl(url: String): String {
    val candidate = url.trim()
    if (candidate.isEmpty()) return ""
    val lower = candidate.lowercase()
    if (
        lower == "null" ||
        lower == "nil" ||
        lower == "none" ||
        lower == "undefined" ||
        lower == "[]" ||
        lower == "{}" ||
        lower == "n/a" ||
        lower == "about:blank"
    ) {
        return ""
    }
    return when {
        candidate.startsWith("//") -> "https:$candidate"
        candidate.startsWith("http://", ignoreCase = true) -> {
            "https://${candidate.substring(startIndex = "http://".length)}"
        }
        else -> candidate
    }
}

internal fun resolveSpaceFavoriteFoldersForDisplay(folders: List<FavFolder>): List<FavFolder> {
    if (folders.isEmpty()) return emptyList()
    val seenIds = HashSet<Long>()
    return folders.filter { folder ->
        val valid = folder.id > 0L &&
            folder.title.isNotBlank() &&
            folder.media_count > 0
        valid && seenIds.add(folder.id)
    }
}

internal fun resolveSpaceCollectionTabCount(
    seasonCount: Int,
    seriesCount: Int,
    createdFavoriteCount: Int,
    collectedFavoriteCount: Int
): Int {
    return seasonCount.coerceAtLeast(0) +
        seriesCount.coerceAtLeast(0) +
        createdFavoriteCount.coerceAtLeast(0) +
        collectedFavoriteCount.coerceAtLeast(0)
}
