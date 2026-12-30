package com.android.purebilibili.feature.audio.local

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.android.purebilibili.core.store.AudioLibraryDatabase
import com.android.purebilibili.core.store.ready
import com.android.purebilibili.core.store.LocalAudioAutoMirror
import com.android.purebilibili.core.store.LocalAudioFolder
import com.android.purebilibili.core.store.LocalAudioFolderRecord
import com.android.purebilibili.core.store.LocalAudioPreferences
import com.android.purebilibili.core.store.LocalAudioSettings
import com.android.purebilibili.core.store.LocalAudioSourceType
import com.android.purebilibili.core.store.LocalAudioTrack
import com.android.purebilibili.core.store.LocalAudioTrackRecord
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "LocalAudioRepository"

internal object LocalAudioRepository {
    // 内存只读索引，加速 Coil 封面 Fetcher 与切歌时的 trackId -> LocalAudioTrack 查找
    private val memoryCache = ConcurrentHashMap<String, LocalAudioTrack>()

    fun observeTracks(context: Context): Flow<List<LocalAudioTrack>> = flow {
        val dao = AudioLibraryDatabase.ready(context).library()
        emitAll(
            dao.observeLocalTracks().map { rows ->
                val models = deduplicateLocalAudioTracks(rows.map { it.toModel() })
                refreshMemoryCache(models)
                models
            }
        )
    }

    fun observeFolders(context: Context): Flow<List<LocalAudioFolder>> = flow {
        val dao = AudioLibraryDatabase.ready(context).library()
        emitAll(dao.observeLocalFolders().map { rows -> rows.map { it.toModel() } })
    }

    suspend fun getAllTracks(context: Context): List<LocalAudioTrack> = withContext(Dispatchers.IO) {
        val rows = AudioLibraryDatabase.ready(context).library().getAllLocalTracks()
        val models = deduplicateLocalAudioTracks(rows.map { it.toModel() })
        refreshMemoryCache(models)
        models
    }

    suspend fun getTrackById(context: Context, trackId: String): LocalAudioTrack? {
        if (trackId.isBlank()) return null
        memoryCache[trackId]?.let { return it }
        return withContext(Dispatchers.IO) {
            AudioLibraryDatabase.ready(context).library().getLocalTrackById(trackId)?.toModel()?.also {
                memoryCache[it.id] = it
            }
        }
    }

    /**
     * 检查本地音频 URI 当前是否仍可读（文件未移动/删除且 SAF 权限仍有效）。
     */
    suspend fun isUriReadable(context: Context, uriString: String): Boolean = withContext(Dispatchers.IO) {
        if (uriString.isBlank()) return@withContext false
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme.equals("file", ignoreCase = true)) {
                val file = uri.path?.let { java.io.File(it) }
                file != null && file.isFile && file.canRead()
            } else {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }
        }.getOrDefault(false)
    }

    suspend fun scanMediaStore(
        context: Context,
        onProgress: (LocalAudioScanProgress) -> Unit = {},
    ): Int = withContext(Dispatchers.IO) {
        val settings = LocalAudioPreferences.current(context)
        val scanned = LocalAudioScanner.scanMediaStore(context, settings, onProgress)
        val dao = AudioLibraryDatabase.ready(context).library()
        dao.replaceLocalTracksForSource(
            sourceType = LocalAudioSourceType.MEDIA_STORE.name,
            rows = scanned.map(LocalAudioTrackRecord::fromModel),
        )
        LocalAudioPreferences.setMediaStoreEnabled(context, true)
        LocalAudioPreferences.updateLastScanAt(context, System.currentTimeMillis())
        syncAutoMirror(context)
        scanned.size
    }

    suspend fun addAndScanSafFolder(
        context: Context,
        treeUri: Uri,
        onProgress: (LocalAudioScanProgress) -> Unit = {},
    ): Pair<LocalAudioFolder, Int> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }.onFailure { error ->
            Logger.w(TAG, "Persistable URI permission note: ${error.message}")
        }
        val displayName = LocalAudioScanner.resolveSafTreeDisplayName(context, treeUri)
        val settings = LocalAudioPreferences.current(context)
        val dao = AudioLibraryDatabase.ready(context).library()
        val existingByUri = dao.getLocalTracksByTree(treeUri.toString())
            .map { it.toModel() }
            .associateBy { it.contentUri }
        val scanned = LocalAudioScanner.scanSafFolder(
            context = context,
            treeUri = treeUri,
            rootDisplayName = displayName,
            settings = settings,
            existingTracksByUri = existingByUri,
            onProgress = onProgress,
        )
        val now = System.currentTimeMillis()
        val folder = LocalAudioFolder(
            treeUri = treeUri.toString(),
            displayName = displayName,
            trackCount = scanned.size,
            lastScannedAtMs = now,
            sourceType = LocalAudioSourceType.SAF_FOLDER,
        )
        dao.replaceLocalTracksForTree(
            folder = LocalAudioFolderRecord.fromModel(folder),
            rows = scanned.map(LocalAudioTrackRecord::fromModel),
        )
        LocalAudioPreferences.setEnabled(context, true)
        LocalAudioPreferences.updateLastScanAt(context, now)
        syncAutoMirror(context)
        folder to scanned.size
    }

    suspend fun rescanAllSources(
        context: Context,
        onProgress: (LocalAudioScanProgress) -> Unit = {},
    ): Int = withContext(Dispatchers.IO) {
        val settings = LocalAudioPreferences.current(context)
        val dao = AudioLibraryDatabase.ready(context).library()
        var total = 0
        if (settings.mediaStoreEnabled && LocalAudioPermissionHelper.hasReadAudioPermission(context)) {
            val msTracks = LocalAudioScanner.scanMediaStore(context, settings, onProgress)
            dao.replaceLocalTracksForSource(
                sourceType = LocalAudioSourceType.MEDIA_STORE.name,
                rows = msTracks.map(LocalAudioTrackRecord::fromModel),
            )
            total += msTracks.size
        }
        val folders = dao.getAllLocalFolders().map { it.toModel() }
        for (folder in folders) {
            val uri = runCatching { Uri.parse(folder.treeUri) }.getOrNull() ?: continue
            try {
                val existingByUri = dao.getLocalTracksByTree(folder.treeUri)
                    .map { it.toModel() }
                    .associateBy { it.contentUri }
                val scanned = LocalAudioScanner.scanSafFolder(
                    context = context,
                    treeUri = uri,
                    rootDisplayName = folder.displayName,
                    settings = settings,
                    existingTracksByUri = existingByUri,
                    onProgress = onProgress,
                )
                val updatedFolder = folder.copy(
                    trackCount = scanned.size,
                    lastScannedAtMs = System.currentTimeMillis(),
                )
                dao.replaceLocalTracksForTree(
                    folder = LocalAudioFolderRecord.fromModel(updatedFolder),
                    rows = scanned.map(LocalAudioTrackRecord::fromModel),
                )
                total += scanned.size
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w(TAG, "Rescan SAF folder ${folder.displayName} failed: ${error.message}")
            }
        }
        LocalAudioPreferences.updateLastScanAt(context, System.currentTimeMillis())
        syncAutoMirror(context)
        total
    }

    suspend fun removeSafFolder(context: Context, treeUri: String) = withContext(Dispatchers.IO) {
        val dao = AudioLibraryDatabase.ready(context).library()
        dao.removeLocalFolderAndTracks(treeUri)
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(treeUri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        syncAutoMirror(context)
    }

    suspend fun clearAllLocalMusic(context: Context) = withContext(Dispatchers.IO) {
        val dao = AudioLibraryDatabase.ready(context).library()
        val folders = dao.getAllLocalFolders()
        dao.clearLocalTracks()
        dao.clearLocalFolders()
        memoryCache.clear()
        folders.forEach { folder ->
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(folder.treeUri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
        LocalAudioPreferences.setEnabled(context, false)
        LocalAudioPreferences.setMediaStoreEnabled(context, false)
        LocalAudioArtworkCache.clearCache(context)
        LocalAudioAutoMirror.clear(context)
    }

    private suspend fun syncAutoMirror(context: Context) {
        val all = getAllTracks(context)
        if (all.isEmpty()) {
            LocalAudioAutoMirror.clear(context)
        } else {
            LocalAudioAutoMirror.publish(context, all)
        }
    }

    private fun refreshMemoryCache(tracks: List<LocalAudioTrack>) {
        memoryCache.clear()
        tracks.forEach { memoryCache[it.id] = it }
    }
}
