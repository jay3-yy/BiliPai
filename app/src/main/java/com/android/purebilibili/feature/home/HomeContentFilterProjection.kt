package com.android.purebilibili.feature.home

import com.android.purebilibili.core.filter.ContentListProjection
import com.android.purebilibili.core.filter.contentFiltered
import com.android.purebilibili.core.filter.keepsVideo
import android.content.Context
import com.android.purebilibili.core.filter.recordFilteredVideo
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.feature.live.liveBlockMatch
import com.android.purebilibili.feature.live.recordFilteredLiveRoom
import kotlinx.coroutines.flow.Flow
import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull

internal fun StateFlow<HomeUiState>.filteredHomeContent(
    scope: CoroutineScope,
    context: Context? = null,
    snapshots: Flow<ContentFilterSnapshot>? = null,
): StateFlow<HomeUiState> {
    val rules = snapshots ?: context?.let(ContentFilterRules::observeSettings)
        ?: ContentFilterRules.current.filterNotNull()
    val videos = mutableMapOf<Pair<HomeCategory, PopularSubCategory?>, ContentListProjection<VideoItem>>()
    val todayQueue = ContentListProjection<VideoItem>()
    var lastNotifiedRemovedCount = 0
    var lastNotifiedRemovedFingerprint = 0
    return contentFiltered(scope, rules) { state, rules ->
        var totalRemoved = 0
        var removedFingerprint = 1
        val projected = state.mapHomeCategoryContent { category, popular, content ->
            val cache = videos.getOrPut(category to popular) { ContentListProjection() }
            val filteredVideos = cache.filter(content.videos, rules) { video ->
                // 标题与 UP 名快捷名单都按字面量匹配，并跟随内容过滤插件开关。
                val recommendationMatch = if (category == HomeCategory.RECOMMEND && rules.keywordFilteringEnabled) {
                    rules.recommendationBlocks.firstMatch(video.title, video.owner.name)
                } else null
                if (recommendationMatch != null) {
                    recordFilteredVideo(
                        video,
                        recommendationMatch.first.reason,
                        matchedRule = recommendationMatch.second,
                    )
                    false
                } else {
                    rules.keepsVideo(video, category.toFeedKind(popular))
                }
            }.toImmutableList()
            val filteredLiveRooms = content.liveRooms.filter { room ->
                if (rules.blocksUser(room.uid)) return@filter false
                val match = rules.liveBlockMatch(
                    title = room.title,
                    upName = room.uname,
                    areaName = room.areaName,
                    parentAreaName = room.parentName,
                )
                if (match != null) {
                    recordFilteredLiveRoom(room, match.first.reason, match.second)
                    false
                } else {
                    true
                }
            }.toImmutableList()
            val filteredFollowedLiveRooms = content.followedLiveRooms
                .filterNot { rules.blocksUser(it.uid) }
                .toImmutableList()
            val catRemoved = (content.videos.size - filteredVideos.size).coerceAtLeast(0) +
                (content.liveRooms.size - filteredLiveRooms.size).coerceAtLeast(0) +
                (content.followedLiveRooms.size - filteredFollowedLiveRooms.size).coerceAtLeast(0)
            if (catRemoved > 0) {
                totalRemoved += catRemoved
                removedFingerprint = 31 * removedFingerprint + category.ordinal
                removedFingerprint = 31 * removedFingerprint + catRemoved
                removedFingerprint = 31 * removedFingerprint + content.videos.size
            }
            content.copy(
                videos = filteredVideos,
                liveRooms = filteredLiveRooms,
                followedLiveRooms = filteredFollowedLiveRooms,
            )
        }
        if (totalRemoved > 0 && (totalRemoved != lastNotifiedRemovedCount || removedFingerprint != lastNotifiedRemovedFingerprint)) {
            lastNotifiedRemovedCount = totalRemoved
            lastNotifiedRemovedFingerprint = removedFingerprint
            val pluginName = com.android.purebilibili.core.plugin.PluginManager
                .getEnabledPlugin(com.android.purebilibili.feature.plugin.BiliPaiFeedFilterPlugin::class)
                ?.name
                ?: com.android.purebilibili.core.util.localizedString(
                    com.android.purebilibili.R.string.w15_ff_plugin_name,
                    "内容过滤",
                )
            com.android.purebilibili.core.plugin.PluginEffectHintBus.tryEmit(
                com.android.purebilibili.core.plugin.resolveFeedFilterEffectHint(
                    removedCount = totalRemoved,
                    pluginNames = listOf(pluginName),
                ),
                cooldownMs = com.android.purebilibili.core.plugin.PLUGIN_EFFECT_HINT_FEED_COOLDOWN_MS,
            )
        } else if (totalRemoved == 0) {
            lastNotifiedRemovedCount = 0
            lastNotifiedRemovedFingerprint = 0
        }
        projected.copy(todayWatchPlan = state.todayWatchPlan?.let { plan ->
            plan.copy(
                videoQueue = todayQueue.filter(plan.videoQueue, rules) {
                    rules.keepsVideo(it, com.android.purebilibili.plugin.sdk.FeedKind.HOME_RECOMMEND)
                }.toImmutableList(),
                upRanks = plan.upRanks.filterNot { rules.blocksUser(it.mid) }.toImmutableList(),
            )
        })
    }
}
