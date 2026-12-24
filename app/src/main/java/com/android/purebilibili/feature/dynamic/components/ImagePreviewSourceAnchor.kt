package com.android.purebilibili.feature.dynamic.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced

@Stable
private class NonSnapshotImagePreviewRectState(
    initial: Rect? = null,
) : MutableState<Rect?> {
    private var explicitRect: Rect? = initial
    private var coordinates: LayoutCoordinates? = null

    fun updateCoordinates(coords: LayoutCoordinates) {
        coordinates = coords
        explicitRect = null
    }

    override var value: Rect?
        get() = explicitRect ?: coordinates?.takeIf { it.isAttached }?.boundsInWindow()
        set(newValue) {
            explicitRect = newValue
            if (newValue != null) coordinates = null
        }

    override fun component1(): Rect? = value
    override fun component2(): (Rect?) -> Unit = { value = it }
}

/**
 * 记录缩略图在窗口中的坐标，供 [ImagePreviewDialog] 做「落位/回位」morph。
 *
 * 使用非快照状态持有 [LayoutCoordinates]，点击或隐藏判定时再惰性计算 `boundsInWindow()`，
 * 避免列表滚动时 `onGloballyPositioned` 每帧遍历坐标树或回写快照状态。
 */
@Composable
fun rememberImagePreviewSourceRect(): MutableState<Rect?> {
    return remember { NonSnapshotImagePreviewRectState() }
}

fun Modifier.imagePreviewSourceBounds(target: MutableState<Rect?>): Modifier =
    if (target is NonSnapshotImagePreviewRectState) {
        onPlaced { coordinates ->
            target.updateCoordinates(coordinates)
        }
    } else {
        onGloballyPositioned { coordinates ->
            target.value = coordinates.boundsInWindow()
        }
    }

fun Modifier.imagePreviewGallerySourceBounds(
    target: MutableMap<Int, Rect>,
    pageIndex: Int,
): Modifier = onGloballyPositioned { coordinates ->
    target[pageIndex] = coordinates.boundsInWindow()
}

/**
 * 评论图片链路的落位锚点：缩略图窗口坐标 + 缩略图真实圆角。
 * 由 [CommentPictures] 在捕获处构造（单图 Card / 九宫格 Field 圆角不同），
 * 经 onImagePreview 回调透传到 ImagePreviewDialog 的 sourceRect/sourceCornerRadiusDp。
 */
data class ImagePreviewSourceAnchor(
    val rect: Rect,
    val cornerRadiusDp: Float,
    /** Bounds for the other thumbnails in this same gallery, keyed by preview page index. */
    val galleryRects: Map<Int, Rect> = emptyMap(),
    /** 稳定身份键（如图片 URL）：预览期间隐藏原位卡片优先按它匹配，几何判定兜底。 */
    val sourceKey: String? = null,
)
