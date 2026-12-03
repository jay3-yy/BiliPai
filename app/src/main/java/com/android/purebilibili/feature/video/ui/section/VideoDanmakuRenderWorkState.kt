package com.android.purebilibili.feature.video.ui.section

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.android.purebilibili.core.player.rememberIsInMultiWindowPlaybackMode
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed

/**
 * 弹幕是画面内容，不能跟着窗口焦点停。
 * 分屏和 PiP 中窗口可见时继续渲染，进后台后停止。
 */
@Composable
internal fun rememberDanmakuRenderWorkActive(isInPipMode: Boolean): Boolean {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return shouldRunDanmakuRenderWork(
        pageActive = LocalVisualWorkAllowed.current,
        lifecycleState = lifecycleState,
        isInPipMode = isInPipMode,
        inMultiWindowPlayback = rememberIsInMultiWindowPlaybackMode(),
    )
}
