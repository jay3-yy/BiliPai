package com.android.purebilibili.core.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppAnimatedCounterPolicyTest {

    @Test
    fun incrementingTrailingDigit_keepsStaticPrefixIntact() {
        val diff = resolveAnimatedCounterDiff(previous = "1234", current = "1235", countDelta = 1)

        assertTrue(diff.hasChange)
        assertEquals("123", diff.commonPrefix)
        assertEquals("4", diff.oldChanging)
        assertEquals("5", diff.newChanging)
        assertEquals("", diff.commonSuffix)
        assertEquals(1, diff.direction)
    }

    @Test
    fun formattedChineseUnit_keepsBothPrefixAndSuffixStatic() {
        val diff = resolveAnimatedCounterDiff(previous = "1.2万", current = "1.3万", countDelta = 1000)

        assertTrue(diff.hasChange)
        assertEquals("1.", diff.commonPrefix)
        assertEquals("2", diff.oldChanging)
        assertEquals("3", diff.newChanging)
        assertEquals("万", diff.commonSuffix)
        assertEquals(1, diff.direction)
    }

    @Test
    fun decrementingCount_rollsDownward() {
        val diff = resolveAnimatedCounterDiff(previous = "100", current = "99", countDelta = -1)

        assertTrue(diff.hasChange)
        assertEquals("", diff.commonPrefix)
        assertEquals("100", diff.oldChanging)
        assertEquals("99", diff.newChanging)
        assertEquals("", diff.commonSuffix)
        assertEquals(-1, diff.direction)
    }

    @Test
    fun labelToZeroOrOneTransition_infersDirectionWithoutExplicitDelta() {
        val toOne = resolveAnimatedCounterDiff(previous = "点赞", current = "1")
        assertTrue(toOne.hasChange)
        assertEquals(1, toOne.direction)

        val toLabel = resolveAnimatedCounterDiff(previous = "1", current = "点赞")
        assertTrue(toLabel.hasChange)
        assertEquals(-1, toLabel.direction)
    }

    @Test
    fun reducedMotionOrDisabledOrEqual_producesNoAnimation() {
        assertFalse(resolveAnimatedCounterDiff("12", "13", reducedMotion = true).hasChange)
        assertFalse(resolveAnimatedCounterDiff("12", "13", animate = false).hasChange)
        assertFalse(resolveAnimatedCounterDiff("1.2万", "1.2万").hasChange)
    }

    @Test
    fun numericOnlyBlurredDiff_animatesTabCountRemovalAndRestoreInCorrectDirection() {
        val removed = resolveNumericOnlyBlurredDiff(previous = "全部(5)", current = "全部(4)")
        assertTrue(removed.hasChange)
        assertEquals("全部(", removed.commonPrefix)
        assertEquals("5", removed.oldChanging)
        assertEquals("4", removed.newChanging)
        assertEquals(")", removed.commonSuffix)
        assertEquals(-1, removed.direction)

        val restored = resolveNumericOnlyBlurredDiff(previous = "全部(4)", current = "全部(5)")
        assertTrue(restored.hasChange)
        assertEquals("全部(", restored.commonPrefix)
        assertEquals("4", restored.oldChanging)
        assertEquals("5", restored.newChanging)
        assertEquals(")", restored.commonSuffix)
        assertEquals(1, restored.direction)

        val tenToNine = resolveNumericOnlyBlurredDiff(previous = "全部(10)", current = "全部(9)")
        assertTrue(tenToNine.hasChange)
        assertEquals("10", tenToNine.oldChanging)
        assertEquals("9", tenToNine.newChanging)
        assertEquals(-1, tenToNine.direction)
    }

    @Test
    fun numericOnlyBlurredDiff_animatesLiveTimeTickAndIgnoresNonNumericTransitions() {
        val tick = resolveNumericOnlyBlurredDiff(
            previous = "来自 客厅平板 · 播放至 03:12 · 4K",
            current = "来自 客厅平板 · 播放至 03:13 · 4K",
        )
        assertTrue(tick.hasChange)
        assertEquals("来自 客厅平板 · 播放至 03:1", tick.commonPrefix)
        assertEquals("2", tick.oldChanging)
        assertEquals("3", tick.newChanging)
        assertEquals(" · 4K", tick.commonSuffix)
        assertEquals(1, tick.direction)

        val minuteCarry = resolveNumericOnlyBlurredDiff(previous = "03:59", current = "04:00")
        assertTrue(minuteCarry.hasChange)
        assertEquals("0", minuteCarry.commonPrefix)
        assertEquals("3:59", minuteCarry.oldChanging)
        assertEquals("4:00", minuteCarry.newChanging)
        assertEquals(1, minuteCarry.direction)

        // 首次从无数字出现数量或切换不同标签文案，绝不误触发模糊数字切换
        assertFalse(resolveNumericOnlyBlurredDiff(previous = "全部", current = "全部(4)").hasChange)
        assertFalse(resolveNumericOnlyBlurredDiff(previous = "全部(4)", current = "未看完").hasChange)
        assertFalse(resolveNumericOnlyBlurredDiff(previous = "全部(5)", current = "全部(4)", reducedMotion = true).hasChange)
    }
}
