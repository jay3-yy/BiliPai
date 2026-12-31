package com.android.purebilibili.core.store

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.feature.video.player.PlaylistItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 听视频黑名单条目。
 *
 * B 站 BV 号为 Base58 大小写敏感编码，因此这里只做 trim，绝不做大小写折叠。
 */
@Immutable
@Serializable
data class ListenVideoBlacklistEntry(
    val bvid: String,
    val title: String = "",
    val coverUrl: String = "",
    val owner: String = "",
    val addedAtMs: Long = 0L,
)

internal fun normalizeListenBlacklistBvid(bvid: String): String = bvid.trim()

internal fun normalizeListenBlacklistEntries(
    entries: List<ListenVideoBlacklistEntry>,
): List<ListenVideoBlacklistEntry> {
    if (entries.isEmpty()) return emptyList()
    val byBvid = linkedMapOf<String, ListenVideoBlacklistEntry>()
    entries.forEach { raw ->
        val bvid = normalizeListenBlacklistBvid(raw.bvid)
        if (bvid.isEmpty()) return@forEach
        val candidate = raw.copy(
            bvid = bvid,
            title = raw.title.trim(),
            coverUrl = raw.coverUrl.trim(),
            owner = raw.owner.trim(),
        )
        val existing = byBvid[bvid]
        if (existing == null || candidate.addedAtMs >= existing.addedAtMs) {
            byBvid[bvid] = candidate.copy(
                title = candidate.title.ifBlank { existing?.title.orEmpty() },
                coverUrl = candidate.coverUrl.ifBlank { existing?.coverUrl.orEmpty() },
                owner = candidate.owner.ifBlank { existing?.owner.orEmpty() },
            )
        }
    }
    return byBvid.values.sortedByDescending { it.addedAtMs }
}

internal fun addListenBlacklistEntry(
    current: List<ListenVideoBlacklistEntry>,
    entry: ListenVideoBlacklistEntry,
): List<ListenVideoBlacklistEntry> {
    val normalizedBvid = normalizeListenBlacklistBvid(entry.bvid)
    if (normalizedBvid.isEmpty()) return normalizeListenBlacklistEntries(current)
    return normalizeListenBlacklistEntries(
        current + entry.copy(bvid = normalizedBvid),
    )
}

internal fun removeListenBlacklistEntry(
    current: List<ListenVideoBlacklistEntry>,
    bvid: String,
): List<ListenVideoBlacklistEntry> {
    val target = normalizeListenBlacklistBvid(bvid)
    if (target.isEmpty()) return current
    return current.filterNot { normalizeListenBlacklistBvid(it.bvid) == target }
}

internal fun filterBlacklistedPlaylistItems(
    items: List<PlaylistItem>,
    blockedBvids: Set<String>,
    preserveBvid: String? = null,
): List<PlaylistItem> {
    if (blockedBvids.isEmpty() || items.isEmpty()) return items
    val preserved = preserveBvid?.let(::normalizeListenBlacklistBvid)?.takeIf(String::isNotEmpty)
    return items.filterNot { item ->
        val normalized = normalizeListenBlacklistBvid(item.bvid)
        normalized.isNotEmpty() && normalized != preserved && normalized in blockedBvids
    }
}

object ListenVideoBlacklistStore {
    private val blacklistKey = stringPreferencesKey("listen_video_blacklist_v1")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val loadMutex = Mutex()
    private val writeMutex = Mutex()
    @Volatile
    private var loaded = false

    private val _entriesFlow = MutableStateFlow<List<ListenVideoBlacklistEntry>>(emptyList())
    val entriesFlow: StateFlow<List<ListenVideoBlacklistEntry>> = _entriesFlow.asStateFlow()

    private val _blockedBvidsFlow = MutableStateFlow<Set<String>>(emptySet())
    val blockedBvidsFlow: StateFlow<Set<String>> = _blockedBvidsFlow.asStateFlow()

    fun currentBlockedBvids(): Set<String> = _blockedBvidsFlow.value

    fun isBlocked(bvid: String): Boolean {
        val normalized = normalizeListenBlacklistBvid(bvid)
        return normalized.isNotEmpty() && normalized in _blockedBvidsFlow.value
    }

    suspend fun ensureLoaded(context: Context) {
        if (loaded) return
        loadMutex.withLock {
            if (loaded) return
            val raw = context.applicationContext.runtimeStateDataStore.data.first()[blacklistKey]
            val entries = decode(raw)
            publish(entries)
            loaded = true
        }
    }

    suspend fun add(context: Context, entry: ListenVideoBlacklistEntry): Boolean {
        val normalizedBvid = normalizeListenBlacklistBvid(entry.bvid)
        if (normalizedBvid.isEmpty()) return false
        ensureLoaded(context)
        return writeMutex.withLock {
            val current = _entriesFlow.value
            if (current.any { it.bvid == normalizedBvid }) return@withLock false
            val normalizedEntry = entry.copy(
                bvid = normalizedBvid,
                addedAtMs = if (entry.addedAtMs > 0L) entry.addedAtMs else System.currentTimeMillis(),
            )
            val next = addListenBlacklistEntry(current, normalizedEntry)
            if (next == current) return@withLock false
            persist(context, next)
            publish(next)
            true
        }
    }

    suspend fun remove(context: Context, bvid: String): Boolean {
        val normalizedBvid = normalizeListenBlacklistBvid(bvid)
        if (normalizedBvid.isEmpty()) return false
        ensureLoaded(context)
        return writeMutex.withLock {
            val current = _entriesFlow.value
            val next = removeListenBlacklistEntry(current, normalizedBvid)
            if (next.size == current.size) return@withLock false
            persist(context, next)
            publish(next)
            true
        }
    }

    suspend fun clear(context: Context) {
        ensureLoaded(context)
        writeMutex.withLock {
            if (_entriesFlow.value.isEmpty()) return@withLock
            persist(context, emptyList())
            publish(emptyList())
        }
    }

    private suspend fun persist(context: Context, entries: List<ListenVideoBlacklistEntry>) {
        val encoded = json.encodeToString(
            kotlinx.serialization.builtins.ListSerializer(ListenVideoBlacklistEntry.serializer()),
            entries,
        )
        context.applicationContext.runtimeStateDataStore.edit { prefs ->
            prefs[blacklistKey] = encoded
        }
    }

    private fun publish(entries: List<ListenVideoBlacklistEntry>) {
        _entriesFlow.value = entries
        _blockedBvidsFlow.value = entries.mapTo(linkedSetOf()) { it.bvid }
    }

    private fun decode(raw: String?): List<ListenVideoBlacklistEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            normalizeListenBlacklistEntries(
                json.decodeFromString(
                    kotlinx.serialization.builtins.ListSerializer(ListenVideoBlacklistEntry.serializer()),
                    raw,
                )
            )
        }.getOrDefault(emptyList())
    }
}
