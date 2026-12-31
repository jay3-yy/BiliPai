@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.core.util.toUserFriendlyMessage

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.AppAlertDialog as AlertDialog
import com.android.purebilibili.core.ui.components.AppOutlinedTextField as OutlinedTextField
import com.android.purebilibili.core.ui.components.AppText as Text
import com.android.purebilibili.core.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import com.android.purebilibili.core.player.audio.PlayerAudioEffectAvailability
import com.android.purebilibili.core.player.audio.PlayerAudioEffectController
import com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.player.PiliPlayerMenuStore
import com.android.purebilibili.feature.plugin.CdnSpeedTest
import com.android.purebilibili.feature.plugin.PlaybackCdnPreference
import com.android.purebilibili.feature.plugin.applyPlaybackCdnPreference
import com.android.purebilibili.feature.plugin.buildPlaybackCdnCandidates
import com.android.purebilibili.feature.plugin.selectPlaybackCdnUrl
import com.android.purebilibili.feature.audio.player.PlaybackSleepTimer
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.ui.pager.buildPortraitCachedMediaSourceFactory
import com.android.purebilibili.feature.web.WebViewScreen
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillBus

/** Actions must belong to the displayed media, never to an unrelated detail ViewModel. */
data class PiliPlayerMenuActions(
    val onWatchLater: (() -> Unit)? = null,
    val onShowNotes: (() -> Unit)? = null,
    val onDownloadVideo: (() -> Unit)? = null,
    val onReplacePlaybackSources: ((String, Long, String, String) -> Unit)? = null,
    val videoUrlCandidates: List<String> = emptyList(),
    val audioUrlCandidates: List<String> = emptyList(),
)

/** PiliPlus lists decoder formats at the first quality, not codecs from unrelated qualities. */
internal fun resolvePiliAvailableCodecIds(
    videos: List<com.android.purebilibili.data.model.response.DashVideo>,
): List<String> {
    val quality = videos.firstOrNull()?.id ?: return emptyList()
    return buildList {
        for (video in videos) if (video.id == quality) {
            val codec = video.codecs
            if (codec.isNotBlank() && codec !in this) add(codec)
        }
    }
}

internal fun resolvePiliSelectedVideoCodec(tracks: Tracks): String? {
    for (group in tracks.groups) {
        if (group.type != C.TRACK_TYPE_VIDEO) continue
        for (index in 0 until group.length) {
            if (!group.isTrackSelected(index)) continue
            val format = group.getTrackFormat(index)
            return format.codecs?.takeIf { it.isNotBlank() } ?: when (format.sampleMimeType) {
                MimeTypes.VIDEO_H264 -> "avc1"
                MimeTypes.VIDEO_H265 -> "hev1"
                MimeTypes.VIDEO_AV1 -> "av01"
                MimeTypes.VIDEO_DOLBY_VISION -> "dvh1"
                else -> null
            }
        }
    }
    return null
}

data class PiliPlayerMenuSession(
    val onEditPlayUrl: (() -> Unit)?,
    val onReport: (() -> Unit)?,
    val playerVolume: Float,
    val onPlayerVolumeChange: ((Float) -> Unit)?,
    val playerVolumeUnavailableReason: String?,
    val audioEffectPreset: com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset =
        com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.OFF,
    val onAudioEffectPresetChange: ((com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset) -> Unit)? = null,
    val spatialAudioBadge: String? = null,
    val audioOutputBadge: String? = null,
    val audioOutputIdentity: String? = null,
    val monoAudioEnabled: Boolean = false,
    val onMonoAudioEnabledChange: ((Boolean) -> Unit)? = null,
    val bluetoothSafeGainEnabled: Boolean = true,
    val onBluetoothSafeGainEnabledChange: ((Boolean) -> Unit)? = null,
    val bluetoothDisconnectRewindEnabled: Boolean = true,
    val onBluetoothDisconnectRewindEnabledChange: ((Boolean) -> Unit)? = null,
    val bluetoothMediaButtonBehavior: com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior =
        com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.QUEUE_TRACK,
    val onBluetoothMediaButtonBehaviorChange: ((com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior) -> Unit)? = null,
    val audioSyncOffsetMs: Int = 0,
    val onAudioSyncOffsetMsChange: ((Int) -> Unit)? = null,
    val bluetoothHeadphoneHiResPolicyEnabled: Boolean = false,
    val onBluetoothHeadphoneHiResPolicyEnabledChange: ((Boolean) -> Unit)? = null,
    val isBackgroundPlaybackEnabled: Boolean,
    val onBackgroundPlaybackChange: (Boolean) -> Unit,
    val onWatchLater: (() -> Unit)?,
    val onShowNotes: (() -> Unit)?,
    val onDownloadVideo: (() -> Unit)?,
    val sleepTimerMinutes: Int?,
    val onSleepTimerChange: (Int?) -> Unit,
    val sleepWaitForCurrentVideoEnd: Boolean,
    val onSleepWaitForCurrentVideoEndChange: (Boolean) -> Unit,
    val sleepExitApp: Boolean,
    val onSleepExitAppChange: (Boolean) -> Unit,
    val cdnServiceLabels: List<String>,
    val currentCdnServiceIndex: Int,
    val onCdnServiceSelected: ((Int) -> Unit)?,
    val playingVideoCodec: String?,
)

/** Ignore queued callbacks from an effect that has been replaced or released. */
internal fun resolveAudioEffectControlAvailability(
    currentEffect: Any?,
    callbackEffect: Any,
    granted: Boolean,
    readEnabled: () -> Boolean,
): Boolean? {
    if (currentEffect !== callbackEffect) return null
    if (!granted) return false
    return try {
        readEnabled()
    } catch (_: RuntimeException) {
        // The native effect can be released between the identity check and the read.
        false
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun rememberPiliPlayerMenuSession(
    player: ExoPlayer?,
    bvid: String,
    aid: Long,
    cid: Long,
    title: String,
    videoUrl: String,
    audioUrl: String,
    actions: PiliPlayerMenuActions = PiliPlayerMenuActions(),
): PiliPlayerMenuSession {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val amplification by remember(context) { PiliPlayerMenuStore.amplification(context) }
        .collectAsStateWithLifecycle(initialValue = 1f)
    val spatialAudioStatus by remember(context) {
        com.android.purebilibili.core.player.audio.SpatialAudioStatusMonitor.observe(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.player.audio.SpatialAudioStatusMonitor.snapshot(context)
        }
    )
    val audioOutputDevice by remember(context) {
        com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor.observe(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor.current()
        }
    )
    val monoAudioEnabled by remember(context) { PiliPlayerMenuStore.monoAudioEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val bluetoothSafeGainEnabled by remember(context) { PiliPlayerMenuStore.bluetoothSafeGainEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val bluetoothDisconnectRewindEnabled by remember(context) { PiliPlayerMenuStore.bluetoothDisconnectRewindEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val bluetoothHeadphoneHiResPolicyEnabled by remember(context) { PiliPlayerMenuStore.bluetoothHeadphoneHiResPolicyEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val bluetoothMediaButtonBehavior by remember(context) { PiliPlayerMenuStore.bluetoothMediaButtonBehavior(context) }
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.QUEUE_TRACK)
    val currentDeviceProfileKey = remember(audioOutputDevice) { audioOutputDevice.profileStorageKey() }
    val audioEffectPreset = androidx.compose.runtime.key(audioOutputDevice) {
        remember(context, currentDeviceProfileKey) {
            PiliPlayerMenuStore.audioEffectPresetForRoute(context, currentDeviceProfileKey)
        }.collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.OFF,
        ).value
    }
    val audioSyncOffsetMs = androidx.compose.runtime.key(audioOutputDevice) {
        remember(context, currentDeviceProfileKey) {
            if (currentDeviceProfileKey != null) PiliPlayerMenuStore.deviceAudioSyncOffsetMs(context, currentDeviceProfileKey)
            else kotlinx.coroutines.flow.flowOf(0)
        }.collectAsStateWithLifecycle(initialValue = 0).value
    }
    val savedBackgroundEnabled by remember(context) { SettingsManager.effectiveBackgroundPlayback(context) }
        .collectAsStateWithLifecycle(
            initialValue = remember(context) { !SettingsManager.getStopPlaybackOnExitSync(context) && SettingsManager.getBackgroundPlaybackEnabledSync(context) }
        )
    val backgroundManager = remember(context) { com.android.purebilibili.feature.video.player.MiniPlayerManager.getInstance(context) }
    val backgroundKey = if (player != null && backgroundManager.isPlayerManaged(player) && backgroundManager.isLiveMode) {
        "live:${backgroundManager.currentRoomId}"
    } else "video:$bvid"
    val backgroundSession = com.android.purebilibili.feature.video.player.rememberPlayerBackgroundPlaybackSession(player, backgroundKey)
    val backgroundOverride by backgroundSession.selection.collectAsStateWithLifecycle()
    val backgroundEnabled = backgroundOverride ?: savedBackgroundEnabled
    val exitApp by remember(context) { PiliPlayerMenuStore.sleepExitApp(context) }
        .collectAsStateWithLifecycle<Boolean?>(initialValue = null)
    val currentIdentity by rememberUpdatedState(bvid to cid)
    var activeAudioSessionId by remember(player) { mutableIntStateOf(player?.audioSessionId ?: 0) }
    var effectAvailability by remember(player) { mutableStateOf<PlayerAudioEffectAvailability?>(null) }
    val audioEffectController = remember(player) {
        PlayerAudioEffectController { effectAvailability = it }
    }
    var playingVideoCodec by remember(player) {
        mutableStateOf(player?.currentTracks?.let(::resolvePiliSelectedVideoCodec))
    }
    val storedCdnPreference by remember(context) { SettingsManager.getPlaybackCdnPreference(context) }
        .collectAsStateWithLifecycle(initialValue = PlaybackCdnPreference.DEFAULT.storageValue)
    val cdnPreference = remember(storedCdnPreference) {
        PlaybackCdnPreference.fromStorageValue(storedCdnPreference)
    }
    val cdnLabels = PlaybackCdnPreference.entries.map { stringResource(it.displayNameRes) }
    val originalVideos = remember(actions.videoUrlCandidates, videoUrl) {
        actions.videoUrlCandidates.ifEmpty { listOf(videoUrl) }.filter { it.isNotBlank() }
    }
    val originalAudios = remember(actions.audioUrlCandidates, audioUrl) {
        actions.audioUrlCandidates.ifEmpty { listOf(audioUrl) }.filter { it.isNotBlank() }
    }
    fun applyCdn(preference: PlaybackCdnPreference) {
        if (originalVideos.isEmpty() || currentIdentity.first != bvid || currentIdentity.second != cid) return
        val (video, audio) = if (preference == PlaybackCdnPreference.AUTO) {
            val selected = applyPlaybackCdnPreference(
                candidates = buildPlaybackCdnCandidates(originalVideos, originalAudios),
                preference = PlaybackCdnPreference.AUTO,
                measuredPreference = CdnSpeedTest.recommendedPreference(),
            ).first()
            selected.videoUrl to (selected.audioUrl ?: originalAudios.firstOrNull().orEmpty())
        } else {
            selectPlaybackCdnUrl(originalVideos, preference) to
                if (originalAudios.isEmpty()) "" else selectPlaybackCdnUrl(originalAudios, preference)
        }
        if (video == videoUrl && audio == audioUrl) return
        val replacement = actions.onReplacePlaybackSources
        if (replacement != null) replacement(bvid, cid, video, audio)
        else if (player != null) replacePiliPlayerSources(context, player, video, audio)
    }
    // 起播选线由加载链路完成，菜单挂载不再替换播放源、重复 prepare。
    // 只有用户主动选择线路时才调用 applyCdn。

    DisposableEffect(player, audioEffectController) {
        val listener = object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                effectAvailability = null
                activeAudioSessionId = audioSessionId
            }
            override fun onTracksChanged(tracks: Tracks) {
                playingVideoCodec = resolvePiliSelectedVideoCodec(tracks)
            }
        }
        player?.addListener(listener)
        activeAudioSessionId = player?.audioSessionId ?: 0
        onDispose {
            player?.removeListener(listener)
            audioEffectController.release()
        }
    }
    LaunchedEffect(audioEffectController, activeAudioSessionId, amplification, audioEffectPreset) {
        if (amplification == 1f && audioEffectPreset == PlayerAudioEffectPreset.OFF) {
            effectAvailability = null
        }
        audioEffectController.bindOrUpdate(
            sessionId = activeAudioSessionId,
            preset = audioEffectPreset,
            amplification = amplification,
        )
    }
    val audioSessionReady = activeAudioSessionId > 0
    // 原声播放时按会话就绪展示控件；实际提交增益或预设后才探测硬件效果。
    val volumeAvailable = audioSessionReady &&
        (effectAvailability?.volumeGainAvailable != false || amplification > 1f)
    val dspPresetAvailable = audioSessionReady && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
        (effectAvailability?.dspPresetAvailable != false || audioEffectPreset != PlayerAudioEffectPreset.OFF)

    var editUrls by remember(player, bvid, cid) { mutableStateOf(false) }
    var editedVideo by remember(player, bvid, cid, videoUrl) { mutableStateOf(videoUrl) }
    var editedAudio by remember(player, bvid, cid, audioUrl) { mutableStateOf(audioUrl) }
    var showReport by remember(bvid, aid) { mutableStateOf(false) }
    val miniPlayerManager = remember(context) { MiniPlayerManager.getInstance(context) }
    val activeLocalSleepTimer by miniPlayerManager.sleepTimer.collectAsStateWithLifecycle()
    val activeSleepTimer = activeLocalSleepTimer?.takeIf { player != null && it.player === player }?.timer
    val timerMinutes = (activeSleepTimer as? PlaybackSleepTimer.Countdown)?.minutes
    val waitForCurrentEnd = activeSleepTimer is PlaybackSleepTimer.AfterCurrent
    val timerActivity = remember(context) { context.findPiliActivity() }
    LaunchedEffect(miniPlayerManager, timerActivity) {
        miniPlayerManager.attachSleepTimerActivity(timerActivity)
    }
    LaunchedEffect(miniPlayerManager, exitApp) {
        exitApp?.let { miniPlayerManager.sleepTimerExitApp = it }
    }

    if (editUrls) {
        val identity = bvid to cid
        AlertDialog(
            onDismissRequest = { editUrls = false },
            title = { Text(stringResource(R.string.w9v_edit_play_urls)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(title)
                    com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
                        OutlinedTextField(editedVideo, { editedVideo = it }, label = { Text("VIDEO URL") })
                    }
                    com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
                        OutlinedTextField(editedAudio, { editedAudio = it }, label = { Text(stringResource(R.string.w9v_audio_url_optional)) })
                    }
                }
            },
            confirmButton = {
                com.android.purebilibili.core.ui.AppDialogAction(enabled = isEditablePlaybackUrl(editedVideo) && isEditablePlaybackUrl(editedAudio, true), onClick = {
                    if (identity != currentIdentity) return@AppDialogAction
                    runCatching {
                        val replacement = actions.onReplacePlaybackSources
                        if (replacement != null) replacement(identity.first, identity.second, editedVideo.trim(), editedAudio.trim())
                        else if (player != null) replacePiliPlayerSources(context, player, editedVideo.trim(), editedAudio.trim())
                    }.onSuccess { editUrls = false }.onFailure {
                        AppStatusPillBus.showOrToast(context, it.toUserFriendlyMessage(context.getString(R.string.w9v_play_url_replace_failed)))
                    }
                }) { Text(stringResource(R.string.w9v_apply)) }
            },
            dismissButton = { com.android.purebilibili.core.ui.AppDialogAction(onClick = { editUrls = false }) { Text(stringResource(R.string.w9v_cancel)) } },
        )
    }
    if (showReport) {
        WebViewScreen(
            url = "https://www.bilibili.com/appeal/?avid=$aid",
            title = stringResource(R.string.w9v_report_video),
            onBack = { showReport = false },
            sheetHeightFraction = 0.9f,
        )
    }
    return PiliPlayerMenuSession(
        onEditPlayUrl = if (player != null || actions.onReplacePlaybackSources != null) ({ editUrls = true }) else null,
        onReport = if (aid > 0) ({ showReport = true }) else null,
        playerVolume = if (volumeAvailable) amplification else 1f,
        onPlayerVolumeChange = if (volumeAvailable) ({ value ->
            scope.launch { PiliPlayerMenuStore.setAmplification(context, normalizePlayerAmplification(value)) }
        }) else null,
        playerVolumeUnavailableReason = if (audioSessionReady) {
            effectAvailability?.unavailableReason
        } else {
            stringResource(R.string.w9v_audio_session_not_ready)
        },
        audioEffectPreset = audioEffectPreset,
        onAudioEffectPresetChange = if (dspPresetAvailable) ({ preset ->
            scope.launch {
                if (currentDeviceProfileKey == null) PiliPlayerMenuStore.setAudioEffectPreset(context, preset)
                else PiliPlayerMenuStore.setDeviceAudioEffectPreset(context, currentDeviceProfileKey, preset)
            }
        }) else null,
        spatialAudioBadge = spatialAudioStatus.formatBadge(),
        audioOutputBadge = audioOutputDevice.takeUnless {
            it == com.android.purebilibili.core.player.audio.AudioOutputDeviceInfo.UNKNOWN
        }?.formatBadge(),
        audioOutputIdentity = "${audioOutputDevice.kind}:${audioOutputDevice.deviceId}",
        monoAudioEnabled = monoAudioEnabled,
        onMonoAudioEnabledChange = { enabled ->
            scope.launch { PiliPlayerMenuStore.setMonoAudioEnabled(context, enabled) }
        },
        bluetoothSafeGainEnabled = bluetoothSafeGainEnabled,
        onBluetoothSafeGainEnabledChange = { enabled ->
            scope.launch { PiliPlayerMenuStore.setBluetoothSafeGainEnabled(context, enabled) }
        },
        bluetoothDisconnectRewindEnabled = bluetoothDisconnectRewindEnabled,
        onBluetoothDisconnectRewindEnabledChange = { enabled ->
            scope.launch { PiliPlayerMenuStore.setBluetoothDisconnectRewindEnabled(context, enabled) }
        },
        bluetoothMediaButtonBehavior = bluetoothMediaButtonBehavior,
        onBluetoothMediaButtonBehaviorChange = { behavior ->
            scope.launch { PiliPlayerMenuStore.setBluetoothMediaButtonBehavior(context, behavior) }
        },
        audioSyncOffsetMs = audioSyncOffsetMs,
        onAudioSyncOffsetMsChange = currentDeviceProfileKey?.let { deviceKey ->
            { offsetMs ->
                val clamped = com.android.purebilibili.core.player.audio.clampBluetoothAvSyncOffsetMs(offsetMs)
                scope.launch { PiliPlayerMenuStore.setDeviceAudioSyncOffsetMs(context, deviceKey, clamped) }
            }
        },
        bluetoothHeadphoneHiResPolicyEnabled = bluetoothHeadphoneHiResPolicyEnabled,
        onBluetoothHeadphoneHiResPolicyEnabledChange = { enabled ->
            scope.launch { PiliPlayerMenuStore.setBluetoothHeadphoneHiResPolicyEnabled(context, enabled) }
        },
        isBackgroundPlaybackEnabled = backgroundEnabled,
        onBackgroundPlaybackChange = { value ->
            backgroundSession.select(value)
            scope.launch { backgroundSession.saveIfRemembered(context, value) }
        },
        onWatchLater = actions.onWatchLater,
        onShowNotes = actions.onShowNotes,
        onDownloadVideo = actions.onDownloadVideo,
        sleepTimerMinutes = timerMinutes,
        onSleepTimerChange = { minutes ->
            if (player != null) {
                val timer = minutes?.takeIf { it > 0 }?.let {
                    PlaybackSleepTimer.Countdown(it, SystemClock.elapsedRealtime() + it * 60_000L)
                }
                miniPlayerManager.setSleepTimer(player, timer)
            } else {
                AppStatusPillBus.showOrToast(context, context.getString(R.string.w9v_no_active_player))
            }
        },
        sleepWaitForCurrentVideoEnd = waitForCurrentEnd,
        onSleepWaitForCurrentVideoEndChange = { enabled ->
            if (player == null) {
                AppStatusPillBus.showOrToast(context, context.getString(R.string.w9v_no_active_player))
            } else if (enabled) {
                miniPlayerManager.sleepTimerExitApp = exitApp ?: false
                if (shouldFinishWaitingForCurrentVideoEnd(
                        playbackState = player.playbackState,
                        hasError = player.playerError != null,
                    )
                ) {
                    miniPlayerManager.triggerSleepAfterCurrentNow(player)
                } else {
                    miniPlayerManager.setSleepTimer(player, PlaybackSleepTimer.AfterCurrent(bvid, cid))
                }
            } else {
                miniPlayerManager.setSleepTimer(player, null)
            }
        },
        sleepExitApp = exitApp ?: miniPlayerManager.sleepTimerExitApp,
        onSleepExitAppChange = { value ->
            miniPlayerManager.sleepTimerExitApp = value
            scope.launch { PiliPlayerMenuStore.setSleepExitApp(context, value) }
        },
        cdnServiceLabels = cdnLabels,
        currentCdnServiceIndex = cdnPreference.ordinal,
        onCdnServiceSelected = if (player != null || actions.onReplacePlaybackSources != null) ({ index ->
            PlaybackCdnPreference.entries.getOrNull(index)?.let { selected ->
                runCatching { applyCdn(selected) }.onSuccess {
                    scope.launch { SettingsManager.setPlaybackCdnPreference(context, selected.storageValue) }
                }.onFailure {
                    AppStatusPillBus.showOrToast(context, it.toUserFriendlyMessage(context.getString(R.string.w9v_cdn_url_replace_failed)))
                }
            }
        }) else null,
        playingVideoCodec = playingVideoCodec,
    )
}

/** Replaces only this ExoPlayer, retaining its metadata, playhead, speed and playback intent. */
fun replacePiliPlayerSources(context: Context, player: ExoPlayer, videoUrl: String, audioUrl: String) {
    require(isEditablePlaybackUrl(videoUrl) && isEditablePlaybackUrl(audioUrl, true)) { context.getString(R.string.w9v_invalid_http_play_url) }
    val factory = buildPortraitCachedMediaSourceFactory(context)
    val oldItem = player.currentMediaItem
    val videoItem = (oldItem?.buildUpon() ?: MediaItem.Builder())
        .setUri(videoUrl)
        .setMimeType(null)
        .setCustomCacheKey(null)
        .build()
    val videoSource = factory.createMediaSource(videoItem)
    val source = if (audioUrl.isBlank()) videoSource else MergingMediaSource(
        videoSource,
        factory.createMediaSource(MediaItem.Builder().setUri(audioUrl).setMediaId("audio_${videoItem.mediaId}").build()),
    )
    val position = player.currentPosition.coerceAtLeast(0L)
    val intent = player.playWhenReady
    player.setMediaSource(source, position)
    player.prepare()
    player.playWhenReady = intent
}

private tailrec fun Context.findPiliActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findPiliActivity()
    else -> null
}
