package com.android.purebilibili.feature.live
import android.content.pm.ActivityInfo
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.shouldUsePhonePlayerOrientation
import kotlin.math.roundToInt
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal const val LIVE_INPUT_HEIGHT_DP = 70
internal const val LIVE_CHAT_INPUT_GAP_DP = 55
internal const val LIVE_VERTICAL_CHAT_IDLE_GAP_DP = 8
internal const val LIVE_VERTICAL_CHAT_CONTROLS_GAP_DP = 76

enum class LiveRoomLayoutMode {
    PortraitPanel,
    PortraitVerticalOverlay,
    LandscapeSplit,
    LandscapeOverlay
}

enum class LiveRequestedOrientationMode {
    Unspecified,
    SensorLandscape,
    SensorPortrait,
    Portrait,
}

/**
 * 直播方向请求看显示角色和当前显示器最大窗口，不看当前窗口宽度。
 * 手机横屏后宽度会跨过 600dp；若按当前窗口当成平板并放开方向，传感器会把竖握手机扳回竖屏，形成狂切。
 */
fun resolveLiveRequestedOrientationMode(
    displayContext: AppDisplayContext,
    isFullscreen: Boolean,
    isPortraitLive: Boolean = false,
    isInMultiWindowMode: Boolean = displayContext.isInMultiWindowMode,
    appOrientationPolicy: com.android.purebilibili.core.store.AppOrientationPolicy =
        com.android.purebilibili.core.store.AppOrientationPolicy.AUTO,
): LiveRequestedOrientationMode {
    return when {
        // 横屏自然外屏沿用窗口内全屏，由宿主窗口决定方向。
        displayContext.usesInWindowFullscreen -> LiveRequestedOrientationMode.Unspecified
        appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.LOCK_LANDSCAPE -> when {
            isInMultiWindowMode -> LiveRequestedOrientationMode.Unspecified
            isFullscreen && isPortraitLive -> LiveRequestedOrientationMode.SensorPortrait
            else -> LiveRequestedOrientationMode.SensorLandscape
        }
        appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.FOLLOW_SYSTEM -> when {
            isInMultiWindowMode || !isFullscreen -> LiveRequestedOrientationMode.Unspecified
            isPortraitLive -> LiveRequestedOrientationMode.SensorPortrait
            else -> LiveRequestedOrientationMode.SensorLandscape
        }
        !shouldUsePhonePlayerOrientation(displayContext) -> when {
            isInMultiWindowMode || isPortraitLive -> LiveRequestedOrientationMode.Unspecified
            isFullscreen -> LiveRequestedOrientationMode.SensorLandscape
            else -> LiveRequestedOrientationMode.Unspecified
        }
        isFullscreen && isPortraitLive -> LiveRequestedOrientationMode.SensorPortrait
        isFullscreen -> LiveRequestedOrientationMode.SensorLandscape
        else -> LiveRequestedOrientationMode.Portrait
    }
}

internal fun LiveRequestedOrientationMode.toActivityOrientation(): Int = when (this) {
    LiveRequestedOrientationMode.Unspecified -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    LiveRequestedOrientationMode.SensorLandscape -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    LiveRequestedOrientationMode.SensorPortrait -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    LiveRequestedOrientationMode.Portrait -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
}

/** 横屏全屏确认后，后续画面比例变化只更新视频尺寸。 */
internal fun shouldPresentLiveAsPortrait(
    isPortraitStream: Boolean,
    fullscreenRequested: Boolean,
    retainLandscapeFullscreen: Boolean,
): Boolean = isPortraitStream && !(fullscreenRequested && retainLandscapeFullscreen)

/** 方向驱动的全屏先等待窗口到达目标方向，避免在旋转前先铺满竖屏；平板/窗口内全屏直接呈现。 */
internal fun shouldPresentLiveFullscreen(
    fullscreenRequested: Boolean,
    isLandscape: Boolean,
    orientationMode: LiveRequestedOrientationMode,
    waitForOrientationMatch: Boolean = true,
): Boolean = fullscreenRequested && if (!waitForOrientationMatch) {
    true
} else {
    when (orientationMode) {
        LiveRequestedOrientationMode.SensorLandscape -> isLandscape
        LiveRequestedOrientationMode.SensorPortrait,
        LiveRequestedOrientationMode.Portrait -> !isLandscape
        LiveRequestedOrientationMode.Unspecified -> true
    }
}

fun resolveLiveRequestedOrientationMode(
    isTabletDevice: Boolean,
    isFullscreen: Boolean,
    isFoldableCoverWindow: Boolean = false,
    usesInWindowFullscreen: Boolean = false,
    isPortraitLive: Boolean = false,
    isInMultiWindowMode: Boolean = false,
): LiveRequestedOrientationMode {
    return when {
        usesInWindowFullscreen -> LiveRequestedOrientationMode.Unspecified
        isTabletDevice && !isFoldableCoverWindow -> when {
            isInMultiWindowMode || isPortraitLive -> LiveRequestedOrientationMode.Unspecified
            isFullscreen -> LiveRequestedOrientationMode.SensorLandscape
            else -> LiveRequestedOrientationMode.Unspecified
        }
        isFullscreen && isPortraitLive -> LiveRequestedOrientationMode.SensorPortrait
        isFullscreen -> LiveRequestedOrientationMode.SensorLandscape
        else -> LiveRequestedOrientationMode.Portrait
    }
}

fun resolveLiveRoomLayoutMode(
    isLandscape: Boolean,
    isTablet: Boolean,
    isFullscreen: Boolean,
    isPortraitLive: Boolean,
    hasObstructingHinge: Boolean = false,
): LiveRoomLayoutMode {
    // Hinge panes provide the interaction area even when the window is portrait or compact.
    if (hasObstructingHinge) {
        return if (isFullscreen) LiveRoomLayoutMode.LandscapeOverlay else LiveRoomLayoutMode.LandscapeSplit
    }
    return when {
        isFullscreen && isPortraitLive && !isLandscape -> LiveRoomLayoutMode.PortraitVerticalOverlay
        isFullscreen -> LiveRoomLayoutMode.LandscapeOverlay
        isLandscape -> LiveRoomLayoutMode.LandscapeSplit
        isPortraitLive -> LiveRoomLayoutMode.PortraitVerticalOverlay
        else -> LiveRoomLayoutMode.PortraitPanel
    }
}

/** 横向窗口保留右侧互动区，视频占比随窗口宽高变化，互动区最多 400dp。 */
internal const val LIVE_SPLIT_CHAT_MAX_WIDTH_DP = 400
internal const val LIVE_SPLIT_VIDEO_MIN_FRACTION = 0.56f
internal const val LIVE_SPLIT_VIDEO_MAX_FRACTION = 0.70f

internal fun resolveLiveSplitChatPanelWidthDp(
    screenWidthDp: Int,
    contentPaddingDp: Int = 0,
    screenHeightDp: Int = 600,
): Int {
    val available = (screenWidthDp - contentPaddingDp).coerceAtLeast(1)
    val videoFraction = (screenHeightDp.toFloat() / available * 1.08f)
        .coerceIn(LIVE_SPLIT_VIDEO_MIN_FRACTION, LIVE_SPLIT_VIDEO_MAX_FRACTION)
    return (available * (1f - videoFraction)).roundToInt().coerceAtMost(LIVE_SPLIT_CHAT_MAX_WIDTH_DP)
}

fun shouldApplyLiveTopControlSystemInsets(
    layoutMode: LiveRoomLayoutMode,
    isFullscreen: Boolean
): Boolean {
    return isFullscreen || layoutMode == LiveRoomLayoutMode.PortraitVerticalOverlay
}

fun shouldApplyLiveBottomControlSystemInsets(
    layoutMode: LiveRoomLayoutMode,
    isFullscreen: Boolean,
    hasReservedBottomOverlay: Boolean
): Boolean {
    return isFullscreen || (layoutMode == LiveRoomLayoutMode.PortraitVerticalOverlay && hasReservedBottomOverlay)
}

fun shouldShowLivePlayerControlsTopBar(
    layoutMode: LiveRoomLayoutMode,
    isFullscreen: Boolean
): Boolean {
    return isFullscreen || layoutMode != LiveRoomLayoutMode.PortraitVerticalOverlay
}

internal fun shouldShowLivePlayerBackInTopBar(
    layoutMode: LiveRoomLayoutMode,
    isFullscreen: Boolean,
): Boolean {
    return isFullscreen || layoutMode == LiveRoomLayoutMode.LandscapeSplit
}

internal fun shouldPlaceLiveHeaderInSplitSidebar(
    layoutMode: LiveRoomLayoutMode,
    isFullscreen: Boolean,
): Boolean {
    return !isFullscreen && layoutMode == LiveRoomLayoutMode.LandscapeSplit
}

internal fun resolveLiveControlsBottomPaddingDp(
    layoutMode: LiveRoomLayoutMode,
    isFullscreen: Boolean,
): Int {
    return if (!isFullscreen && layoutMode == LiveRoomLayoutMode.PortraitVerticalOverlay) {
        LIVE_INPUT_HEIGHT_DP
    } else {
        0
    }
}

internal fun resolveLiveVerticalChatBottomGapDp(controlsVisible: Boolean): Int {
    return if (controlsVisible) LIVE_VERTICAL_CHAT_CONTROLS_GAP_DP else LIVE_VERTICAL_CHAT_IDLE_GAP_DP
}

internal fun shouldShowDirectLiveQualityAction(
    maxWidthDp: Float,
    fontScale: Float,
    isFullscreen: Boolean,
): Boolean {
    val scale = fontScale.coerceAtLeast(1f)
    return isFullscreen || maxWidthDp >= 320f * scale
}

internal fun shouldShowLandscapeSendDanmakuBar(
    maxWidthDp: Float,
    fontScale: Float,
    isFullscreen: Boolean,
): Boolean {
    val scale = fontScale.coerceAtLeast(1f)
    return isFullscreen && maxWidthDp >= 520f * scale
}

internal fun shouldShowLiveQuickChipsRow(
    layoutMode: LiveRoomLayoutMode,
    isFullscreen: Boolean,
): Boolean {
    return !isFullscreen && (
        layoutMode == LiveRoomLayoutMode.PortraitPanel ||
            layoutMode == LiveRoomLayoutMode.PortraitVerticalOverlay
        )
}

/** 竖屏顶栏高能榜头像数随可用宽度与字体缩放分级降级，窄屏和大字优先保留主播名与关注入口。 */
internal fun resolveLiveHeaderAudienceAvatarCount(
    widthDp: Float,
    fontScale: Float,
    inSplitSidebar: Boolean,
): Int {
    if (inSplitSidebar) return 0
    val effectiveWidth = widthDp / fontScale.coerceAtLeast(1f)
    return when {
        effectiveWidth < 340f -> 0
        effectiveWidth < 400f -> 2
        else -> 3
    }
}

internal val LIVE_INTERACTION_WINDOW_ALPHA_PRESETS = floatArrayOf(0.95f, 0.76f, 0.56f, 0.38f)

internal fun normalizeLiveInteractionWindowAlpha(alpha: Float): Float {
    if (!alpha.isFinite()) return LIVE_INTERACTION_WINDOW_ALPHA_PRESETS[0]
    return alpha.coerceIn(0.35f, 1f)
}

internal fun nextLiveInteractionWindowAlpha(currentAlpha: Float): Float {
    val normalized = normalizeLiveInteractionWindowAlpha(currentAlpha)
    val nearestIndex = LIVE_INTERACTION_WINDOW_ALPHA_PRESETS.indices.minByOrNull { index ->
        kotlin.math.abs(LIVE_INTERACTION_WINDOW_ALPHA_PRESETS[index] - normalized)
    } ?: 0
    return LIVE_INTERACTION_WINDOW_ALPHA_PRESETS[(nearestIndex + 1) % LIVE_INTERACTION_WINDOW_ALPHA_PRESETS.size]
}

internal fun resolveLiveInteractionWindowSizeDp(
    windowWidthDp: Float,
    windowHeightDp: Float,
    collapsed: Boolean,
    expandedSize: Boolean,
): Pair<Float, Float> {
    val safeWidth = windowWidthDp.coerceAtLeast(160f)
    val safeHeight = windowHeightDp.coerceAtLeast(120f)
    val widthCap = if (expandedSize) 360f else 280f
    val widthRatio = if (expandedSize) 0.44f else 0.35f
    val width = minOf(widthCap, safeWidth * widthRatio).coerceAtLeast(minOf(200f, safeWidth - 16f))
    if (collapsed) return width to 48f
    val heightCap = if (expandedSize) 420f else 300f
    val heightRatio = if (expandedSize) 0.78f else 0.65f
    val height = minOf(heightCap, safeHeight * heightRatio).coerceAtLeast(minOf(160f, safeHeight - 16f))
    return width to height
}

internal fun filterRelatedLiveRooms(
    rooms: List<com.android.purebilibili.data.model.response.LiveRoom>,
    currentRoomId: Long,
    limit: Int = 24,
): List<com.android.purebilibili.data.model.response.LiveRoom> {
    if (rooms.isEmpty() || limit <= 0) return emptyList()
    val seen = HashSet<Long>(minOf(rooms.size, limit))
    val result = ArrayList<com.android.purebilibili.data.model.response.LiveRoom>(minOf(rooms.size, limit))
    for (room in rooms) {
        if (room.roomid <= 0L || room.roomid == currentRoomId) continue
        if (!seen.add(room.roomid)) continue
        result.add(room)
        if (result.size >= limit) break
    }
    return result
}

fun formatLiveDuration(
    liveStartTimeSeconds: Long,
    nowMillis: Long = System.currentTimeMillis()
): String {
    if (liveStartTimeSeconds <= 0L || nowMillis <= liveStartTimeSeconds * 1000L) {
        return ""
    }
    val totalMinutes = ((nowMillis - liveStartTimeSeconds * 1000L) / 60_000L).coerceAtLeast(0L)
    if (totalMinutes <= 0L) return localizedString(R.string.w12_live_just_started, "刚刚开播")
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return buildString {
        append(localizedString(R.string.w12_live_started_prefix, "开播"))
        if (hours > 0L) append(hours).append(localizedString(R.string.w12_live_hours_unit, "小时"))
        if (minutes > 0L || hours == 0L) append(minutes).append(localizedString(R.string.w12_live_minutes_unit, "分钟"))
    }
}

fun formatLiveViewerCount(
    count: Int,
    statFormatter: (Long) -> String = FormatUtils::formatStat,
): String {
    // 0 表示人数未知/未开播，与真实零值区分，保留 "-" 占位。
    if (count <= 0) return "-"
    return statFormatter(count.toLong())
}

/** 未就绪的尺寸不覆盖详情方向；像素宽高比参与实际画面方向判断。 */
internal fun resolveLiveVideoIsPortrait(width: Int, height: Int, pixelRatio: Float = 1f): Boolean? {
    if (width <= 0 || height <= 0 || !pixelRatio.isFinite() || pixelRatio <= 0f) return null
    return width * pixelRatio < height
}
