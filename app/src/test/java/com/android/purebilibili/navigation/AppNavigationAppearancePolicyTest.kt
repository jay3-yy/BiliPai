package com.android.purebilibili.navigation

import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.SettingsManager.BottomBarVisibilityMode
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppNavigationAppearancePolicyTest {

    @Test
    fun scrollHideTakesPriorityOverCompactAndAudioMergeWithoutChangingSavedSettings() {
        for (glassEnabled in listOf(false, true)) {
            for (floating in listOf(false, true)) {
                val saved = HomeSettings(
                    androidNativeLiquidGlassEnabled = glassEnabled,
                    isBottomBarFloating = floating,
                    bottomBarScrollCompactEnabled = true,
                    linkedDockMergeOnScrollEnabled = true,
                )
                val effective = resolveBottomBarScrollSettings(saved, BottomBarVisibilityMode.SCROLL_HIDE)
                assertFalse(effective.bottomBarScrollCompactEnabled)
                assertFalse(effective.linkedDockMergeOnScrollEnabled)
                kotlin.test.assertEquals(
                    saved.copy(bottomBarScrollCompactEnabled = false, linkedDockMergeOnScrollEnabled = false),
                    effective,
                )
                assertTrue(saved.bottomBarScrollCompactEnabled)
                assertTrue(saved.linkedDockMergeOnScrollEnabled)
                kotlin.test.assertSame(saved, resolveBottomBarScrollSettings(saved, BottomBarVisibilityMode.ALWAYS_VISIBLE))
            }
        }
    }

    @Test
    fun scrollHideFollowsBothScrollDirectionsWhileFixedModesKeepTheirPriority() {
        assertFalse(resolveBottomBarVisibleForMode(BottomBarVisibilityMode.SCROLL_HIDE, scrollVisible = false))
        assertTrue(resolveBottomBarVisibleForMode(BottomBarVisibilityMode.SCROLL_HIDE, scrollVisible = true))
        for (scrollVisible in listOf(false, true)) {
            assertTrue(resolveBottomBarVisibleForMode(BottomBarVisibilityMode.ALWAYS_VISIBLE, scrollVisible))
            assertFalse(resolveBottomBarVisibleForMode(BottomBarVisibilityMode.ALWAYS_HIDDEN, scrollVisible))
        }
    }

    @Test
    fun fixedVisibilityModesPreserveExistingDockPreferences() {
        for (compact in listOf(false, true)) {
            for (merge in listOf(false, true)) {
                val saved = HomeSettings(bottomBarScrollCompactEnabled = compact, linkedDockMergeOnScrollEnabled = merge)
                kotlin.test.assertSame(saved, resolveBottomBarScrollSettings(saved, BottomBarVisibilityMode.ALWAYS_VISIBLE))
                kotlin.test.assertSame(saved, resolveBottomBarScrollSettings(saved, BottomBarVisibilityMode.ALWAYS_HIDDEN))
            }
        }
    }


    @Test
    fun mapsBottomBarAndTransitionFlagsFromHomeSettings() {
        val appearance = resolveAppNavigationAppearance(
            HomeSettings(
                isBottomBarFloating = false,
                bottomBarLabelMode = 2,
                isBottomBarBlurEnabled = false,
                cardTransitionEnabled = false
            )
        )

        assertFalse(appearance.cardTransitionEnabled)
        assertFalse(appearance.bottomBarBlurEnabled)
        kotlin.test.assertEquals(2, appearance.bottomBarLabelMode)
        assertFalse(appearance.bottomBarFloating)
    }

    @Test
    fun keepsDefaultsWithoutRemovedBackPreviewAppearanceState() {
        val appearance = resolveAppNavigationAppearance(HomeSettings())

        assertTrue(appearance.cardTransitionEnabled)
        assertFalse(appearance.bottomBarBlurEnabled)
        kotlin.test.assertEquals(0, appearance.bottomBarLabelMode)
        assertTrue(appearance.bottomBarFloating)
    }

    @Test
    fun defaultSettings_keepDockedBottomBar() {
        val appearance = resolveAppNavigationAppearance(HomeSettings())

        assertFalse(appearance.bottomBarFloating)
        assertFalse(appearance.bottomBarBlurEnabled)
        kotlin.test.assertEquals(0, appearance.bottomBarLabelMode)
    }

    @Test
    fun explicitSettings_keepDockedBottomBarBlur() {
        val appearance = resolveAppNavigationAppearance(
            homeSettings = HomeSettings(
                isBottomBarFloating = false,
                isBottomBarBlurEnabled = true,
                androidNativeLiquidGlassEnabled = false,
            ),
        )

        assertFalse(appearance.bottomBarFloating)
        assertTrue(appearance.bottomBarBlurEnabled)
    }

    @Test
    fun defaultSettings_disableBottomBarBlur() {
        val appearance = resolveAppNavigationAppearance(HomeSettings())

        assertFalse(appearance.bottomBarBlurEnabled)
    }

    @Test
    fun preservesExplicitBottomBarShellCustomization() {
        val appearance = resolveAppNavigationAppearance(
            homeSettings = HomeSettings(
                isBottomBarFloating = true,
                bottomBarLabelMode = 1,
                isBottomBarBlurEnabled = false
            ),
        )

        assertTrue(appearance.bottomBarFloating)
        assertFalse(appearance.bottomBarBlurEnabled)
        kotlin.test.assertEquals(1, appearance.bottomBarLabelMode)
    }

    @Test
    fun shellDefaults_keepDockedBottomBar() {
        val appearance = resolveAppNavigationAppearance(HomeSettings())

        assertFalse(appearance.bottomBarFloating)
        assertFalse(appearance.bottomBarBlurEnabled)
        kotlin.test.assertEquals(0, appearance.bottomBarLabelMode)
    }

    @Test
    fun bottomBarBackdropCapturesGlobalWallpaperBeforeNavDisplayContent() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt")
        val capturedLayerSource = source
            .substringAfter(".layerBackdrop(bottomBarBackdrop)")
            .substringBefore("// ===== 全局底栏")

        val wallpaperIndex = capturedLayerSource.indexOf("DepthSyncedGlobalHomeWallpaperBackdrop(")
        val navDisplayIndex = capturedLayerSource.indexOf("BiliPaiNavDisplayHost(")

        assertTrue(wallpaperIndex >= 0)
        assertTrue(navDisplayIndex > wallpaperIndex)
        assertTrue(capturedLayerSource.contains("depthProgressProvider"))
        assertTrue(capturedLayerSource.contains("videoCardTransitionClock.depthProgress()"))
        assertTrue(capturedLayerSource.contains("sourceBoundsProvider"))
        assertTrue(capturedLayerSource.contains("navigation3SourceMetadata.sourceBounds"))
        assertFalse(capturedLayerSource.contains("onVideoCardDepthFrame"))
        assertTrue(capturedLayerSource.contains("if (isBottomBarBlurEnabled && mainHazeState != null)"))
        assertTrue(capturedLayerSource.contains("Modifier.hazeSourceCompat(mainHazeState)"))
        assertTrue(source.contains("mainHostTabRoute = currentBottomNavItem.route"))
        assertTrue(source.contains("LocalWallpaperPalette provides"))
        assertTrue(source.contains("WallpaperPaletteStore.loadWallpaperPalette("))
    }

    @Test
    fun appNavigationPassesSkinDecorationAsReadOnlyBottomBarInput() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt")

        assertTrue(source.contains("val uiSkinState by rememberUiSkinState(context)"))
        assertTrue(source.contains("val bottomBarUiSkinDecoration = rememberBottomBarUiSkinDecoration(uiSkinState)"))
        assertTrue(source.contains("uiSkinDecoration = bottomBarUiSkinDecoration"))
        assertFalse(source.contains("uiSkinState.copy("))
        assertFalse(source.contains("bottomBarLiquidGlassPreset = uiSkin"))
        assertFalse(source.contains("isBottomBarLiquidGlassEnabled = uiSkin"))
    }

    @Test
    fun appNavigationUsesNeutralBottomBarPolicyWithoutReadingStyleLocals() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt")

        assertTrue(source.contains("rememberAppBottomBarContentPadding("))
        assertFalse(source.contains("LocalUiPreset"))
        assertFalse(source.contains("LocalAndroidNativeVariant"))
        assertFalse(source.contains("UiPreset"))
        assertFalse(source.contains("AndroidNativeVariant"))
    }

    @Test
    fun appNavigationProvidesGlobalSharedTransitionSwitch() {
        val navigationSource = loadSource("app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt")
        val providerSource = loadSource("app/src/main/java/com/android/purebilibili/core/ui/SharedTransitionProvider.kt")
        val activitySource = loadSource("app/src/main/java/com/android/purebilibili/MainActivity.kt")

        assertTrue(
            navigationSource.contains(
                "SharedTransitionProvider(enabled = sharedVideoCardTransitionEnabled)"
            )
        )
        assertTrue(navigationSource.contains("cardTransitionEnabled && !systemReduceMotion"))
        assertTrue(
            navigationSource.contains(
                "VideoCardTransitionVisualTimeline.REDUCED_MOTION_DURATION_MILLIS"
            )
        )
        assertTrue(providerSource.contains("val sharedTransitionScope = if (enabled) this else null"))
        assertTrue(providerSource.contains("LocalSharedTransitionScope provides sharedTransitionScope"))
        assertTrue(providerSource.contains("LocalSharedTransitionEnabled provides enabled"))
        assertFalse(activitySource.contains("SharedTransitionProvider"))
    }

    @Test
    fun appNavigationReadsVideoTransitionRealtimeBlurSetting() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt")

        assertTrue(source.contains("videoTransitionRealtimeBlurEnabled"))
        assertTrue(source.contains("realtimeBlurEnabledProvider"))
        assertFalse(source.contains("video_source_background_blur"))
        assertFalse(source.contains("RenderEffect.createBlurEffect"))
    }

    @Test
    fun tabletSidebarReservesSpaceWithoutCoveringVideoCards() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt")
        val navigationRow = source
            .substringAfter("Box(modifier = Modifier.fillMaxSize()) {\n            Row(modifier = Modifier.fillMaxSize()) {")
            .substringBefore("// End of navigation content row")

        assertTrue(navigationRow.contains("AnimatedVisibility("))
        assertTrue(navigationRow.contains("FrostedSideBar("))
        assertFalse(navigationRow.contains(".align(Alignment.CenterStart)"))
        assertFalse(navigationRow.contains(".zIndex(2f)"))
    }

    @Test
    fun appNavigationKeepsFlyingEntryAsTheOnlyTransitionPixelOwner() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt")
        val navHostSource = loadSource(
            "app/src/main/java/com/android/purebilibili/navigation3/BiliPaiNavDisplayHost.kt"
        )
        val navHostCall = source
            .substringAfter("BiliPaiNavDisplayHost(")
            .substringBefore(") { key ->")

        assertFalse(source.contains("getVideoTransitionLiveReturnPreviewEnabled"))
        assertFalse(source.contains("videoTransitionLiveReturnPreviewEnabled"))
        assertTrue(navHostCall.contains("preferWholeCardReturn = false"))
        assertTrue(navHostSource.contains("preferWholeCardReturnProvider"))
        assertTrue(navHostSource.contains("preferWholeCardReturn: Boolean = false"))
    }

    @Test
    fun transitionRealtimeBlurDoesNotDependOnRemovedBackgroundScaleSetting() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt")
        val navHostSource = loadSource(
            "app/src/main/java/com/android/purebilibili/navigation3/BiliPaiNavDisplayHost.kt"
        )
        val navHostCall = source
            .substringAfter("BiliPaiNavDisplayHost(")
            .substringBefore(") { key ->")

        assertTrue(
            navHostCall.contains(
                "videoCardDepthEffectEnabled = sharedVideoCardTransitionEnabled"
            )
        )
        assertFalse(navHostCall.contains("videoCardBackgroundSinkEnabled"))
        assertFalse(navHostSource.contains("isBackgroundSinkEnabledProvider ="))
        assertFalse(navHostSource.contains("videoCardBackgroundSinkEnabled"))
        assertTrue(navHostSource.contains("videoCardDepthEffectEnabled"))
    }

    @Test
    fun appNavigationAppearanceDoesNotExposeRemovedBackPreviewState() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/navigation/AppNavigationAppearancePolicy.kt")

        assertFalse(source.contains("Predictive" + "BackAnimationStyle"))
        assertFalse(source.contains("predictive" + "BackAnimationStyle"))
    }

    private fun loadSource(path: String): String {
        val candidates = listOf(
            File(path),
            File("app", path.removePrefix("app/")),
            File(path.removePrefix("app/")),
            File("..", path)
        )
        return candidates.first { it.exists() }.readText()
    }
}
