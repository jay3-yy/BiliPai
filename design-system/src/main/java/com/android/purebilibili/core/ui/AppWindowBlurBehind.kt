package com.android.purebilibili.core.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.graphics.Outline
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.RoundedCorner
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.android.purebilibili.core.theme.AppUiStyle
import kotlin.math.abs
import kotlin.math.roundToInt

/** 底部弹窗景深退让规格：按三材质隔离，MD3 非玻璃严格保持静态无缩放。 */
data class ModalSheetDepthSpec(
    val enabled: Boolean,
    val minScale: Float,
    val maxTranslationYDp: Float,
)

fun resolveModalSheetDepthSpec(
    uiStyle: AppUiStyle,
    liquidGlassEnabled: Boolean,
    presentation: AppModalPresentation,
    reducedMotion: Boolean,
    isMultiWindow: Boolean = false,
    enabled: Boolean = true,
): ModalSheetDepthSpec {
    if (!enabled || presentation != AppModalPresentation.BottomSheet || reducedMotion || isMultiWindow) {
        return ModalSheetDepthSpec(enabled = false, minScale = 1f, maxTranslationYDp = 0f)
    }
    return when {
        liquidGlassEnabled -> ModalSheetDepthSpec(
            enabled = true,
            minScale = 0.945f,
            maxTranslationYDp = 8f,
        )
        uiStyle == AppUiStyle.MIUIX -> ModalSheetDepthSpec(
            enabled = true,
            minScale = 0.96f,
            maxTranslationYDp = 6f,
        )
        else -> ModalSheetDepthSpec(
            enabled = false,
            minScale = 1f,
            maxTranslationYDp = 0f,
        )
    }
}

/**
 * 按弹窗实际占比门控底层景深收缩：
 * 收藏夹、分享、操作菜单等中低高度弹窗（占屏 < 68%）不收缩底层页面，避免四周黑边干扰；
 * 仅近似全屏的翻页型弹窗（>= 68%，至 82% 平滑过渡至满额）驱动底层景深微缩。
 */
fun resolveModalSheetDepthProgress(
    visibleHeightPx: Float,
    sheetHeightPx: Float,
    windowHeightPx: Float,
): Float {
    if (!visibleHeightPx.isFinite() || !sheetHeightPx.isFinite() || !windowHeightPx.isFinite()) return 0f
    if (sheetHeightPx <= 0f || windowHeightPx <= 0f || visibleHeightPx <= 0f) return 0f
    val coverage = sheetHeightPx / windowHeightPx
    if (coverage < 0.68f) return 0f
    val tallRamp = ((coverage - 0.68f) / 0.14f).coerceIn(0f, 1f)
    val openFraction = (visibleHeightPx / sheetHeightPx).coerceIn(0f, 1f)
    return (openFraction * tallRamp).coerceIn(0f, 1f)
}

/** 响应配置变更的当前宿主 Activity 多窗状态，供弹窗景深策略动态隔离分屏/自由窗口。 */
@Composable
internal fun rememberModalHostInMultiWindow(): Boolean {
    LocalConfiguration.current
    val view = LocalView.current
    return findModalActivity(view.context)?.isInMultiWindowMode == true
}

/**
 * 合并弹窗背后的实时 RenderEffect 模糊与底层窗口景深退让为单一 `OnPreDrawListener`：
 * - 稳态（进度与内容尺寸未变化）直接短路，避免弹窗内滚动列表每帧空转与重复分配；
 * - 底层 `contentView` 尺寸或配置变化时同步刷新硬件圆角与锚点，退出时通过 `resetPivot()` 完整还原。
 */
@Composable
internal fun ModalWindowBackdropEffect(
    blurEnabled: Boolean,
    blurRadius: Dp = 24.dp,
    depthSpec: ModalSheetDepthSpec,
    progress: () -> Float = { 1f },
    depthProgress: () -> Float = progress,
) {
    val effectiveBlur = blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val effectiveDepth = depthSpec.enabled
    if (!effectiveBlur && !effectiveDepth) return
    val view = LocalView.current
    val density = LocalDensity.current
    val latestProgress by rememberUpdatedState(progress)
    val latestDepthProgress by rememberUpdatedState(depthProgress)
    // 不把 configuration 放入 key，避免软键盘升降或小配置变动触发 dispose->restore->reacquire 引起 1 帧景深回弹闪烁；
    // 尺寸与圆角在 syncBackdrop 内检测 width/height 变更后就地刷新。
    DisposableEffect(view, effectiveBlur, blurRadius, depthSpec, density) {
        val activity = findModalActivity(view.context)
        val contentView = activity?.findViewById<View>(android.R.id.content)
        val decorView = activity?.window?.decorView
        // 播放页存在可见 SurfaceView（视频/弹幕独立图层）时不做底层缩放与圆角裁切，避免 SurfaceFlinger 合成脱节。
        val allowDepth = effectiveDepth && activity != null && !activity.isInMultiWindowMode &&
            contentView != null && !hasVisibleSurfaceView(contentView)
        val allowContentBlur = effectiveBlur && contentView != null
        if (allowContentBlur || allowDepth) {
            val targetView = requireNotNull(contentView)
            val owner = Any()
            val maxRadiusPx = if (allowContentBlur) with(density) { blurRadius.toPx() } else 0f
            val maxTranslationPx = if (allowDepth) with(density) { depthSpec.maxTranslationYDp.dp.toPx() } else 0f
            val fallbackCornerPx = with(density) { 16.dp.toPx() }
            var lastBlurFraction = Float.NaN
            var lastDepthFraction = Float.NaN
            var lastWidth = -1
            var lastHeight = -1
            var cachedCornerRadiusPx = resolveDeviceTopCornerRadiusPx(targetView, fallbackCornerPx)

            fun syncBackdrop() {
                val blurFraction = if (allowContentBlur) {
                    latestProgress().let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
                } else 0f
                val depthFraction = if (allowDepth) {
                    latestDepthProgress().let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
                } else 0f
                val width = targetView.width
                val height = targetView.height
                val sizeChanged = width != lastWidth || height != lastHeight
                val blurStable = !allowContentBlur || (!lastBlurFraction.isNaN() && abs(lastBlurFraction - blurFraction) < 0.0005f)
                val depthStable = !allowDepth || (!lastDepthFraction.isNaN() && abs(lastDepthFraction - depthFraction) < 0.0005f)
                if (!sizeChanged && blurStable && depthStable) {
                    return
                }
                lastBlurFraction = blurFraction
                lastDepthFraction = depthFraction
                if (sizeChanged) {
                    lastWidth = width
                    lastHeight = height
                    if (allowDepth) {
                        cachedCornerRadiusPx = resolveDeviceTopCornerRadiusPx(targetView, fallbackCornerPx)
                    }
                }
                if (allowContentBlur) {
                    ModalContentBlur.acquire(targetView, owner, maxRadiusPx * blurFraction)
                }
                if (allowDepth) {
                    ModalContentDepth.acquire(
                        view = targetView,
                        decorView = decorView,
                        owner = owner,
                        sample = ModalDepthSample(
                            fraction = depthFraction,
                            minScale = depthSpec.minScale,
                            maxTranslationPx = maxTranslationPx,
                            cornerRadiusPx = cachedCornerRadiusPx,
                        ),
                    )
                }
            }

            syncBackdrop()
            val observer = view.viewTreeObserver
            val listener = ViewTreeObserver.OnPreDrawListener { syncBackdrop(); true }
            observer.addOnPreDrawListener(listener)
            return@DisposableEffect onDispose {
                if (observer.isAlive) observer.removeOnPreDrawListener(listener)
                else view.viewTreeObserver.removeOnPreDrawListener(listener)
                if (allowContentBlur) ModalContentBlur.release(targetView, owner)
                if (allowDepth) ModalContentDepth.release(targetView, owner)
            }
        }

        // 无 Activity contentView 时的跨窗模糊降级：仅在系统跨窗模糊可用性变更时更新一次窗口属性，
        // 绝不在 OnPreDrawListener 内逐帧触发 WindowManagerService relayoutWindow IPC。
        val window = ((view.parent as? DialogWindowProvider) ?: (view as? DialogWindowProvider))?.window
        if (!effectiveBlur || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || window == null) {
            return@DisposableEffect onDispose { }
        }
        val windowManager = window.windowManager
        val originalFlags = window.attributes.flags
        val originalRadius = window.attributes.blurBehindRadius
        val blurRadiusPx = with(density) { blurRadius.roundToPx() }
        var appliedRadius = -1
        val listener = java.util.function.Consumer<Boolean> { available ->
            val currentRadius = if (available) blurRadiusPx else 0
            if (appliedRadius == currentRadius) return@Consumer
            appliedRadius = currentRadius
            window.attributes = window.attributes.also { attrs ->
                attrs.flags = if (currentRadius > 0) {
                    attrs.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                } else {
                    attrs.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
                }
                attrs.blurBehindRadius = currentRadius
            }
        }
        windowManager.addCrossWindowBlurEnabledListener(view.context.mainExecutor, listener)
        onDispose {
            windowManager.removeCrossWindowBlurEnabledListener(listener)
            window.attributes = window.attributes.also { attrs ->
                attrs.flags = (attrs.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()) or
                    (originalFlags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                attrs.blurBehindRadius = originalRadius
            }
        }
    }
}

/**
 * 紧凑竖屏单窗 BottomSheet 底层窗口景深退让效果：
 * 在绘制前按实时拖动进度驱动底层 Activity 内容层微缩、微沉与顶角硬件同心圆角，零重组。
 */
@Composable
fun ModalWindowDepthEffect(
    spec: ModalSheetDepthSpec,
    progress: () -> Float,
) {
    ModalWindowBackdropEffect(
        blurEnabled = false,
        depthSpec = spec,
        progress = progress,
    )
}

private fun resolveDeviceTopCornerRadiusPx(view: View, fallbackPx: Float): Float {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val insets = view.rootWindowInsets
        val topLeft = insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
        val topRight = insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0
        val hwRadius = maxOf(topLeft, topRight)
        if (hwRadius > 0) return hwRadius.toFloat()
    }
    return fallbackPx
}

/**
 * 对弹窗背后的 Activity 内容层应用实时 RenderEffect（API 31+）。
 * 弹窗保留独立的原生窗口，不被一起模糊；不依赖系统跨窗口模糊开关。
 * 嵌套弹窗按拥有者计数，最后一个弹窗退出才恢复内容层。
 */
@Composable
fun ModalWindowBlurBehindEffect(
    enabled: Boolean = true,
    radius: Dp = 24.dp,
    progress: () -> Float = { 1f },
) {
    ModalWindowBackdropEffect(
        blurEnabled = enabled,
        blurRadius = radius,
        depthSpec = ModalSheetDepthSpec(enabled = false, minScale = 1f, maxTranslationYDp = 0f),
        progress = progress,
    )
}

private fun hasVisibleSurfaceView(view: View): Boolean {
    if (view.visibility != View.VISIBLE) return false
    if (view is SurfaceView) return true
    if (view is ViewGroup) {
        for (index in 0 until view.childCount) {
            if (hasVisibleSurfaceView(view.getChildAt(index))) return true
        }
    }
    return false
}

internal data class ModalHostSystemBarState(
    val statusBarsHidden: Boolean = false,
    val navigationBarsHidden: Boolean = false,
    val lightStatusBars: Boolean = false,
    val lightNavigationBars: Boolean = false,
)

/**
 * 将宿主 Activity 窗口当前的系统栏可见性与图标深浅同步到弹窗 Dialog 窗口，
 * 避免全屏或隐藏状态栏页面弹出弹层时短暂拉出系统栏并造成顶部组件与弹层下跳。
 */
@Composable
internal fun syncModalDialogSystemBarsWithHost(): ModalHostSystemBarState {
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val hostWindow = remember(view) { findModalActivity(view.context)?.window }
    val hostState = remember(view, hostWindow, configuration) {
        readHostSystemBarState(hostWindow)
    }
    DisposableEffect(view, hostWindow, hostState) {
        val dialogWindow = findDialogWindow(view)
        if (dialogWindow != null && dialogWindow !== hostWindow) {
            applyHostSystemBarState(dialogWindow, hostState)
        }
        onDispose { }
    }
    return hostState
}

@Suppress("DEPRECATION")
private fun readHostSystemBarState(hostWindow: Window?): ModalHostSystemBarState {
    if (hostWindow == null) return ModalHostSystemBarState()
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val insets = hostWindow.decorView.rootWindowInsets
        val appearance = hostWindow.insetsController?.systemBarsAppearance ?: 0
        ModalHostSystemBarState(
            statusBarsHidden = insets?.isVisible(WindowInsets.Type.statusBars()) == false,
            navigationBarsHidden = insets?.isVisible(WindowInsets.Type.navigationBars()) == false,
            lightStatusBars = (appearance and WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS) != 0,
            lightNavigationBars = (appearance and WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS) != 0,
        )
    } else {
        val flags = hostWindow.decorView.systemUiVisibility
        ModalHostSystemBarState(
            statusBarsHidden = (flags and View.SYSTEM_UI_FLAG_FULLSCREEN) != 0,
            navigationBarsHidden = (flags and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION) != 0,
            lightStatusBars = (flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR) != 0,
            lightNavigationBars = (flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR) != 0,
        )
    }
}

@Suppress("DEPRECATION")
private fun applyHostSystemBarState(dialogWindow: Window, state: ModalHostSystemBarState) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        dialogWindow.setDecorFitsSystemWindows(false)
        val controller = dialogWindow.insetsController ?: return
        var appearance = 0
        if (state.lightStatusBars) appearance = appearance or WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
        if (state.lightNavigationBars) appearance = appearance or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        controller.setSystemBarsAppearance(appearance, mask)
        if (state.statusBarsHidden || state.navigationBarsHidden) {
            controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            when {
                state.statusBarsHidden && state.navigationBarsHidden ->
                    controller.hide(WindowInsets.Type.systemBars())
                state.statusBarsHidden ->
                    controller.hide(WindowInsets.Type.statusBars())
                else ->
                    controller.hide(WindowInsets.Type.navigationBars())
            }
        }
    } else {
        var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        if (state.lightStatusBars) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        if (state.lightNavigationBars) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        if (state.statusBarsHidden) flags = flags or View.SYSTEM_UI_FLAG_FULLSCREEN
        if (state.navigationBarsHidden) {
            flags = flags or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
        if (state.statusBarsHidden || state.navigationBarsHidden) {
            flags = flags or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }
        dialogWindow.decorView.systemUiVisibility = flags
    }
}

private fun findDialogWindow(view: View): android.view.Window? {
    var current: android.view.ViewParent? = view as? android.view.ViewParent ?: view.parent
    while (current != null) {
        if (current is DialogWindowProvider) return current.window
        current = current.parent
    }
    return (view as? DialogWindowProvider)?.window
}

private fun findModalActivity(context: Context): Activity? {
    var current = context
    while (current is ContextWrapper) {
        if (current is Activity) return current
        val base = current.baseContext
        if (base === current) return null
        current = base
    }
    return current as? Activity
}

/** All callers run on the UI thread through DisposableEffect. */
private object ModalContentBlur {
    private val owners = java.util.WeakHashMap<View, MutableMap<Any, Float>>()
    private val appliedRadii = java.util.WeakHashMap<View, Float>()

    fun acquire(view: View, owner: Any, radius: Float) {
        owners.getOrPut(view) { mutableMapOf() }[owner] = radius
        update(view)
    }

    fun release(view: View, owner: Any) {
        owners[view]?.remove(owner)
        update(view)
        if (owners[view].isNullOrEmpty()) {
            owners.remove(view)
            appliedRadii.remove(view)
        }
    }

    private fun update(view: View) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val rawRadius = owners[view]?.values?.maxOrNull() ?: 0f
        // 按整像素量化半径，避免弹窗拖动/弹簧尾段因亚像素浮点变化每帧重建 RenderEffect。
        val radius = if (rawRadius <= 0.5f) 0f else kotlin.math.round(rawRadius)
        if (appliedRadii[view] == radius) return
        appliedRadii[view] = radius
        view.setRenderEffect(
            if (radius > 0f) RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
            else null
        )
    }
}

private data class ModalDepthSample(
    val fraction: Float,
    val minScale: Float,
    val maxTranslationPx: Float,
    val cornerRadiusPx: Float,
)

private class SavedDepthViewState(
    val outlineProvider: ViewOutlineProvider?,
    val clipToOutline: Boolean,
    val originalPivotX: Float,
    val originalPivotY: Float,
    val decorView: View?,
    val originalDecorBackground: Drawable?,
    var appliedSample: ModalDepthSample? = null,
    var appliedWidth: Int = -1,
    var appliedHeight: Int = -1,
    var appliedRadiusPx: Int = -1,
    val outlineHolder: FloatArray = floatArrayOf(0f),
)

/** All callers run on the UI thread through DisposableEffect / OnPreDrawListener. */
private object ModalContentDepth {
    private val owners = java.util.WeakHashMap<View, MutableMap<Any, ModalDepthSample>>()
    private val savedStates = java.util.WeakHashMap<View, SavedDepthViewState>()

    fun acquire(view: View, decorView: View?, owner: Any, sample: ModalDepthSample) {
        owners.getOrPut(view) { mutableMapOf() }[owner] = sample
        update(view, decorView)
    }

    fun release(view: View, owner: Any) {
        owners[view]?.remove(owner)
        update(view, savedStates[view]?.decorView)
        if (owners[view].isNullOrEmpty()) {
            owners.remove(view)
            restore(view)
        }
    }

    private fun update(view: View, decorView: View?) {
        val dominant = owners[view]?.values?.maxByOrNull { it.fraction }
        val fraction = dominant?.fraction ?: 0f
        if (dominant == null || fraction <= 0.001f) {
            restore(view)
            return
        }
        val state = savedStates.getOrPut(view) {
            val saved = SavedDepthViewState(
                outlineProvider = view.outlineProvider,
                clipToOutline = view.clipToOutline,
                originalPivotX = view.pivotX,
                originalPivotY = view.pivotY,
                decorView = decorView,
                originalDecorBackground = decorView?.background,
            )
            // 浅色主题的 windowBackground 为纯白；底层退让期间切换为纯黑景深底色，退出时还原原背景。
            decorView?.setBackgroundColor(AndroidColor.BLACK)
            view.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(target: View, outline: Outline) {
                    val radius = saved.outlineHolder[0]
                    if (radius > 0.5f) {
                        // 将底边向下延伸一个半径，只对顶角应用硬件同心圆角裁切，保持凸 RoundRect 硬件加速。
                        outline.setRoundRect(
                            0,
                            0,
                            target.width,
                            target.height + radius.roundToInt(),
                            radius,
                        )
                    } else {
                        outline.setRect(0, 0, target.width, target.height)
                    }
                }
            }
            saved
        }
        val prev = state.appliedSample
        val width = view.width
        val height = view.height
        val unchanged = prev != null &&
            state.appliedWidth == width &&
            state.appliedHeight == height &&
            abs(prev.fraction - dominant.fraction) < 0.0005f &&
            prev.minScale == dominant.minScale &&
            prev.maxTranslationPx == dominant.maxTranslationPx &&
            prev.cornerRadiusPx == dominant.cornerRadiusPx
        if (unchanged) return
        state.appliedSample = dominant
        state.appliedWidth = width
        state.appliedHeight = height

        val scale = 1f - (1f - dominant.minScale) * fraction
        view.pivotX = width * 0.5f
        view.pivotY = height * 0.12f
        view.scaleX = scale
        view.scaleY = scale
        view.translationY = dominant.maxTranslationPx * fraction
        val radiusPx = (dominant.cornerRadiusPx * fraction).roundToInt()
        if (state.appliedRadiusPx != radiusPx) {
            state.appliedRadiusPx = radiusPx
            state.outlineHolder[0] = radiusPx.toFloat()
            view.clipToOutline = radiusPx > 0
            view.invalidateOutline()
        }
    }

    private fun restore(view: View) {
        val saved = savedStates.remove(view) ?: return
        view.scaleX = 1f
        view.scaleY = 1f
        view.translationY = 0f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            view.resetPivot()
        } else {
            view.pivotX = saved.originalPivotX
            view.pivotY = saved.originalPivotY
        }
        view.outlineProvider = saved.outlineProvider
        view.clipToOutline = saved.clipToOutline
        view.invalidateOutline()
        saved.decorView?.background = saved.originalDecorBackground
    }
}
