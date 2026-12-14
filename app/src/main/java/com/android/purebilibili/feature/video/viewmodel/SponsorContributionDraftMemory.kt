package com.android.purebilibili.feature.video.viewmodel

import android.os.SystemClock
import com.android.purebilibili.core.store.AccountSessionIdentity

internal const val SPONSOR_CONTRIBUTION_DRAFT_MEMORY_TTL_MS = 5 * 60 * 1_000L

/** 时间为 null 表示用户没设过：打开面板时自动填的「结束=当前播放位置」不算设定。 */
internal data class SponsorContributionDraftMemoryEntry(
    val id: Int,
    val start: String?,
    val end: String?,
    val category: String,
    val actionType: String,
)

internal data class SponsorContributionExplicitBoundaries(
    val starts: Set<Int> = emptySet(),
    val ends: Set<Int> = emptySet(),
)

internal fun buildSponsorContributionMemoryEntries(
    drafts: List<SponsorContributionDraftFields>,
    explicit: SponsorContributionExplicitBoundaries,
): List<SponsorContributionDraftMemoryEntry> = drafts.map { draft ->
    SponsorContributionDraftMemoryEntry(
        id = draft.id,
        start = draft.start.takeIf { draft.id in explicit.starts },
        end = draft.end.takeIf { draft.id in explicit.ends },
        category = draft.category,
        actionType = draft.actionType,
    )
}

internal fun resolveRestoredSponsorContributionDrafts(
    entries: List<SponsorContributionDraftMemoryEntry>,
    defaultStart: String,
    defaultEnd: String,
): List<SponsorContributionDraftFields> = entries.map { entry ->
    SponsorContributionDraftFields(
        id = entry.id,
        start = entry.start ?: defaultStart,
        end = entry.end ?: defaultEnd,
        category = entry.category,
        actionType = entry.actionType,
    )
}

/** 同一稿件同一分P 关掉面板后 5 分钟内重开可继续编辑；切视频、提交成功或超时即丢弃。 */
internal class SponsorContributionDraftMemory(
    private val ttlMillis: Long = SPONSOR_CONTRIBUTION_DRAFT_MEMORY_TTL_MS,
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
) {
    private var account: AccountSessionIdentity? = null

    fun bindAccount(identity: AccountSessionIdentity): Boolean {
        if (identity == account) return false
        clear()
        account = identity
        return true
    }

    fun belongsTo(identity: AccountSessionIdentity): Boolean = identity == account

    private var bvid: String? = null
    private var cid: Long = 0L
    private var entries: List<SponsorContributionDraftMemoryEntry> = emptyList()
    private var savedAtMillis: Long = 0L

    fun remember(bvid: String, cid: Long, entries: List<SponsorContributionDraftMemoryEntry>) {
        if (bvid.isBlank() || cid <= 0L || entries.isEmpty()) return
        this.bvid = bvid
        this.cid = cid
        this.entries = entries
        savedAtMillis = elapsedRealtime()
    }

    /** 只延长有效期，不把没编辑过的默认草稿写进记忆。 */
    fun touch(bvid: String, cid: Long) {
        if (this.bvid != bvid || this.cid != cid || entries.isEmpty()) return
        savedAtMillis = elapsedRealtime()
    }

    fun restore(bvid: String, cid: Long): List<SponsorContributionDraftMemoryEntry>? {
        if (this.bvid != bvid || this.cid != cid || entries.isEmpty()) return null
        val age = elapsedRealtime() - savedAtMillis
        if (age < 0L || age > ttlMillis) {
            clear()
            return null
        }
        return entries
    }

    fun clear() {
        bvid = null
        cid = 0L
        entries = emptyList()
        savedAtMillis = 0L
    }
}
