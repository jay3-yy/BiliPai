package com.android.purebilibili.core.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class BiliImageQualityPolicyTest {
    private val image = "https://i0.hdslb.com/bfs/archive/cover.jpg"

    @Test
    fun `normal and saver use distinct quality URLs without changing dimensions`() {
        val sized = "$image@960w_600h_1c.webp"
        assertEquals("$image@960w_600h_1c_100q.webp", BiliImageQualityPolicy.resolveUrl(sized, false))
        assertEquals("$image@960w_600h_1c_10q.webp", BiliImageQualityPolicy.resolveUrl(sized, true))
        assertNotEquals(BiliImageQualityPolicy.resolveUrl(sized, false), BiliImageQualityPolicy.resolveUrl(sized, true))
    }

    @Test
    fun `existing quality is replaced and repeated preparation is idempotent`() {
        val saver = BiliImageQualityPolicy.resolveUrl("$image@640w_400h_80q.webp", true)
        assertEquals("$image@640w_400h_10q.webp", saver)
        assertEquals(saver, BiliImageQualityPolicy.resolveUrl(saver, true))
        assertEquals("$image@640w_400h_100q.webp", BiliImageQualityPolicy.resolveUrl(saver, false))
        assertEquals("$image@640w_400h_100q.webp", BiliImageQualityPolicy.resolveUrl("$image@640w_400h", false))
    }

    @Test
    fun `raw cover and avatar keep their aspect ratio`() {
        assertEquals("$image@100q.webp", BiliImageQualityPolicy.resolveUrl(image, false))
        assertEquals("https://i1.hdslb.com/bfs/face/avatar.jpg@100q.webp",
            BiliImageQualityPolicy.resolveUrl("https://i1.hdslb.com/bfs/face/avatar.jpg", false))
    }

    @Test
    fun `foreign signed animated and local resources remain unchanged`() {
        listOf(
            "https://example.com/image.jpg",
            "https://hdslb.com.example.com/image.jpg",
            "$image?signature=secret",
            "$image@!thumbnail",
            "https://i0.hdslb.com/bfs/face/avatar.gif",
            "https://i0.hdslb.com/bfs/emote/emote.png",
            "https://i0.hdslb.com/bfs/garb/pendant.webp",
            "android.resource://com.android.purebilibili/42",
            "file:///tmp/image.png",
        ).forEach { url ->
            assertEquals(url, BiliImageQualityPolicy.resolveUrl(url, false))
            assertEquals(url, BiliImageQualityPolicy.resolveUrl(url, true))
        }
    }
    @Test
    fun `custom quality replaces existing quality without stacking transforms`() {
        val balanced = BiliImageQualityPolicy.resolveUrl("$image@960w_600h_1c_100q.webp", 70)
        assertEquals("$image@960w_600h_1c_70q.webp", balanced)
        assertEquals(balanced, BiliImageQualityPolicy.resolveUrl(balanced, 70))
        assertEquals("$image@960w_600h_1c_40q.webp", BiliImageQualityPolicy.resolveUrl(balanced, 40))
        assertEquals(image + "@1q.webp", BiliImageQualityPolicy.resolveUrl(image, -1))
        assertEquals(image + "@100q.webp", BiliImageQualityPolicy.resolveUrl(image, 500))
    }

    @Test
    fun `custom preview quality preserves signed foreign and animated resources`() {
        listOf("$image?sign=x", "https://example.com/photo.jpg", "https://i0.hdslb.com/bfs/face/a.gif").forEach {
            assertEquals(it, BiliImageQualityPolicy.resolveUrl(it, 40))
        }
    }
    @Test
    fun `view original overrides preview compression and default keeps source URL`() {
        assertEquals(image, BiliImageQualityPolicy.resolvePreviewUrl(image, 0, false))
        assertEquals(image, BiliImageQualityPolicy.resolvePreviewUrl(image, 40, true))
        assertEquals("$image@40q.webp", BiliImageQualityPolicy.resolvePreviewUrl(image, 40, false))
    }

    @Test
    fun `original image strips CDN transforms but preserves signed and literal at signs`() {
        assertEquals(image, BiliImageQualityPolicy.resolveOriginalUrl("$image@640w_400h_70q.webp"))
        assertEquals(image, BiliImageQualityPolicy.resolveOriginalUrl("$image@640w_!thumbnail"))
        listOf(
            "$image@640w.webp?sign=example",
            "https://example.com/images/cover@2x.jpg",
            "https://i0.hdslb.com/bfs/archive/cover@2x.jpg",
            "https://example.com/image.jpg?author=user@example.com",
        ).forEach { url ->
            assertEquals(url, BiliImageQualityPolicy.resolveOriginalUrl(url))
            assertEquals(url, BiliImageQualityPolicy.resolvePreviewUrl(url, 40, false))
            assertEquals(url, FormatUtils.buildSizedImageUrl(url, width = 480, height = 300))
        }
    }

    @Test
    fun `target width quantizes to CDN bucket without overriding existing width`() {
        assertEquals("$image@480w_80q.webp", BiliImageQualityPolicy.resolveUrl(image, 80, targetWidthPx = 412))
        assertEquals("$image@672w_100q.webp", BiliImageQualityPolicy.resolveUrl(image, 100, targetWidthPx = 540))
        assertEquals("$image@100q.webp", BiliImageQualityPolicy.resolveUrl(image, 100, targetWidthPx = 1440))
        assertEquals(
            "$image@960w_600h_1c_80q.webp",
            BiliImageQualityPolicy.resolveUrl("$image@960w_600h_1c_100q.webp", 80, targetWidthPx = 400),
        )
    }

    @Test
    fun `resolveUrlWithMetadata reports width bucket only when width transform is actually added`() {
        val rawSized = BiliImageQualityPolicy.resolveUrlWithMetadata(image, 100, targetWidthPx = 640)
        assertEquals("$image@672w_100q.webp", rawSized.url)
        assertEquals(672, rawSized.appliedWidthBucket)

        val preSizedCover = BiliImageQualityPolicy.resolveUrlWithMetadata(
            "$image@640w_400h.webp",
            100,
            targetWidthPx = 640,
        )
        assertEquals("$image@640w_400h_100q.webp", preSizedCover.url)
        assertEquals(null, preSizedCover.appliedWidthBucket)

        val signed = BiliImageQualityPolicy.resolveUrlWithMetadata("$image?sign=1", 100, targetWidthPx = 640)
        assertEquals("$image?sign=1", signed.url)
        assertEquals(null, signed.appliedWidthBucket)
    }

    @Test
    fun `cover data saver width cap replaces existing width and applies to raw covers`() {
        val preSizedCover = BiliImageQualityPolicy.resolveUrlWithMetadata(
            "$image@640w_400h_1c_100q.webp",
            10,
            maxWidthPx = BiliImageQualityPolicy.DATA_SAVER_COVER_MAX_WIDTH_PX,
        )
        assertEquals("$image@240w_400h_1c_10q.webp", preSizedCover.url)
        assertEquals(240, preSizedCover.appliedWidthBucket)

        val rawCover = BiliImageQualityPolicy.resolveUrlWithMetadata(
            image,
            10,
            maxWidthPx = BiliImageQualityPolicy.DATA_SAVER_COVER_MAX_WIDTH_PX,
        )
        assertEquals("$image@240w_10q.webp", rawCover.url)
        assertEquals(240, rawCover.appliedWidthBucket)
    }
}
