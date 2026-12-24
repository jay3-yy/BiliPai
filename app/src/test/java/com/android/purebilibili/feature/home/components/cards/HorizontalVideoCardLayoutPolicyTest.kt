package com.android.purebilibili.feature.home.components.cards

import kotlin.test.Test
import kotlin.test.assertEquals

class HorizontalVideoCardLayoutPolicyTest {

    @Test
    fun horizontalCoverStopsGrowingOnWideRows() {
        assertEquals(176f, resolveHorizontalVideoCoverWidthDp(320f), absoluteTolerance = 0.001f)
        assertEquals(220f, resolveHorizontalVideoCoverWidthDp(700f))
        assertEquals(220f, resolveHorizontalVideoCoverWidthDp(1200f))
        assertEquals(220f, resolveHorizontalVideoCoverWidthDp(1920f))
    }

    @Test
    fun coverHeightNeverUsesSubUnityAspect() {
        assertEquals(140f, resolveHorizontalVideoCoverHeightDp(140f, 0.5f))
    }

    @Test
    fun horizontalAspectRatio_followsGlobalRatioUnlessExplicitOverrideIsProvided() {
        assertEquals(16f / 10f, HORIZONTAL_VIDEO_CARD_COVER_ASPECT_RATIO, absoluteTolerance = 0.0001f)
        assertEquals(16f / 10f, resolveHorizontalVideoCardAspectRatio(null, 16f / 10f), absoluteTolerance = 0.0001f)
        assertEquals(16f / 9f, resolveHorizontalVideoCardAspectRatio(null, 16f / 9f), absoluteTolerance = 0.0001f)
        assertEquals(4f / 3f, resolveHorizontalVideoCardAspectRatio(null, 4f / 3f), absoluteTolerance = 0.0001f)
        assertEquals(
            3f / 4f,
            resolveHorizontalVideoCardAspectRatio(3f / 4f, 16f / 10f, allowPortraitCover = true),
            absoluteTolerance = 0.0001f,
        )
        assertEquals(
            HORIZONTAL_VIDEO_CARD_COVER_ASPECT_RATIO,
            resolveHorizontalVideoCardAspectRatio(0.5f, 16f / 10f, allowPortraitCover = false),
            absoluteTolerance = 0.0001f,
        )
    }

    @Test
    fun minimumHeightAccommodatesSelectedCoverAndLargeText() {
        assertEquals(92f, resolveHorizontalVideoCardMinimumHeightDp(1f, 4f / 3f), absoluteTolerance = 0.01f)
        assertEquals(90f, resolveHorizontalVideoCardMinimumHeightDp(1f, 16f / 10f))
        assertEquals(90f, resolveHorizontalVideoCardMinimumHeightDp(1f, 16f / 9f))
        assertEquals(180f, resolveHorizontalVideoCardMinimumHeightDp(2f, 4f / 3f))
    }

    @Test
    fun fourByThreeHorizontalCoverWidthCapsHeightWithoutShrinkingWideRatios() {
        assertEquals(140f, resolvePlainHorizontalVideoCoverWidthDp(390f, 16f / 10f), absoluteTolerance = 0.01f)
        assertEquals(140f, resolvePlainHorizontalVideoCoverWidthDp(390f, 16f / 9f), absoluteTolerance = 0.01f)
        assertEquals(92f * (4f / 3f), resolvePlainHorizontalVideoCoverWidthDp(390f, 4f / 3f), absoluteTolerance = 0.01f)
        assertEquals(220f, resolveHorizontalVideoCoverWidthDp(700f, 16f / 10f), absoluteTolerance = 0.01f)
        assertEquals(138f * (4f / 3f), resolveHorizontalVideoCoverWidthDp(700f, 4f / 3f), absoluteTolerance = 0.01f)
    }

    @Test
    fun nonGridCoverAspectRatio_keepsWideRatiosAndFallsBackFromFourByThree() {
        assertEquals(
            16f / 10f,
            com.android.purebilibili.core.ui.resolveNonGridVideoCardCoverAspectRatio(4f / 3f),
            absoluteTolerance = 0.0001f,
        )
        assertEquals(
            16f / 10f,
            com.android.purebilibili.core.ui.resolveNonGridVideoCardCoverAspectRatio(16f / 10f),
            absoluteTolerance = 0.0001f,
        )
        assertEquals(
            16f / 9f,
            com.android.purebilibili.core.ui.resolveNonGridVideoCardCoverAspectRatio(16f / 9f),
            absoluteTolerance = 0.0001f,
        )
        assertEquals(
            16f / 10f,
            com.android.purebilibili.core.ui.resolveNonGridVideoCardCoverAspectRatio(Float.NaN),
            absoluteTolerance = 0.0001f,
        )
    }
}
