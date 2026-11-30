package com.android.purebilibili.feature.download

import com.android.purebilibili.core.store.PlaybackCompletionBehavior
import com.android.purebilibili.feature.video.viewmodel.PlaybackEndAction
import com.android.purebilibili.feature.video.viewmodel.resolvePlaybackEndAction
import java.io.File

private val PAGE_LABEL_REGEX = Regex("""^\s*[Pp](\d+)\b""")
private val CHINESE_EPISODE_REGEX = Regex("""第\s*(\d+)\s*[集话讲章回期]""")
private val EP_PREFIX_REGEX = Regex("""\b[Ee][Pp]?\s*(\d+)\b""")

internal fun resolveOfflineEpisodeQueue(
    tasks: Collection<DownloadTask>,
    currentTask: DownloadTask
): List<DownloadTask> {
    val currentGroupKey = resolveDownloadGroupBucketKey(currentTask)
    return tasks
        .filter { candidate ->
            candidate.isComplete &&
                candidate.isAudioOnly == currentTask.isAudioOnly &&
                candidate.filePath?.let { File(it).exists() } == true &&
                resolveDownloadGroupBucketKey(candidate) == currentGroupKey
        }
        .groupBy { it.bvid to it.cid }
        .values
        .map { variants ->
            variants.firstOrNull { it.id == currentTask.id } ?: variants.maxBy { it.createdAt }
        }
        .sortedWith(
            compareBy<DownloadTask>(
                { resolveOfflineEpisodeSortIndex(it) },
                { it.createdAt },
                { it.cid }
            )
        )
}

internal fun resolveAllOfflinePlayableTasks(
    tasks: Collection<DownloadTask>,
    isAudioOnly: Boolean,
    currentGroupKey: String? = null,
    currentTaskId: String? = null,
): List<DownloadTask> {
    return tasks
        .filter { candidate ->
            candidate.isComplete &&
                candidate.isAudioOnly == isAudioOnly &&
                candidate.filePath?.let { File(it).exists() } == true
        }
        .groupBy { it.bvid to it.cid }
        .values
        .map { variants ->
            variants.firstOrNull { it.id == currentTaskId } ?: variants.maxBy { it.createdAt }
        }
        .sortedWith(
            compareByDescending<DownloadTask> { task ->
                currentGroupKey != null && resolveDownloadGroupBucketKey(task) == currentGroupKey
            }
                .thenBy { resolveOfflineEpisodeSortIndex(it) }
                .thenByDescending { it.createdAt }
        )
}

internal fun resolveOfflineEpisodeSortIndex(task: DownloadTask): Int {
    if (task.episodeSortIndex > 0) return task.episodeSortIndex
    val candidates = listOf(task.episodeLabel.orEmpty(), task.title)
    for (text in candidates) {
        val fromLabel = PAGE_LABEL_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: CHINESE_EPISODE_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: EP_PREFIX_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (fromLabel != null && fromLabel > 0) return fromLabel
    }
    return Int.MAX_VALUE
}

internal fun resolveOfflinePlayerDisplayTitle(task: DownloadTask): String {
    val groupTitle = task.groupTitle?.trim().orEmpty()
    val episode = task.episodeLabel?.trim().orEmpty()
    val rawTitle = task.title.trim()
    val leaf = when {
        episode.isNotEmpty() && rawTitle.isNotEmpty() && episode != rawTitle && !rawTitle.contains(episode) ->
            "$rawTitle · $episode"
        episode.isNotEmpty() -> episode
        else -> rawTitle
    }
    return if (groupTitle.isNotEmpty() && leaf.isNotEmpty() && groupTitle != leaf && !leaf.startsWith(groupTitle)) {
        "$groupTitle · $leaf"
    } else {
        leaf.ifEmpty { groupTitle }
    }
}

internal fun resolveOfflineEpisodeAfterPlayback(
    queue: List<DownloadTask>,
    currentIndex: Int,
    behavior: PlaybackCompletionBehavior,
    autoPlayEnabled: Boolean,
): DownloadTask? {
    if (currentIndex !in queue.indices) return null
    val nextEpisode = queue.getOrNull(currentIndex + 1)
    return when (
        resolvePlaybackEndAction(
            behavior = behavior,
            autoPlayEnabled = autoPlayEnabled,
            isExternalPlaylist = false,
            externalPlaylistAutoContinueEnabled = false,
            hasNextPage = nextEpisode != null,
            hasNextSeasonEpisode = false,
        )
    ) {
        PlaybackEndAction.AUTO_CONTINUE, PlaybackEndAction.PLAY_NEXT_IN_PLAYLIST -> nextEpisode
        PlaybackEndAction.PLAY_NEXT_IN_PLAYLIST_LOOP -> nextEpisode ?: queue.first()
        PlaybackEndAction.REPEAT_CURRENT -> queue[currentIndex]
        PlaybackEndAction.STOP -> null
    }
}
