package com.android.purebilibili.feature.download

import java.io.File
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal fun writeSplitDownloadArchive(
    video: File,
    audio: File,
    output: OutputStream,
    checkActive: () -> Unit,
) {
    ZipOutputStream(output).use { archive ->
        archive.setLevel(Deflater.NO_COMPRESSION)
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        listOf("video.mp4" to video, "audio.m4a" to audio).forEach { (name, source) ->
            archive.putNextEntry(ZipEntry(name))
            source.inputStream().use { input ->
                while (true) {
                    checkActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    archive.write(buffer, 0, read)
                }
            }
            archive.closeEntry()
        }
        checkActive()
    }
}
