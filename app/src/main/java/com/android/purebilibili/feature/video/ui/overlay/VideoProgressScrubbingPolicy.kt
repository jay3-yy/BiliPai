package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import com.android.purebilibili.data.model.response.VideoshotData
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.progress.PbpRidgeSample
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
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
    private var lastTouchX: Float = 0f
    private var fineActive: Boolean = false
    private var disabledFineAttempt = false
    private var fineAnchorPosMs: Long = 0L
    private var fineAnchorTouchX: Float = 0f
    private var relativeDragActive: Boolean = false
    private var reanchoredAfterFineExit: Boolean = false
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
        lastTouchX = touchX
        fineActive = false
        disabledFineAttempt = false
        fineAnchorPosMs = targetPositionMs
        fineAnchorTouchX = touchX
        relativeDragActive = relativeDragEnabled
        reanchoredAfterFineExit = false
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
        context: android.content.Context? = null,
    ): ProgressScrubUpdateResult {
        val upwardDragPx = dragStartY - touchY
        // 关闭时只观察上滑意图，不切换精度、不改变拖动锚点。下滑退回后不再询问。
        disabledFineAttempt = resolveFineScrubbingActive(
            currentlyActive = disabledFineAttempt,
            enabled = !config.fineScrubbingEnabled && allowFineScrubbing,
            upwardDragPx = upwardDragPx,
            enterThresholdPx = enterFinePx,
            exitThresholdPx = exitFinePx,
        )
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
                fineAnchorTouchX = lastTouchX
            } else {
                // 绝对拖动模式退出精准时间轴后本手势内改为相对锚点续滑，避免位置突然跳变到手指绝对 X 坐标。
                reanchoredAfterFineExit = true
                relativeAnchorPosMs = latestDragPositionMs
                relativeAnchorTouchX = lastTouchX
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
        } else if (relativeDragActive || reanchoredAfterFineExit) {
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
            context = context,
        )
        val targetPositionMs = resolution.positionMs
        cancelledAtOrigin = resolution.cancelledAtOrigin
        val enteredNewSnap = resolution.snapKind != ProgressScrubSnapKind.NONE &&
            (resolution.snapKind != lastSnapKind || resolution.positionMs != lastSnapPositionMs)
        lastSnapKind = resolution.snapKind
        lastSnapPositionMs = resolution.positionMs
        latestDragPositionMs = targetPositionMs
        lastTouchX = touchX
        return ProgressScrubUpdateResult(
            targetPositionMs = targetPositionMs,
            fineScrubbingActive = fineActive,
            enteredFineScrubbing = enteredFine,
            snapLabel = resolution.snapLabel,
            enteredNewSnap = enteredNewSnap,
            cancelledAtOrigin = cancelledAtOrigin,
        )
    }

    fun shouldOfferFineScrubbingOnRelease(): Boolean = disabledFineAttempt && !cancelledAtOrigin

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
    showFineScrubbingGuide: Boolean = true,
): String? {
    if (isPointerHovering) {
        return context?.getString(com.android.purebilibili.R.string.w9v_scrub_pointer_hover)
            ?: "手写笔/指针悬停预览 · 点击跳转"
    }
    if (!activeSnapLabel.isNullOrBlank()) return activeSnapLabel
    if (isFineScrubbingActive || (fineScrubbingAllowed && !showFineScrubbingGuide)) return null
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

@Immutable
internal data class FilmstripTileLayout(
    val tileIndex: Int,
    val samplePositionMs: Long,
    val leftPx: Float,
    val widthPx: Float,
)

@Immutable
internal data class FilmstripDimensions(
    val stripHeightDp: Int,
    val tileWidthDp: Int,
)

/**
 * 解析精准时间轴每格缩略图代表的时间跨度（毫秒）。
 * 有雪碧图时优先贴合真实帧采样间隔，确保连续滚动时相邻帧自然衔接、避免大片重复帧。
 */
internal fun resolveFilmstripStepMs(
    durationMs: Long,
    videoshotData: VideoshotData? = null,
): Long {
    if (durationMs <= 0L) return 2_000L
    if (videoshotData != null && videoshotData.isValid) {
        val timelineMs = videoshotData.resolveTimelineMs(durationMs)
        if (timelineMs != null && timelineMs.size >= 2) {
            val totalSpan = (timelineMs.last() - timelineMs.first()).coerceAtLeast(0L)
            if (totalSpan > 0L) {
                val avgStep = totalSpan / (timelineMs.size - 1).toLong()
                if (avgStep > 0L) {
                    return avgStep.coerceIn(1_000L, 15_000L)
                }
            }
        }
        val totalFrames = videoshotData.image.size * videoshotData.img_x_len * videoshotData.img_y_len
        if (totalFrames > 0) {
            return (durationMs / totalFrames.toLong()).coerceIn(1_000L, 15_000L)
        }
    }
    return (durationMs / 40L).coerceIn(2_000L, 15_000L)
}

/**
 * 按容器宽度、雪碧图比例与视频实际宽高比计算胶片带高度和单帧宽度。
 * 横屏视频对标约 9~11 帧（窄屏 5~6 帧）；竖屏视频（aspect < 1）采用竖向帧格并配合去黑边裁切，
 * 避免 16:9 雪碧图左右黑边占据胶片带，同时略增高度保证竖图预览清晰。
 */
internal fun resolveFilmstripDimensions(
    containerWidthDp: Float,
    videoshotData: VideoshotData? = null,
    videoAspectRatio: Float? = null,
): FilmstripDimensions {
    val safeWidth = containerWidthDp.takeIf { it.isFinite() && it > 0f } ?: 360f
    val portraitAspect = videoAspectRatio?.takeIf { it.isFinite() && it >= 0.1f && it < 1f }
    if (portraitAspect != null) {
        val stripHeightDp = when {
            safeWidth >= 900f -> 76
            safeWidth >= 600f -> 68
            safeWidth >= 340f -> 58
            else -> 50
        }
        val tileAspect = portraitAspect.coerceIn(9f / 16f, 0.85f)
        val tileWidthDp = (stripHeightDp * tileAspect).toInt().coerceIn(30, 56)
        return FilmstripDimensions(
            stripHeightDp = stripHeightDp,
            tileWidthDp = tileWidthDp,
        )
    }
    val stripHeightDp = when {
        safeWidth >= 900f -> 60
        safeWidth >= 600f -> 54
        safeWidth >= 340f -> 46
        else -> 40
    }
    val sourceAspect = if (videoshotData != null && videoshotData.isValid) {
        videoshotData.img_x_size.toFloat() / videoshotData.img_y_size.toFloat()
    } else {
        16f / 9f
    }
    val tileAspect = sourceAspect.coerceIn(1.25f, 1.48f)
    val tileWidthDp = (stripHeightDp * tileAspect).toInt().coerceIn(50, 90)
    return FilmstripDimensions(
        stripHeightDp = stripHeightDp,
        tileWidthDp = tileWidthDp,
    )
}

/**
 * 计算以 [centerPositionMs] 为中心针位置的连续滚动胶片带可见帧布局。
 * 随时间连续平移，首尾自然停靠在 0 与 [durationMs] 边界。
 */
internal fun resolveVisibleFilmstripTiles(
    centerPositionMs: Long,
    durationMs: Long,
    stripWidthPx: Float,
    tileWidthPx: Float,
    stepMs: Long,
): List<FilmstripTileLayout> {
    if (durationMs <= 0L || stripWidthPx <= 0f || tileWidthPx <= 0f || stepMs <= 0L) {
        return emptyList()
    }
    val clampedCenterMs = centerPositionMs.coerceIn(0L, durationMs)
    val exactTile = clampedCenterMs.toDouble() / stepMs.toDouble()
    val centerX = stripWidthPx / 2f
    val totalTileCount = ceil(durationMs.toDouble() / stepMs.toDouble()).toInt().coerceAtLeast(1)
    val maxTileIndex = totalTileCount - 1
    val halfVisibleTiles = (centerX / tileWidthPx).toDouble()
    val firstIndex = floor(exactTile - halfVisibleTiles - 1.0).toInt().coerceAtLeast(0)
    val lastIndex = ceil(exactTile + halfVisibleTiles + 1.0).toInt().coerceAtMost(maxTileIndex)
    if (firstIndex > lastIndex) return emptyList()

    val result = ArrayList<FilmstripTileLayout>(lastIndex - firstIndex + 1)
    for (index in firstIndex..lastIndex) {
        val tileStartMs = index.toLong() * stepMs
        val tileEndMs = minOf(durationMs, (index.toLong() + 1L) * stepMs)
        val tileDurationFraction = ((tileEndMs - tileStartMs).toFloat() / stepMs.toFloat()).coerceIn(0.05f, 1f)
        val actualWidthPx = tileWidthPx * tileDurationFraction
        val leftPx = centerX + ((index.toDouble() - exactTile) * tileWidthPx).toFloat()
        if (leftPx + actualWidthPx <= 0f || leftPx >= stripWidthPx) continue
        val samplePositionMs = ((tileStartMs + tileEndMs) / 2L).coerceIn(0L, durationMs)
        result += FilmstripTileLayout(
            tileIndex = index,
            samplePositionMs = samplePositionMs,
            leftPx = leftPx,
            widthPx = actualWidthPx,
        )
    }
    return result
}

/**
 * 解析目标时间点所属章节标题，供精准时间轴上方轻量展示。
 */
internal fun resolveActiveChapterLabelAtPosition(
    viewPoints: List<ViewPoint>,
    positionMs: Long,
): String? {
    if (viewPoints.isEmpty()) return null
    val safePos = positionMs.coerceAtLeast(0L)
    var fallback: ViewPoint? = null
    for (vp in viewPoints) {
        val fromMs = vp.from.toLong() * 1000L
        val toMs = vp.to.toLong() * 1000L
        if (toMs > fromMs && safePos in fromMs..toMs) {
            return vp.content.trim().ifEmpty { null }
        }
        if (fromMs <= safePos) {
            fallback = vp
        }
    }
    return fallback?.content?.trim()?.ifEmpty { null }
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
