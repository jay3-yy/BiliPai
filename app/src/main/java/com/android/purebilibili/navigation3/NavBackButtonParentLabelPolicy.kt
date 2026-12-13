package com.android.purebilibili.navigation3

import android.content.Context
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.transition.NavBackButtonLabelSpec

private const val AUTO_BACK_CAPSULE_MIN_WIDTH_DP = 360
private const val AUTO_BACK_CAPSULE_LONG_LABEL_MIN_WIDTH_DP = 420
private const val AUTO_BACK_CAPSULE_MAX_FONT_SCALE = 1.25f

/**
 * 按真实返回栈父页为全应用二/三级页面解析返回胶囊负载（如 `< 设置` / `< 外观` / `< 消息` / `< 12` / `< 我的`）：
 * - 根页与从主底栏宿主直达的一级页面保持精简圆形 `<` 按钮；
 * - 空间页（顶部透明大图头栏且参与 Chat↔Space `< 1219`→`<` 形变）与全屏播放器页不叠加文字；
 * - 平板双栏设置、极窄分屏（< 360dp）与大字号（> 1.25x）自动收起文字避免挤压标题。
 */
internal fun resolveNavBackButtonParentLabel(
    currentKey: BiliPaiNavKey,
    parentKey: BiliPaiNavKey?,
    settingsPersistentPanes: Boolean,
    screenWidthDp: Int,
    fontScale: Float = 1f,
    unreadTotal: Int? = null,
    labelTextProvider: (BiliPaiNavKey) -> String?,
): NavBackButtonLabelSpec? {
    if (parentKey == null || parentKey == BiliPaiNavKey.MainHost) return null
    if (screenWidthDp < AUTO_BACK_CAPSULE_MIN_WIDTH_DP) return null
    if (fontScale.isFinite() && fontScale > AUTO_BACK_CAPSULE_MAX_FONT_SCALE) return null
    if (currentKey is BiliPaiNavKey.Space ||
        currentKey is BiliPaiNavKey.VideoDetail ||
        currentKey is BiliPaiNavKey.Live ||
        currentKey is BiliPaiNavKey.BangumiPlayer ||
        currentKey is BiliPaiNavKey.Story ||
        currentKey is BiliPaiNavKey.AudioMode ||
        currentKey is BiliPaiNavKey.OfflineVideoPlayer
    ) return null
    if (settingsPersistentPanes && isSettingsBackCapsuleKey(parentKey)) return null

    // 返回消息中心且存在未读总数时，直接以紧凑高对比数字徽标呈现（对齐录屏 `< 1219`）。
    if (parentKey == BiliPaiNavKey.Inbox && unreadTotal != null && unreadTotal > 0) {
        val formatted = if (unreadTotal > 9999) "9999+" else unreadTotal.toString()
        return NavBackButtonLabelSpec(text = formatted, isNumericBadge = true)
    }
    val rawLabel = labelTextProvider(parentKey)?.trim().orEmpty()
    if (rawLabel.isEmpty()) return null
    if (rawLabel.length > 5 && screenWidthDp < AUTO_BACK_CAPSULE_LONG_LABEL_MIN_WIDTH_DP) return null
    return NavBackButtonLabelSpec(text = rawLabel, isNumericBadge = false)
}

private fun isSettingsBackCapsuleKey(key: BiliPaiNavKey): Boolean = when (key) {
    BiliPaiNavKey.Settings,
    is BiliPaiNavKey.SettingsCategory,
    BiliPaiNavKey.SettingsSearch,
    BiliPaiNavKey.AppearanceSettings,
    BiliPaiNavKey.HomeSettings,
    BiliPaiNavKey.IconSettings,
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
    BiliPaiNavKey.AppearanceSettings -> "外观"
    BiliPaiNavKey.PlaybackSettings -> "播放"
    is BiliPaiNavKey.PluginsSettings -> "插件"
    BiliPaiNavKey.HomeSettings -> "首页"
    BiliPaiNavKey.Inbox -> context.getString(R.string.w14_msg_title)
    BiliPaiNavKey.LikeMe -> "赞"
    is BiliPaiNavKey.Chat -> "聊天"
    BiliPaiNavKey.Profile -> "我的"
    BiliPaiNavKey.History -> "历史"
    BiliPaiNavKey.PersonalRecap -> "总结"
    BiliPaiNavKey.Favorite,
    is BiliPaiNavKey.FavoritePgc,
    BiliPaiNavKey.FavoriteSubscribed,
    BiliPaiNavKey.Subscriptions,
    -> "收藏"
    BiliPaiNavKey.WatchLater -> "稍后"
    BiliPaiNavKey.DownloadList -> "缓存"
    is BiliPaiNavKey.Space -> "空间"
    is BiliPaiNavKey.Following -> if (parentKey.fans) "粉丝" else "关注"
    BiliPaiNavKey.LiveList,
    BiliPaiNavKey.LiveFollowing,
    BiliPaiNavKey.LiveMatch,
    -> "直播"
    BiliPaiNavKey.LiveArea,
    is BiliPaiNavKey.LiveAreaDetail,
    BiliPaiNavKey.Partition,
    is BiliPaiNavKey.Category,
    -> "分区"
    is BiliPaiNavKey.Search,
    BiliPaiNavKey.SearchTrending,
    -> "搜索"
    is BiliPaiNavKey.Bangumi -> "番剧"
    is BiliPaiNavKey.BangumiDetail -> "详情"
    is BiliPaiNavKey.ArticleDetail -> "专栏"
    is BiliPaiNavKey.DynamicDetail -> "动态"
    is BiliPaiNavKey.Web -> "网页"
    else -> null
}
