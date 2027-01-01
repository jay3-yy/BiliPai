package com.android.purebilibili.feature.video.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LargeScreenVideoReturnPolicyTest {
    @Test
    fun sidePaneDragExpandsOnlyThePlayerViewportAtTheFingerProgress() {
        assertEquals(1200, resolveLargeScreenSidePanelRevealWidthPx(900, 1500, 0.5f))
        assertEquals(900, resolveLargeScreenSidePanelRevealWidthPx(900, 1500, 0f))
        assertEquals(1500, resolveLargeScreenSidePanelRevealWidthPx(900, 1500, 1f))
    }

    @Test
    fun openingStartsAtSourceAndReleasesIntoDetailViewport() {
        assertEquals(1f, progress(VideoCardTransitionBackgroundPhase.OPENING, depth = 0f))
        assertEquals(0f, progress(VideoCardTransitionBackgroundPhase.OPENING, depth = 1f))
    }

    @Test
    fun horizontalMediaUsesTheSameHandoffAsSourceInformation() {
        assertEquals(0.4f, resolveLargeScreenVideoReturnMediaProgress(
            hasLandingGeometry = true,
            phase = VideoCardTransitionBackgroundPhase.RETURNING,
            isReturning = true,
            isCommittedReturn = false,
            depth = 0.5f,
            sourceLayout = VideoCardSourceLayout.SIDE_BY_SIDE,
            sourceChromeAlpha = 0.4f,
        ))
    }

    @Test
    fun compactBarReachesItsGeometryBeforeTextAndControlsAppear() {
        val mediaProgress = resolveLargeScreenVideoReturnMediaProgress(
            hasLandingGeometry = true,
            phase = VideoCardTransitionBackgroundPhase.RETURNING,
            isReturning = true,
            isCommittedReturn = true,
            depth = 0.18f,
            sourceLayout = VideoCardSourceLayout.SIDE_BY_SIDE,
            sourceChromeAlpha = 0f,
            isNowPlayingBar = true,
        )
        assertEquals(1f, mediaProgress, 0.0001f)
    }

    @Test
    fun cancelledReturnRestoresTheDetailViewport() {
        val returning = progress(VideoCardTransitionBackgroundPhase.RETURNING, returning = true, depth = 0f)
        assertTrue(returning > 0f)
        assertEquals(0f, progress(VideoCardTransitionBackgroundPhase.HELD))
        assertFalse(shouldHideLargeScreenVideoAfterReturn(false, VideoCardTransitionBackgroundPhase.IDLE))
    }

    @Test
    fun committedReturnKeepsLandingGeometryAndYieldsDrawingToList() {
        assertEquals(1f, progress(VideoCardTransitionBackgroundPhase.IDLE, committed = true))
        assertTrue(shouldHideLargeScreenVideoAfterReturn(true, VideoCardTransitionBackgroundPhase.IDLE))
        assertFalse(shouldHideLargeScreenVideoAfterReturn(true, VideoCardTransitionBackgroundPhase.RETURNING))
    }

    @Test
    fun missingSourceGeometryLeavesPlayerUntouched() {
        assertEquals(0f, resolveLargeScreenVideoReturnMediaProgress(
            hasLandingGeometry = false,
            phase = VideoCardTransitionBackgroundPhase.RETURNING,
            isReturning = true,
            isCommittedReturn = true,
            depth = 0f,
            sourceLayout = VideoCardSourceLayout.SIDE_BY_SIDE,
        ))
    }

    @Test
    fun inWindowFullscreenEnterAndExitMatchActualInlineAndWindowBounds() {
        val windowSize = Size(1280f, 800f)
        val inlineBounds = Rect(0f, 40f, 800f, 490f)

        val enterStart = resolveLargeScreenFullscreenEnterFrame(
            inlineBounds = inlineBounds,
            windowSize = windowSize,
            progress = 0f,
            reducedMotion = false,
            videoAspect = 16f / 9f,
        )
        assertEquals(800f / 1280f, enterStart.scaleX, 0.001f)
        assertEquals(enterStart.scaleX, enterStart.scaleY, 0.0001f)
        assertEquals(inlineBounds.center.x - 640f, enterStart.translationXPx, 0.001f)
        assertEquals(inlineBounds.center.y - 400f, enterStart.translationYPx, 0.001f)
        assertEquals(0f, enterStart.cornerRadiusDp, 0.001f)
        assertTrue(enterStart.clip)
        val clipRect = requireNotNull(enterStart.clipRect)
        // 验证经 TransformOrigin.Center 缩放与平移后，裁切视口四角严格对齐内联槽位，不发生象限漂移。
        val screenLeft = 640f + (clipRect.left - 640f) * enterStart.scaleX + enterStart.translationXPx
        val screenTop = 400f + (clipRect.top - 400f) * enterStart.scaleY + enterStart.translationYPx
        val screenRight = 640f + (clipRect.right - 640f) * enterStart.scaleX + enterStart.translationXPx
        val screenBottom = 400f + (clipRect.bottom - 400f) * enterStart.scaleY + enterStart.translationYPx
        assertEquals(inlineBounds.left, screenLeft, 0.5f)
        assertEquals(inlineBounds.top, screenTop, 0.5f)
        assertEquals(inlineBounds.right, screenRight, 0.5f)
        assertEquals(inlineBounds.bottom, screenBottom, 0.5f)

        val enterEnd = resolveLargeScreenFullscreenEnterFrame(
            inlineBounds = inlineBounds,
            windowSize = windowSize,
            progress = 1f,
            reducedMotion = false,
            videoAspect = 16f / 9f,
        )
        assertEquals(LargeScreenFullscreenLayerFrame.Identity, enterEnd)
        assertEquals(
            LargeScreenFullscreenLayerFrame.Identity,
            resolveLargeScreenFullscreenEnterFrame(inlineBounds, windowSize, 0.3f, reducedMotion = true),
        )

        val exitStart = resolveLargeScreenFullscreenExitFrame(
            inlineBounds = inlineBounds,
            windowSize = windowSize,
            progress = 0f,
            reducedMotion = false,
            videoAspect = 16f / 9f,
        )
        assertEquals(1280f / 800f, exitStart.scaleX, 0.001f)
        assertEquals(exitStart.scaleX, exitStart.scaleY, 0.0001f)
        assertEquals(windowSize.width, inlineBounds.width * exitStart.scaleX, 0.001f)
        assertEquals(640f - inlineBounds.center.x, exitStart.translationXPx, 0.001f)
        assertEquals(400f - inlineBounds.center.y, exitStart.translationYPx, 0.001f)
        assertEquals(
            LargeScreenFullscreenLayerFrame.Identity,
            resolveLargeScreenFullscreenExitFrame(inlineBounds, windowSize, 1f, reducedMotion = false),
        )

        assertEquals(
            0f,
            resolveLargeScreenFullscreenExitChromeAlpha(
                LargeScreenFullscreenMorphDirection.Exiting,
                progress = 0.2f,
                reducedMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            1f,
            resolveLargeScreenFullscreenExitChromeAlpha(
                LargeScreenFullscreenMorphDirection.Exiting,
                progress = 1f,
                reducedMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            1f,
            resolveLargeScreenFullscreenExitChromeAlpha(
                LargeScreenFullscreenMorphDirection.Entering,
                progress = 0f,
                reducedMotion = false,
            ),
            0.001f,
        )
    }

    @Test
    fun rapidFullscreenTogglesRestartInsteadOfReusingStaleAnimationDirection() {
        fun phase(
            currentFullscreen: Boolean,
            previousFullscreen: Boolean,
            direction: LargeScreenFullscreenMorphDirection,
            targetFullscreen: Boolean,
        ) = resolveLargeScreenFullscreenLayerPhase(
            transitionEnabled = true,
            surfaceTransformSupported = true,
            reducedMotion = false,
            currentFullscreen = currentFullscreen,
            previousFullscreen = previousFullscreen,
            direction = direction,
            targetFullscreen = targetFullscreen,
        )

        assertEquals(
            LargeScreenFullscreenLayerPhase.Start,
            phase(
                currentFullscreen = true,
                previousFullscreen = false,
                direction = LargeScreenFullscreenMorphDirection.None,
                targetFullscreen = true,
            ),
        )
        assertEquals(
            LargeScreenFullscreenLayerPhase.Start,
            phase(
                currentFullscreen = false,
                previousFullscreen = true,
                direction = LargeScreenFullscreenMorphDirection.Entering,
                targetFullscreen = false,
            ),
        )
        assertEquals(
            LargeScreenFullscreenLayerPhase.Start,
            phase(
                currentFullscreen = true,
                previousFullscreen = false,
                direction = LargeScreenFullscreenMorphDirection.Exiting,
                targetFullscreen = true,
            ),
        )
        assertEquals(
            LargeScreenFullscreenLayerPhase.Animated,
            phase(
                currentFullscreen = true,
                previousFullscreen = true,
                direction = LargeScreenFullscreenMorphDirection.Entering,
                targetFullscreen = true,
            ),
        )
        assertEquals(
            LargeScreenFullscreenLayerPhase.Identity,
            phase(
                currentFullscreen = true,
                previousFullscreen = true,
                direction = LargeScreenFullscreenMorphDirection.None,
                targetFullscreen = true,
            ),
        )
    }

    @Test
    fun enteringFullscreenKeepsInlineTreeActiveUntilSettledAndDoesNotTriggerExitChromeFade() {
        val state = LargeScreenInWindowFullscreenMotionState(
            progress = Animatable(1f),
            initialReducedMotion = false,
        ).apply {
            transitionEnabled = true
            surfaceTransformSupported = true
            previousFullscreen = false
            currentFullscreen = true
            direction = LargeScreenFullscreenMorphDirection.None
        }

        // 进全屏第 1 帧（LaunchedEffect 尚未更新 direction）：底层内联树不得挂起，也不得触发退场隐去或黑幕。
        assertFalse(state.shouldSuspendInlineTree(fullscreenHostMounted = true))
        assertEquals(1f, state.exitChromeAlpha(), 0.0001f)
        assertEquals(0f, state.exitBackdropAlpha(), 0.0001f)
        assertTrue(state.isEnteringOrPendingEnter())
        assertFalse(state.isExitingOrPendingExit())

        // 进全屏动画进行中：底层内联树保持可见且 chrome alpha 为 1，防止露出整屏纯白底色。
        state.previousFullscreen = true
        state.direction = LargeScreenFullscreenMorphDirection.Entering
        assertFalse(state.shouldSuspendInlineTree(fullscreenHostMounted = true))
        assertEquals(1f, state.exitChromeAlpha(), 0.0001f)
        assertEquals(0f, state.exitBackdropAlpha(), 0.0001f)
        assertFalse(state.isExitingOrPendingExit())

        // 进全屏动画结束后：挂起底层内联树测量与绘制。
        state.direction = LargeScreenFullscreenMorphDirection.None
        assertTrue(state.shouldSuspendInlineTree(fullscreenHostMounted = true))
        assertEquals(0f, state.exitBackdropAlpha(), 0.0001f)
        assertFalse(state.isEnteringOrPendingEnter())

        // 退出全屏第 1 帧：立刻解除挂起、纯黑剧场幕布满铺无缝承接黑边，并让侧栏与状态栏 chrome 从 0 淡入。
        state.currentFullscreen = false
        assertFalse(state.shouldSuspendInlineTree(fullscreenHostMounted = false))
        assertEquals(0f, state.exitChromeAlpha(), 0.0001f)
        assertEquals(1f, state.exitBackdropAlpha(), 0.0001f)
        assertTrue(state.isExitingOrPendingExit())

        // 退出动画中段与结束：纯黑幕布随进度平滑淡出。
        assertEquals(
            0.5f,
            resolveLargeScreenFullscreenExitBackdropAlpha(
                direction = LargeScreenFullscreenMorphDirection.Exiting,
                progress = 0.5f,
                reducedMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            0f,
            resolveLargeScreenFullscreenExitBackdropAlpha(
                direction = LargeScreenFullscreenMorphDirection.Exiting,
                progress = 1f,
                reducedMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            0f,
            resolveLargeScreenFullscreenExitBackdropAlpha(
                direction = LargeScreenFullscreenMorphDirection.Exiting,
                progress = 0.3f,
                reducedMotion = true,
            ),
            0.001f,
        )
    }

    @Test
    fun reducedMotionAndUnsupportedSurfaceSuspendInlineTreeImmediatelyOnFullscreen() {
        assertTrue(
            shouldSuspendInlineTreeForLargeScreenFullscreen(
                fullscreenHostMounted = true,
                isFullscreenMode = true,
                transitionEnabled = true,
                surfaceTransformSupported = false,
                reducedMotion = false,
                previousFullscreen = false,
                direction = LargeScreenFullscreenMorphDirection.None,
            ),
        )
        assertTrue(
            shouldSuspendInlineTreeForLargeScreenFullscreen(
                fullscreenHostMounted = true,
                isFullscreenMode = true,
                transitionEnabled = true,
                surfaceTransformSupported = true,
                reducedMotion = true,
                previousFullscreen = false,
                direction = LargeScreenFullscreenMorphDirection.None,
            ),
        )
        assertTrue(
            shouldSuspendInlineTreeForLargeScreenFullscreen(
                fullscreenHostMounted = true,
                isFullscreenMode = false,
                transitionEnabled = true,
                surfaceTransformSupported = true,
                reducedMotion = false,
                previousFullscreen = false,
                direction = LargeScreenFullscreenMorphDirection.None,
            ),
        )
    }

    @Test
    fun cancelledFullscreenTransitionCannotClearTheNewerDirection() {
        val state = LargeScreenInWindowFullscreenMotionState(
            progress = Animatable(1f),
            initialReducedMotion = false,
        )
        val cancelledGeneration = state.beginTransition()
        val activeGeneration = state.beginTransition()
        state.direction = LargeScreenFullscreenMorphDirection.Exiting

        state.finishTransition(cancelledGeneration)
        assertEquals(LargeScreenFullscreenMorphDirection.Exiting, state.direction)

        state.finishTransition(activeGeneration)
        assertEquals(LargeScreenFullscreenMorphDirection.None, state.direction)
    }

    private fun progress(
        phase: VideoCardTransitionBackgroundPhase,
        returning: Boolean = false,
        committed: Boolean = false,
        depth: Float = 1f,
    ) = resolveLargeScreenVideoReturnMediaProgress(
        hasLandingGeometry = true,
        phase = phase,
        isReturning = returning,
        isCommittedReturn = committed,
        depth = depth,
        sourceLayout = VideoCardSourceLayout.SIDE_BY_SIDE,
    )
}
