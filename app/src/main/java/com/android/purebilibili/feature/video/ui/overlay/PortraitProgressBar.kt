package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import android.os.SystemClock
import com.android.purebilibili.core.player.SeekTickHapticPolicy
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.adaptive.appHighFrameRateHint
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.data.model.response.VideoshotData
import com.android.purebilibili.feature.video.ui.components.CompactSeekPreview
import com.android.purebilibili.feature.video.ui.components.SeekPreviewBubblePlacement
import com.android.purebilibili.feature.video.ui.components.SeekPreviewBubbleSimple
import com.android.purebilibili.feature.video.ui.components.resolveCompactSeekPreviewSize
import com.android.purebilibili.feature.video.ui.components.resolveSeekPreviewBubbleOffsetPx
import kotlin.math.roundToInt

/**
 * 竖屏模式下的底部容器 (含进度条)
 */
@Composable
fun PortraitBottomContainer(
    progress: Float,
    duration: Long,
    bufferProgress: Float = 0f,
    seekPositionMs: Long = (progress * duration).toLong(),
    isSeekScrubbing: Boolean = false,
    onSeek: (Long) -> Unit,
    onSeekStart: () -> Unit,
    onSeekDragStart: (Long) -> Unit = {},
    onSeekDragUpdate: (Long) -> Unit = {},
    onSeekDragCancel: () -> Unit = {},
    videoshotData: VideoshotData? = null,
    videoAspectRatio: Float? = null,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val layoutPolicy = remember(configuration.screenWidthDp) {
        resolvePortraitProgressBarLayoutPolicy(
            widthDp = configuration.screenWidthDp
        )
    }
    val touchHeight = layoutPolicy.touchAreaHeightDp.dp * PlayerChromeLayout.FullscreenHeightScale

    PlayerControlTouchBounds(height = touchHeight) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            // Use the larger margin, never fixed padding plus the gesture region.
            .windowInsetsPadding(
                WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal).union(
                    WindowInsets(
                        left = PlayerChromeLayout.SeekEdgePaddingDp.dp,
                        right = PlayerChromeLayout.SeekEdgePaddingDp.dp,
                    )
                )
            )
            .padding(bottom = layoutPolicy.bottomPaddingDp.dp * PlayerChromeLayout.FullscreenHeightScale)
            .height(touchHeight),
        contentAlignment = Alignment.Center
    ) {
         ThinWigglyProgressBar(
            progress = progress,
            seekPositionMs = seekPositionMs,
            isSeekScrubbing = isSeekScrubbing,
            layoutPolicy = layoutPolicy,
            onSeek = { fraction ->
                 val target = (fraction * duration).toLong()
                 onSeek(target)
            },
            onSeekStart = onSeekStart,
            onSeekDragStart = onSeekDragStart,
            onSeekDragUpdate = onSeekDragUpdate,
            onSeekDragCancel = onSeekDragCancel,
            duration = duration, // 传递时长用于显示
            bufferProgress = bufferProgress,
            videoshotData = videoshotData,
            videoAspectRatio = videoAspectRatio
        )
    }
    }
}

/**
 * 抖音风格细条进度条
 * - 平时：细条 (2dp)
 * - 拖拽中：变粗 (8dp) + 显示当前时间
 */
@Composable
fun ThinWigglyProgressBar(
    progress: Float,
    seekPositionMs: Long,
    isSeekScrubbing: Boolean,
    layoutPolicy: PortraitProgressBarLayoutPolicy,
    onSeek: (Float) -> Unit,
    onSeekStart: () -> Unit,
    onSeekDragStart: (Long) -> Unit = {},
    onSeekDragUpdate: (Long) -> Unit = {},
    onSeekDragCancel: () -> Unit = {},
    duration: Long,
    bufferProgress: Float = 0f,
    videoshotData: VideoshotData? = null,
    videoAspectRatio: Float? = null,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    var dragTargetPositionMs by remember { mutableLongStateOf(seekPositionMs.coerceAtLeast(0L)) }
    var containerWidth by remember { mutableFloatStateOf(0f) }
    val scrubbingConfig = LocalVideoProgressScrubbingConfig.current
    val currentScrubbingConfig by rememberUpdatedState(scrubbingConfig)
    val currentSeekPositionMs by rememberUpdatedState(seekPositionMs)
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentOnSeekStart by rememberUpdatedState(onSeekStart)
    val currentOnSeekDragStart by rememberUpdatedState(onSeekDragStart)
    val currentOnSeekDragUpdate by rememberUpdatedState(onSeekDragUpdate)
    val currentOnSeekDragCancel by rememberUpdatedState(onSeekDragCancel)
    // 拖动进度条刻度触感：拖起轻振，跨过整秒时短振，快速滑动按 60ms 限频。
    val seekHaptic = rememberHapticFeedback(AppHapticScene.PLAYER_SEEK)
    val seekHapticPolicy = remember { SeekTickHapticPolicy(minIntervalMs = SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS) }
    val activePositionMs = resolveSeekPreviewTargetPositionMs(
        displayPositionMs = seekPositionMs,
        dragTargetPositionMs = dragTargetPositionMs,
        isSeekScrubbing = isSeekScrubbing
    )
    val displayProgress = resolveProgressFraction(
        positionMs = activePositionMs,
        durationMs = duration
    ).takeIf { duration > 0L } ?: progress
    val currentPositionMs = seekPositionMs.coerceAtLeast(0L)
    val reducedMotion = com.android.purebilibili.core.ui.LocalSystemReduceMotion.current ||
        !com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    val seekAdaptiveTickHaptic = com.android.purebilibili.core.ui.rememberVelocityAdaptiveTickHaptic(
        scene = AppHapticScene.PLAYER_SEEK,
        pattern = com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_TICK,
        minIntervalMs = SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS,
        crispIntervalMs = SEEK_ADAPTIVE_TICK_CRISP_INTERVAL_MS,
    )
    val pendulumController = rememberSeekPreviewPendulumController()
    LaunchedEffect(seekPositionMs, isSeekScrubbing) {
        if (!isSeekScrubbing) {
            dragTargetPositionMs = seekPositionMs.coerceAtLeast(0L)
            pendulumController.onDragEnd()
        }
    }
    
    // 动画状态
    val barHeight by animateDpAsState(
        targetValue = if (isSeekScrubbing) {
            layoutPolicy.draggingTrackHeightDp.dp
        } else {
            layoutPolicy.idleTrackHeightDp.dp
        },
        label = "barHeight"
    )
    
    val thumbSize by animateDpAsState(
        targetValue = if (isSeekScrubbing) layoutPolicy.draggingThumbSizeDp.dp else 0.dp,
        label = "thumbSize"
    )
    val thumbSizePx = with(LocalDensity.current) { thumbSize.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .appHighFrameRateHint(active = isSeekScrubbing, reducedMotion = reducedMotion)
            .onSizeChanged { containerWidth = it.width.toFloat() }
            .pointerInput(duration) {
                if (duration <= 0L) return@pointerInput
                var dragInProgress = false
                try {
                    val scrubSession = ProgressScrubSession()
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val nowMs = SystemClock.uptimeMillis()
                            dragInProgress = true
                            pendulumController.onDragStart(nowMs, offset)
                            val startResult = scrubSession.start(
                                originPositionMs = currentSeekPositionMs.coerceAtLeast(0L),
                                touchX = offset.x,
                                touchY = offset.y,
                                containerWidthPx = size.width.toFloat(),
                                durationMs = duration,
                                relativeDragEnabled = currentScrubbingConfig.relativeDragEnabled,
                            )
                            val targetPositionMs = startResult.targetPositionMs
                            dragTargetPositionMs = targetPositionMs
                            currentOnSeekStart()
                            currentOnSeekDragStart(targetPositionMs)
                            if (seekHapticPolicy.start(targetPositionMs, duration, nowMs)) {
                                seekHaptic(HapticType.LIGHT)
                            }
                        },
                        onDragEnd = {
                            dragInProgress = false
                            pendulumController.onDragEnd()
                            seekHapticPolicy.finish()
                            val commitPositionMs = scrubSession.resolveCommitPositionMs() ?: dragTargetPositionMs
                            val committedProgress = if (duration > 0L) {
                                commitPositionMs.toFloat() / duration.toFloat()
                            } else {
                                0f
                            }
                            currentOnSeek(committedProgress.coerceIn(0f, 1f))
                        },
                        onDragCancel = {
                            if (dragInProgress) {
                                dragInProgress = false
                                pendulumController.onDragEnd()
                                currentOnSeekDragCancel()
                                seekHapticPolicy.finish()
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val updateResult = scrubSession.update(
                                touchX = change.position.x,
                                touchY = change.position.y,
                                containerWidthPx = size.width.toFloat(),
                                durationMs = duration,
                                config = currentScrubbingConfig.copy(
                                    fineScrubbingEnabled = false,
                                    snapAndOriginCancelEnabled = false,
                                ),
                                allowFineScrubbing = false,
                                enterFinePx = Float.MAX_VALUE,
                                exitFinePx = Float.MAX_VALUE,
                                snapPoints = emptyList(),
                            )
                            val targetPositionMs = updateResult.targetPositionMs
                            dragTargetPositionMs = targetPositionMs
                            pendulumController.onDragMove(change, fineScrubbingActive = false)
                            currentOnSeekDragUpdate(targetPositionMs)
                            if (seekHapticPolicy.update(targetPositionMs, change.uptimeMillis)) {
                                seekAdaptiveTickHaptic()
                            }
                        }
                    )
                } finally {
                    if (dragInProgress) {
                        pendulumController.onDragEnd()
                        currentOnSeekDragCancel()
                        seekHapticPolicy.finish()
                    }
                }
            }
            // 也支持点击跳转
            .pointerInput(duration) {
                if (duration <= 0L) return@pointerInput
                detectTapGestures(
                    onTap = { offset ->
                        val targetPositionMs = resolveSeekPositionFromTouch(
                            touchX = offset.x,
                            containerWidthPx = size.width.toFloat(),
                            durationMs = duration
                        )
                        dragTargetPositionMs = targetPositionMs
                        currentOnSeekStart()
                        currentOnSeekDragStart(targetPositionMs)
                        currentOnSeekDragUpdate(targetPositionMs)
                        if (seekHapticPolicy.start(targetPositionMs, duration, SystemClock.uptimeMillis())) {
                            seekHaptic(HapticType.LIGHT)
                        }
                        seekHapticPolicy.finish()
                        val committedProgress = if (duration > 0L) {
                            targetPositionMs.toFloat() / duration.toFloat()
                        } else {
                            0f
                        }
                        currentOnSeek(committedProgress.coerceIn(0f, 1f))
                    }
                ) 
            }
        ,
        contentAlignment = Alignment.CenterStart
    ) {
        val glassTrackHighlight = rememberPlayerProgressGlassHighlight()
        val trackContent: @Composable () -> Unit = {
            // 背景轨道
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .background(
                        Color.White.copy(alpha = 0.3f),
                        if (glassTrackHighlight != null) GlassCapsuleShape else RoundedCornerShape(layoutPolicy.trackCornerRadiusDp.dp)
                    )
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth(bufferProgress.coerceIn(0f, 1f))
                    .height(barHeight)
                    .background(
                        Color.White.copy(alpha = 0.55f),
                        if (glassTrackHighlight != null) GlassCapsuleShape else RoundedCornerShape(layoutPolicy.trackCornerRadiusDp.dp)
                    )
            )

            // 进度 (当前进度)
            Box(
                modifier = Modifier
                    .fillMaxWidth(displayProgress)
                    .height(barHeight)
                    .background(
                        Color.White.copy(alpha = 0.9f),
                        if (glassTrackHighlight != null) GlassCapsuleShape else RoundedCornerShape(layoutPolicy.trackCornerRadiusDp.dp)
                    )
            )
        }
        if (glassTrackHighlight != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .drawWithContent {
                        drawContent()
                        glassTrackHighlight.draw(this, size.height)
                    },
                contentAlignment = Alignment.CenterStart,
            ) { trackContent() }
        } else {
            trackContent()
        }

        // 滑块 (Thumb) - 仅拖拽时显示
        if (isSeekScrubbing) {
            val previewPositionMs = dragTargetPositionMs.coerceAtLeast(0L)
            val thumbOffsetX = (containerWidth * displayProgress - thumbSizePx / 2f)
                .coerceIn(0f, (containerWidth - thumbSizePx).coerceAtLeast(0f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.CenterStart)
            ) {
                val thumbModifier = Modifier
                    .offset { IntOffset(thumbOffsetX.roundToInt(), 0) }
                    .align(Alignment.CenterStart)
                if (LocalPlayerControlGlassEnabled.current) {
                    PlayerControlGlassThumb(size = thumbSize, dragging = true, modifier = thumbModifier)
                } else {
                    Box(thumbModifier.size(thumbSize).background(Color.White, CircleShape))
                }
            }

            if (videoshotData != null && videoshotData.isValid) {
                val isPortraitVideo = videoAspectRatio
                    ?.let { it.isFinite() && it > 0f && it < 1f }
                    ?: false
                val preferredCompactPreviewOffsetY = if (isPortraitVideo) {
                    layoutPolicy.compactPortraitPreviewOffsetYDp
                } else {
                    layoutPolicy.compactLandscapePreviewOffsetYDp
                }
                val compactPreviewSize = remember(
                    videoshotData.img_x_size,
                    videoshotData.img_y_size,
                    configuration.screenWidthDp,
                    videoAspectRatio,
                    configuration.screenHeightDp,
                ) {
                    resolveCompactSeekPreviewSize(
                        sourceWidthPx = videoshotData.img_x_size,
                        sourceHeightPx = videoshotData.img_y_size,
                        screenWidthDp = configuration.screenWidthDp,
                        videoAspectRatio = videoAspectRatio,
                        containerHeightDp = configuration.screenHeightDp,
                    )
                }
                val compactPreviewOffsetY = if (configuration.screenHeightDp < 480) {
                    -(compactPreviewSize.heightDp + 48)
                } else preferredCompactPreviewOffsetY
                val previewWidthPx = with(LocalDensity.current) {
                    compactPreviewSize.widthDp.dp.toPx()
                }
                val previewOffsetX = resolveSeekPreviewBubbleOffsetPx(
                    placement = SeekPreviewBubblePlacement.Anchored,
                    offsetX = containerWidth * displayProgress,
                    containerWidth = containerWidth,
                    bubbleWidthPx = previewWidthPx
                )
                val previewOffsetYPx = with(LocalDensity.current) {
                    compactPreviewOffsetY.dp.roundToPx()
                }
                val previewTiltModifier = Modifier.graphicsLayer {
                    val tilt = pendulumController.tiltDegrees
                    if (kotlin.math.abs(tilt) > 0.01f) {
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                        rotationZ = tilt
                    }
                }
                CompactSeekPreview(
                    videoshotData = videoshotData,
                    targetPositionMs = previewPositionMs,
                    durationMs = duration,
                    videoAspectRatio = videoAspectRatio,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset(previewOffsetX, previewOffsetYPx) }
                        .then(previewTiltModifier)
                )
            } else {
                SeekPreviewBubbleSimple(
                    targetPositionMs = previewPositionMs,
                    currentPositionMs = currentPositionMs,
                    offsetX = containerWidth * displayProgress,
                    containerWidth = containerWidth,
                    placement = SeekPreviewBubblePlacement.Anchored,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(y = layoutPolicy.bubbleOffsetYDp.dp)
                        .graphicsLayer {
                            val tilt = pendulumController.tiltDegrees
                            if (kotlin.math.abs(tilt) > 0.01f) {
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                                rotationZ = tilt
                            }
                        }
                )
            }
        }
    }
}
