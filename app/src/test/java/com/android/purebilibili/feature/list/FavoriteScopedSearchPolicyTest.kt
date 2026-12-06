package com.android.purebilibili.feature.list

import com.android.purebilibili.data.model.response.FavoriteSection
import com.android.purebilibili.data.model.response.FavoriteSearchScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteScopedSearchPolicyTest {

    @Test
    fun `video section with keyword runs both scoped and destination search`() {
        assertTrue(
            shouldRunFavoriteVideoSearch(
                favoriteViewModelAvailable = true,
                isSubscribedBrowse = false,
                favoriteSection = FavoriteSection.VIDEO,
                searchQuery = "统计",
            )
        )
        assertTrue(
            supportsFavoriteVideoSearch(
                favoriteViewModelAvailable = true,
                isSubscribedBrowse = false,
                favoriteSection = FavoriteSection.VIDEO,
            )
        )
    }

    @Test
    fun `missing view model disables favorite video search`() {
        assertFalse(
            shouldRunFavoriteVideoSearch(
                favoriteViewModelAvailable = false,
                isSubscribedBrowse = false,
                favoriteSection = FavoriteSection.VIDEO,
                searchQuery = "统计",
            )
        )
        assertFalse(
            supportsFavoriteVideoSearch(
                favoriteViewModelAvailable = false,
                isSubscribedBrowse = false,
                favoriteSection = FavoriteSection.VIDEO,
            )
        )
    }

    @Test
    fun `subscribed browse stays on its own folder list`() {
        assertFalse(
            shouldRunFavoriteVideoSearch(
                favoriteViewModelAvailable = true,
                isSubscribedBrowse = true,
                favoriteSection = FavoriteSection.VIDEO,
                searchQuery = "统计",
            )
        )
        assertFalse(
            supportsFavoriteVideoSearch(
                favoriteViewModelAvailable = true,
                isSubscribedBrowse = true,
                favoriteSection = FavoriteSection.VIDEO,
            )
        )
    }

    @Test
    fun `non video sections keep their existing category lists`() {
        listOf(
            FavoriteSection.BANGUMI,
            FavoriteSection.CINEMA,
            FavoriteSection.ARTICLE,
            FavoriteSection.NOTE,
            FavoriteSection.TOPIC,
            FavoriteSection.COURSE,
        ).forEach { section ->
            assertFalse(
                "section=$section should not run favorite video search",
                shouldRunFavoriteVideoSearch(
                    favoriteViewModelAvailable = true,
                    isSubscribedBrowse = false,
                    favoriteSection = section,
                    searchQuery = "统计",
                )
            )
            assertFalse(
                "section=$section should not support favorite video search",
                supportsFavoriteVideoSearch(
                    favoriteViewModelAvailable = true,
                    isSubscribedBrowse = false,
                    favoriteSection = section,
                )
            )
        }
    }

    @Test
    fun `blank and whitespace keywords fall back to folder list`() {
        listOf("", "   ", "\n\t").forEach { query ->
            assertFalse(
                "query='$query' should not run favorite video search",
                shouldRunFavoriteVideoSearch(
                    favoriteViewModelAvailable = true,
                    isSubscribedBrowse = false,
                    favoriteSection = FavoriteSection.VIDEO,
                    searchQuery = query,
                )
            )
        }
    }

    @Test
    fun `scoped search defaults to all video folders while destination keeps chosen scope`() {
        assertEquals(
            FavoriteSearchScope.ALL_VIDEO_FOLDERS,
            resolveFavoriteVideoSearchScope(
                isSearchDestination = false,
                selectedScope = FavoriteSearchScope.CURRENT_FOLDER,
            )
        )
        assertEquals(
            FavoriteSearchScope.CURRENT_FOLDER,
            resolveFavoriteVideoSearchScope(
                isSearchDestination = true,
                selectedScope = FavoriteSearchScope.CURRENT_FOLDER,
            )
        )
        assertEquals(
            FavoriteSearchScope.ALL_VIDEO_FOLDERS,
            resolveFavoriteVideoSearchScope(
                isSearchDestination = true,
                selectedScope = FavoriteSearchScope.ALL_VIDEO_FOLDERS,
            )
        )
        // type=1 is the all-video-folders search API used for the scoped entry.
        assertEquals(
            1,
            resolveFavoriteSearchApiType(
                resolveFavoriteVideoSearchScope(
                    isSearchDestination = false,
                    selectedScope = FavoriteSearchScope.CURRENT_FOLDER,
                )
            )
        )
    }
}
