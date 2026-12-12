package com.android.purebilibili.navigation3.predictiveback

import com.android.purebilibili.navigation3.BiliPaiNavKey
import kotlin.test.Test
import kotlin.test.assertFalse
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
}
