// Floating bottom bar structure and interactions. Liquid effects use project-local
// Miuix-aligned helpers.
// Drag/press/highlight use the local DampedDragAnimation + InteractiveHighlight — not
// the design-system damped-drag state stack used by top tabs / segmented controls.
//
// Three layers:
//   Box (caller owns width; do not force IntrinsicSize.Min or fillMaxWidth)
//   ├─ Base Row (unselected)     // dropShadow + drawBackdrop(vibrancy+blur+lens) + shellHeight
//   ├─ Foreground Row (active)   // alpha=0 + replayed capture + drawBackdrop + indicatorHeight
//   └─ Moving indicator Box      // combinedBackdrop + lens(depth, chromatic) + innerShadow
// Segmented controls share the same captured content, lens and dispersion as the home dock.
//
// BiliPai-only knobs: nullable backdrop, shellHeight / indicatorHeight parameters.
package com.android.purebilibili.feature.home.components

import com.android.purebilibili.core.ui.liquidglass.primitives.setGlassRoundRect
import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import com.android.purebilibili.core.ui.liquidglass.primitives.drawGlassFrontRim

import com.android.purebilibili.core.ui.animation.rememberLiquidIndicatorWobble
import com.android.purebilibili.core.ui.animation.liquidWobbleScaleX
import com.android.purebilibili.core.ui.animation.liquidWobbleScaleY

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import android.os.SystemClock
import androidx.compose.ui.platform.LocalViewConfiguration
import com.android.purebilibili.core.ui.AppActionHaptics
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.constrainHeight
import kotlin.math.roundToInt
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.android.purebilibili.feature.home.components.liquid.InnerShadow
import com.android.purebilibili.feature.home.components.liquid.innerShadow
import com.android.purebilibili.feature.home.components.liquid.lens
import com.android.purebilibili.feature.home.components.liquid.rememberCombinedBackdrop
import com.android.purebilibili.feature.home.components.liquid.vibrancy
import com.android.purebilibili.core.store.LiquidGlassReadabilityMode
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.resolveMatchedLiquidIndicatorGeometry
import com.android.purebilibili.feature.home.components.miuix.DampedDragAnimation
import com.android.purebilibili.feature.home.components.miuix.DampedDragTrackingMode
import com.android.purebilibili.feature.home.components.miuix.InteractiveHighlight
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import com.android.purebilibili.core.ui.liquidglass.optical.drawGlassEdgeStroke
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.material3.LocalContentColor as M3LocalContentColor
import top.yukonga.miuix.kmp.theme.LocalContentColor as MiuixLocalContentColor

val LocalFloatingBottomBarContentColor = compositionLocalOf { Color.Unspecified }

@Composable
private fun ProvideFloatingBottomBarContentColor(
    colorState: State<Color>,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalFloatingBottomBarContentColor provides colorState.value,
        content = content,
    )
}

internal val LocalFloatingBottomBarSelectedContentColor =
    staticCompositionLocalOf { Color.Unspecified }

val LocalFloatingBottomBarTabScale = staticCompositionLocalOf { { 1f } }

private val LocalFloatingBottomBarActionFeedback = staticCompositionLocalOf<(() -> Unit) -> Unit> { { action -> action() } }
private val LocalFloatingBottomBarTapFeedback = staticCompositionLocalOf<(Int) -> Unit> { { _ -> } }
internal val LocalFloatingBottomBarSingleDragRecoil = staticCompositionLocalOf { false }

internal val LocalFloatingBottomBarIndicatorPosition = staticCompositionLocalOf { { 0f } }

internal val LocalFloatingBottomBarItemSelectionScale = staticCompositionLocalOf { { 1f } }

internal val LocalFloatingBottomBarItemAlignmentOffset =
    staticCompositionLocalOf<(Int) -> Float> { { 0f } }

internal val LocalFloatingBottomBarBaseContentAlpha =
    staticCompositionLocalOf<(Int) -> Float> { { 1f } }

private val IdentityFloatProvider: () -> Float = { 1f }

internal val LocalFloatingBottomBarIndicatorStretchX =
    staticCompositionLocalOf { IdentityFloatProvider }

/** 激活内容捕获层会为指示器提供每个槽位的选中态图标。 */
internal val LocalFloatingBottomBarActiveContent = staticCompositionLocalOf { false }

private val LocalFloatingBottomBarContentVerticalPadding = staticCompositionLocalOf { 0.dp }

// Keep wide dock shells calmer than individual elastic buttons.
internal const val DOCK_SHELL_ELASTIC_GAIN = 0.6f
internal val DockDragEdgeScrollSpeed = 360.dp
private const val DOCK_SHELL_MAX_EXTRA_STRETCH = 0.025f

internal fun resolveDockDragTranslationPx(crossAxisExtentPx: Float, dragPx: Float): Float {
    val extent = crossAxisExtentPx.coerceAtLeast(1f)
    return extent * kotlin.math.tanh(0.05f * dragPx / extent) * DOCK_SHELL_ELASTIC_GAIN
}

internal suspend fun ScrollState.scrollDockWhileDragging(
    density: Density,
    isDragging: () -> Boolean,
    slotExtentPx: () -> Float,
    slotCenterInContentPx: (Float) -> Float,
    viewportExtentPx: () -> Float,
    onConsumed: (Float, Float) -> Unit,
) {
    val speed = with(density) { DockDragEdgeScrollSpeed.toPx() }
    snapshotFlow(isDragging).collectLatest { dragging ->
        if (!dragging) return@collectLatest
        scroll {
            var previousFrame = withFrameNanos { it }
            while (isDragging()) {
                val frame = withFrameNanos { it }
                val seconds = ((frame - previousFrame) / 1_000_000_000f).coerceIn(0f, 0.032f)
                previousFrame = frame
                val slot = slotExtentPx()
                if (slot <= 0f) continue
                val viewport = viewportExtentPx()
                val center = slotCenterInContentPx(slot) - this@scrollDockWhileDragging.value
                val edge = minOf(slot * 0.65f, viewport / 3f)
                val velocity = resolveDockDragEdgeScrollFraction(center, viewport, edge) * speed
                val consumed = scrollBy(velocity * seconds)
                if (consumed != 0f) onConsumed(consumed, slot)
            }
        }
    }
}

@Immutable
class FloatingBottomBarColors(
    val containerColor: Color,
    val indicatorColor: Color,
    val contentColor: Color,
    val activeContentColor: Color
)

object FloatingBottomBarDefaults {
    @Composable
    fun colors(
        containerColor: Color = com.android.purebilibili.core.ui.AppSurfaceTokens.surfaceContainer(),
        indicatorColor: Color = com.android.purebilibili.core.ui.AppSurfaceTokens.primary(),
        contentColor: Color = com.android.purebilibili.core.ui.AppSurfaceTokens.onSurface(),
        activeContentColor: Color = indicatorColor
    ): FloatingBottomBarColors = FloatingBottomBarColors(
        containerColor = containerColor,
        indicatorColor = indicatorColor,
        contentColor = contentColor,
        activeContentColor = activeContentColor
    )
}

enum class FloatingBottomBarMode {
    LiquidGlass,
    Blur,
    None
}

/** Solid Miuix fallback: keeps BiliPai slots without creating any backdrop or glass state. */
@Composable
fun PlainMiuixFloatingBottomBar(
    selectedIndex: Int,
    onSelected: (index: Int) -> Unit,
    onReselected: () -> Unit = {},
    tabsCount: Int,
    modifier: Modifier = Modifier,
    colors: FloatingBottomBarColors = FloatingBottomBarDefaults.colors(),
    indicatorContainerColor: Color = colors.indicatorColor.copy(alpha = 0.14f),
    shellOverlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val safeCount = tabsCount.coerceAtLeast(1)
    val maxIndex = safeCount - 1
    val shape = remember { resolveSharedBottomBarCapsuleShape() }
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()
    val selectedIndexLatest = rememberUpdatedState(selectedIndex)
    val onSelectedLatest = rememberUpdatedState(onSelected)
    val onReselectedLatest = rememberUpdatedState(onReselected)
    val indicatorHorizontalOverflow = 3.dp
    val indicatorHorizontalOverflowPx = with(density) { indicatorHorizontalOverflow.toPx() }
    val offsetAnimation = remember { Animatable(0f) }
    val offsetJobHolder = remember { object { var job: Job? = null } }
    val rubberBandPx = with(density) { 4.dp.toPx() }
    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer {
                val widthPx = size.width.coerceAtLeast(1f)
                val fraction = (offsetAnimation.value / widthPx).fastCoerceIn(-1f, 1f)
                translationX = rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
            }
            .dropShadow(
                shape = shape,
                shadow = Shadow(radius = 10.dp, color = Color.Black, alpha = 0.16f),
            )
            .background(colors.containerColor, shape),
    ) {
        if (shellOverlay != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape),
                content = shellOverlay,
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
        val itemWidth = maxWidth / safeCount
        val itemWidthPx = with(density) { itemWidth.toPx() }
        val dragAnimation = remember(animationScope, safeCount, itemWidthPx, isLtr) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedIndexLatest.value.coerceIn(0, maxIndex).toFloat(),
                valueRange = 0f..maxIndex.toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 52f / 56f,
                trackingMode = DampedDragTrackingMode.DIRECT,
                onDragStarted = {
                    offsetJobHolder.job?.cancel()
                },
                onDragStopped = {
                    val targetIndex = settleSelection()
                    if (targetIndex != selectedIndexLatest.value.coerceIn(0, maxIndex)) {
                        onSelectedLatest.value(targetIndex)
                    }
                    offsetJobHolder.job?.cancel()
                    offsetJobHolder.job = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDragCancelled = {
                    val selected = selectedIndexLatest.value.coerceIn(0, maxIndex).toFloat()
                    animateToValue(selected, animatePress = false)
                    offsetJobHolder.job?.cancel()
                    offsetJobHolder.job = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDrag = { _, dragAmount ->
                    if (itemWidthPx > 0f) {
                        val direction = if (isLtr) 1f else -1f
                        dragBySlotExtent(dragAmount.x * direction, itemWidthPx)
                        offsetJobHolder.job?.cancel()
                        offsetJobHolder.job = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                        }
                    }
                },
            )
        }
        LaunchedEffect(dragAnimation, selectedIndex, maxIndex) {
            if (!dragAnimation.isDragging) {
                dragAnimation.animateToValue(
                    selectedIndex.coerceIn(0, maxIndex).toFloat(),
                    animatePress = false,
                )
            }
        }
        val indicatorVisualModifier = Modifier.graphicsLayer {
            val direction = if (isLtr) 1f else -1f
            translationX = (itemWidthPx * dragAnimation.value - indicatorHorizontalOverflowPx) * direction
            val velocityStretch = (abs(dragAnimation.velocity) / 8f * 0.18f).coerceIn(0f, 0.18f)
            scaleX = dragAnimation.scaleX * (1f + velocityStretch)
            scaleY = dragAnimation.scaleY
        }
        val indicatorHitTargetModifier = Modifier.graphicsLayer {
            val direction = if (isLtr) 1f else -1f
            translationX = itemWidthPx * dragAnimation.value * direction
        }
        Box(
            modifier = indicatorVisualModifier
                // One slot already fills the content band. Allow the pill to extend
                // into the shell padding while the row and hit target keep the slot width.
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .width(itemWidth + indicatorHorizontalOverflow * 2)
                .fillMaxHeight()
                .clip(shape)
                // 外层已按胶囊轮廓裁剪，内部改用单矩形填充，避免半透明路径/圆角在 y=h/2 处出现 2x alpha 接缝。
                .background(indicatorContainerColor),
        )
        CompositionLocalProvider(
            LocalFloatingBottomBarContentColor provides colors.contentColor,
            LocalFloatingBottomBarSelectedContentColor provides colors.activeContentColor,
            LocalFloatingBottomBarIndicatorPosition provides { dragAnimation.value },
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
        Box(
            modifier = indicatorHitTargetModifier
                .then(if (safeCount > 1) dragAnimation.modifier else Modifier)
                .clickable(
                    interactionSource = null,
                    indication = null,
                    role = Role.Tab,
                    onClick = { onReselectedLatest.value() },
                )
                .clearAndSetSemantics {}
                .width(itemWidth)
                .fillMaxHeight(),
        )
        }
    }
}

/** Flatter resting indicator; the shell and indicator retain the same capsule shape. */
val FloatingBottomBarIndicatorHeight: Dp = 56.dp

val FloatingBottomBarDefaultShellHeight: Dp = 56.dp

const val FloatingBottomBarPressedScale: Float =
    com.android.purebilibili.core.ui.BottomBarReferencePressedScale

internal const val EXTERNAL_PAGER_INDICATOR_CATCH_UP_EPSILON = 0.05f

/**
 * After the indicator is dragged onto a new tab, the host pager still reports the old page
 * for at least one frame. Keep that drag target so pager-follow cannot snap the pill back.
 */
internal fun resolveIndicatorOwnedTargetOnDragStop(
    targetIndex: Int,
    selectedIndex: Int,
    hasExternalPagerPosition: Boolean,
    indicatorPosition: Float = targetIndex.toFloat(),
): Int? {
    if (!hasExternalPagerPosition) return null
    if (targetIndex == selectedIndex && abs(indicatorPosition - targetIndex) <= 0.001f) return null
    return targetIndex
}

/**
 * Swallow pager-follow (snap + press) for the whole indicator-driven page animation.
 * Dropping ownership as soon as the pager is close re-enters follow `press()` and the
 * pill visibly blooms a second time while it is still moving.
 */
internal fun shouldSuppressExternalPagerIndicatorFollow(
    ownedTargetIndex: Int?,
    previousExternalPosition: Float?,
    externalPosition: Float?,
    isPagerScrolling: Boolean,
    catchUpEpsilon: Float = EXTERNAL_PAGER_INDICATOR_CATCH_UP_EPSILON,
    internalPosition: Float? = null,
): Boolean {
    if (ownedTargetIndex == null) return false
    val target = ownedTargetIndex.toFloat()
    if (
        previousExternalPosition != null &&
        externalPosition != null &&
        abs(externalPosition - target) > abs(previousExternalPosition - target) + 0.0001f
    ) {
        return false
    }
    if (isPagerScrolling) return true
    if (externalPosition == null) return true
    // 页面已到位时，仍让指示器完成自己的吸附，避免截断松手位置弹簧。
    if (internalPosition != null && abs(internalPosition - target) > 0.001f) return true
    return !isExternalPagerCaughtUpToOwnedTarget(
        ownedTargetIndex = ownedTargetIndex,
        externalPosition = externalPosition,
        catchUpEpsilon = catchUpEpsilon,
    )
}

internal fun isExternalPagerCaughtUpToOwnedTarget(
    ownedTargetIndex: Int?,
    externalPosition: Float?,
    catchUpEpsilon: Float = EXTERNAL_PAGER_INDICATOR_CATCH_UP_EPSILON,
): Boolean {
    if (ownedTargetIndex == null || externalPosition == null) return false
    return abs(externalPosition - ownedTargetIndex.toFloat()) <= catchUpEpsilon
}

internal fun shouldAnimateIndicatorToSelectedIndex(
    isDragging: Boolean,
    isPagerScrolling: Boolean,
    indicatorTarget: Float,
    selectedIndex: Int,
    ownedTargetIndex: Int?,
    hasExternalPagerFollow: Boolean = false,
    pendingDragSelectionOrigin: Int? = null,
): Boolean {
    if (isDragging || isPagerScrolling) return false
    if (selectedIndex == pendingDragSelectionOrigin) return false
    // Continuous external pager follow already owns the pill. A second discrete spring on top of
    // it is what makes multi-page tab switches look stepped.
    if (hasExternalPagerFollow && ownedTargetIndex == null) return false
    if (abs(indicatorTarget - selectedIndex.toFloat()) <= 0.001f) return false
    if (ownedTargetIndex != null && ownedTargetIndex != selectedIndex) return false
    return true
}

/** Pager scrolling includes tap animations; only a pointer drag may cancel a tap's shape. */
internal fun resolveFloatingDockWobbleManualInteraction(
    indicatorDragging: Boolean,
    pagerDragging: Boolean?,
    pagerScrolling: Boolean,
    tapMotionActive: Boolean,
    indicatorOwnsTarget: Boolean,
): Boolean = indicatorDragging || (pagerDragging ?:
    (pagerScrolling && !tapMotionActive && !indicatorOwnsTarget))

/** A scroll mutation without page displacement must not start a lens press pulse. */
internal fun shouldStartExternalPagerIndicatorPress(
    effectsEnabled: Boolean,
    isPagerScrolling: Boolean,
    externalPosition: Float?,
): Boolean {
    if (!effectsEnabled || !isPagerScrolling || externalPosition == null ||
        !externalPosition.isFinite()
    ) return false
    return abs(externalPosition - externalPosition.fastRoundToInt().toFloat()) > 0.001f
}

internal fun resolveFloatingDockVisualIndicatorPosition(
    internalPosition: Float,
    externalPosition: Float?,
    maxTabIndex: Int,
    externalPagerMotionEffectsEnabled: Boolean,
    isDragging: Boolean,
    ownedTargetIndex: Int?,
    isPagerScrolling: Boolean = false,
): Float {
    if (
        externalPagerMotionEffectsEnabled &&
        !isDragging &&
        ownedTargetIndex == null &&
        externalPosition != null
    ) {
        return externalPosition.coerceIn(0f, maxTabIndex.coerceAtLeast(0).toFloat())
    }
    return internalPosition
}

private class ExternalPagerIndicatorFollowGate {
    var ownedTargetIndex: Int? = null
    var previousExternalPosition: Float? = null
}

internal fun shouldStartFloatingDockPagerSelectionFeedback(
    targetIndex: Int,
    tapTargetIndex: Int?,
    dragOwnedTargetIndex: Int?,
    isDragging: Boolean,
): Boolean = !isDragging &&
    targetIndex != tapTargetIndex && targetIndex != dragOwnedTargetIndex

@Composable
fun RowScope.FloatingBottomBarItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    itemIndex: Int? = null,
    iconCrossScaleEnabled: Boolean = false,
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalFloatingBottomBarTabScale.current
    val indicatorPosition = LocalFloatingBottomBarIndicatorPosition.current
    val alignmentOffset = LocalFloatingBottomBarItemAlignmentOffset.current
    val baseContentAlpha = LocalFloatingBottomBarBaseContentAlpha.current
    val indicatorStretchX = LocalFloatingBottomBarIndicatorStretchX.current
    val activeContent = LocalFloatingBottomBarActiveContent.current
    val tapFeedback = LocalFloatingBottomBarTapFeedback.current
    val actionFeedback = LocalFloatingBottomBarActionFeedback.current
    val contentColor = LocalFloatingBottomBarContentColor.current
    val selectionScale = remember(itemIndex, indicatorPosition, iconCrossScaleEnabled) {
        {
            if (!iconCrossScaleEnabled || itemIndex == null) {
                1f
            } else {
                val coverage = (1f - abs(itemIndex.toFloat() - indicatorPosition()))
                    .coerceIn(0f, 1f)
                resolveNavigationIconCrossScale(
                    enabled = true,
                    coverage = coverage,
                )
            }
        }
    }

    // Do not clip(CircleShape): BiliPai reminder badges offset outside the icon and would be
    // cropped (BiliPai items are icon-only and can clip safely).
    // Exported copies can sit above the visible row even when their source does not
    // paint to the screen. Keep them out of hit testing so a tap reaches the visible
    // item's destination lock and press feedback before it submits navigation.
    val clickModifier = if (activeContent) Modifier else Modifier.clickable(
        enabled = enabled,
        interactionSource = null,
        indication = null,
        role = Role.Tab,
        onClick = {
            actionFeedback {
                if (!selected) itemIndex?.let(tapFeedback)
                onClick()
            }
        },
    )
    Column(
        modifier
            .then(clickModifier)
            .semantics {
                this.selected = selected
            }
            .fillMaxHeight()
            .weight(1f)
            .padding(vertical = LocalFloatingBottomBarContentVerticalPadding.current)
            .graphicsLayer {
                val s = scale()
                val stretch = if (activeContent) indicatorStretchX() else 1f
                scaleX = resolveFloatingDockCapturedContentHorizontalScale(
                    itemScale = s,
                    indicatorScaleX = stretch,
                    indicatorScaleY = 1f,
                )
                scaleY = s
                translationX = itemIndex?.let(alignmentOffset) ?: 0f
                alpha = if (!activeContent && itemIndex != null) {
                    baseContentAlpha(itemIndex)
                } else {
                    1f
                }
                // Keep badge pixels outside the item bounds.
                clip = false
            },
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val columnScope = this
        CompositionLocalProvider(
            MiuixLocalContentColor provides contentColor,
            M3LocalContentColor provides contentColor,
            LocalFloatingBottomBarItemSelectionScale provides selectionScale,
        ) {
            content(columnScope)
        }
    }
}

/** 隐藏采样可包含溢出徽标，外部仍以原槽位高度参与布局。 */
internal fun Modifier.floatingDockCaptureOverflow(
    contentHeight: Dp,
    verticalOverflow: Dp,
): Modifier = layout { measurable, constraints ->
    val baseHeight = contentHeight.roundToPx()
    val overflow = verticalOverflow.roundToPx().coerceAtLeast(0)
    val captureHeight = baseHeight + overflow * 2
    val placeable = measurable.measure(constraints.copy(
        minHeight = captureHeight,
        maxHeight = captureHeight,
    ))
    val height = constraints.constrainHeight(baseHeight)
    layout(placeable.width, height) {
        placeable.placeRelative(0, (height - captureHeight) / 2)
    }
}

@Composable
fun FloatingBottomBar(
    selectedIndex: () -> Int,
    onSelected: (index: Int) -> Unit,
    onReselected: () -> Unit = {},
    backdrop: Backdrop?,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    mode: FloatingBottomBarMode = FloatingBottomBarMode.LiquidGlass,
    colors: FloatingBottomBarColors = FloatingBottomBarDefaults.colors(),
    shellHeight: Dp = FloatingBottomBarDefaultShellHeight,
    indicatorHeight: Dp = FloatingBottomBarIndicatorHeight,
    indicatorWidth: Dp? = null,
    indicatorContentWidths: List<Dp>? = null,
    minimumIndicatorWidth: Dp = 0.dp,
    proportionalIndicatorReferenceWidth: Dp? = null,
    geometryMode: FloatingBottomBarGeometryMode = FloatingBottomBarGeometryMode.Dock,
    contentHorizontalPadding: Dp = 4.dp,
    contentVerticalPadding: Dp = 4.dp,
    tapPressRefractionEnabled: Boolean = true,
    indicatorIdleSurfaceColorOverride: Color? = null,
    indicatorPositionProvider: (() -> Float)? = null,
    isScrollInProgressProvider: () -> Boolean = { false },
    dragSelectionEnabled: Boolean = true,
    longPressDragSelectionEnabled: Boolean = false,
    dragTrackingMode: DampedDragTrackingMode = DampedDragTrackingMode.SPRING,
    onIndicatorPositionChanged: ((Float) -> Unit)? = null,
    onIndicatorDragStateChanged: ((Boolean) -> Unit)? = null,
    externalPagerMotionEffectsEnabled: Boolean = false,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
    drawShell: Boolean = true,
    onDockTranslationProviderChanged: (((() -> Float)) -> Unit)? = null,
    dragScrollState: ScrollState? = null,
    dragScrollViewportWidthPx: () -> Float = { 0f },
    dragScrollShellLeadingInsetPx: () -> Float = { 0f },
    dragScrollShellTrailingInsetPx: () -> Float = { 0f },
    dragScrollHorizontalBloomPx: Float = 0f,
    initialRowWidthPx: Int = 0,
    isPagerDraggingProvider: (() -> Boolean)? = null,
    pagerTargetPositionProvider: (() -> Float)? = null,
    isPagerNavigatingProvider: (() -> Boolean)? = null,
    enabled: Boolean = true,
    shellOverlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    // Do not use the system night flag here: BiliPai supports an app-only dark theme.
    val isInDark = resolveBottomBarDarkTheme(AppSurfaceTokens.background())
    val materialBlur = rememberMaterialBackdropBlur(liquidGlassTuning)
    val isLiquidGlassMode = mode == FloatingBottomBarMode.LiquidGlass
    val glassQualityTier = if (isLiquidGlassMode) {
        com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier.current
    } else null
    val dockMotionEnabled = !com.android.purebilibili.core.ui.LocalSystemReduceMotion.current &&
        com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    val globalDragFeedbackEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.globalDragFeedbackEnabled
    val shellDragDeformationEnabled = dockMotionEnabled && globalDragFeedbackEnabled
    val gravityGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate(
        respectComponentMotion = isLiquidGlassMode,
        // 原生拖动是功能输入；减少动态效果仅停掉边缘滚动帧任务，仍可直接选中标签。
        respectSystemReduceMotion = isLiquidGlassMode,
    )
    val parentGlass = com.android.purebilibili.core.ui.blur.LocalAppGlassContainer.current
        .takeIf { isLiquidGlassMode && com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled }
    val materialBackdrop = if (parentGlass != null) parentGlass.backdrop else backdrop
    val inheritDeformation = parentGlass?.ownsDeformation == true
    val segmentedGeometry = geometryMode != FloatingBottomBarGeometryMode.Dock
    val allowOverflow = isLiquidGlassMode || !segmentedGeometry
    val horizontalPadding = contentHorizontalPadding.coerceAtLeast(0.dp)
    val verticalPadding = contentVerticalPadding.coerceIn(0.dp, shellHeight.coerceAtLeast(0.dp) / 2)
    val horizontalPaddingLatest = rememberUpdatedState(horizontalPadding)
    val pillShape = if (isLiquidGlassMode) GlassCapsuleShape else resolveSharedBottomBarCapsuleShape()
    val isBlurMode = mode == FloatingBottomBarMode.Blur
    val adaptiveReadabilityEnabled = isLiquidGlassMode &&
        liquidGlassTuning.readabilityMode == LiquidGlassReadabilityMode.ADAPTIVE
    val adaptiveReadabilityState = rememberLiquidGlassAdaptiveReadabilityState(
        enabled = adaptiveReadabilityEnabled,
        samplingAllowed = enabled,
    )
    val resolvedContentColorState = rememberLiquidGlassAdaptiveContentColorState(
        stableColor = colors.contentColor,
        state = adaptiveReadabilityState,
        enabled = adaptiveReadabilityEnabled,
        contrastBackgroundColor = colors.containerColor,
    )
    val readabilityScrimColor = if (isInDark) Color.Black else Color.White
    val containerColor =
        if (isLiquidGlassMode) {
            colors.containerColor.copy(alpha = liquidGlassTuning.surfaceAlpha)
        } else {
            colors.containerColor
        }

    val density = LocalDensity.current
    val shellLensDp = resolveCompactDockLensDp(shellHeight.value)
    val pressBloomDp = resolveCompactDockPressBloomDp(shellHeight.value) * DOCK_SHELL_ELASTIC_GAIN
    val shellRefractionHeightDp = shellLensDp *
        liquidGlassTuning.refractionHeight / MIUIX_UPSTREAM_DOCK_SHELL_LENS_DP *
        liquidGlassTuning.contentDistortionScale
    val shellRefractionAmountDp = shellLensDp *
        liquidGlassTuning.refractionAmount / MIUIX_UPSTREAM_DOCK_SHELL_LENS_DP *
        liquidGlassTuning.contentDistortionScale
    val shellRefractionHeightPx = with(density) { shellRefractionHeightDp.dp.toPx() }
    val shellRefractionAmountPx = with(density) { shellRefractionAmountDp.dp.toPx() }
    val shellEffectPaddingPx = with(density) {
        resolveFloatingDockEffectPaddingDp(
            refractionAmountDp = shellRefractionAmountDp,
            pressBloomDp = pressBloomDp,
        ).dp.toPx()
    }
    val pressBloomPx = with(density) { pressBloomDp.dp.toPx() }
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val layoutDirection = LocalLayoutDirection.current
    val configuration = LocalConfiguration.current
    val systemGestures = WindowInsets.systemGestures
    val animationScope = rememberCoroutineScope()

    // 已知宽度的玻璃分段首帧就由胶囊绘制选中文字，避免先显示未选中的底层文字。
    // 后续尺寸仍以可见行的实际布局为准。
    var totalWidthPx by remember { mutableFloatStateOf(initialRowWidthPx.toFloat()) }
    var tabWidthPx by remember {
        mutableFloatStateOf(
            resolveFloatingDockSlotWidthPx(
                containerWidthPx = initialRowWidthPx.toFloat(),
                horizontalPaddingPx = with(density) { horizontalPadding.toPx() },
                itemCount = tabsCount,
            )
        )
    }
    val tabWidth = with(density) { tabWidthPx.toDp() }
    val fittedIndicatorWidth = if (indicatorWidth != null) {
        minOf(indicatorWidth, tabWidth).coerceAtLeast(minimumIndicatorWidth)
    } else {
        maxOf(tabWidth, minimumIndicatorWidth)
    }
    val fittedIndicatorWidthPx = with(density) { fittedIndicatorWidth.toPx() }
    val contentIndicatorWidthsPx = remember(indicatorContentWidths, density) {
        indicatorContentWidths?.map { with(density) { it.toPx() } }.orEmpty()
    }
    val fittedIndicatorHeight = resolveFloatingDockIndicatorHeightDp(
        requestedHeightDp = indicatorHeight.value,
        tabWidthDp = fittedIndicatorWidth.value,
        geometryMode = geometryMode,
        shellHeightDp = shellHeight.value,
        proportionalReferenceWidthDp = proportionalIndicatorReferenceWidth?.value,
    ).dp
    // Navigation capsules share the shell's rounded contour, inset by the current
    // resting margin. Derive the radius again as the dock changes size.
    val indicatorBaseShape = if (geometryMode != FloatingBottomBarGeometryMode.Segmented) {
        RoundedCornerShape(
            resolveFloatingDockIndicatorCornerRadiusDp(
                shellThicknessDp = shellHeight.value,
                indicatorThicknessDp = fittedIndicatorHeight.value,
                indicatorSlotExtentDp = fittedIndicatorWidth.value,
            ).dp,
        )
    } else {
        pillShape
    }
    val indicatorShape = remember(indicatorBaseShape, isLiquidGlassMode) {
        if (isLiquidGlassMode) indicatorBaseShape.withGlassCorners() else indicatorBaseShape
    }
    // Match the home top dock: capture unscaled labels at indicator height.
    // The consuming glass layer owns the capsule and label deformation together.
    val capturedContentHeight = fittedIndicatorHeight
    val matchedGeometry = remember(shellHeight, fittedIndicatorHeight, geometryMode) {
        resolveFloatingDockIndicatorGeometry(
            shellHeightDp = shellHeight.value,
            indicatorHeightDp = fittedIndicatorHeight.value,
            geometryMode = geometryMode,
        )
    }
    val pressedScale = matchedGeometry.pressedScale
    class DockDragHitTest {
        var dockWindowLeftPx = 0f
        var screenWidthPx = 0f
        var leftInsetPx = 0f
        var rightInsetPx = 0f
    }

    val dragHitTest = remember { DockDragHitTest() }
    val fallbackEdgePx = with(density) { FLOATING_DOCK_PREDICTIVE_BACK_EDGE_DP.dp.toPx() }
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val leftInsetPx = resolveFloatingDockDragEdgeInsetPx(
        systemInsetPx = systemGestures.getLeft(density, layoutDirection).toFloat(),
        fallbackPx = fallbackEdgePx,
    )
    val rightInsetPx = resolveFloatingDockDragEdgeInsetPx(
        systemInsetPx = systemGestures.getRight(density, layoutDirection).toFloat(),
        fallbackPx = fallbackEdgePx,
    )
    SideEffect {
        dragHitTest.screenWidthPx = screenWidthPx
        dragHitTest.leftInsetPx = leftInsetPx
        dragHitTest.rightInsetPx = rightInsetPx
    }

    val offsetAnimation = remember { Animatable(0f) }
    val offsetJobHolder = remember { object { var job: Job? = null } }
    val rubberBandPx = with(density) { 4.dp.toPx() }
    // 延迟到 graphicsLayer / draw 读取橡皮筋位移，避免拖动和回弹每帧触发整棵底栏重组。
    val panelOffsetProvider: () -> Float = remember(rubberBandPx, offsetAnimation) {
        {
            if (totalWidthPx == 0f) {
                0f
            } else {
                val fraction = (offsetAnimation.value / totalWidthPx).fastCoerceIn(-1f, 1f)
                rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
            }
        }
    }

    val safeTabsCount = tabsCount.coerceAtLeast(1)
    val maxTabIndex = (safeTabsCount - 1).coerceAtLeast(0)
    val selectedIndexLatest = rememberUpdatedState(selectedIndex)
    val onSelectedLatest = rememberUpdatedState(onSelected)
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION)
    val latestHaptic by rememberUpdatedState(haptic)
    val dockNavInteractive = LocalDockNavigationInteractive.current
    val effectiveEnabled = enabled && dockNavInteractive
    val interactionEnabled by rememberUpdatedState(effectiveEnabled)
    val hapticsEnabled by rememberUpdatedState(
        isLiquidGlassMode && effectiveEnabled && com.android.purebilibili.core.ui.LocalAppThemeConfig.current.hapticFeedbackEnabled
    )
    val touchSlopPx by rememberUpdatedState(LocalViewConfiguration.current.touchSlop)
    val gestureHaptics = remember(safeTabsCount, isLiquidGlassMode) { LiquidDockHapticPolicy() }
    val glassActionFeedback: (() -> Unit) -> Unit = { action ->
        if (effectiveEnabled) {
            if (isLiquidGlassMode) {
                AppActionHaptics.runAction {
                    if (hapticsEnabled) latestHaptic(HapticType.LIGHT)
                    action()
                }
            } else action()
        }
    }
    val onIndicatorPositionChangedLatest = rememberUpdatedState(onIndicatorPositionChanged)
    val onIndicatorDragStateChangedLatest = rememberUpdatedState(onIndicatorDragStateChanged)
    val dragScrollViewportWidthLatest = rememberUpdatedState(dragScrollViewportWidthPx)
    val dragScrollShellLeadingInsetLatest = rememberUpdatedState(dragScrollShellLeadingInsetPx)
    val dragScrollShellTrailingInsetLatest = rememberUpdatedState(dragScrollShellTrailingInsetPx)
    val indicatorPositionLatest by rememberUpdatedState(indicatorPositionProvider)
    val isScrollInProgressLatest by rememberUpdatedState(isScrollInProgressProvider)
    val isPagerDraggingLatest by rememberUpdatedState(isPagerDraggingProvider)
    val pagerTargetPositionLatest by rememberUpdatedState(pagerTargetPositionProvider)
    val isPagerNavigatingLatest by rememberUpdatedState(isPagerNavigatingProvider)
    val externalPagerMotionEffectsLatest by rememberUpdatedState(externalPagerMotionEffectsEnabled)
    val singleDragRecoil = isLiquidGlassMode && LocalFloatingBottomBarSingleDragRecoil.current
    val pagerFollowGate = remember { ExternalPagerIndicatorFollowGate() }
    var selectionTapFeedbackActive by remember { mutableStateOf(false) }
    var glassTapTarget by remember(isLiquidGlassMode, tabsCount) { mutableStateOf<Int?>(null) }
    var pendingDragSelectionOrigin by remember(isLiquidGlassMode, safeTabsCount) { mutableStateOf<Int?>(null) }
    val selectionTapFeedbackJob = remember {
        object {
            var job: Job? = null
            var generation: Long = 0L
        }
    }

    class DampedDragAnimationHolder {
        var instance: DampedDragAnimation? = null
    }
    val holder = remember { DampedDragAnimationHolder() }
    val interactiveHighlight =
        if (com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current) {
            remember(animationScope, holder, isLiquidGlassMode) {
                InteractiveHighlight(
                    animationScope = animationScope,
                    continuousCorners = isLiquidGlassMode,
                    // Glass touch light follows pointer lifetime independently of selection bloom.
                    pressProgressProvider = if (isLiquidGlassMode) null else {
                        { holder.instance?.pressProgress ?: 0f }
                    },
                    // 页面横滑没有 dock 指针事件，也需要为放大的指示器提供可折射亮光。
                    // 在绘制阶段读取分页进度；点按仍由原来的触摸亮光负责。
                    motionProgressProvider = if (isLiquidGlassMode) {
                        {
                            val animation = holder.instance
                            if (externalPagerMotionEffectsLatest && glassTapTarget == null &&
                                isScrollInProgressLatest() && animation?.isDragging == false
                            ) animation.pressProgress else 0f
                        }
                    } else null,
                )
            }
        } else {
            null
        }

    val dampedDragAnimation = remember(
        animationScope,
        safeTabsCount,
        density,
        isLtr,
        dragTrackingMode,
        isLiquidGlassMode,
        dockMotionEnabled,
        globalDragFeedbackEnabled,
        singleDragRecoil,
        gestureHaptics,
        interactiveHighlight,
        gravityGate,
    ) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndexLatest.value().coerceIn(0, maxTabIndex).toFloat(),
            valueRange = 0f..maxTabIndex.toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = pressedScale,
            trackingMode = dragTrackingMode,
            useMiuixIndicatorMotion = isLiquidGlassMode && dockMotionEnabled,
            animateGestureFeedback = dockMotionEnabled,
            dampDragReleaseScale = singleDragRecoil,
            // 液态玻璃且开启全局拖拽反馈时，允许按住胶囊后向下/斜向拉扯，驱动纵向橡皮筋位移与弹性放大，
            // 并消费手势避免松手误触发重选；关闭或非玻璃模式保留正交取消以让出点击与竖向滚动。
            cancelOnCrossAxis = !(isLiquidGlassMode && globalDragFeedbackEnabled),
            canDrag = { offset ->
                if (!interactionEnabled || !gravityGate.interactiveVisible) return@DampedDragAnimation false
                val animation = holder.instance ?: return@DampedDragAnimation true
                if (tabWidthPx == 0f) return@DampedDragAnimation false

                val indicatorX = animation.value * tabWidthPx
                val padding = with(density) { horizontalPaddingLatest.value.toPx() }
                val globalTouchX = if (isLtr) {
                    padding + indicatorX + offset.x
                } else {
                    totalWidthPx - padding - tabWidthPx - indicatorX + offset.x
                }
                if (globalTouchX !in 0f..totalWidthPx) return@DampedDragAnimation false
                if (segmentedGeometry) return@DampedDragAnimation true
                shouldAcceptFloatingDockDragAtWindowX(
                    windowX = dragHitTest.dockWindowLeftPx + globalTouchX,
                    screenWidthPx = dragHitTest.screenWidthPx,
                    leftInsetPx = dragHitTest.leftInsetPx,
                    rightInsetPx = dragHitTest.rightInsetPx,
                )
            },
            onDragStarted = { point ->
                // 页面跟随在绘制阶段读取最新位置，协程镜像可能晚一帧；抓取时对齐同一落点。
                if (externalPagerMotionEffectsLatest && glassTapTarget == null &&
                    pagerFollowGate.ownedTargetIndex == null
                ) {
                    indicatorPositionLatest?.invoke()?.let { snapTo(it) }
                }
                if (isLiquidGlassMode) {
                    gestureHaptics.start(targetValue, safeTabsCount, touchSlopPx / tabWidthPx.coerceAtLeast(1f))
                }
                selectionTapFeedbackJob.generation++
                selectionTapFeedbackJob.job?.cancel()
                selectionTapFeedbackActive = false
                glassTapTarget = null
                pendingDragSelectionOrigin = null
                val padding = with(density) { horizontalPaddingLatest.value.toPx() }
                val slotStart = if (isLtr) {
                    padding + targetValue * tabWidthPx
                } else {
                    totalWidthPx - padding - tabWidthPx - targetValue * tabWidthPx
                }
                val verticalOffset = if (segmentedGeometry) {
                    0f
                } else {
                    with(density) { (shellHeight - fittedIndicatorHeight).toPx() / 2f }
                }
                interactiveHighlight?.start(Offset(slotStart + point.x, verticalOffset + point.y))
                onIndicatorDragStateChangedLatest.value?.invoke(true)
                pagerFollowGate.ownedTargetIndex = null
                pagerFollowGate.previousExternalPosition = null
            },
            onDragStopped = {
                interactiveHighlight?.release()
                // The pointer gesture already owns press/release. Only settle the value here so
                // release is not launched twice and the indicator cannot visibly rebound twice.
                val targetIndex = settleSelection()
                val selected = selectedIndexLatest.value().coerceIn(0, maxTabIndex)
                pagerFollowGate.ownedTargetIndex = resolveIndicatorOwnedTargetOnDragStop(
                    targetIndex = targetIndex,
                    selectedIndex = selected,
                    hasExternalPagerPosition = indicatorPositionLatest != null,
                    indicatorPosition = if (isLiquidGlassMode) value else targetIndex.toFloat(),
                )
                pagerFollowGate.previousExternalPosition = null
                val hadGestureFeedback = gestureHaptics.finish()
                if (targetIndex != selected && interactionEnabled) {
                    if (singleDragRecoil && indicatorPositionLatest == null) {
                        // 两格控件直接提交选中值，状态回写前保留松手落点。
                        pendingDragSelectionOrigin = selected
                    }
                    if (isLiquidGlassMode && hadGestureFeedback) {
                        AppActionHaptics.runWithoutAdditionalFeedback { onSelectedLatest.value(targetIndex) }
                    } else onSelectedLatest.value(targetIndex)
                }
                onIndicatorDragStateChangedLatest.value?.invoke(false)
                offsetJobHolder.job?.cancel()
                offsetJobHolder.job = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    if (dockMotionEnabled) offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    else offsetAnimation.snapTo(0f)
                }
            },
            onDragCancelled = {
                interactiveHighlight?.release()
                gestureHaptics.finish()
                pendingDragSelectionOrigin = null
                pagerFollowGate.ownedTargetIndex = null
                pagerFollowGate.previousExternalPosition = null
                val selected = selectedIndexLatest.value().coerceIn(0, maxTabIndex)
                when {
                    !dockMotionEnabled -> snapTo(selected.toFloat())
                    isLiquidGlassMode -> updateValue(selected.toFloat())
                    else -> animateToValue(selected.toFloat(), animatePress = false)
                }
                onIndicatorDragStateChangedLatest.value?.invoke(false)
                offsetJobHolder.job?.cancel()
                offsetJobHolder.job = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    if (dockMotionEnabled) offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    else offsetAnimation.snapTo(0f)
                }
            },
            onDrag = { _, dragAmount ->
                interactiveHighlight?.let { light ->
                    light.updatePosition(light.currentPosition + dragAmount)
                }
                if (tabWidthPx > 0f) {
                    val direction = if (isLtr) 1f else -1f
                    val nextPosition = dragBySlotExtent(dragAmount.x * direction, tabWidthPx)
                    if (isLiquidGlassMode && gestureHaptics.update(nextPosition, SystemClock.uptimeMillis()) && hapticsEnabled) {
                        latestHaptic(HapticType.GESTURE_STEP)
                    }
                    if (shellDragDeformationEnabled) {
                        offsetJobHolder.job?.cancel()
                        offsetJobHolder.job = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                        }
                    }
                }
            }
        ).also { holder.instance = it }
    }
    val selectionTapFeedback: (Int) -> Unit = { targetIndex ->
        if (isLiquidGlassMode) {
            glassTapTarget = targetIndex.coerceIn(0, maxTabIndex)
            pendingDragSelectionOrigin = null
            pagerFollowGate.ownedTargetIndex = null
            pagerFollowGate.previousExternalPosition = null
            // One spring owns the whole tap; pager traversal cannot restart its bloom.
            dampedDragAnimation.animateToValue(targetIndex.toFloat())
        }
        if (!isLiquidGlassMode && interactiveHighlight != null) {
            val generation = ++selectionTapFeedbackJob.generation
            selectionTapFeedbackJob.job?.cancel()
            selectionTapFeedbackActive = true
            dampedDragAnimation.press()
            // This independent job cannot be cancelled by the pager's snapTo.
            // The business click below does not wait for it or the scale spring.
            selectionTapFeedbackJob.job = animationScope.launch {
                try {
                    withTimeoutOrNull(com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion.BloomWaitMillis) {
                        snapshotFlow { minOf(dampedDragAnimation.scaleX, dampedDragAnimation.scaleY) }
                            .first { it >= pressedScale }
                    }
                    // Pager snapTo continuously updates targetValue, so comparing the
                    // local animation with its own target cannot detect click completion.
                    // Hold the bloom until the clicked destination really lands; a new
                    // click or a pointer drag cancels this job instead of a fixed timeout.
                    snapshotFlow {
                        val position = indicatorPositionLatest?.invoke() ?: dampedDragAnimation.value
                        !isScrollInProgressLatest() && abs(position - targetIndex.toFloat()) <= com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion.SettleTolerance
                    }.first { it }
                    if (!dampedDragAnimation.isDragging) dampedDragAnimation.release()
                } finally {
                    if (selectionTapFeedbackJob.generation == generation) selectionTapFeedbackActive = false
                }
            }
        }
    }
    // Programmatic return is one selection, even when the pager crosses several pages.
    // Native materials and actual finger-driven paging retain their existing behavior.
    LaunchedEffect(dampedDragAnimation, isLiquidGlassMode, maxTabIndex) {
        if (!isLiquidGlassMode) return@LaunchedEffect
        snapshotFlow {
            if (isPagerNavigatingLatest?.invoke() == true) {
                pagerTargetPositionLatest?.invoke()?.roundToInt()?.coerceIn(0, maxTabIndex)
            } else null
        }.collect { target ->
            // 松手触发的同目标切页仍由拖动吸附负责，不再启动一次点按膨胀。
            if (target != null && shouldStartFloatingDockPagerSelectionFeedback(
                    targetIndex = target,
                    tapTargetIndex = glassTapTarget,
                    dragOwnedTargetIndex = pagerFollowGate.ownedTargetIndex,
                    isDragging = dampedDragAnimation.isDragging,
                )
            ) {
                selectionTapFeedback(target)
            }
        }
    }
    LaunchedEffect(glassTapTarget, isLiquidGlassMode) {
        val target = glassTapTarget ?: return@LaunchedEffect
        snapshotFlow {
            val position = indicatorPositionLatest?.invoke() ?: selectedIndexLatest.value().toFloat()
            !isScrollInProgressLatest() &&
                abs(position - target) <= com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion.SettleTolerance &&
                abs(dampedDragAnimation.value - target) < 0.001f &&
                abs(dampedDragAnimation.scaleX - 1f) < 0.001f &&
                abs(dampedDragAnimation.scaleY - 1f) < 0.001f
        }.first { it }
        glassTapTarget = null
    }
    LaunchedEffect(isLiquidGlassMode) {
        if (!isLiquidGlassMode) return@LaunchedEffect
        // Older tab callers have no pointer signal; their own tap feedback owns the
        // entire programmatic scroll, so only unowned scrolling receives drag highlight.
        snapshotFlow {
            isPagerDraggingLatest?.invoke() ?: (isScrollInProgressLatest() && !selectionTapFeedbackActive && glassTapTarget == null)
        }.collect { dragging ->
            if (dragging) {
                if (glassTapTarget != null) {
                    selectionTapFeedbackJob.generation++
                    selectionTapFeedbackJob.job?.cancel()
                    selectionTapFeedbackActive = false
                }
                glassTapTarget = null
            }
        }
    }
    SideEffect {
        // Search reserving space beside the dock can retarget indicator geometry. Updating the
        // field keeps press bloom in sync without recreating the pointerInput owner.
        dampedDragAnimation.pressedScale = pressedScale
    }
    // 功能拖动要求组件在视口内、页面活跃且处于 RESUMED，不因减弱动态效果、关闭组件动画或分屏失焦失灵；
    // 边缘自动滚动只在真实拖动期间触发，仍遵守减弱动态效果门控。
    val dragInteractionActive = enabled && gravityGate.interactiveVisible
    val dragEdgeScrollActive = dragInteractionActive &&
        !com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
    LaunchedEffect(dampedDragAnimation, dragInteractionActive) {
        if (!dragInteractionActive) {
            pendingDragSelectionOrigin = null
            val wasDragging = dampedDragAnimation.isDragging
            dampedDragAnimation.cancelDrag()
            if (wasDragging) {
                gestureHaptics.finish()
                interactiveHighlight?.cancel()
                pagerFollowGate.ownedTargetIndex = null
                pagerFollowGate.previousExternalPosition = null
                onIndicatorDragStateChangedLatest.value?.invoke(false)
                offsetJobHolder.job?.cancel()
                offsetAnimation.snapTo(0f)
            }
        }
    }
    LaunchedEffect(dampedDragAnimation, dragScrollState, density, dragEdgeScrollActive) {
        if (!dragEdgeScrollActive) return@LaunchedEffect
        val scroll = dragScrollState ?: return@LaunchedEffect
        scroll.scrollDockWhileDragging(
            density = density,
            isDragging = { dampedDragAnimation.isDragging },
            slotExtentPx = { tabWidthPx },
            // Logical coordinates start at the first tab in both LTR and RTL.
            slotCenterInContentPx = { slot ->
                with(density) { horizontalPaddingLatest.value.toPx() } +
                    (dampedDragAnimation.targetValue + 0.5f) * slot
            },
            viewportExtentPx = { dragScrollViewportWidthLatest.value() },
        ) { consumed, slot ->
            dampedDragAnimation.updateValue(
                (dampedDragAnimation.targetValue + consumed / slot).coerceIn(0f, maxTabIndex.toFloat())
            )
            if (isLiquidGlassMode && gestureHaptics.update(dampedDragAnimation.targetValue, SystemClock.uptimeMillis()) && hapticsEnabled) {
                latestHaptic(HapticType.GESTURE_STEP)
            }
        }
    }
    // Pager swipes are already continuous state. When explicitly requested, read that position
    // in layout/draw instead of depending solely on the coroutine mirror above. This keeps the
    // indicator attached to the finger while an adjacent control is resizing the dock.
    val rawIndicatorPositionProvider: () -> Float = {
        if (isLiquidGlassMode && glassTapTarget != null) dampedDragAnimation.value else resolveFloatingDockVisualIndicatorPosition(
            internalPosition = dampedDragAnimation.value,
            externalPosition = indicatorPositionLatest?.invoke(),
            maxTabIndex = maxTabIndex,
            externalPagerMotionEffectsEnabled = externalPagerMotionEffectsEnabled,
            isDragging = dampedDragAnimation.isDragging,
            ownedTargetIndex = pagerFollowGate.ownedTargetIndex,
            isPagerScrolling = isScrollInProgressLatest(),
        )
    }
    val indicatorWidthPxProvider: () -> Float = {
        // Fixed-width docks do not depend on animated position during measurement.
        if (contentIndicatorWidthsPx.isEmpty()) fittedIndicatorWidthPx else {
            resolveFloatingDockContentIndicatorWidthPx(
                rawIndicatorPositionProvider(), contentIndicatorWidthsPx, fittedIndicatorWidthPx,
            )
        }
    }
    // Material boundary: native/blur and fixed-width docks retain their original width
    // modifier. Glass keeps continuous optical interpolation, while measurement observes
    // only the rounded pixel width, not every position/velocity update along the gesture.
    val indicatorWidthModifier = if (!isLiquidGlassMode || contentIndicatorWidthsPx.isEmpty()) {
        Modifier.width(fittedIndicatorWidth)
    } else {
        val latestWidthProvider = rememberUpdatedState(indicatorWidthPxProvider)
        val measuredWidth = remember {
            derivedStateOf(structuralEqualityPolicy()) {
                latestWidthProvider.value().roundToInt()
            }
        }
        Modifier.liquidIndicatorWidth { measuredWidth.value }
    }
    val shellContentInsetProvider: (Boolean) -> Float = { leading ->
        if (contentIndicatorWidthsPx.isEmpty() || !drawShell) 0f else {
            val index = if (leading) 0f else maxTabIndex.toFloat()
            resolveFloatingDockContentShellInsetPx(
                tabWidthPx,
                resolveFloatingDockContentIndicatorWidthPx(index, contentIndicatorWidthsPx, fittedIndicatorWidthPx),
            )
        }
    }
    val visualIndicatorPositionProvider: () -> Float = {
        val position = rawIndicatorPositionProvider()
        val scroll = dragScrollState
        if (scroll == null) position else resolveFloatingDockViewportIndicatorPosition(
            position = position,
            tabWidthPx = tabWidthPx,
            tabsCount = safeTabsCount,
            indicatorWidthPx = indicatorWidthPxProvider(),
            scrollOffsetPx = scroll.value.toFloat(),
            viewportWidthPx = dragScrollViewportWidthLatest.value(),
            horizontalPaddingPx = with(density) { horizontalPaddingLatest.value.toPx() },
            clampToViewport = dampedDragAnimation.isDragging &&
                (dragSelectionEnabled || longPressDragSelectionEnabled),
            shellLeadingInsetPx = dragScrollShellLeadingInsetLatest.value(),
            shellTrailingInsetPx = dragScrollShellTrailingInsetLatest.value(),
        )
    }
    // Glass-only policy: real pointers hold the tail; all released paths use the final target.
    // Pager-follow scales already shrink with page progress, so they must not wait for scale == 1.
    val wobbleManualInteraction: () -> Boolean = {
        resolveFloatingDockWobbleManualInteraction(
            indicatorDragging = dampedDragAnimation.isDragging,
            pagerDragging = isPagerDraggingLatest?.invoke(),
            pagerScrolling = isScrollInProgressLatest(),
            tapMotionActive = (glassTapTarget != null || selectionTapFeedbackActive),
            indicatorOwnsTarget = pagerFollowGate.ownedTargetIndex != null,
        )
    }
    val followsExternalPager: () -> Boolean = {
        externalPagerMotionEffectsLatest && indicatorPositionLatest != null && pagerTargetPositionLatest != null &&
            glassTapTarget == null && pagerFollowGate.ownedTargetIndex == null
    }
    val wobbleTarget: () -> Float = {
        glassTapTarget?.toFloat() ?: pagerFollowGate.ownedTargetIndex?.toFloat() ?:
            (if (followsExternalPager()) pagerTargetPositionLatest?.invoke() else null) ?:
            dampedDragAnimation.targetValue
    }
    val canRecoil: () -> Boolean = {
        com.android.purebilibili.core.ui.animation.canStartLiquidIndicatorRecoil(
            position = rawIndicatorPositionProvider(),
            target = wobbleTarget(),
            range = maxTabIndex.toFloat(),
            interactionActive = wobbleManualInteraction(),
            returning = followsExternalPager() || dampedDragAnimation.isReadyForRecoil,
        )
    }
    val elasticDockMotion = rememberGlassDockMotionStyle(isLiquidGlassMode) ==
        com.android.purebilibili.core.store.home.GlassMotionStyle.ELASTIC
    val indicatorWobble = rememberLiquidIndicatorWobble(
        enabled = isLiquidGlassMode && (!singleDragRecoil || gravityGate.active),
        // Position is in slots: search/label width changes must not recreate the shape spring.
        geometryKey = safeTabsCount,
        canSettle = canRecoil,
        // 松手仅记录待回弹；稍后的页面回执不能再触发一次甩尾。
        selectionKey = { wobbleTarget().roundToInt() },
        interactionActive = wobbleManualInteraction,
        // 点按身份持续到收尾结束；是否进入回弹由接近落点与缩放收回共同决定。
        selectionMotionActive = {
            (glassTapTarget != null && (singleDragRecoil || isScrollInProgressLatest())) || selectionTapFeedbackActive
        },
        elastic = elasticDockMotion,
        position = rawIndicatorPositionProvider,
    )
    val recoilStretch: () -> Float = {
        com.android.purebilibili.core.ui.animation.resolveLiquidIndicatorRecoilStretch(
            indicatorWobble.value,
            !dampedDragAnimation.isDragging &&
                isPagerDraggingLatest?.invoke() != true &&
                canRecoil(),
        )
    }
    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { dampedDragAnimation.value }
            .collect { position -> onIndicatorPositionChangedLatest.value?.invoke(position) }
    }
    SideEffect {
        interactiveHighlight?.drawPositionProvider = { drawSize ->
            val leadingInset = shellContentInsetProvider(true)
            val trailingInset = shellContentInsetProvider(false)
            val shellWidth = totalWidthPx - leadingInset - trailingInset
            val isNarrowedShell = (leadingInset > 0f || trailingInset > 0f) &&
                abs(drawSize.width - shellWidth) < 1f
            if (dampedDragAnimation.isDragging || tabWidthPx <= 0f) {
                // The pointer owns the light during a real drag; still adjust for narrowed shells.
                val visualLeftInset = if (isNarrowedShell) {
                    if (isLtr) leadingInset else trailingInset
                } else 0f
                if (visualLeftInset > 0f) {
                    val current = interactiveHighlight.currentPosition
                    Offset(current.x - visualLeftInset, current.y)
                } else {
                    null
                }
            } else {
                // Use the exact clamped capsule geometry, including compact controls
                // whose indicator is narrower than one slot. No coroutine mirror or
                // press-only gate can strand the light at the previous selection.
                val offset = resolveFloatingDockIndicatorOffsetPx(
                    position = visualIndicatorPositionProvider(),
                    tabWidthPx = tabWidthPx,
                    tabsCount = safeTabsCount,
                    indicatorWidthPx = indicatorWidthPxProvider(),
                )
                val centerX = with(density) { horizontalPaddingLatest.value.toPx() } +
                    offset + indicatorWidthPxProvider() / 2f
                val shellInset = if (isNarrowedShell) leadingInset else 0f
                val localCenterX = centerX - shellInset
                Offset(
                    x = if (isLtr) localCenterX else drawSize.width - localCenterX,
                    y = drawSize.height / 2f,
                )
            }
        }
    }
    // A single final geometry feeds the backdrop transform and its optical band.
    // Original velocity stretch stays active; the landing tail overlaps the final shrink.
    val indicatorVelocityProvider: () -> Float = {
        dampedDragAnimation.velocity *
            if (dampedDragAnimation.isDragging) 1f else indicatorWobble.velocityWeight
    }
    val indicatorScaleXProvider: () -> Float = {
        liquidWobbleScaleX(
            resolveFloatingDockIndicatorLayerScaleX(
                dampedDragAnimation.scaleX,
                indicatorVelocityProvider(),
                elastic = elasticDockMotion,
            ),
            recoilStretch(),
        )
    }
    val indicatorScaleYProvider: () -> Float = {
        liquidWobbleScaleY(
            resolveFloatingDockIndicatorLayerScaleY(
                dampedDragAnimation.scaleY,
                indicatorVelocityProvider(),
                elastic = elasticDockMotion,
            ),
            recoilStretch(),
        )
    }
    val indicatorOpticalProgressProvider: () -> Float = {
        // The press spring settles before the size springs. Keep the lens and surface
        // transition alive through the complete shrink, including spring undershoot.
        val sizeProgress = if (pressedScale > 1f) {
            maxOf(
                abs(dampedDragAnimation.scaleX - 1f),
                abs(dampedDragAnimation.scaleY - 1f),
            ) / (pressedScale - 1f)
        } else 0f
        val interactionProgress = resolveFloatingDockRefractionProgress(
            pressProgress = maxOf(dampedDragAnimation.pressProgress, sizeProgress),
            tapPressRefractionEnabled = tapPressRefractionEnabled,
            isDragging = dampedDragAnimation.isDragging,
            isPagerScrolling = shouldStartExternalPagerIndicatorPress(
                effectsEnabled = externalPagerMotionEffectsLatest,
                isPagerScrolling = isScrollInProgressLatest(),
                externalPosition = indicatorPositionLatest?.invoke(),
            ),
            selectionMotionProgress = resolveFloatingDockSelectionMotionProgress(
                position = visualIndicatorPositionProvider(),
                targetPosition = dampedDragAnimation.targetValue,
            ),
        )
        // Keep the opt-out for tap-only bloom. Recoil itself needs the same
        // material lifetime as its final (bloom × velocity × shape) geometry.
        if (indicatorWobble.isSelectionMotion) maxOf(
            interactionProgress,
            com.android.purebilibili.core.ui.animation.liquidIndicatorShapeProgress(
                if (tapPressRefractionEnabled) indicatorScaleXProvider() else liquidWobbleScaleX(1f, recoilStretch()),
                if (tapPressRefractionEnabled) indicatorScaleYProvider() else liquidWobbleScaleY(1f, recoilStretch()),
                pressedScale,
            ),
        ) else interactionProgress
    }
    val itemAlignmentOffsetProvider: (Int) -> Float = { itemIndex ->
        if (tabWidthPx <= 0f) {
            0f
        } else {
            val position = visualIndicatorPositionProvider()
            if (itemIndex != position.fastRoundToInt().fastCoerceIn(0, maxTabIndex)) {
                0f
            } else {
                val alignmentPx = resolveFloatingDockIndicatorContentAlignmentPx(
                    position = position,
                    tabWidthPx = tabWidthPx,
                    tabsCount = safeTabsCount,
                    indicatorWidthPx = indicatorWidthPxProvider(),
                )
                if (isLtr) alignmentPx else -alignmentPx
            }
        }
    }
    val hasIndicatorLayout = tabWidthPx > 0f
    val baseContentAlphaProvider: (Int) -> Float = { itemIndex ->
        // After layout the glass capsule paints its own label, directly or from the capture.
        val coverage = (1f - abs(itemIndex.toFloat() - visualIndicatorPositionProvider()))
            .coerceIn(0f, 1f)
        resolveFloatingDockBaseContentAlpha(isLiquidGlassMode && hasIndicatorLayout, coverage)
    }

    LaunchedEffect(dampedDragAnimation, maxTabIndex) {
        snapshotFlow {
            Triple(
                selectedIndexLatest.value().coerceIn(0, maxTabIndex),
                dampedDragAnimation.isDragging,
                isScrollInProgressLatest(),
            )
        }
            .collectLatest { (index, isDragging, isPagerScrolling) ->
                if (isLiquidGlassMode && glassTapTarget != null) return@collectLatest
                if (pendingDragSelectionOrigin != index) pendingDragSelectionOrigin = null
                if (
                    shouldAnimateIndicatorToSelectedIndex(
                        isDragging = isDragging,
                        isPagerScrolling = isPagerScrolling,
                        indicatorTarget = dampedDragAnimation.targetValue,
                        selectedIndex = index,
                        ownedTargetIndex = pagerFollowGate.ownedTargetIndex,
                        hasExternalPagerFollow = externalPagerMotionEffectsEnabled &&
                            indicatorPositionLatest != null,
                        pendingDragSelectionOrigin = pendingDragSelectionOrigin,
                    )
                ) {
                    // Non-tap selection and native surfaces keep their existing settle motion.
                    dampedDragAnimation.animateToValue(index.toFloat(), animatePress = !selectionTapFeedbackActive)
                }
            }
    }
    LaunchedEffect(dampedDragAnimation, maxTabIndex) {
        var pagerMotionActive = false
        snapshotFlow {
            val external = glassTapTarget?.toFloat() ?: indicatorPositionLatest?.invoke()
            val scrolling = isScrollInProgressLatest()
            Triple(external, scrolling, dampedDragAnimation.isDragging) to
                if (isLiquidGlassMode && pagerFollowGate.ownedTargetIndex != null) {
                    dampedDragAnimation.value
                } else null
        }.collect { (pagerInput, internalPosition) ->
            val (external, scrolling, dragging) = pagerInput
            if (glassTapTarget != null && !dragging) return@collect
            if (dragging) {
                pagerMotionActive = false
                return@collect
            }
            if (
                shouldSuppressExternalPagerIndicatorFollow(
                    ownedTargetIndex = pagerFollowGate.ownedTargetIndex,
                    previousExternalPosition = pagerFollowGate.previousExternalPosition,
                    externalPosition = external,
                    isPagerScrolling = scrolling,
                    internalPosition = internalPosition,
                )
            ) {
                pagerFollowGate.previousExternalPosition = external
                return@collect
            }
            pagerFollowGate.ownedTargetIndex = null
            pagerFollowGate.previousExternalPosition = external
            if (scrolling && external != null) {
                val followPagerBloom = !selectionTapFeedbackActive &&
                    (pagerMotionActive || shouldStartExternalPagerIndicatorPress(
                        effectsEnabled = externalPagerMotionEffectsLatest,
                        isPagerScrolling = scrolling,
                        externalPosition = external,
                    ))
                if (followPagerBloom) {
                    pagerMotionActive = true
                    dampedDragAnimation.followPagerPosition(external)
                } else {
                    dampedDragAnimation.snapTo(
                        external.coerceIn(0f, maxTabIndex.toFloat()),
                        trackVelocity = externalPagerMotionEffectsLatest,
                    )
                }
            } else if (pagerMotionActive) {
                pagerMotionActive = false
                external?.let {
                    dampedDragAnimation.snapTo(it.coerceIn(0f, maxTabIndex.toFloat()))
                }
                // Page displacement already completed the bloom. Never grow it again on release.
                if (!selectionTapFeedbackActive) dampedDragAnimation.release(waitForBloom = false)
            } else if (external != null) {
                dampedDragAnimation.snapTo(external.coerceIn(0f, maxTabIndex.toFloat()))
            }
        }
    }

    // Kyant button rubber band, driven by the indicator pointer (including vertical deltas).
    // Releasing the shared light position spring also returns the complete dock to its anchor.
    val dockDragTranslationY: () -> Float = remember(
        density,
        shellHeight,
        interactiveHighlight,
        inheritDeformation,
        shellDragDeformationEnabled,
    ) {
        {
            if (inheritDeformation || !shellDragDeformationEnabled) 0f else resolveDockDragTranslationPx(
                crossAxisExtentPx = with(density) { shellHeight.toPx() },
                dragPx = interactiveHighlight?.offset?.y ?: 0f,
            )
        }
    }
    SideEffect { onDockTranslationProviderChanged?.invoke(dockDragTranslationY) }

    val latestOpticalProgress = rememberUpdatedState(indicatorOpticalProgressProvider)
    val indicatorOpticalActive = if (isLiquidGlassMode) {
        remember {
            derivedStateOf { latestOpticalProgress.value() > 0.001f }
        }.value
    } else false
    // 静止态指示器无折射、无高光且无内阴影，按需录制隐藏采样层，避免常规滚动期间每帧多录一层离屏纹理。
    val tabsBackdropSource = if (isLiquidGlassMode && materialBackdrop != null) {
        rememberChromeBackdropSource(
            drawContentToScreen = false,
            recordingEnabled = com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current &&
                indicatorOpticalActive,
        )
    } else null
    val tabsBackdrop = tabsBackdropSource?.backdrop
    // 稳住 staticCompositionLocalOf 的函数引用，避免状态切换触发整棵标签子树强制重组。
    val latestSelectionTapFeedback = rememberUpdatedState(selectionTapFeedback)
    val stableSelectionTapFeedback: (Int) -> Unit = remember {
        { index -> latestSelectionTapFeedback.value(index) }
    }
    val latestGlassActionFeedback = rememberUpdatedState(glassActionFeedback)
    val stableGlassActionFeedback: (() -> Unit) -> Unit = remember {
        { action -> latestGlassActionFeedback.value(action) }
    }
    val latestVisualIndicatorPosition = rememberUpdatedState(visualIndicatorPositionProvider)
    val stableVisualIndicatorPosition: () -> Float = remember {
        { latestVisualIndicatorPosition.value() }
    }
    val latestItemAlignmentOffset = rememberUpdatedState(itemAlignmentOffsetProvider)
    val stableItemAlignmentOffset: (Int) -> Float = remember {
        { index -> latestItemAlignmentOffset.value(index) }
    }
    val latestBaseContentAlpha = rememberUpdatedState(baseContentAlphaProvider)
    val stableBaseContentAlpha: (Int) -> Float = remember {
        { index -> latestBaseContentAlpha.value(index) }
    }
    // 静止态指示器完全位于可见外壳内且无折射，复用可见外壳材质即可，避免每帧重复跑全壳模糊与折射。
    val captureShellBackdrop = !drawShell || indicatorOpticalActive
    val baseHighlight = if (isLiquidGlassMode) rememberBiliPaiGravityHighlight(
        extraDegrees = -45f,
        active = enabled && drawShell && parentGlass == null && materialBackdrop != null && gravityGate.active,
    ) else null
    val pillHighlight = if (isLiquidGlassMode) rememberBiliPaiGravityHighlight(
        extraDegrees = 90f,
        width = resolveDockPillHighlightWidthDp(
            indicatorWidthDp = fittedIndicatorWidth.value,
            indicatorHeightDp = fittedIndicatorHeight.value,
        ).dp,
        active = enabled && materialBackdrop != null && indicatorOpticalActive && gravityGate.active,
    ) else null

    val combinedBackdrop = if (materialBackdrop != null && tabsBackdrop != null) {
        rememberCombinedBackdrop(materialBackdrop, tabsBackdrop, includeFirst = { captureShellBackdrop })
    } else {
        materialBackdrop
    }

    Box(
        modifier = modifier
            .then(gravityGate.modifier)
            .trackLiquidGlassAdaptiveReadability(
                state = adaptiveReadabilityState,
                enabled = adaptiveReadabilityEnabled,
            )
            .then(
                if (allowOverflow) {
                    Modifier.graphicsLayer { clip = false }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        ProvideFloatingBottomBarContentColor(colorState = resolvedContentColorState) {
        CompositionLocalProvider(
            // In glass mode the moving capture owns the accent. The base row must
            // not leave a route-selected accent behind while the capsule is dragged.
            LocalFloatingBottomBarSelectedContentColor provides if (isLiquidGlassMode) {
                Color.Unspecified
            } else colors.activeContentColor,
            LocalFloatingBottomBarTapFeedback provides stableSelectionTapFeedback,
            LocalFloatingBottomBarActionFeedback provides stableGlassActionFeedback,
            LocalFloatingBottomBarIndicatorPosition provides stableVisualIndicatorPosition,
            LocalFloatingBottomBarItemAlignmentOffset provides stableItemAlignmentOffset,
            LocalFloatingBottomBarBaseContentAlpha provides stableBaseContentAlpha,
            LocalFloatingBottomBarContentVerticalPadding provides verticalPadding,
        ) {
            if (drawShell) {
                FloatingBottomBarShellLayer(
                    pillShape = pillShape,
                    isInDark = isInDark,
                    isLiquidGlassMode = isLiquidGlassMode,
                    isBlurMode = isBlurMode,
                    backdrop = backdrop,
                    materialBackdrop = materialBackdrop,
                    hasParentGlass = parentGlass != null,
                    inheritDeformation = inheritDeformation,
                    shellDragDeformationEnabled = shellDragDeformationEnabled,
                    liquidGlassTuning = liquidGlassTuning,
                    materialBlur = materialBlur,
                    glassQualityTier = glassQualityTier,
                    shellEffectPaddingPx = shellEffectPaddingPx,
                    shellRefractionHeightPx = shellRefractionHeightPx,
                    shellRefractionAmountPx = shellRefractionAmountPx,
                    pressBloomPx = pressBloomPx,
                    containerColor = containerColor,
                    readabilityScrimColor = readabilityScrimColor,
                    baseHighlight = baseHighlight,
                    dampedDragAnimation = dampedDragAnimation,
                    interactiveHighlight = interactiveHighlight,
                    shellContentInsetProvider = shellContentInsetProvider,
                    panelOffsetProvider = panelOffsetProvider,
                    dockDragTranslationY = dockDragTranslationY,
                    shellOverlay = shellOverlay,
                )
            }
            Row(
                Modifier
                    // 原生文字位于指示器之上，避免选中文字被填色遮住。
                    .zIndex(if (isLiquidGlassMode) 0f else 1f)
                    // Observe visible-row touches without giving the optical copy a hit target.
                    .then(if (isLiquidGlassMode) interactiveHighlight?.gestureModifier ?: Modifier else Modifier)
                    .onGloballyPositioned { coords ->
                        totalWidthPx = coords.size.width.toFloat()
                        dragHitTest.dockWindowLeftPx = coords.positionInWindow().x
                        tabWidthPx = resolveFloatingDockSlotWidthPx(
                            containerWidthPx = totalWidthPx,
                            horizontalPaddingPx = with(density) { horizontalPadding.toPx() },
                            itemCount = safeTabsCount,
                        )
                    }
                    .graphicsLayer {
                        translationX = panelOffsetProvider()
                        translationY = dockDragTranslationY()
                        if (allowOverflow) {
                            clip = false
                        }
                    }
                    .clipFloatingDockScrollableLabelRow(
                        dragScrollState = dragScrollState,
                        viewportWidthPx = { dragScrollViewportWidthLatest.value() },
                        leadingInsetPx = { dragScrollShellLeadingInsetLatest.value() },
                        trailingInsetPx = { dragScrollShellTrailingInsetLatest.value() },
                        shellHeightPx = with(density) { shellHeight.toPx() },
                        borderInsetPx = with(density) { horizontalPadding.toPx() },
                        isLiquidGlassMode = isLiquidGlassMode,
                        isLtr = isLtr,
                    )
                    .height(shellHeight)
                    .padding(horizontal = horizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
                content = { content(this) }
            )
        }

        if (isLiquidGlassMode && materialBackdrop != null && indicatorOpticalActive) {
            FloatingBottomBarGlassCaptureLayer(
                colors = colors,
                visualIndicatorPositionProvider = stableVisualIndicatorPosition,
                itemAlignmentOffsetProvider = stableItemAlignmentOffset,
                panelOffsetProvider = panelOffsetProvider,
                dockDragTranslationY = dockDragTranslationY,
                capturedContentHeight = capturedContentHeight,
                tabsBackdropSource = tabsBackdropSource,
                captureShellBackdrop = captureShellBackdrop,
                shellContentInsetProvider = shellContentInsetProvider,
                materialBackdrop = materialBackdrop,
                indicatorShape = indicatorShape,
                hasParentGlass = parentGlass != null,
                shellRefractionHeightPx = shellRefractionHeightPx,
                shellRefractionAmountPx = shellRefractionAmountPx,
                liquidGlassTuning = liquidGlassTuning,
                materialBlur = materialBlur,
                glassQualityTier = glassQualityTier,
                containerColor = containerColor,
                readabilityScrimColor = readabilityScrimColor,
                shellOverlay = shellOverlay,
                interactiveHighlight = interactiveHighlight,
                dragScrollState = dragScrollState,
                dragScrollViewportWidthProvider = { dragScrollViewportWidthLatest.value() },
                dragScrollLeadingInsetProvider = { dragScrollShellLeadingInsetLatest.value() },
                dragScrollTrailingInsetProvider = { dragScrollShellTrailingInsetLatest.value() },
                shellHeight = shellHeight,
                horizontalPadding = horizontalPadding,
                isLiquidGlassMode = isLiquidGlassMode,
                isLtr = isLtr,
                density = density,
                pressProgressProvider = { dampedDragAnimation.pressProgress },
                baseHighlight = baseHighlight,
                content = content,
            )
        }

        if (hasIndicatorLayout) {
            FloatingBottomBarIndicatorAndHitLayer(
                density = density,
                tabWidthPx = tabWidthPx,
                totalWidthPx = totalWidthPx,
                safeTabsCount = safeTabsCount,
                maxTabIndex = maxTabIndex,
                horizontalPadding = horizontalPadding,
                shellHeight = shellHeight,
                fittedIndicatorHeight = fittedIndicatorHeight,
                capturedContentHeight = capturedContentHeight,
                indicatorShape = indicatorShape,
                indicatorWidthModifier = indicatorWidthModifier,
                isLiquidGlassMode = isLiquidGlassMode,
                isInDark = isInDark,
                isLtr = isLtr,
                allowOverflow = allowOverflow,
                segmentedGeometry = segmentedGeometry,
                drawShell = drawShell,
                inheritDeformation = inheritDeformation,
                shellDragDeformationEnabled = shellDragDeformationEnabled,
                enabled = enabled,
                dragSelectionEnabled = dragSelectionEnabled,
                longPressDragSelectionEnabled = longPressDragSelectionEnabled,
                indicatorWobbleEnabled = indicatorWobble.enabled,
                pressBloomPx = pressBloomPx,
                panelOffsetProvider = panelOffsetProvider,
                colors = colors,
                liquidGlassTuning = liquidGlassTuning,
                indicatorIdleSurfaceColorOverride = indicatorIdleSurfaceColorOverride,
                indicatorOpticalActive = indicatorOpticalActive,
                combinedBackdrop = combinedBackdrop,
                tabsBackdropReady = tabsBackdropSource?.isReady == true,
                dampedDragAnimation = dampedDragAnimation,
                interactiveHighlight = interactiveHighlight,
                pillHighlight = pillHighlight,
                visualIndicatorPositionProvider = stableVisualIndicatorPosition,
                rawIndicatorPositionProvider = rawIndicatorPositionProvider,
                indicatorWidthPxProvider = indicatorWidthPxProvider,
                indicatorOpticalProgressProvider = indicatorOpticalProgressProvider,
                indicatorScaleXProvider = indicatorScaleXProvider,
                indicatorScaleYProvider = indicatorScaleYProvider,
                itemAlignmentOffsetProvider = stableItemAlignmentOffset,
                dockDragTranslationY = dockDragTranslationY,
                recoilStretch = recoilStretch,
                glassActionFeedback = stableGlassActionFeedback,
                onReselected = onReselected,
                dragScrollState = dragScrollState,
                dragScrollViewportWidthProvider = { dragScrollViewportWidthLatest.value() },
                dragScrollLeadingInsetProvider = { dragScrollShellLeadingInsetLatest.value() },
                dragScrollTrailingInsetProvider = { dragScrollShellTrailingInsetLatest.value() },
                dragScrollHorizontalBloomPx = dragScrollHorizontalBloomPx,
                content = content,
            )
        }
        }
    }
}

@Composable
private fun BoxScope.FloatingBottomBarShellLayer(
    pillShape: androidx.compose.ui.graphics.Shape,
    isInDark: Boolean,
    isLiquidGlassMode: Boolean,
    isBlurMode: Boolean,
    backdrop: Backdrop?,
    materialBackdrop: Backdrop?,
    hasParentGlass: Boolean,
    inheritDeformation: Boolean,
    shellDragDeformationEnabled: Boolean,
    liquidGlassTuning: LiquidGlassTuning,
    materialBlur: top.yukonga.miuix.kmp.blur.BackdropEffectScope.(Float) -> Unit,
    glassQualityTier: androidx.compose.runtime.State<com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier>?,
    shellEffectPaddingPx: Float,
    shellRefractionHeightPx: Float,
    shellRefractionAmountPx: Float,
    pressBloomPx: Float,
    containerColor: Color,
    readabilityScrimColor: Color,
    baseHighlight: androidx.compose.runtime.State<top.yukonga.miuix.kmp.material.EdgeStroke>?,
    dampedDragAnimation: DampedDragAnimation,
    interactiveHighlight: InteractiveHighlight?,
    shellContentInsetProvider: (Boolean) -> Float,
    panelOffsetProvider: () -> Float,
    dockDragTranslationY: () -> Float,
    shellOverlay: (@Composable BoxScope.() -> Unit)?,
) {
    val shapeBlock = remember(pillShape) { { pillShape } }
    val homeFeedScrolling = com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress.current
    val shellEffects = remember(
        liquidGlassTuning,
        materialBlur,
        glassQualityTier,
        homeFeedScrolling,
        hasParentGlass,
        shellEffectPaddingPx,
        shellRefractionHeightPx,
        shellRefractionAmountPx,
    ) {
        val block: top.yukonga.miuix.kmp.blur.BackdropEffectScope.() -> Unit = {
            padding = maxOf(
                padding,
                shellEffectPaddingPx,
            )
            if (!hasParentGlass) {
                val qualityTier = glassQualityTier?.value
                val isScrolling = homeFeedScrolling.value
                val blurRadiusPx = liquidGlassTuning.backdropBlurRadius.dp.toPx()
                vibrancy(liquidGlassTuning.saturation)
                materialBlur(blurRadiusPx)
                val targetDownscale = resolveLiquidGlassScrollDownscaleFactor(
                    blurRadiusPx = blurRadiusPx,
                    isScrolling = isScrolling,
                    qualityTier = qualityTier,
                )
                if (targetDownscale > downscaleFactor) {
                    downscaleFactor = targetDownscale
                }
                lens(
                    refractionHeight = shellRefractionHeightPx,
                    refractionAmount = shellRefractionAmountPx,
                    chromaticAberration =
                        liquidGlassTuning.shellChromaticAberrationAmount,
                    qualityTier = qualityTier,
                    preferFastDispersion = isScrolling,
                )
            }
        }
        block
    }
    val shellModifier = Modifier
        .dropShadow(
            shape = pillShape,
            shadow = Shadow(
                radius = 10.dp,
                color = Color.Black,
                alpha = if (isInDark) 0.2f else 0.1f,
            ),
        )
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {}
        )
        .then(
            when {
                isLiquidGlassMode && materialBackdrop != null -> {
                    Modifier.drawBackdrop(
                        backdrop = materialBackdrop,
                        shape = shapeBlock,
                        effects = shellEffects,
                        layerBlock = {
                            if (!inheritDeformation) {
                                val width = size.width.coerceAtLeast(1f)
                                val s = lerp(
                                    1f,
                                    1f + pressBloomPx / width,
                                    dampedDragAnimation.pressProgress
                                )
                                scaleX = s
                                val dragY = if (shellDragDeformationEnabled) {
                                    kotlin.math.abs(interactiveHighlight?.offset?.y ?: 0f)
                                } else 0f
                                val extraStretch = (4.dp.toPx() / size.height.coerceAtLeast(1f)) *
                                    (dragY / width) * (size.height / width).coerceAtMost(1f) *
                                    DOCK_SHELL_ELASTIC_GAIN
                                scaleY = s + extraStretch.coerceAtMost(DOCK_SHELL_MAX_EXTRA_STRETCH)
                            }
                        },
                        onDrawSurface = {
                            drawRect(containerColor)
                            if (liquidGlassTuning.contentReadabilityScrimAlpha > 0f) {
                                drawRect(
                                    readabilityScrimColor.copy(
                                        alpha = liquidGlassTuning.contentReadabilityScrimAlpha
                                    )
                                )
                            }
                        },
                    ).drawGlassFrontRim {
                        if (!hasParentGlass) baseHighlight?.value?.let {
                            drawGlassEdgeStroke(pillShape, it, 0.75f)
                        }
                    }
                }
                isBlurMode && backdrop != null -> {
                    Modifier.drawBackdrop(
                        backdrop = backdrop,
                        shape = { pillShape },
                        effects = {
                            blur(25.dp.toPx(), 25.dp.toPx())
                        },
                        onDrawSurface = {
                            drawRect(containerColor.copy(alpha = 0.65f))
                        },
                    )
                }
                else -> {
                    val fallbackSurface = if (isLiquidGlassMode && liquidGlassTuning.contentReadabilityScrimAlpha > 0f) {
                        readabilityScrimColor
                            .copy(alpha = liquidGlassTuning.contentReadabilityScrimAlpha)
                            .compositeOver(containerColor)
                    } else {
                        containerColor
                    }
                    Modifier
                        .graphicsLayer {
                            val bloom = if (interactiveHighlight != null) dampedDragAnimation.pressProgress else 0f
                            val scale = 1f + pressBloomPx / size.width.coerceAtLeast(1f) * bloom
                            scaleX = scale
                            scaleY = scale
                        }
                        .background(fallbackSurface, pillShape)
                        .then(
                            if (isLiquidGlassMode && !hasParentGlass) {
                                Modifier.clip(pillShape).drawWithContent {
                                    drawContent()
                                    baseHighlight?.value?.let { stroke ->
                                        drawGlassEdgeStroke(pillShape, stroke, 0.75f)
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                }
            }
        )
        .then(
            if (interactiveHighlight != null) {
                interactiveHighlight.modifier
            } else {
                Modifier
            }
        )
    // 背景与文字分层；玻璃材质只裁剪背景，前景徽标可越过外壳上沿。
    Box(
        Modifier
            .matchParentSize()
            .layout { measurable, constraints ->
                val leading = shellContentInsetProvider(true).roundToInt()
                val trailing = shellContentInsetProvider(false).roundToInt()
                val shellWidth = (constraints.maxWidth - leading - trailing).coerceAtLeast(0)
                val placeable = measurable.measure(constraints.copy(
                    minWidth = shellWidth, maxWidth = shellWidth,
                ))
                layout(constraints.maxWidth, placeable.height) {
                    placeable.placeRelative(leading, 0)
                }
            }
            .graphicsLayer {
                translationX = panelOffsetProvider()
                translationY = dockDragTranslationY()
            }
            .then(shellModifier),
    ) {
        if (shellOverlay != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(pillShape),
                content = shellOverlay,
            )
        }
    }
}

@Composable
private fun BoxScope.FloatingBottomBarGlassCaptureLayer(
    colors: FloatingBottomBarColors,
    visualIndicatorPositionProvider: () -> Float,
    itemAlignmentOffsetProvider: (Int) -> Float,
    panelOffsetProvider: () -> Float,
    dockDragTranslationY: () -> Float,
    capturedContentHeight: Dp,
    tabsBackdropSource: com.android.purebilibili.core.ui.blur.ChromeBackdropSource?,
    captureShellBackdrop: Boolean,
    shellContentInsetProvider: (Boolean) -> Float,
    materialBackdrop: Backdrop,
    indicatorShape: androidx.compose.ui.graphics.Shape,
    hasParentGlass: Boolean,
    shellRefractionHeightPx: Float,
    shellRefractionAmountPx: Float,
    liquidGlassTuning: LiquidGlassTuning,
    materialBlur: top.yukonga.miuix.kmp.blur.BackdropEffectScope.(Float) -> Unit,
    glassQualityTier: androidx.compose.runtime.State<com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier>?,
    containerColor: Color,
    readabilityScrimColor: Color,
    shellOverlay: (@Composable BoxScope.() -> Unit)?,
    interactiveHighlight: InteractiveHighlight?,
    dragScrollState: ScrollState?,
    dragScrollViewportWidthProvider: () -> Float,
    dragScrollLeadingInsetProvider: () -> Float,
    dragScrollTrailingInsetProvider: () -> Float,
    shellHeight: Dp,
    horizontalPadding: Dp,
    isLiquidGlassMode: Boolean,
    isLtr: Boolean,
    density: Density,
    pressProgressProvider: () -> Float,
    baseHighlight: androidx.compose.runtime.State<top.yukonga.miuix.kmp.material.EdgeStroke>?,
    content: @Composable RowScope.() -> Unit,
) {
    val latestPressProgress = rememberUpdatedState(pressProgressProvider)
    val maxTabPressScale = resolveCompactDockTabPressScale(shellHeight.value)
    val tabPressScaleProvider = remember(maxTabPressScale) {
        { lerp(1f, maxTabPressScale, latestPressProgress.value().coerceIn(0f, 1f)) }
    }
    CompositionLocalProvider(
        LocalFloatingBottomBarTabScale provides tabPressScaleProvider,
        LocalFloatingBottomBarContentColor provides colors.activeContentColor,
        LocalFloatingBottomBarSelectedContentColor provides colors.activeContentColor,
        LocalFloatingBottomBarActiveContent provides true,
        LocalFloatingBottomBarIndicatorPosition provides visualIndicatorPositionProvider,
        LocalFloatingBottomBarItemAlignmentOffset provides itemAlignmentOffsetProvider,
        LocalFloatingBottomBarIndicatorStretchX provides IdentityFloatProvider,
    ) {
        // 背景材质的轮廓只裁剪背景，不裁剪越过图标上沿的提醒徽标。
        // 扩大隐藏纹理的上下采样范围，但保持槽位高度、文字基线和命中区域不变。
        val captureOverflow = 16.dp
        val homeFeedScrolling = com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress.current
        Box(
            Modifier
                .clearAndSetSemantics {}
                .graphicsLayer {
                    translationX = panelOffsetProvider()
                    translationY = dockDragTranslationY()
                    clip = false
                }
                .floatingDockCaptureOverflow(capturedContentHeight, captureOverflow)
                .then(tabsBackdropSource?.modifier ?: Modifier)
                .padding(vertical = captureOverflow)
                .height(capturedContentHeight)
                .align(Alignment.CenterStart),
        ) {
            if (captureShellBackdrop) {
                Box(
                    Modifier.matchParentSize()
                        .layout { measurable, constraints ->
                            val leading = shellContentInsetProvider(true).roundToInt()
                            val trailing = shellContentInsetProvider(false).roundToInt()
                            val shellWidth = (constraints.maxWidth - leading - trailing).coerceAtLeast(0)
                            val placeable = measurable.measure(constraints.copy(
                                minWidth = shellWidth, maxWidth = shellWidth,
                            ))
                            layout(constraints.maxWidth, placeable.height) {
                                placeable.placeRelative(leading, 0)
                            }
                        }
                        .drawBackdrop(
                            backdrop = materialBackdrop,
                            shape = { indicatorShape },
                            effects = {
                                // 捕获层与可见子外壳使用相同材质，不能在隐藏捕获中再做一次折射。
                                if (!hasParentGlass) {
                                    // 先声明折射所需边距，避免模糊构建后再扩边导致整条效果重新求值。
                                    if (top.yukonga.miuix.kmp.material.isRuntimeShaderSupported() &&
                                        shellRefractionHeightPx > 0f && shellRefractionAmountPx > 0f
                                    ) {
                                        padding = maxOf(padding, shellRefractionAmountPx)
                                    }
                                    val qualityTier = glassQualityTier?.value
                                    val isScrolling = homeFeedScrolling.value
                                    val blurRadiusPx = liquidGlassTuning.backdropBlurRadius.dp.toPx()
                                    vibrancy(liquidGlassTuning.saturation)
                                    materialBlur(blurRadiusPx)
                                    val targetDownscale = resolveLiquidGlassScrollDownscaleFactor(
                                        blurRadiusPx = blurRadiusPx,
                                        isScrolling = isScrolling,
                                        qualityTier = qualityTier,
                                    )
                                    if (targetDownscale > downscaleFactor) {
                                        downscaleFactor = targetDownscale
                                    }
                                    val pressProgress = latestPressProgress.value().coerceIn(0f, 1f)
                                    lens(
                                        refractionHeight = shellRefractionHeightPx * pressProgress,
                                        refractionAmount = shellRefractionAmountPx * pressProgress,
                                        chromaticAberration =
                                            liquidGlassTuning.shellChromaticAberrationAmount,
                                        qualityTier = qualityTier,
                                        preferFastDispersion = isScrolling,
                                    )
                                }
                            },
                            onDrawSurface = {
                                drawRect(containerColor)
                                if (liquidGlassTuning.contentReadabilityScrimAlpha > 0f) {
                                    drawRect(
                                        readabilityScrimColor.copy(
                                            alpha = liquidGlassTuning.contentReadabilityScrimAlpha
                                        )
                                    )
                                }
                            },
                        )
                        .drawGlassFrontRim {
                            if (!hasParentGlass) {
                                val alpha = latestPressProgress.value().coerceIn(0f, 1f)
                                if (alpha > 0.001f) {
                                    baseHighlight?.value?.let {
                                        drawGlassEdgeStroke(indicatorShape, it, alpha)
                                    }
                                }
                            }
                        },
                ) {
                    if (shellOverlay != null) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(indicatorShape),
                            content = shellOverlay,
                        )
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxSize()
                    // 捕获层的触摸高光只照亮背景，不覆盖选中图标和文字。
                    .then(interactiveHighlight?.backgroundModifier ?: Modifier)
                    // 玻璃背景或高光刷新时复用文字指令，内容自身失效仍实时更新。
                    // 保留徽标溢出，不把文字行强制栅格化为离屏纹理。
                    .graphicsLayer { clip = false }
                    .clipFloatingDockScrollableLabelRow(
                        dragScrollState = dragScrollState,
                        viewportWidthPx = dragScrollViewportWidthProvider,
                        leadingInsetPx = dragScrollLeadingInsetProvider,
                        trailingInsetPx = dragScrollTrailingInsetProvider,
                        shellHeightPx = with(density) { shellHeight.toPx() },
                        borderInsetPx = with(density) { horizontalPadding.toPx() },
                        isLiquidGlassMode = isLiquidGlassMode,
                        isLtr = isLtr,
                    )
                    .padding(horizontal = horizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                content(this)
            }
        }
    }
}

@Composable
private fun BoxScope.FloatingBottomBarIndicatorAndHitLayer(
    density: Density,
    tabWidthPx: Float,
    totalWidthPx: Float,
    safeTabsCount: Int,
    maxTabIndex: Int,
    horizontalPadding: Dp,
    shellHeight: Dp,
    fittedIndicatorHeight: Dp,
    capturedContentHeight: Dp,
    indicatorShape: androidx.compose.ui.graphics.Shape,
    indicatorWidthModifier: Modifier,
    isLiquidGlassMode: Boolean,
    isInDark: Boolean,
    isLtr: Boolean,
    allowOverflow: Boolean,
    segmentedGeometry: Boolean,
    drawShell: Boolean,
    inheritDeformation: Boolean,
    shellDragDeformationEnabled: Boolean,
    enabled: Boolean,
    dragSelectionEnabled: Boolean,
    longPressDragSelectionEnabled: Boolean,
    indicatorWobbleEnabled: Boolean,
    pressBloomPx: Float,
    panelOffsetProvider: () -> Float,
    colors: FloatingBottomBarColors,
    liquidGlassTuning: LiquidGlassTuning,
    indicatorIdleSurfaceColorOverride: Color?,
    indicatorOpticalActive: Boolean,
    combinedBackdrop: Backdrop?,
    tabsBackdropReady: Boolean,
    dampedDragAnimation: DampedDragAnimation,
    interactiveHighlight: InteractiveHighlight?,
    pillHighlight: androidx.compose.runtime.State<top.yukonga.miuix.kmp.material.EdgeStroke>?,
    visualIndicatorPositionProvider: () -> Float,
    rawIndicatorPositionProvider: () -> Float,
    indicatorWidthPxProvider: () -> Float,
    indicatorOpticalProgressProvider: () -> Float,
    indicatorScaleXProvider: () -> Float,
    indicatorScaleYProvider: () -> Float,
    itemAlignmentOffsetProvider: (Int) -> Float,
    dockDragTranslationY: () -> Float,
    recoilStretch: () -> Float,
    glassActionFeedback: (() -> Unit) -> Unit,
    onReselected: () -> Unit,
    dragScrollState: ScrollState?,
    dragScrollViewportWidthProvider: () -> Float,
    dragScrollLeadingInsetProvider: () -> Float,
    dragScrollTrailingInsetProvider: () -> Float,
    dragScrollHorizontalBloomPx: Float,
    content: @Composable RowScope.() -> Unit,
) {
    val tabWidthDp = with(density) { tabWidthPx.toDp() }
    val tabsContentStartPx = with(density) { horizontalPadding.toPx() }
    val indicatorHeightPx = with(density) { fittedIndicatorHeight.toPx() }
    val scrollViewportActive = dragScrollState != null && isLiquidGlassMode

    val rawIndicatorTranslationX: () -> Float = {
        val baseWidthPx = indicatorWidthPxProvider()
        val indicatorOffsetPx = resolveFloatingDockIndicatorOffsetPx(
            position = visualIndicatorPositionProvider(),
            tabWidthPx = tabWidthPx,
            tabsCount = safeTabsCount,
            indicatorWidthPx = baseWidthPx,
        )
        val currentPanelOffset = panelOffsetProvider()
        val baseTranslation = if (isLtr) {
            indicatorOffsetPx + currentPanelOffset
        } else {
            -indicatorOffsetPx + currentPanelOffset
        }
        if (isLiquidGlassMode) {
            baseTranslation + com.android.purebilibili.core.ui.animation.liquidWobbleEdgeTranslationPx(
                recoilStretch(), rawIndicatorPositionProvider(), maxTabIndex,
                baseWidthPx, tabsContentStartPx,
                baseScale = dampedDragAnimation.scaleX,
            ) * if (isLtr) 1f else -1f
        } else {
            baseTranslation
        }
    }

    val scrollViewportGeometryProvider: () -> FloatingDockScrollIndicatorViewportGeometry = {
        resolveFloatingBottomBarIndicatorViewportState(
            dragScrollState = dragScrollState,
            isLiquidGlassMode = isLiquidGlassMode,
            contentWidthPx = totalWidthPx,
            viewportWidthPx = dragScrollViewportWidthProvider(),
            leadingInsetPx = dragScrollLeadingInsetProvider(),
            trailingInsetPx = dragScrollTrailingInsetProvider(),
            borderInsetPx = tabsContentStartPx,
            horizontalBloomPx = dragScrollHorizontalBloomPx,
            rawTranslationXPx = rawIndicatorTranslationX(),
            indicatorBaseWidthPx = indicatorWidthPxProvider(),
            indicatorHeightPx = indicatorHeightPx,
            requestedScaleX = indicatorScaleXProvider(),
            requestedScaleY = indicatorScaleYProvider(),
            isLtr = isLtr,
        )
    }
    // 同一帧内的布局、graphicsLayer 与光学绘制复用同一份快照缓存，避免单帧重复求值 5 次几何状态。
    val latestScrollViewportGeometry = rememberUpdatedState(scrollViewportGeometryProvider)
    val cachedScrollViewportGeometry = remember {
        derivedStateOf { latestScrollViewportGeometry.value() }
    }

    val effectiveIndicatorWidthModifier = if (scrollViewportActive) {
        val measuredScrollWidth = remember {
            derivedStateOf(structuralEqualityPolicy()) {
                cachedScrollViewportGeometry.value.widthPx.roundToInt()
            }
        }
        Modifier.liquidIndicatorWidth { measuredScrollWidth.value }
    } else {
        indicatorWidthModifier
    }

    // Keep the capsule and its direct label together until the optical copy is active and has pixels.
    if (isLiquidGlassMode && indicatorOpticalActive && combinedBackdrop != null && tabsBackdropReady) {
        Box(
            Modifier
                .padding(horizontal = horizontalPadding)
                .graphicsLayer {
                    val rawTranslation = rawIndicatorTranslationX()
                    val viewportGeometry = if (scrollViewportActive) cachedScrollViewportGeometry.value else null
                    translationX = rawTranslation + (viewportGeometry?.translationShiftPx ?: 0f)
                    translationY = dockDragTranslationY()
                    if (viewportGeometry != null) {
                        alpha = viewportGeometry.alpha
                    }
                    if (allowOverflow) {
                        clip = false
                    }
                }
                .clearAndSetSemantics {}
                .floatingDockIndicatorOptics(
                    backdrop = combinedBackdrop,
                    shape = indicatorShape,
                    thickness = fittedIndicatorHeight,
                    shellExtent = shellHeight,
                    // 玻璃指示器沿完整透镜边缘分色，不限制在壳体外溢缝隙。
                    gapOnlyDispersion = false,
                    tuning = liquidGlassTuning,
                    darkTheme = isInDark,
                    progressProvider = {
                        val base = indicatorOpticalProgressProvider()
                        if (scrollViewportActive) base * cachedScrollViewportGeometry.value.opticalFactor else base
                    },
                    scaleXProvider = {
                        if (scrollViewportActive) cachedScrollViewportGeometry.value.scaleX else indicatorScaleXProvider()
                    },
                    scaleYProvider = {
                        if (scrollViewportActive) cachedScrollViewportGeometry.value.scaleY else indicatorScaleYProvider()
                    },
                    shellScaleProvider = {
                        val shellWidth = totalWidthPx.coerceAtLeast(1f)
                        val shellHeightPx = with(density) { shellHeight.toPx().coerceAtLeast(1f) }
                        val shellBloom = 1f + pressBloomPx / shellWidth * dampedDragAnimation.pressProgress
                        val dragY = if (shellDragDeformationEnabled) {
                            abs(interactiveHighlight?.offset?.y ?: 0f)
                        } else 0f
                        val shellStretch = (with(density) { 4.dp.toPx() } / shellHeightPx) *
                            (dragY / shellWidth) * (shellHeightPx / shellWidth).coerceAtMost(1f) * DOCK_SHELL_ELASTIC_GAIN
                        if (drawShell && !inheritDeformation) {
                            shellBloom + shellStretch.coerceAtMost(DOCK_SHELL_MAX_EXTRA_STRETCH)
                        } else 1f
                    },
                    highlightProvider = {
                        if (isLiquidGlassMode) pillHighlight?.value else null
                    },
                    highlightAlphaProvider = {
                        val base = indicatorOpticalProgressProvider()
                        if (scrollViewportActive) base * cachedScrollViewportGeometry.value.opticalFactor else base
                    },
                    idleColor = indicatorIdleSurfaceColorOverride,
                )
                .height(fittedIndicatorHeight)
                .then(effectiveIndicatorWidthModifier)
        )
    } else {
        Box(
            modifier = Modifier
                .padding(horizontal = horizontalPadding)
                .graphicsLayer {
                    val rawTranslation = rawIndicatorTranslationX()
                    val viewportGeometry = if (scrollViewportActive) cachedScrollViewportGeometry.value else null
                    translationX = rawTranslation + (viewportGeometry?.translationShiftPx ?: 0f)
                    translationY = dockDragTranslationY()
                    if (viewportGeometry != null) {
                        alpha = viewportGeometry.alpha
                    }
                    if (allowOverflow) {
                        clip = false
                    }
                }
                .then(
                    if (indicatorWobbleEnabled || scrollViewportActive) Modifier.graphicsLayer {
                        val wobbleX = if (indicatorWobbleEnabled) liquidWobbleScaleX(1f, recoilStretch()) else 1f
                        val wobbleY = if (indicatorWobbleEnabled) liquidWobbleScaleY(1f, recoilStretch()) else 1f
                        if (scrollViewportActive) {
                            val geometry = cachedScrollViewportGeometry.value
                            scaleX = geometry.scaleX * wobbleX
                            scaleY = geometry.scaleY * wobbleY
                        } else {
                            scaleX = wobbleX
                            scaleY = wobbleY
                        }
                    } else Modifier
                )
                .clip(indicatorShape)
                // 外层已按 indicatorShape 裁剪，内部直接矩形填充，避免 Android 17 Skia 对半透明
                // Outline.Generic(Path) 胶囊填充时在 y=h/2 中线产生双倍 alpha 横线。
                .background(
                    indicatorIdleSurfaceColorOverride ?: if (isLiquidGlassMode) {
                        if (isInDark) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.1f)
                    } else colors.indicatorColor.copy(alpha = 0.14f),
                )
                .height(fittedIndicatorHeight)
                .then(effectiveIndicatorWidthModifier),
            contentAlignment = Alignment.CenterStart
        ) {
            // 原生前景不再依赖经过裁切与平移的副本；仅保留玻璃回退副本。
            if (isLiquidGlassMode) {
                CompositionLocalProvider(
                    LocalFloatingBottomBarContentColor provides colors.activeContentColor,
                    LocalFloatingBottomBarActiveContent provides true,
                    LocalFloatingBottomBarIndicatorPosition provides visualIndicatorPositionProvider,
                    LocalFloatingBottomBarItemAlignmentOffset provides itemAlignmentOffsetProvider,
                ) {
                    Row(
                        Modifier
                            .clearAndSetSemantics {}
                            .wrapContentWidth(align = Alignment.Start, unbounded = true)
                            .requiredWidth(
                                with(density) {
                                    (totalWidthPx - (horizontalPadding * 2).toPx()).coerceAtLeast(0f).toDp()
                                }
                            )
                            .requiredHeight(capturedContentHeight)
                            .graphicsLayer {
                                val contentTranslationPx =
                                    resolveFloatingDockClippedContentTranslationPx(
                                        position = visualIndicatorPositionProvider(),
                                        tabWidthPx = tabWidthPx,
                                        tabsCount = safeTabsCount,
                                        indicatorWidthPx = indicatorWidthPxProvider(),
                                    )
                                val shiftCompensation = if (scrollViewportActive) {
                                    cachedScrollViewportGeometry.value.translationShiftPx
                                } else 0f
                                translationX = (if (isLtr) {
                                    contentTranslationPx
                                } else {
                                    -contentTranslationPx
                                }) - shiftCompensation
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        content = { content(this) }
                    )
                }
            }
        }
    }

    // The selected capsule can be wider than its tab when the adjacent search button
    // compresses the dock. Keep pointer input in the logical tab slot so the visual
    // overflow cannot steal taps from neighbouring destinations.
    Box(
        modifier = Modifier
            .zIndex(if (isLiquidGlassMode) 0f else 2f)
            .graphicsLayer {
                val slotOffsetPx = visualIndicatorPositionProvider() * tabWidthPx
                val currentPanelOffset = panelOffsetProvider()
                translationX = if (isLtr) {
                    tabsContentStartPx + slotOffsetPx + currentPanelOffset
                } else {
                    -tabsContentStartPx - slotOffsetPx + currentPanelOffset
                }
                translationY = dockDragTranslationY()
                if (allowOverflow) {
                    clip = false
                }
            }
            .then(
                when {
                    // Legacy long-press callers also use immediate indicator dragging.
                    // The hit target is only the selected slot, leaving the rest of a
                    // scrollable rail available for ordinary horizontal scrolling.
                    (dragSelectionEnabled || longPressDragSelectionEnabled) && safeTabsCount > 1 ->
                        dampedDragAnimation.modifier
                    else -> Modifier
                }
            )
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                enabled = enabled,
                onClick = { glassActionFeedback(onReselected) },
            )
            .clearAndSetSemantics {}
            .height(if (segmentedGeometry) shellHeight else fittedIndicatorHeight)
            .width(tabWidthDp),
    )
}

/** Read animated width during measurement so the tab row itself stays stable. */
private fun Modifier.liquidIndicatorWidth(widthPx: () -> Int): Modifier = layout { measurable, constraints ->
    val width = widthPx().coerceIn(constraints.minWidth, constraints.maxWidth)
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
}

private fun resolveFloatingBottomBarIndicatorViewportState(
    dragScrollState: ScrollState?,
    isLiquidGlassMode: Boolean,
    contentWidthPx: Float,
    viewportWidthPx: Float,
    leadingInsetPx: Float,
    trailingInsetPx: Float,
    borderInsetPx: Float,
    horizontalBloomPx: Float,
    rawTranslationXPx: Float,
    indicatorBaseWidthPx: Float,
    indicatorHeightPx: Float,
    requestedScaleX: Float,
    requestedScaleY: Float,
    isLtr: Boolean,
): FloatingDockScrollIndicatorViewportGeometry {
    if (dragScrollState == null || !isLiquidGlassMode) {
        return FloatingDockScrollIndicatorViewportGeometry(
            widthPx = indicatorBaseWidthPx.coerceAtLeast(0f),
            translationShiftPx = 0f,
            scaleX = requestedScaleX.coerceAtLeast(0.01f),
            scaleY = requestedScaleY.coerceAtLeast(0.01f),
            opticalFactor = 1f,
            alpha = 1f,
        )
    }
    val scrollValue = dragScrollState.value.toFloat()
    val maxScrollValue = dragScrollState.maxValue.toFloat()
    val leadingBloomAllowance = resolveFloatingDockScrollEndBloomOverflowPx(
        distanceFromContentEdgePx = scrollValue,
        maxBloomOverflowPx = horizontalBloomPx,
    )
    val trailingBloomAllowance = resolveFloatingDockScrollEndBloomOverflowPx(
        distanceFromContentEdgePx = (maxScrollValue - scrollValue).coerceAtLeast(0f),
        maxBloomOverflowPx = horizontalBloomPx,
    )
    val indicatorStartPx = if (isLtr) {
        borderInsetPx + rawTranslationXPx
    } else {
        contentWidthPx - borderInsetPx + rawTranslationXPx - indicatorBaseWidthPx
    }
    return resolveFloatingDockScrollIndicatorViewportGeometry(
        contentWidthPx = contentWidthPx,
        viewportWidthPx = viewportWidthPx,
        scrollOffsetPx = scrollValue,
        leadingInsetPx = leadingInsetPx,
        trailingInsetPx = trailingInsetPx,
        borderInsetPx = borderInsetPx,
        leadingBloomAllowancePx = leadingBloomAllowance,
        trailingBloomAllowancePx = trailingBloomAllowance,
        indicatorStartPx = indicatorStartPx,
        indicatorBaseWidthPx = indicatorBaseWidthPx,
        indicatorHeightPx = indicatorHeightPx,
        requestedScaleX = requestedScaleX,
        requestedScaleY = requestedScaleY,
        isLtr = isLtr,
    )
}

private fun Modifier.clipFloatingDockScrollableLabelRow(
    dragScrollState: ScrollState?,
    viewportWidthPx: () -> Float,
    leadingInsetPx: () -> Float,
    trailingInsetPx: () -> Float,
    shellHeightPx: Float,
    borderInsetPx: Float,
    isLiquidGlassMode: Boolean,
    isLtr: Boolean,
): Modifier {
    val scroll = dragScrollState ?: return this
    if (!isLiquidGlassMode) {
        return this.drawWithContent {
            val viewportWidth = viewportWidthPx()
            if (viewportWidth <= 0f) {
                drawContent()
            } else {
                val left = if (isLtr) {
                    scroll.value.toFloat()
                } else {
                    (size.width - viewportWidth - scroll.value).coerceAtLeast(0f)
                }
                clipRect(
                    left = left,
                    right = left + viewportWidth,
                    top = -size.height,
                    bottom = size.height * 2f,
                ) { this@drawWithContent.drawContent() }
            }
        }
    }
    return this
        .graphicsLayer {
            // 仅在标签确实溢出滚动时才申请离屏合成以支持 DstIn 边缘渐隐，静止放得下时避免常驻离屏纹理。
            compositingStrategy = if (scroll.maxValue > 0 && viewportWidthPx() > 0f) {
                CompositingStrategy.Offscreen
            } else {
                CompositingStrategy.Auto
            }
            clip = false
        }
        .drawWithCache {
            val path = Path()
            val maxEdgeFadePx = 16.dp.toPx()
            onDrawWithContent {
                val viewportWidth = viewportWidthPx()
                if (viewportWidth <= 0f) {
                    drawContent()
                } else {
                    val bounds = resolveFloatingDockScrollLabelClipBounds(
                        contentWidthPx = size.width,
                        rowHeightPx = size.height,
                        shellHeightPx = shellHeightPx,
                        viewportWidthPx = viewportWidth,
                        scrollOffsetPx = scroll.value.toFloat(),
                        leadingInsetPx = leadingInsetPx(),
                        trailingInsetPx = trailingInsetPx(),
                        borderInsetPx = borderInsetPx,
                        isLtr = isLtr,
                    )
                    val visibleWidth = bounds.rightPx - bounds.leftPx
                    val visibleHeight = bounds.bottomPx - bounds.topPx
                    if (visibleWidth > 0f && visibleHeight > 0f) {
                        path.setGlassRoundRect(
                            androidx.compose.ui.geometry.Rect(bounds.leftPx, bounds.topPx, bounds.rightPx, bounds.bottomPx),
                            bounds.cornerRadiusPx,
                        )
                        clipPath(path) {
                            this@onDrawWithContent.drawContent()
                            val cappedMaxFade = minOf(maxEdgeFadePx, visibleWidth * 0.22f)
                            val scrollVal = scroll.value.toFloat()
                            val remainingScroll = (scroll.maxValue - scroll.value).coerceAtLeast(0).toFloat()
                            val leftHiddenPx = if (isLtr) scrollVal else remainingScroll
                            val rightHiddenPx = if (isLtr) remainingScroll else scrollVal
                            val leftFadeWidth = resolveFloatingDockScrollEdgeFadeWidthPx(leftHiddenPx, cappedMaxFade)
                            val rightFadeWidth = resolveFloatingDockScrollEdgeFadeWidthPx(rightHiddenPx, cappedMaxFade)
                            if (leftFadeWidth > 0.5f) {
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.Black),
                                        startX = bounds.leftPx,
                                        endX = bounds.leftPx + leftFadeWidth,
                                    ),
                                    topLeft = Offset(bounds.leftPx, bounds.topPx),
                                    size = Size(leftFadeWidth, visibleHeight),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                            if (rightFadeWidth > 0.5f) {
                                val fadeStartX = bounds.rightPx - rightFadeWidth
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Black, Color.Transparent),
                                        startX = fadeStartX,
                                        endX = bounds.rightPx,
                                    ),
                                    topLeft = Offset(fadeStartX, bounds.topPx),
                                    size = Size(rightFadeWidth, visibleHeight),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        }
                    }
                }
            }
        }
}
