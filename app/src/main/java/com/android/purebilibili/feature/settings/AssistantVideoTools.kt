package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Immutable
import com.android.purebilibili.core.ai.AiToolArgRule
import com.android.purebilibili.core.ai.AiToolArgType
import com.android.purebilibili.core.ai.AiToolDataScope
import com.android.purebilibili.core.ai.AiToolDescriptor
import com.android.purebilibili.core.ai.AiToolEntrySurface
import com.android.purebilibili.core.ai.AiToolValidationResult
import com.android.purebilibili.core.ai.containsSensitiveAiSecret
import com.android.purebilibili.core.ai.sanitizeAiToolResultForModel
import com.android.purebilibili.core.filter.keepsVideo
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.repository.OnDemandRequestCache
import com.android.purebilibili.data.repository.SearchDuration
import com.android.purebilibili.data.repository.SearchOrder
import com.android.purebilibili.data.repository.SearchRepository
import com.android.purebilibili.plugin.sdk.FeedKind
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

internal const val VIDEO_SEARCH_TOOL_ID = "search.video"
internal const val VIDEO_PLAYLIST_TOOL_ID = "playlist.create"
private const val VIDEO_LIMIT = 10
private const val CLOCK_SKEW_TOLERANCE_SEC = 300L
private val videoId = Regex("BV[0-9A-Za-z]{6,16}")
private val queryTokenSplit = Regex("[\\s，,、/]+")

private fun videoTool(
    id: String,
    description: String,
    scope: AiToolDataScope,
    rules: List<AiToolArgRule>,
) = AiToolDescriptor(
    internalId = id,
    description = description,
    dataScope = scope,
    allowedSurfaces = setOf(AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT),
    requiresUserConfirmation = false,
    argRules = rules,
    parametersSchema = buildJsonObject {
        put("type", "object")
        put("additionalProperties", false)
        putJsonObject("properties") {
            for (rule in rules) putJsonObject(rule.name) {
                if (rule.type == AiToolArgType.INT) {
                    put("type", "integer")
                    put("minimum", rule.minInt)
                    put("maximum", rule.maxInt)
                } else {
                    put("type", "string")
                    put("maxLength", rule.maxLength)
                    rule.allowedValues?.let { values -> putJsonArray("enum") { values.forEach { add(it) } } }
                }
            }
        }
        putJsonArray("required") { rules.filter { it.required }.forEach { add(it.name) } }
    },
)

internal val assistantSearchTool = videoTool(
    VIDEO_SEARCH_TOOL_ID,
    "按 query 搜索 B 站公开视频。days 为最近发布天数，min_minutes 和 max_minutes 为单条时长范围，order 为综合、最新、播放量或收藏量排序。只返回实际匹配的候选。",
    AiToolDataScope.PUBLIC_DATA,
    listOf(
        AiToolArgRule("query", AiToolArgType.STRING, required = true, maxLength = 80),
        AiToolArgRule("days", AiToolArgType.INT, minInt = 1, maxInt = 3650),
        AiToolArgRule("min_minutes", AiToolArgType.INT, minInt = 0, maxInt = 1440),
        AiToolArgRule("max_minutes", AiToolArgType.INT, minInt = 1, maxInt = 1440),
        AiToolArgRule("order", AiToolArgType.STRING, allowedValues = setOf("totalrank", "pubdate", "click", "stow")),
        AiToolArgRule("limit", AiToolArgType.INT, minInt = 1, maxInt = VIDEO_LIMIT),
    ),
)

internal val assistantPlaylistTool = videoTool(
    VIDEO_PLAYLIST_TOOL_ID,
    "按顺序传入英文逗号分隔的 bvids，最多 10 条，只能选真实搜索结果或本轮已共享的历史、动态明细。max_minutes 限制总时长。仅生成预览，用户点击才替换播放队列。",
    AiToolDataScope.APP_LOCAL_STATE,
    listOf(
        AiToolArgRule("bvids", AiToolArgType.STRING, required = true, maxLength = 200),
        AiToolArgRule("max_minutes", AiToolArgType.INT, minInt = 1, maxInt = 1440),
    ),
)

@Immutable
internal data class AssistantVideo(
    val bvid: String,
    val title: String,
    val author: String,
    val duration: Int,
    val cover: String = "",
    val cid: Long = 0L,
    val dateLabel: String = "",
)

@Immutable
internal data class AssistantVideoCard(
    val heading: String,
    val videos: List<AssistantVideo>,
    val personal: Boolean,
    val playlist: Boolean = false,
    val queueError: String? = null,
)

internal data class AssistantVideoQuery(
    val query: String,
    val days: Int?,
    val minMinutes: Int,
    val maxMinutes: Int?,
    val order: SearchOrder,
    val limit: Int,
)

internal fun resolveAssistantSearchDuration(minMinutes: Int, maxMinutes: Int?): SearchDuration = when {
    maxMinutes != null && maxMinutes <= 10 -> SearchDuration.UNDER_10MIN
    minMinutes >= 10 && maxMinutes != null && maxMinutes <= 30 -> SearchDuration.TEN_TO_30MIN
    minMinutes >= 30 && maxMinutes != null && maxMinutes <= 60 -> SearchDuration.THIRTY_TO_60MIN
    minMinutes >= 60 -> SearchDuration.OVER_60MIN
    else -> SearchDuration.ALL
}

internal fun selectAssistantVideos(
    items: List<VideoItem>,
    request: AssistantVideoQuery,
    nowSec: Long,
): List<AssistantVideo> {
    val upperSec = nowSec + CLOCK_SKEW_TOLERANCE_SEC
    return items.asSequence()
        .filter { videoId.matches(it.bvid) && it.title.isNotBlank() }
        .filter { request.days == null || it.pubdate in (nowSec - request.days * 86400L)..upperSec }
        .filter { it.duration >= request.minMinutes * 60 }
        .filter { request.maxMinutes == null || it.duration in 1..(request.maxMinutes * 60) }
        .filterNot { containsSensitiveAiSecret(it.title, it.owner.name) }
        .distinctBy { it.bvid }
        .take(request.limit)
        .map {
            AssistantVideo(
                bvid = it.bvid,
                title = sanitizeInlineText(it.title, 96),
                author = sanitizeInlineText(it.owner.name, 32),
                duration = it.duration.coerceAtLeast(0),
                cover = it.pic,
                cid = it.cid,
                dateLabel = if (it.pubdate in 1..upperSec) {
                    Instant.ofEpochSecond(it.pubdate).atZone(ZoneId.systemDefault()).toLocalDate().toString()
                } else "",
            )
        }.toList()
}

private val videoRequests = OnDemandRequestCache<Pair<AccountSessionIdentity, AssistantVideoQuery>, List<AssistantVideo>>(
    maxEntries = 4, maxAgeMs = 0L,
)

internal suspend fun searchAssistantVideos(
    identity: AccountSessionIdentity,
    request: AssistantVideoQuery,
): List<AssistantVideo> = videoRequests.getOrLoad(identity to request) {
    withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis() / 1000L
        val rules = ContentFilterRules.current.filterNotNull().first()
        val videos = mutableListOf<VideoItem>()
        var selected = emptyList<AssistantVideo>()
        val searchDuration = resolveAssistantSearchDuration(request.minMinutes, request.maxMinutes)
        for (page in 1..2) {
            if (identity != TokenManager.accountIdentity.value) throw CancellationException("Account changed")
            val result = SearchRepository.search(
                keyword = request.query, order = request.order, duration = searchDuration, page = page,
                pubBegin = request.days?.let { now - it * 86400L },
                pubEnd = request.days?.let { now + CLOCK_SKEW_TOLERANCE_SEC },
            )
            if (result.isFailure && selected.isNotEmpty()) {
                result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
                break
            }
            val (items, info) = result.getOrThrow()
            if (identity != TokenManager.accountIdentity.value) throw CancellationException("Account changed")
            videos += items.filter { rules.keepsVideo(it, FeedKind.SEARCH) }
            selected = selectAssistantVideos(videos, request, now)
            if (!info.hasMore || selected.size >= request.limit) break
        }
        selected
    }
}

internal fun PersonalContextAttachment.videoCandidates(): List<AssistantVideo> {
    if (granularity != PersonalContextGranularity.SCOPED_SAMPLE) return emptyList()
    return sampleItems.filter { it.included }.mapNotNull { it.video }
        .filter { videoId.matches(it.bvid) }.distinctBy { it.bvid }
}

internal fun assistantVideoPayload(videos: List<AssistantVideo>): String = sanitizeAiToolResultForModel(
    buildJsonObject {
        putJsonArray("videos") {
            for (video in videos) addJsonObject {
                put("bvid", video.bvid)
                put("title", video.title)
                put("author", video.author)
                put("seconds", video.duration)
                put("date", video.dateLabel)
            }
        }
    }.toString(),
)

// Only host-resolved candidates live in this turn. The model cannot supply URLs, metadata or commands.
internal class AssistantVideoSession(
    attachment: PersonalContextAttachment?,
    previousPublicVideos: List<AssistantVideo>,
    private val question: String = "",
    private val search: suspend (AssistantVideoQuery) -> List<AssistantVideo>,
) {
    private val hasPrivateContext = attachment != null
    private val personal = attachment?.videoCandidates().orEmpty()
    private val candidates = (previousPublicVideos + personal).associateByTo(linkedMapOf()) { it.bvid }
    private var searches = 0
    var card: AssistantVideoCard? = if (personal.isEmpty()) null else AssistantVideoCard(
        if (attachment?.source == PersonalContextSource.DYNAMIC_DIGEST) "今日动态中的视频" else "历史视频",
        personal.take(VIDEO_LIMIT), personal = true,
    )
        private set

    suspend fun execute(call: AiToolValidationResult.Valid): SettingsToolExecutionOutcome {
        val args = call.normalizedArgs
        fun failure(message: String): SettingsToolExecutionOutcome {
            if (call.internalId == VIDEO_PLAYLIST_TOOL_ID) {
                card = card?.copy(queueError = message)
            }
            return SettingsToolExecutionOutcome(
                call.callId, call.adapterName, false, buildJsonObject { put("error", message) }.toString(),
                activitySummary = message,
            )
        }
        val maxMinutes = args["max_minutes"]?.intOrNull
        val result = when (call.internalId) {
            VIDEO_SEARCH_TOOL_ID -> {
                val query = args["query"]?.content.orEmpty().trim()
                val minMinutes = args["min_minutes"]?.intOrNull ?: 0
                if (query.isBlank() || (maxMinutes != null && minMinutes > maxMinutes)) {
                    return failure("请检查搜索词与时长范围")
                }
                val queryTerms = query.split(queryTokenSplit).filter { it.isNotBlank() }
                if (hasPrivateContext && (queryTerms.isEmpty() || queryTerms.any { !question.contains(it, ignoreCase = true) })) {
                    return failure("附带个人数据时，只能搜索本次问题中明确写出的关键词")
                }
                if (++searches > 3) return failure("本轮已达到搜索次数上限")
                val request = AssistantVideoQuery(
                    query, args["days"]?.intOrNull, minMinutes, maxMinutes,
                    SearchOrder.entries.firstOrNull { it.value == args["order"]?.content } ?: SearchOrder.TOTALRANK,
                    args["limit"]?.intOrNull ?: 6,
                )
                val hits = try {
                    search(request)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    return failure("站内搜索失败，请稍后重试")
                }
                for (video in hits) candidates[video.bvid] = video
                AssistantVideoCard("搜索「$query」", hits, personal = false)
            }
            VIDEO_PLAYLIST_TOOL_ID -> {
                val ids = args["bvids"]?.content.orEmpty()
                    .split(',', '，')
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                if (ids.isEmpty() || ids.size > VIDEO_LIMIT || ids.any { it !in candidates }) {
                    return failure("请选择最多 10 条已返回的真实视频")
                }
                var remaining = maxMinutes?.times(60)
                val chosen = ids.map { candidates.getValue(it) }.filter { video ->
                    val budget = remaining ?: return@filter true
                    if (video.duration !in 1..budget) return@filter false
                    remaining = budget - video.duration
                    true
                }
                if (chosen.isEmpty()) return failure("没有已知时长且符合总时长限制的视频")
                AssistantVideoCard("播放列表预览", chosen, personal = chosen.any { it in personal }, playlist = true)
            }
            else -> return failure("不支持的视频操作")
        }
        if (result.playlist || card?.playlist != true && (result.videos.isNotEmpty() || card == null)) card = result
        return SettingsToolExecutionOutcome(
            call.callId, call.adapterName, true, assistantVideoPayload(result.videos),
            activitySummary = if (result.playlist) "已生成播放列表预览 · ${result.videos.size} 条"
                else "站内搜索 · ${result.videos.size} 条匹配",
        )
    }
}
