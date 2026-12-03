package com.android.purebilibili.feature.download

import com.android.purebilibili.core.store.PlaybackCompletionBehavior
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OfflineEpisodeQueuePolicyTest {

    @Test
    fun resolveOfflineEpisodeQueue_prefersSharedGroupKeyAcrossDifferentBvids() {
        val first = completedTask(
            taskIdSuffix = "ep1",
            bvid = "BVep1",
            cid = 101L,
            groupKey = "ugc:42",
            episodeSortIndex = 1
        )
        val second = completedTask(
            taskIdSuffix = "ep2",
            bvid = "BVep2",
            cid = 102L,
            groupKey = "ugc:42",
            episodeSortIndex = 2
        )
        val other = completedTask(
            taskIdSuffix = "other",
            bvid = "BVother",
            cid = 201L,
            groupKey = "ugc:100",
            episodeSortIndex = 1
        )

        val queue = resolveOfflineEpisodeQueue(
            tasks = listOf(second, other, first),
            currentTask = second
        )

        assertEquals(listOf(first.id, second.id), queue.map { it.id })
    }

    @Test
    fun resolveOfflineEpisodeQueue_fallsBackToSameBvidAndPageLabelOrdering() {
        val second = completedTask(
            taskIdSuffix = "page2",
            bvid = "BVsame",
            cid = 102L,
            episodeLabel = "P2 第二集"
        )
        val first = completedTask(
            taskIdSuffix = "page1",
            bvid = "BVsame",
            cid = 101L,
            episodeLabel = "P1 第一集"
        )

        val queue = resolveOfflineEpisodeQueue(
            tasks = listOf(second, first),
            currentTask = second
        )

        assertEquals(listOf(first.id, second.id), queue.map { it.id })
    }

    @Test
    fun legacyCacheAndSupplementJoinTheSameQueueFromEitherEpisode() {
        val old = completedTask("legacy", "BVseed", 10L, episodeSortIndex = 1)
        val supplement = completedTask("supplement", "BVnext", 20L, groupKey = "bvid:BVseed", episodeSortIndex = 2)
        val other = completedTask("unrelated", "BVseed", 30L, groupKey = "ugc:99")
        val tasks = listOf(supplement, other, old)

        assertEquals(listOf(old, supplement), resolveOfflineEpisodeQueue(tasks, old))
        assertEquals(listOf(old, supplement), resolveOfflineEpisodeQueue(tasks, supplement))
    }

    @Test
    fun supplementRegroupsPreviouslySplitEpisodesWithoutMovingOtherCollections() {
        val first = completedTask("original", "BVfirst", 11L).copy(lastPlaybackPositionMs = 50_000L)
        val second = completedTask("split", "BVsecond", 22L, groupKey = "ugc:42").copy(
            exportedFileUri = "content://example/media/second",
        )
        val third = completedTask("alias", "BVthird", 33L, groupKey = "season:42")
        val otherCollection = second.copy(quality = 120, groupKey = "collection:favorite:88")
        val paused = third.copy(quality = 64, status = DownloadStatus.PAUSED)
        val tasks = listOf(first, second, third, otherCollection, paused).associateBy { it.id }
        val group = DownloadListEntry.MultiPartGroup(
            bvid = first.bvid,
            groupTitle = "原合集",
            tasks = listOf(first),
            groupKey = "bvid:BVfirst",
        )
        val candidates = listOf(first, second, third).mapIndexed { index, task ->
            BatchDownloadCandidate(
                id = "${task.bvid}#${task.cid}",
                bvid = task.bvid,
                cid = task.cid,
                title = task.title,
                label = "第 ${index + 1} 集",
                groupKey = "ugc:42",
                episodeSortIndex = index + 1,
                episodeCount = 3,
                cover = task.cover,
                ownerName = task.ownerName,
                selected = false,
            )
        }

        val regrouped = regroupCompletedDownloadCandidates(tasks, group, candidates)
        val restoredFirst = regrouped.getValue(first.id)
        val restoredSecond = regrouped.getValue(second.id)
        val queue = resolveOfflineEpisodeQueue(regrouped.values, restoredFirst)
        assertEquals(listOf(first.id, second.id, third.id), queue.map { it.id })
        assertEquals(first.lastPlaybackPositionMs, restoredFirst.lastPlaybackPositionMs)
        assertEquals(second.filePath, restoredSecond.filePath)
        assertEquals(second.exportedFileUri, restoredSecond.exportedFileUri)
        assertEquals(otherCollection, regrouped[otherCollection.id])
        assertEquals(paused, regrouped[paused.id])
    }

    @Test
    fun playbackCompletionUsesCachedEpisodesWithoutTreatingDuplicateQualitiesAsNext() {
        val first = completedTask("page1", "BVsame", 101L, episodeSortIndex = 1)
        val second = completedTask("page2", "BVsame", 102L, episodeSortIndex = 2)
        val otherQuality = first.copy(quality = 64, createdAt = first.createdAt + 1)
        val queue = resolveOfflineEpisodeQueue(listOf(otherQuality, second, first), first)

        assertEquals(listOf(first.id, second.id), queue.map { it.id })
        assertEquals(
            second,
            resolveOfflineEpisodeAfterPlayback(queue, 0, PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC, true),
        )
        assertNull(resolveOfflineEpisodeAfterPlayback(queue, 0, PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC, false))
        assertNull(resolveOfflineEpisodeAfterPlayback(queue, 0, PlaybackCompletionBehavior.STOP_AFTER_CURRENT, true))
        assertNull(resolveOfflineEpisodeAfterPlayback(queue, 1, PlaybackCompletionBehavior.PLAY_IN_ORDER, true))
        assertEquals(first, resolveOfflineEpisodeAfterPlayback(queue, 1, PlaybackCompletionBehavior.LOOP_PLAYLIST, true))
    }

    @Test
    fun resolveOfflineEpisodeSortIndex_recognizesChineseAndEpLabels_andFormatsDisplayTitle() {
        val third = completedTask("ep3", "BV3", 3L, episodeLabel = "第3讲 实战", groupKey = "course:10")
            .copy(title = "完整课程", groupTitle = "完整课程")
        val first = completedTask("ep1", "BV1", 1L, episodeLabel = "EP1 导学", groupKey = "course:10")
            .copy(title = "完整课程", groupTitle = "完整课程")

        val queue = resolveOfflineEpisodeQueue(listOf(third, first), first)
        assertEquals(listOf(first.id, third.id), queue.map { it.id })
        assertEquals("完整课程 · 第3讲 实战", resolveOfflinePlayerDisplayTitle(third))
    }

    @Test
    fun resolveAllOfflinePlayableTasks_prioritizesCurrentGroupAndFiltersAudioMode() {
        val currentGroup = completedTask("g1", "BVg1", 10L, groupKey = "season:5", episodeSortIndex = 2)
        val otherVideo = completedTask("o1", "BVo1", 20L, groupKey = "season:99", episodeSortIndex = 1)
        val audioOnly = completedTask("a1", "BVa1", 30L).copy(isAudioOnly = true)

        val library = resolveAllOfflinePlayableTasks(
            tasks = listOf(otherVideo, audioOnly, currentGroup),
            isAudioOnly = false,
            currentGroupKey = "season:5",
        )

        assertEquals(listOf(currentGroup.id, otherVideo.id), library.map { it.id })
    }

    @Test
    fun missingSplitAudioDoesNotHideAPlayableVersionOfTheEpisode() {
        val first = completedTask("first", "BV1", 1L, "season:1", 1)
        val second = completedTask("second", "BV2", 2L, "season:1", 2)
        val incomplete = second.copy(
            quality = 126,
            createdAt = second.createdAt + 1,
            localAudioTrackPath = second.filePath + ".missing.m4a",
        )

        assertEquals(listOf(first, second), resolveOfflineEpisodeQueue(listOf(first, incomplete, second), first))
    }

    private fun completedTask(
        taskIdSuffix: String,
        bvid: String,
        cid: Long,
        groupKey: String? = null,
        episodeSortIndex: Int = 0,
        episodeLabel: String? = null
    ): DownloadTask {
        val file = File.createTempFile(taskIdSuffix, ".mp4").apply { deleteOnExit() }
        return DownloadTask(
            bvid = bvid,
            cid = cid,
            title = "离线视频",
            episodeLabel = episodeLabel,
            groupKey = groupKey,
            episodeSortIndex = episodeSortIndex,
            cover = "cover",
            ownerName = "UP",
            ownerFace = "",
            duration = 120,
            quality = 80,
            qualityDesc = "1080P",
            videoUrl = "",
            audioUrl = "",
            status = DownloadStatus.COMPLETED,
            progress = 1f,
            filePath = file.absolutePath
        )
    }
}
