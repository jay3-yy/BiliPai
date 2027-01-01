package com.android.purebilibili.feature.list

import com.android.purebilibili.core.util.WindowHeightSizeClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FavoriteSplitLayoutPolicyTest {

    @Test
    fun `master detail split enables on expanded width with folders in normal browse`() {
        assertTrue(
            resolveUseFavoriteSplitMasterDetail(
                widthDp = 840,
                heightSizeClass = WindowHeightSizeClass.Medium,
                isTabletop = false,
                hasFolders = true,
                isSelectionMode = false,
                hasSearchQuery = false,
            )
        )
        assertTrue(
            resolveUseFavoriteSplitMasterDetail(
                widthDp = 1280,
                heightSizeClass = WindowHeightSizeClass.Expanded,
                isTabletop = false,
                hasFolders = true,
                isSelectionMode = false,
                hasSearchQuery = false,
            )
        )
    }

    @Test
    fun `master detail split stays stable during folder selection on wide screens`() {
        assertTrue(
            resolveUseFavoriteSplitMasterDetail(
                widthDp = 1024,
                isSelectionMode = true,
            )
        )
    }

    @Test
    fun `master detail split falls back to single pane on narrow compact tabletop empty or search`() {
        assertFalse(resolveUseFavoriteSplitMasterDetail(widthDp = 839))
        assertFalse(
            resolveUseFavoriteSplitMasterDetail(
                widthDp = 1024,
                heightSizeClass = WindowHeightSizeClass.Compact,
            )
        )
        assertFalse(
            resolveUseFavoriteSplitMasterDetail(
                widthDp = 1024,
                isTabletop = true,
            )
        )
        assertFalse(
            resolveUseFavoriteSplitMasterDetail(
                widthDp = 1024,
                hasFolders = false,
            )
        )
        assertFalse(
            resolveUseFavoriteSplitMasterDetail(
                widthDp = 1024,
                hasSearchQuery = true,
            )
        )
    }

    @Test
    fun `detail pane columns scale by right pane width up to ultra wide`() {
        assertEquals(1, resolveFavoriteSplitDetailColumns(detailPaneWidthDp = 360))
        assertEquals(2, resolveFavoriteSplitDetailColumns(detailPaneWidthDp = 540))
        assertEquals(3, resolveFavoriteSplitDetailColumns(detailPaneWidthDp = 820))
        assertEquals(4, resolveFavoriteSplitDetailColumns(detailPaneWidthDp = 1120))
    }
}
