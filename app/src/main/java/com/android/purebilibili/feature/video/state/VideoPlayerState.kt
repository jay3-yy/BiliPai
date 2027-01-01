// 文件路径: feature/video/VideoPlayerState.kt
@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.state


import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.PlayerBackgroundPlaybackSessions
import com.android.purebilibili.feature.video.VideoActivity
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.PlaybackRecoveryUpdate
import com.android.purebilibili.feature.video.viewmodel.isTruncatedMediaCacheFailure

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.*
import androidx.core.app.NotificationCompat
import androidx.media3.common.Format
import androidx.media3.common.C
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Scale
import coil3.transform.RoundedCornersTransformation
import com.android.purebilibili.R
import com.android.purebilibili.core.lifecycle.AbandonableResource
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.player.PlayerVolumeController
import com.android.purebilibili.core.player.isInMultiWindowPlaybackMode
import com.android.purebilibili.core.player.isNetworkPlaybackError
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.NetworkUtils
import com.android.purebilibili.data.model.VideoLoadError
import com.android.purebilibili.feature.video.playback.session.PlayerHistorySessions
import com.android.purebilibili.core.store.DataSaverState
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.PlaybackCompletionBehavior
import com.android.purebilibili.feature.video.playback.audio.isPremiumAudioPlaybackFailure
import com.android.purebilibili.feature.video.playback.session.resolvePlaybackPauseDecision
import com.android.purebilibili.feature.video.playback.session.PlaybackWindowLifecycle
import com.android.purebilibili.feature.video.screen.findActivity
import com.android.purebilibili.feature.video.playback.session.resolvePlaybackResumeDecision
import com.android.purebilibili.feature.video.playback.session.PlaybackPauseOwner
import com.android.purebilibili.feature.video.playback.session.PendingPlaybackUserAction
import com.android.purebilibili.feature.video.playback.session.PlaybackFirstFrameTracker
import com.android.purebilibili.feature.video.playback.session.PlaybackUserActionTracker
import com.android.purebilibili.feature.video.playback.session.schedulePlaybackRelease
import com.android.purebilibili.feature.video.ui.overlay.PlaybackDebugInfo
import com.android.purebilibili.feature.video.viewmodel.resolvePlaybackCompletionRepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppStatusPillBus


private const val NOTIFICATION_ID = 1001
private const val CHANNEL_ID = "media_playback_channel"
private const val THEME_COLOR = 0xFFFB7299.toInt()

internal const val AUDIO_ONLY_PLAYER_TARGET_BUFFER_BYTES = 4 * 1024 * 1024
internal const val LOW_RAM_PLAYER_TARGET_BUFFER_BYTES = 16 * 1024 * 1024
internal const val NORMAL_PLAYER_TARGET_BUFFER_BYTES = 28 * 1024 * 1024
internal const val RESILIENT_PLAYER_TARGET_BUFFER_BYTES = 40 * 1024 * 1024

internal data class PlayerBufferPolicy(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    /** Forward-buffer target in wall-clock milliseconds, converted to media time at playback speed. */
    val earlyPlaybackMaxBufferMs: Int,
    val targetBufferBytes: Int = NORMAL_PLAYER_TARGET_BUFFER_BYTES,
    /** Retained back-buffer in RAM so short backward seeks resume immediately without re-downloading. */
    val backBufferMs: Int = 15_000,
)

internal fun resolvePlayerBufferPolicy(
    isOnWifi: Boolean,
    resilient: Boolean = false,
    isLowRamDevice: Boolean = false,
): PlayerBufferPolicy {
    val baseTargetBytes = if (isLowRamDevice) {
        LOW_RAM_PLAYER_TARGET_BUFFER_BYTES
    } else {
        NORMAL_PLAYER_TARGET_BUFFER_BYTES
    }
    val backBufferMs = if (isLowRamDevice) 5_000 else 15_000
    val normal = if (isOnWifi) {
        PlayerBufferPolicy(
            minBufferMs = 10000,
            maxBufferMs = if (isLowRamDevice) 25_000 else 35_000,
            bufferForPlaybackMs = 700,
            bufferForPlaybackAfterRebufferMs = 1400,
            earlyPlaybackMaxBufferMs = 6000,
            targetBufferBytes = baseTargetBytes,
            backBufferMs = backBufferMs,
        )
    } else {
        PlayerBufferPolicy(
            minBufferMs = 12000,
            maxBufferMs = if (isLowRamDevice) 30_000 else 40_000,
            bufferForPlaybackMs = 1000,
            bufferForPlaybackAfterRebufferMs = 2200,
            earlyPlaybackMaxBufferMs = 4000,
            targetBufferBytes = baseTargetBytes,
            backBufferMs = backBufferMs,
        )
    }
    return if (!resilient) normal else normal.copy(
        minBufferMs = maxOf(normal.minBufferMs, 20_000),
        maxBufferMs = maxOf(normal.maxBufferMs, if (isLowRamDevice) 35_000 else 50_000),
        bufferForPlaybackAfterRebufferMs = maxOf(normal.bufferForPlaybackAfterRebufferMs, 2_500),
        earlyPlaybackMaxBufferMs = maxOf(normal.earlyPlaybackMaxBufferMs, 15_000),
        targetBufferBytes = if (isLowRamDevice) {
            minOf(NORMAL_PLAYER_TARGET_BUFFER_BYTES, RESILIENT_PLAYER_TARGET_BUFFER_BYTES)
        } else {
            RESILIENT_PLAYER_TARGET_BUFFER_BYTES
        },
    )
}

/** 前段目标按实际播放时长折算，并始终覆盖起播/恢复门槛及测量余量。 */
internal fun resolveEarlyPlaybackBufferLimitUs(
    earlyPlaybackMaxBufferMs: Int,
    bufferForPlaybackMs: Int,
    bufferForPlaybackAfterRebufferMs: Int,
    playbackSpeed: Float,
): Long {
    val speed = playbackSpeed.takeIf { it.isFinite() && it > 0f } ?: 1f
    val requiredUs = (maxOf(bufferForPlaybackMs, bufferForPlaybackAfterRebufferMs) * 1_000.0 * speed).toLong()
    val targetUs = (earlyPlaybackMaxBufferMs * 1_000.0 * speed).toLong()
    return maxOf(targetUs, requiredUs + 250_000L)
}

/**
 * Avoid downloading far ahead until the viewer has committed to the first quarter of a VOD.
 *
 * Streams and media periods with an unknown duration keep the regular load-control behavior.
 */
internal fun shouldLimitEarlyPlaybackBuffer(
    playbackPositionUs: Long,
    mediaPeriodDurationUs: Long
): Boolean {
    if (playbackPositionUs < 0L || mediaPeriodDurationUs <= 0L) return false
    return playbackPositionUs < mediaPeriodDurationUs / 4L
}

/**
 * 进入详情的第一时刻 mediaPeriodId 可能为 null（period 尚未就绪），
 * 此时同样按「开头」限流，否则限流失效、一进页面就预缓冲满 maxBuffer。
 * 有 period 但时长未知（直播等）维持常规策略。
 */
internal fun shouldLimitEarlyPlaybackBufferForPeriod(
    hasKnownMediaPeriod: Boolean,
    playbackPositionUs: Long,
    mediaPeriodDurationUs: Long
): Boolean = !hasKnownMediaPeriod ||
    shouldLimitEarlyPlaybackBuffer(
        playbackPositionUs = playbackPositionUs,
        mediaPeriodDurationUs = mediaPeriodDurationUs
    )

internal fun resolveEffectiveTargetBufferBytes(
    videoTargetBufferBytes: Int,
    hasVideoTrackSelected: Boolean,
): Int = if (hasVideoTrackSelected) {
    videoTargetBufferBytes
} else {
    minOf(videoTargetBufferBytes, AUDIO_ONLY_PLAYER_TARGET_BUFFER_BYTES)
}

/**
 * [DefaultLoadControl] has static duration thresholds and keeps a fixed byte ceiling even
 * after video tracks are disabled for background audio. This wrapper caps the forward buffer
 * during the first quarter, enforces the byte ceiling at all times, and shrinks/trims the
 * allocator to [AUDIO_ONLY_PLAYER_TARGET_BUFFER_BYTES] whenever no video track is selected.
 */
private class FirstQuarterAwareLoadControl(
    private val delegate: LoadControl,
    private val allocator: androidx.media3.exoplayer.upstream.DefaultAllocator,
    private val videoTargetBufferBytes: Int,
    private val earlyPlaybackMaxBufferMs: Int,
    private val bufferForPlaybackMs: Int,
    private val bufferForPlaybackAfterRebufferMs: Int,
    private val adaptiveRelaxedEarlyBufferMs: Int = maxOf(earlyPlaybackMaxBufferMs, 12_000),
    private val shouldRelaxEarlyBuffer: () -> Boolean = {
        com.android.purebilibili.feature.plugin.CdnTransferRuntime.shouldRelaxEarlyBuffer()
    },
) : LoadControl by delegate {
    private val period = androidx.media3.common.Timeline.Period()
    @Volatile
    private var hasVideoTrackSelected: Boolean = true

    // Kotlin interface delegation does not forward Java default methods. Media3 invokes these
    // PlayerId-based overloads directly, so forward them explicitly instead of falling back to
    // the deprecated defaults that throw "not implemented".
    override fun onPrepared(playerId: PlayerId) {
        hasVideoTrackSelected = true
        delegate.onPrepared(playerId)
    }

    override fun onTracksSelected(
        parameters: LoadControl.Parameters,
        trackGroups: TrackGroupArray,
        trackSelections: Array<ExoTrackSelection?>
    ) {
        delegate.onTracksSelected(parameters, trackGroups, trackSelections)
        val selectedNonNull = trackSelections.filterNotNull()
        val videoSelected = selectedNonNull.isEmpty() || selectedNonNull.any { selection ->
            selection.trackGroup.type == C.TRACK_TYPE_VIDEO ||
                androidx.media3.common.MimeTypes.isVideo(selection.selectedFormat.sampleMimeType)
        }
        hasVideoTrackSelected = videoSelected
        val targetBytes = resolveEffectiveTargetBufferBytes(
            videoTargetBufferBytes = videoTargetBufferBytes,
            hasVideoTrackSelected = videoSelected,
        )
        allocator.setTargetBufferSize(targetBytes)
        if (!videoSelected) {
            allocator.trim()
        }
    }

    override fun onStopped(playerId: PlayerId) {
        hasVideoTrackSelected = true
        delegate.onStopped(playerId)
    }

    override fun onReleased(playerId: PlayerId) {
        hasVideoTrackSelected = true
        delegate.onReleased(playerId)
    }

    override fun getBackBufferDurationUs(playerId: PlayerId): Long =
        delegate.getBackBufferDurationUs(playerId)

    override fun retainBackBufferFromKeyframe(playerId: PlayerId): Boolean =
        delegate.retainBackBufferFromKeyframe(playerId)

    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
        val effectiveTargetBytes = resolveEffectiveTargetBufferBytes(
            videoTargetBufferBytes = videoTargetBufferBytes,
            hasVideoTrackSelected = hasVideoTrackSelected,
        )
        if (allocator.totalBytesAllocated >= effectiveTargetBytes) {
            return false
        }
        val hasKnownMediaPeriod = parameters.mediaPeriodId != null
        val periodDurationUs = if (hasKnownMediaPeriod) {
            runCatching {
                parameters.timeline
                    .getPeriodByUid(parameters.mediaPeriodId!!.periodUid, period)
                    .durationUs
            }.getOrDefault(C.TIME_UNSET)
        } else {
            C.TIME_UNSET
        }
        val limitEarlyBuffer = shouldLimitEarlyPlaybackBufferForPeriod(
            hasKnownMediaPeriod = hasKnownMediaPeriod,
            playbackPositionUs = parameters.playbackPositionUs,
            mediaPeriodDurationUs = periodDurationUs
        )
        return if (limitEarlyBuffer) {
            val effectiveEarlyMaxMs = if (shouldRelaxEarlyBuffer()) {
                maxOf(earlyPlaybackMaxBufferMs, adaptiveRelaxedEarlyBufferMs)
            } else {
                earlyPlaybackMaxBufferMs
            }
            parameters.bufferedDurationUs < resolveEarlyPlaybackBufferLimitUs(
                earlyPlaybackMaxBufferMs = effectiveEarlyMaxMs,
                bufferForPlaybackMs = bufferForPlaybackMs,
                bufferForPlaybackAfterRebufferMs = bufferForPlaybackAfterRebufferMs,
                playbackSpeed = parameters.playbackSpeed,
            )
        } else {
            delegate.shouldContinueLoading(parameters)
        }
    }

    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean =
        delegate.shouldStartPlayback(parameters)
}

/** 新播放器按当前网络、设备内存档位和缓冲偏好创建；复用中的播放器保持现有配置。 */
internal fun createVideoLoadControl(context: Context): LoadControl {
    val isLowEndDevice = com.android.purebilibili.core.ui.adaptive.resolveLowEndDeviceBaseline(context)
    val resilient = SettingsManager.getResilientVideoBufferSync(context) ||
        com.android.purebilibili.core.util.NetworkQualityGuard.isSlowNetwork()
    val policy = resolvePlayerBufferPolicy(
        isOnWifi = DataSaverState.get(context).isOnWifi,
        resilient = resilient,
        isLowRamDevice = isLowEndDevice,
    )
    return createVideoLoadControl(policy)
}

internal fun createVideoLoadControl(policy: PlayerBufferPolicy): LoadControl {
    val allocator = androidx.media3.exoplayer.upstream.DefaultAllocator(
        /* trimOnReset = */ true,
        /* individualAllocationSize = */ C.DEFAULT_BUFFER_SEGMENT_SIZE,
    )
    return FirstQuarterAwareLoadControl(
        delegate = androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setAllocator(allocator)
            .setBufferDurationsMs(
                policy.minBufferMs,
                policy.maxBufferMs,
                policy.bufferForPlaybackMs,
                policy.bufferForPlaybackAfterRebufferMs,
            )
            .setBackBuffer(policy.backBufferMs, /* retainBackBufferFromKeyframe = */ true)
            .setTargetBufferBytes(policy.targetBufferBytes)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build(),
        allocator = allocator,
        videoTargetBufferBytes = policy.targetBufferBytes,
        earlyPlaybackMaxBufferMs = policy.earlyPlaybackMaxBufferMs,
        bufferForPlaybackMs = policy.bufferForPlaybackMs,
        bufferForPlaybackAfterRebufferMs = policy.bufferForPlaybackAfterRebufferMs,
        adaptiveRelaxedEarlyBufferMs = if (policy.earlyPlaybackMaxBufferMs >= 6_000) 12_000 else 8_000,
    )
}

/** 短视频预览、实况动图与循环壁纸使用的轻量缓冲策略：更快首帧且显著降低内存上限。 */
internal fun createCompactPreviewLoadControl(): LoadControl =
    androidx.media3.exoplayer.DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs = */ 2_500,
            /* maxBufferMs = */ 8_000,
            /* bufferForPlaybackMs = */ 350,
            /* bufferForPlaybackAfterRebufferMs = */ 700,
        )
        .setTargetBufferBytes(8 * 1024 * 1024)
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()

internal fun ExoPlayer.Builder.withCompactPreviewLoadControl(): ExoPlayer.Builder =
    setLoadControl(createCompactPreviewLoadControl())

/** 本地离线文件播放使用的紧凑缓冲策略：避免对本地存储做 50s/131MB 默认网络级预缓冲。 */
internal fun createLocalFileLoadControl(): LoadControl =
    androidx.media3.exoplayer.DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs = */ 4_000,
            /* maxBufferMs = */ 10_000,
            /* bufferForPlaybackMs = */ 400,
            /* bufferForPlaybackAfterRebufferMs = */ 800,
        )
        .setTargetBufferBytes(16 * 1024 * 1024)
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()

internal fun ExoPlayer.Builder.withLocalFileLoadControl(): ExoPlayer.Builder =
    setLoadControl(createLocalFileLoadControl())

/** 直播流低延迟有界缓冲策略：缩短起播等待并限制前向缓存上限，同时为高码率原画保留足够的首播音视频对齐缓冲。 */
internal fun createLiveLoadControl(): LoadControl =
    androidx.media3.exoplayer.DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs = */ 4_000,
            /* maxBufferMs = */ 15_000,
            /* bufferForPlaybackMs = */ 1_000,
            /* bufferForPlaybackAfterRebufferMs = */ 1_500,
        )
        .setTargetBufferBytes(16 * 1024 * 1024)
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()

internal fun shouldReuseMiniPlayerAtEntry(
    isMiniPlayerActive: Boolean,
    miniPlayerBvid: String?,
    miniPlayerCid: Long,
    hasMiniPlayerInstance: Boolean,
    requestBvid: String,
    requestCid: Long
): Boolean {
    if (!isMiniPlayerActive || !hasMiniPlayerInstance) return false
    if (miniPlayerBvid != requestBvid) return false
    if (com.android.purebilibili.core.store.isLocalAudioId(requestBvid)) return true
    if (requestCid <= 0L) return miniPlayerCid > 0L
    return miniPlayerCid > 0L && miniPlayerCid == requestCid
}

/**
 * 栈顶已不是本详情（合集列表再进另一集、详情压详情等）时，应立刻挂起本地 player，
 * 否则上一级画面仍在后台出声，新详情只有封面/黑屏。
 */
internal fun shouldSuspendLocalPlaybackWhenSessionInactive(
    playbackSessionActive: Boolean,
    isOwnedByPlaybackHandoff: Boolean = false,
    isOwnedByAudioMode: Boolean = false,
): Boolean {
    // Mini/audio handoff keeps the same ExoPlayer after the detail session ends.
    // Muting/pausing here would also clear the transferred session's playback intent.
    if (isOwnedByPlaybackHandoff || isOwnedByAudioMode) return false
    return !playbackSessionActive
}

internal fun shouldTreatPlayerAsOwnedByPlaybackHandoff(
    isMiniPlayerActive: Boolean,
    isPlayerManaged: Boolean,
    isMiniMode: Boolean,
    isLeavingByNavigation: Boolean = false,
    isAudioNowPlayingActive: Boolean = false,
    isInAppBackgroundAudioAllowed: Boolean = false,
): Boolean = isMiniPlayerActive && isPlayerManaged &&
    (isMiniMode || (isLeavingByNavigation && (isAudioNowPlayingActive || isInAppBackgroundAudioAllowed)))

internal fun shouldResumeSuspendedLocalPlayback(
    playbackSessionActive: Boolean,
    entryTransitionFinished: Boolean,
    isOwnedByPlaybackHandoff: Boolean = false,
    isOwnedByAudioMode: Boolean = false,
): Boolean = isOwnedByAudioMode || isOwnedByPlaybackHandoff ||
    (playbackSessionActive && entryTransitionFinished)

/**
 * 进入新详情时，若全局小窗/外部 player 仍在播「另一支」视频，应立即静音停播，
 * 避免合集列表进详情时继续响上一级声音。
 */
internal fun shouldHaltForeignPlaybackOnVideoEntry(
    incomingBvid: String,
    activeBvid: String?,
    isPlaybackLikelyActive: Boolean
): Boolean {
    val target = incomingBvid.trim()
    if (target.isBlank() || !isPlaybackLikelyActive) return false
    val active = activeBvid?.trim().orEmpty()
    if (active.isBlank()) return false
    return active != target
}

internal fun shouldRestoreCachedUiState(
    cachedBvid: String?,
    cachedCid: Long,
    requestBvid: String,
    requestCid: Long
): Boolean {
    if (cachedBvid != requestBvid) return false
    if (com.android.purebilibili.core.store.isLocalAudioId(requestBvid)) return true
    if (requestCid <= 0L) return cachedCid > 0L
    return cachedCid > 0L && cachedCid == requestCid
}

internal fun resolveApiDimensionIsVertical(
    width: Int,
    height: Int,
    rotate: Int = 0
): Boolean {
    if (width <= 0 || height <= 0) return false
    val normalizedRotate = ((rotate % 360) + 360) % 360
    val shouldSwap = rotate == 1 || normalizedRotate == 90 || normalizedRotate == 270
    val effectiveWidth = if (shouldSwap) height else width
    val effectiveHeight = if (shouldSwap) width else height
    return effectiveHeight > effectiveWidth
}

internal data class DecodedVideoOrientation(val bvid: String, val cid: Long, val vertical: Boolean) {
    fun matches(info: com.android.purebilibili.data.model.response.ViewInfo?): Boolean =
        info != null && bvid.isNotBlank() && cid > 0L && info.bvid == bvid && info.cid == cid

    fun isPrimaryPage(info: com.android.purebilibili.data.model.response.ViewInfo?): Boolean =
        matches(info) && (info?.pages.isNullOrEmpty() || info?.pages?.firstOrNull()?.cid == cid)
}

internal fun resolveDecodedVideoSizeIsVertical(
    width: Int,
    height: Int,
    unappliedRotationDegrees: Int = 0,
): Boolean {
    if (width <= 0 || height <= 0) return false
    val normalizedRotate = ((unappliedRotationDegrees % 360) + 360) % 360
    val shouldSwap = normalizedRotate == 90 || normalizedRotate == 270
    val effectiveWidth = if (shouldSwap) height else width
    val effectiveHeight = if (shouldSwap) width else height
    return effectiveHeight > effectiveWidth
}

internal fun formatPlaybackDebugBitrate(bitsPerSecond: Int): String {
    if (bitsPerSecond <= 0) return ""
    return if (bitsPerSecond >= 1_000_000) {
        val mbps = bitsPerSecond / 1_000_000f
        val decimals = if (abs(mbps - mbps.roundToInt()) < 0.05f) 0 else 1
        "%.${decimals}f Mbps".format(java.util.Locale.US, mbps)
    } else {
        "${(bitsPerSecond / 1000f).roundToInt()} kbps"
    }
}

internal fun formatPlaybackDebugFrameRate(frameRate: Float): String {
    if (frameRate <= 0f) return ""
    val roundedInt = frameRate.roundToInt().toFloat()
    return when {
        abs(frameRate - roundedInt) < 0.01f -> "${roundedInt.toInt()} fps"
        abs(frameRate * 10f - (frameRate * 10f).roundToInt()) < 0.01f ->
            "%.1f fps".format(java.util.Locale.US, frameRate)
        else -> "%.2f fps".format(java.util.Locale.US, frameRate)
    }
}

internal fun resolvePlaybackCodecLabel(sampleMimeType: String?): String {
    val mime = sampleMimeType?.lowercase()?.trim().orEmpty()
    if (mime.isBlank()) return ""
    return when {
        mime.contains("hevc") || mime.contains("h265") -> "HEVC"
        mime.contains("avc") || mime.contains("h264") -> "H.264"
        mime.contains("av01") || mime.contains("av1") -> "AV1"
        mime.contains("vp9") -> "VP9"
        mime.contains("mp4a") || mime.contains("aac") -> "AAC"
        mime.contains("opus") -> "Opus"
        mime.contains("flac") -> "FLAC"
        mime.contains("eac3") -> "E-AC-3"
        mime.contains("ac3") -> "AC-3"
        else -> mime.substringAfter('/').uppercase()
    }
}

internal fun applyPlaybackResolutionDebugInfo(
    current: PlaybackDebugInfo,
    width: Int,
    height: Int
): PlaybackDebugInfo {
    if (width <= 0 || height <= 0) return current
    return current.copy(resolution = "$width x $height")
}

internal fun applyVideoFormatDebugInfo(
    current: PlaybackDebugInfo,
    format: Format?,
    decoderName: String? = null
): PlaybackDebugInfo {
    if (format == null && decoderName.isNullOrBlank()) return current
    val bitrate = formatPlaybackDebugBitrate(format?.bitrate ?: 0)
    val codec = resolvePlaybackCodecLabel(format?.sampleMimeType)
    val frameRate = formatPlaybackDebugFrameRate(format?.frameRate ?: 0f)
    var updated = current
    if (format != null) {
        updated = applyPlaybackResolutionDebugInfo(updated, format.width, format.height).copy(
            videoBitrate = bitrate.ifBlank { updated.videoBitrate },
            videoCodec = codec.ifBlank { updated.videoCodec },
            frameRate = frameRate.ifBlank { updated.frameRate }
        )
    }
    if (!decoderName.isNullOrBlank()) {
        updated = updated.copy(videoDecoder = decoderName)
    }
    return updated
}

internal fun applyAudioFormatDebugInfo(
    current: PlaybackDebugInfo,
    format: Format?,
    decoderName: String? = null
): PlaybackDebugInfo {
    if (format == null && decoderName.isNullOrBlank()) return current
    var updated = current
    if (format != null) {
        updated = updated.copy(
            audioBitrate = formatPlaybackDebugBitrate(format.bitrate).ifBlank { updated.audioBitrate },
            audioCodec = resolvePlaybackCodecLabel(format.sampleMimeType).ifBlank { updated.audioCodec }
        )
    }
    if (!decoderName.isNullOrBlank()) {
        updated = updated.copy(audioDecoder = decoderName)
    }
    return updated
}

internal fun resolvePlaybackStateDebugLabel(playbackState: Int): String {
    return when (playbackState) {
        Player.STATE_IDLE -> "IDLE"
        Player.STATE_BUFFERING -> "BUFFERING"
        Player.STATE_READY -> "READY"
        Player.STATE_ENDED -> "ENDED"
        else -> playbackState.toString()
    }
}

internal fun applyPlaybackStateDebugInfo(
    current: PlaybackDebugInfo,
    playbackState: Int,
    playWhenReady: Boolean,
    isPlaying: Boolean
): PlaybackDebugInfo {
    return current.copy(
        playbackState = resolvePlaybackStateDebugLabel(playbackState),
        playWhenReady = playWhenReady.toString(),
        isPlaying = isPlaying.toString()
    )
}

internal fun applyRenderedFirstFrameDebugInfo(
    current: PlaybackDebugInfo
): PlaybackDebugInfo {
    return current.copy(
        firstFrame = "rendered",
        lastVideoEvent = "first frame rendered"
    )
}

/**
 * Media swap (合集换片 / setMediaItem) 后旧首帧标志必须清掉，
 * 否则封面状态机误用「已出画」立刻揭开，露出黑屏只有声音。
 */
internal fun applyMediaTransitionFirstFrameReset(
    current: PlaybackDebugInfo
): PlaybackDebugInfo {
    return current.copy(
        firstFrame = "",
        lastLoadError = "",
        lastVideoEvent = "media transition"
    )
}

/**
 * 单曲循环会重复当前媒体项，但不会更换媒体源；此时必须保留已出画标志，
 * 否则封面会重新显示，并可能因为没有新的首帧回调而一直盖住正在播放的视频。
 */
internal fun shouldResetFirstFrameForMediaItemTransition(reason: Int): Boolean {
    return reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
}

internal fun applyPlaybackLoadErrorDebugInfo(
    current: PlaybackDebugInfo,
    errorCodeName: String,
    message: String?
): PlaybackDebugInfo {
    val summary = listOf(errorCodeName.trim(), message.orEmpty().trim())
        .filter { it.isNotBlank() }
        .joinToString(": ")
    if (summary.isBlank()) return current
    return current.copy(lastLoadError = summary)
}

internal fun applyDroppedVideoFramesDebugInfo(
    current: PlaybackDebugInfo,
    droppedFrameCount: Int
): PlaybackDebugInfo {
    if (droppedFrameCount <= 0) return current
    val previousCount = current.droppedFrames.toIntOrNull() ?: 0
    val totalDroppedFrames = previousCount + droppedFrameCount
    return current.copy(
        droppedFrames = totalDroppedFrames.toString(),
        lastVideoEvent = "dropped $droppedFrameCount frames"
    )
}

internal fun applyBandwidthEstimateDebugInfo(
    current: PlaybackDebugInfo,
    bitrateEstimate: Long
): PlaybackDebugInfo {
    if (bitrateEstimate <= 0L) return current
    return current.copy(
        bandwidthEstimate = formatPlaybackDebugBitrate(
            bitrateEstimate.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        )
    )
}

internal fun applyVideoEventDebugInfo(
    current: PlaybackDebugInfo,
    eventSummary: String
): PlaybackDebugInfo {
    val normalizedEvent = eventSummary.trim()
    if (normalizedEvent.isBlank()) return current
    return current.copy(lastVideoEvent = normalizedEvent)
}

internal fun applyAudioEventDebugInfo(
    current: PlaybackDebugInfo,
    eventSummary: String
): PlaybackDebugInfo {
    val normalizedEvent = eventSummary.trim()
    if (normalizedEvent.isBlank()) return current
    return current.copy(lastAudioEvent = normalizedEvent)
}

@androidx.compose.runtime.Stable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class VideoPlayerState(
    val context: Context,
    val player: ExoPlayer,
    //  性能优化：传入受管理的 CoroutineScope，避免内存泄漏
    private val scope: CoroutineScope
) {
    internal var playbackRecoveryUpdates: StateFlow<PlaybackRecoveryUpdate?> = MutableStateFlow(null)

    // 🎯 [修复] 使用 MiniPlayerManager 管理的全局 MediaSession
    private val miniPlayerManager = MiniPlayerManager.getInstance(context)
    // 📱 竖屏视频状态 - 双重验证机制
    // 来源1: API dimension 字段（预判断，快速可用）
    // 来源2: 播放器 onVideoSizeChanged（精确验证，需要等待加载）
    
    private val _isVerticalVideo = MutableStateFlow(false)
    val isVerticalVideo: StateFlow<Boolean> = _isVerticalVideo.asStateFlow()
    
    // 📐 视频尺寸（来自播放器回调，精确值）
    private val _videoSize = MutableStateFlow(Pair(0, 0))
    val videoSize: StateFlow<Pair<Int, Int>> = _videoSize.asStateFlow()
    
    // 🎯 API 预判断值（用于视频加载前的 UI 显示）
    private val _apiDimension = MutableStateFlow<Pair<Int, Int>?>(null)
    val apiDimension: StateFlow<Pair<Int, Int>?> = _apiDimension.asStateFlow()

    val hasRenderedFirstFrame: StateFlow<Boolean> = PlaybackFirstFrameTracker.observe(player)
    internal val hasPlayedCurrentMedia: StateFlow<Boolean> = PlaybackFirstFrameTracker.observeHasPlayed(player)
    private val _debugInfo = MutableStateFlow(
        if (hasRenderedFirstFrame.value) applyRenderedFirstFrameDebugInfo(PlaybackDebugInfo())
        else PlaybackDebugInfo()
    )
    val debugInfo: StateFlow<PlaybackDebugInfo> = kotlinx.coroutines.flow.combine(
        _debugInfo, com.android.purebilibili.core.player.VideoDecoderDiagnostics.observe(player)
    ) { info, decoder ->
        info.copy(
            videoDecoder = decoder.decoderName,
            videoDecoderType = decoder.kind.localizedLabel(context),
            videoDecoderPreference = decoder.preference,
            videoDecoderFallbackReason = decoder.fallbackReason,
            videoDecoderDropWarning = decoder.dropRateWarning,
        )
    }.stateIn(scope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(0), _debugInfo.value)
    /** 当前解码视频格式，供需要严格旁路 HDR 的输出效果使用。 */
    private val _videoInputFormat = MutableStateFlow<Format?>(null)
    val videoInputFormat: StateFlow<Format?> = _videoInputFormat.asStateFlow()
    private val _diagnosticEvents = MutableStateFlow<List<String>>(emptyList())
    val diagnosticEvents: StateFlow<List<String>> = _diagnosticEvents.asStateFlow()
    private var networkFailureMedia: Triple<String, Long, String>? = null
    private val networkFailures = ArrayDeque<Pair<Long, PlaybackHttpLoadFailure>>()
    private var terminalFailureAccount: String? = null
    val pendingUserAction: StateFlow<PendingPlaybackUserAction?> =
        PlaybackUserActionTracker.stateFor(player)
    private var pendingResumeIntentAfterBuffering = false
    
    // 📱 竖屏全屏模式状态
    private val _isPortraitFullscreen = MutableStateFlow(false)
    val isPortraitFullscreen: StateFlow<Boolean> = _isPortraitFullscreen.asStateFlow()
    
    // 🔍 验证来源标记
    enum class VerticalVideoSource {
        UNKNOWN,  // 未知
        API,      // 来自 API dimension 字段
        PLAYER    // 来自播放器回调（精确）
    }
    private val _decodedOrientation = MutableStateFlow<DecodedVideoOrientation?>(null)
    internal val decodedOrientation = _decodedOrientation.asStateFlow()

    private fun recordDecodedOrientation(size: androidx.media3.common.VideoSize) {
        if (size.width <= 0 || size.height <= 0) return
        val media = PlayerHistorySessions.forPlayer(player).boundMedia() ?: return
        _decodedOrientation.value = DecodedVideoOrientation(
            media.first, media.second,
            resolveDecodedVideoSizeIsVertical(size.width, size.height, size.unappliedRotationDegrees),
        )
    }

    private val _verticalVideoSource = MutableStateFlow(VerticalVideoSource.UNKNOWN)
    val verticalVideoSource: StateFlow<VerticalVideoSource> = _verticalVideoSource.asStateFlow()

    private fun appendDiagnosticEvent(event: String) {
        val positionLabel = FormatUtils.formatDuration(player.currentPosition.coerceAtLeast(0L))
        val diagnosticsEnabled = com.android.purebilibili.core.store.PlayerSettingsCache
            .isPlayerDiagnosticLoggingEnabled()
        val formattedEvent = "$positionLabel | $event"
        _diagnosticEvents.update { current ->
            com.android.purebilibili.feature.video.ui.overlay.resolvePlaybackDiagnosticEvents(
                current = current,
                event = formattedEvent,
                diagnosticsEnabled = diagnosticsEnabled
            )
        }
    }

    fun recordDiagnosticEvent(event: String) {
        appendDiagnosticEvent(event)
    }

    internal fun playbackNetworkReport(
        bvid: String,
        cid: Long,
        quality: Int?,
        videoUrl: String,
        audioUrl: String?,
        refreshError: VideoLoadError?,
    ): String {
        val activeMedia = PlayerHistorySessions.forPlayer(player).boundMedia()
        val reportCid = cid.takeIf { it > 0L } ?: activeMedia?.takeIf { it.first == bvid }?.second ?: 0L
        val reportMedia = bvid to reportCid
        val account = com.android.purebilibili.data.repository.videoPlaybackAccountScope()
        val currentError = player.playerError.takeIf { activeMedia == reportMedia && terminalFailureAccount == account }
        val recentRequests = if (networkFailureMedia == Triple(bvid, reportCid, account)) {
            networkFailures.map { (time, failure) ->
                PlaybackDiagnosticEvent(time, failure.describe(videoUrl, audioUrl))
            }
        } else {
            emptyList()
        }
        val terminalRequest = currentError?.playbackHttpLoadFailure()?.describe(videoUrl, audioUrl)
        val recoverySteps = playbackRecoveryUpdates.value?.takeIf {
            it.bvid == bvid && it.cid == reportCid && it.accountScope == account
        }?.steps.orEmpty()
        val timeline = mergePlaybackRecoveryTimeline(recoverySteps, recentRequests)
        return buildPlaybackNetworkReport(
            bvid = bvid,
            cid = reportCid,
            quality = quality,
            networkType = NetworkUtils.getNetworkTypeLabel(context),
            playerErrorCode = currentError?.errorCodeName,
            refreshError = refreshError,
            requests = listOfNotNull(terminalRequest).filter { request -> timeline.none { it.message == request } },
            timeline = timeline,
            apiTransport = com.android.purebilibili.core.network.PlaybackApiTransportDiagnostics.recent(bvid, reportCid, account),
            transportRecoveries = listOfNotNull(
                videoUrl.takeIf { it.isNotBlank() }?.let {
                    com.android.purebilibili.core.network.PlaybackTransportRecoveryDiagnostics.recent(it, account)
                        ?.let { result -> "视频轨道 ${result.describe()}" }
                },
                audioUrl?.let {
                    com.android.purebilibili.core.network.PlaybackTransportRecoveryDiagnostics.recent(it, account)
                        ?.let { result -> "音频轨道 ${result.describe()}" }
                },
            ),
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _videoSize.value = Pair(videoSize.width, videoSize.height)
                _debugInfo.update { current ->
                    applyPlaybackResolutionDebugInfo(
                        current = current,
                        width = videoSize.width,
                        height = videoSize.height
                    )
                }
                val isVertical = resolveDecodedVideoSizeIsVertical(
                    width = videoSize.width,
                    height = videoSize.height,
                    unappliedRotationDegrees = videoSize.unappliedRotationDegrees,
                )
                recordDecodedOrientation(videoSize)
                _isVerticalVideo.value = isVertical
                _verticalVideoSource.value = VerticalVideoSource.PLAYER
                
                // 🔍 双重验证：检查是否与 API 预判断一致
                val apiSize = _apiDimension.value
                if (apiSize != null) {
                    val apiVertical = apiSize.second > apiSize.first
                    if (apiVertical != isVertical) {
                        com.android.purebilibili.core.util.Logger.w(
                            "VideoPlayerState",
                            "⚠️ 竖屏判断不一致! API: ${apiSize.first}x${apiSize.second}=$apiVertical, 播放器: ${videoSize.width}x${videoSize.height}=$isVertical"
                        )
                    }
                }
                
                com.android.purebilibili.core.util.Logger.d(
                    "VideoPlayerState",
                    "📱 VideoSize(PLAYER): ${videoSize.width}x${videoSize.height}, isVertical=$isVertical"
                )
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                pendingResumeIntentAfterBuffering = false
            }
            val currentPlaybackState = player.playbackState
            val currentPlayWhenReady = player.playWhenReady
            val currentPositionMs = player.currentPosition
            PlaybackUserActionTracker.resolveIfResponded(
                player = player,
                playbackState = currentPlaybackState,
                playWhenReady = currentPlayWhenReady,
                isPlaying = isPlaying,
                currentPositionMs = currentPositionMs
            )
            _debugInfo.update { current ->
                applyPlaybackStateDebugInfo(
                    current = current,
                    playbackState = currentPlaybackState,
                    playWhenReady = currentPlayWhenReady,
                    isPlaying = isPlaying
                )
            }
            appendDiagnosticEvent("isPlaying=$isPlaying")
            Logger.d(
                "VideoPlayerState",
                "USER_DBG onIsPlayingChanged: isPlaying=$isPlaying, " +
                    "state=$currentPlaybackState, playWhenReady=$currentPlayWhenReady, pos=$currentPositionMs"
            )
            // 通知栏的播放/暂停刷新由 MiniPlayerManager 自身的 playerListener 负责；
            // 页面侧元数据收集在息屏/后台时会随生命周期暂停，不能在 onIsPlayingChanged 中
            // 拿可能过期的旧曲目信息覆写 MiniPlayerManager。
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (
                shouldRememberResumeIntentForBuffering(
                    hasPendingResumeIntent = pendingResumeIntentAfterBuffering,
                    isPlaying = player.isPlaying,
                    playWhenReady = player.playWhenReady,
                    playbackState = playbackState
                )
            ) {
                pendingResumeIntentAfterBuffering = true
            }
            if (playbackState == Player.STATE_ENDED) pendingResumeIntentAfterBuffering = false
            val currentPlayWhenReady = player.playWhenReady
            val currentIsPlaying = player.isPlaying
            val currentPositionMs = player.currentPosition
            PlaybackUserActionTracker.resolveIfResponded(
                player = player,
                playbackState = playbackState,
                playWhenReady = currentPlayWhenReady,
                isPlaying = currentIsPlaying,
                currentPositionMs = currentPositionMs
            )
            _debugInfo.update { current ->
                applyPlaybackStateDebugInfo(
                    current = current,
                    playbackState = playbackState,
                    playWhenReady = currentPlayWhenReady,
                    isPlaying = currentIsPlaying
                )
            }
            appendDiagnosticEvent("state=${resolvePlaybackStateDebugLabel(playbackState)}")
            Logger.d(
                "VideoPlayerState",
                "USER_DBG onPlaybackStateChanged: state=$playbackState, " +
                    "isPlaying=$currentIsPlaying, playWhenReady=$currentPlayWhenReady, pos=$currentPositionMs"
            )
        }

        // 同一批次的暂停/焦点回调先撤销旧意图，再处理缓冲结束。
        override fun onEvents(player: Player, events: Player.Events) {
            if (!events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED)) return
            if (
                shouldAutoResumeAfterBufferingRecovery(
                    hasPendingResumeIntent = pendingResumeIntentAfterBuffering,
                    isPlaying = player.isPlaying,
                    playWhenReady = player.playWhenReady,
                    playbackState = player.playbackState,
                    suppressionReason = player.playbackSuppressionReason,
                )
            ) {
                pendingResumeIntentAfterBuffering = false
                appendDiagnosticEvent("bufferingRecovery -> resumePlayback")
                Logger.d(
                    "VideoPlayerState",
                    "USER_DBG buffering recovered with lost play intent, resuming: " +
                        "state=${player.playbackState}, pos=${player.currentPosition}"
                )
                player.play()
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (
                shouldClearResumeIntentForPlayWhenReadyChange(
                    playWhenReady = playWhenReady,
                    reason = reason
                )
            ) {
                pendingResumeIntentAfterBuffering = false
            } else if (
                shouldRememberResumeIntentForBuffering(
                    hasPendingResumeIntent = pendingResumeIntentAfterBuffering,
                    isPlaying = player.isPlaying,
                    playWhenReady = playWhenReady,
                    playbackState = player.playbackState
                )
            ) {
                pendingResumeIntentAfterBuffering = true
            }
            val currentPlaybackState = player.playbackState
            val currentIsPlaying = player.isPlaying
            val currentPositionMs = player.currentPosition
            PlaybackUserActionTracker.resolveIfResponded(
                player = player,
                playbackState = currentPlaybackState,
                playWhenReady = playWhenReady,
                isPlaying = currentIsPlaying,
                currentPositionMs = currentPositionMs
            )
            _debugInfo.update { current ->
                applyPlaybackStateDebugInfo(
                    current = current,
                    playbackState = currentPlaybackState,
                    playWhenReady = playWhenReady,
                    isPlaying = currentIsPlaying
                )
            }
            appendDiagnosticEvent("playWhenReady=$playWhenReady reason=$reason")
            Logger.d(
                "VideoPlayerState",
                "USER_DBG onPlayWhenReadyChanged: playWhenReady=$playWhenReady, reason=$reason, " +
                    "state=$currentPlaybackState, isPlaying=$currentIsPlaying, pos=$currentPositionMs"
            )
        }

        override fun onRenderedFirstFrame() {
            // 相同尺寸切集可能没有新的 onVideoSizeChanged。
            recordDecodedOrientation(player.videoSize)
        }

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            networkFailureMedia?.let { history ->
                val media = PlayerHistorySessions.forPlayer(player).boundMedia()
                if (media == null || history.first != media.first || history.second != media.second) {
                    networkFailureMedia = null
                    networkFailures.clear()
                }
            }
            // 单曲重播也会回调到这里，但它没有换媒体源。若清掉首帧标志，封面状态机
            // 会重新盖住仍在输出的视频画面，而重复播放不一定再次派发首帧事件。
            if (shouldResetFirstFrameForMediaItemTransition(reason)) {
                val next = PlayerHistorySessions.forPlayer(player).boundMedia()
                val previous = _decodedOrientation.value
                if (previous != null && (next == null || next.first != previous.bvid || next.second != previous.cid)) {
                    resetVideoSize()
                }
                // 合集/页内换片：清掉旧 firstFrame，避免封面状态机误以为新片已出画。
                _debugInfo.update { current ->
                    applyMediaTransitionFirstFrameReset(current = current)
                }
            }
            appendDiagnosticEvent("mediaItemTransition reason=$reason")
            Logger.d(
                "VideoPlayerState",
                "USER_DBG onMediaItemTransition: reason=$reason, mediaId=${mediaItem?.mediaId}"
            )
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            terminalFailureAccount = com.android.purebilibili.data.repository.videoPlaybackAccountScope()
            val errorCodeName = error.errorCodeName
            val errorMessage = error.playbackHttpLoadFailure()?.describe()
            _debugInfo.update { current ->
                applyPlaybackLoadErrorDebugInfo(
                    current = current,
                    errorCodeName = errorCodeName,
                    message = errorMessage
                )
            }
            appendDiagnosticEvent("playerError=$errorCodeName")
        }
    }

    private val analyticsListener = object : AnalyticsListener {
        override fun onLoadError(
            eventTime: AnalyticsListener.EventTime,
            loadEventInfo: LoadEventInfo,
            mediaLoadData: MediaLoadData,
            error: java.io.IOException,
            wasCanceled: Boolean,
        ) {
            if (eventTime.timeline != eventTime.currentTimeline ||
                eventTime.windowIndex != eventTime.currentWindowIndex
            ) return
            val media = PlayerHistorySessions.forPlayer(player).boundMedia() ?: return
            val failure = error.playbackHttpLoadFailure(mediaLoadData.trackType, loadEventInfo.uri) ?: return
            val key = Triple(media.first, media.second, com.android.purebilibili.data.repository.videoPlaybackAccountScope())
            if (key != networkFailureMedia) {
                networkFailureMedia = key
                networkFailures.clear()
            }
            if (networkFailures.size == 16) networkFailures.removeFirst()
            networkFailures.addLast(eventTime.realtimeMs to failure)
            appendDiagnosticEvent("mediaLoadError ${failure.describe()}")
        }

        override fun onVideoInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
        ) {
            _videoInputFormat.value = format
            val eventSummary = "video format ${resolvePlaybackCodecLabel(format.sampleMimeType)}"
            _debugInfo.update { current ->
                applyVideoEventDebugInfo(
                    current = applyVideoFormatDebugInfo(
                        current = current,
                        format = format
                    ),
                    eventSummary = eventSummary
                )
            }
        }

        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
        ) {
            val eventSummary = "audio format ${resolvePlaybackCodecLabel(format.sampleMimeType)}"
            _debugInfo.update { current ->
                applyAudioEventDebugInfo(
                    current = applyAudioFormatDebugInfo(
                        current = current,
                        format = format
                    ),
                    eventSummary = eventSummary
                )
            }
        }

        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMsMs: Long
        ) {
            _debugInfo.update { current ->
                applyVideoEventDebugInfo(
                    current = applyVideoFormatDebugInfo(
                        current = current,
                        format = null,
                        decoderName = decoderName
                    ),
                    eventSummary = "video decoder initialized"
                )
            }
            appendDiagnosticEvent("videoDecoder=$decoderName")
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMsMs: Long
        ) {
            _debugInfo.update { current ->
                applyAudioEventDebugInfo(
                    current = applyAudioFormatDebugInfo(
                        current = current,
                        format = null,
                        decoderName = decoderName
                    ),
                    eventSummary = "audio decoder initialized"
                )
            }
            appendDiagnosticEvent("audioDecoder=$decoderName")
        }

        override fun onRenderedFirstFrame(
            eventTime: AnalyticsListener.EventTime,
            output: Any,
            renderTimeMs: Long
        ) {
            _debugInfo.update { current ->
                applyRenderedFirstFrameDebugInfo(current = current)
            }
            appendDiagnosticEvent("firstFrameRendered")
        }

        override fun onDroppedVideoFrames(
            eventTime: AnalyticsListener.EventTime,
            droppedFrames: Int,
            elapsedMs: Long
        ) {
            _debugInfo.update { current ->
                applyDroppedVideoFramesDebugInfo(
                    current = current,
                    droppedFrameCount = droppedFrames
                )
            }
            if (droppedFrames > 0) {
                appendDiagnosticEvent("droppedFrames=$droppedFrames")
            }
        }

        override fun onBandwidthEstimate(
            eventTime: AnalyticsListener.EventTime,
            totalLoadTimeMs: Int,
            totalBytesLoaded: Long,
            bitrateEstimate: Long
        ) {
            _debugInfo.update { current ->
                applyBandwidthEstimateDebugInfo(
                    current = current,
                    bitrateEstimate = bitrateEstimate
                )
            }
        }

        override fun onVideoCodecError(
            eventTime: AnalyticsListener.EventTime,
            videoCodecError: Exception
        ) {
            _debugInfo.update { current ->
                applyVideoEventDebugInfo(
                    current = current,
                    eventSummary = "video codec error"
                )
            }
            appendDiagnosticEvent("videoCodecError=${videoCodecError.javaClass.simpleName}")
            Logger.e("VideoPlayerState", "Video codec error", videoCodecError)
        }

        override fun onAudioCodecError(
            eventTime: AnalyticsListener.EventTime,
            audioCodecError: Exception
        ) {
            _debugInfo.update { current ->
                applyAudioEventDebugInfo(
                    current = current,
                    eventSummary = "audio codec error"
                )
            }
            appendDiagnosticEvent("audioCodecError=${audioCodecError.javaClass.simpleName}")
            Logger.e("VideoPlayerState", "Audio codec error", audioCodecError)
        }

        override fun onAudioSinkError(
            eventTime: AnalyticsListener.EventTime,
            audioSinkError: Exception
        ) {
            _debugInfo.update { current ->
                applyAudioEventDebugInfo(
                    current = current,
                    eventSummary = "audio sink error"
                )
            }
            appendDiagnosticEvent("audioSinkError=${audioSinkError.javaClass.simpleName}")
            Logger.e("VideoPlayerState", "Audio sink error", audioSinkError)
        }
    }
    
    init {
        // 初始检查
        val size = player.videoSize
        if (size.width > 0 && size.height > 0) {
            recordDecodedOrientation(size)
            _videoSize.value = Pair(size.width, size.height)
            _debugInfo.update { current ->
                applyPlaybackResolutionDebugInfo(
                    current = current,
                    width = size.width,
                    height = size.height
                )
            }
            _isVerticalVideo.value = resolveDecodedVideoSizeIsVertical(
                width = size.width,
                height = size.height,
                unappliedRotationDegrees = size.unappliedRotationDegrees,
            )
            _verticalVideoSource.value = VerticalVideoSource.PLAYER
        }
        val initialPlaybackState = player.playbackState
        val initialPlayWhenReady = player.playWhenReady
        val initialIsPlaying = player.isPlaying
        _debugInfo.update { current ->
            applyPlaybackStateDebugInfo(
                current = current,
                playbackState = initialPlaybackState,
                playWhenReady = initialPlayWhenReady,
                isPlaying = initialIsPlaying
            )
        }
    }
    
    /**
     * 📱 从 API dimension 字段设置预判断值
     * 在视频加载完成但播放器还未解析时调用
     */
    fun setApiDimension(width: Int, height: Int, rotate: Int = 0) {
        if (width > 0 && height > 0) {
            val normalizedRotate = ((rotate % 360) + 360) % 360
            val shouldSwap = rotate == 1 || normalizedRotate == 90 || normalizedRotate == 270
            val effectiveWidth = if (shouldSwap) height else width
            val effectiveHeight = if (shouldSwap) width else height
            val apiIsVertical = resolveApiDimensionIsVertical(width = width, height = height, rotate = rotate)
            _apiDimension.value = Pair(effectiveWidth, effectiveHeight)
            // 只有在播放器还没提供精确值时才使用 API 值
            if (_verticalVideoSource.value != VerticalVideoSource.PLAYER) {
                _isVerticalVideo.value = apiIsVertical
                _verticalVideoSource.value = VerticalVideoSource.API
                com.android.purebilibili.core.util.Logger.d(
                    "VideoPlayerState",
                    "📱 VideoSize(API): raw=${width}x${height}, rotate=$rotate, effective=${effectiveWidth}x${effectiveHeight}, isVertical=$apiIsVertical"
                )
            }
        }
    }
    
    /**
     * 📱 进入/退出竖屏全屏模式
     */
    fun setPortraitFullscreen(enabled: Boolean) {
        _isPortraitFullscreen.value = enabled
        com.android.purebilibili.core.util.Logger.d(
            "VideoPlayerState",
            "📱 PortraitFullscreen: $enabled"
        )
    }
    
    /**
     * 🔄 重置视频尺寸状态（切换视频时调用）
     * 注意：不重置 isPortraitFullscreen，允许连续切换视频时保持竖屏全屏模式
     */
    fun resetVideoSize() {
        _decodedOrientation.value = null
        _videoSize.value = Pair(0, 0)
        _videoInputFormat.value = null
        _apiDimension.value = null
        _debugInfo.value = PlaybackDebugInfo()
        _diagnosticEvents.value = emptyList()
        _isVerticalVideo.value = false
        _verticalVideoSource.value = VerticalVideoSource.UNKNOWN
        // 不重置 _isPortraitFullscreen，保持竖屏全屏状态
    }
    
    private var playerListenersAttached = false

    fun attachPlayerListeners() {
        if (playerListenersAttached) return
        player.addListener(playerListener)
        player.addAnalyticsListener(analyticsListener)
        playerListenersAttached = true
    }

    fun release() {
        player.removeListener(playerListener)
        player.removeAnalyticsListener(analyticsListener)
        playerListenersAttached = false
        if (!miniPlayerManager.isPlayerRetainedByPage(player)) {
            PlaybackUserActionTracker.clear(player)
        }
    }

    fun updateMediaMetadata(title: String, artist: String, coverUrl: String) {
        // A covered detail keeps local metadata, but must not rewrite another player's session.
        if (miniPlayerManager.player === player) {
            miniPlayerManager.updateMediaMetadata(title, artist, coverUrl)
        }
    }

    private suspend fun loadBitmap(context: Context, url: String): Bitmap? = null
}

private fun MiniPlayerManager.hasDetailPlayerOwner(player: ExoPlayer): Boolean =
    isPlayerRetainedByPage(player) ||
        (isPlayerManaged(player) &&
            (isActive || com.android.purebilibili.feature.audio.player.AudioNowPlayingSession.active.value))

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun rememberVideoPlayerState(
    context: Context,
    viewModel: VideoPlaybackViewModel,
    bvid: String,
    cid: Long = 0L,
    fallbackResumePositionMs: Long = 0L,
    linkStartPositionMs: Long? = null,
    startPaused: Boolean = false,
    defaultAutoPlay: Boolean? = null,
    forceAutoPlayOnEntry: Boolean = false,
    entryTransitionFinished: Boolean = true,
    relatedPublicationAllowed: Boolean = true,
    playbackSessionActive: Boolean = true,
    takePreparedPlayer: (() -> ExoPlayer?)? = null,
): VideoPlayerState {

    //  尝试复用 MiniPlayerManager 中已加载的 player
    val miniPlayerManager = MiniPlayerManager.getInstance(context)
    val playbackReturnState = viewModel.playbackReturnState
    val returnMediaBvid by rememberUpdatedState(bvid)
    val returnMediaCid by rememberUpdatedState(cid)
    // 仅在页面进入时判断一次，避免 setVideoInfo 更新状态后触发“同页重建 player”
    val reuseFromMiniPlayerAtEntry = remember(bvid, cid) {
        shouldReuseMiniPlayerAtEntry(
            isMiniPlayerActive = miniPlayerManager.isActive,
            miniPlayerBvid = miniPlayerManager.currentBvid,
            miniPlayerCid = miniPlayerManager.currentCid,
            hasMiniPlayerInstance = miniPlayerManager.player != null,
            requestBvid = bvid,
            requestCid = cid
        )
    }
    // Capture before an outgoing/covered detail can mute or pause this same instance.
    // Returning from the playback bar must preserve its play/pause intent rather than
    // reapply the preference for opening a fresh video card.
    val reusedPlaybackIntentAtEntry = remember(bvid, cid) {
        if (reuseFromMiniPlayerAtEntry) miniPlayerManager.player?.let {
            it.playWhenReady || it.isPlaying
        } else null
    }
    LaunchedEffect(bvid, cid, reuseFromMiniPlayerAtEntry) {
        Logger.d(
            "VideoPlayerState",
            "SUB_DBG remember entry: request=$bvid/$cid, miniActive=${miniPlayerManager.isActive}, mini=${miniPlayerManager.currentBvid}/${miniPlayerManager.currentCid}, reuse=$reuseFromMiniPlayerAtEntry"
        )
    }
    
    //  [修复] 添加唯一 key 强制在每次进入时重新创建 player
    // 解决重复打开同一视频时 player 已被释放导致无声音的问题
    val playerCreationKey = remember { System.currentTimeMillis() }
    
    // 只在新建媒体会话时读取一次点击偏好，小窗回接保留当前播放意图。
    val entryPlayIntent = remember(
        context,
        bvid,
        cid,
        playbackSessionActive,
        reusedPlaybackIntentAtEntry,
        defaultAutoPlay,
        forceAutoPlayOnEntry,
    ) {
        when {
            forceAutoPlayOnEntry -> playbackSessionActive
            reusedPlaybackIntentAtEntry != null -> reusedPlaybackIntentAtEntry
            else -> playbackSessionActive && (defaultAutoPlay ?: SettingsManager.getClickToPlaySync(context))
        }
    }
    val player = remember(context, bvid, playerCreationKey) {
        // 如果小窗有这个视频的 player，直接复用
        val reusedPlayer = if (reuseFromMiniPlayerAtEntry) {
            miniPlayerManager.player?.also {
                com.android.purebilibili.core.util.Logger.d("VideoPlayerState", " 复用小窗 player: bvid=$bvid")
            }
        } else {
            null
        }
        val rememberedPlayer = reusedPlayer ?: com.android.purebilibili.core.ui.transition.VideoCardTransitionDiagnostics.measureWork("player_create") {
            // 创建新的 player
            com.android.purebilibili.core.util.Logger.d("VideoPlayerState", " 创建新 player: bvid=$bvid")
            val prepared = takePreparedPlayer?.invoke()
            (prepared ?: createVideoDetailPlayer(context))
                .apply {
                    //  [修复] 确保音量正常，解决第二次播放静音问题
                    //  如果 startPaused 为 true，则静音
                    volume = if (startPaused || !playbackSessionActive) {
                        0f
                    } else {
                        com.android.purebilibili.core.player.PlayerVolumeController
                            .preferredVolumeSync()
                    }
                    //  [重构] 不在此处调用 prepare()，因为还没有媒体源
                    // prepare() 和 playWhenReady 将在 attachPlayer/loadVideo 设置媒体源后调用
                    playWhenReady = !startPaused &&
                        playbackSessionActive &&
                        playbackReturnState.resolveAutoPlay(bvid, cid, entryPlayIntent)
                }
        }
        AbandonableResource(rememberedPlayer) {
            // 复用实例仍由小窗或其他页面持有，只有本次新建的实例需要兜底释放。
            if (reusedPlayer == null) it.release()
        }
    }.value
    val playbackCompletionBehavior by SettingsManager
        .getPlaybackCompletionBehavior(context)
        .collectAsStateWithLifecycle(initialValue = PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC
        )
    val isInAudioMode by viewModel.isInAudioMode.collectAsStateWithLifecycle()
    val sleepAfterCurrent by viewModel.sleepAfterCurrent.collectAsStateWithLifecycle()
    val interactiveChoicePanel by viewModel.interactiveChoicePanel.collectAsStateWithLifecycle()
    val hasPendingInteractiveChoices = interactiveChoicePanel.choices.isNotEmpty()
    LaunchedEffect(player, playbackCompletionBehavior, isInAudioMode, sleepAfterCurrent, hasPendingInteractiveChoices) {
        // 听视频与互动视频分支需由结束事件接管，不能让全局单曲循环提前截获结束事件。
        player.repeatMode = resolvePlaybackCompletionRepeatMode(
            playbackCompletionBehavior,
            isInAudioMode || sleepAfterCurrent || hasPendingInteractiveChoices
        )
    }

    val scope = rememberCoroutineScope()

    val holder = remember(player, viewModel) {
        VideoPlayerState(context, player, scope).apply {
            playbackRecoveryUpdates = viewModel.playbackRecoveryUpdate
        }
    }

    val metadataInfo by remember(viewModel) { viewModel.uiState.playerMetadataUpdates() }
        .collectAsStateWithLifecycle(initialValue = viewModel.uiState.value.playerMetadata())
    // 标签、推荐、画质与在线人数变化不应重发相同的媒体元数据。
    // 保留 holder 与内容身份，换播放器或同标题切集仍会重新绑定。
    LaunchedEffect(holder, metadataInfo) {
        metadataInfo?.let { info ->
            holder.updateMediaMetadata(info.title, info.artist, info.coverUrl)
        }
    }

    val homeFeedScrollInProgress = com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress.current

    DisposableEffect(player, holder) {
        miniPlayerManager.retainPlayerForPage(player)
        holder.attachPlayerListeners()
        onDispose {
            viewModel.flushPlaybackHeartbeatSnapshot(reason = "dispose")
            //  [新增] 保存播放进度到 ViewModel 缓存
            viewModel.saveCurrentPosition()
            
            // Pair retain/release on the same manager, even if its singleton is later replaced.
            miniPlayerManager.releasePlayerFromPage(player)
            holder.release()
            if (miniPlayerManager.hasDetailPlayerOwner(player)) {
                // Another page or the mini/audio session still owns this instance.
                Logger.d("VideoPlayerState", "Keep player retained by another page or playback session")
            } else {
                playbackReturnState.suspend(
                    returnMediaBvid, returnMediaCid, player.playWhenReady || player.isPlaying,
                    PlaybackPauseOwner.NAVIGATION,
                )
                viewModel.cancelPendingVideoLoad()
                // 仅当引用匹配时才清理，避免误清理新页面正在使用的 player
                miniPlayerManager.clearExternalPlayerIfMatches(player)
                
                // 先停止退场实例的播放，再为下一页的绘制留出时间。
                player.pause()
                val appContext = context.applicationContext
                val windowView = context.findActivity()?.window?.decorView
                schedulePlaybackRelease(
                    windowView = windowView,
                    isInteractionBusy = { homeFeedScrollInProgress.value },
                ) {
                    if (miniPlayerManager.hasDetailPlayerOwner(player)) return@schedulePlaybackRelease
                    com.android.purebilibili.core.ui.transition.VideoCardTransitionDiagnostics.measureWork(
                        "player_release",
                    ) { player.release() }
                    val currentPlayer = miniPlayerManager.player
                    if (currentPlayer == null || currentPlayer === player) {
                        val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        notificationManager.cancel(NOTIFICATION_ID)
                    }
                }
            }
            
            // Window attributes must be assigned back after mutation. Merely changing the
            // object returned by Window#getAttributes does not reliably notify WindowManager,
            // which can leave the player brightness override active after navigation.
            (context as? ComponentActivity)?.window?.let { window ->
                val layoutParams = window.attributes
                layoutParams.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = layoutParams
            }
        }
    }

    //  [后台恢复优化] 监听生命周期，保存/恢复播放状态
    var savedPosition by remember { mutableLongStateOf(-1L) }
    var wasPlaying by remember { mutableStateOf(false) }
    //  [修复] 记录是否从后台音频模式恢复（后台音频时不应 seek 回旧位置）
    var wasBackgroundAudio by remember { mutableStateOf(false) }
    var hasTransientResumeIntent by remember(player) { mutableStateOf(false) }
    var timerVersionAtPause by remember(player) { mutableLongStateOf(0L) }
    
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val hostActivity = remember(context) { context.findActivity() }
    val lifecyclePlaybackSessionActive by rememberUpdatedState(playbackSessionActive)
    DisposableEffect(lifecycleOwner, player, hostActivity) {
        val playbackLifecycle = PlaybackWindowLifecycle()
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            val miniPlayerManager = MiniPlayerManager.getInstance(context)
            val playbackEvent = playbackLifecycle.playbackEvent(
                event,
                isInMultiWindow = lifecyclePlaybackSessionActive &&
                    (hostActivity.isInMultiWindowPlaybackMode() ||
                        com.android.purebilibili.feature.web.WebSheetWindows.contains(hostActivity)),
            )
            when (playbackEvent) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
                    viewModel.flushPlaybackHeartbeatSnapshot(reason = "pause")
                    //  [修复] 保存进度到 ViewModel 缓存（用于跨导航恢复）
                    viewModel.saveCurrentPosition()
                    
                    //  保存播放状态（用于本地恢复）
                    savedPosition = player.currentPosition
                    wasPlaying = isPlaybackActiveForLifecycle(
                        isPlaying = player.isPlaying,
                        playWhenReady = player.playWhenReady,
                        playbackState = player.playbackState
                    )
                    val isLeavingByNavigation = miniPlayerManager.isLeavingByNavigation
                    
                    //  [新增] 判断是否应该继续播放
                    // 1. 应用内小窗模式 - 继续播放
                    // 2. 系统 PiP 模式 - 用户按 Home 键返回桌面时继续播放
                    // 3. 后台音频模式 - 继续播放音频
                    val isMiniMode = miniPlayerManager.isMiniMode
                    val isPip = miniPlayerManager.shouldKeepPlaybackForPipTransition()
                    val isBackgroundAudio = miniPlayerManager.shouldContinueBackgroundAudio()
                    val hasRecentUserLeaveHint = miniPlayerManager.hasRecentUserLeaveHint()
                    val pauseDecision = resolvePlaybackPauseDecision(
                        isMiniMode = isMiniMode,
                        isPip = isPip,
                        isInAudioMode = viewModel.isInAudioMode.value,
                        isBackgroundAudio = isBackgroundAudio,
                        wasPlaybackActive = wasPlaying,
                        hasRecentUserLeaveHint = hasRecentUserLeaveHint,
                        isLeavingByNavigation = isLeavingByNavigation
                    )
                    
                    //  [修复] 记录后台音频状态，恢复时不要 seek 回旧位置
                    wasBackgroundAudio = pauseDecision.shouldMarkBackgroundAudioSession
                    hasTransientResumeIntent = pauseDecision.shouldPersistTransientResumeIntent &&
                        player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
                    timerVersionAtPause = PlayerBackgroundPlaybackSessions.timerPauseVersion(player)
                    
                    if (pauseDecision.shouldPausePlayback) {
                        playbackReturnState.suspend(
                            returnMediaBvid, returnMediaCid, player.playWhenReady || player.isPlaying,
                            PlaybackPauseOwner.LIFECYCLE,
                        )
                        // 非小窗/PiP/后台模式下暂停
                        player.pause()
                        holder.recordDiagnosticEvent("lifecyclePause -> pausePlayback")
                        com.android.purebilibili.core.util.Logger.d("VideoPlayerState", " ON_PAUSE: 暂停播放")
                    } else {
                        // 系统自由小窗贴边收起等路径不会触发 onUserLeaveHint()；
                        // 趁仍在 Activity.onPause/onStop 窗口期内及时刷新前台服务绑定。
                        if (pauseDecision.shouldRefreshForegroundBinding) {
                            miniPlayerManager.refreshMediaSessionBinding()
                        }
                        holder.recordDiagnosticEvent(
                            "lifecyclePause -> keepPlayback mini=$isMiniMode pip=$isPip bg=$isBackgroundAudio"
                        )
                        com.android.purebilibili.core.util.Logger.d("VideoPlayerState", "🎵 ON_PAUSE: 保持播放 (miniMode=$isMiniMode, pip=$isPip, bg=$isBackgroundAudio, leaveHint=$hasRecentUserLeaveHint)")
                    }
                    com.android.purebilibili.core.util.Logger.d("VideoPlayerState", " ON_PAUSE: pos=$savedPosition, wasPlaying=$wasPlaying, bgAudio=$wasBackgroundAudio")
                }
                // 🔋 注意: ON_STOP/ON_START 的视频轨道禁用/恢复由 MiniPlayerManager 通过 BackgroundManager 统一处理
                // 避免重复处理导致 savedTrackParams 被覆盖
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    if (!lifecyclePlaybackSessionActive) {
                        holder.recordDiagnosticEvent("lifecycleResume -> skipInactiveSession")
                        return@LifecycleEventObserver
                    }
                    playbackReturnState.resume(PlaybackPauseOwner.LIFECYCLE)
                    if (timerVersionAtPause != PlayerBackgroundPlaybackSessions.timerPauseVersion(player)) {
                        hasTransientResumeIntent = false
                        playbackReturnState.recordPlaybackIntent(returnMediaBvid, returnMediaCid, player.playWhenReady)
                    }
                    val shouldEnsureAudibleOnForeground =
                        !miniPlayerManager.isMiniMode && !miniPlayerManager.isSystemPipActive
                    val isLeavingByNavigation = miniPlayerManager.isLeavingByNavigation
                    val resumeDecision = resolvePlaybackResumeDecision(
                        // Only undo a pause made by this lifecycle, never a later media-control pause.
                        wasPlaybackActive = hasTransientResumeIntent,
                        hasTransientResumeIntent = hasTransientResumeIntent,
                        isPlaying = player.isPlaying,
                        playWhenReady = player.playWhenReady,
                        playbackState = player.playbackState,
                        currentVolume = player.volume,
                        shouldEnsureAudibleOnForeground = shouldEnsureAudibleOnForeground,
                        isLeavingByNavigation = isLeavingByNavigation
                    )

                    if (resumeDecision.shouldRestoreVolume) {
                        com.android.purebilibili.core.player.PlayerVolumeController
                            .applyPreferredVolume(player)
                        holder.recordDiagnosticEvent("lifecycleResume -> restoreVolume")
                        com.android.purebilibili.core.util.Logger.d(
                            "VideoPlayerState",
                            "🔊 ON_RESUME: Restored player volume to avoid silent playback"
                        )
                    }
                    
                    if (resumeDecision.shouldResumePlayback &&
                        player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
                    ) {
                        // 只有当完全暂停时才检查是否需要恢复
                        // 移除 seekTo(savedPosition)，因为 player.currentPosition 才是最新的（即使暂停了也还在该位置）
                        // 且 seekTo 会导致 PiP 返回时回退到进入 PiP 前的旧位置
                        if (shouldEnsureAudibleOnForeground) {
                             if (
                                 player.playbackState == Player.STATE_IDLE &&
                                 player.mediaItemCount > 0
                             ) {
                                 player.prepare()
                             }
                             player.playWhenReady = true
                             player.play()
                             holder.recordDiagnosticEvent("lifecycleResume -> resumePlayback")
                             com.android.purebilibili.core.util.Logger.d("VideoPlayerState", " ON_RESUME: Resuming playback")
                        }
                    } else {
                        holder.recordDiagnosticEvent("lifecycleResume -> skipResume")
                        com.android.purebilibili.core.util.Logger.d("VideoPlayerState", " ON_RESUME: Player already running or was not playing, skipping resume")
                    }
                    
                    // 重置标志
                    wasBackgroundAudio = false
                    hasTransientResumeIntent = false
                    if (isLeavingByNavigation) {
                        miniPlayerManager.resetNavigationFlag()
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }


    // 媒体请求失败由 ViewModel 统一换线和刷新播放地址。
    val retryCountRef = remember(player, viewModel, bvid, cid) { object { var count = 0 } }
    
    val recoverySessionActive by rememberUpdatedState(playbackSessionActive)
    DisposableEffect(player, viewModel, bvid, cid, playbackSessionActive) {
        var recoveryJob: Job? = null
        fun cancelRecovery() {
            recoveryJob?.cancel()
            recoveryJob = null
        }
        fun scheduleRecovery(
            error: androidx.media3.common.PlaybackException,
            delayMs: Long = 0L,
            recover: () -> Unit,
        ) {
            cancelRecovery()
            val ticket = viewModel.playbackRecoveryGeneration
            val mediaItem = player.currentMediaItem
            recoveryJob = scope.launch {
                if (delayMs > 0L) delay(delayMs)
                if (!recoverySessionActive ||
                    ticket != viewModel.playbackRecoveryGeneration ||
                    player.currentMediaItem !== mediaItem ||
                    player.playerError !== error
                ) return@launch
                recover()
            }
        }
        val seedBitrateBps = (player.videoFormat?.bitrate?.takeIf { it > 0 }?.toLong() ?: 0L) +
            (player.audioFormat?.bitrate?.takeIf { it > 0 }?.toLong() ?: 0L)
        com.android.purebilibili.core.player.PlaybackBandwidthLimiter.updateActiveBitrateBps(seedBitrateBps)
        val listener = object : Player.Listener {
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                var totalBitrateBps = 0L
                for (group in tracks.groups) {
                    if (!group.isSelected) continue
                    for (i in 0 until group.length) {
                        if (group.isTrackSelected(i)) {
                            val br = group.getTrackFormat(i).bitrate
                            if (br > 0) totalBitrateBps += br.toLong()
                        }
                    }
                }
                if (totalBitrateBps <= 0L) {
                    val v = player.videoFormat?.bitrate?.takeIf { it > 0 }?.toLong() ?: 0L
                    val a = player.audioFormat?.bitrate?.takeIf { it > 0 }?.toLong() ?: 0L
                    totalBitrateBps = v + a
                }
                if (totalBitrateBps > 0L) {
                    com.android.purebilibili.core.player.PlaybackBandwidthLimiter.updateActiveBitrateBps(totalBitrateBps)
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                cancelRecovery()
                if (!recoverySessionActive) return
                val causeName = error.cause?.javaClass?.name
                val errorCodeName = androidx.media3.common.PlaybackException.getErrorCodeName(error.errorCode)
                com.android.purebilibili.core.util.Logger.e(
                    "VideoPlayerState",
                    "❌ Player error: code=${error.errorCode}($errorCodeName), message=${error.message}, cause=$causeName",
                    error
                )
                holder.recordDiagnosticEvent(
                    "playerError code=$errorCodeName cause=${causeName ?: "unknown"}"
                )

                val currentState = viewModel.uiState.value
                // A new load may still have the old media item's error attached.
                // Network and truncated-cache failures are recovered by the ViewModel; a parallel retry() here would race it.
                if (
                    currentState !is VideoPlaybackUiState.Success ||
                    isNetworkPlaybackError(error.errorCode) ||
                    isTruncatedMediaCacheFailure(error)
                ) return
                val exoPlaybackError = error as? ExoPlaybackException
                val isPremiumAudioFailure =
                    isPremiumAudioPlaybackFailure(
                        errorCode = error.errorCode,
                        selectedAudioQuality = currentState.selectedAudioQuality,
                        rendererName = exoPlaybackError?.rendererName,
                        rendererSampleMimeType = exoPlaybackError
                            ?.rendererFormat
                            ?.sampleMimeType
                    )

                val action = decidePlayerErrorRecovery(
                    errorCode = error.errorCode,
                    hasCdnAlternatives = false,
                    retryCount = retryCountRef.count,
                    maxRetries = 0,
                    cdnSwitchCount = 0,
                    maxCdnSwitches = 0,
                    isDecoderLikeFailure = isDecoderLikeFailure(
                        errorMessage = error.message,
                        causeClassName = causeName,
                        errorCode = error.errorCode,
                    ),
                    isPremiumAudioFailure = isPremiumAudioFailure,
                    isPlayerTimeoutFailure = isPlayerTimeoutFailure(
                        errorMessage = error.message,
                        causeClassName = causeName,
                        causeMessage = error.cause?.message,
                        errorCode = error.errorCode,
                    ),
                )

                when (action) {
                    PlayerErrorRecoveryAction.FALLBACK_PREMIUM_AUDIO -> {
                        viewModel.fallbackFromPremiumAudioPlaybackError()
                    }

                    PlayerErrorRecoveryAction.SWITCH_CDN,
                    PlayerErrorRecoveryAction.RETRY_NETWORK -> Unit

                    PlayerErrorRecoveryAction.RETRY_DECODER_FALLBACK -> {
                        retryCountRef.count++
                        com.android.purebilibili.core.util.Logger.w(
                            "VideoPlayerState",
                            "🛟 Decoder-like error, retrying with safe codec fallback (AVC)"
                        )
                        scheduleRecovery(error) {
                            viewModel.retryWithCodecFallback()
                        }
                    }

                    PlayerErrorRecoveryAction.RETRY_PLAYER_TIMEOUT -> {
                        retryCountRef.count++
                        com.android.purebilibili.core.util.Logger.w(
                            "VideoPlayerState",
                            "🛟 Player timeout error ($errorCodeName), scheduling delayed playback reload"
                        )
                        // ExoPlayer 超时时已将自身停至 IDLE；先留出解码器/Surface 退出窗口，再重载播放，
                        // 避免立即重绑或清空 Surface 触发连续 detachSurfaceTimeoutMs 主线程阻塞。
                        scheduleRecovery(error, delayMs = 350L) {
                            viewModel.retry()
                        }
                    }

                    PlayerErrorRecoveryAction.RETRY_NON_NETWORK -> {
                        retryCountRef.count++
                        com.android.purebilibili.core.util.Logger.d(
                            "VideoPlayerState",
                            " Auto-retrying video load (non-network error)..."
                        )
                        scheduleRecovery(error) {
                            viewModel.retry()
                        }
                    }

                    PlayerErrorRecoveryAction.GIVE_UP -> {
                        com.android.purebilibili.core.util.Logger.w(
                            "VideoPlayerState",
                            "⚠️ Retry budget exhausted, waiting for manual user action"
                        )
                    }
                }
            }
            
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    cancelRecovery()
                    retryCountRef.count = 0
                }
            }
        }
        player.addListener(listener)
        onDispose {
            cancelRecovery()
            player.removeListener(listener)
        }
    }

    // 合集列表 / 详情压详情：本页不再是栈顶可见会话时立刻挂起本地 player。
    // 仅「skip attach/load」不够——上一级 ExoPlayer 会继续出声，新详情像卡封面。
    var suspendedByInactiveSession by remember(player) { mutableStateOf(false) }
    val audioNowPlayingActive by com.android.purebilibili.feature.audio.player.AudioNowPlayingSession
        .active.collectAsStateWithLifecycle()
    val inAppBackgroundAudioAllowed =
        !SettingsManager.getStopPlaybackOnExitSync(context) &&
            !miniPlayerManager.getCurrentMode().supportsInAppMiniPlayer
    val ownedByPlaybackHandoff = shouldTreatPlayerAsOwnedByPlaybackHandoff(
        isMiniPlayerActive = miniPlayerManager.isActive,
        isPlayerManaged = miniPlayerManager.isPlayerManaged(player),
        isMiniMode = miniPlayerManager.isMiniMode,
        isLeavingByNavigation = miniPlayerManager.isLeavingByNavigation,
        isAudioNowPlayingActive = audioNowPlayingActive,
        isInAppBackgroundAudioAllowed = inAppBackgroundAudioAllowed,
    )
    // 听视频接管同一个播放器时，退场详情不能暂停它或清空播放意图。
    val ownedByAudioMode = isInAudioMode && viewModel.currentPlayer === player
    LaunchedEffect(playbackSessionActive, player, ownedByPlaybackHandoff, ownedByAudioMode, entryTransitionFinished) {
        val audioModeOwnsPlayer = viewModel.isInAudioMode.value && viewModel.currentPlayer === player
        val handoffOwnsPlayer = shouldTreatPlayerAsOwnedByPlaybackHandoff(
            isMiniPlayerActive = miniPlayerManager.isActive,
            isPlayerManaged = miniPlayerManager.isPlayerManaged(player),
            isMiniMode = miniPlayerManager.isMiniMode,
            isLeavingByNavigation = miniPlayerManager.isLeavingByNavigation,
            isAudioNowPlayingActive = com.android.purebilibili.feature.audio.player.AudioNowPlayingSession.active.value,
            isInAppBackgroundAudioAllowed = !SettingsManager.getStopPlaybackOnExitSync(context) &&
                !miniPlayerManager.getCurrentMode().supportsInAppMiniPlayer,
        )
        if (
            shouldSuspendLocalPlaybackWhenSessionInactive(
                playbackSessionActive = playbackSessionActive,
                isOwnedByPlaybackHandoff = handoffOwnsPlayer,
                isOwnedByAudioMode = audioModeOwnsPlayer,
            )
        ) {
            val likelyActive = player.isPlaying ||
                player.playWhenReady ||
                player.mediaItemCount > 0
            if (likelyActive) {
                // 重复的非活跃通知不能覆盖第一次挂起时保存的播放意图。
                if (!suspendedByInactiveSession) {
                    playbackReturnState.suspend(
                        bvid, cid, player.playWhenReady || player.isPlaying, PlaybackPauseOwner.NAVIGATION
                    )
                }
                player.volume = 0f
                player.playWhenReady = false
                if (player.isPlaying) {
                    player.pause()
                }
                suspendedByInactiveSession = true
                holder.recordDiagnosticEvent("sessionInactive -> suspendLocalPlayback")
                Logger.d(
                    "VideoPlayerState",
                    "🔇 Session inactive: suspend local playback request=$bvid/$cid"
                )
            }
            return@LaunchedEffect
        }
        if (handoffOwnsPlayer && player.volume <= 0.001f) {
            // A transferred stream stays audible, but retains its current paused/playing state.
            PlayerVolumeController.applyPreferredVolume(player)
            holder.recordDiagnosticEvent("playbackHandoffOwnsSession -> restoreVolume")
        }
        val playbackCanResume = shouldResumeSuspendedLocalPlayback(
            playbackSessionActive = playbackSessionActive,
            entryTransitionFinished = entryTransitionFinished,
            isOwnedByPlaybackHandoff = handoffOwnsPlayer,
            isOwnedByAudioMode = audioModeOwnsPlayer,
        )
        if (playbackCanResume) {
            playbackReturnState.resume(PlaybackPauseOwner.NAVIGATION)
        }
        if (suspendedByInactiveSession && playbackCanResume) {
            com.android.purebilibili.core.player.PlayerVolumeController
                .applyPreferredVolume(player)
            if (playbackReturnState.resolveAutoPlay(bvid, cid, false)) {
                player.playWhenReady = true
                player.play()
                holder.recordDiagnosticEvent("sessionActive -> resumeAfterSuspend")
                Logger.d(
                    "VideoPlayerState",
                    "🔊 Session active again: resume local playback request=$bvid/$cid"
                )
            }
            suspendedByInactiveSession = false
        }
    }

    // 先绑定当前播放器，再让活跃会话暂停准备媒体。
    DisposableEffect(viewModel, player, playbackSessionActive, ownedByAudioMode) {
        if (playbackSessionActive) {
            viewModel.attachPlayer(player)
        }
        viewModel.setPlaybackPreparationAllowed(playbackSessionActive || ownedByAudioMode)
        if (!playbackSessionActive && !ownedByAudioMode && !miniPlayerManager.isPlayerManaged(player)) {
            viewModel.cancelPendingVideoLoad()
        }
        onDispose { }
    }
    SideEffect {
        viewModel.setRelatedPublicationAllowed(relatedPublicationAllowed)
        viewModel.setPlaybackStartAllowed(ownedByAudioMode || (playbackSessionActive && entryTransitionFinished))
    }
    DisposableEffect(viewModel) {
        onDispose { viewModel.setRelatedPublicationAllowed(true) }
    }

    val detailEntryCover = com.android.purebilibili.feature.video.LocalVideoDetailEntryCover.current
    // 入场完成只放行已有的准备任务。切换媒体或重建播放器时才重新校正会话。
    LaunchedEffect(
        viewModel,
        player,
        bvid,
        cid,
        reuseFromMiniPlayerAtEntry,
        fallbackResumePositionMs,
        linkStartPositionMs,
        playbackSessionActive,
    ) {
        if (!playbackSessionActive) {
            Logger.d("VideoPlayerState", "Back preview keeps UI only; skip playback session: request=$bvid/$cid")
            return@LaunchedEffect
        }

        // Wait for the remote audio owner to pause and acknowledge before local playback starts.
        val remoteResume = try {
            miniPlayerManager.reclaimRemoteAudioForVideo()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w("VideoPlayerState", "Remote audio return was not acknowledged", e)
            AppStatusPillBus.showOrToast(context, context.getString(com.android.purebilibili.R.string.w10b_bg_audio_not_handed_back))
            return@LaunchedEffect
        }
        val resumeSameRemoteItem = remoteResume?.current?.let {
            it.bvid == bvid && (cid <= 0L || it.cid == cid)
        } == true
        if (resumeSameRemoteItem && remoteResume != null) player.setPlaybackSpeed(remoteResume.speed)

        // 当前会话可在进场期间绑定和暂停准备；正式播放仍等待入场许可。
        viewModel.attachPlayer(player)
        if (
            com.android.purebilibili.feature.audio.player.shouldRestoreRemoteSleepTimerOnVideoResume(
                timer = remoteResume?.sleepTimer,
                isSameVideo = resumeSameRemoteItem,
                nowElapsedMs = android.os.SystemClock.elapsedRealtime(),
            )
        ) {
            miniPlayerManager.setSleepTimer(player, remoteResume?.sleepTimer)
        }
        Logger.d(
            "VideoPlayerState",
            "SUB_DBG attach player + decide restore/load: request=$bvid/$cid, reuse=$reuseFromMiniPlayerAtEntry"
        )

        // 2️⃣ 尝试从缓存恢复 UI 状态 (仅当复用播放器时)
        // 解决从小窗/后台返回时的网络请求错误问题
        var restored = false
        if (reuseFromMiniPlayerAtEntry) {
            val cachedState = miniPlayerManager.consumeCachedUiState()
            Logger.d(
                "VideoPlayerState",
                "SUB_DBG cached state peek: cached=${cachedState?.info?.bvid}/${cachedState?.info?.cid}"
            )
            if (cachedState != null && shouldRestoreCachedUiState(
                    cachedBvid = cachedState.info.bvid,
                    cachedCid = cachedState.info.cid,
                    requestBvid = bvid,
                    requestCid = cid
                )
            ) {
                com.android.purebilibili.core.util.Logger.d("VideoPlayerState", "♻️ Restoring cached UI state for $bvid")
                viewModel.restoreUiState(cachedState)
                restored = true
            } else if (cachedState != null) {
                Logger.d(
                    "VideoPlayerState",
                    "SUB_DBG skip cached restore by policy: request=$bvid/$cid, cached=${cachedState.info.bvid}/${cachedState.info.cid}"
                )
            }
        }
        
        // 3️⃣ 无论 UI 是否从缓存恢复，都让 ViewModel 校正当前 player 会话。
        // 从视频详情进入 UP 主页后再点同一视频时，复用的 player 可能已被非活跃会话暂停/静音。
        // loadVideo 内部会保留已恢复的 Success UI，只恢复健康 player，失效时才重新 prepare。
        Logger.d(
            "VideoReturnTrace",
            "进入视频页校正播放器：bvid=$bvid, cid=$cid, 已恢复缓存界面=$restored"
        )
        com.android.purebilibili.core.util.Logger.d("VideoPlayerState", "SUB_DBG call loadVideo: request=$bvid/$cid")
        viewModel.loadVideo(
            bvid = bvid,
            cid = cid,
            entryClickNs = detailEntryCover?.takeIf { it.bvid == bvid }?.takeLoadClickNs(),
            fallbackResumePositionMs = if (resumeSameRemoteItem) remoteResume?.positionMs ?: fallbackResumePositionMs else fallbackResumePositionMs,
            linkStartPositionMs = linkStartPositionMs,
            autoPlay = when {
                forceAutoPlayOnEntry -> true
                resumeSameRemoteItem -> remoteResume?.playing
                else -> playbackReturnState.resolveAutoPlay(
                    bvid, cid, entryPlayIntent
                )
            },
        )
    }

    return holder
}
