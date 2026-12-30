package com.android.purebilibili.core.notification.liveupdate

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationManagerCompat
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.cast.SsdpCastClient
import com.android.purebilibili.feature.download.DownloadManager
import com.android.purebilibili.feature.video.clip.VideoClipTransformerEngine
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.plugin.sdk.CastPluginPlaybackState
import com.android.purebilibili.plugin.sdk.CastSessionAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal class LiveUpdateActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            ACTION_DISMISS_LIVE_RESERVE -> {
                val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
                val tag = intent.getStringExtra(EXTRA_NOTIFICATION_TAG)
                if (notificationId != 0) {
                    NotificationManagerCompat.from(appContext).cancel(tag, notificationId)
                }
            }

            ACTION_PREVIEW_EXTEND -> LiveUpdatePreviewController.extend(appContext)
            ACTION_PREVIEW_DISMISS -> LiveUpdatePreviewController.stop(appContext)

            ACTION_CLIP_EXPORT_CANCEL -> {
                VideoClipTransformerEngine.cancelActiveExport()
            }

            ACTION_SLEEP_EXTEND_15M,
            ACTION_SLEEP_TOGGLE_AFTER_CURRENT,
            ACTION_SLEEP_CANCEL,
            -> {
                val sleepAction = intent.action ?: return
                val pendingResult = goAsync()
                AppScope.ioScope.launch {
                    try {
                        withContext(Dispatchers.Main.immediate) {
                            MiniPlayerManager.getInstanceOrNull()?.handleLiveUpdateSleepAction(sleepAction)
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Logger.w("LiveUpdateActionReceiver", "Sleep timer notification action failed: ${error.message}")
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_DOWNLOAD_PAUSE,
            ACTION_DOWNLOAD_RESUME,
            ACTION_DOWNLOAD_CANCEL,
            -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                    ?.takeIf { it.isNotBlank() }
                    ?: return
                val action = intent.action ?: return
                val pendingResult = goAsync()
                AppScope.ioScope.launch {
                    try {
                        withTimeoutOrNull(8_000L) {
                            DownloadManager.init(appContext)
                            when (action) {
                                ACTION_DOWNLOAD_PAUSE -> {
                                    DownloadManager.pauseDownload(taskId)
                                    val pausedTask = DownloadManager.tasks.value[taskId]
                                    if (pausedTask != null && pausedTask.status == com.android.purebilibili.feature.download.DownloadStatus.PAUSED) {
                                        val remainingCount = DownloadManager.tasks.value.values.count {
                                            it.status == com.android.purebilibili.feature.download.DownloadStatus.DOWNLOADING ||
                                                it.status == com.android.purebilibili.feature.download.DownloadStatus.PENDING ||
                                                it.status == com.android.purebilibili.feature.download.DownloadStatus.QUEUED ||
                                                it.status == com.android.purebilibili.feature.download.DownloadStatus.MERGING ||
                                                it.status == com.android.purebilibili.feature.download.DownloadStatus.PAUSED
                                        }
                                        LiveUpdateNotificationFactory.postDownloadPausedNotification(
                                            context = appContext,
                                            taskId = taskId,
                                            title = pausedTask.title,
                                            progressPercent = (pausedTask.progress.coerceIn(0f, 1f) * 100).toInt(),
                                            remainingCount = remainingCount,
                                        )
                                    }
                                }
                                ACTION_DOWNLOAD_RESUME -> {
                                    LiveUpdateNotificationFactory.cancelDownloadPausedNotification(appContext, taskId)
                                    DownloadManager.startDownload(taskId)
                                }
                                ACTION_DOWNLOAD_CANCEL -> {
                                    LiveUpdateNotificationFactory.cancelDownloadPausedNotification(appContext, taskId)
                                    DownloadManager.removeTask(taskId)
                                }
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Logger.w("LiveUpdateActionReceiver", "Download notification action failed: ${error.message}")
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_CAST_PLAY,
            ACTION_CAST_PAUSE,
            ACTION_CAST_SEEK_FORWARD,
            ACTION_CAST_STOP,
            -> {
                val sessionId = intent.data?.lastPathSegment ?: return
                val actionName = intent.action ?: return
                val pendingResult = goAsync()
                AppScope.ioScope.launch {
                    try {
                        withTimeoutOrNull(8_000L) {
                            handleCastAction(sessionId, actionName)
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Logger.w("LiveUpdateActionReceiver", "Cast notification action failed: ${error.message}")
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private suspend fun handleCastAction(sessionId: String, actionName: String) {
        val activePlugin = PluginManager.getEnabledCastPlugins()
            .firstOrNull { it.playbackState.value.matchesSession(sessionId) }
        if (actionName == ACTION_CAST_SEEK_FORWARD) {
            if (activePlugin != null) {
                val state = activePlugin.playbackState.value
                val target = resolveCastSeekTargetMs(state.currentPositionMs, state.durationMs, CAST_SEEK_DELTA_MS)
                activePlugin.seek(target).getOrThrow()
            } else if (SsdpCastClient.playbackState.value.matchesSession(sessionId)) {
                val state = SsdpCastClient.playbackState.value
                val target = resolveCastSeekTargetMs(state.currentPositionMs, state.durationMs, CAST_SEEK_DELTA_MS)
                SsdpCastClient.seek(target).getOrThrow()
            }
            return
        }
        val sessionAction = when (actionName) {
            ACTION_CAST_PLAY -> CastSessionAction.PLAY
            ACTION_CAST_PAUSE -> CastSessionAction.PAUSE
            else -> CastSessionAction.STOP
        }
        if (activePlugin != null) {
            activePlugin.controlSession(sessionId, sessionAction).getOrThrow()
        } else if (SsdpCastClient.playbackState.value.matchesSession(sessionId)) {
            SsdpCastClient.controlSession(sessionId, sessionAction).getOrThrow()
        }
    }

    companion object {
        const val ACTION_DISMISS_LIVE_RESERVE =
            "com.android.purebilibili.action.LIVE_UPDATE_DISMISS_RESERVE"
        const val ACTION_CAST_PLAY = "com.android.purebilibili.action.LIVE_UPDATE_CAST_PLAY"
        const val ACTION_CAST_PAUSE = "com.android.purebilibili.action.LIVE_UPDATE_CAST_PAUSE"
        const val ACTION_CAST_SEEK_FORWARD =
            "com.android.purebilibili.action.LIVE_UPDATE_CAST_SEEK_FORWARD"
        const val ACTION_CAST_STOP =
            "com.android.purebilibili.action.LIVE_UPDATE_CAST_STOP"

        const val ACTION_DOWNLOAD_PAUSE =
            "com.android.purebilibili.action.LIVE_UPDATE_DOWNLOAD_PAUSE"
        const val ACTION_DOWNLOAD_RESUME =
            "com.android.purebilibili.action.LIVE_UPDATE_DOWNLOAD_RESUME"
        const val ACTION_DOWNLOAD_CANCEL =
            "com.android.purebilibili.action.LIVE_UPDATE_DOWNLOAD_CANCEL"

        const val ACTION_CLIP_EXPORT_CANCEL =
            "com.android.purebilibili.action.LIVE_UPDATE_CLIP_EXPORT_CANCEL"

        const val ACTION_SLEEP_EXTEND_15M =
            "com.android.purebilibili.action.LIVE_UPDATE_SLEEP_EXTEND_15M"
        const val ACTION_SLEEP_TOGGLE_AFTER_CURRENT =
            "com.android.purebilibili.action.LIVE_UPDATE_SLEEP_TOGGLE_AFTER_CURRENT"
        const val ACTION_SLEEP_CANCEL =
            "com.android.purebilibili.action.LIVE_UPDATE_SLEEP_CANCEL"

        const val ACTION_PREVIEW_EXTEND =
            "com.android.purebilibili.action.LIVE_UPDATE_PREVIEW_EXTEND"
        const val ACTION_PREVIEW_DISMISS =
            "com.android.purebilibili.action.LIVE_UPDATE_PREVIEW_DISMISS"

        private const val CAST_SEEK_DELTA_MS = 15_000L
        private const val EXTRA_NOTIFICATION_ID = "notification_id"
        private const val EXTRA_NOTIFICATION_TAG = "notification_tag"
        private const val EXTRA_TASK_ID = "download_task_id"

        fun createDismissLiveReservePendingIntent(
            context: Context,
            notificationTag: String,
            notificationId: Int,
        ): PendingIntent {
            val intent = Intent(context, LiveUpdateActionReceiver::class.java).apply {
                action = ACTION_DISMISS_LIVE_RESERVE
                data = notificationActionUri("live-reserve", notificationTag)
                putExtra(EXTRA_NOTIFICATION_TAG, notificationTag)
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            }
            return PendingIntent.getBroadcast(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        fun createCastActionPendingIntent(
            context: Context,
            sessionId: String,
            action: String,
        ): PendingIntent {
            val intent = Intent(context, LiveUpdateActionReceiver::class.java).apply {
                this.action = action
                data = notificationActionUri("cast", sessionId)
            }
            return PendingIntent.getBroadcast(
                context,
                action.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        fun createDownloadActionPendingIntent(
            context: Context,
            taskId: String,
            action: String,
        ): PendingIntent {
            val intent = Intent(context, LiveUpdateActionReceiver::class.java).apply {
                this.action = action
                data = notificationActionUri("download", taskId)
                putExtra(EXTRA_TASK_ID, taskId)
            }
            return PendingIntent.getBroadcast(
                context,
                (taskId to action).hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        fun createClipCancelPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, LiveUpdateActionReceiver::class.java).apply {
                action = ACTION_CLIP_EXPORT_CANCEL
                data = notificationActionUri("clip", "active")
            }
            return PendingIntent.getBroadcast(
                context,
                ACTION_CLIP_EXPORT_CANCEL.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        fun createSleepActionPendingIntent(
            context: Context,
            action: String,
        ): PendingIntent {
            val intent = Intent(context, LiveUpdateActionReceiver::class.java).apply {
                this.action = action
                data = notificationActionUri("sleep", action)
            }
            return PendingIntent.getBroadcast(
                context,
                action.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        /**
         * 后台听视频（运行于 :playback 进程）的睡眠按钮直达 BackgroundAudioService：
         * 系统对通知 Action 的 PendingIntent.getService 提供后台启动豁免，避免主进程跨进程 startService 触发 Android 12+ 限制。
         */
        fun createSleepServiceActionPendingIntent(
            context: Context,
            action: String,
        ): PendingIntent {
            val intent = Intent(
                context,
                com.android.purebilibili.feature.audio.player.BackgroundAudioService::class.java,
            ).apply {
                this.action = action
                data = notificationActionUri("sleep-service", action)
            }
            return PendingIntent.getService(
                context,
                ("service:$action").hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        fun createPreviewActionPendingIntent(
            context: Context,
            action: String,
        ): PendingIntent {
            val intent = Intent(context, LiveUpdateActionReceiver::class.java).apply {
                this.action = action
                data = notificationActionUri("preview", action)
            }
            return PendingIntent.getBroadcast(
                context,
                action.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun notificationActionUri(authority: String, identity: String): Uri = Uri.Builder()
            .scheme("bilipai-notification")
            .authority(authority)
            .appendPath(identity)
            .build()
    }
}

private fun CastPluginPlaybackState.matchesSession(sessionId: String): Boolean =
    isActive && this.sessionId == sessionId
