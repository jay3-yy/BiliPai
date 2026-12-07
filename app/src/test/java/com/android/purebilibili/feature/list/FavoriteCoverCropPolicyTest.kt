package com.android.purebilibili.feature.list

import com.android.purebilibili.data.model.response.FavoriteData
import com.android.purebilibili.data.model.response.FavoriteInfo
import com.android.purebilibili.data.model.response.FavoriteResourceData
import kotlin.test.Test
import kotlin.test.assertEquals

class FavoriteCoverCropPolicyTest {

    @Test
    fun `clampFavoriteCoverCropTransform clamps scale and pan within viewport bounds`() {
        val clamped = clampFavoriteCoverCropTransform(
            transform = FavoriteCoverCropTransform(scale = 0.5f, offsetX = 500f, offsetY = -500f),
            imageWidth = 1000,
            imageHeight = 2000,
            viewportWidth = 320f,
            viewportHeight = 180f,
        )

        assertEquals(1f, clamped.scale)
        assertEquals(0f, clamped.offsetX)
        assertEquals(-230f, clamped.offsetY)
    }

    @Test
    fun `resolveFavoriteCoverCropRect maps portrait top and bottom pan accurately`() {
        val topCrop = resolveFavoriteCoverCropRect(
            transform = FavoriteCoverCropTransform(scale = 1f, offsetX = 0f, offsetY = 230f),
            imageWidth = 1000,
            imageHeight = 2000,
            viewportWidth = 320f,
            viewportHeight = 180f,
        )
        assertEquals(FavoriteCoverCropRect(left = 0, top = 0, width = 1000, height = 563), topCrop)

        val bottomCrop = resolveFavoriteCoverCropRect(
            transform = FavoriteCoverCropTransform(scale = 1f, offsetX = 0f, offsetY = -230f),
            imageWidth = 1000,
            imageHeight = 2000,
            viewportWidth = 320f,
            viewportHeight = 180f,
        )
        assertEquals(FavoriteCoverCropRect(left = 0, top = 1438, width = 1000, height = 562), bottomCrop)
    }

    @Test
    fun `resolveFavoriteCoverCropRect zooms into center when scale is 2x`() {
        val rect = resolveFavoriteCoverCropRect(
            transform = FavoriteCoverCropTransform(scale = 2f, offsetX = 0f, offsetY = 0f),
            imageWidth = 1600,
            imageHeight = 900,
            viewportWidth = 320f,
            viewportHeight = 180f,
        )

        assertEquals(FavoriteCoverCropRect(left = 400, top = 225, width = 800, height = 450), rect)
    }

    @Test
    fun `resolveFavoriteFolderCoverFromResourceData prefers custom folder info cover over newest video cover`() {
        val data = FavoriteResourceData(
            info = FavoriteInfo(cover = "https://i0.hdslb.com/bfs/new_dyn/custom_cover.jpg"),
            medias = listOf(FavoriteData(cover = "https://i0.hdslb.com/bfs/archive/newest_video.jpg")),
        )

        assertEquals(
            "https://i0.hdslb.com/bfs/new_dyn/custom_cover.jpg",
            resolveFavoriteFolderCoverFromResourceData(data),
        )
    }

    @Test
    fun `resolveFavoriteFolderCoverFromResourceData falls back to first media cover when info cover is blank`() {
        val data = FavoriteResourceData(
            info = FavoriteInfo(cover = ""),
            medias = listOf(FavoriteData(cover = "https://i0.hdslb.com/bfs/archive/newest_video.jpg")),
        )

        assertEquals(
            "https://i0.hdslb.com/bfs/archive/newest_video.jpg",
            resolveFavoriteFolderCoverFromResourceData(data),
        )
    }
}
