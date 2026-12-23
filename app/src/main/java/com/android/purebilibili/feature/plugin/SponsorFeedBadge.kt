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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.core.ui.components.VideoStatusBadges
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.ui.components.LocalListAuxiliaryWorkAllowed
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.util.IdUtils
import com.android.purebilibili.core.util.Logger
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

/** 本地库或当前社区服务器存在恰饭片段时显示。 */
internal const val SPONSOR_FEED_BADGE_LABEL = "恰饭"

private const val FEED_BADGE_RETRY_BASE_MS = 5_000L
private const val FEED_BADGE_RETRY_MAX_MS = 60_000L
private const val MAX_SPONSOR_AID = 1L shl 51

/**
 * 统一规范化视频卡片标识：App 端推荐流等接口可能只返回 aid（表现为 `av12345`），
 * 需先转为标准 BV 号再查询社区与本地空降角标；非视频条目（如 `bangumi:` / `dynamic:`）返回 null。
 */
internal fun resolveSponsorFeedBadgeBvid(videoId: String): String? {
    val trimmed = videoId.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("BV")) return trimmed
    if (trimmed.startsWith("bv")) return "BV" + trimmed.substring(2)
    if (trimmed.startsWith("av", ignoreCase = true)) {
        val aid = trimmed.substring(2).toLongOrNull() ?: return null
        if (aid !in 1L until MAX_SPONSOR_AID) return null
        return IdUtils.av2bv(aid).takeIf { it.startsWith("BV") }
    }
    return null
}

internal data class SponsorFeedBadgeDisplay(
    val label: String?,
    val applyLabel: Boolean,
    val refreshAfterMs: Long? = null,
    val retryableFailure: Boolean = false,
)

internal fun sponsorFeedBadgeRetryDelayMs(failureAttempt: Int): Long {
    var delay = FEED_BADGE_RETRY_BASE_MS
    repeat((failureAttempt - 1).coerceIn(0, 4)) {
        delay = (delay * 2).coerceAtMost(FEED_BADGE_RETRY_MAX_MS)
    }
    return delay
}

internal object SponsorFeedBadgeStore {
    internal data class ActiveGateConfig(
        val config: SponsorBlockFeedBadgeConfig,
        val localRevision: Int?,
        val remoteRevision: Long?,
    )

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
                SponsorBlockRepository.feedBadgeRevision,
            ) { pluginEnabled, config, revision, remoteRevision ->
                if (!pluginEnabled || !config.enabled) null
                else ActiveGateConfig(
                    config = config,
                    remoteRevision = remoteRevision.takeUnless {
                        config.dataSourceMode == SponsorBlockDataSourceMode.LOCAL_ONLY
                    },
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

    fun peekRemote(bvid: String, config: SponsorBlockFeedBadgeConfig): Boolean? =
        if (config.dataSourceMode == SponsorBlockDataSourceMode.LOCAL_ONLY) null
        else SponsorBlockRepository.peekFeedBadge(bvid, config.serverBaseUrl)

    suspend fun badgeLabel(context: Context, bvid: String, config: SponsorBlockFeedBadgeConfig): String? =
        loadBadge(context, bvid, config).label

    suspend fun loadBadge(
        context: Context,
        bvid: String,
        config: SponsorBlockFeedBadgeConfig,
    ): SponsorFeedBadgeDisplay {
        var retryableFailure = false
        if (config.dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY) {
            try {
                if (SponsorBlockRepository.hasFeedBadge(bvid, config.serverBaseUrl)) {
                    return SponsorFeedBadgeDisplay(
                        label = SPONSOR_FEED_BADGE_LABEL,
                        applyLabel = true,
                        refreshAfterMs = SponsorBlockRepository.feedBadgeRefreshDelayMs(bvid, config.serverBaseUrl),
                    )
                }
                if (config.dataSourceMode == SponsorBlockDataSourceMode.REMOTE_ONLY) {
                    return SponsorFeedBadgeDisplay(
                        label = null,
                        applyLabel = true,
                        refreshAfterMs = SponsorBlockRepository.feedBadgeRefreshDelayMs(bvid, config.serverBaseUrl),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("SponsorFeedBadge", "查询社区恰饭角标失败: ${error.message}")
                retryableFailure = true
                if (config.dataSourceMode == SponsorBlockDataSourceMode.REMOTE_ONLY) {
                    return SponsorFeedBadgeDisplay(
                        label = null,
                        applyLabel = false,
                        refreshAfterMs = FEED_BADGE_RETRY_BASE_MS,
                        retryableFailure = true,
                    )
                }
            }
        }
        return try {
            val localLabel = withContext(Dispatchers.IO) {
                SPONSOR_FEED_BADGE_LABEL.takeIf { LocalSponsorStore.hasLocalSponsorBadge(context, bvid) }
            }
            SponsorFeedBadgeDisplay(
                label = localLabel,
                applyLabel = true,
                refreshAfterMs = if (retryableFailure) {
                    FEED_BADGE_RETRY_BASE_MS
                } else {
                    SponsorBlockRepository.feedBadgeRefreshDelayMs(bvid, config.serverBaseUrl)
                        .takeIf { config.dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY }
                },
                retryableFailure = retryableFailure,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Logger.w("SponsorFeedBadge", "查询本地恰饭角标失败: ${error.message}")
            SponsorFeedBadgeDisplay(
                label = null,
                applyLabel = false,
                refreshAfterMs = FEED_BADGE_RETRY_BASE_MS,
                retryableFailure = true,
            )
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
    val resolvedBvid = resolveSponsorFeedBadgeBvid(bvid) ?: return null
    val gateState = LocalSponsorFeedBadgeGate.current ?: rememberSponsorFeedBadgeGate()
    val gate = gateState.value ?: return null
    val context = LocalContext.current
    val visualWorkActive = rememberVisualWorkActive()
    val pageImageLoadingAllowed = LocalPageImageLoadingAllowed.current
    val listAuxiliaryWorkAllowed = LocalListAuxiliaryWorkAllowed.current
    val homeCardAuxiliaryWorkAllowed = LocalHomeCardAuxiliaryWorkAllowed.current
    val latestBaseAllowed = rememberUpdatedState(visualWorkActive && pageImageLoadingAllowed)
    val homeVisibility = com.android.purebilibili.feature.home.components.cards.LocalHomeCardVisibility.current
    return key(resolvedBvid, gate) {
        val initial = remember {
            SPONSOR_FEED_BADGE_LABEL.takeIf { SponsorFeedBadgeStore.peekRemote(resolvedBvid, gate.config) == true }
        }
        produceState<String?>(
            initialValue = initial,
            homeVisibility,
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
                    var failureAttempt = 0
                    var firstLookup = true
                    while (true) {
                        val cached = SponsorFeedBadgeStore.peekRemote(resolvedBvid, gate.config)
                        // 首页卡片已有滚动停止等待，其他列表仍过滤快速滑过的卡片。
                        if (firstLookup && homeVisibility == null && cached == null) delay(180L)
                        firstLookup = false
                        val display = SponsorFeedBadgeStore.loadBadge(
                            context.applicationContext,
                            resolvedBvid,
                            gate.config,
                        )
                        currentCoroutineContext().ensureActive()
                        if (gate.remoteRevision != null &&
                            gate.remoteRevision != SponsorBlockRepository.feedBadgeRevision.value
                        ) {
                            break
                        }
                        if (display.applyLabel) value = display.label
                        val waitMs = display.refreshAfterMs ?: break
                        if (display.retryableFailure) failureAttempt++
                        else failureAttempt = 0
                        delay(
                            if (display.retryableFailure) {
                                sponsorFeedBadgeRetryDelayMs(failureAttempt)
                            } else {
                                waitMs
                            }
                        )
                    }
                }
        }.value
    }
}

internal fun mergeFeedStatusLabels(labels: List<String>, sponsor: String?): List<String> =
    if (sponsor == null || sponsor in labels) labels else labels + sponsor

@Composable
internal fun FeedVideoStatusBadges(
    bvid: String,
    labels: List<String>,
    modifier: Modifier,
) {
    val sponsor = rememberSponsorFeedBadgeLabel(bvid)
    VideoStatusBadges(
        labels = remember(labels, sponsor) { mergeFeedStatusLabels(labels, sponsor) },
        modifier = modifier,
    )
}
