@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.core.util.toUserFriendlyMessage

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import com.android.purebilibili.core.ui.AppAlertDialog as AlertDialog
import com.android.purebilibili.core.ui.components.AppOutlinedTextField as OutlinedTextField
import com.android.purebilibili.core.ui.components.AppText as Text
import com.android.purebilibili.core.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.core.ui.AppModalBottomSheet
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.player.PiliPlayerMenuStore
import com.android.purebilibili.feature.plugin.CdnSpeedTest
import com.android.purebilibili.feature.plugin.PlaybackCdnPreference
import com.android.purebilibili.feature.plugin.applyPlaybackCdnPreference
import com.android.purebilibili.feature.plugin.buildPlaybackCdnCandidates
import com.android.purebilibili.feature.video.ui.pager.buildPortraitCachedMediaSourceFactory
import com.android.purebilibili.feature.web.WebViewScreen
import kotlinx.coroutines.launch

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
    volumeControlsVisible: Boolean = false,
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
    val savedBackgroundEnabled by remember(context) { SettingsManager.getBackgroundPlaybackEnabled(context) }
        .collectAsStateWithLifecycle(
            initialValue = remember(context) { SettingsManager.getBackgroundPlaybackEnabledSync(context) }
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
    var volumeAvailable by remember(player) { mutableStateOf(false) }
    var dspPresetAvailable by remember(player) { mutableStateOf(false) }
    var volumeFailure by remember(player) { mutableStateOf<String?>("音频会话尚未就绪") }
    val audioEffectController = remember(player) {
        com.android.purebilibili.core.player.audio.PlayerAudioEffectController { availability ->
            volumeAvailable = availability.volumeGainAvailable
            dspPresetAvailable = availability.dspPresetAvailable
            volumeFailure = availability.unavailableReason
        }
    }
    var playingVideoCodec by remember(player) {
        mutableStateOf(player?.currentTracks?.let(::resolvePiliSelectedVideoCodec))
    }
    val currentAmplification by rememberUpdatedState(amplification)
    val currentAudioEffectPreset by rememberUpdatedState(audioEffectPreset)
    val storedCdnService by remember(context) { PiliPlayerMenuStore.cdnService(context) }
        .collectAsStateWithLifecycle(initialValue = PiliCdnService.AUTO.name)
    val cdnService = remember(storedCdnService) {
        PiliCdnService.entries.firstOrNull { it.name == storedCdnService } ?: PiliCdnService.AUTO
    }
    val cdnLabels = remember { PiliCdnService.entries.map { it.label } }
    val sourceKey = remember(videoUrl) { runCatching { java.net.URI(videoUrl).rawPath }.getOrNull().orEmpty() }
    val audioSourceKey = remember(audioUrl) { runCatching { java.net.URI(audioUrl).rawPath }.getOrNull().orEmpty() }
    val originalVideos = remember(player, bvid, cid, sourceKey) {
        actions.videoUrlCandidates.ifEmpty { listOf(videoUrl) }.filter { it.isNotBlank() }
    }
    val originalAudios = remember(player, bvid, cid, audioSourceKey) {
        actions.audioUrlCandidates.ifEmpty { listOf(audioUrl) }.filter { it.isNotBlank() }
    }
    fun applyCdn(service: PiliCdnService) {
        if (originalVideos.isEmpty() || currentIdentity.first != bvid || currentIdentity.second != cid) return
        val (video, audio) = if (service == PiliCdnService.AUTO) {
            val selected = applyPlaybackCdnPreference(
                candidates = buildPlaybackCdnCandidates(originalVideos, originalAudios),
                preference = PlaybackCdnPreference.AUTO,
                measuredPreference = CdnSpeedTest.recommendedPreference(),
            ).first()
            selected.videoUrl to (selected.audioUrl ?: originalAudios.firstOrNull().orEmpty())
        } else {
            selectPiliCdnUrl(originalVideos, service) to
                if (originalAudios.isEmpty()) "" else selectPiliCdnUrl(originalAudios, service)
        }
        if (video == videoUrl && audio == audioUrl) return
        val replacement = actions.onReplacePlaybackSources
        if (replacement != null) replacement(bvid, cid, video, audio)
        else if (player != null) replacePiliPlayerSources(context, player, video, audio)
    }
    // 起播选线由加载链路完成，菜单挂载不再替换播放源、重复 prepare。
    // 只有用户主动选择线路时才调用 applyCdn。

    // 100% 且原声直出时不需要音效实例；打开设置或启用任意硬件预设/增益时绑定 DSP 效果器。
    val needsGainEffect = volumeControlsVisible ||
        amplification > 1f ||
        audioEffectPreset != com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.OFF
    DisposableEffect(player, needsGainEffect) {
        fun bind(sessionId: Int) {
            if (!needsGainEffect || sessionId <= 0) {
                audioEffectController.release()
                volumeAvailable = false
                dspPresetAvailable = false
                volumeFailure = "音频会话尚未就绪"
                return
            }
            audioEffectController.bindOrUpdate(
                sessionId = sessionId,
                preset = currentAudioEffectPreset,
                amplification = currentAmplification,
                forceAttach = volumeControlsVisible,
            )
        }
        val listener = object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) = bind(audioSessionId)
            override fun onTracksChanged(tracks: Tracks) {
                playingVideoCodec = resolvePiliSelectedVideoCodec(tracks)
            }
        }
        player?.addListener(listener)
        bind(player?.audioSessionId ?: 0)
        onDispose {
            player?.removeListener(listener)
            audioEffectController.release()
        }
    }
    LaunchedEffect(player, audioEffectController, amplification, audioEffectPreset, needsGainEffect) {
        if (!needsGainEffect) return@LaunchedEffect
        val sessionId = player?.audioSessionId ?: 0
        if (sessionId > 0) {
            audioEffectController.bindOrUpdate(
                sessionId = sessionId,
                preset = audioEffectPreset,
                amplification = amplification,
                forceAttach = volumeControlsVisible,
            )
        }
    }

    var editUrls by remember(player, bvid, cid) { mutableStateOf(false) }
    var editedVideo by remember(player, bvid, cid, videoUrl) { mutableStateOf(videoUrl) }
    var editedAudio by remember(player, bvid, cid, audioUrl) { mutableStateOf(audioUrl) }
    var showReport by remember(bvid, aid) { mutableStateOf(false) }
    val sleepTimer = remember(player, context) { player?.let { PiliPlayerSleepTimer.forPlayer(it, context) } }
    val timerMinutes by remember(sleepTimer) {
        sleepTimer?.minutes ?: kotlinx.coroutines.flow.MutableStateFlow<Int?>(null)
    }.collectAsStateWithLifecycle()
    val waitForCurrentEnd by remember(sleepTimer) {
        sleepTimer?.waitingForCurrentVideoEnd ?: kotlinx.coroutines.flow.MutableStateFlow(false)
    }.collectAsStateWithLifecycle()
    val timerActivity = remember(context) { context.findPiliActivity() }
    LaunchedEffect(sleepTimer, timerActivity) {
        sleepTimer?.attachActivity(timerActivity)
    }
    SideEffect {
        exitApp?.let { sleepTimer?.exitApp = it }
    }

    if (editUrls) {
        val identity = bvid to cid
        AlertDialog(
            onDismissRequest = { editUrls = false },
            title = { Text("编辑播放地址") },
            text = {
                Column {
                    Text(title)
                    com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
                        OutlinedTextField(editedVideo, { editedVideo = it }, label = { Text("VIDEO URL") })
                    }
                    com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
                        OutlinedTextField(editedAudio, { editedAudio = it }, label = { Text("AUDIO URL（可留空）") })
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = isEditablePlaybackUrl(editedVideo) && isEditablePlaybackUrl(editedAudio, true), onClick = {
                    if (identity != currentIdentity) return@TextButton
                    runCatching {
                        val replacement = actions.onReplacePlaybackSources
                        if (replacement != null) replacement(identity.first, identity.second, editedVideo.trim(), editedAudio.trim())
                        else if (player != null) replacePiliPlayerSources(context, player, editedVideo.trim(), editedAudio.trim())
                    }.onSuccess { editUrls = false }.onFailure {
                        Toast.makeText(context, it.toUserFriendlyMessage("播放地址替换失败"), Toast.LENGTH_LONG).show()
                    }
                }) { Text("应用") }
            },
            dismissButton = { TextButton(onClick = { editUrls = false }) { Text("取消") } },
        )
    }
    if (showReport) {
        val reportHeight = LocalConfiguration.current.screenHeightDp.dp * 0.9f
        AppModalBottomSheet(
            onDismissRequest = { showReport = false },
            useWindowPredictiveBack = true,
            dragHandle = null,
        ) {
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth().heightIn(max = reportHeight),
            ) {
                WebViewScreen(
                    url = "https://www.bilibili.com/appeal/?avid=$aid",
                    title = "举报视频",
                    onBack = { showReport = false },
                )
            }
        }
    }
    return PiliPlayerMenuSession(
        onEditPlayUrl = if (player != null || actions.onReplacePlaybackSources != null) ({ editUrls = true }) else null,
        onReport = if (aid > 0) ({ showReport = true }) else null,
        playerVolume = if (volumeAvailable) amplification else 1f,
        onPlayerVolumeChange = if (volumeAvailable) ({ value ->
            scope.launch { PiliPlayerMenuStore.setAmplification(context, normalizePlayerAmplification(value)) }
        }) else null,
        playerVolumeUnavailableReason = volumeFailure,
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
            if (sleepTimer != null) sleepTimer.setTimer(minutes)
            else Toast.makeText(context, "尚无活动播放器", Toast.LENGTH_SHORT).show()
        },
        sleepWaitForCurrentVideoEnd = waitForCurrentEnd,
        onSleepWaitForCurrentVideoEndChange = { enabled ->
            if (sleepTimer == null) {
                Toast.makeText(context, "尚无活动播放器", Toast.LENGTH_SHORT).show()
            } else if (enabled) {
                sleepTimer.exitApp = exitApp ?: false
                sleepTimer.waitForCurrentVideoEnd()
            } else {
                sleepTimer.setTimer(null)
            }
        },
        sleepExitApp = exitApp ?: sleepTimer?.exitApp ?: false,
        onSleepExitAppChange = { value ->
            sleepTimer?.exitApp = value
            scope.launch { PiliPlayerMenuStore.setSleepExitApp(context, value) }
        },
        cdnServiceLabels = cdnLabels,
        currentCdnServiceIndex = cdnService.ordinal,
        onCdnServiceSelected = if (player != null || actions.onReplacePlaybackSources != null) ({ index ->
            PiliCdnService.entries.getOrNull(index)?.let { selected ->
                runCatching { applyCdn(selected) }.onSuccess {
                    scope.launch { PiliPlayerMenuStore.setCdnService(context, selected.name) }
                }.onFailure {
                    Toast.makeText(context, it.toUserFriendlyMessage("CDN 地址替换失败"), Toast.LENGTH_LONG).show()
                }
            }
        }) else null,
        playingVideoCodec = playingVideoCodec,
    )
}

/** Replaces only this ExoPlayer, retaining its metadata, playhead, speed and playback intent. */
fun replacePiliPlayerSources(context: Context, player: ExoPlayer, videoUrl: String, audioUrl: String) {
    require(isEditablePlaybackUrl(videoUrl) && isEditablePlaybackUrl(audioUrl, true)) { "请输入有效的 HTTP(S) 播放地址" }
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
