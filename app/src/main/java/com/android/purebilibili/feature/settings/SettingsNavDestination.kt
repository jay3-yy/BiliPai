package com.android.purebilibili.feature.settings
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

sealed interface SettingsNavDestination {
    data object Home : SettingsNavDestination
    data object Search : SettingsNavDestination
    data class Category(val category: SettingsRootCategory) : SettingsNavDestination
}

internal fun resolveSettingsNavDestinationTitle(destination: SettingsNavDestination): String {
    return when (destination) {
        SettingsNavDestination.Home -> localizedString(R.string.settings_title, "设置")
        SettingsNavDestination.Search -> localizedString(R.string.w11_search, "搜索")
        is SettingsNavDestination.Category -> canonicalSettingsRootCategory(destination.category).title
    }
}
