package com.android.purebilibili.navigation3

internal enum class FreeDragHorizontalSwipeMode {
    NONE,
    START_TO_END,
    BIDIRECTIONAL,
}

internal enum class PageFreeDragCategory {
    /** 播放器页（视频/直播/番剧）由页面自身上报播放器底边与动态开关。 */
    MEDIA_PLAYER_MANAGED,
    /** 听视频/音乐类页面：禁用横滑避让进度条与切歌，允许非控件区下拉收起。 */
    AUDIO_PULL_DOWN,
    /** 带底部输入栏或操作栏的会话/正文详情页：单向顺手横滑，关闭底部上滑与下拉。 */
    BOTTOM_INPUT_DETAIL,
    /** 多标签/横向混排浏览页：单向顺手横滑（配合边界嵌套滚动），关闭下拉避让刷新/封面拉伸。 */
    MULTI_TAB_BROWSE,
    /** 普通纵向列表与设置子页：单向顺手横滑（子组件滑块等消费时自动让出），关闭底部上滑与下拉。 */
    VERTICAL_LIST_OR_SETTINGS,
    /** 强手势画布/WebView/表单编辑/全屏流/根页：关闭内容区自由拖拽，仅走系统边缘预测返回。 */
    EDGE_ONLY,
}

internal data class PageFreeDragPolicy(
    val category: PageFreeDragCategory,
    val enabled: Boolean,
    val managedByPage: Boolean = false,
    val horizontalSwipeMode: FreeDragHorizontalSwipeMode = FreeDragHorizontalSwipeMode.NONE,
    val allowPullDown: Boolean = false,
    val allowBottomSwipeUp: Boolean = false,
    val allowFullScreenSwipeBack: Boolean = false,
) {
    val allowHorizontalSwipe: Boolean
        get() = horizontalSwipeMode != FreeDragHorizontalSwipeMode.NONE
}

internal fun resolvePageFreeDragPolicy(key: BiliPaiNavKey?): PageFreeDragPolicy = when (key) {
    null,
    BiliPaiNavKey.MainHost,
    BiliPaiNavKey.Home,
    BiliPaiNavKey.ListenVideo,
    BiliPaiNavKey.Dynamic,
    BiliPaiNavKey.Onboarding,
    BiliPaiNavKey.Login,
    BiliPaiNavKey.ProfileAccountEdit,
    BiliPaiNavKey.SpacePrivacySettings,
    BiliPaiNavKey.WebDavBackup,
    BiliPaiNavKey.PersonalRecap,
    BiliPaiNavKey.PerformanceHistory,
    BiliPaiNavKey.SettingsShare,
    is BiliPaiNavKey.JsonPluginEditor,
    is BiliPaiNavKey.Story,
    is BiliPaiNavKey.ExternalMedia,
    is BiliPaiNavKey.OfflineVideoPlayer,
    is BiliPaiNavKey.Web,
    is BiliPaiNavKey.Unknown,
    -> PageFreeDragPolicy(
        category = PageFreeDragCategory.EDGE_ONLY,
        enabled = false,
        allowFullScreenSwipeBack = false,
    )

    is BiliPaiNavKey.VideoDetail,
    is BiliPaiNavKey.Live,
    is BiliPaiNavKey.BangumiPlayer,
    -> PageFreeDragPolicy(
        category = PageFreeDragCategory.MEDIA_PLAYER_MANAGED,
        enabled = true,
        managedByPage = true,
        horizontalSwipeMode = FreeDragHorizontalSwipeMode.BIDIRECTIONAL,
        allowPullDown = true,
        allowBottomSwipeUp = true,
        allowFullScreenSwipeBack = false,
    )

    is BiliPaiNavKey.AudioMode,
    is BiliPaiNavKey.NativeMusic,
    is BiliPaiNavKey.MusicDetail,
    -> PageFreeDragPolicy(
        category = PageFreeDragCategory.AUDIO_PULL_DOWN,
        enabled = true,
        horizontalSwipeMode = FreeDragHorizontalSwipeMode.NONE,
        allowPullDown = true,
        allowBottomSwipeUp = false,
        allowFullScreenSwipeBack = false,
    )

    is BiliPaiNavKey.Chat,
    is BiliPaiNavKey.DynamicDetail,
    is BiliPaiNavKey.CommentDetail,
    is BiliPaiNavKey.ArticleDetail,
    is BiliPaiNavKey.SubscriptionArticle,
    -> PageFreeDragPolicy(
        category = PageFreeDragCategory.BOTTOM_INPUT_DETAIL,
        enabled = true,
        horizontalSwipeMode = FreeDragHorizontalSwipeMode.START_TO_END,
        allowPullDown = false,
        allowBottomSwipeUp = false,
        allowFullScreenSwipeBack = true,
    )

    is BiliPaiNavKey.Space,
    is BiliPaiNavKey.Search,
    BiliPaiNavKey.Favorite,
    BiliPaiNavKey.History,
    BiliPaiNavKey.LiveList,
    BiliPaiNavKey.LiveArea,
    is BiliPaiNavKey.LiveAreaDetail,
    BiliPaiNavKey.LiveMatch,
    BiliPaiNavKey.LiveFollowing,
    is BiliPaiNavKey.Bangumi,
    is BiliPaiNavKey.BangumiDetail,
    BiliPaiNavKey.Profile,
    is BiliPaiNavKey.Following,
    is BiliPaiNavKey.TopicDetail,
    is BiliPaiNavKey.Category,
    BiliPaiNavKey.Partition,
    is BiliPaiNavKey.JsPluginContent,
    is BiliPaiNavKey.BpxChannel,
    BiliPaiNavKey.Inbox,
    -> PageFreeDragPolicy(
        category = PageFreeDragCategory.MULTI_TAB_BROWSE,
        enabled = true,
        horizontalSwipeMode = FreeDragHorizontalSwipeMode.START_TO_END,
        allowPullDown = false,
        allowBottomSwipeUp = false,
        allowFullScreenSwipeBack = true,
    )

    BiliPaiNavKey.Settings,
    is BiliPaiNavKey.SettingsCategory,
    is BiliPaiNavKey.SettingsSection,
    BiliPaiNavKey.SettingsAssistant,
    BiliPaiNavKey.SettingsSearch,
    BiliPaiNavKey.ProcessMemory,
    BiliPaiNavKey.OpenSourceLicenses,
    BiliPaiNavKey.AppearanceSettings,
    BiliPaiNavKey.HomeSettings,
    BiliPaiNavKey.IconSettings,
    BiliPaiNavKey.ThemeSkins,
    BiliPaiNavKey.AnimationSettings,
    BiliPaiNavKey.PlaybackSettings,
    BiliPaiNavKey.PermissionSettings,
    BiliPaiNavKey.LoginActivitySettings,
    BiliPaiNavKey.MessageNotificationSettings,
    BiliPaiNavKey.CustomPushSettings,
    is BiliPaiNavKey.PluginsSettings,
    is BiliPaiNavKey.BuiltinPluginSettings,
    BiliPaiNavKey.PluginSkinCatalog,
    BiliPaiNavKey.ContentFilterHistory,
    BiliPaiNavKey.BottomBarSettings,
    BiliPaiNavKey.TipsSettings,
    BiliPaiNavKey.KeyboardShortcutsSettings,
    BiliPaiNavKey.GamepadControlSettings,
    BiliPaiNavKey.BlockedListSettings,
    BiliPaiNavKey.CommentFraudHistorySettings,
    BiliPaiNavKey.SearchTrending,
    is BiliPaiNavKey.AccountLedger,
    is BiliPaiNavKey.AicuQuery,
    is BiliPaiNavKey.PersonalRecapUps,
    is BiliPaiNavKey.HistorySearch,
    is BiliPaiNavKey.FavoritePgc,
    BiliPaiNavKey.FavoriteSubscribed,
    BiliPaiNavKey.Subscriptions,
    is BiliPaiNavKey.FavoriteSearch,
    is BiliPaiNavKey.LikedVideos,
    BiliPaiNavKey.WatchLater,
    is BiliPaiNavKey.WatchLaterSearch,
    BiliPaiNavKey.DownloadList,
    BiliPaiNavKey.LiveSearch,
    BiliPaiNavKey.ReplyMe,
    BiliPaiNavKey.AtMe,
    BiliPaiNavKey.LikeMe,
    BiliPaiNavKey.SystemNotice,
    is BiliPaiNavKey.UpowerRank,
    BiliPaiNavKey.UpowerRank.Companion,
    is BiliPaiNavKey.MemberGuard,
    BiliPaiNavKey.MemberGuard.Companion,
    is BiliPaiNavKey.MatchInfo,
    is BiliPaiNavKey.SeasonSeriesDetail,
    is BiliPaiNavKey.WeeklySeries,
    is BiliPaiNavKey.BgmDetail,
    is BiliPaiNavKey.ArticleCollection,
    is BiliPaiNavKey.SpaceWebVideos,
    is BiliPaiNavKey.BangumiReview,
    -> PageFreeDragPolicy(
        category = PageFreeDragCategory.VERTICAL_LIST_OR_SETTINGS,
        enabled = true,
        horizontalSwipeMode = FreeDragHorizontalSwipeMode.START_TO_END,
        allowPullDown = false,
        allowBottomSwipeUp = false,
        allowFullScreenSwipeBack = true,
    )
}

internal fun shouldAllowFullScreenSwipeBackForKey(key: BiliPaiNavKey?): Boolean =
    resolvePageFreeDragPolicy(key).allowFullScreenSwipeBack
