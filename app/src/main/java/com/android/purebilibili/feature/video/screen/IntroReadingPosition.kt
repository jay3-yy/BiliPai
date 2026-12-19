package com.android.purebilibili.feature.video.screen

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.TextLayoutResult
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

internal val LocalIntroReadingPosition = staticCompositionLocalOf<IntroReadingPosition?> { null }

@Composable
internal fun rememberIntroReadingPosition(bvid: String): IntroReadingPosition {
    val expansion = rememberSaveable(bvid) { mutableStateOf<Boolean?>(null) }
    return remember(bvid) { IntroReadingPosition(expansion) }
}

internal enum class IntroHost(val descriptionIndex: Int) {
    Inline(0), TabletTitle(1), TabletPreview(3)
}

internal data class IntroLine(val character: Int, val clippedPx: Float)

internal class IntroReadingPosition(val expansion: MutableState<Boolean?>) {
    var source: IntroHost? = null
    var line: IntroLine? = null
    var index = 0
    var offset = 0
    var titleOffset: Int? = null
    // 双栏同时显示简介和推荐时，最后操作的列表决定单栏的落点。
    var tabletIntroSelected = false
}

/** 坐标与排版结果只属于本次列表挂载。跨布局只保留字符位置和行内偏移。 */
internal class IntroTextLayout(private val host: IntroHost) {
    private var item: LayoutCoordinates? = null
    private var text by mutableStateOf<TextLayoutResult?>(null)
    private var top by mutableStateOf<Float?>(null)
    var titleTop by mutableStateOf<Int?>(null)
        private set
    private var titleHeight = 0

    val titleModifier = if (host == IntroHost.Inline) Modifier.onPlaced { coordinates ->
        val parent = item
        if (parent != null && parent.isAttached) {
            titleTop = parent.localPositionOf(coordinates, Offset.Zero).y.roundToInt()
            titleHeight = coordinates.size.height
        }
    } else Modifier

    fun titleOffset(index: Int, offset: Int): Int? {
        if (host != IntroHost.Inline) return offset.takeIf { index == 1 }
        val start = titleTop ?: return null
        val end = top?.roundToInt() ?: (start + titleHeight)
        return (offset - start).takeIf { index == 0 && offset in start until end }
    }

    fun releaseItem() {
        item = null
    }

    val itemModifier = Modifier.onPlaced { item = it }
    val textModifier = Modifier.onPlaced { coordinates ->
        val parent = item
        if (parent != null && parent.isAttached) {
            top = parent.localPositionOf(coordinates, Offset.Zero).y
        }
    }

    fun measured(result: TextLayoutResult) {
        text = result
    }

    fun capture(scrollOffset: Int): IntroLine? {
        val layout = text ?: return null
        val y = scrollOffset - (top ?: return null)
        if (y < 0 || y >= layout.size.height || layout.lineCount == 0) return null
        val line = layout.getLineForVerticalPosition(y)
        return IntroLine(layout.getLineStart(line), y - layout.getLineTop(line))
    }

    fun offsetFor(anchor: IntroLine): Int? {
        val layout = text ?: return null
        val start = top ?: return null
        val line = layout.getLineForOffset(anchor.character.coerceAtMost(layout.layoutInput.text.length))
        return (start + layout.getLineTop(line) + anchor.clippedPx).roundToInt().coerceAtLeast(0)
    }
}

@Composable
internal fun rememberIntroTextLayout(
    host: IntroHost,
    list: LazyListState,
    expanded: Boolean,
): IntroTextLayout {
    val position = LocalIntroReadingPosition.current
    val layout = remember(position, host, list) { IntroTextLayout(host) }
    if (position == null) return layout
    val inline = host == IntroHost.Inline
    val isExpanded = rememberUpdatedState(expanded)
    DisposableEffect(position, host, list) {
        onDispose {
            val index = list.firstVisibleItemIndex
            val offset = list.firstVisibleItemScrollOffset
            if (inline) position.tabletIntroSelected = false
            if (inline || position.tabletIntroSelected) {
                position.source = host
                position.index = index
                position.offset = if (inline && offset >= (layout.titleTop ?: Int.MAX_VALUE)) 0 else offset
                position.titleOffset = layout.titleOffset(index, offset)
                position.line = if (index == host.descriptionIndex && isExpanded.value) {
                    layout.capture(offset)
                } else null
            }
        }
    }
    LaunchedEffect(position, host, list) {
        val source = position.source ?: return@LaunchedEffect
        if (inline && (!position.tabletIntroSelected || source == host)) return@LaunchedEffect
        if (source == IntroHost.Inline && position.index != 0) return@LaunchedEffect
        val line = position.line
        val titleOffset = position.titleOffset
        if (line != null && isExpanded.value) {
            restoreIntroItem(list, host.descriptionIndex, isExpanded) { layout.offsetFor(line) }
        } else if (titleOffset != null && inline) {
            restoreIntroItem(list, 0) { layout.titleTop?.plus(titleOffset) }
        } else if (titleOffset != null && source == IntroHost.Inline) {
            list.requestScrollToItem(1, titleOffset)
        } else if (source == host || position.index == 0) {
            list.requestScrollToItem(position.index, position.offset)
        } else if (inline) {
            list.requestScrollToItem(0)
        }
    }
    if (!inline) TrackTabletReadingList(list, intro = true)
    return layout
}

// 先让懒列表挂载目标项。用户已开始滚动或收起正文时，不再校正位置。
private suspend fun restoreIntroItem(
    list: LazyListState,
    index: Int,
    expanded: State<Boolean>? = null,
    offset: () -> Int?,
) {
    if (list.isScrollInProgress) return
    if (offset() == null) {
        list.requestScrollToItem(index)
        snapshotFlow { list.isScrollInProgress || expanded?.value == false || offset() != null }.first { it }
    }
    if (!list.isScrollInProgress && expanded?.value != false) {
        offset()?.let { list.requestScrollToItem(index, it) }
    }
}

@Composable
internal fun TrackTabletReadingList(list: LazyListState, intro: Boolean) {
    val position = LocalIntroReadingPosition.current ?: return
    LaunchedEffect(position, list, intro) {
        snapshotFlow { list.isScrollInProgress }.collect { scrolling ->
            if (scrolling) position.tabletIntroSelected = intro
        }
    }
}
