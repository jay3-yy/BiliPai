package com.android.purebilibili.navigation3

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.store.CardTransitionCurve
import com.android.purebilibili.core.store.CardTransitionMotionConfig
import com.android.purebilibili.core.ui.transition.CardMotionTiming
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChatSpaceMotionTest {
    private val avatar = Rect(56f, 40f, 88f, 72f)
    private val host = IntSize(360, 800)

    @Test
    fun closedShellMatchesTheSourceCapsule() {
        val source = chatSpaceShell(avatar, host, rtl = false, open = 0f)

        assertEquals(48.96f, source.left, absoluteTolerance = 0.01f)
        assertEquals(304f, source.right, absoluteTolerance = 0.01f)
        assertEquals(32.96f, source.top, absoluteTolerance = 0.01f)
        assertEquals(79.04f, source.bottom, absoluteTolerance = 0.01f)
    }

    @Test
    fun horizontalOpeningLeadsVerticalExpansion() {
        val quarter = chatSpaceShell(avatar, host, rtl = false, open = 0.25f)
        val source = chatSpaceShell(avatar, host, rtl = false, open = 0f)
        val full = chatSpaceShell(avatar, host, rtl = false, open = 1f)
        val horizontalProgress = (quarter.width - source.width) / (full.width - source.width)
        val verticalProgress = (quarter.height - source.height) / (full.height - source.height)

        assertTrue(horizontalProgress > verticalProgress * 4f)
    }

    @Test
    fun fullyOpenShellMatchesTheHost() {
        assertEquals(
            Rect(0f, 0f, host.width.toFloat(), host.height.toFloat()),
            chatSpaceShell(avatar, host, rtl = false, open = 1f),
        )
    }

    @Test
    fun rtlShellMirrorsTheSameHorizontalBounds() {
        val rtlAvatar = Rect(host.width - avatar.right, avatar.top, host.width - avatar.left, avatar.bottom)
        val ltr = chatSpaceShell(avatar, host, rtl = false, open = 0.4f)
        val rtl = chatSpaceShell(rtlAvatar, host, rtl = true, open = 0.4f)

        assertEquals(host.width - ltr.left, rtl.right, absoluteTolerance = 0.01f)
        assertEquals(host.width - ltr.right, rtl.left, absoluteTolerance = 0.01f)
    }

    @Test
    fun pageContentWaitsUntilTheShellHasMeaningfulSpace() {
        assertEquals(0f, chatSpacePhase(0.42f, 0.92f, 0.4f))
        assertTrue(chatSpacePhase(0.42f, 0.92f, 0.5f) < 0.1f)
        assertTrue(chatSpacePhase(0.42f, 0.92f, 0.9f) > 0.99f)
    }

    @Test
    fun defaultStandardConfigKeepsTailoredChatSpaceMotion() {
        val timing = CardMotionTiming(CardTransitionMotionConfig(), enterMs = 420)
        val enter = chatSpaceMotion(closing = false, cardTiming = timing)
        val close = chatSpaceMotion(closing = true, cardTiming = timing)

        val enterTween = enter.programmatic as NavSettleSpec.Tween
        val closeTween = close.programmatic as NavSettleSpec.Tween
        assertEquals(ChatSpaceOpenMillis, enterTween.durationMillis)
        assertEquals(ChatSpaceCloseMillis, closeTween.durationMillis)
    }

    @Test
    fun customCurveTimingOverridesChatSpaceMotion() {
        val customConfig = CardTransitionMotionConfig(
            curve = CardTransitionCurve.CUSTOM_BEZIER,
            durationMillis = 520,
            returnDurationRatio = 0.75f,
            bezierX1 = 0.12f,
            bezierY1 = 0.85f,
            bezierX2 = 0.25f,
            bezierY2 = 1f,
        )
        val timing = CardMotionTiming(customConfig, enterMs = 520)
        val enter = chatSpaceMotion(closing = false, cardTiming = timing)
        val close = chatSpaceMotion(closing = true, cardTiming = timing)

        val enterTween = enter.programmatic as NavSettleSpec.Tween
        val closeTween = close.programmatic as NavSettleSpec.Tween
        assertEquals(timing.enterMs, enterTween.durationMillis)
        assertEquals(timing.enter, enterTween.easing)
        assertEquals(timing.returnMs, closeTween.durationMillis)
        assertEquals(timing.exit, closeTween.easing)
    }

    @Test
    fun cornerRadiusStartsAsFullCapsuleAndSettlesCleanly() {
        val startShell = chatSpaceShell(avatar, host, rtl = false, open = 0f)
        assertEquals(startShell.height * 0.5f, chatSpaceCornerRadius(avatar, open = 0f), absoluteTolerance = 0.01f)
        assertEquals(0f, chatSpaceCornerRadius(avatar, open = 1f), absoluteTolerance = 0.01f)
        assertEquals(24f, chatSpaceCornerRadius(avatar, open = 1f, targetCornerRadiusPx = 24f), absoluteTolerance = 0.01f)
    }

    @Test
    fun glassSurfaceAndEdgeSettleWithoutPop() {
        assertEquals(0f, chatSpaceSurfaceAlpha(glass = true, open = 0f, realtimeBackdropActive = true), absoluteTolerance = 0.001f)
        assertEquals(0.70f, chatSpaceSurfaceAlpha(glass = true, open = 0.4f, realtimeBackdropActive = true), absoluteTolerance = 0.01f)
        assertEquals(1f, chatSpaceSurfaceAlpha(glass = true, open = 1f, realtimeBackdropActive = true), absoluteTolerance = 0.001f)
        assertTrue(chatSpaceEdgeAlpha(glass = true, open = 0.3f) > 0.2f)
        assertEquals(0f, chatSpaceEdgeAlpha(glass = true, open = 1f), absoluteTolerance = 0.001f)
        assertEquals(0f, chatSpaceEdgeAlpha(glass = false, open = 0.5f), absoluteTolerance = 0.001f)
    }

    @Test
    fun backButtonMorphStretchesLiquidPillOnReturnAndSettlesAtEndpoints() {
        val midReturn = chatSpaceBackMorph(open = 0.5f, returning = true, glass = true)
        val midOpen = chatSpaceBackMorph(open = 0.5f, returning = false, glass = true)
        val closed = chatSpaceBackMorph(open = 0f, returning = true, glass = true)
        val opened = chatSpaceBackMorph(open = 1f, returning = true, glass = true)

        assertTrue(midReturn.scaleX > midOpen.scaleX)
        assertTrue(midReturn.scaleX >= 1.25f)
        assertTrue(midReturn.scaleY < 0.95f)
        assertTrue(midReturn.edgeAlpha > 0.2f)
        assertEquals(0f, closed.pillAlpha, absoluteTolerance = 0.001f)
        assertEquals(0f, opened.pillAlpha, absoluteTolerance = 0.001f)
        assertEquals(1f, closed.scaleX, absoluteTolerance = 0.001f)
        assertEquals(1f, opened.scaleX, absoluteTolerance = 0.001f)
    }

    @Test
    fun backButtonMorphStaysNativeWithoutGlassChrome() {
        val mid = chatSpaceBackMorph(open = 0.5f, returning = true, glass = false)

        assertEquals(0f, mid.pillAlpha, absoluteTolerance = 0.001f)
        assertEquals(0f, mid.edgeAlpha, absoluteTolerance = 0.001f)
        assertEquals(mid.scaleX, mid.scaleY, absoluteTolerance = 0.001f)
    }
}
