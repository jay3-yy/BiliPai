package com.android.purebilibili.feature.video.ui.section

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlayerPinchDetentHapticPolicyTest {

    @Test
    fun zoomingOutFromOriginalDoesNotTriggerUntilReturningAfterHysteresis() {
        val policy = PlayerPinchDetentHapticPolicy()
        policy.start(initialScale = 1.0f)

        // 从 1.0x 小幅拉到 1.04x 再缩回 1.0x，未离开 1.06x 滞回区，不误触发
        assertNull(policy.update(1.0f, 1.04f))
        assertNull(policy.update(1.04f, 1.0f))

        // 放大超过 1.06x 后再捏回 <= 1.0x，触发一次归位磁吸
        assertNull(policy.update(1.0f, 1.35f))
        assertEquals(PlayerPinchDetentCue.ResetToOriginal, policy.update(1.05f, 0.99f))

        // 在 1.0x 橡皮筋区继续回抖，不再重复触发
        assertNull(policy.update(0.99f, 1.02f))
        assertNull(policy.update(1.02f, 0.98f))
    }

    @Test
    fun reachingMaxScaleTriggersBoundaryOnceWithHysteresisLatch() {
        val policy = PlayerPinchDetentHapticPolicy()
        policy.start(initialScale = 2.0f)

        assertEquals(PlayerPinchDetentCue.MaxBoundary, policy.update(4.92f, 5.04f))
        // 仍在 4.82..5.0+ 死区内抖动，不重复撞边
        assertNull(policy.update(5.04f, 4.90f))
        assertNull(policy.update(4.90f, 5.08f))

        // 退至 <= 4.82f 解锁后再顶到 5.0f，重新触发撞边
        assertNull(policy.update(4.90f, 4.70f))
        assertEquals(PlayerPinchDetentCue.MaxBoundary, policy.update(4.95f, 5.01f))
        assertNull(policy.update(Float.NaN, 1.0f))
    }
}
