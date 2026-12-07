package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.UgcEpisode
import com.android.purebilibili.data.model.response.UgcSeason
import com.android.purebilibili.data.model.response.UgcSection
import com.android.purebilibili.feature.video.playback.next.inPublishOrder
import com.android.purebilibili.feature.video.playback.next.publishTimestamp

enum class CollectionSortMode(
    val label: String,
    @androidx.annotation.StringRes val labelRes: Int,
) {
    ASCENDING("正序", com.android.purebilibili.R.string.w10v_sort_asc),
    DESCENDING("倒序", com.android.purebilibili.R.string.w10v_sort_desc),
    RECENT("最近观看", com.android.purebilibili.R.string.w10v_sort_recent),
}

@androidx.compose.runtime.Composable
internal fun CollectionSortMode.localizedLabel(): String =
    androidx.compose.ui.res.stringResource(labelRes)

internal fun resolveCurrentUgcEpisodeIndex(
    episodes: List<UgcEpisode>,
    currentBvid: String,
    currentCid: Long
): Int {
    if (currentBvid.isBlank()) return -1
    if (currentCid > 0L) {
        val exactIndex = episodes.indexOfFirst { episode ->
            episode.bvid == currentBvid && episode.cid == currentCid
        }
        if (exactIndex >= 0) return exactIndex
    }
    return episodes.indexOfFirst { episode -> episode.bvid == currentBvid }
}

internal fun resolveCurrentUgcEpisodeLazyListIndex(
    sections: List<UgcSection>,
    currentBvid: String,
    currentCid: Long
): Int {
    if (currentBvid.isBlank()) return -1
    var lazyIndex = 0
    sections.forEach { section ->
        lazyIndex += 1 // 分区标题
        section.episodes.forEach { episode ->
            if (isCurrentUgcEpisode(currentBvid, currentCid, episode)) {
                return lazyIndex
            }
            lazyIndex += 1
        }
    }
    return -1
}

internal fun isCurrentUgcEpisode(
    currentBvid: String,
    currentCid: Long,
    episode: UgcEpisode
): Boolean {
    if (episode.bvid != currentBvid) return false
    return currentCid <= 0L || episode.cid <= 0L || episode.cid == currentCid
}

internal fun sortCollectionEpisodes(
    episodes: List<UgcEpisode>,
    sortMode: CollectionSortMode,
    currentBvid: String,
    currentCid: Long
): List<UgcEpisode> {
    return when (sortMode) {
        CollectionSortMode.ASCENDING -> episodes.inPublishOrder()
        CollectionSortMode.DESCENDING -> episodes.inPublishOrder().asReversed()
        CollectionSortMode.RECENT -> {
            val currentIndex = resolveCurrentUgcEpisodeIndex(
                episodes = episodes,
                currentBvid = currentBvid,
                currentCid = currentCid
            )
            if (currentIndex !in episodes.indices) {
                episodes
            } else {
                buildList(episodes.size) {
                    add(episodes[currentIndex])
                    episodes.forEachIndexed { index, episode ->
                        if (index != currentIndex) add(episode)
                    }
                }
            }
        }
    }
}

internal fun resolveCollectionSortLabel(
    sortMode: CollectionSortMode,
    context: android.content.Context? = null,
): String {
    return when (sortMode) {
        CollectionSortMode.ASCENDING -> context?.getString(com.android.purebilibili.R.string.w10v_sort_asc) ?: "正序"
        CollectionSortMode.DESCENDING -> context?.getString(com.android.purebilibili.R.string.w10v_sort_desc) ?: "倒序"
        CollectionSortMode.RECENT -> context?.getString(com.android.purebilibili.R.string.w10v_sort_recent_short) ?: "最近"
    }
}

internal fun resolveCollectionSubscriptionId(ugcSeason: UgcSeason): Long {
    if (ugcSeason.id > 0L) return ugcSeason.id
    return ugcSeason.sections
        .firstOrNull { section -> section.season_id > 0L }
        ?.season_id
        ?: 0L
}

internal fun resolveCurrentUgcEpisodeAid(
    episodes: List<UgcEpisode>,
    currentBvid: String,
    currentCid: Long
): Long {
    if (currentBvid.isBlank()) return 0L
    if (currentCid > 0L) {
        val exactEpisode = episodes.firstOrNull { episode ->
            episode.bvid == currentBvid && episode.cid == currentCid
        }
        if (exactEpisode != null) return exactEpisode.aid
    }
    return episodes.firstOrNull { episode -> episode.bvid == currentBvid }?.aid ?: 0L
}

internal fun resolveCollectionEpisodePublishTimeText(
    episode: UgcEpisode,
    nowMs: Long = System.currentTimeMillis(),
    publishTimeFormatter: (Long, Long) -> String = { ts, now -> FormatUtils.formatPublishTime(timestampSeconds = ts, nowMs = now) },
): String {
    val timestamp = episode.publishTimestamp() ?: return ""
    val formattedTime = publishTimeFormatter(timestamp, nowMs)
    return formattedTime.takeIf { it.isNotBlank() }?.let {
        com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10v_published_at_fmt, it) ?: "发布于 $it"
    }.orEmpty()
}
