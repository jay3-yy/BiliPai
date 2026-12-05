package com.android.purebilibili.feature.dynamic

import com.android.purebilibili.core.util.PinyinUtils
import com.android.purebilibili.feature.search.SearchSuggestionKind
import com.android.purebilibili.feature.search.SearchSuggestionUiModel

/** 动态页关注 UP 搜索链路专用诊断 tag；只记录布尔/长度/计数，不记录关键词原文。 */
internal const val DYNAMIC_SEARCH_DIAG_TAG = "DynamicSearchDiag"

/**
 * 底栏提交的关键词 → 作者搜索面板预填词。只做 trim，空词代表普通作者搜索。
 * 抽成纯函数以便单测覆盖预填策略，并被动态页收集点实际调用。
 */
internal fun resolveDynamicAuthorSearchPrefill(rawQuery: String): String = rawQuery.trim()

/**
 * 关注 UP 过滤：支持中文原文、全拼与拼音首字母，大小写不敏感。
 * 排序保持「精确 > 前缀 > 其它」的既有体验。
 */
internal fun searchDynamicAuthors(users: List<SidebarUser>, query: String): List<SidebarUser> {
    val keyword = query.trim()
    return users.asSequence()
        .filter { it.uid > 0L && it.name.isNotBlank() }
        .distinctBy { it.uid }
        .filter { keyword.isEmpty() || PinyinUtils.matches(it.name, keyword) }
        .sortedBy {
            when {
                keyword.isEmpty() -> 0
                it.name.equals(keyword, ignoreCase = true) -> 0
                it.name.startsWith(keyword, ignoreCase = true) -> 1
                else -> 2
            }
        }
        .toList()
}

/**
 * 关注 UP → 底栏联想模型。头像走 [SearchSuggestionUiModel.avatarUrl] 圆形渲染，
 * uid 走 [SearchSuggestionUiModel.uid] 直达页内筛选，不需要二次输入。
 */
internal fun SidebarUser.toSearchSuggestionUiModel(): SearchSuggestionUiModel =
    SearchSuggestionUiModel(
        keyword = name,
        richText = name,
        avatarUrl = face.takeIf { it.isNotBlank() },
        uid = uid.takeIf { it > 0L },
        kind = SearchSuggestionKind.FOLLOWED_UP,
    )
