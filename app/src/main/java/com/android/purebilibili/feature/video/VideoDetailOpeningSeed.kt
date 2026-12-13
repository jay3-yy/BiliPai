package com.android.purebilibili.feature.video

import android.graphics.Bitmap
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.IntRect
import coil3.BitmapImage
import com.android.purebilibili.core.ui.components.LocalPageImageMemory
import com.android.purebilibili.core.ui.components.PageImageSlot
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.navigation3.VideoCardTransitionSession
import kotlin.math.roundToInt

/** 复用整卡像素，但播放器只能读取封面区域；标题与信息面仅属于窗口转场。 */
internal data class VideoDetailOpeningSeed(
    val bvid: String,
    val bitmap: Bitmap,
    val coverPixels: IntRect,
)

internal val LocalVideoDetailOpeningSeed = staticCompositionLocalOf<VideoDetailOpeningSeed?> { null }

/** 入场预览、常驻封面与播放器交接时复用当前稿件可绘制的封面像素。 */
@Stable
internal class VideoDetailEntryCover(
    val bvid: String,
    private val previewSlot: State<PageImageSlot>,
) {
    val painter: Painter? get() = previewSlot.value.retained
    var defaultInlinePreviewPlaced = false
    var playerMediaReady by mutableStateOf(false)
        private set

    private var playerCoverDrawPosted = false

    fun retainPreview(image: BitmapImage) {
        // The opening composable's PageAwareAsyncImage releases its painter on disposal.
        retainCover(BitmapPainter(image.bitmap.asImageBitmap()), image)
    }

    // 正式封面替换预览，页面释放时两者都由同一个槽位断开引用。
    fun retainCover(painter: Painter, image: coil3.Image? = null) {
        val slot = previewSlot.value
        if (slot.active) slot.retain(slot.hold(image, painter))
    }

    fun onPlayerCoverDrawn(view: View) {
        if (playerMediaReady || playerCoverDrawPosted) return
        playerCoverDrawPosted = true
        // Draw recording must finish before removing the cover above this layer.
        view.post { playerMediaReady = true }
    }

    fun onPlayerFrameVisible() {
        playerMediaReady = true
    }
}

internal val LocalVideoDetailEntryCover = staticCompositionLocalOf<VideoDetailEntryCover?> { null }

@Composable
internal fun rememberVideoDetailEntryCover(bvid: String): VideoDetailEntryCover {
    val memory = LocalPageImageMemory.current
    val slot = remember(bvid, memory, memory.generation) { PageImageSlot(memory) }
    val previewSlot = rememberUpdatedState(slot)
    val cover = remember(bvid) { VideoDetailEntryCover(bvid, previewSlot) }
    DisposableEffect(memory, slot) {
        memory.register(slot)
        onDispose { memory.unregister(slot) }
    }
    return cover
}

internal fun videoDetailOpeningSeed(
    bitmap: Bitmap,
    source: VideoCardTransitionSession,
): VideoDetailOpeningSeed? = resolveVideoDetailOpeningSeedCrop(
    source.cardBounds, source.coverBounds, source.sourceLayout, bitmap.width, bitmap.height,
)?.let { VideoDetailOpeningSeed(source.bvid, bitmap, it) }

/** 卡片和封面使用同一套根坐标；先取相对位置，再映射到实际截图像素。 */
internal fun resolveVideoDetailOpeningSeedCrop(
    cardBounds: Rect?,
    coverBounds: Rect?,
    sourceLayout: VideoCardSourceLayout,
    bitmapWidth: Int,
    bitmapHeight: Int,
): IntRect? {
    if (coverBounds == null) {
        return if (sourceLayout == VideoCardSourceLayout.COVER_ONLY) {
            IntRect(0, 0, bitmapWidth, bitmapHeight)
        } else null
    }
    val card = cardBounds ?: return null
    if (card.width <= 0f || card.height <= 0f) return null
    val scaleX = bitmapWidth / card.width
    val scaleY = bitmapHeight / card.height
    val pixels = IntRect(
        ((coverBounds.left - card.left) * scaleX).roundToInt().coerceIn(0, bitmapWidth),
        ((coverBounds.top - card.top) * scaleY).roundToInt().coerceIn(0, bitmapHeight),
        ((coverBounds.right - card.left) * scaleX).roundToInt().coerceIn(0, bitmapWidth),
        ((coverBounds.bottom - card.top) * scaleY).roundToInt().coerceIn(0, bitmapHeight),
    )
    return pixels.takeIf { it.width > 0 && it.height > 0 }
}
