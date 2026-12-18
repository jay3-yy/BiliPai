package com.android.purebilibili.feature.settings

import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.core.plugin.skin.InstalledUiSkinPackage
import com.android.purebilibili.core.plugin.skin.UiSkinAssets
import com.android.purebilibili.core.plugin.skin.UiSkinManifest
import com.android.purebilibili.core.plugin.skin.UiSkinPackagePreview
import com.android.purebilibili.core.plugin.skin.UiSkinSurface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PluginsScreenPolicyTest {

    @Test
    fun capabilityModels_markNetworkAndStorageAsSensitiveAuthorizationItems() {
        val models = resolvePluginCapabilityUiModels(
            setOf(
                PluginCapability.RECOMMENDATION_CANDIDATES,
                PluginCapability.NETWORK,
                PluginCapability.PLUGIN_STORAGE,
                PluginCapability.EXTERNAL_MEDIA_PLAYBACK
            )
        )

        assertTrue(models.first { it.capability == PluginCapability.NETWORK }.requiresExplicitApproval)
        assertTrue(models.first { it.capability == PluginCapability.PLUGIN_STORAGE }.requiresExplicitApproval)
        assertTrue(models.first { it.capability == PluginCapability.EXTERNAL_MEDIA_PLAYBACK }.requiresExplicitApproval)
    }

    @Test
    fun jsonRulePluginType_mapsToHostCapabilities() {
        assertEquals(
            setOf(PluginCapability.RECOMMENDATION_CANDIDATES),
            resolveJsonRulePluginCapabilities("feed")
        )
        assertEquals(
            setOf(PluginCapability.DANMAKU_STREAM, PluginCapability.DANMAKU_MUTATION),
            resolveJsonRulePluginCapabilities("danmaku")
        )
    }

    @Test
    fun uiSkinInstallPreview_preservesManifestTitle() {
        val preview = UiSkinPackagePreview(
            manifest = UiSkinManifest(
                formatVersion = 1,
                skinId = "community.pastel",
                displayName = "收藏馆浅彩风",
                version = "1.0.0",
                apiVersion = 1,
                author = "BiliPai",
                surfaces = setOf(UiSkinSurface.HOME_BOTTOM_BAR),
                assets = UiSkinAssets(bottomBarTrim = "assets/bottom_trim.png"),
                styleSourceName = "KimmyXYC/bilibili-skin",
                styleSourceUrl = "https://github.com/KimmyXYC/bilibili-skin",
                licenseNote = "原创重绘资源，可作为社区包分享",
                communityShareable = true,
                containsOfficialAssets = false
            ),
            packageSha256 = "abcdef",
            assetEntries = emptyList()
        )

        val uiModel = buildUiSkinPackagePreview(preview)

        assertEquals("收藏馆浅彩风", uiModel.title)
    }


    @Test
    fun installedUiSkinPreview_preservesTitleAndDeleteCapability() {
        val installed = InstalledUiSkinPackage(
            manifest = UiSkinManifest(
                formatVersion = 1,
                skinId = "local.bilibili_skin.preview",
                displayName = "预览皮肤",
                version = "1.0.0",
                apiVersion = 1,
                surfaces = setOf(UiSkinSurface.HOME_BOTTOM_BAR, UiSkinSurface.HOME_TOP_CHROME),
                assets = UiSkinAssets(
                    bottomBarTrim = "assets/tail_bg.png",
                    topAtmosphere = "assets/head_bg.jpg"
                ),
                styleSourceName = "KimmyXYC/bilibili-skin",
                licenseNote = "仅本地使用",
                communityShareable = false,
                containsOfficialAssets = true
            ),
            packageSha256 = "abcdef123456",
            packagePath = "/tmp/preview.bpskin",
            installedAtMillis = 1234L,
            assetFiles = mapOf(
                "assets/tail_bg.png" to "/tmp/tail_bg.png",
                "assets/head_bg.jpg" to "/tmp/head_bg.jpg"
            )
        )

        val uiModel = buildInstalledUiSkinPreview(
            installed = installed,
            isActive = true
        )

        assertEquals("预览皮肤", uiModel.title)
        assertTrue(uiModel.canDelete)
    }

    @Test
    fun uiSkinImagePreviewModels_preserveLocalPathsAndVideoClassification() {
        val models = buildUiSkinImagePreviewItems(
            assetFiles = mapOf(
                "assets/tail_bg.png" to "/tmp/tail_bg.png",
                "assets/head_bg.jpg" to "/tmp/head_bg.jpg",
                "assets/head_myself_mp4_bg.mp4" to "/tmp/head_myself_mp4_bg.mp4",
                "assets/tail_icon_pub_btn_bg.png" to "/tmp/tail_icon_pub_btn_bg.png",
                "assets/unknown.png" to "/tmp/unknown.png"
            )
        )

        assertEquals(
            listOf(
                "/tmp/tail_bg.png",
                "/tmp/head_bg.jpg",
                "/tmp/head_myself_mp4_bg.mp4",
                "/tmp/tail_icon_pub_btn_bg.png",
                "/tmp/unknown.png",
            ),
            models.map { it.localPath }
        )
        assertEquals(listOf(false, false, true, false, false), models.map { it.isVideo })
    }

    @Test
    fun resolveInitialPluginCenterTab_defaultsToBuiltinAndRoutesImportLinksToExternal() {
        assertEquals(PluginCenterTab.BUILTIN, resolveInitialPluginCenterTab(null))
        assertEquals(PluginCenterTab.BUILTIN, resolveInitialPluginCenterTab("   "))
        assertEquals(
            PluginCenterTab.EXTERNAL,
            resolveInitialPluginCenterTab("https://example.com/rules.json"),
        )
    }

    @Test
    fun resolvePluginCenterBottomDockWidthDp_scalesForFontAndClampsToNarrowAndWideContainers() {
        assertEquals(236f, resolvePluginCenterBottomDockWidthDp(containerWidthDp = 412f, fontScale = 1f))
        assertEquals(236f, resolvePluginCenterBottomDockWidthDp(containerWidthDp = 840f, fontScale = 1f))
        assertEquals(208f, resolvePluginCenterBottomDockWidthDp(containerWidthDp = 240f, fontScale = 1f))
        assertEquals(150f, resolvePluginCenterBottomDockWidthDp(containerWidthDp = 170f, fontScale = 1f))
        assertTrue(
            resolvePluginCenterBottomDockWidthDp(containerWidthDp = 412f, fontScale = 1.3f) >
                resolvePluginCenterBottomDockWidthDp(containerWidthDp = 412f, fontScale = 1f),
        )
    }

    @Test
    fun resolvePluginCenterBottomContentPaddingDp_clearsHostInsetAndFloatingDock() {
        val standalone = resolvePluginCenterBottomContentPaddingDp(hostBottomInsetDp = 24f, dockHeightDp = 56f)
        val hosted = resolvePluginCenterBottomContentPaddingDp(hostBottomInsetDp = 88f, dockHeightDp = 56f)
        assertEquals(120f, standalone)
        assertEquals(184f, hosted)
        assertTrue(hosted > standalone)
    }

}
