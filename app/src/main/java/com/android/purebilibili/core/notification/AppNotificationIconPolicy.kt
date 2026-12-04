package com.android.purebilibili.core.notification

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.R
import com.android.purebilibili.core.store.MultiProcessPreferences
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.normalizeAppIconKey
import kotlinx.coroutines.flow.first

private const val APP_ICON_MULTIPROCESS_STORE = "app_icon_sync"
private val KEY_MULTIPROCESS_APP_ICON = stringPreferencesKey("current_icon")

/**
 * 通知 small icon 必须是单色透明底资源：自适应启动图标自带彩色背景层，
 * 在部分系统上会被渲染成纯色色块，因此按所选图标变体映射到对应单色资源。
 */
internal fun resolveAppNotificationSmallIconRes(iconKey: String): Int {
    return when (normalizeAppIconKey(iconKey)) {
        "icon_blue_snow_maid" -> R.mipmap.ic_launcher_blue_snow_maid_monochrome
        "icon_blue_snow_maid_announcement" -> R.mipmap.ic_launcher_blue_snow_maid_announcement_monochrome
        "icon_blue_snow_maid_front" -> R.mipmap.ic_launcher_blue_snow_maid_front_monochrome
        "icon_bilipai",
        "icon_bilipai_pink",
        "icon_bilipai_white",
        "icon_bilipai_theme",
        "icon_bilipai_monet" -> R.mipmap.ic_launcher_bilipai_monet_foreground
        "icon_3d" -> R.drawable.ic_launcher_play_window_monochrome
        else -> R.mipmap.ic_launcher_blue_snow_maid_monochrome
    }
}

internal fun resolveAppNotificationSmallIconRes(context: Context): Int =
    resolveAppNotificationSmallIconRes(SettingsManager.getAppIconSync(context))

internal suspend fun syncMultiProcessAppIconKey(context: Context, normalizedKey: String) {
    MultiProcessPreferences.get(context, APP_ICON_MULTIPROCESS_STORE).edit { prefs ->
        prefs[KEY_MULTIPROCESS_APP_ICON] = normalizedKey
    }
}

internal suspend fun resolveCurrentAppNotificationSmallIconRes(context: Context): Int {
    val multiProcessKey = MultiProcessPreferences.get(context, APP_ICON_MULTIPROCESS_STORE)
        .data
        .first()[KEY_MULTIPROCESS_APP_ICON]
    val effectiveKey = multiProcessKey ?: SettingsManager.getAppIconSync(context)
    return resolveAppNotificationSmallIconRes(effectiveKey)
}
