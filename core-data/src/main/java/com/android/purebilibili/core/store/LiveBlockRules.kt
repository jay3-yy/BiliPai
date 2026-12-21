package com.android.purebilibili.core.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey

/** 只作用于本地直播列表展示。各字段分别存储，关键词按字面包含匹配。 */
enum class LiveBlockField(val reason: ContentFilterReason, key: String) {
    TITLE(ContentFilterReason.LIVE_TITLE, "content.live_title_terms"),
    UP_NAME(ContentFilterReason.LIVE_UP_NAME, "content.live_up_name_terms"),
    AREA(ContentFilterReason.LIVE_AREA, "content.live_area_terms");

    internal val preference = stringSetPreferencesKey(key)
}

private fun String.oneLine(): String = trim().replace('\r', ' ').replace('\n', ' ')

data class LiveBlockRules(
    val titles: Set<String> = emptySet(),
    val upNames: Set<String> = emptySet(),
    val areas: Set<String> = emptySet(),
) {
    fun entries(field: LiveBlockField): Set<String> = when (field) {
        LiveBlockField.TITLE -> titles
        LiveBlockField.UP_NAME -> upNames
        LiveBlockField.AREA -> areas
    }

    fun firstMatch(title: String, upName: String, areaName: String = ""): Pair<LiveBlockField, String>? {
        if (titles.isNotEmpty()) {
            val text = title.oneLine()
            titles.firstOrNull { it.isNotBlank() && text.contains(it, ignoreCase = true) }
                ?.let { return LiveBlockField.TITLE to it }
        }
        if (upNames.isNotEmpty()) {
            val name = upName.oneLine()
            upNames.firstOrNull { it.isNotBlank() && name.contains(it, ignoreCase = true) }
                ?.let { return LiveBlockField.UP_NAME to it }
        }
        if (areas.isNotEmpty()) {
            val area = areaName.oneLine()
            areas.firstOrNull { it.isNotBlank() && area.contains(it, ignoreCase = true) }
                ?.let { return LiveBlockField.AREA to it }
        }
        return null
    }

    companion object {
        internal fun read(prefs: Preferences) = LiveBlockRules(
            titles = prefs[LiveBlockField.TITLE.preference].orEmpty(),
            upNames = prefs[LiveBlockField.UP_NAME.preference].orEmpty(),
            areas = prefs[LiveBlockField.AREA.preference].orEmpty(),
        )
    }
}

/** 以最新偏好为准应用增删差量，避免管理窗口覆盖同时新增的规则。 */
internal suspend fun DataStore<Preferences>.editLiveBlocks(
    field: LiveBlockField,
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
