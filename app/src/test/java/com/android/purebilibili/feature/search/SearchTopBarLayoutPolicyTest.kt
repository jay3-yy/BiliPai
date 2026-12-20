package com.android.purebilibili.feature.search

import com.android.purebilibili.core.ui.AppTopTabPresentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchTopBarLayoutPolicyTest {

    @Test
    fun topBarLayout_removesInlineHotToggleAndKeepsPlaceholderSingleLine() {
        val spec = resolveSearchTopBarLayoutSpec()

        assertFalse(spec.showInlineHotToggle)
        assertEquals(1, spec.placeholderMaxLines)
    }

    @Test
    fun topBarRow_reservesTouchHeightAndVerticalPadding() {
        val paddingDp = 8
        val compactRowHeight = resolveSearchTopBarRowMinHeightDp(inputHeightDp = 36, verticalPaddingDp = paddingDp)
        val tallRowHeight = resolveSearchTopBarRowMinHeightDp(inputHeightDp = 72, verticalPaddingDp = paddingDp)

        assertTrue(compactRowHeight >= 48 + paddingDp)
        assertTrue(tallRowHeight >= 72 + paddingDp)
    }

    @Test
    fun stackedGlassResultsKeepConsistentVerticalPadding() {
        val resultPadding = resolveSearchTopBarVerticalPaddingDp(liquidGlassEnabled = true, showResults = true)
        val landingPadding = resolveSearchTopBarVerticalPaddingDp(liquidGlassEnabled = true, showResults = false)
        val nativePadding = resolveSearchTopBarVerticalPaddingDp(liquidGlassEnabled = false, showResults = true)

        assertEquals(52, resolveSearchTopBarRowMinHeightDp(inputHeightDp = 40, verticalPaddingDp = resultPadding))
        assertEquals(60, resolveSearchTopBarRowMinHeightDp(inputHeightDp = 56, verticalPaddingDp = resultPadding))
        assertEquals(52, resolveSearchTopBarRowMinHeightDp(inputHeightDp = 40, verticalPaddingDp = landingPadding))
        assertEquals(landingPadding, resultPadding)
        assertEquals(landingPadding, nativePadding)
    }

    @Test
    fun inputHeight_doesNotGrowWhenTypographyFits() {
        val minimumHeightDp = 48
        assertEquals(minimumHeightDp, resolveSearchInputHeightDp(minimumHeightDp, lineHeightDp = 20f, fontSizeDp = 16f))
    }

    @Test
    fun inputHeight_accommodatesLargeLinesAndOversizedGlyphs() {
        assertTrue(resolveSearchInputHeightDp(48, lineHeightDp = 60f, fontSizeDp = 48f) > 60)
        assertTrue(resolveSearchInputHeightDp(48, lineHeightDp = 20f, fontSizeDp = 64f) > 64)
    }

    @Test
    fun material3SearchInput_omitsLeadingIconToPreservePlaceholderWidth() {
        assertTrue(
            shouldOmitSearchInputLeadingIcon(
                tabPresentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
            )
        )
        assertFalse(
            shouldOmitSearchInputLeadingIcon(
                tabPresentation = AppTopTabPresentation.TONAL_CAPSULE,
            )
        )
        assertFalse(
            shouldOmitSearchInputLeadingIcon(
                tabPresentation = AppTopTabPresentation.MOVING_CAPSULE,
            )
        )
    }

    @Test
    fun clearButtonEndPadding_centersIconInCapsuleEndCap() {
        // MD3 / Glass: 40dp capsule, 32dp clear button -> 4dp end padding (center at 20dp).
        assertEquals(4f, resolveSearchInputClearEndPaddingDp(inputHeightDp = 40, clearButtonSizeDp = 32f))
        // Miuix: 45dp capsule, 40dp clear button -> 2.5dp end padding (center at 22.5dp).
        assertEquals(2.5f, resolveSearchInputClearEndPaddingDp(inputHeightDp = 45, clearButtonSizeDp = 40f))
        // Clamped when button is close to or larger than capsule height.
        assertEquals(2f, resolveSearchInputClearEndPaddingDp(inputHeightDp = 40, clearButtonSizeDp = 40f))
    }

    @Test
    fun textEndGap_reservesBreathingRoomOnlyWhenClearButtonVisible() {
        assertEquals(0f, resolveSearchInputTextEndGapDp(hasText = false))
        assertTrue(resolveSearchInputTextEndGapDp(hasText = true) > 0f)
    }

    @Test
    fun ellipsisOverlay_onlyActivatesForUnfocusedPlainText() {
        assertTrue(
            shouldShowSearchInputEllipsisOverlay(
                hasText = true,
                isFocused = false,
                hasSelection = false,
                hasComposition = false,
            )
        )
        assertFalse(
            shouldShowSearchInputEllipsisOverlay(
                hasText = false,
                isFocused = false,
                hasSelection = false,
                hasComposition = false,
            )
        )
        assertFalse(
            shouldShowSearchInputEllipsisOverlay(
                hasText = true,
                isFocused = true,
                hasSelection = false,
                hasComposition = false,
            )
        )
        assertFalse(
            shouldShowSearchInputEllipsisOverlay(
                hasText = true,
                isFocused = false,
                hasSelection = true,
                hasComposition = false,
            )
        )
        assertFalse(
            shouldShowSearchInputEllipsisOverlay(
                hasText = true,
                isFocused = false,
                hasSelection = false,
                hasComposition = true,
            )
        )
    }
}
