package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Stops decorative loops on retained offscreen pages, unfocused windows, and high-priority transitions. */
class DecorativeAnimationGate {
    var inViewport by mutableStateOf(false)
    var resumed by mutableStateOf(false)
    var pageActive by mutableStateOf(true)
    var allowed by mutableStateOf(false)
    var motionLocked by mutableStateOf(false)
    val active: Boolean get() = inViewport && resumed && allowed && !motionLocked

    /** 功能交互（如指示器拖动）在可见、活跃且页面未隐藏时可用，不受减弱动态效果、高优动画锁或分屏失焦阻断。 */
    val interactiveVisible: Boolean get() = inViewport && resumed && pageActive

    val modifier = Modifier.onVisibilityChanged(minFractionVisible = 0f) { visible ->
        inViewport = visible
    }
}

@Composable
fun rememberDecorativeAnimationGate(
    // 用户触发的有限动作可独立于卡片进场设置，仍遵守系统减弱动效与可见性。
    respectComponentMotion: Boolean = true,
    // 有限反馈由播放器显示静态完成姿态并计时，减少动态时仍需传递可见性。
    respectSystemReduceMotion: Boolean = true,
): DecorativeAnimationGate {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val gate = remember(lifecycle) { DecorativeAnimationGate() }
    val pageActive = LocalVisualWorkAllowed.current
    val allowed = (!respectComponentMotion || LocalComponentMotionEnabled.current) &&
        (!respectSystemReduceMotion || !LocalSystemReduceMotion.current) &&
        LocalWindowInfo.current.isWindowFocused && rememberVisualWorkActive()
    androidx.compose.runtime.SideEffect {
        gate.pageActive = pageActive
        gate.allowed = allowed
    }
    LaunchedEffect(gate) {
        HighPriorityMotionLock.isActive.collect { locked ->
            gate.motionLocked = locked
        }
    }
    DisposableEffect(lifecycle, gate) {
        gate.resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val observer = LifecycleEventObserver { _, _ ->
            gate.resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return gate
}
