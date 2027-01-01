// 文件路径: data/repository/VideoRepository.kt
package com.android.purebilibili.data.repository

import kotlinx.coroutines.isActive

import androidx.collection.LruCache
import com.android.purebilibili.core.cache.PlayUrlCache
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.network.AccountCookieSession
import com.android.purebilibili.core.network.AppSignUtils
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.TokenRefreshHelper
import com.android.purebilibili.core.network.WbiKeyManager
import com.android.purebilibili.core.network.WbiUtils
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.NetworkUtils
import com.android.purebilibili.data.model.response.*
import com.android.purebilibili.feature.video.progress.PbpProgressData
import com.android.purebilibili.feature.video.progress.buildDanmakuDensityValues
import com.android.purebilibili.feature.video.progress.parsePbpProgressData
import com.android.purebilibili.feature.video.subtitle.SubtitleCue
import com.android.purebilibili.feature.video.subtitle.normalizeBilibiliSubtitleUrl
import com.android.purebilibili.feature.video.subtitle.parseBiliSubtitleBody
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.android.purebilibili.feature.video.ui.pager.PORTRAIT_PLAYBACK_TARGET_QUALITY
import com.android.purebilibili.feature.video.ui.pager.shouldUsePortraitParallelPlaybackBootstrap
import kotlinx.coroutines.flow.first
import java.util.concurrent.ConcurrentHashMap
import okhttp3.CacheControl
import okhttp3.Request
import java.io.InputStream
import java.util.TreeMap
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal fun shouldStartHomePreload(
    hasPreloadedData: Boolean,
    hasActivePreloadTask: Boolean
): Boolean {
    return !hasPreloadedData && !hasActivePreloadTask
}

internal fun shouldPrimeBuvidForHomePreload(feedApiType: SettingsManager.FeedApiType): Boolean {
    return feedApiType == SettingsManager.FeedApiType.MOBILE
}

internal fun shouldPrimeBuvidForHomePreload(feedSources: List<SettingsManager.FeedSource>): Boolean {
    return SettingsManager.FeedSource.MOBILE in feedSources
}

internal fun shouldReuseInFlightPreloadForHomeRequest(
    idx: Int,
    isPreloading: Boolean,
    hasPreloadedData: Boolean
): Boolean {
    return idx == 0 && isPreloading && !hasPreloadedData
}

internal data class HomePreloadSession(
    val identity: AccountSessionIdentity,
    val cachedMid: Long? = identity.mid,
    val sessData: String? = null,
    val accessToken: String? = null,
    val accessTokenPlatform: String = TokenManager.ACCESS_TOKEN_PLATFORM_TV,
    val feedApiType: SettingsManager.FeedApiType = SettingsManager.FeedApiType.WEB,
    val refreshCount: Int = com.android.purebilibili.core.store.DEFAULT_HOME_REFRESH_COUNT,
    val anonymousWeb: Boolean = false,
    val recommendationScope: String = "",
    val feedSources: List<SettingsManager.FeedSource> = SettingsManager.resolveFeedSourcesFromLegacyType(feedApiType),
) {
    val isConsistent: Boolean
        get() = identity.mid == cachedMid?.takeIf { it > 0L }
}

/** A single, single-consumption preload for the current account generation and credentials. */
internal class HomePreloadState<T>(
    private val currentSession: () -> HomePreloadSession,
) {
    private class Entry<T>(val session: HomePreloadSession) {
        lateinit var deferred: Deferred<Result<T>>
        var cached: Result<T>? = null
        var completed = false
    }

    private val lock = Any()
    private var entry: Entry<T>? = null

    private fun currentEntryLocked(session: HomePreloadSession): Entry<T>? {
        val previous = entry ?: return null
        if (previous.session != session || !session.isConsistent) {
            entry = null
            previous.deferred.cancel(CancellationException("Home preload account changed"))
            return null
        }
        return previous
    }

    private fun requestedEntryLocked(session: HomePreloadSession): Entry<T>? {
        val current = currentSession()
        val currentEntry = currentEntryLocked(current)
        if (!current.isConsistent || session != current) {
            throw CancellationException("Home request account changed")
        }
        return currentEntry
    }

    private fun availableEntryLocked(session: HomePreloadSession): Entry<T>? {
        val current = currentSession()
        return currentEntryLocked(current)?.takeIf { session == current }
    }

    fun captureSession(): HomePreloadSession = synchronized(lock) {
        val session = currentSession()
        currentEntryLocked(session)
        if (!session.isConsistent) throw CancellationException("Home account credentials are changing")
        session
    }

    private fun ensureCurrent(session: HomePreloadSession) {
        synchronized(lock) { requestedEntryLocked(session) }
    }

    fun start(
        scope: CoroutineScope,
        load: suspend (HomePreloadSession) -> Result<T>,
    ): Boolean {
        val deferred = synchronized(lock) {
            val session = currentSession()
            val previous = currentEntryLocked(session)
            if (!session.isConsistent || previous?.completed == true ||
                !shouldStartHomePreload(
                    hasPreloadedData = previous?.cached != null,
                    hasActivePreloadTask = previous?.deferred?.isCompleted == false,
                )
            ) return false

            val next = Entry<T>(session)
            next.deferred = scope.async(start = CoroutineStart.LAZY) {
                currentCoroutineContext().ensureActive()
                ensureCurrent(session)
                val result = load(session)
                (result.exceptionOrNull() as? CancellationException)?.let { throw it }
                currentCoroutineContext().ensureActive()
                synchronized(lock) {
                    if (requestedEntryLocked(session) !== next) {
                        throw CancellationException("Home preload was replaced")
                    }
                    next.cached = result
                    next.completed = true
                }
                result
            }
            entry = next
            next.deferred.invokeOnCompletion { cause ->
                if (cause != null) {
                    synchronized(lock) {
                        if (entry === next) entry = null
                    }
                }
            }
            next.deferred
        }
        deferred.start()
        return true
    }

    suspend fun consumeOrAwait(session: HomePreloadSession): Result<T>? {
        currentCoroutineContext().ensureActive()
        val deferred = synchronized(lock) {
            val current = availableEntryLocked(session) ?: return null
            current.cached?.let {
                current.cached = null
                return it
            }
            if (!shouldReuseInFlightPreloadForHomeRequest(
                    idx = 0,
                    isPreloading = !current.deferred.isCompleted,
                    hasPreloadedData = false,
                )
            ) return null
            current.deferred
        }
        // 预加载失效只代表缓存未命中，等待方仍可发起正式请求。
        deferred.join()
        currentCoroutineContext().ensureActive()
        return synchronized(lock) {
            val current = availableEntryLocked(session)
            if (current == null || current.deferred !== deferred) return null
            current.cached.also { current.cached = null }
        }
    }
}

/** Web 推荐使用稳定的协议版本；刷新与分页仅推进索引。 */
internal fun buildHomeWebFeedParams(idx: Int, refreshCount: Int): Map<String, String> = mapOf(
    "version" to "1",
    "feed_version" to "V8",
    "homepage_ver" to "1",
    "ps" to refreshCount.toString(),
    "fresh_idx" to idx.toString(),
    "brush" to idx.toString(),
    "fresh_type" to "4",
)

internal fun resolveHomeFeedWbiKeys(
    cachedKeys: Pair<String, String>?,
    navWbiImg: WbiImg?
): Pair<String, String>? {
    if (cachedKeys != null) return cachedKeys
    val wbiImg = navWbiImg ?: return null
    val imgKey = wbiImg.img_url.substringAfterLast("/").substringBefore(".")
    val subKey = wbiImg.sub_url.substringAfterLast("/").substringBefore(".")
    return if (imgKey.isNotEmpty() && subKey.isNotEmpty()) imgKey to subKey else null
}

data class SubtitleCueCacheStats(
    val entryCount: Int,
    val totalCueCount: Int,
    val estimatedBytes: Long
)

// UP 主卡片模型下沉 core-data（VideoCatalogRepository 迁移），原包名通过 typealias 保留。
typealias CreatorCardStats = com.android.purebilibili.data.model.response.CreatorCardStats

object VideoRepository {
    private data class InitialPlayUrlKey(
        val accountScope: String,
        val generation: Long,
        val bvid: String,
        val cid: Long,
        val quality: Int,
        val audioLang: String?
    )
    private data class PlayUrlRequestKey(
        val accountScope: String,
        val bvid: String,
        val cid: Long,
        val qn: Int,
        val audioLang: String?,
        val retainOriginalUrls: Boolean,
        val requestKind: PlayUrlRequestKind,
    )
    private val initialPlayUrlRequests = OnDemandRequestCache<InitialPlayUrlKey, InitialPlayback?>(
        maxEntries = 1,
        maxAgeMs = 0L
    )
    private val playUrlRequests = OnDemandRequestCache<PlayUrlRequestKey, PlayUrlData?>(
        maxEntries = 4,
        maxAgeMs = 0L,
    )
    private val playbackNavInfoCache = OnDemandRequestCache<String, Result<NavData>>(
        maxEntries = 4,
        maxAgeMs = 5_000L,
        canCache = { it.isSuccess },
    )
    private val pageDimensionRequests = OnDemandRequestCache<String, Dimension?>(
        maxEntries = 16,
        maxAgeMs = 0L,
    )

    fun cachedVideoCid(bvid: String, aid: Long = 0L): Long =
        SharedContentRepository.cachedDetailCid(bvid, aid)

    fun clearVideoDetailCaches() {
        SharedContentRepository.clearDetailCache()
        SubtitleContentRepository.clearPlayerInfoCache()
        ActionRepository.clearVideoRelationCache()
        VideoCatalogRepository.clearRelatedVideosCache()
        verticalVideoCache.evictAll()
    }

    fun invalidateVideoLoadCaches(bvid: String, aid: Long, cid: Long) {
        val cachedInfo = SharedContentRepository.cachedDetailInfo(bvid, aid)
        val canonicalBvid = cachedInfo?.bvid?.takeIf { it.isNotBlank() } ?: bvid
        val resolvedCid = cid.takeIf { it > 0L } ?: cachedInfo?.cid ?: 0L
        SharedContentRepository.invalidateDetail(bvid, aid)
        if (canonicalBvid != bvid) SharedContentRepository.invalidateDetail(canonicalBvid)
        ActionRepository.invalidateVideoRelation(aid = aid, bvid = canonicalBvid)
        VideoCatalogRepository.invalidateRelatedVideos(canonicalBvid)
        if (resolvedCid > 0L) PlayUrlCache.invalidate(canonicalBvid, resolvedCid)
        initialPlayUrlRequests.invalidateWhere {
            (it.bvid == bvid || it.bvid == canonicalBvid) && (cid <= 0L || it.cid == cid)
        }
        playUrlRequests.invalidateWhere {
            (it.bvid == bvid || it.bvid == canonicalBvid) && (cid <= 0L || it.cid == cid)
        }
    }
    private val api by lazy { NetworkModule.api }

    private const val VERTICAL_VIDEO_CACHE_MAX_ENTRIES = 1_024
    private val verticalVideoCache = LruCache<String, Boolean>(VERTICAL_VIDEO_CACHE_MAX_ENTRIES)

    // 起播与补查共用同一个请求结果，补查先完成也可以在进度确认后读取。
    internal class InitialPlayback(
        val data: PlayUrlData,
        val supplement: Deferred<PlayUrlData?>? = null,
    )

    private val pendingInitialPlayback = ConcurrentHashMap<InitialPlayUrlKey, InitialPlayback>()

    // 横竖屏判定的预取调度：列表加载后后台并发预热，让详情页在转场开始前就能拿到结论。
    private val verticalPrefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private const val VERTICAL_PREFETCH_LIMIT = 60
    // 并发带上限：OkHttp 默认 maxRequestsPerHost=5，所有 pagelist 都打同一主机，
    // 设成 5 刚好填满并发名额；再高只会进队列排队，没有收益。
    private const val VERTICAL_PREFETCH_CONCURRENCY = 5
    private val QUALITY_CHAIN = listOf(120, 116, 112, 80, 74, 64, 32, 16)
    private const val PLAY_URL_RISK_COOLDOWN_MS = 120_000L
    private val playUrlCooldownLock = Any()
    private var playUrlCooldownUntilMs = 0L
    private var playUrlCooldownScope: String? = null
    
    internal fun playbackAccount() = NetworkModule.playbackAccount()

    internal fun isUsingDedicatedPlaybackAccount(): Boolean = playbackAccount() != null

    internal fun hasPlaybackSessionCookie(): Boolean {
        val account = playbackAccount()
        return if (account != null) account.sessData.isNotBlank() else !TokenManager.sessDataCache.isNullOrBlank()
    }

    internal fun playbackAccessToken(): String? {
        val account = playbackAccount()
        return if (account != null) account.accessToken.takeIf { it.isNotBlank() } else TokenManager.accessTokenCache
    }

    internal fun playbackAccessTokenPlatform(): String =
        playbackAccount()?.accessTokenPlatform ?: TokenManager.accessTokenPlatformCache

    internal fun isPlaybackVip(): Boolean =
        playbackAccount()?.isVip ?: TokenManager.isVipCache

    /** 播放会话是否已登录（优先播放账号，其次主账号）。 */
    internal fun isPlaybackLoggedIn(): Boolean =
        resolveVideoPlaybackAuthState(
            hasSessionCookie = hasPlaybackSessionCookie(),
            hasAccessToken = !playbackAccessToken().isNullOrEmpty()
        )

    fun getSubtitleCueCacheStats(): SubtitleCueCacheStats {
        val stats = SubtitleContentRepository.cacheStats()
        return SubtitleCueCacheStats(
            entryCount = stats.entryCount,
            totalCueCount = stats.totalCueCount,
            estimatedBytes = stats.estimatedBytes,
        )
    }

    fun clearSubtitleCueCache() {
        SubtitleContentRepository.clearCache()
    }

    // 播放器沿用此查询入口读取 Web 播放校验冷却。
    internal fun getAppApiCooldownRemainingMs(
        nowMs: Long = System.currentTimeMillis(),
        currentScope: String = videoPlaybackAccountScope(),
    ): Long = synchronized(playUrlCooldownLock) {
        if (playUrlCooldownScope != null && playUrlCooldownScope != currentScope) {
            playUrlCooldownUntilMs = 0L
            playUrlCooldownScope = null
            return@synchronized 0L
        }
        val remaining = (playUrlCooldownUntilMs - nowMs).coerceAtLeast(0L)
        if (remaining == 0L) {
            playUrlCooldownUntilMs = 0L
            playUrlCooldownScope = null
        }
        remaining
    }

    internal fun isAppApiCoolingDown(
        nowMs: Long = System.currentTimeMillis(),
        currentScope: String = videoPlaybackAccountScope(),
    ): Boolean {
        return getAppApiCooldownRemainingMs(nowMs, currentScope) > 0L
    }

    internal fun recordPlayUrlRiskCooldown(
        nowMs: Long = System.currentTimeMillis(),
        currentScope: String = videoPlaybackAccountScope(),
    ) {
        synchronized(playUrlCooldownLock) {
            playUrlCooldownScope = currentScope
            playUrlCooldownUntilMs = nowMs + PLAY_URL_RISK_COOLDOWN_MS
        }
    }

    internal fun clearPlayUrlRiskCooldown() {
        synchronized(playUrlCooldownLock) {
            playUrlCooldownUntilMs = 0L
            playUrlCooldownScope = null
        }
    }

    suspend fun getVideoTitle(
        bvid: String,
        aid: Long = 0L
    ): Result<String> = withContext(Dispatchers.IO) {
        getVideoInfoOnly(bvid = bvid, aid = aid).mapCatching { info ->
            val title = info.title.trim()
            if (title.isEmpty()) throw Exception(localizedString(R.string.w17_vid_empty_title, "视频标题为空"))
            title
        }
    }
    
    // buvid 引导已下沉 core-data/BuvidManager；保留原入口供手机既有调用路径使用。
    private suspend fun ensurePlaybackBuvid() {
        com.android.purebilibili.core.network.BuvidManager.ensureBuvid3(playbackAccount())
    }

    /**
     * 公开的 buvid3 初始化函数 - 供其他 Repository 调用
     */
    suspend fun ensureBuvid3() {
        ensurePlaybackBuvid()
    }

    private fun currentHomePreloadSession(): HomePreloadSession {
        val feedSources = NetworkModule.appContext?.let { SettingsManager.getFeedSourcesSync(it) }
            ?: listOf(SettingsManager.FeedSource.WEB)
        return HomePreloadSession(
            identity = TokenManager.accountIdentity.value,
            cachedMid = TokenManager.midCache,
            sessData = TokenManager.sessDataCache,
            accessToken = TokenManager.accessTokenCache,
            accessTokenPlatform = TokenManager.accessTokenPlatformCache,
            feedApiType = SettingsManager.deriveLegacyFeedApiType(feedSources),
            refreshCount = com.android.purebilibili.core.store.DEFAULT_HOME_REFRESH_COUNT,
            anonymousWeb = com.android.purebilibili.core.network.policy.HomeFeedAnonymizerRuntime.enabled,
            recommendationScope = recommendationAccountScope(),
            feedSources = feedSources,
        )
    }

    private fun HomePreloadSession.startupFeedKey(wideMobileCovers: Boolean) =
        HomeStartupFeedKey(
            mainAccountMid = identity.mid,
            recommendationScope = recommendationScope,
            source = SettingsManager.encodeFeedSources(feedSources),
            anonymousWeb = anonymousWeb,
            mobileCoverColumn = mobileFeedCoverColumn(wideMobileCovers)
                .takeIf { SettingsManager.FeedSource.MOBILE in feedSources },
        )

    private suspend fun readWideMobileRecommendationCovers(): Boolean =
        NetworkModule.appContext?.let { context ->
            usesWideMobileRecommendationCovers(SettingsManager.getHomeFeedCardStyle(context).first())
        } ?: true

    internal suspend fun currentHomeStartupFeedKey(): HomeStartupFeedKey {
        val wideMobileCovers = readWideMobileRecommendationCovers()
        return currentHomePreloadSession().startupFeedKey(wideMobileCovers)
    }

    private val wideHomePreloadState = HomePreloadState<HomeFeedPage>(::currentHomePreloadSession)
    private val smallHomePreloadState = HomePreloadState<HomeFeedPage>(::currentHomePreloadSession)

    private fun homePreloadState(wideMobileCovers: Boolean): HomePreloadState<HomeFeedPage> =
        if (wideMobileCovers) wideHomePreloadState else smallHomePreloadState

    // 等待冷启动凭据恢复后再绑定身份，不将已登录账号的预加载误绑定为匿名会话。
    fun preloadHomeData(scope: CoroutineScope = AppScope.ioScope) {
        scope.launch(Dispatchers.IO) { NetworkModule.prewarmHomeHosts() }
        scope.launch(Dispatchers.IO) {
            TokenManager.sessionRestored.first { it }
            val wideMobileCovers = readWideMobileRecommendationCovers()
            homePreloadState(wideMobileCovers).start(this) { session ->
                com.android.purebilibili.core.util.Logger.d("VideoRepo", "🚀 Starting home data preload...")
                try {
                    val feedSources = session.feedSources
                    getHomeVideosInternal(
                        idx = 0,
                        refreshCount = com.android.purebilibili.core.store.DEFAULT_HOME_REFRESH_COUNT,
                        columns = DEFAULT_HOME_FEED_COLUMNS,
                        flush = HOME_FEED_FLUSH_DEFAULT,
                        wideMobileCovers = wideMobileCovers,
                        orderedSources = feedSources.toHomeFeedSources(),
                        preloading = true,
                    ).also { result ->
                        com.android.purebilibili.core.util.Logger.d(
                            "VideoRepo",
                            "🚀 Home data preload finished. Success=${result.isSuccess}"
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    com.android.purebilibili.core.util.Logger.e("VideoRepo", "🚀 Home data preload failed", e)
                    Result.failure(e)
                }
            }
        }
    }

    suspend fun getVideoInfoOnly(
        bvid: String,
        aid: Long = 0L,
        requestedCid: Long = 0L
    ): Result<ViewInfo> = SharedContentRepository.detail(bvid, aid, requestedCid)

    suspend fun getInitialPlayUrlData(
        bvid: String,
        cid: Long,
        targetQuality: Int?,
        audioLang: String? = null
    ): PlayUrlData? = getInitialPlayback(bvid, cid, targetQuality, audioLang)?.data

    internal suspend fun getInitialPlayback(
        bvid: String,
        cid: Long,
        targetQuality: Int?,
        audioLang: String?,
    ): InitialPlayback? = withContext(Dispatchers.IO) {
        if (bvid.isBlank() || cid <= 0L) return@withContext null
        TokenManager.awaitRestore()
        val isAutoHighestQuality = targetQuality != null && targetQuality >= 127
        val isVip = isPlaybackVip()
        val startQuality = resolveInitialStartQuality(targetQuality)
        val accountScope = videoPlaybackAccountScope()
        val key = InitialPlayUrlKey(
            accountScope, TokenManager.accountIdentity.value.generation, bvid, cid, startQuality, audioLang,
        )
        val result = initialPlayUrlRequests.getOrLoad(key) {
            if (!shouldSkipPlayUrlCache(isAutoHighestQuality, isVip, audioLang)) {
                // 先取补查句柄，再读缓存。若其间补查完成，缓存已包含补齐的轨道。
                val pending = pendingInitialPlayback[key]
                val cached = PlayUrlCache.get(
                    bvid = bvid,
                    cid = cid,
                    requestedQuality = startQuality,
                    audioLang = audioLang,
                    accountScope = accountScope
                )
                if (cached != null) {
                    return@getOrLoad pending?.takeIf { it.data === cached } ?: InitialPlayback(cached)
                }
            }
            val fetched = fetchPlaybackUrl(
                bvid = bvid,
                cid = cid,
                targetQn = startQuality,
                audioLang = audioLang,
                requestKind = PlayUrlRequestKind.INITIAL
            ) ?: return@getOrLoad null
            if (!key.isCurrent()) {
                throw CancellationException("Playback account changed")
            }
            val needsBlockingSupplement = startQuality > 32 &&
                shouldBlockForQualitySupplement(fetched.data, targetQuality)
            val discoveredData = if (needsBlockingSupplement) {
                supplementPlaybackQualities(fetched.data) { missingQuality ->
                    if (!key.isCurrent()) {
                        throw CancellationException("Playback account changed")
                    }
                    // 限时补查实际最高画质之下缺失的一档；失败时保留首次可播放结果。
                    fetchPlayUrlWithWbiInternal(bvid, cid, missingQuality, audioLang)
                }
            } else {
                fetched.data
            }
            if (!key.isCurrent()) {
                throw CancellationException("Playback account changed")
            }
            if (shouldCachePlayUrlResult(
                    source = fetched.source,
                    audioLang = audioLang,
                    requestedQuality = startQuality,
                    returnedQuality = discoveredData.quality,
                    dashVideoIds = discoveredData.dash?.video?.map { it.id }.orEmpty(),
                    requestKind = PlayUrlRequestKind.INITIAL
                )
            ) {
                PlayUrlCache.put(
                    bvid = bvid,
                    cid = cid,
                    data = discoveredData,
                    quality = startQuality,
                    audioLang = audioLang,
                    accountScope = accountScope
                )
            }
            if (!needsBlockingSupplement && startQuality > 32 &&
                missingPlaybackQualityBelowHighest(discoveredData) != null
            ) {
                startQualitySupplement(key, discoveredData)
            } else {
                InitialPlayback(discoveredData)
            }
        }
        if (!key.isCurrent()) {
            throw CancellationException("Playback account changed")
        }
        result
    }

    private fun InitialPlayUrlKey.isCurrent(): Boolean =
        generation == TokenManager.accountIdentity.value.generation && accountScope == videoPlaybackAccountScope()

    private fun startQualitySupplement(key: InitialPlayUrlKey, initial: PlayUrlData): InitialPlayback {
        val supplement = verticalPrefetchScope.async(start = CoroutineStart.LAZY) {
            val enriched = supplementPlaybackQualities(initial) { quality ->
                if (!key.isCurrent()) throw CancellationException("Playback account changed")
                fetchPlayUrlWithWbiInternal(key.bvid, key.cid, quality, key.audioLang)
            }
            if (!key.isCurrent() || enriched === initial) return@async null
            // 仅替换仍由本次请求持有的缓存，刷新、清理和禁止缓存的响应均不会被回填。
            PlayUrlCache.put(
                bvid = key.bvid,
                cid = key.cid,
                data = enriched,
                quality = key.quality,
                audioLang = key.audioLang,
                accountScope = key.accountScope,
                expectedData = initial,
            )
            enriched
        }
        val playback = InitialPlayback(initial, supplement)
        pendingInitialPlayback[key] = playback
        supplement.invokeOnCompletion { pendingInitialPlayback.remove(key, playback) }
        supplement.start()
        return playback
    }

    suspend fun getPortraitPlaybackDetails(
        bvid: String,
        aid: Long = 0,
        requestedCid: Long = 0,
        targetQuality: Int = PORTRAIT_PLAYBACK_TARGET_QUALITY,
        audioLang: String? = null
    ): Result<Pair<ViewInfo, PlayUrlData>> = withContext(Dispatchers.IO) {
        try {
            if (shouldUsePortraitParallelPlaybackBootstrap(bvid, requestedCid)) {
                coroutineScope {
                    val infoDeferred = async {
                        getVideoInfoOnly(
                            bvid = bvid,
                            aid = aid,
                            requestedCid = requestedCid
                        )
                    }
                    val playUrlDeferred = async {
                        getInitialPlayUrlData(
                            bvid = bvid,
                            cid = requestedCid,
                            targetQuality = targetQuality,
                            audioLang = audioLang
                        ) ?: throw Exception(localizedString(R.string.w10b_play_url_unavailable, "无法获取播放地址"))
                    }
                    infoDeferred.await().fold(
                        onSuccess = { info ->
                            Result.success(info to playUrlDeferred.await())
                        },
                        onFailure = { error ->
                            Result.failure(error)
                        }
                    )
                }
            } else {
                getVideoDetails(
                    bvid = bvid,
                    aid = aid,
                    requestedCid = requestedCid,
                    targetQuality = targetQuality,
                    audioLang = audioLang
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun preloadPortraitPlayUrl(
        bvid: String,
        cid: Long,
        aid: Long = 0L,
        targetQuality: Int = PORTRAIT_PLAYBACK_TARGET_QUALITY
    ): PlayUrlData? {
        if (bvid.isBlank()) return null
        return withContext(Dispatchers.IO) {
            if (cid <= 0L) {
                val resolved = getPortraitPlaybackDetails(
                    bvid = bvid,
                    aid = aid,
                    requestedCid = 0L,
                    targetQuality = targetQuality
                ).getOrNull()?.second
                if (resolved != null) {
                    com.android.purebilibili.core.util.Logger.d(
                        "VideoRepo",
                        "🚀 Portrait preload resolved cid and playurl: bvid=$bvid"
                    )
                }
                return@withContext resolved
            }
            TokenManager.awaitRestore()
            val cachedPlayData = PlayUrlCache.get(
                bvid = bvid,
                cid = cid,
                requestedQuality = resolveInitialStartQuality(targetQuality)
            )
            if (cachedPlayData != null) {
                com.android.purebilibili.core.util.Logger.d(
                    "VideoRepo",
                    "🚀 Portrait preload skip (cached): bvid=$bvid"
                )
                return@withContext cachedPlayData
            }
            val playData = getInitialPlayUrlData(
                bvid = bvid,
                cid = cid,
                targetQuality = targetQuality
            )
            if (playData != null) {
                com.android.purebilibili.core.util.Logger.d(
                    "VideoRepo",
                    "🚀 Portrait preloaded playurl: bvid=$bvid"
                )
            }
            playData
        }
    }

    // 首页仅首次请求可消费同一账号会话的预加载，等待期间切号也必须拒绝旧结果。
    suspend fun getHomeVideos(idx: Int = 0): Result<List<VideoItem>> =
        getHomeFeed(idx).map { page ->
            // 列表到手就预热横竖屏判定，点击进详情时可直接命中，转场不再先走横屏。
            prefetchVerticalFlagsForVideos(page.videos)
            page.videos
        }

    internal suspend fun getHomeFeed(
        idx: Int = 0,
        refreshCount: Int = com.android.purebilibili.core.store.DEFAULT_HOME_REFRESH_COUNT,
        columns: Int = DEFAULT_HOME_FEED_COLUMNS,
        flush: Int = HOME_FEED_FLUSH_DEFAULT,
        hdFeedIndex: Int = idx,
        sourceCursors: HomeFeedSourceCursors? = null,
        allowPreload: Boolean = idx == 0 && (sourceCursors == null || sourceCursors.cursors.isEmpty()),
    ): Result<HomeFeedPage> = withContext(Dispatchers.IO) {
        TokenManager.sessionRestored.first { it }
        val wideMobileCovers = readWideMobileRecommendationCovers()
        val homePreloadState = homePreloadState(wideMobileCovers)
        var session = homePreloadState.captureSession()
        val requestAccount = session.identity
        val requestSessData = session.sessData

        fun currentRequestSession(): HomePreloadSession {
            val current = homePreloadState.captureSession()
            if (current.identity != requestAccount || current.sessData != requestSessData) {
                throw CancellationException("Home request account changed")
            }
            return current
        }

        if (allowPreload) {
            val preloaded = homePreloadState.consumeOrAwait(session)?.getOrNull()
            val current = currentRequestSession()
            if (current == session && preloaded != null && preloaded.videos.isNotEmpty()) {
                com.android.purebilibili.core.util.Logger.d("VideoRepo", "✅ Using preloaded home data!")
                return@withContext Result.success(preloaded.copy(startupFeedKey = session.startupFeedKey(wideMobileCovers)))
            }
            session = current
        }

        // 首载期间若推荐设置改变，丢弃旧来源的响应并按新设置完成首载。
        var result: Result<HomeFeedPage>
        var startupKey: HomeStartupFeedKey
        var sourceChanged: Boolean
        do {
            startupKey = session.startupFeedKey(wideMobileCovers)
            result = getHomeVideosInternal(
                idx = idx,
                refreshCount = refreshCount,
                columns = columns,
                flush = flush,
                wideMobileCovers = wideMobileCovers,
                orderedSources = session.feedSources.toHomeFeedSources(),
                hdFeedIndex = hdFeedIndex,
                sourceCursors = sourceCursors,
            )
            currentCoroutineContext().ensureActive()
            session = currentRequestSession()
            sourceChanged = session.startupFeedKey(wideMobileCovers) != startupKey
            if (sourceChanged && !allowPreload) {
                return@withContext Result.failure(IllegalStateException(localizedString(R.string.w17_rec_src_changed, "推荐来源已变更，请重新加载")))
            }
        } while (sourceChanged)
        result.map { it.copy(startupFeedKey = startupKey) }
    }

    // [重构] 内部加载逻辑
    private suspend fun getHomeVideosInternal(
        idx: Int,
        refreshCount: Int,
        columns: Int,
        flush: Int,
        wideMobileCovers: Boolean,
        orderedSources: List<HomeFeedSource>,
        hdFeedIndex: Int = idx,
        sourceCursors: HomeFeedSourceCursors? = null,
        preloading: Boolean = false,
    ): Result<HomeFeedPage> {
        try {
            fun cursorFor(source: HomeFeedSource): Int =
                sourceCursors?.indexFor(source) ?: idx

            com.android.purebilibili.core.util.Logger.d(
                "VideoRepo",
                " getHomeVideos: sources=$orderedSources, idx=$idx, refreshCount=$refreshCount, cursors=${sourceCursors?.cursors}"
            )
            val tokenNotice = if (HomeFeedSource.MOBILE in orderedSources) {
                resolveRecommendationTokenNotice()
            } else null

            if (orderedSources.size == 1) {
                val single = orderedSources.single()
                val sourceIdx = cursorFor(single)
                return when (single) {
                    HomeFeedSource.WEB -> fetchWebFeed(sourceIdx, refreshCount, wideMobileCovers).map {
                        HomeFeedPage(it, setOf(HomeFeedSource.WEB))
                    }
                    HomeFeedSource.DESKTOP -> fetchDesktopFeed(sourceIdx, wideMobileCovers).map {
                        HomeFeedPage(it, setOf(HomeFeedSource.DESKTOP))
                    }
                    HomeFeedSource.MOBILE -> {
                        val mobileIndex = sourceCursors?.indexFor(HomeFeedSource.MOBILE) ?: hdFeedIndex
                        if (preloading) ensurePlaybackBuvid()
                        val mobileResult = fetchMobileFeed(
                            idx = sourceIdx,
                            columns = columns,
                            flush = flush,
                            hdFeedIndex = mobileIndex,
                            wideMobileCovers = wideMobileCovers,
                            allowAnonymous = true,
                            refreshCount = refreshCount,
                        )
                        if (mobileResult.getOrNull()?.isNotEmpty() == true) {
                            val videos = mobileResult.getOrThrow()
                            Result.success(
                                HomeFeedPage(
                                    videos = videos,
                                    sources = setOf(HomeFeedSource.MOBILE),
                                    notice = tokenNotice,
                                    nextSourceCursors = resolveNextHomeFeedCursor(HomeFeedSource.MOBILE, videos)
                                        ?.let { mapOf(HomeFeedSource.MOBILE to it) }
                                        .orEmpty(),
                                )
                            )
                        } else {
                            fetchWebFeed(idx, refreshCount, wideMobileCovers).map {
                                HomeFeedPage(
                                    videos = it,
                                    sources = setOf(HomeFeedSource.WEB),
                                    notice = mergeHomeFeedNotices(
                                        localizedString(R.string.w17_rec_mob_fb_web, "手机端推荐不可用，已使用网页端推荐"),
                                        tokenNotice,
                                    ),
                                    succeededSources = emptySet(),
                                )
                            }
                        }
                    }
                }
            }

            val results = collectHomeFeeds(orderedSources, initial = idx == 0) { source ->
                val sourceIdx = cursorFor(source)
                when (source) {
                    HomeFeedSource.WEB -> fetchWebFeed(sourceIdx, refreshCount, wideMobileCovers)
                    HomeFeedSource.DESKTOP -> fetchDesktopFeed(sourceIdx, wideMobileCovers)
                    HomeFeedSource.MOBILE -> {
                        // 设备标识只阻塞移动端，不能拖住同时请求的网页与桌面端。
                        if (preloading) ensurePlaybackBuvid()
                        fetchMobileFeed(
                            idx = sourceIdx,
                            columns = columns,
                            flush = flush,
                            hdFeedIndex = sourceCursors?.indexFor(source) ?: hdFeedIndex,
                            wideMobileCovers = wideMobileCovers,
                            allowAnonymous = true,
                            refreshCount = refreshCount,
                        )
                    }
                }
            }
            return mergeOrderedHomeFeedResults(results).map { page ->
                if (tokenNotice == null) page
                else page.copy(notice = mergeHomeFeedNotices(page.notice, tokenNotice))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            // 底层瞬时失败（超时等）给可读文案；有业务语义的 message 原样保留。
            return Result.failure(
                Exception(resolveBiliApiFriendlyErrorMessage(-1, e.message.orEmpty()), e)
            )
        }
    }

    //  Web / PC 端推荐流共用 WBI 签名与过滤转换
    private suspend fun fetchWbiFeed(
        params: Map<String, String>,
        sourceLabel: String,
        wideMobileCovers: Boolean = true,
    ): Result<List<VideoItem>> {
        try {
            val cachedKeys = WbiKeyManager.getWbiKeys().getOrNull()
            val navWbiImg = if (cachedKeys == null) api.getNavInfo().data?.wbi_img else null
            val resolvedKeys = resolveHomeFeedWbiKeys(
                cachedKeys = cachedKeys,
                navWbiImg = navWbiImg
            ) ?: throw Exception(localizedString(R.string.w17_no_wbi_key, "无法获取 Key"))
            val (imgKey, subKey) = resolvedKeys

            val signedParams = WbiUtils.sign(params, imgKey, subKey)
            val feedResp = SharedContentRepository.recommendationResponse(signedParams)
            if (feedResp.code != 0) {
                throw ContentRequestException(feedResp.code, resolveBiliApiFriendlyErrorMessage(feedResp.code, feedResp.message))
            }

            val rawItems = feedResp.data?.item.orEmpty()
            if (rawItems.isNotEmpty()) {
                val dropped = rawItems.filter { !it.isSupportedRecommendation }
                com.android.purebilibili.core.util.Logger.d(
                    "HomeFeed",
                    "$sourceLabel 原始=${rawItems.size} 丢弃=${dropped.size} " +
                        "原因=" + dropped.groupingBy { item ->
                            when {
                                item.adInfo != null -> "ad_info"
                                item.businessInfo != null -> "business_info"
                                item.cardType == "cm" -> "card_type=cm"
                                else -> "goto=${item.goto ?: "null"}"
                            }
                        }.eachCount(),
                )
            }
            val list = rawItems.filter { it.isSupportedRecommendation }
                .map { it.toVideoItem() }
                .filter { it.bvid.isNotEmpty() }

            com.android.purebilibili.core.util.Logger.d("VideoRepo", " ${sourceLabel}推荐: total=${list.size}")
            if (!wideMobileCovers) list.forEach(FourByThreeCoverCache::prefetch)
            return Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            return Result.failure(e)
        }
    }

    //  Web 端推荐流 (WBI 签名)
    private suspend fun fetchWebFeed(idx: Int, refreshCount: Int, wideMobileCovers: Boolean = true): Result<List<VideoItem>> =
        fetchWbiFeed(buildHomeWebFeedParams(idx, refreshCount), "web", wideMobileCovers)

    //  PC 端推荐流（复用 WBI 推荐接口，使用官方 Windows 客户端参数）
    private suspend fun fetchDesktopFeed(idx: Int, wideMobileCovers: Boolean = true): Result<List<VideoItem>> =
        fetchWbiFeed(buildHomeDesktopFeedParams(idx), "desktop", wideMobileCovers)
    
    private suspend fun resolveRecommendationTokenNotice(): String? {
        TokenManager.awaitRestore()
        val account = try {
            com.android.purebilibili.core.network.purposeAccount(com.android.purebilibili.core.store.AccountPurpose.RECOMMENDATION)
        } catch (e: java.io.IOException) {
            return null
        }
        val (loggedIn, token, platform) = if (account != null) {
            Triple(true, account.accessToken.takeIf { it.isNotBlank() }, account.accessTokenPlatform)
        } else synchronized(TokenManager) {
            Triple(
                !TokenManager.sessDataCache.isNullOrBlank(),
                TokenManager.accessTokenCache?.takeIf { it.isNotBlank() },
                TokenManager.accessTokenPlatformCache,
            )
        }
        return resolveHomeFeedMissingTokenNotice(loggedIn, token, platform)
    }

    // 推荐凭证在签名前固定；查询参数与账号身份使用同一会话。
    private suspend fun fetchMobileFeed(
        idx: Int,
        columns: Int,
        flush: Int,
        hdFeedIndex: Int,
        wideMobileCovers: Boolean,
        allowAnonymous: Boolean,
        refreshCount: Int,
    ): Result<List<VideoItem>> {
        TokenManager.awaitRestore()
        val account = try {
            com.android.purebilibili.core.network.purposeAccount(com.android.purebilibili.core.store.AccountPurpose.RECOMMENDATION)
        } catch (e: java.io.IOException) { return Result.failure(e) }
        val (token, platform, session) = if (account != null) {
            Triple(
                account.accessToken.takeIf { it.isNotBlank() },
                account.accessTokenPlatform,
                AccountCookieSession.from(account),
            )
        } else synchronized(TokenManager) {
            Triple(
                TokenManager.accessTokenCache?.takeIf { it.isNotBlank() },
                TokenManager.accessTokenPlatformCache,
                AccountCookieSession.main(),
            )
        }
        if (token == null) {
            return if (allowAnonymous) {
                fetchHdMobileFeed(hdFeedIndex, null, session, columns, flush, wideMobileCovers)
            } else {
                Result.failure(IllegalStateException(localizedString(R.string.w17_rec_need_mob_tok, "推荐账号需要移动端登录凭证，可重新登录或使用网页推荐")))
            }
        }
        if (platform == TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID_HD) {
            return fetchHdMobileFeed(hdFeedIndex, token, session, columns, flush, wideMobileCovers)
        }
        return try {
            var response = api.getMobileFeed(
                buildSignedHomePhoneFeedParams(
                    idx = idx,
                    accessToken = token,
                    platform = platform,
                    columns = columns,
                    flush = flush,
                    wideMobileCovers = wideMobileCovers,
                ),
                session,
            )
            // -101：TV token 过期时用 refresh_token 续期一次并重试，与播放链路同策略；
            // 仅主会话（无用途绑定账号）且 TV 平台 token 支持，HD/Web token 无法续期。
            if (response.code == -101 && account == null &&
                platform == TokenManager.ACCESS_TOKEN_PLATFORM_TV
            ) {
                val context = NetworkModule.appContext
                if (context != null && TokenRefreshHelper.refresh(context)) {
                    val refreshedToken = TokenManager.accessTokenCache.orEmpty()
                    if (refreshedToken.isNotBlank() && refreshedToken != token) {
                        response = api.getMobileFeed(
                            buildSignedHomePhoneFeedParams(
                                idx = idx,
                                accessToken = refreshedToken,
                                platform = platform,
                                columns = columns,
                                flush = flush,
                                wideMobileCovers = wideMobileCovers,
                            ),
                            session,
                        )
                    }
                }
            }
            if (response.code != 0) throw ContentRequestException(response.code, resolveBiliApiFriendlyErrorMessage(response.code, response.message))
            Result.success(response.data?.items.orEmpty()
                .filter { it.isSupportedRecommendation }
                .map { it.toVideoItem() }
                .filter { it.bvid.isNotEmpty() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun fetchHdMobileFeed(
        pageIndex: Int,
        accessToken: String?,
        session: AccountCookieSession,
        columns: Int,
        flush: Int,
        wideMobileCovers: Boolean,
    ): Result<List<VideoItem>> {
        try {
            val params = buildSignedHomeHdCredentialFeedParams(
                pageIndex, accessToken, columns = columns, flush = flush
            )
            val feedResp = api.getMobileFeedEncoded(params, session)

            if (feedResp.code != 0) {
                com.android.purebilibili.core.util.Logger.d("VideoRepo", " App feed error: code=${feedResp.code}, msg=${feedResp.message}")
                return Result.failure(Exception(feedResp.message))
            }

            val list = feedResp.data?.items
                ?.filter { it.isSupportedRecommendation }
                ?.map { it.toVideoItem() }
                ?.filter { it.bvid.isNotEmpty() }
                ?: emptyList()

            val feedConfig = feedResp.data?.config
            com.android.purebilibili.core.util.Logger.d(
                "VideoRepo",
                " App 推荐: total=${list.size}, column=${feedConfig?.column}, coverRatio=${feedConfig?.smallCoverWhRatio}"
            )
            // 4:3 档列表一到就后台预拉 cover43（不等卡片/预取窗口），卡片可见时直接命中。
            if (!wideMobileCovers) list.forEach(FourByThreeCoverCache::prefetch)

            return Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            com.android.purebilibili.core.util.Logger.d("VideoRepo", " App feed exception: ${e.message}")
            return Result.failure(e)
        }
    }

    /** 4:3 档按 aid/bvid 取官方 cover43（4:3 封面素材）；目前只有 App 详情接口带这个字段。 */
    suspend fun fetchArchiveCover43(aid: Long, bvid: String = ""): String? = withContext(Dispatchers.IO) {
        val queryAid = aid.takeIf { it > 0L }
        val queryBvid = bvid.takeIf { it.isNotBlank() && queryAid == null }
        if (queryAid == null && queryBvid == null) return@withContext null
        try {
            val params = buildMap {
                if (queryAid != null) put("aid", queryAid.toString()) else put("bvid", queryBvid.orEmpty())
                put("appkey", AppSignUtils.ANDROID_APP_KEY)
                put("build", "8130300")
                put("mobi_app", "android")
                put("platform", "android")
                put("ts", AppSignUtils.getTimestamp().toString())
                TokenManager.accessTokenCache?.takeIf { it.isNotBlank() }?.let { put("access_key", it) }
            }
            val resp = api.getAppVideoDetail(AppSignUtils.signForAndroidApi(params))
            val cover43 = resp.data?.cover43?.takeIf { it.isNotBlank() }
            com.android.purebilibili.core.util.Logger.d(
                "VideoRepo", " cover43: aid=${aid}, ok=${cover43 != null}, code=${resp.code}"
            )
            cover43
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
    
    //  [新增] 热门视频（下沉 core-data/VideoCatalogRepository，两端消费同一实现）
    suspend fun getPopularVideos(page: Int = 1): Result<List<VideoItem>> =
        VideoCatalogRepository.getPopularVideos(page).also { prefetchVerticalFlagsForVideos(it.getOrNull().orEmpty()) }

    suspend fun getRankingVideos(rid: Int = 0, type: String = "all"): Result<List<VideoItem>> =
        VideoCatalogRepository.getRankingVideos(rid, type).also { prefetchVerticalFlagsForVideos(it.getOrNull().orEmpty()) }

    suspend fun getPreciousVideos(): Result<List<VideoItem>> =
        VideoCatalogRepository.getPreciousVideos().also { prefetchVerticalFlagsForVideos(it.getOrNull().orEmpty()) }

    suspend fun getWeeklyPeriods(): Result<List<PopularSeriesPeriod>> = VideoCatalogRepository.getWeeklyPeriods()

    suspend fun getWeeklyPeriod(number: Int): Result<PopularSeriesOneData> = VideoCatalogRepository.getWeeklyPeriod(number)

    suspend fun getWeeklyMustWatchVideos(number: Int? = null): Result<List<VideoItem>> =
        VideoCatalogRepository.getWeeklyMustWatchVideos(number).also { prefetchVerticalFlagsForVideos(it.getOrNull().orEmpty()) }

    //  [新增] 分区视频（按分类 ID 获取视频；下沉后两端消费同一实现）
    suspend fun getRegionVideos(tid: Int, page: Int = 1): Result<List<VideoItem>> =
        VideoCatalogRepository.getRegionVideos(tid, page).also { prefetchVerticalFlagsForVideos(it.getOrNull().orEmpty()) }
    
    //  [新增] 上报播放心跳（记录到历史记录）
    suspend fun reportPlayHeartbeat(
        bvid: String,
        cid: Long,
        playedTime: Long = 0,
        realPlayedTime: Long = playedTime,
        startTsSec: Long = System.currentTimeMillis() / 1000L,
        aid: Long = 0L,
        epid: Long = 0L,
        sid: Long = 0L,
        videoType: Int = 3,
        subType: Int? = null,
        videoDurationSec: Long = 0L,
        lastProgressSec: Long = 0L,
        maxProgressSec: Long = 0L,
        session: String = "",
    ): Boolean {
        val success = HistoryRepository.reportPlayback(
            bvid, cid, playedTime, realPlayedTime,
            startTsSec, aid, epid, sid, videoType, subType,
            videoDurationSec = videoDurationSec,
            lastProgressSec = lastProgressSec,
            maxProgressSec = maxProgressSec,
            session = session,
        ).isSuccess
        if (success) com.android.purebilibili.core.refresh.HistoryRefreshBus.notifyChanged()
        return success
    }


    suspend fun getNavInfo(): Result<NavData> = withContext(Dispatchers.IO) {
        try {
            val resp = api.getNavInfo()
            if (resp.code == 0 && resp.data != null) {
                val checkedRespData = requireNotNull(resp.data)
                Result.success(checkedRespData)
            } else {
                if (resp.code == -101) {
                    Result.success(NavData(isLogin = false))
                } else {
                    Result.failure(Exception(localizedString(R.string.w17_err_code_fmt, "错误码: ${resp.code}", resp.code)))
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 按「播放会话」（优先播放账号，其次主账号）查询 nav，用于决定播放画质/会员状态。
     * 与 [getNavInfo]（始终主账号）不同，这里跟随 [NetworkModule.playbackApi] 的账号归属。
     */
    internal suspend fun getPlaybackNavInfo(): Result<NavData> = withContext(Dispatchers.IO) {
        TokenManager.awaitRestore()
        val accountScope = videoPlaybackAccountScope()
        val result = playbackNavInfoCache.getOrLoad(accountScope) {
            try {
                val resp = NetworkModule.playbackApi().getNavInfo()
                if (accountScope != videoPlaybackAccountScope()) {
                    throw CancellationException("Playback account changed")
                }
                if (resp.code == 0 && resp.data != null) {
                    val checkedRespData = requireNotNull(resp.data)
                    Result.success(checkedRespData)
                } else {
                    if (resp.code == -101) {
                        Result.success(NavData(isLogin = false))
                    } else {
                        Result.failure(Exception(localizedString(R.string.w17_err_code_fmt, "错误码: ${resp.code}", resp.code)))
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        if (accountScope == videoPlaybackAccountScope()) result
        else Result.failure(IllegalStateException(localizedString(R.string.w17_play_acct_sw, "播放账号已切换")))
    }

    suspend fun refreshVipStatusForPreferredQualityIfNeeded(
        isLoggedIn: Boolean,
        cachedIsVip: Boolean,
        storedQuality: Int,
        autoHighestEnabled: Boolean
    ): Boolean {
        if (
            !com.android.purebilibili.core.util.shouldRefreshVipStatusBeforeResolvingDefaultQuality(
                storedQuality = storedQuality,
                autoHighestEnabled = autoHighestEnabled,
                isLoggedIn = isLoggedIn,
                cachedIsVip = cachedIsVip
            )
        ) {
            return cachedIsVip
        }

        // 按播放会话刷新：有独立播放账号时查播放账号的 nav，且不污染主账号 VIP 缓存。
        return getPlaybackNavInfo()
            .getOrNull()
            ?.takeIf { it.isLogin }
            ?.let { navData ->
                val isVip = navData.vip.status == 1
                if (!isUsingDedicatedPlaybackAccount()) {
                    TokenManager.isVipCache = isVip
                }
                com.android.purebilibili.core.util.Logger.d(
                    "VideoRepo",
                    " Refreshed VIP status before quality resolution: cached=$cachedIsVip, refreshed=$isVip, storedQuality=$storedQuality, autoHighest=$autoHighestEnabled, dedicatedPlayback=${isUsingDedicatedPlaybackAccount()}"
                )
                isVip
            }
            ?: cachedIsVip
    }

    suspend fun getCreatorCardStats(mid: Long): Result<CreatorCardStats> = VideoCatalogRepository.getCreatorCardStats(mid)
    fun getCachedCreatorCardStats(mid: Long): CreatorCardStats? = VideoCatalogRepository.getCachedCreatorCardStats(mid)

    suspend fun isVerticalVideo(
        bvid: String,
        aid: Long = 0L,
        minVerticalRatio: Float = 1.0f,
    ): Boolean = withContext(Dispatchers.IO) {
        val normalizedBvid = bvid.trim()
        if (normalizedBvid.isEmpty() && aid <= 0L) return@withContext false
        val threshold = minVerticalRatio.coerceIn(0.8f, 1.5f)
        val baseKey = normalizedBvid.ifEmpty { "av$aid" }
        val cacheKey = if (threshold == 1.0f) baseKey else "$baseKey@r${(threshold * 100f).toInt()}"
        verticalVideoCache[cacheKey]?.let { return@withContext it }
        try {
            val lookup = resolveVideoInfoLookupInput(rawBvid = normalizedBvid, aid = aid)
                ?: return@withContext false
            // 优先走已有详情缓存或轻量的 /x/player/pagelist（只返回分P + dimension），
            // 比 x/web-interface/view 快一个数量级，能让详情页更早拿到横竖屏结论。
            val cachedDimension = SharedContentRepository.cachedDetailInfo(lookup.bvid, lookup.aid)
                ?.dimension
                ?.takeIf { it.width > 0 && it.height > 0 }
            val pageDimension = cachedDimension ?: if (lookup.bvid.isNotEmpty()) {
                pageDimensionRequests.getOrLoad(lookup.bvid) {
                    try {
                        api.getPageList(lookup.bvid)
                            .takeIf { it.code == 0 }
                            ?.data
                            ?.firstOrNull()
                            ?.dimension
                            ?.takeIf { it.width > 0 && it.height > 0 }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                }
            } else {
                null
            }
            val isVertical = if (pageDimension != null) {
                pageDimension.isVerticalAtRatio(threshold)
            } else {
                val info = getVideoInfoOnly(bvid = lookup.bvid, aid = lookup.aid).getOrNull()
                info?.dimension?.isVerticalAtRatio(threshold) == true
            }
            verticalVideoCache.put(cacheKey, isVertical)
            isVertical
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    /**
     * 批量预热横竖屏判定：列表加载完成后调用，把视频的尺寸结论写进缓存。
     * 详情页在转场动画开始前就能命中结论，避免先按横屏渲染再切竖屏。
     * 请求走轻量的 /x/player/pagelist，并限制并发，避免一次刷出上百个请求。
     *
     * 供各列表数据源（首页、搜索、动态、UP 主页、相关推荐…）在拿到列表后调用。
     */
    fun prefetchVerticalFlags(bvids: List<String>) {
        val targets = bvids.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filter { verticalVideoCache[it] == null }
            .distinct()
            .take(VERTICAL_PREFETCH_LIMIT)
            .toList()
        if (targets.isEmpty()) return
        com.android.purebilibili.core.util.Logger.d(
            "VideoRepo",
            "🔍 prefetch vertical flags: ${targets.size} 条，跳过已缓存 ${bvids.size - targets.size} 条"
        )
        verticalPrefetchScope.launch {
            targets.chunked(VERTICAL_PREFETCH_CONCURRENCY).forEach { chunk ->
                if (com.android.purebilibili.core.lifecycle.BackgroundManager.isInBackground) return@launch
                if (com.android.purebilibili.core.lifecycle.ForegroundSettleBudget.isSettling.value) {
                    com.android.purebilibili.core.lifecycle.ForegroundSettleBudget.isSettling.first { !it }
                }
                chunk.map { bvid ->
                    async {
                        com.android.purebilibili.core.util.AppImageLoadPriority.background(
                            com.android.purebilibili.core.util.BackgroundLane.FAR
                        ) {
                            runCatching { isVerticalVideo(bvid) }
                        }
                    }
                }.awaitAll()
            }
        }
    }

    /** VideoItem 列表版本，内部转成 bvid 列表。 */
    fun prefetchVerticalFlagsForVideos(videos: List<VideoItem>) {
        prefetchVerticalFlags(videos.map { it.bvid })
    }

    /** 同步读取已预取的判定结果；尚未预取到时返回 null，由调用方回退到列表自带字段。 */
    fun getCachedVerticalFlag(bvid: String): Boolean? =
        verticalVideoCache[bvid.trim()]

    fun updateCachedVerticalFlag(bvid: String, isVertical: Boolean) {
        val key = bvid.trim()
        if (key.isEmpty()) return
        verticalVideoCache.put(key, isVertical)
    }

    // [修复] 添加 aid 参数支持，修复移动端推荐流视频播放失败问题
    suspend fun getVideoDetails(
        bvid: String,
        aid: Long = 0,
        requestedCid: Long = 0L,
        targetQuality: Int? = null,
        audioLang: String? = null
    ): Result<Pair<ViewInfo, PlayUrlData>> = withContext(Dispatchers.IO) {
        try {
            val info = getVideoInfoOnly(bvid, aid, requestedCid).getOrThrow()
            val playData = getInitialPlayUrlData(
                bvid = info.bvid,
                cid = info.cid,
                targetQuality = targetQuality,
                audioLang = audioLang
            ) ?: error(localizedString(R.string.w10b_play_url_unavailable, "无法获取播放地址"))
            Result.success(info to playData)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    // [新增] 获取 AI 视频总结
    suspend fun getAiSummary(bvid: String, cid: Long, upMid: Long): Result<AiSummaryResponse> = withContext(Dispatchers.IO) {
        ensurePlaybackBuvid()
        logAiSummaryPreflight(
            bvid = bvid,
            cid = cid,
            upMid = upMid
        )

        try {
            val (imgKey, subKey) = getWbiKeys()
            val params = buildAiSummaryParams(
                bvid = bvid,
                cid = cid,
                upMid = upMid
            )
            val signedParams = WbiUtils.sign(params, imgKey, subKey)

            com.android.purebilibili.core.util.Logger.d(
                "VideoRepo",
                "🤖 AI Summary request: bvid=$bvid cid=$cid upMidPresent=${upMid > 0L}"
            )
            val response = api.getAiConclusion(signedParams)
            val diagnosis = diagnoseAiSummaryResponse(response)
            logAiSummaryResponse(
                bvid = bvid,
                cid = cid,
                diagnosis = diagnosis,
                hasModelResult = response.data?.modelResult != null,
                summaryLength = response.data?.modelResult?.summary?.length ?: 0,
                outlineCount = response.data?.modelResult?.outline?.size ?: 0
            )

            Result.success(response)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val diagnosis = diagnoseAiSummaryFailure(e)
            com.android.purebilibili.core.util.Logger.w(
                "VideoRepo",
                "🤖 AI Summary request failed: bvid=$bvid cid=$cid status=${diagnosis.status} reason=${diagnosis.reason} retryable=${diagnosis.shouldRetryRequest}"
            )
            Result.failure(e)
        }
    }

    private fun buildAiSummaryParams(
        bvid: String,
        cid: Long,
        upMid: Long
    ): Map<String, String> {
        val params = linkedMapOf(
            "bvid" to bvid,
            "cid" to cid.toString()
        )
        if (upMid > 0L) {
            params["up_mid"] = upMid.toString()
        }
        return params
    }

    private fun logAiSummaryPreflight(
        bvid: String,
        cid: Long,
        upMid: Long
    ) {
        val hasSess = !TokenManager.sessDataCache.isNullOrEmpty()
        val hasCsrf = !TokenManager.csrfCache.isNullOrEmpty()
        val hasBuvid = !TokenManager.buvid3Cache.isNullOrEmpty()
        val hasAccessToken = !TokenManager.accessTokenCache.isNullOrEmpty()
        com.android.purebilibili.core.util.Logger.i(
            "VideoRepo",
            "🤖 AI Summary preflight: bvid=$bvid cid=$cid upMidPresent=${upMid > 0L} hasSess=$hasSess hasCsrf=$hasCsrf hasBuvid=$hasBuvid hasAccessToken=$hasAccessToken"
        )
    }

    private fun logAiSummaryResponse(
        bvid: String,
        cid: Long,
        diagnosis: AiSummaryFetchDiagnosis,
        hasModelResult: Boolean,
        summaryLength: Int,
        outlineCount: Int
    ) {
        com.android.purebilibili.core.util.Logger.i(
            "VideoRepo",
            "🤖 AI Summary response: bvid=$bvid cid=$cid status=${diagnosis.status} reason=${diagnosis.reason} rootCode=${diagnosis.rootCode} dataCode=${diagnosis.dataCode} stid=${diagnosis.stid ?: ""} hasModelResult=$hasModelResult summaryLength=$summaryLength outlineCount=$outlineCount retryLater=${diagnosis.shouldRetryLater}"
        )
    }

    /** 取流复用启动恢复的持久密钥及并发刷新，避免另开 nav 请求和串行重试。 */
    private suspend fun getWbiKeys(): Pair<String, String> = WbiKeyManager.getWbiKeys().getOrThrow()

    private suspend fun getCoalescedPlayUrlData(
        bvid: String,
        cid: Long,
        qn: Int,
        audioLang: String?,
        retainOriginalUrls: Boolean,
        requestKind: PlayUrlRequestKind,
    ): PlayUrlData? = withContext(Dispatchers.IO) {
        val normalizedBvid = bvid.trim()
        if (normalizedBvid.isEmpty() || cid <= 0L) return@withContext null
        TokenManager.awaitRestore()
        val accountScope = videoPlaybackAccountScope()
        val key = PlayUrlRequestKey(
            accountScope = accountScope,
            bvid = normalizedBvid,
            cid = cid,
            qn = qn,
            audioLang = audioLang,
            retainOriginalUrls = retainOriginalUrls,
            requestKind = requestKind,
        )
        val result = playUrlRequests.getOrLoad(key) {
            val fetched = fetchPlaybackUrl(
                bvid = normalizedBvid,
                cid = cid,
                targetQn = qn,
                audioLang = audioLang,
                requestKind = requestKind,
            ) ?: return@getOrLoad null
            if (accountScope != videoPlaybackAccountScope()) {
                throw CancellationException("Playback account changed")
            }
            fetched.data.withPreferredCdnTracks(retainOriginalUrls)
        }
        if (accountScope != videoPlaybackAccountScope()) {
            throw CancellationException("Playback account changed")
        }
        result
    }

    suspend fun getPlayUrlData(
        bvid: String,
        cid: Long,
        qn: Int,
        audioLang: String? = null,
        retainOriginalUrls: Boolean = false,
    ): PlayUrlData? = getCoalescedPlayUrlData(
        bvid = bvid,
        cid = cid,
        qn = qn,
        audioLang = audioLang,
        retainOriginalUrls = retainOriginalUrls,
        requestKind = PlayUrlRequestKind.EXPLICIT,
    )

    /**
     * 下载场景专用的播放地址查询。
     *
     * 下载只是要一份「当前账号可用的画质列表」，并不要求精确切到某个画质；
     * 用 EXPLICIT 会把「请求 8K、服务端只能给 4K」当成失败返回 null，导致
     * 离线缓存直接报「无法获取视频下载画质」。这里用 INITIAL 的宽松判定：
     * 只要服务端返回了可播放的流就接受，降级由下载对话框列出实际可用画质。
     */
    suspend fun getPlayUrlDataForDownload(
        bvid: String,
        cid: Long,
        qn: Int = 127,
        audioLang: String? = null
    ): PlayUrlData? = getCoalescedPlayUrlData(
        bvid = bvid,
        cid = cid,
        qn = qn,
        audioLang = audioLang,
        retainOriginalUrls = true,
        requestKind = PlayUrlRequestKind.INITIAL,
    )

    /**
     * Fetch a playable stream while moving between parts of the same video.
     *
     * Unlike a user-requested quality change, a part transition may fall back when the target
     * part does not expose the quality that was playing in the previous part.
     */
    suspend fun getPlayUrlDataForPlaybackTransition(
        bvid: String,
        cid: Long,
        qn: Int,
        audioLang: String? = null
    ): PlayUrlData? = withContext(Dispatchers.IO) {
        getInitialPlayUrlData(bvid, cid, targetQuality = qn, audioLang = audioLang)
            ?.withPreferredCdnTracks()
    }

    /** 自动升级复用当前播放账号的精确画质查询。 */
    suspend fun getExactPremiumPlayUrl(
        bvid: String,
        cid: Long,
        targetQn: Int,
        audioLang: String? = null
    ): PlayUrlData? {
        if (targetQn !in setOf(125, 126, 127, 129) || isAppApiCoolingDown()) return null
        return try {
            getPlayUrlData(bvid, cid, targetQn, audioLang)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            com.android.purebilibili.core.util.Logger.w("VideoRepo", " Exact quality lookup failed: ${error.message}")
            null
        }
    }

    /**
     * 把 DASH 轨的地址过一次选线。
     *
     * 这些入口（画质升级、听视频、Story、下载兜底、分 P 切换）都是独立 fetch 的，
     * 不经过播放器的 applyPlaybackCdnPreference，B 站下发 PCDN 地址时会解析失败，
     * 表现为「播放地址未应用」或直接卡住。
     */
    internal fun PlayUrlData.withPreferredCdnTracks(retainOriginalUrls: Boolean = false): PlayUrlData {
        val dash = dash ?: return this
        return copy(
            dash = dash.copy(
                video = dash.video.map { track ->
                    val preferred = track.getValidUrl()
                    track.copy(
                        baseUrl = preferred,
                        backupUrl = retainReplacedCdnUrl(retainOriginalUrls, track.baseUrl, preferred, track.backupUrl),
                    )
                },
                audio = dash.audio?.map { rewriteDashAudioCdnTrack(it, retainOriginalUrls) },
                dolby = dash.dolby?.let { dolby ->
                    dolby.copy(audio = dolby.audio?.map { rewriteDashAudioCdnTrack(it, retainOriginalUrls) })
                },
                flac = dash.flac?.let { flac ->
                    flac.copy(audio = flac.audio?.let { rewriteDashAudioCdnTrack(it, retainOriginalUrls) })
                },
            )
        )
    }

    private fun rewriteDashAudioCdnTrack(track: DashAudio, retainOriginalUrls: Boolean): DashAudio {
        val preferred = track.getValidUrl()
        return track.copy(
            baseUrl = preferred,
            backupUrl = retainReplacedCdnUrl(retainOriginalUrls, track.baseUrl, preferred, track.backupUrl),
        )
    }

    private fun retainReplacedCdnUrl(
        retainOriginalUrls: Boolean,
        original: String,
        preferred: String,
        backups: List<String>?,
    ): List<String>? =
        if ((retainOriginalUrls || isBiliMcdnTfResource(original)) && original.isNotBlank() && original != preferred) {
            (backups.orEmpty() + original).distinct()
        } else {
            backups
        }

    suspend fun getTvCastPlayData(
        aid: Long,
        cid: Long,
        qn: Int,
        epId: Long = 0L,
        isBangumi: Boolean = epId > 0L,
    ): PlayUrlData? = withContext(Dispatchers.IO) {
        val targetObjectId = if (isBangumi && epId > 0L) epId else aid
        if (targetObjectId <= 0L || cid <= 0L) return@withContext null

        try {
            val tokenPlatform = playbackAccessTokenPlatform()
            val params = buildTvCastPlayUrlParams(
                aid = aid,
                cid = cid,
                qn = qn,
                accessToken = playbackAccessToken(),
                epId = epId,
                isBangumi = isBangumi,
                tokenPlatform = tokenPlatform,
            )
            val signedParams = when (tokenPlatform) {
                TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID -> AppSignUtils.signForAndroidApi(params)
                TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID_HD -> AppSignUtils.signForAndroidHdLogin(params)
                else -> AppSignUtils.signForTvLogin(params)
            }
            val response = NetworkModule.playbackApi().getTvPlayUrl(signedParams)
            if (response.code != 0) {
                com.android.purebilibili.core.util.Logger.w(
                    "VideoRepo",
                    " tvPlayUrl failed: code=${response.code}, msg=${response.message}"
                )
                return@withContext null
            }
            response.data
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            com.android.purebilibili.core.util.Logger.w("VideoRepo", " tvPlayUrl exception: ${e.message}")
            null
        }
    }

    suspend fun getTvCastPlayUrl(
        aid: Long,
        cid: Long,
        qn: Int
    ): String? = extractTvCastPlayableUrl(getTvCastPlayData(aid, cid, qn))


    private class EmptyPlayUrlPayloadException(val riskControl: Boolean) :
        IllegalStateException(if (riskControl) localizedString(R.string.w17_playurl_captcha, "播放接口需要安全校验，请稍后重试") else localizedString(R.string.w17_playurl_no_url, "播放接口未返回可用地址，请稍后重试"))

    private data class PlayUrlFetchResult(
        val data: PlayUrlData,
        val source: PlayUrlSource
    )

    //  [v2 优化] 核心播放地址获取逻辑 - 根据登录状态区分策略
    private suspend fun fetchPlaybackUrl(
        bvid: String,
        cid: Long,
        targetQn: Int,
        audioLang: String? = null,
        requestKind: PlayUrlRequestKind
    ): PlayUrlFetchResult? {
        if (targetQn == 129 && requestKind == PlayUrlRequestKind.EXPLICIT) {
            val scope = videoPlaybackAccountScope()
            if (isAppApiCoolingDown(currentScope = scope)) return null
            val token = playbackAccessToken()?.takeIf(String::isNotBlank) ?: return null
            val response = PlaybackStreamDataSource.appPlayUrl(
                bvid, cid, targetQn, token, playbackAccessTokenPlatform(), audioLang,
            )
            if (scope != videoPlaybackAccountScope()) throw CancellationException("Playback account changed")
            if (isPlayUrlRiskControlResponse(response.code, !response.data?.vVoucher.isNullOrBlank())) {
                recordPlayUrlRiskCooldown(currentScope = scope)
                throw EmptyPlayUrlPayloadException(riskControl = true)
            }
            val data = response.data ?: return null
            if (response.code != 0 || !hasExactPlayableRequestedTrack(targetQn, data.dash?.video.orEmpty())) return null
            return PlayUrlFetchResult(data, PlayUrlSource.APP)
        }
        // 激活属于尽力完成的设备预热，超时后沿用当前账号已有 Cookie 取流。
        // 不让预热请求或其互斥锁耗尽整个播放地址加载时限。
        kotlinx.coroutines.withTimeoutOrNull(1_000L) { ensurePlaybackBuvid() }

        val isLoggedIn = resolveVideoPlaybackAuthState(
            hasSessionCookie = hasPlaybackSessionCookie(),
            hasAccessToken = !playbackAccessToken().isNullOrEmpty()
        )
        com.android.purebilibili.core.util.Logger.d("VideoRepo", " fetchPlaybackUrl: bvid=$bvid, isLoggedIn=$isLoggedIn, targetQn=$targetQn, audioLang=$audioLang")

        return fetchWebPlayback(bvid, cid, targetQn, audioLang, requestKind)
    }

    private fun hasPlayableStreams(data: PlayUrlData?): Boolean {
        if (data == null) return false
        return !data.durl.isNullOrEmpty() || !data.dash?.video.isNullOrEmpty()
    }

    // 普通播放只请求当前账号的 Web/WBI 地址，失败交给调用方展示，不切换鉴权来源。
    private suspend fun fetchWebPlayback(
        bvid: String,
        cid: Long,
        targetQn: Int,
        audioLang: String? = null,
        requestKind: PlayUrlRequestKind
    ): PlayUrlFetchResult? {
        val payload = fetchPlayUrlWithWbiInternal(bvid, cid, targetQn, audioLang) ?: return null
        val dashIds = payload.playableVideoQualityIds()
        if (!shouldAcceptAppApiResultForTargetQuality(requestKind, targetQn, payload.quality, dashIds)) {
            com.android.purebilibili.core.util.Logger.w(
                "VideoRepo", " Requested track unavailable: requested=$targetQn returned=${payload.quality} playable=$dashIds"
            )
            return null
        }
        return PlayUrlFetchResult(payload, PlayUrlSource.DASH)
    }

    /**
     * [新增] 获取预览视频地址 (简单 MP4 URL)
     * 用于首页长按预览播放，优先尝试获取低画质 MP4
     */
    suspend fun getPreviewVideoUrl(bvid: String, cid: Long): String? {
        if (bvid.isBlank()) return null
        // Recommendation cards may omit cid. Resolve it without entering the
        // full player or creating a playback/history session.
        val resolvedCid = if (cid > 0L) cid else getVideoInfoOnly(bvid).getOrThrow().cid
        if (resolvedCid <= 0L) return null
        val data = fetchAsGuestFallback(bvid, resolvedCid, qualities = listOf(16, 32))
        return data?.durl?.firstOrNull()?.getValidUrl()?.takeIf { it.isNotBlank() }
    }
    
    //  [新增] 以游客身份获取视频（忽略登录凭证）
    //  [修复] 使用 guestApi 确保不携带 SESSDATA/bili_jct
    private suspend fun fetchAsGuestFallback(
        bvid: String,
        cid: Long,
        qualities: List<Int> = buildGuestFallbackQualities(),
    ): PlayUrlData? {
        try {
            com.android.purebilibili.core.util.Logger.d("VideoRepo", " fetchAsGuestFallback: bvid=$bvid, cid=$cid (using guestApi)")
            
            // ✅ 使用 guestApi - 不携带登录凭证
            val guestApi = NetworkModule.guestApi

            for (guestQn in qualities) {
                val legacyResult = guestApi.getPlayUrlLegacy(
                    bvid = bvid,
                    cid = cid,
                    qn = guestQn,
                    fnval = 1, // MP4 格式
                    platform = "html5", // HTML5 平台
                    highQuality = if (guestQn >= 64) 1 else 0
                )

                if (legacyResult.code == 0 && legacyResult.data != null) {
                    val checkedLegacyResultData = requireNotNull(legacyResult.data)
                    val data = checkedLegacyResultData
                    if (!data.durl.isNullOrEmpty()) {
                        com.android.purebilibili.core.util.Logger.d(
                            "VideoRepo",
                            " Guest fallback (Legacy ${guestQn}p) success: actual=${data.quality}"
                        )
                        return data
                    }
                } else {
                    com.android.purebilibili.core.util.Logger.d(
                        "VideoRepo",
                        " Guest fallback ${guestQn}p failed: code=${legacyResult.code}"
                    )
                }
            }
            
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            android.util.Log.w("VideoRepo", "Guest fallback failed: ${e.message}")
        }
        
        return null
    }
    
    //  内部方法：单次请求播放地址 (使用 fnval=4048 获取全部 DASH 流)
    private suspend fun fetchPlayUrlWithWbiInternal(bvid: String, cid: Long, qn: Int, audioLang: String? = null): PlayUrlData? {
        com.android.purebilibili.core.util.Logger.d("VideoRepo", "fetchPlayUrlWithWbiInternal: bvid=$bvid, cid=$cid, qn=$qn, audioLang=$audioLang")
        
        //  使用缓存的 Keys
        if (isAppApiCoolingDown()) {
            throw IllegalStateException(localizedString(R.string.w17_playurl_cool, "播放接口安全校验冷却中，请稍后重试"))
        }
        val (imgKey, subKey) = getWbiKeys()
        val isLoggedIn = resolveVideoPlaybackAuthState(
            hasSessionCookie = hasPlaybackSessionCookie(),
            hasAccessToken = !playbackAccessToken().isNullOrEmpty()
        )
        val params = buildPlayUrlWbiBaseParams(
            bvid = bvid,
            cid = cid,
            qn = qn,
            audioLang = audioLang,
            tryLook = shouldRequestPlayUrlTryLook(
                isLoggedIn = isLoggedIn,
                auto1080pEnabled = true
            )
        )

        val signedParams = WbiUtils.sign(params, imgKey, subKey)
        val transportTrace = com.android.purebilibili.core.network.PlaybackTransportTrace()
        val accountScope = videoPlaybackAccountScope()
        val response = try {
            NetworkModule.playbackApi().getPlayUrl(signedParams, transportTrace)
        } finally {
            if (kotlinx.coroutines.currentCoroutineContext().isActive && accountScope == videoPlaybackAccountScope()) {
                com.android.purebilibili.core.network.PlaybackApiTransportDiagnostics.record(
                    bvid, cid, accountScope, transportTrace.snapshot,
                )
            }
        }
        
        com.android.purebilibili.core.util.Logger.d("VideoRepo", " PlayUrl response: code=${response.code}, requestedQn=$qn, returnedQuality=${response.data?.quality}")
        com.android.purebilibili.core.util.Logger.d("VideoRepo", " accept_quality=${response.data?.accept_quality}, accept_description=${response.data?.accept_description}")
        //  [调试] 输出 DASH 视频流 ID 列表
        val dashIds = response.data?.dash?.video?.map { it.id }?.distinct()?.sortedDescending()
        com.android.purebilibili.core.util.Logger.d("VideoRepo", " DASH video IDs: $dashIds")
        
        val hasVoucher = !response.data?.vVoucher.isNullOrBlank()
        if (isPlayUrlRiskControlResponse(response.code, hasVoucher)) {
            recordPlayUrlRiskCooldown()
            com.android.purebilibili.core.util.Logger.w(
                "VideoRepo",
                " PlayUrl risk response: code=${response.code}, requestedQn=$qn, hasVoucher=$hasVoucher"
            )
            throw EmptyPlayUrlPayloadException(riskControl = true)
        }
        if (response.code == 0) {
            val payload = response.data
            if (hasPlayableStreams(payload)) {
                return payload
            }
            com.android.purebilibili.core.util.Logger.w(
                "VideoRepo",
                " PlayUrl success but empty payload: requestedQn=$qn, returnedQuality=${payload?.quality}, dashIds=$dashIds, " +
                    "hasData=${payload != null}, hasVoucher=$hasVoucher, hasSess=$isLoggedIn, " +
                    "hasAccessToken=${!playbackAccessToken().isNullOrBlank()}, webRequest=true"
            )
            throw EmptyPlayUrlPayloadException(riskControl = false)
        }
        
        //  [优化] API 返回错误码分类处理，提供更明确的错误信息
        val errorMessage = classifyPlayUrlError(response.code, response.message)
        android.util.Log.e("VideoRepo", " PlayUrl API error: code=${response.code}, message=${response.message}, classified=$errorMessage")
        // 对于不可重试的错误，抛出明确异常
        if (response.code in listOf(-404, -403, -10403, -62002)) {
            throw Exception(errorMessage)
        }
        return null
    }
    
    fun init(context: android.content.Context) {
        AppScope.ioScope.launch {
            val feedSources = SettingsManager.getFeedSourcesSync(context)
            // 仅包含手机端推荐流时预热设备激活，避免纯网页/PC 端冷启动阻塞首页请求。
            if (shouldPrimeBuvidForHomePreload(feedSources)) {
                ensurePlaybackBuvid()
            }
            // 使用共享 WbiKeyManager（磁盘恢复已在启动任务中完成），避免再走私有 nav 链路。
            WbiKeyManager.getWbiKeys()
        }
    }

    /**
     * 获取视频预览图数据 (Videoshot API)
     * 
     * 用于进度条拖动时显示视频缩略图预览
     * @param bvid 视频 BV 号
     * @param cid 视频 CID
     * @return VideoshotData 或 null（如果获取失败）
     */
    suspend fun getVideoshot(bvid: String, cid: Long): VideoshotData? = withContext(Dispatchers.IO) {
        try {
            com.android.purebilibili.core.util.Logger.d("VideoRepo", "🖼️ getVideoshot: bvid=$bvid, cid=$cid")
            val response = api.getVideoshot(bvid = bvid, cid = cid)
            if (response.code == 0 && response.data != null && requireNotNull(response.data).isValid) {
                val checkedResponseData = requireNotNull(response.data)
                com.android.purebilibili.core.util.Logger.d("VideoRepo", "🖼️ Videoshot success: ${checkedResponseData.image.size} images, ${checkedResponseData.index.size} frames")
                checkedResponseData
            } else {
                com.android.purebilibili.core.util.Logger.d("VideoRepo", "🖼️ Videoshot failed: code=${response.code}")
                null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            android.util.Log.w("VideoRepo", "🖼️ Videoshot exception: ${e.message}")
            null
        }
    }

    // [修复] 获取播放器信息 (BGM/ViewPoints/Etc) — WBI 签名
    suspend fun getPlayerInfo(bvid: String, cid: Long): Result<PlayerInfoData> =
        SubtitleContentRepository.playerInfo(bvid, cid)

    suspend fun getPbpProgressData(
        bvid: String,
        cid: Long,
        aid: Long = 0L
    ): Result<PbpProgressData> = withContext(Dispatchers.IO) {
        try {
            if (cid <= 0L) {
                return@withContext Result.failure(
                    IllegalArgumentException("PBP cid invalid: $cid")
                )
            }
            val body = api.getPbpData(
                cid = cid,
                bvid = bvid.takeIf { it.isNotBlank() },
                aid = aid.takeIf { it > 0L }
            )
            Result.success(parsePbpProgressData(body.string()))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 本地弹幕密度曲线：拉取全部分段弹幕，按秒桶计数并归一化。
     * 官方 pbp 接口（bvc.bilivideo.com/pbp/data）已 404，此为兜底数据源，
     * 输出结构与 pbp 对齐（秒桶计数，由渲染层归一化），渲染层无需感知差异。
     */
    suspend fun getDanmakuDensityProgressData(
        cid: Long,
        durationSeconds: Long,
    ): Result<PbpProgressData> = withContext(Dispatchers.IO) {
        try {
            if (cid <= 0L || durationSeconds <= 0L) {
                return@withContext Result.failure(
                    IllegalArgumentException("弹幕密度曲线参数无效: cid=$cid duration=${durationSeconds}s")
                )
            }
            val stepSeconds = (durationSeconds / 240).coerceIn(2L, 10L).toInt()
            val segments = DanmakuRepository.getDanmakuSegments(
                cid = cid,
                durationMs = durationSeconds * 1000L
            )
            if (segments.isEmpty()) {
                return@withContext Result.failure(IllegalStateException(localizedString(R.string.w17_dm_seg_empty, "弹幕分段为空")))
            }
            val parsed = com.android.purebilibili.danmaku.parser.DanmakuParser.parseProtobuf(segments)
            if (parsed.serverDisabled) {
                return@withContext Result.failure(IllegalStateException(localizedString(R.string.w17_dm_closed_by_up, "UP主已关闭该视频弹幕")))
            }
            val values = buildDanmakuDensityValues(
                positionsMs = parsed.standardList.map { it.showAtTime },
                durationSeconds = durationSeconds,
                stepSeconds = stepSeconds
            )
            if (values.all { it == 0f }) {
                return@withContext Result.failure(IllegalStateException(localizedString(R.string.w17_dm_zero_density, "该视频弹幕密度为零")))
            }
            Result.success(PbpProgressData(stepSeconds = stepSeconds, values = values))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getSubtitleCues(subtitleUrl: String, bvid: String, cid: Long, subtitleId: Long = 0L,
        subtitleIdStr: String = "", subtitleLan: String = ""): Result<List<SubtitleCue>> =
        SubtitleContentRepository.cues(subtitleUrl, bvid, cid, subtitleId, subtitleIdStr, subtitleLan)

    suspend fun getInteractEdgeInfo(
        bvid: String,
        graphVersion: Long,
        edgeId: Long? = null
    ): Result<InteractEdgeInfoData> = withContext(Dispatchers.IO) {
        try {
            val response = api.getInteractEdgeInfo(bvid = bvid, graphVersion = graphVersion, edgeId = edgeId)
            if (response.code == 0 && response.data != null) {
                val checkedResponseData = requireNotNull(response.data)
                Result.success(checkedResponseData)
            } else {
                Result.failure(Exception(response.message.ifBlank { localizedString(R.string.w17_stein_fail_fmt, "互动分支信息加载失败(${response.code})", response.code) }))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getRelatedVideos(bvid: String): List<RelatedVideo> =
        filterRelatedVideoTags(VideoCatalogRepository.getRelatedVideos(bvid)).also { related ->
            // 相关推荐里常混有竖屏视频，提前预热判定，点击时不必等详情页接口。
            prefetchVerticalFlags(related.map { it.bvid })
        }

    suspend fun getRelatedVideosResult(bvid: String): Result<List<RelatedVideo>> =
        VideoCatalogRepository.getRelatedVideosResult(bvid).also { result ->
            // 详情页实际走这个入口加载相关推荐，同样要预热，否则点击相关视频仍会先铺横屏。
            prefetchVerticalFlags(result.getOrNull().orEmpty().map { it.bvid })
        }

    suspend fun getCachedRelatedVideosResult(bvid: String): Result<List<RelatedVideo>>? =
        VideoCatalogRepository.getCachedRelatedVideosResult(bvid)

    private suspend fun filterRelatedVideoTags(videos: List<RelatedVideo>): List<RelatedVideo> =
        com.android.purebilibili.feature.plugin.filterVideoTagMatches(
            videos,
            bvid = { it.bvid },
            asVideoItem = { it.toVideoItem() },
        )


    //  [新增] API 错误码分类，提供用户友好的错误提示
    private fun classifyPlayUrlError(code: Int, message: String?): String {
        return when (code) {
            -404 -> localizedString(R.string.w17_err_vid_deleted, "视频不存在或已被删除")
            -403 -> localizedString(R.string.w17_vid_unavail, "视频暂不可用")
            -10403 -> {
                when {
                    message?.contains("地区") == true -> "该视频在当前地区不可用"
                    message?.contains(localizedString(R.string.w10v_vip_short, "会员")) == true || message?.contains("vip") == true -> localizedString(R.string.w17_need_vip_watch, "需要大会员才能观看")
                    else -> localizedString(R.string.w17_need_special_perm, "视频需要特殊权限才能观看")
                }
            }
            -62002 -> localizedString(R.string.w17_vid_private, "视频已设为私密")
            -62004 -> localizedString(R.string.w17_vid_reviewing, "视频正在审核中")
            -62012 -> localizedString(R.string.w17_vid_taken_down, "视频已下架")
            87008 -> localizedString(R.string.w17_vid_charging_excl, "当前视频可能是专属视频，可能需包月充电观看")
            -400 -> "请求参数错误"
            -101 -> localizedString(R.string.w11_please_login_full, "未登录，请先登录")
            -352 -> "请求频率过高，请稍后再试"
            else -> localizedString(R.string.w17_playurl_err_code_fmt, "获取播放地址失败 (错误码: $code)", code)
        }
    }
}
