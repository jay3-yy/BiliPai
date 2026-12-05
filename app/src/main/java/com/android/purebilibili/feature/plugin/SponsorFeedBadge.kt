// 文件路径: feature/plugin/SponsorFeedBadge.kt
package com.android.purebilibili.feature.plugin

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.repository.SponsorBlockRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import com.android.purebilibili.core.ui.components.LocalListAuxiliaryWorkAllowed
import com.android.purebilibili.feature.home.components.cards.LocalHomeCardAuxiliaryWorkAllowed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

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

    private data class CachedFeedBadge(val label: String?, val expiresAtMs: Long)

    private data class RemoteBadgeKey(val bvid: String, val serverBaseUrl: String)

    private val cache = LinkedHashMap<RemoteBadgeKey, CachedFeedBadge>()
    // Optional badges are serialized. Waiting callers recheck the cache after acquiring
    // the permit; cancellation leaves no independent request or stale in-flight owner.
    private val requests = Mutex()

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
}

/**
 * 动态与 UP 主页列表卡的恰饭角标状态：未知与真实非恰饭都返回 null（不显示），
 * 状态随 bvid 重置；空降助手禁用或列表标记开关关闭时立即清空。
 */
@Composable
internal fun rememberSponsorFeedBadgeLabel(bvid: String): String? {
    val context = LocalContext.current
    val workAllowed = rememberVisualWorkActive() && LocalPageImageLoadingAllowed.current &&
        LocalListAuxiliaryWorkAllowed.current && LocalHomeCardAuxiliaryWorkAllowed.current
    val badgeGateFlow = remember(context) {
        combine(
            PluginManager.pluginsFlow.map { plugins ->
                plugins.any { it.plugin.id == BuiltinPluginIds.SPONSOR_BLOCK && it.enabled }
            },
            sponsorBlockFeedBadgeConfigFlow(context),
            LocalSponsorStore.revision,
        ) { pluginEnabled, config, revision ->
            if (!pluginEnabled || !config.enabled) null
            else config to revision.takeUnless { config.dataSourceMode == SponsorBlockDataSourceMode.REMOTE_ONLY }
        }.distinctUntilChanged()
    }
    return key(bvid) {
        produceState<String?>(initialValue = null, bvid, workAllowed, badgeGateFlow) {
            if (!bvid.startsWith("BV")) return@produceState
            var displayedConfig: SponsorBlockFeedBadgeConfig? = null
            badgeGateFlow.collectLatest { request ->
                val config = request?.first
                if (config == null || config != displayedConfig) value = null
                displayedConfig = config
                if (config != null && workAllowed) {
                    delay(180L)
                    value = SponsorFeedBadgeStore.badgeLabel(context, bvid, config)
                }
            }
        }.value
    }
}
