package com.android.purebilibili.feature.video.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.theme.calculateContrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BottomInputBarPolicyTest {

    @Test
    fun floatingLiquidGate_followsTheEffectiveCommentGlassSetting() {
        assertTrue(shouldUseFloatingLiquidBottomInputBar(androidNativeLiquidGlassEnabled = true))
        assertFalse(shouldUseFloatingLiquidBottomInputBar(androidNativeLiquidGlassEnabled = false))
    }

    @Test
    fun contentBottomPadding_reservesSpaceForTheActiveCommentEntry() {
        assertEquals(
            112.dp,
            resolveBottomInputBarContentBottomPadding(
                showBar = true,
                floatingLiquidGlass = true,
                showActionButtonsFallback = true
            )
        )
        assertEquals(
            108.dp,
            resolveBottomInputBarContentBottomPadding(
                showBar = true,
                floatingLiquidGlass = false,
                showActionButtonsFallback = true,
                replyButtonBottomInset = 24.dp,
            )
        )
        assertEquals(
            84.dp,
            resolveBottomInputBarContentBottomPadding(
                showBar = false,
                floatingLiquidGlass = true,
                showActionButtonsFallback = true
            )
        )
        assertEquals(
            12.dp,
            resolveBottomInputBarContentBottomPadding(
                showBar = false,
                floatingLiquidGlass = false,
                showActionButtonsFallback = false
            )
        )
    }

    @Test
    fun commentDockFinishesTheMergeBeforeTravelAndSplitsAfterReturning() {
        assertEquals(0f, resolveCommentDockMergeProgress(horizontal = 0f, vertical = 0f))
        assertEquals(0f, resolveCommentDockExitProgress(vertical = 0.4f))
        assertTrue(resolveCommentDockMergeProgress(horizontal = 0.4f, vertical = 0.4f) < 1f)

        // The vertical spring can lead on re-entry or after a mid-flight reversal.
        assertTrue(resolveCommentDockExitProgress(vertical = 0.75f) > 0f)
        assertEquals(1f, resolveCommentDockMergeProgress(horizontal = 0.2f, vertical = 0.75f))
    }

    @Test
    fun bottomInputBarPlaceholderTextKeepsReadableContrastInLightTheme() {
        val inputContainerColor = Color(0xFFE6E0E9)
        val textColor = resolveBottomInputBarPlaceholderTextColor(
            inputContainerColor = inputContainerColor,
            onSurfaceColor = Color(0xFF1D1B20),
            onSurfaceVariantColor = Color(0xFF49454F)
        )

        assertTrue(
            calculateContrastRatio(textColor, inputContainerColor) >=
                BOTTOM_INPUT_BAR_PLACEHOLDER_MIN_CONTRAST
        )
    }

    @Test
    fun bottomInputBarPlaceholderTextKeepsReadableContrastInDarkTheme() {
        val inputContainerColor = Color(0xFF36343B)
        val textColor = resolveBottomInputBarPlaceholderTextColor(
            inputContainerColor = inputContainerColor,
            onSurfaceColor = Color(0xFFE6E1E5),
            onSurfaceVariantColor = Color(0xFFCAC4D0)
        )

        assertTrue(
            calculateContrastRatio(textColor, inputContainerColor) >=
                BOTTOM_INPUT_BAR_PLACEHOLDER_MIN_CONTRAST
        )
    }
}
