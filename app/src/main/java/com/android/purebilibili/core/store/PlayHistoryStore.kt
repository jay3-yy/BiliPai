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

/** 听歌页分区（本地 / 播放列表）各自独立保存的「上次在听」记录。 */
@Serializable
data class ListenSectionLastPlayed(
    val section: String,
    val itemId: String,
    val cid: Long = 0L,
    val title: String = "",
    val subtitle: String = "",
    val coverUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playlistMediaId: Long = 0L,
    val mixedPlaylistId: String = "",
    val savedAtMs: Long = 0L,
)

internal const val LISTEN_SECTION_KEY_LOCAL = "LOCAL"
internal const val LISTEN_SECTION_KEY_PLAYLISTS = "PLAYLISTS"

internal fun resolveListenSectionLastPlayedProgressUpdate(
    existing: ListenSectionLastPlayed?,
    playingItemId: String,
    playingCid: Long,
    positionMs: Long,
    durationMs: Long,
    savedAtMs: Long,
): ListenSectionLastPlayed? {
    val current = existing ?: return null
    val normalizedId = playingItemId.trim()
    if (normalizedId.isEmpty() || current.itemId != normalizedId) return null
    if (current.cid > 0L && playingCid > 0L && current.cid != playingCid) return null
    val safePosition = positionMs.coerceAtLeast(0L)
    val safeDuration = durationMs.coerceAtLeast(current.durationMs)
    return current.copy(
        positionMs = safePosition,
        durationMs = safeDuration,
        savedAtMs = savedAtMs,
    )
}

internal fun shouldShowListenSectionLastPlayedCard(
    record: ListenSectionLastPlayed?,
    nowPlayingBvid: String?,
): Boolean {
    if (record == null) return false
    if (record.itemId.isBlank() && record.playlistMediaId <= 0L) return false
    if (!nowPlayingBvid.isNullOrBlank() && record.itemId.isNotBlank() && record.itemId == nowPlayingBvid) {
        return false
    }
    return true
}

internal fun formatListenSectionLastPlayedSubtitle(
    record: ListenSectionLastPlayed,
    progressLabelPrefix: String = "上次听到",
): String {
    val progressText = if (record.positionMs > 0L) {
        val pos = formatListenDurationMs(record.positionMs)
        if (record.durationMs > 0L) "$progressLabelPrefix $pos / ${formatListenDurationMs(record.durationMs)}"
        else "$progressLabelPrefix $pos"
    } else {
        ""
    }
    return listOf(record.subtitle.trim(), progressText)
        .filter { it.isNotEmpty() }
        .joinToString(" · ")
}

private fun formatListenDurationMs(ms: Long): String {
    val totalSec = (ms / 1_000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}

object PlayHistoryStore {
    private const val KEY_LAST_SESSION_PREFIX = "audio_last_session_v1_"
    private const val KEY_SECTION_LAST_PLAYED_PREFIX = "audio_section_last_played_v1_"

    private const val MAX_ENTRIES = 300

    private val json = Json { ignoreUnknownKeys = true }

    private fun currentAccountMid(): Long = TokenManager.midCache ?: 0L

    private fun lastSessionKey(accountMid: Long) =
        stringPreferencesKey("$KEY_LAST_SESSION_PREFIX$accountMid")

    internal fun sectionLastPlayedKeyName(section: String, accountMid: Long): String =
        if (section == LISTEN_SECTION_KEY_LOCAL) {
            "${KEY_SECTION_LAST_PLAYED_PREFIX}${LISTEN_SECTION_KEY_LOCAL}"
        } else {
            "${KEY_SECTION_LAST_PLAYED_PREFIX}${section}_$accountMid"
        }

    private fun sectionLastPlayedKey(section: String, accountMid: Long) =
        stringPreferencesKey(sectionLastPlayedKeyName(section, accountMid))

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

    fun sectionLastPlayed(
        context: Context,
        section: String,
        accountMid: Long = currentAccountMid(),
    ): Flow<ListenSectionLastPlayed?> {
        val key = sectionLastPlayedKey(section, accountMid)
        return context.runtimeStateDataStore.data
            .map { prefs -> prefs[key] }
            .distinctUntilChanged()
            .map(::decodeSectionLastPlayed)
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

    suspend fun saveSectionLastPlayed(
        context: Context,
        record: ListenSectionLastPlayed,
        accountMid: Long = currentAccountMid(),
    ) {
        if (SettingsManager.isPrivacyModeEnabledSync(context)) return
        val key = sectionLastPlayedKey(record.section, accountMid)
        context.runtimeStateDataStore.edit { prefs ->
            prefs[key] = json.encodeToString(record)
        }
    }

    suspend fun updateSectionLastPlayedProgress(
        context: Context,
        itemId: String,
        cid: Long,
        positionMs: Long,
        durationMs: Long,
        accountMid: Long = currentAccountMid(),
    ) {
        if (itemId.isBlank() || SettingsManager.isPrivacyModeEnabledSync(context)) return
        val now = System.currentTimeMillis()
        val localKey = sectionLastPlayedKey(LISTEN_SECTION_KEY_LOCAL, accountMid)
        val playlistKey = sectionLastPlayedKey(LISTEN_SECTION_KEY_PLAYLISTS, accountMid)
        context.runtimeStateDataStore.edit { prefs ->
            resolveListenSectionLastPlayedProgressUpdate(
                existing = decodeSectionLastPlayed(prefs[localKey]),
                playingItemId = itemId,
                playingCid = cid,
                positionMs = positionMs,
                durationMs = durationMs,
                savedAtMs = now,
            )?.let { updated ->
                prefs[localKey] = json.encodeToString(updated)
            }
            resolveListenSectionLastPlayedProgressUpdate(
                existing = decodeSectionLastPlayed(prefs[playlistKey]),
                playingItemId = itemId,
                playingCid = cid,
                positionMs = positionMs,
                durationMs = durationMs,
                savedAtMs = now,
            )?.let { updated ->
                prefs[playlistKey] = json.encodeToString(updated)
            }
        }
    }

    private fun decodeSession(raw: String?): PlayLastSession? {
        if (raw.isNullOrBlank()) return null
        return runCatching { json.decodeFromString<PlayLastSession>(raw) }.getOrNull()
    }

    private fun decodeSectionLastPlayed(raw: String?): ListenSectionLastPlayed? {
        if (raw.isNullOrBlank()) return null
        return runCatching { json.decodeFromString<ListenSectionLastPlayed>(raw) }.getOrNull()
    }
}
