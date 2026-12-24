package com.android.purebilibili.feature.home

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import coil3.ImageLoader
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.android.purebilibili.core.ui.HighPriorityMotionLock
import com.android.purebilibili.core.ui.components.LocalPageImageMemory
import com.android.purebilibili.core.ui.components.PageImageMemory
import com.android.purebilibili.core.util.BackgroundLane
import com.android.purebilibili.core.util.backgroundImagePreload
import com.android.purebilibili.core.util.homeCoverDecodePolicy
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.home.components.cards.warmHomeCardCoverTint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Headers have no video range; aligned rows and waterfall cards share this mapping. */
internal fun resolveHomeVisibleVideoRange(
    visibleKeys: Set<Any>,
    videoRangesByLazyKey: Map<String, IntRange>,
): IntRange? {
    var first = Int.MAX_VALUE
    var last = -1
    for (key in visibleKeys) {
        if (key !is String) continue
        val range = videoRangesByLazyKey[key] ?: continue
        first = minOf(first, range.first)
        last = maxOf(last, range.last)
    }
    return if (last < 0) null else first..last
}

/**
 * 由可见 item 数除以列数推导可见行数（向上取整）。
 *
 * 脏参数必须不崩：`columns <= 0`（布局还没测量完）按 1 列处理，`visibleItemCount <= 0`
 * （整屏 header / 首帧）按 1 行处理。真正的夹取由 [resolveHomeCoverPreloadWindow] 负责，
 * 这里只保证除法安全。
 */
internal fun resolveHomeCoverVisibleRowCount(visibleItemCount: Int, columns: Int): Int {
    if (visibleItemCount <= 0) return 1
    val safeColumns = if (columns <= 0) 1 else columns
    return (visibleItemCount + safeColumns - 1) / safeColumns
}

@Immutable
internal data class HomeCoverScrollMotion(
    val scrolling: Boolean,
    val direction: HomeScrollDirection,
    val highPriorityMotionActive: Boolean = false,
)

/** 列表或尺寸变化会替换请求；滚动只更新窗口，不中断已开始的图片解码。 */
@Composable
internal fun HomeFeedCoverPreload(
    videos: List<VideoItem>,
    visibleVideoRange: State<IntRange?>,
    gridState: HomeFeedGridState,
    columns: Int,
    requestSpec: HomeCoverRequestSpec,
    allowed: Boolean,
    isDataSaverActive: Boolean,
    isLowRamDevice: Boolean,
    isMeteredNetwork: Boolean,
    aheadCount: Int,
    isScrolling: State<Boolean>? = null,
    imageLoader: ImageLoader? = null,
    warmCoverTint: Boolean = false,
) {
    val context = LocalContext.current
    val loader = imageLoader ?: context.imageLoader
    val memory = LocalPageImageMemory.current
    val highPriorityMotionActive = HighPriorityMotionLock.isActive.collectAsState()
    val enabled = allowed && !memory.released && !isDataSaverActive && aheadCount > 0
    val generation = memory.generation
    val ledger = remember(loader, memory, generation) { HomeCoverPrefetchLedger() }
    // 配色来源切换时只取消取色子任务，图片预取继续消费当前窗口。
    val tintScope = if (warmCoverTint && enabled) {
        key(videos, requestSpec, ledger) { rememberCoroutineScope() }
    } else null
    val latestTintScope by rememberUpdatedState(tintScope)

    LaunchedEffect(
        context,
        loader,
        ledger,
        gridState,
        visibleVideoRange,
        isScrolling,
        videos,
        requestSpec,
        enabled,
        columns,
        isLowRamDevice,
        isMeteredNetwork,
    ) {
        if (!enabled) return@LaunchedEffect

        val maxItems = resolveCoverPreloadItemBudget(requestSpec.widthPx, requestSpec.heightPx)
        // maxItems 为 0（尺寸还没测量完）时不提前退出：窗口函数会返回空窗口，等尺寸就绪后
        // requestSpec 变化会重建效果，自然恢复预取。
        val windowFlow = MutableStateFlow(HomeCoverPreloadWindow())
        val inFlight = mutableSetOf<String>()

        memory.runPreload(generation) {
            launch {
                produceHomeCoverPreloadWindows(
                    motion = {
                        HomeCoverScrollMotion(
                            scrolling = isScrolling?.value == true || gridState.isScrollInProgress,
                            direction = when {
                                gridState.lastScrolledBackward -> HomeScrollDirection.BACKWARD
                                gridState.lastScrolledForward -> HomeScrollDirection.FORWARD
                                else -> HomeScrollDirection.IDLE
                            },
                            highPriorityMotionActive = highPriorityMotionActive.value,
                        )
                    },
                    visibleVideoRange = visibleVideoRange,
                    visibleItemCount = { gridState.visibleItemKeys().size },
                    totalItemCount = videos.size,
                    columns = columns,
                    isLowRamDevice = isLowRamDevice,
                    isMeteredNetwork = isMeteredNetwork,
                    maxItems = maxItems,
                    windowFlow = windowFlow,
                )
            }
            launch {
                consumeHomeCoverPreloadWindows(
                    windowFlow = windowFlow,
                    needsPreload = { index ->
                        val source = resolveHomeCoverImageSource(
                            resolvePreloadOfficial43Video(videos[index], requestSpec), false, requestSpec,
                        )
                        source.url.isNotBlank() && !ledger.isPrefetched(source.cacheKey)
                    },
                ) { lane, index, isCurrent ->
                    preloadHomeCover(
                        index = index,
                        lane = lane,
                        isCurrent = isCurrent,
                        videos = videos,
                        requestSpec = requestSpec,
                        ledger = ledger,
                        inFlight = inFlight,
                        context = context,
                        loader = loader,
                        tintScope = { latestTintScope },
                        memory = memory,
                        generation = generation,
                    )
                }
            }
        }
    }
}

/** 反向、起滚和停滚立即更新；同方向跨行仍限频。只取消旧的采样等待，加载由独立协程持有。 */
internal suspend fun produceHomeCoverPreloadWindows(
    motion: () -> HomeCoverScrollMotion,
    visibleVideoRange: State<IntRange?>,
    visibleItemCount: () -> Int,
    totalItemCount: Int,
    columns: Int,
    isLowRamDevice: Boolean,
    isMeteredNetwork: Boolean,
    maxItems: Int,
    windowFlow: MutableStateFlow<HomeCoverPreloadWindow>,
    uptimeMillis: () -> Long = SystemClock::uptimeMillis,
) {
    snapshotFlow(motion).collectLatest { movement ->
        var previousAnchorIndex: Int? = null
        var previousSampleMs = 0L
        var speedTier = HomeScrollSpeedTier.IDLE
        snapshotFlow { visibleVideoRange.value }.collect { visible ->
            val nowMs = uptimeMillis()
            val anchor = visible?.first
            val rowsPerSec = if (movement.scrolling && anchor != null && previousAnchorIndex != null) {
                resolveHomeScrollRowsPerSecond(
                    previousAnchorIndex = previousAnchorIndex!!,
                    currentAnchorIndex = anchor,
                    columns = columns,
                    elapsedMillis = nowMs - previousSampleMs,
                )
            } else {
                0f
            }
            speedTier = resolveHomeScrollSpeedTier(
                isScrolling = movement.scrolling,
                rowsPerSecond = rowsPerSec,
                previousTier = speedTier,
            )
            previousAnchorIndex = anchor
            previousSampleMs = nowMs

            windowFlow.value = resolveHomeCoverPreloadWindow(
                visibleVideoRange = visible,
                totalItemCount = totalItemCount,
                columns = columns,
                visibleRowCount = resolveHomeCoverVisibleRowCount(visibleItemCount(), columns),
                direction = movement.direction,
                isScrolling = movement.scrolling,
                isDataSaverActive = false,
                isLowRamDevice = isLowRamDevice,
                isMeteredNetwork = isMeteredNetwork,
                maxItems = maxItems,
                suspendForFastFlingOrMotion = movement.highPriorityMotionActive ||
                    speedTier == HomeScrollSpeedTier.FAST_FLING,
            )
            if (movement.scrolling) delay(HOME_COVER_PRELOAD_SCROLL_THROTTLE_MS)
        }
    }
}

/** 调度器已复核窗口与许可；同键去重在开始加载时占位，避免远场等待阻塞近场。 */
private suspend fun preloadHomeCover(
    index: Int,
    lane: BackgroundLane,
    isCurrent: () -> Boolean,
    videos: List<VideoItem>,
    requestSpec: HomeCoverRequestSpec,
    ledger: HomeCoverPrefetchLedger,
    inFlight: MutableSet<String>,
    context: Context,
    loader: ImageLoader,
    tintScope: () -> CoroutineScope?,
    memory: PageImageMemory,
    generation: Long,
) {
    val video = resolvePreloadOfficial43Video(videos[index], requestSpec)
    val source = resolveHomeCoverImageSource(video, false, requestSpec)
    if (source.url.isBlank() || ledger.isPrefetched(source.cacheKey)) return
    if (!inFlight.add(source.cacheKey)) return
    try {
        val result = loader.execute(
            buildHomeCoverPreloadRequest(
                context = context,
                source = source,
                requestSpec = requestSpec,
            ),
        )
        if (result is SuccessResult) {
            ledger.recordPrefetched(source.cacheKey)
            // 取色挂在页面效果作用域，不阻塞下一张封面；过期窗口不再追加预热。
            if (lane == BackgroundLane.NEAR && isCurrent()) {
                tintScope()?.launch {
                    memory.runPreload(generation) {
                        warmHomeCardCoverTint(context, source.cacheKey, source.url, isCurrent = isCurrent)
                    }
                }
            }
        }
    } finally {
        inFlight.remove(source.cacheKey)
    }
}

/**
 * 构造预取请求。
 *
 * 这六个字段是预取能否命中的全部原因，**不允许**在这里增加或删减：
 * - `data(source.url)`：与卡片一致，走同一套 URL 归一化与低画质策略；
 * - `size(requestSpec.widthPx, requestSpec.heightPx)`：尺寸不一致会让 Coil 认为需要重新采样；
 * - `homeCoverDecodePolicy()`：位图格式 / 色彩空间必须与卡片解码一致；
 * - `memoryCacheKey` / `diskCacheKey`：必须显式指定 cacheKey，否则 Coil 会按 request 参数哈希，
 *   预取与可见请求就会落到两个不同的缓存条目上；
 * - `backgroundImagePreload()`：标记为后台预取，让拦截器不做前台才需要的事。
 */
private fun buildHomeCoverPreloadRequest(
    context: Context,
    source: HomeCoverImageSource,
    requestSpec: HomeCoverRequestSpec,
): ImageRequest = ImageRequest.Builder(context)
    .data(source.url)
    .size(requestSpec.widthPx, requestSpec.heightPx)
    .homeCoverDecodePolicy()
    .memoryCacheKey(source.cacheKey)
    .diskCacheKey(source.cacheKey)
    .backgroundImagePreload()
    .build()
