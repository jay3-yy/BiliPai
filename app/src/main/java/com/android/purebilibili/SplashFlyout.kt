package com.android.purebilibili

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Outline
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.annotation.RequiresApi
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreenViewProvider
import androidx.core.view.doOnPreDraw
import com.android.purebilibili.core.ui.performance.AppRuntimeVisualGuardTracker
import com.android.purebilibili.core.util.Logger
import kotlin.math.roundToInt

private const val TAG = "SplashFlyout"

private fun applySplashFlyoutRoundedClip(view: View) {
    view.outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            val sizePx = minOf(view.width, view.height)
            outline.setRoundRect(
                0,
                0,
                view.width,
                view.height,
                splashFlyoutCornerRadiusPx(sizePx)
            )
        }
    }
    view.clipToOutline = true
    view.invalidateOutline()
}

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
        startSplashFlyout(provider, iconResId, onBackgroundFade, ::finish)
    } catch (error: RuntimeException) {
        Logger.w(TAG, "Splash setup failed", error)
        finish()
    }
}

private fun Context.startSplashFlyout(
    provider: SplashScreenViewProvider,
    iconResId: Int,
    onBackgroundFade: () -> Unit,
    finish: () -> Unit,
) {
    val splashView = provider.view
    val systemIconView = provider.iconView
    val frameContainer = splashView as? FrameLayout
        ?: error("Splash root is not a FrameLayout")
    val systemIconDrawable = (systemIconView as? ImageView)?.drawable
    val density = resources.displayMetrics.density
    val useSystemIcon = systemIconDrawable != null && systemIconView.parent === frameContainer &&
        hasSplashFlyoutIconSize(systemIconView.width, systemIconView.height, density)
    val targetSizePx = resolveSplashFlyoutTargetSizePx(
        systemIconWidthPx = systemIconView.width,
        systemIconHeightPx = systemIconView.height,
        density = density,
    )
    val blurPaddingPx = splashFlyoutBlurPaddingPx(targetSizePx)
    frameContainer.clipChildren = false
    frameContainer.clipToPadding = false
    val rootLocation = IntArray(2).also(splashView::getLocationInWindow)
    val iconLocation = IntArray(2).also(systemIconView::getLocationInWindow)
    val iconCenterX = if (systemIconView.width > 0) {
        iconLocation[0] - rootLocation[0] + systemIconView.width / 2f
    } else splashView.width / 2f
    val iconCenterY = if (systemIconView.height > 0) {
        iconLocation[1] - rootLocation[1] + systemIconView.height / 2f
    } else splashView.height / 2f
    val systemIconIndex = frameContainer.indexOfChild(systemIconView)
    var nextInsertIndex = when {
        useSystemIcon -> systemIconIndex
        systemIconIndex >= 0 -> systemIconIndex + 1
        else -> frameContainer.childCount
    }
    fun createFlyoutIconView(): View? {
        val drawable = systemIconDrawable?.constantState?.takeIf { useSystemIcon }
            ?.newDrawable(resources)
            ?: iconResId.takeIf { it != 0 }
                ?.let { AppCompatResources.getDrawable(this@startSplashFlyout, it) }
            ?: systemIconDrawable?.constantState?.newDrawable(resources)
            ?: return null
        val iconView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            applySplashFlyoutRoundedClip(this)
            setImageDrawable(drawable.mutate())
        }
        val wrapperSizePx = targetSizePx + blurPaddingPx * 2
        return FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
            alpha = 0f
            addView(
                iconView,
                FrameLayout.LayoutParams(
                    targetSizePx,
                    targetSizePx,
                    Gravity.CENTER,
                ),
            )
            frameContainer.addView(
                this,
                nextInsertIndex++,
                FrameLayout.LayoutParams(
                    wrapperSizePx,
                    wrapperSizePx,
                    Gravity.TOP or Gravity.LEFT,
                ).apply {
                    leftMargin = (iconCenterX - wrapperSizePx / 2f).roundToInt() - frameContainer.paddingLeft
                    topMargin = (iconCenterY - wrapperSizePx / 2f).roundToInt() - frameContainer.paddingTop
                },
            )
        }
    }
    val mode = resolveSplashBlurMode(
        sdkInt = Build.VERSION.SDK_INT,
        manufacturer = Build.MANUFACTURER.orEmpty(),
        hardwareAccelerated = splashView.isHardwareAccelerated,
        lowBudget = AppRuntimeVisualGuardTracker.decision.value.forceLowBlurBudget,
    )
    val useTrails = mode == SplashBlurMode.TRAILS
    val secondaryTrailView = if (useTrails) createFlyoutIconView() else null
    val primaryTrailView = if (useTrails) createFlyoutIconView() else null
    val replacementIcon = when {
        !useSystemIcon -> createFlyoutIconView() ?: error("Unable to create a square splash flyout icon")
        mode == SplashBlurMode.DEDICATED_ICON -> createFlyoutIconView()
        else -> null
    }
    val animatedTarget = replacementIcon ?: systemIconView
    val blurTarget = when (mode) {
        SplashBlurMode.DEDICATED_ICON -> replacementIcon
        SplashBlurMode.ICON -> animatedTarget
        else -> null
    }
    val targetType = resolveSplashFlyoutTargetType(animatedTarget === systemIconView, replacementIcon != null)
    Logger.d(TAG, "Splash flyout target=$targetType, mode=$mode, blur=${blurTarget != null}")
    val icon = DepthFlyoutLayer(animatedTarget)
    val near = primaryTrailView?.let { DepthFlyoutLayer(it, haloExpansion = 0.12f) }
    val far = secondaryTrailView?.let { DepthFlyoutLayer(it, haloExpansion = 0.24f) }
    val initialAlpha = systemIconView.alpha
    val blur = if (blurTarget != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        DepthFieldBlur(blurTarget, targetSizePx)
    } else null
    val handoffEnd = if (replacementIcon == null) 0f else 0.12f
    var fadeStarted = false
    val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = splashExitDurationMs()
        interpolator = LinearInterpolator()
        addUpdateListener { animation ->
            val progress = animation.animatedFraction
            // 使用独立图标时先在原位交接，再沿景深轴推近虚化。
            val handoff = if (handoffEnd == 0f) 1f else (progress / handoffEnd).coerceAtMost(1f)
            if (replacementIcon != null) systemIconView.alpha = initialAlpha * (1f - handoff)
            val t = splashProgressAfter(progress, handoffEnd)
            icon.draw(t, initialAlpha * handoff * splashExitIconAlpha(t))
            near?.draw(t, initialAlpha * handoff * splashTrailPrimaryAlpha(t))
            far?.draw(t, initialAlpha * handoff * splashTrailSecondaryAlpha(t))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) blur?.update(t)
            splashView.alpha = splashExitBackgroundAlpha(progress)
            if (!fadeStarted && splashView.alpha < 1f) {
                fadeStarted = true
                onBackgroundFade()
            }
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
        frameContainer.removeOnAttachStateChangeListener(detachListener)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) blur?.clear()
        // 临时图标随整个开屏视图一同释放，避免在绘制或分离回调中逐个修改子视图。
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
    if (!frameContainer.isAttachedToWindow) return finish()
    frameContainer.addOnAttachStateChangeListener(detachListener)
    animator.doOnEnd {
        mainHandler.post { complete() }
    }
    if (replacementIcon == null) start() else frameContainer.doOnPreDraw { start() }
}

private class DepthFlyoutLayer(
    private val view: View,
    private val haloExpansion: Float = 0f,
) {
    private val baseScaleX = view.scaleX
    private val baseScaleY = view.scaleY

    fun draw(t: Float, opacity: Float) {
        val scale = if (haloExpansion > 0f) {
            splashDefocusHaloScale(t, haloExpansion)
        } else {
            splashFlightScale(t)
        }
        view.scaleX = baseScaleX * scale
        view.scaleY = baseScaleY * scale
        view.alpha = opacity
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private class DepthFieldBlur(private val view: View, size: Int) {
    private val maxRadius = splashExitBlurRadiusPx(size)
    private var level = 0
    private var disabled = false

    fun update(t: Float) {
        if (disabled || !view.isAttachedToWindow) return
        if (AppRuntimeVisualGuardTracker.decision.value.forceLowBlurBudget) {
            clear()
            return
        }
        // 各向同性光学景深虚化，进度单调递增，整段最多创建 SPLASH_BLUR_STEPS 次效果。
        val next = splashBlurLevel(t)
        if (next <= level) return
        val radius = maxRadius * next / SPLASH_BLUR_STEPS
        try {
            view.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL))
            level = next
        } catch (error: RuntimeException) {
            clear()
            Logger.w(TAG, "Splash blur unavailable", error)
        }
    }

    fun clear() {
        disabled = true
        if (level == 0 || !view.isAttachedToWindow) return
        level = 0
        try {
            view.setRenderEffect(null)
        } catch (error: RuntimeException) {
            Logger.w(TAG, "Unable to clear splash blur", error)
        }
    }
}
