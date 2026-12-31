package com.android.purebilibili.navigation3

import android.content.Context
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.transition.NavBackButtonLabelSpec

private const val AUTO_BACK_CAPSULE_MIN_WIDTH_DP = 360
private const val AUTO_BACK_CAPSULE_LONG_LABEL_MIN_WIDTH_DP = 420
private const val AUTO_BACK_CAPSULE_MAX_FONT_SCALE = 1.25f

/**
 * 解析返回按钮胶囊负载：
 * - 全应用常规页面（消息、设置子页、关注、历史、收藏、空间、播放页等）统一保持精简圆形 `<` 按钮；
 * - 仅在从消息中心进入私信页且存在真实未读总数时，显示紧凑数字未读徽标（如 `< 12` / `< 1219`，对齐录屏），
 *   极窄分屏（< 360dp）或大字号（> 1.25x）自动收起为圆形图标。
 */
internal fun resolveNavBackButtonParentLabel(
    currentKey: BiliPaiNavKey,
    parentKey: BiliPaiNavKey?,
    settingsPersistentPanes: Boolean,
    screenWidthDp: Int,
    fontScale: Float = 1f,
    unreadTotal: Int? = null,
    @Suppress("UNUSED_PARAMETER")
    labelTextProvider: (BiliPaiNavKey) -> String?,
): NavBackButtonLabelSpec? {
    if (parentKey == null || parentKey == BiliPaiNavKey.MainHost) return null
    if (screenWidthDp < AUTO_BACK_CAPSULE_MIN_WIDTH_DP) return null
    if (fontScale.isFinite() && fontScale > AUTO_BACK_CAPSULE_MAX_FONT_SCALE) return null
    if (settingsPersistentPanes && isSettingsBackCapsuleKey(parentKey)) return null

    // 仅私信页返回消息中心且存在未读总数时呈现紧凑数字徽标，其他所有页面保持圆形返回按钮。
    if (currentKey is BiliPaiNavKey.Chat &&
        parentKey == BiliPaiNavKey.Inbox &&
        unreadTotal != null &&
        unreadTotal > 0
    ) {
        val formatted = if (unreadTotal > 9999) "9999+" else unreadTotal.toString()
        return NavBackButtonLabelSpec(text = formatted, isNumericBadge = true)
    }
    return null
}

private fun isSettingsBackCapsuleKey(key: BiliPaiNavKey): Boolean = when (key) {
    BiliPaiNavKey.Settings,
    is BiliPaiNavKey.SettingsCategory,
    is BiliPaiNavKey.SettingsSection,
    BiliPaiNavKey.SettingsSearch,
    BiliPaiNavKey.SettingsAssistant,
    BiliPaiNavKey.AppearanceSettings,
    BiliPaiNavKey.HomeSettings,
    BiliPaiNavKey.IconSettings,
    BiliPaiNavKey.ThemeSkins,
    BiliPaiNavKey.AnimationSettings,
    BiliPaiNavKey.PlaybackSettings,
    BiliPaiNavKey.PermissionSettings,
    BiliPaiNavKey.SpacePrivacySettings,
    BiliPaiNavKey.LoginActivitySettings,
    BiliPaiNavKey.MessageNotificationSettings,
    BiliPaiNavKey.CustomPushSettings,
    is BiliPaiNavKey.PluginsSettings,
    is BiliPaiNavKey.BuiltinPluginSettings,
    is BiliPaiNavKey.JsonPluginEditor,
    BiliPaiNavKey.PluginSkinCatalog,
    BiliPaiNavKey.ContentFilterHistory,
    BiliPaiNavKey.BottomBarSettings,
    BiliPaiNavKey.SettingsShare,
    BiliPaiNavKey.WebDavBackup,
    BiliPaiNavKey.TipsSettings,
    BiliPaiNavKey.KeyboardShortcutsSettings,
    BiliPaiNavKey.GamepadControlSettings,
    BiliPaiNavKey.BlockedListSettings,
    BiliPaiNavKey.CommentFraudHistorySettings,
    BiliPaiNavKey.ProcessMemory,
    BiliPaiNavKey.PerformanceHistory,
    BiliPaiNavKey.OpenSourceLicenses,
    -> true
    else -> false
}

internal fun resolveLocalizedParentBackLabelText(
    context: Context,
    parentKey: BiliPaiNavKey,
): String? = when (parentKey) {
    BiliPaiNavKey.Settings,
    is BiliPaiNavKey.SettingsCategory,
    BiliPaiNavKey.SettingsSearch,
    -> context.getString(R.string.settings_title)
    BiliPaiNavKey.SettingsAssistant -> context.getString(R.string.settings_ai_assistant_title)
    BiliPaiNavKey.AppearanceSettings -> context.getString(R.string.nav_back_label_appearance)
    BiliPaiNavKey.ThemeSkins -> "主题皮肤"
    BiliPaiNavKey.PlaybackSettings -> context.getString(R.string.nav_back_label_playback)
    is BiliPaiNavKey.PluginsSettings -> context.getString(R.string.nav_back_label_plugins)
    BiliPaiNavKey.HomeSettings -> context.getString(R.string.nav_back_label_home)
    BiliPaiNavKey.Inbox -> context.getString(R.string.w14_msg_title)
    BiliPaiNavKey.LikeMe -> context.getString(R.string.nav_back_label_likes)
    is BiliPaiNavKey.Chat -> context.getString(R.string.nav_back_label_chat)
    BiliPaiNavKey.Profile -> context.getString(R.string.nav_back_label_profile)
    BiliPaiNavKey.History -> context.getString(R.string.nav_back_label_history)
    BiliPaiNavKey.PersonalRecap -> context.getString(R.string.nav_back_label_recap)
    BiliPaiNavKey.Favorite,
    is BiliPaiNavKey.FavoritePgc,
    BiliPaiNavKey.FavoriteSubscribed,
    BiliPaiNavKey.Subscriptions,
    -> context.getString(R.string.nav_back_label_favorite)
    BiliPaiNavKey.WatchLater -> context.getString(R.string.nav_back_label_watch_later)
    BiliPaiNavKey.DownloadList -> context.getString(R.string.nav_back_label_download)
    is BiliPaiNavKey.Space -> context.getString(R.string.nav_back_label_space)
    is BiliPaiNavKey.Following -> context.getString(
        if (parentKey.fans) R.string.nav_back_label_fans else R.string.nav_back_label_following,
    )
    BiliPaiNavKey.LiveList,
    BiliPaiNavKey.LiveFollowing,
    BiliPaiNavKey.LiveMatch,
    -> context.getString(R.string.nav_back_label_live)
    BiliPaiNavKey.LiveArea,
    is BiliPaiNavKey.LiveAreaDetail,
    BiliPaiNavKey.Partition,
    is BiliPaiNavKey.Category,
    -> context.getString(R.string.nav_back_label_partition)
    is BiliPaiNavKey.Search,
    BiliPaiNavKey.SearchTrending,
    -> context.getString(R.string.nav_back_label_search)
    is BiliPaiNavKey.Bangumi -> context.getString(R.string.nav_back_label_bangumi)
    is BiliPaiNavKey.BangumiDetail -> context.getString(R.string.nav_back_label_detail)
    is BiliPaiNavKey.ArticleDetail -> context.getString(R.string.nav_back_label_article)
    is BiliPaiNavKey.SubscriptionArticle -> context.getString(R.string.bottom_nav_subscriptions)
    is BiliPaiNavKey.DynamicDetail -> context.getString(R.string.nav_back_label_dynamic)
    is BiliPaiNavKey.Web -> context.getString(R.string.nav_back_label_web)
    else -> null
}
