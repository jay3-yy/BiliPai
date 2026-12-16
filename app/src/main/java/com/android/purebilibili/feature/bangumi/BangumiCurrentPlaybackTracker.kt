package com.android.purebilibili.feature.bangumi

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal data class BangumiCurrentPlayback(
    val seasonId: Long,
    val episodeId: Long,
)

/** 详情与播放器使用不同 ViewModel，这里只共享当前内容身份，不保存播放器或账号数据。 */
internal object BangumiCurrentPlaybackTracker {
    private val currentState = MutableStateFlow<BangumiCurrentPlayback?>(null)
    val current = currentState.asStateFlow()

    fun update(seasonId: Long, episodeId: Long) {
        if (seasonId <= 0L || episodeId <= 0L) return
        val next = BangumiCurrentPlayback(seasonId = seasonId, episodeId = episodeId)
        currentState.update { current -> if (current == next) current else next }
    }
}
