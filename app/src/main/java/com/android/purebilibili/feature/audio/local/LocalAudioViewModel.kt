package com.android.purebilibili.feature.audio.local

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.R
import com.android.purebilibili.core.store.LocalAudioFolder
import com.android.purebilibili.core.store.LocalAudioPreferences
import com.android.purebilibili.core.store.LocalAudioSettings
import com.android.purebilibili.core.store.LocalAudioTrack
import com.android.purebilibili.core.store.LocalPlaylist
import com.android.purebilibili.core.store.LocalPlaylistItem
import com.android.purebilibili.core.store.LocalPlaylistStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

@Immutable
internal data class LocalAudioUiState(
    val tracks: List<LocalAudioTrack> = emptyList(),
    val folders: List<LocalAudioFolder> = emptyList(),
    val localPlaylists: List<LocalPlaylist> = emptyList(),
    val settings: LocalAudioSettings = LocalAudioSettings(),
    val browseTab: LocalAudioBrowseTab = LocalAudioBrowseTab.ALL_SONGS,
    val isScanning: Boolean = false,
    val scanProgress: LocalAudioScanProgress = LocalAudioScanProgress(),
    val permissionDenied: Boolean = false,
)

internal class LocalAudioViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext: Context = application.applicationContext
    private val _uiState = MutableStateFlow(LocalAudioUiState())
    val uiState = _uiState.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private var scanJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                LocalAudioRepository.observeTracks(appContext),
                LocalAudioRepository.observeFolders(appContext),
                LocalPlaylistStore.playlists(appContext),
                LocalAudioPreferences.observe(appContext),
            ) { tracks, folders, playlists, settings ->
                LocalLibrarySnapshot(tracks, folders, playlists, settings)
            }.collect { snapshot ->
                _uiState.update { current ->
                    current.copy(
                        tracks = snapshot.tracks,
                        folders = snapshot.folders,
                        localPlaylists = snapshot.playlists,
                        settings = snapshot.settings,
                    )
                }
            }
        }
    }

    private data class LocalLibrarySnapshot(
        val tracks: List<LocalAudioTrack>,
        val folders: List<LocalAudioFolder>,
        val playlists: List<LocalPlaylist>,
        val settings: LocalAudioSettings,
    )

    fun selectBrowseTab(tab: LocalAudioBrowseTab) {
        _uiState.update { it.copy(browseTab = tab) }
    }

    fun onPermissionDenied() {
        _uiState.update { it.copy(permissionDenied = true) }
    }

    fun clearPermissionDenied() {
        _uiState.update { it.copy(permissionDenied = false) }
    }

    fun scanMediaStore() {
        if (scanJob?.isActive == true) return
        _uiState.update {
            it.copy(
                permissionDenied = false,
                isScanning = true,
                scanProgress = LocalAudioScanProgress(),
            )
        }
        scanJob = viewModelScope.launch {
            try {
                val count = LocalAudioRepository.scanMediaStore(appContext) { progress ->
                    _uiState.update { it.copy(scanProgress = progress) }
                }
                _messages.trySend(appContext.getString(R.string.local_audio_scan_done_fmt, count))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _messages.trySend(error.message ?: appContext.getString(R.string.local_audio_empty_after_scan))
            } finally {
                _uiState.update { it.copy(isScanning = false) }
            }
        }
    }

    fun addSafFolder(treeUri: Uri) {
        if (scanJob?.isActive == true) return
        _uiState.update {
            it.copy(
                permissionDenied = false,
                isScanning = true,
                scanProgress = LocalAudioScanProgress(),
            )
        }
        scanJob = viewModelScope.launch {
            try {
                val (folder, count) = LocalAudioRepository.addAndScanSafFolder(appContext, treeUri) { progress ->
                    _uiState.update { it.copy(scanProgress = progress) }
                }
                val msg = if (count > 0) {
                    appContext.getString(R.string.local_audio_folder_added_fmt, folder.displayName, count)
                } else {
                    appContext.getString(R.string.local_audio_folder_empty_fmt, folder.displayName)
                }
                _messages.trySend(msg)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _messages.trySend(error.message ?: appContext.getString(R.string.local_audio_empty_after_scan))
            } finally {
                _uiState.update { it.copy(isScanning = false) }
            }
        }
    }

    fun rescanAll() {
        if (scanJob?.isActive == true) return
        _uiState.update {
            it.copy(
                isScanning = true,
                scanProgress = LocalAudioScanProgress(),
            )
        }
        scanJob = viewModelScope.launch {
            try {
                val count = LocalAudioRepository.rescanAllSources(appContext) { progress ->
                    _uiState.update { it.copy(scanProgress = progress) }
                }
                _messages.trySend(appContext.getString(R.string.local_audio_scan_done_fmt, count))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _messages.trySend(error.message ?: appContext.getString(R.string.local_audio_empty_after_scan))
            } finally {
                _uiState.update { it.copy(isScanning = false) }
            }
        }
    }

    fun cancelScan() {
        scanJob?.cancel()
        scanJob = null
        _uiState.update { it.copy(isScanning = false) }
    }

    fun removeSafFolder(treeUri: String) {
        viewModelScope.launch {
            LocalAudioRepository.removeSafFolder(appContext, treeUri)
            _messages.trySend(appContext.getString(R.string.local_audio_folder_removed))
        }
    }

    fun setMinDurationSec(seconds: Int) {
        viewModelScope.launch {
            LocalAudioPreferences.setMinDurationSec(appContext, seconds)
        }
    }

    fun setSkipSystemSounds(skip: Boolean) {
        viewModelScope.launch {
            LocalAudioPreferences.setSkipSystemSounds(appContext, skip)
        }
    }

    fun clearAllLocalMusic() {
        scanJob?.cancel()
        scanJob = null
        viewModelScope.launch {
            LocalAudioRepository.clearAllLocalMusic(appContext)
            _uiState.update { it.copy(isScanning = false, permissionDenied = false) }
            _messages.trySend(appContext.getString(R.string.local_audio_cleared))
        }
    }

    fun removeTrackFromLibrary(track: LocalAudioTrack) {
        viewModelScope.launch {
            try {
                LocalAudioRepository.removeTrackFromLibrary(
                    context = appContext,
                    track = track,
                    rememberHidden = true,
                )
                _messages.trySend(appContext.getString(R.string.w20_local_removed_fmt, track.title))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _messages.trySend(error.message ?: appContext.getString(R.string.w20_local_remove_fail))
            }
        }
    }

    fun restoreHiddenTracks() {
        viewModelScope.launch {
            LocalAudioPreferences.clearHiddenTrackIds(appContext)
            rescanAll()
        }
    }

    suspend fun requestDeleteLocalTrackFile(track: LocalAudioTrack): LocalAudioFileDeleteResult {
        val result = LocalAudioRepository.deleteLocalTrackFile(appContext, track)
        when (result) {
            is LocalAudioFileDeleteResult.Deleted ->
                _messages.trySend(appContext.getString(R.string.w20_local_deleted_fmt, track.title))
            is LocalAudioFileDeleteResult.NeedsSafWritePermission ->
                _messages.trySend(appContext.getString(R.string.w20_local_saf_ro_hint))
            is LocalAudioFileDeleteResult.Failed ->
                _messages.trySend(result.reason)
            is LocalAudioFileDeleteResult.NeedsSystemConfirmation -> Unit
        }
        return result
    }

    fun completeConfirmedFileDelete(track: LocalAudioTrack) {
        viewModelScope.launch {
            try {
                LocalAudioRepository.removeTrackFromLibrary(
                    context = appContext,
                    track = track,
                    rememberHidden = false,
                )
                _messages.trySend(appContext.getString(R.string.w20_local_deleted_fmt, track.title))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _messages.trySend(error.message ?: appContext.getString(R.string.w20_local_cleanup_fail))
            }
        }
    }

    fun createMixedPlaylist(name: String, initialItems: List<LocalPlaylistItem> = emptyList()) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val playlist = LocalPlaylist(
                id = UUID.randomUUID().toString(),
                name = trimmed,
                coverUrl = initialItems.firstOrNull { it.cover.isNotBlank() }?.cover.orEmpty(),
                source = "mixed",
                createdAtMs = System.currentTimeMillis(),
                items = initialItems.distinctBy { it.bvid },
            )
            LocalPlaylistStore.savePlaylist(appContext, playlist)
            _messages.trySend(appContext.getString(R.string.local_audio_playlist_created_fmt, trimmed))
        }
    }

    fun deleteMixedPlaylist(playlistId: String) {
        viewModelScope.launch {
            LocalPlaylistStore.deletePlaylist(appContext, playlistId)
            _messages.trySend(appContext.getString(R.string.local_audio_playlist_deleted))
        }
    }

    fun addItemsToMixedPlaylist(playlist: LocalPlaylist, items: List<LocalPlaylistItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            LocalPlaylistStore.addToPlaylist(appContext, playlist.id, items)
            _messages.trySend(appContext.getString(R.string.local_audio_added_to_playlist_fmt, playlist.name))
        }
    }

    fun removeItemFromMixedPlaylist(playlistId: String, bvid: String) {
        viewModelScope.launch {
            LocalPlaylistStore.removeFromPlaylist(appContext, playlistId, bvid)
        }
    }
}
