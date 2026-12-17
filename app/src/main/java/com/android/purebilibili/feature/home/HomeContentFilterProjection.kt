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
    return contentFiltered(scope, rules) { state, rules ->
        val projected = state.mapHomeCategoryContent { category, popular, content ->
            val cache = videos.getOrPut(category to popular) { ContentListProjection() }
            content.copy(
                videos = cache.filter(content.videos, rules) { video ->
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
