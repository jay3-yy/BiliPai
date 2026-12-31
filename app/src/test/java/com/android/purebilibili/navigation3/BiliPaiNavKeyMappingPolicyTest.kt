package com.android.purebilibili.navigation3

import com.android.purebilibili.navigation.ScreenRoutes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class BiliPaiNavKeyMappingPolicyTest {
    @Test
    fun dynamicFolderAndWebLinkKeepDistinctNavigationTargets() {
        val url = "https://www.bilibili.com/medialist/detail/ml123"
        val folder = resolveDynamicCollectionTarget(123L, 45L, "收藏", url)
        assertEquals(BiliPaiNavKey.SeasonSeriesDetail("favorite", 123L, 45L, "收藏"), folder)
        assertEquals(BiliPaiNavKey.Web(url, "收藏"), resolveDynamicCollectionTarget(0L, 45L, "收藏", url))
        assertEquals(null, resolveDynamicCollectionTarget(0L, 45L, "", ""))
    }

    @Test
    fun pluginCenterSubpagesRestoreTheirOwnDestinationAndContainerSource() {
        val owner = BiliPaiNavKey.PluginsSettings()
        val targets = listOf(
            BiliPaiNavKey.BuiltinPluginSettings("过滤 + 内容"),
            BiliPaiNavKey.JsonPluginEditor(),
            BiliPaiNavKey.JsonPluginEditor("规则/a"),
            BiliPaiNavKey.PluginSkinCatalog,
        )
        for (target in targets) {
            assertEquals(target, legacyRouteToBiliPaiNavKey(target.toLegacyRoute()))
            assertEquals(BiliPaiNavEntryContentRole.PLUGIN_CENTER_DETAIL, resolveBiliPaiNavEntryContentRole(target))
            assertTrue(isSettingsContainerBoundary(true, listOf(owner, target), target, owner))
        }
    }

    @Test
    fun webUploadsRestoreOwnerAndCurrentCollectionWithoutBecomingAWebPage() {
        listOf(
            BiliPaiNavKey.SpaceWebVideos(42L, "UP + 空间 & 100%"),
            BiliPaiNavKey.SpaceWebVideos(42L, "UP", "season", 123L),
            BiliPaiNavKey.SpaceWebVideos(42L, "UP", "series", 456L),
        ).forEach { key ->
            assertEquals(key, legacyRouteToBiliPaiNavKey(key.toLegacyRoute()))
            assertEquals(BiliPaiNavEntryContentRole.SPACE_WEB_VIDEOS, resolveBiliPaiNavEntryContentRole(key))
        }
    }

    @Test
    fun profileAccountEditorHasItsOwnRestorableDestination() {
        assertEquals(BiliPaiNavKey.ProfileAccountEdit, legacyRouteToBiliPaiNavKey(BiliPaiNavKey.ProfileAccountEdit.toLegacyRoute()))
        assertNotEquals(BiliPaiNavKey.Profile.toLegacyRoute(), BiliPaiNavKey.ProfileAccountEdit.toLegacyRoute())
        assertEquals(BiliPaiNavEntryContentRole.PROFILE, resolveBiliPaiNavEntryContentRole(BiliPaiNavKey.ProfileAccountEdit))
    }

    @Test
    fun dynamicCommentEntryAndReplyLocationSurviveRouteRestoration() {
        listOf(
            BiliPaiNavKey.DynamicDetail("123"),
            BiliPaiNavKey.DynamicDetail("123", openComments = true),
            BiliPaiNavKey.DynamicDetail("123", 456L, 789L, openComments = true),
            BiliPaiNavKey.DynamicDetail("123", 456L, 789L),
        ).forEach { key ->
            assertEquals(key, legacyRouteToBiliPaiNavKey(key.toLegacyRoute()))
            assertEquals(
                key,
                legacyRouteToBiliPaiNavKey(ScreenRoutes.DynamicDetail.createRoute(
                    dynamicId = key.dynamicId,
                    commentRootRpid = key.commentRootRpid,
                    commentTargetRpid = key.commentTargetRpid,
                    openComments = key.openComments,
                )),
            )
        }
        assertEquals(BiliPaiNavKey.DynamicDetail("123"), legacyRouteToBiliPaiNavKey("dynamic_detail/123"))
        assertEquals(
            BiliPaiNavKey.DynamicDetail("123"),
            legacyRouteToBiliPaiNavKey("dynamic_detail/123?openComments=false"),
        )
    }

    @Test
    fun articleCommentLocationSurvivesRouteRestoration() {
        val key = BiliPaiNavKey.ArticleDetail(123L, "专栏 & 评论", 456L, 789L)
        assertEquals(key, legacyRouteToBiliPaiNavKey(key.toLegacyRoute()))
        assertEquals(BiliPaiNavKey.ArticleDetail(123L), legacyRouteToBiliPaiNavKey("article/123?title="))
    }

    @Test
    fun liveMatchesRestoreIntoNativeScheduleDestination() {
        assertEquals(ScreenRoutes.LiveMatch.route, BiliPaiNavKey.LiveMatch.toLegacyRoute())
        assertEquals(BiliPaiNavKey.LiveMatch, legacyRouteToBiliPaiNavKey("live_match"))
        assertEquals(BiliPaiNavEntryContentRole.LIVE_MATCH, resolveBiliPaiNavEntryContentRole(BiliPaiNavKey.LiveMatch))
    }

    @Test
    fun settingsCategoryLegacyRouteRestoresCategoryKey() {
        val animationKey = legacyRouteToBiliPaiNavKey("settings_category/ANIMATION_HAPTICS")
        assertEquals(
            BiliPaiNavKey.SettingsCategory(com.android.purebilibili.feature.settings.SettingsRootCategory.ANIMATION_HAPTICS),
            animationKey,
        )
    }

    @Test
    fun audioCollectionKeysPreserveSourceAndTitleAcrossRouteRestoration() {
        for (key in listOf(
            BiliPaiNavKey.AudioMode(collectionMediaId = 42L, collectionTitle = "默认收藏夹 + 100% & 音乐"),
            BiliPaiNavKey.AudioMode(collectionSeasonId = 81L, collectionTitle = "专辑"),
        )) {
            assertEquals(key, legacyRouteToBiliPaiNavKey(key.toLegacyRoute()))
            assertEquals(BiliPaiNavEntryContentRole.AUDIO_MODE, resolveBiliPaiNavEntryContentRole(key))
        }
    }

    @Test
    fun weeklySeriesKeysPreservePeriodAcrossRouteRestoration() {
        for (key in listOf(BiliPaiNavKey.WeeklySeries(), BiliPaiNavKey.WeeklySeries(133))) {
            assertEquals(key, legacyRouteToBiliPaiNavKey(key.toLegacyRoute()))
            assertEquals(BiliPaiNavEntryContentRole.WEEKLY_SERIES, resolveBiliPaiNavEntryContentRole(key))
        }
    }

    @Test
    fun personalListSearchKeysRoundTripThroughLegacyRoutes() {
        val keys = listOf(
            BiliPaiNavKey.HistorySearch("猫 咪"),
            BiliPaiNavKey.FavoriteSubscribed,
            BiliPaiNavKey.FavoriteSearch(
                "Compose",
                com.android.purebilibili.data.model.response.FavoriteSearchScope.ALL_VIDEO_FOLDERS,
            ),
            BiliPaiNavKey.FavoriteSearch(query = "教程 + 合集", subscribed = true),
            BiliPaiNavKey.WatchLaterSearch("稍后"),
        )

        keys.forEach { key -> assertEquals(key, legacyRouteToBiliPaiNavKey(key.toLegacyRoute())) }
    }

    @Test
    fun pgcFavoritesRestoreTheCategoryAndKeepTheirOriginOnBack() {
        val home = listOf(BiliPaiNavKey.MainHost)
        val hub = home + BiliPaiNavKey.Bangumi(initialType = 2)
        for (origin in listOf(home, hub)) {
            for (cinema in listOf(false, true)) {
                val key = BiliPaiNavKey.FavoritePgc(cinema = cinema)
                assertEquals(key, legacyRouteToBiliPaiNavKey(key.toLegacyRoute()))
                assertEquals(BiliPaiNavEntryContentRole.FAVORITE, resolveBiliPaiNavEntryContentRole(key))
                assertTrue(isCardReturnTargetNavKey(key))
                assertEquals(origin, popBiliPaiNavKey(pushBiliPaiNavKey(origin, key)))
            }
        }
        assertEquals(BiliPaiNavKey.Favorite, legacyRouteToBiliPaiNavKey(ScreenRoutes.Favorite.route))
    }

    @Test
    fun `navigation state keys distinguish detail sessions for the same video`() {
        val first = BiliPaiNavKey.VideoDetail(
            bvid = "BV1",
            cid = 1L,
            coverUrl = "",
            sourceRoute = "home",
            openId = 101L,
        )
        val second = first.copy(openId = 102L)

        assertEquals(resolveNavigation3SaveableStateKey(first), resolveNavigation3SaveableStateKey(first))
        assertNotEquals(resolveNavigation3SaveableStateKey(first), resolveNavigation3SaveableStateKey(second))
    }

    @Test
    fun `removed navigation state keys evict popped detail sessions only`() {
        val first = BiliPaiNavKey.VideoDetail(
            bvid = "BV1first",
            cid = 1L,
            coverUrl = "",
            openId = 101L,
        )
        val second = BiliPaiNavKey.VideoDetail(
            bvid = "BV1second",
            cid = 2L,
            coverUrl = "",
            openId = 102L,
        )

        assertEquals(
            setOf(resolveNavigation3SaveableStateKey(second)),
            resolveRemovedNavigation3SaveableStateKeys(
                currentStack = listOf(BiliPaiNavKey.MainHost, first, second),
                replacementStack = listOf(BiliPaiNavKey.MainHost, first),
            ),
        )
    }

    @Test
    fun `navigation state eviction keeps a key retained elsewhere in replacement stack`() {
        val duplicateSearchStack = listOf(
            BiliPaiNavKey.MainHost,
            BiliPaiNavKey.Search(),
            BiliPaiNavKey.Search(),
        )

        assertEquals(
            emptySet(),
            resolveRemovedNavigation3SaveableStateKeys(
                currentStack = duplicateSearchStack,
                replacementStack = duplicateSearchStack.dropLast(1),
            ),
        )
    }

    @Test
    fun topLevelRoutes_mapToNavigation3Keys() {
        assertEquals(BiliPaiNavKey.MainHost, legacyRouteToBiliPaiNavKey("main_host"))
        assertEquals(BiliPaiNavKey.Home, legacyRouteToBiliPaiNavKey(ScreenRoutes.Home.route))
        assertEquals(BiliPaiNavKey.Dynamic, legacyRouteToBiliPaiNavKey(ScreenRoutes.Dynamic.route))
        assertEquals(BiliPaiNavKey.Search(), legacyRouteToBiliPaiNavKey(ScreenRoutes.Search.route))
        assertEquals(BiliPaiNavKey.Profile, legacyRouteToBiliPaiNavKey(ScreenRoutes.Profile.route))
    }

    @Test
    fun videoRoute_preservesNavigationArguments() {
        val route = "video/BV1xx411c7mD?cid=123&cover=https%3A%2F%2Fexample.com%2Fcover.jpg" +
            "&startAudio=true&autoPortrait=true&fullscreen=true&resumePositionMs=456&commentRootRpid=789&commentTargetRpid=790"

        val key = assertIs<BiliPaiNavKey.VideoDetail>(legacyRouteToBiliPaiNavKey(route))

        assertEquals("BV1xx411c7mD", key.bvid)
        assertEquals(123L, key.cid)
        assertEquals("https://example.com/cover.jpg", key.coverUrl)
        assertEquals(true, key.startAudio)
        assertEquals(true, key.autoPortrait)
        assertEquals(true, key.fullscreen)
        assertEquals(456L, key.resumePositionMs)
        assertEquals(789L, key.commentRootRpid)
        assertEquals(790L, key.commentTargetRpid)
    }

    @Test
    fun videoRoute_preservesInitialVerticalHint() {
        val route = "video/BV1vertical?cid=123&cover=https%3A%2F%2Fexample.com%2Fcover.jpg" +
            "&startAudio=false&autoPortrait=true&fullscreen=false&resumePositionMs=0" +
            "&commentRootRpid=0&commentTargetRpid=0&initialVertical=true"

        val key = assertIs<BiliPaiNavKey.VideoDetail>(legacyRouteToBiliPaiNavKey(route))

        assertEquals(true, key.initialVertical)
    }

    @Test
    fun dynamicDetailRoute_preservesCommentArguments() {
        val route = ScreenRoutes.DynamicDetail.createRoute(
            dynamicId = "1073543151725051921",
            commentRootRpid = 265141324256L,
            commentTargetRpid = 265141324257L
        )

        val key = assertIs<BiliPaiNavKey.DynamicDetail>(legacyRouteToBiliPaiNavKey(route))

        assertEquals("1073543151725051921", key.dynamicId)
        assertEquals(265141324256L, key.commentRootRpid)
        assertEquals(265141324257L, key.commentTargetRpid)
        assertEquals(route, key.toLegacyRoute())
    }

    @Test
    fun navKey_roundTripsToLegacyRouteForCurrentBridge() {
        val key = BiliPaiNavKey.Space(mid = 42L)

        assertEquals(ScreenRoutes.Space.createRoute(42L), key.toLegacyRoute())
        assertEquals(key, legacyRouteToBiliPaiNavKey(key.toLegacyRoute()))
    }

    @Test
    fun bangumiMediaRoute_roundTripsMediaId() {
        val key = BiliPaiNavKey.BangumiDetail(seasonId = 0L, mediaId = 28237119L)

        assertEquals(key, legacyRouteToBiliPaiNavKey(key.toLegacyRoute()))
    }

    @Test
    fun spaceRoute_preservesVideoLocateTarget() {
        val key = BiliPaiNavKey.Space(mid = 42L, targetBvid = "BV1abc?x")

        assertEquals(key, legacyRouteToBiliPaiNavKey(key.toLegacyRoute()))
    }

    @Test
    fun settingsSecondaryRoutes_mapToNavigation3Keys() {
        assertEquals(BiliPaiNavKey.OpenSourceLicenses, legacyRouteToBiliPaiNavKey(ScreenRoutes.OpenSourceLicenses.route))
        assertEquals(BiliPaiNavKey.AppearanceSettings, legacyRouteToBiliPaiNavKey(ScreenRoutes.AppearanceSettings.route))
        assertEquals(BiliPaiNavKey.HomeSettings, legacyRouteToBiliPaiNavKey(ScreenRoutes.HomeSettings.route))
        assertEquals(BiliPaiNavKey.IconSettings, legacyRouteToBiliPaiNavKey(ScreenRoutes.IconSettings.route))
        assertEquals(BiliPaiNavKey.AnimationSettings, legacyRouteToBiliPaiNavKey(ScreenRoutes.AnimationSettings.route))
        assertEquals(BiliPaiNavKey.PlaybackSettings, legacyRouteToBiliPaiNavKey(ScreenRoutes.PlaybackSettings.route))
        assertEquals(BiliPaiNavKey.PermissionSettings, legacyRouteToBiliPaiNavKey(ScreenRoutes.PermissionSettings.route))
        val messageNotificationKey = BiliPaiNavKey.MessageNotificationSettings
        assertEquals(ScreenRoutes.MessageNotificationSettings.route, messageNotificationKey.toLegacyRoute())
        assertEquals(messageNotificationKey, legacyRouteToBiliPaiNavKey(messageNotificationKey.toLegacyRoute()))
        assertEquals(BiliPaiNavKey.PluginsSettings(), legacyRouteToBiliPaiNavKey(ScreenRoutes.PluginsSettings.createRoute()))
        val pluginImportRoute = "plugins_settings?importUrl=https%3A%2F%2Fexample.com%2Fa.bpplugin"
        assertEquals(
            BiliPaiNavKey.PluginsSettings(importUrl = "https://example.com/a.bpplugin"),
            legacyRouteToBiliPaiNavKey(pluginImportRoute)
        )
        assertEquals(BiliPaiNavKey.BottomBarSettings, legacyRouteToBiliPaiNavKey(ScreenRoutes.BottomBarSettings.route))
        assertEquals(BiliPaiNavKey.SettingsShare, legacyRouteToBiliPaiNavKey(ScreenRoutes.SettingsShare.route))
        assertEquals(BiliPaiNavKey.WebDavBackup, legacyRouteToBiliPaiNavKey(ScreenRoutes.WebDavBackup.route))
        assertEquals(BiliPaiNavKey.TipsSettings, legacyRouteToBiliPaiNavKey(ScreenRoutes.TipsSettings.route))
        assertEquals(
            BiliPaiNavKey.KeyboardShortcutsSettings,
            legacyRouteToBiliPaiNavKey(ScreenRoutes.KeyboardShortcutsSettings.route)
        )
        assertEquals(
            BiliPaiNavKey.GamepadControlSettings,
            legacyRouteToBiliPaiNavKey(ScreenRoutes.GamepadControlSettings.route)
        )
        assertEquals(
            BiliPaiNavKey.BlockedListSettings,
            legacyRouteToBiliPaiNavKey(ScreenRoutes.BlockedListSettings.route)
        )
        assertEquals(
            BiliPaiNavKey.CommentFraudHistorySettings,
            legacyRouteToBiliPaiNavKey(ScreenRoutes.CommentFraudHistorySettings.route)
        )
    }

    @Test
    fun jsPluginRoutes_roundTripWithCompactIdentifiersOnly() {
        val contentKey = BiliPaiNavKey.JsPluginContent(pluginId = "live.tv")
        val mediaKey = BiliPaiNavKey.ExternalMedia(launchId = "launch-123")

        assertEquals("js_plugin/live.tv", contentKey.toLegacyRoute())
        assertEquals(contentKey, legacyRouteToBiliPaiNavKey(contentKey.toLegacyRoute()))
        assertEquals("external_media/launch-123", mediaKey.toLegacyRoute())
        assertEquals(mediaKey, legacyRouteToBiliPaiNavKey(mediaKey.toLegacyRoute()))
    }

    @Test
    fun liveSecondaryRoutes_mapToNavigation3Keys() {
        assertEquals(BiliPaiNavKey.LiveList, legacyRouteToBiliPaiNavKey(ScreenRoutes.LiveList.route))
        assertEquals(BiliPaiNavKey.LiveSearch, legacyRouteToBiliPaiNavKey(ScreenRoutes.LiveSearch.route))
        assertEquals(BiliPaiNavKey.LiveArea, legacyRouteToBiliPaiNavKey(ScreenRoutes.LiveArea.route))
        val liveAreaDetailRoute = "live_area_detail/1/2?title=%E7%BD%91%E6%B8%B8"
        assertEquals(
            BiliPaiNavKey.LiveAreaDetail(parentAreaId = 1, areaId = 2, title = "网游"),
            legacyRouteToBiliPaiNavKey(liveAreaDetailRoute)
        )
        assertEquals(BiliPaiNavKey.LiveFollowing, legacyRouteToBiliPaiNavKey(ScreenRoutes.LiveFollowing.route))
    }

    @Test
    fun messageRoutes_mapToNavigation3Keys() {
        assertEquals(BiliPaiNavKey.Inbox, legacyRouteToBiliPaiNavKey(ScreenRoutes.Inbox.route))
        assertEquals(BiliPaiNavKey.ReplyMe, legacyRouteToBiliPaiNavKey(ScreenRoutes.ReplyMe.route))
        assertEquals(BiliPaiNavKey.AtMe, legacyRouteToBiliPaiNavKey(ScreenRoutes.AtMe.route))
        assertEquals(BiliPaiNavKey.LikeMe, legacyRouteToBiliPaiNavKey(ScreenRoutes.LikeMe.route))
        assertEquals(BiliPaiNavKey.SystemNotice, legacyRouteToBiliPaiNavKey(ScreenRoutes.SystemNotice.route))
        assertEquals(
            BiliPaiNavKey.Chat(talkerId = 42L, sessionType = 1, userName = "测试用户"),
            legacyRouteToBiliPaiNavKey("chat/42/1?name=%E6%B5%8B%E8%AF%95%E7%94%A8%E6%88%B7")
        )
        assertEquals(
            BiliPaiNavKey.Chat(talkerId = 42L, sessionType = 1, userName = "测试 用户+号"),
            legacyRouteToBiliPaiNavKey(ScreenRoutes.Chat.createRoute(42L, 1, "测试 用户+号"))
        )
    }

    @Test
    fun standaloneUtilityRoutes_mapToNavigation3Keys() {
        assertEquals(BiliPaiNavKey.Onboarding, legacyRouteToBiliPaiNavKey(ScreenRoutes.Onboarding.route))
        assertEquals(BiliPaiNavKey.Following(42L), legacyRouteToBiliPaiNavKey(ScreenRoutes.Following.createRoute(42L)))
        assertEquals(BiliPaiNavKey.DownloadList, legacyRouteToBiliPaiNavKey(ScreenRoutes.DownloadList.route))
        assertEquals(
            BiliPaiNavKey.OfflineVideoPlayer("task-1"),
            legacyRouteToBiliPaiNavKey("offline_video/task-1")
        )
    }

    @Test
    fun contentMediaRoutes_mapToNavigation3Keys() {
        assertEquals(BiliPaiNavKey.SearchTrending, legacyRouteToBiliPaiNavKey(ScreenRoutes.SearchTrending.route))
        assertEquals(BiliPaiNavKey.TopicDetail(42L), legacyRouteToBiliPaiNavKey(ScreenRoutes.TopicDetail.createRoute(42L)))
        assertEquals(
            BiliPaiNavKey.SeasonSeriesDetail("season", 1L, 2L, "合集", "UP主"),
            legacyRouteToBiliPaiNavKey("season_series_detail/season/1?mid=2&title=%E5%90%88%E9%9B%86&ownerName=UP%E4%B8%BB")
        )
        assertEquals(BiliPaiNavKey.Bangumi(initialType = 2), legacyRouteToBiliPaiNavKey(ScreenRoutes.Bangumi.createRoute(2)))
        assertEquals(
            BiliPaiNavKey.BangumiReview(mediaId = 88L, title = "点评"),
            legacyRouteToBiliPaiNavKey(ScreenRoutes.BangumiReview.createRoute(88L, "点评"))
        )
        assertEquals(
            BiliPaiNavKey.BangumiPlayer(seasonId = 1L, epId = 2L, resumePositionMs = 3000L),
            legacyRouteToBiliPaiNavKey(ScreenRoutes.BangumiPlayer.createRoute(1L, 2L, 3000L))
        )
        assertEquals(BiliPaiNavKey.MusicDetail(100L), legacyRouteToBiliPaiNavKey(ScreenRoutes.MusicDetail.createRoute(100L)))
        assertEquals(
            BiliPaiNavKey.NativeMusic(title = "背景音乐", bvid = "BV1", cid = 3L),
            legacyRouteToBiliPaiNavKey("native_music?title=%E8%83%8C%E6%99%AF%E9%9F%B3%E4%B9%90&bvid=BV1&cid=3")
        )
    }

    @Test
    fun notificationDynamicVideoRoute_reachesVideoDetailDestination() {
        val route = ScreenRoutes.VideoPlayer.createRoute(
            bvid = "BV1xx411c7mD",
            cid = 7L,
            commentRootRpid = 11L,
            commentTargetRpid = 22L
        )

        val key = assertIs<BiliPaiNavKey.VideoDetail>(legacyRouteToBiliPaiNavKey(route))

        assertEquals("BV1xx411c7mD", key.bvid)
        assertEquals(7L, key.cid)
        assertEquals(11L, key.commentRootRpid)
        assertEquals(22L, key.commentTargetRpid)
    }

    @Test
    fun commentDetailRoute_roundTripsThroughLegacyRoute() {
        val key = BiliPaiNavKey.CommentDetail(
            oid = 12345L,
            rootId = 67890L,
            targetId = 11111L,
            type = 1,
            enterUri = "bilibili://video/12345"
        )
        val route = key.toLegacyRoute()
        assertEquals(key, legacyRouteToBiliPaiNavKey(route))
    }

    @Test
    fun cardReturnTargets_matchExistingSharedElementDestinations() {
        assertEquals(true, isCardReturnTargetNavKey(BiliPaiNavKey.MainHost))
        assertEquals(true, isCardReturnTargetNavKey(BiliPaiNavKey.Home))
        assertEquals(true, isCardReturnTargetNavKey(BiliPaiNavKey.Search()))
        assertEquals(true, isCardReturnTargetNavKey(BiliPaiNavKey.Space(42L)))
        assertEquals(true, isCardReturnTargetNavKey(BiliPaiNavKey.LikedVideos()))
        assertEquals(
            true,
            isCardReturnTargetNavKey(
                BiliPaiNavKey.SeasonSeriesDetail(type = "series", id = 1L, mid = 2L)
            )
        )
        assertEquals(false, isCardReturnTargetNavKey(BiliPaiNavKey.VideoDetail("BV1")))
        assertEquals(false, isCardReturnTargetNavKey(BiliPaiNavKey.Settings))
    }

    @Test
    fun audioNowPlayingBarExpandRoutePreservesPlayPauseState() {
        assertEquals(
            true,
            com.android.purebilibili.navigation.resolveAudioNowPlayingBarExpandAutoPlay(
                isPlaying = true,
                playWhenReady = true,
                isPlayerActive = true,
            ),
        )
        assertEquals(
            true,
            com.android.purebilibili.navigation.resolveAudioNowPlayingBarExpandAutoPlay(
                isPlaying = false,
                playWhenReady = true,
                isPlayerActive = true,
            ),
        )
        assertEquals(
            false,
            com.android.purebilibili.navigation.resolveAudioNowPlayingBarExpandAutoPlay(
                isPlaying = false,
                playWhenReady = false,
                isPlayerActive = true,
            ),
        )
        assertEquals(
            false,
            com.android.purebilibili.navigation.resolveAudioNowPlayingBarExpandAutoPlay(
                isPlaying = true,
                playWhenReady = true,
                isPlayerActive = false,
            ),
        )

        val pausedRoute = com.android.purebilibili.navigation.resolveAudioNowPlayingBarExpandRoute(
            opensAudioMode = false,
            bvid = "BV1test123",
            cid = 99L,
            coverUrl = "https://example.com/cover.jpg",
            title = "Paused Video",
            autoPlay = false,
        )
        val pausedKey = assertIs<BiliPaiNavKey.VideoDetail>(legacyRouteToBiliPaiNavKey(pausedRoute))
        assertEquals(false, pausedKey.initialAutoPlay)
        assertEquals(pausedKey, legacyRouteToBiliPaiNavKey(pausedKey.toLegacyRoute()))

        val playingRoute = com.android.purebilibili.navigation.resolveAudioNowPlayingBarExpandRoute(
            opensAudioMode = false,
            bvid = "BV1test123",
            cid = 99L,
            coverUrl = "https://example.com/cover.jpg",
            title = "Playing Video",
            autoPlay = true,
        )
        val playingKey = assertIs<BiliPaiNavKey.VideoDetail>(legacyRouteToBiliPaiNavKey(playingRoute))
        assertEquals(true, playingKey.initialAutoPlay)
        assertEquals(playingKey, legacyRouteToBiliPaiNavKey(playingKey.toLegacyRoute()))

        val defaultKey = BiliPaiNavKey.VideoDetail(bvid = "BV1default", cid = 1L)
        assertEquals(null, defaultKey.initialAutoPlay)
        assertEquals(defaultKey, legacyRouteToBiliPaiNavKey(defaultKey.toLegacyRoute()))
    }
}
