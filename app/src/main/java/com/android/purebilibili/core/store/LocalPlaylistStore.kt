// File: core/store/LocalPlaylistStore.kt
package com.android.purebilibili.core.store

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map

object LocalPlaylistStore {
    fun playlists(context: Context): Flow<List<LocalPlaylist>> = kotlinx.coroutines.flow.flow {
        val dao = AudioLibraryDatabase.ready(context).library()
        emitAll(dao.playlists().map { rows -> rows.map { it.toPlaylist() } })
    }

    suspend fun savePlaylist(context: Context, playlist: LocalPlaylist) {
        AudioLibraryDatabase.ready(context).library().savePlaylist(playlist)
    }

    suspend fun deletePlaylist(context: Context, playlistId: String) {
        AudioLibraryDatabase.ready(context).library().deletePlaylist(playlistId)
    }

    suspend fun addToPlaylist(context: Context, playlistId: String, items: List<LocalPlaylistItem>) {
        AudioLibraryDatabase.ready(context).library().addTracks(playlistId, items)
    }

    suspend fun removeFromPlaylist(context: Context, playlistId: String, bvid: String) {
        AudioLibraryDatabase.ready(context).library().removeTrack(playlistId, bvid)
    }

    suspend fun renamePlaylist(context: Context, playlistId: String, newName: String) {
        val normalized = newName.trim()
        if (normalized.isEmpty()) return
        AudioLibraryDatabase.ready(context).library().renamePlaylist(playlistId, normalized)
    }
}
