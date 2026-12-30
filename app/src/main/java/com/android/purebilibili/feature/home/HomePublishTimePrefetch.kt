package com.android.purebilibili.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.repository.SharedContentRepository
import com.android.purebilibili.feature.home.components.cards.canFetchVideoCardPublishTime
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private val publishTimePrefetchRequests = Semaphore(1)
// 限速，避免连续滚动时逐条打详情接口。
private const val PUBLISH_TIME_PREFETCH_INTERVAL_MS = 150L

private data class HomePublishTimePrefetchTarget(val key: String, val bvid: String, val aid: Long)

private data class HomePublishTimePrefetchSnapshot(
    val videos: List<VideoItem>,
    val range: IntRange?,
    val columns: Int,
    val scrolling: Boolean,
    val backward: Boolean,
)

/** 预取可见区相邻一行发布时间；与卡片自身补取共用详情缓存与请求合并。 */
@Composable
internal fun HomePublishTimePrefetch(
    videos: List<VideoItem>,
    visibleVideoRange: State<IntRange?>,
    columns: Int,
    gridState: HomeFeedGridState,
    enabled: Boolean,
) {
    val accountIdentity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val latestVideos by rememberUpdatedState(videos)
    val latestColumns by rememberUpdatedState(columns)
    val latestGridState by rememberUpdatedState(gridState)
    LaunchedEffect(enabled, accountIdentity) {
        if (!enabled) return@LaunchedEffect
        val targets = MutableStateFlow<List<HomePublishTimePrefetchTarget>>(emptyList())
        coroutineScope {
            launch {
                var previousFirst: Int? = null
                snapshotFlow {
                    HomePublishTimePrefetchSnapshot(
                        videos = latestVideos,
                        range = visibleVideoRange.value,
                        columns = latestColumns,
                        scrolling = latestGridState.isScrollInProgress,
                        backward = latestGridState.lastScrolledBackward,
                    )
                }.distinctUntilChanged().collect { (videosNow, range, columnsNow, scrolling, backward) ->
                    val previous = previousFirst
                    val jumpStep = columnsNow.coerceAtLeast(1) * 2
                    // 飞速滑过的行不预取，进入视口后由卡片自己补。
                    val fastJump = scrolling && range != null && previous != null &&
                        kotlin.math.abs(range.first - previous) > jumpStep
                    previousFirst = range?.first
                    if (fastJump) {
                        targets.value = emptyList()
                        return@collect
                    }
                    val prefetchRange = resolveHomePublishTimePrefetchRange(
                        visibleRange = range,
                        totalCount = videosNow.size,
                        columns = columnsNow,
                        backward = backward,
                    )
                    targets.value = prefetchRange?.asSequence()?.mapNotNull { index ->
                        val video = videosNow.getOrNull(index) ?: return@mapNotNull null
                        if (video.pubdate > 0L || !video.canFetchVideoCardPublishTime()) return@mapNotNull null
                        if (video.bvid.isBlank() && video.aid <= 0L) return@mapNotNull null
                        if (SharedContentRepository.cachedDetailInfo(video.bvid, video.aid) != null) {
                            return@mapNotNull null
                        }
                        val key = publishTimePrefetchKey(accountIdentity, video)
                        if (!HomePublishTimePrefetchMemory.shouldPrefetch(key)) return@mapNotNull null
                        HomePublishTimePrefetchTarget(key, video.bvid, video.aid)
                    }?.toList().orEmpty()
                }
            }
            launch {
                targets.collectLatest { list ->
                    for (target in list) {
                        if (!HomePublishTimePrefetchMemory.shouldPrefetch(target.key)) continue
                        delay(PUBLISH_TIME_PREFETCH_INTERVAL_MS)
                        publishTimePrefetchRequests.withPermit {
                            SharedContentRepository.detail(target.bvid, target.aid)
                        }
                        HomePublishTimePrefetchMemory.markPrefetched(target.key)
                    }
                }
            }
        }
    }
}
