package com.android.purebilibili.core.plugin.feed

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
data class FeedSource(
    val id: String,
    val title: String,
    val url: String,
    /** 分组名，空串表示未分组。 */
    val group: String = "",
)

@Immutable
data class ParsedFeed(
    val title: String,
    val items: List<ParsedFeedItem>,
)

@Immutable
@Serializable
data class ParsedFeedItem(
    val id: String,
    val sourceId: String,
    val sourceTitle: String,
    val title: String,
    val link: String,
    val author: String,
    val publishedEpochSec: Long?,
    val summary: String,
    val htmlContent: String,
    val imageUrl: String?,
    val coverAspectRatio: Float = 0.75f,
)

@Immutable
sealed interface FeedInline {
    @Immutable
    data class Text(
        val text: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val code: Boolean = false,
    ) : FeedInline

    @Immutable
    data class Link(
        val text: String,
        val url: String,
    ) : FeedInline
}

@Immutable
sealed interface FeedBlock {
    @Immutable
    data class Heading(val level: Int, val inlines: List<FeedInline>) : FeedBlock
    @Immutable
    data class Paragraph(val inlines: List<FeedInline>) : FeedBlock
    @Immutable
    data class Image(val url: String, val alt: String, val caption: String = "") : FeedBlock
    @Immutable
    data class Quote(val inlines: List<FeedInline>) : FeedBlock
    @Immutable
    data class Code(val text: String) : FeedBlock
    @Immutable
    data class BulletList(val items: List<List<FeedInline>>) : FeedBlock
    @Immutable
    data class NumberedList(val items: List<List<FeedInline>>) : FeedBlock
    @Immutable
    data class EmbeddedLink(val title: String, val url: String) : FeedBlock
    @Immutable
    data object Divider : FeedBlock
    @Immutable
    data class Table(
        val headers: List<List<FeedInline>>,
        val rows: List<List<List<FeedInline>>>,
    ) : FeedBlock
}

@Immutable
data class FeedSourceError(
    val sourceId: String,
    val sourceTitle: String,
    val message: String,
)

@Immutable
data class FeedLoadSnapshot(
    val items: List<ParsedFeedItem>,
    val errors: List<String>,
    val validators: Map<String, FeedConditionalValidators> = emptyMap(),
    /** 刷新进度：已完成源数 / 总源数，用于长刷新时的可见反馈。 */
    val completedSources: Int = 0,
    val totalSources: Int = 0,
    val sourceErrors: List<FeedSourceError> = emptyList(),
    /** 本次增量回调是否实际新增了条目（304 或失败时为 false，调用方可跳过重复合并排序）。 */
    val itemsChanged: Boolean = true,
)
