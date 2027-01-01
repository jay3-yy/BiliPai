package com.android.purebilibili.feature.video.ui.pager

import android.content.Context
import android.os.SystemClock
import android.view.ViewConfiguration
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.dp
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.core.player.SeekTickHapticPolicy
import com.android.purebilibili.core.store.PlayerInteractionSettings
import com.android.purebilibili.core.store.PortraitSingleTapAction
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.ui.gesture.detectEdgeSafeHorizontalDragGestures
import com.android.purebilibili.feature.video.ui.gesture.detectPlayerTapGestures
import com.android.purebilibili.feature.video.ui.overlay.FullscreenDoubleTapAction
import com.android.purebilibili.feature.video.ui.overlay.resolveFullscreenDoubleTapAction
import com.android.purebilibili.feature.video.ui.section.FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.applyPlayerPinchRubberBandScale
import com.android.purebilibili.feature.video.ui.section.isPlayerViewportZoomed
import com.android.purebilibili.feature.video.ui.section.resolveFillZoomScale
import com.android.purebilibili.feature.video.ui.section.resolveHorizontalSeekDeltaMs
import com.android.purebilibili.feature.video.ui.section.resolveLongPressPlaybackParameters
import com.android.purebilibili.feature.video.ui.section.resolvePinchZoomReleaseScale
import com.android.purebilibili.feature.video.ui.section.resolvePlayerPinchPan
import com.android.purebilibili.feature.video.ui.section.resolveRelativeSeekTargetPosition
import com.android.purebilibili.feature.video.ui.section.shouldCommitGestureSeek
import com.android.purebilibili.feature.video.ui.section.shouldIgnoreVideoPlayerDragStart
import com.android.purebilibili.feature.video.ui.section.shouldIgnoreVideoPlayerHorizontalEdgeDragStart
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction
import kotlin.math.abs

internal enum class PortraitSingleTapOutcome {
    ExitCleanScreen,
    ToggleControls,
    TogglePlayPauseAndEnsureControlsVisible,
}

internal fun resolvePortraitSingleTapOutcome(
    cleanScreen: Boolean,
    singleTapAction: PortraitSingleTapAction,
): PortraitSingleTapOutcome = when {
    cleanScreen -> PortraitSingleTapOutcome.ExitCleanScreen
    singleTapAction == PortraitSingleTapAction.TOGGLE_PLAY_PAUSE ->
        PortraitSingleTapOutcome.TogglePlayPauseAndEnsureControlsVisible
    else -> PortraitSingleTapOutcome.ToggleControls
}

internal data class PortraitPageGestureCallbacks(
    val getScale: () -> Float,
    val setScale: (Float) -> Unit,
    val getPanX: () -> Float,
    val setPanX: (Float) -> Unit,
    val getPanY: () -> Float,
    val setPanY: (Float) -> Unit,
    val isLongPressing: () -> Boolean,
    val onCancelLongPress: () -> Unit,
    val onStartLongPress: (origin: PlaybackParameters, applied: PlaybackParameters, startOffset: Offset) -> Unit,
    val onLongPressDrag: (
        position: Offset,
        delta: Offset,
        containerWidthPx: Float,
        containerHeightPx: Float,
    ) -> Unit = { _, _, _, _ -> },
    val onZoomSnappedToFill: () -> Unit = {},
    val onZoomDetentCrossed: (com.android.purebilibili.feature.video.ui.section.PlayerPinchDetentCue) -> Unit = {},
    val onCancelZoomSettle: () -> Unit = {},
    val onAnimateZoomRelease: ((targetScale: Float, targetPanX: Float, targetPanY: Float) -> Unit)? = null,
    val onToggleOverlay: (Boolean) -> Unit,
    val onExitCleanScreen: () -> Unit,
    val onSeekCommitted: (Long) -> Unit,
    val onSeekFeedback: (deltaSeconds: Int) -> Unit,
    val isSeekGestureActive: () -> Boolean,
    val setSeekGestureActive: (Boolean) -> Unit,
    val getSeekStartPosition: () -> Long,
    val setSeekStartPosition: (Long) -> Unit,
    val getSeekTargetPosition: () -> Long,
    val setSeekTargetPosition: (Long) -> Unit,
    val triggerSeekHaptic: (HapticType) -> Unit,
    val triggerLockHaptic: (HapticType) -> Unit,
)

/**
 * 竖屏单页手势集合：双指缩放与平移、单击/双击/长按倍速、以及横滑调进度。
 * 所有易变状态通过 [State] 读取，保持 pointerInput 协程稳定不因控栏显隐重建。
 */
internal fun Modifier.portraitPageGestures(
    context: Context,
    bvid: String,
    exoPlayer: ExoPlayer,
    danmakuManager: DanmakuManager,
    danmakuTapCoordinates: State<LayoutCoordinates?>,
    isCurrentPage: Boolean,
    playerGesturesEnabled: Boolean,
    seekGestureHapticPolicy: SeekTickHapticPolicy,
    overlayVisibleState: State<Boolean>,
    cleanScreenState: State<Boolean>,
    danmakuEnabledState: State<Boolean>,
    doubleTapSeekEnabledState: State<Boolean>,
    seekForwardSecondsState: State<Int>,
    seekBackwardSecondsState: State<Int>,
    longPressSpeedState: State<Float>,
    currentAudioQualityState: State<Int>,
    progressDurationState: State<Long>,
    playerInteractionSettingsState: State<PlayerInteractionSettings>,
    callbacks: PortraitPageGestureCallbacks,
): Modifier = this
    .pointerInput(isCurrentPage, bvid, playerGesturesEnabled) {
        if (!isCurrentPage || !playerGesturesEnabled) return@pointerInput
        try {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var observedMultiTouch = false
                var multiTouchEnded = false
                var blockedByThreeOrMorePointers = false
                var transformActive = false
                var pinchActive = false
                var totalZoom = 1f
                var totalPan = Offset.Zero
                val touchSlop = viewConfiguration.touchSlop
                val detentPolicy = com.android.purebilibili.feature.video.ui.section.PlayerPinchDetentHapticPolicy()

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressedCount = event.changes.count { it.pressed }
                    // 3 指及以上留给系统/应用内三指截屏等手势，不误触发双指缩放。
                    if (pressedCount >= 3 && !transformActive) {
                        blockedByThreeOrMorePointers = true
                        observedMultiTouch = false
                        continue
                    }
                    if (blockedByThreeOrMorePointers) {
                        if (pressedCount == 0) break
                        continue
                    }
                    if (pressedCount == 2 || observedMultiTouch) event.changes.forEach { it.consume() }
                    if (pressedCount == 0) break
                    if (pressedCount != 2) {
                        multiTouchEnded = observedMultiTouch
                        continue
                    }
                    if (multiTouchEnded) continue

                    if (!observedMultiTouch) {
                        observedMultiTouch = true
                        detentPolicy.start(callbacks.getScale())
                        if (callbacks.isLongPressing()) callbacks.onCancelLongPress()
                        continue
                    }

                    val pan = event.calculatePan()
                    val zoom = event.calculateZoom()
                    totalPan += pan
                    val wasPinching = pinchActive
                    if (!pinchActive) {
                        totalZoom *= zoom
                        pinchActive = abs(1f - totalZoom) * event.calculateCentroidSize(useCurrent = false) >= touchSlop
                    }
                    val oldScale = callbacks.getScale()
                    val panDelta = if (transformActive) pan else totalPan
                    if (!transformActive) {
                        if (!pinchActive && !(isPlayerViewportZoomed(oldScale) && totalPan.getDistance() >= touchSlop)) continue
                        transformActive = true
                        callbacks.onCancelZoomSettle()
                        callbacks.onToggleOverlay(false)
                    }
                    val zoomFactor = when {
                        wasPinching -> zoom
                        pinchActive -> totalZoom
                        else -> 1f
                    }
                    if (zoomFactor == 1f && panDelta == Offset.Zero) continue
                    val updatedScale = applyPlayerPinchRubberBandScale(oldScale, zoomFactor)
                    detentPolicy.update(oldScale, updatedScale)?.let(callbacks.onZoomDetentCrossed)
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

                if (pinchActive) {
                    val videoSize = exoPlayer.videoSize
                    val fillScale = resolveFillZoomScale(
                        containerWidth = size.width,
                        containerHeight = size.height,
                        videoWidth = videoSize.width,
                        videoHeight = videoSize.height,
                    )
                    val releaseResult = resolvePinchZoomReleaseScale(
                        currentScale = callbacks.getScale(),
                        fillScale = fillScale,
                        snapEnabled = playerInteractionSettingsState.value.pinchZoomSnapAndBadgeEnabled,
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
            val currentScale = callbacks.getScale()
            if (currentScale < 1f || currentScale > 5f) {
                val clampedScale = currentScale.coerceIn(1f, 5f)
                callbacks.setScale(clampedScale)
                if (clampedScale <= 1f) {
                    callbacks.setPanX(0f)
                    callbacks.setPanY(0f)
                }
            }
        }
    }
    .pointerInput(bvid, exoPlayer, isCurrentPage, playerGesturesEnabled) {
        if (!isCurrentPage || !playerGesturesEnabled) return@pointerInput
        var totalDragDistanceX = 0f
        try {
            detectEdgeSafeHorizontalDragGestures(
                shouldIgnoreStart = { downOffset ->
                    if (callbacks.isLongPressing()) return@detectEdgeSafeHorizontalDragGestures true
                    val horizontalEdgePx = FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.dp.toPx()
                    val topEdgePx = FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.dp.toPx()
                    val bottomEdgePx = if (overlayVisibleState.value && !cleanScreenState.value) {
                        140.dp.toPx()
                    } else {
                        FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.dp.toPx()
                    }
                    shouldIgnoreVideoPlayerHorizontalEdgeDragStart(
                        offsetX = downOffset.x,
                        containerWidthPx = size.width.toFloat(),
                        isFullscreen = true,
                        edgeGestureExclusionPx = horizontalEdgePx,
                    ) || shouldIgnoreVideoPlayerDragStart(
                        offsetY = downOffset.y,
                        containerHeightPx = size.height.toFloat(),
                        topGestureExclusionPx = topEdgePx,
                        bottomGestureExclusionPx = bottomEdgePx,
                    )
                },
                onDragStart = {
                    callbacks.setSeekGestureActive(false)
                    totalDragDistanceX = 0f
                    if (callbacks.isLongPressing()) return@detectEdgeSafeHorizontalDragGestures
                    val duration = progressDurationState.value
                    if (
                        isCurrentPage &&
                        playerGesturesEnabled &&
                        duration > 0L &&
                        size.width > 0
                    ) {
                        val startPos = exoPlayer.currentPosition.coerceIn(0L, duration)
                        callbacks.setSeekStartPosition(startPos)
                        callbacks.setSeekTargetPosition(startPos)
                        callbacks.setSeekGestureActive(true)
                        if (seekGestureHapticPolicy.start(startPos, duration, SystemClock.uptimeMillis())) {
                            callbacks.triggerSeekHaptic(HapticType.LIGHT)
                        }
                    }
                },
                onDragEnd = {
                    try {
                        if (isCurrentPage && callbacks.isSeekGestureActive()) {
                            val targetPos = callbacks.getSeekTargetPosition()
                            if (shouldCommitGestureSeek(callbacks.getSeekStartPosition(), targetPos)) {
                                seekPlayerFromUserAction(exoPlayer, targetPos)
                                danmakuManager.seekTo(targetPos)
                                callbacks.onSeekCommitted(targetPos)
                            }
                        }
                    } finally {
                        callbacks.setSeekGestureActive(false)
                        totalDragDistanceX = 0f
                        seekGestureHapticPolicy.finish()
                    }
                },
                onDragCancel = {
                    callbacks.setSeekGestureActive(false)
                    totalDragDistanceX = 0f
                    seekGestureHapticPolicy.finish()
                },
                onHorizontalDrag = { _, dragAmount ->
                    if (callbacks.isLongPressing()) {
                        if (callbacks.isSeekGestureActive()) {
                            callbacks.setSeekGestureActive(false)
                            totalDragDistanceX = 0f
                            seekGestureHapticPolicy.finish()
                        }
                        return@detectEdgeSafeHorizontalDragGestures
                    }
                    val duration = progressDurationState.value
                    val interactionSettings = playerInteractionSettingsState.value
                    if (isCurrentPage && callbacks.isSeekGestureActive() && duration > 0L) {
                        totalDragDistanceX += dragAmount
                        val seekDelta = resolveHorizontalSeekDeltaMs(
                            totalDragDistanceX = totalDragDistanceX,
                            containerWidthPx = size.width.toFloat(),
                            gestureSensitivity = interactionSettings.gestureSensitivity,
                            durationMs = duration,
                            fixedSeekEnabled = interactionSettings.fullscreenSwipeSeekEnabled,
                            fixedSeekSeconds = interactionSettings.swipeSeekSeconds,
                        )
                        if (seekDelta != null) {
                            val targetPos = (callbacks.getSeekStartPosition() + seekDelta).coerceIn(0L, duration)
                            callbacks.setSeekTargetPosition(targetPos)
                        }
                        if (seekGestureHapticPolicy.update(callbacks.getSeekTargetPosition(), SystemClock.uptimeMillis())) {
                            callbacks.triggerSeekHaptic(HapticType.GESTURE_STEP)
                        }
                    }
                },
            )
        } finally {
            callbacks.setSeekGestureActive(false)
            seekGestureHapticPolicy.finish()
        }
    }
    .pointerInput(isCurrentPage, playerGesturesEnabled, danmakuManager) {
        if (!isCurrentPage || !playerGesturesEnabled) return@pointerInput
        detectPlayerTapGestures(
            doubleTapSlopPx = ViewConfiguration.get(context).scaledDoubleTapSlop.toFloat(),
            captureSingleTap = { offset ->
                if (playerGesturesEnabled && isCurrentPage && danmakuEnabledState.value && !cleanScreenState.value &&
                    !isPlayerViewportZoomed(callbacks.getScale())
                ) danmakuManager.captureTap(danmakuTapCoordinates.value, offset) else null
            },
            onPressEnd = {
                if (callbacks.isLongPressing()) {
                    callbacks.onCancelLongPress()
                }
            },
            onTap = {
                if (!playerGesturesEnabled || !isCurrentPage) return@detectPlayerTapGestures
                when (
                    resolvePortraitSingleTapOutcome(
                        cleanScreen = cleanScreenState.value,
                        singleTapAction = playerInteractionSettingsState.value.portraitSingleTapAction,
                    )
                ) {
                    PortraitSingleTapOutcome.ExitCleanScreen -> callbacks.onExitCleanScreen()
                    PortraitSingleTapOutcome.ToggleControls -> {
                        callbacks.onToggleOverlay(!overlayVisibleState.value)
                    }
                    PortraitSingleTapOutcome.TogglePlayPauseAndEnsureControlsVisible -> {
                        callbacks.triggerLockHaptic(HapticType.LIGHT)
                        togglePlayerPlaybackFromUserAction(exoPlayer)
                        if (!overlayVisibleState.value) {
                            callbacks.onToggleOverlay(true)
                        }
                    }
                }
            },
            onDoubleTap = { offset ->
                if (!playerGesturesEnabled || !isCurrentPage) {
                    return@detectPlayerTapGestures
                }
                val screenWidth = size.width.toFloat()
                val relativeX = if (screenWidth > 0f) offset.x / screenWidth else 0.5f
                when (
                    resolveFullscreenDoubleTapAction(
                        relativeX = relativeX,
                        doubleTapSeekEnabled = doubleTapSeekEnabledState.value,
                        playWhenReady = exoPlayer.playWhenReady,
                        isPlaying = exoPlayer.isPlaying,
                        playbackState = exoPlayer.playbackState,
                    )
                ) {
                    FullscreenDoubleTapAction.SeekBackward -> {
                        callbacks.triggerSeekHaptic(HapticType.LIGHT)
                        val backwardSeconds = seekBackwardSecondsState.value
                        val newPos = resolveRelativeSeekTargetPosition(
                            currentPositionMs = exoPlayer.currentPosition,
                            deltaMs = -(backwardSeconds * 1000L),
                            durationMs = exoPlayer.duration,
                        )
                        seekPlayerFromUserAction(exoPlayer, newPos)
                        danmakuManager.seekTo(newPos)
                        callbacks.onSeekCommitted(newPos)
                        callbacks.onSeekFeedback(-backwardSeconds)
                    }
                    FullscreenDoubleTapAction.SeekForward -> {
                        callbacks.triggerSeekHaptic(HapticType.LIGHT)
                        val forwardSeconds = seekForwardSecondsState.value
                        val newPos = resolveRelativeSeekTargetPosition(
                            currentPositionMs = exoPlayer.currentPosition,
                            deltaMs = forwardSeconds * 1000L,
                            durationMs = exoPlayer.duration,
                        )
                        seekPlayerFromUserAction(exoPlayer, newPos)
                        danmakuManager.seekTo(newPos)
                        callbacks.onSeekCommitted(newPos)
                        callbacks.onSeekFeedback(forwardSeconds)
                    }
                    FullscreenDoubleTapAction.TogglePlayPause -> {
                        callbacks.triggerLockHaptic(HapticType.LIGHT)
                        togglePlayerPlaybackFromUserAction(exoPlayer)
                    }
                }
            },
            onLongPress = { offset ->
                if (!playerGesturesEnabled || !isCurrentPage) return@detectPlayerTapGestures
                val origin = exoPlayer.playbackParameters
                val applied = resolveLongPressPlaybackParameters(
                    requestedSpeed = longPressSpeedState.value,
                    currentAudioQuality = currentAudioQualityState.value,
                )
                callbacks.onStartLongPress(origin, applied, offset)
            },
            onLongPressDrag = { position, delta ->
                if (!playerGesturesEnabled || !isCurrentPage || !callbacks.isLongPressing()) {
                    return@detectPlayerTapGestures
                }
                if (delta.x != 0f || delta.y != 0f) {
                    callbacks.onLongPressDrag(
                        position,
                        delta,
                        size.width.toFloat(),
                        size.height.toFloat(),
                    )
                }
            },
        )
    }
