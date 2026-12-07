package com.android.purebilibili.feature.settings
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class AppThemeMode(val value: Int, private val defaultLabel: String, val labelRes: Int) {
    FOLLOW_SYSTEM(0, "跟随系统", R.string.theme_mode_follow_system),
    LIGHT(1, "浅色模式", R.string.theme_mode_light),
    DARK(2, "深色模式", R.string.theme_mode_dark);

    val label: String get() = localizedString(labelRes, defaultLabel)

    companion object {
        fun fromValue(value: Int): AppThemeMode = resolveThemeModePreference(value)
    }
}
