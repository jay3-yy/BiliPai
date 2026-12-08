package com.android.purebilibili.feature.home

import android.content.Context
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.VideoItem
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
private data class HomeUpAvatarCacheEntry(
    val mid: Long,
    val face: String,
    val updatedAtMs: Long,
)

@Serializable
private data class HomeUpAvatarCacheSnapshot(
    val entries: List<HomeUpAvatarCacheEntry> = emptyList(),
)

/** 持久化部分 UP 主头像 URL，减少冷启动和推荐混排场景的重复用户信息请求。 */
internal object HomeUpAvatarCacheStore {
    private const val TAG = "HomeUpAvatarCache"
    internal const val MAX_ENTRIES = 320
    internal const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1_000L

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var loadedFilePath: String? = null
    private val entries = LinkedHashMap<Long, HomeUpAvatarCacheEntry>(MAX_ENTRIES + 16, 0.75f, true)

    private fun file(context: Context) = File(context.cacheDir, "home_up_avatar_cache_v1.json")

    private fun ensureLoadedLocked(targetFile: File, nowMs: Long) {
        val path = targetFile.absolutePath
        if (loadedFilePath == path) return
        loadedFilePath = path
        entries.clear()
        val snapshot = try {
            if (!targetFile.exists()) return
            json.decodeFromString(
                HomeUpAvatarCacheSnapshot.serializer(),
                targetFile.readText(),
            )
        } catch (_: FileNotFoundException) {
            return
        } catch (error: SerializationException) {
            Logger.w(TAG, "Invalid avatar cache snapshot", error)
            return
        } catch (error: IOException) {
            Logger.w(TAG, "Could not read avatar cache snapshot", error)
            return
        }
        snapshot.entries.forEach { entry ->
            if (entry.mid > 0L &&
                entry.face.isNotBlank() &&
                (nowMs - entry.updatedAtMs) in 0L..MAX_AGE_MS
            ) {
                entries[entry.mid] = entry
            }
        }
        trimToLimitLocked()
    }

    private fun trimToLimitLocked(maxEntries: Int = MAX_ENTRIES) {
        while (entries.size > maxEntries) {
            val eldestKey = entries.entries.firstOrNull()?.key ?: break
            entries.remove(eldestKey)
        }
    }

    private fun writeSnapshotLocked(targetFile: File) {
        val snapshot = HomeUpAvatarCacheSnapshot(entries.values.toList())
        val content = json.encodeToString(HomeUpAvatarCacheSnapshot.serializer(), snapshot)
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tempFile = File(parent, "${targetFile.name}.tmp")
        try {
            tempFile.writeText(content)
            if (!tempFile.renameTo(targetFile)) {
                targetFile.writeText(content)
                tempFile.delete()
            }
        } catch (error: IOException) {
            tempFile.delete()
            Logger.w(TAG, "Could not save avatar cache snapshot", error)
        }
    }

    suspend fun readFaces(
        context: Context,
        mids: Collection<Long>,
        nowMs: Long = System.currentTimeMillis(),
    ): Map<Long, String> = readFacesFromFile(file(context), mids, nowMs)

    internal suspend fun readFacesFromFile(
        targetFile: File,
        mids: Collection<Long>,
        nowMs: Long = System.currentTimeMillis(),
    ): Map<Long, String> {
        if (mids.isEmpty()) return emptyMap()
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                ensureLoadedLocked(targetFile, nowMs)
                val resolved = HashMap<Long, String>()
                val iterator = entries.entries.iterator()
                while (iterator.hasNext()) {
                    val item = iterator.next()
                    if ((nowMs - item.value.updatedAtMs) !in 0L..MAX_AGE_MS) {
                        iterator.remove()
                    }
                }
                for (mid in mids) {
                    if (mid <= 0L) continue
                    val entry = entries[mid] ?: continue
                    if (entry.face.isNotBlank()) {
                        resolved[mid] = entry.face
                    }
                }
                resolved
            }
        }
    }

    suspend fun putFaces(
        context: Context,
        faces: Map<Long, String>,
        nowMs: Long = System.currentTimeMillis(),
    ) = putFacesToFile(file(context), faces, nowMs)

    internal suspend fun putFacesToFile(
        targetFile: File,
        faces: Map<Long, String>,
        nowMs: Long = System.currentTimeMillis(),
        maxEntries: Int = MAX_ENTRIES,
    ) {
        if (faces.isEmpty()) return
        withContext(Dispatchers.IO) {
            mutex.withLock {
                ensureLoadedLocked(targetFile, nowMs)
                var changed = false
                for ((mid, face) in faces) {
                    if (mid <= 0L || face.isBlank()) continue
                    val existing = entries[mid]
                    if (existing?.face != face) {
                        changed = true
                    }
                    entries[mid] = HomeUpAvatarCacheEntry(
                        mid = mid,
                        face = face,
                        updatedAtMs = nowMs,
                    )
                }
                if (!changed) return@withLock
                trimToLimitLocked(maxEntries)
                writeSnapshotLocked(targetFile)
            }
        }
    }

    suspend fun rememberFacesFromVideos(
        context: Context,
        videos: List<VideoItem>,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        if (videos.isEmpty()) return
        val faces = HashMap<Long, String>()
        for (video in videos) {
            val mid = video.owner.mid
            val face = video.owner.face
            if (mid > 0L && face.isNotBlank()) {
                faces.putIfAbsent(mid, face)
            }
        }
        if (faces.isNotEmpty()) {
            putFaces(context, faces, nowMs)
        }
    }

    fun trimMemoryForBackground() {
        if (!mutex.tryLock()) return
        try {
            loadedFilePath = null
            entries.clear()
        } finally {
            mutex.unlock()
        }
    }

    internal suspend fun clearMemoryForTest() {
        mutex.withLock {
            loadedFilePath = null
            entries.clear()
        }
    }
}
