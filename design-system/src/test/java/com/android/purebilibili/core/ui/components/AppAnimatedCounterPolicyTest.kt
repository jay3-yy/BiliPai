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
}
