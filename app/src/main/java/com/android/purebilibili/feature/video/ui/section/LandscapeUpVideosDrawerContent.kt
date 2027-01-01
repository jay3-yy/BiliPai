package com.android.purebilibili.feature.video.ui.section

import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.WbiKeyManager
import com.android.purebilibili.core.network.WbiUtils
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.LocalizedFormatUtils
import com.android.purebilibili.data.model.response.SpaceVideoItem
import com.android.purebilibili.feature.common.resolveIndexedVideoLazyKey
import com.android.purebilibili.feature.home.components.cards.VideoCardCoverDurationText
import com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale
import com.android.purebilibili.feature.video.ui.overlay.LandscapeEndDrawerLayoutPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val LANDSCAPE_UP_VIDEOS_PAGE_SIZE = 20

private data class UpVideosPageResult(
    val items: List<SpaceVideoItem>,
    val totalCount: Int,
)

private suspend fun fetchUpVideosPage(mid: Long, page: Int): UpVideosPageResult =
    withContext(Dispatchers.IO) {
        val (imgKey, subKey) = WbiKeyManager.getWbiKeys().getOrThrow()
        val params = WbiUtils.sign(
            mapOf(
                "mid" to mid.toString(),
                "pn" to page.toString(),
                "ps" to LANDSCAPE_UP_VIDEOS_PAGE_SIZE.toString(),
                "order" to "pubdate",
            ),
            imgKey,
            subKey,
        )
        val resp = NetworkModule.spaceApi.getSpaceVideos(params)
        if (resp.code != 0) {
            error("space videos api error: code=${resp.code}, msg=${resp.message}")
        }
        val list = resp.data?.list?.vlist.orEmpty().filter { it.bvid.isNotBlank() }
        val total = resp.data?.page?.count ?: list.size
        UpVideosPageResult(items = list, totalCount = total)
    }

/** 横屏右侧抽屉：当前 UP 主投稿视频列表（支持分页加载与失败重试）。 */
@Composable
internal fun LandscapeUpVideosDrawerContent(
    ownerMid: Long,
    currentBvid: String,
    layoutPolicy: LandscapeEndDrawerLayoutPolicy,
    onVideoClick: (String, Bundle?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accountIdentity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val sessionKey = ownerMid to accountIdentity.mid
    var items by remember(sessionKey) { mutableStateOf<List<SpaceVideoItem>>(emptyList()) }
    var loadingInitial by remember(sessionKey) { mutableStateOf(false) }
    var loadingMore by remember(sessionKey) { mutableStateOf(false) }
    var loadError by remember(sessionKey) { mutableStateOf(false) }
    var nextPage by remember(sessionKey) { mutableIntStateOf(1) }
    var hasMore by remember(sessionKey) { mutableStateOf(true) }
    var reloadNonce by remember(sessionKey) { mutableIntStateOf(0) }
    val listState = remember(sessionKey) { LazyListState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(sessionKey, reloadNonce) {
        if (ownerMid <= 0L) return@LaunchedEffect
        if (items.isNotEmpty() && reloadNonce == 0) return@LaunchedEffect
        loadingInitial = true
        loadError = false
        try {
            val page = fetchUpVideosPage(mid = ownerMid, page = 1)
            items = page.items
            nextPage = 2
            hasMore = page.items.isNotEmpty() && page.items.size < page.totalCount
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            loadError = true
        } finally {
            loadingInitial = false
        }
    }

    LaunchedEffect(listState, sessionKey) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val total = layout.totalItemsCount
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && lastVisible >= total - 4
        }.distinctUntilChanged().collect { nearEnd ->
            if (!nearEnd || loadingInitial || loadingMore || !hasMore || ownerMid <= 0L) return@collect
            val pageToLoad = nextPage
            loadingMore = true
            try {
                val page = fetchUpVideosPage(mid = ownerMid, page = pageToLoad)
                val existingBvids = items.asSequence().map { it.bvid }.toHashSet()
                val appended = page.items.filter { it.bvid !in existingBvids }
                items = items + appended
                nextPage = pageToLoad + 1
                hasMore = appended.isNotEmpty() && items.size < page.totalCount
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                hasMore = false
            } finally {
                loadingMore = false
            }
        }
    }

    when {
        loadingInitial && items.isEmpty() -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AppCircularProgressIndicator(modifier = Modifier.size(28.dp))
            }
        }
        loadError && items.isEmpty() -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(layoutPolicy.listContentPaddingDp.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AppText(
                    text = stringResource(R.string.vp_ov_up_videos_load_failed),
                    color = AppContentColors.secondaryText(),
                    fontSize = layoutPolicy.itemTitleFontSp.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))
                AppButton(
                    onClick = { scope.launch { reloadNonce++ } },
                ) {
                    AppText(
                        text = stringResource(R.string.vp_ov_up_videos_retry),
                        fontSize = layoutPolicy.followButtonFontSp.sp,
                    )
                }
            }
        }
        items.isEmpty() -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AppText(
                    text = stringResource(R.string.vp_ov_up_videos_empty),
                    color = AppContentColors.secondaryText(),
                    fontSize = layoutPolicy.itemTitleFontSp.sp,
                )
            }
        }
        else -> {
            val currentItemIndex = remember(items, currentBvid) {
                items.indexOfFirst { it.bvid == currentBvid }
            }
            LazyColumn(
                state = listState,
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(layoutPolicy.listContentPaddingDp.dp),
                verticalArrangement = Arrangement.spacedBy(layoutPolicy.listItemSpacingDp.dp),
            ) {
                itemsIndexed(
                    items = items,
                    key = { index, item ->
                        resolveIndexedVideoLazyKey(
                            namespace = "overlay_up_videos",
                            index = index,
                            bvid = item.bvid,
                            aid = item.aid,
                            cid = 0L,
                        )
                    },
                ) { index, video ->
                    val isCurrent = video.bvid == currentBvid
                    LandscapeUpVideoRow(
                        video = video,
                        layoutPolicy = layoutPolicy,
                        isCurrent = isCurrent,
                        onClick = {
                            if (isCurrent) return@LandscapeUpVideoRow
                            val switchDirection = resolveVerticalDrawerItemSwitchDirection(
                                targetIndex = index,
                                currentIndex = currentItemIndex,
                            )
                            onVideoClick(
                                video.bvid,
                                com.android.purebilibili.feature.video.screen.buildVideoNavigationOptions(
                                    coverUrl = FormatUtils.fixImageUrl(video.pic),
                                    switchDirection = switchDirection.wireValue,
                                ),
                            )
                        },
                    )
                }
                if (loadingMore) {
                    item(key = "overlay_up_videos_loading_more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppCircularProgressIndicator(modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LandscapeUpVideoRow(
    video: SpaceVideoItem,
    layoutPolicy: LandscapeEndDrawerLayoutPolicy,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val coverAspectRatio = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(layoutPolicy.videoItemHeightDp.dp)
            .clickable(enabled = !isCurrent, onClick = onClick)
            .background(
                if (isCurrent) AppContentColors.primaryText().copy(alpha = 0.1f) else Color.Transparent,
                AppShapes.container(ContainerLevel.Tag),
            )
            .padding(4.dp),
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(coverAspectRatio)
                .fillMaxHeight()
                .clip(AppShapes.container(ContainerLevel.Tag)),
        ) {
            PageAwareAsyncImage(
                model = FormatUtils.fixImageUrl(video.pic),
                contentDescription = null,
                contentScale = resolveHomeFeedCoverContentScale(coverAspectRatio),
                modifier = Modifier.fillMaxSize(),
            )
            if (video.length.isNotBlank()) {
                VideoCardCoverDurationText(
                    text = video.length,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(horizontal = 2.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            AppText(
                text = video.title,
                color = if (isCurrent) AppContentColors.accent() else AppContentColors.primaryText(),
                fontSize = layoutPolicy.itemTitleFontSp.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = (layoutPolicy.itemTitleFontSp + 3).sp,
            )
            val metaText = buildString {
                if (video.play > 0) {
                    append(FormatUtils.formatStat(video.play.toLong()))
                }
                if (video.created > 0L) {
                    if (isNotEmpty()) append(" · ")
                    append(LocalizedFormatUtils.formatPublishTime(context, video.created))
                }
            }
            if (metaText.isNotBlank()) {
                AppText(
                    text = metaText,
                    color = AppContentColors.secondaryText(),
                    fontSize = layoutPolicy.itemMetaFontSp.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
