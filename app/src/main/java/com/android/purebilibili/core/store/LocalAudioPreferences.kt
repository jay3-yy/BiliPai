package com.android.purebilibili.core.store

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.android.purebilibili.feature.video.player.PlaylistItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Immutable
data class LocalAudioSettings(
    val enabled: Boolean = false,
    val mediaStoreEnabled: Boolean = false,
    val minDurationSec: Int = 15,
    val skipSystemSounds: Boolean = true,
    val excludedFolderPaths: Set<String> = emptySet(),
    val hiddenTrackIds: Set<String> = emptySet(),
    val lastScanAtMs: Long = 0L,
)

object LocalAudioPreferences {
    private val KEY_ENABLED = booleanPreferencesKey("local_audio_enabled")
    private val KEY_MEDIA_STORE_ENABLED = booleanPreferencesKey("local_audio_media_store_enabled")
    private val KEY_MIN_DURATION_SEC = intPreferencesKey("local_audio_min_duration_sec")
    private val KEY_SKIP_SYSTEM_SOUNDS = booleanPreferencesKey("local_audio_skip_system_sounds")
    private val KEY_EXCLUDED_FOLDERS = stringSetPreferencesKey("local_audio_excluded_folders")
    private val KEY_HIDDEN_TRACK_IDS = stringSetPreferencesKey("local_audio_hidden_track_ids")
    private val KEY_LAST_SCAN_AT_MS = longPreferencesKey("local_audio_last_scan_at_ms")

    fun observe(context: Context): Flow<LocalAudioSettings> =
        context.settingsDataStore.data.map { prefs ->
            LocalAudioSettings(
                enabled = prefs[KEY_ENABLED] ?: false,
                mediaStoreEnabled = prefs[KEY_MEDIA_STORE_ENABLED] ?: false,
                minDurationSec = (prefs[KEY_MIN_DURATION_SEC] ?: 15).coerceIn(0, 300),
                skipSystemSounds = prefs[KEY_SKIP_SYSTEM_SOUNDS] ?: true,
                excludedFolderPaths = prefs[KEY_EXCLUDED_FOLDERS].orEmpty(),
                hiddenTrackIds = prefs[KEY_HIDDEN_TRACK_IDS].orEmpty(),
                lastScanAtMs = prefs[KEY_LAST_SCAN_AT_MS] ?: 0L,
            )
        }.distinctUntilChanged()

    suspend fun current(context: Context): LocalAudioSettings = observe(context).first()

    suspend fun setEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_ENABLED] = enabled }
    }

    suspend fun setMediaStoreEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit {
            it[KEY_MEDIA_STORE_ENABLED] = enabled
            if (enabled) it[KEY_ENABLED] = true
        }
    }

    suspend fun setMinDurationSec(context: Context, seconds: Int) {
        context.settingsDataStore.edit { it[KEY_MIN_DURATION_SEC] = seconds.coerceIn(0, 300) }
    }

    suspend fun setSkipSystemSounds(context: Context, skip: Boolean) {
        context.settingsDataStore.edit { it[KEY_SKIP_SYSTEM_SOUNDS] = skip }
    }

    suspend fun setExcludedFolderPaths(context: Context, paths: Set<String>) {
        context.settingsDataStore.edit { it[KEY_EXCLUDED_FOLDERS] = paths }
    }

    suspend fun hideTrackId(context: Context, trackId: String) {
        if (trackId.isBlank()) return
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_HIDDEN_TRACK_IDS] = prefs[KEY_HIDDEN_TRACK_IDS].orEmpty() + trackId
        }
    }

    suspend fun clearHiddenTrackIds(context: Context) {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(KEY_HIDDEN_TRACK_IDS)
        }
    }

    suspend fun updateLastScanAt(context: Context, timestampMs: Long) {
        context.settingsDataStore.edit { it[KEY_LAST_SCAN_AT_MS] = timestampMs }
    }
}

/**
 * 面向独立 `:playback` 进程（Android Auto / 后台媒体库）的轻量只读镜像。
 * 避免 `:playback` 进程跨进程争抢主进程 Room 数据库锁。
 */
internal object LocalAudioAutoMirror {
    private const val STORE_NAME = "local_audio_mirror"
    private const val MAX_AUTO_ITEMS = 200
    private val KEY_ITEMS = stringPreferencesKey("auto_items_json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    suspend fun publish(context: Context, tracks: List<LocalAudioTrack>) {
        val entries = tracks.take(MAX_AUTO_ITEMS).map { track ->
            PlaylistItem(
                bvid = track.id,
                cid = 0L,
                title = track.title,
                cover = track.displayCoverModel,
                owner = track.artist,
                duration = (track.durationMs / 1_000L).coerceAtLeast(0L),
                localAudioUri = track.contentUri,
                localAlbum = track.album,
                localLyricsUri = track.lyricsUri.takeIf { it.isNotBlank() },
                localFilePath = track.filePath,
            )
        }
        val encoded = json.encodeToString(ListSerializer(PlaylistItem.serializer()), entries)
        MultiProcessPreferences.get(context, STORE_NAME).edit { prefs ->
            prefs[KEY_ITEMS] = encoded
        }
    }

    suspend fun read(context: Context): List<PlaylistItem> {
        val raw = MultiProcessPreferences.get(context, STORE_NAME).data.first()[KEY_ITEMS]
            ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(PlaylistItem.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    suspend fun clear(context: Context) {
        MultiProcessPreferences.get(context, STORE_NAME).edit { prefs ->
            prefs.remove(KEY_ITEMS)
        }
    }
}
