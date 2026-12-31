package com.android.purebilibili.core.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProfileSpacePullExpandModeTest {

    @Test
    fun `resolveProfileSpacePullExpandMode respects explicit mode and legacy boolean fallback`() {
        assertEquals(
            ProfileSpacePullExpandMode.OFF,
            resolveProfileSpacePullExpandMode(rawMode = 0, legacyFullImage = true),
        )
        assertEquals(
            ProfileSpacePullExpandMode.EXPAND_ONLY,
            resolveProfileSpacePullExpandMode(rawMode = 1, legacyFullImage = true),
        )
        assertEquals(
            ProfileSpacePullExpandMode.FULL_PREVIEW,
            resolveProfileSpacePullExpandMode(rawMode = 2, legacyFullImage = false),
        )
        assertEquals(
            ProfileSpacePullExpandMode.FULL_PREVIEW,
            resolveProfileSpacePullExpandMode(rawMode = 99, legacyFullImage = false),
        )
        assertEquals(
            ProfileSpacePullExpandMode.EXPAND_ONLY,
            resolveProfileSpacePullExpandMode(rawMode = null, legacyFullImage = false),
        )
        assertEquals(
            ProfileSpacePullExpandMode.FULL_PREVIEW,
            resolveProfileSpacePullExpandMode(rawMode = null, legacyFullImage = true),
        )
        assertEquals(
            ProfileSpacePullExpandMode.FULL_PREVIEW,
            resolveProfileSpacePullExpandMode(rawMode = null, legacyFullImage = null),
        )
    }

    @Test
    fun `mode flags gate stage 1 header expand and stage 2 full preview`() {
        assertFalse(ProfileSpacePullExpandMode.OFF.enablesHeaderExpand)
        assertFalse(ProfileSpacePullExpandMode.OFF.enablesFullPreview)

        assertTrue(ProfileSpacePullExpandMode.EXPAND_ONLY.enablesHeaderExpand)
        assertFalse(ProfileSpacePullExpandMode.EXPAND_ONLY.enablesFullPreview)

        assertTrue(ProfileSpacePullExpandMode.FULL_PREVIEW.enablesHeaderExpand)
        assertTrue(ProfileSpacePullExpandMode.FULL_PREVIEW.enablesFullPreview)
    }
}
