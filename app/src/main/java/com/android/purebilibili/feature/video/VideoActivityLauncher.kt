package com.android.purebilibili.feature.video

import android.content.Context
import android.content.Intent
import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.lifecycle.withResumed
import com.android.purebilibili.MainActivity
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.WeakHashMap
import java.lang.ref.WeakReference
import java.util.UUID
import com.android.purebilibili.core.store.CardTransitionMethod
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.navigation.NavigationCardActivity
import com.android.purebilibili.navigation3.isPlaybackWindowKey
import com.android.purebilibili.navigation3.legacyRouteToBiliPaiNavKey
import com.itgsa.animation.sharedview.ViewAnimationManager

/** 独立窗口入口；官方转场的启动配置与播放参数分别传递。 */
internal object VideoActivityLauncher {
    private val openingJobs = WeakHashMap<ComponentActivity, Job>()
    internal const val EXTRA_ADJACENT_WINDOW = "video_adjacent_window"
    private const val EXTRA_PARENT_SESSION = "video_parent_window_session"
    private val parentWindows = mutableMapOf<String, WeakReference<ComponentActivity>>()
    private val keepLandscapeBack = WeakHashMap<Activity, Boolean>()
    private var activeAdjacentWindow: WeakReference<VideoActivity>? = null

    internal fun registerAdjacentWindow(activity: VideoActivity) {
        activeAdjacentWindow = WeakReference(activity)
    }

    internal fun unregisterAdjacentWindow(activity: VideoActivity) {
        if (activeAdjacentWindow?.get() === activity) {
            activeAdjacentWindow = null
        }
    }

    private fun parentWindowOf(activity: Activity): ComponentActivity? =
        activity.intent?.getStringExtra(EXTRA_PARENT_SESSION)?.let { parentWindows[it]?.get() }

    internal fun returnToExistingHome(activity: VideoActivity): Boolean {
        val playbackParents = mutableListOf<VideoActivity>()
        var parent = parentWindowOf(activity)
        while (parent is VideoActivity) {
            if (parent.taskId != activity.taskId || parent.isFinishing || parent.isDestroyed) return false
            playbackParents += parent
            parent = parentWindowOf(parent)
        }
        val main = parent as? MainActivity ?: return false
        if (main.taskId != activity.taskId || main.isFinishing || main.isDestroyed) return false

        main.requestHomeFromPlayback()
        // 先关闭被覆盖的中间窗口，再关闭当前播放窗口，避免恢复其中的播放器。
        playbackParents.asReversed().forEach(VideoActivity::finishCoveredWindowForHome)
        return true
    }

    internal fun keepLandscapeForBack(activity: Activity) {
        keepLandscapeBack[activity] = true
        activity.applyPlayerRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
        val parent = parentWindowOf(activity)
        if (parent != null && !parent.isFinishing && !parent.isDestroyed) {
            parent.applyPlayerRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
        }
    }

    internal fun consumeLandscapeBack(activity: Activity): Boolean = keepLandscapeBack.remove(activity) == true

    internal fun releaseParent(activity: Activity) {
        activity.intent?.getStringExtra(EXTRA_PARENT_SESSION)?.let { parentWindows.remove(it) }
        keepLandscapeBack.remove(activity)
    }

    /** 构建用于大屏/分屏侧窗打开独立视频窗口的 Intent。 */
    internal fun buildAdjacentVideoWindowIntent(
        context: Context,
        request: VideoOpenRequest,
    ): Intent {
        return Intent(context, VideoActivity::class.java)
            .putExtras(request.toBundle())
            .putExtra(EXTRA_ADJACENT_WINDOW, true)
            .addFlags(
                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION,
            )
    }

    /** 在分屏/多窗口的相邻侧窗中打开指定视频。 */
    internal fun openInAdjacentWindow(
        context: Context,
        bvid: String,
        cid: Long = 0L,
        title: String = "",
        coverUrl: String = "",
        resumePositionMs: Long = 0L,
    ): Boolean {
        val trimmedBvid = bvid.trim()
        if (trimmedBvid.isEmpty()) return false
        val callerVideoActivity = unwrapActivity(context) as? VideoActivity
        if (
            com.android.purebilibili.core.ui.adaptive.shouldSkipAdjacentSelfRelaunch(
                isCallerAdjacentWindow = callerVideoActivity?.isAdjacentWindow == true,
                callerBvid = callerVideoActivity?.currentOwnedVideoBvid,
                targetBvid = trimmedBvid,
            )
        ) {
            return false
        }
        val request = VideoOpenRequest(
            bvid = trimmedBvid,
            cid = cid.coerceAtLeast(0L),
            title = title,
            coverUrl = coverUrl,
            resumePositionMs = resumePositionMs.coerceAtLeast(0L),
        )
        val existingAdjacent = activeAdjacentWindow?.get()
        val existingAlive = existingAdjacent != null && !existingAdjacent.isFinishing && !existingAdjacent.isDestroyed
        val existingMultiWindow = existingAdjacent != null &&
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N &&
            existingAdjacent.isInMultiWindowMode
        if (
            existingAdjacent != null &&
            com.android.purebilibili.core.ui.adaptive.shouldReuseVisibleAdjacentVideoWindow(
                isAlive = existingAlive,
                isStarted = existingAdjacent.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED),
                isInMultiWindowMode = existingMultiWindow,
            )
        ) {
            MiniPlayerManager.getInstance(context).apply {
                haltForeignPlaybackForIncomingVideo(trimmedBvid)
                exitMiniMode(animate = false)
            }
            existingAdjacent.openAdjacentVideoRequest(request)
            return true
        }
        if (existingAlive && existingAdjacent != null && existingAdjacent !== callerVideoActivity) {
            existingAdjacent.finishStaleAdjacentWindow()
        }
        val intent = buildAdjacentVideoWindowIntent(
            context = context,
            request = request,
        )
        return runCatching {
            MiniPlayerManager.getInstance(context).apply {
                haltForeignPlaybackForIncomingVideo(trimmedBvid)
                exitMiniMode(animate = false)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private tailrec fun unwrapActivity(context: Context): Activity? = when (context) {
        is Activity -> context
        is android.content.ContextWrapper -> unwrapActivity(context.baseContext)
        else -> null
    }

    suspend fun open(
        activity: ComponentActivity,
        request: VideoOpenRequest,
        transitionOptions: android.os.Bundle? = null,
        systemTransitionToken: String? = null,
        systemTransitionMethod: CardTransitionMethod? = null,
        canLaunch: () -> Boolean = { true },
    ): Boolean {
        val job = requireNotNull(currentCoroutineContext()[Job])
        val previous = openingJobs.put(activity, job)
        if (previous !== job) previous?.cancel()
        try {
            activity.lifecycle.withResumed { }
            currentCoroutineContext().ensureActive()
            if (!canLaunch()) return false
            val navigationCardWindow = systemTransitionToken != null && request.initialRoute.isNotBlank() &&
                !legacyRouteToBiliPaiNavKey(request.initialRoute).isPlaybackWindowKey()
            val windowClass = if (navigationCardWindow) NavigationCardActivity::class.java else VideoActivity::class.java
            val intent = Intent(activity, windowClass).putExtras(request.toBundle())
            if (navigationCardWindow) intent.addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)
            systemTransitionToken?.let { intent.putExtra(SystemVideoCardTransition.EXTRA_SESSION, it) }
            val manager = if (navigationCardWindow) null else MiniPlayerManager.getInstance(activity)
            val playbackParent = (activity as? VideoActivity)?.takeIf { it.managesPlayback }
            if (manager != null) {
                manager.isNavigatingToVideo = true
                manager.haltForeignPlaybackForIncomingVideo(request.bvid)
                manager.exitMiniMode(animate = false)
                if (playbackParent != null) {
                    intent.putExtra("video_parent_is_video", true)
                    playbackParent.onOpeningVideoChild()
                }
            }
            val parentSession = UUID.randomUUID().toString()
            intent.putExtra(EXTRA_PARENT_SESSION, parentSession)
            parentWindows[parentSession] = WeakReference(activity)
            try {
                // 只为官方系统转场处理自动转场与主动转场同时触发的冲突。
                val launchIntent = if (systemTransitionMethod == CardTransitionMethod.OFFICIAL) {
                    ViewAnimationManager.prepareViewAnimationIntent(intent)
                } else {
                    intent
                }
                activity.startActivity(launchIntent, transitionOptions)
            } catch (error: SecurityException) {
                parentWindows.remove(parentSession)
                if (manager != null) {
                    playbackParent?.onVideoChildLaunchRejected()
                    manager.isNavigatingToVideo = false
                }
                throw error
            }
            return true
        } finally {
            if (openingJobs[activity] === job) openingJobs.remove(activity)
        }
    }
}
