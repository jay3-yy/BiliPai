package com.android.purebilibili.feature.download

import androidx.compose.runtime.Immutable
import com.android.purebilibili.data.model.response.BangumiDetail
import com.android.purebilibili.data.model.response.BangumiEpisode
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

@Immutable
internal data class BatchDownloadCandidate(
    val id: String,
    val bvid: String,
    val cid: Long,
    val title: String,
    val label: String,
    val groupKey: String = "",
    val groupTitle: String = "",
    val sectionId: Long = 0L,
    val sectionTitle: String = "",
    val episodeSortIndex: Int = 0,
    val episodeCount: Int = 1,
    val cover: String,
    val ownerName: String,
    val durationSeconds: Int = 0,
    val isVerticalVideo: Boolean = false,
    val selected: Boolean,
    val aid: Long = 0L,
    val ownerFace: String = "",
)

internal fun resolveBatchDownloadCandidates(
    info: ViewInfo,
    detailsByBvid: Map<String, ViewInfo> = emptyMap(),
): List<BatchDownloadCandidate> {
    val groupTitle = info.ugc_season?.title?.trim().orEmpty().ifBlank { info.title.trim() }
    val groupKey = info.ugc_season?.id
        ?.takeIf { it > 0L }
        ?.let { "ugc:$it" }
        ?: "ugc:${info.bvid}"
    val sections = info.ugc_season?.sections.orEmpty()
    val episodes = sections.flatMap { it.episodes }
    val knownPages = episodes.groupBy { it.bvid.trim() }.mapValues { (bvid, entries) ->
        // 详情分 P 优先；同稿件重复出现在不同分组时合并，不能重复加入任务。
        val detailPages = detailsByBvid[bvid]?.pages.orEmpty() +
            if (bvid == info.bvid) info.pages else emptyList()
        (detailPages + entries.flatMap { it.pages })
            .filter { it.cid > 0L }
            .distinctBy { it.cid }
            .sortedBy { it.page.takeIf { number -> number > 0 } ?: Int.MAX_VALUE }
    }
    val seasonCandidates = sections.flatMap { section ->
        val sectionTitle = section.title.trim()
        section.episodes.flatMap { episode ->
            val bvid = episode.bvid.trim()
            if (bvid.isBlank()) return@flatMap emptyList()
            val detail = detailsByBvid[bvid]
            val title = detail?.title?.trim().orEmpty().ifBlank {
                episode.arc?.title?.trim().orEmpty().ifBlank {
                    episode.title.trim().ifBlank { info.title }
                }
            }
            val cover = detail?.pic?.takeIf { it.isNotBlank() }
                ?: episode.arc?.pic?.takeIf { it.isNotBlank() } ?: info.pic
            val pages = knownPages[bvid].orEmpty()
            val seed = BatchDownloadCandidate(
                id = "$bvid#${episode.cid}",
                bvid = bvid,
                cid = episode.cid,
                title = title,
                label = title,
                groupKey = groupKey,
                groupTitle = groupTitle,
                sectionId = section.id,
                sectionTitle = sectionTitle,
                cover = cover,
                ownerName = detail?.owner?.name?.takeIf { it.isNotBlank() } ?: info.owner.name,
                ownerFace = detail?.owner?.face?.takeIf { it.isNotBlank() } ?: info.owner.face,
                durationSeconds = episode.arc?.duration?.coerceAtLeast(0) ?: 0,
                isVerticalVideo = detail?.dimension?.isVertical ?: (info.dimension?.isVertical == true),
                selected = bvid == info.bvid && episode.cid == info.cid,
                aid = detail?.aid?.takeIf { it > 0L } ?: episode.aid.takeIf { it > 0L }
                    ?: episode.arc?.aid ?: 0L,
            )
            if (pages.isEmpty()) {
                // 未取得分 P 资料时保留原条目，界面会单独提示尚未展开的稿件。
                if (episode.cid > 0L) listOf(seed) else emptyList()
            } else {
                pages.mapIndexed { index, page ->
                    val pageNo = page.page.takeIf { it > 0 } ?: index + 1
                    val partLabel = page.part.trim().ifBlank { title }
                    seed.copy(
                        id = "$bvid#${page.cid}",
                        cid = page.cid,
                        label = if (pages.size > 1) "P$pageNo $partLabel" else title,
                        durationSeconds = page.duration.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
                        selected = bvid == info.bvid && page.cid == info.cid,
                    )
                }
            }
        }
    }.distinctBy { it.id }

    if (seasonCandidates.isNotEmpty()) {
        return seasonCandidates.mapIndexed { index, candidate ->
            candidate.copy(episodeSortIndex = index + 1, episodeCount = seasonCandidates.size)
        }
    }

    val pageCandidates = info.pages.mapIndexedNotNull { index, page ->
        val cid = page.cid.takeIf { it > 0L } ?: return@mapIndexedNotNull null
        val pageNo = page.page.takeIf { it > 0 } ?: (index + 1)
        val partLabel = page.part.trim().ifBlank { info.title }
        BatchDownloadCandidate(
            id = "${info.bvid}#$cid",
            bvid = info.bvid,
            cid = cid,
            title = info.title,
            label = "P$pageNo $partLabel".trim(),
            groupKey = "bvid:${info.bvid}",
            groupTitle = info.title.trim(),
            episodeSortIndex = pageNo,
            episodeCount = 1,
            cover = info.pic,
            ownerName = info.owner.name,
            ownerFace = info.owner.face,
            durationSeconds = page.duration.toInt().coerceAtLeast(0),
            isVerticalVideo = info.dimension?.isVertical == true,
            selected = cid == info.cid,
            aid = info.aid,
        )
    }.distinctBy { it.id }
    if (pageCandidates.isNotEmpty()) {
        return pageCandidates.map { candidate ->
            candidate.copy(episodeCount = pageCandidates.size)
        }
    }
    return emptyList()
}

internal fun resolveBatchDownloadCandidate(
    info: ViewInfo,
    targetBvid: String,
    targetCid: Long
): BatchDownloadCandidate? {
    return resolveBatchDownloadCandidates(info)
        .firstOrNull { it.bvid == targetBvid && it.cid == targetCid }
}

internal fun buildBangumiBatchDownloadCandidates(
    detail: BangumiDetail,
    episodes: List<BangumiEpisode>,
    isCourse: Boolean,
    selectedEpisodeId: Long = 0L,
): List<BatchDownloadCandidate> {
    val ownerName = detail.upInfo?.uname.orEmpty()
    val ownerFace = detail.upInfo?.avatar.orEmpty()
    val groupPrefix = if (isCourse) "course" else "bangumi"
    val extraSections = detail.section.orEmpty().filter { !it.episodes.isNullOrEmpty() }
    val sectionMetaByEpisodeId = HashMap<Long, Pair<Long, String>>()
    if (extraSections.isNotEmpty()) {
        val mainSectionLabel = if (isCourse) localizedString(R.string.w13_dl_main_course, "正课") else localizedString(R.string.w13_dl_main_video, "正片")
        detail.episodes.orEmpty().forEach { ep ->
            sectionMetaByEpisodeId.putIfAbsent(ep.id, 0L to mainSectionLabel)
        }
        extraSections.forEach { sec ->
            val secTitle = sec.title.trim().ifBlank { localizedString(R.string.w13_dl_other_section, "其他分节") }
            sec.episodes.orEmpty().forEach { ep ->
                sectionMetaByEpisodeId.putIfAbsent(ep.id, sec.id to secTitle)
            }
        }
    }
    return episodes.mapIndexed { index, ep ->
        val epBvid = ep.bvid.ifBlank { "ep${ep.id}" }
        val fallbackLabel = if (isCourse) localizedString(R.string.w13_dl_lec_fmt, "第${index + 1}讲", index + 1) else localizedString(R.string.w13_dl_ep_fmt, "第${index + 1}集", index + 1)
        val label = listOf(ep.title, ep.longTitle)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { fallbackLabel }
        val (sectionId, sectionTitle) = sectionMetaByEpisodeId[ep.id] ?: (0L to "")
        BatchDownloadCandidate(
            id = "$epBvid#${ep.cid}",
            bvid = epBvid,
            cid = ep.cid,
            title = detail.title.ifBlank { label },
            label = label,
            groupKey = "$groupPrefix:${detail.seasonId}",
            groupTitle = detail.title,
            sectionId = sectionId,
            sectionTitle = sectionTitle,
            episodeSortIndex = index + 1,
            episodeCount = episodes.size,
            cover = ep.cover.ifBlank { detail.cover },
            ownerName = ownerName,
            ownerFace = ownerFace,
            durationSeconds = (ep.duration / 1000L)
                .coerceAtLeast(0L)
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt(),
            selected = ep.id == selectedEpisodeId,
            aid = ep.aid,
        )
    }.distinctBy { it.id }
}


internal fun regroupCompletedDownloadCandidates(
    tasks: Map<String, DownloadTask>,
    group: DownloadListEntry.MultiPartGroup,
    candidates: List<BatchDownloadCandidate>,
): Map<String, DownloadTask> {
    val targetGroup = group.groupKey
    if (group.tasks.none { seed -> tasks[seed.id]?.let(::resolveDownloadGroupBucketKey) == targetGroup }) return tasks
    val candidatesByMedia = candidates.associateBy { it.bvid to it.cid }
    val relatedGroups = candidates.asSequence().map { it.groupKey }.filter { it.isNotBlank() }.flatMap { key ->
        when {
            key.startsWith("ugc:") -> sequenceOf(key, "season:${key.substringAfter(':')}")
            key.startsWith("season:") -> sequenceOf(key, "ugc:${key.substringAfter(':')}")
            else -> sequenceOf(key)
        }
    }.toSet()
    val isCollection = relatedGroups.any {
        it.startsWith("ugc:") || it.startsWith("season:") || it.startsWith("bangumi:") || it.startsWith("course:")
    }
    val matchingLegacyBuckets = if (isCollection) {
        tasks.values.asSequence()
            .filterNot { it.isAudioOnly }
            .groupBy(::resolveDownloadGroupBucketKey)
            .filter { (key, bucket) ->
                key?.startsWith("bvid:") == true && bucket.all { (it.bvid to it.cid) in candidatesByMedia }
            }
            .keys
    } else {
        emptySet()
    }

    return tasks.mapValues { (_, task) ->
        val candidate = candidatesByMedia[task.bvid to task.cid]
        val existingGroup = resolveDownloadGroupBucketKey(task)
        if (task.isComplete && !task.isAudioOnly && candidate != null && existingGroup != null &&
            (existingGroup == targetGroup || existingGroup in relatedGroups || existingGroup in matchingLegacyBuckets)
        ) {
            task.copy(
                groupKey = targetGroup,
                groupTitle = group.groupTitle.ifBlank { candidate.groupTitle },
                episodeSortIndex = candidate.episodeSortIndex,
                episodeCount = candidate.episodeCount,
            )
        } else {
            task
        }
    }
}
