package com.android.purebilibili.core.ui.transition

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import com.android.purebilibili.core.ui.adaptive.MotionTier

/**
 * 每帧内多次读取同一 frame 时，用 (progress, phase, …) 缓存避免重复纯函数计算。
 */
internal class VideoCardTransitionBackgroundFrameCache {
    private var lastProgress = Float.NaN
    private var lastBlurProgress = Float.NaN
    private var lastMaskProgress = Float.NaN
    private var lastPhase: VideoCardTransitionBackgroundPhase? = null
    private var lastMotionTier: MotionTier? = null
    private var lastIsLightBackground: Boolean? = null
    private var lastGestureRestoreInProgress: Boolean? = null
    private var lastDensity = Float.NaN
    private var lastDeviceCornerRadiusPx = Float.NaN
    private var lastScaleReduction = Float.NaN
    private var cached = VideoCardTransitionBackgroundFrame(
        blurRadiusPx = 0f,
        blurAlpha = 0f,
        scrimAlpha = 0f,
        contentScale = 1f,
    )

    fun resolve(
        progress: Float,
        phase: VideoCardTransitionBackgroundPhase,
        motionTier: MotionTier,
        isLightBackground: Boolean,
        isGestureRestoreInProgress: Boolean,
        density: Float,
        deviceCornerRadiusPx: Float,
        scaleReduction: Float,
        maskProgress: Float = progress,
        blurProgress: Float = progress,
    ): VideoCardTransitionBackgroundFrame {
        if (
            progress != lastProgress ||
            blurProgress != lastBlurProgress ||
            maskProgress != lastMaskProgress ||
            phase != lastPhase ||
            motionTier != lastMotionTier ||
            isLightBackground != lastIsLightBackground ||
            isGestureRestoreInProgress != lastGestureRestoreInProgress ||
            density != lastDensity ||
            deviceCornerRadiusPx != lastDeviceCornerRadiusPx ||
            scaleReduction != lastScaleReduction
        ) {
            lastProgress = progress
            lastBlurProgress = blurProgress
            lastMaskProgress = maskProgress
            lastPhase = phase
            lastMotionTier = motionTier
            lastIsLightBackground = isLightBackground
            lastGestureRestoreInProgress = isGestureRestoreInProgress
            lastDensity = density
            lastDeviceCornerRadiusPx = deviceCornerRadiusPx
            lastScaleReduction = scaleReduction
            cached = resolveVideoCardTransitionBackgroundFrame(
                progress = progress,
                phase = phase,
                motionTier = motionTier,
                isLightBackground = isLightBackground,
                isGestureRestoreInProgress = isGestureRestoreInProgress,
                density = density,
                deviceCornerRadiusPx = deviceCornerRadiusPx,
                scaleReduction = scaleReduction,
                maskProgress = maskProgress,
                blurProgress = blurProgress,
            )
        }
        return cached
    }
}

/** Bounded per-owner cache so reversing a gesture can reuse previously visited blur radii. */
internal class VideoCardTransitionBlurEffectCache {
    private val effects = LinkedHashMap<Float, BlurEffect>()

    fun resolve(radiusPx: Float, sdkInt: Int = Build.VERSION.SDK_INT): BlurEffect? {
        if (radiusPx <= 0.01f || !radiusPx.isFinite() || sdkInt < 31) return null
        return effects.getOrPut(radiusPx) {
            if (effects.size >= 256) effects.remove(effects.keys.first())
            BlurEffect(radiusX = radiusPx, radiusY = radiusPx, edgeTreatment = TileMode.Clamp)
        }
    }

    fun clear() = effects.clear()
}

/**
 * 冻结层状态：开场首帧 record 后停止重录 feed，只对静态 display list
 * 更新 scale / BlurEffect / scrim，实现「看起来实时的动态模糊」与稳帧共存。
 */
internal class VideoCardTransitionSnapshotLayerState {
    // Lifecycle state, updated by effects rather than by per-frame draw callbacks.
    private val sourceRenderers = mutableStateMapOf<Any, Boolean>()
    val hasReadySourceRenderer: Boolean get() = sourceRenderers.values.any { it }
    val hasAttachedSourceRenderer: Boolean get() = sourceRenderers.isNotEmpty()

    fun attachSourceRenderer(token: Any) { sourceRenderers[token] = false }
    fun detachSourceRenderer(token: Any) { sourceRenderers.remove(token) }
    fun markSourceRendererReady(token: Any, ready: Boolean) {
        if (token in sourceRenderers) sourceRenderers[token] = ready
    }

    // Reused by both source and host renderers for the lifetime of the captured display list.
    private val blurEffects = VideoCardTransitionBlurEffectCache()
    fun blurEffect(radiusPx: Float, sdkInt: Int = Build.VERSION.SDK_INT): BlurEffect? =
        blurEffects.resolve(radiusPx, sdkInt)
    val frameCache = VideoCardTransitionBackgroundFrameCache()
    // 未展开完就返回时，从最后实际绘制的景深交接，避免直接套完整返回曲线而突然变清晰。
    private var openingDepth = 1f

    fun frozenAlpha(exposure: VideoCardTransitionExposure, depthProgress: Float): Float {
        val depth = depthProgress.coerceIn(0f, 1f)
        val fullWindow = 1f - VideoCardTransitionVisualTimeline.WHOLE_SOURCE_CARD_RETURN_START
        when (exposure) {
            VideoCardTransitionExposure.Opening -> openingDepth = depth
            VideoCardTransitionExposure.Idle, VideoCardTransitionExposure.SettledHidden -> openingDepth = 1f
            else -> if (depth >= fullWindow) openingDepth = 1f
        }
        val handoffDepth = if (openingDepth > 0f && openingDepth < fullWindow) {
            (depth / openingDepth).coerceIn(0f, 1f) * fullWindow
        } else depth
        return resolveVideoCardTransitionFrozenLayerAlpha(exposure, handoffDepth)
    }

    var freezeRecording: Boolean = false
    var hasRecordedContent: Boolean = false
    /**
     * Host 共享层在来源 Scene dispose 后 display list 往往已失效（黑/空），
     * 但 [hasRecordedContent] 仍为 true。返回/预测时必须重录真实首页，禁止再 draw 空层。
     */
    var displayListStale: Boolean = false
    /**
     * 源页 dispose 后置 true：下一次源页挂上 BackPreview/Returning 时强制重录真实首页。
     * 与 [displayListStale] 不同：预测返回可暂用 Host 的冻结层作为首帧景深，随后由来源页
     * 重录真实内容；普通 pop 仍等待来源页刷新以避免黑帧。
     */
    var needsSourceRefresh: Boolean = false
    var lastBlurRadiusPx: Float = Float.NaN
    var lastCornerRadiusPx: Float = Float.NaN
    var lastSoftBlurRadiusPx: Float = Float.NaN
    var lastSoftCornerRadiusPx: Float = Float.NaN

    fun invalidateRecordedContent() {
        openingDepth = 1f
        blurEffects.clear()
        freezeRecording = false
        hasRecordedContent = false
        displayListStale = false
        needsSourceRefresh = false
        lastBlurRadiusPx = Float.NaN
        lastCornerRadiusPx = Float.NaN
        lastSoftBlurRadiusPx = Float.NaN
        lastSoftCornerRadiusPx = Float.NaN
    }

    fun markDisplayListStale() {
        // 保留 hasRecordedContent 语义给调试；绘制侧以 stale 为准强制重录。
        displayListStale = true
        freezeRecording = false
        lastBlurRadiusPx = Float.NaN
        lastCornerRadiusPx = Float.NaN
        lastSoftBlurRadiusPx = Float.NaN
        lastSoftCornerRadiusPx = Float.NaN
    }

    fun markDisplayListFresh() {
        hasRecordedContent = true
        displayListStale = false
        needsSourceRefresh = false
        freezeRecording = true
    }

    fun markSourceDetachedForRefresh() {
        // 下一次 BackPreview 先让 Host 维持冻结景深一个绘制帧，再由来源页重录并接手。
        needsSourceRefresh = true
        freezeRecording = false
        lastBlurRadiusPx = Float.NaN
        lastSoftBlurRadiusPx = Float.NaN
    }

    fun reset() = invalidateRecordedContent()
}

/** 冻结层是否可安全 drawLayer（有内容且 display list 未过期）。 */
internal fun isVideoCardTransitionSnapshotDrawable(
    hasRecordedContent: Boolean,
    displayListStale: Boolean,
): Boolean = hasRecordedContent && !displayListStale

internal class VideoCardTransitionSnapshotHandle(
    val contentLayer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    private val sourceLayer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    private val sharpLayer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    val state: VideoCardTransitionSnapshotLayerState,
    private val softBlurLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null,
) {
    private var effectRasterScale = Float.NaN
    private var softEffectRasterScale = Float.NaN
    val hasSoftBlurStage: Boolean get() = softBlurLayer != null
    /**
     * 来源内容与动态景深分层。内层只在快照刷新时录制，使用独立离屏缓存承载复杂页面；
     * 外层仅引用内层，模糊、透明度与圆角更新不会同时改动内层的图层属性。
     * 清晰与两档静态模糊（轻散焦 + 满模糊）各有独立效果壳，共享不变的来源层。
     */
    fun recordSource(scope: DrawScope, drawBlock: DrawScope.() -> Unit) {
        VideoCardTransitionDiagnostics.measureWork("source_snapshot_record", detail = { "size=${sourceLayer.size}" }) {
            sourceLayer.compositingStrategy = CompositingStrategy.Offscreen
            with(scope) {
                sourceLayer.record(block = drawBlock)
            }
            sharpLayer.record(
                density = scope,
                layoutDirection = scope.layoutDirection,
                size = sourceLayer.size,
            ) { drawLayer(sourceLayer) }
            effectRasterScale = Float.NaN
            softEffectRasterScale = Float.NaN
        }
    }

    /** 仅供刚完成录制的同一帧复用清晰底图，不再次执行来源页面的绘制。 */
    fun drawJustRecordedSource(scope: DrawScope) {
        with(scope) { drawLayer(sourceLayer) }
    }

    /**
     * 恒定半径混合：按内容缩放对齐绘制锐利原层，画在模糊层下方。
     * 与模糊层合成等价于渐进模糊，且不依赖 live 内容垫底——来源页策略
     * 不先 drawContent 时不会透出窗口底色。alpha 由冻结页覆盖率与模糊混合强度共同确定。
     */
    fun drawSharpSourceAligned(
        scope: DrawScope,
        contentScale: Float,
        pivot: Offset,
        alpha: Float,
    ) {
        if (alpha <= 0.001f) return
        // 原始来源同时被模糊层引用，必须保持不透明、无变换；清晰分支只改自己的壳。
        sharpLayer.alpha = alpha
        sharpLayer.scaleX = contentScale
        sharpLayer.scaleY = contentScale
        sharpLayer.pivotOffset = pivot
        with(scope) { drawLayer(sharpLayer) }
    }

    /** 只重录效果壳的单条图层引用，不重新执行首页的绘制或改变原始来源缓存。 */
    fun prepareEffectLayer(scope: DrawScope, blurRadiusPx: Float): Float {
        val sourceSize = Size(sourceLayer.size.width.toFloat(), sourceLayer.size.height.toFloat())
        val rasterScale = resolveVideoCardBlurRasterScale(blurRadiusPx, sourceSize)
        val rasterSize = resolveVideoCardBlurRasterSize(sourceSize, rasterScale)
        if (effectRasterScale != rasterScale || contentLayer.size != rasterSize) {
            VideoCardTransitionDiagnostics.measureWork("effect_layer_record", detail = { "size=$rasterSize rasterScale=$rasterScale" }) {
                contentLayer.record(
                    density = scope,
                    layoutDirection = scope.layoutDirection,
                    size = rasterSize,
                ) {
                    scale(rasterScale, rasterScale, pivot = Offset.Zero) {
                        drawLayer(sourceLayer)
                    }
                }
                effectRasterScale = rasterScale
                // Outline 的默认尺寸取当前纹理尺寸，切换分辨率后必须同步重建。
                state.lastCornerRadiusPx = Float.NaN
            }
        }
        return rasterScale
    }

    /** 轻散焦中间层（约 32% 最大半径），仅在分辨率变化时重录单条图层引用。 */
    fun drawSoftBlurAligned(
        scope: DrawScope,
        frame: VideoCardTransitionBackgroundFrame,
        canvasSize: Size,
        sourceBounds: Rect?,
        softBlurRadiusPx: Float,
        alpha: Float,
    ) {
        val layer = softBlurLayer ?: return
        if (alpha <= 0.001f || softBlurRadiusPx <= 0.01f) return
        val sourceSize = Size(sourceLayer.size.width.toFloat(), sourceLayer.size.height.toFloat())
        val rasterScale = resolveVideoCardBlurRasterScale(softBlurRadiusPx, sourceSize)
        val rasterSize = resolveVideoCardBlurRasterSize(sourceSize, rasterScale)
        if (softEffectRasterScale != rasterScale || layer.size != rasterSize) {
            layer.record(
                density = scope,
                layoutDirection = scope.layoutDirection,
                size = rasterSize,
            ) {
                scale(rasterScale, rasterScale, pivot = Offset.Zero) {
                    drawLayer(sourceLayer)
                }
            }
            softEffectRasterScale = rasterScale
            state.lastSoftCornerRadiusPx = Float.NaN
        }
        layer.alpha = alpha
        val pivot = resolveVideoCardTransitionBackgroundScalePivotOffset(
            sourceBounds = sourceBounds,
            canvasSize = canvasSize,
        )
        layer.pivotOffset = pivot * rasterScale
        val translation = resolveVideoCardBlurRasterTranslation(pivot, rasterScale)
        layer.translationX = translation.x
        layer.translationY = translation.y
        layer.scaleX = frame.contentScale / rasterScale
        layer.scaleY = frame.contentScale / rasterScale
        val cornerRadiusPx = frame.cornerRadiusPx * rasterScale
        if (cornerRadiusPx != state.lastSoftCornerRadiusPx) {
            state.lastSoftCornerRadiusPx = cornerRadiusPx
            if (cornerRadiusPx > 0.01f) {
                layer.setRoundRectOutline(cornerRadius = cornerRadiusPx)
                layer.clip = true
                layer.shadowElevation = frame.shadowElevationPx * rasterScale
            } else {
                layer.setRectOutline()
                layer.clip = false
                layer.shadowElevation = 0f
            }
        } else if (cornerRadiusPx > 0.01f) {
            layer.shadowElevation = frame.shadowElevationPx * rasterScale
        }
        val effectiveRadiusPx = softBlurRadiusPx * rasterScale
        if (effectiveRadiusPx != state.lastSoftBlurRadiusPx) {
            state.lastSoftBlurRadiusPx = effectiveRadiusPx
            layer.renderEffect = state.blurEffect(effectiveRadiusPx)
        }
        with(scope) { drawLayer(layer) }
    }

    fun clearRenderEffect() {
        if (!contentLayer.isReleased) {
            contentLayer.renderEffect = null
            contentLayer.shadowElevation = 0f
        }
        softBlurLayer?.let { layer ->
            if (!layer.isReleased) {
                layer.renderEffect = null
                layer.shadowElevation = 0f
            }
        }
        state.lastBlurRadiusPx = Float.NaN
        state.lastCornerRadiusPx = Float.NaN
        state.lastSoftBlurRadiusPx = Float.NaN
        state.lastSoftCornerRadiusPx = Float.NaN
    }

    fun releaseSession() {
        clearRenderEffect()
        effectRasterScale = Float.NaN
        softEffectRasterScale = Float.NaN
        // 标记失效不会清除 GraphicsLayer 的绘制闭包和子层引用。
        // 会话结束后录入空内容，归还旧列表的封面与离屏图层。
        if (!contentLayer.isReleased) {
            contentLayer.record(
                density = androidx.compose.ui.unit.Density(1f),
                layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
                size = androidx.compose.ui.unit.IntSize(1, 1),
            ) {}
        }
        softBlurLayer?.let { layer ->
            if (!layer.isReleased) {
                layer.record(
                    density = androidx.compose.ui.unit.Density(1f),
                    layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
                    size = androidx.compose.ui.unit.IntSize(1, 1),
                ) {}
            }
        }
        if (!sharpLayer.isReleased) {
            sharpLayer.record(
                density = androidx.compose.ui.unit.Density(1f),
                layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
                size = androidx.compose.ui.unit.IntSize(1, 1),
            ) {}
        }
        // 同时移除内层的旧内容与离屏缓存；下次会话重新按当前视口尺寸录制。
        if (!sourceLayer.isReleased) {
            sourceLayer.compositingStrategy = CompositingStrategy.Auto
            sourceLayer.record(
                density = androidx.compose.ui.unit.Density(1f),
                layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
                size = androidx.compose.ui.unit.IntSize(1, 1),
            ) {}
        }
        state.reset()
    }
}

/**
 * 把 [frame] 写到冻结 [contentLayer]（scale / 圆角 / BlurEffect），不负责 draw。
 */
internal fun applyVideoCardTransitionSnapshotFrame(
    contentLayer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    snapshotState: VideoCardTransitionSnapshotLayerState,
    frame: VideoCardTransitionBackgroundFrame,
    canvasSize: androidx.compose.ui.geometry.Size,
    sourceBounds: Rect? = null,
    layerAlpha: Float = 1f,
    rasterScale: Float = 1f,
    /** 恒定半径混合模式：半径不随进度变化，模糊强度经 [layerAlpha] 或 [contentAlphaOverride] 合成。 */
    blurRadiusPxOverride: Float? = null,
    contentAlphaOverride: Float? = null,
) {
    // 固定半径由透明度控制模糊强度；可变半径路径直接使用整层覆盖率。
    contentLayer.alpha = contentAlphaOverride
        ?: if (blurRadiusPxOverride != null) layerAlpha * frame.blurAlpha else layerAlpha
    val pivot = resolveVideoCardTransitionBackgroundScalePivotOffset(
        sourceBounds = sourceBounds,
        canvasSize = canvasSize,
    )
    contentLayer.pivotOffset = pivot * rasterScale
    val translation = resolveVideoCardBlurRasterTranslation(pivot, rasterScale)
    contentLayer.translationX = translation.x
    contentLayer.translationY = translation.y
    contentLayer.scaleX = frame.contentScale / rasterScale
    contentLayer.scaleY = frame.contentScale / rasterScale
    val cornerRadiusPx = frame.cornerRadiusPx * rasterScale
    if (cornerRadiusPx != snapshotState.lastCornerRadiusPx) {
        snapshotState.lastCornerRadiusPx = cornerRadiusPx
        if (cornerRadiusPx > 0.01f) {
            contentLayer.setRoundRectOutline(cornerRadius = cornerRadiusPx)
            contentLayer.clip = true
            contentLayer.shadowElevation = frame.shadowElevationPx * rasterScale
        } else {
            contentLayer.setRectOutline()
            contentLayer.clip = false
            contentLayer.shadowElevation = 0f
        }
    } else if (cornerRadiusPx > 0.01f) {
        contentLayer.shadowElevation = frame.shadowElevationPx * rasterScale
    }
    val blurRadiusPx = (blurRadiusPxOverride ?: frame.blurRadiusPx) * rasterScale
    if (blurRadiusPx != snapshotState.lastBlurRadiusPx) {
        snapshotState.lastBlurRadiusPx = blurRadiusPx
        contentLayer.renderEffect = snapshotState.blurEffect(blurRadiusPx)
        VideoCardTransitionDiagnostics.onBlurEffectUpdated()
    }
}

/** 主线程登记存活的转场快照句柄，供退后台与内存裁剪主动归还整屏离屏层。 */
internal object VideoCardTransitionSnapshotRegistry {
    private val handles = linkedSetOf<VideoCardTransitionSnapshotHandle>()

    fun register(handle: VideoCardTransitionSnapshotHandle) {
        handles.add(handle)
    }

    fun unregister(handle: VideoCardTransitionSnapshotHandle) {
        handles.remove(handle)
    }

    fun releaseAll() {
        handles.forEach { handle ->
            handle.releaseSession()
            handle.state.markSourceDetachedForRefresh()
        }
    }
}

@Composable
internal fun rememberVideoCardTransitionSnapshotHandle(): VideoCardTransitionSnapshotHandle {
    val layer = rememberGraphicsLayer()
    val sourceLayer = rememberGraphicsLayer()
    val sharpLayer = rememberGraphicsLayer()
    val softBlurLayer = rememberGraphicsLayer()
    val handle = remember(layer, sourceLayer, sharpLayer, softBlurLayer) {
        VideoCardTransitionSnapshotHandle(
            contentLayer = layer,
            sourceLayer = sourceLayer,
            sharpLayer = sharpLayer,
            state = VideoCardTransitionSnapshotLayerState(),
            softBlurLayer = softBlurLayer,
        )
    }
    DisposableEffect(handle) {
        VideoCardTransitionSnapshotRegistry.register(handle)
        onDispose {
            VideoCardTransitionSnapshotRegistry.unregister(handle)
            handle.releaseSession()
        }
    }
    return handle
}

internal const val VIDEO_CARD_SOFT_BLUR_RADIUS_RATIO = 0.32f
internal const val VIDEO_CARD_TWO_STAGE_BLUR_SPLIT = 0.42f

internal data class VideoCardTwoStageBlurWeights(
    val sharpAlpha: Float,
    val softAlpha: Float,
    val heavyAlpha: Float,
)

/**
 * 两档静态模糊权重（清晰 ↔ 轻散焦 ~3.8dp ↔ 满模糊 12dp）：
 * 无需逐帧重光栅化，同时避免中段直接将 12dp 浓雾叠在锐利文字上产生重影光晕。
 * 当调用方已在下方绘制 live 内容（[skipSharpUnderlay]）时跳过清晰快照层，减少一轮全屏重绘。
 */
internal fun resolveVideoCardTwoStageBlurWeights(
    blurAlpha: Float,
    frozenLayerAlpha: Float,
    skipSharpUnderlay: Boolean = false,
): VideoCardTwoStageBlurWeights {
    val frozen = frozenLayerAlpha.coerceIn(0f, 1f)
    val blur = blurAlpha.coerceIn(0f, 1f)
    if (frozen <= 0.001f) return VideoCardTwoStageBlurWeights(0f, 0f, 0f)
    if (blur <= 0.001f) {
        return VideoCardTwoStageBlurWeights(
            sharpAlpha = if (skipSharpUnderlay) 0f else frozen,
            softAlpha = 0f,
            heavyAlpha = 0f,
        )
    }
    return if (blur < VIDEO_CARD_TWO_STAGE_BLUR_SPLIT) {
        val t = (blur / VIDEO_CARD_TWO_STAGE_BLUR_SPLIT).coerceIn(0f, 1f)
        VideoCardTwoStageBlurWeights(
            sharpAlpha = if (skipSharpUnderlay) 0f else resolveVideoCardSharpSnapshotAlpha(frozen, t),
            softAlpha = frozen * t,
            heavyAlpha = 0f,
        )
    } else {
        val t = ((blur - VIDEO_CARD_TWO_STAGE_BLUR_SPLIT) / (1f - VIDEO_CARD_TWO_STAGE_BLUR_SPLIT))
            .coerceIn(0f, 1f)
        VideoCardTwoStageBlurWeights(
            sharpAlpha = 0f,
            softAlpha = resolveVideoCardSharpSnapshotAlpha(frozen, t),
            heavyAlpha = frozen * t,
        )
    }
}

/** 清晰底与模糊层按 SrcOver 合成后，总覆盖率仍为冻结页的覆盖率，避免透出窗口底色。 */
internal fun resolveVideoCardSharpSnapshotAlpha(frozenAlpha: Float, blurAlpha: Float): Float {
    val blurredCoverage = frozenAlpha * blurAlpha
    return if (blurredCoverage == 1f) 0f else
        (frozenAlpha - blurredCoverage) / (1f - blurredCoverage)
}
