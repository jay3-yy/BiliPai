package com.android.purebilibili.feature.settings

import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.HomeDurationStyle
import com.android.purebilibili.core.store.HomeFeedCardStyle
import com.android.purebilibili.core.store.HomeFeedCardWidthPreset
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.SingleColumnCardStyle
import com.android.purebilibili.core.util.WindowHeightSizeClass
import com.android.purebilibili.core.util.WindowSizeClass
import com.android.purebilibili.core.util.WindowWidthSizeClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class HomeLayoutPreviewPolicyTest {
    private val phone = WindowSizeClass(WindowWidthSizeClass.Compact, WindowHeightSizeClass.Medium, 390.dp, 844.dp)
    private val portrait = PreviewWindow.Portrait.resolve(phone)
    private val landscape = PreviewWindow.Landscape.resolve(phone)

    @Test
    fun storedColumnsRespectWindowBoundsWithoutChangingPreferences() {
        val settings = HomeSettings(gridColumnCountCompact = 4, gridColumnCountWidePortrait = 7, gridColumnCount = 3)
        val narrow = phone.copy(widthDp = 320.dp)
        val layouts = listOf(narrow, phone, portrait, landscape).map { resolveHomePreviewLayout(settings, it, false) }
        assertEquals(listOf(2, 4, 6, 3), layouts.map { it.columns })
        assertEquals(listOf(4, 4, 7, 3), layouts.map { it.fixedColumns })
        assertTrue(layouts[2].statsOnCover)
        assertEquals(PreviewWindow.Current, PreviewWindow.Compact.forEditing(narrow))
        assertEquals(PreviewWindow.Portrait, PreviewWindow.Portrait.forEditing(landscape))
    }

    @Test
    fun oneColumnGridAndStoryModeUseDifferentCards() {
        val settings = HomeSettings(
            gridColumnCountCompact = 1, singleColumnCardStyle = SingleColumnCardStyle.HORIZONTAL,
            homeDurationStyle = HomeDurationStyle.OUTSIDE_COVER,
        )
        val row = resolveHomePreviewLayout(settings, phone, false)
        assertTrue(row.horizontal)
        assertEquals(HomeDurationStyle.OVERLAY_TEXT_ONLY, row.duration)
        val story = settings.copy(displayMode = 1)
        assertFalse(resolveHomePreviewLayout(story, phone, false).horizontal)
        assertEquals(2, resolveHomePreviewLayout(story, landscape, false).columns)
        assertFalse(resolveHomePreviewLayout(settings.copy(singleColumnCardStyle = SingleColumnCardStyle.LARGE_COVER), phone, true).horizontal)
    }

    @Test
    fun automaticWidthAndRatioAreIndependent() {
        val settings = HomeSettings(
            gridColumnCustomizationEnabled = false, gridColumnCountWidePortrait = 1,
            homeFeedCardWidthPreset = HomeFeedCardWidthPreset.WIDE,
            homeFeedCardStyle = HomeFeedCardStyle.OFFICIAL,
        )
        val preview = resolveHomePreviewLayout(settings, portrait, true)
        assertEquals(3, preview.columns)
        assertEquals(4f / 3f, preview.card.coverAspectRatio)
        assertEquals(8, preview.card.itemSpacingDp)
        assertEquals(5, resolveHomePreviewLayout(settings.copy(homeFeedCardWidthPreset = HomeFeedCardWidthPreset.COMPACT), portrait, false).columns)
    }

    @Test
    fun carouselFitsLandscapeWithoutChangingGridOrRequiringAutoplay() {
        val settings = HomeSettings(homeHeroCarouselEnabled = false, gridColumnCount = 5)
        val grid = resolveHomePreviewLayout(settings, landscape, false)
        assertNull(grid.hero)
        val enabled = settings.copy(homeHeroCarouselEnabled = true, homeHeroCarouselAutoplayEnabled = false)
        val combined = resolveHomePreviewLayout(enabled, landscape, false)
        val hero = assertNotNull(combined.hero)
        assertEquals(248f, hero.heightDp)
        assertEquals(grid.columns, combined.columns)
        assertEquals(combined, resolveHomePreviewLayout(enabled.copy(homeHeroCarouselAutoplayEnabled = true), landscape, false))
        val compact = assertNotNull(resolveHomePreviewLayout(enabled, phone, false).hero)
        assertEquals(16f / 9f, compact.aspectRatio)
    }
}
