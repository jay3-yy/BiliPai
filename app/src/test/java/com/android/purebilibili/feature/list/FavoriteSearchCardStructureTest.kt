package com.android.purebilibili.feature.list

import java.io.File
import kotlin.test.Test
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/**
 * 收藏搜索结果卡片形态的结构回归测试。
 *
 * 纯策略单测只验证「模式解析」本身；这里锁住调用点与渲染分支的接线，
 * 防止后续重构把收藏搜索结果又回退到收藏精简卡，或额外塞回统计行。
 */
class FavoriteSearchCardStructureTest {

    @Test
    fun `favorite search results reuse the untouched history card`() {
        val source = loadSource(COMMON_LIST_SCREEN_PATH)
        val searchCall = source.substringAfter("shouldShowFavoriteSearchResults && favoriteViewModel != null")
            .substringBefore("onCollectionClick = onCollectionClick")
        val searchCardBranch = source
            .substringAfter("cardVariant == CommonListVideoCardVariant.FAVORITE_SEARCH_RESULT")
            .substringBefore("ElegantVideoCard(")

        assertTrue(
            "favorite search call site must opt into search result cards",
            searchCall.contains("useSearchResultCard = true"),
        )
        assertTrue(
            "search result branch must render HistoryPersonalCard",
            searchCardBranch.contains("HistoryPersonalCard("),
        )
        assertFalse(
            "favorite search result must not opt into the stats row",
            searchCardBranch.contains("showStatsInInfo"),
        )
        assertFalse(
            "favorite search result must not render play/danmaku stats",
            searchCardBranch.contains("HorizontalVideoStatRow"),
        )
        assertTrue(
            "removing favorite action must stay available as a functional menu item",
            searchCardBranch.contains("w13_remove_from_fav_folder"),
        )
        assertTrue(
            "unknown favorite progress must not masquerade as completed playback",
            searchCardBranch.contains("progress = video.progress.coerceAtLeast(0)"),
        )
    }

    @Test
    fun `history list opts into playback stats without changing favorite search`() {
        val screen = loadSource(COMMON_LIST_SCREEN_PATH)
        val historyCall = screen.substringAfter("if (historyViewModel != null)")
            .substringBefore("} else {")
        assertTrue(
            "history list follows the home playback-stat placement",
            historyCall.contains("showHistoryPlaybackStats = true"),
        )
        val cardSource = loadSource(HISTORY_PERSONAL_CARD_PATH)
        assertTrue(
            "history card places stats through the shared placement",
            cardSource.contains("resolvePersonalCardPlaybackStatPlacement"),
        )
        assertTrue(
            "history card still keeps the viewed-at row",
            cardSource.contains("text = viewedAt"),
        )
    }

    @Test
    fun `ordinary favorite list stays on the compact favorite card`() {
        val source = loadSource(COMMON_LIST_SCREEN_PATH)

        assertTrue(
            "compact card must be gated by the resolved variant",
            source.contains("cardVariant == CommonListVideoCardVariant.FAVORITE_PERSONAL"),
        )
        assertTrue(
            "favorite list call site must not opt into search result cards",
            source.contains("isFavoritePersonalList = favoriteViewModel != null"),
        )
    }

    @Test
    fun `favorite search results carry a displayable time into the history card`() {
        val source = loadSource(LIST_VIEW_MODEL_PATH)
        assertTrue(
            "favorite search must use the dedicated search mapping entry point",
            source.contains("data.medias.orEmpty().map { it.toSearchResultVideoItem() }"),
        )

        val modelSource = loadSource(FAVORITE_MODELS_PATH)
        assertTrue(
            "search mapping must normalize fav_time into view_at for the history time row",
            modelSource.contains("fun toSearchResultVideoItem(): VideoItem =") &&
                modelSource.contains("toVideoItem().copy(view_at = resolveDisplayTimeSeconds())"),
        )
        assertTrue(
            "ordinary favorite mapping must keep raw view_at",
            modelSource.contains("view_at = view_at,"),
        )
    }

    @Test
    fun `no dynamic tint wiring was added to the list screen`() {
        val source = loadSource(COMMON_LIST_SCREEN_PATH)

        assertTrue(
            "list screen must not reference the dynamic tint composition local",
            !source.contains("LocalHomeCardDynamicTintEnabled"),
        )
    }

    private fun loadSource(path: String): String {
        val candidates = listOf(File(path), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private companion object {
        const val COMMON_LIST_SCREEN_PATH =
            "app/src/main/java/com/android/purebilibili/feature/list/CommonListScreen.kt"
        const val HISTORY_PERSONAL_CARD_PATH =
            "app/src/main/java/com/android/purebilibili/feature/list/HistoryPersonalCard.kt"
        const val LIST_VIEW_MODEL_PATH =
            "app/src/main/java/com/android/purebilibili/feature/list/ListViewModel.kt"
        const val FAVORITE_MODELS_PATH =
            "core-data/src/main/java/com/android/purebilibili/data/model/response/FavoriteModels.kt"
    }
}
