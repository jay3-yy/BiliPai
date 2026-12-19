package com.android.purebilibili.feature.video.screen

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.feature.common.resolveIndexedVideoLazyKey
import com.android.purebilibili.feature.video.ui.components.RELATED_VIDEO_GRID_COLUMNS

internal enum class RelatedListHost(val headerCount: Int, private val namespace: String) {
    Intro(1, "video_related_row"),
    Tablet(0, "tablet_related_row");

    fun rowKey(row: Int, first: RelatedVideo): String = resolveIndexedVideoLazyKey(
        namespace = namespace, index = row, bvid = first.bvid, aid = first.aid, cid = first.cid,
    )
}

internal val LocalRelatedReadingPosition = staticCompositionLocalOf<RelatedReadingPosition?> { null }

/** 两个列表独立测量。只在旧列表离开时取一次位置，推荐页尚未打开时保留锚点。 */
internal class RelatedReadingPosition {
    private var source: RelatedListHost? = null
    private var anchor: RelatedRowAnchor? = null

    fun restore(host: RelatedListHost, state: LazyListState, videos: List<RelatedVideo>) {
        val saved = anchor ?: return
        // 单栏状态由详情页持有，双栏推荐页则可能在切换页签后重建。
        if (source == host && host == RelatedListHost.Intro) return
        val target = saved.indexAfterReorder(videos, firstRowIndex = host.headerCount)
            ?: return
        state.requestScrollToItem(target, -saved.offsetPx)
    }

    fun capture(host: RelatedListHost, state: LazyListState, videos: List<RelatedVideo>) {
        val index = state.firstVisibleItemIndex
        val row = index - host.headerCount
        if (row < 0) {
            // 用户仍在读简介，不能因横屏推荐页的默认首行而跳过简介。
            anchor = null
            source = null
            return
        }
        val first = videos.getOrNull(row * RELATED_VIDEO_GRID_COLUMNS) ?: return
        if (first.bvid.isBlank()) return
        val item = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
        if (item.key != host.rowKey(row, first)) return
        if (host == RelatedListHost.Tablet && row == 0 && item.offset == 0 && anchor == null) return
        source = host
        anchor = RelatedRowAnchor(first.bvid, first.cid, row, index, item.offset)
    }
}

@Composable
internal fun RelatedReadingPositionEffect(
    host: RelatedListHost,
    state: LazyListState,
    videos: List<RelatedVideo>,
) {
    val position = LocalRelatedReadingPosition.current ?: return
    if (videos.isEmpty()) return
    val intro = LocalIntroReadingPosition.current
    if (host == RelatedListHost.Tablet) TrackTabletReadingList(state, intro = false)
    val latestVideos = rememberUpdatedState(videos)
    DisposableEffect(position, host, state, intro) {
        if (host == RelatedListHost.Tablet || intro?.tabletIntroSelected != true) {
            position.restore(host, state, videos)
        }
        onDispose {
            if (host == RelatedListHost.Intro || intro?.tabletIntroSelected != true) {
                position.capture(host, state, latestVideos.value)
            }
        }
    }
}
