package com.android.purebilibili.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.components.ProvideAppActionContentColor
import top.yukonga.miuix.kmp.window.WindowDialog

enum class AppAlertDialogRenderer {
    MATERIAL_ALERT,
    LOCAL_DIALOG
}

fun resolveAppAlertDialogRenderer(
    uiStyle: AppUiStyle,
    nativeMiuixPopupsEnabled: Boolean = true,
): AppAlertDialogRenderer = when (uiStyle) {
    // 设置等页对话框常在 AdaptiveScaffold 外层组合；窗口 Dialog 不依赖
    // Miuix Scaffold 的 DialogStates host，点击后状态与弹窗保持一致。
    AppUiStyle.MIUIX -> if (nativeMiuixPopupsEnabled) {
        AppAlertDialogRenderer.LOCAL_DIALOG
    } else {
        AppAlertDialogRenderer.MATERIAL_ALERT
    }
    AppUiStyle.MATERIAL3 -> AppAlertDialogRenderer.MATERIAL_ALERT
}

data class DialogActionLayoutPolicy(
    val expandToContainer: Boolean
)

/**
 * 历史 iOS 的全宽铺满操作区行为已随单向迁移删除（iOS → MIUIX 不再 expandToContainer）。
 */
fun resolveDialogActionLayoutPolicy(): DialogActionLayoutPolicy {
    return DialogActionLayoutPolicy(
        expandToContainer = false
    )
}

/**
 * Style-neutral Alert Dialog backed by the adaptive renderer.
 */
@Composable
internal fun AdaptiveAlertDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    confirmButton: @Composable (() -> Unit)? = null,
    dismissButton: @Composable (() -> Unit)? = null,
    shape: Shape? = null,
    containerColor: Color? = null,
    tonalElevation: Dp? = null,
    properties: DialogProperties = DialogProperties(),
    contentLayout: AppContentDialogLayoutPolicy = resolveAppCompactContentDialogLayoutPolicy(),
    keepCenteredInMiuix: Boolean = false,
) {
    val sceneConfig = LocalAppThemeConfig.current
    val dialogOuterCornerDp = AppShapes.resolveContainerCornerDp(
        level = ContainerLevel.Dialog,
        uiStyle = LocalAppUiStyle.current,
        liquidGlassEnabled = sceneConfig.popupGlassEnabled,
    )
    androidx.compose.runtime.CompositionLocalProvider(
        LocalAppThemeConfig provides sceneConfig.copy(liquidGlassEnabled = sceneConfig.popupGlassEnabled),
        LocalProgressiveTopChromeActive provides false,
        LocalImmersiveTopChromeActive provides false,
        LocalContainerOuterCornerDp provides dialogOuterCornerDp,
    ) popupScene@ {
        val uiStyle = LocalAppUiStyle.current
        val themeConfig = LocalAppThemeConfig.current
        val renderer = resolveAppAlertDialogRenderer(
            uiStyle = uiStyle,
            nativeMiuixPopupsEnabled = themeConfig.nativeMiuixPopupsEnabled,
        )
        // Dialog actions are drawn on the dialog fill, not on primary. Keep the picked
        // accent for fills elsewhere; only repair these standalone action foregrounds.
        val baseActionBackground = containerColor ?: if (renderer == AppAlertDialogRenderer.LOCAL_DIALOG) {
            AppSurfaceTokens.cardContainer()
        } else MaterialTheme.colorScheme.surface
        val actionBackground = if (renderer == AppAlertDialogRenderer.MATERIAL_ALERT &&
            baseActionBackground == MaterialTheme.colorScheme.surface
        ) MaterialTheme.colorScheme.surfaceColorAtElevation(tonalElevation ?: AlertDialogDefaults.TonalElevation)
            else baseActionBackground
        val confirmContentColor = resolveButtonContentColor(actionBackground, AppSurfaceTokens.primary(), MaterialTheme.colorScheme)
        val dismissContentColor = resolveButtonContentColor(actionBackground, AppSurfaceTokens.onSurface(), MaterialTheme.colorScheme)
        // 玻璃菜单需要完整的同窗坐标空间；关闭玻璃时继续下方原生 Dialog 路径。
        // 对话框自身保留既有表面，内部下拉的背景只采样本窗口，不跨窗口读取页面。
        if (themeConfig.liquidGlassEnabled && LocalAppPopupWindowHostRenderer.current != null) {
            val retainedWindow: @Composable (AppDialogExitState) -> Unit = { exit ->
                androidx.compose.runtime.CompositionLocalProvider(LocalAppDialogExitRunning provides exit.isClosing) {
                    androidx.compose.ui.window.Dialog(
                        onDismissRequest = { if (!exit.isClosing) onDismissRequest() },
                        properties = DialogProperties(
                            dismissOnBackPress = properties.dismissOnBackPress,
                            dismissOnClickOutside = properties.dismissOnClickOutside,
                            securePolicy = properties.securePolicy,
                            usePlatformDefaultWidth = false,
                            decorFitsSystemWindows = false,
                        ),
                    ) {
                        val back = remember { AppDialogBackState() }
                        AppDialogPredictiveBackHandler(
                            state = back,
                            enabled = properties.dismissOnBackPress && !exit.isClosing,
                            animateCompletion = false,
                            retainPreview = { exit.isClosing },
                            onBackCompleted = onDismissRequest,
                        )
                        val visualProgress = remember(back, exit) {
                            derivedStateOf { back.progress + (1f - back.progress) * exit.progress.value }
                        }
                        AppDialogWindowExitEffect(visualProgress)
                        ModalWindowBlurBehindEffect(progress = { 1f - visualProgress.value })
                        AppPopupWindowHost {
                            Box(Modifier.fillMaxSize().blockAppDialogExitInput(exit.isClosing)) {
                                val surface: @Composable () -> Unit = {
                                    BoxWithConstraints {
                                        AppPopupSurface(
                                            type = AppPopupSurfaceType.DIALOG,
                                            modifier = modifier
                                                .appDialogBackMotion { visualProgress.value }
                                                .widthIn(min = contentLayout.minWidthDp.dp, max = contentLayout.maxWidthDp.dp)
                                                .heightIn(max = maxHeight)
                                                .fillMaxWidth()
                                                .pointerInput(Unit) { detectTapGestures { } },
                                            shape = shape ?: com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.containerShape(
                                                ContainerLevel.Dialog
                                            ),
                                            containerColor = baseActionBackground,
                                            tonalElevation = tonalElevation ?: 0.dp,
                                        ) {
                                            // 液态玻璃渲染线：使用独立的 iOS Liquid Glass 居中对话框与胶囊操作按钮。
                                            com.android.purebilibili.core.ui.renderer.glass.AppGlassAlertDialogBody(
                                                icon = icon,
                                                title = title,
                                                text = text,
                                                confirmButton = confirmButton,
                                                dismissButton = dismissButton,
                                                confirmContentColor = confirmContentColor,
                                                dismissContentColor = dismissContentColor,
                                                constrainText = true,
                                            )
                                        }
                                    }
                                }
                                val horizontalPadding = contentLayout.horizontalPaddingDp.dp
                                val regions = LocalHingeSafeOverlayRegions.current.dialog
                                val outsideDismiss = if (properties.dismissOnClickOutside && !exit.isClosing) onDismissRequest else null
                                if (regions != null) {
                                    HingeSafeOverlayHost(
                                        regionProvider = regions,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .windowInsetsPadding(WindowInsets.safeDrawing)
                                            .imePadding()
                                            .padding(horizontal = horizontalPadding),
                                        onDismissRequest = outsideDismiss,
                                    ) { surface() }
                                } else {
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .windowInsetsPadding(WindowInsets.safeDrawing)
                                            .imePadding()
                                            .padding(horizontal = horizontalPadding)
                                            .pointerInput(outsideDismiss) { detectTapGestures { outsideDismiss?.invoke() } },
                                        contentAlignment = Alignment.Center,
                                    ) { surface() }
                                }
                                AppStatusPillHost(enabled = !exit.isClosing)
                            }
                        }
                    }
                }
            }
            if (!RetainAppGlassDialog(retainedWindow)) {
                retainedWindow(AppDialogExitState(rememberUpdatedState(0f)))
            }
            return@popupScene
        }
        val nativeBack = remember { AppDialogBackState() }
        val nativeBackModifier = modifier.appDialogBackMotion(state = nativeBack) { nativeBack.progress }
        val nativeBackHandler: @Composable () -> Unit = {
            AppDialogPredictiveBackHandler(
                state = nativeBack,
                // Miuix 自带返回处理；禁用返回时由本层消费，避免落入其默认关闭逻辑。
                gesturesEnabled = properties.dismissOnBackPress,
                onBackCompleted = { if (properties.dismissOnBackPress) onDismissRequest() },
            )
        }
        // 半开折叠屏：弹窗整体收进铰链安全侧，避免横跨折缝。
        val hingeSafeRegions = LocalHingeSafeOverlayRegions.current.dialog
        if (hingeSafeRegions != null) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = onDismissRequest,
                properties = DialogProperties(
                    dismissOnBackPress = properties.dismissOnBackPress,
                    dismissOnClickOutside = properties.dismissOnClickOutside,
                    securePolicy = properties.securePolicy,
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false,
                ),
            ) {
                nativeBackHandler()
                ModalWindowBlurBehindEffect(progress = { 1f - nativeBack.progress })
                AppPopupStatusPillHost()
                HingeSafeOverlayHost(
                    regionProvider = hingeSafeRegions,
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .padding(horizontal = contentLayout.horizontalPaddingDp.dp),
                    onDismissRequest = if (properties.dismissOnClickOutside) onDismissRequest else null,
                ) {
                    BoxWithConstraints {
                        AppPopupSurface(
                            type = AppPopupSurfaceType.DIALOG,
                            modifier = nativeBackModifier
                                .widthIn(max = contentLayout.maxWidthDp.dp)
                                .heightIn(max = maxHeight)
                                .fillMaxWidth()
                                .pointerInput(Unit) { detectTapGestures { } },
                            shape = shape ?: if (renderer == AppAlertDialogRenderer.LOCAL_DIALOG) {
                                AppShapes.resolveContainerShape(ContainerLevel.Dialog, uiStyle, liquidGlassEnabled = false)
                            } else MaterialTheme.shapes.extraLarge,
                            containerColor = containerColor ?: if (renderer == AppAlertDialogRenderer.LOCAL_DIALOG) {
                                AppSurfaceTokens.cardContainer()
                            } else MaterialTheme.colorScheme.surface,
                            tonalElevation = tonalElevation ?: if (renderer == AppAlertDialogRenderer.LOCAL_DIALOG) {
                                0.dp
                            } else AlertDialogDefaults.TonalElevation,
                        ) {
                            MiuixAlertDialogBody(icon, title, text, confirmButton, dismissButton,
                                confirmContentColor, dismissContentColor, constrainText = true)
                        }
                    }
                }
            }
            return@popupScene
        }
        when (renderer) {
            AppAlertDialogRenderer.LOCAL_DIALOG -> {
                if (isMiuixNonGlassEnabled() && shape == null) {
                    // 原生窗口负责表面、圆角、边距和动画；自定义材质继续走下方路径。
                    WindowDialog(
                        show = true,
                        modifier = nativeBackModifier,
                        // 返回由内容内的处理器消费；窗口回调只按外部点击策略关闭。
                        onDismissRequest = if (properties.dismissOnClickOutside) onDismissRequest else null,
                        maxWidth = contentLayout.maxWidthDp.dp,
                        // 居中设置弹窗显式选择 Miuix 的居中布局，普通弹窗继续由窗口尺寸决定。
                        largeScreen = true.takeIf { keepCenteredInMiuix },
                        backgroundColor = containerColor ?: top.yukonga.miuix.kmp.layout.DialogDefaults.backgroundColor(),
                    ) {
                        nativeBackHandler()
                        ModalWindowBlurBehindEffect(progress = { 1f - nativeBack.progress })
                        AppPopupStatusPillHost()
                        NativeMiuixAlertDialogBody(icon, title, text, confirmButton, dismissButton)
                    }
                    return@popupScene
                }
                val dialogShape = shape ?: AppShapes.resolveContainerShape(
                    level = ContainerLevel.Dialog,
                    uiStyle = uiStyle,
                    liquidGlassEnabled = false,
                )
                val dialogColor = containerColor ?: AppSurfaceTokens.cardContainer()
                val dialogBody: @Composable () -> Unit = {
                    MiuixAlertDialogBody(
                        icon = icon,
                        title = title,
                        text = text,
                        confirmButton = confirmButton,
                        dismissButton = dismissButton,
                        confirmContentColor = confirmContentColor,
                        dismissContentColor = dismissContentColor,
                        // 与玻璃/铰链路径一致：容器有高度上限时，text 槽用 weight 收缩，
                        // 保证操作行始终在容器内可见。
                        constrainText = true,
                    )
                }
                WindowDialog(
                    show = true,
                    onDismissRequest = if (properties.dismissOnClickOutside) onDismissRequest else null,
                    maxWidth = contentLayout.maxWidthDp.dp,
                    largeScreen = true.takeIf { keepCenteredInMiuix },
                    // WindowDialog 自带背景、圆角和 24dp 内边距。这里只用其窗口/动画，
                    // 外观由 AppPopupSurface 负责，避免内外两张圆角卡片叠加。
                    backgroundColor = Color.Transparent,
                    insideMargin = DpSize(0.dp, 0.dp),
                    cornerRadius = 0.dp,
                ) {
                    nativeBackHandler()
                    ModalWindowBlurBehindEffect(progress = { 1f - nativeBack.progress })
                    AppPopupStatusPillHost()
                    BoxWithConstraints {
                        AppPopupSurface(
                            type = AppPopupSurfaceType.DIALOG,
                            modifier = nativeBackModifier
                                .fillMaxWidth()
                                .widthIn(min = contentLayout.minWidthDp.dp, max = contentLayout.maxWidthDp.dp)
                                .heightIn(max = maxHeight),
                            shape = dialogShape,
                            containerColor = dialogColor,
                            tonalElevation = tonalElevation ?: 0.dp,
                        ) {
                            dialogBody()
                        }
                    }
                }
                return@popupScene
            }
            AppAlertDialogRenderer.MATERIAL_ALERT -> {
                AlertDialog(
                    onDismissRequest = onDismissRequest,
                    modifier = nativeBackModifier.widthIn(
                        min = contentLayout.minWidthDp.dp,
                        max = contentLayout.maxWidthDp.dp,
                    ),
                    icon = icon,
                    title = title,
                    text = text,
                    confirmButton = {
                        nativeBackHandler()
                        ModalWindowBlurBehindEffect(progress = { 1f - nativeBack.progress })
                        AppPopupStatusPillHost()
                        ProvideAppActionContentColor(confirmContentColor) {
                            confirmButton?.invoke() ?: Spacer(modifier = Modifier)
                        }
                    },
                    dismissButton = dismissButton?.let { dismiss ->
                        { ProvideAppActionContentColor(dismissContentColor, dismiss) }
                    },
                    properties = properties,
                    shape = shape ?: MaterialTheme.shapes.extraLarge,
                    containerColor = containerColor ?: MaterialTheme.colorScheme.surface,
                    tonalElevation = tonalElevation ?: AlertDialogDefaults.TonalElevation,
                )
                return@popupScene
            }
        }
    }
}

@Composable
private fun MiuixAlertDialogBody(
    icon: @Composable (() -> Unit)?,
    title: @Composable (() -> Unit)?,
    text: @Composable (() -> Unit)?,
    confirmButton: @Composable (() -> Unit)?,
    dismissButton: @Composable (() -> Unit)?,
    confirmContentColor: Color,
    dismissContentColor: Color,
    constrainText: Boolean = false,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier.padding(top = 12.dp, start = 16.dp, end = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
        }
        if (title != null) {
            Box(
                modifier = Modifier.padding(
                    top = if (icon != null) 12.dp else 8.dp,
                    start = 16.dp,
                    end = 16.dp,
                ),
                contentAlignment = Alignment.Center
            ) {
                ProvideAppTextStyle(
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    title()
                }
            }
        }
        if (text != null) {
            Box(
                modifier = Modifier
                    .then(if (constrainText) Modifier.weight(1f, fill = false) else Modifier)
                    .padding(
                        top = if (title != null) 8.dp else 12.dp,
                        start = 16.dp,
                        end = 16.dp,
                        bottom = 12.dp,
                    ),
                contentAlignment = Alignment.Center
            ) {
                ProvideAppTextStyle(
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = AppContentColors.secondaryText()
                    )
                ) {
                    text()
                }
            }
        }
        if (confirmButton != null || dismissButton != null) {
            if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
                androidx.compose.runtime.CompositionLocalProvider(LocalNativeMiuixDialogActionRow provides true) {
                    AppAdaptiveDialogActionRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        spacing = 12.dp,
                        dismissButton = dismissButton?.let { action ->
                            { ProvideAppActionContentColor(dismissContentColor, action) }
                        },
                        confirmButton = confirmButton?.let { action ->
                            {
                                androidx.compose.runtime.CompositionLocalProvider(LocalNativeMiuixConfirmAction provides true) {
                                    ProvideAppActionContentColor(confirmContentColor, action)
                                }
                            }
                        },
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (dismissButton != null) {
                        Box(modifier = Modifier.padding(horizontal = 4.dp)) {
                            ProvideAppActionContentColor(dismissContentColor, dismissButton)
                        }
                    }
                    if (confirmButton != null) {
                        Box(modifier = Modifier.padding(horizontal = 4.dp)) {
                            ProvideAppActionContentColor(confirmContentColor, confirmButton)
                        }
                    }
                }
            }
        }
    }
}

private val LocalNativeMiuixDialogActionRow = androidx.compose.runtime.staticCompositionLocalOf { false }

private val LocalNativeMiuixConfirmAction = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
private fun NativeMiuixAlertDialogBody(
    icon: @Composable (() -> Unit)?,
    title: @Composable (() -> Unit)?,
    text: @Composable (() -> Unit)?,
    confirmButton: @Composable (() -> Unit)?,
    dismissButton: @Composable (() -> Unit)?,
) {
    val typography = top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        icon?.let {
            Box(Modifier.padding(bottom = 12.dp), contentAlignment = Alignment.Center) { it() }
        }
        title?.let {
            NativeMiuixDialogTextSlot(
                style = typography.title4.copy(fontWeight = FontWeight.Medium),
                color = top.yukonga.miuix.kmp.layout.DialogDefaults.titleColor(),
                content = it,
            )
        }
        text?.let {
            NativeMiuixDialogTextSlot(
                style = typography.body1,
                color = top.yukonga.miuix.kmp.layout.DialogDefaults.summaryColor(),
                // 正文先收缩，保留标题与操作区；内容槽自行管理列表/文本滚动。
                modifier = Modifier.weight(1f, fill = false),
                content = it,
            )
        }
        if (confirmButton != null || dismissButton != null) {
            androidx.compose.runtime.CompositionLocalProvider(LocalNativeMiuixDialogActionRow provides true) {
                AppAdaptiveDialogActionRow(
                    modifier = Modifier.fillMaxWidth(),
                    spacing = 12.dp,
                    dismissButton = dismissButton,
                    confirmButton = confirmButton?.let { action ->
                        {
                            androidx.compose.runtime.CompositionLocalProvider(LocalNativeMiuixConfirmAction provides true) {
                                action()
                            }
                        }
                    },
                )
            }
        }
    }
}

internal fun shouldStackDialogActionsVertically(
    availableWidthPx: Int,
    spacingPx: Int,
    dismissIdealWidthPx: Int,
    confirmIdealWidthPx: Int,
): Boolean {
    if (availableWidthPx <= 0) return false
    val slotWidthPx = ((availableWidthPx - spacingPx) / 2).coerceAtLeast(0)
    return dismissIdealWidthPx > slotWidthPx || confirmIdealWidthPx > slotWidthPx
}

/**
 * 弹窗双按钮自适应排版：常规宽度下等宽并排（取消左 / 确认右）；
 * 长文案或大字号下超出单槽宽度时自动转为纵向满宽堆叠（确认上 / 取消下），避免按钮文字挤压截断。
 */
@Composable
internal fun AppAdaptiveDialogActionRow(
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    dismissButton: (@Composable () -> Unit)?,
    confirmButton: (@Composable () -> Unit)?,
) {
    if (dismissButton == null && confirmButton == null) return
    Layout(
        modifier = modifier,
        content = {
            if (dismissButton != null) {
                Box(contentAlignment = Alignment.Center) { dismissButton() }
            }
            if (confirmButton != null) {
                Box(contentAlignment = Alignment.Center) { confirmButton() }
            }
        },
    ) { measurables, constraints ->
        val spacingPx = spacing.roundToPx()
        if (measurables.size == 1) {
            val childConstraints = if (constraints.hasBoundedWidth) {
                constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)
            } else {
                constraints.copy(minHeight = 0)
            }
            val placeable = measurables[0].measure(childConstraints)
            return@Layout layout(placeable.width, placeable.height) {
                placeable.placeRelative(0, 0)
            }
        }
        val dismissMeasurable = measurables[0]
        val confirmMeasurable = measurables[1]
        val stackVertically = if (constraints.hasBoundedWidth) {
            val dismissIdeal = try {
                dismissMeasurable.maxIntrinsicWidth(Constraints.Infinity)
            } catch (_: IllegalStateException) {
                0
            }
            val confirmIdeal = try {
                confirmMeasurable.maxIntrinsicWidth(Constraints.Infinity)
            } catch (_: IllegalStateException) {
                0
            }
            shouldStackDialogActionsVertically(
                availableWidthPx = constraints.maxWidth,
                spacingPx = spacingPx,
                dismissIdealWidthPx = dismissIdeal,
                confirmIdealWidthPx = confirmIdeal,
            )
        } else {
            false
        }
        if (stackVertically) {
            val fullWidthConstraints = constraints.copy(
                minWidth = constraints.maxWidth,
                maxWidth = constraints.maxWidth,
                minHeight = 0,
            )
            val confirmPlaceable = confirmMeasurable.measure(fullWidthConstraints)
            val dismissPlaceable = dismissMeasurable.measure(fullWidthConstraints)
            val totalHeight = confirmPlaceable.height + spacingPx + dismissPlaceable.height
            layout(constraints.maxWidth, totalHeight) {
                confirmPlaceable.placeRelative(0, 0)
                dismissPlaceable.placeRelative(0, confirmPlaceable.height + spacingPx)
            }
        } else {
            val slotWidth = if (constraints.hasBoundedWidth) {
                ((constraints.maxWidth - spacingPx) / 2).coerceAtLeast(0)
            } else {
                0
            }
            val slotConstraints = if (constraints.hasBoundedWidth) {
                Constraints(
                    minWidth = slotWidth,
                    maxWidth = slotWidth,
                    minHeight = 0,
                    maxHeight = constraints.maxHeight,
                )
            } else {
                constraints.copy(minHeight = 0)
            }
            val dismissPlaceable = dismissMeasurable.measure(slotConstraints)
            val confirmPlaceable = confirmMeasurable.measure(slotConstraints)
            val rowHeight = maxOf(dismissPlaceable.height, confirmPlaceable.height)
            val totalWidth = if (constraints.hasBoundedWidth) {
                constraints.maxWidth
            } else {
                dismissPlaceable.width + spacingPx + confirmPlaceable.width
            }
            layout(totalWidth, rowHeight) {
                dismissPlaceable.placeRelative(0, (rowHeight - dismissPlaceable.height) / 2)
                confirmPlaceable.placeRelative(
                    dismissPlaceable.width + spacingPx,
                    (rowHeight - confirmPlaceable.height) / 2,
                )
            }
        }
    }
}

@Composable
private fun NativeMiuixDialogTextSlot(
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val centeredStyle = style.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        ProvideAppTextStyle(centeredStyle) {
            ProvideAppActionContentColor(color, content)
        }
    }
}

/**
 * A helper for buttons inside the adaptive alert dialog if you need absolute control,
 * basically a wrapper that removes TextButton padding issues if standard TextButton is used.
 * But actually providing TextStyle above might be enough for simple Text() children.
 * If user passes TextButton, we might need to conform it.
 */
enum class AppDialogActionVisualRole {
    NEUTRAL,
    PRIMARY,
    DESTRUCTIVE,
}

internal fun resolveAppDialogActionVisualRole(
    isConfirm: Boolean,
    tone: AppDialogActionTone,
): AppDialogActionVisualRole = when {
    tone == AppDialogActionTone.DESTRUCTIVE -> AppDialogActionVisualRole.DESTRUCTIVE
    isConfirm -> AppDialogActionVisualRole.PRIMARY
    else -> AppDialogActionVisualRole.NEUTRAL
}

@Composable
internal fun AdaptiveDialogAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: AppDialogActionTone = AppDialogActionTone.DEFAULT,
    content: @Composable () -> Unit
) {
    if (com.android.purebilibili.core.ui.renderer.glass.LocalGlassDialogActionRow.current) {
        com.android.purebilibili.core.ui.renderer.glass.AppGlassDialogPillAction(
            onClick = onClick,
            isConfirm = com.android.purebilibili.core.ui.renderer.glass.LocalGlassDialogConfirmAction.current,
            modifier = modifier,
            enabled = enabled,
            tone = tone,
            content = content,
        )
        return
    }
    if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
        val visualRole = resolveAppDialogActionVisualRole(
            isConfirm = LocalNativeMiuixConfirmAction.current,
            tone = tone,
        )
        val colors = when (visualRole) {
            AppDialogActionVisualRole.DESTRUCTIVE -> {
                val errorColor = MaterialTheme.colorScheme.error
                val onErrorColor = resolveButtonContentColor(
                    containerColor = errorColor,
                    contentColor = MaterialTheme.colorScheme.onError,
                    colorScheme = MaterialTheme.colorScheme,
                )
                top.yukonga.miuix.kmp.basic.ButtonColors(
                    color = errorColor,
                    disabledColor = errorColor.copy(alpha = 0.38f),
                    contentColor = onErrorColor,
                    disabledContentColor = onErrorColor.copy(alpha = 0.55f),
                )
            }
            AppDialogActionVisualRole.PRIMARY -> top.yukonga.miuix.kmp.basic.ButtonDefaults.buttonColorsPrimary()
            AppDialogActionVisualRole.NEUTRAL -> top.yukonga.miuix.kmp.basic.ButtonDefaults.buttonColors()
        }
        top.yukonga.miuix.kmp.basic.Button(
            onClick = onClick,
            enabled = enabled,
            modifier = if (LocalNativeMiuixDialogActionRow.current) modifier.fillMaxWidth() else modifier,
            colors = colors,
        ) {
            ProvideAppActionContentColor(top.yukonga.miuix.kmp.theme.LocalContentColor.current) {
                ProvideAppButtonSlotPalette(
                    containerColor = if (enabled) colors.color else colors.disabledColor,
                    enabled = enabled,
                    content = content,
                )
            }
        }
        return
    }
    val layoutPolicy = resolveDialogActionLayoutPolicy()
    val visualRole = resolveAppDialogActionVisualRole(isConfirm = false, tone = tone)
    val baseContentColor = if (visualRole == AppDialogActionVisualRole.DESTRUCTIVE) {
        MaterialTheme.colorScheme.error
    } else {
        androidx.compose.material3.LocalContentColor.current
    }
    val resolvedContentColor = if (enabled) baseContentColor else baseContentColor.copy(alpha = 0.38f)
    Box(
        modifier = modifier
            .then(
                if (layoutPolicy.expandToContainer) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier.defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
                }
            )
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        ProvideAppActionContentColor(resolvedContentColor, content)
    }
}
