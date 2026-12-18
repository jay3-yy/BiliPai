package com.android.purebilibili.core.plugin.bpx

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 本地离线图片表情包（`.zip`）导入与安全路径解析：
 * - 使用受限本地 scheme `bpx-local://<packId>/<fileName>`，不要求任何联网权限；
 * - 防 Zip Bomb 与路径穿越：单图 ≤ 4 MiB、总解压 ≤ 32 MiB、最多 60 张图片、魔数校验 PNG/JPEG/GIF/WebP。
 */
internal object BpxLocalStickerPackImporter {
    const val SCHEME_PREFIX = "bpx-local://"
    private const val DIR_NAME = "bpx_local_stickers"
    private const val MAX_SINGLE_BYTES = 4L * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 32L * 1024 * 1024
    private const val MAX_STICKERS = 60

    private val packIdRegex = Regex("^[a-z0-9_]{1,40}$")
    private val fileNameRegex = Regex("^[a-zA-Z0-9_-]{1,48}\\.(png|jpg|gif|webp)$")
    private val prettyJson = Json { prettyPrint = true; encodeDefaults = true }

    fun isLocalStickerUri(raw: String?): Boolean =
        raw?.trim()?.startsWith(SCHEME_PREFIX, ignoreCase = false) == true

    fun validateLocalStickerUri(raw: String): Boolean {
        val parts = parseLocalStickerUri(raw) ?: return false
        return packIdRegex.matches(parts.first) && fileNameRegex.matches(parts.second)
    }

    private fun parseLocalStickerUri(raw: String): Pair<String, String>? {
        if (!raw.startsWith(SCHEME_PREFIX)) return null
        val rest = raw.removePrefix(SCHEME_PREFIX)
        val slash = rest.indexOf('/')
        if (slash <= 0 || slash != rest.lastIndexOf('/')) return null
        val packId = rest.substring(0, slash)
        val fileName = rest.substring(slash + 1)
        if (!packIdRegex.matches(packId) || !fileNameRegex.matches(fileName)) return null
        return packId to fileName
    }

    fun resolveLocalStickerFile(context: Context, rawUri: String): File? {
        val (packId, fileName) = parseLocalStickerUri(rawUri.trim()) ?: return null
        val root = File(context.applicationContext.filesDir, DIR_NAME).canonicalFile
        val target = File(File(root, packId), fileName).canonicalFile
        if (!target.path.startsWith(root.path + File.separator)) return null
        return target.takeIf { it.isFile && it.length() > 0L }
    }

    fun deletePackFilesForExtension(context: Context, extensionId: String) {
        if (!extensionId.startsWith("local.stickers.")) return
        val packId = extensionId.removePrefix("local.stickers.")
        if (!packIdRegex.matches(packId)) return
        File(File(context.applicationContext.filesDir, DIR_NAME), packId).deleteRecursively()
    }

    suspend fun importZipAsPreview(context: Context, zipUri: Uri): Result<BpxPreviewPackage> =
        withContext(Dispatchers.IO) {
            runCatching {
                val app = context.applicationContext
                val displayName = queryZipDisplayName(app, zipUri)
                    ?.removeSuffix(".zip")
                    ?.removeSuffix(".ZIP")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: "本地表情包"
                val rawPackHash = BpxOfflineCodec.sha256Hex(
                    "$displayName:${System.currentTimeMillis()}".toByteArray(Charsets.UTF_8),
                ).take(12)
                val packId = "pack_$rawPackHash"
                val packDir = File(File(app.filesDir, DIR_NAME), packId)
                if (packDir.exists()) packDir.deleteRecursively()
                packDir.mkdirs()

                val keys = mutableListOf<BpxComposerKey>()
                var totalBytes = 0L
                val success = try {
                    val stream = app.contentResolver.openInputStream(zipUri)
                        ?: error("无法读取所选压缩包")
                    stream.use { input ->
                        ZipInputStream(input).use { zip ->
                            while (keys.size < MAX_STICKERS) {
                                val entry = zip.nextEntry ?: break
                                if (entry.isDirectory) {
                                    zip.closeEntry()
                                    continue
                                }
                                val entryName = entry.name.replace('\\', '/')
                                if (entryName.contains("..") ||
                                    entryName.startsWith("/") ||
                                    entryName.startsWith("__MACOSX/") ||
                                    entryName.substringAfterLast('/').startsWith(".")
                                ) {
                                    zip.closeEntry()
                                    continue
                                }
                                val bytes = readEntryBounded(zip, MAX_SINGLE_BYTES)
                                zip.closeEntry()
                                if (bytes == null || bytes.isEmpty()) continue
                                val format = BpxStickerCache.detectImageFormat(bytes) ?: continue
                                if (totalBytes + bytes.size > MAX_TOTAL_BYTES) {
                                    error("表情包解压后超过 32 MiB 安全上限")
                                }
                                totalBytes += bytes.size
                                val index = keys.size + 1
                                val fileName = "s_%02d.%s".format(index, format.extension)
                                File(packDir, fileName).writeBytes(bytes)
                                val label = entryName.substringAfterLast('/')
                                    .substringBeforeLast('.')
                                    .trim()
                                    .ifEmpty { "表情$index" }
                                    .take(24)
                                keys += BpxComposerKey(
                                    label = label,
                                    imageUrl = "$SCHEME_PREFIX$packId/$fileName",
                                    hint = label,
                                )
                            }
                        }
                    }
                    keys.isNotEmpty()
                } catch (e: Exception) {
                    packDir.deleteRecursively()
                    throw e
                }
                if (!success) {
                    packDir.deleteRecursively()
                    error("压缩包内未找到有效图片（支持 PNG / JPEG / GIF / WebP）")
                }

                val extId = "local.stickers.$packId"
                val manifest = BpxManifest(
                    bpxVersion = 2,
                    id = extId,
                    name = displayName.take(32),
                    version = "1.0.0",
                    description = "本地离线表情包（共 ${keys.size} 张，零联网直接作为评论图片发送）",
                    author = BpxAuthor(name = "本地导入"),
                    mounts = listOf(
                        BpxMount(
                            slot = "comment.composer",
                            id = "stickers",
                            title = displayName.take(12),
                            priority = 6,
                        ),
                    ),
                    composer = BpxComposerSpec(
                        tabs = listOf(
                            BpxComposerTab(
                                id = "local_pack",
                                title = displayName.take(12),
                                layout = "stickers",
                                columns = 4,
                                keys = keys,
                            ),
                        ),
                    ),
                )
                val rawJson = prettyJson.encodeToString(BpxManifest.serializer(), manifest)
                BpxOfflineCodec.parseBpxSource(
                    rawSource = rawJson,
                    sourceOrigin = "local_sticker_zip",
                    trustStatus = BpxTrustStatus.LOCAL_UNVERIFIED,
                    sourceFileName = "$packId.bpx.json",
                ).getOrThrow()
            }.onFailure { if (it is CancellationException) throw it }
        }

    private fun readEntryBounded(zip: ZipInputStream, maxBytes: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val n = zip.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun queryZipDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
    }.getOrNull()
}
