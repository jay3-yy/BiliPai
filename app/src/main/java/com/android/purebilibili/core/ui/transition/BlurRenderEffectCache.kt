package com.android.purebilibili.core.ui.transition

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

import kotlin.math.roundToInt

/**
 * 图层回调在 UI 线程使用。按量化像素半径缓存效果，避免手势往返或动画步进时
 * 重复创建 Android/Compose 效果对象；不存动画进度，也不写入 Snapshot 状态。
 */
internal class BlurRenderEffectCache {
    private val effects = HashMap<Int, ComposeRenderEffect>(16)

    fun resolve(blurRadiusPx: Float, unbounded: Boolean = false): ComposeRenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            !blurRadiusPx.isFinite() || blurRadiusPx <= 0.01f
        ) {
            return null
        }
        val quantized = blurRadiusPx.roundToInt().coerceAtLeast(1)
        val cacheKey = if (unbounded) -quantized else quantized
        val tileMode = if (unbounded) Shader.TileMode.DECAL else Shader.TileMode.CLAMP
        if (quantized > MAX_CACHED_BLUR_RADIUS_PX) {
            val radius = quantized.toFloat()
            return RenderEffect.createBlurEffect(radius, radius, tileMode).asComposeRenderEffect()
        }
        return effects.getOrPut(cacheKey) {
            val radius = quantized.toFloat()
            RenderEffect.createBlurEffect(
                radius,
                radius,
                tileMode,
            ).asComposeRenderEffect()
        }
    }

    fun clear() {
        effects.clear()
    }

    companion object {
        private const val MAX_CACHED_BLUR_RADIUS_PX = 200
        private val shared = BlurRenderEffectCache()

        /** UI 线程共享缓存，供歌词逐行景深、手势滚动数字与低分辨背景模糊复用。 */
        fun resolveShared(blurRadiusPx: Float, unbounded: Boolean = false): ComposeRenderEffect? =
            shared.resolve(blurRadiusPx = blurRadiusPx, unbounded = unbounded)
    }
}
