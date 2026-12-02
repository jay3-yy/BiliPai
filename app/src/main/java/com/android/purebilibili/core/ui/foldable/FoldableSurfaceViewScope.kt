package com.android.purebilibili.core.ui.foldable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 追踪当前 Activity 内容树内是否真实挂载了可见的硬件 SurfaceView / GLSurfaceView（如 HDR 直出或 Anime4K）。
 *
 * 与按路由一刀切禁用的旧方案相比：
 * - SDR 视频走 TextureView 时计数为 0，根级 AGSL 折叠磨砂可直接对实时播放的视频画面生效；
 * - HDR / Anime4K 走 SurfaceView 时计数 > 0，根级 graphicsLayer 在绘制阶段惰性让位（零根重组、零 Shader 重编），
 *   大屏非播放器侧栏可自动接管局部磨砂与 3D 视差。
 */
@Stable
internal class FoldableSurfaceViewRegistry {
    private val activeSurfaceViewCountState = mutableIntStateOf(0)

    val hasActiveSurfaceView: Boolean
        get() = activeSurfaceViewCountState.intValue > 0

    fun acquire() {
        activeSurfaceViewCountState.intValue = activeSurfaceViewCountState.intValue + 1
    }

    fun release() {
        activeSurfaceViewCountState.intValue = (activeSurfaceViewCountState.intValue - 1).coerceAtLeast(0)
    }
}

internal val LocalFoldableSurfaceViewRegistry =
    staticCompositionLocalOf<FoldableSurfaceViewRegistry?> { null }

/**
 * 在真实挂载 SurfaceView / GLSurfaceView 渲染路径的 Composable 叶子声明占位。
 */
@Composable
internal fun ReportActiveFoldableSurfaceView(active: Boolean) {
    val registry = LocalFoldableSurfaceViewRegistry.current ?: return
    DisposableEffect(registry, active) {
        if (!active) return@DisposableEffect onDispose {}
        registry.acquire()
        onDispose {
            registry.release()
        }
    }
}
