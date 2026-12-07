package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.progress.PbpRidgeSample
import kotlin.math.abs
import kotlin.math.roundToLong

@Immutable
internal data class VideoProgressScrubbingConfig(
    val fineScrubbingEnabled: Boolean = true,
    val snapAndOriginCancelEnabled: Boolean = true,
    val relativeDragEnabled: Boolean = false,
)

internal val LocalVideoProgressScrubbingConfig = compositionLocalOf {
    VideoProgressScrubbingConfig()
}

internal enum class ProgressScrubSnapKind {
    NONE,
    ORIGIN_CANCEL,
    CHAPTER,
    PEAK_HIGHLIGHT,
}

internal data class ProgressScrubSnapPoint(
    val positionMs: Long,
    val kind: ProgressScrubSnapKind,
    val label: String,
)

internal data class ProgressScrubResolution(
    val positionMs: Long,
    val fineScrubbingActive: Boolean,
    val snapKind: ProgressScrubSnapKind,
    val snapLabel: String? = null,
    val cancelledAtOrigin: Boolean = false,
)

internal data class JumpAheadCandidate(
    val targetPositionMs: Long,
    val label: String,
    val isChapter: Boolean,
)

internal const val FINE_SCRUB_ENTER_UPWARD_DP = 36f
internal const val FINE_SCRUB_EXIT_UPWARD_DP = 12f
internal const val FINE_SCRUB_SENSITIVITY_FACTOR = 0.25f

internal fun resolveFineScrubbingActive(
    currentlyActive: Boolean,
    enabled: Boolean,
    upwardDragPx: Float,
    enterThresholdPx: Float,
    exitThresholdPx: Float,
): Boolean {
    if (!enabled) return false
    return if (currentlyActive) {
        upwardDragPx > exitThresholdPx
    } else {
        upwardDragPx >= enterThresholdPx
    }
}

internal fun resolveFineScrubPositionMs(
    anchorPositionMs: Long,
    anchorTouchX: Float,
    currentTouchX: Float,
    containerWidthPx: Float,
    durationMs: Long,
): Long {
    if (durationMs <= 0L || containerWidthPx <= 0f) return anchorPositionMs.coerceAtLeast(0L)
    val deltaFraction = (currentTouchX - anchorTouchX) / containerWidthPx
    // 精准时间轴将全宽映射缩小为 25%（4 倍精度），长视频更精细、短视频也保留可控跨度。
    val effectiveWindowMs = (durationMs * FINE_SCRUB_SENSITIVITY_FACTOR).coerceAtLeast(
        minOf(durationMs.toFloat(), 60_000f)
    )
    val targetMs = anchorPositionMs + (deltaFraction * effectiveWindowMs).roundToLong()
    return targetMs.coerceIn(0L, durationMs)
}

internal data class RelativeScrubStep(
    val positionMs: Long,
    val nextAnchorPositionMs: Long,
    val nextAnchorTouchX: Float,
)

internal fun resolveProgressDragStartPositionMs(
    relativeDragEnabled: Boolean,
    originPositionMs: Long,
    touchX: Float,
    containerWidthPx: Float,
    durationMs: Long,
): Long {
    if (durationMs <= 0L) return 0L
    return if (relativeDragEnabled) {
        originPositionMs.coerceIn(0L, durationMs)
    } else {
        resolveSeekPositionFromTouch(
            touchX = touchX,
            containerWidthPx = containerWidthPx,
            durationMs = durationMs,
        )
    }
}

internal fun resolveRelativeScrubStep(
    anchorPositionMs: Long,
    anchorTouchX: Float,
    currentTouchX: Float,
    containerWidthPx: Float,
    durationMs: Long,
): RelativeScrubStep {
    if (durationMs <= 0L) {
        return RelativeScrubStep(0L, 0L, currentTouchX)
    }
    val safeAnchorMs = anchorPositionMs.coerceIn(0L, durationMs)
    if (containerWidthPx <= 0f) {
        return RelativeScrubStep(safeAnchorMs, safeAnchorMs, currentTouchX)
    }
    val deltaFraction = (currentTouchX - anchorTouchX) / containerWidthPx
    val unclampedMs = safeAnchorMs + (deltaFraction * durationMs.toDouble()).roundToLong()
    val clampedMs = unclampedMs.coerceIn(0L, durationMs)
    return if (unclampedMs <= 0L || unclampedMs >= durationMs) {
        // Re-anchor at bounds so reversing direction responds immediately without overshoot deadzone.
        RelativeScrubStep(
            positionMs = clampedMs,
            nextAnchorPositionMs = clampedMs,
            nextAnchorTouchX = currentTouchX,
        )
    } else {
        RelativeScrubStep(
            positionMs = clampedMs,
            nextAnchorPositionMs = safeAnchorMs,
            nextAnchorTouchX = anchorTouchX,
        )
    }
}

internal data class ProgressScrubStartResult(
    val targetPositionMs: Long,
)

internal data class ProgressScrubUpdateResult(
    val targetPositionMs: Long,
    val fineScrubbingActive: Boolean,
    val enteredFineScrubbing: Boolean,
    val snapLabel: String?,
    val enteredNewSnap: Boolean,
    val cancelledAtOrigin: Boolean,
)

internal class ProgressScrubSession {
    private var dragStartPositionMs: Long = 0L
    private var originPositionMs: Long = 0L
    private var latestDragPositionMs: Long = 0L
    private var dragStartY: Float = 0f
    private var fineActive: Boolean = false
    private var fineAnchorPosMs: Long = 0L
    private var fineAnchorTouchX: Float = 0f
    private var relativeDragActive: Boolean = false
    private var relativeAnchorPosMs: Long = 0L
    private var relativeAnchorTouchX: Float = 0f
    private var hasLeftOrigin: Boolean = false
    private var cancelledAtOrigin: Boolean = false
    private var lastSnapKind: ProgressScrubSnapKind = ProgressScrubSnapKind.NONE
    private var lastSnapPositionMs: Long = -1L

    fun start(
        originPositionMs: Long,
        touchX: Float,
        touchY: Float,
        containerWidthPx: Float,
        durationMs: Long,
        relativeDragEnabled: Boolean,
    ): ProgressScrubStartResult {
        val safeOriginMs = originPositionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
        val targetPositionMs = resolveProgressDragStartPositionMs(
            relativeDragEnabled = relativeDragEnabled,
            originPositionMs = safeOriginMs,
            touchX = touchX,
            containerWidthPx = containerWidthPx,
            durationMs = durationMs,
        )
        this.originPositionMs = safeOriginMs
        dragStartPositionMs = targetPositionMs
        latestDragPositionMs = targetPositionMs
        dragStartY = touchY
        fineActive = false
        fineAnchorPosMs = targetPositionMs
        fineAnchorTouchX = touchX
        relativeDragActive = relativeDragEnabled
        relativeAnchorPosMs = targetPositionMs
        relativeAnchorTouchX = touchX
        hasLeftOrigin = hasLeftOriginThreshold(targetPositionMs, safeOriginMs, durationMs)
        cancelledAtOrigin = false
        lastSnapKind = ProgressScrubSnapKind.NONE
        lastSnapPositionMs = -1L
        return ProgressScrubStartResult(targetPositionMs = targetPositionMs)
    }

    fun update(
        touchX: Float,
        touchY: Float,
        containerWidthPx: Float,
        durationMs: Long,
        config: VideoProgressScrubbingConfig,
        allowFineScrubbing: Boolean,
        enterFinePx: Float,
        exitFinePx: Float,
        snapPoints: List<ProgressScrubSnapPoint>,
    ): ProgressScrubUpdateResult {
        val upwardDragPx = dragStartY - touchY
        val nextFineActive = resolveFineScrubbingActive(
            currentlyActive = fineActive,
            enabled = config.fineScrubbingEnabled && allowFineScrubbing,
            upwardDragPx = upwardDragPx,
            enterThresholdPx = enterFinePx,
            exitThresholdPx = exitFinePx,
        )
        val enteredFine = nextFineActive && !fineActive
        if (nextFineActive != fineActive) {
            fineActive = nextFineActive
            if (nextFineActive) {
                fineAnchorPosMs = latestDragPositionMs
                fineAnchorTouchX = touchX
            } else {
                relativeAnchorPosMs = latestDragPositionMs
                relativeAnchorTouchX = touchX
            }
        }
        val rawTargetPositionMs = if (fineActive) {
            resolveFineScrubPositionMs(
                anchorPositionMs = fineAnchorPosMs,
                anchorTouchX = fineAnchorTouchX,
                currentTouchX = touchX,
                containerWidthPx = containerWidthPx,
                durationMs = durationMs,
            )
        } else if (relativeDragActive) {
            val step = resolveRelativeScrubStep(
                anchorPositionMs = relativeAnchorPosMs,
                anchorTouchX = relativeAnchorTouchX,
                currentTouchX = touchX,
                containerWidthPx = containerWidthPx,
                durationMs = durationMs,
            )
            relativeAnchorPosMs = step.nextAnchorPositionMs
            relativeAnchorTouchX = step.nextAnchorTouchX
            step.positionMs
        } else {
            resolveSeekPositionFromTouch(
                touchX = touchX,
                containerWidthPx = containerWidthPx,
                durationMs = durationMs,
            )
        }
        if (!hasLeftOrigin && hasLeftOriginThreshold(rawTargetPositionMs, originPositionMs, durationMs)) {
            hasLeftOrigin = true
        }
        val resolution = resolveProgressScrubTarget(
            rawTargetPositionMs = rawTargetPositionMs,
            originPositionMs = originPositionMs,
            durationMs = durationMs,
            hasLeftOrigin = hasLeftOrigin,
            fineScrubbingActive = fineActive,
            snapAndOriginCancelEnabled = config.snapAndOriginCancelEnabled,
            snapPoints = snapPoints,
        )
        val targetPositionMs = resolution.positionMs
        cancelledAtOrigin = resolution.cancelledAtOrigin
        val enteredNewSnap = resolution.snapKind != ProgressScrubSnapKind.NONE &&
            (resolution.snapKind != lastSnapKind || resolution.positionMs != lastSnapPositionMs)
        lastSnapKind = resolution.snapKind
        lastSnapPositionMs = resolution.positionMs
        latestDragPositionMs = targetPositionMs
        return ProgressScrubUpdateResult(
            targetPositionMs = targetPositionMs,
            fineScrubbingActive = fineActive,
            enteredFineScrubbing = enteredFine,
            snapLabel = resolution.snapLabel,
            enteredNewSnap = enteredNewSnap,
            cancelledAtOrigin = cancelledAtOrigin,
        )
    }

    /** Returns null when cancelled at origin; otherwise the target seek position in ms. */
    fun resolveCommitPositionMs(): Long? {
        if (cancelledAtOrigin) return null
        return resolveSeekDragCommitPositionMs(
            dragStartPositionMs = dragStartPositionMs,
            latestDragPositionMs = latestDragPositionMs,
        )
    }
}

internal fun resolveProgressSeekPreviewStatusLabel(
    isPointerHovering: Boolean,
    activeSnapLabel: String?,
    isFineScrubbingActive: Boolean,
    fineScrubbingAllowed: Boolean,
    relativeDragEnabled: Boolean,
    context: android.content.Context? = null,
): String? {
    if (isPointerHovering) {
        return context?.getString(com.android.purebilibili.R.string.w9v_scrub_pointer_hover)
            ?: "手写笔/指针悬停预览 · 点击跳转"
    }
    if (!activeSnapLabel.isNullOrBlank()) return activeSnapLabel
    if (isFineScrubbingActive) return null
    return when {
        relativeDragEnabled && fineScrubbingAllowed ->
            context?.getString(com.android.purebilibili.R.string.w9v_scrub_rel_fine) ?: "相对拖动 · 上滑精准"
        relativeDragEnabled ->
            context?.getString(com.android.purebilibili.R.string.w9v_scrub_rel_only) ?: "相对位移拖动"
        fineScrubbingAllowed ->
            context?.getString(com.android.purebilibili.R.string.w9v_scrub_fine_only) ?: "上滑进入精准时间轴"
        else -> null
    }
}

internal fun extractProgressSnapPoints(
    durationMs: Long,
    viewPoints: List<ViewPoint>,
    pbpRidgeSamples: List<PbpRidgeSample>,
    context: android.content.Context? = null,
): List<ProgressScrubSnapPoint> {
    if (durationMs <= 0L) return emptyList()
    val result = mutableListOf<ProgressScrubSnapPoint>()

    viewPoints.forEach { vp ->
        val startMs = vp.from.toLong() * 1000L
        if (startMs in 1L until durationMs) {
            val title = vp.content.trim().ifEmpty {
                context?.getString(com.android.purebilibili.R.string.w9v_chapter_default) ?: "章节"
            }
            result += ProgressScrubSnapPoint(
                positionMs = startMs,
                kind = ProgressScrubSnapKind.CHAPTER,
                label = title,
            )
        }
    }

    if (pbpRidgeSamples.size >= 3) {
        var lastPeakFraction = -1f
        for (i in 1 until pbpRidgeSamples.lastIndex) {
            val sample = pbpRidgeSamples[i]
            if (sample.intensity < 0.72f) continue
            if (sample.intensity < pbpRidgeSamples[i - 1].intensity) continue
            if (sample.intensity < pbpRidgeSamples[i + 1].intensity) continue
            if (lastPeakFraction >= 0f && sample.fraction - lastPeakFraction < 0.05f) continue
            val peakMs = (sample.fraction.coerceIn(0f, 1f) * durationMs).roundToLong()
            if (peakMs in 1L until durationMs) {
                // 若与章节起点过于接近，保留章节语义避免重复吸附
                val nearChapter = result.any { abs(it.positionMs - peakMs) < (durationMs * 0.015f).roundToLong() }
                if (!nearChapter) {
                    result += ProgressScrubSnapPoint(
                        positionMs = peakMs,
                        kind = ProgressScrubSnapKind.PEAK_HIGHLIGHT,
                        label = context?.getString(com.android.purebilibili.R.string.w9v_scrub_high_energy) ?: "高能时刻",
                    )
                    lastPeakFraction = sample.fraction
                }
            }
        }
    }

    return result.sortedBy { it.positionMs }
}

internal fun resolveProgressScrubTarget(
    rawTargetPositionMs: Long,
    originPositionMs: Long,
    durationMs: Long,
    hasLeftOrigin: Boolean,
    fineScrubbingActive: Boolean,
    snapAndOriginCancelEnabled: Boolean,
    snapPoints: List<ProgressScrubSnapPoint>,
    context: android.content.Context? = null,
): ProgressScrubResolution {
    val clamped = rawTargetPositionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
    if (!snapAndOriginCancelEnabled || durationMs <= 0L) {
        return ProgressScrubResolution(
            positionMs = clamped,
            fineScrubbingActive = fineScrubbingActive,
            snapKind = ProgressScrubSnapKind.NONE,
        )
    }

    val originCancelThresholdMs = (durationMs * 0.018f).roundToLong().coerceIn(1_500L, 5_000L)
    if (hasLeftOrigin && abs(clamped - originPositionMs) <= originCancelThresholdMs) {
        return ProgressScrubResolution(
            positionMs = originPositionMs.coerceIn(0L, durationMs),
            fineScrubbingActive = fineScrubbingActive,
            snapKind = ProgressScrubSnapKind.ORIGIN_CANCEL,
            snapLabel = context?.getString(com.android.purebilibili.R.string.w9v_scrub_release_cancel) ?: "松手取消跳转",
            cancelledAtOrigin = true,
        )
    }

    // 精准时间轴模式主打逐秒微调，不强行磁吸；普通模式对章节和高能峰值做轻磁吸。
    if (!fineScrubbingActive && snapPoints.isNotEmpty()) {
        val snapToleranceMs = (durationMs * 0.012f).roundToLong().coerceIn(1_000L, 4_000L)
        val nearest = snapPoints.minByOrNull { abs(it.positionMs - clamped) }
        if (nearest != null && abs(nearest.positionMs - clamped) <= snapToleranceMs) {
            return ProgressScrubResolution(
                positionMs = nearest.positionMs,
                fineScrubbingActive = false,
                snapKind = nearest.kind,
                snapLabel = nearest.label,
            )
        }
    }

    return ProgressScrubResolution(
        positionMs = clamped,
        fineScrubbingActive = fineScrubbingActive,
        snapKind = ProgressScrubSnapKind.NONE,
    )
}

internal fun hasLeftOriginThreshold(
    currentPositionMs: Long,
    originPositionMs: Long,
    durationMs: Long,
): Boolean {
    if (durationMs <= 0L) return false
    val leaveThresholdMs = (durationMs * 0.03f).roundToLong().coerceIn(2_500L, 8_000L)
    return abs(currentPositionMs - originPositionMs) >= leaveThresholdMs
}

internal fun resolveFilmstripFramePositionsMs(
    centerPositionMs: Long,
    durationMs: Long,
    frameCount: Int = 5,
): List<Long> {
    if (durationMs <= 0L || frameCount <= 0) return emptyList()
    val stepMs = (durationMs / 40L).coerceIn(2_000L, 15_000L)
    val half = frameCount / 2
    return (-half..half).take(frameCount).map { index ->
        (centerPositionMs + index * stepMs).coerceIn(0L, durationMs)
    }
}

/**
 * 双击快进后的高能空降建议（Jump Ahead）：
 * 优先查找前方 8s~120s 内的弹幕热度峰值，其次查找前方下一章节起点。
 */
internal fun resolveDoubleTapJumpAheadCandidate(
    currentPositionMs: Long,
    durationMs: Long,
    viewPoints: List<ViewPoint>,
    pbpRidgeSamples: List<PbpRidgeSample>,
    context: android.content.Context? = null,
): JumpAheadCandidate? {
    if (durationMs <= 15_000L) return null
    val minAheadMs = currentPositionMs + 8_000L
    val maxAheadMs = (currentPositionMs + 120_000L).coerceAtMost(durationMs - 2_000L)
    if (minAheadMs >= maxAheadMs) return null

    val snapPoints = extractProgressSnapPoints(durationMs, viewPoints, pbpRidgeSamples, context)
    val aheadPeak = snapPoints.firstOrNull {
        it.kind == ProgressScrubSnapKind.PEAK_HIGHLIGHT && it.positionMs in minAheadMs..maxAheadMs
    }
    if (aheadPeak != null) {
        return JumpAheadCandidate(
            targetPositionMs = aheadPeak.positionMs,
            label = context?.getString(com.android.purebilibili.R.string.w9v_scrub_jump_high_energy) ?: "跳到高能处",
            isChapter = false,
        )
    }

    val aheadChapter = snapPoints.firstOrNull {
        it.kind == ProgressScrubSnapKind.CHAPTER && it.positionMs in minAheadMs..maxAheadMs
    }
    if (aheadChapter != null) {
        val chapterTitle = aheadChapter.label.take(10)
        return JumpAheadCandidate(
            targetPositionMs = aheadChapter.positionMs,
            label = context?.getString(com.android.purebilibili.R.string.w9v_scrub_jump_chapter_fmt, chapterTitle)
                ?: "跳到「$chapterTitle」",
            isChapter = true,
        )
    }

    return null
}
