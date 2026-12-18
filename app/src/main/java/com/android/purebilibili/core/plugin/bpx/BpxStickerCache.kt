package com.android.purebilibili.core.plugin.bpx

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.android.purebilibili.core.network.NetworkModule
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * BPX 图片表情包安全下载与缓存：
 * - 强制无 Cookie、精确域名白名单 HTTPS、`BpxNetworkGuard` SSRF 拦截；
 * - 限制单张 ≤ 4 MiB 并按文件魔数校验真实图片格式（PNG / JPEG / GIF / WebP）；
 * - 写入私有缓存目录 `cacheDir/bpx_stickers/` 并通过 `FileProvider` 输出 `content://` Uri 供现有评论发图链路流式上传。
 */
internal object BpxStickerCache {
    private const val MAX_STICKER_BYTES = 4L * 1024 * 1024
    internal const val MAX_CACHE_TOTAL_BYTES = 64L * 1024 * 1024
    private val httpClient by lazy {
        BpxNetworkGuard.restrict(OkHttpClient.Builder())
            .cookieJar(CookieJar.NO_COOKIES)
            .protocols(NetworkModule.resolveSharedNetworkProtocols())
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
            .also { NetworkModule.registerIdleConnectionPool(it.connectionPool) }
    }

    internal data class StickerFormat(val extension: String, val mimeType: String)

    internal fun detectImageFormat(bytes: ByteArray): StickerFormat? {
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() && bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() && bytes[7] == 0x0A.toByte()
        ) {
            return StickerFormat("png", "image/png")
        }
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        ) {
            return StickerFormat("jpg", "image/jpeg")
        }
        if (bytes.size >= 6 &&
            bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() && bytes[2] == 'F'.code.toByte() &&
            bytes[3] == '8'.code.toByte() && (bytes[4] == '7'.code.toByte() || bytes[4] == '9'.code.toByte()) &&
            bytes[5] == 'a'.code.toByte()
        ) {
            return StickerFormat("gif", "image/gif")
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        ) {
            return StickerFormat("webp", "image/webp")
        }
        return null
    }

    internal fun pruneOldCacheFiles(
        dir: File,
        maxBytes: Long = MAX_CACHE_TOTAL_BYTES,
        protectedFile: File? = null,
    ): Int {
        val files = dir.listFiles { file -> file.isFile && !file.name.endsWith(".tmp") }
            .orEmpty()
            .sortedBy { it.lastModified() }
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return 0
        var deleted = 0
        val protectedPath = protectedFile?.absolutePath
        for (file in files) {
            if (total <= maxBytes) break
            if (protectedPath != null && file.absolutePath == protectedPath) continue
            val size = file.length()
            if (file.delete()) {
                total -= size
                deleted++
            }
        }
        return deleted
    }

    suspend fun fetchAsContentUri(
        context: Context,
        rawUrl: String,
        allowedDomains: Set<String>,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawUrl.trim()
            if (BpxLocalStickerPackImporter.isLocalStickerUri(trimmed)) {
                val localFile = BpxLocalStickerPackImporter.resolveLocalStickerFile(context, trimmed)
                    ?: error("本地表情图片不存在或已被移除")
                return@runCatching FileProvider.getUriForFile(
                    context.applicationContext,
                    "${context.applicationContext.packageName}.fileprovider",
                    localFile,
                )
            }
            val validated = BpxNetworkGuard.validateUrl(trimmed, allowedDomains).toString()
            val dir = File(context.applicationContext.cacheDir, "bpx_stickers").apply { mkdirs() }
            val hash = BpxOfflineCodec.sha256Hex(validated.toByteArray(Charsets.UTF_8))
            val existing = listOf("png", "jpg", "gif", "webp")
                .map { File(dir, "$hash.$it") }
                .firstOrNull { it.isFile && it.length() > 0L }
            val file = existing?.also { it.setLastModified(System.currentTimeMillis()) } ?: run {
                val request = Request.Builder()
                    .url(validated)
                    .header("User-Agent", "BiliPai-BPX-Sticker/2.0")
                    .get()
                    .build()
                val bytes = httpClient.newCall(request).execute().use { resp ->
                    require(resp.isSuccessful) { "表情图片加载失败: HTTP ${resp.code}" }
                    require(!resp.body.source().request(MAX_STICKER_BYTES + 1)) { "表情图片超过 4 MiB 上限" }
                    resp.body.bytes()
                }
                val format = detectImageFormat(bytes)
                    ?: error("表情图片格式无效（仅支持 PNG / JPEG / GIF / WebP）")
                val target = File(dir, "$hash.${format.extension}")
                val temp = File(dir, "$hash.${format.extension}.tmp")
                temp.writeBytes(bytes)
                if (!temp.renameTo(target)) {
                    target.writeBytes(bytes)
                    temp.delete()
                }
                target.setLastModified(System.currentTimeMillis())
                pruneOldCacheFiles(dir = dir, protectedFile = target)
                target
            }
            FileProvider.getUriForFile(
                context.applicationContext,
                "${context.applicationContext.packageName}.fileprovider",
                file,
            )
        }.onFailure { if (it is CancellationException) throw it }
    }
}
