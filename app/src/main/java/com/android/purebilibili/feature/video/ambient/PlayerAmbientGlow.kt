package com.android.purebilibili.feature.video.ambient

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import android.graphics.BitmapShader
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.os.Build
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import android.os.SystemClock
import kotlin.math.roundToInt

private const val AMBIENT_TRANSITION_FRAME_STEP_NS = 33_333_333L

/** Reads changing images and fade progress only in draw; has no input semantics. */
@Composable
internal fun PlayerAmbientGlow(presentation: AmbientPresentation, fullscreen: Boolean, modifier: Modifier = Modifier) {
    val visualActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    val motionAllowed = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current &&
        !com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
    val painter = remember { AmbientEdgePainter() }
    val visibilityAlpha = remember(presentation) { Animatable(0f) }
    LaunchedEffect(presentation, visualActive, motionAllowed) {
        var epoch = presentation.epoch
        snapshotFlow {
            val frame = presentation.current
            AmbientVisibilityTarget(frame != null, presentation.visibilityGate(),
                visualActive && presentation.visible && frame != null && frame.refreshGeneration >= presentation.requiredRefresh,
                presentation.epoch)
        }.collectLatest { (hasFrame, gateOpen, show, nextEpoch) ->
            if (epoch != nextEpoch) {
                epoch = nextEpoch
                visibilityAlpha.snapTo(0f)
            }
            if (!hasFrame || !gateOpen || !visualActive) {
                // Shared-card motion must never carry an external halo. Recovery waits
                // for a fresh sample and then fades in; old video frames are not retained.
                visibilityAlpha.snapTo(0f)
            } else if (!motionAllowed) {
                visibilityAlpha.snapTo(if (show) 1f else 0f)
            } else {
                visibilityAlpha.animateTo(if (show) 1f else 0f,
                    tween(durationMillis = if (show) 180 else 80, easing = LinearEasing))
            }
        }
    }
    var drawTime by remember { mutableLongStateOf(0L) }
    var originInWindow by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(presentation, visualActive, motionAllowed) {
        snapshotFlow { Triple(presentation.frames, presentation.visible && presentation.visibilityGate(), presentation.failureFadeAt) }
            .collectLatest { (pair, visible, failureTime) ->
                val frame = pair.current
                val frameTime = frame?.atMs
                val transitionMs = frame?.transitionMs ?: 180L
                val hasTransition = pair.previous != null || failureTime != null
                if (frameTime != null && visible && visualActive && motionAllowed && hasTransition) {
                    val until = maxOf(frameTime + transitionMs, (failureTime ?: 0L) + 200L)
                    // 仅在有限过渡期内按 VSync 对齐且节流到 ~30fps，兼顾不锯齿与减少 120Hz 重绘/LTPO 唤醒；
                    // 到达截止时间立刻退出循环，静止与不可见状态零帧任务。
                    // 始终写入真实单调墙钟时间（绝不写入未来时间戳 until），防止新帧提前到达时
                    // 首帧进度超前、下一 VSync 又回跳导致的闪烁抖动。
                    var lastDrawNanos = 0L
                    while (true) {
                        val frameNanos = withFrameNanos { it }
                        val now = SystemClock.elapsedRealtime()
                        if (now >= until) {
                            drawTime = maxOf(drawTime, now)
                            break
                        }
                        if (lastDrawNanos == 0L || frameNanos - lastDrawNanos >= AMBIENT_TRANSITION_FRAME_STEP_NS) {
                            lastDrawNanos = frameNanos
                            drawTime = maxOf(drawTime, now)
                        }
                    }
                }
            }
    }
    val backgroundLuminance = com.android.purebilibili.core.ui.AppSurfaceTokens.background().luminance()
    val inlineGlowStrength = if (backgroundLuminance > 0.5f) 0.45f else 1f
    Canvas(modifier.onGloballyPositioned { originInWindow = it.positionInWindow() }) {
        // 订阅视频表面布局修订号，窗口/尺寸变化后当帧重绘对齐，避免光晕蒙版滞后跳动。
        presentation.videoBoundsRevision
        val pair = presentation.frames
        val current = pair.current
        if (current == null) {
            painter.clearImages()
            return@Canvas
        }
        if (!visualActive || !presentation.visibilityGate() || visibilityAlpha.value <= 0f) return@Canvas
        val previous = pair.previous
        val progress = computeAmbientTransitionProgress(
            drawTimeMs = drawTime,
            frameAtMs = current.atMs,
            transitionMs = current.transitionMs,
            hasPrevious = previous != null,
            motionAllowed = motionAllowed,
        )
        val failure = computeAmbientFailureFactor(
            drawTimeMs = drawTime,
            failureFadeAtMs = presentation.failureFadeAt,
            motionAllowed = motionAllowed,
        )
        val aspect = presentation.aspectRatio.coerceAtLeast(0.01f)
        val video = if (fullscreen) {
            val measuredVideo = presentation.videoBoundsInWindow()?.translate(-originInWindow)
            val w = minOf(size.width, size.height * aspect)
            val h = minOf(size.height, size.width / aspect)
            measuredVideo ?: Rect((size.width - w) / 2, (size.height - h) / 2, (size.width + w) / 2, (size.height + h) / 2)
        } else presentation.inlineBoundsInWindow?.translate(-originInWindow)
            ?: Rect(0f, 0f, size.width, size.height)
        val viewport = Rect(0f, 0f, size.width, size.height)
        val spread = if (fullscreen) AmbientGlowInsets(
            left = video.left.coerceAtLeast(0f) * 1.25f,
            top = video.top.coerceAtLeast(0f) * 1.25f,
            right = (size.width - video.right).coerceAtLeast(0f) * 1.25f,
            bottom = (size.height - video.bottom).coerceAtLeast(0f) * 1.25f,
        //  [内联环境光] 手机详情页视频满宽，顶部/左右本无扩散空间；底部光晕压在
        //  浅色内容区上读起来像阴影/脏渐变，按反馈取消底部扩散（bottom=0 时
        //  底边与底角蒙版尺寸为 0，直接跳过绘制）。平板等留白布局的侧面光晕保留。
        ) else AmbientGlowInsets(
            left = 30.dp.toPx(),
            top = 30.dp.toPx(),
            right = 30.dp.toPx(),
            bottom = 0f,
        )
        val opacity = if (fullscreen) {
            (presentation.opacity * 1.6f).coerceAtMost(0.72f)
        } else {
            //  [内联环境光] 浅色背景下光晕是"深色压白底"，读起来像污渍而非光；
            //  降档保留氛围，深色主题维持原强度。
            presentation.opacity * inlineGlowStrength
        }
        // The host owns real layout space; no drawing behind the title/comments.
        clipRect(0f, 0f, size.width, size.height) {
            clipRect(video.left, video.top, video.right, video.bottom, ClipOp.Difference) {
                drawIntoCanvas { canvas ->
                    painter.draw(canvas.nativeCanvas, viewport, video, spread, fullscreen,
                        current, previous, progress, opacity * failure * visibilityAlpha.value)
                }
            }
        }
    }
}

private data class AmbientVisibilityTarget(val hasFrame: Boolean, val gateOpen: Boolean, val show: Boolean, val epoch: Long)

internal fun computeAmbientTransitionProgress(
    drawTimeMs: Long,
    frameAtMs: Long,
    transitionMs: Long,
    hasPrevious: Boolean,
    motionAllowed: Boolean,
): Float {
    if (!hasPrevious || !motionAllowed || transitionMs <= 0L) return 1f
    return ((drawTimeMs - frameAtMs) / transitionMs.toFloat()).coerceIn(0f, 1f)
}

internal fun computeAmbientFailureFactor(
    drawTimeMs: Long,
    failureFadeAtMs: Long?,
    motionAllowed: Boolean,
): Float {
    val startMs = failureFadeAtMs ?: return 1f
    if (!motionAllowed) return 0f
    return 1f - ((drawTimeMs - startMs) / 200f).coerceIn(0f, 1f)
}

internal data class AmbientGlowInsets(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    companion object {
        fun uniform(value: Float) = AmbientGlowInsets(value, value, value, value)
    }
}

internal data class AmbientEdgeGeometry(
    val bounds: Rect,
    val source: Rect,
    val flipX: Boolean = false,
    val flipY: Boolean = false,
)

private const val FULLSCREEN_EDGE_SAMPLE_DEPTH = 0.16f

/** Computes normalized source strips for ambient edges and corners.
 * Fullscreen mirrors the outermost content strip outward across the full perpendicular span
 * so adjacent edges and corners share exact border coordinates without sampling seams.
 */
internal fun computeAmbientEdgeGeometries(
    video: Rect,
    spread: AmbientGlowInsets,
    fullscreen: Boolean,
): List<AmbientEdgeGeometry> {
    val l = video.left; val t = video.top; val r = video.right; val b = video.bottom
    val sl = spread.left; val st = spread.top; val sr = spread.right; val sb = spread.bottom
    return buildList {
        fun addEdge(bounds: Rect, source: Rect, flipX: Boolean, flipY: Boolean) {
            if (bounds.width <= 0f || bounds.height <= 0f) return
            add(AmbientEdgeGeometry(bounds, source, flipX = flipX, flipY = flipY))
        }
        if (fullscreen) {
            val d = FULLSCREEN_EDGE_SAMPLE_DEPTH
            addEdge(Rect(l, t - st, r, t), Rect(0f, 0f, 1f, d), flipX = false, flipY = true)
            addEdge(Rect(l, b, r, b + sb), Rect(0f, 1f - d, 1f, 1f), flipX = false, flipY = true)
            addEdge(Rect(l - sl, t, l, b), Rect(0f, 0f, d, 1f), flipX = true, flipY = false)
            addEdge(Rect(r, t, r + sr, b), Rect(1f - d, 0f, 1f, 1f), flipX = true, flipY = false)
            addEdge(Rect(l - sl, t - st, l, t), Rect(0f, 0f, d, d), flipX = true, flipY = true)
            addEdge(Rect(r, t - st, r + sr, t), Rect(1f - d, 0f, 1f, d), flipX = true, flipY = true)
            addEdge(Rect(l - sl, b, l, b + sb), Rect(0f, 1f - d, d, 1f), flipX = true, flipY = true)
            addEdge(Rect(r, b, r + sr, b + sb), Rect(1f - d, 1f - d, 1f, 1f), flipX = true, flipY = true)
        } else {
            // Inline keeps the 10–22% inward strip (78–90% on the opposite side).
            addEdge(Rect(l, t - st, r, t), Rect(0.22f, 0.10f, 0.78f, 0.22f), flipX = false, flipY = false)
            addEdge(Rect(l, b, r, b + sb), Rect(0.22f, 0.78f, 0.78f, 0.90f), flipX = false, flipY = false)
            addEdge(Rect(l - sl, t, l, b), Rect(0.10f, 0.22f, 0.22f, 0.78f), flipX = false, flipY = false)
            addEdge(Rect(r, t, r + sr, b), Rect(0.78f, 0.22f, 0.90f, 0.78f), flipX = false, flipY = false)
            addEdge(Rect(l - sl, t - st, l, t), Rect(0.10f, 0.10f, 0.22f, 0.22f), flipX = false, flipY = false)
            addEdge(Rect(r, t - st, r + sr, t), Rect(0.78f, 0.10f, 0.90f, 0.22f), flipX = false, flipY = false)
            addEdge(Rect(l - sl, b, l, b + sb), Rect(0.10f, 0.78f, 0.22f, 0.90f), flipX = false, flipY = false)
            addEdge(Rect(r, b, r + sr, b + sb), Rect(0.78f, 0.78f, 0.90f, 0.90f), flipX = false, flipY = false)
        }
    }
}

private data class AmbientEdgeRegion(
    val bounds: Rect,
    val mask: Shader,
    val source: Rect,
    val flipX: Boolean,
    val flipY: Boolean,
)

private const val BLEND_BUFFER_SLOTS = 3

/** Viewport-clipped edge layers blend frames before masking to keep brightness constant.
 * Fullscreen mirrors blurred outer edge strips outward with dithering and smooth falloff.
 */
private class AmbientEdgePainter {
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val blendSrcPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
    }
    private val blendOverPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val blendDestRect = android.graphics.Rect()
    private val blendBitmaps = arrayOfNulls<android.graphics.Bitmap>(BLEND_BUFFER_SLOTS)
    private val blendCanvases = arrayOfNulls<android.graphics.Canvas>(BLEND_BUFFER_SLOTS)
    private var blendSlot = 0
    private var lastBlendPrevious: androidx.compose.ui.graphics.ImageBitmap? = null
    private var lastBlendCurrent: androidx.compose.ui.graphics.ImageBitmap? = null
    private var lastBlendAlphaInt = -1
    private var blendedRegionShaders: List<Shader> = emptyList()
    private val matrix = Matrix()
    private val sourceRect = RectF()
    private val destinationRect = RectF()
    private var currentImage: androidx.compose.ui.graphics.ImageBitmap? = null
    private var previousImage: androidx.compose.ui.graphics.ImageBitmap? = null
    private var currentRegionShaders: List<Shader> = emptyList()
    private var previousRegionShaders: List<Shader> = emptyList()
    private var maskVideo: Rect? = null
    private var maskSpread: AmbientGlowInsets? = null
    private var maskFullscreen = false
    private var masks: List<AmbientEdgeRegion> = emptyList()

    fun clearImages() {
        currentImage = null
        previousImage = null
        currentRegionShaders = emptyList()
        previousRegionShaders = emptyList()
        lastBlendPrevious = null
        lastBlendCurrent = null
        lastBlendAlphaInt = -1
        blendedRegionShaders = emptyList()
        for (i in 0 until BLEND_BUFFER_SLOTS) {
            blendBitmaps[i] = null
            blendCanvases[i] = null
        }
        imagePaint.shader = null
    }

    private fun buildRegionShaders(
        bitmap: android.graphics.Bitmap?,
        regions: List<AmbientEdgeRegion>,
    ): List<Shader> {
        if (bitmap == null || regions.isEmpty()) return emptyList()
        val width = bitmap.width
        val height = bitmap.height
        return regions.map { region ->
            // 每块边缘持有独立 BitmapShader + 固定矩阵后再合成 ComposeShader，
            // 避免共享 Shader 变更矩阵时父级 ComposeShader 缓存未失效，同时完全免去逐帧 saveLayer。
            val bitmapShader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                bitmapShader.filterMode = BitmapShader.FILTER_MODE_LINEAR
            }
            sourceRect.set(
                region.source.left * width,
                region.source.top * height,
                region.source.right * width,
                region.source.bottom * height,
            )
            destinationRect.set(
                region.bounds.left,
                region.bounds.top,
                region.bounds.right,
                region.bounds.bottom,
            )
            matrix.setRectToRect(sourceRect, destinationRect, Matrix.ScaleToFit.FILL)
            if (region.flipX || region.flipY) {
                matrix.postScale(
                    if (region.flipX) -1f else 1f,
                    if (region.flipY) -1f else 1f,
                    destinationRect.centerX(),
                    destinationRect.centerY(),
                )
            }
            bitmapShader.setLocalMatrix(matrix)
            ComposeShader(bitmapShader, region.mask, PorterDuff.Mode.DST_IN)
        }
    }

    private fun obtainBlendedRegionShaders(
        previous: androidx.compose.ui.graphics.ImageBitmap,
        current: androidx.compose.ui.graphics.ImageBitmap,
        progress: Float,
        masksChanged: Boolean,
    ): List<Shader> {
        val progressAlphaInt = (progress * 255f).roundToInt().coerceIn(0, 255)
        if (!masksChanged &&
            lastBlendPrevious === previous &&
            lastBlendCurrent === current &&
            lastBlendAlphaInt == progressAlphaInt &&
            blendedRegionShaders.size == masks.size
        ) {
            return blendedRegionShaders
        }
        val prevBitmap = previous.asAndroidBitmap()
        val currBitmap = current.asAndroidBitmap()
        val width = currBitmap.width
        val height = currBitmap.height
        val slot = blendSlot
        blendSlot = (blendSlot + 1) % BLEND_BUFFER_SLOTS
        var target = blendBitmaps[slot]
        var targetCanvas = blendCanvases[slot]
        if (target == null || targetCanvas == null || target.width != width || target.height != height) {
            // 不主动 recycle 旧缓冲：RenderThread 可能仍在读取上一帧 DisplayList。
            target = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
            targetCanvas = android.graphics.Canvas(target)
            blendBitmaps[slot] = target
            blendCanvases[slot] = targetCanvas
        }
        // 在蒙版之前先于 ≤96px 小图上做不透明线性插值，再单遍乘以渐变蒙版绘制：
        // 渐变衰减区任意 alpha 下总亮度严格恒定（消除双遍 SRC_OVER 过度补偿导致的 8Hz 频闪），
        // 且过渡期全屏绘制遍数减半。
        if (prevBitmap.width == width && prevBitmap.height == height) {
            targetCanvas.drawBitmap(prevBitmap, 0f, 0f, blendSrcPaint)
        } else {
            blendDestRect.set(0, 0, width, height)
            targetCanvas.drawBitmap(prevBitmap, null, blendDestRect, blendSrcPaint)
        }
        blendOverPaint.alpha = progressAlphaInt
        targetCanvas.drawBitmap(currBitmap, 0f, 0f, blendOverPaint)
        val shaders = buildRegionShaders(target, masks)
        lastBlendPrevious = previous
        lastBlendCurrent = current
        lastBlendAlphaInt = progressAlphaInt
        blendedRegionShaders = shaders
        return shaders
    }

    fun draw(
        canvas: android.graphics.Canvas,
        viewport: Rect,
        video: Rect,
        spread: AmbientGlowInsets,
        fullscreen: Boolean,
        current: AmbientRenderFrame,
        previous: AmbientRenderFrame?,
        progress: Float,
        opacity: Float,
    ) {
        if (opacity <= 0f || video.width <= 0f || video.height <= 0f) return
        var masksChanged = false
        if (maskVideo != video || maskSpread != spread || maskFullscreen != fullscreen) {
            maskVideo = video
            maskSpread = spread
            maskFullscreen = fullscreen
            masks = buildMasks(video, spread, fullscreen)
            masksChanged = true
        }
        if (masksChanged || currentImage !== current.glow) {
            currentImage = current.glow
            currentRegionShaders = buildRegionShaders(currentImage?.asAndroidBitmap(), masks)
        }
        if (masksChanged || previousImage !== previous?.glow) {
            previousImage = previous?.glow
            previousRegionShaders = buildRegionShaders(previousImage?.asAndroidBitmap(), masks)
        }
        val clampedOpacity = opacity.coerceIn(0f, 1f)
        val alphaInt = (clampedOpacity * 255f).roundToInt().coerceIn(0, 255)
        if (alphaInt <= 0) return
        val clampedProgress = progress.coerceIn(0f, 1f)
        val hasPrevious = previous != null && previousRegionShaders.size == masks.size
        val drawSingleCurrent = !hasPrevious || clampedProgress >= 0.99f
        val drawSinglePrevious = hasPrevious && clampedProgress <= 0.01f
        val shaders = when {
            drawSingleCurrent -> currentRegionShaders
            drawSinglePrevious -> previousRegionShaders
            else -> obtainBlendedRegionShaders(
                previous = previous.glow,
                current = current.glow,
                progress = clampedProgress,
                masksChanged = masksChanged,
            )
        }
        if (shaders.size != masks.size) return

        imagePaint.alpha = alphaInt
        for (i in masks.indices) {
            val bounds = masks[i].bounds.intersect(viewport)
            if (bounds.width <= 0f || bounds.height <= 0f) continue
            imagePaint.shader = shaders[i]
            canvas.drawRect(bounds.left, bounds.top, bounds.right, bounds.bottom, imagePaint)
        }
        imagePaint.shader = null
    }

    private fun buildMasks(video: Rect, spread: AmbientGlowInsets, fullscreen: Boolean): List<AmbientEdgeRegion> {
        val white = android.graphics.Color.WHITE
        val clear = android.graphics.Color.TRANSPARENT
        // 全屏使用柔和 ease-out 衰减，避免贴边色块一直保持高亮度到屏幕边缘；
        // 内联保持原有 4 色标衰减曲线。
        val colors = if (fullscreen) {
            intArrayOf(white, 0xc8ffffff.toInt(), 0x5cffffff.toInt(), 0x18ffffff.toInt(), clear)
        } else {
            intArrayOf(white, 0xf5ffffff.toInt(), 0xa0ffffff.toInt(), clear)
        }
        val stops = if (fullscreen) {
            floatArrayOf(0f, 0.25f, 0.55f, 0.82f, 1f)
        } else {
            floatArrayOf(0f, 0.45f, 0.8f, 1f)
        }
        val l = video.left; val t = video.top; val r = video.right; val b = video.bottom
        val sl = spread.left; val st = spread.top; val sr = spread.right; val sb = spread.bottom
        return computeAmbientEdgeGeometries(video, spread, fullscreen).map { geometry ->
            val bounds = geometry.bounds
            val mask: Shader = when {
                bounds.right <= l && bounds.bottom <= t -> radialMask(l, t, sl, st, colors, stops)
                bounds.left >= r && bounds.bottom <= t -> radialMask(r, t, sr, st, colors, stops)
                bounds.right <= l && bounds.top >= b -> radialMask(l, b, sl, sb, colors, stops)
                bounds.left >= r && bounds.top >= b -> radialMask(r, b, sr, sb, colors, stops)
                bounds.bottom <= t -> LinearGradient(0f, t, 0f, t - st, colors, stops, Shader.TileMode.CLAMP)
                bounds.top >= b -> LinearGradient(0f, b, 0f, b + sb, colors, stops, Shader.TileMode.CLAMP)
                bounds.right <= l -> LinearGradient(l, 0f, l - sl, 0f, colors, stops, Shader.TileMode.CLAMP)
                else -> LinearGradient(r, 0f, r + sr, 0f, colors, stops, Shader.TileMode.CLAMP)
            }
            AmbientEdgeRegion(bounds, mask, geometry.source, geometry.flipX, geometry.flipY)
        }
    }

    private fun radialMask(
        x: Float,
        y: Float,
        radiusX: Float,
        radiusY: Float,
        colors: IntArray,
        stops: FloatArray,
    ): Shader {
        val shader = RadialGradient(0f, 0f, 1f, colors, stops, Shader.TileMode.CLAMP)
        shader.setLocalMatrix(Matrix().apply { setScale(radiusX, radiusY); postTranslate(x, y) })
        return shader
    }
}
