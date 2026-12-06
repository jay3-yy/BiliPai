package com.android.purebilibili.feature.settings
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class DarkThemeStyle(val value: Int, private val defaultLabel: String, val labelRes: Int) {
    DEFAULT(0, "普通黑", R.string.dark_theme_style_default),
    AMOLED(1, "AMOLED纯黑", R.string.w16a_dark_amoled);

    val label: String get() = localizedString(labelRes, defaultLabel)

    companion object {
        fun fromValue(value: Int): DarkThemeStyle = entries.find { it.value == value } ?: DEFAULT
    }
}
