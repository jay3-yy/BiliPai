package com.android.purebilibili.core.notification.liveupdate

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import com.android.purebilibili.MainActivity
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.feature.cast.SsdpCastClient
import com.android.purebilibili.plugin.sdk.CastPluginApi
import com.android.purebilibili.plugin.sdk.CastPluginPlaybackState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
internal object CastLiveUpdateCoordinator {

    private var monitorJob: Job? = null

    fun start(context: Context) {
        if (monitorJob?.isActive == true) return
        val appContext = context.applicationContext
        monitorJob = AppScope.ioScope.launch {
            var lastEmittedState: LiveUpdateCastState? = null
            var lastUpdatedElapsedMs = 0L

            combine(
                observeActiveCastPlaybackState(),
                LiveUpdatePreferences.observeSettings(appContext)
                    .map { it.isFeatureEnabled(LiveUpdateFeature.CAST) }
                    .distinctUntilChanged(),
            ) { activeState, castLiveUpdateEnabled ->
                activeState to castLiveUpdateEnabled
            }.collect { (activeState, castLiveUpdateEnabled) ->
                if (!activeState.isActive || !castLiveUpdateEnabled) {
                    if (lastEmittedState != null) {
                        lastEmittedState = null
                        lastUpdatedElapsedMs = 0L
                        LiveUpdateNotificationFactory.cancelCastNotification(appContext)
                    }
                    return@collect
                }

                if (!NotificationManagerCompat.from(appContext).areNotificationsEnabled()) {
                    return@collect
                }

                val nextState = LiveUpdateCastState(
                    title = activeState.title,
                    deviceLabel = activeState.deviceLabel,
                    isPlaying = activeState.isPlaying,
                    isBuffering = activeState.isBuffering,
                    currentPositionMs = activeState.currentPositionMs,
                    durationMs = activeState.durationMs,
                    sessionId = activeState.sessionId,
                    bufferedPositionMs = activeState.bufferedPositionMs,
                    canSeek = activeState.canSeek,
                )
                val nowElapsedMs = SystemClock.elapsedRealtime()
                if (!shouldEmitCastLiveUpdateNotification(
                        previous = lastEmittedState,
                        current = nextState,
                        lastUpdatedElapsedMs = lastUpdatedElapsedMs,
                        nowElapsedMs = nowElapsedMs,
                    )
                ) {
                    return@collect
                }

                runCatching {
                    LiveUpdateNotificationFactory.postCastNotification(
                        context = appContext,
                        state = nextState,
                        contentIntent = createLaunchAppPendingIntent(appContext),
                        togglePlayPauseIntent = nextState.sessionId?.let { sessionId ->
                            LiveUpdateActionReceiver.createCastActionPendingIntent(
                                appContext,
                                sessionId,
                                if (nextState.isPlaying) LiveUpdateActionReceiver.ACTION_CAST_PAUSE
                                else LiveUpdateActionReceiver.ACTION_CAST_PLAY,
                            )
                        },
                        seekForwardIntent = nextState.sessionId
                            ?.takeIf { nextState.canSeek && nextState.durationMs > 0L }
                            ?.let { sessionId ->
                                LiveUpdateActionReceiver.createCastActionPendingIntent(
                                    appContext,
                                    sessionId,
                                    LiveUpdateActionReceiver.ACTION_CAST_SEEK_FORWARD,
                                )
                            },
                        stopIntent = nextState.sessionId?.let { sessionId ->
                            LiveUpdateActionReceiver.createCastActionPendingIntent(
                                appContext,
                                sessionId,
                                LiveUpdateActionReceiver.ACTION_CAST_STOP,
                            )
                        },
                    )
                    lastEmittedState = nextState
                    lastUpdatedElapsedMs = nowElapsedMs
                }
            }
        }
    }

    private fun observeActiveCastPlaybackState(): Flow<CastPluginPlaybackState> {
        return PluginManager.pluginsFlow
            .map { infos ->
                infos.mapNotNull { info ->
                    if (info.enabled) info.plugin as? CastPluginApi else null
                }
            }
            .distinctUntilChanged()
            .flatMapLatest { castPlugins ->
                val flows = (castPlugins.map { it.playbackState } + SsdpCastClient.playbackState).distinct()
                combine(flows) { states ->
                    states.firstOrNull { it.isActive } ?: CastPluginPlaybackState()
                }
            }
            .distinctUntilChanged()
    }

    private fun createLaunchAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            LiveUpdateNotificationFactory.CAST_LIVE_UPDATE_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
