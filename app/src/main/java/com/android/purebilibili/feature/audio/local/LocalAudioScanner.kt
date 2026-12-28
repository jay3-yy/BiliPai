package com.android.purebilibili.feature.audio.local

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.android.purebilibili.core.store.LocalAudioSettings
import com.android.purebilibili.core.store.LocalAudioSourceType
import com.android.purebilibili.core.store.LocalAudioTrack
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Locale

private const val TAG = "LocalAudioScanner"
private const val MAX_SAF_DEPTH = 12
private const val SAF_METADATA_CONCURRENCY = 3

internal data class LocalAudioScanProgress(
    val scannedFiles: Int = 0,
    val matchedTracks: Int = 0,
    val currentFolder: String = "",
)

internal object LocalAudioPermissionHelper {
    fun requiredReadAudioPermission(sdkInt: Int = Build.VERSION.SDK_INT): String =
        if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasReadAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            requiredReadAudioPermission(),
        ) == PackageManager.PERMISSION_GRANTED
}

/**
 * 高性能本地音频扫描器：
 * - MediaStore 路径采用单次 Cursor 查询（不逐文件打开），千首曲库通常在 0.5 秒内完成。
 * - SAF 文件夹路径直接批量查询 DocumentsContract（避开慢速 DocumentFile 逐属性 IPC），
 *   结合 (uri, size, lastModified) 增量复用已有元数据并限制并发度。
 */
internal object LocalAudioScanner {

    suspend fun scanMediaStore(
        context: Context,
        settings: LocalAudioSettings,
        onProgress: (LocalAudioScanProgress) -> Unit = {},
    ): List<LocalAudioTrack> = withContext(Dispatchers.IO) {
        if (!LocalAudioPermissionHelper.hasReadAudioPermission(context)) {
            return@withContext emptyList()
        }
        val resolver = context.contentResolver
        val lrcLookup = queryMediaStoreLrcMap(context)
        currentCoroutineContext().ensureActive()

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        val tracks = ArrayList<LocalAudioTrack>(256)
        var scannedCount = 0
        resolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleIdx = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val albumIdIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
            val durationIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val mimeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val sizeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val modifiedIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
            val displayNameIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val relativePathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1
            @Suppress("DEPRECATION")
            val dataIdx = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            } else -1

            while (cursor.moveToNext()) {
                scannedCount += 1
                if (scannedCount % 64 == 0) {
                    currentCoroutineContext().ensureActive()
                    onProgress(LocalAudioScanProgress(scannedCount, tracks.size))
                }
                val id = cursor.getLong(idIdx)
                val fileName = if (displayNameIdx >= 0) cursor.getString(displayNameIdx).orEmpty() else ""
                val mimeType = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                if (!isSupportedLocalAudioFile(fileName, mimeType)) continue

                val durationMs = if (durationIdx >= 0) cursor.getLong(durationIdx).coerceAtLeast(0L) else 0L
                val sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L
                val dateModifiedSec = if (modifiedIdx >= 0) cursor.getLong(modifiedIdx).coerceAtLeast(0L) else 0L
                val relativePath = if (relativePathIdx >= 0) cursor.getString(relativePathIdx).orEmpty() else ""
                val filePath = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""

                if (!shouldIncludeScannedTrack(
                        durationMs = durationMs,
                        minDurationSec = settings.minDurationSec,
                        skipSystemSounds = settings.skipSystemSounds,
                        relativePath = relativePath,
                        filePath = filePath,
                        sourceType = LocalAudioSourceType.MEDIA_STORE,
                        excludedFolderPaths = settings.excludedFolderPaths,
                    )
                ) continue

                val parsedName = parseLocalAudioFilename(fileName)
                val rawTitle = if (titleIdx >= 0) normalizeLocalAudioTag(cursor.getString(titleIdx)) else ""
                val rawArtist = if (artistIdx >= 0) normalizeLocalAudioTag(cursor.getString(artistIdx)) else ""
                val rawAlbum = if (albumIdx >= 0) normalizeLocalAudioTag(cursor.getString(albumIdx)) else ""
                val albumId = if (albumIdIdx >= 0) cursor.getLong(albumIdIdx) else 0L

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id,
                ).toString()
                val albumArtUri = if (albumId > 0L) {
                    ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId,
                    ).toString()
                } else ""

                val folderPath = normalizeFolderPath(
                    relativePath.ifBlank { parentPathOf(filePath) }
                )
                val folderName = extractFolderDisplayName(folderPath)
                val lrcKey = buildLrcLookupKey(folderPath, extractBaseFileName(fileName))
                val lyricsUri = lrcLookup[lrcKey].orEmpty()

                tracks += LocalAudioTrack(
                    id = buildMediaStoreLocalAudioId(id),
                    contentUri = contentUri,
                    title = rawTitle.ifBlank { parsedName.title },
                    artist = rawArtist.ifBlank { parsedName.artist },
                    album = rawAlbum,
                    durationMs = durationMs,
                    coverUri = albumArtUri,
                    lyricsUri = lyricsUri,
                    folderCoverUri = "",
                    folderPath = folderPath,
                    folderName = folderName,
                    fileName = fileName,
                    mimeType = mimeType,
                    formatLabel = resolveLocalAudioFormatLabel(fileName, mimeType),
                    sizeBytes = sizeBytes,
                    dateModifiedSec = dateModifiedSec,
                    sourceType = LocalAudioSourceType.MEDIA_STORE,
                    sourceTreeUri = "",
                    filePath = filePath,
                )
            }
        }
        onProgress(LocalAudioScanProgress(scannedCount, tracks.size))
        tracks
    }

    private fun queryMediaStoreLrcMap(context: Context): Map<String, String> {
        val result = HashMap<String, String>()
        val projection = buildList {
            add(MediaStore.Files.FileColumns._ID)
            add(MediaStore.Files.FileColumns.DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Files.FileColumns.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Files.FileColumns.DATA)
            }
        }.toTypedArray()

        runCatching {
            val uri = MediaStore.Files.getContentUri("external")
            context.contentResolver.query(
                uri,
                projection,
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?",
                arrayOf("%.lrc"),
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val relIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                } else -1
                @Suppress("DEPRECATION")
                val dataIdx = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                } else -1
                if (idIdx < 0 || nameIdx < 0) return@use
                while (cursor.moveToNext()) {
                    val fileId = cursor.getLong(idIdx)
                    val displayName = cursor.getString(nameIdx).orEmpty()
                    if (!isSidecarLyricFile(displayName)) continue
                    val folder = normalizeFolderPath(
                        if (relIdx >= 0) cursor.getString(relIdx).orEmpty()
                        else if (dataIdx >= 0) parentPathOf(cursor.getString(dataIdx).orEmpty())
                        else ""
                    )
                    val key = buildLrcLookupKey(folder, extractBaseFileName(displayName))
                    result[key] = ContentUris.withAppendedId(uri, fileId).toString()
                }
            }
        }
        return result
    }

    private fun buildLrcLookupKey(folderPath: String, baseName: String): String =
        "${folderPath.lowercase(Locale.ROOT)}/${baseName.lowercase(Locale.ROOT)}"

    private data class DiscoveredSafFile(
        val documentUri: String,
        val displayName: String,
        val mimeType: String,
        val sizeBytes: Long,
        val lastModifiedMs: Long,
        val folderPath: String,
        val folderName: String,
        val lyricsUri: String,
        val folderCoverUri: String,
    )

    suspend fun scanSafFolder(
        context: Context,
        treeUri: Uri,
        rootDisplayName: String,
        settings: LocalAudioSettings,
        existingTracksByUri: Map<String, LocalAudioTrack> = emptyMap(),
        onProgress: (LocalAudioScanProgress) -> Unit = {},
    ): List<LocalAudioTrack> = withContext(Dispatchers.IO) {
        val treeUriString = treeUri.toString()
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext emptyList()

        val discovered = ArrayList<DiscoveredSafFile>(128)
        val queue = ArrayDeque<Triple<String, String, Int>>() // (docId, relativeFolderPath, depth)
        queue.add(Triple(rootDocId, rootDisplayName, 0))

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

        var visitedFiles = 0
        while (queue.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val (parentDocId, currentPath, depth) = queue.removeFirst()
            if (depth > MAX_SAF_DEPTH) continue
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)

            val dirAudioFiles = ArrayList<DiscoveredSafFile>()
            val dirLrcByBase = HashMap<String, String>()
            var dirCoverUri = ""

            runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val docIdIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    if (docIdIdx < 0 || nameIdx < 0 || mimeIdx < 0) return@use

                    while (cursor.moveToNext()) {
                        val childDocId = cursor.getString(docIdIdx) ?: continue
                        val name = cursor.getString(nameIdx).orEmpty()
                        if (name.startsWith('.')) continue
                        val mime = cursor.getString(mimeIdx).orEmpty()
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (depth < MAX_SAF_DEPTH) {
                                queue.add(Triple(childDocId, "$currentPath/$name", depth + 1))
                            }
                            continue
                        }
                        visitedFiles += 1
                        val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId).toString()
                        when {
                            isSidecarLyricFile(name) -> {
                                dirLrcByBase[extractBaseFileName(name).lowercase(Locale.ROOT)] = childUri
                            }
                            dirCoverUri.isEmpty() && isFolderCoverImageFile(name) -> {
                                dirCoverUri = childUri
                            }
                            isSupportedLocalAudioFile(name, mime) -> {
                                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L
                                val modMs = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx).coerceAtLeast(0L) else 0L
                                dirAudioFiles += DiscoveredSafFile(
                                    documentUri = childUri,
                                    displayName = name,
                                    mimeType = mime,
                                    sizeBytes = size,
                                    lastModifiedMs = modMs,
                                    folderPath = normalizeFolderPath(currentPath),
                                    folderName = extractFolderDisplayName(currentPath, rootDisplayName),
                                    lyricsUri = "",
                                    folderCoverUri = "",
                                )
                            }
                        }
                    }
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Logger.w(TAG, "Failed to query SAF folder $currentPath: ${error.message}")
            }

            for (file in dirAudioFiles) {
                val baseKey = extractBaseFileName(file.displayName).lowercase(Locale.ROOT)
                discovered += file.copy(
                    lyricsUri = dirLrcByBase[baseKey].orEmpty(),
                    folderCoverUri = dirCoverUri,
                )
            }
            onProgress(LocalAudioScanProgress(visitedFiles, discovered.size, currentPath))
        }

        val semaphore = Semaphore(SAF_METADATA_CONCURRENCY)
        val processedCount = java.util.concurrent.atomic.AtomicInteger(0)
        val tracks = coroutineScope {
            discovered.map { file ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        currentCoroutineContext().ensureActive()
                        val modSec = file.lastModifiedMs / 1_000L
                        val cached = existingTracksByUri[file.documentUri]
                        val resolved = if (
                            cached != null &&
                            cached.sizeBytes == file.sizeBytes &&
                            cached.dateModifiedSec == modSec &&
                            cached.durationMs > 0L
                        ) {
                            cached.copy(
                                lyricsUri = file.lyricsUri,
                                folderCoverUri = file.folderCoverUri,
                                folderPath = file.folderPath,
                                folderName = file.folderName,
                            )
                        } else {
                            extractSafTrackMetadata(context, file, treeUriString)
                        }
                        val done = processedCount.incrementAndGet()
                        if (done % 16 == 0 || done == discovered.size) {
                            onProgress(LocalAudioScanProgress(done, discovered.size, file.folderName))
                        }
                        resolved
                    }
                }
            }.awaitAll()
        }

        tracks.filter { track ->
            shouldIncludeScannedTrack(
                durationMs = track.durationMs,
                minDurationSec = settings.minDurationSec,
                skipSystemSounds = false,
                relativePath = track.folderPath,
                filePath = "",
                sourceType = LocalAudioSourceType.SAF_FOLDER,
                excludedFolderPaths = emptySet(),
            )
        }
    }

    private fun extractSafTrackMetadata(
        context: Context,
        file: DiscoveredSafFile,
        treeUriString: String,
    ): LocalAudioTrack {
        val parsedName = parseLocalAudioFilename(file.displayName)
        var title = ""
        var artist = ""
        var album = ""
        var durationMs = 0L
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, Uri.parse(file.documentUri))
            title = normalizeLocalAudioTag(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE))
            artist = normalizeLocalAudioTag(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST))
                .ifBlank { normalizeLocalAudioTag(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)) }
            album = normalizeLocalAudioTag(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM))
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
        } catch (error: Exception) {
            Logger.w(TAG, "Metadata extraction skipped for ${file.displayName}: ${error.message}")
        } finally {
            runCatching { retriever.release() }
        }
        return LocalAudioTrack(
            id = buildSafLocalAudioId(file.documentUri),
            contentUri = file.documentUri,
            title = title.ifBlank { parsedName.title },
            artist = artist.ifBlank { parsedName.artist },
            album = album,
            durationMs = durationMs,
            coverUri = file.folderCoverUri,
            lyricsUri = file.lyricsUri,
            folderCoverUri = file.folderCoverUri,
            folderPath = file.folderPath,
            folderName = file.folderName,
            fileName = file.displayName,
            mimeType = file.mimeType,
            formatLabel = resolveLocalAudioFormatLabel(file.displayName, file.mimeType),
            sizeBytes = file.sizeBytes,
            dateModifiedSec = file.lastModifiedMs / 1_000L,
            sourceType = LocalAudioSourceType.SAF_FOLDER,
            sourceTreeUri = treeUriString,
            filePath = "",
        )
    }

    fun resolveSafTreeDisplayName(context: Context, treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        runCatching {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)?.trim()
                    if (!name.isNullOrEmpty()) return name
                }
            }
        }
        return docId.substringAfter(':', docId).substringAfterLast('/').ifBlank { "本地文件夹" }
    }
}
