package com.android.purebilibili.feature.video.player

import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaylistManagerShufflePolicyTest {

    @BeforeTest
    fun setUp() {
        PlaylistManager.clearPlaylist()
        PlaylistManager.setPlayMode(PlayMode.SEQUENTIAL)
        PlaylistManager.setShuffleEnabled(false)
    }

    @Test
    fun `editing queue preserves current part and queued next through reorder and removal`() {
        val parts = listOf(1L, 2L, 3L, 4L).map { cid -> playlistItem("BV1").copy(cid = cid) }
        PlaylistManager.setPlaylist(parts, startIndex = 1)
        PlaylistManager.setShuffleEnabled(true)
        PlaylistManager.playQueueItemNext(0)
        assertTrue(PlaylistManager.hasQueuedNext)
        assertEquals(2L, PlaylistManager.getCurrentItem()?.cid)
        assertEquals(listOf(2L, 1L, 3L, 4L), PlaylistManager.playlist.value.map { it.cid })
        PlaylistManager.moveQueueItem(3, 0)
        PlaylistManager.removeQueueItem(0)
        assertEquals(2L, PlaylistManager.getCurrentItem()?.cid)
        assertEquals(1L, PlaylistManager.playNext()?.cid)
        assertFalse(PlaylistManager.hasQueuedNext)
        assertEquals(2L, PlaylistManager.playPrevious()?.cid)
        PlaylistManager.clearUpcomingQueue()
        assertEquals(listOf(2L), PlaylistManager.playlist.value.map { it.cid })
        assertEquals(0, PlaylistManager.currentIndex.value)
    }

    @Test
    fun `queue edits invalidate stale asynchronous playlist additions`() {
        val session = PlaylistManager.setExternalPlaylist(
            listOf(playlistItem("BV1"), playlistItem("BV2")), source = ExternalPlaylistSource.WATCH_LATER,
        )
        PlaylistManager.removeQueueItem(1)
        assertFalse(PlaylistManager.addAllToPlaylistIfCurrent(listOf(playlistItem("BV3")), session))
        assertEquals(listOf("BV1"), PlaylistManager.playlist.value.map { it.bvid })
    }

    @Test
    fun `shuffle should not repeat tracks before exhausting the current cycle`() {
        var progress = ShuffleProgress(
            history = listOf(0),
            historyIndex = 0,
            cyclePlayed = setOf(0)
        )

        val first = advanceShuffleProgress(
            playlistSize = 4,
            currentIndex = 0,
            progress = progress,
            chooseCandidate = { candidates -> candidates.last() }
        )
        assertEquals(3, first.nextIndex)

        progress = first.progress
        val second = advanceShuffleProgress(
            playlistSize = 4,
            currentIndex = 3,
            progress = progress,
            chooseCandidate = { candidates -> candidates.last() }
        )
        assertEquals(2, second.nextIndex)

        progress = second.progress
        val third = advanceShuffleProgress(
            playlistSize = 4,
            currentIndex = 2,
            progress = progress,
            chooseCandidate = { candidates -> candidates.last() }
        )
        assertEquals(1, third.nextIndex)
        assertEquals(setOf(0, 1, 2, 3), third.progress.cyclePlayed)
    }

    @Test
    fun `shuffle should start a new cycle only after all other tracks were played`() {
        val result = advanceShuffleProgress(
            playlistSize = 4,
            currentIndex = 1,
            progress = ShuffleProgress(
                history = listOf(0, 3, 2, 1),
                historyIndex = 3,
                cyclePlayed = setOf(0, 1, 2, 3)
            ),
            chooseCandidate = { candidates -> candidates.first() }
        )

        assertEquals(0, result.nextIndex)
        assertEquals(setOf(0, 1), result.progress.cyclePlayed)
    }

    @Test
    fun `playlist refresh should preserve shuffle progress for existing tracks`() {
        val previous = listOf(
            playlistItem("BV1"),
            playlistItem("BV2")
        )
        val refreshed = listOf(
            playlistItem("BV1"),
            playlistItem("BV2"),
            playlistItem("BV3"),
            playlistItem("BV4")
        )

        val progress = reconcileShuffleProgressForPlaylistUpdate(
            previousPlaylist = previous,
            newPlaylist = refreshed,
            currentIndex = 1,
            progress = ShuffleProgress(
                history = listOf(0, 1),
                historyIndex = 1,
                cyclePlayed = setOf(0, 1)
            )
        )

        assertEquals(listOf(0, 1), progress.history)
        assertEquals(1, progress.historyIndex)
        assertEquals(setOf(0, 1), progress.cyclePlayed)
    }

    @Test
    fun `playlist manager should keep shuffle traversal after queue refresh`() {
        PlaylistManager.setPlaylist(
            items = listOf(
                playlistItem("BV1"),
                playlistItem("BV2")
            ),
            startIndex = 0
        )
        PlaylistManager.setPlayMode(PlayMode.SHUFFLE)

        assertEquals("BV2", PlaylistManager.playNext()?.bvid)

        PlaylistManager.setPlaylist(
            items = listOf(
                playlistItem("BV1"),
                playlistItem("BV2"),
                playlistItem("BV3")
            ),
            startIndex = 1
        )

        assertEquals("BV1", PlaylistManager.playPrevious()?.bvid)
        assertEquals("BV2", PlaylistManager.playNext()?.bvid)
        assertEquals("BV3", PlaylistManager.playNext()?.bvid)
    }

    @Test
    fun `sequential mode should stop at queue end`() {
        PlaylistManager.setPlaylist(
            items = listOf(
                playlistItem("BV1"),
                playlistItem("BV2")
            ),
            startIndex = 1
        )
        PlaylistManager.setPlayMode(PlayMode.SEQUENTIAL)

        assertEquals(null, PlaylistManager.playNext())
    }

    @Test
    fun `repeat one skip still advances to the next track`() {
        PlaylistManager.setPlaylist(
            items = listOf(
                playlistItem("BV1"),
                playlistItem("BV2")
            ),
            startIndex = 0
        )
        PlaylistManager.setPlayMode(PlayMode.REPEAT_ONE)

        assertEquals("BV2", PlaylistManager.playNext()?.bvid)
        assertEquals(1, PlaylistManager.currentIndex.value)
    }

    @Test
    fun `repeat all mode should return to first item at queue end`() {
        PlaylistManager.setPlaylist(
            items = listOf(playlistItem("BV1"), playlistItem("BV2")),
            startIndex = 1
        )
        PlaylistManager.setPlayMode(PlayMode.REPEAT_ALL)

        assertEquals("BV1", PlaylistManager.playNext()?.bvid)
        assertEquals(0, PlaylistManager.currentIndex.value)
    }

    @Test
    fun `late playlist completion only appends to the session that started it`() {
        val staleSession = PlaylistManager.setExternalPlaylist(
            items = listOf(playlistItem("favorite-1")),
            source = ExternalPlaylistSource.FAVORITE,
        )
        val currentSession = PlaylistManager.setExternalPlaylist(
            items = listOf(playlistItem("watch-later-1")),
            source = ExternalPlaylistSource.WATCH_LATER,
        )

        assertFalse(
            PlaylistManager.addAllToPlaylistIfCurrent(
                items = listOf(playlistItem("favorite-2")),
                session = staleSession,
            )
        )
        assertEquals(listOf("watch-later-1"), PlaylistManager.playlist.value.map { it.bvid })
        assertTrue(
            PlaylistManager.addAllToPlaylistIfCurrent(
                items = listOf(playlistItem("watch-later-2")),
                session = currentSession,
            )
        )
        assertEquals(
            listOf("watch-later-1", "watch-later-2"),
            PlaylistManager.playlist.value.map { it.bvid },
        )
    }

    @Test
    fun `adoptCurrentPlayback matches exact part cid in multi-part playlist`() {
        val parts = listOf(11L, 22L, 33L).map { cid -> playlistItem("BV1").copy(cid = cid) }
        PlaylistManager.setPlaylist(parts, startIndex = 0)

        PlaylistManager.adoptCurrentPlayback(playlistItem("BV1").copy(cid = 22L, title = "P2"))

        assertEquals(1, PlaylistManager.currentIndex.value)
        assertEquals(listOf(11L, 22L, 33L), PlaylistManager.playlist.value.map { it.cid })
    }

    private fun playlistItem(bvid: String) = PlaylistItem(
        bvid = bvid,
        title = bvid,
        cover = "",
        owner = ""
    )
}
