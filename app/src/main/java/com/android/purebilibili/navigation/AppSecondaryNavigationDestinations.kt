package com.android.purebilibili.navigation

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.feature.bangumi.BangumiChannel
import com.android.purebilibili.feature.live.shouldStopLivePlaybackOnRouteDispose
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.player.PlaylistManager
import com.android.purebilibili.navigation3.BiliPaiNavEntryContentRole
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.BiliPaiReturnSessionState
import com.android.purebilibili.navigation3.toLegacyRoute

@Stable
internal class AppSecondaryNavActions(
    val onBack: () -> Unit,
    val onPushKey: (BiliPaiNavKey) -> Unit,
    val onPushTarget: (BiliPaiNavKey) -> Unit,
    val onReplaceTop: (BiliPaiNavKey) -> Unit,
    val onNavigateToSystemCardWindowOrPush: (BiliPaiNavKey) -> Unit,
    val onNavigateToVideo: (
        bvid: String,
        cid: Long,
        coverUrl: String,
        initialVertical: Boolean,
        sourceRoute: String?,
    ) -> Unit,
    val onOpenBilibiliLink: (String) -> Unit,
    val onOpenMessageLink: (String) -> Unit,
    val onOpenDynamicLink: (String) -> Unit,
    val onPushSearch: (String) -> Unit,
    val onOpenNativeTarget: (BilibiliNavigationTarget) -> Unit,
    val onOpenFavoritePgc: (BangumiChannel) -> Unit,
    val onOpenEsportsHome: () -> Unit,
)

/**
 * 顶层非 inline 导航目标渲染入口，承接独立二级页面分发，
 * 避免 30 个局部嵌套 Composable 在 AppNavigation() 方法体内累积字节码与合成捕获参数。
 */
@Composable
internal fun RenderAppSecondaryNavigationDestination(
    key: BiliPaiNavKey,
    role: BiliPaiNavEntryContentRole,
    context: Context,
    miniPlayerManager: MiniPlayerManager?,
    returnSession: BiliPaiReturnSessionState,
    actions: AppSecondaryNavActions,
) {
    when (role) {
        BiliPaiNavEntryContentRole.PERSONAL_RECAP -> {
            com.android.purebilibili.feature.list.PersonalRecapScreen(
                onBack = actions.onBack,
                onUpClick = { mid -> actions.onPushKey(BiliPaiNavKey.Space(mid)) },
                onShowAllUps = { window, stats ->
                    actions.onPushKey(
                        BiliPaiNavKey.PersonalRecapUps(
                            window = window,
                            stats = stats.copy(watchTimestampsMs = emptyList()),
                        )
                    )
                },
                onVideoClick = { bvid, cid, coverUrl ->
                    actions.onNavigateToVideo(bvid, cid, coverUrl, false, null)
                },
                onBangumiClick = { seasonId ->
                    actions.onNavigateToSystemCardWindowOrPush(BiliPaiNavKey.BangumiDetail(seasonId = seasonId))
                },
            )
        }
        BiliPaiNavEntryContentRole.PERSONAL_RECAP_UPS -> {
            val recapKey = key as BiliPaiNavKey.PersonalRecapUps
            com.android.purebilibili.feature.list.PersonalRecapUpsScreen(
                window = recapKey.window,
                stats = recapKey.stats,
                onBack = actions.onBack,
                onUpClick = { mid -> actions.onPushKey(BiliPaiNavKey.Space(mid)) },
            )
        }
        BiliPaiNavEntryContentRole.AICU_QUERY -> {
            val aicuKey = key as BiliPaiNavKey.AicuQuery
            com.android.purebilibili.feature.aicu.AicuRoute(
                uid = aicuKey.uid.takeIf { it > 0 },
                initialCategory = com.android.purebilibili.data.model.response.AicuCategory.fromRoute(aicuKey.category),
                onBack = actions.onBack,
                onOpenTarget = actions.onPushKey,
                onOpenLink = actions.onOpenDynamicLink,
            )
        }
        BiliPaiNavEntryContentRole.ACCOUNT_LEDGER -> {
            val ledgerKey = key as BiliPaiNavKey.AccountLedger
            com.android.purebilibili.feature.profile.AccountLedgerScreen(
                initialKind = ledgerKey.kind,
                onBack = actions.onBack,
            )
        }
        BiliPaiNavEntryContentRole.FOLLOWING -> {
            val followingKey = key as BiliPaiNavKey.Following
            if (followingKey.fans) {
                com.android.purebilibili.feature.following.FansListScreen(
                    mid = followingKey.mid,
                    onBack = actions.onBack,
                    onUserClick = { userMid -> actions.onPushKey(BiliPaiNavKey.Space(userMid)) },
                    onFansClick = { userMid -> actions.onPushKey(BiliPaiNavKey.Following(userMid, fans = true)) },
                )
            } else {
                com.android.purebilibili.feature.following.FollowingListScreen(
                    mid = followingKey.mid,
                    onBack = actions.onBack,
                    onFansClick = { userMid -> actions.onPushKey(BiliPaiNavKey.Following(userMid, fans = true)) },
                    onUserClick = { userMid -> actions.onPushKey(BiliPaiNavKey.Space(userMid)) },
                    onOpenAiAnalysis = {
                        com.android.purebilibili.feature.settings.AssistantPersonalContextEntryBus.stage(
                            com.android.purebilibili.feature.settings.AssistantPersonalContextEntryRequest(
                                source = com.android.purebilibili.feature.settings.PersonalContextSource.FOLLOWINGS,
                                accountGeneration = com.android.purebilibili.core.store.TokenManager.accountIdentity.value.generation,
                            )
                        )
                        actions.onPushKey(BiliPaiNavKey.SettingsAssistant)
                    },
                )
            }
        }
        BiliPaiNavEntryContentRole.UPOWER_RANK -> {
            val upowerRankKey = key as BiliPaiNavKey.UpowerRank
            com.android.purebilibili.feature.space.SpaceUpowerRankScreen(
                mid = upowerRankKey.mid,
                name = upowerRankKey.name,
                count = upowerRankKey.count,
                onBack = actions.onBack,
                onUserClick = { userMid -> actions.onPushKey(BiliPaiNavKey.Space(userMid)) },
            )
        }
        BiliPaiNavEntryContentRole.MEMBER_GUARD -> {
            val memberGuardKey = key as BiliPaiNavKey.MemberGuard
            com.android.purebilibili.feature.space.SpaceMemberGuardScreen(
                mid = memberGuardKey.mid,
                name = memberGuardKey.name,
                count = memberGuardKey.count,
                onBack = actions.onBack,
                onUserClick = { userMid -> actions.onPushKey(BiliPaiNavKey.Space(userMid)) },
            )
        }
        BiliPaiNavEntryContentRole.DOWNLOAD_LIST -> {
            com.android.purebilibili.feature.download.DownloadListScreen(
                onBack = actions.onBack,
                onVideoClick = { bvid -> actions.onNavigateToVideo(bvid, 0L, "", false, null) },
                onOfflineVideoClick = { taskId ->
                    actions.onPushTarget(BiliPaiNavKey.OfflineVideoPlayer(taskId))
                },
            )
        }
        BiliPaiNavEntryContentRole.OFFLINE_VIDEO_PLAYER -> {
            val offlineVideoKey = key as BiliPaiNavKey.OfflineVideoPlayer
            com.android.purebilibili.feature.download.OfflineVideoPlayerScreen(
                taskId = offlineVideoKey.taskId,
                onBack = actions.onBack,
            )
        }
        BiliPaiNavEntryContentRole.LIVE_SEARCH -> {
            com.android.purebilibili.feature.live.LiveSearchScreen(
                onBack = actions.onBack,
                onLiveClick = { roomId, title, uname ->
                    actions.onNavigateToSystemCardWindowOrPush(
                        BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname)
                    )
                },
                onUserClick = { mid -> actions.onPushKey(BiliPaiNavKey.Space(mid)) },
            )
        }
        BiliPaiNavEntryContentRole.LIVE_AREA -> {
            com.android.purebilibili.feature.live.LiveAreaScreen(
                onBack = actions.onBack,
                onAreaContainerClick = actions.onNavigateToSystemCardWindowOrPush,
                onAreaClick = { parentAreaId, areaId, title ->
                    actions.onPushKey(
                        BiliPaiNavKey.LiveAreaDetail(
                            parentAreaId = parentAreaId,
                            areaId = areaId,
                            title = title,
                        )
                    )
                },
            )
        }
        BiliPaiNavEntryContentRole.LIVE_AREA_DETAIL -> {
            val liveAreaDetailKey = key as BiliPaiNavKey.LiveAreaDetail
            com.android.purebilibili.feature.live.LiveAreaDetailScreen(
                parentAreaId = liveAreaDetailKey.parentAreaId,
                areaId = liveAreaDetailKey.areaId,
                title = liveAreaDetailKey.title,
                onSearchClick = { actions.onPushKey(BiliPaiNavKey.LiveSearch) },
                onBack = actions.onBack,
                onAreaClick = { parentAreaId, areaId, title ->
                    actions.onPushKey(
                        BiliPaiNavKey.LiveAreaDetail(
                            parentAreaId = parentAreaId,
                            areaId = areaId,
                            title = title,
                        )
                    )
                },
                onLiveClick = { roomId, title, uname ->
                    actions.onNavigateToSystemCardWindowOrPush(
                        BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname)
                    )
                },
            )
        }
        BiliPaiNavEntryContentRole.LIVE_MATCH -> {
            com.android.purebilibili.feature.live.LiveMatchScreen(
                onBack = actions.onBack,
                onLiveClick = { roomId, title, uname ->
                    actions.onNavigateToSystemCardWindowOrPush(
                        BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname)
                    )
                },
                onVideoClick = { bvid -> actions.onPushKey(BiliPaiNavKey.VideoDetail(bvid = bvid)) },
                onLoginClick = { actions.onPushKey(BiliPaiNavKey.Login) },
                onCommentClick = { aid, root ->
                    actions.onPushKey(BiliPaiNavKey.CommentDetail(oid = aid, rootId = root, type = 1))
                },
                onEsportsHomeClick = actions.onOpenEsportsHome,
            )
        }
        BiliPaiNavEntryContentRole.LIVE_FOLLOWING -> {
            com.android.purebilibili.feature.live.LiveFollowingScreen(
                onLogin = { actions.onPushKey(BiliPaiNavKey.Login) },
                onBack = actions.onBack,
                onLiveClick = { roomId, title, uname ->
                    actions.onNavigateToSystemCardWindowOrPush(
                        BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname)
                    )
                },
            )
        }
        BiliPaiNavEntryContentRole.REPLY_ME -> {
            com.android.purebilibili.feature.message.feed.ReplyMeScreen(
                onBack = actions.onBack,
                onOpenLink = actions.onOpenMessageLink,
                onOpenSpace = { mid -> actions.onPushKey(BiliPaiNavKey.Space(mid)) },
            )
        }
        BiliPaiNavEntryContentRole.AT_ME -> {
            com.android.purebilibili.feature.message.feed.AtMeScreen(
                onBack = actions.onBack,
                onOpenLink = actions.onOpenMessageLink,
                onOpenSpace = { mid -> actions.onPushKey(BiliPaiNavKey.Space(mid)) },
            )
        }
        BiliPaiNavEntryContentRole.LIKE_ME -> {
            com.android.purebilibili.feature.message.feed.LikeMeScreen(
                onBack = actions.onBack,
                onOpenLink = actions.onOpenMessageLink,
                onOpenSpace = { mid -> actions.onPushKey(BiliPaiNavKey.Space(mid)) },
            )
        }
        BiliPaiNavEntryContentRole.SYSTEM_NOTICE -> {
            com.android.purebilibili.feature.message.feed.SystemNoticeScreen(
                onBack = actions.onBack,
                onOpenLink = actions.onOpenMessageLink,
            )
        }
        BiliPaiNavEntryContentRole.CHAT -> {
            val chatKey = key as BiliPaiNavKey.Chat
            com.android.purebilibili.feature.message.ChatScreen(
                talkerId = chatKey.talkerId,
                sessionType = chatKey.sessionType,
                userName = chatKey.userName.ifBlank { stringResource(R.string.w15_user_id_fmt, chatKey.talkerId) },
                userFace = chatKey.userFace,
                onBack = actions.onBack,
                onNavigateToVideo = { bvid -> actions.onNavigateToVideo(bvid, 0L, "", false, null) },
                onOpenBilibiliLink = actions.onOpenBilibiliLink,
            )
        }
        BiliPaiNavEntryContentRole.PARTITION -> {
            com.android.purebilibili.feature.partition.PartitionScreen(
                onBack = actions.onBack,
                onVideoClick = { bvid, cid, cover ->
                    actions.onNavigateToVideo(bvid, cid, cover, false, ScreenRoutes.Partition.route)
                },
                onBangumiSeasonClick = { seasonId ->
                    actions.onNavigateToSystemCardWindowOrPush(BiliPaiNavKey.BangumiDetail(seasonId = seasonId))
                },
                onBangumiClick = { initialType ->
                    actions.onPushTarget(BiliPaiNavKey.Bangumi(initialType))
                },
            )
        }
        BiliPaiNavEntryContentRole.CATEGORY -> {
            val categoryKey = key as BiliPaiNavKey.Category
            com.android.purebilibili.feature.category.CategoryScreen(
                tid = categoryKey.tid,
                name = categoryKey.name,
                onBack = actions.onBack,
                onVideoClick = { bvid, cid, cover, isVertical ->
                    actions.onNavigateToVideo(bvid, cid, cover, isVertical, categoryKey.toLegacyRoute())
                },
                isReturningFromVideoDetail = returnSession.isReturningFromDetail,
                isQuickReturningFromVideoDetail = returnSession.isQuickReturnFromDetail,
            )
        }
        BiliPaiNavEntryContentRole.BANGUMI -> {
            val bangumiKey = key as BiliPaiNavKey.Bangumi
            com.android.purebilibili.feature.bangumi.BangumiScreen(
                onBack = actions.onBack,
                onBangumiClick = { seasonId ->
                    actions.onNavigateToSystemCardWindowOrPush(BiliPaiNavKey.BangumiDetail(seasonId = seasonId))
                },
                onOpenFavoritePgc = actions.onOpenFavoritePgc,
                onBangumiEpisodeClick = { seasonId, epId ->
                    actions.onNavigateToSystemCardWindowOrPush(
                        BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId)
                    )
                },
                onPlayEpisode = { seasonId, episode ->
                    actions.onNavigateToSystemCardWindowOrPush(
                        BiliPaiNavKey.BangumiPlayer(
                            seasonId = seasonId,
                            epId = episode.id,
                            preferredAid = episode.aid,
                            isCourse = episode.from == "pugv" ||
                                episode.playable || episode.episodeCanView,
                        )
                    )
                },
                onReviewsClick = { mediaId, title ->
                    if (mediaId > 0L) {
                        actions.onPushKey(BiliPaiNavKey.BangumiReview(mediaId, title))
                    }
                },
                onUserClick = { mid -> actions.onPushKey(BiliPaiNavKey.Space(mid)) },
                initialType = bangumiKey.initialType,
            )
        }
        BiliPaiNavEntryContentRole.BANGUMI_PLAYER -> {
            val playerKey = key as BiliPaiNavKey.BangumiPlayer
            com.android.purebilibili.feature.bangumi.BangumiPlayerScreen(
                seasonId = playerKey.seasonId,
                epId = playerKey.epId,
                resumePositionMs = playerKey.resumePositionMs,
                isCourse = playerKey.isCourse,
                preferredAid = playerKey.preferredAid,
                mediaId = playerKey.mediaId,
                onBack = actions.onBack,
                onNavigateToLogin = { actions.onPushKey(BiliPaiNavKey.Login) },
                onUserClick = { mid -> actions.onPushKey(BiliPaiNavKey.Space(mid)) },
                onSeasonClick = { seasonId ->
                    actions.onReplaceTop(BiliPaiNavKey.BangumiPlayer(seasonId = seasonId, epId = 0L))
                },
                onOpenBilibiliLink = actions.onOpenBilibiliLink,
            )
        }
        BiliPaiNavEntryContentRole.WEEKLY_SERIES -> {
            val weeklyKey = key as BiliPaiNavKey.WeeklySeries
            com.android.purebilibili.feature.home.WeeklySeriesScreen(
                initialNumber = weeklyKey.number,
                onBack = actions.onBack,
                onVideoClick = { video, videos ->
                    PlaylistManager.setExternalPlaylist(
                        items = videos.map { item ->
                            PlaylistItem(
                                bvid = item.bvid, cid = item.cid, title = item.title,
                                cover = item.pic, owner = item.owner.name,
                                ownerFace = item.owner.face, duration = item.duration.toLong(),
                            )
                        },
                        startIndex = videos.indexOfFirst { it.bvid == video.bvid }.coerceAtLeast(0),
                    )
                    PlaylistManager.setPlayMode(PlayMode.SEQUENTIAL)
                    actions.onNavigateToVideo(video.bvid, video.cid, video.pic, false, null)
                },
            )
        }
        BiliPaiNavEntryContentRole.BGM_DETAIL -> {
            val bgmKey = key as BiliPaiNavKey.BgmDetail
            com.android.purebilibili.feature.audio.bgm.BgmDetailScreen(
                musicId = bgmKey.musicId, aid = bgmKey.aid, cid = bgmKey.cid,
                showVideos = bgmKey.showVideos,
                onBack = actions.onBack,
                onVideosClick = { actions.onPushKey(bgmKey.copy(showVideos = true)) },
                onVideoClick = { bvid, cid, cover -> actions.onNavigateToVideo(bvid, cid, cover, false, null) },
                onUserClick = { actions.onPushKey(BiliPaiNavKey.Space(it)) },
                onCommentClick = { oid, root, target, type ->
                    actions.onPushKey(BiliPaiNavKey.CommentDetail(oid, root, target, type))
                },
                onLinkClick = actions.onOpenBilibiliLink,
                onLogin = { actions.onPushKey(BiliPaiNavKey.Login) },
            )
        }
        BiliPaiNavEntryContentRole.MUSIC_DETAIL -> {
            val musicKey = key as BiliPaiNavKey.MusicDetail
            com.android.purebilibili.feature.audio.screen.MusicDetailScreen(
                sid = musicKey.sid,
                onBack = actions.onBack,
            )
        }
        BiliPaiNavEntryContentRole.SPACE_WEB_VIDEOS -> {
            val videosKey = key as BiliPaiNavKey.SpaceWebVideos
            com.android.purebilibili.feature.space.SpaceWebVideosScreen(
                mid = videosKey.mid, ownerName = videosKey.ownerName,
                collectionType = videosKey.collectionType, collectionId = videosKey.collectionId,
                onBack = actions.onBack,
                onVideoClick = { video ->
                    actions.onNavigateToVideo(video.bvid, video.cid, video.pic, false, videosKey.toLegacyRoute())
                },
            )
        }
        BiliPaiNavEntryContentRole.MATCH_INFO -> {
            val matchKey = key as BiliPaiNavKey.MatchInfo
            com.android.purebilibili.feature.matchinfo.MatchInfoScreen(
                cid = matchKey.cid,
                onBack = actions.onBack,
                onLiveClick = { roomId ->
                    actions.onNavigateToSystemCardWindowOrPush(BiliPaiNavKey.Live(roomId = roomId.toString()))
                },
                onVideoClick = { bvid -> actions.onPushKey(BiliPaiNavKey.VideoDetail(bvid = bvid)) },
                onOpenLink = actions.onOpenBilibiliLink,
                onUserClick = { mid -> actions.onPushKey(BiliPaiNavKey.Space(mid)) },
            )
        }
        BiliPaiNavEntryContentRole.COMMENT_DETAIL -> {
            val commentKey = key as BiliPaiNavKey.CommentDetail
            com.android.purebilibili.feature.comment.CommentDetailScreen(
                oid = commentKey.oid,
                rootId = commentKey.rootId,
                targetId = commentKey.targetId,
                type = commentKey.type,
                enterUri = commentKey.enterUri,
                onBack = actions.onBack,
                onOpenLink = actions.onOpenMessageLink,
                onUserClick = { mid -> actions.onPushKey(BiliPaiNavKey.Space(mid)) },
            )
        }
        BiliPaiNavEntryContentRole.LIVE -> {
            val liveKey = key as BiliPaiNavKey.Live
            val activity = context as? Activity
            // 从应用内小窗展开时恢复退出前的全屏方向；只在此处消费一次。
            val startFullscreen = remember(liveKey.roomId) {
                miniPlayerManager?.consumeLiveRestoreFullscreen(
                    liveKey.roomId.toLongOrNull() ?: 0L
                ) == true
            }
            DisposableEffect(liveKey.roomId, miniPlayerManager) {
                onDispose {
                    val isChangingConfigurations = activity?.isChangingConfigurations == true
                    val manager = miniPlayerManager
                    // 只清理当前直播会话；已转入小窗的播放器继续由管理器持有。
                    if (shouldStopLivePlaybackOnRouteDispose(isChangingConfigurations) &&
                        manager?.isLiveMode == true &&
                        manager.currentRoomId == liveKey.roomId.toLongOrNull() &&
                        !manager.isMiniMode
                    ) {
                        manager.markLeavingByNavigation(forceStop = true)
                    }
                }
            }
            com.android.purebilibili.feature.live.LivePlayerScreen(
                roomId = liveKey.roomId,
                title = liveKey.title,
                uname = liveKey.uname,
                siteId = liveKey.siteId,
                startFullscreen = startFullscreen,
                onBack = actions.onBack,
                onUserClick = { mid -> actions.onPushKey(BiliPaiNavKey.Space(mid)) },
                onOpenWeb = { url ->
                    actions.onPushKey(
                        BiliPaiNavKey.Web(url, context.getString(R.string.w15_live_room), mobileUserAgent = true)
                    )
                },
                onSearchSelectedText = actions.onPushSearch,
                onOpenSelectedVideo = actions.onOpenNativeTarget,
                onSwitchLiveRoom = { targetRoomId, targetTitle, targetUname ->
                    actions.onReplaceTop(
                        BiliPaiNavKey.Live(
                            roomId = targetRoomId.toString(),
                            title = targetTitle,
                            uname = targetUname,
                        )
                    )
                },
            )
        }
        BiliPaiNavEntryContentRole.BANGUMI_REVIEW -> {
            val reviewKey = key as BiliPaiNavKey.BangumiReview
            com.android.purebilibili.feature.bangumi.BangumiReviewScreen(
                mediaId = reviewKey.mediaId,
                title = reviewKey.title,
                onBack = actions.onBack,
                onOpenWeb = { url, webTitle ->
                    actions.onPushKey(BiliPaiNavKey.Web(url = url, title = webTitle))
                },
                onUserClick = { mid -> actions.onPushKey(BiliPaiNavKey.Space(mid = mid)) },
                onOpenArticle = { articleId, title ->
                    actions.onPushKey(BiliPaiNavKey.ArticleDetail(articleId = articleId, title = title))
                },
            )
        }
        else -> Unit
    }
}
