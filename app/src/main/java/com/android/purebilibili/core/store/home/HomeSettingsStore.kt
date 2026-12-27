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

data class HomeRecommendDedupeConfig(
    val maxImpressions: Int = HomeSettingsStore.DEFAULT_RECOMMEND_DEDUPE_MAX_IMPRESSIONS,
    val cooldownDays: Int = HomeSettingsStore.DEFAULT_RECOMMEND_DEDUPE_COOLDOWN_DAYS,
    val showCountBadge: Boolean = false,
) {
    val dedupeEnabled: Boolean get() = maxImpressions > 0 && cooldownDays > 0
    val trackingEnabled: Boolean get() = dedupeEnabled || showCountBadge
}

object HomeSettingsStore {

    const val SEARCH_HISTORY_VISIBLE_UNLIMITED = 0
    const val DEFAULT_SEARCH_HISTORY_VISIBLE_LIMIT = SEARCH_HISTORY_VISIBLE_UNLIMITED

    const val RECOMMEND_DEDUPE_DISABLED = 0
    const val DEFAULT_RECOMMEND_DEDUPE_MAX_IMPRESSIONS = RECOMMEND_DEDUPE_DISABLED
    const val DEFAULT_RECOMMEND_DEDUPE_COOLDOWN_DAYS = 7
    const val MIN_RECOMMEND_DEDUPE_COOLDOWN_DAYS = 1
    const val MAX_RECOMMEND_DEDUPE_COOLDOWN_DAYS = 365

    private val KEY_LIVE_TAB_UNIFIED_SEARCH = booleanPreferencesKey("home_live_tab_unified_search")
    private val KEY_SEARCH_HISTORY_VISIBLE_LIMIT = intPreferencesKey("search_history_visible_limit")
    private val KEY_RECOMMEND_DEDUPE_MAX_IMPRESSIONS = intPreferencesKey("home_recommend_dedupe_max_impressions")
    private val KEY_RECOMMEND_DEDUPE_COOLDOWN_DAYS = intPreferencesKey("home_recommend_dedupe_cooldown_days")
    private val KEY_RECOMMEND_DEDUPE_SHOW_COUNT_BADGE = booleanPreferencesKey("home_recommend_dedupe_show_count_badge")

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

    fun normalizeRecommendDedupeMaxImpressions(value: Int): Int =
        value.coerceIn(RECOMMEND_DEDUPE_DISABLED, 999)

    fun normalizeRecommendDedupeCooldownDays(value: Int): Int =
        value.coerceIn(MIN_RECOMMEND_DEDUPE_COOLDOWN_DAYS, MAX_RECOMMEND_DEDUPE_COOLDOWN_DAYS)

    fun observeRecommendDedupeConfig(context: Context): Flow<HomeRecommendDedupeConfig> {
        return context.settingsDataStore.data
            .map { prefs ->
                HomeRecommendDedupeConfig(
                    maxImpressions = normalizeRecommendDedupeMaxImpressions(
                        prefs[KEY_RECOMMEND_DEDUPE_MAX_IMPRESSIONS] ?: DEFAULT_RECOMMEND_DEDUPE_MAX_IMPRESSIONS,
                    ),
                    cooldownDays = normalizeRecommendDedupeCooldownDays(
                        prefs[KEY_RECOMMEND_DEDUPE_COOLDOWN_DAYS] ?: DEFAULT_RECOMMEND_DEDUPE_COOLDOWN_DAYS,
                    ),
                    showCountBadge = prefs[KEY_RECOMMEND_DEDUPE_SHOW_COUNT_BADGE] ?: false,
                )
            }
            .distinctUntilChanged()
    }

    suspend fun setRecommendDedupeMaxImpressions(context: Context, maxImpressions: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_RECOMMEND_DEDUPE_MAX_IMPRESSIONS] = normalizeRecommendDedupeMaxImpressions(maxImpressions)
        }
    }

    suspend fun setRecommendDedupeCooldownDays(context: Context, cooldownDays: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_RECOMMEND_DEDUPE_COOLDOWN_DAYS] = normalizeRecommendDedupeCooldownDays(cooldownDays)
        }
    }

    suspend fun setRecommendDedupeShowCountBadge(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_RECOMMEND_DEDUPE_SHOW_COUNT_BADGE] = enabled
        }
    }
}
