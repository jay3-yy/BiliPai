package com.android.purebilibili.feature.settings

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.navigation3.BiliPaiNavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsSharedContainerSnapshotRegistryTest {
    @Test
    fun releaseAllClearsCapturedLayersAndDimensionsWhilePreservingSourceGeometry() {
        val origin = SettingsSharedContainerOrigin(
            owner = BiliPaiNavKey.Home,
            color = Color.Black,
            sourceIdentity = "BV1test",
        )
        var layerReleasedCount = 0
        val expectedRect = Rect(12f, 24f, 312f, 224f)
        origin.capturedRectInHost = expectedRect
        origin.capturedSourceLayerWidth = 300f
        origin.capturedSourceLayerHeight = 200f
        origin.releaseCapturedLayer = { layerReleasedCount++ }

        SettingsSharedContainerSnapshotRegistry.register(origin)
        try {
            SettingsSharedContainerSnapshotRegistry.releaseAll()
            assertEquals(1, layerReleasedCount)
            assertNull(origin.capturedSourceLayer)
            assertNull(origin.capturedSourceBitmap)
            assertNull(origin.releaseCapturedLayer)
            assertEquals(0f, origin.capturedSourceLayerWidth, 0f)
            assertEquals(0f, origin.capturedSourceLayerHeight, 0f)
            // 保留来源几何信息，确保回前台后仍可按需重录或平滑返回。
            assertEquals(expectedRect, origin.capturedRectInHost)
        } finally {
            SettingsSharedContainerSnapshotRegistry.unregister(origin)
        }
    }
}
