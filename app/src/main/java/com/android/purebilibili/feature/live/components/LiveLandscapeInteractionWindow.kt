package com.android.purebilibili.feature.live.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import com.android.purebilibili.core.ui.components.AppGlassMenu
import com.android.purebilibili.core.ui.components.AppGlassMenuSource
import com.android.purebilibili.core.ui.components.LocalAppGlassPanelDismissAction
import com.android.purebilibili.core.ui.components.LocalAppGlassMenuBackdrop
import com.android.purebilibili.core.ui.components.LocalAppGlassMenuDarkTheme
import com.android.purebilibili.core.ui.components.appGlassMenuAvailable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.feature.live.normalizeLiveInteractionWindowAlpha
import com.android.purebilibili.feature.live.resolveLiveInteractionWindowSizeDp
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlin.math.roundToInt
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

/** 标题拖动与消息滚动分区；位置随可用窗口夹紧，收起后卸载消息内容。 */
@Composable
internal fun LiveLandscapeInteractionWindow(
    roomKey: String,
    glass: Boolean,
    backdrop: Backdrop?,
    source: AppGlassMenuSource?,
    windowAlpha: Float = 0.95f,
    onCycleAlpha: () -> Unit = {},
    onResetPositionFeedback: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onCollapsedChange: (Boolean) -> Unit,
    headerAction: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    var collapsed by rememberSaveable(roomKey) { mutableStateOf(false) }
    var expandedSize by rememberSaveable(roomKey) { mutableStateOf(false) }
    var dragX by rememberSaveable(roomKey) { mutableFloatStateOf(0f) }
    var dragY by rememberSaveable(roomKey) { mutableFloatStateOf(0f) }
    val latestCollapsedChange by rememberUpdatedState(onCollapsedChange)
    LaunchedEffect(collapsed) { latestCollapsedChange(collapsed) }
    DisposableEffect(roomKey) { onDispose { latestCollapsedChange(false) } }
    val density = LocalDensity.current
    val windowSizeClass = com.android.purebilibili.core.util.LocalWindowSizeClass.current
    val windowWidthDp = windowSizeClass.widthDp.value
    val windowHeightDp = windowSizeClass.heightDp.value
    val effectiveAlpha = normalizeLiveInteractionWindowAlpha(windowAlpha)
    val (panelWidthFloat, panelHeightFloat) = resolveLiveInteractionWindowSizeDp(
        windowWidthDp = windowWidthDp,
        windowHeightDp = windowHeightDp,
        collapsed = collapsed,
        expandedSize = expandedSize,
    )
    // 展开瞬间锁定玻璃宿主归属，避免播放器控制栏自动隐藏时 source 卸载把悬浮窗闪退回原生容器。
    val hostGlassAvailable = appGlassMenuAvailable()
    val glassPanel = remember(roomKey, glass, hostGlassAvailable) {
        glass && hostGlassAvailable && source?.isAvailable == true
    }
    if (glassPanel) {
        val panelHeight = panelHeightFloat.dp
        val panelWidth = panelWidthFloat.dp
        var glassDragX by rememberSaveable(roomKey) { mutableFloatStateOf(0f) }
        var glassDragY by rememberSaveable(roomKey) { mutableFloatStateOf(0f) }
        CompositionLocalProvider(
            LocalAppGlassMenuBackdrop provides backdrop,
            LocalAppGlassMenuDarkTheme provides true,
        ) {
            AppGlassMenu(
                    expanded = true,
                    source = source?.takeIf { it.isAvailable },
                    // 布局锚点放在右上安全边距；形变仍捕获真实按钮来源。
                    anchorBounds = with(density) {
                        val right = windowWidthDp.dp.toPx() - 16.dp.toPx()
                        val top = 56.dp.toPx()
                        Rect(right, top, right, top)
                    },
                    onDismissRequest = onClose,
                    dragOffsetPx = { with(density) { androidx.compose.ui.geometry.Offset(glassDragX.dp.toPx(), glassDragY.dp.toPx()) } },
                    minWidth = panelWidth,
                    maxWidth = panelWidth,
                    maxHeight = (windowHeightDp * 0.85f).dp,
                    interactiveContent = true,
                    useAvailableHeight = true,
                    modifier = Modifier.graphicsLayer { alpha = effectiveAlpha },
                    content = {
                        val dismiss = LocalAppGlassPanelDismissAction.current
                        Box(Modifier.fillMaxWidth().height(panelHeight)) {
                            LiveInteractionWindowBody(
                                collapsed = collapsed,
                                expandedSize = expandedSize,
                                windowAlpha = effectiveAlpha,
                                onToggleCollapsed = { collapsed = !collapsed },
                                onToggleSize = { expandedSize = !expandedSize },
                                onCycleAlpha = onCycleAlpha,
                                onResetPosition = {
                                    if (glassDragX != 0f || glassDragY != 0f) {
                                        glassDragX = 0f
                                        glassDragY = 0f
                                        onResetPositionFeedback()
                                    }
                                },
                                onClose = { if (dismiss != null) dismiss(onClose) else onClose() },
                                onDrag = { amount ->
                                    // 宿主夹紧面板边界；限制累计位移，避免拖到边缘后积累空行程。
                                    glassDragX = (glassDragX + with(density) { amount.x.toDp().value })
                                        .coerceIn(-windowWidthDp * 0.55f, 0f)
                                    glassDragY = (glassDragY + with(density) { amount.y.toDp().value })
                                        .coerceIn(-windowHeightDp * 0.5f, windowHeightDp * 0.5f)
                                },
                                headerAction = headerAction,
                                content = content,
                            )
                        }
                    },
                )
        }
        return
    }
    BoxWithConstraints(modifier.safeDrawingPadding().padding(8.dp)) {
        val (nativeWidthFloat, nativeHeightFloat) = resolveLiveInteractionWindowSizeDp(
            windowWidthDp = maxWidth.value,
            windowHeightDp = maxHeight.value,
            collapsed = collapsed,
            expandedSize = expandedSize,
        )
        val width = nativeWidthFloat.dp
        val height = nativeHeightFloat.dp
        val density = LocalDensity.current
        val maxX = with(density) { (maxWidth - width).coerceAtLeast(0.dp).toPx() }
        val maxY = with(density) { (maxHeight - height).coerceAtLeast(0.dp).toPx() }
        val shape = RoundedCornerShape(20.dp)
        val panelModifier = Modifier
            .offset { IntOffset((maxX + dragX).coerceIn(0f, maxX).roundToInt(), dragY.coerceIn(0f, maxY).roundToInt()) }
            .size(width, height)
            .clip(shape)
            .pointerInput(Unit) { detectTapGestures { } }
        val body: @Composable () -> Unit = {
            LiveInteractionWindowBody(
                collapsed = collapsed,
                expandedSize = expandedSize,
                windowAlpha = effectiveAlpha,
                onToggleCollapsed = { collapsed = !collapsed },
                onToggleSize = { expandedSize = !expandedSize },
                onCycleAlpha = onCycleAlpha,
                onResetPosition = {
                    if (dragX != 0f || dragY != 0f) {
                        dragX = 0f
                        dragY = 0f
                        onResetPositionFeedback()
                    }
                },
                onClose = onClose,
                onDrag = { amount ->
                    dragX = ((maxX + dragX).coerceIn(0f, maxX) + amount.x).coerceIn(0f, maxX) - maxX
                    dragY = (dragY.coerceIn(0f, maxY) + amount.y).coerceIn(0f, maxY)
                },
                headerAction = headerAction,
                content = content,
            )
        }
        Box(panelModifier.background(AppSurfaceTokens.surfaceContainer().copy(alpha = effectiveAlpha))) { body() }
    }
}

/** 仅标题接收拖动与双击归位，正文继续处理消息滚动、长按菜单与输入。 */
@Composable
private fun LiveInteractionWindowBody(
    collapsed: Boolean,
    expandedSize: Boolean,
    windowAlpha: Float,
    onToggleCollapsed: () -> Unit,
    onToggleSize: () -> Unit,
    onCycleAlpha: () -> Unit,
    onResetPosition: () -> Unit,
    onClose: () -> Unit,
    onDrag: (Offset) -> Unit,
    headerAction: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val latestDrag by rememberUpdatedState(onDrag)
    val latestResetPosition by rememberUpdatedState(onResetPosition)
    val alphaPercent = (windowAlpha * 100f).roundToInt()
    val alphaStateText = stringResource(R.string.w12_live_interact_win_alpha_state_fmt, alphaPercent)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight()
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { latestResetPosition() })
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, amount ->
                            change.consume()
                            latestDrag(amount)
                        }
                    }.padding(start = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) { AppText(stringResource(R.string.w12_live_danmaku_interact), color = AppContentColors.primaryText(), maxLines = 1) }
            if (!collapsed) headerAction()
            AppIconButton(
                onClick = onCycleAlpha,
                modifier = Modifier
                    .size(36.dp)
                    .semantics { stateDescription = alphaStateText },
            ) {
                AppIcon(
                    Icons.Outlined.Tune,
                    contentDescription = stringResource(R.string.w12_live_interact_win_alpha_cd),
                )
            }
            if (!collapsed) {
                AppIconButton(onClick = onToggleSize, modifier = Modifier.size(36.dp)) {
                    AppIcon(
                        if (expandedSize) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                        contentDescription = stringResource(
                            if (expandedSize) R.string.w12_live_interact_win_size_compact
                            else R.string.w12_live_interact_win_size_expand
                        ),
                    )
                }
            }
            AppIconButton(onClick = onToggleCollapsed, modifier = Modifier.size(36.dp)) {
                AppIcon(if (collapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                    contentDescription = stringResource(if (collapsed) R.string.w12_live_expand_interact_win else R.string.w12_live_collapse_interact_win))
            }
            AppIconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                AppIcon(Icons.Outlined.Close, contentDescription = stringResource(R.string.w12_live_close_interact_win))
            }
        }
        if (!collapsed) Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}
