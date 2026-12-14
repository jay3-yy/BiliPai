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
        // 外壳实形接管（alpha=1），中段正向水滴膨起 + 横向拉伸相位差 + 深度液态模糊。
        assertEquals(1f, midReturn.pillAlpha, 0.001f)
        assertTrue(midReturn.trailingStretchRatio > 0.30f)
        assertTrue(midReturn.heightBreathRatio > 0.16f)
        assertEquals(1f, midReturn.landingScale, 0.0001f)
        assertTrue(midReturn.iconScale in 1.0f..1.06f)
        assertTrue(midReturn.edgeAlpha > 0.26f)
        assertTrue(midReturn.topSheenAlpha > 0.16f)
        assertTrue(midReturn.iconBlurRadiusDp > 5.0f)
        assertTrue(midReturn.sourceIconAlpha in 0.63f..0.82f)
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
        // 对齐录屏相移水滴膨起：高度先膨起，宽明显大于高，左缘随高度轻幅外扩，图标稳居起始半圆内。
        val leftDelta = start.left - ltr.capsuleRect.left
        val rightDelta = ltr.capsuleRect.right - start.right
        assertTrue(leftDelta > 0f, "Droplet bloom expands leading edge symmetrically")
        assertTrue(rightDelta > leftDelta * 1.5f, "Trailing edge carries liquid horizontal stretch")
        assertTrue(ltr.capsuleRect.width > ltr.capsuleRect.height * 1.10f)
        assertTrue(ltr.capsuleRect.height > start.height * 1.15f)
        assertEquals(ltr.capsuleRect.left + ltr.capsuleRect.height * 0.5f, ltr.iconCenter.x, 0.01f)

        // RTL 完整镜像：右缘轻幅外扩，左缘延展，图标居右半圆内。
        val rtl = resolveNavBackButtonCapsuleGeometry(start, end, open = 0.5f, frame = frame, rtl = true)
        assertEquals(rightDelta, start.left - rtl.capsuleRect.left, 0.01f)
        assertEquals(leftDelta, rtl.capsuleRect.right - start.right, 0.01f)
        assertEquals(rtl.capsuleRect.right - rtl.capsuleRect.height * 0.5f, rtl.iconCenter.x, 0.01f)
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
    fun glassHighlightsSettleBeforeTheRealButtonTakesOverInBothDirections() {
        for (returning in listOf(false, true)) {
            for (progress in listOf(0.01f, 0.03f, 0.97f, 0.99f)) {
                val frame = resolveNavBackButtonMorphFrame(
                    open = progress, returning = returning, glass = true, lowBlurBudget = false,
                    reducedMotion = false, hasSourceBack = true, hasDestinationBack = true,
                )
                assertTrue(frame.showOverlay)
                assertEquals(1f, frame.pillAlpha)
                assertEquals(0f, frame.topSheenAlpha)
                assertEquals(0f, frame.edgeAlpha)
            }
        }
    }

    @Test
    fun movingAnAnchorKeepsItsLiveGeometryAndMatchingIconReplacementTransfersOwnership() {
        val registry = NavBackButtonMorphRegistry(hostView = null)
        val owner = BiliPaiNavKey.Settings
        val auto = Any()
        val explicit = Any()
        val original = Rect(10f, 20f, 50f, 60f)
        val moved = Rect(30f, 40f, 70f, 80f)
        registry.updateAnchor(owner, auto, original, explicit = false, isCloseIcon = false)
        val active = registry.resolveAnchor(owner)!!
        val version = registry.anchorVersion
        registry.updateAnchor(owner, auto, moved, explicit = false, isCloseIcon = false)
        assertEquals(moved, active.rectInHost)
        assertEquals(version, registry.anchorVersion)
        registry.updateAnchor(owner, explicit, original, explicit = true, isCloseIcon = false)
        assertTrue(registry.anchorVersion > version)
        assertTrue(registry.resolveAnchor(owner)?.token === explicit)
        registry.clearAnchor(owner, explicit)
        assertEquals(moved, registry.resolveAnchor(owner)?.rectInHost)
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
    fun circleAndArrowSettleHeightFirstThenGlideTrailingTailToCircleLikeRecording() {
        val circle = Rect(10f, 20f, 50f, 60f)
        for (returning in listOf(true, false)) {
            fun shape(remaining: Float): Rect {
                val open = if (returning) remaining else 1f - remaining
                val frame = resolveNavBackButtonMorphFrame(
                    open = open,
                    returning = returning,
                    glass = true,
                    lowBlurBudget = false,
                    reducedMotion = false,
                    hasSourceBack = true,
                    hasDestinationBack = true,
                )
                return resolveNavBackButtonCapsuleGeometry(circle, circle, open, frame).capsuleRect
            }
            val heightPeak = shape(0.54f) // progress = 0.46 -> 高度先行达峰
            val widthPeak = shape(0.35f) // progress = 0.65 -> 宽度相位滞后达峰且宽明显大于高
            val tailGlide = shape(0.05f) // progress = 0.95 -> 高度已收稳回正圆，右尾仍在丝滑回正
            val nearRest = shape(0.006f)

            assertTrue(heightPeak.height > circle.height * 1.15f)
            assertTrue(widthPeak.width > widthPeak.height * 1.15f)
            assertTrue(widthPeak.height < heightPeak.height, "Height relaxes ahead of trailing width peak")
            // 对齐录屏：末段高度已回归静止高度，横向右尾继续平滑收拢，全程不出现竖椭圆或小于原圆压扁。
            assertEquals(circle.height, tailGlide.height, 0.25f)
            assertTrue(tailGlide.width > circle.width * 1.03f && tailGlide.width < widthPeak.width)
            assertTrue(nearRest.width >= circle.width && nearRest.width < tailGlide.width)
            assertEquals(circle.height, nearRest.height, 0.05f)
            for (step in 1..99) {
                val rect = shape(step / 100f)
                assertTrue(rect.width + 0.001f >= rect.height, "Never form vertical egg at step=$step")
                assertTrue(rect.width >= circle.width - 0.01f && rect.height >= circle.height - 0.01f)
            }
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
        // 源端未读数在 0.08..0.54 融解淡出，中段达到高液态雾化并伴随水滴凝聚微缩。
        assertTrue(early.sourceLabelAlpha in 0.35f..0.90f)
        assertTrue(early.sourceLabelScale in 0.88f..0.99f)
        assertTrue(mid.sourceLabelAlpha < 0.08f)
        assertTrue(mid.labelBlurRadiusDp > 5.0f)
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
        assertEquals(geomMid.capsuleRect.left + geomMid.capsuleRect.height * 0.5f, geomMid.iconCenter.x, 0.01f)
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

        // 设置页及所有子页统一保持圆形返回按钮，不再叠加文字胶囊。
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.Settings, false, 411, "设置"))
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.MainHost, false, 411, "设置", "设置"))
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.AppearanceSettings, false, 411, "设置", "设置"))
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.AppearanceSettings, true, 900, "设置"))
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.AppearanceSettings, false, 340, "设置"))
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.AppearanceSettings, false, 390, "Settings"))
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.AppearanceSettings, false, 360, "设置"))
        assertEquals(null, resolveSettingsSubpageBackLabel(BiliPaiNavKey.AppearanceSettings, false, 430, "Settings"))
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
        val childDepth = mutableStateOf(-0.5f)
        val child = object : NavTransitionScope by dummyScope {
            override val relativeDepth: Float get() = childDepth.value
        }
        val second = ActiveNavBackMorphSession(
            sourceOwner = BiliPaiNavKey.AppearanceSettings,
            destinationOwner = BiliPaiNavKey.IconSettings,
            navScopeState = mutableStateOf(child),
            isReturning = { true },
            liquidGlassEnabled = { true },
            lowBlurBudgetForced = { false },
            motionTier = { MotionTier.Normal },
            reducedMotion = { false },
        )
        registry.attachSession(first)
        registry.attachSession(second)
        assertTrue(registry.activeSession === second)
        // 子页尚未销毁时，跨层和反向拖动都应按可见深度交还按钮。
        childDepth.value = -1.02f
        assertTrue(registry.activeSession === first)
        childDepth.value = -0.82f
        assertTrue(registry.activeSession === second)
        childDepth.value = 0.2f
        assertTrue(registry.activeSession === first)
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
        // 常规二级/三级页面（消息、设置子页、回复我的、关注等）统一保持圆形返回按钮，不叠加“我的/设置/消息/空间”文字。
        assertEquals(
            null,
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.Inbox,
                parentKey = BiliPaiNavKey.Profile,
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                labelTextProvider = labels,
            ),
        )
        assertEquals(
            null,
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.IconSettings,
                parentKey = BiliPaiNavKey.AppearanceSettings,
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                labelTextProvider = labels,
            ),
        )
        assertEquals(
            null,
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
            null,
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.Following(42L),
                parentKey = BiliPaiNavKey.Space(42L),
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                labelTextProvider = labels,
            ),
        )
        // 仅消息中心进入私信且存在未读总数时展示紧凑数字未读徽标（对齐录屏 < 1219），无未读时仍保持圆形。
        assertEquals(
            NavBackButtonLabelSpec("12", isNumericBadge = true),
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.Chat(42L, 1),
                parentKey = BiliPaiNavKey.Inbox,
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                unreadTotal = 12,
                labelTextProvider = labels,
            ),
        )
        assertEquals(
            null,
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.Chat(42L, 1),
                parentKey = BiliPaiNavKey.Inbox,
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                unreadTotal = 0,
                labelTextProvider = labels,
            ),
        )
        // 超大字号或极窄分屏下连同未读数字一并收起为圆形图标。
        assertEquals(
            null,
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.Chat(42L, 1),
                parentKey = BiliPaiNavKey.Inbox,
                settingsPersistentPanes = false,
                screenWidthDp = 411,
                fontScale = 1.35f,
                unreadTotal = 12,
                labelTextProvider = labels,
            ),
        )
        assertEquals(
            null,
            resolveNavBackButtonParentLabel(
                currentKey = BiliPaiNavKey.Chat(42L, 1),
                parentKey = BiliPaiNavKey.Inbox,
                settingsPersistentPanes = false,
                screenWidthDp = 320,
                unreadTotal = 12,
                labelTextProvider = labels,
            ),
        )
    }

    @Test
    fun clearingExplicitAnchorIncrementsVersionEvenWhenAutoSlotAnchorRemains() {
        val registry = NavBackButtonMorphRegistry(hostView = null)
        val owner = BiliPaiNavKey.Settings
        val autoToken = Any()
        val explicitToken = Any()
        registry.updateAnchor(
            owner = owner,
            token = autoToken,
            rectInHost = Rect(16f, 20f, 56f, 60f),
            explicit = false,
            isCloseIcon = false,
            label = null,
        )
        registry.updateAnchor(
            owner = owner,
            token = explicitToken,
            rectInHost = Rect(16f, 20f, 100f, 60f),
            explicit = true,
            isCloseIcon = false,
            label = NavBackButtonLabelSpec("设置"),
        )
        val versionBeforeClear = registry.anchorVersion
        registry.clearAnchor(owner, explicitToken)
        assertTrue(registry.anchorVersion > versionBeforeClear)
        assertEquals(null, registry.resolveAnchor(owner)?.label)
    }
}
