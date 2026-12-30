package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import android.os.SystemClock
import com.android.purebilibili.core.player.SeekTickHapticPolicy
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.adaptive.appHighFrameRateHint
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.android.purebilibili.core.plugin.skin.LocalUiSkinState
import com.android.purebilibili.core.plugin.skin.UiSkinAnimatedAsset
import com.android.purebilibili.core.plugin.skin.UiSkinSurface
import com.android.purebilibili.core.plugin.skin.assetPath
import com.android.purebilibili.core.plugin.skin.parseUiSkinColor
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.drawMediaProgressTrack
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.feature.video.progress.PbpRidgeDensity
import com.android.purebilibili.feature.video.progress.PbpRidgeSample
import com.android.purebilibili.feature.video.ui.components.SeekPreviewBubble
import com.android.purebilibili.feature.video.ui.components.SeekPreviewBubblePlacement
import com.android.purebilibili.feature.video.ui.components.SeekPreviewBubbleSimple
import com.android.purebilibili.feature.video.ui.components.SeekPreviewFilmstrip
import com.android.purebilibili.feature.video.ui.components.resolveSeekPreviewBubbleHeightDp
import kotlin.math.abs
import kotlin.math.roundToInt

internal const val SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS = 24L
internal const val SEEK_ADAPTIVE_TICK_CRISP_INTERVAL_MS = 150L
private const val SEEK_PREVIEW_PENDULUM_IDLE_RESET_MS = 85L

/**
 * 拖动进度条时预览缩略图卡片的惯性摆角（单位：度）：
 * 按水平拖动速度做渐近饱和映射，精细拖动时自动减半摆幅保持视觉稳态。
 */
internal fun resolveSeekPreviewPendulumTiltDeg(
    velocityXPxPerSec: Float,
    density: Float,
    fineScrubbingActive: Boolean,
): Float {
    if (!velocityXPxPerSec.isFinite() || !density.isFinite() || density <= 0f) return 0f
    val velocityDpPerSec = velocityXPxPerSec / density
    val maxTilt = if (fineScrubbingActive) 1.75f else 3.5f
    return maxTilt * (velocityDpPerSec / (abs(velocityDpPerSec) + 900f))
}

/**
 * 进度条缩略图摆锤控制器：
 * - 基于 Compose 官方 `VelocityTracker` 与硬件事件时间戳 `PointerInputChange.uptimeMillis` 平滑测速；
 * - 使用 `Animatable` 仅在 `graphicsLayer` 阶段读取摆角（拖动期间零进度条重组）；
 * - 手指按住静止超过 85ms 自动弹簧回正至 `0°`，避免悬停看缩略图时卡在歪斜角度。
 */
@Stable
internal class SeekPreviewPendulumController(
    private val scope: CoroutineScope,
    private val densityProvider: () -> Float,
    private val reducedMotionProvider: () -> Boolean,
    private val uiStyleProvider: () -> AppUiStyle,
) {
    private val velocityTracker = VelocityTracker()
    private val tiltAnim = Animatable(0f)
    private var animJob: Job? = null
    private var idleResetJob: Job? = null
    private var lastTargetTilt: Float = 0f
    private var idleResetDeadlineMs: Long = 0L

    val tiltDegrees: Float
        get() = tiltAnim.value

    fun onDragStart(uptimeMillis: Long, position: Offset) {
        velocityTracker.resetTracking()
        velocityTracker.addPosition(uptimeMillis, position)
        idleResetJob?.cancel()
        idleResetJob = null
        idleResetDeadlineMs = 0L
        animateToTilt(0f, force = true)
    }

    fun onDragMove(change: PointerInputChange, fineScrubbingActive: Boolean) {
        velocityTracker.addPosition(change.uptimeMillis, change.position)
        if (reducedMotionProvider()) {
            idleResetJob?.cancel()
            idleResetJob = null
            idleResetDeadlineMs = 0L
            animateToTilt(0f)
            return
        }
        val velocityX = velocityTracker.calculateVelocity().x
        val targetTilt = resolveSeekPreviewPendulumTiltDeg(
            velocityXPxPerSec = velocityX,
            density = densityProvider(),
            fineScrubbingActive = fineScrubbingActive,
        )
        animateToTilt(targetTilt)
        idleResetDeadlineMs = SystemClock.uptimeMillis() + SEEK_PREVIEW_PENDULUM_IDLE_RESET_MS
        if (idleResetJob?.isActive != true) {
            idleResetJob = scope.launch {
                while (true) {
                    val remaining = idleResetDeadlineMs - SystemClock.uptimeMillis()
                    if (remaining <= 0L) break
                    delay(remaining)
                }
                animateToTilt(0f, force = true)
            }
        }
    }

    fun onDragEnd() {
        velocityTracker.resetTracking()
        idleResetJob?.cancel()
        idleResetJob = null
        idleResetDeadlineMs = 0L
        animateToTilt(0f, force = true)
    }

    private fun animateToTilt(target: Float, force: Boolean = false) {
        if (!force && abs(target - lastTargetTilt) < 0.08f) return
        lastTargetTilt = target
        animJob?.cancel()
        val reducedMotion = reducedMotionProvider()
        val uiStyle = uiStyleProvider()
        animJob = scope.launch {
            if (reducedMotion) {
                tiltAnim.snapTo(0f)
            } else {
                tiltAnim.animateTo(
                    targetValue = target,
                    animationSpec = AppMotionTokens.resolveSpatialStandardSpec(
                        uiStyle = uiStyle,
                        visibilityThreshold = 0.05f,
                    ),
                )
            }
        }
    }
}

@Composable
internal fun rememberSeekPreviewPendulumController(): SeekPreviewPendulumController {
    val scope = rememberCoroutineScope()
    val density by rememberUpdatedState(LocalDensity.current.density)
    val reducedMotion by rememberUpdatedState(
        com.android.purebilibili.core.ui.LocalSystemReduceMotion.current ||
            !com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current ||
            !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.seekPreviewPendulumEnabled
    )
    val uiStyle by rememberUpdatedState(LocalAppUiStyle.current)
    return remember(scope) {
        SeekPreviewPendulumController(
            scope = scope,
            densityProvider = { density },
            reducedMotionProvider = { reducedMotion },
            uiStyleProvider = { uiStyle },
        )
    }
}

/**
 * Reusing existing VideoProgressBar
 */
internal fun resolveFineScrubFilmstripSinkDp(
    baseHeightDp: Dp,
    hiddenBottomControlsHeightDp: Dp,
): Dp = (baseHeightDp + hiddenBottomControlsHeightDp - 4.dp).coerceAtLeast(0.dp)

@Composable
fun VideoProgressBar(
    currentPosition: Long,
    displayPositionMs: Long,
    duration: Long,
    bufferedPosition: Long,
    isSeekScrubbing: Boolean,
    layoutPolicy: VideoProgressBarLayoutPolicy,
    onSeek: (Long) -> Unit,
    onSeekStart: () -> Unit = {},
    onSeekDragStart: (Long) -> Unit = {},
    onSeekDragUpdate: (Long) -> Unit = {},
    onSeekDragCancel: () -> Unit = {},
    videoshotData: com.android.purebilibili.data.model.response.VideoshotData? = null,
    viewPoints: List<com.android.purebilibili.data.model.response.ViewPoint> = emptyList(),
    sponsorMarkers: List<SponsorProgressMarker> = emptyList(),
    pbpRidgeSamples: List<PbpRidgeSample> = emptyList(),
    abLoopPointAMs: Long? = null,
    abLoopPointBMs: Long? = null,
    currentChapter: String? = null,
    onChapterClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    displayPositionProvider: (() -> Long)? = null,
    currentPositionProvider: (() -> Long)? = null,
    bufferedPositionProvider: (() -> Long)? = null,
    seekAreaHeight: Dp? = null,
    verticalHeightScale: Float = 1f,
    horizontalSeekOnly: Boolean = false,
    chapterBar: (@Composable BoxScope.() -> Unit)? = null,
    fineScrubBottomOffsetDp: Dp = 0.dp,
    onFineScrubbingChanged: (Boolean) -> Unit = {},
    videoAspectRatio: Float? = null,
) {
    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    var dragTargetPositionMs by remember { mutableLongStateOf(displayPositionMs.coerceAtLeast(0L)) }
    var dragOriginPositionMs by remember { mutableLongStateOf(-1L) }
    var hoverPositionMs by remember { mutableLongStateOf(-1L) }
    var isFineScrubbingActive by remember { mutableStateOf(false) }
    var activeSnapLabel by remember { mutableStateOf<String?>(null) }
    val scrubbingConfig = LocalVideoProgressScrubbingConfig.current
    val currentScrubbingConfig by rememberUpdatedState(scrubbingConfig)
    val lfmtProgressCtx = androidx.compose.ui.platform.LocalContext.current
    val snapPoints = remember(duration, viewPoints, pbpRidgeSamples, lfmtProgressCtx) {
        extractProgressSnapPoints(
            durationMs = duration,
            viewPoints = viewPoints,
            pbpRidgeSamples = pbpRidgeSamples,
            context = lfmtProgressCtx,
        )
    }
    val currentSnapPoints by rememberUpdatedState(snapPoints)
    val currentDisplayPosition by rememberUpdatedState(currentPosition)
    val currentDisplayPositionProvider by rememberUpdatedState(displayPositionProvider)
    val currentPlaybackPositionProvider by rememberUpdatedState(currentPositionProvider)
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentOnSeekStart by rememberUpdatedState(onSeekStart)
    val currentOnSeekDragStart by rememberUpdatedState(onSeekDragStart)
    val currentOnSeekDragUpdate by rememberUpdatedState(onSeekDragUpdate)
    val currentOnSeekDragCancel by rememberUpdatedState(onSeekDragCancel)
    // 拖动进度条刻度触感：常规跨秒走速度自适应衰减轻刻度，吸附章节/高能点/精细模式切换使用线性马达清晰刻度。
    val seekHaptic = rememberHapticFeedback(AppHapticScene.PLAYER_SEEK)
    val seekRichHaptic = com.android.purebilibili.core.ui.rememberRichHapticFeedback(AppHapticScene.PLAYER_SEEK)
    val seekAdaptiveTickHaptic = com.android.purebilibili.core.ui.rememberVelocityAdaptiveTickHaptic(
        scene = AppHapticScene.PLAYER_SEEK,
        pattern = com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_TICK,
        minIntervalMs = SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS,
        crispIntervalMs = SEEK_ADAPTIVE_TICK_CRISP_INTERVAL_MS,
    )
    val seekHapticPolicy = remember { SeekTickHapticPolicy(minIntervalMs = SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS) }
    val reducedMotion = com.android.purebilibili.core.ui.LocalSystemReduceMotion.current ||
        !com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    val pendulumController = rememberSeekPreviewPendulumController()
    LaunchedEffect(isSeekScrubbing, duration) {
        if (!isSeekScrubbing) {
            dragTargetPositionMs = (currentDisplayPositionProvider?.invoke() ?: displayPositionMs).coerceAtLeast(0L)
            dragOriginPositionMs = -1L
            isFineScrubbingActive = false
            activeSnapLabel = null
            pendulumController.onDragEnd()
        } else {
            hoverPositionMs = -1L
        }
        if (duration <= 0L) {
            hoverPositionMs = -1L
        }
    }

    val glassTrackHighlight = rememberPlayerProgressGlassHighlight()
    val uiSkinState = LocalUiSkinState.current
    val progressSkin = uiSkinState.activeSkin?.takeIf {
        uiSkinState.enabled && UiSkinSurface.PLAYER_PROGRESS in it.manifest.surfaces
    }
    val progressColors = progressSkin?.manifest?.colors
    val primaryColor = parseUiSkinColor(
        progressColors?.playerProgressActiveTint,
        // 与详情页选中态共用颜色入口，保留皮肤显式覆盖及原生主色。
        AppContentColors.selectionAccent(LocalAppThemeConfig.current.liquidGlassEnabled),
    )
    val bufferedTrackColor = parseUiSkinColor(
        progressColors?.playerProgressBufferedTint,
        Color.White.copy(alpha = 0.42f),
    )
    val inactiveTrackColor = parseUiSkinColor(
        progressColors?.playerProgressTrackTint,
        Color.White.copy(alpha = 0.24f),
    )
    val progressThumbPath = uiSkinState.assetPath(UiSkinSurface.PLAYER_PROGRESS) { assets ->
        if (isSeekScrubbing) {
            assets.playerProgressDraggingIcon ?: assets.playerProgressIcon ?: assets.playerProgressStaticIcon
        } else {
            assets.playerProgressIcon ?: assets.playerProgressStaticIcon
        }
    }
    val activePositionProvider: () -> Long = {
        resolveSeekPreviewTargetPositionMs(
            displayPositionMs = displayPositionProvider?.invoke() ?: displayPositionMs,
            dragTargetPositionMs = dragTargetPositionMs,
            isSeekScrubbing = isSeekScrubbing
        )
    }
    val resolvedSponsorMarkers = remember(duration, sponsorMarkers) {
        resolveSponsorProgressBarMarkers(
            durationMs = duration,
            markers = sponsorMarkers
        )
    }
    val baseHeightDp = seekAreaHeight ?: (
        if (currentChapter != null) layoutPolicy.baseHeightWithChapterDp.dp
        else layoutPolicy.baseHeightWithoutChapterDp.dp
    ) * verticalHeightScale
    val isPointerHovering = !isSeekScrubbing && hoverPositionMs >= 0L && duration > 0L
    val showSeekPreview = isSeekScrubbing || isPointerHovering
    val previewPositionProvider: () -> Long = remember(isSeekScrubbing, activePositionProvider) {
        { if (isSeekScrubbing) activePositionProvider() else hoverPositionMs.coerceAtLeast(0L) }
    }
    val previewImageHeightDp = if (showSeekPreview && videoshotData?.isValid == true) {
        resolveSeekPreviewBubbleHeightDp(
            screenWidthDp = LocalConfiguration.current.screenWidthDp,
            containerHeightDp = LocalConfiguration.current.screenHeightDp,
        ).takeIf { it > 0 }
    } else null
    val basePreviewAreaHeightDp = if (showSeekPreview) {
        resolveVideoProgressPreviewAreaHeightDp(
            layoutPolicy = layoutPolicy,
            hasChapter = currentChapter != null,
            previewImageHeightDp = previewImageHeightDp
        ).dp
    } else 0.dp
    val fineScrubbingVisible = isSeekScrubbing && isFineScrubbingActive
    val fineScrubbingAllowed = scrubbingConfig.fineScrubbingEnabled
    val showFineGuide = rememberFineScrubbingGuide(
        eligible = isSeekScrubbing && dragOriginPositionMs >= 0L && fineScrubbingAllowed &&
            !fineScrubbingVisible && activeSnapLabel.isNullOrBlank(),
    )
    val latestOnFineScrubbingChanged by rememberUpdatedState(onFineScrubbingChanged)
    LaunchedEffect(fineScrubbingVisible) {
        latestOnFineScrubbingChanged(fineScrubbingVisible)
    }
    DisposableEffect(Unit) {
        onDispose { latestOnFineScrubbingChanged(false) }
    }
    val bottomTrackAlphaState = animateFloatAsState(
        targetValue = if (fineScrubbingVisible) 0f else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 130),
        label = "fine_scrub_bottom_track_alpha",
    )
    val bottomTrackVisible by remember(bottomTrackAlphaState) {
        derivedStateOf { bottomTrackAlphaState.value > 0f }
    }
    val density = LocalDensity.current
    val filmstripSinkPx = with(density) {
        resolveFineScrubFilmstripSinkDp(
            baseHeightDp = baseHeightDp,
            hiddenBottomControlsHeightDp = fineScrubBottomOffsetDp,
        ).toPx()
    }
    val filmstripTranslationYState = animateFloatAsState(
        targetValue = if (fineScrubbingVisible) filmstripSinkPx else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 150),
        label = "fine_scrub_filmstrip_translation_y",
    )
    val containerWidthDp = if (containerWidthPx > 0f) {
        with(density) { containerWidthPx.toDp().value }
    } else {
        LocalConfiguration.current.screenWidthDp.toFloat()
    }
    val previewAreaHeightDp = if (fineScrubbingVisible) {
        val filmstripDims = resolveFilmstripDimensions(
            containerWidthDp = containerWidthDp,
            videoshotData = videoshotData,
            videoAspectRatio = videoAspectRatio,
        )
        val chapterExtraDp = if (viewPoints.isNotEmpty()) 18.dp else 0.dp
        val minFilmstripHeight = chapterExtraDp + 28.dp + 7.dp + 3.dp + filmstripDims.stripHeightDp.dp + 4.dp
        maxOf(basePreviewAreaHeightDp, minFilmstripHeight)
    } else basePreviewAreaHeightDp
    val thumbSizeDp = if (showSeekPreview) {
        layoutPolicy.thumbDraggingSizeDp.dp
    } else {
        layoutPolicy.thumbIdleSizeDp.dp
    }
    val thumbSizePx = with(LocalDensity.current) { thumbSizeDp.toPx() }
    val trackHeightPx = with(LocalDensity.current) { layoutPolicy.trackHeightDp.dp.toPx() }

    // Seek gestures must wrap chapter + track. A track-sibling pointerInput loses DOWN to the
    // chapter clickable (full-width + 48dp min touch), which is why chapter videos cannot scrub.
    val seekGestureHost = resolveVideoProgressBarSeekGestureHost(
        hasChapterLabel = currentChapter != null
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(baseHeightDp + previewAreaHeightDp)
            .appHighFrameRateHint(active = isSeekScrubbing, reducedMotion = reducedMotion)
    ) {
        if (showSeekPreview) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(previewAreaHeightDp)
                    .graphicsLayer {
                        if (fineScrubbingVisible) {
                            translationY = filmstripTranslationYState.value
                        }
                    }
                    .padding(bottom = if (fineScrubbingVisible) 2.dp else layoutPolicy.previewBottomPaddingDp.dp),
                contentAlignment = if (fineScrubbingVisible) Alignment.BottomCenter else Alignment.BottomStart
            ) {
                ProgressSeekPreview(
                    videoshotData = videoshotData,
                    positionProvider = previewPositionProvider,
                    currentPositionProvider = { currentPositionProvider?.invoke() ?: currentPosition },
                    bufferedPositionProvider = { bufferedPositionProvider?.invoke() ?: bufferedPosition },
                    originPositionMs = dragOriginPositionMs,
                    duration = duration,
                    containerWidthPx = containerWidthPx,
                    fineScrubbingActive = fineScrubbingVisible,
                    primaryColor = primaryColor,
                    bufferedTrackColor = bufferedTrackColor,
                    inactiveTrackColor = inactiveTrackColor,
                    viewPoints = viewPoints,
                    sponsorMarkers = sponsorMarkers,
                    abLoopPointAMs = abLoopPointAMs,
                    abLoopPointBMs = abLoopPointBMs,
                    videoAspectRatio = videoAspectRatio,
                    tiltDegreesProvider = { pendulumController.tiltDegrees },
                    statusLabel = resolveProgressSeekPreviewStatusLabel(
                        isPointerHovering = isPointerHovering,
                        activeSnapLabel = activeSnapLabel,
                        isFineScrubbingActive = isFineScrubbingActive,
                        fineScrubbingAllowed = fineScrubbingAllowed,
                        showFineScrubbingGuide = showFineGuide,
                        relativeDragEnabled = scrubbingConfig.relativeDragEnabled,
                        context = lfmtProgressCtx,
                    ),
                )

            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(baseHeightDp)
                .testTag("player_progress_seek_area")
                .onSizeChanged { containerWidthPx = it.width.toFloat() }
                .pointerInput(duration, isSeekScrubbing) {
                    if (duration <= 0L) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            val isStylusOrMouse =
                                change.type == androidx.compose.ui.input.pointer.PointerType.Stylus ||
                                    change.type == androidx.compose.ui.input.pointer.PointerType.Mouse
                            val hoverAllowed = com.android.purebilibili.feature.video.annotation
                                .shouldActivatePointerHoverPreview(
                                    isStylusOrMouse = isStylusOrMouse,
                                    isSeekScrubbing = isSeekScrubbing,
                                    durationMs = duration,
                                )
                            when (event.type) {
                                androidx.compose.ui.input.pointer.PointerEventType.Enter,
                                androidx.compose.ui.input.pointer.PointerEventType.Move -> {
                                    if (hoverAllowed && !change.pressed && size.width > 0) {
                                        hoverPositionMs = resolveSeekPositionFromTouch(
                                            touchX = change.position.x,
                                            containerWidthPx = size.width.toFloat(),
                                            durationMs = duration,
                                        )
                                    } else if (change.pressed) {
                                        hoverPositionMs = -1L
                                    }
                                }
                                androidx.compose.ui.input.pointer.PointerEventType.Press,
                                androidx.compose.ui.input.pointer.PointerEventType.Exit -> {
                                    hoverPositionMs = -1L
                                }
                            }
                        }
                    }
                }
                .then(
                    if (seekGestureHost == VideoProgressBarSeekGestureHost.SharedOuterContainer) {
                        Modifier
                            .pointerInput(duration) {
                                if (duration <= 0L) return@pointerInput
                                detectTapGestures { offset ->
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
                                    currentOnSeek(targetPositionMs)
                                }
                            }
                            .pointerInput(duration, horizontalSeekOnly) {
                                if (duration <= 0L) return@pointerInput
                                var dragInProgress = false
                                try {
                                    val scrubSession = ProgressScrubSession()
                                    val enterFinePx = FINE_SCRUB_ENTER_UPWARD_DP.dp.toPx()
                                    val exitFinePx = FINE_SCRUB_EXIT_UPWARD_DP.dp.toPx()
                                    val startDrag: (Offset) -> Unit = { offset ->
                                        val originMs = (
                                            currentDisplayPositionProvider?.invoke()
                                                ?: currentPlaybackPositionProvider?.invoke()
                                                ?: currentDisplayPosition
                                            ).coerceAtLeast(0L)
                                        val startResult = scrubSession.start(
                                            originPositionMs = originMs,
                                            touchX = offset.x,
                                            touchY = offset.y,
                                            containerWidthPx = size.width.toFloat(),
                                            durationMs = duration,
                                            relativeDragEnabled = currentScrubbingConfig.relativeDragEnabled,
                                        )
                                        val nowMs = SystemClock.uptimeMillis()
                                        dragInProgress = true
                                        dragOriginPositionMs = originMs
                                        pendulumController.onDragStart(nowMs, offset)
                                        dragTargetPositionMs = startResult.targetPositionMs
                                        isFineScrubbingActive = false
                                        activeSnapLabel = null
                                        currentOnSeekStart()
                                        currentOnSeekDragStart(startResult.targetPositionMs)
                                        if (seekHapticPolicy.start(startResult.targetPositionMs, duration, nowMs)) {
                                            seekHaptic(HapticType.LIGHT)
                                        }
                                    }
                                    val updateDrag: (PointerInputChange) -> Unit = { change ->
                                        change.consume()
                                        val updateResult = scrubSession.update(
                                            touchX = change.position.x,
                                            touchY = change.position.y,
                                            containerWidthPx = size.width.toFloat(),
                                            durationMs = duration,
                                            config = currentScrubbingConfig,
                                            allowFineScrubbing = true,
                                            enterFinePx = enterFinePx,
                                            exitFinePx = exitFinePx,
                                            snapPoints = currentSnapPoints,
                                            context = lfmtProgressCtx,
                                        )
                                        isFineScrubbingActive = updateResult.fineScrubbingActive
                                        activeSnapLabel = updateResult.snapLabel
                                        pendulumController.onDragMove(change, updateResult.fineScrubbingActive)
                                        dragTargetPositionMs = updateResult.targetPositionMs
                                        currentOnSeekDragUpdate(updateResult.targetPositionMs)
                                        if (updateResult.enteredFineScrubbing || updateResult.enteredNewSnap) {
                                            seekRichHaptic(com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_SNAP)
                                        } else if (seekHapticPolicy.update(updateResult.targetPositionMs, change.uptimeMillis)) {
                                            seekAdaptiveTickHaptic()
                                        }
                                    }
                                    val endDrag: () -> Unit = {
                                        dragInProgress = false
                                        dragOriginPositionMs = -1L
                                        isFineScrubbingActive = false
                                        activeSnapLabel = null
                                        pendulumController.onDragEnd()
                                        val commitPositionMs = scrubSession.resolveCommitPositionMs()
                                        if (commitPositionMs == null) {
                                            currentOnSeekDragCancel()
                                        } else {
                                            currentOnSeek(commitPositionMs)
                                            if (scrubSession.shouldOfferFineScrubbingOnRelease() &&
                                                !currentScrubbingConfig.fineScrubbingEnabled
                                            ) {
                                                offerFineScrubbing(lfmtProgressCtx)
                                            }
                                        }
                                        seekHapticPolicy.finish()
                                    }
                                    val cancelDrag: () -> Unit = {
                                        dragInProgress = false
                                        dragOriginPositionMs = -1L
                                        isFineScrubbingActive = false
                                        activeSnapLabel = null
                                        pendulumController.onDragEnd()
                                        currentOnSeekDragCancel()
                                        seekHapticPolicy.finish()
                                    }
                                    if (horizontalSeekOnly) {
                                        // 仅在横向起拖时抢占手势（保留竖屏 Pager 上下切视频），
                                        // 起拖后监听全向位移以支持上滑展开/下滑收起精准时间轴胶片。
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                                                change.consume()
                                            } ?: return@awaitEachGesture
                                            startDrag(dragStart.position)
                                            updateDrag(dragStart)
                                            val completed = drag(dragStart.id) { change ->
                                                updateDrag(change)
                                            }
                                            if (completed) {
                                                endDrag()
                                            } else {
                                                cancelDrag()
                                            }
                                        }
                                    } else {
                                        detectDragGestures(
                                            onDragStart = startDrag,
                                            onDrag = { change, _ -> updateDrag(change) },
                                            onDragEnd = endDrag,
                                            onDragCancel = cancelDrag,
                                        )
                                    }
                                } finally {
                                    if (shouldCancelSeekDragOnPointerInputCompletion(dragInProgress)) {
                                        pendulumController.onDragEnd()
                                        currentOnSeekDragCancel()
                                        seekHapticPolicy.finish()
                                    }
                                }
                            }
                    } else {
                        Modifier
                    }
                )
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = bottomTrackAlphaState.value }
            ) {
                if (currentChapter != null) {
                    CompositionLocalProvider(
                        LocalMinimumInteractiveComponentSize provides 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .wrapContentWidth()
                                .pointerInput(currentChapter) {
                                    detectTapGestures { onChapterClick() }
                                }
                                .padding(
                                    bottom = layoutPolicy.chapterBottomPaddingDp.dp,
                                    start = layoutPolicy.chapterStartPaddingDp.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(
                                Icons.Outlined.ViewList,
                                contentDescription = "Chapter",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(layoutPolicy.chapterIconSizeDp.dp)
                            )
                            Spacer(modifier = Modifier.width(layoutPolicy.chapterSpacingDp.dp))
                            AppText(
                                text = currentChapter,
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = layoutPolicy.chapterFontSp.sp,
                                lineHeight = layoutPolicy.chapterFontSp.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(layoutPolicy.touchContainerHeightDp.dp * verticalHeightScale),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Spacer(
                        Modifier.fillMaxWidth()
                            .height(layoutPolicy.touchContainerHeightDp.dp * verticalHeightScale)
                            .drawWithCache {
                                val trackTop = ((size.height - trackHeightPx) / 2f).coerceAtLeast(0f)
                                val centerY = trackTop + trackHeightPx / 2f
                                val ridgeHeight = (size.height * 0.42f).coerceAtMost(18.dp.toPx())
                                val ridgePoints = pbpRidgeSamples.map { sample ->
                                    val intensity = when (sample.density) {
                                        PbpRidgeDensity.QUIET -> sample.intensity * 0.78f
                                        PbpRidgeDensity.NORMAL -> sample.intensity
                                        PbpRidgeDensity.HOT -> sample.intensity * 1.14f
                                    }.coerceIn(0f, 1f)
                                    Offset(size.width * sample.fraction.coerceIn(0f, 1f), centerY - ridgeHeight * intensity)
                                }
                                val ridgePath = Path().apply {
                                    moveTo(0f, centerY)
                                    ridgePoints.forEach { lineTo(it.x, it.y) }
                                    lineTo(size.width, centerY)
                                    close()
                                }
                                val ridgeLinePath = Path().apply {
                                    ridgePoints.forEachIndexed { index, point ->
                                        if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
                                    }
                                }
                                val hotSegments = (0 until (ridgePoints.size - 1).coerceAtLeast(0)).filter { index ->
                                    pbpRidgeSamples[index].density == PbpRidgeDensity.HOT ||
                                        pbpRidgeSamples[index + 1].density == PbpRidgeDensity.HOT
                                }
                                val ridgeBrush = Brush.verticalGradient(
                                    listOf(primaryColor.copy(alpha = 0.18f), primaryColor.copy(alpha = 0.03f)),
                                    startY = centerY - ridgeHeight, endY = centerY
                                )
                                val ridgeGlow = Stroke(trackHeightPx * 2.8f, cap = StrokeCap.Round)
                                val ridgeStroke = Stroke(trackHeightPx * 0.9f, cap = StrokeCap.Round)
                                val sponsorLines = resolvedSponsorMarkers.map { marker ->
                                    Triple(Offset(size.width * marker.startFraction, centerY),
                                        Offset(size.width * marker.endFraction, centerY), marker.color)
                                }
                                val chapterXs = if (duration > 0L) viewPoints.mapNotNull { point ->
                                    resolveProgressFraction(point.fromMs, duration)
                                        .takeIf { it in 0.01f..0.99f }?.let { size.width * it }
                                } else emptyList()
                                val (abStartFraction, abEndFraction) = com.android.purebilibili.feature.video.playback.policy
                                    .resolveAbLoopProgressFractions(abLoopPointAMs, abLoopPointBMs, duration)
                                val abMarkerColor = Color(0xFF4FC3F7)
                                onDrawBehind {
                                    if (ridgePoints.size >= 2 && size.width > 0f) {
                                        drawPath(ridgePath, ridgeBrush)
                                        drawPath(ridgeLinePath, primaryColor.copy(alpha = 0.14f), style = ridgeGlow)
                                        drawPath(ridgeLinePath, primaryColor.copy(alpha = 0.46f), style = ridgeStroke)
                                        hotSegments.forEach { index ->
                                            drawLine(primaryColor.copy(alpha = 0.68f), ridgePoints[index],
                                                ridgePoints[index + 1], trackHeightPx * 1.25f, StrokeCap.Round)
                                        }
                                    }
                                    drawMediaProgressTrack(
                                        progressFraction = resolveProgressFraction(activePositionProvider(), duration),
                                        bufferedFraction = resolveProgressFraction(
                                            positionMs = bufferedPositionProvider?.invoke() ?: bufferedPosition,
                                            durationMs = duration,
                                        ),
                                        trackHeightPx = trackHeightPx,
                                        activeColor = primaryColor,
                                        bufferedColor = bufferedTrackColor,
                                        inactiveColor = inactiveTrackColor,
                                        trackShape = if (glassTrackHighlight != null) GlassCapsuleShape else null,
                                    )
                                    glassTrackHighlight?.draw(this, trackHeightPx)
                                    sponsorLines.forEach { (start, end, color) ->
                                        drawLine(color, start, end, trackHeightPx, StrokeCap.Round)
                                    }
                                    if (abStartFraction != null && abEndFraction != null && abEndFraction > abStartFraction) {
                                        drawLine(
                                            color = abMarkerColor.copy(alpha = 0.85f),
                                            start = Offset(size.width * abStartFraction, centerY),
                                            end = Offset(size.width * abEndFraction, centerY),
                                            strokeWidth = trackHeightPx * 1.35f,
                                            cap = StrokeCap.Round,
                                        )
                                    }
                                    listOfNotNull(abStartFraction, abEndFraction).forEach { fraction ->
                                        val x = size.width * fraction
                                        drawLine(
                                            color = abMarkerColor,
                                            start = Offset(x, trackTop - 4f),
                                            end = Offset(x, trackTop + trackHeightPx + 4f),
                                            strokeWidth = 2.5f,
                                            cap = StrokeCap.Round,
                                        )
                                    }
                                    chapterXs.forEach { x ->
                                        drawLine(Color.White.copy(alpha = 0.85f), Offset(x, trackTop - 2f),
                                            Offset(x, trackTop + trackHeightPx + 2f),
                                            if (isSeekScrubbing) 2f else 1.5f)
                                    }
                                }
                            }
                    )

                    if (duration > 0L && containerWidthPx > 0f) {
                        val thumbOffsetProvider: () -> Int = {
                            (containerWidthPx * resolveProgressFraction(activePositionProvider(), duration) - thumbSizePx / 2f)
                                .coerceIn(0f, (containerWidthPx - thumbSizePx).coerceAtLeast(0f))
                                .roundToInt()
                        }
                        if (progressThumbPath != null) {
                            UiSkinAnimatedAsset(
                                path = progressThumbPath,
                                size = thumbSizeDp,
                                iterations = if (isSeekScrubbing) Int.MAX_VALUE else 1,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .graphicsLayer { translationX = thumbOffsetProvider().toFloat() },
                                contentDescription = null,
                            )
                        } else if (LocalPlayerControlGlassEnabled.current) {
                            if (bottomTrackVisible) PlayerControlGlassThumb(
                                size = thumbSizeDp,
                                dragging = isSeekScrubbing,
                                modifier = Modifier.align(Alignment.CenterStart)
                                    .graphicsLayer { translationX = thumbOffsetProvider().toFloat() },
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .graphicsLayer { translationX = thumbOffsetProvider().toFloat() }
                                    .size(thumbSizeDp)
                                    .background(primaryColor, CircleShape)
                            )
                        }
                    }
                }
            }
            // 子章节只接收点按，拖动仍由外层统一识别；进入精准时间轴后随底轨淡出避免双进度条视觉干扰。
            if (chapterBar != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = bottomTrackAlphaState.value },
                ) {
                    chapterBar.invoke(this)
                }
            }
        }
    }
}

@Composable
private fun ProgressSeekPreview(
    videoshotData: com.android.purebilibili.data.model.response.VideoshotData?,
    positionProvider: () -> Long,
    currentPositionProvider: () -> Long,
    bufferedPositionProvider: () -> Long = { 0L },
    originPositionMs: Long = -1L,
    duration: Long,
    containerWidthPx: Float,
    fineScrubbingActive: Boolean = false,
    primaryColor: Color = Color(0xFFFB7299),
    bufferedTrackColor: Color = Color.White.copy(alpha = 0.42f),
    inactiveTrackColor: Color = Color.White.copy(alpha = 0.24f),
    viewPoints: List<com.android.purebilibili.data.model.response.ViewPoint> = emptyList(),
    sponsorMarkers: List<SponsorProgressMarker> = emptyList(),
    abLoopPointAMs: Long? = null,
    abLoopPointBMs: Long? = null,
    videoAspectRatio: Float? = null,
    tiltDegreesProvider: () -> Float = { 0f },
    statusLabel: String? = null,
) {
    val target = positionProvider()
    val currentPosition = currentPositionProvider()
    val bufferedPosition = bufferedPositionProvider()
    val effectiveStatusLabel = resolveSponsorMarkerAtSeekPosition(
        positionMs = target,
        durationMs = duration,
        markers = sponsorMarkers,
    )?.let(::formatSponsorSeekPreviewLabel) ?: statusLabel
    val thumbCenterXPx = containerWidthPx * resolveProgressFraction(
        positionMs = target,
        durationMs = duration,
    )
    if (fineScrubbingActive) {
        SeekPreviewFilmstrip(
            videoshotData = videoshotData,
            targetPositionMs = target,
            currentPositionMs = currentPosition,
            durationMs = duration,
            statusLabel = effectiveStatusLabel,
            bufferedPositionMs = bufferedPosition,
            originPositionMs = originPositionMs,
            primaryColor = primaryColor,
            bufferedTrackColor = bufferedTrackColor,
            inactiveTrackColor = inactiveTrackColor,
            viewPoints = viewPoints,
            sponsorMarkers = sponsorMarkers,
            abLoopPointAMs = abLoopPointAMs,
            abLoopPointBMs = abLoopPointBMs,
            videoAspectRatio = videoAspectRatio,
            modifier = Modifier.testTag("player_seek_preview"),
        )
        return
    }
    val pendulumModifier = Modifier.graphicsLayer {
        val tilt = tiltDegreesProvider()
        if (abs(tilt) > 0.01f) {
            transformOrigin = TransformOrigin(0.5f, 1f)
            rotationZ = tilt
        }
    }
    // 与竖屏 PortraitProgressBar 一致：预览跟随拖动 thumb；宽度未测量时回退居中。
    val placement = if (containerWidthPx > 0f) {
        SeekPreviewBubblePlacement.Anchored
    } else {
        SeekPreviewBubblePlacement.Centered
    }
    if (videoshotData != null && videoshotData.isValid) {
        SeekPreviewBubble(videoshotData = videoshotData, targetPositionMs = target,
            currentPositionMs = currentPosition, durationMs = duration, offsetX = thumbCenterXPx,
            containerWidth = containerWidthPx, placement = placement,
            statusLabel = effectiveStatusLabel,
            modifier = pendulumModifier.testTag("player_seek_preview"))
    } else {
        SeekPreviewBubbleSimple(targetPositionMs = target, currentPositionMs = currentPosition,
            offsetX = thumbCenterXPx, containerWidth = containerWidthPx, placement = placement,
            statusLabel = effectiveStatusLabel,
            modifier = pendulumModifier.testTag("player_seek_preview"))
    }
}
