package com.android.purebilibili.core.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

/** 长按蓄力微缩目标比例解析：关闭或启用减少动态效果时恒为 1f。 */
fun resolveLongPressAnticipationScale(
    holding: Boolean,
    reducedMotion: Boolean,
    targetScale: Float = 0.968f,
): Float = if (holding && !reducedMotion) targetScale.coerceIn(0.90f, 1f) else 1f

/**
 * 长按蓄力物理微缩修饰符（基于官方 `Modifier.Node`）：
 * - 空闲/滚动期间零 `Animatable`、零常驻协程、零离屏 `GraphicsLayer` 分配，适配列表热路径；
 * - 仅在单指静止按住且未被子控件消费超过 [delayMs]（默认 110ms）时惰性启层并微缩蓄力；
 * - 多指并发（如双指捏合列数）或超 `touchSlop` 移动立即取消蓄力并回弹。
 */
fun Modifier.appLongPressAnticipation(
    enabled: Boolean,
    delayMs: Long = 110L,
    targetScale: Float = 0.968f,
): Modifier = if (enabled) {
    this then AppLongPressAnticipationElement(
        enabled = true,
        delayMs = delayMs,
        targetScale = targetScale,
    )
} else {
    this
}

private data class AppLongPressAnticipationElement(
    val enabled: Boolean,
    val delayMs: Long,
    val targetScale: Float,
) : ModifierNodeElement<AppLongPressAnticipationNode>() {
    override fun create(): AppLongPressAnticipationNode = AppLongPressAnticipationNode(
        enabled = enabled,
        delayMs = delayMs,
        targetScale = targetScale,
    )

    override fun update(node: AppLongPressAnticipationNode) {
        node.updateConfig(enabled = enabled, delayMs = delayMs, targetScale = targetScale)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "appLongPressAnticipation"
        properties["enabled"] = enabled
        properties["delayMs"] = delayMs
        properties["targetScale"] = targetScale
    }
}

private class AppLongPressAnticipationNode(
    private var enabled: Boolean,
    private var delayMs: Long,
    private var targetScale: Float,
) : Modifier.Node(),
    PointerInputModifierNode,
    LayoutModifierNode,
    CompositionLocalConsumerModifierNode {

    override val shouldAutoInvalidate: Boolean = false

    private var trackingPointerId: PointerId? = null
    private var startPosition: Offset = Offset.Zero
    private var delayJob: Job? = null
    private var animJob: Job? = null
    private var scaleAnim: Animatable<Float, AnimationVector1D>? = null
    private var isLayerActive: Boolean = false

    fun updateConfig(enabled: Boolean, delayMs: Long, targetScale: Float) {
        this.enabled = enabled
        this.delayMs = delayMs
        this.targetScale = targetScale
        if (!enabled) {
            cancelTrackingAndRelease()
        }
    }

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (!enabled) return
        when (pass) {
            PointerEventPass.Initial -> handleInitialPass(pointerEvent)
            PointerEventPass.Final -> handleFinalPass(pointerEvent)
            PointerEventPass.Main -> Unit
        }
    }

    private fun handleInitialPass(pointerEvent: PointerEvent) {
        val changes = pointerEvent.changes
        val pressedCount = changes.count { it.pressed }
        if (pressedCount > 1) {
            cancelTrackingAndRelease()
            return
        }
        val activeId = trackingPointerId
        if (activeId == null) {
            if (pressedCount != 1) return
            val down = changes.firstOrNull { it.pressed && !it.previousPressed } ?: return
            val reducedMotion = currentValueOf(LocalSystemReduceMotion) ||
                !currentValueOf(LocalComponentMotionEnabled)
            if (reducedMotion) return
            trackingPointerId = down.id
            startPosition = down.position
            delayJob?.cancel()
            delayJob = coroutineScope.launch {
                delay(delayMs)
                startSqueeze()
            }
            return
        }
        val active = changes.firstOrNull { it.id == activeId }
        if (active == null || !active.pressed) {
            cancelTrackingAndRelease()
            return
        }
        val touchSlopPx = currentValueOf(LocalViewConfiguration).touchSlop
        val dist = hypot(
            (active.position.x - startPosition.x).toDouble(),
            (active.position.y - startPosition.y).toDouble(),
        ).toFloat()
        if (dist > touchSlopPx) {
            cancelTrackingAndRelease()
        }
    }

    private fun handleFinalPass(pointerEvent: PointerEvent) {
        val activeId = trackingPointerId ?: return
        val active = pointerEvent.changes.firstOrNull { it.id == activeId } ?: return
        if (active.isConsumed) {
            cancelTrackingAndRelease()
        }
    }

    override fun onCancelPointerInput() {
        cancelTrackingAndRelease()
    }

    override fun onReset() {
        resetImmediate()
    }

    override fun onDetach() {
        resetImmediate()
    }

    private fun startSqueeze() {
        if (!isAttached || !enabled || trackingPointerId == null) return
        val reducedMotion = currentValueOf(LocalSystemReduceMotion) ||
            !currentValueOf(LocalComponentMotionEnabled)
        if (reducedMotion) return
        val target = resolveLongPressAnticipationScale(
            holding = true,
            reducedMotion = false,
            targetScale = targetScale,
        )
        val anim = scaleAnim ?: Animatable(1f).also { scaleAnim = it }
        if (!isLayerActive) {
            isLayerActive = true
            invalidatePlacement()
        }
        val uiStyle = currentValueOf(LocalAppUiStyle)
        val spec = AppMotionTokens.resolveSpatialStandardSpec<Float>(
            uiStyle = uiStyle,
            visibilityThreshold = 0.001f,
        )
        animJob?.cancel()
        animJob = coroutineScope.launch {
            anim.animateTo(targetValue = target, animationSpec = spec)
        }
    }

    private fun cancelTrackingAndRelease() {
        delayJob?.cancel()
        delayJob = null
        trackingPointerId = null
        val anim = scaleAnim ?: return
        if (!isAttached) {
            resetImmediate()
            return
        }
        val uiStyle = currentValueOf(LocalAppUiStyle)
        val spec = AppMotionTokens.resolveSpatialStandardSpec<Float>(
            uiStyle = uiStyle,
            visibilityThreshold = 0.001f,
        )
        animJob?.cancel()
        animJob = coroutineScope.launch {
            try {
                anim.animateTo(targetValue = 1f, animationSpec = spec)
            } finally {
                if (trackingPointerId == null && anim.value >= 0.9995f) {
                    isLayerActive = false
                    scaleAnim = null
                    if (isAttached) invalidatePlacement()
                }
            }
        }
    }

    private fun resetImmediate() {
        delayJob?.cancel()
        delayJob = null
        animJob?.cancel()
        animJob = null
        trackingPointerId = null
        val wasLayerActive = isLayerActive
        isLayerActive = false
        scaleAnim = null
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
            val anim = scaleAnim
            if (isLayerActive && anim != null) {
                placeable.placeWithLayer(0, 0) {
                    val s = anim.value
                    scaleX = s
                    scaleY = s
                }
            } else {
                placeable.place(0, 0)
            }
        }
    }
}
