package com.android.purebilibili.navigation3

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.android.purebilibili.core.ui.transition.VideoCardMorphSprings
import com.android.purebilibili.feature.settings.SettingsSharedContainerOrigin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import top.yukonga.miuix.kmp.nav.runtime.NavChange
import top.yukonga.miuix.kmp.nav.transition.NavGesture
import top.yukonga.miuix.kmp.nav.transition.NavRole
import top.yukonga.miuix.kmp.nav.transition.NavSettle
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope

class SharedContainerReturnReceiverTest {
    private class Scope : NavTransitionScope {
        override var relativeDepth = 0.5f
        override var change: NavChange = NavChange.Pop
        override var isRemoving = false
        override val role: NavRole get() = when {
            relativeDepth > 0f -> NavRole.Covered
            relativeDepth == 0f -> NavRole.Top
            isRemoving -> NavRole.Outgoing
            else -> NavRole.Incoming
        }
        override var gesture: NavGesture? = null
        override var settle: NavSettle? = null
        override val layoutSize = IntSize(1080, 2400)
        override val layoutDirection = LayoutDirection.Ltr
        override val density = Density(3f)
    }

    private class Settlement(override val phase: NavSettlePhase) : NavSettle {
        override val elapsedMillis = 320f
        override val releaseVelocity = 0f
    }

    @Test
    fun repeatedCancelAndLandingNeverExposeTwoCardsOrReopenTheOutgoingPage() {
        val scope = Scope().apply { relativeDepth = 0f }
        val card = Rect(16f, 1580f, 520f, 2220f)
        val origin = SettingsSharedContainerOrigin(BiliPaiNavKey.MainHost, Color.Black).apply {
            available = true
            capturedRectInHost = card
            resolveSourceRectInHost = { card }
        }
        val bounds = SettingsSharedContainerBounds(
            origin, 1f, null, null, mutableFloatStateOf(1f),
            mutableStateOf<NavTransitionScope>(scope), null,
            scaleDestinationToWidth = true, deterministicGeometry = true,
        ).apply { hasOpened = true }
        fun frame() = bounds.resolveDeterministicFrame(
            scope, 1080f, 2400f, isVideoMediaCard = true, freeDragEnabled = true,
        )
        fun drag() {
            scope.gesture = NavGesture(0.5f, NavSwipeEdge.None, 1300f, 950f, 600f, 540f, freeDrag = true)
            scope.relativeDepth = -0.22f
            assertTrue(frame().freeDragActive)
            assertTrue(isDeterministicSharedSourceCardHidden(bounds))
        }
        repeat(3) {
            drag()
            val before = frame().geometry
            origin.available = false
            assertEquals(before, frame().geometry)
            assertFalse(frame().alphas.useSourceSnapshot)
            origin.available = true
            scope.settle = Settlement(NavSettlePhase.Cancel)
            scope.relativeDepth = -0.08f
            assertEquals(1f, frame().alphas.contentAlpha)
            assertTrue(isDeterministicSharedSourceCardHidden(bounds))
            scope.relativeDepth = 0f
            scope.settle = null
            scope.gesture = null
            assertFalse(frame().morphing)
        }
        drag()
        scope.isRemoving = true
        scope.settle = Settlement(NavSettlePhase.Commit)
        scope.relativeDepth = -0.75f
        assertTrue(frame().freeDragActive)
        // 导航先清理结算状态，卸载条目时才释放手势。
        scope.relativeDepth = -1f
        scope.settle = null
        assertFalse(isDeterministicSharedSourceCardHidden(bounds))
        assertFalse(frame().freeDragActive)
        assertEquals(0f, frame().alphas.containerAlpha)
    }

    @Test
    fun childLandingCannotShrinkTheParentIntoItsOwnFeedCard() {
        val scope = Scope()
        val card = Rect(16f, 1580f, 520f, 2220f)
        val origin = SettingsSharedContainerOrigin(BiliPaiNavKey.MainHost, Color.Black).apply {
            available = true
            capturedRectInHost = card
            resolveSourceRectInHost = { card }
        }
        val bounds = SettingsSharedContainerBounds(
            origin = origin,
            destinationZIndex = 1f,
            sourceVisibility = null,
            pageVisibility = null,
            open = mutableFloatStateOf(1f),
            navigationScope = mutableStateOf<NavTransitionScope>(scope),
            transition = null,
            scaleDestinationToWidth = true,
            deterministicGeometry = true,
        )
        fun frame() = bounds.resolveDeterministicFrame(
            scope, 1080f, 2400f, isVideoMediaCard = true, morphSprings = VideoCardMorphSprings.default,
        )
        for (phase in listOf(NavSettlePhase.Commit, NavSettlePhase.Programmatic)) {
            scope.settle = Settlement(phase)
            scope.gesture = if (phase == NavSettlePhase.Commit) NavGesture(0.8f, NavSwipeEdge.Left, 900f) else null
            for (depth in listOf(0.5f, 0.001f, 0f, -0.002f, 0f)) {
                scope.relativeDepth = depth
                val rendered = frame()
                assertFalse(rendered.morphing)
                assertNull(rendered.geometry)
                assertEquals(1f, rendered.alphas.contentAlpha)
                assertEquals(1f, rendered.openFraction)
                assertFalse(isDeterministicSharedSourceCardHidden(bounds))
            }
        }

        // 上一次栈变更仍是 Pop。父页再次主动侧滑时必须能返回自己的来源卡片。
        scope.settle = null
        scope.gesture = NavGesture(0.8f, NavSwipeEdge.Left, 900f)
        assertNull(frame().geometry)
        scope.gesture = NavGesture(0.4f, NavSwipeEdge.Left, 900f)
        scope.relativeDepth = -0.4f
        assertNotNull(frame().geometry)
        scope.settle = Settlement(NavSettlePhase.Cancel)
        assertTrue(frame().morphing)
        scope.isRemoving = true
        scope.settle = Settlement(NavSettlePhase.Commit)
        assertNotNull(frame().geometry)
    }

    @Test
    fun topOccludedCardClipsSmoothlyUnderNavigationBarDuringReturnAndEnter() {
        val occlusion = com.android.purebilibili.feature.settings.SharedContainerChromeOcclusionBounds(
            topOcclusionPx = 280f,
        )
        val occludedCard = Rect(16f, 160f, 520f, 520f)
        val clearCard = Rect(16f, 320f, 520f, 680f)

        // 未被导航栏遮挡的卡片完全不触发裁切（零开销）
        assertNull(
            resolveSharedContainerViewportClipBounds(
                sourceRect = clearCard,
                occlusionBounds = occlusion,
                hostHeight = 2400f,
                openFraction = 0.05f,
                returning = true,
                freeDragFloating = false,
            )
        )

        // 返回前半段（接近全屏）不裁切
        assertNull(
            resolveSharedContainerViewportClipBounds(
                sourceRect = occludedCard,
                occlusionBounds = occlusion,
                hostHeight = 2400f,
                openFraction = 0.80f,
                returning = true,
                freeDragFloating = false,
            )
        )

        // 返回中段平滑推进，落槽前（open <= 0.10）完全贴合导航栏底边 280px，落地无闪跳
        val midReturn = assertNotNull(
            resolveSharedContainerViewportClipBounds(
                sourceRect = occludedCard,
                occlusionBounds = occlusion,
                hostHeight = 2400f,
                openFraction = 0.34f,
                returning = true,
                freeDragFloating = false,
            )
        )
        assertTrue(midReturn.topPx in 1f..279f)
        assertEquals(2400f, midReturn.bottomPx)

        val landingReturn = assertNotNull(
            resolveSharedContainerViewportClipBounds(
                sourceRect = occludedCard,
                occlusionBounds = occlusion,
                hostHeight = 2400f,
                openFraction = 0.08f,
                returning = true,
                freeDragFloating = false,
            )
        )
        assertEquals(280f, landingReturn.topPx)
        assertEquals(2400f, landingReturn.bottomPx)

        // 自由拖动悬空期间不裁切；松手提交回槽（freeDragFloating=false）重新生效
        assertNull(
            resolveSharedContainerViewportClipBounds(
                sourceRect = occludedCard,
                occlusionBounds = occlusion,
                hostHeight = 2400f,
                openFraction = 0.20f,
                returning = true,
                freeDragFloating = true,
            )
        )

        // 进入动画起飞瞬间贴合导航栏下沿，展开到 0.36 后完全释放裁切
        val enterStart = assertNotNull(
            resolveSharedContainerViewportClipBounds(
                sourceRect = occludedCard,
                occlusionBounds = occlusion,
                hostHeight = 2400f,
                openFraction = 0.0f,
                returning = false,
                freeDragFloating = false,
            )
        )
        assertEquals(280f, enterStart.topPx)
        assertNull(
            resolveSharedContainerViewportClipBounds(
                sourceRect = occludedCard,
                occlusionBounds = occlusion,
                hostHeight = 2400f,
                openFraction = 0.40f,
                returning = false,
                freeDragFloating = false,
            )
        )
    }
}
