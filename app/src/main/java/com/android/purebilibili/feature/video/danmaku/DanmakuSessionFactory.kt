package com.android.purebilibili.feature.video.danmaku

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class DanmakuSessionIdentity(
    val cid: Long,
    val playbackInstanceId: Int
)

/** Single construction and ownership point for playback-identity scoped sessions. */
object DanmakuSessionFactory {
    private const val IDLE_RETENTION_MS = 15_000L
    private const val MAX_IDLE_SESSIONS = 2
    private val retentionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private data class Entry(
        val manager: DanmakuManager,
        var owners: Int,
        var releaseJob: Job? = null,
    )

    private val sessions = LinkedHashMap<Any, Entry>()

    @Synchronized
    fun acquire(
        context: Context,
        scope: CoroutineScope,
        playbackIdentity: Any
    ): DanmakuManager {
        sessions[playbackIdentity]?.let { entry ->
            entry.releaseJob?.cancel()
            entry.releaseJob = null
            entry.owners++
            return entry.manager
        }
        return DanmakuManager.createSession(context, scope).also { manager ->
            manager.bindSessionIdentity(
                DanmakuSessionIdentity(
                    cid = 0L,
                    playbackInstanceId = playbackIdentity.hashCode()
                )
            )
            sessions[playbackIdentity] = Entry(manager, owners = 1)
        }
    }

    @Synchronized
    fun release(playbackIdentity: Any, manager: DanmakuManager) {
        val entry = sessions[playbackIdentity] ?: return
        if (entry.manager !== manager) return
        if (entry.owners <= 0) return
        entry.owners--
        if (entry.owners <= 0) {
            entry.releaseJob?.cancel()
            sessions.remove(playbackIdentity)
            sessions[playbackIdentity] = entry
            entry.releaseJob = retentionScope.launch {
                delay(IDLE_RETENTION_MS)
                releaseIdleSession(playbackIdentity, entry)
            }
            trimExcessIdleSessionsLocked()
        }
    }

    @Synchronized
    fun trimCachesForBackground(releaseParsedData: Boolean = false) {
        val idleManagers = mutableListOf<DanmakuManager>()
        val iterator = sessions.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next().value
            if (entry.owners <= 0) {
                entry.releaseJob?.cancel()
                entry.releaseJob = null
                iterator.remove()
                idleManagers.add(entry.manager)
            }
        }
        idleManagers.forEach { manager -> retentionScope.launch { manager.release() } }
        sessions.values.forEach { it.manager.trimCachesForBackground(releaseParsedData = releaseParsedData) }
        clearPureEmoteDanmakuBitmapCache()
    }

    private fun releaseIdleSession(playbackIdentity: Any, entry: Entry) {
        val manager = synchronized(this) {
            val current = sessions[playbackIdentity]
            if (current === entry && entry.owners <= 0) {
                sessions.remove(playbackIdentity)
                entry.releaseJob = null
                entry.manager
            } else {
                null
            }
        }
        manager?.release()
    }

    private fun trimExcessIdleSessionsLocked() {
        val idleEntries = sessions.entries.filter { it.value.owners <= 0 }
        if (idleEntries.size <= MAX_IDLE_SESSIONS) return
        idleEntries.dropLast(MAX_IDLE_SESSIONS).forEach { (identity, entry) ->
            entry.releaseJob?.cancel()
            entry.releaseJob = null
            if (sessions[identity] === entry) sessions.remove(identity)
            retentionScope.launch { entry.manager.release() }
        }
    }
}
