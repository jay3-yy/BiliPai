package com.android.purebilibili.feature.nearby

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Subtitles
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
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlin.math.abs

private enum class NearbyReceiveStageExit { None, Accepting, Rejecting }

/** 接收舞台仅支持「上滑推回」触发拒绝，避免用户下滑时反向朝顶边飞走造成方向歧义。 */
internal fun shouldTriggerNearbyReceiveReject(
    dragYPx: Float,
    velocityYPxPerSec: Float,
    distanceThresholdPx: Float,
    velocityThresholdPxPerSec: Float,
    minFlingDistancePx: Float,
): Boolean {
    if (dragYPx <= -distanceThresholdPx) return true
    return dragYPx <= -minFlingDistancePx && velocityYPxPerSec <= -velocityThresholdPxPerSec
}

/**
 * 接收端对称舞台（与发送端 [NearbySendStageOverlay] 形成「上抛 ↔ 下落」空间联动）：
 * - 收到接力推送时，大视频卡片从屏幕正上方自然下落、由前倾回正并由微模糊变锐利；
 * - 点击大卡片或底部「继续播放」：圆角内裁切按压回弹并原地轻盈消散，无缝进入播放；
 * - 上滑卡片退回（伴随 `armedToReject` 提示与轻触觉）/ 点取消 / 点空白 / 返回键：卡片优雅退回上方并拒绝本次接力；
 * - 手机横屏 / 紧凑高度自动切换左右分栏，严格以 [resolveNearbyPopupGlassEnabled] 隔离弹窗液态玻璃。
 */
@Composable
internal fun NearbyReceiveStageOverlay(
    request: NearbyIncoming,
    localDanmakuEnabled: Boolean?,
    onBindBackdropBlurProvider: ((() -> Float)?) -> Unit,
    onAccept: (syncDanmaku: Boolean, openAsAudioOnly: Boolean) -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberSystemReduceMotion()
    val glassEnabled = resolveNearbyPopupGlassEnabled(LocalAppThemeConfig.current)
    val blurEnabled = !reduceMotion && !isLowBlurBudgetForced()
    val stageBackdropSource = if (glassEnabled && blurEnabled) {
        rememberChromeBackdropSource()
    } else null
    val stageBackdrop = stageBackdropSource?.takeIf { it.isReady }?.backdrop
    val haptic = rememberAppHapticFeedback(AppHapticScene.CONTROLS)
    val hapticEnabled = LocalAppThemeConfig.current.hapticFeedbackEnabled
    val accent = AppContentColors.accent()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val dropProgress = remember(request.id) { Animatable(0f) }
    val dragY = remember(request.id) { Animatable(0f) }
    val exitProgress = remember(request.id) { Animatable(0f) }
    var dragging by remember(request.id) { mutableStateOf(false) }
    var activeDragY by remember(request.id) { mutableFloatStateOf(0f) }
    var armedToReject by remember(request.id) { mutableStateOf(false) }
    var exitMode by remember(request.id) { mutableStateOf(NearbyReceiveStageExit.None) }
    var syncDanmakuOnAccept by remember(request.id) { mutableStateOf(false) }
    var openAsAudioOnly by remember(request.id) { mutableStateOf(request.video.isVideo && request.video.audioOnly) }

    fun currentDragY(): Float = if (dragging) activeDragY else dragY.value

    val latestAccept by rememberUpdatedState(onAccept)
    val latestReject by rememberUpdatedState(onReject)
    val latestBindBlur by rememberUpdatedState(onBindBackdropBlurProvider)

    LaunchedEffect(request.id, reduceMotion) {
        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        if (reduceMotion) {
            dropProgress.snapTo(1f)
        } else {
            dropProgress.animateTo(
                1f,
                spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
    }

    fun triggerAccept() {
        if (exitMode != NearbyReceiveStageExit.None) return
        exitMode = NearbyReceiveStageExit.Accepting
        dragging = false
        armedToReject = false
        val shouldSyncDanmaku = syncDanmakuOnAccept && !openAsAudioOnly
        val targetAudioOnly = request.video.isVideo && openAsAudioOnly
        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        scope.launch {
            if (!reduceMotion) {
                exitProgress.animateTo(1f, continuityTween(210))
            }
            latestAccept(shouldSyncDanmaku, targetAudioOnly)
        }
    }

    fun triggerReject(fromY: Float = currentDragY()) {
        if (exitMode != NearbyReceiveStageExit.None) return
        exitMode = NearbyReceiveStageExit.Rejecting
        dragging = false
        armedToReject = false
        scope.launch {
            dragY.snapTo(fromY)
            if (!reduceMotion) {
                exitProgress.animateTo(1f, continuityTween(220))
            }
            latestReject()
        }
    }

    BackHandler(enabled = exitMode == NearbyReceiveStageExit.None) { triggerReject() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val layoutMode = resolveNearbyStageLayoutMode(maxWidth.value, maxHeight.value)
        val isLandscapeSplit = layoutMode == NearbyStageLayoutMode.LANDSCAPE_SPLIT
        val dropStartY = -(constraints.maxHeight * 0.46f).coerceAtLeast(220f)
        val rejectThresholdPx = with(density) { 84.dp.toPx() }
        val minFlingDistancePx = with(density) { 28.dp.toPx() }
        val flingVelocityThresholdPx = with(density) { 750.dp.toPx() }
        val cardOpticalLiftPx = with(density) { (if (isLandscapeSplit) 0.dp else 28.dp).toPx() }
        val media = request.video
        val peer = request.peer

        DisposableEffect(request.id, rejectThresholdPx, reduceMotion) {
            latestBindBlur {
                if (reduceMotion) 0f
                else when (exitMode) {
                    NearbyReceiveStageExit.None -> {
                        val upFade = (-currentDragY() / (rejectThresholdPx * 2.4f)).coerceIn(0f, 0.45f)
                        (dropProgress.value.coerceIn(0f, 1f) * (1f - upFade)).coerceIn(0f, 1f)
                    }
                    NearbyReceiveStageExit.Accepting,
                    NearbyReceiveStageExit.Rejecting -> (1f - exitProgress.value).coerceIn(0f, 1f)
                }
            }
            onDispose { latestBindBlur(null) }
        }

        // 1. 全屏底层暗角 + 封面光晕作为 stageBackdropSource 采样源
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(stageBackdropSource?.modifier ?: Modifier),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val base = when (exitMode) {
                            NearbyReceiveStageExit.None -> {
                                val upFade = (-currentDragY() / (rejectThresholdPx * 2.4f)).coerceIn(0f, 0.45f)
                                dropProgress.value.coerceIn(0f, 1f) * (1f - upFade)
                            }
                            NearbyReceiveStageExit.Accepting,
                            NearbyReceiveStageExit.Rejecting -> 1f - exitProgress.value
                        }
                        alpha = (0.54f * base).coerceIn(0f, 0.6f)
                    }
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = exitMode == NearbyReceiveStageExit.None,
                        onClick = { triggerReject() },
                    ),
            )

            NearbyAmbientCoverGlow(
                coverUrl = media.cover,
                accent = accent,
                blurEnabled = blurEnabled,
                alphaProvider = {
                    val base = when (exitMode) {
                        NearbyReceiveStageExit.None -> dropProgress.value.coerceIn(0f, 1f)
                        NearbyReceiveStageExit.Accepting,
                        NearbyReceiveStageExit.Rejecting -> 1f - exitProgress.value
                    }
                    (0.64f * base).coerceIn(0f, 0.8f)
                },
                translationYProvider = {
                    val dropY = if (reduceMotion) 0f else dropStartY * (1f - dropProgress.value)
                    dropY + currentDragY() - cardOpticalLiftPx
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .requiredSize(width = 560.dp, height = 460.dp),
            )
        }

        val sourcePillBorderColor by animateColorAsState(
            targetValue = if (armedToReject) AppSurfaceTokens.error() else accent.copy(alpha = 0.45f),
            animationSpec = continuityTween(if (reduceMotion) 0 else 160),
            label = "nearbyReceivePillBorder",
        )

        val sourcePillSlot: @Composable (Modifier) -> Unit = { pillModifier ->
            NearbyReceiveSourcePill(
                peer = peer,
                armedToReject = armedToReject,
                glassEnabled = glassEnabled,
                stageBackdrop = stageBackdrop,
                borderColor = sourcePillBorderColor,
                accent = accent,
                modifier = pillModifier.graphicsLayer {
                    val p = dropProgress.value.coerceIn(0f, 1f)
                    val visible = when (exitMode) {
                        NearbyReceiveStageExit.None -> p
                        NearbyReceiveStageExit.Accepting,
                        NearbyReceiveStageExit.Rejecting -> (1f - exitProgress.value * 1.4f).coerceIn(0f, 1f)
                    }
                    alpha = visible
                    translationY = if (reduceMotion) 0f else (1f - p) * -28f
                },
            )
        }

        val cardInteractionSource = remember(request.id) { MutableInteractionSource() }
        val cardPressed by cardInteractionSource.collectIsPressedAsState()
        val cardPressScale by animateFloatAsState(
            targetValue = if (cardPressed && !reduceMotion && exitMode == NearbyReceiveStageExit.None) 0.975f else 1f,
            animationSpec = spring(dampingRatio = 1f, stiffness = 900f, visibilityThreshold = 0.001f),
            label = "nearbyReceiveCardPressScale",
        )

        val cardSlot: @Composable (Modifier) -> Unit = { cardContainerModifier ->
            // 手势挂在静止外层容器，确保 VelocityTracker 测速稳定且零每帧协程分配。
            Box(
                modifier = cardContainerModifier
                    .aspectRatio(16f / 9f)
                    .pointerInput(request.id, exitMode, reduceMotion, hapticEnabled) {
                        if (exitMode != NearbyReceiveStageExit.None) return@pointerInput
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
                                armedToReject = false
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
                                val shouldReject = shouldTriggerNearbyReceiveReject(
                                    dragYPx = currentY,
                                    velocityYPxPerSec = velocityY,
                                    distanceThresholdPx = rejectThresholdPx,
                                    velocityThresholdPxPerSec = flingVelocityThresholdPx,
                                    minFlingDistancePx = minFlingDistancePx,
                                )
                                rawDrag = 0f
                                if (shouldReject) {
                                    triggerReject(fromY = currentY)
                                } else {
                                    armedToReject = false
                                    scope.launch {
                                        dragY.snapTo(currentY)
                                        if (reduceMotion) dragY.snapTo(0f)
                                        else dragY.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
                                        )
                                    }
                                }
                            },
                        ) { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            rawDrag += dragAmount
                            val damped = if (rawDrag < 0f) {
                                applyNearbyRubberBand(rawDrag, rejectThresholdPx * 1.85f)
                            } else {
                                // 下拉仅给轻阻尼反馈，避免误触发拒绝
                                applyNearbyRubberBand(rawDrag, rejectThresholdPx * 0.55f)
                            }
                            val nowArmed = damped <= -rejectThresholdPx
                            if (nowArmed != armedToReject) {
                                armedToReject = nowArmed
                                if (nowArmed && hapticEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            activeDragY = damped
                        }
                    },
            ) {
                NearbyReceiveCardBody(
                    media = media,
                    openAsAudioOnly = openAsAudioOnly,
                    armedToReject = armedToReject,
                    exiting = exitMode != NearbyReceiveStageExit.None,
                    glassEnabled = glassEnabled,
                    blurEnabled = blurEnabled,
                    reduceMotion = reduceMotion,
                    accent = accent,
                    interactionSource = cardInteractionSource,
                    onClick = { triggerAccept() },
                    blurFractionProvider = {
                        if (exitMode == NearbyReceiveStageExit.None) {
                            ((1f - dropProgress.value.coerceIn(0f, 1f)) * 0.85f).coerceIn(0f, 1f)
                        } else if (exitMode == NearbyReceiveStageExit.Rejecting) {
                            (exitProgress.value * 0.7f).coerceIn(0f, 1f)
                        } else 0f
                    },
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            cameraDistance = 14f * density.density
                            val p = dropProgress.value
                            val clampedP = p.coerceIn(0f, 1f)
                            when (exitMode) {
                                NearbyReceiveStageExit.None -> {
                                    val dropY = if (reduceMotion) 0f else dropStartY * (1f - p)
                                    val dropScale = if (reduceMotion) 1f else 0.38f + 0.62f * p
                                    val dy = currentDragY()
                                    val upRatio = (-dy / (rejectThresholdPx * 2.2f)).coerceIn(0f, 1f)
                                    translationY = dropY + dy * 0.78f
                                    scaleX = (dropScale * (1f - upRatio * 0.14f) * cardPressScale).coerceAtLeast(0.2f)
                                    scaleY = scaleX
                                    rotationX = if (reduceMotion) 0f else -12f * (1f - clampedP) + upRatio * 7f
                                    alpha = (clampedP * 1.4f).coerceIn(0f, 1f) * (1f - upRatio * 0.35f)
                                }
                                NearbyReceiveStageExit.Accepting -> {
                                    val e = exitProgress.value.coerceIn(0f, 1f)
                                    translationY = 0f
                                    scaleX = if (reduceMotion) 1f else 1f + 0.08f * e
                                    scaleY = scaleX
                                    rotationX = 0f
                                    alpha = (1f - e).coerceIn(0f, 1f)
                                }
                                NearbyReceiveStageExit.Rejecting -> {
                                    val e = exitProgress.value.coerceIn(0f, 1f)
                                    val eased = e * e
                                    translationY = if (reduceMotion) 0f else dragY.value + (dropStartY - dragY.value) * eased
                                    scaleX = if (reduceMotion) 1f else 1f - 0.52f * eased
                                    scaleY = scaleX
                                    rotationX = if (reduceMotion) 0f else 10f * eased
                                    alpha = (1f - e).coerceIn(0f, 1f)
                                }
                            }
                        }
                        .then(
                            if (reduceMotion) Modifier else Modifier.nearbyCleanPulseRing(
                                haloProgressProvider = { dropProgress.value.coerceIn(0f, 1f) },
                                haloAlphaProvider = {
                                    if (exitMode != NearbyReceiveStageExit.None) 0f
                                    else nearbyFlightEnvelope(dropProgress.value.coerceIn(0f, 1f)) * 0.85f
                                },
                                accent = accent,
                                highlight = Color.White,
                                glassEnabled = glassEnabled,
                                cornerRadiusDp = 24.dp,
                            )
                        ),
                )
            }
        }

        val controlsColumnSlot: @Composable (Modifier) -> Unit = { controlsModifier ->
            NearbyReceiveControlsColumn(
                media = media,
                localDanmakuEnabled = localDanmakuEnabled,
                openAsAudioOnly = openAsAudioOnly,
                syncDanmakuOnAccept = syncDanmakuOnAccept,
                enabled = exitMode == NearbyReceiveStageExit.None,
                stageBackdrop = stageBackdrop,
                accent = accent,
                onSelectAudioOnly = { audioOnlySelected ->
                    if (openAsAudioOnly != audioOnlySelected) {
                        openAsAudioOnly = audioOnlySelected
                        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                },
                onToggleSyncDanmaku = {
                    syncDanmakuOnAccept = !syncDanmakuOnAccept
                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onReject = { triggerReject() },
                onAccept = { triggerAccept() },
                modifier = controlsModifier.graphicsLayer {
                    val p = dropProgress.value.coerceIn(0f, 1f)
                    alpha = when (exitMode) {
                        NearbyReceiveStageExit.None -> p
                        NearbyReceiveStageExit.Accepting,
                        NearbyReceiveStageExit.Rejecting -> (1f - exitProgress.value * 2f).coerceIn(0f, 1f)
                    }
                    translationY = if (reduceMotion) 0f else (1f - p) * 20f
                },
            )
        }

        // 2. 响应式前景布局：横屏左右双栏，竖屏安全区流式排版，杜绝重叠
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
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    sourcePillSlot(Modifier.fillMaxWidth())
                    controlsColumnSlot(Modifier.fillMaxWidth())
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
                sourcePillSlot(Modifier.widthIn(max = 400.dp))
                Spacer(Modifier.weight(1f))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    cardSlot(
                        Modifier
                            .widthIn(max = 430.dp)
                            .fillMaxWidth()
                    )
                    controlsColumnSlot(
                        Modifier
                            .widthIn(max = 340.dp)
                            .fillMaxWidth()
                    )
                }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NearbyReceiveSourcePill(
    peer: NearbyPeer,
    armedToReject: Boolean,
    glassEnabled: Boolean,
    stageBackdrop: Backdrop?,
    borderColor: Color,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val sourcePillShape = RoundedCornerShape(999.dp)
    val subtitleColor = if (armedToReject) AppSurfaceTokens.error() else accent
    val sourcePillContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(subtitleColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    imageVector = nearbyDeviceIcon(peer.formFactor),
                    contentDescription = null,
                    tint = subtitleColor,
                    modifier = Modifier.size(17.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                AppText(
                    text = stringResource(R.string.w15_nb_from_fmt, peer.name),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (glassEnabled) Color.White else AppContentColors.primaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AppText(
                    text = if (armedToReject) {
                        stringResource(R.string.w15_nb_release_to_reject)
                    } else {
                        stringResource(R.string.w15_nb_invite_fmt, peer.formFactor.label)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    Box(modifier = modifier) {
        if (glassEnabled) {
            NearbyGlassPill(
                nativeContainerColor = AppSurfaceTokens.surfaceContainerHigh(),
                backdrop = stageBackdrop,
                shape = sourcePillShape,
                glassContainerColor = Color.Black.copy(alpha = 0.34f),
                borderColor = borderColor,
                borderWidth = if (armedToReject) 1.4.dp else 0.9.dp,
                blurRadius = 18.dp,
            ) { sourcePillContent() }
        } else {
            AppPopupSurface(
                type = AppPopupSurfaceType.MENU,
                shape = sourcePillShape,
                containerColor = AppSurfaceTokens.surfaceContainerHigh(),
                tonalElevation = 4.dp,
                modifier = Modifier.border(if (armedToReject) 1.4.dp else 1.dp, borderColor, sourcePillShape),
            ) { sourcePillContent() }
        }
    }
}

@Composable
private fun NearbyReceiveCardBody(
    media: NearbyVideo,
    openAsAudioOnly: Boolean,
    armedToReject: Boolean,
    exiting: Boolean,
    glassEnabled: Boolean,
    blurEnabled: Boolean,
    reduceMotion: Boolean,
    accent: Color,
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
    blurFractionProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(24.dp)
    val errorAccent = AppSurfaceTokens.error()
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
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                enabled = !exiting,
                onClick = onClick,
            )
            .border(
                width = if (armedToReject) 1.5.dp else 1.dp,
                color = if (armedToReject) errorAccent.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.28f),
                shape = cardShape,
            ),
    ) {
        val cardBackdropSource = if (glassEnabled && blurEnabled && !exiting) {
            rememberChromeBackdropSource()
        } else null
        val cardBackdrop = cardBackdropSource?.takeIf { it.isReady }?.backdrop
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(cardBackdropSource?.modifier ?: Modifier),
        ) {
            if (media.cover.isNotBlank()) {
                PageAwareAsyncImage(
                    model = media.cover,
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
                    imageVector = nearbyMediaIcon(media),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
                val tagText = if (media.isLive) {
                    media.mediaTypeLabel
                } else {
                    val speedPart = if (media.speed != 1f) " · ${media.speed}x" else ""
                    val queuePart = media.queue?.items?.size?.takeIf { it > 1 }?.let { stringResource(R.string.w15_nb_queue_eps_fmt, it) }.orEmpty()
                    "${media.mediaTypeLabel} · ${formatNearbyDuration(media.positionMs)}$speedPart$queuePart"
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

        // 右上角对称上滑退回提示微标（超阈值高亮）
        NearbyGlassPill(
            nativeContainerColor = if (armedToReject) errorAccent else Color.Black.copy(alpha = 0.56f),
            backdrop = cardBackdrop,
            glassContainerColor = if (armedToReject) errorAccent.copy(alpha = 0.80f) else Color.Black.copy(alpha = 0.28f),
            borderColor = if (armedToReject) Color.White.copy(alpha = 0.42f) else null,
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
                    tint = Color.White,
                    modifier = Modifier.size(13.dp),
                )
                AppText(
                    text = stringResource(if (armedToReject) R.string.w15_nb_release_reject_short else R.string.w15_nb_swipe_up_reject_short),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (armedToReject) FontWeight.SemiBold else FontWeight.Medium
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
                text = media.title.ifBlank { media.mediaTypeLabel },
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            val prefSummary = formatNearbyPreferenceSummary(media)
            val hint = listOfNotNull(
                if (media.isLive && media.uname.isNotBlank()) stringResource(R.string.w15_nb_host_fmt, media.uname) else null,
                if (media.audioOnly) {
                    stringResource(if (openAsAudioOnly) R.string.w15_nb_peer_audio_keep else R.string.w15_nb_peer_audio_video)
                } else null,
                prefSummary.takeIf { it.isNotBlank() }?.let { stringResource(R.string.w15_nb_peer_pref_fmt, it) },
                if (!media.isLive && !media.audioOnly && prefSummary.isBlank()) stringResource(R.string.w15_nb_tap_continue) else null,
            ).joinToString(" · ")
            if (hint.isNotBlank()) {
                AppText(
                    text = hint,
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
private fun NearbyReceiveControlsColumn(
    media: NearbyVideo,
    localDanmakuEnabled: Boolean?,
    openAsAudioOnly: Boolean,
    syncDanmakuOnAccept: Boolean,
    enabled: Boolean,
    stageBackdrop: Backdrop?,
    accent: Color,
    onSelectAudioOnly: (Boolean) -> Unit,
    onToggleSyncDanmaku: () -> Unit,
    onReject: () -> Unit,
    onAccept: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (media.isVideo) {
            val pillShape = RoundedCornerShape(999.dp)
            NearbyGlassPill(
                nativeContainerColor = Color.White.copy(alpha = 0.14f),
                backdrop = stageBackdrop,
                shape = pillShape,
                glassContainerColor = Color.Black.copy(alpha = 0.28f),
                borderColor = Color.White.copy(alpha = 0.22f),
                borderWidth = 0.9.dp,
                blurRadius = 16.dp,
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(if (!openAsAudioOnly) accent else Color.Transparent)
                            .clickable(enabled = enabled) { onSelectAudioOnly(false) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.SmartDisplay,
                            contentDescription = null,
                            tint = if (!openAsAudioOnly) AppContentColors.onAccent() else Color.White.copy(alpha = 0.84f),
                            modifier = Modifier.size(14.dp),
                        )
                        AppText(
                            text = stringResource(R.string.w15_nb_resume_video),
                            color = if (!openAsAudioOnly) AppContentColors.onAccent() else Color.White.copy(alpha = 0.84f),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (!openAsAudioOnly) FontWeight.SemiBold else FontWeight.Medium
                            ),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(if (openAsAudioOnly) accent else Color.Transparent)
                            .clickable(enabled = enabled) { onSelectAudioOnly(true) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Headphones,
                            contentDescription = null,
                            tint = if (openAsAudioOnly) AppContentColors.onAccent() else Color.White.copy(alpha = 0.84f),
                            modifier = Modifier.size(14.dp),
                        )
                        AppText(
                            text = stringResource(R.string.w15_nb_resume_audio),
                            color = if (openAsAudioOnly) AppContentColors.onAccent() else Color.White.copy(alpha = 0.84f),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (openAsAudioOnly) FontWeight.SemiBold else FontWeight.Medium
                            ),
                        )
                    }
                }
            }
        }

        val remoteDanmaku = media.danmakuEnabled
        val danmakuDiffers = !openAsAudioOnly &&
            remoteDanmaku != null &&
            localDanmakuEnabled != null &&
            remoteDanmaku != localDanmakuEnabled
        if (danmakuDiffers) {
            val chipShape = RoundedCornerShape(999.dp)
            val remoteLabel = stringResource(if (remoteDanmaku == true) R.string.w15_nb_dm_on else R.string.w15_nb_dm_off)
            val localLabel = stringResource(if (localDanmakuEnabled == true) R.string.w15_nb_dm_on else R.string.w15_nb_dm_off)
            NearbyGlassPill(
                nativeContainerColor = if (syncDanmakuOnAccept) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
                backdrop = stageBackdrop,
                shape = chipShape,
                glassContainerColor = if (syncDanmakuOnAccept) accent.copy(alpha = 0.34f) else Color.Black.copy(alpha = 0.28f),
                borderColor = if (syncDanmakuOnAccept) accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f),
                borderWidth = 0.9.dp,
                blurRadius = 16.dp,
            ) {
                Row(
                    modifier = Modifier
                        .clickable(enabled = enabled, onClick = onToggleSyncDanmaku)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppIcon(
                        imageVector = if (syncDanmakuOnAccept) Icons.Outlined.Check else Icons.Outlined.Subtitles,
                        contentDescription = null,
                        tint = if (syncDanmakuOnAccept) accent else Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(15.dp),
                    )
                    AppText(
                        text = if (syncDanmakuOnAccept) {
                            stringResource(R.string.w15_nb_sync_dm_confirm_fmt, remoteLabel)
                        } else {
                            stringResource(R.string.w15_nb_sync_dm_ask_fmt, remoteLabel, localLabel)
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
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
                    onClick = onReject,
                    enabled = enabled,
                    modifier = Modifier.matchParentSize(),
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.w15_nb_dismiss_cd),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            AppPrimaryButton(
                text = stringResource(if (media.isVideo && openAsAudioOnly) R.string.w15_nb_resume_audio else R.string.w15_nb_continue_play),
                onClick = onAccept,
                enabled = enabled,
                leadingIcon = if (media.isVideo && openAsAudioOnly) Icons.Outlined.Headphones else Icons.Outlined.PlayArrow,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
