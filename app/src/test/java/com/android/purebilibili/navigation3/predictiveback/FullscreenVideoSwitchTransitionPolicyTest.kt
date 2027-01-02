package com.android.purebilibili.navigation3.predictiveback

import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.feature.video.screen.VIDEO_SWITCH_GESTURE
import com.android.purebilibili.feature.video.ui.section.PlayerMediaSwitchDirection
import com.android.purebilibili.navigation3.BiliPaiNavKey
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class FullscreenVideoSwitchTransitionPolicyTest {

    @Test
    fun `fullscreen video detail without card morph uses fullscreen switch transition`() {
        assertTrue(
            shouldUseFullscreenVideoSwitchTransition(
                targetKey = BiliPaiNavKey.VideoDetail(bvid = "BV1xx411c7mD", fullscreen = true),
                cardMorphAvailable = false,
            )
        )
    }

    @Test
    fun `card morph or portrait video detail does not override default transition`() {
        assertFalse(
            shouldUseFullscreenVideoSwitchTransition(
                targetKey = BiliPaiNavKey.VideoDetail(bvid = "BV1xx411c7mD", fullscreen = true),
                cardMorphAvailable = true,
            )
        )
        assertFalse(
            shouldUseFullscreenVideoSwitchTransition(
                targetKey = BiliPaiNavKey.VideoDetail(bvid = "BV1xx411c7mD", fullscreen = false),
                cardMorphAvailable = false,
            )
        )
        assertFalse(
            shouldUseFullscreenVideoSwitchTransition(
                targetKey = BiliPaiNavKey.MainHost,
                cardMorphAvailable = false,
            )
        )
    }

    @Test
    fun `reduced motion uses instant zero duration transition for fullscreen switch`() {
        val reduced = fullscreenVideoSwitchNavTransition(reduceMotion = true)
        val normal = fullscreenVideoSwitchNavTransition(reduceMotion = false)

        assertSame(InstantPageNavTransition, reduced)
        assertEquals(0, (reduced.motion.programmatic as NavSettleSpec.Tween).durationMillis)
        val normalSpec = normal.motion.programmatic as NavSettleSpec.Tween
        assertEquals(FULLSCREEN_VIDEO_SWITCH_DURATION_MILLIS, normalSpec.durationMillis)
        assertEquals(AppMotionEasing.Md3EmphasizedDecelerate, normalSpec.easing)
        assertTrue(normal.handlesOwnClipping)
    }

    @Test
    fun `gesture switch uses instant transition and all four directional transitions own clipping`() {
        assertSame(
            InstantPageNavTransition,
            fullscreenVideoSwitchNavTransition(reduceMotion = false, direction = PlayerMediaSwitchDirection.None),
        )
        listOf(
            PlayerMediaSwitchDirection.FromRight,
            PlayerMediaSwitchDirection.FromLeft,
            PlayerMediaSwitchDirection.FromTop,
            PlayerMediaSwitchDirection.FromBottom,
        ).forEach { direction ->
            assertTrue(fullscreenVideoSwitchNavTransition(reduceMotion = false, direction = direction).handlesOwnClipping)
        }
    }

    @Test
    fun `entry switch direction takes precedence over global store handles gesture and defaults vertically for vertical fullscreen`() {
        FullscreenVideoSwitchDirectionStore.clear()
        FullscreenVideoSwitchDirectionStore.record("BV1SAME", "from_left")

        val entryFromTop = BiliPaiNavKey.VideoDetail(
            bvid = "BV1SAME",
            fullscreen = true,
            switchDirection = PlayerMediaSwitchDirection.FromTop.wireValue,
        )
        val entryGesture = BiliPaiNavKey.VideoDetail(
            bvid = "BV1SAME",
            fullscreen = true,
            switchDirection = VIDEO_SWITCH_GESTURE,
        )
        val verticalDefault = BiliPaiNavKey.VideoDetail(
            bvid = "BV1VERT",
            fullscreen = true,
            initialVertical = true,
        )

        assertEquals(PlayerMediaSwitchDirection.FromTop, resolveFullscreenVideoSwitchDirection(entryFromTop))
        assertEquals(PlayerMediaSwitchDirection.None, resolveFullscreenVideoSwitchDirection(entryGesture))
        assertEquals(PlayerMediaSwitchDirection.FromBottom, resolveFullscreenVideoSwitchDirection(verticalDefault))

        FullscreenVideoSwitchDirectionStore.record("BV1GEST", VIDEO_SWITCH_GESTURE)
        assertEquals(
            PlayerMediaSwitchDirection.None,
            FullscreenVideoSwitchDirectionStore.resolve(BiliPaiNavKey.VideoDetail(bvid = "BV1GEST", fullscreen = true)),
        )
        FullscreenVideoSwitchDirectionStore.clear()
    }

    @Test
    fun `fullscreen switch direction store resolves recorded vertical and horizontal directions`() {
        FullscreenVideoSwitchDirectionStore.clear()
        val aboveKey = BiliPaiNavKey.VideoDetail(bvid = "BV1ABOVE", fullscreen = true)
        val belowKey = BiliPaiNavKey.VideoDetail(bvid = "BV1BELOW", fullscreen = true)
        val unknownKey = BiliPaiNavKey.VideoDetail(bvid = "BV1OTHER", fullscreen = true)

        FullscreenVideoSwitchDirectionStore.record("BV1ABOVE", "from_top")
        FullscreenVideoSwitchDirectionStore.record("BV1BELOW", "from_bottom")

        assertEquals(
            com.android.purebilibili.feature.video.ui.section.PlayerMediaSwitchDirection.FromTop,
            FullscreenVideoSwitchDirectionStore.resolve(aboveKey),
        )
        assertEquals(
            com.android.purebilibili.feature.video.ui.section.PlayerMediaSwitchDirection.FromBottom,
            FullscreenVideoSwitchDirectionStore.resolve(belowKey),
        )
        assertEquals(
            com.android.purebilibili.feature.video.ui.section.PlayerMediaSwitchDirection.FromRight,
            FullscreenVideoSwitchDirectionStore.resolve(unknownKey),
        )
        FullscreenVideoSwitchDirectionStore.clear()
    }
}
