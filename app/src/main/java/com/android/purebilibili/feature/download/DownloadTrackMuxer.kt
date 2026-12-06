@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.download

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.media3.common.C
import androidx.media3.common.util.MediaFormatUtil
import androidx.media3.container.Mp4OrientationData
import androidx.media3.muxer.BufferInfo
import androidx.media3.muxer.Mp4Muxer
import com.android.purebilibili.core.util.Logger
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal fun shouldKeepSplitDownloadTracks(
    videoMime: String?,
    audioMime: String?,
): Boolean {
    val normalizedAudio = audioMime?.trim()?.lowercase()
    val nonStandardMp4Audio = normalizedAudio != null &&
        normalizedAudio != MediaFormat.MIMETYPE_AUDIO_AAC
    val isDolbyVisionVideo = videoMime?.trim()?.equals("video/dolby-vision", ignoreCase = true) == true
    return nonStandardMp4Audio || isDolbyVisionVideo
}

internal suspend fun mergeDownloadTracks(
    video: File?,
    audio: File,
    output: File,
    splitAudioOutput: File? = null,
): Boolean =
    withContext(Dispatchers.IO) {
        val checkActive = { ensureActive() }
        try {
            if (output.exists() && !output.delete()) throw IOException(localizedString(R.string.w13_dl_mux_clean_old, "无法清理旧的合成文件"))
            if (splitAudioOutput != null && splitAudioOutput.exists() && !splitAudioOutput.delete()) {
                throw IOException(localizedString(R.string.w13_dl_mux_clean_split_audio, "无法清理旧的分轨音频文件"))
            }
            var useSplitAudio = false
            withDownloadTracks(video, audio) { tracks ->
                val videoMime = if (video != null) tracks.first().format.getString(MediaFormat.KEY_MIME) else null
                val audioMime = tracks.last().format.getString(MediaFormat.KEY_MIME)
                useSplitAudio = shouldKeepSplitDownloadTracks(videoMime, audioMime)
            }
            if (useSplitAudio) {
                if (video == null) {
                    copyDownloadFile(audio, output, checkActive)
                    return@withContext false
                }
                val persistentAudio = requireNotNull(splitAudioOutput) { localizedString(R.string.w13_dl_mux_missing_audio_path, localizedString(R.string.w13_dl_mux_missing_audio_path, "缺少分轨音频输出路径")) }
                copyDownloadFile(video, output, checkActive)
                copyDownloadFile(audio, persistentAudio, checkActive)
                return@withContext true
            }
            try {
                withDownloadTracks(video, audio) { tracks ->
                    writePlatformMp4(tracks, output, checkActive)
                }
            } catch (failure: PlatformSampleWriteException) {
                checkActive()
                Logger.w("DownloadManager", "System muxer rejected a sample. Remuxing local tracks.", failure)
                if (!output.delete()) throw IOException(localizedString(R.string.w13_dl_mux_clean_incomplete, localizedString(R.string.w13_dl_mux_clean_incomplete, "无法清理未完成的合成文件")), failure)
                withDownloadTracks(video, audio) { tracks ->
                    writeMedia3Mp4(tracks, output, checkActive)
                }
                if (video != null) requireReadableDownloadTrack(output, DownloadAssetKind.VIDEO)
                requireReadableDownloadTrack(output, DownloadAssetKind.AUDIO)
            }
            checkActive()
            false
        } catch (error: Exception) {
            output.delete()
            splitAudioOutput?.delete()
            if (error is CancellationException) throw error
            throw IllegalStateException(localizedString(R.string.w13_dl_mux_failed_fmt, localizedString(R.string.w13_dl_mux_failed_fmt, "音视频合成失败: ${error.message}", error.message.orEmpty()), error.message.orEmpty()), error)
        }
    }

private fun copyDownloadFile(source: File, target: File, checkActive: () -> Unit) {
    target.parentFile?.mkdirs()
    source.inputStream().use { input ->
        target.outputStream().use { output ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                checkActive()
                val read = input.read(buffer)
                if (read < 0) break
                if (read > 0) output.write(buffer, 0, read)
            }
        }
    }
}

private class PlatformSampleWriteException(cause: IllegalStateException) :
    IllegalStateException(cause.message, cause)

private class DownloadMuxTrack(
    val extractor: MediaExtractor,
    val format: MediaFormat,
) {
    val maxInputSize: Int = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
        format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
    } else {
        0
    }
}

private inline fun withDownloadTracks(video: File?, audio: File, useTracks: (List<DownloadMuxTrack>) -> Unit) {
    val audioExtractor = MediaExtractor()
    val videoExtractor = video?.let { MediaExtractor() }
    try {
        val videoTrack = videoExtractor?.selectDownloadTrack(checkNotNull(video), "video/")
        val audioTrack = audioExtractor.selectDownloadTrack(audio, "audio/")
        useTracks(listOfNotNull(videoTrack, audioTrack))
    } finally {
        videoExtractor?.release()
        audioExtractor.release()
    }
}

private fun MediaExtractor.selectDownloadTrack(file: File, mimePrefix: String): DownloadMuxTrack {
    setDataSource(file.absolutePath)
    for (index in 0 until trackCount) {
        val format = getTrackFormat(index)
        if (format.getString(MediaFormat.KEY_MIME)?.startsWith(mimePrefix) == true) {
            selectTrack(index)
            check(sampleTrackIndex == index) { localizedString(R.string.w13_dl_mux_no_samples_fmt, localizedString(R.string.w13_dl_mux_no_samples_fmt, "没有可合成的 ${mimePrefix.substringBefore('/')} 轨采样", mimePrefix.substringBefore('/')), mimePrefix.substringBefore('/')) }
            return DownloadMuxTrack(this, format)
        }
    }
    error(localizedString(R.string.w13_dl_mux_missing_track_fmt, localizedString(R.string.w13_dl_mux_missing_track_fmt, "缺少 ${mimePrefix.substringBefore('/')} 轨", mimePrefix.substringBefore('/')), mimePrefix.substringBefore('/')))
}

private fun writePlatformMp4(tracks: List<DownloadMuxTrack>, output: File, checkActive: () -> Unit) {
    val canUseMedia3 = tracks.all { track ->
        val mime = track.format.getString(MediaFormat.KEY_MIME) ?: return@all false
        mime in Mp4Muxer.SUPPORTED_VIDEO_SAMPLE_MIME_TYPES || mime in Mp4Muxer.SUPPORTED_AUDIO_SAMPLE_MIME_TYPES
    }
    val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    try {
        val trackIds = tracks.map { muxer.addTrack(it.format) }
        muxer.start()
        val info = MediaCodec.BufferInfo()
        copyDownloadSamples(tracks, checkActive) { track, buffer, timeUs, isSync ->
            info.set(0, buffer.remaining(), timeUs, if (isSync) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
            try {
                muxer.writeSampleData(trackIds[track], buffer, info)
            } catch (error: IllegalStateException) {
                if (!canUseMedia3) throw error
                throw PlatformSampleWriteException(error)
            }
        }
        muxer.stop()
    } catch (error: Exception) {
        // 系统封装器写入失败后，release 也可能因隐式 stop 失败而抛错。
        runCatching { muxer.release() }.exceptionOrNull()?.let(error::addSuppressed)
        throw error
    }
    muxer.release()
}

private fun writeMedia3Mp4(tracks: List<DownloadMuxTrack>, output: File, checkActive: () -> Unit) {
    output.outputStream().use { stream ->
        Mp4Muxer.Builder(stream)
            .setSampleBatchingEnabled(true)
            .setSampleCopyingEnabled(true)
            .setAttemptStreamableOutputEnabled(false)
            .build()
            .use { muxer ->
                val formats = tracks.map { MediaFormatUtil.createFormatFromMediaFormat(it.format) }
                formats.firstOrNull { it.sampleMimeType?.startsWith("video/") == true }?.let { format ->
                    muxer.addMetadataEntry(Mp4OrientationData(format.rotationDegrees))
                }
                val trackIds = formats.mapIndexed { index, format -> muxer.addTrack(index, format) }
                copyDownloadSamples(tracks, checkActive) { track, buffer, timeUs, isSync ->
                    val flags = if (isSync) C.BUFFER_FLAG_KEY_FRAME else 0
                    muxer.writeSampleData(trackIds[track], buffer, BufferInfo(timeUs, buffer.remaining(), flags))
                }
            }
    }
}

private inline fun copyDownloadSamples(
    tracks: List<DownloadMuxTrack>,
    checkActive: () -> Unit,
    write: (track: Int, buffer: ByteBuffer, timeUs: Long, isSync: Boolean) -> Unit,
) {
    val buffer = ByteBuffer.allocate(resolveMuxerSampleBufferSize(tracks.map { it.maxInputSize }))
    val sampleTimes = LongArray(tracks.size) { tracks[it].extractor.currentSampleTimeUs() }
    while (true) {
        checkActive()
        // 只比较各轨当前采样，保持轨内解码顺序和原始显示时间戳。
        val index = if (tracks.size == 2 && sampleTimes[1] < sampleTimes[0]) 1 else 0
        val timeUs = sampleTimes[index]
        if (timeUs == Long.MAX_VALUE) break
        val extractor = tracks[index].extractor
        buffer.clear()
        val size = extractor.readSampleData(buffer, 0)
        check(size >= 0) { localizedString(R.string.w13_dl_mux_read_sample_failed, localizedString(R.string.w13_dl_mux_read_sample_failed, "无法读取待合成的媒体采样")) }
        buffer.position(0)
        buffer.limit(size)
        val isSync = extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
        write(index, buffer, timeUs, isSync)
        extractor.advance()
        sampleTimes[index] = extractor.currentSampleTimeUs()
    }
}

private fun MediaExtractor.currentSampleTimeUs(): Long {
    val timeUs = sampleTime
    return if (timeUs == -1L && sampleTrackIndex < 0) Long.MAX_VALUE else timeUs
}
