package com.android.purebilibili.core.ui.adaptive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Lightweight pointer-only lift used by card surfaces on mouse/trackpad devices.
 * Backed by `Modifier.Node` so cards allocate zero `Animatable`/`Transition`/`GraphicsLayer`
 * until a pointer actually hovers over them.
 */
@Composable
internal fun Modifier.adaptiveCardHoverEffect(
    shape: Shape,
    enabled: Boolean = resolveInputDevicePolicy(LocalAppWindowAdaptiveInfo.current).enableHoverEffects,
    hoverShadowElevation: Dp = 10.dp,
): Modifier = if (enabled) {
    this then AdaptiveCardHoverElement(
        shape = shape,
        hoverShadowElevation = hoverShadowElevation,
    )
} else {
    this
}

private data class AdaptiveCardHoverElement(
    val shape: Shape,
    val hoverShadowElevation: Dp,
) : ModifierNodeElement<AdaptiveCardHoverNode>() {
    override fun create(): AdaptiveCardHoverNode = AdaptiveCardHoverNode(
        shape = shape,
        hoverShadowElevation = hoverShadowElevation,
    )

    override fun update(node: AdaptiveCardHoverNode) {
        node.shape = shape
        node.hoverShadowElevation = hoverShadowElevation
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "adaptiveCardHoverEffect"
        properties["shape"] = shape
        properties["hoverShadowElevation"] = hoverShadowElevation
    }
}

private class AdaptiveCardHoverNode(
    var shape: Shape,
    var hoverShadowElevation: Dp,
) : Modifier.Node(),
    PointerInputModifierNode,
    LayoutModifierNode {

    override val shouldAutoInvalidate: Boolean = false

    private var hovered: Boolean = false
    private var isLayerActive: Boolean = false
    private var progressAnim: Animatable<Float, AnimationVector1D>? = null
    private var animJob: Job? = null

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (pass != PointerEventPass.Main) return
        when (pointerEvent.type) {
            PointerEventType.Enter -> setHovered(true)
            PointerEventType.Exit -> setHovered(false)
        }
    }

    override fun onCancelPointerInput() {
        setHovered(false)
    }

    override fun onReset() {
        resetImmediate()
    }

    override fun onDetach() {
        resetImmediate()
    }

    private fun setHovered(nextHovered: Boolean) {
        if (hovered == nextHovered) return
        hovered = nextHovered
        if (!isAttached) {
            resetImmediate()
            return
        }
        val anim = progressAnim ?: if (nextHovered) {
            Animatable(0f).also { progressAnim = it }
        } else {
            return
        }
        if (nextHovered && !isLayerActive) {
            isLayerActive = true
            invalidatePlacement()
        }
        animJob?.cancel()
        animJob = coroutineScope.launch {
            try {
                anim.animateTo(
                    targetValue = if (nextHovered) 1f else 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = 0.001f,
                    ),
                )
            } finally {
                if (!hovered && anim.value <= 0.001f) {
                    isLayerActive = false
                    progressAnim = null
                    if (isAttached) invalidatePlacement()
                }
            }
        }
    }

    private fun resetImmediate() {
        animJob?.cancel()
        animJob = null
        hovered = false
        val wasLayerActive = isLayerActive
        isLayerActive = false
        progressAnim = null
        if (wasLayerActive && isAttached) {
            invalidatePlacement()
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            val anim = progressAnim
            if (isLayerActive && anim != null) {
                placeable.placeWithLayer(0, 0) {
                    val p = anim.value.coerceIn(0f, 1f)
                    val s = lerp(1f, 1.025f, p)
                    scaleX = s
                    scaleY = s
                    shadowElevation = (hoverShadowElevation.toPx() * p)
                    this.shape = this@AdaptiveCardHoverNode.shape
                    clip = false
                }
            } else {
                placeable.place(0, 0)
            }
        }
    }
}
