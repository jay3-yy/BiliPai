package com.android.purebilibili.feature.settings

import android.app.Application
import com.android.purebilibili.core.ai.containsSensitiveAiSecret
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.store.home.DynamicSettingsStore
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.repository.DynamicRepository
import com.android.purebilibili.data.repository.OnDemandRequestCache
import com.android.purebilibili.data.repository.durationSeconds
import com.android.purebilibili.feature.dynamic.filterDynamicFeedItems
import com.android.purebilibili.feature.dynamic.shouldKeepDynamicBySharedRules
import com.android.purebilibili.feature.dynamic.toFilterState
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

private val digestRequests = OnDemandRequestCache<AccountSessionIdentity, List<DynamicItem>>(
    maxEntries = 1, maxAgeMs = 0L,
)

internal suspend fun loadAssistantDynamicDigest(
    app: Application,
    identity: AccountSessionIdentity,
    accountLabel: String,
    granularity: PersonalContextGranularity,
): PersonalContextAttachment {
    val items = digestRequests.getOrLoad(identity) {
        val rules = ContentFilterRules.current.filterNotNull().first()
        val types = DynamicSettingsStore.observeFeedTypeFilters(app).first().toFilterState(null)
        val feed = mutableListOf<DynamicItem>()
        var offset = ""
        val start = java.time.LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toEpochSecond()
        for (page in 1..3) {
            if (TokenManager.accountIdentity.value != identity) throw CancellationException("Account changed")
            val response = DynamicRepository.loadDynamicPage(
                offset = offset, includeCommentPreviews = false,
            )
            if (response.isFailure && feed.isNotEmpty()) {
                response.exceptionOrNull()?.let { if (it is CancellationException) throw it }
                break
            }
            val result = response.getOrThrow()
            if (TokenManager.accountIdentity.value != identity) throw CancellationException("Account changed")
            feed += result.items.filter { it.visible && shouldKeepDynamicBySharedRules(it, rules) }
            if (!result.hasMore || result.nextOffset.isBlank() || result.nextOffset == offset ||
                result.items.none { (it.modules.module_author?.pub_ts ?: 0L) >= start }
            ) break
            offset = result.nextOffset
        }
        filterDynamicFeedItems(feed, types, null)
    }
    return buildAssistantDynamicDigest(items, granularity, accountLabel, identity.generation)
}

internal fun buildAssistantDynamicDigest(
    items: List<DynamicItem>,
    granularity: PersonalContextGranularity,
    accountLabel: String,
    generation: Long,
    nowMs: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): PersonalContextAttachment {
    val date = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    val start = date.atStartOfDay(zone).toEpochSecond()
    val upperSec = nowMs / 1000L + 300L
    val today = items.asSequence()
        .filter { it.visible && it.id_str.isNotBlank() }
        .filter { (it.modules.module_author?.pub_ts ?: 0L) in start..upperSec }
        .distinctBy { it.id_str }
        .sortedByDescending { it.modules.module_author?.pub_ts }
        .toList()
    val samples = today.mapNotNull { item ->
        val author = item.modules.module_author ?: return@mapNotNull null
        val content = item.modules.module_dynamic ?: return@mapNotNull null
        val archive = content.major?.archive
        val opus = content.major?.opus
        val title = sanitizeInlineText(
            listOf(archive?.title, opus?.title, content.desc?.text, opus?.summary?.text, author.pub_action)
                .firstOrNull { !it.isNullOrBlank() }.orEmpty(), 72,
        )
        val name = sanitizeInlineText(author.name, 28)
        if (title.isBlank() || containsSensitiveAiSecret(title, name)) return@mapNotNull null
        val clock = Instant.ofEpochSecond(author.pub_ts).atZone(zone).toLocalTime().toString().take(5)
        val video = archive?.takeIf { it.bvid.isNotBlank() }?.let {
            AssistantVideo(it.bvid, title, name, durationSeconds(it.duration_text), it.cover, dateLabel = clock)
        }
        PersonalContextSampleItem(
            id = item.id_str,
            title = title,
            subtitle = listOf(name, clock, archive?.duration_text.orEmpty()).filter { it.isNotBlank() }.joinToString(" · "),
            badge = if (video == null) "动态" else "视频",
            bvid = video?.bvid.orEmpty(),
            video = video,
        )
    }
    val videos = samples.count { it.video != null }
    return PersonalContextAttachment(
        source = PersonalContextSource.DYNAMIC_DIGEST,
        granularity = granularity,
        scopeLabel = "$date · 最近最多 3 页",
        accountDisplayLabel = accountLabel,
        accountPurposeLabel = "主账号（$accountLabel）",
        dataAccountScope = "dynamic_gen_$generation",
        accountGeneration = generation,
        totalObservedCount = samples.size,
        summaryLines = listOf(
            "按本地日期统计已读取的关注动态，可能未覆盖全天。共 ${samples.size} 条可读更新，视频 $videos 条，其他 ${samples.size - videos} 条。",
            "明细最多保留最新 $MAX_PERSONAL_CONTEXT_SAMPLE_ITEMS 条，文字仅为节选。",
        ),
        sampleItems = samples.take(MAX_PERSONAL_CONTEXT_SAMPLE_ITEMS),
        fetchedAtMs = nowMs,
    )
}
