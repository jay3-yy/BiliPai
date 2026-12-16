package com.android.purebilibili.feature.home

import com.android.purebilibili.data.model.response.Owner
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.plugin.VideoTagFilter
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeFeedBackgroundMergeTest {
    private fun videos(vararg ids: String) = ids.map { VideoItem(bvid = it) }

    @Test
    fun appendKeepsOrderAndRemovesCrossPageDuplicates() = runTest {
        val result = prepareHomeFeedMerge(
            videos("A", "B"), videos("B", "C", "C", "D"),
            isLoadMore = true, isIncrementalRefresh = false, keySelector = { it.bvid },
        )
        assertEquals(listOf("A", "B", "C", "D"), result.videos.map { it.bvid })
        assertEquals(listOf("C", "D"), result.incomingVideos.map { it.bvid })
    }

    @Test
    fun recommendationReusesAvatarsAcrossDifferentVideosAndPages() = runTest {
        val knownOwner = Owner(mid = 42L, face = "https://example.com/known.jpg")
        val otherOwner = Owner(mid = 43L, face = "https://example.com/other.jpg")
        val retained = VideoItem(bvid = "retained", owner = knownOwner.copy(face = ""))
        val previous = VideoItem(bvid = "previous", owner = otherOwner)
        val source = VideoItem(bvid = "source", owner = knownOwner)
        val samePage = VideoItem(bvid = "same-page", owner = knownOwner.copy(face = ""))
        val nextPage = VideoItem(bvid = "next-page", owner = otherOwner.copy(face = ""))
        val unknown = VideoItem(bvid = "unknown", owner = Owner(mid = 44L))

        val result = prepareHomeFeedMerge(
            currentVideos = listOf(retained, previous),
            responseVideos = listOf(source, samePage, nextPage, unknown),
            isLoadMore = true, isIncrementalRefresh = false, keySelector = VideoItem::bvid,
            reuseRecommendationAvatars = true,
        )

        assertEquals(
            listOf(
                retained.copy(owner = knownOwner),
                previous,
                source,
                samePage.copy(owner = knownOwner),
                nextPage.copy(owner = otherOwner),
                unknown,
            ),
            result.videos,
        )
    }

    @Test
    fun recommendationEnrichesRetainedCardWhenPageContainsOnlyDuplicates() = runTest {
        val video = VideoItem(bvid = "retained", owner = Owner(mid = 42L))
        val updated = video.copy(owner = video.owner.copy(face = "https://example.com/face.jpg"))

        val result = prepareHomeFeedMerge(
            currentVideos = listOf(video), responseVideos = listOf(updated),
            isLoadMore = true, isIncrementalRefresh = false, keySelector = VideoItem::bvid,
            reuseRecommendationAvatars = true,
        )

        assertEquals(emptyList(), result.incomingVideos)
        assertEquals(listOf(updated), result.videos)
    }

    @Test
    fun rebaseDoesNotRestoreACardRemovedWhileRequestWasRunning() = runTest {
        val result = prepareHomeFeedMerge(
            currentVideos = videos("B"), responseVideos = videos("A", "C"),
            isLoadMore = true, isIncrementalRefresh = false, keySelector = { it.bvid },
            requestVideos = videos("A", "B"),
        )
        assertEquals(listOf("B", "C"), result.videos.map { it.bvid })
    }

    @Test
    fun incrementalRefreshPreservesEvenBatchAndAddedCount() = runTest {
        val result = prepareHomeFeedMerge(
            videos("A", "B"), videos("B", "C", "D", "E"),
            isLoadMore = false, isIncrementalRefresh = true, keySelector = { it.bvid },
        )
        assertEquals(listOf("C", "D", "A", "B"), result.videos.map { it.bvid })
        assertEquals(2, result.addedCount)
    }

    @Test
    fun replacementRefreshKeepsExistingSelectionRules() = runTest {
        val result = prepareHomeFeedMerge(
            videos("A"), videos("A", "B", "B"),
            isLoadMore = false, isIncrementalRefresh = false, keySelector = { it.bvid },
        )
        assertEquals(listOf("A", "B"), result.videos.map { it.bvid })
    }

    @Test
    fun foregroundRefreshPrependsNewCardsWithoutReplacingLoadedPages() = runTest {
        val result = prepareHomeFeedMerge(
            currentVideos = videos("first-page", "second-page"),
            responseVideos = videos("new", "first-page", "new", "dismissed"),
            isLoadMore = false,
            isIncrementalRefresh = false,
            keySelector = VideoItem::bvid,
            requestVideos = videos("first-page", "second-page", "dismissed"),
            preserveLoadedPages = true,
        )
        assertEquals(listOf("new", "first-page", "second-page"), result.videos.map { it.bvid })
    }

    @Test
    fun incrementalRefreshAppliesTagRulesToRetainedCardsAndCountsOnlyNewCards() = runTest {
        val tagFilter = VideoTagFilter(
            loadTags = { id ->
                if (id == "blocked") listOf("剧透") else listOf("日常")
            },
            requestScope = backgroundScope,
            requestIntervalMs = 0L,
        )
        val filter: suspend (List<VideoItem>) -> List<VideoItem> = { items ->
            tagFilter.filter(items, listOf("剧透"), VideoItem::bvid)
        }
        val result = prepareHomeFeedMerge(
            currentVideos = videos("blocked", "retained"),
            responseVideos = filter(videos("blocked", "new1", "new2")),
            isLoadMore = false,
            isIncrementalRefresh = true,
            keySelector = { it.bvid },
            filterRetainedVideos = filter,
        )
        assertEquals(listOf("new1", "new2", "retained"), result.videos.map { it.bvid })
        assertEquals(2, result.addedCount)
    }

    @Test
    fun collectMissingHomeAvatarMidsDeduplicatesAndSkipsAttemptedAndValid() {
        val items = listOf(
            VideoItem(bvid = "1", owner = Owner(mid = 100L, face = "")),
            VideoItem(bvid = "2", owner = Owner(mid = 100L, face = "")),
            VideoItem(bvid = "3", owner = Owner(mid = 200L, face = "https://example.com/200.jpg")),
            VideoItem(bvid = "4", owner = Owner(mid = 0L, face = "")),
            VideoItem(bvid = "5", owner = Owner(mid = 300L, face = "")),
            VideoItem(bvid = "6", owner = Owner(mid = 400L, face = "")),
        )
        assertEquals(
            listOf(100L, 400L),
            collectMissingHomeAvatarMids(items, attemptedMids = setOf(300L), maxCount = 2),
        )
    }

    @Test
    fun applyResolvedHomeAvatarsOnlyUpdatesBlankFaces() {
        val existingFace = "https://example.com/existing.jpg"
        val resolvedFace = "https://example.com/resolved.jpg"
        val items = listOf(
            VideoItem(bvid = "1", owner = Owner(mid = 100L, face = "")),
            VideoItem(bvid = "2", owner = Owner(mid = 200L, face = existingFace)),
            VideoItem(bvid = "3", owner = Owner(mid = 300L, face = "")),
        )
        val updated = applyResolvedHomeAvatars(
            videos = items,
            resolvedFaces = mapOf(100L to resolvedFace, 200L to "https://example.com/override.jpg", 300L to ""),
        )
        assertEquals(resolvedFace, updated[0].owner.face)
        assertEquals(existingFace, updated[1].owner.face)
        assertEquals("", updated[2].owner.face)
    }
}
