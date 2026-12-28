package com.android.purebilibili.feature.web

import com.android.purebilibili.core.plugin.feed.BilibiliPreviewLookup
import com.android.purebilibili.core.plugin.feed.PublicLinkPreview
import com.android.purebilibili.core.plugin.feed.publicLinkPreviewCache
import com.android.purebilibili.core.plugin.feed.publicLinkPreviewUrl
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.core.util.BilibiliNavigationTargetParser
import com.android.purebilibili.core.util.FormatUtils

internal enum class LinkPreviewDensity {
    COMPACT,
    STANDARD,
}

internal data class LinkPreviewConfig(
    val enabled: Boolean = false,
    val scope: SettingsManager.LinkPreviewScope = SettingsManager.LinkPreviewScope.ALL_PUBLIC,
    val loadMode: SettingsManager.LinkPreviewLoadMode = SettingsManager.LinkPreviewLoadMode.AUTO,
)

internal const val DEFAULT_VISIBLE_LINK_PREVIEW_LIMIT = 2
internal const val EXPANDED_VISIBLE_LINK_PREVIEW_LIMIT = 6

private val plainTextWebUrlRegex = Regex("""https?://[^\s<>"'()（）【】《》，。！？；：]+""")
private val trailingUrlPunctuation = setOf('.', ',', ';', ':', '!', '?', ')', ']', '}', '。', '，', '；', '：', '！', '？', '）', '】', '》')

internal fun isPreviewTargetAllowedByScope(
    scope: SettingsManager.LinkPreviewScope,
    isBilibiliTarget: Boolean,
): Boolean = when (scope) {
    SettingsManager.LinkPreviewScope.ALL_PUBLIC -> true
    SettingsManager.LinkPreviewScope.BILIBILI_ONLY -> isBilibiliTarget
}

internal fun shouldAutoLoadLinkPreview(
    loadMode: SettingsManager.LinkPreviewLoadMode,
    isOnWifi: Boolean,
    forceManualLoad: Boolean,
): Boolean {
    if (forceManualLoad) return false
    return when (loadMode) {
        SettingsManager.LinkPreviewLoadMode.AUTO -> true
        SettingsManager.LinkPreviewLoadMode.WIFI_ONLY -> isOnWifi
        SettingsManager.LinkPreviewLoadMode.MANUAL -> false
    }
}

internal fun extractPlainTextWebUrls(text: String): List<Pair<IntRange, String>> {
    if (text.isBlank() || !text.contains("http", ignoreCase = true)) return emptyList()
    return plainTextWebUrlRegex.findAll(text).mapNotNull { match ->
        var endExclusive = match.range.last + 1
        while (endExclusive > match.range.first && text[endExclusive - 1] in trailingUrlPunctuation) {
            endExclusive -= 1
        }
        if (endExclusive <= match.range.first) return@mapNotNull null
        val url = text.substring(match.range.first, endExclusive)
        (match.range.first until endExclusive) to url
    }.toList()
}

/**
 * Extracts local playback anchor hints (`P2`, `02:03`) directly from the raw link
 * without forwarding any query parameter to the preview network layer.
 */
internal fun extractLocalLinkJumpHint(rawUrl: String): String? {
    val destination = BilibiliNavigationTargetParser.unwrapBrowserUrl(rawUrl) ?: rawUrl
    val target = BilibiliNavigationTargetParser.parse(destination) as? BilibiliNavigationTarget.Video ?: return null
    val parts = buildList {
        if (target.page > 1) add("P${target.page}")
        val startMs = target.startPositionMs?.takeIf { it > 0L }
        if (startMs != null) {
            add(FormatUtils.formatDuration(startMs))
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

internal fun resolveVisibleLinkPreviewCount(totalCount: Int, expanded: Boolean): Int {
    if (totalCount <= 0) return 0
    val cap = if (expanded) EXPANDED_VISIBLE_LINK_PREVIEW_LIMIT else DEFAULT_VISIBLE_LINK_PREVIEW_LIMIT
    return totalCount.coerceAtMost(cap)
}

internal fun resolveHiddenLinkPreviewCount(totalCount: Int, expanded: Boolean): Int {
    if (expanded) return 0
    return (totalCount.coerceAtMost(EXPANDED_VISIBLE_LINK_PREVIEW_LIMIT) - DEFAULT_VISIBLE_LINK_PREVIEW_LIMIT)
        .coerceAtLeast(0)
}

internal fun shouldUseCompactPreviewLayout(
    density: LinkPreviewDensity,
    preview: PublicLinkPreview,
): Boolean = density == LinkPreviewDensity.COMPACT || preview.isAvatarImage || preview.imageUrl == null

internal fun peekCachedPreviewTitle(rawUrl: String): String? {
    val destination = BilibiliNavigationTargetParser.unwrapBrowserUrl(rawUrl) ?: rawUrl
    val page = publicLinkPreviewUrl(destination) ?: return null
    val key = BilibiliPreviewLookup.forPage(page)?.url ?: page
    return publicLinkPreviewCache.peek(key)?.title?.takeIf(String::isNotBlank)
}
