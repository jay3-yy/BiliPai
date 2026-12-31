package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.feature.live.LiveDanmakuItem

internal const val LIVE_DENSE_DANMAKU_ENTER_COUNT = 24
internal const val LIVE_DENSE_DANMAKU_EXIT_COUNT = 12
internal const val LIVE_DENSE_DANMAKU_WINDOW_MS = 5_000L
internal const val LIVE_EMBEDDED_DENSE_FRAME_RATE_CAP_HZ = 60f

/**
 * 判断一条已入队直播弹幕是否落在近期在屏密度统计窗口内。
 * 避免使用 20 秒历史队列总量导致低/中热度直播间误降帧或退出降载延迟过长。
 */
internal fun isWithinLiveDenseDanmakuWindow(
    showAtTimeMs: Long,
    currentTimeMs: Long,
    windowMs: Long = LIVE_DENSE_DANMAKU_WINDOW_MS,
): Boolean = currentTimeMs - showAtTimeMs <= windowMs

/**
 * 全屏非独立 Surface（`DanmakuView` 与 `TextureView` 共用 `AndroidComposeView` 主线程）下，
 * 弹幕密集时将弹幕引擎自身的刷新节拍收敛到 60Hz（带迟滞），减少 120Hz 全树显示列表重录，
 * 避免主线程被打满连带拖卡视频画面；弹幕稀疏或独立 Surface 模式保持原始目标帧率。
 */
internal fun resolveLiveEmbeddedDanmakuTargetFrameRateHz(
    baseTargetFrameRateHz: Float,
    useIndependentSurface: Boolean,
    isFullscreen: Boolean,
    activeDanmakuCount: Int,
    currentlyThrottled: Boolean,
): Pair<Float, Boolean> {
    if (useIndependentSurface || !isFullscreen ||
        !baseTargetFrameRateHz.isFinite() || baseTargetFrameRateHz <= LIVE_EMBEDDED_DENSE_FRAME_RATE_CAP_HZ
    ) {
        return baseTargetFrameRateHz to false
    }
    val nextThrottled = when {
        currentlyThrottled -> activeDanmakuCount > LIVE_DENSE_DANMAKU_EXIT_COUNT
        else -> activeDanmakuCount >= LIVE_DENSE_DANMAKU_ENTER_COUNT
    }
    val effectiveHz = if (nextThrottled) {
        minOf(baseTargetFrameRateHz, LIVE_EMBEDDED_DENSE_FRAME_RATE_CAP_HZ)
    } else {
        baseTargetFrameRateHz
    }
    return effectiveHz to nextThrottled
}

/**
 * 直播实时重复弹幕合并器：
 * - 同一批次（100ms）内完全相同的普通弹幕合并为一条，并在文案后追加 ` ×N`；
 * - 跨批次在 [windowMs] 窗口内再次出现相同弹幕时抑制刷屏并累计次数；
 *   窗口到期或累计达到里程碑后，将下一条作为汇总 ` ×N` 放行，兼顾刷屏氛围与主线程/渲染开销；
 * - 自己发送的弹幕（`isSelf`）、SC（`isSuperChat`）、系统消息（`isSystem`）与纯图片表情弹幕不改写文案。
 */
internal class LiveDanmakuDuplicateMerger {
    private data class WindowEntry(
        var windowStartMs: Long,
        var suppressedCount: Int = 0,
    )

    private val entries = LinkedHashMap<String, WindowEntry>(64, 0.75f, true)

    fun clear() {
        entries.clear()
    }

    fun mergeBatch(
        items: List<LiveDanmakuItem>,
        nowMs: Long,
        enabled: Boolean,
        windowMs: Long,
    ): List<LiveDanmakuItem> {
        if (!enabled || items.isEmpty()) return items
        val effectiveWindowMs = windowMs.coerceIn(MIN_WINDOW_MS, MAX_LIVE_WINDOW_MS)
        pruneExpired(nowMs, effectiveWindowMs)

        // 先按同批内折叠完全相同的可合并弹幕
        val passthrough = ArrayList<LiveDanmakuItem>(items.size)
        val batchGroups = LinkedHashMap<String, MutableList<LiveDanmakuItem>>(items.size)
        val orderedKeys = ArrayList<Any>(items.size)

        for (item in items) {
            if (!isMergeable(item)) {
                orderedKeys.add(item)
                continue
            }
            val key = normalizeLiveDanmakuMergeKey(item)
            if (key.isEmpty()) {
                orderedKeys.add(item)
                continue
            }
            val group = batchGroups[key]
            if (group == null) {
                batchGroups[key] = mutableListOf(item)
                orderedKeys.add(key)
            } else {
                group.add(item)
            }
        }

        for (token in orderedKeys) {
            if (token is LiveDanmakuItem) {
                passthrough.add(token)
                continue
            }
            val key = token as String
            val group = batchGroups[key] ?: continue
            val representative = group.first()
            val batchCount = group.size
            val existing = entries[key]
            if (existing == null) {
                entries[key] = WindowEntry(windowStartMs = nowMs, suppressedCount = 0)
                passthrough.add(withMergedSuffixIfNeeded(representative, batchCount))
            } else {
                val elapsed = nowMs - existing.windowStartMs
                val totalSuppressed = existing.suppressedCount + batchCount
                if (elapsed >= effectiveWindowMs ||
                    (elapsed >= MILESTONE_MIN_INTERVAL_MS && totalSuppressed >= MILESTONE_SUPPRESSED_COUNT)
                ) {
                    existing.windowStartMs = nowMs
                    existing.suppressedCount = 0
                    passthrough.add(withMergedSuffixIfNeeded(representative, totalSuppressed))
                } else {
                    existing.suppressedCount = totalSuppressed
                }
            }
        }

        trimOverflow()
        return passthrough
    }

    private fun isMergeable(item: LiveDanmakuItem): Boolean =
        !item.isSelf && !item.isSuperChat && !item.isSystem

    private fun withMergedSuffixIfNeeded(
        item: LiveDanmakuItem,
        count: Int,
    ): LiveDanmakuItem {
        if (count <= 1) return item
        // 整条图片表情弹幕的 text 是表情键（匹配 extraEmotes[item.text]），不能改写 text，
        // 直接按单条放行以抑制同屏重复刷图。
        val isPureImageEmote = item.emoticon != null || !item.emoticonUrl.isNullOrBlank()
        if (isPureImageEmote) return item
        return item.copy(text = "${item.text} ×$count")
    }

    private fun pruneExpired(nowMs: Long, windowMs: Long) {
        val expireBefore = nowMs - windowMs * 2L
        val it = entries.entries.iterator()
        while (it.hasNext()) {
            val entry = it.next().value
            if (entry.windowStartMs < expireBefore) {
                it.remove()
            }
        }
    }

    private fun trimOverflow() {
        while (entries.size > MAX_TRACKED_KEYS) {
            val firstKey = entries.keys.firstOrNull() ?: break
            entries.remove(firstKey)
        }
    }

    companion object {
        private const val MIN_WINDOW_MS = 1_500L
        // 直播间复用点播的 duplicateMergeWindowMs（默认 15s），实时弹幕流需收敛上限避免长窗口静默吞弹幕。
        internal const val MAX_LIVE_WINDOW_MS = 4_000L
        private const val MILESTONE_MIN_INTERVAL_MS = 1_200L
        private const val MILESTONE_SUPPRESSED_COUNT = 10
        private const val MAX_TRACKED_KEYS = 256
    }
}

internal fun normalizeLiveDanmakuMergeKey(item: LiveDanmakuItem): String {
    val emoteUrl = (item.emoticon?.url ?: item.emoticonUrl)?.trim().orEmpty()
    if (emoteUrl.isNotEmpty()) return "emote:$emoteUrl"
    return item.text
        .trim()
        .replace(WHITESPACE_REGEX, " ")
        .lowercase()
}

private val WHITESPACE_REGEX = Regex("\\s+")
