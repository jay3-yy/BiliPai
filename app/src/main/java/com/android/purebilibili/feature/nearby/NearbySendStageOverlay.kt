package com.android.purebilibili.feature.nearby

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppPopupSurface
import com.android.purebilibili.core.ui.AppPopupSurfaceType
import com.android.purebilibili.core.ui.AppRichHapticPattern
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import com.android.purebilibili.core.ui.rememberRichHapticFeedback
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

private val NearbyButtonLaunchEasing = CubicBezierEasing(0.32f, 0f, 0.18f, 1f)
private const val BUTTON_PREP_SPLIT = 0.22f

internal data class NearbyStageLaunchFrame(
    val translationYPx: Float,
    val scale: Float,
    val alpha: Float,
    val rotationXDeg: Float,
    val blurFraction: Float,
    val scrimAlpha: Float,
    val backdropBlurFraction: Float,
    val ambientGlowAlpha: Float,
    val haloProgress: Float,
    val haloAlpha: Float,
    val targetPillImpactScale: Float,
)

private fun easeOutCubicLocal(t: Float): Float {
    val inv = 1f - t.coerceIn(0f, 1f)
    return 1f - inv * inv * inv
}

/**
 * 双曲橡皮筋阻尼：未超过柔和区（62% 限幅）时 1:1 线性跟手，越接近极限阻力越强，消除硬截断撞墙感。
 */
internal fun applyNearbyRubberBand(rawOffsetPx: Float, limitPx: Float): Float {
    val maxLimit = abs(limitPx)
    if (maxLimit <= 0f) return 0f
    val absRaw = abs(rawOffsetPx)
    val softZone = maxLimit * 0.62f
    if (absRaw <= softZone) return rawOffsetPx
    val excess = absRaw - softZone
    val remaining = maxLimit - softZone
    val damped = softZone + remaining * (1f - 1f / (1f + excess / remaining))
    return damped * sign(rawOffsetPx)
}

/** 同时支持「位移过阈值」与「向上快速一甩（flick）」触发发送。 */
internal fun shouldTriggerNearbyFlingSend(
    dragYPx: Float,
    velocityYPxPerSec: Float,
    distanceThresholdPx: Float,
    velocityThresholdPxPerSec: Float,
    minFlingDistancePx: Float,
): Boolean {
    if (dragYPx <= -distanceThresholdPx) return true
    return dragYPx <= -minFlingDistancePx && velocityYPxPerSec <= -velocityThresholdPxPerSec
}

/** 甩出速度越快，起飞收束时长越短（210..310ms）；按钮触发含蓄力聚焦 + 抛射（360ms）。 */
internal fun resolveNearbyLaunchDurationMs(
    velocityYPxPerSec: Float,
    fromButton: Boolean,
): Int {
    if (fromButton) return 360
    val speed = abs(velocityYPxPerSec).coerceIn(0f, 3600f)
    val factor = (speed / 3600f).coerceIn(0f, 1f)
    return (300f - 90f * factor).roundToInt().coerceIn(210, 310)
}

/**
 * 从当前位置无缝起飞到顶边目标设备胶囊的逐帧计算（由外层线性时间轴 `LinearEasing` 驱动）：
 * - 手势甩出（`fromButton = false`）：复用 [AppMotionEasing.EmphasizedEnter] 强调初速度衔接，无双重缓动失真；
 * - 按钮触发（`fromButton = true`）：前 22% 柔和上浮聚焦蓄力，后 78% 无缝衔接加速抛射，零跳帧停顿；
 * - 尾段触发顶部目标设备胶囊的「吸入微压」物理回弹（[targetPillImpactScale]），
 *   同时背后页面高斯模糊与中央封面光晕平滑消散。
 */
internal fun resolveNearbyStageLaunchFrame(
    launchProgress: Float,
    startY: Float,
    startScale: Float,
    targetY: Float,
    reduceMotion: Boolean,
    startRotationXDeg: Float = 0f,
    fromButton: Boolean = false,
    buttonLiftPx: Float = 28f,
): NearbyStageLaunchFrame {
    val p = launchProgress.coerceIn(0f, 1f)
    if (reduceMotion) {
        return NearbyStageLaunchFrame(
            translationYPx = 0f,
            scale = 1f,
            alpha = 1f - p,
            rotationXDeg = 0f,
            blurFraction = 0f,
            scrimAlpha = 0.45f * (1f - p),
            backdropBlurFraction = 0f,
            ambientGlowAlpha = 0f,
            haloProgress = 0f,
            haloAlpha = 0f,
            targetPillImpactScale = 1f,
        )
    }

    if (fromButton) {
        val liftPeakY = startY - buttonLiftPx
        val liftPeakScale = startScale + 0.035f
        val liftPeakRot = startRotationXDeg + 3f
        if (p <= BUTTON_PREP_SPLIT) {
            val t = easeOutCubicLocal(p / BUTTON_PREP_SPLIT)
            return NearbyStageLaunchFrame(
                translationYPx = startY + (liftPeakY - startY) * t,
                scale = startScale + (liftPeakScale - startScale) * t,
                alpha = 1f,
                rotationXDeg = startRotationXDeg + (liftPeakRot - startRotationXDeg) * t,
                blurFraction = 0f,
                scrimAlpha = 0.54f,
                backdropBlurFraction = 1f,
                ambientGlowAlpha = 0.72f + 0.06f * t,
                haloProgress = 0.16f * t,
                haloAlpha = 0.28f * t,
                targetPillImpactScale = 1f,
            )
        }
        val flightP = ((p - BUTTON_PREP_SPLIT) / (1f - BUTTON_PREP_SPLIT)).coerceIn(0f, 1f)
        val eased = NearbyButtonLaunchEasing.transform(flightP)
        val y = liftPeakY * (1f - eased) + targetY * eased
        val scale = liftPeakScale * (1f - eased) + 0.24f * eased
        val rotationX = liftPeakRot * (1f - eased) + 16f * eased
        val alpha = (1f - ((flightP - 0.52f).coerceAtLeast(0f) / 0.48f)).coerceIn(0f, 1f)
        val blur = (eased * 0.90f).coerceIn(0f, 1f)
        val scrim = 0.54f * (1f - eased)
        val backdropBlur = (1f - eased).coerceIn(0f, 1f)
        val ambientGlow = 0.78f * (1f - eased)
        val haloProgress = (0.16f + 0.84f * eased).coerceIn(0f, 1f)
        val haloAlpha = nearbyFlightEnvelope(flightP) * 0.88f
        val impactWindow = ((flightP - 0.52f) / 0.42f).coerceIn(0f, 1f)
        val impactScale = 1f - 0.07f * sin(PI.toFloat() * impactWindow).coerceAtLeast(0f)
        return NearbyStageLaunchFrame(
            translationYPx = y,
            scale = scale,
            alpha = alpha,
            rotationXDeg = rotationX,
            blurFraction = blur,
            scrimAlpha = scrim,
            backdropBlurFraction = backdropBlur,
            ambientGlowAlpha = ambientGlow,
            haloProgress = haloProgress,
            haloAlpha = haloAlpha,
            targetPillImpactScale = impactScale,
        )
    }

    val eased = AppMotionEasing.EmphasizedEnter.transform(p)
    val y = startY * (1f - eased) + targetY * eased
    val scale = startScale * (1f - eased) + 0.24f * eased
    val rotationX = startRotationXDeg * (1f - eased) + 16f * eased
    val alpha = (1f - ((p - 0.52f).coerceAtLeast(0f) / 0.48f)).coerceIn(0f, 1f)
    val blur = (eased * 0.90f).coerceIn(0f, 1f)
    val scrim = 0.54f * (1f - eased)
    val backdropBlur = (1f - eased).coerceIn(0f, 1f)
    val ambientGlow = 0.72f * (1f - eased)
    val haloAlpha = nearbyFlightEnvelope(p) * 0.88f
    val impactWindow = ((p - 0.52f) / 0.42f).coerceIn(0f, 1f)
    val impactScale = 1f - 0.07f * sin(PI.toFloat() * impactWindow).coerceAtLeast(0f)
    return NearbyStageLaunchFrame(
        translationYPx = y,
        scale = scale,
        alpha = alpha,
        rotationXDeg = rotationX,
        blurFraction = blur,
        scrimAlpha = scrim,
        backdropBlurFraction = backdropBlur,
        ambientGlowAlpha = ambientGlow,
        haloProgress = eased,
        haloAlpha = haloAlpha,
        targetPillImpactScale = impactScale,
    )
}

/**
 * 全屏中央大视频卡片流转舞台：
 * - 严格按 [resolveNearbyPopupGlassEnabled] 隔离弹窗液态玻璃；
 * - 竖屏流式排版 + 手机横屏/紧凑高度左右双栏自适应，避免卡片与顶部胶囊重叠；
 * - 拖拽手势监听挂在外层静止槽位，同步更新状态零每帧协程分配；
 * - 抛飞完成时顶边目标胶囊原地保留并平滑承接给顶部传输进度胶囊。
 */
@Composable
internal fun NearbySendStageOverlay(
    peer: NearbyPeer,
    video: NearbyVideo,
    canSwitchDevice: Boolean,
    onBindBackdropBlurProvider: ((() -> Float)?) -> Unit,
    onSwitchDevice: () -> Unit,
    onConfirmSend: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberSystemReduceMotion()
    val glassEnabled = resolveNearbyPopupGlassEnabled(LocalAppThemeConfig.current)
    val blurEnabled = !reduceMotion && !isLowBlurBudgetForced()
    val haptic = rememberAppHapticFeedback(AppHapticScene.CONTROLS)
    val launchRichHaptic = rememberRichHapticFeedback(AppHapticScene.NAVIGATION)
    val hapticEnabled = LocalAppThemeConfig.current.hapticFeedbackEnabled
    val accent = AppContentColors.accent()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val stageBackdropSource = if (glassEnabled && blurEnabled) {
        rememberChromeBackdropSource()
    } else null
    val stageBackdrop = stageBackdropSource?.takeIf { it.isReady }?.backdrop

    val reveal = remember(peer.pin, video.contentKey) { Animatable(0f) }
    val dragY = remember(peer.pin, video.contentKey) { Animatable(0f) }
    val launchProgress = remember(peer.pin, video.contentKey) { Animatable(0f) }

    var dragging by remember(peer.pin, video.contentKey) { mutableStateOf(false) }
    var activeDragY by remember(peer.pin, video.contentKey) { mutableFloatStateOf(0f) }
    var armedToSend by remember(peer.pin, video.contentKey) { mutableStateOf(false) }
    var launching by remember(peer.pin, video.contentKey) { mutableStateOf(false) }
    var launchFromButton by remember(peer.pin, video.contentKey) { mutableStateOf(false) }
    var launchStartY by remember(peer.pin, video.contentKey) { mutableFloatStateOf(0f) }
    var launchStartScale by remember(peer.pin, video.contentKey) { mutableFloatStateOf(1f) }
    var launchStartRotationX by remember(peer.pin, video.contentKey) { mutableFloatStateOf(0f) }

    fun currentDragY(): Float = if (dragging) activeDragY else dragY.value

    val latestConfirmSend by rememberUpdatedState(onConfirmSend)
    val latestCancel by rememberUpdatedState(onCancel)
    val latestBindBlur by rememberUpdatedState(onBindBackdropBlurProvider)

    LaunchedEffect(peer.pin, video.contentKey, reduceMotion) {
        if (reduceMotion) {
            reveal.snapTo(1f)
        } else {
            reveal.animateTo(
                1f,
                spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    val dismissWithAnim: () -> Unit = {
        if (!launching) {
            scope.launch {
                if (!reduceMotion) {
                    reveal.animateTo(0f, continuityTween(180))
                }
                latestCancel()
            }
        }
    }

    BackHandler(enabled = !launching) { dismissWithAnim() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val layoutMode = resolveNearbyStageLayoutMode(maxWidth.value, maxHeight.value)
        val isLandscapeSplit = layoutMode == NearbyStageLayoutMode.LANDSCAPE_SPLIT
        val sendThresholdPx = minOf(with(density) { 98.dp.toPx() }, constraints.maxHeight * 0.16f)
        val minFlingDistancePx = with(density) { 28.dp.toPx() }
        val flingVelocityThresholdPx = with(density) { 750.dp.toPx() }
        val cancelThresholdPx = with(density) { 78.dp.toPx() }
        val targetTopY = -(constraints.maxHeight * 0.43f).coerceAtLeast(180f)
        val buttonLiftPx = with(density) { 14.dp.toPx() }
        val cardOpticalLiftPx = with(density) { (if (isLandscapeSplit) 0.dp else 28.dp).toPx() }

        fun currentLaunchFrame(): NearbyStageLaunchFrame = resolveNearbyStageLaunchFrame(
            launchProgress = launchProgress.value,
            startY = launchStartY,
            startScale = launchStartScale,
            targetY = targetTopY,
            reduceMotion = reduceMotion,
            startRotationXDeg = launchStartRotationX,
            fromButton = launchFromButton,
            buttonLiftPx = buttonLiftPx,
        )

        DisposableEffect(peer.pin, video.contentKey, targetTopY, cancelThresholdPx, reduceMotion) {
            latestBindBlur {
                if (reduceMotion) 0f
                else if (launching) {
                    currentLaunchFrame().backdropBlurFraction
                } else {
                    val downFade = (currentDragY() / (cancelThresholdPx * 2.2f)).coerceIn(0f, 0.45f)
                    (reveal.value * (1f - downFade)).coerceIn(0f, 1f)
                }
            }
            onDispose { latestBindBlur(null) }
        }

        fun triggerLaunch(
            fromY: Float,
            fromScale: Float,
            fromRotationX: Float,
            fromButton: Boolean,
            velocityYPxPerSec: Float = 0f,
        ) {
            if (launching) return
            launching = true
            dragging = false
            armedToSend = true
            launchFromButton = fromButton
            launchStartY = fromY
            launchStartScale = fromScale
            launchStartRotationX = fromRotationX
            if (hapticEnabled) launchRichHaptic(AppRichHapticPattern.GLASS_SNAP)
            scope.launch {
                val durationMs = if (reduceMotion) 140 else resolveNearbyLaunchDurationMs(velocityYPxPerSec, fromButton)
                launchProgress.animateTo(1f, tween(durationMs, easing = LinearEasing))
                latestConfirmSend()
            }
        }

        // 1. 全屏底层背景（暗角 + 封面光晕共同作为 stageBackdropSource 采样源，确保顶边胶囊与底部操作均落在采样区内）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(stageBackdropSource?.modifier ?: Modifier),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (launching) {
                            currentLaunchFrame().scrimAlpha
                        } else {
                            val downFade = (currentDragY() / (cancelThresholdPx * 2.2f)).coerceIn(0f, 0.45f)
                            0.54f * (reveal.value * (1f - downFade)).coerceIn(0f, 1f)
                        }
                    }
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = !launching,
                        onClick = dismissWithAnim,
                    ),
            )

            NearbyAmbientCoverGlow(
                coverUrl = video.cover,
                accent = accent,
                blurEnabled = blurEnabled,
                alphaProvider = {
                    if (launching) {
                        currentLaunchFrame().ambientGlowAlpha
                    } else {
                        val downFade = (currentDragY() / (cancelThresholdPx * 2f)).coerceIn(0f, 0.6f)
                        val armBoost = if (armedToSend) 0.14f else 0f
                        ((0.62f + armBoost) * reveal.value * (1f - downFade)).coerceIn(0f, 0.80f)
                    }
                },
                translationYProvider = {
                    val baseY = if (launching) currentLaunchFrame().translationYPx else currentDragY()
                    baseY - cardOpticalLiftPx
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .requiredSize(width = 560.dp, height = 460.dp),
            )
        }

        val targetArmedScale by animateFloatAsState(
            targetValue = if (armedToSend) 1.06f else 1f,
            animationSpec = spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMedium),
            label = "nearbyTargetPillScale",
        )
        val targetBorderColor by animateColorAsState(
            targetValue = if (armedToSend) accent else Color.White.copy(alpha = if (glassEnabled) 0.24f else 0.18f),
            animationSpec = continuityTween(if (reduceMotion) 0 else 160),
            label = "nearbyTargetPillBorder",
        )

        val pillSlot: @Composable (Modifier) -> Unit = { pillModifier ->
            NearbySendTargetPill(
                peer = peer,
                canSwitchDevice = canSwitchDevice,
                armedToSend = armedToSend,
                launching = launching,
                glassEnabled = glassEnabled,
                stageBackdrop = stageBackdrop,
                borderColor = targetBorderColor,
                accent = accent,
                onSwitchDevice = onSwitchDevice,
                modifier = pillModifier.graphicsLayer {
                    val launchFrame = if (launching) currentLaunchFrame() else null
                    // 竖屏抛飞时顶部胶囊保持在顶边并做吸入微压，随后原地切交顶部传输进度条，消除“消失→重现”断档。
                    val baseAlpha = when {
                        launching && isLandscapeSplit -> (1f - ((launchProgress.value - 0.72f).coerceAtLeast(0f) / 0.28f)).coerceIn(0f, 1f)
                        launching -> 1f
                        else -> reveal.value
                    }
                    val combinedScale = targetArmedScale * (launchFrame?.targetPillImpactScale ?: 1f)
                    alpha = baseAlpha
                    scaleX = combinedScale
                    scaleY = combinedScale
                    translationY = if (reduceMotion) 0f else (1f - reveal.value) * -28f
                },
            )
        }

        val cardSlot: @Composable (Modifier) -> Unit = { cardContainerModifier ->
            // 将手势监听挂在静止的外层槽位容器，避免卡片自身平移/缩放干扰 VelocityTracker 测速。
            Box(
                modifier = cardContainerModifier
                    .aspectRatio(16f / 9f)
                    .pointerInput(peer.pin, video.contentKey, launching, reduceMotion, hapticEnabled) {
                        if (launching) return@pointerInput
                        val velocityTracker = VelocityTracker()
                        var rawDrag = 0f
                        detectVerticalDragGestures(
                            onDragStart = {
                                velocityTracker.resetTracking()
                                rawDrag = currentDragY()
                                activeDragY = rawDrag
                                dragging = true
                            },
                            onDragCancel = {
                                dragging = false
                                armedToSend = false
                                rawDrag = 0f
                                val releaseY = activeDragY
                                scope.launch {
                                    dragY.snapTo(releaseY)
                                    if (reduceMotion) dragY.snapTo(0f)
                                    else dragY.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            },
                            onDragEnd = {
                                val currentY = activeDragY
                                val velocityY = velocityTracker.calculateVelocity().y
                                dragging = false
                                val shouldSend = shouldTriggerNearbyFlingSend(
                                    dragYPx = currentY,
                                    velocityYPxPerSec = velocityY,
                                    distanceThresholdPx = sendThresholdPx,
                                    velocityThresholdPxPerSec = flingVelocityThresholdPx,
                                    minFlingDistancePx = minFlingDistancePx,
                                )
                                val shouldCancel = currentY >= cancelThresholdPx ||
                                    (currentY >= minFlingDistancePx && velocityY >= flingVelocityThresholdPx)
                                rawDrag = 0f
                                when {
                                    shouldSend -> {
                                        val upRatio = (-currentY / (sendThresholdPx * 2.4f)).coerceIn(0f, 1f)
                                        val currentScale = 1f - upRatio * 0.22f
                                        val currentRotationX = if (reduceMotion) 0f else upRatio * 7f
                                        triggerLaunch(
                                            fromY = currentY,
                                            fromScale = currentScale,
                                            fromRotationX = currentRotationX,
                                            fromButton = false,
                                            velocityYPxPerSec = velocityY,
                                        )
                                    }
                                    shouldCancel -> {
                                        armedToSend = false
                                        scope.launch { dragY.snapTo(currentY) }
                                        dismissWithAnim()
                                    }
                                    else -> {
                                        armedToSend = false
                                        scope.launch {
                                            dragY.snapTo(currentY)
                                            if (reduceMotion) dragY.snapTo(0f)
                                            else dragY.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
                                            )
                                        }
                                    }
                                }
                            },
                        ) { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            rawDrag += dragAmount
                            val damped = if (rawDrag < 0f) {
                                applyNearbyRubberBand(rawDrag, abs(targetTopY) * 0.85f)
                            } else {
                                applyNearbyRubberBand(rawDrag, cancelThresholdPx * 1.45f)
                            }
                            val nowArmed = damped <= -sendThresholdPx
                            if (nowArmed != armedToSend) {
                                armedToSend = nowArmed
                                if (nowArmed && hapticEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            activeDragY = damped
                        }
                    },
            ) {
                NearbySendCardBody(
                    video = video,
                    armedToSend = armedToSend,
                    launching = launching,
                    glassEnabled = glassEnabled,
                    blurEnabled = blurEnabled,
                    reduceMotion = reduceMotion,
                    accent = accent,
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            cameraDistance = 14f * density.density
                            if (launching) {
                                val frame = currentLaunchFrame()
                                translationY = frame.translationYPx
                                scaleX = frame.scale
                                scaleY = frame.scale
                                rotationX = frame.rotationXDeg
                                alpha = frame.alpha
                            } else {
                                val dy = currentDragY()
                                val upRatio = (-dy / (sendThresholdPx * 2.4f)).coerceIn(0f, 1f)
                                val downRatio = (dy / (cancelThresholdPx * 2.2f)).coerceIn(0f, 1f)
                                val revealScale = if (reduceMotion) 1f else 0.88f + 0.12f * reveal.value
                                val dragScale = if (dy < 0f) 1f - upRatio * 0.22f else 1f - downRatio * 0.08f
                                translationY = dy
                                scaleX = revealScale * dragScale
                                scaleY = scaleX
                                rotationX = if (reduceMotion) 0f else if (dy < 0f) upRatio * 7f else -downRatio * 4f
                                alpha = (reveal.value * (1f - downRatio * 0.45f)).coerceIn(0f, 1f)
                            }
                        }
                        .then(
                            if (reduceMotion) Modifier else Modifier.nearbyCleanPulseRing(
                                haloProgressProvider = {
                                    if (launching) currentLaunchFrame().haloProgress
                                    else (-currentDragY() / (sendThresholdPx * 1.3f)).coerceIn(0f, 1f)
                                },
                                haloAlphaProvider = {
                                    if (launching) currentLaunchFrame().haloAlpha
                                    else {
                                        val r = (-currentDragY() / sendThresholdPx).coerceIn(0f, 1f)
                                        if (r < 0.10f) 0f else r * 0.86f
                                    }
                                },
                                accent = accent,
                                highlight = Color.White,
                                glassEnabled = glassEnabled,
                                cornerRadiusDp = 24.dp,
                            )
                        ),
                    blurFractionProvider = {
                        if (launching) currentLaunchFrame().blurFraction else 0f
                    },
                )
            }
        }

        val actionBarSlot: @Composable (Modifier) -> Unit = { barModifier ->
            NearbySendActionBar(
                launching = launching,
                stageBackdrop = stageBackdrop,
                onCancel = dismissWithAnim,
                onSendNow = {
                    triggerLaunch(fromY = 0f, fromScale = 1f, fromRotationX = 0f, fromButton = true)
                },
                modifier = barModifier.graphicsLayer {
                    val dragFade = (abs(currentDragY()) / sendThresholdPx).coerceIn(0f, 1f)
                    alpha = if (launching) {
                        (1f - launchProgress.value * 2.6f).coerceIn(0f, 1f)
                    } else {
                        (reveal.value * (1f - dragFade * 0.72f)).coerceIn(0f, 1f)
                    }
                    translationY = if (reduceMotion) 0f else (1f - reveal.value) * 24f
                },
            )
        }

        // 2. 响应式前景布局：横屏左右双栏，竖屏流式安全区排版，确保零重叠与完整可触达
        if (isLandscapeSplit) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.18f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    cardSlot(
                        Modifier
                            .widthIn(max = 420.dp)
                            .heightIn(max = 260.dp)
                            .fillMaxWidth()
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(0.88f)
                        .widthIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    pillSlot(Modifier.fillMaxWidth())
                    actionBarSlot(Modifier.fillMaxWidth())
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                pillSlot(Modifier.widthIn(max = 400.dp))
                Spacer(Modifier.weight(1f))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    cardSlot(
                        Modifier
                            .widthIn(max = 430.dp)
                            .fillMaxWidth()
                    )
                    actionBarSlot(
                        Modifier
                            .widthIn(max = 320.dp)
                            .fillMaxWidth()
                    )
                }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NearbySendTargetPill(
    peer: NearbyPeer,
    canSwitchDevice: Boolean,
    armedToSend: Boolean,
    launching: Boolean,
    glassEnabled: Boolean,
    stageBackdrop: Backdrop?,
    borderColor: Color,
    accent: Color,
    onSwitchDevice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetPillShape = RoundedCornerShape(999.dp)
    val topPillContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(
                start = 14.dp,
                end = 6.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (armedToSend) accent else accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    imageVector = nearbyDeviceIcon(peer.formFactor),
                    contentDescription = null,
                    tint = if (armedToSend) AppContentColors.onAccent() else accent,
                    modifier = Modifier.size(17.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                AppText(
                    text = "${stringResource(R.string.w15_nb_to_peer_prefix)}${peer.name}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (glassEnabled) Color.White else AppContentColors.primaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AppText(
                    text = when {
                        launching -> stringResource(R.string.w15_nb_sending_handoff)
                        armedToSend -> stringResource(R.string.w15_nb_release_to_send)
                        else -> stringResource(R.string.w15_nb_drag_up_hint_fmt, peer.formFactor.label)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (armedToSend) accent else if (glassEnabled) Color.White.copy(alpha = 0.72f) else AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!launching) {
                AppTextButton(onClick = onSwitchDevice) {
                    AppText(
                        text = stringResource(if (canSwitchDevice) R.string.w15_switch else R.string.w15_device),
                        color = if (glassEnabled) Color.White else Color.Unspecified,
                    )
                }
            }
        }
    }
    Box(modifier = modifier) {
        if (glassEnabled) {
            NearbyGlassPill(
                nativeContainerColor = AppSurfaceTokens.surfaceContainerHigh(),
                backdrop = stageBackdrop,
                shape = targetPillShape,
                glassContainerColor = Color.Black.copy(alpha = 0.34f),
                borderColor = borderColor,
                borderWidth = if (armedToSend) 1.5.dp else 0.8.dp,
                blurRadius = 18.dp,
            ) { topPillContent() }
        } else {
            AppPopupSurface(
                type = AppPopupSurfaceType.MENU,
                shape = targetPillShape,
                containerColor = AppSurfaceTokens.surfaceContainerHigh(),
                tonalElevation = 4.dp,
                modifier = Modifier.border(if (armedToSend) 1.5.dp else 1.dp, borderColor, targetPillShape),
            ) { topPillContent() }
        }
    }
}

@Composable
private fun NearbySendCardBody(
    video: NearbyVideo,
    armedToSend: Boolean,
    launching: Boolean,
    glassEnabled: Boolean,
    blurEnabled: Boolean,
    reduceMotion: Boolean,
    accent: Color,
    blurFractionProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .shadow(
                elevation = 24.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .nearbyFlightBlur(
                blurFractionProvider = blurFractionProvider,
                enabled = blurEnabled && !reduceMotion,
                maxBlurDp = 10.dp,
            )
            .clip(cardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = if (armedToSend) 1.5.dp else 1.dp,
                color = if (armedToSend) accent.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.28f),
                shape = cardShape,
            ),
    ) {
        // 抛飞期间停用卡片内部实时 Backdrop 录制，减少运动帧合成开销。
        val cardBackdropSource = if (glassEnabled && blurEnabled && !launching) {
            rememberChromeBackdropSource()
        } else null
        val cardBackdrop = cardBackdropSource?.takeIf { it.isReady }?.backdrop
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(cardBackdropSource?.modifier ?: Modifier),
        ) {
            if (video.cover.isNotBlank()) {
                PageAwareAsyncImage(
                    model = video.cover,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = 0.24f),
                            0.34f to Color.Black.copy(alpha = 0.04f),
                            0.66f to Color.Black.copy(alpha = 0.36f),
                            1.00f to Color.Black.copy(alpha = 0.86f),
                        )
                    )
            )
        }

        NearbyGlassPill(
            nativeContainerColor = Color.Black.copy(alpha = 0.56f),
            backdrop = cardBackdrop,
            glassContainerColor = Color.Black.copy(alpha = 0.28f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                AppIcon(
                    imageVector = nearbyMediaIcon(video),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
                val tagText = if (video.isLive) {
                    video.mediaTypeLabel
                } else {
                    val speedPart = if (video.speed != 1f) " · ${video.speed}x" else ""
                    val queuePart = video.queue?.items?.size?.takeIf { it > 1 }?.let { stringResource(R.string.w15_nb_queue_eps_fmt, it) }.orEmpty()
                    "${video.mediaTypeLabel} · ${formatNearbyDuration(video.positionMs)}$speedPart$queuePart"
                }
                AppText(
                    text = tagText,
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        NearbyGlassPill(
            nativeContainerColor = if (armedToSend) accent else Color.Black.copy(alpha = 0.56f),
            backdrop = cardBackdrop,
            glassContainerColor = if (armedToSend) accent.copy(alpha = 0.78f) else Color.Black.copy(alpha = 0.28f),
            borderColor = if (armedToSend) Color.White.copy(alpha = 0.42f) else null,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AppIcon(
                    imageVector = Icons.Outlined.ArrowUpward,
                    contentDescription = null,
                    tint = if (armedToSend) AppContentColors.onAccent() else Color.White,
                    modifier = Modifier.size(13.dp),
                )
                AppText(
                    text = stringResource(if (armedToSend) R.string.w15_nb_release_short else R.string.w15_nb_swipe_up_short),
                    color = if (armedToSend) AppContentColors.onAccent() else Color.White,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (armedToSend) FontWeight.SemiBold else FontWeight.Medium
                    ),
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppText(
                text = video.title.ifBlank { video.mediaTypeLabel },
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            val prefSummary = formatNearbyPreferenceSummary(video)
            val subtitle = listOfNotNull(
                if (video.isLive && video.uname.isNotBlank()) stringResource(R.string.w15_nb_host_fmt, video.uname) else null,
                prefSummary.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (subtitle.isNotBlank()) {
                AppText(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun NearbySendActionBar(
    launching: Boolean,
    stageBackdrop: Backdrop?,
    onCancel: () -> Unit,
    onSendNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NearbyGlassPill(
            nativeContainerColor = Color.White.copy(alpha = 0.16f),
            backdrop = stageBackdrop,
            glassContainerColor = Color.White.copy(alpha = 0.14f),
            modifier = Modifier.size(48.dp),
        ) {
            AppIconButton(
                onClick = onCancel,
                enabled = !launching,
                modifier = Modifier.matchParentSize(),
            ) {
                AppIcon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.w15_nb_cancel_handoff_cd),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        AppPrimaryButton(
            text = stringResource(R.string.w15_nb_send_now),
            onClick = onSendNow,
            enabled = !launching,
            leadingIcon = Icons.Outlined.SwapHoriz,
            modifier = Modifier.weight(1f),
        )
    }
}
