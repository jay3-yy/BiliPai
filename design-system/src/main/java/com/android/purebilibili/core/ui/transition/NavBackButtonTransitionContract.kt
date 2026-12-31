package com.android.purebilibili.core.ui.transition

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.LocalAppIconButtonGlassSurfaceProvided
import com.android.purebilibili.core.ui.components.LocalAppTopBarIconDecorationEnabled
import com.android.purebilibili.core.ui.components.LocalAppTopBarIconDecorator
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import com.android.purebilibili.core.ui.rememberAppBackIcon
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private const val AUTO_BACK_SLOT_MAX_ASPECT_RATIO = 1.5f

/**
 * 顶栏返回胶囊可选文字/未读计数负载（如 `< 1219` 或 `< 设置`）：
 * - [isNumericBadge] 为 true 时采用高对比胶囊徽标样式（对齐 `< 1219` 未读数）；
 * - 为 false 时采用精简父页标题文字（对齐 `< 设置`）。
 */
@Immutable
data class NavBackButtonLabelSpec(
    val text: String,
    val isNumericBadge: Boolean = false,
)

/** 真实顶栏返回按钮在跨页液态形变或目标端水滴浮现期间的图层变换。 */
data class NavBackButtonRealTransform(
    val alpha: Float = 1f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
) {
    companion object {
        val Identity = NavBackButtonRealTransform()
    }
}

/**
 * 导航入口未缩放布局根坐标容器：
 * 位于共享容器 `graphicsLayer` 内部，供顶栏返回按钮直接换算静止宿主坐标，
 * 避免飞行形变或父页景深缩放导致锚点位置漂移。
 */
class NavBackButtonEntryRootRef {
    var coordinates: LayoutCoordinates? = null
}

/**
 * 跨模块顶栏返回按钮形变锚点注册协议：
 * `:design-system` 中的 [com.android.purebilibili.core.ui.AppTopBar] 与 [AppTopBarBackCapsule]
 * 通过此接口向 `:app` 导航宿主上报静止坐标、可选文字负载并响应跨页真宽度液态接力与落位回弹。
 */
interface NavBackButtonAnchorRegistry {
    val hostView: View?

    fun updateAnchor(
        owner: Any,
        token: Any,
        rectInHost: Rect,
        explicit: Boolean,
        isCloseIcon: Boolean,
        label: NavBackButtonLabelSpec? = null,
    )

    fun clearAnchor(owner: Any, token: Any)

    fun resolveRealButtonTransform(owner: Any, token: Any): NavBackButtonRealTransform
}

val LocalNavBackButtonAnchorRegistry = staticCompositionLocalOf<NavBackButtonAnchorRegistry?> { null }
val LocalNavBackButtonAnchorOwner = staticCompositionLocalOf<Any?> { null }
val LocalNavBackButtonEntryRootRef = staticCompositionLocalOf<NavBackButtonEntryRootRef?> { null }
/** 由导航宿主按真实返回栈父页注入的自动返回胶囊文字（如 `< 设置` / `< 消息` / `< 我的`）。 */
val LocalNavBackButtonAutoLabel = compositionLocalOf<NavBackButtonLabelSpec?> { null }

/**
 * 将顶栏返回按钮或带标题/未读计数文字的返回胶囊注册到跨页形变注册表。
 * - [autoSlot] 为 true 且未指定 [label] 时，自动跳过空槽或包含多控件的宽复合槽；
 * - 所有逐帧状态仅在 `graphicsLayer` 阶段读取，不触发页面重组。
 */
@Composable
fun Modifier.navBackButtonTransitionAnchor(
    autoSlot: Boolean = false,
    isCloseIcon: Boolean = false,
    label: NavBackButtonLabelSpec? = null,
): Modifier {
    val registry = LocalNavBackButtonAnchorRegistry.current ?: return this
    val owner = LocalNavBackButtonAnchorOwner.current ?: return this
    val view = LocalView.current
    if (registry.hostView != null && registry.hostView !== view) return this
    val entryRootRef = LocalNavBackButtonEntryRootRef.current
    val token = remember { Any() }
    val normalizedLabel = remember(label) {
        label?.takeIf { it.text.isNotBlank() }?.let { it.copy(text = it.text.trim()) }
    }
    val lastValidRect = remember(registry, owner, token) { arrayOfNulls<Rect>(1) }
    SideEffect {
        val cachedRect = lastValidRect[0]
        if (cachedRect != null) {
            registry.updateAnchor(
                owner = owner,
                token = token,
                rectInHost = cachedRect,
                explicit = !autoSlot || normalizedLabel != null,
                isCloseIcon = isCloseIcon,
                label = normalizedLabel,
            )
        }
    }
    DisposableEffect(registry, owner, token) {
        onDispose {
            lastValidRect[0] = null
            registry.clearAnchor(owner, token)
        }
    }

    return this
        .onGloballyPositioned { coords ->
            if (!coords.isAttached) {
                lastValidRect[0] = null
                registry.clearAnchor(owner, token)
                return@onGloballyPositioned
            }
            val width = coords.size.width.toFloat()
            val height = coords.size.height.toFloat()
            val rejectCompositeSlot = autoSlot && normalizedLabel == null &&
                width > height * AUTO_BACK_SLOT_MAX_ASPECT_RATIO
            if (width <= 1f || height <= 1f || rejectCompositeSlot) {
                lastValidRect[0] = null
                registry.clearAnchor(owner, token)
                return@onGloballyPositioned
            }
            val entryRoot = entryRootRef?.coordinates?.takeIf { it.isAttached }
            val topLeft = if (entryRoot != null) {
                runCatching { entryRoot.localPositionOf(coords, Offset.Zero) }
                    .getOrElse { coords.positionInRoot() }
            } else {
                coords.positionInRoot()
            }
            if (!topLeft.x.isFinite() || !topLeft.y.isFinite()) {
                lastValidRect[0] = null
                registry.clearAnchor(owner, token)
                return@onGloballyPositioned
            }
            val rect = Rect(topLeft.x, topLeft.y, topLeft.x + width, topLeft.y + height)
            lastValidRect[0] = rect
            registry.updateAnchor(
                owner = owner,
                token = token,
                rectInHost = rect,
                explicit = !autoSlot || normalizedLabel != null,
                isCloseIcon = isCloseIcon,
                label = normalizedLabel,
            )
        }
        .graphicsLayer {
            val transform = registry.resolveRealButtonTransform(owner, token)
            transformOrigin = TransformOrigin.Center
            alpha = transform.alpha
            scaleX = transform.scaleX
            scaleY = transform.scaleY
        }
}

/**
 * 返回胶囊内的统一文字/数字徽标视图（供静止顶栏胶囊与跨页形变叠层共用，确保像素级零跳变交接）：
 * - 数字未读徽标固定 `19.dp` 紧凑高度与 `minWidth = 19.dp`（单位数 `1` 为正圆，多位数 `1219` 为横向扁胶囊），
 *   关闭 `includeFontPadding` 与大行高冗余，留足上下液态玻璃呼吸边距。
 */
@Composable
fun AppBackCapsuleLabelChip(
    label: NavBackButtonLabelSpec,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    if (label.isNumericBadge) {
        val horizontalPad = if (label.text.length <= 1) 0.dp else 5.5.dp
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .defaultMinSize(minWidth = 19.dp, minHeight = 19.dp)
                .clip(CircleShape)
                .background(contentColor)
                .padding(horizontal = horizontalPad, vertical = 1.dp),
        ) {
            Text(
                text = label.text,
                color = MaterialTheme.colorScheme.surface,
                style = TextStyle(
                    fontSize = 11.5.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    } else {
        Text(
            text = label.text,
            color = contentColor,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier.widthIn(max = 84.dp),
        )
    }
}

/**
 * 可选携带父页标题或未读计数的顶栏返回胶囊（如 `< 1219` / `< 设置`）：
 * - [label] 为空时直接退化为标准 [AppIconButton]，不改变既有单图标按钮外观；
 * - [label] 非空时以标准 `40.dp` 高度体育场胶囊展示并显式注册真实宽度与文字负载，
 *   跨页转场时与目标页圆形 `<` 按钮或另一文字胶囊自动完成真宽度液态融解。
 */
@Composable
fun AppTopBarBackCapsule(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    label: NavBackButtonLabelSpec? = null,
    allowAutoLabel: Boolean = true,
    icon: ImageVector = rememberAppBackIcon(),
    isCloseIcon: Boolean = false,
) {
    val autoLabel = if (allowAutoLabel && !isCloseIcon) LocalNavBackButtonAutoLabel.current else null
    val activeLabel = (label ?: autoLabel)
        ?.takeIf { it.text.isNotBlank() }
        ?.let { it.copy(text = it.text.trim()) }
    if (activeLabel == null) {
        AppIconButton(
            onClick = onClick,
            modifier = modifier.navBackButtonTransitionAnchor(
                autoSlot = false,
                isCloseIcon = isCloseIcon,
                label = null,
            ),
        ) {
            AppIcon(imageVector = icon, contentDescription = contentDescription)
        }
        return
    }
    val decorator = LocalAppTopBarIconDecorator.current.takeIf {
        LocalAppTopBarIconDecorationEnabled.current
    }
    val contentColor = LocalContentColor.current
    val feedbackClick = appActionWithFeedback(onClick)
    val anchorModifier = modifier.navBackButtonTransitionAnchor(
        autoSlot = false,
        isCloseIcon = isCloseIcon,
        label = activeLabel,
    )
    val capsuleContent: @Composable (Modifier) -> Unit = { shellModifier ->
        val glassSurfaceProvided = LocalAppIconButtonGlassSurfaceProvided.current
        // 液态玻璃开启时底壳由真实玻璃装饰器（BottomBarMatchedReusableLiquidDock）提供，
        // 原生 MD3 / Miuix 非玻璃模式保持透明底色，绝不强加假玻璃灰底胶囊。
        val fallbackBackground = if (glassSurfaceProvided || !LocalAppThemeConfig.current.liquidGlassEnabled) {
            Color.Transparent
        } else {
            AppSurfaceTokens.surfaceContainer().copy(alpha = 0.72f)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = shellModifier
                .height(AppChromeSizeTokens.TopBarIconVisualSize)
                .defaultMinSize(minWidth = AppChromeSizeTokens.TopBarIconVisualSize)
                .clip(CircleShape)
                .then(
                    if (fallbackBackground != Color.Transparent) {
                        Modifier.background(fallbackBackground, CircleShape)
                    } else Modifier
                )
                .clickable(role = Role.Button, onClick = feedbackClick)
                .semantics { this.contentDescription = contentDescription }
                .padding(start = 10.dp, end = if (activeLabel.isNumericBadge) 10.dp else 13.dp),
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            AppBackCapsuleLabelChip(
                label = activeLabel,
                contentColor = contentColor,
            )
        }
    }
    if (decorator != null) {
        CompositionLocalProvider(LocalAppTopBarIconDecorationEnabled provides false) {
            decorator.RenderCapsule(anchorModifier, enabled = true, content = capsuleContent)
        }
    } else {
        capsuleContent(anchorModifier)
    }
}
