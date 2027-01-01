@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.Logger
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper

internal fun shouldStartForegroundWithFallback(primaryNotification: Any?): Boolean {
    return primaryNotification == null
}

internal fun shouldRefreshPlaybackServiceForeground(
    action: String?,
    isForegroundStarted: Boolean
): Boolean {
    return action == PlaybackService.ACTION_START_FOREGROUND ||
        action == PlaybackService.ACTION_MEDIA_CONTROL
}

internal fun shouldStopPlaybackServiceForStartId(
    stopActionStartId: Int,
    latestHandledStartId: Int
): Boolean {
    return stopActionStartId >= latestHandledStartId
}

internal fun resolvePlaybackServiceFallbackIconRes(iconKey: String): Int {
    return resolveNotificationSmallIconRes(iconKey)
}

internal const val MEDIA3_SELF_INTENT_UID_KEY = "androidx.media3.session.intent.uid"
internal const val PLAYBACK_SERVICE_RESTORE_WINDOW_MS = 3_000L
internal const val MAX_PLAYBACK_SERVICE_RESTORES_PER_WINDOW = 2
internal const val PLAYBACK_SERVICE_DESTROY_RESTORE_MIN_DELAY_MS = 250L

internal enum class PlaybackServiceSelfIntentAction {
    DELEGATE_TO_SUPER,
    IGNORE_ALREADY_FOREGROUND,
    PROMOTE_ACTIVE_PLAYBACK,
    STOP_STALE_SELF_INTENT,
}

internal fun resolvePlaybackServiceSelfIntentAction(
    action: String?,
    hasMedia3SelfIntentUid: Boolean,
    isForegroundStarted: Boolean,
    playbackServiceRequested: Boolean,
): PlaybackServiceSelfIntentAction {
    if (action != null || !hasMedia3SelfIntentUid) {
        return PlaybackServiceSelfIntentAction.DELEGATE_TO_SUPER
    }
    if (isForegroundStarted) {
        return PlaybackServiceSelfIntentAction.IGNORE_ALREADY_FOREGROUND
    }
    return if (playbackServiceRequested) {
        PlaybackServiceSelfIntentAction.PROMOTE_ACTIVE_PLAYBACK
    } else {
        PlaybackServiceSelfIntentAction.STOP_STALE_SELF_INTENT
    }
}

internal data class PlaybackServiceRestoreDecision(
    val allowRestore: Boolean,
    val nextWindowStartMs: Long,
    val nextAttemptsInWindow: Int,
)

internal fun resolvePlaybackServiceRestoreAttempt(
    nowMs: Long,
    windowStartMs: Long,
    attemptsInWindow: Int,
    windowDurationMs: Long = PLAYBACK_SERVICE_RESTORE_WINDOW_MS,
    maxAttempts: Int = MAX_PLAYBACK_SERVICE_RESTORES_PER_WINDOW,
): PlaybackServiceRestoreDecision {
    val withinWindow = windowStartMs > 0L && nowMs >= windowStartMs && (nowMs - windowStartMs) < windowDurationMs
    val currentAttempts = if (withinWindow) attemptsInWindow else 0
    val nextWindowStart = if (withinWindow) windowStartMs else nowMs
    if (currentAttempts >= maxAttempts) {
        return PlaybackServiceRestoreDecision(
            allowRestore = false,
            nextWindowStartMs = nextWindowStart,
            nextAttemptsInWindow = currentAttempts,
        )
    }
    return PlaybackServiceRestoreDecision(
        allowRestore = true,
        nextWindowStartMs = nextWindowStart,
        nextAttemptsInWindow = currentAttempts + 1,
    )
}

internal fun shouldRestorePlaybackService(
    requested: Boolean,
    active: Boolean,
    remote: Boolean,
    playWhenReady: Boolean,
    playbackState: Int,
): Boolean = requested && active && !remote && playWhenReady &&
    (playbackState == androidx.media3.common.Player.STATE_READY ||
        playbackState == androidx.media3.common.Player.STATE_BUFFERING)

internal fun shouldThrottleForegroundServiceStart(
    playbackServiceRequested: Boolean,
    isInBackground: Boolean,
    serviceBound: Boolean,
    forceIfNotBound: Boolean,
    nowMs: Long,
    lastForegroundStartAtMs: Long,
    debounceMs: Long,
): Boolean {
    if (playbackServiceRequested && isInBackground && serviceBound) return true
    if (forceIfNotBound && !serviceBound) return false
    return lastForegroundStartAtMs > 0L &&
        nowMs >= lastForegroundStartAtMs &&
        (nowMs - lastForegroundStartAtMs) < debounceMs
}

internal fun resolvePlaybackServiceRestoreDelayMs(
    nowMs: Long,
    lastForegroundStartAtMs: Long,
    debounceMs: Long,
    minDelayMs: Long = PLAYBACK_SERVICE_DESTROY_RESTORE_MIN_DELAY_MS,
): Long {
    val remainingDebounce = if (lastForegroundStartAtMs > 0L && nowMs >= lastForegroundStartAtMs) {
        (debounceMs - (nowMs - lastForegroundStartAtMs)).coerceAtLeast(0L)
    } else {
        0L
    }
    return maxOf(minDelayMs, remainingDebounce)
}

/** 媒体服务负责会话通知的状态、动作和前台生命周期，启动阶段保留准备通知。 */
class PlaybackService : MediaSessionService() {

    companion object {
        private const val TAG = "PlaybackService"
        private const val CHANNEL_ID = "mini_player_channel"
        const val ACTION_START_FOREGROUND = "com.android.purebilibili.action.START_FOREGROUND"
        const val ACTION_STOP_FOREGROUND = "com.android.purebilibili.action.STOP_FOREGROUND"
        const val ACTION_MEDIA_CONTROL = "com.android.purebilibili.action.MEDIA_CONTROL"
        const val NOTIFICATION_ID = 1002 // 必须与 MiniPlayerManager 中的 ID 一致
        private const val SHUTDOWN_NOTIFICATION_ID = 1003
    }

    private var isForegroundStarted = false
    private var isStoppingForStaleSelfIntent = false
    private var latestHandledStartId = 0

    private var notificationReadySession: MediaSession? = null
    private var notificationOwner: MiniPlayerManager? = null
    private val refreshNotification: () -> Unit = {
        if (!isStoppingForStaleSelfIntent) {
            refreshCurrentSession()
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        bindNotificationOwner(MiniPlayerManager.getInstance(applicationContext))
    }

    private fun bindNotificationOwner(owner: MiniPlayerManager?) {
        if (notificationOwner === owner) return
        notificationOwner?.let { previous ->
            if (previous.onNotificationRefreshRequested === refreshNotification) {
                previous.onNotificationRefreshRequested = null
            }
        }
        notificationOwner = owner
        if (owner != null) {
            owner.onNotificationRefreshRequested = refreshNotification
            setMediaNotificationProvider(
                PlaybackMediaNotificationProvider(
                    context = this,
                    onNotificationCreated = { session ->
                        if (session === notificationOwner?.mediaSession && isSessionAdded(session)) {
                            notificationReadySession = session
                        }
                    },
                    decorateAppearance = owner::decoratePlaybackNotification,
                )
            )
        }
    }

    private fun detachAllSessions() {
        // MiniPlayerManager 的 MediaSession 寿命长于单次服务实例；停止/销毁前必须解绑，
        // 避免已销毁实例遗留的 MediaNotificationManager 控制器继续监听播放态并发送过期自启动 Intent。
        notificationReadySession = null
        sessions.forEach(::removeSession)
    }

    private fun bindCurrentSession() {
        // 播放器管理器释放后可重新创建，存活的服务不能继续绑定旧实例。
        bindNotificationOwner(MiniPlayerManager.getInstanceOrNull())
        val current = notificationOwner?.mediaSession
        sessions.filter { it !== current }.forEach(::removeSession)
        if (current == null || !isSessionAdded(current)) {
            notificationReadySession = null
            if (current != null) addSession(current)
        }
    }

    private fun refreshCurrentSession() {
        bindCurrentSession()
        // addSession 异步连接通知控制器。首条由 Media3 在连接完成后发布，
        // 提前强制刷新会因控制器尚不可用而撤掉前台通知。
        val ready = notificationReadySession ?: return
        if (ready === notificationOwner?.mediaSession) triggerNotificationUpdate()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        if (isStoppingForStaleSelfIntent) return null
        bindCurrentSession()
        return notificationOwner?.mediaSession
    }

    private fun promoteForeground(
        action: String,
        intent: Intent?,
        attachSessionAndNotify: Boolean = true,
    ) {
        try {
            val owner = MiniPlayerManager.getInstance(applicationContext)
            bindNotificationOwner(owner)
            // 启动时复用最近的媒体通知；尚未生成时使用带 MediaStyle 的准备通知。
            val primaryNotification = owner.currentNotification
            val notification = if (shouldStartForegroundWithFallback(primaryNotification)) {
                Logger.d(TAG, "媒体通知尚未就绪，先用占位通知启动前台服务")
                buildFallbackNotification()
            } else {
                primaryNotification as Notification
            }
            startAsForeground(notification)
            isForegroundStarted = true
            if (attachSessionAndNotify) {
                refreshCurrentSession()
            }
            // A notification action must promote the service before resuming audio.
            if (action == ACTION_MEDIA_CONTROL) {
                resolveMediaControlType(
                    intent?.getIntExtra(MiniPlayerManager.EXTRA_CONTROL_TYPE, 0) ?: 0
                )?.let { control ->
                    owner.performMediaControl(control)
                }
            }
        } catch (e: Exception) {
            isForegroundStarted = false
            Logger.e(TAG, "Failed to start foreground service", e)
            detachAllSessions()
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        latestHandledStartId = maxOf(latestHandledStartId, startId)
        Logger.d(TAG, "收到前台服务命令：action=${action ?: "none"}")

        when (action) {
            ACTION_START_FOREGROUND, ACTION_MEDIA_CONTROL -> {
                if (shouldRefreshPlaybackServiceForeground(action, isForegroundStarted)) {
                    // 若当前实例已被 Media3 标记停机，仅满足前台时限并在 onDestroy 移交新实例，
                    // 不再绑定会话触发新的自启动 Intent。
                    promoteForeground(
                        action = action,
                        intent = intent,
                        attachSessionAndNotify = !isStoppingForStaleSelfIntent,
                    )
                }
                return START_NOT_STICKY
            }
            ACTION_STOP_FOREGROUND -> {
                // 暂停或播完时排队的停止命令可能晚于恢复播放或切集。
                if (MiniPlayerManager.getInstanceOrNull()?.playbackServiceRequested == true) {
                    return START_NOT_STICKY
                }
                Logger.d(TAG, "停止前台播放服务")
                isForegroundStarted = false
                detachAllSessions()
                bindNotificationOwner(null)
                stopForeground(STOP_FOREGROUND_REMOVE)
                val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.cancel(NOTIFICATION_ID)
                if (shouldStopPlaybackServiceForStartId(startId, latestHandledStartId)) {
                    stopSelfResult(startId)
                }
                return START_NOT_STICKY
            }
        }

        return when (
            resolvePlaybackServiceSelfIntentAction(
                action = action,
                hasMedia3SelfIntentUid = intent?.hasExtra(MEDIA3_SELF_INTENT_UID_KEY) == true,
                isForegroundStarted = isForegroundStarted,
                playbackServiceRequested = MiniPlayerManager.getInstanceOrNull()?.playbackServiceRequested == true,
            )
        ) {
            PlaybackServiceSelfIntentAction.IGNORE_ALREADY_FOREGROUND -> START_NOT_STICKY
            PlaybackServiceSelfIntentAction.PROMOTE_ACTIVE_PLAYBACK -> {
                promoteForeground(
                    action = ACTION_START_FOREGROUND,
                    intent = intent,
                    attachSessionAndNotify = !isStoppingForStaleSelfIntent,
                )
                START_NOT_STICKY
            }
            PlaybackServiceSelfIntentAction.STOP_STALE_SELF_INTENT -> {
                isStoppingForStaleSelfIntent = true
                detachAllSessions()
                val result = super.onStartCommand(intent, flags, startId)
                // Media3 仅在首条自启动 Intent 的 UID 不匹配时才会调用 stopSelfSafely()；
                // 若本实例先前已处理过启动/停止命令，迟到的自身自启动 Intent 不会触发停机，
                // 这里补做安全前台收尾并显式 stopSelfResult，避免服务常驻在停机态跳过会话重绑或触发 FGS 超时。
                stopSelfForStaleIntentSafely(startId)
                result
            }
            PlaybackServiceSelfIntentAction.DELEGATE_TO_SUPER -> {
                super.onStartCommand(intent, flags, startId)
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // 切后台继续播放；只有从最近任务移除时才关闭当前播放会话。
        isForegroundStarted = false
        detachAllSessions()
        bindNotificationOwner(null)
        MiniPlayerManager.getInstanceOrNull()?.dismissForTaskRemoval()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        // 通知服务可能晚于页面恢复播放才销毁，只有任务移除才应清空播放会话。
        val owner = notificationOwner?.takeIf {
            isForegroundStarted && it.onNotificationRefreshRequested === refreshNotification
        }
        detachAllSessions()
        bindNotificationOwner(null)
        super.onDestroy()
        isForegroundStarted = false
        isStoppingForStaleSelfIntent = false
        latestHandledStartId = 0
        owner?.onPlaybackServiceDestroyed()
        Logger.d(TAG, "onDestroy")
    }

    private fun stopSelfForStaleIntentSafely(startId: Int) {
        if (!shouldStopPlaybackServiceForStartId(startId, latestHandledStartId)) return
        try {
            if (!isForegroundStarted) {
                ensureNotificationChannel()
                val shutdownNotification = NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(resolveNotificationIconRes(SettingsManager.getEffectiveAppIconSync(this)))
                    .setVisibility(NotificationCompat.VISIBILITY_SECRET)
                    .setOnlyAlertOnce(true)
                    .setOngoing(false)
                    .setSilent(true)
                    .apply {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_DEFERRED)
                        }
                    }
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceCompat.startForeground(
                        this,
                        SHUTDOWN_NOTIFICATION_ID,
                        shutdownNotification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                    )
                } else {
                    startForeground(SHUTDOWN_NOTIFICATION_ID, shutdownNotification)
                }
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(SHUTDOWN_NOTIFICATION_ID)
        } catch (e: IllegalStateException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e is android.app.ForegroundServiceStartNotAllowedException
            ) {
                Logger.w(TAG, "Stale self-intent foreground shutdown deferred by OS", e)
            } else {
                throw e
            }
        } finally {
            if (shouldStopPlaybackServiceForStartId(startId, latestHandledStartId)) {
                stopSelfResult(startId)
            }
        }
    }

    private fun startAsForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildFallbackNotification(): Notification {
        ensureNotificationChannel()
        val owner = notificationOwner ?: MiniPlayerManager.getInstanceOrNull()
        val title = owner?.currentTitle?.takeIf { it.isNotBlank() } ?: "BiliPai"
        val text = owner?.currentOwner?.takeIf { it.isNotBlank() }
            ?: getString(com.android.purebilibili.R.string.w10b_preparing_playback_controls)
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(resolveNotificationIconRes(SettingsManager.getEffectiveAppIconSync(this)))
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
        owner?.mediaSession?.let { session ->
            builder.setStyle(MediaStyleNotificationHelper.MediaStyle(session))
        }
        return builder.build()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (notificationManager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(com.android.purebilibili.R.string.w10b_pip_playback),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(com.android.purebilibili.R.string.w10b_pip_playback_desc)
            setShowBadge(false)
            setSound(null, null)
        }
        notificationManager.createNotificationChannel(channel)
    }
}
