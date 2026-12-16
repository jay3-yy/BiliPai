package com.android.purebilibili.feature.live

import android.content.Context
import com.android.purebilibili.core.filter.ContentListProjection
import com.android.purebilibili.core.filter.contentFiltered
import com.android.purebilibili.core.store.ContentFilterHistory
import com.android.purebilibili.core.store.ContentFilterHit
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.core.store.FilteredContentKind
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

internal fun StateFlow<LiveListUiState>.filteredLiveContent(
    context: Context,
    scope: CoroutineScope,
    snapshots: Flow<ContentFilterSnapshot> = ContentFilterRules.observeSettings(context),
): StateFlow<LiveListUiState> {
    val rooms = ContentListProjection<LiveRoomItem>()
    return contentFiltered(scope, snapshots) { state, rules ->
        state.copy(
            // 仅过滤展示列表；原始分页保留，撤销或删除规则后可直接恢复。
            contentItems = rooms.filter(state.contentItems, rules) { room ->
                val match = rules.liveBlocks.firstMatch(room.title, room.uname)
                if (match != null) {
                    recordFilteredLiveRoom(room, match.first.reason, match.second)
                    false
                } else {
                    true
                }
            }.toImmutableList(),
        )
    }
}

private fun recordFilteredLiveRoom(
    room: LiveRoomItem,
    reason: com.android.purebilibili.core.store.ContentFilterReason,
    matchedRule: String,
) {
    if (room.roomId <= 0L && room.title.isBlank()) return
    ContentFilterHistory.record(
        FilteredContentKind.LIVE,
        ContentFilterHit(
            id = if (room.roomId > 0L) room.roomId.toString() else room.title,
            text = room.title,
            author = room.uname,
            reason = reason,
            authorMid = room.uid,
            matchedRule = matchedRule,
        ),
    )
}
