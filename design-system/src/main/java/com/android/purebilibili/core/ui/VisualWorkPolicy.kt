package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Visual work only; never gates audio, downloads, casting or persistence. */
val LocalVisualWorkAllowed = compositionLocalOf { true }

/**
 * 引用计数式高优动画降载锁。
 *
 * 页面共享转场、预测返回、大图下拉关闭等高帧率敏感阶段持锁；期间非关键后台视觉任务
 * （如封面远近场预载、封面取色）可自动避让，释放主线程与解码带宽给关键帧，
 * 释放时按 token 幂等回收，避免嵌套动画互相提前解锁或泄漏。
 */
class HighPriorityMotionLockController {
    private val lock = Any()
    private val activeTokens = LinkedHashSet<Any>()
    private val _isActive = MutableStateFlow(false)

    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    val activeCount: Int
        get() = synchronized(lock) { activeTokens.size }

    fun acquire(token: Any): Boolean = synchronized(lock) {
        val added = activeTokens.add(token)
        if (added && activeTokens.size == 1) {
            _isActive.value = true
        }
        added
    }

    fun release(token: Any): Boolean = synchronized(lock) {
        val removed = activeTokens.remove(token)
        if (removed && activeTokens.isEmpty()) {
            _isActive.value = false
        }
        removed
    }

    fun clear() = synchronized(lock) {
        activeTokens.clear()
        _isActive.value = false
    }
}

val HighPriorityMotionLock: HighPriorityMotionLockController = HighPriorityMotionLockController()

@Composable
fun HighPriorityMotionScope(
    active: Boolean,
    lock: HighPriorityMotionLockController = HighPriorityMotionLock,
) {
    val token = remember { Any() }
    DisposableEffect(lock, token, active) {
        if (active) lock.acquire(token)
        onDispose { lock.release(token) }
    }
}

fun shouldRunVisualWork(pageActive: Boolean, resumed: Boolean, focused: Boolean): Boolean =
    pageActive && resumed && focused

@Composable
fun rememberVisualWorkActive(): Boolean {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return shouldRunVisualWork(
        pageActive = LocalVisualWorkAllowed.current,
        resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED),
        focused = LocalWindowInfo.current.isWindowFocused,
    )
}

/** 仅供导航已提交、可见的落位交接使用。手势收尾期间来源页仍为 STARTED。 */
@Composable
fun rememberNavigationLandingAllowed(): Boolean {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return lifecycle.isAtLeast(Lifecycle.State.STARTED) && LocalWindowInfo.current.isWindowFocused &&
        LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current
}
