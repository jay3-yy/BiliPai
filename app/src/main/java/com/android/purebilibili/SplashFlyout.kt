package com.android.purebilibili

import android.animation.ValueAnimator
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreenViewProvider
import com.android.purebilibili.core.util.Logger

private const val TAG = "SplashFlyout"

internal fun Context.exitSplash(
    provider: SplashScreenViewProvider,
    animate: Boolean,
    iconResId: Int,
    onBackgroundFade: () -> Unit,
    onRemoved: () -> Unit,
) {
    var finished = false
    fun finish() {
        if (finished) return
        finished = true
        try {
            provider.remove()
        } catch (error: RuntimeException) {
            Logger.w(TAG, "Unable to remove system splash", error)
            provider.view.visibility = View.GONE
        } finally {
            onRemoved()
        }
    }
    if (!animate) return finish()
    try {
        startSplashCrossFade(provider, iconResId, onBackgroundFade, ::finish)
    } catch (error: RuntimeException) {
        Logger.w(TAG, "Splash setup failed", error)
        finish()
    }
}

/**
 * 开屏退场「音浪跳字」第 1 阶段：
 * 系统开屏窗口整体快速淡出（仅修改 View.alpha），下方同底色的 Compose 全屏开屏层已经就绪，
 * 因此视觉上只有一次开屏；不移动图标、不创建图层、不做模糊，逐帧零分配。
 */
private fun Context.startSplashCrossFade(
    provider: SplashScreenViewProvider,
    iconResId: Int,
    onBackgroundFade: () -> Unit,
    finish: () -> Unit,
) {
    val splashView = provider.view
    val targetType = resolveSplashFlyoutTargetType(
        hasSystemIcon = provider.iconView != null,
        hasFallbackIcon = iconResId != 0,
    )
    val durationMs = splashSystemFadeDurationMs()
    Logger.d(TAG, "Splash exit crossfade: target=$targetType, duration=${durationMs}ms")

    var notified = false
    val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = durationMs
        interpolator = LinearInterpolator()
        addUpdateListener { animation ->
            if (!notified) {
                notified = true
                onBackgroundFade()
            }
            splashView.alpha = 1f - animation.animatedFraction
        }
    }
    // 首次绘制前窗口也可能被移除，此时 doOnPreDraw 不会再运行。
    val mainHandler = Handler(Looper.getMainLooper())
    val detachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = Unit
        override fun onViewDetachedFromWindow(v: View) {
            v.removeOnAttachStateChangeListener(this)
            animator.cancel()
            mainHandler.post { finish() }
        }
    }
    fun complete() {
        splashView.removeOnAttachStateChangeListener(detachListener)
        finish()
    }
    fun start() {
        try {
            animator.start()
        } catch (error: RuntimeException) {
            Logger.w(TAG, "Splash animation failed to start", error)
            mainHandler.post { complete() }
        }
    }
    if (!splashView.isAttachedToWindow) return finish()
    splashView.addOnAttachStateChangeListener(detachListener)
    animator.doOnEnd {
        mainHandler.post { complete() }
    }
    // 等一帧让 Compose 全屏开屏层的纯色底完成绘制，再开始淡出系统开屏，避免中间闪一帧透明。
    splashView.post { start() }
}
