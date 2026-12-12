package com.android.purebilibili.core.util

import kotlin.test.Test
import kotlin.test.assertEquals

class SystemBrightnessControllerPolicyTest {

    @Test
    fun `standard 255 range normalizes and denormalizes accurately`() {
        val range = resolveSystemBrightnessRange(configuredMin = 1, configuredMax = 255)
        assertEquals(SystemBrightnessRange(min = 1, max = 255), range)
        assertEquals(0f, normalizeSystemBrightness(1, range), 0.001f)
        assertEquals(1f, normalizeSystemBrightness(255, range), 0.001f)
        assertEquals(255, denormalizeSystemBrightness(1f, range))
        assertEquals(1, denormalizeSystemBrightness(0f, range))
    }

    @Test
    fun `high precision OEM range scales brightness across full 4095 and 8191 span`() {
        val range4095 = resolveSystemBrightnessRange(configuredMin = 1, configuredMax = 4095)
        assertEquals(4095, range4095.max)
        assertEquals(0.5f, normalizeSystemBrightness(2048, range4095), 0.001f)
        assertEquals(4095, denormalizeSystemBrightness(1f, range4095))
        assertEquals(2048, denormalizeSystemBrightness(0.5f, range4095))

        val range8191 = resolveSystemBrightnessRange(configuredMin = 1, configuredMax = 8191)
        assertEquals(8191, denormalizeSystemBrightness(1f, range8191))
    }

    @Test
    fun `observed brightness above configured max expands effective upper bound`() {
        val range = resolveSystemBrightnessRange(
            configuredMin = 1,
            configuredMax = 255,
            observedValue = 4095,
        )
        assertEquals(4095, range.max)
        assertEquals(1f, normalizeSystemBrightness(4095, range), 0.001f)
    }
}
