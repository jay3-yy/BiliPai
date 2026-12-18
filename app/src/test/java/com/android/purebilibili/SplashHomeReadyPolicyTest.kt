package com.android.purebilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashHomeReadyPolicyTest {

    @Test
    fun holdsSplashOnlyForPlainColdStartIntoHome() {
        assertTrue(
            shouldHoldSplashUntilHomeReady(
                coldStart = true,
                agreementAccepted = true,
                explicitNavigationEntry = false,
            )
        )
    }

    @Test
    fun doesNotHoldSplashOnWarmStartOrExplicitEntryOrBeforeAgreement() {
        assertFalse(
            shouldHoldSplashUntilHomeReady(
                coldStart = false,
                agreementAccepted = true,
                explicitNavigationEntry = false,
            )
        )
        assertFalse(
            shouldHoldSplashUntilHomeReady(
                coldStart = true,
                agreementAccepted = false,
                explicitNavigationEntry = false,
            )
        )
        assertFalse(
            shouldHoldSplashUntilHomeReady(
                coldStart = true,
                agreementAccepted = true,
                explicitNavigationEntry = true,
            )
        )
    }

    @Test
    fun routesHoldToSystemSplashOrCustomWallpaperOverlay() {
        assertTrue(shouldHoldSystemSplashForHome(holdUntilHomeReady = true, customSplashWallpaperActive = false))
        assertFalse(shouldHoldCustomSplashOverlayForHome(holdUntilHomeReady = true, customSplashWallpaperActive = false))

        assertFalse(shouldHoldSystemSplashForHome(holdUntilHomeReady = true, customSplashWallpaperActive = true))
        assertTrue(shouldHoldCustomSplashOverlayForHome(holdUntilHomeReady = true, customSplashWallpaperActive = true))

        assertFalse(shouldHoldSystemSplashForHome(holdUntilHomeReady = false, customSplashWallpaperActive = false))
        assertFalse(shouldHoldCustomSplashOverlayForHome(holdUntilHomeReady = false, customSplashWallpaperActive = true))
    }

    @Test
    fun keepsSystemSplashUntilHomeReadyOrReleased() {
        assertTrue(
            shouldKeepSystemSplashOnScreen(
                holdUntilHomeReady = true,
                homeContentReady = false,
                holdReleased = false,
            )
        )
        assertFalse(
            shouldKeepSystemSplashOnScreen(
                holdUntilHomeReady = true,
                homeContentReady = true,
                holdReleased = false,
            )
        )
        assertFalse(
            shouldKeepSystemSplashOnScreen(
                holdUntilHomeReady = true,
                homeContentReady = false,
                holdReleased = true,
            )
        )
        // 未启用等待时沿用原有首帧即退出的行为。
        assertFalse(
            shouldKeepSystemSplashOnScreen(
                holdUntilHomeReady = false,
                homeContentReady = false,
                holdReleased = false,
            )
        )
    }

    @Test
    fun customOverlayWaitsForSystemSplashExitThenHomeReady() {
        // 系统开屏尚未开始退出：壁纸层不能提前淡出。
        assertTrue(
            shouldKeepCustomSplashOverlayVisible(
                splashExitStarted = false,
                holdUntilHomeReady = true,
                homeContentReady = true,
                holdReleased = false,
            )
        )
        // 系统开屏已退出、首页未就绪：壁纸层继续显示。
        assertTrue(
            shouldKeepCustomSplashOverlayVisible(
                splashExitStarted = true,
                holdUntilHomeReady = true,
                homeContentReady = false,
                holdReleased = false,
            )
        )
        // 首页就绪或超时/退后台放行后淡出。
        assertFalse(
            shouldKeepCustomSplashOverlayVisible(
                splashExitStarted = true,
                holdUntilHomeReady = true,
                homeContentReady = true,
                holdReleased = false,
            )
        )
        assertFalse(
            shouldKeepCustomSplashOverlayVisible(
                splashExitStarted = true,
                holdUntilHomeReady = true,
                homeContentReady = false,
                holdReleased = true,
            )
        )
        // 未启用等待时沿用原有行为：系统开屏一开始退出就淡出。
        assertFalse(
            shouldKeepCustomSplashOverlayVisible(
                splashExitStarted = true,
                holdUntilHomeReady = false,
                homeContentReady = false,
                holdReleased = false,
            )
        )
    }

    @Test
    fun homeReadyTimeoutIsBoundedAndLongEnoughForSlowNetworks() {
        assertEquals(6_000L, splashHomeReadyTimeoutMs())
        assertTrue(splashHomeReadyTimeoutMs() in 3_000L..10_000L)
    }
}
