// 文件路径: feature/plugin/SponsorFeedBadge.kt
package com.android.purebilibili.feature.plugin

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.ui.components.LocalListAuxiliaryWorkAllowed
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.repository.SponsorBlockRepository
import com.android.purebilibili.feature.home.components.cards.LocalHomeCardAuxiliaryWorkAllowed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 本地库或当前社区服务器存在恰饭片段时显示。 */
internal const val SPONSOR_FEED_BADGE_LABEL = "恰饭"

internal fun resolveSponsorFeedBadgeLabel(segments: List<SponsorSegment>): String? {
    return if (segments.any { it.category == SponsorCategory.SPONSOR }) {
        SPONSOR_FEED_BADGE_LABEL
    } else {
        null
    }
}

/**
 * 列表恰饭角标的进程内缓存：列表页同屏可能同时出现同一 bvid 的主卡与转发卡，
 * 且空结果（非恰饭）占绝大多数，需要比播放页片段缓存更长的 TTL 避免滚动往返反复请求。
 */
internal object SponsorFeedBadgeStore {
    private const val CACHE_LIMIT = 256
    private const val CACHE_TTL_MS = 30 * 60 * 1000L

    internal data class CachedFeedBadge(val label: String?, val expiresAtMs: Long)

    internal data class ActiveGateConfig(
        val config: SponsorBlockFeedBadgeConfig,
        val localRevision: Int?,
    )

    private data class RemoteBadgeKey(val bvid: String, val serverBaseUrl: String)

    private val cache = LinkedHashMap<RemoteBadgeKey, CachedFeedBadge>()
    // Optional badges are serialized. Waiting callers recheck the cache after acquiring
    // the permit; cancellation leaves no independent request or stale in-flight owner.
    private val requests = Mutex()

    @Volatile
    private var sharedGate: StateFlow<ActiveGateConfig?>? = null

    /**
     * 全应用共享单一插件与配置监听流，避免列表每张视频卡片各自新建 `combine` 与 DataStore 订阅。
     */
    fun observeActiveGate(context: Context): StateFlow<ActiveGateConfig?> {
        sharedGate?.let { return it }
        return synchronized(this) {
            sharedGate?.let { return@synchronized it }
            val appContext = context.applicationContext
            combine(
                PluginManager.pluginsFlow.map { plugins ->
                    plugins.any { it.plugin.id == BuiltinPluginIds.SPONSOR_BLOCK && it.enabled }
                }.distinctUntilChanged(),
                sponsorBlockFeedBadgeConfigFlow(appContext),
                LocalSponsorStore.revision,
            ) { pluginEnabled, config, revision ->
                if (!pluginEnabled || !config.enabled) null
                else ActiveGateConfig(
                    config = config,
                    localRevision = revision.takeUnless {
                        config.dataSourceMode == SponsorBlockDataSourceMode.REMOTE_ONLY
                    },
                )
            }.distinctUntilChanged().stateIn(
                scope = AppScope.ioScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = null,
            ).also { sharedGate = it }
        }
    }

    internal fun peekCachedRemoteBadge(bvid: String, config: SponsorBlockFeedBadgeConfig): CachedFeedBadge? {
        if (config.dataSourceMode != SponsorBlockDataSourceMode.REMOTE_ONLY) return null
        return cachedBadge(RemoteBadgeKey(bvid, config.serverBaseUrl))
    }

    private fun cachedBadge(key: RemoteBadgeKey): CachedFeedBadge? = synchronized(cache) {
        cache[key]?.takeIf { it.expiresAtMs > android.os.SystemClock.elapsedRealtime() }?.also {
            cache.remove(key)
            cache[key] = it
        }
    }

    suspend fun badgeLabel(context: Context, bvid: String, config: SponsorBlockFeedBadgeConfig): String? {
        if (config.dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY) {
            val key = RemoteBadgeKey(bvid, config.serverBaseUrl)
            val remote = try {
                val cached = cachedBadge(key)
                if (cached != null) cached.label else requests.withLock {
                    val latest = cachedBadge(key)
                    if (latest != null) latest.label else queryRemoteBadgeLabel(key)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("SponsorFeedBadge", "查询社区恰饭角标失败: ${error.message}")
                null
            }
            if (remote != null || config.dataSourceMode == SponsorBlockDataSourceMode.REMOTE_ONLY) return remote
        }
        return SPONSOR_FEED_BADGE_LABEL.takeIf { LocalSponsorStore.hasLocalSponsorBadge(context, bvid) }
    }

    private suspend fun queryRemoteBadgeLabel(key: RemoteBadgeKey): String? {
        val label = resolveSponsorFeedBadgeLabel(
            SponsorBlockRepository.loadSegments(
                bvid = key.bvid,
                categories = listOf(SponsorCategory.SPONSOR),
                baseUrl = key.serverBaseUrl,
            )
        )
        currentCoroutineContext().ensureActive()
        synchronized(cache) {
            cache[key] = CachedFeedBadge(label, android.os.SystemClock.elapsedRealtime() + CACHE_TTL_MS)
            while (cache.size > CACHE_LIMIT) {
                cache.remove(cache.keys.first())
            }
        }
        return label
    }

    fun clearCache() {
        synchronized(cache) {
            cache.clear()
        }
    }
}

// 宿主只传递 State，开关变动仅通知读取它的卡片。
internal val LocalSponsorFeedBadgeGate =
    compositionLocalOf<State<SponsorFeedBadgeStore.ActiveGateConfig?>?> { null }

@Composable
internal fun rememberSponsorFeedBadgeGate(): State<SponsorFeedBadgeStore.ActiveGateConfig?> {
    val context = LocalContext.current
    return remember(context) { SponsorFeedBadgeStore.observeActiveGate(context) }
        .collectAsStateWithLifecycle()
}

/**
 * 视频卡片按 bvid 获取角标。关闭空降助手或列表标记时，不启动卡片级查询。
 */
@Composable
internal fun rememberSponsorFeedBadgeLabel(bvid: String): String? {
    if (!bvid.startsWith("BV")) return null
    val gateState = LocalSponsorFeedBadgeGate.current ?: rememberSponsorFeedBadgeGate()
    val gate = gateState.value ?: return null
    val context = LocalContext.current
    val cachedRemote = remember(bvid, gate) {
        SponsorFeedBadgeStore.peekCachedRemoteBadge(bvid, gate.config)
    }
    if (cachedRemote != null) return cachedRemote.label
    val visualWorkActive = rememberVisualWorkActive()
    val pageImageLoadingAllowed = LocalPageImageLoadingAllowed.current
    val listAuxiliaryWorkAllowed = LocalListAuxiliaryWorkAllowed.current
    val homeCardAuxiliaryWorkAllowed = LocalHomeCardAuxiliaryWorkAllowed.current
    val latestBaseAllowed = rememberUpdatedState(visualWorkActive && pageImageLoadingAllowed)
    return key(bvid) {
        produceState<String?>(
            initialValue = null,
            bvid,
            gate,
            listAuxiliaryWorkAllowed,
            homeCardAuxiliaryWorkAllowed,
        ) {
            snapshotFlow {
                latestBaseAllowed.value &&
                    listAuxiliaryWorkAllowed.value &&
                    homeCardAuxiliaryWorkAllowed.value
            }
                .distinctUntilChanged()
                .collectLatest { allowed ->
                    if (!allowed) return@collectLatest
                    delay(180L)
                    value = SponsorFeedBadgeStore.badgeLabel(context, bvid, gate.config)
                }
        }.value
    }
}
