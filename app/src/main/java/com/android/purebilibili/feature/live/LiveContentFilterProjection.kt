package com.android.purebilibili.feature.live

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
import kotlinx.coroutines.flow.filterNotNull

internal fun StateFlow<LiveListUiState>.filteredLiveContent(
    scope: CoroutineScope,
    snapshots: Flow<ContentFilterSnapshot> = ContentFilterRules.current.filterNotNull(),
): StateFlow<LiveListUiState> {
    val contentRooms = ContentListProjection<LiveRoomItem>()
    val followedRooms = ContentListProjection<LiveRoomItem>()
    return contentFiltered(scope, snapshots) { state, rules ->
        state.copy(
            // 仅过滤展示列表；原始分页保留，撤销或删除规则后可直接恢复。
            contentItems = contentRooms.filter(state.contentItems, rules) { room ->
                // 直播标题/主播名/分区名单在内容过滤插件中管理，也必须随插件开关生效。
                val match = rules.liveBlockMatch(room.title, room.uname, room.areaName)
                if (match != null) {
                    recordFilteredLiveRoom(room, match.first.reason, match.second)
                    false
                } else {
                    true
                }
            }.toImmutableList(),
            followItems = followedRooms.filter(state.followItems, rules) { room ->
                val match = rules.liveBlockMatch(room.title, room.uname, room.areaName)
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

internal fun ContentFilterSnapshot.liveBlockMatch(
    title: String,
    upName: String,
    areaName: String = "",
    ignoreAreas: Boolean = false,
): Pair<com.android.purebilibili.core.store.LiveBlockField, String>? {
    if (!keywordFilteringEnabled) return null
    val rules = if (ignoreAreas) liveBlocks.copy(areas = emptySet()) else liveBlocks
    return rules.firstMatch(title, upName, areaName)
}

internal fun recordFilteredLiveRoom(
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

internal fun recordFilteredLiveRoom(
    room: com.android.purebilibili.data.model.response.LiveRoom,
    reason: com.android.purebilibili.core.store.ContentFilterReason,
    matchedRule: String,
) {
    if (room.roomid <= 0L && room.title.isBlank()) return
    ContentFilterHistory.record(
        FilteredContentKind.LIVE,
        ContentFilterHit(
            id = if (room.roomid > 0L) room.roomid.toString() else room.title,
            text = room.title,
            author = room.uname,
            reason = reason,
            authorMid = room.uid,
            matchedRule = matchedRule,
        ),
    )
}
