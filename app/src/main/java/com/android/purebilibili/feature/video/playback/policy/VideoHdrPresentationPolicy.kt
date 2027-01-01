package com.android.purebilibili.feature.video.playback.policy

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.os.Build
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import com.android.purebilibili.core.store.SettingsManager
import java.util.WeakHashMap

internal data class VideoHdrPresentationState(
    val isHdrContent: Boolean = false,
    /** 传递给 Window.setDesiredHdrHeadroom(Float) 的目标上限；0f 表示恢复系统默认不限制。 */
    val desiredHdrHeadroom: Float = 0f,
    /** 弹幕 RGB 亮度压制系数（0..1）；1f 表示不衰减。 */
    val danmakuBrightnessFactor: Float = 1f,
)

internal fun isHdrColorTransfer(colorTransfer: Int): Boolean =
    colorTransfer == C.COLOR_TRANSFER_ST2084 || colorTransfer == C.COLOR_TRANSFER_HLG

/**
 * 协调 HDR 视频播放时的窗口高光裕度与弹幕亮度：
 * - 控制栏展开时温和约束窗口 HDR Headroom，避免明暗反差过强；
 * - 无控制栏但有弹幕时轻压弹幕纯白亮度（不改动用户透明度偏好）并留出足够高光；
 * - 纯净沉浸观影（无控制栏且无弹幕）完全释放屏幕 HDR 峰值亮度。
 */
internal fun resolveVideoHdrPresentationState(
    isHdrContent: Boolean,
    controlsVisible: Boolean,
    danmakuVisible: Boolean,
    softenEnabled: Boolean = true,
): VideoHdrPresentationState {
    if (!isHdrContent || !softenEnabled) {
        return VideoHdrPresentationState(
            isHdrContent = isHdrContent,
            desiredHdrHeadroom = 0f,
            danmakuBrightnessFactor = 1f,
        )
    }
    return when {
        controlsVisible && danmakuVisible -> VideoHdrPresentationState(
            isHdrContent = true,
            desiredHdrHeadroom = 1.6f,
            danmakuBrightnessFactor = 0.78f,
        )
        controlsVisible -> VideoHdrPresentationState(
            isHdrContent = true,
            desiredHdrHeadroom = 1.8f,
            danmakuBrightnessFactor = 1f,
        )
        danmakuVisible -> VideoHdrPresentationState(
            isHdrContent = true,
            desiredHdrHeadroom = 2.5f,
            danmakuBrightnessFactor = 0.78f,
        )
        else -> VideoHdrPresentationState(
            isHdrContent = true,
            desiredHdrHeadroom = 0f,
            danmakuBrightnessFactor = 1f,
        )
    }
}

/** 构造仅衰减 RGB 亮度、保持 Alpha 透明度不变的硬件合成滤镜。 */
internal fun createDanmakuBrightnessRenderEffect(
    brightnessFactor: Float,
): androidx.compose.ui.graphics.RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val clamped = brightnessFactor.coerceIn(0.4f, 1f)
    if (clamped >= 0.999f) return null
    val matrix = ColorMatrix().apply {
        setScale(clamped, clamped, clamped, 1f)
    }
    return RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix)).asComposeRenderEffect()
}

internal fun createPlatformDanmakuBrightnessRenderEffect(
    brightnessFactor: Float,
): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val clamped = brightnessFactor.coerceIn(0.4f, 1f)
    if (clamped >= 0.999f) return null
    val matrix = ColorMatrix().apply {
        setScale(clamped, clamped, clamped, 1f)
    }
    return RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix))
}

/**
 * 追踪每个窗口当前活跃的 HDR Headroom 持有者，仅在主线程调用。
 * 防止分页切换或导航转场重叠期间，旧页面 onDispose 把新页面刚设置的 headroom 误清零。
 */
internal class WindowHdrHeadroomCoordinator<W : Any> {
    private val activeOwners = WeakHashMap<W, Any>()

    fun apply(
        window: W,
        owner: Any,
        headroom: Float,
        writeHeadroom: (W, Float) -> Unit,
    ) {
        activeOwners[window] = owner
        writeHeadroom(window, headroom)
    }

    fun release(
        window: W,
        owner: Any,
        writeHeadroom: (W, Float) -> Unit,
    ) {
        if (activeOwners[window] === owner) {
            activeOwners.remove(window)
            writeHeadroom(window, 0f)
        }
    }
}

private val windowHdrHeadroomCoordinator = WindowHdrHeadroomCoordinator<Window>()

/**
 * 独立派生弹幕亮度系数，避免控制栏显隐仅改变 desiredHdrHeadroom 时牵连外层 Composable 重组。
 */
@Composable
internal fun rememberHdrDanmakuBrightnessFactor(
    hdrPresentation: State<VideoHdrPresentationState>,
): State<Float> = remember(hdrPresentation) {
    derivedStateOf(structuralEqualityPolicy()) {
        hdrPresentation.value.danmakuBrightnessFactor
    }
}

/**
 * 统一协调各播放器页面（普通视频、番剧、竖屏连播、直播）的 HDR 窗口高光裕度与弹幕压亮状态。
 *
 * [active] 用于分页播放器（如竖屏连播）隔离非当前页，避免预加载页覆盖或退出时误清当前活跃页的 headroom。
 */
@Composable
internal fun rememberVideoHdrPresentationEffect(
    requiresHdrSurface: Boolean,
    controlsVisible: () -> Boolean,
    shouldShowDanmakuLayer: Boolean,
    active: Boolean = true,
): State<VideoHdrPresentationState> {
    val context = LocalContext.current
    val softenEnabled by remember(context) {
        SettingsManager.getHdrSofteningEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val latestControlsVisible by rememberUpdatedState(controlsVisible)
    val hdrPresentation = remember(requiresHdrSurface, shouldShowDanmakuLayer, softenEnabled) {
        derivedStateOf(structuralEqualityPolicy()) {
            resolveVideoHdrPresentationState(
                isHdrContent = requiresHdrSurface,
                controlsVisible = requiresHdrSurface && latestControlsVisible(),
                danmakuVisible = shouldShowDanmakuLayer,
                softenEnabled = softenEnabled,
            )
        }
    }
    val ownerToken = remember { Any() }
    val hdrHostActivity = LocalActivity.current
    LaunchedEffect(hdrHostActivity, hdrPresentation, active) {
        if (!active) return@LaunchedEffect
        val activity = hdrHostActivity ?: return@LaunchedEffect
        com.android.purebilibili.core.util.MediaUtils.updateActiveDisplayHdrTypes(activity)
        val window = activity.window ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            snapshotFlow { hdrPresentation.value.desiredHdrHeadroom }.collect { headroom ->
                windowHdrHeadroomCoordinator.apply(window, ownerToken, headroom) { targetWindow, value ->
                    targetWindow.desiredHdrHeadroom = value
                }
            }
        }
    }
    DisposableEffect(hdrHostActivity, active) {
        onDispose {
            if (!active) return@onDispose
            val window = hdrHostActivity?.window
            if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                windowHdrHeadroomCoordinator.release(window, ownerToken) { targetWindow, value ->
                    targetWindow.desiredHdrHeadroom = value
                }
            }
        }
    }
    return hdrPresentation
}
