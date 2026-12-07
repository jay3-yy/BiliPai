package com.android.purebilibili.core.plugin.feed

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import org.jsoup.Jsoup
import java.net.URI
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

data class ResolvedSubscription(
    val url: String,
    val title: String,
    val discoveredFromPage: Boolean = false,
)

/** 从网页 HTML 的 `<link rel="alternate" ...>` 中提取 RSS/Atom 订阅地址。 */
internal fun discoverFeedUrlsFromHtml(html: String, baseUrl: String): List<String> {
    if (html.isBlank()) return emptyList()
    return runCatching {
        val document = Jsoup.parse(html, baseUrl)
        document.select("link[rel][href]")
            .filter { element ->
                val relTokens = element.attr("rel").lowercase().split(Regex("\\s+"))
                val type = element.attr("type").lowercase()
                "alternate" in relTokens && (
                    type.contains("rss") ||
                        type.contains("atom") ||
                        type == "application/xml" ||
                        type == "text/xml"
                    )
            }
            .mapNotNull { resolveFeedUrl(it.attr("href"), document.baseUri().ifBlank { baseUrl }) }
            .distinct()
    }.getOrDefault(emptyList())
}

internal fun chooseSubscriptionTitle(manualTitle: String, parsedTitle: String?, url: String): String {
    val address = url.trim()
    manualTitle.trim().takeIf { it.isNotEmpty() && it != address }?.let { return it }
    parsedTitle?.trim()?.replace(Regex("\\s+"), " ")
        ?.takeIf { it.isNotEmpty() && it != address }?.let { return it }
    return runCatching {
        val uri = URI(address)
        val host = uri.host?.removePrefix("www.")?.takeIf { it.isNotBlank() } ?: return@runCatching address
        val path = uri.path.orEmpty().trim('/')
        if (path.isBlank() || path.lowercase() in setOf("feed", "rss", "atom.xml", "index.xml", "feed.xml")) {
            host
        } else {
            "$host/$path"
        }
    }.getOrDefault(address)
}

suspend fun resolveSubscriptionCandidate(
    url: String,
    manualTitle: String = "",
): Result<ResolvedSubscription> {
    val address = url.trim()
    if (!isHttpFeedUrl(address)) {
        return Result.failure(IllegalArgumentException(localizedString(R.string.w17_feed_http_only, "只接受 http 或 https 订阅地址")))
    }
    return fetchFeedXml(address).fold(
        onSuccess = { body ->
            val direct = runCatching {
                val feed = parseFeedDocument(body, sourceId = address, sourceTitle = "", sourceUrl = address)
                ResolvedSubscription(
                    url = address,
                    title = chooseSubscriptionTitle(manualTitle, feed.title, address),
                    discoveredFromPage = false,
                )
            }
            if (direct.isSuccess) return direct
            // 输入的如果是网站首页或文章页 HTML，尝试自动嗅探 <link rel="alternate"> 订阅源。
            val discoveredUrls = discoverFeedUrlsFromHtml(body, address)
            for (candidateUrl in discoveredUrls.take(3)) {
                val candidateFeed = fetchFeedXml(candidateUrl).mapCatching { candidateXml ->
                    val parsed = parseFeedDocument(
                        candidateXml,
                        sourceId = candidateUrl,
                        sourceTitle = "",
                        sourceUrl = candidateUrl,
                    )
                    ResolvedSubscription(
                        url = candidateUrl,
                        title = chooseSubscriptionTitle(manualTitle, parsed.title, candidateUrl),
                        discoveredFromPage = true,
                    )
                }.getOrNull()
                if (candidateFeed != null) return Result.success(candidateFeed)
            }
            Result.failure(IllegalArgumentException(localizedString(R.string.w17_feed_bad_rss, "这不是可识别的 RSS 或 Atom 地址")))
        },
        onFailure = {
            Result.success(
                ResolvedSubscription(
                    url = address,
                    title = chooseSubscriptionTitle(manualTitle, null, address),
                    discoveredFromPage = false,
                )
            )
        },
    )
}

suspend fun resolveSubscriptionTitle(url: String, manualTitle: String = ""): Result<String> {
    val address = url.trim()
    if (manualTitle.isNotBlank() && manualTitle.trim() != address) return Result.success(manualTitle.trim())
    return resolveSubscriptionCandidate(address, manualTitle).map { it.title }
}

/**
 * 占位标题：导入时没有真实标题的条目以 url 作为标题，等待后台补全。
 */
fun needsTitleResolution(feed: SavedSubscriptionFeed): Boolean =
    feed.title.isBlank() || feed.title == feed.url

private val titleRefreshMutex = Mutex()

/**
 * 批量导入不再逐源抓标题（几百个源会卡住导入几分钟）。导入即时完成，
 * 之后再调用本函数后台补全占位标题：抓取成功才覆盖，失败的条目保留
 * 占位标题，下次触发（再次导入或进入订阅设置页）自动重试。
 */
suspend fun refreshMissingSubscriptionTitles(context: Context) {
    titleRefreshMutex.withLock {
        val pending = SubscriptionFeedStore.list(context).filter(::needsTitleResolution)
        if (pending.isEmpty()) return
        val gate = Semaphore(3)
        coroutineScope {
            pending.map { feed ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        val parsedTitle = fetchFeedXml(feed.url).mapCatching { xml ->
                            parseFeedDocument(xml, sourceId = feed.id, sourceTitle = "", sourceUrl = feed.url).title
                        }.getOrNull()
                        val title = parsedTitle?.let { chooseSubscriptionTitle("", it, feed.url) }
                        if (!title.isNullOrBlank() && title != feed.url) {
                            SubscriptionFeedStore.updateTitle(context, feed.id, title)
                        }
                    }
                }
            }.awaitAll()
        }
    }
}
