package com.android.purebilibili.core.ui.adaptive

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import androidx.lifecycle.Lifecycle
import com.android.purebilibili.feature.video.VideoActivityLauncher
import com.android.purebilibili.feature.video.VideoOpenRequest

internal enum class AdjacentWindowHomeAction {
    CLOSE_ADJACENT_WINDOW,
    RETURN_TO_MAIN_HOME,
}

/**
 * 平板、折叠屏展开态或多窗口模式下允许以相邻多实例方式打开独立视频窗口。
 */
internal fun canLaunchAdjacentMultiInstance(
    isLargeScreen: Boolean,
    isInMultiWindowMode: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT,
): Boolean = sdkInt >= Build.VERSION_CODES.N && (isLargeScreen || isInMultiWindowMode)

/** 分屏相邻视频窗口中点首页时，若仍在分屏多窗口下只关闭当前副窗，避免劫持并清空另一侧主窗口。 */
internal fun resolveAdjacentWindowHomeAction(
    isAdjacentWindow: Boolean,
    isInMultiWindowMode: Boolean,
): AdjacentWindowHomeAction = if (isAdjacentWindow && isInMultiWindowMode) {
    AdjacentWindowHomeAction.CLOSE_ADJACENT_WINDOW
} else {
    AdjacentWindowHomeAction.RETURN_TO_MAIN_HOME
}

/** 已有可见的分屏副窗时就地切换视频，避免反复在最近任务里堆叠多个独立任务。 */
internal fun shouldReuseVisibleAdjacentVideoWindow(
    isAlive: Boolean,
    isStarted: Boolean,
    isInMultiWindowMode: Boolean,
): Boolean = isAlive && isStarted && isInMultiWindowMode

/** 已在分屏副窗内观看同一视频时，不再重复弹出同一视频的相邻副窗。 */
internal fun shouldSkipAdjacentSelfRelaunch(
    isCallerAdjacentWindow: Boolean,
    callerBvid: String?,
    targetBvid: String,
): Boolean {
    val cleanTarget = targetBvid.trim()
    val cleanCaller = callerBvid?.trim().orEmpty()
    return isCallerAdjacentWindow && cleanTarget.isNotEmpty() && cleanCaller.equals(cleanTarget, ignoreCase = true)
}

/** 仅当全局播放器仍归属本窗口的视频时才在关闭时收尾，避免误停另一侧分屏窗口新开的播放。 */
internal fun shouldVideoActivityCleanupPlaybackOnExit(
    ownedBvid: String?,
    managerCurrentBvid: String?,
    managerIsSamePlayer: Boolean,
    isResumedOwner: Boolean,
): Boolean {
    if (!isResumedOwner || !managerIsSamePlayer) return false
    val active = managerCurrentBvid?.trim().orEmpty()
    if (active.isEmpty()) return false
    val owned = ownedBvid?.trim().orEmpty()
    return owned.isEmpty() || owned.equals(active, ignoreCase = true)
}

/** 分屏副窗作为独立任务根关闭时移除任务，避免在最近任务中残留空壳卡片。 */
internal fun shouldFinishAndRemoveAdjacentTask(
    isAdjacentWindow: Boolean,
    isTaskRoot: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT,
): Boolean = isAdjacentWindow && isTaskRoot && sdkInt >= Build.VERSION_CODES.LOLLIPOP

/** 分屏多窗口中未获焦的一侧可能停在 STARTED 但仍可见，不能按后台隐藏处理。 */
internal fun shouldTreatChildWindowAsVisible(
    visualWorkAllowed: Boolean,
    lifecycleState: Lifecycle.State,
    isInMultiWindowMode: Boolean,
): Boolean {
    if (!visualWorkAllowed) return false
    val minState = if (isInMultiWindowMode) Lifecycle.State.STARTED else Lifecycle.State.RESUMED
    return lifecycleState.isAtLeast(minState)
}

internal fun buildAdjacentVideoWindowIntent(
    context: Context,
    bvid: String,
    cid: Long = 0L,
    title: String = "",
    coverUrl: String = "",
    resumePositionMs: Long = 0L,
): Intent? {
    val cleanBvid = bvid.trim()
    if (cleanBvid.isEmpty()) return null
    val request = VideoOpenRequest(
        bvid = cleanBvid,
        cid = cid.coerceAtLeast(0L),
        title = title,
        coverUrl = coverUrl,
        resumePositionMs = resumePositionMs.coerceAtLeast(0L),
    )
    return VideoActivityLauncher.buildAdjacentVideoWindowIntent(context, request)
}

internal fun launchVideoInAdjacentWindow(
    context: Context,
    bvid: String,
    cid: Long = 0L,
    title: String = "",
    coverUrl: String = "",
    resumePositionMs: Long = 0L,
): Boolean = VideoActivityLauncher.openInAdjacentWindow(
    context = context,
    bvid = bvid,
    cid = cid,
    title = title,
    coverUrl = coverUrl,
    resumePositionMs = resumePositionMs,
)

internal fun isActivityMultiWindowCompat(context: Context): Boolean {
    val activity = unwrapActivity(context) ?: return false
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInMultiWindowMode
}

private tailrec fun unwrapActivity(context: Context): Activity? = when (context) {
    is Activity -> context
    is ContextWrapper -> unwrapActivity(context.baseContext)
    else -> null
}
