package com.android.purebilibili.core.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppSliderHapticPolicyTest {

    @Test
    fun syncValuePreventsInitialSpuriousFeedbackAndTracksVelocityAttenuation() {
        val policy = AppSliderHapticPolicy(minIntervalMs = 24L, crispIntervalMs = 140L)
        policy.syncValue(value = 0.5f, valueRange = 0f..1f, steps = 0)

        // 同分档微移不触发
        assertNull(policy.onValueChange(0.51f, 0f..1f, steps = 0, nowMs = 1_000L))

        // 首次跨档触发满幅刻度
        val firstTick = assertIs<AppSliderHapticCue.Tick>(
            policy.onValueChange(0.56f, 0f..1f, steps = 0, nowMs = 1_000L),
        )
        assertEquals(1f, firstTick.intensityMultiplier, 0.001f)

        // 间隔短于 minIntervalMs 时限频跳过
        assertNull(policy.onValueChange(0.62f, 0f..1f, steps = 0, nowMs = 1_012L))

        // 快速拖动时衰减振幅
        val fastTick = assertIs<AppSliderHapticCue.Tick>(
            policy.onValueChange(0.68f, 0f..1f, steps = 0, nowMs = 1_045L),
        )
        assertTrue(fastTick.intensityMultiplier < 0.7f)

        // 慢速精调恢复清脆 1.0f 振幅
        val slowTick = assertIs<AppSliderHapticCue.Tick>(
            policy.onValueChange(0.74f, 0f..1f, steps = 0, nowMs = 1_240L),
        )
        assertEquals(1f, slowTick.intensityMultiplier, 0.001f)
    }

    @Test
    fun boundariesOverrideCooldownAndLatchAgainstMicroJitter() {
        val policy = AppSliderHapticPolicy(minIntervalMs = 24L, crispIntervalMs = 140L)
        policy.syncValue(value = 0.92f, valueRange = 0f..1f, steps = 0)

        // 刚发过普通刻度，10ms 后触顶仍应立刻触发边界撞停确认
        assertIs<AppSliderHapticCue.Tick>(
            policy.onValueChange(0.96f, 0f..1f, steps = 0, nowMs = 2_000L),
        )
        assertEquals(
            AppSliderHapticCue.Boundary,
            policy.onValueChange(1.0f, 0f..1f, steps = 0, nowMs = 2_010L),
        )

        // 在上限附近 <3% 微幅回抖再顶回，不重复撞边
        assertNull(policy.onValueChange(0.985f, 0f..1f, steps = 0, nowMs = 2_100L))
        assertNull(policy.onValueChange(1.0f, 0f..1f, steps = 0, nowMs = 2_200L))

        // 退离超过 3% 滞回区间后再触顶，重新触发边界确认
        assertIs<AppSliderHapticCue.Tick>(
            policy.onValueChange(0.94f, 0f..1f, steps = 0, nowMs = 2_400L),
        )
        assertEquals(
            AppSliderHapticCue.Boundary,
            policy.onValueChange(1.0f, 0f..1f, steps = 0, nowMs = 2_600L),
        )
    }

    @Test
    fun discreteStepsAndInvalidInputsAreHandledCleanly() {
        val policy = AppSliderHapticPolicy()
        policy.syncValue(value = 0f, valueRange = 0f..4f, steps = 3)

        // 初始已在下限，停留于下限不重复触发
        assertNull(policy.onValueChange(0f, 0f..4f, steps = 3, nowMs = 100L))

        // 离开第 0 档即解锁下限，回到 0 档触发撞边
        assertIs<AppSliderHapticCue.Tick>(
            policy.onValueChange(1f, 0f..4f, steps = 3, nowMs = 300L),
        )
        assertEquals(
            AppSliderHapticCue.Boundary,
            policy.onValueChange(0f, 0f..4f, steps = 3, nowMs = 500L),
        )

        // 异常输入静默忽略
        assertNull(policy.onValueChange(Float.NaN, 0f..4f, steps = 3, nowMs = 700L))
        assertNull(policy.onValueChange(1f, 1f..1f, steps = 0, nowMs = 800L))
    }
}
