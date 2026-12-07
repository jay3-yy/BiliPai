package com.android.purebilibili.core.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppImePanelHandoffTest {
    @Test
    fun handoffHoldKeepsSlotHeightUntilKeyboardCatchesUp() {
        val state = AppImePanelHandoffState()
        state.lastKeyboardHeightDp = 290

        val panelHeight = state.resolvePanelHeightDp(
            fallbackHeightDp = 260,
            availableHeightDp = 420,
        )
        assertEquals(290, panelHeight)

        // 从表情面板切回键盘瞬间，IME 尚未升起前由 handoffHoldHeightDp 托住槽位高度。
        state.beginHandoffToKeyboard(panelHeight)
        assertTrue(state.isHandoffHolding)
        assertTrue(state.isImeAnimating)
        assertEquals(
            290,
            state.resolveSlotHeightDp(showPanel = false, panelHeightDp = panelHeight),
        )

        // IME 已升至高于原高度后释放交接保持。
        state.currentKeyboardHeightDp = 300
        state.clearHandoff()
        assertFalse(state.isHandoffHolding)
        assertEquals(
            300,
            state.resolveSlotHeightDp(showPanel = false, panelHeightDp = panelHeight),
        )
    }

    @Test
    fun hostThatAlreadyAvoidsImeOnlyReservesTheRemainingPanelHeight() {
        val state = AppImePanelHandoffState()
        val panelHeight = 240
        state.currentKeyboardHeightDp = 280
        assertEquals(0, state.resolveSlotHeightDp(false, panelHeight, imeSpaceReservedByHost = true))

        state.currentKeyboardHeightDp = 80
        assertEquals(160, state.resolveSlotHeightDp(true, panelHeight, imeSpaceReservedByHost = true))

        state.beginHandoffToKeyboard(panelHeight)
        assertEquals(160, state.resolveSlotHeightDp(false, panelHeight, imeSpaceReservedByHost = true))
        state.currentKeyboardHeightDp = panelHeight
        assertEquals(0, state.resolveSlotHeightDp(false, panelHeight, imeSpaceReservedByHost = true))
    }

    @Test
    fun panelHeightRespectsAvailableHeightCeiling() {
        val state = AppImePanelHandoffState()
        state.lastKeyboardHeightDp = 340

        assertEquals(
            240,
            state.resolvePanelHeightDp(fallbackHeightDp = 260, availableHeightDp = 240),
        )
    }

    @Test
    fun interactiveImeScroll_requiresApi30AndRespectsPanelOrReduceMotionGate() {
        assertTrue(shouldEnableInteractiveImeScroll(enabled = true, sdkInt = 30, reduceMotion = false))
        assertFalse(shouldEnableInteractiveImeScroll(enabled = true, sdkInt = 29, reduceMotion = false))
        assertFalse(shouldEnableInteractiveImeScroll(enabled = true, sdkInt = 35, reduceMotion = true))
        assertFalse(shouldEnableInteractiveImeScroll(enabled = false, sdkInt = 35, reduceMotion = false))
    }
}
