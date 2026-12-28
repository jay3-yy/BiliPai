package com.android.purebilibili.feature.audio.local

import com.android.purebilibili.data.model.response.Owner
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.feature.audio.lyrics.LyricCandidate
import com.android.purebilibili.feature.audio.lyrics.LyricDocument
import com.android.purebilibili.feature.audio.lyrics.LyricLine
import com.android.purebilibili.feature.audio.lyrics.LyricQuery
import com.android.purebilibili.feature.audio.lyrics.LyricSource
import com.android.purebilibili.feature.audio.lyrics.LyricsCache
import com.android.purebilibili.feature.audio.lyrics.LyricsLoadResult
import com.android.purebilibili.feature.audio.lyrics.LyricsProvider
import com.android.purebilibili.feature.audio.lyrics.LyricsRepository
import com.android.purebilibili.feature.audio.lyrics.RawLyrics
import com.android.purebilibili.feature.audio.player.AudioMediaLibrary
import com.android.purebilibili.feature.audio.player.BackgroundAudioSnapshot
import com.android.purebilibili.feature.audio.player.canTransferBackgroundAudio
import com.android.purebilibili.feature.audio.player.findAudioLibraryEntryIndex
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.screen.buildAudioModeDisplayQueue
import com.android.purebilibili.navigation.resolveAudioNowPlayingBarExpandRoute
import com.android.purebilibili.resolveActivePlaybackReturnRoute
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LocalAudioPlaybackIntegrationPolicyTest {

    @Test
    fun `canTransferBackgroundAudio allows mixed queues with content and file URIs`() {
        val localItem = PlaylistItem(
            bvid = buildMediaStoreLocalAudioId(42L),
            cid = 0L,
            title = "Local Track",
            cover = "local-audio-cover://local_audio_ms_42",
            owner = "Local Artist",
            duration = 210L,
            localAudioUri = "content://media/external/audio/media/42",
        )
        val biliItem = PlaylistItem(
            bvid = "BV1xx411c7mD",
            cid = 1001L,
            title = "Bilibili Track",
            cover = "https://i0.hdslb.com/bfs/archive/test.jpg",
            owner = "UP",
            duration = 180L,
        )
        val snapshot = BackgroundAudioSnapshot(
            queue = listOf(localItem, biliItem),
            index = 0,
            positionMs = 10_000L,
            playing = true,
            speed = 1.0f,
            accountMid = null,
            playMode = PlayMode.REPEAT_ALL,
            audioUrl = "content://media/external/audio/media/42",
        )

        assertTrue(
            canTransferBackgroundAudio(
                listening = true,
                hasPageOwner = false,
                liveOrPip = false,
                hasSeparatePlaybackAccount = false,
                snapshot = snapshot,
            )
        )
    }

    @Test
    fun `Android Auto mediaId lookup matches local audio entries cleanly`() {
        val localItem = PlaylistItem(
            bvid = buildMediaStoreLocalAudioId(88L),
            cid = 0L,
            title = "FLAC Song",
            cover = "",
            owner = "Artist",
            localAudioUri = "content://media/external/audio/media/88",
        )
        val safItem = PlaylistItem(
            bvid = buildSafLocalAudioId("content://saf/doc/9"),
            cid = 0L,
            title = "SAF Song",
            cover = "",
            owner = "Artist",
            localAudioUri = "content://saf/doc/9",
        )
        val queue = listOf(localItem, safItem)

        assertEquals(0, findAudioLibraryEntryIndex(AudioMediaLibrary.LOCAL, queue, "${AudioMediaLibrary.LOCAL}/${localItem.bvid}:0"))
        assertEquals(1, findAudioLibraryEntryIndex(AudioMediaLibrary.QUEUE, queue, "${AudioMediaLibrary.QUEUE}/${safItem.bvid}:0"))
    }

    @Test
    fun `now playing bar and notification return routes always open AudioMode for local tracks`() {
        val localId = buildMediaStoreLocalAudioId(7L)
        val barRoute = resolveAudioNowPlayingBarExpandRoute(
            opensAudioMode = false,
            bvid = localId,
            cid = 0L,
            coverUrl = "",
            title = "Local Track",
        )
        assertTrue(barRoute.startsWith("audio_mode?bvid=$localId"))

        val returnRoute = resolveActivePlaybackReturnRoute(
            isActive = true,
            bvid = localId,
            cid = 0L,
            currentPositionMs = 45_000L,
        )
        assertNotNull(returnRoute)
        assertTrue(returnRoute.startsWith("audio_mode?bvid=$localId"))
        assertTrue(returnRoute.contains("resumePositionMs=45000"))
    }

    @Test
    fun `buildAudioModeDisplayQueue marks local tracks with local badge in mixed queue`() {
        val localId = buildMediaStoreLocalAudioId(12L)
        val localItem = PlaylistItem(
            bvid = localId,
            cid = 0L,
            title = "本地无损",
            cover = "local-audio-cover://$localId",
            owner = "歌手A",
            localAudioUri = "content://media/external/audio/media/12",
        )
        val biliItem = PlaylistItem(
            bvid = "BV1ab411c7mD",
            cid = 555L,
            title = "B站视频",
            cover = "https://i0.hdslb.com/a.jpg",
            owner = "UP主B",
        )
        val display = buildAudioModeDisplayQueue(
            playlist = listOf(localItem, biliItem),
            playlistIndex = 0,
            info = ViewInfo(bvid = localId, cid = 0L, title = "本地无损", owner = Owner(name = "歌手A")),
            displayTitle = "本地无损",
            related = emptyList(),
            localBadgeText = "本地",
        )

        assertEquals(2, display.items.size)
        assertEquals("本地", display.items[0].badgeText)
        assertEquals(null, display.items[1].badgeText)
        assertEquals(0, display.currentIndex)
    }

    @Test
    fun `LyricsRepository uses local embedded or lrc lyrics without calling remote providers`() = runTest {
        var remoteCalls = 0
        val remoteProvider = object : LyricsProvider {
            override val source: LyricSource = LyricSource.NETEASE
            override suspend fun search(query: LyricQuery): List<LyricCandidate> {
                remoteCalls += 1
                return emptyList()
            }
            override suspend fun fetch(candidate: LyricCandidate): RawLyrics {
                remoteCalls += 1
                return RawLyrics("")
            }
        }
        val cache = object : LyricsCache {
            val map = mutableMapOf<String, LyricDocument>()
            override suspend fun read(key: String): LyricDocument? = map[key]
            override suspend fun write(key: String, document: LyricDocument) { map[key] = document }
        }
        val repo = LyricsRepository(providers = listOf(remoteProvider), cache = cache)
        val localDoc = LyricDocument(
            lines = listOf(LyricLine(0L, 5_000L, "Local lyric line")),
            source = LyricSource.LOCAL,
        )

        val result = repo.load(
            cacheKey = "video:${buildMediaStoreLocalAudioId(1L)}:0",
            query = LyricQuery("Song", "Artist", 200_000L),
            bilibiliLyrics = null,
            localLyrics = localDoc,
        )

        assertTrue(result is LyricsLoadResult.Found)
        assertEquals(LyricSource.LOCAL, result.document.source)
        assertEquals(0, remoteCalls)
    }
}
