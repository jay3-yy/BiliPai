package com.android.purebilibili.core.ui.liquidglass.primitives

import androidx.compose.ui.graphics.drawOutline
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppLiquidGlassScene
import com.android.purebilibili.core.ui.components.APP_ELASTIC_ACTIVE_Z_INDEX
import com.android.purebilibili.core.ui.components.LocalAppElasticElevationScope
import com.android.purebilibili.core.ui.components.appElasticDeferredZIndex
import com.android.purebilibili.core.ui.liquidglass.backdrop.BackdropGraphSource
import com.android.purebilibili.core.ui.liquidglass.backdrop.GlassNestingRole
import com.android.purebilibili.core.ui.liquidglass.physics.LiquidBodyState
import com.android.purebilibili.core.ui.liquidglass.physics.rememberLiquidBodyState
import com.android.purebilibili.core.ui.liquidglass.policy.currentLiquidGlassDecision
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * 统一液态玻璃动作原语（按钮 / 图标按钮 / 胶囊操作）：
 * - MD3 与 Miuix 开启玻璃时走同一玻璃外壳与弹性按压反馈；
 * - 控件禁用态或系统减少动态效果时保持玻璃外观不切回原生，仅关闭形变与降低前景不透明度；
 * - 触摸热区（[minTouchTarget]）与可见玻璃面（[visibleSurfaceModifier]）显式分离，按压形变只作用在可见玻璃面。
 */
@Composable
fun GlassAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visibleSurfaceModifier: Modifier = Modifier,
    enabled: Boolean = true,
    scene: AppLiquidGlassScene = AppLiquidGlassScene.OTHER_COMPONENTS,
    backdrop: Backdrop? = null,
    backdropSource: BackdropGraphSource? = null,
    shape: Shape = CircleShape,
    containerColor: Color,
    blurRadius: Dp = 16.dp,
    maxExpansion: Dp = 4.dp,
    minTouchTarget: Dp = 48.dp,
    role: Role = Role.Button,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val decision = currentLiquidGlassDecision(scene = scene)
    val contour = remember(shape) { shape.withGlassCorners() }
    val density = LocalDensity.current
    val bodyState = rememberLiquidBodyState(
        motionEnabled = decision.motionEnabled && enabled,
        maxExpansionPx = with(density) { maxExpansion.toPx() },
    )
    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val elevationScope = LocalAppElasticElevationScope.current
    val isElevated = bodyState.isElevated
    DisposableEffect(elevationScope, isElevated) {
        if (isElevated) {
            elevationScope?.enter()
        }
        onDispose {
            if (isElevated) {
                elevationScope?.exit()
            }
        }
    }
    DisposableEffect(bodyState) {
        onDispose { bodyState.clearElevation() }
    }

    Box(
        modifier = modifier
            .appElasticDeferredZIndex {
                if (bodyState.isElevated) APP_ELASTIC_ACTIVE_Z_INDEX else 0f
            }
            .defaultMinSize(minWidth = minTouchTarget, minHeight = minTouchTarget)
            .glassActionPointerObserver(enabled = enabled && decision.motionEnabled, bodyState = bodyState)
            .clickable(
                interactionSource = resolvedInteraction,
                indication = null,
                enabled = enabled,
                role = role,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = visibleSurfaceModifier
                .graphicsLayer(block = bodyState.layerBlock)
                .glassTouchHighlight(shape = contour, bodyState = bodyState, enabled = decision.motionEnabled && enabled)
                .alpha(if (enabled) 1f else 0.48f),
            backdrop = backdrop,
            backdropSource = backdropSource,
            shape = contour,
            containerColor = containerColor,
            blurRadius = blurRadius,
            nestingRole = GlassNestingRole.ACTIVE_LENS,
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

private fun Modifier.glassActionPointerObserver(
    enabled: Boolean,
    bodyState: LiquidBodyState,
): Modifier = if (!enabled) {
    this
} else {
    pointerInput(bodyState) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            bodyState.onPressStart(down.position)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    bodyState.onPointerMove(change.position)
                }
            } finally {
                bodyState.onPressEnd()
            }
        }
    }
}

private fun Modifier.glassTouchHighlight(
    shape: Shape,
    bodyState: LiquidBodyState,
    enabled: Boolean,
): Modifier = if (!enabled) {
    this
} else {
    drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        onDrawWithContent {
            drawContent()
            val p = bodyState.pressProgress
            if (p > 0.005f && size != Size.Zero) {
                val center = bodyState.pointerPosition
                val radius = maxOf(size.width, size.height) * 0.85f
                drawOutline(
                    outline = outline,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.22f * p.coerceIn(0f, 1f)),
                            Color.Transparent,
                        ),
                        center = Offset(
                            center.x.coerceIn(0f, size.width),
                            center.y.coerceIn(0f, size.height),
                        ),
                        radius = radius.coerceAtLeast(1f),
                    ),
                )
            }
        }
    }
}
