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
import com.android.purebilibili.plugin.sdk.CastPluginPlaybackState
import com.android.purebilibili.plugin.sdk.CastSessionAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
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

            ACTION_CAST_PLAY, ACTION_CAST_PAUSE, ACTION_CAST_STOP -> {
                val sessionId = intent.data?.lastPathSegment ?: return
                val action = when (intent.action) {
                    ACTION_CAST_PLAY -> CastSessionAction.PLAY
                    ACTION_CAST_PAUSE -> CastSessionAction.PAUSE
                    else -> CastSessionAction.STOP
                }
                val pendingResult = goAsync()
                AppScope.ioScope.launch {
                    try {
                        withTimeoutOrNull(8_000L) {
                            val activePlugin = PluginManager.getEnabledCastPlugins()
                                .firstOrNull { it.playbackState.value.matchesSession(sessionId) }
                            if (activePlugin != null) {
                                activePlugin.controlSession(sessionId, action).getOrThrow()
                            } else if (SsdpCastClient.playbackState.value.matchesSession(sessionId)) {
                                SsdpCastClient.controlSession(sessionId, action).getOrThrow()
                            }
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

    companion object {
        const val ACTION_DISMISS_LIVE_RESERVE =
            "com.android.purebilibili.action.LIVE_UPDATE_DISMISS_RESERVE"
        const val ACTION_CAST_PLAY = "com.android.purebilibili.action.LIVE_UPDATE_CAST_PLAY"
        const val ACTION_CAST_PAUSE = "com.android.purebilibili.action.LIVE_UPDATE_CAST_PAUSE"
        const val ACTION_CAST_STOP =
            "com.android.purebilibili.action.LIVE_UPDATE_CAST_STOP"

        private const val EXTRA_NOTIFICATION_ID = "notification_id"
        private const val EXTRA_NOTIFICATION_TAG = "notification_tag"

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
                0,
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
