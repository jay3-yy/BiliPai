// File: core/store/PlayHistoryStore.kt
package com.android.purebilibili.core.store

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 听视频/音乐播放记录：最近播放列表（含播放次数）+ 冷启动续播会话。 */
@Serializable
data class PlayHistoryEntry(
    val bvid: String,
    val cid: Long = 0L,
    val title: String = "",
    val cover: String = "",
    val owner: String = "",
    val durationSec: Long = 0L,
    val playCount: Int = 1,
    val lastPlayedAtMs: Long = 0L
)

@Serializable
data class PlayLastSession(
    val bvid: String,
    val cid: Long = 0L,
    val title: String = "",
    val cover: String = "",
    val owner: String = "",
    val positionMs: Long = 0L,
    val savedAtMs: Long = 0L
)

object PlayHistoryStore {
    private const val KEY_LAST_SESSION_PREFIX = "audio_last_session_v1_"

    private const val MAX_ENTRIES = 300

    private val json = Json { ignoreUnknownKeys = true }

    private fun currentAccountMid(): Long = TokenManager.midCache ?: 0L

    private fun lastSessionKey(accountMid: Long) =
        stringPreferencesKey("$KEY_LAST_SESSION_PREFIX$accountMid")

    fun recent(context: Context, limit: Int = 100): Flow<List<PlayHistoryEntry>> = kotlinx.coroutines.flow.flow {
        val dao = AudioLibraryDatabase.ready(context).library()
        val prefix = "${currentAccountMid()}:"
        emitAll(dao.recentForAccount(prefix, limit.coerceIn(0, MAX_ENTRIES)).map { rows -> rows.map { it.entry } })
    }

    fun lastSession(context: Context): Flow<PlayLastSession?> {
        val key = lastSessionKey(currentAccountMid())
        return context.runtimeStateDataStore.data
            .map { prefs -> prefs[key] }
            .distinctUntilChanged()
            .map(::decodeSession)
            .distinctUntilChanged()
    }

    suspend fun record(context: Context, entry: PlayHistoryEntry) {
        if (SettingsManager.isPrivacyModeEnabledSync(context)) return
        AudioLibraryDatabase.ready(context).library().record(entry, accountMid = currentAccountMid())
    }

    suspend fun saveLastSession(context: Context, session: PlayLastSession) {
        if (SettingsManager.isPrivacyModeEnabledSync(context)) return
        val key = lastSessionKey(currentAccountMid())
        context.runtimeStateDataStore.edit { prefs ->
            prefs[key] = json.encodeToString(session)
        }
    }

    private fun decodeSession(raw: String?): PlayLastSession? {
        if (raw.isNullOrBlank()) return null
        return runCatching { json.decodeFromString<PlayLastSession>(raw) }.getOrNull()
    }
}
