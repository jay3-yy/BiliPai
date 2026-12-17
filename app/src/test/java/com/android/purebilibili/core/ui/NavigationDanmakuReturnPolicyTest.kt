package com.android.purebilibili.core.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigationDanmakuReturnPolicyTest {

    @Test
    fun playerDanmakuContinuesOnlyDuringReturnGestureOrRemoval() {
        assertTrue(
            shouldKeepPlayerDanmakuWorkForReturn(
                gestureActive = true,
                isRemoving = false,
            )
        )
        assertTrue(
            shouldKeepPlayerDanmakuWorkForReturn(
                gestureActive = false,
                isRemoving = true,
            )
        )
        assertFalse(
            shouldKeepPlayerDanmakuWorkForReturn(
                gestureActive = false,
                isRemoving = false,
            )
        )
    }
}
