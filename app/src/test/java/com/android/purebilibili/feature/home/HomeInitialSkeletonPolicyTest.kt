package com.android.purebilibili.feature.home

import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeInitialSkeletonPolicyTest {

    @Test
    fun unactivatedColdStartCategoryStillShowsInitialSkeleton() {
        val coldStartState = CategoryContent()

        assertTrue(shouldShowHomeInitialSkeleton(HomeCategory.RECOMMEND, coldStartState))
        assertTrue(shouldShowHomeInitialSkeleton(HomeCategory.FOLLOW, coldStartState))
    }

    @Test
    fun activeLoadingEmptyCategoryShowsInitialSkeleton() {
        val loadingState = CategoryContent(isLoading = true)

        assertTrue(shouldShowHomeInitialSkeleton(HomeCategory.RECOMMEND, loadingState))
    }

    @Test
    fun loadedOrErroredOrExcludedCategoriesHideInitialSkeleton() {
        val loadedState = CategoryContent(
            videos = persistentListOf(VideoItem(bvid = "BV1")),
            isLoading = false,
        )
        val errorState = CategoryContent(
            isLoading = false,
            error = "网络错误",
        )

        assertFalse(shouldShowHomeInitialSkeleton(HomeCategory.RECOMMEND, loadedState))
        assertFalse(shouldShowHomeInitialSkeleton(HomeCategory.RECOMMEND, errorState))
        assertFalse(shouldShowHomeInitialSkeleton(HomeCategory.POPULAR, CategoryContent(isLoading = true)))
        assertFalse(shouldShowHomeInitialSkeleton(HomeCategory.LIVE, CategoryContent(isLoading = true)))
    }
}
