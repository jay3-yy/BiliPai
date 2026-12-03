package com.android.purebilibili.feature.download

import java.io.File
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DownloadCleanupPolicyTest {

    @Test
    fun cleanupTargets_includeOutputCoverAndTempArtifacts() {
        val directory = File("/tmp/downloads")
        val task = DownloadTask(
            bvid = "BV1cleanup",
            cid = 7L,
            title = "缓存视频",
            cover = "cover",
            ownerName = "UP",
            ownerFace = "",
            duration = 120,
            quality = 80,
            qualityDesc = "1080P",
            videoUrl = "",
            audioUrl = "",
            status = DownloadStatus.COMPLETED,
            filePath = "/tmp/downloads/BV1cleanup_7_80.mp4",
            localAudioTrackPath = "/tmp/downloads/BV1cleanup_7_80_audio_track.m4a",
            localCoverPath = "/tmp/downloads/BV1cleanup_7_80_cover.jpg",
            localSubtitleManifestPath = "/tmp/downloads/subtitle/BV1cleanup_7_80_manifest.json",
            localSubtitlePaths = listOf("/tmp/downloads/subtitle/BV1cleanup_7_80_sub_1.json"),
        )

        val targets = resolveDownloadCleanupTargets(
            taskId = task.id,
            task = task,
            taskDirectoryPath = directory.path
        )

        assertEquals(directory.absolutePath, targets.taskDirectoryPath)
        assertTrue(File(directory, "${task.id}_video.m4s").absolutePath in targets.filePaths)
        assertTrue(File(directory, "${task.id}_audio.m4s").absolutePath in targets.filePaths)
        assertTrue(File(directory, "${task.id}_audio_track.m4a").absolutePath in targets.filePaths)
        assertTrue(File(directory, "${task.id}.mp4").absolutePath in targets.filePaths)
        assertTrue(File(directory, "${task.id}_cover.jpg").absolutePath in targets.filePaths)
        assertTrue("/tmp/downloads/BV1cleanup_7_80.mp4" in targets.filePaths)
        assertTrue("/tmp/downloads/BV1cleanup_7_80_audio_track.m4a" in targets.filePaths)
        assertTrue("/tmp/downloads/BV1cleanup_7_80_cover.jpg" in targets.filePaths)
        assertTrue("/tmp/downloads/subtitle/BV1cleanup_7_80_manifest.json" in targets.filePaths)
        assertTrue("/tmp/downloads/subtitle/BV1cleanup_7_80_sub_1.json" in targets.filePaths)
    }

    @Test
    fun splitDownloadTracks_arePreservedForFlacDolbyAudioAndDolbyVision() {
        assertFalse(shouldKeepSplitDownloadTracks(videoMime = "video/hevc", audioMime = "audio/mp4a-latm"))
        assertTrue(shouldKeepSplitDownloadTracks(videoMime = "video/hevc", audioMime = "audio/flac"))
        assertTrue(shouldKeepSplitDownloadTracks(videoMime = "video/hevc", audioMime = "audio/eac3"))
        assertTrue(shouldKeepSplitDownloadTracks(videoMime = "video/hevc", audioMime = "audio/eac3-joc"))
        assertTrue(shouldKeepSplitDownloadTracks(videoMime = "video/dolby-vision", audioMime = "audio/mp4a-latm"))
    }

    @Test
    fun splitArchiveKeepsBothOriginalTracks() {
        val videoBytes = byteArrayOf(0, 1, 2, 3)
        val audioBytes = byteArrayOf(4, 5, 6)
        val video = File.createTempFile("video", ".mp4").apply { writeBytes(videoBytes) }
        val audio = File.createTempFile("audio", ".m4a").apply { writeBytes(audioBytes) }
        try {
            val output = ByteArrayOutputStream()
            writeSplitDownloadArchive(video, audio, output) {}
            ZipInputStream(output.toByteArray().inputStream()).use { archive ->
                assertEquals("video.mp4", archive.nextEntry.name)
                assertContentEquals(videoBytes, archive.readBytes())
                assertEquals("audio.m4a", archive.nextEntry.name)
                assertContentEquals(audioBytes, archive.readBytes())
                assertEquals(null, archive.nextEntry)
            }
        } finally {
            video.delete()
            audio.delete()
        }
    }
}
