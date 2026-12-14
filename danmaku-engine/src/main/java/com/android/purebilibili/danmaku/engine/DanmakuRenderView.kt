package com.android.purebilibili.danmaku.engine

import android.content.Context
import android.hardware.display.DisplayManager
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import com.bytedance.danmaku.render.engine.DanmakuRenderHost
import com.bytedance.danmaku.render.engine.DanmakuSurfaceView
import com.bytedance.danmaku.render.engine.DanmakuView
import com.bytedance.danmaku.render.engine.utils.CMD_SET_TOUCHABLE

/** Android View host that keeps the vendored renderer out of app-layer APIs. */
class DanmakuRenderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    val usesIndependentSurface: Boolean = false,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val rendererHost: DanmakuRenderHost = if (usesIndependentSurface) {
        DanmakuSurfaceView(context)
    } else {
        DanmakuView(context)
    }

    private val rendererView: View = rendererHost.asView()

    val danmakuRenderLoad = rendererHost.controller.densityTracker.renderLoad

    val engine: DanmakuEngine = ByteDanceDanmakuEngine(rendererHost)

    init {
        clipChildren = false
        clipToPadding = false
        addView(
            rendererView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
    }

    private var observedRefreshRate = 0f
    private var observedModeId = -1
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            val panel = display ?: return
            if (!isAttachedToWindow || panel.displayId != displayId) return
            val rate = panel.refreshRate
            val mode = panel.mode.modeId
            if (rate == observedRefreshRate && mode == observedModeId) return
            observedRefreshRate = rate
            observedModeId = mode
            rendererHost.onDisplayRefreshChanged()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        observedRefreshRate = display?.refreshRate ?: 0f
        observedModeId = display?.mode?.modeId ?: -1
        context.getSystemService(DisplayManager::class.java)?.registerDisplayListener(displayListener, null)
    }

    override fun onDetachedFromWindow() {
        context.getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(displayListener)
        super.onDetachedFromWindow()
    }

    fun setRendererTouchable(touchable: Boolean) {
        rendererView.isClickable = touchable
        rendererView.isLongClickable = touchable
        rendererHost.controller.executeCommand(CMD_SET_TOUCHABLE, param = touchable)
    }

    /**
     * Controls visibility of the inner renderer surface directly.
     * Essential for SurfaceView mode because parent Compose `graphicsLayer { alpha = 0f }`
     * does not hide an independent SurfaceFlinger plane.
     */
    fun setSurfaceOverlayVisible(visible: Boolean) {
        val targetVisibility = if (visible) View.VISIBLE else View.INVISIBLE
        if (rendererView.visibility != targetVisibility) {
            rendererView.visibility = targetVisibility
        }
    }

    fun releaseRenderer() {
        engine.close()
        removeAllViews()
    }
}
