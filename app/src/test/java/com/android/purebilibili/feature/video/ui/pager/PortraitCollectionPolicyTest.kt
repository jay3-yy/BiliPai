package com.android.purebilibili.feature.video.ui.pager

import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.data.model.response.UgcEpisode
import com.android.purebilibili.data.model.response.UgcSeason
import com.android.purebilibili.data.model.response.UgcSection
import com.android.purebilibili.data.model.response.ViewInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PortraitCollectionPolicyTest {

    @Test
    fun multiPageFollowUps_returnRemainingPartsAfterCurrent() {
        val info = ViewInfo(
            bvid = "BV1multi",
            aid = 1L,
            cid = 10L,
            title = "Multi",
            pages = listOf(
                Page(cid = 10L, page = 1, part = "P1"),
                Page(cid = 20L, page = 2, part = "P2"),
                Page(cid = 30L, page = 3, part = "P3")
            )
        )

        val followUps = resolvePortraitMultiPageFollowUps(info, currentCid = 10L)

        assertEquals(listOf(20L, 30L), followUps.map { it.cid })
        assertEquals(listOf("P2", "P3"), followUps.map { it.title })
        assertTrue(followUps.all { it.bvid == "BV1multi" })
    }

    @Test
    fun seasonEpisodes_areInjectedBidirectionallyAroundCurrentEpisode() {
        val season = UgcSeason(
            id = 9L,
            title = "Season",
            cover = "https://cover",
            sections = listOf(
                UgcSection(
                    episodes = listOf(
                        UgcEpisode(bvid = "BV_EP1", cid = 100L, title = "一"),
                        UgcEpisode(bvid = "BV_EP2", cid = 200L, title = "二"),
                        UgcEpisode(bvid = "BV_EP3", cid = 300L, title = "三")
                    )
                )
            )
        )
        val info = ViewInfo(
            bvid = "BV_EP2",
            aid = 12L,
            cid = 200L,
            title = "EP2",
            ugc_season = season
        )

        val neighbors = resolvePortraitCollectionNeighbors(info, currentCid = 200L, enabled = true)

        assertEquals(
            listOf("BV_EP1"),
            neighbors.previous.mapNotNull { resolvePortraitPagePlaybackIdentity(it)?.bvid }
        )
        assertEquals(
            listOf("BV_EP3"),
            neighbors.followUps.mapNotNull { resolvePortraitPagePlaybackIdentity(it)?.bvid }
        )
        assertTrue(neighbors.previous.all { (it as? ViewInfo)?.ugc_season == season })
        assertTrue(neighbors.followUps.all { (it as? ViewInfo)?.ugc_season == season })
    }

    @Test
    fun seasonEpisodes_respectReverseSortOrder() {
        val season = UgcSeason(
            id = 9L,
            title = "Season",
            sections = listOf(
                UgcSection(
                    episodes = listOf(
                        UgcEpisode(bvid = "BV_EP1", cid = 100L, title = "一"),
                        UgcEpisode(bvid = "BV_EP2", cid = 200L, title = "二"),
                        UgcEpisode(bvid = "BV_EP3", cid = 300L, title = "三")
                    )
                )
            )
        )
        val info = ViewInfo(bvid = "BV_EP2", cid = 200L, ugc_season = season)

        val neighbors = resolvePortraitCollectionNeighbors(
            info = info,
            currentCid = 200L,
            enabled = true,
            reverseSeason = true,
        )

        assertEquals(
            listOf("BV_EP3"),
            neighbors.previous.mapNotNull { resolvePortraitPagePlaybackIdentity(it)?.bvid }
        )
        assertEquals(
            listOf("BV_EP1"),
            neighbors.followUps.mapNotNull { resolvePortraitPagePlaybackIdentity(it)?.bvid }
        )
    }

    @Test
    fun multiPageInsideSeason_traversesPagesBeforeCrossingIntoSeasonEpisodes() {
        val season = UgcSeason(
            id = 10L,
            title = "Season",
            sections = listOf(
                UgcSection(
                    episodes = listOf(
                        UgcEpisode(bvid = "BV_EP1", cid = 100L, title = "EP1"),
                        UgcEpisode(bvid = "BV_EP2", cid = 201L, title = "EP2"),
                        UgcEpisode(bvid = "BV_EP3", cid = 300L, title = "EP3"),
                    )
                )
            )
        )
        val info = ViewInfo(
            bvid = "BV_EP2",
            cid = 202L,
            pages = listOf(
                Page(cid = 201L, page = 1, part = "P1"),
                Page(cid = 202L, page = 2, part = "P2"),
                Page(cid = 203L, page = 3, part = "P3"),
            ),
            ugc_season = season,
        )

        val neighbors = resolvePortraitCollectionNeighbors(info = info, currentCid = 202L, enabled = true)

        assertEquals(
            listOf("BV_EP1#100", "BV_EP2#201"),
            neighbors.previous.mapNotNull {
                resolvePortraitPagePlaybackIdentity(it)?.let { id -> "${id.bvid}#${id.cid}" }
            }
        )
        assertEquals(
            listOf("BV_EP2#203", "BV_EP3#300"),
            neighbors.followUps.mapNotNull {
                resolvePortraitPagePlaybackIdentity(it)?.let { id -> "${id.bvid}#${id.cid}" }
            }
        )
    }

    @Test
    fun disabledCollectionSwipe_returnsEmptyNeighbors() {
        val info = ViewInfo(
            bvid = "BV_EP1",
            cid = 10L,
            pages = listOf(Page(cid = 10L, page = 1), Page(cid = 20L, page = 2)),
        )
        val neighbors = resolvePortraitCollectionNeighbors(info, currentCid = 10L, enabled = false)
        assertTrue(neighbors.previous.isEmpty())
        assertTrue(neighbors.followUps.isEmpty())
    }

    @Test
    fun bidirectionalInjectionPlan_skipsAlreadyPresentIdentities() {
        val pageItems = listOf(
            ViewInfo(bvid = "BV_EP1", cid = 100L),
            ViewInfo(bvid = "BV_EP2", cid = 200L),
            RelatedVideo(bvid = "BV_REL", cid = 999L),
        )
        val plan = resolvePortraitCollectionBidirectionalInjectionPlan(
            pageItems = pageItems,
            currentPage = 1,
            neighbors = PortraitCollectionNeighbors(
                previous = listOf(ViewInfo(bvid = "BV_EP1", cid = 100L)),
                followUps = listOf(
                    ViewInfo(bvid = "BV_EP2", cid = 200L),
                    ViewInfo(bvid = "BV_EP3", cid = 300L),
                ),
            )
        )
        assertTrue(plan.previous.isEmpty())
        assertEquals(
            listOf("BV_EP3"),
            plan.followUps.mapNotNull { resolvePortraitPagePlaybackIdentity(it)?.bvid }
        )
    }

    @Test
    fun expandPortraitSeasonQueue_onlyActivatesForEntryOrExplicitlySelectedSeasons() {
        assertTrue(
            shouldExpandPortraitSeasonQueue(
                currentBvid = "BV_ENTRY",
                initialEntryBvid = "BV_ENTRY",
                seasonId = 99L,
                activatedSeasonIds = emptySet(),
            )
        )
        assertTrue(
            shouldExpandPortraitSeasonQueue(
                currentBvid = "BV_EP2",
                initialEntryBvid = "BV_ENTRY",
                seasonId = 99L,
                activatedSeasonIds = setOf(99L),
            )
        )
        assertFalse(
            shouldExpandPortraitSeasonQueue(
                currentBvid = "BV_REC_IN_OTHER_SEASON",
                initialEntryBvid = "BV_ENTRY",
                seasonId = 100L,
                activatedSeasonIds = setOf(99L),
            )
        )

        // When includeSeason=false (incidental recommendation video), season episodes are not injected
        // while multi-P parts of that video still work.
        val season = UgcSeason(
            id = 100L,
            title = "Other Season",
            sections = listOf(
                UgcSection(
                    episodes = listOf(
                        UgcEpisode(bvid = "BV_REC", cid = 10L, title = "Ep1"),
                        UgcEpisode(bvid = "BV_REC_2", cid = 20L, title = "Ep2"),
                    )
                )
            )
        )
        val info = ViewInfo(
            bvid = "BV_REC",
            cid = 10L,
            pages = listOf(Page(cid = 10L, page = 1, part = "P1"), Page(cid = 11L, page = 2, part = "P2")),
            ugc_season = season,
        )
        val neighbors = resolvePortraitCollectionNeighbors(
            info = info,
            currentCid = 10L,
            enabled = true,
            includeSeason = false,
        )
        assertTrue(neighbors.previous.isEmpty())
        assertEquals(
            listOf("BV_REC#11"),
            neighbors.followUps.mapNotNull {
                resolvePortraitPagePlaybackIdentity(it)?.let { id -> "${id.bvid}#${id.cid}" }
            }
        )
    }

    @Test
    fun autoContinue_allowsSameBvidMultiPAndSeasonNext() {
        val current = RelatedVideo(bvid = "BV1", cid = 1L, title = "P1")
        val nextPart = RelatedVideo(bvid = "BV1", cid = 2L, title = "P2")
        val related = RelatedVideo(bvid = "BV_OTHER", cid = 9L, title = "Related")

        assertTrue(
            shouldPortraitAutoContinueToNextItem(
                currentItem = current,
                nextItem = nextPart
            )
        )
        assertFalse(
            shouldPortraitAutoContinueToNextItem(
                currentItem = current,
                nextItem = related
            )
        )

        val seasonInfo = ViewInfo(
            bvid = "BV_EP1",
            cid = 1L,
            ugc_season = UgcSeason(
                sections = listOf(
                    UgcSection(
                        episodes = listOf(
                            UgcEpisode(bvid = "BV_EP1", cid = 1L),
                            UgcEpisode(bvid = "BV_EP2", cid = 2L)
                        )
                    )
                )
            )
        )
        assertTrue(
            shouldPortraitAutoContinueToNextItem(
                currentItem = RelatedVideo(bvid = "BV_EP1", cid = 1L),
                nextItem = RelatedVideo(bvid = "BV_EP2", cid = 2L),
                currentLoadedInfo = seasonInfo
            )
        )
    }

    @Test
    fun injectionPlan_skipsAlreadyPresentIdentities() {
        val pageItems = listOf(
            ViewInfo(bvid = "BV1", cid = 1L),
            RelatedVideo(bvid = "BV1", cid = 2L),
            RelatedVideo(bvid = "BV_REL", cid = 9L)
        )
        val plan = resolvePortraitCollectionInjectionPlan(
            pageItems = pageItems,
            currentPage = 0,
            followUps = listOf(
                RelatedVideo(bvid = "BV1", cid = 2L, title = "dup"),
                RelatedVideo(bvid = "BV1", cid = 3L, title = "P3")
            )
        )

        assertEquals(listOf(3L), plan.map { it.cid })
    }

    @Test
    fun mediaId_encodesCidForMultiP() {
        assertEquals("BV1#42", resolvePortraitMediaId("BV1", 42L))
        assertEquals("BV1", resolvePortraitMediaId("BV1", 0L))
    }

    @Test
    fun skipReload_requiresMatchingCidAwareMediaId() {
        assertTrue(
            shouldSkipPortraitReloadForCurrentMedia(
                currentPlayingBvid = "BV1",
                targetBvid = "BV1",
                currentPlayerMediaId = "BV1#2",
                targetCid = 2L,
                currentPlayingCid = 2L
            )
        )
        assertFalse(
            shouldSkipPortraitReloadForCurrentMedia(
                currentPlayingBvid = "BV1",
                targetBvid = "BV1",
                currentPlayerMediaId = "BV1#1",
                targetCid = 2L,
                currentPlayingCid = 1L
            )
        )
    }

    @Test
    fun collectionPageIndex_prefersExactCidAndCanReuseAnUnresolvedCard() {
        val pages = listOf(
            RelatedVideo(bvid = "BV1", cid = 1L),
            RelatedVideo(bvid = "BV1", cid = 2L),
            RelatedVideo(bvid = "BV2", cid = 9L),
            RelatedVideo(bvid = "BV2", cid = 0L),
        )
        assertEquals(
            1,
            resolvePortraitCollectionPageIndex(
                pageItems = pages,
                targetBvid = "BV1",
                targetCid = 2L
            )
        )
        assertEquals(
            0,
            resolvePortraitCollectionPageIndex(
                pageItems = pages,
                targetBvid = "BV1",
                targetCid = 0L
            )
        )
        assertEquals(-1, resolvePortraitCollectionPageIndex(pages, targetBvid = "BV1", targetCid = 3L))
        assertEquals(3, resolvePortraitCollectionPageIndex(pages, targetBvid = "BV2", targetCid = 10L))
    }

    @Test
    fun activeSeasonPlaybackInfo_ignoresIncidentalRecommendationSeasonAndKeepsActivatedSeason() {
        val incidentalSeason = UgcSeason(
            id = 200L,
            title = "Incidental Season",
            sections = listOf(
                UgcSection(
                    episodes = listOf(
                        UgcEpisode(bvid = "BV_REC", cid = 10L, title = "Ep1"),
                        UgcEpisode(bvid = "BV_REC_NEXT", cid = 20L, title = "Ep2"),
                    )
                )
            )
        )
        val incidentalInfo = ViewInfo(
            bvid = "BV_REC",
            cid = 10L,
            title = "Ep1",
            ugc_season = incidentalSeason,
        )

        // 竖屏推荐流刷到未激活的合集视频：不应接管为合集下一集，交由推荐流继续下滑。
        assertEquals(
            null,
            resolvePortraitActiveSeasonPlaybackInfo(
                lastLoadedCollectionInfo = incidentalInfo,
                currentPlayingBvid = "BV_REC",
                currentPlayingCid = 10L,
                initialEntryBvid = "BV_ENTRY",
                activatedSeasonIds = setOf(99L),
                isExternalPlaylist = false,
            )
        )

        // 用户主动激活该合集（或作为入口视频进入）时，恢复合集连播。
        val activated = resolvePortraitActiveSeasonPlaybackInfo(
            lastLoadedCollectionInfo = incidentalInfo,
            currentPlayingBvid = "BV_REC",
            currentPlayingCid = 12L,
            initialEntryBvid = "BV_ENTRY",
            activatedSeasonIds = setOf(99L, 200L),
            isExternalPlaylist = false,
        )
        assertEquals("BV_REC", activated?.bvid)
        assertEquals(12L, activated?.cid)

        // 外部播放列表接管时不走合集连播。
        assertEquals(
            null,
            resolvePortraitActiveSeasonPlaybackInfo(
                lastLoadedCollectionInfo = incidentalInfo,
                currentPlayingBvid = "BV_REC",
                currentPlayingCid = 10L,
                initialEntryBvid = "BV_REC",
                activatedSeasonIds = setOf(200L),
                isExternalPlaylist = true,
            )
        )
    }
}
