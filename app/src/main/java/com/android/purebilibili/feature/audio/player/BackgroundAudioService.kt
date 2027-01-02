@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.audio.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.LibraryResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionError
import com.android.purebilibili.R
import com.android.purebilibili.core.player.PlaybackHttpDataSourceFactory
import com.android.purebilibili.core.player.SharedPlaybackRepository
import com.android.purebilibili.core.player.SharedPlaybackRequest
import com.android.purebilibili.core.player.audio.AudioOutputDeviceInfo
import com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor
import com.android.purebilibili.core.player.audio.resolveRouteAwareAudioQualityPreference
import com.android.purebilibili.core.store.MultiProcessPreferences
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.MediaUtils
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.Dash
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.repository.SharedContentRepository
import com.android.purebilibili.feature.video.playback.audio.AUDIO_QUALITY_AUTO
import com.android.purebilibili.feature.video.playback.audio.isPremiumAudioPlaybackFailure
import com.android.purebilibili.feature.video.playback.audio.resolveAudioStreamSelection
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.core.notification.resolveAppNotificationSmallIconRes
import com.android.purebilibili.feature.video.player.SuperIslandDecoratingMediaNotificationProvider
import com.android.purebilibili.feature.video.player.resolveActivePlaybackLaunchIntent
import com.android.purebilibili.feature.video.player.resolveMediaItemSuperIslandShareData
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Owns only an audio renderer, a bounded transport queue and the system media session. */
class BackgroundAudioService : MediaLibraryService() {
    private var fairMemoryTrimReceiver: android.content.BroadcastReceiver? = null
    private var memoryTerminationCheckpointed = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var player: ExoPlayer
    private lateinit var session: MediaLibrarySession
    private val library by lazy { AudioMediaLibrary(this) }
    private var snapshot: BackgroundAudioSnapshot? = null
    private var preparing: SettableFuture<SessionResult>? = null
    private var nextLoad: Job? = null
    private var errorRecovery: Job? = null
    private var retriedMediaId: String? = null
    private var pauseRelease: Job? = null
    private var sleepTimerJob: Job? = null
    private val sleepVolumeFadeController = PlayerVolumeFadeController()
    private val resumeVolumeFadeController = PlayerVolumeFadeController()
    private var resumeFadeJob: Job? = null
    private val bluetoothMediaButtonSeekTracker =
        com.android.purebilibili.core.player.audio.BluetoothMediaButtonSeekTracker()
    private var lastAudioOutputDevice = AudioOutputDeviceInfo.UNKNOWN
    private val audioSessionId = MutableStateFlow(C.AUDIO_SESSION_ID_UNSET)
    private val routeAudioQualityChanges = Channel<Unit>(Channel.CONFLATED)
    private var headphoneHiResPolicyEnabled = false
    private var replacingCurrentAudio = false
    private val audioEffectController = com.android.purebilibili.core.player.audio.PlayerAudioEffectController()
    // 音频线程的 LoudnessNormalizationAudioProcessor 会读取响度均衡开关。
    @Volatile
    private var audioEffectPrefs = BackgroundAudioEffectPreferences()
    private val sleepTimerFadeConfigState = MutableStateFlow<SleepTimerFadeConfig?>(null)
    private var audioEffectPrefsLoaded = false
    private var routeLimitedAmplification = false
    private var superIslandMediaShareEnabled = false
    private var generation = 0L
    private var libraryRequestGeneration = 0L
    private var playedMs = 0L
    private var lastPlayTick = android.os.SystemClock.elapsedRealtime()
    private var wasPlaying = false
    private var historyStartedAt = System.currentTimeMillis() / 1000L
    private var committed = false
    private var libraryPlaybackOwned = false
    private var nativeReleased = false
    private var taskRemoved = false
    private var restoring: Job? = null
    private val stateStore by lazy { MultiProcessPreferences.get(this, "background_audio") }
    private val snapshotKey = stringPreferencesKey("snapshot")
    private val persistenceMutex = Mutex()

    override fun onCreate() {
        super.onCreate()
        SharedContentRepository.limitDetailsForAudioProcess()
        fairMemoryTrimReceiver = com.android.purebilibili.core.lifecycle.registerFairMemoryReceiver(
            context = this,
            scope = scope,
            trim = {
                // 仅清本进程可重建的详情缓存，保持当前曲目、队列和音频缓冲连续。
                SharedContentRepository.clearDetailCache()
            },
            checkpoint = {
                withContext(Dispatchers.Main.immediate) {
                    memoryTerminationCheckpointed = true
                    persist()
                }
            },
        )
        // 使用独立于 API 客户端的 playback 传输工厂：避免与主进程共用单进程 okhttp_cache、
        // 避免 BrotliInterceptor 改写无 Range 媒体请求，并补齐浏览器 User-Agent 与代理选路。
        val http = PlaybackHttpDataSourceFactory.create(
            mapOf(
                "Referer" to "https://www.bilibili.com/",
                "User-Agent" to BACKGROUND_AUDIO_USER_AGENT,
            )
        )
        player = ExoPlayer.Builder(this,
            com.android.purebilibili.core.player.LoudnessAwareRenderersFactory(
                context = this,
                enabled = { audioEffectPrefs.loudnessNormalizationEnabled },
            )
                .setExtensionRendererMode(androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON))
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, http)))
            .setLoadControl(androidx.media3.exoplayer.DefaultLoadControl.Builder()
                .setBufferDurationsMs(10_000, 30_000, 1000, 2000)
                .setTargetBufferBytes(4 * 1024 * 1024)
                .setPrioritizeTimeOverSizeThresholds(false).build())
            .experimentalSetDynamicSchedulingEnabled(true)
            .build().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), audioEffectPrefs.audioFocusEnabled)
                setHandleAudioBecomingNoisy(true)
                setWakeMode(C.WAKE_MODE_NETWORK)
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true).build()
                addListener(listener)
            }
        audioSessionId.value = player.audioSessionId
        session = MediaLibrarySession.Builder(this, player, callback).build()
        updateSessionActivity(null)
        setMediaNotificationProvider(
            SuperIslandDecoratingMediaNotificationProvider(
                context = this,
                delegate = DefaultMediaNotificationProvider.Builder(this)
                    .setNotificationId(NOTIFICATION_ID)
                    .setChannelId(CHANNEL_ID)
                    .build(),
                shareDataProvider = { mediaSession ->
                    if (!superIslandMediaShareEnabled) {
                        null
                    } else {
                        val currentItem = snapshot?.current
                        if (currentItem?.isLocalAudio == true) {
                            null
                        } else {
                            resolveMediaItemSuperIslandShareData(
                                mediaItem = mediaSession.player.currentMediaItem,
                                fallbackBvid = currentItem?.bvid,
                                fallbackTitle = currentItem?.title.orEmpty(),
                                fallbackOwner = currentItem?.owner.orEmpty(),
                            )
                        }
                    }
                },
                smallIconResProvider = { resolveAppNotificationSmallIconRes(this) },
            )
        )
        scope.launch {
            var ticks = 0
            while (isActive) {
                delay(5000L)
                if (nativeReleased) break
                updateWatchTime()
                if (committed) {
                    try {
                        persist()
                        if (++ticks % 6 == 0) reportHistory()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // A temporary storage/network failure must not stop audio playback.
                    }
                }
            }
        }
        com.android.purebilibili.core.notification.liveupdate.LiveUpdatePreferences
            .startSync(this@BackgroundAudioService)
        scope.launch {
            com.android.purebilibili.core.notification.liveupdate.LiveUpdatePreferences
                .observeSettings(this@BackgroundAudioService)
                .map { it.isFeatureEnabled(com.android.purebilibili.core.notification.liveupdate.LiveUpdateFeature.SLEEP_TIMER) }
                .distinctUntilChanged()
                .drop(1)
                .collect { sleepLiveUpdateEnabled ->
                    if (!committed || snapshot?.sleepTimer == null) return@collect
                    if (!sleepLiveUpdateEnabled) {
                        com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
                            .cancelSleepTimerNotification(this@BackgroundAudioService)
                    } else {
                        scheduleSleepCountdown()
                    }
                }
        }
        scope.launch {
            SystemMediaPreferences.observeAudioEffectPreferences(this@BackgroundAudioService).collect { prefs ->
                if (prefs.amplification != audioEffectPrefs.amplification || !prefs.bluetoothSafeGainEnabled) {
                    routeLimitedAmplification = !audioEffectPrefsLoaded && prefs.bluetoothSafeGainEnabled &&
                        lastAudioOutputDevice.isHeadphoneLike && prefs.amplification > 1.01f
                }
                val audioFocusChanged = !audioEffectPrefsLoaded || prefs.audioFocusEnabled != audioEffectPrefs.audioFocusEnabled
                audioEffectPrefsLoaded = true
                audioEffectPrefs = prefs
                if (!prefs.bluetoothDisconnectRewindEnabled) bluetoothDisconnectRewindTracker.clear()
                com.android.purebilibili.core.player.HiResCompatibleRenderersFactory.updateMonoAudioEnabled(
                    prefs.monoAudioEnabled
                )
                if (audioFocusChanged && !nativeReleased && ::player.isInitialized) {
                    player.setAudioAttributes(
                        AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                        prefs.audioFocusEnabled,
                    )
                }
                applyAudioHardwarePipeline()
            }
        }
        scope.launch {
            AudioOutputRouteMonitor.observeRouteForSession(audioSessionId)
                .collect { currentDevice ->
                    bluetoothDisconnectRewindTracker.onRouteChanged(currentDevice, android.os.SystemClock.elapsedRealtime())
                    if (currentDevice == AudioOutputDeviceInfo.UNKNOWN || nativeReleased) return@collect
                    routeAudioQualityChanges.trySend(Unit)
                    if (currentDevice == lastAudioOutputDevice) return@collect
                    val previousDevice = lastAudioOutputDevice
                    lastAudioOutputDevice = currentDevice
                    if (com.android.purebilibili.core.player.audio.shouldResetAmplificationForRouteTransition(
                            previousDevice, currentDevice, audioEffectPrefs.amplification, audioEffectPrefs.bluetoothSafeGainEnabled,
                        )
                    ) {
                        routeLimitedAmplification = true
                    }
                    applyAudioHardwarePipeline()
                    if (com.android.purebilibili.core.player.audio.isScoToMediaRecovery(previousDevice, currentDevice) &&
                        player.isPlaying
                    ) triggerSmoothResumeFadeIn()
                }
        }
        scope.launch {
            SystemMediaPreferences.observeHeadphoneHiResPolicyEnabled(this@BackgroundAudioService).collect { enabled ->
                headphoneHiResPolicyEnabled = enabled
                routeAudioQualityChanges.trySend(Unit)
            }
        }
        scope.launch {
            routeAudioQualityChanges.receiveAsFlow().collectLatest {
                delay(150)
                try {
                    applyAudioQualityForCurrentOutput()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Logger.w("BackgroundAudio", "Unable to resolve audio for the current output", error)
                }
            }
        }
        scope.launch {
            SystemMediaPreferences.observeSuperIslandMediaShareEnabled(this@BackgroundAudioService).collect { enabled ->
                if (superIslandMediaShareEnabled == enabled) return@collect
                superIslandMediaShareEnabled = enabled
                triggerNotificationUpdate()
            }
        }
        scope.launch {
            var isInitialFadeEmit = true
            SystemMediaPreferences.observeSleepTimerFadePreferences(this@BackgroundAudioService).collect { fadeConfig ->
                val skipInitialOverwrite = isInitialFadeEmit && sleepTimerFadeConfigState.value != null
                isInitialFadeEmit = false
                if (skipInitialOverwrite) return@collect
                sleepTimerFadeConfigState.value = fadeConfig
                val current = snapshot ?: return@collect
                if (current.sleepTimerFadeEnabled != fadeConfig.fadeEnabled ||
                    current.sleepTimerFadeDurationSec != fadeConfig.fadeDurationSec
                ) {
                    snapshot = current.copy(
                        sleepTimerFadeEnabled = fadeConfig.fadeEnabled,
                        sleepTimerFadeDurationSec = fadeConfig.fadeDurationSec,
                    )
                }
            }
        }
        scope.launch {
            combine(
                SettingsManager.getAppIcon(this@BackgroundAudioService),
                SettingsManager.getAppIconDarkOverrideEnabled(this@BackgroundAudioService),
                SettingsManager.getAppIconDark(this@BackgroundAudioService),
            ) { lightIcon, darkOverride, darkIcon ->
                Triple(lightIcon, darkOverride, darkIcon)
            }.drop(1).collect {
                triggerNotificationUpdate()
            }
        }
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            TokenManager.observeServiceSession(this@BackgroundAudioService) {
                val current = snapshot
                if (current != null && current.accountMid != TokenManager.midCache) {
                    scope.launch { closeSession() }
                }
            }
        }
    }

    private fun updateSessionActivity(bvid: String?) {
        session.setSessionActivity(PendingIntent.getActivity(
            this, 1, resolveActivePlaybackLaunchIntent(this, bvid),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ))
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        session.takeUnless { taskRemoved || nativeReleased }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (taskRemoved || nativeReleased) return START_NOT_STICKY
        val incomingAction = intent?.action
        if (incomingAction == com.android.purebilibili.core.notification.liveupdate.LiveUpdateActionReceiver.ACTION_SLEEP_EXTEND_15M ||
            incomingAction == com.android.purebilibili.core.notification.liveupdate.LiveUpdateActionReceiver.ACTION_SLEEP_TOGGLE_AFTER_CURRENT ||
            incomingAction == com.android.purebilibili.core.notification.liveupdate.LiveUpdateActionReceiver.ACTION_SLEEP_CANCEL
        ) {
            handleSleepTimerLiveUpdateAction(incomingAction)
            return START_STICKY
        }
        if (incomingAction == ACTION_PROMOTE || intent == null) {
            try {
                val manager = getSystemService(NotificationManager::class.java)
                manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, getString(R.string.w13_aud_bg_channel), NotificationManager.IMPORTANCE_LOW))
                ServiceCompat.startForeground(this, NOTIFICATION_ID,
                    NotificationCompat.Builder(this, CHANNEL_ID).setSmallIcon(resolveAppNotificationSmallIconRes(this))
                        .setContentTitle("BiliPai").setContentText(getString(R.string.w13_aud_preparing_bg))
                        .setSilent(true).setOngoing(true).build(),
                    if (android.os.Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0)
            } catch (e: Exception) {
                Logger.e("BackgroundAudioService", "Failed to promote background audio service to foreground", e)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        if (intent == null && snapshot == null) restoring = scope.launch {
            val saved = stateStore.data.first()[snapshotKey]?.let {
                runCatching { backgroundAudioJson.decodeFromString(BackgroundAudioSnapshot.serializer(), it) }.getOrNull()
            }
            if (saved == null || !saved.playing) closeSession() else {
                try {
                    prepare(saved.copy(audioUrl = ""), resume = true)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    closeSession()
                }
            }
        }
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    private fun <T> mediaFuture(block: suspend () -> T): ListenableFuture<T> {
        val result = SettableFuture.create<T>()
        val job = scope.launch {
            try { result.set(block()) }
            catch (cancelled: CancellationException) { result.cancel(false); throw cancelled }
            catch (error: Exception) { result.setException(error) }
        }
        result.addListener({ if (result.isCancelled) job.cancel() }, { it.run() })
        return result
    }

    private suspend fun libraryChildren(parentId: String): List<MediaItem> {
        if (parentId == AudioMediaLibrary.ROOT) {
            return buildList {
                add(library.folder(AudioMediaLibrary.QUEUE))
                if (library.hasLocalTracks()) {
                    add(library.folder(AudioMediaLibrary.LOCAL))
                }
                add(library.folder(AudioMediaLibrary.LATER))
            }
        }
        val page = library.entries(parentId, currentSnapshot())
        return page.entries.map { library.item(parentId, it) } + listOfNotNull(page.nextParent?.let(library::folder))
    }

    private suspend fun resolveLibraryPlayback(id: String?, requestedPosition: Long): MediaSession.MediaItemsWithStartPosition {
        val ticket = ++libraryRequestGeneration
        restoring?.join()
        check(!SystemMediaPreferences.libraryProtected(this)) { getString(R.string.audio_library_locked) }
        val saved = currentSnapshot() ?: library.saved()
        val request = if (id == null) {
            checkNotNull(saved) { getString(R.string.audio_library_empty) }
        } else {
            val parent = id.substringBefore('/')
            val queue = library.entries(parent, currentSnapshot()).entries
            val index = findAudioLibraryEntryIndex(parent, queue, id)
            require(index >= 0) { "Media item is no longer available" }
            selectAudioLibraryRequest(saved, queue, index, TokenManager.midCache)
        }
        if (committed) persist()
        check(ticket == libraryRequestGeneration && !nativeReleased) { "Playback request superseded" }
        nextLoad?.cancel()
        errorRecovery?.cancel()
        retriedMediaId = null
        pauseRelease?.cancel()
        val resolved = resolve(request.index, request)
        val selected = checkNotNull(request.current)
        val cid = checkNotNull(resolved.mediaMetadata.extras).getLong("cid")
        val checkpoint = com.android.purebilibili.core.store.AudioPlaybackProgressStore.read(
            this, request.accountMid ?: 0L, selected.bvid, cid)
        check(ticket == libraryRequestGeneration && !nativeReleased) { "Playback request superseded" }
        generation++
        val reportHistory = SystemMediaPreferences.reportHistory(this)
        TokenManager.refreshServiceSession(this)
        check(request.accountMid == TokenManager.midCache && ticket == libraryRequestGeneration && !nativeReleased)
        memoryTerminationCheckpointed = false
        val queue = request.queue.toMutableList().also { it[request.index] = selected.copy(cid = cid) }
        val next = request.copy(queue = queue, audioUrl = "", reportHistory = reportHistory)
        snapshot = next
        committed = true
        libraryPlaybackOwned = true
        cancelSmoothResumeFadeIn()
        bluetoothDisconnectRewindTracker.clear()
        val handleAudioFocus = SystemMediaPreferences.audioFocusEnabled(this)
        player.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), handleAudioFocus)
        player.volume = request.volume
        player.setPlaybackSpeed(request.speed)
        applySleepPlaybackMode(next)
        scheduleSleepCountdown()
        updateSessionActivity(selected.bvid)
        val sameSavedPart = saved?.current?.let { it.bvid == selected.bvid && it.cid == cid } == true
        val resumePosition = if (sameSavedPart) request.positionMs else checkpoint?.positionMs ?: request.positionMs
        val position = if (requestedPosition == C.TIME_UNSET) resumePosition else requestedPosition
        return MediaSession.MediaItemsWithStartPosition(listOf(resolved), 0, position)
    }

    private val callback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(session: MediaLibrarySession, browser: MediaSession.ControllerInfo,
            params: LibraryParams?): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(LibraryResult.ofItem(library.folder(AudioMediaLibrary.ROOT), params))

        override fun onGetChildren(session: MediaLibrarySession, browser: MediaSession.ControllerInfo,
            parentId: String, page: Int, pageSize: Int, params: LibraryParams?): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = mediaFuture {
            try {
                require(page >= 0 && pageSize > 0)
                val children = libraryChildren(parentId)
                val start = (page.toLong() * pageSize).coerceAtMost(children.size.toLong()).toInt()
                LibraryResult.ofItemList(children.subList(start, (start.toLong() + pageSize).coerceAtMost(children.size.toLong()).toInt()), params)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                Logger.w("AudioLibrary", "Cannot load media directory", error)
                LibraryResult.ofError<ImmutableList<MediaItem>>(SessionError(SessionResult.RESULT_ERROR_IO,
                    error.message ?: getString(R.string.playback_widget_error), Bundle.EMPTY))
            }
        }

        override fun onGetItem(session: MediaLibrarySession, browser: MediaSession.ControllerInfo,
            mediaId: String): ListenableFuture<LibraryResult<MediaItem>> = mediaFuture {
            if (!mediaId.contains('/')) LibraryResult.ofItem(library.folder(mediaId), null)
            else libraryChildren(mediaId.substringBefore('/')).firstOrNull { it.mediaId == mediaId }
                ?.let { LibraryResult.ofItem(it, null) }
                ?: LibraryResult.ofError<MediaItem>(SessionResult.RESULT_ERROR_BAD_VALUE)
        }

        override fun onAddMediaItems(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> = mediaFuture {
            val resolved = ArrayList<MediaItem>(mediaItems.size)
            for (item in mediaItems) {
                if (item.localConfiguration != null) {
                    resolved += item
                } else {
                    resolved += resolveLibraryPlayback(item.mediaId, C.TIME_UNSET).mediaItems
                }
            }
            resolved
        }

        override fun onSetMediaItems(session: MediaSession, controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = mediaFuture {
            val targetId = resolveRequestedLibraryMediaId(mediaItems.map { it.mediaId }, startIndex)
            resolveLibraryPlayback(targetId, startPositionMs)
        }

        override fun onPlaybackResumption(session: MediaSession, controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = mediaFuture {
            if (isForPlayback) resolveLibraryPlayback(null, C.TIME_UNSET)
            else {
                check(!SystemMediaPreferences.libraryProtected(this@BackgroundAudioService)) { getString(R.string.audio_library_locked) }
                val saved = checkNotNull(currentSnapshot() ?: library.saved()) { getString(R.string.audio_library_empty) }
                MediaSession.MediaItemsWithStartPosition(listOf(library.item(AudioMediaLibrary.QUEUE, checkNotNull(saved.current))), 0, saved.positionMs)
            }
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: android.content.Intent,
        ): Boolean {
            val keyEvent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(android.content.Intent.EXTRA_KEY_EVENT, android.view.KeyEvent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(android.content.Intent.EXTRA_KEY_EVENT) as? android.view.KeyEvent
            }
            if (keyEvent != null &&
                (keyEvent.keyCode == android.view.KeyEvent.KEYCODE_MEDIA_NEXT ||
                    keyEvent.keyCode == android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS) &&
                !nativeReleased && ::player.isInitialized
            ) {
                val isNext = keyEvent.keyCode == android.view.KeyEvent.KEYCODE_MEDIA_NEXT
                val navAction = com.android.purebilibili.core.player.audio.resolveBluetoothNavigationAction(
                    isNext = isNext,
                    behavior = audioEffectPrefs.bluetoothMediaButtonBehavior,
                    hasQueueNavigation = if (isNext) player.hasNextMediaItem() else player.hasPreviousMediaItem(),
                    isLiveMode = false,
                )
                val isSeekNavigation =
                    navAction == com.android.purebilibili.core.player.audio.BluetoothNavigationAction.SEEK_FORWARD_15S ||
                        navAction == com.android.purebilibili.core.player.audio.BluetoothNavigationAction.SEEK_BACKWARD_15S
                when (
                    bluetoothMediaButtonSeekTracker.onKeyEvent(
                        keyCode = keyEvent.keyCode,
                        action = keyEvent.action,
                        repeatCount = keyEvent.repeatCount,
                        isSeekNavigation = isSeekNavigation,
                    )
                ) {
                    com.android.purebilibili.core.player.audio.BluetoothMediaButtonDecision.CONSUME_AND_SEEK -> {
                        val deltaMs = if (navAction == com.android.purebilibili.core.player.audio.BluetoothNavigationAction.SEEK_FORWARD_15S) {
                            com.android.purebilibili.core.player.audio.BLUETOOTH_MEDIA_SEEK_STEP_MS
                        } else {
                            -com.android.purebilibili.core.player.audio.BLUETOOTH_MEDIA_SEEK_STEP_MS
                        }
                        if (!player.isCurrentMediaItemSeekable) return true
                        val current = player.currentPosition.coerceAtLeast(0L)
                        val duration = player.duration
                        val target = if (duration > 0L) (current + deltaMs).coerceIn(0L, duration) else (current + deltaMs).coerceAtLeast(0L)
                        player.seekTo(target)
                        return true
                    }
                    com.android.purebilibili.core.player.audio.BluetoothMediaButtonDecision.CONSUME_ONLY -> {
                        return true
                    }
                    com.android.purebilibili.core.player.audio.BluetoothMediaButtonDecision.PASS_THROUGH -> Unit
                }
            }
            return super.onMediaButtonEvent(session, controllerInfo, intent)
        }

        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            if (taskRemoved || nativeReleased) return MediaSession.ConnectionResult.reject()
            val verifiedAuto = session.isAutoCompanionController(controller) &&
                packageManager.checkSignatures(controller.packageName, "com.google.android.gms") ==
                android.content.pm.PackageManager.SIGNATURE_MATCH
            if (controller.uid != android.os.Process.myUid() && !controller.isTrusted && !verifiedAuto) {
                return MediaSession.ConnectionResult.reject()
            }
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
            if (controller.uid == android.os.Process.myUid()) {
                listOf(AUDIO_PREPARE, AUDIO_COMMIT, AUDIO_RETURN, AUDIO_SNAPSHOT, AUDIO_CLOSE, AUDIO_TRANSPORT, AUDIO_SLEEP_TIMER)
                    .forEach { commands.add(SessionCommand(it, Bundle.EMPTY)) }
            }
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands.build()).build()
        }

        override fun onCustomCommand(
            session: MediaSession, controller: MediaSession.ControllerInfo,
            command: SessionCommand, args: Bundle
        ): ListenableFuture<SessionResult> {
            val result = SettableFuture.create<SessionResult>()
            if (taskRemoved || nativeReleased) {
                result.set(SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE))
                return result
            }
            scope.launch {
                try {
                    when (command.customAction) {
                        AUDIO_PREPARE -> {
                            val request = requireNotNull(args.audioSnapshot())
                            require(request.queue.size in 1..128 && request.current != null)
                            preparing?.set(SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE))
                            preparing = result
                            prepare(request, resume = false)
                            return@launch
                        }
                        AUDIO_COMMIT -> {
                            check(snapshot != null && player.playbackState == Player.STATE_READY)
                            committed = true
                            player.seekTo(args.getLong("position_ms", player.currentPosition))
                            if (expireSleepCountdown()) {
                                listener.onIsPlayingChanged(false)
                            } else {
                                player.play()
                            }
                            scheduleSleepCountdown()
                            persist()
                            prefetchNext()
                        }
                        AUDIO_RETURN -> {
                            restoring?.join()
                            expireSleepCountdown()
                            persist()
                            val state = currentSnapshot()
                            committed = false
                            player.pause()
                            result.set(SessionResult(SessionResult.RESULT_SUCCESS, state?.toAudioBundle() ?: Bundle.EMPTY))
                            closeSession()
                            return@launch
                        }
                        AUDIO_SNAPSHOT -> {
                            restoring?.join()
                            if (committed) expireSleepCountdown()
                            result.set(SessionResult(SessionResult.RESULT_SUCCESS, currentSnapshot()?.toAudioBundle() ?: Bundle.EMPTY))
                            return@launch
                        }
                        AUDIO_TRANSPORT -> {
                            val current = checkNotNull(snapshot)
                            val mode = PlayMode.valueOf(checkNotNull(args.getString("mode")))
                            val queue = args.getString("queue")?.let {
                                backgroundAudioJson.decodeFromString(
                                    kotlinx.serialization.builtins.ListSerializer(
                                        com.android.purebilibili.feature.video.player.PlaylistItem.serializer()
                                    ), it
                                )
                            }?.takeIf { entries -> entries.size in 1..128 && entries.none { it.isBangumi || it.bvid.isBlank() } &&
                                entries.distinctBy { it.bvid to it.cid }.size == entries.size }
                            val currentEntry = current.current
                            val newIndex = queue?.let { entries ->
                                currentEntry?.let { entry ->
                                    entries.indexOfFirst {
                                        it.bvid == entry.bvid && entry.cid > 0L && it.cid == entry.cid
                                    }.takeIf { it >= 0 }
                                        ?: entries.indexOfFirst { it.bvid == entry.bvid }
                                }
                            }
                            val savedMode = args.getString("saved_mode")?.let { value ->
                                com.android.purebilibili.feature.video.player.PlayMode.entries.firstOrNull { it.name == value }
                            } ?: current.savedPlayMode
                            val next = current.copy(playMode = mode, shuffle = args.getBoolean("shuffle"),
                                savedPlayMode = savedMode,
                                savedShuffle = if (args.containsKey("saved_shuffle")) args.getBoolean("saved_shuffle") else current.savedShuffle,
                                reportHistory = args.getBoolean("report_history", current.reportHistory),
                                queue = queue?.takeIf { newIndex != null && newIndex >= 0 } ?: current.queue,
                                index = newIndex?.takeIf { it >= 0 } ?: current.index)
                            snapshot = next
                            if (next.queue != current.queue || next.playMode != current.playMode || next.shuffle != current.shuffle) {
                                generation++
                                nextLoad?.cancel()
                                if (player.mediaItemCount > player.currentMediaItemIndex + 1) {
                                    player.removeMediaItems(player.currentMediaItemIndex + 1, player.mediaItemCount)
                                }
                                if (player.currentMediaItemIndex > 0) player.removeMediaItems(0, player.currentMediaItemIndex)
                                applySleepPlaybackMode(next)
                                prefetchNext()
                            }
                            persist()
                        }
                        AUDIO_SLEEP_TIMER -> {
                            val current = checkNotNull(snapshot)
                            val timer = args.getString("sleep_timer")?.let { raw ->
                                runCatching {
                                    backgroundAudioJson.decodeFromString(PlaybackSleepTimer.serializer(), raw)
                                }.getOrNull()
                            }
                            val fadeEnabled = args.getBoolean("fade_enabled", current.sleepTimerFadeEnabled)
                            val fadeDurationSec = normalizeSleepTimerFadeDurationSec(
                                args.getInt("fade_duration_sec", current.sleepTimerFadeDurationSec)
                            )
                            sleepTimerFadeConfigState.value = SleepTimerFadeConfig(
                                fadeEnabled = fadeEnabled,
                                fadeDurationSec = fadeDurationSec,
                            )
                            val next = current.copy(
                                sleepTimer = timer,
                                sleepTimerFadeEnabled = fadeEnabled,
                                sleepTimerFadeDurationSec = fadeDurationSec,
                            )
                            snapshot = next
                            applySleepPlaybackMode(next)
                            scheduleSleepCountdown()
                            persist()
                        }
                        AUDIO_CLOSE -> closeSession()
                        else -> error("Unsupported audio command")
                    }
                    result.set(SessionResult(SessionResult.RESULT_SUCCESS))
                } catch (e: CancellationException) {
                    result.cancel(false)
                    throw e
                } catch (e: Exception) {
                    preparing = null
                    result.set(SessionResult(SessionResult.RESULT_ERROR_UNKNOWN))
                    closeSession()
                }
            }
            return result
        }
    }

    private suspend fun prepare(request: BackgroundAudioSnapshot, resume: Boolean) {
        libraryPlaybackOwned = false
        libraryRequestGeneration++
        if (committed) persist()
        TokenManager.refreshServiceSession(this)
        check(request.accountMid == TokenManager.midCache)
        memoryTerminationCheckpointed = false
        generation++
        nextLoad?.cancel()
        errorRecovery?.cancel()
        retriedMediaId = null
        sleepTimerJob?.cancel()
        cancelSmoothResumeFadeIn()
        bluetoothDisconnectRewindTracker.clear()
        sleepVolumeFadeController.cancelAndRestore(player)
        snapshot = request
        committed = resume
        val item = request.current ?: error("Missing audio entry")
        updateSessionActivity(item.bvid)
        val media = if (item.isLocalAudio) {
            buildLocalAudioMediaItem(request.index, item, request.audioUrl)
        } else if (request.audioUrl.isNotBlank()) {
            mediaItem(request.index, item, request.audioUrl, AudioSource(
                requestedQuality = request.preparedAudioQualityPreference ?: request.audioQuality,
                selectedQuality = request.audioQuality,
                manualOutputDeviceId = request.manualAudioQualityOutputDeviceId,
            ))
        } else {
            resolve(request.index)
        }
        player.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), request.handleAudioFocus)
        player.volume = request.volume.coerceIn(0f, 1f)
        player.setMediaItem(media, request.positionMs.coerceAtLeast(0L))
        player.setPlaybackSpeed(request.speed.coerceIn(0.25f, 4f))
        applySleepPlaybackMode(request)
        player.playWhenReady = resume && !expireSleepCountdown()
        scheduleSleepCountdown()
        player.prepare()
    }

    private fun applySleepPlaybackMode(state: BackgroundAudioSnapshot) {
        val stopAfterCurrent = state.sleepTimer is PlaybackSleepTimer.AfterCurrent
        player.setPauseAtEndOfMediaItems(stopAfterCurrent)
        val repeatCurrent = state.playMode == PlayMode.REPEAT_ONE ||
            (state.queue.size == 1 && state.playMode == PlayMode.REPEAT_ALL)
        player.repeatMode = if (!stopAfterCurrent && repeatCurrent) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    private fun handleSleepTimerLiveUpdateAction(action: String) {
        val current = snapshot ?: return
        if (!committed) return
        val nextTimer: PlaybackSleepTimer? = when (action) {
            com.android.purebilibili.core.notification.liveupdate.LiveUpdateActionReceiver.ACTION_SLEEP_EXTEND_15M -> {
                val now = android.os.SystemClock.elapsedRealtime()
                val existing = current.sleepTimer as? PlaybackSleepTimer.Countdown
                val baseRemainingMs = existing?.let { (it.deadlineMs - now).coerceAtLeast(0L) } ?: 0L
                val newRemainingMs = baseRemainingMs + 15 * 60_000L
                val totalMinutes = ((newRemainingMs + 59_999L) / 60_000L).toInt().coerceAtLeast(15)
                PlaybackSleepTimer.Countdown(minutes = totalMinutes, deadlineMs = now + newRemainingMs)
            }
            com.android.purebilibili.core.notification.liveupdate.LiveUpdateActionReceiver.ACTION_SLEEP_TOGGLE_AFTER_CURRENT -> {
                val activeItem = current.current ?: return
                PlaybackSleepTimer.AfterCurrent(bvid = activeItem.bvid, cid = activeItem.cid)
            }
            com.android.purebilibili.core.notification.liveupdate.LiveUpdateActionReceiver.ACTION_SLEEP_CANCEL -> null
            else -> return
        }
        val next = current.copy(sleepTimer = nextTimer)
        snapshot = next
        applySleepPlaybackMode(next)
        scheduleSleepCountdown()
        if (nextTimer != null && !player.playWhenReady) {
            player.playWhenReady = true
        }
        scope.launch { persist() }
    }

    private fun scheduleSleepCountdown() {
        sleepTimerJob?.cancel()
        sleepVolumeFadeController.cancelAndRestore(player)
        val currentSnapshot = snapshot
        val timer = currentSnapshot?.sleepTimer
        if (!committed || timer == null) {
            com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
                .cancelSleepTimerNotification(this)
            sleepTimerJob = null
            return
        }
        val currentTitle = currentSnapshot.current?.title.orEmpty()
        val launchIntent = PendingIntent.getActivity(
            this@BackgroundAudioService,
            com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
                .SLEEP_TIMER_LIVE_UPDATE_NOTIFICATION_ID,
            resolveActivePlaybackLaunchIntent(this@BackgroundAudioService, currentSnapshot.current?.bvid),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (timer is PlaybackSleepTimer.AfterCurrent) {
            sleepTimerJob = scope.launch {
                var lastKey: Pair<String, Int?>? = null
                while (isActive) {
                    val activeState = snapshot
                    if (activeState?.sleepTimer != timer || !committed) break
                    val durationMs = player.duration.takeIf { it > 0L } ?: 0L
                    val posMs = player.currentPosition.coerceAtLeast(0L)
                    val progressPct = if (durationMs > 0L) {
                        ((posMs.coerceIn(0L, durationMs) * 100L) / durationMs).toInt().coerceIn(0, 100)
                    } else null
                    val title = activeState.current?.title.orEmpty()
                    val key = title to progressPct
                    if (key != lastKey) {
                        lastKey = key
                        com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
                            .postSleepTimerNotification(
                                context = this@BackgroundAudioService,
                                state = com.android.purebilibili.core.notification.liveupdate.LiveUpdateSleepTimerState(
                                    title = title,
                                    deadlineEpochMs = 0L,
                                    remainingMinutes = 0,
                                    fadingOut = false,
                                    mode = com.android.purebilibili.core.notification.liveupdate.LiveUpdateSleepMode.AFTER_CURRENT,
                                    mediaProgressPercent = progressPct,
                                ),
                                contentIntent = launchIntent,
                                routeToBackgroundService = true,
                            )
                    }
                    delay(10_000L)
                }
            }
            return
        }
        val countdown = timer as? PlaybackSleepTimer.Countdown ?: return
        sleepTimerJob = scope.launch {
            val remainingBeforeFade = (countdown.deadlineMs - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            fun postCountdownCapsule(remainingMs: Long, fadingOut: Boolean) {
                val mins = ((remainingMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
                com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
                    .postSleepTimerNotification(
                        context = this@BackgroundAudioService,
                        state = com.android.purebilibili.core.notification.liveupdate.LiveUpdateSleepTimerState(
                            title = snapshot?.current?.title.orEmpty().ifEmpty { currentTitle },
                            deadlineEpochMs = System.currentTimeMillis() + remainingMs,
                            remainingMinutes = mins,
                            fadingOut = fadingOut,
                            mode = com.android.purebilibili.core.notification.liveupdate.LiveUpdateSleepMode.COUNTDOWN,
                            totalMinutes = countdown.minutes.coerceAtLeast(1),
                            remainingMs = remainingMs,
                        ),
                        contentIntent = launchIntent,
                        routeToBackgroundService = true,
                    )
            }
            postCountdownCapsule(remainingBeforeFade, fadingOut = false)
            val tickerJob = launch {
                while (isActive) {
                    val leftMs = (countdown.deadlineMs - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    val nextDelay = com.android.purebilibili.core.notification.liveupdate
                        .resolveSleepTimerNextTickDelayMs(leftMs) ?: break
                    delay(nextDelay)
                    if (snapshot?.sleepTimer != countdown) break
                    val updatedLeft = (countdown.deadlineMs - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    if (updatedLeft <= 0L) break
                    postCountdownCapsule(updatedLeft, fadingOut = false)
                }
            }
            try {
                val initialConfig = sleepTimerFadeConfigState.value ?: SleepTimerFadeConfig(
                    fadeEnabled = currentSnapshot.sleepTimerFadeEnabled,
                    fadeDurationSec = normalizeSleepTimerFadeDurationSec(currentSnapshot.sleepTimerFadeDurationSec),
                )
                val actualFadeMs = awaitSleepTimerFadeWindowMs(
                    deadlineMs = countdown.deadlineMs,
                    initialConfig = initialConfig,
                    configChanges = sleepTimerFadeConfigState.filterNotNull(),
                    nowElapsedMs = android.os.SystemClock::elapsedRealtime,
                    onEnterFade = { fadeMs ->
                        if (snapshot?.sleepTimer == countdown) {
                            tickerJob.cancel()
                            postCountdownCapsule(fadeMs, fadingOut = true)
                        }
                    },
                )
                if (snapshot?.sleepTimer != countdown) return@launch
                tickerJob.cancel()
                cancelSmoothResumeFadeIn()
                sleepVolumeFadeController.fadeOutAndFinish(player, actualFadeMs) {
                    expireSleepCountdown(toleranceMs = 500L)
                }
            } finally {
                tickerJob.cancel()
            }
        }
    }

    private fun expireSleepCountdown(toleranceMs: Long = 0L): Boolean {
        val state = snapshot ?: return false
        val timer = state.sleepTimer as? PlaybackSleepTimer.Countdown ?: return false
        if (timer.deadlineMs - android.os.SystemClock.elapsedRealtime() > toleranceMs) return false
        snapshot = state.copy(sleepTimer = null)
        com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
            .cancelSleepTimerNotification(this)
        player.pause()
        return true
    }

    private fun finishSleepAfterCurrent() {
        val state = snapshot ?: return
        if (state.sleepTimer !is PlaybackSleepTimer.AfterCurrent) return
        val stopped = state.copy(sleepTimer = null)
        snapshot = stopped
        com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
            .cancelSleepTimerNotification(this)
        player.pause()
        applySleepPlaybackMode(stopped)
    }

    private data class AudioSource(
        val requestedQuality: Int,
        val selectedQuality: Int,
        val catalog: AudioCatalog? = null,
        val manualOutputDeviceId: Int? = null,
    )

    // 完整详情仅在展开分 P 时需要，MediaItem 的标签只保留音轨选择数据。
    private data class LoadedAudioCatalog(val catalog: AudioCatalog, val info: ViewInfo)

    private data class AudioCatalog(
        val cid: Long,
        val dash: Dash,
        val dolbySupported: Boolean,
        val dolbySoftware: Boolean,
    ) {
        fun select(quality: Int, speed: Float): SelectedAudio? {
            val candidate = resolveAudioStreamSelection(
                dash = dash,
                requestedAudioQuality = quality,
                playbackSpeed = speed,
                isDolbyAudioSupported = dolbySupported,
                isDolbyAudioSoftwareDecoded = dolbySoftware,
            ).selected ?: return null
            val url = candidate.track.getValidUrl().takeIf { it.startsWith("https://") } ?: return null
            return SelectedAudio(candidate.preferenceId, url)
        }
    }

    private data class SelectedAudio(val quality: Int, val url: String)

    private fun mediaItem(index: Int, entry: PlaylistItem, url: String, source: AudioSource): MediaItem =
        MediaItem.Builder().setMediaId("${entry.bvid}:${entry.cid}").setUri(url).setTag(source)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(entry.title).setArtist(entry.owner)
                .setIsBrowsable(false).setIsPlayable(true).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setArtworkUri(entry.cover.takeIf { it.isNotBlank() }?.let { android.net.Uri.parse(if (it.startsWith("//")) "https:$it" else it) })
                .setExtras(Bundle().apply {
                    putInt("queue_index", index); putString("bvid", entry.bvid); putLong("cid", entry.cid)
                    putString("cover", entry.cover)
                }).build()).build()

    private suspend fun loadAudioCatalog(entry: PlaylistItem, request: BackgroundAudioSnapshot): LoadedAudioCatalog {
        TokenManager.refreshServiceSession(this)
        check(request.accountMid == TokenManager.midCache)
        val loaded = SharedPlaybackRepository.load(SharedPlaybackRequest(
            bvid = entry.bvid, cid = entry.cid, quality = request.quality,
            audioQuality = request.baseAudioQuality, audioLanguage = request.audioLanguage
        ), allowTokenRefresh = false, usePlaybackAccount = false).getOrThrow()
        // Audio-only DASH is required; a video-only fallback is left to the foreground player.
        val dash = checkNotNull(loaded.streams.dash).copy(video = emptyList())
        val catalog = withContext(Dispatchers.IO) {
            AudioCatalog(
                cid = loaded.info.cid,
                dash = dash,
                dolbySupported = MediaUtils.isDolbyAtmosAudioSupported(),
                dolbySoftware = MediaUtils.isDolbySoftwareAudioDecoderRequired(),
            )
        }
        TokenManager.refreshServiceSession(this)
        check(request.accountMid == TokenManager.midCache)
        return LoadedAudioCatalog(catalog, loaded.info)
    }

    private suspend fun buildLocalAudioMediaItem(
        index: Int,
        entry: PlaylistItem,
        fallbackUri: String = "",
    ): MediaItem {
        val uri = entry.localAudioUri?.takeIf { it.isNotBlank() }
            ?: fallbackUri.takeIf { com.android.purebilibili.core.store.isLocalAudioUri(it) }
            ?: com.android.purebilibili.core.store.LocalAudioAutoMirror.read(this)
                .firstOrNull { it.bvid == entry.bvid }
                ?.localAudioUri
                ?.takeIf { it.isNotBlank() }
            ?: error("Local audio URI unavailable")
        val artworkBytes = try {
            com.android.purebilibili.feature.audio.local.LocalAudioArtworkCache
                .extractArtworkBytesForMediaSession(this, uri, entry.bvid)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Logger.w("BackgroundAudio", "Local audio artwork extraction failed for ${entry.bvid}", error)
            null
        }
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(entry.title)
            .setArtist(entry.owner)
            .setAlbumTitle(entry.localAlbum.takeIf { it.isNotBlank() })
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setExtras(Bundle().apply {
                putInt("queue_index", index)
                putString("bvid", entry.bvid)
                putLong("cid", 0L)
                putString("cover", entry.cover)
            })
        if (artworkBytes != null && artworkBytes.isNotEmpty()) {
            metadataBuilder.setArtworkData(artworkBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }
        return MediaItem.Builder()
            .setMediaId("${entry.bvid}:0")
            .setUri(uri)
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    private suspend fun resolve(
        index: Int,
        request: BackgroundAudioSnapshot = checkNotNull(snapshot),
        preferStandardAudio: Boolean = false,
        failedSource: AudioSource? = null,
    ): MediaItem {
        val entry = request.queue[index]
        if (entry.isLocalAudio) {
            return buildLocalAudioMediaItem(index, entry)
        }
        val initialRoute = if (headphoneHiResPolicyEnabled) {
            AudioOutputRouteMonitor.snapshot(this, player.audioSessionId)
        } else {
            AudioOutputDeviceInfo.UNKNOWN
        }
        val (catalog, info) = loadAudioCatalog(entry, request)
        val route = AudioOutputRouteMonitor.currentForSession(player.audioSessionId)
            .takeUnless { it == AudioOutputDeviceInfo.UNKNOWN } ?: initialRoute
        val manualSource = failedSource?.takeIf { it.manualOutputDeviceId != null }
        val requested = manualSource?.requestedQuality ?: audioQualityForRoute(request, route)
        val standard = if (preferStandardAudio) catalog.select(AUDIO_QUALITY_AUTO, request.speed) else null
        val audio = standard ?: catalog.select(requested, request.speed) ?: error("Audio stream unavailable")
        val activeSnapshot = snapshot
        if (activeSnapshot != null &&
            activeSnapshot === request &&
            index >= activeSnapshot.index &&
            activeSnapshot.queue.getOrNull(index) == entry &&
            info.pages.size > 1
        ) {
            val (expandedQueue, expandedIndex) = expandCurrentVideoPagesForBackgroundTransfer(
                queue = activeSnapshot.queue,
                index = index,
                info = info,
                currentBvid = entry.bvid,
                currentCid = catalog.cid,
            )
            if (expandedQueue.size != activeSnapshot.queue.size) {
                snapshot = if (index == activeSnapshot.index) {
                    activeSnapshot.copy(queue = expandedQueue, index = expandedIndex)
                } else {
                    activeSnapshot.copy(queue = expandedQueue)
                }
                val expandedEntry = expandedQueue.getOrNull(expandedIndex) ?: entry.copy(cid = catalog.cid)
                return mediaItem(
                    expandedIndex,
                    expandedEntry,
                    audio.url,
                    AudioSource(requested, audio.quality, catalog, manualSource?.manualOutputDeviceId),
                )
            }
        }
        return mediaItem(
            index, entry.copy(cid = catalog.cid), audio.url,
            AudioSource(requested, audio.quality, catalog, manualSource?.manualOutputDeviceId),
        )
    }

    private fun audioQualityForRoute(request: BackgroundAudioSnapshot, route: AudioOutputDeviceInfo): Int =
        resolveRouteAwareAudioQualityPreference(request.baseAudioQuality, route, headphoneHiResPolicyEnabled)

    private suspend fun applyAudioQualityForCurrentOutput() {
        if (nativeReleased || !committed || !player.playWhenReady || player.playbackState != Player.STATE_READY) return
        val route = AudioOutputRouteMonitor.currentForSession(player.audioSessionId)
        if (route == AudioOutputDeviceInfo.UNKNOWN) return
        val request = snapshot ?: return
        val entry = request.current ?: return
        if (entry.isLocalAudio) return
        val item = player.currentMediaItem ?: return
        if (item.mediaId != "${entry.bvid}:${entry.cid}") return
        val local = item.localConfiguration ?: return
        val currentSource = local.tag as? AudioSource ?: return
        val requested = audioQualityForRoute(request, route)
        val manualDeviceId = currentSource.manualOutputDeviceId
        if (manualDeviceId == route.deviceId) return
        if (manualDeviceId == 0 || currentSource.requestedQuality == requested) {
            if (manualDeviceId != null) {
                val source = currentSource.copy(manualOutputDeviceId = route.deviceId.takeIf { manualDeviceId == 0 })
                player.replaceMediaItem(player.currentMediaItemIndex, item.buildUpon().setTag(source).build())
            }
            return
        }

        val ticket = generation
        val catalog = currentSource.catalog ?: loadAudioCatalog(entry, request).catalog
        if (nativeReleased || !committed || ticket != generation || !player.playWhenReady ||
            player.playbackState != Player.STATE_READY ||
            player.currentMediaItem !== item || catalog.cid != entry.cid || request.accountMid != TokenManager.midCache ||
            AudioOutputRouteMonitor.currentForSession(player.audioSessionId) != route ||
            requested != audioQualityForRoute(request, route)
        ) return

        val audio = catalog.select(requested, player.playbackParameters.speed)
        val currentUrl = local.uri.toString()
        val source = AudioSource(requested, audio?.quality ?: currentSource.selectedQuality, catalog)
        val replacement = item.buildUpon().setUri(audio?.url ?: currentUrl).setTag(source).build()
        if (audio == null || audio.url == currentUrl) {
            player.replaceMediaItem(player.currentMediaItemIndex, replacement)
        } else if (player.isCurrentMediaItemSeekable) {
            replaceCurrentAudio(replacement, player.currentPosition.coerceAtLeast(0L))
        }
    }

    private fun replaceCurrentAudio(item: MediaItem, positionMs: Long) {
        val index = player.currentMediaItemIndex
        // Seek to the new period before removing the old current period, which can end repeat-one playback.
        replacingCurrentAudio = true
        try {
            player.addMediaItem(index, item)
            player.seekTo(index, positionMs)
            player.removeMediaItem(index + 1)
        } finally {
            replacingCurrentAudio = false
        }
    }

    private fun prefetchNext() {
        val request = snapshot ?: return
        if (!committed || nextLoad?.isActive == true) return
        val next = nextBackgroundAudioIndex(request.queue.size, request.index, request.playMode, request.shuffle)
        val previous = (request.index - 1).takeIf {
            it >= 0 && player.currentMediaItemIndex == 0 && !request.shuffle && request.playMode != PlayMode.SHUFFLE
        }
        val needsNext = next != null && next != request.index && player.nextMediaItemIndex == C.INDEX_UNSET
        if (!needsNext && previous == null) return
        val ticket = generation
        val sourceMediaId = player.currentMediaItem?.mediaId
        nextLoad = scope.launch {
            try {
                // 优先解析下一首，避免上一首的网络请求阻塞锁屏/后台自然播完后的自动切歌。
                if (next != null && next != request.index && player.nextMediaItemIndex == C.INDEX_UNSET) {
                    var resolvedNext: MediaItem? = null
                    var lastError: Exception? = null
                    for (attempt in 0 until 2) {
                        if (ticket != generation || !committed) return@launch
                        try {
                            resolvedNext = resolve(next)
                            break
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            lastError = error
                            Logger.w(
                                "BackgroundAudio",
                                "Prefetch next failed (attempt=${attempt + 1}, index=$next)",
                                error
                            )
                            if (attempt == 0) delay(1_500L)
                        }
                    }
                    if (ticket != generation || !committed) return@launch
                    val media = resolvedNext
                    if (media != null) {
                        val shouldContinue = player.playbackState == Player.STATE_ENDED &&
                            player.playWhenReady && player.currentMediaItem?.mediaId == sourceMediaId &&
                            !expireSleepCountdown()
                        player.addMediaItem(media)
                        // 播完后才入队时，主动离开结束态并确保准备播放，保持用户当前的播放意图。
                        if (shouldContinue && player.playWhenReady && player.currentMediaItem?.mediaId == sourceMediaId) {
                            player.seekToNextMediaItem()
                            if (player.playbackState == Player.STATE_ENDED || player.playbackState == Player.STATE_IDLE) {
                                player.prepare()
                            }
                        }
                    } else if (lastError != null) {
                        Logger.w("BackgroundAudio", "Prefetch next exhausted retries for index=$next", lastError)
                    }
                }
                if (previous != null) {
                    if (ticket != generation || !committed) return@launch
                    val media = try {
                        resolve(previous)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Logger.w("BackgroundAudio", "Prefetch previous failed (index=$previous)", error)
                        null
                    }
                    if (ticket != generation || !committed) return@launch
                    if (media != null) player.addMediaItem(0, media)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (error: Exception) {
                // Keep the current audio intact; a failed prefetch must not stop it.
                Logger.w("BackgroundAudio", "Prefetch task aborted unexpectedly", error)
            }
        }
    }

    private val listener = object : Player.Listener {
        override fun onAudioSessionIdChanged(sessionId: Int) {
            audioSessionId.value = sessionId
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (replacingCurrentAudio) return
            if (snapshot != null && events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_PLAY_WHEN_READY_CHANGED, Player.EVENT_PLAYBACK_STATE_CHANGED)) {
                com.android.purebilibili.feature.widget.PlaybackWidgetProvider.publish(this@BackgroundAudioService, player)
                com.android.purebilibili.feature.tile.BackgroundAudioTileService.requestListeningState(this@BackgroundAudioService)
            }
            if (events.containsAny(Player.EVENT_AUDIO_SESSION_ID, Player.EVENT_PLAYBACK_PARAMETERS_CHANGED)) {
                applyAudioHardwarePipeline()
            }
        }

        override fun onPlaybackStateChanged(state: Int) {
            if (replacingCurrentAudio) return
            if (state == Player.STATE_ENDED && committed) {
                finishSleepAfterCurrent()
                prefetchNext()
                onIsPlayingChanged(false)
            }
            if (state == Player.STATE_READY) {
                routeAudioQualityChanges.trySend(Unit)
                preparing?.set(SessionResult(SessionResult.RESULT_SUCCESS))
                preparing = null
                if (committed) prefetchNext()
            }
        }
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (!committed || replacingCurrentAudio) return
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                scope.launch {
                    try {
                        persist()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Logger.w("BackgroundAudio", "Seek checkpoint save failed", error)
                    }
                }
            } else if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                val extras = oldPosition.mediaItem?.mediaMetadata?.extras ?: return
                val bvid = extras.getString("bvid") ?: return
                val checkpoint = com.android.purebilibili.core.store.AudioPlaybackCheckpoint(
                    accountMid = snapshot?.accountMid ?: 0L,
                    bvid = bvid, cid = extras.getLong("cid"), positionMs = 0L,
                )
                scope.launch {
                    try {
                        com.android.purebilibili.core.store.AudioPlaybackProgressStore.save(this@BackgroundAudioService, checkpoint)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Logger.w("BackgroundAudio", "Completed audio checkpoint save failed", error)
                    }
                }
            }
        }
        override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
            if (replacingCurrentAudio) return
            bluetoothDisconnectRewindTracker.clear()
            cancelSmoothResumeFadeIn()
            updateWatchTime()
            playedMs = 0L
            historyStartedAt = System.currentTimeMillis() / 1000L
            val media = item ?: return
            val current = snapshot ?: return
            val extras = media.mediaMetadata.extras ?: return
            val bvid = extras.getString("bvid") ?: return
            val cid = extras.getLong("cid")
            val index = extras.getInt("queue_index", -1)
                .takeIf { idx ->
                    val queued = current.queue.getOrNull(idx)
                    queued != null && queued.bvid == bvid &&
                        (queued.cid <= 0L || cid <= 0L || queued.cid == cid)
                } ?: return
            if (index !in current.queue.indices) return
            val timer = current.sleepTimer
            val changedSleepTarget = timer is PlaybackSleepTimer.AfterCurrent &&
                (timer.bvid != bvid || (timer.cid > 0L && timer.cid != cid))
            val next = current.copy(index = index, queue = current.queue.toMutableList().also {
                it[index] = it[index].copy(cid = cid)
            }, audioUrl = "", sleepTimer = timer.takeUnless { changedSleepTarget })
            snapshot = next
            if (changedSleepTarget) applySleepPlaybackMode(next)
            updateSessionActivity(bvid)
            generation++
            nextLoad?.cancel()
            if (player.currentMediaItemIndex > 1) player.removeMediaItems(0, player.currentMediaItemIndex - 1)
            if (player.mediaItemCount > player.currentMediaItemIndex + 2) {
                player.removeMediaItems(player.currentMediaItemIndex + 2, player.mediaItemCount)
            }
            if (committed) prefetchNext()
            routeAudioQualityChanges.trySend(Unit)
        }
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (replacingCurrentAudio) return
            if (playWhenReady) routeAudioQualityChanges.trySend(Unit)
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM && committed) {
                finishSleepAfterCurrent()
            }
            val now = android.os.SystemClock.elapsedRealtime()
            if (!playWhenReady) cancelSmoothResumeFadeIn()
            player.currentMediaItem?.let { item ->
                val itemKey: Any = item.mediaId.ifEmpty { item }
                if (!playWhenReady && audioEffectPrefs.bluetoothDisconnectRewindEnabled &&
                    reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
                ) {
                    bluetoothDisconnectRewindTracker.onNoisyPause(BACKGROUND_AUDIO_REWIND_OWNER, itemKey, now)
                } else if (playWhenReady && player.playbackState == Player.STATE_READY) {
                    maybeApplyBluetoothDisconnectRewind(itemKey, now)
                }
            }
            if (playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
                memoryTerminationCheckpointed = false
            }
            if (committed && playWhenReady && player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
                player.prepare()
            }
            onIsPlayingChanged(player.isPlaying)
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateWatchTime()
            if (replacingCurrentAudio) return
            if (isPlaying) {
                player.currentMediaItem?.let { item ->
                    val itemKey: Any = item.mediaId.ifEmpty { item }
                    maybeApplyBluetoothDisconnectRewind(itemKey, android.os.SystemClock.elapsedRealtime())
                }
            }
            pauseRelease?.cancel()
            if (committed) scope.launch { persist() }
            if (committed && (!player.playWhenReady || player.playbackState == Player.STATE_ENDED)) pauseRelease = scope.launch {
                delay(30_000L)
                // 若下一首仍在后台解析衔接中，等待其结束后再复核是否真正停播。
                nextLoad?.takeIf { it.isActive }?.join()
                if (!player.playWhenReady || player.playbackState == Player.STATE_ENDED) {
                    persist()
                    player.stop()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            preparing?.set(SessionResult(SessionResult.RESULT_ERROR_IO))
            preparing = null
            val current = currentSnapshot()
            val failedItem = player.currentMediaItem
            if (!committed || current == null) {
                scope.launch { closeSession() }
                return
            }
            player.pause()
            if (failedItem == null || retriedMediaId == failedItem.mediaId || errorRecovery?.isActive == true) return
            retriedMediaId = failedItem.mediaId
            val ticket = generation
            val failedSource = failedItem.localConfiguration?.tag as? AudioSource
            val rendererError = error as? ExoPlaybackException
            val preferStandardAudio = failedSource != null && isPremiumAudioPlaybackFailure(
                errorCode = error.errorCode,
                selectedAudioQuality = failedSource.selectedQuality,
                rendererName = rendererError?.rendererName,
                rendererSampleMimeType = rendererError?.rendererFormat?.sampleMimeType,
            )
            errorRecovery = scope.launch {
                try {
                    val media = resolve(
                        current.index,
                        request = current,
                        preferStandardAudio = preferStandardAudio,
                        failedSource = failedSource,
                    )
                    if (nativeReleased || ticket != generation || !committed || player.currentMediaItem !== failedItem) return@launch
                    replaceCurrentAudio(media, current.positionMs)
                    player.playWhenReady = current.playing
                    player.prepare()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The session remains paused and can be reclaimed by the video page.
                    persist()
                }
            }
        }
    }

    private fun updateWatchTime() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (wasPlaying) playedMs += (now - lastPlayTick).coerceAtLeast(0L)
        lastPlayTick = now
        wasPlaying = committed && player.isPlaying
    }

    private suspend fun reportHistory() {
        val state = currentSnapshot() ?: return
        val item = state.current ?: return
        if (item.isLocalAudio) return
        if (!SystemMediaPreferences.reportHistory(this)) return
        if (!state.reportHistory || !state.playing || state.accountMid == null) return
        TokenManager.refreshServiceSession(this)
        if (TokenManager.midCache != state.accountMid) return
        com.android.purebilibili.data.repository.HistoryRepository.reportPlayback(
            item.bvid, item.cid, state.positionMs / 1000L, playedMs / 1000L, historyStartedAt,
            isAudioPlay = true,
        )
    }

    private fun currentSnapshot(): BackgroundAudioSnapshot? = snapshot?.copy(
        positionMs = player.currentPosition.coerceAtLeast(0L), playing = player.playWhenReady && committed && player.playbackState != Player.STATE_ENDED,
        speed = player.playbackParameters.speed, audioUrl = "",
        preparedAudioQualityPreference = null, manualAudioQualityOutputDeviceId = null,
    )

    private suspend fun persist(): Unit = persistenceMutex.withLock {
        if (nativeReleased) return@withLock
        val state = currentSnapshot()?.let {
            if (memoryTerminationCheckpointed) it.copy(playing = false) else it
        } ?: return@withLock
        if (committed && player.playbackState != Player.STATE_IDLE) {
            state.current?.let { item ->
                com.android.purebilibili.core.store.AudioPlaybackProgressStore.save(
                    this,
                    com.android.purebilibili.core.store.AudioPlaybackCheckpoint(
                        accountMid = state.accountMid ?: 0L, bvid = item.bvid, cid = item.cid,
                        positionMs = if (player.playbackState == Player.STATE_ENDED) 0L else state.positionMs,
                    ),
                )
            }
        }
        stateStore.edit {
            // 终止后的恢复由用户重新进入触发，避免 START_STICKY 自动重播并再次占用资源。
            it[snapshotKey] = backgroundAudioJson.encodeToString(BackgroundAudioSnapshot.serializer(), state.forPersistence())
            if (committed) it[stringPreferencesKey("library_snapshot")] = backgroundAudioJson.encodeToString(
                BackgroundAudioSnapshot.serializer(), state.forPersistence().copy(playing = false, audioUrl = ""))
        }
        Unit
    }

    private suspend fun closeSession() {
        if (!nativeReleased) {
            if (committed) {
                try {
                    withContext(NonCancellable) { persist() }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Logger.w("BackgroundAudio", "Final audio checkpoint save failed", error)
                }
            }
            committed = false
            generation++
            libraryRequestGeneration++
            nextLoad?.cancel()
            errorRecovery?.cancel()
            pauseRelease?.cancel()
            sleepTimerJob?.cancel()
            sleepVolumeFadeController.cancelAndRestore(player)
            snapshot = null
            player.pause()
            player.stop()
            releaseNativeResources()
        }
        try {
            // 清理开始后即使服务销毁，也应完成删除，避免旧播放意图残留。
            withContext(NonCancellable) {
                stateStore.edit { it.remove(snapshotKey) }
            }
        } finally {
            com.android.purebilibili.feature.widget.PlaybackWidgetProvider.requestUpdate(this)
            com.android.purebilibili.feature.tile.BackgroundAudioTileService.requestListeningState(this)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun applyAudioHardwarePipeline() {
        if (nativeReleased || !::player.isInitialized) return
        val preset = lastAudioOutputDevice.profileStorageKey()?.let(audioEffectPrefs.devicePresets::get)
            ?: audioEffectPrefs.preset
        val amplification = if (routeLimitedAmplification) 1f else audioEffectPrefs.amplification
        val offloadEnabled = com.android.purebilibili.core.player.audio.shouldEnableBackgroundAudioOffload(
            speed = player.playbackParameters.speed,
            preset = preset,
            amplification = amplification,
            monoAudioEnabled = audioEffectPrefs.monoAudioEnabled,
            loudnessNormalizationEnabled = audioEffectPrefs.loudnessNormalizationEnabled,
        )
        val offloadPrefs = androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences.Builder()
            .setAudioOffloadMode(
                if (offloadEnabled) {
                    androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
                } else {
                    androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
                }
            )
            .setIsGaplessSupportRequired(false)
            .setIsSpeedChangeSupportRequired(false)
            .build()
        val currentParams = player.trackSelectionParameters
        if (currentParams.audioOffloadPreferences != offloadPrefs) {
            player.trackSelectionParameters = currentParams.buildUpon()
                .setAudioOffloadPreferences(offloadPrefs)
                .build()
        }
        audioEffectController.bindOrUpdate(
            sessionId = player.audioSessionId,
            preset = preset,
            amplification = amplification,
        )
    }

    private fun maybeApplyBluetoothDisconnectRewind(itemKey: Any, nowMs: Long) {
        if (!audioEffectPrefs.bluetoothDisconnectRewindEnabled) return
        if (!bluetoothDisconnectRewindTracker.consumeIfWithinWindow(BACKGROUND_AUDIO_REWIND_OWNER, itemKey, nowMs)) {
            return
        }
        if (player.isCurrentMediaItemSeekable) {
            com.android.purebilibili.core.player.audio.resolveDisconnectRewindPositionMs(
                player.currentPosition, isLiveMode = false,
            )?.let(player::seekTo)
        }
        triggerSmoothResumeFadeIn()
    }

    private fun triggerSmoothResumeFadeIn() {
        if (nativeReleased || !::player.isInitialized) return
        if (sleepVolumeFadeController.originalVolumeFor(player) != null) return
        cancelSmoothResumeFadeIn()
        val targetVolume = player.volume.coerceIn(0f, 1f)
        resumeFadeJob = scope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
            resumeVolumeFadeController.fadeIn(
                player = player,
                targetVolume = targetVolume,
                durationMs = com.android.purebilibili.core.player.audio.BLUETOOTH_RESUME_FADE_IN_MS,
            )
        }
    }

    private fun cancelSmoothResumeFadeIn() {
        resumeFadeJob?.cancel()
        resumeFadeJob = null
        if (::player.isInitialized) {
            resumeVolumeFadeController.cancelAndRestore(player)
        }
    }

    private fun releaseNativeResources() {
        if (nativeReleased) return
        nativeReleased = true
        cancelSmoothResumeFadeIn()
        audioEffectController.release()
        com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
            .cancelSleepTimerNotification(this)
        preparing?.set(SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE))
        preparing = null
        session.release()
        player.release()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (libraryPlaybackOwned && player.playWhenReady && committed) return
        if (taskRemoved) return
        taskRemoved = true
        // 先取消恢复、预取及快照写入，再清理；服务存活至快照删除完成。
        scope.coroutineContext.cancelChildren()
        scope.launch {
            try {
                closeSession()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.e("BackgroundAudioService", "Failed to clear removed task audio snapshot", error)
            }
        }
    }

    override fun onDestroy() {
        fairMemoryTrimReceiver?.let { unregisterReceiver(it) }
        fairMemoryTrimReceiver = null
        if (!nativeReleased && committed && player.playbackState != Player.STATE_IDLE) {
            val state = currentSnapshot()
            val item = state?.current
            if (state != null && item != null) {
                val checkpoint = com.android.purebilibili.core.store.AudioPlaybackCheckpoint(
                    accountMid = state.accountMid ?: 0L, bvid = item.bvid, cid = item.cid,
                    positionMs = if (player.playbackState == Player.STATE_ENDED) 0L else state.positionMs,
                )
                scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                    withContext(NonCancellable) {
                        try {
                            com.android.purebilibili.core.store.AudioPlaybackProgressStore.save(this@BackgroundAudioService, checkpoint)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            Logger.w("BackgroundAudio", "Service shutdown checkpoint save failed", error)
                        }
                    }
                }
            }
        }
        scope.cancel()
        releaseNativeResources()
        SharedContentRepository.clearDetailCache()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PROMOTE = "bilipai.audio.PROMOTE"
        private const val NOTIFICATION_ID = 5101
        private const val CHANNEL_ID = "background_audio"
        private const val BACKGROUND_AUDIO_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private val BACKGROUND_AUDIO_REWIND_OWNER = Any()
        // 后台音频暂停 30 秒后会 stopSelf() 销毁服务实例，挂在伴生对象上可保留 10 分钟断连回退淡入窗口。
        private val bluetoothDisconnectRewindTracker =
            com.android.purebilibili.core.player.audio.BluetoothDisconnectRewindTracker()
    }
}
