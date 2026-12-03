package com.android.purebilibili.feature.home

import android.content.Context
import android.util.AtomicFile
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.repository.HomeStartupFeedKey
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
private data class HomeStartupFeedSnapshot(
    val key: HomeStartupFeedKey,
    val savedAtMs: Long,
    val videos: List<VideoItem>,
)

/** 仅保留最近一次推荐首屏，用于冷启动网络请求失败时的离线兜底。分页、网络请求身份和临时反馈仍由正式请求维护。 */
internal object HomeStartupFeedStore {
    private const val TAG = "HomeStartupFeed"
    private const val MAX_CARDS = 12
    private const val MAX_AGE_MS = 24 * 60 * 60 * 1_000L
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    private fun file(context: Context) = AtomicFile(File(context.cacheDir, "home_startup_feed_v1.json"))

    suspend fun read(context: Context, key: HomeStartupFeedKey): List<VideoItem> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val snapshot = try {
                    json.decodeFromString(HomeStartupFeedSnapshot.serializer(), file(context).readFully().decodeToString())
                } catch (_: FileNotFoundException) {
                    return@withLock emptyList()
                } catch (error: SerializationException) {
                    Logger.w(TAG, "Invalid startup feed snapshot", error)
                    return@withLock emptyList()
                } catch (error: IOException) {
                    Logger.w(TAG, "Could not read startup feed snapshot", error)
                    return@withLock emptyList()
                }
                val ageMs = System.currentTimeMillis() - snapshot.savedAtMs
                if (snapshot.key == key && ageMs in 0L..MAX_AGE_MS) snapshot.videos else emptyList()
            }
        }

    suspend fun save(
        context: Context,
        key: HomeStartupFeedKey,
        videos: List<VideoItem>,
        isCurrent: suspend () -> Boolean,
    ) = withContext(Dispatchers.IO) {
        val cards = videos.take(MAX_CARDS).map { it.copy(trackId = "", recommendationFeedback = null) }
        val snapshot = HomeStartupFeedSnapshot(key, System.currentTimeMillis(), cards)
        val bytes = json.encodeToString(HomeStartupFeedSnapshot.serializer(), snapshot).encodeToByteArray()
        mutex.withLock {
            if (!isCurrent()) return@withLock
            val target = file(context)
            try {
                val output = target.startWrite()
                try {
                    output.write(bytes)
                    target.finishWrite(output)
                } catch (error: IOException) {
                    target.failWrite(output)
                    throw error
                }
            } catch (error: IOException) {
                Logger.w(TAG, "Could not save startup feed snapshot", error)
            }
        }
    }
}
