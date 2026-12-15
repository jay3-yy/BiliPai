package com.android.purebilibili.navigation3

import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackAnimationStyle
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackExitDirection
import com.android.purebilibili.navigation3.predictiveback.AOSP_PREDICTIVE_COMMIT_DURATION_MILLIS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BiliPaiPredictiveBackAnimationPolicyTest {
    @Test
    fun relatedHorizontalReturnParksCoverBeforeText() {
        // 横排推荐的实况与封面互补；信息区出现前封面已回到左侧。
        for (step in 0..100) {
            val open = step / 100f
            val overlay = resolveVideoCardLayeredOverlayFrame(open, true, true, true, true, relatedHorizontal = true)
            val alpha = resolveDeterministicSharedContainerAlpha(
                open, returning = true, liveVideoTextureActive = true, relatedHorizontal = true,
            )
            assertEquals(1f, overlay.coverAlpha + alpha.contentAlpha, 0.001f)
            if (overlay.infoAlpha > 0f) {
                assertEquals(0f, overlay.coverHeroExpandProgress, 0.001f)
                assertEquals(1f, overlay.coverAlpha, 0.001f)
            }
        }
        assertTrue(resolveVideoCardLayeredOverlayFrame(0.35f, true, true, true).coverAlpha > 0.5f)
        assertEquals(0f, resolveVideoCardLayeredOverlayFrame(0.4f, true, true, true, true, relatedHorizontal = true).coverAlpha, 0.001f)
    }

    @Test
    fun relatedCoverCanOpenBeforePlayerPreparationOnlyForMatchingVideoAndSource() {
        val parent = BiliPaiNavKey.VideoDetail("BV1")
        val child = BiliPaiNavKey.VideoDetail("BV2", sourceRoute = "video/BV1", coverUrl = "cover")
        val source = "video/BV1:BV2"
        assertTrue(canOpenRelatedVideoWithPreview(child, parent, source))
        assertFalse(canOpenRelatedVideoWithPreview(child, BiliPaiNavKey.MainHost, source))
        assertFalse(canOpenRelatedVideoWithPreview(child, parent, "video/BV1:BV3"))
        assertFalse(canOpenRelatedVideoWithPreview(child.copy(coverUrl = ""), parent, source))
        assertFalse(canOpenRelatedVideoWithPreview(child.copy(fullscreen = true), parent, source))
        assertFalse(canOpenRelatedVideoWithPreview(child.copy(startAudio = true), parent, source))
        assertFalse(canOpenRelatedVideoWithPreview(child.copy(directPortraitEntry = true), parent, source))
    }

    @Test
    fun onlyTheDirectRelatedParentKeepsItsTextureDuringPushAndPop() {
        val first = BiliPaiNavKey.VideoDetail("BV1")
        val second = BiliPaiNavKey.VideoDetail("BV2", sourceRoute = "video/BV1")
        val third = BiliPaiNavKey.VideoDetail("BV3", sourceRoute = "video/BV2")
        assertTrue(retainRelatedParentTexture(first, second, second))
        assertTrue(retainRelatedParentTexture(first, second, first))
        assertFalse(retainRelatedParentTexture(first, second, third))
        assertTrue(retainRelatedParentTexture(second, third, third))
        assertFalse(retainRelatedParentTexture(first, third, third))
    }

    @Test
    fun `aosp predictive release settles without a long post-gesture tail`() {
        assertTrue(AOSP_PREDICTIVE_COMMIT_DURATION_MILLIS <= 250)
    }

    @Test
    fun `all transition storage values are stable`() {
        assertEquals(
            listOf(
                "none", "aosp", "miuix", "scale", "bilipai_classic",
                "fade", "right_to_left", "left_to_right", "up_to_down", "down_to_up",
                "right_to_left_fade", "left_to_right_fade", "zoom", "circular_reveal", "ios",
                "fade_in", "size", "shared_axis", "no_transition",
            ),
            BiliPaiPredictiveBackAnimationStyle.entries.map { it.storageValue },
        )
    }

    @Test
    fun `saved transition styles round trip without changing existing choices`() {
        BiliPaiPredictiveBackAnimationStyle.entries.forEach { style ->
            assertEquals(style, BiliPaiPredictiveBackAnimationStyle.fromStorageValue(style.storageValue))
        }
    }

    @Test
    fun `legacy and unknown transition values migrate to miuix`() {
        assertEquals(
            BiliPaiPredictiveBackAnimationStyle.MIUIX,
            BiliPaiPredictiveBackAnimationStyle.fromStorageValue("default"),
        )
        assertEquals(
            BiliPaiPredictiveBackAnimationStyle.CLASSIC,
            BiliPaiPredictiveBackAnimationStyle.fromStorageValue("classic"),
        )
        assertEquals(
            BiliPaiPredictiveBackAnimationStyle.MIUIX,
            BiliPaiPredictiveBackAnimationStyle.fromStorageValue("unknown"),
        )
    }

    @Test
    fun `scale exit direction defaults to always right`() {
        assertEquals(
            BiliPaiPredictiveBackExitDirection.ALWAYS_RIGHT,
            BiliPaiPredictiveBackExitDirection.fromStorageValue(null),
        )
    }

    @Test
    fun `related parent keeps its live surface bound while child playback stays separate`() {
        val parent = BiliPaiNavKey.VideoDetail(
            bvid = "BV_PARENT",
            sourceRoute = "home",
        )
        val child = BiliPaiNavKey.VideoDetail(
            bvid = "BV_CHILD",
            sourceRoute = "video/BV_PARENT",
        )

        assertTrue(
            shouldBindVideoDetailBackPreviewPlayer(
                currentKey = child,
                previewKey = parent,
            )
        )
        assertFalse(
            shouldBindVideoDetailBackPreviewPlayer(
                currentKey = BiliPaiNavKey.VideoDetail(
                    bvid = "BV_OTHER",
                    sourceRoute = "home",
                ),
                previewKey = parent,
            )
        )
    }

    @Test
    fun `committed related return activates retained parent playback before pop`() {
        val parent = BiliPaiNavKey.VideoDetail(bvid = "BV_PARENT")
        val child = BiliPaiNavKey.VideoDetail(
            bvid = "BV_CHILD",
            sourceRoute = "video/BV_PARENT",
        )

        assertFalse(
            shouldActivateVideoDetailPlaybackSession(
                currentKey = child,
                detailKey = parent,
                isImmediateBackPreview = true,
                activateBackPreviewPlayback = false,
            )
        )
        assertTrue(
            shouldActivateVideoDetailPlaybackSession(
                currentKey = child,
                detailKey = parent,
                isImmediateBackPreview = true,
                activateBackPreviewPlayback = true,
            )
        )
    }

    @Test
    fun `non-video child keeps covered video preview silent`() {
        val coveredVideo = BiliPaiNavKey.VideoDetail(bvid = "BV_COVERED")

        assertFalse(
            shouldActivateVideoDetailPlaybackSession(
                currentKey = BiliPaiNavKey.Search(),
                detailKey = coveredVideo,
                isImmediateBackPreview = true,
                activateBackPreviewPlayback = false,
            )
        )
        assertFalse(
            shouldActivateVideoDetailPlaybackSession(
                currentKey = BiliPaiNavKey.Search(),
                detailKey = coveredVideo,
                isImmediateBackPreview = true,
                activateBackPreviewPlayback = true,
            )
        )
    }

    @Test
    fun `audio mode keeps its source video playback session warm behind the cover`() {
        val coveredVideo = BiliPaiNavKey.VideoDetail(bvid = "BV_AUDIO_SOURCE")

        assertTrue(
            shouldActivateVideoDetailPlaybackSession(
                currentKey = BiliPaiNavKey.AudioMode(sourceBvid = "BV_AUDIO_SOURCE"),
                detailKey = coveredVideo,
                isImmediateBackPreview = true,
            )
        )
        assertFalse(
            shouldActivateVideoDetailPlaybackSession(
                currentKey = BiliPaiNavKey.AudioMode(sourceBvid = "BV_OTHER"),
                detailKey = coveredVideo,
                isImmediateBackPreview = true,
            )
        )
    }
}
