package com.android.purebilibili.navigation3

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.store.CardTransitionCurve
import com.android.purebilibili.core.store.CardTransitionMotionConfig
import com.android.purebilibili.core.ui.transition.CardMotionTiming
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
    fun pageAppearsDuringExpansionAndIsOpaqueBeforeIdentityHandoff() {
        assertEquals(0f, chatSpaceContentAlpha(0f))
        assertTrue(chatSpaceContentAlpha(0.4f) > 0.3f)
        assertTrue(chatSpaceContentAlpha(0.5f) > 0.5f)
        assertEquals(1f, chatSpaceContentAlpha(0.8f))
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
        val gesture = close.commit as NavSettleSpec.Tween
        assertTrue(closeTween.easing.transform(0.1f) > gesture.easing.transform(0.1f))
        assertTrue(gesture.matchReleaseVelocity)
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
    fun returningCapsuleRevealsChatWhileKeepingFallbackLegible() {
        val near = chatSpaceSurfaceAlpha(true, 0.12f, true)
        assertTrue(near < chatSpaceSurfaceAlpha(true, 0.4f, true))
        assertTrue(near < chatSpaceSurfaceAlpha(true, 0.12f, false))
        assertEquals(1f, chatSpaceSurfaceAlpha(false, 0.12f, false))
        assertTrue(chatSpaceBlurFraction(0.12f) < chatSpaceBlurFraction(0.4f))
        assertEquals(0f, chatSpaceBlurFraction(1f))
    }

    @Test
    fun glassSurfaceSettlesWithoutPop() {
        assertEquals(0f, chatSpaceSurfaceAlpha(glass = true, open = 0f, realtimeBackdropActive = true), absoluteTolerance = 0.001f)
        assertEquals(0.70f, chatSpaceSurfaceAlpha(glass = true, open = 0.4f, realtimeBackdropActive = true), absoluteTolerance = 0.01f)
        assertEquals(1f, chatSpaceSurfaceAlpha(glass = true, open = 1f, realtimeBackdropActive = true), absoluteTolerance = 0.001f)
    }

    @Test
    fun chatBackPillRoundsDuringFlightAndSettlesSmoothlyWithoutEndSquish() {
        val pill = Rect(21f, 86f, 126f, 145f)
        val circle = Rect(21f, 85f, 82f, 146f)
        fun shape(open: Float, returning: Boolean): Rect {
            val frame = chatSpaceBackMorph(open, returning, glass = true, lowBlurBudget = false,
                iconsMatch = true, hasLabel = true)
            return resolveNavBackButtonCapsuleGeometry(pill, circle, open, frame).capsuleRect
        }
        // 展开中段（Chat -> Space）：水滴正向膨高且宽度平滑收敛，收圆末段单调平滑落稳不低于圆径。
        val expanding = shape(0.45f, returning = false)
        assertTrue(expanding.height in 69f..75f)
        assertTrue(expanding.width in 74f..98f)
        for (open in listOf(0.86f, 0.94f, 0.98f, 0.992f)) {
            val rect = shape(open, returning = false)
            assertTrue(rect.width + 0.001f >= rect.height, "open=$open width=${rect.width} < height=${rect.height}")
            assertTrue(rect.width >= circle.width - 0.5f && rect.height >= circle.height - 0.5f)
        }
        // 返回中段（Space -> Chat）：高度先行膨起并先落稳，宽度相位滞后越过静止宽后丝滑回正。
        val returningHeightPeak = shape(0.50f, returning = true)
        val returningWidthPeak = shape(0.28f, returning = true)
        assertTrue(returningWidthPeak.width > pill.width)
        assertTrue(returningWidthPeak.height < returningHeightPeak.height)
        val tailGlide = shape(0.05f, returning = true)
        assertEquals(pill.height, tailGlide.height, 0.35f)
        assertTrue(tailGlide.width > pill.width && tailGlide.width < returningWidthPeak.width)
        assertEquals(pill, shape(0f, true))
        assertEquals(circle, shape(1f, false))
        for (step in 1..99) {
            val rect = shape(step / 100f, true)
            assertTrue(rect.width + 0.001f >= rect.height)
            assertEquals(pill.center.y, rect.center.y, 0.001f)
        }
    }

    @Test
    fun chatBackPillRespectsNativeStyleAndBlurBudget() {
        val native = chatSpaceBackMorph(0.5f, true, glass = false, lowBlurBudget = false,
            iconsMatch = true, hasLabel = true)
        assertEquals(0f, native.pillAlpha)
        assertEquals(0f, native.edgeAlpha)
        assertEquals(0f, native.heightBreathRatio)
        val reduced = chatSpaceBackMorph(0.3f, true, glass = true, lowBlurBudget = true,
            iconsMatch = true, hasLabel = true)
        assertTrue(reduced.heightBreathRatio > 0f)
        assertEquals(0f, reduced.iconBlurRadiusDp)
        assertEquals(0f, reduced.labelBlurRadiusDp)
    }

    @Test
    fun partialShellKeepsItsLayersBetweenGestureAndSettle() {
        fun active(depth: Float) = isChatSpaceTransitionActive(
            relativeDepth = depth,
            isRunning = false,
            isRemoving = false,
            gestureActive = false,
        )
        assertTrue(active(-0.58f))
        assertFalse(active(0f))
        assertFalse(active(-1f))
    }

    @Test
    fun coveredSpaceDoesNotReactivateChatTransitionWhenDeeperPagePushes() {
        assertTrue(
            isChatSpaceTransitionActive(
                relativeDepth = -0.4f,
                isRunning = true,
                isRemoving = false,
                gestureActive = false,
                isCovered = false,
            )
        )
        assertFalse(
            isChatSpaceTransitionActive(
                relativeDepth = 0.3f,
                isRunning = true,
                isRemoving = false,
                gestureActive = false,
                isCovered = true,
            )
        )
        assertFalse(
            isChatSpaceTransitionActive(
                relativeDepth = 0f,
                isRunning = true,
                isRemoving = false,
                gestureActive = false,
                isCovered = true,
            )
        )
        assertTrue(
            isChatSpaceTransitionActive(
                relativeDepth = -0.2f,
                isRunning = true,
                isRemoving = true,
                gestureActive = false,
                isCovered = false,
            )
        )
    }

    @Test
    fun identityFlightStaysVerticallyInsideShellThroughoutTransition() {
        val endAvatar = Rect(4f, 200f, 84f, 280f)
        val startTitle = Rect(avatar.right + 16f, avatar.center.y - 12f, avatar.right + 120f, avatar.center.y + 12f)
        val endTitle = Rect(4f, 290f, 180f, 318f)

        val samples = listOf(0.02f, 0.05f, 0.08f, 0.12f, 0.20f, 0.35f, 0.60f, 0.85f, 1f)
        for (open in samples) {
            val shell = chatSpaceShell(avatar, host, rtl = false, open = open)
            val avatarFrame = chatSpaceIdentityFrame(avatar, endAvatar, shell, open, avatar = true)
            val titleFrame = chatSpaceIdentityFrame(startTitle, endTitle, shell, open, avatar = false)

            assertTrue(
                avatarFrame.top >= shell.top - 0.01f && avatarFrame.bottom <= shell.bottom + 0.01f,
                "avatar protruded outside shell at open=$open: avatar=$avatarFrame shell=$shell",
            )
            assertTrue(
                titleFrame.top >= shell.top - 0.01f && titleFrame.bottom <= shell.bottom + 0.01f,
                "title protruded outside shell at open=$open: title=$titleFrame shell=$shell",
            )
        }
    }

    @Test
    fun compactTitleClearsAvatarBeforeMovingUnderIt() {
        val movingAvatar = Rect(60f, 100f, 120f, 160f)
        val crossing = Rect(84f, 116f, 164f, 142f)
        assertTrue(chatSpaceTitleLeft(crossing, 80f, movingAvatar, rtl = false) >= movingAvatar.right)
        assertTrue(chatSpaceTitleLeft(crossing, 80f, movingAvatar, rtl = true) + 80f <= movingAvatar.left)
        val below = Rect(60f, 170f, 140f, 196f)
        assertEquals(below.left, chatSpaceTitleLeft(below, 80f, movingAvatar, rtl = false))
    }

    @Test
    fun identityIsStationaryDuringHandoffInBothDirections() {
        val title = Rect(100f, 44f, 212f, 68f)
        val destinationAvatar = Rect(20f, 160f, 100f, 240f)
        val destinationTitle = Rect(20f, 270f, 132f, 298f)
        for (progress in listOf(0.80f, 0.88f, 0.96f, 0.88f, 0.80f)) {
            val shell = chatSpaceShell(avatar, host, rtl = false, open = progress)
            assertEquals(destinationAvatar, chatSpaceIdentityFrame(avatar, destinationAvatar, shell, progress, true))
            assertEquals(destinationTitle, chatSpaceIdentityFrame(title, destinationTitle, shell, progress, false))
        }
    }

    @Test
    fun returningWithoutMeasuredSpaceIdentityDoesNotUsePhantomFallback() {
        val fallback = Rect(4f, 200f, 84f, 280f)
        val measured = Rect(12f, 210f, 92f, 290f)
        val offscreen = Rect(12f, -120f, 92f, -40f)

        assertEquals(
            fallback,
            resolveChatSpaceIdentityTarget(null, host, fallback, returning = false),
        )
        assertEquals(
            null,
            resolveChatSpaceIdentityTarget(null, host, fallback, returning = true),
        )
        assertEquals(
            null,
            resolveChatSpaceIdentityTarget(offscreen, host, fallback, returning = true),
        )
        assertEquals(
            measured,
            resolveChatSpaceIdentityTarget(measured, host, fallback, returning = true),
        )
    }

    @Test
    fun dualPaneAndWideUnreadBadgeKeepNonInvertedStartShell() {
        val dualPaneHost = IntSize(1200, 800)
        val dualPaneAvatar = Rect(620f, 40f, 652f, 72f)
        val ltrShell = chatSpaceShell(dualPaneAvatar, dualPaneHost, rtl = false, open = 0f)
        assertTrue(ltrShell.right > ltrShell.left)
        assertTrue(ltrShell.right >= dualPaneAvatar.right)
        assertTrue(ltrShell.right <= dualPaneHost.width.toFloat())

        val rtlAvatar = Rect(
            dualPaneHost.width - dualPaneAvatar.right,
            dualPaneAvatar.top,
            dualPaneHost.width - dualPaneAvatar.left,
            dualPaneAvatar.bottom,
        )
        val rtlShell = chatSpaceShell(rtlAvatar, dualPaneHost, rtl = true, open = 0f)
        assertEquals(dualPaneHost.width - ltrShell.left, rtlShell.right, absoluteTolerance = 0.01f)
        assertEquals(dualPaneHost.width - ltrShell.right, rtlShell.left, absoluteTolerance = 0.01f)
    }

    @Test
    fun fallbackIdentityTargetsHonorOuterPaddingAndRtl() {
        val ltr = resolveChatSpaceFallbackIdentityTargets(
            hostSize = host,
            statusBarTopPx = 24f,
            heroHeightPx = 140f,
            avatarOverlapPx = 20f,
            avatarSizePx = 80f,
            startInsetPx = 20f,
            titleGapCompactTopPx = 10f,
            titleGapExpandedStartPx = 16f,
            titleGapExpandedTopPx = 20f,
            maxTitleWidthPx = 180f,
            titleHeightPx = 28f,
            compactHeader = true,
            rtl = false,
        )
        assertEquals(20f, ltr.avatar.left, absoluteTolerance = 0.01f)
        assertEquals(144f, ltr.avatar.top, absoluteTolerance = 0.01f)
        assertEquals(20f, ltr.title.left, absoluteTolerance = 0.01f)
        assertEquals(234f, ltr.title.top, absoluteTolerance = 0.01f)

        val rtl = resolveChatSpaceFallbackIdentityTargets(
            hostSize = host,
            statusBarTopPx = 24f,
            heroHeightPx = 140f,
            avatarOverlapPx = 20f,
            avatarSizePx = 80f,
            startInsetPx = 20f,
            titleGapCompactTopPx = 10f,
            titleGapExpandedStartPx = 16f,
            titleGapExpandedTopPx = 20f,
            maxTitleWidthPx = 180f,
            titleHeightPx = 28f,
            compactHeader = true,
            rtl = true,
        )
        assertEquals(host.width - 20f, rtl.avatar.right, absoluteTolerance = 0.01f)
        assertEquals(host.width - 20f, rtl.title.right, absoluteTolerance = 0.01f)
    }

    @Test
    fun backTargetFallbackProducesLeadingCircleBeforeMeasurement() {
        val wideBackCapsule = Rect(16f, 36f, 96f, 76f)
        val ltrFallback = resolveChatSpaceBackTargetRect(wideBackCapsule, measuredTarget = null, rtl = false)
        assertEquals(Rect(16f, 36f, 56f, 76f), ltrFallback)

        val rtlFallback = resolveChatSpaceBackTargetRect(wideBackCapsule, measuredTarget = null, rtl = true)
        assertEquals(Rect(56f, 36f, 96f, 76f), rtlFallback)

        val measured = Rect(18f, 38f, 58f, 78f)
        assertEquals(measured, resolveChatSpaceBackTargetRect(wideBackCapsule, measuredTarget = measured, rtl = false))
    }

    @Test
    fun replacingPlaceholderAtSamePositionKeepsTheRealAnchor() {
        val anchor = ChatSpaceIdentityAnchor()
        val loading = Any()
        val loaded = Any()
        anchor.place(loading, avatar)
        anchor.place(loaded, avatar)
        anchor.remove(loading)
        assertEquals(avatar, anchor.bounds)
        anchor.remove(loaded)
        assertEquals(null, anchor.bounds)
    }

    @Test
    fun identityNeverExposesBackgroundThroughBothLayers() {
        for (step in 80..96) {
            val p = step / 100f
            val top = chatSpaceFlightIdentityAlpha(p)
            val bottom = chatSpaceDestinationIdentityAlpha(p)
            assertEquals(1f, top + (1f - top) * bottom, 0.001f)
        }
        assertEquals(0f, chatSpaceFlightIdentityAlpha(1f))
        assertEquals(0f, chatSpaceDestinationIdentityAlpha(0f))
    }

    @Test
    fun identityHandoffAvoidsMidFlightGhosting() {
        assertEquals(0f, chatSpaceIdentityHandoffProgress(0.50f), absoluteTolerance = 0.001f)
        assertEquals(0f, chatSpaceIdentityHandoffProgress(0.80f), absoluteTolerance = 0.001f)
        val midHandoff = chatSpaceIdentityHandoffProgress(0.88f)
        assertTrue(midHandoff > 0.4f && midHandoff < 0.6f)
        assertEquals(1f, chatSpaceIdentityHandoffProgress(0.96f), absoluteTolerance = 0.001f)
    }

    @Test
    fun scrimFractionUsesCoveredRelativeDepthRangeInsteadOfConstantFullDim() {
        val sources = com.android.purebilibili.feature.settings.SettingsSharedContainerSources(allowPartial = true).apply {
            hostSize = androidx.compose.ui.unit.IntSize(1080, 2400)
        }
        val origin = com.android.purebilibili.feature.settings.SettingsSharedContainerOrigin(
            owner = BiliPaiNavKey.Chat(talkerId = 42L, sessionType = 1),
            color = androidx.compose.ui.graphics.Color.Black,
        ).apply {
            capturedRectInHost = Rect(40f, 80f, 160f, 200f)
            capturedHostSize = sources.hostSize
        }
        val peer = ChatSpaceSource(
            mid = 42L,
            account = com.android.purebilibili.core.store.TokenManager.accountIdentity.value,
            name = "UP",
            face = "",
            glass = false,
            backdrop = null,
            contentSource = null,
            combinedBackdrop = null,
        )
        val transition = ChatSpaceTransition(
            peer = peer,
            origin = origin,
            sources = sources,
        ) { false }

        fun coveredScope(depth: Float) = object : top.yukonga.miuix.kmp.nav.transition.NavTransitionScope {
            override val relativeDepth = depth
            override val role = top.yukonga.miuix.kmp.nav.transition.NavRole.Covered
            override val change = top.yukonga.miuix.kmp.nav.runtime.NavChange.Push
            override val isRemoving = false
            override val gesture = null
            override val settle = null
            override val layoutSize = sources.hostSize
            override val layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr
            override val density = androidx.compose.ui.unit.Density(3f)
        }

        assertEquals(0f, transition.scrimFraction(coveredScope(0f)), absoluteTolerance = 0.0001f)
        val mid = transition.scrimFraction(coveredScope(0.5f))
        assertTrue(mid > 0f && mid < 0.18f)
        assertEquals(0.18f, transition.scrimFraction(coveredScope(1f)), absoluteTolerance = 0.0001f)
    }

    @Test
    fun identityVisibilityRejectsTargetsOccludedByTopBarAndUnscalesInnerSpringOffset() {
        val hostSize = androidx.compose.ui.unit.IntSize(1080, 2400)
        val occludedByTopBar = Rect(60f, 120f, 300f, 360f)
        assertFalse(isChatSpaceIdentityTargetVisible(occludedByTopBar, hostSize, minVisibleTopPx = 180f))
        assertTrue(isChatSpaceIdentityTargetVisible(Rect(60f, 200f, 300f, 440f), hostSize, minVisibleTopPx = 180f))

        // 模拟 spring innerScale = 1.06f 绕宿主中心缩放后的坐标，反算应精确还原静止矩形。
        val resting = Rect(60f, 520f, 300f, 760f)
        val scale = 1.06f
        val centerX = hostSize.width * 0.5f
        val centerY = hostSize.height * 0.5f
        val scaledLeft = centerX + (resting.left - centerX) * scale
        val scaledTop = centerY + (resting.top - centerY) * scale
        val recovered = unscalePointInHost(
            point = androidx.compose.ui.geometry.Offset(scaledLeft, scaledTop),
            sizeWidth = resting.width,
            sizeHeight = resting.height,
            hostSize = hostSize,
            innerScale = scale,
        )
        assertEquals(resting.left, recovered.left, absoluteTolerance = 0.05f)
        assertEquals(resting.top, recovered.top, absoluteTolerance = 0.05f)
        assertEquals(resting.right, recovered.right, absoluteTolerance = 0.05f)
        assertEquals(resting.bottom, recovered.bottom, absoluteTolerance = 0.05f)
    }
}
