// 文件路径: feature/plugin/BiliPaiFeedFilterPlugin.kt
package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.filter.recordFilteredVideo
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.store.ContentFilterReason

import com.android.purebilibili.core.ui.AppContentColors

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.core.plugin.PLUGIN_EFFECT_HINT_DANMAKU_COOLDOWN_MS
import com.android.purebilibili.core.plugin.PluginEffectHintBus
import com.android.purebilibili.core.plugin.resolveDanmakuFilterEffectHint
import com.android.purebilibili.plugin.sdk.DanmakuItem
import com.android.purebilibili.plugin.sdk.DanmakuPluginApi
import com.android.purebilibili.plugin.sdk.DanmakuStyle
import com.android.purebilibili.plugin.sdk.FeedKind
import com.android.purebilibili.plugin.sdk.FeedPlugin
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.PluginStore
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppChoiceOption
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppSingleChoicePreference
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import com.android.purebilibili.core.store.RecommendationBlockField
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString

private val sharedVideoTagLookupUpdates = MutableSharedFlow<Unit>(
    extraBufferCapacity = 1,
    onBufferOverflow = BufferOverflow.DROP_OLDEST,
)

internal val videoTagLookupUpdates: Flow<Unit> = sharedVideoTagLookupUpdates

internal fun notifyVideoTagLookupUpdated() {
    sharedVideoTagLookupUpdates.tryEmit(Unit)
}

internal fun hasAnyEnabledVideoTagRules(): Boolean =
    PluginManager.getEnabledPlugin(BiliPaiFeedFilterPlugin::class)?.hasVideoTagRules() == true

private fun emitAsyncFeedFilterEffectHint(removedCount: Int, pluginNames: List<String>) {
    if (removedCount <= 0 || pluginNames.isEmpty()) return
    com.android.purebilibili.core.plugin.PluginEffectHintBus.tryEmit(
        com.android.purebilibili.core.plugin.resolveFeedFilterEffectHint(
            removedCount = removedCount,
            pluginNames = pluginNames,
        ),
        cooldownMs = com.android.purebilibili.core.plugin.PLUGIN_EFFECT_HINT_FEED_COOLDOWN_MS,
    )
}

internal suspend fun <T> filterVideoTagMatches(
    items: List<T>,
    bvid: (T) -> String,
    asVideoItem: (T) -> VideoItem,
): List<T> {
    if (items.isEmpty()) return items
    PluginManager.awaitPluginReady(BuiltinPluginIds.FEED_FILTER)
    val feedPlugin = PluginManager.getEnabledPlugin(BiliPaiFeedFilterPlugin::class) ?: return items
    val afterFeed = feedPlugin.filterVideoTags(items, bvid, asVideoItem)
    if (afterFeed.size < items.size) {
        emitAsyncFeedFilterEffectHint(items.size - afterFeed.size, listOf(feedPlugin.name))
    }
    return afterFeed
}

internal suspend fun <T> filterVideoTagMatchesFromCache(
    items: List<T>,
    bvid: (T) -> String,
    asVideoItem: (T) -> VideoItem,
): List<T> {
    if (items.isEmpty()) return items
    PluginManager.awaitPluginReady(BuiltinPluginIds.FEED_FILTER)
    val feedPlugin = PluginManager.getEnabledPlugin(BiliPaiFeedFilterPlugin::class) ?: return items
    val afterFeed = feedPlugin.filterVideoTagsFromCache(items, bvid, asVideoItem)
    if (afterFeed.size < items.size) {
        emitAsyncFeedFilterEffectHint(items.size - afterFeed.size, listOf(feedPlugin.name))
    }
    return afterFeed
}

internal suspend fun <T> filterVideoTagMatchesCachedAndPrefetch(
    items: List<T>,
    bvid: (T) -> String,
    asVideoItem: (T) -> VideoItem,
): List<T> {
    if (items.isEmpty()) return items
    PluginManager.awaitPluginReady(BuiltinPluginIds.FEED_FILTER)
    val feedPlugin = PluginManager.getEnabledPlugin(BiliPaiFeedFilterPlugin::class) ?: return items
    val afterFeed = feedPlugin.filterVideoTagsCachedAndPrefetch(items, bvid, asVideoItem)
    if (afterFeed.size < items.size) {
        emitAsyncFeedFilterEffectHint(items.size - afterFeed.size, listOf(feedPlugin.name))
    }
    return afterFeed
}

// 内置广告/推广关键词（自原去广告增强插件合并）
private val AD_KEYWORDS = listOf(
    // 商业合作类
    "商业合作", "恰饭", "推广", "广告", "赞助", "植入",
    "合作推广", "品牌合作", "本期合作", "本视频由",
    // 平台推广类
    "官方活动", "官方推荐", "平台活动", "创作激励",
    // 淘宝/电商类
    "淘宝", "天猫", "京东", "拼多多", "双十一", "双11",
    "优惠券", "领券", "限时优惠", "好物推荐", "种草",
    // 游戏推广类
    "新游推荐", "游戏推广", "首发", "公测", "不删档",
)

// 内置标题党关键词（自原去广告增强插件合并）
private val CLICKBAIT_KEYWORDS = listOf(
    "震惊", "惊呆了", "太厉害了", "绝了", "离谱", "疯了",
    "价值几万", "价值百万", "价值千万", "一定要看", "必看",
    "看哭了", "泪目", "破防了", "DNA动了", "YYDS",
    "封神", "炸裂", "神作", "预定年度", "史诗级",
    "99%的人不知道", "你一定不知道", "居然是这样",
    "原来是这样", "真相了", "曝光", "揭秘", "独家",
)

/**
 * 推荐流过滤插件(移植自 BiliPai 的「推荐流设置」RecommendFilter)。
 *
 * 过滤规则: 白名单豁免 → 视频时长 → 播放量/点赞率 → 标题关键词 → 本地屏蔽用户 →
 * 分区关键词(tname)。已关注 UP 主可豁免(推荐流)。
 *
 * 默认关闭, 可在插件中心启用; 各规则阈值与 BiliPai 默认值一致(0 = 不过滤)。
 */
class BiliPaiFeedFilterPlugin : BuiltinPlugin, FeedPlugin<VideoItem>, DanmakuPluginApi {

    override val id = BuiltinPluginIds.FEED_FILTER
    override val name: String get() = localizedString(R.string.w15_ff_plugin_name, "内容过滤")
    override val description: String get() = localizedString(R.string.w15_ff_plugin_desc, "统一过滤广告推广、标题党、跨页面屏蔽词、弹幕用户与同传高亮")
    override val version = "1.2.0"
    override val author = "qyo123oyq, elegantland"
    override val icon: ImageVector = ContentFilterEntryIcon
    override val capabilityManifest: PluginCapabilityManifest = PluginCapabilityManifest(
        pluginId = id,
        displayName = name,
        version = version,
        apiVersion = 1,
        entryClassName = "com.android.purebilibili.feature.plugin.BiliPaiFeedFilterPlugin",
        capabilities = setOf(
            PluginCapability.RECOMMENDATION_CANDIDATES,
            PluginCapability.DANMAKU_STREAM,
            PluginCapability.DANMAKU_MUTATION,
            PluginCapability.PLUGIN_STORAGE,
            PluginCapability.NETWORK,
        ),
    )

    private var config = BiliPaiFeedFilterConfig()

    // 编译期组装的正则(配置变更时重建)
    private var rcmdRegExp: Regex? = null       // 标题关键词
    private var zoneRegExp: Regex? = null       // 分区关键词(tname)
    private var zoneKeywords: List<String> = emptyList()
    private var tagKeywords: List<String> = emptyList()
    private var danmakuBlockedUsersCache: List<String> = emptyList()
    private var danmakuHighlightKeywordsCache: List<String> = splitDanmakuTokens(config.danmakuHighlightKeywords)

    private val videoTagFilter = VideoTagFilter(
        loadTags = { rawId ->
            val canonicalBvid = com.android.purebilibili.core.util.IdUtils.resolveCanonicalBvid(rawId)
                ?: return@VideoTagFilter emptyList()
            val response = try {
                com.android.purebilibili.core.network.NetworkModule.api.getVideoTags(canonicalBvid)
            } catch (http: retrofit2.HttpException) {
                throw VideoTagLookupException(
                    code = http.code(),
                    message = http.message().orEmpty(),
                )
            }
            if (response.code != 0) {
                throw VideoTagLookupException(
                    code = response.code,
                    message = response.message.ifBlank {
                        localizedString(R.string.w15_ad_tag_load_failed_fmt, "标签加载失败(${response.code})", response.code)
                    },
                )
            }
            response.data.orEmpty().map { it.tag_name }
        },
        onFailure = { bvid, error -> Log.w(TAG, "视频 $bvid 标签加载失败，保留条目: ${error.message}") },
        shouldNotifyOnCacheUpdate = { tags ->
            val keywords = tagKeywords
            keywords.isNotEmpty() && tags.any { tag ->
                keywords.any { kw -> tag.contains(kw, ignoreCase = true) }
            }
        },
        onCacheUpdated = { notifyVideoTagLookupUpdated() },
    )

    private val videoZoneFilter = VideoTagFilter(
        loadTags = { rawId ->
            val canonicalBvid = com.android.purebilibili.core.util.IdUtils.resolveCanonicalBvid(rawId)
                ?: return@VideoTagFilter emptyList()
            val response = try {
                com.android.purebilibili.core.network.NetworkModule.api.getVideoInfo(canonicalBvid)
            } catch (http: retrofit2.HttpException) {
                throw VideoTagLookupException(
                    code = http.code(),
                    message = http.message().orEmpty(),
                )
            }
            if (response.code != 0) {
                throw VideoTagLookupException(
                    code = response.code,
                    message = response.message.ifBlank { "分区加载失败(${response.code})" },
                )
            }
            val info = response.data ?: return@VideoTagFilter emptyList()
            zoneNamesForVideo(
                VideoItem(
                    bvid = canonicalBvid,
                    tid = info.tid,
                    tname = info.tname,
                )
            )
        },
        onFailure = { bvid, error -> Log.w(TAG, "视频 $bvid 分区加载失败，保留条目: ${error.message}") },
        shouldNotifyOnCacheUpdate = { zones ->
            val keywords = zoneKeywords
            keywords.isNotEmpty() && zones.any { zone ->
                keywords.any { kw -> zone.contains(kw, ignoreCase = true) }
            }
        },
        onCacheUpdated = { notifyVideoTagLookupUpdated() },
    )

    internal fun hasVideoTagRules(): Boolean = tagKeywords.isNotEmpty() || zoneKeywords.isNotEmpty()

    private fun isExemptFromTagFilter(item: VideoItem): Boolean {
        val mid = item.owner.mid
        if (mid > 0L && config.whitelistMids.containsKey(mid)) return true
        if (item.isFollowed && config.exemptFilterForFollowed) return true
        return false
    }

    private fun <T> resolveMissingZoneLookupKey(
        item: T,
        bvid: (T) -> String,
        asVideoItem: (T) -> VideoItem,
    ): String {
        val video = asVideoItem(item)
        if (isExemptFromTagFilter(video)) return ""
        if (zoneNamesForVideo(video).isNotEmpty()) return ""
        return com.android.purebilibili.core.util.IdUtils.resolveCanonicalBvid(bvid(item), video.aid).orEmpty()
    }

    internal suspend fun <T> filterVideoTags(
        items: List<T>,
        bvid: (T) -> String,
        asVideoItem: (T) -> VideoItem,
    ): List<T> {
        if (items.isEmpty()) return items
        var result = items
        val keywords = tagKeywords
        if (keywords.isNotEmpty()) {
            result = videoTagFilter.filter(result, keywords, bvid = { item ->
                val video = asVideoItem(item)
                if (isExemptFromTagFilter(video)) ""
                else com.android.purebilibili.core.util.IdUtils.resolveCanonicalBvid(bvid(item), video.aid).orEmpty()
            }) { item, keyword ->
                recordFilteredVideo(asVideoItem(item), ContentFilterReason.TAG, matchedRule = keyword)
            }
        }
        val zones = zoneKeywords
        if (result.isNotEmpty() && zones.isNotEmpty()) {
            result = videoZoneFilter.filter(
                result,
                zones,
                bvid = { item -> resolveMissingZoneLookupKey(item, bvid, asVideoItem) },
            ) { item, keyword ->
                recordFilteredVideo(asVideoItem(item), ContentFilterReason.CATEGORY, matchedRule = keyword)
            }
        }
        return result
    }

    internal suspend fun <T> filterVideoTagsFromCache(
        items: List<T>,
        bvid: (T) -> String,
        asVideoItem: (T) -> VideoItem,
    ): List<T> {
        if (items.isEmpty()) return items
        var result = items
        val keywords = tagKeywords
        if (keywords.isNotEmpty()) {
            result = videoTagFilter.filterCached(result, keywords, bvid = { item ->
                val video = asVideoItem(item)
                if (isExemptFromTagFilter(video)) ""
                else com.android.purebilibili.core.util.IdUtils.resolveCanonicalBvid(bvid(item), video.aid).orEmpty()
            }) { item, keyword ->
                recordFilteredVideo(asVideoItem(item), ContentFilterReason.TAG, matchedRule = keyword)
            }
        }
        val zones = zoneKeywords
        if (result.isNotEmpty() && zones.isNotEmpty()) {
            result = videoZoneFilter.filterCached(
                result,
                zones,
                bvid = { item -> resolveMissingZoneLookupKey(item, bvid, asVideoItem) },
            ) { item, keyword ->
                recordFilteredVideo(asVideoItem(item), ContentFilterReason.CATEGORY, matchedRule = keyword)
            }
        }
        return result
    }

    internal suspend fun <T> filterVideoTagsCachedAndPrefetch(
        items: List<T>,
        bvid: (T) -> String,
        asVideoItem: (T) -> VideoItem,
    ): List<T> {
        if (items.isEmpty()) return items
        var result = items
        val keywords = tagKeywords
        if (keywords.isNotEmpty()) {
            result = videoTagFilter.filterCachedAndPrefetch(result, keywords, bvid = { item ->
                val video = asVideoItem(item)
                if (isExemptFromTagFilter(video)) ""
                else com.android.purebilibili.core.util.IdUtils.resolveCanonicalBvid(bvid(item), video.aid).orEmpty()
            }) { item, keyword ->
                recordFilteredVideo(asVideoItem(item), ContentFilterReason.TAG, matchedRule = keyword)
            }
        }
        val zones = zoneKeywords
        if (result.isNotEmpty() && zones.isNotEmpty()) {
            result = videoZoneFilter.filterCachedAndPrefetch(
                result,
                zones,
                bvid = { item -> resolveMissingZoneLookupKey(item, bvid, asVideoItem) },
            ) { item, keyword ->
                recordFilteredVideo(asVideoItem(item), ContentFilterReason.CATEGORY, matchedRule = keyword)
            }
        }
        return result
    }

    override suspend fun onEnable() {
        loadConfig(PluginManager.getContext())
        rebuildRegexes()
        com.android.purebilibili.core.store.ContentFilterRules.setKeywordFilteringEnabled(true)
        com.android.purebilibili.core.store.ContentFilterRules.setAdFilteringEnabled(true)
        com.android.purebilibili.core.store.ContentFilterRules.setDanmakuFilteringEnabled(config.enableDanmakuFilter)
        Log.d(TAG, "内容过滤已启用")
    }

    override suspend fun onDisable() {
        com.android.purebilibili.core.store.ContentFilterRules.setKeywordFilteringEnabled(false)
        com.android.purebilibili.core.store.ContentFilterRules.setAdFilteringEnabled(false)
        com.android.purebilibili.core.store.ContentFilterRules.setDanmakuFilteringEnabled(false)
        Log.d(TAG, "内容过滤已禁用")
    }

    // ==================== 弹幕过滤与高亮(自原弹幕增强合并) ====================

    private fun isDanmakuUserBlocked(userId: String): Boolean {
        if (userId.isBlank() || danmakuBlockedUsersCache.isEmpty()) return false
        val normalized = userId.trim().lowercase()
        return danmakuBlockedUsersCache.any { blocked ->
            val target = blocked.trim().lowercase()
            target.isNotBlank() && (
                normalized == target ||
                    normalized.startsWith(target) ||
                    normalized.contains(target)
                )
        }
    }

    override fun filterDanmaku(danmaku: DanmakuItem): DanmakuItem? {
        if (!config.enableDanmakuFilter) return danmaku
        if (isDanmakuUserBlocked(danmaku.userId)) {
            PluginEffectHintBus.tryEmit(
                resolveDanmakuFilterEffectHint(id, name),
                cooldownMs = PLUGIN_EFFECT_HINT_DANMAKU_COOLDOWN_MS,
            )
            return null
        }
        return danmaku
    }

    override fun styleDanmaku(danmaku: DanmakuItem): DanmakuStyle? {
        if (!config.enableDanmakuHighlight) return null
        if (danmakuHighlightKeywordsCache.any { danmaku.content.contains(it, ignoreCase = true) }) {
            return DanmakuStyle(
                textColor = 0xFFFFD700.toInt(),
                backgroundColor = 0x80000000.toInt(),
                bold = true,
                scale = 1.05f,
            )
        }
        return null
    }

    // ==================== 过滤规则(还原 BiliPai RecommendFilter) ====================

    override fun shouldShowItem(item: VideoItem, feedKind: FeedKind): Boolean {
        val match = feedItemFilterMatch(config, item, feedKind, rcmdRegExp, zoneRegExp) ?: return true
        recordFilteredVideo(item, match.first, matchedRule = match.second)
        return false
    }

    // ==================== 配置持久化 ====================

    private suspend fun loadConfig(context: android.content.Context) {
        migrateLegacyAdFilterIfNeeded(context)
        migrateLegacyDanmakuEnhanceIfNeeded(context)
        var needsPersist = false
        PluginStore.getConfigJson(context, id)?.let { rawJson ->
            val (decoded, migrated) = decodeFeedFilterConfigWithMigration(rawJson)
            config = decoded
            if (migrated) needsPersist = true
        }
        com.android.purebilibili.core.store.ContentFilterRules.migrateVideoPattern(context, config.banWordForRecommend)
        val users = com.android.purebilibili.data.repository.BlockedUpRepository.getInstance(context)
        val existing = users.getAllBlockedUps().first().mapTo(hashSetOf()) { it.mid }
        config.recommendBlockedMids.forEach { (mid, name) ->
            if (mid > 0L && mid !in existing) users.blockUp(mid, name, "")
        }
        if (config.banWordForRecommend.isNotEmpty() || config.recommendBlockedMids.isNotEmpty()) {
            config = config.copy(banWordForRecommend = "", recommendBlockedMids = emptyMap())
            needsPersist = true
        }
        if (needsPersist) {
            PluginStore.setConfigJson(context, id, encodeFeedFilterConfig(config))
        }
    }

    private fun rebuildRegexes() {
        val zonePattern = if (config.enableZoneFilter) {
            parseBanWordToRegex(config.banWordForZone).orEmpty()
        } else {
            ""
        }
        val zoneKeywords = if (config.enableZoneFilter) {
            config.banWordForZone.lineSequence()
                .map(String::trim)
                .filter(String::isNotEmpty)
                .toList()
        } else {
            emptyList()
        }
        com.android.purebilibili.core.store.ContentFilterRules.setVideoPolicy(
            com.android.purebilibili.core.store.ContentVideoKeywordPolicy(
                whitelist = config.whitelistMids.keys.toSet(), exemptFollowed = config.exemptFilterForFollowed,
                applyToPopular = config.applyToHotVideos, applyToRank = config.applyToRankVideos,
                applyToSearch = config.applyToSearch, zonePattern = zonePattern,
                zoneKeywords = zoneKeywords,
            )
        )
        rcmdRegExp = parseBanWordToRegex(config.banWordForRecommend)?.let {
            runCatching { Regex(it, RegexOption.IGNORE_CASE) }.getOrNull()
        }
        zoneRegExp = zonePattern.takeIf { it.isNotBlank() }?.let {
            runCatching { Regex(it, RegexOption.IGNORE_CASE) }.getOrNull()
        }
        this.zoneKeywords = zoneKeywords.distinct()
        tagKeywords = config.banWordForTag.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()
            .toList()
        danmakuBlockedUsersCache = splitDanmakuTokens(config.danmakuBlockedUserIds)
        danmakuHighlightKeywordsCache = splitDanmakuTokens(config.danmakuHighlightKeywords)
        if (tagKeywords.isNotEmpty() || this.zoneKeywords.isNotEmpty()) {
            notifyVideoTagLookupUpdated()
        }
    }

    private fun syncDanmakuRuntimeState() {
        com.android.purebilibili.core.store.ContentFilterRules.setDanmakuFilteringEnabled(
            PluginManager.isEnabled(id) && config.enableDanmakuFilter,
        )
        PluginManager.notifyDanmakuPluginsUpdated()
    }

    internal fun applyExternalConfig(next: BiliPaiFeedFilterConfig) {
        config = next
        rebuildRegexes()
        syncDanmakuRuntimeState()
    }

    private fun persistConfig(context: android.content.Context, next: BiliPaiFeedFilterConfig) {
        config = next
        rebuildRegexes()
        syncDanmakuRuntimeState()
        com.android.purebilibili.core.coroutines.AppScope.ioScope.launch {
            PluginStore.setConfigJson(context, id, encodeFeedFilterConfig(next))
        }
    }

    // ==================== 设置 UI ====================

    @Composable
    internal fun FeedFilterSettingsContent(
        onOpenHistory: () -> Unit,
        modifier: Modifier = Modifier,
    ) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val scope = rememberCoroutineScope()
        var loaded by remember { mutableStateOf(false) }
        var cfg by remember { mutableStateOf(config) }

        LaunchedEffect(Unit) {
            loadConfig(context)
            cfg = config
            loaded = true
        }
        if (!loaded) return

        fun persist(next: BiliPaiFeedFilterConfig) {
            cfg = next
            config = next
            rebuildRegexes()
            syncDanmakuRuntimeState()
            scope.launch {
                PluginStore.setConfigJson(context, id, encodeFeedFilterConfig(next))
            }
        }

        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterSection(stringResource(R.string.w15_ff_sec_cross_block)) {
                SharedContentFilterPreferences()
                AppSwitchPreference(
                    title = stringResource(R.string.w15_ff_enable_zone_filter_title),
                    subtitle = stringResource(R.string.w15_ff_enable_zone_filter_sub),
                    checked = cfg.enableZoneFilter,
                    onCheckedChange = { persist(cfg.copy(enableZoneFilter = it)) },
                )
                KeywordDialogPreference(
                    title = stringResource(R.string.w15_ff_zone_kw_title),
                    subtitle = stringResource(R.string.w15_ff_zone_kw_sub),
                    value = cfg.banWordForZone,
                    onValue = { persist(cfg.copy(banWordForZone = it)) },
                )
                KeywordDialogPreference(
                    title = stringResource(R.string.w15_ff_tag_kw_title),
                    subtitle = stringResource(R.string.w15_ff_tag_kw_sub),
                    value = cfg.banWordForTag,
                    onValue = { persist(cfg.copy(banWordForTag = it)) },
                )
                RepeatedReplyFilterPreference()
                ContentFilterHistoryPreference(onClick = onOpenHistory)
                AppText(stringResource(R.string.w15_ff_cross_block_note))
            }
            FilterSection(stringResource(R.string.w15_ff_sec_rules)) {
                NumericCustomSelect(
                    title = stringResource(R.string.w15_ff_min_dur_title),
                    subtitle = stringResource(R.string.w15_ff_min_dur_sub),
                    presets = listOf(
                        0L to stringResource(R.string.w15_ff_no_limit),
                        30L to stringResource(R.string.w15_sec_30),
                        60L to stringResource(R.string.w15_sec_60),
                        90L to stringResource(R.string.w15_sec_90),
                        120L to stringResource(R.string.w15_sec_120),
                    ),
                    selected = cfg.minDurationForRcmd,
                    customMarker = -1L,
                    parse = { it.toLongOrNull()?.coerceAtLeast(0L) },
                    onSelect = { persist(cfg.copy(minDurationForRcmd = it)) }
                )
                NumericCustomSelect(
                    title = stringResource(R.string.w15_ff_min_view_title),
                    subtitle = stringResource(R.string.w15_ff_min_view_sub),
                    presets = listOf(
                        0L to stringResource(R.string.w15_ff_no_limit),
                        50L to "50",
                        100L to "100",
                        500L to "500",
                        1000L to "1000",
                    ),
                    selected = cfg.minPlayForRcmd,
                    customMarker = -1L,
                    parse = { it.toLongOrNull()?.coerceAtLeast(0L) },
                    onSelect = { persist(cfg.copy(minPlayForRcmd = it)) }
                )
                NumericCustomSelect(
                    title = stringResource(R.string.w15_ff_like_ratio_title),
                    subtitle = stringResource(R.string.w15_ff_like_ratio_sub),
                    presets = listOf(
                        0 to stringResource(R.string.w15_ff_no_limit),
                        1 to "1%",
                        2 to "2%",
                        3 to "3%",
                        4 to "4%",
                    ),
                    selected = cfg.minLikeRatioForRecommend,
                    customMarker = -1,
                    parse = { it.toIntOrNull()?.coerceAtLeast(0) },
                    onSelect = { persist(cfg.copy(minLikeRatioForRecommend = it)) }
                )
                AppSwitchPreference(
                    icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.FILTER_EXEMPT_FOLLOWED),
                    title = stringResource(R.string.w15_ff_exempt_following),
                    subtitle = stringResource(R.string.w15_ff_exempt_following_sub),
                    checked = cfg.exemptFilterForFollowed,
                    onCheckedChange = { persist(cfg.copy(exemptFilterForFollowed = it)) }
                )
                AppSwitchPreference(
                    title = stringResource(R.string.w15_ad_filter_promo),
                    subtitle = stringResource(R.string.w15_ad_filter_promo_sub),
                    checked = cfg.filterSponsored,
                    onCheckedChange = { persist(cfg.copy(filterSponsored = it)) },
                )
                AppSwitchPreference(
                    title = stringResource(R.string.w15_ad_filter_clickbait),
                    subtitle = stringResource(R.string.w15_ad_filter_clickbait_sub),
                    checked = cfg.filterClickbait,
                    onCheckedChange = { persist(cfg.copy(filterClickbait = it)) },
                )
                AppSwitchPreference(
                    title = stringResource(R.string.w15_ff_block_course_title),
                    subtitle = stringResource(R.string.w15_ff_block_course_sub),
                    checked = cfg.blockCourseVideos,
                    onCheckedChange = { persist(cfg.copy(blockCourseVideos = it)) },
                )
                AppSwitchPreference(
                    title = stringResource(R.string.w15_ff_block_charging_title),
                    subtitle = stringResource(R.string.w15_ff_block_charging_sub),
                    checked = cfg.blockChargingVideos,
                    onCheckedChange = { persist(cfg.copy(blockChargingVideos = it)) },
                )
            }

            FilterSection(stringResource(R.string.w15_ff_sec_users)) {
                SharedBlockedUsersPreference()
                KeywordDialogPreference(
                    title = stringResource(R.string.w15_ff_whitelist_title),
                    subtitle = stringResource(R.string.w15_ff_whitelist_sub),
                    value = cfg.whitelistMids.toEditorText(),
                    onValue = {
                        persist(cfg.copy(whitelistMids = parseUidMap(it)))
                    }
                )
            }

            FilterSection(stringResource(R.string.w15_ff_sec_danmaku)) {
                AppSwitchPreference(
                    icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.COMMENT_BLOCKED_KEYWORDS),
                    title = stringResource(R.string.w15_dm_enable_kw_block),
                    checked = cfg.enableDanmakuFilter,
                    onCheckedChange = { persist(cfg.copy(enableDanmakuFilter = it)) },
                )
                if (cfg.enableDanmakuFilter) {
                    KeywordDialogPreference(
                        title = stringResource(R.string.w15_dm_block_uids_label),
                        subtitle = stringResource(R.string.w15_dm_block_uids_hint),
                        value = cfg.danmakuBlockedUserIds,
                        tokenCounter = { splitDanmakuTokens(it).size },
                        onValue = { persist(cfg.copy(danmakuBlockedUserIds = it)) },
                    )
                }
                AppSwitchPreference(
                    icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.DYNAMIC_PREVIEW_TEXT),
                    title = stringResource(R.string.w15_dm_enable_translator_hl),
                    subtitle = stringResource(R.string.w15_dm_enable_translator_hl_sub),
                    checked = cfg.enableDanmakuHighlight,
                    onCheckedChange = { persist(cfg.copy(enableDanmakuHighlight = it)) },
                )
                if (cfg.enableDanmakuHighlight) {
                    KeywordDialogPreference(
                        title = stringResource(R.string.w15_dm_hl_kw_label),
                        subtitle = stringResource(R.string.w15_dm_hl_kw_hint),
                        value = cfg.danmakuHighlightKeywords,
                        tokenCounter = { splitDanmakuTokens(it).size },
                        onValue = { persist(cfg.copy(danmakuHighlightKeywords = it)) },
                    )
                }
            }

            FilterSection(stringResource(R.string.w15_ff_sec_feeds)) {
                AppSwitchPreference(
                    icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.FILTER_HOT_VIDEOS),
                    title = stringResource(R.string.w15_ff_apply_popular),
                    checked = cfg.applyToHotVideos,
                    onCheckedChange = { persist(cfg.copy(applyToHotVideos = it)) }
                )
                AppSwitchPreference(
                    icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.FILTER_RANKING),
                    title = stringResource(R.string.w15_ff_apply_ranking),
                    checked = cfg.applyToRankVideos,
                    onCheckedChange = { persist(cfg.copy(applyToRankVideos = it)) }
                )
                AppSwitchPreference(
                    icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.SEARCH_DISCOVER_SECTION),
                    title = stringResource(R.string.w15_ff_apply_search),
                    checked = cfg.applyToSearch,
                    onCheckedChange = { persist(cfg.copy(applyToSearch = it)) }
                )
            }

            FilterSection(stringResource(R.string.w15_ff_sec_backup)) {
                ContentFilterBackupPreferences(
                    currentConfig = cfg,
                    onConfigApplied = { next -> persist(next) },
                )
            }
        }
    }

    @Composable
    private fun FilterSection(title: String, content: @Composable ColumnScope.() -> Unit) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AppText(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = AppContentColors.primaryText()
            )
            AppSurface(
                modifier = Modifier.fillMaxWidth().clip(AppShapes.container(ContainerLevel.Card)),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
            ) {
                Column(content = content)
            }
        }
    }

    @Composable
    private fun <T : Number> NumericCustomSelect(
        title: String,
        subtitle: String,
        presets: List<Pair<T, String>>,
        selected: T,
        customMarker: T,
        parse: (String) -> T?,
        modifier: Modifier = Modifier,
        onSelect: (T) -> Unit,
    ) {
        val isCustom = presets.none { it.first == selected }
        var showDialog by remember { mutableStateOf(false) }
        var draft by remember { mutableStateOf("") }
        val options = presets.map { (value, label) ->
            AppChoiceOption(value = value, label = label)
        } + AppChoiceOption(
            value = customMarker,
            label = if (isCustom) stringResource(R.string.w15_ff_custom_val_fmt, selected.toString()) else stringResource(R.string.w15_custom),
        )

        AppSingleChoicePreference(
            title = title,
            subtitle = subtitle,
            options = options,
            selectedValue = if (isCustom) customMarker else selected,
            modifier = modifier,
            onValueChange = { value ->
                if (value == customMarker) {
                    draft = "$selected"
                    showDialog = true
                } else {
                    onSelect(value)
                }
            },
        )

        if (showDialog) {
            AppAlertDialog(
                onDismissRequest = { showDialog = false },
                title = { AppText(stringResource(R.string.w15_ff_custom_title_fmt, title)) },
                text = {
                    AppOutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                },
                confirmButton = {
                    AppDialogAction(onClick = {
                        parse(draft.trim())?.let { onSelect(it) }
                        showDialog = false
                    }) { AppText(stringResource(R.string.w15_confirm)) }
                },
                dismissButton = {
                    AppDialogAction(onClick = { showDialog = false }) { AppText(stringResource(R.string.w15_cancel)) }
                }
            )
        }
    }

    @Composable
    private fun KeywordDialogPreference(
        title: String,
        subtitle: String,
        value: String,
        tokenCounter: (String) -> Int = { raw ->
            raw.lineSequence().map(String::trim).filter(String::isNotEmpty).distinct().count()
        },
        onValue: (String) -> Unit,
    ) {
        val count = remember(value, tokenCounter) { tokenCounter(value) }
        var editing by remember { mutableStateOf(false) }
        var draft by remember(value) { mutableStateOf(value) }

        AppPreference(
            title = title,
            subtitle = subtitle,
            value = stringResource(R.string.live_block_count, count),
            onClick = {
                draft = value
                editing = true
            },
        )

        if (editing) {
            AppAlertDialog(
                onDismissRequest = { editing = false },
                title = { AppText(title) },
                text = {
                    AppOutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 8,
                    )
                },
                confirmButton = {
                    AppDialogAction(onClick = {
                        onValue(draft)
                        editing = false
                    }) { AppText(stringResource(R.string.w15_save)) }
                },
                dismissButton = {
                    AppDialogAction(onClick = { editing = false }) {
                        AppText(stringResource(R.string.w15_cancel))
                    }
                },
            )
        }
    }

    internal companion object {
        const val TAG = "BiliPaiFeedFilterPlugin"

        private val configJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
        private val legacyMigrationMutex = Mutex()

        internal fun encodeFeedFilterConfig(config: BiliPaiFeedFilterConfig): String =
            configJson.encodeToString(BiliPaiFeedFilterConfig.serializer(), config)

        internal fun decodeFeedFilterConfigWithMigration(rawJson: String): Pair<BiliPaiFeedFilterConfig, Boolean> {
            val decoded = configJson.decodeFromString(BiliPaiFeedFilterConfig.serializer(), rawJson)
            val hasExplicitEnableZoneFilter = runCatching {
                configJson.parseToJsonElement(rawJson).jsonObject.containsKey("enableZoneFilter")
            }.getOrElse {
                rawJson.contains("\"enableZoneFilter\"")
            }
            // 兼容旧配置：此前已配置分区关键词但尚未写入 enableZoneFilter 字段的老用户自动迁移为开启。
            return if (!hasExplicitEnableZoneFilter && decoded.banWordForZone.isNotBlank()) {
                decoded.copy(enableZoneFilter = true) to true
            } else {
                decoded to false
            }
        }

        internal suspend fun migrateLegacyAdFilterIfNeeded(context: android.content.Context) {
            try {
                if (PluginStore.isLegacyAdFilterMigrated(context)) return
                legacyMigrationMutex.withLock {
                    if (PluginStore.isLegacyAdFilterMigrated(context)) return
                    val adEnabled = PluginStore.isEnabled(context, BuiltinPluginIds.AD_FILTER)
                    val adRaw = PluginStore.getConfigJson(context, BuiltinPluginIds.AD_FILTER)
                    if (!adEnabled) {
                        PluginStore.setLegacyAdFilterMigrated(context, true)
                        return
                    }

                    val legacy = adRaw?.let { raw ->
                        runCatching { configJson.decodeFromString(LegacyAdFilterConfig.serializer(), raw) }
                            .getOrNull()
                    } ?: LegacyAdFilterConfig()

                    val current = loadPersistedConfig(context)
                    val merged = mergeLegacyAdFilterConfig(
                        current = current,
                        legacy = legacy,
                        legacyEnabled = adEnabled,
                    )

                    if (merged.config != current) {
                        saveAndSyncConfig(context, merged.config)
                    }
                    if (merged.blockedUpNames.isNotEmpty()) {
                        com.android.purebilibili.core.store.ContentFilterRules.updateRecommendationBlocks(
                            context = context,
                            field = RecommendationBlockField.UP_NAME,
                            added = merged.blockedUpNames,
                        )
                    }
                    if (merged.blockedUpMids.isNotEmpty()) {
                        val users = com.android.purebilibili.data.repository.BlockedUpRepository.getInstance(context)
                        val existing = users.getAllBlockedUps().first().mapTo(hashSetOf()) { it.mid }
                        merged.blockedUpMids.forEach { mid ->
                            if (mid > 0L && mid !in existing) users.blockUp(mid, "UID:$mid", "")
                        }
                    }
                    if (merged.legacyAdKeywords.isNotEmpty()) {
                        com.android.purebilibili.core.store.ContentFilterRules.migrateAdKeywords(
                            context = context,
                            keywords = merged.legacyAdKeywords,
                        )
                    }
                    if (!PluginStore.isEnabled(context, BuiltinPluginIds.FEED_FILTER)) {
                        PluginStore.setEnabled(context, BuiltinPluginIds.FEED_FILTER, true)
                    }
                    PluginStore.setEnabled(context, BuiltinPluginIds.AD_FILTER, false)
                    PluginStore.setLegacyAdFilterMigrated(context, true)
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                Log.w(TAG, "旧去广告插件迁移失败，跳过以保证内容过滤插件正常注册", error)
            }
        }

        internal suspend fun migrateLegacyDanmakuEnhanceIfNeeded(context: android.content.Context) {
            try {
                if (PluginStore.isLegacyDanmakuEnhanceMigrated(context)) return
                legacyMigrationMutex.withLock {
                    if (PluginStore.isLegacyDanmakuEnhanceMigrated(context)) return
                    val dmEnabled = PluginStore.isEnabled(context, BuiltinPluginIds.DANMAKU_ENHANCE)
                    val dmRaw = PluginStore.getConfigJson(context, BuiltinPluginIds.DANMAKU_ENHANCE)
                    if (!dmEnabled) {
                        PluginStore.setLegacyDanmakuEnhanceMigrated(context, true)
                        return
                    }

                    val legacy = dmRaw?.let { raw ->
                        runCatching { configJson.decodeFromString(LegacyDanmakuEnhanceConfig.serializer(), raw) }
                            .getOrNull()
                    } ?: LegacyDanmakuEnhanceConfig()

                    val current = loadPersistedConfig(context)
                    val merged = mergeLegacyDanmakuEnhanceConfig(
                        current = current,
                        legacy = legacy,
                        legacyEnabled = dmEnabled,
                    )

                    if (merged.config != current) {
                        saveAndSyncConfig(context, merged.config)
                    }
                    if (merged.legacyDanmakuKeywords.isNotEmpty()) {
                        com.android.purebilibili.core.store.ContentFilterRules.migrateDanmakuKeywords(
                            context = context,
                            keywords = merged.legacyDanmakuKeywords,
                        )
                    }
                    if (!PluginStore.isEnabled(context, BuiltinPluginIds.FEED_FILTER)) {
                        PluginStore.setEnabled(context, BuiltinPluginIds.FEED_FILTER, true)
                    }
                    PluginStore.setEnabled(context, BuiltinPluginIds.DANMAKU_ENHANCE, false)
                    PluginStore.setLegacyDanmakuEnhanceMigrated(context, true)
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                Log.w(TAG, "旧弹幕增强插件迁移失败，跳过以保证内容过滤插件正常注册", error)
            }
        }

        /**
         * 移植 BiliPai Pref.parseBanWordToRegex:
         * 换行分隔、trim、去空; 含 `|` 且不以 `(` 开头的项包成 `(item)`; 最后用 `|` 连接。
         */
        fun parseBanWordToRegex(stored: String): String? {
            val items = stored.split('\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableList()
            if (items.isEmpty()) return null
            val normalized = items.map { item ->
                if (item.contains('|') && !item.startsWith("(")) "($item)" else item
            }
            return normalized.joinToString("|")
        }

        /** 纯数字行 → mid; 其余行按 "名称 (UID)" 或 "UID" 解析 */
        fun parseUidMap(text: String): Map<Long, String> {
            val result = LinkedHashMap<Long, String>()
            for (line in text.split('\n')) {
                val trimmed = line.trim()
                if (trimmed.isEmpty()) continue
                val mid = extractMid(trimmed)
                if (mid != null) result[mid] = trimmed
            }
            return result
        }

        private fun extractMid(line: String): Long? {
            // 支持 "名称 (123456)" 与纯数字 "123456"
            Regex("(\\d+)").find(line)?.groupValues?.get(1)?.toLongOrNull()?.let { return it }
            return line.toLongOrNull()
        }

        internal suspend fun readZoneBlockKeywords(context: android.content.Context): Set<String> {
            val cfg = loadPersistedConfig(context)
            return cfg.banWordForZone.lineSequence()
                .map(String::trim)
                .filter(String::isNotEmpty)
                .toSet()
        }

        internal suspend fun addZoneBlockKeywords(
            context: android.content.Context,
            keywords: Collection<String>,
        ): List<String> {
            val current = loadPersistedConfig(context)
            val (nextText, added) = mergeZoneBlockKeywords(current.banWordForZone, keywords)
            if (added.isEmpty()) return emptyList()
            val updated = current.copy(banWordForZone = nextText)
            saveAndSyncConfig(context, updated)
            return added
        }

        internal suspend fun removeZoneBlockKeywords(
            context: android.content.Context,
            keywords: Collection<String>,
        ): List<String> {
            val current = loadPersistedConfig(context)
            val (nextText, removed) = removeZoneBlockKeywordsText(current.banWordForZone, keywords)
            if (removed.isEmpty()) return emptyList()
            val updated = current.copy(banWordForZone = nextText)
            saveAndSyncConfig(context, updated)
            return removed
        }

        internal suspend fun readTagBlockKeywords(context: android.content.Context): Set<String> {
            val cfg = loadPersistedConfig(context)
            return cfg.banWordForTag.lineSequence()
                .map(String::trim)
                .filter(String::isNotEmpty)
                .toSet()
        }

        internal suspend fun addTagBlockKeywords(
            context: android.content.Context,
            keywords: Collection<String>,
        ): List<String> {
            val current = loadPersistedConfig(context)
            val (nextText, added) = mergeZoneBlockKeywords(current.banWordForTag, keywords)
            if (added.isEmpty()) return emptyList()
            val updated = current.copy(banWordForTag = nextText)
            saveAndSyncConfig(context, updated)
            return added
        }

        internal suspend fun removeTagBlockKeywords(
            context: android.content.Context,
            keywords: Collection<String>,
        ): List<String> {
            val current = loadPersistedConfig(context)
            val (nextText, removed) = removeZoneBlockKeywordsText(current.banWordForTag, keywords)
            if (removed.isEmpty()) return emptyList()
            val updated = current.copy(banWordForTag = nextText)
            saveAndSyncConfig(context, updated)
            return removed
        }

        private suspend fun loadPersistedConfig(context: android.content.Context): BiliPaiFeedFilterConfig {
            val raw = PluginStore.getConfigJson(context, BuiltinPluginIds.FEED_FILTER) ?: return BiliPaiFeedFilterConfig()
            return runCatching { decodeFeedFilterConfigWithMigration(raw).first }
                .getOrElse { BiliPaiFeedFilterConfig() }
        }

        internal suspend fun saveAndSyncConfig(context: android.content.Context, updated: BiliPaiFeedFilterConfig) {
            PluginStore.setConfigJson(
                context,
                BuiltinPluginIds.FEED_FILTER,
                encodeFeedFilterConfig(updated),
            )
            val plugin = PluginManager.plugins
                .firstOrNull { it.plugin.id == BuiltinPluginIds.FEED_FILTER }
                ?.plugin as? BiliPaiFeedFilterPlugin
            plugin?.applyExternalConfig(updated)
        }
    }
}

/** 插件配置(默认值对齐 BiliPai) */
@Serializable
data class BiliPaiFeedFilterConfig(
    val minDurationForRcmd: Long = 0,                  // 最小时长(秒), 0 不过滤
    val minPlayForRcmd: Long = 0,                      // 最小播放量, 0 不过滤
    val minLikeRatioForRecommend: Int = 0,             // 最小点赞率(%), 0 不过滤
    val banWordForRecommend: String = "",              // 标题关键词(换行分隔)
    val enableZoneFilter: Boolean = false,             // 是否启用分区关键词过滤（默认关闭）
    val banWordForZone: String = "",                   // 分区关键词(tname, 换行分隔)
    val banWordForTag: String = "",                    // 视频标签关键词(tag_name, 换行分隔)
    val recommendBlockedMids: Map<Long, String> = emptyMap(), // 本地推荐屏蔽用户
    val whitelistMids: Map<Long, String> = emptyMap(), // 白名单用户
    val exemptFilterForFollowed: Boolean = true,       // 已关注豁免
    val filterSponsored: Boolean = false,              // 过滤广告推广（内置词库，默认关闭）
    val filterClickbait: Boolean = false,              // 过滤标题党（内置词库，默认关闭）
    val blockCourseVideos: Boolean = false,            // 屏蔽课堂视频（默认关闭）
    val blockChargingVideos: Boolean = false,          // 屏蔽充电专属视频（默认关闭）
    val applyToHotVideos: Boolean = false,             // 应用于热门
    val applyToRankVideos: Boolean = false,            // 应用于排行榜
    val applyToSearch: Boolean = false,                // 应用于搜索
    val enableDanmakuFilter: Boolean = true,           // 启用弹幕用户ID/哈希与旧弹幕词屏蔽
    val danmakuBlockedUserIds: String = "",            // 弹幕屏蔽用户ID/哈希(逗号或换行分隔)
    val enableDanmakuHighlight: Boolean = false,       // 启用同传/翻译弹幕高亮（默认关闭）
    val danmakuHighlightKeywords: String = "【,】,同传,翻译", // 同传高亮关键词(逗号或换行分隔)
)

internal fun splitDanmakuTokens(value: String): List<String> =
    value.split(',', '，', '\n', '\r')
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()

/** 仅用于从旧版「弹幕增强」插件（id=danmaku_enhance）一次性读取并迁移配置。 */
@Serializable
internal data class LegacyDanmakuEnhanceConfig(
    val enableFilter: Boolean = true,
    val enableHighlight: Boolean = true,
    val blockedKeywords: String = "剧透,前方高能",
    val blockedUserIds: String = "",
    val highlightKeywords: String = "【,】,同传,翻译",
)

internal data class LegacyDanmakuEnhanceMigrationResult(
    val config: BiliPaiFeedFilterConfig,
    val legacyDanmakuKeywords: List<String>,
)

internal fun mergeLegacyDanmakuEnhanceConfig(
    current: BiliPaiFeedFilterConfig,
    legacy: LegacyDanmakuEnhanceConfig,
    legacyEnabled: Boolean,
): LegacyDanmakuEnhanceMigrationResult {
    val mergedBlockedUsers = (
        splitDanmakuTokens(current.danmakuBlockedUserIds) +
            splitDanmakuTokens(legacy.blockedUserIds)
        ).distinct().joinToString(",")
    val mergedHighlightKeywords = if (legacy.highlightKeywords.isNotBlank()) {
        (
            splitDanmakuTokens(current.danmakuHighlightKeywords) +
                splitDanmakuTokens(legacy.highlightKeywords)
            ).distinct().joinToString(",")
    } else {
        current.danmakuHighlightKeywords
    }
    val nextConfig = current.copy(
        enableDanmakuFilter = if (legacyEnabled) legacy.enableFilter else current.enableDanmakuFilter,
        danmakuBlockedUserIds = mergedBlockedUsers,
        enableDanmakuHighlight = current.enableDanmakuHighlight || (legacyEnabled && legacy.enableHighlight),
        danmakuHighlightKeywords = mergedHighlightKeywords,
    )
    return LegacyDanmakuEnhanceMigrationResult(
        config = nextConfig,
        legacyDanmakuKeywords = splitDanmakuTokens(legacy.blockedKeywords),
    )
}

/** 仅用于从旧版「去广告增强」插件（id=adfilter）一次性读取并迁移配置。 */
@Serializable
internal data class LegacyAdFilterConfig(
    val filterSponsored: Boolean = true,
    val filterClickbait: Boolean = true,
    val filterLowQuality: Boolean = false,
    val minViewCount: Int = 1000,
    val blockedUpNames: List<String> = emptyList(),
    val blockedUpMids: List<Long> = emptyList(),
    val blockedKeywords: List<String> = emptyList(),
    val blockedTagKeywords: List<String> = emptyList(),
)

internal data class LegacyAdFilterMigrationResult(
    val config: BiliPaiFeedFilterConfig,
    val blockedUpNames: Set<String>,
    val blockedUpMids: Set<Long>,
    val legacyAdKeywords: List<String>,
)

internal fun mergeLegacyAdFilterConfig(
    current: BiliPaiFeedFilterConfig,
    legacy: LegacyAdFilterConfig,
    legacyEnabled: Boolean,
): LegacyAdFilterMigrationResult {
    val (mergedTags, _) = mergeZoneBlockKeywords(current.banWordForTag, legacy.blockedTagKeywords)
    val nextMinPlay = if (
        legacyEnabled &&
        legacy.filterLowQuality &&
        current.minPlayForRcmd == 0L &&
        legacy.minViewCount > 0
    ) {
        legacy.minViewCount.toLong()
    } else {
        current.minPlayForRcmd
    }
    val nextConfig = current.copy(
        filterSponsored = current.filterSponsored || (legacyEnabled && legacy.filterSponsored),
        filterClickbait = current.filterClickbait || (legacyEnabled && legacy.filterClickbait),
        minPlayForRcmd = nextMinPlay,
        banWordForTag = mergedTags,
    )
    return LegacyAdFilterMigrationResult(
        config = nextConfig,
        blockedUpNames = legacy.blockedUpNames.map(String::trim).filter(String::isNotEmpty).toSet(),
        blockedUpMids = legacy.blockedUpMids.filter { it > 0L }.toSet(),
        legacyAdKeywords = legacy.blockedKeywords.map(String::trim).filter(String::isNotEmpty).distinct(),
    )
}

private fun Map<Long, String>.toEditorText(): String = entries.joinToString("\n") { (mid, name) ->
    if (name.isBlank() || name == "UID:$mid") mid.toString() else "$name ($mid)"
}

/**
 * 推荐流过滤规则(纯函数, 便于单元测试)。
 * 还原 BiliPai RecommendFilter: 白名单 → 时长 → 播放量/点赞率 → 标题关键词 → 屏蔽用户 → 分区关键词。
 * 返回 true 表示显示, false 表示隐藏。
 */
internal fun shouldShowFeedItem(
    config: BiliPaiFeedFilterConfig,
    item: VideoItem,
    feedKind: FeedKind,
    rcmdRegExp: Regex?,
    zoneRegExp: Regex?
): Boolean = feedItemFilterReason(config, item, feedKind, rcmdRegExp, zoneRegExp) == null

internal object VideoZoneCatalog {
    private val parentNamesByTid = mapOf(
        1 to "动画", 13 to "番剧", 167 to "国创", 3 to "音乐", 129 to "舞蹈", 4 to "游戏",
        36 to "知识", 188 to "科技", 234 to "运动", 223 to "汽车", 160 to "生活",
        211 to "美食", 217 to "动物圈", 119 to "鬼畜", 155 to "时尚", 202 to "资讯",
        5 to "娱乐", 181 to "影视", 177 to "纪录片", 23 to "电影", 11 to "电视剧",
    )

    // B 站视频接口返回的 tid 绝大多数为二级子分区 ID，映射到“主分区 + 子分区”便于按大类或子类关键词命中。
    private val subZoneEntriesByTid = mapOf(
        // 动画 (1)
        24 to (1 to "MAD·AMV"), 25 to (1 to "MMD·3D"), 47 to (1 to "短片·手书"),
        257 to (1 to "配音"), 210 to (1 to "手办·模玩"), 86 to (1 to "特摄"),
        253 to (1 to "动漫杂谈"), 27 to (1 to "综合"),
        // 番剧 (13) / 国创 (167)
        33 to (13 to "连载动画"), 32 to (13 to "完结动画"), 51 to (13 to "资讯"), 152 to (13 to "官方延伸"),
        153 to (167 to "国产动画"), 168 to (167 to "国产原创相关"), 169 to (167 to "布袋戏"),
        195 to (167 to "动态漫·广播剧"), 170 to (167 to "资讯"),
        // 音乐 (3)
        28 to (3 to "原创音乐"), 31 to (3 to "翻唱"), 30 to (3 to "VOCALOID·UTAU"),
        59 to (3 to "演奏"), 193 to (3 to "MV"), 29 to (3 to "音乐现场"),
        130 to (3 to "音乐综合"), 243 to (3 to "乐评盘点"), 244 to (3 to "音乐教学"),
        266 to (3 to "AI音乐"), 265 to (3 to "电台"),
        // 舞蹈 (129)
        20 to (129 to "宅舞"), 198 to (129 to "街舞"), 199 to (129 to "明星舞蹈"),
        200 to (129 to "国风舞蹈"), 255 to (129 to "手势·网红舞"), 154 to (129 to "舞蹈综合"), 156 to (129 to "舞蹈教程"),
        // 游戏 (4)
        17 to (4 to "单机游戏"), 171 to (4 to "电子竞技"), 172 to (4 to "手机游戏"),
        65 to (4 to "网络游戏"), 173 to (4 to "桌游棋牌"), 121 to (4 to "GMV"),
        136 to (4 to "音游"), 19 to (4 to "Mugen"),
        // 知识 (36)
        201 to (36 to "科学科普"), 124 to (36 to "社科·法律·心理"), 228 to (36 to "人文历史"),
        207 to (36 to "财经商业"), 208 to (36 to "校园学习"), 209 to (36 to "职业职场"),
        229 to (36 to "设计·创意"), 122 to (36 to "野生技能协会"),
        // 科技 (188)
        95 to (188 to "数码"), 230 to (188 to "软件应用"), 231 to (188 to "计算机技术"),
        232 to (188 to "科工机械"), 233 to (188 to "极客DIY"),
        // 运动 (234)
        235 to (234 to "篮球"), 249 to (234 to "足球"), 164 to (234 to "健身"),
        236 to (234 to "竞技体育"), 237 to (234 to "运动文化"), 238 to (234 to "运动综合"),
        // 汽车 (223)
        258 to (223 to "汽车知识科普"), 245 to (223 to "赛车"), 246 to (223 to "改装玩车"),
        247 to (223 to "新能源车"), 248 to (223 to "房车"), 240 to (223 to "摩托车"),
        227 to (223 to "购车攻略"), 176 to (223 to "汽车生活"),
        // 生活 (160)
        138 to (160 to "搞笑"), 254 to (160 to "亲子"), 250 to (160 to "出行"),
        251 to (160 to "三农"), 239 to (160 to "家居房产"), 161 to (160 to "手工"),
        162 to (160 to "绘画"), 21 to (160 to "日常"),
        // 美食 (211)
        76 to (211 to "美食制作"), 212 to (211 to "美食侦探"), 213 to (211 to "美食测评"),
        214 to (211 to "田园美食"), 215 to (211 to "美食记录"),
        // 动物圈 (217)
        218 to (217 to "喵星人"), 219 to (217 to "汪星人"), 222 to (217 to "小宠异宠"),
        221 to (217 to "野生动物"), 220 to (217 to "动物二创"), 75 to (217 to "动物综合"),
        // 鬼畜 (119)
        22 to (119 to "鬼畜调教"), 26 to (119 to "音MAD"), 126 to (119 to "人力VOCALOID"),
        216 to (119 to "鬼畜剧场"), 127 to (119 to "教程演示"),
        // 时尚 (155)
        157 to (155 to "美妆护肤"), 252 to (155 to "仿妆cos"), 158 to (155 to "穿搭"), 159 to (155 to "时尚潮流"),
        // 资讯 (202)
        203 to (202 to "热点"), 204 to (202 to "环球"), 205 to (202 to "社会"), 206 to (202 to "综合"),
        // 娱乐 (5)
        71 to (5 to "综艺"), 241 to (5 to "娱乐杂谈"), 242 to (5 to "粉丝创作"), 137 to (5 to "明星综合"),
        // 影视 (181)
        182 to (181 to "影视杂谈"), 183 to (181 to "影视剪辑"), 260 to (181 to "影视整活"),
        259 to (181 to "AI影像"), 85 to (181 to "小剧场"), 184 to (181 to "预告·资讯"),
    )

    fun zoneNames(tid: Int): List<String> {
        parentNamesByTid[tid]?.let { return listOf(it) }
        val (parentTid, subName) = subZoneEntriesByTid[tid] ?: return emptyList()
        return listOfNotNull(parentNamesByTid[parentTid], subName).distinct()
    }
}

internal fun mergeZoneBlockKeywords(
    current: String,
    added: Collection<String>,
): Pair<String, List<String>> {
    val existing = current.lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .toMutableList()
    val actuallyAdded = mutableListOf<String>()
    added.map(String::trim)
        .filter(String::isNotEmpty)
        .forEach { word ->
            if (existing.none { it.equals(word, ignoreCase = true) }) {
                existing.add(word)
                actuallyAdded.add(word)
            }
        }
    return existing.joinToString("\n") to actuallyAdded
}

internal fun removeZoneBlockKeywordsText(
    current: String,
    removed: Collection<String>,
): Pair<String, List<String>> {
    val targets = removed.map(String::trim).filter(String::isNotEmpty)
    if (targets.isEmpty()) return current to emptyList()
    val kept = mutableListOf<String>()
    val actuallyRemoved = mutableListOf<String>()
    current.lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .forEach { word ->
            if (targets.any { it.equals(word, ignoreCase = true) }) {
                actuallyRemoved.add(word)
            } else {
                kept.add(word)
            }
        }
    return kept.joinToString("\n") to actuallyRemoved
}

internal fun zoneNamesForVideo(item: VideoItem): List<String> = buildList {
    item.tname.takeIf { it.isNotBlank() }?.let(::add)
    if (item.tid > 0) {
        VideoZoneCatalog.zoneNames(item.tid).forEach { name ->
            if (name !in this) add(name)
        }
    }
}

private fun feedItemFilterReason(
    config: BiliPaiFeedFilterConfig,
    item: VideoItem,
    feedKind: FeedKind,
    rcmdRegExp: Regex?,
    zoneRegExp: Regex?,
): ContentFilterReason? = feedItemFilterMatch(config, item, feedKind, rcmdRegExp, zoneRegExp)?.first

private fun firstMatchingBanWordLine(raw: String, candidates: Collection<String>): String? {
    if (raw.isBlank() || candidates.isEmpty()) return null
    raw.lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .forEach { line ->
            val pattern = if (line.contains('|') && !line.startsWith("(")) "($line)" else line
            val regex = runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }.getOrNull() ?: return@forEach
            if (candidates.any { it.isNotBlank() && regex.containsMatchIn(it) }) return line
        }
    return null
}

private fun isCourseVideoItem(item: VideoItem): Boolean =
    item.isLessonVideo ||
        item.contentType.equals("ketang", ignoreCase = true) ||
        item.contentType.equals("cheese", ignoreCase = true) ||
        item.badges.any { badge ->
            val text = badge.text.trim()
            text == "课堂" || text == "课程"
        }

private fun isChargingVideoItem(item: VideoItem): Boolean =
    item.isChargingArc ||
        item.isChargeVideo ||
        item.isUpowerExclusive ||
        item.isUpowerExclusiveWithQa ||
        item.elecArcType == 1 ||
        item.chargingPay?.level != null ||
        (item.rights?.ugcPay ?: 0) > 0 ||
        (item.rights?.ugcPayPreview ?: 0) > 0 ||
        item.badges.any { it.text.contains("充电") }

private fun feedItemFilterMatch(
    config: BiliPaiFeedFilterConfig,
    item: VideoItem,
    feedKind: FeedKind,
    rcmdRegExp: Regex?,
    zoneRegExp: Regex?,
): Pair<ContentFilterReason, String>? {
    // 按来源开关: BiliPai 的「过滤器也应用于热门/排行/搜索」
    val allowedByKind = when (feedKind) {
        FeedKind.HOME_POPULAR -> config.applyToHotVideos
        FeedKind.HOME_RANK -> config.applyToRankVideos
        FeedKind.SEARCH -> config.applyToSearch
        else -> true
    }
    if (!allowedByKind) return null

    val mid = item.owner.mid
    // 白名单: 最高优先级豁免
    if (mid > 0L && config.whitelistMids.containsKey(mid)) return null

    // 已关注豁免(仅推荐流, 与 BiliPai filter() 一致; 其余来源用 filterAll 无豁免)
    if (feedKind == FeedKind.HOME_RECOMMEND && item.isFollowed && config.exemptFilterForFollowed) {
        return null
    }

    // 商业推广 / 标题党内置词库过滤（自原去广告增强插件合并，遵循上方过滤范围与豁免开关）
    if (config.filterSponsored) {
        AD_KEYWORDS.firstOrNull { item.title.contains(it, ignoreCase = true) }?.let { keyword ->
            return ContentFilterReason.SPONSORED to keyword
        }
    }
    if (config.filterClickbait) {
        CLICKBAIT_KEYWORDS.firstOrNull { item.title.contains(it, ignoreCase = true) }?.let { keyword ->
            return ContentFilterReason.CLICKBAIT to keyword
        }
    }

    // 课堂 / 充电专属视频屏蔽（遵循上方过滤范围与豁免开关）
    if (config.blockCourseVideos && isCourseVideoItem(item)) {
        return ContentFilterReason.CATEGORY to "课堂"
    }
    if (config.blockChargingVideos && isChargingVideoItem(item)) {
        return ContentFilterReason.CATEGORY to "充电专属"
    }

    // 时长过滤: duration > 0 && < minDuration
    val hasVideoStatistics = item.contentType !in setOf("bangumi", "picture")
    if (hasVideoStatistics && item.duration > 0 && item.duration < config.minDurationForRcmd) {
        return ContentFilterReason.DURATION to "${item.duration}s < ${config.minDurationForRcmd}s"
    }

    // 播放量 / 点赞率(整数乘法, 避免浮点)
    val view = item.stat.view.toLong()
    val like = item.stat.like.toLong()
    if (hasVideoStatistics && view >= 0) {
        if (view < config.minPlayForRcmd) {
            return ContentFilterReason.PLAY_COUNT to "$view < ${config.minPlayForRcmd}"
        }
        if (like > -1 && like * 100L < config.minLikeRatioForRecommend * view) {
            return ContentFilterReason.LIKE_RATIO to "< ${config.minLikeRatioForRecommend}%"
        }
    }

    // 标题关键词
    if (rcmdRegExp != null && rcmdRegExp.containsMatchIn(item.title)) {
        val rule = firstMatchingBanWordLine(config.banWordForRecommend, listOf(item.title))
            ?: rcmdRegExp.find(item.title)?.value.orEmpty()
        return ContentFilterReason.TITLE_PATTERN to rule
    }

    // 本地屏蔽用户
    if (mid > 0L && config.recommendBlockedMids.isNotEmpty() && config.recommendBlockedMids.containsKey(mid)) {
        return ContentFilterReason.BLOCKED_USER to ""
    }

    // 分区关键词(tname)。PC feed_version=V1 常缺 tname，需用 tid 映射兜底。
    val zoneNames = zoneNamesForVideo(item)
    if (zoneNames.isNotEmpty() && zoneRegExp != null && zoneNames.any { zoneRegExp.containsMatchIn(it) }) {
        val rule = firstMatchingBanWordLine(config.banWordForZone, zoneNames)
            ?: zoneNames.firstNotNullOfOrNull { zoneRegExp.find(it)?.value }.orEmpty()
        return ContentFilterReason.CATEGORY to rule
    }

    return null
}
