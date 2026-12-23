package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** 4:3 档按 aid/bvid 取官方 cover43（/x/v2/view），LRU + 在途去重 + 并发 16。 */
internal object FourByThreeCoverCache {
    private const val MAX_ENTRIES = 512
    private const val MAX_CONCURRENCY = 16

    private val entries = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > MAX_ENTRIES
    }
    private val pending = mutableMapOf<String, CompletableDeferred<String?>>()
    private val limiter = Semaphore(MAX_CONCURRENCY)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun keyOf(video: VideoItem): String? = when {
        video.aid > 0L -> "a${video.aid}"
        video.bvid.startsWith("BV") && ':' !in video.bvid -> "b${video.bvid}"
        else -> null
    }

    fun cached(key: String): String? = synchronized(entries) { entries[key] }

    fun prefetch(video: VideoItem) {
        if (video.pic43.isNotBlank()) return
        val key = keyOf(video) ?: return
        if (cached(key) != null) return
        synchronized(pending) { if (pending.containsKey(key)) return }
        scope.launch { load(key, video.aid, video.bvid) }
    }

    suspend fun load(key: String, aid: Long, bvid: String): String? {
        cached(key)?.let { return it }
        val deferred = synchronized(pending) {
            pending[key] ?: CompletableDeferred<String?>().also { created ->
                pending[key] = created
                scope.launch {
                    val result = try {
                        limiter.withPermit { VideoRepository.fetchArchiveCover43(aid, bvid) }
                    } catch (e: Exception) {
                        null
                    }
                    if (result != null) synchronized(entries) { entries[key] = result }
                    synchronized(pending) { pending.remove(key) }
                    created.complete(result)
                }
            }
        }
        return deferred.await()
    }
}
