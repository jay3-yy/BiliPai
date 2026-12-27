package com.android.purebilibili.core.store

import android.content.Context
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.flow.*

private const val DEFAULT_HIDE_AI_REPLIES = true

enum class AiReplyEngineMode(val prefValue: String) {
    HEURISTIC("heuristic"),
    DUAL_ENGINE("dual_engine");

    companion object {
        fun fromPref(raw: String?): AiReplyEngineMode =
            entries.firstOrNull { it.prefValue == raw } ?: HEURISTIC
    }
}

enum class DualEngineDownloadSource(val prefValue: String) {
    OFFICIAL("official"),
    MIRROR("mirror");

    companion object {
        fun fromPref(raw: String?): DualEngineDownloadSource =
            entries.firstOrNull { it.prefValue == raw } ?: OFFICIAL

        fun fromDialogSelection(
            selectedPref: String?,
            fallback: DualEngineDownloadSource = OFFICIAL,
        ): DualEngineDownloadSource = entries.firstOrNull { it.prefValue == selectedPref } ?: fallback
    }
}

enum class AiReplyDisplayMode(val prefValue: String) {
    FOLD("fold"),
    HIDE("hide");

    companion object {
        fun fromPref(raw: String?): AiReplyDisplayMode =
            entries.firstOrNull { it.prefValue == raw } ?: FOLD
    }
}

enum class ContentFilterScope { VIDEO, COMMENT, DANMAKU, DYNAMIC }
enum class ContentVideoSurface { RECOMMEND, POPULAR, RANK, SEARCH, RELATED, OTHER }

data class ContentVideoKeywordPolicy(
    val whitelist: Set<Long> = emptySet(),
    val exemptFollowed: Boolean = true,
    val applyToPopular: Boolean = false,
    val applyToRank: Boolean = false,
    val applyToSearch: Boolean = false,
    val zonePattern: String = "",
    val zoneKeywords: List<String> = emptyList(),
) {
    fun applies(surface: ContentVideoSurface): Boolean = when (surface) {
        ContentVideoSurface.POPULAR -> applyToPopular
        ContentVideoSurface.RANK -> applyToRank
        ContentVideoSurface.SEARCH -> applyToSearch
        else -> true
    }
}

data class ContentFilterSnapshot(
    val liveAreaBlocksRecommendOnly: Boolean = true,
    val keywords: List<String> = emptyList(),
    val scopes: Set<ContentFilterScope> = setOf(ContentFilterScope.COMMENT),
    val blockedMids: Set<Long> = emptySet(),
    val blockGoodsReplies: Boolean = false,
    val keywordFilteringEnabled: Boolean = false,
    val videoTitlePattern: String = "",
    val adVideoKeywords: List<String> = emptyList(),
    val adFilteringEnabled: Boolean = false,
    val legacyDanmakuKeywords: List<String> = emptyList(),
    val danmakuFilteringEnabled: Boolean = false,
    val videoPolicy: ContentVideoKeywordPolicy = ContentVideoKeywordPolicy(),
    val hideAiReplies: Boolean = DEFAULT_HIDE_AI_REPLIES,
    val aiReplyDisplayMode: AiReplyDisplayMode = AiReplyDisplayMode.FOLD,
    val aiReplyEngineMode: AiReplyEngineMode = AiReplyEngineMode.HEURISTIC,
    val dualEngineAiThreshold: Float = com.android.purebilibili.data.repository.dualengine.DualEngineFilterConfig.DEFAULT_AI_THRESHOLD,
    val dualEngineDownloadSource: DualEngineDownloadSource = DualEngineDownloadSource.OFFICIAL,
    val dualEngineRevision: Int = 0,
    val filterRepeatedReplies: Boolean = false,
    val aiReplyAllowedMids: Set<Long> = emptySet(),
    val aiReplyConfirmedMids: Set<Long> = emptySet(),
    val commentBlockRules: CommentBlockRules = CommentBlockRules(),
    val recommendationBlocks: RecommendationBlockRules = RecommendationBlockRules(),
    val liveBlocks: LiveBlockRules = LiveBlockRules(),
) {
    private val titleRegex by lazy { compileContentTitlePattern(videoTitlePattern) }
    private val zoneRegex by lazy {
        videoPolicy.zonePattern.takeIf { it.isNotBlank() }?.let {
            runCatching { Regex(it, RegexOption.IGNORE_CASE) }.getOrNull()
        }
    }
    private val sharedKeywordMatcher by lazy { ContentKeywordMatcher.compile(keywords) }

    fun matchesSharedKeywords(text: String): Boolean = sharedKeywordMatcher.matches(text)

    fun firstMatchingSharedKeyword(text: String): String? = sharedKeywordMatcher.firstMatch(text)

    fun firstMatchingTitlePattern(title: String): String? {
        videoTitlePattern.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .forEach { line ->
                val pattern = if (line.contains('|') && !line.startsWith("(")) "($line)" else line
                val matched = runCatching { Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(title) }.getOrDefault(false)
                if (matched) return line
            }
        return titleRegex?.find(title)?.value
    }

    fun firstMatchingZoneKeyword(zoneNames: Collection<String>): String? {
        if (zoneNames.isEmpty()) return null
        videoPolicy.zoneKeywords
            .asSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .forEach { line ->
                val pattern = if (line.contains('|') && !line.startsWith("(")) "($line)" else line
                val regex = runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }.getOrNull() ?: return@forEach
                if (zoneNames.any { it.isNotBlank() && regex.containsMatchIn(it) }) return line
            }
        val regex = zoneRegex ?: return null
        return zoneNames.firstNotNullOfOrNull { zone ->
            zone.takeIf { it.isNotBlank() }?.let { regex.find(it)?.value }
        }
    }

    fun firstMatchingAdKeyword(title: String): String? =
        adVideoKeywords.firstOrNull { it.isNotBlank() && title.contains(it, ignoreCase = true) }

    fun blocksText(text: String, scope: ContentFilterScope): Boolean =
        (keywordFilteringEnabled && scope in scopes && matchesSharedKeywords(text)) ||
            (scope == ContentFilterScope.VIDEO && (
                (keywordFilteringEnabled && titleRegex?.containsMatchIn(text) == true) ||
                    (adFilteringEnabled && adVideoKeywords.any { text.contains(it, ignoreCase = true) })
                )) ||
            (scope == ContentFilterScope.DANMAKU && danmakuFilteringEnabled &&
                legacyDanmakuKeywords.any { text.contains(it, ignoreCase = true) })

    val effectiveDanmakuKeywords: List<String> get() =
        (keywords.takeIf { keywordFilteringEnabled && ContentFilterScope.DANMAKU in scopes }.orEmpty() +
            legacyDanmakuKeywords.takeIf { danmakuFilteringEnabled }.orEmpty()).distinct()

    fun blocksUser(mid: Long): Boolean = mid in blockedMids

    fun blocksVideo(
        title: String, mid: Long, followed: Boolean = false,
        surface: ContentVideoSurface = ContentVideoSurface.OTHER,
        zoneNames: Collection<String> = emptyList(),
    ): Boolean = videoFilterReason(title, mid, followed, surface, zoneNames) != null

    fun videoFilterReason(
        title: String, mid: Long, followed: Boolean = false,
        surface: ContentVideoSurface = ContentVideoSurface.OTHER,
        zoneNames: Collection<String> = emptyList(),
    ): ContentFilterReason? {
        val contentAllowed = keywordFilteringEnabled && mid !in videoPolicy.whitelist &&
            !(surface == ContentVideoSurface.RECOMMEND && followed && videoPolicy.exemptFollowed)
        return when {
            blocksUser(mid) -> ContentFilterReason.BLOCKED_USER
            contentAllowed && ContentFilterScope.VIDEO in scopes && matchesSharedKeywords(title) ->
                ContentFilterReason.KEYWORD
            contentAllowed && videoPolicy.applies(surface) && titleRegex?.containsMatchIn(title) == true ->
                ContentFilterReason.TITLE_PATTERN
            contentAllowed && videoPolicy.applies(surface) && zoneRegex != null &&
                zoneNames.any { it.isNotBlank() && zoneRegex!!.containsMatchIn(it) } ->
                ContentFilterReason.CATEGORY
            adFilteringEnabled && adVideoKeywords.any { title.contains(it, true) } -> ContentFilterReason.AD_TITLE
            else -> null
        }
    }
}

internal fun mergeCommentFilterSnapshots(
    shared: Flow<ContentFilterSnapshot?>,
    local: Flow<CommentBlockRules?>,
): Flow<ContentFilterSnapshot> = combine(shared, local) { sharedRules, localRules ->
    if (localRules == null) sharedRules
    else (sharedRules ?: ContentFilterSnapshot(hideAiReplies = false)).copy(commentBlockRules = localRules)
}.filterNotNull().distinctUntilChanged()

/** 设置由进程作用域读取，绘制阶段使用已发布的规则快照。 */
object ContentFilterRules {
    private val words = stringPreferencesKey("content.shared_keywords")
    private val scopeKey = stringSetPreferencesKey("content.shared_keyword_scopes")
    private val legacyWords = stringPreferencesKey(ContentDisplaySettings.COMMENT_BLOCKED_KEYWORDS)
    private val commentBlockEnabled = booleanPreferencesKey("content.local_comment_block_enabled")
    private val commentBlockMentionMode = intPreferencesKey("content.local_comment_block_mention_mode")
    private val commentBlockPureEmotionOnly = booleanPreferencesKey("content.local_comment_block_pure_emotion_only")
    private val commentBlockMaxLevel = intPreferencesKey("content.local_comment_block_max_level")
    private val commentBlockKeys = mapOf(
        CommentBlockRuleType.AUTHOR to stringSetPreferencesKey("content.local_comment_block_authors"),
        CommentBlockRuleType.NICKNAME to stringSetPreferencesKey("content.local_comment_block_nicknames"),
        CommentBlockRuleType.EXACT_NICKNAME to stringSetPreferencesKey("content.local_comment_block_exact_nicknames"),
        CommentBlockRuleType.KEYWORD to stringSetPreferencesKey("content.local_comment_block_keywords"),
    )
    private val repeatedReplies = booleanPreferencesKey("content.filter_repeated_replies")
    private val hideAiReplies = booleanPreferencesKey("content.hide_ai_replies")
    private val aiReplyDisplayMode = stringPreferencesKey("content.ai_reply_display_mode")
    private val aiReplyEngineMode = stringPreferencesKey("content.ai_reply_engine_mode")
    private val dualEngineAiThreshold = floatPreferencesKey("content.dual_engine_ai_threshold")
    private val dualEngineDownloadSource = stringPreferencesKey("content.dual_engine_download_source")
    private val aiReplyAllowedMids = stringSetPreferencesKey("content.ai_reply_allowed_mids")
    private val aiReplyConfirmedMids = stringSetPreferencesKey("content.ai_reply_confirmed_mids")
    private val goods = booleanPreferencesKey(ContentDisplaySettings.BLOCK_GOODS_REPLY)
    private val videoPattern = stringPreferencesKey("content.video_title_pattern")
    private val liveAreaRecommendOnly = booleanPreferencesKey("content.live_area_blocks_recommend_only")
    private val adWords = stringPreferencesKey("content.ad_video_keywords")
    private val danmakuWords = stringPreferencesKey("content.legacy_danmaku_keywords")
    private fun store(context: Context) = MultiProcessPreferences.get(context, "content_display_prefs")

    private val mutableCurrent = MutableStateFlow<ContentFilterSnapshot?>(null)
    val current = mutableCurrent.asStateFlow()
    private val localCommentRules = MutableStateFlow<CommentBlockRules?>(null)
    val commentSnapshots = kotlinx.coroutines.flow.combine(
        mergeCommentFilterSnapshots(current, localCommentRules),
        com.android.purebilibili.data.repository.dualengine.DualEngineAiStore.revision,
    ) { rules, revision ->
        rules.copy(dualEngineRevision = revision)
    }.distinctUntilChanged()
    private val enabled = MutableStateFlow(false)
    private val adEnabled = MutableStateFlow(false)
    private val danmakuEnabled = MutableStateFlow(false)
    private val videoPolicy = MutableStateFlow(ContentVideoKeywordPolicy())
    @Volatile private var processCollectorPrepared = false

    fun prepareProcessCollector() { processCollectorPrepared = true }
    fun setKeywordFilteringEnabled(value: Boolean) { enabled.value = value }
    fun setAdFilteringEnabled(value: Boolean) { adEnabled.value = value }
    fun setDanmakuFilteringEnabled(value: Boolean) { danmakuEnabled.value = value }
    fun setVideoPolicy(value: ContentVideoKeywordPolicy) { videoPolicy.value = value }

    fun observeSettings(context: Context): Flow<ContentFilterSnapshot> = store(context).data.map { prefs ->
        ContentFilterSnapshot(
            keywords = parseCommentKeywords(prefs[words] ?: prefs[legacyWords].orEmpty()),
            scopes = prefs[scopeKey]?.map { ContentFilterScope.valueOf(it) }?.toSet()
                ?: setOf(ContentFilterScope.COMMENT),
            blockGoodsReplies = prefs[goods] ?: false,
            commentBlockRules = prefs.readCommentBlockRules(),
            recommendationBlocks = RecommendationBlockRules.read(prefs),
            liveBlocks = LiveBlockRules.read(prefs),
            liveAreaBlocksRecommendOnly = prefs[liveAreaRecommendOnly] ?: true,
            hideAiReplies = prefs[hideAiReplies] ?: DEFAULT_HIDE_AI_REPLIES,
            aiReplyDisplayMode = AiReplyDisplayMode.fromPref(prefs[aiReplyDisplayMode]),
            aiReplyEngineMode = AiReplyEngineMode.fromPref(prefs[aiReplyEngineMode]),
            dualEngineAiThreshold = com.android.purebilibili.data.repository.dualengine.DualEngineFilterConfig.clampAiThreshold(
                prefs[dualEngineAiThreshold]
                    ?: com.android.purebilibili.data.repository.dualengine.DualEngineFilterConfig.DEFAULT_AI_THRESHOLD,
            ),
            dualEngineDownloadSource = DualEngineDownloadSource.fromPref(prefs[dualEngineDownloadSource]),
            filterRepeatedReplies = prefs[repeatedReplies] ?: false,
            aiReplyAllowedMids = prefs[aiReplyAllowedMids].orEmpty().mapNotNull(String::toLongOrNull).toSet(),
            aiReplyConfirmedMids = prefs[aiReplyConfirmedMids].orEmpty().mapNotNull(String::toLongOrNull).toSet(),
            videoTitlePattern = prefs[videoPattern].orEmpty(),
            adVideoKeywords = parseCommentKeywords(prefs[adWords].orEmpty()),
            legacyDanmakuKeywords = parseCommentKeywords(prefs[danmakuWords].orEmpty()),
        )
    }.distinctUntilChanged()

    internal fun Preferences.readCommentBlockRules() = CommentBlockRules(
        enabled = this[commentBlockEnabled] ?: true,
        mentionMode = CommentBlockMentionMode.fromValue(this[commentBlockMentionMode] ?: 0),
        pureEmotionOnly = this[commentBlockPureEmotionOnly] ?: false,
        maxBlockedLevel = clampCommentBlockMaxLevel(this[commentBlockMaxLevel] ?: COMMENT_BLOCK_LEVEL_OFF),
        authors = this[commentBlockKeys.getValue(CommentBlockRuleType.AUTHOR)].orEmpty(),
        nicknames = this[commentBlockKeys.getValue(CommentBlockRuleType.NICKNAME)].orEmpty(),
        exactNicknames = this[commentBlockKeys.getValue(CommentBlockRuleType.EXACT_NICKNAME)].orEmpty(),
        keywords = this[commentBlockKeys.getValue(CommentBlockRuleType.KEYWORD)].orEmpty(),
    )

    suspend fun collectLocalCommentRules(context: Context) {
        store(context).data.map { it.readCommentBlockRules() }.distinctUntilChanged()
            .collect { localCommentRules.value = it }
    }

    suspend fun commentSnapshot(context: Context): ContentFilterSnapshot =
        if (processCollectorPrepared) {
            commentSnapshots.first()
        } else {
            snapshot(context).copy(
                dualEngineRevision = com.android.purebilibili.data.repository.dualengine.DualEngineAiStore.revision.value,
            )
        }

    /** 由 Application 的进程作用域持有，取消与异常均交还调用方。 */
    suspend fun collect(context: Context, blockedMids: Flow<Set<Long>>) {
        combine(observeSettings(context), blockedMids.distinctUntilChanged(), enabled, adEnabled, danmakuEnabled) { rules, users, active, adActive, dmActive ->
            rules.copy(blockedMids = users, keywordFilteringEnabled = active, adFilteringEnabled = adActive,
                danmakuFilteringEnabled = dmActive)
        }.combine(videoPolicy) { rules, policy -> rules.copy(videoPolicy = policy) }
            .collect { mutableCurrent.value = it }
    }

    suspend fun snapshot(context: Context): ContentFilterSnapshot =
        if (processCollectorPrepared) current.filterNotNull().first()
        else observeSettings(context).first().copy(keywordFilteringEnabled = enabled.value, adFilteringEnabled = adEnabled.value,
            danmakuFilteringEnabled = danmakuEnabled.value)

    suspend fun migrateDanmakuKeywords(context: Context, keywords: List<String>) {
        store(context).edit { if (it[danmakuWords] == null) it[danmakuWords] = keywords.joinToString("\n") }
    }

    suspend fun saveDanmakuKeywords(context: Context, text: String) {
        store(context).edit { it[danmakuWords] = parseCommentKeywords(text).joinToString("\n") }
    }

    suspend fun migrateVideoPattern(context: Context, pattern: String) {
        compileContentTitlePattern(pattern)
        store(context).edit { if (it[videoPattern] == null) it[videoPattern] = pattern }
    }

    suspend fun migrateAdKeywords(context: Context, keywords: List<String>) {
        store(context).edit { if (it[adWords] == null) it[adWords] = keywords.joinToString("\n") }
    }

    suspend fun saveVideoPattern(context: Context, pattern: String) {
        compileContentTitlePattern(pattern)
        store(context).edit { it[videoPattern] = pattern }
    }

    suspend fun saveAdKeywords(context: Context, text: String) {
        store(context).edit { it[adWords] = parseCommentKeywords(text).joinToString("\n") }
    }

    suspend fun updateRecommendationBlocks(
        context: Context,
        field: RecommendationBlockField,
        added: Set<String> = emptySet(),
        removed: Set<String> = emptySet(),
    ): Boolean = store(context).editRecommendationBlocks(field, added, removed)

    suspend fun updateLiveBlocks(
        context: Context,
        field: LiveBlockField,
        added: Set<String> = emptySet(),
        removed: Set<String> = emptySet(),
    ): Boolean = store(context).editLiveBlocks(field, added, removed)

    fun observeLiveAreaBlocksRecommendOnly(context: Context): Flow<Boolean> =
        store(context).data.map { prefs -> prefs[liveAreaRecommendOnly] ?: true }.distinctUntilChanged()

    suspend fun saveLiveAreaBlocksRecommendOnly(context: Context, enabled: Boolean) {
        store(context).edit { prefs -> prefs[liveAreaRecommendOnly] = enabled }
    }

    suspend fun setCommentBlockEnabled(context: Context, enabled: Boolean) {
        store(context).edit { it[commentBlockEnabled] = enabled }
    }

    suspend fun setCommentBlockMentionMode(context: Context, mode: CommentBlockMentionMode) {
        store(context).edit { it[commentBlockMentionMode] = mode.value }
    }

    suspend fun setCommentBlockPureEmotionOnly(context: Context, enabled: Boolean) {
        store(context).edit { it[commentBlockPureEmotionOnly] = enabled }
    }

    suspend fun setCommentBlockMaxLevel(context: Context, maxLevel: Int) {
        store(context).edit { it[commentBlockMaxLevel] = clampCommentBlockMaxLevel(maxLevel) }
    }

    class QuickCommentEdit internal constructor(
        internal val type: CommentBlockRuleType,
        internal val value: String,
        internal val displaced: Set<String>,
        val enabled: Boolean,
    )

    suspend fun addQuickCommentRule(context: Context, type: CommentBlockRuleType, value: String): QuickCommentEdit? {
        var edit: QuickCommentEdit? = null
        store(context).edit { prefs -> edit = addQuickCommentRule(prefs, type, value.trim()) }
        return edit
    }

    internal fun addQuickCommentRule(
        prefs: MutablePreferences, type: CommentBlockRuleType, value: String,
    ): QuickCommentEdit? {
        require(type == CommentBlockRuleType.KEYWORD || type == CommentBlockRuleType.NICKNAME)
        val exactKey = commentBlockKeys.getValue(CommentBlockRuleType.EXACT_NICKNAME)
        val exact = prefs[exactKey].orEmpty()
        if (!applyCommentEdit(prefs, type, setOf(value), emptySet())) return null
        val displaced = if (type == CommentBlockRuleType.NICKNAME) exact - prefs[exactKey].orEmpty() else emptySet()
        return QuickCommentEdit(type, value, displaced, prefs[commentBlockEnabled] ?: true)
    }

    suspend fun undoQuickCommentRule(context: Context, edit: QuickCommentEdit): Boolean {
        var changed = false
        store(context).edit { prefs -> changed = undoQuickCommentRule(prefs, edit) }
        return changed
    }

    internal fun undoQuickCommentRule(prefs: MutablePreferences, edit: QuickCommentEdit): Boolean {
        val key = commentBlockKeys.getValue(edit.type)
        val current = prefs[key].orEmpty()
        if (edit.value !in current) return false
        prefs[key] = current - edit.value
        if (edit.displaced.isNotEmpty()) {
            val exactKey = commentBlockKeys.getValue(CommentBlockRuleType.EXACT_NICKNAME)
            prefs[exactKey] = prefs[exactKey].orEmpty() + edit.displaced
        }
        return true
    }

    suspend fun updateCommentBlockRules(
        context: Context,
        type: CommentBlockRuleType,
        added: Set<String> = emptySet(),
        removed: Set<String> = emptySet(),
    ) {
        store(context).edit { prefs -> applyCommentEdit(prefs, type, added, removed) }
    }

    internal fun applyCommentEdit(
        prefs: MutablePreferences,
        type: CommentBlockRuleType,
        added: Set<String>,
        removed: Set<String>,
    ): Boolean {
        val key = commentBlockKeys.getValue(type)
        val otherNicknameType = when (type) {
            CommentBlockRuleType.NICKNAME -> CommentBlockRuleType.EXACT_NICKNAME
            CommentBlockRuleType.EXACT_NICKNAME -> CommentBlockRuleType.NICKNAME
            else -> null
        }
        val previous = prefs[key].orEmpty()
        val next = editCommentBlockEntries(type, previous, added, removed)
        var changed = previous != next
        if (changed) prefs[key] = next
        if (otherNicknameType != null && added.isNotEmpty()) {
            val otherKey = commentBlockKeys.getValue(otherNicknameType)
            val other = prefs[otherKey].orEmpty()
            val remaining = removeCommentNicknameConflicts(other, added)
            if (remaining != other) {
                prefs[otherKey] = remaining
                changed = true
            }
        }
        return changed
    }

    suspend fun saveRepeatedReplyFilter(context: Context, enabled: Boolean) {
        store(context).edit { it[repeatedReplies] = enabled }
    }

    suspend fun setAiReplyFilterEnabled(context: Context, enabled: Boolean) {
        store(context).edit { it[hideAiReplies] = enabled }
    }

    suspend fun setAiReplyDisplayMode(context: Context, mode: AiReplyDisplayMode) {
        store(context).edit { it[aiReplyDisplayMode] = mode.prefValue }
    }

    suspend fun setAiReplyEngineMode(context: Context, mode: AiReplyEngineMode) {
        store(context).edit { it[aiReplyEngineMode] = mode.prefValue }
    }

    suspend fun setDualEngineAiThreshold(context: Context, threshold: Float) {
        val clamped = com.android.purebilibili.data.repository.dualengine.DualEngineFilterConfig.clampAiThreshold(threshold)
        store(context).edit { it[dualEngineAiThreshold] = clamped }
    }

    suspend fun setDualEngineDownloadSource(context: Context, source: DualEngineDownloadSource) {
        store(context).edit { it[dualEngineDownloadSource] = source.prefValue }
    }

    suspend fun updateAiReplyAllowlist(context: Context, addedMids: Set<Long>, removedMids: Set<Long> = emptySet()) {
        store(context).edit { prefs ->
            val added = addedMids.map(Long::toString).toSet()
            prefs[aiReplyAllowedMids] = prefs[aiReplyAllowedMids].orEmpty() -
                removedMids.map(Long::toString).toSet() + added
            prefs[aiReplyConfirmedMids] = prefs[aiReplyConfirmedMids].orEmpty() - added
        }
    }

    suspend fun setAiReplyAuthorConfirmed(context: Context, mid: Long, confirmed: Boolean) {
        val uid = mid.toString()
        store(context).edit { prefs ->
            val current = prefs[aiReplyConfirmedMids].orEmpty()
            if (confirmed) {
                prefs[aiReplyConfirmedMids] = current + uid
                prefs[aiReplyAllowedMids] = prefs[aiReplyAllowedMids].orEmpty() - uid
            } else {
                prefs[aiReplyConfirmedMids] = current - uid
            }
        }
    }

    suspend fun save(context: Context, text: String, scopes: Set<ContentFilterScope>) {
        store(context).edit {
            it[words] = parseCommentKeywords(text).joinToString("\n")
            it[scopeKey] = scopes.map { scope -> scope.name }.toSet()
            it.remove(legacyWords)
        }
    }

    /** 增量追加共享屏蔽词并合并作用域，不覆盖已有词条；返回本次实际新增词数。 */
    suspend fun appendKeywords(
        context: Context,
        newKeywords: List<String>,
        ensureScopes: Set<ContentFilterScope>,
    ): Int {
        val cleaned = newKeywords.map(String::trim).filter(String::isNotEmpty)
        var addedCount = 0
        store(context).edit { prefs ->
            val existing = parseCommentKeywords(prefs[words] ?: prefs[legacyWords].orEmpty())
            val seenLower = existing.mapTo(hashSetOf()) { it.lowercase() }
            val merged = existing.toMutableList()
            for (word in cleaned) {
                if (seenLower.add(word.lowercase())) {
                    merged.add(word)
                    addedCount++
                }
            }
            val currentScopes = prefs[scopeKey]?.mapNotNull { name ->
                ContentFilterScope.entries.firstOrNull { it.name == name }
            }?.toSet() ?: setOf(ContentFilterScope.COMMENT)
            val nextScopes = currentScopes + ensureScopes
            prefs[words] = merged.joinToString("\n")
            prefs[scopeKey] = nextScopes.map { it.name }.toSet()
            prefs.remove(legacyWords)
        }
        return addedCount
    }

    /** 从共享屏蔽词中移除指定规则（忽略大小写），返回是否确实移除了词条。 */
    suspend fun removeKeyword(context: Context, keyword: String): Boolean {
        val target = keyword.trim()
        if (target.isEmpty()) return false
        var removed = false
        store(context).edit { prefs ->
            val existing = parseCommentKeywords(prefs[words] ?: prefs[legacyWords].orEmpty())
            val remaining = existing.filterNot { it.equals(target, ignoreCase = true) }
            if (remaining.size != existing.size) {
                removed = true
                prefs[words] = remaining.joinToString("\n")
                prefs.remove(legacyWords)
            }
        }
        return removed
    }
}

/** 保留旧标题规则中各行合并、分组及忽略大小写的匹配语义。 */
fun compileContentTitlePattern(text: String): Regex? {
    val patterns = parseCommentKeywords(text).map {
        if ('|' in it && !it.startsWith("(")) "($it)" else it
    }
    return patterns.takeIf { it.isNotEmpty() }?.joinToString("|")?.let { Regex(it, RegexOption.IGNORE_CASE) }
}

class ContentKeywordMatcher private constructor(
    private val rules: List<CompiledContentKeywordRule>,
) {
    fun matches(text: String): Boolean = rules.any { it.matches(text) }

    fun firstMatch(text: String): String? = rules.firstOrNull { it.matches(text) }?.rawRule

    companion object {
        val EMPTY = ContentKeywordMatcher(emptyList())

        fun compile(rawKeywords: List<String>): ContentKeywordMatcher =
            if (rawKeywords.isEmpty()) EMPTY
            else ContentKeywordMatcher(compileSharedContentKeywordRules(rawKeywords))
    }
}

internal sealed interface CompiledContentKeywordRule {
    val rawRule: String
    fun matches(text: String): Boolean

    data class Contains(override val rawRule: String, val keyword: String) : CompiledContentKeywordRule {
        override fun matches(text: String): Boolean = text.contains(keyword, ignoreCase = true)
    }

    data class ExactWord(override val rawRule: String, val regex: Regex) : CompiledContentKeywordRule {
        override fun matches(text: String): Boolean = regex.containsMatchIn(text)
    }

    data class AllOf(override val rawRule: String, val parts: List<String>) : CompiledContentKeywordRule {
        override fun matches(text: String): Boolean = parts.all { text.contains(it, ignoreCase = true) }
    }

    data class Pattern(override val rawRule: String, val regex: Regex) : CompiledContentKeywordRule {
        override fun matches(text: String): Boolean = regex.containsMatchIn(text)
    }
}

/**
 * 共享屏蔽词支持四种写法（均忽略大小写）：
 * - 普通词：包含即屏蔽
 * - `=词`：精准匹配（仅在词边界/标点/括注处命中，避免误杀长词）
 * - `词1+词2`：同时包含所有词才屏蔽
 * - `regex:表达式`：正则匹配
 */
internal fun compileSharedContentKeywordRules(rawKeywords: List<String>): List<CompiledContentKeywordRule> {
    if (rawKeywords.isEmpty()) return emptyList()
    return rawKeywords.mapNotNull { raw ->
        val token = raw.trim()
        if (token.isEmpty()) return@mapNotNull null
        when {
            token.startsWith("regex:", ignoreCase = true) -> {
                val pattern = token.substringAfter(':').trim()
                if (pattern.isEmpty()) null
                else runCatching { CompiledContentKeywordRule.Pattern(token, Regex(pattern, RegexOption.IGNORE_CASE)) }.getOrNull()
            }
            token.startsWith("=") -> {
                val word = token.drop(1).trim()
                if (word.isEmpty()) null
                else {
                    val escaped = Regex.escape(word)
                    val boundaryRegex = Regex(
                        "(?:^|[\\s,，。！？!?、/|｜·:：;；()（）\\[\\]【】《》「」\"'“”~～\\-—#])$escaped(?=$|[\\s,，。！？!?、/|｜·:：;；()（）\\[\\]【】《》「」\"'“”~～\\-—#])",
                        RegexOption.IGNORE_CASE,
                    )
                    CompiledContentKeywordRule.ExactWord(token, boundaryRegex)
                }
            }
            '+' in token -> {
                val parts = token.split('+').map(String::trim).filter(String::isNotEmpty)
                when {
                    parts.isEmpty() -> null
                    parts.size == 1 -> CompiledContentKeywordRule.Contains(token, parts.first())
                    else -> CompiledContentKeywordRule.AllOf(token, parts)
                }
            }
            else -> CompiledContentKeywordRule.Contains(token, token)
        }
    }
}
