package com.android.purebilibili.feature.video.ui.overlay

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoPlayerOverlayChromeModePolicyTest {

    @Test
    fun portraitSingleVideoKeepsStandardControlsAndExitButton() {
        val mode = resolveVideoPlayerOverlayChromeMode(
            isFullscreen = true,
            viewportIsLandscape = false,
            configurationIsPortrait = true,
            isInMultiWindowOrFloatingMode = false,
            viewportHeightDp = 853,
            singleVideoFullscreen = true,
        )
        assertFalse(mode.simplifiedPortraitChrome)
        assertFalse(mode.portraitFullscreenChrome)
        assertTrue(shouldShowBottomFullscreenToggle(true, false, mode.portraitFullscreenChrome))
    }

    @Test
    fun normalPhonePortraitFullscreen_enablesPortraitFullscreenChrome() {
        val mode = resolveVideoPlayerOverlayChromeMode(
            isFullscreen = true,
            viewportIsLandscape = false,
            configurationIsPortrait = true,
            isInMultiWindowOrFloatingMode = false,
            viewportHeightDp = 853,
        )

        assertTrue(mode.simplifiedPortraitChrome)
        assertTrue(mode.portraitFullscreenChrome)
        assertFalse(
            shouldShowBottomFullscreenToggle(
                isFullscreen = true,
                viewportIsLandscape = false,
                portraitFullscreenChrome = mode.portraitFullscreenChrome,
            )
        )
    }

    @Test
    fun systemFloatingWindowFullscreen_disablesPortraitFullscreenChromeAndKeepsExitButton() {
        val mode = resolveVideoPlayerOverlayChromeMode(
            isFullscreen = true,
            viewportIsLandscape = false,
            configurationIsPortrait = true,
            isInMultiWindowOrFloatingMode = true,
            viewportHeightDp = 500,
        )

        assertTrue(mode.simplifiedPortraitChrome)
        assertFalse(mode.portraitFullscreenChrome)
        assertTrue(
            shouldShowBottomFullscreenToggle(
                isFullscreen = true,
                viewportIsLandscape = false,
                portraitFullscreenChrome = mode.portraitFullscreenChrome,
            )
        )
    }

    @Test
    fun multiWindowTallPortraitFullscreen_stillAvoidsPortraitFullscreenChrome() {
        val mode = resolveVideoPlayerOverlayChromeMode(
            isFullscreen = true,
            viewportIsLandscape = false,
            configurationIsPortrait = true,
            isInMultiWindowOrFloatingMode = true,
            viewportHeightDp = 720,
        )

        assertTrue(mode.simplifiedPortraitChrome)
        assertFalse(mode.portraitFullscreenChrome)
        assertTrue(
            shouldShowBottomFullscreenToggle(
                isFullscreen = true,
                viewportIsLandscape = false,
                portraitFullscreenChrome = mode.portraitFullscreenChrome,
            )
        )
    }

    @Test
    fun shortPortraitViewportFullscreen_disablesPortraitFullscreenChrome() {
        val mode = resolveVideoPlayerOverlayChromeMode(
            isFullscreen = true,
            viewportIsLandscape = false,
            configurationIsPortrait = true,
            isInMultiWindowOrFloatingMode = false,
            viewportHeightDp = PORTRAIT_FULLSCREEN_CHROME_MIN_HEIGHT_DP - 1,
        )

        assertTrue(mode.simplifiedPortraitChrome)
        assertFalse(mode.portraitFullscreenChrome)
        assertTrue(
            shouldShowBottomFullscreenToggle(
                isFullscreen = true,
                viewportIsLandscape = false,
                portraitFullscreenChrome = mode.portraitFullscreenChrome,
            )
        )
    }

    @Test
    fun landscapeFullscreen_disablesSimplifiedAndPortraitFullscreenChrome() {
        val mode = resolveVideoPlayerOverlayChromeMode(
            isFullscreen = true,
            viewportIsLandscape = true,
            configurationIsPortrait = false,
            isInMultiWindowOrFloatingMode = false,
            viewportHeightDp = 411,
        )

        assertFalse(mode.simplifiedPortraitChrome)
        assertFalse(mode.portraitFullscreenChrome)
        assertTrue(
            shouldShowBottomFullscreenToggle(
                isFullscreen = true,
                viewportIsLandscape = true,
                portraitFullscreenChrome = mode.portraitFullscreenChrome,
            )
        )
    }

    @Test
    fun inlinePortrait_usesSimplifiedChromeWithoutPortraitFullscreenChrome() {
        val mode = resolveVideoPlayerOverlayChromeMode(
            isFullscreen = false,
            viewportIsLandscape = true,
            configurationIsPortrait = true,
            isInMultiWindowOrFloatingMode = false,
            viewportHeightDp = 230,
        )

        assertTrue(mode.simplifiedPortraitChrome)
        assertFalse(mode.portraitFullscreenChrome)
        assertTrue(
            shouldShowBottomFullscreenToggle(
                isFullscreen = false,
                viewportIsLandscape = true,
                portraitFullscreenChrome = mode.portraitFullscreenChrome,
            )
        )
    }
}
