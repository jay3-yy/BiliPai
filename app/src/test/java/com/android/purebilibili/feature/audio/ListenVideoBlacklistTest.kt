package com.android.purebilibili.feature.audio

import com.android.purebilibili.core.store.ListenVideoBlacklistEntry
import com.android.purebilibili.core.store.addListenBlacklistEntry
import com.android.purebilibili.core.store.filterBlacklistedPlaylistItems
import com.android.purebilibili.core.store.normalizeListenBlacklistEntries
import com.android.purebilibili.core.store.removeListenBlacklistEntry
import com.android.purebilibili.data.model.response.FavoriteData
import com.android.purebilibili.data.model.response.UgcEpisode
import com.android.purebilibili.data.model.response.Upper
import com.android.purebilibili.feature.audio.library.ListenVideoTrack
import com.android.purebilibili.feature.audio.library.filterBlacklistedListenTracks
import com.android.purebilibili.feature.audio.library.mapListenVideoArtists
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.viewmodel.appendRemainingSpaceItemsAfterAudioCollection
import com.android.purebilibili.feature.video.viewmodel.buildAudioModeCollectionAndPagePlaylist
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ListenVideoBlacklistTest {

    @Test
    fun `blacklist normalization preserves bvid case sensitivity deduplicates and sorts newest first`() {
        val normalized = normalizeListenBlacklistEntries(
            listOf(
                ListenVideoBlacklistEntry(bvid = "  ", title = "空"),
                ListenVideoBlacklistEntry(bvid = " BV1aA1111111 ", title = "旧标题", addedAtMs = 10L),
                ListenVideoBlacklistEntry(bvid = "BV1aA1111111", title = "", owner = "UP1", addedAtMs = 20L),
                ListenVideoBlacklistEntry(bvid = "BV1aa1111111", title = "大小写不同", addedAtMs = 15L),
            )
        )

        assertEquals(listOf("BV1aA1111111", "BV1aa1111111"), normalized.map { it.bvid })
        assertEquals("旧标题", normalized.first().title)
        assertEquals("UP1", normalized.first().owner)
    }

    @Test
    fun `add and remove update blacklist entries cleanly`() {
        val added = addListenBlacklistEntry(
            current = listOf(ListenVideoBlacklistEntry(bvid = "BV1A", title = "A", addedAtMs = 1L)),
            entry = ListenVideoBlacklistEntry(bvid = "BV1B", title = "B", addedAtMs = 2L),
        )
        assertEquals(listOf("BV1B", "BV1A"), added.map { it.bvid })

        val removed = removeListenBlacklistEntry(added, " BV1B ")
        assertEquals(listOf("BV1A"), removed.map { it.bvid })
        // 大小写不同不得误删
        assertEquals(listOf("BV1A"), removeListenBlacklistEntry(removed, "BV1a").map { it.bvid })
    }

    @Test
    fun `filterBlacklistedListenTracks and mapListenVideoArtists hide blocked tracks and empty artists`() {
        val tracks = listOf(
            ListenVideoTrack("BV1A", 1L, "A", "", 10_000L, 1L, "UP1", ""),
            ListenVideoTrack("BV1B", 2L, "B", "", 10_000L, 2L, "UP2", ""),
        )
        assertEquals(
            listOf("BV1B"),
            filterBlacklistedListenTracks(tracks, setOf("BV1A")).map { it.bvid },
        )

        val resources = listOf(
            FavoriteData(bvid = "BV1A", title = "A", upper = Upper(mid = 1L, name = "UP1")),
            FavoriteData(bvid = "BV1B", title = "B", upper = Upper(mid = 2L, name = "UP2")),
        )
        val artists = mapListenVideoArtists(resources, blockedBvids = setOf("BV1A"))
        assertEquals(listOf(2L), artists.map { it.mid })
        assertEquals(listOf("BV1B"), artists.single().tracks.map { it.bvid })
    }

    @Test
    fun `filterBlacklistedPlaylistItems honors preserveBvid`() {
        val items = listOf(
            PlaylistItem(bvid = "BV1A", title = "A", cover = "", owner = ""),
            PlaylistItem(bvid = "BV1B", title = "B", cover = "", owner = ""),
        )
        assertEquals(
            listOf("BV1B"),
            filterBlacklistedPlaylistItems(items, setOf("BV1A")).map { it.bvid },
        )
        assertEquals(
            listOf("BV1A", "BV1B"),
            filterBlacklistedPlaylistItems(items, setOf("BV1A"), preserveBvid = "BV1A").map { it.bvid },
        )
    }

    @Test
    fun `audio collection and space tail exclude blacklisted episodes except explicit current`() {
        val episodes = listOf(
            UgcEpisode(bvid = "BV1Keep", cid = 1L, title = "保留集"),
            UgcEpisode(bvid = "BV1Ban", cid = 2L, title = "黑名单集"),
            UgcEpisode(bvid = "BV1Cur", cid = 3L, title = "当前集"),
        )
        val playlist = assertNotNull(
            buildAudioModeCollectionAndPagePlaylist(
                episodes = episodes,
                pages = emptyList(),
                currentBvid = "BV1Cur",
                currentCid = 3L,
                videoTitle = "当前集",
                cover = "",
                owner = "UP",
                excludedBvids = setOf("BV1Ban", "BV1Cur"),
            )
        )
        assertEquals(listOf("BV1Keep", "BV1Cur"), playlist.items.map { it.bvid })

        val tail = appendRemainingSpaceItemsAfterAudioCollection(
            collectionItems = playlist.items,
            spacePlaylist = listOf(
                PlaylistItem(bvid = "BV1Cur", title = "当前集", cover = "", owner = ""),
                PlaylistItem(bvid = "BV1TailBan", title = "空间黑名单", cover = "", owner = ""),
                PlaylistItem(bvid = "BV1TailOk", title = "空间正常", cover = "", owner = ""),
            ),
            currentBvid = "BV1Cur",
            includeRemainingSpaceUploads = true,
            excludedBvids = setOf("BV1TailBan"),
        )
        assertTrue("BV1TailBan" !in tail.map { it.bvid })
        assertTrue("BV1TailOk" in tail.map { it.bvid })
    }

    @Test
    fun `removeAllItemsByBvidAndAdvance removes duplicates and handles last or single item`() {
        val pm = com.android.purebilibili.feature.video.player.PlaylistManager
        try {
            pm.setExternalPlaylist(
                items = listOf(
                    PlaylistItem(bvid = "BV1A", cid = 1L, title = "A1", cover = "", owner = ""),
                    PlaylistItem(bvid = "BV1A", cid = 2L, title = "A2", cover = "", owner = ""),
                    PlaylistItem(bvid = "BV1B", cid = 3L, title = "B", cover = "", owner = ""),
                ),
                startIndex = 0,
            )
            val next = pm.removeAllItemsByBvidAndAdvance("BV1A")
            assertEquals("BV1B", next?.bvid)
            assertEquals(listOf("BV1B"), pm.playlist.value.map { it.bvid })

            val afterSingle = pm.removeAllItemsByBvidAndAdvance("BV1B")
            assertEquals(null, afterSingle)
            assertTrue(pm.playlist.value.isEmpty())
        } finally {
            pm.clearPlaylist()
        }
    }
}
