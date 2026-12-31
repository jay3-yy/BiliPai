package com.android.purebilibili.core.ui

import com.android.purebilibili.core.ui.liquidglass.primitives.GlassContour
import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.NavigationEventState
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.navigationevent.findViewTreeNavigationEventDispatcherOwner
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.theme.resolveAndroidNativeChromeTokens
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults as MiuixBottomSheetDefaults
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class AdaptiveBottomSheetVisualSpec(
    val cornerRadiusDp: Int,
    val useMaterialDragHandle: Boolean
)

enum class AppModalPresentation {
    BottomSheet,
    CenteredDialog,
    SideSheet,
}

/** Native windows accept a fixed shared radius. Centered windows round all four corners. */
private fun Shape.miuixWindowCornerRadius(density: Density, centered: Boolean): Dp? = when (this) {
    is MiuixContainerShape -> radius
    is GlassContour -> source.miuixWindowCornerRadius(density, centered)
    is RoundedCornerShape -> {
        if (topStart != topEnd || (centered && (bottomStart != topStart || bottomEnd != topStart))) {
            null
        } else {
            val px = topStart.toPx(Size.Zero, density)
            // Percentage corners depend on the measured surface and keep the native window default.
            px.takeIf { it == topStart.toPx(Size(1f, 1f), density) }?.let { with(density) { it.toDp() } }
        }
    }
    else -> null
}

data class AppModalLayoutSpec(
    val presentation: AppModalPresentation,
    val maxWidthDp: Int,
    val maxHeightFraction: Float,
)

fun resolveAppModalLayoutSpec(
    windowWidthDp: Int,
    miuixNonGlass: Boolean = false,
): AppModalLayoutSpec = when {
    windowWidthDp < 600 -> AppModalLayoutSpec(
        presentation = AppModalPresentation.BottomSheet,
        maxWidthDp = windowWidthDp,
        maxHeightFraction = 1f,
    )
    miuixNonGlass -> AppModalLayoutSpec(
        presentation = AppModalPresentation.CenteredDialog,
        maxWidthDp = 420,
        maxHeightFraction = 0.86f,
    )
    windowWidthDp < 1200 -> AppModalLayoutSpec(
        presentation = AppModalPresentation.CenteredDialog,
        maxWidthDp = 640,
        maxHeightFraction = 0.86f,
    )
    else -> AppModalLayoutSpec(
        presentation = AppModalPresentation.CenteredDialog,
        maxWidthDp = 720,
        maxHeightFraction = 0.86f,
    )
}

internal data class AdaptiveBottomSheetMotionSpec(
    val scrimEnterDurationMillis: Int,
    val scrimExitDurationMillis: Int,
    val contentEnterFadeDurationMillis: Int,
    val contentExitFadeDurationMillis: Int
)

fun resolveAdaptiveBottomSheetVisualSpec(
    uiStyle: AppUiStyle,
    miuixNonGlass: Boolean = false,
): AdaptiveBottomSheetVisualSpec {
    val level = if (miuixNonGlass) ContainerLevel.Sheet else ContainerLevel.Pill
    val cornerRadiusDp = AppShapes.resolveContainerCornerDp(
        level = level,
        uiStyle = uiStyle,
        liquidGlassEnabled = !miuixNonGlass,
    ).value.toInt()
    return AdaptiveBottomSheetVisualSpec(
        cornerRadiusDp = cornerRadiusDp,
        useMaterialDragHandle = true,
    )
}

internal fun resolveAdaptiveBottomSheetMotionSpec(
    uiStyle: AppUiStyle,
    reducedMotion: Boolean = false,
): AdaptiveBottomSheetMotionSpec {
    if (reducedMotion) return AdaptiveBottomSheetMotionSpec(120, 90, 120, 90)
    val tokens = resolveAndroidNativeChromeTokens(uiStyle)
    return AdaptiveBottomSheetMotionSpec(
        scrimEnterDurationMillis = tokens.motionEmphasizedMillis,
        scrimExitDurationMillis = tokens.expressiveMotionDurationMillis,
        contentEnterFadeDurationMillis = tokens.motionEmphasizedMillis,
        contentExitFadeDurationMillis = tokens.expressiveMotionDurationMillis
    )
}

/** Window-level hosts do not depend on an AdaptiveScaffold overlay host. */
enum class BottomSheetHost {
    MIUIX_WINDOW,
    MATERIAL3,
}

fun resolveBottomSheetHost(uiStyle: AppUiStyle): BottomSheetHost = when (uiStyle) {
    AppUiStyle.MIUIX -> BottomSheetHost.MIUIX_WINDOW
    AppUiStyle.MATERIAL3 -> BottomSheetHost.MATERIAL3
}

internal fun bottomSheetScrimEnterTransition(
    uiStyle: AppUiStyle,
): EnterTransition = fadeIn(
    AppMotionTokens.resolveBottomSheetFadeEnterSpec(uiStyle)
)

internal fun bottomSheetScrimExitTransition(
    uiStyle: AppUiStyle,
): ExitTransition = fadeOut(
    AppMotionTokens.resolveBottomSheetFadeExitSpec(uiStyle)
)

internal fun bottomSheetContentEnterTransition(
    uiStyle: AppUiStyle,
): EnterTransition {
    return slideInVertically(
        initialOffsetY = { it },
        animationSpec = AppMotionTokens.resolveBottomSheetSlideSpec(uiStyle)
    ) + fadeIn(
        AppMotionTokens.resolveBottomSheetFadeEnterSpec(uiStyle)
    )
}

internal fun bottomSheetContentExitTransition(
    uiStyle: AppUiStyle,
): ExitTransition {
    return slideOutVertically(
        targetOffsetY = { it },
        animationSpec = AppMotionTokens.resolveBottomSheetSlideExitSpec(uiStyle)
    ) + fadeOut(
        AppMotionTokens.resolveBottomSheetFadeExitSpec<Float>(uiStyle)
    )
}

private val LocalInsideAppModalSheetNavigationHost = androidx.compose.runtime.staticCompositionLocalOf { false }

/**
 * 暴露 [AppModalBottomSheet] 在底部呈现时是否走 Miuix 原生 `WindowBottomSheet` 宿主，
 * 避免业务侧仅靠 `AppUiStyle.MIUIX` 误判（Miuix 液态玻璃回落到 MD3 窗口宿主）。
 */
fun resolveAppModalBottomSheetUsesMiuixWindowHost(
    uiStyle: AppUiStyle,
    popupGlassEnabled: Boolean,
    sdkInt: Int = android.os.Build.VERSION.SDK_INT,
): Boolean = uiStyle == AppUiStyle.MIUIX && !(popupGlassEnabled && sdkInt >= 33)

/**
 * 把返回事件绑到弹层所在 Dialog 窗口，而不是下层路由。
 *
 * 系统侧边/预测返回落在 Dialog 自己的 NavigationEventDispatcher 上；若不重绑，
 * handler 会挂在底层 Activity/路由 dispatcher，侧滑无法关闭弹层（点 scrim 仍可关）。
 */
@Composable
fun AppModalSheetNavigationHost(
    dismissOnBackPress: Boolean,
    onDismissRequest: () -> Unit,
    backgroundBlurBehind: Boolean = false,
    blurRadius: Dp = 24.dp,
    content: @Composable (Modifier) -> Unit,
) {
    val alreadyHosted = LocalInsideAppModalSheetNavigationHost.current
    val back = remember { AppDialogBackState() }
    AppModalSheetWindowNavigationScope {
        AppDialogPredictiveBackHandler(
            state = back,
            enabled = dismissOnBackPress,
            onBackCompleted = onDismissRequest,
        )
        if (alreadyHosted) {
            content(Modifier.appDialogBackMotion(state = back) { back.progress })
        } else {
            ModalWindowBlurBehindEffect(
                enabled = backgroundBlurBehind,
                radius = blurRadius,
                progress = { 1f - back.progress },
            )
            androidx.compose.runtime.CompositionLocalProvider(
                LocalInsideAppModalSheetNavigationHost provides true,
            ) {
                Box(Modifier.fillMaxSize()) {
                    content(Modifier.appDialogBackMotion(state = back) { back.progress })
                    AppStatusPillHost()
                }
            }
        }
    }
}

@Composable
private fun AppModalSheetWindowNavigationScope(content: @Composable () -> Unit) {
    val owner = LocalView.current.findViewTreeNavigationEventDispatcherOwner()
    if (owner == null) {
        content()
    } else {
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
            content()
        }
    }
}

@Composable
private fun appModalSheetBackModifier(
    backState: NavigationEventState<*>,
    enabled: Boolean,
): Modifier {
    val reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current ||
        !LocalPredictiveBackGestureEnabled.current
    val latestEnabled = rememberUpdatedState(enabled)
    val latestReduced = rememberUpdatedState(reducedMotion)
    val backProgress = remember(backState) { Animatable(0f) }
    LaunchedEffect(backState) {
        snapshotFlow { backState.transitionState }.collectLatest { state ->
            val transition = state as? NavigationEventTransitionState.InProgress
            val active = latestEnabled.value && !latestReduced.value && transition != null &&
                transition.direction == NavigationEventTransitionState.TRANSITIONING_BACK
            if (active) {
                backProgress.snapTo(transition.latestEvent.progress.coerceIn(0f, 1f))
            } else if (backProgress.value != 0f) {
                if (latestReduced.value) {
                    backProgress.snapTo(0f)
                } else {
                    backProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                    )
                }
            }
        }
    }
    return Modifier.graphicsLayer {
        // 预测性返回：锚定底部中心轻微收窄并下沉，跟手且不触发重组。
        val progress = backProgress.value
        if (progress > 0.0001f) {
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
            scaleX = 1f - 0.05f * progress
            scaleY = 1f - 0.06f * progress
            translationY = 24.dp.toPx() * progress
        }
    }
}

/**
 * Compact windows use the theme's native sheet; wide windows use a centered dialog.
 * Material SheetState controls the Material branch only. Miuix owns its drag/exit state.
 * Hinge-safe presentation keeps the existing region host to avoid spanning a fold.
 * Controlled callers keep this composable mounted when [visible] becomes false;
 * [onDismissRequest] reports completion after native hiding finishes.
 * [useWindowPredictiveBack] opts the MD3 sheet into window-scoped navigation;
 * Miuix and adaptive dialog hosts keep their existing window gesture handling.
 */
enum class AppSheetBackdropPolicy {
    FOLLOW_THEME,
    FORCE_SHARP,
    FORCE_BLUR,
}

internal data class AppSheetBackdropSpec(
    val blurBehind: Boolean,
    val blurRadiusDp: Float,
    val useGlassPopupSurface: Boolean,
)

internal const val APP_SHEET_GLASS_BLUR_RADIUS_DP = 24f
internal const val APP_SHEET_MIUIX_SUBTLE_BLUR_RADIUS_DP = 12f

/**
 * 解析底部弹窗的底层模糊与玻璃表面策略：
 * - 开启弹窗液态玻璃（Android 13+）：MD3 与 Miuix 原生底部弹窗均叠加玻璃弹窗表面与 24dp 实时背景模糊（合集等 timed-slide 弹窗默认保持背后清晰）。
 * - 纯 Miuix 主题（未开液态玻璃，Android 12+）：底部弹窗保留克制的 12dp 底层微模糊，不改变 Miuix 原生底色与控件。
 * - 纯 MD3 主题（未开液态玻璃）：默认保持原生 MD3 无模糊实色外观。
 */
internal fun resolveAppSheetBackdropSpec(
    uiStyle: AppUiStyle,
    popupGlassEnabled: Boolean,
    sdkInt: Int,
    backgroundBlurBehind: Boolean,
    backdropPolicy: AppSheetBackdropPolicy = AppSheetBackdropPolicy.FOLLOW_THEME,
    useTimedSlideMotion: Boolean = false,
): AppSheetBackdropSpec {
    val glassCapable = popupGlassEnabled && sdkInt >= 33
    val effectiveBlurBehind = when (backdropPolicy) {
        AppSheetBackdropPolicy.FORCE_SHARP -> false
        AppSheetBackdropPolicy.FORCE_BLUR -> sdkInt >= 31
        AppSheetBackdropPolicy.FOLLOW_THEME -> when {
            backgroundBlurBehind -> sdkInt >= 31
            useTimedSlideMotion -> false
            glassCapable -> true
            uiStyle == AppUiStyle.MIUIX && sdkInt >= 31 -> true
            else -> false
        }
    }
    val blurRadiusDp = when {
        !effectiveBlurBehind -> 0f
        glassCapable -> APP_SHEET_GLASS_BLUR_RADIUS_DP
        else -> APP_SHEET_MIUIX_SUBTLE_BLUR_RADIUS_DP
    }
    return AppSheetBackdropSpec(
        blurBehind = effectiveBlurBehind,
        blurRadiusDp = blurRadiusDp,
        useGlassPopupSurface = glassCapable,
    )
}

internal fun resolveAppModalOutsideDismissAction(
    sheetGesturesEnabled: Boolean,
    onDismiss: () -> Unit,
): (() -> Unit)? = if (sheetGesturesEnabled) onDismiss else null

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
    shape: Shape? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = AppContentColors.primaryText(),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    presentationProgress: Float = 1f,
    dismissOnBackPress: Boolean = true,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    windowInsets: androidx.compose.foundation.layout.WindowInsets = androidx.compose.material3.BottomSheetDefaults.modalWindowInsets,
    presentationOverride: AppModalPresentation? = null,
    sheetSurfaceModifier: Modifier = Modifier,
    backgroundBlurBehind: Boolean = false,
    backdropPolicy: AppSheetBackdropPolicy = AppSheetBackdropPolicy.FOLLOW_THEME,
    visible: Boolean = true,
    onDismissStarted: () -> Unit = {},
    useTimedSlideMotion: Boolean = false,
    useWindowPredictiveBack: Boolean = true,
    sheetGesturesEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val sceneConfig = LocalAppThemeConfig.current
    androidx.compose.runtime.CompositionLocalProvider(
        LocalAppThemeConfig provides sceneConfig.copy(liquidGlassEnabled = sceneConfig.popupGlassEnabled),
    ) popupScene@ {
        // Controlled callers keep this host in composition while native sheets finish hiding.
        // The default remains visible; native theme geometry, material and motion are unchanged.
        var retained by remember { mutableStateOf(visible) }
        val latestDismiss by rememberUpdatedState(onDismissRequest)
        val latestDismissStarted by rememberUpdatedState(onDismissStarted)
        LaunchedEffect(visible) {
            if (visible) retained = true
        }
        val finishDismiss: () -> Unit = {
            if (retained) {
                retained = false
                latestDismiss()
            }
        }
        if (!visible && !retained) return@popupScene
        val uiStyle = LocalAppUiStyle.current
        val miuix = uiStyle == AppUiStyle.MIUIX
        val nativeMiuix = isMiuixNonGlassEnabled()
        val backdropSpec = resolveAppSheetBackdropSpec(
            uiStyle = uiStyle,
            popupGlassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled,
            sdkInt = android.os.Build.VERSION.SDK_INT,
            backgroundBlurBehind = backgroundBlurBehind,
            backdropPolicy = backdropPolicy,
            useTimedSlideMotion = useTimedSlideMotion,
        )
        val blurBehind = backdropSpec.blurBehind
        val blurRadius = backdropSpec.blurRadiusDp.dp
        val configuration = LocalConfiguration.current
        val hingeSafeRegions = LocalHingeSafeOverlayRegions.current.sheet
        val layoutSpec = remember(configuration.screenWidthDp, nativeMiuix) {
            resolveAppModalLayoutSpec(configuration.screenWidthDp, miuixNonGlass = nativeMiuix)
        }
        val centered = (presentationOverride ?: layoutSpec.presentation) == AppModalPresentation.CenteredDialog
        val resolvedColor = if (containerColor == MaterialTheme.colorScheme.surface) {
            if (miuix) MiuixBottomSheetDefaults.backgroundColor()
            else MaterialTheme.colorScheme.surfaceContainerLow
        } else containerColor
        val glassWindowMaterial = backdropSpec.useGlassPopupSurface
        val windowColor = if (glassWindowMaterial && blurBehind) {
            resolvedColor.copy(alpha = resolvedColor.alpha * if (isAppInDarkTheme()) 0.84f else 0.88f)
        } else resolvedColor

        // 播放器显式选择横屏侧栏；其他调用方的原生弹层尺寸与呈现策略保持不变。
        if (presentationOverride == AppModalPresentation.SideSheet) {
            LaunchedEffect(visible) { if (!visible) finishDismiss() }
            if (!visible) return@popupScene
            val requestOverlayDismiss: () -> Unit = {
                latestDismissStarted()
                finishDismiss()
            }
            val outsideDismiss = resolveAppModalOutsideDismissAction(sheetGesturesEnabled, requestOverlayDismiss)
            Dialog(
                onDismissRequest = { outsideDismiss?.invoke() },
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = sheetGesturesEnabled,
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false,
                ),
            ) {
                val hostSystemBars = syncModalDialogSystemBarsWithHost()
                val sideSheetInsets = WindowInsets.displayCutout
                    .union(if (hostSystemBars.statusBarsHidden) WindowInsets(0, 0, 0, 0) else WindowInsets.statusBars)
                    .union(if (hostSystemBars.navigationBarsHidden) WindowInsets(0, 0, 0, 0) else WindowInsets.navigationBars)
                AppPopupWindowHost(enableWindowMaterial = LocalAppThemeConfig.current.liquidGlassEnabled) {
                    AppModalSheetNavigationHost(
                        dismissOnBackPress = dismissOnBackPress,
                        onDismissRequest = requestOverlayDismiss,
                        backgroundBlurBehind = blurBehind,
                        blurRadius = blurRadius,
                    ) { backModifier ->
                        val panel: @Composable () -> Unit = {
                            BoxWithConstraints {
                                AppPopupSurface(
                                    type = AppPopupSurfaceType.SHEET,
                                    modifier = modifier
                                        .widthIn(max = minOf(360.dp, (configuration.screenWidthDp * 0.46f).dp, maxWidth))
                                        .fillMaxWidth()
                                        .fillMaxHeight()
                                        .then(backModifier)
                                        .pointerInput(Unit) { detectTapGestures { } },
                                    shape = shape ?: RoundedCornerShape(24.dp),
                                    containerColor = resolvedColor,
                                    contentColor = contentColor,
                                    tonalElevation = tonalElevation,
                                ) {
                                    Column(Modifier.fillMaxSize().then(sheetSurfaceModifier), content = content)
                                }
                            }
                        }
                        if (hingeSafeRegions != null) {
                            HingeSafeOverlayHost(
                                regionProvider = hingeSafeRegions,
                                modifier = Modifier.fillMaxSize().windowInsetsPadding(sideSheetInsets).imePadding().padding(8.dp),
                                alignment = Alignment.CenterEnd,
                                onDismissRequest = outsideDismiss,
                            ) { panel() }
                        } else {
                            Box(
                                Modifier.fillMaxSize().windowInsetsPadding(sideSheetInsets).imePadding().padding(8.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Box(Modifier.matchParentSize().pointerInput(outsideDismiss) {
                                    detectTapGestures { outsideDismiss?.invoke() }
                                })
                                panel()
                            }
                        }
                    }
                }
            }
            return@popupScene
        }

        // 合集显式选择整面板位移；居中及铰链安全弹窗、其他原生面板不改变过渡。
        if (useTimedSlideMotion && !centered && hingeSafeRegions == null) {
            AppTimedSlideSheet(
                visible = visible,
                onDismissStarted = { latestDismissStarted() },
                onDismissFinished = finishDismiss,
                modifier = modifier,
                shape = (shape ?: when {
                    nativeMiuix -> AppShapes.topRounded(MiuixBottomSheetDefaults.cornerRadius)
                    miuix -> RoundedCornerShape(28.dp)
                    else -> BottomSheetDefaults.ExpandedShape
                }).withGlassCorners(glassWindowMaterial),
                containerColor = windowColor,
                contentColor = contentColor,
                scrimColor = scrimColor,
                dismissOnBackPress = dismissOnBackPress,
                sheetGesturesEnabled = sheetGesturesEnabled,
                dragHandle = dragHandle,
                windowInsets = windowInsets,
                sheetSurfaceModifier = sheetSurfaceModifier,
                content = content,
            )
            return@popupScene
        }

        // 液态玻璃的 Miuix 原生 WindowBottomSheet 会先绘制自身手柄，透明色仍会被
        // 库内按 alpha 覆盖为可见色；改走单一玻璃弹窗路径，避免顶部出现两个手柄。
        if (miuix && hingeSafeRegions == null && !glassWindowMaterial) {
            val nativeRadius = if (nativeMiuix) {
                shape?.miuixWindowCornerRadius(LocalDensity.current, centered)
            } else null
            var show by remember { mutableStateOf(visible) }
            LaunchedEffect(visible) {
                // 业务收起与手势收起共用开始通知；已进入收起时不重复通知。
                if (show && !visible) latestDismissStarted()
                show = visible
            }
            val requestNativeDismiss: () -> Unit = {
                if (show) {
                    latestDismissStarted()
                    show = false
                }
            }
            val centeredBack = remember { AppDialogBackState() }
            val centeredBackModifier = Modifier.appDialogBackMotion(state = centeredBack) { centeredBack.progress }
            val body: @Composable () -> Unit = {
                syncModalDialogSystemBarsWithHost()
                AppPopupStatusPillHost(enabled = show)
                val blurMotionModifier = if (centered) {
                    AppDialogPredictiveBackHandler(
                        state = centeredBack,
                        gesturesEnabled = dismissOnBackPress && show,
                        onBackCompleted = {
                            if (show) {
                                requestNativeDismiss()
                                finishDismiss()
                            }
                        },
                    )
                    ModalWindowBlurBehindEffect(
                        enabled = blurBehind,
                        radius = blurRadius,
                        progress = { 1f - centeredBack.progress },
                    )
                    Modifier
                } else rememberSheetBlurMotionModifier(
                    enabled = blurBehind,
                    radius = blurRadius,
                    depthSpec = resolveModalSheetDepthSpec(
                        uiStyle = uiStyle,
                        liquidGlassEnabled = false,
                        presentation = layoutSpec.presentation,
                        reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current,
                        isMultiWindow = rememberModalHostInMultiWindow(),
                        enabled = LocalAppThemeConfig.current.modalSheetDepthEnabled,
                    ),
                )
                // Consume back when the caller handles it inside the sheet (e.g. reply navigation).
                // Drag/outside dismissal remains available independently of this back policy.
                if (!centered && (!dismissOnBackPress || !LocalPredictiveBackGestureEnabled.current)) {
                    NavigationBackHandler(
                        state = rememberNavigationEventState(NavigationEventInfo.None),
                        onBackCompleted = { if (dismissOnBackPress) requestNativeDismiss() },
                    )
                }
                val backdropBase = if (windowColor != Color.Unspecified && windowColor.alpha > 0f) {
                    windowColor.copy(alpha = 1f)
                } else LocalAppPopupBackdropBase.current
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalAppPopupBackdropBase provides backdropBase,
                    LocalProgressiveTopChromeActive provides false,
                    LocalImmersiveTopChromeActive provides false,
                ) {
                    com.android.purebilibili.core.ui.components.ProvideAppActionContentColor(contentColor) {
                        ProvideOuterCornerRadius(
                            radius = if (centered) {
                                AppShapes.resolveContainerCornerDp(ContainerLevel.Dialog, uiStyle, liquidGlassEnabled = false)
                            } else {
                                nativeRadius ?: AppShapes.resolveContainerCornerDp(ContainerLevel.Sheet, uiStyle, liquidGlassEnabled = false)
                            },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(blurMotionModifier)
                                    .then(sheetSurfaceModifier),
                                horizontalAlignment = Alignment.Start,
                                content = content,
                            )
                        }
                    }
                }
            }
            if (centered) {
                WindowDialog(
                    show = show,
                    modifier = modifier.then(centeredBackModifier)
                        .heightIn(max = (configuration.screenHeightDp * layoutSpec.maxHeightFraction).dp),
                    backgroundColor = windowColor,
                    maxWidth = layoutSpec.maxWidthDp.dp,
                    largeScreen = true,
                    cornerRadius = nativeRadius,
                    insideMargin = DpSize(0.dp, 0.dp),
                    onDismissRequest = resolveAppModalOutsideDismissAction(sheetGesturesEnabled, requestNativeDismiss),
                    onDismissFinished = { if (!show) finishDismiss() },
                    content = body,
                )
            } else {
                WindowBottomSheet(
                    show = show,
                    modifier = modifier,
                    backgroundColor = windowColor,
                    cornerRadius = nativeRadius ?: MiuixBottomSheetDefaults.cornerRadius,
                    insideMargin = DpSize(0.dp, 0.dp),
                    dragHandleColor = MiuixBottomSheetDefaults.dragHandleColor(),
                    allowDismiss = sheetGesturesEnabled,
                    onDismissRequest = requestNativeDismiss,
                    onDismissFinished = { if (!show) finishDismiss() },
                    content = body,
                )
            }
            return@popupScene
        }
        if (hingeSafeRegions != null || centered) {
            val hingeBottomSheet = presentationOverride == AppModalPresentation.BottomSheet
            LaunchedEffect(visible) { if (!visible) finishDismiss() }
            if (!visible) return@popupScene
            val requestOverlayDismiss: () -> Unit = {
                latestDismissStarted()
                finishDismiss()
            }
            val outsideDismiss = resolveAppModalOutsideDismissAction(sheetGesturesEnabled, requestOverlayDismiss)
            Dialog(
                onDismissRequest = { outsideDismiss?.invoke() },
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = sheetGesturesEnabled,
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false,
                ),
            ) {
                AppPopupWindowHost(enableWindowMaterial = glassWindowMaterial || blurBehind) {
                    AppModalSheetNavigationHost(
                        dismissOnBackPress = dismissOnBackPress,
                        onDismissRequest = requestOverlayDismiss,
                        backgroundBlurBehind = blurBehind,
                        blurRadius = blurRadius,
                    ) { backModifier ->
                        val surface: @Composable () -> Unit = {
                            BoxWithConstraints {
                                val surfaceModifier = modifier.then(backModifier).widthIn(max = layoutSpec.maxWidthDp.dp)
                                    .heightIn(max = minOf(maxHeight, (configuration.screenHeightDp * layoutSpec.maxHeightFraction).dp))
                                    .fillMaxWidth().pointerInput(Unit) { detectTapGestures { } }
                                val surfaceContent: @Composable () -> Unit = {
                                    Column(Modifier.then(sheetSurfaceModifier), content = content)
                                }
                                if (miuix || glassWindowMaterial) {
                                    val surfaceShape = shape ?: when {
                                        hingeBottomSheet && miuix -> AppShapes.topRounded(MiuixBottomSheetDefaults.cornerRadius)
                                        hingeBottomSheet -> BottomSheetDefaults.ExpandedShape
                                        nativeMiuix -> MiuixContainerShape(top.yukonga.miuix.kmp.layout.DialogDefaults.CornerRadius)
                                        miuix -> RoundedCornerShape(28.dp)
                                        else -> MaterialTheme.shapes.extraLarge
                                    }
                                    AppPopupSurface(
                                        type = if (hingeBottomSheet) AppPopupSurfaceType.SHEET else AppPopupSurfaceType.DIALOG,
                                        modifier = surfaceModifier,
                                        shape = surfaceShape,
                                        containerColor = resolvedColor,
                                        contentColor = contentColor,
                                        tonalElevation = if (miuix) 0.dp else tonalElevation,
                                        content = surfaceContent,
                                    )
                                } else {
                                    Surface(
                                        modifier = surfaceModifier,
                                        shape = shape ?: if (hingeBottomSheet) {
                                            BottomSheetDefaults.ExpandedShape
                                        } else MaterialTheme.shapes.extraLarge,
                                        color = resolvedColor,
                                        contentColor = contentColor,
                                        tonalElevation = tonalElevation,
                                        content = surfaceContent,
                                    )
                                }
                            }
                        }
                        if (hingeSafeRegions != null) {
                            HingeSafeOverlayHost(
                                regionProvider = hingeSafeRegions,
                                modifier = Modifier.fillMaxSize()
                                    .then(if (hingeBottomSheet) Modifier.safeDrawingPadding() else Modifier)
                                    .imePadding(),
                                alignment = if (hingeBottomSheet) Alignment.BottomCenter else Alignment.Center,
                                onDismissRequest = outsideDismiss,
                            ) { surface() }
                        } else {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .safeDrawingPadding()
                                    .imePadding()
                                    .pointerInput(outsideDismiss) {
                                        detectTapGestures { outsideDismiss?.invoke() }
                                    },
                                contentAlignment = Alignment.Center,
                            ) { surface() }
                        }
                    }
                }
            }
            return@popupScene
        }
        var wasClosing by remember { mutableStateOf(false) }
        LaunchedEffect(sheetState) {
            // Covers native scrim, swipe and predictive-back dismissal.
            snapshotFlow { sheetState.isVisible && sheetState.targetValue == SheetValue.Hidden }
                .collect { closing -> if (closing) latestDismissStarted() }
        }
        LaunchedEffect(visible) {
            if (!visible) {
                wasClosing = true
                sheetState.hide()
                if (!sheetState.isVisible) finishDismiss()
            } else if (wasClosing) {
                wasClosing = false
                sheetState.show()
            }
        }
        val windowBackState = rememberNavigationEventState(NavigationEventInfo.None)
        // 关闭全局预览时接管原生返回进度，提交仍走原生 hide，不改变拖动收起行为。
        val windowHandlesBack = useWindowPredictiveBack || !LocalPredictiveBackGestureEnabled.current
        val windowBackModifier = if (windowHandlesBack) {
            appModalSheetBackModifier(windowBackState, dismissOnBackPress)
        } else Modifier
        val dismissScope = rememberCoroutineScope()
        val materialSheetShape = (shape ?: if (miuix) {
            AppShapes.topRounded(MiuixBottomSheetDefaults.cornerRadius)
        } else {
            BottomSheetDefaults.ExpandedShape
        }).withGlassCorners(glassWindowMaterial)
        ModalBottomSheet(
            onDismissRequest = finishDismiss,
            modifier = modifier.then(windowBackModifier),
            sheetState = sheetState,
            sheetGesturesEnabled = sheetGesturesEnabled,
            // 默认保留 MD3 手势；显式启用窗口导航的入口自行接收进度，仍使用原生 hide。
            properties = ModalBottomSheetProperties(
                shouldDismissOnBackPress = dismissOnBackPress && !windowHandlesBack,
            ),
            shape = materialSheetShape,
            containerColor = if (glassWindowMaterial) Color.Transparent else windowColor,
            contentColor = contentColor,
            tonalElevation = if (glassWindowMaterial) 0.dp else tonalElevation,
            scrimColor = scrimColor,
            dragHandle = if (glassWindowMaterial) null else dragHandle,
            contentWindowInsets = { windowInsets },
        ) {
            syncModalDialogSystemBarsWithHost()
            AppPopupStatusPillHost(enabled = visible || sheetState.isVisible)
            if (windowHandlesBack) {
                // 分享入口将事件绑定到弹窗窗口，避免继承页面 dispatcher 后丢失手势进度。
                // 完成后仍走原生 hide；取消时只还原面板形变，不关闭分享或下层页面。
                AppModalSheetWindowNavigationScope {
                    NavigationBackHandler(
                        state = windowBackState,
                        isBackEnabled = dismissOnBackPress && (visible || sheetState.isVisible),
                        onBackCompleted = {
                            dismissScope.launch {
                                try {
                                    if (sheetState.isVisible) sheetState.hide()
                                } finally {
                                    finishDismiss()
                                }
                            }
                        },
                    )
                }
            }
            val blurMotionModifier = rememberSheetBlurMotionModifier(
                enabled = blurBehind,
                radius = blurRadius,
                depthSpec = resolveModalSheetDepthSpec(
                    uiStyle = uiStyle,
                    liquidGlassEnabled = glassWindowMaterial,
                    presentation = layoutSpec.presentation,
                    reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current,
                    isMultiWindow = rememberModalHostInMultiWindow(),
                    enabled = LocalAppThemeConfig.current.modalSheetDepthEnabled,
                ),
            )
            val sheetOuterCornerDp = AppShapes.resolveContainerCornerDp(
                level = ContainerLevel.Sheet,
                uiStyle = uiStyle,
                liquidGlassEnabled = glassWindowMaterial,
            )
            if (glassWindowMaterial) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalAppPopupWindowMaterialEnabled provides true,
                    LocalProgressiveTopChromeActive provides false,
                    LocalImmersiveTopChromeActive provides false,
                ) {
                    ProvideOuterCornerRadius(sheetOuterCornerDp) {
                        AppPopupSurface(
                            type = AppPopupSurfaceType.SHEET,
                            modifier = Modifier.fillMaxWidth(),
                            shape = materialSheetShape,
                            containerColor = resolvedColor,
                            contentColor = contentColor,
                            tonalElevation = tonalElevation,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(blurMotionModifier)
                                    .then(sheetSurfaceModifier),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                dragHandle?.invoke()
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    content = content,
                                )
                            }
                        }
                    }
                }
            } else {
                val backdropBase = if (windowColor != Color.Unspecified && windowColor.alpha > 0f) {
                    windowColor.copy(alpha = 1f)
                } else LocalAppPopupBackdropBase.current
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalAppPopupBackdropBase provides backdropBase,
                    LocalProgressiveTopChromeActive provides false,
                    LocalImmersiveTopChromeActive provides false,
                ) {
                    ProvideOuterCornerRadius(sheetOuterCornerDp) {
                        Column(Modifier.fillMaxWidth().then(blurMotionModifier).then(sheetSurfaceModifier), content = content)
                    }
                }
            }
        }
    }
}

data class AppBottomSheetMotion(
    val scrimEnter: EnterTransition,
    val scrimExit: ExitTransition,
    val contentEnter: EnterTransition,
    val contentExit: ExitTransition,
    val scrimEnterDurationMillis: Int,
    val scrimExitDurationMillis: Int,
    val contentEnterFadeDurationMillis: Int,
    val contentExitFadeDurationMillis: Int,
    val reducedMotion: Boolean = false,
    val dragSettleSpec: FiniteAnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 600f),
)

@Composable
fun rememberAppBottomSheetMotion(): AppBottomSheetMotion {
    val uiStyle = LocalAppUiStyle.current
    // Only custom overlay consumers use this contract. Native MD3/Miuix window
    // sheets above keep their own motion, geometry and theme defaults.
    val reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current
    return remember(uiStyle, reducedMotion) {
        val motionSpec = resolveAdaptiveBottomSheetMotionSpec(uiStyle, reducedMotion)
        AppBottomSheetMotion(
            scrimEnter = if (reducedMotion) fadeIn(tween(120)) else bottomSheetScrimEnterTransition(uiStyle),
            scrimExit = if (reducedMotion) fadeOut(tween(90)) else bottomSheetScrimExitTransition(uiStyle),
            contentEnter = if (reducedMotion) fadeIn(tween(120)) else bottomSheetContentEnterTransition(uiStyle),
            contentExit = if (reducedMotion) fadeOut(tween(90)) else bottomSheetContentExitTransition(uiStyle),
            scrimEnterDurationMillis = motionSpec.scrimEnterDurationMillis,
            scrimExitDurationMillis = motionSpec.scrimExitDurationMillis,
            contentEnterFadeDurationMillis = motionSpec.contentEnterFadeDurationMillis,
            contentExitFadeDurationMillis = motionSpec.contentExitFadeDurationMillis,
            reducedMotion = reducedMotion,
            dragSettleSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 1f, stiffness = 600f),
        )
    }
}

@Composable
fun AppBottomSheetDragHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(5.dp)
                .clip(
                    RoundedCornerShape(50).withGlassCorners(
                        LocalAppPopupWindowMaterialEnabled.current && LocalAppThemeConfig.current.liquidGlassEnabled,
                    )
                )
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
    }
}

/** Follow the native sheet motion without a second animation or frame-rate recomposition. */
@Composable
private fun rememberSheetBlurMotionModifier(
    enabled: Boolean,
    radius: Dp = 24.dp,
    trackPosition: Boolean = true,
    depthSpec: ModalSheetDepthSpec = ModalSheetDepthSpec(enabled = false, minScale = 1f, maxTranslationYDp = 0f),
): Modifier {
    val view = LocalView.current
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val progressProvider: () -> Float = {
        if (!trackPosition) 1f else {
            val layout = coordinates[0]
            if (layout == null || !layout.isAttached || layout.size.height == 0) 0f
            else {
                val top = layout.localToWindow(Offset.Zero).y
                ((view.rootView.height - top) / layout.size.height.toFloat()).coerceIn(0f, 1f)
            }
        }
    }
    val depthProgressProvider: () -> Float = {
        val layout = coordinates[0]
        if (layout == null || !layout.isAttached || layout.size.height == 0) 0f
        else {
            val windowHeight = view.rootView.height.toFloat()
            val sheetHeight = layout.size.height.toFloat()
            val visibleHeight = if (!trackPosition) sheetHeight else (windowHeight - layout.localToWindow(Offset.Zero).y)
            resolveModalSheetDepthProgress(
                visibleHeightPx = visibleHeight,
                sheetHeightPx = sheetHeight,
                windowHeightPx = windowHeight,
            )
        }
    }
    ModalWindowBackdropEffect(
        blurEnabled = enabled,
        blurRadius = radius,
        depthSpec = depthSpec,
        progress = progressProvider,
        depthProgress = depthProgressProvider,
    )
    return if (enabled || depthSpec.enabled) {
        Modifier.onGloballyPositioned { coordinates[0] = it }
    } else {
        Modifier
    }
}
