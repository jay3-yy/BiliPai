package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.UgcEpisode
import com.android.purebilibili.data.model.response.UgcEpisodeArc
import com.android.purebilibili.data.model.response.UgcSeason
import com.android.purebilibili.data.model.response.UgcSection
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.feature.video.player.ExternalPlaylistSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AudioModeCollectionPlaylistPolicyTest {

    @Test
    fun `ugc season lookup prefers the matching cid when bvid is duplicated`() {
        val index = resolveUgcSeasonEpisodeIndex(
            episodes = listOf(
                UgcEpisode(bvid = "BV1", cid = 11L),
                UgcEpisode(bvid = "BV1", cid = 22L),
                UgcEpisode(bvid = "BV2", cid = 33L)
            ),
            currentBvid = "BV1",
            currentCid = 22L
        )

        assertEquals(1, index)
    }

    @Test
    fun `audio mode collection playlist uses collection episodes only`() {
        val result = buildAudioModeCollectionPlaylist(
            episodes = listOf(
                UgcEpisode(bvid = "BV1", cid = 11L, title = "合集 1"),
                UgcEpisode(
                    bvid = "BV2",
                    cid = 22L,
                    title = "合集 2",
                    arc = UgcEpisodeArc(pic = "cover2", duration = 60)
                ),
                UgcEpisode(bvid = "")
            ),
            currentBvid = "BV2",
            currentCid = 22L
        )

        assertNotNull(result)
        assertEquals(listOf("BV1", "BV2"), result.items.map { it.bvid })
        assertEquals(1, result.startIndex)
        assertEquals("合集 2", result.items[1].title)
        assertEquals("cover2", result.items[1].cover)
        assertEquals(60L, result.items[1].duration)
        assertEquals(22L, result.items[1].cid)
    }

    @Test
    fun `audio mode collection playlist falls back to bvid when cid is not available`() {
        val result = buildAudioModeCollectionPlaylist(
            episodes = listOf(
                UgcEpisode(bvid = "BV1", cid = 11L),
                UgcEpisode(bvid = "BV2", cid = 22L)
            ),
            currentBvid = "BV2",
            currentCid = 0L
        )

        assertNotNull(result)
        assertEquals(1, result.startIndex)
    }

    @Test
    fun `audio mode page playlist keeps cid for same bvid tracks`() {
        val result = buildAudioModePagePlaylist(
            pages = listOf(
                com.android.purebilibili.data.model.response.Page(cid = 11L, part = "第一集"),
                com.android.purebilibili.data.model.response.Page(cid = 22L, part = "第二集")
            ),
            currentBvid = "BV1",
            currentCid = 22L,
            videoTitle = "有声书",
            cover = "cover",
            owner = "作者"
        )

        assertNotNull(result)
        assertEquals(listOf(11L, 22L), result.items.map { it.cid })
        assertEquals(1, result.startIndex)
    }

    @Test
    fun `audio mode collection playlist is skipped when external queue is active`() {
        assertFalse(
            shouldApplyAudioModeCollectionPlaylist(
                isInAudioMode = true,
                keepExternalPlaylist = true
            )
        )
    }

    @Test
    fun `audio mode collection playlist applies without external queue`() {
        assertTrue(
            shouldApplyAudioModeCollectionPlaylist(
                isInAudioMode = true,
                keepExternalPlaylist = false
            )
        )
        assertFalse(
            shouldApplyAudioModeCollectionPlaylist(
                isInAudioMode = false,
                keepExternalPlaylist = false
            )
        )
    }

    @Test
    fun `space queue yields to audio mode when video has parts or season`() {
        val multiPageInfo = ViewInfo(
            bvid = "BV1",
            cid = 11L,
            pages = listOf(Page(cid = 11L, part = "P1"), Page(cid = 22L, part = "P2"))
        )
        val seasonInfo = ViewInfo(
            bvid = "BV1",
            cid = 11L,
            ugc_season = UgcSeason(
                sections = listOf(
                    UgcSection(
                        episodes = listOf(
                            UgcEpisode(bvid = "BV1", cid = 11L),
                            UgcEpisode(bvid = "BV2", cid = 22L)
                        )
                    )
                )
            )
        )
        val singleInfo = ViewInfo(bvid = "BV1", cid = 11L, pages = listOf(Page(cid = 11L, part = "P1")))

        assertTrue(shouldYieldSpaceQueueToAudioModeCollection(true, ExternalPlaylistSource.SPACE, multiPageInfo))
        assertTrue(shouldYieldSpaceQueueToAudioModeCollection(true, ExternalPlaylistSource.SPACE, seasonInfo))
        assertFalse(shouldYieldSpaceQueueToAudioModeCollection(true, ExternalPlaylistSource.SPACE, singleInfo))
        assertFalse(shouldYieldSpaceQueueToAudioModeCollection(true, ExternalPlaylistSource.FAVORITE, seasonInfo))
        assertFalse(shouldYieldSpaceQueueToAudioModeCollection(false, ExternalPlaylistSource.SPACE, seasonInfo))
    }

    @Test
    fun `audio mode collection and page playlist expands current episode parts inside season`() {
        val result = buildAudioModeCollectionAndPagePlaylist(
            episodes = listOf(
                UgcEpisode(bvid = "BV1", cid = 11L, title = "第一集"),
                UgcEpisode(bvid = "BV2", cid = 33L, title = "第二集")
            ),
            pages = listOf(
                Page(cid = 11L, part = "第一集 P1"),
                Page(cid = 22L, part = "第一集 P2")
            ),
            currentBvid = "BV1",
            currentCid = 22L,
            videoTitle = "第一集",
            cover = "cover1",
            owner = "UP"
        )

        assertNotNull(result)
        assertEquals(
            listOf("BV1" to 11L, "BV1" to 22L, "BV2" to 33L),
            result.items.map { it.bvid to it.cid }
        )
        assertEquals(1, result.startIndex)
    }

    @Test
    fun `appendRemainingSpaceItemsAfterAudioCollection appends only non-collection tail items when enabled`() {
        val collection = listOf(
            com.android.purebilibili.feature.video.player.PlaylistItem("BV1", 11L, "Ep1", "", "UP"),
            com.android.purebilibili.feature.video.player.PlaylistItem("BV2", 22L, "Ep2", "", "UP")
        )
        val spaceUploads = listOf(
            com.android.purebilibili.feature.video.player.PlaylistItem("BV0", 0L, "Older", "", "UP"),
            com.android.purebilibili.feature.video.player.PlaylistItem("BV1", 0L, "Ep1", "", "UP"),
            com.android.purebilibili.feature.video.player.PlaylistItem("BV2", 0L, "Ep2", "", "UP"),
            com.android.purebilibili.feature.video.player.PlaylistItem("BV9", 0L, "Vlog", "", "UP")
        )

        assertEquals(
            collection,
            appendRemainingSpaceItemsAfterAudioCollection(
                collectionItems = collection,
                spacePlaylist = spaceUploads,
                currentBvid = "BV1",
                includeRemainingSpaceUploads = false
            )
        )
        assertEquals(
            listOf("BV1", "BV2", "BV9"),
            appendRemainingSpaceItemsAfterAudioCollection(
                collectionItems = collection,
                spacePlaylist = spaceUploads,
                currentBvid = "BV1",
                includeRemainingSpaceUploads = true
            ).map { it.bvid }
        )
    }

    @Test
    fun `missing queue artwork uses detail cover only for the matching video`() {
        val display = com.android.purebilibili.feature.video.screen.buildAudioModeDisplayQueue(
            playlist = listOf(
                com.android.purebilibili.feature.video.player.PlaylistItem("BV1", 1L, "当前", "", "UP1"),
                com.android.purebilibili.feature.video.player.PlaylistItem("BV2", 2L, "下一首", "", "UP2")
            ),
            playlistIndex = 0,
            info = ViewInfo(bvid = "BV1", cid = 1L, pic = "//example.com/cover.jpg"),
            displayTitle = "当前",
            related = emptyList()
        )
        assertEquals(listOf("https://example.com/cover.jpg", ""), display.items.map { it.coverUrl })
    }

    @Test
    fun `buildAudioModeDisplayQueue expands multi-part sub-items inside external playlist`() {
        val playlist = listOf(
            com.android.purebilibili.feature.video.player.PlaylistItem("BV1", 0L, "合集视频", "c1", "UP1"),
            com.android.purebilibili.feature.video.player.PlaylistItem("BV2", 0L, "另一视频", "c2", "UP2")
        )
        val info = ViewInfo(
            bvid = "BV1",
            cid = 22L,
            title = "合集视频",
            pic = "c1",
            owner = com.android.purebilibili.data.model.response.Owner(name = "UP1"),
            pages = listOf(
                Page(cid = 11L, page = 1, part = "上集"),
                Page(cid = 22L, page = 2, part = "下集")
            )
        )

        val display = com.android.purebilibili.feature.video.screen.buildAudioModeDisplayQueue(
            playlist = playlist,
            playlistIndex = 0,
            info = info,
            displayTitle = "下集",
            related = emptyList()
        )

        assertTrue(display.hasExpandedExternalSubItems)
        assertEquals(1, display.currentIndex)
        assertEquals(listOf("上集", "下集", "另一视频"), display.items.map { it.title })
        assertEquals(listOf(true, true, false), display.items.map { it.isSubItem })
        assertEquals(listOf("P1", "P2", null), display.items.map { it.badgeText })
        assertEquals(listOf(0, 1, null), display.entries.map { it.pageIndex })
    }
}
