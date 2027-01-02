package com.android.purebilibili.feature.audio.local

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "LocalAudioRepository"

internal sealed class LocalAudioFileDeleteResult {
    data object Deleted : LocalAudioFileDeleteResult()
    data class NeedsSystemConfirmation(val intentSender: IntentSender) : LocalAudioFileDeleteResult()
    data object NeedsSafWritePermission : LocalAudioFileDeleteResult()
    data class Failed(val reason: String) : LocalAudioFileDeleteResult()
}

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
            .filterNot { it.id in settings.hiddenTrackIds }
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
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.onFailure {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }.onFailure { error ->
                Logger.w(TAG, "Persistable URI permission note: ${error.message}")
            }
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
        ).filterNot { it.id in settings.hiddenTrackIds }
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
                .filterNot { it.id in settings.hiddenTrackIds }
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
                ).filterNot { it.id in settings.hiddenTrackIds }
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

    suspend fun removeTrackFromLibrary(
        context: Context,
        track: LocalAudioTrack,
        rememberHidden: Boolean = true,
        cleanupMixedPlaylists: Boolean = !rememberHidden,
    ) = withContext(Dispatchers.IO) {
        val dao = AudioLibraryDatabase.ready(context).library()
        dao.deleteLocalTrackById(track.id)
        memoryCache.remove(track.id)
        if (rememberHidden) {
            LocalAudioPreferences.hideTrackId(context, track.id)
        }
        if (cleanupMixedPlaylists) {
            val playlists = try {
                com.android.purebilibili.core.store.LocalPlaylistStore.playlists(context).first()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
            for (playlist in playlists) {
                if (playlist.items.any { it.bvid == track.id }) {
                    com.android.purebilibili.core.store.LocalPlaylistStore.removeFromPlaylist(
                        context = context,
                        playlistId = playlist.id,
                        bvid = track.id,
                    )
                }
            }
        }
        if (!rememberHidden) {
            // 物理文件已被删除：若正是当前播放曲目，在主线程安全暂停并从队列移除，避免对已删文件继续报错。
            withContext(Dispatchers.Main.immediate) {
                val manager = com.android.purebilibili.feature.video.player.MiniPlayerManager.getInstance(context)
                val isCurrentlyPlayingTarget = manager.currentBvid == track.id
                com.android.purebilibili.feature.video.player.PlaylistManager.removeAllItemsByBvidAndAdvance(track.id)
                if (isCurrentlyPlayingTarget) {
                    manager.pausePlayback()
                }
            }
        } else {
            com.android.purebilibili.feature.video.player.PlaylistManager.removeQueuedItemsByBvid(track.id)
        }
        syncAutoMirror(context)
    }

    suspend fun deleteLocalTrackFile(
        context: Context,
        track: LocalAudioTrack,
    ): LocalAudioFileDeleteResult = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(track.contentUri) }.getOrNull()
            ?: return@withContext LocalAudioFileDeleteResult.Failed("本地文件地址无效")
        when (track.sourceType) {
            LocalAudioSourceType.MEDIA_STORE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val intentSender = runCatching {
                        MediaStore.createDeleteRequest(context.contentResolver, listOf(uri)).intentSender
                    }.getOrElse { error ->
                        Logger.w(TAG, "createDeleteRequest failed for ${track.id}: ${error.message}")
                        return@withContext LocalAudioFileDeleteResult.Failed("无法拉起系统删除确认，请改用“从本地库移除”")
                    }
                    LocalAudioFileDeleteResult.NeedsSystemConfirmation(intentSender)
                } else {
                    try {
                        val deletedRows = context.contentResolver.delete(uri, null, null)
                        if (deletedRows > 0) {
                            removeTrackFromLibrary(context, track, rememberHidden = false)
                            LocalAudioFileDeleteResult.Deleted
                        } else {
                            LocalAudioFileDeleteResult.Failed("未找到对应本地文件或无删除权限")
                        }
                    } catch (recoverable: RecoverableSecurityException) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            LocalAudioFileDeleteResult.NeedsSystemConfirmation(
                                recoverable.userAction.actionIntent.intentSender
                            )
                        } else {
                            LocalAudioFileDeleteResult.Failed("没有删除本地文件的权限")
                        }
                    } catch (security: SecurityException) {
                        Logger.w(TAG, "MediaStore delete denied for ${track.id}: ${security.message}")
                        LocalAudioFileDeleteResult.Failed("没有删除本地文件的权限，请改用“从本地库移除”")
                    } catch (error: Exception) {
                        Logger.w(TAG, "MediaStore delete failed for ${track.id}: ${error.message}")
                        LocalAudioFileDeleteResult.Failed(error.message ?: "删除本地文件失败")
                    }
                }
            }

            LocalAudioSourceType.SAF_FOLDER -> {
                try {
                    val deleted = DocumentsContract.deleteDocument(context.contentResolver, uri)
                    if (deleted) {
                        removeTrackFromLibrary(context, track, rememberHidden = false)
                        LocalAudioFileDeleteResult.Deleted
                    } else {
                        LocalAudioFileDeleteResult.Failed("文件提供方不支持删除该文件")
                    }
                } catch (security: SecurityException) {
                    Logger.w(TAG, "SAF delete denied (read-only grant) for ${track.id}: ${security.message}")
                    LocalAudioFileDeleteResult.NeedsSafWritePermission
                } catch (error: Exception) {
                    Logger.w(TAG, "SAF delete failed for ${track.id}: ${error.message}")
                    LocalAudioFileDeleteResult.Failed(error.message ?: "删除本地文件失败")
                }
            }
        }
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
        LocalAudioPreferences.clearHiddenTrackIds(context)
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
