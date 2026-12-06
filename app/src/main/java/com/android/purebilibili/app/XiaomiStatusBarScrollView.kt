package com.android.purebilibili.app

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ancestors
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed
import com.android.purebilibili.core.ui.components.LocalAppGlassMenuActive
import com.android.purebilibili.core.util.animateScrollToTop
import kotlinx.coroutines.launch

internal val LocalStatusBarScrollToTopEnabled = compositionLocalOf { false }

@Composable
internal fun StatusBarScrollToTopHandler(
    enabled: Boolean = true,
    overlay: Boolean = false,
    onScrollToTop: () -> Unit,
) {
    if (!enabled || !LocalStatusBarScrollToTopEnabled.current ||
        !LocalVisualWorkAllowed.current || LocalAppGlassMenuActive.current
    ) return
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latestAction by rememberUpdatedState(onScrollToTop)
    DisposableEffect(view, lifecycle, overlay) {
        val handler = StatusBarScrollTarget(
            overlay = overlay,
            isActive = { lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) },
            scrollToTop = { latestAction() },
        )
        var receiver: XiaomiStatusBarScrollView? = null
        // 挂载时父容器可能正在遍历子 View；等当前布局操作结束再插入接收器。
        val installReceiver = Runnable {
            if (!view.isAttachedToWindow) return@Runnable
            // Compose Popup 也使用 content ID。只在当前窗口的原生内容容器内安装接收器。
            val content = view.ancestors.filterIsInstance<FrameLayout>()
                .firstOrNull { it.id == android.R.id.content } ?: return@Runnable
            receiver = content.statusBarScrollReceiver().also { it.register(handler) }
        }
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                view.post(installReceiver)
            }

            override fun onViewDetachedFromWindow(view: View) {
                view.removeCallbacks(installReceiver)
                receiver?.unregister(handler)
                receiver = null
            }
        }
        view.addOnAttachStateChangeListener(listener)
        if (view.isAttachedToWindow) listener.onViewAttachedToWindow(view)
        onDispose {
            view.removeOnAttachStateChangeListener(listener)
            listener.onViewDetachedFromWindow(view)
        }
    }
}

@Composable
internal fun StatusBarScrollableContent(
    state: ScrollableState,
    enabled: Boolean = true,
    overlay: Boolean = false,
) {
    if (!enabled || !LocalStatusBarScrollToTopEnabled.current) return
    val scope = rememberCoroutineScope()
    StatusBarScrollToTopHandler(overlay = overlay) {
        if (state.canScrollBackward) scope.launch {
            when (state) {
                is LazyListState -> state.animateScrollToTop()
                is LazyGridState -> state.animateScrollToTop()
                is LazyStaggeredGridState -> state.animateScrollToTop()
                is ScrollState -> state.animateScrollTo(0)
                else -> Unit
            }
        }
    }
}

@Composable
internal fun rememberStatusBarLazyListState(overlay: Boolean = false): LazyListState {
    val state = rememberLazyListState()
    StatusBarScrollableContent(state, overlay = overlay)
    return state
}

@Composable
internal fun rememberStatusBarLazyGridState(): LazyGridState {
    val state = rememberLazyGridState()
    StatusBarScrollableContent(state)
    return state
}

private fun FrameLayout.statusBarScrollReceiver(): XiaomiStatusBarScrollView {
    for (index in 0 until childCount) {
        val child = getChildAt(index)
        if (child is XiaomiStatusBarScrollView) return child
    }
    return XiaomiStatusBarScrollView(context).also { receiver ->
        addView(
            receiver,
            0,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
    }
}

private class StatusBarScrollTarget(
    val overlay: Boolean,
    val isActive: () -> Boolean,
    val scrollToTop: () -> Unit,
)

/**
 * 支持状态栏回顶的小米系统通过窗口内可向上滚动的 ViewGroup 派发回顶。
 * 这个空容器向系统暴露滚动能力，实际滚动由前台页面或同窗弹层处理。
 */
private class XiaomiStatusBarScrollView(context: Context) : ViewGroup(context) {
    private val targets = mutableListOf<StatusBarScrollTarget>()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        isFocusable = false
    }

    fun register(target: StatusBarScrollTarget) {
        targets.add(target)
    }

    fun unregister(target: StatusBarScrollTarget) {
        targets.remove(target)
    }

    private fun foregroundTarget(): StatusBarScrollTarget? {
        if (!hasWindowFocus()) return null
        return targets.lastOrNull { it.overlay && it.isActive() }
            ?: targets.lastOrNull { it.isActive() }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) = Unit

    override fun computeVerticalScrollRange(): Int = height + computeVerticalScrollOffset()

    override fun computeVerticalScrollExtent(): Int = height

    override fun computeVerticalScrollOffset(): Int = if (foregroundTarget() != null) 1 else 0

    override fun canScrollVertically(direction: Int): Boolean = direction < 0 && foregroundTarget() != null

    override fun scrollTo(x: Int, y: Int) {
        foregroundTarget()?.scrollToTop?.invoke()
    }

    override fun scrollBy(x: Int, y: Int) {
        scrollTo(x, y)
    }
}
