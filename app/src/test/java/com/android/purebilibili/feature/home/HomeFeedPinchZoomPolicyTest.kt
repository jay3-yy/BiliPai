package com.android.purebilibili.feature.home

import com.android.purebilibili.core.util.WindowWidthSizeClass
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeFeedPinchZoomPolicyTest {

    @Test
    fun resolveHomeFeedPinchColumnBounds_compactScreen() {
        val bounds = resolveHomeFeedPinchColumnBounds(
            widthSizeClass = WindowWidthSizeClass.Compact,
            contentWidthDp = 412,
        )
        assertEquals(1..4, bounds)
    }

    @Test
    fun resolveHomeFeedPinchColumnBounds_narrowCompactScreen() {
        val bounds = resolveHomeFeedPinchColumnBounds(
            widthSizeClass = WindowWidthSizeClass.Compact,
            contentWidthDp = 340,
        )
        assertEquals(1..2, bounds)
    }

    @Test
    fun splitWindowBounds_followWidthEvenOnTabletAndRestoreAfterExpansion() {
        val widths = listOf(840, 379, 299, 220, 0, 300, 380, 840)
        val maxima = listOf(6, 2, 1, 1, 1, 2, 4, 6)
        widths.zip(maxima).forEach { (width, maximum) ->
            assertEquals(maximum, resolveHomeFeedPinchColumnBounds(
                WindowWidthSizeClass.Expanded, width,
            ).last)
        }
    }

    @Test
    fun resolveHomeFeedPinchColumnBounds_expandedTablet() {
        val bounds = resolveHomeFeedPinchColumnBounds(
            widthSizeClass = WindowWidthSizeClass.Expanded,
            contentWidthDp = 1000,
        )
        assertEquals(2..6, bounds)
    }

    @Test
    fun resolveHomeFeedPinchColumnBounds_singleColumnMode() {
        val bounds = resolveHomeFeedPinchColumnBounds(
            widthSizeClass = WindowWidthSizeClass.Compact,
            contentWidthDp = 412,
            displayMode = 1,
        )
        assertEquals(1..1, bounds)
    }

    @Test
    fun calculatePinchStepColumns_zoomInDecreasesColumns() {
        val bounds = 1..4
        val (nextColumns, resetZoom) = calculatePinchStepColumns(
            currentColumns = 2,
            cumulativeZoom = 1.25f,
            bounds = bounds,
        )
        assertEquals(1, nextColumns)
        assertEquals(1.0f, resetZoom)
    }

    @Test
    fun calculatePinchStepColumns_zoomOutIncreasesColumns() {
        val bounds = 1..4
        val (nextColumns, resetZoom) = calculatePinchStepColumns(
            currentColumns = 2,
            cumulativeZoom = 0.80f,
            bounds = bounds,
        )
        assertEquals(3, nextColumns)
        assertEquals(1.0f, resetZoom)
    }

    @Test
    fun calculatePinchStepColumns_subThresholdRetainsState() {
        val bounds = 1..4
        val (nextColumns, retainedZoom) = calculatePinchStepColumns(
            currentColumns = 2,
            cumulativeZoom = 1.10f,
            bounds = bounds,
        )
        assertEquals(2, nextColumns)
        assertEquals(1.10f, retainedZoom)
    }

    @Test
    fun calculatePinchStepColumns_respectsUpperAndLowerBounds() {
        val bounds = 1..4
        val (atMin, _) = calculatePinchStepColumns(
            currentColumns = 1,
            cumulativeZoom = 1.30f,
            bounds = bounds,
        )
        assertEquals(1, atMin)

        val (atMax, _) = calculatePinchStepColumns(
            currentColumns = 4,
            cumulativeZoom = 0.75f,
            bounds = bounds,
        )
        assertEquals(4, atMax)
    }

    @Test
    fun calculatePinchVisualScale_normalZoomFollowsDirectly() {
        val bounds = 1..4
        // 处于 2 列，两指撑开 (放大视图)
        val zoomIn = calculatePinchVisualScale(
            cumulativeZoom = 1.15f,
            currentColumns = 2,
            bounds = bounds,
        )
        assertEquals(1.15f, zoomIn)

        // 处于 2 列，两指捏合 (缩小视图)
        val zoomOut = calculatePinchVisualScale(
            cumulativeZoom = 0.88f,
            currentColumns = 2,
            bounds = bounds,
        )
        assertEquals(0.88f, zoomOut)
    }

    @Test
    fun calculatePinchVisualScale_boundaryAppliesRubberBanding() {
        val bounds = 1..4
        // 已达最小列数 1（卡片最大），向外撑开时施加阻尼，视觉比例不会线性飙升
        val dampedIn = calculatePinchVisualScale(
            cumulativeZoom = 1.40f,
            currentColumns = 1,
            bounds = bounds,
        )
        // 1.0 + (1.4 - 1.0) * 0.25 = 1.10
        assertEquals(1.10f, dampedIn)

        // 已达最大列数 4（网格最紧凑），向内捏合时施加阻尼
        val dampedOut = calculatePinchVisualScale(
            cumulativeZoom = 0.60f,
            currentColumns = 4,
            bounds = bounds,
        )
        // 1.0 - (1.0 - 0.60) * 0.25 = 0.90
        assertEquals(0.90f, dampedOut)
    }

    @Test
    fun resolvePinchAnticipationBlurDp_rampsOnlyBeforeValidStepAndStaysZeroAtBounds() {
        val bounds = 1..4
        // 未到 55% 逼近区间保持绝对清晰。
        assertEquals(0f, resolvePinchAnticipationBlurDp(1.10f, 2, bounds, blurAllowed = true))
        // 临近换档阈值平滑预热，到达阈值达到峰值 3.5dp。
        val mid = resolvePinchAnticipationBlurDp(1.20f, 2, bounds, blurAllowed = true)
        kotlin.test.assertTrue(mid > 0f && mid < PINCH_ANTICIPATION_BLUR_MAX_DP)
        assertEquals(
            PINCH_ANTICIPATION_BLUR_MAX_DP,
            resolvePinchAnticipationBlurDp(PINCH_ZOOM_IN_FACTOR, 2, bounds, blurAllowed = true),
            0.001f,
        )
        // 已在最小/最大列数边界继续拉扯时，不施加无意义的预热模糊。
        assertEquals(0f, resolvePinchAnticipationBlurDp(1.30f, 1, bounds, blurAllowed = true))
        assertEquals(0f, resolvePinchAnticipationBlurDp(0.75f, 4, bounds, blurAllowed = true))
        // 禁止模糊时恒为 0。
        assertEquals(0f, resolvePinchAnticipationBlurDp(PINCH_ZOOM_IN_FACTOR, 2, bounds, blurAllowed = false))
    }

    @Test
    fun resolvePinchCrossfadeFrame_transitionsSmoothlyAndSettlesSharp() {
        val start = resolvePinchCrossfadeFrame(
            progress = 0f,
            expandedCards = true,
            outgoingStartScale = 1.25f,
            blurAllowed = true,
        )
        assertEquals(1f, start.outgoingAlpha, 0.001f)
        assertEquals(1.25f, start.outgoingScale, 0.001f)
        assertEquals(PINCH_ANTICIPATION_BLUR_MAX_DP, start.outgoingBlurDp, 0.001f)
        assertEquals(0.86f, start.incomingScale, 0.001f)
        assertEquals(PINCH_INCOMING_BLUR_MAX_DP, start.incomingBlurDp, 0.001f)

        val mid = resolvePinchCrossfadeFrame(
            progress = 0.35f,
            expandedCards = true,
            outgoingStartScale = 1.25f,
            blurAllowed = true,
        )
        kotlin.test.assertTrue(mid.outgoingAlpha in 0.01f..0.99f)
        kotlin.test.assertTrue(mid.outgoingScale > start.outgoingScale)
        kotlin.test.assertTrue(mid.outgoingBlurDp > start.outgoingBlurDp)
        kotlin.test.assertTrue(mid.incomingScale > start.incomingScale && mid.incomingScale < 1f)
        kotlin.test.assertTrue(mid.incomingBlurDp < start.incomingBlurDp && mid.incomingBlurDp > 0f)

        val end = resolvePinchCrossfadeFrame(
            progress = 1f,
            expandedCards = true,
            outgoingStartScale = 1.25f,
            blurAllowed = true,
        )
        assertEquals(0f, end.outgoingAlpha, 0.001f)
        assertEquals(0f, end.outgoingBlurDp, 0.001f)
        assertEquals(1f, end.incomingScale, 0.001f)
        assertEquals(0f, end.incomingBlurDp, 0.001f)

        // 低模糊预算 / 老系统降级：保留缩放与透明度交接，但零模糊开销。
        val noBlur = resolvePinchCrossfadeFrame(
            progress = 0.35f,
            expandedCards = false,
            outgoingStartScale = 0.80f,
            blurAllowed = false,
        )
        assertEquals(0f, noBlur.outgoingBlurDp, 0.001f)
        assertEquals(0f, noBlur.incomingBlurDp, 0.001f)
        kotlin.test.assertTrue(noBlur.outgoingScale < 0.80f)
        kotlin.test.assertTrue(noBlur.incomingScale > 1.0f && noBlur.incomingScale < 1.14f)
    }
}
