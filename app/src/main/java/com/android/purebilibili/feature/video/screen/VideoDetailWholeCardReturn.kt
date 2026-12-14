package com.android.purebilibili.feature.video.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import com.android.purebilibili.core.ui.transition.normalizeSharedElementSourceRoute
import com.android.purebilibili.core.ui.transition.resolveVideoCardWholeCardReturnHandoffAlpha
import com.android.purebilibili.core.util.CardPositionManager

private const val MAX_WHOLE_CARD_HEIGHT_ERROR_PX = 1f

/** 整卡像素按等比宽度绘制；窗口缩放或列数重排导致长宽比偏移时跳过旧快照，避免裁字或露底。 */
internal fun isWholeCardReturnSnapshotGeometryCompatible(
    bitmapWidth: Int,
    bitmapHeight: Int,
    sourceBounds: Rect?,
): Boolean {
    if (bitmapWidth <= 1 || bitmapHeight <= 1) return false
    val bounds = sourceBounds?.takeIf { it.width > 1f && it.height > 1f } ?: return false
    // 与绘制时的等宽缩放一致，允许布局取整造成的一像素误差。
    val drawnHeight = bitmapHeight * (bounds.width / bitmapWidth)
    return kotlin.math.abs(drawnHeight - bounds.height) <= MAX_WHOLE_CARD_HEIGHT_ERROR_PX
}

internal fun resolveVideoDetailWholeCardReturnAlpha(
    depth: Float,
    returning: Boolean,
    committedIdle: Boolean,
): Float {
    if (committedIdle) return 1f
    if (!returning) return 0f
    return resolveVideoCardWholeCardReturnHandoffAlpha(depth)
}

internal class VideoDetailWholeCardReturn(
    val modifier: Modifier,
)

// 嵌套详情各自保留整卡，清除最近一次点击的全局快照不会触及这些页面。
private class ReturnCardPixels {
    var bitmap by mutableStateOf<ImageBitmap?>(null)
}

private val retainedReturnCards = mutableSetOf<ReturnCardPixels>()

internal fun releaseBackgroundReturnCards() {
    retainedReturnCards.forEach { it.bitmap = null }
}

/**
 * 手机、大屏及所有材质共用同一份点击时整卡像素快照。只做等比缩放，不重新布局封面和文字。
 * 录制资源按详情 entry 的视频与来源身份保留，直到 entry 退出或后台深度回收；嵌套父页不得消费子页图层。
 */
@Composable
internal fun rememberVideoDetailWholeCardReturn(
    bvid: String,
    sourceRoute: String?,
    ownsTransition: Boolean,
    committedReturn: Boolean,
    keepLoadedContentForBackPreview: Boolean,
    sourceBounds: Rect?,
    sourceLayout: VideoCardSourceLayout,
    isNowPlayingBar: Boolean,
    depthProvider: () -> Float,
    phaseProvider: () -> VideoCardTransitionBackgroundPhase,
    gestureProvider: () -> Boolean,
): VideoDetailWholeCardReturn {
    val expectedKey = normalizeSharedElementSourceRoute(sourceRoute)?.let { "$it:${bvid.trim()}" }
    // Bind once per entry, before an asynchronous capture is ready. Mutable navigation keys
    // cannot grant an already retained parent ownership of a later child's pixels.
    val pixelOwner = remember(bvid, sourceRoute) {
        CardPositionManager.videoCardPixelOwnerFor(expectedKey)
    }
    val retained = remember(bvid, sourceRoute) { ReturnCardPixels() }
    DisposableEffect(retained) {
        retainedReturnCards.add(retained)
        onDispose {
            retainedReturnCards.remove(retained)
            retained.bitmap = null
        }
    }
    val captured = CardPositionManager.lastClickedWholeCardReturnSnapshot
    val bitmap = captured?.bitmap
    val candidate: ImageBitmap? = if (ownsTransition && !isNowPlayingBar &&
        sourceLayout != VideoCardSourceLayout.COVER_ONLY && pixelOwner != null &&
        captured?.owner === pixelOwner &&
        bitmap != null && bitmap.width > 1 && bitmap.height > 1 &&
        sourceBounds != null && sourceBounds.width > 1f && sourceBounds.height > 1f
    ) bitmap else null
    SideEffect { if (retained.bitmap == null && candidate != null) retained.bitmap = candidate }
    val compatible = (retained.bitmap ?: candidate)?.let {
        isWholeCardReturnSnapshotGeometryCompatible(it.width, it.height, sourceBounds)
    } == true
    if (!compatible) return VideoDetailWholeCardReturn(Modifier)
    val active: () -> Boolean = {
        !keepLoadedContentForBackPreview &&
            (ownsTransition || committedReturn) &&
            (committedReturn || gestureProvider() ||
                phaseProvider() == VideoCardTransitionBackgroundPhase.RETURNING)
    }
    val modifier = Modifier.videoDetailWholeCardReturnLayer({ retained.bitmap }) {
        if (!active()) 0f else resolveVideoDetailWholeCardReturnAlpha(
            depth = depthProvider(),
            returning = true,
            committedIdle = committedReturn && !gestureProvider() &&
                phaseProvider() == VideoCardTransitionBackgroundPhase.IDLE,
        )
    }
    return VideoDetailWholeCardReturn(modifier)
}

/** 整卡像素在同一透明度组中绘制，避免封面、角标和信息区各自裁切或各自叠化。 */
internal fun Modifier.videoDetailWholeCardReturnLayer(
    // 绘制节点只保留槽位，后台不再提交帧时也能同步断开位图引用。
    pixels: () -> ImageBitmap?,
    alphaProvider: () -> Float,
): Modifier {
    return drawWithCache {
        val bounds = Rect(Offset.Zero, size)
        val paint by lazy(LazyThreadSafetyMode.NONE) { Paint() }
        onDrawWithContent {
            val bitmap = pixels()
            val weight = alphaProvider().coerceIn(0f, 1f)
            if (bitmap == null || weight <= 0f) {
                drawContent()
                return@onDrawWithContent
            }
            val sourcePixelScale = size.width / bitmap.width
            if (weight >= 1f) {
                clipRect {
                    scale(sourcePixelScale, sourcePixelScale, pivot = Offset.Zero) { drawImage(bitmap) }
                }
                return@onDrawWithContent
            }
            // 仅交接期间隔离合成。先减去实时画面的对应权重，再叠加预乘色，
            // 使不透明封面不重复压暗底图，透明圆角也不会把壁纸加亮。
            val canvas = drawContext.canvas
            canvas.saveLayer(bounds, paint)
            try {
                drawContent()
                drawRect(Color.Black, alpha = weight, blendMode = BlendMode.DstOut)
                clipRect {
                    scale(sourcePixelScale, sourcePixelScale, pivot = Offset.Zero) {
                        drawImage(bitmap, alpha = weight, blendMode = BlendMode.Plus)
                    }
                }
            } finally {
                canvas.restore()
            }
        }
    }.graphicsLayer()
}
