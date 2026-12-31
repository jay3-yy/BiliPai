@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.AppFoldableDisplayRole
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.core.util.shouldReleaseOrientationLockOnDisplayRoleChange
import android.content.res.Configuration
import android.os.Build
import android.util.Rational
import androidx.compose.foundation.background
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import com.android.purebilibili.feature.audio.screen.MusicBackButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.android.purebilibili.core.ui.AppAlertDialog
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.components.AppDurationPicker
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.feature.video.player.AudioModePlaybackDiagnostics
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.feature.audio.player.AudioNowPlayingSession
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.state.rememberVideoPlayerState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackViewModel
import com.android.purebilibili.feature.video.viewmodel.toEngagementSeed
import com.android.purebilibili.feature.video.viewmodel.toSupplementSeed
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppDialogAction

internal fun resolveAudioPlayModeLabel(mode: PlayMode, context: android.content.Context? = null): String = when (mode) {
    PlayMode.SEQUENTIAL -> context?.getString(com.android.purebilibili.R.string.w10v_play_mode_seq) ?: "顺序播放"
    PlayMode.SHUFFLE -> context?.getString(com.android.purebilibili.R.string.w10v_play_mode_shuffle) ?: "随机播放"
    PlayMode.REPEAT_ONE -> context?.getString(com.android.purebilibili.R.string.w10v_play_mode_repeat_one) ?: "单曲循环"
    PlayMode.REPEAT_ALL -> context?.getString(com.android.purebilibili.R.string.w10v_play_mode_repeat_all) ?: "列表循环"
}

internal fun shouldUseAudioModeLiquidPlayModeControl(
    supportsIndependentLiquidGlass: Boolean,
    androidNativeLiquidGlassEnabled: Boolean
): Boolean = androidNativeLiquidGlassEnabled

internal enum class AudioModePlayPauseAction {
    PAUSE,
    RESUME,
    RESTART_FROM_BEGINNING,
    PREPARE_AND_RESUME
}

internal fun resolveAudioModePlayPauseAction(
    isPlaying: Boolean,
    playbackState: Int,
    playWhenReady: Boolean
): AudioModePlayPauseAction {
    if (isPlaying) return AudioModePlayPauseAction.PAUSE
    return when (playbackState) {
        Player.STATE_ENDED -> AudioModePlayPauseAction.RESTART_FROM_BEGINNING
        Player.STATE_IDLE -> AudioModePlayPauseAction.PREPARE_AND_RESUME
        Player.STATE_BUFFERING -> if (playWhenReady) AudioModePlayPauseAction.PAUSE else AudioModePlayPauseAction.RESUME
        Player.STATE_READY -> AudioModePlayPauseAction.RESUME
        else -> if (playWhenReady) AudioModePlayPauseAction.PAUSE else AudioModePlayPauseAction.RESUME
    }
}

internal fun shouldCreateAudioModeStandalonePlayer(
    hasPlayer: Boolean,
    initialBvid: String
): Boolean = !hasPlayer && initialBvid.isNotBlank()

internal fun resolveAudioModePageSwitchAutoPlay(): Boolean = true

internal fun resolveAudioModeCollectionSwitchAutoPlay(): Boolean = true

internal fun resolveAudioModeOrientationActionLabel(isLandscape: Boolean, context: android.content.Context? = null): String =
    if (isLandscape) (context?.getString(com.android.purebilibili.R.string.w10v_portrait) ?: "竖屏")
    else (context?.getString(com.android.purebilibili.R.string.w10v_landscape) ?: "横屏")

internal fun resolveAudioModeRequestedOrientation(isLandscape: Boolean): Int =
    if (isLandscape) {
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

internal fun resolveAudioModeEntryRequestedOrientation(
    currentRequestedOrientation: Int,
    displayContext: AppDisplayContext,
    appOrientationPolicy: com.android.purebilibili.core.store.AppOrientationPolicy =
        com.android.purebilibili.core.store.AppOrientationPolicy.AUTO,
): Int? {
    if (displayContext.usesInWindowFullscreen ||
        displayContext.foldPosture == AppFoldPosture.Tabletop
    ) {
        return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    if (appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.LOCK_LANDSCAPE) {
        return ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
    return if (currentRequestedOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT ||
        currentRequestedOrientation == ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT ||
        currentRequestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    ) {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    } else {
        null
    }
}

internal fun resolveAudioModeExitRequestedOrientation(
    originalOrientation: Int,
    entryDisplayRole: AppFoldableDisplayRole,
    exitDisplayContext: AppDisplayContext,
    appOrientationPolicy: com.android.purebilibili.core.store.AppOrientationPolicy =
        com.android.purebilibili.core.store.AppOrientationPolicy.AUTO,
): Int {
    if (appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.LOCK_LANDSCAPE) {
        return com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation(appOrientationPolicy)
    }
    if (appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.FOLLOW_SYSTEM) {
        return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    if (shouldReleaseOrientationLockOnDisplayRoleChange(
            previousRole = entryDisplayRole,
            nextRole = exitDisplayContext.foldableDisplayRole,
        ) ||
        exitDisplayContext.usesInWindowFullscreen ||
        exitDisplayContext.foldPosture == AppFoldPosture.Tabletop
    ) {
        return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    return originalOrientation
}

internal fun shouldShowAudioModePipButton(sdkInt: Int): Boolean = sdkInt >= Build.VERSION_CODES.O

internal fun parseAudioModeSleepTimerInput(raw: String): Int? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.all { it.isDigit() }) {
        return trimmed.toIntOrNull()?.takeIf { it > 0 }
    }
    val match = Regex("""^(\d{1,3})\s*[:：]\s*(\d{1,2})$""").matchEntire(trimmed) ?: return null
    val hours = match.groupValues[1].toIntOrNull() ?: return null
    val minutes = match.groupValues[2].toIntOrNull() ?: return null
    if (minutes !in 0..59) return null
    return (hours * 60 + minutes).takeIf { it > 0 }
}

internal fun formatAudioModeSleepTimerButtonLabel(minutes: Int?, context: android.content.Context? = null): String {
    minutes ?: return context?.getString(com.android.purebilibili.R.string.w10v_sleep_timer) ?: "定时关闭"
    return when {
        minutes < 60 -> context?.getString(com.android.purebilibili.R.string.w10v_minutes_compact_fmt, minutes) ?: "${minutes}分钟"
        minutes % 60 == 0 -> context?.getString(com.android.purebilibili.R.string.w10v_hours_compact_fmt, minutes / 60) ?: "${minutes / 60}小时"
        else -> "${minutes / 60}:${(minutes % 60).toString().padStart(2, '0')}"
    }
}

internal fun formatAudioModeSleepTimerPresetChipLabel(minutes: Int?, context: android.content.Context? = null): String =
    if (minutes == null) (context?.getString(com.android.purebilibili.R.string.w10v_sleep_no_timer) ?: "不定时")
    else formatAudioModeSleepTimerButtonLabel(minutes, context)

internal fun formatAudioModeSleepTimerInput(minutes: Int?): String {
    minutes ?: return ""
    return if (minutes >= 60 && minutes % 60 != 0) {
        "${minutes / 60}:${(minutes % 60).toString().padStart(2, '0')}"
    } else {
        minutes.toString()
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

internal fun Player.handleAudioModePlayPause() {
    when (
        resolveAudioModePlayPauseAction(
            isPlaying = isPlaying,
            playbackState = playbackState,
            playWhenReady = playWhenReady
        )
    ) {
        AudioModePlayPauseAction.PAUSE -> pause()
        AudioModePlayPauseAction.RESUME -> play()
        AudioModePlayPauseAction.RESTART_FROM_BEGINNING -> {
            seekTo(0L)
            play()
        }
        AudioModePlayPauseAction.PREPARE_AND_RESUME -> {
            prepare()
            play()
        }
    }
}

private fun enterAudioModePip(activity: Activity?) {
    if (activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInPictureInPictureMode) return
    val paramsBuilder = PictureInPictureParams.Builder().setAspectRatio(Rational(1, 1))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        paramsBuilder.setSeamlessResizeEnabled(true)
    }
    activity.enterPictureInPictureMode(paramsBuilder.build())
}

@Composable
fun AudioModeScreen(
    viewModel: VideoPlaybackViewModel,
    engagementViewModel: com.android.purebilibili.feature.video.viewmodel.VideoEngagementViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(),
    composerViewModel: com.android.purebilibili.feature.video.viewmodel.VideoComposerViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(),
    supplementViewModel: com.android.purebilibili.feature.video.viewmodel.VideoSupplementViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(),
    onBack: () -> Unit,
    onMinimizeToBar: (() -> Unit)? = null,
    onVideoModeClick: (String, Long) -> Unit,
    onUserClick: (Long) -> Unit = {},
    onOpenBilibiliLink: ((String) -> Unit)? = null,
    isInPipMode: Boolean = false,
    initialBvid: String = "",
    initialCid: Long = 0L,
    initialResumePositionMs: Long = 0L,
    autoPlayOnEntry: Boolean = false,
    titleOverride: String? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val subjectSnapshot by viewModel.subjectSnapshot.collectAsStateWithLifecycle()
    val sleepTimerMinutes by viewModel.sleepTimerMinutes.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val activity = context.findHostActivity()
    val displayContext = LocalAppWindowAdaptiveInfo.current.displayContext
    val latestDisplayContext = rememberUpdatedState(displayContext)
    val appOrientationPolicy = com.android.purebilibili.core.util.LocalAppOrientationPolicy.current
    val latestAppOrientationPolicy = rememberUpdatedState(appOrientationPolicy)
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    com.android.purebilibili.navigation3.SuppressPageFreeDragReturn(isInPipMode || isLandscape)
    val orientationActionLabel = resolveAudioModeOrientationActionLabel(isLandscape)
    var previousDisplayRole by remember {
        mutableStateOf(displayContext.foldableDisplayRole)
    }
    LaunchedEffect(
        activity,
        displayContext.foldableDisplayRole,
        displayContext.usesInWindowFullscreen,
        displayContext.foldPosture,
        appOrientationPolicy,
    ) {
        val shouldReleaseLock = shouldReleaseOrientationLockOnDisplayRoleChange(
            previousRole = previousDisplayRole,
            nextRole = displayContext.foldableDisplayRole,
        )
        if (
            shouldReleaseLock ||
            displayContext.usesInWindowFullscreen ||
            displayContext.foldPosture == AppFoldPosture.Tabletop
        ) {
            activity?.applyPlayerRequestedOrientation(
                requestedOrientation = com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation(
                    appOrientationPolicy
                ),
                displayContext = displayContext,
            )
        }
        previousDisplayRole = displayContext.foldableDisplayRole
    }
    DisposableEffect(activity, appOrientationPolicy) {
        val originalOrientation = activity?.requestedOrientation
            ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val entryDisplayContext = latestDisplayContext.value
        val entryDisplayRole = entryDisplayContext.foldableDisplayRole
        resolveAudioModeEntryRequestedOrientation(
            currentRequestedOrientation = originalOrientation,
            displayContext = entryDisplayContext,
            appOrientationPolicy = appOrientationPolicy,
        )?.let { entryOrientation ->
            activity?.applyPlayerRequestedOrientation(
                requestedOrientation = entryOrientation,
                displayContext = entryDisplayContext,
            )
        }
        onDispose {
            val exitDisplayContext = latestDisplayContext.value
            val exitOrientation = resolveAudioModeExitRequestedOrientation(
                originalOrientation = originalOrientation,
                entryDisplayRole = entryDisplayRole,
                exitDisplayContext = exitDisplayContext,
                appOrientationPolicy = latestAppOrientationPolicy.value,
            )
            activity?.applyPlayerRequestedOrientation(
                requestedOrientation = exitOrientation,
                displayContext = exitDisplayContext,
            )
        }
    }
    val homeSettings by remember(context) { SettingsManager.getHomeSettings(context) }
        .collectAsStateWithLifecycle(
            initialValue = remember { SettingsManager.getInitialHomeSettings() },
            context = kotlin.coroutines.EmptyCoroutineContext
        )
    val playerChromeProfile = rememberAppPlayerChromeProfile()
    val liquidPlayModeControlEnabled = shouldUseAudioModeLiquidPlayModeControl(
        supportsIndependentLiquidGlass =
            playerChromeProfile.effects.supportsIndependentLiquidGlass,
        androidNativeLiquidGlassEnabled = homeSettings.otherGlassEnabled,
    )
    val shouldCreateStandalonePlayer = remember(initialBvid) {
        shouldCreateAudioModeStandalonePlayer(
            hasPlayer = viewModel.currentPlayer != null,
            initialBvid = initialBvid
        )
    }
    var cachedSuccessState by remember(initialBvid, initialCid) {
        mutableStateOf<VideoPlaybackUiState.Success?>(null)
    }
    var initialSourceResolved by remember(initialBvid, initialCid) { mutableStateOf(initialBvid.isBlank()) }
    // 本页是否已经发起（或由独立播放器发起）入口内容加载。
    var entryLoadRequested by remember(initialBvid, initialCid) {
        mutableStateOf(shouldCreateStandalonePlayer)
    }
    // 入口加载之后是否观察到过 Loading；只有此时到达的成功态才属于本次会话。
    var sawLoadingSinceEntry by remember(initialBvid, initialCid) { mutableStateOf(false) }

    LaunchedEffect(subjectSnapshot, uiState) {
        val subject = subjectSnapshot ?: return@LaunchedEffect
        val ready = uiState as? VideoPlaybackUiState.Success ?: return@LaunchedEffect
        if (com.android.purebilibili.core.store.isLocalAudioId(subject.bvid)) return@LaunchedEffect
        engagementViewModel.bindSubject(
            subject,
            ready.toEngagementSeed()
        )
        composerViewModel.bindSubject(subject)
        supplementViewModel.bindSubject(
            subject,
            ready.toSupplementSeed()
        )
    }

    LaunchedEffect(initialBvid, initialCid, initialResumePositionMs, shouldCreateStandalonePlayer) {
        if (shouldCreateStandalonePlayer || initialBvid.isBlank()) return@LaunchedEffect
        entryLoadRequested = true
        // 本页建立时可能已有别的曲目在加载（例如队列里的「下一首」已经发起请求）：
        // 此时再发入口请求会取消并覆盖那次加载，把播放拉回入口曲目；交给首屏门控
        // 等这次加载落地即可。
        val currentState = viewModel.uiState.value
        val inFlightBvid = viewModel.detailState.value.requestBvid
        if (shouldSkipAudioModeEntryLoadForInFlightSwitch(
                isLoading = currentState is VideoPlaybackUiState.Loading,
                inFlightBvid = inFlightBvid,
                requestedBvid = initialBvid,
            )
        ) {
            return@LaunchedEffect
        }
        viewModel.loadVideo(
            bvid = initialBvid,
            cid = initialCid,
            autoPlay = true,
            fallbackResumePositionMs = initialResumePositionMs
        )
    }
    LaunchedEffect(uiState, initialBvid, initialCid, entryLoadRequested) {
        if (entryLoadRequested && uiState is VideoPlaybackUiState.Loading) {
            sawLoadingSinceEntry = true
        }
        val success = uiState as? VideoPlaybackUiState.Success ?: return@LaunchedEffect
        if (!initialSourceResolved) {
            initialSourceResolved = shouldResolveAudioModeInitialSource(
                requestedBvid = initialBvid,
                requestedCid = initialCid,
                loadedBvid = success.info.bvid,
                loadedCid = success.info.cid,
                entryLoadRequested = entryLoadRequested,
                sawLoadingSinceEntry = sawLoadingSinceEntry,
            )
        }
        if (initialSourceResolved) cachedSuccessState = success
    }
    val displayState = if (initialSourceResolved) {
        (uiState as? VideoPlaybackUiState.Success) ?: cachedSuccessState
    } else null
    val standalonePlayerState = if (shouldCreateStandalonePlayer) {
        rememberVideoPlayerState(
            context = context,
            viewModel = viewModel,
            bvid = initialBvid,
            cid = initialCid,
            fallbackResumePositionMs = initialResumePositionMs,
            defaultAutoPlay = true,
            forceAutoPlayOnEntry = autoPlayOnEntry,
        )
    } else {
        null
    }
    val player = standalonePlayerState?.player ?: (viewModel.currentPlayer as? ExoPlayer)
    val musicPlayerUiStyle by remember(context) { SettingsManager.getMusicPlayerUiStyle(context) }
        .collectAsStateWithLifecycle<SettingsManager.MusicPlayerUiStyle?>(initialValue = null)
    val podcastVideoPreviewEnabled by remember(context) {
        com.android.purebilibili.core.store.AudioLyricsSettingsStore
            .observePodcastVideoPreviewEnabled(context)
    }.collectAsStateWithLifecycle<Boolean?>(initialValue = null)
    DisposableEffect(player) {
        val audioModePlayer = player ?: return@DisposableEffect onDispose {}
        val playbackDiagnostics = AudioModePlaybackDiagnostics(audioModePlayer)
        audioModePlayer.addAnalyticsListener(playbackDiagnostics)
        playbackDiagnostics.recordEntry()
        onDispose {
            audioModePlayer.removeAnalyticsListener(playbackDiagnostics)
        }
    }
    AudioModeAudioEffectEffect(context = context, player = player)
    DisposableEffect(player, musicPlayerUiStyle, podcastVideoPreviewEnabled) {
        val audioModePlayer = player ?: return@DisposableEffect onDispose {}
        val style = musicPlayerUiStyle ?: return@DisposableEffect onDispose {}
        val videoPreviewEnabled = podcastVideoPreviewEnabled ?: return@DisposableEffect onDispose {}
        val miniPlayerManager = MiniPlayerManager.getInstance(context)
        if (shouldEnablePodcastVideoTrack(style, videoPreviewEnabled)) {
            miniPlayerManager.restoreVideoTrackForPodcastUi(audioModePlayer)
            onDispose {}
        } else {
            miniPlayerManager.enterAudioMode(audioModePlayer)
            onDispose {
                miniPlayerManager.exitAudioMode(audioModePlayer)
            }
        }
    }

    // 复用旧 Success 进入（如小横条展开）时播放器可能已被释放：无 player 且入口
    // 未携带 bvid 时，用缓存内容强制重载自愈，避免停留在只有封面的死页面。
    LaunchedEffect(player, displayState, initialBvid) {
        val success = displayState ?: return@LaunchedEffect
        if (player != null || initialBvid.isNotBlank()) return@LaunchedEffect
        val bvid = success.info.bvid
        if (bvid.isBlank()) return@LaunchedEffect
        viewModel.loadVideo(
            bvid = bvid,
            cid = success.info.cid,
            force = true,
            autoPlay = true,
            fallbackResumePositionMs = success.startPosition,
        )
    }
    DisposableEffect(viewModel) {
        val miniPlayerManager = MiniPlayerManager.getInstance(context)
        // 听视频页本身就是活跃播放宿主；若此前从视频页返回或收起过，需清除遗留的离开标记，
        // 避免息屏切后台时被 MiniPlayerManager.onEnterBackground 误判为已离开而暂停。
        miniPlayerManager.resetNavigationFlag()
        miniPlayerManager.setAudioModeHostActive(true)
        viewModel.setAudioMode(true)
        // 听视频没有画面入场过渡，媒体 prepare 不必等它；若沿用详情页入场时写入的
        // "暂不许 prepare"，切歌请求会挂起在准备阶段，表现为一直加载、切换不完成。
        viewModel.setPlaybackPreparationAllowed(true)
        viewModel.setPlaybackStartAllowed(true)
        AudioNowPlayingSession.markListening(preferAudioMode = true)
        onDispose {
            miniPlayerManager.setAudioModeHostActive(false)
            viewModel.setAudioMode(false)
        }
    }

    if (displayState == null) {
        AudioModeInitialState(
            state = uiState,
            title = titleOverride?.takeIf { it.isNotBlank() } ?: stringResource(R.string.w10v_loading_audio),
            onBack = onBack,
            onRetry = { viewModel.retry() }
        )
        return
    }

    val enterPip = remember(context) { { enterAudioModePip(context.findHostActivity()) } }
    AudioModeMusicPlayer(
        viewModel = viewModel,
        successState = displayState,
        player = player,
        onBack = onBack,
        onMinimizeToBar = onMinimizeToBar,
        onVideoModeClick = onVideoModeClick,
        isInPipMode = isInPipMode,
        showPipButton = shouldShowAudioModePipButton(Build.VERSION.SDK_INT),
        onEnterPip = enterPip,
        sleepTimerMinutes = sleepTimerMinutes,
        titleOverride = titleOverride,
        liquidGlassEffectsEnabled = liquidPlayModeControlEnabled,
        onToggleOrientation = {
            activity?.applyPlayerRequestedOrientation(
                requestedOrientation = resolveAudioModeRequestedOrientation(isLandscape),
                displayContext = latestDisplayContext.value,
            )
        },
        orientationActionLabel = orientationActionLabel,
        engagementViewModel = engagementViewModel,
        onUserClick = onUserClick,
        onOpenBilibiliLink = onOpenBilibiliLink,
    )
}

@Composable
private fun AudioModeInitialState(
    state: VideoPlaybackUiState,
    title: String,
    onBack: () -> Unit,
    onRetry: () -> Unit
) {
    val fallbackBackground = com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette.Default.middle
    Box(modifier = Modifier.fillMaxSize().background(fallbackBackground)) {
        MusicBackButton(
            onClick = onBack,
            glassTintColor = fallbackBackground,
            isDarkEnvironment = true,
            iconTint = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (state) {
                is VideoPlaybackUiState.Error -> {
                    AppText(stringResource(R.string.w10v_audio_load_failed), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    AppText(state.msg, color = Color.White.copy(alpha = 0.72f))
                    if (state.canRetry) {
                        AppTextButton(onClick = onRetry, modifier = Modifier.height(48.dp)) { AppText(stringResource(R.string.w10v_retry), color = Color.White) }
                    }
                }
                else -> {
                    AdaptiveLoadingIndicator()
                    AppText(title, color = Color.White)
                    if (title != stringResource(R.string.w10v_loading_audio) && title != "正在加载音频") {
                        AppText(stringResource(R.string.w10v_loading_audio), color = Color.White.copy(alpha = 0.72f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun AudioModeSleepTimerDialog(
    currentMinutes: Int?,
    sleepAfterCurrent: Boolean = false,
    onSleepAfterCurrent: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSelectPreset: (Int?) -> Unit,
    onConfirmCustom: (Int) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val fadeOutEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getSleepTimerFadeOutEnabled(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.store.SettingsManager.getSleepTimerFadeOutEnabledSync(context)
        }
    )
    val fadeDurationSec by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getSleepTimerFadeDurationSec(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.store.SettingsManager.getSleepTimerFadeDurationSecSync(context)
        }
    )
    val isLateNight = remember {
        com.android.purebilibili.feature.audio.player.isCurrentlyLateNightForSleepSuggestion()
    }
    var customInput by remember(currentMinutes) {
        mutableStateOf(formatAudioModeSleepTimerInput(currentMinutes))
    }
    val parsedCustomMinutes = remember(customInput) { parseAudioModeSleepTimerInput(customInput) }
    val showCustomError = customInput.isNotBlank() && parsedCustomMinutes == null
    val presetOptions = listOf<Int?>(null, 15, 30, 60, 90)

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w10v_sleep_timer)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (isLateNight && onSleepAfterCurrent != null && !sleepAfterCurrent) {
                    com.android.purebilibili.feature.video.ui.components.LateNightSleepSuggestionCard(
                        onEnableAfterCurrent = onSleepAfterCurrent,
                    )
                }
                AppText(
                    text = stringResource(R.string.w10v_sleep_dialog_desc),
                    color = AppContentColors.secondaryText(),
                    style = MaterialTheme.typography.bodySmall
                )
                if (onSleepAfterCurrent != null) {
                    AppTextButton(onClick = onSleepAfterCurrent) {
                        AppText(stringResource(if (sleepAfterCurrent) R.string.w10v_sleep_cancel_stop_after_track else R.string.w10v_sleep_stop_after_track))
                    }
                }
                com.android.purebilibili.feature.video.ui.components.SleepTimerFadePreferenceRow(
                    fadeEnabled = fadeOutEnabled,
                    onFadeEnabledChange = { enabled ->
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager.setSleepTimerFadeOutEnabled(context, enabled)
                        }
                    },
                    fadeDurationSec = fadeDurationSec,
                    onFadeDurationSecChange = { seconds ->
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager.setSleepTimerFadeDurationSec(context, seconds)
                        }
                    },
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presetOptions.forEach { minutes ->
                        val isSelected = !sleepAfterCurrent && currentMinutes == minutes
                        AppSurface(
                            onClick = { onSelectPreset(minutes) },
                            shape = AppShapes.container(ContainerLevel.Card),
                            color = if (isSelected) {
                                AppContentColors.accent()
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AppText(
                                    text = formatAudioModeSleepTimerPresetChipLabel(minutes, androidx.compose.ui.platform.LocalContext.current),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) {
                                        AppContentColors.onAccent()
                                    } else {
                                        AppContentColors.secondaryText()
                                    }
                                )
                            }
                        }
                    }
                }
                AppDurationPicker(
                    minutes = parsedCustomMinutes ?: 0,
                    onMinutesChange = { customInput = it.toString() },
                    modifier = Modifier.fillMaxWidth(),
                )
                AppOutlinedTextField(
                    value = customInput,
                    onValueChange = { customInput = it.take(8) },
                    singleLine = true,
                    label = { AppText(stringResource(R.string.w10v_custom_time)) },
                    placeholder = { AppText(stringResource(R.string.w10v_custom_time_hint)) },
                    isError = showCustomError,
                    supportingText = {
                        if (showCustomError) {
                            AppText(stringResource(R.string.w10v_custom_time_invalid))
                        } else if (parsedCustomMinutes != null) {
                            AppText(stringResource(R.string.w10v_sleep_pause_after_fmt, formatAudioModeSleepTimerButtonLabel(parsedCustomMinutes, androidx.compose.ui.platform.LocalContext.current)))
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            AppDialogAction(
                onClick = { parsedCustomMinutes?.let(onConfirmCustom) },
                enabled = parsedCustomMinutes != null
            ) { AppText(stringResource(R.string.w10v_apply)) }
        },
        dismissButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w10v_cancel)) } }
    )
}

internal fun shouldEnablePodcastVideoTrack(
    uiStyle: SettingsManager.MusicPlayerUiStyle,
    podcastVideoPreviewEnabled: Boolean,
): Boolean = uiStyle == SettingsManager.MusicPlayerUiStyle.PODCAST && podcastVideoPreviewEnabled

@Composable
private fun AudioModeAudioEffectEffect(
    context: android.content.Context,
    player: ExoPlayer?,
) {
    if (player == null) return
    val audioOutputDevice by remember(context) {
        com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor.observe(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor.current()
        }
    )
    val amplification by remember(context) {
        com.android.purebilibili.core.store.player.PiliPlayerMenuStore.amplification(context)
    }.collectAsStateWithLifecycle(initialValue = 1f)
    val deviceProfileKey = remember(audioOutputDevice) { audioOutputDevice.profileStorageKey() }
    val audioEffectPreset = androidx.compose.runtime.key(audioOutputDevice) {
        remember(context, deviceProfileKey) {
            com.android.purebilibili.core.store.player.PiliPlayerMenuStore
                .audioEffectPresetForRoute(context, deviceProfileKey)
        }.collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.OFF,
        ).value
    }
    var activeAudioSessionId by remember(player) {
        androidx.compose.runtime.mutableIntStateOf(player.audioSessionId)
    }
    val audioEffectController = remember(player) {
        com.android.purebilibili.core.player.audio.PlayerAudioEffectController()
    }
    DisposableEffect(player, audioEffectController) {
        val listener = object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                activeAudioSessionId = audioSessionId
            }
        }
        player.addListener(listener)
        activeAudioSessionId = player.audioSessionId
        onDispose {
            player.removeListener(listener)
            audioEffectController.release()
        }
    }
    LaunchedEffect(audioEffectController, activeAudioSessionId, amplification, audioEffectPreset) {
        audioEffectController.bindOrUpdate(
            sessionId = activeAudioSessionId,
            preset = audioEffectPreset,
            amplification = amplification,
        )
    }
}
