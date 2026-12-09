package com.android.purebilibili.feature.space

import com.android.purebilibili.data.model.response.SpaceArticleCover
import com.android.purebilibili.data.model.response.SpaceArticleItem
import com.android.purebilibili.data.model.response.SpaceArticleStats
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SpaceArticlePresentationPolicyTest {
    @Test
    fun `opus preserves formatted counts and does not fabricate missing counts`() {
        assertEquals("2.3万点赞", buildSpaceArticleStatsText(SpaceArticleItem(displayStats = listOf("2.3万点赞"))))
        assertEquals("图文", buildSpaceArticleStatsText(SpaceArticleItem(displayStats = emptyList())))
    }


    @Test
    fun `empty remote view renders an unavailable reading count instead of fake zero`() {
        val article = SpaceArticleItem(
            stats = SpaceArticleStats(view = 0, like = 11_000),
        )

        assertEquals("图文 · —阅读 · 1.1万点赞", buildSpaceArticleStatsText(article))
    }

    @Test
    fun `available remote view remains visible`() {
        val article = SpaceArticleItem(
            stats = SpaceArticleStats(view = 12_000, like = 345),
        )

        assertEquals("图文 · 1.2万阅读 · 345点赞", buildSpaceArticleStatsText(article))
    }

    @Test
    fun `cover frame keeps a usable ratio and tops long pictures`() {
        assertEquals(
            SpaceOpusCoverFrame(heightOverWidth = SPACE_OPUS_COVER_MIN_RATIO, alignToTop = false),
            resolveSpaceOpusCoverFrame(width = 160, height = 50),
        )
        assertEquals(
            SpaceOpusCoverFrame(heightOverWidth = 1f, alignToTop = false),
            resolveSpaceOpusCoverFrame(width = 0, height = 0),
        )
        assertEquals(
            SpaceOpusCoverFrame(heightOverWidth = SPACE_OPUS_COVER_MAX_RATIO, alignToTop = true),
            resolveSpaceOpusCoverFrame(width = 100, height = 400),
        )
    }

    @Test
    fun `dark theme uses the dark cover and light theme keeps the measured light cover`() {
        val article = SpaceArticleItem(
            cover = SpaceArticleCover(url = "https://i0.hdslb.com/light.jpg", width = 120, height = 80),
            darkCover = SpaceArticleCover(url = "https://i0.hdslb.com/dark.jpg", width = 120, height = 200),
            image_urls = listOf("https://i0.hdslb.com/gallery.jpg"),
        )

        assertEquals(article.darkCover, resolveSpaceOpusCover(article, darkTheme = true))
        assertEquals(
            SpaceArticleCover(url = "https://i0.hdslb.com/gallery.jpg"),
            resolveSpaceOpusCover(article, darkTheme = false),
        )
        assertEquals(
            article.cover,
            resolveSpaceOpusCover(SpaceArticleItem(cover = article.cover), darkTheme = false),
        )
    }

    @Test
    fun `card text prefers the title and caps lines the way a waterfall caption does`() {
        assertEquals("标题", resolveSpaceOpusCardText(SpaceArticleItem(title = "标题", summary = "摘要")))
        assertEquals("摘要", resolveSpaceOpusCardText(SpaceArticleItem(summary = " 摘要 ")))
        assertEquals(4, resolveSpaceOpusTitleMaxLines(hasCover = true))
        assertEquals(6, resolveSpaceOpusTitleMaxLines(hasCover = false))
    }

    @Test
    fun `opus collections stay on one row until expanded`() {
        assertEquals(2, resolveVisibleSpaceOpusCollectionCount(total = 5, columns = 2, expanded = false))
        assertEquals(5, resolveVisibleSpaceOpusCollectionCount(total = 5, columns = 2, expanded = true))
        assertEquals(1, resolveVisibleSpaceOpusCollectionCount(total = 1, columns = 2, expanded = false))
        assertEquals(false, spaceOpusCollectionsNeedToggle(total = 2, columns = 2))
        assertEquals(true, spaceOpusCollectionsNeedToggle(total = 3, columns = 2))
    }

    @Test
    fun `overlay stat uses the later corner count and keeps a real remote number`() {
        assertEquals(
            SpaceOpusCardStat("12", SpaceOpusStatKind.LIKE),
            resolveSpaceOpusCardStat(SpaceArticleItem(displayStats = listOf("632播放", "12点赞"))),
        )
        assertEquals(
            SpaceOpusCardStat("632", SpaceOpusStatKind.PLAY),
            resolveSpaceOpusCardStat(SpaceArticleItem(displayStats = listOf("12点赞", "632播放"))),
        )
        assertEquals(
            SpaceOpusCardStat("632", SpaceOpusStatKind.PLAY),
            resolveSpaceOpusCardStat(SpaceArticleItem(displayStats = listOf("632播放"))),
        )
        assertNull(resolveSpaceOpusCardStat(SpaceArticleItem(displayStats = emptyList())))
        assertEquals(
            SpaceOpusCardStat("1.1万", SpaceOpusStatKind.LIKE),
            resolveSpaceOpusCardStat(SpaceArticleItem(stats = SpaceArticleStats(like = 11_000))) { "1.1万" },
        )
        assertNull(resolveSpaceOpusCardStat(SpaceArticleItem(stats = SpaceArticleStats())))
    }
}
