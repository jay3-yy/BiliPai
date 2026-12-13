package com.android.purebilibili.navigation3

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.transition.NavBackButtonLabelSpec
import com.android.purebilibili.core.ui.transition.NavBackButtonRealTransform
import com.android.purebilibili.feature.message.resolveChatBackUnreadLabel
import com.android.purebilibili.feature.settings.ui.resolveSettingsSubpageBackLabel
import top.yukonga.miuix.kmp.nav.runtime.NavChange
import top.yukonga.miuix.kmp.nav.transition.NavGesture
import top.yukonga.miuix.kmp.nav.transition.NavRole
import top.yukonga.miuix.kmp.nav.transition.NavSettle
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavBackButtonMorphPolicyTest {
    @Test
    fun bothEndsLiquidGlassMorphUsesAtomicHandoffFullDensityShellAndDeepMidFlightBlur() {
        val midReturn = resolveNavBackButtonMorphFrame(
            open = 0.5f,
            returning = true,
            glass = true,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = true,
            hasDestinationBack = true,
            iconsMatch = true,
        )
        assertTrue(midReturn.showOverlay)
        assertTrue(midReturn.hideSourceReal)
        assertTrue(midReturn.hideDestinationReal)
        // 外壳实形接管（alpha=1），消除交接端点半透明双层闪烁。
        assertEquals(1f, midReturn.pillAlpha, 0.001f)
        assertTrue(midReturn.trailingStretchRatio > 0.30f)
        assertTrue(midReturn.heightBreathRatio < 0f)
        assertTrue(midReturn.iconScale in 0.88f..0.96f)
        assertTrue(midReturn.edgeAlpha > 0.25f)
        assertTrue(midReturn.topSheenAlpha > 0.14f)
        assertEquals(6.5f, midReturn.iconBlurRadiusDp, 0.001f)
        assertTrue(midReturn.sourceIconAlpha in 0.75f..0.90f)
        assertEquals(0f, midReturn.destinationIconAlpha, 0.001f)

        // 全程扫频校验原子互斥：叠层显示与真实按钮隐藏严格同帧切换，绝不出现重叠或空洞。
        for (step in 0..200) {
            val open = step / 200f
            val frame = resolveNavBackButtonMorphFrame(
                open = open,
                returning = true,
                glass = true,
                lowBlurBudget = false,
                reducedMotion = false,
                hasSourceBack = true,
                hasDestinationBack = true,
                iconsMatch = true,
            )
            assertEquals(frame.showOverlay, frame.hideSourceReal, "open=$open")
            assertEquals(frame.showOverlay, frame.hideDestinationReal, "open=$open")
            if (frame.showOverlay) {
                assertEquals(1f, frame.pillAlpha, 0.0001f, "open=$open")
            } else {
                assertEquals(0f, frame.pillAlpha, 0.0001f, "open=$open")
            }
        }

        // 低模糊预算降级后关闭高光与模糊，保留基础胶囊过渡。
        val degraded = resolveNavBackButtonMorphFrame(
            open = 0.5f,
            returning = true,
            glass = true,
            lowBlurBudget = true,
            reducedMotion = false,
            hasSourceBack = true,
            hasDestinationBack = true,
            iconsMatch = true,
        )
        assertTrue(degraded.showOverlay)
        assertEquals(1f, degraded.pillAlpha, 0.001f)
        assertEquals(0f, degraded.edgeAlpha)
        assertEquals(0f, degraded.topSheenAlpha)
        assertEquals(0f, degraded.iconBlurRadiusDp)

        // 落地端点交还真实按钮并关闭叠层。
        val landed = resolveNavBackButtonMorphFrame(
            open = 0.002f,
            returning = true,
            glass = true,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = true,
            hasDestinationBack = true,
            iconsMatch = true,
        )
        assertFalse(landed.showOverlay)
        assertFalse(landed.hideSourceReal)
        assertFalse(landed.hideDestinationReal)
    }

    @Test
    fun stadiumCapsuleGeometryAnchorsLeadingEdgeAndKeepsIconInLeadingSemicircle() {
        val start = Rect(48f, 120f, 168f, 240f) // 120 x 120
        val end = Rect(48f, 120f, 168f, 240f)
        val frame = resolveNavBackButtonMorphFrame(
            open = 0.5f,
            returning = true,
            glass = true,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = true,
            hasDestinationBack = true,
        )
        val ltr = resolveNavBackButtonCapsuleGeometry(start, end, open = 0.5f, frame = frame, rtl = false)
        // LTR 起始边（左缘）基本稳住，右缘显著向外伸展（85% 延展量分配至尾端）。
        val leftDelta = start.left - ltr.capsuleRect.left
        val rightDelta = ltr.capsuleRect.right - start.right
        assertTrue(rightDelta > leftDelta * 4f, "Trailing right edge should dominate stretch in LTR")
        assertTrue(ltr.capsuleRect.width > start.width * 1.3f)
        assertTrue(ltr.capsuleRect.height < start.height)
        // 图标稳居左半圆内，不随右尾拉偏。
        assertEquals(ltr.capsuleRect.left + start.width * 0.5f, ltr.iconCenter.x, 0.01f)

        // RTL 完整镜像：右缘稳住，左缘延展，图标居右半圆内。
        val rtl = resolveNavBackButtonCapsuleGeometry(start, end, open = 0.5f, frame = frame, rtl = true)
        assertEquals(rightDelta, start.left - rtl.capsuleRect.left, 0.01f)
        assertEquals(leftDelta, rtl.capsuleRect.right - start.right, 0.01f)
        assertEquals(rtl.capsuleRect.right - start.width * 0.5f, rtl.iconCenter.x, 0.01f)
    }

    @Test
    fun nativeNonGlassModeNeverDrawsGlassPillRimOrBlurAndCrossfadesDistinctIcons() {
        val mid = resolveNavBackButtonMorphFrame(
            open = 0.5f,
            returning = false,
            glass = false,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = true,
            hasDestinationBack = true,
            iconsMatch = false,
        )
        assertTrue(mid.showOverlay)
        assertEquals(0f, mid.pillAlpha)
        assertEquals(0f, mid.topSheenAlpha)
        assertEquals(0f, mid.edgeAlpha)
        assertEquals(0f, mid.iconBlurRadiusDp)
        assertEquals(0f, mid.trailingStretchRatio)
        assertEquals(0f, mid.heightBreathRatio)
        assertTrue(mid.sourceIconAlpha in 0.05f..0.95f)
        assertTrue(mid.destinationIconAlpha in 0.05f..0.95f)
    }

    @Test
    fun destinationOnlyBackButtonUsesDropletEmergenceOnOpenAndEarlyRetractionOnReturn() {
        val earlyOpen = resolveNavBackButtonMorphFrame(
            open = 0.25f,
            returning = false,
            glass = true,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = false,
            hasDestinationBack = true,
        )
        assertFalse(earlyOpen.showOverlay)
        assertEquals(0f, earlyOpen.destinationRealTransform.alpha, 0.001f)
        assertTrue(earlyOpen.destinationRealTransform.scaleX < 0.8f)

        val settledOpen = resolveNavBackButtonMorphFrame(
            open = 0.9f,
            returning = false,
            glass = true,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = false,
            hasDestinationBack = true,
        )
        assertEquals(1f, settledOpen.destinationRealTransform.alpha, 0.001f)
        assertEquals(1f, settledOpen.destinationRealTransform.scaleX, 0.001f)

        val lateReturn = resolveNavBackButtonMorphFrame(
            open = 0.2f,
            returning = true,
            glass = true,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = false,
            hasDestinationBack = true,
        )
        assertEquals(0f, lateReturn.destinationRealTransform.alpha, 0.001f)
    }

    @Test
    fun reducedMotionDisablesOverlayAndKeepsRealButtonsUnchanged() {
        val frame = resolveNavBackButtonMorphFrame(
            open = 0.5f,
            returning = true,
            glass = true,
            lowBlurBudget = false,
            reducedMotion = true,
            hasSourceBack = true,
            hasDestinationBack = true,
        )
        assertFalse(frame.showOverlay)
        assertFalse(frame.hideSourceReal)
        assertFalse(frame.hideDestinationReal)
        assertEquals(NavBackButtonRealTransform.Identity, frame.destinationRealTransform)
    }

    @Test
    fun registryPrioritizesExplicitAnchorAndRestoresAutoSlotOnRemoval() {
        val registry = NavBackButtonMorphRegistry(hostView = null)
        val owner = BiliPaiNavKey.Settings
        val autoToken = Any()
        val explicitToken = Any()
        val autoRect = Rect(12f, 80f, 132f, 200f)
        val explicitRect = Rect(16f, 84f, 112f, 180f)

        registry.updateAnchor(owner, autoToken, autoRect, explicit = false, isCloseIcon = false)
        assertEquals(autoRect, registry.resolveAnchor(owner)?.rectInHost)

        registry.updateAnchor(owner, explicitToken, explicitRect, explicit = true, isCloseIcon = true)
        val resolved = registry.resolveAnchor(owner)
        assertEquals(explicitRect, resolved?.rectInHost)
        assertEquals(true, resolved?.isCloseIcon)
        assertTrue(resolved?.token === explicitToken)

        registry.clearAnchor(owner, explicitToken)
        assertEquals(autoRect, registry.resolveAnchor(owner)?.rectInHost)
        registry.clearAnchor(owner, autoToken)
        assertEquals(null, registry.resolveAnchor(owner))
    }

    @Test
    fun circleAndArrowRecoverTogetherBeforeTheRealButtonTakesOver() {
        val circle = Rect(10f, 20f, 50f, 60f)
        for (returning in listOf(true, false)) {
            fun frame(remaining: Float) = resolveNavBackButtonMorphFrame(
                open = if (returning) remaining else 1f - remaining,
                returning = returning,
                glass = true,
                lowBlurBudget = false,
                reducedMotion = false,
                hasSourceBack = true,
                hasDestinationBack = true,
            )
            val compressed = frame(0.065f)
            val rebound = frame(0.02f)
            val restored = frame(0.006f)
            val open = if (returning) 0.065f else 0.935f
            val rect = resolveNavBackButtonCapsuleGeometry(circle, circle, open, compressed).capsuleRect
            assertTrue(rect.width < circle.width && rect.height < circle.height)
            assertTrue(compressed.iconScale < 0.92f)
            assertTrue(rebound.iconScale > 1f && rebound.iconScale > restored.iconScale)
            assertTrue(restored.showOverlay)
            assertEquals(1f, restored.iconScale, 0.001f)
            assertFalse(frame(0f).showOverlay)
        }
    }

    @Test
    fun trueWidthLabelCapsuleMorphDissolvesLabelAndKeepsLeadingIconAnchored() {
        val wideBadgePill = Rect(48f, 120f, 296f, 240f) // 248 x 120 (< 1219)
        val circleBack = Rect(48f, 120f, 168f, 240f) // 120 x 120 (<)

        val early = resolveNavBackButtonMorphFrame(
            open = 0.25f,
            returning = false,
            glass = true,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = true,
            hasDestinationBack = true,
            hasSourceLabel = true,
            hasDestinationLabel = false,
        )
        val mid = resolveNavBackButtonMorphFrame(
            open = 0.5f,
            returning = false,
            glass = true,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = true,
            hasDestinationBack = true,
            hasSourceLabel = true,
            hasDestinationLabel = false,
        )
        // 源端未读数在 0.08..0.46 融解淡出，中段达到 7.5dp 液态雾化并伴随水滴凝聚微缩。
        assertTrue(early.sourceLabelAlpha in 0.2f..0.85f)
        assertTrue(early.sourceLabelScale in 0.80f..0.97f)
        assertEquals(0f, mid.sourceLabelAlpha, 0.001f)
        assertEquals(0.78f, mid.sourceLabelScale, 0.001f)
        assertEquals(7.5f, mid.labelBlurRadiusDp, 0.001f)
        assertTrue(early.sourceLabelSlideFraction > 0.2f)
        // 带标签（20dp 图标）向无标签（24dp 图标）过渡时图标缩放平滑过渡，无端点突跳。
        val nearStart = resolveNavBackButtonMorphFrame(
            open = 0.01f,
            returning = false,
            glass = true,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = true,
            hasDestinationBack = true,
            hasSourceLabel = true,
            hasDestinationLabel = false,
        )
        val nearEnd = resolveNavBackButtonMorphFrame(
            open = 0.99f,
            returning = false,
            glass = true,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = true,
            hasDestinationBack = true,
            hasSourceLabel = true,
            hasDestinationLabel = false,
        )
        assertTrue(nearStart.iconScale < 0.86f)
        assertTrue(nearEnd.iconScale > 0.98f)

        // 真宽度形变期间不反向鼓胀超过起始宽胶囊，且 `<` 图标稳居左半圆。
        val geomMid = resolveNavBackButtonCapsuleGeometry(
            startRect = wideBadgePill,
            endRect = circleBack,
            open = 0.5f,
            frame = mid,
            rtl = false,
        )
        assertTrue(geomMid.capsuleRect.width < wideBadgePill.width)
        assertTrue(geomMid.capsuleRect.width > circleBack.width)
        assertEquals(geomMid.capsuleRect.left + circleBack.height * 0.5f, geomMid.iconCenter.x, 0.01f)
        assertTrue(geomMid.labelAnchor.x > geomMid.iconCenter.x)

        // 双端不同文字（如 < 动态 <-> < 设置）分段交接不重影；相同文字单层保持不重复绘制。
        val crossfadeLate = resolveNavBackButtonMorphFrame(
            open = 0.75f,
            returning = false,
            glass = false,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = true,
            hasDestinationBack = true,
            hasSourceLabel = true,
            hasDestinationLabel = true,
            labelsMatch = false,
        )
        assertEquals(0f, crossfadeLate.sourceLabelAlpha, 0.001f)
        assertTrue(crossfadeLate.destinationLabelAlpha > 0.5f)
        assertEquals(0f, crossfadeLate.labelBlurRadiusDp)

        val sameLabel = resolveNavBackButtonMorphFrame(
            open = 0.5f,
            returning = false,
            glass = true,
            lowBlurBudget = false,
            reducedMotion = false,
            hasSourceBack = true,
            hasDestinationBack = true,
            hasSourceLabel = true,
            hasDestinationLabel = true,
            labelsMatch = true,
        )
        assertTrue(sameLabel.sourceLabelAlpha > 0.7f)
        assertEquals(0f, sameLabel.destinationLabelAlpha)

        // 注册表在标签变化时递增 anchorVersion 以同步叠层文字。
        val registry = NavBackButtonMorphRegistry(hostView = null)
        val owner = BiliPaiNavKey.Settings
        val token = Any()
        registry.updateAnchor(owner, token, wideBadgePill, explicit = true, isCloseIcon = false, label = null)
        val v1 = registry.anchorVersion
        registry.updateAnchor(
            owner,
            token,
            wideBadgePill,
            explicit = true,
            isCloseIcon = false,
            label = NavBackButtonLabelSpec("1219", isNumericBadge = true),
        )
        assertTrue(registry.anchorVersion > v1)
        assertEquals("1219", registry.resolveAnchor(owner)?.label?.text)
    }

    @Test
    fun chatAndSettingsBackCapsulePoliciesRespectUnreadBoundsLocaleWidthAndSplitPane() {
        // 聊天页：区分未知(null)与真实 0；关闭态与极窄分屏隐藏；大数封顶 9999+。
        assertEquals(null, resolveChatBackUnreadLabel(unreadTotal = null, showCloseButton = false))
        assertEquals(null, resolveChatBackUnreadLabel(unreadTotal = 0, showCloseButton = false))
        assertEquals(null, resolveChatBackUnreadLabel(unreadTotal = 12, showCloseButton = true))
        assertEquals(null, resolveChatBackUnreadLabel(unreadTotal = 12, showCloseButton = false, screenWidthDp = 320))
        assertEquals(
            NavBackButtonLabelSpec("1219", isNumericBadge = true),
            resolveChatBackUnreadLabel(unreadTotal = 1219, showCloseButton = false, screenWidthDp = 390),
        )
        assertEquals(
            NavBackButtonLabelSpec("9999+", isNumericBadge = true),
            resolveChatBackUnreadLabel(unreadTotal = 15000, showCloseButton = false, screenWidthDp = 411),
        )

        // 设置页：根设置页（含底栏宿主 MainHost 内的设置 Tab）、与当前页同名、双栏平板、极窄分屏均隐藏；
        // 英文长标签在紧凑屏避免挤压居中标题，中文"设置"在二级子页正常展示。
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.Settings, false, 411, "设置"))
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.MainHost, false, 411, "设置", "设置"))
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.AppearanceSettings, false, 411, "设置", "设置"))
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.AppearanceSettings, true, 900, "设置"))
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.AppearanceSettings, false, 340, "设置"))
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.AppearanceSettings, false, 390, "Settings"))
        assertEquals(
            NavBackButtonLabelSpec("设置", isNumericBadge = false),
            resolveSettingsSubpageBackLabel(BiliPaiNavKey.AppearanceSettings, false, 360, "设置"),
        )
        assertEquals(
            NavBackButtonLabelSpec("Settings", isNumericBadge = false),
            resolveSettingsSubpageBackLabel(BiliPaiNavKey.AppearanceSettings, false, 430, "Settings"),
        )
    }

    @Test
    fun registrySessionStackPreservesUnderlyingActiveMorphDuringRapidDoubleBack() {
        val registry = NavBackButtonMorphRegistry(hostView = null)
        val dummyScope = object : NavTransitionScope {
            override val relativeDepth = -0.5f
            override val role = NavRole.Outgoing
            override val change = NavChange.Pop
            override val isRemoving = true
            override val gesture: NavGesture? = null
            override val settle: NavSettle? = null
            override val layoutSize = IntSize(1080, 2400)
            override val layoutDirection = LayoutDirection.Ltr
            override val density = Density(3f)
        }
        val first = ActiveNavBackMorphSession(
            sourceOwner = BiliPaiNavKey.Settings,
            destinationOwner = BiliPaiNavKey.AppearanceSettings,
            navScopeState = mutableStateOf(dummyScope),
            isReturning = { true },
            liquidGlassEnabled = { true },
            lowBlurBudgetForced = { false },
            motionTier = { MotionTier.Normal },
            reducedMotion = { false },
        )
        val second = ActiveNavBackMorphSession(
            sourceOwner = BiliPaiNavKey.AppearanceSettings,
            destinationOwner = BiliPaiNavKey.IconSettings,
            navScopeState = mutableStateOf(dummyScope),
            isReturning = { true },
            liquidGlassEnabled = { true },
            lowBlurBudgetForced = { false },
            motionTier = { MotionTier.Normal },
            reducedMotion = { false },
        )
        registry.attachSession(first)
        registry.attachSession(second)
        assertTrue(registry.activeSession === second)
        registry.detachSession(second)
        assertTrue(registry.activeSession === first)
        registry.detachSession(first)
        assertEquals(null, registry.activeSession)
    }

    @Test
    fun stackParentBackLabelCoversMultiLevelRoutesAndExcludesRootSpacePlayersAndLargeFont() {
        val labels: (BiliPaiNavKey) -> String? = { parent ->
            when (parent) {
                BiliPaiNavKey.Settings -> "设置"
                BiliPaiNavKey.AppearanceSettings -> "外观"
                BiliPaiNavKey.Inbox -> "消息"
                BiliPaiNavKey.Profile -> "我的"
                BiliPaiNavKey.History -> "历史"
                is BiliPaiNavKey.Space -> "空间"
                BiliPaiNavKey.LiveArea -> "分区"
                else -> null
            }
        }
        // 主宿主直达的一级页面保持纯图标；空间与播放页不叠加文字。
        assertEquals(
            null,
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.Settings,
                parentKey = BiliPaiNavKey.MainHost,
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                labelTextProvider = labels,
            ),
        )
        assertEquals(
            null,
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.Space(42L),
                parentKey = BiliPaiNavKey.Chat(42L, 1),
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                labelTextProvider = labels,
            ),
        )
        assertEquals(
            null,
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.VideoDetail("BV1"),
                parentKey = BiliPaiNavKey.History,
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                labelTextProvider = labels,
            ),
        )
        // 三级设置页自动显示直接父页“外观”；消息二级页有未读时优先显示数字徽标，无未读显示“消息”。
        assertEquals(
            NavBackButtonLabelSpec("外观", isNumericBadge = false),
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.IconSettings,
                parentKey = BiliPaiNavKey.AppearanceSettings,
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                labelTextProvider = labels,
            ),
        )
        assertEquals(
            NavBackButtonLabelSpec("12", isNumericBadge = true),
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.ReplyMe,
                parentKey = BiliPaiNavKey.Inbox,
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                unreadTotal = 12,
                labelTextProvider = labels,
            ),
        )
        assertEquals(
            NavBackButtonLabelSpec("消息", isNumericBadge = false),
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.ReplyMe,
                parentKey = BiliPaiNavKey.Inbox,
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                unreadTotal = 0,
                labelTextProvider = labels,
            ),
        )
        assertEquals(
            NavBackButtonLabelSpec("空间", isNumericBadge = false),
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.Following(42L),
                parentKey = BiliPaiNavKey.Space(42L),
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                labelTextProvider = labels,
            ),
        )
        // 超大字号或极窄分屏自动隐藏文字避免裁切。
        assertEquals(
            null,
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.Following(42L),
                parentKey = BiliPaiNavKey.Space(42L),
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                fontScale = 1.35f,
                labelTextProvider = labels,
            ),
        )
        assertEquals(
            null,
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.LiveAreaDetail(1, 2),
                parentKey = BiliPaiNavKey.LiveArea,
                settingsPersistentPanes = false,
                screenWidthDp = 320,
                labelTextProvider = labels,
            ),
        )
    }
}
