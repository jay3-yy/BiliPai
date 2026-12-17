package com.android.purebilibili.feature.home

import com.android.purebilibili.core.filter.ContentListProjection
import com.android.purebilibili.core.filter.contentFiltered
import com.android.purebilibili.core.filter.keepsVideo
import android.content.Context
import com.android.purebilibili.core.filter.recordFilteredVideo
import com.android.purebilibili.core.store.ContentFilterReason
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
                    // UP 名快捷名单跟随内容过滤插件开关；标题词走公共标题正则规则。
                    val upNameMatch = if (category == HomeCategory.RECOMMEND && rules.keywordFilteringEnabled) {
                        rules.upNameTerms.firstOrNull { term ->
                            term.isNotBlank() && video.owner.name.contains(term.trim(), ignoreCase = true)
                        }
                    } else null
                    if (upNameMatch != null) {
                        recordFilteredVideo(
                            video,
                            ContentFilterReason.RECOMMEND_UP_NAME,
                            matchedRule = upNameMatch,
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
