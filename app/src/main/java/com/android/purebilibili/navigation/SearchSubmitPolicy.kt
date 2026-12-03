package com.android.purebilibili.navigation

import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.core.util.BilibiliNavigationTargetParser
import com.android.purebilibili.core.util.BilibiliUrlParser

internal sealed interface SearchSubmitAction {
    data object Ignore : SearchSubmitAction
    data class OpenSearch(val keyword: String) : SearchSubmitAction
    data class OpenLink(val url: String) : SearchSubmitAction
    data class OpenNativeTarget(val target: BilibiliNavigationTarget) : SearchSubmitAction
}

private val sharedShortLink = Regex(
    "(?<![A-Za-z0-9./-])(?:https?://)?b23\\.tv/[A-Za-z0-9]+(?:[?][^\\s，。！；）】]*)?",
    RegexOption.IGNORE_CASE,
)

// 搜索框只有整条输入就是稿件号时才直接跳视频（官方 search2 也是全串锚定）：
// 带空格的搜索词里出现的 av1 是 AV1 编码，不是 av1 号稿件，不能抠出来跳转。
private val standaloneVideoId = Regex(
    "(?:av[0-9]+|BV[0-9A-Za-z]{10})",
    RegexOption.IGNORE_CASE,
)

// 无 scheme 的站内链接（www.bilibili.com/video/...）仍按链接处理，不吃上面的纯文本规则。
private val bareLinkPrefix = Regex(
    "(?:https?://)?(?:[A-Za-z0-9-]+\\.)+[A-Za-z]{2,}[/?#]",
    RegexOption.IGNORE_CASE,
)

internal fun resolveSearchSubmitAction(rawKeyword: String): SearchSubmitAction {
    val keyword = rawKeyword.trim()
    if (keyword.isEmpty()) return SearchSubmitAction.Ignore

    // 分享标题里的 BV/av 字样不作为跳转依据，短链先展开到实际目标。
    val shortLink = sharedShortLink.find(keyword)?.value
    val linkCandidate = shortLink ?: BilibiliUrlParser.extractUrls(keyword).firstOrNull { url ->
        val action = resolveBilibiliLinkNavigationAction(url)
        action is BilibiliLinkNavigationAction.NativeTarget || action is BilibiliLinkNavigationAction.InAppWeb
    }
    val candidate = linkCandidate ?: keyword
    val linkAction = resolveBilibiliLinkNavigationAction(candidate)
    if (linkAction is BilibiliLinkNavigationAction.InAppWeb && isBilibiliShortWebLink(linkAction.url)) {
        return SearchSubmitAction.OpenLink(linkAction.url)
    }
    val target = BilibiliNavigationTargetParser.parse(candidate) ?: return SearchSubmitAction.OpenSearch(keyword)
    return when (target) {
        is BilibiliNavigationTarget.Search -> SearchSubmitAction.OpenSearch(target.keyword)
        is BilibiliNavigationTarget.Video -> {
            val looksLikeLink = linkCandidate != null || bareLinkPrefix.containsMatchIn(keyword)
            if (looksLikeLink || standaloneVideoId.matches(keyword)) {
                SearchSubmitAction.OpenNativeTarget(target)
            } else {
                SearchSubmitAction.OpenSearch(keyword)
            }
        }
        else -> SearchSubmitAction.OpenNativeTarget(target)
    }
}
