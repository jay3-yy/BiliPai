package com.android.purebilibili.feature.home

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomePopularSubCategorySegmentedControlStructureTest {

    @Test
    fun `popular subcategory row delegates to bottom bar liquid segmented control`() {
        val pageSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/HomeCategoryPage.kt"
        )
        val screenSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/HomeScreen.kt"
        )

        assertTrue(pageSource.contains("BottomBarLiquidSegmentedControl("))
        assertTrue(pageSource.contains("internal fun PopularSubCategorySegmentedControl("))
        assertTrue(pageSource.contains("dragSelectionEnabled = labels.size > 1"))
        assertTrue(pageSource.contains("liquidGlassEffectsEnabled = true"))
        assertTrue(pageSource.contains("tapPressRefractionEnabled = true"))
        assertTrue(pageSource.contains("preferInlineContentStyle = true"))
        assertTrue(pageSource.contains("height = AppSpacingTokens.TripleExtraLarge"))
        assertTrue(pageSource.contains("roundMatchedLiquidIndicatorHeightDp("))
        assertTrue(screenSource.contains("PopularSubCategorySegmentedControl("))
        assertTrue(screenSource.contains("indicatorPositionProvider = popularIndicatorPositionProvider"))
        assertFalse(pageSource.contains("PopularSubCategory.entries.forEach { subCategory ->\n                            FilterChip("))
    }

    @Test
    fun `popular subcategory pager hosts shared bar outside pager pages`() {
        val screenSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/HomeScreen.kt"
        )
        val viewModelSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/HomeViewModel.kt"
        )
        val switchSource = viewModelSource
            .substringAfter("fun switchPopularSubCategory")
            .substringBefore("//  [新增] 添加到稍后再看")

        assertTrue(screenSource.contains("val popularPager = rememberPagerState("))
        assertTrue(screenSource.contains("pageSpacing = AppSpacingTokens.Medium"))
        assertTrue(screenSource.contains(".getPopularCategoryState(subCategory)"))
        assertTrue(viewModelSource.contains("popularCategoryStates = PopularSubCategory.entries.associateWith"))
        assertTrue(viewModelSource.contains("private fun updatePopularCategoryState("))
        assertTrue(viewModelSource.contains("fun getPopularCategoryState(subCategory: PopularSubCategory)"))
        assertFalse(switchSource.contains("videos = emptyList()"))
    }

    private fun loadSource(path: String): String {
        val normalizedPath = path.removePrefix("app/")
        val sourceFile = listOf(
            File(path),
            File(normalizedPath)
        ).firstOrNull { it.exists() }
        require(sourceFile != null) { "Cannot locate $path from ${File(".").absolutePath}" }
        return sourceFile.readText()
    }
}
