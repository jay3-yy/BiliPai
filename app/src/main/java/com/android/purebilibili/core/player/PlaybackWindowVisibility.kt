package com.android.purebilibili.core.player

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.app.MultiWindowModeChangedInfo
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed

internal fun Activity?.isInMultiWindowPlaybackMode(): Boolean =
    this != null && isInMultiWindowMode && !isInPictureInPictureMode

@Composable
internal fun rememberIsInMultiWindowPlaybackMode(): Boolean {
    val activity = LocalActivity.current
    var inMultiWindow by remember(activity) { mutableStateOf(activity.isInMultiWindowPlaybackMode()) }
    if (activity is ComponentActivity) {
        DisposableEffect(activity) {
            val multiWindowListener = Consumer<MultiWindowModeChangedInfo> {
                inMultiWindow = activity.isInMultiWindowPlaybackMode()
            }
            val pipListener = Consumer<PictureInPictureModeChangedInfo> {
                inMultiWindow = activity.isInMultiWindowPlaybackMode()
            }
            activity.addOnMultiWindowModeChangedListener(multiWindowListener)
            activity.addOnPictureInPictureModeChangedListener(pipListener)
            inMultiWindow = activity.isInMultiWindowPlaybackMode()
            onDispose {
                activity.removeOnMultiWindowModeChangedListener(multiWindowListener)
                activity.removeOnPictureInPictureModeChangedListener(pipListener)
            }
        }
    }
    return inMultiWindow
}

@Composable
internal fun rememberIsInPipMode(): Boolean {
    val activity = LocalActivity.current
    var inPipMode by remember(activity) {
        mutableStateOf(activity?.isInPictureInPictureMode == true)
    }
    if (activity is ComponentActivity) {
        DisposableEffect(activity) {
            val pipListener = Consumer<PictureInPictureModeChangedInfo> { info ->
                inPipMode = info.isInPictureInPictureMode
            }
            activity.addOnPictureInPictureModeChangedListener(pipListener)
            inPipMode = activity.isInPictureInPictureMode
            onDispose {
                activity.removeOnPictureInPictureModeChangedListener(pipListener)
            }
        }
    }
    return inPipMode
}

internal fun playbackWindowMinimumLifecycle(
    inMultiWindowPlayback: Boolean,
    isInPipMode: Boolean = false,
): Lifecycle.State = if (inMultiWindowPlayback || isInPipMode) {
    Lifecycle.State.STARTED
} else {
    Lifecycle.State.RESUMED
}

@Composable
internal fun rememberPlaybackWindowMinimumLifecycle(): Lifecycle.State =
    playbackWindowMinimumLifecycle(
        inMultiWindowPlayback = rememberIsInMultiWindowPlaybackMode(),
        isInPipMode = rememberIsInPipMode(),
    )

/** 播放内容跟随可见窗口，分屏失焦后继续更新，页面离屏后停止。 */
@Composable
internal fun rememberVisiblePlaybackWorkActive(): Boolean {
    val minimumState = rememberPlaybackWindowMinimumLifecycle()
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return LocalVisualWorkAllowed.current && lifecycleState.isAtLeast(minimumState)
}
