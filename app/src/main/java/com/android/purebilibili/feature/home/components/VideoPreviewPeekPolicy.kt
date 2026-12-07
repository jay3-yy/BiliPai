package com.android.purebilibili.feature.home.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import kotlin.math.hypot

enum class VideoPreviewReleaseOutcome {
    TRIGGER_HOVERED,
    KEEP_OPEN,
}

data class VideoPreviewMenuHitTarget(
    val id: String,
    val boundsInRoot: Rect,
    val onTrigger: () -> Unit,
)

data class VideoPreviewLiftTransform(
    val translationX: Float,
    val translationY: Float,
    val scaleX: Float,
    val scaleY: Float,
)

/** 根据当前手指根坐标命中对应的预览菜单项，未命中返回 null。 */
fun resolveVideoPreviewHoveredItemId(
    pointerRootOffset: Offset?,
    targets: List<VideoPreviewMenuHitTarget>,
): String? {
    if (pointerRootOffset == null) return null
    return targets.firstOrNull { it.boundsInRoot.contains(pointerRootOffset) }?.id
}

/**
 * 长按预览松手判定策略：
 * - 仅在连续按住滑动流（长按未抬手滑入菜单，或拖动超过阈值滑选菜单）且停留在菜单项上松手时触发；
 * - 普通短按交由条目自身 `clickable` 处理，避免双击重复触发；
 * - 未命中任何菜单项松手时保持预览开启，允许用户继续点按预览或查看播放。
 */
fun resolveVideoPreviewReleaseOutcome(
    hoveredItemId: String?,
    isSlideSelectGesture: Boolean = true,
): VideoPreviewReleaseOutcome = if (isSlideSelectGesture && hoveredItemId != null) {
    VideoPreviewReleaseOutcome.TRIGGER_HOVERED
} else {
    VideoPreviewReleaseOutcome.KEEP_OPEN
}

/**
 * 计算预览卡片从被按压卡片原始坐标「吸起」至目标预览位的几何变换（供 graphicsLayer 阶段零重组读取）。
 */
fun resolveVideoPreviewLiftTransform(
    progress: Float,
    sourceBoundsInRoot: Rect?,
    targetBoundsInRoot: Rect?,
): VideoPreviewLiftTransform {
    val p = progress.coerceIn(0f, 1.15f)
    if (
        sourceBoundsInRoot == null ||
        targetBoundsInRoot == null ||
        targetBoundsInRoot.width <= 1f ||
        targetBoundsInRoot.height <= 1f
    ) {
        val fallbackScale = lerp(0.90f, 1f, p)
        return VideoPreviewLiftTransform(
            translationX = 0f,
            translationY = (1f - p) * 24f,
            scaleX = fallbackScale,
            scaleY = fallbackScale,
        )
    }
    val initialScaleX = (sourceBoundsInRoot.width / targetBoundsInRoot.width).coerceIn(0.38f, 1.25f)
    val initialScaleY = (sourceBoundsInRoot.height / targetBoundsInRoot.height).coerceIn(0.38f, 1.25f)
    val dx = sourceBoundsInRoot.center.x - targetBoundsInRoot.center.x
    val dy = sourceBoundsInRoot.center.y - targetBoundsInRoot.center.y
    val remaining = 1f - p
    return VideoPreviewLiftTransform(
        translationX = dx * remaining,
        translationY = dy * remaining,
        scaleX = lerp(initialScaleX, 1f, p),
        scaleY = lerp(initialScaleY, 1f, p),
    )
}

@Stable
class VideoPreviewPeekSession {
    var sourceBoundsInRoot by mutableStateOf<Rect?>(null)
        private set
    var activePointerRootOffset by mutableStateOf<Offset?>(null)
        private set
    var pointerStreamActive by mutableStateOf(false)
        private set
    var startedFromLongPressHold by mutableStateOf(false)
        private set
    var hasDraggedBeyondSlop by mutableStateOf(false)
        private set
    var releaseRequestSeq by mutableIntStateOf(0)
        private set
    var lastReleaseWasSlideSelect by mutableStateOf(false)
        private set
    private var streamOriginOffset: Offset? = null

    val isSlideSelectActive: Boolean
        get() = pointerStreamActive && (startedFromLongPressHold || hasDraggedBeyondSlop)

    fun captureSource(bounds: Rect?) {
        sourceBoundsInRoot = bounds
        activePointerRootOffset = null
        pointerStreamActive = false
        startedFromLongPressHold = true
        hasDraggedBeyondSlop = false
        streamOriginOffset = null
    }

    fun onPointerMove(rootOffset: Offset, touchSlopPx: Float) {
        if (!pointerStreamActive) {
            pointerStreamActive = true
            streamOriginOffset = rootOffset
            hasDraggedBeyondSlop = false
        } else if (!hasDraggedBeyondSlop) {
            val origin = streamOriginOffset
            if (origin != null) {
                val dist = hypot(
                    (rootOffset.x - origin.x).toDouble(),
                    (rootOffset.y - origin.y).toDouble(),
                ).toFloat()
                if (dist >= touchSlopPx) {
                    hasDraggedBeyondSlop = true
                }
            }
        }
        activePointerRootOffset = if (isSlideSelectActive) rootOffset else null
    }

    fun onPointerReleased() {
        val wasSlideSelect = isSlideSelectActive
        pointerStreamActive = false
        startedFromLongPressHold = false
        hasDraggedBeyondSlop = false
        streamOriginOffset = null
        if (wasSlideSelect) {
            lastReleaseWasSlideSelect = true
            releaseRequestSeq += 1
        } else {
            activePointerRootOffset = null
        }
    }

    fun clearPointer() {
        pointerStreamActive = false
        startedFromLongPressHold = false
        hasDraggedBeyondSlop = false
        lastReleaseWasSlideSelect = false
        streamOriginOffset = null
        activePointerRootOffset = null
    }

    fun reset() {
        sourceBoundsInRoot = null
        clearPointer()
    }
}

val LocalVideoPreviewPeekSession = compositionLocalOf<VideoPreviewPeekSession?> { null }

/**
 * 同窗根层常驻指针观察节点（`Modifier.Node`）：
 * 必须自 `ACTION_DOWN` 起常驻命中链路，确保卡片长按展开预览瞬间，同一根未抬起的手指的后续 `MOVE/UP`
 * 事件仍能连续送达，且仅在 [active] 为 true 时分发滑选信号，不消费任何事件、不干扰页面点击与滚动。
 */
fun Modifier.videoPreviewPeekPointerBridge(
    active: Boolean,
    session: VideoPreviewPeekSession,
): Modifier = this then VideoPreviewPeekPointerBridgeElement(active = active, session = session)

private data class VideoPreviewPeekPointerBridgeElement(
    val active: Boolean,
    val session: VideoPreviewPeekSession,
) : ModifierNodeElement<VideoPreviewPeekPointerBridgeNode>() {
    override fun create(): VideoPreviewPeekPointerBridgeNode =
        VideoPreviewPeekPointerBridgeNode(active = active, session = session)

    override fun update(node: VideoPreviewPeekPointerBridgeNode) {
        node.active = active
        node.session = session
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "videoPreviewPeekPointerBridge"
        properties["active"] = active
    }
}

private class VideoPreviewPeekPointerBridgeNode(
    var active: Boolean,
    var session: VideoPreviewPeekSession,
) : Modifier.Node(),
    PointerInputModifierNode,
    GlobalPositionAwareModifierNode,
    CompositionLocalConsumerModifierNode {

    private var layoutCoordinates: LayoutCoordinates? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        layoutCoordinates = coordinates
    }

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (pass != PointerEventPass.Initial || !active) return
        val pressedChange = pointerEvent.changes.firstOrNull { it.pressed }
        if (pressedChange != null) {
            val coords = layoutCoordinates
            if (coords != null && coords.isAttached) {
                val touchSlopPx = currentValueOf(LocalViewConfiguration).touchSlop
                session.onPointerMove(
                    rootOffset = coords.localToRoot(pressedChange.position),
                    touchSlopPx = touchSlopPx,
                )
            }
        } else if (session.pointerStreamActive || session.startedFromLongPressHold) {
            session.onPointerReleased()
        }
    }

    override fun onCancelPointerInput() {
        if (active && (session.pointerStreamActive || session.startedFromLongPressHold)) {
            session.clearPointer()
        }
    }

    override fun onDetach() {
        layoutCoordinates = null
    }
}
