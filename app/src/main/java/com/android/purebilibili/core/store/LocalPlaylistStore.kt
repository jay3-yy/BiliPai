// File: core/store/LocalPlaylistStore.kt
package com.android.purebilibili.core.store

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

/**
 * 本地歌单：外部歌单导入、用户自建或本地音频与 B 站视频混排的持久化歌曲集合。
 * B 站曲目以 bvid 为锚点，本地曲目以 local_audio_* 为锚点并保留 localAudioUri。
 */
@Immutable
@Serializable
data class LocalPlaylistItem(
    val bvid: String,
    val title: String = "",
    val cover: String = "",
    val owner: String = "",
    val durationSec: Long = 0L,
    val localAudioUri: String = "",
    val localAlbum: String = "",
) {
    val isLocalAudio: Boolean
        get() = localAudioUri.isNotBlank() || bvid.isLocalAudioId()
}

@Immutable
@Serializable
data class LocalPlaylist(
    val id: String,
    val name: String,
    val coverUrl: String = "",
    val source: String = "local",
    val createdAtMs: Long = 0L,
    val items: List<LocalPlaylistItem> = emptyList()
)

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
