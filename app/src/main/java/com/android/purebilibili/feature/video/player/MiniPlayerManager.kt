// 文件路径: feature/video/player/MiniPlayerManager.kt
@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.player

import androidx.datastore.preferences.core.edit

import com.android.purebilibili.core.player.withAppVideoDecoderDiagnostics
import com.android.purebilibili.core.player.withAppVideoDecoderPreference
import com.android.purebilibili.core.player.withDynamicScheduling
import com.android.purebilibili.feature.video.state.applyAppPlaybackDefaults

import coil3.request.allowHardware
import coil3.request.transformations

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import com.android.purebilibili.core.util.Logger
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.VideoSize
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.session.MediaSession
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Scale
import coil3.transform.RoundedCornersTransformation
import com.android.purebilibili.MainActivity
import com.android.purebilibili.R
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.player.HiResCompatibleRenderersFactory
import com.android.purebilibili.core.player.PlaybackHttpDataSourceFactory
import com.android.purebilibili.core.player.PlaybackMediaCache
import com.android.purebilibili.core.player.PlaybackProgressManager
import com.android.purebilibili.core.player.PlayerVolumeController
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.AppThemeSettings
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.core.store.normalizeAppIconKey
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.MediaUtils
import com.android.purebilibili.core.util.NetworkUtils
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.repository.resolveVideoPlaybackAuthState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.VideoActivity
import com.android.purebilibili.core.lifecycle.BackgroundManager
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.playback.policy.resolvePlaybackWakeMode
import com.android.purebilibili.feature.video.playback.session.resolveShouldContinuePlaybackDuringPause
import com.android.purebilibili.feature.video.playback.session.PlaybackFirstFrameTracker
import com.android.purebilibili.feature.video.playback.session.PlayerHistorySessions
import com.android.purebilibili.feature.video.state.isPlaybackActiveForLifecycle
import com.android.purebilibili.feature.video.usecase.VideoLoadResult
import com.android.purebilibili.feature.video.usecase.VideoPlaybackUseCase
import com.android.purebilibili.feature.video.usecase.pausePlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.playPlayerFromUserAction
import com.android.purebilibili.feature.audio.player.AudioNowPlayingSession
import com.android.purebilibili.feature.audio.player.PlaybackSleepTimer
import com.android.purebilibili.feature.video.viewmodel.shouldStopAfterCurrentPlayback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction

private const val TAG = "MiniPlayerManager"
private const val NOTIFICATION_ID = 1002
private const val FOREGROUND_START_DEBOUNCE_MS = 1500L
private const val USER_LEAVE_HINT_WINDOW_MS = 1500L
private const val DETACHED_VIDEO_TRACK_DISABLE_DELAY_MS = 20_000L
private const val SESSION_COMMAND_SKIP_TO_PREVIOUS = "SKIP_TO_PREVIOUS"
private const val SESSION_COMMAND_SKIP_TO_NEXT = "SKIP_TO_NEXT"

private class SavedVideoTrackParameters(
    val player: java.lang.ref.WeakReference<ExoPlayer>,
    val videoEnabled: TrackSelectionParameters,
)

internal fun shouldShowInAppMiniPlayerByPolicy(
    mode: SettingsManager.MiniPlayerMode,
    isActive: Boolean,
    isNavigatingToVideo: Boolean,
    stopPlaybackOnExit: Boolean,
    forcedByUser: Boolean = false,
    backgroundPlaybackEnabled: Boolean = true,
): Boolean {
    if (stopPlaybackOnExit && !forcedByUser) return false
    // forcedByUser：用户点了播放器上的小窗按钮。那是显式意图，不该被
    // 「小窗播放模式 = 关闭」或「离开播放页停止」挡住，否则按钮点下去什么都不发生。
    return (mode.supportsInAppMiniPlayer || forcedByUser) && isActive && !isNavigatingToVideo
}

internal fun shouldEnterPipByPolicy(
    mode: SettingsManager.MiniPlayerMode,
    isActive: Boolean,
    stopPlaybackOnExit: Boolean,
    backgroundPlaybackEnabled: Boolean = true,
    sessionOverride: Boolean? = null,
): Boolean {
    if (!(sessionOverride ?: backgroundPlaybackEnabled)) return false
    return mode.supportsSystemPip && isActive
}

internal fun shouldContinueBackgroundAudioByPolicy(
    backgroundPlaybackEnabled: Boolean,
    mode: SettingsManager.MiniPlayerMode,
    isActive: Boolean,
    isLeavingByNavigation: Boolean,
    stopPlaybackOnExit: Boolean,
    shouldKeepPlaybackForPipTransition: Boolean = false,
    keepForAudioNowPlaying: Boolean = false,
    sessionOverride: Boolean? = null,
    isAudioModeHostActive: Boolean = false,
): Boolean {
    if (!isActive) return false
    // 停留在专用「听视频」页面时息屏/切后台（非返回离开且未被本次会话显式禁用），
    // 与 VideoPlayerState.ON_PAUSE 的 isInAudioMode 语义保持一致，避免先放行 1~2 秒后又在后台入口暂停。
    if (isAudioModeHostActive && !isLeavingByNavigation && !shouldKeepPlaybackForPipTransition && sessionOverride != false) {
        return true
    }
    // 场景 A（离开播放页）：返回应用内其他页面若配置了停止播放，不再续播。
    if (isLeavingByNavigation && stopPlaybackOnExit) return false
    // 场景 B（切到后台或锁屏）：由应用后台播放偏好（或本次会话覆写）决定是否续播。
    if (!(sessionOverride ?: backgroundPlaybackEnabled)) return false
    // 已进入或等待进入系统画中画时由画中画接管，不切纯音频后台模式。
    if (shouldKeepPlaybackForPipTransition && mode.supportsSystemPip) return false
    return true
}

internal fun shouldKeepPlaybackForPipTransition(
    isSystemPipActive: Boolean,
    hasPendingPlaybackRoutePip: Boolean
): Boolean {
    return isSystemPipActive || hasPendingPlaybackRoutePip
}

internal fun resolveHandleAudioFocusByPolicy(audioFocusEnabled: Boolean): Boolean {
    return audioFocusEnabled
}

internal fun shouldKeepPlaybackForAudioNowPlayingBar(
    sessionActive: Boolean,
    barEnabled: Boolean = true,
    isAudioModeHostActive: Boolean = false,
): Boolean = isAudioModeHostActive || (sessionActive && barEnabled)

internal fun shouldClearPlaybackNotificationOnNavigationExit(
    mode: SettingsManager.MiniPlayerMode,
    stopPlaybackOnExit: Boolean,
    keepForAudioNowPlaying: Boolean = false,
): Boolean = stopPlaybackOnExit

internal fun shouldHandleNavigationLeaveForBvid(
    expectedBvid: String?,
    currentBvid: String?
): Boolean {
    val expected = expectedBvid?.trim().orEmpty()
    val current = currentBvid?.trim().orEmpty()
    if (expected.isBlank() || current.isBlank()) return true
    return expected == current
}

internal fun shouldResumePlaybackOnMiniPlayerEntry(
    isPlaying: Boolean,
    playWhenReady: Boolean,
    playbackState: Int
): Boolean {
    return isPlaybackActiveForLifecycle(
        isPlaying = isPlaying,
        playWhenReady = playWhenReady,
        playbackState = playbackState
    )
}

internal fun shouldContinuePlaybackDuringPause(
    isMiniMode: Boolean,
    isPip: Boolean,
    isBackgroundAudio: Boolean,
    wasPlaybackActive: Boolean
): Boolean {
    return resolveShouldContinuePlaybackDuringPause(
        isMiniMode = isMiniMode,
        isPip = isPip,
        isBackgroundAudio = isBackgroundAudio,
        wasPlaybackActive = wasPlaybackActive
    )
}

internal const val SHORT_BACKGROUND_LIGHT_MODE_MS = 5_000L
internal const val BACKGROUND_PAUSED_RELEASE_DELAY_MS = 10_000L
internal const val BACKGROUND_LONG_IDLE_TEARDOWN_DELAY_MS = 120_000L

internal fun shouldTeardownLongIdleBackgroundPlayer(
    isInBackground: Boolean,
    didApplyIdleRelease: Boolean,
    ownsBackgroundPlayer: Boolean,
    isPageRetained: Boolean,
    isPipActiveOrPending: Boolean,
    isRemoteAudioActive: Boolean,
    isPlaying: Boolean,
    playWhenReady: Boolean,
): Boolean {
    return isInBackground &&
        didApplyIdleRelease &&
        ownsBackgroundPlayer &&
        !isPageRetained &&
        !isPipActiveOrPending &&
        !isRemoteAudioActive &&
        !isPlaying &&
        !playWhenReady
}

internal fun shouldReleasePausedBackgroundPlayback(
    isInBackground: Boolean,
    ownsBackgroundPlayer: Boolean,
    playWhenReady: Boolean,
    isPlaying: Boolean,
    hasMediaItems: Boolean,
    isPipActiveOrPending: Boolean,
    alreadyReleased: Boolean,
): Boolean = isInBackground && ownsBackgroundPlayer &&
    !playWhenReady && !isPlaying && hasMediaItems &&
    !isPipActiveOrPending && !alreadyReleased

internal fun shouldApplyHeavyBackgroundVideoOptimization(
    backgroundElapsedMs: Long,
    shortBackgroundLightModeMs: Long = SHORT_BACKGROUND_LIGHT_MODE_MS
): Boolean {
    return backgroundElapsedMs >= shortBackgroundLightModeMs
}

internal fun shouldForceHeavyBackgroundVideoOptimizationOnTrimLevel(level: Int): Boolean {
    return level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
        level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
        level == android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
        level == android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE ||
        level == android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE
}

internal fun shouldRunHeavyBackgroundVideoOptimization(
    shouldDisableVideoTrack: Boolean,
    stillInBackground: Boolean,
    backgroundElapsedMs: Long,
    shortBackgroundLightModeMs: Long = SHORT_BACKGROUND_LIGHT_MODE_MS,
    forceDueToMemoryPressure: Boolean = false
): Boolean {
    if (!shouldDisableVideoTrack || !stillInBackground) return false
    if (forceDueToMemoryPressure) return true
    return shouldApplyHeavyBackgroundVideoOptimization(
        backgroundElapsedMs = backgroundElapsedMs,
        shortBackgroundLightModeMs = shortBackgroundLightModeMs
    )
}

internal fun shouldApplyPendingHeavyBackgroundVideoOptimizationOnMemoryPressure(
    isLowMemoryMode: Boolean,
    stillInBackground: Boolean,
    alreadyAppliedHeavyOptimization: Boolean,
    shouldDisableVideoTrack: Boolean,
    forceDueToMemoryPressure: Boolean
): Boolean {
    return isLowMemoryMode &&
        stillInBackground &&
        !alreadyAppliedHeavyOptimization &&
        shouldDisableVideoTrack &&
        forceDueToMemoryPressure
}

internal fun shouldDisableVideoTrackOnEnterBackground(
    shouldPauseBuffering: Boolean,
    shouldContinueBackgroundAudio: Boolean
): Boolean {
    return shouldPauseBuffering || shouldContinueBackgroundAudio
}

internal fun shouldOptimizeDetachedAudioImmediatelyOnBackground(
    isPageRetained: Boolean,
    isAudioNowPlayingActive: Boolean,
    isMiniMode: Boolean,
    isPipActiveOrPending: Boolean,
    isLiveMode: Boolean,
): Boolean = shouldOptimizeDetachedAudioPlayback(
    isPageRetained = isPageRetained,
    isAudioNowPlayingActive = isAudioNowPlayingActive,
    isMiniMode = isMiniMode,
    isPipActiveOrPending = isPipActiveOrPending,
    isLiveMode = isLiveMode,
)

internal fun shouldOptimizeDetachedAudioPlayback(
    isPageRetained: Boolean,
    isAudioNowPlayingActive: Boolean,
    isMiniMode: Boolean,
    isPipActiveOrPending: Boolean,
    isLiveMode: Boolean,
): Boolean = !isPageRetained &&
    isAudioNowPlayingActive &&
    !isMiniMode &&
    !isPipActiveOrPending &&
    !isLiveMode

internal fun shouldRestoreVideoTrackOnEnterForeground(
    isPageRetained: Boolean,
    isAudioNowPlayingActive: Boolean,
    isMiniMode: Boolean,
    isPipActiveOrPending: Boolean,
    isLiveMode: Boolean,
): Boolean = !shouldOptimizeDetachedAudioPlayback(
    isPageRetained = isPageRetained,
    isAudioNowPlayingActive = isAudioNowPlayingActive,
    isMiniMode = isMiniMode,
    isPipActiveOrPending = isPipActiveOrPending,
    isLiveMode = isLiveMode,
)

internal fun shouldRetainBackgroundAudioSession(
    shouldContinueBackgroundAudio: Boolean,
    wasPlaybackActive: Boolean
): Boolean {
    return shouldContinueBackgroundAudio && wasPlaybackActive
}

internal fun shouldClearVideoSurfaceOnEnterBackground(
    shouldDisableVideoTrack: Boolean
): Boolean {
    // 关视频轨后一律清 surface：活跃仅音频与暂停态闲置释放都需要。
    return shouldDisableVideoTrack
}

internal fun shouldStopIdlePlaybackForBackgroundOptimization(
    shouldContinueBackgroundAudio: Boolean,
    wasPlaybackActive: Boolean
): Boolean {
    return !shouldRetainBackgroundAudioSession(
        shouldContinueBackgroundAudio = shouldContinueBackgroundAudio,
        wasPlaybackActive = wasPlaybackActive
    )
}

internal fun shouldUpgradeHeavyBackgroundOptimizationToIdleRelease(
    isLowMemoryMode: Boolean,
    stillInBackground: Boolean,
    alreadyAppliedHeavyOptimization: Boolean,
    alreadyAppliedIdleRelease: Boolean,
    shouldContinueBackgroundAudio: Boolean,
    wasPlaybackActive: Boolean,
    requestIdlePlaybackRelease: Boolean
): Boolean {
    return isLowMemoryMode &&
        stillInBackground &&
        alreadyAppliedHeavyOptimization &&
        !alreadyAppliedIdleRelease &&
        shouldStopIdlePlaybackForBackgroundOptimization(
            shouldContinueBackgroundAudio = shouldContinueBackgroundAudio,
            wasPlaybackActive = wasPlaybackActive
        ) &&
        requestIdlePlaybackRelease
}

internal fun shouldTrimDanmakuCachesOnEnterBackground(
    shouldDisableVideoTrack: Boolean
): Boolean {
    return shouldDisableVideoTrack
}

internal fun shouldRefreshVideoFrameOnEnterForeground(
    hadSavedTrackParams: Boolean,
    hasMediaItems: Boolean,
    playbackState: Int,
    retainedBackgroundAudio: Boolean = false,
): Boolean {
    // 后台音频仍在连续播放时，即使 seek 到 currentPosition，Media3 也可能回退到
    // 前一个音频同步点，造成回前台后重复播放约 2 秒。恢复视频轨和 surface 即可
    // 重新产出画面，不要打断连续音频时间线。
    return !retainedBackgroundAudio &&
        hadSavedTrackParams &&
        hasMediaItems &&
        playbackState != Player.STATE_IDLE && playbackState != Player.STATE_ENDED
}

internal fun shouldKickPlaybackAfterForegroundTrackRestore(
    hadSavedTrackParams: Boolean,
    playWhenReady: Boolean,
    playbackState: Int,
    hasForegroundResumeIntent: Boolean = false,
    isLeavingByNavigation: Boolean = false
): Boolean {
    if (isLeavingByNavigation || playbackState == Player.STATE_ENDED) return false
    return hadSavedTrackParams &&
        (playWhenReady || hasForegroundResumeIntent) &&
        playbackState != Player.STATE_IDLE
}

internal fun shouldPreparePlaybackOnForegroundResume(
    hasForegroundResumeIntent: Boolean,
    hasMediaItems: Boolean,
    playbackState: Int,
    isLeavingByNavigation: Boolean = false
): Boolean {
    if (isLeavingByNavigation) return false
    return hasForegroundResumeIntent && hasMediaItems && playbackState == Player.STATE_IDLE
}

internal fun shouldResumePlaybackOnEnterForeground(
    playWhenReady: Boolean,
    isPlaying: Boolean,
    playbackState: Int
): Boolean {
    return playWhenReady && !isPlaying && playbackState == Player.STATE_READY
}

internal fun resolveTrackSelectionParametersForBackground(
    currentTrackSelectionParameters: androidx.media3.common.TrackSelectionParameters,
    shouldDisableVideoTrack: Boolean,
    enableAudioOffload: Boolean = false,
): androidx.media3.common.TrackSelectionParameters {
    if (!shouldDisableVideoTrack) return currentTrackSelectionParameters
    return resolveTrackSelectionParametersWithoutVideo(
        currentTrackSelectionParameters = currentTrackSelectionParameters,
        enableAudioOffload = enableAudioOffload,
    )
}

internal fun resolveTrackSelectionParametersWithoutVideo(
    currentTrackSelectionParameters: androidx.media3.common.TrackSelectionParameters,
    enableAudioOffload: Boolean = false,
): androidx.media3.common.TrackSelectionParameters {
    val offloadPreferences = TrackSelectionParameters.AudioOffloadPreferences.Builder()
        .setAudioOffloadMode(
            if (enableAudioOffload) {
                TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
            } else {
                TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
            }
        )
        .setIsGaplessSupportRequired(false)
        .setIsSpeedChangeSupportRequired(false)
        .build()
    return currentTrackSelectionParameters
        .buildUpon()
        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
        .setMaxVideoSize(0, 0)
        .setAudioOffloadPreferences(offloadPreferences)
        .build()
}

internal fun shouldDisableAv1VideoImmediatelyOnBackground(
    videoSampleMimeType: String?,
    videoCodecs: String?,
    isMiniMode: Boolean,
    isPipActiveOrPending: Boolean,
): Boolean {
    if (isMiniMode || isPipActiveOrPending) return false
    val isAv1Mime = videoSampleMimeType?.trim().equals("video/av01", ignoreCase = true)
    val isAv1Codec = videoCodecs?.trim()?.startsWith("av01", ignoreCase = true) == true
    return isAv1Mime || isAv1Codec
}

internal fun shouldPauseBackgroundBuffering(
    isPlaying: Boolean,
    playWhenReady: Boolean,
    playbackState: Int
): Boolean {
    return !isPlaybackActiveForLifecycle(
        isPlaying = isPlaying,
        playWhenReady = playWhenReady,
        playbackState = playbackState
    )
}

internal fun shouldPauseBufferingOnEnterBackground(
    shouldPauseBuffering: Boolean,
    shouldContinueBackgroundAudio: Boolean
): Boolean {
    return shouldPauseBuffering && !shouldContinueBackgroundAudio
}

/**
 * 切后台或息屏时，只要当前策略不允许继续后台音频（例如用户选择「停止播放」），
 * 无论此前是在详情页、小窗、音频模式还是直播，都必须在后台入口强制暂停播放。
 */
internal fun shouldPausePlaybackOnEnterBackground(
    shouldPauseBuffering: Boolean,
    shouldContinueBackgroundAudio: Boolean,
    isPlaybackActive: Boolean,
): Boolean {
    if (shouldContinueBackgroundAudio) return false
    return shouldPauseBuffering || isPlaybackActive
}

internal fun resolveNotificationIsPlaying(
    playerIsPlaying: Boolean?,
    cachedIsPlaying: Boolean
): Boolean {
    return playerIsPlaying ?: cachedIsPlaying
}

// Media3 已监听播放状态。后台已有会话时只由它更新播放键，封面、主题仍单独刷新。
internal fun shouldDelegatePlaybackStateNotification(
    inBackground: Boolean,
    serviceRequested: Boolean,
    serviceBound: Boolean,
    hasNotification: Boolean,
): Boolean = inBackground && serviceRequested && serviceBound && hasNotification

internal fun shouldRefreshNotificationOnPlaybackStateChange(
    isActive: Boolean,
    title: String
): Boolean {
    return isActive && title.isNotBlank()
}

/** A buffering player that is about to play still owns the media session; removing its
 * notification makes some system media panels send `stop` and leaves the player idle. */
internal fun shouldKeepPlaybackNotificationVisible(
    isActive: Boolean,
    title: String,
    isPlaying: Boolean,
    appInBackground: Boolean,
    isStartingPlayback: Boolean = false
): Boolean {
    return isActive && title.isNotBlank() && (isPlaying || isStartingPlayback || appInBackground)
}

internal fun isPlayerStartingPlayback(playWhenReady: Boolean, playbackState: Int): Boolean {
    return playWhenReady && playbackState == Player.STATE_BUFFERING
}

internal fun shouldClearStalePlaybackNotificationOnAppResume(
    isActive: Boolean,
    playerIsPlaying: Boolean
): Boolean {
    return !isActive || !playerIsPlaying
}

internal fun resolveEffectiveNotificationCoverUrl(
    incomingCoverUrl: String,
    cachedCoverUrl: String
): String {
    return incomingCoverUrl.takeIf { it.isNotBlank() } ?: cachedCoverUrl
}

internal fun <T> resolveEffectiveNotificationArtwork(
    incomingArtwork: T?,
    cachedArtwork: T?
): T? {
    return incomingArtwork ?: cachedArtwork
}

internal fun resolveNotificationIconRes(iconKey: String): Int =
    resolveNotificationSmallIconRes(iconKey)

internal fun resolveActivePlaybackLaunchIntent(
    context: Context,
    bvid: String?,
): Intent {
    return Intent(context, com.android.purebilibili.MainActivity::class.java).apply {
        bvid?.takeIf { it.isNotBlank() }?.let { activeBvid ->
            if (com.android.purebilibili.core.store.isLocalAudioId(activeBvid)) {
                putExtra(
                    com.android.purebilibili.EXTRA_PENDING_NAVIGATION_ROUTE,
                    com.android.purebilibili.navigation.ScreenRoutes.AudioMode.createRoute(bvid = activeBvid),
                )
            } else {
                action = Intent.ACTION_VIEW
                data = Uri.parse("https://www.bilibili.com/video/$activeBvid")
            }
        }
        putExtra(com.android.purebilibili.EXTRA_OPEN_ACTIVE_PLAYBACK, true)
        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}

internal fun shouldRebindMediaSessionPlayer(
    sessionPlayer: Any?,
    playbackPlayer: Any?
): Boolean {
    val unwrappedSessionPlayer = when (sessionPlayer) {
        is SessionPlayerBindingHandle -> sessionPlayer.boundPlayer
        else -> sessionPlayer
    }
    return playbackPlayer != null && unwrappedSessionPlayer !== playbackPlayer
}

internal fun resolveNotificationSmallIconRes(iconKey: String): Int =
    com.android.purebilibili.core.notification.resolveAppNotificationSmallIconRes(iconKey)

internal enum class MediaControlType {
    PREVIOUS,
    PLAY,
    PAUSE,
    PLAY_PAUSE,
    NEXT
}

internal interface SessionPlayerBindingHandle {
    val boundPlayer: Any?
}

internal enum class PlaylistSkipExecutionMode {
    CALLBACK,
    DIRECT_BACKGROUND,
    NONE
}

internal fun resolveMediaControlType(controlType: Int): MediaControlType? {
    return when (controlType) {
        MiniPlayerManager.ACTION_PREVIOUS -> MediaControlType.PREVIOUS
        MiniPlayerManager.ACTION_PLAY -> MediaControlType.PLAY
        MiniPlayerManager.ACTION_PAUSE -> MediaControlType.PAUSE
        MiniPlayerManager.ACTION_PLAY_PAUSE -> MediaControlType.PLAY_PAUSE
        MiniPlayerManager.ACTION_NEXT -> MediaControlType.NEXT
        else -> null
    }
}

internal fun resolveMediaButtonControlType(keyCode: Int, action: Int): MediaControlType? {
    if (action != KeyEvent.ACTION_UP) return null
    return resolveMediaButtonControlTypeByKeyCode(keyCode)
}

internal fun resolveMediaButtonControlTypeByKeyCode(keyCode: Int): MediaControlType? {
    return when (keyCode) {
        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> MediaControlType.PREVIOUS
        KeyEvent.KEYCODE_MEDIA_NEXT -> MediaControlType.NEXT
        KeyEvent.KEYCODE_MEDIA_PLAY -> MediaControlType.PLAY
        KeyEvent.KEYCODE_MEDIA_PAUSE -> MediaControlType.PAUSE
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        KeyEvent.KEYCODE_HEADSETHOOK -> MediaControlType.PLAY_PAUSE
        // 车机/耳机可能发 MEDIA_STOP；系统会 stop 到 IDLE，这里按暂停处理。
        KeyEvent.KEYCODE_MEDIA_STOP -> MediaControlType.PAUSE
        else -> null
    }
}

internal fun isMediaButtonKeyCode(keyCode: Int): Boolean {
    return resolveMediaButtonControlTypeByKeyCode(keyCode) != null
}

/**
 * Media3 通知栏按钮（PlaybackPendingIntentBuilder）与部分系统媒体卡片仅发送单帧
 * KeyEvent(ACTION_DOWN, keyCode)（downTime/eventTime 均为 0），永远不会补发 ACTION_UP。
 * 这类事件必须在 ACTION_DOWN 立即触发，否则通知栏暂停/切曲会被静默吞掉。
 */
internal fun shouldTriggerImmediateMediaButtonDown(
    action: Int,
    repeatCount: Int,
    isMediaNotificationController: Boolean,
    downTime: Long,
    eventTime: Long,
): Boolean {
    if (action != KeyEvent.ACTION_DOWN || repeatCount != 0) return false
    return isMediaNotificationController || (downTime == 0L && eventTime == 0L)
}

internal fun shouldTriggerMediaButtonControl(
    keyCode: Int,
    action: Int,
    downTime: Long,
    pendingKeyCode: Int?,
    pendingDownTime: Long?
): Boolean {
    return action == KeyEvent.ACTION_UP &&
        pendingKeyCode == keyCode &&
        pendingDownTime == downTime
}

internal fun resolvePipPlaybackControlType(
    isPlaying: Boolean,
    playWhenReady: Boolean,
    playbackState: Int
): Int {
    return if (
        isPlaybackActiveForLifecycle(
            isPlaying = isPlaying,
            playWhenReady = playWhenReady,
            playbackState = playbackState
        )
    ) {
        MiniPlayerManager.ACTION_PAUSE
    } else {
        MiniPlayerManager.ACTION_PLAY
    }
}

internal fun applyPlaybackMediaControlToPlayer(
    player: Player,
    controlType: MediaControlType
): Boolean {
    when (controlType) {
        MediaControlType.PLAY -> playPlayerFromUserAction(player)
        MediaControlType.PAUSE -> pausePlayerFromUserAction(player)
        MediaControlType.PLAY_PAUSE -> togglePlayerPlaybackFromUserAction(player)
        else -> return false
    }
    return true
}

internal fun resolvePlayingStateAfterMediaControl(
    controlType: MediaControlType,
    playerIsPlaying: Boolean
): Boolean {
    return when (controlType) {
        MediaControlType.PLAY -> true
        MediaControlType.PAUSE -> false
        MediaControlType.PLAY_PAUSE -> !playerIsPlaying
        MediaControlType.PREVIOUS,
        MediaControlType.NEXT -> playerIsPlaying
    }
}

@androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
internal fun buildPipPlaybackRemoteActions(
    context: Context,
    player: Player?
): List<RemoteAction> {
    val actionType = resolvePipPlaybackControlType(
        isPlaying = player?.isPlaying == true,
        playWhenReady = player?.playWhenReady == true,
        playbackState = player?.playbackState ?: Player.STATE_IDLE
    )
    val isPauseAction = actionType == MiniPlayerManager.ACTION_PAUSE
    val intent = PendingIntent.getBroadcast(
        context,
        actionType,
        Intent(MiniPlayerManager.ACTION_MEDIA_CONTROL)
            .setPackage(context.packageName)
            .putExtra(MiniPlayerManager.EXTRA_CONTROL_TYPE, actionType),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    return listOf(
        RemoteAction(
            Icon.createWithResource(
                context,
                if (isPauseAction) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            ),
            context.getString(if (isPauseAction) com.android.purebilibili.R.string.w10b_pause else com.android.purebilibili.R.string.w10b_play),
            context.getString(if (isPauseAction) com.android.purebilibili.R.string.w10b_pause_playback else com.android.purebilibili.R.string.w10b_resume_playback),
            intent
        )
    )
}

internal fun resolveExternalTransportActionOrder(): IntArray {
    return intArrayOf(
        MiniPlayerManager.ACTION_NEXT,
        MiniPlayerManager.ACTION_PLAY_PAUSE,
        MiniPlayerManager.ACTION_PREVIOUS
    )
}

internal fun shouldEnableQueueNavigation(playlistSize: Int): Boolean {
    return playlistSize > 1
}

internal fun resolveQueueCurrentIndexForPlaylistRebuild(
    playlist: List<PlaylistItem>,
    currentBvid: String?,
    fallbackIndex: Int,
    currentCid: Long = 0L,
): Int {
    if (playlist.isEmpty()) return -1
    val targetBvid = currentBvid?.trim().orEmpty()
    if (targetBvid.isNotEmpty()) {
        if (currentCid > 0L) {
            val exactIndex = playlist.indexOfFirst { it.bvid == targetBvid && it.cid == currentCid }
            if (exactIndex >= 0) return exactIndex
        }
        val matchedIndex = playlist.indexOfFirst { it.bvid == targetBvid }
        if (matchedIndex >= 0) return matchedIndex
    }
    return fallbackIndex.coerceIn(0, playlist.lastIndex)
}

internal fun resolvePlaylistIndexSyncFromQueue(
    playerCurrentIndex: Int,
    playlistSize: Int,
    currentPlaylistIndex: Int
): Int? {
    if (playerCurrentIndex !in 0 until playlistSize) return null
    if (playerCurrentIndex == currentPlaylistIndex) return null
    return playerCurrentIndex
}

internal fun buildQueueMetadataItems(playlist: List<PlaylistItem>): List<MediaItem> {
    return playlist.map { item ->
        MediaItem.Builder()
            .setMediaId(item.bvid)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(item.title)
                    .setDisplayTitle(item.title)
                    .setArtist(item.owner)
                    .setIsPlayable(true)
                    .build()
            )
            .build()
    }
}

internal data class QueueNavigationAvailability(
    val hasNext: Boolean,
    val hasPrevious: Boolean
) {
    val isEnabled: Boolean
        get() = hasNext || hasPrevious
}

internal fun resolveQueueNavigationCommandIds(
    hasNext: Boolean,
    hasPrevious: Boolean
): Set<Int> {
    val commands = mutableSetOf<Int>()
    if (hasNext) {
        commands.add(Player.COMMAND_SEEK_TO_NEXT)
        commands.add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
    }
    if (hasPrevious) {
        commands.add(Player.COMMAND_SEEK_TO_PREVIOUS)
        commands.add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
    }
    return commands
}

internal fun buildQueueAwarePlayerCommands(
    baseCommands: Player.Commands,
    hasNext: Boolean,
    hasPrevious: Boolean
): Player.Commands {
    val builder = baseCommands.buildUpon()
    // 通知栏仅提供上一首/播放暂停/下一首，滑动移除和任务清理均走独立路径；
    // 移除 COMMAND_STOP 可避免部分系统媒体面板在重连会话后误发 stop() 使播放器停在 STATE_IDLE（playWhenReady 仍为 true）。
    builder.remove(Player.COMMAND_STOP)
    builder.remove(Player.COMMAND_SEEK_TO_NEXT)
    builder.remove(Player.COMMAND_SEEK_TO_PREVIOUS)
    builder.remove(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
    builder.remove(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
    resolveQueueNavigationCommandIds(
        hasNext = hasNext,
        hasPrevious = hasPrevious
    ).forEach { command ->
        builder.add(command)
    }
    return builder.build()
}

internal fun shouldUseStandardQueueNavigation(
    playlist: List<PlaylistItem>,
    isLiveMode: Boolean
): Boolean {
    return !isLiveMode && playlist.isNotEmpty() && playlist.none { it.isBangumi }
}

internal fun shouldExposeVirtualQueueToSession(
    playlistSize: Int,
    timelineWindowCount: Int,
    isLiveMode: Boolean
): Boolean {
    if (isLiveMode || playlistSize <= 0) return false
    return timelineWindowCount == playlistSize
}

internal fun resolvePlaylistSkipExecutionMode(
    item: PlaylistItem?,
    callbackAvailable: Boolean,
    hasDirectPlaybackContext: Boolean
): PlaylistSkipExecutionMode {
    if (item == null) return PlaylistSkipExecutionMode.NONE
    if (item.isBangumi) {
        return if (callbackAvailable) PlaylistSkipExecutionMode.CALLBACK else PlaylistSkipExecutionMode.NONE
    }
    if (callbackAvailable) return PlaylistSkipExecutionMode.CALLBACK
    return if (hasDirectPlaybackContext) {
        PlaylistSkipExecutionMode.DIRECT_BACKGROUND
    } else {
        PlaylistSkipExecutionMode.NONE
    }
}

internal fun dispatchPlaylistNavigation(
    item: PlaylistItem?,
    callback: ((PlaylistItem) -> Unit)?
): Boolean {
    if (item == null || item.isBangumi || callback == null) return false
    callback(item)
    return true
}

internal fun dispatchBangumiNavigation(
    item: PlaylistItem?,
    callback: ((PlaylistItem) -> Unit)?
): Boolean {
    if (item == null || !item.isBangumi || callback == null) return false
    val seasonId = item.seasonId ?: 0L
    val epId = item.epId ?: 0L
    if (seasonId <= 0L || epId <= 0L) return false
    callback(item)
    return true
}

/**
 *  全局小窗管理器
 * 
 * 负责管理跨导航的视频播放状态，支持：
 * 1. 在视频详情页和首页之间保持播放连续性
 * 2. 小窗模式下的播放控制
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class MiniPlayerManager private constructor(private val context: Context) : 
    com.android.purebilibili.core.lifecycle.BackgroundManager.BackgroundStateListener {

    companion object {
        @Volatile
        private var INSTANCE: MiniPlayerManager? = null

        fun getInstance(context: Context): MiniPlayerManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: MiniPlayerManager(context.applicationContext).also { 
                    INSTANCE = it 
                }
            }
        }

        fun getInstanceOrNull(): MiniPlayerManager? = INSTANCE
        
        //  [新增] 媒体控制常量
        const val ACTION_MEDIA_CONTROL = "com.android.purebilibili.MEDIA_CONTROL"
        const val EXTRA_CONTROL_TYPE = "control_type"
        const val ACTION_PREVIOUS = 1
        const val ACTION_PLAY_PAUSE = 2
        const val ACTION_NEXT = 3
        const val ACTION_PLAY = 4
        const val ACTION_PAUSE = 5
    }

    // --- 协程作用域 ---
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    internal data class LocalSleepTimer(val player: ExoPlayer?, val timer: PlaybackSleepTimer) {
        internal fun resolveForPlayer(target: ExoPlayer?): PlaybackSleepTimer? =
            com.android.purebilibili.feature.audio.player.resolveLocalSleepTimerForPlayer(
                activeOwner = player,
                activeTimer = timer,
                queriedOwner = target,
            )
    }

    private val _sleepTimer = MutableStateFlow<LocalSleepTimer?>(null)
    internal val sleepTimer = _sleepTimer.asStateFlow()
    private val _remoteSleepTimer = MutableStateFlow<PlaybackSleepTimer?>(null)
    internal val remoteSleepTimer = _remoteSleepTimer.asStateFlow()
    private val _sleepTimerFinishedEvent = MutableStateFlow<com.android.purebilibili.feature.audio.player.SleepTimerFinishedEvent?>(null)
    val sleepTimerFinishedEvent = _sleepTimerFinishedEvent.asStateFlow()
    private var sleepTimerFinishedSeq = 0L
    private val sleepVolumeFadeController = com.android.purebilibili.feature.audio.player.PlayerVolumeFadeController()
    private var sleepTimerJob: Job? = null
    private var sleepLiveUpdateJob: Job? = null
    private var sleepTimerActivityRef = java.lang.ref.WeakReference<android.app.Activity>(null)
    private var sleepTimerExitAppSynced: Boolean = false
    private var _sleepTimerExitApp: Boolean = false
    internal var sleepTimerExitApp: Boolean
        get() = _sleepTimerExitApp
        set(value) {
            _sleepTimerExitApp = value
            sleepTimerExitAppSynced = true
        }

    private fun syncSleepTimerExitAppPreferenceIfNeeded() {
        if (sleepTimerExitAppSynced) return
        scope.launch {
            val saved = runCatching {
                com.android.purebilibili.core.store.player.PiliPlayerMenuStore.sleepExitApp(context).first()
            }.getOrNull() ?: return@launch
            if (!sleepTimerExitAppSynced) {
                _sleepTimerExitApp = saved
                sleepTimerExitAppSynced = true
            }
        }
    }

    internal fun attachSleepTimerActivity(activity: android.app.Activity?) {
        sleepTimerActivityRef = java.lang.ref.WeakReference(activity)
    }

    internal fun triggerSleepAfterCurrentNow(target: ExoPlayer) {
        setSleepTimer(target, null)
        pauseForSleepTimer(target, wasAfterCurrent = true)
    }

    internal fun sleepTimerFor(target: ExoPlayer): PlaybackSleepTimer? =
        _sleepTimer.value?.resolveForPlayer(target)

    internal fun attachSleepTimerPlayer(incomingPlayer: ExoPlayer) {
        val current = _sleepTimer.value ?: return
        val next = com.android.purebilibili.feature.audio.player.resolveSleepTimerAfterPlayerAttach(
            currentOwner = current.player,
            currentTimer = current.timer,
            incomingOwner = incomingPlayer,
            nowElapsedMs = SystemClock.elapsedRealtime(),
        )
        if (next == null) {
            clearSleepTimerCompletely()
            return
        }
        val nextPlayer = next.first as? ExoPlayer
        val nextTimer = next.second
        val previousPlayer = current.player
        val wasFadingPrevious = previousPlayer != null &&
            previousPlayer !== incomingPlayer &&
            sleepVolumeFadeController.originalVolumeFor(previousPlayer) != null
        val changed = nextPlayer !== previousPlayer || nextTimer != current.timer
        if (previousPlayer != null && previousPlayer !== nextPlayer) {
            sleepVolumeFadeController.cancelAndRestore(previousPlayer)
        }
        if (changed) {
            _sleepTimer.value = LocalSleepTimer(nextPlayer, nextTimer)
        }
        if (
            com.android.purebilibili.feature.audio.player.shouldRearmCountdownSleepTimerJob(
                wasFadingInterrupted = wasFadingPrevious,
                isTimerJobActive = sleepTimerJob?.isActive == true,
                timer = nextTimer,
            )
        ) {
            launchCountdownSleepTimerJobs(nextTimer as PlaybackSleepTimer.Countdown)
        }
    }

    internal fun detachSleepTimerPlayer(target: ExoPlayer) {
        val wasFadingTarget = sleepVolumeFadeController.originalVolumeFor(target) != null
        sleepVolumeFadeController.cancelAndRestore(target)
        val current = _sleepTimer.value ?: return
        val next = com.android.purebilibili.feature.audio.player.resolveSleepTimerAfterPlayerDetach(
            currentOwner = current.player,
            currentTimer = current.timer,
            detachedOwner = target,
            nowElapsedMs = SystemClock.elapsedRealtime(),
        )
        if (next == null) {
            clearSleepTimerCompletely()
            return
        }
        val nextTimer = next.second
        _sleepTimer.value = LocalSleepTimer(next.first as? ExoPlayer, nextTimer)
        if (
            com.android.purebilibili.feature.audio.player.shouldRearmCountdownSleepTimerJob(
                wasFadingInterrupted = wasFadingTarget,
                isTimerJobActive = sleepTimerJob?.isActive == true,
                timer = nextTimer,
            )
        ) {
            launchCountdownSleepTimerJobs(nextTimer as PlaybackSleepTimer.Countdown)
        }
    }

    private fun clearSleepTimerCompletely() {
        val current = _sleepTimer.value
        val hadActiveTimer = current != null || sleepTimerJob != null || sleepLiveUpdateJob != null
        current?.player?.let(sleepVolumeFadeController::cancelAndRestore)
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepLiveUpdateJob?.cancel()
        sleepLiveUpdateJob = null
        _sleepTimer.value = null
        if (hadActiveTimer && !remoteAudio.active) {
            com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
                .cancelSleepTimerNotification(context)
        }
    }

    internal fun setActiveSleepTimer(timer: PlaybackSleepTimer?): Boolean {
        val activePlayer = player
        if (activePlayer != null) {
            setSleepTimer(activePlayer, timer)
            return true
        }
        val controller = remoteAudio.controller?.takeIf { remoteAudio.active }
        if (controller == null) {
            if (timer == null && _sleepTimer.value != null) {
                clearSleepTimerCompletely()
                return true
            }
            return false
        }
        _remoteSleepTimer.value = timer
        val args = android.os.Bundle().apply {
            if (timer != null) {
                putString(
                    "sleep_timer",
                    com.android.purebilibili.feature.audio.player.backgroundAudioJson.encodeToString(
                        PlaybackSleepTimer.serializer(),
                        timer,
                    ),
                )
            }
            putBoolean("fade_enabled", SettingsManager.getSleepTimerFadeOutEnabledSync(context))
            putInt("fade_duration_sec", SettingsManager.getSleepTimerFadeDurationSecSync(context))
        }
        controller.sendCustomCommand(
            androidx.media3.session.SessionCommand(
                com.android.purebilibili.feature.audio.player.AUDIO_SLEEP_TIMER,
                android.os.Bundle.EMPTY,
            ),
            args,
        )
        return true
    }

    fun consumeSleepTimerFinishedEvent(id: Long) {
        _sleepTimerFinishedEvent.update { current -> if (current?.id == id) null else current }
    }

    fun extendAfterSleepTimer(minutes: Int = com.android.purebilibili.feature.audio.player.SLEEP_TIMER_QUICK_EXTEND_MINUTES) {
        val activePlayer = player ?: return
        val safeMinutes = minutes.coerceAtLeast(1)
        _sleepTimerFinishedEvent.value = null
        setSleepTimer(
            activePlayer,
            PlaybackSleepTimer.Countdown(safeMinutes, SystemClock.elapsedRealtime() + safeMinutes * 60_000L),
        )
        if (!activePlayer.isPlaying) {
            if (activePlayer.playbackState == Player.STATE_ENDED) {
                activePlayer.seekTo(0L)
            }
            activePlayer.play()
        }
    }

    fun repeatAfterSleepTimer(event: com.android.purebilibili.feature.audio.player.SleepTimerFinishedEvent) {
        val activePlayer = player ?: return
        _sleepTimerFinishedEvent.value = null
        if (event.wasAfterCurrent) {
            val bvid = currentBvid.orEmpty()
            val cid = currentCid
            if (bvid.isNotBlank()) {
                setSleepTimer(activePlayer, PlaybackSleepTimer.AfterCurrent(bvid, cid))
            }
            if (!activePlayer.isPlaying) {
                if (activePlayer.playbackState == Player.STATE_ENDED) {
                    activePlayer.seekTo(0L)
                }
                activePlayer.play()
            }
        } else {
            extendAfterSleepTimer(
                com.android.purebilibili.feature.audio.player.resolveSleepTimerRepeatMinutes(event)
            )
        }
    }

    internal fun handleLiveUpdateSleepAction(action: String) {
        if (action == com.android.purebilibili.core.notification.liveupdate.LiveUpdateActionReceiver.ACTION_SLEEP_CANCEL &&
            _sleepTimer.value != null && !remoteAudio.active
        ) {
            clearSleepTimerCompletely()
            return
        }
        val activePlayer = player ?: return
        if (sleepTimerFor(activePlayer) == null && remoteAudio.active) return
        when (action) {
            com.android.purebilibili.core.notification.liveupdate.LiveUpdateActionReceiver.ACTION_SLEEP_EXTEND_15M -> {
                val now = SystemClock.elapsedRealtime()
                val existing = sleepTimerFor(activePlayer) as? PlaybackSleepTimer.Countdown
                val baseRemainingMs = existing?.let { (it.deadlineMs - now).coerceAtLeast(0L) } ?: 0L
                val newRemainingMs = baseRemainingMs + 15 * 60_000L
                val totalMinutes = ((newRemainingMs + 59_999L) / 60_000L).toInt().coerceAtLeast(15)
                setSleepTimer(
                    activePlayer,
                    PlaybackSleepTimer.Countdown(minutes = totalMinutes, deadlineMs = now + newRemainingMs),
                )
                if (!activePlayer.isPlaying) {
                    if (activePlayer.playbackState == Player.STATE_ENDED) activePlayer.seekTo(0L)
                    activePlayer.play()
                }
            }
            com.android.purebilibili.core.notification.liveupdate.LiveUpdateActionReceiver.ACTION_SLEEP_TOGGLE_AFTER_CURRENT -> {
                val bvid = currentBvid.orEmpty()
                if (bvid.isNotBlank()) {
                    setSleepTimer(activePlayer, PlaybackSleepTimer.AfterCurrent(bvid, currentCid))
                }
            }
            com.android.purebilibili.core.notification.liveupdate.LiveUpdateActionReceiver.ACTION_SLEEP_CANCEL -> {
                setSleepTimer(activePlayer, null)
            }
        }
    }

    private fun createSleepTimerLaunchIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
            .SLEEP_TIMER_LIVE_UPDATE_NOTIFICATION_ID,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun launchCountdownSleepTimerJobs(timer: PlaybackSleepTimer.Countdown) {
        sleepTimerJob?.cancel()
        sleepLiveUpdateJob?.cancel()
        sleepLiveUpdateJob = null
        val sleepLaunchIntent = createSleepTimerLaunchIntent()
        val initialRemainingMs = (timer.deadlineMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        fun postLocalCountdown(remainingMs: Long, fadingOut: Boolean) {
            val mins = ((remainingMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
            com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
                .postSleepTimerNotification(
                    context = context,
                    state = com.android.purebilibili.core.notification.liveupdate.LiveUpdateSleepTimerState(
                        title = currentTitle,
                        deadlineEpochMs = System.currentTimeMillis() + remainingMs,
                        remainingMinutes = mins,
                        fadingOut = fadingOut,
                        mode = com.android.purebilibili.core.notification.liveupdate.LiveUpdateSleepMode.COUNTDOWN,
                        totalMinutes = timer.minutes.coerceAtLeast(1),
                        remainingMs = remainingMs,
                    ),
                    contentIntent = sleepLaunchIntent,
                    routeToBackgroundService = false,
                )
        }
        postLocalCountdown(initialRemainingMs, fadingOut = false)
        sleepLiveUpdateJob = scope.launch {
            while (coroutineContext[Job]?.isActive == true) {
                val leftMs = (timer.deadlineMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                val nextDelay = com.android.purebilibili.core.notification.liveupdate
                    .resolveSleepTimerNextTickDelayMs(leftMs) ?: break
                delay(nextDelay)
                if (_sleepTimer.value?.timer != timer) break
                val updatedLeft = (timer.deadlineMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                if (updatedLeft <= 0L) break
                postLocalCountdown(updatedLeft, fadingOut = false)
            }
        }
        sleepTimerJob = scope.launch {
            val actualFadeMs = com.android.purebilibili.feature.audio.player.awaitSleepTimerFadeWindowMs(
                deadlineMs = timer.deadlineMs,
                initialConfig = com.android.purebilibili.feature.audio.player.SleepTimerFadeConfig(
                    fadeEnabled = SettingsManager.getSleepTimerFadeOutEnabledSync(context),
                    fadeDurationSec = SettingsManager.getSleepTimerFadeDurationSecSync(context),
                ),
                configChanges = SettingsManager.observeSleepTimerFadeConfig(context),
                nowElapsedMs = SystemClock::elapsedRealtime,
                onEnterFade = { fadeMs ->
                    if (_sleepTimer.value?.timer == timer) {
                        sleepLiveUpdateJob?.cancel()
                        postLocalCountdown(fadeMs, fadingOut = true)
                    }
                },
            )
            if (_sleepTimer.value?.timer != timer) return@launch
            sleepLiveUpdateJob?.cancel()
            cancelSmoothResumeFadeIn()
            val activeTarget = _sleepTimer.value?.takeIf { it.timer == timer }?.player ?: player
            if (activeTarget != null) {
                sleepVolumeFadeController.fadeOutAndFinish(activeTarget, actualFadeMs) {
                    expireSleepCountdown(timer)
                }
            } else {
                if (actualFadeMs > 0L) {
                    delay(actualFadeMs)
                    if (_sleepTimer.value?.timer != timer) return@launch
                }
                expireSleepCountdown(timer)
            }
        }
    }

    internal fun setSleepTimer(target: ExoPlayer, timer: PlaybackSleepTimer?) {
        if (timer != null) {
            _sleepTimerFinishedEvent.value = null
            syncSleepTimerExitAppPreferenceIfNeeded()
        }
        if (timer == null && _sleepTimer.value == null) {
            sleepVolumeFadeController.cancelAndRestore(target)
            sleepLiveUpdateJob?.cancel()
            sleepLiveUpdateJob = null
            if (!remoteAudio.active) {
                com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
                    .cancelSleepTimerNotification(context)
            }
            return
        }
        val previousPlayer = _sleepTimer.value?.player
        if (previousPlayer != null && previousPlayer !== target) {
            sleepVolumeFadeController.cancelAndRestore(previousPlayer)
        }
        sleepTimerJob?.cancel()
        sleepLiveUpdateJob?.cancel()
        sleepLiveUpdateJob = null
        sleepVolumeFadeController.cancelAndRestore(target)
        _sleepTimer.value = timer?.let { LocalSleepTimer(target, it) }
        when (timer) {
            is PlaybackSleepTimer.Countdown -> {
                launchCountdownSleepTimerJobs(timer)
            }
            is PlaybackSleepTimer.AfterCurrent -> {
                val sleepLaunchIntent = createSleepTimerLaunchIntent()
                target.repeatMode = Player.REPEAT_MODE_OFF
                sleepLiveUpdateJob = scope.launch {
                    var lastKey: Pair<String, Int?>? = null
                    while (coroutineContext[Job]?.isActive == true) {
                        if (sleepTimerFor(target) != timer) break
                        val durationMs = target.duration.takeIf { it > 0L } ?: 0L
                        val posMs = target.currentPosition.coerceAtLeast(0L)
                        val progressPct = if (durationMs > 0L) {
                            ((posMs.coerceIn(0L, durationMs) * 100L) / durationMs).toInt().coerceIn(0, 100)
                        } else null
                        val key = currentTitle to progressPct
                        if (key != lastKey) {
                            lastKey = key
                            com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
                                .postSleepTimerNotification(
                                    context = context,
                                    state = com.android.purebilibili.core.notification.liveupdate.LiveUpdateSleepTimerState(
                                        title = currentTitle,
                                        deadlineEpochMs = 0L,
                                        remainingMinutes = 0,
                                        fadingOut = false,
                                        mode = com.android.purebilibili.core.notification.liveupdate.LiveUpdateSleepMode.AFTER_CURRENT,
                                        mediaProgressPercent = progressPct,
                                    ),
                                    contentIntent = sleepLaunchIntent,
                                    routeToBackgroundService = false,
                                )
                        }
                        delay(10_000L)
                    }
                }
                sleepTimerJob = null
            }
            null -> {
                sleepTimerJob = null
                if (!remoteAudio.active) {
                    com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
                        .cancelSleepTimerNotification(context)
                }
            }
        }
    }

    private fun expireSleepCountdownIfDue() {
        val timer = _sleepTimer.value?.timer as? PlaybackSleepTimer.Countdown ?: return
        expireSleepCountdown(timer)
    }

    private fun expireSleepCountdown(expectedTimer: PlaybackSleepTimer.Countdown) {
        val current = _sleepTimer.value ?: return
        val timer = current.timer as? PlaybackSleepTimer.Countdown ?: return
        if (timer != expectedTimer) return
        if (timer.deadlineMs - SystemClock.elapsedRealtime() > 500L) return
        val completedMinutes = timer.minutes
        val activeTarget = current.player ?: player
        clearSleepTimerCompletely()
        pauseForSleepTimer(activeTarget, wasAfterCurrent = false, durationMinutes = completedMinutes)
    }

    private fun pauseForSleepTimer(
        target: ExoPlayer?,
        wasAfterCurrent: Boolean,
        durationMinutes: Int? = null,
    ) {
        if (target != null) {
            if (backgroundOptimizationPlayer === target) foregroundResumeIntent = false
            PlayerBackgroundPlaybackSessions.pauseForSleepTimer(target)
        }
        if (sleepTimerExitApp) {
            sleepTimerActivityRef.get()?.finishAndRemoveTask()
            return
        }
        if (target == null) return
        val isLateNight = com.android.purebilibili.feature.audio.player.isCurrentlyLateNightForSleepSuggestion()
        val message = com.android.purebilibili.feature.audio.player.resolveSleepTimerWindDownMessage(
            wasAfterCurrent = wasAfterCurrent,
            isLateNight = isLateNight,
        )
        val nextId = ++sleepTimerFinishedSeq
        _sleepTimerFinishedEvent.value = com.android.purebilibili.feature.audio.player.SleepTimerFinishedEvent(
            id = nextId,
            message = message,
            wasAfterCurrent = wasAfterCurrent,
            isLateNight = isLateNight,
            durationMinutes = durationMinutes,
        )
    }

    internal fun cancelSleepAfterCurrentForSwitch(target: ExoPlayer, bvid: String, cid: Long) {
        val timer = sleepTimerFor(target) as? PlaybackSleepTimer.AfterCurrent ?: return
        if (timer.bvid != bvid || (cid > 0L && timer.cid != cid)) setSleepTimer(target, null)
    }

    internal fun finishSleepAfterCurrent(target: ExoPlayer, bvid: String?, cid: Long): Boolean {
        val timer = sleepTimerFor(target) as? PlaybackSleepTimer.AfterCurrent ?: return false
        if (bvid == null || !shouldStopAfterCurrentPlayback(timer.bvid to timer.cid, bvid, cid)) return false
        setSleepTimer(target, null)
        pauseForSleepTimer(target, wasAfterCurrent = true)
        return true
    }

    private val remoteAudio = com.android.purebilibili.feature.audio.player.BackgroundAudioConnection(context) { remote ->
        val extras = remote.currentMediaItem?.mediaMetadata?.extras ?: android.os.Bundle.EMPTY
        val bvid = extras.getString("bvid")
        if (!bvid.isNullOrBlank()) {
            val cid = extras.getLong("cid")
            if (currentBvid != bvid || currentCid != cid) {
                cachedUiState = null
                val currentList = PlaylistManager.playlist.value
                val item = currentList.firstOrNull {
                    it.bvid == bvid && cid > 0L && it.cid == cid
                } ?: currentList.firstOrNull {
                    it.bvid == bvid && (it.cid == 0L || cid <= 0L)
                } ?: currentList.firstOrNull { it.bvid == bvid }
                item?.let { PlaylistManager.adoptCurrentPlayback(it.copy(cid = cid)) }
            }
            currentCover = extras.getString("cover").orEmpty().ifBlank { currentCover }
            currentBvid = bvid
            currentCid = cid
            currentTitle = remote.mediaMetadata.title?.toString().orEmpty()
            currentOwner = remote.mediaMetadata.artist?.toString().orEmpty()
        }
        isPlaying = remote.isPlaying
        if (!remote.playWhenReady && _remoteSleepTimer.value != null) {
            val remoteTimer = _remoteSleepTimer.value
            val expired = when (remoteTimer) {
                is PlaybackSleepTimer.Countdown ->
                    remoteTimer.deadlineMs - SystemClock.elapsedRealtime() <= 1_000L
                is PlaybackSleepTimer.AfterCurrent ->
                    remote.playbackState == Player.STATE_ENDED || remote.playbackState == Player.STATE_READY
                null -> false
            }
            if (expired) {
                _remoteSleepTimer.value = null
            }
        }
        currentPosition = remote.currentPosition.coerceAtLeast(0L)
        duration = remote.duration.takeIf { it > 0L } ?: duration
        progress = if (duration > 0L) currentPosition.toFloat() / duration else 0f
    }
    private var remoteTransferJob: Job? = null
    private var playbackStopGeneration = 0L
    private var remotePreferencesJob: Job? = null
    private var remoteBackgroundOverride: Pair<String, Boolean>? = null
    private var pendingBackgroundOverride: Pair<String, Boolean>? = null
    private val remoteReclaimMutex = kotlinx.coroutines.sync.Mutex()

    /** Only detached listen-video sessions enter this path; mounted video/PiP keeps its player. */
    private fun tryTransferDetachedAudio() {
        if (remoteAudio.active || remoteTransferJob?.isActive == true) return
        val local = player ?: return
        val state = cachedUiState ?: return
        if (!local.playWhenReady || local.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE ||
            !shouldContinueBackgroundAudio()
        ) return
        val transferBvid = currentBvid
        val transferCid = currentCid
        val transferItem = local.currentMediaItem ?: return
        val rawQueue = PlaylistManager.playlist.value
        val rawIndex = rawQueue.indexOfFirst {
            it.bvid == currentBvid && currentCid > 0L && it.cid == currentCid
        }.takeIf { it >= 0 }
            ?: rawQueue.indexOfFirst { it.bvid == currentBvid && (it.cid == currentCid || it.cid == 0L) }
        val (expandedQueue, expandedIndex) = com.android.purebilibili.feature.audio.player
            .expandCurrentVideoPagesForBackgroundTransfer(
                queue = rawQueue,
                index = rawIndex,
                info = state.info,
                currentBvid = currentBvid,
                currentCid = currentCid,
            )
        val request = com.android.purebilibili.feature.audio.player.BackgroundAudioSnapshot(
            queue = expandedQueue,
            index = expandedIndex, positionMs = local.currentPosition.coerceAtLeast(0L), playing = true,
            speed = local.playbackParameters.speed, accountMid = TokenManager.midCache,
            playMode = PlaylistManager.playMode.value, shuffle = PlaylistManager.shuffleEnabled.value,
            quality = state.currentQuality, audioQuality = state.selectedAudioQuality,
            preferredAudioQuality = state.preferredAudioQuality ?: state.requestedAudioQuality,
            preparedAudioQualityPreference = state.requestedAudioQuality,
            manualAudioQualityOutputDeviceId = state.manualAudioQualityOutputDeviceId,
            audioUrl = state.audioUrl?.takeIf { it.isNotBlank() }
                ?: state.playUrl.takeIf { com.android.purebilibili.core.store.isLocalAudioId(currentBvid) }.orEmpty(),
            audioLanguage = state.currentAudioLang,
            volume = sleepVolumeFadeController.originalVolumeFor(local)
                ?: resumeVolumeFadeController.originalVolumeFor(local)
                ?: local.volume, handleAudioFocus = SettingsManager.getAudioFocusEnabledSync(context),
            reportHistory = !SettingsManager.isPrivacyModeEnabledSync(context),
            savedPlayMode = PlaylistManager.savedTransport.value.playMode,
            savedShuffle = PlaylistManager.savedTransport.value.shuffleEnabled,
            backgroundPlaybackOverride = PlayerBackgroundPlaybackSessions.selection(local, "video:$currentBvid"),
            backgroundOverrideBvid = currentBvid,
            sleepTimer = sleepTimerFor(local),
            sleepTimerFadeEnabled = SettingsManager.getSleepTimerFadeOutEnabledSync(context),
            sleepTimerFadeDurationSec = SettingsManager.getSleepTimerFadeDurationSecSync(context),
        )
        if (!com.android.purebilibili.feature.audio.player.canTransferBackgroundAudio(
                listening = AudioNowPlayingSession.active.value,
                hasPageOwner = pageOwnership.isRetained(local),
                liveOrPip = isLiveMode || isSystemPipActive || isMiniMode,
                hasSeparatePlaybackAccount = NetworkModule.playbackAccount() != null,
                snapshot = request
            )) return
        val stopGeneration = playbackStopGeneration
        remoteTransferJob = scope.launch {
            var stoppedLocal = false
            var transferred = false
            try {
                transferred = remoteAudio.transfer(request) {
                    if (player !== local || pageOwnership.isRetained(local) || !AudioNowPlayingSession.active.value ||
                        currentBvid != transferBvid || currentCid != transferCid ||
                        local.currentMediaItem != transferItem || local.playbackState == Player.STATE_ENDED ||
                        local.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE ||
                        !local.playWhenReady || !shouldContinueBackgroundAudio() ||
                        sleepTimerFor(local) != request.sleepTimer ||
                        isLiveMode || isSystemPipActive || isMiniMode) null else {
                        val handoffPosition = local.currentPosition.coerceAtLeast(0L)
                        resetBackgroundOptimizationState()
                        stoppedLocal = true
                        local.pause()
                        local.clearVideoSurface()
                        local.stop()
                        releaseMediaSession()
                        handoffPosition
                    }
                }
                if (transferred) {
                    setSleepTimer(local, null)
                    _remoteSleepTimer.value = request.sleepTimer
                    remoteBackgroundOverride = request.backgroundPlaybackOverride?.let { value ->
                        request.backgroundOverrideBvid?.let { it to value }
                    }
                    clearPlaybackNotificationArtifacts(stopServiceDirectly = true)
                    cachedUiState = null
                    if (player === local && !pageOwnership.isRetained(local)) {
                        local.removeListener(playerListener)
                        if (_externalPlayer === local) _externalPlayer = null
                        if (_player === local) _player = null
                        local.release()
                    }
                    observeRemoteAudioPreferences(initialPlaylist = rawQueue)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(TAG, "Remote audio transfer unavailable; retaining local playback", e)
            } finally {
                if (!transferred && stopGeneration == playbackStopGeneration) {
                    remoteAudio.close()
                    if (stoppedLocal && player === local && !pageOwnership.isRetained(local)) {
                        local.prepare()
                        local.playWhenReady = (request.sleepTimer as? PlaybackSleepTimer.Countdown)
                            ?.let { it.deadlineMs > SystemClock.elapsedRealtime() } ?: true
                        updateMediaSession(local)
                    }
                }
            }
        }
    }

    /** Called by the video entry effect before preparing its local player. */
    internal suspend fun reclaimRemoteAudioForVideo(): com.android.purebilibili.feature.audio.player.BackgroundAudioSnapshot? =
        remoteReclaimMutex.withLock {
            val stopGeneration = playbackStopGeneration
            remoteTransferJob?.cancel()
            remoteTransferJob?.join()
            val progressManager: PlaybackProgressManager
            val writeScope: PlaybackProgressManager.WriteScope
            val state = try {
                if (!remoteAudio.active) recoverRemoteAudioIfPresentLocked(failOnError = true)
                if (!remoteAudio.active) return@withLock null
                val session = TokenManager.accountIdentity.value
                progressManager = PlaybackProgressManager.awaitInstance(context)
                if (stopGeneration != playbackStopGeneration) return@withLock null
                writeScope = progressManager.captureWriteScope(session)
                remotePreferencesJob?.cancel()
                remoteAudio.reclaim() ?: return@withLock null
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // An unresponsive audio process must not keep the video page from loading.
                // Stopping the service also stops its playback, so local audio cannot double up.
                Logger.w(TAG, "Background audio did not return; stopping it before video playback", e)
                remotePreferencesJob?.cancel()
                remoteAudio.close()
                return@withLock null
            }
            if (stopGeneration != playbackStopGeneration) return@withLock null
            remoteBackgroundOverride = null
            _remoteSleepTimer.value = null
            cachedUiState = null
            isPlaying = false
            if (state.accountMid != TokenManager.midCache || writeScope.session != TokenManager.accountIdentity.value) {
                pendingBackgroundOverride = null
                return@withLock null
            }
            pendingBackgroundOverride = state.backgroundPlaybackOverride?.let { value ->
                state.backgroundOverrideBvid?.takeIf { it == state.current?.bvid }?.let { it to value }
            }
            state.current?.let { item ->
                progressManager.savePosition(
                    bvid = item.bvid,
                    cid = item.cid,
                    positionMs = state.positionMs,
                    expectedScope = writeScope,
                    clearIfNearStart = true,
                )
                PlaylistManager.adoptCurrentPlayback(item)
            }
            state
        }

    internal suspend fun recoverRemoteAudioIfPresent(failOnError: Boolean = false) =
        remoteReclaimMutex.withLock { recoverRemoteAudioIfPresentLocked(failOnError) }

    private suspend fun recoverRemoteAudioIfPresentLocked(failOnError: Boolean) {
        if (remoteAudio.active) return
        try {
            val hasSaved = kotlinx.coroutines.withContext(Dispatchers.IO) {
                TokenManager.awaitRestore(timeoutMs = 5000L)
                com.android.purebilibili.core.store.MultiProcessPreferences.get(context, "background_audio")
                    .data.first()[androidx.datastore.preferences.core.stringPreferencesKey("snapshot")] != null
            }
            if (!hasSaved) return
            val state = remoteAudio.recover()
            if (state == null || state.accountMid != TokenManager.midCache) {
                remoteAudio.close()
                return
            }
            state.current?.let { item ->
                currentBvid = item.bvid; currentCid = item.cid; currentTitle = item.title
                currentOwner = item.owner; currentCover = item.cover
                PlaylistManager.adoptCurrentPlayback(item)
            }
            isActive = true
            _remoteSleepTimer.value = state.sleepTimer
            AudioNowPlayingSession.markListening()
            observeRemoteAudioPreferences()
        } catch (e: kotlinx.coroutines.CancellationException) {
            // This connection may belong to an already-playing service after main-process death.
            // Canceling the UI's recovery must not stop that independent playback owner.
            remoteAudio.disconnect()
            throw e
        } catch (e: Exception) {
            remoteAudio.disconnect()
            Logger.w(TAG, "Unable to reconnect background audio", e)
            if (failOnError) throw e
        }
    }

    private fun observeRemoteAudioPreferences(initialPlaylist: List<PlaylistItem>? = null) {
        remotePreferencesJob?.cancel()
        var pendingSkippedInitialPlaylist = initialPlaylist
        remotePreferencesJob = scope.launch {
            combine(PlaylistManager.playMode, PlaylistManager.shuffleEnabled,
                SettingsManager.getPrivacyModeEnabled(context), PlaylistManager.playlist,
                PlaylistManager.savedTransport) { mode, shuffle, privacy, queue, saved ->
                (Triple(mode, shuffle, privacy) to queue) to saved
            }.collect { (runtime, saved) ->
                val (preferences, queue) = runtime
                val (mode, shuffle, privacy) = preferences
                if (!remoteAudio.active) return@collect
                val shouldSyncQueue = if (pendingSkippedInitialPlaylist != null && queue == pendingSkippedInitialPlaylist) {
                    false
                } else {
                    pendingSkippedInitialPlaylist = null
                    true
                }
                remoteAudio.controller?.sendCustomCommand(
                    androidx.media3.session.SessionCommand(
                        com.android.purebilibili.feature.audio.player.AUDIO_TRANSPORT, android.os.Bundle.EMPTY
                    ), android.os.Bundle().apply {
                        putString("mode", mode.name); putBoolean("shuffle", shuffle)
                        putString("saved_mode", saved.playMode.name)
                        putBoolean("saved_shuffle", saved.shuffleEnabled)
                        putBoolean("report_history", !privacy)
                        if (shouldSyncQueue && queue.size in 1..128 && queue.none { it.isBangumi }) {
                            val json = com.android.purebilibili.feature.audio.player.backgroundAudioJson.encodeToString(
                                kotlinx.serialization.builtins.ListSerializer(PlaylistItem.serializer()), queue
                            )
                            if (json.toByteArray(Charsets.UTF_8).size <= 256 * 1024) putString("queue", json)
                        }
                    }
                )
            }
        }
    }

    private val backgroundPlaybackUseCase = VideoPlaybackUseCase()
    private var backgroundSkipJob: kotlinx.coroutines.Job? = null
    private var notificationMetadataJob: kotlinx.coroutines.Job? = null
    private var notificationThemeJob: Job? = null
    private var notificationThemeSettings: AppThemeSettings? = null
    private var notificationSuperIslandShareEnabled = false
    private var notificationThemeMetadata: Pair<String, String>? = null
    internal var onNotificationRefreshRequested: (() -> Unit)? = null
    
    // 🔋 [后台优化] 低内存模式状态
    private var isLowMemoryMode = false
    private var backgroundOptimizationPlayer: Player? = null
    private var savedTrackParams: androidx.media3.common.TrackSelectionParameters? = null
    private var backgroundHeavyOptimizationJob: Job? = null
    private var backgroundPausedReleaseJob: Job? = null
    private var backgroundLongIdleTeardownJob: Job? = null
    private var enteredBackgroundAtMs: Long = 0L
    @Volatile
    private var didApplyHeavyBackgroundVideoOptimization = false
    @Volatile
    private var didApplyIdlePlaybackRelease = false
    @Volatile
    private var pendingHeavyBackgroundVideoOptimization = false
    /**
     * 供 UI 在 Activity ON_RESUME 读取。
     * ProcessLifecycle 前台回调早于 Activity resume，因此不能在 onEnterForeground 里立刻清掉。
     */
    @Volatile
    private var pendingForegroundSurfaceRecovery = false

    /**
     * 前台恢复时是否需要强制重绑 surface。
     * 短后台轻量模式未拆视频链路时为 false，避免固定顿一下。
     */
    val needsForegroundSurfaceRecovery: Boolean
        get() = pendingForegroundSurfaceRecovery

    fun consumeForegroundSurfaceRecoveryNeed(): Boolean {
        val need = pendingForegroundSurfaceRecovery
        pendingForegroundSurfaceRecovery = false
        return need
    }
    
    //  [新增] 媒体控制广播接收器
    private val mediaControlReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_MEDIA_CONTROL) {
                val controlType = resolveMediaControlType(intent.getIntExtra(EXTRA_CONTROL_TYPE, 0))
                if (controlType != null) {
                    Logger.d(TAG, "🔔 通知栏控制: $controlType")
                    performMediaControl(controlType)
                }
            }
        }
    }
    private var mediaControlReceiverRegistered = false
    private var backgroundListenerRegistered = false
    @Volatile
    private var defaultAudioEffectPreset = com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.OFF
    private var deviceAudioEffectPresets =
        emptyMap<String, com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset>()
    @Volatile
    private var audioAmplification = 1f
    @Volatile
    private var monoAudioEnabled = false
    @Volatile
    private var bluetoothSafeGainEnabled = true
    private var bluetoothGainPreferencesLoaded = false
    @Volatile
    private var bluetoothDisconnectRewindEnabled = true
    @Volatile
    private var bluetoothMediaButtonBehavior =
        com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.QUEUE_TRACK

    private val resumeVolumeFadeController =
        com.android.purebilibili.feature.audio.player.PlayerVolumeFadeController()
    private var resumeFadeJob: Job? = null
    private val bluetoothDisconnectRewindTracker =
        com.android.purebilibili.core.player.audio.BluetoothDisconnectRewindTracker()
    private var lastAudioOutputDevice =
        com.android.purebilibili.core.player.audio.AudioOutputDeviceInfo.UNKNOWN

    private fun triggerSmoothResumeFadeIn(target: Player) {
        if (sleepVolumeFadeController.originalVolumeFor(target) != null) return
        cancelSmoothResumeFadeIn()
        val targetVolume = target.volume.coerceIn(0f, 1f)
        resumeFadeJob = scope.launch(Dispatchers.Main.immediate) {
            resumeVolumeFadeController.fadeIn(
                player = target,
                targetVolume = targetVolume,
                durationMs = com.android.purebilibili.core.player.audio.BLUETOOTH_RESUME_FADE_IN_MS,
            )
        }
    }

    private fun cancelSmoothResumeFadeIn() {
        resumeFadeJob?.cancel()
        resumeFadeJob = null
        resumeVolumeFadeController.cancelAndRestore()
    }

    private suspend fun resetAmplificationForCurrentOutput() {
        audioAmplification = 1f
        player?.audioSessionId?.let {
            com.android.purebilibili.core.player.audio.PlayerAudioEffectController.resetAmplificationForSession(it)
        }
        com.android.purebilibili.core.store.player.PiliPlayerMenuStore.setAmplification(context, 1f)
    }

    private fun shouldEnableAudioOffloadForPlayer(target: Player): Boolean {
        // 听视频沿用解码输出，切换视频轨和收起听视频页时无需切换到硬件卸载。
        if (audioModeTrackParameters?.player?.get() === target ||
            detachedAudioTrackParameters?.player?.get() === target
        ) return false
        return com.android.purebilibili.core.player.audio.shouldEnableBackgroundAudioOffload(
            speed = target.playbackParameters.speed,
            preset = lastAudioOutputDevice.profileStorageKey()?.let(deviceAudioEffectPresets::get)
                ?: defaultAudioEffectPreset,
            amplification = audioAmplification,
            monoAudioEnabled = monoAudioEnabled,
        )
    }

    private fun syncAudioOffloadForVideoDisabledPlayer(target: Player) {
        if (remoteAudio.active || target !== player) return
        val inAudioOnlyState =
            (savedTrackParams != null && backgroundOptimizationPlayer === target) ||
                audioModeTrackParameters?.player?.get() === target ||
                detachedAudioTrackParameters?.player?.get() === target
        if (!inAudioOnlyState) return
        val current = target.trackSelectionParameters
        if (!current.disabledTrackTypes.contains(C.TRACK_TYPE_VIDEO)) return
        val updated = resolveTrackSelectionParametersWithoutVideo(
            currentTrackSelectionParameters = current,
            enableAudioOffload = shouldEnableAudioOffloadForPlayer(target),
        )
        if (updated != current) {
            target.trackSelectionParameters = updated
        }
    }
    
    init {
        backgroundPlaybackUseCase.initWithContext(context)
        scope.launch {
            combine(
                com.android.purebilibili.core.store.player.PiliPlayerMenuStore.audioEffectPreset(context),
                com.android.purebilibili.core.store.player.PiliPlayerMenuStore.monoAudioEnabled(context),
                ::Pair,
            ).collect { (preset, mono) ->
                defaultAudioEffectPreset = preset
                monoAudioEnabled = mono
                HiResCompatibleRenderersFactory.updateMonoAudioEnabled(mono)
                player?.let(::syncAudioOffloadForVideoDisabledPlayer)
            }
        }
        scope.launch {
            combine(
                com.android.purebilibili.core.store.player.PiliPlayerMenuStore.amplification(context),
                com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothSafeGainEnabled(context),
                ::Pair,
            ).collect { (amplification, safeGain) ->
                val firstLoad = !bluetoothGainPreferencesLoaded
                bluetoothGainPreferencesLoaded = true
                audioAmplification = amplification
                bluetoothSafeGainEnabled = safeGain
                if (firstLoad && safeGain && lastAudioOutputDevice.isHeadphoneLike && amplification > 1.01f) {
                    resetAmplificationForCurrentOutput()
                }
                player?.let(::syncAudioOffloadForVideoDisabledPlayer)
            }
        }
        scope.launch {
            combine(
                com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothDisconnectRewindEnabled(context),
                com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothMediaButtonBehavior(context),
                ::Pair,
            ).collect { (disconnectRewind, mediaButtonBehavior) ->
                bluetoothDisconnectRewindEnabled = disconnectRewind
                if (!disconnectRewind) bluetoothDisconnectRewindTracker.clear()
                bluetoothMediaButtonBehavior = mediaButtonBehavior
            }
        }
        scope.launch {
            com.android.purebilibili.core.store.player.PiliPlayerMenuStore.audioSyncOffsets(context).collect {
                HiResCompatibleRenderersFactory.updateAudioSyncOffsets(it)
            }
        }
        scope.launch {
            com.android.purebilibili.core.store.player.PiliPlayerMenuStore.deviceAudioEffectPresets(context).collect {
                deviceAudioEffectPresets = it
                player?.let(::syncAudioOffloadForVideoDisabledPlayer)
            }
        }
        scope.launch {
            SettingsManager.getAudioFocusEnabled(context).collect { audioFocusEnabled ->
                val activePlayer = player ?: return@collect
                val attrs = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build()
                activePlayer.setAudioAttributes(
                    attrs,
                    resolveHandleAudioFocusByPolicy(audioFocusEnabled = audioFocusEnabled),
                )
            }
        }
        scope.launch {
            com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor.observeActiveRoute().collect { currentDevice ->
                bluetoothDisconnectRewindTracker.onRouteChanged(currentDevice, SystemClock.elapsedRealtime())
                if (currentDevice == com.android.purebilibili.core.player.audio.AudioOutputDeviceInfo.UNKNOWN) return@collect
                val previousDevice = lastAudioOutputDevice
                if (previousDevice == currentDevice) return@collect
                lastAudioOutputDevice = currentDevice
                player?.let(::syncAudioOffloadForVideoDisabledPlayer)

                if (bluetoothGainPreferencesLoaded &&
                    com.android.purebilibili.core.player.audio.shouldResetAmplificationForRouteTransition(
                        previousDevice, currentDevice, audioAmplification, bluetoothSafeGainEnabled,
                    )
                ) {
                    resetAmplificationForCurrentOutput()
                }
                if (com.android.purebilibili.core.player.audio.isScoToMediaRecovery(previousDevice, currentDevice)) {
                    player?.takeIf { it.isPlaying }?.let(::triggerSmoothResumeFadeIn)
                }
            }
        }
        //  注册媒体控制广播接收器
        val filter = android.content.IntentFilter(ACTION_MEDIA_CONTROL)
        androidx.core.content.ContextCompat.registerReceiver(
            context,
            mediaControlReceiver,
            filter,
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
        mediaControlReceiverRegistered = true
        Logger.d(TAG, " 媒体控制广播接收器已注册")
        
        // 🔋 注册后台状态监听
        com.android.purebilibili.core.lifecycle.BackgroundManager.addListener(this)
        backgroundListenerRegistered = true
        Logger.d(TAG, "🔋 后台状态监听器已注册")
    }
    
    // ========== 🔋 后台状态回调 ==========
    
    /** Cancel work and discard resume flags before handing off or closing a player. */
    private fun resetBackgroundOptimizationState() {
        cancelSmoothResumeFadeIn()
        cancelDetachedVideoTrackDisableJob()
        backgroundPausedReleaseJob?.cancel()
        backgroundPausedReleaseJob = null
        backgroundLongIdleTeardownJob?.cancel()
        backgroundLongIdleTeardownJob = null
        backgroundHeavyOptimizationJob?.cancel()
        backgroundHeavyOptimizationJob = null
        val owner = backgroundOptimizationPlayer
        val originalParams = savedTrackParams
        // Restore the departing player's own parameters while it is still managed/alive.
        // Never apply these parameters to the replacement player.
        if (owner != null && owner === player && originalParams != null) {
            runCatching { owner.trackSelectionParameters = originalParams }
                .onFailure { Logger.w(TAG, "Failed to restore departing player's tracks", it) }
        }
        if (didApplyIdlePlaybackRelease && owner === player && owner is ExoPlayer) {
            runCatching {
                owner.setWakeMode(
                    resolvePlaybackWakeMode(
                        miniPlayerMode = SettingsManager.getMiniPlayerModeSync(context),
                        stopPlaybackOnExit = SettingsManager.getStopPlaybackOnExitSync(context),
                        backgroundPlaybackEnabled = SettingsManager.getBackgroundPlaybackEnabledSync(context),
                    )
                )
            }
        }
        backgroundOptimizationPlayer = null
        savedTrackParams = null
        isLowMemoryMode = false
        enteredBackgroundAtMs = 0L
        didApplyHeavyBackgroundVideoOptimization = false
        didApplyIdlePlaybackRelease = false
        pendingHeavyBackgroundVideoOptimization = false
        pendingForegroundSurfaceRecovery = false
        foregroundResumeIntent = false
    }

    private fun optimizeReplacementPlayerIfInBackground() {
        if (BackgroundManager.isInBackground && (!isLowMemoryMode || backgroundOptimizationPlayer !== player)) {
            onEnterBackground()
        }
    }

    override fun onEnterBackground() {
        if (remoteAudio.active) return
        if (com.android.purebilibili.feature.web.WebHostBridgeProvider.hasVisibleWebWindow) return
        if (shouldKeepPlaybackForPipTransition()) return
        tryTransferDetachedAudio()
        if (!isActive) return
        val currentPlayer = player ?: return
        resetBackgroundOptimizationState()
        backgroundOptimizationPlayer = currentPlayer
        isLowMemoryMode = true
        enteredBackgroundAtMs = SystemClock.elapsedRealtime()
        foregroundResumeIntent = isPlaybackActiveForLifecycle(
            isPlaying = currentPlayer.isPlaying,
            playWhenReady = currentPlayer.playWhenReady,
            playbackState = currentPlayer.playbackState
        )
        
        // 🔧 [优化] 如果未在播放，直接暂停/停止缓冲，避免浪费 CDN 请求
        val shouldPauseBuffering = shouldPauseBackgroundBuffering(
            isPlaying = currentPlayer.isPlaying,
            playWhenReady = currentPlayer.playWhenReady,
            playbackState = currentPlayer.playbackState
        )
        val shouldKeepBackgroundAudio = shouldContinueBackgroundAudio()
        // 播放器创建后可能在菜单里开启后台播放，锁屏/小窗收起前同步本次会话的唤醒与前台服务保活策略。
        if (shouldKeepBackgroundAudio) {
            currentPlayer.setWakeMode(
                resolvePlaybackWakeMode(
                    getCurrentMode(),
                    stopPlaybackOnExit = false,
                    forBackgroundAudio = true,
                )
            )
            if (currentPlayer.isPlaying || currentPlayer.playWhenReady) {
                refreshMediaSessionBinding()
            }
        }
        val shouldPauseOnBackground = shouldPausePlaybackOnEnterBackground(
            shouldPauseBuffering = shouldPauseBuffering,
            shouldContinueBackgroundAudio = shouldKeepBackgroundAudio,
            isPlaybackActive = foregroundResumeIntent,
        )
        val shouldDisableVideoTrack = shouldDisableVideoTrackOnEnterBackground(
            shouldPauseBuffering = shouldPauseOnBackground,
            shouldContinueBackgroundAudio = shouldKeepBackgroundAudio
        )
        if (shouldPauseOnBackground) {
            currentPlayer.pause()
            if (!shouldKeepBackgroundAudio && playbackServiceRequested) {
                playbackServiceRequested = false
                clearPlaybackNotificationArtifacts(stopServiceDirectly = false)
            }
            Logger.d(
                TAG,
                if (foregroundResumeIntent) "🔋 后台策略禁止继续播放：切后台/息屏立即暂停"
                else "🔋 后台轻量模式：未播放，先暂停缓冲"
            )
        } else if (shouldKeepBackgroundAudio) {
            Logger.d(TAG, "🔋 后台轻量模式：音频继续，按详情页是否驻留优化视频链路")
        }

        if (!shouldDisableVideoTrack) {
            return
        }

        if (shouldOptimizeDetachedAudioImmediatelyOnBackground(
                isPageRetained = pageOwnership.isRetained(currentPlayer),
                isAudioNowPlayingActive = AudioNowPlayingSession.active.value,
                isMiniMode = isMiniMode,
                isPipActiveOrPending = shouldKeepPlaybackForPipTransition(),
                isLiveMode = isLiveMode,
            )
        ) {
            Logger.d(TAG, "🔋 后台纯音频：立即禁用视频轨并释放详情缓存")
            applyHeavyBackgroundVideoOptimization(
                currentPlayer = currentPlayer,
                shouldKeepBackgroundAudio = shouldKeepBackgroundAudio,
                wasPlaybackActive = foregroundResumeIntent,
                requestIdlePlaybackRelease = true,
            )
            return
        }

        pendingHeavyBackgroundVideoOptimization = true
        // 优化：未处于播放状态且无后台音频意图时，直接拆解视频链路并释放 Surface/解码器，无需等待 15 秒延迟
        if (shouldPauseOnBackground && !shouldKeepBackgroundAudio) {
            Logger.d(TAG, "🔋 后台即时优化：未在播放且无后台音频，立即拆除视频链路与释放闲置资源")
            applyHeavyBackgroundVideoOptimization(
                currentPlayer = currentPlayer,
                shouldKeepBackgroundAudio = false,
                wasPlaybackActive = foregroundResumeIntent,
                requestIdlePlaybackRelease = true
            )
            return
        }

        val activeVideoFormat = (currentPlayer as? ExoPlayer)?.videoFormat
        if (shouldKeepBackgroundAudio &&
            shouldDisableAv1VideoImmediatelyOnBackground(
                videoSampleMimeType = activeVideoFormat?.sampleMimeType,
                videoCodecs = activeVideoFormat?.codecs,
                isMiniMode = isMiniMode,
                isPipActiveOrPending = shouldKeepPlaybackForPipTransition(),
            )
        ) {
            Logger.d(TAG, "🔋 后台 AV1 音频播放：立即禁用视频轨并释放 Surface，避免退后台硬解崩溃")
            applyHeavyBackgroundVideoOptimization(
                currentPlayer = currentPlayer,
                shouldKeepBackgroundAudio = true,
                wasPlaybackActive = foregroundResumeIntent,
                requestIdlePlaybackRelease = false,
            )
            return
        }

        // 短后台不立刻关视频轨/清 surface/清弹幕，降低回前台固定顿一下的概率（仅针对活跃后台音频）。
        scheduleBackgroundVideoOptimization(currentPlayer)
    }

    private fun scheduleBackgroundVideoOptimization(currentPlayer: Player) {
        backgroundHeavyOptimizationJob?.cancel()
        backgroundHeavyOptimizationJob = scope.launch {
            delay(SHORT_BACKGROUND_LIGHT_MODE_MS)
            val elapsedMs = (SystemClock.elapsedRealtime() - enteredBackgroundAtMs).coerceAtLeast(0L)
            // The timeout belongs to the player that entered background, not whichever
            // player happens to be current when the coroutine wakes up.
            if (player !== currentPlayer || backgroundOptimizationPlayer !== currentPlayer) return@launch
            val activePlayer = currentPlayer
            if (
                !shouldRunHeavyBackgroundVideoOptimization(
                    shouldDisableVideoTrack = pendingHeavyBackgroundVideoOptimization,
                    stillInBackground = isLowMemoryMode && BackgroundManager.isInBackground,
                    backgroundElapsedMs = elapsedMs
                )
            ) {
                return@launch
            }
            applyHeavyBackgroundVideoOptimization(
                currentPlayer = activePlayer,
                shouldKeepBackgroundAudio = shouldContinueBackgroundAudio(),
                wasPlaybackActive = foregroundResumeIntent,
                // 超时后的无后台音频会话直接 stop，丢掉解码器侧缓冲。
                requestIdlePlaybackRelease = true
            )
        }
    }

    /**
     * 系统内存压力回调：短后台轻量窗口内提前拆视频链路；
     * 更高压力时可对无后台音频意图的会话执行闲置 stop 释放。
     * 由 Application.onTrimMemory 转发。
     */
    fun onMemoryPressureTrim(
        level: Int,
        requestIdlePlaybackRelease: Boolean =
            com.android.purebilibili.app.PureApplicationRuntimeConfig
                .shouldRequestIdlePlaybackReleaseOnTrimLevel(level)
    ) {
        if (shouldKeepPlaybackForPipTransition() || remoteAudio.active) return
        val forceDueToMemoryPressure = shouldForceHeavyBackgroundVideoOptimizationOnTrimLevel(level)
        val shouldKeepBackgroundAudio = shouldContinueBackgroundAudio()
        val activePlayer = player
        if (activePlayer == null || backgroundOptimizationPlayer !== activePlayer) return

        if (
            shouldApplyPendingHeavyBackgroundVideoOptimizationOnMemoryPressure(
                isLowMemoryMode = isLowMemoryMode,
                stillInBackground = BackgroundManager.isInBackground,
                alreadyAppliedHeavyOptimization = didApplyHeavyBackgroundVideoOptimization,
                shouldDisableVideoTrack = pendingHeavyBackgroundVideoOptimization,
                forceDueToMemoryPressure = forceDueToMemoryPressure
            )
        ) {
            if (activePlayer != null) {
                backgroundHeavyOptimizationJob?.cancel()
                backgroundHeavyOptimizationJob = null
                Logger.d(TAG, "🔋 内存压力(level=$level)：提前进入后台重度模式")
                applyHeavyBackgroundVideoOptimization(
                    currentPlayer = activePlayer,
                    shouldKeepBackgroundAudio = shouldKeepBackgroundAudio,
                    wasPlaybackActive = foregroundResumeIntent,
                    requestIdlePlaybackRelease = requestIdlePlaybackRelease
                )
            }
            return
        }

        if (
            activePlayer != null &&
            shouldUpgradeHeavyBackgroundOptimizationToIdleRelease(
                isLowMemoryMode = isLowMemoryMode,
                stillInBackground = BackgroundManager.isInBackground,
                alreadyAppliedHeavyOptimization = didApplyHeavyBackgroundVideoOptimization,
                alreadyAppliedIdleRelease = didApplyIdlePlaybackRelease,
                shouldContinueBackgroundAudio = shouldKeepBackgroundAudio,
                wasPlaybackActive = foregroundResumeIntent,
                requestIdlePlaybackRelease = requestIdlePlaybackRelease
            )
        ) {
            Logger.d(TAG, "🔋 内存压力(level=$level)：升级为闲置 stop 释放")
            applyIdlePlaybackRelease(activePlayer)
        }
    }
    
    override fun onEnterForeground() {
        if (remoteAudio.active) return
        expireSleepCountdownIfDue()
        backgroundPausedReleaseJob?.cancel()
        backgroundPausedReleaseJob = null
        backgroundLongIdleTeardownJob?.cancel()
        backgroundLongIdleTeardownJob = null
        if (!isLowMemoryMode) return
        if (player == null || backgroundOptimizationPlayer !== player) {
            resetBackgroundOptimizationState()
            return
        }
        isLowMemoryMode = false
        pendingHeavyBackgroundVideoOptimization = false
        backgroundHeavyOptimizationJob?.cancel()
        backgroundHeavyOptimizationJob = null
        val currentPlayer = player ?: return
        val hadSavedTrackParams = savedTrackParams != null
        val appliedHeavyOptimization = didApplyHeavyBackgroundVideoOptimization
        val appliedIdleRelease = didApplyIdlePlaybackRelease
        val retainedBackgroundAudio = shouldRetainBackgroundAudioSession(
            shouldContinueBackgroundAudio = shouldContinueBackgroundAudio(),
            wasPlaybackActive = isPlaybackActiveForLifecycle(
                isPlaying = currentPlayer.isPlaying,
                playWhenReady = currentPlayer.playWhenReady,
                playbackState = currentPlayer.playbackState,
            ),
        )
        
        // 恢复视频轨道（仅当前页面确实需要视频画面时才立刻恢复，避免只停留在底部播放条时触发无谓的轨道重建）
        val needsVideoSurfaceNow = shouldRestoreVideoTrackOnEnterForeground(
            isPageRetained = pageOwnership.isRetained(currentPlayer),
            isAudioNowPlayingActive = AudioNowPlayingSession.active.value,
            isMiniMode = isMiniMode,
            isPipActiveOrPending = shouldKeepPlaybackForPipTransition(),
            isLiveMode = isLiveMode,
        )
        var restoredVideoTrackNow = false
        savedTrackParams?.let { originalParams ->
            savedTrackParams = null
            if (needsVideoSurfaceNow) {
                currentPlayer.trackSelectionParameters = originalParams
                restoredVideoTrackNow = true
                Logger.d(TAG, "🌅 前台模式：恢复视频轨道")
            } else {
                cancelDetachedVideoTrackDisableJob()
                detachedAudioTrackParameters = SavedVideoTrackParameters(
                    player = java.lang.ref.WeakReference(currentPlayer),
                    videoEnabled = originalParams,
                )
                Logger.d(TAG, "🎵 前台模式：仅底部播放条可见，延后至返回详情页再恢复视频轨道")
            }
        }
        if (appliedIdleRelease && currentPlayer is ExoPlayer) {
            currentPlayer.setWakeMode(
                resolvePlaybackWakeMode(
                    miniPlayerMode = SettingsManager.getMiniPlayerModeSync(context),
                    stopPlaybackOnExit = SettingsManager.getStopPlaybackOnExitSync(context),
                    backgroundPlaybackEnabled = SettingsManager.getBackgroundPlaybackEnabledSync(context),
                )
            )
        }
        didApplyHeavyBackgroundVideoOptimization = false
        didApplyIdlePlaybackRelease = false

        if (shouldRefreshVideoFrameOnEnterForeground(
                hadSavedTrackParams = restoredVideoTrackNow,
                hasMediaItems = currentPlayer.mediaItemCount > 0,
                playbackState = currentPlayer.playbackState,
                retainedBackgroundAudio = retainedBackgroundAudio,
            )
        ) {
            val restorePositionMs = currentPlayer.currentPosition.coerceAtLeast(0L)
            currentPlayer.seekTo(restorePositionMs)
            Logger.d(TAG, "🎬 前台模式：请求重新渲染当前帧，避免返回视频页黑屏")
        } else if (restoredVideoTrackNow && retainedBackgroundAudio) {
            Logger.d(TAG, "🎵 前台模式：保留连续音频时间线，恢复视频轨时跳过 seek")
        }

        val shouldPrepareForegroundPlayback = shouldPreparePlaybackOnForegroundResume(
            hasForegroundResumeIntent = foregroundResumeIntent,
            hasMediaItems = currentPlayer.mediaItemCount > 0,
            playbackState = currentPlayer.playbackState,
            isLeavingByNavigation = isLeavingByNavigation
        )
        val shouldPrepareAfterIdleRelease = appliedIdleRelease &&
            !isLeavingByNavigation &&
            currentPlayer.mediaItemCount > 0 &&
            currentPlayer.playbackState == Player.STATE_IDLE
        if (shouldPrepareForegroundPlayback || shouldPrepareAfterIdleRelease) {
            currentPlayer.prepare()
        }
        if (currentPlayer.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
            (shouldKickPlaybackAfterForegroundTrackRestore(
                hadSavedTrackParams = restoredVideoTrackNow,
                playWhenReady = currentPlayer.playWhenReady,
                playbackState = currentPlayer.playbackState,
                hasForegroundResumeIntent = foregroundResumeIntent,
                isLeavingByNavigation = isLeavingByNavigation
            )
            || shouldPrepareForegroundPlayback)
        ) {
            currentPlayer.playWhenReady = true
            currentPlayer.play()
            foregroundResumeIntent = false
            Logger.d(TAG, "▶️ 前台模式：恢复视频轨道后主动唤醒渲染链路")
        } else if (currentPlayer.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
            shouldResumePlaybackOnEnterForeground(
                playWhenReady = currentPlayer.playWhenReady,
                isPlaying = currentPlayer.isPlaying,
                playbackState = currentPlayer.playbackState
            )
        ) {
            currentPlayer.playWhenReady = true
            currentPlayer.play()
            foregroundResumeIntent = false
            Logger.d(TAG, "▶️ 前台模式：恢复卡在 READY 的播放会话")
        }
        if (isLeavingByNavigation) {
            foregroundResumeIntent = false
        }
        if (!appliedHeavyOptimization && !hadSavedTrackParams) {
            Logger.d(TAG, "🌅 前台模式：短后台轻量恢复，跳过视频轨重建")
        }
    }

    private fun applyHeavyBackgroundVideoOptimization(
        currentPlayer: Player,
        shouldKeepBackgroundAudio: Boolean,
        wasPlaybackActive: Boolean,
        requestIdlePlaybackRelease: Boolean = false
    ) {
        if (player !== currentPlayer || backgroundOptimizationPlayer !== currentPlayer) return
        if (shouldKeepPlaybackForPipTransition() || remoteAudio.active) return
        if (savedTrackParams == null) {
            savedTrackParams = currentPlayer.trackSelectionParameters
        }
        currentPlayer.trackSelectionParameters = resolveTrackSelectionParametersForBackground(
            currentTrackSelectionParameters = currentPlayer.trackSelectionParameters,
            shouldDisableVideoTrack = true,
            enableAudioOffload = shouldKeepBackgroundAudio && shouldEnableAudioOffloadForPlayer(currentPlayer),
        )
        if (shouldClearVideoSurfaceOnEnterBackground(shouldDisableVideoTrack = true)) {
            currentPlayer.clearVideoSurface()
        }
        if (shouldTrimDanmakuCachesOnEnterBackground(shouldDisableVideoTrack = true)) {
            com.android.purebilibili.feature.video.danmaku.DanmakuSessionFactory.trimCachesForBackground()
        }
        if (!pageOwnership.isRetained(currentPlayer)) cachedUiState = null
        pendingHeavyBackgroundVideoOptimization = false
        didApplyHeavyBackgroundVideoOptimization = true
        pendingForegroundSurfaceRecovery = true
        if (
            requestIdlePlaybackRelease &&
            shouldStopIdlePlaybackForBackgroundOptimization(
                shouldContinueBackgroundAudio = shouldKeepBackgroundAudio,
                wasPlaybackActive = wasPlaybackActive
            )
        ) {
            applyIdlePlaybackRelease(currentPlayer)
        } else if (
            shouldRetainBackgroundAudioSession(
                shouldContinueBackgroundAudio = shouldKeepBackgroundAudio,
                wasPlaybackActive = wasPlaybackActive
            )
        ) {
            Logger.d(TAG, "🔋 后台重度模式：禁用视频轨道，仅保留音频")
        } else {
            Logger.d(TAG, "🔋 后台重度模式：暂停缓冲并禁用视频轨道")
        }
    }

    private fun applyIdlePlaybackRelease(currentPlayer: Player) {
        if (player !== currentPlayer || backgroundOptimizationPlayer !== currentPlayer) return
        if (didApplyIdlePlaybackRelease) return
        runCatching {
            currentPlayer.clearVideoSurface()
            currentPlayer.stop()
            // 后台已闲置停止，立即撤销 WakeLock / WifiLock，避免无播放时持续保活。
            if (currentPlayer is ExoPlayer) {
                currentPlayer.setWakeMode(C.WAKE_MODE_NONE)
            }
            if (!pageOwnership.isRetained(currentPlayer)) cachedUiState = null
            cachedArtworkBitmap = null
        }.onFailure { error ->
            Logger.w(TAG, "闲置 stop 释放失败: ${error.message}")
        }
        didApplyIdlePlaybackRelease = true
        pendingForegroundSurfaceRecovery = true
        Logger.d(TAG, "🔋 后台闲置释放：stop 播放器并保留 media item")
        scheduleLongIdlePlayerTeardown(currentPlayer)
    }

    private fun scheduleLongIdlePlayerTeardown(currentPlayer: Player) {
        backgroundLongIdleTeardownJob?.cancel()
        if (pageOwnership.isRetained(currentPlayer)) return
        val bvid = currentBvid
        val cid = currentCid
        val session = TokenManager.accountIdentity.value
        val history = PlayerHistorySessions.forPlayer(currentPlayer)
        backgroundLongIdleTeardownJob = scope.launch {
            val progressManager = if (bvid != null && history.canWriteHistory(bvid, cid)) {
                PlaybackProgressManager.awaitInstance(context)
            } else null
            val writeScope = progressManager?.captureWriteScope(session)
            delay(BACKGROUND_LONG_IDLE_TEARDOWN_DELAY_MS)
            backgroundLongIdleTeardownJob = null
            val activePlayer = player
            if (activePlayer !== currentPlayer || bvid != currentBvid || cid != currentCid) return@launch
            if (
                !shouldTeardownLongIdleBackgroundPlayer(
                    isInBackground = BackgroundManager.isInBackground,
                    didApplyIdleRelease = didApplyIdlePlaybackRelease,
                    ownsBackgroundPlayer = backgroundOptimizationPlayer === currentPlayer,
                    isPageRetained = pageOwnership.isRetained(currentPlayer),
                    isPipActiveOrPending = shouldKeepPlaybackForPipTransition(),
                    isRemoteAudioActive = remoteAudio.active,
                    isPlaying = currentPlayer.isPlaying,
                    playWhenReady = currentPlayer.playWhenReady,
                )
            ) {
                return@launch
            }
            if (bvid != null && progressManager != null && writeScope != null && history.canWriteHistory(bvid, cid)) {
                progressManager.savePosition(
                    bvid = bvid,
                    cid = cid,
                    positionMs = currentPlayer.currentPosition.coerceAtLeast(0L),
                    durationMs = currentPlayer.duration.coerceAtLeast(0L),
                    expectedScope = writeScope,
                )
            }
            Logger.d(TAG, "🔋 后台超长闲置：彻底释放无宿主 ExoPlayer 与 MediaSession")
            dismiss()
        }
    }

    /** Re-evaluate a pause made after entering background, including media-session controls. */
    private fun onBackgroundPlayWhenReadyChanged(playWhenReady: Boolean) {
        backgroundPausedReleaseJob?.cancel()
        backgroundPausedReleaseJob = null
        val currentPlayer = player ?: return
        if (!isLowMemoryMode || !BackgroundManager.isInBackground ||
            backgroundOptimizationPlayer !== currentPlayer
        ) return

        // The current request supersedes the snapshot taken while entering background.
        // In particular, returning to the app must not undo an explicit background pause.
        foregroundResumeIntent = playWhenReady
        if (playWhenReady) {
            backgroundLongIdleTeardownJob?.cancel()
            backgroundLongIdleTeardownJob = null
            if (didApplyIdlePlaybackRelease) {
                didApplyIdlePlaybackRelease = false
                val keepBackgroundAudio = shouldContinueBackgroundAudio()
                currentPlayer.setWakeMode(
                    resolvePlaybackWakeMode(
                        getCurrentMode(),
                        stopPlaybackOnExit = !keepBackgroundAudio,
                        forBackgroundAudio = keepBackgroundAudio,
                    )
                )
                if (currentPlayer.mediaItemCount > 0 && currentPlayer.playbackState == Player.STATE_IDLE) {
                    currentPlayer.prepare()
                }
            }
            if (pendingHeavyBackgroundVideoOptimization && !didApplyHeavyBackgroundVideoOptimization) {
                scheduleBackgroundVideoOptimization(currentPlayer)
            }
            return
        }

        fun canRelease(): Boolean = shouldReleasePausedBackgroundPlayback(
            isInBackground = isLowMemoryMode && BackgroundManager.isInBackground,
            ownsBackgroundPlayer = isActive && player === currentPlayer &&
                backgroundOptimizationPlayer === currentPlayer,
            playWhenReady = currentPlayer.playWhenReady,
            isPlaying = currentPlayer.isPlaying,
            hasMediaItems = currentPlayer.mediaItemCount > 0,
            isPipActiveOrPending = shouldKeepPlaybackForPipTransition(),
            alreadyReleased = didApplyIdlePlaybackRelease,
        )
        if (!canRelease()) return
        // The older deadline must not stop a newly paused session before its grace period.
        backgroundHeavyOptimizationJob?.cancel()
        backgroundHeavyOptimizationJob = null
        backgroundPausedReleaseJob = scope.launch {
            delay(BACKGROUND_PAUSED_RELEASE_DELAY_MS)
            backgroundPausedReleaseJob = null
            if (!canRelease()) return@launch
            // Retire the older "keep background audio" decision before dropping buffers.
            backgroundHeavyOptimizationJob?.cancel()
            backgroundHeavyOptimizationJob = null
            applyHeavyBackgroundVideoOptimization(
                currentPlayer = currentPlayer,
                shouldKeepBackgroundAudio = false,
                wasPlaybackActive = false,
                requestIdlePlaybackRelease = true,
            )
        }
    }


    // --- 播放器状态 (可观察) ---
    var isActive by mutableStateOf(false)
        private set
    
    var miniPlayerSessionId by mutableLongStateOf(0L)
        private set

    var isMiniMode by mutableStateOf(false)

    /** 用户点了播放器上的小窗按钮。显式意图，不受「小窗播放模式」设置限制。 */
    var forcedMiniMode by mutableStateOf(false)
        private set

    /**
     * 迷你播放器在屏幕上的最新像素边界，由 MiniPlayerOverlay 回报，
     * 供系统 PIP 的 sourceRectHint 做无缝过渡；无小窗时为 null。
     */
    var miniPlayerSourceBoundsPx by mutableStateOf<android.graphics.Rect?>(null)

    /** 详情页/全屏播放槽在窗口坐标系中的最新像素边界，供 onUserLeaveHint 兜底保留 sourceRectHint。 */
    @Volatile
    private var activeVideoSourceBoundsOwner: Any? = null

    @Volatile
    private var activeVideoSourceBoundsPx: android.graphics.Rect? = null

    fun updateActiveVideoSourceBounds(owner: Any, bounds: android.graphics.Rect?) {
        activeVideoSourceBoundsOwner = owner
        activeVideoSourceBoundsPx = bounds?.takeUnless { it.isEmpty }?.let { android.graphics.Rect(it) }
    }

    fun clearActiveVideoSourceBounds(owner: Any) {
        if (activeVideoSourceBoundsOwner === owner) {
            activeVideoSourceBoundsOwner = null
            activeVideoSourceBoundsPx = null
        }
    }

    fun resolvePipSourceBoundsPx(): android.graphics.Rect? {
        val candidate = if (isMiniMode) miniPlayerSourceBoundsPx else activeVideoSourceBoundsPx
        return candidate?.takeUnless { it.isEmpty }?.let { android.graphics.Rect(it) }
    }
    
    // 🚀 [新增] 导航抑制标志：在导航到视频页面期间不显示小窗
    var isNavigatingToVideo by mutableStateOf(false)
    
    // 🎯 [新增] 导航离开标志：区分"应用导航离开"和"应用进入后台"
    // true = 用户通过返回按钮离开视频页面，应该停止播放
    // false = 用户按 Home 键离开应用，应该继续后台播放
    var isLeavingByNavigation by mutableStateOf(false)
    @Volatile
    private var lastUserLeaveHintAtMs: Long = 0L

    var isPlaying by mutableStateOf(false)
        private set

    var isSystemPipActive by mutableStateOf(false)
        private set

    private var pendingPlaybackRoutePip by mutableStateOf(false)

    var currentPosition by mutableLongStateOf(0L)
        private set

    var duration by mutableLongStateOf(0L)
        private set
    
    var progress by mutableFloatStateOf(0f)
        private set

    @Volatile
    internal var playbackServiceRequested = false
        private set

    private var consecutiveServiceDestroyRestores = 0
    private var serviceDestroyRestoreWindowStartMs = 0L
    private var serviceDestroyRestoreJob: Job? = null
    private var notificationCleanupJob: Job? = null
    private var widgetUpdateJob: Job? = null
    private val notificationCleanupGeneration = java.util.concurrent.atomic.AtomicLong(0L)

    internal fun onPlaybackServiceDestroyed() {
        val requested = playbackServiceRequested
        playbackServiceRequested = false
        serviceDestroyRestoreJob?.cancel()
        serviceDestroyRestoreJob = null
        val target = player ?: return
        if (!shouldRestorePlaybackService(
                requested, isActive, isRemoteAudioActive, target.playWhenReady, target.playbackState
            )
        ) {
            consecutiveServiceDestroyRestores = 0
            serviceDestroyRestoreWindowStartMs = 0L
            return
        }
        if (BackgroundManager.isInBackground) {
            consecutiveServiceDestroyRestores = 0
            serviceDestroyRestoreWindowStartMs = 0L
            target.pause()
        } else {
            val now = SystemClock.elapsedRealtime()
            val decision = resolvePlaybackServiceRestoreAttempt(
                nowMs = now,
                windowStartMs = serviceDestroyRestoreWindowStartMs,
                attemptsInWindow = consecutiveServiceDestroyRestores,
            )
            serviceDestroyRestoreWindowStartMs = decision.nextWindowStartMs
            consecutiveServiceDestroyRestores = decision.nextAttemptsInWindow
            if (!decision.allowRestore) {
                Logger.w(TAG, "Suppressed rapid PlaybackService restore loop (${decision.nextAttemptsInWindow} attempts)")
                return
            }
            val restoreDelayMs = resolvePlaybackServiceRestoreDelayMs(
                nowMs = now,
                lastForegroundStartAtMs = lastForegroundStartAtMs,
                debounceMs = FOREGROUND_START_DEBOUNCE_MS,
            )
            val cleanupGeneration = notificationCleanupGeneration.get()
            // 不在 PlaybackService.onDestroy() 内同步拉起新实例，延迟后复核当前播放态再恢复。
            serviceDestroyRestoreJob = scope.launch {
                delay(restoreDelayMs)
                serviceDestroyRestoreJob = null
                if (notificationCleanupGeneration.get() != cleanupGeneration) return@launch
                if (onNotificationRefreshRequested != null) return@launch
                val latestTarget = player ?: return@launch
                if (!shouldRestorePlaybackService(
                        requested = true,
                        active = isActive,
                        remote = isRemoteAudioActive,
                        playWhenReady = latestTarget.playWhenReady,
                        playbackState = latestTarget.playbackState,
                    )
                ) {
                    return@launch
                }
                if (BackgroundManager.isInBackground) {
                    latestTarget.pause()
                } else {
                    requestForegroundServiceIfNeeded()
                }
            }
        }
    }

    @Volatile
    private var lastForegroundStartAtMs = 0L
    @Volatile
    private var foregroundResumeIntent = false

    // --- 当前视频信息 ---
    var currentBvid by mutableStateOf<String?>(null)
        private set

    var currentAudioMediaId by mutableStateOf<String?>(null)
        private set

    var currentTitle by mutableStateOf("")
        private set

    var currentCover by mutableStateOf("")
        private set

    var currentOwner by mutableStateOf("")
        private set
    
    //  [新增] 当前视频的 cid，用于弹幕加载
    var currentCid by mutableLongStateOf(0L)
        private set

    //  [新增] 当前视频的 aid，用于弹幕元数据加载
    var currentAid by mutableLongStateOf(0L)
        private set
    
    //  [新增] 缓存的视频详情页 UI 状态，用于从小窗返回时恢复
    var cachedUiState: VideoPlaybackUiState.Success? = null
        private set
    
    //  [新增] 小窗入场方向：true=从左边进入，false=从右边进入
    var entryFromLeft by mutableStateOf(false)
        private set

    // 📺 [新增] 直播小窗模式
    var isLiveMode by mutableStateOf(false)
        private set
    var currentRoomId by mutableLongStateOf(0L)
        private set
    // 直播主播名（展开时传回 LivePlayerScreen）
    var currentLiveUname by mutableStateOf("")
        private set
    // 直播转入应用内小窗前的全屏状态，供重新展开直播间时恢复方向。
    var liveRestoreFullscreen by mutableStateOf(false)
        private set

    /** 直播页面交出播放器进入小窗时记录退出前的全屏状态；只认当前小窗直播间。 */
    fun noteLiveRestoreFullscreen(roomId: Long, fullscreen: Boolean) {
        if (isLiveMode && currentRoomId == roomId) {
            liveRestoreFullscreen = fullscreen
        }
    }

    /** 展开直播间时取走全屏恢复标记；无关直播间同样清除，避免旧标记串房。 */
    fun consumeLiveRestoreFullscreen(roomId: Long): Boolean {
        val restore = isLiveMode && currentRoomId == roomId && liveRestoreFullscreen
        liveRestoreFullscreen = false
        return restore
    }

    // 📐 [新增] 视频原始流分辨率与高宽比，用于小窗和系统画中画自适应
    var videoWidth by mutableIntStateOf(0)
        private set
    var videoHeight by mutableIntStateOf(0)
        private set
    var videoAspectRatio by mutableFloatStateOf(16f / 9f)
        private set

    // [新增] 保存当前通知实例，供 PlaybackService 使用
    var currentNotification: android.app.Notification? = null
        private set
    private var cachedArtworkBitmap: Bitmap? = null
    

    fun updateCachedVideoTags(bvid: String, tags: List<com.android.purebilibili.data.model.response.VideoTag>) {
        val cached = cachedUiState ?: return
        if (cached.info.bvid == bvid) {
            cachedUiState = cached.copy(videoTags = tags)
        }
    }

    /**
     * 同步由详情 ViewModel 在后台完成的换集结果。
     *
     * 后台/熄屏时 Compose 的 lifecycle-aware state collection 会暂停，不能依赖页面侧的
     * setVideoInfo 来刷新通知和当前媒体身份，否则播放器已换集而通知、返回目标仍停在旧视频。
     */
    fun syncCurrentVideoInfo(
        state: VideoPlaybackUiState.Success,
        expectedPlayer: ExoPlayer,
        forceMetadataRefresh: Boolean = false,
    ) {
        // Covered pages may finish loading after another detail has reclaimed the session.
        if (player !== expectedPlayer) return
        val info = state.info
        val resolvedTitle = com.android.purebilibili.feature.video.state.resolvePlaybackNotificationTitle(info)
        val previousInfo = cachedUiState?.info
        val previousTitle = previousInfo?.let {
            com.android.purebilibili.feature.video.state.resolvePlaybackNotificationTitle(it)
        }
        val metadataChanged = previousInfo == null || previousInfo.bvid != info.bvid || previousInfo.cid != info.cid ||
            previousTitle != resolvedTitle || previousInfo.owner.name != info.owner.name ||
            previousInfo.pic != info.pic
        currentBvid = info.bvid
        currentAudioMediaId = null
        currentTitle = resolvedTitle
        currentCover = info.pic
        currentOwner = info.owner.name
        currentCid = info.cid
        currentAid = info.aid
        cachedUiState = state
        isActive = true
        isLiveMode = false
        currentRoomId = 0L
        currentLiveUname = ""
        liveRestoreFullscreen = false
        // 推荐/队列变化仍需更新上一集、下一集能力，不受元数据去重限制。
        updateMediaSession(expectedPlayer)
        // 缓存始终跟随完整详情；附属数据更新不替换媒体项或取消进行中的通知封面加载。
        // 新媒体源可能尚无元数据，即使详情未变也须补发。
        val mediaMetadata = expectedPlayer.currentMediaItem?.mediaMetadata
        if (forceMetadataRefresh || metadataChanged || mediaMetadata == null || mediaMetadata.title?.toString() != resolvedTitle ||
            mediaMetadata.artist?.toString() != info.owner.name ||
            (info.pic.isNotBlank() && mediaMetadata.artworkUri?.toString() != FormatUtils.fixImageUrl(info.pic))
        ) {
            updateMediaMetadata(title = resolvedTitle, artist = info.owner.name, coverUrl = info.pic)
        }
    }
    
    //  [新增] 获取并清除缓存的 UI 状态
    fun consumeCachedUiState(): VideoPlaybackUiState.Success? {
        val state = cachedUiState
        // 不清除缓存，允许多次复用
        return state
    }

    // --- ExoPlayer 实例 ---
    private var _player by mutableStateOf<ExoPlayer?>(null)
    //  外部播放器引用（来自 VideoDetailScreen 的 VideoPlayerState）
    private var _externalPlayer by mutableStateOf<ExoPlayer?>(null)
    private val pageOwnership = PlaybackPageOwnership()
    private var pageOwnedSessionPlayer: ExoPlayer? = null
    private var pageOwnedUsesManagedQueue = true
    private val isPageOwnedSession: Boolean
        get() = pageOwnedSessionPlayer != null && player === pageOwnedSessionPlayer
    private val usesManagedQueue: Boolean
        get() = !isPageOwnedSession || pageOwnedUsesManagedQueue
    private var transferredDetailPlayer: java.lang.ref.WeakReference<ExoPlayer>? = null
    private var detachedAudioTrackParameters: SavedVideoTrackParameters? = null
    private var detachedVideoTrackDisableJob: Job? = null
    private var audioModeTrackParameters: SavedVideoTrackParameters? = null
    @Volatile
    private var isAudioModeHostActive = false

    fun setAudioModeHostActive(active: Boolean) {
        isAudioModeHostActive = active
    }

    private fun cancelDetachedVideoTrackDisableJob() {
        detachedVideoTrackDisableJob?.cancel()
        detachedVideoTrackDisableJob = null
    }
    //  优先使用外部播放器（如果存在）
    val player: ExoPlayer?
        get() = _externalPlayer ?: _player
    
    //  [修复2] 检查是否有外部播放器
    val hasExternalPlayer: Boolean
        get() = _externalPlayer != null

    /**
     * 判断指定 player 是否仍由 MiniPlayerManager 持有。
     * 仅用于销毁阶段的身份校验，避免误保留旧实例。
     */
    fun isPlayerManaged(target: ExoPlayer): Boolean {
        return _externalPlayer === target || _player === target
    }

    private var offlinePlaybackEndHandler: Pair<ExoPlayer, () -> Boolean>? = null
    private var videoPlaybackContinuation: Pair<ExoPlayer, Job>? = null
    private var endedPlaybackCleanup: Job? = null

    internal fun keepServiceForVideoContinuation(target: ExoPlayer, load: Job, fromPlaybackEnd: Boolean = true) {
        if (player === target && playbackServiceRequested &&
            (fromPlaybackEnd || videoPlaybackContinuation?.first === target)
        ) {
            videoPlaybackContinuation = target to load
        }
    }

    private fun scheduleEndedPlaybackCleanup(target: ExoPlayer, pausedAtBoundary: Boolean = false) {
        endedPlaybackCleanup?.cancel()
        val endedMediaId = target.currentMediaItem?.mediaId
        val stopGeneration = playbackStopGeneration
        // 等同一批播放器回调结束，再读取 ViewModel 发起的切集任务。
        endedPlaybackCleanup = scope.launch {
            if (player !== target || stopGeneration != playbackStopGeneration) return@launch
            var awaitedContinuation = false
            while (player === target) {
                val continuation = videoPlaybackContinuation?.takeIf { it.first === target } ?: break
                continuation.second.join()
                awaitedContinuation = true
                if (videoPlaybackContinuation === continuation) videoPlaybackContinuation = null
            }
            if (player !== target || stopGeneration != playbackStopGeneration) return@launch
            val stillEnded = target.currentMediaItem?.mediaId == endedMediaId &&
                (target.playbackState == Player.STATE_ENDED || (pausedAtBoundary && !target.playWhenReady))
            val loadFailed = awaitedContinuation && target.playbackState == Player.STATE_IDLE
            if (stillEnded || loadFailed) {
                finishEndedPlayback()
            } else if (awaitedContinuation && !target.playWhenReady && !BackgroundManager.isInBackground) {
                playbackServiceRequested = false
                clearPlaybackNotificationArtifacts()
            }
        }
    }

    internal fun setOfflinePlaybackEndHandler(target: ExoPlayer, handler: (() -> Boolean)?) {
        if (handler != null) {
            offlinePlaybackEndHandler = target to handler
        } else if (offlinePlaybackEndHandler?.first === target) {
            offlinePlaybackEndHandler = null
        }
    }

    internal fun finishOfflinePlaybackIfEnded(target: ExoPlayer) {
        if (player === target && target.playbackState == Player.STATE_ENDED) {
            finishEndedPlayback()
        }
    }

    internal fun updateOfflinePlaybackItem(
        target: ExoPlayer,
        bvid: String,
        title: String,
        cover: String,
        owner: String,
        cid: Long,
    ) {
        if (_externalPlayer !== target || !isActive) {
            setVideoInfo(bvid, title, cover, owner, cid, externalPlayer = target)
        } else {
            cancelSleepAfterCurrentForSwitch(target, bvid, cid)
            currentBvid = bvid
            currentCid = cid
            if (cover.isBlank() && currentCover.isNotBlank()) {
                currentCover = ""
                cachedArtworkBitmap = null
            }
        }
        updateMediaMetadata(title, owner, cover)
    }

    private fun finishEndedPlayback() {
        Logger.d(TAG, "Playback ended")
        playbackServiceRequested = false
        clearPlaybackNotificationArtifacts()
        currentBvid?.takeIf { it.isNotBlank() }?.let { bvid ->
            PlaybackProgressManager
                .getInstance(context)
                .clearPosition(bvid, currentCid)
        }
    }

    internal fun retainPlayerForPage(target: ExoPlayer) {
        remoteTransferJob?.cancel()
        cancelDetachedVideoTrackDisableJob()
        if (transferredDetailPlayer?.get() === target) transferredDetailPlayer = null
        // A detail can reclaim the same instance from the bottom bar. Replacing the
        // reference is then a no-op, so explicitly restore the saved video tracks and
        // cancel delayed background jobs before the page binds its new video surface.
        if (target === player) resetBackgroundOptimizationState()
        // While the audio route is still in the navigation transition, its dispose owns the
        // handoff back to video. If it already disposed, the detached state below is restored.
        if (audioModeTrackParameters?.player?.get() !== target) {
            detachedAudioTrackParameters?.takeIf { it.player.get() === target }?.let { saved ->
                target.trackSelectionParameters = saved.videoEnabled
                detachedAudioTrackParameters = null
            }
        }
        pageOwnership.retain(target)
    }

    internal fun enterAudioMode(target: ExoPlayer) {
        cancelDetachedVideoTrackDisableJob()
        if (audioModeTrackParameters?.player?.get() === target) return
        val videoEnabledTrackParameters = detachedAudioTrackParameters
            ?.takeIf { it.player.get() === target }
            ?.videoEnabled
            ?: savedTrackParams?.takeIf { backgroundOptimizationPlayer === target }
            ?: target.trackSelectionParameters
        audioModeTrackParameters = SavedVideoTrackParameters(
            player = java.lang.ref.WeakReference(target),
            videoEnabled = videoEnabledTrackParameters,
        )
        target.trackSelectionParameters = resolveTrackSelectionParametersWithoutVideo(
            currentTrackSelectionParameters = target.trackSelectionParameters,
            enableAudioOffload = shouldEnableAudioOffloadForPlayer(target),
        )
    }

    internal fun restoreVideoTrackForPodcastUi(target: ExoPlayer) {
        cancelDetachedVideoTrackDisableJob()
        audioModeTrackParameters?.takeIf { it.player.get() === target }?.let { saved ->
            audioModeTrackParameters = null
            target.trackSelectionParameters = saved.videoEnabled
        }
        detachedAudioTrackParameters?.takeIf { it.player.get() === target }?.let { saved ->
            detachedAudioTrackParameters = null
            target.trackSelectionParameters = saved.videoEnabled
        }
    }

    internal fun exitAudioMode(target: ExoPlayer) {
        cancelDetachedVideoTrackDisableJob()
        val saved = audioModeTrackParameters?.takeIf { it.player.get() === target } ?: return
        audioModeTrackParameters = null
        if (target !== player) {
            target.trackSelectionParameters = saved.videoEnabled
            return
        }
        if (pageOwnership.isRetained(target) || !AudioNowPlayingSession.active.value) {
            target.trackSelectionParameters = saved.videoEnabled
        } else {
            detachedAudioTrackParameters = saved
        }
    }

    internal fun releasePlayerFromPage(target: ExoPlayer) {
        pageOwnership.release(target)
        cancelDetachedVideoTrackDisableJob()
        val isDetachedInAppAudio = AudioNowPlayingSession.active.value ||
            (!SettingsManager.getStopPlaybackOnExitSync(context) && !getCurrentMode().supportsInAppMiniPlayer)
        if (target === player && isActive &&
            shouldOptimizeDetachedAudioPlayback(
                isPageRetained = pageOwnership.isRetained(target),
                isAudioNowPlayingActive = isDetachedInAppAudio,
                isMiniMode = isMiniMode,
                isPipActiveOrPending = shouldKeepPlaybackForPipTransition(),
                isLiveMode = isLiveMode,
            )
        ) {
            detachedVideoTrackDisableJob = scope.launch {
                kotlinx.coroutines.delay(DETACHED_VIDEO_TRACK_DISABLE_DELAY_MS)
                if (target !== player || !isActive || pageOwnership.isRetained(target)) return@launch
                if (BackgroundManager.isInBackground || savedTrackParams != null) return@launch
                if (audioModeTrackParameters?.player?.get() === target) return@launch
                if (detachedAudioTrackParameters?.player?.get() === target) return@launch
                val stillDetachedInAppAudio = AudioNowPlayingSession.active.value ||
                    (!SettingsManager.getStopPlaybackOnExitSync(context) && !getCurrentMode().supportsInAppMiniPlayer)
                if (!shouldOptimizeDetachedAudioPlayback(
                        isPageRetained = pageOwnership.isRetained(target),
                        isAudioNowPlayingActive = stillDetachedInAppAudio,
                        isMiniMode = isMiniMode,
                        isPipActiveOrPending = shouldKeepPlaybackForPipTransition(),
                        isLiveMode = isLiveMode,
                    )
                ) return@launch
                val videoEnabledTrackParameters = target.trackSelectionParameters
                detachedAudioTrackParameters = SavedVideoTrackParameters(
                    player = java.lang.ref.WeakReference(target),
                    videoEnabled = videoEnabledTrackParameters,
                )
                target.trackSelectionParameters = resolveTrackSelectionParametersWithoutVideo(
                    currentTrackSelectionParameters = videoEnabledTrackParameters,
                    enableAudioOffload = false,
                )
                Logger.d(TAG, "🎵 底部播放条持续 20s 未返回详情页，延迟禁用视频轨省电")
            }
        }
        if (target === _externalPlayer && !pageOwnership.isRetained(target)) {
            transferredDetailPlayer = java.lang.ref.WeakReference(target)
            if (target.playWhenReady) {
                // 详情退场可能晚于小窗绑定。此时由旧 PlayerView 解绑自己的输出，
                // 不清除播放器当前已交给小窗的 Surface。
                if (!isMiniMode && !shouldKeepPlaybackForPipTransition()) {
                    target.clearVideoSurface()
                }
            } else {
                releasePausedDetachedDetailBuffers()
            }
        }
        tryTransferDetachedAudio()
    }

    private fun releasePausedDetachedDetailBuffers() {
        val target = transferredDetailPlayer?.get()?.takeIf { it === _externalPlayer } ?: return
        if (!isActive || !AudioNowPlayingSession.active.value || BackgroundManager.isInBackground ||
            isLiveMode || isMiniMode || shouldKeepPlaybackForPipTransition() || target.playWhenReady
        ) return
        if (target.playbackState == Player.STATE_READY || target.playbackState == Player.STATE_BUFFERING) {
            // 详情页已交出播放器，暂停的小横条只需要曲目和进度。
            target.clearVideoSurface()
            target.stop()
        }
        cachedUiState = null
    }

    internal fun isPlayerRetainedByPage(target: ExoPlayer): Boolean =
        pageOwnership.isRetained(target)

    /**
     * 仅当外部播放器引用匹配目标实例时才清理，避免误清理新播放器引用。
     */
    fun clearExternalPlayerIfMatches(target: ExoPlayer): Boolean {
        detachSleepTimerPlayer(target)
        if (_externalPlayer === target) {
            resetBackgroundOptimizationState()
            clearDetachedAudioTrackParameters(target)
            clearAudioModeTrackParameters(target)
            Logger.d(TAG, "clearExternalPlayerIfMatches: cleared external player ${target.hashCode()}")
            bluetoothDisconnectRewindTracker.clear()
            target.removeListener(playerListener)
            _externalPlayer = null
            // 会话包装器也持有播放器；只释放仍绑定该实例的会话。
            if (mediaSession?.let { !shouldRebindMediaSessionPlayer(it.player, target) } == true) {
                releaseMediaSession()
            }
            return true
        }
        return false
    }
    
    //  [修复2] 清除外部播放器引用（从小窗返回全屏时调用）
    fun resetExternalPlayer() {
        resetBackgroundOptimizationState()
        bluetoothDisconnectRewindTracker.clear()
        Logger.d(TAG, " resetExternalPlayer: clearing external player reference")
        _externalPlayer?.let {
            clearDetachedAudioTrackParameters(it)
            clearAudioModeTrackParameters(it)
            detachSleepTimerPlayer(it)
            it.removeListener(playerListener)
        }
        _externalPlayer = null
    }

    private fun releaseDetachedPlayer(player: ExoPlayer) {
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            if (!pageOwnership.isRetained(player) && !isPlayerManaged(player)) {
                player.release()
            }
        }
    }

    private fun clearDetachedAudioTrackParameters(target: ExoPlayer? = null) {
        if (target == null || target === player) {
            cancelDetachedVideoTrackDisableJob()
        }
        if (target == null || detachedAudioTrackParameters?.player?.get() === target) {
            detachedAudioTrackParameters = null
        }
    }

    private fun clearAudioModeTrackParameters(target: ExoPlayer? = null) {
        if (target == null || audioModeTrackParameters?.player?.get() === target) {
            audioModeTrackParameters = null
        }
    }

    // --- MediaSession ---
    var mediaSession: MediaSession? = null
    private var mediaSessionNavigationAvailability: QueueNavigationAvailability? = null
    private var pendingMediaButtonKeyCode: Int? = null
    private var pendingMediaButtonDownTime: Long? = null

    private inner class QueueAwareSessionPlayer(
        private val delegatePlayer: Player
    ) : ForwardingPlayer(delegatePlayer), SessionPlayerBindingHandle {

        override val boundPlayer: Any?
            get() = delegatePlayer

        private fun queueItems(): List<MediaItem> {
            val playlist = PlaylistManager.playlist.value
            return if (usesManagedQueue && shouldUseStandardQueueNavigation(playlist, isLiveMode)) {
                buildQueueMetadataItems(playlist)
            } else {
                emptyList()
            }
        }

        private fun sessionQueueItems(): List<MediaItem> {
            val items = queueItems()
            return if (
                shouldExposeVirtualQueueToSession(
                    playlistSize = items.size,
                    timelineWindowCount = delegatePlayer.currentTimeline.windowCount,
                    isLiveMode = isLiveMode
                )
            ) {
                items
            } else {
                emptyList()
            }
        }

        private fun queueCurrentIndex(): Int {
            val items = sessionQueueItems()
            return resolveQueueCurrentIndexForPlaylistRebuild(
                playlist = PlaylistManager.playlist.value,
                currentBvid = currentBvid,
                fallbackIndex = PlaylistManager.currentIndex.value
                    .takeIf { it >= 0 }
                    ?: delegatePlayer.currentMediaItemIndex,
                currentCid = currentCid,
            ).coerceIn(-1, (items.size - 1).coerceAtLeast(-1))
        }

        override fun getAvailableCommands(): Player.Commands {
            val navigationAvailability = resolveSessionNavigationAvailability()
            return buildQueueAwarePlayerCommands(
                baseCommands = super.getAvailableCommands(),
                hasNext = navigationAvailability.hasNext,
                hasPrevious = navigationAvailability.hasPrevious
            )
        }

        override fun isCommandAvailable(command: Int): Boolean {
            return getAvailableCommands().contains(command)
        }

        override fun getMediaItemCount(): Int {
            val items = sessionQueueItems()
            return if (items.isNotEmpty()) items.size else super.getMediaItemCount()
        }

        override fun getCurrentMediaItemIndex(): Int {
            val items = sessionQueueItems()
            return if (items.isNotEmpty()) queueCurrentIndex() else super.getCurrentMediaItemIndex()
        }

        override fun getCurrentMediaItem(): MediaItem? {
            val items = sessionQueueItems()
            val index = queueCurrentIndex()
            return items.getOrNull(index) ?: super.getCurrentMediaItem()
        }

        override fun getMediaItemAt(index: Int): MediaItem {
            val items = sessionQueueItems()
            return items.getOrNull(index) ?: super.getMediaItemAt(index)
        }

        override fun hasNextMediaItem(): Boolean {
            val items = queueItems()
            return if (items.isNotEmpty()) {
                resolveSessionNavigationAvailability().hasNext
            } else {
                super.hasNextMediaItem()
            }
        }

        override fun hasPreviousMediaItem(): Boolean {
            val items = queueItems()
            return if (items.isNotEmpty()) {
                resolveSessionNavigationAvailability().hasPrevious
            } else {
                super.hasPreviousMediaItem()
            }
        }

        override fun seekToNextMediaItem() {
            val items = queueItems()
            if (items.isNotEmpty()) {
                playNext()
            } else {
                super.seekToNextMediaItem()
            }
        }

        override fun seekToPreviousMediaItem() {
            val items = queueItems()
            if (items.isNotEmpty()) {
                playPrevious()
            } else {
                super.seekToPreviousMediaItem()
            }
        }

        override fun seekToNext() {
            val items = queueItems()
            if (items.isNotEmpty()) {
                playNext()
            } else {
                super.seekToNext()
            }
        }

        override fun seekToPrevious() {
            val items = queueItems()
            if (items.isNotEmpty()) {
                playPrevious()
            } else {
                super.seekToPrevious()
            }
        }
    }
    
    //  [新增] MediaSession 回调处理器，支持系统媒体控件
    private val mediaSessionCallback = object : MediaSession.Callback {
        //  处理系统媒体按钮事件
        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent
        ): Boolean {
            val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT) as? KeyEvent
            }
            val isNotificationController = session.isMediaNotificationController(controllerInfo)
            Logger.d(
                TAG,
                " onMediaButtonEvent: action=${intent.action} keyCode=${keyEvent?.keyCode} " +
                    "keyAction=${keyEvent?.action} notification=$isNotificationController " +
                    "downTime=${keyEvent?.downTime} eventTime=${keyEvent?.eventTime}"
            )
            if (keyEvent != null && isMediaButtonKeyCode(keyEvent.keyCode)) {
                if (shouldTriggerImmediateMediaButtonDown(
                        action = keyEvent.action,
                        repeatCount = keyEvent.repeatCount,
                        isMediaNotificationController = isNotificationController,
                        downTime = keyEvent.downTime,
                        eventTime = keyEvent.eventTime,
                    )
                ) {
                    clearPendingMediaButtonPress()
                    val controlType = resolveMediaButtonControlTypeByKeyCode(keyEvent.keyCode)
                    if (controlType != null) {
                        Logger.d(TAG, "🎮 媒体通知/单帧按键控制: $controlType")
                        performMediaControl(controlType, fromHardwareMediaButton = false)
                    }
                    return true
                }
                when (keyEvent.action) {
                    KeyEvent.ACTION_DOWN -> {
                        if (keyEvent.repeatCount == 0) {
                            pendingMediaButtonKeyCode = keyEvent.keyCode
                            pendingMediaButtonDownTime = keyEvent.downTime
                        }
                    }
                    KeyEvent.ACTION_UP -> {
                        val shouldControl = shouldTriggerMediaButtonControl(
                            keyCode = keyEvent.keyCode,
                            action = keyEvent.action,
                            downTime = keyEvent.downTime,
                            pendingKeyCode = pendingMediaButtonKeyCode,
                            pendingDownTime = pendingMediaButtonDownTime
                        )
                        pendingMediaButtonKeyCode = null
                        pendingMediaButtonDownTime = null
                        val controlType = resolveMediaButtonControlType(
                            keyCode = keyEvent.keyCode,
                            action = keyEvent.action
                        )
                        if (shouldControl && controlType != null) {
                            Logger.d(TAG, "🎮 媒体按键控制: $controlType")
                            performMediaControl(controlType, fromHardwareMediaButton = true)
                        }
                    }
                }
                return true
            }
            return super.onMediaButtonEvent(session, controllerInfo, intent)
        }
        
        //  处理自定义命令（上一首/下一首）
        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: androidx.media3.session.SessionCommand,
            args: android.os.Bundle
        ): com.google.common.util.concurrent.ListenableFuture<androidx.media3.session.SessionResult> {
            Logger.d(TAG, " onCustomCommand: ${customCommand.customAction}")
            when (customCommand.customAction) {
                SESSION_COMMAND_SKIP_TO_PREVIOUS -> performMediaControl(MediaControlType.PREVIOUS)
                SESSION_COMMAND_SKIP_TO_NEXT -> performMediaControl(MediaControlType.NEXT)
            }
            return com.google.common.util.concurrent.Futures.immediateFuture(
                androidx.media3.session.SessionResult(androidx.media3.session.SessionResult.RESULT_SUCCESS)
            )
        }
        
        //  设置可用操作
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            Logger.d(TAG, " onConnect: ${controller.packageName}")
            val navigationAvailability = resolveSessionNavigationAvailability()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                )
                .setAvailablePlayerCommands(
                    buildQueueAwarePlayerCommands(
                        baseCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS,
                        hasNext = navigationAvailability.hasNext,
                        hasPrevious = navigationAvailability.hasPrevious
                    )
                )
                .build()
        }
    }
    
    // ==========  小窗模式判断方法 ==========
    
    /**
     * 获取当前小窗模式设置
     */
    fun getCurrentMode(): com.android.purebilibili.core.store.SettingsManager.MiniPlayerMode {
        return com.android.purebilibili.core.store.SettingsManager.getMiniPlayerModeSync(context)
    }
    
    /**
     * 判断是否应该显示应用内小窗（返回首页时）
     *  只有 IN_APP_ONLY 模式才显示应用内悬浮小窗
     */
    private fun resolveEffectiveBackgroundPlaybackEnabled(): Boolean {
        val backgroundKey = if (isLiveMode) "live:$currentRoomId" else currentBvid?.takeIf { it.isNotBlank() }?.let { "video:$it" }
        return remoteBackgroundOverride?.takeIf {
            remoteAudio.active && it.first == currentBvid
        }?.second ?: PlayerBackgroundPlaybackSessions.effective(
            player, backgroundKey, SettingsManager.getBackgroundPlaybackEnabledSync(context),
        )
    }

    fun shouldShowInAppMiniPlayer(): Boolean {
        val mode = getCurrentMode()
        val stopPlaybackOnExit = SettingsManager.getStopPlaybackOnExitSync(context)
        val backgroundPlaybackEnabled = resolveEffectiveBackgroundPlaybackEnabled()
        val result = shouldShowInAppMiniPlayerByPolicy(
            mode = mode,
            isActive = isActive && !isPageOwnedSession,
            isNavigatingToVideo = isNavigatingToVideo,
            stopPlaybackOnExit = stopPlaybackOnExit,
            forcedByUser = forcedMiniMode,
            backgroundPlaybackEnabled = backgroundPlaybackEnabled,
        )
        Logger.d(TAG, "📲 shouldShowInAppMiniPlayer: mode=$mode, bgPlay=$backgroundPlaybackEnabled, isActive=$isActive, navigating=$isNavigatingToVideo, result=$result")
        return result
    }
    
    /**
     * 判断是否应该进入系统画中画模式（按 Home 键时）
     */
    @Volatile
    private var lastPipPolicyLogFingerprint: String? = null

    fun shouldEnterPip(): Boolean {
        val mode = getCurrentMode()
        val stopPlaybackOnExit = SettingsManager.getStopPlaybackOnExitSync(context)
        val backgroundKey = if (isLiveMode) "live:$currentRoomId" else currentBvid?.takeIf { it.isNotBlank() }?.let { "video:$it" }
        val sessionOverride = remoteBackgroundOverride?.takeIf {
            remoteAudio.active && it.first == currentBvid
        }?.second ?: PlayerBackgroundPlaybackSessions.selection(player, backgroundKey)
        val backgroundPlaybackEnabled = SettingsManager.getBackgroundPlaybackEnabledSync(context)
        val result = shouldEnterPipByPolicy(
            mode = mode,
            isActive = isActive && !isPageOwnedSession,
            stopPlaybackOnExit = stopPlaybackOnExit,
            backgroundPlaybackEnabled = backgroundPlaybackEnabled,
            sessionOverride = sessionOverride,
        )
        val fingerprint = "$mode|$backgroundPlaybackEnabled|$isActive|$isPageOwnedSession|$stopPlaybackOnExit|$result"
        if (fingerprint != lastPipPolicyLogFingerprint) {
            lastPipPolicyLogFingerprint = fingerprint
            Logger.d(
                TAG,
                "画中画策略变化：mode=$mode, bgPlay=$backgroundPlaybackEnabled, active=$isActive, " +
                    "pageOwned=$isPageOwnedSession, stopOnExit=$stopPlaybackOnExit, result=$result"
            )
        }
        return result
    }
    
    /**
     * 🎯 判断是否应该继续后台音频播放
     * 
     * OFF模式（官方B站行为）：
     * - 切到桌面 → 继续后台播放
     * - 通过返回按钮离开视频页 → 停止播放
     */
    fun shouldContinueBackgroundAudio(): Boolean {
        val mode = getCurrentMode()
        val backgroundKey = if (isLiveMode) "live:$currentRoomId" else currentBvid?.takeIf { it.isNotBlank() }?.let { "video:$it" }
        val sessionOverride = remoteBackgroundOverride?.takeIf {
            remoteAudio.active && it.first == currentBvid
        }?.second ?: PlayerBackgroundPlaybackSessions.selection(player, backgroundKey)
        val stopPlaybackOnExit = SettingsManager.getStopPlaybackOnExitSync(context)
        return shouldContinueBackgroundAudioByPolicy(
            backgroundPlaybackEnabled = SettingsManager.getBackgroundPlaybackEnabledSync(context),
            sessionOverride = sessionOverride,
            mode = mode,
            isActive = isActive,
            isLeavingByNavigation = isLeavingByNavigation,
            stopPlaybackOnExit = stopPlaybackOnExit,
            shouldKeepPlaybackForPipTransition = shouldKeepPlaybackForPipTransition(),
            keepForAudioNowPlaying = shouldKeepPlaybackForAudioNowPlayingBar(
                sessionActive = AudioNowPlayingSession.active.value,
                barEnabled = SettingsManager.getAudioNowPlayingBarEnabledSync(context),
                isAudioModeHostActive = isAudioModeHostActive,
            ),
            isAudioModeHostActive = isAudioModeHostActive,
        )
    }

    /**
     * 趁 Activity 仍处于 onPause 前台窗口期提前同步唤醒策略、前台播放服务绑定与独立音频进程交接。
     * 息屏等路径不触发 onUserLeaveHint()，若等到 ProcessLifecycleOwner.ON_STOP（滞后约 700ms）再启动前台服务，
     * Android 12+ 与严格定制系统会抛出 ForegroundServiceStartNotAllowedException 导致后台停播。
     */
    fun prepareForBackgroundTransition() {
        if (remoteAudio.active || !isActive) return
        if (shouldKeepPlaybackForPipTransition()) return
        val currentPlayer = player ?: return
        if (!currentPlayer.isPlaying && !currentPlayer.playWhenReady) return
        if (!shouldContinueBackgroundAudio()) return
        currentPlayer.setWakeMode(
            resolvePlaybackWakeMode(
                getCurrentMode(),
                stopPlaybackOnExit = false,
                forBackgroundAudio = true,
            )
        )
        refreshMediaSessionBinding()
        tryTransferDetachedAudio()
    }

    fun refreshMediaSessionBinding() {
        val currentPlayer = player ?: return
        val navigationAvailability = resolveSessionNavigationAvailability()
        if (
            shouldRebindMediaSessionPlayer(mediaSession?.player, currentPlayer) ||
            mediaSessionNavigationAvailability != navigationAvailability
        ) {
            updateMediaSession(currentPlayer)
        }
        isPlaying = resolveNotificationIsPlaying(
            playerIsPlaying = currentPlayer.isPlaying,
            cachedIsPlaying = isPlaying
        )
        if (!remoteAudio.active && isActive && (currentPlayer.isPlaying || currentPlayer.playWhenReady)) {
            requestForegroundServiceIfNeeded(forceIfNotBound = true)
            onNotificationRefreshRequested?.invoke()
        }
    }

    fun clearPlaybackNotificationIfIdleOnResume() {
        if (!shouldClearStalePlaybackNotificationOnAppResume(
                isActive = isActive,
                playerIsPlaying = player?.isPlaying == true
            )
        ) {
            return
        }
        playbackServiceRequested = false
        clearPlaybackNotificationArtifacts()
    }
    
    /**
     * 🔄 重置导航离开标志（在视频页计入时调用）
     */
    fun resetNavigationFlag() {
        isLeavingByNavigation = false
        Logger.d(TAG, "🔄 resetNavigationFlag: isLeavingByNavigation=false")
    }

    fun markUserLeaveHint() {
        lastUserLeaveHintAtMs = SystemClock.elapsedRealtime()
    }

    fun clearUserLeaveHint() {
        lastUserLeaveHintAtMs = 0L
    }

    fun updatePlaybackRoutePipRequest(shouldTriggerPip: Boolean) {
        val wasPending = pendingPlaybackRoutePip
        pendingPlaybackRoutePip = shouldTriggerPip
        if (wasPending && !shouldTriggerPip) resumeTrimAfterPip()
    }

    private fun resumeTrimAfterPip() {
        if (BackgroundManager.isInBackground && !shouldKeepPlaybackForPipTransition()) {
            // 进入后台时若仍有画中画请求，播放器尚未开始后台回收。
            optimizeReplacementPlayerIfInBackground()
            (context as? com.android.purebilibili.app.PureApplication)?.onBackgroundPipEnded()
        }
    }

    fun updateSystemPipActive(isActive: Boolean) {
        val wasActive = isSystemPipActive
        isSystemPipActive = isActive
        if (isActive) {
            pendingPlaybackRoutePip = false
        } else if (wasActive && BackgroundManager.isInBackground && !pendingPlaybackRoutePip) {
            resumeTrimAfterPip()
            onMemoryPressureTrim(
                level = android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND,
                requestIdlePlaybackRelease = !shouldContinueBackgroundAudio(),
            )
        }
    }

    fun clearPlaybackRoutePipState() {
        pendingPlaybackRoutePip = false
        isSystemPipActive = false
    }

    fun shouldKeepPlaybackForPipTransition(): Boolean {
        return shouldKeepPlaybackForPipTransition(
            isSystemPipActive = isSystemPipActive,
            hasPendingPlaybackRoutePip = pendingPlaybackRoutePip
        )
    }

    fun hasRecentUserLeaveHint(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Boolean {
        val last = lastUserLeaveHintAtMs
        if (last <= 0L) return false
        val delta = nowElapsedMs - last
        return delta in 0L..USER_LEAVE_HINT_WINDOW_MS
    }
    
    /**
     * 🎯 标记通过导航离开（在返回按钮点击时调用）
     *  [修复] 在默认模式和画中画模式下立即暂停播放，解决生命周期时序问题
     */
    /**
     * @param deferPlaybackStop 为 true 时只打离开标记，不立刻 pause/清 player。
     * 卡片 sharedBounds 返回（一镜到底）需要表面跟壳缩；过早停播会让落位变成
     * 「黑壳瞬间卸掉、列表卡已在原位」。dispose / 返回结束后仍会释放。
     */
    /**
     * 从合集列表等入口进入「另一支」视频时，立刻挂起当前全局 player 的声音。
     * 不释放 player、不清会话元数据，避免打断返回上一级时的恢复链路。
     */
    fun haltForeignPlaybackForIncomingVideo(incomingBvid: String) {
        val target = incomingBvid.trim()
        if (target.isBlank()) return
        val likelyActive = isActive ||
            isPlaying ||
            _externalPlayer?.let { it.isPlaying || it.playWhenReady } == true ||
            _player?.let { it.isPlaying || it.playWhenReady } == true
        if (
            !com.android.purebilibili.feature.video.state.shouldHaltForeignPlaybackOnVideoEntry(
                incomingBvid = target,
                activeBvid = currentBvid,
                isPlaybackLikelyActive = likelyActive
            )
        ) {
            return
        }
        Logger.d(
            TAG,
            "🔇 haltForeignPlaybackForIncomingVideo: active=$currentBvid -> incoming=$target"
        )
        _externalPlayer?.let { player ->
            player.volume = 0f
            player.playWhenReady = false
            if (player.isPlaying) player.pause()
        }
        _player?.let { player ->
            player.volume = 0f
            player.playWhenReady = false
            if (player.isPlaying) player.pause()
        }
        isPlaying = false
    }

    internal fun canPrepareAudioNowPlayingForNavigationExit(expectedBvid: String?): Boolean {
        if (!isActive || player == null) return false
        if (!shouldHandleNavigationLeaveForBvid(expectedBvid, currentBvid)) return false
        return shouldActivateAudioBarOnVideoExit(
            barEnabled = SettingsManager.getAudioNowPlayingBarEnabledSync(context),
            hasVideoIdentity = !currentBvid.isNullOrBlank() && currentCid > 0L,
            isLive = isLiveMode,
            isMiniOrPip = isMiniMode || isSystemPipActive,
            isNavigatingToVideo = isNavigatingToVideo,
            // Explicit video-window settings take priority over the audio entry handoff.
            inAppMiniPlayerEnabled = getCurrentMode().supportsInAppMiniPlayer,
            stopPlaybackOnExit = SettingsManager.getStopPlaybackOnExitSync(context),
        )
    }

    /** Publish the current resume entry before exit cleanup, including stop-on-exit sessions. */
    fun prepareAudioNowPlayingForNavigationExit(expectedBvid: String? = null): Boolean {
        if (!canPrepareAudioNowPlayingForNavigationExit(expectedBvid)) return false
        val effectiveDurationMs = player?.duration?.takeIf { it > 0L } ?: duration
        PlaylistManager.adoptCurrentPlayback(
            PlaylistItem(
                bvid = currentBvid.orEmpty(),
                cid = currentCid,
                title = currentTitle,
                cover = currentCover,
                owner = currentOwner,
                duration = effectiveDurationMs.coerceAtLeast(0L) / 1000L,
            )
        )
        val keepAudioModeReturn = AudioNowPlayingSession.active.value &&
            AudioNowPlayingSession.preferAudioModeReturn.value
        AudioNowPlayingSession.markListening(preferAudioMode = keepAudioModeReturn)
        return true
    }

    fun markLeavingByNavigation(
        expectedBvid: String? = null,
        forceStop: Boolean = false,
        deferPlaybackStop: Boolean = false,
        audioNowPlayingPrepared: Boolean = false,
    ) {
        if (!shouldHandleNavigationLeaveForBvid(expectedBvid = expectedBvid, currentBvid = currentBvid)) {
            Logger.d(
                TAG,
                "⏭️ markLeavingByNavigation ignored: expected=$expectedBvid, current=$currentBvid"
            )
            return
        }
        // 小窗接管后仍是活跃播放会话，不能留下阻断后台播放与前台恢复的离开标记。
        if (isMiniMode && !forceStop) {
            isLeavingByNavigation = false
            return
        }
        // 返回提交、路由观察及详情销毁都可能到达这里。已停播的同一会话只清理一次。
        // 延后停播仍保有活跃会话，离场收尾可以继续执行。
        if (isLeavingByNavigation && !isActive && !forceStop) return
        if (!forceStop && !audioNowPlayingPrepared) {
            prepareAudioNowPlayingForNavigationExit(expectedBvid)
        }
        isLeavingByNavigation = true
        Logger.d(
            TAG,
            "🎯 markLeavingByNavigation: isLeavingByNavigation=true deferStop=$deferPlaybackStop"
        )
        
        //  [修复] 默认模式和画中画模式下，通过导航离开时应立即停止播放
        // 原因：ON_PAUSE 事件可能在此标志设置之前触发，导致音频继续播放
        // 画中画模式说明："切到桌面进入系统画中画"，返回主页时应停止
        // shared 返回 morph：deferPlaybackStop=true，等壳落位后再由 dispose 收尾。
        if (deferPlaybackStop && !forceStop) {
            Logger.d(TAG, "🎬 defer playback stop for shared return morph")
            return
        }
        val mode = getCurrentMode()
        val stopPlaybackOnExit = SettingsManager.getStopPlaybackOnExitSync(context)
        val keepForAudioNowPlaying = !forceStop &&
            shouldKeepPlaybackForAudioNowPlayingBar(
                sessionActive = AudioNowPlayingSession.active.value,
                barEnabled = SettingsManager.getAudioNowPlayingBarEnabledSync(context),
            )
        if (
            forceStop ||
            shouldClearPlaybackNotificationOnNavigationExit(
                mode = mode,
                stopPlaybackOnExit = stopPlaybackOnExit,
                keepForAudioNowPlaying = keepForAudioNowPlaying,
            )
        ) {
            // Keep the paused resume entry separately from playback ownership.
            if (forceStop || !keepForAudioNowPlaying) AudioNowPlayingSession.dismiss()
            if (remoteAudio.active || remoteTransferJob?.isActive == true) {
                playbackStopGeneration++
                remoteTransferJob?.cancel()
                remotePreferencesJob?.cancel()
                remoteAudio.close()
                _remoteSleepTimer.value = null
                remoteBackgroundOverride = null
            }
            isPlaying = false
            isMiniMode = false
            forcedMiniMode = false
            Logger.d(TAG, "🔇 ${mode.label}：通过导航离开，立即停止播放")
            // 停止所有播放器（外部和内部）
            cancelSmoothResumeFadeIn()
            bluetoothDisconnectRewindTracker.clear()
            _externalPlayer?.let { player ->
                player.volume = 0f
                player.playWhenReady = false
                player.pause()
            }
            _player?.let { player ->
                player.volume = 0f
                player.playWhenReady = false
                player.stop()
            }
            
            // 🔧 [修复] 标记非活跃状态，允许 VideoPlayerState.onDispose 正确释放资源
            // 解决音频泄漏问题：返回首页后音频仍继续播放
            resetBackgroundOptimizationState()
            isActive = false
            playbackServiceRequested = false
            cachedUiState = null
            _sleepTimer.value?.player?.let(::detachSleepTimerPlayer)
            // 详情页先销毁时会把播放器交给管理器，停播时需由管理器完成释放。
            val transferredPlayer = _externalPlayer?.takeIf { it === transferredDetailPlayer?.get() }
            if (transferredPlayer != null) transferredDetailPlayer = null
            _externalPlayer?.removeListener(playerListener)
            _externalPlayer = null
            releaseMediaSession()
            transferredPlayer?.let(::releaseDetachedPlayer)
            clearDetachedAudioTrackParameters()
            clearAudioModeTrackParameters()
            clearPlaybackNotificationArtifacts()
            Logger.d(TAG, "🔧 标记 isActive=false，清除外部播放器引用")
        }
    }
    
    /**
     * 判断小窗功能是否完全关闭
     * 🔄 [简化] 现在只有 OFF 和 SYSTEM_PIP，OFF 模式下返回 false（因为支持后台播放）
     */
    fun isMiniPlayerDisabled(): Boolean {
        // 两种模式都支持某种形式的后台播放，所以不再"完全关闭"
        return false
    }


    /**
     * 初始化播放器（如果尚未初始化）
     */
    fun ensurePlayer(): ExoPlayer {
        if (_player == null) {
            Logger.d(TAG) { "Creating new ExoPlayer instance" }
            
            val headers = mapOf(
                "Referer" to "https://www.bilibili.com",
                "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
            )
            val upstreamFactory = PlaybackHttpDataSourceFactory.create(
                headers = headers,
            )
            val cachedFactory: DataSource.Factory =
                PlaybackMediaCache.buildCachedDataSourceFactory(context, upstreamFactory)
            val dataSourceFactory: DataSource.Factory =
                androidx.media3.datasource.DefaultDataSource.Factory(context, cachedFactory)

            // 复用公共音频渲染工厂与播放默认策略，避免与主播放器配置分叉。
            val renderersFactory = com.android.purebilibili.core.player.createAppAudioRenderersFactory(context)
                .setExtensionRendererMode(
                    androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                )
                .withAppVideoDecoderPreference(context)
            _player = ExoPlayer.Builder(context)
                .setLoadControl(com.android.purebilibili.feature.video.state.createVideoLoadControl(context))
                .setRenderersFactory(renderersFactory)
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                .withDynamicScheduling()
                .applyAppPlaybackDefaults(context)
                .build().withAppVideoDecoderDiagnostics(context)
                .apply {
                    addListener(playerListener)
                    PlaybackFirstFrameTracker.observe(this)
                    //  [修复] 确保音量正常
                    volume = com.android.purebilibili.core.player.PlayerVolumeController
                        .preferredVolumeSync()
                    setPlaybackSpeed(SettingsManager.getPreferredPlaybackSpeedSync(context))
                    prepare()
                }
            
            // Every media entry targets the canonical UI host, never a launcher routing activity.
            val sessionIntent = resolveActivePlaybackLaunchIntent(context, currentBvid)
            val pendingIntent = PendingIntent.getActivity(
                context, 0, sessionIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            clearPendingMediaButtonPress()
            mediaSession = MediaSession.Builder(context, QueueAwareSessionPlayer(_player!!))
                .setSessionActivity(pendingIntent)
                .setCallback(mediaSessionCallback)  //  支持系统媒体控件
                .build()
            mediaSessionNavigationAvailability = resolveSessionNavigationAvailability()
        }
        return _player!!
    }


    /**
     * 开始播放新视频
     */
    fun startVideo(
        bvid: String,
        title: String,
        cover: String,
        owner: String,
        videoUrl: String,
        audioUrl: String?
    ) {
        Logger.d(TAG) { "startVideo: bvid=$bvid, title=$title" }
        
        ensurePlayer()
        
        // 如果是同一个视频，不重新加载
        if (currentBvid == bvid && _player?.isPlaying == true) {
            Logger.d(TAG) { "Same video already playing, skip reload" }
            return
        }

        currentBvid = bvid
        currentAudioMediaId = null
        currentTitle = title
        currentCover = cover
        currentOwner = owner
        isActive = true
        isMiniMode = false
        forcedMiniMode = false

        // 构建媒体源
        val headers = mapOf(
            "Referer" to "https://www.bilibili.com",
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
        )
        val upstreamFactory = PlaybackHttpDataSourceFactory.create(
            headers = headers,
        )
        val dataSourceFactory: DataSource.Factory =
            PlaybackMediaCache.buildCachedDataSourceFactory(context, upstreamFactory)

        val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(videoUrl))

        if (audioUrl != null) {
            val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(audioUrl))
            val mergedSource = MergingMediaSource(videoSource, audioSource)
            _player?.setMediaSource(mergedSource)
        } else {
            _player?.setMediaSource(videoSource)
        }

        //  [修复] 确保音量正常
        _player?.let {
            com.android.purebilibili.core.player.PlayerVolumeController.applyPreferredVolume(it)
        }
        _player?.prepare()
        _player?.playWhenReady = true
        requestForegroundServiceIfNeeded()

        // 更新媒体元数据
        updateMediaMetadata(title, owner, cover)
    }

    /**
     * Starts a standalone audio item on the manager-owned player. The player and
     * MediaSession outlive the screen that initiated playback.
     */
    fun startAudio(
        mediaId: String,
        title: String,
        cover: String,
        artist: String,
        audioUrl: String
    ): ExoPlayer {
        resetExternalPlayer()
        val audioPlayer = ensurePlayer()
        PlaylistManager.clearPlaylist()
        onNavigateNextCallback = null
        onNavigatePreviousCallback = null
        onHasNextNavigationCallback = null
        onHasPreviousNavigationCallback = null

        currentAudioMediaId = mediaId
        currentBvid = null
        currentCid = 0L
        currentAid = 0L
        currentTitle = title
        currentCover = cover
        currentOwner = artist
        isLiveMode = false
        currentRoomId = 0L
        currentLiveUname = ""
        liveRestoreFullscreen = false
        isActive = true
        isMiniMode = false
        forcedMiniMode = false
        isLeavingByNavigation = false
        requestForegroundServiceIfNeeded()

        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setDisplayTitle(title)
            .setIsPlayable(true)
            .apply {
                if (cover.isNotBlank()) {
                    setArtworkUri(Uri.parse(FormatUtils.fixImageUrl(cover)))
                }
            }
            .build()
        val mediaItem = MediaItem.Builder()
            .setMediaId(mediaId)
            .setUri(audioUrl)
            .setMediaMetadata(metadata)
            .build()

        audioPlayer.setMediaItem(mediaItem)
        PlayerVolumeController.applyPreferredVolume(audioPlayer)
        audioPlayer.prepare()
        audioPlayer.playWhenReady = true
        audioPlayer.play()
        updateMediaSession(audioPlayer)
        updateMediaMetadata(title, artist, cover)
        return audioPlayer
    }

    /** 返回列表前交接当前直播播放器；不重新请求播放地址或创建播放器。 */
    fun prepareLiveMiniPlayerOnExit(roomId: Long, enabled: Boolean): Boolean {
        val currentPlayer = player ?: return false
        if (!com.android.purebilibili.feature.live.shouldAutoEnterLiveMiniPlayer(
                enabled = enabled,
                isActive = isActive,
                isMatchingLiveRoom = isLiveMode && roomId > 0L && currentRoomId == roomId,
                playWhenReady = currentPlayer.playWhenReady,
                playbackState = currentPlayer.playbackState,
                stopPlaybackOnExit = SettingsManager.getStopPlaybackOnExitSync(context),
            )
        ) return false
        // 直播独立偏好允许应用内接管，不依赖普通视频选择的小窗模式。
        enterMiniMode(forced = true)
        return isMiniMode
    }

    /**
     * 进入小窗模式。
     * @param forced 显式小窗入口或独立直播偏好允许时跳过普通视频模式检查。
     */
    fun enterMiniMode(forced: Boolean = false) {
        val mode = getCurrentMode()
        Logger.d(TAG) { "📲 enterMiniMode called: isActive=$isActive, forced=$forced, mode=$mode" }
        
        // 非强制模式下，只有支持应用内小窗的模式才自动进入小窗
        if (!forced && !mode.supportsInAppMiniPlayer) {
            Logger.d(TAG) { "⚠️ Auto mini player only works in in-app mini modes, current mode=$mode" }
            return
        }
        
        if (!isActive) {
            Logger.w(TAG, "⚠️ Cannot enter mini mode: isActive is false!")
            return
        }
        val currentPlayer = player
        val shouldResumePlayback = currentPlayer?.let {
            shouldResumePlaybackOnMiniPlayerEntry(
                isPlaying = it.isPlaying,
                playWhenReady = it.playWhenReady,
                playbackState = it.playbackState
            )
        } == true
        Logger.d(TAG) { "📲 Entering mini mode for video: $currentTitle (forced=$forced)" }
        isLeavingByNavigation = false
        if (!isMiniMode) miniPlayerSessionId++
        isMiniMode = true
        if (forced) forcedMiniMode = true
        // Detail-session handoff may have muted the shared player; always restore for mini window.
        currentPlayer?.let(PlayerVolumeController::applyPreferredVolume)
        if (shouldResumePlayback && currentPlayer != null) {
            currentPlayer.playWhenReady = true
            currentPlayer.play()
            isPlaying = true
        }
        
        // 🔔 [修复] 进入小窗时更新媒体通知（系统控制中心显示）
        if (currentTitle.isNotEmpty()) {
            updateMediaMetadata(currentTitle, currentOwner, currentCover)
        }
    }

    //  [新增] 是否执行退出动画 (用于在点击新视频时瞬间消失，避免闪烁)
    var shouldAnimateExit by mutableStateOf(true)
        private set

    /**
     * 退出小窗模式（返回全屏详情页）
     * @param animate 是否执行退出动画
     */
    fun exitMiniMode(animate: Boolean = true) {
        Logger.d(TAG) { "Exiting mini mode, animate=$animate" }
        shouldAnimateExit = animate
        isMiniMode = false
        forcedMiniMode = false
    }

    /** Bind system media controls while the owning screen retains and releases this player. */
    internal fun beginPageOwnedPlayback(incomingPlayer: ExoPlayer, useManagedQueue: Boolean = true) {
        if (_externalPlayer === incomingPlayer) return
        AudioNowPlayingSession.dismiss()
        AudioNowPlayingSession.publishBarOverlayVisible(false)
        _externalPlayer?.let { old ->
            old.pause()
            clearExternalPlayerIfMatches(old)
        }
        dismiss()
        currentTitle = ""
        currentCover = ""
        currentOwner = ""
        currentAudioMediaId = null
        currentCid = 0L
        currentAid = 0L
        isLeavingByNavigation = false
        isActive = true
        pageOwnedSessionPlayer = incomingPlayer
        pageOwnedUsesManagedQueue = useManagedQueue
        pageOwnership.retain(incomingPlayer)
        incomingPlayer.setWakeMode(
            resolvePlaybackWakeMode(
                miniPlayerMode = getCurrentMode(),
                stopPlaybackOnExit = SettingsManager.getStopPlaybackOnExitSync(context),
                backgroundPlaybackEnabled = SettingsManager.getBackgroundPlaybackEnabledSync(context),
            )
        )
        replaceExternalPlayer(incomingPlayer)
        updateMediaSession(incomingPlayer)
    }

    internal fun endPageOwnedPlayback(expectedPlayer: ExoPlayer) {
        pageOwnership.release(expectedPlayer)
        if (pageOwnedSessionPlayer === expectedPlayer) pageOwnedSessionPlayer = null
        if (clearExternalPlayerIfMatches(expectedPlayer)) {
            PlayerBackgroundPlaybackSessions.clear(expectedPlayer)
            PlaylistManager.endPlaybackPreferenceSession()
            playbackStopGeneration++
            isPlaying = false
            isActive = false
            playbackServiceRequested = false
            clearPlaybackNotificationArtifacts()
        }
    }

    internal fun updatePagePlaybackMetadata(
        expectedPlayer: ExoPlayer,
        bvid: String,
        cid: Long,
        aid: Long,
        title: String,
        owner: String,
        coverUrl: String,
    ) {
        if (_externalPlayer !== expectedPlayer) return
        cancelSleepAfterCurrentForSwitch(expectedPlayer, bvid, cid)
        val identityChanged = currentBvid != bvid || (cid > 0L && currentCid != cid)
        currentBvid = bvid
        currentCid = cid
        currentAid = aid
        if (identityChanged) {
            if (cachedUiState?.info?.let { it.bvid != bvid || (cid > 0L && it.cid != cid) } == true) {
                cachedUiState = null
            }
            duration = expectedPlayer.duration.takeIf { it > 0L } ?: 0L
        }
        updateMediaMetadata(title, owner, coverUrl)
        if (expectedPlayer === pageOwnedSessionPlayer && expectedPlayer.playWhenReady &&
            !BackgroundManager.isInBackground
        ) {
            // 首条媒体准备时先启动服务，避免切到后台后还在等通知封面。
            requestForegroundServiceIfNeeded()
        }
    }

    fun dismiss() = dismiss(taskRemoved = false)

    internal fun dismissForTaskRemoval() {
        AudioNowPlayingSession.dismiss()
        AudioNowPlayingSession.publishBarOverlayVisible(false)
        dismiss(taskRemoved = true)
    }

    private fun dismiss(taskRemoved: Boolean) {
        if (taskRemoved) {
            clearSleepTimerCompletely()
        } else {
            _sleepTimer.value?.player?.let(::detachSleepTimerPlayer)
        }
        _remoteSleepTimer.value = null
        PlayerBackgroundPlaybackSessions.clear(_externalPlayer)
        PlayerBackgroundPlaybackSessions.clear(_player)
        remoteBackgroundOverride = null
        pendingBackgroundOverride = null
        PlaylistManager.endPlaybackPreferenceSession()
        playbackStopGeneration++
        remoteTransferJob?.cancel()
        remotePreferencesJob?.cancel()
        if (taskRemoved) {
            // 独立音频服务由自己的任务移除回调清理快照，避免提前销毁中断清理。
            remoteAudio.disconnect()
        } else {
            remoteAudio.close()
        }
        resetBackgroundOptimizationState()
        bluetoothDisconnectRewindTracker.clear()
        Logger.d(TAG) { "Dismissing mini player (isLiveMode=$isLiveMode)" }
        
        //  [修复] 先停止所有播放器的声音
        _externalPlayer?.let { 
            it.pause()
            it.stop()
            Logger.d(TAG) { "🔇 Stopped external player" }
        }
        val internalToRelease = _player
        internalToRelease?.let {
            it.pause()
            it.stop()
            Logger.d(TAG, "🔇 Stopped internal player")
        }
        
        isMiniMode = false
        forcedMiniMode = false
        isActive = false
        playbackServiceRequested = false
        lastForegroundStartAtMs = 0L
        isPlaying = false  //  [修复] 同步播放状态
        val playerToRelease = _externalPlayer
        _externalPlayer = null
        clearDetachedAudioTrackParameters()
        clearAudioModeTrackParameters()
        releaseMediaSession()
        if (playerToRelease != null && !pageOwnership.isRetained(playerToRelease)) {
            releaseDetachedPlayer(playerToRelease)
        }
        if (internalToRelease != null && !pageOwnership.isRetained(internalToRelease)) {
            _player = null
            internalToRelease.removeListener(playerListener)
            internalToRelease.release()
            Logger.d(TAG, "♻️ Released internal player on dismiss")
        }
        currentBvid = null
        cachedUiState = null  //  [修复] 清除缓存的 UI 状态
        isLiveMode = false  // 📺 清除直播模式
        currentRoomId = 0L
        currentLiveUname = ""
        liveRestoreFullscreen = false
        videoWidth = 0
        videoHeight = 0
        videoAspectRatio = 16f / 9f
        
        clearPlaybackNotificationArtifacts(stopServiceDirectly = taskRemoved)
    }

    private fun releaseMediaSession() {
        clearPendingMediaButtonPress()
        mediaSession?.release()
        mediaSession = null
        mediaSessionNavigationAvailability = null
        widgetUpdateJob?.cancel()
        widgetUpdateJob = scope.launch(Dispatchers.IO) {
            try {
                com.android.purebilibili.feature.widget.PlaybackWidgetProvider.requestUpdate(context)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(TAG, "Failed to request playback widget update", e)
            }
        }
    }

    private fun clearPendingMediaButtonPress() {
        pendingMediaButtonKeyCode = null
        pendingMediaButtonDownTime = null
    }

    private fun clearPlaybackNotificationArtifacts(stopServiceDirectly: Boolean = false) {
        serviceDestroyRestoreJob?.cancel()
        serviceDestroyRestoreJob = null
        consecutiveServiceDestroyRestores = 0
        serviceDestroyRestoreWindowStartMs = 0L
        lastForegroundStartAtMs = 0L
        videoPlaybackContinuation = null
        notificationMetadataJob?.cancel()
        notificationMetadataJob = null
        notificationThemeMetadata = null
        notificationThemeJob?.cancel()
        notificationThemeJob = null
        notificationThemeSettings = null
        notificationSuperIslandShareEnabled = false
        currentNotification = null
        cachedArtworkBitmap = null

        val cleanupGeneration = notificationCleanupGeneration.incrementAndGet()
        notificationCleanupJob?.cancel()
        notificationCleanupJob = null

        if (stopServiceDirectly) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(NOTIFICATION_ID)
            try {
                val serviceIntent = Intent(context, PlaybackService::class.java).apply {
                    action = PlaybackService.ACTION_STOP_FOREGROUND
                }
                context.stopService(serviceIntent)
            } catch (e: Exception) {
                Logger.e(TAG, "Failed to stop playback service", e)
            }
            return
        }

        // 退页/停播等非任务移除场景将通知取消与服务停止 Binder IPC 移至 IO，避免系统拥堵时阻塞主线程。
        notificationCleanupJob = scope.launch(Dispatchers.IO) {
            if (notificationCleanupGeneration.get() != cleanupGeneration || playbackServiceRequested) {
                return@launch
            }
            try {
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.cancel(NOTIFICATION_ID)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(TAG, "Failed to cancel playback notification", e)
            }
            if (notificationCleanupGeneration.get() != cleanupGeneration || playbackServiceRequested) {
                return@launch
            }
            try {
                val serviceIntent = Intent(context, PlaybackService::class.java).apply {
                    action = PlaybackService.ACTION_STOP_FOREGROUND
                }
                context.startService(serviceIntent)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e(TAG, "Failed to stop playback service", e)
            }
        }
    }



    private fun replaceExternalPlayer(incomingPlayer: ExoPlayer) {
        PlaybackFirstFrameTracker.observe(incomingPlayer)
        if (remoteAudio.active) {
            remotePreferencesJob?.cancel()
            remoteAudio.close()
        }
        if (player !== incomingPlayer) {
            resetBackgroundOptimizationState()
            bluetoothDisconnectRewindTracker.clear()
        }
        val previousPlayer = _externalPlayer
        if (previousPlayer != null && previousPlayer !== incomingPlayer) {
            clearDetachedAudioTrackParameters(previousPlayer)
            clearAudioModeTrackParameters(previousPlayer)
            detachSleepTimerPlayer(previousPlayer)
            previousPlayer.removeListener(playerListener)
            previousPlayer.pause()
            // Switching sessions must not invalidate a parent detail still on the back stack.
            // Once its page is disposed, the manager owns cleanup of the transferred player.
            if (!pageOwnership.isRetained(previousPlayer)) {
                previousPlayer.stop()
                previousPlayer.release()
            }
        }
        _externalPlayer = incomingPlayer
        attachSleepTimerPlayer(incomingPlayer)
        incomingPlayer.removeListener(playerListener)
        incomingPlayer.addListener(playerListener)
    }

    /**
     *  设置视频信息并关联外部播放器（用于小窗模式）
     * 这个方法不创建新播放器，而是使用 VideoDetailScreen 的播放器
     * @param fromLeft  是否从左边进入（用于小窗动画方向）
     */
    fun setVideoInfo(
        bvid: String,
        title: String,
        cover: String,
        owner: String,
        cid: Long,  //  [新增] cid 用于弹幕加载
        aid: Long = 0, // [新增] aid
        externalPlayer: ExoPlayer,
        fromLeft: Boolean = false  //  [新增] 入场方向
    ) {
        Logger.d(TAG, "更新小窗视频信息：bvid=$bvid, cid=$cid, aid=$aid, titleLen=${title.length}, fromLeft=$fromLeft")
        currentBvid = bvid
        currentAudioMediaId = null
        currentTitle = title
        currentCover = cover
        currentOwner = owner
        currentCid = cid  //  保存 cid
        currentAid = aid  //  保存 aid
        entryFromLeft = fromLeft  //  保存入场方向
        isLiveMode = false  // 📺 视频模式
        
        replaceExternalPlayer(externalPlayer)
        pendingBackgroundOverride?.takeIf { it.first == bvid }?.let { (_, value) ->
            PlayerBackgroundPlaybackSessions.forContent(externalPlayer, "video:$bvid").select(value)
        }
        pendingBackgroundOverride = null
        isActive = true
        isMiniMode = false
        forcedMiniMode = false
        // A visible detail reclaim ends the previous navigation handoff.
        isLeavingByNavigation = false

        // 🎯 [修复] 统一 MediaSession 管理：将外部播放器关联到全局 Session
        // 这样在 Activity 销毁后，后台服务仍能通过此 Session 控制播放
        updateMediaSession(externalPlayer)
        optimizeReplacementPlayerIfInBackground()
        requestForegroundServiceIfNeeded()
        
        // 同步播放状态
        isPlaying = resolveNotificationIsPlaying(
            playerIsPlaying = externalPlayer.isPlaying,
            cachedIsPlaying = isPlaying
        )
        duration = externalPlayer.duration.coerceAtLeast(0L)
        val vs = externalPlayer.videoSize
        if (vs.width > 0 && vs.height > 0) {
            videoWidth = vs.width
            videoHeight = vs.height
            videoAspectRatio = vs.width.toFloat() / vs.height.toFloat()
        }
    }
    
    /**
     * 📺 [新增] 设置直播信息并关联外部播放器（用于直播小窗模式）
     * 与 setVideoInfo 类似，但使用 roomId 标识直播间
     */
    fun setLiveInfo(
        roomId: Long,
        title: String,
        cover: String,
        uname: String,
        externalPlayer: ExoPlayer,
        fromLeft: Boolean = false
    ) {
        Logger.d(TAG, "📺 setLiveInfo: roomId=$roomId, title=$title, uname=$uname")
        val keepMiniMode = isMiniMode && isLiveMode && currentRoomId == roomId &&
            isPlayerManaged(externalPlayer)
        val roomChanged = !isLiveMode || currentRoomId != roomId
        if (roomChanged) {
            cachedArtworkBitmap = null
            currentCover = ""
        }
        currentRoomId = roomId
        currentTitle = title
        currentOwner = uname
        currentLiveUname = uname
        currentBvid = null  // 直播没有 bvid
        currentAudioMediaId = null
        currentCid = 0L
        currentAid = 0L
        isLiveMode = true
        entryFromLeft = fromLeft
        
        replaceExternalPlayer(externalPlayer)
        isActive = true
        isMiniMode = keepMiniMode

        updateMediaSession(externalPlayer)
        optimizeReplacementPlayerIfInBackground()
        requestForegroundServiceIfNeeded()
        isPlaying = resolveNotificationIsPlaying(
            playerIsPlaying = externalPlayer.isPlaying,
            cachedIsPlaying = isPlaying
        )
        duration = 0L  // 直播没有固定时长
        val vs = externalPlayer.videoSize
        if (vs.width > 0 && vs.height > 0) {
            videoWidth = vs.width
            videoHeight = vs.height
            videoAspectRatio = vs.width.toFloat() / vs.height.toFloat()
        }

        // 📺 直播也需要推送媒体元数据与前台通知，避免后台被系统快速回收。
        updateMediaMetadata(
            title = title.ifBlank { context.getString(com.android.purebilibili.R.string.w10b_live_now) },
            artist = uname.ifBlank { context.getString(com.android.purebilibili.R.string.w10b_live_short) },
            coverUrl = cover
        )
    }
    
    /**
     * 🎯 [新增] 更新 MediaSession 关联的播放器
     * 允许在内部播放器和外部播放器（Activity 提供）之间平滑切换
     */
    private fun updateMediaSession(newPlayer: Player) {
        val navigationAvailability = resolveSessionNavigationAvailability()
        if (
            shouldRebindMediaSessionPlayer(mediaSession?.player, newPlayer) ||
            mediaSessionNavigationAvailability != navigationAvailability
        ) {
            clearPendingMediaButtonPress()
            Logger.d(
                TAG,
                "🎯 Updating MediaSession player: ${mediaSession?.player.hashCode()} -> ${newPlayer.hashCode()}, navigation=$navigationAvailability"
            )
            
            // 如果已经存在 session，先释放旧的
            mediaSession?.release()
            
            // 构建新的 Session
            val sessionActivityPendingIntent = PendingIntent.getActivity(
                context, 0,
                resolveActivePlaybackLaunchIntent(context, currentBvid),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            
            val sessionId = "bilipai_shared_session" // 使用固定 ID 保持一致性
            mediaSession = MediaSession.Builder(context, QueueAwareSessionPlayer(newPlayer))
                .setId(sessionId)
                .setSessionActivity(sessionActivityPendingIntent)
                .setCallback(mediaSessionCallback)
                .build()
            mediaSessionNavigationAvailability = navigationAvailability
            onNotificationRefreshRequested?.invoke()

            Logger.d(TAG, "✅ MediaSession updated and bound to new player")
        }
    }
    
    /**
     *  设置小窗入场方向
     */
    fun setEntryDirection(fromLeft: Boolean) {
        entryFromLeft = fromLeft
        Logger.d(TAG, "setEntryDirection: fromLeft=$fromLeft")
    }

    /**
     * 暂停/播放切换
     */
    fun togglePlayPause(): Boolean {
        if (!remoteAudio.active && player == null) return false
        performMediaControl(MediaControlType.PLAY_PAUSE)
        return true
    }

    /** 是否正在由独立后台音频进程接管播放（纯听模式后台播放）。 */
    internal val isRemoteAudioActive: Boolean
        get() = remoteAudio.active

    internal fun needsPlaybackConnections(): Boolean {
        if (shouldKeepPlaybackForPipTransition() || isRemoteAudioActive) return true
        val current = player ?: return false
        return current.isPlaying || isPlayerStartingPlayback(current.playWhenReady, current.playbackState)
    }

    /** 当前活跃的 Media3 Player 句柄：优先返回后台纯听进程的远程控制器，否则返回本进程 ExoPlayer。 */
    internal val activeMediaPlayer: Player?
        get() = if (remoteAudio.active) remoteAudio.controller else player

    /** Explicit pause also clears playback intent while the player is buffering. */
    fun pausePlayback(): Boolean {
        if (!remoteAudio.active && player == null) return false
        performMediaControl(MediaControlType.PAUSE)
        return true
    }

    private fun seekByBluetoothStep(target: Player, deltaMs: Long) {
        if (!target.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM) ||
            !target.isCurrentMediaItemSeekable
        ) return
        val current = target.currentPosition.coerceAtLeast(0L)
        val duration = target.duration
        val destination = if (duration > 0L) {
            (current + deltaMs).coerceIn(0L, duration)
        } else {
            (current + deltaMs).coerceAtLeast(0L)
        }
        target.seekTo(destination)
    }

    internal fun performMediaControl(
        controlType: MediaControlType,
        fromHardwareMediaButton: Boolean = false,
    ) {
        if (remoteAudio.active) {
            remoteAudio.controller?.let { remote ->
                when (controlType) {
                    MediaControlType.PLAY -> remote.play()
                    MediaControlType.PAUSE -> remote.pause()
                    MediaControlType.PLAY_PAUSE -> if (remote.playWhenReady) remote.pause() else remote.play()
                    MediaControlType.NEXT,
                    MediaControlType.PREVIOUS -> {
                        val isNext = controlType == MediaControlType.NEXT
                        val navAction = if (fromHardwareMediaButton) {
                            com.android.purebilibili.core.player.audio.resolveBluetoothNavigationAction(
                                isNext = isNext,
                                behavior = bluetoothMediaButtonBehavior,
                                hasQueueNavigation = if (isNext) remote.hasNextMediaItem() else remote.hasPreviousMediaItem(),
                                isLiveMode = false,
                            )
                        } else if (isNext) {
                            com.android.purebilibili.core.player.audio.BluetoothNavigationAction.NEXT_ITEM
                        } else {
                            com.android.purebilibili.core.player.audio.BluetoothNavigationAction.PREVIOUS_ITEM
                        }
                        when (navAction) {
                            com.android.purebilibili.core.player.audio.BluetoothNavigationAction.NEXT_ITEM -> remote.seekToNextMediaItem()
                            com.android.purebilibili.core.player.audio.BluetoothNavigationAction.PREVIOUS_ITEM -> remote.seekToPreviousMediaItem()
                            com.android.purebilibili.core.player.audio.BluetoothNavigationAction.SEEK_FORWARD_15S ->
                                seekByBluetoothStep(remote, com.android.purebilibili.core.player.audio.BLUETOOTH_MEDIA_SEEK_STEP_MS)
                            com.android.purebilibili.core.player.audio.BluetoothNavigationAction.SEEK_BACKWARD_15S ->
                                seekByBluetoothStep(remote, -com.android.purebilibili.core.player.audio.BLUETOOTH_MEDIA_SEEK_STEP_MS)
                        }
                    }
                }
            }
            return
        }
        when (controlType) {
            MediaControlType.PREVIOUS,
            MediaControlType.NEXT -> {
                val isNext = controlType == MediaControlType.NEXT
                val navAction = if (fromHardwareMediaButton) {
                    com.android.purebilibili.core.player.audio.resolveBluetoothNavigationAction(
                        isNext = isNext,
                        behavior = bluetoothMediaButtonBehavior,
                        hasQueueNavigation = canNavigatePlaybackQueue(isNext),
                        isLiveMode = isLiveMode,
                    )
                } else if (isNext) {
                    com.android.purebilibili.core.player.audio.BluetoothNavigationAction.NEXT_ITEM
                } else {
                    com.android.purebilibili.core.player.audio.BluetoothNavigationAction.PREVIOUS_ITEM
                }
                when (navAction) {
                    com.android.purebilibili.core.player.audio.BluetoothNavigationAction.NEXT_ITEM -> playNext()
                    com.android.purebilibili.core.player.audio.BluetoothNavigationAction.PREVIOUS_ITEM -> playPrevious()
                    com.android.purebilibili.core.player.audio.BluetoothNavigationAction.SEEK_FORWARD_15S ->
                        player?.let { seekByBluetoothStep(it, com.android.purebilibili.core.player.audio.BLUETOOTH_MEDIA_SEEK_STEP_MS) }
                    com.android.purebilibili.core.player.audio.BluetoothNavigationAction.SEEK_BACKWARD_15S ->
                        player?.let { seekByBluetoothStep(it, -com.android.purebilibili.core.player.audio.BLUETOOTH_MEDIA_SEEK_STEP_MS) }
                }
            }
            MediaControlType.PLAY,
            MediaControlType.PAUSE,
            MediaControlType.PLAY_PAUSE -> player?.let { currentPlayer ->
                val previousIsPlaying = currentPlayer.isPlaying
                val willPlay = when (controlType) {
                    MediaControlType.PLAY -> true
                    MediaControlType.PAUSE -> false
                    MediaControlType.PLAY_PAUSE -> !previousIsPlaying
                    else -> false
                }
                if (willPlay && !currentPlayer.playWhenReady) {
                    PlayerVolumeController.applyPreferredVolume(currentPlayer)
                }
                if (applyPlaybackMediaControlToPlayer(currentPlayer, controlType)) {
                    isPlaying = resolvePlayingStateAfterMediaControl(
                        controlType = controlType,
                        playerIsPlaying = previousIsPlaying
                    )
                    if (shouldRefreshNotificationOnPlaybackStateChange(isActive = isActive, title = currentTitle)) {
                        pushNotification(currentTitle, currentOwner, bitmap = null, playbackStateOnly = true)
                    }
                }
            }
        }
    }

    private fun hasDirectBackgroundPlaybackContext(): Boolean {
        return player != null
    }

    private fun resolveSessionNavigationAvailability(): QueueNavigationAvailability {
        val playlist = PlaylistManager.playlist.value
        if (!usesManagedQueue || !shouldUseStandardQueueNavigation(playlist, isLiveMode)) {
            return QueueNavigationAvailability(hasNext = false, hasPrevious = false)
        }
        val hasNext = onHasNextNavigationCallback?.invoke()
            ?: (shouldEnableQueueNavigation(playlist.size) && PlaylistManager.hasNext())
        val hasPrevious = onHasPreviousNavigationCallback?.invoke()
            ?: (shouldEnableQueueNavigation(playlist.size) && PlaylistManager.hasPrevious())
        return QueueNavigationAvailability(
            hasNext = hasNext,
            hasPrevious = hasPrevious
        )
    }

    private fun canNavigatePlaybackQueue(isNext: Boolean): Boolean {
        if (!usesManagedQueue) return false
        val callback = if (isNext) onHasNextNavigationCallback else onHasPreviousNavigationCallback
        return callback?.invoke() ?: if (isNext) PlaylistManager.hasNext() else PlaylistManager.hasPrevious()
    }

    private fun restorePlaylistIndexIfNeeded(index: Int) {
        if (index >= 0) {
            PlaylistManager.playAt(index)
        }
    }

    private fun playVideoDirectlyFromPlaylistItem(
        item: PlaylistItem,
        rollbackIndex: Int
    ): Boolean {
        val currentPlayer = player ?: return false
        val timerVersionAtLoadStart = PlayerBackgroundPlaybackSessions.timerPauseVersion(currentPlayer)
        backgroundSkipJob?.cancel()
        backgroundSkipJob = scope.launch {
            backgroundPlaybackUseCase.attachPlayer(currentPlayer)
            if (item.isLocalAudio) {
                val resolvedTrack = com.android.purebilibili.feature.audio.local.LocalAudioRepository
                    .getTrackById(context, item.bvid)
                val localUri = item.localAudioUri?.takeIf { it.isNotBlank() }
                    ?: resolvedTrack?.contentUri
                val readable = !localUri.isNullOrBlank() &&
                    com.android.purebilibili.feature.audio.local.LocalAudioRepository
                        .isUriReadable(context, localUri)
                if (!readable || localUri.isNullOrBlank()) {
                    restorePlaylistIndexIfNeeded(rollbackIndex)
                    Logger.w(TAG, "⚠️ direct background local skip failed: ${item.bvid}")
                    return@launch
                }
                expireSleepCountdownIfDue()
                cancelSleepAfterCurrentForSwitch(currentPlayer, item.bvid, 0L)
                val startPlayback =
                    timerVersionAtLoadStart == PlayerBackgroundPlaybackSessions.timerPauseVersion(currentPlayer)
                PlayerHistorySessions.forPlayer(currentPlayer).bindMedia(item.bvid, 0L)
                backgroundPlaybackUseCase.playVideo(
                    url = localUri,
                    seekTo = 0L,
                    playWhenReady = startPlayback,
                )
                currentBvid = item.bvid
                currentCid = 0L
                currentAid = 0L
                currentTitle = item.title.ifBlank { resolvedTrack?.title.orEmpty() }
                currentOwner = item.owner.ifBlank { resolvedTrack?.artist.orEmpty() }
                currentCover = item.cover.ifBlank { resolvedTrack?.displayCoverModel.orEmpty() }
                cachedUiState = null
                isActive = true
                isLiveMode = false
                currentRoomId = 0L
                currentLiveUname = ""
                liveRestoreFullscreen = false
                duration = (resolvedTrack?.durationMs ?: (item.duration * 1_000L)).coerceAtLeast(0L)
                isPlaying = startPlayback
                updateMediaMetadata(currentTitle, currentOwner, currentCover)
                Logger.d(TAG, "🎵 direct background local skip: $currentTitle")
                return@launch
            }
            val isLoggedIn = VideoRepository.isPlaybackLoggedIn()
            val storedQuality = NetworkUtils.getDefaultQualityId(context)
            val autoHighestEnabled = SettingsManager.getAutoHighestQualitySync(context)
            val effectiveVip = VideoRepository.refreshVipStatusForPreferredQualityIfNeeded(
                isLoggedIn = isLoggedIn,
                cachedIsVip = VideoRepository.isPlaybackVip(),
                storedQuality = storedQuality,
                autoHighestEnabled = autoHighestEnabled
            )
            val defaultQuality = com.android.purebilibili.core.util.resolvePlaybackDefaultQualityId(
                storedQuality = storedQuality,
                autoHighestEnabled = autoHighestEnabled,
                isLoggedIn = isLoggedIn,
                isVip = effectiveVip
            )
            val audioQualityPreference = PlayerSettingsStore.getCachedLastSelectedAudioQuality(context)
            val videoCodecPreference = SettingsManager.getVideoCodecSync(context)
            val videoSecondCodecPreference = SettingsManager.getVideoSecondCodecSync(context)

            when (
                val loadResult = backgroundPlaybackUseCase.loadVideo(
                    bvid = item.bvid,
                    defaultQuality = defaultQuality,
                    audioQualityPreference = audioQualityPreference,
                    videoCodecPreference = videoCodecPreference,
                    videoSecondCodecPreference = videoSecondCodecPreference,
                    playWhenReady = true,
                    isHdrSupportedOverride = MediaUtils.isHdrSupported(context),
                    isDolbyVisionSupportedOverride = MediaUtils.isDolbyVisionSupported(context),
                    playbackSpeedOverride = currentPlayer.playbackParameters.speed,
                )
            ) {
                is VideoLoadResult.Success -> {
                    expireSleepCountdownIfDue()
                    cancelSleepAfterCurrentForSwitch(currentPlayer, loadResult.info.bvid, loadResult.info.cid)
                    val startPlayback =
                        timerVersionAtLoadStart == PlayerBackgroundPlaybackSessions.timerPauseVersion(currentPlayer)
                    // Queue navigation can outlive every detail ViewModel. Bind before preparing
                    // the next source so its real playback is recorded under its own identity.
                    PlayerHistorySessions.forPlayer(currentPlayer).bindMedia(
                        loadResult.info.bvid,
                        loadResult.info.cid,
                    )
                    if (loadResult.audioUrl != null) {
                        backgroundPlaybackUseCase.playDashVideo(
                            videoUrl = loadResult.playUrl,
                            audioUrl = loadResult.audioUrl,
                            seekTo = 0L,
                            playWhenReady = startPlayback
                        )
                    } else {
                        backgroundPlaybackUseCase.playVideo(
                            url = loadResult.playUrl,
                            seekTo = 0L,
                            playWhenReady = startPlayback
                        )
                    }
                    currentBvid = loadResult.info.bvid
                    currentCid = loadResult.info.cid
                    currentAid = loadResult.info.aid
                    currentTitle = loadResult.info.title.ifBlank { item.title }
                    currentOwner = loadResult.info.owner.name.ifBlank { item.owner }
                    currentCover = resolveEffectiveNotificationCoverUrl(
                        incomingCoverUrl = loadResult.info.pic,
                        cachedCoverUrl = item.cover
                    )
                    cachedUiState = null
                    isActive = true
                    isLiveMode = false
                    currentRoomId = 0L
                    currentLiveUname = ""
                    liveRestoreFullscreen = false
                    duration = loadResult.duration.coerceAtLeast(0L)
                    isPlaying = startPlayback
                    updateMediaMetadata(currentTitle, currentOwner, currentCover)
                    Logger.d(TAG, "🎵 direct background skip: ${currentTitle}")
                }
                is VideoLoadResult.Error -> {
                    restorePlaylistIndexIfNeeded(rollbackIndex)
                    Logger.w(TAG, "⚠️ direct background skip failed: ${item.bvid}, error=${loadResult.error}")
                }
            }
        }
        return true
    }

    /**
     * Seek 到指定位置
     */
    fun seekTo(position: Long) {
        if (remoteAudio.active) remoteAudio.controller?.seekTo(position) else player?.seekTo(position)
    }
    
    // ==========  [新增] 播放列表控制 ==========
    
    /**
     *  播放下一曲
     */
    fun playNext(): Boolean {
        if (!usesManagedQueue) return false
        if (remoteAudio.active) {
            remoteAudio.controller?.seekToNextMediaItem()
            return true
        }
        onNavigateNextCallback?.let { navigate ->
            if (navigate()) {
                Logger.d(TAG, "🎵 navigation callback handled next request")
                return true
            }
        }
        val previousIndex = PlaylistManager.currentIndex.value
        val nextItem = PlaylistManager.playNext()
        if (nextItem?.isBangumi == true) {
            return when (
                resolvePlaylistSkipExecutionMode(
                    item = nextItem,
                    callbackAvailable = onPlayNextBangumiCallback != null,
                    hasDirectPlaybackContext = false
                )
            ) {
                PlaylistSkipExecutionMode.CALLBACK -> {
                    val handled = dispatchBangumiNavigation(nextItem, onPlayNextBangumiCallback)
                    if (!handled) {
                        restorePlaylistIndexIfNeeded(previousIndex)
                        Logger.w(TAG, "⚠️ playNext bangumi ignored: callback/context missing")
                    }
                    handled
                }
                PlaylistSkipExecutionMode.DIRECT_BACKGROUND,
                PlaylistSkipExecutionMode.NONE -> {
                    restorePlaylistIndexIfNeeded(previousIndex)
                    Logger.w(TAG, "⚠️ playNext bangumi ignored: callback/context missing")
                    false
                }
            }
        }
        return when (
            resolvePlaylistSkipExecutionMode(
                item = nextItem,
                callbackAvailable = false,
                hasDirectPlaybackContext = hasDirectBackgroundPlaybackContext()
            )
        ) {
            PlaylistSkipExecutionMode.CALLBACK -> false
            PlaylistSkipExecutionMode.DIRECT_BACKGROUND -> {
                val handled = nextItem?.let { playVideoDirectlyFromPlaylistItem(it, previousIndex) } ?: false
                if (handled) {
                    Logger.d(TAG, "🎵 直切下一曲: ${nextItem.title}")
                } else {
                    restorePlaylistIndexIfNeeded(previousIndex)
                    Logger.w(TAG, "⚠️ playNext ignored: direct playback context missing")
                }
                handled
            }
            PlaylistSkipExecutionMode.NONE -> {
                restorePlaylistIndexIfNeeded(previousIndex)
                Logger.w(TAG, "⚠️ playNext ignored: no callback bound")
                false
            }
        }
    }
    
    /**
     *  播放上一曲
     */
    fun playPrevious(): Boolean {
        if (!usesManagedQueue) return false
        if (remoteAudio.active) {
            remoteAudio.controller?.seekToPreviousMediaItem()
            return true
        }
        onNavigatePreviousCallback?.let { navigate ->
            if (navigate()) {
                Logger.d(TAG, "🎵 navigation callback handled previous request")
                return true
            }
        }
        val previousIndex = PlaylistManager.currentIndex.value
        val prevItem = PlaylistManager.playPrevious()
        if (prevItem?.isBangumi == true) {
            return when (
                resolvePlaylistSkipExecutionMode(
                    item = prevItem,
                    callbackAvailable = onPlayPreviousBangumiCallback != null,
                    hasDirectPlaybackContext = false
                )
            ) {
                PlaylistSkipExecutionMode.CALLBACK -> {
                    val handled = dispatchBangumiNavigation(prevItem, onPlayPreviousBangumiCallback)
                    if (!handled) {
                        restorePlaylistIndexIfNeeded(previousIndex)
                        Logger.w(TAG, "⚠️ playPrevious bangumi ignored: callback/context missing")
                    }
                    handled
                }
                PlaylistSkipExecutionMode.DIRECT_BACKGROUND,
                PlaylistSkipExecutionMode.NONE -> {
                    restorePlaylistIndexIfNeeded(previousIndex)
                    Logger.w(TAG, "⚠️ playPrevious bangumi ignored: callback/context missing")
                    false
                }
            }
        }
        return when (
            resolvePlaylistSkipExecutionMode(
                item = prevItem,
                callbackAvailable = false,
                hasDirectPlaybackContext = hasDirectBackgroundPlaybackContext()
            )
        ) {
            PlaylistSkipExecutionMode.CALLBACK -> false
            PlaylistSkipExecutionMode.DIRECT_BACKGROUND -> {
                val handled = prevItem?.let { playVideoDirectlyFromPlaylistItem(it, previousIndex) } ?: false
                if (handled) {
                    Logger.d(TAG, "🎵 直切上一曲: ${prevItem.title}")
                } else {
                    restorePlaylistIndexIfNeeded(previousIndex)
                    Logger.w(TAG, "⚠️ playPrevious ignored: direct playback context missing")
                }
                handled
            }
            PlaylistSkipExecutionMode.NONE -> {
                restorePlaylistIndexIfNeeded(previousIndex)
                Logger.w(TAG, "⚠️ playPrevious ignored: no callback bound")
                false
            }
        }
    }

    /**
     *  切换播放模式
     */
    fun togglePlayMode(): PlayMode = PlaylistManager.togglePlayMode()

    /**
     *  获取当前播放模式
     */
    fun getPlayMode(): PlayMode = PlaylistManager.playMode.value
    
    // 回调函数（由 VideoPlaybackViewModel 设置）
    var onNavigateNextCallback: (() -> Boolean)? = null
    var onNavigatePreviousCallback: (() -> Boolean)? = null
    var onHasNextNavigationCallback: (() -> Boolean)? = null
    var onHasPreviousNavigationCallback: (() -> Boolean)? = null
    var onPlayNextBangumiCallback: ((PlaylistItem) -> Unit)? = null
    var onPlayPreviousBangumiCallback: ((PlaylistItem) -> Unit)? = null


    /**
     * 释放所有资源
     */
    fun release() {
        Logger.d(TAG, "Releasing all resources")
        dismiss()
        if (mediaControlReceiverRegistered) {
            runCatching { context.unregisterReceiver(mediaControlReceiver) }
                .onFailure { Logger.w(TAG, "Failed to unregister media control receiver: ${it.message}") }
            mediaControlReceiverRegistered = false
        }
        if (backgroundListenerRegistered) {
            com.android.purebilibili.core.lifecycle.BackgroundManager.removeListener(this)
            backgroundListenerRegistered = false
        }
        _player?.removeListener(playerListener)
        _player?.release()
        _player = null
        // 音频输出入口释放时按会话所有权清理律动，不清空其他仍在播放的会话。
        scope.cancel()
        INSTANCE = null
    }

    /** 主线程采样；独立音频进程有自己的保存入口，不从过期的本地播放器取断点。 */
    internal fun captureForMemoryTermination(): com.android.purebilibili.core.store.AudioPlaybackCheckpoint? {
        if (remoteAudio.active || isLiveMode) return null
        val local = player ?: return null
        val bvid = currentBvid ?: return null
        if (currentCid <= 0L || local.currentMediaItem == null || local.playbackState == Player.STATE_IDLE) return null
        return com.android.purebilibili.core.store.AudioPlaybackCheckpoint(
            accountMid = NetworkModule.playbackAccount()?.mid ?: TokenManager.midCache ?: 0L,
            bvid = bvid,
            cid = currentCid,
            positionMs = if (local.playbackState == Player.STATE_ENDED) 0L else local.currentPosition.coerceAtLeast(0L),
        )
    }

    // --- 播放器监听器 ---
    private var libraryCheckpointJob: Job? = null

    private fun publishSystemMediaState() {
        if (remoteAudio.active) return
        val local = player ?: return
        val bvid = currentBvid ?: return
        if (isLiveMode || currentCid <= 0L || local.currentMediaItem == null) return
        com.android.purebilibili.feature.widget.PlaybackWidgetProvider.publish(context,
            mediaSession?.player ?: local, currentTitle, bvid)
        if (NetworkModule.playbackAccount() != null) return
        val all = PlaylistManager.playlist.value
        val selected = all.indexOfFirst { it.bvid == bvid && (it.cid == currentCid || it.cid == 0L) }
        val queue = if (selected >= 0) {
            val start = (selected - 64).coerceAtLeast(0)
            all.drop(start).take(128).filterNot { it.isBangumi }
        } else listOf(PlaylistItem(bvid, currentCid, currentTitle, currentCover, currentOwner))
        val index = queue.indexOfFirst { it.bvid == bvid && (it.cid == currentCid || it.cid == 0L) }
        if (index < 0) return
        val request = com.android.purebilibili.feature.audio.player.BackgroundAudioSnapshot(
            queue = queue.toMutableList().also { it[index] = it[index].copy(cid = currentCid) },
            index = index, positionMs = local.currentPosition.coerceAtLeast(0L), playing = false,
            speed = local.playbackParameters.speed, accountMid = TokenManager.midCache,
            playMode = PlaylistManager.savedTransport.value.playMode,
            shuffle = PlaylistManager.savedTransport.value.shuffleEnabled,
            audioQuality = cachedUiState?.selectedAudioQuality ?: -1,
            preferredAudioQuality = cachedUiState?.let { it.preferredAudioQuality ?: it.requestedAudioQuality },
            audioLanguage = cachedUiState?.currentAudioLang,
            reportHistory = !SettingsManager.isPrivacyModeEnabledSync(context),
        )
        libraryCheckpointJob?.cancel()
        libraryCheckpointJob = scope.launch {
            try {
                com.android.purebilibili.core.store.MultiProcessPreferences.get(context, "background_audio").edit {
                    it[androidx.datastore.preferences.core.stringPreferencesKey("library_snapshot")] =
                        com.android.purebilibili.feature.audio.player.backgroundAudioJson.encodeToString(
                            com.android.purebilibili.feature.audio.player.BackgroundAudioSnapshot.serializer(), request)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { Logger.w(TAG, "System playback checkpoint failed", error) }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_MEDIA_METADATA_CHANGED,
                    Player.EVENT_PLAY_WHEN_READY_CHANGED, Player.EVENT_AVAILABLE_COMMANDS_CHANGED,
                    Player.EVENT_POSITION_DISCONTINUITY)) publishSystemMediaState()
        }
        override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
            if (remoteAudio.active) return
            player?.let(::syncAudioOffloadForVideoDisabledPlayer)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            bluetoothDisconnectRewindTracker.clear()
            cancelSmoothResumeFadeIn()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (remoteAudio.active) return
            val currentPlayer = player ?: return
            val now = SystemClock.elapsedRealtime()
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                !currentPlayer.playWhenReady
            ) {
                // Portrait preloading can pause at a media boundary while the player is still READY.
                scheduleEndedPlaybackCleanup(currentPlayer, pausedAtBoundary = true)
            }
            if (!playWhenReady) cancelSmoothResumeFadeIn()
            currentPlayer.currentMediaItem?.takeUnless { isLiveMode }?.let { item ->
                if (!playWhenReady && bluetoothDisconnectRewindEnabled &&
                    reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
                ) {
                    bluetoothDisconnectRewindTracker.onNoisyPause(currentPlayer, item, now)
                } else if (playWhenReady &&
                    bluetoothDisconnectRewindTracker.consumeIfWithinWindow(currentPlayer, item, now) &&
                    bluetoothDisconnectRewindEnabled
                ) {
                    if (currentPlayer.isCurrentMediaItemSeekable) {
                        com.android.purebilibili.core.player.audio.resolveDisconnectRewindPositionMs(
                            currentPlayer.currentPosition, isLiveMode = false,
                        )?.let(currentPlayer::seekTo)
                    }
                    triggerSmoothResumeFadeIn(currentPlayer)
                }
            }
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST ||
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY ||
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS ||
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE
            ) {
                onBackgroundPlayWhenReadyChanged(playWhenReady)
                if (!playWhenReady) releasePausedDetachedDetailBuffers()
            }
        }

        override fun onIsPlayingChanged(playing: Boolean) {
            if (remoteAudio.active) return
            isPlaying = playing
            Logger.d(TAG, "isPlaying changed: $playing")
            if (!shouldRefreshNotificationOnPlaybackStateChange(isActive = isActive, title = currentTitle)) {
                return
            }

            val notificationPlayer = player
            val titleSnapshot = currentTitle
            val ownerSnapshot = currentOwner
            val coverSnapshot = currentCover
            val artworkMissing = cachedArtworkBitmap == null && coverSnapshot.isNotBlank()

            // 先同步推送首条标准 MediaStyle 通知，避免首秒封面下载延迟导致退桌面错过媒体胶囊动画落点
            pushNotification(titleSnapshot, ownerSnapshot, bitmap = null, playbackStateOnly = true)

            if (artworkMissing) {
                scope.launch(Dispatchers.IO) {
                    val bitmap = loadBitmap(coverSnapshot)
                    if (bitmap != null) {
                        launch(Dispatchers.Main) {
                            if (player === notificationPlayer && currentTitle == titleSnapshot &&
                                currentOwner == ownerSnapshot && currentCover == coverSnapshot
                            ) {
                                pushNotification(titleSnapshot, ownerSnapshot, bitmap)
                            }
                        }
                    }
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_READY -> {
                    duration = player?.duration ?: 0L
                    Logger.d(TAG, "Player ready, duration=$duration")
                }
                Player.STATE_ENDED -> {
                    val target = player ?: return
                    val handler = offlinePlaybackEndHandler?.takeIf { it.first === target }?.second
                    if (handler != null || !pageOwnership.isRetained(target)) {
                        finishSleepAfterCurrent(target, currentBvid, currentCid)
                    }
                    if (handler == null) {
                        scheduleEndedPlaybackCleanup(target)
                    } else if (!handler()) {
                        finishEndedPlayback()
                    }
                }
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                videoWidth = videoSize.width
                videoHeight = videoSize.height
                videoAspectRatio = videoSize.width.toFloat() / videoSize.height.toFloat()
                Logger.d(TAG, "📐 onVideoSizeChanged: ${videoSize.width}x${videoSize.height}, aspect=$videoAspectRatio")
            }
        }
    }

    /**
     * 更新媒体元数据和通知
     */
    fun updateMediaMetadata(title: String, artist: String, coverUrl: String) {
        val currentPlayer = player ?: return
        val navigationAvailability = resolveSessionNavigationAvailability()
        if (
            shouldRebindMediaSessionPlayer(mediaSession?.player, currentPlayer) ||
            mediaSessionNavigationAvailability != navigationAvailability
        ) {
            updateMediaSession(currentPlayer)
        }
        val previousCoverUrl = currentCover
        val effectiveCoverUrl = resolveEffectiveNotificationCoverUrl(
            incomingCoverUrl = coverUrl,
            cachedCoverUrl = currentCover
        )
        currentTitle = title
        currentOwner = artist
        val coverChanged = previousCoverUrl != effectiveCoverUrl
        if (effectiveCoverUrl.isNotBlank()) {
            currentCover = effectiveCoverUrl
        }
        if (coverChanged && effectiveCoverUrl.isNotBlank()) {
            cachedArtworkBitmap = null
        }
        isPlaying = resolveNotificationIsPlaying(
            playerIsPlaying = currentPlayer.isPlaying,
            cachedIsPlaying = isPlaying
        )
        val currentItem = currentPlayer.currentMediaItem ?: return

        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setDisplayTitle(title)
            .setIsPlayable(true)
        if (effectiveCoverUrl.isNotBlank()) {
            metadataBuilder.setArtworkUri(Uri.parse(FormatUtils.fixImageUrl(effectiveCoverUrl)))
        }
        val metadata = metadataBuilder.build()

        // 播放/暂停仍刷新通知；媒体内容未变化时不再触发整条媒体项替换链路。
        if (currentItem.mediaMetadata != metadata) {
            val newItem = currentItem.buildUpon().setMediaMetadata(metadata).build()
            currentPlayer.replaceMediaItem(currentPlayer.currentMediaItemIndex, newItem)
        }

        // 先同步推送首条标准 MediaStyle 通知（带缓存大图或无图），避免切后台时被异步封面下载阻塞
        val shouldReloadArtwork = effectiveCoverUrl.isNotBlank() &&
            (cachedArtworkBitmap == null || coverChanged)
        pushNotification(title, artist, bitmap = null)
        notificationMetadataJob?.cancel()
        if (shouldReloadArtwork) {
            val expectedPlayer = currentPlayer
            val expectedTitle = title
            val expectedArtist = artist
            val expectedCoverUrl = effectiveCoverUrl
            notificationMetadataJob = scope.launch(Dispatchers.IO) {
                val bitmap = loadBitmap(expectedCoverUrl)
                if (bitmap != null) {
                    launch(Dispatchers.Main) {
                        if (!isActive ||
                            player !== expectedPlayer ||
                            currentTitle != expectedTitle ||
                            currentOwner != expectedArtist ||
                            currentCover != expectedCoverUrl
                        ) {
                            return@launch
                        }
                        pushNotification(expectedTitle, expectedArtist, bitmap)
                    }
                }
            }
        }
    }

    private suspend fun loadBitmap(url: String): Bitmap? {
        return try {
            val loader = context.imageLoader
            val request = ImageRequest.Builder(context)
                .data(FormatUtils.fixImageUrl(url))
                .allowHardware(false)
                .scale(Scale.FILL)
                .transformations(RoundedCornersTransformation(16f))
                .size(512, 512)
                .build()
            val result = loader.execute(request)
            ((result as? SuccessResult)?.image as? coil3.BitmapImage)?.bitmap
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            com.android.purebilibili.core.util.Logger.e(TAG, "Failed to load bitmap", e)
            null
        }
    }

    private fun pushNotification(
        title: String,
        artist: String,
        bitmap: Bitmap?,
        playbackStateOnly: Boolean = false,
    ) {
        if (remoteAudio.active) return
        val notificationIsPlaying = resolveNotificationIsPlaying(
            playerIsPlaying = player?.isPlaying,
            cachedIsPlaying = isPlaying
        )
        isPlaying = notificationIsPlaying
        if (!shouldKeepPlaybackNotificationVisible(
                isActive = isActive,
                title = title,
                isPlaying = notificationIsPlaying,
                appInBackground = BackgroundManager.isInBackground,
                // Cold-start artwork can arrive while the first segments are still buffering.
                isStartingPlayback = player?.let {
                    isPlayerStartingPlayback(it.playWhenReady, it.playbackState)
                } == true
            )
        ) {
            if (playbackServiceRequested && endedPlaybackCleanup?.isActive == true) return
            playbackServiceRequested = false
            clearPlaybackNotificationArtifacts()
            return
        }
        if (playbackStateOnly && shouldDelegatePlaybackStateNotification(
                inBackground = BackgroundManager.isInBackground,
                serviceRequested = playbackServiceRequested,
                serviceBound = onNotificationRefreshRequested != null,
                hasNotification = currentNotification != null,
            )
        ) return
        val effectiveArtworkBitmap = resolveEffectiveNotificationArtwork(
            incomingArtwork = bitmap,
            cachedArtwork = cachedArtworkBitmap
        )
        if (effectiveArtworkBitmap != null) {
            cachedArtworkBitmap = effectiveArtworkBitmap
        }

        // Observe only while a notification is requested. Release/clear cancels this
        // owner; do not launch settings work in init or block the main thread to read it.
        notificationThemeMetadata = title to artist
        if (notificationThemeJob?.isActive != true) {
            notificationThemeJob = scope.launch {
                combine(
                    SettingsManager.getAppThemeSettings(context),
                    SettingsManager.getSuperIslandMediaShareEnabled(context),
                    SettingsManager.getAppIcon(context),
                    SettingsManager.getAppIconDarkOverrideEnabled(context),
                    SettingsManager.getAppIconDark(context),
                ) { settings, superIslandShareEnabled, _, _, _ ->
                    settings to superIslandShareEnabled
                }.collect { (settings, superIslandShareEnabled) ->
                    notificationThemeSettings = settings
                    notificationSuperIslandShareEnabled = superIslandShareEnabled
                    notificationThemeMetadata?.let { (latestTitle, latestArtist) ->
                        pushNotification(latestTitle, latestArtist, bitmap = null)
                    }
                }
            }
        }
        requestForegroundServiceIfNeeded()
        onNotificationRefreshRequested?.invoke()
    }

    /** 只补充品牌外观和当前内容；播放状态、按钮和通知发布由媒体服务负责。 */
    internal fun decoratePlaybackNotification(notification: android.app.Notification): android.app.Notification {
        val builder = android.app.Notification.Builder.recoverBuilder(context, notification)
            .setSmallIcon(resolveNotificationIconRes(SettingsManager.getEffectiveAppIconSync(context)))
            .setContentTitle(currentTitle)
            .setContentText(currentOwner)
            .setContentIntent(PendingIntent.getActivity(
                context, 0, resolveActivePlaybackLaunchIntent(context, currentBvid),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ))
        cachedArtworkBitmap?.let { builder.setLargeIcon(it) }
        notificationThemeSettings?.let { settings ->
            val useDarkTheme = isPlaybackNotificationDarkTheme(context, settings)
            builder.setColor(resolvePlaybackNotificationColor(context, settings))
                .setColorized(shouldColorizePlaybackNotification(darkTheme = useDarkTheme))
        }
        if (notificationSuperIslandShareEnabled) {
            resolvePlaybackSuperIslandMediaParamJson(
                isLiveMode = isLiveMode,
                bvid = currentBvid,
                roomId = currentRoomId,
                title = currentTitle,
                owner = if (isLiveMode) currentLiveUname.ifBlank { currentOwner } else currentOwner,
            )?.let { islandJson ->
                builder.addExtras(Bundle().apply {
                    putString(EXTRA_MIUI_FOCUS_PARAM_MEDIA, islandJson)
                })
            }
        }
        return builder.build().also { currentNotification = it }
    }

    private fun requestForegroundServiceIfNeeded(forceIfNotBound: Boolean = false) {
        if (!isActive) return
        val now = SystemClock.elapsedRealtime()
        val serviceBound = onNotificationRefreshRequested != null
        if (
            shouldThrottleForegroundServiceStart(
                playbackServiceRequested = playbackServiceRequested,
                isInBackground = BackgroundManager.isInBackground,
                serviceBound = serviceBound,
                forceIfNotBound = forceIfNotBound,
                nowMs = now,
                lastForegroundStartAtMs = lastForegroundStartAtMs,
                debounceMs = FOREGROUND_START_DEBOUNCE_MS,
            )
        ) {
            return
        }

        serviceDestroyRestoreJob?.cancel()
        serviceDestroyRestoreJob = null
        notificationCleanupGeneration.incrementAndGet()
        notificationCleanupJob?.cancel()
        notificationCleanupJob = null

        val serviceIntent = Intent(context, PlaybackService::class.java).apply {
            action = PlaybackService.ACTION_START_FOREGROUND
        }
        try {
            // 可见页面的暂停、恢复和切集可能紧接着停止服务。普通启动也由
            // ACTION_START_FOREGROUND 立即提升，避免在销毁中的实例上挂起新的前台启动期限。
            if (BackgroundManager.isInBackground) {
                androidx.core.content.ContextCompat.startForegroundService(context, serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
            playbackServiceRequested = true
            lastForegroundStartAtMs = now
        } catch (e: Exception) {
            playbackServiceRequested = false
            Logger.e(TAG, "Failed to request foreground playback service", e)
        }
    }
}
