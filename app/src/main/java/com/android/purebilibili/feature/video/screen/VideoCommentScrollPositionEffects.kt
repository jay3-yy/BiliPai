package com.android.purebilibili.feature.video.screen

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import com.android.purebilibili.feature.video.viewmodel.CommentUiState
import kotlinx.coroutines.flow.distinctUntilChanged

private class CommentListHandoff {
    var active: LazyListState? = null
}

// 双栏在 LookaheadScope 中测量。回到单栏时只交接位置，避免旧列表继续把普通测量当作过渡测量。
@Composable
internal fun rememberDetailCommentListState(bvid: String, useTabletLayout: Boolean): LazyListState {
    val handoff = remember(bvid) { CommentListHandoff() }
    val list = rememberSaveable(bvid, useTabletLayout, saver = LazyListState.Saver) {
        val previous = handoff.active
        LazyListState(
            firstVisibleItemIndex = previous?.firstVisibleItemIndex ?: 0,
            firstVisibleItemScrollOffset = previous?.firstVisibleItemScrollOffset ?: 0,
        )
    }
    SideEffect { handoff.active = list }
    return list
}

/** 排序是两个详情列表的共同内容身份；隐藏的模式也不能继续保留旧排序的锚点。 */
@Composable
internal fun VideoCommentScrollPositionEffects(
    commentState: State<CommentUiState>,
    inlineList: LazyListState,
    landscapeList: LazyListState,
) {
    val activeInlineList = rememberUpdatedState(inlineList)
    LaunchedEffect(commentState, landscapeList) {
        var previousSort = commentState.value.sortMode
        snapshotFlow { commentState.value.sortMode }.distinctUntilChanged().collect { sort ->
            if (sort != previousSort) {
                activeInlineList.value.requestScrollToItem(0)
                landscapeList.requestScrollToItem(0)
                previousSort = sort
            }
        }
    }
}
