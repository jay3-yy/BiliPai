package com.android.purebilibili.navigation3

import com.android.purebilibili.feature.audio.screen.hasAudioNowPlayingConflictingBottomBarDestination
import com.android.purebilibili.feature.audio.screen.isAudioNowPlayingPlayerDestination
import com.android.purebilibili.feature.settings.isSettingsSubtreeRoute

internal fun resolveInitialBiliPaiBackStack(
    openPortraitFeedOnStartup: Boolean = false
): List<BiliPaiNavKey> {
    if (openPortraitFeedOnStartup) {
        return listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Story())
    }
    return listOf(BiliPaiNavKey.MainHost)
}

/** 栈内最多同时保留的重型详情页数（VideoDetail / Space / DynamicDetail 等），超出时裁剪最旧的中间页以释放 ViewModelStore。 */
internal const val MAX_RETAINED_HEAVY_DETAIL_ENTRIES = 6

private fun BiliPaiNavKey.isHeavyRetainedDetailKey(): Boolean = when (this) {
    is BiliPaiNavKey.VideoDetail,
    is BiliPaiNavKey.Space,
    is BiliPaiNavKey.DynamicDetail,
    is BiliPaiNavKey.BangumiDetail,
    is BiliPaiNavKey.BangumiPlayer,
    is BiliPaiNavKey.Live,
    is BiliPaiNavKey.ArticleDetail,
    is BiliPaiNavKey.SubscriptionArticle,
    is BiliPaiNavKey.TopicDetail -> true
    else -> false
}

internal fun pruneExcessHeavyNavEntries(
    stack: List<BiliPaiNavKey>,
    maxHeavyEntries: Int = MAX_RETAINED_HEAVY_DETAIL_ENTRIES,
): List<BiliPaiNavKey> {
    if (maxHeavyEntries <= 0 || stack.size <= maxHeavyEntries + 1) return stack
    var heavyCount = 0
    for (index in 1 until stack.size) {
        if (stack[index].isHeavyRetainedDetailKey()) heavyCount++
    }
    if (heavyCount <= maxHeavyEntries) return stack
    val result = stack.toMutableList()
    var excess = heavyCount - maxHeavyEntries
    var index = 1
    // 保留根条目（index 0）和栈顶两层（当前页与上一页），优先淘汰最旧的中间重型详情页。
    while (excess > 0 && index < result.size - 2) {
        if (result[index].isHeavyRetainedDetailKey()) {
            result.removeAt(index)
            excess--
        } else {
            index++
        }
    }
    return result
}

internal fun pushBiliPaiNavKey(
    currentStack: List<BiliPaiNavKey>,
    key: BiliPaiNavKey
): List<BiliPaiNavKey> {
    val base = currentStack.ifEmpty { listOf(BiliPaiNavKey.MainHost) }
    val existingIndex = base.indexOfLast { existing ->
        areSameReusableBiliPaiDestination(existing, key)
    }
    return if (existingIndex >= 0) {
        // Each entry on the back stack needs a unique content key. Reopening a
        // singleton destination (for example Search from a video that was opened from Search)
        // returns to its existing instance instead of producing [Search, VideoDetail, Search].
        base.take(existingIndex + 1)
    } else {
        pruneExcessHeavyNavEntries(base + key)
    }
}

/**
 * Navigation identity for destinations whose route carries transient presentation arguments.
 *
 * [BiliPaiNavKey.Space.targetBvid] only asks a newly opened space page to locate/highlight a
 * video. It must not make the same UP's space a second destination: Space -> Video -> same Space
 * would otherwise retain two blur sources and an outgoing touch layer during the transition.
 */
internal fun areSameReusableBiliPaiDestination(
    existing: BiliPaiNavKey,
    target: BiliPaiNavKey,
): Boolean {
    return when {
        existing is BiliPaiNavKey.Space && target is BiliPaiNavKey.Space ->
            existing.mid == target.mid
        else -> existing == target
    }
}

/**
 * 平板/侧栏切换设置根分类（含直跳页与 SettingsCategory）：同层 replace，
 * 避免分类页层层叠栈，或详情页上再叠一层分类页。
 *
 * - 栈内已有目标页面 → 返回已有条目，移除其上的搜索页或详情页，避免重复 contentKey
 * - 栈顶是设置子树内的非根/非搜索/非助手页 → 裁掉设置子树尾段后 push
 * - 栈顶是 Settings 根 / Search / Assistant / 非设置页 → 普通 push
 */
internal fun pushOrReplaceSettingsRootDestinationNavKey(
    currentStack: List<BiliPaiNavKey>,
    key: BiliPaiNavKey,
): List<BiliPaiNavKey> {
    val base = currentStack.ifEmpty { listOf(BiliPaiNavKey.MainHost) }
    val existingIndex = base.indexOf(key)
    if (existingIndex >= 0) return base.take(existingIndex + 1)

    val top = base.lastOrNull()
    if (top is BiliPaiNavKey.SettingsCategory) {
        return base.dropLast(1) + key
    }
    if (
        top != null &&
        top !is BiliPaiNavKey.Settings &&
        top !is BiliPaiNavKey.SettingsSearch &&
        top !is BiliPaiNavKey.SettingsAssistant &&
        isSettingsSubtreeRoute(top.routeBase)
    ) {
        var trimmed = base
        while (trimmed.size > 1) {
            val last = trimmed.last()
            if (last is BiliPaiNavKey.Settings || last == BiliPaiNavKey.MainHost) break
            if (!isSettingsSubtreeRoute(last.routeBase)) break
            trimmed = trimmed.dropLast(1)
        }
        return trimmed + key
    }
    return base + key
}

/**
 * 平板/侧栏切换 Category：同层 replace，避免 Category 叠 Category，或详情页上再叠一层 Category。
 */
internal fun pushOrReplaceSettingsCategoryNavKey(
    currentStack: List<BiliPaiNavKey>,
    key: BiliPaiNavKey.SettingsCategory,
): List<BiliPaiNavKey> = pushOrReplaceSettingsRootDestinationNavKey(currentStack, key)

internal fun popBiliPaiNavKey(
    currentStack: List<BiliPaiNavKey>
): List<BiliPaiNavKey> {
    return if (currentStack.size <= 1) currentStack else currentStack.dropLast(1)
}

/**
 * 弹出栈顶所有非 [BiliPaiNavKey.MainHost] 条目，恢复到根。常用于「返回首页」入口：
 * 把视频详情（以及中间夹杂的搜索、登录等）一次性清理掉，由 popTransitionSpec 一次播放横向过渡。
 *
 * - 栈为空 → 维持空（调用方会兜底为 `[MainHost]`）
 * - 栈底已经是 MainHost 且只剩它 → 维持原样
 * - 栈底不是 MainHost（异常态）→ 维持原样，避免误删
 */
internal fun popBiliPaiNavKeyToRoot(
    currentStack: List<BiliPaiNavKey>
): List<BiliPaiNavKey> {
    if (currentStack.isEmpty()) return currentStack
    val root = currentStack.first()
    if (root != BiliPaiNavKey.MainHost) return currentStack
    return listOf(root)
}

/**
 * 听视频页「一键收起到底部播放条」时的退栈策略：
 * 弹出栈顶的 [BiliPaiNavKey.AudioMode]，并一并跳过其下方紧邻的视频详情页、播放页
 * 或自带底部栏的冲突页，直接回到可展示底部听视频播放条的浏览页（至少保留根页面）。
 */
internal fun popAudioModeToNowPlayingBackStack(
    currentStack: List<BiliPaiNavKey>
): List<BiliPaiNavKey> {
    if (currentStack.size <= 1) return currentStack
    var endExclusive = currentStack.size
    while (endExclusive > 1) {
        val top = currentStack[endExclusive - 1]
        val routeBase = top.routeBase
        val probeRoute = if (routeBase == "story") routeBase else "$routeBase/"
        val shouldSkip = top is BiliPaiNavKey.AudioMode ||
            top is BiliPaiNavKey.VideoDetail ||
            isAudioNowPlayingPlayerDestination(probeRoute) ||
            hasAudioNowPlayingConflictingBottomBarDestination(probeRoute)
        if (!shouldSkip) break
        endExclusive--
    }
    return currentStack.take(endExclusive)
}
