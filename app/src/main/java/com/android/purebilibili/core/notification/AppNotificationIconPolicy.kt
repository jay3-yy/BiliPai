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
 * 通知 small icon 必须是 24dp 规范的单色透明底资源（主体约占画布 88%）：
 * 既避免自适应启动图标彩色背景被系统渲染成色块，也避免直接复用 108dp 自适应 monochrome 层导致留白过大、视觉偏小。
 */
internal fun resolveAppNotificationSmallIconRes(iconKey: String): Int {
    return when (normalizeAppIconKey(iconKey)) {
        "icon_blue_snow_maid",
        "icon_blue_snow_maid_front" -> R.drawable.ic_notif_blue_snow_maid
        "icon_blue_snow_maid_announcement" -> R.drawable.ic_notif_blue_snow_maid_announcement
        "icon_bilipai",
        "icon_bilipai_pink",
        "icon_bilipai_white",
        "icon_bilipai_theme",
        "icon_bilipai_monet" -> R.drawable.ic_notif_bilipai
        "icon_3d" -> R.drawable.ic_notif_play_window
        else -> R.drawable.ic_notif_blue_snow_maid
    }
}

internal fun resolveAppNotificationSmallIconRes(context: Context): Int =
    resolveAppNotificationSmallIconRes(SettingsManager.getEffectiveAppIconSync(context))

internal suspend fun syncMultiProcessAppIconKey(context: Context, normalizedKey: String) {
    MultiProcessPreferences.get(context, APP_ICON_MULTIPROCESS_STORE).edit { prefs ->
        prefs[KEY_MULTIPROCESS_APP_ICON] = normalizedKey
    }
}

internal suspend fun resolveCurrentAppNotificationSmallIconRes(context: Context): Int {
    val multiProcessKey = MultiProcessPreferences.get(context, APP_ICON_MULTIPROCESS_STORE)
        .data
        .first()[KEY_MULTIPROCESS_APP_ICON]
    val effectiveKey = multiProcessKey ?: SettingsManager.getEffectiveAppIconSync(context)
    return resolveAppNotificationSmallIconRes(effectiveKey)
}
