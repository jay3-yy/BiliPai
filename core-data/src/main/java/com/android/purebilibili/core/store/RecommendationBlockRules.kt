package com.android.purebilibili.core.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey

/** 只供首页推荐使用。两个字段分别存储，关键词按字面包含匹配。 */
enum class RecommendationBlockField(val reason: ContentFilterReason, key: String) {
    TITLE(ContentFilterReason.RECOMMEND_TITLE, "content.recommend_title_terms"),
    UP_NAME(ContentFilterReason.RECOMMEND_UP_NAME, "content.recommend_up_name_terms");

    internal val preference = stringSetPreferencesKey(key)
}

private fun String.oneLine(): String = trim().replace('\r', ' ').replace('\n', ' ')

data class RecommendationBlockRules(
    val titles: Set<String> = emptySet(),
    val upNames: Set<String> = emptySet(),
) {
    fun entries(field: RecommendationBlockField): Set<String> = when (field) {
        RecommendationBlockField.TITLE -> titles
        RecommendationBlockField.UP_NAME -> upNames
    }

    fun firstMatch(title: String, upName: String): Pair<RecommendationBlockField, String>? {
        if (titles.isNotEmpty()) {
            val text = title.oneLine()
            titles.firstOrNull { it.isNotBlank() && text.contains(it, ignoreCase = true) }
                ?.let { return RecommendationBlockField.TITLE to it }
        }
        if (upNames.isNotEmpty()) {
            val name = upName.oneLine()
            upNames.firstOrNull { it.isNotBlank() && name.contains(it, ignoreCase = true) }
                ?.let { return RecommendationBlockField.UP_NAME to it }
        }
        return null
    }

    companion object {
        internal fun read(prefs: Preferences) = RecommendationBlockRules(
            titles = prefs[RecommendationBlockField.TITLE.preference].orEmpty(),
            upNames = prefs[RecommendationBlockField.UP_NAME.preference].orEmpty(),
        )
    }
}

/** 以最新偏好为准应用增删差量，避免管理窗口覆盖同时新增的规则。 */
internal suspend fun DataStore<Preferences>.editRecommendationBlocks(
    field: RecommendationBlockField,
    added: Set<String> = emptySet(),
    removed: Set<String> = emptySet(),
): Boolean {
    var changed = false
    edit { prefs ->
        val old = prefs[field.preference].orEmpty()
        val next = old.toMutableSet()
        val deletions = removed.map { it.oneLine() }
        next.removeAll { word -> deletions.any { it.equals(word, ignoreCase = true) } }
        for (raw in added) {
            val word = raw.oneLine()
            if (word.isNotBlank() && next.none { it.equals(word, ignoreCase = true) }) next.add(word)
        }
        changed = next != old
        if (changed) prefs[field.preference] = next
    }
    return changed
}
