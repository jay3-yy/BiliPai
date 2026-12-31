package com.android.purebilibili.feature.video.ui.gesture

import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import androidx.compose.ui.res.colorResource
import com.android.purebilibili.R
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.android.purebilibili.core.ui.components.LocalContentImageDarkTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.key
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.feature.video.ui.components.AnimatedGesturePercentText
import com.android.purebilibili.feature.video.ui.section.VideoGestureMode
import com.android.purebilibili.feature.video.ui.section.playerBackdropRecordingAllowed
import com.android.purebilibili.feature.video.ui.section.resolveVideoGestureMotionSpec
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.blur.Backdrop
import com.android.purebilibili.core.ui.popup.gestureGlassPopupSurface
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import androidx.compose.ui.res.stringResource

/**
 * Theme-native volume / brightness feedback:
 * - MD3: compact horizontal feedback at the top of the player
 * - iOS: centered frosted capsule
 * - MIUIX: native animated horizontal slider at the top of the player
 */
@Composable
fun BoxScope.GestureLevelOverlayHost(
    visible: Boolean,
    mode: VideoGestureMode,
    percent: Float,
    modifier: Modifier = Modifier,
    glassBackdrop: Backdrop? = null,
    compact: Boolean = false,
    // 调用方可在采样尚未就绪时维持玻璃布局；默认保留其他播放器的现有行为。
    glassEnabled: Boolean = glassBackdrop != null,
    glassTopInset: androidx.compose.ui.unit.Dp = 16.dp,
    glassApplyTopSystemInsets: Boolean = true,
    glassTopSystemInsets: WindowInsets? = null,
    gestureGlassVisible: MutableState<Boolean>? = null,
) {
    val latestPercent = rememberUpdatedState(percent)
    GestureLevelOverlayHost(
        visible = visible,
        mode = mode,
        percentProvider = { latestPercent.value },
        modifier = modifier,
        glassBackdrop = glassBackdrop,
        compact = compact,
        glassEnabled = glassEnabled,
        glassTopInset = glassTopInset,
        glassApplyTopSystemInsets = glassApplyTopSystemInsets,
        glassTopSystemInsets = glassTopSystemInsets,
        gestureGlassVisible = gestureGlassVisible,
    )
}

@Composable
fun BoxScope.GestureLevelOverlayHost(
    visible: Boolean,
    mode: VideoGestureMode,
    percentProvider: () -> Float,
    modifier: Modifier = Modifier,
    glassBackdrop: Backdrop? = null,
    compact: Boolean = false,
    glassEnabled: Boolean = glassBackdrop != null,
    glassTopInset: androidx.compose.ui.unit.Dp = 16.dp,
    glassApplyTopSystemInsets: Boolean = true,
    glassTopSystemInsets: WindowInsets? = null,
    gestureGlassVisible: MutableState<Boolean>? = null,
) {
    val resolvedKind = if (visible) resolveGestureLevelKind(mode) else null
    var lastKind by remember { mutableStateOf<GestureLevelKind?>(null) }
    if (resolvedKind != null) {
        lastKind = resolvedKind
    }
    val activeVisible = visible && resolvedKind != null
    val activeVisibleState = rememberUpdatedState(activeVisible)
    val latestPercentProvider by rememberUpdatedState(percentProvider)
    val frozenPercent = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(activeVisible) {
        if (activeVisible) {
            snapshotFlow { latestPercentProvider().coerceIn(0f, 1f) }.collect { value ->
                frozenPercent.floatValue = value
            }
        }
    }
    val kind = resolvedKind ?: lastKind ?: return
    val effectivePercentState = remember {
        derivedStateOf {
            if (activeVisibleState.value) {
                latestPercentProvider().coerceIn(0f, 1f)
            } else {
                frozenPercent.floatValue
            }
        }
    }
    val percentInt by remember {
        derivedStateOf { (effectivePercentState.value * 100f).roundToInt().coerceIn(0, 100) }
    }
    val quantizedPercent = percentInt / 100f
    val glass = glassEnabled && com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    val playerChromeProfile = rememberAppPlayerChromeProfile()
    val style = rememberGestureLevelOverlayStyle(playerChromeProfile.tabPresentation)
    val motionSpec = remember { resolveVideoGestureMotionSpec() }
    val reduceMotion = rememberSystemReduceMotion() ||
        (glass && !com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current)
    val brightnessColor = colorResource(R.color.player_brightness_accent)
    val colorScheme = MaterialTheme.colorScheme
    val miuixContainerColor = com.android.purebilibili.core.ui.AppSurfaceTokens.surfaceContainerHigh()
    val miuixContentColor = com.android.purebilibili.core.ui.AppSurfaceTokens.onSurface()
    val spec = remember(style, kind, quantizedPercent, colorScheme, miuixContainerColor, miuixContentColor, brightnessColor) {
        resolveGestureLevelOverlaySpec(
            style = style,
            kind = kind,
            percent = quantizedPercent,
            brightnessColor = brightnessColor,
            colorScheme = colorScheme,
            miuixContainerColor = miuixContainerColor,
            miuixContentColor = miuixContentColor
        )
    }
    val icon = resolveGestureLevelIcon(style = style, kind = kind, percent = quantizedPercent)
    if (glass) {
        if (activeVisible) GlassGestureLevelHaptics(kind, progressProvider = { effectivePercentState.value })
    } else {
        GestureLevelStepHaptics(
            style = style,
            kind = kind,
            percent = percentInt,
            active = activeVisible
        )
    }

    var glassRenderedVisible by remember { mutableStateOf(activeVisible) }
    LaunchedEffect(activeVisible, glass) {
        if (!glass) {
            glassRenderedVisible = activeVisible
        } else if (activeVisible) {
            glassRenderedVisible = true
        } else {
            delay(GLASS_GESTURE_LINGER_MS)
            glassRenderedVisible = false
        }
    }
    val visibility = remember(glass) { MutableTransitionState(!glass && activeVisible) }
    visibility.targetState = if (glass) activeVisible || glassRenderedVisible else activeVisible

    AnimatedVisibility(
        visibleState = visibility,
        modifier = modifier
            .align(if (glass) Alignment.TopCenter else spec.alignment)
            .then(
                if (glass) Modifier
                    .then(if (glassApplyTopSystemInsets) Modifier.windowInsetsPadding(
                        glassTopSystemInsets ?: WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
                    ) else Modifier)
                    .padding(horizontal = 16.dp, vertical = glassTopInset)
                else when (style) {
                    GestureLevelOverlayStyle.Md3 -> Modifier.fillMaxSize()
                    GestureLevelOverlayStyle.Miuix -> Modifier
                    GestureLevelOverlayStyle.Ios -> Modifier.padding(horizontal = 22.dp)
                }
            )
            .zIndex(40f),
        enter = if (glass) {
            if (reduceMotion) {
                fadeIn(animationSpec = tween(120))
            } else {
                fadeIn(animationSpec = tween(160, easing = AppMotionEasing.EmphasizedEnter)) +
                    slideInVertically(
                        initialOffsetY = { -it / 2 },
                        animationSpec = tween(180, easing = AppMotionEasing.EmphasizedEnter)
                    )
            }
        } else if (style == GestureLevelOverlayStyle.Md3) {
            fadeIn(animationSpec = tween(motionSpec.levelOverlayEnterFadeDurationMillis))
        } else fadeIn(animationSpec = tween(motionSpec.levelOverlayEnterFadeDurationMillis)) +
            scaleIn(
                initialScale = if (style == GestureLevelOverlayStyle.Miuix) 0.92f else 0.84f,
                animationSpec = tween(motionSpec.levelOverlayEnterTransformDurationMillis)
            ) +
            slideInVertically(
                initialOffsetY = { if (style == GestureLevelOverlayStyle.Ios) it / 8 else 0 },
                animationSpec = tween(motionSpec.levelOverlayEnterTransformDurationMillis)
            ),
        exit = if (glass) {
            if (reduceMotion) {
                fadeOut(animationSpec = tween(140))
            } else {
                fadeOut(animationSpec = tween(220, easing = AppMotionEasing.EmphasizedExit)) +
                    slideOutVertically(
                        targetOffsetY = { -it / 2 },
                        animationSpec = tween(220, easing = AppMotionEasing.EmphasizedExit)
                    )
            }
        } else if (style == GestureLevelOverlayStyle.Md3) {
            fadeOut(animationSpec = tween(motionSpec.levelOverlayExitDurationMillis))
        } else fadeOut(animationSpec = tween(motionSpec.levelOverlayExitDurationMillis)) +
            scaleOut(
                targetScale = 0.92f,
                animationSpec = tween(motionSpec.levelOverlayExitDurationMillis)
            ) +
            slideOutVertically(
                targetOffsetY = { if (style == GestureLevelOverlayStyle.Ios) -it / 10 else 0 },
                animationSpec = tween(motionSpec.levelOverlayExitDurationMillis)
            )
    ) {
        if (glass) {
            val sample = playerBackdropRecordingAllowed()
            DisposableEffect(gestureGlassVisible, sample) {
                gestureGlassVisible?.value = sample
                onDispose { gestureGlassVisible?.value = false }
            }
            GlassGestureLevelCapsule(
                kind = kind,
                liveProgressState = effectivePercentState,
                percentInt = percentInt,
                compact = compact,
                reduceMotion = reduceMotion,
                glassBackdrop = if (sample) glassBackdrop else null,
            )
        } else when (style) {
            GestureLevelOverlayStyle.Md3 -> Md3GestureLevelIndicator(
                spec = spec,
                icon = icon,
                progress = { effectivePercentState.value },
                percent = percentInt,
                modifier = Modifier.fillMaxSize(),
                compact = compact,
            )
            GestureLevelOverlayStyle.Ios -> {
                val iosProgress by animateFloatAsState(
                    targetValue = quantizedPercent,
                    animationSpec = tween(motionSpec.levelProgressDurationMillis),
                    label = "gesture-level-progress"
                )
                IosGestureLevelCapsule(
                    spec = spec,
                    icon = icon,
                    progress = iosProgress,
                    percent = percentInt,
                    isVolumeMuted = if (kind == GestureLevelKind.Volume) percentInt == 0 else null,
                )
            }
            GestureLevelOverlayStyle.Miuix -> MiuixGestureLevelSlider(
                spec = spec,
                icon = icon,
                progress = quantizedPercent,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top))
                    .padding(horizontal = 16.dp)
                    .padding(top = spec.topInsetDp.dp)
                    .width(if (compact) 160.dp else 200.dp)
            )
        }
    }
}

private const val GLASS_GESTURE_LINGER_MS = 280L
internal const val GLASS_TICK_RULER_HALF_SPAN = 0.23f
private const val GLASS_DIGIT_ROLL_DURATION_MS = 95
private const val GLASS_DIGIT_HANDOFF = 0.72f
private const val GLASS_DIGIT_TILT_DEGREES = 36f

internal fun glassIncomingDigitAlpha(progress: Float): Float =
    (progress / GLASS_DIGIT_HANDOFF).coerceIn(0f, 1f)

private const val GLASS_DIGIT_BLUR_SETTLE_MS = 105
private const val GLASS_DIGIT_BLUR_X_MAX_DP = 0.8f
private const val GLASS_DIGIT_BLUR_Y_MAX_DP = 1.8f

// 快拖时新字已完全显现，仍保留纵向拖影。清晰度只随本位最后一次换字后的时间恢复。
internal fun glassDigitBlurFactor(startProgress: Float, settleProgress: Float): Float {
    val peak = if (startProgress >= GLASS_DIGIT_HANDOFF) 0.75f else 1f
    return peak * (1f - settleProgress).coerceIn(0f, 1f)
}

internal data class GlassDigitRollDecision(
    val direction: Int,
    val shouldAnimate: Boolean,
    val initialProgress: Float,
)

/**
 * Per-digit blur-roll motion policy matching native numericText transitions:
 * - Animates smoothly during both fine single steps and continuous drags (never stacking > 2 layers).
 * - Rapid updates start at full incoming opacity with residual travel and blur.
 */
internal fun resolveGlassDigitRollDecision(
    previousValue: Long,
    currentValue: Long,
    elapsedMs: Long,
    reduceMotion: Boolean,
    unitsPerStep: Long = 1L,
): GlassDigitRollDecision {
    val direction = currentValue.compareTo(previousValue)
    if (reduceMotion || direction == 0) {
        return GlassDigitRollDecision(
            direction = direction,
            shouldAnimate = false,
            initialProgress = 1f,
        )
    }
    val rapidDrag = elapsedMs < 40L || abs(currentValue - previousValue) > unitsPerStep
    return GlassDigitRollDecision(
        direction = direction,
        shouldAnimate = true,
        initialProgress = if (rapidDrag) GLASS_DIGIT_HANDOFF else 0f,
    )
}

internal enum class GlassVolumeIconLevel {
    Muted,
    Low,
    Medium,
    High,
}

internal fun resolveGlassVolumeIconLevel(percentInt: Int): GlassVolumeIconLevel {
    val clamped = percentInt.coerceIn(0, 100)
    return when {
        clamped == 0 -> GlassVolumeIconLevel.Muted
        clamped <= 25 -> GlassVolumeIconLevel.Low
        clamped <= 60 -> GlassVolumeIconLevel.Medium
        else -> GlassVolumeIconLevel.High
    }
}

@Composable
private fun GlassGestureLevelCapsule(
    kind: GestureLevelKind,
    liveProgressState: State<Float>,
    percentInt: Int,
    compact: Boolean,
    reduceMotion: Boolean,
    glassBackdrop: Backdrop?,
) {
    // 直播间有独立的深色配色，提示仍跟随宿主应用的有效主题。
    val darkTheme = LocalContentImageDarkTheme.current
    val contentColor = if (darkTheme) Color.White else Color.Black
    val fallbackColor = if (darkTheme) Color.Black else Color.White
    val glassGestureLabel = localizedGestureLevelLabel(kind)

    Box(
        Modifier
            .width(if (compact) 124.dp else 140.dp)
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
            .semantics(mergeDescendants = true) {
                contentDescription = glassGestureLabel
                stateDescription = "$percentInt%"
            }
    ) {
        GlassGestureBackground(glassBackdrop, darkTheme, fallbackColor, contentColor, reduceMotion)
        GlassGestureContent(
            kind = kind,
            percentInt = percentInt,
            compact = compact,
            reduceMotion = reduceMotion,
            contentColor = contentColor,
            liveProgressState = liveProgressState,
        )
    }
}

@Composable
private fun BoxScope.GlassGestureBackground(
    backdrop: Backdrop?,
    darkTheme: Boolean,
    fallbackColor: Color,
    contentColor: Color,
    reduceMotion: Boolean,
) {
    val shape = GlassCapsuleShape
    // 采样就绪前显示可读底色，仅交接材质，数字和图标不跟着闪烁。
    val reveal = animateFloatAsState(
        targetValue = if (backdrop != null) 1f else 0f,
        animationSpec = tween(if (reduceMotion || backdrop == null) 0 else 120),
        label = "gesture-glass-reveal",
    )
    if (backdrop != null) {
        Box(
            Modifier.matchParentSize()
                .graphicsLayer { alpha = reveal.value }
                .gestureGlassPopupSurface(backdrop = backdrop, shape = shape, darkTheme = darkTheme)
        )
    }
    val showFallback by remember(backdrop, reveal) { derivedStateOf { backdrop == null || reveal.value < 1f } }
    if (showFallback) {
        Box(
            Modifier.matchParentSize()
                .graphicsLayer { alpha = if (backdrop == null) 1f else 1f - reveal.value }
                .background(fallbackColor.copy(alpha = 0.60f), shape)
                .border(0.75.dp, contentColor.copy(alpha = 0.16f), shape)
        )
    }
}

internal fun resolveGlassLevelEmptyPlaces(value: Int): Int {
    val normalized = value.coerceIn(0, 100)
    return when {
        normalized >= 100 -> 0
        normalized >= 10 -> 1
        else -> 2
    }
}

@Composable
private fun GlassGestureContent(
    kind: GestureLevelKind,
    percentInt: Int,
    compact: Boolean,
    reduceMotion: Boolean,
    contentColor: Color,
    liveProgressState: State<Float>,
) {
    val numberFontSize = if (compact) 13.sp else 14.sp
    val slotWidth = with(LocalDensity.current) { numberFontSize.toDp() * 0.62f }
    val slotWidthPx = with(LocalDensity.current) { slotWidth.toPx() }
    val motionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current && !reduceMotion
    val emptyPlaces = resolveGlassLevelEmptyPlaces(percentInt).toFloat()
    val animatedEmptyPlaces = if (motionEnabled) {
        animateFloatAsState(
            targetValue = emptyPlaces,
            animationSpec = tween(GLASS_DIGIT_ROLL_DURATION_MS, easing = AppMotionEasing.EmphasizedEnter),
            label = "glass-level-centering",
        ).value
    } else {
        emptyPlaces
    }
    // 图标与数字各自向中线补偿半个空位宽：胶囊内视觉始终居中，且图标到首位数间距恒定。
    val halfEmptyShiftPx = 0.5f * animatedEmptyPlaces * slotWidthPx

    Column(
        modifier = Modifier.padding(
            horizontal = if (compact) 14.dp else 18.dp,
            vertical = if (compact) 6.dp else 7.dp,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier.graphicsLayer { translationX = halfEmptyShiftPx }
            ) {
                if (kind == GestureLevelKind.Volume) {
                    GlassVolumeSpeakerIcon(
                        percentInt = percentInt,
                        reduceMotion = reduceMotion,
                        tint = contentColor,
                        modifier = Modifier.size(if (compact) 14.dp else 15.dp),
                    )
                } else {
                    GlassBrightnessSunIcon(
                        progress = percentInt / 100f,
                        reduceMotion = reduceMotion,
                        tint = contentColor,
                        modifier = Modifier.size(if (compact) 14.dp else 15.dp),
                    )
                }
            }
            key(kind) {
                GlassRollingLevelNumber(
                    value = percentInt,
                    color = contentColor,
                    fontSize = numberFontSize,
                    slotWidth = slotWidth,
                    translationXPx = -halfEmptyShiftPx,
                    motionEnabled = motionEnabled,
                )
            }
        }
        val darkGlass = LocalContentImageDarkTheme.current
        GlassGestureLevelTickRuler(
            contentColor = contentColor,
            needleColor = when (kind) {
                GestureLevelKind.Brightness -> colorResource(R.color.player_brightness_accent)
                GestureLevelKind.Volume -> if (darkGlass) Color(0xFF55B9FF) else Color(0xFF0872DE)
            },
            outlineNeedle = kind == GestureLevelKind.Brightness && !darkGlass,
            progress = { liveProgressState.value },
            tickCount = GLASS_TICK_RULER_COUNT,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 6.dp else 8.dp)
                .height(if (compact) 10.dp else 11.dp),
        )
    }
}

/**
 * Per-digit blur-roll odometer counter aligned by place value (hundreds / tens / ones):
 * - Unchanged higher-order digits stay 100% sharp and motionless (e.g., '7' in 72 -> 73).
 * - Changed digits glide vertically with synchronized Gaussian blur, subtle scale, and opacity
 *   crossfade inside graphicsLayer with at most 2 layers (zero AnimatedContent piling).
 */
@Composable
private fun GlassRollingLevelNumber(
    value: Int,
    color: Color,
    fontSize: TextUnit,
    slotWidth: androidx.compose.ui.unit.Dp,
    translationXPx: Float,
    motionEnabled: Boolean,
) {
    val normalized = value.coerceIn(0, 100)
    val lastDecision = rememberFeedbackDigitRoll(normalized.toLong(), motionEnabled)

    val textStyle = remember(fontSize) {
        TextStyle(
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = "tnum",
        )
    }
    val emptyPlaces = resolveGlassLevelEmptyPlaces(normalized)

    key(motionEnabled) {
        Row(
            modifier = Modifier
                .clearAndSetSemantics { }
                .graphicsLayer { translationX = translationXPx },
            horizontalArrangement = Arrangement.Absolute.Left,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { place ->
                val divisor = when (place) {
                    0 -> 100
                    1 -> 10
                    else -> 1
                }
                GlassRollingDigit(
                    digit = if (place < emptyPlaces) null else '0' + (normalized / divisor % 10),
                    modifier = Modifier.width(slotWidth),
                    decision = lastDecision,
                    color = color,
                    textStyle = textStyle,
                )
            }
        }
    }
}

@Composable
internal fun rememberFeedbackDigitRoll(
    normalized: Long,
    motionEnabled: Boolean,
    unitsPerStep: Long = 1L,
): GlassDigitRollDecision {
    var lastValue by remember { mutableLongStateOf(normalized) }
    var lastChangeUptimeMs by remember { mutableLongStateOf(0L) }
    var lastDecision by remember {
        mutableStateOf(
            GlassDigitRollDecision(direction = 0, shouldAnimate = false, initialProgress = 1f)
        )
    }

    if (normalized != lastValue) {
        val now = SystemClock.uptimeMillis()
        val elapsed = if (lastChangeUptimeMs == 0L) Long.MAX_VALUE else (now - lastChangeUptimeMs).coerceAtLeast(0L)
        lastDecision = resolveGlassDigitRollDecision(
            previousValue = lastValue,
            currentValue = normalized,
            unitsPerStep = unitsPerStep,
            elapsedMs = elapsed,
            reduceMotion = !motionEnabled,
        )
        lastValue = normalized
        lastChangeUptimeMs = now
    }

    return lastDecision
}

@Composable
internal fun GlassRollingDigit(
    digit: Char?,
    modifier: Modifier,
    decision: GlassDigitRollDecision,
    color: Color,
    textStyle: TextStyle,
) {
    var previousDigit by remember { mutableStateOf(digit) }
    var currentDigit by remember { mutableStateOf(digit) }
    var rollDirection by remember { mutableIntStateOf(0) }
    var startProgress by remember { mutableFloatStateOf(0f) }
    var isRolling by remember { mutableStateOf(false) }
    var rollGeneration by remember { mutableIntStateOf(0) }
    var activeGeneration by remember { mutableIntStateOf(0) }
    val rollProgress = remember { Animatable(1f) }
    val supportsLayerBlur = decision.shouldAnimate && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        LocalGlassQualityTier.current.value.allowsRefraction &&
        !com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced.current.value
    val outgoingBlurCache = remember { GlassDigitBlurCache() }
    val incomingBlurCache = remember { GlassDigitBlurCache() }

    if (digit != currentDigit) {
        if (isRolling && decision.shouldAnimate && startProgress >= GLASS_DIGIT_HANDOFF &&
            decision.initialProgress >= GLASS_DIGIT_HANDOFF && rollDirection == decision.direction &&
            currentDigit != null && digit != null
        ) {
            // 快拖时旧层已经淡出，直接替换当前字形，沿用剩余位移。
            currentDigit = digit
        } else if (decision.shouldAnimate && (digit != null || decision.initialProgress < GLASS_DIGIT_HANDOFF)) {
            previousDigit = currentDigit
            currentDigit = digit
            rollDirection = decision.direction
            startProgress = decision.initialProgress
            isRolling = true
            rollGeneration += 1
        } else {
            previousDigit = digit
            currentDigit = digit
            rollDirection = 0
            startProgress = 1f
            isRolling = false
            rollGeneration += 1
        }
    }

    val blurSettle = if (supportsLayerBlur && digit != null) {
        val settle = remember { Animatable(1f) }
        LaunchedEffect(digit) {
            if (isRolling) {
                settle.snapTo(0f)
                settle.animateTo(1f, tween(GLASS_DIGIT_BLUR_SETTLE_MS, easing = LinearEasing))
            } else {
                settle.snapTo(1f)
            }
        }
        settle
    } else null

    LaunchedEffect(rollGeneration) {
        if (!isRolling) {
            rollProgress.snapTo(1f)
            activeGeneration = rollGeneration
            return@LaunchedEffect
        }
        val initialP = startProgress.coerceIn(0f, 0.9f)
        rollProgress.snapTo(initialP)
        activeGeneration = rollGeneration
        val remainingDuration = ((1f - initialP) * GLASS_DIGIT_ROLL_DURATION_MS)
            .roundToInt()
            .coerceAtLeast(45)
        rollProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = remainingDuration,
                easing = AppMotionEasing.EmphasizedEnter,
            ),
        )
        isRolling = false
    }

    if (currentDigit == null && !isRolling) {
        Spacer(modifier)
        return
    }
    Box(
        modifier = modifier
            .clipToBounds()
            .padding(vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isRolling && previousDigit != null && startProgress < GLASS_DIGIT_HANDOFF) {
            AppText(
                text = previousDigit.toString(),
                color = color,
                style = textStyle,
                maxLines = 1,
                tapToCopyEnabled = false,
                modifier = Modifier.graphicsLayer {
                    val p = if (activeGeneration == rollGeneration) rollProgress.value else startProgress
                    val outAlpha = 1f - glassIncomingDigitAlpha(p)
                    if (outAlpha <= 0.01f) {
                        alpha = 0f
                        renderEffect = null
                    } else {
                        val dir = if (rollDirection >= 0) 1f else -1f
                        translationY = -p * size.height * 0.62f * dir
                        rotationX = GLASS_DIGIT_TILT_DEGREES * p * dir
                        val scale = 1f - 0.14f * p
                        scaleX = scale
                        scaleY = scale
                        alpha = outAlpha
                        val blurY = GLASS_DIGIT_BLUR_Y_MAX_DP.dp.toPx() * p
                        val blurBucket = if (supportsLayerBlur && blurY >= 0.5f) (blurY * 2f).roundToInt() else 0
                        renderEffect = outgoingBlurCache.resolve(
                            bucket = blurBucket,
                            blurX = (GLASS_DIGIT_BLUR_X_MAX_DP.dp.toPx() * p).coerceAtLeast(0.5f),
                        )
                    }
                },
            )
        }
        val incoming = currentDigit ?: return@Box
        AppText(
            text = incoming.toString(),
            color = color,
            style = textStyle,
            maxLines = 1,
            tapToCopyEnabled = false,
            modifier = Modifier.graphicsLayer {
                if (!isRolling) {
                    alpha = 1f
                    translationY = 0f
                    rotationX = 0f
                    scaleX = 1f
                    scaleY = 1f
                } else {
                    val p = if (activeGeneration == rollGeneration) rollProgress.value else startProgress
                    val dir = if (rollDirection >= 0) 1f else -1f
                    translationY = (1f - p) * size.height * 0.58f * dir
                    rotationX = -GLASS_DIGIT_TILT_DEGREES * (1f - p) * dir
                    val scale = 0.88f + 0.12f * p
                    scaleX = scale
                    scaleY = scale
                    alpha = glassIncomingDigitAlpha(p)
                }
                val blurFactor = glassDigitBlurFactor(startProgress, blurSettle?.value ?: 1f)
                val blurY = GLASS_DIGIT_BLUR_Y_MAX_DP.dp.toPx() * blurFactor
                renderEffect = incomingBlurCache.resolve(
                    bucket = if (blurY >= 0.5f) (blurY * 2f).roundToInt() else 0,
                    blurX = (GLASS_DIGIT_BLUR_X_MAX_DP.dp.toPx() * blurFactor).coerceAtLeast(0.5f),
                )
            },
        )
    }
}

private class GlassDigitBlurCache {
    private var lastBucket: Int = 0
    private var lastEffect: BlurEffect? = null

    fun resolve(bucket: Int, blurX: Float): BlurEffect? {
        if (bucket != lastBucket) {
            lastBucket = bucket
            lastEffect = if (bucket > 0) {
                BlurEffect(blurX, bucket / 2f, TileMode.Decal)
            } else {
                null
            }
        }
        return lastEffect
    }
}

/**
 * 4-stage SF-style speaker icon for liquid glass volume HUD:
 * - 0: muted speaker with diagonal slash
 * - 1..25: clean speaker cone without outer waves (matches low-volume HUD)
 * - 26..60: speaker cone + 1 inner wave
 * - 61..100: speaker cone + 2 waves
 * All transitions read animated states strictly inside drawBehind with zero recomposition.
 */
@Composable
private fun GlassVolumeSpeakerIcon(
    percentInt: Int,
    reduceMotion: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val level = resolveGlassVolumeIconLevel(percentInt)
    val animSpec = if (reduceMotion) {
        tween<Float>(durationMillis = 0)
    } else {
        tween(durationMillis = 130, easing = AppMotionEasing.EmphasizedEnter)
    }
    val slashProgress = animateFloatAsState(
        targetValue = if (level == GlassVolumeIconLevel.Muted) 1f else 0f,
        animationSpec = animSpec,
        label = "glass-volume-slash",
    )
    val innerWaveProgress = animateFloatAsState(
        targetValue = if (level == GlassVolumeIconLevel.Medium || level == GlassVolumeIconLevel.High) 1f else 0f,
        animationSpec = animSpec,
        label = "glass-volume-inner-wave",
    )
    val outerWaveProgress = animateFloatAsState(
        targetValue = if (level == GlassVolumeIconLevel.High) 1f else 0f,
        animationSpec = animSpec,
        label = "glass-volume-outer-wave",
    )
    val speakerPath = remember { Path() }
    Spacer(
        modifier = modifier.drawBehind {
            val w = size.width
            val h = size.height
            val strokeWidth = minOf(w, h) * 0.088f
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

            speakerPath.reset()
            speakerPath.moveTo(0.14f * w, 0.37f * h)
            speakerPath.lineTo(0.31f * w, 0.37f * h)
            speakerPath.lineTo(0.51f * w, 0.20f * h)
            speakerPath.lineTo(0.51f * w, 0.80f * h)
            speakerPath.lineTo(0.31f * w, 0.63f * h)
            speakerPath.lineTo(0.14f * w, 0.63f * h)
            speakerPath.close()
            drawPath(speakerPath, color = tint)

            val cx = 0.51f * w
            val cy = 0.50f * h
            val innerAlpha = innerWaveProgress.value.coerceIn(0f, 1f)
            if (innerAlpha > 0.01f) {
                val innerR = 0.19f * w * (0.82f + 0.18f * innerAlpha)
                drawArc(
                    color = tint.copy(alpha = tint.alpha * innerAlpha),
                    startAngle = -38f,
                    sweepAngle = 76f,
                    useCenter = false,
                    topLeft = Offset(cx - innerR, cy - innerR),
                    size = Size(innerR * 2f, innerR * 2f),
                    style = stroke,
                )
            }
            val outerAlpha = outerWaveProgress.value.coerceIn(0f, 1f)
            if (outerAlpha > 0.01f) {
                val outerR = 0.34f * w * (0.82f + 0.18f * outerAlpha)
                drawArc(
                    color = tint.copy(alpha = tint.alpha * outerAlpha),
                    startAngle = -42f,
                    sweepAngle = 84f,
                    useCenter = false,
                    topLeft = Offset(cx - outerR, cy - outerR),
                    size = Size(outerR * 2f, outerR * 2f),
                    style = stroke,
                )
            }
            val slash = slashProgress.value.coerceIn(0f, 1f)
            if (slash > 0.02f) {
                val start = Offset(0.16f * w, 0.16f * h)
                val end = Offset(
                    (0.16f + 0.66f * slash) * w,
                    (0.16f + 0.66f * slash) * h,
                )
                drawLine(
                    color = tint,
                    start = start,
                    end = end,
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
        }
    )
}

@Composable
private fun GlassBrightnessSunIcon(
    progress: Float,
    reduceMotion: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = !reduceMotion && com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    val animatedLevel = if (motionEnabled) {
        animateFloatAsState(
            targetValue = progress,
            animationSpec = spring(dampingRatio = 1f, stiffness = 650f, visibilityThreshold = 0.001f),
            label = "glass-brightness-sun",
        )
    } else null
    Spacer(
        modifier = modifier.drawBehind {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val minDim = minOf(w, h)
            val level = (animatedLevel?.value ?: progress).coerceIn(0f, 1f)
            val rotation = if (motionEnabled) level * PI * 0.75 else 0.0
            val stroke = minDim * 0.085f
            val radius = minDim * (0.14f + 0.045f * level)
            drawCircle(
                color = tint,
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = stroke),
            )
            val innerR = radius + minDim * 0.125f
            val outerR = minDim * (0.31f + 0.145f * level)
            for (ray in 0 until 8) {
                val angle = rotation + ray * (PI / 4.0)
                val cosA = cos(angle).toFloat()
                val sinA = sin(angle).toFloat()
                drawLine(
                    color = tint,
                    start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                    end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
    )
}

internal data class GlassScrollingTickSpec(
    val normalizedOffset: Float,
    val visible: Boolean,
    val isMajor: Boolean,
    val centerProximity: Float,
    val activeWeight: Float,
    val alpha: Float,
    val heightFraction: Float,
) {
    fun displayAlpha(baseAlpha: Float): Float {
        val lift = 0.20f * centerProximity
        val passed = 0.14f * activeWeight
        return (baseAlpha + lift + passed).coerceIn(0f, 1f) * alpha
    }
}

/**
 * Bottom-aligned vernier tick ruler model:
 * ticks span 0..100 (21 ticks at 5-unit intervals, every 4th tick is a tall major tick) and
 * scroll horizontally beneath a fixed center indicator needle with ~4 visible ticks
 * per side. Both sides fade symmetrically toward the edges, while minor ticks subtly lift and
 * brighten as they pass near the center needle.
 */
internal fun resolveGlassScrollingTickSpec(
    index: Int,
    tickCount: Int,
    progress: Float,
    halfSpan: Float = GLASS_TICK_RULER_HALF_SPAN,
): GlassScrollingTickSpec {
    val safeCount = tickCount.coerceAtLeast(2)
    val safeHalfSpan = halfSpan.coerceAtLeast(0.05f)
    val clampedProgress = progress.coerceIn(0f, 1f)
    val tickProgress = index.toFloat() / (safeCount - 1).toFloat()
    val deltaProgress = tickProgress - clampedProgress
    val normalizedOffset = deltaProgress / safeHalfSpan
    val absOffset = abs(normalizedOffset)
    val isMajor = index % GLASS_TICK_RULER_MAJOR_INTERVAL == 0
    if (absOffset >= 1f) {
        return GlassScrollingTickSpec(
            normalizedOffset = normalizedOffset,
            visible = false,
            isMajor = isMajor,
            centerProximity = 0f,
            activeWeight = if (deltaProgress <= 0f) 1f else 0f,
            alpha = 0f,
            heightFraction = if (isMajor) 0.78f else 0.30f,
        )
    }
    // Tight transition band aligned behind the center needle so active side transitions cleanly.
    val transitionBand = 0.012f
    val activeWeight = ((-deltaProgress + transitionBand) / (transitionBand * 2f)).coerceIn(0f, 1f)
    val proximity = 1f - (absOffset / 0.32f).coerceIn(0f, 1f)
    val centerProximity = proximity * proximity * (3f - 2f * proximity)

    // Smooth cylindrical roll-off from inner core (<= 0.30) to edge (1.0), completely continuous across center.
    val edgeFadeStart = 0.30f
    val edgeAlpha = if (absOffset <= edgeFadeStart) {
        1f
    } else {
        val t = ((absOffset - edgeFadeStart) / (1f - edgeFadeStart)).coerceIn(0f, 1f)
        ((cos(t * PI) + 1.0) / 2.0).toFloat()
    }
    val heightFraction = if (isMajor) {
        (0.90f - 0.12f * absOffset).coerceIn(0.78f, 0.90f)
    } else {
        (0.36f - 0.06f * absOffset + 0.26f * centerProximity).coerceIn(0.30f, 0.62f)
    }

    return GlassScrollingTickSpec(
        normalizedOffset = normalizedOffset,
        visible = true,
        isMajor = isMajor,
        centerProximity = centerProximity,
        activeWeight = activeWeight,
        alpha = edgeAlpha.coerceIn(0f, 1f),
        heightFraction = heightFraction,
    )
}

/**
 * Bottom-aligned liquid-glass scrolling tick ruler for brightness and volume gestures:
 * reads live progress in draw phase to stay 1:1 locked to finger drag with zero recomposition.
 */
@Composable
private fun GlassGestureLevelTickRuler(
    contentColor: Color,
    needleColor: Color,
    outlineNeedle: Boolean,
    progress: () -> Float,
    tickCount: Int,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (tickCount < 2 || size.width <= 0f || size.height <= 0f) return@Canvas
        val currentProgress = progress().coerceIn(0f, 1f)
        val minorStrokePx = 1.5.dp.toPx()
        val majorStrokePx = 1.75.dp.toPx()
        val centerStrokePx = 2.4.dp.toPx()
        val centerX = size.width / 2f
        val halfUsableWidth = (centerX - majorStrokePx).coerceAtLeast(1f)

        val lastIdx = tickCount - 1
        val minTick = ((currentProgress - GLASS_TICK_RULER_HALF_SPAN) * lastIdx).toInt().coerceIn(0, lastIdx)
        val maxTick = (((currentProgress + GLASS_TICK_RULER_HALF_SPAN) * lastIdx).toInt() + 1).coerceIn(0, lastIdx)
        for (i in minTick..maxTick) {
            val tick = resolveGlassScrollingTickSpec(
                index = i,
                tickCount = tickCount,
                progress = currentProgress,
            )
            if (!tick.visible || tick.alpha <= 0.01f) continue
            val x = centerX + tick.normalizedOffset * halfUsableWidth
            val strokePx = (if (tick.isMajor) majorStrokePx else minorStrokePx) *
                (1f + 0.16f * tick.centerProximity)
            val bottomY = size.height - strokePx / 2f
            val tickHeight = (size.height * tick.heightFraction - strokePx).coerceAtLeast(1.5.dp.toPx())
            val baseAlpha = if (tick.isMajor) 0.52f else 0.34f
            val finalColor = contentColor.copy(alpha = tick.displayAlpha(baseAlpha))
            drawLine(
                color = finalColor,
                start = Offset(x, (bottomY - tickHeight).coerceAtLeast(strokePx / 2f)),
                end = Offset(x, bottomY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }

        // 浅色玻璃上用细边界保持亮黄色可见，描边和指针共用同一条中线。
        val outlineWidth = if (outlineNeedle) 0.55.dp.toPx() else 0f
        val inset = centerStrokePx / 2f + outlineWidth
        val top = Offset(centerX, inset)
        val bottom = Offset(centerX, (size.height - inset).coerceAtLeast(inset))
        if (outlineNeedle) {
            drawLine(
                color = Color.Black.copy(alpha = 0.50f),
                start = top,
                end = bottom,
                strokeWidth = centerStrokePx + 2f * outlineWidth,
                cap = StrokeCap.Round,
            )
        }
        drawLine(
            color = needleColor,
            start = top,
            end = bottom,
            strokeWidth = centerStrokePx,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun Md3GestureLevelIndicator(
    spec: GestureLevelOverlaySpec,
    icon: ImageVector,
    progress: () -> Float,
    percent: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    BoxWithConstraints(
        modifier = modifier.windowInsetsPadding(
            WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
        )
    ) {
        val panelWidth = (maxWidth.value - 24f).coerceIn(0f, if (compact) 168f else 200f).dp
        val md3GestureLabel = localizedGestureLevelLabel(spec.kind)
        val panelModifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = (maxHeight.value * 0.08f).coerceIn(16f, 48f).dp)
            .width(panelWidth)
            .clip(RoundedCornerShape(20.dp))
            .background(spec.containerColor)
            .semantics(mergeDescendants = true) {
                contentDescription = md3GestureLabel
                stateDescription = "$percent%"
            }
        Row(
            modifier = panelModifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AppIcon(imageVector = icon, contentDescription = null, tint = spec.iconTint, modifier = Modifier.size(20.dp))
            Md3GestureLevelRail(spec, progress, vertical = false, modifier = Modifier.weight(1f).height(4.dp))
            key(spec.kind) {
                Md3GesturePercentText(
                    percent = percent,
                    color = spec.textColor,
                    modifier = Modifier.width(28.dp)
                )
            }
        }
    }
}

/** Roll the level value in a fixed slot without shifting the progress rail. */
@Composable
private fun Md3GesturePercentText(
    percent: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    // Gesture feedback remains animated independently of card/navigation animation settings.
    val motionEnabled = !rememberSystemReduceMotion()
    val textStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        if (motionEnabled) {
            AnimatedContent(
                targetState = percent,
                contentAlignment = Alignment.CenterStart,
                transitionSpec = {
                    val direction = if (targetState > initialState) -1 else 1
                    ((fadeIn(tween(120)) + slideInVertically(AppMotionTokens.spatialSpec()) { it / 2 * direction })
                        togetherWith (fadeOut(tween(120)) + slideOutVertically(AppMotionTokens.spatialSpec()) { -it / 2 * direction }))
                        .using(SizeTransform(clip = false))
                },
                label = "md3-gesture-percent-roll"
            ) { value ->
                val blurState = transition.animateFloat(
                    transitionSpec = { tween(120) },
                    label = "md3-gesture-percent-blur"
                ) { state -> if (state == EnterExitState.Visible) 0f else 1.5f }
                AppText(
                    text = value.toString(),
                    color = color,
                    style = textStyle,
                    modifier = Modifier.graphicsLayer {
                        val blurDp = blurState.value
                        renderEffect = if (blurDp > 0.05f) {
                            com.android.purebilibili.core.ui.transition.BlurRenderEffectCache
                                .resolveShared(blurDp.dp.toPx(), unbounded = true)
                        } else {
                            null
                        }
                    },
                    maxLines = 1,
                    tapToCopyEnabled = false
                )
            }
        } else {
            AppText(
                text = percent.toString(), color = color, style = textStyle,
                textAlign = TextAlign.Start,
                maxLines = 1, tapToCopyEnabled = false
            )
        }
    }
}

@Composable
private fun Md3GestureLevelRail(
    spec: GestureLevelOverlaySpec,
    progress: () -> Float,
    vertical: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = if (vertical) size.width else size.height
        val start = if (vertical) Offset(size.width / 2f, size.height - stroke / 2f)
            else Offset(stroke / 2f, size.height / 2f)
        val end = if (vertical) Offset(size.width / 2f, stroke / 2f)
            else Offset(size.width - stroke / 2f, size.height / 2f)
        drawLine(spec.trackColor, start, end, stroke, StrokeCap.Round)
        val level = progress().coerceIn(0f, 1f)
        if (level > 0f) drawLine(spec.fillColor, start, start + (end - start) * level, stroke, StrokeCap.Round)
    }
}

@Composable
private fun IosGestureLevelCapsule(
    spec: GestureLevelOverlaySpec,
    icon: ImageVector,
    progress: Float,
    percent: Int,
    isVolumeMuted: Boolean? = null,
) {
    val shape = AppShapes.container(ContainerLevel.Pill)
    AppSurface(
        shape = shape,
        color = spec.containerColor,
        border = androidx.compose.foundation.BorderStroke(androidx.compose.ui.unit.Dp.Hairline, spec.borderColor),
        shadowElevation = 10.dp,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = spec.capsuleMinWidthDp.dp, max = 188.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GestureLevelIconSlot(
                icon = icon,
                tint = spec.accentColor,
                sizeDp = spec.iconSizeDp,
                glowColor = spec.accentColor.copy(alpha = 0.34f),
                isVolumeMuted = isVolumeMuted,
            )
            if (spec.showLabel) {
                AppText(
                    text = localizedGestureLevelLabel(spec.kind),
                    color = Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
                )
            }
            AnimatedGesturePercentText(
                percent = percent,
                color = spec.textColor,
                fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                fontWeight = FontWeight.Bold,
                label = "ios-gesture-level-percent",
                // Host-level GestureLevelStepHaptics already ticks for all themes.
                enableHaptic = false
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(spec.trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    spec.fillColor.copy(alpha = 0.7f),
                                    spec.fillColor
                                )
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun MiuixGestureLevelSlider(
    spec: GestureLevelOverlaySpec,
    icon: ImageVector,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val primaryColor = com.android.purebilibili.core.ui.AppSurfaceTokens.primary()
    // This is feedback for the player's gesture, so disable slider input while
    // retaining a readable active appearance over video.
    val sliderColors = SliderDefaults.sliderColors(
        disabledForegroundColor = if (spec.kind == GestureLevelKind.Brightness) spec.fillColor
            else androidx.compose.ui.graphics.lerp(primaryColor, Color.White, 0.30f),
        disabledBackgroundColor = Color.White.copy(alpha = 0.14f),
        disabledThumbColor = Color.White
    )
    top.yukonga.miuix.kmp.basic.Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = Color(0xFF16181D).copy(alpha = 0.72f),
        contentColor = Color.White,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            top.yukonga.miuix.kmp.basic.Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            val miuixGestureLabel = localizedGestureLevelLabel(spec.kind)
            Slider(
                value = progress,
                onValueChange = {},
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription = miuixGestureLabel
                        stateDescription = "${(progress * 100).roundToInt()}%"
                    },
                enabled = false,
                height = 20.dp,
                colors = sliderColors
            )
        }
    }
}

@Composable
private fun GestureLevelIconSlot(
    icon: ImageVector,
    tint: Color,
    sizeDp: Int,
    glowColor: Color,
    isVolumeMuted: Boolean? = null,
) {
    val standardMotion = AppMotionTokens.standardSpec<Float>()
    val emphasizedMotion = AppMotionTokens.emphasizedSpec<Float>()
    val expressiveMotion = AppMotionTokens.expressiveSpec<Float>()
    Box(
        modifier = Modifier.size((sizeDp + 16).dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(glowColor, CircleShape)
                .graphicsLayer { alpha = 0.9f }
        )
        if (isVolumeMuted != null) {
            com.android.purebilibili.core.ui.components.AppMorphingMuteIcon(
                isMuted = isVolumeMuted,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(sizeDp.dp),
            )
        } else {
            AnimatedContent(
                targetState = icon,
                transitionSpec = {
                    (fadeIn(standardMotion) +
                        scaleIn(initialScale = 0.8f, animationSpec = emphasizedMotion))
                        .togetherWith(
                            fadeOut(expressiveMotion) +
                                scaleOut(
                                    targetScale = 1.15f,
                                    animationSpec = standardMotion
                                )
                        )
                },
                label = "gesture-level-icon"
            ) { target ->
                AppIcon(
                    imageVector = target,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(sizeDp.dp)
                )
            }
        }
    }
}

@Composable
private fun GlassGestureLevelHaptics(
    kind: GestureLevelKind,
    progressProvider: () -> Float,
) {
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)
    val policy = remember(kind) { GlassGestureLevelHapticPolicy() }
    val latestProgressProvider by rememberUpdatedState(progressProvider)
    LaunchedEffect(kind, policy) {
        snapshotFlow { latestProgressProvider() }.collect { progress ->
            when (policy.update(progress, SystemClock.uptimeMillis())) {
                GlassLevelFeedback.Tick -> haptic(HapticType.GESTURE_STEP)
                GlassLevelFeedback.Major -> haptic(HapticType.LIGHT)
                GlassLevelFeedback.Boundary -> haptic(HapticType.MEDIUM)
                null -> Unit
            }
        }
    }
}

/** Theme-independent step feedback: 5% ticks, rate limited, with a latched limit signal. */
@Composable
private fun GestureLevelStepHaptics(
    style: GestureLevelOverlayStyle,
    kind: GestureLevelKind,
    percent: Int,
    active: Boolean
) {
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)
    val policy = remember(kind, style) { Md3GestureLevelHapticPolicy() }
    LaunchedEffect(active, percent, policy) {
        when (policy.update(percent, active, SystemClock.uptimeMillis())) {
            GestureLevelHapticFeedback.Tick -> haptic(HapticType.GESTURE_STEP)
            GestureLevelHapticFeedback.Boundary -> haptic(HapticType.LIGHT)
            null -> Unit
        }
    }
}

/** Convenience for non-BoxScope hosts (fullscreen / bangumi / offline). */
@Composable
fun GestureLevelOverlayContent(
    mode: VideoGestureMode,
    percent: Float,
    style: GestureLevelOverlayStyle,
    modifier: Modifier = Modifier
) {
    val kind = resolveGestureLevelKind(mode) ?: return
    val motionSpec = remember { resolveVideoGestureMotionSpec() }
    val brightnessColor = colorResource(R.color.player_brightness_accent)
    val colorScheme = MaterialTheme.colorScheme
    val miuixContainerColor = com.android.purebilibili.core.ui.AppSurfaceTokens.surfaceContainerHigh()
    val miuixContentColor = com.android.purebilibili.core.ui.AppSurfaceTokens.onSurface()
    val spec = remember(style, kind, percent, colorScheme, miuixContainerColor, miuixContentColor, brightnessColor) {
        resolveGestureLevelOverlaySpec(
            style = style,
            kind = kind,
            percent = percent,
            brightnessColor = brightnessColor,
            colorScheme = colorScheme,
            miuixContainerColor = miuixContainerColor,
            miuixContentColor = miuixContentColor
        )
    }
    val progress by animateFloatAsState(
        targetValue = percent.coerceIn(0f, 1f),
        animationSpec = tween(motionSpec.levelProgressDurationMillis),
        label = "gesture-level-progress-content"
    )
    val icon = resolveGestureLevelIcon(style = style, kind = kind, percent = percent)
    val percentInt = (percent.coerceIn(0f, 1f) * 100f).roundToInt().coerceIn(0, 100)
    GestureLevelStepHaptics(
        style = style,
        kind = kind,
        percent = percentInt,
        active = true
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when (style) {
            GestureLevelOverlayStyle.Md3 -> Md3GestureLevelIndicator(
                spec = spec,
                icon = icon,
                progress = { percent.coerceIn(0f, 1f) },
                percent = percentInt,
                modifier = Modifier.fillMaxSize()
            )
            GestureLevelOverlayStyle.Ios -> IosGestureLevelCapsule(
                spec = spec,
                icon = icon,
                progress = progress,
                percent = percentInt,
                isVolumeMuted = if (kind == GestureLevelKind.Volume) percent < 0.01f else null,
            )
            GestureLevelOverlayStyle.Miuix -> MiuixGestureLevelSlider(
                spec = spec,
                icon = icon,
                progress = percent.coerceIn(0f, 1f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top))
                    .padding(horizontal = 16.dp)
                    .padding(top = spec.topInsetDp.dp)
                    .width(200.dp)
            )
        }
    }
}

/**
 * 上滑/下滑进入全屏的拖动跟随提示：进度驱动透明度与轻微缩放，
 * 让 50dp 松手阈值触发与手指运动衔接。仅在拖动方向与触发方向一致时出现。
 */
@Composable
fun BoxScope.SwipeToFullscreenHint(
    visible: Boolean,
    progressProvider: () -> Float,
    isFullscreen: Boolean,
    modifier: Modifier = Modifier,
    isMinimize: Boolean = false,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(
                WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
            )
            .padding(top = 48.dp),
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.62f))
                .graphicsLayer {
                    val fraction = progressProvider().coerceIn(0f, 1f)
                    alpha = 0.45f + 0.55f * fraction
                    val scale = 0.92f + 0.08f * fraction
                    scaleX = scale
                    scaleY = scale
                }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppIcon(
                imageVector = when {
                    isMinimize -> Icons.Outlined.ArrowDownward
                    isFullscreen -> Icons.Rounded.FullscreenExit
                    else -> Icons.Rounded.Fullscreen
                },
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            AppText(
                text = stringResource(
                    when {
                        isMinimize -> R.string.w9v_gesture_release_minimize
                        isFullscreen -> R.string.w9v_gesture_release_exit_fs
                        else -> R.string.w9v_gesture_release_enter_fs
                    }
                ),
                color = Color.White,
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
    }
}

/**
 * 横屏全屏中部上下滑动切换合集/分P的跟手提示胶囊。
 * 进度读取延后到 graphicsLayer 阶段，避免拖动期间逐帧触发组合重组。
 */
@Composable
fun BoxScope.SwipeSwitchEpisodeHint(
    visible: Boolean,
    progressProvider: () -> Float,
    isSwipeUp: Boolean,
    targetLabel: String?,
    hasTarget: Boolean,
    thresholdReached: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(
                WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
            )
            .padding(top = 48.dp),
    ) {
        val text = when {
            !hasTarget -> stringResource(
                if (isSwipeUp) R.string.vp_ov_last_episode else R.string.vp_ov_first_episode
            )
            isSwipeUp && thresholdReached -> stringResource(
                R.string.vp_gesture_release_next_episode,
                targetLabel.orEmpty(),
            )
            isSwipeUp -> stringResource(
                R.string.vp_gesture_swipe_next_episode,
                targetLabel.orEmpty(),
            )
            thresholdReached -> stringResource(
                R.string.vp_gesture_release_prev_episode,
                targetLabel.orEmpty(),
            )
            else -> stringResource(
                R.string.vp_gesture_swipe_prev_episode,
                targetLabel.orEmpty(),
            )
        }
        Row(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.68f))
                .graphicsLayer {
                    val fraction = progressProvider().coerceIn(0f, 1f)
                    alpha = 0.50f + 0.50f * fraction
                    val scale = 0.94f + 0.06f * fraction
                    scaleX = scale
                    scaleY = scale
                }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppIcon(
                imageVector = if (isSwipeUp) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            AppText(
                text = text,
                color = Color.White,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 横屏全屏上下滑动切换合集/分P时的全屏跟手预览层：
 * 紧贴当前播放画面上/下边缘同步滑入目标集封面、标题、UP主与集数徽标，
 * 位移完全在 graphicsLayer 阶段读取，拖动与松手动画期间零重组。
 */
@Composable
fun BoxScope.SwipeSwitchEpisodePreviewSheet(
    title: String,
    coverUrl: String,
    ownerName: String,
    ownerFace: String,
    badgeText: String,
    isSwipeUp: Boolean,
    offsetYProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val fixedCover = remember(coverUrl) {
        com.android.purebilibili.core.util.FormatUtils.fixImageUrl(coverUrl)
    }
    val fixedFace = remember(ownerFace) {
        com.android.purebilibili.core.util.FormatUtils.fixImageUrl(ownerFace)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val height = size.height
                val offset = kotlin.math.round(offsetYProvider())
                translationY = if (isSwipeUp) height + offset else -height + offset
            }
            .background(Color.Black),
    ) {
        if (fixedCover.isNotEmpty()) {
            com.android.purebilibili.core.ui.components.PageAwareAsyncImage(
                model = fixedCover,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopStart)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.72f),
                            Color.Black.copy(alpha = 0.34f),
                            Color.Transparent,
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(WindowInsets.displayCutout)
                )
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppText(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 520.dp),
            )
            if (ownerName.isNotBlank() || badgeText.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (ownerName.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(
                                    start = if (fixedFace.isNotEmpty()) 4.dp else 10.dp,
                                    end = 10.dp,
                                    top = 4.dp,
                                    bottom = 4.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (fixedFace.isNotEmpty()) {
                                com.android.purebilibili.core.ui.components.PageAwareAsyncImage(
                                    model = fixedFace,
                                    contentDescription = null,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape),
                                )
                            }
                            AppText(
                                text = ownerName,
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (badgeText.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            AppText(
                                text = badgeText,
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
