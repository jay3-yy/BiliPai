package com.android.purebilibili.core.store

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

private val legacyAudioLibraryJson = Json { ignoreUnknownKeys = true }

private inline fun <reified T> decodeLegacyAudioLibraryList(raw: String?): List<T> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        legacyAudioLibraryJson.decodeFromString<List<T>>(raw)
    } catch (failure: IllegalArgumentException) {
        com.android.purebilibili.core.util.Logger.w("AudioLibrary", "旧媒体列表无法解析，保留原始偏好数据", failure)
        emptyList()
    }
}

/** Marker and imported rows commit together; interruption never imports a partial library. */
internal suspend fun AudioLibraryDatabase.Companion.ready(context: Context): AudioLibraryDatabase {
    val db = get(context)
    val dao = db.library()
    if (dao.migrated("preferences_v1")) return db
    val prefs = context.settingsDataStore.data.first()
    val playlists = decodeLegacyAudioLibraryList<LocalPlaylist>(prefs[stringPreferencesKey("local_playlists_v1")])
    val history = decodeLegacyAudioLibraryList<PlayHistoryEntry>(prefs[stringPreferencesKey("audio_play_history_v1")])
    importLegacy(db, playlists, history)
    // Keep the old keys intact for recovery; Room is the source for all later operations.
    return db
}
