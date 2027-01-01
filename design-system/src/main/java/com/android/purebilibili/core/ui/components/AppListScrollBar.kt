package com.android.purebilibili.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import top.yukonga.miuix.kmp.basic.ScrollBarAdapter
import top.yukonga.miuix.kmp.basic.ScrollBarDefaults
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi

@OptIn(ExperimentalScrollBarApi::class)
@Composable
internal fun AppListScrollBar(
    state: ScrollableState,
    adapter: ScrollBarAdapter,
    itemCount: () -> Int,
    viewport: () -> IntSize,
    trackPadding: PaddingValues,
    reverseLayout: Boolean,
    modifier: Modifier = Modifier,
) {
    val motion = LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current
    val currentItemCount by rememberUpdatedState(itemCount)
    val currentViewport by rememberUpdatedState(viewport)
    val opacity = remember(state) { Animatable(0f) }
    val projectedExtent = remember(adapter) { Animatable(0f) }
    var estimate by remember(adapter) { mutableStateOf<ListExtentEstimate?>(null) }
    var hovered by remember(state) { mutableStateOf(false) }
    var pointer by remember(state) { mutableStateOf<PointerId?>(null) }
    val shown by remember(opacity) { derivedStateOf { opacity.value > 0f } }

    LaunchedEffect(state, motion) {
        snapshotFlow { state.isScrollInProgress || hovered || pointer != null }
            .collectLatest { active ->
                if (active) {
                    opacity.snapTo(1f)
                } else if (opacity.value > 0f) {
                    delay(ScrollBarDefaults.FadeDelayMillis.toLong())
                    if (motion) {
                        opacity.animateTo(0f, tween(ScrollBarDefaults.FadeDurationMillis))
                    } else {
                        opacity.snapTo(0f)
                    }
                }
            }
    }

    LaunchedEffect(state, adapter, motion) {
        var settledCount = 0
        snapshotFlow {
            val size = if (state.canScrollForward || state.canScrollBackward) currentViewport() else IntSize.Zero
            Triple(size, currentItemCount(), pointer != null)
        }
            .collectLatest { (size, count, pressed) ->
                if (pressed) return@collectLatest
                if (size == IntSize.Zero || count == 0) {
                    estimate = null
                    settledCount = 0
                    return@collectLatest
                }
                val previous = estimate
                val measured = if (previous == null || previous.viewport != size || previous.itemCount > count) {
                    ListExtentEstimate(size, count, adapter.contentSize).also { estimate = it }
                } else {
                    previous
                }
                val target = measured.contentSize(count).toFloat()
                val countChanged = settledCount > 0 && settledCount != count
                if (measured === previous && countChanged && motion && opacity.value > 0f) {
                    projectedExtent.animateTo(target, tween(150))
                } else {
                    projectedExtent.snapTo(target)
                }
                settledCount = count
            }
    }

    val displayAdapter = remember(state, adapter, reverseLayout) {
        object : ScrollBarAdapter {
            override val viewportSize: Double get() = adapter.viewportSize
            override val contentSize: Double
                get() {
                    if (!state.canScrollForward && !state.canScrollBackward) return viewportSize
                    return if (pointer != null) {
                        projectedExtent.value.toDouble().coerceAtLeast(viewportSize)
                    } else {
                        targetExtent.coerceAtLeast(viewportSize)
                    }
                }
            private val targetExtent get() = estimate?.contentSize(currentItemCount()) ?: viewportSize
            private val targetRange get() = (targetExtent - viewportSize).coerceAtLeast(1.0)
            private val projectedRange get() = (projectedExtent.value - viewportSize).coerceAtLeast(1.0)
            private val displayRange get() = (contentSize - viewportSize).coerceAtLeast(0.0)
            private val realRange get() = (adapter.contentSize - viewportSize).coerceAtLeast(1.0)

            override val scrollOffset: Double
                get() {
                    val progress = when {
                        !state.canScrollBackward -> 0.0
                        !state.canScrollForward -> 1.0
                        else -> {
                            val position = adapter.scrollOffset / realRange
                            if (reverseLayout) 1.0 - position else position
                        }
                    }
                    // Miuix eases thumb length. Project the position from the previous range
                    // during the same transition so both edges of the thumb move together.
                    val projected = (progress * targetRange / projectedRange).coerceIn(0.0, 1.0)
                    return (if (reverseLayout) 1.0 - projected else projected) * displayRange
                }

            override suspend fun scrollTo(scrollOffset: Double) {
                val range = displayRange
                if (range <= 0.0) return
                val logical = if (reverseLayout) range - scrollOffset else scrollOffset
                val progress = if (logical >= range) {
                    1.0
                } else {
                    (logical / range * projectedRange / targetRange).coerceIn(0.0, 1.0)
                }
                adapter.scrollTo((if (reverseLayout) 1.0 - progress else progress) * realRange)
            }
        }
    }

    val input = remember(state, opacity) {
        ScrollBarInput(
            onEvent = { event, bounds ->
                if (event.type == PointerEventType.Exit) {
                    hovered = false
                } else {
                    event.changes.firstOrNull {
                        it.type == PointerType.Mouse || it.type == PointerType.Stylus
                    }?.let { pointerChange ->
                        val (x, y) = pointerChange.position
                        hovered = x >= 0f && x < bounds.width && y >= 0f && y < bounds.height
                    }
                }
                val captured = pointer
                if (captured != null) {
                    if (event.changes.none { it.id == captured && it.pressed }) pointer = null
                } else if (opacity.value > 0f) {
                    pointer = event.changes.firstOrNull {
                        it.isConsumed && it.changedToDownIgnoreConsumed()
                    }?.id
                }
            },
            onCancel = {
                hovered = false
                pointer = null
            },
        )
    }
    Box(modifier.width(ScrollBarDefaults.TouchTargetWidth).then(input)) {
        if (shown) {
            VerticalScrollBar(
                adapter = displayAdapter,
                modifier = Modifier.matchParentSize().graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    alpha = opacity.value
                },
                trackPadding = trackPadding,
                reverseLayout = reverseLayout,
                isFadeEnabled = false,
            )
        }
    }
}

private data class ListExtentEstimate(
    val viewport: IntSize,
    val itemCount: Int,
    val contentSize: Double,
) {
    fun contentSize(count: Int): Double = contentSize * count / itemCount
}

private data class ScrollBarInput(
    val onEvent: (PointerEvent, IntSize) -> Unit,
    val onCancel: () -> Unit,
) : ModifierNodeElement<ScrollBarInputNode>() {
    override fun create() = ScrollBarInputNode(this)

    override fun update(node: ScrollBarInputNode) {
        node.input = this
    }
}

private class ScrollBarInputNode(var input: ScrollBarInput) : Modifier.Node(), PointerInputModifierNode {
    override fun sharePointerInputWithSiblings() = true

    override fun onPointerEvent(event: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        // The native thumb handles the gesture. This observer only keeps its visibility alive.
        if (pass == PointerEventPass.Main) input.onEvent(event, bounds)
    }

    override fun onCancelPointerInput() = input.onCancel()
}
