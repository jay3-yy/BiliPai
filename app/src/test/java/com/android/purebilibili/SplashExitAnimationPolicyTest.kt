package com.android.purebilibili

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashExitAnimationPolicyTest {

    @Test
    fun canAnimateSplashIcon_acceptsStandardSquareSystemIcon() {
        assertTrue(
            canAnimateSplashIcon(
                widthPx = 224,
                heightPx = 224,
                density = 2f,
            )
        )
        assertTrue(
            canAnimateSplashIcon(
                widthPx = 384,
                heightPx = 384,
                density = 2f,
            )
        )
    }

    @Test
    fun canAnimateSplashIcon_rejectsZeroSizedAndOemFullscreenRectangles() {
        assertFalse(
            canAnimateSplashIcon(
                widthPx = 0,
                heightPx = 0,
                density = 2f,
            )
        )
        assertFalse(
            canAnimateSplashIcon(
                widthPx = 700,
                heightPx = 1536,
                density = 2f,
            )
        )
    }

    @Test
    fun allowsCustomSplashOverlayWhenEnabledAndDataPresent() {
        assertTrue(
            shouldShowCustomSplashOverlay(
                customSplashEnabled = true,
                splashUri = "content://splash.jpg"
            )
        )
    }
}
