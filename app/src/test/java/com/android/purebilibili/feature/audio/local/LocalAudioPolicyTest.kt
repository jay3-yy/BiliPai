package com.android.purebilibili.feature.audio.local

import com.android.purebilibili.core.store.LocalAudioSourceType
import com.android.purebilibili.core.store.LocalAudioTrack
import com.android.purebilibili.core.store.buildLocalAudioCoverUri
import com.android.purebilibili.core.store.isLocalAudioId
import com.android.purebilibili.core.store.isLocalAudioUri
import com.android.purebilibili.core.store.parseLocalAudioCoverTrackId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalAudioPolicyTest {

    @Test
    fun `local audio ids are colon-free and URL-safe`() {
        val msId = buildMediaStoreLocalAudioId(987654L)
        val safId = buildSafLocalAudioId("content://com.android.externalstorage.documents/tree/primary%3AMusic/document/1")

        assertTrue(msId.isLocalAudioId())
        assertTrue(safId.isLocalAudioId())
        assertFalse(msId.contains(':'))
        assertFalse(safId.contains(':'))
        assertFalse(msId.contains('/'))
        assertFalse(safId.contains('/'))
        assertFalse("BV1xx411c7mD".isLocalAudioId())
        assertFalse("".isLocalAudioId())

        val coverUri = buildLocalAudioCoverUri(msId)
        assertEquals(msId, parseLocalAudioCoverTrackId(coverUri))
        assertTrue("content://media/external/audio/media/42".isLocalAudioUri())
        assertTrue("file:///sdcard/Music/test.flac".isLocalAudioUri())
        assertFalse("https://example.com/a.mp3".isLocalAudioUri())
    }

    @Test
    fun `supported formats allow common lossless and lossy audio while rejecting playlists and images`() {
        assertTrue(isSupportedLocalAudioFile("track.mp3", "audio/mpeg"))
        assertTrue(isSupportedLocalAudioFile("track.FLAC", null))
        assertTrue(isSupportedLocalAudioFile("track.m4a", "audio/mp4"))
        assertTrue(isSupportedLocalAudioFile("track.opus", "audio/opus"))
        assertTrue(isSupportedLocalAudioFile("track.wav", "audio/wav"))
        assertTrue(isSupportedLocalAudioFile("track.ogg", "application/ogg"))
        assertFalse(isSupportedLocalAudioFile("playlist.m3u", "audio/x-mpegurl"))
        assertFalse(isSupportedLocalAudioFile("cover.jpg", "image/jpeg"))
        assertFalse(isSupportedLocalAudioFile("song.lrc", "text/plain"))
        assertTrue(isSidecarLyricFile("Song.LRC"))
        assertTrue(isFolderCoverImageFile("Cover.JPG"))
        assertTrue(isFolderCoverImageFile("folder.png"))
        assertFalse(isFolderCoverImageFile("random_photo.jpg"))
    }

    @Test
    fun `filename parser strips leading track numbers and extracts artist and title`() {
        val parsed1 = parseLocalAudioFilename("01. 周杰伦 - 七里香.flac")
        assertEquals("七里香", parsed1.title)
        assertEquals("周杰伦", parsed1.artist)

        val parsed2 = parseLocalAudioFilename("04_Aimer - Brave Shine.mp3")
        assertEquals("Brave Shine", parsed2.title)
        assertEquals("Aimer", parsed2.artist)

        val parsed3 = parseLocalAudioFilename("My Solo Track.m4a")
        assertEquals("My Solo Track", parsed3.title)
        assertEquals("", parsed3.artist)

        // 兼容无空格中文连字符与下划线文件名
        val parsed4 = parseLocalAudioFilename("周杰伦-晴天.mp3")
        assertEquals("晴天", parsed4.title)
        assertEquals("周杰伦", parsed4.artist)

        val parsed5 = parseLocalAudioFilename("Andra_Day_-_Rise_Up.wav")
        assertEquals("Rise Up", parsed5.title)
        assertEquals("Andra Day", parsed5.artist)
    }

    @Test
    fun `metadata resolver prevents title-artist swap and repairs latin1 gbk mojibake`() {
        // 已有歌名 Rise Up、缺少歌手，文件名是 Title - Artist 顺序时，应提取另一侧作为歌手
        val crossMatched = resolveLocalAudioMetadata(
            rawTitle = "Rise Up",
            rawArtist = "<unknown>",
            rawAlbumArtist = null,
            rawAlbum = "",
            fileName = "Rise Up - Andra Day.mp3",
        )
        assertEquals("Rise Up", crossMatched.title)
        assertEquals("Andra Day", crossMatched.artist)

        // 双缺标签时，利用已知歌手集合纠正 Title - Artist 顺序
        val inferred = resolveLocalAudioMetadata(
            rawTitle = "Rise Up - Andra Day",
            rawArtist = "<unknown>",
            rawAlbumArtist = null,
            rawAlbum = null,
            fileName = "Rise Up - Andra Day.mp3",
            knownArtistsLower = setOf("andra day"),
        )
        assertEquals("Rise Up", inferred.title)
        assertEquals("Andra Day", inferred.artist)

        // MediaStore 未提供 ARTIST 但提供 ALBUM_ARTIST 时优先采用 ALBUM_ARTIST
        val albumArtistFallback = resolveLocalAudioMetadata(
            rawTitle = "Rise Up",
            rawArtist = "<unknown>",
            rawAlbumArtist = "Andra Day",
            rawAlbum = "Cheers to the Fall",
            fileName = "01.wav",
        )
        assertEquals("Andra Day", albumArtistFallback.artist)

        // 修复被 ISO-8859-1 误解码的 GB18030 中文标签
        val gbBytes = "周杰伦".toByteArray(java.nio.charset.Charset.forName("GB18030"))
        val mojibake = String(gbBytes, Charsets.ISO_8859_1)
        assertEquals("周杰伦", normalizeLocalAudioTag(mojibake))

        // 不误伤真实西欧重音文字
        assertEquals("Café", normalizeLocalAudioTag("Café"))
        assertEquals("Björk", normalizeLocalAudioTag("Björk"))
    }

    @Test
    fun `scan filter skips short clips and system sound folders for MediaStore but respects user SAF folders`() {
        assertFalse(
            shouldIncludeScannedTrack(
                durationMs = 8_000L,
                minDurationSec = 15,
                skipSystemSounds = true,
                relativePath = "Music/Favorites",
                filePath = "",
                sourceType = LocalAudioSourceType.MEDIA_STORE,
                excludedFolderPaths = emptySet(),
            )
        )
        assertFalse(
            shouldIncludeScannedTrack(
                durationMs = 45_000L,
                minDurationSec = 15,
                skipSystemSounds = true,
                relativePath = "Ringtones/",
                filePath = "",
                sourceType = LocalAudioSourceType.MEDIA_STORE,
                excludedFolderPaths = emptySet(),
            )
        )
        assertTrue(
            shouldIncludeScannedTrack(
                durationMs = 45_000L,
                minDurationSec = 15,
                skipSystemSounds = true,
                relativePath = "Music/Lossless",
                filePath = "",
                sourceType = LocalAudioSourceType.MEDIA_STORE,
                excludedFolderPaths = emptySet(),
            )
        )
        assertTrue(
            shouldIncludeScannedTrack(
                durationMs = 5_000L,
                minDurationSec = 0,
                skipSystemSounds = true,
                relativePath = "Ringtones",
                filePath = "",
                sourceType = LocalAudioSourceType.SAF_FOLDER,
                excludedFolderPaths = emptySet(),
            )
        )
    }

    @Test
    fun `deduplicateLocalAudioTracks merges duplicate MediaStore and SAF entries preferring sidecar lyrics`() {
        val mediaStore = LocalAudioTrack(
            id = buildMediaStoreLocalAudioId(101L),
            contentUri = "content://media/external/audio/media/101",
            title = "七里香",
            artist = "周杰伦",
            album = "七里香",
            durationMs = 299_000L,
            fileName = "七里香.flac",
            sizeBytes = 32_000_000L,
            sourceType = LocalAudioSourceType.MEDIA_STORE,
        )
        val safWithLrc = mediaStore.copy(
            id = buildSafLocalAudioId("content://saf/101"),
            contentUri = "content://saf/101",
            lyricsUri = "content://saf/101.lrc",
            sourceType = LocalAudioSourceType.SAF_FOLDER,
        )

        val merged = deduplicateLocalAudioTracks(listOf(mediaStore, safWithLrc))
        assertEquals(1, merged.size)
        assertEquals("content://saf/101.lrc", merged.single().lyricsUri)
    }

    @Test
    fun `grouping and filtering organize local library cleanly`() {
        val t1 = LocalAudioTrack(
            id = buildMediaStoreLocalAudioId(1L),
            contentUri = "content://1",
            title = "晴天",
            artist = "周杰伦",
            album = "叶惠美",
            durationMs = 269_000L,
            folderPath = "Music/Jay",
            folderName = "Jay",
            formatLabel = "FLAC",
        )
        val t2 = LocalAudioTrack(
            id = buildMediaStoreLocalAudioId(2L),
            contentUri = "content://2",
            title = "夜曲",
            artist = "周杰伦",
            album = "十一月的萧邦",
            durationMs = 226_000L,
            folderPath = "Music/Jay",
            folderName = "Jay",
            formatLabel = "MP3",
        )

        val folders = groupLocalAudioByFolder(listOf(t1, t2))
        assertEquals(1, folders.size)
        assertEquals("Jay", folders.single().name)
        assertEquals(2, folders.single().tracks.size)

        val albums = groupLocalAudioByAlbum(listOf(t1, t2))
        assertEquals(2, albums.size)

        val artists = groupLocalAudioByArtist(listOf(t1, t2))
        assertEquals(1, artists.size)
        assertEquals("周杰伦", artists.single().name)

        assertEquals(listOf(t1), filterLocalAudioTracks(listOf(t1, t2), "叶惠美"))
        assertEquals(2, filterLocalAudioTracks(listOf(t1, t2), "jay").size)

        val playlistItem = t1.toPlaylistItem()
        assertTrue(playlistItem.isLocalAudio)
        assertEquals("content://1", playlistItem.localAudioUri)
        assertEquals(269L, playlistItem.duration)
    }
}
