// 文件路径: feature/video/VideoPlayerOverlay.kt
package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.feature.video.playback.next.playbackStep
import com.android.purebilibili.feature.video.ui.section.resolveSwitchDirection
import com.android.purebilibili.feature.video.ui.section.resolvePlayerMediaSwitchAxis

import com.android.purebilibili.core.plugin.bpx.BpxActionTarget
import com.android.purebilibili.feature.plugin.bpx.rememberBpxMenu
import com.android.purebilibili.core.plugin.bpx.bpxVideoAction
import kotlinx.coroutines.CoroutineScope
import androidx.compose.ui.unit.Dp
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.components.rememberFollowActionWithConfirmation
import com.android.purebilibili.core.ui.MediaContrastPalette

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import com.android.purebilibili.core.ui.performance.rememberPanelFrameRateLabel

import android.content.ClipData
import android.content.Context
import android.os.Build
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.android.purebilibili.feature.video.subtitle.rememberPiliSubtitleTools
import com.android.purebilibili.feature.video.subtitle.PiliExternalSubtitleOverlay
import com.android.purebilibili.feature.video.player.rememberPiliVideoContentActions
import com.android.purebilibili.feature.video.screen.findActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntRect
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.motion.continuityTween
import androidx.media3.common.Player
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.DanmakuPanelWidthMode
import com.android.purebilibili.core.store.PortraitDanmakuDisplayAreaMode

import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.shouldAllowRuntimeShaderBackedHazeEffect
import com.android.purebilibili.core.util.FormatUtils
// Import reusable components from standalone files
import com.android.purebilibili.feature.video.ui.components.QualitySelectionMenu
import com.android.purebilibili.feature.video.ui.components.AudioQualitySelectionMenuDialog
import com.android.purebilibili.feature.video.ui.components.SpeedSelectionMenuDialog
import com.android.purebilibili.feature.video.ui.components.SpeedSelectionMenuPlacement
import com.android.purebilibili.feature.video.ui.components.PlayerListPopupPlacement
import com.android.purebilibili.feature.video.ui.components.DanmakuSettingsPanel
import com.android.purebilibili.feature.video.ui.components.LandscapeDanmakuComposer
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.AspectRatioMenu
import com.android.purebilibili.core.store.player.PlayerBottomControlPlacement
import com.android.purebilibili.core.store.player.PlayerMenuConfiguration
import com.android.purebilibili.core.store.player.PlayerMenuStore
import com.android.purebilibili.feature.video.ui.components.FullscreenMoreMenuEntry
import com.android.purebilibili.feature.video.ui.components.FullscreenTopShortcut
import com.android.purebilibili.feature.video.ui.components.PLAYER_MENU_EDITOR_TITLE
import com.android.purebilibili.feature.video.ui.components.PlayerMenuAction
import com.android.purebilibili.feature.video.ui.components.PlayerMenuEditorPanel
import com.android.purebilibili.feature.video.ui.components.LocalPlayerPipEntryAction
import com.android.purebilibili.feature.video.ui.components.PlayerPipEntryAction
import com.android.purebilibili.feature.video.ui.components.PortraitMoreMenuEntry
import com.android.purebilibili.feature.video.ui.components.localizedTitle as localizedMenuEntryTitle
import com.android.purebilibili.feature.video.ui.components.playerMenuToggleValue
import com.android.purebilibili.feature.video.ui.components.rememberPlayerMenuConfiguration
import com.android.purebilibili.feature.video.ui.components.visibleEntries
import com.android.purebilibili.feature.video.ui.components.VideoSettingsPanel
import com.android.purebilibili.feature.video.ui.components.PlayerEpisodeMenu
import com.android.purebilibili.feature.video.ui.components.PlayerEpisodeSourceMenu
import com.android.purebilibili.feature.video.playback.next.episodesInPublishOrder
import com.android.purebilibili.feature.video.ui.components.resolveCurrentUgcEpisodeLazyListIndex
import com.android.purebilibili.feature.video.ui.components.LandscapeSidePanel
import com.android.purebilibili.feature.video.ui.components.landscapeControlCenterGroup
import com.android.purebilibili.feature.video.ui.components.landscapeEndDrawerPadding
import com.android.purebilibili.feature.video.ui.components.LandscapeSidePanelEdge
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.repository.canFallbackCastToDirectVideoUrl
import com.android.purebilibili.data.repository.isCastDashManifestAvailable
import com.android.purebilibili.data.repository.selectCastDashAudio
import com.android.purebilibili.data.repository.selectCastDashVideo
import com.android.purebilibili.plugin.sdk.CdnLineDiagnostic
import com.android.purebilibili.core.player.dash.buildLocalDashManifest
import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.playback.audio.resolveAudioQualityControlPresentation
import com.android.purebilibili.feature.common.resolveIndexedVideoLazyKey
import com.android.purebilibili.feature.video.progress.PbpRidgeSample
import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppModalPresentation
import com.android.purebilibili.feature.video.ui.components.PlaybackCdnDiagnostics
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.core.store.BottomProgressBehavior
import com.android.purebilibili.core.store.PlaybackCompletionBehavior
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.VideoDetailSettingsCache
import com.android.purebilibili.feature.video.screen.resolveVideoDetailSystemBarsVisibilityPolicy
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.adaptive.resolveDeviceUiProfile
import com.android.purebilibili.core.ui.adaptive.resolveEffectiveMotionTier
import com.android.purebilibili.feature.video.share.VideoSharePayload
import com.android.purebilibili.feature.video.share.VideoShareSheetHost
import com.android.purebilibili.feature.video.share.buildVideoSharePayload
import com.android.purebilibili.core.util.WindowWidthSizeClass
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.NetworkUtils
import com.android.purebilibili.feature.anime4k.Anime4KBypassReason
import com.android.purebilibili.plugin.sdk.Anime4KPreset
import com.android.purebilibili.plugin.sdk.DEFAULT_FSR_SHARPNESS

import androidx.compose.foundation.lazy.LazyListState
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import com.android.purebilibili.core.ui.rememberAppBookmarkIcon
import com.android.purebilibili.core.ui.rememberAppCoinIcon
import com.android.purebilibili.core.ui.rememberAppLikeFilledIcon
import com.android.purebilibili.core.ui.rememberAppLikeIcon
import com.android.purebilibili.core.ui.rememberAppMoreIcon
import com.android.purebilibili.core.ui.rememberAppShareIcon
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.feature.video.usecase.applyPlaybackButtonUserAction
import com.android.purebilibili.feature.video.usecase.playPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.feature.cast.DeviceListDialog
import com.android.purebilibili.plugin.sdk.CastPluginApi
import com.android.purebilibili.plugin.sdk.CastPluginMediaRequest
import com.android.purebilibili.plugin.sdk.CastPluginRoute
import com.android.purebilibili.plugin.sdk.CastPluginPlaybackState
import com.android.purebilibili.feature.cast.LocalProxyServer
import com.android.purebilibili.core.util.toUserFriendlyMessage
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.android.purebilibili.feature.video.playback.session.PendingPlaybackUserAction
import dev.chrisbanes.haze.HazeState
import com.android.purebilibili.core.store.ChapterBarPosition
import com.android.purebilibili.core.store.ChapterDisplayMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.feature.video.ui.components.localizedDisplayName
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction

internal fun shouldShowEpisodeEntryFromVideoData(
    relatedVideosCount: Int,
    hasSeasonEpisodes: Boolean,
    pagesCount: Int,
    hasExternalPlaylist: Boolean = false
): Boolean {
    return pagesCount > 1 || hasSeasonEpisodes || hasExternalPlaylist
}


internal fun shouldConsumeBackgroundGesturesForEndDrawer(
    endDrawerVisible: Boolean
): Boolean {
    return endDrawerVisible
}

internal fun shouldDismissCastDialogOnUrlFailure(castUrl: String?): Boolean = castUrl.isNullOrBlank()

internal data class CastMediaResolution(val url: String, val contentType: String)

internal fun resolveEffectivePlayerProgress(
    localProgress: PlayerProgress,
    pluginState: CastPluginPlaybackState?
): PlayerProgress {
    if (pluginState?.isActive != true) return localProgress
    return PlayerProgress(
        current = pluginState.currentPositionMs,
        duration = pluginState.durationMs,
        buffered = pluginState.bufferedPositionMs
    )
}

internal fun resolveEffectivePlayingState(
    localIsPlaying: Boolean,
    pluginState: CastPluginPlaybackState?
): Boolean {
    if (pluginState?.isActive != true) return localIsPlaying
    return pluginState.isPlaying
}

internal fun shouldActivatePluginPlaybackAfterCast(pluginState: CastPluginPlaybackState): Boolean = pluginState.isActive

internal data class CastMediaSourceSignature(val aid: Long, val cid: Long, val quality: Int, val videoUrl: String, val audioUrl: String = "")

internal fun buildCastMediaSourceSignature(currentAid: Long, cid: Long, currentQuality: Int, currentVideoUrl: String, currentAudioUrl: String = ""): CastMediaSourceSignature {
    return CastMediaSourceSignature(aid = currentAid, cid = cid, quality = currentQuality, videoUrl = currentVideoUrl, audioUrl = currentAudioUrl)
}

internal fun shouldReloadActiveCastAfterMediaSourceChange(
    activePluginExists: Boolean,
    activeRouteExists: Boolean,
    pluginState: CastPluginPlaybackState,
    currentSignature: CastMediaSourceSignature,
    lastCastSignature: CastMediaSourceSignature?
): Boolean {
    if (!activePluginExists || !activeRouteExists || !pluginState.isActive || lastCastSignature == null) return false
    return currentSignature != lastCastSignature
}

internal fun resolveCastDashDurationMs(timelengthMs: Long, dashDurationSec: Int): Long = when {
    timelengthMs > 0L -> timelengthMs
    dashDurationSec > 0 -> dashDurationSec * 1000L
    else -> 0L
}

internal suspend fun resolveCastPlayUrl(
    context: Context,
    currentAid: Long,
    cid: Long,
    currentQuality: Int,
    currentVideoUrl: String,
    currentEpId: Long = 0L,
    currentAudioUrl: String = "",
): CastMediaResolution? = withContext(Dispatchers.IO) {
    val tvData = runCatching {
        VideoRepository.getTvCastPlayData(
            aid = currentAid,
            cid = cid,
            qn = currentQuality,
            epId = currentEpId,
        )
    }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrNull()

    if (tvData != null) {
        val durlUrl = tvData.durl.orEmpty().firstOrNull { it.url.isNotBlank() }?.url
            ?: tvData.durl.orEmpty().firstNotNullOfOrNull { segment ->
                segment.backupUrl?.firstOrNull { it.isNotBlank() }
            }
        if (!durlUrl.isNullOrBlank()) {
            return@withContext CastMediaResolution(url = durlUrl, contentType = "video/mp4")
        }

        val dash = tvData.dash
        if (dash != null && isCastDashManifestAvailable(dash)) {
            val selectedVideo = selectCastDashVideo(dash.video, currentQuality.takeIf { it > 0 } ?: 80)
            val selectedAudio = selectCastDashAudio(dash.audio.orEmpty(), dash.dolby, dash.flac)
            if (selectedVideo != null && selectedAudio != null) {
                val proxyVideo = selectedVideo.copy(
                    baseUrl = LocalProxyServer.getProxyUrl(context, selectedVideo.getValidUrl()),
                    backupUrl = null
                )
                val proxyAudio = selectedAudio.copy(
                    baseUrl = LocalProxyServer.getProxyUrl(context, selectedAudio.getValidUrl()),
                    backupUrl = null
                )
                val durationMs = resolveCastDashDurationMs(tvData.timelength, dash.duration)
                val minBufferMs = (dash.minBufferTime * 1000f).toLong().coerceAtLeast(0L)
                val manifest = buildLocalDashManifest(
                    durationMs = durationMs,
                    minBufferTimeMs = minBufferMs,
                    videoTracks = listOf(proxyVideo),
                    audioTracks = listOf(proxyAudio)
                )
                val manifestUrl = runCatching {
                    LocalProxyServer.registerDashManifest(context, manifest)
                }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrNull()
                if (!manifestUrl.isNullOrBlank()) {
                    return@withContext CastMediaResolution(url = manifestUrl, contentType = LocalProxyServer.DASH_CONTENT_TYPE)
                }
            }
        }
    }

    runCatching {
        if (!canFallbackCastToDirectVideoUrl(currentVideoUrl, currentAudioUrl)) return@runCatching null
        LocalProxyServer.ensureStarted()
        CastMediaResolution(
            url = LocalProxyServer.getProxyUrl(context, currentVideoUrl),
            contentType = "video/mp4"
        )
    }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrNull()
}

private fun VideoPlayerOverlayState.ownsCastRequest(current: VideoPlayerOverlayState): Boolean =
    current.player === player && current.bvid == bvid && current.cid == cid &&
        current.currentAid == currentAid && current.currentEpId == currentEpId &&
        current.currentQuality == currentQuality

@Composable
private fun PlayerOutputHandoffEffect(state: VideoPlayerOverlayState) {
    val context = LocalContext.current
    val latest by rememberUpdatedState(state)
    DisposableEffect(context) {
        val unregister = com.android.purebilibili.feature.cast.OutputSwitcherRouteBridge
            .registerDlnaHandoffHandler { dlnaTarget ->
                val source = latest
                LocalProxyServer.preparingCast {
                    val resolution = resolveCastPlayUrl(
                        context = context,
                        currentAid = source.currentAid,
                        cid = source.cid,
                        currentQuality = source.currentQuality,
                        currentVideoUrl = source.currentVideoUrl,
                        currentEpId = source.currentEpId,
                        currentAudioUrl = source.currentAudioUrl,
                    ) ?: return@preparingCast Result.failure(
                        IllegalStateException(context.getString(R.string.vp_ov_cast_url_failed))
                    )
                    val startPositionMs = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                        if (source.ownsCastRequest(latest)) source.player.currentPosition.coerceAtLeast(0L) else null
                    } ?: return@preparingCast Result.failure(
                        IllegalStateException(context.getString(R.string.vp_ov_cast_url_failed))
                    )
                    val device = com.android.purebilibili.feature.cast.SsdpDiscovery.SsdpDevice(
                        location = dlnaTarget.location,
                        server = dlnaTarget.friendlyName,
                        usn = dlnaTarget.usn,
                        st = "urn:schemas-upnp-org:service:AVTransport:1",
                    )
                    val castResult = com.android.purebilibili.feature.cast.SsdpCastClient.cast(
                        device = device,
                        mediaUrl = resolution.url,
                        title = source.videoTitle,
                        creator = source.videoOwnerName,
                        startPositionMs = startPositionMs,
                        autoplay = true,
                        contentType = resolution.contentType,
                    )
                    if (castResult.isSuccess) {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                            if (source.ownsCastRequest(latest)) source.player.pause()
                        }
                    }
                    castResult
                }
            }
        onDispose(unregister)
    }
}

internal fun resolveInlineVideoOverlayProgressPollingIntervalMs(
    controlsVisible: Boolean,
    isPlaying: Boolean,
    highFrequencyProgressActive: Boolean
): Long {
    return when {
        highFrequencyProgressActive -> 100L
        controlsVisible && isPlaying -> 200L
        else -> 1000L
    }
}

internal fun resolveOverlayPlaybackButtonPlayingState(
    isPlaying: Boolean,
    playWhenReady: Boolean,
    playbackState: Int,
    hasPendingSeekResume: Boolean = false
): Boolean {
    if (playbackState == Player.STATE_ENDED) return false
    return isPlaying || (playWhenReady && (playbackState == Player.STATE_BUFFERING || hasPendingSeekResume))
}

/**
 * 缓冲加载圈的显隐判据。
 *
 * 进场时播放器刚挂上就是 `STATE_BUFFERING` 且 `playWhenReady=true`，而首帧尚未渲染。
 * 此时视频槽位由封面/黑底承担加载表达，再叠一层转圈会在首帧到达瞬间闪一次
 * （`isBuffering` 与 `isFirstFrameRendered` 来自两个 Listener，中间隔着若干帧）。
 *
 * 因此除既有条件外，必须同时满足：
 * - [hasRenderedFirstFrame]：首帧已渲染，转圈只用于表达「已有画面后的再缓冲」。
 * - [!suppressTransientOverlays]：转场/返回动画期间不合成瞬时 overlay。
 */
internal fun shouldShowBufferingIndicator(
    isBuffering: Boolean,
    isQualitySwitching: Boolean,
    playWhenReady: Boolean,
    hasRenderedFirstFrame: Boolean = true,
    suppressTransientOverlays: Boolean = false,
): Boolean {
    if (!hasRenderedFirstFrame) return false
    if (suppressTransientOverlays) return false
    return isBuffering && playWhenReady && !isQualitySwitching
}

internal enum class FullscreenLockButtonIcon {
    LOCKED,
    UNLOCKED
}

internal data class FullscreenLockButtonVisualState(
    val icon: FullscreenLockButtonIcon,
    val contentDescription: String,
    val highlighted: Boolean
)

internal fun resolveFullscreenLockButtonVisualState(
    isScreenLocked: Boolean
): FullscreenLockButtonVisualState {
    return if (isScreenLocked) {
        FullscreenLockButtonVisualState(
            icon = FullscreenLockButtonIcon.LOCKED,
            contentDescription = "已锁定",
            highlighted = true
        )
    } else {
        FullscreenLockButtonVisualState(
            icon = FullscreenLockButtonIcon.UNLOCKED,
            contentDescription = "未锁定",
            highlighted = false
        )
    }
}

/** 横屏锁定入口沿用共用功能布局，侧键材质按玻璃开关选择。 */
@Composable
internal fun FullscreenLockButton(
    visualState: FullscreenLockButtonVisualState,
    onClick: () -> Unit,
    cornerRadiusDp: Int,
    iconSizeDp: Int,
    modifier: Modifier = Modifier,
) {
    PlayerSideButton(
        icon = when (visualState.icon) {
            FullscreenLockButtonIcon.LOCKED -> Icons.Outlined.Lock
            FullscreenLockButtonIcon.UNLOCKED -> Icons.Outlined.LockOpen
        },
        contentDescription = stringResource(
            if (visualState.icon == FullscreenLockButtonIcon.LOCKED) R.string.vp_ov_locked else R.string.vp_ov_unlocked
        ),
        onClick = onClick,
        modifier = modifier,
        cornerRadiusDp = cornerRadiusDp,
        iconSizeDp = iconSizeDp,
    )
}


internal fun shouldShowPersistentBottomProgressBar(
    controlsVisible: Boolean,
    isFullscreen: Boolean,
    behavior: BottomProgressBehavior
): Boolean {
    if (controlsVisible) return false
    return when (behavior) {
        BottomProgressBehavior.ALWAYS_SHOW -> true
        BottomProgressBehavior.ALWAYS_HIDE -> false
        BottomProgressBehavior.ONLY_SHOW_FULLSCREEN -> isFullscreen
        BottomProgressBehavior.ONLY_HIDE_FULLSCREEN -> !isFullscreen
    }
}

internal fun shouldAutoHideInlineControlsAfterDelay(
    controlsVisible: Boolean,
    isPlaying: Boolean,
    isSeekScrubbing: Boolean,
    floatingPanelVisible: Boolean = false
): Boolean {
    return controlsVisible && isPlaying && !isSeekScrubbing && !floatingPanelVisible
}

internal fun shouldCancelSeekScrubWhenControlsHidden(
    controlsVisible: Boolean,
    isSeekScrubbing: Boolean,
    tabletopControlsVisible: Boolean = false,
): Boolean {
    return !controlsVisible && !tabletopControlsVisible && isSeekScrubbing
}

internal fun resolveDisplayedOnlineCount(
    onlineCount: String,
    showOnlineCount: Boolean
): String {
    return if (showOnlineCount) onlineCount else ""
}

private const val SEEK_RESUME_TRANSITION_GRACE_MS = 350L

@Composable
fun VideoPlayerOverlay(
    state: VideoPlayerOverlayState,
    actions: VideoPlayerOverlayActions,
    topBarExtraActions: (@Composable () -> Unit)? = null,
) {
    // 横竖屏共用原生功能布局；玻璃材质在共享控件入口显式分支。
    // Keep the non-inline backdrop slot small. Capturing this screen's locals
    // here exceeds DEX's 255 argument-register limit in synthetic constructors.
    val config = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    androidx.compose.runtime.CompositionLocalProvider(
        com.android.purebilibili.core.ui.LocalAppThemeConfig provides config.copy(liquidGlassEnabled = config.playerGlassEnabled),
    ) {
        PlayerControlsBackdropHost(
            enabled = com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current,
            modifier = Modifier.fillMaxSize(),
        ) {
            VideoPlayerOverlayContent(state, actions, topBarExtraActions)
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun VideoPlayerOverlayContent(
    state: VideoPlayerOverlayState,
    actions: VideoPlayerOverlayActions,
    topBarExtraActions: (@Composable () -> Unit)?,
) {
    val levelGestureActive = LocalPlayerLevelGestureActive.current
    val player = state.player
    val playerMuted by com.android.purebilibili.core.player.PlayerVolumeController.isMuted
        .collectAsStateWithLifecycle()
    val appliedMuteRef = remember(player) { object { var lastMuted: Boolean? = null } }
    LaunchedEffect(player, playerMuted) {
        val target = player ?: return@LaunchedEffect
        val previous = appliedMuteRef.lastMuted
        appliedMuteRef.lastMuted = playerMuted
        // 初次挂载仅在用户已开启静音时强制静音，避免覆盖空降助手等临时静音状态。
        if (playerMuted || (previous != null && previous != playerMuted)) {
            com.android.purebilibili.core.player.PlayerVolumeController.applyPreferredVolume(target)
        }
    }
    val onMuteToggle: () -> Unit = {
        com.android.purebilibili.core.player.PlayerVolumeController.toggleMuted(player)
    }
    val title = state.title
    val isVisible = state.isVisible
    val onToggleVisible = actions.onToggleVisible
    val autoHide = if (onToggleVisible != null) {
        com.android.purebilibili.feature.video.ui.overlay.rememberPlayerControlsAutoHide(4_000L)
    } else null
    val isFullscreen = state.isFullscreen
    val currentQualityLabel = state.currentQualityLabel
    val qualityLabels = state.qualityLabels
    val qualityIds = state.qualityIds
    val switchableQualityIds = state.switchableQualityIds
    val isLoggedIn = state.isLoggedIn
    val onQualitySelected = actions.onQualitySelected
    val onBack = actions.onBack
    val onLandscapeCommentClick = actions.onLandscapeCommentClick
    val landscapeCommentPanelVisible = state.landscapeCommentPanelVisible
    val landscapeCommentPanelOnLeft = state.landscapeCommentPanelOnLeft
    val onToggleFullscreen = actions.onToggleFullscreen
    val bvid = state.bvid
    val cid = state.cid
    val videoOwnerName = state.videoOwnerName
    val videoOwnerFace = state.videoOwnerFace
    val videoOwnerMid = state.videoOwnerMid
    val videoDuration = state.videoDuration
    val videoTitle = state.videoTitle
    val currentAid = state.currentAid
    val currentEpId = state.currentEpId
    val currentQuality = state.currentQuality
    val currentVideoUrl = state.currentVideoUrl
    val currentAudioUrl = state.currentAudioUrl
    val isScreenLocked = state.isScreenLocked
    val onLockToggle = actions.onLockToggle
    val insightMode = state.insightMode
    val playerViewportSize = state.playerViewportSize
    val viewportWidthDpOverride = state.viewportWidthDpOverride
    val diagnosticEvents = state.diagnosticEvents
    val hasPendingSeekResume = state.hasPendingSeekResume
    val playerDiagnosticLoggingEnabled = state.playerDiagnosticLoggingEnabled
    val realResolution = state.realResolution
    val isQualitySwitching = state.isQualitySwitching
    val isBuffering = state.isBuffering
    val hasRenderedFirstFrame = state.hasRenderedFirstFrame
    val suppressTransientOverlaysForTransition = state.suppressTransientOverlaysForTransition
    val onBottomControlsSizeChanged = actions.onBottomControlsSizeChanged
    val isVip = state.isVip
    val sponsorContributionAvailable = state.sponsorContributionAvailable
    val onOpenSponsorContributionEditor = actions.onOpenSponsorContributionEditor
    val onSponsorContributionMarkWholeVideo = actions.onSponsorContributionMarkWholeVideo
    val danmakuEnabled = state.danmakuEnabled
    val onDanmakuToggle = actions.onDanmakuToggle
    val onDanmakuInputClick = actions.onDanmakuInputClick
    val danmakuComposerVisible = state.danmakuComposerVisible
    val onDismissDanmakuComposer = actions.onDismissDanmakuComposer
    val onSendDanmakuComposer = actions.onSendDanmakuComposer
    val isSendingDanmakuComposer = state.isSendingDanmakuComposer
    val danmakuComposerInitialText = state.danmakuComposerInitialText
    val danmakuComposerInitialAttentionCommand = state.danmakuComposerInitialAttentionCommand
    val danmakuComposerInitialColor = state.danmakuComposerInitialColor
    val danmakuComposerInitialMode = state.danmakuComposerInitialMode
    val danmakuComposerInitialFontSize = state.danmakuComposerInitialFontSize
    val onDanmakuComposerDraftChange = actions.onDanmakuComposerDraftChange
    val onDanmakuComposerSelectionChange = actions.onDanmakuComposerSelectionChange
    val subtitleTools = rememberPiliSubtitleTools(
        bvid, cid, player, state.subtitleControlState, actions.subtitleControlCallbacks,
        nativeTracks = state.subtitleTracks, isFullscreen = isFullscreen,
        acquireNativeSubtitles = state.acquireNativeSubtitles,
        nativeTracksKnown = state.nativeSubtitleTracksKnown,
        acquisitionActive = state.nativeSubtitleAcquisitionActive,
    )
    val subtitleControlState = subtitleTools.controls
    val subtitleControlCallbacks = subtitleTools.callbacks
    val doubleTapLikeEnabled = state.doubleTapLikeEnabled
    val onDoubleTapLike = actions.onDoubleTapLike
    val currentAspectRatio = state.currentAspectRatio
    val onAspectRatioChange = actions.onAspectRatioChange
    val onShare = actions.onShare
    val showDislikeAction = state.showDislikeAction
    val coverUrl = state.coverUrl
    val videoSharePlayCountText = state.videoSharePlayCountText
    val onReloadVideo = actions.onReloadVideo
    val sleepTimerMinutes = state.sleepTimerMinutes
    val onSleepTimerChange = actions.onSleepTimerChange
    val isFlippedHorizontal = state.isFlippedHorizontal
    val isFlippedVertical = state.isFlippedVertical
    val onFlipHorizontal = actions.onFlipHorizontal
    val onFlipVertical = actions.onFlipVertical
    val isAudioOnly = state.isAudioOnly
    val onAudioOnlyToggle = actions.onAudioOnlyToggle
    val onQualityChange = actions.onQualityChange
    val currentCdnIndex = state.currentCdnIndex
    val cdnCount = state.cdnCount
    val cdnLineDiagnostics = state.cdnLineDiagnostics
    val isCdnProbing = state.isCdnProbing
    val onSwitchCdn = actions.onSwitchCdn
    val onSwitchCdnTo = actions.onSwitchCdnTo
    val onProbeCdnCandidates = actions.onProbeCdnCandidates
    val videoshotData = state.videoshotData
    val viewPoints = state.viewPoints
    var persistentChapterBarHeightPx by remember(bvid, cid) { mutableIntStateOf(0) }
    val sponsorMarkers = state.sponsorMarkers
    val sponsorSegmentInfo = state.sponsorSegmentInfo
    val pbpRidgeSamples = state.pbpRidgeSamples
    val onPortraitFullscreen = actions.onPortraitFullscreen
    val onPipClick = actions.onPipClick
    val pipActionLabel = stringResource(
        if (LocalPlayerPipEntryAction.current == PlayerPipEntryAction.SystemPip) R.string.w9v_entry_pip
        else R.string.w9v_entry_mini_player
    )
    val onSeekStart = actions.onSeekStart
    val onSeekDragStart = actions.onSeekDragStart
    val onSeekDragUpdate = actions.onSeekDragUpdate
    val onSeekDragCancel = actions.onSeekDragCancel
    val isSeekScrubbing = state.isSeekScrubbing
    val onSeekTo = actions.onSeekTo
    val progressDisplayOverridePositionMs = state.progressDisplayOverridePositionMs
    val progressDisplayOverridePositionProvider = actions.progressDisplayOverridePositionProvider
    val isPlaybackTransitionPending = state.isPlaybackTransitionPending
    val highFrequencyProgressActive = state.highFrequencyProgressActive
    val currentCodec = state.currentCodec
    val onCodecChange = actions.onCodecChange
    val currentSecondCodec = state.currentSecondCodec
    val onSecondCodecChange = actions.onSecondCodecChange
    val currentAudioQuality = state.currentAudioQuality
    val selectedAudioQuality = state.selectedAudioQuality
    val availableAudioQualities = state.availableAudioQualities
    val onAudioQualityChange = actions.onAudioQualityChange
    val anime4kEnabled = state.anime4kEnabled
    val anime4kAvailable = state.anime4kAvailable
    val anime4kBypassReason = state.anime4kBypassReason
    val videoEnhancementAlgorithm = state.videoEnhancementAlgorithm
    val anime4kPreset = state.anime4kPreset
    val fsrSharpness = state.fsrSharpness
    val onAnime4kToggle = actions.onAnime4kToggle
    val onVideoEnhancementAlgorithmChange = actions.onVideoEnhancementAlgorithmChange
    val onAnime4kPresetChange = actions.onAnime4kPresetChange
    val onFsrSharpnessChange = actions.onFsrSharpnessChange
    val aiAudioInfo = state.aiAudioInfo
    val currentAudioLang = state.currentAudioLang
    val onAudioLangChange = actions.onAudioLangChange
    val onlineCount = state.onlineCount
    val onSaveCover = actions.onSaveCover
    val onCaptureScreenshot = actions.onCaptureScreenshot
    val onDownloadAudio = actions.onDownloadAudio
    val currentPlayMode = state.currentPlayMode
    val onPlayModeClick = actions.onPlayModeClick
    val onPlaybackSpeedChange = actions.onPlaybackSpeedChange ?: { speed: Float -> state.player.setPlaybackSpeed(speed) }
    val endDrawerVisible = state.endDrawerVisible
    val endDrawerInitialTab = state.endDrawerInitialTab
    val endDrawerReservedWidthProvider = state.endDrawerReservedWidthProvider
    val endDrawerCloseProgress = state.endDrawerCloseProgress ?: remember { mutableFloatStateOf(1f) }
    val onShowEndDrawer = actions.onShowEndDrawer
    val onDismissEndDrawer = actions.onDismissEndDrawer
    val onFullscreenCommentClick = if (isFullscreen && bvid.isNotBlank()) {
        onLandscapeCommentClick?.let { openComments ->
            {
                onDismissEndDrawer()
                openComments()
            }
        }
    } else null
    val relatedVideos = state.relatedVideos
    val ugcSeason = state.ugcSeason
    val isFollowed = state.isFollowed
    val followStatusKnown = state.followStatusKnown
    val isLiked = state.isLiked
    val likeStatusKnown = state.likeStatusKnown
    val isCoined = state.isCoined
    val isFavorited = state.isFavorited
    val likeCount = state.likeCount
    val favoriteCount = state.favoriteCount
    val coinCount = state.coinCount
    val onToggleFollow = actions.onToggleFollow
    val onToggleLike = actions.onToggleLike
    val onDislike = actions.onDislike
    val onCoin = actions.onCoin
    val onToggleFavorite = actions.onToggleFavorite
    val onDrawerVideoClick = actions.onDrawerVideoClick
    val pages = state.pages
    val currentPageIndex = state.currentPageIndex
    val onPageSelect = actions.onPageSelect
    val hasExternalPlaylist = state.hasExternalPlaylist
    val onExternalPlaylistClick = actions.onExternalPlaylistClick
    val drawerHazeState = state.drawerHazeState
    val statusBarBackdropHeight = state.statusBarBackdropHeight
    val onShowDanmakuPool = actions.onShowDanmakuPool

    val actionAnchorBounds = remember(bvid, cid, isFullscreen) {
        mutableStateMapOf<PlayerControlAnchor, IntRect>()
    }
    val actionSources = remember(bvid, cid, isFullscreen) {
        mutableStateMapOf<PlayerControlAnchor, com.android.purebilibili.core.ui.components.AppGlassMenuSource>()
    }
    val moreSource = com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource()
    // 当前菜单保留实际点击入口；收起后的工具栏与播放器内部按钮拥有不同坐标和快照。
    var activeMoreSource by remember(bvid, cid, isFullscreen) { mutableStateOf(moreSource) }
    val danmakuSource = com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource()
    var playerBoundsInWindow by remember(bvid, cid) { mutableStateOf<IntRect?>(null) }
    var showHeatmap by remember(bvid, cid) { mutableStateOf(true) }
    var showSponsorSegments by remember(bvid, cid) { mutableStateOf(false) }
    var showPlayerInformation by remember(bvid, cid) { mutableStateOf(false) }

    var showQualityMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showRatioMenu by remember { mutableStateOf(false) }
    var showDanmakuSettings by remember { mutableStateOf(false) }
    var showVideoSettings by remember { mutableStateOf(false) }  //  新增
    var openAudioDialogDirectly by remember { mutableStateOf(false) }
    var showPortraitMore by remember(bvid, cid, isFullscreen) { mutableStateOf(false) }
    var showPortraitMoreEditor by remember(bvid, cid, isFullscreen) { mutableStateOf(false) }
    var showPortraitAiSummarySheet by remember(bvid, cid) { mutableStateOf(false) }
    var portraitControlMenuRequest by remember(bvid, cid, isFullscreen) { mutableStateOf<PlayerControlAnchor?>(null) }
    val localShareMenuSource = com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource()
    val shareMenuSource = actions.shareMenuSource ?: localShareMenuSource
    var pendingVideoShare by remember { mutableStateOf<VideoSharePayload?>(null) }
    fun openVideoShareSheet() {
        if (bvid.isEmpty()) return
        pendingVideoShare = buildVideoSharePayload(
            title = title,
            bvid = bvid,
            page = currentPageIndex + 1,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            coverUrl = coverUrl,
            upName = videoOwnerName,
            playCountText = videoSharePlayCountText,
        )
    }
    var showChapterList by remember { mutableStateOf(false) }  // 📖 章节列表
    val showCastDialogState = remember { mutableStateOf(false) }   // 📺 投屏对话框
    var showCastDialog by showCastDialogState
    val activeCastPluginState = remember { mutableStateOf<CastPluginApi?>(null) }
    var activeCastPlugin by activeCastPluginState
    val activeCastRouteState = remember { mutableStateOf<CastPluginRoute?>(null) }
    var activeCastRoute by activeCastRouteState
    val lastCastMediaSignatureState = remember { mutableStateOf<CastMediaSourceSignature?>(null) }
    val lastCastMediaUrlState = remember { mutableStateOf<String?>(null) }
    val pluginPlaybackState = produceState(CastPluginPlaybackState(), activeCastPlugin) {
        val plugin = activeCastPlugin
        if (plugin != null) {
            plugin.playbackState.collect { value = it }
        } else {
            value = CastPluginPlaybackState()
        }
    }
    // Only transport changes invalidate the shell; cast position stays with progress consumers.
    val pluginPlaybackStatus by remember(pluginPlaybackState) {
        derivedStateOf {
            val snapshot = pluginPlaybackState.value
            snapshot.isActive to snapshot.isPlaying
        }
    }
    var showEpisodeMenu by remember { mutableStateOf(false) }
    var showCollectionOnly by remember(bvid, cid) { mutableStateOf(false) }
    var showEpisodeSourceMenu by remember { mutableStateOf(false) }
    var bottomControlFloatingPanelVisible by remember { mutableStateOf(false) }
    val showCdnDiagnosticsState = remember { mutableStateOf(false) }
    var showCdnDiagnostics by showCdnDiagnosticsState
    // 换集后强制关掉分集/菜单等全屏遮罩，避免 Dialog/Sheet 残留挡触摸。
    LaunchedEffect(bvid, cid, isFullscreen) {
        showEpisodeMenu = false
        showEpisodeSourceMenu = false
        showVideoSettings = false
        showQualityMenu = false
        showSpeedMenu = false
        showRatioMenu = false
        showDanmakuSettings = false
        showChapterList = false
        showCastDialog = false
        showCdnDiagnostics = false
    }
    var currentSpeed by remember(player) { mutableFloatStateOf(player.playbackParameters.speed) }
    //  使用传入的比例状态
    var isPlaying by remember(player) {
        mutableStateOf(
            resolveOverlayPlaybackButtonPlayingState(
                isPlaying = player.isPlaying,
                playWhenReady = player.playWhenReady,
                playbackState = player.playbackState,
                hasPendingSeekResume = hasPendingSeekResume
            )
        )
    }
    var seekResumeTransitionGraceActive by remember { mutableStateOf(false) }
    var wasPlayingWhenProgressScrubbingStarted by remember { mutableStateOf(false) }
    var previousSeekScrubbingState by remember { mutableStateOf(isSeekScrubbing) }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val contentActions = rememberPiliVideoContentActions(
        bvid, currentAid, cid, title, coverUrl, pages, player, isLoggedIn,
    )
    val menuSession = rememberPiliPlayerMenuSession(
        player as? androidx.media3.exoplayer.ExoPlayer, bvid, currentAid, cid, title,
        currentVideoUrl, currentAudioUrl,
        actions.menuActions.copy(
            onWatchLater = actions.menuActions.onWatchLater ?: contentActions.onWatchLater,
            onShowNotes = actions.menuActions.onShowNotes ?: contentActions.onShowNotes,
            onDownloadVideo = actions.menuActions.onDownloadVideo ?: contentActions.onDownloadVideo,
        ),
    )
    val collectionSession = rememberPiliCollectionMenuSession(
        ugcSeason, bvid, cid,
        loadSubscription = showEpisodeMenu && isLoggedIn && (!showCollectionOnly || pages.size <= 1),
        isParts = pages.size > 1,
    )
    val sponsorSession = rememberPiliSponsorMenuSession(
        bvid = bvid,
        visible = showSponsorSegments,
        onConfigFailure = { showSponsorSegments = false },
        cid = cid,
        markers = sponsorSegmentInfo,
    )
    val registeredPlugins by com.android.purebilibili.core.plugin.PluginManager.pluginsFlow.collectAsStateWithLifecycle()
    val sponsorPluginInfo = registeredPlugins.firstOrNull {
        it.plugin.id == com.android.purebilibili.core.plugin.BuiltinPluginIds.SPONSOR_BLOCK
    }
    var showEnableSponsorPlugin by remember(bvid, cid) { mutableStateOf(false) }
    var enablingSponsorPlugin by remember { mutableStateOf(false) }

    val navigationPages = remember(pages, bvid) {
        if (pages.size > 1) pages.mapIndexed { index, page ->
            PiliEpisodeNavigationEntry(bvid, page.cid, index)
        } else emptyList()
    }
    val navigationPlaylist = if (hasExternalPlaylist) {
        com.android.purebilibili.feature.video.player.PlaylistManager.playlist.collectAsStateWithLifecycle().value
    } else emptyList()
    val externalPlaylistSource by com.android.purebilibili.feature.video.player.PlaylistManager
        .externalPlaylistSource.collectAsStateWithLifecycle()
    val navigationExternalPlaylist = remember(hasExternalPlaylist, navigationPlaylist) {
        if (hasExternalPlaylist) navigationPlaylist.map { PiliEpisodeNavigationEntry(it.bvid, it.cid) } else null
    }
    val navigationOuter = remember(ugcSeason, hasExternalPlaylist) {
        if (hasExternalPlaylist) emptyList() else ugcSeason?.episodesInPublishOrder()?.map {
            PiliEpisodeNavigationEntry(it.bvid, it.cid)
        }.orEmpty()
    }
    val navigationRelated = remember(relatedVideos, hasExternalPlaylist) {
        if (hasExternalPlaylist) emptyList() else relatedVideos.map { PiliEpisodeNavigationEntry(it.bvid, 0L) }
    }
    val outerReversed = if (hasExternalPlaylist) false else if (pages.size > 1 && ugcSeason != null) {
        val sort by remember(context, ugcSeason) {
            SettingsManager.getCollectionSortMode(
                context, com.android.purebilibili.feature.video.ui.components.resolveCollectionSubscriptionId(ugcSeason),
            )
        }.collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.feature.video.ui.components.CollectionSortMode.ASCENDING,
        )
        sort == com.android.purebilibili.feature.video.ui.components.CollectionSortMode.DESCENDING
    } else collectionSession.isReversed
    val fullscreenLockButtonState = remember(isScreenLocked) {
        resolveFullscreenLockButtonVisualState(isScreenLocked = isScreenLocked)
    }
    val audioQualityPresentation = remember(availableAudioQualities, selectedAudioQuality) {
        resolveAudioQualityControlPresentation(
            options = availableAudioQualities,
            selectedAudioQuality = selectedAudioQuality
        )
    }
    val configuration = LocalConfiguration.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val displayContext = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current.displayContext
    val hostActivity = remember(context) { context.findActivity() }
    val isInMultiWindowOrFloatingMode = remember(
        hostActivity,
        displayContext,
        configuration.screenWidthDp,
        configuration.screenHeightDp,
    ) {
        hostActivity?.let {
            com.android.purebilibili.feature.video.screen.isActivityInMultiWindowOrFloatingMode(
                activity = it,
                displayContext = displayContext,
            )
        } ?: displayContext.isInMultiWindowMode
    }
    val viewportIsLandscape = playerBoundsInWindow?.let { it.width > it.height }
        ?: (configuration.screenWidthDp > configuration.screenHeightDp)
    val viewportHeightDp = playerBoundsInWindow?.let { bounds ->
        with(density) { bounds.height.toDp().value.toInt() }
    } ?: configuration.screenHeightDp
    // 单视频全屏沿用普通播放控件，竖屏刷视频单独显示互动侧栏。
    val chromeSettings = remember(context) {
        VideoDetailSettingsCache.get(context).player
    }.collectAsStateWithLifecycle().value
    val hideCenterPlayback = chromeSettings?.hideCenterPlayback ?: true
    val overlayChromeMode = resolveVideoPlayerOverlayChromeMode(
        isFullscreen = isFullscreen,
        viewportIsLandscape = viewportIsLandscape,
        configurationIsPortrait = configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT,
        isInMultiWindowOrFloatingMode = isInMultiWindowOrFloatingMode,
        viewportHeightDp = viewportHeightDp,
        singleVideoFullscreen = state.singleVideoFullscreen,
    )
    val simplifiedPortraitChrome = overlayChromeMode.simplifiedPortraitChrome
    val portraitFullscreenChrome = overlayChromeMode.portraitFullscreenChrome
    val customizeFullscreenMoreMenu = isFullscreen && !simplifiedPortraitChrome
    val fullscreenMenuConfiguration = if (customizeFullscreenMoreMenu) {
        chromeSettings?.fullscreenMenu
    } else null
    val bottomControlPlacements = fullscreenMenuConfiguration?.bottomControlPlacements.orEmpty()
    val qualityOnlyInMore = bottomControlPlacements[FullscreenMoreMenuEntry.QUALITY.id] == PlayerBottomControlPlacement.MORE_MENU
    val speedOnlyInMore = bottomControlPlacements[FullscreenMoreMenuEntry.SPEED.id] == PlayerBottomControlPlacement.MORE_MENU
    var bottomActionOverflow by remember(customizeFullscreenMoreMenu) { mutableStateOf(emptySet<PlayerControlAnchor>()) }
    val qualityInMore = qualityOnlyInMore || PlayerControlAnchor.QUALITY in bottomActionOverflow
    val speedInMore = speedOnlyInMore || PlayerControlAnchor.SPEED in bottomActionOverflow
    val bottomOverflowEntries = remember(bottomActionOverflow) {
        buildSet {
            if (PlayerControlAnchor.QUALITY in bottomActionOverflow) add(FullscreenMoreMenuEntry.QUALITY)
            if (PlayerControlAnchor.SPEED in bottomActionOverflow) add(FullscreenMoreMenuEntry.SPEED)
        }
    }
    val openQualityMenu = { showQualityMenu = true }
    val openSpeedMenu = { showSpeedMenu = true }
    val topShortcutSelection = FullscreenTopShortcut.entries.firstOrNull {
        it.entry.id == fullscreenMenuConfiguration?.topShortcutId
    }
    val onShowPlaybackInfo = { showPlayerInformation = true }
    val onTopShortcutClick = when (topShortcutSelection) {
        FullscreenTopShortcut.DANMAKU_LIST -> onShowDanmakuPool
        FullscreenTopShortcut.DOWNLOAD -> menuSession.onDownloadVideo
        FullscreenTopShortcut.SAVE_COVER -> onSaveCover
        FullscreenTopShortcut.PLAYBACK_INFO -> onShowPlaybackInfo
        null -> null
    }
    var topShortcutFits by remember { mutableStateOf(false) }
    var topShortcutFitOnMenuOpen by remember(
        configuration.screenWidthDp, configuration.screenHeightDp, configuration.fontScale,
    ) { mutableStateOf(false) }
    fun openPlayerSettings() {
        // 原生「更多」侧栏打开后会压缩播放器。菜单按打开前的控件空间决定是否收起该项。
        topShortcutFitOnMenuOpen = topShortcutFits
        showVideoSettings = true
    }
    val chromeTitle = if (pages.size > 1) pages.getOrNull(currentPageIndex)?.part?.ifBlank { title } ?: title else title
    // 折叠工具栏复用播放器更多菜单；打开后消费请求，关闭菜单或重建控件不重复弹出。
    val consumeMoreMenuRequest by rememberUpdatedState(actions.onMoreMenuRequestConsumed)
    val requestedMoreSource by rememberUpdatedState(actions.moreMenuSource)
    LaunchedEffect(state.moreMenuRequested) {
        if (state.moreMenuRequested) {
            activeMoreSource = requestedMoreSource ?: moreSource
            if (simplifiedPortraitChrome) showPortraitMore = true else openPlayerSettings()
            consumeMoreMenuRequest()
        }
    }
    val showInsightDetailsState = remember(player, bvid, cid) { mutableStateOf(false) }
    var showInsightDetails by showInsightDetailsState
    val visualWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    var progressInViewport by remember { mutableStateOf(false) }
    val overlaySettings = chromeSettings?.overlay ?: remember { SettingsManager.PlayerOverlaySettings() }
    val chromeReady = chromeSettings != null
    val showFullscreenLockButton = chromeReady && overlaySettings.showFullscreenLockButton
    val showFullscreenScreenshotButton = chromeReady && overlaySettings.showFullscreenScreenshotButton
    val showFullscreenBatteryLevel = overlaySettings.showFullscreenBatteryLevel
    val showFullscreenTime = overlaySettings.showFullscreenTime
    val showFullscreenActionItems = overlaySettings.showFullscreenActionItems
    val showOnlineCount = overlaySettings.showOnlineCount
    val chapterDisplayMode = overlaySettings.chapterDisplayMode
    val chapterBarPosition = overlaySettings.chapterBarPosition
    val showViewPointMarkers = chapterDisplayMode != ChapterDisplayMode.HIDDEN
    val onChapterVisibilityChange: (Boolean) -> Unit = { visible ->
        scope.launch {
            SettingsManager.setChapterDisplayMode(
                context,
                if (!visible) ChapterDisplayMode.HIDDEN
                else if (chapterDisplayMode == ChapterDisplayMode.HIDDEN) ChapterDisplayMode.WITH_CONTROLS
                else chapterDisplayMode,
            )
        }
    }
    val bottomProgressBehavior = overlaySettings.bottomProgressBehavior
    val playerControlVisibility = overlaySettings.playerControlVisibility
    val displayedOnlineCount = remember(onlineCount, showOnlineCount) {
        resolveDisplayedOnlineCount(
            onlineCount = onlineCount,
            showOnlineCount = showOnlineCount
        )
    }
    val landscapeSidePanelsAvailable = isFullscreen && bvid.isNotBlank() &&
        (state.playerViewportSize.takeIf { it.width > 0 && it.height > 0 }
            ?.let { it.width > it.height }
            ?: (configuration.screenWidthDp > configuration.screenHeightDp))
    val hasEpisodeEntry = remember(pages, ugcSeason, hasExternalPlaylist) {
        shouldShowEpisodeEntryFromVideoData(
            relatedVideosCount = relatedVideos.size,
            hasSeasonEpisodes = ugcSeason?.sections?.any { section ->
                section.episodes.isNotEmpty()
            } == true,
            pagesCount = pages.size,
            hasExternalPlaylist = hasExternalPlaylist
        )
    }
    val playbackCompletionBehavior = overlaySettings.playbackCompletionBehavior
    val completionOptions = remember {
        listOf(PlaybackCompletionBehavior.STOP_AFTER_CURRENT, PlaybackCompletionBehavior.PLAY_IN_ORDER,
            PlaybackCompletionBehavior.REPEAT_ONE, PlaybackCompletionBehavior.LOOP_PLAYLIST,
            PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC)
    }
    val completionLabels = remember { completionOptions.map { it.label } }
    // The legacy preference key now enables the inline-player Haze status-bar backdrop.
    val immersiveVideoPageStatusBar = overlaySettings.immersiveVideoPageStatusBar
    val playerChromeStatusBarVisible = !resolveVideoDetailSystemBarsVisibilityPolicy(
        isFullscreenMode = isFullscreen,
        hideVideoPageStatusBar = immersiveVideoPageStatusBar,
        isInPipMode = false,
        isScreenActive = true,
        isPortraitFullscreen = false,
    ).hideStatusBars

    DisposableEffect(player, hasPendingSeekResume) {
        currentSpeed = player.playbackParameters.speed
        fun updatePlayingState() {
            isPlaying = resolveOverlayPlaybackButtonPlayingState(
                isPlaying = player.isPlaying,
                playWhenReady = player.playWhenReady,
                playbackState = player.playbackState,
                hasPendingSeekResume = hasPendingSeekResume,
            )
        }
        updatePlayingState()
        val playbackListener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                updatePlayingState()
            }

            override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
                currentSpeed = playbackParameters.speed
            }
        }
        player.addListener(playbackListener)
        onDispose { player.removeListener(playbackListener) }
    }


    //  双击检测状态
    var lastTapTime by remember { mutableLongStateOf(0L) }
    var showLikeAnimation by remember { mutableStateOf(false) }
    val windowSizeClass = com.android.purebilibili.core.util.LocalWindowSizeClass.current
    val effectiveOverlayWidthDp = windowSizeClass.widthDp.value.toInt().takeIf { it > 0 }
        ?: configuration.screenWidthDp
    val overlayVisualPolicy = remember(
        effectiveOverlayWidthDp,
        playerControlVisibility.compactPlayerChrome
    ) {
        resolveVideoPlayerOverlayVisualPolicy(
            widthDp = effectiveOverlayWidthDp,
            compact = playerControlVisibility.compactPlayerChrome
        ).copy(lockButtonSizeDp = PlayerChromeLayout.CircularButtonSizeDp, lockIconSizeDp = 20)
    }
    val landscapeCommentReservedWidth = if (landscapeCommentPanelVisible && !state.landscapeCommentViewportAlreadyReserved) {
        resolveLandscapeEndDrawerLayoutPolicy(effectiveOverlayWidthDp).drawerWidthDp.dp
    } else {
        0.dp
    }
    val overlayContentModifier = Modifier
        .fillMaxSize()
        .layout { measurable, constraints ->
            val commentInset = (landscapeCommentReservedWidth.toPx() *
                (1f - state.landscapeCommentCloseProgressProvider().coerceIn(0f, 1f))).toInt()
            val endInset = endDrawerReservedWidthProvider().roundToPx()
            val totalInset = (commentInset + endInset).coerceAtMost(constraints.maxWidth)
            val placeable = measurable.measure(constraints.offset(horizontal = -totalInset))
            layout(placeable.width + totalInset, placeable.height) {
                placeable.placeRelative(if (landscapeCommentPanelOnLeft) commentInset else 0, 0)
            }
        }

    // 先打开设备面板；只有用户选择搜索 DLNA 时才请求原始局域网权限。
    val onCastClickAction = { showCastDialog = true }
    var showClipStudioSheet by remember(bvid, cid) { mutableStateOf(false) }
    var clipStudioInitialPositionMs by remember(bvid, cid) { mutableLongStateOf(0L) }
    var clipStudioInitialDurationMs by remember(bvid, cid) { mutableLongStateOf(0L) }

    PlayerOutputHandoffEffect(state)

    val progressSamplingActive = com.android.purebilibili.feature.video.ui.overlay
        .rememberPlayerProgressSamplingActive()
    // 无任何可见进度消费者（控条隐藏且底条/常驻章节/缓冲/诊断均关闭）时停止周期轮询，仅待交互唤起。
    val detailControls = LocalTabletopDetailControls.current?.takeIf {
        !isFullscreen && !isScreenLocked && !danmakuComposerVisible && !state.suppressTransientOverlaysForTransition
    }
    val hasVisibleProgressConsumer =
        detailControls != null || (isVisible && !isScreenLocked && !danmakuComposerVisible) ||
            (!danmakuComposerVisible && shouldShowPersistentBottomProgressBar(
                controlsVisible = isVisible,
                isFullscreen = isFullscreen,
                behavior = bottomProgressBehavior,
            )) ||
            (chapterDisplayMode == ChapterDisplayMode.PERSISTENT &&
                (!isFullscreen || viewportIsLandscape) && (!isVisible || isScreenLocked) &&
                !danmakuComposerVisible && showViewPointMarkers && viewPoints.isNotEmpty()) ||
            showChapterList ||
            showInsightDetails ||
            showSponsorSegments ||
            isBuffering ||
            hasPendingSeekResume ||
            highFrequencyProgressActive
    val progressState = state.progressSource ?: rememberVideoPlayerOverlayProgress(
        player = player,
        bvid = bvid,
        cid = cid,
        videoDuration = videoDuration,
        controlsVisible = isVisible || detailControls != null,
        samplingActive = progressSamplingActive && progressInViewport &&
            state.progressSamplingActive && hasVisibleProgressConsumer,
        hasPendingSeekResume = hasPendingSeekResume,
        highFrequencyProgressActive = highFrequencyProgressActive,
    )
    val effectiveProgressState = remember(progressState, pluginPlaybackState) {
        derivedStateOf {
            resolveEffectivePlayerProgress(progressState.value, pluginPlaybackState.value)
        }
    }
    val latestProgressOverrideProvider = rememberUpdatedState(progressDisplayOverridePositionProvider)
    val displayedProgressState = remember(effectiveProgressState, progressDisplayOverridePositionMs) {
        derivedStateOf {
            resolveDisplayedPlayerProgressWithOverride(
                progress = effectiveProgressState.value,
                overridePositionMs = latestProgressOverrideProvider.value?.invoke()
                    ?: progressDisplayOverridePositionMs
            )
        }
    }
    val effectiveIsPlaying = if (pluginPlaybackStatus.first) pluginPlaybackStatus.second else isPlaying
    val progressProvider = remember(effectiveProgressState) { { effectiveProgressState.value } }
    val displayedProgressProvider = remember(displayedProgressState) { { displayedProgressState.value } }
    val seekPositionProvider = remember(displayedProgressState) { { displayedProgressState.value.current } }
    val centerLoadingUiState = remember(
        isBuffering,
        isQualitySwitching,
        seekResumeTransitionGraceActive,
        isPlaybackTransitionPending,
        hasPendingSeekResume,
        player.playbackState,
        player.playWhenReady,
        player.isPlaying,
    ) {
        val currentDebugInfo = state.debugInfoFlow?.value ?: state.debugInfo
        resolveCenterLoadingUiState(
            isBuffering = isBuffering,
            isQualitySwitching = isQualitySwitching,
            isSeekTransitionPending = seekResumeTransitionGraceActive ||
                isPlaybackTransitionPending ||
                hasPendingSeekResume,
            playWhenReady = player.playWhenReady,
            isPlaying = player.isPlaying,
            playbackState = player.playbackState,
            bandwidthEstimate = currentDebugInfo.bandwidthEstimate
        )
    }
    val themePrimary = AppContentColors.accent()
    val centerLoadingVisualState = remember(themePrimary) {
        resolveCenterLoadingVisualState(
            themePrimary = themePrimary
        )
    }

    val playerMenuVisible = showPortraitMore || showPortraitMoreEditor || showPortraitAiSummarySheet || portraitControlMenuRequest != null || pendingVideoShare != null || bottomControlFloatingPanelVisible || showQualityMenu ||
        showSpeedMenu || showRatioMenu || showEpisodeMenu || showEpisodeSourceMenu ||
        showChapterList || showDanmakuSettings || showVideoSettings || showCastDialog ||
        showSponsorSegments || showEnableSponsorPlugin || showPlayerInformation || danmakuComposerVisible
    // 侧栏仍参与面板交互状态，但不阻止播放器控件超时隐藏。
    val floatingPanelVisible = playerMenuVisible || endDrawerVisible || landscapeCommentPanelVisible
    val latestPanelVisibility by rememberUpdatedState(actions.onFloatingPanelVisibilityChange)
    LaunchedEffect(floatingPanelVisible) { latestPanelVisibility(floatingPanelVisible) }
    DisposableEffect(Unit) { onDispose { latestPanelVisibility(false) } }

    if (autoHide != null && onToggleVisible != null) {
        LaunchedEffect(
            isVisible,
            effectiveIsPlaying,
            isSeekScrubbing,
            playerMenuVisible,
            showCdnDiagnostics,
            danmakuComposerVisible,
            levelGestureActive,
            autoHide.timeoutMillis,
        ) {
            val timeout = autoHide.timeoutMillis ?: return@LaunchedEffect
            if (!danmakuComposerVisible && !levelGestureActive && !showCdnDiagnostics &&
                shouldAutoHideInlineControlsAfterDelay(
                    controlsVisible = isVisible,
                    isPlaying = effectiveIsPlaying,
                    isSeekScrubbing = isSeekScrubbing,
                    floatingPanelVisible = playerMenuVisible
                )
            ) {
                delay(timeout)
                if (autoHide.canHide() && !danmakuComposerVisible && !levelGestureActive && !showCdnDiagnostics &&
                    shouldAutoHideInlineControlsAfterDelay(
                        controlsVisible = isVisible,
                        isPlaying = effectiveIsPlaying,
                        isSeekScrubbing = isSeekScrubbing,
                        floatingPanelVisible = playerMenuVisible
                    )
                ) {
                    onToggleVisible()
                }
            }
        }
    }

    LaunchedEffect(isVisible, isSeekScrubbing, detailControls) {
        if (
            shouldCancelSeekScrubWhenControlsHidden(
                controlsVisible = isVisible,
                tabletopControlsVisible = detailControls != null,
                isSeekScrubbing = isSeekScrubbing
            )
        ) {
            onSeekDragCancel()
        }
    }

    //  双击点赞动画自动消失
    LaunchedEffect(showLikeAnimation) {
        if (showLikeAnimation) {
            delay(800)
            showLikeAnimation = false
        }
    }

    LaunchedEffect(seekResumeTransitionGraceActive) {
        if (seekResumeTransitionGraceActive) {
            delay(SEEK_RESUME_TRANSITION_GRACE_MS)
            seekResumeTransitionGraceActive = false
        }
    }

    LaunchedEffect(isSeekScrubbing) {
        if (isSeekScrubbing && !previousSeekScrubbingState) {
            wasPlayingWhenProgressScrubbingStarted = isPlaying
            seekResumeTransitionGraceActive = false
        } else if (
            !isSeekScrubbing &&
            previousSeekScrubbingState &&
            wasPlayingWhenProgressScrubbingStarted
        ) {
            seekResumeTransitionGraceActive = true
        }
        previousSeekScrubbingState = isSeekScrubbing
    }

    LaunchedEffect(isPlaying, isBuffering, isSeekScrubbing, seekResumeTransitionGraceActive) {
        if (
            seekResumeTransitionGraceActive &&
            !isSeekScrubbing &&
            (isPlaying || isBuffering)
        ) {
            seekResumeTransitionGraceActive = false
        }
    }

    fun togglePlayPause() {
        val plugin = activeCastPlugin
        if (plugin != null && pluginPlaybackState.value.isActive) {
            scope.launch {
                if (pluginPlaybackState.value.isPlaying) {
                    plugin.pause()
                } else {
                    plugin.play()
                }
            }
            return
        }
        if (player.playbackState == Player.STATE_ENDED) {
            onSeekTo?.invoke(0L) ?: player.seekTo(0L)
            playPlayerFromUserAction(player)
            isPlaying = true
        } else {
            applyPlaybackButtonUserAction(player = player)
            isPlaying = resolveOverlayPlaybackButtonPlayingState(
                isPlaying = player.isPlaying,
                playWhenReady = player.playWhenReady,
                playbackState = player.playbackState,
                hasPendingSeekResume = hasPendingSeekResume,
            )
        }
    }

    val commitSeek: (Long) -> Unit = { position ->
        val plugin = activeCastPlugin
        if (plugin != null && pluginPlaybackState.value.isActive) {
            scope.launch { plugin.seek(position.coerceAtLeast(0L)) }
        } else {
            val safePosition = position.coerceAtLeast(0L)
            onSeekTo?.invoke(safePosition) ?: seekPlayerFromUserAction(player, safePosition)
        }
    }
    val commitChapterSeek: (Long) -> Unit = { position ->
        val chapterSeek = actions.onChapterSeekTo
        if (chapterSeek == null || (activeCastPlugin != null && pluginPlaybackState.value.isActive)) {
            commitSeek(position)
        } else {
            chapterSeek(position.coerceAtLeast(0L))
        }
    }

    fun navigateEpisode(forward: Boolean) {
        val target = resolvePiliEpisodeNavigation(
            pages = navigationPages,
            outer = navigationOuter,
            related = navigationRelated,
            externalPlaylist = navigationExternalPlaylist,
            currentBvid = bvid,
            currentCid = cid.takeIf { it > 0 } ?: pages.getOrNull(currentPageIndex)?.cid ?: 0L,
            forward = forward,
            reversePages = pages.size > 1 && collectionSession.isReversed,
            reverseOuter = outerReversed,
            loop = playbackCompletionBehavior == PlaybackCompletionBehavior.LOOP_PLAYLIST,
            autoContinue = playbackCompletionBehavior == PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC,
        )
        if (target == null) {
            AppStatusPillBus.showOrToast(context, context.getString(if (forward) R.string.vp_ov_last_episode else R.string.vp_ov_first_episode))
        } else {
            onDismissEndDrawer()
            if (target.pageIndex != null) {
                actions.onPageStep?.invoke(target.pageIndex, forward) ?: onPageSelect(target.pageIndex)
            } else {
                val axis = resolvePlayerMediaSwitchAxis(
                    isLandscapeWindow = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE,
                    isFullscreen = isFullscreen,
                    isPortraitFullscreen = false,
                )
                onDrawerVideoClick(
                    target.bvid,
                    com.android.purebilibili.feature.video.screen.buildVideoNavigationOptions(
                        targetCid = target.cid,
                        switchDirection = resolveSwitchDirection(playbackStep(forward), axis).wireValue,
                        forward = forward,
                    ),
                )
            }
        }
    }

    val openEpisodeSelection: () -> Unit = {
        showCollectionOnly = false
        if (hasExternalPlaylist && pages.size > 1) {
            showEpisodeSourceMenu = true
        } else if (hasExternalPlaylist) {
            onExternalPlaylistClick()
        } else if (hasEpisodeEntry) {
            onDismissEndDrawer()
            if (landscapeCommentPanelVisible) onLandscapeCommentClick?.invoke()
            showVideoSettings = false
            showEpisodeMenu = true
        }
    }
    val bottomControls: @Composable () -> Unit = {
        CompositionLocalProvider(
            LocalVideoProgressScrubbingConfig provides VideoProgressScrubbingConfig(
                fineScrubbingEnabled = overlaySettings.progressFineScrubbingEnabled,
                snapAndOriginCancelEnabled = overlaySettings.progressSnapAndOriginCancelEnabled,
                relativeDragEnabled = overlaySettings.progressRelativeDragEnabled,
            )
        ) {
            key(player, bvid, cid) {
                BottomControlBar(
                    showPlayPauseButton = detailControls != null || hideCenterPlayback || portraitFullscreenChrome,
                    isPlaying = effectiveIsPlaying,
                    onPlayPauseClick = { togglePlayPause() },
                    isMuted = playerMuted,
                    onMuteToggle = onMuteToggle,
                    // 竖向窄栏保留播放、进度和退出键，其余工具由全屏菜单承接。
                    simplifiedPortrait = simplifiedPortraitChrome || (isFullscreen && !viewportIsLandscape),
                    portraitFullscreenChrome = portraitFullscreenChrome,
                    danmakuEnabled = danmakuEnabled,
                    onDanmakuToggle = onDanmakuToggle,
                    onSendDanmakuClick = onDanmakuInputClick,
                    menuRequest = portraitControlMenuRequest,
                    onMenuRequestConsumed = { portraitControlMenuRequest = null },
                    onActionBoundsChanged = { action, bounds -> actionAnchorBounds[action] = bounds },
                    onActionSourceChanged = { action, source -> actionSources[action] = source },
                    viewportWidthDpOverride = viewportWidthDpOverride,
                    viewportIsLandscape = viewportIsLandscape,
                    progressProvider = progressProvider,
                    isFullscreen = isFullscreen,
                    currentSpeed = currentSpeed,
                    currentRatio = currentAspectRatio,
                    onSeek = commitSeek,
                    onChapterSeek = commitChapterSeek,
                    onSeekStart = onSeekStart,
                    onSeekDragStart = onSeekDragStart,
                    onSeekDragUpdate = onSeekDragUpdate,
                    onSeekDragCancel = onSeekDragCancel,
                    seekPositionProvider = seekPositionProvider,
                    isSeekScrubbing = isSeekScrubbing,
                    onSpeedClick = openSpeedMenu,
                    showFullscreenSpeedAction = !speedOnlyInMore,
                    onPortraitFullscreen = onPortraitFullscreen,
                    onRatioClick = { showRatioMenu = true },
                    onPreviousEpisodeClick = { navigateEpisode(forward = false) },
                    onNextEpisodeClick = { navigateEpisode(forward = true) },
                    onEpisodeClick = openEpisodeSelection,
                    hasEpisodeEntry = hasEpisodeEntry,
                    onToggleFullscreen = onToggleFullscreen,
                    subtitleControlState = subtitleControlState,
                    subtitleControlCallbacks = subtitleControlCallbacks,
                    aiAudioInfo = aiAudioInfo,
                    currentAudioLang = currentAudioLang,
                    onAudioLangChange = onAudioLangChange,
                    anime4kEnabled = anime4kEnabled,
                    // This detail/pager entry hosts UGC. PiliPlus reserves the footer
                    // shader shortcut for animated PGC (types 1/4); UGC keeps it in More.
                    anime4kAvailable = false,
                    videoEnhancementAlgorithm = videoEnhancementAlgorithm,
                    anime4kPreset = anime4kPreset,
                    onAnime4kToggle = onAnime4kToggle,
                    onVideoEnhancementAlgorithmChange = onVideoEnhancementAlgorithmChange,
                    onAnime4kPresetChange = onAnime4kPresetChange,
                    currentQualityLabel = currentQualityLabel,
                    onQualityClick = openQualityMenu,
                    showFullscreenQualityAction = !qualityOnlyInMore,
                    onBottomActionOverflow = if (customizeFullscreenMoreMenu) ({ overflow ->
                        // 原生侧面板可能临时压缩播放器，保留打开菜单前的可用入口。
                        if (!showVideoSettings) bottomActionOverflow = overflow
                    }) else null,
                    videoshotData = videoshotData,
                    videoAspectRatio = player?.videoSize?.let { vs ->
                        if (vs.width > 0 && vs.height > 0) vs.width.toFloat() / vs.height.toFloat() else null
                    },
                    viewPoints = viewPoints,
                    sponsorMarkers = sponsorMarkers,
                    pbpRidgeSamples = pbpRidgeSamples,
                    abLoopPointAMs = state.abLoopState.pointAMs,
                    abLoopPointBMs = state.abLoopState.pointBMs,
                    heatmapEnabled = showHeatmap,
                    onHeatmapToggle = { showHeatmap = !showHeatmap },
                    showViewPoints = showViewPointMarkers,
                    showChapterSegmentBar = detailControls == null,
                    onViewPointsToggle = { onChapterVisibilityChange(!showViewPointMarkers) },
                    onChapterClick = { showChapterList = true },
                    onToggleChapterBarPosition = null,
                    onFloatingPanelVisibilityChange = { bottomControlFloatingPanelVisible = it },
                )
            }
        }
    }
    if (detailControls != null) {
        BindTabletopDetailControls(detailControls, bottomControls)
        LaunchedEffect(detailControls) { onBottomControlsSizeChanged(0) }
    }
    Box(
        modifier = Modifier
            .then(autoHide?.focusModifier ?: Modifier)
            .fillMaxSize()
            .onVisibilityChanged(minFractionVisible = 0f) { progressInViewport = it }
            .playerActionBounds { playerBoundsInWindow = it },
    ) {
        val subtitleChromeHeightSeed = if (detailControls != null) 0 else with(androidx.compose.ui.platform.LocalDensity.current) {
            piliPlayerBottomControlsHeightDp(
                hasChapters = showViewPointMarkers && viewPoints.isNotEmpty(),
                compactInline = !isFullscreen && configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT,
            ).dp.roundToPx()
        }
        var subtitleChromeHeightPx by remember(subtitleChromeHeightSeed) {
            mutableIntStateOf(subtitleChromeHeightSeed)
        }
        var bottomControlBarHeightPx by remember(subtitleChromeHeightSeed) {
            mutableIntStateOf(subtitleChromeHeightSeed)
        }
        var topChromeHeightPx by remember { mutableIntStateOf(0) }
        PiliExternalSubtitleOverlay(
            subtitleTools, isFullscreen,
            controlsVisible = isVisible && !isScreenLocked && !danmakuComposerVisible,
            bottomControlsHeightPx = subtitleChromeHeightPx,
            persistentBottomOverlayHeightProvider = { persistentChapterBarHeightPx },
            isPortrait = isFullscreen && state.isVerticalVideo,
        )
        if (showPlayerInformation) {
            val infoDialogDebugInfo = state.debugInfoFlow?.collectAsStateWithLifecycle()?.value ?: state.debugInfo
            PiliPlaybackInformationDialog(
                player = player,
                debugInfo = infoDialogDebugInfo,
                videoUrl = currentVideoUrl,
                audioUrl = currentAudioUrl,
                onDismiss = { showPlayerInformation = false },
            )
        }
        val tabletopUpperHeight = com.android.purebilibili.core.util.LocalTabletopVideoHostHeightDp.current
        val tabletopLowerTop = com.android.purebilibili.core.util.LocalTabletopLowerControlTopDp.current
            ?: tabletopUpperHeight
        val tabletopDeckActive = isFullscreen && !simplifiedPortraitChrome && tabletopUpperHeight != null
        val showUpperPlayerChrome = chromeReady && isVisible && !isScreenLocked && !danmakuComposerVisible
        val showLowerPlayerChrome = chromeReady && (isVisible || tabletopDeckActive) && !isScreenLocked && !danmakuComposerVisible
        // --- 1. 顶部渐变遮罩 ---
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(OverlayChromeFadeSpec),
            exit = fadeOut(OverlayChromeFadeSpec),
            //  [修复] align 必须在 AnimatedVisibility 的 modifier 上，而不是内部 Box 上
            modifier = Modifier
                .align(Alignment.TopCenter)
                .landscapeEndDrawerPadding(endDrawerReservedWidthProvider)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(overlayVisualPolicy.topScrimHeightDp.dp)
                    .background(
                        if (!isFullscreen) {
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Transparent,
                                    0.2f to Color.Black.copy(alpha = 0.52f),
                                    1f to Color.Transparent,
                                )
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.75f),
                                    Color.Black.copy(alpha = 0.1f),
                                    Color.Transparent
                                )
                            )
                        }
                    )
            )
        }

        // --- 2. 底部渐变遮罩 ---
        AnimatedVisibility(
            visible = isVisible && !tabletopDeckActive && detailControls == null,
            enter = fadeIn(OverlayChromeFadeSpec),
            exit = fadeOut(OverlayChromeFadeSpec),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .landscapeEndDrawerPadding(endDrawerReservedWidthProvider)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (portraitFullscreenChrome) 400.dp else overlayVisualPolicy.bottomScrimHeightDp.dp)
                    .background(
                        if (portraitFullscreenChrome) {
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Transparent,
                                    0.26f to Color.Black.copy(alpha = 0.16f),
                                    0.52f to Color.Black.copy(alpha = 0.42f),
                                    0.76f to Color.Black.copy(alpha = 0.72f),
                                    1f to Color.Black.copy(alpha = 0.9f),
                                ),
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.1f),
                                    Color.Black.copy(alpha = 0.9f),
                                ),
                            )
                        },
                    ),
            )
        }

        // 控件隐藏时保留底部细进度条，便于持续感知当前播放进度
        if (detailControls == null && !danmakuComposerVisible &&
            shouldShowPersistentBottomProgressBar(
                controlsVisible = isVisible || showLowerPlayerChrome,
                isFullscreen = isFullscreen,
                behavior = bottomProgressBehavior
            )
        ) {
            OverlayPersistentProgressBar(
                progressProvider = displayedProgressProvider,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .landscapeEndDrawerPadding(endDrawerReservedWidthProvider)
            )
        }

        val softwareOverloadBannerVisibleState = remember(bvid, cid) { mutableStateOf(false) }
        val persistentChapterAlignTop = resolveOverlayPersistentChapterBarAlignTop(
            isFullscreen = isFullscreen,
            viewportIsLandscape = viewportIsLandscape,
            chapterBarPosition = chapterBarPosition,
        )
        // 两条材质路径共用显示策略；按选项置顶或置底（默认底部），置顶时与顶部组件严格互斥。
        if (shouldShowOverlayPersistentChapterBar(
                isPersistentMode = chapterDisplayMode == ChapterDisplayMode.PERSISTENT,
                isFullscreen = isFullscreen,
                viewportIsLandscape = viewportIsLandscape,
                controlsVisible = isVisible || showLowerPlayerChrome,
                isScreenLocked = isScreenLocked,
                danmakuComposerVisible = danmakuComposerVisible,
                showViewPointMarkers = showViewPointMarkers,
                hasViewPoints = viewPoints.isNotEmpty(),
                hasTopOverlayOccupied = softwareOverloadBannerVisibleState.value || showChapterList,
                chapterBarPosition = chapterBarPosition,
            )
        ) {
            com.android.purebilibili.feature.video.ui.overlay.OverlayPersistentChapterBar(
                progressProvider = displayedProgressProvider,
                viewPoints = viewPoints,
                onChapterClick = { showChapterList = true },
                enabled = !isScreenLocked,
                alignTop = persistentChapterAlignTop,
                onHeightChanged = { height ->
                    persistentChapterBarHeightPx = height
                    actions.onPersistentChapterBarHeightChanged(height)
                },
                modifier = Modifier
                    .align(if (persistentChapterAlignTop) Alignment.TopCenter else Alignment.BottomCenter)
                    .landscapeEndDrawerPadding(endDrawerReservedWidthProvider),
                barModifier = Modifier.fillMaxWidth(),
            )
        }

        // --- 3. 控制栏内容 (锁定时隐藏；Tabletop 下半屏操控台常驻、上半屏标题栏随 isVisible 自动隐藏) ---
        AnimatedVisibility(
            visible = showLowerPlayerChrome,
            enter = fadeIn(OverlayChromeFadeSpec),
            exit = fadeOut(OverlayChromeFadeSpec),
            //  [修复] 确保 AnimatedVisibility 填充整个父容器
            modifier = overlayContentModifier
        ) {
            //  [修复] 使用 Box 分别定位顶部和底部控制栏
            Box(modifier = Modifier.fillMaxSize()) {
                val shortcutContent: (@Composable () -> Unit)? = if (topShortcutSelection != null && onTopShortcutClick != null) {
                    { PlayerTopShortcutButton(topShortcutSelection.icon, topShortcutSelection.entry.title, onTopShortcutClick) }
                } else null
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .onSizeChanged { topChromeHeightPx = it.height },
                ) {
                TopControlBar(
                    showUpperBar = showUpperPlayerChrome,
                    extraActions = topBarExtraActions,
                    topShortcut = shortcutContent,
                    onTopShortcutCapacityChanged = if (customizeFullscreenMoreMenu) ({ topShortcutFits = it }) else null,
                    simplifiedPortrait = simplifiedPortraitChrome,
                    authorKey = bvid,
                    authorName = if (simplifiedPortraitChrome) "" else videoOwnerName,
                    authorFace = state.videoOwnerFace,
                    authorMid = videoOwnerMid,
                    isFollowing = state.isFollowed,
                    followStatusKnown = state.followStatusKnown,
                    onFollowClick = actions.onToggleFollow,
                    onAuthorClick = if (landscapeSidePanelsAvailable && videoOwnerMid > 0L) ({
                        if (landscapeCommentPanelVisible) onLandscapeCommentClick?.invoke()
                        if (endDrawerVisible && endDrawerInitialTab == LANDSCAPE_END_DRAWER_TAB_UP_VIDEOS) {
                            onDismissEndDrawer()
                        } else {
                            onShowEndDrawer(LANDSCAPE_END_DRAWER_TAB_UP_VIDEOS)
                        }
                    }) else null,
                    isPortrait = if (isFullscreen) !viewportIsLandscape else simplifiedPortraitChrome,
                    title = if (portraitFullscreenChrome) "" else chromeTitle,
                    onlineCount = displayedOnlineCount,
                    isFullscreen = isFullscreen,
                    statusBarVisible = playerChromeStatusBarVisible,
                    showBatteryLevel = showFullscreenBatteryLevel,
                    showCurrentTime = showFullscreenTime,
                    showInteractiveActions = showFullscreenActionItems,
                    likeCount = state.likeCount.takeIf { state.engagementCountsKnown },
                    favoriteCount = state.favoriteCount.takeIf { state.engagementCountsKnown },
                    coinCount = state.totalCoinCount.takeIf { state.engagementCountsKnown },
                    shareCount = state.shareCount.takeIf { state.engagementCountsKnown },
                    commentCount = state.commentCount.takeIf { state.engagementCountsKnown },
                    onBack = onBack,
                    onHomeClick = actions.onHomeClick,
                    moreMenuSource = moreSource,
                    danmakuMenuSource = danmakuSource,
                    onAudioClick = onAudioOnlyToggle,
                    isAudioOnly = isAudioOnly,
                    onSendDanmakuClick = onDanmakuInputClick,
                    danmakuEnabled = danmakuEnabled,
                    onDanmakuToggle = onDanmakuToggle,
                    onDanmakuSettingsClick = { showDanmakuSettings = true },
                    showPipButton = true,
                    onPipClick = onPipClick,
                    isLiked = isLiked,
                    likeStatusKnown = likeStatusKnown,
                    isCoined = isCoined,
                    isFavorited = isFavorited,
                    isDisliked = state.isDisliked,
                    onFavoriteClick = onToggleFavorite,
                    onFavoriteLongClick = actions.onQuickFavorite,
                    allowDislikeAction = showDislikeAction,
                    onLikeClick = onToggleLike,
                    onLikeLongClick = actions.onTripleAction,
                    onDislikeClick = onDislike,
                    onCoinClick = onCoin,
                    shareMenuSource = shareMenuSource,
                    onShareClick = { onShare?.invoke() ?: openVideoShareSheet() },
                    onCastClick = onCastClickAction,
                    showCastButton = playerControlVisibility.showCastButton,
                    onCommentClick = onFullscreenCommentClick,
                    onRelatedVideosClick = if (landscapeSidePanelsAvailable && relatedVideos.isNotEmpty()) ({
                        if (landscapeCommentPanelVisible) onLandscapeCommentClick?.invoke()
                        if (endDrawerVisible && endDrawerInitialTab == 0) onDismissEndDrawer()
                        else onShowEndDrawer(0)
                    }) else null,
                    onAiSummaryClick = if (bvid.isNotBlank()) ({
                        if (landscapeSidePanelsAvailable) {
                            if (landscapeCommentPanelVisible) onLandscapeCommentClick?.invoke()
                            if (endDrawerVisible && endDrawerInitialTab == 2) onDismissEndDrawer()
                            else onShowEndDrawer(2)
                        } else {
                            showPortraitAiSummarySheet = true
                        }
                    }) else null,
                    commentsVisible = landscapeCommentPanelVisible,
                    relatedVideosVisible = endDrawerVisible && endDrawerInitialTab == 0,
                    aiSummaryVisible = (endDrawerVisible && endDrawerInitialTab == 2) || showPortraitAiSummarySheet,
                    onMoreClick = {
                        activeMoreSource = moreSource
                        onDismissEndDrawer()
                        if (landscapeCommentPanelVisible) onLandscapeCommentClick?.invoke()
                        showEpisodeMenu = false
                        if (simplifiedPortraitChrome) showPortraitMore = true else openPlayerSettings()
                    },
                    showSponsorSubmitButton = sponsorContributionAvailable ||
                        (isFullscreen && bvid.isNotBlank() && sponsorPluginInfo?.enabled == false),
                    sponsorSubmitDescription = stringResource(if (sponsorPluginInfo?.enabled == false) R.string.vp_ov_enable_sponsor else R.string.vp_ov_submit_segment),
                    onSponsorSubmitClick = {
                        if (sponsorPluginInfo?.enabled == false) showEnableSponsorPlugin = true
                        else onOpenSponsorContributionEditor()
                    },
                    showSponsorSegmentsButton = sponsorSegmentInfo.isNotEmpty(),
                    onSponsorSegmentsClick = { showSponsorSegments = true },
                    modifier = Modifier.fillMaxWidth(),
                )
                }
                // 横屏顶部快捷键开关不控制竖屏互动栏。
                val showPortraitEngagementRail = portraitFullscreenChrome && bvid.isNotBlank()
                if (showPortraitEngagementRail) {
                    Box(
                        modifier = Modifier.fillMaxSize().layout { measurable, constraints ->
                            // 互动栏贴近底部播放控制栏上方，与左侧信息区左右并排，避免被整个简介区顶到画面上半部。
                            val gap = 8.dp.roundToPx()
                            val top = (topChromeHeightPx + gap).coerceAtMost(constraints.maxHeight)
                            val availableHeight = (constraints.maxHeight - top - bottomControlBarHeightPx).coerceAtLeast(0)
                            val placeable = measurable.measure(constraints.copy(minHeight = availableHeight, maxHeight = availableHeight))
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.placeRelative(0, top)
                            }
                        },
                    ) {
                        key(bvid, cid) {
                            PortraitEngagementRail(
                                isLiked = isLiked,
                                likeStatusKnown = likeStatusKnown,
                                isCoined = isCoined,
                                isFavorited = isFavorited,
                                likeCount = state.likeCount.takeIf { state.engagementCountsKnown },
                                commentCount = state.commentCount.takeIf { state.engagementCountsKnown },
                                favoriteCount = state.favoriteCount.takeIf { state.engagementCountsKnown },
                                coinCount = state.totalCoinCount.takeIf { state.engagementCountsKnown },
                                shareCount = state.shareCount.takeIf { state.engagementCountsKnown },
                                onLike = onToggleLike,
                                onTriple = actions.onTripleAction,
                                onCoin = onCoin,
                                onComment = onFullscreenCommentClick,
                                onFavorite = onToggleFavorite,
                                onQuickFavorite = actions.onQuickFavorite,
                                onShare = { onShare?.invoke() ?: openVideoShareSheet() },
                                shareMenuSource = shareMenuSource,
                                whiteFilledIcons = true,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .windowInsetsPadding(playerControlHorizontalInsets(true, true).only(WindowInsetsSides.End))
                                    .padding(end = 8.dp),
                            )
                        }
                    }
                }
                if (detailControls == null) Column(
                    modifier = Modifier.align(Alignment.BottomStart)
                        .onSizeChanged {
                            subtitleChromeHeightPx = it.height
                            onBottomControlsSizeChanged(it.height)
                        },
                ) {
                    if (portraitFullscreenChrome) {
                        // 竖屏底部信息区与播放控件保持无玻璃，顶部和弹出菜单独立配置。
                        val metadataTheme = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
                        CompositionLocalProvider(
                            com.android.purebilibili.core.ui.LocalAppThemeConfig provides metadataTheme.copy(liquidGlassEnabled = false),
                            LocalPlayerControlGlassEnabled provides false,
                        ) {
                            PortraitPlayerMetadata(
                                bvid = bvid,
                                title = chromeTitle,
                                authorName = videoOwnerName,
                                authorFace = state.videoOwnerFace,
                                authorMid = videoOwnerMid,
                                isFollowing = state.isFollowed,
                                followStatusKnown = state.followStatusKnown,
                                onFollowClick = actions.onToggleFollow,
                                episodeLabel = if (pages.size > 1) stringResource(R.string.vp_ov_part_progress, currentPageIndex + 1, pages.size) else null,
                                onEpisodeClick = openEpisodeSelection,
                                collectionLabel = ugcSeason
                                    ?.takeIf { season -> season.sections.any { it.episodes.isNotEmpty() } }
                                    ?.let { season -> if (season.title.isBlank()) stringResource(R.string.vp_ov_collection) else stringResource(R.string.vp_ov_collection_title, season.title) },
                                onCollectionClick = {
                                    onDismissEndDrawer()
                                    if (landscapeCommentPanelVisible) onLandscapeCommentClick?.invoke()
                                    showVideoSettings = false
                                    showCollectionOnly = true
                                    showEpisodeMenu = true
                                },
                                onAuthorClick = actions.onOpenAuthorPreview,
                                onOpenLiveRoom = actions.onOpenLiveRoom,
                                onOpenDetails = actions.onOpenVideoDetails,
                                modifier = Modifier
                                    .windowInsetsPadding(playerControlHorizontalInsets(true, true))
                                    .padding(
                                        start = 16.dp,
                                        end = if (showPortraitEngagementRail) 82.dp else 16.dp,
                                    )
                                    .widthIn(max = 560.dp)
                                    .fillMaxWidth(),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier.onSizeChanged { bottomControlBarHeightPx = it.height },
                    ) {
                        bottomControls()
                    }
                }
            }
        }

        if (danmakuComposerVisible) {
            LandscapeDanmakuComposer(
                visible = true,
                onDismiss = onDismissDanmakuComposer,
                onSend = onSendDanmakuComposer,
                isSending = isSendingDanmakuComposer,
                initialColor = danmakuComposerInitialColor,
                initialMode = danmakuComposerInitialMode,
                initialFontSize = danmakuComposerInitialFontSize,
                initialText = danmakuComposerInitialText,
                initialAttentionCommand = danmakuComposerInitialAttentionCommand,
                vipColorAvailable = isVip,
                onDraftChange = onDanmakuComposerDraftChange,
                onSelectionChange = onDanmakuComposerSelectionChange
            )
        }

        // 悬停态将左右锁屏与截图键下沉到铰链下缘以下的下半屏触控区，避开物理铰链并与居中播放键同轴。
        val sideButtonsHostModifier = if (tabletopLowerTop != null) {
            Modifier.fillMaxSize().padding(top = tabletopLowerTop, bottom = 72.dp)
        } else {
            Modifier.fillMaxSize()
        }
        OverlaySideAndCenterIndicatorsHost(
            context = context,
            configuration = configuration,
            state = state,
            actions = actions,
            sideButtonsHostModifier = sideButtonsHostModifier,
            softwareOverloadBannerVisibleState = softwareOverloadBannerVisibleState,
            isFullscreen = isFullscreen,
            showFullscreenLockButton = showFullscreenLockButton,
            isScreenLocked = isScreenLocked,
            simplifiedPortraitChrome = simplifiedPortraitChrome,
            isVisible = isVisible,
            danmakuComposerVisible = danmakuComposerVisible,
            viewportIsLandscape = viewportIsLandscape,
            fullscreenLockButtonState = fullscreenLockButtonState,
            onLockToggle = onLockToggle,
            showFullscreenScreenshotButton = showFullscreenScreenshotButton,
            onCaptureScreenshot = onCaptureScreenshot,
            overlayVisualPolicy = overlayVisualPolicy,
            bvid = bvid,
            cid = cid,
            currentQuality = currentQuality,
            qualityIds = qualityIds,
            qualityLabels = qualityLabels,
            switchableQualityIds = switchableQualityIds,
            suppressTransientOverlaysForTransition = suppressTransientOverlaysForTransition,
            onQualitySelected = onQualitySelected,
            player = player,
            isSeekScrubbing = isSeekScrubbing,
            isQualitySwitching = isQualitySwitching,
            insightMode = insightMode,
            showInsightDetailsState = showInsightDetailsState,
            diagnosticEvents = diagnosticEvents,
            playerDiagnosticLoggingEnabled = playerDiagnosticLoggingEnabled,
            drawerHazeState = drawerHazeState,
            progressState = progressState,
            visualWorkActive = visualWorkActive,
            progressInViewport = progressInViewport,
            isBuffering = isBuffering,
            hasRenderedFirstFrame = hasRenderedFirstFrame,
            centerLoadingUiState = centerLoadingUiState,
            pluginPlaybackActive = pluginPlaybackStatus.first,
            hideCenterPlayback = hideCenterPlayback,
            portraitFullscreenChrome = portraitFullscreenChrome,
            showPlayerChrome = showLowerPlayerChrome,
            endDrawerVisible = endDrawerVisible,
            landscapeCommentPanelVisible = landscapeCommentPanelVisible,
            effectiveIsPlaying = effectiveIsPlaying,
            onPlayPause = { togglePlayPause() },
            tabletopUpperHeight = tabletopUpperHeight,
            tabletopLowerTop = tabletopLowerTop,
            tabletopDeckActive = tabletopDeckActive,
            statusBarBackdropHeight = statusBarBackdropHeight,
            centerLoadingVisualState = centerLoadingVisualState,
            progressProvider = progressProvider,
        )

        val settingsUiStyle = com.android.purebilibili.core.theme.LocalAppUiStyle.current
        // 通用播放菜单使用媒体样式，更多操作面板单独继承应用设定。
        com.android.purebilibili.feature.video.ui.components.PlayerNativeMenuTheme {
        VideoShareSheetHost(
            payload = pendingVideoShare,
            glassSource = shareMenuSource,
            onDismiss = { pendingVideoShare = null },
        )

        OverlayQualitySpeedRatioMenus(
            context = context,
            scope = scope,
            showQualityMenu = showQualityMenu,
            onDismissQualityMenu = { showQualityMenu = false },
            qualityInMore = qualityInMore,
            qualityLabels = qualityLabels,
            qualityIds = qualityIds,
            switchableQualityIds = switchableQualityIds,
            currentQualityLabel = currentQualityLabel,
            isLoggedIn = isLoggedIn,
            isVip = isVip,
            onQualitySelected = onQualitySelected,
            showSpeedMenu = showSpeedMenu,
            onDismissSpeedMenu = { showSpeedMenu = false },
            speedInMore = speedInMore,
            currentSpeed = currentSpeed,
            onSpeedSelected = { speed ->
                currentSpeed = speed
                onPlaybackSpeedChange(speed)
            },
            showRatioMenu = showRatioMenu,
            onDismissRatioMenu = { showRatioMenu = false },
            simplifiedPortraitChrome = simplifiedPortraitChrome,
            currentAspectRatio = currentAspectRatio,
            onAspectRatioChange = onAspectRatioChange,
            actionSources = actionSources,
            actionAnchorBounds = actionAnchorBounds,
        )

        // --- 8.  [新增] 弹幕设置面板 ---
        if (showDanmakuSettings) {
            OverlayDanmakuSettingsHost(
                isFullscreen = isFullscreen,
                state = state,
                actions = actions,
                danmakuSource = danmakuSource,
                onShowDanmakuPool = onShowDanmakuPool?.let { action ->
                    {
                        showDanmakuSettings = false
                        action()
                    }
                },
                onDismiss = { showDanmakuSettings = false },
            )
        }

        // --- 9.  [新增] 视频设置面板 ---
        PlaybackCdnDiagnosticsSheet(
            showCdnDiagnosticsState = showCdnDiagnosticsState,
            screenHeightDp = configuration.screenHeightDp,
            cdnLineDiagnostics = cdnLineDiagnostics,
            isCdnProbing = isCdnProbing,
            cdnCount = cdnCount,
            onProbeCdnCandidates = onProbeCdnCandidates,
            onSwitchCdnTo = onSwitchCdnTo,
        )

        val bpxMenu = if ((showPortraitMore || showVideoSettings) && !isScreenLocked && bvid.isNotBlank()) {
            rememberBpxMenu(BpxActionTarget.PLAYER, bvid to cid, onComplete = {
                showPortraitMore = false
                showVideoSettings = false
                openAudioDialogDirectly = false
            }) {
                bpxVideoAction(
                    BpxActionTarget.PLAYER, bvid, state.currentAid, cid,
                    state.videoTitle.ifBlank { state.title }, state.videoOwnerName, state.videoOwnerMid,
                    durationSec = player.duration.takeIf { it > 0 }?.div(1000L),
                    positionMs = player.currentPosition,
                    page = currentPageIndex + 1,
                )
            }
        } else null
        if ((showPortraitMore || showPortraitMoreEditor) && bpxMenu?.showing != true) {
            OverlayPortraitMoreMenuHost(
                onBpxActions = bpxMenu?.showPicker,
                state = state,
                actions = actions,
                settingsUiStyle = settingsUiStyle,
                activeMoreSource = activeMoreSource,
                cachedPortraitMenuConfiguration = chromeSettings?.portraitMenu,
                showPortraitMore = showPortraitMore,
                showPortraitMoreEditor = showPortraitMoreEditor,
                onShowPortraitMoreChange = { showPortraitMore = it },
                onShowPortraitMoreEditorChange = { showPortraitMoreEditor = it },
                portraitFullscreenChrome = portraitFullscreenChrome,
                showDislikeAction = showDislikeAction,
                hasEpisodeEntry = hasEpisodeEntry,
                landscapeSidePanelsAvailable = landscapeSidePanelsAvailable,
                showFullscreenLockButton = showFullscreenLockButton,
                showFullscreenScreenshotButton = showFullscreenScreenshotButton,
                showCastButton = playerControlVisibility.showCastButton,
                sponsorPluginDisabled = sponsorPluginInfo?.enabled == false,
                showHeatmap = showHeatmap,
                onToggleHeatmap = { showHeatmap = !showHeatmap },
                onOpenPlayerSettings = ::openPlayerSettings,
                onShowDanmakuSettings = { showDanmakuSettings = true },
                onOpenVideoShareSheet = ::openVideoShareSheet,
                onShowEpisodeSourceMenu = { showEpisodeSourceMenu = true },
                onShowEpisodeMenu = {
                    showCollectionOnly = false
                    showEpisodeMenu = true
                },
                onNavigateEpisode = ::navigateEpisode,
                onRequestPortraitControlMenu = { portraitControlMenuRequest = it },
                onShowRatioMenu = { showRatioMenu = true },
                onShowChapterList = { showChapterList = true },
                onShowPortraitAiSummarySheet = { showPortraitAiSummarySheet = true },
                onCastClick = onCastClickAction,
                onShowEnableSponsorPlugin = { showEnableSponsorPlugin = true },
                onShowSponsorSegments = { showSponsorSegments = true },
            )
        }

        OverlayAudioRouteSwitchBanner(
            menuSession = menuSession,
            isFullscreen = isFullscreen,
            showVideoSettings = showVideoSettings,
            onOpenAudioDialog = {
                openAudioDialogDirectly = true
                showVideoSettings = true
            },
        )

        if (showVideoSettings && bpxMenu?.showing != true) {
            OverlayVideoSettingsPanelHost(
                onBpxActions = bpxMenu?.showPicker,
                context = context,
                scope = scope,
                state = state,
                actions = actions,
                settingsUiStyle = settingsUiStyle,
                activeMoreSource = activeMoreSource,
                customizeFullscreenMoreMenu = customizeFullscreenMoreMenu,
                fullscreenMenuConfiguration = fullscreenMenuConfiguration,
                topShortcutOnBar = topShortcutSelection?.entry?.takeIf {
                    topShortcutFitOnMenuOpen && onTopShortcutClick != null
                },
                bottomOverflowEntries = bottomOverflowEntries,
                onOpenMovedQualityMenu = openQualityMenu.takeIf { qualityInMore },
                onOpenMovedSpeedMenu = openSpeedMenu.takeIf { speedInMore },
                chapterDisplayMode = chapterDisplayMode,
                chapterBarPosition = chapterBarPosition,
                playerBoundsInWindow = playerBoundsInWindow,
                menuSession = menuSession,
                subtitleTools = subtitleTools,
                currentSpeed = currentSpeed,
                onCurrentSpeedChange = { currentSpeed = it },
                currentQualityLabel = currentQualityLabel,
                audioQualityLabel = audioQualityPresentation.currentLabel,
                openAudioDialogDirectly = openAudioDialogDirectly,
                effectiveProgressState = effectiveProgressState,
                onOpenClipStudio = { pos, dur ->
                    clipStudioInitialPositionMs = pos
                    clipStudioInitialDurationMs = dur
                    showClipStudioSheet = true
                },
                onShowPlaybackInfo = onShowPlaybackInfo,
                onCast = onCastClickAction.takeIf { playerControlVisibility.showCastButton },
                pipActionLabel = pipActionLabel,
                onOpenVideoShareSheet = ::openVideoShareSheet,
                playbackCompletionBehavior = playbackCompletionBehavior,
                completionOptions = completionOptions,
                completionLabels = completionLabels,
                onDismissInsightDetails = { showInsightDetails = false },
                onOpenDanmakuSettings = {
                    showVideoSettings = false
                    showDanmakuSettings = true
                },
                onDismiss = {
                    showVideoSettings = false
                    openAudioDialogDirectly = false
                },
            )
        }

        OverlaySecondarySheetsHost(
            context = context,
            scope = scope,
            state = state,
            actions = actions,
            showClipStudioSheet = showClipStudioSheet,
            onDismissClipStudioSheet = { showClipStudioSheet = false },
            clipStudioInitialPositionMs = clipStudioInitialPositionMs,
            clipStudioInitialDurationMs = clipStudioInitialDurationMs,
            effectiveProgressState = effectiveProgressState,
            showChapterList = showChapterList,
            onDismissChapterList = { showChapterList = false },
            displayedProgressProvider = displayedProgressProvider,
            commitChapterSeek = commitChapterSeek,
            playerBoundsInWindow = playerBoundsInWindow,
            showViewPointMarkers = showViewPointMarkers,
            chapterBarPosition = chapterBarPosition,
            onChapterVisibilityChange = onChapterVisibilityChange,
            showEpisodeSourceMenu = showEpisodeSourceMenu,
            onDismissEpisodeSourceMenu = { showEpisodeSourceMenu = false },
            externalPlaylistSource = externalPlaylistSource,
            simplifiedPortraitChrome = simplifiedPortraitChrome,
            episodeAnchorBounds = actionAnchorBounds[PlayerControlAnchor.EPISODES],
            episodeSource = actionSources[PlayerControlAnchor.EPISODES],
            moreSource = moreSource,
            onOpenPartsFromSourceMenu = {
                showCollectionOnly = false
                onDismissEndDrawer()
                if (landscapeCommentPanelVisible) onLandscapeCommentClick?.invoke()
                showVideoSettings = false
                showEpisodeMenu = true
            },
            showEpisodeMenu = showEpisodeMenu,
            onDismissEpisodeMenu = { showEpisodeMenu = false },
            showCollectionOnly = showCollectionOnly,
            collectionSession = collectionSession,
            contentActions = contentActions,
            showEnableSponsorPlugin = showEnableSponsorPlugin,
            enablingSponsorPlugin = enablingSponsorPlugin,
            onEnablingSponsorPluginChange = { enablingSponsorPlugin = it },
            onDismissEnableSponsorPlugin = { showEnableSponsorPlugin = false },
            showSponsorSegments = showSponsorSegments,
            onDismissSponsorSegments = { showSponsorSegments = false },
            sponsorSession = sponsorSession,
            commitSeek = commitSeek,
        )
        }

        OverlayEndDrawerAndAiSummaryHost(
            state = state,
            actions = actions,
            endDrawerCloseProgress = endDrawerCloseProgress,
            settingsUiStyle = settingsUiStyle,
            showPortraitAiSummarySheet = showPortraitAiSummarySheet,
            onDismissPortraitAiSummarySheet = { showPortraitAiSummarySheet = false },
        )

        PlayerCastPlaybackHost(
            player = player,
            scope = scope,
            currentAid = currentAid,
            cid = cid,
            currentQuality = currentQuality,
            currentVideoUrl = currentVideoUrl,
            currentAudioUrl = currentAudioUrl,
            currentEpId = currentEpId,
            videoTitle = videoTitle,
            videoOwnerName = videoOwnerName,
            pluginPlaybackState = pluginPlaybackState,
            isRemotePlaybackActive = pluginPlaybackStatus.first,
            nativePickerTheme = true,
            showCastDialogState = showCastDialogState,
            activeCastPluginState = activeCastPluginState,
            activeCastRouteState = activeCastRouteState,
            lastCastMediaSignatureState = lastCastMediaSignatureState,
            lastCastMediaUrlState = lastCastMediaUrlState,
        )


    }
}

@Composable
private fun OverlayQualitySpeedRatioMenus(
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    showQualityMenu: Boolean,
    onDismissQualityMenu: () -> Unit,
    qualityInMore: Boolean,
    qualityLabels: List<String>,
    qualityIds: List<Int>,
    switchableQualityIds: List<Int>,
    currentQualityLabel: String,
    isLoggedIn: Boolean,
    isVip: Boolean,
    onQualitySelected: (Int) -> Unit,
    showSpeedMenu: Boolean,
    onDismissSpeedMenu: () -> Unit,
    speedInMore: Boolean,
    currentSpeed: Float,
    onSpeedSelected: (Float) -> Unit,
    showRatioMenu: Boolean,
    onDismissRatioMenu: () -> Unit,
    simplifiedPortraitChrome: Boolean,
    currentAspectRatio: VideoAspectRatio,
    onAspectRatioChange: (VideoAspectRatio) -> Unit,
    actionSources: Map<PlayerControlAnchor, com.android.purebilibili.core.ui.components.AppGlassMenuSource>,
    actionAnchorBounds: Map<PlayerControlAnchor, androidx.compose.ui.unit.IntRect>,
) {
    if (showQualityMenu) {
        val anchor = PlayerControlAnchor.QUALITY.takeUnless { qualityInMore }
        val source = anchor?.let { actionSources[it] }
        CompositionLocalProvider(com.android.purebilibili.core.ui.components.LocalAppGlassMenuSource provides source) {
            QualitySelectionMenu(
                qualities = qualityLabels,
                qualityIds = qualityIds,
                switchableQualityIds = switchableQualityIds,
                currentQuality = currentQualityLabel,
                isLoggedIn = isLoggedIn,
                isVip = isVip,
                onQualitySelected = { index ->
                    onQualitySelected(index)
                    onDismissQualityMenu()
                },
                onDismiss = onDismissQualityMenu,
                useDialog = true,
                placement = if (anchor != null) PlayerListPopupPlacement.ANCHOR_END else PlayerListPopupPlacement.CENTER,
                anchorBounds = anchor?.let { actionAnchorBounds[it] },
            )
        }
    }

    if (showSpeedMenu) {
        val anchor = PlayerControlAnchor.SPEED.takeUnless { speedInMore }
        val source = anchor?.let { actionSources[it] }
        CompositionLocalProvider(com.android.purebilibili.core.ui.components.LocalAppGlassMenuSource provides source) {
            SpeedSelectionMenuDialog(
                currentSpeed = currentSpeed,
                onSpeedSelected = { speed ->
                    onSpeedSelected(speed)
                    scope.launch {
                        SettingsManager.setLastPlaybackSpeed(context, speed)
                    }
                    onDismissSpeedMenu()
                },
                onDismiss = onDismissSpeedMenu,
                placement = if (anchor != null) SpeedSelectionMenuPlacement.ANCHOR_END else SpeedSelectionMenuPlacement.CENTER,
                anchorBounds = anchor?.let { actionAnchorBounds[it] },
            )
        }
    }

    if (showRatioMenu) {
        CompositionLocalProvider(
            com.android.purebilibili.core.ui.components.LocalAppGlassMenuSource provides
                if (simplifiedPortraitChrome) null else actionSources[PlayerControlAnchor.RATIO]
        ) {
            AspectRatioMenu(
                currentRatio = currentAspectRatio,
                onRatioSelected = { ratio ->
                    onAspectRatioChange(ratio)
                    onDismissRatioMenu()
                },
                onDismiss = onDismissRatioMenu,
                placement = if (simplifiedPortraitChrome) PlayerListPopupPlacement.CENTER else PlayerListPopupPlacement.ANCHOR_END,
                anchorBounds = if (simplifiedPortraitChrome) null else actionAnchorBounds[PlayerControlAnchor.RATIO],
            )
        }
    }
}

@Composable
private fun BoxScope.OverlaySideAndCenterIndicatorsHost(
    context: android.content.Context,
    configuration: android.content.res.Configuration,
    state: VideoPlayerOverlayState,
    actions: VideoPlayerOverlayActions,
    sideButtonsHostModifier: Modifier,
    softwareOverloadBannerVisibleState: MutableState<Boolean>,
    isFullscreen: Boolean,
    showFullscreenLockButton: Boolean,
    isScreenLocked: Boolean,
    simplifiedPortraitChrome: Boolean,
    isVisible: Boolean,
    danmakuComposerVisible: Boolean,
    viewportIsLandscape: Boolean,
    fullscreenLockButtonState: FullscreenLockButtonVisualState,
    onLockToggle: () -> Unit,
    showFullscreenScreenshotButton: Boolean,
    onCaptureScreenshot: () -> Unit,
    overlayVisualPolicy: VideoPlayerOverlayVisualPolicy,
    bvid: String,
    cid: Long,
    currentQuality: Int,
    qualityIds: List<Int>,
    qualityLabels: List<String>,
    switchableQualityIds: List<Int>,
    suppressTransientOverlaysForTransition: Boolean,
    onQualitySelected: (Int) -> Unit,
    player: Player,
    isSeekScrubbing: Boolean,
    isQualitySwitching: Boolean,
    insightMode: com.android.purebilibili.core.store.player.PlayerSettingsStore.PlayerInsightMode,
    showInsightDetailsState: MutableState<Boolean>,
    diagnosticEvents: kotlinx.coroutines.flow.StateFlow<List<String>>?,
    playerDiagnosticLoggingEnabled: Boolean,
    drawerHazeState: HazeState?,
    progressState: State<PlayerProgress>,
    visualWorkActive: Boolean,
    progressInViewport: Boolean,
    isBuffering: Boolean,
    hasRenderedFirstFrame: Boolean,
    centerLoadingUiState: CenterLoadingUiState?,
    pluginPlaybackActive: Boolean,
    hideCenterPlayback: Boolean,
    portraitFullscreenChrome: Boolean,
    showPlayerChrome: Boolean,
    endDrawerVisible: Boolean,
    landscapeCommentPanelVisible: Boolean,
    effectiveIsPlaying: Boolean,
    onPlayPause: () -> Unit,
    tabletopUpperHeight: Dp?,
    tabletopLowerTop: Dp? = tabletopUpperHeight,
    tabletopDeckActive: Boolean = false,
    statusBarBackdropHeight: Dp,
    centerLoadingVisualState: CenterLoadingVisualState,
    progressProvider: () -> PlayerProgress,
) {
    Box(modifier = sideButtonsHostModifier) {
        if (isFullscreen && (showFullscreenLockButton || isScreenLocked) && (!simplifiedPortraitChrome || isScreenLocked)) {
            AnimatedVisibility(
                visible = (isVisible || tabletopDeckActive) && !danmakuComposerVisible,
                enter = fadeIn(OverlayControlFadeSpec),
                exit = fadeOut(OverlayControlFadeSpec),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .playerLockSafeArea(playerControlHorizontalInsets(isFullscreen, !viewportIsLandscape))
                    .padding(start = 4.dp),
            ) {
                FullscreenLockButton(
                    visualState = fullscreenLockButtonState,
                    onClick = onLockToggle,
                    cornerRadiusDp = 8,
                    iconSizeDp = 15,
                )
            }
        }

        if (isFullscreen && showFullscreenScreenshotButton && !simplifiedPortraitChrome) {
            AnimatedVisibility(
                visible = (isVisible || tabletopDeckActive) && !isScreenLocked && !danmakuComposerVisible,
                enter = fadeIn(OverlayControlFadeSpec),
                exit = fadeOut(OverlayControlFadeSpec),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(playerControlHorizontalInsets(isFullscreen, !viewportIsLandscape).only(WindowInsetsSides.End))
                    .padding(end = 4.dp),
            ) {
                PlayerSideButton(
                    icon = Icons.Outlined.Camera,
                    contentDescription = stringResource(R.string.vp_ov_screenshot),
                    onClick = onCaptureScreenshot,
                )
            }
        }
    }

    val topSecondaryOverlayPaddingTop = overlayVisualPolicy.statsTopPaddingDp.dp
    OverlayDiagnosticsAndInsightHost(
        context = context,
        configuration = configuration,
        state = state,
        actions = actions,
        softwareOverloadBannerVisibleState = softwareOverloadBannerVisibleState,
        bvid = bvid,
        cid = cid,
        currentQuality = currentQuality,
        qualityIds = qualityIds,
        qualityLabels = qualityLabels,
        switchableQualityIds = switchableQualityIds,
        isFullscreen = isFullscreen,
        isVisible = isVisible,
        isScreenLocked = isScreenLocked,
        suppressTransientOverlaysForTransition = suppressTransientOverlaysForTransition,
        onQualitySelected = onQualitySelected,
        player = player,
        isSeekScrubbing = isSeekScrubbing,
        isQualitySwitching = isQualitySwitching,
        insightMode = insightMode,
        showInsightDetailsState = showInsightDetailsState,
        diagnosticEvents = diagnosticEvents,
        playerDiagnosticLoggingEnabled = playerDiagnosticLoggingEnabled,
        drawerHazeState = drawerHazeState,
        progressState = progressState,
        visualWorkActive = visualWorkActive,
        topSecondaryOverlayPaddingTop = topSecondaryOverlayPaddingTop,
        overlayVisualPolicy = overlayVisualPolicy,
    )

    val loadingIndicatorsActive = visualWorkActive && progressInViewport
    val showRebufferingIndicator = loadingIndicatorsActive && shouldShowBufferingIndicator(
        isBuffering = isBuffering,
        isQualitySwitching = isQualitySwitching,
        playWhenReady = player.playWhenReady,
        hasRenderedFirstFrame = hasRenderedFirstFrame,
        suppressTransientOverlays = suppressTransientOverlaysForTransition,
    ) && centerLoadingUiState == null && !state.startupLoadingActive && !player.isPlaying
    val showCenterLoadingBadge = loadingIndicatorsActive && !pluginPlaybackActive &&
        !suppressTransientOverlaysForTransition &&
        !state.startupLoadingActive && !player.isPlaying && hasRenderedFirstFrame &&
        (showRebufferingIndicator || centerLoadingUiState != null)

    val showCenterPlaybackControl = !hideCenterPlayback && !portraitFullscreenChrome && showPlayerChrome &&
        (pluginPlaybackActive || player.playbackState == Player.STATE_READY ||
            player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_ENDED) &&
        !isSeekScrubbing && !endDrawerVisible && !landscapeCommentPanelVisible && !showInsightDetailsState.value

    OverlayBandwidthTelemetryBadge(
        visible = showPlayerChrome && visualWorkActive && !portraitFullscreenChrome &&
            !endDrawerVisible && !landscapeCommentPanelVisible && !showInsightDetailsState.value,
        player = player,
        topPadding = topSecondaryOverlayPaddingTop,
        modifier = Modifier.align(Alignment.TopCenter),
    )

    CenterPlaybackControl(
        visible = showCenterPlaybackControl,
        loading = showCenterLoadingBadge,
        isPlaying = effectiveIsPlaying,
        onPlayPause = onPlayPause,
        diameter = if (isFullscreen) 72.dp else 56.dp,
        modifier = if (tabletopLowerTop != null) {
            Modifier.padding(top = tabletopLowerTop, bottom = 72.dp)
        } else {
            Modifier
        },
        viewportTopInset = if (isFullscreen || tabletopUpperHeight != null) 0.dp else statusBarBackdropHeight,
    )

    val centerIndicatorHostModifier = if (tabletopUpperHeight != null) {
        Modifier.align(Alignment.TopCenter).fillMaxWidth().height(tabletopUpperHeight)
    } else {
        Modifier.fillMaxSize()
    }
    val centerBufferingSlot = resolveCenterBufferingSlotState(
        loadingIndicatorsActive = loadingIndicatorsActive,
        showCenterPlaybackControl = showCenterPlaybackControl,
        startupLoadingActive = state.startupLoadingActive,
        hasRenderedFirstFrame = hasRenderedFirstFrame,
        showRebufferingIndicator = showRebufferingIndicator,
        centerLoadingUiState = centerLoadingUiState,
        isQualitySwitching = isQualitySwitching,
    )
    var lastCenterBufferingSlot by remember { mutableStateOf<CenterBufferingSlotState?>(null) }
    if (centerBufferingSlot != null) {
        lastCenterBufferingSlot = centerBufferingSlot
    }
    Box(modifier = centerIndicatorHostModifier, contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = centerBufferingSlot != null,
            enter = EnterTransition.None,
            exit = fadeOut(OverlayControlFadeSpec),
        ) {
            if (!loadingIndicatorsActive || showCenterPlaybackControl || state.startupLoadingActive || !hasRenderedFirstFrame) {
                return@AnimatedVisibility
            }
            val networkSpeedBytesPerSecond = rememberPlaybackNetworkSpeed(state.player)
            when (val activeSlot = centerBufferingSlot ?: lastCenterBufferingSlot ?: return@AnimatedVisibility) {
                CenterBufferingSlotState.Rebuffering -> {
                    BiliTvBufferingIndicator(
                        tint = centerLoadingVisualState.indicatorColor,
                        networkSpeedBytesPerSecond = networkSpeedBytesPerSecond,
                        bufferedProvider = { progressProvider().buffered },
                    )
                }
                is CenterBufferingSlotState.DetailedLoading -> {
                    Box(modifier = Modifier.padding(overlayVisualPolicy.qualitySwitchOuterPaddingDp.dp)) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(
                                horizontal = overlayVisualPolicy.qualitySwitchContentHorizontalPaddingDp.dp,
                                vertical = overlayVisualPolicy.qualitySwitchContentVerticalPaddingDp.dp,
                            ),
                        ) {
                            BiliTvAnimatedBufferingIndicator(tint = centerLoadingVisualState.indicatorColor)
                            Spacer(modifier = Modifier.height(overlayVisualPolicy.qualitySwitchContentSpacingDp.dp))
                            AppText(
                                text = activeSlot.primaryText,
                                color = centerLoadingVisualState.primaryTextColor,
                                fontSize = overlayVisualPolicy.qualitySwitchMessageFontSp.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            activeSlot.secondaryText?.let { secondaryText ->
                                Spacer(modifier = Modifier.height(6.dp))
                                AppText(
                                    text = secondaryText,
                                    color = centerLoadingVisualState.secondaryTextColor,
                                    fontSize = (overlayVisualPolicy.qualitySwitchMessageFontSp - 1).sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            formatPlaybackNetworkSpeed(networkSpeedBytesPerSecond)?.let { speedLabel ->
                                Spacer(modifier = Modifier.height(6.dp))
                                AppText(
                                    text = speedLabel,
                                    color = centerLoadingVisualState.indicatorColor,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayPortraitMoreMenuHost(
    onBpxActions: (() -> Unit)?,
    state: VideoPlayerOverlayState,
    actions: VideoPlayerOverlayActions,
    settingsUiStyle: com.android.purebilibili.core.theme.AppUiStyle,
    activeMoreSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource,
    cachedPortraitMenuConfiguration: PlayerMenuConfiguration?,
    showPortraitMore: Boolean,
    showPortraitMoreEditor: Boolean,
    onShowPortraitMoreChange: (Boolean) -> Unit,
    onShowPortraitMoreEditorChange: (Boolean) -> Unit,
    portraitFullscreenChrome: Boolean,
    showDislikeAction: Boolean,
    hasEpisodeEntry: Boolean,
    landscapeSidePanelsAvailable: Boolean,
    showFullscreenLockButton: Boolean,
    showFullscreenScreenshotButton: Boolean,
    showCastButton: Boolean,
    sponsorPluginDisabled: Boolean,
    showHeatmap: Boolean,
    onToggleHeatmap: () -> Unit,
    onOpenPlayerSettings: () -> Unit,
    onShowDanmakuSettings: () -> Unit,
    onOpenVideoShareSheet: () -> Unit,
    onShowEpisodeSourceMenu: () -> Unit,
    onShowEpisodeMenu: () -> Unit,
    onNavigateEpisode: (Boolean) -> Unit,
    onRequestPortraitControlMenu: (PlayerControlAnchor) -> Unit,
    onShowRatioMenu: () -> Unit,
    onShowChapterList: () -> Unit,
    onShowPortraitAiSummarySheet: () -> Unit,
    onCastClick: () -> Unit,
    onShowEnableSponsorPlugin: () -> Unit,
    onShowSponsorSegments: () -> Unit,
) {
    val menuConfiguration = rememberPlayerMenuConfiguration(PlayerMenuStore.PORTRAIT)
        ?: cachedPortraitMenuConfiguration
    val lfmtPortraitMenuCtx = androidx.compose.ui.platform.LocalContext.current
    val localizedPortraitTitles = PortraitMoreMenuEntry.entries.associateWith { it.localizedMenuEntryTitle() }
    val actionsByEntry = buildMap<PortraitMoreMenuEntry, PlayerMenuAction> {
        fun add(
            entry: PortraitMoreMenuEntry,
            title: String = localizedPortraitTitles.getValue(entry),
            currentValue: String? = null,
            action: () -> Unit,
        ) {
            put(entry, PlayerMenuAction(title, action, currentValue))
        }

        if (portraitFullscreenChrome) {
            actions.onEnterCleanScreen?.let { add(PortraitMoreMenuEntry.CLEAN_SCREEN, action = it) }
            actions.onTogglePortraitSingleTapAction?.let { toggle ->
                add(
                    PortraitMoreMenuEntry.SINGLE_TAP_ACTION,
                    currentValue = state.portraitSingleTapAction.label,
                    action = toggle,
                )
            }
            actions.onOpenVideoDetails?.let { add(PortraitMoreMenuEntry.DETAILS, action = it) }
        }
        add(PortraitMoreMenuEntry.PLAYER_SETTINGS, action = onOpenPlayerSettings)
        add(
            PortraitMoreMenuEntry.DANMAKU_TOGGLE,
            currentValue = state.danmakuEnabled.playerMenuToggleValue(lfmtPortraitMenuCtx),
            action = actions.onDanmakuToggle,
        )
        add(PortraitMoreMenuEntry.SEND_DANMAKU, action = actions.onDanmakuInputClick)
        add(PortraitMoreMenuEntry.DANMAKU_SETTINGS, action = onShowDanmakuSettings)
        if (state.bvid.isNotBlank()) {
            if (portraitFullscreenChrome) {
                actions.onNotInterested?.let { add(PortraitMoreMenuEntry.NOT_INTERESTED, action = it) }
            }
            if (showDislikeAction) {
                add(
                    PortraitMoreMenuEntry.DISLIKE,
                    currentValue = stringResource(R.string.vp_ov_disliked).takeIf { state.isDisliked },
                    action = actions.onDislike,
                )
            }
            if (!portraitFullscreenChrome) {
                add(
                    PortraitMoreMenuEntry.COIN,
                    currentValue = stringResource(R.string.vp_ov_coined).takeIf { state.isCoined },
                    action = actions.onCoin,
                )
                val likeValue = if (state.likeStatusKnown) {
                    stringResource(if (state.isLiked) R.string.vp_ov_liked else R.string.vp_ov_not_liked)
                } else null
                add(PortraitMoreMenuEntry.LIKE, currentValue = likeValue, action = actions.onToggleLike)
                add(PortraitMoreMenuEntry.FAVORITE, action = actions.onToggleFavorite)
                add(PortraitMoreMenuEntry.SHARE) { actions.onShare?.invoke() ?: onOpenVideoShareSheet() }
            }
        }
        if (hasEpisodeEntry) {
            add(PortraitMoreMenuEntry.EPISODES) {
                when {
                    state.hasExternalPlaylist && state.pages.size > 1 -> onShowEpisodeSourceMenu()
                    state.hasExternalPlaylist -> actions.onExternalPlaylistClick()
                    else -> onShowEpisodeMenu()
                }
            }
            add(PortraitMoreMenuEntry.PREVIOUS_EPISODE) { onNavigateEpisode(false) }
            add(PortraitMoreMenuEntry.NEXT_EPISODE) { onNavigateEpisode(true) }
        }
        if (state.subtitleControlState.trackAvailable) {
            add(
                PortraitMoreMenuEntry.SUBTITLES,
                currentValue = state.subtitleControlState.enabled.playerMenuToggleValue(lfmtPortraitMenuCtx),
            ) {
                onRequestPortraitControlMenu(PlayerControlAnchor.SUBTITLE)
            }
        }
        val translations = state.aiAudioInfo?.items.orEmpty()
        if (translations.isNotEmpty()) {
            val translationValue = if (state.currentAudioLang.isNullOrBlank()) {
                stringResource(R.string.vp_dm_off)
            } else {
                translations.firstOrNull { it.langCode == state.currentAudioLang }?.langDoc
            }
            add(PortraitMoreMenuEntry.TRANSLATION, currentValue = translationValue) {
                onRequestPortraitControlMenu(PlayerControlAnchor.TRANSLATION)
            }
        }
        add(
            PortraitMoreMenuEntry.ASPECT_RATIO,
            currentValue = state.currentAspectRatio.localizedDisplayName(),
            action = onShowRatioMenu,
        )
        if (state.viewPoints.isNotEmpty()) add(PortraitMoreMenuEntry.CHAPTERS, action = onShowChapterList)
        if (state.pbpRidgeSamples.isNotEmpty()) {
            add(
                PortraitMoreMenuEntry.HEATMAP,
                currentValue = showHeatmap.playerMenuToggleValue(lfmtPortraitMenuCtx),
                action = onToggleHeatmap,
            )
        }
        if (landscapeSidePanelsAvailable && state.relatedVideos.isNotEmpty()) {
            add(PortraitMoreMenuEntry.RELATED) { actions.onShowEndDrawer(0) }
        }
        if (state.bvid.isNotBlank()) {
            add(PortraitMoreMenuEntry.AI_SUMMARY, action = onShowPortraitAiSummarySheet)
        }
        if (state.isFullscreen) add(PortraitMoreMenuEntry.LANDSCAPE, action = actions.onToggleFullscreen)
        if (showCastButton) add(PortraitMoreMenuEntry.CAST, action = onCastClick)
        add(PortraitMoreMenuEntry.PIP, action = actions.onPipClick)
        if (state.isFullscreen && showFullscreenLockButton) add(PortraitMoreMenuEntry.LOCK, action = actions.onLockToggle)
        if (state.isFullscreen && showFullscreenScreenshotButton) {
            add(PortraitMoreMenuEntry.SCREENSHOT, action = actions.onCaptureScreenshot)
        }
        if (state.sponsorContributionAvailable) {
            add(PortraitMoreMenuEntry.SPONSOR_CONTRIBUTE, action = actions.onOpenSponsorContributionEditor)
        } else if (state.isFullscreen && state.bvid.isNotBlank() && sponsorPluginDisabled) {
            add(PortraitMoreMenuEntry.SPONSOR_ENABLE, action = onShowEnableSponsorPlugin)
        }
        if (state.sponsorSegmentInfo.isNotEmpty()) {
            add(PortraitMoreMenuEntry.SPONSOR_SEGMENTS, action = onShowSponsorSegments)
        }
        add(PortraitMoreMenuEntry.HOME, action = actions.onHomeClick)
    }

    if (showPortraitMoreEditor) {
        com.android.purebilibili.feature.video.ui.components.PlayerNativeMenuTheme(settingsUiStyle) {
            PlayerMenuEditorPanel(
                store = PlayerMenuStore.PORTRAIT,
                configuration = menuConfiguration,
                defaultEntries = PortraitMoreMenuEntry.entries,
                availableEntries = actionsByEntry.keys,
                onReturnToMenu = {
                    onShowPortraitMoreEditorChange(false)
                    onShowPortraitMoreChange(true)
                },
                onDismiss = { onShowPortraitMoreEditorChange(false) },
            )
        }
    } else if (showPortraitMore) {
        val displayConfiguration = menuConfiguration
            ?: PlayerMenuConfiguration(hidden = PlayerMenuStore.PORTRAIT.defaultHidden)
        val entries = displayConfiguration.visibleEntries(PortraitMoreMenuEntry.entries, actionsByEntry.keys)
        val optionCount = entries.size + if (onBpxActions == null) 1 else 2
        com.android.purebilibili.feature.video.ui.components.PlayerSelectionPopup(
            title = stringResource(R.string.common_more),
            showTitle = false,
            source = activeMoreSource,
            placement = PlayerListPopupPlacement.ANCHOR_END,
            anchorBounds = activeMoreSource.anchorBounds?.let { bounds ->
                IntRect(
                    bounds.left.roundToInt(),
                    bounds.top.roundToInt(),
                    bounds.right.roundToInt(),
                    bounds.bottom.roundToInt(),
                )
            },
            onDismissRequest = { onShowPortraitMoreChange(false) },
        ) {
            com.android.purebilibili.feature.video.ui.components.PlayerSelectionItem(
                text = PLAYER_MENU_EDITOR_TITLE,
                index = 0,
                optionCount = optionCount,
                onClick = {
                    onShowPortraitMoreChange(false)
                    onShowPortraitMoreEditorChange(true)
                },
            )
            entries.forEachIndexed { index, entry ->
                val action = actionsByEntry.getValue(entry)
                key(entry.id) {
                    com.android.purebilibili.feature.video.ui.components.PlayerSelectionItem(
                        text = action.title,
                        summary = action.currentValue,
                        index = index + 1,
                        optionCount = optionCount,
                        onClick = {
                            onShowPortraitMoreChange(false)
                            action.run()
                        },
                    )
                }
            }
            if (onBpxActions != null) {
                com.android.purebilibili.feature.video.ui.components.PlayerSelectionItem(
                    text = stringResource(R.string.bpx_actions),
                    index = optionCount - 1,
                    optionCount = optionCount,
                    dismissOnClick = false,
                    onClick = onBpxActions,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.OverlayAudioRouteSwitchBanner(
    menuSession: PiliPlayerMenuSession,
    isFullscreen: Boolean,
    showVideoSettings: Boolean,
    onOpenAudioDialog: () -> Unit,
) {
    var lastObservedAudioRouteBadge by remember { mutableStateOf(menuSession.audioOutputBadge) }
    var routeSwitchBannerText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(menuSession.audioOutputBadge) {
        val currentBadge = menuSession.audioOutputBadge
        if (currentBadge != null && lastObservedAudioRouteBadge != null && currentBadge != lastObservedAudioRouteBadge) {
            val summary = buildList {
                add(currentBadge)
                if (menuSession.audioEffectPreset != com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.OFF) {
                    add(menuSession.audioEffectPreset.label)
                }
                com.android.purebilibili.core.player.audio.formatBluetoothAvSyncBadge(menuSession.audioSyncOffsetMs)?.let(::add)
            }.joinToString(" · ")
            lastObservedAudioRouteBadge = currentBadge
            routeSwitchBannerText = summary
            kotlinx.coroutines.delay(2800L)
            if (routeSwitchBannerText == summary) {
                routeSwitchBannerText = null
            }
        }
        lastObservedAudioRouteBadge = currentBadge
    }

    AnimatedVisibility(
        visible = routeSwitchBannerText != null && !showVideoSettings,
        enter = fadeIn(androidx.compose.animation.core.tween(180)) +
            slideInVertically(androidx.compose.animation.core.tween(200)) { -it / 2 },
        exit = fadeOut(androidx.compose.animation.core.tween(180)) +
            slideOutVertically(androidx.compose.animation.core.tween(180)) { -it / 2 },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = if (isFullscreen) 18.dp else 12.dp),
    ) {
        val bannerText = routeSwitchBannerText ?: return@AnimatedVisibility
        com.android.purebilibili.core.ui.components.AppSurface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            shadowElevation = 4.dp,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable {
                    routeSwitchBannerText = null
                    onOpenAudioDialog()
                },
        ) {
            Text(
                text = bannerText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun OverlayVideoSettingsPanelHost(
    onBpxActions: (() -> Unit)?,
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    state: VideoPlayerOverlayState,
    actions: VideoPlayerOverlayActions,
    settingsUiStyle: com.android.purebilibili.core.theme.AppUiStyle,
    activeMoreSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource,
    customizeFullscreenMoreMenu: Boolean,
    fullscreenMenuConfiguration: PlayerMenuConfiguration?,
    topShortcutOnBar: com.android.purebilibili.feature.video.ui.components.FullscreenMoreMenuEntry?,
    bottomOverflowEntries: Set<com.android.purebilibili.feature.video.ui.components.FullscreenMoreMenuEntry>,
    onOpenMovedQualityMenu: (() -> Unit)?,
    onOpenMovedSpeedMenu: (() -> Unit)?,
    chapterDisplayMode: ChapterDisplayMode,
    chapterBarPosition: ChapterBarPosition,
    playerBoundsInWindow: IntRect?,
    menuSession: PiliPlayerMenuSession,
    subtitleTools: com.android.purebilibili.feature.video.subtitle.PiliSubtitleTools,
    currentSpeed: Float,
    onCurrentSpeedChange: (Float) -> Unit,
    currentQualityLabel: String,
    audioQualityLabel: String?,
    openAudioDialogDirectly: Boolean,
    effectiveProgressState: State<PlayerProgress>,
    onOpenClipStudio: (Long, Long) -> Unit,
    onShowPlaybackInfo: () -> Unit,
    onCast: (() -> Unit)?,
    pipActionLabel: String,
    onOpenVideoShareSheet: () -> Unit,
    playbackCompletionBehavior: com.android.purebilibili.core.store.PlaybackCompletionBehavior,
    completionOptions: List<com.android.purebilibili.core.store.PlaybackCompletionBehavior>,
    completionLabels: List<String>,
    onDismissInsightDetails: () -> Unit,
    onOpenDanmakuSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    CompositionLocalProvider(com.android.purebilibili.core.ui.components.LocalAppGlassMenuSource provides activeMoreSource) {
        VideoSettingsPanel(
            onBpxActions = onBpxActions,
            uiStyle = settingsUiStyle,
            customizeFullscreenMoreMenu = customizeFullscreenMoreMenu,
            menuConfiguration = fullscreenMenuConfiguration,
            topShortcutOnBar = topShortcutOnBar,
            bottomControlOverflowEntries = bottomOverflowEntries,
            onOpenMovedQualityMenu = onOpenMovedQualityMenu,
            onOpenMovedSpeedMenu = onOpenMovedSpeedMenu,
            playerDiagnosticsEnabled = state.insightMode != PlayerSettingsStore.PlayerInsightMode.OFF,
            onPlayerDiagnosticsChange = { enabled ->
                if (!enabled) onDismissInsightDetails()
                scope.launch {
                    SettingsManager.setPlayerInsightMode(
                        context,
                        if (enabled) PlayerSettingsStore.PlayerInsightMode.ALWAYS else PlayerSettingsStore.PlayerInsightMode.OFF,
                    )
                }
            },
            chapterDisplayMode = chapterDisplayMode,
            onChapterDisplayModeChange = { mode ->
                scope.launch { SettingsManager.setChapterDisplayMode(context, mode) }
            },
            chapterBarPosition = chapterBarPosition,
            onChapterBarPositionChange = { position ->
                scope.launch { SettingsManager.setChapterBarPosition(context, position) }
            },
            isFullscreen = state.isFullscreen,
            playerBounds = playerBoundsInWindow,
            sleepTimerMinutes = menuSession.sleepTimerMinutes,
            onSleepTimerChange = menuSession.onSleepTimerChange,
            abLoopState = state.abLoopState,
            onSetAbLoopPointA = actions.onSetAbLoopPointA,
            onSetAbLoopPointB = actions.onSetAbLoopPointB,
            onClearAbLoop = actions.onClearAbLoop,
            sleepWaitForCurrentVideoEnd = menuSession.sleepWaitForCurrentVideoEnd,
            onSleepWaitForCurrentVideoEndChange = menuSession.onSleepWaitForCurrentVideoEndChange,
            sleepExitApp = menuSession.sleepExitApp,
            onSleepExitAppChange = menuSession.onSleepExitAppChange,
            onReload = actions.onReloadVideo,
            onDanmakuSettingsClick = onOpenDanmakuSettings,
            onShowDanmakuPool = actions.onShowDanmakuPool?.let { action ->
                {
                    onDismiss()
                    action()
                }
            },
            currentQualityLabel = currentQualityLabel,
            qualityLabels = state.qualityLabels,
            qualityIds = state.qualityIds,
            switchableQualityIds = state.switchableQualityIds,
            isLoggedIn = state.isLoggedIn,
            isVip = state.isVip,
            onQualitySelected = { index ->
                actions.onQualitySelected(index)
                onDismiss()
            },
            currentSpeed = currentSpeed,
            onSpeedChange = { speed ->
                onCurrentSpeedChange(speed)
                actions.onPlaybackSpeedChange?.invoke(speed)
                scope.launch {
                    SettingsManager.setLastPlaybackSpeed(context, speed)
                }
            },
            isFlippedHorizontal = state.isFlippedHorizontal,
            isFlippedVertical = state.isFlippedVertical,
            videoScale = state.videoScale,
            onFlipHorizontal = actions.onFlipHorizontal,
            onFlipVertical = actions.onFlipVertical,
            onVideoScaleChange = actions.onVideoScaleChange,
            isAudioOnly = state.isAudioOnly,
            onAudioOnlyToggle = actions.onAudioOnlyToggle,
            currentCdnIndex = state.currentCdnIndex,
            cdnCount = state.cdnCount,
            cdnLineDiagnostics = state.cdnLineDiagnostics,
            isCdnProbing = state.isCdnProbing,
            onSwitchCdn = actions.onSwitchCdn,
            onSwitchCdnTo = { index ->
                actions.onSwitchCdnTo(index)
                onDismiss()
            },
            onProbeCdnCandidates = actions.onProbeCdnCandidates,
            cdnServiceLabels = menuSession.cdnServiceLabels,
            currentCdnServiceIndex = menuSession.currentCdnServiceIndex,
            onCdnServiceSelected = menuSession.onCdnServiceSelected,
            currentCodec = state.currentCodec,
            playingVideoCodec = menuSession.playingVideoCodec,
            availableCodecIds = state.availableCodecIds,
            onCodecChange = { codec ->
                actions.onCodecChange(codec)
                onDismiss()
            },
            currentSecondCodec = state.currentSecondCodec,
            onSecondCodecChange = { codec ->
                actions.onSecondCodecChange(codec)
                onDismiss()
            },
            currentAudioQuality = state.currentAudioQuality,
            audioQualityValue = audioQualityLabel,
            availableAudioQualities = state.availableAudioQualities,
            onAudioQualityChange = { quality ->
                actions.onAudioQualityChange(quality)
                onDismiss()
            },
            anime4kEnabled = state.anime4kEnabled,
            anime4kAvailable = state.anime4kAvailable,
            anime4kBypassReason = state.anime4kBypassReason,
            videoEnhancementAlgorithm = state.videoEnhancementAlgorithm,
            anime4kPreset = state.anime4kPreset,
            fsrSharpness = state.fsrSharpness,
            onAnime4kToggle = actions.onAnime4kToggle,
            onVideoEnhancementAlgorithmChange = actions.onVideoEnhancementAlgorithmChange,
            onAnime4kPresetChange = actions.onAnime4kPresetChange,
            onFsrSharpnessChange = actions.onFsrSharpnessChange,
            aiAudioInfo = state.aiAudioInfo,
            currentAudioLang = state.currentAudioLang,
            onAudioLangChange = { lang ->
                actions.onAudioLangChange(lang)
                onDismiss()
            },
            onSaveCover = actions.onSaveCover,
            onCaptureScreenshot = { actions.onCaptureScreenshot() },
            onDownloadAudio = { actions.onDownloadAudio() },
            onOpenClipStudio = if (state.currentVideoUrl.isNotBlank() || state.currentAudioUrl.isNotBlank()) {
                {
                    onOpenClipStudio(effectiveProgressState.value.current, effectiveProgressState.value.duration)
                }
            } else null,
            onOpenInAdjacentWindow = if (
                state.bvid.isNotBlank() &&
                com.android.purebilibili.core.ui.adaptive.canLaunchAdjacentMultiInstance(
                    isLargeScreen = com.android.purebilibili.core.util.LocalWindowSizeClass.current.isTablet,
                    isInMultiWindowMode = com.android.purebilibili.core.ui.adaptive.isActivityMultiWindowCompat(context),
                ) &&
                !com.android.purebilibili.core.ui.adaptive.shouldSkipAdjacentSelfRelaunch(
                    isCallerAdjacentWindow = (context.findActivity() as? com.android.purebilibili.feature.video.VideoActivity)?.isAdjacentWindow == true,
                    callerBvid = (context.findActivity() as? com.android.purebilibili.feature.video.VideoActivity)?.currentOwnedVideoBvid,
                    targetBvid = state.bvid,
                )
            ) {
                {
                    com.android.purebilibili.core.ui.adaptive.launchVideoInAdjacentWindow(
                        context = context,
                        bvid = state.bvid,
                        cid = state.cid,
                        title = state.title,
                        coverUrl = state.coverUrl,
                        resumePositionMs = effectiveProgressState.value.current.coerceAtLeast(0L),
                    )
                }
            } else null,
            onWatchLater = menuSession.onWatchLater,
            onShowNotes = menuSession.onShowNotes,
            onDownloadVideo = menuSession.onDownloadVideo,
            onEditPlayUrl = menuSession.onEditPlayUrl,
            onReport = menuSession.onReport,
            onSubtitleSettings = subtitleTools.onSubtitleSettings,
            subtitleValue = state.subtitleControlState.enabled
                .playerMenuToggleValue(androidx.compose.ui.platform.LocalContext.current)
                .takeIf { state.subtitleControlState.trackAvailable },
            onLoadSubtitle = subtitleTools.onLoadSubtitle,
            onSaveSubtitle = subtitleTools.onSaveSubtitle.takeIf { state.subtitleControlState.trackAvailable },
            onShowPlaybackInfo = onShowPlaybackInfo,
            onCast = onCast,
            onEnterPip = actions.onPipClick,
            enterPipLabel = pipActionLabel,
            onShare = { actions.onShare?.invoke() ?: onOpenVideoShareSheet() },
            playerVolume = menuSession.playerVolume,
            onPlayerVolumeChange = menuSession.onPlayerVolumeChange,
            playerVolumeUnavailableReason = menuSession.playerVolumeUnavailableReason,
            audioEffectPreset = menuSession.audioEffectPreset,
            onAudioEffectPresetChange = menuSession.onAudioEffectPresetChange,
            spatialAudioBadge = menuSession.spatialAudioBadge,
            audioOutputBadge = menuSession.audioOutputBadge,
            audioOutputIdentity = menuSession.audioOutputIdentity,
            monoAudioEnabled = menuSession.monoAudioEnabled,
            onMonoAudioEnabledChange = menuSession.onMonoAudioEnabledChange,
            bluetoothSafeGainEnabled = menuSession.bluetoothSafeGainEnabled,
            onBluetoothSafeGainEnabledChange = menuSession.onBluetoothSafeGainEnabledChange,
            bluetoothDisconnectRewindEnabled = menuSession.bluetoothDisconnectRewindEnabled,
            onBluetoothDisconnectRewindEnabledChange = menuSession.onBluetoothDisconnectRewindEnabledChange,
            bluetoothMediaButtonBehavior = menuSession.bluetoothMediaButtonBehavior,
            onBluetoothMediaButtonBehaviorChange = menuSession.onBluetoothMediaButtonBehaviorChange,
            audioSyncOffsetMs = menuSession.audioSyncOffsetMs,
            onAudioSyncOffsetMsChange = menuSession.onAudioSyncOffsetMsChange,
            bluetoothHeadphoneHiResPolicyEnabled = menuSession.bluetoothHeadphoneHiResPolicyEnabled,
            onBluetoothHeadphoneHiResPolicyEnabledChange = menuSession.onBluetoothHeadphoneHiResPolicyEnabledChange,
            initialOpenAudioDialog = openAudioDialogDirectly,
            isBackgroundPlaybackEnabled = menuSession.isBackgroundPlaybackEnabled,
            onBackgroundPlaybackChange = menuSession.onBackgroundPlaybackChange,
            playbackOrderLabel = playbackCompletionBehavior.label,
            playbackOrderOptions = completionLabels,
            onPlaybackOrderChange = { index ->
                completionOptions.getOrNull(index)?.let { behavior ->
                    scope.launch { SettingsManager.setPlaybackCompletionBehavior(context, behavior) }
                }
            },
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun OverlaySecondarySheetsHost(
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    state: VideoPlayerOverlayState,
    actions: VideoPlayerOverlayActions,
    showClipStudioSheet: Boolean,
    onDismissClipStudioSheet: () -> Unit,
    clipStudioInitialPositionMs: Long,
    clipStudioInitialDurationMs: Long,
    effectiveProgressState: State<PlayerProgress>,
    showChapterList: Boolean,
    onDismissChapterList: () -> Unit,
    displayedProgressProvider: () -> PlayerProgress,
    commitChapterSeek: (Long) -> Unit,
    playerBoundsInWindow: IntRect?,
    showViewPointMarkers: Boolean,
    chapterBarPosition: ChapterBarPosition,
    onChapterVisibilityChange: (Boolean) -> Unit,
    showEpisodeSourceMenu: Boolean,
    onDismissEpisodeSourceMenu: () -> Unit,
    externalPlaylistSource: com.android.purebilibili.feature.video.player.ExternalPlaylistSource,
    simplifiedPortraitChrome: Boolean,
    episodeAnchorBounds: IntRect?,
    episodeSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource?,
    moreSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource,
    onOpenPartsFromSourceMenu: () -> Unit,
    showEpisodeMenu: Boolean,
    onDismissEpisodeMenu: () -> Unit,
    showCollectionOnly: Boolean,
    collectionSession: PiliCollectionMenuSession,
    contentActions: com.android.purebilibili.feature.video.player.PiliVideoContentActions,
    showEnableSponsorPlugin: Boolean,
    enablingSponsorPlugin: Boolean,
    onEnablingSponsorPluginChange: (Boolean) -> Unit,
    onDismissEnableSponsorPlugin: () -> Unit,
    showSponsorSegments: Boolean,
    onDismissSponsorSegments: () -> Unit,
    sponsorSession: PiliSponsorMenuSession,
    commitSeek: (Long) -> Unit,
) {
    if (showClipStudioSheet) {
        com.android.purebilibili.feature.video.clip.VideoClipStudioSheet(
            videoTitle = state.title,
            videoUrl = state.currentVideoUrl,
            audioUrl = state.currentAudioUrl,
            initialPositionMs = clipStudioInitialPositionMs,
            totalDurationMs = clipStudioInitialDurationMs.takeIf { it > 0L }
                ?: effectiveProgressState.value.duration,
            onDismiss = onDismissClipStudioSheet,
        )
    }

    if (showChapterList && state.viewPoints.isNotEmpty()) {
        OverlayChapterListPanel(
            viewPoints = state.viewPoints,
            progressProvider = displayedProgressProvider,
            onSeek = commitChapterSeek,
            onDismiss = onDismissChapterList,
            isFullscreen = state.isFullscreen,
            playerBounds = playerBoundsInWindow,
            showViewPoints = showViewPointMarkers,
            onShowViewPointsChange = onChapterVisibilityChange,
            chapterBarPosition = chapterBarPosition,
            onChapterBarPositionChange = { position ->
                scope.launch { SettingsManager.setChapterBarPosition(context, position) }
            },
        )
    }

    if (showEpisodeSourceMenu) {
        PlayerEpisodeSourceMenu(
            externalPlaylistTitle = com.android.purebilibili.feature.video.screen
                .resolveExternalPlaylistQueueTitle(externalPlaylistSource),
            isFullscreen = state.isFullscreen,
            anchorBounds = if (simplifiedPortraitChrome) null else episodeAnchorBounds,
            source = if (simplifiedPortraitChrome) moreSource else episodeSource,
            onDismiss = onDismissEpisodeSourceMenu,
            onPartsClick = onOpenPartsFromSourceMenu,
            onExternalPlaylistClick = actions.onExternalPlaylistClick,
        )
    }

    if (showEpisodeMenu) {
        val episodeMenuSession = if (showCollectionOnly && state.pages.size > 1) {
            rememberPiliCollectionMenuSession(state.ugcSeason, state.bvid, state.cid, loadSubscription = state.isLoggedIn)
        } else collectionSession
        PlayerEpisodeMenu(
            pages = if (showCollectionOnly) emptyList() else state.pages,
            currentPageIndex = state.currentPageIndex,
            ugcSeason = state.ugcSeason.takeUnless { state.hasExternalPlaylist && !showCollectionOnly },
            currentBvid = state.bvid,
            currentCid = state.cid,
            isFullscreen = state.isFullscreen,
            playerBounds = playerBoundsInWindow,
            cover = state.coverUrl,
            isReversed = episodeMenuSession.isReversed,
            onReverse = episodeMenuSession.onReverse,
            isSubscribed = episodeMenuSession.isSubscribed,
            onSubscriptionChange = episodeMenuSession.onSubscriptionChange,
            onCoverLongPress = contentActions.onSaveCollectionCover,
            onDismiss = onDismissEpisodeMenu,
            onPageSelect = { index ->
                onDismissEpisodeMenu()
                val forward = (index > state.currentPageIndex) != episodeMenuSession.isReversed
                actions.onPageStep?.invoke(index, forward) ?: actions.onPageSelect(index)
            },
            onEpisodeSelect = { episode ->
                onDismissEpisodeMenu()
                actions.onDrawerVideoClick(
                    episode.bvid,
                    com.android.purebilibili.feature.video.screen.buildVideoNavigationOptions(
                        targetCid = episode.cid,
                    ),
                )
            },
        )
    }

    if (showEnableSponsorPlugin) {
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { if (!enablingSponsorPlugin) onDismissEnableSponsorPlugin() },
            title = { AppText(stringResource(R.string.vp_ov_enable_sponsor_title)) },
            text = { AppText(stringResource(R.string.vp_ov_enable_sponsor_msg)) },
            confirmButton = {
                AppDialogAction(
                    enabled = !enablingSponsorPlugin,
                    onClick = {
                        onEnablingSponsorPluginChange(true)
                        scope.launch {
                            try {
                                val pluginId = com.android.purebilibili.core.plugin.BuiltinPluginIds.SPONSOR_BLOCK
                                com.android.purebilibili.core.plugin.PluginManager.setEnabled(pluginId, true)
                                val enabled = com.android.purebilibili.core.plugin.PluginManager.plugins
                                    .any { it.plugin.id == pluginId && it.enabled }
                                if (enabled) {
                                    onDismissEnableSponsorPlugin()
                                    AppStatusPillBus.showOrToast(context, context.getString(R.string.vp_ov_sponsor_enabled_toast))
                                } else {
                                    AppStatusPillBus.showOrToast(context, context.getString(R.string.vp_ov_sponsor_enable_failed))
                                }
                            } finally {
                                onEnablingSponsorPluginChange(false)
                            }
                        }
                    },
                ) { AppText(stringResource(if (enablingSponsorPlugin) R.string.vp_ov_enabling else R.string.vp_ov_enable)) }
            },
            dismissButton = {
                AppDialogAction(enabled = !enablingSponsorPlugin, onClick = onDismissEnableSponsorPlugin) {
                    AppText(stringResource(R.string.pb_pip_perm_later))
                }
            },
        )
    }

    if (showSponsorSegments && sponsorSession.configReady) {
        PlayerSponsorSegmentsPanel(
            markers = state.sponsorSegmentInfo,
            behaviorForCategory = sponsorSession.behaviorForCategory,
            categoryColors = sponsorSession.categoryColors,
            minimumSegmentDurationSeconds = sponsorSession.minimumSegmentDurationSeconds,
            onSeek = commitSeek,
            onVote = sponsorSession.onVote,
            onSkip = actions.onSponsorSegmentSkip,
            onChangeCategory = sponsorSession.onChangeCategory,
            onDismiss = onDismissSponsorSegments,
            upMid = sponsorSession.upMid,
            upName = sponsorSession.upName,
            isUpWhitelisted = sponsorSession.isUpWhitelisted,
            onToggleUpWhitelist = sponsorSession.onToggleUpWhitelist,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoxScope.OverlayEndDrawerAndAiSummaryHost(
    state: VideoPlayerOverlayState,
    actions: VideoPlayerOverlayActions,
    endDrawerCloseProgress: MutableFloatState,
    settingsUiStyle: com.android.purebilibili.core.theme.AppUiStyle,
    showPortraitAiSummarySheet: Boolean,
    onDismissPortraitAiSummarySheet: () -> Unit,
) {
    if (shouldConsumeBackgroundGesturesForEndDrawer(state.endDrawerVisible)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(state.endDrawerVisible) {
                    detectDragGestures(
                        onDrag = { change, _ ->
                            change.consume()
                        },
                    )
                },
        )
    }

    // 恢复应用设定的组件风格，避免外层通用播放菜单的默认 MD3 主题覆写抽屉内的 Miuix 组件。
    com.android.purebilibili.feature.video.ui.components.PlayerNativeMenuTheme(settingsUiStyle) {
        LandscapeEndDrawer(
            visible = state.endDrawerVisible && state.isFullscreen,
            closeProgress = endDrawerCloseProgress,
            onDismiss = actions.onDismissEndDrawer,
            relatedVideos = state.relatedVideos,
            ugcSeason = state.ugcSeason,
            aiSummary = state.aiSummary,
            aiSummaryPrompt = state.aiSummaryPrompt,
            onTimestampClick = { seconds ->
                val targetMs = (seconds * 1000L).coerceAtLeast(0L)
                actions.onSeekTo?.invoke(targetMs) ?: state.player.seekTo(targetMs)
            },
            currentBvid = state.bvid,
            currentCid = state.cid,
            initialSelectedTab = state.endDrawerInitialTab,
            ownerName = state.videoOwnerName,
            ownerFace = state.videoOwnerFace,
            ownerMid = state.videoOwnerMid,
            isFollowed = state.isFollowed,
            followStatusKnown = state.followStatusKnown,
            onToggleFollow = actions.onToggleFollow,
            onOpenLiveRoom = actions.onOpenLiveRoom,
            onVideoClick = { vid, options ->
                actions.onDismissEndDrawer()
                actions.onDrawerVideoClick(vid, options)
            },
            hazeState = state.drawerHazeState,
            modifier = Modifier.align(Alignment.CenterEnd),
        )

        if (showPortraitAiSummarySheet) {
            com.android.purebilibili.core.ui.AppModalBottomSheet(
                onDismissRequest = onDismissPortraitAiSummarySheet,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .navigationBarsPadding(),
                ) {
                    AppText(
                        text = stringResource(R.string.vp_ov_ai_summary),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.primaryText(),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    com.android.purebilibili.feature.video.ui.section.LandscapeAiSummaryDrawerContent(
                        aiSummary = state.aiSummary,
                        aiSummaryPrompt = state.aiSummaryPrompt,
                        onTimestampClick = { seconds ->
                            val targetMs = (seconds * 1000L).coerceAtLeast(0L)
                            actions.onSeekTo?.invoke(targetMs) ?: state.player.seekTo(targetMs)
                            onDismissPortraitAiSummarySheet()
                        },
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}

/** 独立宿主避免在 PlayerNativeMenuTheme lambda 内捕获数十个弹幕状态而触发 DEX 255 参数上限。 */
@Composable
private fun OverlayDanmakuSettingsHost(
    isFullscreen: Boolean,
    state: VideoPlayerOverlayState,
    actions: VideoPlayerOverlayActions,
    danmakuSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource,
    onShowDanmakuPool: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val useTabletDanmakuStyle =
        com.android.purebilibili.feature.video.ui.section.LocalUseTabletDanmakuStyle.current
    val inlineDanmakuFontScale = if (useTabletDanmakuStyle) {
        state.danmakuFontScale
    } else {
        val value by remember(context) {
            SettingsManager.getDanmakuFontScale(context, DanmakuSettingsScope.PORTRAIT)
        }.collectAsStateWithLifecycle(initialValue = 1f)
        value
    }
    val fullscreenDanmakuFontScale = if (useTabletDanmakuStyle) {
        state.danmakuFontScale
    } else {
        val value by remember(context) {
            SettingsManager.getDanmakuFontScale(context, DanmakuSettingsScope.LANDSCAPE)
        }.collectAsStateWithLifecycle(initialValue = 1.2f)
        value
    }
    CompositionLocalProvider(com.android.purebilibili.core.ui.components.LocalAppGlassMenuSource provides danmakuSource) {
        DanmakuSettingsPanel(
            isFullscreen = isFullscreen,
            settingsScope = state.danmakuSettingsScope,
            opacity = state.danmakuOpacity,
            fontScale = state.danmakuFontScale,
            inlineFontScale = inlineDanmakuFontScale,
            fullscreenFontScale = fullscreenDanmakuFontScale,
            onInlineFontScaleChange = if (useTabletDanmakuStyle) null else { value ->
                scope.launch { SettingsManager.setDanmakuFontScale(context, value, DanmakuSettingsScope.PORTRAIT) }
            },
            onFullscreenFontScaleChange = if (useTabletDanmakuStyle) null else { value ->
                scope.launch { SettingsManager.setDanmakuFontScale(context, value, DanmakuSettingsScope.LANDSCAPE) }
            },
            showAdvancedSection = true,
            fontWeight = state.danmakuFontWeight,
            speed = state.danmakuSpeed,
            timeOffsetMs = state.danmakuTimeOffsetMs,
            onTimeOffsetMsChange = actions.onDanmakuTimeOffsetMsChange,
            onExportDanmaku = actions.onExportDanmaku,
            displayArea = state.danmakuDisplayArea,
            strokeWidth = state.danmakuStrokeWidth,
            textColor = state.danmakuTextColor,
            lineHeight = state.danmakuLineHeight,
            scrollDurationSeconds = state.danmakuScrollDurationSeconds,
            staticDurationSeconds = state.danmakuStaticDurationSeconds,
            scrollFixedVelocity = state.danmakuScrollFixedVelocity,
            staticDanmakuToScroll = state.danmakuStaticToScroll,
            massiveMode = state.danmakuMassiveMode,
            mergeDuplicates = state.danmakuMergeDuplicates,
            duplicateMergeWindowMs = state.danmakuDuplicateMergeWindowMs,
            duplicateMergeCountThreshold = state.danmakuDuplicateMergeCountThreshold,
            allowScroll = state.danmakuAllowScroll,
            allowTop = state.danmakuAllowTop,
            allowBottom = state.danmakuAllowBottom,
            allowColorful = state.danmakuAllowColorful,
            allowSpecial = state.danmakuAllowSpecial,
            weightFilterLevel = state.danmakuWeightFilterLevel,
            hideInteractiveCommands = state.danmakuHideInteractiveCommands,
            showBlockRuleEditor = true,
            showSmartOcclusionSection = true,
            blockRulesRaw = state.danmakuBlockRulesRaw,
            smartOcclusion = state.danmakuSmartOcclusion,
            fullscreenWidthMode = state.danmakuFullscreenPanelWidthMode,
            portraitDisplayAreaMode = state.portraitDanmakuDisplayAreaMode,
            onSliderPreview = actions.onDanmakuSliderPreview,
            onOpacityChange = actions.onDanmakuOpacityChange,
            onFontScaleChange = actions.onDanmakuFontScaleChange,
            onFontWeightChange = actions.onDanmakuFontWeightChange,
            onSpeedChange = actions.onDanmakuSpeedChange,
            onDisplayAreaChange = actions.onDanmakuDisplayAreaChange,
            onStrokeWidthChange = actions.onDanmakuStrokeWidthChange,
            onTextColorChange = actions.onDanmakuTextColorChange,
            onLineHeightChange = actions.onDanmakuLineHeightChange,
            onScrollDurationSecondsChange = actions.onDanmakuScrollDurationSecondsChange,
            onStaticDurationSecondsChange = actions.onDanmakuStaticDurationSecondsChange,
            onScrollFixedVelocityChange = actions.onDanmakuScrollFixedVelocityChange,
            onStaticDanmakuToScrollChange = actions.onDanmakuStaticToScrollChange,
            onMassiveModeChange = actions.onDanmakuMassiveModeChange,
            onMergeDuplicatesChange = actions.onDanmakuMergeDuplicatesChange,
            onDuplicateMergeWindowMsChange = actions.onDanmakuDuplicateMergeWindowMsChange,
            onDuplicateMergeCountThresholdChange = actions.onDanmakuDuplicateMergeCountThresholdChange,
            onAllowScrollChange = actions.onDanmakuAllowScrollChange,
            onAllowTopChange = actions.onDanmakuAllowTopChange,
            onAllowBottomChange = actions.onDanmakuAllowBottomChange,
            onAllowColorfulChange = actions.onDanmakuAllowColorfulChange,
            onAllowSpecialChange = actions.onDanmakuAllowSpecialChange,
            onWeightFilterLevelChange = actions.onDanmakuWeightFilterLevelChange,
            onHideInteractiveCommandsChange = actions.onDanmakuHideInteractiveCommandsChange,
            onBlockRulesRawChange = actions.onDanmakuBlockRulesRawChange,
            onSmartOcclusionChange = actions.onDanmakuSmartOcclusionChange,
            onFullscreenWidthModeChange = actions.onDanmakuFullscreenPanelWidthModeChange,
            onPortraitDisplayAreaModeChange = actions.onPortraitDanmakuDisplayAreaModeChange,
            onShowDanmakuPool = onShowDanmakuPool,
            onDismiss = onDismiss,
        )
    }
}



@Composable
private fun PlaybackInsightPanel(
    presentation: PlaybackInsightPresentation,
    diagnosticEvents: List<String>,
    onCopyReport: (() -> Unit)?,
    onDismiss: () -> Unit,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    presentationProvider: (() -> PlaybackInsightPresentation)? = null,
) {
    val displayedPresentation = presentationProvider?.invoke() ?: presentation
    val panelShape = AppShapes.container(ContainerLevel.Floating)
    val realtimeHazeState = hazeState?.takeIf {
        shouldAllowRuntimeShaderBackedHazeEffect(Build.VERSION.SDK_INT)
    }
    AppSurface(
        modifier = modifier.then(
            if (realtimeHazeState != null) {
                Modifier.unifiedBlur(
                    hazeState = realtimeHazeState,
                    shape = panelShape,
                    surfaceType = BlurSurfaceType.DRAWER_OR_SHEET
                )
            } else {
                Modifier
            }
        ),
        shape = panelShape,
        color = MaterialTheme.colorScheme.surface.copy(
            alpha = if (realtimeHazeState != null) 0.72f else 0.94f
        ),
        contentColor = AppContentColors.primaryText(),
        tonalElevation = 0.dp,
        border = BorderStroke(
            width = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(stringResource(R.string.vp_ov_insight_title), style = MaterialTheme.typography.titleMedium)
                    AppText(
                        displayedPresentation.statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText()
                    )
                }
                if (onCopyReport != null) {
                    AppTextButton(onClick = onCopyReport) {
                        AppText(stringResource(R.string.vp_ov_copy))
                    }
                }
                AppIconButton(onClick = onDismiss) {
                    AppIcon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.common_close)
                    )
                }
            }
            AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                displayedPresentation.sections.forEach { (section, rows) ->
                    item(key = section.name) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppText(
                                section.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.accent()
                            )
                            rows.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppText(
                                        row.label,
                                        modifier = Modifier.weight(0.8f),
                                        color = AppContentColors.secondaryText(),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    AppText(
                                        row.value,
                                        modifier = Modifier.weight(1.2f),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                if (onCopyReport != null && diagnosticEvents.isNotEmpty()) {
                    item(key = "diagnostic-events") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppText(
                                stringResource(R.string.vp_ov_diag_events),
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.accent()
                            )
                            diagnosticEvents.takeLast(6).asReversed().forEach { event ->
                                AppText(
                                    event,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- 11. 侧边栏抽屉 (Landscape End Drawer) ---
@Composable
fun LandscapeEndDrawer(
    visible: Boolean,
    onDismiss: () -> Unit,
    // Data
    relatedVideos: List<com.android.purebilibili.data.model.response.RelatedVideo>,
    ugcSeason: com.android.purebilibili.data.model.response.UgcSeason?,
    aiSummary: com.android.purebilibili.data.model.response.AiSummaryData? = null,
    aiSummaryPrompt: com.android.purebilibili.feature.video.viewmodel.AiSummaryPromptState? = null,
    onTimestampClick: ((Long) -> Unit)? = null,
    currentBvid: String,
    currentCid: Long,
    initialSelectedTab: Int = 0,
    // UP Info
    ownerName: String,
    ownerFace: String,
    ownerMid: Long = 0L,
    // Interaction States
    isFollowed: Boolean,
    followStatusKnown: Boolean,
    // Callbacks
    onToggleFollow: () -> Unit,
    onOpenLiveRoom: ((String) -> Unit)? = null,
    onVideoClick: (String, android.os.Bundle?) -> Unit,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
    closeProgress: androidx.compose.runtime.MutableFloatState = remember { mutableFloatStateOf(1f) },
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(OverlayControlFadeSpec),
        exit = fadeOut(OverlayControlFadeSpec),
        modifier = modifier
    ) {
        val context = LocalContext.current
        val configuration = LocalConfiguration.current
        val drawerWindowSizeClass = com.android.purebilibili.core.util.LocalWindowSizeClass.current
        val drawerEffectiveWidthDp = drawerWindowSizeClass.widthDp.value.toInt().takeIf { it > 0 }
            ?: configuration.screenWidthDp
        val widthSizeClass = drawerWindowSizeClass.widthSizeClass
        val foldPosture = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current.posture
        val deviceUiProfile = remember(widthSizeClass, foldPosture) {
            resolveDeviceUiProfile(
                widthSizeClass = widthSizeClass,
                foldPosture = foldPosture,
            )
        }
        val cardAnimationEnabled by remember(context) {
            SettingsManager.getCardAnimationEnabled(context)
        }.collectAsStateWithLifecycle(initialValue = true)
        val overlayMotionTier = resolveEffectiveMotionTier(
            baseTier = deviceUiProfile.motionTier,
            animationEnabled = cardAnimationEnabled
        )
        val layoutPolicy = remember(drawerEffectiveWidthDp) {
            resolveLandscapeEndDrawerLayoutPolicy(
                widthDp = drawerEffectiveWidthDp
            )
        }
        val useDarkDrawerOverlay = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val drawerOverlayColor = if (useDarkDrawerOverlay) {
            Color(0xCC11141A)
        } else {
            Color(0xBFF6F8FC)
        }
        val dividerColor = if (useDarkDrawerOverlay) {
            Color.White.copy(alpha = 0.12f)
        } else {
            Color.Black.copy(alpha = 0.10f)
        }
        var requestDrawerDismiss by remember { mutableStateOf<(() -> Unit)?>(null) }
        Row(modifier = Modifier.fillMaxSize()) {
            // 点击空白处关闭
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { requestDrawerDismiss?.invoke() ?: onDismiss() }
                    )
            )

            // 抽屉内容：横向拖动会跟手，松开后根据距离和速度回弹或关闭。
            LandscapeSidePanel(
                visible = true,
                edge = LandscapeSidePanelEdge.End,
                width = layoutPolicy.drawerWidthDp.dp,
                closeProgress = closeProgress,
                enableControlCenterMotion = true,
                onDismiss = onDismiss,
                modifier = Modifier.fillMaxHeight(),
            ) { requestDismiss ->
                SideEffect { requestDrawerDismiss = requestDismiss }
                AppSurface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.Transparent,
                    contentColor = AppContentColors.primaryText(),
                ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (hazeState != null) {
                                Modifier.unifiedBlur(hazeState = hazeState)
                            } else {
                                Modifier
                            }
                        )
                        .background(drawerOverlayColor)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize()
                    ) {
                    // 1. 顶部信息区
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .landscapeControlCenterGroup(index = 0)
                            .padding(layoutPolicy.headerPaddingDp.dp)
                    ) {
                        // Row 1: UP主头像、名字、关注按钮
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // 头像
                            PageAwareAsyncImage(
                                model = ownerFace,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(layoutPolicy.avatarSizeDp.dp)
                                    .clip(CircleShape)
                                    .background(MediaContrastPalette.ControlSurface),
                                contentScale = ContentScale.Crop
                            )

                            Spacer(modifier = Modifier.width(layoutPolicy.headerSpacingDp.dp))

                            // 名字
                            AppText(
                                text = ownerName,
                                color = AppContentColors.primaryText(),
                                fontSize = layoutPolicy.titleFontSp.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            if (ownerMid > 0L) {
                                com.android.purebilibili.feature.video.ui.section.VideoOwnerLiveBadge(
                                    ownerMid = ownerMid,
                                    modifier = Modifier.padding(start = 4.dp),
                                    onOpenLiveRoom = onOpenLiveRoom,
                                )
                            }

                            Spacer(modifier = Modifier.width(layoutPolicy.headerSpacingDp.dp))

                            // 关注按钮 (放在右上角)
                            AppButton(
                                onClick = rememberFollowActionWithConfirmation(
                                    targetKey = currentBvid,
                                    userName = ownerName,
                                    isFollowing = isFollowed,
                                    onFollowClick = onToggleFollow,
                                ),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isFollowed) AppContentColors.primaryText().copy(0.2f) else AppContentColors.accent(),
                                    contentColor = if (isFollowed) AppContentColors.primaryText() else AppContentColors.onAccent(),
                                ),
                                contentPadding = PaddingValues(
                                    horizontal = layoutPolicy.followButtonHorizontalPaddingDp.dp,
                                    vertical = 0.dp
                                ),
                                modifier = Modifier.heightIn(min = layoutPolicy.followButtonHeightDp.dp),
                                shape = com.android.purebilibili.feature.video.ui.VideoDetailShapes.action()
                            ) {
                                AppText(
                                    stringResource(if (!followStatusKnown) R.string.vp_ov_follow_unknown else if (isFollowed) R.string.vp_ov_followed else R.string.vp_ov_follow_plus),
                                    fontSize = layoutPolicy.followButtonFontSp.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    AppHorizontalDivider(color = dividerColor)

                    // 2. Tab Row
                    val hasSeason = ugcSeason != null && ugcSeason.sections.isNotEmpty()
                    val showAiSummaryTab = currentBvid.isNotBlank()
                    val showUpVideosTab = ownerMid > 0L
                    var selectedTab by remember { mutableIntStateOf(0) } // 0: 推荐, 1: 合集, 2: AI 总结, 3: UP 投稿
                    LaunchedEffect(visible, initialSelectedTab, hasSeason, showAiSummaryTab, showUpVideosTab) {
                        if (visible) {
                            selectedTab = resolveLandscapeEndDrawerSelectedTab(
                                initialSelectedTab = initialSelectedTab,
                                hasSeason = hasSeason,
                                showAiSummaryTab = showAiSummaryTab,
                                showUpVideosTab = showUpVideosTab,
                            )
                        }
                    }

                    val tabOptions = buildList {
                        add(AppSegmentOption(0, stringResource(R.string.vp_ov_related_videos)))
                        if (hasSeason) add(AppSegmentOption(1, stringResource(R.string.vp_ov_collection_list)))
                        if (showAiSummaryTab) add(AppSegmentOption(2, stringResource(R.string.vp_ov_ai_summary)))
                        if (showUpVideosTab) add(AppSegmentOption(LANDSCAPE_END_DRAWER_TAB_UP_VIDEOS, stringResource(R.string.vp_ov_up_videos)))
                    }
                    if (tabOptions.size > 1) {
                        AppThemeAdaptiveTabRow(
                            // Glass indicator fills the measured slot; native geometry keeps its defaults.
                            liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                            role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
                            options = tabOptions,
                            selectedValue = selectedTab,
                            onSelectionChange = { selectedTab = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .landscapeControlCenterGroup(index = 1)
                                .padding(horizontal = layoutPolicy.listContentPaddingDp.dp),
                            labelFontSize = layoutPolicy.followButtonFontSp.sp,
                            dragSelectionEnabled = false,
                        )
                    } else {
                        // 只有推荐，显示标题
                        AppText(
                            text = stringResource(R.string.vp_ov_related_videos),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.landscapeControlCenterGroup(index = 1)
                                .padding(layoutPolicy.listContentPaddingDp.dp)
                        )
                    }

                    // 3. 列表内容
                    Box(modifier = Modifier.weight(1f).landscapeControlCenterGroup(index = 2)) {
                        if (selectedTab == LANDSCAPE_END_DRAWER_TAB_UP_VIDEOS && showUpVideosTab) {
                            com.android.purebilibili.feature.video.ui.section.LandscapeUpVideosDrawerContent(
                                ownerMid = ownerMid,
                                currentBvid = currentBvid,
                                layoutPolicy = layoutPolicy,
                                onVideoClick = onVideoClick,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (selectedTab == 2) {
                            com.android.purebilibili.feature.video.ui.section.LandscapeAiSummaryDrawerContent(
                                aiSummary = aiSummary,
                                aiSummaryPrompt = aiSummaryPrompt,
                                onTimestampClick = onTimestampClick,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (selectedTab == 0) {
                            // 推荐视频列表（滚动位置跨抽屉开关保留）
                            val relatedListState = rememberSaveable(
                                saver = LazyListState.Saver
                            ) { LazyListState() }
                            val currentRelatedIndex = remember(relatedVideos, currentBvid) {
                                relatedVideos.indexOfFirst { it.bvid == currentBvid }
                            }
                            LazyColumn(
                                state = relatedListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(layoutPolicy.listContentPaddingDp.dp),
                                verticalArrangement = Arrangement.spacedBy(layoutPolicy.listItemSpacingDp.dp)
                            ) {
                                itemsIndexed(
                                    items = relatedVideos,
                                    key = { index, item ->
                                        resolveIndexedVideoLazyKey(
                                            namespace = "overlay_related",
                                            index = index,
                                            bvid = item.bvid,
                                            aid = item.aid,
                                            cid = item.cid
                                        )
                                    }
                                ) { index, video ->
                                    val isCurrent = video.bvid == currentBvid
                                    LandscapeVideoItem(
                                        video = video,
                                        layoutPolicy = layoutPolicy,
                                        screenWidthDp = configuration.screenWidthDp,
                                        motionTier = overlayMotionTier,
                                        isCurrent = isCurrent,
                                        onClick = {
                                            if (isCurrent) return@LandscapeVideoItem
                                            val switchDirection = com.android.purebilibili.feature.video.ui.section
                                                .resolveVerticalDrawerItemSwitchDirection(
                                                    targetIndex = index,
                                                    currentIndex = currentRelatedIndex,
                                                )
                                            onVideoClick(
                                                video.bvid,
                                                com.android.purebilibili.feature.video.screen.buildVideoNavigationOptions(
                                                    coverUrl = FormatUtils.fixImageUrl(video.pic),
                                                    switchDirection = switchDirection.wireValue,
                                                ),
                                            )
                                        }
                                    )
                                }
                            }
                        } else if (hasSeason) {
                            // 合集列表
                            val seasonSections = ugcSeason.sections
                            val collectionListState = rememberLazyListState()
                            val currentLazyIndex = remember(seasonSections, currentBvid, currentCid) {
                                resolveCurrentUgcEpisodeLazyListIndex(
                                    sections = seasonSections,
                                    currentBvid = currentBvid,
                                    currentCid = currentCid
                                )
                            }
                            LaunchedEffect(visible, selectedTab, currentLazyIndex) {
                                if (visible && selectedTab == 1 && currentLazyIndex >= 0) {
                                    // 面板展开后动画定位当前集，与面板入场衔接。
                                    collectionListState.animateScrollToItem(currentLazyIndex)
                                }
                            }
                            LazyColumn(
                                state = collectionListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(layoutPolicy.listContentPaddingDp.dp),
                                verticalArrangement = Arrangement.spacedBy(layoutPolicy.listItemSpacingDp.dp)
                            ) {
                                var runningLazyIndex = 0
                                seasonSections.forEach { section ->
                                    item {
                                        AppText(
                                            text = section.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AppContentColors.secondaryText(),
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                    }
                                    val sectionBaseIndex = runningLazyIndex + 1
                                    runningLazyIndex += 1 + section.episodes.size
                                    itemsIndexed(section.episodes, key = { _, ep -> ep.id }) { epOffset, episode ->
                                        val itemLazyIndex = sectionBaseIndex + epOffset
                                        val isCurrentEpisode = com.android.purebilibili.feature.video.ui.components.isCurrentUgcEpisode(
                                            currentBvid = currentBvid,
                                            currentCid = currentCid,
                                            episode = episode
                                        )
                                        LandscapeEpisodeItem(
                                            episode = episode,
                                            layoutPolicy = layoutPolicy,
                                            screenWidthDp = configuration.screenWidthDp,
                                            motionTier = overlayMotionTier,
                                            isCurrent = isCurrentEpisode,
                                            onClick = {
                                                if (isCurrentEpisode) return@LandscapeEpisodeItem
                                                val switchDirection = com.android.purebilibili.feature.video.ui.section
                                                    .resolveVerticalDrawerItemSwitchDirection(
                                                        targetIndex = itemLazyIndex,
                                                        currentIndex = currentLazyIndex,
                                                    )
                                                onVideoClick(
                                                    episode.bvid,
                                                    com.android.purebilibili.feature.video.screen.buildVideoNavigationOptions(
                                                        targetCid = episode.cid,
                                                        switchDirection = switchDirection.wireValue,
                                                    )
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}
}

@Composable
private fun InteractionButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.appElasticPress().clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isActive) AppContentColors.accent() else AppContentColors.primaryText(),
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        AppText(
            text = label,
            color = if (isActive) AppContentColors.accent() else AppContentColors.secondaryText(),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

/**
 * 一键三连长按按钮 (横屏版) - 长按显示点赞、投币、收藏三个图标的圆形进度条
 */
@Composable
private fun TripleLikeInteractionButton(
    isLiked: Boolean,
    isCoined: Boolean,
    isFavorited: Boolean,
    onLikeClick: () -> Unit,
    onCoinClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onTripleComplete: () -> Unit,
    layoutPolicy: VideoPlayerOverlayVisualPolicy,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS)
    val favoriteIcon = rememberAppBookmarkIcon()
    val coinIcon = rememberAppCoinIcon()
    val likeIcon = rememberAppLikeIcon()
    val likeFilledIcon = rememberAppLikeFilledIcon()

    var isLongPressing by remember { mutableStateOf(false) }
    val progressDuration = 1500

    val animatedProgressState = animateFloatAsState(
        targetValue = if (isLongPressing) 1f else 0f,
        animationSpec = if (isLongPressing) {
            androidx.compose.animation.core.tween(durationMillis = progressDuration, easing = LinearEasing)
        } else {
            continuityTween(200)
        },
        label = "tripleLikeProgress",
        finishedListener = { progress ->
            if (progress >= 1f && isLongPressing) {
                haptic(HapticType.MEDIUM)
                onTripleComplete()
                isLongPressing = false
            }
        }
    )
    val longPressProgress = animatedProgressState.value

    LaunchedEffect(isLongPressing) {
        if (isLongPressing) {
            haptic(HapticType.LIGHT)
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(layoutPolicy.tripleActionSpacingDp.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        // 点赞
        LandscapeProgressIcon(
            icon = if (isLiked) likeFilledIcon else likeIcon,
            label = stringResource(R.string.vp_ov_like),
            progress = longPressProgress,
            progressColor = AppContentColors.accent(),
            isActive = isLiked,
            onClick = { haptic(HapticType.LIGHT); onLikeClick() },
            onLongPress = { isLongPressing = true },
            onRelease = {
                if (longPressProgress < 0.1f) {
                    haptic(HapticType.LIGHT)
                    onLikeClick()
                }
                isLongPressing = false
            },
            layoutPolicy = layoutPolicy
        )

        // 投币 (显示时带进度)
        LandscapeProgressIcon(
            icon = coinIcon,
            label = stringResource(R.string.vp_ov_coin),
            progress = longPressProgress,
            progressColor = AppContentColors.accent(),
            isActive = isCoined,
            onClick = { haptic(HapticType.LIGHT); onCoinClick() },
            showProgress = longPressProgress > 0.05f,
            layoutPolicy = layoutPolicy
        )

        // 收藏 (显示时带进度)
        LandscapeProgressIcon(
            icon = favoriteIcon,
            label = stringResource(R.string.vp_ov_favorite),
            progress = longPressProgress,
            progressColor = AppContentColors.accent(),
            isActive = isFavorited,
            onClick = { haptic(HapticType.LIGHT); onFavoriteClick() },
            showProgress = longPressProgress > 0.05f,
            layoutPolicy = layoutPolicy
        )
    }
}

/**
 * 横屏带进度环的交互图标
 */
@Composable
private fun LandscapeProgressIcon(
    icon: ImageVector,
    label: String,
    progress: Float,
    progressColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    onRelease: (() -> Unit)? = null,
    showProgress: Boolean = true,
    layoutPolicy: VideoPlayerOverlayVisualPolicy,
    modifier: Modifier = Modifier
) {
    val iconSize = layoutPolicy.interactionIconSizeDp.dp
    val ringSize = iconSize + layoutPolicy.tripleRingExtraSizeDp.dp
    val strokeWidth = 2.5.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .appElasticPress(dragEnabled = onLongPress == null)
            .then(
                if (onLongPress != null && onRelease != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onLongPress()
                                tryAwaitRelease()
                                onRelease()
                            }
                        )
                    }
                } else {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
                }
            )
    ) {
        Box(
            modifier = Modifier.size(ringSize),
            contentAlignment = Alignment.Center
        ) {
            if (showProgress && progress > 0f) {
                Canvas(modifier = Modifier.size(ringSize)) {
                    val stroke = strokeWidth.toPx()
                    val diameter = size.minDimension - stroke
                    val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)

                    drawArc(
                        color = progressColor.copy(alpha = 0.2f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )

                    drawArc(
                        color = progressColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }

            AppIcon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) progressColor else AppContentColors.primaryText(),
                modifier = Modifier.size(iconSize)
            )
        }

        Spacer(modifier = Modifier.height(layoutPolicy.interactionLabelTopSpacingDp.dp))
        AppText(
            text = label,
            color = if (isActive) progressColor else AppContentColors.secondaryText(),
            fontSize = layoutPolicy.interactionLabelFontSp.sp
        )
    }
}

@Composable
private fun LandscapeVideoItem(
    video: com.android.purebilibili.data.model.response.RelatedVideo,
    layoutPolicy: LandscapeEndDrawerLayoutPolicy,
    screenWidthDp: Int,
    motionTier: MotionTier,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(layoutPolicy.videoItemHeightDp.dp)
            .clickable(onClick = onClick)
            .background(if (isCurrent) AppContentColors.primaryText().copy(0.1f) else Color.Transparent, AppShapes.container(ContainerLevel.Tag))
            .padding(4.dp)
    ) {
        // 封面
        val coverAspectRatio = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
        Box(
            modifier = Modifier
                .aspectRatio(coverAspectRatio)
                .fillMaxHeight()
                .clip(AppShapes.container(ContainerLevel.Tag))
        ) {
             PageAwareAsyncImage(
                model = video.pic,
                contentDescription = null,
                contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(coverAspectRatio),
                modifier = Modifier.fillMaxSize()
            )
            com.android.purebilibili.feature.home.components.cards.VideoCardCoverDurationText(
                text = FormatUtils.formatDuration(video.duration),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 2.dp),
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // 标题和UP
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            AppText(
                text = video.title,
                color = if (isCurrent) AppContentColors.accent() else AppContentColors.primaryText(),
                fontSize = layoutPolicy.itemTitleFontSp.sp,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                lineHeight = (layoutPolicy.itemTitleFontSp + 3).sp
            )
            AppText(
                text = video.owner.name,
                color = AppContentColors.secondaryText(),
                fontSize = layoutPolicy.itemMetaFontSp.sp
            )
        }
    }
}

@Composable
private fun LandscapeEpisodeItem(
    episode: com.android.purebilibili.data.model.response.UgcEpisode,
    layoutPolicy: LandscapeEndDrawerLayoutPolicy,
    screenWidthDp: Int,
    motionTier: MotionTier,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(layoutPolicy.episodeItemHeightDp.dp)
            .clickable(onClick = onClick)
            .background(if (isCurrent) AppContentColors.accent().copy(alpha = 0.1f) else Color.Transparent, AppShapes.container(ContainerLevel.Tag))
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. 封面 (如果有 arc 信息)
        if (episode.arc != null && requireNotNull(episode.arc).pic.isNotEmpty()) {
            val checkedEpisodeArc = requireNotNull(episode.arc)
            val coverAspectRatio = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
            Box(
                modifier = Modifier
                    .aspectRatio(coverAspectRatio)
                    .fillMaxHeight()
                    .clip(AppShapes.container(ContainerLevel.Tag))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                PageAwareAsyncImage(
                    model = checkedEpisodeArc.pic,
                    contentDescription = null,
                    contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(coverAspectRatio),
                    modifier = Modifier.fillMaxSize()
                )
                com.android.purebilibili.feature.video.ui.components.CollectionAccessBadge(
                    episode = episode,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                )
                com.android.purebilibili.feature.home.components.cards.VideoCardCoverDurationText(
                    text = FormatUtils.formatDuration(checkedEpisodeArc.duration),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        } else {
            // 无封面时的占位 (或纯文本模式)
             if (isCurrent) {
                AppIcon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                    modifier = Modifier.size(layoutPolicy.metaIconSizeDp.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            } else {
                 Box(
                    modifier = Modifier
                        .size((layoutPolicy.metaIconSizeDp / 2).dp)
                        .background(AppContentColors.primaryText().copy(0.3f), CircleShape)
                )
                 Spacer(modifier = Modifier.width(18.dp))
            }
        }

        // 2. 信息列
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceAround // 分散对齐
        ) {
            if (episode.arc?.pic.isNullOrBlank()) {
                com.android.purebilibili.feature.video.ui.components.CollectionAccessBadge(episode = episode)
            }
            // 标题
            AppText(
                text = episode.title,
                color = if (isCurrent) AppContentColors.accent() else AppContentColors.primaryText(),
                fontSize = layoutPolicy.itemTitleFontSp.sp,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                lineHeight = (layoutPolicy.itemTitleFontSp + 3).sp
            )

            // 底部元数据 (弹幕/观看等，如果有)
            // 目前 UgcEpisodeArc -> Stat (view, danmaku)
            // 我们暂且假设 stat 存在且包含 view
            /*
               注意：data.model.response.Stat 通常包含 view, danmaku
               这里我们需要安全访问
            */
            val episodeStat = episode.arc?.stat
            if (episodeStat != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 播放量
                    AppIcon(
                        imageVector = Icons.Outlined.PlayCircle,
                        contentDescription = null,
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(layoutPolicy.metaIconSizeDp.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    AppText(
                        text = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, episodeStat.view.toLong()),
                        color = AppContentColors.secondaryText(),
                        fontSize = layoutPolicy.itemMetaFontSp.sp
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    // 弹幕
                    AppIcon(
                        imageVector = Icons.Filled.ChatBubble,
                        contentDescription = null,
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(layoutPolicy.metaIconSizeDp.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    AppText(
                        text = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, episodeStat.danmaku.toLong()),
                        color = AppContentColors.secondaryText(),
                        fontSize = layoutPolicy.itemMetaFontSp.sp
                    )
                }
            } else if (episode.arc != null) {
                // 如果没有 stat 但有 arc，显示 "P<Index>" 或其他信息?
                // 暂时只显示时长 (上面已经显示在封面上了) 或保持空白
            }
        }
    }
}

@Composable
internal fun BoxScope.PlaybackInsightOverlay(
    insightMode: PlayerSettingsStore.PlayerInsightMode,
    hasMeasuredData: Boolean,
    isVisible: Boolean,
    isScreenLocked: Boolean,
    insightPresentation: PlaybackInsightPresentation,
    isFullscreen: Boolean,
    insightDetailsState: MutableState<Boolean>,
    topSecondaryOverlayPaddingTop: Dp,
    overlayVisualPolicy: VideoPlayerOverlayVisualPolicy,
    diagnosticEvents: kotlinx.coroutines.flow.StateFlow<List<String>>?,
    playerDiagnosticLoggingEnabled: Boolean,
    drawerHazeState: HazeState?,
    insightPanelLayoutPolicy: PlaybackInsightPanelLayoutPolicy,
    presentationProvider: () -> PlaybackInsightPresentation,
    exportDiagnosticReport: (PlaybackIssueSignal?) -> String,
) {
    val context = LocalContext.current
    var showInsightDetails by insightDetailsState
    val showInsightHud = shouldShowPlaybackInsightHud(
        mode = insightMode,
        hasMeasuredData = hasMeasuredData,
        controlsVisible = isVisible,
        screenLocked = isScreenLocked,
        level = insightPresentation.level
    )
    if (showInsightHud) {
        AppSurface(
            onClick = { showInsightDetails = true },
            color = if (isFullscreen) Color.Transparent else Color.Black.copy(alpha = 0.68f),
            contentColor = Color.White,
            shape = AppShapes.container(ContainerLevel.Dialog),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(
                    top = topSecondaryOverlayPaddingTop,
                    end = overlayVisualPolicy.statsEndPaddingDp.dp
                )
                .heightIn(min = 48.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            color = when (insightPresentation.level) {
                                PlaybackInsightLevel.LIVE -> MediaContrastPalette.Success
                                PlaybackInsightLevel.ATTENTION -> MediaContrastPalette.Warning
                                PlaybackInsightLevel.UNAVAILABLE -> MediaContrastPalette.SecondaryForeground
                            },
                            shape = CircleShape
                        )
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    AppText(
                        text = insightPresentation.summary,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = overlayVisualPolicy.statsFontSp.sp,
                        maxLines = 1
                    )
                    AppText(
                        text = insightPresentation.statusText,
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = (overlayVisualPolicy.statsFontSp - 1f).coerceAtLeast(9f).sp
                    )
                }
            }
        }
    }

    if (showInsightDetails) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.12f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { showInsightDetails = false }
                )
        )
        PlaybackInsightPanel(
            presentation = insightPresentation,
            presentationProvider = presentationProvider,
            diagnosticEvents = if (playerDiagnosticLoggingEnabled) {
                diagnosticEvents?.collectAsStateWithLifecycle()?.value.orEmpty()
            } else emptyList(),
            onCopyReport = if (playerDiagnosticLoggingEnabled) {
                {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                    clipboard.setPrimaryClip(
                        ClipData.newPlainText(
                            "BiliPai Player Diagnostics",
                            exportDiagnosticReport(null)
                        )
                    )
                    AppStatusPillBus.showOrToast(
                        context,
                        context.getString(R.string.vp_ov_diag_copied))
                }
            } else {
                null
            },
            onDismiss = { showInsightDetails = false },
            hazeState = drawerHazeState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(insightPanelLayoutPolicy.edgePaddingDp.dp)
                .width(insightPanelLayoutPolicy.widthDp.dp)
                .heightIn(max = insightPanelLayoutPolicy.maxHeightDp.dp)
        )
    }
}

@Composable
internal fun BoxScope.PlaybackIssueBanner(
    playbackIssueSignal: PlaybackIssueSignal?,
    exportDiagnosticReport: (PlaybackIssueSignal?) -> String,
    onOpenDetails: () -> Unit,
    onDismissIssue: (PlaybackIssueSignal) -> Unit,
) {
    val context = LocalContext.current
    playbackIssueSignal?.let { signal ->
        AnimatedVisibility(
            visible = true,
            enter = fadeIn(OverlayControlFadeSpec) + slideInVertically(OverlayControlSlideSpec) { -it / 2 },
            exit = fadeOut(OverlayControlFadeSpec) + slideOutVertically(OverlayControlSlideSpec) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            AppSurface(
                shape = AppShapes.container(ContainerLevel.Card),
                color = Color.Black.copy(alpha = 0.82f),
                contentColor = Color.White,
                tonalElevation = 0.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp)
                ) {
                    AppText(
                        text = signal.title,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    AppTextButton(
                        onClick = {
                            onOpenDetails()
                            onDismissIssue(signal)
                        }
                    ) {
                        AppText(stringResource(R.string.vp_ov_view))
                    }
                    AppTextButton(
                        onClick = {
                            val savedPath = Logger.exportPlayerDiagnostic(
                                context = context,
                                content = exportDiagnosticReport(signal)
                            )
                            AppStatusPillBus.showOrToast(
                                context = context,
                                message = if (savedPath != null) context.getString(R.string.vp_ov_exported_to, savedPath) else context.getString(R.string.vp_ov_export_failed),
                                longDuration = savedPath != null,
                            )
                            onDismissIssue(signal)
                        }
                    ) {
                        AppText(stringResource(R.string.vp_ov_export))
                    }
                    AppIconButton(
                        onClick = {
                            onDismissIssue(signal)
                        }
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.vp_ov_dismiss_stutter)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackCdnDiagnosticsSheet(
    showCdnDiagnosticsState: MutableState<Boolean>,
    screenHeightDp: Int,
    cdnLineDiagnostics: List<CdnLineDiagnostic>,
    isCdnProbing: Boolean,
    cdnCount: Int,
    onProbeCdnCandidates: () -> Unit,
    onSwitchCdnTo: (Int) -> Unit,
) {
    var showCdnDiagnostics by showCdnDiagnosticsState
    if (showCdnDiagnostics) {
        AppModalBottomSheet(
            onDismissRequest = { showCdnDiagnostics = false },
            presentationOverride = AppModalPresentation.BottomSheet,
        ) {
            AppSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = AppShapes.container(ContainerLevel.Sheet),
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(max = (screenHeightDp * 0.8f).dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppText(stringResource(R.string.vp_ov_cdn_speed_title), style = MaterialTheme.typography.titleLarge)
                    PlaybackCdnDiagnostics(
                        diagnostics = cdnLineDiagnostics,
                        checking = isCdnProbing,
                        canCheck = cdnCount > 0 && !isCdnProbing,
                        onCheck = onProbeCdnCandidates,
                        onSwitchTo = onSwitchCdnTo,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppTextButton(onClick = { showCdnDiagnostics = false }) { AppText(stringResource(R.string.common_close)) }
                }
            }
        }
    }
}

@Composable
internal fun PlayerCastPlaybackHost(
    player: Player,
    scope: CoroutineScope,
    currentAid: Long,
    cid: Long,
    currentQuality: Int,
    currentVideoUrl: String,
    currentAudioUrl: String,
    currentEpId: Long,
    videoTitle: String,
    videoOwnerName: String,
    pluginPlaybackState: State<CastPluginPlaybackState>,
    isRemotePlaybackActive: Boolean,
    nativePickerTheme: Boolean,
    showCastDialogState: MutableState<Boolean>,
    activeCastPluginState: MutableState<CastPluginApi?>,
    activeCastRouteState: MutableState<CastPluginRoute?>,
    lastCastMediaSignatureState: MutableState<CastMediaSourceSignature?>,
    lastCastMediaUrlState: MutableState<String?>,
) {
    val context = LocalContext.current
    var showCastDialog by showCastDialogState
    var activeCastPlugin by activeCastPluginState
    var activeCastRoute by activeCastRouteState
    var lastCastMediaSignature by lastCastMediaSignatureState
    var lastCastMediaUrl by lastCastMediaUrlState

    val currentCastSignature = remember(currentAid, cid, currentQuality, currentVideoUrl, currentAudioUrl) {
        buildCastMediaSourceSignature(currentAid, cid, currentQuality, currentVideoUrl, currentAudioUrl)
    }
    val latestSignature by rememberUpdatedState(currentCastSignature)
    val latestPlayer by rememberUpdatedState(player)
    if (showCastDialog) {
        CastDevicePicker(nativePickerTheme) {
            DeviceListDialog(
                onDismissRequest = { showCastDialog = false },
                onPluginCastDeviceSelected = { plugin, route ->
                    showCastDialog = false
                    AppStatusPillBus.loading(
                        message = "正在投屏到 ${route.name.ifBlank { "设备" }}...",
                        replaceKey = "cast_session",
                    )
                    scope.launch {
                        LocalProxyServer.preparingCast {
                            val resolution = resolveCastPlayUrl(
                                context = context,
                                currentAid = currentAid,
                                cid = cid,
                                currentQuality = currentQuality,
                                currentVideoUrl = currentVideoUrl,
                                currentEpId = currentEpId,
                                currentAudioUrl = currentAudioUrl,
                            )
                            if (resolution == null || currentCastSignature != latestSignature || player !== latestPlayer) {
                                showCastDialog = false
                                AppStatusPillBus.showOrToast(
                                    context = context,
                                    message = context.getString(R.string.vp_ov_cast_url_failed),
                                    replaceKey = "cast_session",
                                )
                                return@preparingCast
                            }
                            val pluginCastUrl = resolution.url
                            val mediaRequest = CastPluginMediaRequest(
                                url = pluginCastUrl,
                                title = videoTitle,
                                creator = videoOwnerName,
                                contentType = resolution.contentType,
                                startPositionMs = player.currentPosition.coerceAtLeast(0L),
                            )
                            val result = plugin.cast(context, route, mediaRequest)
                            if (result.isSuccess) {
                                val state = plugin.playbackState.value
                                if (shouldActivatePluginPlaybackAfterCast(state)) {
                                    if (currentCastSignature == latestSignature && player === latestPlayer) player.pause()
                                    activeCastPlugin = plugin
                                    activeCastRoute = route
                                    lastCastMediaSignature = currentCastSignature
                                    lastCastMediaUrl = pluginCastUrl
                                } else {
                                    activeCastPlugin = null
                                    activeCastRoute = null
                                    lastCastMediaSignature = null
                                    lastCastMediaUrl = null
                                }
                            }
                            val message = if (result.isSuccess) {
                                context.getString(R.string.vp_ov_cast_sent)
                            } else {
                                context.getString(R.string.vp_ov_cast_failed, result.exceptionOrNull()?.toUserFriendlyMessage() ?: context.getString(R.string.plug_unknown_error))
                            }
                            AppStatusPillBus.showOrToast(
                                context = context,
                                message = message,
                                replaceKey = "cast_session",
                            )
                        }
                    }
                }
            )
        }
    }

    // 播放源变化时同步当前远程会话。
    LaunchedEffect(currentCastSignature, activeCastPlugin, activeCastRoute, isRemotePlaybackActive) {
        val plugin = activeCastPlugin ?: return@LaunchedEffect
        val route = activeCastRoute ?: return@LaunchedEffect
        if (!shouldReloadActiveCastAfterMediaSourceChange(
                activePluginExists = true,
                activeRouteExists = true,
                pluginState = pluginPlaybackState.value,
                currentSignature = currentCastSignature,
                lastCastSignature = lastCastMediaSignature
            )) {
            return@LaunchedEffect
        }

        LocalProxyServer.preparingCast {
            val resolution = resolveCastPlayUrl(
                context = context,
                currentAid = currentAid,
                cid = cid,
                currentQuality = currentQuality,
                currentVideoUrl = currentVideoUrl,
                currentEpId = currentEpId,
                currentAudioUrl = currentAudioUrl,
            )
            if (resolution == null) {
                AppStatusPillBus.showOrToast(context, context.getString(R.string.vp_ov_cast_url_failed))
                return@preparingCast
            }

            if (resolution.url == lastCastMediaUrl) {
                lastCastMediaSignature = currentCastSignature
                return@preparingCast
            }

            val request = CastPluginMediaRequest(
                url = resolution.url,
                title = videoTitle,
                creator = videoOwnerName,
                contentType = resolution.contentType,
                startPositionMs = pluginPlaybackState.value.currentPositionMs.coerceAtLeast(0L),
                autoplay = pluginPlaybackState.value.isPlaying
            )

            val result = plugin.cast(context, route, request)
            if (result.isSuccess) {
                lastCastMediaSignature = currentCastSignature
                lastCastMediaUrl = resolution.url
            } else {
                AppStatusPillBus.showOrToast(
                    context,
                    context.getString(R.string.vp_ov_cast_quality_failed, result.exceptionOrNull()?.toUserFriendlyMessage() ?: context.getString(R.string.plug_unknown_error)))
            }
        }
    }
}

@Composable
private fun CastDevicePicker(
    nativeTheme: Boolean,
    content: @Composable () -> Unit,
) {
    if (nativeTheme) {
        com.android.purebilibili.feature.video.ui.components.PlayerNativeMenuTheme {
            content()
        }
    } else {
        content()
    }
}

@Stable
private class VideoPlayerOverlayInsightAndDiagnosticState(
    val showInsightDetailsState: MutableState<Boolean>,
    val visualWorkActive: Boolean,
    val progressInViewportState: MutableState<Boolean>,
    val insightLevel: PlaybackInsightLevel,
    val effectiveDebugInfo: PlaybackDebugInfo,
    val debugRows: List<DebugStatRow>,
    val insightPresentation: PlaybackInsightPresentation,
    val insightPanelLayoutPolicy: PlaybackInsightPanelLayoutPolicy,
    val playbackIssueSignalState: MutableState<PlaybackIssueSignal?>,
    val dismissedPlaybackIssueTypesState: MutableState<Set<PlaybackIssueType>>,
    val exportDiagnosticReport: (PlaybackIssueSignal?) -> String,
)

@Composable
private fun BoxScope.OverlayDiagnosticsAndInsightHost(
    context: android.content.Context,
    configuration: android.content.res.Configuration,
    state: VideoPlayerOverlayState,
    actions: VideoPlayerOverlayActions,
    softwareOverloadBannerVisibleState: MutableState<Boolean>,
    bvid: String,
    cid: Long,
    currentQuality: Int,
    qualityIds: List<Int>,
    qualityLabels: List<String>,
    switchableQualityIds: List<Int>,
    isFullscreen: Boolean,
    isVisible: Boolean,
    isScreenLocked: Boolean,
    suppressTransientOverlaysForTransition: Boolean,
    onQualitySelected: (Int) -> Unit,
    player: Player,
    isSeekScrubbing: Boolean,
    isQualitySwitching: Boolean,
    insightMode: com.android.purebilibili.core.store.player.PlayerSettingsStore.PlayerInsightMode,
    showInsightDetailsState: MutableState<Boolean>,
    diagnosticEvents: kotlinx.coroutines.flow.StateFlow<List<String>>?,
    playerDiagnosticLoggingEnabled: Boolean,
    drawerHazeState: HazeState?,
    progressState: State<PlayerProgress>,
    visualWorkActive: Boolean,
    topSecondaryOverlayPaddingTop: Dp,
    overlayVisualPolicy: VideoPlayerOverlayVisualPolicy,
) {
    // Isolate high-frequency debugInfo and pendingUserAction subscriptions inside this
    // restart scope so playback/seek/diagnostic ticks never recompose controls, subtitles,
    // playlist drawers, or the danmaku composer in VideoPlayerOverlayContent.
    val collectDebugFlow = state.debugInfoFlow != null &&
        (insightMode != PlayerSettingsStore.PlayerInsightMode.OFF || showInsightDetailsState.value)
    val debugInfo = if (collectDebugFlow) {
        state.debugInfoFlow!!.collectAsStateWithLifecycle().value
    } else {
        state.debugInfo
    }
    val pendingUserAction = if (playerDiagnosticLoggingEnabled && state.pendingUserActionFlow != null) {
        state.pendingUserActionFlow.collectAsStateWithLifecycle().value
    } else {
        state.pendingUserAction
    }
    val insightDiagnosticState = rememberVideoPlayerOverlayInsightAndDiagnosticState(
        context = context,
        state = state,
        configuration = configuration,
        showInsightDetailsState = showInsightDetailsState,
        visualWorkActive = visualWorkActive,
        debugInfo = debugInfo,
        pendingUserAction = pendingUserAction,
    )
    var playbackIssueSignal by insightDiagnosticState.playbackIssueSignalState
    var dismissedPlaybackIssueTypes by insightDiagnosticState.dismissedPlaybackIssueTypesState
    var softwareOverloadBannerVisible by softwareOverloadBannerVisibleState
    SoftwareDecodeOverloadOverlayHost(
        bvid = bvid,
        cid = cid,
        debugInfo = debugInfo,
        currentQuality = currentQuality,
        qualityIds = qualityIds,
        qualityLabels = qualityLabels,
        switchableQualityIds = switchableQualityIds,
        isScreenLocked = isScreenLocked,
        suppressTransientOverlays = suppressTransientOverlaysForTransition,
        onQualitySelected = onQualitySelected,
        onReloadVideo = actions.onReloadVideo,
        onVisibilityChanged = { softwareOverloadBannerVisible = it },
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(
                top = topSecondaryOverlayPaddingTop,
                start = 12.dp,
                end = 12.dp,
            ),
    )
    WeakNetworkDegradeOverlayHost(
        player = player,
        mediaKey = "$bvid:$cid",
        currentQuality = currentQuality,
        qualityIds = qualityIds,
        qualityLabels = qualityLabels,
        switchableQualityIds = switchableQualityIds,
        isScreenLocked = isScreenLocked,
        suppressTransientOverlays = suppressTransientOverlaysForTransition,
        suppressedByHigherPriorityBanner = softwareOverloadBannerVisible,
        isBufferingSuppressed = isSeekScrubbing || isQualitySwitching,
        onSelectLowerQuality = { target -> onQualitySelected(target.index) },
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(
                top = topSecondaryOverlayPaddingTop,
                start = 12.dp,
                end = 12.dp,
            ),
    )

    PlaybackInsightOverlay(
        insightMode = insightMode,
        hasMeasuredData = insightDiagnosticState.debugRows.isNotEmpty(),
        isVisible = isVisible,
        isScreenLocked = isScreenLocked,
        insightPresentation = insightDiagnosticState.insightPresentation,
        isFullscreen = isFullscreen,
        insightDetailsState = showInsightDetailsState,
        topSecondaryOverlayPaddingTop = topSecondaryOverlayPaddingTop,
        overlayVisualPolicy = overlayVisualPolicy,
        diagnosticEvents = diagnosticEvents,
        playerDiagnosticLoggingEnabled = playerDiagnosticLoggingEnabled,
        drawerHazeState = drawerHazeState,
        insightPanelLayoutPolicy = insightDiagnosticState.insightPanelLayoutPolicy,
        presentationProvider = {
            val localProgress = progressState.value
            resolvePlaybackInsightPresentation(
                insightDiagnosticState.effectiveDebugInfo.copy(
                    forwardBuffer = "${(localProgress.buffered - localProgress.current).coerceAtLeast(0L)} ms",
                ),
                context,
            )
        },
        exportDiagnosticReport = insightDiagnosticState.exportDiagnosticReport,
    )

    PlaybackIssueBanner(
        playbackIssueSignal = if (playerDiagnosticLoggingEnabled) playbackIssueSignal else null,
        exportDiagnosticReport = insightDiagnosticState.exportDiagnosticReport,
        onOpenDetails = { showInsightDetailsState.value = true },
        onDismissIssue = { signal ->
            dismissedPlaybackIssueTypes = dismissedPlaybackIssueTypes + signal.type
            playbackIssueSignal = null
        },
    )
}

@Composable
private fun rememberVideoPlayerOverlayInsightAndDiagnosticState(
    context: android.content.Context,
    state: VideoPlayerOverlayState,
    configuration: android.content.res.Configuration,
    showInsightDetailsState: MutableState<Boolean>,
    visualWorkActive: Boolean,
    debugInfo: PlaybackDebugInfo,
    pendingUserAction: com.android.purebilibili.feature.video.playback.session.PendingPlaybackUserAction?,
): VideoPlayerOverlayInsightAndDiagnosticState {
    val player = state.player
    val bvid = state.bvid
    val cid = state.cid
    val insightMode = state.insightMode
    val isVisible = state.isVisible
    val isScreenLocked = state.isScreenLocked
    val realResolution = state.realResolution
    val playerViewportSize = state.playerViewportSize
    val currentVideoUrl = state.currentVideoUrl
    val currentCdnIndex = state.currentCdnIndex
    val cdnCount = state.cdnCount
    val playerDiagnosticLoggingEnabled = state.playerDiagnosticLoggingEnabled
    val title = state.title
    val videoTitle = state.videoTitle
    val diagnosticEvents = state.diagnosticEvents
    val hasRenderedFirstFrame = state.hasRenderedFirstFrame

    val progressInViewportState = remember { mutableStateOf(false) }
    val insightLevel = remember(debugInfo) {
        resolvePlaybackInsightLevel(debugInfo)
    }
    val insightUiRequested = showInsightDetailsState.value || (insightMode != PlayerSettingsStore.PlayerInsightMode.OFF &&
        shouldShowPlaybackInsightHud(
            mode = insightMode,
            hasMeasuredData = true,
            controlsVisible = isVisible,
            screenLocked = isScreenLocked,
            level = insightLevel,
        ))
    val sampleInsightDetails = visualWorkActive && insightUiRequested
    val effectiveDebugInfo = if (!sampleInsightDetails) debugInfo else remember(
        debugInfo,
        realResolution,
        playerViewportSize,
        currentVideoUrl,
        currentCdnIndex,
        cdnCount,
        player.playbackState,
        player.currentPosition,
        player.bufferedPosition,
    ) {
        val viewport = playerViewportSize
            .takeIf { it.width > 0 && it.height > 0 }
            ?.let { "${it.width} x ${it.height}" }
            .orEmpty()
        val cdnHost = runCatching { android.net.Uri.parse(currentVideoUrl).host.orEmpty() }
            .getOrDefault("")
        debugInfo.copy(
            resolution = debugInfo.resolution.ifBlank { realResolution },
            playerViewport = viewport,
            cdnHost = cdnHost,
            cdnIndex = "${currentCdnIndex + 1}/${cdnCount.coerceAtLeast(1)}",
            networkType = NetworkUtils.getNetworkTypeLabel(context),
            forwardBuffer = "${(player.bufferedPosition - player.currentPosition).coerceAtLeast(0L)} ms",
        )
    }
    val panelFrameRateLabel = rememberPanelFrameRateLabel(active = sampleInsightDetails)
    val debugRows = remember(context, sampleInsightDetails, effectiveDebugInfo, panelFrameRateLabel) {
        if (!sampleInsightDetails) emptyList() else {
            val bwSnapshot = com.android.purebilibili.core.player.PlaybackBandwidthLimiter.snapshot()
            val cacheStats = com.android.purebilibili.core.player.PlaybackMediaCache.snapshotStats()
            val extraRows = buildList {
                add(DebugStatRow("Panel rate", panelFrameRateLabel))
                val realtimeSpeed = formatPlaybackNetworkSpeed(bwSnapshot.realtimeBytesPerSec.takeIf { it > 0L })
                if (realtimeSpeed != null) {
                    val limitSuffix = formatPlaybackNetworkSpeed(bwSnapshot.effectiveLimitBytesPerSec.takeIf { it > 0L })
                        ?.let { " / 限速 $it" }.orEmpty()
                    add(DebugStatRow("Media rate", "$realtimeSpeed$limitSuffix"))
                }
                cacheStats.hitRatePercent?.let { hit ->
                    add(DebugStatRow("Cache hit", "$hit%"))
                }
            }
            resolvePlaybackDebugRows(effectiveDebugInfo, context)
                .plus(extraRows)
                .filter { it.value.isNotBlank() }
        }
    }
    val insightPresentation = remember(context, sampleInsightDetails, effectiveDebugInfo) {
        if (sampleInsightDetails) resolvePlaybackInsightPresentation(effectiveDebugInfo, context)
        else PlaybackInsightPresentation(
            summary = "", level = PlaybackInsightLevel.UNAVAILABLE, statusText = "", sections = emptyMap(),
        )
    }
    val insightPanelLayoutPolicy = remember(
        configuration.screenWidthDp,
        configuration.screenHeightDp,
    ) {
        resolvePlaybackInsightPanelLayoutPolicy(
            screenWidthDp = configuration.screenWidthDp,
            screenHeightDp = configuration.screenHeightDp,
        )
    }
    val playbackIssueMonitoringEnabled = playerDiagnosticLoggingEnabled && visualWorkActive &&
        !state.isAudioOnly
    var bufferingStartedAtMs by remember(player, bvid, cid) { mutableLongStateOf(0L) }
    var waitingFirstFrameStartedAtMs by remember(player, bvid, cid) { mutableLongStateOf(0L) }
    val playbackIssueSignalState = remember(player, bvid, cid) { mutableStateOf<PlaybackIssueSignal?>(null) }
    val dismissedPlaybackIssueTypesState = remember(player, bvid, cid) {
        mutableStateOf(setOf<PlaybackIssueType>())
    }
    val exportDiagnosticReport: (PlaybackIssueSignal?) -> String = remember(
        player,
        title,
        videoTitle,
        bvid,
        cid,
        effectiveDebugInfo,
        realResolution,
        playerViewportSize,
        currentVideoUrl,
        currentCdnIndex,
        cdnCount,
        diagnosticEvents,
        pendingUserAction,
        playerDiagnosticLoggingEnabled,
    ) {
        { issue ->
            val liveDebugInfo = effectiveDebugInfo.copy(
                resolution = effectiveDebugInfo.resolution.ifBlank { realResolution },
                playerViewport = playerViewportSize.takeIf { it.width > 0 && it.height > 0 }
                    ?.let { "${it.width} x ${it.height}" }.orEmpty(),
                cdnHost = runCatching { android.net.Uri.parse(currentVideoUrl).host.orEmpty() }.getOrDefault(""),
                cdnIndex = "${currentCdnIndex + 1}/${cdnCount.coerceAtLeast(1)}",
                networkType = NetworkUtils.getNetworkTypeLabel(context),
                forwardBuffer = "${(player.bufferedPosition - player.currentPosition).coerceAtLeast(0L)} ms",
            )
            buildPlaybackDiagnosticReport(
                title = videoTitle.ifBlank { title },
                bvid = bvid,
                cid = cid,
                currentPositionMs = player.currentPosition,
                bufferedPositionMs = player.bufferedPosition,
                debugInfo = liveDebugInfo,
                recentEvents = buildList {
                    issue?.let { add("detectedIssue=${it.type}") }
                    pendingUserAction?.let { action ->
                        add(
                            "pendingUserAction=${action.type} ageMs=${System.currentTimeMillis() - action.requestedAtMs}"
                        )
                    }
                    addAll(diagnosticEvents?.value.orEmpty())
                },
            )
        }
    }
    LaunchedEffect(
        player,
        bvid,
        cid,
        playbackIssueMonitoringEnabled,
        player.playbackState,
        player.playWhenReady,
        hasRenderedFirstFrame,
    ) {
        if (!playbackIssueMonitoringEnabled) {
            bufferingStartedAtMs = 0L
            waitingFirstFrameStartedAtMs = 0L
            playbackIssueSignalState.value = null
            return@LaunchedEffect
        }
        val now = System.currentTimeMillis()
        bufferingStartedAtMs = when {
            player.playbackState == Player.STATE_BUFFERING && player.playWhenReady ->
                if (bufferingStartedAtMs == 0L) now else bufferingStartedAtMs
            else -> 0L
        }
        waitingFirstFrameStartedAtMs = when {
            player.playbackState == Player.STATE_READY &&
                player.playWhenReady &&
                !hasRenderedFirstFrame ->
                if (waitingFirstFrameStartedAtMs == 0L) now else waitingFirstFrameStartedAtMs
            else -> 0L
        }
        val currentSignal = resolvePlaybackIssueSignal(
            playbackState = player.playbackState,
            playWhenReady = player.playWhenReady,
            firstFrameRendered = hasRenderedFirstFrame,
            bufferingDurationMs = if (bufferingStartedAtMs > 0L) now - bufferingStartedAtMs else 0L,
            waitingFirstFrameDurationMs = if (waitingFirstFrameStartedAtMs > 0L) {
                now - waitingFirstFrameStartedAtMs
            } else {
                0L
            },
        )
        if (currentSignal == null) {
            playbackIssueSignalState.value = null
        }
    }
    LaunchedEffect(
        player,
        playbackIssueMonitoringEnabled,
        hasRenderedFirstFrame,
        bufferingStartedAtMs,
        waitingFirstFrameStartedAtMs,
        dismissedPlaybackIssueTypesState.value,
        pendingUserAction,
    ) {
        if (!playbackIssueMonitoringEnabled) {
            playbackIssueSignalState.value = null
            return@LaunchedEffect
        }
        while (isActive) {
            val now = System.currentTimeMillis()
            val playbackSignal = resolvePlaybackIssueSignal(
                playbackState = player.playbackState,
                playWhenReady = player.playWhenReady,
                firstFrameRendered = hasRenderedFirstFrame,
                bufferingDurationMs = if (bufferingStartedAtMs > 0L) now - bufferingStartedAtMs else 0L,
                waitingFirstFrameDurationMs = if (waitingFirstFrameStartedAtMs > 0L) {
                    now - waitingFirstFrameStartedAtMs
                } else {
                    0L
                },
            )
            val actionSignal = pendingUserAction?.let { action ->
                resolvePlaybackActionNoResponseSignal(
                    actionType = action.type,
                    actionAgeMs = now - action.requestedAtMs,
                    hasPlayerResponded = false,
                )
            }
            val signal = actionSignal ?: playbackSignal
            if (signal != null && signal.type !in dismissedPlaybackIssueTypesState.value) {
                playbackIssueSignalState.value = signal
            }
            if (!shouldMonitorPlaybackIssues(
                    diagnosticsEnabled = playbackIssueMonitoringEnabled,
                    bufferingStartedAtMs = bufferingStartedAtMs,
                    waitingFirstFrameStartedAtMs = waitingFirstFrameStartedAtMs,
                    hasPendingUserAction = pendingUserAction != null,
                )
            ) {
                break
            }
            delay(1000)
        }
    }
    return VideoPlayerOverlayInsightAndDiagnosticState(
        showInsightDetailsState = showInsightDetailsState,
        visualWorkActive = visualWorkActive,
        progressInViewportState = progressInViewportState,
        insightLevel = insightLevel,
        effectiveDebugInfo = effectiveDebugInfo,
        debugRows = debugRows,
        insightPresentation = insightPresentation,
        insightPanelLayoutPolicy = insightPanelLayoutPolicy,
        playbackIssueSignalState = playbackIssueSignalState,
        dismissedPlaybackIssueTypesState = dismissedPlaybackIssueTypesState,
        exportDiagnosticReport = exportDiagnosticReport,
    )
}

@Composable
private fun OverlayBandwidthTelemetryBadge(
    visible: Boolean,
    player: Player,
    topPadding: Dp,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    var label by remember(player) { mutableStateOf<String?>(null) }
    LaunchedEffect(visible, player) {
        while (true) {
            val snapshot = com.android.purebilibili.core.player.PlaybackBandwidthLimiter.snapshot()
            if (snapshot.isActive) {
                val forwardBufferMs = (player.bufferedPosition - player.currentPosition).coerceAtLeast(0L)
                label = formatPlaybackBandwidthTelemetryLabel(
                    forwardBufferMs = forwardBufferMs,
                    realtimeBytesPerSec = snapshot.realtimeBytesPerSec,
                    limitBytesPerSec = snapshot.effectiveLimitBytesPerSec,
                )
            } else {
                label = null
            }
            delay(1000L)
        }
    }
    val text = label ?: return
    Surface(
        color = Color.Black.copy(alpha = 0.56f),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.padding(top = topPadding + 4.dp),
    ) {
        AppText(
            text = text,
            color = Color.White.copy(alpha = 0.92f),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
