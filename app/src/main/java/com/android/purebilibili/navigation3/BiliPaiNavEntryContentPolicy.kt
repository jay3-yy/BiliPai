package com.android.purebilibili.navigation3

internal enum class BiliPaiNavEntryContentRole {
    MAIN_HOST,
    HOME,
    LISTEN_VIDEO,
    DYNAMIC,
    SEARCH,
    SEARCH_TRENDING,
    TOPIC_DETAIL,
    SETTINGS,
    SETTINGS_CATEGORY,
    SETTINGS_SEARCH,
    SETTINGS_ASSISTANT,
    PROCESS_MEMORY,
    PERFORMANCE_HISTORY,
    OPEN_SOURCE_LICENSES,
    APPEARANCE_SETTINGS,
    HOME_SETTINGS,
    ICON_SETTINGS,
    THEME_SKINS,
    ANIMATION_SETTINGS,
    PLAYBACK_SETTINGS,
    PERMISSION_SETTINGS,
    SPACE_PRIVACY_SETTINGS,
    LOGIN_ACTIVITY_SETTINGS,
    MESSAGE_NOTIFICATION_SETTINGS,
    CUSTOM_PUSH_SETTINGS,
    PLUGINS_SETTINGS,
    PLUGIN_CENTER_DETAIL,
    CONTENT_FILTER_HISTORY,
    JS_PLUGIN_CONTENT,
    BPX_CHANNEL,
    EXTERNAL_MEDIA,
    BOTTOM_BAR_SETTINGS,
    SETTINGS_SHARE,
    WEB_DAV_BACKUP,
    TIPS_SETTINGS,
    KEYBOARD_SHORTCUTS_SETTINGS,
    GAMEPAD_CONTROL_SETTINGS,
    BLOCKED_LIST_SETTINGS,
    COMMENT_FRAUD_HISTORY_SETTINGS,
    PROFILE,
    ACCOUNT_LEDGER,
    VIDEO_DETAIL,
    AICU_QUERY,
    HISTORY,
    PERSONAL_RECAP,
    PERSONAL_RECAP_UPS,
    FAVORITE,
    SUBSCRIPTIONS,
    SUBSCRIPTION_ARTICLE,
    LIKED_VIDEOS,
    WATCH_LATER,
    ONBOARDING,
    FOLLOWING,
    UPOWER_RANK,
    MEMBER_GUARD,
    DOWNLOAD_LIST,
    OFFLINE_VIDEO_PLAYER,
    LIVE_LIST,
    LIVE_SEARCH,
    LIVE_AREA,
    LIVE_AREA_DETAIL,
    LIVE_FOLLOWING,
    LIVE_MATCH,
    MATCH_INFO,
    INBOX,
    REPLY_ME,
    AT_ME,
    LIKE_ME,
    SYSTEM_NOTICE,
    CHAT,
    AUDIO_MODE,
    LOGIN,
    STORY,
    PARTITION,
    CATEGORY,
    SEASON_SERIES_DETAIL,
    BANGUMI,
    BANGUMI_PLAYER,
    WEEKLY_SERIES,
    BGM_DETAIL,
    MUSIC_DETAIL,
    NATIVE_MUSIC,
    SPACE,
    SPACE_WEB_VIDEOS,
    WEB,
    DYNAMIC_DETAIL,
    ARTICLE_DETAIL,
    ARTICLE_COLLECTION,
    LIVE,
    BANGUMI_DETAIL,
    BANGUMI_REVIEW,
    COMMENT_DETAIL
}

// 按路由族拆分，避免单个 99 分支的 sealed when 在 Lint/K2 穷尽性分析时放大堆峰值；
// 未归类的后续导航键回退到 HOME。
internal fun resolveBiliPaiNavEntryContentRole(key: BiliPaiNavKey): BiliPaiNavEntryContentRole {
    return resolveCoreNavEntryContentRole(key)
        ?: resolveSettingsNavEntryContentRole(key)
        ?: resolveAccountNavEntryContentRole(key)
        ?: resolveMediaNavEntryContentRole(key)
        ?: BiliPaiNavEntryContentRole.HOME
}

private fun resolveCoreNavEntryContentRole(key: BiliPaiNavKey): BiliPaiNavEntryContentRole? = when (key) {
    BiliPaiNavKey.MainHost -> BiliPaiNavEntryContentRole.MAIN_HOST
    BiliPaiNavKey.Home -> BiliPaiNavEntryContentRole.HOME
    BiliPaiNavKey.ListenVideo -> BiliPaiNavEntryContentRole.LISTEN_VIDEO
    BiliPaiNavKey.Dynamic -> BiliPaiNavEntryContentRole.DYNAMIC
    is BiliPaiNavKey.Search -> BiliPaiNavEntryContentRole.SEARCH
    BiliPaiNavKey.SearchTrending -> BiliPaiNavEntryContentRole.SEARCH_TRENDING
    is BiliPaiNavKey.TopicDetail -> BiliPaiNavEntryContentRole.TOPIC_DETAIL
    BiliPaiNavKey.Settings -> BiliPaiNavEntryContentRole.SETTINGS
    is BiliPaiNavKey.SettingsCategory -> BiliPaiNavEntryContentRole.SETTINGS_CATEGORY
    BiliPaiNavKey.SettingsAssistant -> BiliPaiNavEntryContentRole.SETTINGS_ASSISTANT
    BiliPaiNavKey.SettingsSearch -> BiliPaiNavEntryContentRole.SETTINGS_SEARCH
    BiliPaiNavKey.ProcessMemory -> BiliPaiNavEntryContentRole.PROCESS_MEMORY
    BiliPaiNavKey.PerformanceHistory -> BiliPaiNavEntryContentRole.PERFORMANCE_HISTORY
    BiliPaiNavKey.OpenSourceLicenses -> BiliPaiNavEntryContentRole.OPEN_SOURCE_LICENSES
    BiliPaiNavKey.Inbox -> BiliPaiNavEntryContentRole.INBOX
    BiliPaiNavKey.ReplyMe -> BiliPaiNavEntryContentRole.REPLY_ME
    BiliPaiNavKey.AtMe -> BiliPaiNavEntryContentRole.AT_ME
    BiliPaiNavKey.LikeMe -> BiliPaiNavEntryContentRole.LIKE_ME
    BiliPaiNavKey.SystemNotice -> BiliPaiNavEntryContentRole.SYSTEM_NOTICE
    is BiliPaiNavKey.Chat -> BiliPaiNavEntryContentRole.CHAT
    BiliPaiNavKey.Partition -> BiliPaiNavEntryContentRole.PARTITION
    is BiliPaiNavKey.Unknown -> BiliPaiNavEntryContentRole.HOME
    else -> null
}

private fun resolveSettingsNavEntryContentRole(key: BiliPaiNavKey): BiliPaiNavEntryContentRole? = when (key) {
    is BiliPaiNavKey.SettingsSection -> resolveSettingsNavEntryContentRole(key.detail.parent)
    BiliPaiNavKey.AppearanceSettings -> BiliPaiNavEntryContentRole.APPEARANCE_SETTINGS
    BiliPaiNavKey.HomeSettings -> BiliPaiNavEntryContentRole.HOME_SETTINGS
    BiliPaiNavKey.IconSettings -> BiliPaiNavEntryContentRole.ICON_SETTINGS
    BiliPaiNavKey.ThemeSkins -> BiliPaiNavEntryContentRole.THEME_SKINS
    BiliPaiNavKey.AnimationSettings -> BiliPaiNavEntryContentRole.ANIMATION_SETTINGS
    BiliPaiNavKey.PlaybackSettings -> BiliPaiNavEntryContentRole.PLAYBACK_SETTINGS
    BiliPaiNavKey.PermissionSettings -> BiliPaiNavEntryContentRole.PERMISSION_SETTINGS
    BiliPaiNavKey.SpacePrivacySettings -> BiliPaiNavEntryContentRole.SPACE_PRIVACY_SETTINGS
    BiliPaiNavKey.LoginActivitySettings -> BiliPaiNavEntryContentRole.LOGIN_ACTIVITY_SETTINGS
    BiliPaiNavKey.MessageNotificationSettings -> BiliPaiNavEntryContentRole.MESSAGE_NOTIFICATION_SETTINGS
    BiliPaiNavKey.CustomPushSettings -> BiliPaiNavEntryContentRole.CUSTOM_PUSH_SETTINGS
    is BiliPaiNavKey.PluginsSettings -> BiliPaiNavEntryContentRole.PLUGINS_SETTINGS
    is BiliPaiNavKey.BuiltinPluginSettings,
    is BiliPaiNavKey.JsonPluginEditor,
    BiliPaiNavKey.PluginSkinCatalog -> BiliPaiNavEntryContentRole.PLUGIN_CENTER_DETAIL
    BiliPaiNavKey.ContentFilterHistory -> BiliPaiNavEntryContentRole.CONTENT_FILTER_HISTORY
    is BiliPaiNavKey.JsPluginContent -> BiliPaiNavEntryContentRole.JS_PLUGIN_CONTENT
    is BiliPaiNavKey.BpxChannel -> BiliPaiNavEntryContentRole.BPX_CHANNEL
    is BiliPaiNavKey.ExternalMedia -> BiliPaiNavEntryContentRole.EXTERNAL_MEDIA
    BiliPaiNavKey.BottomBarSettings -> BiliPaiNavEntryContentRole.BOTTOM_BAR_SETTINGS
    BiliPaiNavKey.SettingsShare -> BiliPaiNavEntryContentRole.SETTINGS_SHARE
    BiliPaiNavKey.WebDavBackup -> BiliPaiNavEntryContentRole.WEB_DAV_BACKUP
    BiliPaiNavKey.TipsSettings -> BiliPaiNavEntryContentRole.TIPS_SETTINGS
    BiliPaiNavKey.KeyboardShortcutsSettings -> BiliPaiNavEntryContentRole.KEYBOARD_SHORTCUTS_SETTINGS
    BiliPaiNavKey.GamepadControlSettings -> BiliPaiNavEntryContentRole.GAMEPAD_CONTROL_SETTINGS
    BiliPaiNavKey.BlockedListSettings -> BiliPaiNavEntryContentRole.BLOCKED_LIST_SETTINGS
    BiliPaiNavKey.CommentFraudHistorySettings -> BiliPaiNavEntryContentRole.COMMENT_FRAUD_HISTORY_SETTINGS
    else -> null
}

private fun resolveAccountNavEntryContentRole(key: BiliPaiNavKey): BiliPaiNavEntryContentRole? = when (key) {
    BiliPaiNavKey.Login -> BiliPaiNavEntryContentRole.LOGIN
    BiliPaiNavKey.Profile -> BiliPaiNavEntryContentRole.PROFILE
    BiliPaiNavKey.ProfileAccountEdit -> BiliPaiNavEntryContentRole.PROFILE
    is BiliPaiNavKey.AccountLedger -> BiliPaiNavEntryContentRole.ACCOUNT_LEDGER
    is BiliPaiNavKey.AicuQuery -> BiliPaiNavEntryContentRole.AICU_QUERY
    BiliPaiNavKey.PersonalRecap -> BiliPaiNavEntryContentRole.PERSONAL_RECAP
    is BiliPaiNavKey.PersonalRecapUps -> BiliPaiNavEntryContentRole.PERSONAL_RECAP_UPS
    BiliPaiNavKey.History -> BiliPaiNavEntryContentRole.HISTORY
    is BiliPaiNavKey.HistorySearch -> BiliPaiNavEntryContentRole.HISTORY
    BiliPaiNavKey.Favorite,
    is BiliPaiNavKey.FavoritePgc -> BiliPaiNavEntryContentRole.FAVORITE
    BiliPaiNavKey.FavoriteSubscribed -> BiliPaiNavEntryContentRole.FAVORITE
    BiliPaiNavKey.Subscriptions -> BiliPaiNavEntryContentRole.SUBSCRIPTIONS
    is BiliPaiNavKey.FavoriteSearch -> BiliPaiNavEntryContentRole.FAVORITE
    is BiliPaiNavKey.LikedVideos -> BiliPaiNavEntryContentRole.LIKED_VIDEOS
    BiliPaiNavKey.WatchLater -> BiliPaiNavEntryContentRole.WATCH_LATER
    is BiliPaiNavKey.WatchLaterSearch -> BiliPaiNavEntryContentRole.WATCH_LATER
    BiliPaiNavKey.Onboarding -> BiliPaiNavEntryContentRole.ONBOARDING
    is BiliPaiNavKey.Following -> BiliPaiNavEntryContentRole.FOLLOWING
    is BiliPaiNavKey.UpowerRank,
    BiliPaiNavKey.UpowerRank.Companion -> BiliPaiNavEntryContentRole.UPOWER_RANK
    is BiliPaiNavKey.MemberGuard,
    BiliPaiNavKey.MemberGuard.Companion -> BiliPaiNavEntryContentRole.MEMBER_GUARD
    is BiliPaiNavKey.Space -> BiliPaiNavEntryContentRole.SPACE
    is BiliPaiNavKey.SpaceWebVideos -> BiliPaiNavEntryContentRole.SPACE_WEB_VIDEOS
    else -> null
}

private fun resolveMediaNavEntryContentRole(key: BiliPaiNavKey): BiliPaiNavEntryContentRole? = when (key) {
    is BiliPaiNavKey.VideoDetail -> BiliPaiNavEntryContentRole.VIDEO_DETAIL
    BiliPaiNavKey.DownloadList -> BiliPaiNavEntryContentRole.DOWNLOAD_LIST
    is BiliPaiNavKey.OfflineVideoPlayer -> BiliPaiNavEntryContentRole.OFFLINE_VIDEO_PLAYER
    BiliPaiNavKey.LiveList -> BiliPaiNavEntryContentRole.LIVE_LIST
    BiliPaiNavKey.LiveSearch -> BiliPaiNavEntryContentRole.LIVE_SEARCH
    BiliPaiNavKey.LiveArea -> BiliPaiNavEntryContentRole.LIVE_AREA
    is BiliPaiNavKey.LiveAreaDetail -> BiliPaiNavEntryContentRole.LIVE_AREA_DETAIL
    BiliPaiNavKey.LiveMatch -> BiliPaiNavEntryContentRole.LIVE_MATCH
    is BiliPaiNavKey.MatchInfo -> BiliPaiNavEntryContentRole.MATCH_INFO
    BiliPaiNavKey.LiveFollowing -> BiliPaiNavEntryContentRole.LIVE_FOLLOWING
    is BiliPaiNavKey.AudioMode -> BiliPaiNavEntryContentRole.AUDIO_MODE
    is BiliPaiNavKey.Story -> BiliPaiNavEntryContentRole.STORY
    is BiliPaiNavKey.Category -> BiliPaiNavEntryContentRole.CATEGORY
    is BiliPaiNavKey.SeasonSeriesDetail -> BiliPaiNavEntryContentRole.SEASON_SERIES_DETAIL
    is BiliPaiNavKey.Bangumi -> BiliPaiNavEntryContentRole.BANGUMI
    is BiliPaiNavKey.BangumiPlayer -> BiliPaiNavEntryContentRole.BANGUMI_PLAYER
    is BiliPaiNavKey.WeeklySeries -> BiliPaiNavEntryContentRole.WEEKLY_SERIES
    is BiliPaiNavKey.BgmDetail -> BiliPaiNavEntryContentRole.BGM_DETAIL
    is BiliPaiNavKey.MusicDetail -> BiliPaiNavEntryContentRole.MUSIC_DETAIL
    is BiliPaiNavKey.NativeMusic -> BiliPaiNavEntryContentRole.NATIVE_MUSIC
    is BiliPaiNavKey.Web -> BiliPaiNavEntryContentRole.WEB
    is BiliPaiNavKey.DynamicDetail -> BiliPaiNavEntryContentRole.DYNAMIC_DETAIL
    is BiliPaiNavKey.CommentDetail -> BiliPaiNavEntryContentRole.COMMENT_DETAIL
    is BiliPaiNavKey.ArticleCollection -> BiliPaiNavEntryContentRole.ARTICLE_COLLECTION
    is BiliPaiNavKey.ArticleDetail -> BiliPaiNavEntryContentRole.ARTICLE_DETAIL
    is BiliPaiNavKey.SubscriptionArticle -> BiliPaiNavEntryContentRole.SUBSCRIPTION_ARTICLE
    is BiliPaiNavKey.Live -> BiliPaiNavEntryContentRole.LIVE
    is BiliPaiNavKey.BangumiDetail -> BiliPaiNavEntryContentRole.BANGUMI_DETAIL
    is BiliPaiNavKey.BangumiReview -> BiliPaiNavEntryContentRole.BANGUMI_REVIEW
    else -> null
}

/** A translucent destination must never composite over a retained player/detail page. */
internal fun shouldUseOpaqueVideoChildBackground(
    key: BiliPaiNavKey,
    backStack: List<BiliPaiNavKey>,
): Boolean = backStack.takeWhile { it != key }.any { it is BiliPaiNavKey.VideoDetail }
