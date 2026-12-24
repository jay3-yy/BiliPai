package com.android.purebilibili.feature.dynamic.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import coil3.ImageLoader
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import coil3.compose.asPainter
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.motion.resolveElasticPullStep
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal const val ZOOMABLE_IMAGE_TAG = "zoomable_image"

/** 双指缩放越界渐近橡皮筋解算：低于 1x 与高于 maxScale 均平滑增阻、永不硬撞死墙。 */
internal fun resolveZoomableRubberBandScale(
    oldScale: Float,
    rawScale: Float,
    maxScale: Float,
    allowRubberBand: Boolean,
): Float {
    val safeMax = maxScale.coerceAtLeast(1f)
    if (!allowRubberBand) return rawScale.coerceIn(1f, safeMax)
    return when {
        rawScale < 1f -> {
            val maxUnderStretch = 0.18f
            val currentStretch = (1f - oldScale).coerceAtLeast(0f)
            val rawDelta = if (oldScale < 1f) oldScale - rawScale else 1f - rawScale
            1f - resolveElasticPullStep(currentStretch, rawDelta, maxUnderStretch).offsetPx
        }
        rawScale > safeMax -> {
            val maxOverStretch = safeMax * 0.18f
            val currentStretch = (oldScale - safeMax).coerceAtLeast(0f)
            val rawDelta = if (oldScale > safeMax) rawScale - oldScale else rawScale - safeMax
            safeMax + resolveElasticPullStep(currentStretch, rawDelta, maxOverStretch).offsetPx
        }
        else -> rawScale
    }
}

/** 放大看图拖到边缘时的渐近橡皮筋越界位移，反推回边界时无缝交还剩余行程。 */
internal fun resolveZoomableRubberBandPan(
    current: Float,
    delta: Float,
    limit: Float,
    maxOverPanPx: Float,
): Float {
    val safeLimit = limit.coerceAtLeast(0f)
    if (maxOverPanPx <= 0f) return (current + delta).coerceIn(-safeLimit, safeLimit)
    return when {
        current > safeLimit -> {
            val step = resolveElasticPullStep(current - safeLimit, delta, maxOverPanPx)
            if (step.offsetPx > 0f) safeLimit + step.offsetPx
            else {
                val remainder = delta - step.consumedDragPx
                resolveZoomableRubberBandPan(safeLimit, remainder, safeLimit, maxOverPanPx)
            }
        }
        current < -safeLimit -> {
            val step = resolveElasticPullStep(-safeLimit - current, -delta, maxOverPanPx)
            if (step.offsetPx > 0f) -safeLimit - step.offsetPx
            else {
                val remainder = delta + step.consumedDragPx
                resolveZoomableRubberBandPan(-safeLimit, remainder, safeLimit, maxOverPanPx)
            }
        }
        current + delta > safeLimit -> {
            val overflow = current + delta - safeLimit
            safeLimit + resolveElasticPullStep(0f, overflow, maxOverPanPx).offsetPx
        }
        current + delta < -safeLimit -> {
            val overflow = -(current + delta + safeLimit)
            -safeLimit - resolveElasticPullStep(0f, overflow, maxOverPanPx).offsetPx
        }
        else -> current + delta
    }
}

/** 单手双击按住上下拖的无级缩放倍率：向下拖放大、向上拖缩小，带边缘渐近橡皮筋。 */
internal fun resolveZoomableDoubleTapDragScale(
    baseScale: Float,
    totalDragYPx: Float,
    density: Float,
    maxScale: Float,
): Float {
    val safeBase = baseScale.coerceAtLeast(1f)
    val safeDensity = density.coerceAtLeast(0.5f)
    val safeDrag = if (totalDragYPx.isFinite()) totalDragYPx else 0f
    val exponent = (safeDrag / (180f * safeDensity)).coerceIn(-2.5f, 2.5f)
    val rawScale = safeBase * exp(exponent)
    return resolveZoomableRubberBandScale(
        oldScale = safeBase,
        rawScale = rawScale,
        maxScale = maxScale,
        allowRubberBand = true,
    )
}

/**
 * 放大状态下拖到左右边缘后继续向外推超过阈值，交接给外层 Pager 翻页：
 * - 返回 `+1`：已在右边缘且向左继续推，切换下一页；
 * - 返回 `-1`：已在左边缘且向右继续推，切换上一页；
 * - 返回 `0`：保持图片内部平移/橡皮筋。
 */
internal fun resolveZoomableEdgePagerHandoffDirection(
    offsetX: Float,
    panLimitX: Float,
    deltaX: Float,
    deltaY: Float,
    handoffOverPanPx: Float,
    hasPreviousPage: Boolean,
    hasNextPage: Boolean,
): Int {
    if (!offsetX.isFinite() || !panLimitX.isFinite() || !deltaX.isFinite() || !deltaY.isFinite() ||
        !handoffOverPanPx.isFinite() || handoffOverPanPx <= 0f
    ) return 0
    if (abs(deltaX) <= abs(deltaY) * 1.25f) return 0
    val safeLimit = panLimitX.coerceAtLeast(0f)
    return when {
        hasNextPage && deltaX < 0f && offsetX <= -(safeLimit + handoffOverPanPx) -> 1
        hasPreviousPage && deltaX > 0f && offsetX >= safeLimit + handoffOverPanPx -> -1
        else -> 0
    }
}

/**
 * 可缩放的图片组件
 * - 支持双指缩放
 * - 支持双击放大 / 单手双击按住上下拖无级缩放
 * - 支持放大边缘推过阈值平滑交接外层 Pager 翻页
 * - 支持长图滑动
 * - 自动处理边界限制
 */
@Composable
fun ZoomableImage(
    model: Any?,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    onZoomChange: (Float) -> Unit = {},
    // Reports image bounds in this viewport, before any parent layer transforms.
    onDisplayRectChange: (Rect?) -> Unit = {},
    onVerticalDismissDragStart: () -> Unit = {},
    onVerticalDismissDrag: (Offset) -> Unit = {},
    onVerticalDismissDragEnd: (Float) -> Unit = {},
    onVerticalDismissDragEnd2D: ((Offset) -> Unit)? = null,
    onVerticalDismissDragCancel: () -> Unit = {},
    hasPreviousPage: Boolean = false,
    hasNextPage: Boolean = false,
    onEdgePageTurn: ((Int) -> Unit)? = null,
    onExtremeAspectRatioDetected: () -> Unit = {},
    onLongPress: () -> Unit = {},
    onClick: () -> Unit = {},
    resetZoomTrigger: Int = 0,
    rotationDegrees: Float = 0f,
    gesturesEnabled: Boolean = true,
    displayRectTrackingEnabled: Boolean = true,
    originalImageUrl: String? = null,
    originalQuality: Boolean = false,
    publicContent: Boolean = false,
    initialImage: coil3.Image? = null,
    onImageDrawn: () -> Unit = {},
    onImageError: () -> Unit = {},
) {
    // Gesture coroutines outlive recomposition; always use the current host callbacks.
    val latestOnZoomChange by rememberUpdatedState(onZoomChange)
    val latestOnDisplayRectChange by rememberUpdatedState(onDisplayRectChange)
    val latestOnDragStart by rememberUpdatedState(onVerticalDismissDragStart)
    val latestOnDrag by rememberUpdatedState(onVerticalDismissDrag)
    val latestOnDragEnd by rememberUpdatedState(onVerticalDismissDragEnd)
    val latestOnDragEnd2D by rememberUpdatedState(onVerticalDismissDragEnd2D)
    val latestOnDragCancel by rememberUpdatedState(onVerticalDismissDragCancel)
    val latestHasPreviousPage by rememberUpdatedState(hasPreviousPage)
    val latestHasNextPage by rememberUpdatedState(hasNextPage)
    val latestOnEdgePageTurn by rememberUpdatedState(onEdgePageTurn)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestOnClick by rememberUpdatedState(onClick)
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    val reduceRotationMotion = LocalSystemReduceMotion.current
    val animatedRotationState = animateFloatAsState(
        targetValue = rotationDegrees,
        animationSpec = if (reduceRotationMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "zoomableImageRotation",
    )
    
    // 图片原始尺寸
    var imageSize by remember { mutableStateOf(initialImage?.let { IntSize(it.width, it.height) } ?: IntSize.Zero) }
    val imageContext = LocalContext.current
    val initialPainter = remember(initialImage, imageContext) { initialImage?.asPainter(imageContext) }
    val latestOnImageDrawn by rememberUpdatedState(onImageDrawn)
    var drawableReady by remember { mutableStateOf(false) }
    // 容器尺寸
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    // The preview surface moves/scales while dragging. Keep dismiss deltas in the root frame,
    // rather than feeding its own animated local coordinates back into the next pointer event.
    val inputCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    LaunchedEffect(containerSize, imageSize, scale, offsetX, offsetY, displayRectTrackingEnabled) {
        if (displayRectTrackingEnabled) {
            latestOnDisplayRectChange(
                resolveZoomableImageLocalDisplayRect(imageSize, containerSize, scale, offsetX, offsetY)
            )
        }
    }
    
    val motionScope = rememberCoroutineScope()
    var motionJob by remember { mutableStateOf<Job?>(null) }
    val reduceMotion by rememberUpdatedState(LocalSystemReduceMotion.current)
    val density by rememberUpdatedState(LocalDensity.current.density)

    fun stopMotion() {
        motionJob?.cancel()
        motionJob = null
    }

    fun animateTransform(targetScale: Float, targetOffset: Offset, durationMillis: Int) {
        stopMotion()
        val startScale = scale
        val startOffset = Offset(offsetX, offsetY)
        motionJob = motionScope.launch {
            // A single progress drives geometry so zoom and pan cannot finish separately.
            Animatable(0f).animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (reduceMotion) 0 else durationMillis,
                    easing = com.android.purebilibili.core.ui.motion.AppMotionEasing.StandardEaseOut,
                ),
            ) {
                scale = startScale + (targetScale - startScale) * value
                val bounds = resolveZoomableImagePanBounds(imageSize, containerSize, scale)
                val offset = clampZoomableImageOffset(
                    startOffset + (targetOffset - startOffset) * value,
                    bounds,
                )
                offsetX = offset.x
                offsetY = offset.y
                latestOnZoomChange(scale)
            }
        }
    }

    fun animateTransformSpring(targetScale: Float, targetOffset: Offset) {
        stopMotion()
        if (reduceMotion) {
            scale = targetScale
            offsetX = targetOffset.x
            offsetY = targetOffset.y
            latestOnZoomChange(scale)
            return
        }
        val startScale = scale
        val startOffset = Offset(offsetX, offsetY)
        motionJob = motionScope.launch {
            Animatable(0f).animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) {
                scale = startScale + (targetScale - startScale) * value
                offsetX = startOffset.x + (targetOffset.x - startOffset.x) * value
                offsetY = startOffset.y + (targetOffset.y - startOffset.y) * value
                latestOnZoomChange(scale.coerceAtLeast(1f))
            }
        }
    }

    fun flingImage(velocity: Offset) {
        stopMotion()
        if (reduceMotion || scale <= 1.01f) return
        val bounds = resolveZoomableImagePanBounds(imageSize, containerSize, scale)
        val initialVelocity = resolveZoomableImageFlingVelocity(
            velocity, Offset(offsetX, offsetY), bounds, density,
        )
        if (initialVelocity == Offset.Zero) return
        motionJob = motionScope.launch {
            AnimationState(
                initialValue = Offset(offsetX, offsetY),
                typeConverter = Offset.VectorConverter,
                initialVelocity = initialVelocity,
            ).animateDecay(
                animationSpec = exponentialDecay(
                    frictionMultiplier = 3f,
                    absVelocityThreshold = 10f * density,
                ),
            ) {
                val offset = clampZoomableImageOffset(value, bounds)
                val stoppedAtBoundary = offset == Offset(offsetX, offsetY) && offset != value
                offsetX = offset.x
                offsetY = offset.y
                if (stoppedAtBoundary) cancelAnimation()
            }
        }
    }

    // Offscreen pages and a closing preview must not keep moving behind the Hero flight.
    LaunchedEffect(gesturesEnabled, displayRectTrackingEnabled, reduceMotion) {
        if (!gesturesEnabled || !displayRectTrackingEnabled || reduceMotion) stopMotion()
    }
    LaunchedEffect(containerSize, imageSize) {
        stopMotion()
        val offset = clampZoomableImageOffset(
            Offset(offsetX, offsetY),
            resolveZoomableImagePanBounds(imageSize, containerSize, scale),
        )
        offsetX = offset.x
        offsetY = offset.y
    }

    // External exit preparation shares ownership with double-tap and fling animations.
    LaunchedEffect(resetZoomTrigger) {
        if (resetZoomTrigger > 0 && scale > 1f) {
            animateTransform(1f, Offset.Zero, 180)
        }
    }

    fun onDoubleTap(tapOffset: Offset) {
        if (imageSize.width <= 0 || imageSize.height <= 0 ||
            containerSize.width <= 0 || containerSize.height <= 0
        ) return
        val targetScale = if (scale > 1.01f) 1f else resolveZoomableImageScaleLimits(
            imageWidth = imageSize.width,
            imageHeight = imageSize.height,
            containerWidth = containerSize.width,
            containerHeight = containerSize.height,
        ).doubleTapScale
        val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
        val targetOffset = if (targetScale == 1f) Offset.Zero else clampZoomableImageOffset(
            (center - tapOffset) * (targetScale - 1f),
            resolveZoomableImagePanBounds(imageSize, containerSize, targetScale),
        )
        animateTransform(targetScale, targetOffset, 250)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .onGloballyPositioned { inputCoordinates[0] = it }
            .pointerInput(gesturesEnabled) {
                if (!gesturesEnabled) return@pointerInput
                detectTapGestures(
                    onDoubleTap = { onDoubleTap(it) },
                    onLongPress = { latestOnLongPress() },
                    onTap = { latestOnClick() }
                )
            }
            .pointerInput(gesturesEnabled) {
                if (!gesturesEnabled) return@pointerInput
                // 手势监听：缩放 + 拖拽 + 单手双击按住拖缩放
                var lastSingleTapUpTimeMs = 0L
                var lastSingleTapUpPos = Offset.Zero
                awaitEachGesture {
                    var zoom = 1f
                    var pan = Offset.Zero
                    var pastTouchSlop = false
                    val touchSlop = viewConfiguration.touchSlop
                    var isMultiTouch = false
                    var gestureMode = ZoomableImageGestureMode.UNDECIDED
                    var verticalDismissStarted = false
                    var doubleTapDragZooming = false
                    var doubleTapDragBaseScale = scale
                    var doubleTapDragAnchor = Offset.Zero
                    var doubleTapDragTotalY = 0f
                    var edgePageTurnTriggered = false
                    var gestureCanceled = false
                    // 竖滑松手速度（px/s）：2D EMA 平滑瞬时速度，供回位动画与回弹弹簧延续手势动量。
                    var lastVerticalDragTimeMs = 0L
                    var verticalDragVelocityX = 0f
                    var verticalDragVelocityY = 0f

                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    stopMotion()
                    val doubleTapSlop = touchSlop * 4f
                    val isSecondTapCandidate = lastSingleTapUpTimeMs > 0L &&
                        (down.uptimeMillis - lastSingleTapUpTimeMs) in 1L..viewConfiguration.doubleTapTimeoutMillis &&
                        (down.position - lastSingleTapUpPos).getDistance() <= doubleTapSlop
                    val panVelocityTracker = VelocityTracker()
                    fun rootPosition(position: Offset): Offset = inputCoordinates[0]
                        ?.takeIf { it.isAttached }?.localToRoot(position) ?: position
                    panVelocityTracker.addPosition(down.uptimeMillis, rootPosition(down.position))
                    val rootPositions = mutableMapOf(down.id to rootPosition(down.position))
                    var lastReleaseTimeMs = down.uptimeMillis
                    var lastReleasePos = down.position

                    try {
                        do {
                            // Decide the image gesture before Pager/tap handlers process movement.
                            // Horizontal/undecided movement remains unconsumed for the Pager.
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (!isMultiTouch && event.changes.size == 1) {
                                val change = event.changes.first()
                                panVelocityTracker.addPosition(change.uptimeMillis, rootPosition(change.position))
                                lastReleaseTimeMs = change.uptimeMillis
                                lastReleasePos = change.position
                            }
                            if (event.changes.none { it.pressed }) {
                                if (verticalDismissStarted || doubleTapDragZooming) {
                                    event.changes.forEach { it.consume() }
                                }
                                break
                            }
                            // Once vertical dismissal or double-tap-drag zoom owns this stream, another
                            // recognizer's consumed flag cannot revoke it; actual cancellation uses finally.
                            val canceled = !verticalDismissStarted && !doubleTapDragZooming &&
                                event.changes.any { it.isConsumed }
                            if (canceled) {
                                gestureCanceled = true
                                break
                            }

                            if (event.changes.size > 1) {
                                isMultiTouch = true
                            }

                            val currentRootPositions = event.changes.filter { it.pressed }
                                .associate { it.id to rootPosition(it.position) }
                            val rootDeltas = currentRootPositions.mapNotNull { (id, position) ->
                                rootPositions[id]?.let { position - it }
                            }
                            val rootPanChange = if (rootDeltas.isEmpty()) Offset.Zero else
                                rootDeltas.fold(Offset.Zero) { sum, delta -> sum + delta } / rootDeltas.size.toFloat()
                            rootPositions.clear()
                            rootPositions.putAll(currentRootPositions)
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()

                            if (!pastTouchSlop || gestureMode == ZoomableImageGestureMode.UNDECIDED) {
                                zoom *= zoomChange
                                pan += rootPanChange

                                val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                val zoomMotion = abs(1 - zoom) * centroidSize
                                val panMotion = pan.getDistance()

                                if (zoomMotion > touchSlop || panMotion > touchSlop) {
                                    pastTouchSlop = true
                                    if (isSecondTapCandidate && !isMultiTouch && abs(pan.y) >= abs(pan.x)) {
                                        doubleTapDragZooming = true
                                        doubleTapDragBaseScale = scale
                                        doubleTapDragAnchor = down.position
                                        doubleTapDragTotalY = pan.y
                                        gestureMode = ZoomableImageGestureMode.IMAGE_INTERACTION
                                        lastSingleTapUpTimeMs = 0L
                                    } else {
                                        gestureMode = resolveZoomableImageGestureMode(
                                            isMultiTouch = isMultiTouch,
                                            scale = scale,
                                            panX = pan.x,
                                            panY = pan.y
                                        )

                                        if (gestureMode == ZoomableImageGestureMode.VERTICAL_DISMISS) {
                                            verticalDismissStarted = true
                                            latestOnDragStart()
                                        }
                                    }
                                }
                            }

                            if (isMultiTouch && gestureMode != ZoomableImageGestureMode.IMAGE_INTERACTION) {
                                if (verticalDismissStarted) {
                                    verticalDismissStarted = false
                                    latestOnDragCancel()
                                }
                                doubleTapDragZooming = false
                                gestureMode = ZoomableImageGestureMode.IMAGE_INTERACTION
                            }

                            if (pastTouchSlop) {
                                when {
                                    doubleTapDragZooming -> {
                                        doubleTapDragTotalY += rootPanChange.y
                                        val oldScale = scale
                                        val maxScale = resolveZoomableImageScaleLimits(
                                            imageWidth = imageSize.width,
                                            imageHeight = imageSize.height,
                                            containerWidth = containerSize.width,
                                            containerHeight = containerSize.height,
                                        ).maxScale
                                        val nextScale = resolveZoomableDoubleTapDragScale(
                                            baseScale = doubleTapDragBaseScale,
                                            totalDragYPx = doubleTapDragTotalY,
                                            density = density,
                                            maxScale = maxScale,
                                        )
                                        if (oldScale != nextScale) {
                                            val zoomFactor = nextScale / oldScale
                                            scale = nextScale
                                            val deltaX = (1f - zoomFactor) * (doubleTapDragAnchor.x - containerSize.width / 2f - offsetX)
                                            val deltaY = (1f - zoomFactor) * (doubleTapDragAnchor.y - containerSize.height / 2f - offsetY)
                                            val clamped = clampZoomableImageOffset(
                                                Offset(offsetX + deltaX, offsetY + deltaY),
                                                resolveZoomableImagePanBounds(
                                                    imageSize,
                                                    containerSize,
                                                    scale.coerceIn(1f, maxScale),
                                                ),
                                            )
                                            offsetX = clamped.x
                                            offsetY = clamped.y
                                            latestOnZoomChange(scale.coerceAtLeast(1f))
                                        }
                                        event.changes.forEach { it.consume() }
                                    }
                                    gestureMode == ZoomableImageGestureMode.VERTICAL_DISMISS -> {
                                        if (rootPanChange != Offset.Zero) {
                                            latestOnDrag(rootPanChange)
                                        }
                                        val moveTimeMs = event.changes.firstOrNull()?.uptimeMillis ?: 0L
                                        if (lastVerticalDragTimeMs != 0L && moveTimeMs > lastVerticalDragTimeMs) {
                                            val dtSec = (moveTimeMs - lastVerticalDragTimeMs) / 1000f
                                            val instantVelocityX = rootPanChange.x / dtSec
                                            val instantVelocityY = rootPanChange.y / dtSec
                                            verticalDragVelocityX = if (verticalDragVelocityX == 0f) {
                                                instantVelocityX
                                            } else {
                                                verticalDragVelocityX * 0.6f + instantVelocityX * 0.4f
                                            }
                                            verticalDragVelocityY = if (verticalDragVelocityY == 0f) {
                                                instantVelocityY
                                            } else {
                                                verticalDragVelocityY * 0.6f + instantVelocityY * 0.4f
                                            }
                                        }
                                        lastVerticalDragTimeMs = moveTimeMs
                                        event.changes.forEach {
                                            if (it.position != it.previousPosition) {
                                                it.consume()
                                            }
                                        }
                                    }
                                    gestureMode == ZoomableImageGestureMode.IMAGE_INTERACTION -> {
                                        val centroid = event.calculateCentroid(useCurrent = false)
                                        if (zoomChange != 1f || panChange != Offset.Zero) {
                                            val oldScale = scale
                                            val maxScale = resolveZoomableImageScaleLimits(
                                                imageWidth = imageSize.width,
                                                imageHeight = imageSize.height,
                                                containerWidth = containerSize.width,
                                                containerHeight = containerSize.height
                                            ).maxScale
                                            val rawScale = oldScale * zoomChange
                                            scale = resolveZoomableRubberBandScale(
                                                oldScale = oldScale,
                                                rawScale = rawScale,
                                                maxScale = maxScale,
                                                allowRubberBand = isMultiTouch,
                                            )

                                            var deltaX = panChange.x
                                            var deltaY = panChange.y
                                            if (oldScale != scale) {
                                                val zoomFactor = scale / oldScale
                                                deltaX += (1 - zoomFactor) * (centroid.x - containerSize.width / 2f - offsetX)
                                                deltaY += (1 - zoomFactor) * (centroid.y - containerSize.height / 2f - offsetY)
                                            }

                                            val bounds = resolveZoomableImagePanBounds(
                                                imageSize,
                                                containerSize,
                                                scale.coerceIn(1f, maxScale),
                                            )
                                            if (isMultiTouch || scale > 1.01f) {
                                                val maxOverPanPx = 72f * density
                                                offsetX = resolveZoomableRubberBandPan(offsetX, deltaX, bounds.x, maxOverPanPx)
                                                offsetY = resolveZoomableRubberBandPan(offsetY, deltaY, bounds.y, maxOverPanPx)
                                                if (!isMultiTouch && scale > 1.01f && !edgePageTurnTriggered) {
                                                    val edgeTurn = resolveZoomableEdgePagerHandoffDirection(
                                                        offsetX = offsetX,
                                                        panLimitX = bounds.x,
                                                        deltaX = deltaX,
                                                        deltaY = deltaY,
                                                        handoffOverPanPx = 42f * density,
                                                        hasPreviousPage = latestHasPreviousPage,
                                                        hasNextPage = latestHasNextPage,
                                                    )
                                                    if (edgeTurn != 0) {
                                                        val turnCallback = latestOnEdgePageTurn
                                                        if (turnCallback != null) {
                                                            edgePageTurnTriggered = true
                                                            event.changes.forEach { it.consume() }
                                                            animateTransformSpring(1f, Offset.Zero)
                                                            turnCallback(edgeTurn)
                                                            break
                                                        }
                                                    }
                                                }
                                            } else {
                                                val clamped = clampZoomableImageOffset(
                                                    Offset(offsetX + deltaX, offsetY + deltaY),
                                                    bounds,
                                                )
                                                offsetX = clamped.x
                                                offsetY = clamped.y
                                            }

                                            latestOnZoomChange(scale.coerceAtLeast(1f))
                                        }

                                        if (isMultiTouch || scale > 1.01f) {
                                            event.changes.forEach {
                                                if (it.position != it.previousPosition) {
                                                    it.consume()
                                                }
                                            }
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                            val ownsMovement = verticalDismissStarted || doubleTapDragZooming ||
                                (gestureMode == ZoomableImageGestureMode.IMAGE_INTERACTION &&
                                    (isMultiTouch || scale > 1.01f))
                            val finalEvent = awaitPointerEvent(PointerEventPass.Final)
                            if (!ownsMovement && finalEvent.changes.any {
                                    it.isConsumed && it.position != it.previousPosition
                                }) {
                                gestureCanceled = true
                                break
                            }
                        } while (!gestureCanceled && event.changes.any { it.pressed })

                        if (!pastTouchSlop && !isMultiTouch && !gestureCanceled) {
                            lastSingleTapUpTimeMs = if (isSecondTapCandidate) 0L else lastReleaseTimeMs
                            lastSingleTapUpPos = lastReleasePos
                        } else {
                            lastSingleTapUpTimeMs = 0L
                        }

                        if (!gestureCanceled && !edgePageTurnTriggered &&
                            gestureMode == ZoomableImageGestureMode.IMAGE_INTERACTION
                        ) {
                            val maxScale = resolveZoomableImageScaleLimits(
                                imageWidth = imageSize.width,
                                imageHeight = imageSize.height,
                                containerWidth = containerSize.width,
                                containerHeight = containerSize.height,
                            ).maxScale
                            val clampedScale = scale.coerceIn(1f, maxScale)
                            val clampedOffset = clampZoomableImageOffset(
                                Offset(offsetX, offsetY),
                                resolveZoomableImagePanBounds(imageSize, containerSize, clampedScale),
                            )
                            val needsRebound = abs(scale - clampedScale) > 0.001f ||
                                abs(offsetX - clampedOffset.x) > 0.5f ||
                                abs(offsetY - clampedOffset.y) > 0.5f
                            if (needsRebound) {
                                animateTransformSpring(clampedScale, clampedOffset)
                            } else if (!isMultiTouch && !doubleTapDragZooming) {
                                val velocity = panVelocityTracker.calculateVelocity()
                                flingImage(Offset(velocity.x, velocity.y))
                            }
                        }
                        if (verticalDismissStarted) {
                            verticalDismissStarted = false
                            if (gestureCanceled) {
                                latestOnDragCancel()
                            } else {
                                val end2D = latestOnDragEnd2D
                                if (end2D != null) {
                                    end2D(Offset(verticalDragVelocityX, verticalDragVelocityY))
                                } else {
                                    latestOnDragEnd(verticalDragVelocityY)
                                }
                            }
                        }
                    } finally {
                        // Node disposal or pointerInput cancellation must also restore the host
                        // drag state; otherwise Pager can remain disabled after an interrupted swipe.
                        if (verticalDismissStarted) latestOnDragCancel()
                    }
                }
            }
    ) {
        PageAwareAsyncImage(
            model = model,
            contentDescription = contentDescription,
            imageLoader = imageLoader,
            placeholder = initialPainter,
            error = initialPainter,
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.Center)
                .testTag(ZOOMABLE_IMAGE_TAG)
                .drawWithContent {
                    drawContent()
                    if (drawableReady && imageSize.width > 0 && imageSize.height > 0) latestOnImageDrawn()
                }
                .graphicsLayer {
                    val rot = animatedRotationState.value
                    val fitScale = resolveZoomableImageRotationFitScale(
                        imageSize = imageSize,
                        containerSize = containerSize,
                        rotationDegrees = rot,
                    )
                    scaleX = scale * fitScale
                    scaleY = scale * fitScale
                    rotationZ = rot
                    translationX = offsetX
                    translationY = offsetY
            },
            onLoading = { drawableReady = it.painter != null },
            onSuccess = { state ->
                drawableReady = true
                val originalSize = state.painter.intrinsicSize
                if (originalSize.width > 0 && originalSize.height > 0) {
                    imageSize = IntSize(originalSize.width.toInt(), originalSize.height.toInt())
                    
                    if (isExtremeAspectRatio(imageSize.width, imageSize.height)) {
                        onExtremeAspectRatioDetected()
                    }
                }
            },
            onError = { drawableReady = initialPainter != null; onImageError() },
            // 使用 Fit 模式确保初始完整显示
            contentScale = ContentScale.Fit
        )
        val isRotated = ((rotationDegrees % 360f) + 360f) % 360f > 0.5f
        if (originalImageUrl != null && originalQuality && !isRotated) {
            OriginalImageRegion(
                imageUrl = originalImageUrl,
                publicContent = publicContent,
                enabled = gesturesEnabled && displayRectTrackingEnabled,
                viewport = { containerSize },
                displayRect = { sourceSize ->
                    resolveZoomableImageLocalDisplayRect(sourceSize, containerSize, scale, offsetX, offsetY)
                },
            )
        }
    }
}

internal fun resolveZoomableImageRotationFitScale(
    imageSize: IntSize,
    containerSize: IntSize,
    rotationDegrees: Float,
): Float {
    val rad = Math.toRadians(rotationDegrees.toDouble())
    val quarterFactor = abs(sin(rad)).toFloat()
    if (quarterFactor < 1e-4f ||
        imageSize.width <= 0 || imageSize.height <= 0 ||
        containerSize.width <= 0 || containerSize.height <= 0
    ) {
        return 1f
    }
    val cw = containerSize.width.toFloat()
    val ch = containerSize.height.toFloat()
    val iw = imageSize.width.toFloat()
    val ih = imageSize.height.toFloat()
    val baseFit = minOf(cw / iw, ch / ih)
    val fitW = iw * baseFit
    val fitH = ih * baseFit
    if (fitW <= 0f || fitH <= 0f) return 1f
    val quarterTurnScale = minOf(cw / fitH, ch / fitW)
    return 1f + (quarterTurnScale - 1f) * quarterFactor
}
