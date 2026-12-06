package com.android.purebilibili.core.store

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal enum class AboutBackgroundMode(private val defaultLabel: String) {
    DEFAULT("默认渐变"),
    THEME("跟随主题"),
    CUSTOM("自定义颜色"),
    NONE("纯色背景"),;
    val label: String
        get() = when (this) {
            DEFAULT -> R.string.w17_about_bg_grad
            THEME -> R.string.w16b_follow_theme
            CUSTOM -> R.string.pb_enum_theme_custom
            NONE -> R.string.w17_about_bg_solid
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
}

internal data class AboutBackgroundSettings(
    val mode: AboutBackgroundMode = AboutBackgroundMode.DEFAULT,
    val topColor: Int = 0xFFC5B8F5.toInt(),
    val bottomColor: Int = 0xFFF6D3E6.toInt(),
    val glowColor: Int = 0xFFD9E5FC.toInt(),
)

internal object AboutAppearanceStore {
    val modeKey = stringPreferencesKey("about_miuix_background_mode")
    val topColorKey = intPreferencesKey("about_miuix_background_top")
    val bottomColorKey = intPreferencesKey("about_miuix_background_bottom")
    val glowColorKey = intPreferencesKey("about_miuix_background_glow")

    private val honeycombDetailsKey = booleanPreferencesKey("about_honeycomb_show_developer_details")

    fun observeHoneycombDetails(context: Context) = context.settingsDataStore.data
        .map { it[honeycombDetailsKey] ?: false }
        .distinctUntilChanged()

    suspend fun setHoneycombDetails(context: Context, visible: Boolean) {
        context.settingsDataStore.edit { it[honeycombDetailsKey] = visible }
    }

    fun observe(context: Context) = context.settingsDataStore.data.map { preferences ->
        val defaults = AboutBackgroundSettings()
        AboutBackgroundSettings(
            mode = AboutBackgroundMode.entries.firstOrNull { it.name == preferences[modeKey] }
                ?: defaults.mode,
            topColor = preferences[topColorKey] ?: defaults.topColor,
            bottomColor = preferences[bottomColorKey] ?: defaults.bottomColor,
            glowColor = preferences[glowColorKey] ?: defaults.glowColor,
        )
    }.distinctUntilChanged()

    suspend fun save(context: Context, settings: AboutBackgroundSettings) {
        context.settingsDataStore.edit {
            it[modeKey] = settings.mode.name
            it[topColorKey] = settings.topColor
            it[bottomColorKey] = settings.bottomColor
            it[glowColorKey] = settings.glowColor
        }
    }
}
