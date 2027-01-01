package com.android.purebilibili.navigation3.predictiveback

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
        assertEquals(
            FULLSCREEN_VIDEO_SWITCH_DURATION_MILLIS,
            (normal.motion.programmatic as NavSettleSpec.Tween).durationMillis,
        )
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
