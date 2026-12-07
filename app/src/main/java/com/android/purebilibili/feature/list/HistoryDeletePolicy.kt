package com.android.purebilibili.feature.list

import com.android.purebilibili.data.model.response.HistoryBusiness
import com.android.purebilibili.data.model.response.HistoryItem
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal enum class HistoryDeleteAnimationMode {
    SINGLE_DISSOLVE,
    BATCH_DISSOLVE,
    DIRECT_DELETE
}

internal data class HistoryDeleteSession(
    val targetKeys: Set<String>,
    val completedKeys: Set<String>,
    val animationMode: HistoryDeleteAnimationMode
)

internal fun resolveHistoryRenderKey(item: HistoryItem): String {
    val bvid = item.videoItem.bvid.trim()
    if (bvid.isNotEmpty()) return bvid

    val fallbackId = when (item.business) {
        HistoryBusiness.ARCHIVE -> item.videoItem.id
        HistoryBusiness.PGC -> item.seasonId.takeIf { it > 0L } ?: item.videoItem.id
        HistoryBusiness.CHEESE -> item.seasonId.takeIf { it > 0L } ?: item.videoItem.id
        HistoryBusiness.LIVE -> item.roomId.takeIf { it > 0L } ?: item.videoItem.id
        HistoryBusiness.ARTICLE -> item.videoItem.id
        HistoryBusiness.UNKNOWN -> item.videoItem.id
    }
    val businessTag = item.business.value.ifBlank { "unknown" }
    return "${businessTag}_${fallbackId.coerceAtLeast(0L)}"
}

internal fun resolveHistoryLookupKey(item: HistoryItem): String {
    val bvid = item.videoItem.bvid.trim()
    if (bvid.isNotEmpty()) return bvid
    return resolveHistoryRenderKey(item)
}

internal fun resolveHistoryDeleteKid(item: HistoryItem): String? {
    val prefixAndId = when (item.business) {
        HistoryBusiness.ARCHIVE -> "archive" to item.videoItem.id
        HistoryBusiness.PGC -> "pgc" to item.seasonId
        HistoryBusiness.CHEESE -> "cheese" to (item.seasonId.takeIf { it > 0L } ?: item.videoItem.id)
        HistoryBusiness.LIVE -> "live" to item.roomId
        HistoryBusiness.ARTICLE -> "article" to item.videoItem.id
        HistoryBusiness.UNKNOWN -> {
            if (item.videoItem.bvid.isNotBlank()) {
                "archive" to item.videoItem.id
            } else {
                null
            }
        }
    } ?: return null

    val (prefix, targetId) = prefixAndId
    if (targetId <= 0L) return null
    return "${prefix}_${targetId}"
}

internal fun resolveHistoryDeleteAnimationMode(
    itemCount: Int,
    dissolveAnimationSafe: Boolean = true
): HistoryDeleteAnimationMode {
    return when {
        !dissolveAnimationSafe || itemCount <= 0 -> HistoryDeleteAnimationMode.DIRECT_DELETE
        itemCount == 1 -> HistoryDeleteAnimationMode.SINGLE_DISSOLVE
        else -> HistoryDeleteAnimationMode.BATCH_DISSOLVE
    }
}

internal fun resolveDeleteBatchParallelism(itemCount: Int): Int {
    return when {
        itemCount >= 24 -> 4
        itemCount >= 8 -> 3
        itemCount >= 2 -> 2
        else -> 1
    }
}

internal fun createHistoryDeleteSession(
    targetKeys: Set<String>,
    dissolveAnimationSafe: Boolean = true,
    visibleKeys: Set<String> = targetKeys
): HistoryDeleteSession? {
    val normalizedKeys = targetKeys.map(String::trim).filter(String::isNotEmpty).toSet()
    if (normalizedKeys.isEmpty()) return null
    return HistoryDeleteSession(
        targetKeys = normalizedKeys,
        // Lazy rows outside the viewport never create an animation or send its completion.
        completedKeys = normalizedKeys - visibleKeys.map(String::trim).toSet(),
        animationMode = resolveHistoryDeleteAnimationMode(
            itemCount = normalizedKeys.size,
            dissolveAnimationSafe = dissolveAnimationSafe
        )
    )
}

internal fun shouldJiggleHistoryDeleteCards(
    animationMode: HistoryDeleteAnimationMode
): Boolean {
    return animationMode == HistoryDeleteAnimationMode.SINGLE_DISSOLVE
}

internal fun shouldCollapseHistoryDeleteCard(
    animationMode: HistoryDeleteAnimationMode
): Boolean {
    return animationMode == HistoryDeleteAnimationMode.SINGLE_DISSOLVE
}

internal fun shouldFinalizeBatchHistoryDelete(
    targetKeys: Set<String>,
    completedKeys: Set<String>
): Boolean {
    return targetKeys.isNotEmpty() && completedKeys.containsAll(targetKeys)
}

internal fun reduceHistoryDeleteSessionOnAnimationComplete(
    session: HistoryDeleteSession,
    completedKey: String
): HistoryDeleteSession {
    val normalizedKey = completedKey.trim()
    if (normalizedKey.isEmpty() || normalizedKey !in session.targetKeys) return session
    return session.copy(completedKeys = session.completedKeys + normalizedKey)
}

internal fun resolveActiveHistoryDeleteKeys(
    session: HistoryDeleteSession?
): Set<String> {
    return session?.targetKeys?.minus(session.completedKeys).orEmpty()
}

internal fun shouldKeepHistoryDeletePlaceholderHidden(
    session: HistoryDeleteSession?,
    key: String
): Boolean {
    val normalizedKey = key.trim()
    if (normalizedKey.isEmpty()) return false
    return session != null && normalizedKey in session.completedKeys
}

internal fun shouldFinalizeHistoryDeleteSession(
    session: HistoryDeleteSession
): Boolean {
    return shouldFinalizeBatchHistoryDelete(
        targetKeys = session.targetKeys,
        completedKeys = session.completedKeys
    )
}

internal fun resolveHistoryPauseActionLabel(isHistoryPaused: Boolean): String {
    return if (isHistoryPaused) localizedString(R.string.w13_history_resume_record, "继续记录") else localizedString(R.string.w13_history_pause_record, "暂停记录")
}

internal fun resolveHistoryPauseSuccessMessage(nextPaused: Boolean): String {
    return if (nextPaused) localizedString(R.string.w13_history_paused, "已暂停历史记录") else localizedString(R.string.w13_history_resumed, "已继续记录历史")
}

internal fun resolveHistoryClearConfirmText(visibleCount: Int): String {
    return localizedString(R.string.w13_history_clear_confirm_fmt, "确认清空全部历史记录吗？当前仅显示 $visibleCount 条，本操作会清空账号全部历史。", visibleCount)
}
