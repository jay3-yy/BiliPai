package com.android.purebilibili.core.plugin.skin


import com.android.purebilibili.core.store.HomeSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UiSkinActivationPolicyTest {

    @Test
    fun defaultSelection_keepsSkinDisabled() {
        val state = resolveUiSkinState(
            selection = UiSkinSelection(),
            installedSkins = emptyList()
        )

        assertFalse(state.enabled)
        assertNull(state.activeSkin)
    }

    @Test
    fun enabledSelectionActivatesOnlyMatchingInstalledSkin() {
        val installed = installedSkin(
            skinId = "local.bilibili_skin.winter_cloud",
            packageSha256 = "1111111111111111111111111111111111111111111111111111111111111111",
            version = "1.0.0"
        )

        val state = resolveUiSkinState(
            selection = UiSkinSelection(
                enabled = true,
                selectedSkinId = installed.skinId
            ),
            installedSkins = listOf(installed)
        )

        assertTrue(state.enabled)
        assertEquals(installed.skinId, state.activeSkin?.skinId)
    }

    @Test
    fun enabledSelectionPrefersInstallIdWhenSameSkinIdHasMultiplePackages() {
        val first = installedSkin(
            skinId = "local.bilibili_skin.local_package",
            packageSha256 = "1111111111111111111111111111111111111111111111111111111111111111",
            version = "1.0.0"
        )
        val second = installedSkin(
            skinId = "local.bilibili_skin.local_package",
            packageSha256 = "2222222222222222222222222222222222222222222222222222222222222222",
            version = "1.0.1"
        )

        val state = resolveUiSkinState(
            selection = UiSkinSelection(
                enabled = true,
                selectedSkinId = first.skinId,
                selectedInstallId = second.installId
            ),
            installedSkins = listOf(first, second)
        )

        assertTrue(state.enabled)
        assertEquals(second.installId, state.activeSkin?.installId)
        assertEquals("1.0.1", state.activeSkin?.manifest?.version)
    }

    @Test
    fun legacySkinIdSelectionStillActivatesFirstMatchingInstalledSkin() {
        val first = installedSkin(
            skinId = "local.bilibili_skin.local_package",
            packageSha256 = "1111111111111111111111111111111111111111111111111111111111111111",
            version = "1.0.0"
        )
        val second = installedSkin(
            skinId = "local.bilibili_skin.local_package",
            packageSha256 = "2222222222222222222222222222222222222222222222222222222222222222",
            version = "1.0.1"
        )

        val state = resolveUiSkinState(
            selection = UiSkinSelection(
                enabled = true,
                selectedSkinId = first.skinId
            ),
            installedSkins = listOf(first, second)
        )

        assertTrue(state.enabled)
        assertEquals(first.installId, state.activeSkin?.installId)
    }

    @Test
    fun missingSelectedSkinFallsBackToNoActiveSkin() {
        val state = resolveUiSkinState(
            selection = UiSkinSelection(enabled = true, selectedSkinId = "missing"),
            installedSkins = emptyList()
        )

        assertFalse(state.enabled)
        assertNull(state.activeSkin)
    }

    @Test
    fun activeBottomAndTopSkinTemporarilyRestrictsConflictingHomeSettings() {
        val installed = installedSkin(
            skinId = "local.bilibili_skin.winter_cloud",
            packageSha256 = "1111111111111111111111111111111111111111111111111111111111111111",
            version = "1.0.0",
            surfaces = setOf(
                UiSkinSurface.HOME_BOTTOM_BAR,
                UiSkinSurface.HOME_TOP_CHROME,
                UiSkinSurface.HOME_DRAWER,
                UiSkinSurface.DYNAMIC_PUBLISH,
                UiSkinSurface.COMMENT_CARD,
            )
        )
        val homeSettings = HomeSettings(
            isBottomBarFloating = true,
            isBottomBarBlurEnabled = true,
            isBottomBarLiquidGlassEnabled = true,
            isHeaderBlurEnabled = true,
            headerBlurMode = com.android.purebilibili.core.store.HomeHeaderBlurMode.ALWAYS_ON,
            isTopBarLiquidGlassEnabled = true,
            isHomeSearchLiquidGlassEnabled = true,
            androidNativeLiquidGlassEnabled = true,
        )
        val state = resolveUiSkinState(
            selection = UiSkinSelection(
                enabled = true,
                selectedSkinId = installed.skinId
            ),
            installedSkins = listOf(installed)
        )

        // Legacy retired surfaces are filtered out at activation time
        assertFalse(state.isSurfaceEnabled(UiSkinSurface.HOME_DRAWER))
        assertFalse(state.isSurfaceEnabled(UiSkinSurface.DYNAMIC_PUBLISH))
        assertFalse(state.isSurfaceEnabled(UiSkinSurface.COMMENT_CARD))
        assertTrue(state.isSurfaceEnabled(UiSkinSurface.HOME_BOTTOM_BAR))
        assertTrue(state.isSurfaceEnabled(UiSkinSurface.HOME_TOP_CHROME))

        val resolved = resolveUiSkinHomeSettings(
            homeSettings = homeSettings,
            uiSkinState = state
        )

        assertFalse(resolved.isBottomBarFloating)
        assertFalse(resolved.isBottomBarBlurEnabled)
        assertFalse(resolved.isBottomBarLiquidGlassEnabled)
        assertFalse(resolved.isHeaderBlurEnabled)
        assertEquals(com.android.purebilibili.core.store.HomeHeaderBlurMode.ALWAYS_OFF, resolved.headerBlurMode)
        assertFalse(resolved.isTopBarLiquidGlassEnabled)
        assertFalse(resolved.isHomeSearchLiquidGlassEnabled)
        assertFalse(resolved.bottomDockGlassEnabled)
        assertFalse(resolved.homeTopGlassEnabled)
        assertFalse(resolved.homeSearchGlassEnabled)
        // Non-conflicting glass scenes remain untouched
        assertTrue(resolved.liquidGlassScenes.isEnabled(com.android.purebilibili.core.ui.AppLiquidGlassScene.COMMENT_BAR))
        assertTrue(resolved.liquidGlassScenes.isEnabled(com.android.purebilibili.core.ui.AppLiquidGlassScene.PLAYER_CONTROLS))

        // Disabling the skin restores original HomeSettings completely
        val disabledState = resolveUiSkinState(
            selection = UiSkinSelection(enabled = false),
            installedSkins = listOf(installed)
        )
        assertEquals(homeSettings, resolveUiSkinHomeSettings(homeSettings, disabledState))
    }

    @Test
    fun clipboardJsonImportRejectsPlainNonJsonText() {
        val result = UiSkinImportPackageResolver.resolveFromJsonText("not a json string")
        assertTrue(result.isFailure)
    }

    @Test
    fun colorOnlyThemeJsonImportsIntoValidBpskinWithoutPackageUrl() {
        val jsonText = """
            {
              "name": "樱花配色",
              "accent": "#FB7299",
              "darkAccent": "#FF8FB1",
              "topColor": "#FFF0F5",
              "bottomColor": "#FFE4EE",
              "colorMode": "light"
            }
        """.trimIndent()

        val resolved = UiSkinImportPackageResolver.resolveFromJsonText(jsonText).getOrThrow()
        val preview = UiSkinPackageReader.preview(resolved.packageBytes).getOrThrow()

        assertEquals("樱花配色", preview.manifest.displayName)
        assertTrue(preview.assetEntries.isEmpty())
        assertEquals("#FB7299", preview.manifest.colors.bottomBarSelectedTint)
        assertEquals("#FF8FB1", preview.manifest.colors.bottomBarSelectedDarkTint)
        assertEquals("#FFF0F5", preview.manifest.colors.topAtmosphereTint)
        assertEquals("#FFE4EE", preview.manifest.colors.bottomBarTrimTint)
        assertTrue(preview.manifest.communityShareable)
        assertFalse(preview.manifest.containsOfficialAssets)
    }

    @Test
    fun activeSkinAccentColorTakesOverAndRestoresWhenDisabled() {
        val installed = InstalledUiSkinPackage(
            manifest = UiSkinManifest(
                formatVersion = 1,
                skinId = "local.color_skin.sakura",
                displayName = "樱花配色",
                version = "1.0.0",
                apiVersion = 1,
                surfaces = setOf(UiSkinSurface.HOME_TOP_CHROME, UiSkinSurface.HOME_BOTTOM_BAR),
                colors = UiSkinColorTokens(
                    bottomBarSelectedTint = "#fb7299",
                    bottomBarSelectedDarkTint = "#ff8fb1",
                ),
            ),
            packageSha256 = "3333333333333333333333333333333333333333333333333333333333333333",
            packagePath = "/tmp/sakura.bpskin",
            installedAtMillis = 1L,
        )

        val activeState = resolveUiSkinState(
            selection = UiSkinSelection(enabled = true, selectedSkinId = installed.skinId),
            installedSkins = listOf(installed),
        )
        assertEquals("#FB7299", resolveUiSkinAccentColorHex(activeState, darkTheme = false))
        assertEquals("#FF8FB1", resolveUiSkinAccentColorHex(activeState, darkTheme = true))
        assertTrue(resolveUiSkinSettingRestrictions(activeState).restrictAccentColor)

        val disabledState = resolveUiSkinState(
            selection = UiSkinSelection(enabled = false),
            installedSkins = listOf(installed),
        )
        assertNull(resolveUiSkinAccentColorHex(disabledState, darkTheme = false))
        assertFalse(resolveUiSkinSettingRestrictions(disabledState).restrictAccentColor)
    }

    @Test
    fun accountSkinSyncParserExtractsEquippedPayloadAndRejectsEmptyOrError() {
        val equippedJson = """
            {
              "code": 0,
              "message": "0",
              "data": {
                "item": {
                  "item_id": 12345,
                  "name": "大会员专属装扮",
                  "properties": {
                    "color": "#FB7299",
                    "tail_color": "#FB7299"
                  }
                }
              }
            }
        """.trimIndent()
        val extracted = BilibiliAccountSkinSync.extractEquippedSkinJsonBytes(equippedJson).getOrThrow()
        val resolved = UiSkinImportPackageResolver.resolve(extracted).getOrThrow()
        val preview = UiSkinPackageReader.preview(resolved.packageBytes).getOrThrow()
        assertEquals("大会员专属装扮", preview.manifest.displayName)

        val unequipped = """{"code": 0, "message": "0", "data": {}}"""
        assertTrue(BilibiliAccountSkinSync.extractEquippedSkinJsonBytes(unequipped).isFailure)

        val apiError = """{"code": -101, "message": "账号未登录"}"""
        assertTrue(BilibiliAccountSkinSync.extractEquippedSkinJsonBytes(apiError).isFailure)
    }

    private fun installedSkin(
        skinId: String,
        packageSha256: String,
        version: String,
        surfaces: Set<UiSkinSurface> = setOf(UiSkinSurface.HOME_BOTTOM_BAR),
    ): InstalledUiSkinPackage {
        return InstalledUiSkinPackage(
            manifest = UiSkinManifest(
                formatVersion = 1,
                skinId = skinId,
                displayName = "本地装扮资源包",
                version = version,
                apiVersion = 1,
                surfaces = surfaces
            ),
            packageSha256 = packageSha256,
            packagePath = "/tmp/$packageSha256.bpskin",
            installedAtMillis = 1L
        )
    }
}
