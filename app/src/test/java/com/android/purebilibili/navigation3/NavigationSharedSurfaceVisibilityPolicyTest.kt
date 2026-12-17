package com.android.purebilibili.navigation3

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigationSharedSurfaceVisibilityPolicyTest {

    @Test
    fun textureSurfaceStaysVisibleWhenNativeSurfaceIsBlockedDuringBackPreview() {
        assertTrue(
            resolveEffectiveSharedSurfaceVisible(
                sharedSurfaceVisible = false,
                sharedTextureSurfaceVisible = true,
                useTextureSurface = true,
                anime4kActive = false,
                firstFrameReady = true,
            )
        )
    }

    @Test
    fun textureSurfaceWaitsForFirstFrameAndDoesNotOverrideAnime4kOrSurfaceOutput() {
        assertFalse(
            resolveEffectiveSharedSurfaceVisible(
                sharedSurfaceVisible = false,
                sharedTextureSurfaceVisible = true,
                useTextureSurface = true,
                anime4kActive = false,
                firstFrameReady = false,
            )
        )
        assertFalse(
            resolveEffectiveSharedSurfaceVisible(
                sharedSurfaceVisible = false,
                sharedTextureSurfaceVisible = true,
                useTextureSurface = false,
                anime4kActive = false,
                firstFrameReady = true,
            )
        )
        assertFalse(
            resolveEffectiveSharedSurfaceVisible(
                sharedSurfaceVisible = false,
                sharedTextureSurfaceVisible = true,
                useTextureSurface = true,
                anime4kActive = true,
                firstFrameReady = true,
            )
        )
        assertTrue(
            resolveEffectiveSharedSurfaceVisible(
                sharedSurfaceVisible = true,
                sharedTextureSurfaceVisible = false,
                useTextureSurface = false,
                anime4kActive = true,
                firstFrameReady = false,
            )
        )
    }
}
