package com.android.purebilibili.feature.video.ui.pager

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.math.abs

class PortraitCommentPresentationPolicyTest {

    @Test
    fun `video sub reply expansion should stay inside embedded comment sheet`() {
        assertTrue(shouldUseEmbeddedVideoSubReplyPresentation())
    }

    @Test
    fun `video detail should not mount detached sub reply sheet when embedded path is enabled`() {
        assertFalse(shouldShowDetachedVideoSubReplySheet(useEmbeddedPresentation = true))
    }

    @Test
    fun `video detail should route thread detail inside existing comment sheet when embedded path is enabled`() {
        assertTrue(shouldOpenPortraitCommentThreadDetail(useEmbeddedPresentation = true))
    }

    @Test
    fun `portrait thread detail keeps main sheet presentation even if parent sheet flag is false`() {
        assertTrue(
            resolvePortraitCommentHostMainSheetVisible(
                commentSheetVisible = false,
                subReplyVisible = true
            )
        )
    }

    @Test
    fun `inactive portrait page should not inherit shared comment visibility`() {
        val visibility = resolvePortraitCommentSheetVisibility(
            active = false,
            commentSheetVisible = true,
            subReplyVisible = true
        )

        assertFalse(visibility.commentSheetVisible)
        assertFalse(visibility.subReplyVisible)
        assertFalse(
            resolvePortraitCommentHostMainSheetVisible(
                commentSheetVisible = visibility.commentSheetVisible,
                subReplyVisible = visibility.subReplyVisible
            )
        )
    }

    @Test
    fun `active portrait page keeps local comment visibility`() {
        val visibility = resolvePortraitCommentSheetVisibility(
            active = true,
            commentSheetVisible = false,
            subReplyVisible = true
        )

        assertFalse(visibility.commentSheetVisible)
        assertTrue(visibility.subReplyVisible)
        assertTrue(
            resolvePortraitCommentHostMainSheetVisible(
                commentSheetVisible = visibility.commentSheetVisible,
                subReplyVisible = visibility.subReplyVisible
            )
        )
    }

    @Test
    fun `portrait player shrinks while comment sheet is expanded`() {
        assertEquals(0.58f, resolvePortraitCommentExpandedPlayerScale(commentSheetVisible = true), 0.001f)
        assertEquals(1f, resolvePortraitCommentExpandedPlayerScale(commentSheetVisible = false))
        assertTrue(
            abs(
                resolvePortraitCommentExpandedPlayerScale(commentVisibilityProgress = 0.5f) - 0.79f
            ) < 0.001f
        )
    }

    @Test
    fun `up preview fit scale uses available top band instead of fixed 0_58`() {
        // 竖屏满屏视频 + 半屏 0.64 → 顶区 0.36，fit≈0.36*0.92
        val fit = resolvePortraitOverlayExpandedPlayerScale(
            containerHeightPx = 2000,
            containerWidthPx = 1080,
            currentVideoAspect = 0.56f,
            viewportVerticalOffsetPx = 0f,
            fillContainer = true,
            visibleHeightFraction = 0.36f,
            fitToAvailableBand = true,
        )
        assertTrue(fit in 0.32f..0.40f)
        assertTrue(fit < 0.58f)

        // 评论路径：不 fit，仍用固定 0.58
        assertEquals(
            0.58f,
            resolvePortraitOverlayExpandedPlayerScale(
                containerHeightPx = 2000,
                containerWidthPx = 1080,
                currentVideoAspect = 0.56f,
                viewportVerticalOffsetPx = 0f,
                fillContainer = true,
                visibleHeightFraction = 0.36f,
                fitToAvailableBand = false,
            ),
            0.001f,
        )
    }

    @Test
    fun `up preview transform scale is smaller than comment fixed scale for tall sheet`() {
        val up = resolvePortraitCommentPlayerTransform(
            commentVisibilityProgress = 1f,
            containerHeightPx = 2000,
            containerWidthPx = 1080,
            currentVideoAspect = 0.56f,
            fillContainer = true,
            commentSheetHeightFraction = 0.64f,
            fitToAvailableBand = true,
        )
        val comment = resolvePortraitCommentPlayerTransform(
            commentVisibilityProgress = 1f,
            containerHeightPx = 2000,
            containerWidthPx = 1080,
            currentVideoAspect = 0.56f,
            fillContainer = true,
            commentSheetHeightFraction = 0.60f,
            fitToAvailableBand = false,
        )
        assertTrue(up.scale < comment.scale)
        // 顶区可用高度约 0.36*H，缩放后视频不应明显高于该带（允许 8% 顶边留白）
        assertTrue(up.scale * 2000f <= 0.36f * 2000f + 1f)
    }

    @Test
    fun `portrait comment transform aligns player bottom to sheet top`() {
        val collapsed = resolvePortraitCommentPlayerTransform(
            commentVisibilityProgress = 0f,
            containerHeightPx = 1000
        )
        assertEquals(1f, collapsed.scale, 0.001f)
        assertEquals(0f, collapsed.translationYPx)
        assertEquals(1f, collapsed.visibleHeightFraction, 0.001f)
        assertEquals(1f, collapsed.overlayAlpha, 0.001f)
        assertTrue(collapsed.playerGesturesEnabled)

        val half = resolvePortraitCommentPlayerTransform(
            commentVisibilityProgress = 0.5f,
            containerHeightPx = 1000
        )
        assertEquals(0.79f, half.scale, 0.001f)
        assertEquals(-90f, half.translationYPx, 0.001f)
        assertEquals(0.7f, half.visibleHeightFraction, 0.001f)
        assertEquals(0.5f, half.overlayAlpha, 0.001f)
        assertFalse(half.playerGesturesEnabled)

        val expanded = resolvePortraitCommentPlayerTransform(
            commentVisibilityProgress = 1f,
            containerHeightPx = 1000
        )
        assertEquals(0.58f, expanded.scale, 0.001f)
        assertEquals(-180f, expanded.translationYPx, 0.001f)
        assertEquals(0.4f, expanded.visibleHeightFraction, 0.001f)
        assertEquals(0f, expanded.overlayAlpha)
        assertFalse(expanded.playerGesturesEnabled)
    }

    @Test
    fun `portrait comment transform keeps landscape video centered when sheet is collapsed`() {
        val transform = resolvePortraitCommentPlayerTransform(
            commentVisibilityProgress = 0f,
            containerWidthPx = 600,
            containerHeightPx = 1000,
            currentVideoAspect = 16f / 9f,
            viewportVerticalOffsetPx = -48f,
            fillContainer = false
        )

        assertEquals(1f, transform.scale, 0.001f)
        assertEquals(0f, transform.translationYPx, 0.001f)
        assertTrue(transform.playerGesturesEnabled)
    }

    @Test
    fun `portrait comment transform aligns landscape video viewport bottom to sheet top`() {
        val containerWidth = 600
        val containerHeight = 1000
        val videoAspect = 16f / 9f
        val viewportOffsetPx = -48f
        val transform = resolvePortraitCommentPlayerTransform(
            commentVisibilityProgress = 1f,
            containerWidthPx = containerWidth,
            containerHeightPx = containerHeight,
            currentVideoAspect = videoAspect,
            viewportVerticalOffsetPx = viewportOffsetPx,
            fillContainer = false
        )
        val viewportSize = resolvePortraitVideoViewportSize(
            containerWidth = containerWidth,
            containerHeight = containerHeight,
            currentVideoAspect = videoAspect,
            fillContainer = false
        )
        val viewportBottomBeforeTransformPx =
            containerHeight / 2f + viewportOffsetPx + viewportSize.height / 2f
        val viewportBottomAfterTransformPx =
            transform.translationYPx + viewportBottomBeforeTransformPx * transform.scale

        assertEquals(0.58f, transform.scale, 0.001f)
        assertEquals(400f, viewportBottomAfterTransformPx, 0.75f)
        assertTrue(transform.translationYPx > 0f)
    }

    @Test
    fun `portrait comment transform clamps unsafe inputs`() {
        assertEquals(
            1f,
            resolvePortraitCommentPlayerTransform(
                commentVisibilityProgress = -1f,
                containerHeightPx = 1000
            ).scale,
            0.001f
        )
        assertEquals(
            0.58f,
            resolvePortraitCommentPlayerTransform(
                commentVisibilityProgress = 2f,
                containerHeightPx = 1000
            ).scale,
            0.001f
        )
        assertEquals(
            1f,
            resolvePortraitCommentPlayerTransform(
                commentVisibilityProgress = 1f,
                containerHeightPx = 0
            ).scale,
            0.001f
        )
    }

    @Test
    fun `comment drag progress follows sheet offset`() {
        assertEquals(1f, resolvePortraitCommentVisibilityProgress(sheetOffsetPx = 0f, sheetHeightPx = 600f))
        assertEquals(0.5f, resolvePortraitCommentVisibilityProgress(sheetOffsetPx = 300f, sheetHeightPx = 600f))
        assertEquals(0f, resolvePortraitCommentVisibilityProgress(sheetOffsetPx = 900f, sheetHeightPx = 600f))
    }

    @Test
    fun `comment drag dismiss triggers after threshold`() {
        assertFalse(
            shouldDismissPortraitCommentSheetByDrag(
                sheetOffsetPx = 100f,
                sheetHeightPx = 600f
            )
        )
        assertTrue(
            shouldDismissPortraitCommentSheetByDrag(
                sheetOffsetPx = 180f,
                sheetHeightPx = 600f
            )
        )
    }

    @Test
    fun `detached thread detail should stay below the player when top area is reserved`() {
        assertEquals(
            0.55f,
            resolveVideoSubReplySheetMaxHeightFraction(
                screenHeightPx = 1000,
                topReservedPx = 450
            )
        )
    }

    @Test
    fun `embedded thread detail should keep main comment drawer height when no top reserve exists`() {
        assertEquals(
            0.60f,
            resolveVideoSubReplySheetMaxHeightFraction(
                screenHeightPx = 1000,
                topReservedPx = 0
            )
        )
    }
}
