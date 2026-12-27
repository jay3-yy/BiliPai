package com.android.purebilibili.feature.home.components

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.view.PixelCopy
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntRect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.LocalFoldableChromeBackdropPaused
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val ADAPTIVE_READABILITY_SAMPLE_WIDTH = 24
private const val ADAPTIVE_READABILITY_SAMPLE_HEIGHT = 8
private const val ADAPTIVE_READABILITY_LIGHT_TO_DARK_THRESHOLD = 0.58f
private const val ADAPTIVE_READABILITY_DARK_TO_LIGHT_THRESHOLD = 0.42f
private val adaptiveReadabilityPixelCopyThread by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
    HandlerThread("LiquidGlassReadability", Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
}
private val adaptiveReadabilityPixelCopyHandler by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
    Handler(adaptiveReadabilityPixelCopyThread.looper)
}
private val adaptiveReadabilityPixelCopyMutex = Mutex()

internal enum class LiquidGlassAdaptiveForegroundTone {
    DARK,
    LIGHT,
}

internal fun resolveLiquidGlassAdaptiveForegroundTone(
    previous: LiquidGlassAdaptiveForegroundTone?,
    backgroundLuminance: Float,
): LiquidGlassAdaptiveForegroundTone {
    val luminance = backgroundLuminance.coerceIn(0f, 1f)
    return when (previous) {
        null -> if (luminance >= 0.5f) {
            LiquidGlassAdaptiveForegroundTone.DARK
        } else {
            LiquidGlassAdaptiveForegroundTone.LIGHT
        }
        LiquidGlassAdaptiveForegroundTone.DARK ->
            if (luminance < ADAPTIVE_READABILITY_DARK_TO_LIGHT_THRESHOLD) {
                LiquidGlassAdaptiveForegroundTone.LIGHT
            } else {
                previous
            }
        LiquidGlassAdaptiveForegroundTone.LIGHT ->
            if (luminance > ADAPTIVE_READABILITY_LIGHT_TO_DARK_THRESHOLD) {
                LiquidGlassAdaptiveForegroundTone.DARK
            } else {
                previous
            }
    }
}

@Stable
internal class LiquidGlassAdaptiveReadabilityState {
    internal var sampleBounds: IntRect? by mutableStateOf(null)
        private set

    internal var inViewport by mutableStateOf(false)

    internal var foregroundTone: LiquidGlassAdaptiveForegroundTone? by mutableStateOf(null)
        private set

    internal fun updateBounds(bounds: ComposeRect) {
        val left = bounds.left.roundToInt()
        val top = bounds.top.roundToInt()
        val right = bounds.right.roundToInt()
        val bottom = bounds.bottom.roundToInt()
        val previous = sampleBounds
        if (previous != null && previous.left == left && previous.top == top &&
            previous.right == right && previous.bottom == bottom
        ) return
        sampleBounds = if (right > left && bottom > top) {
            IntRect(left, top, right, bottom)
        } else {
            null
        }
    }

    internal fun updateLuminance(region: IntRect, luminance: Float) {
        if (!inViewport || sampleBounds !== region) return
        foregroundTone = resolveLiquidGlassAdaptiveForegroundTone(
            previous = foregroundTone,
            backgroundLuminance = luminance,
        )
    }
}

@Composable
internal fun rememberLiquidGlassAdaptiveReadabilityState(
    enabled: Boolean,
    samplingAllowed: Boolean = true,
): LiquidGlassAdaptiveReadabilityState {
    val state = remember(enabled) { LiquidGlassAdaptiveReadabilityState() }
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !samplingAllowed ||
        !LocalChromeBackdropRecordingAllowed.current || LocalFoldableChromeBackdropPaused.current ||
        !com.android.purebilibili.core.ui.rememberVisualWorkActive()
    ) return state
    val context = LocalContext.current
    val activity = remember(context) { context.findLiquidGlassHostActivity() } ?: return state
    val tier = LocalGlassQualityTier.current
    val feedScrolling = com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress.current
    val motionLocked = com.android.purebilibili.core.ui.HighPriorityMotionLock.isActive.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.LaunchedEffect(activity, lifecycle, state, tier, feedScrolling, motionLocked) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow {
                !motionLocked.value && tier.value.allowsRealtimeBackdrop && state.inViewport && state.sampleBounds != null
            }.collectLatest { active ->
                if (active) sampleVisibleChrome(activity, state) { feedScrolling.value }
            }
        }
    }
    return state
}

private suspend fun sampleVisibleChrome(
    activity: Activity,
    state: LiquidGlassAdaptiveReadabilityState,
    isScrolling: () -> Boolean,
) {
    val decorView = activity.window.decorView
    val bitmap = Bitmap.createBitmap(
        ADAPTIVE_READABILITY_SAMPLE_WIDTH,
        ADAPTIVE_READABILITY_SAMPLE_HEIGHT,
        Bitmap.Config.ARGB_8888,
    )
    val pixels = IntArray(bitmap.width * bitmap.height)
    val draws = Channel<Unit>(Channel.CONFLATED)
    // 采样等待期间只需一次唤醒。提交拷贝前重新放行，保留拷贝过程中出现的下一帧。
    var pending = true
    draws.trySend(Unit)
    val stopObserving = observeLiquidGlassReadabilityDraws(decorView.viewTreeObserver) {
        if (!pending) {
            pending = true
            draws.trySend(Unit)
        }
    }
    try {
        sampleLiquidGlassReadabilityOnDraw(draws, SystemClock::uptimeMillis) {
            if (isScrolling()) {
                androidx.compose.runtime.snapshotFlow { isScrolling() }.first { !it }
            }
            adaptiveReadabilityPixelCopyMutex.withLock {
                pending = false
                val region = state.sampleBounds ?: return@withLock
                val width = decorView.width
                val height = decorView.height
                val source = region.clampedTo(width, height) ?: return@withLock
                val luminance = sampleWindowLuminance(activity, source, bitmap, pixels)
                currentCoroutineContext().ensureActive()
                if (luminance != null && decorView.width == width && decorView.height == height) {
                    state.updateLuminance(region, luminance)
                }
            }
        }
    } finally {
        stopObserving()
        draws.close()
        bitmap.recycle()
    }
}

internal fun Modifier.trackLiquidGlassAdaptiveReadability(
    state: LiquidGlassAdaptiveReadabilityState,
    enabled: Boolean,
): Modifier = if (enabled) {
    onGloballyPositioned { coordinates ->
        val bounds = coordinates.boundsInWindow()
        val viewport = coordinates.findRootCoordinates().boundsInWindow()
        state.inViewport = coordinates.isAttached && bounds.width > 0f && bounds.height > 0f && bounds.overlaps(viewport)
        state.updateBounds(bounds)
    }
} else {
    this
}

@Composable
internal fun rememberLiquidGlassAdaptiveContentColorState(
    stableColor: Color,
    state: LiquidGlassAdaptiveReadabilityState,
    enabled: Boolean,
    contrastBackgroundColor: Color? = null,
): State<Color> {
    val sampledColor = if (enabled) {
        when (state.foregroundTone) {
            LiquidGlassAdaptiveForegroundTone.DARK -> Color.Black.copy(alpha = 0.90f)
            LiquidGlassAdaptiveForegroundTone.LIGHT -> Color.White.copy(alpha = 0.96f)
            null -> stableColor
        }
    } else {
        stableColor
    }
    val targetColor = remember(sampledColor, stableColor, contrastBackgroundColor) {
        resolveLiquidGlassContrastGuardedForeground(
            sampledColor = sampledColor,
            stableColor = stableColor,
            backgroundColor = contrastBackgroundColor,
        )
    }
    if (!com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current ||
        com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
    ) return rememberUpdatedState(targetColor)
    return animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 240),
        label = "liquidGlassAdaptiveContentColor",
    )
}

@Composable
internal fun rememberLiquidGlassAdaptiveContentColor(
    stableColor: Color,
    state: LiquidGlassAdaptiveReadabilityState,
    enabled: Boolean,
    contrastBackgroundColor: Color? = null,
): Color = rememberLiquidGlassAdaptiveContentColorState(
    stableColor = stableColor,
    state = state,
    enabled = enabled,
    contrastBackgroundColor = contrastBackgroundColor,
).value

internal fun resolveLiquidGlassContrastGuardedForeground(
    sampledColor: Color,
    stableColor: Color,
    backgroundColor: Color?,
    minimumContrastRatio: Float = 3f,
): Color {
    val background = backgroundColor ?: return sampledColor
    if (liquidGlassContrastRatio(sampledColor, background) >= minimumContrastRatio) {
        return sampledColor
    }
    if (liquidGlassContrastRatio(stableColor, background) >= minimumContrastRatio) {
        return stableColor
    }
    return listOf(Color.Black, Color.White)
        .maxBy { candidate -> liquidGlassContrastRatio(candidate, background) }
}

private fun liquidGlassContrastRatio(foreground: Color, background: Color): Float {
    val fg = foreground.luminance()
    val bg = background.luminance()
    val lighter = maxOf(fg, bg)
    val darker = minOf(fg, bg)
    return (lighter + 0.05f) / (darker + 0.05f)
}

private suspend fun sampleWindowLuminance(
    activity: Activity,
    sourceBounds: Rect,
    bitmap: Bitmap,
    pixels: IntArray,
): Float? = withContext(NonCancellable) {
    // 等 PixelCopy 回调后才结束会话，避免取消时回收仍在写入的缓冲。
    suspendCoroutine { continuation ->
        try {
            PixelCopy.request(
                activity.window,
                sourceBounds,
                bitmap,
                { result ->
                    val luminance = if (result == PixelCopy.SUCCESS) bitmap.averageRelativeLuminance(pixels) else null
                    continuation.resume(luminance)
                },
                adaptiveReadabilityPixelCopyHandler,
            )
        } catch (_: IllegalArgumentException) {
            continuation.resume(null)
        }
    }
}

private fun Bitmap.averageRelativeLuminance(pixels: IntArray): Float {
    getPixels(pixels, 0, width, 0, 0, width, height)
    return averageLiquidGlassLuminance(pixels)
}

// PixelCopy 固定输出 8 位 sRGB，每个通道值只需线性化一次。
private object LinearSrgb {
    val channels = DoubleArray(256) { byte ->
        val value = byte / 255.0
        if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }
}

internal fun averageLiquidGlassLuminance(pixels: IntArray): Float {
    if (pixels.isEmpty()) return 0.5f
    val linear = LinearSrgb.channels
    var total = 0.0
    for (pixel in pixels) {
        total += 0.2126 * linear[(pixel ushr 16) and 255] +
            0.7152 * linear[(pixel ushr 8) and 255] +
            0.0722 * linear[pixel and 255]
    }
    return (total / pixels.size).toFloat().coerceIn(0f, 1f)
}

private fun IntRect.clampedTo(width: Int, height: Int): Rect? {
    if (width <= 0 || height <= 0) return null
    val clamped = Rect(
        left.coerceIn(0, width),
        top.coerceIn(0, height),
        right.coerceIn(0, width),
        bottom.coerceIn(0, height),
    )
    return clamped.takeIf { it.width() > 0 && it.height() > 0 }
}

private tailrec fun Context.findLiquidGlassHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findLiquidGlassHostActivity()
    else -> null
}
