package com.android.purebilibili.core.store.home

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.mapHomeSettingsFromPreferences
import com.android.purebilibili.core.store.settingsDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

object HomeSettingsStore {

    const val SEARCH_HISTORY_VISIBLE_UNLIMITED = 0
    const val DEFAULT_SEARCH_HISTORY_VISIBLE_LIMIT = SEARCH_HISTORY_VISIBLE_UNLIMITED

    private val KEY_LIVE_TAB_UNIFIED_SEARCH = booleanPreferencesKey("home_live_tab_unified_search")
    private val KEY_SEARCH_HISTORY_VISIBLE_LIMIT = intPreferencesKey("search_history_visible_limit")

    internal fun mapFromPreferences(preferences: Preferences): HomeSettings {
        return mapHomeSettingsFromPreferences(preferences)
    }

    fun observe(context: Context): Flow<HomeSettings> {
        return context.settingsDataStore.data
            .map(::mapFromPreferences)
            .distinctUntilChanged()
    }

    fun observeLiveTabUnifiedSearch(context: Context): Flow<Boolean> {
        return context.settingsDataStore.data
            .map { it[KEY_LIVE_TAB_UNIFIED_SEARCH] ?: false }
            .distinctUntilChanged()
    }

    suspend fun setLiveTabUnifiedSearch(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_LIVE_TAB_UNIFIED_SEARCH] = enabled
        }
    }

    fun normalizeSearchHistoryVisibleLimit(value: Int): Int =
        value.coerceAtLeast(SEARCH_HISTORY_VISIBLE_UNLIMITED)

    fun observeSearchHistoryVisibleLimit(context: Context): Flow<Int> {
        return context.settingsDataStore.data
            .map { prefs ->
                normalizeSearchHistoryVisibleLimit(
                    prefs[KEY_SEARCH_HISTORY_VISIBLE_LIMIT] ?: DEFAULT_SEARCH_HISTORY_VISIBLE_LIMIT,
                )
            }
            .distinctUntilChanged()
    }

    suspend fun setSearchHistoryVisibleLimit(context: Context, limit: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_SEARCH_HISTORY_VISIBLE_LIMIT] = normalizeSearchHistoryVisibleLimit(limit)
        }
    }
}
