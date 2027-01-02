@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.ui.section

import kotlinx.coroutines.launch

import android.os.Build
import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import com.android.purebilibili.core.ui.AppTopTabPresentation
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.player.playbackWindowMinimumLifecycle
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.resolveDanmakuSettingsScope
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.AppFoldableDisplayRole
import com.android.purebilibili.core.util.shouldUsePhonePlayerOrientation
import com.android.purebilibili.feature.video.playback.next.episodesInPublishOrder
import com.android.purebilibili.feature.video.playback.session.PlaybackSeekSessionState
import com.android.purebilibili.feature.video.playback.session.shouldUsePlaybackSeekSessionPosition
import kotlin.math.abs
import kotlin.math.roundToInt

internal const val INITIAL_PLAYER_CONTROLS_VISIBLE = false
internal const val INITIAL_PLAYER_CHROME_AUTO_HIDE_HANDLED = true

internal fun resolvePlayerInteractionIdentity(
    routeBvid: String,
    playbackBvid: String?,
    playbackCid: Long?
): String {
    val effectiveBvid = playbackBvid?.takeIf { it.isNotBlank() } ?: routeBvid
    return "${effectiveBvid}_${playbackCid?.coerceAtLeast(0L) ?: 0L}"
}

enum class VideoGestureMode { None, Brightness, Volume, Seek, SwipeToFullscreen, SwipeSwitchEpisode }

private const val PLAYBACK_STALL_LOG_THRESHOLD_MS = 700L

internal enum class OpeningCoverLoad {
    Loading, Decoded, Failed;

    fun keepPreview(imageAlpha: Float): Boolean = this != Decoded || imageAlpha < 1f

    fun usePlayButtonAsFallback(hasRequest: Boolean, hasPreview: Boolean): Boolean =
        !hasPreview && (!hasRequest || this == Failed)
}

private const val VIDEO_PLAYER_COVER_FADE_ENTER_DURATION_MILLIS = 200
// 封面退出时长不再固定：由 surface 淡入时长派生，保证两者同一条时间轴（见
// resolveVideoPlayerCoverMotionSpec）。历史上这里是 300ms，比 surface 的 140ms 慢，
// 中间的「已不透明 surface + 半透明封面」窗口就是进场时视频位置「叠一层黑」的来源。
private const val VIDEO_PLAYER_SURFACE_REVEAL_DURATION_MILLIS = 140
private const val LONG_PRESS_SPEED_UNLOCK_HOLD_MS = 1_000L

internal const val LONG_PRESS_SPEED_LOCK_ZONE_HEIGHT_DP = 96
internal const val FOREGROUND_SURFACE_RECOVERY_DELAY_MS = 80L
internal const val FOREGROUND_SURFACE_RECOVERY_TIMEOUT_MS = 1200L

/**
 * Shared card-return 期间，播放器内层封面必须与外层 shared shell 使用同一来源卡圆角。
 *
 * 否则外层 overlay 已按来源卡裁切、内层封面仍按播放器圆角裁切，卸层落位时会发生
 * 一帧的双重形变，看起来像封面轻微抖动。
 */
internal fun resolveVideoPlayerCoverCornerDp(
    sourceCornerDp: Int,
    playerCornerDp: Int,
    preserveSourceCardCornerDuringSharedReturn: Boolean,
): Int {
    return if (preserveSourceCardCornerDuringSharedReturn) {
        sourceCornerDp.coerceAtLeast(0)
    } else {
        playerCornerDp.coerceAtLeast(0)
    }
}

internal data class LongPressSpeedLockSensitivityPolicy(
    val lockZoneHeightDp: Int,
    val minDragDistanceDp: Int
)

internal data class LongPressSpeedLockZoneVisualPolicy(
    val zoneFillAlpha: Float,
    val borderAlpha: Float,
    val edgeGradientAlpha: Float,
    val centerMarkerAlpha: Float,
    val edgeGradientHeightDp: Int,
    val centerMarkerHeightDp: Int,
    val centerMarkerWidthFraction: Float,
    val bottomVisualOffsetDp: Int
)

internal data class LongPressSpeedStartDecision(
    val originalPlaybackParameters: PlaybackParameters,
    val targetPlaybackParameters: PlaybackParameters,
    val clearExistingLock: Boolean
)

internal fun resolveLongPressSpeedLockZoneVisualPolicy(): LongPressSpeedLockZoneVisualPolicy {
    return LongPressSpeedLockZoneVisualPolicy(
        zoneFillAlpha = 0f,
        borderAlpha = 0f,
        edgeGradientAlpha = 0.24f,
        centerMarkerAlpha = 0.68f,
        edgeGradientHeightDp = 16,
        centerMarkerHeightDp = 4,
        centerMarkerWidthFraction = 0.22f,
        bottomVisualOffsetDp = 0
    )
}

internal fun resolveSubtitleBottomOffsetPx(
    isFullscreen: Boolean,
    controlsVisible: Boolean,
    positionLocked: Boolean = false,
    navigationInsetPx: Int,
    bottomControlsHeightPx: Int,
    density: Float,
    persistentBottomOverlayHeightPx: Int = 0,
): Int {
    val safeDensity = density.takeIf { it.isFinite() && it > 0f } ?: 1f
    fun dp(value: Int): Int = (value * safeDensity).roundToInt()
    val safeInset = if (isFullscreen) navigationInsetPx.coerceAtLeast(0) else 0
    val baseOffset = if (!isFullscreen && (!controlsVisible || positionLocked)) {
        dp(32)
    } else if (controlsVisible && !positionLocked) {
        maxOf(safeInset + bottomControlsHeightPx.coerceAtLeast(0) + dp(8), dp(56))
    } else {
        maxOf(safeInset + dp(16), dp(24))
    }
    return if (persistentBottomOverlayHeightPx > 0) {
        maxOf(baseOffset, safeInset + persistentBottomOverlayHeightPx + dp(8))
    } else baseOffset
}

internal fun resolveLongPressSpeedLockSensitivityPolicy(
    isFullscreen: Boolean
): LongPressSpeedLockSensitivityPolicy {
    return if (isFullscreen) {
        LongPressSpeedLockSensitivityPolicy(
            lockZoneHeightDp = LONG_PRESS_SPEED_LOCK_ZONE_HEIGHT_DP,
            minDragDistanceDp = 24
        )
    } else {
        LongPressSpeedLockSensitivityPolicy(
            lockZoneHeightDp = 36,
            minDragDistanceDp = 72
        )
    }
}

internal fun resolveGestureSeekableDurationMs(
    playbackDurationMs: Long,
    fallbackDurationMs: Long
): Long {
    return if (playbackDurationMs > 0L) {
        playbackDurationMs
    } else {
        fallbackDurationMs.coerceAtLeast(0L)
    }
}

internal fun shouldKeepVideoPlaybackAwake(
    playWhenReady: Boolean,
    isPlaying: Boolean,
    playbackState: Int
): Boolean {
    // READY 仍可能因音频焦点等原因被抑制，此时 playWhenReady 只表示恢复意图。
    return playWhenReady && (playbackState == Player.STATE_BUFFERING ||
        (playbackState == Player.STATE_READY && isPlaying))
}


internal fun shouldIgnoreVideoPlayerDragStart(
    offsetY: Float,
    containerHeightPx: Float,
    topGestureExclusionPx: Float,
    bottomGestureExclusionPx: Float
): Boolean {
    if (containerHeightPx <= 0f) return false
    val clampedTopExclusionPx = topGestureExclusionPx.coerceIn(0f, containerHeightPx)
    val clampedBottomExclusionPx = bottomGestureExclusionPx.coerceIn(0f, containerHeightPx)
    return offsetY < clampedTopExclusionPx ||
        offsetY >= (containerHeightPx - clampedBottomExclusionPx)
}

internal fun shouldIgnoreVideoPlayerHorizontalEdgeDragStart(
    offsetX: Float,
    containerWidthPx: Float,
    isFullscreen: Boolean,
    edgeGestureExclusionPx: Float,
): Boolean {
    if (!isFullscreen || containerWidthPx <= 0f) return false
    val exclusion = edgeGestureExclusionPx.coerceIn(0f, containerWidthPx / 2f)
    return offsetX < exclusion || offsetX >= containerWidthPx - exclusion
}

internal const val INLINE_PLAYER_TOP_GESTURE_EXCLUSION_DP = 24
internal const val INLINE_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP = 12
internal const val FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP = 48
internal const val FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP = 56

internal data class VideoPlayerGestureVerticalExclusions(
    val topPx: Float,
    val bottomPx: Float
)

internal fun resolveVideoPlayerGestureVerticalExclusions(
    containerHeightPx: Float,
    isFullscreen: Boolean,
    controlsVisible: Boolean,
    requestedBottomControlsExclusionPx: Float,
    inlineTopExclusionPx: Float,
    inlineBottomExclusionPx: Float,
    fullscreenEdgeExclusionPx: Float,
    fullscreenBottomExclusionPx: Float = fullscreenEdgeExclusionPx,
): VideoPlayerGestureVerticalExclusions {
    if (containerHeightPx <= 0f) {
        return VideoPlayerGestureVerticalExclusions(0f, 0f)
    }
    val requestedTop = if (isFullscreen) fullscreenEdgeExclusionPx else inlineTopExclusionPx
    val requestedBottom = when {
        isFullscreen && controlsVisible ->
            maxOf(fullscreenBottomExclusionPx, requestedBottomControlsExclusionPx)
        isFullscreen -> fullscreenBottomExclusionPx
        else -> inlineBottomExclusionPx
    }
    val maximumCombinedExclusion = containerHeightPx * 0.5f
    val combined = (requestedTop + requestedBottom).coerceAtLeast(0f)
    if (combined <= maximumCombinedExclusion || combined <= 0f) {
        return VideoPlayerGestureVerticalExclusions(requestedTop, requestedBottom)
    }
    val scale = maximumCombinedExclusion / combined
    return VideoPlayerGestureVerticalExclusions(
        topPx = requestedTop * scale,
        bottomPx = requestedBottom * scale
    )
}

internal fun resolveEffectivePlaybackSpeed(
    requestedSpeed: Float,
    currentAudioQuality: Int
): Float {
    return requestedSpeed.coerceAtLeast(0.1f)
}

internal fun resolveSpeedSafePlaybackParameters(
    requestedSpeed: Float,
    currentAudioQuality: Int
): PlaybackParameters {
    return PlaybackParameters(
        resolveEffectivePlaybackSpeed(
            requestedSpeed = requestedSpeed,
            currentAudioQuality = currentAudioQuality
        ),
        1.0f
    )
}

internal fun resolveEffectiveLongPressSpeed(
    requestedSpeed: Float,
    currentAudioQuality: Int
): Float {
    return resolveEffectivePlaybackSpeed(
        requestedSpeed = requestedSpeed,
        currentAudioQuality = currentAudioQuality
    )
}

internal fun resolveLongPressPlaybackParameters(
    requestedSpeed: Float,
    currentAudioQuality: Int
): PlaybackParameters {
    return resolveSpeedSafePlaybackParameters(
        requestedSpeed = requestedSpeed,
        currentAudioQuality = currentAudioQuality
    )
}

internal fun resolveLongPressSpeedStartDecision(
    currentPlaybackParameters: PlaybackParameters,
    previousOriginalPlaybackParameters: PlaybackParameters,
    longPressSpeedLocked: Boolean,
    requestedSpeed: Float,
    currentAudioQuality: Int
): LongPressSpeedStartDecision {
    return LongPressSpeedStartDecision(
        originalPlaybackParameters = if (longPressSpeedLocked) {
            previousOriginalPlaybackParameters
        } else {
            currentPlaybackParameters
        },
        targetPlaybackParameters = if (longPressSpeedLocked) {
            resolveLongPressPlaybackParameters(
                requestedSpeed = currentPlaybackParameters.speed,
                currentAudioQuality = currentAudioQuality
            )
        } else {
            resolveLongPressPlaybackParameters(
                requestedSpeed = requestedSpeed,
                currentAudioQuality = currentAudioQuality
            )
        },
        clearExistingLock = false
    )
}

internal fun shouldShowHiResLongPressCompatHint(
    requestedSpeed: Float,
    effectiveSpeed: Float,
    hasShownHint: Boolean
): Boolean {
    if (hasShownHint) return false
    return requestedSpeed - effectiveSpeed > 0.001f
}

internal fun shouldShowLongPressSpeedLockHint(
    hintRequested: Boolean,
    isLongPressing: Boolean,
    isInPipMode: Boolean,
): Boolean {
    return hintRequested && !isLongPressing && !isInPipMode
}

internal fun shouldShowLongPressSpeedFeedback(
    isLongPressing: Boolean,
    isPlaybackSurfaceActive: Boolean,
    hintDismissed: Boolean,
    hintHidden: Boolean,
): Boolean = isLongPressing && isPlaybackSurfaceActive && !hintDismissed && !hintHidden

/**
 * 长按倍速浮层上的关闭（×）按钮。
 *
 * 默认关闭：第二指点 × 会打断长按手势（多点触控/抬手），容易把加速弄没。
 * 该开关不进设置页 UI，仅作隐藏偏好（adb / 备份 / 调试）。
 */
internal fun shouldShowLongPressSpeedHintCloseButton(
    closeButtonEnabled: Boolean,
): Boolean = closeButtonEnabled

internal fun shouldEnableLongPressSpeedGesture(
    isScreenLocked: Boolean,
    isMultiTouchActive: Boolean
): Boolean {
    return !isScreenLocked && !isMultiTouchActive
}

internal fun isPlayerViewportZoomed(scale: Float): Boolean = scale > 1.01f

internal fun shouldEnableViewportTransformGesture(
    isScreenLocked: Boolean,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    isVerticalVideo: Boolean,
): Boolean {
    return !isScreenLocked && (isFullscreen || isPortraitFullscreen || isVerticalVideo)
}

fun resolveSystemStreamVolumeFromGesture(
    startVolumeStep: Int,
    maxVolumeStep: Int,
    totalDragDistanceY: Float,
    screenHeightPx: Float,
    gestureSensitivity: Float
): Int {
    if (maxVolumeStep <= 0 || screenHeightPx <= 0f) return 0
    val deltaStep = (-totalDragDistanceY / screenHeightPx * maxVolumeStep * gestureSensitivity)
        .roundToInt()
    return (startVolumeStep + deltaStep).coerceIn(0, maxVolumeStep)
}

/**
 * Incremental vertical drag level update clamped to 0..1 on every frame so brightness/volume
 * starts without a post-slop jump and reverses immediately at 0% / 100% with no dead zone.
 */
internal fun resolveIncrementalLevelGestureValue(
    currentFraction: Float,
    dragDeltaY: Float,
    gestureHeightPx: Float,
    gestureSensitivity: Float,
): Float {
    val clampedCurrent = currentFraction.coerceIn(0f, 1f)
    if (gestureHeightPx <= 0f || !dragDeltaY.isFinite() || !gestureSensitivity.isFinite()) {
        return clampedCurrent
    }
    val deltaFraction = -dragDeltaY / gestureHeightPx * gestureSensitivity
    return (clampedCurrent + deltaFraction).coerceIn(0f, 1f)
}

internal const val VOLUME_GESTURE_CAP_REENTER_UNLOCK_WINDOW_MS = 3_000L
internal const val VOLUME_GESTURE_CAP_HOLD_UNLOCK_MS = 600L

internal data class VolumeGestureCapDecision(
    val appliedFraction: Float,
    val hitCap: Boolean = false,
    val unlockedByReenter: Boolean = false,
)

/**
 * 解析当前主题下生效的单次滑动音量上限比例（0.1f..1.0f；1.0f 表示不限制）。
 */
internal fun resolveEffectiveVolumeGestureCapFraction(
    maxPercent: Int,
    darkCapEnabled: Boolean,
    darkMaxPercent: Int,
    isDarkTheme: Boolean,
): Float {
    val activePercent = if (isDarkTheme && darkCapEnabled) {
        darkMaxPercent
    } else {
        maxPercent
    }
    return (activePercent.coerceIn(10, 100) / 100f).coerceIn(0.1f, 1f)
}

/**
 * 计算单次滑动音量上限的钳位与解锁决策：
 * - 向下调音量永不拦截；
 * - 起滑时当前音量已高于上限时，不强制拉低，本次手势自由调节；
 * - 从 <= 上限 上滑触顶时：若距离上次触顶在 [reenterUnlockWindowMs] 内再次上滑则自动解锁；
 *   否则钳位到上限，等待再次上滑或长按停留解锁。
 */
internal fun resolveCappedVolumeGestureFraction(
    currentFraction: Float,
    proposedFraction: Float,
    startFraction: Float,
    capFraction: Float,
    isUnlockedForGesture: Boolean,
    nowMs: Long,
    lastCapHitAtMs: Long,
    reenterUnlockWindowMs: Long = VOLUME_GESTURE_CAP_REENTER_UNLOCK_WINDOW_MS,
): VolumeGestureCapDecision {
    val clampedCurrent = currentFraction.coerceIn(0f, 1f)
    val clampedProposed = proposedFraction.coerceIn(0f, 1f)
    val clampedCap = capFraction.coerceIn(0.1f, 1f)
    if (clampedCap >= 0.999f || isUnlockedForGesture || startFraction > clampedCap) {
        return VolumeGestureCapDecision(appliedFraction = clampedProposed)
    }
    if (clampedProposed <= clampedCurrent || clampedProposed <= clampedCap) {
        return VolumeGestureCapDecision(appliedFraction = clampedProposed)
    }
    val withinReenterWindow = lastCapHitAtMs > 0L &&
        nowMs >= lastCapHitAtMs &&
        (nowMs - lastCapHitAtMs) <= reenterUnlockWindowMs
    if (withinReenterWindow) {
        return VolumeGestureCapDecision(
            appliedFraction = clampedProposed,
            unlockedByReenter = true,
        )
    }
    return VolumeGestureCapDecision(
        appliedFraction = clampedCap,
        hitCap = true,
    )
}

/**
 * 轻量级单次滑动音量上限会话控制器，供番剧/直播/离线/外链等播放器手势宿主共用，
 * 保持与主播放器一致的触顶钳位、停留 600ms 震动解锁与 3 秒内再次上滑解锁体验。
 */
internal class VolumeGestureCapSession {
    private var lastCapHitAtMs: Long = 0L
    private var unlockedForGesture: Boolean = false
    private var hitDuringGesture: Boolean = false
    private var startFraction: Float = 0f
    private var holdUnlockJob: kotlinx.coroutines.Job? = null

    fun onStart(initialFraction: Float) {
        holdUnlockJob?.cancel()
        holdUnlockJob = null
        unlockedForGesture = false
        hitDuringGesture = false
        startFraction = initialFraction.coerceIn(0f, 1f)
    }

    fun onEnd(wasVolumeGesture: Boolean) {
        holdUnlockJob?.cancel()
        holdUnlockJob = null
        if (wasVolumeGesture && hitDuringGesture && !unlockedForGesture) {
            lastCapHitAtMs = android.os.SystemClock.elapsedRealtime()
        }
    }

    fun onCancel() {
        holdUnlockJob?.cancel()
        holdUnlockJob = null
    }

    fun applyDrag(
        currentFraction: Float,
        proposedFraction: Float,
        capFraction: Float,
        context: android.content.Context,
        scope: kotlinx.coroutines.CoroutineScope,
        haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
        isStillInVolumeGesture: () -> Boolean,
    ): Float {
        val nowMs = android.os.SystemClock.elapsedRealtime()
        val decision = resolveCappedVolumeGestureFraction(
            currentFraction = currentFraction,
            proposedFraction = proposedFraction,
            startFraction = startFraction,
            capFraction = capFraction,
            isUnlockedForGesture = unlockedForGesture,
            nowMs = nowMs,
            lastCapHitAtMs = lastCapHitAtMs,
        )
        if (decision.unlockedByReenter) {
            unlockedForGesture = true
            lastCapHitAtMs = 0L
            holdUnlockJob?.cancel()
            holdUnlockJob = null
            haptic.performHapticFeedback(
                androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
            )
            com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                context,
                context.getString(com.android.purebilibili.R.string.w20_pb_vol_cap_unlocked_toast),
            )
        } else if (decision.hitCap) {
            if (!hitDuringGesture) {
                hitDuringGesture = true
                haptic.performHapticFeedback(
                    androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                )
                val capPct = (capFraction * 100f).roundToInt()
                com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                    context,
                    context.getString(com.android.purebilibili.R.string.w20_pb_vol_cap_hit_toast_fmt, capPct),
                )
            }
            if (holdUnlockJob?.isActive != true) {
                holdUnlockJob = scope.launch {
                    kotlinx.coroutines.delay(VOLUME_GESTURE_CAP_HOLD_UNLOCK_MS)
                    if (isStillInVolumeGesture() && !unlockedForGesture) {
                        unlockedForGesture = true
                        lastCapHitAtMs = 0L
                        haptic.performHapticFeedback(
                            androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                        )
                        com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                            context,
                            context.getString(com.android.purebilibili.R.string.w20_pb_vol_cap_unlocked_toast),
                        )
                    }
                }
            }
        } else if (proposedFraction < capFraction - 0.01f) {
            holdUnlockJob?.cancel()
            holdUnlockJob = null
        }
        return decision.appliedFraction
    }
}

/**
 * Maps a continuous 0..1 UI volume fraction to Android's discrete stream step while keeping
 * displayed 0% strictly muted (step 0) and displayed 1%..100% strictly audible (>= step 1).
 */
internal fun resolveVolumeStreamStepFromContinuousFraction(
    volumeFraction: Float,
    maxVolumeStep: Int,
): Int {
    if (maxVolumeStep <= 0) return 0
    val clamped = volumeFraction.coerceIn(0f, 1f)
    val displayedPercent = (clamped * 100f).roundToInt().coerceIn(0, 100)
    if (displayedPercent == 0) return 0
    return (clamped * maxVolumeStep).roundToInt().coerceIn(1, maxVolumeStep)
}

/**
 * Gates window/system brightness writes so the HUD tracks continuously at 120Hz while
 * avoiding redundant WindowManager IPC and still guaranteeing exact 0% / 100% endpoints.
 */
internal fun shouldApplyGestureBrightnessUpdate(
    targetFraction: Float,
    lastAppliedFraction: Float,
    minDelta: Float = 0.01f,
): Boolean {
    val clamped = targetFraction.coerceIn(0f, 1f)
    if (!lastAppliedFraction.isFinite() || lastAppliedFraction < 0f) return true
    if ((clamped == 0f && lastAppliedFraction > 0f) || (clamped == 1f && lastAppliedFraction < 1f)) {
        return true
    }
    return abs(clamped - lastAppliedFraction) >= minDelta
}

internal fun shouldTriggerPinchExitFullscreen(
    isFullscreen: Boolean,
    isScreenLocked: Boolean,
    twoFingerSpeedAxisLocked: Boolean,
    currentViewportScale: Float,
    cumulativeZoom: Float,
    minExitZoom: Float = 0.82f
): Boolean {
    if (!isFullscreen || isScreenLocked) return false
    if (twoFingerSpeedAxisLocked) return false
    if (currentViewportScale > 1.01f) return false
    return cumulativeZoom < minExitZoom.coerceIn(0.1f, 1.0f)
}

internal fun shouldLockLongPressSpeedInTargetZone(
    longPressSpeedLockEnabled: Boolean = true,
    isLongPressing: Boolean,
    alreadyLocked: Boolean,
    currentPointerY: Float,
    containerHeightPx: Float,
    lockZoneHeightPx: Float,
    accumulatedDragYPx: Float = 0f,
    minDragDistancePx: Float = 0f
): Boolean {
    if (!longPressSpeedLockEnabled) return false
    if (!isLongPressing || alreadyLocked) return false
    if (containerHeightPx <= 0f || lockZoneHeightPx <= 0f) return false
    if (abs(accumulatedDragYPx) < minDragDistancePx.coerceAtLeast(0f)) return false
    val clampedZoneHeightPx = lockZoneHeightPx.coerceAtMost(containerHeightPx * 0.25f)
    return currentPointerY <= clampedZoneHeightPx ||
        currentPointerY >= containerHeightPx - clampedZoneHeightPx
}

internal fun shouldConsumeExclusiveLongPressSpeedDrag(
    isLongPressing: Boolean,
    longPressSpeedLocked: Boolean
): Boolean {
    return isLongPressing && !longPressSpeedLocked
}

internal fun shouldBypassPlaybackSeekSessionProgressOverride(
    isLongPressing: Boolean,
    longPressSpeedLocked: Boolean
): Boolean {
    return isLongPressing || longPressSpeedLocked
}

internal fun resolveProgressDisplayOverridePositionMs(
    seekSession: PlaybackSeekSessionState,
    pendingPlaybackTransitionPositionMs: Long?,
    isLongPressing: Boolean,
    longPressSpeedLocked: Boolean
): Long? {
    if (shouldBypassPlaybackSeekSessionProgressOverride(isLongPressing, longPressSpeedLocked)) {
        return pendingPlaybackTransitionPositionMs
    }
    return if (shouldUsePlaybackSeekSessionPosition(seekSession)) {
        seekSession.sliderPositionMs
    } else {
        pendingPlaybackTransitionPositionMs
    }
}

internal fun resolveGestureSeekStartPositionMs(
    seekSession: PlaybackSeekSessionState,
    playbackPositionMs: Long
): Long {
    return if (seekSession.isSliderMoving) {
        seekSession.sliderPositionMs
    } else {
        playbackPositionMs.coerceAtLeast(0L)
    }
}

internal fun shouldUnlockLockedLongPressSpeedFromRightDownDrag(
    longPressSpeedLocked: Boolean,
    isLongPressing: Boolean,
    lockedAtGestureStart: Boolean,
    startX: Float,
    startY: Float,
    currentY: Float,
    containerWidthPx: Float,
    holdDurationMs: Long,
    minDownDragPx: Float,
    minHoldDurationMs: Long = LONG_PRESS_SPEED_UNLOCK_HOLD_MS
): Boolean {
    if (!longPressSpeedLocked || !isLongPressing || !lockedAtGestureStart) return false
    if (containerWidthPx <= 0f || startX < containerWidthPx * 0.5f) return false
    if (holdDurationMs < minHoldDurationMs.coerceAtLeast(0L)) return false
    return currentY - startY >= minDownDragPx.coerceAtLeast(0f)
}

/**
 * 已锁定倍速后再次长按时的统一解锁判定：
 * 1. 对称解锁：新一次长按（[lockedAtGestureStart]=true）上下拖入顶部/底部锁速区且超过最小拖动距离即解锁，
 *    与锁速手势完全对称，不再局限于右半屏和 1 秒等待；
 * 2. 兼容保留原有的“右半屏长按满 1 秒后下滑”解锁手势。
 * 同一次长按刚触发锁速时（[lockedAtGestureStart]=false）始终返回 false，防止刚锁定即误解锁。
 */
internal fun shouldUnlockLockedLongPressSpeed(
    longPressSpeedLocked: Boolean,
    isLongPressing: Boolean,
    lockedAtGestureStart: Boolean,
    startX: Float,
    startY: Float,
    currentY: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
    lockZoneHeightPx: Float,
    accumulatedDragYPx: Float,
    holdDurationMs: Long,
    minDragDistancePx: Float,
    minHoldDurationMs: Long = LONG_PRESS_SPEED_UNLOCK_HOLD_MS,
): Boolean {
    if (!longPressSpeedLocked || !isLongPressing || !lockedAtGestureStart) return false
    if (shouldUnlockLockedLongPressSpeedFromRightDownDrag(
            longPressSpeedLocked = longPressSpeedLocked,
            isLongPressing = isLongPressing,
            lockedAtGestureStart = lockedAtGestureStart,
            startX = startX,
            startY = startY,
            currentY = currentY,
            containerWidthPx = containerWidthPx,
            holdDurationMs = holdDurationMs,
            minDownDragPx = minDragDistancePx,
            minHoldDurationMs = minHoldDurationMs,
        )
    ) {
        return true
    }
    if (containerHeightPx <= 0f || lockZoneHeightPx <= 0f) return false
    val safeMinDragPx = minDragDistancePx.coerceAtLeast(0f)
    val effectiveDragY = maxOf(abs(accumulatedDragYPx), abs(currentY - startY))
    if (effectiveDragY < safeMinDragPx) return false
    val clampedZoneHeightPx = lockZoneHeightPx.coerceAtMost(containerHeightPx * 0.25f)
    return currentY <= clampedZoneHeightPx ||
        currentY >= containerHeightPx - clampedZoneHeightPx
}

internal fun shouldShowLongPressSpeedUnlockHint(
    visible: Boolean,
    longPressSpeedLocked: Boolean,
    isManualSwitchFeedback: Boolean,
): Boolean = visible && longPressSpeedLocked && !isManualSwitchFeedback

internal fun shouldReapplyLockedLongPressSpeed(
    longPressSpeedLocked: Boolean,
    isLongPressing: Boolean,
    observedPlaybackSpeed: Float,
    lockedLongPressSpeed: Float
): Boolean {
    return longPressSpeedLocked &&
        !isLongPressing &&
        abs(observedPlaybackSpeed - lockedLongPressSpeed) > 0.001f
}

internal fun shouldClearLockedLongPressSpeedForExplicitSpeedChange(
    longPressSpeedLocked: Boolean,
    isLongPressing: Boolean
): Boolean {
    return longPressSpeedLocked && !isLongPressing
}

internal fun shouldRestorePlaybackParametersAfterLongPressRelease(
    wasLongPressing: Boolean,
    longPressSpeedLocked: Boolean,
    gestureEnded: Boolean
): Boolean {
    return gestureEnded && wasLongPressing && !longPressSpeedLocked
}

internal fun resolveVerticalGestureMode(
    isFullscreen: Boolean,
    isSwipeUp: Boolean,
    startX: Float,
    leftZoneEnd: Float,
    rightZoneStart: Float,
    portraitSwipeToFullscreenEnabled: Boolean,
    centerSwipeToFullscreenEnabled: Boolean,
    slideVolumeBrightnessEnabled: Boolean = true,
    reverseGesture: Boolean = false,
    fullscreenCollectionSwipeSwitchAvailable: Boolean = false,
): VideoGestureMode {
    if (!slideVolumeBrightnessEnabled && startX < leftZoneEnd) {
        return VideoGestureMode.None
    }
    if (!slideVolumeBrightnessEnabled && startX > rightZoneStart) {
        return VideoGestureMode.None
    }
    val matchesPortraitFullscreenDirection = if (reverseGesture) !isSwipeUp else isSwipeUp
    return when {
        startX < leftZoneEnd -> VideoGestureMode.Brightness
        startX > rightZoneStart -> VideoGestureMode.Volume
        else -> when {
            isFullscreen && fullscreenCollectionSwipeSwitchAvailable -> VideoGestureMode.SwipeSwitchEpisode
            centerSwipeToFullscreenEnabled ||
                (!isFullscreen && portraitSwipeToFullscreenEnabled && matchesPortraitFullscreenDirection) ->
                VideoGestureMode.SwipeToFullscreen
            else -> VideoGestureMode.None
        }
    }
}

internal val FullscreenSwipeEpisodeDragThresholdDp = 56.dp

internal data class FullscreenSwipeEpisodeTarget(
    val entry: com.android.purebilibili.feature.video.ui.overlay.PiliEpisodeNavigationEntry,
    val displayLabel: String,
    val coverUrl: String = "",
    val ownerName: String = "",
    val ownerFace: String = "",
    val badgeText: String = "",
)

internal fun resolveFullscreenCollectionSwipeSwitchAvailable(
    collectionSwipeSwitchEnabled: Boolean,
    hasExternalPlaylist: Boolean,
    pagesCount: Int,
    seasonEpisodesCount: Int,
): Boolean {
    return collectionSwipeSwitchEnabled &&
        !hasExternalPlaylist &&
        (pagesCount > 1 || seasonEpisodesCount > 1)
}

internal fun resolveSwipeSwitchEpisodeProgress(
    totalDragDistanceY: Float,
    thresholdPx: Float,
): Float {
    if (thresholdPx <= 0f) return 0f
    return (abs(totalDragDistanceY) / thresholdPx).coerceIn(0f, 1f)
}

internal fun resolveSwipeSwitchEpisodeCommitThresholdPx(
    containerHeightPx: Float,
    minThresholdPx: Float,
): Float {
    return maxOf(minThresholdPx, containerHeightPx * 0.20f).coerceAtLeast(1f)
}

internal fun shouldCommitFullscreenSwipeEpisode(
    totalDragDistanceY: Float,
    containerHeightPx: Float,
    minThresholdPx: Float,
): Boolean {
    val commitThreshold = resolveSwipeSwitchEpisodeCommitThresholdPx(
        containerHeightPx = containerHeightPx,
        minThresholdPx = minThresholdPx,
    )
    return abs(totalDragDistanceY) >= commitThreshold
}

internal fun resolveSwipeSwitchEpisodeTranslationYPx(
    totalDragDistanceY: Float,
    containerHeightPx: Float,
    hasTarget: Boolean,
): Float {
    if (containerHeightPx <= 0f || totalDragDistanceY == 0f) return 0f
    if (hasTarget) {
        // 1:1 vertical filmstrip follow so the incoming episode cover slides in directly
        // attached to the outgoing video edge.
        return totalDragDistanceY.coerceIn(-containerHeightPx, containerHeightPx)
    }
    // Tight rubber-band resistance at the first/last episode boundary.
    val maxOffset = containerHeightPx * 0.08f
    val stiffness = 0.22f
    val absDrag = abs(totalDragDistanceY)
    val damped = maxOffset * (1f - kotlin.math.exp((-absDrag * stiffness / maxOffset).toDouble()).toFloat())
    return if (totalDragDistanceY < 0f) -damped else damped
}

internal fun resolveFullscreenSwipeEpisodeTarget(
    pages: List<com.android.purebilibili.data.model.response.Page>,
    ugcSeason: com.android.purebilibili.data.model.response.UgcSeason?,
    currentBvid: String,
    currentCid: Long,
    reverseSeason: Boolean,
    hasExternalPlaylist: Boolean,
    isSwipeUp: Boolean,
    fallbackCoverUrl: String = "",
    ownerName: String = "",
    ownerFace: String = "",
): FullscreenSwipeEpisodeTarget? {
    if (hasExternalPlaylist) return null
    val validPageCount = pages.count { it.cid > 0L }
    val navigationPages = if (validPageCount > 1) {
        pages.mapIndexedNotNull { index, page ->
            if (page.cid > 0L) {
                com.android.purebilibili.feature.video.ui.overlay.PiliEpisodeNavigationEntry(
                    bvid = currentBvid,
                    cid = page.cid,
                    pageIndex = index,
                )
            } else {
                null
            }
        }
    } else {
        emptyList()
    }
    val seasonEpisodes = ugcSeason?.episodesInPublishOrder().orEmpty()
    val navigationOuter = seasonEpisodes.map { episode ->
        val episodeBvid = episode.bvid.trim().ifBlank {
            if (episode.aid > 0L) "av${episode.aid}" else ""
        }
        com.android.purebilibili.feature.video.ui.overlay.PiliEpisodeNavigationEntry(
            bvid = episodeBvid,
            cid = episode.cid,
        )
    }
    val effectiveCid = currentCid.takeIf { it > 0L }
        ?: pages.firstOrNull { it.cid > 0L }?.cid
        ?: 0L
    val target = com.android.purebilibili.feature.video.ui.overlay.resolvePiliEpisodeNavigation(
        pages = navigationPages,
        outer = navigationOuter,
        related = emptyList(),
        externalPlaylist = null,
        currentBvid = currentBvid,
        currentCid = effectiveCid,
        forward = isSwipeUp,
        reversePages = false,
        reverseOuter = reverseSeason,
        loop = false,
        autoContinue = false,
    ) ?: return null

    if (target.pageIndex != null) {
        val targetPage = pages.getOrNull(target.pageIndex)
        val partNum = targetPage?.page?.takeIf { it > 0 } ?: (target.pageIndex + 1)
        val partTitle = targetPage?.part?.trim().orEmpty()
        val label = if (partTitle.isNotEmpty()) "P$partNum · $partTitle" else "P$partNum"
        return FullscreenSwipeEpisodeTarget(
            entry = target,
            displayLabel = label,
            coverUrl = fallbackCoverUrl,
            ownerName = ownerName,
            ownerFace = ownerFace,
            badgeText = "P$partNum / $validPageCount",
        )
    }

    val matchedIndex = seasonEpisodes.indexOfFirst { ep ->
        val epBvid = ep.bvid.trim().ifBlank { if (ep.aid > 0L) "av${ep.aid}" else "" }
        (target.cid > 0L && ep.cid == target.cid) || (target.bvid.isNotBlank() && epBvid == target.bvid)
    }
    val matchedEpisode = seasonEpisodes.getOrNull(matchedIndex)
    val label = matchedEpisode?.title?.trim()?.ifBlank { matchedEpisode.arc?.title?.trim().orEmpty() }
        ?.ifBlank { target.bvid }
        ?: target.bvid
    val coverUrl = matchedEpisode?.arc?.pic?.trim()?.ifBlank { ugcSeason?.cover?.trim().orEmpty() }
        ?.ifBlank { fallbackCoverUrl }
        ?: fallbackCoverUrl
    val badgeText = if (matchedIndex >= 0 && seasonEpisodes.isNotEmpty()) {
        "${matchedIndex + 1} / ${seasonEpisodes.size}"
    } else {
        ""
    }
    return FullscreenSwipeEpisodeTarget(
        entry = target,
        displayLabel = label,
        coverUrl = coverUrl,
        ownerName = ownerName,
        ownerFace = ownerFace,
        badgeText = badgeText,
    )
}

/**
 * Use the live player viewport height (floored to a sensible minimum baseline) so inline portrait,
 * split-screen, and fullscreen brightness/volume drags stay evenly responsive.
 */
internal fun resolveVerticalLevelGestureHeightPx(
    containerHeightPx: Float,
    minBaselinePx: Float,
): Float = maxOf(containerHeightPx, minBaselinePx).coerceAtLeast(1f)

/** Inline ambient capture stops while portrait fullscreen owns playback. */
internal fun shouldCaptureInlineStatusBarAmbientFrame(
    contentTopInsetPx: Float,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    isInPipMode: Boolean,
    hostLifecycleStarted: Boolean,
    statusBarHazeEnabled: Boolean,
): Boolean {
    return contentTopInsetPx > 0f &&
        !isFullscreen &&
        !isPortraitFullscreen &&
        !isInPipMode &&
        hostLifecycleStarted &&
        statusBarHazeEnabled
}

/** Inline player gestures yield touch to PortraitVideoPager during portrait fullscreen. */
internal fun shouldEnableInlinePlayerGestures(
    isPortraitFullscreen: Boolean,
): Boolean {
    return !isPortraitFullscreen
}

internal fun shouldShowDanmakuLayers(
    isInPipMode: Boolean,
    danmakuEnabled: Boolean,
    isPortraitFullscreen: Boolean,
    pipNoDanmakuEnabled: Boolean,
    hostLifecycleStarted: Boolean
): Boolean {
    if (!hostLifecycleStarted) return false
    if (!danmakuEnabled || isPortraitFullscreen) return false
    if (isInPipMode && pipNoDanmakuEnabled) return false
    return true
}

/**
 * 分屏和 PiP 中 Activity 只到 STARTED 时，弹幕仍可随画面继续渲染。
 */
internal fun shouldRunDanmakuRenderWork(
    pageActive: Boolean,
    lifecycleState: Lifecycle.State,
    isInPipMode: Boolean,
    inMultiWindowPlayback: Boolean,
): Boolean = pageActive && lifecycleState.isAtLeast(
    playbackWindowMinimumLifecycle(inMultiWindowPlayback, isInPipMode)
)

internal fun shouldPauseDanmakuForTransition(
    suppressOverlayControlsForTransition: Boolean,
    effectiveSharedSurfaceVisible: Boolean,
): Boolean = suppressOverlayControlsForTransition && !effectiveSharedSurfaceVisible

internal fun shouldPollVideoPlayerProgress(
    controlsVisible: Boolean,
    gestureVisible: Boolean,
    isSliderMoving: Boolean,
    hasPendingSeek: Boolean
): Boolean {
    return controlsVisible || gestureVisible || isSliderMoving || hasPendingSeek
}

/**
 * Persisted profile keys remain unchanged. Tablet detail players share fullscreen styling
 * in both embedded and fullscreen layouts; compact-phone inline styling stays independent.
 */
internal fun resolveVideoPlayerDanmakuSettingsScope(
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    useTabletLayout: Boolean = false,
): DanmakuSettingsScope {
    return resolveDanmakuSettingsScope(
        isLandscape = isFullscreen || isPortraitFullscreen || useTabletLayout
    )
}

/**
 * 官方全屏手势快进曲线：满屏宽度对应的跳转秒数，按时长分四段。
 *
 * 来源：官方客户端 PlayerSeekWidget3 的系数计算。短片一屏划完，长片按对数增长，
 * 避免两小时的视频一屏只跳几秒。四段在 60s / 1380s / 2700s 处接续，是连续的。
 *
 *     时长 < 60s          → 满屏 = 全片
 *     60s ~ 23min         → 100 - ((t-1380)/209)^2
 *     23min ~ 45min       → 100 + ((t-1380)/295)^2
 *     >= 45min            → 177 * atan((t-2700)/1000) + 120
 *
 * 实际系数：1min→60s，10min→86s，30min→102s，60min→250s，120min→359s。
 */
internal fun resolveOfficialSwipeSeekSecondsPerScreen(durationMs: Long): Float {
    if (durationMs <= 0L) return 0f
    val seconds = durationMs / 1000.0
    return when {
        seconds < 60.0 -> seconds.toFloat()
        seconds < 1380.0 -> {
            val offset = (seconds - 1380.0) / 209.0
            (100.0 - offset * offset).toFloat()
        }
        seconds < 2700.0 -> {
            val offset = (seconds - 1380.0) / 295.0
            (100.0 + offset * offset).toFloat()
        }
        else -> (177.0 * kotlin.math.atan((seconds - 2700.0) / 1000.0) + 120.0).toFloat()
    }
}

internal fun resolveHorizontalSeekDeltaMs(
    totalDragDistanceX: Float,
    containerWidthPx: Float,
    gestureSensitivity: Float,
    durationMs: Long,
    fixedSeekEnabled: Boolean = false,
    fixedSeekSeconds: Int = 30,
): Long? {
    if (containerWidthPx <= 0f || !containerWidthPx.isFinite()) return null
    if (durationMs <= 0L) return null
    // 固定模式的一屏秒数不随视频总时长变化；灵敏度仍作为最终乘数。
    val secondsPerScreen = if (fixedSeekEnabled) fixedSeekSeconds.toFloat()
        else resolveOfficialSwipeSeekSecondsPerScreen(durationMs)
    if (secondsPerScreen <= 0f) return null
    val maxDeltaMs = (durationMs.toDouble()).coerceAtLeast(1.0)
    val rawDeltaMs = (
        totalDragDistanceX.toDouble() / containerWidthPx *
            secondsPerScreen * 1000.0 * gestureSensitivity
    ).toLong()
    return rawDeltaMs.coerceIn(-maxDeltaMs.toLong(), maxDeltaMs.toLong())
}

internal const val VIDEO_PLAYER_HORIZONTAL_SEEK_DOMINANCE_RATIO = 1.2f

internal fun shouldEngageHorizontalPlayerSeek(
    totalDragDistanceX: Float,
    totalDragDistanceY: Float,
): Boolean {
    val horizontalDistance = abs(totalDragDistanceX)
    val verticalDistance = abs(totalDragDistanceY)
    return horizontalDistance >= 1f &&
        horizontalDistance >= verticalDistance * VIDEO_PLAYER_HORIZONTAL_SEEK_DOMINANCE_RATIO
}

internal fun resolveRelativeSeekTargetPosition(
    currentPositionMs: Long,
    deltaMs: Long,
    durationMs: Long
): Long {
    val basePositionMs = currentPositionMs.coerceAtLeast(0L)
    val targetPositionMs = (basePositionMs + deltaMs).coerceAtLeast(0L)
    val safeDurationMs = durationMs.coerceAtLeast(0L)
    return if (safeDurationMs > 0L) {
        targetPositionMs.coerceAtMost(safeDurationMs)
    } else {
        targetPositionMs
    }
}

/**
 * Seek 拖动的「松手取消」逃生口：手指拖入屏幕顶部左/右两个角落区域时取消本次 seek。
 * 角落取顶部 1/8 高度 × 左右各 1/8 宽度，与进度条拖动的常用轨迹（屏幕中部）不重叠。
 */
internal const val VIDEO_PLAYER_SEEK_CANCEL_EDGE_FRACTION = 0.125f

internal fun isInSeekCancelEscapeZone(
    positionX: Float,
    positionY: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
): Boolean {
    if (containerWidthPx <= 0f || containerHeightPx <= 0f) return false
    val edgeX = containerWidthPx * VIDEO_PLAYER_SEEK_CANCEL_EDGE_FRACTION
    val topY = containerHeightPx * VIDEO_PLAYER_SEEK_CANCEL_EDGE_FRACTION
    val inCornerColumn = positionX <= edgeX || positionX >= containerWidthPx - edgeX
    return positionY <= topY && inCornerColumn
}

internal fun shouldCommitGestureSeek(
    currentPositionMs: Long,
    targetPositionMs: Long,
    minDeltaMs: Long = 800L
): Boolean {
    return abs(targetPositionMs - currentPositionMs) >= minDeltaMs
}

/**
 * Stepped haptics while scrubbing by horizontal seek:
 * fire once every [stepMs] of target position change (default 1s ticks).
 */
internal fun shouldTriggerSeekStepHaptic(
    previousTargetMs: Long,
    currentTargetMs: Long,
    stepMs: Long = 1_000L
): Boolean {
    if (stepMs <= 0L) return false
    if (previousTargetMs == currentTargetMs) return false
    return previousTargetMs / stepMs != currentTargetMs / stepMs
}

internal val LONG_PRESS_SLIDE_SPEED_PRESETS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f, 4.0f, 5.0f)
internal const val LONG_PRESS_SLIDE_SPEED_STEP_DP = 44f
internal const val LONG_PRESS_SLIDE_AXIS_LOCK_DP = 12f
internal const val LONG_PRESS_SLIDE_AXIS_DOMINANCE_RATIO = 1.15f
internal const val LONG_PRESS_CONTINUOUS_SPEED_MIN = 0.5f
internal const val LONG_PRESS_CONTINUOUS_SPEED_MAX = 5.0f
internal const val LONG_PRESS_CONTINUOUS_SPEED_STEP = 0.1f
internal const val LONG_PRESS_CONTINUOUS_SPEED_DEADZONE_DP = 18f
internal const val LONG_PRESS_CONTINUOUS_SPEED_STEP_DP = 6f
internal const val LONG_PRESS_CONTINUOUS_SPEED_APPLY_THROTTLE_MS = 55L
internal const val LONG_PRESS_CONTINUOUS_SPEED_HAPTIC_THROTTLE_MS = 45L
internal const val LONG_PRESS_GESTURE_HINT_AUTO_HIDE_MS = 1_600L

internal fun shouldShowLongPressSlideGestureHint(
    visible: Boolean,
    longPressSpeedLocked: Boolean,
    isManualSwitchFeedback: Boolean,
    slideMode: com.android.purebilibili.core.store.LongPressSpeedSlideMode,
    hintAlreadyShown: Boolean = false,
): Boolean {
    if (hintAlreadyShown) return false
    return visible &&
        !longPressSpeedLocked &&
        !isManualSwitchFeedback &&
        slideMode != com.android.purebilibili.core.store.LongPressSpeedSlideMode.OFF
}

internal enum class LongPressSlideAxis {
    NONE,
    HORIZONTAL,
    VERTICAL,
}

internal data class LongPressSlideResolution(
    val axis: LongPressSlideAxis,
    val signedDragPx: Float,
    val shouldUpdateSpeed: Boolean = axis != LongPressSlideAxis.NONE,
)

/**
 * 兼容左右滑动（右加左减）与上下滑动（上加下减）的长按调速锁轴策略：
 * - 起手超过 [axisLockThresholdPx] 且主轴占优后锁死本次长按的调节轴，避免斜向抖动跳变倍速；
 * - 当开启「长按锁倍速」([allowVerticalSlide]=false) 时保留纵向给上下边缘锁速区，避免下滑锁速时误把倍速降到 0.5x；
 *   若此前已锁横轴调速、随后转为纵向拖向锁速区（absY > absX），则暂停横轴刷新以锁定目标倍速不漂移。
 */
internal fun resolveLongPressSlideAxisAndDrag(
    currentAxis: LongPressSlideAxis,
    accumulatedDragXPx: Float,
    accumulatedDragYPx: Float,
    axisLockThresholdPx: Float,
    allowVerticalSlide: Boolean,
): LongPressSlideResolution {
    val absX = kotlin.math.abs(accumulatedDragXPx)
    val absY = kotlin.math.abs(accumulatedDragYPx)
    val safeThreshold = axisLockThresholdPx.coerceAtLeast(0f)
    if (!allowVerticalSlide) {
        return when (currentAxis) {
            LongPressSlideAxis.HORIZONTAL -> LongPressSlideResolution(
                axis = LongPressSlideAxis.HORIZONTAL,
                signedDragPx = accumulatedDragXPx,
                shouldUpdateSpeed = absX >= absY,
            )
            LongPressSlideAxis.VERTICAL -> LongPressSlideResolution(
                axis = LongPressSlideAxis.NONE,
                signedDragPx = 0f,
                shouldUpdateSpeed = false,
            )
            LongPressSlideAxis.NONE -> {
                if (absX >= safeThreshold && absX > absY) {
                    LongPressSlideResolution(
                        axis = LongPressSlideAxis.HORIZONTAL,
                        signedDragPx = accumulatedDragXPx,
                        shouldUpdateSpeed = true,
                    )
                } else {
                    LongPressSlideResolution(
                        axis = LongPressSlideAxis.NONE,
                        signedDragPx = 0f,
                        shouldUpdateSpeed = false,
                    )
                }
            }
        }
    }

    val resolvedAxis = when (currentAxis) {
        LongPressSlideAxis.HORIZONTAL -> LongPressSlideAxis.HORIZONTAL
        LongPressSlideAxis.VERTICAL -> LongPressSlideAxis.VERTICAL
        LongPressSlideAxis.NONE -> {
            val dominant = maxOf(absX, absY)
            when {
                dominant < safeThreshold -> LongPressSlideAxis.NONE
                absX >= absY * LONG_PRESS_SLIDE_AXIS_DOMINANCE_RATIO -> LongPressSlideAxis.HORIZONTAL
                absY >= absX * LONG_PRESS_SLIDE_AXIS_DOMINANCE_RATIO -> LongPressSlideAxis.VERTICAL
                dominant >= safeThreshold * 1.6f -> {
                    if (absX >= absY) LongPressSlideAxis.HORIZONTAL else LongPressSlideAxis.VERTICAL
                }
                else -> LongPressSlideAxis.NONE
            }
        }
    }

    val signedDragPx = when (resolvedAxis) {
        LongPressSlideAxis.NONE -> 0f
        LongPressSlideAxis.HORIZONTAL -> accumulatedDragXPx
        LongPressSlideAxis.VERTICAL -> -accumulatedDragYPx
    }
    return LongPressSlideResolution(
        axis = resolvedAxis,
        signedDragPx = signedDragPx,
    )
}

internal fun resolveLongPressSlideSpeed(
    initialSpeed: Float,
    accumulatedDragXPx: Float,
    stepPx: Float,
    presets: List<Float> = LONG_PRESS_SLIDE_SPEED_PRESETS,
): Float {
    if (presets.isEmpty() || stepPx <= 0f) return initialSpeed
    val baseIndex = presets.indices.minByOrNull { kotlin.math.abs(presets[it] - initialSpeed) } ?: 0
    val deltaSteps = (accumulatedDragXPx / stepPx).toInt()
    val targetIndex = (baseIndex + deltaSteps).coerceIn(0, presets.lastIndex)
    return presets[targetIndex]
}

/**
 * 长按左右无极调速（0.5x–5.0x，步长 0.1x）：
 * 保留水平起手死区防止下滑锁速时误蹭偏倍速；按 0.1x 量化输出消除浮点尾数误差。
 */
internal fun resolveLongPressContinuousSlideSpeed(
    initialSpeed: Float,
    accumulatedDragXPx: Float,
    deadzonePx: Float,
    stepPx: Float,
    minSpeed: Float = LONG_PRESS_CONTINUOUS_SPEED_MIN,
    maxSpeed: Float = LONG_PRESS_CONTINUOUS_SPEED_MAX,
    step: Float = LONG_PRESS_CONTINUOUS_SPEED_STEP,
): Float {
    val safeMin = minOf(minSpeed, maxSpeed)
    val safeMax = maxOf(minSpeed, maxSpeed)
    val quantizedBase = (kotlin.math.round(initialSpeed.coerceIn(safeMin, safeMax) / step) * step)
        .coerceIn(safeMin, safeMax)
    if (stepPx <= 0f || step <= 0f) return roundSpeedToSingleDecimalIfClose(quantizedBase)
    val absDrag = kotlin.math.abs(accumulatedDragXPx)
    val safeDeadzone = deadzonePx.coerceAtLeast(0f)
    if (absDrag <= safeDeadzone) return roundSpeedToSingleDecimalIfClose(quantizedBase)
    val effectiveDrag = if (accumulatedDragXPx > 0f) {
        accumulatedDragXPx - safeDeadzone
    } else {
        accumulatedDragXPx + safeDeadzone
    }
    val deltaSteps = (effectiveDrag / stepPx).toInt()
    val rawTarget = quantizedBase + deltaSteps * step
    val clamped = rawTarget.coerceIn(safeMin, safeMax)
    return roundSpeedToSingleDecimalIfClose(clamped)
}

private fun roundSpeedToSingleDecimalIfClose(value: Float): Float {
    val tenths = kotlin.math.round(value * 10f) / 10f
    return if (kotlin.math.abs(value - tenths) < 0.005f) tenths else value
}

internal fun isLongPressSpeedAnchorTick(speed: Float): Boolean {
    val anchors = floatArrayOf(0.5f, 1.0f, 1.5f, 2.0f, 2.5f, 3.0f, 4.0f, 5.0f)
    return anchors.any { kotlin.math.abs(speed - it) < 0.02f }
}

internal fun formatLongPressSpeedLabel(speed: Float): String {
    val scaled100 = kotlin.math.round(speed * 100f).toInt()
    val whole = scaled100 / 100
    val frac = scaled100 % 100
    return when {
        frac == 0 -> "${whole}.0x"
        frac % 10 == 0 -> "${whole}.${frac / 10}x"
        else -> "${whole}.${frac.toString().padStart(2, '0')}x"
    }
}

/** 圆环加速 HUD 紧凑倍率标签（整倍显示为 2x/3x，小数显示为 1.5x/1.25x）。 */
internal fun formatLongPressRingSpeedLabel(speed: Float): String {
    val safeSpeed = if (speed.isFinite() && speed > 0f) speed else 1.0f
    val scaled100 = kotlin.math.round(safeSpeed * 100f).toInt()
    val whole = scaled100 / 100
    val frac = scaled100 % 100
    return when {
        frac == 0 -> "${whole}x"
        frac % 10 == 0 -> "${whole}.${frac / 10}x"
        else -> "${whole}.${frac.toString().padStart(2, '0')}x"
    }
}

/**
 * 圆环加速进度弧比例（0.10–1.00，严格单调）：
 * - 0.5x 保留 10% 可见弧段，避免慢放时圆环消失；
 * - 1.0x 为 25%，2.0x 恰好为 50%（半环），3.0x 为 72%，5.0x 及上限为 100% 满环。
 */
internal fun resolveLongPressSpeedRingSweepFraction(
    speed: Float,
    minSpeed: Float = LONG_PRESS_CONTINUOUS_SPEED_MIN,
    maxSpeed: Float = LONG_PRESS_CONTINUOUS_SPEED_MAX,
): Float {
    val safeMin = minOf(minSpeed, maxSpeed).coerceAtLeast(0.1f)
    val safeMax = maxOf(minSpeed, maxSpeed, LONG_PRESS_CONTINUOUS_SPEED_MAX)
    if (!speed.isFinite()) return 0.10f
    val clamped = speed.coerceIn(safeMin, safeMax)
    return when {
        clamped <= 1.0f -> {
            val span = (1.0f - safeMin).coerceAtLeast(0.1f)
            0.10f + ((clamped - safeMin) / span).coerceIn(0f, 1f) * 0.15f
        }
        clamped <= 2.0f -> 0.25f + (clamped - 1.0f) * 0.25f
        clamped <= 3.0f -> 0.50f + (clamped - 2.0f) * 0.22f
        else -> {
            val upperSpan = (safeMax - 3.0f).coerceAtLeast(0.1f)
            0.72f + ((clamped - 3.0f) / upperSpan).coerceIn(0f, 1f) * 0.28f
        }
    }.coerceIn(0.10f, 1.0f)
}

internal fun normalizeLongPressSpeedFraction(
    speed: Float,
    minSpeed: Float = LONG_PRESS_CONTINUOUS_SPEED_MIN,
    maxSpeed: Float = LONG_PRESS_CONTINUOUS_SPEED_MAX,
): Float {
    if (maxSpeed <= minSpeed) return 0f
    return ((speed - minSpeed) / (maxSpeed - minSpeed)).coerceIn(0f, 1f)
}

internal data class PinchZoomReleaseResult(
    val scale: Float,
    val resetPan: Boolean,
    val snappedToFill: Boolean,
)

internal fun resolveFillZoomScale(
    containerWidth: Int,
    containerHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
): Float {
    if (containerWidth <= 0 || containerHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return 1f
    val containerAspect = containerWidth.toFloat() / containerHeight.toFloat()
    val videoAspect = videoWidth.toFloat() / videoHeight.toFloat()
    val ratio = maxOf(containerAspect / videoAspect, videoAspect / containerAspect)
    return if (ratio > 1.04f && ratio.isFinite()) ratio.coerceAtMost(3f) else 1f
}

internal fun resolvePinchZoomReleaseScale(
    currentScale: Float,
    fillScale: Float,
    snapEnabled: Boolean,
): PinchZoomReleaseResult {
    val clampedScale = currentScale.coerceIn(1f, 5f)
    if (!snapEnabled) {
        return PinchZoomReleaseResult(scale = clampedScale, resetPan = clampedScale <= 1.01f, snappedToFill = false)
    }
    if (clampedScale < 1.06f) {
        return PinchZoomReleaseResult(scale = 1f, resetPan = true, snappedToFill = false)
    }
    if (fillScale > 1.05f && kotlin.math.abs(clampedScale - fillScale) <= 0.14f) {
        return PinchZoomReleaseResult(scale = fillScale, resetPan = true, snappedToFill = true)
    }
    return PinchZoomReleaseResult(scale = clampedScale, resetPan = false, snappedToFill = false)
}

internal fun formatPinchZoomRestoreLabel(scale: Float, showScaleBadge: Boolean, context: android.content.Context? = null): String {
    if (!showScaleBadge) return context?.getString(com.android.purebilibili.R.string.w10v_reset_frame) ?: "还原画面"
    val fmt = context?.getString(com.android.purebilibili.R.string.w10v_scale_reset_fmt) ?: "%.1fx · 还原"
    return String.format(java.util.Locale.US, fmt, scale)
}

internal data class ChapterSkipTarget(
    val positionMs: Long,
    val title: String,
    val isNext: Boolean,
)

internal fun resolveAdjacentChapterTarget(
    currentPositionMs: Long,
    viewPoints: List<com.android.purebilibili.data.model.response.ViewPoint>,
    forward: Boolean,
): ChapterSkipTarget? {
    val chapters = viewPoints
        .filter { it.from >= 0 }
        .sortedBy { it.from }
    if (chapters.isEmpty()) return null
    if (forward) {
        val next = chapters.firstOrNull { it.from.toLong() * 1000L > currentPositionMs + 1_500L }
            ?: return null
        return ChapterSkipTarget(
            positionMs = next.from.toLong() * 1000L,
            title = next.content.trim().ifEmpty { com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10v_next_chapter) ?: "下一章" },
            isNext = true,
        )
    }
    val currentIndex = chapters.indexOfLast { it.from.toLong() * 1000L <= currentPositionMs }
    if (currentIndex < 0) return null
    val currentStartMs = chapters[currentIndex].from.toLong() * 1000L
    val targetChapter = if (currentPositionMs - currentStartMs > 3_000L || currentIndex == 0) {
        chapters[currentIndex]
    } else {
        chapters[currentIndex - 1]
    }
    return ChapterSkipTarget(
        positionMs = targetChapter.from.toLong() * 1000L,
        title = targetChapter.content.trim().ifEmpty { com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10v_prev_chapter) ?: "上一章" },
        isNext = false,
    )
}

internal const val PORTRAIT_SWIPE_DOWN_MINIMIZE_THRESHOLD_DP = 64f

internal fun shouldTriggerPortraitSwipeDownMinimize(
    enabled: Boolean,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    isInPipMode: Boolean,
    reverseGesture: Boolean,
    totalDragDistanceY: Float,
    thresholdPx: Float,
): Boolean {
    if (!enabled || isFullscreen || isPortraitFullscreen || isInPipMode || reverseGesture) return false
    if (thresholdPx <= 0f) return false
    return totalDragDistanceY >= thresholdPx
}

internal fun resolvePortraitSwipeDownMinimizeHintFraction(
    enabled: Boolean,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    isInPipMode: Boolean,
    reverseGesture: Boolean,
    totalDragDistanceY: Float,
    thresholdPx: Float,
): Float {
    if (!enabled || isFullscreen || isPortraitFullscreen || isInPipMode || reverseGesture) return 0f
    if (thresholdPx <= 0f || totalDragDistanceY <= 0f) return 0f
    return (totalDragDistanceY / thresholdPx).coerceIn(0f, 1f)
}

/** 上滑/下滑触发全屏的拖动阈值；跟随提示与松手判定共用同一距离。 */
internal val SwipeToFullscreenDragThresholdDp = 50.dp
internal fun shouldTriggerFullscreenBySwipe(
    isFullscreen: Boolean,
    reverseGesture: Boolean,
    totalDragDistanceY: Float,
    thresholdPx: Float
): Boolean {
    if (thresholdPx <= 0f) return false
    val isSwipeUp = totalDragDistanceY < -thresholdPx
    val isSwipeDown = totalDragDistanceY > thresholdPx
    return if (!isFullscreen) {
        if (reverseGesture) isSwipeDown else isSwipeUp
    } else {
        if (reverseGesture) isSwipeUp else isSwipeDown
    }
}

/** 竖屏视频在竖屏内嵌态通过上滑手势进入竖屏全屏；横屏视频或横屏态仍走常规全屏切换。 */
internal fun shouldEnterPortraitFullscreenBySwipe(
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    isVerticalVideo: Boolean,
    isPortraitOrientation: Boolean,
    videoPageStoryEnabled: Boolean = true,
): Boolean = videoPageStoryEnabled && !isFullscreen && !isPortraitFullscreen &&
    isVerticalVideo && isPortraitOrientation

/**
 * 拖动跟随提示进度 0..1，方向判定与 [shouldTriggerFullscreenBySwipe] 一致：
 * 非全屏看上滑（reverseGesture 时看下滑），全屏相反；反向拖动钳为 0，不显示提示。
 */
internal fun resolveSwipeToFullscreenHintFraction(
    isFullscreen: Boolean,
    reverseGesture: Boolean,
    totalDragDistanceY: Float,
    thresholdPx: Float,
): Float {
    if (thresholdPx <= 0f) return 0f
    val effectiveDistance = if (!isFullscreen) {
        if (reverseGesture) totalDragDistanceY else -totalDragDistanceY
    } else {
        if (reverseGesture) -totalDragDistanceY else totalDragDistanceY
    }
    return (effectiveDistance / thresholdPx).coerceIn(0f, 1f)
}

internal fun shouldEnterFullscreenOnPlaybackEvent(
    playbackChanged: Boolean,
    playbackState: Int,
    playWhenReady: Boolean,
    enabled: Boolean,
    isFullscreen: Boolean,
    alreadyEntered: Boolean,
): Boolean = playbackChanged && enabled && !isFullscreen && !alreadyEntered &&
    playbackState == Player.STATE_READY && playWhenReady

/**
 * 播放结束是否应退出全屏。
 * - OFF：不退出
 * - CURRENT_PART：当前分P/视频结束即退
 * - ALL_PARTS：仍有下一段（分P/合集/队列）可连播时保持全屏
 */
internal fun shouldAutoExitFullscreenOnPlaybackEnded(
    mode: com.android.purebilibili.core.store.AutoExitFullscreenMode,
    isFullscreen: Boolean,
    playbackState: Int,
    willContinueToNextItem: Boolean,
): Boolean {
    if (!isFullscreen || playbackState != Player.STATE_ENDED) return false
    return when (mode) {
        com.android.purebilibili.core.store.AutoExitFullscreenMode.OFF -> false
        com.android.purebilibili.core.store.AutoExitFullscreenMode.CURRENT_PART -> true
        com.android.purebilibili.core.store.AutoExitFullscreenMode.ALL_PARTS -> !willContinueToNextItem
    }
}

internal fun resolveGestureIndicatorLabel(mode: VideoGestureMode, context: android.content.Context? = null): String {
    return when (mode) {
        VideoGestureMode.Brightness -> context?.getString(com.android.purebilibili.R.string.w10v_brightness) ?: "亮度"
        VideoGestureMode.Volume -> context?.getString(com.android.purebilibili.R.string.w10v_volume) ?: "音量"
        else -> ""
    }
}

/**
 * @deprecated Prefer [com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayStyle].
 * Kept as a thin bridge for older call sites during the overlay redesign.
 */
enum class GestureLevelIconStyle {
    SharedMaterial,
    Md3,
    Ios,
    Miuix
}

internal fun resolveGestureLevelIconStyle(
    presentation: AppTopTabPresentation,
): GestureLevelIconStyle {
    return when (
        com.android.purebilibili.feature.video.ui.gesture.resolveGestureLevelOverlayStyle(
            presentation = presentation,
        )
    ) {
        com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayStyle.Md3 ->
            GestureLevelIconStyle.Md3
        com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayStyle.Ios ->
            GestureLevelIconStyle.Ios
        com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayStyle.Miuix ->
            GestureLevelIconStyle.Miuix
    }
}

private fun GestureLevelIconStyle.toOverlayStyle():
    com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayStyle {
    return when (this) {
        GestureLevelIconStyle.SharedMaterial,
        GestureLevelIconStyle.Md3 ->
            com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayStyle.Md3
        GestureLevelIconStyle.Ios ->
            com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayStyle.Ios
        GestureLevelIconStyle.Miuix ->
            com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayStyle.Miuix
    }
}

internal fun resolveGestureDisplayIcon(
    mode: VideoGestureMode,
    percent: Float,
    fallbackIcon: ImageVector?,
    iconStyle: GestureLevelIconStyle = GestureLevelIconStyle.Md3
): ImageVector {
    val kind = com.android.purebilibili.feature.video.ui.gesture.resolveGestureLevelKind(mode)
        ?: return fallbackIcon
            ?: com.android.purebilibili.feature.video.ui.gesture.resolveGestureLevelIcon(
                style = iconStyle.toOverlayStyle(),
                kind = com.android.purebilibili.feature.video.ui.gesture.GestureLevelKind.Brightness,
                percent = 1f
            )
    return com.android.purebilibili.feature.video.ui.gesture.resolveGestureLevelIcon(
        style = iconStyle.toOverlayStyle(),
        kind = kind,
        percent = percent
    )
}

internal fun resolveVolumeGestureIcon(
    percent: Float,
    iconStyle: GestureLevelIconStyle
): ImageVector {
    return com.android.purebilibili.feature.video.ui.gesture.resolveGestureLevelIcon(
        style = iconStyle.toOverlayStyle(),
        kind = com.android.purebilibili.feature.video.ui.gesture.GestureLevelKind.Volume,
        percent = percent
    )
}

internal fun resolveBrightnessGestureIcon(
    percent: Float,
    iconStyle: GestureLevelIconStyle
): ImageVector {
    return com.android.purebilibili.feature.video.ui.gesture.resolveGestureLevelIcon(
        style = iconStyle.toOverlayStyle(),
        kind = com.android.purebilibili.feature.video.ui.gesture.GestureLevelKind.Brightness,
        percent = percent
    )
}

internal data class GestureLevelOverlayVisualPolicy(
    val accentColor: Color,
    val containerAlpha: Float,
    val borderAlpha: Float,
    val glowAlpha: Float
)

internal data class VideoGestureMotionSpec(
    val levelOverlayEnterFadeDurationMillis: Int,
    val levelOverlayEnterTransformDurationMillis: Int,
    val levelOverlayExitDurationMillis: Int,
    val levelProgressDurationMillis: Int,
    val levelIconScaleDurationMillis: Int,
    val levelValueScaleDurationMillis: Int,
    val levelIconEnterFadeDurationMillis: Int,
    val levelIconExitFadeDurationMillis: Int,
    val levelIconContentScaleDurationMillis: Int,
    val orientationHintEnterFadeDurationMillis: Int,
    val orientationHintEnterTransformDurationMillis: Int,
    val orientationHintExitDurationMillis: Int,
    val longPressHintDurationMillis: Int,
    val longPressArrowCycleDurationMillis: Int,
    val longPressArrowPhaseStepDurationMillis: Int
)

internal fun resolveVideoGestureMotionSpec(): VideoGestureMotionSpec {
    return VideoGestureMotionSpec(
        levelOverlayEnterFadeDurationMillis = 160,
        levelOverlayEnterTransformDurationMillis = 220,
        levelOverlayExitDurationMillis = 200,
        levelProgressDurationMillis = 130,
        levelIconScaleDurationMillis = 180,
        levelValueScaleDurationMillis = 140,
        levelIconEnterFadeDurationMillis = 120,
        levelIconExitFadeDurationMillis = 110,
        levelIconContentScaleDurationMillis = 180,
        orientationHintEnterFadeDurationMillis = 150,
        orientationHintEnterTransformDurationMillis = 230,
        orientationHintExitDurationMillis = 200,
        longPressHintDurationMillis = 200,
        longPressArrowCycleDurationMillis = 900,
        longPressArrowPhaseStepDurationMillis = 300
    )
}

internal fun resolveGestureRenderProgress(percent: Float): Float {
    return percent.coerceIn(0f, 1f)
}

internal fun resolveGestureLevelOverlayVisualPolicy(
    mode: VideoGestureMode,
    percent: Float
): GestureLevelOverlayVisualPolicy {
    val progress = resolveGestureRenderProgress(percent)
    return when (mode) {
        VideoGestureMode.Brightness -> GestureLevelOverlayVisualPolicy(
            accentColor = Color(0xFFFFD54F),
            // Dark scrim must stay opaque enough for white text on bright frames.
            containerAlpha = 0.70f + progress * 0.06f,
            borderAlpha = 0.48f + progress * 0.22f,
            glowAlpha = 0.30f + progress * 0.40f
        )

        VideoGestureMode.Volume -> GestureLevelOverlayVisualPolicy(
            accentColor = Color(0xFF80DEEA),
            containerAlpha = 0.70f + progress * 0.06f,
            borderAlpha = 0.46f + progress * 0.22f,
            glowAlpha = 0.28f + progress * 0.38f
        )

        else -> GestureLevelOverlayVisualPolicy(
            accentColor = Color.White,
            containerAlpha = 0.72f,
            borderAlpha = 0.50f,
            glowAlpha = 0.32f
        )
    }
}

/**
 * User switch + master card transition → may request TextureView for live morph.
 * HDR still wins inside [shouldUseTextureSurfaceForFlip] so playback never SDR-washes.
 */
internal fun resolveNavigationLiveSurfaceTextureEnabled(
    cardTransitionEnabled: Boolean,
    liveSurfaceCardTransitionEnabled: Boolean,
    sharedContainerActive: Boolean = false,
): Boolean {
    return liveSurfaceCardTransitionEnabled && (cardTransitionEnabled || sharedContainerActive)
}

/** 输出面重建后，历史首帧只能用于恢复进度，当前纹理出画或交接帧就绪才能撤掉封面。 */
internal fun canRevealFreeDragOutput(
    surfaceVisible: Boolean,
    waitForTexture: Boolean,
    currentFrame: Boolean,
    handoffFrame: Boolean,
): Boolean = surfaceVisible && (!waitForTexture || currentFrame || handoffFrame)

/** 仅给自由跟手详情页预留可合成输出。全屏与 HDR 仍由最终输出策略裁决。 */
internal fun shouldPrepareFreeDragTexture(
    freeDragDestination: Boolean,
    isPortraitFullscreen: Boolean,
    isAudioOnly: Boolean,
    anime4k: Boolean,
): Boolean = freeDragDestination && !isPortraitFullscreen && !isAudioOnly && !anime4k

/**
 * Live player sharedElement is only useful when TextureView can own the frame.
 * Under HDR we keep SurfaceView and fall back to cover (or freeze-frame) morph —
 * never attach live sharedElement on a SurfaceView that Compose cannot transform.
 */
internal fun resolveAllowLivePlayerSharedElementForMorph(
    cardTransitionEnabled: Boolean,
    liveSurfaceCardTransitionEnabled: Boolean,
    requiresHdrSurfaceOutput: Boolean = false,
): Boolean {
    return cardTransitionEnabled &&
        liveSurfaceCardTransitionEnabled &&
        !requiresHdrSurfaceOutput
}

/**
 * Whether the PlayerView must use TextureView (instead of SurfaceView).
 *
 * SDR uses TextureView for flip transforms and shared-element morph capture.
 * SurfaceView is required for HDR/Dolby Vision so color metadata reaches the display
 * (TextureView GPU composition always tone-maps to SDR). When [requiresHdrSurfaceOutput]
 * is true, navigation morph may fall back to cover-only transitions rather than
 * forcing TextureView and silently killing HDR.
 */
internal fun shouldUseTextureSurfaceForFlip(
    isFlippedHorizontal: Boolean,
    isFlippedVertical: Boolean,
    liveBackPreview: Boolean = false,
    navigationTransformEnabled: Boolean = false,
    requiresHdrSurfaceOutput: Boolean = false,
    preferCompatibleTextureSurface: Boolean = com.android.purebilibili.core.util.prefersTextureVideoSurface()
): Boolean {
    // HDR 保持原始输出；镜像/翻转入口明确提示切换普通画质，不通过纹理合成降为 SDR。
    if (requiresHdrSurfaceOutput) {
        return false
    }
    return preferCompatibleTextureSurface ||
        isFlippedHorizontal ||
        isFlippedVertical ||
        liveBackPreview ||
        navigationTransformEnabled
}

/**
 * HDR10 (125) / Dolby Vision (126) / HDR Vivid (129), or formats with PQ/HLG transfer,
 * must output via SurfaceView so the display can enter HDR mode.
 *
 * @param colorTransfer Media3 [androidx.media3.common.C] color transfer constant, or 0 if unknown.
 */
internal fun requiresHdrSurfaceOutput(
    currentQualityId: Int,
    colorTransfer: Int = 0
): Boolean {
    if (currentQualityId == 125 || currentQualityId == 126 || currentQualityId == 129) {
        return true
    }
    // Keep numeric constants local so this policy stays free of Media3 imports.
    // C.COLOR_TRANSFER_ST2084 = 6 (PQ/HDR10), C.COLOR_TRANSFER_HLG = 7.
    return colorTransfer == 6 || colorTransfer == 7
}

internal fun shouldEnableLivePlayerSharedElement(
    transitionEnabled: Boolean,
    allowLivePlayerSharedElement: Boolean,
    hasSharedTransitionScope: Boolean,
    hasAnimatedVisibilityScope: Boolean,
    forceCoverDuringReturnAnimation: Boolean = false,
    requiresHdrSurfaceOutput: Boolean = false,
): Boolean {
    if (forceCoverDuringReturnAnimation) return false
    // HDR: SurfaceView cannot participate in Compose sharedElement morph.
    if (requiresHdrSurfaceOutput) return false
    return transitionEnabled &&
        allowLivePlayerSharedElement &&
        hasSharedTransitionScope &&
        hasAnimatedVisibilityScope
}

internal fun resolveSubtitleLanguageLabel(
    languageCode: String?,
    fallbackLabel: String
): String {
    val normalized = languageCode?.lowercase().orEmpty()
    return when {
        normalized.contains("zh") -> com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10v_lang_zh) ?: "中文"
        normalized.contains("en") -> com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10v_lang_en) ?: "英文"
        languageCode.isNullOrBlank() -> fallbackLabel
        else -> languageCode
    }
}

internal fun shouldForceCoverDuringReturnAnimation(
    forceCoverOnly: Boolean
): Boolean {
    return forceCoverOnly
}

/**
 * 即播路径的封面是透明 TextureView 下的底图，不能持续压在视频帧上；
 * 等待新输出面出画或交接帧期间，封面仅需压在空的 PlayerView 上（0f），不得压过控制层；
 * CoverFirst 与返回则继续由封面承担最上层交互/共享 morph（100f）。
 */
internal fun resolveVideoPlayerCoverLayerZIndex(
    forceCoverDuringReturnAnimation: Boolean,
    shouldKeepCoverForManualStart: Boolean,
    outputReadyForCoverReveal: Boolean = true,
): Float = when {
    forceCoverDuringReturnAnimation || shouldKeepCoverForManualStart -> 100f
    !outputReadyForCoverReveal -> 0f
    else -> -1f
}

/**
 * TextureView 参与 Compose 合成，允许封面叠化；SurfaceView/HDR 保留硬切退场。
 * 输出面能力只决定退场方式，不应延长封面生命周期。
 */
internal fun canSurfaceParticipateInAlphaCrossfade(
    usesTextureSurface: Boolean,
): Boolean = usesTextureSurface

/**
 * 即播进场 / CoverFirst / 返回：封面作为不透明垫底，直到首帧揭示或手动起播。
 * 垫底期间禁止淡入淡出与 Coil crossfade，避免 Hero morph 透出黑底。
 *
 * [isSurfaceRevealSettling] = 揭开已开始但播放器 surface 尚未淡入完成。此窗口内封面必须
 * 继续保持不透明：视频是在封面**之上**淡入的，若封面同步淡出，两层半透明叠加会透出
 * 下方黑底，产生「先变暗再亮起」的亮度凹陷。正确时序是封面全程垫住，等视频完全不透明
 * 后再无声移除（此时移除不可见）。
 *
 * SurfaceView/HDR 同样必须在揭开落定后移除封面，仅退场时不做 alpha 叠化。
 */
internal fun shouldHoldEntryCoverUnderlay(
    isFirstFrameRendered: Boolean,
    forceCoverDuringReturnAnimation: Boolean,
    shouldKeepCoverForManualStart: Boolean,
    hasStartedSmoothReveal: Boolean,
    isSurfaceRevealSettling: Boolean = false,
): Boolean {
    if (forceCoverDuringReturnAnimation || shouldKeepCoverForManualStart) return true
    if (!isFirstFrameRendered) return true
    return isSurfaceRevealSettling || !hasStartedSmoothReveal
}

/**
 * 只根据实际绘制透明度交接，不能用固定延时推断动画已结束。
 * 表面暂不可用或揭开被取消时，即使残留 alpha 为 1 也必须保留封面。
 */
internal fun shouldFinishVideoPlayerSurfaceReveal(
    hasStartedSmoothReveal: Boolean,
    isPlayerSurfaceReady: Boolean,
    surfaceAlpha: Float,
): Boolean = hasStartedSmoothReveal && isPlayerSurfaceReady &&
    surfaceAlpha == 1f

internal data class VideoPlayerCoverBootstrapState(
    val isFirstFrameRendered: Boolean,
    val hasStartedSmoothReveal: Boolean
)

/**
 * 进场封面 bootstrap。
 *
 * - 可复用已渲染首帧时：跳过等待 FIRST_FRAME 事件，但 **不** 直接把 smooth reveal 置 true。
 *   否则「详情已出画 → 回首页 → 再进详情」会瞬间揭开画面，封面→画面过渡丢失。
 * - 全屏保帧只接受当前输出面真实出画的状态，不能仅凭切换意图跳过揭开。
 * - 其他路径先垫封面，再由 [shouldCommitSmoothCoverReveal] 在绘制边界后揭开。
 */
internal fun resolveVideoPlayerCoverBootstrapState(
    forceCoverDuringReturnAnimation: Boolean,
    shouldKeepCoverForManualStart: Boolean,
    hasPersistedRenderedFirstFrame: Boolean,
    preserveCurrentFrameOnFullscreenChange: Boolean = false,
    hasCurrentOutputFrame: Boolean = false,
): VideoPlayerCoverBootstrapState {
    val shouldReuseRenderedFrame = !forceCoverDuringReturnAnimation &&
        !shouldKeepCoverForManualStart &&
        hasPersistedRenderedFirstFrame
    val shouldKeepCurrentFrameVisible = !forceCoverDuringReturnAnimation &&
        !shouldKeepCoverForManualStart &&
        preserveCurrentFrameOnFullscreenChange && hasCurrentOutputFrame
    return VideoPlayerCoverBootstrapState(
        isFirstFrameRendered = shouldReuseRenderedFrame || shouldKeepCurrentFrameVisible,
        hasStartedSmoothReveal = shouldKeepCurrentFrameVisible,
    )
}

/**
 * 是否应把 [hasStartedSmoothReveal] 清回 false。
 * 仅在「强制封面 / 手动起播垫底」时回退；首帧标志短暂抖动不得清掉已排程的揭开。
 */
internal fun shouldResetSmoothCoverReveal(
    forceCoverDuringReturnAnimation: Boolean,
    shouldKeepCoverForManualStart: Boolean,
): Boolean {
    return forceCoverDuringReturnAnimation || shouldKeepCoverForManualStart
}

/**
 * 等播放请求确认起播位置，再用出画信号揭开封面。
 */
internal fun shouldCommitSmoothCoverReveal(
    isPlaybackConfirmed: Boolean,
    isFirstFrameRendered: Boolean,
    forceCoverDuringReturnAnimation: Boolean,
    shouldKeepCoverForManualStart: Boolean,
): Boolean = isPlaybackConfirmed && isFirstFrameRendered &&
    !forceCoverDuringReturnAnimation && !shouldKeepCoverForManualStart

/**
 * 是否处于「CoverFirst 手动起播」垫封面。
 *
 * - **自动播放开启时永远 false**：进场封面只靠首帧 / smooth reveal，不得用 manual-start 逻辑
 *   把 PlayerView 藏掉；否则合集换片 halt 或重进详情时 `playWhenReady` 短暂为 false 会永久卡住封面。
 * - 关闭自动播放且用户尚未点播：整段 CoverFirst。
 * - 当前媒体已播放：暂停时仍交给播放器显示真实画面和进度。
 * - 用户已点播：仅在尚未真正起播（!playWhenReady 且进度仍在片头）时继续垫封面。
 */
internal fun shouldKeepCoverForManualStart(
    playWhenReady: Boolean,
    currentPositionMs: Long,
    autoPlayEnabled: Boolean = true,
    hasManualStartPlaybackIntent: Boolean = false,
    hasPlayedCurrentMedia: Boolean = false,
): Boolean {
    // 自动连播：禁止 manual-start 垫封面与 INVISIBLE surface，否则首帧事件永不来。
    if (autoPlayEnabled || hasPlayedCurrentMedia) return false
    if (!hasManualStartPlaybackIntent) return true
    if (playWhenReady) return false
    return currentPositionMs <= 0L
}

internal enum class VideoPlayerCoverContentScaleMode {
    Crop,
    Fit
}

internal data class VideoPlayerEntryPresentationSpec(
    val coverUsesSharedBounds: Boolean,
    val fillCoverViewport: Boolean,
    val showManualStartPlayButton: Boolean,
    val enableManualStartCoverOverlay: Boolean,
    val coverContentScaleMode: VideoPlayerCoverContentScaleMode
)

internal fun resolveVideoPlayerEntryPresentationSpec(
    shouldKeepCoverForManualStart: Boolean,
    forceCoverDuringReturnAnimation: Boolean,
    isVerticalVideo: Boolean,
    targetMode: com.android.purebilibili.core.ui.transition.VideoSharedTransitionTargetMode
): VideoPlayerEntryPresentationSpec {
    val targetFillsViewport =
        targetMode == com.android.purebilibili.core.ui.transition.VideoSharedTransitionTargetMode.LandscapeFullscreen ||
            targetMode == com.android.purebilibili.core.ui.transition.VideoSharedTransitionTargetMode.PortraitFullscreen
    val fillCoverViewport = !forceCoverDuringReturnAnimation &&
        (targetFillsViewport || shouldKeepCoverForManualStart || isVerticalVideo)
    return VideoPlayerEntryPresentationSpec(
        coverUsesSharedBounds = if (isVerticalVideo) {
            forceCoverDuringReturnAnimation
        } else {
            forceCoverDuringReturnAnimation || shouldKeepCoverForManualStart
        },
        fillCoverViewport = fillCoverViewport,
        showManualStartPlayButton = shouldKeepCoverForManualStart,
        enableManualStartCoverOverlay = shouldKeepCoverForManualStart,
        // 竖屏加载封面按比例裁剪填满当前播放区域，避免横向缩略图居中造成横屏闪现。
        // 横屏全屏继续完整显示封面；返回封面沿用来源卡片的裁剪规则。
        coverContentScaleMode = if (
            !isVerticalVideo && !forceCoverDuringReturnAnimation && targetFillsViewport
        ) {
            VideoPlayerCoverContentScaleMode.Fit
        } else {
            VideoPlayerCoverContentScaleMode.Crop
        }
    )
}

internal enum class ManualStartPlayButtonAnchor {
    Center,
    CenterEnd,
    BottomEnd
}

internal data class ManualStartPlayButtonLayoutSpec(
    val anchor: ManualStartPlayButtonAnchor,
    val endPaddingDp: Int,
    val iconWidthDp: Int,
    val iconHeightDp: Int,
    val showCoverScrim: Boolean,
    val showTopDecorations: Boolean
)

internal fun resolveManualStartPlayButtonLayoutSpec(): ManualStartPlayButtonLayoutSpec {
    return ManualStartPlayButtonLayoutSpec(
        anchor = ManualStartPlayButtonAnchor.BottomEnd,
        endPaddingDp = 12,
        iconWidthDp = 72,
        iconHeightDp = 60,
        showCoverScrim = false,
        showTopDecorations = false
    )
}

internal data class VideoPlayerCoverMotionSpec(
    val shouldAnimateFade: Boolean,
    val enterFadeDurationMillis: Int,
    val exitFadeDurationMillis: Int
)

internal data class VideoPlayerRevealMotionSpec(
    val surfaceRevealDurationMillis: Int,
)

internal data class VideoPlayerSurfaceRevealSpec(
    // The card owns spatial motion. Playback reveal only changes opacity.
    val alpha: Float,
)

/**
 * 封面在揭开落定前保持不透明，落定后才退场。
 * TextureView 沿用与 [surfaceRevealDurationMillis] 同源的淡出时长；
 * [surfaceCanCrossfade] 为 false 时直接移除，不能为避免淡出而永久保留封面。
 */
internal fun resolveVideoPlayerCoverMotionSpec(
    forceCoverDuringReturnAnimation: Boolean,
    holdEntryCoverUnderlay: Boolean = false,
    surfaceRevealDurationMillis: Int = VIDEO_PLAYER_SURFACE_REVEAL_DURATION_MILLIS,
    surfaceCanCrossfade: Boolean = true,
): VideoPlayerCoverMotionSpec {
    return VideoPlayerCoverMotionSpec(
        shouldAnimateFade = surfaceCanCrossfade &&
            !forceCoverDuringReturnAnimation && !holdEntryCoverUnderlay,
        enterFadeDurationMillis = VIDEO_PLAYER_COVER_FADE_ENTER_DURATION_MILLIS,
        // 与 surface 淡入同时长，避免中间出现「黑底 + 半透明封面」叠加。
        exitFadeDurationMillis = surfaceRevealDurationMillis.coerceAtLeast(0),
    )
}

internal fun resolveVideoPlayerRevealMotionSpec(
    reducedMotion: Boolean = false,
): VideoPlayerRevealMotionSpec {
    return VideoPlayerRevealMotionSpec(
        surfaceRevealDurationMillis = if (reducedMotion) 80 else VIDEO_PLAYER_SURFACE_REVEAL_DURATION_MILLIS,
    )
}

internal fun resolveVideoPlayerSurfaceRevealSpec(
    forceCoverDuringReturnAnimation: Boolean,
    shouldKeepCoverForManualStart: Boolean,
    hasStartedSmoothReveal: Boolean,
): VideoPlayerSurfaceRevealSpec {
    return VideoPlayerSurfaceRevealSpec(
        alpha = if (hasStartedSmoothReveal &&
            !forceCoverDuringReturnAnimation && !shouldKeepCoverForManualStart
        ) 1f else 0f,
    )
}

internal fun shouldKeepInlinePlayerContentOnReset(
    isPortraitFullscreen: Boolean,
    forceCoverDuringReturnAnimation: Boolean
): Boolean {
    return !isPortraitFullscreen && !forceCoverDuringReturnAnimation
}

/**
 * 是否展示内联 PlayerView。
 *
 * 注意：**不要**因 CoverFirst 垫封面而 INVISIBLE。封面叠层 + surface alpha 已能挡住画面；
 * 把 View 设为 INVISIBLE 会导致 Surface 不产出 [Player.EVENT_RENDERED_FIRST_FRAME]，
 * 揭开状态机永远等不到首帧（合集换片 / 重进详情「整页一直封面、只有声音」）。
 */
internal fun shouldShowInlinePlayerView(
    isPortraitFullscreen: Boolean,
    forceCoverDuringReturnAnimation: Boolean,
    shouldKeepCoverForManualStart: Boolean = false
): Boolean {
    // shouldKeepCoverForManualStart 仅影响封面叠层 / surface alpha，不再隐藏 PlayerView。
    return !isPortraitFullscreen && !forceCoverDuringReturnAnimation
}

internal fun resolvePreferredVideoCoverUrl(
    entryCoverUrl: String,
    detailCoverUrl: String,
): String = entryCoverUrl.trim().ifEmpty { detailCoverUrl.trim() }

internal fun shouldEnableCoverOverlaySharedBounds(
    useCoverOverlaySharedBounds: Boolean,
    transitionEnabled: Boolean,
    hasSharedTransitionScope: Boolean,
    hasAnimatedVisibilityScope: Boolean,
    sourceRoute: String?
): Boolean {
    val sourceRouteBase = sourceRoute?.substringBefore("?")
    // 返回阶段或手动封面阶段由封面承接同一个 cover key，
    // 避免播放器画面和封面各自跑一段动画。
    val allowBySourceRoute = sourceRouteBase == null ||
        (
            com.android.purebilibili.navigation.isVideoCardReturnTargetRoute(sourceRouteBase) &&
                !com.android.purebilibili.core.ui.transition.shouldSkipVideoCardSharedBoundsMorph(
                    sourceRouteBase
                )
        )
    return useCoverOverlaySharedBounds &&
        transitionEnabled &&
        hasSharedTransitionScope &&
        hasAnimatedVisibilityScope &&
        allowBySourceRoute
}

internal fun resolveForcedReturnCoverSharedElementSourceRoute(sourceRoute: String?): String? {
    val sourceRouteBase = sourceRoute?.substringBefore("?")
    return if (com.android.purebilibili.navigation.isVideoCardReturnTargetRoute(sourceRouteBase)) {
        sourceRouteBase?.takeIf { it.isNotBlank() }
    } else {
        null
    }
}

internal fun shouldAutoHidePlayerChromeOnPlaybackStart(
    showControls: Boolean,
    hasAutoHiddenForCurrentVideo: Boolean,
    isPlaying: Boolean,
    isFirstFrameRendered: Boolean,
    forceCoverDuringReturnAnimation: Boolean,
    isSeekScrubbing: Boolean
): Boolean {
    return showControls &&
        !hasAutoHiddenForCurrentVideo &&
        isPlaying &&
        isFirstFrameRendered &&
        !forceCoverDuringReturnAnimation &&
        !isSeekScrubbing
}

internal enum class MediaSwitchSurfaceRebindAction {
    SKIP,
    WAIT_FOR_OUTPUT,
    REBIND
}

internal fun resolveMediaSwitchSurfaceRebindAction(
    hasSuccessPlaybackIdentity: Boolean,
    shouldBindInlinePlayerView: Boolean,
    isInPipMode: Boolean,
    hasPlayerView: Boolean,
    mediaItemCount: Int
): MediaSwitchSurfaceRebindAction {
    if (!hasSuccessPlaybackIdentity || !shouldBindInlinePlayerView || isInPipMode) {
        return MediaSwitchSurfaceRebindAction.SKIP
    }
    if (!hasPlayerView || mediaItemCount <= 0) {
        return MediaSwitchSurfaceRebindAction.WAIT_FOR_OUTPUT
    }
    return MediaSwitchSurfaceRebindAction.REBIND
}

internal fun shouldRetryMediaSwitchSurfaceRebind(
    hasRenderedFirstFrame: Boolean,
    shouldBindInlinePlayerView: Boolean,
    isInPipMode: Boolean,
    hasPlayerView: Boolean,
    playWhenReady: Boolean,
    playbackState: Int
): Boolean {
    return !hasRenderedFirstFrame &&
        shouldBindInlinePlayerView &&
        !isInPipMode &&
        hasPlayerView &&
        playWhenReady &&
        playbackState == Player.STATE_READY
}

internal fun shouldRebindPlayerSurfaceOnForeground(
    hasPlayerView: Boolean,
    isInPipMode: Boolean,
    videoWidth: Int,
    videoHeight: Int,
    needsSurfaceRecovery: Boolean = true
): Boolean {
    if (!hasPlayerView || isInPipMode) return false
    if (needsSurfaceRecovery) return true
    return videoWidth <= 0 || videoHeight <= 0
}

internal fun shouldStartForegroundSurfaceRecovery(
    hasPlayerView: Boolean,
    shouldBindInlinePlayerView: Boolean,
    isInPipMode: Boolean,
    needsSurfaceRecovery: Boolean = true,
    videoWidth: Int = 0,
    videoHeight: Int = 0
): Boolean {
    if (!hasPlayerView || !shouldBindInlinePlayerView || isInPipMode) return false
    if (needsSurfaceRecovery) return true
    return videoWidth <= 0 || videoHeight <= 0
}

internal fun shouldKickPlaybackAfterSurfaceRecovery(
    playWhenReady: Boolean,
    isPlaying: Boolean,
    playbackState: Int,
    hasPlaybackResumeIntent: Boolean = true,
    suppressionReason: Int = Player.PLAYBACK_SUPPRESSION_REASON_NONE,
): Boolean {
    return suppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE && hasPlaybackResumeIntent &&
        playWhenReady &&
        !isPlaying &&
        (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING)
}

internal fun shouldLogForegroundSurfaceRecoveryTimeout(
    hasRenderedFirstFrameSinceRecovery: Boolean,
    playWhenReady: Boolean,
    playbackState: Int
): Boolean {
    if (hasRenderedFirstFrameSinceRecovery || !playWhenReady) return false
    return playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING
}

internal fun shouldLogPlaybackStall(
    bufferingDurationMs: Long,
    playWhenReady: Boolean,
    currentPositionMs: Long
): Boolean {
    return bufferingDurationMs >= PLAYBACK_STALL_LOG_THRESHOLD_MS &&
        playWhenReady &&
        currentPositionMs > 0L
}

internal fun shouldBindInlinePlayerViewToPlayer(
    isPortraitFullscreen: Boolean,
    hostLifecycleStarted: Boolean,
    isInPipMode: Boolean,
    liveBackPreview: Boolean = false,
    retainBoundSurfaceForReturn: Boolean = false,
): Boolean {
    return !isPortraitFullscreen &&
        (hostLifecycleStarted || isInPipMode || liveBackPreview || retainBoundSurfaceForReturn)
}

/** 仅延续前台退场 entry 已有的输出，不为隐藏页创建或抢占播放器绑定。 */
internal fun shouldRetainInlineSurfaceForCardReturn(
    cardMorphEnabled: Boolean,
    entryRemoving: Boolean,
    windowStarted: Boolean,
    hasBoundPlayer: Boolean,
): Boolean = cardMorphEnabled && entryRemoving && windowStarted && hasBoundPlayer

/**
 * 退出竖屏全屏后，是否需要为保留的内联 PlayerView 显式重绑 surface。
 * 竖屏全屏期间播放输出交给 pager 的 view，内联 view 的 surface 已被接管；
 * 回到内联时保留 PlayerView 实例（不再整 View 重建），仅重绑输出即可恢复画面。
 */
internal fun shouldRebindInlineSurfaceAfterPortraitFullscreenExit(
    wasPortraitFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    shouldBindInlinePlayerView: Boolean,
    hasPlayerView: Boolean,
): Boolean = wasPortraitFullscreen && !isPortraitFullscreen &&
    shouldBindInlinePlayerView && hasPlayerView

internal enum class PlayerViewportSource { Native, AwaitingPane, Placed }

/** 详情先切换播放模式，外层伴随面板下一次布局才展开或收回，期间的非零尺寸仍属于旧宿主。 */
internal fun resolvePlayerViewportSource(
    isFullscreen: Boolean,
    companionFillsWindow: Boolean?,
    usePlacedLandscapeViewport: Boolean,
    usePlacedPortraitViewport: Boolean = false,
): PlayerViewportSource = when {
    companionFillsWindow != null && companionFillsWindow != isFullscreen -> PlayerViewportSource.AwaitingPane
    // 竖向视频进出全屏都复用详情播放器，两个方向都要等新宿主放置后再重测。
    companionFillsWindow != null || usePlacedPortraitViewport || (isFullscreen && usePlacedLandscapeViewport) ->
        PlayerViewportSource.Placed
    else -> PlayerViewportSource.Native
}

/** 大屏横屏全屏直接使用新宿主尺寸；手机旋转和分屏继续等待原生布局。 */
internal fun shouldUsePlacedLandscapeFullscreenViewport(
    displayContext: AppDisplayContext,
    isLandscape: Boolean,
): Boolean = isLandscape && !displayContext.isInMultiWindowMode &&
    (displayContext.foldableDisplayRole == AppFoldableDisplayRole.Standard ||
        displayContext.foldableDisplayRole == AppFoldableDisplayRole.Inner) &&
    !shouldUsePhonePlayerOrientation(displayContext)

/**
 * 内联与全屏宿主可能复用同一 PlayerView。旧宿主脱离时会清空视频输出，
 * 新宿主即使绑定同一个 Player 实例，也需要显式恢复 Surface 输出。
 */
internal fun shouldRebindInlineSurfaceAfterFullscreenToggle(
    wasFullscreen: Boolean,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    isInPipMode: Boolean,
    shouldBindInlinePlayerView: Boolean,
    hasPlayerView: Boolean,
): Boolean = wasFullscreen != isFullscreen &&
    !isPortraitFullscreen &&
    !isInPipMode &&
    shouldBindInlinePlayerView &&
    hasPlayerView

internal fun shouldRecoverInlinePlayerAfterPredictiveBackCancel(
    recoveryGeneration: Int,
    hasPlayerView: Boolean,
    shouldBindInlinePlayerView: Boolean,
    isInPipMode: Boolean
): Boolean {
    return recoveryGeneration > 0 &&
        hasPlayerView &&
        shouldBindInlinePlayerView &&
        !isInPipMode
}

internal fun shouldLoadDanmakuForForegroundHost(
    hostLifecycleStarted: Boolean,
    shouldLoadImmediately: Boolean
): Boolean {
    return hostLifecycleStarted && shouldLoadImmediately
}

/** 锁屏仅在横屏全屏生效；退回竖屏半屏、进入画中画或切入竖屏全屏时自动解锁，避免无解锁入口卡死。 */
internal fun shouldClearPlayerScreenLock(
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    isPortraitFullscreen: Boolean,
): Boolean = !isFullscreen || isInPipMode || isPortraitFullscreen

internal enum class PlayerSurfaceRebindMode {
    SKIP_AFTER_TIMEOUT_ERROR,
    ASSIGN_PLAYER_TO_VIEW,
    REASSERT_VIDEO_SURFACE,
}

internal fun resolvePlayerSurfaceRebindMode(
    playerViewAlreadyBoundToPlayer: Boolean,
    hasPlayerTimeoutError: Boolean,
): PlayerSurfaceRebindMode = when {
    hasPlayerTimeoutError -> PlayerSurfaceRebindMode.SKIP_AFTER_TIMEOUT_ERROR
    !playerViewAlreadyBoundToPlayer -> PlayerSurfaceRebindMode.ASSIGN_PLAYER_TO_VIEW
    else -> PlayerSurfaceRebindMode.REASSERT_VIDEO_SURFACE
}

/**
 * 同窗分栏、伴随分栏或竖屏同窗全屏切换且使用独立 [SurfaceView]（如未启用纹理或杜比视界 / HDR）时，
 * 随全屏宿主状态重建 PlayerView，避免 Android 14–17 下复用 SurfaceView 的 BLAST 图层停留在旧区域或退出裁切。
 * TextureView 与手机横屏旋转全屏不经此重建。
 */
internal fun resolveSurfaceViewFullscreenRebuildKey(
    useTextureSurface: Boolean,
    isInWindowFullscreenHost: Boolean,
    companionFillsWindow: Boolean?,
    isFullscreen: Boolean,
    isPortraitWindow: Boolean = false,
    awaitingLandscapeRotation: Boolean = false,
): Boolean {
    if (useTextureSurface) return false
    if (companionFillsWindow != null) return companionFillsWindow
    if (awaitingLandscapeRotation && !isInWindowFullscreenHost) return false
    return (isInWindowFullscreenHost || isPortraitWindow) && isFullscreen
}

internal fun rebindPlayerSurfaceIfNeeded(
    playerView: PlayerView,
    player: Player,
    sdkInt: Int = Build.VERSION.SDK_INT,
    expectedViewport: IntSize = IntSize.Zero,
) {
    val playerError = player.playerError
    val hasTimeoutError = playerError != null && com.android.purebilibili.core.player.isPlayerTimeoutFailure(
        errorMessage = playerError.message,
        causeClassName = playerError.cause?.javaClass?.name,
        causeMessage = playerError.cause?.message,
        errorCode = playerError.errorCode,
    )
    when (
        resolvePlayerSurfaceRebindMode(
            playerViewAlreadyBoundToPlayer = playerView.player === player,
            hasPlayerTimeoutError = hasTimeoutError,
        )
    ) {
        PlayerSurfaceRebindMode.SKIP_AFTER_TIMEOUT_ERROR -> return
        PlayerSurfaceRebindMode.ASSIGN_PLAYER_TO_VIEW -> {
            // PlayerView.setPlayer 内部会解绑旧播放器并把当前 SurfaceView/TextureView 绑定到新播放器；
            // 不再先显式 clear 再重复 set，避免叠加 Media3 detachSurfaceTimeoutMs 主线程同步等待。
            playerView.player = player
        }
        PlayerSurfaceRebindMode.REASSERT_VIDEO_SURFACE -> {
            // 同一 PlayerView 重申视频输出时不再先 clearVideo* 和 player=null 中转：
            // SurfaceView 指向同一输出时 ExoPlayer 走非阻塞路径且仍触发首帧回调，
            // TextureView 也只做单次输出替换而非连续三次同步等待。
            when (val videoSurface = playerView.videoSurfaceView) {
                is TextureView -> player.setVideoTextureView(videoSurface)
                is SurfaceView -> player.setVideoSurfaceView(videoSurface)
            }
        }
    }
    com.android.purebilibili.feature.video.ui.components.schedulePlayerViewViewportRefresh(
        playerView = playerView,
        resizeMode = playerView.resizeMode,
        expectedWidth = expectedViewport.width,
        expectedHeight = expectedViewport.height,
        videoWidth = player.videoSize.width,
        videoHeight = player.videoSize.height,
        force = true,
    )
}
