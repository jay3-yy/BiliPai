package com.android.purebilibili

import android.animation.ValueAnimator
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreenViewProvider
import com.android.purebilibili.core.util.Logger

private const val TAG = "SplashFlyout"

internal fun Context.exitSplash(
    provider: SplashScreenViewProvider,
    animate: Boolean,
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
        startSplashFlyout(provider, onBackgroundFade, ::finish)
    } catch (error: RuntimeException) {
        Logger.w(TAG, "Splash exit animation failed", error)
        finish()
    }
}

private fun Context.startSplashFlyout(
    provider: SplashScreenViewProvider,
    onBackgroundFade: () -> Unit,
    finish: () -> Unit,
) {
    val splashView = provider.view
    if (!splashView.isAttachedToWindow) return finish()

    val systemIconView = runCatching { provider.iconView }.getOrNull()
    val density = resources.displayMetrics.density
    val hasDrawable = when (systemIconView) {
        null -> false
        is ImageView -> systemIconView.drawable != null
        else -> true
    }
    val animateIcon = systemIconView != null &&
        hasDrawable &&
        canAnimateSplashIcon(systemIconView.width, systemIconView.height, density)
    val targetType = resolveSplashFlyoutTargetType(hasSystemIcon = animateIcon)
    Logger.d(TAG, "Splash exit target=$targetType")

    val baseScaleX = systemIconView?.scaleX ?: 1f
    val baseScaleY = systemIconView?.scaleY ?: 1f
    val initialIconAlpha = systemIconView?.alpha ?: 1f
    var fadeStarted = false

    val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = splashExitDurationMs()
        interpolator = LinearInterpolator()
        addUpdateListener { animation ->
            val progress = animation.animatedFraction
            if (animateIcon && systemIconView != null) {
                val scale = splashFlightScale(progress)
                systemIconView.scaleX = baseScaleX * scale
                systemIconView.scaleY = baseScaleY * scale
                systemIconView.alpha = initialIconAlpha * splashExitIconAlpha(progress)
            }
            splashView.alpha = splashExitBackgroundAlpha(progress)
            if (!fadeStarted && splashView.alpha < 1f) {
                fadeStarted = true
                onBackgroundFade()
            }
        }
    }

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

    splashView.addOnAttachStateChangeListener(detachListener)
    animator.doOnEnd {
        mainHandler.post { complete() }
    }
    try {
        animator.start()
    } catch (error: RuntimeException) {
        Logger.w(TAG, "Splash animation failed to start", error)
        mainHandler.post { complete() }
    }
}
