package com.android.purebilibili.feature.home

import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.home.components.cards.resolveVideoCardCoverCacheKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeCoverRequestPolicyTest {

    @Test
    fun `preload source uses the displayed cover identity and sized URL`() {
        val video = VideoItem(bvid = "BV1cover", pic = "https://i0.hdslb.com/bfs/archive/cover.jpg")
        val spec = HomeCoverRequestSpec(640, 400)
        val source = resolveHomeCoverImageSource(video, false, spec)

        assertEquals("${video.pic}@640w_400h_1c.webp", source.url)
        assertEquals(resolveVideoCardCoverCacheKey(video, false, spec), source.cacheKey)
        assertTrue(source.cacheKey.endsWith("source_640x400"))
    }

    @Test
    fun `changing decode size or quality cannot reuse a differently sized cover`() {
        val video = VideoItem(bvid = "BV1cover", pic = "https://i0.hdslb.com/bfs/archive/cover.jpg")
        val normal = resolveHomeCoverImageSource(video, false, HomeCoverRequestSpec(640, 400))
        val larger = resolveHomeCoverImageSource(video, false, HomeCoverRequestSpec(960, 600))
        val saver = resolveHomeCoverImageSource(video, true, HomeCoverRequestSpec(240, 150))

        assertTrue(normal.cacheKey != larger.cacheKey)
        assertTrue(normal.cacheKey != saver.cacheKey)
        assertTrue(normal.url != larger.url)
        assertTrue(normal.url != saver.url)
    }

    @Test
    fun `normal cover selects a tier sufficient for displayed device pixels`() {
        val spec = resolveHomeCoverRequestSpec(
            cardWidthDp = 180f,
            density = 3f,
            useLowQualityCover = false,
            coverAspectRatio = HOME_FEED_BILIPAI_COVER_ASPECT_RATIO,
        )

        assertEquals(544, spec.widthPx)
        assertEquals(340, spec.heightPx)
        assertEquals("source_544x340", spec.cacheKeySuffix)
    }

    @Test
    fun `narrow columns avoid oversized covers and small resizes share a bucket`() {
        val ratio = HOME_FEED_BILIPAI_COVER_ASPECT_RATIO
        assertEquals(HomeCoverRequestSpec(192, 120), resolveHomeCoverRequestSpec(64f, 3f, false, ratio))
        assertEquals(
            resolveHomeCoverRequestSpec(179f, 3f, false, ratio),
            resolveHomeCoverRequestSpec(180f, 3f, false, ratio),
        )
        assertTrue(resolveHomeCoverRequestSpec(182f, 3f, false, ratio).widthPx >= 546)
    }

    @Test
    fun `large cover clamps to largest tier instead of requesting original`() {
        val spec = resolveHomeCoverRequestSpec(
            cardWidthDp = 600f,
            density = 3f,
            useLowQualityCover = false,
            coverAspectRatio = HOME_FEED_BILIPAI_COVER_ASPECT_RATIO,
        )

        assertEquals(1280, spec.widthPx)
        assertTrue(spec.resolveUrl("https://i0.hdslb.com/bfs/archive/cover.jpg").endsWith("@1280w.webp"))
    }

    @Test
    fun `each frame uses its own decode size and shares the proportional data saver thumbnail`() {
        val url = "https://i0.hdslb.com/bfs/archive/cover.jpg"
        val cases = listOf(
            Triple(HOME_FEED_FULL_COVER_ASPECT_RATIO, 135, false),
            Triple(HOME_FEED_OFFICIAL_COVER_ASPECT_RATIO, 180, true),
            Triple(HOME_FEED_BILIPAI_COVER_ASPECT_RATIO, 150, true),
        )
        val cacheKeys = cases.map { (ratio, height, expectCrop) ->
            val spec = resolveHomeCoverRequestSpec(
                cardWidthDp = 600f,
                density = 4f,
                useLowQualityCover = true,
                coverAspectRatio = ratio,
            )
            assertEquals(
                HomeCoverRequestSpec(
                    widthPx = 240,
                    heightPx = height,
                    preferOfficial43Cover = isOfficialFourByThreeCoverRatio(ratio),
                    crop = expectCrop,
                ),
                spec,
            )
            val expectedUrl = if (expectCrop) {
                "$url@240w_${height}h_1c.webp"
            } else {
                "$url@240w_${height}h.webp"
            }
            assertEquals(expectedUrl, spec.resolveUrl(url))
            spec.cacheKeySuffix
        }
        assertEquals(cases.size, cacheKeys.toSet().size)
    }
}
