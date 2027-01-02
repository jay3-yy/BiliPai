package com.android.purebilibili.feature.download

import androidx.compose.runtime.Immutable
import com.android.purebilibili.core.util.PinyinUtils
import java.text.Collator
import java.util.Locale
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal enum class DownloadListFilterMode(
    val label: String,
) {
    ALL("全部"),
    IN_PROGRESS("进行中"),
    COMPLETED("已完成"),
    GROUPS("合集/分P"),
    AUDIO_ONLY("纯音频"),
}

internal enum class DownloadListSortOrder(
    val storageKey: String,
    val label: String,
) {
    RECENT_FIRST("recent_first", "最近缓存"),
    OLDEST_FIRST("oldest_first", "最早缓存"),
    SIZE_DESC("size_desc", "文件从大到小"),
    DURATION_DESC("duration_desc", "时长从长到短"),
    TITLE_ASC("title_asc", "标题 A-Z"),
    STATUS_FIRST("status_first", "下载中优先"),
    ;

    companion object {
        fun fromStorageKey(raw: String?): DownloadListSortOrder {
            return entries.firstOrNull { it.storageKey == raw } ?: RECENT_FIRST
        }
    }
}

internal fun resolveDownloadTaskSortSizeBytes(task: DownloadTask): Long {
    if (task.fileSize > 0L) return task.fileSize
    val assetBytes = task.assets.sumOf { asset ->
        maxOf(asset.totalBytes, asset.downloadedBytes, 0L)
    }
    return maxOf(task.downloadedSize.coerceAtLeast(0L), assetBytes)
}

internal fun resolveDownloadStatusSortRank(status: DownloadStatus): Int = when (status) {
    DownloadStatus.DOWNLOADING,
    DownloadStatus.MERGING -> 0
    DownloadStatus.QUEUED,
    DownloadStatus.PENDING -> 1
    DownloadStatus.PAUSED -> 2
    DownloadStatus.FAILED -> 3
    DownloadStatus.COMPLETED -> 4
}

internal fun matchesDownloadTaskQuery(
    task: DownloadTask,
    query: String,
): Boolean {
    val tokens = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return true
    return tokens.all { token -> matchesDownloadTaskToken(task, token) }
}

private fun matchesDownloadTaskToken(
    task: DownloadTask,
    token: String,
): Boolean {
    if (PinyinUtils.matches(task.title, token)) return true
    if (task.ownerName.isNotBlank() && PinyinUtils.matches(task.ownerName, token)) return true
    val episodeLabel = task.episodeLabel
    if (!episodeLabel.isNullOrBlank() && PinyinUtils.matches(episodeLabel, token)) return true
    val groupTitle = task.groupTitle
    if (!groupTitle.isNullOrBlank() && PinyinUtils.matches(groupTitle, token)) return true
    if (task.bvid.contains(token, ignoreCase = true)) return true
    if (task.qualityDesc.contains(token, ignoreCase = true)) return true
    if (task.isAudioOnly && (PinyinUtils.matches("音频", token) || "audio".contains(token, ignoreCase = true))) {
        return true
    }
    return false
}

internal fun filterAndSortDownloadTasks(
    tasks: Collection<DownloadTask>,
    query: String,
    sortOrder: DownloadListSortOrder,
): List<DownloadTask> {
    val filtered = if (query.isBlank()) {
        tasks.toList()
    } else {
        tasks.filter { matchesDownloadTaskQuery(it, query) }
    }
    if (filtered.size <= 1) return filtered
    return filtered.sortedWith(resolveDownloadTaskComparator(sortOrder))
}

private fun resolveDownloadTaskComparator(
    sortOrder: DownloadListSortOrder,
): Comparator<DownloadTask> {
    return when (sortOrder) {
        DownloadListSortOrder.RECENT_FIRST -> compareByDescending<DownloadTask> { it.createdAt }
            .thenBy { it.episodeSortIndex }
            .thenBy { it.id }

        DownloadListSortOrder.OLDEST_FIRST -> compareBy<DownloadTask> { it.createdAt }
            .thenBy { it.episodeSortIndex }
            .thenBy { it.id }

        DownloadListSortOrder.SIZE_DESC -> compareByDescending<DownloadTask> { resolveDownloadTaskSortSizeBytes(it) }
            .thenByDescending { it.createdAt }
            .thenBy { it.id }

        DownloadListSortOrder.DURATION_DESC -> compareByDescending<DownloadTask> { it.duration }
            .thenByDescending { it.createdAt }
            .thenBy { it.id }

        DownloadListSortOrder.TITLE_ASC -> {
            val collator = Collator.getInstance(Locale.CHINA)
            Comparator<DownloadTask> { a, b ->
                val titleCompare = collator.compare(a.title.trim(), b.title.trim())
                if (titleCompare != 0) return@Comparator titleCompare
                val episodeCompare = a.episodeSortIndex.compareTo(b.episodeSortIndex)
                if (episodeCompare != 0) return@Comparator episodeCompare
                val timeCompare = b.createdAt.compareTo(a.createdAt)
                if (timeCompare != 0) return@Comparator timeCompare
                a.id.compareTo(b.id)
            }
        }

        DownloadListSortOrder.STATUS_FIRST -> compareBy<DownloadTask> { resolveDownloadStatusSortRank(it.status) }
            .thenByDescending { it.createdAt }
            .thenBy { it.episodeSortIndex }
            .thenBy { it.id }
    }
}

@Immutable
internal sealed interface DownloadListEntry {
    val key: String
    val tasks: List<DownloadTask>

    @Immutable
    data class Single(val task: DownloadTask) : DownloadListEntry {
        override val key: String get() = task.id
        override val tasks: List<DownloadTask> get() = listOf(task)
    }

    @Immutable
    data class MultiPartGroup(
        val bvid: String,
        val groupTitle: String,
        override val tasks: List<DownloadTask>,
        val groupKey: String = bvid,
        val isCollectionGroup: Boolean = false,
        val groupTypeBadge: String = localizedString(R.string.w13_dl_badge_part, "分P"),
    ) : DownloadListEntry {
        override val key: String get() = "group_$groupKey"
        val primaryTask: DownloadTask get() = tasks.first()
    }
}

internal fun resolveDownloadGroupBucketKey(task: DownloadTask): String? {
    val explicit = task.groupKey?.trim()?.takeIf { it.isNotEmpty() }
    val base = explicit ?: task.bvid.trim().takeIf { it.isNotEmpty() }?.let { "bvid:$it" } ?: return null
    return if (task.isAudioOnly && !base.endsWith(":audio") && !base.startsWith("bangumi-audio:")) {
        "$base:audio"
    } else {
        base
    }
}

internal fun resolveMultiPartGroupTitle(tasks: List<DownloadTask>): String {
    val explicit = tasks.firstNotNullOfOrNull { it.groupTitle?.trim()?.takeIf(String::isNotEmpty) }
    if (explicit != null) return explicit
    val first = tasks.firstOrNull() ?: return ""
    val rawTitle = first.title.trim()
    val label = first.episodeLabel?.trim().orEmpty()
    if (label.isNotEmpty()) {
        for (separator in listOf(" - ", " · ")) {
            val suffix = "$separator$label"
            if (rawTitle.endsWith(suffix) && rawTitle.length > suffix.length) {
                return rawTitle.removeSuffix(suffix).trim()
            }
        }
    }
    return rawTitle
}

/**
 * 将同一合集、课程或同一 BV 号下的多个分P任务合并为单个分组条目；单集单P视频保持独立卡片。
 * 分组在列表中的位置保持其首个任务在当前排序下的位置，组内按集数/分P序号升序排列。
 */
internal fun buildDownloadListEntries(
    tasks: List<DownloadTask>,
    groupMultiPart: Boolean,
): List<DownloadListEntry> {
    if (!groupMultiPart || tasks.size <= 1) {
        return tasks.map(DownloadListEntry::Single)
    }
    val groupedByBucket = LinkedHashMap<String, MutableList<DownloadTask>>()
    tasks.forEach { task ->
        val bucketKey = resolveDownloadGroupBucketKey(task)
        if (bucketKey != null) {
            groupedByBucket.getOrPut(bucketKey) { mutableListOf() }.add(task)
        }
    }
    val emittedBuckets = HashSet<String>()
    val entries = ArrayList<DownloadListEntry>(tasks.size)
    tasks.forEach { task ->
        val bucketKey = resolveDownloadGroupBucketKey(task)
        if (bucketKey == null) {
            entries.add(DownloadListEntry.Single(task))
            return@forEach
        }
        val bucket = groupedByBucket[bucketKey].orEmpty()
        if (bucket.size <= 1) {
            entries.add(DownloadListEntry.Single(task))
        } else if (emittedBuckets.add(bucketKey)) {
            val orderedParts = bucket.sortedWith(
                compareBy<DownloadTask>(
                    { resolveOfflineEpisodeSortIndex(it) },
                    { it.createdAt },
                    { it.cid },
                    { it.id },
                )
            )
            val distinctBvids = orderedParts.map { it.bvid.trim() }.filter { it.isNotEmpty() }.distinct()
            val isCollectionGroup = distinctBvids.size > 1 ||
                bucketKey.startsWith("ugc:") ||
                bucketKey.startsWith("course:") ||
                bucketKey.startsWith("bangumi-audio:") ||
                orderedParts.any { it.isCourse || it.pgcSeasonId > 0L }
            val groupTypeBadge = when {
                orderedParts.all { it.isAudioOnly } -> localizedString(R.string.w13_audio, "音频")
                orderedParts.any { it.isCourse } -> localizedString(R.string.w13_dl_badge_course, "课程")
                orderedParts.any { it.pgcSeasonId > 0L } -> localizedString(R.string.w13_dl_badge_episode, "剧集")
                isCollectionGroup -> localizedString(R.string.w13_dl_badge_collection, "合集")
                else -> localizedString(R.string.w13_dl_badge_part, "分P")
            }
            entries.add(
                DownloadListEntry.MultiPartGroup(
                    bvid = orderedParts.first().bvid.trim(),
                    groupTitle = resolveMultiPartGroupTitle(orderedParts),
                    tasks = orderedParts,
                    groupKey = bucketKey,
                    isCollectionGroup = isCollectionGroup,
                    groupTypeBadge = groupTypeBadge,
                )
            )
        }
    }
    return entries
}

internal fun filterDownloadListEntries(
    entries: List<DownloadListEntry>,
    filterMode: DownloadListFilterMode,
    allTasks: Collection<DownloadTask> = entries.flatMap { it.tasks },
): List<DownloadListEntry> = when (filterMode) {
    DownloadListFilterMode.ALL -> entries
    DownloadListFilterMode.IN_PROGRESS -> entries.filter { entry ->
        entry.tasks.any { !it.isComplete }
    }
    DownloadListFilterMode.COMPLETED -> entries.filter { entry ->
        entry.tasks.any { it.isComplete }
    }
    DownloadListFilterMode.GROUPS -> {
        val countsByGroup = allTasks.groupingBy(::resolveDownloadGroupBucketKey).eachCount()
        entries.filter { entry ->
            entry is DownloadListEntry.MultiPartGroup || entry.tasks.any { task ->
                val key = resolveDownloadGroupBucketKey(task)
                val hasCollectionKey = !task.isAudioOnly && key != null &&
                    (key.startsWith("ugc:") || key.startsWith("season:") || key.startsWith("collection:"))
                task.episodeCount > 1 || task.pgcSeasonId > 0L || task.episodeSortIndex > 1 ||
                    (countsByGroup[key] ?: 0) > 1 || hasCollectionKey
            }
        }
    }
    DownloadListFilterMode.AUDIO_ONLY -> entries.filter { entry ->
        entry.tasks.any { it.isAudioOnly }
    }
}

internal fun resolveDownloadFilterCounts(
    entries: List<DownloadListEntry>,
    allTasks: Collection<DownloadTask> = entries.flatMap { it.tasks },
): Map<DownloadListFilterMode, Int> {
    return DownloadListFilterMode.entries.associateWith { mode ->
        filterDownloadListEntries(entries, mode, allTasks).size
    }
}

internal fun resolveDownloadSelectionAllToggle(
    visibleCompletedIds: Set<String>,
    currentSelected: Set<String>,
): Set<String> {
    if (visibleCompletedIds.isEmpty()) return currentSelected
    val allVisibleSelected = visibleCompletedIds.all { it in currentSelected }
    return if (allVisibleSelected) {
        currentSelected - visibleCompletedIds
    } else {
        currentSelected + visibleCompletedIds
    }
}

internal fun resolveMostRecentOfflineResumeTask(
    tasks: Collection<DownloadTask>,
    minResumePositionMs: Long = 5_000L,
    isPlayable: (DownloadTask) -> Boolean,
): DownloadTask? {
    return tasks
        .asSequence()
        .filter { task ->
            task.isComplete &&
                task.lastPlaybackPositionMs > minResumePositionMs &&
                isPlayable(task)
        }
        .sortedWith(
            compareByDescending<DownloadTask> { it.lastPlayedAt }
                .thenByDescending { it.lastPlaybackPositionMs }
                .thenByDescending { it.createdAt }
        )
        .firstOrNull()
}
