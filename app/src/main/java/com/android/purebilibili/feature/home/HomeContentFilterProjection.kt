package com.android.purebilibili.feature.home

import com.android.purebilibili.core.filter.ContentListProjection
import com.android.purebilibili.core.filter.contentFiltered
import com.android.purebilibili.core.filter.keepsVideo
import android.content.Context
import com.android.purebilibili.core.filter.recordFilteredVideo
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterSnapshot
import kotlinx.coroutines.flow.Flow
import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

internal fun StateFlow<HomeUiState>.filteredHomeContent(
    context: Context,
    scope: CoroutineScope,
    snapshots: Flow<ContentFilterSnapshot> = ContentFilterRules.observeSettings(context),
): StateFlow<HomeUiState> {
    val videos = mutableMapOf<Pair<HomeCategory, PopularSubCategory?>, ContentListProjection<VideoItem>>()
    val todayQueue = ContentListProjection<VideoItem>()
    return contentFiltered(scope, snapshots) { state, rules ->
        val projected = state.mapHomeCategoryContent { category, popular, content ->
            val cache = videos.getOrPut(category to popular) { ContentListProjection() }
            content.copy(
                videos = cache.filter(content.videos, rules) { video ->
                    // 仅过滤推荐页的展示列表，原始分页保留，撤销后可直接恢复。
                    val match = if (category == HomeCategory.RECOMMEND) {
                        rules.recommendationBlocks.firstMatch(video.title, video.owner.name)
                    } else null
                    if (match != null) {
                        recordFilteredVideo(video, match.first.reason, matchedRule = match.second)
                        false
                    } else {
                        rules.keepsVideo(video, category.toFeedKind(popular))
                    }
                }.toImmutableList(),
                liveRooms = content.liveRooms.filterNot { rules.blocksUser(it.uid) }.toImmutableList(),
                followedLiveRooms = content.followedLiveRooms.filterNot { rules.blocksUser(it.uid) }.toImmutableList(),
            )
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
