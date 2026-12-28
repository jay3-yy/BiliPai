package com.android.purebilibili.core.plugin.feed

import com.android.purebilibili.R
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.core.util.BilibiliNavigationTargetParser
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.isBilibiliHost
import com.android.purebilibili.core.util.localizedString
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.jsoup.Jsoup
import java.util.Locale

internal class BilibiliPreviewLookup private constructor(
    val url: HttpUrl,
    val kind: PublicLinkPreviewKind,
    val pageUrl: HttpUrl,
) {
    companion object {
        fun forPage(page: HttpUrl): BilibiliPreviewLookup? {
            if (!isBilibiliHost(page.host)) return null
            val target = BilibiliNavigationTargetParser.parse(page.toString())
            val resolved: Pair<HttpUrl, PublicLinkPreviewKind>? = when (target) {
                is BilibiliNavigationTarget.Video -> {
                    if (page.pathSegments.firstOrNull() != "video") return null
                    val id = target.videoId
                    if (!id.equals(page.pathSegments.getOrNull(1), ignoreCase = true)) return null
                    val aid = id.takeIf { it.startsWith("av", ignoreCase = true) }?.drop(2)?.toLongOrNull()
                    val endpoint = when {
                        aid != null && aid > 0 -> videoApi.lookup("aid", aid)
                        videoBvid.matches(id) -> videoApi.lookup("bvid", "BV" + id.drop(2))
                        else -> null
                    }
                    endpoint?.let { it to PublicLinkPreviewKind.VIDEO }
                }
                is BilibiliNavigationTarget.Live ->
                    roomApi.lookup("room_id", target.roomId)?.let { it to PublicLinkPreviewKind.LIVE }
                is BilibiliNavigationTarget.BangumiSeason ->
                    seasonApi.lookup("season_id", target.seasonId)?.let { it to PublicLinkPreviewKind.BANGUMI }
                is BilibiliNavigationTarget.BangumiEpisode ->
                    seasonApi.lookup("ep_id", target.epId)?.let { it to PublicLinkPreviewKind.BANGUMI }
                is BilibiliNavigationTarget.Space ->
                    userCardApi.lookup("mid", target.mid)
                        ?.newBuilder()
                        ?.addQueryParameter("photo", "false")
                        ?.build()
                        ?.let { it to PublicLinkPreviewKind.SPACE }
                is BilibiliNavigationTarget.Article ->
                    articleApi.lookup("id", target.articleId)?.let { it to PublicLinkPreviewKind.ARTICLE }
                is BilibiliNavigationTarget.ArticleCollection ->
                    articleCollectionApi.lookup("id", target.collectionId)
                        ?.let { it to PublicLinkPreviewKind.ARTICLE_COLLECTION }
                is BilibiliNavigationTarget.FavoriteFolder ->
                    favoriteFolderApi.lookup("media_id", target.mediaId)
                        ?.let { it to PublicLinkPreviewKind.FAVORITE_FOLDER }
                else -> null
            }
            return resolved?.let { (endpoint, kind) ->
                BilibiliPreviewLookup(url = endpoint, kind = kind, pageUrl = page)
            }
        }

        private val videoApi = "https://api.bilibili.com/x/web-interface/view".toHttpUrl()
        private val roomApi = "https://api.live.bilibili.com/room/v1/Room/get_info".toHttpUrl()
        private val seasonApi = "https://api.bilibili.com/pgc/view/web/season".toHttpUrl()
        private val userCardApi = "https://api.bilibili.com/x/web-interface/card".toHttpUrl()
        private val articleApi = "https://api.bilibili.com/x/article/viewinfo".toHttpUrl()
        private val articleCollectionApi = "https://api.bilibili.com/x/article/list/web/articles".toHttpUrl()
        private val favoriteFolderApi = "https://api.bilibili.com/x/v3/fav/folder/info".toHttpUrl()
        private val videoBvid = Regex("BV[A-Za-z0-9]{10}", RegexOption.IGNORE_CASE)

        private fun HttpUrl.lookup(name: String, id: Long): HttpUrl? =
            if (id > 0) lookup(name, id.toString()) else null

        private fun HttpUrl.lookup(name: String, id: String): HttpUrl =
            newBuilder().addQueryParameter(name, id).build()
    }
}

internal fun isPublicBilibiliToyPage(url: HttpUrl): Boolean =
    url.host in setOf("www.bilibili.com", "m.bilibili.com", "bilibili.com") &&
        url.pathSegments.size == 3 && url.pathSegments.first() == "toy" &&
        bilibiliToySlug.matches(url.pathSegments[1]) && url.pathSegments.last() == "index.html"

private val bilibiliToySlug = Regex("[A-Za-z0-9_-]+")

private val bilibiliShortCode = Regex("[A-Za-z0-9]+")

internal fun isPublicBilibiliShortLink(url: HttpUrl): Boolean =
    url.host == "b23.tv" && url.pathSegments.singleOrNull()?.let(bilibiliShortCode::matches) == true

internal fun resolveBilibiliShortPreviewPage(url: HttpUrl, location: String): HttpUrl? {
    val redirect = url.resolve(location) ?: return null
    val page = publicLinkPreviewUrl(redirect.toString()) ?: return null
    return page.takeIf { isBilibiliHost(it.host) }
}

internal suspend fun fetchBilibiliShortLinkPreview(url: HttpUrl): PublicLinkPreview? =
    loadPublicLinkPreviewCached(url) {
        // 只读取短链的首跳地址，后续请求按公开内容类型生成。
        val request = Request.Builder().url(url).build()
        val page = readPublicPreviewResponse(request) { response ->
            if (response.isRedirect) {
                response.header("Location")?.let { resolveBilibiliShortPreviewPage(url, it) }
            } else null
        } ?: return@loadPublicLinkPreviewCached null
        val lookup = BilibiliPreviewLookup.forPage(page)
        val preview = when {
            lookup != null -> fetchBilibiliLinkPreview(lookup)
            isPublicBilibiliToyPage(page) -> fetchPublicLinkPreview(page)
            else -> null
        }
        preview?.copy(
            resolvedHost = preview.resolvedHost ?: page.host,
            canonicalUrl = preview.canonicalUrl ?: page,
        )
    }

internal suspend fun fetchBilibiliLinkPreview(lookup: BilibiliPreviewLookup): PublicLinkPreview? =
    loadPublicLinkPreviewCached(lookup.url) {
        // 公开 API 只接收由站内路由解析出的内容 ID。
        val request = Request.Builder().url(lookup.url)
            .tag(BilibiliPreviewLookup::class.java, lookup)
            .header("Accept", "application/json")
            .build()
        readPublicPreviewResponse(request) {
            if (it.isSuccessful) {
                parseBilibiliLinkPreview(
                    json = it.peekBody(256L * 1024).string(),
                    kind = lookup.kind,
                    canonicalUrl = lookup.pageUrl,
                )
            } else null
        }
    }

internal fun parseBilibiliLinkPreview(
    json: String,
    kind: PublicLinkPreviewKind = PublicLinkPreviewKind.WEB,
    canonicalUrl: HttpUrl? = null,
): PublicLinkPreview? {
    val response = try {
        Json.parseToJsonElement(json) as? JsonObject ?: return null
    } catch (_: SerializationException) {
        return null
    }
    if ((response["code"] as? JsonPrimitive)?.intOrNull != 0) return null
    val data = response["data"] as? JsonObject ?: response["result"] as? JsonObject ?: return null

    return when (kind) {
        PublicLinkPreviewKind.SPACE -> parseSpacePreview(data, canonicalUrl)
        PublicLinkPreviewKind.ARTICLE -> parseArticlePreview(data, canonicalUrl)
        PublicLinkPreviewKind.ARTICLE_COLLECTION -> parseArticleCollectionPreview(data, canonicalUrl)
        PublicLinkPreviewKind.FAVORITE_FOLDER -> parseFavoriteFolderPreview(data, canonicalUrl)
        PublicLinkPreviewKind.VIDEO -> parseVideoPreview(data, canonicalUrl)
        PublicLinkPreviewKind.LIVE -> parseLivePreview(data, canonicalUrl)
        PublicLinkPreviewKind.BANGUMI -> parseBangumiPreview(data, canonicalUrl)
        else -> parseGenericBilibiliPreview(data, kind, canonicalUrl)
    }
}

private fun parseVideoPreview(data: JsonObject, canonicalUrl: HttpUrl?): PublicLinkPreview? {
    val title = data.previewText("title").takeIf(String::isNotBlank) ?: return null
    val description = data.previewText("desc").ifBlank { data.previewText("dynamic") }
    val ownerName = data.obj("owner")?.previewText("name").orEmpty()
    val duration = data.longOrNull("duration")?.takeIf { it > 0L }
    val views = data.obj("stat")?.longOrNull("view")?.takeIf { it > 0L }
    val aid = data.longOrNull("aid")?.takeIf { it > 0L }
    val metaParts = buildList {
        if (ownerName.isNotBlank()) add(ownerName)
        if (duration != null) add(FormatUtils.formatDuration(duration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()))
        if (views != null) add(
            localizedString(
                R.string.link_preview_meta_views,
                "${formatPreviewCompactCount(views)}播放",
                formatPreviewCompactCount(views),
            ),
        )
    }
    return PublicLinkPreview(
        title = title.take(200),
        description = cleanPreviewFragment(description),
        imageUrl = normalizeBilibiliCoverUrl(data.previewText("pic")),
        kind = PublicLinkPreviewKind.VIDEO,
        resolvedHost = canonicalUrl?.host,
        metaLine = metaParts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
        videoAid = aid,
        canonicalUrl = canonicalUrl,
    )
}

private fun parseLivePreview(data: JsonObject, canonicalUrl: HttpUrl?): PublicLinkPreview? {
    val title = data.previewText("title").takeIf(String::isNotBlank) ?: return null
    val description = data.previewText("description")
    val liveStatus = data.intOrNull("live_status")
    val isLive = liveStatus == 1
    val statusText = when (liveStatus) {
        1 -> localizedString(R.string.link_preview_live_on, "直播中")
        2 -> localizedString(R.string.link_preview_live_replay, "轮播中")
        0 -> localizedString(R.string.link_preview_live_off, "未开播")
        else -> ""
    }
    val areaName = data.previewText("area_name")
    val online = data.longOrNull("online")?.takeIf { isLive && it > 0L }
    val metaParts = buildList {
        if (statusText.isNotBlank()) add(statusText)
        if (areaName.isNotBlank()) add(areaName)
        if (online != null) add(
            localizedString(
                R.string.link_preview_meta_watching,
                "${formatPreviewCompactCount(online)}人气",
                formatPreviewCompactCount(online),
            ),
        )
    }
    val cover = data.previewText("user_cover").ifBlank { data.previewText("keyframe") }
    return PublicLinkPreview(
        title = title.take(200),
        description = cleanPreviewFragment(description),
        imageUrl = normalizeBilibiliCoverUrl(cover),
        kind = PublicLinkPreviewKind.LIVE,
        resolvedHost = canonicalUrl?.host,
        metaLine = metaParts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
        canonicalUrl = canonicalUrl,
        isLiveActive = isLive,
    )
}

private fun parseBangumiPreview(data: JsonObject, canonicalUrl: HttpUrl?): PublicLinkPreview? {
    val title = data.previewText("title").takeIf(String::isNotBlank) ?: return null
    val description = data.previewText("evaluate")
    val newEpDesc = data.obj("new_ep")?.previewText("desc").orEmpty()
    val score = data.obj("rating")?.doubleOrNull("score")?.takeIf { it > 0.0 }
    val metaParts = buildList {
        if (newEpDesc.isNotBlank()) add(newEpDesc)
        if (score != null) add(
            localizedString(
                R.string.link_preview_meta_score,
                "${String.format(Locale.US, "%.1f", score)}分",
                String.format(Locale.US, "%.1f", score),
            ),
        )
    }
    return PublicLinkPreview(
        title = title.take(200),
        description = cleanPreviewFragment(description),
        imageUrl = normalizeBilibiliCoverUrl(data.previewText("cover")),
        kind = PublicLinkPreviewKind.BANGUMI,
        resolvedHost = canonicalUrl?.host,
        metaLine = metaParts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
        canonicalUrl = canonicalUrl,
    )
}

private fun parseSpacePreview(data: JsonObject, canonicalUrl: HttpUrl?): PublicLinkPreview? {
    val card = data.obj("card") ?: return null
    val name = card.previewText("name").takeIf(String::isNotBlank) ?: return null
    val officialTitle = card.obj("Official")?.previewText("title").orEmpty()
    val sign = card.previewText("sign").ifBlank { officialTitle }
    val follower = data.longOrNull("follower")?.takeIf { it >= 0L }
    val archiveCount = data.longOrNull("archive_count")?.takeIf { it > 0L }
    val metaParts = buildList {
        if (follower != null) add(
            localizedString(
                R.string.link_preview_meta_followers,
                "${formatPreviewCompactCount(follower)}粉丝",
                formatPreviewCompactCount(follower),
            ),
        )
        if (archiveCount != null) add(
            localizedString(
                R.string.link_preview_meta_videos,
                "${archiveCount}投稿",
                archiveCount.toString(),
            ),
        )
    }
    return PublicLinkPreview(
        title = name.take(200),
        description = cleanPreviewFragment(sign),
        imageUrl = normalizeBilibiliCoverUrl(card.previewText("face")),
        kind = PublicLinkPreviewKind.SPACE,
        resolvedHost = canonicalUrl?.host,
        metaLine = metaParts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
        canonicalUrl = canonicalUrl,
        isAvatarImage = true,
    )
}

private fun parseArticlePreview(data: JsonObject, canonicalUrl: HttpUrl?): PublicLinkPreview? {
    val title = data.previewText("title").takeIf(String::isNotBlank) ?: return null
    val authorName = data.previewText("author_name")
    val views = data.obj("stats")?.longOrNull("view")?.takeIf { it > 0L }
    val metaParts = buildList {
        if (authorName.isNotBlank()) add(authorName)
        if (views != null) add(
            localizedString(
                R.string.link_preview_meta_reads,
                "${formatPreviewCompactCount(views)}阅读",
                formatPreviewCompactCount(views),
            ),
        )
    }
    val cover = data.previewText("banner_url")
        .ifBlank { data.firstArrayString("image_urls") }
        .ifBlank { data.firstArrayString("origin_image_urls") }
    return PublicLinkPreview(
        title = title.take(200),
        description = cleanPreviewFragment(data.previewText("summary")),
        imageUrl = normalizeBilibiliCoverUrl(cover),
        kind = PublicLinkPreviewKind.ARTICLE,
        resolvedHost = canonicalUrl?.host,
        metaLine = metaParts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
        canonicalUrl = canonicalUrl,
    )
}

private fun parseArticleCollectionPreview(data: JsonObject, canonicalUrl: HttpUrl?): PublicLinkPreview? {
    val listObj = data.obj("list") ?: return null
    val title = listObj.previewText("name").takeIf(String::isNotBlank) ?: return null
    val authorName = data.obj("author")?.previewText("name").orEmpty()
    val count = listObj.longOrNull("articles_count")?.takeIf { it > 0L }
    val metaParts = buildList {
        if (authorName.isNotBlank()) add(authorName)
        if (count != null) add(
            localizedString(
                R.string.link_preview_meta_items,
                "${count}篇内容",
                count.toString(),
            ),
        )
    }
    return PublicLinkPreview(
        title = title.take(200),
        description = cleanPreviewFragment(listObj.previewText("summary")),
        imageUrl = normalizeBilibiliCoverUrl(listObj.previewText("image_url")),
        kind = PublicLinkPreviewKind.ARTICLE_COLLECTION,
        resolvedHost = canonicalUrl?.host,
        metaLine = metaParts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
        canonicalUrl = canonicalUrl,
    )
}

private fun parseFavoriteFolderPreview(data: JsonObject, canonicalUrl: HttpUrl?): PublicLinkPreview? {
    val title = data.previewText("title").takeIf(String::isNotBlank) ?: return null
    val ownerName = data.obj("upper")?.previewText("name").orEmpty()
    val count = data.longOrNull("media_count")?.takeIf { it >= 0L }
    val metaParts = buildList {
        if (ownerName.isNotBlank()) add(ownerName)
        if (count != null) add(
            localizedString(
                R.string.link_preview_meta_folder_items,
                "${count}个内容",
                count.toString(),
            ),
        )
    }
    return PublicLinkPreview(
        title = title.take(200),
        description = cleanPreviewFragment(data.previewText("intro")),
        imageUrl = normalizeBilibiliCoverUrl(data.previewText("cover")),
        kind = PublicLinkPreviewKind.FAVORITE_FOLDER,
        resolvedHost = canonicalUrl?.host,
        metaLine = metaParts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
        canonicalUrl = canonicalUrl,
    )
}

private fun parseGenericBilibiliPreview(
    data: JsonObject,
    kind: PublicLinkPreviewKind,
    canonicalUrl: HttpUrl?,
): PublicLinkPreview? {
    val title = data.previewText("title").takeIf(String::isNotBlank) ?: return null
    val description = data.previewText("desc").ifBlank { data.previewText("description") }
        .ifBlank { data.previewText("evaluate") }
    val cover = data.previewText("pic").ifBlank { data.previewText("user_cover") }
        .ifBlank { data.previewText("cover") }
    return PublicLinkPreview(
        title = title.take(200),
        description = cleanPreviewFragment(description),
        imageUrl = normalizeBilibiliCoverUrl(cover),
        kind = kind,
        resolvedHost = canonicalUrl?.host,
        canonicalUrl = canonicalUrl,
    )
}

internal fun formatPreviewCompactCount(count: Long): String = when {
    count >= 100_000_000L -> String.format(Locale.US, "%.1f亿", count / 100_000_000.0)
    count >= 10_000L -> String.format(Locale.US, "%.1f万", count / 10_000.0)
    else -> count.toString()
}

private fun cleanPreviewFragment(raw: String): String =
    if (raw.isBlank()) "" else Jsoup.parseBodyFragment(raw).text().take(300)

private fun normalizeBilibiliCoverUrl(cover: String): HttpUrl? {
    if (cover.isBlank()) return null
    val coverUrl = when {
        cover.startsWith("//") -> "https:$cover"
        cover.startsWith("http://") -> "https://" + cover.removePrefix("http://")
        else -> cover
    }
    return publicLinkPreviewUrl(coverUrl)
}

private fun JsonObject.previewText(name: String): String =
    (this[name] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()

private fun JsonObject.obj(name: String): JsonObject? = this[name] as? JsonObject

private fun JsonObject.intOrNull(name: String): Int? = (this[name] as? JsonPrimitive)?.intOrNull

private fun JsonObject.longOrNull(name: String): Long? = (this[name] as? JsonPrimitive)?.longOrNull

private fun JsonObject.doubleOrNull(name: String): Double? = (this[name] as? JsonPrimitive)?.doubleOrNull

private fun JsonObject.firstArrayString(name: String): String {
    val array = this[name] as? JsonArray ?: return ""
    return array.firstNotNullOfOrNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotBlank) }.orEmpty()
}
