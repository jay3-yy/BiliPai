package com.android.purebilibili.core.player

import android.app.Activity
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.app.MultiWindowModeChangedInfo
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.feature.video.screen.isActivityInMultiWindowOrFloatingMode

private data class PlaybackWindowModeState(
    val inMultiWindowPlayback: Boolean,
    val isInPipMode: Boolean,
)

internal fun Activity?.isInMultiWindowPlaybackMode(
    displayContext: AppDisplayContext? = null,
): Boolean {
    val activity = this ?: return false
    // 兼顾系统多窗口与 OEM 自由小窗/迷你窗（如 Flyme pinWindowToMini、vivo/iQOO 悬浮窗）：
    // 这些模式可能不上报 Activity.isInMultiWindowMode，但窗口可见且小于最大显示边界。
    return isActivityInMultiWindowOrFloatingMode(
        activity = activity,
        displayContext = displayContext,
    )
}

private fun Activity?.isInSystemPipMode(): Boolean =
    this != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode

private fun Activity?.resolvePlaybackWindowModeState(
    displayContext: AppDisplayContext? = null,
): PlaybackWindowModeState = PlaybackWindowModeState(
    inMultiWindowPlayback = isInMultiWindowPlaybackMode(displayContext),
    isInPipMode = isInSystemPipMode(),
)

@Composable
private fun rememberPlaybackWindowModeState(): PlaybackWindowModeState {
    val activity = LocalActivity.current
    val displayContext = LocalAppWindowAdaptiveInfo.current.displayContext
    val configuration = LocalConfiguration.current
    var modeState by remember(activity, displayContext, configuration) {
        mutableStateOf(activity.resolvePlaybackWindowModeState(displayContext))
    }
    if (activity is ComponentActivity) {
        DisposableEffect(activity, displayContext) {
            val multiWindowListener = Consumer<MultiWindowModeChangedInfo> {
                modeState = activity.resolvePlaybackWindowModeState(displayContext)
            }
            val pipListener = Consumer<PictureInPictureModeChangedInfo> { info ->
                modeState = PlaybackWindowModeState(
                    inMultiWindowPlayback = if (info.isInPictureInPictureMode) {
                        false
                    } else {
                        activity.isInMultiWindowPlaybackMode(displayContext)
                    },
                    isInPipMode = info.isInPictureInPictureMode,
                )
            }
            activity.addOnMultiWindowModeChangedListener(multiWindowListener)
            activity.addOnPictureInPictureModeChangedListener(pipListener)
            modeState = activity.resolvePlaybackWindowModeState(displayContext)
            onDispose {
                activity.removeOnMultiWindowModeChangedListener(multiWindowListener)
                activity.removeOnPictureInPictureModeChangedListener(pipListener)
            }
        }
    }
    return modeState
}

@Composable
internal fun rememberIsInMultiWindowPlaybackMode(): Boolean =
    rememberPlaybackWindowModeState().inMultiWindowPlayback

@Composable
internal fun rememberIsInPipMode(): Boolean =
    rememberPlaybackWindowModeState().isInPipMode

internal fun playbackWindowMinimumLifecycle(
    inMultiWindowPlayback: Boolean,
    isInPipMode: Boolean = false,
): Lifecycle.State = if (inMultiWindowPlayback || isInPipMode) {
    Lifecycle.State.STARTED
} else {
    Lifecycle.State.RESUMED
}

@Composable
internal fun rememberPlaybackWindowMinimumLifecycle(): Lifecycle.State {
    val mode = rememberPlaybackWindowModeState()
    return playbackWindowMinimumLifecycle(
        inMultiWindowPlayback = mode.inMultiWindowPlayback,
        isInPipMode = mode.isInPipMode,
    )
}

/** 播放内容跟随可见窗口，分屏/画中画失焦后继续更新，页面离屏后停止。 */
@Composable
internal fun rememberVisiblePlaybackWorkActive(): Boolean {
    val minimumState = rememberPlaybackWindowMinimumLifecycle()
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return LocalVisualWorkAllowed.current && lifecycleState.isAtLeast(minimumState)
}
