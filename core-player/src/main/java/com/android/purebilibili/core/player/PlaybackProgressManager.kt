package com.android.purebilibili.core.player

import android.content.Context
import android.content.SharedPreferences
import com.android.purebilibili.core.network.CoreDataLog as Logger
import com.android.purebilibili.core.store.AccountPurpose
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.AccountSessionStore
import com.android.purebilibili.core.store.TokenManager
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 本地续播按观看历史账号保存。播放器按分 P 读取，缺少 cid 的列表读取稿件进度。 */
class PlaybackProgressManager internal constructor(
    private val accountMidProvider: (() -> Long)? = null,
    private val sessionProvider: () -> AccountSessionIdentity = { TokenManager.accountIdentity.value },
) {
    constructor() : this(accountMidProvider = null)

    companion object {
        private const val TAG = "PlaybackProgressManager"
        private const val PREFS_NAME = "video_progress"
        private const val GUEST_SCOPE_PREFIX = "guest:"
        private const val BANGUMI_SEASON_EP_KEY_PREFIX = "bangumi_season_ep:"
        private const val BANGUMI_EPISODE_KEY_PREFIX = "bangumi_ep:"
        private const val MIN_PROGRESS_TO_SAVE = 5_000L
        private const val MAX_CACHED_PROGRESS_ENTRIES = 4096

        @Volatile
        private var instance: PlaybackProgressManager? = null

        fun getInstance(context: Context): PlaybackProgressManager {
            return instance ?: synchronized(this) {
                instance ?: PlaybackProgressManager().also {
                    it.init(context)
                    instance = it
                }
            }
        }

        suspend fun awaitInstance(context: Context): PlaybackProgressManager =
            instance ?: withContext(Dispatchers.IO) { getInstance(context) }
    }

    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null

    // 列表无锁读取，读取不改变淘汰顺序。写方法串行维护索引并一次提交偏好变更。
    private val memoryCache = ConcurrentHashMap<String, Long>()
    private val writeOrder = LinkedHashSet<String>()

    private fun effectiveAccountMid(): Long {
        accountMidProvider?.let { return it().coerceAtLeast(0L) }
        val purposeMid = appContext?.let {
            AccountSessionStore.getPurposeAccountMid(it, AccountPurpose.WATCH_HISTORY)
        }
        return (purposeMid ?: TokenManager.accountIdentity.value.mid ?: TokenManager.midCache ?: 0L)
            .coerceAtLeast(0L)
    }

    /** 跨后台交接或延迟回收时同时校验主会话和观看历史用途账号。 */
    class WriteScope internal constructor(
        val session: AccountSessionIdentity,
        internal val historyMid: Long,
    )

    fun captureWriteScope(session: AccountSessionIdentity = sessionProvider()): WriteScope =
        WriteScope(session, effectiveAccountMid())

    private fun buildLegacyProgressKey(bvid: String, cid: Long): String =
        if (cid > 0L) "$bvid#$cid" else bvid

    private fun buildScopedProgressKey(accountMid: Long, bvid: String, cid: Long): String {
        val prefix = if (accountMid > 0L) "$accountMid:" else GUEST_SCOPE_PREFIX
        return "$prefix${buildLegacyProgressKey(bvid, cid)}"
    }

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val application = context.applicationContext
        appContext = application
        AccountSessionStore.getPurposeAccountMid(application, AccountPurpose.WATCH_HISTORY)
        val storage = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = storage
        // 旧格式没有时间戳，重启后沿用加载顺序。
        storage.all.forEach { (key, value) ->
            if (value is Long && value > 0L) rememberPosition(key, value)
        }
        if (writeOrder.size > MAX_CACHED_PROGRESS_ENTRIES) {
            val editor = storage.edit()
            evictOldestIfNeeded(editor)
            editor.apply()
        }
        Logger.d(TAG, "Initialized with ${memoryCache.size} cached positions")
    }

    @Synchronized
    fun savePosition(
        bvid: String,
        cid: Long = 0L,
        positionMs: Long,
        durationMs: Long = 0L,
        expectedScope: WriteScope? = null,
        clearIfNearStart: Boolean = false,
    ) {
        if (bvid.isEmpty() || positionMs < 0L) return
        val nearStart = positionMs < MIN_PROGRESS_TO_SAVE
        if (nearStart && !clearIfNearStart) return
        val accountMid = effectiveAccountMid()
        if (expectedScope != null &&
            (expectedScope.historyMid != accountMid || expectedScope.session != sessionProvider())
        ) return

        if (nearStart || (durationMs > 0L && positionMs >= resolvePlaybackCompletionPositionMs(durationMs))) {
            clearPosition(accountMid, bvid, cid)
            return
        }

        val editor = prefs?.edit()
        saveEntry(accountMid, bvid, cid, positionMs, editor)
        if (cid > 0L) saveEntry(accountMid, bvid, 0L, positionMs, editor)
        evictOldestIfNeeded(editor)
        editor?.apply()
    }

    fun savePosition(bvid: String, positionMs: Long) {
        savePosition(bvid, cid = 0L, positionMs = positionMs)
    }

    fun getCachedPosition(bvid: String, cid: Long): Long {
        if (bvid.isEmpty()) return 0L
        val accountMid = effectiveAccountMid()
        memoryCache[buildScopedProgressKey(accountMid, bvid, cid)]?.let { return it }
        return if (accountMid == 0L) memoryCache[buildLegacyProgressKey(bvid, cid)] ?: 0L else 0L
    }

    fun getCachedPosition(bvid: String): Long = getCachedPosition(bvid, cid = 0L)

    @Synchronized
    fun saveBangumiLastEpisode(
        seasonId: Long,
        epId: Long,
        expectedScope: WriteScope? = null,
    ) {
        if (seasonId <= 0L || epId <= 0L) return
        val accountMid = effectiveAccountMid()
        if (expectedScope != null &&
            (expectedScope.historyMid != accountMid || expectedScope.session != sessionProvider())
        ) return
        val editor = prefs?.edit()
        val key = buildScopedProgressKey(accountMid, "$BANGUMI_SEASON_EP_KEY_PREFIX$seasonId", 0L)
        rememberPosition(key, epId)
        editor?.putLong(key, epId)
        evictOldestIfNeeded(editor)
        editor?.apply()
    }

    fun getBangumiLastEpisode(seasonId: Long): Long {
        if (seasonId <= 0L) return 0L
        return getCachedPosition("$BANGUMI_SEASON_EP_KEY_PREFIX$seasonId", cid = 0L)
    }

    @Synchronized
    fun saveBangumiEpisodePosition(
        seasonId: Long,
        epId: Long,
        bvid: String,
        cid: Long,
        positionMs: Long,
        durationMs: Long = 0L,
        expectedScope: WriteScope? = null,
    ) {
        if (seasonId > 0L && epId > 0L) {
            saveBangumiLastEpisode(seasonId, epId, expectedScope)
        }
        if (bvid.isNotBlank()) {
            savePosition(
                bvid = bvid,
                cid = cid,
                positionMs = positionMs,
                durationMs = durationMs,
                expectedScope = expectedScope,
            )
        }
        if (epId > 0L) {
            savePosition(
                bvid = "$BANGUMI_EPISODE_KEY_PREFIX$epId",
                cid = 0L,
                positionMs = positionMs,
                durationMs = durationMs,
                expectedScope = expectedScope,
            )
        }
    }

    fun getBangumiEpisodePosition(
        epId: Long,
        bvid: String = "",
        cid: Long = 0L,
    ): Long {
        if (bvid.isNotBlank()) {
            if (cid > 0L) {
                val cidPos = getCachedPosition(bvid, cid)
                if (cidPos > 0L) return cidPos
            }
            val bvidPos = getCachedPosition(bvid, 0L)
            if (bvidPos > 0L) return bvidPos
        }
        if (epId > 0L) {
            return getCachedPosition("$BANGUMI_EPISODE_KEY_PREFIX$epId", 0L)
        }
        return 0L
    }

    @Synchronized
    fun clearPosition(bvid: String, cid: Long) {
        clearPosition(effectiveAccountMid(), bvid, cid)
    }

    private fun clearPosition(accountMid: Long, bvid: String, cid: Long) {
        val editor = prefs?.edit()
        removePosition(buildScopedProgressKey(accountMid, bvid, cid), editor)
        if (cid > 0L) removePosition(buildScopedProgressKey(accountMid, bvid, 0L), editor)
        if (accountMid == 0L) {
            removePosition(buildLegacyProgressKey(bvid, cid), editor)
            if (cid > 0L) removePosition(bvid, editor)
        }
        editor?.apply()
    }

    fun clearPosition(bvid: String) = clearPosition(bvid, cid = 0L)

    @Synchronized
    fun clearAll() {
        memoryCache.clear()
        writeOrder.clear()
        prefs?.edit()?.clear()?.apply()
    }

    fun hasPosition(bvid: String, cid: Long): Boolean = getCachedPosition(bvid, cid) > 0L

    fun hasPosition(bvid: String): Boolean = hasPosition(bvid, cid = 0L)

    fun getCacheSize(): Int = memoryCache.size

    @Synchronized
    internal fun seedLegacyEntryForTest(rawKey: String, positionMs: Long) {
        if (positionMs > 0L) rememberPosition(rawKey, positionMs)
    }

    private fun saveEntry(
        accountMid: Long,
        bvid: String,
        cid: Long,
        positionMs: Long,
        editor: SharedPreferences.Editor?,
    ) {
        if (accountMid == 0L) {
            // 游客写入带前缀的新记录后，淘汰它也不能让旧进度重新出现。
            val legacyKey = buildLegacyProgressKey(bvid, cid)
            if (memoryCache.containsKey(legacyKey)) removePosition(legacyKey, editor)
        }
        val key = buildScopedProgressKey(accountMid, bvid, cid)
        rememberPosition(key, positionMs)
        editor?.putLong(key, positionMs)
    }

    private fun rememberPosition(key: String, positionMs: Long) {
        if (memoryCache.put(key, positionMs) != null) writeOrder.remove(key)
        writeOrder.add(key)
    }

    private fun removePosition(key: String, editor: SharedPreferences.Editor?) {
        memoryCache.remove(key)
        writeOrder.remove(key)
        editor?.remove(key)
    }

    private fun evictOldestIfNeeded(editor: SharedPreferences.Editor?) {
        while (writeOrder.size > MAX_CACHED_PROGRESS_ENTRIES) {
            removePosition(writeOrder.first(), editor)
        }
    }
}
