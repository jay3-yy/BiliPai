package com.android.purebilibili.navigation3

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.android.purebilibili.core.ui.adaptive.MotionTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.yukonga.miuix.kmp.nav.transition.NavGesture
import top.yukonga.miuix.kmp.nav.transition.NavSettle
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class SharedContainerFreeDragTest {

    private class FakeNavSettle(
        override val phase: NavSettlePhase,
        override val releaseVelocity: Float = 0f,
        override var elapsedMillis: Float = 0f,
    ) : NavSettle {
        override val elapsedNanos: Long
            get() = (elapsedMillis.toDouble() * 1_000_000.0).toLong()
    }

    @Test
    fun freeDragPoseStartsExactFullscreenWithZeroJump() {
        val pose = resolveFreeDragCardPose(
            dx = 0f,
            dy = 0f,
            initialTouchX = 540f,
            initialTouchY = 1200f,
            progress = 0f,
            hostWidthPx = 1080f,
            hostHeightPx = 2400f,
            isSystemPredictiveBack = false,
        )
        assertEquals(540f, pose.centerX, 0.01f)
        assertEquals(1200f, pose.centerY, 0.01f)
        assertEquals(1080f, pose.width, 0.01f)
        assertEquals(2400f, pose.height, 0.01f)
        assertEquals(0f, pose.rotationZ, 0.001f)
    }

    @Test
    fun freeDragPoseFollowsFull360OrbitWithoutDeadZones() {
        val hostW = 1080f
        val hostH = 2400f
        val sourceRect = Rect(36f, 1520f, 520f, 2060f)
        val radius = 420f
        val steps = 16
        for (i in 0 until steps) {
            val angle = (2.0 * PI * i / steps).toFloat()
            val dx = cos(angle) * radius
            val dy = sin(angle) * radius
            val pose = resolveFreeDragCardPose(
                dx = dx,
                dy = dy,
                initialTouchX = hostW * 0.5f,
                initialTouchY = hostH * 0.5f,
                progress = resolveFreeDragProgress(dx, dy, hostW, hostH),
                hostWidthPx = hostW,
                hostHeightPx = hostH,
                isSystemPredictiveBack = false,
            )
            // Centered anchor => exact 1:1 follow in every direction (up, down, left, right, corners).
            assertEquals("angle=$angle centerX", hostW * 0.5f + dx, pose.centerX, 0.5f)
            assertEquals("angle=$angle centerY", hostH * 0.5f + dy, pose.centerY, 0.5f)
            assertTrue(pose.width in sourceRect.width..hostW)
            assertTrue(pose.height in sourceRect.height..hostH)
            val geometry = pose.toDeterministicGeometry(hostW, hostH, scaleDestinationToWidth = true)
            assertEquals("innerScaleY preserves 16:9 video aspect", geometry.outerScaleX / geometry.outerScaleY, geometry.innerScaleY, 0.0001f)
        }
    }

    @Test
    fun dragKeepsThePageUprightAndReversesWithoutChangingAspectRatio() {
        fun at(dy: Float) = resolveFreeDragCardPose(
            dx = 0f, dy = dy, initialTouchX = 540f, initialTouchY = 600f,
            progress = 0f, hostWidthPx = 1080f, hostHeightPx = 2400f,
            isSystemPredictiveBack = false,
        )
        val frames = (0..100).map { at(it * 10f) }
        assertTrue(frames.zipWithNext().all { (a, b) -> a.width >= b.width && a.height >= b.height })
        assertEquals(frames.reversed(), (100 downTo 0).map { at(it * 10f) })
        for (pose in frames) {
            assertEquals(pose.width / 1080f, pose.height / 2400f, 0.0001f)
            assertEquals(0f, pose.rotationZ, 0f)
        }
        assertEquals(0.60f, frames.last().width / 1080f, 0.001f)
        assertEquals(100f, at(1000f).centerY - at(900f).centerY, 0.01f)
    }

    @Test
    fun freeDragLeftEdgeSwipeShrinksWithProgressAndStaysInsideRightScreenEdge() {
        val hostW = 1080f
        val hostH = 2400f
        val smallDrag = resolveFreeDragCardPose(
            dx = 120f,
            dy = 0f,
            initialTouchX = 40f,
            initialTouchY = 1200f,
            progress = resolveFreeDragProgress(120f, 0f, hostW, hostH),
            hostWidthPx = hostW,
            hostHeightPx = hostH,
            isSystemPredictiveBack = true,
        )
        val halfScreenDrag = resolveFreeDragCardPose(
            dx = 460f,
            dy = 0f,
            initialTouchX = 40f,
            initialTouchY = 1200f,
            progress = resolveFreeDragProgress(460f, 0f, hostW, hostH),
            hostWidthPx = hostW,
            hostHeightPx = hostH,
            isSystemPredictiveBack = true,
        )
        assertTrue("card shrinks monotonically with drag progress", halfScreenDrag.width < smallDrag.width)
        assertEquals(halfScreenDrag.width / hostW, halfScreenDrag.height / hostH, 0.0001f)
        // 按压点始终贴着指尖：手指在卡片内的相对位置与起手时一致。
        val fingerX = 40f + 460f
        val relativeX = (fingerX - (halfScreenDrag.centerX - halfScreenDrag.width * 0.5f)) / halfScreenDrag.width
        assertEquals("grab point stays under the finger", 40f / hostW, relativeX, 0.01f)
    }

    @Test
    fun freeDragPoseCanDragUpPastStatusBarWithoutClamping() {
        val pose = resolveFreeDragCardPose(
            dx = 360f,
            dy = -900f,
            initialTouchX = 540f,
            initialTouchY = 1200f,
            progress = resolveFreeDragProgress(360f, -900f, 1080f, 2400f),
            hostWidthPx = 1080f,
            hostHeightPx = 2400f,
            isSystemPredictiveBack = false,
        )
        assertTrue("card moves freely above upper half", pose.centerY < 400f)
        assertTrue("card moves freely right", pose.centerX > 850f)
        assertTrue("scale remains bounded", pose.width / 1080f in 0.56f..0.72f)
    }

    @Test
    fun commitDecisionRespectsDistanceOutwardFlingAndInwardCancel() {
        val w = 1080f
        val h = 2400f
        val d = 3f
        // Small slow drag cancels.
        assertFalse(shouldCommitFreeDragReturn(40f, 50f, 0f, 0f, w, h, d))
        // Far drag upward/top-right commits.
        assertTrue(shouldCommitFreeDragReturn(220f, -260f, 0f, 0f, w, h, d))
        // Quick outward flick commits even at shorter distance.
        assertTrue(shouldCommitFreeDragReturn(110f, 40f, 2800f, 500f, w, h, d))
        // Strong inward fling back toward start cancels.
        assertFalse(shouldCommitFreeDragReturn(320f, 0f, -2600f, 0f, w, h, d))
    }

    @Test
    fun commitRevealsTheOriginalCardAsOneLayerAndFadesTheDetailTail() {
        for (horizontal in listOf(true, false)) {
            for (remaining in listOf(1f, 0.9f, 0.8f, 0.5f, 0.1f)) {
                val shell = resolveDeterministicSharedContainerAlpha(
                    open = 0.56f, returning = true, contentOpen = remaining, freeDrag = true,
                )
                val overlay = resolveVideoCardLayeredOverlayFrame(
                    open = remaining, returning = true, hasCoverSplit = true, isSideBySide = horizontal,
                    liveVideoTextureActive = false, relatedHorizontal = horizontal, freeDrag = true,
                )
                assertEquals(overlay.coverAlpha, shell.sourceOverlayAlpha, 0f)
                assertEquals(overlay.coverAlpha, overlay.infoAlpha, 0f)
                assertEquals(0f, overlay.coverHeroExpandProgress, 0f)
                assertTrue(shell.sourceCardHidden)
                if (remaining == 1f) assertEquals(0f, overlay.coverAlpha, 0f)
                if (remaining <= 0.8f) assertEquals(1f, overlay.coverAlpha, 0f)
                if (remaining <= 0.8f) assertTrue(shell.contentAlpha in 0f..0.17f)
            }
        }
    }

    @Test
    fun liveFrameStaysOpaqueThroughDragAndUntilTheCoverHasTakenOver() {
        for (remaining in listOf(1f, 0.8f, 0.5f, 0.36f, 0.23f, 0.10f, 0f)) {
            val shell = resolveDeterministicSharedContainerAlpha(
                open = 0.56f * remaining, returning = true, liveVideoTextureActive = true,
                contentOpen = remaining, freeDrag = true,
            )
            val overlay = resolveVideoCardLayeredOverlayFrame(
                open = remaining, returning = true, hasCoverSplit = true, isSideBySide = true,
                liveVideoTextureActive = true, relatedHorizontal = true, freeDrag = true,
            )
            assertEquals(overlay.coverAlpha, shell.sourceOverlayAlpha, 0f)
            if (remaining >= 0.36f) assertEquals(0f, overlay.coverAlpha, 0f)
            if (remaining >= 0.10f) assertEquals(1f, shell.contentAlpha, 0f)
            if (remaining <= 0.10f) assertEquals(1f, overlay.coverAlpha, 0f)
            if (remaining == 0f) assertEquals(0f, shell.contentAlpha, 0f)
        }
    }

    @Test
    fun onlyOutwardMotionBeforeSaturationAcceleratesTheBackground() {
        assertEquals(0f, freeDragDepthVelocity(300f, 0f, 0f, 2500f, 500f), 0f)
        assertEquals(0f, freeDragDepthVelocity(300f, 0f, -1500f, 0f, 500f), 0f)
        assertEquals(0f, freeDragDepthVelocity(600f, 0f, 1500f, 0f, 500f), 0f)
        assertEquals(3f, freeDragDepthVelocity(300f, 0f, 1500f, 0f, 500f), 0.0001f)
    }

    @Test
    fun circlingKeepsBlurStableAndTiltsInTheDirectionOfTravel() {
        val sourceRadius = 540f
        fun pose(x: Float, y: Float) = resolveFreeDragCardPose(
            x, y, 540f, 1200f, 0f, 1080f, 2400f, false,
        )
        val right = pose(sourceRadius, 0f)
        val left = pose(-sourceRadius, 0f)
        assertTrue(right.rotationZ > 0f && right.rotationZ <= 1.2f)
        assertEquals(-right.rotationZ, left.rotationZ, 0.0001f)
        assertEquals(0f, pose(0f, sourceRadius).rotationZ, 0.0001f)
        fun blur(x: Float, y: Float) = freeDragBlurProgress(
            1f - FREE_DRAG_PREVIEW_FRACTION * resolveFreeDragProgress(x, y, 1080f, 2400f),
        )
        assertEquals(blur(sourceRadius, 0f), blur(0f, sourceRadius), 0.0001f)
        assertEquals(blur(sourceRadius, 0f), blur(-sourceRadius, 0f), 0.0001f)
    }

    @Test
    fun listClearsDuringTheDragAndReturnsToBlurWhenReversed() {
        val travel = (0..20).map { freeDragBlurProgress(1f - FREE_DRAG_PREVIEW_FRACTION * it / 20f) }
        assertTrue(travel.zipWithNext().all { (a, b) -> a > b })
        assertEquals(0.5f, travel[10], 0.002f)
        val frames = (100 downTo 0).map { freeDragBlurProgress(it / 100f) }
        assertTrue(frames.zipWithNext().all { (a, b) -> a >= b })
        assertEquals(1f, frames.first(), 0f)
        assertEquals(0f, freeDragBlurProgress(1f - FREE_DRAG_PREVIEW_FRACTION), 0f)
        assertEquals(frames.reversed(), (0..100).map { freeDragBlurProgress(it / 100f) })
    }

    @Test
    fun controllerReturnsFromArbitraryCornerIntoSourceRect() {
        val controller = SharedContainerFreeDragController()
        val hostW = 1080f
        val hostH = 2400f
        val sourceRect = Rect(36f, 1520f, 520f, 2060f)

        val progress = resolveFreeDragProgress(400f, -820f, hostW, hostH)
        val releaseOpen = 1f - progress * FREE_DRAG_PREVIEW_FRACTION
        assertTrue(progress > 0.99f)
        assertTrue(releaseOpen > 0.52f)
        // Drag card up into top-right corner with positive X / negative Y release velocity.
        val dragGesture = NavGesture(
            progress = progress,
            swipeEdge = NavSwipeEdge.None,
            touchX = 940f,
            initialTouchX = 540f,
            touchY = 380f,
            initialTouchY = 1200f,
            freeDrag = true,
            velocityX = 1400f,
            velocityY = -900f,
        )
        val dragSample = controller.sample(
            gesture = dragGesture,
            settle = null,
            openFraction = releaseOpen,
            sourceRect = sourceRect,
            hostWidthPx = hostW,
            hostHeightPx = hostH,
            scaleDestinationToWidth = true,
            freeDragEnabled = true,
            isVideoMediaCard = true,
            hasOpened = true,
            reducedMotion = false,
            durationScale = 1f,
            frameNanos = 100_000_000L,
        )
        assertNotNull(dragSample)
        assertEquals(1f, dragSample!!.contentOpen, 0.0001f)
        assertEquals(0.60f, dragSample.geometry.outerScaleX, 0.001f)
        assertEquals(0.60f, dragSample.geometry.outerScaleY, 0.001f)
        val releaseCenterX = dragSample.geometry.translationX + hostW * dragSample.geometry.outerScaleX * 0.5f
        val releaseCenterY = dragSample.geometry.translationY + hostH * dragSample.geometry.outerScaleY * 0.5f
        assertTrue("card sits in top-right before release", releaseCenterX > 850f && releaseCenterY < 500f)

        // Release -> Commit settle at t = 0ms must match release pose with zero jump.
        val settle = FakeNavSettle(phase = NavSettlePhase.Commit, elapsedMillis = 0f)
        val startSample = controller.sample(
            gesture = dragGesture,
            settle = settle,
            openFraction = releaseOpen,
            sourceRect = sourceRect,
            hostWidthPx = hostW,
            hostHeightPx = hostH,
            scaleDestinationToWidth = true,
            freeDragEnabled = true,
            isVideoMediaCard = true,
            hasOpened = true,
            reducedMotion = false,
            durationScale = 1f,
            frameNanos = 116_000_000L,
        )!!
        assertEquals(dragSample.contentOpen, startSample.contentOpen, 0.0001f)
        assertEquals(dragSample.cornerProgress, startSample.cornerProgress, 0.0001f)
        assertEquals(dragSample.rotationZ, startSample.rotationZ, 0.0001f)
        assertEquals(dragSample.geometry.outerScaleY, startSample.geometry.outerScaleY, 0.0001f)
        val alpha = resolveDeterministicSharedContainerAlpha(
            open = releaseOpen, returning = true, contentOpen = startSample.contentOpen, freeDrag = true,
        )
        assertEquals(1f, alpha.containerAlpha, 0f)
        assertTrue(alpha.sourceCardHidden)
        assertEquals(1f, alpha.contentAlpha, 0f)
        assertEquals(0f, alpha.sourceOverlayAlpha, 0f)
        val startCenterX = startSample.geometry.translationX + hostW * startSample.geometry.outerScaleX * 0.5f
        val startCenterY = startSample.geometry.translationY + hostH * startSample.geometry.outerScaleY * 0.5f
        assertEquals(releaseCenterX, startCenterX, 1f)
        assertEquals(releaseCenterY, startCenterY, 1f)

        // Early frame retains the horizontal component of the release velocity.
        settle.elapsedMillis = 16f
        val earlySample = controller.sample(
            gesture = dragGesture,
            settle = settle,
            openFraction = releaseOpen - 0.04f,
            sourceRect = sourceRect,
            hostWidthPx = hostW,
            hostHeightPx = hostH,
            scaleDestinationToWidth = true,
            freeDragEnabled = true,
            isVideoMediaCard = true,
            hasOpened = true,
            reducedMotion = false,
            durationScale = 1f,
            frameNanos = 132_000_000L,
        )!!
        val earlyCenterX = earlySample.geometry.translationX + hostW * earlySample.geometry.outerScaleX * 0.5f

        val zeroVelController = SharedContainerFreeDragController()
        val zeroVelGesture = NavGesture(
            progress = progress,
            swipeEdge = NavSwipeEdge.None,
            touchX = 940f,
            initialTouchX = 540f,
            touchY = 380f,
            initialTouchY = 1200f,
            freeDrag = true,
            velocityX = 0f,
            velocityY = 0f,
        )
        zeroVelController.sample(
            gesture = zeroVelGesture,
            settle = null,
            openFraction = releaseOpen,
            sourceRect = sourceRect,
            hostWidthPx = hostW,
            hostHeightPx = hostH,
            scaleDestinationToWidth = true,
            freeDragEnabled = true,
            isVideoMediaCard = true,
            hasOpened = true,
            reducedMotion = false,
            durationScale = 1f,
            frameNanos = 100_000_000L,
        )
        val zeroVelSettle = FakeNavSettle(phase = NavSettlePhase.Commit, elapsedMillis = 16f)
        val zeroVelEarly = zeroVelController.sample(
            gesture = zeroVelGesture,
            settle = zeroVelSettle,
            openFraction = releaseOpen - 0.04f,
            sourceRect = sourceRect,
            hostWidthPx = hostW,
            hostHeightPx = hostH,
            scaleDestinationToWidth = true,
            freeDragEnabled = true,
            isVideoMediaCard = true,
            hasOpened = true,
            reducedMotion = false,
            durationScale = 1f,
            frameNanos = 132_000_000L,
        )!!
        val zeroVelCenterX = zeroVelEarly.geometry.translationX + hostW * zeroVelEarly.geometry.outerScaleX * 0.5f
        assertTrue(
            "positive release velocity should carry card further right on early return frame ($earlyCenterX vs $zeroVelCenterX)",
            earlyCenterX > zeroVelCenterX + 10f,
        )

        // End of settle converges pixel-exact onto sourceRect.
        settle.elapsedMillis = 480f
        val endSample = controller.sample(
            gesture = dragGesture,
            settle = settle,
            openFraction = 0f,
            sourceRect = sourceRect,
            hostWidthPx = hostW,
            hostHeightPx = hostH,
            scaleDestinationToWidth = true,
            freeDragEnabled = true,
            isVideoMediaCard = true,
            hasOpened = true,
            reducedMotion = false,
            durationScale = 1f,
            frameNanos = 596_000_000L,
        )!!
        assertEquals(sourceRect.left, endSample.geometry.translationX, 0.5f)
        assertEquals(sourceRect.top, endSample.geometry.translationY, 0.5f)
        assertEquals(sourceRect.width, hostW * endSample.geometry.outerScaleX, 0.5f)
        assertEquals(sourceRect.height, hostH * endSample.geometry.outerScaleY, 0.5f)
        assertEquals(0f, endSample.rotationZ, 0.01f)
    }

    @Test
    fun controllerCancelReturnsToExactFullscreenAndSupportsSeamlessRegrab() {
        val controller = SharedContainerFreeDragController()
        val hostW = 1080f
        val hostH = 2400f
        val sourceRect = Rect(36f, 1520f, 520f, 2060f)

        val dragGesture = NavGesture(
            progress = 0.35f,
            swipeEdge = NavSwipeEdge.None,
            touchX = 760f,
            initialTouchX = 540f,
            touchY = 1420f,
            initialTouchY = 1200f,
            freeDrag = true,
        )
        assertNotNull(
            controller.sample(
                gesture = dragGesture,
                settle = null,
                openFraction = 0.65f,
                sourceRect = sourceRect,
                hostWidthPx = hostW,
                hostHeightPx = hostH,
                scaleDestinationToWidth = true,
                freeDragEnabled = true,
                isVideoMediaCard = true,
                hasOpened = true,
                reducedMotion = false,
                durationScale = 1f,
                frameNanos = 100_000_000L,
            ),
        )

        val cancelSettle = FakeNavSettle(phase = NavSettlePhase.Cancel, elapsedMillis = 80f)
        val midCancel = controller.sample(
            gesture = dragGesture,
            settle = cancelSettle,
            openFraction = 0.82f,
            sourceRect = sourceRect,
            hostWidthPx = hostW,
            hostHeightPx = hostH,
            scaleDestinationToWidth = true,
            freeDragEnabled = true,
            isVideoMediaCard = true,
            hasOpened = true,
            reducedMotion = false,
            durationScale = 1f,
            frameNanos = 180_000_000L,
        )!!
        assertEquals(1f, midCancel.contentOpen, 0f)
        val midCenterX = midCancel.geometry.translationX + hostW * midCancel.geometry.outerScaleX * 0.5f

        val betweenGestures = controller.sample(
            gesture = dragGesture, settle = null, openFraction = 0.82f, sourceRect = sourceRect,
            hostWidthPx = hostW, hostHeightPx = hostH, scaleDestinationToWidth = true,
            freeDragEnabled = true, isVideoMediaCard = true, hasOpened = true, reducedMotion = false,
            durationScale = 1f, frameNanos = 188_000_000L,
        )
        assertEquals(midCancel, betweenGestures)

        // Re-grab inherits the unfinished navigation depth.
        val regrabGesture = NavGesture(
            progress = 0.182f,
            swipeEdge = NavSwipeEdge.None,
            touchX = 540f,
            initialTouchX = 540f,
            touchY = 1200f,
            initialTouchY = 1200f,
            freeDrag = true,
        )
        val regrabSample = controller.sample(
            gesture = regrabGesture,
            settle = null,
            openFraction = 0.82f,
            sourceRect = sourceRect,
            hostWidthPx = hostW,
            hostHeightPx = hostH,
            scaleDestinationToWidth = true,
            freeDragEnabled = true,
            isVideoMediaCard = true,
            hasOpened = true,
            reducedMotion = false,
            durationScale = 1f,
            frameNanos = 196_000_000L,
        )!!
        val regrabCenterX = regrabSample.geometry.translationX + hostW * regrabSample.geometry.outerScaleX * 0.5f
        assertEquals(midCenterX, regrabCenterX, 2f)
        assertEquals(midCancel.geometry.translationY, regrabSample.geometry.translationY, 0.01f)
        assertEquals(midCancel.cornerProgress, regrabSample.cornerProgress, 0.0001f)
        assertEquals(midCancel.contentOpen, regrabSample.contentOpen, 0.0001f)
        assertEquals(midCancel.rotationZ, regrabSample.rotationZ, 0.0001f)

        fun dragAgain(dx: Float, time: Long) = controller.sample(
            gesture = NavGesture(
                progress = 0.18f + dx / hostW, swipeEdge = NavSwipeEdge.None,
                touchX = 540f + dx, initialTouchX = 540f, touchY = 1200f, freeDrag = true,
            ),
            settle = null, openFraction = 0.82f - dx / hostW, sourceRect = sourceRect,
            hostWidthPx = hostW, hostHeightPx = hostH, scaleDestinationToWidth = true,
            freeDragEnabled = true, isVideoMediaCard = true, hasOpened = true, reducedMotion = false,
            durationScale = 1f, frameNanos = time,
        )!!
        assertTrue(dragAgain(220f, 212_000_000L).geometry.outerScaleX < midCancel.geometry.outerScaleX)
        val reversed = dragAgain(0f, 228_000_000L)
        assertEquals(midCancel.geometry.translationX, reversed.geometry.translationX, 0.01f)
        assertEquals(midCancel.geometry.translationY, reversed.geometry.translationY, 0.01f)
        assertEquals(midCancel.contentOpen, reversed.contentOpen, 0.0001f)
        assertEquals(midCancel.rotationZ, reversed.rotationZ, 0.0001f)

        // Full cancel settles cleanly back to exact fullscreen.
        val fullCancel = FakeNavSettle(phase = NavSettlePhase.Cancel, elapsedMillis = 500f)
        val restored = controller.sample(
            gesture = regrabGesture,
            settle = fullCancel,
            openFraction = 1f,
            sourceRect = sourceRect,
            hostWidthPx = hostW,
            hostHeightPx = hostH,
            scaleDestinationToWidth = true,
            freeDragEnabled = true,
            isVideoMediaCard = true,
            hasOpened = true,
            reducedMotion = false,
            durationScale = 1f,
            frameNanos = 700_000_000L,
        )!!
        assertEquals(0f, restored.geometry.translationX, 0.5f)
        assertEquals(0f, restored.geometry.translationY, 0.5f)
        assertEquals(1f, restored.geometry.outerScaleX, 0.002f)
        assertEquals(1f, restored.geometry.outerScaleY, 0.002f)
    }

    @Test
    fun controllerInactiveWhenDisabledOrReducedMotion() {
        val controller = SharedContainerFreeDragController()
        val gesture = NavGesture(0.4f, NavSwipeEdge.None, 800f, 1200f, 800f, 540f, freeDrag = true)
        val source = Rect(0f, 0f, 300f, 200f)
        assertNull(
            controller.sample(
                gesture = gesture,
                settle = null,
                openFraction = 0.6f,
                sourceRect = source,
                hostWidthPx = 1080f,
                hostHeightPx = 2400f,
                scaleDestinationToWidth = true,
                freeDragEnabled = false,
                isVideoMediaCard = true,
                hasOpened = true,
                reducedMotion = false,
                durationScale = 1f,
                frameNanos = 0L,
            ),
        )
        assertNull(
            controller.sample(
                gesture = gesture,
                settle = null,
                openFraction = 0.6f,
                sourceRect = source,
                hostWidthPx = 1080f,
                hostHeightPx = 2400f,
                scaleDestinationToWidth = true,
                freeDragEnabled = true,
                isVideoMediaCard = true,
                hasOpened = true,
                reducedMotion = true,
                durationScale = 1f,
                frameNanos = 0L,
            ),
        )
    }

    @Test
    fun arbitrationProtectsPlayerAreaAndScrollableChildrenWhileClaimingBoundaryDrags() {
        // Inside player bounds -> always Yield (horizontal seek & vertical brightness/volume untouched).
        assertEquals(
            VideoFreeDragArbitrationResult.Yield,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 420f,
                playerBottomPx = 680,
                totalDx = 80f,
                totalDy = 0f,
                touchSlop = 24f,
                childConsumed = false,
                allowHorizontalSwipe = true,
                allowPullDown = true,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
            ),
        )

        // Upward drag below player (reading intro/comments) -> always Yield.
        assertEquals(
            VideoFreeDragArbitrationResult.Yield,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 900f,
                playerBottomPx = 680,
                totalDx = 4f,
                totalDy = -60f,
                touchSlop = 24f,
                childConsumed = false,
                allowHorizontalSwipe = true,
                allowPullDown = true,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
            ),
        )

        // Unconsumed horizontal swipe on non-scrollable bar below player -> Claim.
        assertEquals(
            VideoFreeDragArbitrationResult.Claim,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 740f,
                playerBottomPx = 680,
                totalDx = 40f,
                totalDy = 5f,
                touchSlop = 24f,
                childConsumed = false,
                allowHorizontalSwipe = true,
                allowPullDown = true,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
            ),
        )

        // Active HorizontalPager / LazyRow scroll (consumed with 0 post-scroll overflow) -> Yield.
        assertEquals(
            VideoFreeDragArbitrationResult.Yield,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 900f,
                playerBottomPx = 680,
                totalDx = -55f,
                totalDy = 4f,
                touchSlop = 24f,
                childConsumed = true,
                allowHorizontalSwipe = true,
                allowPullDown = true,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
            ),
        )

        // Boundary overflow reported by nested scroll observer -> Claim both horizontal edge and top pull-down.
        val region = VideoFreeDragRegionState().apply {
            enabled = true
            playerBottomPx = 680
            allowHorizontalSwipe = true
            allowPullDown = true
            pointerBelowPlayer = true
        }
        val observer = createVideoFreeDragNestedScrollObserver(region)
        val consumedDown = observer.onPostScroll(Offset.Zero, Offset(0f, 24f), NestedScrollSource.UserInput)
        assertEquals(24f, consumedDown.y, 0.01f)
        assertEquals(
            VideoFreeDragArbitrationResult.Claim,
            resolveVideoFreeDragClaim(
                enabled = region.enabled,
                downY = 920f,
                playerBottomPx = region.playerBottomPx,
                totalDx = 2f,
                totalDy = 48f,
                touchSlop = 24f,
                childConsumed = true,
                allowHorizontalSwipe = region.allowHorizontalSwipe,
                allowPullDown = region.allowPullDown,
                postScrollUnconsumedX = region.postScrollUnconsumedX,
                postScrollUnconsumedY = region.postScrollUnconsumedY,
                density = 3f,
            ),
        )

        // Pull-down disabled (e.g. comment pull-to-refresh enabled or player collapsed) -> Yield downward.
        assertEquals(
            VideoFreeDragArbitrationResult.Yield,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 920f,
                playerBottomPx = 680,
                totalDx = 0f,
                totalDy = 55f,
                touchSlop = 24f,
                childConsumed = true,
                allowHorizontalSwipe = true,
                allowPullDown = false,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
            ),
        )
    }

    @Test
    fun bottomSwipeUpClaimsInsideBottomEdgeEvenWhenChildConsumedAndYieldsAbove() {
        val density = 3f
        val hostHeight = 2400f
        // Inside bottom 64dp zone -> Claim upward drag even if LazyColumn already consumed it.
        assertEquals(
            VideoFreeDragArbitrationResult.Claim,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = hostHeight - 40f * density,
                playerBottomPx = 0,
                totalDx = 2f,
                totalDy = -50f,
                touchSlop = 24f,
                childConsumed = true,
                allowHorizontalSwipe = true,
                allowPullDown = false,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = density,
                allowBottomSwipeUp = true,
                hostHeightPx = hostHeight,
            ),
        )
        // Above bottom 64dp zone -> Yield so normal content scrolling stays intact.
        assertEquals(
            VideoFreeDragArbitrationResult.Yield,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = hostHeight - 120f * density,
                playerBottomPx = 0,
                totalDx = 2f,
                totalDy = -50f,
                touchSlop = 24f,
                childConsumed = true,
                allowHorizontalSwipe = true,
                allowPullDown = false,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = density,
                allowBottomSwipeUp = true,
                hostHeightPx = hostHeight,
            ),
        )
        // Non-video shared container destinations are eligible for free drag once enabled.
        val gesture = NavGesture(
            progress = 0.2f,
            swipeEdge = NavSwipeEdge.None,
            touchX = 540f,
            touchY = 2000f,
            initialTouchX = 540f,
            initialTouchY = 2300f,
            freeDrag = true,
        )
        assertTrue(
            isGestureEligibleForFreeDrag(
                gesture = gesture,
                freeDragEnabled = true,
                isVideoMediaCard = false,
                hasOpened = true,
                reducedMotion = false,
            ),
        )
    }

    @Test
    fun sharedContainerReturnLandingDispatchesOnceForCommittedReturnsRegardlessOfFreeDrag() {
        // Still hidden above handoff window (0.03f) -> waits until near reveal so cushion does not play unseen.
        assertFalse(
            shouldDispatchSharedContainerReturnLanding(
                returning = true,
                committedReturn = true,
                hasValidSource = true,
                landingDispatched = false,
                openFraction = 0.03f,
                reducedMotion = false,
                durationScale = 1f,
            ),
        )
        // Committed return entering reveal handoff window dispatches once.
        assertTrue(
            shouldDispatchSharedContainerReturnLanding(
                returning = true,
                committedReturn = true,
                hasValidSource = true,
                landingDispatched = false,
                openFraction = 0.006f,
                reducedMotion = false,
                durationScale = 1f,
            ),
        )
        // Already dispatched -> never fires twice.
        assertFalse(
            shouldDispatchSharedContainerReturnLanding(
                returning = true,
                committedReturn = true,
                hasValidSource = true,
                landingDispatched = true,
                openFraction = 0.001f,
                reducedMotion = false,
                durationScale = 1f,
            ),
        )
        assertFalse(
            shouldDispatchSharedContainerReturnLanding(
                returning = true,
                committedReturn = false,
                hasValidSource = true,
                landingDispatched = false,
                openFraction = 0.004f,
                reducedMotion = false,
                durationScale = 1f,
            ),
        )
        // Reduced motion or disabled animator scale -> skipped.
        assertFalse(
            shouldDispatchSharedContainerReturnLanding(
                returning = true,
                committedReturn = true,
                hasValidSource = true,
                landingDispatched = false,
                openFraction = 0.004f,
                reducedMotion = true,
                durationScale = 1f,
            ),
        )
        assertFalse(
            shouldDispatchSharedContainerReturnLanding(
                returning = true,
                committedReturn = true,
                hasValidSource = true,
                landingDispatched = false,
                openFraction = 0.004f,
                reducedMotion = false,
                durationScale = 0f,
            ),
        )
        // Free-drag fling back toward source card retains 2D speed even when radial settle velocity is 0.
        val speed = resolveSharedContainerReturnLandingVelocity(
            settleReleaseVelocity = 0f,
            gestureVelocityX = -1800f,
            gestureVelocityY = 1200f,
            hostWidthPx = 1080f,
            hostHeightPx = 2400f,
        )
        assertTrue("2D fling speed should drive landing impulse ($speed)", speed > 2.4f)
    }

    @Test
    fun sharedContainerReturnLandingPostRejectsStaleSessionAfterReopen() {
        val firstBounds = Any()
        val reopenedBounds = Any()

        assertTrue(
            shouldApplySharedContainerReturnLandingPost(
                currentSharedBounds = firstBounds,
                expectedBounds = firstBounds,
                currentCaptureGeneration = 1,
                expectedCaptureGeneration = 1,
            ),
        )
        // Destination already finished and cleared origin capture before view.post ran -> still apply.
        assertTrue(
            shouldApplySharedContainerReturnLandingPost(
                currentSharedBounds = null,
                expectedBounds = firstBounds,
                currentCaptureGeneration = 0,
                expectedCaptureGeneration = 1,
            ),
        )
        // User rapidly reopened the same card -> reject stale landing callback.
        assertFalse(
            shouldApplySharedContainerReturnLandingPost(
                currentSharedBounds = reopenedBounds,
                expectedBounds = firstBounds,
                currentCaptureGeneration = 2,
                expectedCaptureGeneration = 1,
            ),
        )
        assertFalse(
            shouldApplySharedContainerReturnLandingPost(
                currentSharedBounds = null,
                expectedBounds = firstBounds,
                currentCaptureGeneration = 2,
                expectedCaptureGeneration = 1,
            ),
        )
    }

    @Test
    fun systemPredictiveBackNeverEntersFreeDragAndEdgeSwipesYield() {
        val systemGesture = NavGesture(
            progress = 0.25f,
            swipeEdge = NavSwipeEdge.Left,
            touchX = 180f,
            touchY = 1200f,
            initialTouchX = 12f,
            initialTouchY = 1200f,
            freeDrag = false,
        )
        assertFalse(
            isGestureEligibleForFreeDrag(
                gesture = systemGesture,
                freeDragEnabled = true,
                isVideoMediaCard = true,
                hasOpened = true,
                reducedMotion = false,
            ),
        )
        // Left system edge inset yields to system predictive back.
        assertEquals(
            VideoFreeDragArbitrationResult.Yield,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 1200f,
                playerBottomPx = 680,
                totalDx = 80f,
                totalDy = 0f,
                touchSlop = 24f,
                childConsumed = false,
                allowHorizontalSwipe = true,
                allowPullDown = true,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
                downLocalX = 18f,
                hostWidthPx = 1080f,
                leftSystemGestureInsetPx = 72f,
                rightSystemGestureInsetPx = 72f,
            ),
        )
        // Right system edge inset yields to system predictive back.
        assertEquals(
            VideoFreeDragArbitrationResult.Yield,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 1200f,
                playerBottomPx = 680,
                totalDx = -80f,
                totalDy = 0f,
                touchSlop = 24f,
                childConsumed = false,
                allowHorizontalSwipe = true,
                allowPullDown = true,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
                downLocalX = 1050f,
                hostWidthPx = 1080f,
                leftSystemGestureInsetPx = 72f,
                rightSystemGestureInsetPx = 72f,
            ),
        )
        // Interior drag outside system gesture insets still claims.
        assertEquals(
            VideoFreeDragArbitrationResult.Claim,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 1200f,
                playerBottomPx = 680,
                totalDx = 80f,
                totalDy = 0f,
                touchSlop = 24f,
                childConsumed = false,
                allowHorizontalSwipe = true,
                allowPullDown = true,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
                downLocalX = 320f,
                hostWidthPx = 1080f,
                leftSystemGestureInsetPx = 72f,
                rightSystemGestureInsetPx = 72f,
            ),
        )
    }

    @Test
    fun diagonalPullDownClaimsWhenBothAxesAllowedAndYieldsWhenRestricted() {
        // 45° 斜向下拉（dx = 60, dy = 60）：同时允许横滑与下拉时直接接管，避免 45° 死区失灵。
        assertEquals(
            VideoFreeDragArbitrationResult.Claim,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 1200f,
                playerBottomPx = 680,
                totalDx = 60f,
                totalDy = 60f,
                touchSlop = 24f,
                childConsumed = false,
                allowHorizontalSwipe = true,
                allowPullDown = true,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
            ),
        )
        // 子容器已消费但顶部越界余量到达阈值时，45° 斜向下拉同样接管。
        assertEquals(
            VideoFreeDragArbitrationResult.Claim,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 1200f,
                playerBottomPx = 680,
                totalDx = 60f,
                totalDy = 60f,
                touchSlop = 24f,
                childConsumed = true,
                allowHorizontalSwipe = true,
                allowPullDown = true,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 24f,
                density = 3f,
            ),
        )
        // 禁止下拉时，45° 斜拉超过 2x slop 应让出，不误抢纵向滚动。
        assertEquals(
            VideoFreeDragArbitrationResult.Yield,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 1200f,
                playerBottomPx = 0,
                totalDx = 60f,
                totalDy = 60f,
                touchSlop = 24f,
                childConsumed = false,
                allowHorizontalSwipe = true,
                allowPullDown = false,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
                horizontalSwipeMode = FreeDragHorizontalSwipeMode.START_TO_END,
            ),
        )
        // 向上 45° 斜滑即使同时允许横滑和下拉也绝不接管。
        assertEquals(
            VideoFreeDragArbitrationResult.Yield,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 1200f,
                playerBottomPx = 680,
                totalDx = 60f,
                totalDy = -60f,
                touchSlop = 24f,
                childConsumed = false,
                allowHorizontalSwipe = true,
                allowPullDown = true,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
            ),
        )
    }

    @Test
    fun thresholdCrossingHapticsUseHysteresisWithoutChatter() {
        val w = 1080f
        val h = 2400f
        // 未越过 24% 短边（259.2px）前不触发。
        assertEquals(false to FreeDragThresholdHaptic.NONE, resolveFreeDragThresholdCrossing(false, 0f, 200f, w, h))
        // 首次越过 24% 短边触发 ENTER_COMMIT_ZONE。
        assertEquals(true to FreeDragThresholdHaptic.ENTER_COMMIT_ZONE, resolveFreeDragThresholdCrossing(false, 0f, 270f, w, h))
        // 在滞回带（19%..24%，即 205.2..259.2px）内轻微回退不重复触发、不退出提交区。
        assertEquals(true to FreeDragThresholdHaptic.NONE, resolveFreeDragThresholdCrossing(true, 0f, 230f, w, h))
        // 退回 19% 短边以内触发 EXIT_COMMIT_ZONE。
        assertEquals(false to FreeDragThresholdHaptic.EXIT_COMMIT_ZONE, resolveFreeDragThresholdCrossing(true, 0f, 180f, w, h))
        // 再次越过提交线时重新触发 ENTER_COMMIT_ZONE。
        assertEquals(true to FreeDragThresholdHaptic.ENTER_COMMIT_ZONE, resolveFreeDragThresholdCrossing(false, 200f, 200f, w, h))
    }

    @Test
    fun freeDragCornersAvoidFlatScreenStartJumpAndConvergeOnCommit() {
        // 直角屏/分屏起手（open=1f）平滑从 0px 起步，不硬跳到 54px。
        assertEquals(
            0f,
            resolveSharedContainerCornerRadiusPx(
                sourcePx = 24f,
                destinationPx = 0f,
                open = 1f,
                floatingFloorPx = 54f,
                windowHasNoCorners = true,
                freeDragActive = true,
                freeDragCommitting = false,
            ),
            0.01f,
        )
        // 拖离起手区后保持至少悬浮圆角下限。
        val midFlat = resolveSharedContainerCornerRadiusPx(
            sourcePx = 0f,
            destinationPx = 0f,
            open = 0.5f,
            floatingFloorPx = 54f,
            windowHasNoCorners = true,
            freeDragActive = true,
            freeDragCommitting = false,
        )
        assertEquals(54f, midFlat, 0.01f)
        // Commit 落槽末段（open -> 0f）精准收敛回真实来源圆角（12dp / 0dp），消除贴槽瞬间跳变。
        assertEquals(
            36f,
            resolveSharedContainerCornerRadiusPx(
                sourcePx = 36f,
                destinationPx = 80f,
                open = 0f,
                floatingFloorPx = 54f,
                windowHasNoCorners = false,
                freeDragActive = true,
                freeDragCommitting = true,
            ),
            0.01f,
        )
        assertEquals(
            0f,
            resolveSharedContainerCornerRadiusPx(
                sourcePx = 0f,
                destinationPx = 80f,
                open = 0f,
                floatingFloorPx = 54f,
                windowHasNoCorners = false,
                freeDragActive = true,
                freeDragCommitting = true,
            ),
            0.01f,
        )
    }

    @Test
    fun freeDragShadowAndOutlinesRespondToFloatProgressAndCommitReady() {
        val earlyShadow = resolveSharedContainerShadowElevationPx(
            open = 0.94f,
            density = 3f,
            isVideoMediaCard = true,
            freeDragActive = true,
            freeDragFloatProgress = 0.25f,
            freeDragCommitReady = false,
        )
        val readyShadow = resolveSharedContainerShadowElevationPx(
            open = 0.80f,
            density = 3f,
            isVideoMediaCard = true,
            freeDragActive = true,
            freeDragFloatProgress = 0.50f,
            freeDragCommitReady = true,
        )
        assertTrue("free drag lifts shadow early even when open > 0.9", earlyShadow > 15f)
        assertTrue("commit-ready state boosts shadow elevation", readyShadow > 40f)

        val glassEarly = resolveSharedContainerGlassRimAlpha(
            open = 0.97f,
            liquidGlassEnabled = true,
            lowBlurBudget = false,
            motionTier = MotionTier.Full,
            freeDragActive = true,
            freeDragFloatProgress = 0.20f,
            freeDragCommitReady = false,
        )
        val glassReady = resolveSharedContainerGlassRimAlpha(
            open = 0.80f,
            liquidGlassEnabled = true,
            lowBlurBudget = false,
            motionTier = MotionTier.Full,
            freeDragActive = true,
            freeDragFloatProgress = 0.45f,
            freeDragCommitReady = true,
        )
        assertTrue("glass rim lights up immediately on free drag lift", glassEarly > 0.1f)
        assertTrue("glass rim intensifies when commit-ready", glassReady > glassEarly)

        val darkNative = resolveSharedContainerNativeOutlineAlpha(
            open = 0.82f,
            freeDragActive = true,
            freeDragFloatProgress = 0.4f,
            freeDragCommitReady = false,
            isLightPage = false,
            motionTier = MotionTier.Full,
        )
        val darkNativeReady = resolveSharedContainerNativeOutlineAlpha(
            open = 0.82f,
            freeDragActive = true,
            freeDragFloatProgress = 0.4f,
            freeDragCommitReady = true,
            isLightPage = false,
            motionTier = MotionTier.Full,
        )
        val lightNative = resolveSharedContainerNativeOutlineAlpha(
            open = 0.82f,
            freeDragActive = true,
            freeDragFloatProgress = 0.4f,
            freeDragCommitReady = false,
            isLightPage = true,
            motionTier = MotionTier.Full,
        )
        assertTrue("dark native outline is stronger than light native outline", darkNative > lightNative && lightNative > 0.05f)
        assertTrue("native outline intensifies when commit-ready", darkNativeReady > darkNative)
        assertEquals(
            0f,
            resolveSharedContainerNativeOutlineAlpha(
                open = 0.82f,
                freeDragActive = true,
                freeDragFloatProgress = 0.4f,
                freeDragCommitReady = true,
                isLightPage = false,
                motionTier = MotionTier.Reduced,
            ),
            0.0001f,
        )
    }
}
