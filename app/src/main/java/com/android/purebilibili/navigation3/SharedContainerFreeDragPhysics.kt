package com.android.purebilibili.navigation3

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import top.yukonga.miuix.kmp.nav.transition.NavGesture
import top.yukonga.miuix.kmp.nav.transition.NavSettle
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 360° 自由跟手返回期间浮点卡片在宿主坐标系中的实时几何姿态。
 */
internal data class SharedContainerFreeDragPose(
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val cornerProgress: Float,
    val rotationZ: Float,
) {
    fun toDeterministicGeometry(
        hostWidthPx: Float,
        hostHeightPx: Float,
        scaleDestinationToWidth: Boolean,
    ): DeterministicSharedContainerGeometry {
        val safeW = hostWidthPx.coerceAtLeast(1f)
        val safeH = hostHeightPx.coerceAtLeast(1f)
        val outerScaleX = (width / safeW).coerceAtLeast(0.01f)
        val outerScaleY = (height / safeH).coerceAtLeast(0.01f)
        val left = centerX - width * 0.5f
        val top = centerY - height * 0.5f
        return if (scaleDestinationToWidth) {
            DeterministicSharedContainerGeometry(
                outerScaleX = outerScaleX,
                outerScaleY = outerScaleY,
                translationX = left,
                translationY = top,
                innerScaleX = 1f,
                innerScaleY = outerScaleX / outerScaleY,
                innerTransformOrigin = TransformOrigin(0.5f, 0f),
            )
        } else {
            DeterministicSharedContainerGeometry(
                outerScaleX = outerScaleX,
                outerScaleY = outerScaleY,
                translationX = left,
                translationY = top,
                innerScaleX = 1f / outerScaleX,
                innerScaleY = 1f / outerScaleY,
                innerTransformOrigin = TransformOrigin(0f, 0f),
            )
        }
    }
}

internal data class SharedContainerFreeDragSample(
    val geometry: DeterministicSharedContainerGeometry,
    val cornerProgress: Float,
    val rotationZ: Float,
    val contentOpen: Float,
)

internal const val FREE_DRAG_PREVIEW_FRACTION = 0.44f
private const val FREE_DRAG_MAX_VELOCITY_PX_PER_SEC = 4800f
private const val FREE_DRAG_MAX_PROGRESS = 0.999f
private const val FREE_DRAG_ASYMPTOTIC_MIN_SCALE = 0.52f
private const val FREE_DRAG_SCALE_DECAY_RATE = 1.65f
private const val FREE_DRAG_COMMIT_POS_OMEGA = 18.0f
private const val FREE_DRAG_CANCEL_POS_OMEGA = 20.0f
private const val FREE_DRAG_COMMIT_SIZE_OMEGA = 16.5f
private const val FREE_DRAG_CANCEL_SIZE_OMEGA = 19.0f
private const val FREE_DRAG_TAIL_ENVELOPE_THRESHOLD = 0.15f
internal const val FREE_DRAG_RETURN_MS = 170

/** 临界阻尼二阶弹簧解析解：x(0)=initialOffset，x'(0)=initialVelocity，平滑收敛至 0 无过冲抖动。 */
internal fun evaluateCriticallyDampedSpringError(
    initialOffset: Float,
    initialVelocity: Float,
    angularFrequency: Float,
    elapsedSeconds: Float,
): Float {
    if (!initialOffset.isFinite() || !angularFrequency.isFinite() || angularFrequency <= 0f) return 0f
    val t = if (elapsedSeconds.isFinite()) elapsedSeconds.coerceAtLeast(0f) else 0f
    if (t == 0f) return initialOffset
    val v0 = if (initialVelocity.isFinite()) initialVelocity else 0f
    val decay = exp(-angularFrequency * t)
    return (initialOffset + (v0 + angularFrequency * initialOffset) * t) * decay
}

/** 渐近阻尼缩放进度 [0, 1)：前段跟手，拉远后阻尼渐重，避免在阈值处突然“刹死”。 */
internal fun resolveFreeDragAsymptoticScaleEase(normalizedDistance: Float): Float {
    if (!normalizedDistance.isFinite() || normalizedDistance <= 0f) return 0f
    return (1f - exp(-FREE_DRAG_SCALE_DECAY_RATE * normalizedDistance)).coerceIn(0f, 1f)
}

private fun freeDragSmoothstep(edge0: Float, edge1: Float, x: Float): Float {
    if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
    val u = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return u * u * (3f - 2f * u)
}

/** 拖远与折返使用相同的完整预览区间，绕圈时只改变倾角。 */
internal fun freeDragBlurProgress(covered: Float): Float {
    val depth = (1f - covered) / (FREE_DRAG_PREVIEW_FRACTION * FREE_DRAG_MAX_PROGRESS)
    return 1f - freeDragSmoothstep(0f, 1f, depth)
}

internal fun resolveFreeDragReferenceExtentPx(
    hostWidthPx: Float,
    hostHeightPx: Float,
): Float = (minOf(hostWidthPx, hostHeightPx) * 0.80f).coerceAtLeast(1f)

/**
 * 将全向 2D 位移 (dx, dy) 归一化为导航深度进度，供底页去模糊、源卡隐藏与返回胶囊同步消费。
 */
internal fun resolveFreeDragProgress(
    dx: Float,
    dy: Float,
    hostWidthPx: Float,
    hostHeightPx: Float,
): Float {
    if (!dx.isFinite() || !dy.isFinite() || hostWidthPx <= 1f || hostHeightPx <= 1f) return 0f
    val dist = hypot(dx, dy)
    val extent = resolveFreeDragReferenceExtentPx(hostWidthPx, hostHeightPx)
    return (dist / extent).coerceIn(0f, FREE_DRAG_MAX_PROGRESS)
}

/** 只有远离起点的速度能推进背景。绕圈、折返及越过缩放终点时保留位置惯性。 */
internal fun freeDragDepthVelocity(dx: Float, dy: Float, vx: Float, vy: Float, extent: Float): Float {
    val distance = hypot(dx, dy)
    if (distance <= 0f || distance >= extent * FREE_DRAG_MAX_PROGRESS) return 0f
    return ((dx * vx + dy * vy) / (distance * extent)).coerceAtLeast(0f)
}

/**
 * 360° 自由拖拽松手判定：
 * - 向起点强力回甩且位移未越过远距阈值时取消回弹；
 * - 任一方向快速甩出或拖离超过 24% 短边即提交返回，承接实时 2D 速度飞回来源卡片。
 */
internal fun shouldCommitFreeDragReturn(
    dx: Float,
    dy: Float,
    velocityX: Float,
    velocityY: Float,
    hostWidthPx: Float,
    hostHeightPx: Float,
    density: Float,
): Boolean {
    if (!dx.isFinite() || !dy.isFinite() || hostWidthPx <= 1f || hostHeightPx <= 1f) return false
    val safeDensity = density.coerceAtLeast(0.5f)
    val shortSide = minOf(hostWidthPx, hostHeightPx)
    val dist = hypot(dx, dy)
    val vx = if (velocityX.isFinite()) velocityX else 0f
    val vy = if (velocityY.isFinite()) velocityY else 0f
    val speed = hypot(vx, vy)
    val radialVelocity = if (dist > 1f) (dx * vx + dy * vy) / dist else speed
    if (radialVelocity < -520f * safeDensity && dist < shortSide * 0.48f) {
        return false
    }
    if (speed >= 780f * safeDensity && radialVelocity >= 260f * safeDensity && dist >= 28f * safeDensity) {
        return true
    }
    return dist >= shortSide * 0.24f
}

/** 拖动时整页以按下点为枢轴等比缩放，原卡片宽高仅在确认返回后参与计算。 */
internal fun resolveFreeDragCardPose(
    dx: Float,
    dy: Float,
    initialTouchX: Float,
    initialTouchY: Float,
    progress: Float,
    hostWidthPx: Float,
    hostHeightPx: Float,
    isSystemPredictiveBack: Boolean,
    grab: SharedContainerFreeDragPose? = null,
): SharedContainerFreeDragPose {
    val safeW = hostWidthPx.coerceAtLeast(1f)
    val safeH = hostHeightPx.coerceAtLeast(1f)
    val safeDx = if (dx.isFinite()) dx else 0f
    val safeDy = if (dy.isFinite()) dy else 0f
    val clampedProgress = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    val extent = resolveFreeDragReferenceExtentPx(safeW, safeH)
    val rawDistRatio = hypot(safeDx, safeDy) / extent
    val effectiveDistance = if (isSystemPredictiveBack) {
        maxOf(rawDistRatio, clampedProgress)
    } else {
        maxOf(rawDistRatio, clampedProgress * 0.9f)
    }.coerceAtLeast(0f)
    val scaleEase = resolveFreeDragAsymptoticScaleEase(effectiveDistance)
    val t = effectiveDistance.coerceAtMost(1f)
    val cornerEase = t * (1f + t * (1f - t))
    val startW = grab?.width ?: safeW
    val startH = grab?.height ?: safeH
    val startX = grab?.centerX ?: (safeW * 0.5f)
    val startY = grab?.centerY ?: (safeH * 0.5f)
    val width = startW + (safeW * FREE_DRAG_ASYMPTOTIC_MIN_SCALE - startW) * scaleEase
    val height = startH + (safeH * FREE_DRAG_ASYMPTOTIC_MIN_SCALE - startH) * scaleEase
    val anchorX = if (initialTouchX.isFinite()) initialTouchX.coerceIn(0f, safeW) else startX
    val anchorY = if (initialTouchY.isFinite()) initialTouchY.coerceIn(0f, safeH) else startY
    // 沿手指方向轻微倾斜。二次抓取只应用相对转角，保持指下的内容不滑移。
    val previousTilt = grab?.rotationZ ?: 0f
    val horizontal = (safeDx / extent).coerceIn(-1f, 1f)
    val tilt = previousTilt + (1.2f * horizontal - previousTilt) * cornerEase
    val radians = (tilt - previousTilt) * (kotlin.math.PI / 180.0).toFloat()
    val c = cos(radians)
    val s = sin(radians)
    val armX = (anchorX - startX) * width / startW
    val armY = (anchorY - startY) * height / startH
    val centerX = anchorX + safeDx - (armX * c - armY * s)
    val centerY = anchorY + safeDy - (armX * s + armY * c)
    val cornerProgress = (grab?.cornerProgress ?: 1f) * (1f - cornerEase)
    return SharedContainerFreeDragPose(
        centerX = centerX,
        centerY = centerY,
        width = width,
        height = height,
        cornerProgress = cornerProgress,
        rotationZ = tilt,
    )
}

internal fun isGestureEligibleForFreeDrag(
    gesture: NavGesture?,
    freeDragEnabled: Boolean,
    isVideoMediaCard: Boolean,
    hasOpened: Boolean,
    reducedMotion: Boolean,
    engaged: Boolean = false,
): Boolean {
    if (!freeDragEnabled || !isVideoMediaCard || !hasOpened || reducedMotion || gesture == null) {
        return false
    }
    if (!gesture.touchX.isFinite() || !gesture.initialTouchX.isFinite()) return false
    if (!gesture.touchY.isFinite() || !gesture.initialTouchY.isFinite()) return false
    if (gesture.freeDrag || engaged) return true
    val dx = gesture.touchX - gesture.initialTouchX
    val dy = gesture.touchY - gesture.initialTouchY
    return abs(dx) > 0.5f || abs(dy) > 0.5f
}

/** 按导航进度同步位置与尺寸，松手时只叠加短暂的二维惯性，终点严格对齐来源。 */
internal class SharedContainerFreeDragController {
    private var engaged: Boolean = false
    private var lastRenderedPose: SharedContainerFreeDragPose? = null
    private var lastFrameNanos: Long = Long.MIN_VALUE
    private var estimatedVx: Float = 0f
    private var estimatedVy: Float = 0f

    private var grabPose: SharedContainerFreeDragPose? = null
    private var grabX = 0f
    private var grabY = 0f
    private var grabProgress = 0f
    private var lastOpen = 1f
    private var releaseOpen = 1f
    private var releasePose: SharedContainerFreeDragPose? = null
    private var frozenGesture: NavGesture? = null
    private var wasSettling: Boolean = false

    private var activeSettle: NavSettle? = null
    private var releaseVx = 0f
    private var releaseVy = 0f

    val isActive: Boolean get() = engaged

    /** 自由拖拽与其取消回弹期间，来源卡槽必须保持隐藏，避免浮卡旁出现原卡片。 */
    fun hidesSourceCard(gesture: NavGesture?, settle: NavSettle?): Boolean =
        (settle == null && gesture?.freeDrag == true) ||
            (engaged && settle?.phase != NavSettlePhase.Commit)

    fun reset() {
        engaged = false
        lastRenderedPose = null
        resetVelocity()
        lastOpen = 1f
        grabPose = null
        grabProgress = 0f
        wasSettling = false
        clearSettleAnimations()
    }

    private fun clearSettleAnimations() {
        releasePose = null
        frozenGesture = null
        activeSettle = null
    }

    fun sample(
        gesture: NavGesture?,
        settle: NavSettle?,
        openFraction: Float,
        sourceRect: Rect,
        hostWidthPx: Float,
        hostHeightPx: Float,
        scaleDestinationToWidth: Boolean,
        freeDragEnabled: Boolean,
        isVideoMediaCard: Boolean,
        hasOpened: Boolean,
        reducedMotion: Boolean,
        durationScale: Float,
        frameNanos: Long,
    ): SharedContainerFreeDragSample? {
        if (!freeDragEnabled || !isVideoMediaCard || !hasOpened || reducedMotion ||
            hostWidthPx <= 1f || hostHeightPx <= 1f || !openFraction.isFinite()
        ) {
            reset()
            return null
        }

        // 1. 手指拖拽期（settle == null）
        if (settle == null) {
            lastOpen = openFraction.coerceIn(0f, 1f)
            if (!isGestureEligibleForFreeDrag(gesture, freeDragEnabled, isVideoMediaCard, hasOpened, reducedMotion, engaged)) {
                if (gesture == null) reset()
                return null
            }
            val activeGesture = requireNotNull(gesture)
            // 重新抓取以当时看到的卡片为起点，来回拖动同一距离得到完全相同的姿态。
            if (wasSettling && activeGesture === frozenGesture) {
                // stop() 已结束旧回弹，新触点尚未发布。保持上一帧，不用旧手势建立抓取锚点。
                val held = requireNotNull(lastRenderedPose)
                return SharedContainerFreeDragSample(
                    held.toDeterministicGeometry(hostWidthPx, hostHeightPx, scaleDestinationToWidth),
                    held.cornerProgress, held.rotationZ, 1f,
                )
            }
            if (wasSettling) {
                grabPose = lastRenderedPose
                grabX = activeGesture.touchX
                grabY = activeGesture.touchY
                grabProgress = activeGesture.progress
                resetVelocity()
                wasSettling = false
                clearSettleAnimations()
            }
            val anchorX = if (grabPose == null) activeGesture.initialTouchX else grabX
            val anchorY = if (grabPose == null) activeGesture.initialTouchY else grabY
            val pose = resolveFreeDragCardPose(
                dx = activeGesture.touchX - anchorX,
                dy = activeGesture.touchY - anchorY,
                initialTouchX = anchorX,
                initialTouchY = anchorY,
                progress = if (activeGesture.freeDrag) 0f else activeGesture.progress - grabProgress,
                hostWidthPx = hostWidthPx,
                hostHeightPx = hostHeightPx,
                isSystemPredictiveBack = !activeGesture.freeDrag,
                grab = grabPose,
            )
            updateVelocityEstimate(pose, activeGesture, frameNanos)
            engaged = true
            lastRenderedPose = pose
            return SharedContainerFreeDragSample(
                geometry = pose.toDeterministicGeometry(hostWidthPx, hostHeightPx, scaleDestinationToWidth),
                cornerProgress = pose.cornerProgress,
                rotationZ = pose.rotationZ,
                contentOpen = 1f,
            )
        }

        // 2. 松手结算期（仅承接本次自由拖拽之后的 Commit / Cancel）
        if (!engaged || lastRenderedPose == null) {
            return null
        }
        val phase = settle.phase
        if (phase != NavSettlePhase.Commit && phase != NavSettlePhase.Cancel) {
            reset()
            return null
        }
        wasSettling = true
        val targetCenterX = if (phase == NavSettlePhase.Commit) sourceRect.center.x else hostWidthPx * 0.5f
        val targetCenterY = if (phase == NavSettlePhase.Commit) sourceRect.center.y else hostHeightPx * 0.5f
        val targetW = if (phase == NavSettlePhase.Commit) sourceRect.width.coerceAtLeast(1f) else hostWidthPx
        val targetH = if (phase == NavSettlePhase.Commit) sourceRect.height.coerceAtLeast(1f) else hostHeightPx

        if (activeSettle !== settle) {
            releaseOpen = lastOpen
            val startPose = requireNotNull(lastRenderedPose)
            releasePose = startPose
            frozenGesture = gesture
            if (lastFrameNanos != Long.MIN_VALUE && frameNanos - lastFrameNanos > 150_000_000L) resetVelocity()
            // 自由手势有完整的抬指采样，零速度也有效，避免停住或转向后沿旧方向甩出。
            releaseVx = resolveReleaseVelocity(gesture?.velocityX ?: 0f, estimatedVx, gesture?.freeDrag == true)
            releaseVy = resolveReleaseVelocity(gesture?.velocityY ?: 0f, estimatedVy, gesture?.freeDrag == true)
            activeSettle = settle
        }

        val scaledNanos = if (durationScale > 0f) {
            (settle.elapsedNanos.coerceAtLeast(0L).toDouble() / durationScale.toDouble()).toLong()
        } else {
            Long.MAX_VALUE / 4
        }
        val open = openFraction.coerceIn(0f, 1f)
        // 以松手时剩余的行程为基准。短拖取消也从完整的浮卡姿态开始。
        val commit = phase == NavSettlePhase.Commit
        val targetCorner = if (commit) 0f else 1f
        val distance = abs(open - targetCorner)
        val startDistance = abs(releaseOpen - targetCorner)
        val tailWeight = if (startDistance > 0f) {
            freeDragSmoothstep(0f, minOf(0.08f, startDistance * 0.25f), distance)
        } else if (scaledNanos == 0L) 1f else 0f
        val start = requireNotNull(releasePose)
        val remaining = if (startDistance > 0f) (distance / startDistance).coerceIn(0f, 1f) else tailWeight
        lastOpen = open
        val curPose = if (durationScale > 0f) {
            val elapsedSeconds = (scaledNanos / 1_000_000_000f).coerceAtLeast(0f)
            val tailEnvelope = freeDragSmoothstep(0f, FREE_DRAG_TAIL_ENVELOPE_THRESHOLD, remaining)
            val posOmega = if (commit) FREE_DRAG_COMMIT_POS_OMEGA else FREE_DRAG_CANCEL_POS_OMEGA
            val sizeOmega = if (commit) FREE_DRAG_COMMIT_SIZE_OMEGA else FREE_DRAG_CANCEL_SIZE_OMEGA
            val errX = evaluateCriticallyDampedSpringError(
                initialOffset = start.centerX - targetCenterX,
                initialVelocity = releaseVx,
                angularFrequency = posOmega,
                elapsedSeconds = elapsedSeconds,
            ) * tailEnvelope
            val errY = evaluateCriticallyDampedSpringError(
                initialOffset = start.centerY - targetCenterY,
                initialVelocity = releaseVy,
                angularFrequency = posOmega,
                elapsedSeconds = elapsedSeconds,
            ) * tailEnvelope
            val sizeRatio = evaluateCriticallyDampedSpringError(
                initialOffset = 1f,
                initialVelocity = 0f,
                angularFrequency = sizeOmega,
                elapsedSeconds = elapsedSeconds,
            ).coerceIn(0f, 1f) * tailEnvelope
            SharedContainerFreeDragPose(
                centerX = targetCenterX + errX,
                centerY = targetCenterY + errY,
                width = targetW + (start.width - targetW) * sizeRatio,
                height = targetH + (start.height - targetH) * sizeRatio,
                cornerProgress = targetCorner + (start.cornerProgress - targetCorner) * sizeRatio,
                rotationZ = start.rotationZ * freeDragSmoothstep(0f, 1f, sizeRatio),
            )
        } else {
            SharedContainerFreeDragPose(
                centerX = targetCenterX + (start.centerX - targetCenterX) * remaining,
                centerY = targetCenterY + (start.centerY - targetCenterY) * remaining,
                width = targetW + (start.width - targetW) * remaining,
                height = targetH + (start.height - targetH) * remaining,
                cornerProgress = targetCorner + (start.cornerProgress - targetCorner) * remaining,
                rotationZ = start.rotationZ * freeDragSmoothstep(0f, 1f, remaining),
            )
        }
        lastRenderedPose = curPose
        return SharedContainerFreeDragSample(
            geometry = curPose.toDeterministicGeometry(hostWidthPx, hostHeightPx, scaleDestinationToWidth),
            cornerProgress = curPose.cornerProgress,
            rotationZ = curPose.rotationZ,
            contentOpen = if (commit) remaining else 1f,
        )
    }

    private fun resetVelocity() {
        estimatedVx = 0f
        estimatedVy = 0f
        lastFrameNanos = Long.MIN_VALUE
    }

    private fun updateVelocityEstimate(
        pose: SharedContainerFreeDragPose,
        gesture: NavGesture,
        frameNanos: Long,
    ) {
        val prev = lastRenderedPose
        if (prev != null && lastFrameNanos != Long.MIN_VALUE && frameNanos > lastFrameNanos) {
            val dtSec = (frameNanos - lastFrameNanos) / 1_000_000_000f
            if (dtSec in 0.001f..0.15f) {
                val instVx = (pose.centerX - prev.centerX) / dtSec
                val instVy = (pose.centerY - prev.centerY) / dtSec
                estimatedVx = (estimatedVx * 0.45f + instVx * 0.55f)
                    .coerceIn(-FREE_DRAG_MAX_VELOCITY_PX_PER_SEC, FREE_DRAG_MAX_VELOCITY_PX_PER_SEC)
                estimatedVy = (estimatedVy * 0.45f + instVy * 0.55f)
                    .coerceIn(-FREE_DRAG_MAX_VELOCITY_PX_PER_SEC, FREE_DRAG_MAX_VELOCITY_PX_PER_SEC)
            } else if (dtSec > 0.15f) resetVelocity()
        }
        if (gesture.velocityX.isFinite() && abs(gesture.velocityX) > 1f) {
            estimatedVx = gesture.velocityX.coerceIn(-FREE_DRAG_MAX_VELOCITY_PX_PER_SEC, FREE_DRAG_MAX_VELOCITY_PX_PER_SEC)
        }
        if (gesture.velocityY.isFinite() && abs(gesture.velocityY) > 1f) {
            estimatedVy = gesture.velocityY.coerceIn(-FREE_DRAG_MAX_VELOCITY_PX_PER_SEC, FREE_DRAG_MAX_VELOCITY_PX_PER_SEC)
        }
        lastFrameNanos = frameNanos
    }

    private fun resolveReleaseVelocity(gestureVel: Float, fallbackVel: Float, measured: Boolean): Float {
        val chosen = if (gestureVel.isFinite() && (measured || abs(gestureVel) > 1f)) gestureVel else fallbackVel
        return if (chosen.isFinite()) {
            chosen.coerceIn(-FREE_DRAG_MAX_VELOCITY_PX_PER_SEC, FREE_DRAG_MAX_VELOCITY_PX_PER_SEC)
        } else 0f
    }
}
