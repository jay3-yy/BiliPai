package com.android.purebilibili.feature.space

import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.SpaceArticleItem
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
