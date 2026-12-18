package com.android.purebilibili.core.store

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomAppIconPolicyTest {

    @Test
    fun visibleRegionIsCentralTwoThirdsOfAdaptiveLayer() {
        assertEquals(72, resolveCustomAppIconVisibleInsetPx(CUSTOM_APP_ICON_LAYER_SIZE_PX))
        assertEquals(288, resolveCustomAppIconVisibleSizePx(CUSTOM_APP_ICON_LAYER_SIZE_PX))
        assertEquals(0, resolveCustomAppIconVisibleInsetPx(0))
        assertEquals(0, resolveCustomAppIconVisibleSizePx(0))
    }

    @Test
    fun centerCropKeepsLargestSquareWithoutDistortion() {
        assertEquals(CustomAppIconCrop(left = 0, top = 0, size = 100), resolveCustomAppIconCenterCrop(100, 100))
        assertEquals(CustomAppIconCrop(left = 200, top = 0, size = 400), resolveCustomAppIconCenterCrop(800, 400))
        assertEquals(CustomAppIconCrop(left = 0, top = 150, size = 300), resolveCustomAppIconCenterCrop(300, 600))
        assertNull(resolveCustomAppIconCenterCrop(0, 100))
        assertNull(resolveCustomAppIconCenterCrop(100, -1))
    }

    @Test
    fun decodeSampleSizeOnlyUpscalesLargePhotosByPowerOfTwo() {
        assertEquals(1, resolveCustomAppIconDecodeSampleSize(1080, 1080))
        assertEquals(1, resolveCustomAppIconDecodeSampleSize(0, 100))
        assertEquals(2, resolveCustomAppIconDecodeSampleSize(4000, 3000))
        assertEquals(4, resolveCustomAppIconDecodeSampleSize(8000, 6000))
        // 采样后边长仍不小于阈值，避免过度下采样导致图标模糊。
        val sample = resolveCustomAppIconDecodeSampleSize(8000, 6000)
        assertTrue(8000 / sample >= CUSTOM_APP_ICON_DECODE_MAX_SIDE_PX)
    }

    @Test
    fun shortcutIdsAreNamespacedByPrefix() {
        val id = resolveCustomAppIconShortcutId(123456789L)
        assertEquals("bilipai_custom_icon_123456789", id)
        assertTrue(isCustomAppIconShortcutId(id))
        assertFalse(isCustomAppIconShortcutId("bilipai_exact_ffffff_000000"))
        assertFalse(isCustomAppIconShortcutId(null))
        assertEquals("bilipai_custom_icon_0", resolveCustomAppIconShortcutId(-5L))
    }

    @Test
    fun updatesPinnedShortcutWhenPresentOtherwiseRequestsPin() {
        assertEquals(
            CustomAppIconShortcutAction.UPDATE_PINNED,
            resolveCustomAppIconShortcutAction(hasPinnedCustomIconShortcut = true),
        )
        assertEquals(
            CustomAppIconShortcutAction.REQUEST_PIN,
            resolveCustomAppIconShortcutAction(hasPinnedCustomIconShortcut = false),
        )
    }
}
