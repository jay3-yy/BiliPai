package com.android.purebilibili.navigation3

import androidx.compose.runtime.Composable
import top.yukonga.miuix.kmp.nav.core.NavEntryBuilder
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransition

private val emptyRouteContent: @Composable (BiliPaiNavKey) -> Unit = {}

// The scene supplies the page content. This registry only selects transition and swipe settings.
internal fun NavEntryBuilder.biliPaiNavEntries(
    swipeBackDirection: NavSwipeDirection,
    settingsBackStack: List<BiliPaiNavKey> = emptyList(),
    settingsPersistentPanes: Boolean = false,
    settingsContainerTransitions: Map<BiliPaiNavKey, NavTransition> = emptyMap(),
    navigationContainerTransitions: Map<BiliPaiNavKey, NavTransition> = emptyMap(),
    settingsContainerTransitionForKey: ((BiliPaiNavKey) -> NavTransition?)? = null,
    navigationContainerTransitionForKey: ((BiliPaiNavKey) -> NavTransition?)? = null,
    videoDetailTransitionForKey: ((BiliPaiNavKey) -> NavTransition?)? = null,
    activeMainHostRoute: String? = null,
    pageTransition: NavTransition,
    predictiveBackExcludedTransition: NavTransition,
    videoCardTransition: NavTransition,
    fullscreenVideoCardTransition: NavTransition,
) {
    val content = emptyRouteContent
    val settingsLookup: (BiliPaiNavKey) -> NavTransition? =
        settingsContainerTransitionForKey ?: { settingsContainerTransitions[it] }
    val navLookup: (BiliPaiNavKey) -> NavTransition? =
        navigationContainerTransitionForKey ?: { navigationContainerTransitions[it] }
    entry<BiliPaiNavKey.MainHost>(swipeDismiss = NavSwipeDirection.None, content = content)
    entry<BiliPaiNavKey.Home>(swipeDismiss = NavSwipeDirection.None, content = content)
    entry<BiliPaiNavKey.ListenVideo>(swipeDismiss = NavSwipeDirection.None, content = content)
    entry<BiliPaiNavKey.Dynamic>(swipeDismiss = NavSwipeDirection.None, content = content)
    // Search owns a bottom-search-slot morph. A generic horizontal swipe would turn the whole
    // destination into a shrinking card and conflict with that spatial relationship.
    sharedControlEntry<BiliPaiNavKey.Search>(navLookup,
        transition = predictiveBackExcludedTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    sharedControlEntry<BiliPaiNavKey.SearchTrending>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.TopicDetail>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.Settings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, navigationContainerTransitionForKey = navLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.SettingsCategory>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.SettingsSection>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.SettingsSearch>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, navigationContainerTransitionForKey = navLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.SettingsAssistant>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, navigationContainerTransitionForKey = navLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.ProcessMemory>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.PerformanceHistory>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.OpenSourceLicenses>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.AppearanceSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.HomeSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.IconSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.ThemeSkins>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.AnimationSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.PlaybackSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.PermissionSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.SpacePrivacySettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.LoginActivitySettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.MessageNotificationSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.CustomPushSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.PluginsSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.BuiltinPluginSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.JsonPluginEditor>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.PluginSkinCatalog>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.ContentFilterHistory>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.JsPluginContent>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup,
        transition = predictiveBackExcludedTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    settingsEntry<BiliPaiNavKey.BpxChannel>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup,
        swipeDismiss = swipeBackDirection,
        content = content,
    )
    settingsEntry<BiliPaiNavKey.ExternalMedia>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup,
        transition = predictiveBackExcludedTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    settingsEntry<BiliPaiNavKey.BottomBarSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.SettingsShare>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.WebDavBackup>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.TipsSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.KeyboardShortcutsSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.GamepadControlSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, navigationContainerTransitionForKey = navLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.BlockedListSettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    settingsEntry<BiliPaiNavKey.CommentFraudHistorySettings>(settingsBackStack, settingsPersistentPanes, activeMainHostRoute, settingsLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.Login>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.Profile>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.ProfileAccountEdit>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.AccountLedger>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.AicuQuery>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.History>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.PersonalRecap>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.PersonalRecapUps>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.HistorySearch>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.Favorite>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.FavoritePgc>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.FavoriteSubscribed>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.Subscriptions>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.FavoriteSearch>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.LikedVideos>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.WatchLater>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.WatchLaterSearch>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    entry<BiliPaiNavKey.Onboarding>(swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.Following>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.UpowerRank>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    entry<BiliPaiNavKey.UpowerRank.Companion>(swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.MemberGuard>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    entry<BiliPaiNavKey.MemberGuard.Companion>(swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.DownloadList>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.OfflineVideoPlayer>(navLookup,
        transition = predictiveBackExcludedTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    sharedControlEntry<BiliPaiNavKey.LiveList>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.LiveSearch>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.LiveArea>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.LiveAreaDetail>(navLookup,
        transition = pageTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    sharedControlEntry<BiliPaiNavKey.LiveMatch>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.MatchInfo>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.LiveFollowing>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.Inbox>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.ReplyMe>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.AtMe>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.LikeMe>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.SystemNotice>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.Chat>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.Partition>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    entry<BiliPaiNavKey.Story>(
        transition = fullscreenVideoCardTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    sharedControlEntry<BiliPaiNavKey.AudioMode>(navLookup,
        transition = predictiveBackExcludedTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    sharedControlEntry<BiliPaiNavKey.SeasonSeriesDetail>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.Bangumi>(navLookup,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    sharedControlEntry<BiliPaiNavKey.BangumiPlayer>(navLookup,
        transition = predictiveBackExcludedTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    sharedControlEntry<BiliPaiNavKey.WeeklySeries>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.BgmDetail>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.MusicDetail>(navLookup,
        transition = predictiveBackExcludedTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    sharedControlEntry<BiliPaiNavKey.NativeMusic>(navLookup,
        transition = predictiveBackExcludedTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    sharedControlEntry<BiliPaiNavKey.VideoDetail>(
        videoDetailTransitionForKey ?: navLookup,
        transition = videoCardTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    sharedControlEntry<BiliPaiNavKey.ArticleCollection>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.ArticleDetail>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.SubscriptionArticle>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.DynamicDetail>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.CommentDetail>(navLookup, swipeDismiss = swipeBackDirection, content = content)
    sharedControlEntry<BiliPaiNavKey.SpaceWebVideos>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.Space>(navLookup,
        transition = pageTransition,
        swipeDismiss = swipeBackDirection, content = content,
    )
    sharedControlEntry<BiliPaiNavKey.Category>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.Live>(navLookup,
        transition = pageTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    sharedControlEntry<BiliPaiNavKey.BangumiDetail>(navLookup,
        transition = pageTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    sharedControlEntry<BiliPaiNavKey.BangumiReview>(navLookup, swipeDismiss = NavSwipeDirection.None, content = content)
    sharedControlEntry<BiliPaiNavKey.Web>(navLookup,
        transition = predictiveBackExcludedTransition,
        swipeDismiss = NavSwipeDirection.None,
        content = content,
    )
    entry<BiliPaiNavKey.Unknown>(swipeDismiss = NavSwipeDirection.None, content = content)
}

/** Entry metadata is retained for departing pages, so pop uses the same boundary as push. */
private inline fun <reified T : BiliPaiNavKey> NavEntryBuilder.settingsEntry(
    backStack: List<BiliPaiNavKey>,
    persistentPanes: Boolean,
    activeMainHostRoute: String?,
    noinline containerTransitionForKey: (BiliPaiNavKey) -> NavTransition?,
    noinline navigationContainerTransitionForKey: (BiliPaiNavKey) -> NavTransition? = { null },
    transition: NavTransition? = null,
    swipeDismiss: NavSwipeDirection,
    noinline content: @Composable (BiliPaiNavKey) -> Unit,
) {
    val index = backStack.indexOfLast { it is T }
    val paneNavigation = index >= 0 && isSettingsPaneNavigation(
        persistentPanes = persistentPanes,
        fromKey = backStack.getOrNull(index - 1),
        toKey = backStack.getOrNull(index),
        activeMainHostRoute = activeMainHostRoute,
    )
    entry<T>(
        transition = if (paneNavigation) SettingsPaneTransition else transition,
        transitionForKey = if (paneNavigation) null else { key ->
            containerTransitionForKey(key) ?: navigationContainerTransitionForKey(key)
        },
        swipeDismiss = swipeDismiss,
        content = content,
    )
}

/** 同类型页面可同时在栈中，共享转场绑定到登记来源的具体页面。 */
private inline fun <reified T : BiliPaiNavKey> NavEntryBuilder.sharedControlEntry(
    noinline transitionForKey: (BiliPaiNavKey) -> NavTransition?,
    transition: NavTransition? = null,
    swipeDismiss: NavSwipeDirection,
    noinline content: @Composable (BiliPaiNavKey) -> Unit,
) {
    entry<T>(
        transition = transition,
        transitionForKey = transitionForKey,
        swipeDismiss = swipeDismiss,
        content = content,
    )
}
