package com.android.purebilibili.feature.video.ui.section

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.media3.common.Player
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.ui.gesture.LockedTwoFingerSpeedAxis
import com.android.purebilibili.feature.video.ui.gesture.TwoFingerSpeedGestureMode
import com.android.purebilibili.feature.video.ui.gesture.resolveLockedTwoFingerSpeedAxis
import com.android.purebilibili.feature.video.ui.gesture.resolveTwoFingerGesturePlaybackSpeed
import com.android.purebilibili.feature.video.ui.pager.resolvePortraitZoomedPan
import kotlin.math.abs

internal data class VideoPlayerMultiTouchCallbacks(
    val getScale: () -> Float,
    val setScale: (Float) -> Unit,
    val getPanX: () -> Float,
    val setPanX: (Float) -> Unit,
    val getPanY: () -> Float,
    val setPanY: (Float) -> Unit,
    val setMultiTouchActive: (Boolean) -> Unit,
    val isLongPressing: () -> Boolean,
    val onFinishLongPress: () -> Unit,
    val isVerticalVideo: () -> Boolean,
    val getCurrentAudioQuality: () -> Int,
    val onHideControlsAndGesture: () -> Unit,
    val onApplyPlaybackSpeed: (Float) -> Unit,
    val onShowTwoFingerSpeedFeedback: (Float) -> Unit,
    val isTwoFingerChapterSkipEnabled: () -> Boolean,
    val getViewPoints: () -> List<ViewPoint>,
    val onChapterSeek: (positionMs: Long, feedbackText: String) -> Unit,
    val isPinchZoomSnapAndBadgeEnabled: () -> Boolean,
    val onZoomSnappedToFill: () -> Unit,
    val onCancelZoomSettle: () -> Unit = {},
    val onAnimateZoomRelease: ((targetScale: Float, targetPanX: Float, targetPanY: Float) -> Unit)? = null,
)

private const val PLAYER_ZOOM_MIN_OVERSHOOT = 0.86f
private const val PLAYER_ZOOM_MAX_OVERSHOOT = 5.35f
private const val PLAYER_ZOOM_RUBBER_BAND_RESISTANCE = 0.35f

private fun applyPlayerPinchRubberBandScale(currentScale: Float, zoomFactor: Float): Float {
    val rawNext = currentScale * zoomFactor
    return when {
        rawNext < 1f -> {
            val damped = if (currentScale < 1f) {
                currentScale + (rawNext - currentScale) * PLAYER_ZOOM_RUBBER_BAND_RESISTANCE
            } else {
                1f - (1f - rawNext) * PLAYER_ZOOM_RUBBER_BAND_RESISTANCE
            }
            damped.coerceIn(PLAYER_ZOOM_MIN_OVERSHOOT, 1f)
        }
        rawNext > 5f -> {
            val damped = if (currentScale > 5f) {
                currentScale + (rawNext - currentScale) * PLAYER_ZOOM_RUBBER_BAND_RESISTANCE
            } else {
                5f + (rawNext - 5f) * PLAYER_ZOOM_RUBBER_BAND_RESISTANCE
            }
            damped.coerceIn(5f, PLAYER_ZOOM_MAX_OVERSHOOT)
        }
        else -> rawNext
    }
}

internal fun resolvePlayerPinchPan(
    currentPan: Offset,
    previousCentroid: Offset,
    pan: Offset,
    oldScale: Float,
    newScale: Float,
    viewportSize: IntSize,
): Pair<Float, Float> {
    val center = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
    val anchorDelta = if (previousCentroid.isSpecified) {
        (previousCentroid - center - currentPan) * (1f - newScale / oldScale)
    } else {
        Offset.Zero
    }
    return resolvePortraitZoomedPan(
        currentPanX = currentPan.x,
        currentPanY = currentPan.y,
        deltaX = pan.x + anchorDelta.x,
        deltaY = pan.y + anchorDelta.y,
        scale = newScale,
        containerWidth = viewportSize.width.toFloat(),
        containerHeight = viewportSize.height.toFloat(),
    )
}

internal fun shouldActivatePinchOverTwoFingerSpeed(
    pinchDeltaPx: Float,
    panDistancePx: Float,
    touchSlopPx: Float,
    speedCompeting: Boolean,
): Boolean {
    if (!speedCompeting) return pinchDeltaPx >= touchSlopPx
    return pinchDeltaPx >= touchSlopPx * 1.25f && pinchDeltaPx > panDistancePx * 0.75f
}

/**
 * 横屏/详情内嵌播放器的多点触控与缩放手势：
 * - 双指缩放/平移 + 松手贴合吸附
 * - 全屏未放大时双指滑动调速
 * - 双指双击切换章节
 */
internal fun Modifier.videoPlayerMultiTouchGestures(
    currentPlaybackIdentity: Any?,
    player: Player,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    isScreenLocked: Boolean,
    twoFingerSpeedMode: TwoFingerSpeedGestureMode,
    playbackSpeedOptions: List<Float>,
    isPortraitFullscreen: Boolean,
    callbacks: VideoPlayerMultiTouchCallbacks,
): Modifier = this.pointerInput(
    currentPlaybackIdentity,
    player,
    isFullscreen,
    isInPipMode,
    isScreenLocked,
    twoFingerSpeedMode,
    playbackSpeedOptions,
    isPortraitFullscreen,
) {
    if (isScreenLocked || isInPipMode || !shouldEnableInlinePlayerGestures(isPortraitFullscreen)) {
        return@pointerInput
    }
    try {
        var lastTwoFingerTapAtMs = 0L
        var lastTwoFingerTapForward: Boolean? = null
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val canTransform = shouldEnableViewportTransformGesture(
                isScreenLocked = isScreenLocked,
                isFullscreen = isFullscreen,
                isPortraitFullscreen = isPortraitFullscreen,
                isVerticalVideo = callbacks.isVerticalVideo(),
            )
            val chapterSkipEnabled = callbacks.isTwoFingerChapterSkipEnabled()
            val canAdjustSpeed = isFullscreen && twoFingerSpeedMode != TwoFingerSpeedGestureMode.Off
            if (!canTransform && !canAdjustSpeed && !chapterSkipEnabled) return@awaitEachGesture

            var totalPan = Offset.Zero
            var totalZoom = 1f
            var lockedAxis: LockedTwoFingerSpeedAxis? = null
            var gestureStartSpeed = 1f
            val touchSlop = viewConfiguration.touchSlop
            val directionThresholdPx = viewConfiguration.touchSlop * 1.5f
            var observedMultiTouch = false
            var multiTouchEnded = false
            var startedZoomed = false
            var transformActive = false
            var pinchActive = false
            var twoFingerStartedAtMs = 0L
            var twoFingerCentroidX = -1f

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressedCount = event.changes.count { it.pressed }
                // 多点触控在单指检测器前接管，直到所有手指离开，避免抬起一指时触发播放手势。
                if (pressedCount >= 2 || observedMultiTouch) event.changes.forEach { it.consume() }
                if (pressedCount == 0) break
                if (pressedCount < 2) {
                    multiTouchEnded = observedMultiTouch
                    continue
                }
                if (multiTouchEnded) continue

                if (!observedMultiTouch) {
                    observedMultiTouch = true
                    startedZoomed = isPlayerViewportZoomed(callbacks.getScale())
                    callbacks.setMultiTouchActive(true)
                    if (callbacks.isLongPressing()) callbacks.onFinishLongPress()
                    if (chapterSkipEnabled && pressedCount == 2) {
                        twoFingerStartedAtMs = SystemClock.uptimeMillis()
                        twoFingerCentroidX = event.changes.filter { it.pressed }.map { it.position.x }.average().toFloat()
                    }
                    continue
                }

                val pan = event.calculatePan()
                val zoom = event.calculateZoom()
                totalPan += pan
                val wasPinching = pinchActive
                if (canTransform && lockedAxis == null && !pinchActive) {
                    totalZoom *= zoom
                    val pinchDeltaPx = abs(1f - totalZoom) * event.calculateCentroidSize(useCurrent = false)
                    pinchActive = shouldActivatePinchOverTwoFingerSpeed(
                        pinchDeltaPx = pinchDeltaPx,
                        panDistancePx = totalPan.getDistance(),
                        touchSlopPx = touchSlop,
                        speedCompeting = canAdjustSpeed && !startedZoomed,
                    )
                }

                if (canAdjustSpeed && !startedZoomed && !pinchActive && lockedAxis == null) {
                    lockedAxis = resolveLockedTwoFingerSpeedAxis(
                        mode = twoFingerSpeedMode,
                        totalDragX = totalPan.x,
                        totalDragY = totalPan.y,
                        thresholdPx = directionThresholdPx
                    )
                    if (lockedAxis != null) {
                        gestureStartSpeed = player.playbackParameters.speed
                        callbacks.onHideControlsAndGesture()
                    }
                }

                if (lockedAxis != null) {
                    val resolvedSpeed = resolveTwoFingerGesturePlaybackSpeed(
                        startSpeed = gestureStartSpeed,
                        mode = twoFingerSpeedMode,
                        totalDragX = totalPan.x,
                        totalDragY = totalPan.y,
                        containerWidthPx = size.width.toFloat(),
                        containerHeightPx = size.height.toFloat(),
                        supportedSpeeds = playbackSpeedOptions
                    )
                    val effectiveSpeed = resolveEffectivePlaybackSpeed(
                        requestedSpeed = resolvedSpeed,
                        currentAudioQuality = callbacks.getCurrentAudioQuality()
                    )
                    if (abs(player.playbackParameters.speed - effectiveSpeed) > 0.001f) {
                        callbacks.onApplyPlaybackSpeed(resolvedSpeed)
                    }
                    callbacks.onShowTwoFingerSpeedFeedback(effectiveSpeed)
                    continue
                }

                if (!canTransform) continue
                val panDelta = if (transformActive) pan else totalPan
                if (!transformActive) {
                    if (!pinchActive && !(startedZoomed && totalPan.getDistance() >= touchSlop)) continue
                    transformActive = true
                    callbacks.onCancelZoomSettle()
                    callbacks.onHideControlsAndGesture()
                }
                // 双指平移时保留倍率。只有指距变化达到阈值才开始缩放，松手时也只对缩放吸附。
                val zoomFactor = when {
                    wasPinching -> zoom
                    pinchActive -> totalZoom
                    else -> 1f
                }
                if (zoomFactor == 1f && panDelta == Offset.Zero) continue
                val oldScale = callbacks.getScale()
                val updatedScale = applyPlayerPinchRubberBandScale(oldScale, zoomFactor)
                val (nextX, nextY) = resolvePlayerPinchPan(
                    currentPan = Offset(callbacks.getPanX(), callbacks.getPanY()),
                    previousCentroid = event.calculateCentroid() - panDelta,
                    pan = panDelta,
                    oldScale = oldScale,
                    newScale = updatedScale,
                    viewportSize = size,
                )
                callbacks.setScale(updatedScale)
                callbacks.setPanX(nextX)
                callbacks.setPanY(nextY)
            }
            if (!observedMultiTouch) return@awaitEachGesture
            callbacks.setMultiTouchActive(false)

            if (
                !transformActive &&
                lockedAxis == null &&
                chapterSkipEnabled &&
                twoFingerStartedAtMs > 0L &&
                twoFingerCentroidX >= 0f &&
                size.width > 0
            ) {
                val nowMs = SystemClock.uptimeMillis()
                val tapDurationMs = nowMs - twoFingerStartedAtMs
                if (tapDurationMs <= 260L && totalPan.getDistance() < directionThresholdPx) {
                    val relativeX = twoFingerCentroidX / size.width.toFloat()
                    val sideForward = when {
                        relativeX > 0.55f -> true
                        relativeX < 0.45f -> false
                        else -> null
                    }
                    if (sideForward != null) {
                        if (lastTwoFingerTapForward == sideForward && nowMs - lastTwoFingerTapAtMs <= 420L) {
                            lastTwoFingerTapAtMs = 0L
                            lastTwoFingerTapForward = null
                            val target = resolveAdjacentChapterTarget(
                                currentPositionMs = player.currentPosition,
                                viewPoints = callbacks.getViewPoints(),
                                forward = sideForward,
                            )
                            if (target != null) {
                                callbacks.onChapterSeek(
                                    target.positionMs,
                                    "${if (target.isNext) "下一章" else "上一章"} · ${target.title.take(12)}",
                                )
                            }
                        } else {
                            lastTwoFingerTapAtMs = nowMs
                            lastTwoFingerTapForward = sideForward
                        }
                    }
                }
            }
            if (pinchActive) {
                val videoSize = player.videoSize
                val fillScale = resolveFillZoomScale(
                    containerWidth = size.width,
                    containerHeight = size.height,
                    videoWidth = videoSize.width,
                    videoHeight = videoSize.height,
                )
                val releaseResult = resolvePinchZoomReleaseScale(
                    currentScale = callbacks.getScale(),
                    fillScale = fillScale,
                    snapEnabled = callbacks.isPinchZoomSnapAndBadgeEnabled(),
                )
                val targetScale = releaseResult.scale.coerceIn(1f, 5f)
                val (targetPanX, targetPanY) = if (releaseResult.resetPan) {
                    0f to 0f
                } else {
                    resolvePortraitZoomedPan(
                        currentPanX = callbacks.getPanX(),
                        currentPanY = callbacks.getPanY(),
                        deltaX = 0f,
                        deltaY = 0f,
                        scale = targetScale,
                        containerWidth = size.width.toFloat(),
                        containerHeight = size.height.toFloat(),
                    )
                }
                val animateRelease = callbacks.onAnimateZoomRelease
                if (animateRelease != null && (
                        abs(callbacks.getScale() - targetScale) > 0.001f ||
                            abs(callbacks.getPanX() - targetPanX) > 0.5f ||
                            abs(callbacks.getPanY() - targetPanY) > 0.5f
                    )
                ) {
                    animateRelease(targetScale, targetPanX, targetPanY)
                } else {
                    callbacks.setScale(targetScale)
                    callbacks.setPanX(targetPanX)
                    callbacks.setPanY(targetPanY)
                }
                if (releaseResult.snappedToFill) {
                    callbacks.onZoomSnappedToFill()
                }
            }
        }
    } finally {
        callbacks.setMultiTouchActive(false)
    }
}
