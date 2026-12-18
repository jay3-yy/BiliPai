package com.android.purebilibili.feature.screenshot

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppScreenshotWatermarkPolicyTest {

    @Test
    fun promptTrigger_respectsEnabledBlockedAndCooldown() {
        assertFalse(
            shouldTriggerGlobalScreenshotPrompt(
                enabled = false,
                blocked = false,
                nowMs = 5_000L,
                lastTriggerMs = 0L,
            )
        )
        assertFalse(
            shouldTriggerGlobalScreenshotPrompt(
                enabled = true,
                blocked = true,
                nowMs = 5_000L,
                lastTriggerMs = 0L,
            )
        )
        assertTrue(
            shouldTriggerGlobalScreenshotPrompt(
                enabled = true,
                blocked = false,
                nowMs = 5_000L,
                lastTriggerMs = 0L,
            )
        )
        assertFalse(
            shouldTriggerGlobalScreenshotPrompt(
                enabled = true,
                blocked = false,
                nowMs = 6_000L,
                lastTriggerMs = 5_000L,
                cooldownMs = 1_800L,
            )
        )
        assertTrue(
            shouldTriggerGlobalScreenshotPrompt(
                enabled = true,
                blocked = false,
                nowMs = 6_800L,
                lastTriggerMs = 5_000L,
                cooldownMs = 1_800L,
            )
        )
    }

    @Test
    fun islandWatermarkPillHeight_scalesProportionallyAndClampsBounds() {
        assertEquals(60, resolveIslandWatermarkPillHeightPx(0))
        assertEquals(48, resolveIslandWatermarkPillHeightPx(720))
        assertEquals(60, resolveIslandWatermarkPillHeightPx(1080))
        assertEquals(84, resolveIslandWatermarkPillHeightPx(2560))
    }

    @Test
    fun islandWatermarkCanvasPlacement_reusesCleanStatusBarBandWhenTallEnough() {
        val placement = resolveIslandWatermarkCanvasPlacement(
            contentWidthPx = 1080,
            statusBarHeightPx = 108,
        )
        assertEquals(0, placement.extraTopBandHeightPx)
        assertEquals(60, placement.pillHeightPx)
        assertEquals(54f, placement.pillCenterYPx)
    }

    @Test
    fun islandWatermarkCanvasPlacement_prependsSafeTopBandWhenNoStatusBarSpace() {
        val regionCropPlacement = resolveIslandWatermarkCanvasPlacement(
            contentWidthPx = 1080,
            statusBarHeightPx = 0,
        )
        assertTrue(regionCropPlacement.extraTopBandHeightPx > regionCropPlacement.pillHeightPx)
        assertEquals(regionCropPlacement.extraTopBandHeightPx / 2f, regionCropPlacement.pillCenterYPx)

        val shortBarPlacement = resolveIslandWatermarkCanvasPlacement(
            contentWidthPx = 1080,
            statusBarHeightPx = 40,
        )
        assertTrue(shortBarPlacement.extraTopBandHeightPx > shortBarPlacement.pillHeightPx)
        assertEquals(shortBarPlacement.extraTopBandHeightPx / 2f, shortBarPlacement.pillCenterYPx)
    }

    @Test
    fun videoMetadataLine_formatsTitleAndBvidCleanly() {
        assertEquals(null, buildWatermarkVideoMetadataLine(null, "   "))
        assertEquals("BV1xx411c7mD", buildWatermarkVideoMetadataLine(" ", "BV1xx411c7mD"))
        assertEquals("测试视频", buildWatermarkVideoMetadataLine(" 测试视频 ", null))
        assertEquals(
            "测试视频 · BV1xx411c7mD",
            buildWatermarkVideoMetadataLine(" 测试视频 ", " BV1xx411c7mD "),
        )
    }
}
