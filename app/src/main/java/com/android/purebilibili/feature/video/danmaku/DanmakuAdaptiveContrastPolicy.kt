package com.android.purebilibili.feature.video.danmaku

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.android.purebilibili.core.store.danmaku.DANMAKU_TEXT_COLOR_AUTO_CONTRAST
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

private const val ADAPTIVE_SAMPLE_WIDTH = 32
private const val ADAPTIVE_SAMPLE_HEIGHT = 18
private const val ADAPTIVE_SAMPLE_INTERVAL_MS = 650L
private const val ADAPTIVE_LIGHT_ENTER_LUMA = 0.62f
private const val ADAPTIVE_LIGHT_EXIT_LUMA = 0.48f

internal const val DANMAKU_ADAPTIVE_DARK_TEXT_COLOR = 0xFF141414.toInt()
internal const val DANMAKU_ADAPTIVE_LIGHT_STROKE_COLOR = 0xE6FFFFFF.toInt()
internal const val DANMAKU_ADAPTIVE_LIGHT_TEXT_COLOR = Color.WHITE
internal const val DANMAKU_DEFAULT_STROKE_COLOR = Color.BLACK

internal data class DanmakuResolvedPalette(
    val textColorOverride: Int,
    val strokeColor: Int,
)

internal fun isDanmakuAutoContrastColor(configuredTextColor: Int): Boolean =
    configuredTextColor == DANMAKU_TEXT_COLOR_AUTO_CONTRAST

internal fun resolveDanmakuTextPalette(
    configuredTextColor: Int,
    lightBackground: Boolean,
): DanmakuResolvedPalette {
    if (!isDanmakuAutoContrastColor(configuredTextColor)) {
        return DanmakuResolvedPalette(
            textColorOverride = configuredTextColor,
            strokeColor = DANMAKU_DEFAULT_STROKE_COLOR,
        )
    }
    return if (lightBackground) {
        DanmakuResolvedPalette(
            textColorOverride = DANMAKU_ADAPTIVE_DARK_TEXT_COLOR,
            strokeColor = DANMAKU_ADAPTIVE_LIGHT_STROKE_COLOR,
        )
    } else {
        DanmakuResolvedPalette(
            textColorOverride = DANMAKU_ADAPTIVE_LIGHT_TEXT_COLOR,
            strokeColor = DANMAKU_DEFAULT_STROKE_COLOR,
        )
    }
}

internal fun resolveDanmakuAdaptiveLuminance(
    pixels: IntArray,
    width: Int,
    height: Int,
    displayAreaRatio: Float,
): Float {
    if (width <= 0 || height <= 0 || pixels.size < width * height) return 0f
    val clampedArea = displayAreaRatio.coerceIn(0.125f, 1f)
    val sampledRows = (height * clampedArea).toInt().coerceIn(1, height)
    val count = width * sampledRows
    var lumaSum = 0.0
    for (i in 0 until count) {
        val argb = pixels[i]
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        lumaSum += (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
    }
    return (lumaSum / count).toFloat().coerceIn(0f, 1f)
}

internal fun resolveDanmakuAdaptiveLightBackground(
    luminance: Float,
    previousLightBackground: Boolean,
): Boolean = when {
    !luminance.isFinite() -> previousLightBackground
    previousLightBackground -> luminance > ADAPTIVE_LIGHT_EXIT_LUMA
    else -> luminance >= ADAPTIVE_LIGHT_ENTER_LUMA
}

@Composable
internal fun rememberDanmakuAdaptiveLightBackground(
    enabled: Boolean,
    videoSurfaceView: View?,
    displayAreaRatio: Float,
): Boolean {
    val visualWorkActive = rememberVisualWorkActive()
    val latestDisplayArea by rememberUpdatedState(displayAreaRatio)
    var lightBackground by remember { mutableStateOf(false) }

    LaunchedEffect(enabled, visualWorkActive, videoSurfaceView) {
        if (!enabled) {
            lightBackground = false
            return@LaunchedEffect
        }
        if (!visualWorkActive || videoSurfaceView == null) return@LaunchedEffect
        val bitmap = Bitmap.createBitmap(
            ADAPTIVE_SAMPLE_WIDTH,
            ADAPTIVE_SAMPLE_HEIGHT,
            Bitmap.Config.ARGB_8888,
        )
        val pixels = IntArray(ADAPTIVE_SAMPLE_WIDTH * ADAPTIVE_SAMPLE_HEIGHT)
        val handler = Handler(Looper.getMainLooper())
        // PixelCopy has no cancellation API; do not call bitmap.recycle() on coroutine cancellation
        // while a GPU copy callback may still hold a reference to this tiny 32x18 bitmap.
        while (isActive) {
            val copied = captureVideoSurfaceSample(videoSurfaceView, bitmap, handler)
            if (copied) {
                val luma = withContext(Dispatchers.Default) {
                    bitmap.getPixels(
                        pixels,
                        0,
                        ADAPTIVE_SAMPLE_WIDTH,
                        0,
                        0,
                        ADAPTIVE_SAMPLE_WIDTH,
                        ADAPTIVE_SAMPLE_HEIGHT,
                    )
                    resolveDanmakuAdaptiveLuminance(
                        pixels = pixels,
                        width = ADAPTIVE_SAMPLE_WIDTH,
                        height = ADAPTIVE_SAMPLE_HEIGHT,
                        displayAreaRatio = latestDisplayArea,
                    )
                }
                val nextLight = resolveDanmakuAdaptiveLightBackground(luma, lightBackground)
                if (nextLight != lightBackground) {
                    lightBackground = nextLight
                }
            }
            delay(ADAPTIVE_SAMPLE_INTERVAL_MS)
        }
    }

    return lightBackground
}

private suspend fun captureVideoSurfaceSample(
    surfaceView: View,
    destination: Bitmap,
    handler: Handler,
): Boolean {
    if (!surfaceView.isAttachedToWindow || surfaceView.width <= 0 || surfaceView.height <= 0) {
        return false
    }
    return when (surfaceView) {
        is TextureView -> {
            if (!surfaceView.isAvailable) false
            else runCatching { surfaceView.getBitmap(destination) != null }.getOrDefault(false)
        }
        is SurfaceView -> {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
            val holder = surfaceView.holder
            if (!holder.surface.isValid) return false
            suspendCancellableCoroutine { continuation ->
                try {
                    PixelCopy.request(
                        surfaceView,
                        destination,
                        { result ->
                            if (continuation.isActive) {
                                continuation.resume(result == PixelCopy.SUCCESS)
                            }
                        },
                        handler,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    if (continuation.isActive) {
                        continuation.resume(false)
                    }
                }
            }
        }
        else -> false
    }
}
