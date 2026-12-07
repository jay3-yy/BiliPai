package com.android.purebilibili.feature.search

import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.database.entity.SearchHistory
import com.android.purebilibili.data.model.response.HotItem
import com.android.purebilibili.data.model.response.SearchSuggestItem
import com.android.purebilibili.data.model.response.SearchSuggestItemType
import com.android.purebilibili.data.model.response.SearchSuggestPreIcon
import com.android.purebilibili.data.model.response.SearchSuggestTag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchUiModelsTest {

    @Test
    fun hotItemMapping_normalizesProtocolRelativeIcon() {
        val model = HotItem(
            keyword = "Vitality G2",
            show_name = "Vitality G2",
            icon = "//i0.hdslb.com/hot.png",
            show_live_icon = true,
            recommend_reason = "热"
        ).toSearchKeywordUiModel()

        assertEquals("Vitality G2", model.keyword)
        assertEquals("https://i0.hdslb.com/hot.png", model.iconUrl)
        assertTrue(model.showLiveBadge)
        assertEquals("热", model.subtitle)
    }

    @Test
    fun officialSearchRecommendation_usesDisplayNameAndReadableReasonButSubmitsKeyword() {
        val model = HotItem(
            keyword = "猫",
            show_name = "猫咪视频",
            recommend_reason = "猜你喜欢·已关注"
        ).toSearchKeywordUiModel()

        assertEquals("猫", model.keyword)
        assertEquals("猫咪视频", model.title)
        assertEquals("猜你喜欢 已关注", model.subtitle)
    }

    @Test
    fun searchSuggestMapping_prefersTermAndStripsFallbackMarkup() {
        val model = SearchSuggestTag(
            term = "黑神话",
            value = "",
            name = "<suggest_high_light>黑神话</suggest_high_light>悟空"
        ).toSearchSuggestionUiModel()

        assertEquals("黑神话", model.keyword)
        assertEquals("<suggest_high_light>黑神话</suggest_high_light>悟空", model.richText)
        assertEquals("黑神话悟空", "<suggest_high_light>黑神话</suggest_high_light>悟空".stripSearchMarkup())
    }

    @Test
    fun buildSuggestionAnnotatedString_handlesFullyHighlightedKeyword() {
        val annotated = buildSuggestionAnnotatedString(
            richText = "<suggest_high_light>黑神话</suggest_high_light>",
            fallback = "黑神话",
            highlightColor = Color.Red
        )

        assertEquals("黑神话", annotated.text)
        assertEquals(1, annotated.spanStyles.size)
        assertEquals(0, annotated.spanStyles.first().start)
        assertEquals(annotated.text.length, annotated.spanStyles.first().end)
    }

    @Test
    fun buildSuggestionAnnotatedString_preservesSuffixAfterHighlight() {
        val annotated = buildSuggestionAnnotatedString(
            richText = "<suggest_high_light>黑神话</suggest_high_light>悟空",
            fallback = "黑神话悟空",
            highlightColor = Color.Red
        )

        assertEquals("黑神话悟空", annotated.text)
        assertEquals(1, annotated.spanStyles.size)
        assertEquals(0, annotated.spanStyles.first().start)
        assertEquals(3, annotated.spanStyles.first().end)
    }

    @Test
    fun grpcSuggestItem_mapsUpDirectAndPgcDirectAndMergesLocalHistory() {
        val up = SearchSuggestItem(
            keyword = "影视飓风",
            type = SearchSuggestItemType.UP,
            mid = 946974L,
            fans = 12000000,
            archives = 520,
            level = 6,
            showLiveIcon = true,
            roomId = 777L,
        ).toSearchSuggestionUiModel()
        assertEquals(SearchSuggestionKind.UP_DIRECT, up.kind)
        assertEquals(946974L, up.uid)
        assertTrue(up.isLive)

        val pgc = SearchSuggestItem(
            keyword = "凡人修仙传",
            type = SearchSuggestItemType.PGC,
            seasonId = 28747L,
            seasonTypeName = "番剧",
            area = "中国大陆",
            rating = 9.7,
        ).toSearchSuggestionUiModel()
        assertEquals(SearchSuggestionKind.PGC_DIRECT, pgc.kind)
        assertEquals(28747L, pgc.seasonId)
        assertEquals(9.7, pgc.rating ?: 0.0, 0.01)

        val kw = SearchSuggestItem(
            keyword = "影视后期",
            type = SearchSuggestItemType.KEYWORD,
            preIcon = SearchSuggestPreIcon.SEARCH,
            showFillBackArrow = true,
        ).toSearchSuggestionUiModel()
        assertFalse(kw.isHistory)

        val merged = mergeLocalHistoryWithSuggestions(
            query = "影视",
            history = listOf(SearchHistory(keyword = "影视后期"), SearchHistory(keyword = "影视特效")),
            remote = listOf(up, kw),
        )
        // UP 直达置顶，本地未命中远端历史前置，同词升级为历史时钟图标
        assertEquals(SearchSuggestionKind.UP_DIRECT, merged[0].kind)
        assertEquals("影视特效", merged[1].keyword)
        assertTrue(merged[1].isHistory)
        assertEquals("影视后期", merged[2].keyword)
        assertTrue(merged[2].isHistory)
    }
}
