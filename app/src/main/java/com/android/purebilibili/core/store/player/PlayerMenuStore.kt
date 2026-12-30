package com.android.purebilibili.core.store.player

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.android.purebilibili.core.store.settingsDataStore
import kotlinx.coroutines.flow.map

internal data class PlayerMenuConfiguration(
    val order: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val topShortcutId: String? = null,
    val bottomControlPlacements: Map<String, PlayerBottomControlPlacement> = emptyMap(),
)

internal enum class PlayerBottomControlPlacement(val storageValue: String) {
    BOTTOM_BAR("bottom"),
    MORE_MENU("more"),
}

/**
 * 竖屏「更多」菜单默认隐藏的高频播放操作。仅在没有已保存偏好时生效；
 * 一旦用户保存过配置（哪怕是空集合），就完全以偏好为准，用户可随时重新开启。
 */
internal val DEFAULT_PORTRAIT_HIDDEN_MENU_IDS: Set<String> = setOf(
    "danmaku_toggle",
    "send_danmaku",
    "dislike",
    "coin",
    "like",
    "favorite",
    "previous_episode",
    "next_episode",
)

internal enum class PlayerMenuStore(
    prefix: String,
    val defaultHidden: Set<String> = emptySet(),
) {
    FULLSCREEN("fullscreen_more_menu"),
    PORTRAIT("portrait_more_menu", DEFAULT_PORTRAIT_HIDDEN_MENU_IDS),
    LISTEN_VIDEO("listen_video_more_menu");

    private val orderKey = stringPreferencesKey("${prefix}_order")
    private val hiddenKey = stringSetPreferencesKey("${prefix}_hidden")
    private val topShortcutKey = stringPreferencesKey("${prefix}_top_shortcut")
    private val bottomControlPlacementsKey = stringSetPreferencesKey("${prefix}_bottom_control_placements")

    @Volatile
    private var cachedConfiguration: PlayerMenuConfiguration? = null

    internal fun peekCached(): PlayerMenuConfiguration? = cachedConfiguration

    internal fun clearCachedForTest() {
        cachedConfiguration = null
    }

    fun configuration(context: Context) = context.settingsDataStore.data.map(::readConfiguration)

    internal fun readConfiguration(preferences: Preferences): PlayerMenuConfiguration {
        val hasSavedConfiguration = preferences[orderKey] != null
        val resolved = PlayerMenuConfiguration(
            order = preferences[orderKey]?.split(',').orEmpty().filter { it.isNotEmpty() },
            hidden = preferences[hiddenKey] ?: if (hasSavedConfiguration) emptySet() else defaultHidden,
            topShortcutId = preferences[topShortcutKey],
            bottomControlPlacements = preferences[bottomControlPlacementsKey].orEmpty().mapNotNull { value ->
                val id = value.substringBefore(':')
                val placement = value.substringAfter(':', "")
                PlayerBottomControlPlacement.entries.firstOrNull { it.storageValue == placement }?.let { id to it }
            }.toMap(),
        )
        cachedConfiguration = resolved
        return resolved
    }

    suspend fun save(context: Context, configuration: PlayerMenuConfiguration) {
        context.settingsDataStore.edit { preferences ->
            preferences[orderKey] = configuration.order.joinToString(",")
            preferences[hiddenKey] = configuration.hidden
            if (configuration.topShortcutId != null) {
                preferences[topShortcutKey] = configuration.topShortcutId
            } else {
                preferences.remove(topShortcutKey)
            }
            if (configuration.bottomControlPlacements.isEmpty()) {
                preferences.remove(bottomControlPlacementsKey)
            } else {
                preferences[bottomControlPlacementsKey] = configuration.bottomControlPlacements.mapTo(mutableSetOf()) {
                    (id, placement) -> "$id:${placement.storageValue}"
                }
            }
        }
        cachedConfiguration = configuration
    }
}
