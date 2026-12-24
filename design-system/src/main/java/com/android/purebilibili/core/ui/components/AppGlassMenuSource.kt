package com.android.purebilibili.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.composed
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.toSize

/** 记录实际触发控件，保留布局与指针命中，只在菜单形变期间接管其绘制。 */
@Stable
class AppGlassMenuSource internal constructor(
    internal val enabled: Boolean,
    internal val layer: GraphicsLayer?,
) {
    // 仅持有坐标引用，滚动期间不遍历坐标树也不回写快照状态；
    // 仅在首次挂载或卸载时翻转 attached，保证菜单早于首帧布局展开时仍可被唤醒。
    private var coordinates: LayoutCoordinates? = null
    private var attached by mutableStateOf(false)

    internal val bounds: Rect?
        get() {
            if (!attached) return null
            val coords = coordinates?.takeIf { it.isAttached } ?: return null
            return coords.boundsInWindow()
        }

    // 菜单定位与可用性按可见区域判断，回放完整图层时不能按裁切后的宽高缩放。
    internal val returnBounds: Rect?
        get() {
            if (!attached) return null
            val coords = coordinates?.takeIf { it.isAttached } ?: return null
            val visibleBounds = coords.boundsInWindow()
            val clipped = visibleBounds.size != coords.size.toSize()
            return if (clipped && (!visibleBounds.isEmpty || !visible)) {
                coords.boundsInWindow(clipBounds = false)
            } else null
        }

    val anchorBounds: Rect? get() = bounds
    internal var visible by mutableStateOf(true)
    internal var press: AppSingleChoicePopupPress? = null
    val isAvailable: Boolean get() = enabled && bounds?.isEmpty == false && layer?.isReleased == false

    internal fun updateCoordinates(coords: LayoutCoordinates) {
        coordinates = coords
        if (!attached) attached = true
    }

    internal fun clear() {
        press?.cancel()
        press = null
        coordinates = null
        attached = false
        visible = true
    }
}

@Composable
fun rememberAppGlassMenuSource(): AppGlassMenuSource {
    val enabled = appGlassMenuAvailable()
    val layer = if (enabled) rememberGraphicsLayer() else null
    val source = remember(enabled, layer) { AppGlassMenuSource(enabled, layer) }
    DisposableEffect(source) {
        onDispose {
            source.clear()
            val l = source.layer
            if (l != null && !l.isReleased && (l.size.width > 1 || l.size.height > 1)) {
                l.record(
                    density = androidx.compose.ui.unit.Density(1f),
                    layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
                    size = androidx.compose.ui.unit.IntSize(1, 1),
                ) {}
            }
        }
    }
    return source
}

private fun Modifier.appGlassMenuSourceCapture(source: AppGlassMenuSource): Modifier =
    onPlaced { source.updateCoordinates(it) }
        .drawWithContent {
            val targetLayer = source.layer
            if (targetLayer == null) {
                if (source.visible) drawContent()
            } else {
                targetLayer.record { this@drawWithContent.drawContent() }
                if (source.visible) drawLayer(targetLayer)
            }
        }

fun Modifier.appGlassMenuSource(
    source: AppGlassMenuSource,
    onOpen: (() -> Unit)? = null,
    enabled: Boolean = true,
    // 外层已捕获完整玻璃时，子控件只保留按住打开手势，不覆盖外层边界与图层。
    captureSurface: Boolean = true,
    // 原生锚点菜单可显式记录位置；不启用玻璃快照或按住手势。
    trackAnchorWhenDisabled: Boolean = false,
): Modifier {
    if (!source.enabled) {
        return if (trackAnchorWhenDisabled) {
            onPlaced { source.updateCoordinates(it) }
        } else this
    }
    val hasPressGesture = enabled && onOpen != null
    if (!hasPressGesture) {
        return if (captureSurface) this.appGlassMenuSourceCapture(source) else this
    }
    return this.composed {
        val pressModifier = rememberChoicePopupPressModifier(
            enabled = true,
            consumeInInitial = true,
            toWindow = { (source.bounds?.topLeft ?: androidx.compose.ui.geometry.Offset.Zero) + it },
            onOpen = { press -> source.press?.cancel(); source.press = press; onOpen.invoke() },
        )
        if (!captureSurface) return@composed pressModifier
        Modifier.then(pressModifier).appGlassMenuSourceCapture(source)
    }
}

val LocalAppGlassMenuSource = androidx.compose.runtime.compositionLocalOf<AppGlassMenuSource?> { null }

/** 只包裹触发控件与菜单入口，不包裹页面内容或长按卡片。 */
@Composable
fun AppGlassMenuAnchor(
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val source = rememberAppGlassMenuSource()
    androidx.compose.foundation.layout.Box(modifier.appGlassMenuSource(source, onOpen, enabled)) {
        androidx.compose.runtime.CompositionLocalProvider(LocalAppGlassMenuSource provides source) { content() }
    }
}
