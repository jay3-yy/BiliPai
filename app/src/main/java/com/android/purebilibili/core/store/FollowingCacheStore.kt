package com.android.purebilibili.core.store

import android.content.Context
import com.android.purebilibili.core.coroutines.AppScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.android.purebilibili.data.model.response.FollowingUser
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class FollowingCacheSnapshot(
    val mid: Long,
    val total: Int,
    val users: List<FollowingUser>,
    val cachedAtMs: Long,
    val nextPage: Int?,
    val hasMore: Boolean?,
)

@Serializable
private data class FollowingCachePayload(
    val mid: Long = 0L,
    val total: Int = 0,
    val users: List<FollowingUser> = emptyList(),
    val cachedAtMs: Long = 0L,
    val nextPage: Int? = null,
    val hasMore: Boolean? = null,
)

object FollowingCacheStore {
    private const val PREFS_NAME = "following_cache"
    private const val KEY_PAYLOAD = "following_payload_v1"

    private val lock = Any()
    private val saveJobsLock = Any()
    private val saveJobs = mutableMapOf<Long, Job>()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun getSnapshot(context: Context, mid: Long): FollowingCacheSnapshot? {
        if (mid <= 0L) return null
        return synchronized(lock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString("${KEY_PAYLOAD}_$mid", null)
                ?: prefs.getString(KEY_PAYLOAD, null).orEmpty()
            if (raw.isBlank()) return@synchronized null

            val payload = runCatching {
                json.decodeFromString<FollowingCachePayload>(raw)
            }.getOrNull() ?: return@synchronized null

            if (payload.mid != mid) return@synchronized null
            val normalizedUsers = payload.users
                .asSequence()
                .filter { it.mid > 0L }
                .distinctBy { it.mid }
                .toList()
            if (normalizedUsers.isEmpty()) return@synchronized null

            FollowingCacheSnapshot(
                mid = payload.mid,
                total = payload.total.coerceAtLeast(normalizedUsers.size),
                users = normalizedUsers,
                cachedAtMs = payload.cachedAtMs,
                nextPage = payload.nextPage,
                hasMore = payload.hasMore,
            )
        }
    }

    // 页面退出后继续保存已展示的结果，新页面读取前等同账号的写入完成。
    fun saveSnapshot(
        context: Context,
        identity: AccountSessionIdentity,
        total: Int,
        users: List<FollowingUser>,
        nextPage: Int,
        hasMore: Boolean,
    ) {
        val mid = identity.mid ?: return
        synchronized(saveJobsLock) {
            val previous = saveJobs[mid]
            val save = AppScope.ioScope.launch(start = CoroutineStart.LAZY) {
                previous?.join()
                val currentSave = currentCoroutineContext()[Job]
                if (synchronized(saveJobsLock) { saveJobs[mid] !== currentSave } ||
                    TokenManager.accountIdentity.value != identity
                ) return@launch
                writeSnapshot(context, identity, total, users, nextPage, hasMore)
            }
            saveJobs[mid] = save
            save.invokeOnCompletion {
                synchronized(saveJobsLock) {
                    if (saveJobs[mid] === save) saveJobs.remove(mid)
                }
            }
            save.start()
        }
    }

    suspend fun awaitPendingSave(mid: Long) {
        val save = synchronized(saveJobsLock) { saveJobs[mid] }
        save?.join()
    }

    private suspend fun writeSnapshot(
        context: Context,
        identity: AccountSessionIdentity,
        total: Int,
        users: List<FollowingUser>,
        nextPage: Int,
        hasMore: Boolean,
    ) {
        val mid = requireNotNull(identity.mid)
        val payload = FollowingCachePayload(
            mid = mid,
            total = total,
            users = users,
            cachedAtMs = System.currentTimeMillis(),
            nextPage = nextPage,
            hasMore = hasMore,
        )
        val raw = json.encodeToString(payload)
        val coroutineContext = currentCoroutineContext()
        synchronized(lock) {
            coroutineContext.ensureActive()
            if (TokenManager.accountIdentity.value != identity) return
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("${KEY_PAYLOAD}_$mid", raw)
                .apply()
        }
    }

    fun clear(context: Context) {
        synchronized(saveJobsLock) { saveJobs.values.toList() }.forEach { it.cancel() }
        synchronized(lock) {
            context
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        }
    }
}
