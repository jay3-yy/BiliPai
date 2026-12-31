package com.android.purebilibili.feature.list

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PersonalListSelectorStructureTest {

    @Test
    fun favoriteFolderList_showsFoldersAsCardsInsteadOfChipSelector() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/list/CommonListScreen.kt")
        val listSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/list/FavoriteFolderCardList.kt",
        )

        // PiliPlus 结构：收藏夹以卡片列表呈现，chip 选择器退役
        assertFalse(source.contains("FavoriteFolderSelector("))
        assertTrue(source.contains("FavoriteFolderCardList("))
        assertTrue(listSource.contains("fun FavoriteFolderCardList("))
        assertTrue(listSource.contains("nonGridVideoCardCoverAspectRatio()"))
        assertTrue(listSource.contains("aspectRatio(coverAspectRatio)"))
        assertTrue(listSource.contains("w13_items_dot_prefix"))
    }

    @Test
    fun favoritePrimarySelectors_areTapFirstAndAlwaysReachable() {
        val source = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/list/CommonListScreen.kt",
        )
        val categorySelector = source
            .substringAfter("if (favoriteViewModel != null) {")
            .substringBefore("if (favoriteViewModel != null && isSearchDestination")

        assertTrue(categorySelector.contains("AppLiquidAwareTabRow("))
        assertFalse(categorySelector.contains("AppNativeTabRow("))
        assertTrue(categorySelector.contains("FavoriteSection.entries.map"))
        assertFalse(categorySelector.contains("LazyRow("))
        assertFalse(source.contains("systemGestureExclusion"))
    }

    @Test
    fun personalListOverflowMenus_useMiuixWindowActionMenu() {
        val source = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/list/CommonListScreen.kt",
        )

        assertTrue(source.contains("AppWindowActionMenu("))
        assertTrue(source.contains("R.string.pm_lst_new_folder_title"))
        assertTrue(source.contains("R.string.pm_lst_clear_history"))
        assertTrue(source.contains("R.string.pm_lst_copy_to_folder else R.string.pm_lst_move_to_folder"))
        assertFalse(source.contains("showFavoriteManagementMenu"))
        assertFalse(source.contains("showHistoryManagementMenu"))
        assertFalse(source.contains("showFavoriteBatchMenu"))
    }

    @Test
    fun favoriteFolderNavigation_routesToFolderDetailPage() {
        val source = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/list/CommonListScreen.kt",
        )

        // 收藏夹卡片点击进入独立收藏夹详情页（SeasonSeriesDetail type=favorite）
        assertTrue(source.contains("onFavoriteFolderClick?.invoke("))
        assertTrue(source.contains("resolveFavoriteFolderMediaId(folder)"))
        assertFalse(source.contains("FavoriteFolderSummary("))
        assertFalse(source.contains("selectedValue = favoriteBrowseSection"))
    }

    @Test
    fun secondaryPersonalFilters_doNotRequireHorizontalDrag() {
        val categorySource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/list/FavoriteCategoryScreen.kt",
        )
        val watchLaterSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/watchlater/WatchLaterScreen.kt",
        )
        val profileSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/profile/ProfileScreen.kt",
        )

        assertTrue(categorySource.contains("AppThemeAdaptiveTabRow("))
        assertFalse(categorySource.contains("AppFilterChip("))
        assertTrue(watchLaterSource.contains("AppThemeAdaptiveTabRow("))
        assertFalse(watchLaterSource.contains("AppFilterChip("))
        val profileTabs = profileSource
            .substringAfter("private fun ProfileSpaceTabs(")
            .substringBefore("private fun ProfileSpaceTabBody(")
        assertTrue(profileTabs.contains("AppThemeAdaptiveTabRow("))
        assertFalse(profileTabs.contains("BottomBarLiquidSegmentedControl("))
    }

    private fun loadSource(path: String): String {
        val normalizedPath = path.removePrefix("app/")
        val sourceFile = listOf(
            File(path),
            File(normalizedPath),
            File("app/$normalizedPath"),
        ).firstOrNull { it.exists() }
        require(sourceFile != null) { "Cannot locate $path from ${File(".").absolutePath}" }
        return sourceFile.readText()
    }
}
