package com.android.purebilibili.feature.audio.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import com.android.purebilibili.core.store.LocalAudioTrack
import com.android.purebilibili.core.store.parseLocalAudioCoverTrackId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

private const val COVER_CACHE_DIR = "local_audio_covers"
private const val COVER_MAX_DIMENSION_PX = 600
private const val COVER_JPEG_QUALITY = 86
private const val COVER_CACHE_MAX_BYTES = 48L * 1024L * 1024L

/**
 * 本地音频封面按需提取与磁盘 LRU 缓存：
 * - 滚动列表只为进入视口的曲目提取封面，最大并发 2，无封面曲目写入负缓存避免反复打开音频文件。
 * - 同时为 MediaSession / 锁屏 / Android Auto 提供字节级封面输出。
 */
internal object LocalAudioArtworkCache {
    private val extractionSemaphore = Semaphore(2)

    fun cacheDir(context: Context): File = File(context.cacheDir, COVER_CACHE_DIR)

    fun clearCache(context: Context) {
        runCatching { cacheDir(context).deleteRecursively() }
    }

    suspend fun getOrExtractCoverFile(
        context: Context,
        track: LocalAudioTrack,
    ): File? = withContext(Dispatchers.IO) {
        val dir = cacheDir(context).apply { mkdirs() }
        val key = "${track.id}_${track.dateModifiedSec}"
        val cachedFile = File(dir, "$key.jpg")
        if (cachedFile.isFile && cachedFile.length() > 0L) {
            cachedFile.setLastModified(System.currentTimeMillis())
            return@withContext cachedFile
        }
        val noneMarker = File(dir, "$key.none")
        if (noneMarker.isFile) {
            return@withContext null
        }

        extractionSemaphore.withPermit {
            if (cachedFile.isFile && cachedFile.length() > 0L) return@withPermit cachedFile
            if (noneMarker.isFile) return@withPermit null

            val jpegBytes = extractScaledCoverJpeg(
                context = context,
                audioUri = track.contentUri,
                albumArtUri = track.coverUri,
                folderCoverUri = track.folderCoverUri,
            )
            if (jpegBytes == null || jpegBytes.isEmpty()) {
                runCatching { noneMarker.createNewFile() }
                return@withPermit null
            }
            val tmpFile = File(dir, "$key.jpg.tmp")
            runCatching {
                FileOutputStream(tmpFile).use { it.write(jpegBytes) }
                if (!tmpFile.renameTo(cachedFile)) {
                    tmpFile.copyTo(cachedFile, overwrite = true)
                    tmpFile.delete()
                }
                trimDiskCacheIfNeeded(dir)
            }.onFailure {
                tmpFile.delete()
            }
            cachedFile.takeIf { it.isFile && it.length() > 0L }
        }
    }

    /**
     * 供 `:playback` 独立进程或锁屏通知直接读取当前曲目封面字节（`MediaMetadata.setArtworkData`），
     * 跨进程、锁屏、Android Auto 均无需额外 URI 授权。
     */
    suspend fun extractArtworkBytesForMediaSession(
        context: Context,
        audioUri: String?,
        trackId: String?,
    ): ByteArray? = withContext(Dispatchers.IO) {
        if (audioUri.isNullOrBlank()) return@withContext null
        // 若主进程已经缓存过封面文件，直接命中磁盘
        if (!trackId.isNullOrBlank()) {
            val dir = cacheDir(context)
            val existing = dir.listFiles { file ->
                file.isFile && file.name.startsWith("${trackId}_") && file.name.endsWith(".jpg")
            }?.maxByOrNull { it.lastModified() }
            if (existing != null && existing.length() in 1..(1024 * 1024)) {
                runCatching { return@withContext existing.readBytes() }
            }
        }
        extractScaledCoverJpeg(
            context = context,
            audioUri = audioUri,
            albumArtUri = "",
            folderCoverUri = "",
        )
    }

    private fun extractScaledCoverJpeg(
        context: Context,
        audioUri: String,
        albumArtUri: String,
        folderCoverUri: String,
    ): ByteArray? {
        val uri = runCatching { Uri.parse(audioUri) }.getOrNull()
        // 1. Android 10+ 优先走系统缩略图缓存（极快，对 MediaStore 音频直接生效）
        if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            uri.scheme.equals("content", ignoreCase = true)
        ) {
            runCatching {
                context.contentResolver.loadThumbnail(
                    uri,
                    Size(COVER_MAX_DIMENSION_PX, COVER_MAX_DIMENSION_PX),
                    null,
                )
            }.getOrNull()?.let { bitmap ->
                return compressBitmapToJpegAndRecycle(bitmap)
            }
        }

        // 2. 读取音频内嵌封面（APIC / FLAC PICTURE / MP4 covr）
        if (uri != null) {
            val embedded = extractEmbeddedPictureBytes(context, uri)
            if (embedded != null && embedded.isNotEmpty()) {
                decodeAndScaleToJpeg(embedded)?.let { return it }
            }
        }

        // 3. 回退到同目录封面或 MediaStore 专辑图
        listOf(folderCoverUri, albumArtUri)
            .filter { it.isNotBlank() && it != audioUri }
            .forEach { fallbackUri ->
                val raw = readSmallImageUriBytes(context, fallbackUri)
                if (raw != null && raw.isNotEmpty()) {
                    decodeAndScaleToJpeg(raw)?.let { return it }
                }
            }

        return null
    }

    private fun extractEmbeddedPictureBytes(context: Context, uri: Uri): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.embeddedPicture
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun readSmallImageUriBytes(context: Context, uriStr: String): ByteArray? {
        return runCatching {
            val uri = Uri.parse(uriStr)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                val maxBytes = 8 * 1024 * 1024
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) return null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        }.getOrNull()
    }

    private fun decodeAndScaleToJpeg(raw: ByteArray): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxSide / (sample * 2) >= COVER_MAX_DIMENSION_PX) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size, opts) ?: return null
        return compressBitmapToJpegAndRecycle(decoded)
    }

    private fun compressBitmapToJpegAndRecycle(bitmap: Bitmap): ByteArray? {
        val scaled = if (maxOf(bitmap.width, bitmap.height) > COVER_MAX_DIMENSION_PX) {
            val scale = COVER_MAX_DIMENSION_PX.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
            val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
            val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, w, h, true).also {
                if (it !== bitmap) bitmap.recycle()
            }
        } else {
            bitmap
        }
        return try {
            ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, COVER_JPEG_QUALITY, out)
                out.toByteArray()
            }
        } finally {
            if (!scaled.isRecycled) scaled.recycle()
        }
    }

    private fun trimDiskCacheIfNeeded(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= COVER_CACHE_MAX_BYTES) return
        val target = (COVER_CACHE_MAX_BYTES * 3) / 4
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= target) break
            val len = file.length()
            if (file.delete()) total -= len
        }
    }
}

/**
 * Coil 3 自定义 Fetcher：拦截 `local-audio-cover://<trackId>` 并返回按需磁盘缓存的本地封面。
 */
internal class LocalAudioCoverFetcher(
    private val context: Context,
    private val trackId: String,
) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        val track = try {
            LocalAudioRepository.getTrackById(context, trackId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } ?: return null

        val coverFile = LocalAudioArtworkCache.getOrExtractCoverFile(context, track) ?: return null
        return SourceFetchResult(
            source = ImageSource(
                file = coverFile.toOkioPath(),
                fileSystem = FileSystem.SYSTEM,
            ),
            mimeType = "image/jpeg",
            dataSource = DataSource.DISK,
        )
    }

    class Factory(private val appContext: Context) : Fetcher.Factory<coil3.Uri> {
        override fun create(
            data: coil3.Uri,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher? {
            val trackId = parseLocalAudioCoverTrackId(data.toString()) ?: return null
            return LocalAudioCoverFetcher(appContext, trackId)
        }
    }
}
