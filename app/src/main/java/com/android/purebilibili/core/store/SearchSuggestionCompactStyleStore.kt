package com.android.purebilibili.core.store

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 「紧凑型搜索联想框」开关。
 *
 * 开启后，顶部搜索页使用紧凑圆角联想框；默认使用全宽联想页。
 */
object SearchSuggestionCompactStyleStore {

    private val enabledKey = booleanPreferencesKey("search_suggestion_compact_style_enabled")

    /** 观察开关状态，未写入过时按关闭处理。 */
    fun isEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences -> preferences[enabledKey] ?: false }

    /** 写入开关状态。 */
    suspend fun setEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[enabledKey] = enabled }
    }
}