package com.android.purebilibili.core.ui.foldable

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.Surface
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.AppFoldableDisplayRole
import com.android.purebilibili.core.util.AppHingeOrientation
import com.android.purebilibili.navigation3.BiliPaiNavKey
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

internal const val FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES = 172f
internal const val FOLDABLE_UNFOLD_COVER_SHUT_DEGREES = 10f
internal const val FOLDABLE_UNFOLD_DEFAULT_SWAP_DEGREES = 32f
internal const val FOLDABLE_UNFOLD_FLIP_DEFAULT_SWAP_DEGREES = 52f
internal const val FOLDABLE_UNFOLD_MIN_SWAP_DEGREES = 15f
internal const val FOLDABLE_UNFOLD_MAX_SWAP_DEGREES = 110f
internal const val FOLDABLE_UNFOLD_TILT_EPSILON = 0.05f
internal const val FOLDABLE_UNFOLD_IDLE_CLEAR_DELAY_MS = 650L
internal const val FOLDABLE_UNFOLD_HOVER_IDLE_CLEAR_DELAY_MS = 320L
internal const val FOLDABLE_UNFOLD_COARSE_IDLE_CLEAR_DELAY_MS = 2_200L
internal const val FOLDABLE_UNFOLD_NEAR_FLAT_IDLE_CLEAR_DELAY_MS = 180L
internal const val FOLDABLE_UNFOLD_NEAR_FLAT_ANGLE_DEGREES = 158f
internal const val FOLDABLE_UNFOLD_HOVER_ZONE_MIN_DEGREES = 75f
internal const val FOLDABLE_UNFOLD_HOVER_ZONE_MAX_DEGREES = 135f
internal const val FOLDABLE_UNFOLD_HOVER_CENTER_DEGREES = 102f
internal const val FOLDABLE_UNFOLD_HOVER_SLOW_SPEED_DPS = 48f
internal const val FOLDABLE_UNFOLD_MOVEMENT_THRESHOLD_DEGREES = 0.45f
internal const val FOLDABLE_UNFOLD_STALL_RESUME_DEGREES = 6f
internal const val FOLDABLE_UNFOLD_REST_LEAVE_DEGREES = 3.5f
private const val FOLDABLE_UNFOLD_COVER_REST_EXIT_DEGREES =
    FOLDABLE_UNFOLD_COVER_SHUT_DEGREES + FOLDABLE_UNFOLD_REST_LEAVE_DEGREES
internal const val FOLDABLE_UNFOLD_COARSE_RESOLUTION_THRESHOLD = 20f
internal const val FOLDABLE_UNFOLD_COARSE_MIN_OBSERVED_EVENTS = 6
internal const val FOLDABLE_UNFOLD_REFERENCE_PX_PER_MM = 6.0f
internal const val FOLDABLE_UNFOLD_VELOCITY_LEAD_S = 0.025f
internal const val FOLDABLE_UNFOLD_LEAD_FADE_START_S = 0.05f
internal const val FOLDABLE_UNFOLD_LEAD_FADE_END_S = 0.15f
internal const val FOLDABLE_UNFOLD_MAX_LEAD_DEGREES = 6f
internal const val FOLDABLE_UNFOLD_FAST_FLICK_DPS = 260f
internal const val FOLDABLE_UNFOLD_DETENT_COOLDOWN_MS = 450L
internal const val FOLDABLE_UNFOLD_ROLE_PULSE_HOLD_MS = 220L
internal const val FOLDABLE_UNFOLD_SHORT_STOP_HANDOFF_MS = 2_000L
internal const val FOLDABLE_UNFOLD_HANDOFF_MIN_DELTA_DEGREES = 20f
internal const val FOLDABLE_UNFOLD_MAX_VALID_RAW_ANGLE_DEGREES = 200f
internal const val FOLDABLE_UNFOLD_BACKDROP_PAUSE_TILT_DEGREES = 2.5f
private const val FOLDABLE_UNFOLD_SWAP_MIN_WEIGHT = 0.15f
private const val FOLDABLE_BOOK_INNER_SHORT_SIDE_DP = 580
private const val FOLDABLE_FLIP_COVER_MAX_LONG_SIDE_DP = 580
private const val FOLDABLE_FLIP_INNER_MIN_ASPECT = 1.65f
private val FOLDABLE_UNFOLD_COARSE_STOPS = intArrayOf(0, 90, 180)

enum class FoldableUnfoldFrostIntensity(val storageValue: String) {
    GENTLE("gentle"),
    STANDARD("standard"),
    RICH("rich");

    companion object {
        fun fromStorageValue(raw: String?): FoldableUnfoldFrostIntensity =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: STANDARD
    }
}

enum class FoldableUnfoldFoldMode(val storageValue: String) {
    AUTO("auto"),
    SYMMETRIC("symmetric"),
    SINGLE_LEFT("single_left"),
    SINGLE_RIGHT("single_right");

    companion object {
        fun fromStorageValue(raw: String?): FoldableUnfoldFoldMode =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class FoldableFormFactor(val storageValue: String) {
    UNKNOWN("unknown"),
    BOOK("book"),
    FLIP("flip");

    companion object {
        fun fromStorageValue(raw: String?): FoldableFormFactor =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: UNKNOWN
    }
}

internal const val FOLDABLE_UNFOLD_AUTO_MIN_DECISION_DEGREES = 2.5f
internal const val FOLDABLE_UNFOLD_AUTO_BALANCED_MIN_DEGREES = 4.0f
private const val FOLDABLE_UNFOLD_AUTO_CALIBRATION_MIN_DEGREES = 4.0f
private const val FOLDABLE_UNFOLD_AUTO_RECALIBRATION_MIN_DEGREES = 8.0f
private const val FOLDABLE_UNFOLD_AUTO_STATIONARY_FRACTION_MAX = 0.36f
private const val FOLDABLE_UNFOLD_AUTO_MOVING_FRACTION_MIN = 0.64f
private const val FOLDABLE_UNFOLD_AUTO_OPPOSITE_DIRECT_MIN = 0.68f
private const val FOLDABLE_UNFOLD_AUTO_CALIBRATION_MAX_ABS_RATIO = 1.65f
private const val FOLDABLE_UNFOLD_AUTO_RECALIBRATION_MIN_ABS_RATIO = 0.78f
private const val FOLDABLE_UNFOLD_AUTO_RECALIBRATION_MAX_ABS_RATIO = 1.35f

internal data class FoldableLearnedHingeProfile(
    val swapHingeDegrees: Float = FOLDABLE_UNFOLD_DEFAULT_SWAP_DEGREES,
    val swapSamples: Int = 0,
    val foldSplitsLong: Boolean? = null,
    val formFactor: FoldableFormFactor = FoldableFormFactor.UNKNOWN,
    /**
     * 主 IMU（陀螺仪）在自然竖屏 `ROTATION_0` 下所在的物理半区：
     * `-1` = 左半区（Flip 为上半区），`+1` = 右半区（Flip 为下半区），`0` = 尚未标定。
     */
    val imuPhysicalSide: Int = 0,
)

internal data class FoldableUnfoldShaderProfile(
    val blurSpread: Float,
    val maxBlurRadiusDp: Float,
    val attenuationFactor: Float,
    val maxInnerTiltDegrees: Float,
    val maxCoverTiltDegrees: Float,
    val fallbackPulseTiltDegrees: Float,
    val minLightKeep: Float,
    val creaseHighlightStrength: Float,
)

internal fun resolveFoldableUnfoldShaderProfile(
    intensity: FoldableUnfoldFrostIntensity,
): FoldableUnfoldShaderProfile = when (intensity) {
    FoldableUnfoldFrostIntensity.GENTLE -> FoldableUnfoldShaderProfile(
        blurSpread = 0.09f,
        maxBlurRadiusDp = 16f,
        attenuationFactor = 0.0032f,
        maxInnerTiltDegrees = 22f,
        maxCoverTiltDegrees = 14f,
        fallbackPulseTiltDegrees = 14f,
        minLightKeep = 0.78f,
        creaseHighlightStrength = 0.09f,
    )
    FoldableUnfoldFrostIntensity.STANDARD -> FoldableUnfoldShaderProfile(
        blurSpread = 0.14f,
        maxBlurRadiusDp = 24f,
        attenuationFactor = 0.0048f,
        maxInnerTiltDegrees = 30f,
        maxCoverTiltDegrees = 20f,
        fallbackPulseTiltDegrees = 20f,
        minLightKeep = 0.68f,
        creaseHighlightStrength = 0.14f,
    )
    FoldableUnfoldFrostIntensity.RICH -> FoldableUnfoldShaderProfile(
        blurSpread = 0.21f,
        maxBlurRadiusDp = 32f,
        attenuationFactor = 0.0068f,
        maxInnerTiltDegrees = 38f,
        maxCoverTiltDegrees = 26f,
        fallbackPulseTiltDegrees = 26f,
        minLightKeep = 0.58f,
        creaseHighlightStrength = 0.20f,
    )
}

internal fun isSurfaceViewPlaybackNavKey(key: BiliPaiNavKey?): Boolean = when (key) {
    is BiliPaiNavKey.VideoDetail,
    is BiliPaiNavKey.BangumiPlayer,
    is BiliPaiNavKey.Live,
    is BiliPaiNavKey.OfflineVideoPlayer,
    is BiliPaiNavKey.ExternalMedia,
    is BiliPaiNavKey.Story -> true
    else -> false
}

internal fun isFoldableUnfoldEffectSupported(
    sdkInt: Int = Build.VERSION.SDK_INT,
    hasHingeAngleSensor: Boolean,
    isKnownFoldableDevice: Boolean,
): Boolean {
    if (sdkInt < Build.VERSION_CODES.TIRAMISU) return false
    return hasHingeAngleSensor || isKnownFoldableDevice
}

/**
 * 识别当前折叠屏属于横折大折叠（Book）还是竖折小折叠（Flip）：
 * - 有 FoldingFeature 时：短边 >= 580dp 为 Book；长宽比 >= 1.65 且折痕切分长边（竖屏横折/横屏竖折）为 Flip；
 * - 无 FoldingFeature 时：最大窗口短边 >= 580dp 为 Book，已有 [learnedFormFactor] 优先于小外屏尺寸推断。
 */
internal fun resolveFoldableFormFactor(
    currentWidthDp: Int,
    currentHeightDp: Int,
    maximumWidthDp: Int?,
    maximumHeightDp: Int?,
    hingeOrientation: AppHingeOrientation,
    hasHingeAngleSensor: Boolean,
    learnedFormFactor: FoldableFormFactor = FoldableFormFactor.UNKNOWN,
): FoldableFormFactor {
    val shortSide = min(currentWidthDp, currentHeightDp).coerceAtLeast(1)
    val longSide = max(currentWidthDp, currentHeightDp).coerceAtLeast(1)
    val aspect = longSide.toFloat() / shortSide.toFloat()
    val maxShortSide = if (maximumWidthDp != null && maximumHeightDp != null) {
        min(maximumWidthDp, maximumHeightDp)
    } else {
        null
    }

    if (hingeOrientation != AppHingeOrientation.None) {
        if (shortSide >= FOLDABLE_BOOK_INNER_SHORT_SIDE_DP) {
            return FoldableFormFactor.BOOK
        }
        val splitsLongSide = if (currentHeightDp >= currentWidthDp) {
            hingeOrientation == AppHingeOrientation.Horizontal
        } else {
            hingeOrientation == AppHingeOrientation.Vertical
        }
        if (aspect >= FOLDABLE_FLIP_INNER_MIN_ASPECT && splitsLongSide) {
            return FoldableFormFactor.FLIP
        }
    }

    if (maxShortSide != null && maxShortSide >= FOLDABLE_BOOK_INNER_SHORT_SIDE_DP) {
        return FoldableFormFactor.BOOK
    }
    if (learnedFormFactor != FoldableFormFactor.UNKNOWN) {
        return learnedFormFactor
    }
    if (hasHingeAngleSensor && longSide < FOLDABLE_FLIP_COVER_MAX_LONG_SIDE_DP) {
        return FoldableFormFactor.FLIP
    }
    return FoldableFormFactor.BOOK
}

/**
 * 修正小折叠（Flip）内/外屏角色：
 * Flip 展平内屏是 21:9 细长直板比例（短边 < 600dp），无 FoldingFeature 瞬态下不能被误判为外屏；
 * 其真正外屏的特征是长边也小于 580dp 的小方屏。
 */
internal fun resolveEffectiveFoldableDisplayRole(
    rawRole: AppFoldableDisplayRole,
    formFactor: FoldableFormFactor,
    currentWidthDp: Int,
    currentHeightDp: Int,
    hasCurrentFoldingFeature: Boolean,
): AppFoldableDisplayRole {
    if (formFactor != FoldableFormFactor.FLIP) return rawRole
    if (hasCurrentFoldingFeature) return AppFoldableDisplayRole.Inner
    val longSide = max(currentWidthDp, currentHeightDp)
    return if (longSide < FOLDABLE_FLIP_COVER_MAX_LONG_SIDE_DP) {
        AppFoldableDisplayRole.Cover
    } else {
        AppFoldableDisplayRole.Inner
    }
}

internal fun resolveEffectiveSwapHingeDegrees(
    profile: FoldableLearnedHingeProfile,
    formFactor: FoldableFormFactor,
): Float {
    if (profile.swapSamples > 0 &&
        profile.swapHingeDegrees in FOLDABLE_UNFOLD_MIN_SWAP_DEGREES..FOLDABLE_UNFOLD_MAX_SWAP_DEGREES
    ) {
        return profile.swapHingeDegrees
    }
    return if (formFactor == FoldableFormFactor.FLIP) {
        FOLDABLE_UNFOLD_FLIP_DEFAULT_SWAP_DEGREES
    } else {
        FOLDABLE_UNFOLD_DEFAULT_SWAP_DEGREES
    }
}

internal fun isInFoldableHoverZone(
    hingeAngleDegrees: Float?,
    formFactor: FoldableFormFactor,
    foldPosture: AppFoldPosture,
): Boolean {
    if (hingeAngleDegrees == null || !hingeAngleDegrees.isFinite()) return false
    if (hingeAngleDegrees !in FOLDABLE_UNFOLD_HOVER_ZONE_MIN_DEGREES..FOLDABLE_UNFOLD_HOVER_ZONE_MAX_DEGREES) {
        return false
    }
    return formFactor == FoldableFormFactor.FLIP || foldPosture == AppFoldPosture.Tabletop
}

internal fun shouldEnableFoldableUnfoldEffect(
    enabledByUser: Boolean,
    supported: Boolean,
    reduceMotion: Boolean,
    isInPipMode: Boolean,
    isInMultiWindowMode: Boolean,
    isSurfaceViewRouteActive: Boolean,
    forceLowBlurBudget: Boolean = false,
): Boolean {
    return shouldTrackFoldableHingeMotion(
        enabledByUser = enabledByUser,
        supported = supported,
        reduceMotion = reduceMotion,
        isInPipMode = isInPipMode,
        isInMultiWindowMode = isInMultiWindowMode,
    ) &&
        !isSurfaceViewRouteActive &&
        !forceLowBlurBudget
}

/**
 * 根部 RuntimeShader Modifier 是否应保持挂载。
 * 与动态路由/热降级守卫分离，避免进出视频页或视觉降级切换时反复拆卸 graphicsLayer 与重编译 AGSL。
 */
internal fun shouldMountFoldableUnfoldShaderLayer(
    sdkInt: Int = Build.VERSION.SDK_INT,
    enabledByUser: Boolean,
    supported: Boolean,
    reduceMotion: Boolean,
): Boolean {
    return sdkInt >= Build.VERSION_CODES.TIRAMISU &&
        enabledByUser &&
        supported &&
        !reduceMotion
}

internal fun shouldTrackFoldableHingeMotion(
    enabledByUser: Boolean,
    supported: Boolean,
    reduceMotion: Boolean,
    isInPipMode: Boolean,
    isInMultiWindowMode: Boolean,
): Boolean {
    return enabledByUser &&
        supported &&
        !reduceMotion &&
        !isInPipMode &&
        !isInMultiWindowMode
}

internal fun shouldPauseChromeBackdropDuringFold(
    tiltDegrees: Float,
    rootFrostedEffectActive: Boolean,
): Boolean {
    return rootFrostedEffectActive &&
        tiltDegrees.isFinite() &&
        tiltDegrees >= FOLDABLE_UNFOLD_BACKDROP_PAUSE_TILT_DEGREES
}

internal enum class FoldableHingePaneSide {
    Start,
    End,
    Top,
    Bottom,
}

internal data class FoldableHingePaneTransform(
    val scale: Float,
    val translationXDp: Float,
    val rotationYDegrees: Float,
    val translationYDp: Float = 0f,
    val rotationXDegrees: Float = 0f,
)

internal data class FoldableHingeDockTransform(
    val scale: Float,
    val translationYDp: Float,
    val alpha: Float,
)

internal fun resolveFoldableHingeNormalizedProgress(
    tiltDegrees: Float,
    intensity: FoldableUnfoldFrostIntensity,
): Float {
    if (!tiltDegrees.isFinite() || tiltDegrees < FOLDABLE_UNFOLD_TILT_EPSILON) return 0f
    val maxTilt = resolveFoldableUnfoldShaderProfile(intensity).maxInnerTiltDegrees.coerceAtLeast(1f)
    return (tiltDegrees / maxTilt).coerceIn(0f, 1f)
}

internal fun shouldApplyFoldableHingePaneParallax(
    enabled: Boolean,
    isDualPane: Boolean,
    hingeOrientation: AppHingeOrientation,
    side: FoldableHingePaneSide = FoldableHingePaneSide.Start,
): Boolean {
    if (!enabled || !isDualPane) return false
    return when (side) {
        FoldableHingePaneSide.Start,
        FoldableHingePaneSide.End -> hingeOrientation != AppHingeOrientation.Horizontal
        FoldableHingePaneSide.Top,
        FoldableHingePaneSide.Bottom -> hingeOrientation == AppHingeOrientation.Horizontal
    }
}

internal fun resolveFoldableHingePaneTransform(
    progress: Float,
    side: FoldableHingePaneSide,
    rootFrostedEffectActive: Boolean = false,
): FoldableHingePaneTransform {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.001f) {
        return FoldableHingePaneTransform(
            scale = 1f,
            translationXDp = 0f,
            rotationYDegrees = 0f,
            translationYDp = 0f,
            rotationXDegrees = 0f,
        )
    }
    return when (side) {
        FoldableHingePaneSide.Start,
        FoldableHingePaneSide.End -> {
            val sign = if (side == FoldableHingePaneSide.Start) 1f else -1f
            // 根级 AGSL 磨砂开启时避免向内缩小露出屏幕边缘底色（防止被 AGSL clamp 拉伸成边条），仅保留克制折角景深；
            // 根级 AGSL 让位（如 HDR SurfaceView 视频页）时启用完整 3D 书页视差。
            if (rootFrostedEffectActive) {
                FoldableHingePaneTransform(
                    scale = 1f,
                    translationXDp = 0f,
                    rotationYDegrees = sign * 2.2f * p,
                )
            } else {
                FoldableHingePaneTransform(
                    scale = 1f - 0.028f * p,
                    translationXDp = sign * 8f * p,
                    rotationYDegrees = sign * 6.5f * p,
                )
            }
        }
        FoldableHingePaneSide.Top,
        FoldableHingePaneSide.Bottom -> {
            // 水平折痕（Flip / Tabletop 桌立）：上屏绕下边缘微向后仰，下屏绕上边缘微向前倾。
            val sign = if (side == FoldableHingePaneSide.Top) 1f else -1f
            if (rootFrostedEffectActive) {
                FoldableHingePaneTransform(
                    scale = 1f,
                    translationXDp = 0f,
                    rotationYDegrees = 0f,
                    translationYDp = 0f,
                    rotationXDegrees = -sign * 2.2f * p,
                )
            } else {
                FoldableHingePaneTransform(
                    scale = 1f - 0.024f * p,
                    translationXDp = 0f,
                    rotationYDegrees = 0f,
                    translationYDp = sign * 7f * p,
                    rotationXDegrees = -sign * 6.0f * p,
                )
            }
        }
    }
}

internal fun resolveFoldableHingeDockTransform(
    progress: Float,
): FoldableHingeDockTransform {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.001f) {
        return FoldableHingeDockTransform(scale = 1f, translationYDp = 0f, alpha = 1f)
    }
    return FoldableHingeDockTransform(
        scale = 1f - 0.05f * p,
        translationYDp = 12f * p,
        alpha = 1f - 0.14f * p,
    )
}

internal data class FoldableHingeCandidateDescriptor(
    val isStandard: Boolean,
    val looksCoarse: Boolean,
    val resolutionDegrees: Float,
    val lastSampleAtMs: Long?,
)

/**
 * 在近期仍有有效采样的铰链传感器候选中选择最优源：
 * 1. 优先非粗粒度（连续角度）传感器；
 * 2. 同等粒度下优先 Android 标准 [android.hardware.Sensor.TYPE_HINGE_ANGLE]，防止厂商私有传感器凭名义分辨率劫持；
 * 3. 同等条件下优先更细的分辨率。
 */
internal fun selectPreferredHingeCandidateIndex(
    candidates: List<FoldableHingeCandidateDescriptor>,
    nowMs: Long,
): Int? {
    var bestIndex: Int? = null
    var best: FoldableHingeCandidateDescriptor? = null
    for (index in candidates.indices) {
        val candidate = candidates[index]
        val lastSampleAtMs = candidate.lastSampleAtMs ?: continue
        if (nowMs - lastSampleAtMs > FOLDABLE_UNFOLD_IDLE_CLEAR_DELAY_MS) continue
        val currentBest = best
        if (currentBest == null || isBetterHingeCandidate(candidate, currentBest)) {
            best = candidate
            bestIndex = index
        }
    }
    return bestIndex
}

private fun isBetterHingeCandidate(
    candidate: FoldableHingeCandidateDescriptor,
    currentBest: FoldableHingeCandidateDescriptor,
): Boolean {
    if (candidate.looksCoarse != currentBest.looksCoarse) {
        return !candidate.looksCoarse
    }
    if (candidate.isStandard != currentBest.isStandard) {
        return candidate.isStandard
    }
    return candidate.resolutionDegrees < currentBest.resolutionDegrees
}

internal fun isNearCoarseHingeStop(angleDegrees: Float): Boolean {
    if (!angleDegrees.isFinite()) return false
    val rounded = angleDegrees.roundToInt()
    return FOLDABLE_UNFOLD_COARSE_STOPS.any { stop -> abs(rounded - stop) <= 2 }
}

internal fun isCoarseHingeAngleSensor(
    resolutionDegrees: Float,
    observedEventCount: Int = 0,
    distinctRoundedAngles: Set<Int> = emptySet(),
    hasObservedFineAngle: Boolean = false,
): Boolean {
    if (!resolutionDegrees.isFinite() ||
        resolutionDegrees >= FOLDABLE_UNFOLD_COARSE_RESOLUTION_THRESHOLD
    ) {
        return true
    }
    if (resolutionDegrees <= 0f) {
        return !hasObservedFineAngle
    }
    if (hasObservedFineAngle ||
        observedEventCount < FOLDABLE_UNFOLD_COARSE_MIN_OBSERVED_EVENTS ||
        distinctRoundedAngles.isEmpty()
    ) {
        return false
    }
    // 连续上报传感器在展平稳态（如 178°~180°）静止时只会产生单一粗挡位样本，
    // 必须观测到全部落在 0°/90°/180° 附近且至少覆盖 2 个不同粗挡位，才判定为虚标分辨率的粗粒度阶跃源。
    var hitStopsMask = 0
    for (angle in distinctRoundedAngles) {
        val stopIndex = FOLDABLE_UNFOLD_COARSE_STOPS.indexOfFirst { stop -> abs(angle - stop) <= 2 }
        if (stopIndex < 0) return false
        hitStopsMask = hitStopsMask or (1 shl stopIndex)
    }
    return Integer.bitCount(hitStopsMask) >= 2
}

/**
 * 判断一次铰链移动是否属于可信的连续细粒度步进。
 * 在观测满 6 次前，若样本直接大幅跳变（>= 35°）并落在 0°/90°/180° 粗挡位，
 * 不应被误记为连续细粒度移动，以免抹掉切屏/姿态兜底脉冲。
 */
internal fun isLikelyFineHingeStep(
    isCoarseSensor: Boolean,
    previousAngleDegrees: Float?,
    nextAngleDegrees: Float,
    hasObservedFineAngle: Boolean,
): Boolean {
    if (isCoarseSensor) return false
    if (hasObservedFineAngle) return true
    if (previousAngleDegrees != null &&
        previousAngleDegrees.isFinite() &&
        abs(nextAngleDegrees - previousAngleDegrees) >= 35f &&
        isNearCoarseHingeStop(nextAngleDegrees)
    ) {
        return false
    }
    return !isNearCoarseHingeStop(nextAngleDegrees) ||
        (previousAngleDegrees != null && abs(nextAngleDegrees - previousAngleDegrees) < 35f)
}

internal fun shouldTriggerShortStopResumePulse(
    stoppedDurationMs: Long,
    angleBeforeStop: Float?,
    firstAngleAfterResume: Float,
): Boolean {
    if (stoppedDurationMs !in 0L..FOLDABLE_UNFOLD_SHORT_STOP_HANDOFF_MS) return false
    val before = angleBeforeStop?.takeIf { it.isFinite() } ?: return false
    if (!firstAngleAfterResume.isFinite()) return false
    return abs(firstAngleAfterResume - before) >= FOLDABLE_UNFOLD_HANDOFF_MIN_DELTA_DEGREES
}

internal fun resolveFoldableUnfoldIdleClearDelayMs(
    hingeAngleDegrees: Float?,
    isCoarseSensor: Boolean = false,
    formFactor: FoldableFormFactor = FoldableFormFactor.BOOK,
    foldPosture: AppFoldPosture = AppFoldPosture.None,
): Long {
    if (isCoarseSensor) {
        if (hingeAngleDegrees != null &&
            hingeAngleDegrees.isFinite() &&
            (hingeAngleDegrees >= FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES ||
                hingeAngleDegrees <= FOLDABLE_UNFOLD_COVER_SHUT_DEGREES)
        ) {
            return FOLDABLE_UNFOLD_NEAR_FLAT_IDLE_CLEAR_DELAY_MS
        }
        return FOLDABLE_UNFOLD_COARSE_IDLE_CLEAR_DELAY_MS
    }
    if (hingeAngleDegrees == null || !hingeAngleDegrees.isFinite()) {
        return FOLDABLE_UNFOLD_IDLE_CLEAR_DELAY_MS
    }
    if (hingeAngleDegrees >= FOLDABLE_UNFOLD_NEAR_FLAT_ANGLE_DEGREES) {
        return FOLDABLE_UNFOLD_NEAR_FLAT_IDLE_CLEAR_DELAY_MS
    }
    // Flip 竖折与 Tabletop 桌立在 75°–135° 半折悬停区间加快散雾落稳，放上桌面立刻清晰可用。
    if (isInFoldableHoverZone(hingeAngleDegrees, formFactor, foldPosture)) {
        return FOLDABLE_UNFOLD_HOVER_IDLE_CLEAR_DELAY_MS
    }
    return FOLDABLE_UNFOLD_IDLE_CLEAR_DELAY_MS
}

/**
 * 依据发生外屏 ↔ 内屏切换时的实时连续铰链角自学习设备切换角（Book 约 20°–85°，Flip 约 45°–65°）。
 * 粗粒度阶跃传感器（0/90/180）禁止参与学习，避免将切换角污染为 90°。
 */
internal fun resolveLearnedSwapHingeProfile(
    current: FoldableLearnedHingeProfile,
    angleAtPanelSwapDegrees: Float?,
    allowLearning: Boolean = true,
): FoldableLearnedHingeProfile {
    if (!allowLearning) return current
    val observed = angleAtPanelSwapDegrees?.takeIf { it.isFinite() } ?: return current
    if (observed !in FOLDABLE_UNFOLD_MIN_SWAP_DEGREES..FOLDABLE_UNFOLD_MAX_SWAP_DEGREES) {
        return current
    }
    val nextSamples = current.swapSamples + 1
    val nextSwap = if (current.swapSamples <= 0) {
        observed
    } else {
        val weight = (1f / nextSamples).coerceAtLeast(FOLDABLE_UNFOLD_SWAP_MIN_WEIGHT)
        current.swapHingeDegrees + (observed - current.swapHingeDegrees) * weight
    }
    return current.copy(
        swapHingeDegrees = nextSwap,
        swapSamples = nextSamples,
    )
}

internal fun resolveLearnedSwapHingeDegrees(
    currentLearnedSwapDegrees: Float,
    angleAtPanelSwapDegrees: Float?,
    allowLearning: Boolean = true,
): Float {
    if (!allowLearning) return currentLearnedSwapDegrees
    val observed = angleAtPanelSwapDegrees?.takeIf { it.isFinite() } ?: return currentLearnedSwapDegrees
    if (observed !in FOLDABLE_UNFOLD_MIN_SWAP_DEGREES..FOLDABLE_UNFOLD_MAX_SWAP_DEGREES) {
        return currentLearnedSwapDegrees
    }
    return currentLearnedSwapDegrees * 0.4f + observed * 0.6f
}

internal data class FoldableHingeSampleInput(
    val previousRawAngle: Float?,
    val lastSignificantAngle: Float?,
    val nextAngle: Float,
    val stalled: Boolean,
    val stallAngle: Float?,
    val wasAtRestPose: Boolean,
    val wasActivelyUnfolding: Boolean,
    val nowMs: Long,
    val lastDetentAtMs: Long,
)

internal data class FoldableHingeSampleDecision(
    val isBaselineEstablishment: Boolean,
    val moved: Boolean,
    val nextSignificantAngle: Float,
    val nextStalled: Boolean,
    val nextAtRestPose: Boolean,
    val nextActivelyUnfolding: Boolean,
    val triggerFlatDetent: Boolean,
    val crossedOppositeRestPose: Boolean = false,
)

internal fun isFoldableHingeAtRestPose(angleDegrees: Float): Boolean {
    return angleDegrees >= FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES ||
        angleDegrees <= FOLDABLE_UNFOLD_COVER_SHUT_DEGREES
}

/**
 * 铰链采样状态机决策：
 * - 首帧建立基线不闪糊；
 * - 静止自动散雾后要求跨过 [FOLDABLE_UNFOLD_STALL_RESUME_DEGREES] (6°) 滞回才重唤醒，防悬停点屏抖动；
 * - 合盖留出 10° 读数死区，离开全展平/全合盖态须再跨过 [FOLDABLE_UNFOLD_REST_LEAVE_DEGREES] 的滞回；
 * - 按 lastSignificantAngle 累计差值，保证慢速平滑展开也能持续触发。
 */
internal fun evaluateFoldableHingeSample(
    input: FoldableHingeSampleInput,
): FoldableHingeSampleDecision {
    val clamped = input.nextAngle.coerceIn(0f, 180f)
    val atRestNow = isFoldableHingeAtRestPose(clamped)

    if (input.previousRawAngle == null || !input.previousRawAngle.isFinite()) {
        return FoldableHingeSampleDecision(
            isBaselineEstablishment = true,
            moved = false,
            nextSignificantAngle = clamped,
            nextStalled = false,
            nextAtRestPose = atRestNow || clamped <= FOLDABLE_UNFOLD_COVER_REST_EXIT_DEGREES,
            nextActivelyUnfolding = false,
            triggerFlatDetent = false,
        )
    }

    val anchor = input.lastSignificantAngle?.takeIf { it.isFinite() } ?: input.previousRawAngle
    val deltaFromAnchor = clamped - anchor

    if (input.stalled) {
        val stallAnchor = input.stallAngle?.takeIf { it.isFinite() } ?: anchor
        val deltaFromStall = abs(clamped - stallAnchor)
        val woke = deltaFromStall >= FOLDABLE_UNFOLD_STALL_RESUME_DEGREES || atRestNow
        if (!woke) {
            return FoldableHingeSampleDecision(
                isBaselineEstablishment = false,
                moved = false,
                nextSignificantAngle = anchor,
                nextStalled = true,
                nextAtRestPose = false,
                nextActivelyUnfolding = false,
                triggerFlatDetent = false,
            )
        }
        val movedAfterWake = !atRestNow
        return FoldableHingeSampleDecision(
            isBaselineEstablishment = false,
            moved = movedAfterWake,
            nextSignificantAngle = clamped,
            nextStalled = false,
            nextAtRestPose = atRestNow,
            nextActivelyUnfolding = movedAfterWake && clamped > stallAnchor,
            triggerFlatDetent = false,
        )
    }

    if (input.wasAtRestPose) {
        val crossedOppositeRestPose =
            (anchor <= FOLDABLE_UNFOLD_COVER_REST_EXIT_DEGREES && clamped >= FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES) ||
                (anchor >= FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES && clamped <= FOLDABLE_UNFOLD_COVER_SHUT_DEGREES)
        if (crossedOppositeRestPose) {
            return FoldableHingeSampleDecision(
                isBaselineEstablishment = false,
                moved = true,
                nextSignificantAngle = clamped,
                nextStalled = false,
                nextAtRestPose = true,
                nextActivelyUnfolding = clamped > anchor,
                triggerFlatDetent = clamped >= FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES &&
                    (input.nowMs - input.lastDetentAtMs) >= FOLDABLE_UNFOLD_DETENT_COOLDOWN_MS,
                crossedOppositeRestPose = true,
            )
        }
        val leftRestBand = clamped > FOLDABLE_UNFOLD_COVER_REST_EXIT_DEGREES &&
            clamped < (FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES - FOLDABLE_UNFOLD_REST_LEAVE_DEGREES)
        if (!leftRestBand) {
            return FoldableHingeSampleDecision(
                isBaselineEstablishment = false,
                moved = false,
                nextSignificantAngle = if (atRestNow) clamped else anchor,
                nextStalled = false,
                nextAtRestPose = true,
                nextActivelyUnfolding = false,
                triggerFlatDetent = false,
            )
        }
        return FoldableHingeSampleDecision(
            isBaselineEstablishment = false,
            moved = true,
            nextSignificantAngle = clamped,
            nextStalled = false,
            nextAtRestPose = false,
            nextActivelyUnfolding = deltaFromAnchor > 0f,
            triggerFlatDetent = false,
        )
    }

    val moved = abs(deltaFromAnchor) >= FOLDABLE_UNFOLD_MOVEMENT_THRESHOLD_DEGREES || atRestNow
    val crossedFlat = input.wasActivelyUnfolding &&
        input.previousRawAngle < FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES &&
        clamped >= FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES &&
        (input.nowMs - input.lastDetentAtMs) >= FOLDABLE_UNFOLD_DETENT_COOLDOWN_MS

    val nextUnfolding = when {
        atRestNow -> false
        moved && deltaFromAnchor > 0.25f -> true
        moved && deltaFromAnchor < -0.25f -> false
        else -> input.wasActivelyUnfolding
    }

    return FoldableHingeSampleDecision(
        isBaselineEstablishment = false,
        moved = moved,
        nextSignificantAngle = if (moved) clamped else anchor,
        nextStalled = false,
        nextAtRestPose = atRestNow,
        nextActivelyUnfolding = nextUnfolding,
        triggerFlatDetent = crossedFlat,
    )
}

/**
 * 将设备自然坐标系的陀螺仪角速度 (gx, gy) 按屏幕旋转角映射到当前显示坐标系下的折痕轴角速度。
 */
internal fun resolveGyroHingeAxisRate(
    gyroX: Float,
    gyroY: Float,
    isHorizontalHinge: Boolean,
    displayRotation: Int?,
): Float {
    val screenAxisX = when (displayRotation) {
        Surface.ROTATION_90 -> -gyroY
        Surface.ROTATION_180 -> -gyroX
        Surface.ROTATION_270 -> gyroY
        else -> gyroX
    }
    val screenAxisY = when (displayRotation) {
        Surface.ROTATION_90 -> gyroX
        Surface.ROTATION_180 -> -gyroY
        Surface.ROTATION_270 -> -gyroX
        else -> gyroY
    }
    return if (isHorizontalHinge) screenAxisX else screenAxisY
}

internal fun resolveFoldableDetentHapticConstant(
    sdkInt: Int = Build.VERSION.SDK_INT,
): Int {
    return if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.SEGMENT_TICK
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
}

/**
 * 统一解析当前显示形态与旋转角度下的真实折痕方向（`true` = 水平折痕，`false` = 垂直折痕）。
 * 着色器几何映射与陀螺仪转轴投影共用此逻辑，避免外屏横屏或切屏瞬间 `FoldingFeature` 暂缺时轴向错位。
 */
internal fun resolveEffectiveIsHorizontalHinge(
    widthPx: Float,
    heightPx: Float,
    displayRole: AppFoldableDisplayRole,
    hingeOrientation: AppHingeOrientation,
    displayRotation: Int?,
    learnedFoldSplitsLong: Boolean?,
    formFactor: FoldableFormFactor = FoldableFormFactor.BOOK,
): Boolean {
    if (displayRole == AppFoldableDisplayRole.Cover) {
        return if (formFactor == FoldableFormFactor.FLIP) {
            displayRotation != Surface.ROTATION_90 && displayRotation != Surface.ROTATION_270
        } else {
            displayRotation == Surface.ROTATION_90 || displayRotation == Surface.ROTATION_270
        }
    }
    return when (hingeOrientation) {
        AppHingeOrientation.Horizontal -> true
        AppHingeOrientation.Vertical -> false
        AppHingeOrientation.None -> {
            if (formFactor == FoldableFormFactor.FLIP) {
                heightPx >= widthPx
            } else if (learnedFoldSplitsLong != null) {
                val splitsX = if (learnedFoldSplitsLong) widthPx >= heightPx else widthPx < heightPx
                !splitsX
            } else {
                false
            }
        }
    }
}

private fun resolveImuScreenSideMultiplier(
    isHorizontalHinge: Boolean,
    displayRotation: Int?,
): Int = when (displayRotation) {
    Surface.ROTATION_90 -> if (isHorizontalHinge) -1 else 1
    Surface.ROTATION_180 -> -1
    Surface.ROTATION_270 -> if (isHorizontalHinge) 1 else -1
    else -> 1
}

/**
 * 将自然竖屏 `ROTATION_0` 下的物理 IMU 所在半区映射到当前屏幕半区（`-1` 左/上，`+1` 右/下）。
 */
internal fun resolveImuScreenSide(
    imuPhysicalSide: Int,
    isHorizontalHinge: Boolean,
    displayRotation: Int?,
): Int {
    val safeSide = when {
        imuPhysicalSide < 0 -> -1
        imuPhysicalSide > 0 -> 1
        else -> return 0
    }
    return safeSide * resolveImuScreenSideMultiplier(isHorizontalHinge, displayRotation)
}

/**
 * 由当前屏幕坐标系下观测到的 IMU 半区（`-1` 左/上，`+1` 右/下）反推自然竖屏 `ROTATION_0` 物理半区。
 */
internal fun resolveImuPhysicalSideFromScreen(
    imuScreenSide: Int,
    isHorizontalHinge: Boolean,
    displayRotation: Int?,
): Int = resolveImuScreenSide(
    imuPhysicalSide = imuScreenSide,
    isHorizontalHinge = isHorizontalHinge,
    displayRotation = displayRotation,
)

internal data class FoldableAutoSideEstimate(
    val movingSide: Int = 0,
    val isDecisionReady: Boolean = false,
    val observedImuPhysicalSide: Int? = null,
)

/**
 * 基于时间积分后的屏轴陀螺仪转角 [gyroIntegratedRad] 与铰链角度累计变化 [hingeDeltaDeg] 判断真实运动侧（`-1` 左/上，
 * `+1` 右/下，`0` 双侧对称）：
 * - 在 Android 屏幕右手坐标系中，右/下侧单动时 `Δφ * Δθ > 0`，左/上侧单动时 `Δφ * Δθ < 0`；
 * - IMU 所在侧明显运动（`s_imu * q >= 0.64` 或 `<= -0.68`）可直接由符号判别运动侧，并在高置信度下自学习物理 IMU 半区；
 * - IMU 所在侧基本静止（`s_imu * q <= 0.36`）允许最高约 36% 手腕微晃，稳定归属为 `-s_imu`；
 * - 仅在累计铰链行程达到 4° 且双向受力均衡（`0.36 < α < 0.64`）时回退双侧对称。
 */
internal fun resolveFoldableAutoMovingPaneSide(
    hingeDeltaDeg: Float,
    gyroIntegratedRad: Float?,
    imuPhysicalSide: Int,
    isHorizontalHinge: Boolean,
    displayRotation: Int?,
    hasReliableHingeAxis: Boolean = true,
): FoldableAutoSideEstimate {
    if (!hasReliableHingeAxis || gyroIntegratedRad == null ||
        !gyroIntegratedRad.isFinite() || !hingeDeltaDeg.isFinite()
    ) {
        return FoldableAutoSideEstimate()
    }
    val absDeltaDeg = abs(hingeDeltaDeg)
    if (absDeltaDeg < FOLDABLE_UNFOLD_AUTO_MIN_DECISION_DEGREES) {
        return FoldableAutoSideEstimate()
    }
    val hingeDeltaRad = Math.toRadians(hingeDeltaDeg.toDouble()).toFloat()
    if (!hingeDeltaRad.isFinite() || abs(hingeDeltaRad) < 1e-4f) {
        return FoldableAutoSideEstimate()
    }
    val ratio = gyroIntegratedRad / hingeDeltaRad
    if (!ratio.isFinite()) {
        return FoldableAutoSideEstimate()
    }

    val absRatio = abs(ratio)
    val safeStoredPhysicalSide = when {
        imuPhysicalSide < 0 -> -1
        imuPhysicalSide > 0 -> 1
        else -> 0
    }
    if (safeStoredPhysicalSide == 0) {
        // 静止的 IMU 无法表明它位于哪一半，只接受有方向的单侧运动证据。
        if (absRatio !in FOLDABLE_UNFOLD_AUTO_OPPOSITE_DIRECT_MIN..FOLDABLE_UNFOLD_AUTO_CALIBRATION_MAX_ABS_RATIO) {
            return FoldableAutoSideEstimate()
        }
        val movingSide = if (ratio < 0f) -1 else 1
        return FoldableAutoSideEstimate(
            movingSide = movingSide,
            isDecisionReady = true,
            observedImuPhysicalSide = if (absDeltaDeg >= FOLDABLE_UNFOLD_AUTO_CALIBRATION_MIN_DEGREES) {
                resolveImuPhysicalSideFromScreen(movingSide, isHorizontalHinge, displayRotation)
            } else null,
        )
    }
    val imuScreenSide = resolveImuScreenSide(
        imuPhysicalSide = safeStoredPhysicalSide,
        isHorizontalHinge = isHorizontalHinge,
        displayRotation = displayRotation,
    )
    val imuMoveFraction = imuScreenSide * ratio

    val movingSide: Int
    val decisionReady: Boolean
    val candidateObservedImuScreenSide: Int?
    when {
        imuMoveFraction >= FOLDABLE_UNFOLD_AUTO_MOVING_FRACTION_MIN -> {
            movingSide = imuScreenSide
            decisionReady = true
            candidateObservedImuScreenSide = null
        }
        imuMoveFraction <= -FOLDABLE_UNFOLD_AUTO_OPPOSITE_DIRECT_MIN -> {
            movingSide = -imuScreenSide
            decisionReady = true
            candidateObservedImuScreenSide = movingSide
        }
        imuMoveFraction <= FOLDABLE_UNFOLD_AUTO_STATIONARY_FRACTION_MAX -> {
            movingSide = -imuScreenSide
            decisionReady = true
            candidateObservedImuScreenSide = null
        }
        else -> {
            movingSide = 0
            decisionReady = absDeltaDeg >= FOLDABLE_UNFOLD_AUTO_BALANCED_MIN_DEGREES
            candidateObservedImuScreenSide = null
        }
    }

    val observedImuPhysicalSide = if (candidateObservedImuScreenSide != null &&
        absDeltaDeg >= FOLDABLE_UNFOLD_AUTO_RECALIBRATION_MIN_DEGREES &&
        absRatio in FOLDABLE_UNFOLD_AUTO_RECALIBRATION_MIN_ABS_RATIO..FOLDABLE_UNFOLD_AUTO_RECALIBRATION_MAX_ABS_RATIO
    ) {
        resolveImuPhysicalSideFromScreen(
            imuScreenSide = candidateObservedImuScreenSide,
            isHorizontalHinge = isHorizontalHinge,
            displayRotation = displayRotation,
        )
    } else {
        null
    }

    return FoldableAutoSideEstimate(
        movingSide = movingSide,
        isDecisionReady = decisionReady,
        observedImuPhysicalSide = observedImuPhysicalSide,
    )
}

/** `null` 等待证据，`0` 确认双侧，`±1` 锁定自然竖屏下的物理半区。 */
internal fun resolveFoldableMovingPhysicalSide(
    currentPhysicalSide: Int?,
    estimate: FoldableAutoSideEstimate,
    isHorizontalHinge: Boolean,
    displayRotation: Int?,
): Int? = currentPhysicalSide ?: estimate.takeIf { it.isDecisionReady }?.let {
    resolveImuPhysicalSideFromScreen(it.movingSide, isHorizontalHinge, displayRotation)
}

internal fun canRenderFoldableUnfoldBlur(
    foldMode: FoldableUnfoldFoldMode,
    displayRole: AppFoldableDisplayRole,
    autoMovingPhysicalSide: Int?,
): Boolean = foldMode != FoldableUnfoldFoldMode.AUTO ||
    displayRole == AppFoldableDisplayRole.Cover || autoMovingPhysicalSide != null

internal data class FoldableShaderGeometry(
    val isHorizontalHinge: Boolean,
    val hingePosPx: Float,
    val eyePosPx: Float,
    val paneSide: Float,
)

/**
 * 解析 Book 与 Flip 形态在内屏、外屏及 0°/90°/180°/270° 旋转下的真实折痕锚点与起雾方向：
 * - Book 外屏自然转轴在左侧（ROTATION_0: 左边垂直轴；90°: 底边水平轴；180°: 右边垂直轴；270°: 顶边水平轴）；
 * - Flip 外屏自然转轴在顶侧（ROTATION_0: 顶边水平轴；90°: 左边垂直轴；180°: 底边水平轴；270°: 右边垂直轴）；
 * - Flip 内屏无 FoldingFeature 时默认折痕切分长边（竖屏水平折痕 / 横屏垂直折痕）。
 */
internal fun resolveFoldableShaderGeometry(
    widthPx: Float,
    heightPx: Float,
    displayRole: AppFoldableDisplayRole,
    hingeOrientation: AppHingeOrientation,
    hingeCenterAxisPx: Float?,
    displayRotation: Int?,
    learnedFoldSplitsLong: Boolean?,
    foldMode: FoldableUnfoldFoldMode,
    autoMovingPhysicalSide: Int? = null,
    formFactor: FoldableFormFactor = FoldableFormFactor.BOOK,
): FoldableShaderGeometry {
    if (displayRole == AppFoldableDisplayRole.Cover) {
        if (formFactor == FoldableFormFactor.FLIP) {
            return when (displayRotation) {
                Surface.ROTATION_90 -> FoldableShaderGeometry(
                    isHorizontalHinge = false,
                    hingePosPx = 0f,
                    eyePosPx = widthPx * 0.5f,
                    paneSide = 1f,
                )
                Surface.ROTATION_180 -> FoldableShaderGeometry(
                    isHorizontalHinge = true,
                    hingePosPx = heightPx,
                    eyePosPx = heightPx * 0.5f,
                    paneSide = -1f,
                )
                Surface.ROTATION_270 -> FoldableShaderGeometry(
                    isHorizontalHinge = false,
                    hingePosPx = widthPx,
                    eyePosPx = widthPx * 0.5f,
                    paneSide = -1f,
                )
                else -> FoldableShaderGeometry(
                    isHorizontalHinge = true,
                    hingePosPx = 0f,
                    eyePosPx = heightPx * 0.5f,
                    paneSide = 1f,
                )
            }
        }
        return when (displayRotation) {
            Surface.ROTATION_90 -> FoldableShaderGeometry(
                isHorizontalHinge = true,
                hingePosPx = heightPx,
                eyePosPx = heightPx * 0.5f,
                paneSide = -1f,
            )
            Surface.ROTATION_180 -> FoldableShaderGeometry(
                isHorizontalHinge = false,
                hingePosPx = widthPx,
                eyePosPx = widthPx * 0.5f,
                paneSide = -1f,
            )
            Surface.ROTATION_270 -> FoldableShaderGeometry(
                isHorizontalHinge = true,
                hingePosPx = 0f,
                eyePosPx = heightPx * 0.5f,
                paneSide = 1f,
            )
            else -> FoldableShaderGeometry(
                isHorizontalHinge = false,
                hingePosPx = 0f,
                eyePosPx = widthPx * 0.5f,
                paneSide = 1f,
            )
        }
    }

    val isHorizontalHinge = resolveEffectiveIsHorizontalHinge(
        widthPx = widthPx,
        heightPx = heightPx,
        displayRole = displayRole,
        hingeOrientation = hingeOrientation,
        displayRotation = displayRotation,
        learnedFoldSplitsLong = learnedFoldSplitsLong,
        formFactor = formFactor,
    )
    val axisLength = if (isHorizontalHinge) heightPx else widthPx

    val hingePos = hingeCenterAxisPx
        ?.takeIf { it > 1f && it < axisLength - 1f }
        ?: (axisLength * 0.5f)
    val paneSide = when (foldMode) {
        FoldableUnfoldFoldMode.SYMMETRIC -> 0f
        FoldableUnfoldFoldMode.SINGLE_LEFT -> -1f
        FoldableUnfoldFoldMode.SINGLE_RIGHT -> 1f
        FoldableUnfoldFoldMode.AUTO -> resolveImuScreenSide(
            imuPhysicalSide = autoMovingPhysicalSide ?: 0,
            isHorizontalHinge = isHorizontalHinge,
            displayRotation = displayRotation,
        ).toFloat()
    }
    return FoldableShaderGeometry(
        isHorizontalHinge = isHorizontalHinge,
        hingePosPx = hingePos,
        eyePosPx = hingePos,
        paneSide = paneSide,
    )
}

/**
 * 在两帧传感器采样间隙按当前铰链角速度做短时前瞻外推，抹平 1° 步进与 HAL 延迟；
 * 停止上报后在 50–150ms 内平滑衰减前瞻量归零，避免过冲。
 */
internal fun estimateFoldableHingeAngle(
    lastAngleDegrees: Float?,
    velocityDegreesPerSecond: Float,
    ageSeconds: Float,
): Float? {
    val base = lastAngleDegrees?.takeIf { it.isFinite() } ?: return null
    if (!velocityDegreesPerSecond.isFinite() || abs(velocityDegreesPerSecond) < 1f) {
        return base.coerceIn(0f, 180f)
    }
    val safeAge = ageSeconds.coerceAtLeast(0f)
    val fade = when {
        safeAge <= FOLDABLE_UNFOLD_LEAD_FADE_START_S -> 1f
        safeAge >= FOLDABLE_UNFOLD_LEAD_FADE_END_S -> 0f
        else -> 1f - (safeAge - FOLDABLE_UNFOLD_LEAD_FADE_START_S) /
            (FOLDABLE_UNFOLD_LEAD_FADE_END_S - FOLDABLE_UNFOLD_LEAD_FADE_START_S)
    }
    val lead = (velocityDegreesPerSecond * FOLDABLE_UNFOLD_VELOCITY_LEAD_S * fade)
        .coerceIn(-FOLDABLE_UNFOLD_MAX_LEAD_DEGREES, FOLDABLE_UNFOLD_MAX_LEAD_DEGREES)
    return (base + lead).coerceIn(0f, 180f)
}

/**
 * 按真实物理像素密度（px/mm）归一化每像素衰减率，避免高 DPI 内屏边缘过暗。
 */
internal fun resolveNormalizedAttenuationFactor(
    baseAttenuationFactor: Float,
    pxPerMm: Float,
): Float {
    val safePxPerMm = pxPerMm.takeIf { it.isFinite() && it > 1f } ?: FOLDABLE_UNFOLD_REFERENCE_PX_PER_MM
    return baseAttenuationFactor * (FOLDABLE_UNFOLD_REFERENCE_PX_PER_MM / safePxPerMm)
}

/**
 * 将实时物理铰链角映射为屏幕光学倾斜角（度）：
 * - Book 内屏：切屏角到 172° 走 1.18 次幂聚焦曲线；
 * - Flip 内屏 / Tabletop 悬停：支持 75°–135° 半折悬停柔性包络——快速连续展开保持完整饱满磨砂，
 *   减速落入悬停桌面态（角速度 < 48°/s 或已进入 Tabletop）时平滑减轻中心雾感并提前清透；
 * - 外屏起手：从合盖死区到切屏角 smoothstep 渐进起雾。
 */
internal fun resolveFoldableUnfoldTargetTiltDegrees(
    hingeAngleDegrees: Float?,
    displayRole: AppFoldableDisplayRole,
    isHingeMoving: Boolean,
    intensity: FoldableUnfoldFrostIntensity = FoldableUnfoldFrostIntensity.STANDARD,
    swapHingeDegrees: Float = FOLDABLE_UNFOLD_DEFAULT_SWAP_DEGREES,
    fallbackPulseTiltDegrees: Float = 0f,
    isSinglePaneMoving: Boolean = false,
    formFactor: FoldableFormFactor = FoldableFormFactor.BOOK,
    foldPosture: AppFoldPosture = AppFoldPosture.None,
    angularSpeedDps: Float = 0f,
): Float {
    val profile = resolveFoldableUnfoldShaderProfile(intensity)
    val maxInnerTilt = if (isSinglePaneMoving) {
        (profile.maxInnerTiltDegrees * 1.18f).coerceAtMost(42f)
    } else {
        profile.maxInnerTiltDegrees
    }
    val clampedFallback = fallbackPulseTiltDegrees.coerceIn(0f, maxInnerTilt)
    if (hingeAngleDegrees == null || !hingeAngleDegrees.isFinite()) {
        return clampedFallback
    }
    if (!isHingeMoving) {
        return clampedFallback
    }
    val angle = hingeAngleDegrees.coerceIn(0f, 180f)
    if (angle >= FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES || angle <= FOLDABLE_UNFOLD_COVER_SHUT_DEGREES) {
        return clampedFallback
    }
    val effectiveSwap = swapHingeDegrees.coerceIn(
        FOLDABLE_UNFOLD_MIN_SWAP_DEGREES,
        FOLDABLE_UNFOLD_MAX_SWAP_DEGREES,
    )
    val sensorTilt = when (displayRole) {
        AppFoldableDisplayRole.Cover -> {
            val linear = ((angle - FOLDABLE_UNFOLD_COVER_SHUT_DEGREES) /
                (effectiveSwap - FOLDABLE_UNFOLD_COVER_SHUT_DEGREES))
                .coerceIn(0f, 1f)
            val smooth = linear * linear * (3f - 2f * linear)
            smooth * profile.maxCoverTiltDegrees
        }
        AppFoldableDisplayRole.Inner,
        AppFoldableDisplayRole.UnknownFoldable,
        AppFoldableDisplayRole.Standard -> {
            val foldFraction = ((FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES - angle) /
                (FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES - effectiveSwap))
                .coerceIn(0f, 1f)
            val exponent = if (formFactor == FoldableFormFactor.FLIP) 1.26 else 1.18
            val baseTilt = foldFraction.toDouble().pow(exponent).toFloat() * maxInnerTilt
            val hoverAttenuation = if (isInFoldableHoverZone(angle, formFactor, foldPosture)) {
                val slowBlend = if (foldPosture == AppFoldPosture.Tabletop) {
                    1f
                } else {
                    (1f - (abs(angularSpeedDps) / FOLDABLE_UNFOLD_HOVER_SLOW_SPEED_DPS)).coerceIn(0f, 1f)
                }
                val distFromCenter = (angle - FOLDABLE_UNFOLD_HOVER_CENTER_DEGREES) / 26f
                val hoverBell = exp(-(distFromCenter * distFromCenter))
                1f - 0.34f * hoverBell * slowBlend
            } else {
                1f
            }
            baseTilt * hoverAttenuation
        }
    }
    return maxOf(sensorTilt, clampedFallback)
}

/** 保留已确认的内外屏角色，补足 WindowManager 在外屏不报告折痕时的切换信息。 */
internal class FoldableUnfoldDisplayRoleHistory {
    private var confirmedRole: AppFoldableDisplayRole? = null
    private var observedCompactStandard: Boolean = false
    private var observedWideInner: Boolean = false

    fun resolveRole(
        role: AppFoldableDisplayRole,
        shortSideDp: Int,
        isInMultiWindowMode: Boolean,
    ): AppFoldableDisplayRole {
        return if (role == AppFoldableDisplayRole.Standard && observedWideInner && !isInMultiWindowMode &&
            shortSideDp in 1 until FOLDABLE_BOOK_INNER_SHORT_SIDE_DP
        ) {
            AppFoldableDisplayRole.Cover
        } else {
            role
        }
    }

    fun update(role: AppFoldableDisplayRole, shortSideDp: Int? = null): Boolean {
        if (role == AppFoldableDisplayRole.Standard) {
            if (confirmedRole == null &&
                shortSideDp != null &&
                shortSideDp in 1 until FOLDABLE_BOOK_INNER_SHORT_SIDE_DP
            ) {
                observedCompactStandard = true
            }
            return false
        }
        if (role != AppFoldableDisplayRole.Cover && role != AppFoldableDisplayRole.Inner) return false
        if (role == AppFoldableDisplayRole.Inner &&
            shortSideDp != null && shortSideDp >= FOLDABLE_BOOK_INNER_SHORT_SIDE_DP
        ) {
            observedWideInner = true
        }
        val previous = confirmedRole
        val promotedFromCompactStandard = previous == null &&
            role == AppFoldableDisplayRole.Inner &&
            observedCompactStandard &&
            (shortSideDp == null || shortSideDp >= FOLDABLE_BOOK_INNER_SHORT_SIDE_DP)
        confirmedRole = role
        observedCompactStandard = false
        return promotedFromCompactStandard || (previous != null && previous != role)
    }
}

internal fun canUseFineAngleForFoldableScreenSwitch(
    hingeAngleDegrees: Float?,
    hasRecentFineMovement: Boolean,
): Boolean = hasRecentFineMovement && hingeAngleDegrees != null &&
    hingeAngleDegrees.isFinite() && !isFoldableHingeAtRestPose(hingeAngleDegrees)

/**
 * 姿态兜底：半折进入展平时解除磨砂，进入半折时由窗口姿态补足缺失的连续角度。
 */
internal fun shouldClearTiltOnPostureChange(
    previousPosture: AppFoldPosture?,
    nextPosture: AppFoldPosture,
): Boolean {
    return (previousPosture == AppFoldPosture.Book || previousPosture == AppFoldPosture.Tabletop) &&
        nextPosture == AppFoldPosture.Flat
}

internal fun shouldPulseTiltOnPostureHalfOpened(
    previousPosture: AppFoldPosture?,
    nextPosture: AppFoldPosture,
    isCoarseSensor: Boolean,
    hasRecentFineMovement: Boolean = !isCoarseSensor,
): Boolean {
    return (isCoarseSensor || !hasRecentFineMovement) &&
        (previousPosture == AppFoldPosture.Flat || previousPosture == AppFoldPosture.None) &&
        (nextPosture == AppFoldPosture.Book || nextPosture == AppFoldPosture.Tabletop)
}

internal fun hasSignificantHingeMovement(
    previousAngleDegrees: Float?,
    nextAngleDegrees: Float,
): Boolean {
    if (previousAngleDegrees == null || !previousAngleDegrees.isFinite()) return false
    return abs(nextAngleDegrees - previousAngleDegrees) >= FOLDABLE_UNFOLD_MOVEMENT_THRESHOLD_DEGREES
}

internal fun stepFoldableUnfoldTilt(
    currentTiltDegrees: Float,
    targetTiltDegrees: Float,
    dtSeconds: Float,
    isSettlingToRest: Boolean = false,
    angularSpeedDps: Float = 0f,
    isSettlingInHoverZone: Boolean = false,
): Float {
    val safeDt = dtSeconds.coerceIn(0f, 0.05f)
    if (safeDt <= 0f) return currentTiltDegrees
    // 五段式物理手感：跟手起雾极快(32)，快甩展平干脆收尾(38)，普通展平爽脆(20)，
    // Flip/桌立半折悬停收雾利落柔和(12.5)，一般半折静止散雾柔和(7.5)。
    val responseRate = when {
        targetTiltDegrees > currentTiltDegrees -> 32f
        isSettlingToRest && isSettlingInHoverZone -> 12.5f
        isSettlingToRest -> 7.5f
        abs(angularSpeedDps) >= FOLDABLE_UNFOLD_FAST_FLICK_DPS -> 38f
        else -> 20f
    }
    val alpha = (1f - exp(-responseRate * safeDt)).coerceIn(0f, 1f)
    val next = currentTiltDegrees + (targetTiltDegrees - currentTiltDegrees) * alpha
    return if (abs(next - targetTiltDegrees) < FOLDABLE_UNFOLD_TILT_EPSILON &&
        targetTiltDegrees < FOLDABLE_UNFOLD_TILT_EPSILON
    ) {
        0f
    } else {
        next
    }
}

internal fun observeDistinctHingeAngle(
    distinct: MutableSet<Int>,
    angleDegrees: Float,
    maxTracked: Int = 16,
) {
    if (distinct.size < maxTracked && angleDegrees.isFinite()) {
        distinct.add(angleDegrees.roundToInt())
    }
}

internal enum class FoldableDiagnosticSeverity {
    OK,
    WARNING,
    ERROR,
}

internal enum class FoldableDiagnosticIssueCode {
    ANDROID_VERSION_UNSUPPORTED,
    NOT_DETECTED_AS_FOLDABLE,
    USER_SWITCH_DISABLED,
    SYSTEM_REDUCE_MOTION,
    MULTI_WINDOW_BLOCKED,
    PIP_MODE_BLOCKED,
    NO_HARDWARE_ACCELERATION,
    SHADER_COMPILE_FAILED,
    NO_HINGE_SENSOR_FOUND,
    SENSOR_REGISTRATION_FAILED,
    SENSOR_SILENT_PERMISSION_OR_HAL,
    SENSOR_SAMPLES_REJECTED,
    SENSOR_EVENTS_NOT_MOVING,
    LIFECYCLE_STOPPED_DURING_SWITCH,
    RENDER_BLOCKED_BY_LOW_BLUR_BUDGET,
    RENDER_BLOCKED_BY_SURFACE_VIEW,
    COARSE_SENSOR_FALLBACK_ACTIVE,
    HEALTHY_ACTIVE,
}

internal data class FoldableDiagnosticFinding(
    val code: FoldableDiagnosticIssueCode,
    val severity: FoldableDiagnosticSeverity,
    val detail: String = "",
)

internal data class FoldableDiagnosticSnapshot(
    val sdkInt: Int,
    val supported: Boolean,
    val hasFeatureHingeAngle: Boolean,
    val userEnabled: Boolean,
    val reduceMotion: Boolean,
    val isInMultiWindowMode: Boolean,
    val isInPipMode: Boolean,
    val isHardwareAccelerated: Boolean,
    val shadersReady: Boolean,
    val shaderError: String?,
    val candidateCount: Int,
    val suspiciousUnmatchedSensorCount: Int = 0,
    val sensorRegistered: Boolean,
    val sensorRegistrationError: String? = null,
    val isCoarseSensor: Boolean,
    val totalRawHingeEvents: Long = 0L,
    val movedHingeEvents: Long = 0L,
    val rejectedHingeEvents: Long = 0L,
    val lastRejectedRawAngle: Float? = null,
    val gyroRegistered: Boolean = false,
    val gyroEventCount: Long = 0L,
    val roleTransitionCount: Int = 0,
    val postureTransitionCount: Int = 0,
    val fallbackPulseCount: Int = 0,
    val lifecycleStopCount: Int = 0,
    val maxObservedTiltDegrees: Float = 0f,
    val appliedRenderFrames: Long = 0L,
    val renderBlockedByLowBlurCount: Long = 0L,
    val renderBlockedBySurfaceViewCount: Long = 0L,
    val hasObservedHingeInteraction: Boolean = false,
)

/**
 * 折叠屏动效根因自动诊断器：
 * 按「系统支持 -> 门控开关 -> GPU 着色器 -> 传感器发现/注册/回调 -> 生命周期与渲染拦截」逐层定位根因。
 */
internal fun diagnoseFoldableUnfoldIssues(
    snapshot: FoldableDiagnosticSnapshot,
): List<FoldableDiagnosticFinding> {
    val findings = mutableListOf<FoldableDiagnosticFinding>()
    if (snapshot.sdkInt < Build.VERSION_CODES.TIRAMISU) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.ANDROID_VERSION_UNSUPPORTED,
            severity = FoldableDiagnosticSeverity.ERROR,
            detail = "API ${snapshot.sdkInt} < 33",
        )
        return findings
    }
    if (!snapshot.supported) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.NOT_DETECTED_AS_FOLDABLE,
            severity = FoldableDiagnosticSeverity.ERROR,
            detail = "featureHinge=${snapshot.hasFeatureHingeAngle}, candidates=${snapshot.candidateCount}, unmatched=${snapshot.suspiciousUnmatchedSensorCount}",
        )
    }
    if (!snapshot.userEnabled) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.USER_SWITCH_DISABLED,
            severity = FoldableDiagnosticSeverity.WARNING,
        )
    }
    if (snapshot.reduceMotion) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.SYSTEM_REDUCE_MOTION,
            severity = FoldableDiagnosticSeverity.WARNING,
        )
    }
    if (snapshot.isInMultiWindowMode) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.MULTI_WINDOW_BLOCKED,
            severity = FoldableDiagnosticSeverity.ERROR,
        )
    }
    if (snapshot.isInPipMode) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.PIP_MODE_BLOCKED,
            severity = FoldableDiagnosticSeverity.WARNING,
        )
    }
    if (!snapshot.isHardwareAccelerated) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.NO_HARDWARE_ACCELERATION,
            severity = FoldableDiagnosticSeverity.ERROR,
        )
    }
    val shouldMountShaders = shouldMountFoldableUnfoldShaderLayer(
        sdkInt = snapshot.sdkInt,
        enabledByUser = snapshot.userEnabled,
        supported = snapshot.supported,
        reduceMotion = snapshot.reduceMotion,
    )
    if (!snapshot.shaderError.isNullOrBlank() ||
        (shouldMountShaders && snapshot.isHardwareAccelerated && !snapshot.shadersReady)
    ) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.SHADER_COMPILE_FAILED,
            severity = FoldableDiagnosticSeverity.ERROR,
            detail = snapshot.shaderError.orEmpty(),
        )
    }
    if (snapshot.candidateCount == 0) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.NO_HINGE_SENSOR_FOUND,
            severity = FoldableDiagnosticSeverity.ERROR,
            detail = "unmatched=${snapshot.suspiciousUnmatchedSensorCount}",
        )
    } else if (!snapshot.sensorRegistered && snapshot.supported && snapshot.userEnabled && !snapshot.isInMultiWindowMode) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.SENSOR_REGISTRATION_FAILED,
            severity = FoldableDiagnosticSeverity.ERROR,
            detail = snapshot.sensorRegistrationError.orEmpty(),
        )
    } else if (snapshot.sensorRegistered && snapshot.totalRawHingeEvents == 0L) {
        val gyroAlsoSilent = snapshot.gyroRegistered && snapshot.gyroEventCount == 0L
        if (snapshot.hasObservedHingeInteraction || gyroAlsoSilent) {
            findings += FoldableDiagnosticFinding(
                code = FoldableDiagnosticIssueCode.SENSOR_SILENT_PERMISSION_OR_HAL,
                severity = FoldableDiagnosticSeverity.ERROR,
                detail = "hingeEv=0, gyroReg=${snapshot.gyroRegistered}, gyroEv=${snapshot.gyroEventCount}",
            )
        }
    }
    if (snapshot.rejectedHingeEvents > 0L) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.SENSOR_SAMPLES_REJECTED,
            severity = FoldableDiagnosticSeverity.WARNING,
            detail = "rejected=${snapshot.rejectedHingeEvents}, lastRaw=${snapshot.lastRejectedRawAngle ?: "na"}",
        )
    }
    if (snapshot.totalRawHingeEvents > 0L &&
        snapshot.movedHingeEvents == 0L &&
        snapshot.fallbackPulseCount == 0 &&
        snapshot.hasObservedHingeInteraction
    ) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.SENSOR_EVENTS_NOT_MOVING,
            severity = FoldableDiagnosticSeverity.WARNING,
            detail = "raw=${snapshot.totalRawHingeEvents}, moved=0",
        )
    }
    if (snapshot.lifecycleStopCount > 0 && snapshot.appliedRenderFrames == 0L) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.LIFECYCLE_STOPPED_DURING_SWITCH,
            severity = FoldableDiagnosticSeverity.WARNING,
            detail = "stops=${snapshot.lifecycleStopCount}",
        )
    }
    if (snapshot.maxObservedTiltDegrees > 0.5f && snapshot.appliedRenderFrames == 0L) {
        if (snapshot.renderBlockedByLowBlurCount > 0L) {
            findings += FoldableDiagnosticFinding(
                code = FoldableDiagnosticIssueCode.RENDER_BLOCKED_BY_LOW_BLUR_BUDGET,
                severity = FoldableDiagnosticSeverity.WARNING,
                detail = "blocked=${snapshot.renderBlockedByLowBlurCount}",
            )
        }
        if (snapshot.renderBlockedBySurfaceViewCount > 0L) {
            findings += FoldableDiagnosticFinding(
                code = FoldableDiagnosticIssueCode.RENDER_BLOCKED_BY_SURFACE_VIEW,
                severity = FoldableDiagnosticSeverity.WARNING,
                detail = "blocked=${snapshot.renderBlockedBySurfaceViewCount}",
            )
        }
    }
    if (snapshot.isCoarseSensor && snapshot.candidateCount > 0) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.COARSE_SENSOR_FALLBACK_ACTIVE,
            severity = FoldableDiagnosticSeverity.WARNING,
        )
    }
    if (findings.none { it.severity == FoldableDiagnosticSeverity.ERROR || it.severity == FoldableDiagnosticSeverity.WARNING }) {
        findings += FoldableDiagnosticFinding(
            code = FoldableDiagnosticIssueCode.HEALTHY_ACTIVE,
            severity = FoldableDiagnosticSeverity.OK,
        )
    }
    return findings
}

internal fun formatFoldableHingeDiagnosticsReport(
    manufacturer: String,
    model: String,
    androidRelease: String,
    sdkInt: Int,
    displayRole: AppFoldableDisplayRole,
    formFactor: FoldableFormFactor,
    posture: AppFoldPosture,
    displayRotation: Int?,
    windowWidthDp: Int,
    windowHeightDp: Int,
    hingeOrientation: AppHingeOrientation,
    hingeBoundsText: String?,
    activeSensorName: String?,
    isStandardSensor: Boolean,
    isCoarseSensor: Boolean,
    latestAngleDegrees: Int?,
    shadersReady: Boolean,
    isHardwareAccelerated: Boolean,
    candidateSummaries: List<String>,
    gateSummary: String = "",
    sensorRegistered: Boolean = false,
    maxObservedTiltDegrees: Float = 0f,
    appliedRenderFrames: Long = 0L,
    maxAppliedTiltDegrees: Float = 0f,
    lastAppliedGeometry: String? = null,
    shaderError: String? = null,
    hasFeatureHingeAngle: Boolean? = null,
    findings: List<FoldableDiagnosticFinding> = emptyList(),
    suspiciousSensorSummaries: List<String> = emptyList(),
    gyroSummary: String? = null,
    eventSummary: String? = null,
    lifecycleSummary: String? = null,
    renderBlockSummary: String? = null,
): String = buildString {
    appendLine("BiliPai Foldable Hinge Diagnostics")
    appendLine("Device: $manufacturer $model (Android $androidRelease, API $sdkInt)")
    if (hasFeatureHingeAngle != null) {
        appendLine("Features: FEATURE_SENSOR_HINGE_ANGLE=$hasFeatureHingeAngle")
    }
    appendLine(
        "Display: role=$displayRole, form=$formFactor, posture=$posture, " +
            "rotation=${displayRotation ?: "unknown"}, window=${windowWidthDp}x${windowHeightDp}dp"
    )
    appendLine("Hinge: orientation=$hingeOrientation, bounds=${hingeBoundsText ?: "none"}")
    if (gateSummary.isNotBlank()) {
        appendLine("Gates: $gateSummary")
    }
    if (findings.isNotEmpty()) {
        appendLine(
            "Diagnosis: " + findings.joinToString("; ") { finding ->
                if (finding.detail.isBlank()) "${finding.severity}:${finding.code}"
                else "${finding.severity}:${finding.code}(${finding.detail})"
            }
        )
    }
    appendLine(
        "Sensor: active=${activeSensorName ?: "none"} " +
            "(reg=$sensorRegistered, standard=$isStandardSensor, coarse=$isCoarseSensor, " +
            "angle=${latestAngleDegrees?.let { "${it}°" } ?: "--"}, " +
            "maxTilt=${"%.1f".format(maxObservedTiltDegrees)}°)"
    )
    if (!gyroSummary.isNullOrBlank()) {
        appendLine("Gyro: $gyroSummary")
    }
    if (!eventSummary.isNullOrBlank()) {
        appendLine("Events: $eventSummary")
    }
    if (!lifecycleSummary.isNullOrBlank()) {
        appendLine("Lifecycle: $lifecycleSummary")
    }
    appendLine("Candidates (${candidateSummaries.size}): ${if (candidateSummaries.isEmpty()) "none" else candidateSummaries.joinToString("; ")}")
    if (suspiciousSensorSummaries.isNotEmpty()) {
        appendLine("OtherFoldSensors (${suspiciousSensorSummaries.size}): ${suspiciousSensorSummaries.joinToString("; ")}")
    }
    appendLine(
        "Render: appliedFrames=$appliedRenderFrames, maxAppliedTilt=${"%.1f".format(maxAppliedTiltDegrees)}°, " +
            "lastGeo=${lastAppliedGeometry ?: "none"}"
    )
    if (!renderBlockSummary.isNullOrBlank()) {
        appendLine("RenderBlocks: $renderBlockSummary")
    }
    append("Shader: ready=$shadersReady, hwAccel=$isHardwareAccelerated")
    if (!shaderError.isNullOrBlank()) {
        append(", error=$shaderError")
    }
}
