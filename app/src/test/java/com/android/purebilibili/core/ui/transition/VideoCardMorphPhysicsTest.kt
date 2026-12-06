package com.android.purebilibili.core.ui.transition

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoCardMorphPhysicsTest {
    @Test
    fun fastGestureCancellationWaitsForPropertySpringsAfterDriverEnds() {
        val physics = VideoCardMorphPhysics()
        physics.sample(1f, null, 1f, 0, false, 1_000_000_000)
        physics.sample(1f, null, 0f, 0, true, 1_016_000_000)
        physics.sample(.2f, null, 0f, 0, true, 1_032_000_000)
        val cancel = Any()
        physics.sample(.2f, cancel, 1f, 0, false, 1_032_000_000)
        val driver = TargetBasedAnimation(
            VideoCardMorphSprings.enterLifetime, Float.VectorConverter, .2f, 1f,
        )
        val driverEnd = driver.durationNanos
        physics.sample(1f, cancel, 1f, driverEnd, false, 1_032_000_000 + driverEnd)
        assertFalse(physics.isFinished(driverEnd))
        val settled = physics.sample(1f, cancel, 1f, 3_000_000_000, false, 4_032_000_000)
        assertTrue(physics.isFinished(3_000_000_000))
        assertFrameEquals(VideoCardMorphFrame.at(1f), settled)
    }

    @Test
    fun openingMovesPositionBeforeSizeAndSettlesExactly() {
        val physics = VideoCardMorphPhysics()
        val opening = Any()
        val frame = physics.sample(.4f, opening, 1f, 100_000_000, false, 100_000_000)
        assertTrue(frame.position > frame.size)
        assertTrue(frame.corner > frame.size)
        // 遮罩弹簧（0.95/0.12）先于模糊弹簧（1.0/0.25）到位：压暗先于模糊。
        assertTrue(frame.mask > frame.effects)
        assertEquals(VideoCardMorphFrame.at(1f), physics.sample(1f, opening, 1f, 3_000_000_000, false, 3_000_000_000))
    }

    @Test
    fun quickReturnAndReversalKeepEachPropertyPositionAndVelocity() {
        val physics = VideoCardMorphPhysics()
        val opening = Any()
        val before = physics.sample(.5f, opening, 1f, 120_000_000, false, 120_000_000)
        val returning = Any()
        val reversed = physics.sample(.5f, returning, 0f, 0, false, 120_000_000)
        assertFrameEquals(before, reversed)
        // 反向瞬间继承向外的速度，不能从静止重新播放一段返回动画。
        val next = physics.sample(.49f, returning, 0f, 1_000_000, false, 121_000_000)
        assertTrue(next.size > reversed.size)
        assertEquals(VideoCardMorphFrame.at(0f), physics.sample(0f, returning, 0f, 3_000_000_000, false, 3_120_000_000))
    }

    @Test
    fun gestureCancelStartsAtReleasedFrameAndRestoresDetails() {
        val physics = VideoCardMorphPhysics()
        physics.sample(1f, null, 1f, 0, false, 1_000_000_000)
        physics.sample(1f, null, 0f, 0, true, 1_016_000_000)
        val dragged = physics.sample(.6f, null, 0f, 0, true, 1_032_000_000)
        val cancel = Any()
        assertFrameEquals(dragged, physics.sample(.6f, cancel, 1f, 0, false, 1_032_000_000))
        assertEquals(VideoCardMorphFrame.at(1f), physics.sample(1f, cancel, 1f, 3_000_000_000, false, 4_032_000_000))
    }

    @Test
    fun longRunningDeviceAndAnimationScalePreserveGestureReleaseMotion() {
        fun releaseFrame(origin: Long, scale: Float): VideoCardMorphFrame {
            val physics = VideoCardMorphPhysics()
            fun wallTime(logical: Long) = origin + (logical * scale.toDouble()).toLong()
            physics.sample(1f, null, 1f, 0, false, wallTime(0), scale)
            physics.sample(1f, null, 0f, 0, true, wallTime(16_000_000), scale)
            physics.sample(.9f, null, 0f, 0, true, wallTime(32_000_000), scale)
            val cancel = Any()
            physics.sample(.9f, cancel, 1f, 0, false, wallTime(32_000_000), scale)
            return physics.sample(.92f, cancel, 1f, 10_000_000, false, wallTime(42_000_000), scale)
        }
        val reference = releaseFrame(1_000_000_000, 1f)
        assertFrameEquals(reference, releaseFrame(9_000_000_000_000_000, 1f))
        assertFrameEquals(reference, releaseFrame(9_000_000_000_000_000, .5f))
        assertFrameEquals(reference, releaseFrame(9_000_000_000_000_000, 2f))
    }

    @Test
    fun scaledLargeScreenSpringsPreserveSingletonDefaultAndNonOvershootingLifetime() {
        assertTrue(VideoCardMorphSprings.forResponseScale(1f) === VideoCardMorphSprings.default)
        val largeSprings = VideoCardMorphSprings.forResponseScale(1.15f)
        assertTrue(largeSprings.openSize.stiffness < VideoCardMorphSprings.default.openSize.stiffness)
        assertTrue(largeSprings.enterLifetime.dampingRatio >= 1f)
        assertTrue(largeSprings.returnLifetime.dampingRatio >= 1f)

        val phonePhysics = VideoCardMorphPhysics()
        val tabletPhysics = VideoCardMorphPhysics()
        val opening = Any()
        val phoneMid = phonePhysics.sample(.5f, opening, 1f, 120_000_000, false, 120_000_000)
        val tabletMid = tabletPhysics.sample(
            .5f, opening, 1f, 120_000_000, false, 120_000_000, springs = largeSprings,
        )
        assertTrue(tabletMid.size < phoneMid.size)
        assertFrameEquals(
            VideoCardMorphFrame.at(1f),
            tabletPhysics.sample(1f, opening, 1f, 3_000_000_000, false, 3_000_000_000, springs = largeSprings),
        )
    }

    @Test
    fun gestureReleaseVelocityHandoffAndIdleFrameSmoothingPreserveMomentumWithoutClamping() {
        // 单帧无位移（高刷屏偶发触控空帧）后仍保留惯性，且接入 NavSettle.releaseVelocity 加速落位。
        val idleZeroRelease = VideoCardMorphPhysics()
        val flungRelease = VideoCardMorphPhysics()
        for (p in listOf(idleZeroRelease, flungRelease)) {
            p.sample(1f, null, 1f, 0, false, 1_000_000_000)
            p.sample(.8f, null, 0f, 0, true, 1_016_000_000)
            p.sample(.6f, null, 0f, 0, true, 1_032_000_000)
            // 模拟松手前 1 帧 VSYNC 无新触控事件（delta == 0）
            p.sample(.6f, null, 0f, 0, true, 1_040_000_000)
        }
        val commitA = Any()
        val commitB = Any()
        idleZeroRelease.sample(.6f, commitA, 0f, 0, false, 1_040_000_000, releaseVelocity = 0f)
        flungRelease.sample(.6f, commitB, 0f, 0, false, 1_040_000_000, releaseVelocity = 4f)
        val afterIdle = idleZeroRelease.sample(.5f, commitA, 0f, 40_000_000, false, 1_080_000_000, releaseVelocity = 0f)
        val afterFlung = flungRelease.sample(.5f, commitB, 0f, 40_000_000, false, 1_080_000_000, releaseVelocity = 4f)
        assertTrue(afterFlung.position < afterIdle.position)
        // 关闭时尺寸略快于位置，且所有通道在终点严格收敛到 0。
        assertTrue(afterFlung.size <= afterFlung.position)
        assertFrameEquals(
            VideoCardMorphFrame.at(0f),
            flungRelease.sample(0f, commitB, 0f, 3_000_000_000, false, 4_040_000_000, releaseVelocity = 4f),
        )
    }

    private fun assertFrameEquals(expected: VideoCardMorphFrame, actual: VideoCardMorphFrame) {
        assertEquals(expected.position, actual.position, .00001f)
        assertEquals(expected.size, actual.size, .00001f)
        assertEquals(expected.corner, actual.corner, .00001f)
        assertEquals(expected.effects, actual.effects, .00001f)
        assertEquals(expected.mask, actual.mask, .00001f)
    }
}
