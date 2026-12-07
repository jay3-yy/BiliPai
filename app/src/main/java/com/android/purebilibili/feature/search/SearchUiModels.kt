package com.android.purebilibili.feature.search

import androidx.compose.runtime.Immutable
import com.android.purebilibili.core.database.entity.SearchHistory
import com.android.purebilibili.data.model.response.HotItem
import com.android.purebilibili.data.model.response.SearchSuggestBadge
import com.android.purebilibili.data.model.response.SearchSuggestItem
import com.android.purebilibili.data.model.response.SearchSuggestItemType
import com.android.purebilibili.data.model.response.SearchSuggestPreIcon
import com.android.purebilibili.data.model.response.SearchSuggestTag

@Immutable
data class SearchKeywordUiModel(
    val keyword: String,
    val title: String = keyword,
    val subtitle: String? = null,
    val iconUrl: String? = null,
    val showLiveBadge: Boolean = false
)

/** 联想条目来源：关键词、历史词、UP 主直达、番剧影视直达或动态页关注 UP。 */
enum class SearchSuggestionKind {
    KEYWORD,
    FOLLOWED_UP,
    UP_DIRECT,
    PGC_DIRECT,
}

internal fun shouldLoadSearchAutocompleteSuggestions(
    query: String,
    autocompleteEnabled: Boolean,
): Boolean = autocompleteEnabled && query.isNotBlank()

@Immutable
data class SearchSuggestionUiModel(
    val keyword: String,
    val richText: String = keyword,
    val avatarUrl: String? = null,
    val uid: Long? = null,
    val kind: SearchSuggestionKind = SearchSuggestionKind.KEYWORD,
    val isHistory: Boolean = false,
    val showFillBackArrow: Boolean = false,
    val subtitle: String? = null,
    val badges: List<SearchSuggestBadge> = emptyList(),
    val seasonId: Long? = null,
    val roomId: Long? = null,
    val isLive: Boolean = false,
    val rating: Double? = null,
    val level: Int? = null,
    val isSeniorMember: Boolean = false,
    val officialVerifyType: Int = -1,
)

internal fun SearchSuggestItem.toSearchSuggestionUiModel(): SearchSuggestionUiModel {
    return when (type) {
        SearchSuggestItemType.UP -> {
            val stats = buildList {
                if (fans > 0) add("${formatCompactCount(fans)}粉丝")
                if (archives > 0) add("${archives}稿件")
                if (isEmpty() && rcmdReason.isNotBlank()) add(rcmdReason)
            }.joinToString(" · ").takeIf { it.isNotBlank() }
            SearchSuggestionUiModel(
                keyword = keyword.ifBlank { richTitle.stripSearchMarkup() },
                richText = richTitle.ifBlank { keyword },
                avatarUrl = cover.takeIf { it.isNotBlank() },
                uid = mid.takeIf { it > 0L },
                kind = SearchSuggestionKind.UP_DIRECT,
                showFillBackArrow = false,
                subtitle = stats,
                badges = badges,
                roomId = roomId.takeIf { it > 0L },
                isLive = showLiveIcon,
                level = level.takeIf { it > 0 },
                isSeniorMember = isSeniorMember,
                officialVerifyType = officialVerifyType,
            )
        }
        SearchSuggestItemType.PGC -> {
            val meta = buildList {
                seasonTypeName.takeIf { it.isNotBlank() }?.let(::add)
                area.takeIf { it.isNotBlank() }?.let(::add)
                styles.takeIf { it.isNotBlank() }?.let(::add)
                label.takeIf { it.isNotBlank() }?.let(::add)
            }.distinct().joinToString(" · ").takeIf { it.isNotBlank() }
            SearchSuggestionUiModel(
                keyword = keyword.ifBlank { richTitle.stripSearchMarkup() },
                richText = richTitle.ifBlank { keyword },
                avatarUrl = cover.takeIf { it.isNotBlank() },
                kind = SearchSuggestionKind.PGC_DIRECT,
                showFillBackArrow = false,
                subtitle = meta,
                badges = badges,
                seasonId = seasonId.takeIf { it > 0L },
                rating = rating.takeIf { it > 0.0 },
            )
        }
        SearchSuggestItemType.KEYWORD -> SearchSuggestionUiModel(
            keyword = keyword.ifBlank { richTitle.stripSearchMarkup() },
            richText = richTitle.ifBlank { keyword },
            kind = SearchSuggestionKind.KEYWORD,
            isHistory = preIcon == SearchSuggestPreIcon.CLOCK,
            showFillBackArrow = showFillBackArrow || true,
            subtitle = rcmdReason.takeIf { it.isNotBlank() },
            badges = badges,
        )
    }
}

/** 将命中的本地搜索历史融入远端联想（保留 UP/番剧直达卡置顶，同词升级为时钟图标）。 */
internal fun mergeLocalHistoryWithSuggestions(
    query: String,
    history: List<SearchHistory>,
    remote: List<SearchSuggestionUiModel>,
    maxItems: Int = 15,
): List<SearchSuggestionUiModel> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return remote.take(maxItems)

    val matchedHistoryKeys = history
        .asSequence()
        .map { it.keyword.trim() }
        .filter { it.isNotEmpty() && it.contains(trimmed, ignoreCase = true) }
        .distinctBy { it.lowercase() }
        .take(3)
        .toList()
    val historyLowerSet = matchedHistoryKeys.mapTo(hashSetOf()) { it.lowercase() }

    val directCards = remote.filter {
        it.kind == SearchSuggestionKind.UP_DIRECT || it.kind == SearchSuggestionKind.PGC_DIRECT
    }
    val remoteKeywords = remote.filter {
        it.kind == SearchSuggestionKind.KEYWORD || it.kind == SearchSuggestionKind.FOLLOWED_UP
    }.map { item ->
        if (item.kind == SearchSuggestionKind.KEYWORD && item.keyword.trim().lowercase() in historyLowerSet) {
            item.copy(isHistory = true)
        } else {
            item
        }
    }

    val existingLower = remoteKeywords
        .filter { it.kind == SearchSuggestionKind.KEYWORD }
        .mapTo(hashSetOf()) { it.keyword.trim().lowercase() }

    val localOnlyHistory = matchedHistoryKeys
        .filter { it.lowercase() !in existingLower }
        .map { kw ->
            SearchSuggestionUiModel(
                keyword = kw,
                richText = kw,
                kind = SearchSuggestionKind.KEYWORD,
                isHistory = true,
                showFillBackArrow = true,
            )
        }

    return (directCards + localOnlyHistory + remoteKeywords)
        .distinctBy { "${it.kind}:${it.uid ?: 0L}:${it.seasonId ?: 0L}:${it.keyword.trim().lowercase()}" }
        .take(maxItems)
}

private fun formatCompactCount(count: Int): String = when {
    count >= 100_000_000 -> String.format("%.1f亿", count / 100_000_000.0)
    count >= 10_000 -> String.format("%.1f万", count / 10_000.0)
    else -> count.toString()
}

internal fun HotItem.toSearchKeywordUiModel(): SearchKeywordUiModel {
    return SearchKeywordUiModel(
        keyword = keyword.ifBlank { show_name },
        title = show_name.ifBlank { keyword },
        subtitle = recommend_reason.replaceFirst('·', ' ').ifBlank { null },
        iconUrl = icon
            .trim()
            .takeIf { it.isNotBlank() }
            ?.let { raw ->
                when {
                    raw.startsWith("//") -> "https:$raw"
                    raw.startsWith("http://") -> raw.replace("http://", "https://")
                    else -> raw
                }
            },
        showLiveBadge = show_live_icon
    )
}

internal fun SearchSuggestTag.toSearchSuggestionUiModel(): SearchSuggestionUiModel {
    val resolvedKeyword = term.ifBlank {
        value.ifBlank { name.stripSearchMarkup() }
    }
    return SearchSuggestionUiModel(
        keyword = resolvedKeyword,
        richText = name.ifBlank { resolvedKeyword }
    )
}

private val SEARCH_UI_HTML_TAG_REGEX = Regex("<.*?>")

internal fun String.stripSearchMarkup(): String {
    return replace(SEARCH_UI_HTML_TAG_REGEX, "")
        .replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .trim()
}
