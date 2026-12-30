package com.android.purebilibili.core.notification.liveupdate

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.android.purebilibili.EXTRA_PENDING_NAVIGATION_ROUTE
import com.android.purebilibili.MainActivity
import com.android.purebilibili.R
import com.android.purebilibili.app.DOWNLOAD_NOTIFICATION_CHANNEL_ID
import com.android.purebilibili.app.LIVE_RESERVE_NOTIFICATION_CHANNEL_ID
import com.android.purebilibili.app.LIVE_UPDATE_NOTIFICATION_CHANNEL_ID
import com.android.purebilibili.navigation.ScreenRoutes

/**
 * Android 16/17 实时状态胶囊（Live Updates）统一构造器。
 * 统一使用 AndroidX NotificationCompat（含 ProgressStyle 分段/节点/滑块图标、
 * setShortCriticalText 与 setRequestPromotedOngoing），
 * 在 Android 16.0 (API 36.0) 到 17+ 晋升实时胶囊，低版本平滑回退至标准持续卡片。
 */
internal object LiveUpdateNotificationFactory {

    const val SLEEP_TIMER_LIVE_UPDATE_NOTIFICATION_ID = 43_021
    const val CAST_LIVE_UPDATE_NOTIFICATION_ID = 43_022
    const val DOWNLOAD_COMPLETED_LIVE_UPDATE_NOTIFICATION_ID = 43_023
    const val CLIP_COMPLETED_LIVE_UPDATE_NOTIFICATION_ID = 43_024
    const val PREVIEW_LIVE_UPDATE_NOTIFICATION_ID = 43_026
    const val DOWNLOAD_PAUSED_LIVE_UPDATE_NOTIFICATION_ID = 43_027

    private const val COMPLETED_NOTIFICATION_TIMEOUT_MS = 12_000L
    private const val CLIP_COMPLETED_TIMEOUT_MS = 15_000L

    fun ensureLiveUpdateChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(LIVE_UPDATE_NOTIFICATION_CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            LIVE_UPDATE_NOTIFICATION_CHANNEL_ID,
            context.getString(R.string.notification_channel_live_updates_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_live_updates_desc)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPromoteLiveUpdates(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        return NotificationManagerCompat.from(context).canPostPromotedNotifications()
    }

    fun buildDownloadNotification(
        context: Context,
        state: LiveUpdateDownloadState,
        contentIntent: PendingIntent? = null,
    ): Notification {
        val clamped = state.progressPercent.coerceIn(0, 100)
        val indeterminate = clamped <= 0 && !state.paused && !state.merging && !state.completed
        val title = state.title.trim().ifEmpty { context.getString(R.string.live_update_downloading_fallback) }
        val contentText = formatLiveUpdateDownloadContentText(
            progressPercent = clamped,
            remainingCount = state.remainingCount,
            paused = state.paused,
            merging = state.merging,
            speedBytesPerSec = state.speedBytesPerSec,
            completed = state.completed,
        )
        val launchIntent = contentIntent ?: createDownloadListPendingIntent(context)
        val featureEnabled = LiveUpdatePreferences.isFeatureEnabledSync(context, LiveUpdateFeature.DOWNLOAD_AND_CLIP)
        val isOngoingActive = !state.completed && !state.paused
        val promote = isOngoingActive && resolveLiveUpdateShouldPromote(
            sdkInt = Build.VERSION.SDK_INT,
            canPostPromoted = canPromoteLiveUpdates(context),
            preferenceEnabled = featureEnabled,
        )
        val channelId = if (promote) {
            ensureLiveUpdateChannel(context)
            LIVE_UPDATE_NOTIFICATION_CHANNEL_ID
        } else {
            DOWNLOAD_NOTIFICATION_CHANNEL_ID
        }

        val smallIconRes = when {
            state.completed -> R.drawable.ms_check_circle_outline_24
            state.paused -> R.drawable.ms_pause_24
            else -> R.drawable.ms_file_download_24
        }
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(smallIconRes)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(launchIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(isOngoingActive)
            .setAutoCancel(state.completed)
            .setOnlyAlertOnce(true)
            .setProgress(100, clamped, indeterminate)

        if (state.completed) {
            builder.setTimeoutAfter(COMPLETED_NOTIFICATION_TIMEOUT_MS)
        } else if (!state.taskId.isNullOrBlank()) {
            val taskId = state.taskId
            if (!state.merging) {
                val toggleAction = if (state.paused) {
                    LiveUpdateActionReceiver.ACTION_DOWNLOAD_RESUME
                } else {
                    LiveUpdateActionReceiver.ACTION_DOWNLOAD_PAUSE
                }
                val toggleIcon = if (state.paused) R.drawable.ms_play_arrow_24 else R.drawable.ms_pause_24
                val toggleLabel = context.getString(
                    if (state.paused) R.string.live_update_download_action_resume else R.string.live_update_download_action_pause,
                )
                builder.addAction(
                    toggleIcon,
                    toggleLabel,
                    LiveUpdateActionReceiver.createDownloadActionPendingIntent(context, taskId, toggleAction),
                )
            }
            builder.addAction(
                R.drawable.ms_close_24,
                context.getString(R.string.live_update_download_action_cancel),
                LiveUpdateActionReceiver.createDownloadActionPendingIntent(
                    context,
                    taskId,
                    LiveUpdateActionReceiver.ACTION_DOWNLOAD_CANCEL,
                ),
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val (segments, points) = resolveDownloadProgressSegments(state)
            val progressStyle = buildProgressStyle(
                context = context,
                progressPercent = clamped,
                indeterminate = indeterminate,
                styledByProgress = true,
                segments = segments,
                points = points,
                trackerIconRes = smallIconRes,
            )
            builder
                .setStyle(progressStyle)
                .setShortCriticalText(
                    formatLiveUpdateDownloadShortText(
                        progressPercent = clamped,
                        paused = state.paused,
                        merging = state.merging,
                        completed = state.completed,
                    ),
                )
            if (promote) {
                builder.setRequestPromotedOngoing(true)
            }
        }

        return builder.build()
    }

    fun postDownloadPausedNotification(
        context: Context,
        taskId: String,
        title: String,
        progressPercent: Int,
        remainingCount: Int = 1,
    ) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val notification = buildDownloadNotification(
            context = context,
            state = LiveUpdateDownloadState(
                title = title,
                progressPercent = progressPercent,
                remainingCount = remainingCount,
                paused = true,
                taskId = taskId,
            ),
            contentIntent = createDownloadListPendingIntent(context),
        )
        manager.notify(downloadPausedTag(taskId), DOWNLOAD_PAUSED_LIVE_UPDATE_NOTIFICATION_ID, notification)
    }

    fun cancelDownloadPausedNotification(
        context: Context,
        taskId: String,
    ) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(downloadPausedTag(taskId), DOWNLOAD_PAUSED_LIVE_UPDATE_NOTIFICATION_ID)
    }

    private fun downloadPausedTag(taskId: String): String = "download-paused:$taskId"

    fun postDownloadCompletedNotification(
        context: Context,
        title: String,
    ) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        if (!LiveUpdatePreferences.isFeatureEnabledSync(context, LiveUpdateFeature.DOWNLOAD_AND_CLIP)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureLiveUpdateChannel(context)
        val notification = buildDownloadNotification(
            context = context,
            state = LiveUpdateDownloadState(
                title = title.ifBlank { context.getString(R.string.live_update_download_completed_title) },
                progressPercent = 100,
                completed = true,
            ),
            contentIntent = createDownloadListPendingIntent(context),
        )
        manager.notify(DOWNLOAD_COMPLETED_LIVE_UPDATE_NOTIFICATION_ID, notification)
    }

    fun buildClipExportNotification(
        context: Context,
        state: LiveUpdateClipExportState,
        contentIntent: PendingIntent?,
        cancelIntent: PendingIntent? = null,
        openIntent: PendingIntent? = null,
        shareIntent: PendingIntent? = null,
    ): Notification {
        val clamped = state.progressPercent.coerceIn(0, 100)
        val completed = state.stage == LiveUpdateClipStage.COMPLETED
        val indeterminate = state.stage == LiveUpdateClipStage.PREPARING && clamped <= 0
        val fallbackTitle = context.getString(
            if (completed) R.string.live_update_clip_title_completed else R.string.live_update_clip_title_exporting,
        )
        val title = state.title.trim().ifEmpty { fallbackTitle }
        val contentText = formatLiveUpdateClipContentText(state)
        val featureEnabled = LiveUpdatePreferences.isFeatureEnabledSync(context, LiveUpdateFeature.DOWNLOAD_AND_CLIP)
        val promote = !completed && resolveLiveUpdateShouldPromote(
            sdkInt = Build.VERSION.SDK_INT,
            canPostPromoted = canPromoteLiveUpdates(context),
            preferenceEnabled = featureEnabled,
        )
        val channelId = if (promote) {
            ensureLiveUpdateChannel(context)
            LIVE_UPDATE_NOTIFICATION_CHANNEL_ID
        } else {
            DOWNLOAD_NOTIFICATION_CHANNEL_ID
        }
        val iconRes = when {
            completed -> R.drawable.ms_check_circle_outline_24
            state.isAudioOnly -> R.drawable.ms_headphones_24
            else -> R.drawable.ms_movie_24
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(iconRes)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(openIntent ?: contentIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(!completed)
            .setAutoCancel(completed)
            .setOnlyAlertOnce(true)
            .setProgress(100, clamped, indeterminate)

        if (completed) {
            builder.setTimeoutAfter(CLIP_COMPLETED_TIMEOUT_MS)
            if (openIntent != null) {
                builder.addAction(
                    R.drawable.ms_open_in_new_24,
                    context.getString(R.string.live_update_clip_action_open),
                    openIntent,
                )
            }
            if (shareIntent != null) {
                builder.addAction(
                    R.drawable.ms_share_24,
                    context.getString(R.string.live_update_clip_action_share),
                    shareIntent,
                )
            }
        } else if (cancelIntent != null) {
            builder.addAction(
                R.drawable.ms_close_24,
                context.getString(R.string.live_update_clip_action_cancel),
                cancelIntent,
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val (segments, points) = resolveClipProgressSegments(state)
            val progressStyle = buildProgressStyle(
                context = context,
                progressPercent = clamped,
                indeterminate = indeterminate,
                styledByProgress = true,
                segments = segments,
                points = points,
                trackerIconRes = iconRes,
            )
            builder
                .setStyle(progressStyle)
                .setShortCriticalText(formatLiveUpdateClipShortText(state))
            if (promote) {
                builder.setRequestPromotedOngoing(true)
            }
        }

        return builder.build()
    }

    fun postClipExportCompletedNotification(
        context: Context,
        title: String,
        outputUri: Uri,
        mimeType: String,
        isAudioOnly: Boolean,
    ) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        if (!LiveUpdatePreferences.isFeatureEnabledSync(context, LiveUpdateFeature.DOWNLOAD_AND_CLIP)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureLiveUpdateChannel(context)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(outputUri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val shareIntent = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, outputUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
            context.getString(R.string.w10b_clip_share_title),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openPending = PendingIntent.getActivity(
            context,
            CLIP_COMPLETED_LIVE_UPDATE_NOTIFICATION_ID,
            viewIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val sharePending = PendingIntent.getActivity(
            context,
            CLIP_COMPLETED_LIVE_UPDATE_NOTIFICATION_ID + 100,
            shareIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = buildClipExportNotification(
            context = context,
            state = LiveUpdateClipExportState(
                title = title,
                progressPercent = 100,
                stage = LiveUpdateClipStage.COMPLETED,
                isAudioOnly = isAudioOnly,
            ),
            contentIntent = openPending,
            openIntent = openPending,
            shareIntent = sharePending,
        )
        manager.notify(CLIP_COMPLETED_LIVE_UPDATE_NOTIFICATION_ID, notification)
    }

    fun postSleepTimerNotification(
        context: Context,
        state: LiveUpdateSleepTimerState,
        contentIntent: PendingIntent?,
        routeToBackgroundService: Boolean = false,
    ) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled() ||
            !LiveUpdatePreferences.isFeatureEnabledSync(context, LiveUpdateFeature.SLEEP_TIMER)
        ) {
            manager.cancel(SLEEP_TIMER_LIVE_UPDATE_NOTIFICATION_ID)
            return
        }
        ensureLiveUpdateChannel(context)
        val notification = buildSleepTimerNotification(
            context = context,
            state = state,
            contentIntent = contentIntent,
            routeToBackgroundService = routeToBackgroundService,
        )
        manager.notify(SLEEP_TIMER_LIVE_UPDATE_NOTIFICATION_ID, notification)
    }

    fun cancelSleepTimerNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(SLEEP_TIMER_LIVE_UPDATE_NOTIFICATION_ID)
    }

    fun buildSleepTimerNotification(
        context: Context,
        state: LiveUpdateSleepTimerState,
        contentIntent: PendingIntent?,
        routeToBackgroundService: Boolean = false,
    ): Notification {
        val isAfterCurrent = state.mode == LiveUpdateSleepMode.AFTER_CURRENT
        val title = if (isAfterCurrent) {
            context.getString(R.string.live_update_sleep_after_current_title)
        } else {
            context.getString(R.string.live_update_sleep_timer_title)
        }
        val contentText = when {
            state.fadingOut -> context.getString(R.string.live_update_sleep_timer_fading)
            isAfterCurrent -> state.title.trim().ifEmpty { context.getString(R.string.live_update_sleep_after_current_desc) }
            else -> state.title.trim().ifEmpty { context.getString(R.string.qs_tile_audio_playing) }
        }
        val featureEnabled = LiveUpdatePreferences.isFeatureEnabledSync(context, LiveUpdateFeature.SLEEP_TIMER)
        val promote = resolveLiveUpdateShouldPromote(
            sdkInt = Build.VERSION.SDK_INT,
            canPostPromoted = canPromoteLiveUpdates(context),
            preferenceEnabled = featureEnabled,
        )
        ensureLiveUpdateChannel(context)

        val progressPercent = resolveSleepTimerProgressPercent(state)
        val builder = NotificationCompat.Builder(context, LIVE_UPDATE_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ms_timer_24)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(contentIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)

        if (!isAfterCurrent && state.deadlineEpochMs > 0L) {
            builder
                .setWhen(state.deadlineEpochMs)
                .setShowWhen(true)
                .setUsesChronometer(!state.fadingOut)
                .setChronometerCountDown(!state.fadingOut)
        } else {
            builder.setShowWhen(false)
        }

        if (progressPercent != null) {
            builder.setProgress(100, progressPercent, false)
        }

        val sleepActionPendingIntent: (String) -> PendingIntent = { action ->
            if (routeToBackgroundService) {
                LiveUpdateActionReceiver.createSleepServiceActionPendingIntent(context, action)
            } else {
                LiveUpdateActionReceiver.createSleepActionPendingIntent(context, action)
            }
        }

        // 枕边快捷操作：锁屏直接续命 +15分、切换播完本集停、取消定时
        builder.addAction(
            R.drawable.ms_timer_24,
            context.getString(R.string.live_update_sleep_action_extend_15m),
            sleepActionPendingIntent(LiveUpdateActionReceiver.ACTION_SLEEP_EXTEND_15M),
        )
        if (!isAfterCurrent) {
            builder.addAction(
                R.drawable.ms_queue_play_next_24,
                context.getString(R.string.live_update_sleep_action_after_current),
                sleepActionPendingIntent(LiveUpdateActionReceiver.ACTION_SLEEP_TOGGLE_AFTER_CURRENT),
            )
        }
        builder.addAction(
            R.drawable.ms_close_24,
            context.getString(R.string.live_update_sleep_action_cancel),
            sleepActionPendingIntent(LiveUpdateActionReceiver.ACTION_SLEEP_CANCEL),
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            if (progressPercent != null) {
                val (segments, points) = resolveSleepTimerProgressSegments(state)
                builder.setStyle(
                    buildProgressStyle(
                        context = context,
                        progressPercent = progressPercent,
                        indeterminate = false,
                        styledByProgress = true,
                        segments = segments,
                        points = points,
                        trackerIconRes = R.drawable.ms_timer_24,
                    ),
                )
            }
            builder.setShortCriticalText(
                formatLiveUpdateSleepShortText(state.remainingMinutes, state.fadingOut, state.mode),
            )
            if (promote) {
                builder.setRequestPromotedOngoing(true)
            }
        }

        return builder.build()
    }

    fun postCastNotification(
        context: Context,
        state: LiveUpdateCastState,
        contentIntent: PendingIntent?,
        togglePlayPauseIntent: PendingIntent?,
        seekForwardIntent: PendingIntent?,
        stopIntent: PendingIntent?,
    ) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled() ||
            !LiveUpdatePreferences.isFeatureEnabledSync(context, LiveUpdateFeature.CAST)
        ) {
            manager.cancel(CAST_LIVE_UPDATE_NOTIFICATION_ID)
            return
        }
        ensureLiveUpdateChannel(context)
        val notification = buildCastNotification(
            context = context,
            state = state,
            contentIntent = contentIntent,
            togglePlayPauseIntent = togglePlayPauseIntent,
            seekForwardIntent = seekForwardIntent,
            stopIntent = stopIntent,
        )
        manager.notify(CAST_LIVE_UPDATE_NOTIFICATION_ID, notification)
    }

    fun cancelCastNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(CAST_LIVE_UPDATE_NOTIFICATION_ID)
    }

    fun buildCastNotification(
        context: Context,
        state: LiveUpdateCastState,
        contentIntent: PendingIntent?,
        togglePlayPauseIntent: PendingIntent?,
        seekForwardIntent: PendingIntent? = null,
        stopIntent: PendingIntent?,
    ): Notification {
        val title = state.title.trim().ifEmpty { context.getString(R.string.live_update_cast_fallback_title) }
        val contentText = formatLiveUpdateCastContentText(state)
        val progressPercent = resolveLiveUpdateCastProgressPercent(state.currentPositionMs, state.durationMs)
        val indeterminate = state.isBuffering || progressPercent == null
        val featureEnabled = LiveUpdatePreferences.isFeatureEnabledSync(context, LiveUpdateFeature.CAST)
        val promote = resolveLiveUpdateShouldPromote(
            sdkInt = Build.VERSION.SDK_INT,
            canPostPromoted = canPromoteLiveUpdates(context),
            preferenceEnabled = featureEnabled,
        )
        ensureLiveUpdateChannel(context)

        val builder = NotificationCompat.Builder(context, LIVE_UPDATE_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ms_cast_24)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(contentIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progressPercent ?: 0, indeterminate)

        if (togglePlayPauseIntent != null) {
            val actionIcon = if (state.isPlaying) R.drawable.ms_pause_24 else R.drawable.ms_play_arrow_24
            val actionLabel = context.getString(
                if (state.isPlaying) R.string.live_update_cast_action_pause else R.string.live_update_cast_action_play,
            )
            builder.addAction(actionIcon, actionLabel, togglePlayPauseIntent)
        }
        if (seekForwardIntent != null && state.canSeek && state.durationMs > 0L) {
            builder.addAction(
                R.drawable.ms_forward_10_24,
                context.getString(R.string.live_update_cast_action_seek_forward),
                seekForwardIntent,
            )
        }
        if (stopIntent != null) {
            builder.addAction(
                R.drawable.ms_stop_circle_24,
                context.getString(R.string.live_update_cast_action_stop),
                stopIntent,
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val segments = resolveCastProgressSegments(state)
            val progressStyle = buildProgressStyle(
                context = context,
                progressPercent = progressPercent ?: 0,
                indeterminate = indeterminate,
                styledByProgress = indeterminate,
                segments = if (indeterminate) emptyList() else segments,
                points = emptyList(),
                trackerIconRes = R.drawable.ms_cast_24,
            )
            builder
                .setStyle(progressStyle)
                .setShortCriticalText(formatLiveUpdateCastShortText(state))
            if (promote) {
                builder.setRequestPromotedOngoing(true)
            }
        }

        return builder.build()
    }

    fun buildLiveReserveNotification(
        context: Context,
        state: LiveUpdateLiveReserveState,
        formattedTime: String,
        contentIntent: PendingIntent?,
        dismissIntent: PendingIntent? = null,
    ): Notification {
        val cleanTitle = state.title.trim().ifEmpty { context.getString(R.string.w8s_live_reserve_fallback_title) }
        val featureEnabled = LiveUpdatePreferences.isFeatureEnabledSync(context, LiveUpdateFeature.LIVE_RESERVE)
        val promote = resolveLiveUpdateShouldPromote(
            sdkInt = Build.VERSION.SDK_INT,
            canPostPromoted = canPromoteLiveUpdates(context),
            preferenceEnabled = featureEnabled,
        )
        val builder = NotificationCompat.Builder(context, LIVE_RESERVE_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ms_live_tv_24)
            .setContentTitle(context.getString(R.string.w8s_live_reserve_notif_title))
            .setContentText(context.getString(R.string.w8s_live_reserve_notif_text, cleanTitle, formattedTime))
            .setContentIntent(contentIntent)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setOngoing(promote)
            .setAutoCancel(!promote)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(state.timeoutMs)
            .setWhen(state.startAtMillis)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)

        if (!promote) {
            builder.setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    context.getString(R.string.w8s_live_reserve_notif_big, cleanTitle, formattedTime),
                ),
            )
        } else if (dismissIntent != null) {
            builder.addAction(
                R.drawable.ms_close_24,
                context.getString(R.string.live_update_reserve_action_dismiss),
                dismissIntent,
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            builder.setShortCriticalText(formatLiveUpdateReserveShortText(state.timeoutMs))
            if (promote) {
                builder.setRequestPromotedOngoing(true)
            }
        }

        return builder.build()
    }

    fun postPreviewNotification(
        context: Context,
        state: LiveUpdatePreviewState,
    ) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureLiveUpdateChannel(context)
        val clamped = state.progressPercent.coerceIn(0, 100)
        val contentText = when {
            clamped < 25 -> context.getString(R.string.live_update_preview_stage_prepare)
            clamped < 80 -> context.getString(R.string.live_update_preview_stage_active)
            else -> context.getString(R.string.live_update_preview_stage_finish)
        }
        val promote = resolveLiveUpdateShouldPromote(
            sdkInt = Build.VERSION.SDK_INT,
            canPostPromoted = canPromoteLiveUpdates(context),
            preferenceEnabled = true,
        )
        val launchIntent = PendingIntent.getActivity(
            context,
            PREVIEW_LIVE_UPDATE_NOTIFICATION_ID,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, LIVE_UPDATE_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ms_play_circle_24)
            .setContentTitle(context.getString(R.string.live_update_preview_title))
            .setContentText(contentText)
            .setContentIntent(launchIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, clamped, false)
            .addAction(
                R.drawable.ms_timer_24,
                context.getString(R.string.live_update_preview_action_extend),
                LiveUpdateActionReceiver.createPreviewActionPendingIntent(
                    context,
                    LiveUpdateActionReceiver.ACTION_PREVIEW_EXTEND,
                ),
            )
            .addAction(
                R.drawable.ms_close_24,
                context.getString(R.string.live_update_preview_action_dismiss),
                LiveUpdateActionReceiver.createPreviewActionPendingIntent(
                    context,
                    LiveUpdateActionReceiver.ACTION_PREVIEW_DISMISS,
                ),
            )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val (segments, points) = resolvePreviewProgressSegments()
            builder
                .setStyle(
                    buildProgressStyle(
                        context = context,
                        progressPercent = clamped,
                        indeterminate = false,
                        styledByProgress = true,
                        segments = segments,
                        points = points,
                        trackerIconRes = R.drawable.ms_play_circle_24,
                    ),
                )
                .setShortCriticalText(formatLiveUpdatePreviewShortText(state))
            if (promote) {
                builder.setRequestPromotedOngoing(true)
            }
        }

        manager.notify(PREVIEW_LIVE_UPDATE_NOTIFICATION_ID, builder.build())
    }

    fun cancelPreviewNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(PREVIEW_LIVE_UPDATE_NOTIFICATION_ID)
    }

    private fun buildProgressStyle(
        context: Context,
        progressPercent: Int,
        indeterminate: Boolean,
        styledByProgress: Boolean,
        segments: List<LiveUpdateProgressSegment>,
        points: List<LiveUpdateProgressPoint>,
        @DrawableRes trackerIconRes: Int?,
    ): NotificationCompat.ProgressStyle {
        val style = NotificationCompat.ProgressStyle()
            .setStyledByProgress(styledByProgress)
            .setProgressIndeterminate(indeterminate)
        if (!indeterminate) {
            style.setProgress(progressPercent.coerceIn(0, 100))
        }
        segments.forEach { segment ->
            if (segment.length > 0) {
                style.addProgressSegment(
                    NotificationCompat.ProgressStyle.Segment(segment.length)
                        .setColor(segment.colorArgb),
                )
            }
        }
        points.forEach { point ->
            val pos = point.position.coerceIn(0, 100)
            style.addProgressPoint(
                NotificationCompat.ProgressStyle.Point(pos)
                    .setColor(point.colorArgb),
            )
        }
        if (trackerIconRes != null) {
            runCatching {
                style.setProgressTrackerIcon(IconCompat.createWithResource(context, trackerIconRes))
            }
        }
        return style
    }

    private fun createDownloadListPendingIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        43_010,
        Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_PENDING_NAVIGATION_ROUTE, ScreenRoutes.DownloadList.route)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
