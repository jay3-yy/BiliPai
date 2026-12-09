package com.android.purebilibili.feature.space

import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.SpaceArticleCover
import com.android.purebilibili.data.model.response.SpaceArticleItem
import com.android.purebilibili.data.model.response.displayImageUrls
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal fun buildSpaceArticleStatsText(
    article: SpaceArticleItem,
    statFormatter: (Long) -> String = FormatUtils::formatStat,
): String {
    article.displayStats?.let { return if (it.isEmpty()) localizedString(R.string.w14_spc_article_opus, "图文") else it.joinToString(" · ") }
    return buildList {
        add(article.category?.name?.takeIf { it.isNotBlank() } ?: localizedString(R.string.w14_spc_article_opus, "图文"))
        val viewCount = article.stats?.view ?: 0
        add(if (viewCount > 0) localizedString(R.string.w14_spc_reads_fmt, "${statFormatter(viewCount.toLong())}阅读", statFormatter(viewCount.toLong())) else localizedString(R.string.w14_spc_reads_dash, "—阅读"))
        add(localizedString(R.string.w14_spc_likes_fmt, "${statFormatter(article.stats?.like?.toLong() ?: 0)}点赞", statFormatter(article.stats?.like?.toLong() ?: 0)))
    }.joinToString(" · ")
}

/** 封面高宽比下限。再扁的横图也会抬到这个比例，避免瀑布流里出现一条缝。 */
internal const val SPACE_OPUS_COVER_MIN_RATIO = 0.68f

/** 封面高宽比上限。超长图裁到这个比例，并从顶部取景。 */
internal const val SPACE_OPUS_COVER_MAX_RATIO = 2.7f

/** 达到该高宽比的封面从顶部对齐，避免长图正文被裁到画面中部。 */
internal const val SPACE_OPUS_COVER_LONG_RATIO = 2.6f

internal data class SpaceOpusCoverFrame(
    val heightOverWidth: Float,
    val alignToTop: Boolean,
)

internal fun resolveSpaceOpusCoverFrame(width: Int, height: Int): SpaceOpusCoverFrame {
    if (width <= 0 || height <= 0) {
        return SpaceOpusCoverFrame(heightOverWidth = 1f, alignToTop = false)
    }
    val ratio = (height.toFloat() / width.toFloat()).coerceIn(
        SPACE_OPUS_COVER_MIN_RATIO,
        SPACE_OPUS_COVER_MAX_RATIO,
    )
    return SpaceOpusCoverFrame(
        heightOverWidth = ratio,
        alignToTop = ratio >= SPACE_OPUS_COVER_LONG_RATIO,
    )
}

internal fun resolveSpaceOpusCover(article: SpaceArticleItem, darkTheme: Boolean): SpaceArticleCover? {
    if (darkTheme) {
        article.darkCover?.takeIf { it.url.isNotBlank() }?.let { return it }
    }
    val url = article.displayImageUrls(darkTheme = false).firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
    val measured = article.cover?.takeIf { it.url == url }
    return SpaceArticleCover(url = url, width = measured?.width ?: 0, height = measured?.height ?: 0)
}

internal fun resolveSpaceOpusCardText(article: SpaceArticleItem): String =
    article.title.ifBlank { article.summary }.trim()

internal fun resolveSpaceOpusTitleMaxLines(hasCover: Boolean): Int = if (hasCover) 4 else 6

/** 文集封面宽高比，和 PiliPlus 文集格同一比例。 */
internal const val SPACE_OPUS_COLLECTION_COVER_ASPECT_RATIO = 0.85f

internal fun resolveVisibleSpaceOpusCollectionCount(
    total: Int,
    columns: Int,
    expanded: Boolean,
): Int {
    if (total <= 0) return 0
    val row = columns.coerceAtLeast(1)
    return if (!expanded && total > row) row else total
}

internal fun spaceOpusCollectionsNeedToggle(total: Int, columns: Int): Boolean =
    total > columns.coerceAtLeast(1)

internal enum class SpaceOpusStatKind {
    LIKE,
    PLAY,
    READ,
    COMMENT,
    FAVORITE,
    COIN,
    OTHER,
}

internal data class SpaceOpusCardStat(
    val text: String,
    val kind: SpaceOpusStatKind,
)

internal fun resolveSpaceOpusCardStat(
    article: SpaceArticleItem,
    formatCount: (Long) -> String = FormatUtils::formatStat,
): SpaceOpusCardStat? {
    article.displayStats?.let { stats ->
        // 封面角标只取服务端下发的后一个计数，和 PiliPlus 的 bottomLeftText2 同一位置。
        return stats.mapNotNull(::parseSpaceOpusStatLabel).lastOrNull()
    }
    val likeCount = article.stats?.like ?: 0
    if (likeCount > 0) {
        return SpaceOpusCardStat(formatCount(likeCount.toLong()), SpaceOpusStatKind.LIKE)
    }
    val viewCount = article.stats?.view ?: 0
    if (viewCount > 0) {
        return SpaceOpusCardStat(formatCount(viewCount.toLong()), SpaceOpusStatKind.READ)
    }
    return null
}

private val SPACE_OPUS_STAT_SUFFIXES = listOf(
    "点赞" to SpaceOpusStatKind.LIKE,
    "播放" to SpaceOpusStatKind.PLAY,
    "阅读" to SpaceOpusStatKind.READ,
    "评论" to SpaceOpusStatKind.COMMENT,
    "收藏" to SpaceOpusStatKind.FAVORITE,
    "硬币" to SpaceOpusStatKind.COIN,
    "弹幕" to SpaceOpusStatKind.OTHER,
)

private fun parseSpaceOpusStatLabel(raw: String): SpaceOpusCardStat? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    val match = SPACE_OPUS_STAT_SUFFIXES.firstOrNull { text.endsWith(it.first) }
    if (match == null) return SpaceOpusCardStat(text, SpaceOpusStatKind.OTHER)
    val number = text.removeSuffix(match.first).trim()
    if (number.isEmpty()) return null
    return SpaceOpusCardStat(number, match.second)
}
