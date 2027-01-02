package com.android.purebilibili.navigation3

import androidx.navigation3.runtime.NavKey
import com.android.purebilibili.feature.home.WallpaperPageZone
import com.android.purebilibili.feature.settings.SettingsRootCategory
import com.android.purebilibili.data.model.response.FavoriteSearchScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator

@Serializable
@JsonClassDiscriminator("nav_key_class")
internal sealed interface BiliPaiNavKey : NavKey {
    val routeBase: String
    val wallpaperZone: WallpaperPageZone

    @Serializable
    data object MainHost : BiliPaiNavKey {
        override val routeBase: String = "main_host"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object Home : BiliPaiNavKey {
        override val routeBase: String = "home"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.HOME
    }

    @Serializable
    data object ListenVideo : BiliPaiNavKey {
        override val routeBase: String = "listen_video"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object Dynamic : BiliPaiNavKey {
        override val routeBase: String = "dynamic"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class Search(
        val keyword: String = "",
        val openId: Long = 0L,
    ) : BiliPaiNavKey {
        override val routeBase: String = "search"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object SearchTrending : BiliPaiNavKey {
        override val routeBase: String = "search_trending"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class TopicDetail(
        val topicId: Long
    ) : BiliPaiNavKey {
        override val routeBase: String = "topic"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object Settings : BiliPaiNavKey {
        override val routeBase: String = "settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class SettingsCategory(
        val category: SettingsRootCategory,
    ) : BiliPaiNavKey {
        override val routeBase: String = "settings_category"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class SettingsSection(
        val detail: com.android.purebilibili.feature.settings.SettingsDetail,
    ) : BiliPaiNavKey {
        override val routeBase: String get() = "settings_section"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object SettingsAssistant : BiliPaiNavKey {
        override val routeBase: String = "settings_assistant"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object SettingsSearch : BiliPaiNavKey {
        override val routeBase: String = "settings_search"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object ProcessMemory : BiliPaiNavKey {
        override val routeBase: String = "process_memory"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object PerformanceHistory : BiliPaiNavKey {
        override val routeBase: String = "performance_history"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object OpenSourceLicenses : BiliPaiNavKey {
        override val routeBase: String = "open_source_licenses"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object AppearanceSettings : BiliPaiNavKey {
        override val routeBase: String = "appearance_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object HomeSettings : BiliPaiNavKey {
        override val routeBase: String = "home_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object IconSettings : BiliPaiNavKey {
        override val routeBase: String = "icon_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object ThemeSkins : BiliPaiNavKey {
        override val routeBase: String = "theme_skins"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object AnimationSettings : BiliPaiNavKey {
        override val routeBase: String = "animation_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object PlaybackSettings : BiliPaiNavKey {
        override val routeBase: String = "playback_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object PermissionSettings : BiliPaiNavKey {
        override val routeBase: String = "permission_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }
    @Serializable
    data object SpacePrivacySettings : BiliPaiNavKey {
        override val routeBase: String = "space_privacy_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }
    @Serializable
    data object LoginActivitySettings : BiliPaiNavKey {
        override val routeBase: String = "login_activity_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }
    @Serializable
    data object MessageNotificationSettings : BiliPaiNavKey {
        override val routeBase: String = "message_notification_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object CustomPushSettings : BiliPaiNavKey {
        override val routeBase: String = "custom_push_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class PluginsSettings(
        val importUrl: String? = null
    ) : BiliPaiNavKey {
        override val routeBase: String = "plugins_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class BuiltinPluginSettings(val pluginId: String) : BiliPaiNavKey {
        override val routeBase: String = "builtin_plugin_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class JsonPluginEditor(val pluginId: String? = null) : BiliPaiNavKey {
        override val routeBase: String = "json_plugin_editor"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object PluginSkinCatalog : BiliPaiNavKey {
        override val routeBase: String = "plugin_skin_catalog"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object ContentFilterHistory : BiliPaiNavKey {
        override val routeBase: String = "content_filter_history"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class JsPluginContent(
        val pluginId: String
    ) : BiliPaiNavKey {
        override val routeBase: String = "js_plugin"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class BpxChannel(
        val extensionId: String,
        val mountId: String = "main",
    ) : BiliPaiNavKey {
        override val routeBase: String = "bpx_channel"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class ExternalMedia(
        val launchId: String
    ) : BiliPaiNavKey {
        override val routeBase: String = "external_media"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object BottomBarSettings : BiliPaiNavKey {
        override val routeBase: String = "bottom_bar_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object SettingsShare : BiliPaiNavKey {
        override val routeBase: String = "settings_share"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object WebDavBackup : BiliPaiNavKey {
        override val routeBase: String = "webdav_backup"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object TipsSettings : BiliPaiNavKey {
        override val routeBase: String = "tips_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object KeyboardShortcutsSettings : BiliPaiNavKey {
        override val routeBase: String = "keyboard_shortcuts_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object GamepadControlSettings : BiliPaiNavKey {
        override val routeBase: String = "gamepad_control_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object BlockedListSettings : BiliPaiNavKey {
        override val routeBase: String = "blocked_list_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object CommentFraudHistorySettings : BiliPaiNavKey {
        override val routeBase: String = "comment_fraud_history_settings"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object Login : BiliPaiNavKey {
        override val routeBase: String = "login"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object Profile : BiliPaiNavKey {
        override val routeBase: String = "profile"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.OWNED_HEADER
    }

    @Serializable
    data object ProfileAccountEdit : BiliPaiNavKey {
        override val routeBase: String = "profile_account_edit"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class AccountLedger(val kind: com.android.purebilibili.data.model.AccountLedgerKind) : BiliPaiNavKey {
        override val routeBase: String = "account_ledger"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.DETAIL
    }

    @Serializable
    data class AicuQuery(val uid: Long = 0L, val category: String = "COMMENT") : BiliPaiNavKey {
        override val routeBase: String = "aicu"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.DETAIL
    }

    @Serializable
    data object History : BiliPaiNavKey {
        override val routeBase: String = "history"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object PersonalRecap : BiliPaiNavKey {
        override val routeBase: String = "personal_recap"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class PersonalRecapUps(
        val window: com.android.purebilibili.feature.list.PersonalRecapWindow,
        val stats: com.android.purebilibili.feature.list.PersonalVideoRecapStats,
    ) : BiliPaiNavKey {
        override val routeBase: String = "personal_recap_ups"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class HistorySearch(val query: String = "") : BiliPaiNavKey {
        override val routeBase: String = "history_search"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object Favorite : BiliPaiNavKey {
        override val routeBase: String = "favorite"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class FavoritePgc(val cinema: Boolean) : BiliPaiNavKey {
        override val routeBase: String = "favorite"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object FavoriteSubscribed : BiliPaiNavKey {
        override val routeBase: String = "favorite_subscribed"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object Subscriptions : BiliPaiNavKey {
        override val routeBase: String = "subscriptions"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class FavoriteSearch(
        val query: String = "",
        val scope: FavoriteSearchScope = FavoriteSearchScope.CURRENT_FOLDER,
        val subscribed: Boolean = false,
    ) : BiliPaiNavKey {
        override val routeBase: String = "favorite_search"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class LikedVideos(
        val mid: Long = 0L,
        val ownerName: String = "",
        val isCoinArchive: Boolean = false,
    ) : BiliPaiNavKey {
        override val routeBase: String = "liked_videos"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object WatchLater : BiliPaiNavKey {
        override val routeBase: String = "watch_later"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class WatchLaterSearch(val query: String = "") : BiliPaiNavKey {
        override val routeBase: String = "watch_later_search"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object Onboarding : BiliPaiNavKey {
        override val routeBase: String = "onboarding"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class Following(
        val mid: Long,
        val fans: Boolean = false,
    ) : BiliPaiNavKey {
        override val routeBase: String = if (fans) "fans" else "following"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class UpowerRank(
        val mid: Long,
        val name: String = "",
        val count: Long = 0L,
    ) : BiliPaiNavKey {
        override val routeBase: String = "upower_rank"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
        companion object : BiliPaiNavKey {
            override val routeBase: String = "upower_rank"
            override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
        }
    }

    @Serializable
    data class MemberGuard(
        val mid: Long,
        val name: String = "",
        val count: Long = 0L,
    ) : BiliPaiNavKey {
        override val routeBase: String = "member_guard"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
        companion object : BiliPaiNavKey {
            override val routeBase: String = "member_guard"
            override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
        }
    }

    @Serializable
    data object DownloadList : BiliPaiNavKey {
        override val routeBase: String = "download_list"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class OfflineVideoPlayer(
        val taskId: String
    ) : BiliPaiNavKey {
        override val routeBase: String = "offline_video"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data object LiveList : BiliPaiNavKey {
        override val routeBase: String = "live_list"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object LiveSearch : BiliPaiNavKey {
        override val routeBase: String = "live_search"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object LiveArea : BiliPaiNavKey {
        override val routeBase: String = "live_area"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class LiveAreaDetail(
        val parentAreaId: Int,
        val areaId: Int,
        val title: String = "",
        /** 每次进入分配自增 id，避免同级分区互跳后同一分区重复入栈时 contentKey 冲突。 */
        val openId: Long = 0L
    ) : BiliPaiNavKey {
        override val routeBase: String = "live_area_detail"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object LiveMatch : BiliPaiNavKey {
        override val routeBase: String = "live_match"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    /** 原生比赛详情页，cid 为比赛 id（x/esports/match/info）。 */
    @Serializable
    data class MatchInfo(val cid: Long) : BiliPaiNavKey {
        override val routeBase: String = "match_info"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object LiveFollowing : BiliPaiNavKey {
        override val routeBase: String = "live_following"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object Inbox : BiliPaiNavKey {
        override val routeBase: String = "inbox"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object ReplyMe : BiliPaiNavKey {
        override val routeBase: String = "message/reply_me"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object AtMe : BiliPaiNavKey {
        override val routeBase: String = "message/at_me"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object LikeMe : BiliPaiNavKey {
        override val routeBase: String = "message/like_me"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object SystemNotice : BiliPaiNavKey {
        override val routeBase: String = "message/system_notice"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class Chat(
        val talkerId: Long,
        val sessionType: Int,
        val userName: String = "",
        val userFace: String = ""
    ) : BiliPaiNavKey {
        override val routeBase: String = "chat"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data object Partition : BiliPaiNavKey {
        override val routeBase: String = "partition"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class Story(
        val seedBvid: String = "",
        val seedCid: Long = 0L,
        val seedCover: String = "",
        val seedTitle: String = "",
        val sourceRoute: String? = null,
        /** 每次从卡片直达时刷新，避免 SaveableState 复用坏掉的播放器会话。 */
        val openId: Long = 0L
    ) : BiliPaiNavKey {
        override val routeBase: String = "story"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class AudioMode(
        val sourceBvid: String = "",
        val sourceCid: Long = 0L,
        val sourceResumePositionMs: Long = 0L,
        val collectionMediaId: Long = 0L,
        val collectionSeasonId: Long = 0L,
        val collectionTitle: String = "",
        val autoPlayOnEntry: Boolean = false,
    ) : BiliPaiNavKey {
        override val routeBase: String = "audio_mode"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class SeasonSeriesDetail(
        val type: String,
        val id: Long,
        val mid: Long,
        val title: String = "",
        val ownerName: String = "",
        val sharedElementTransition: Boolean = false
    ) : BiliPaiNavKey {
        override val routeBase: String = "season_series_detail"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class Bangumi(
        val initialType: Int = 1
    ) : BiliPaiNavKey {
        override val routeBase: String = "bangumi"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class BangumiPlayer(
        val seasonId: Long,
        val epId: Long,
        val resumePositionMs: Long = 0L,
        val isCourse: Boolean = false,
        val preferredAid: Long = 0L,
        val mediaId: Long = 0L,
    ) : BiliPaiNavKey {
        override val routeBase: String = "bangumi/play"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class WeeklySeries(val number: Int? = null) : BiliPaiNavKey {
        override val routeBase: String = "weekly_series"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class BgmDetail(
        val musicId: String,
        val aid: Long = 0,
        val cid: Long = 0,
        val showVideos: Boolean = false,
    ) : BiliPaiNavKey {
        override val routeBase: String = "bgm_detail"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.DETAIL
    }

    @Serializable
    data class MusicDetail(
        val sid: Long
    ) : BiliPaiNavKey {
        override val routeBase: String = "music"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.DETAIL
    }

    @Serializable
    data class NativeMusic(
        val title: String,
        val bvid: String,
        val cid: Long
    ) : BiliPaiNavKey {
        override val routeBase: String = "native_music"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class VideoDetail(
        val bvid: String,
        val cid: Long = 0L,
        val coverUrl: String = "",
        val startAudio: Boolean = false,
        val autoPortrait: Boolean = false,
        val fullscreen: Boolean = false,
        val resumePositionMs: Long = 0L,
        val commentRootRpid: Long = 0L,
        val commentTargetRpid: Long = 0L,
        val initialVertical: Boolean = false,
        /** 「竖屏直达」+ 卡片过渡：放大进详情壳后立刻进 standalone 竖屏全屏，不进内联详情。 */
        val directPortraitEntry: Boolean = false,
        val sourceRoute: String? = null,
        /** 每次进入详情时刷新，避免同一视频复用已退出会话的 SaveableState。 */
        val openId: Long = 0L,
        val title: String = "",
        val linkStartPositionMs: Long? = null,
        val suppressPortraitAutoEnter: Boolean = false,
        val initialAutoPlay: Boolean? = null,
        val switchDirection: String = "",
    ) : BiliPaiNavKey {
        override val routeBase: String = "video"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class ArticleCollection(
        val collectionId: Long,
        val title: String = "",
        val currentArticleId: Long = 0L,
    ) : BiliPaiNavKey {
        override val routeBase: String = "article_collection"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.DETAIL
    }

    @Serializable
    data class ArticleDetail(
        val articleId: Long,
        val title: String = "",
        val commentRootRpid: Long = 0L,
        val commentTargetRpid: Long = 0L,
    ) : BiliPaiNavKey {
        override val routeBase: String = "article"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.DETAIL
    }

    @Serializable
    data class SubscriptionArticle(
        val articleKey: String,
    ) : BiliPaiNavKey {
        override val routeBase: String = "subscription_article"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.DETAIL
    }

    @Serializable
    data class DynamicDetail(
        val dynamicId: String,
        val commentRootRpid: Long = 0L,
        val commentTargetRpid: Long = 0L,
        val openComments: Boolean = false,
    ) : BiliPaiNavKey {
        override val routeBase: String = "dynamic_detail"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.DETAIL
    }

    @Serializable
    data class CommentDetail(
        val oid: Long,
        val rootId: Long,
        val targetId: Long = 0L,
        val type: Int = 1,
        val enterUri: String = ""
    ) : BiliPaiNavKey {
        override val routeBase: String = "comment_detail"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.DETAIL
    }

    @Serializable
    data class Space(
        val mid: Long,
        val targetBvid: String = "",
    ) : BiliPaiNavKey {
        override val routeBase: String = "space"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.OWNED_HEADER
    }

    @Serializable
    data class SpaceWebVideos(
        val mid: Long,
        val ownerName: String,
        val collectionType: String = "",
        val collectionId: Long = 0L,
    ) : BiliPaiNavKey {
        override val routeBase: String = "space_web_videos"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class Category(
        val tid: Int,
        val name: String = ""
    ) : BiliPaiNavKey {
        override val routeBase: String = "category"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.BROWSING
    }

    @Serializable
    data class Live(
        val siteId: String = "bilibili",
        val roomId: String,
        val title: String = "",
        val uname: String = ""
    ) : BiliPaiNavKey {
        override val routeBase: String = "live"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class BangumiDetail(
        val seasonId: Long,
        val epId: Long = 0L,
        val mediaId: Long = 0L,
    ) : BiliPaiNavKey {
        override val routeBase: String = "bangumi"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.DETAIL
    }

    @Serializable
    data class BangumiReview(
        val mediaId: Long,
        val title: String = ""
    ) : BiliPaiNavKey {
        override val routeBase: String = "bangumi_review"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.DETAIL
    }

    @Serializable
    data class Web(
        val url: String,
        val title: String = "",
        /** 官方 H5 页面（如赛事主页）需要移动端 UA 才能按手机版渲染。 */
        val mobileUserAgent: Boolean = false,
    ) : BiliPaiNavKey {
        override val routeBase: String = "web"
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }

    @Serializable
    data class Unknown(
        val route: String
    ) : BiliPaiNavKey {
        override val routeBase: String = route.substringBefore("?").substringBefore("/")
        override val wallpaperZone: WallpaperPageZone get() = WallpaperPageZone.EXCLUDED
    }
}
