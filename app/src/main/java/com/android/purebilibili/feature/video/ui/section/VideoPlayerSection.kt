// 文件路径: feature/video/VideoPlayerSection.kt
package com.android.purebilibili.feature.video.ui.section

import com.android.purebilibili.feature.video.VideoDetailEntryCover
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionVisualSpec
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.animation.core.MutableTransitionState
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import com.android.purebilibili.core.ui.components.suppressGlobalImagePlaceholder
import com.android.purebilibili.core.util.toUserFriendlyMessage

import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.store.LongPressSpeedSlideMode
import com.android.purebilibili.core.store.PlayerInteractionSettings

import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.feature.video.playback.next.resolveSeasonWatchTarget
import com.android.purebilibili.feature.video.ui.overlay.NextWatchOverlay

import coil3.request.crossfade

import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.danmaku.rememberDanmakuManager
import com.android.purebilibili.feature.video.danmaku.filterVisibleCommandDanmakuItems
import com.android.purebilibili.feature.video.danmaku.resolveHotDanmakuSlotHeightPx
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.viewmodel.CommentSubjectKey
import com.android.purebilibili.feature.video.viewmodel.resolveReplyCount
import com.android.purebilibili.feature.video.viewmodel.withEngagementUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.ui.overlay.FullscreenDoubleTapAction
import com.android.purebilibili.feature.video.ui.overlay.JumpAheadCandidate
import com.android.purebilibili.feature.video.ui.overlay.InlineVideoStatusBarState
import com.android.purebilibili.feature.video.ui.overlay.VideoPlayerOverlay
import com.android.purebilibili.feature.video.ui.overlay.VideoPlayerOverlayState
import com.android.purebilibili.feature.video.ui.overlay.VideoPlayerOverlayActions
import com.android.purebilibili.feature.video.ui.overlay.hotDanmakuBarMinHeightPx
import com.android.purebilibili.feature.video.ui.overlay.nextFullscreenSeekFeedbackEvent
import com.android.purebilibili.feature.video.ui.overlay.resolveFullscreenDoubleTapAction
import com.android.purebilibili.feature.video.ui.overlay.resolveLandscapeEndDrawerReservedWidthDp
import com.android.purebilibili.feature.video.ui.overlay.resolveLandscapeEndDrawerLayoutPolicy
import com.android.purebilibili.feature.video.ui.components.SponsorSkipButton
import com.android.purebilibili.feature.video.ui.components.LocalPlaybackRecoveryUpdate
import com.android.purebilibili.feature.video.ui.components.LocalCopyPlaybackRecoveryReport
import com.android.purebilibili.feature.video.ui.components.SponsorContributionOverlay
import com.android.purebilibili.feature.video.ui.components.DanmakuPoolSheet
import com.android.purebilibili.feature.video.viewmodel.SponsorContributionUiState
import com.android.purebilibili.feature.video.ui.components.TwoFingerSpeedFeedbackOverlay
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.applyPlayerViewResizeMode
import com.android.purebilibili.feature.video.ui.components.resolvePlayerHandoffContentScale
import com.android.purebilibili.feature.video.ui.components.resolvePlayerViewportAspectRatio
import com.android.purebilibili.feature.video.ui.components.resolveSafeVideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.resolveVideoViewportLayout
import com.android.purebilibili.feature.video.ui.components.schedulePlayerViewViewportRefresh
import com.android.purebilibili.feature.video.ui.components.cancelPlayerViewViewportRefresh
import com.android.purebilibili.feature.video.ui.components.shouldUseFillMaxPlayerViewport
import com.android.purebilibili.feature.video.ui.components.toAnime4KDisplayScaleMode
import com.android.purebilibili.feature.video.ui.components.toDanmakuMaskScaleMode
import com.android.purebilibili.feature.video.ui.components.toFullscreenAspectRatio
import com.android.purebilibili.feature.video.ui.components.toVideoAspectRatio
import com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayHost
import com.android.purebilibili.feature.video.ui.gesture.SwipeToFullscreenHint
import com.android.purebilibili.feature.video.ui.gesture.detectEdgeSafeDragGestures
import com.android.purebilibili.feature.video.ui.gesture.detectPlayerTapGestures
import com.android.purebilibili.feature.video.ui.gesture.LockedTwoFingerSpeedAxis
import com.android.purebilibili.feature.video.ui.gesture.TwoFingerSpeedGestureMode
import com.android.purebilibili.feature.video.ui.gesture.resolveLockedTwoFingerSpeedAxis
import com.android.purebilibili.feature.video.ui.gesture.resolveTwoFingerGesturePlaybackSpeed
import com.android.purebilibili.feature.video.ui.gesture.resolveTwoFingerSpeedGestureMode
import com.android.purebilibili.feature.video.playback.policy.resolveDisplayedQualityId
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.core.ui.motion.emphasizedEnterTween
import com.android.purebilibili.core.ui.motion.emphasizedExitTween
import com.android.purebilibili.core.ui.transition.LocalVideoCardTransitionBackgroundState
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import androidx.compose.runtime.withFrameNanos
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.data.model.response.VideoshotData
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.progress.PbpProgressData
import com.android.purebilibili.feature.video.progress.PbpRidgeSample
import com.android.purebilibili.feature.video.ui.overlay.HotDanmakuBar
import com.android.purebilibili.feature.video.progress.buildPbpRidgeSamples

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.LayoutInflater
import android.view.Surface
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import com.android.purebilibili.feature.video.ui.gesture.PlayerGestureInputSurface
import androidx.compose.foundation.clickable
import com.android.purebilibili.feature.video.ambient.AmbientPresentation
import com.android.purebilibili.feature.video.ambient.AmbientFrameController
import com.android.purebilibili.feature.video.ambient.LocalAmbientPresentation
import com.android.purebilibili.feature.video.ambient.LocalAmbientController
import com.android.purebilibili.feature.video.ambient.PlayerAmbientGlow
import com.android.purebilibili.feature.video.ambient.BindPlayerAmbient
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
// 🌈 Material Icons Extended - 亮度图标
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.boundsInWindow
import com.android.purebilibili.feature.video.ui.components.LocalPlayerPanelViewport
import com.android.purebilibili.feature.video.ui.components.PlayerPanelViewportState
import androidx.compose.ui.layout.layout
import com.android.purebilibili.feature.video.ui.components.landscapeEndDrawerPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalView
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Density
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.activity.compose.LocalActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.android.purebilibili.core.player.rememberPlaybackWindowMinimumLifecycle
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed
import coil3.BitmapImage
import com.android.purebilibili.feature.video.ui.overlay.InlineStatusBarImage
import com.android.purebilibili.feature.video.ui.overlay.rememberVideoDetailOpeningCoverImage
import androidx.compose.ui.layout.ContentScale
import com.android.purebilibili.feature.video.screen.videoInputDiagnostics
import com.android.purebilibili.core.ui.LocalVideoDetailNavigationTransitionScope
import com.android.purebilibili.core.ui.transition.LocalMiuixVideoCardTransitionState
import androidx.compose.ui.layout.onSizeChanged
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.VideoSize
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.store.DanmakuSettings
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.FullscreenAspectRatio
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.performance.TrackJankStateFlag
import com.android.purebilibili.core.ui.performance.TrackJankStateValue
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.LocalVideoTransitionAdaptiveInfo
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionPlaybackIntent
import com.android.purebilibili.core.ui.transition.VIDEO_SHARED_COVER_ASPECT_RATIO
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.resolveVideoSharedCoverCacheKey
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionPlaybackIntent
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionSourceCornerDp
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionVisualSpec
import com.android.purebilibili.core.ui.transition.videoSharedElementBoundsTransformSpec
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.homeCoverDecodePolicy
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.feature.screenshot.AppScreenshotGestureBlockState
import com.android.purebilibili.plugin.sdk.Anime4KConfig
import com.android.purebilibili.feature.anime4k.Anime4KBypassReason
import com.android.purebilibili.feature.anime4k.ANIME4K_FIRST_FRAME_FALLBACK_TIMEOUT_MS
import com.android.purebilibili.feature.anime4k.isAnime4KGles3Available
import com.android.purebilibili.feature.anime4k.resolveInitialVideoEnhancementEnabled
import com.android.purebilibili.feature.anime4k.resolveAnime4KOutputDecision
import com.android.purebilibili.feature.anime4k.shouldFallbackAnime4KBeforeFirstFrame
import com.android.purebilibili.feature.anime4k.gl.Anime4KGLSurfaceView
import com.android.purebilibili.plugin.sdk.VideoEnhancementPluginApi
import com.android.purebilibili.core.subtitle.SUBTITLE_GAP_HOLD_MS
import com.android.purebilibili.feature.video.subtitle.SubtitleDisplayMode
import com.android.purebilibili.feature.video.subtitle.normalizeSubtitleVerticalOffsetFraction
import com.android.purebilibili.feature.video.subtitle.resolveSubtitleDisplayTextAt
import com.android.purebilibili.feature.video.subtitle.shouldRenderPrimarySubtitle
import com.android.purebilibili.feature.video.subtitle.shouldRenderSecondarySubtitle
import com.android.purebilibili.feature.video.usecase.playPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction
import com.android.purebilibili.feature.video.player.PlayerKeyAction
import com.android.purebilibili.feature.video.player.calculateSeekTargetPositionMs
import com.android.purebilibili.feature.video.player.rememberPlayerKeyboardFocusRequester
import com.android.purebilibili.feature.video.player.resolvePlayerKeyAction
import com.android.purebilibili.feature.video.ui.components.rememberVideoScreenshotAction
import com.android.purebilibili.feature.video.playback.session.PlaybackSeekSessionState
import com.android.purebilibili.feature.video.playback.session.SEEK_PLAYBACK_RECOVERY_DELAY_MS
import com.android.purebilibili.feature.video.playback.session.shouldAttemptPlaybackRecoveryAfterSeek
import com.android.purebilibili.feature.video.playback.session.cancelPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.commitPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.expirePendingPlaybackSeek
import com.android.purebilibili.feature.video.playback.session.finishPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.resetPlaybackSeekSessionForActivePlayback
import com.android.purebilibili.feature.video.playback.session.startPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.syncPlaybackSeekSession
import com.android.purebilibili.feature.video.playback.session.updatePlaybackSeekInteraction
import dev.chrisbanes.haze.HazeState
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.feature.video.ui.overlay.LocalPlayerLevelGestureActive
import com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop
import top.yukonga.miuix.kmp.blur.Backdrop
import com.android.purebilibili.core.ui.AppStatusPillBus

@Composable
private fun PlaybackSourceError(
    onRetry: (() -> Unit)?,
    onCopyReport: () -> Unit,
    recoveryMessage: String?,
    modifier: Modifier = Modifier,
) {
    AppSurface(
        modifier = modifier.padding(horizontal = 12.dp).widthIn(max = 240.dp),
        shape = AppShapes.container(ContainerLevel.Card),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppText(
                text = "播放线路暂不可用",
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            if (recoveryMessage != null) {
                AppText(
                    text = recoveryMessage,
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onRetry != null) {
                    AppButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                        AppText("重试")
                    }
                }
                AppTextButton(onClick = onCopyReport, modifier = Modifier.heightIn(min = 48.dp)) {
                    AppText("复制诊断")
                }
            }
        }
    }
}

@Composable
private fun VideoPlayerOverlayHost(
    panelViewport: PlayerPanelViewportState?,
    levelGestureActive: Boolean,
    pageBackdropProvider: () -> Backdrop?,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        // 返回预览会重组控件，逐项提供其环境值，避免走多值数组的更新路径。
        CompositionLocalProvider(LocalPlayerPanelViewport provides panelViewport) {
            CompositionLocalProvider(LocalPlayerLevelGestureActive provides levelGestureActive) {
                CompositionLocalProvider(LocalPlayerPageBackdrop provides pageBackdropProvider(), content = content)
            }
        }
    }
}

@Composable
private fun BoxScope.VideoSubtitleOverlayHost(
    player: Player,
    uiState: VideoPlaybackUiState,
    bvid: String,
    subtitleFeatureEnabled: Boolean,
    subtitleOverlayEnabled: Boolean,
    subtitleDisplayMode: SubtitleDisplayMode,
    primaryTextSizeSp: Int,
    secondaryTextSizeSp: Int,
    initialVerticalOffsetFraction: Float,
    positionLocked: Boolean,
    isInPipMode: Boolean,
    isAudioOnly: Boolean,
    suppressSubtitleOverlay: Boolean,
    isFullscreen: Boolean,
    controlsVisibleProvider: () -> Boolean,
    endDrawerReservedWidthProvider: () -> Dp,
    playerViewportSizeState: State<IntSize>,
    bottomControlsHeightPx: Int,
    persistentBottomOverlayHeightProvider: () -> Int = { 0 },
) {
    val keepSubtitleOverlayMounted =
        uiState is VideoPlaybackUiState.Success &&
            com.android.purebilibili.feature.video.subtitle.shouldKeepSubtitleOverlayMounted(
                overlayEnabled = subtitleOverlayEnabled,
                isInPipMode = isInPipMode,
                isAudioOnly = isAudioOnly,
                suppressOverlay = suppressSubtitleOverlay,
            )
    if (!keepSubtitleOverlayMounted) return
    // 实测视口只影响字幕定位，尺寸到达时不让调用方重组播放器与其他覆盖层。
    val playerViewportSize = playerViewportSizeState.value

    val context = LocalContext.current
    val subtitleOwner = uiState as VideoPlaybackUiState.Success
    val subtitleSession = remember(subtitleOwner.info.bvid, subtitleOwner.info.cid) {
        com.android.purebilibili.feature.video.subtitle.PiliSubtitleSessions.get(
            subtitleOwner.info.bvid, subtitleOwner.info.cid
        )
    }
    if (subtitleSession.selectedTrackKey != null) return
    val appearance by remember(context) {
        com.android.purebilibili.feature.video.subtitle.SubtitleToolsStore.appearance(context)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.feature.video.ui.components.PlayerSubtitleAppearance()
    )
    val timingOffsetMs = subtitleSession.timeOffsetMs
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val settingsScope = rememberCoroutineScope()
    val subtitlePollingIdentity = remember(uiState) {
        val success = uiState as? VideoPlaybackUiState.Success
        com.android.purebilibili.feature.video.subtitle.resolveSubtitlePositionPollingIdentity(
            bvid = success?.info?.bvid,
            cid = success?.info?.cid ?: 0L,
        )
    }
    val subtitleTimeline = remember(
        subtitleOwner.subtitlePrimaryCues, subtitleOwner.subtitleSecondaryCues, timingOffsetMs,
    ) {
        com.android.purebilibili.feature.video.subtitle.subtitlePositionTimeline(
            subtitleOwner.subtitlePrimaryCues, subtitleOwner.subtitleSecondaryCues, timingOffsetMs,
            endHoldMs = SUBTITLE_GAP_HOLD_MS,
        )
    }
    val subtitlePositionState = com.android.purebilibili.core.player.rememberPlaybackPosition(
        player = player,
        identity = subtitlePollingIdentity,
        enabled = subtitleFeatureEnabled &&
            (subtitleOwner.subtitlePrimaryCues.isNotEmpty() || subtitleOwner.subtitleSecondaryCues.isNotEmpty()),
        timeline = subtitleTimeline,
    )
    val ownerMatchesCurrentVideo = subtitleOwner.subtitleOwnerBvid == subtitleOwner.info.bvid &&
        subtitleOwner.subtitleOwnerCid == subtitleOwner.info.cid
    val (subtitlePrimaryTextState, subtitleSecondaryTextState) =
        com.android.purebilibili.feature.video.subtitle.rememberSubtitleLineStates(
            positionState = subtitlePositionState,
            primaryCues = subtitleOwner.subtitlePrimaryCues,
            secondaryCues = subtitleOwner.subtitleSecondaryCues,
            displayMode = subtitleDisplayMode,
            timeOffsetMs = timingOffsetMs,
            enabled = subtitleFeatureEnabled && ownerMatchesCurrentVideo,
        )

    var subtitleVerticalOffsetFraction by rememberSaveable(bvid) {
        mutableFloatStateOf(initialVerticalOffsetFraction)
    }
    var isDraggingSubtitleOffset by remember { mutableStateOf(false) }
    LaunchedEffect(initialVerticalOffsetFraction, bvid) {
        if (!isDraggingSubtitleOffset) {
            subtitleVerticalOffsetFraction = initialVerticalOffsetFraction
        }
    }

    val navigationBottomInsetPx = WindowInsets.navigationBars.getBottom(density)
    val defaultSubtitleAppearance = remember {
        com.android.purebilibili.feature.video.ui.components.PlayerSubtitleAppearance()
    }
    val useDefaultGlassSubtitleInsets =
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled &&
            appearance.horizontalPadding == defaultSubtitleAppearance.horizontalPadding &&
            appearance.bottomPadding == defaultSubtitleAppearance.bottomPadding
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .landscapeEndDrawerPadding(endDrawerReservedWidthProvider)
            .offset {
                val viewportHeightPx = playerViewportSize.height
                    .takeIf { it > 0 }
                    ?: with(density) { configuration.screenHeightDp.dp.roundToPx() }
                val subtitleBottomOffsetPx = resolveSubtitleBottomOffsetPx(
                    isFullscreen = isFullscreen,
                    controlsVisible = controlsVisibleProvider(),
                    positionLocked = positionLocked,
                    navigationInsetPx = navigationBottomInsetPx,
                    bottomControlsHeightPx = bottomControlsHeightPx,
                    density = density.density,
                    persistentBottomOverlayHeightPx = persistentBottomOverlayHeightProvider(),
                )
                IntOffset(
                    x = 0,
                    y = (viewportHeightPx * subtitleVerticalOffsetFraction).roundToInt() -
                        subtitleBottomOffsetPx
                )
            }
            .then(
                // 玻璃默认间距只用于未调整边距的字幕；自定义边距按保存值参与布局。
                // 原生 MD3/Miuix 继续使用既有的左右、底部边距，不继承玻璃尺寸。
                if (useDefaultGlassSubtitleInsets) Modifier
                    .fillMaxWidth(0.9f)
                    .padding(horizontal = 10.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                else Modifier
                    .fillMaxWidth()
                    .padding(horizontal = appearance.horizontalPadding.dp)
                    .padding(bottom = appearance.bottomPadding.dp)
            )
            .then(
                if (positionLocked) {
                    Modifier
                } else {
                    Modifier.pointerInput(playerViewportSize.height) {
                        detectDragGestures(
                            onDragStart = { isDraggingSubtitleOffset = true },
                            onDragEnd = {
                                isDraggingSubtitleOffset = false
                                settingsScope.launch {
                                    SettingsManager.setSubtitleVerticalOffsetFraction(
                                        context,
                                        subtitleVerticalOffsetFraction
                                    )
                                }
                            },
                            onDragCancel = { isDraggingSubtitleOffset = false },
                            onDrag = { change, dragAmount ->
                                val screenHeightPx = playerViewportSize.height
                                    .takeIf { it > 0 }
                                    ?.toFloat()
                                    ?: with(density) {
                                        configuration.screenHeightDp.dp.toPx()
                                    }.coerceAtLeast(1f)
                                subtitleVerticalOffsetFraction =
                                    normalizeSubtitleVerticalOffsetFraction(
                                        subtitleVerticalOffsetFraction + dragAmount.y / screenHeightPx
                                    )
                                change.consume()
                            }
                        )
                    }
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        com.android.purebilibili.feature.video.subtitle.PiliDualSubtitleLines(
            primaryTextProvider = { subtitlePrimaryTextState.value },
            secondaryTextProvider = { subtitleSecondaryTextState.value },
            appearance = appearance,
            primaryTextSizeSp = primaryTextSizeSp,
            secondaryTextSizeSp = secondaryTextSizeSp,
            isFullscreen = isFullscreen,
            useLocalTextStyleForGlass = true,
        )
    }
}

@Composable
internal fun BoxScope.VideoPlayerJumpAheadChip(
    candidate: com.android.purebilibili.feature.video.ui.overlay.JumpAheadCandidate?,
    generation: Long,
    enabled: Boolean,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    isScreenLocked: Boolean,
    onJumpAhead: (Long) -> Unit,
    onClearCandidate: () -> Unit,
) {
    LaunchedEffect(generation) {
        if (generation > 0L) {
            delay(3200L)
            onClearCandidate()
        }
    }
    AnimatedVisibility(
        visible = candidate != null && enabled && !isInPipMode && !isScreenLocked,
        enter = fadeIn(animationSpec = tween(160)) + slideInHorizontally(initialOffsetX = { it / 3 }),
        exit = fadeOut(animationSpec = tween(180)),
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = if (isFullscreen) 84.dp else 56.dp)
            .zIndex(122f),
    ) {
        if (candidate != null) {
            AppSurface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                        onJumpAhead(candidate.targetPositionMs)
                        onClearCandidate()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppText(
                        text = "${candidate.label} →",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.VideoPlayerUpNextAndDrawerOverlays(
    bvid: String,
    uiState: VideoPlaybackUiState,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    isInPipMode: Boolean,
    isScreenLocked: Boolean,
    controlsVisible: State<Boolean>,
    hasBottomCenterHintSpace: Boolean,
    fullscreenSwipeUpMoreEnabled: Boolean,
    showFullscreenRelatedDrawer: Boolean,
    onShowFullscreenRelatedDrawerChange: (Boolean) -> Unit,
    playbackCompletionBehavior: com.android.purebilibili.core.store.PlaybackCompletionBehavior,
    endScreenNextCountdownEnabled: Boolean,
    endScreenCountdownDismissed: Boolean,
    onDismissEndScreenCountdown: () -> Unit,
    endScreenNextVideo: com.android.purebilibili.data.model.response.RelatedVideo?,
    endScreenCountdownSeconds: Int?,
    queuedNextItem: com.android.purebilibili.feature.video.player.PlaylistItem?,
    relatedVideos: List<com.android.purebilibili.data.model.response.RelatedVideo>,
    queuedPlaylist: List<com.android.purebilibili.feature.video.player.PlaylistItem>,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
) {
    val showControls by controlsVisible
    var fullscreenDrawerHintVisible by remember(bvid) { mutableStateOf(false) }
    LaunchedEffect(
        isFullscreen,
        showControls,
        isScreenLocked,
        hasBottomCenterHintSpace,
        fullscreenSwipeUpMoreEnabled,
        showFullscreenRelatedDrawer,
        isInPipMode,
        isPortraitFullscreen,
        relatedVideos.isNotEmpty(),
        queuedPlaylist.isNotEmpty(),
    ) {
        val shouldShowHint = isFullscreen &&
            showControls &&
            !isScreenLocked &&
            hasBottomCenterHintSpace &&
            fullscreenSwipeUpMoreEnabled &&
            !showFullscreenRelatedDrawer &&
            !isInPipMode &&
            !isPortraitFullscreen &&
            (relatedVideos.isNotEmpty() || queuedPlaylist.isNotEmpty())
        fullscreenDrawerHintVisible = shouldShowHint
        if (shouldShowHint) {
            delay(5_000L)
            fullscreenDrawerHintVisible = false
        }
    }

    val endScreenAllowsAutoNext = playbackCompletionBehavior !=
        com.android.purebilibili.core.store.PlaybackCompletionBehavior.REPEAT_ONE &&
        playbackCompletionBehavior !=
        com.android.purebilibili.core.store.PlaybackCompletionBehavior.STOP_AFTER_CURRENT
    val successInfoForEndScreen = (uiState as? VideoPlaybackUiState.Success)?.info
    val videoPagesForEndScreen = successInfoForEndScreen?.pages.orEmpty()
    val activePageIndexForEndScreen = videoPagesForEndScreen
        .indexOfFirst { it.cid == successInfoForEndScreen?.cid }
        .coerceAtLeast(0)
    val hasNextVideoPage = videoPagesForEndScreen.size > 1 &&
        activePageIndexForEndScreen in 0 until (videoPagesForEndScreen.size - 1)
    val isCompactEndScreen = !isFullscreen && !isPortraitFullscreen
    val showEndScreenNextCard = com.android.purebilibili.feature.video.ui.components.shouldShowEndScreenNextCard(
        enabled = endScreenNextCountdownEnabled,
        isInPipMode = isInPipMode,
        isScreenLocked = isScreenLocked,
        dismissed = endScreenCountdownDismissed || showFullscreenRelatedDrawer,
        nextVideo = endScreenNextVideo,
        countdownSeconds = endScreenCountdownSeconds,
        allowAutoNext = endScreenAllowsAutoNext,
        hasNextPage = hasNextVideoPage,
    )
    val targetEndScreenBottomPadding = when {
        !isCompactEndScreen -> 78.dp
        showControls -> 46.dp
        else -> 12.dp
    }
    val endScreenBottomPaddingAnim = remember {
        androidx.compose.animation.core.Animatable(
            initialValue = targetEndScreenBottomPadding,
            typeConverter = androidx.compose.ui.unit.Dp.VectorConverter,
        )
    }
    var wasEndScreenVisible by remember { mutableStateOf(showEndScreenNextCard) }
    LaunchedEffect(showEndScreenNextCard, targetEndScreenBottomPadding) {
        // 仅在卡片可见时驱动间距动画，隐藏期间半屏控件显隐不触发逐帧动画与重组。
        if (showEndScreenNextCard && wasEndScreenVisible) {
            endScreenBottomPaddingAnim.animateTo(
                targetValue = targetEndScreenBottomPadding,
                animationSpec = tween(durationMillis = 180),
            )
        } else if (showEndScreenNextCard) {
            endScreenBottomPaddingAnim.snapTo(targetEndScreenBottomPadding)
        }
        wasEndScreenVisible = showEndScreenNextCard
    }
    com.android.purebilibili.feature.video.ui.components.EndScreenUpNextCountdownCard(
        visible = showEndScreenNextCard,
        nextVideo = endScreenNextVideo,
        countdownSeconds = endScreenCountdownSeconds,
        fromQueue = queuedNextItem != null && endScreenNextVideo?.bvid == queuedNextItem.bvid,
        compact = isCompactEndScreen,
        onPlayNow = { video ->
            onDismissEndScreenCountdown()
            onRelatedVideoClick(video.bvid, null)
        },
        onDismiss = onDismissEndScreenCountdown,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = if (isCompactEndScreen) 10.dp else 16.dp)
            // 在 layout 阶段读取动画偏移，避免每帧触发组合阶段重组。
            .offset {
                androidx.compose.ui.unit.IntOffset(
                    x = 0,
                    y = -endScreenBottomPaddingAnim.value.roundToPx(),
                )
            }
            .zIndex(123f),
    )

    com.android.purebilibili.feature.video.ui.components.FullscreenSwipeUpDrawerHint(
        visible = fullscreenDrawerHintVisible,
        hasQueuedItems = queuedPlaylist.isNotEmpty(),
        onClick = { onShowFullscreenRelatedDrawerChange(true) },
        onSwipeUp = { onShowFullscreenRelatedDrawerChange(true) },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 4.dp)
            .zIndex(124f),
    )

    com.android.purebilibili.feature.video.ui.components.FullscreenSwipeUpRelatedDrawer(
        visible = showFullscreenRelatedDrawer && isFullscreen && fullscreenSwipeUpMoreEnabled && !isInPipMode,
        relatedVideos = relatedVideos,
        queuedItems = queuedPlaylist,
        currentBvid = bvid,
        onVideoClick = { video ->
            onShowFullscreenRelatedDrawerChange(false)
            onRelatedVideoClick(video.bvid, null)
        },
        onQueueItemClick = { item ->
            onShowFullscreenRelatedDrawerChange(false)
            if (item.bvid != bvid) {
                onRelatedVideoClick(item.bvid, null)
            }
        },
        onRemoveQueueItem = { index ->
            com.android.purebilibili.feature.video.player.PlaylistManager.removeQueueItem(index)
        },
        onClearUpcomingQueue = {
            com.android.purebilibili.feature.video.player.PlaylistManager.clearUpcomingQueue()
        },
        onDismiss = { onShowFullscreenRelatedDrawerChange(false) },
        modifier = Modifier.zIndex(125f),
    )
}

@Composable
internal fun VideoPlayerDanmakuPoolHost(
    bvid: String,
    cid: Long,
    danmakuManager: DanmakuManager,
    activeDanmakuScope: DanmakuSettingsScope,
    currentPositionMs: Long,
    likedDanmakuIdsFlow: kotlinx.coroutines.flow.StateFlow<Set<Long>>,
    onSeekTo: (Long) -> Unit,
    onLikeDanmaku: (dmid: Long, like: Boolean) -> Unit,
    onRecallDanmaku: (Long) -> Unit,
    onReportDanmaku: (dmid: Long, reason: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val poolSheetDanmakuLikedIds by likedDanmakuIdsFlow.collectAsStateWithLifecycle()
    var poolReportSnapshot by remember(bvid, cid) {
        mutableStateOf(danmakuManager.getLoadedDanmakuList().toList())
    }
    DanmakuPoolSheet(
        danmakuList = poolReportSnapshot,
        videoCid = cid,
        onRefreshSnapshot = {
            danmakuManager.getLoadedDanmakuList().toList().also {
                poolReportSnapshot = it
            }
        },
        upOwnerUserHash = danmakuManager.upOwnerUserHash,
        currentPositionMs = currentPositionMs,
        onSeekTo = onSeekTo,
        likedDanmakuIds = poolSheetDanmakuLikedIds,
        onLikeDanmaku = onLikeDanmaku,
        onRecallDanmaku = onRecallDanmaku,
        onReportDanmaku = onReportDanmaku,
        onReportDanmakuWithDetails = { dmid, reason, explanation, blockUser ->
            val sender = poolReportSnapshot.firstOrNull { it.danmakuId == dmid }?.userHash.orEmpty()
            scope.launch {
                com.android.purebilibili.feature.video.ui.components.submitPiliDanmakuReport(
                    context = context,
                    cid = cid,
                    dmid = dmid,
                    reason = reason,
                    explanation = explanation,
                    userHash = sender,
                    blockUser = blockUser,
                    settingsScope = activeDanmakuScope,
                )
            }
        },
        onBlockSender = { userHash ->
            scope.launch {
                com.android.purebilibili.feature.video.ui.components.blockPiliDanmakuSender(
                    context = context,
                    userHash = userHash,
                    settingsScope = activeDanmakuScope,
                )
            }
        },
        onDismiss = onDismiss,
    )
}

// 相关推荐/同页切集后新播放器 duration 就绪等待参数：
// 最长等待 4s（20 × 200ms），超时按当前可用值加载（仓库层会回退）。
private const val DANMAKU_DURATION_WAIT_ATTEMPTS = 20
private const val DANMAKU_DURATION_WAIT_INTERVAL_MS = 200L
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun VideoPlayerSection(
    state: VideoPlayerSectionState,
    actions: VideoPlayerSectionActions,
    modifier: Modifier = Modifier,
) {
    val hostedAmbient = LocalAmbientPresentation.current
    val ambient = hostedAmbient ?: remember(state.playerState.player) { AmbientPresentation() }
    val ambientController = LocalAmbientController.current ?: remember(ambient) { AmbientFrameController(ambient) }
    val themeConfig = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    val latestRecovery by state.playerState.playbackRecoveryUpdates.collectAsStateWithLifecycle()
    val currentCid = (state.uiState as? VideoPlaybackUiState.Success)?.info?.cid ?: state.requestCid
    val recovery = latestRecovery?.takeIf {
        it.bvid == state.bvid && (currentCid <= 0 || currentCid == it.cid) &&
            it.accountScope == com.android.purebilibili.data.repository.videoPlaybackAccountScope()
    }
    val context = LocalContext.current
    val copyPlaybackReport: () -> Unit = {
        val media = state.uiState as? VideoPlaybackUiState.Success
        val error = (state.uiState as? VideoPlaybackUiState.Error)?.takeIf { it.mediaSourceRefreshFailed }
        val report = state.playerState.playbackNetworkReport(
            bvid = state.bvid,
            cid = currentCid,
            quality = media?.currentQuality,
            videoUrl = media?.playUrl.orEmpty(),
            audioUrl = media?.audioUrl,
            refreshError = error?.error,
        )
        com.android.purebilibili.core.ui.common.copyPlainTextToClipboard(context, report, "播放诊断")
        AppStatusPillBus.showOrToast(context, "播放诊断已复制")
    }
    CompositionLocalProvider(
        LocalAmbientPresentation provides ambient,
        LocalAmbientController provides ambientController,
        LocalPlaybackRecoveryUpdate provides recovery,
        LocalCopyPlaybackRecoveryReport provides copyPlaybackReport,
        com.android.purebilibili.core.ui.LocalAppThemeConfig provides themeConfig.copy(liquidGlassEnabled = themeConfig.playerGlassEnabled),
    ) {
        Box(modifier = modifier) {
            if (!state.isFullscreen && hostedAmbient == null) {
                PlayerAmbientGlow(ambient, fullscreen = false, modifier = Modifier.matchParentSize())
            }
            VideoPlayerSectionContent(
                state = state, actions = actions, onCopyPlaybackReport = copyPlaybackReport,
            )
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun VideoPlayerSectionContent(
    state: VideoPlayerSectionState,
    actions: VideoPlayerSectionActions,
    onCopyPlaybackReport: () -> Unit,
) {
    val sharedSurfaceVisible = com.android.purebilibili.navigation3.LocalNavigationSharedSurfaceVisible.current
    val sharedTextureSurfaceVisible = com.android.purebilibili.navigation3.LocalNavigationSharedTextureSurfaceVisible.current
    val playerState = state.playerState
    var playerInViewport by remember { mutableStateOf(false) }
    val playerVisualWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive() &&
        playerInViewport
    val uiState = state.uiState
    val isFullscreen = state.isFullscreen
    val isInPipMode = state.isInPipMode
    val contentTopInset = state.contentTopInset
    val transitionEnabled = state.transitionEnabled
    val transitionChromeAlphaProvider = state.transitionChromeAlphaProvider
    val danmakuHostActive = state.danmakuHostActive
    val suppressTransientOverlaysForTransition = state.suppressTransientOverlaysForTransition
    val endDrawerRequestKey = state.endDrawerRequestKey
    val landscapeCommentPanelVisible = state.landscapeCommentPanelVisible
    val landscapeCommentPanelOnLeft = state.landscapeCommentPanelOnLeft
    val danmakuComposerVisible = state.danmakuComposerVisible
    val isSendingDanmakuComposer = state.isSendingDanmakuComposer
    val danmakuComposerInitialText = state.danmakuComposerInitialText
    val danmakuComposerInitialAttentionCommand = state.danmakuComposerInitialAttentionCommand
    val danmakuComposerInitialColor = state.danmakuComposerInitialColor
    val danmakuComposerInitialMode = state.danmakuComposerInitialMode
    val danmakuComposerInitialFontSize = state.danmakuComposerInitialFontSize
    val bvid = state.bvid
    val coverUrl = state.coverUrl
    val stationaryListCoverUrl = state.stationaryListCoverUrl
    val stationaryListCoverCacheKey = state.stationaryListCoverCacheKey
    val stationaryListCoverDecodeWidthPx = state.stationaryListCoverDecodeWidthPx
    val stationaryListCoverDecodeHeightPx = state.stationaryListCoverDecodeHeightPx
    val sharedElementBvid = state.sharedElementBvid
    val sponsorSegment = state.sponsorSegment
    val showSponsorSkipButton = state.showSponsorSkipButton
    val sponsorContributionState = state.sponsorContributionState
    val currentCdnIndex = state.currentCdnIndex
    val cdnCount = state.cdnCount
    val cdnLineDiagnostics = state.cdnLineDiagnostics
    val isCdnProbing = state.isCdnProbing
    val isAudioOnly = state.isAudioOnly
    val sleepTimerMinutes = state.sleepTimerMinutes
    val videoshotData = state.videoshotData
    val viewPoints = state.viewPoints
    val sponsorMarkers = state.sponsorMarkers
    val pbpProgressData = state.pbpProgressData
    val isVerticalVideo = state.isVerticalVideo
    val isPortraitFullscreen = state.isPortraitFullscreen
    val viewportWidthDpOverride = state.viewportWidthDpOverride
    val currentCodec = state.currentCodec
    val currentSecondCodec = state.currentSecondCodec
    val currentAudioQuality = state.currentAudioQuality
    val onlineCount = state.onlineCount
    val currentPlayMode = state.currentPlayMode
    val relatedVideos = state.relatedVideos
    val detailRelatedVisibility = com.android.purebilibili.feature.video.screen.rememberDetailRelatedVisibility()
    val fullscreenDrawerVideos = fullscreenDrawerRelatedVideos(
        showRelatedPreference = detailRelatedVisibility == com.android.purebilibili.feature.video.screen.DetailRelatedVisibility.VISIBLE,
        videos = relatedVideos,
    )
    val ugcSeason = state.ugcSeason
    val isFollowed = state.isFollowed
    val followStatusKnown = state.followStatusKnown
    val isFollowSubmitting = state.isFollowSubmitting
    val isLiked = state.isLiked
    val likeStatusKnown = state.likeStatusKnown
    val isCoined = state.isCoined
    val isFavorited = state.isFavorited
    val isTripleSubmitting = state.isTripleSubmitting
    val hasExternalPlaylist = state.hasExternalPlaylist
    val forceCoverOnly = state.forceCoverOnly
    val preserveCurrentFrameOnFullscreenChange = state.preserveCurrentFrameOnFullscreenChange
    val liveBackPreview = state.liveBackPreview
    val useTextureSurfaceForNavigation = state.useTextureSurfaceForNavigation
    val isPlayerSurfaceReady = state.isPlayerSurfaceReady
    val predictiveBackCancelRecoveryGeneration = state.predictiveBackCancelRecoveryGeneration
    val allowLivePlayerSharedElement = state.allowLivePlayerSharedElement
    val sourceRouteForSharedElement = state.sourceRouteForSharedElement
    val preserveSourceCardCornerDuringSharedReturn =
        state.preserveSourceCardCornerDuringSharedReturn
    val suppressSubtitleOverlay = state.suppressSubtitleOverlay
    val subtitleDisplayModePreferenceOverride = state.subtitleDisplayModePreferenceOverride
    val onToggleFullscreen = actions.onToggleFullscreen
    val onQualityChange = actions.onQualityChange
    val onBack = actions.onBack
    val onHomeClick = actions.onHomeClick
    val onLandscapeCommentClick = actions.onLandscapeCommentClick
    val onDanmakuInputClick = actions.onDanmakuInputClick
    val onDismissDanmakuComposer = actions.onDismissDanmakuComposer
    val onSendDanmakuComposer = actions.onSendDanmakuComposer
    val onDanmakuComposerDraftChange = actions.onDanmakuComposerDraftChange
    val onDanmakuComposerSelectionChange = actions.onDanmakuComposerSelectionChange
    val onDoubleTapLike = actions.onDoubleTapLike
    val onSponsorSkip = actions.onSponsorSkip
    val onSponsorDismiss = actions.onSponsorDismiss
    val onSponsorVote = actions.onSponsorVote
    val onOpenSponsorContributionEditor = actions.onOpenSponsorContributionEditor
    val onSponsorContributionMarkWholeVideo = actions.onSponsorContributionMarkWholeVideo
    val onSponsorContributionEdit = actions.onSponsorContributionEdit
    val onSponsorContributionSubmit = actions.onSponsorContributionSubmit
    val onSponsorContributionCancel = actions.onSponsorContributionCancel
    val onReloadVideo = actions.onReloadVideo
    val onSwitchCdn = actions.onSwitchCdn
    val onSwitchCdnTo = actions.onSwitchCdnTo
    val onProbeCdnCandidates = actions.onProbeCdnCandidates
    val onAudioOnlyToggle = actions.onAudioOnlyToggle
    val onSleepTimerChange = actions.onSleepTimerChange
    val onUserSeek = actions.onUserSeek
    val onPortraitFullscreen = actions.onPortraitFullscreen
    val onPipClick = actions.onPipClick
    val onCodecChange = actions.onCodecChange
    val onSecondCodecChange = actions.onSecondCodecChange
    val onAudioQualityChange = actions.onAudioQualityChange
    val onPlaybackSpeedChange = actions.onPlaybackSpeedChange
    val onAudioLangChange = actions.onAudioLangChange
    val onSaveCover = actions.onSaveCover
    val onDownloadAudio = actions.onDownloadAudio
    val onPlayModeClick = actions.onPlayModeClick
    val onRelatedVideoClick = actions.onRelatedVideoClick
    val onToggleFollow = actions.onToggleFollow
    val onFollow = actions.onFollow
    val onToggleLike = actions.onToggleLike
    val onDislike = actions.onDislike
    val onCoin = actions.onCoin
    val onToggleFavorite = actions.onToggleFavorite
    val onTriple = actions.onTriple
    val onPageSelect = actions.onPageSelect
    val onExternalPlaylistClick = actions.onExternalPlaylistClick
    val onSubtitleDisplayModePreferenceOverrideChange =
        actions.onSubtitleDisplayModePreferenceOverrideChange
    val onSubtitleTrackSelected = actions.onSubtitleTrackSelected
    val onRecallDanmaku = actions.onRecallDanmaku
    val context = LocalContext.current
    val miniPlayerManagerForOverlay = remember(context) { MiniPlayerManager.getInstance(context) }
    val sleepTimerFinishedEvent by miniPlayerManagerForOverlay.sleepTimerFinishedEvent.collectAsStateWithLifecycle()
    var pendingPostcardHintDraft by remember(bvid) {
        mutableStateOf<com.android.purebilibili.feature.video.postcard.VideoPostcardDraft?>(null)
    }
    val localDensity = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val hostLifecycleStarted = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
    val playbackMinimumLifecycle = rememberPlaybackWindowMinimumLifecycle()
    val playerPlaybackWorkAllowed = LocalVisualWorkAllowed.current && playerInViewport
    // 退场 entry 会提前降到 CREATED；输出保留必须单独受真实窗口生命周期约束。
    val windowLifecycle = (LocalActivity.current as? androidx.lifecycle.LifecycleOwner)?.lifecycle
        ?: lifecycleOwner.lifecycle
    val windowLifecycleState by windowLifecycle.currentStateAsState()
    val navigationTransitionScope = LocalVideoDetailNavigationTransitionScope.current
    val cardMorphEnabled = LocalMiuixVideoCardTransitionState.current.enabled
    val registeredPlugins by PluginManager.pluginsFlow.collectAsStateWithLifecycle()
    val anime4kPluginInfo = registeredPlugins.firstOrNull { it.plugin.id == BuiltinPluginIds.VIDEO_ENHANCEMENT }
    val anime4kPlugin = PluginManager.getPlugin(VideoEnhancementPluginApi::class)
    val anime4kConfig = if (anime4kPlugin == null) {
        Anime4KConfig()
    } else {
        anime4kPlugin.configState.collectAsStateWithLifecycle().value
    }
    val videoInputFormat by playerState.videoInputFormat.collectAsStateWithLifecycle()
    val anime4kGlesAvailable = remember(context) { isAnime4KGles3Available(context) }
    val anime4kPipelineFailedState = remember(playerState.player) { mutableStateOf(false) }
    var anime4kPipelineFailed by anime4kPipelineFailedState
    val anime4kInputSurfaceState = remember(playerState.player) { mutableStateOf<Surface?>(null) }
    var anime4kInputSurface by anime4kInputSurfaceState
    val anime4kDisplayedFirstFrameState = remember(bvid, playerState.player) { mutableStateOf(false) }
    var anime4kDisplayedFirstFrame by anime4kDisplayedFirstFrameState
    var anime4kSurfaceViewRef by remember(playerState.player) { mutableStateOf<Anime4KGLSurfaceView?>(null) }
    var videoEnhancementSessionOverride by remember(bvid, playerState.player) {
        mutableStateOf<Boolean?>(null)
    }
    val videoEnhancementSessionRequested = videoEnhancementSessionOverride
        ?: resolveInitialVideoEnhancementEnabled(
            pluginEnabled = anime4kPluginInfo?.enabled == true,
            config = anime4kConfig
        )
    val videoEnhancementEnabled = anime4kPluginInfo?.enabled == true &&
        videoEnhancementSessionRequested
    LaunchedEffect(anime4kConfig.algorithm) {
        anime4kPipelineFailed = false
    }
    val anime4kOutputDecision = remember(
        videoEnhancementEnabled,
        anime4kGlesAvailable,
        anime4kPipelineFailed,
        videoInputFormat,
        isInPipMode,
        isAudioOnly,
        lifecycleState
    ) {
        resolveAnime4KOutputDecision(
            pluginEnabled = videoEnhancementEnabled,
            glAvailable = anime4kGlesAvailable && !anime4kPipelineFailed,
            colorTransfer = videoInputFormat?.colorInfo?.colorTransfer ?: 0,
            sampleMimeType = videoInputFormat?.sampleMimeType,
            isInPipMode = isInPipMode,
            isAudioOnly = isAudioOnly,
            hostLifecycleStarted = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        )
    }
    val shouldUseAnime4kPipeline = anime4kOutputDecision.shouldUsePipeline
    val anime4kBypassReason = anime4kOutputDecision.bypassReason
    val latestAnime4kPipelineRequestedState = rememberUpdatedState(shouldUseAnime4kPipeline)
    val latestFullscreenForOrientationRestore by rememberUpdatedState(isFullscreen)
    val latestAnime4kDisplayedFirstFrameState = rememberUpdatedState(anime4kDisplayedFirstFrame)
    val videoOutputRouter = remember(playerState.player) { VideoOutputRouter(playerState.player) }
    DisposableEffect(videoOutputRouter) {
        onDispose { videoOutputRouter.release() }
    }
    LaunchedEffect(hostLifecycleStarted, shouldUseAnime4kPipeline, anime4kSurfaceViewRef) {
        val surfaceView = anime4kSurfaceViewRef ?: return@LaunchedEffect
        if (shouldUseAnime4kPipeline && hostLifecycleStarted) {
            surfaceView.onResume()
        } else {
            surfaceView.onPause()
        }
    }
    val configuration = LocalConfiguration.current
    val uiLayoutWidthDp = remember(configuration.screenWidthDp, viewportWidthDpOverride) {
        (viewportWidthDpOverride ?: configuration.screenWidthDp).coerceAtLeast(1)
    }
    val uiLayoutPolicy = remember(uiLayoutWidthDp, configuration.screenHeightDp) {
        resolveVideoPlayerUiLayoutPolicy(
            widthDp = uiLayoutWidthDp,
            windowHeightDp = configuration.screenHeightDp,
        )
    }
    val liquidGlassLayoutEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    // 两种材质共用控制栏几何，首帧与实际测量使用同一高度依据。
    val bottomGestureExclusionHeightDp =
        com.android.purebilibili.feature.video.ui.overlay.piliPlayerBottomControlsHeightDp(
            hasChapters = viewPoints.isNotEmpty(),
            compactInline = !isFullscreen && configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT,
        )
    val gestureSeekFallbackDurationMs = remember(uiState) {
        (uiState as? VideoPlaybackUiState.Success)?.videoDurationMs ?: 0L
    }
    val pbpRidgeSamples = remember(pbpProgressData, gestureSeekFallbackDurationMs) {
        pbpProgressData
            ?.let { data ->
                buildPbpRidgeSamples(
                    data = data,
                    durationMs = gestureSeekFallbackDurationMs
                )
            }
            .orEmpty()
    }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val settingsScope = rememberCoroutineScope()
    val playerSnackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val showPlayerFeedback: (String) -> Unit = { feedbackMessage ->
        if (feedbackMessage.isNotBlank()) {
            settingsScope.launch {
                playerSnackbarHostState.currentSnackbarData?.dismiss()
                playerSnackbarHostState.showSnackbar(
                    message = feedbackMessage,
                    duration = androidx.compose.material3.SnackbarDuration.Short,
                )
            }
        }
    }

    val playerInsightMode by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getPlayerInsightMode(context)
    }.collectAsStateWithLifecycle(
            initialValue = remember(context) { com.android.purebilibili.core.store.SettingsManager.getPlayerInsightModeSync(context) },
            lifecycle = lifecycleOwner.lifecycle
        )

    val playbackSpeedOptions by remember(context) {
        SettingsManager.getPlaybackSpeedOptions(context)
    }.collectAsStateWithLifecycle(
            initialValue = emptyList(),
            lifecycle = lifecycleOwner.lifecycle
        )
    val playerInteractionSettingsState = remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getPlayerInteractionSettings(context)
    }.collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.PlayerInteractionSettings(
                longPressSpeedLockEnabled = com.android.purebilibili.core.store.SettingsManager
                    .getLongPressSpeedLockEnabledSync(context),
                longPressSpeedLockFeedbackEnabled = com.android.purebilibili.core.store.SettingsManager
                    .getLongPressSpeedLockFeedbackEnabledSync(context),
                longPressSpeedLockHintShown = com.android.purebilibili.core.store.SettingsManager
                    .getLongPressSpeedLockHintShownSync(context),
                longPressSpeedHintCloseEnabled = com.android.purebilibili.core.store.SettingsManager
                    .getLongPressSpeedHintCloseEnabledSync(context),
                longPressSpeedHintHidden = com.android.purebilibili.core.store.SettingsManager
                    .getLongPressSpeedHintHiddenSync(context),
                longPressSpeedHintScale = com.android.purebilibili.core.store.SettingsManager
                    .getLongPressSpeedHintScaleSync(context),
                longPressSpeedHintAlpha = com.android.purebilibili.core.store.SettingsManager
                    .getLongPressSpeedHintAlphaSync(context),
                hiResLongPressCompatHintShown = com.android.purebilibili.core.store.SettingsManager
                    .getHiResLongPressCompatHintShownSync(context)
            ),
            lifecycle = lifecycleOwner.lifecycle
        )

    val playerInteractionSettings by playerInteractionSettingsState
    val longPressSpeedHintScale = playerInteractionSettings.longPressSpeedHintScale
    val longPressSpeedHintAlpha = playerInteractionSettings.longPressSpeedHintAlpha

    // 📱 [优化] realResolution 现在从 playerState.videoSize 计算（见下方）
    val doubleTapLikeEnabled = playerInteractionSettings.doubleTapLikeEnabled
    val doubleTapSeekEnabled = playerInteractionSettings.doubleTapSeekEnabled
    val pipNoDanmakuEnabled = playerInteractionSettings.pipNoDanmakuEnabled
    val seekForwardSeconds = playerInteractionSettings.seekForwardSeconds
    val seekBackwardSeconds = playerInteractionSettings.seekBackwardSeconds
    val autoEnterFullscreenEnabled = playerInteractionSettings.autoEnterFullscreenEnabled
    val autoExitFullscreenEnabled = playerInteractionSettings.autoExitFullscreenEnabled
    val autoExitFullscreenMode = playerInteractionSettings.autoExitFullscreenMode
    val longPressSpeedSlideMode = playerInteractionSettings.longPressSpeedSlideMode
    val doubleTapJumpAheadEnabled = playerInteractionSettings.doubleTapJumpAheadEnabled
    val fullscreenSwipeUpMoreEnabled = playerInteractionSettings.fullscreenSwipeUpMoreEnabled
    val endScreenNextCountdownEnabled = com.android.purebilibili.core.store.shouldShowBottomRightEndScreenCountdown(
        playerInteractionSettings.endScreenNextPromptMode
    )
    val pinchZoomSnapAndBadgeEnabled = playerInteractionSettings.pinchZoomSnapAndBadgeEnabled
    val twoFingerChapterSkipEnabled = playerInteractionSettings.twoFingerChapterSkipEnabled
    val portraitSwipeDownMinimizeEnabled = playerInteractionSettings.portraitSwipeDownMinimizeEnabled
    val currentPinchZoomSnapAndBadgeEnabled by rememberUpdatedState(pinchZoomSnapAndBadgeEnabled)
    val currentIsVerticalVideo by rememberUpdatedState(isVerticalVideo)
    val currentTwoFingerChapterSkipEnabled by rememberUpdatedState(twoFingerChapterSkipEnabled)
    val currentPortraitSwipeDownMinimizeEnabledState = rememberUpdatedState(portraitSwipeDownMinimizeEnabled)
    val latestOnBackState = rememberUpdatedState(onBack)
    val currentDoubleTapJumpAheadEnabledState = rememberUpdatedState(doubleTapJumpAheadEnabled)
    val currentViewPointsState = rememberUpdatedState(viewPoints)
    val currentPbpRidgeSamplesState = rememberUpdatedState(pbpRidgeSamples)
    val allowPlaybackStateAutoFullscreen = remember(configuration.screenWidthDp) {
        shouldAllowPlaybackStateAutoFullscreen(
            hasValidWindow = configuration.screenWidthDp > 0
        )
    }
    val playbackCompletionBehavior by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getPlaybackCompletionBehavior(context)
    }.collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC,
            lifecycle = lifecycleOwner.lifecycle
        )
    val fixedFullscreenAspectRatio = playerInteractionSettings.fixedFullscreenAspectRatio
    val subtitleAutoPreference = playerInteractionSettings.subtitleAutoPreference

    //  [新增] 双击跳转视觉反馈状态
    val seekFeedbackTextState = remember { mutableStateOf<String?>(null) }
    var seekFeedbackText by seekFeedbackTextState
    val seekFeedbackVisibleState = remember { mutableStateOf(false) }
    var seekFeedbackVisible by seekFeedbackVisibleState
    val seekFeedbackGenerationState = remember { mutableLongStateOf(0L) }
    var seekFeedbackGeneration by seekFeedbackGenerationState

    //  [新增] 长按倍速设置和状态
    val longPressSpeed = playerInteractionSettings.longPressSpeed
    val longPressSpeedLockEnabled = playerInteractionSettings.longPressSpeedLockEnabled
    val longPressSpeedLockFeedbackEnabled = playerInteractionSettings.longPressSpeedLockFeedbackEnabled
    val currentLongPressSpeedLockFeedbackEnabled by rememberUpdatedState(longPressSpeedLockFeedbackEnabled)
    val longPressSpeedHintCloseEnabled = playerInteractionSettings.longPressSpeedHintCloseEnabled
    val longPressSpeedHintHidden = playerInteractionSettings.longPressSpeedHintHidden
    val twoFingerVerticalSpeedEnabled = playerInteractionSettings.twoFingerVerticalSpeedEnabled
    val twoFingerHorizontalSpeedEnabled = playerInteractionSettings.twoFingerHorizontalSpeedEnabled
    val twoFingerSpeedMode = remember(
        twoFingerVerticalSpeedEnabled,
        twoFingerHorizontalSpeedEnabled
    ) {
        resolveTwoFingerSpeedGestureMode(
            verticalEnabled = twoFingerVerticalSpeedEnabled,
            horizontalEnabled = twoFingerHorizontalSpeedEnabled
        )
    }
    val hiResCompatHintShownPersisted = playerInteractionSettings.hiResLongPressCompatHintShown
    val longPressGestureState = remember { VideoPlayerLongPressGestureState(longPressSpeed) }
    var isLongPressing by longPressGestureState.isLongPressing
    var originalPlaybackParameters by remember(bvid) { mutableStateOf(PlaybackParameters.DEFAULT) }
    var effectiveLongPressSpeed by longPressGestureState.effectiveLongPressSpeed
    var longPressSpeedFeedbackVisible by remember { mutableStateOf(false) }
    var longPressSpeedHintDismissed by remember(bvid) { mutableStateOf(false) }
    // 锁定状态不随 bvid 重置：切换合集（bvid 变化 → 播放器重建 → 速度回到
    // 设置播放速度）后仍保持锁定，由下方 LaunchedEffect(observedPlaybackSpeed, …)
    // 在新播放器就绪后自动把锁定倍速写回。
    var longPressSpeedLocked by longPressGestureState.longPressSpeedLocked
    var lockedLongPressSpeed by longPressGestureState.lockedLongPressSpeed
    var longPressSpeedStartedAtMs by longPressGestureState.longPressSpeedStartedAtMs
    var longPressSpeedStartX by longPressGestureState.longPressSpeedStartX
    var longPressSpeedStartY by longPressGestureState.longPressSpeedStartY
    var longPressSlideBaseSpeed by longPressGestureState.longPressSlideBaseSpeed
    val longPressSlideSession = remember(bvid) {
        LongPressSlideSpeedSessionState(
            initialSpeed = longPressSpeed,
            initialObservedSpeed = playerState.player.playbackParameters.speed,
        )
    }
    val jumpAheadCandidateState = remember(bvid) {
        mutableStateOf<com.android.purebilibili.feature.video.ui.overlay.JumpAheadCandidate?>(null)
    }
    var jumpAheadCandidate by jumpAheadCandidateState
    val jumpAheadGenerationState = remember(bvid) { mutableLongStateOf(0L) }
    var jumpAheadGeneration by jumpAheadGenerationState
    val showFullscreenRelatedDrawerState = remember(bvid) { mutableStateOf(false) }
    var showFullscreenRelatedDrawer by showFullscreenRelatedDrawerState
    var endScreenCountdownDismissed by remember(bvid) { mutableStateOf(false) }
    var endScreenCountdownSeconds by remember(bvid) { mutableStateOf<Int?>(null) }
    var zoomSnapHintText by remember(bvid) { mutableStateOf<String?>(null) }
    var zoomSnapHintGeneration by remember(bvid) { mutableLongStateOf(0L) }
    LaunchedEffect(zoomSnapHintGeneration) {
        if (zoomSnapHintGeneration > 0L) {
            delay(1200L)
            zoomSnapHintText = null
        }
    }
    val queuedPlaylist by com.android.purebilibili.feature.video.player.PlaylistManager.playlist
        .collectAsStateWithLifecycle()
    val isExternalPlaylist by com.android.purebilibili.feature.video.player.PlaylistManager.isExternalPlaylist
        .collectAsStateWithLifecycle()
    val isUserEditedPlaylist by com.android.purebilibili.feature.video.player.PlaylistManager.isUserEdited
        .collectAsStateWithLifecycle()
    val fullscreenDrawerQueue = fullscreenDrawerQueuedPlaylist(
        showRelatedPreference = detailRelatedVisibility == com.android.purebilibili.feature.video.screen.DetailRelatedVisibility.VISIBLE,
        isExternalPlaylist = isExternalPlaylist,
        isUserEdited = isUserEditedPlaylist,
        queuedPlaylist = queuedPlaylist,
    )
    val queuedCurrentIndex by com.android.purebilibili.feature.video.player.PlaylistManager.currentIndex
        .collectAsStateWithLifecycle()
    val queuedNextItem = remember(bvid, queuedPlaylist, queuedCurrentIndex) {
        com.android.purebilibili.feature.video.player.PlaylistManager.peekUpcomingNext(bvid)
    }
    val endScreenNextVideo = remember(bvid, relatedVideos, queuedNextItem) {
        com.android.purebilibili.feature.video.ui.components.resolveEndScreenNextVideo(
            currentBvid = bvid,
            relatedVideos = relatedVideos,
            queuedNext = queuedNextItem,
        )
    }
    LaunchedEffect(
        playerState.player,
        bvid,
        endScreenNextCountdownEnabled,
        endScreenCountdownDismissed,
        endScreenNextVideo,
        isInPipMode,
        playerPlaybackWorkAllowed,
        lifecycleOwner,
        playbackMinimumLifecycle,
    ) {
        if (!endScreenNextCountdownEnabled ||
            endScreenCountdownDismissed ||
            endScreenNextVideo == null ||
            isInPipMode ||
            !playerPlaybackWorkAllowed
        ) {
            endScreenCountdownSeconds = null
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(playbackMinimumLifecycle) {
            val player = playerState.player
            val events = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
            val listener = object : Player.Listener {
                override fun onEvents(player: Player, playerEvents: Player.Events) {
                    events.trySend(Unit)
                }
            }
            player.addListener(listener)
            try {
                while (true) {
                    val duration = player.duration
                    val pos = player.currentPosition
                    val playing = player.isPlaying
                    val nextSeconds = if (playing) {
                        com.android.purebilibili.feature.video.ui.components.resolveEndScreenCountdownSeconds(
                            positionMs = pos,
                            durationMs = duration,
                        )
                    } else {
                        null
                    }
                    endScreenCountdownSeconds = nextSeconds
                    val sleepMs = when {
                        !playing || duration <= 0L -> null
                        nextSeconds != null -> 500L
                        else -> {
                            val remaining = (duration - pos.coerceAtLeast(0L)).coerceAtLeast(0L)
                            val speed = player.playbackParameters.speed
                                .takeIf { it.isFinite() && it > 0f }?.coerceIn(0.25f, 4f) ?: 1f
                            ((remaining - 10_000L) / speed).toLong().coerceIn(500L, 60_000L)
                        }
                    }
                    if (sleepMs == null) {
                        events.receive()
                    } else {
                        kotlinx.coroutines.withTimeoutOrNull(sleepMs) { events.receive() }
                    }
                }
            } finally {
                player.removeListener(listener)
                events.close()
                endScreenCountdownSeconds = null
            }
        }
    }
    val longPressSpeedLockSensitivity = remember(isFullscreen) {
        resolveLongPressSpeedLockSensitivityPolicy(isFullscreen = isFullscreen)
    }
    val isMultiTouchActiveState = remember { mutableStateOf(false) }
    var isMultiTouchActive by isMultiTouchActiveState
    var twoFingerSpeedFeedbackVisible by remember { mutableStateOf(false) }
    var twoFingerSpeedFeedbackRevision by remember { mutableIntStateOf(0) }
    var twoFingerFeedbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var hasShownHiResCompatHintLocally by remember {
        mutableStateOf(
            com.android.purebilibili.core.store.SettingsManager
                .getHiResLongPressCompatHintShownSync(context)
        )
    }
    val hasShownHiResCompatHint = hiResCompatHintShownPersisted || hasShownHiResCompatHintLocally
    var hasShownLongPressSpeedLockHintLocally by remember {
        mutableStateOf(
            com.android.purebilibili.core.store.SettingsManager
                .getLongPressSpeedLockHintShownSync(context)
        )
    }
    var showLongPressSpeedLockHint by remember { mutableStateOf(false) }
    var longPressSpeedLockHintGeneration by remember { mutableIntStateOf(0) }

    LaunchedEffect(hiResCompatHintShownPersisted) {
        if (hiResCompatHintShownPersisted) {
            hasShownHiResCompatHintLocally = true
        }
    }

    LaunchedEffect(twoFingerSpeedFeedbackRevision) {
        if (twoFingerSpeedFeedbackRevision > 0) {
            delay(900)
            twoFingerSpeedFeedbackVisible = false
        }
    }

    //  [新增] 缓冲状态监听
    var isBuffering by remember { mutableStateOf(false) }
    var bufferingStartedAtMs by remember { mutableLongStateOf(0L) }
    var foregroundRecoveryGeneration by remember { mutableIntStateOf(0) }
    val foregroundRecoveryStartedAtMsState = remember { mutableLongStateOf(0L) }
    var foregroundRecoveryStartedAtMs by foregroundRecoveryStartedAtMsState
    var foregroundRecoveryStartPositionMs by remember { mutableLongStateOf(0L) }
    var foregroundRecoveryNeedsSurface by remember { mutableStateOf(false) }
    val hasRenderedFirstFrameSinceForegroundRecoveryState = remember { mutableStateOf(true) }
    var hasRenderedFirstFrameSinceForegroundRecovery by hasRenderedFirstFrameSinceForegroundRecoveryState
    var observedPlaybackSpeed by remember(playerState.player) {
        mutableFloatStateOf(playerState.player.playbackParameters.speed)
    }
    // Player 的 playWhenReady/isPlaying 不是 Snapshot 状态：必须镜像进 Compose，
    // 否则合集 halt / 换片后封面与 surface 可见性不会跟着刷新。
    var observedPlayWhenReady by remember(playerState.player) {
        mutableStateOf(playerState.player.playWhenReady)
    }
    var observedIsPlaying by remember(playerState.player) {
        mutableStateOf(playerState.player.isPlaying)
    }
    val keepVideoPlaybackAwakeState = remember(playerState.player) {
        mutableStateOf(
            shouldKeepVideoPlaybackAwake(
                playWhenReady = playerState.player.playWhenReady,
                isPlaying = playerState.player.isPlaying,
                playbackState = playerState.player.playbackState
            )
        )
    }
    var keepVideoPlaybackAwake by keepVideoPlaybackAwakeState
    DisposableEffect(playerState.player) {
        fun syncPlayerObservation() {
            val player = playerState.player
            observedPlayWhenReady = player.playWhenReady
            observedIsPlaying = player.isPlaying
            keepVideoPlaybackAwake = shouldKeepVideoPlaybackAwake(
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying,
                playbackState = player.playbackState
            )
        }
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                syncPlayerObservation()
                val now = android.os.SystemClock.elapsedRealtime()
                if (playbackState == Player.STATE_BUFFERING) {
                    if (bufferingStartedAtMs == 0L) {
                        bufferingStartedAtMs = now
                        Logger.d("VideoPlayerSection") {
                            "🎬 Playback buffering started: pos=${playerState.player.currentPosition}, " +
                                "buffered=${playerState.player.bufferedPosition}, playWhenReady=${playerState.player.playWhenReady}"
                        }
                    }
                } else if (bufferingStartedAtMs != 0L) {
                    val bufferingDurationMs = (now - bufferingStartedAtMs).coerceAtLeast(0L)
                    if (shouldLogPlaybackStall(
                            bufferingDurationMs = bufferingDurationMs,
                            playWhenReady = playerState.player.playWhenReady,
                            currentPositionMs = playerState.player.currentPosition
                        )
                    ) {
                        Logger.w(
                            "VideoPlayerSection",
                            "⚠️ Playback stall recovered after ${bufferingDurationMs}ms: " +
                                "state=$playbackState, pos=${playerState.player.currentPosition}, " +
                                "buffered=${playerState.player.bufferedPosition}, speed=${playerState.player.playbackParameters.speed}"
                        )
                    }
                    bufferingStartedAtMs = 0L
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncPlayerObservation()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                syncPlayerObservation()
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                observedPlaybackSpeed = playbackParameters.speed
            }
        }
        playerState.player.addListener(listener)
        // 初始化状态
        isBuffering = playerState.player.playbackState == Player.STATE_BUFFERING
        observedPlaybackSpeed = playerState.player.playbackParameters.speed
        syncPlayerObservation()
        onDispose {
            playerState.player.removeListener(listener)
        }
    }

    LaunchedEffect(observedPlaybackSpeed, longPressSpeedLocked, lockedLongPressSpeed, isLongPressing) {
        if (shouldReapplyLockedLongPressSpeed(
                longPressSpeedLocked = longPressSpeedLocked,
                isLongPressing = isLongPressing,
                observedPlaybackSpeed = observedPlaybackSpeed,
                lockedLongPressSpeed = lockedLongPressSpeed
            )
        ) {
            if (!onPlaybackSpeedChange(lockedLongPressSpeed)) {
                playerState.player.playbackParameters = resolveSpeedSafePlaybackParameters(
                    requestedSpeed = lockedLongPressSpeed,
                    currentAudioQuality = currentAudioQuality
                )
            }
        }
    }

    LaunchedEffect(playerState.player, currentAudioQuality) {
        val currentParameters = playerState.player.playbackParameters
        val safeParameters = resolveSpeedSafePlaybackParameters(
            requestedSpeed = currentParameters.speed,
            currentAudioQuality = currentAudioQuality
        )
        if (
            abs(currentParameters.speed - safeParameters.speed) > 0.001f ||
            abs(currentParameters.pitch - safeParameters.pitch) > 0.001f
        ) {
            playerState.player.playbackParameters = safeParameters
        }
    }

    val latestOnToggleFullscreenState = rememberUpdatedState(onToggleFullscreen)
    VideoPlayerAutoFullscreenEffect(
        player = playerState.player,
        bvid = bvid,
        uiState = uiState,
        isFullscreen = isFullscreen,
        autoEnterFullscreenEnabled = autoEnterFullscreenEnabled,
        autoExitFullscreenEnabled = autoExitFullscreenEnabled,
        autoExitFullscreenMode = autoExitFullscreenMode,
        allowPlaybackStateAutoFullscreen = allowPlaybackStateAutoFullscreen,
        playbackCompletionBehavior = playbackCompletionBehavior,
        onToggleFullscreen = onToggleFullscreen,
    )

    // 📱 [优化] 复用 VideoPlayerState 中的视频尺寸状态，避免重复监听
    val videoSizeState by playerState.videoSize.collectAsStateWithLifecycle()
    // Keep real first-frame readiness across detail/mini-player handoffs, without telemetry.
    val persistedRenderedFirstFrame by playerState.hasRenderedFirstFrame.collectAsStateWithLifecycle()
    val hasPlayedCurrentMedia by playerState.hasPlayedCurrentMedia.collectAsStateWithLifecycle()
    val playbackIdentityBvid = (uiState as? VideoPlaybackUiState.Success)?.info?.bvid
    val playbackIdentityCid = (uiState as? VideoPlaybackUiState.Success)?.info?.cid
    val currentPlaybackIdentity = remember(bvid, playbackIdentityBvid, playbackIdentityCid) {
        resolvePlayerInteractionIdentity(
            routeBvid = bvid,
            playbackBvid = playbackIdentityBvid,
            playbackCid = playbackIdentityCid
        )
    }

    // 控制器显示状态
    val showControlsState = remember(currentPlaybackIdentity, playerState.player) {
        // 竖屏播放器退出后会重新挂载详情控件。暂停续接时首屏直接给出可拖动的真实进度。
        val reattachingPausedPlayback = uiState is VideoPlaybackUiState.Success &&
            !isFullscreen && !isPortraitFullscreen && hasPlayedCurrentMedia && !observedPlayWhenReady
        mutableStateOf(INITIAL_PLAYER_CONTROLS_VISIBLE || reattachingPausedPlayback)
    }
    var showControls by showControlsState
    val hasAutoHiddenControlsForCurrentVideo = remember(currentPlaybackIdentity) {
        mutableStateOf(INITIAL_PLAYER_CHROME_AUTO_HIDE_HANDLED)
    }
    val playerViewState = remember { mutableStateOf<PlayerView?>(null) }
    var playerViewRef by playerViewState
    val measuredPlayerViewportSize = remember(bvid) { mutableStateOf(IntSize.Zero) }
    var measuredBottomControlsHeightPx by remember(bvid) { mutableIntStateOf(0) }
    var persistentChapterBarHeightPx by remember(bvid) { mutableIntStateOf(0) }
    val ambientPresentation = LocalAmbientPresentation.current
    val statusBarBackdrop = state.statusBarBackdrop
    if (statusBarBackdrop != null) {
        val videoBounds = remember(ambientPresentation, measuredPlayerViewportSize) {
            {
                if (measuredPlayerViewportSize.value != IntSize.Zero) {
                    ambientPresentation?.videoBoundsInWindow?.invoke()
                } else null
            }
        }
        SideEffect { statusBarBackdrop.videoBoundsInWindow = videoBounds }
    }

    // 🔒 [新增] 屏幕锁定状态（全屏时防误触）
    val isScreenLockedState = remember { mutableStateOf(false) }
    var isScreenLocked by isScreenLockedState
    LaunchedEffect(isFullscreen, isInPipMode, isPortraitFullscreen, isScreenLocked) {
        if (shouldClearPlayerScreenLock(
                isFullscreen = isFullscreen,
                isInPipMode = isInPipMode,
                isPortraitFullscreen = isPortraitFullscreen,
            ) && isScreenLocked
        ) {
            isScreenLocked = false
        }
        if (!isFullscreen || isInPipMode || isScreenLocked) {
            showFullscreenRelatedDrawer = false
        }
    }
    LaunchedEffect(isScreenLocked, showControlsState) {
        if (!isScreenLocked) return@LaunchedEffect
        snapshotFlow { showControls }.collectLatest { visible ->
            if (visible) {
                delay(2_000L)
                showControls = false
            }
        }
    }
    DisposableEffect(isFullscreen, isScreenLocked) {
        val shouldBlockAppScreenshot = isFullscreen && isScreenLocked
        val lockedActivity = if (shouldBlockAppScreenshot) {
            generateSequence(context) { current ->
                (current as? ContextWrapper)?.baseContext
            }.filterIsInstance<Activity>().firstOrNull()
        } else {
            null
        }
        val previousRequestedOrientation = lockedActivity?.requestedOrientation

        if (shouldBlockAppScreenshot) {
            lockedActivity?.applyPlayerRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED)
        }
        AppScreenshotGestureBlockState.fullscreenPlayerLocked = shouldBlockAppScreenshot
        onDispose {
            // 因退出全屏而 dispose 时不得恢复快照的横屏方向：退出路径刚写入
            // PORTRAIT，恢复 SENSOR_LANDSCAPE 会让界面跳回横屏。只有仍在全屏内
            // （用户仅关闭锁定）才回滚到锁定前的方向。
            if (
                lockedActivity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LOCKED &&
                previousRequestedOrientation != null &&
                latestFullscreenForOrientationRestore
            ) {
                lockedActivity.applyPlayerRequestedOrientation(previousRequestedOrientation)
            }
            if (shouldBlockAppScreenshot) {
                AppScreenshotGestureBlockState.fullscreenPlayerLocked = false
            }
        }
    }

    val shouldCaptureStatusBarAmbientFrame = shouldCaptureInlineStatusBarAmbientFrame(
        contentTopInsetPx = (statusBarBackdrop?.height ?: 0.dp).value,
        isFullscreen = isFullscreen,
        isPortraitFullscreen = isPortraitFullscreen,
        isInPipMode = isInPipMode,
        hostLifecycleStarted = hostLifecycleStarted,
        statusBarHazeEnabled = statusBarBackdrop?.enabled == true,
    )

    val dragGestureState = remember { VideoPlayerDragGestureState() }
    var gestureMode by dragGestureState.gestureMode
    var gesturePercent by dragGestureState.gesturePercent
    val gestureMotionSpec = remember { resolveVideoGestureMotionSpec() }
    val manualStartPlayIcon = painterResource(R.drawable.ic_pili_tv_play)
    val forceCoverDuringReturnAnimation = shouldForceCoverDuringReturnAnimation(
        forceCoverOnly = forceCoverOnly
    )
    var hasUsedLiveBackPreviewTexture by remember(bvid) { mutableStateOf(false) }
    LaunchedEffect(bvid, liveBackPreview) {
        if (liveBackPreview) {
            // Keep the chosen TextureView for the rest of this detail entry. Switching back to a
            // SurfaceView immediately after landing recreates PlayerView and exposes its cover
            // underlay for one frame. HDR still overrides this choice in the policy below.
            hasUsedLiveBackPreviewTexture = true
        }
    }
    val retainBoundSurfaceForReturn = shouldRetainInlineSurfaceForCardReturn(
        cardMorphEnabled = cardMorphEnabled,
        entryRemoving = navigationTransitionScope?.isRemoving == true,
        windowStarted = windowLifecycleState.isAtLeast(Lifecycle.State.STARTED),
        hasBoundPlayer = playerViewRef?.player === playerState.player,
    )
    val shouldBindInlinePlayerView = remember(
        isPortraitFullscreen,
        hostLifecycleStarted,
        isInPipMode,
        liveBackPreview,
        retainBoundSurfaceForReturn,
    ) {
        shouldBindInlinePlayerViewToPlayer(
            isPortraitFullscreen = isPortraitFullscreen,
            hostLifecycleStarted = hostLifecycleStarted,
            isInPipMode = isInPipMode,
            liveBackPreview = liveBackPreview,
            retainBoundSurfaceForReturn = retainBoundSurfaceForReturn,
        )
    }
    val anime4kSurfaceReady = shouldUseAnime4kPipeline && anime4kInputSurface != null
    val anime4kFrameVisible = anime4kSurfaceReady && anime4kDisplayedFirstFrame
    val shouldBindDirectPlayerView = shouldBindInlinePlayerView && !anime4kSurfaceReady
    VideoPlayerOutputBindingEffects(
        player = playerState.player,
        bvid = bvid,
        videoOutputRouter = videoOutputRouter,
        playerViewRef = playerViewRef,
        anime4kSurfaceViewRef = anime4kSurfaceViewRef,
        anime4kInputSurfaceState = anime4kInputSurfaceState,
        anime4kDisplayedFirstFrameState = anime4kDisplayedFirstFrameState,
        anime4kPipelineFailedState = anime4kPipelineFailedState,
        anime4kSurfaceReady = anime4kSurfaceReady,
        shouldBindInlinePlayerView = shouldBindInlinePlayerView,
        shouldUseAnime4kPipeline = shouldUseAnime4kPipeline,
    )

    // 进度手势相关状态
    var seekTargetTime by dragGestureState.seekTargetTime
    // 拖动 seek 时手指进入顶部角落逃生口时置真，松手即取消本次 seek
    var seekCancelPending by dragGestureState.seekCancelPending
    var startPosition by dragGestureState.startPosition
    val currentSeekSessionCid = (uiState as? VideoPlaybackUiState.Success)?.info?.cid ?: 0L
    val sharedSeekSessionState = remember(bvid, currentSeekSessionCid) {
        mutableStateOf(
            syncPlaybackSeekSession(
                state = PlaybackSeekSessionState(),
                playbackPositionMs = playerState.player.currentPosition.coerceAtLeast(0L)
            )
        )
    }
    var sharedSeekSession by sharedSeekSessionState
    // Only interaction boundaries invalidate the player shell; positions stay in leaf readers.
    val seekSliderMoving by remember(bvid, currentSeekSessionCid) {
        derivedStateOf { sharedSeekSession.isSliderMoving }
    }
    val pendingSeekPosition by remember(bvid, currentSeekSessionCid) {
        derivedStateOf { sharedSeekSession.pendingSeekPositionMs }
    }
    var isGestureVisible by dragGestureState.isGestureVisible
    TrackJankStateFlag(
        stateName = "video_player:gesture_visible",
        isActive = isGestureVisible
    )
    TrackJankStateValue(
        stateName = "video_player:gesture_mode",
        stateValue = gestureMode.takeUnless { it == VideoGestureMode.None }?.name
    )

    val aspectRatioSession = com.android.purebilibili.feature.video.ui.components.rememberPlayerAspectRatioSession(playerState.player, bvid)
    val sessionAspectRatio by aspectRatioSession.selection.collectAsStateWithLifecycle()
    //  视频比例状态
    var currentAspectRatio by remember(aspectRatioSession) {
        mutableStateOf(
            resolveSafeVideoAspectRatio(
                preferred = sessionAspectRatio ?: fixedFullscreenAspectRatio.toVideoAspectRatio(),
                isVerticalVideo = isVerticalVideo
            )
        )
    }

    //  [新增] 视频翻转状态
    var isFlippedHorizontal by remember { mutableStateOf(false) }
    var isFlippedVertical by remember { mutableStateOf(false) }
    var ambientFlipSettling by remember { mutableStateOf(false) }
    LaunchedEffect(isFlippedHorizontal, isFlippedVertical) {
        ambientFlipSettling = true
        delay(180)
        ambientFlipSettling = false
    }


    // 记录手势开始时的初始值

    // 记录累计拖动距离
    var totalDragDistanceY by dragGestureState.totalDragDistanceY
    var totalDragDistanceX by dragGestureState.totalDragDistanceX
    // 上滑/下滑进入全屏的拖动跟随提示进度 0..1；手势结束后由 gestureMode 复位渲染。
    var swipeToFullscreenHintFraction by dragGestureState.swipeToFullscreenHintFraction
    // 记录手势起点 X（用于锁定分区，避免拖动过程横向漂移导致误判）
    var dragStartX by dragGestureState.dragStartX

    val latestSuppressTransientOverlays = rememberUpdatedState(suppressTransientOverlaysForTransition)
    val latestGestureVisible = rememberUpdatedState(isGestureVisible)
    LaunchedEffect(
        playerState.player, bvid, currentSeekSessionCid, lifecycleOwner,
        playerPlaybackWorkAllowed, playbackMinimumLifecycle, showControlsState,
    ) {
        if (!playerPlaybackWorkAllowed) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(playbackMinimumLifecycle) {
            snapshotFlow {
                val session = sharedSeekSession
                val pending = session.pendingSeekPositionMs != null
                val needed = !latestSuppressTransientOverlays.value && shouldPollVideoPlayerProgress(
                    controlsVisible = showControls,
                    gestureVisible = latestGestureVisible.value,
                    isSliderMoving = session.isSliderMoving,
                    hasPendingSeek = pending,
                )
                needed to pending
            }.collectLatest { (needed, pending) ->
                if (!needed) return@collectLatest
                // A pending seek needs temporary recovery ticks even while paused. Ordinary
                // paused controls wait for player events; hidden controls own no sampler.
                com.android.purebilibili.feature.video.ui.overlay.observeVideoPlayerProgress(
                    player = playerState.player,
                    videoDuration = 0L,
                    pollingIntervalMs = 200L,
                    pollWhilePaused = pending,
                ) { progress ->
                    sharedSeekSession = syncPlaybackSeekSession(
                        state = sharedSeekSession,
                        playbackPositionMs = progress.current,
                        hasPlaybackResumedAfterPendingSeek = playerState.player.isPlaying,
                        playbackEnded = playerState.player.playbackState == Player.STATE_ENDED,
                    )
                }
            }
        }
    }

    LaunchedEffect(
        pendingSeekPosition,
        playerState.player.playWhenReady,
        playerState.player.isPlaying,
        playerState.player.playbackState
    ) {
        if (!shouldAttemptPlaybackRecoveryAfterSeek(
                state = sharedSeekSession,
                playWhenReady = playerState.player.playWhenReady,
                isPlaying = playerState.player.isPlaying,
                playbackState = playerState.player.playbackState
            )
        ) {
            return@LaunchedEffect
        }

        val player = playerState.player
        repeat(3) { attempt ->
            delay(SEEK_PLAYBACK_RECOVERY_DELAY_MS)
            if (!shouldAttemptPlaybackRecoveryAfterSeek(
                    state = sharedSeekSession,
                    playWhenReady = player.playWhenReady,
                    isPlaying = player.isPlaying,
                    playbackState = player.playbackState
                )
            ) {
                return@LaunchedEffect
            }
            if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
                player.prepare()
            }
            player.playWhenReady = true
            player.play()
            Logger.d("VideoPlayerSection") {
                "▶️ Seek recovery attempt=${attempt + 1}: state=${player.playbackState}, " +
                    "playWhenReady=${player.playWhenReady}, playing=${player.isPlaying}, pos=${player.currentPosition}"
            }
        }
        if (sharedSeekSession.pendingSeekPositionMs != null && !player.isPlaying) {
            sharedSeekSession = expirePendingPlaybackSeek(
                state = sharedSeekSession,
                playbackPositionMs = player.currentPosition,
            )
        }
    }

    fun getActivity(): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> context.baseContext as? Activity
        else -> null
    }

    //  [新增] 缩放和平移状态
    var scale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    val zoomSettleScope = rememberCoroutineScope()
    var zoomSettleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val zoomReduceMotion by rememberUpdatedState(com.android.purebilibili.core.ui.LocalSystemReduceMotion.current)

    fun cancelZoomSettle() {
        zoomSettleJob?.cancel()
        zoomSettleJob = null
    }

    fun animateZoomTo(targetScale: Float, targetPanX: Float, targetPanY: Float) {
        cancelZoomSettle()
        if (zoomReduceMotion) {
            scale = targetScale
            panX = targetPanX
            panY = targetPanY
            return
        }
        val startScale = scale
        val startPanX = panX
        val startPanY = panY
        zoomSettleJob = zoomSettleScope.launch {
            androidx.compose.animation.core.Animatable(0f).animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.82f,
                    stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                ),
            ) {
                scale = startScale + (targetScale - startScale) * value
                panX = startPanX + (targetPanX - startPanX) * value
                panY = startPanY + (targetPanY - startPanY) * value
            }
        }
    }

    LaunchedEffect(fixedFullscreenAspectRatio, isVerticalVideo, sessionAspectRatio, aspectRatioSession) {
        currentAspectRatio = resolveSafeVideoAspectRatio(
            preferred = sessionAspectRatio ?: fixedFullscreenAspectRatio.toVideoAspectRatio(),
            isVerticalVideo = isVerticalVideo
        )
    }

    // Changing forced aspect ratio invalidates free pinch/pan offsets from the prior frame.
    LaunchedEffect(currentAspectRatio) {
        cancelZoomSettle()
        scale = 1f
        panX = 0f
        panY = 0f
    }
    // 上滑/按钮进全屏也必须清掉 free-form 缩放，否则残留 scale 会造成右/下黑边。
    LaunchedEffect(isFullscreen, isPortraitFullscreen) {
        cancelZoomSettle()
        scale = 1f
        panX = 0f
        panY = 0f
    }

    DisposableEffect(Unit) {
        onDispose { playerViewRef = null }
    }

    LaunchedEffect(showLongPressSpeedLockHint, isLongPressing, longPressSpeedLockHintGeneration) {
        if (showLongPressSpeedLockHint && !isLongPressing) {
            delay(5_000L)
            showLongPressSpeedLockHint = false
        }
    }

    // [新增] 共享元素过渡支持
    val sharedTransitionScope = com.android.purebilibili.core.ui.LocalSharedTransitionScope.current
    val animatedVisibilityScope = com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope.current
    val haptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)
    val seekSceneHaptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK)
    val playerRichHaptic = com.android.purebilibili.core.ui.rememberRichHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)
    val lockHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)
    //  共享弹幕管理器（用于所有 seek 路径的一致同步）
    val danmakuManager = rememberDanmakuManager(bvid)
    LaunchedEffect(currentAspectRatio, isFullscreen, isPortraitFullscreen, danmakuManager) {
        val effectiveAspectRatio = if (isFullscreen || isPortraitFullscreen) currentAspectRatio else VideoAspectRatio.FIT
        danmakuManager.updateMaskScaleMode(effectiveAspectRatio.toDanmakuMaskScaleMode())
    }
    val captureScreenshot = rememberVideoScreenshotAction(
        onScreenshotSaved = { savedUri ->
            val capturedPosMs = (playerState.player?.currentPosition ?: 0L).coerceAtLeast(0L)
            val subtitleSuccess = uiState as? VideoPlaybackUiState.Success
            val primarySub = subtitleSuccess?.let {
                resolveSubtitleDisplayTextAt(it.subtitlePrimaryCues, capturedPosMs)
            }
            val secondarySub = subtitleSuccess?.let {
                resolveSubtitleDisplayTextAt(it.subtitleSecondaryCues, capturedPosMs)
            }
            val nearbyDanmaku = com.android.purebilibili.feature.video.postcard.selectNearbyPostcardDanmaku(
                candidates = danmakuManager.getLoadedDanmakuList().mapNotNull { item ->
                    val raw = item.mergedOriginalText?.takeIf { it.isNotBlank() } ?: item.text
                    raw?.let { item.showAtTime to it }
                },
                positionMs = capturedPosMs,
            )
            val initialQuote = com.android.purebilibili.feature.video.postcard.resolvePostcardInitialQuote(
                primarySubtitle = primarySub,
                secondarySubtitle = secondarySub,
                nearbyDanmaku = nearbyDanmaku,
            )
            pendingPostcardHintDraft = com.android.purebilibili.feature.video.postcard.VideoPostcardDraft(
                imageUri = savedUri,
                videoTitle = subtitleSuccess?.info?.title.orEmpty(),
                upName = subtitleSuccess?.info?.owner?.name.orEmpty(),
                positionMs = capturedPosMs,
                initialQuote = initialQuote,
                danmakuCandidates = nearbyDanmaku,
            )
        }
    )
    val abLoopController = com.android.purebilibili.feature.video.playback.policy.rememberPlayerAbLoopController(
        player = playerState.player,
        identityKey = bvid to currentSeekSessionCid,
        isScrubbingProvider = { sharedSeekSession.isSliderMoving },
        onSeekedToA = { pointA -> danmakuManager.seekTo(pointA) },
    )
    val danmakuTapCoordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val danmakuTapEnabledState = rememberUpdatedState(
        danmakuHostActive && !isInPipMode && !suppressTransientOverlaysForTransition &&
            !forceCoverDuringReturnAnimation
    )
    val overlayDrawerHazeState = com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState()
    var showDanmakuPoolSheet by remember { mutableStateOf(false) }
    var showEndDrawer by remember { mutableStateOf(false) }
    val endDrawerCloseProgress = remember { mutableFloatStateOf(1f) }
    var endDrawerInitialTab by remember { mutableIntStateOf(0) }
    LaunchedEffect(endDrawerRequestKey) {
        if (endDrawerRequestKey > 0) {
            endDrawerInitialTab = 0
            showEndDrawer = true
        }
    }
    LaunchedEffect(isFullscreen, configuration.orientation) {
        val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        if (!isFullscreen || !isLandscape) {
            showEndDrawer = false
        }
    }
    // 两种材质共用：横屏侧栏打开时收起控件，保留之后手动唤出控件的能力。
    LaunchedEffect(isFullscreen, configuration.orientation, showEndDrawer, landscapeCommentPanelVisible) {
        if (isFullscreen &&
            configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE &&
            (showEndDrawer || landscapeCommentPanelVisible)
        ) {
            showControls = false
        }
    }
    val endDrawerReservedWidthDp = resolveLandscapeEndDrawerReservedWidthDp(
        drawerVisible = showEndDrawer,
        isFullscreen = isFullscreen,
        screenWidthDp = configuration.screenWidthDp
    )
    val panelViewport = remember(currentPlaybackIdentity, isFullscreen, liquidGlassLayoutEnabled) {
        PlayerPanelViewportState()
    }
    var playerRightInWindow by remember { mutableIntStateOf(0) }
    val panelAvoidanceEnabled = isFullscreen && !isPortraitFullscreen && !isInPipMode
    // Share the panel's exact drag/settle progress instead of animating visibility separately.
    val endDrawerReservedWidthProvider: () -> Dp = {
        val drawerInset = endDrawerReservedWidthDp.dp *
            (1f - endDrawerCloseProgress.floatValue.coerceIn(0f, 1f))
        // 独立面板按实际窗口边界避让，两种材质原有抽屉的宽度与动画保持独立。
        val panelInset = if (panelAvoidanceEnabled) {
            with(localDensity) { panelViewport.endInsetPx(playerRightInWindow).toDp() }
        } else {
            0.dp
        }
        maxOf(drawerInset, panelInset)
    }
    val landscapeCommentReservedWidthDp = remember(
        isFullscreen,
        landscapeCommentPanelVisible,
        configuration.screenWidthDp,
    ) {
        if (isFullscreen && landscapeCommentPanelVisible) {
            resolveLandscapeEndDrawerLayoutPolicy(configuration.screenWidthDp).drawerWidthDp
        } else {
            0
        }
    }

    fun commitExplicitSeek(positionMs: Long, seekExactly: Boolean = false) {
        val commitResult = commitPlaybackSeekInteraction(
            state = sharedSeekSession,
            player = playerState.player,
            positionMs = positionMs
        )
        sharedSeekSession = commitResult.state
        seekPlayerFromUserAction(
            player = playerState.player,
            positionMs = commitResult.committedPositionMs,
            shouldResumePlaybackOverride = commitResult.shouldResumePlayback,
            seekExactly = seekExactly,
        )
        danmakuManager.seekTo(commitResult.committedPositionMs)
        onUserSeek(commitResult.committedPositionMs)
    }

    fun applyLongPressPlaybackParameters(parameters: PlaybackParameters) {
        // 长按只临时更新播放参数；保留当前播放源，松手时还原原始参数。
        playerState.player.playbackParameters = parameters
    }

    fun startLongPressSpeedGesture(startOffset: Offset? = null) {
        if (
            !shouldEnableLongPressSpeedGesture(
                isScreenLocked = isScreenLocked,
                isMultiTouchActive = isMultiTouchActive
            )
        ) {
            return
        }
        val player = playerState.player
        val startDecision = resolveLongPressSpeedStartDecision(
            currentPlaybackParameters = player.playbackParameters,
            previousOriginalPlaybackParameters = originalPlaybackParameters,
            longPressSpeedLocked = longPressSpeedLocked,
            requestedSpeed = longPressSpeed,
            currentAudioQuality = currentAudioQuality
        )
        originalPlaybackParameters = startDecision.originalPlaybackParameters
        if (startDecision.clearExistingLock) {
            longPressSpeedLocked = false
        }
        effectiveLongPressSpeed = startDecision.targetPlaybackParameters.speed
        longPressSlideBaseSpeed = effectiveLongPressSpeed
        longPressSlideSession.onLongPressStart(
            appliedSpeed = effectiveLongPressSpeed,
            nowMs = android.os.SystemClock.elapsedRealtime(),
        )
        applyLongPressPlaybackParameters(startDecision.targetPlaybackParameters)
        // 手势监听会跨重组继续运行，开始长按时读取当前的提示状态。
        if (!longPressSpeedLockEnabled && !hasShownLongPressSpeedLockHintLocally &&
            !playerInteractionSettings.longPressSpeedLockHintShown
        ) {
            hasShownLongPressSpeedLockHintLocally = true
            showLongPressSpeedLockHint = true
            longPressSpeedLockHintGeneration += 1
            settingsScope.launch {
                com.android.purebilibili.core.store.SettingsManager
                    .setLongPressSpeedLockHintShown(context, true)
            }
        }
        if (
            shouldShowHiResLongPressCompatHint(
                requestedSpeed = longPressSpeed,
                effectiveSpeed = effectiveLongPressSpeed,
                hasShownHint = hasShownHiResCompatHint
            )
        ) {
            hasShownHiResCompatHintLocally = true
            showPlayerFeedback("当前音源已降低长按倍速，以降低失真")
            settingsScope.launch {
                com.android.purebilibili.core.store.SettingsManager
                    .setHiResLongPressCompatHintShown(context, true)
            }
        }
        isLongPressing = true
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        totalDragDistanceY = 0f
        totalDragDistanceX = 0f
        longPressSpeedStartedAtMs = android.os.SystemClock.elapsedRealtime()
        longPressSpeedStartX = startOffset?.x ?: -1f
        longPressSpeedStartY = startOffset?.y ?: -1f
        longPressSpeedHintDismissed = false
        longPressSpeedFeedbackVisible = true
        gestureMode = VideoGestureMode.None
        isGestureVisible = false
        dragStartX = -1f
        sharedSeekSession = resetPlaybackSeekSessionForActivePlayback(
            state = sharedSeekSession,
            playbackPositionMs = player.currentPosition
        )
        com.android.purebilibili.core.util.Logger.d("VideoPlayerSection") {
            "⏩ LongPress: speed ${effectiveLongPressSpeed}x (requested=${longPressSpeed}x, audio=$currentAudioQuality)"
        }
    }

    fun unlockLockedLongPressSpeedFromGesture() {
        if (!longPressSpeedLocked) return
        longPressSpeedLocked = false
        lockedLongPressSpeed = originalPlaybackParameters.speed
        applyLongPressPlaybackParameters(originalPlaybackParameters)
        isLongPressing = false
        longPressSlideSession.onLongPressEnd()
        longPressSpeedFeedbackVisible = false
        totalDragDistanceY = 0f
        totalDragDistanceX = 0f
        longPressSpeedStartedAtMs = 0L
        longPressSpeedStartX = -1f
        longPressSpeedStartY = -1f
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureEnd)
        if (currentLongPressSpeedLockFeedbackEnabled) {
            showPlayerFeedback("已解除倍速锁定")
        }
        com.android.purebilibili.core.util.Logger.d("VideoPlayerSection") {
            "🔓 LongPress unlocked: speed ${originalPlaybackParameters.speed}x"
        }
    }

    fun finishLongPressSpeedGesture(gestureEnded: Boolean) {
        if (!isLongPressing) return
        if (
            shouldRestorePlaybackParametersAfterLongPressRelease(
                wasLongPressing = isLongPressing,
                longPressSpeedLocked = longPressSpeedLocked,
                gestureEnded = gestureEnded
            )
        ) {
            applyLongPressPlaybackParameters(originalPlaybackParameters)
        }
        isLongPressing = false
        longPressSlideSession.onLongPressEnd()
        longPressSpeedFeedbackVisible = false
        totalDragDistanceY = 0f
        totalDragDistanceX = 0f
        longPressSpeedStartedAtMs = 0L
        longPressSpeedStartX = -1f
        longPressSpeedStartY = -1f
        if (gestureMode != VideoGestureMode.Seek) {
            gestureMode = VideoGestureMode.None
            isGestureVisible = false
            dragStartX = -1f
            sharedSeekSession = resetPlaybackSeekSessionForActivePlayback(
                state = sharedSeekSession,
                playbackPositionMs = playerState.player.currentPosition
            )
        }
        com.android.purebilibili.core.util.Logger.d("VideoPlayerSection") {
            if (longPressSpeedLocked) {
                "🔒 LongPress locked: speed ${lockedLongPressSpeed}x"
            } else {
                "⏹️ LongPress released: speed ${originalPlaybackParameters.speed}x"
            }
        }
    }

    BindLongPressSlideSpeedEffects(
        session = longPressSlideSession,
        isLongPressing = isLongPressing,
        longPressSpeedLocked = longPressSpeedLocked,
        slideMode = longPressSpeedSlideMode,
        effectiveLongPressSpeedProvider = { effectiveLongPressSpeed },
        observedPlaybackSpeed = observedPlaybackSpeed,
        onApplySpeed = { speed ->
            applyLongPressPlaybackParameters(originalPlaybackParameters.withSpeed(speed))
        },
    )

    // 换集/换片后收口侧栏与手势中间态，避免全屏遮罩或 multi-touch 标志卡住导致触摸无响应。
    LaunchedEffect(currentPlaybackIdentity) {
        showEndDrawer = false
        isScreenLocked = false
        isMultiTouchActive = false
        gestureMode = VideoGestureMode.None
        isGestureVisible = false
        cancelZoomSettle()
        scale = 1f
        panX = 0f
        panY = 0f
        zoomSnapHintText = null
        if (isLongPressing || longPressSpeedLocked) {
            finishLongPressSpeedGesture(gestureEnded = true)
        }
    }

    fun applyExplicitPlaybackSpeedChange(speed: Float) {
        if (
            shouldClearLockedLongPressSpeedForExplicitSpeedChange(
                longPressSpeedLocked = longPressSpeedLocked,
                isLongPressing = isLongPressing
            )
        ) {
            longPressSpeedLocked = false
            lockedLongPressSpeed = speed
        }
        if (!onPlaybackSpeedChange(speed)) {
            playerState.player.playbackParameters = resolveSpeedSafePlaybackParameters(
                requestedSpeed = speed,
                currentAudioQuality = currentAudioQuality
            )
        }
    }

    // 🎮 Xbox / 通用手柄场景注册与播放快捷动作订阅（即使焦点不在播放器或处于光标模式也能直通操控）
    VideoPlayerGamepadControllerEffect(
        context = context,
        playerState = playerState,
        danmakuManager = danmakuManager,
        audioManager = audioManager,
        settingsScope = settingsScope,
        uiState = uiState,
        isFullscreen = isFullscreen,
        isInPipMode = isInPipMode,
        isScreenLocked = isScreenLocked,
        likeStatusKnown = likeStatusKnown,
        currentAudioQuality = currentAudioQuality,
        getActivity = ::getActivity,
        onShowControls = { showControls = true },
        onToggleControls = { showControls = !showControls },
        onToggleScreenLock = {
            isScreenLocked = !isScreenLocked
            showControls = true
            showPlayerFeedback(if (isScreenLocked) "屏幕已锁定" else "屏幕已解锁")
        },
        onToggleFullscreen = onToggleFullscreen,
        onToggleLike = onToggleLike,
        onTriple = onTriple,
        onPageSelect = onPageSelect,
        showPlayerFeedback = showPlayerFeedback,
    )

    var rootModifier = Modifier
        .fillMaxSize()
        // Inline control docks may draw beyond the player viewport while being dragged.
        .then(if (isFullscreen) Modifier.clipToBounds() else Modifier)
        .background(Color.Black)
        .hazeSourceCompat(overlayDrawerHazeState)
    val inputDevicePolicy = com.android.purebilibili.core.ui.adaptive.resolveInputDevicePolicy(
        com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current,
    )
    val keyboardShortcutOverrides = com.android.purebilibili.core.ui.adaptive.LocalKeyboardShortcutOverrides.current
    val theaterModeController = com.android.purebilibili.feature.video.screen.LocalTabletTheaterModeController.current
    if (inputDevicePolicy.enableKeyboardNavigation) {
        val keyboardFocusRequester = rememberPlayerKeyboardFocusRequester(
            shouldRequestFocus = playerVisualWorkActive && !isInPipMode && !isPortraitFullscreen &&
                !suppressTransientOverlaysForTransition && !danmakuComposerVisible &&
                !landscapeCommentPanelVisible && !showEndDrawer && !showFullscreenRelatedDrawer,
        )
        rootModifier = rootModifier
            .focusGroup()
            .focusRequester(keyboardFocusRequester)
            .onKeyEvent { event ->
                handleVideoPlayerKeyEvent(
                    event = event,
                    context = context,
                    playerState = playerState,
                    danmakuManager = danmakuManager,
                    audioManager = audioManager,
                    settingsScope = settingsScope,
                    uiState = uiState,
                    isFullscreen = isFullscreen,
                    isScreenLocked = isScreenLocked,
                    isInPipMode = isInPipMode,
                    danmakuComposerVisible = danmakuComposerVisible,
                    keyboardShortcutOverrides = keyboardShortcutOverrides,
                    theaterModeController = theaterModeController,
                    likeStatusKnown = likeStatusKnown,
                    playerViewRef = playerViewRef,
                    videoSizeState = videoSizeState,
                    onShowControls = { showControls = true },
                    onToggleFullscreen = onToggleFullscreen,
                    onToggleLike = onToggleLike,
                    onCoin = onCoin,
                    onToggleFavorite = onToggleFavorite,
                    onTriple = onTriple,
                    onToggleScreenLock = {
                        isScreenLocked = !isScreenLocked
                        showControls = true
                        showPlayerFeedback(if (isScreenLocked) "屏幕已锁定" else "屏幕已解锁")
                    },
                    onPageSelect = onPageSelect,
                    onApplyPlaybackSpeed = ::applyExplicitPlaybackSpeedChange,
                    captureScreenshot = captureScreenshot,
                    showPlayerFeedback = showPlayerFeedback,
                )
            }
            .focusable()
    }
    val adaptiveInfo = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current
    var playerTopInWindowPx by remember { mutableIntStateOf(0) }
    // Tabletop 的媒体层共用上屏视口；控制栏仍在整窗底部，玻璃、MD3、Miuix 使用同一边界。
    // 位置只在测量阶段读取，铰链窗口坐标需扣除播放器实际起点。
    val tabletopPlayback = isFullscreen && !isInPipMode &&
        adaptiveInfo.posture == com.android.purebilibili.core.util.AppFoldPosture.Tabletop
    val tabletopMediaModifier = if (tabletopPlayback) Modifier.layout { measurable, constraints ->
        val policy = com.android.purebilibili.core.util.resolvePlayerTabletopLayoutPolicy(
            foldPosture = adaptiveInfo.posture,
            hingeOrientation = adaptiveInfo.foldingFeature.hingeOrientation,
            hingeTopPx = adaptiveInfo.foldingFeature.hingeBounds?.top?.minus(playerTopInWindowPx),
            windowWidthPx = constraints.maxWidth,
            windowHeightPx = constraints.maxHeight,
            density = density,
        )
        val mediaHeight = policy.videoHostHeightDp?.dp?.roundToPx()
        val placeable = measurable.measure(
            if (mediaHeight != null) constraints.copy(minHeight = mediaHeight, maxHeight = mediaHeight)
            else constraints,
        )
        // matchParentSize 的固定高度仍由外层占满，内部上屏视口从顶部摆放，避免被居中补偿。
        layout(placeable.width, constraints.maxHeight) { placeable.placeRelative(0, 0) }
    } else Modifier
    val playerContentModifier = tabletopMediaModifier
        .fillMaxSize()
        .padding(top = contentTopInset)
        .layout { measurable, constraints ->
            val commentInset = (landscapeCommentReservedWidthDp.dp.toPx() *
                (1f - state.landscapeCommentCloseProgressProvider().coerceIn(0f, 1f))).toInt()
            val endInset = endDrawerReservedWidthProvider().roundToPx()
            val totalInset = (commentInset + endInset).coerceAtMost(constraints.maxWidth)
            val placeable = measurable.measure(constraints.offset(horizontal = -totalInset))
            layout(placeable.width + totalInset, placeable.height) {
                placeable.placeRelative(if (landscapeCommentPanelOnLeft) commentInset else 0, 0)
            }
        }

    // HDR 下 SurfaceView 不能参与 Compose sharedElement；实时 morph 仅 SDR TextureView 路径。
    val navigationHdrSurfaceRequired = requiresHdrSurfaceOutput(
        currentQualityId = (uiState as? VideoPlaybackUiState.Success)?.currentQuality ?: 0,
        colorTransfer = videoInputFormat?.colorInfo?.colorTransfer ?: 0
    )
    val effectiveFlippedHorizontal = isFlippedHorizontal && !navigationHdrSurfaceRequired
    val effectiveFlippedVertical = isFlippedVertical && !navigationHdrSurfaceRequired
    val pageGlassSupported = supportsPlayerPageGlass(
        liquidGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
        fullscreen = isFullscreen,
        portraitFullscreen = isPortraitFullscreen,
        hdr = navigationHdrSurfaceRequired,
        anime4k = shouldUseAnime4kPipeline,
        audioOnly = isAudioOnly,
        pip = isInPipMode,
        detailInline = !isFullscreen && !isPortraitFullscreen,
    )
    // Keep TextureView after leaving fullscreen to avoid a second surface recreation.
    // HDR always overrides this retained SDR choice.
    var hasUsedPageGlassTexture by remember(bvid) { mutableStateOf(false) }
    LaunchedEffect(pageGlassSupported) {
        if (pageGlassSupported) hasUsedPageGlassTexture = true
    }
    val pageBackdropCapture = remember { PlayerPageBackdropCapture() }
    // 应用共享元素
    val livePlayerSharedElementEnabled = shouldEnableLivePlayerSharedElement(
            transitionEnabled = transitionEnabled,
            allowLivePlayerSharedElement = allowLivePlayerSharedElement,
            hasSharedTransitionScope = sharedTransitionScope != null,
            hasAnimatedVisibilityScope = animatedVisibilityScope != null,
            forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
            requiresHdrSurfaceOutput = navigationHdrSurfaceRequired
        )
    val sharedTransitionSpeedSettings = LocalVideoSharedTransitionSpeedSettings.current
    val transitionAdaptiveInfo = LocalVideoTransitionAdaptiveInfo.current
    val livePlayerSharedTransitionMotionSpec = remember(
        sourceRouteForSharedElement,
        transitionEnabled,
        sharedTransitionSpeedSettings,
        transitionAdaptiveInfo,
    ) {
        resolveVideoCardSharedTransitionMotionSpec(
            sourceRoute = sourceRouteForSharedElement,
            transitionEnabled = transitionEnabled,
            speedSettings = sharedTransitionSpeedSettings,
            adaptiveInfo = transitionAdaptiveInfo,
        )
    }
    val resolvedSharedElementBvid = sharedElementBvid.trim().ifBlank { bvid }
    if (resolvedSharedElementBvid.isNotEmpty() && livePlayerSharedElementEnabled) {
         with(requireNotNull(sharedTransitionScope)) {
             rootModifier = rootModifier.sharedElement(
                 sharedContentState = rememberSharedContentState(
                     key = com.android.purebilibili.core.ui.transition.videoPlayerSharedElementKey(
                         resolvedSharedElementBvid
                     )
                 ),
                 animatedVisibilityScope = requireNotNull(animatedVisibilityScope),
                 boundsTransform = { initialBounds, targetBounds ->
                     if (livePlayerSharedTransitionMotionSpec.enabled) {
                         videoSharedElementBoundsTransformSpec(
                             motion = livePlayerSharedTransitionMotionSpec,
                             initialBounds = initialBounds,
                             targetBounds = targetBounds,
                             durationMillis = livePlayerSharedTransitionMotionSpec.durationMillis,
                         )
                     } else {
                         com.android.purebilibili.core.ui.motion.AppMotionTokens.spatialSpec()
                     }
                 }
             )
         }
    }

    fun lockLongPressSpeed() {
        longPressSpeedLocked = true
        lockedLongPressSpeed = effectiveLongPressSpeed
        longPressSlideSession.flushPendingSpeedIfNeeded(effectiveLongPressSpeed) { speed ->
            applyLongPressPlaybackParameters(originalPlaybackParameters.withSpeed(speed))
        }
        playerRichHaptic(com.android.purebilibili.core.ui.AppRichHapticPattern.SPEED_LOCK)
        if (currentLongPressSpeedLockFeedbackEnabled) {
            showPlayerFeedback("已锁定 ${formatLongPressSpeedLabel(effectiveLongPressSpeed)}")
        }
    }

    Box(
        modifier = rootModifier
            .onGloballyPositioned {
                danmakuTapCoordinates.value = it
                val bounds = it.boundsInWindow()
                playerTopInWindowPx = bounds.top.roundToInt()
                val rootBounds = it.findRootCoordinates().boundsInWindow()
                playerInViewport = it.isAttached && bounds.width > 0f && bounds.height > 0f && bounds.overlaps(rootBounds)
                playerRightInWindow = it.boundsInWindow().right.roundToInt()
            }
            .videoInputDiagnostics("player") {
                "fullscreen=$isFullscreen portraitFs=$isPortraitFullscreen pip=$isInPipMode " +
                    "locked=$isScreenLocked controls=$showControls playing=${playerState.player.isPlaying} " +
                    "playWhenReady=${playerState.player.playWhenReady} playbackState=${playerState.player.playbackState}"
            }
            //  [新增] 处理双指缩放/平移，并在全屏时支持双指调倍速
            .videoPlayerMultiTouchGestures(
                currentPlaybackIdentity = currentPlaybackIdentity,
                player = playerState.player,
                isFullscreen = isFullscreen,
                isInPipMode = isInPipMode,
                isScreenLocked = isScreenLocked,
                twoFingerSpeedMode = twoFingerSpeedMode,
                playbackSpeedOptions = playbackSpeedOptions,
                isPortraitFullscreen = isPortraitFullscreen,
                callbacks = remember(playerState.player, currentPlaybackIdentity) {
                    VideoPlayerMultiTouchCallbacks(
                        getScale = { scale },
                        setScale = { scale = it },
                        getPanX = { panX },
                        setPanX = { panX = it },
                        getPanY = { panY },
                        setPanY = { panY = it },
                        setMultiTouchActive = { isMultiTouchActive = it },
                        isLongPressing = { isLongPressing },
                        onFinishLongPress = { finishLongPressSpeedGesture(gestureEnded = true) },
                        isVerticalVideo = { currentIsVerticalVideo },
                        getCurrentAudioQuality = { currentAudioQuality },
                        onHideControlsAndGesture = {
                            showControls = false
                            isGestureVisible = false
                        },
                        onApplyPlaybackSpeed = { applyExplicitPlaybackSpeedChange(it) },
                        onShowTwoFingerSpeedFeedback = { effectiveSpeed ->
                            twoFingerFeedbackSpeed = effectiveSpeed
                            twoFingerSpeedFeedbackVisible = true
                            twoFingerSpeedFeedbackRevision++
                        },
                        isTwoFingerChapterSkipEnabled = { currentTwoFingerChapterSkipEnabled },
                        getViewPoints = { currentViewPointsState.value },
                        onChapterSeek = { positionMs, feedbackText ->
                            seekSceneHaptic.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                            )
                            commitExplicitSeek(positionMs, seekExactly = true)
                            seekFeedbackGeneration += 1L
                            seekFeedbackText = feedbackText
                            seekFeedbackVisible = true
                        },
                        isPinchZoomSnapAndBadgeEnabled = { currentPinchZoomSnapAndBadgeEnabled },
                        onZoomSnappedToFill = {
                            haptic.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                            )
                            zoomSnapHintText = "已缩放至铺满画面"
                            zoomSnapHintGeneration += 1L
                        },
                        onCancelZoomSettle = { cancelZoomSettle() },
                        onAnimateZoomRelease = { targetScale, targetPanX, targetPanY ->
                            animateZoomTo(targetScale, targetPanX, targetPanY)
                        },
                    )
                },
            )
            .withPlayerDragGestures(
                currentPlaybackIdentity = currentPlaybackIdentity,
                player = playerState.player,
                context = context,
                audioManager = audioManager,
                localDensity = localDensity,
                isInPipMode = isInPipMode,
                isScreenLockedState = isScreenLockedState,
                isFullscreen = isFullscreen,
                isVerticalVideo = isVerticalVideo,
                isPortraitFullscreen = isPortraitFullscreen,
                playerInteractionSettingsState = playerInteractionSettingsState,
                uiLayoutPolicy = uiLayoutPolicy,
                bottomGestureExclusionHeightDp = bottomGestureExclusionHeightDp,
                gestureSeekFallbackDurationMs = gestureSeekFallbackDurationMs,
                showControlsState = showControlsState,
                dragGestureState = dragGestureState,
                longPressGestureState = longPressGestureState,
                longPressSpeedLockSensitivity = longPressSpeedLockSensitivity,
                isMultiTouchActiveState = isMultiTouchActiveState,
                sharedSeekSessionState = sharedSeekSessionState,
                currentPortraitSwipeDownMinimizeEnabledState = currentPortraitSwipeDownMinimizeEnabledState,
                haptic = haptic,
                seekSceneHaptic = seekSceneHaptic,
                danmakuManager = danmakuManager,
                getActivity = ::getActivity,
                finishLongPressSpeedGesture = { finishLongPressSpeedGesture(gestureEnded = true) },
                lockLongPressSpeed = ::lockLongPressSpeed,
                latestOnToggleFullscreenState = latestOnToggleFullscreenState,
                latestOnBackState = latestOnBackState,
            )
            .withPlayerLongPressSpeedGesture(
                currentPlaybackIdentity = currentPlaybackIdentity,
                player = playerState.player,
                isScreenLockedState = isScreenLockedState,
                isFullscreen = isFullscreen,
                isPortraitFullscreen = isPortraitFullscreen,
                currentAudioQuality = currentAudioQuality,
                longPressSpeed = longPressSpeed,
                longPressSpeedLockEnabled = longPressSpeedLockEnabled,
                longPressSpeedSlideMode = longPressSpeedSlideMode,
                longPressSpeedLockSensitivity = longPressSpeedLockSensitivity,
                longPressSlideSession = longPressSlideSession,
                dragGestureState = dragGestureState,
                longPressGestureState = longPressGestureState,
                isMultiTouchActiveState = isMultiTouchActiveState,
                haptic = haptic,
                startLongPressSpeedGesture = { startLongPressSpeedGesture(it) },
                finishLongPressSpeedGesture = { finishLongPressSpeedGesture(gestureEnded = true) },
                unlockLockedLongPressSpeedFromGesture = ::unlockLockedLongPressSpeedFromGesture,
                applyLongPressSpeed = { applyLongPressPlaybackParameters(originalPlaybackParameters.withSpeed(it)) },
                lockLongPressSpeed = ::lockLongPressSpeed,
            )
            .withPlayerTapGestures(
                currentPlaybackIdentity = currentPlaybackIdentity,
                player = playerState.player,
                context = context,
                isFullscreen = isFullscreen,
                isInPipMode = isInPipMode,
                isScreenLockedState = isScreenLockedState,
                isPortraitFullscreen = isPortraitFullscreen,
                seekForwardSeconds = seekForwardSeconds,
                seekBackwardSeconds = seekBackwardSeconds,
                doubleTapSeekEnabled = doubleTapSeekEnabled,
                showControlsState = showControlsState,
                danmakuTapEnabledState = danmakuTapEnabledState,
                danmakuTapCoordinates = danmakuTapCoordinates,
                danmakuManager = danmakuManager,
                seekFeedbackGenerationState = seekFeedbackGenerationState,
                seekFeedbackTextState = seekFeedbackTextState,
                seekFeedbackVisibleState = seekFeedbackVisibleState,
                currentDoubleTapJumpAheadEnabledState = currentDoubleTapJumpAheadEnabledState,
                currentViewPointsState = currentViewPointsState,
                currentPbpRidgeSamplesState = currentPbpRidgeSamplesState,
                jumpAheadCandidateState = jumpAheadCandidateState,
                jumpAheadGenerationState = jumpAheadGenerationState,
                haptic = haptic,
                seekSceneHaptic = seekSceneHaptic,
                commitExplicitSeek = { commitExplicitSeek(it) },
            )
            .withPlayerDrawerGesture(
                bvid = bvid,
                isFullscreen = isFullscreen,
                fullscreenSwipeUpMoreEnabled = fullscreenSwipeUpMoreEnabled,
                showControlsState = showControlsState,
                isScreenLockedState = isScreenLockedState,
                isInPipMode = isInPipMode,
                hasDrawerVideos = fullscreenDrawerVideos.isNotEmpty(),
                hasDrawerQueue = fullscreenDrawerQueue.isNotEmpty(),
                showFullscreenRelatedDrawerState = showFullscreenRelatedDrawerState,
                haptic = haptic,
            )
    ) {
        val scope = rememberCoroutineScope()  //  用于设置弹幕开关
        val useTabletDanmakuStyle = LocalUseTabletDanmakuStyle.current
        val activeDanmakuScope = remember(isFullscreen, isPortraitFullscreen, useTabletDanmakuStyle) {
            resolveVideoPlayerDanmakuSettingsScope(
                isFullscreen = isFullscreen,
                isPortraitFullscreen = isPortraitFullscreen,
                useTabletLayout = useTabletDanmakuStyle,
            )
        }
        val useFullscreenDanmakuBaseline = activeDanmakuScope == DanmakuSettingsScope.LANDSCAPE

        // 两份设置均提前读取，切换全屏时直接使用对应配置。
        val inlineDanmakuSettings by remember(context) {
            SettingsManager.getDanmakuSettings(context, DanmakuSettingsScope.PORTRAIT)
        }.collectAsStateWithLifecycle<DanmakuSettings?>(initialValue = null, lifecycle = lifecycleOwner.lifecycle)
        val fullscreenDanmakuSettings by remember(context) {
            SettingsManager.getDanmakuSettings(context, DanmakuSettingsScope.LANDSCAPE)
        }.collectAsStateWithLifecycle<DanmakuSettings?>(initialValue = null, lifecycle = lifecycleOwner.lifecycle)
        val loadedDanmakuSettings = if (useFullscreenDanmakuBaseline) {
            fullscreenDanmakuSettings
        } else {
            inlineDanmakuSettings
        }
        val danmakuSettings = loadedDanmakuSettings ?: DanmakuSettings()
        val danmakuEnabled = loadedDanmakuSettings?.enabled == true
        val danmakuHotBarEnabled by remember(context) {
            com.android.purebilibili.core.store.SettingsManager.getDanmakuHotBarEnabled(context)
        }.collectAsStateWithLifecycle(initialValue = true)
        val danmakuFullscreenPanelWidthMode by remember(context) {
            com.android.purebilibili.core.store.SettingsManager.getDanmakuFullscreenPanelWidthMode(context)
        }.collectAsStateWithLifecycle(
                initialValue = com.android.purebilibili.core.store.DanmakuPanelWidthMode.THIRD,
                lifecycle = lifecycleOwner.lifecycle
            )

        VideoPlayerDanmakuLoadingEffects(
            bvid = bvid,
            uiState = uiState,
            player = playerState.player,
            danmakuManager = danmakuManager,
            loadedDanmakuSettings = loadedDanmakuSettings,
            danmakuEnabled = danmakuEnabled,
            danmakuHostActive = danmakuHostActive,
            hostLifecycleStarted = hostLifecycleStarted,
            isPortraitFullscreen = isPortraitFullscreen,
        )

        val landscapeFullscreenViewport = rememberLandscapeFullscreenViewport(
            enabled = isFullscreen && !isPortraitFullscreen && !isInPipMode,
        )
        VideoPlayerOutputRebindEffects(
            bvid = bvid,
            uiState = uiState,
            playerState = playerState,
            playerViewState = playerViewState,
            videoOutputRouter = videoOutputRouter,
            anime4kInputSurfaceState = anime4kInputSurfaceState,
            shouldBindInlinePlayerView = shouldBindInlinePlayerView,
            shouldUseAnime4kPipeline = shouldUseAnime4kPipeline,
            isFullscreen = isFullscreen,
            isInPipMode = isInPipMode,
            isPortraitFullscreen = isPortraitFullscreen,
            landscapeFullscreenViewport = landscapeFullscreenViewport,
        )
        VideoPlayerForegroundRecoveryEffects(
            bvid = bvid,
            playerState = playerState,
            playerViewState = playerViewState,
            videoOutputRouter = videoOutputRouter,
            danmakuManager = danmakuManager,
            shouldBindInlinePlayerView = shouldBindInlinePlayerView,
            isInPipMode = isInPipMode,
            predictiveBackCancelRecoveryGeneration = predictiveBackCancelRecoveryGeneration,
            foregroundRecoveryGeneration = foregroundRecoveryGeneration,
            foregroundRecoveryNeedsSurface = { foregroundRecoveryNeedsSurface },
            hasRenderedFirstFrameSinceForegroundRecovery = { hasRenderedFirstFrameSinceForegroundRecovery },
            foregroundRecoveryStartedAtMs = { foregroundRecoveryStartedAtMs },
            foregroundRecoveryStartPositionMs = { foregroundRecoveryStartPositionMs },
        )

        // 每个 Compose owner 严格成对绑定/解绑；SessionFactory 负责跨渲染目标复用。
        val keepDanmakuHost = shouldKeepVideoPlayerDanmakuHost(
            danmakuHostActive = danmakuHostActive,
            isPortraitFullscreen = isPortraitFullscreen
        )
        DisposableEffect(danmakuManager, playerState.player, keepDanmakuHost) {
            val attachedPlayer = playerState.player.takeIf { keepDanmakuHost }
            if (attachedPlayer != null) {
                android.util.Log.d("VideoPlayerSection", " attachPlayer, isFullscreen=$isFullscreen")
                danmakuManager.attachPlayer(attachedPlayer)
            }
            onDispose {
                attachedPlayer?.let { danmakuManager.detachPlayer(it) }
            }
        }

        VideoPlayerForegroundLifecycleEffect(
            context = context,
            lifecycleOwner = lifecycleOwner,
            player = playerState.player,
            playerViewRef = playerViewRef,
            videoOutputRouter = videoOutputRouter,
            danmakuManager = danmakuManager,
            danmakuHostActive = danmakuHostActive,
            isPortraitFullscreen = isPortraitFullscreen,
            isInPipMode = isInPipMode,
            onRecoveryStarted = { player, needsSurfaceRecovery ->
                foregroundRecoveryNeedsSurface = needsSurfaceRecovery
                foregroundRecoveryGeneration += 1
                foregroundRecoveryStartedAtMs = android.os.SystemClock.elapsedRealtime()
                foregroundRecoveryStartPositionMs = player.currentPosition.coerceAtLeast(0L)
                hasRenderedFirstFrameSinceForegroundRecovery = false
            },
        )

        // --- [优化] 视频封面逻辑 ---
        // 使用 isFirstFrameRendered + smooth reveal 确保只有在首帧稳定后才揭开封面，避免黑屏和硬切。
        val autoPlayOnOpenEnabled by remember(context) {
            SettingsManager.getClickToPlay(context)
        }.collectAsStateWithLifecycle(
            initialValue = remember(context) { SettingsManager.getClickToPlaySync(context) }
        )
        val currentMediaPrepared = playbackIdentityBvid == bvid &&
            (state.requestCid <= 0L || playbackIdentityCid == state.requestCid)
        var hasManualStartPlaybackIntent by remember(currentPlaybackIdentity, playerState.player) {
            mutableStateOf(
                currentMediaPrepared && playerState.player.mediaItemCount > 0 &&
                    (observedPlayWhenReady || observedIsPlaying)
            )
        }
        LaunchedEffect(currentMediaPrepared, observedPlayWhenReady, observedIsPlaying) {
            if (currentMediaPrepared && (observedPlayWhenReady || observedIsPlaying)) {
                hasManualStartPlaybackIntent = true
            }
        }
        var manualStartPending by remember(bvid, state.requestCid, playerState.player) {
            mutableStateOf(false)
        }
        val sourceRefreshError = (uiState as? VideoPlaybackUiState.Error)
            ?.takeIf { it.mediaSourceRefreshFailed }
        val mediaSourceFailed = sourceRefreshError != null || (currentMediaPrepared &&
            (uiState as? VideoPlaybackUiState.Success)?.mediaSourceFailed == true)
        val loadFailed = uiState is VideoPlaybackUiState.Error || mediaSourceFailed
        val manualStartAvailable = !manualStartPending && !loadFailed
        val playFromManualStartCover: () -> Unit = {
            if (currentMediaPrepared) {
                hasManualStartPlaybackIntent = true
                playPlayerFromUserAction(playerState.player)
            } else if (!loadFailed) {
                // The final prepare applies the saved autoplay setting. Start after the
                // requested media is committed so prepare cannot overwrite the tap.
                manualStartPending = true
            }
        }
        LaunchedEffect(manualStartPending, currentMediaPrepared, loadFailed) {
            if (manualStartPending && currentMediaPrepared && !loadFailed) {
                playFromManualStartCover()
                manualStartPending = false
            } else if (loadFailed) {
                manualStartPending = false
            }
        }
        val keepCoverForManualStart = shouldKeepCoverForManualStart(
            playWhenReady = observedPlayWhenReady,
            currentPositionMs = playerState.player.currentPosition,
            autoPlayEnabled = autoPlayOnOpenEnabled,
            hasManualStartPlaybackIntent = hasManualStartPlaybackIntent,
            hasPlayedCurrentMedia = hasPlayedCurrentMedia,
        )
        // 只保留当前输出面的真实出画状态；历史播放记录不能证明新视图已经出画。
        val hasCurrentOutputFrameState = remember(currentPlaybackIdentity, playerState.player) {
            mutableStateOf(false)
        }
        var hasCurrentOutputFrame by hasCurrentOutputFrameState
        val outputHandoffFrameState = remember(currentPlaybackIdentity, playerState.player) {
            mutableStateOf<ImageBitmap?>(null)
        }
        val outputHandoffFrame by outputHandoffFrameState
        // 勿把 currentPosition 放进 remember key：进度推进会反复重建 bootstrap，打乱揭开状态机。
        val coverBootstrapState = remember(
            currentPlaybackIdentity,
            playerState.player,
            forceCoverDuringReturnAnimation,
            persistedRenderedFirstFrame,
            shouldUseAnime4kPipeline,
            anime4kFrameVisible,
            keepCoverForManualStart,
            preserveCurrentFrameOnFullscreenChange,
            hasCurrentOutputFrame,
        ) {
            resolveVideoPlayerCoverBootstrapState(
                forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
                shouldKeepCoverForManualStart = keepCoverForManualStart,
                // Decoder output alone does not prove that the Anime4K display surface
                // has presented a frame. Its own callback remains the reveal authority.
                hasPersistedRenderedFirstFrame = persistedRenderedFirstFrame &&
                    (!shouldUseAnime4kPipeline || anime4kFrameVisible),
                preserveCurrentFrameOnFullscreenChange = preserveCurrentFrameOnFullscreenChange,
                hasCurrentOutputFrame = hasCurrentOutputFrame,
            )
        }
        val isFirstFrameRenderedState = remember(currentPlaybackIdentity, playerState.player) {
            mutableStateOf(coverBootstrapState.isFirstFrameRendered)
        }
        var isFirstFrameRendered by isFirstFrameRenderedState
        PlayerPageBackdropCaptureEffect(
            capture = pageBackdropCapture,
            glassSupported = pageGlassSupported,
            visualWorkActive = playerVisualWorkActive,
            miniMode = MiniPlayerManager.getInstance(context).isMiniMode,
            overlaysSuppressed = suppressTransientOverlaysForTransition,
            firstFrameReady = hasCurrentOutputFrame && isFirstFrameRendered && persistedRenderedFirstFrame,
            requestCapture = {
                showControls || !observedIsPlaying ||
                    (isGestureVisible && (gestureMode == VideoGestureMode.Brightness || gestureMode == VideoGestureMode.Volume))
            },
            hasTextureView = { playerViewRef?.videoSurfaceView is TextureView },
        )
        val hasStartedSmoothRevealState = remember(currentPlaybackIdentity, playerState.player) {
            mutableStateOf(coverBootstrapState.hasStartedSmoothReveal)
        }
        var hasStartedSmoothReveal by hasStartedSmoothRevealState
        // 揭开动画是否已完全落定（视频 surface 不透明）。落定前封面保持不透明垫底，
        // 落定后移除封面是不可见操作；全屏切换 bootstrap 直接以揭开态进场，无需垫底窗口。
        var hasSurfaceRevealSettled by remember(currentPlaybackIdentity, playerState.player) {
            mutableStateOf(coverBootstrapState.hasStartedSmoothReveal)
        }
        val reduceRevealMotion = rememberSystemReduceMotion()
        val revealMotionSpec = remember(reduceRevealMotion) {
            resolveVideoPlayerRevealMotionSpec(reducedMotion = reduceRevealMotion)
        }
        val surfaceRevealSpec = remember(
            forceCoverDuringReturnAnimation,
            keepCoverForManualStart,
            hasStartedSmoothReveal,
        ) {
            resolveVideoPlayerSurfaceRevealSpec(
                forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
                shouldKeepCoverForManualStart = keepCoverForManualStart,
                hasStartedSmoothReveal = hasStartedSmoothReveal,
            )
        }
        // A new video/player must not inherit the previous video's opaque animation value.
        val playerSurfaceAlpha = key(currentPlaybackIdentity, playerState.player) {
            animateFloatAsState(
                targetValue = surfaceRevealSpec.alpha,
                animationSpec = tween(revealMotionSpec.surfaceRevealDurationMillis),
                label = "playerSurfaceAlpha",
            )
        }

        // 1. PlayerView (底层) - key 触发 graphicsLayer 强制更新
        //  [变更] isPortraitFullscreen 已从 key 移除：退出竖屏全屏保留 PlayerView 实例，
        //  由退出瞬间的 LaunchedEffect 直接重绑 surface 恢复画面（见下方重绑 effect）。
        // Anime4K 只切换输出 Surface，不能作为 key 重建 PlayerView，否则会触发播放器恢复路径并丢失进度。
        // HDR/Dolby 必须 SurfaceView：升级到 125/126 后重建 PlayerView 才能把色彩元数据送到屏幕。
        val currentQualityId =
            (uiState as? VideoPlaybackUiState.Success)?.currentQuality ?: 0
        val requiresHdrSurface = requiresHdrSurfaceOutput(
            currentQualityId = currentQualityId,
            colorTransfer = videoInputFormat?.colorInfo?.colorTransfer ?: 0
        )
        // 诊断日志开关变化频率极低；在此局部收集，只影响本区域的重组。
        val playerDiagnosticLoggingEnabled by remember(context) {
            SettingsManager.getPlayerDiagnosticLoggingEnabled(context)
        }.collectAsStateWithLifecycle(initialValue = true)
        val currentVideoInfo = (uiState as? VideoPlaybackUiState.Success)?.info
        val miniPlayerMotion = com.android.purebilibili.feature.video.ui.overlay.LocalVideoMiniPlayerMotion.current
        val returnFrameCapture = miniPlayerMotion
            ?: com.android.purebilibili.feature.video.ui.overlay.LocalVideoWindowReturnCapture.current
        val miniMotionCoordinates = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
        val miniMotionSource = playerViewRef?.takeIf {
            playerVisualWorkActive && hasCurrentOutputFrame && !requiresHdrSurface &&
                !shouldUseAnime4kPipeline && !isInPipMode && !isAudioOnly
        }
        val miniHandoff = miniPlayerMotion?.handoff?.takeIf { it.ownsSource(playerViewRef) }
        val handingOffToMiniPlayer = miniHandoff != null && miniHandoff.preview == null
        val miniPlayerPreviewCoversVideo = miniHandoff?.preview != null
        DisposableEffect(returnFrameCapture, miniMotionSource, effectiveFlippedHorizontal, effectiveFlippedVertical) {
            if (miniMotionSource != null) {
                returnFrameCapture?.addSource(miniMotionSource) {
                    if (scale == 1f && panX == 0f && panY == 0f &&
                        !effectiveFlippedHorizontal && !effectiveFlippedVertical
                    ) {
                        miniMotionCoordinates[0]
                    } else null
                }
            }
            onDispose {
                if (miniMotionSource != null) returnFrameCapture?.removeSource(miniMotionSource)
            }
        }
        BindPlayerAmbient(
            player = playerState.player,
            playerView = playerViewRef,
            identity = currentPlaybackIdentity,
            quality = currentQualityId,
            width = videoSizeState.first,
            height = videoSizeState.second,
            foreground = hostLifecycleStarted,
            excluded = isInPipMode || isPortraitFullscreen || isAudioOnly ||
                MiniPlayerManager.getInstance(context).isMiniMode,
            hdr = requiresHdrSurface,
            anime4k = shouldUseAnime4kPipeline,
            transitioning = forceCoverDuringReturnAnimation || liveBackPreview ||
                ambientFlipSettling,
            firstFrameReady = isFirstFrameRendered && hasStartedSmoothReveal,
            statusBar = statusBarBackdrop != null && shouldCaptureStatusBarAmbientFrame &&
                playerVisualWorkActive && hasCurrentOutputFrame &&
                currentVideoInfo != null && currentVideoInfo.bvid == bvid &&
                currentVideoInfo.cid == statusBarBackdrop.targetCid,
            diagnosticLogging = playerDiagnosticLoggingEnabled,
            statusBarCollapseProgress = statusBarBackdrop?.collapseProgress,
            statusBarFrame = statusBarBackdrop?.ambientFrame,
        )
        val useTextureSurface = shouldUsePlayerPageTexture(
            glassSupported = pageGlassSupported,
            retainedGlassTexture = hasUsedPageGlassTexture,
            hdr = requiresHdrSurface,
            existingTextureRequest = shouldUseTextureSurfaceForFlip(
                isFlippedHorizontal = effectiveFlippedHorizontal,
                isFlippedVertical = effectiveFlippedVertical,
                // 横屏全屏不参与详情卡片共享转场或返回预览，允许回落到 SurfaceView + 独立弹幕面。
                liveBackPreview = liveBackPreview || (!isFullscreen && hasUsedLiveBackPreviewTexture),
                navigationTransformEnabled = useTextureSurfaceForNavigation && !isFullscreen,
                requiresHdrSurfaceOutput = requiresHdrSurface,
            ),
        )
        // 输出面能力仅控制封面退场方式：SurfaceView/HDR 硬切，TextureView 保留淡出。
        // 玻璃与原生路径都在揭开落定后移除封面，不改变各自的布局和尺寸。
        val surfaceCanCrossfade = canSurfaceParticipateInAlphaCrossfade(
            usesTextureSurface = useTextureSurface,
        )
        // TextureView 位于主窗口渲染树内，可随确定性共享容器同步缩放、圆角裁切与叠化；
        // 首帧已出画且无 Anime4K 独立 SurfaceView 时在自身形变期间保留实时画面，消除侧滑硬切封面与取消回弹闪烁。
        val effectiveSharedSurfaceVisible = sharedSurfaceVisible || (
            sharedTextureSurfaceVisible &&
                useTextureSurface &&
                !shouldUseAnime4kPipeline &&
                isFirstFrameRendered
            )
        // isPortraitFullscreen 不作为 key：退出竖屏全屏保留 PlayerView 实例，由上方
        // LaunchedEffect 在退出瞬间直接重绑 surface（rebindPlayerSurfaceIfNeeded）恢复画面。
        // HDR/色彩元数据与纹理翻转维度仍触发重建。
        key(effectiveFlippedHorizontal, effectiveFlippedVertical, useTextureSurface) {
            val viewportAspectRatio = resolvePlayerViewportAspectRatio(
                isFullscreen = isFullscreen,
                selectedAspectRatio = currentAspectRatio,
            )
            val playerVideoSize = playerState.player.videoSize
            var containerViewportSize by remember { mutableStateOf(IntSize.Zero) }
            // Avoid BoxWithConstraints (SubcomposeLayout) around AndroidView: moving VideoPlayerSection
            // via movableContentOf deactivates SubcomposeLayout with NoOpSlotReusePolicy, which triggers
            // AndroidView.onRelease (detaching player) + factory rebuild instead of onReset reuse.
            Box(
                modifier = playerContentModifier
                    .clipToBounds()
                    .onSizeChanged { containerViewportSize = it }
                    .then(if (pageGlassSupported) pageBackdropCapture.videoModifier else Modifier)
                    // Fade the entire video plane, including its black backing. Fading only
                    // PlayerView leaves this backing opaque over the source-cover underlay.
                    // Shared by glass, MD3 and Miuix; their viewport geometry stays unchanged.
                    .graphicsLayer {
                        alpha = if (isPlayerSurfaceReady && effectiveSharedSurfaceVisible) playerSurfaceAlpha.value else 0f
                    }
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                val viewportLayout = remember(
                    containerViewportSize,
                    viewportAspectRatio,
                    playerVideoSize.width,
                    playerVideoSize.height,
                ) {
                    resolveVideoViewportLayout(
                        containerWidth = containerViewportSize.width,
                        containerHeight = containerViewportSize.height,
                        aspectRatio = viewportAspectRatio,
                        videoWidth = playerVideoSize.width,
                        videoHeight = playerVideoSize.height,
                    )
                }
                if (isFullscreen && ambientPresentation != null) {
                    PlayerAmbientGlow(ambientPresentation, fullscreen = true, modifier = Modifier.matchParentSize())
                }
                val fillMaxViewport = shouldUseFillMaxPlayerViewport(viewportAspectRatio)
                val targetResizeMode = viewportAspectRatio.playerResizeMode
                val transitionBackgroundState = LocalVideoCardTransitionBackgroundState.current
                val isTransitionActiveState = remember(transitionBackgroundState) {
                    derivedStateOf {
                        val phase = transitionBackgroundState.phaseProvider()
                        phase == VideoCardTransitionBackgroundPhase.OPENING ||
                            phase == VideoCardTransitionBackgroundPhase.RETURNING ||
                            transitionBackgroundState.isReturnGestureInProgressProvider() ||
                            transitionBackgroundState.isGestureRestoreInProgressProvider()
                    }
                }

                VideoPlayerViewportSyncEffect(
                    playerViewRef = playerViewRef,
                    player = playerState.player,
                    viewportWidth = if (containerViewportSize != IntSize.Zero) viewportLayout.width else 0,
                    viewportHeight = if (containerViewportSize != IntSize.Zero) viewportLayout.height else 0,
                    targetResizeMode = targetResizeMode,
                    isFullscreen = isFullscreen,
                    isPortraitFullscreen = isPortraitFullscreen,
                    videoWidth = playerVideoSize.width,
                    videoHeight = playerVideoSize.height,
                    measuredPlayerViewportSize = measuredPlayerViewportSize,
                    landscapeFullscreenViewport = landscapeFullscreenViewport,
                    isTransitionActive = isTransitionActiveState.value,
                )

                com.android.purebilibili.core.ui.foldable.ReportActiveFoldableSurfaceView(
                    active = isPlayerSurfaceReady && (!useTextureSurface || shouldUseAnime4kPipeline),
                )

                // Keep the viewport and cover mounted while the persisted surface choice loads.
                if (isPlayerSurfaceReady) VideoPlayerNativeOutput(
                    playerState = playerState,
                    playerViewState = playerViewState,
                    hasCurrentOutputFrameState = hasCurrentOutputFrameState,
                    outputHandoffFrameState = outputHandoffFrameState,
                    measuredPlayerViewportSize = measuredPlayerViewportSize,
                    useTextureSurface = useTextureSurface,
                    isFullscreen = isFullscreen,
                    isPortraitFullscreen = isPortraitFullscreen,
                    shouldBindDirectPlayerView = shouldBindDirectPlayerView,
                    forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
                    isTransitionActive = isTransitionActiveState,
                    sharedSurfaceVisible = sharedSurfaceVisible,
                    targetResizeMode = targetResizeMode,
                    keepVideoPlaybackAwakeState = keepVideoPlaybackAwakeState,
                    effectiveSharedSurfaceVisible = effectiveSharedSurfaceVisible,
                    miniPlayerPreviewCoversVideo = miniPlayerPreviewCoversVideo,
                    handingOffToMiniPlayer = handingOffToMiniPlayer,
                    anime4kFrameVisible = anime4kFrameVisible,
                    keepCoverForManualStart = keepCoverForManualStart,
                    modifier = run {
                        val sizeModifier = if (fillMaxViewport) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier.playerOutputViewport(viewportAspectRatio, playerVideoSize)
                        }
                        sizeModifier
                            .onSizeChanged { measuredPlayerViewportSize.value = it }
                            .then(
                                if (returnFrameCapture != null || landscapeFullscreenViewport != null) {
                                    Modifier.onGloballyPositioned { coordinates ->
                                        if (returnFrameCapture != null) miniMotionCoordinates[0] = coordinates
                                        val size = coordinates.size
                                        if (size.width > 0 && size.height > 0) {
                                            landscapeFullscreenViewport?.value = size
                                        }
                                    }
                                } else Modifier,
                            )
                            .graphicsLayer {
                                scaleX = if (effectiveFlippedHorizontal) -scale else scale
                                scaleY = if (effectiveFlippedVertical) -scale else scale
                                translationX = panX
                                translationY = panY
                            }
                    }
                )

                outputHandoffFrame?.let { frame ->
                    androidx.compose.foundation.Image(
                        bitmap = frame,
                        contentDescription = null,
                        contentScale = resolvePlayerHandoffContentScale(viewportAspectRatio),
                        modifier = Modifier
                            .playerOutputViewport(viewportAspectRatio, playerVideoSize)
                            .graphicsLayer {
                                scaleX = if (effectiveFlippedHorizontal) -scale else scale
                                scaleY = if (effectiveFlippedVertical) -scale else scale
                                translationX = panX
                                translationY = panY
                            },
                    )
                }

                if (isPlayerSurfaceReady && shouldUseAnime4kPipeline) {
                    VideoPlayerAnime4kSurfaceHost(
                        playerState = playerState,
                        anime4kConfig = anime4kConfig,
                        videoSizeState = videoSizeState,
                        effectiveFlippedHorizontal = effectiveFlippedHorizontal,
                        effectiveFlippedVertical = effectiveFlippedVertical,
                        displayScaleMode = viewportAspectRatio.toAnime4KDisplayScaleMode(),
                        sharedSurfaceVisible = sharedSurfaceVisible,
                        viewportWidthPx = viewportLayout.width,
                        viewportHeightPx = viewportLayout.height,
                        scaleProvider = { scale },
                        panXProvider = { panX },
                        panYProvider = { panY },
                        currentSurfaceViewRef = { anime4kSurfaceViewRef },
                        onSurfaceViewRefChange = { anime4kSurfaceViewRef = it },
                        onInputSurfaceChanged = { surface ->
                            anime4kInputSurface = surface
                            if (surface == null) anime4kDisplayedFirstFrame = false
                        },
                        onFirstFrameRendered = { anime4kDisplayedFirstFrame = true },
                        onPipelineFailed = {
                            anime4kPipelineFailed = true
                            anime4kInputSurface = null
                        },
                        onReleaseSurfaceView = { surfaceView ->
                            if (anime4kSurfaceViewRef === surfaceView) {
                                videoOutputRouter.update(playerViewRef, null, shouldBindInlinePlayerView, false)
                                anime4kSurfaceViewRef = null
                                anime4kInputSurface = null
                                anime4kDisplayedFirstFrame = false
                            }
                        },
                    )
                }
            }
        }

        // Keep the parent gesture stream reachable with hidden controls and native video output.
        PlayerGestureInputSurface(modifier = tabletopMediaModifier.matchParentSize())

        VideoPlayerOutputFrameEffects(
            player = playerState.player,
            currentPlaybackIdentity = currentPlaybackIdentity,
            playerViewState = playerViewState,
            anime4kSurfaceReady = anime4kSurfaceReady,
            anime4kDisplayedFirstFrameState = anime4kDisplayedFirstFrameState,
            latestAnime4kPipelineRequestedState = latestAnime4kPipelineRequestedState,
            latestAnime4kDisplayedFirstFrameState = latestAnime4kDisplayedFirstFrameState,
            hasCurrentOutputFrameState = hasCurrentOutputFrameState,
            outputHandoffFrameState = outputHandoffFrameState,
            isFirstFrameRenderedState = isFirstFrameRenderedState,
            hasStartedSmoothRevealState = hasStartedSmoothRevealState,
            hasRenderedFirstFrameSinceForegroundRecoveryState =
                hasRenderedFirstFrameSinceForegroundRecoveryState,
            foregroundRecoveryStartedAtMsState = foregroundRecoveryStartedAtMsState,
            coverBootstrapState = coverBootstrapState,
            persistedRenderedFirstFrame = persistedRenderedFirstFrame,
        )

    // 4. 封面图 — prefer stationary list Coil request (same pixels as home card at rest).
    val detailCoverUrl = (uiState as? VideoPlaybackUiState.Success)
        ?.info?.takeIf { it.bvid == bvid }?.pic.orEmpty()
    val stationaryListCover = stationaryListCoverUrl.trim()
    val stationaryListKey = stationaryListCoverCacheKey.trim()
    val useStationaryListCover = bvid == resolvedSharedElementBvid &&
        stationaryListCover.isNotEmpty() && stationaryListKey.isNotEmpty()
    val rawCoverUrl = if (useStationaryListCover) {
        stationaryListCover
    } else {
        resolvePreferredVideoCoverUrl(
            entryCoverUrl = coverUrl,
            detailCoverUrl = detailCoverUrl,
        )
    }
    // Never re-size via fixImageUrl when we already have the list card URL.
    val currentCoverUrl = if (useStationaryListCover) {
        stationaryListCover
    } else {
        FormatUtils.fixImageUrl(rawCoverUrl)
    }
    val openingCoverPainter = rememberVideoDetailOpeningCoverImage(bvid)?.painter
    val entryCover = com.android.purebilibili.feature.video.LocalVideoDetailEntryCover.current
        ?.takeIf { it.bvid == bvid }
    ReportVideoDetailEntryFrame(entryCover, hasCurrentOutputFrame && hasSurfaceRevealSettled)

    // 预缓冲可能先渲染片头，等播放结果确认起播位置后再提交封面揭开。
    val canRevealFirstFrame = isPlayerSurfaceReady && shouldCommitSmoothCoverReveal(
        isPlaybackConfirmed = uiState is VideoPlaybackUiState.Success,
        isFirstFrameRendered = isFirstFrameRendered,
        forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
        shouldKeepCoverForManualStart = keepCoverForManualStart,
    )
    val latestCanRevealFirstFrame by rememberUpdatedState(canRevealFirstFrame)
    LaunchedEffect(
        currentPlaybackIdentity,
        playerState.player,
        canRevealFirstFrame,
        forceCoverDuringReturnAnimation,
        keepCoverForManualStart,
    ) {
        if (
            shouldResetSmoothCoverReveal(
                forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
                shouldKeepCoverForManualStart = keepCoverForManualStart,
            )
        ) {
            hasStartedSmoothReveal = false
            return@LaunchedEffect
        }
        if (!canRevealFirstFrame || hasStartedSmoothReveal) return@LaunchedEffect
        // Let the rendered first frame reach a draw boundary instead of adding an
        // arbitrary 96ms hold on top of the card's spatial motion.
        withFrameNanos { }
        if (latestCanRevealFirstFrame && isFirstFrameRendered) {
            hasStartedSmoothReveal = true
            android.util.Log.d("VideoPlayerCover", "✨ Smooth cover reveal committed for bvid=$bvid")
        }
    }
    // Observe the animated alpha rather than a parallel timer. Cancellation, duration-scale
    // changes and a late animation start must never uncover a partially transparent plane.
    LaunchedEffect(
        currentPlaybackIdentity,
        playerState.player,
        hasStartedSmoothReveal,
        isPlayerSurfaceReady,
        forceCoverDuringReturnAnimation,
        keepCoverForManualStart,
    ) {
        if (!hasStartedSmoothReveal || !isPlayerSurfaceReady ||
            forceCoverDuringReturnAnimation || keepCoverForManualStart
        ) {
            hasSurfaceRevealSettled = false
            return@LaunchedEffect
        }
        if (hasSurfaceRevealSettled) return@LaunchedEffect
        snapshotFlow {
            shouldFinishVideoPlayerSurfaceReveal(
                hasStartedSmoothReveal = hasStartedSmoothReveal,
                isPlayerSurfaceReady = isPlayerSurfaceReady,
                surfaceAlpha = playerSurfaceAlpha.value,
            )
        }.first { it }
        // Keep the underlay through the draw boundary that applies the opaque endpoint.
        withFrameNanos { }
        hasSurfaceRevealSettled = true
    }
    val isSurfaceRevealSettling = hasStartedSmoothReveal && !hasSurfaceRevealSettled
    // 装载媒体和 videoSize 不能证明当前输出面已经出画。玻璃与原生路径共用首帧揭开
    // 时序：淡入期间保留不透明封面垫底，直到视频层不透明后才移除，避免中途露出黑底。
    val holdEntryCoverUnderlay = !effectiveSharedSurfaceVisible || !isPlayerSurfaceReady || shouldHoldEntryCoverUnderlay(
        isFirstFrameRendered = isFirstFrameRendered,
        forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
        shouldKeepCoverForManualStart = keepCoverForManualStart,
        hasStartedSmoothReveal = hasStartedSmoothReveal,
        isSurfaceRevealSettling = isSurfaceRevealSettling,
    )
    val showCover = holdEntryCoverUnderlay
    val manualStartPlayButtonLayoutSpec = remember {
        resolveManualStartPlayButtonLayoutSpec()
    }

    val videoSharedPlaybackIntent = remember(
        keepCoverForManualStart,
        autoPlayOnOpenEnabled,
        hasManualStartPlaybackIntent
    ) {
        val coverFirstBySetting = !autoPlayOnOpenEnabled && !hasManualStartPlaybackIntent
        if (keepCoverForManualStart || coverFirstBySetting) {
            VideoSharedTransitionPlaybackIntent.CoverFirst
        } else {
            resolveVideoSharedTransitionPlaybackIntent(
                clickToPlayEnabled = autoPlayOnOpenEnabled
            )
        }
    }
    val transitionSourceCornerDp =
        LocalVideoCardTransitionBackgroundState.current.sourceCornerDpProvider()
    val videoSharedTransitionVisualSpec = remember(
        sourceRouteForSharedElement,
        transitionSourceCornerDp,
        forceCoverDuringReturnAnimation,
        isFullscreen,
        isPortraitFullscreen,
        isVerticalVideo,
        videoSharedPlaybackIntent,
        transitionAdaptiveInfo,
    ) {
        resolveVideoSharedTransitionVisualSpec(
            sourceRoute = sourceRouteForSharedElement,
            sourceCornerDp = transitionSourceCornerDp
                ?: resolveVideoSharedTransitionSourceCornerDp(sourceRouteForSharedElement),
            playbackIntent = videoSharedPlaybackIntent,
            fullscreen = isFullscreen && !isPortraitFullscreen,
            autoPortrait = isPortraitFullscreen || isVerticalVideo,
            initialVertical = isPortraitFullscreen || isVerticalVideo,
            isVerticalVideo = isVerticalVideo,
            isReturning = forceCoverDuringReturnAnimation,
            adaptiveInfo = transitionAdaptiveInfo,
        )
    }
    val entryPresentationSpec = remember(
        keepCoverForManualStart,
        forceCoverDuringReturnAnimation,
        isVerticalVideo,
        videoSharedTransitionVisualSpec.targetMode
    ) {
        resolveVideoPlayerEntryPresentationSpec(
            shouldKeepCoverForManualStart = keepCoverForManualStart,
            forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
            isVerticalVideo = isVerticalVideo,
            targetMode = videoSharedTransitionVisualSpec.targetMode
        )
    }
    val fillPlayerViewportForManualStartCover = entryPresentationSpec.fillCoverViewport
    val suppressCoverFade = forceCoverDuringReturnAnimation ||
        videoSharedTransitionVisualSpec.suppressCoverFade ||
        holdEntryCoverUnderlay
    val coverMotionSpec = remember(
        suppressCoverFade,
        holdEntryCoverUnderlay,
        surfaceCanCrossfade,
        revealMotionSpec.surfaceRevealDurationMillis,
    ) {
        resolveVideoPlayerCoverMotionSpec(
            forceCoverDuringReturnAnimation = suppressCoverFade,
            holdEntryCoverUnderlay = holdEntryCoverUnderlay,
            // 保留 TextureView 的原有时长，SurfaceView/HDR 在落定后直接移除。
            surfaceRevealDurationMillis = revealMotionSpec.surfaceRevealDurationMillis,
            surfaceCanCrossfade = surfaceCanCrossfade,
        )
    }
    // 强制封面、垫底和 SurfaceView/HDR 禁止淡出，但不阻止封面在揭开落定后退出。
    val disableCoverFadeAnimation = !coverMotionSpec.shouldAnimateFade
    val coverOverlaySharedBoundsEnabled = shouldEnableCoverOverlaySharedBounds(
        useCoverOverlaySharedBounds = entryPresentationSpec.coverUsesSharedBounds,
        transitionEnabled = transitionEnabled,
        hasSharedTransitionScope = sharedTransitionScope != null,
        hasAnimatedVisibilityScope = animatedVisibilityScope != null,
        sourceRoute = sourceRouteForSharedElement
    )
    val coverOverlaySharedTransitionMotionSpec = livePlayerSharedTransitionMotionSpec
    val forcedReturnCoverSharedElementSourceRoute = resolveForcedReturnCoverSharedElementSourceRoute(
        sourceRouteForSharedElement
    )
    val coverLayerZIndex = if (!effectiveSharedSurfaceVisible) 100f else resolveVideoPlayerCoverLayerZIndex(
        forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
        shouldKeepCoverForManualStart = keepCoverForManualStart,
    )

    val hasCoverContent = currentCoverUrl.isNotEmpty() || openingCoverPainter != null ||
        entryCover?.painter != null || entryCover?.previewPainter != null ||
        entryPresentationSpec.showManualStartPlayButton
    val coverVisibility = remember(bvid, state.requestCid, playerState.player) {
        MutableTransitionState(showCover && hasCoverContent)
    }
    coverVisibility.targetState = showCover && hasCoverContent
    VideoPlayerCoverLayer(
        coverVisibility = coverVisibility,
        disableCoverFadeAnimation = disableCoverFadeAnimation,
        coverMotionSpec = coverMotionSpec,
        coverLayerZIndex = coverLayerZIndex,
        videoSharedTransitionVisualSpec = videoSharedTransitionVisualSpec,
        preserveSourceCardCornerDuringSharedReturn = preserveSourceCardCornerDuringSharedReturn,
        coverOverlaySharedBoundsEnabled = coverOverlaySharedBoundsEnabled,
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        bvid = bvid,
        forcedReturnCoverSharedElementSourceRoute = forcedReturnCoverSharedElementSourceRoute,
        coverOverlaySharedTransitionMotionSpec = coverOverlaySharedTransitionMotionSpec,
        playerContentModifier = playerContentModifier,
        pageGlassSupported = pageGlassSupported,
        pageBackdropCapture = pageBackdropCapture,
        coverFillsViewport = fillPlayerViewportForManualStartCover ||
            (!isVerticalVideo && !isFullscreen && !forceCoverDuringReturnAnimation),
        entryPresentationSpec = entryPresentationSpec,
        manualStartAvailable = manualStartAvailable,
        playFromManualStartCover = playFromManualStartCover,
        currentCoverUrl = currentCoverUrl,
        useStationaryListCover = useStationaryListCover,
        stationaryListKey = stationaryListKey,
        stationaryListCoverDecodeWidthPx = stationaryListCoverDecodeWidthPx,
        stationaryListCoverDecodeHeightPx = stationaryListCoverDecodeHeightPx,
        openingCoverPainter = openingCoverPainter,
        entryCover = entryCover,
        statusBarBackdrop = statusBarBackdrop,
        manualStartPlayButtonLayoutSpec = manualStartPlayButtonLayoutSpec,
        manualStartPlayIcon = manualStartPlayIcon,
    )

        // 回归约束：不要把控制栏、字幕、弹幕和推荐层包进同一个 composable lambda，
        // 也不要提成捕获这些局部变量的本地函数。D8/R8 可能将捕获值展开为调用参数，
        // 即使源码中的 lambda 没有显式参数。本页曾生成需要 267/268 个参数寄存器的调用，
        // 超过 DEX invoke-range 的 255 个上限，导致 ART 校验失败（进入详情页即 VerifyError）。
        // 独立的非 inline 函数也为播放器主方法保留 JVM 字节码空间，避免 MethodTooLargeException。
        // 新增覆盖层用独立的 composable 接收所需状态或 provider，在各自作用域读取，
        // 让控制栏显隐和玻璃采样切换继续与播放 Surface、首帧封面状态隔离。
        VideoPlayerStartupChromeEffect(
            player = playerState.player,
            showControlsState = showControlsState,
            hasAutoHiddenControlsForCurrentVideo = hasAutoHiddenControlsForCurrentVideo,
            isFirstFrameRendered = { isFirstFrameRendered },
            forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
            observedIsPlaying = observedIsPlaying,
            seekSliderMoving = { seekSliderMoving },
            suppressTransientOverlaysForTransition = suppressTransientOverlaysForTransition,
        )

        PlaybackResumeFeedback(
            mediaKey = (uiState as? VideoPlaybackUiState.Success)?.info?.let { "${it.bvid}:${it.cid}" },
            ready = !keepCoverForManualStart && !showCover &&
                coverVisibility.isIdle && !coverVisibility.currentState &&
                !suppressTransientOverlaysForTransition && !forceCoverDuringReturnAnimation &&
                !isInPipMode && !isPortraitFullscreen,
            fullscreen = isFullscreen,
            controlsVisibleProvider = { showControls && !isScreenLocked },
        )

        VideoPlayerDanmakuOverlay(
            state = state,
            actions = actions,
            uiState = uiState,
            danmakuManager = danmakuManager,
            settingsScope = settingsScope,
            danmakuSettings = danmakuSettings,
            danmakuEnabled = danmakuEnabled,
            danmakuHotBarEnabled = danmakuHotBarEnabled,
            pipNoDanmakuEnabled = pipNoDanmakuEnabled,
            hostLifecycleStarted = hostLifecycleStarted,
            playerInViewport = playerInViewport,
            forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
            requiresHdrSurface = requiresHdrSurface,
            controlsVisible = showControlsState,
            observedIsPlaying = observedIsPlaying,
            videoSurfaceView = playerViewRef?.videoSurfaceView,
            useTextureSurface = useTextureSurface,
            shouldUseAnime4kPipeline = shouldUseAnime4kPipeline,
            currentAspectRatio = currentAspectRatio,
            videoSizeState = videoSizeState,
            playerContentModifier = playerContentModifier,
            pageBackdropCapture = pageBackdropCapture.takeIf { pageGlassSupported },
            useFullscreenDanmakuBaseline = useFullscreenDanmakuBaseline,
            measuredBottomControlsHeightPx = measuredBottomControlsHeightPx,
            bottomGestureExclusionHeightDp = bottomGestureExclusionHeightDp,
            showPlayerFeedback = showPlayerFeedback,
        )

        val subtitleControls = rememberVideoPlayerSubtitleControls(
            uiState = uiState,
            bvid = bvid,
            player = playerState.player,
            audioManager = audioManager,
            uiLayoutWidthDp = uiLayoutWidthDp,
            subtitleAutoPreference = subtitleAutoPreference,
            subtitleDisplayModePreferenceOverride = subtitleDisplayModePreferenceOverride,
            onSubtitleDisplayModePreferenceOverrideChange = onSubtitleDisplayModePreferenceOverrideChange,
            positionLocked = playerInteractionSettings.subtitlePositionLocked,
        )

        Box(
            modifier = tabletopMediaModifier
                .matchParentSize()
                .then(if (pageGlassSupported) pageBackdropCapture.subtitlesModifier else Modifier),
        ) {
            VideoSubtitleOverlayHost(
                player = playerState.player,
                uiState = uiState,
                bvid = bvid,
                subtitleFeatureEnabled = subtitleControls.featureEnabled,
                subtitleOverlayEnabled = subtitleControls.controlState.enabled,
                subtitleDisplayMode = subtitleControls.controlState.displayMode,
                primaryTextSizeSp = subtitleControls.textSize.primarySp,
                secondaryTextSizeSp = subtitleControls.textSize.secondarySp,
                initialVerticalOffsetFraction = playerInteractionSettings.subtitleVerticalOffsetFraction,
                positionLocked = playerInteractionSettings.subtitlePositionLocked,
                isInPipMode = isInPipMode,
                isAudioOnly = isAudioOnly,
                suppressSubtitleOverlay = suppressSubtitleOverlay,
                isFullscreen = isFullscreen,
                controlsVisibleProvider = { showControls && !tabletopPlayback },
                endDrawerReservedWidthProvider = endDrawerReservedWidthProvider,
                playerViewportSizeState = measuredPlayerViewportSize,
                bottomControlsHeightPx = if (tabletopPlayback) 0 else measuredBottomControlsHeightPx,
                persistentBottomOverlayHeightProvider = { if (tabletopPlayback) 0 else persistentChapterBarHeightPx },
            )
        }

        // 🖼️ [修复] 手势指示器：仅在亮度/音量/Seek 模式显示，避免上滑全屏时误显示亮度图标
        val shouldShowGestureIndicator = isGestureVisible &&
            !isInPipMode &&
            (gestureMode == VideoGestureMode.Seek ||
                gestureMode == VideoGestureMode.Brightness ||
                gestureMode == VideoGestureMode.Volume)
        val shouldShowSeekIndicator = shouldShowGestureIndicator && gestureMode == VideoGestureMode.Seek
        val shouldShowLevelIndicator = shouldShowGestureIndicator &&
            (gestureMode == VideoGestureMode.Brightness || gestureMode == VideoGestureMode.Volume)

        VideoPlayerGestureFeedback(
            tabletopMediaModifier = tabletopMediaModifier,
            tabletopPlayback = tabletopPlayback,
            showSeekPreview = shouldShowSeekIndicator,
            showLevelIndicator = shouldShowLevelIndicator,
            videoshotData = videoshotData,
            player = playerState.player,
            isPortraitFullscreen = isPortraitFullscreen,
            seekTargetTime = { seekTargetTime },
            startPosition = { startPosition },
            compact = !isFullscreen || uiLayoutPolicy.compactWindowHeight || tabletopPlayback,
            gestureMode = gestureMode,
            gesturePercent = { gesturePercent },
            pageBackdropCapture = pageBackdropCapture,
            pageGlassSupported = pageGlassSupported,
        )

        VideoPlayerResumeAndSeekFeedbackOverlays(
            bvid = bvid,
            uiState = uiState,
            player = playerState.player,
            isFullscreen = isFullscreen,
            isInPipMode = isInPipMode,
            isAudioOnly = isAudioOnly,
            isScreenLocked = isScreenLocked,
            danmakuHostActive = danmakuHostActive,
            forceCoverOnly = state.forceCoverOnly,
            liveBackPreview = state.liveBackPreview,
            suppressTransientOverlaysForTransition = suppressTransientOverlaysForTransition,
            showControls = showControls,
            isGestureVisible = isGestureVisible,
            landscapeCommentPanelVisible = landscapeCommentPanelVisible,
            danmakuComposerVisible = danmakuComposerVisible,
            gestureMode = gestureMode,
            swipeToFullscreenHintFraction = { swipeToFullscreenHintFraction },
            shouldShowSeekIndicator = shouldShowSeekIndicator,
            seekCancelPending = seekCancelPending,
            seekFeedbackGeneration = seekFeedbackGeneration,
            seekFeedbackVisible = seekFeedbackVisible,
            seekFeedbackText = seekFeedbackText,
            gestureMotionSpec = gestureMotionSpec,
            uiLayoutPolicy = uiLayoutPolicy,
            onJumpToLastPlayedPart = actions.onJumpToLastPlayedPart,
            onDismissPartResumeNotice = actions.onDismissPartResumeNotice,
            resolveNextWatch = actions.resolveNextWatch,
            playNextWatch = actions.playNextWatch,
            onHideSeekFeedback = { seekFeedbackVisible = false },
        )

        VideoPlayerJumpAheadChip(
            candidate = jumpAheadCandidate,
            generation = jumpAheadGeneration,
            enabled = doubleTapJumpAheadEnabled,
            isFullscreen = isFullscreen,
            isInPipMode = isInPipMode,
            isScreenLocked = isScreenLocked,
            onJumpAhead = { targetPositionMs ->
                seekSceneHaptic.performHapticFeedback(
                    androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
                )
                commitExplicitSeek(targetPositionMs)
            },
            onClearCandidate = { jumpAheadCandidate = null },
        )

        VideoPlayerUpNextAndDrawerOverlays(
            bvid = bvid,
            uiState = uiState,
            isFullscreen = isFullscreen,
            isPortraitFullscreen = isPortraitFullscreen,
            isInPipMode = isInPipMode,
            isScreenLocked = isScreenLocked,
            controlsVisible = showControlsState,
            hasBottomCenterHintSpace = (state.viewportWidthDpOverride ?: configuration.screenWidthDp) >= 560,
            fullscreenSwipeUpMoreEnabled = fullscreenSwipeUpMoreEnabled,
            showFullscreenRelatedDrawer = showFullscreenRelatedDrawer,
            onShowFullscreenRelatedDrawerChange = { showFullscreenRelatedDrawer = it },
            playbackCompletionBehavior = playbackCompletionBehavior,
            endScreenNextCountdownEnabled = endScreenNextCountdownEnabled,
            endScreenCountdownDismissed = endScreenCountdownDismissed,
            onDismissEndScreenCountdown = { endScreenCountdownDismissed = true },
            endScreenNextVideo = endScreenNextVideo,
            endScreenCountdownSeconds = endScreenCountdownSeconds,
            queuedNextItem = queuedNextItem,
            relatedVideos = fullscreenDrawerVideos,
            queuedPlaylist = fullscreenDrawerQueue,
            onRelatedVideoClick = onRelatedVideoClick,
        )

        TwoFingerSpeedFeedbackOverlay(
            visible = twoFingerSpeedFeedbackVisible && !isInPipMode,
            speed = twoFingerFeedbackSpeed,
            mode = twoFingerSpeedMode,
            hazeState = overlayDrawerHazeState
        )

        PlayerOrientationHint(
            visible = zoomSnapHintText != null && !isInPipMode,
            orientationHintText = zoomSnapHintText ?: "",
            gestureMotionSpec = gestureMotionSpec,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 196.dp),
        )

        PlayerRestorePictureButton(
            visible = showControls && !isScreenLocked && !isMultiTouchActive &&
                !isInPipMode && !suppressTransientOverlaysForTransition,
            scaleProvider = { scale },
            showScaleBadge = pinchZoomSnapAndBadgeEnabled,
            uiLayoutPolicy = uiLayoutPolicy,
            onRestore = {
                cancelZoomSettle()
                scale = 1f
                panX = 0f
                panY = 0f
                zoomSnapHintText = null
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = uiLayoutPolicy.restoreButtonBottomOffsetDp.dp),
        )

        PlayerSpeedLockZones(
            visible = longPressSpeedLockEnabled && isLongPressing && !longPressSpeedLocked && !isInPipMode,
            longPressSpeedLockSensitivity = longPressSpeedLockSensitivity,
            gestureMotionSpec = gestureMotionSpec,
            modifier = Modifier.matchParentSize(),
        )

        VideoPlayerLongPressSpeedFeedback(
            isLongPressing = isLongPressing,
            isInPipMode = isInPipMode,
            longPressSpeedLocked = longPressSpeedLocked,
            longPressSpeedHintDismissed = longPressSpeedHintDismissed,
            longPressSpeedHintHidden = longPressSpeedHintHidden,
            longPressSlideSession = longPressSlideSession,
            effectiveLongPressSpeed = { effectiveLongPressSpeed },
            longPressSpeedHintScale = longPressSpeedHintScale,
            longPressSpeedHintAlpha = longPressSpeedHintAlpha,
            longPressSpeedHintCloseEnabled = longPressSpeedHintCloseEnabled,
            gestureMotionSpec = gestureMotionSpec,
            longPressSpeedSlideMode = longPressSpeedSlideMode,
            onDismiss = { longPressSpeedHintDismissed = true },
            contentTopInset = contentTopInset,
        )

        PlayerLongPressSpeedLockPrompt(
            visible = shouldShowLongPressSpeedLockHint(
                hintRequested = showLongPressSpeedLockHint,
                isLongPressing = isLongPressing,
                isInPipMode = isInPipMode,
            ),
            hintScale = longPressSpeedHintScale,
            hintAlpha = longPressSpeedHintAlpha,
            gestureMotionSpec = gestureMotionSpec,
            onEnableLock = {
                showLongPressSpeedLockHint = false
                hasShownLongPressSpeedLockHintLocally = true
                settingsScope.launch {
                    com.android.purebilibili.core.store.SettingsManager
                        .setLongPressSpeedLockEnabled(context, true)
                    com.android.purebilibili.core.store.SettingsManager
                        .setLongPressSpeedLockHintShown(context, true)
                }
            },
            onDismissForever = {
                showLongPressSpeedLockHint = false
                hasShownLongPressSpeedLockHintLocally = true
                finishLongPressSpeedGesture(gestureEnded = true)
                settingsScope.launch {
                    com.android.purebilibili.core.store.SettingsManager
                        .setLongPressSpeedLockHintShown(context, true)
                }
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 62.dp, start = 16.dp, end = 16.dp),
        )

        val startupOverlaysAllowed = !isInPipMode && !state.forceCoverOnly && !state.liveBackPreview &&
            !suppressTransientOverlaysForTransition
        val waitingForStartup = manualStartPending || (!keepCoverForManualStart &&
            (uiState is VideoPlaybackUiState.Loading || (isBuffering && observedPlayWhenReady)))
        val startupLoadingCandidate = playerVisualWorkActive && startupOverlaysAllowed &&
            !hasPlayedCurrentMedia && !observedIsPlaying &&
            !(playerState.player.isPlaying && isFirstFrameRendered) &&
            !mediaSourceFailed && waitingForStartup
        VideoPlayerStartupStatus(
            overlaysAllowed = startupOverlaysAllowed,
            playerVisualWorkActive = playerVisualWorkActive,
            startupLoadingCandidate = startupLoadingCandidate,
            manualStartPending = manualStartPending,
            isBuffering = isBuffering,
            mediaSourceFailed = mediaSourceFailed,
            loadFailed = loadFailed,
            contentTopInset = contentTopInset,
            coverLayerZIndex = coverLayerZIndex,
            onRetry = onReloadVideo.takeUnless { sourceRefreshError?.canRetry == false },
            onCopyPlaybackReport = onCopyPlaybackReport,
        )

        if (uiState is VideoPlaybackUiState.Success && !isInPipMode) {
            val currentPageIndex = uiState.info.pages.indexOfFirst { it.cid == uiState.info.cid }.coerceAtLeast(0)
            val displayedQualityId = resolveDisplayedQualityId(
                currentQuality = uiState.currentQuality,
                requestedQuality = uiState.requestedQuality,
                isQualitySwitching = uiState.isQualitySwitching
            )
            // 此闭包只渲染控制栏。新增覆盖层放在闭包外，避免扩大捕获范围并触发上面的 DEX 寄存器问题。
            val renderVideoPlayerOverlay: @Composable () -> Unit = {
                // Read diagnostics in this restart scope so updates do not invalidate the
                // surface, cover, subtitles, and gesture setup in the parent player.
                // 仅在开启播放洞察模式时订阅高频 debugInfo，避免带宽估算/丢帧回调导致整个播放浮层持续重组。
                val debugInfoFlow = remember(playerState, playerInsightMode) {
                    if (playerInsightMode != com.android.purebilibili.core.store.player.PlayerSettingsStore.PlayerInsightMode.OFF) {
                        playerState.debugInfo
                    } else {
                        kotlinx.coroutines.flow.emptyFlow()
                    }
                }
                val debugInfo by debugInfoFlow.collectAsStateWithLifecycle(
                    initialValue = com.android.purebilibili.feature.video.ui.overlay.PlaybackDebugInfo(),
                )
                val diagnosticEvents by playerState.diagnosticEvents.collectAsStateWithLifecycle()
                val pendingUserAction by playerState.pendingUserAction.collectAsStateWithLifecycle()
                val playerDiagnosticLoggingEnabled by remember(context) {
                    SettingsManager.getPlayerDiagnosticLoggingEnabled(context)
                }.collectAsStateWithLifecycle(initialValue = true)
                val displayedCommentCount by remember(
                    state.commentStateHandle, uiState.info.aid, uiState.info.stat.reply,
                ) {
                    derivedStateOf {
                        state.commentStateHandle?.value?.resolveReplyCount(
                            subject = CommentSubjectKey(uiState.info.aid),
                            detailCount = uiState.info.stat.reply,
                        ) ?: uiState.info.stat.reply
                    }
                }
                // 只为互动显示合并当前视频计数，避免重建字幕与播放副作用的状态键。
                val displayedEngagement = state.engagementState?.let {
                    uiState.withEngagementUiState(it)
                } ?: uiState
                val overlayState = VideoPlayerOverlayState(
                    moreMenuRequested = state.moreMenuRequested,
                    player = playerState.player,
                    title = uiState.info.title,
                    // [修复] 竖屏全屏模式下隐藏底部 Overlay，避免进度状态冲突
                    // 手势调节音量/亮度/进度时隐藏控制栏，避免盖住中间手势 UI
                    isVisible = showControls && !suppressTransientOverlaysForTransition &&
                        !isPortraitFullscreen &&
                        gestureMode == VideoGestureMode.None,
                    isFullscreen = isFullscreen,
                    currentQualityLabel = uiState.qualityLabels.getOrNull(uiState.qualityIds.indexOf(displayedQualityId)) ?: "自动",
                    qualityLabels = uiState.qualityLabels,
                    qualityIds = uiState.qualityIds,
                    switchableQualityIds = uiState.switchableQualityIds,
                    // 🔒 [新增] 屏幕锁定
                    isScreenLocked = isScreenLocked,
                    //  [关键] 传入设置状态和调试信息
                    insightMode = playerInsightMode,
                    debugInfo = debugInfo,
                    playerViewportSize = measuredPlayerViewportSize.value,
                    viewportWidthDpOverride = uiLayoutWidthDp,
                    diagnosticEvents = diagnosticEvents,
                    pendingUserAction = pendingUserAction,
                    hasPendingSeekResume = pendingSeekPosition != null,
                    playerDiagnosticLoggingEnabled = playerDiagnosticLoggingEnabled,
                    //  [新增] 传入清晰度切换状态和会员状态
                    isQualitySwitching = uiState.isQualitySwitching,
                    isBuffering = isBuffering,
                    startupLoadingActive = startupLoadingCandidate && LocalPlaybackRecoveryUpdate.current?.finished != false,
                    hasRenderedFirstFrame = isFirstFrameRendered,
                    suppressTransientOverlaysForTransition = suppressTransientOverlaysForTransition,
                    isLoggedIn = uiState.isLoggedIn,
                    isVip = uiState.isVip,
                    //  [新增] 弹幕开关和设置
                    sponsorContributionAvailable = sponsorContributionState.showsMarkAction,
                    danmakuEnabled = danmakuEnabled,
                    danmakuComposerVisible = danmakuComposerVisible,
                    isSendingDanmakuComposer = isSendingDanmakuComposer,
                    danmakuComposerInitialText = danmakuComposerInitialText,
                    danmakuComposerInitialAttentionCommand = danmakuComposerInitialAttentionCommand,
                    danmakuComposerInitialColor = danmakuComposerInitialColor,
                    danmakuComposerInitialMode = danmakuComposerInitialMode,
                    danmakuComposerInitialFontSize = danmakuComposerInitialFontSize,
                    danmakuOpacity = danmakuSettings.opacity,
                    danmakuFontScale = danmakuSettings.fontScale,
                    danmakuFontWeight = danmakuSettings.fontWeight,
                    danmakuSpeed = danmakuSettings.speed,
                    danmakuDisplayArea = danmakuSettings.displayArea,
                    danmakuStrokeWidth = danmakuSettings.strokeWidth,
                    danmakuTextColor = danmakuSettings.textColor,
                    danmakuLineHeight = danmakuSettings.lineHeight,
                    danmakuScrollDurationSeconds = danmakuSettings.scrollDurationSeconds,
                    danmakuStaticDurationSeconds = danmakuSettings.staticDurationSeconds,
                    danmakuScrollFixedVelocity = danmakuSettings.scrollFixedVelocity,
                    danmakuStaticToScroll = danmakuSettings.staticDanmakuToScroll,
                    danmakuMassiveMode = danmakuSettings.massiveMode,
                    danmakuMergeDuplicates = danmakuSettings.mergeDuplicates,
                    danmakuDuplicateMergeWindowMs = danmakuSettings.duplicateMergeWindowMs,
                    danmakuDuplicateMergeCountThreshold = danmakuSettings.duplicateMergeCountThreshold,
                    danmakuAllowScroll = danmakuSettings.allowScroll,
                    danmakuWeightFilterLevel = danmakuSettings.weightFilterLevel,
                    danmakuAllowTop = danmakuSettings.allowTop,
                    danmakuAllowBottom = danmakuSettings.allowBottom,
                    danmakuAllowColorful = danmakuSettings.allowColorful,
                    danmakuAllowSpecial = danmakuSettings.allowSpecial,
                    danmakuHideInteractiveCommands = danmakuSettings.hideInteractiveCommands,
                    danmakuBlockRulesRaw = danmakuSettings.blockRulesRaw,
                    danmakuSmartOcclusion = danmakuSettings.smartOcclusion,
                    danmakuFullscreenPanelWidthMode = danmakuFullscreenPanelWidthMode,
                    portraitDanmakuDisplayAreaMode = danmakuSettings.portraitDisplayAreaMode,
                    danmakuSettingsScope = activeDanmakuScope,
                    //  视频比例调节

                    currentAspectRatio = currentAspectRatio,
                    // 🕺 [新增] 分享功能
                    bvid = bvid,
                    cid = uiState.info.cid,
                    videoOwnerName = uiState.info.owner.name,
                    videoSharePlayCountText = com.android.purebilibili.core.util.FormatUtils
                        .formatStat(uiState.info.stat.view.toLong()),
                    videoOwnerFace = uiState.info.owner.face,
                    videoDuration = uiState.videoDurationMs,
                    videoTitle = uiState.info.title,
                    currentAid = uiState.info.aid,
                    currentQuality = uiState.currentQuality,
                    currentVideoUrl = uiState.playUrl,
                    currentAudioUrl = uiState.audioUrl ?: "",
                    coverUrl = uiState.info.pic,
                    isFlippedHorizontal = effectiveFlippedHorizontal,
                    isFlippedVertical = effectiveFlippedVertical,
                    videoScale = scale,
                    //  [新增] CDN 线路切换
                    currentCdnIndex = currentCdnIndex,
                    cdnCount = cdnCount,
                    cdnLineDiagnostics = cdnLineDiagnostics,
                    isCdnProbing = isCdnProbing,
                    //  [新增] 音频模式
                    isAudioOnly = isAudioOnly,
                    subtitleControlState = subtitleControls.controlState,
                    subtitleTracks = uiState.subtitleTracks.takeIf {
                        uiState.subtitleOwnerBvid == bvid && uiState.subtitleOwnerCid == uiState.info.cid
                    }.orEmpty(),
                    //  [新增] 定时关闭
                    sleepTimerMinutes = sleepTimerMinutes,
                    abLoopState = abLoopController.state,
                    danmakuTimeOffsetMs = danmakuManager.timeOffsetMs,
                    // 🖼️ [新增] 视频预览图数据
                    videoshotData = videoshotData,
                    // 📖 [新增] 视频章节数据
                    viewPoints = viewPoints,
                    sponsorMarkers = sponsorMarkers,
                    sponsorSegmentInfo = state.sponsorSegmentInfo,
                    pbpRidgeSamples = pbpRidgeSamples,
                    // 📱 [新增] 竖屏全屏模式
                    isVerticalVideo = isVerticalVideo,
                    isSeekScrubbing = seekSliderMoving && gestureMode != VideoGestureMode.Seek,
                    isPlaybackTransitionPending = uiState.pendingPlaybackTransitionPositionMs != null,
                    highFrequencyProgressActive = isLongPressing,
                    // [New] Codec & Audio
                    currentCodec = currentCodec,
                    availableCodecIds = remember(uiState.cachedDashVideos) {
                        com.android.purebilibili.feature.video.ui.overlay.resolvePiliAvailableCodecIds(uiState.cachedDashVideos)
                    },
                    currentSecondCodec = currentSecondCodec,
                    currentAudioQuality = currentAudioQuality,
                    selectedAudioQuality = uiState.selectedAudioQuality,
                    availableAudioQualities = uiState.availableAudioQualities,
                    anime4kEnabled = videoEnhancementEnabled,
                    anime4kAvailable = anime4kGlesAvailable,
                    anime4kBypassReason = anime4kBypassReason,
                    videoEnhancementAlgorithm = anime4kConfig.algorithm,
                    anime4kPreset = anime4kConfig.preset,
                    fsrSharpness = anime4kConfig.fsrSharpness,
                    // [New] AI Audio
                    aiAudioInfo = uiState.aiAudio,
                    currentAudioLang = uiState.currentAudioLang,
                    // 👀 [新增] 在线观看人数
                    onlineCount = uiState.onlineCount,
                    // 🔁 [新增] 播放模式
                    currentPlayMode = currentPlayMode,
                    endDrawerVisible = showEndDrawer,
                    endDrawerInitialTab = endDrawerInitialTab,
                    endDrawerReservedWidth = endDrawerReservedWidthDp.dp,
                    endDrawerCloseProgress = endDrawerCloseProgress,
                    endDrawerReservedWidthProvider = endDrawerReservedWidthProvider,
                    // [新增] 侧边栏抽屉数据与交互
                    relatedVideos = relatedVideos,
                    ugcSeason = ugcSeason,
                    aiSummary = uiState.aiSummary,
                    aiSummaryPrompt = uiState.aiSummaryPrompt,
                    isFollowed = isFollowed,
                    followStatusKnown = followStatusKnown,
                    isLiked = isLiked,
                    isDisliked = state.isDisliked,
                    likeStatusKnown = likeStatusKnown,
                    isCoined = isCoined,
                    isFavorited = isFavorited,
                    commentCount = displayedCommentCount.toLong(),
                    engagementCountsKnown = uiState.info.bvid == bvid,
                    likeCount = displayedEngagement.info.stat.like.toLong(),
                    favoriteCount = displayedEngagement.info.stat.favorite.toLong(),
                    totalCoinCount = displayedEngagement.info.stat.coin.toLong(),
                    shareCount = displayedEngagement.info.stat.share.toLong(),
                    coinCount = uiState.coinCount,
                    pages = uiState.info.pages,
                    currentPageIndex = currentPageIndex,
                    hasExternalPlaylist = hasExternalPlaylist,
                    drawerHazeState = overlayDrawerHazeState,
                    statusBarBackdropHeight = contentTopInset,
                    landscapeCommentPanelVisible = landscapeCommentPanelVisible,
                    landscapeCommentPanelOnLeft = landscapeCommentPanelOnLeft,
                    landscapeCommentCloseProgressProvider = state.landscapeCommentCloseProgressProvider,
                )
                val overlayActions = VideoPlayerOverlayActions(
                    onMoreMenuRequestConsumed = actions.onMoreMenuRequestConsumed,
                    moreMenuSource = actions.moreMenuSource,
                    onToggleVisible = { showControls = !showControls },
                    onQualitySelected = { index ->
                        val id = uiState.qualityIds.getOrNull(index) ?: 0
                        onQualityChange(id)
                    },
                    onBack = onBack,
                    onHomeClick = resolveVideoPlayerOverlayHomeClick(
                        onBack = onBack,
                        onHomeClick = onHomeClick
                    ),
                    onToggleFullscreen = onToggleFullscreen,
                    onLockToggle = {
                        lockHaptic(HapticType.LIGHT)
                        isScreenLocked = !isScreenLocked
                    },
                    // 缓冲状态
                    onBottomControlsSizeChanged = { measuredBottomControlsHeightPx = it },
                    onPersistentChapterBarHeightChanged = { persistentChapterBarHeightPx = it },
                    onOpenSponsorContributionEditor = onOpenSponsorContributionEditor,
                    onSponsorSegmentSkip = actions.onSponsorSegmentSkip,
                    onSponsorContributionMarkWholeVideo = onSponsorContributionMarkWholeVideo,
                    onDanmakuInputClick = onDanmakuInputClick,
                    onDanmakuTimeOffsetMsChange = { offsetMs ->
                        danmakuManager.updateTimeOffsetMs(offsetMs)
                    },
                    onExportDanmaku = { format ->
                        val (exportCid, items) = danmakuManager.snapshotExportableDanmaku()
                        if (items.isEmpty()) {
                            showPlayerFeedback("当前暂无可导出的弹幕")
                        } else {
                            val title = uiState.info.title.ifBlank { bvid }
                            scope.launch {
                                val content = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                    when (format) {
                                        com.android.purebilibili.feature.video.danmaku.DanmakuExportFormat.XML ->
                                            com.android.purebilibili.feature.video.danmaku.encodeDanmakuToBilibiliXml(exportCid, items)
                                        com.android.purebilibili.feature.video.danmaku.DanmakuExportFormat.ASS ->
                                            com.android.purebilibili.feature.video.danmaku.encodeDanmakuToAss(title, items)
                                    }
                                }
                                val result = com.android.purebilibili.feature.video.danmaku.exportDanmakuToDownloads(
                                    context = context,
                                    fileNameBase = "${title}_${bvid}",
                                    format = format,
                                    content = content,
                                )
                                result.onSuccess { path ->
                                    showPlayerFeedback("已导出 ${items.size} 条弹幕至 $path")
                                }.onFailure { error ->
                                    showPlayerFeedback("导出弹幕失败：${error.toUserFriendlyMessage("未知错误")}")
                                }
                            }
                        }
                    },
                    onDismissDanmakuComposer = onDismissDanmakuComposer,
                    onSendDanmakuComposer = onSendDanmakuComposer,
                    onDanmakuComposerDraftChange = onDanmakuComposerDraftChange,
                    onDanmakuComposerSelectionChange = onDanmakuComposerSelectionChange,
                    onAspectRatioChange = { ratio ->
                        val safeRatio = resolveSafeVideoAspectRatio(
                            preferred = ratio,
                            isVerticalVideo = isVerticalVideo
                        )
                        currentAspectRatio = safeRatio
                        aspectRatioSession.select(safeRatio)
                        scope.launch { aspectRatioSession.saveIfRemembered(context, safeRatio) }
                    },
                    //  [新增] 视频设置面板回调
                    onReloadVideo = onReloadVideo,
                    onFlipHorizontal = {
                        if (navigationHdrSurfaceRequired) {
                            showPlayerFeedback("HDR 原色输出不支持画面翻转，请先切换至普通画质")
                        } else isFlippedHorizontal = !isFlippedHorizontal
                    },
                    onFlipVertical = {
                        if (navigationHdrSurfaceRequired) {
                            showPlayerFeedback("HDR 原色输出不支持画面翻转，请先切换至普通画质")
                        } else isFlippedVertical = !isFlippedVertical
                    },
                    onVideoScaleChange = { nextScale ->
                        val clamped = nextScale.coerceIn(0.5f, 2.0f)
                        scale = clamped
                        if (kotlin.math.abs(clamped - 1f) < 0.01f) {
                            scale = 1f
                            panX = 0f
                            panY = 0f
                        }
                    },
                    //  [新增] 画质切换（用于设置面板）
                    onQualityChange = { qid ->
                        onQualityChange(qid)
                    },
                    onSwitchCdn = onSwitchCdn,
                    onSwitchCdnTo = onSwitchCdnTo,
                    onProbeCdnCandidates = onProbeCdnCandidates,
                    onAudioOnlyToggle = onAudioOnlyToggle,
                    subtitleControlCallbacks = createPlayerSubtitleControlCallbacks(
                        primarySelectable = subtitleControls.controlState.primaryAvailable,
                        secondarySelectable = subtitleControls.controlState.secondaryAvailable,
                        onModePreferenceChange = subtitleControls.onModePreferenceChange,
                        onTrackSelected = onSubtitleTrackSelected,
                        onLargeTextChange = subtitleControls.onLargeTextChange,
                        onPositionLockedChange = { locked ->
                            scope.launch {
                                SettingsManager.setSubtitlePositionLocked(context, locked)
                            }
                        },
                    ),
                    onSleepTimerChange = onSleepTimerChange,
                    onSetAbLoopPointA = abLoopController.setPointA,
                    onSetAbLoopPointB = abLoopController.setPointB,
                    onClearAbLoop = abLoopController.clear,
                    onPortraitFullscreen = onPortraitFullscreen,
                    // 📲 [新增] 小窗模式
                    // 📲 [新增] 小窗模式
                    onPipClick = onPipClick,
                    //  [新增] 拖动进度条开始时清除弹幕
                    onSeekStart = { danmakuManager.prepareForSeekScrub() },
                    onSeekDragStart = { position ->
                        sharedSeekSession = startPlaybackSeekInteraction(
                            state = sharedSeekSession,
                            player = playerState.player,
                            positionMs = position
                        )
                    },
                    onSeekDragUpdate = { position ->
                        sharedSeekSession = updatePlaybackSeekInteraction(
                            state = sharedSeekSession,
                            positionMs = position
                        )
                    },
                    onSeekDragCancel = {
                        sharedSeekSession = cancelPlaybackSeekInteraction(sharedSeekSession)
                        danmakuManager.cancelSeekScrub()
                    },
                    //  [加固] 显式同步弹幕到新进度，避免某些设备 seek 回调时机差导致短暂不同步
                    onSeekTo = { commitExplicitSeek(it) },
                    onChapterSeekTo = { commitExplicitSeek(it, seekExactly = true) },
                    progressDisplayOverridePositionProvider = { resolveProgressDisplayOverridePositionMs(
                        seekSession = sharedSeekSession,
                        pendingPlaybackTransitionPositionMs = uiState.pendingPlaybackTransitionPositionMs,
                        isLongPressing = isLongPressing,
                        longPressSpeedLocked = longPressSpeedLocked
                    ) },
                    onCodecChange = onCodecChange,
                    onSecondCodecChange = onSecondCodecChange,
                    onAudioQualityChange = onAudioQualityChange,
                    onAnime4kToggle = { enabled ->
                        anime4kPipelineFailed = false
                        videoEnhancementSessionOverride = enabled
                        settingsScope.launch {
                            if (enabled && anime4kPluginInfo?.enabled != true) {
                                PluginManager.setEnabled(BuiltinPluginIds.VIDEO_ENHANCEMENT, true)
                            }
                            anime4kPlugin?.rememberCurrentVideoEnabled(enabled)
                        }
                    },
                    onVideoEnhancementAlgorithmChange = { algorithm ->
                        anime4kPlugin?.setAlgorithm(algorithm)
                    },
                    onAnime4kPresetChange = { preset ->
                        anime4kPlugin?.setPreset(preset)
                    },
                    onFsrSharpnessChange = { sharpness ->
                        anime4kPlugin?.setFsrSharpness(sharpness)
                    },
                    onAudioLangChange = onAudioLangChange,
                    // [New]
                    onSaveCover = onSaveCover,
                    onCaptureScreenshot = {
                        val playerView = playerViewRef
                        if (playerView == null) {
                            showPlayerFeedback("截图失败：播放器未就绪")
                        } else {
                            captureScreenshot(
                                playerView,
                                videoSizeState.first,
                                videoSizeState.second,
                                uiState.info.title,
                            )
                        }
                    },
                    onDownloadAudio = onDownloadAudio,
                    onPlayModeClick = onPlayModeClick,
                    onPlaybackSpeedChange = ::applyExplicitPlaybackSpeedChange,
                    onShowEndDrawer = { initialTab ->
                        endDrawerInitialTab = initialTab
                        showEndDrawer = true
                    },
                    onDismissEndDrawer = {
                        showEndDrawer = false
                    },
                    onToggleFollow = onToggleFollow,
                    onToggleLike = onToggleLike,
                    onDislike = onDislike,
                    onCoin = onCoin,
                    onToggleFavorite = onToggleFavorite,
                    onDrawerVideoClick = { vid, options ->
                        onRelatedVideoClick(vid, options)
                    },
                    onPageSelect = onPageSelect,
                    onExternalPlaylistClick = onExternalPlaylistClick,
                    onLandscapeCommentClick = onLandscapeCommentClick,
                    onShowDanmakuPool = { showDanmakuPoolSheet = true },
                    menuActions = actions.menuActions.copy(
                        videoUrlCandidates = uiState.allVideoUrls,
                        audioUrlCandidates = uiState.allAudioUrls,
                    ),
                    onTripleAction = actions.onTriple,
                    onQuickFavorite = actions.onQuickFavorite,
                ).withPlayerDanmakuSettingsCallbacks(
                    context = context,
                    danmakuManager = danmakuManager,
                    danmakuEnabled = danmakuEnabled,
                    activeDanmakuScope = activeDanmakuScope,
                    launchSettingsWrite = { write ->
                        scope.launch { write() }
                        Unit
                    },
                )
                VideoPlayerOverlay(state = overlayState, actions = overlayActions)
            }

            val tabletopOverlayHeightDp = if (tabletopPlayback) {
                val hostWidthPx = measuredPlayerViewportSize.value.width.takeIf { it > 0 }
                    ?: with(localDensity) { configuration.screenWidthDp.dp.roundToPx() }
                val hostHeightPx = measuredPlayerViewportSize.value.height.takeIf { it > 0 }
                    ?: with(localDensity) { configuration.screenHeightDp.dp.roundToPx() }
                com.android.purebilibili.core.util.resolvePlayerTabletopLayoutPolicy(
                    foldPosture = adaptiveInfo.posture,
                    hingeOrientation = adaptiveInfo.foldingFeature.hingeOrientation,
                    hingeTopPx = adaptiveInfo.foldingFeature.hingeBounds?.top?.minus(playerTopInWindowPx),
                    windowWidthPx = hostWidthPx,
                    windowHeightPx = hostHeightPx,
                    density = localDensity.density,
                ).videoHostHeightDp?.dp
            } else null

            CompositionLocalProvider(
                com.android.purebilibili.core.util.LocalTabletopVideoHostHeightDp provides tabletopOverlayHeightDp,
            ) {
                VideoPlayerOverlayHost(
                    panelViewport = panelViewport.takeIf { panelAvoidanceEnabled },
                    levelGestureActive = shouldShowLevelIndicator,
                    pageBackdropProvider = {
                        pageBackdropCapture.readyBackdrop.takeIf { playerViewRef?.videoSurfaceView is TextureView }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = transitionChromeAlphaProvider()
                        },
                    content = renderVideoPlayerOverlay,
                )
            }

            VideoPlayerSuccessPostOverlayHost(
                bvid = bvid,
                uiState = uiState,
                playerState = playerState,
                danmakuManager = danmakuManager,
                activeDanmakuScope = activeDanmakuScope,
                sponsorSegment = sponsorSegment,
                showSponsorSkipButton = showSponsorSkipButton,
                suppressTransientOverlaysForTransition = suppressTransientOverlaysForTransition,
                onSponsorSkip = onSponsorSkip,
                onSponsorDismiss = onSponsorDismiss,
                onSponsorVote = onSponsorVote,
                sponsorContributionState = sponsorContributionState,
                onSponsorContributionEdit = onSponsorContributionEdit,
                onSponsorContributionSubmit = onSponsorContributionSubmit,
                onSponsorContributionCancel = onSponsorContributionCancel,
                pendingPostcardHintDraft = pendingPostcardHintDraft,
                onClearPendingPostcardHint = { pendingPostcardHintDraft = null },
                onSavePostcardToNote = actions.onSavePostcardToNote,
                showPlayerFeedback = showPlayerFeedback,
                sleepTimerFinishedEvent = sleepTimerFinishedEvent,
                miniPlayerManagerForOverlay = miniPlayerManagerForOverlay,
                showDanmakuPoolSheet = showDanmakuPoolSheet,
                likedDanmakuIdsFlow = actions.likedDanmakuIds,
                onSeekTo = { commitExplicitSeek(it) },
                onLikeDanmaku = actions.onLikeDanmakuToggle,
                onRecallDanmaku = onRecallDanmaku,
                onReportDanmaku = actions.onReportDanmaku,
                onDismissDanmakuPoolSheet = { showDanmakuPoolSheet = false },
            )
        }

    // [新增] 返回时的触感反馈
    val haptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)

    // 拦截系统返回事件 (仅在全屏时拦截：锁屏时提示先解锁，未锁屏时退出全屏；非全屏交给系统预测性返回)
    com.android.purebilibili.core.ui.LocalNavigationBackHandler(
        enabled = isFullscreen,
    ) {
        if (isScreenLocked) {
            showControls = true
            showPlayerFeedback("请先解锁屏幕")
        } else {
            onBack()
        }
    }
    if (!isInPipMode) {
        PlayerFeedbackSnackbarHost(
            hostState = playerSnackbarHostState,
            hintAlpha = longPressSpeedHintAlpha,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(if (isFullscreen) Modifier.navigationBarsPadding() else Modifier)
                .padding(bottom = if (isFullscreen) 24.dp else 12.dp),
        )
    }
    }
}

@Composable
private fun VideoPlayerFirstFullscreenGestureHint(
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    isGestureVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showFirstFullscreenGestureHint by remember { mutableStateOf(false) }
    LaunchedEffect(isFullscreen, isInPipMode) {
        if (!isFullscreen || isInPipMode) {
            showFirstFullscreenGestureHint = false
            return@LaunchedEffect
        }
        val alreadyShown = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.android.purebilibili.feature.onboarding.FirstLaunchSetupStore
                .isFullscreenGestureHintShown(context)
        }
        if (!alreadyShown) {
            showFirstFullscreenGestureHint = true
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.android.purebilibili.feature.onboarding.FirstLaunchSetupStore
                    .markFullscreenGestureHintShown(context)
            }
            kotlinx.coroutines.delay(4500)
            showFirstFullscreenGestureHint = false
        }
    }
    LaunchedEffect(isGestureVisible) {
        if (isGestureVisible && showFirstFullscreenGestureHint) {
            showFirstFullscreenGestureHint = false
        }
    }
    AnimatedVisibility(
        visible = showFirstFullscreenGestureHint && isFullscreen && !isInPipMode,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut(),
        modifier = modifier,
    ) {
        AppSurface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.72f),
            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier.clickable { showFirstFullscreenGestureHint = false },
        ) {
            AppText(
                text = "左右滑进度 · 左亮度右音量 · 长按倍速 · 底边上滑看推荐",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun VideoPlayerDanmakuOverlay(
    state: VideoPlayerSectionState,
    actions: VideoPlayerSectionActions,
    uiState: VideoPlaybackUiState,
    danmakuManager: DanmakuManager,
    settingsScope: kotlinx.coroutines.CoroutineScope,
    danmakuSettings: DanmakuSettings,
    danmakuEnabled: Boolean,
    danmakuHotBarEnabled: Boolean,
    pipNoDanmakuEnabled: Boolean,
    hostLifecycleStarted: Boolean,
    playerInViewport: Boolean,
    forceCoverDuringReturnAnimation: Boolean,
    requiresHdrSurface: Boolean,
    controlsVisible: State<Boolean>,
    observedIsPlaying: Boolean,
    videoSurfaceView: View?,
    useTextureSurface: Boolean,
    shouldUseAnime4kPipeline: Boolean,
    currentAspectRatio: VideoAspectRatio,
    videoSizeState: Pair<Int, Int>,
    playerContentModifier: Modifier,
    pageBackdropCapture: PlayerPageBackdropCapture?,
    useFullscreenDanmakuBaseline: Boolean,
    measuredBottomControlsHeightPx: Int,
    bottomGestureExclusionHeightDp: Int,
    showPlayerFeedback: (String) -> Unit,
) {
    val bvid = state.bvid
    val playerState = state.playerState
    // 不能复用 playerVisualWorkActive：它含窗口焦点，小窗/分屏失焦会让弹幕整层消失。
    val danmakuRenderWorkActive = rememberDanmakuRenderWorkActive(state.isInPipMode) && playerInViewport
    val shouldShowDanmakuLayer = state.danmakuHostActive && !state.suppressTransientOverlaysForTransition &&
        !forceCoverDuringReturnAnimation && shouldShowDanmakuLayers(
            isInPipMode = state.isInPipMode,
            danmakuEnabled = danmakuEnabled,
            isPortraitFullscreen = state.isPortraitFullscreen,
            pipNoDanmakuEnabled = pipNoDanmakuEnabled,
            hostLifecycleStarted = hostLifecycleStarted,
        )
    val hdrPresentation = rememberVideoHdrPresentationEffect(
        requiresHdrSurface = requiresHdrSurface,
        controlsVisible = controlsVisible,
        shouldShowDanmakuLayer = shouldShowDanmakuLayer,
    )
    val advancedDanmakuList by danmakuManager.advancedDanmakuFlow.collectAsStateWithLifecycle()
    val basDanmakuList by danmakuManager.basDanmakuFlow.collectAsStateWithLifecycle()
    val commandDanmakuList by danmakuManager.commandDanmakuFlow.collectAsStateWithLifecycle()
    val commandState = com.android.purebilibili.feature.video.ui.overlay.rememberCommandDanmakuOverlayState(
        bvid to (uiState as? VideoPlaybackUiState.Success)?.info?.cid
    )
    val visibleCommandDanmakuList = remember(commandDanmakuList, danmakuSettings.hideInteractiveCommands) {
        filterVisibleCommandDanmakuItems(commandDanmakuList, danmakuSettings.hideInteractiveCommands)
    }
    // Temporary lifecycle/return-preview hiding must not release the renderer.
    // It owns the visible comments and the current playback timeline.
    val keepDanmakuLayer = shouldKeepVideoPlayerDanmakuHost(
        danmakuHostActive = state.danmakuHostActive,
        isPortraitFullscreen = state.isPortraitFullscreen
    ) && danmakuEnabled && !(state.isInPipMode && pipNoDanmakuEnabled)
    if (keepDanmakuLayer) {
        // Portrait fullscreen owns a separate pager host. Inline/landscape layers keep
        // video-relative geometry, especially authored advanced/BAS coordinates.
        VideoPlayerDanmakuLayerHost(
            bvid = bvid,
            uiState = uiState,
            playerState = playerState,
            danmakuManager = danmakuManager,
            settingsScope = settingsScope,
            isFullscreen = state.isFullscreen,
            isInPipMode = state.isInPipMode,
            observedIsPlaying = observedIsPlaying,
            videoSurfaceView = videoSurfaceView,
            useTextureVideoSurface = useTextureSurface,
            anime4kActive = shouldUseAnime4kPipeline,
            currentAspectRatio = currentAspectRatio,
            videoSizeState = videoSizeState,
            playerContentModifier = playerContentModifier,
            pageBackdropCapture = pageBackdropCapture,
            shouldShowDanmakuLayer = shouldShowDanmakuLayer,
            danmakuRenderWorkActive = danmakuRenderWorkActive,
            hdrPresentation = hdrPresentation,
            danmakuHotBarEnabled = danmakuHotBarEnabled,
            danmakuFontScale = danmakuSettings.fontScale,
            danmakuLineHeight = danmakuSettings.lineHeight,
            danmakuFontWeight = danmakuSettings.fontWeight,
            useFullscreenDanmakuBaseline = useFullscreenDanmakuBaseline,
            advancedDanmakuList = advancedDanmakuList,
            basDanmakuList = basDanmakuList,
            commandState = commandState,
            visibleCommandDanmakuList = visibleCommandDanmakuList,
            measuredBottomControlsHeightPx = measuredBottomControlsHeightPx,
            bottomGestureExclusionHeightDp = bottomGestureExclusionHeightDp,
            isFollowed = state.isFollowed,
            followStatusKnown = state.followStatusKnown,
            likeStatusKnown = state.likeStatusKnown,
            isLiked = state.isLiked,
            isCoined = state.isCoined,
            isFavorited = state.isFavorited,
            isFollowSubmitting = state.isFollowSubmitting,
            isTripleSubmitting = state.isTripleSubmitting,
            isSendingDanmakuComposer = state.isSendingDanmakuComposer,
            likedDanmakuIdsFlow = actions.likedDanmakuIds,
            onLikeDanmakuToggle = actions.onLikeDanmakuToggle,
            onSendSameDanmaku = actions.onSendSameDanmaku,
            onFollow = actions.onFollow,
            onToggleLike = actions.onToggleLike,
            onCoin = actions.onCoin,
            onToggleFavorite = actions.onToggleFavorite,
            onRelatedVideoClick = actions.onRelatedVideoClick,
            showPlayerFeedback = showPlayerFeedback,
        )
    }
}

@Composable
private fun BoxScope.VideoPlayerStartupStatus(
    overlaysAllowed: Boolean,
    playerVisualWorkActive: Boolean,
    startupLoadingCandidate: Boolean,
    manualStartPending: Boolean,
    isBuffering: Boolean,
    mediaSourceFailed: Boolean,
    loadFailed: Boolean,
    contentTopInset: Dp,
    coverLayerZIndex: Float,
    onRetry: (() -> Unit)?,
    onCopyPlaybackReport: () -> Unit,
) {
    val recovery = LocalPlaybackRecoveryUpdate.current
    if (mediaSourceFailed && overlaysAllowed) {
        PlaybackSourceError(
            onRetry = onRetry,
            recoveryMessage = recovery?.takeIf { it.finished }?.message,
            onCopyReport = onCopyPlaybackReport,
            modifier = Modifier.align(Alignment.Center)
                .zIndex(coverLayerZIndex + 1f),
        )
    } else if (startupLoadingCandidate && recovery?.finished != false) {
        com.android.purebilibili.feature.video.ui.overlay.PlayerLoadingIndicator(
            label = if (isBuffering) "正在缓冲" else "正在加载",
            tint = Color.White,
            modifier = Modifier.align(Alignment.Center)
                .zIndex(if (manualStartPending) coverLayerZIndex + 1f else 0f),
        )
    }
    if (!loadFailed && overlaysAllowed && playerVisualWorkActive) {
        var showRecovery by remember(recovery) {
            mutableStateOf(
                recovery != null && (!recovery.finished ||
                    android.os.SystemClock.elapsedRealtime() - recovery.updatedAtMs < 4_000L)
            )
        }
        LaunchedEffect(recovery) {
            if (recovery?.finished == true) {
                delay((recovery.updatedAtMs + 4_000L - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                showRecovery = false
            }
        }
        if (recovery != null && showRecovery) {
            AppSurface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = contentTopInset + 52.dp, start = 12.dp, end = 12.dp)
                    .widthIn(max = 360.dp)
                    .zIndex(coverLayerZIndex + 1f)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                shape = AppShapes.container(ContainerLevel.Card),
            ) {
                AppText(
                    recovery.message,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun VideoPlayerAutoFullscreenEffect(
    player: Player,
    bvid: String,
    uiState: VideoPlaybackUiState,
    isFullscreen: Boolean,
    autoEnterFullscreenEnabled: Boolean,
    autoExitFullscreenEnabled: Boolean,
    autoExitFullscreenMode: com.android.purebilibili.core.store.AutoExitFullscreenMode,
    allowPlaybackStateAutoFullscreen: Boolean,
    playbackCompletionBehavior: com.android.purebilibili.core.store.PlaybackCompletionBehavior,
    onToggleFullscreen: () -> Unit,
) {
    var hasAutoEnteredFullscreen by remember(bvid) { mutableStateOf(false) }
    var previousPlayWhenReady by remember(player, bvid) {
        mutableStateOf(player.playWhenReady)
    }
    val latestIsFullscreen by rememberUpdatedState(isFullscreen)
    val latestOnToggleFullscreen by rememberUpdatedState(onToggleFullscreen)
    val latestPlaybackUiState by rememberUpdatedState(uiState)
    val latestCompletionBehavior by rememberUpdatedState(playbackCompletionBehavior)
    val latestAutoExitFullscreenMode by rememberUpdatedState(autoExitFullscreenMode)
    DisposableEffect(
        player,
        autoEnterFullscreenEnabled,
        autoExitFullscreenEnabled,
        autoExitFullscreenMode,
        allowPlaybackStateAutoFullscreen,
        bvid
    ) {
        fun willContinueToNextAfterEnd(playbackState: Int): Boolean {
            // 只在需要决定是否退出全屏时解析下一集，避免详情更新反复排序合集。
            if (playbackState != Player.STATE_ENDED || !latestIsFullscreen ||
                latestAutoExitFullscreenMode != com.android.purebilibili.core.store.AutoExitFullscreenMode.ALL_PARTS
            ) return false
            val info = (latestPlaybackUiState as? VideoPlaybackUiState.Success)?.info ?: return false
            val pages = info.pages
            val currentIndex = pages.indexOfFirst { it.cid == info.cid }
            val hasNextPage = currentIndex >= 0 && currentIndex < pages.lastIndex
            val hasUgcSeasonNext = !hasNextPage && resolveSeasonWatchTarget(info) != null
            val hasPlaylistNext = com.android.purebilibili.feature.video.player.PlaylistManager
                .isExternalPlaylist.value &&
                com.android.purebilibili.feature.video.player.PlaylistManager.hasNext()
            val behavior = latestCompletionBehavior
            val completionAdvances = behavior !=
                com.android.purebilibili.core.store.PlaybackCompletionBehavior.STOP_AFTER_CURRENT &&
                behavior != com.android.purebilibili.core.store.PlaybackCompletionBehavior.REPEAT_ONE
            return resolveWillContinuePlaybackAfterCurrentItem(
                pageCount = pages.size,
                currentPageIndex = currentIndex,
                hasUgcSeasonNext = hasUgcSeasonNext,
                hasPlaylistNext = hasPlaylistNext,
                completionAdvancesToNext = completionAdvances || hasNextPage || hasUgcSeasonNext,
            )
        }
        previousPlayWhenReady = player.playWhenReady
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (shouldToggleAutoFullscreenForPlaybackEvent(
                        autoEnterFullscreenEnabled = autoEnterFullscreenEnabled,
                        autoExitFullscreenEnabled = autoExitFullscreenEnabled,
                        allowPlaybackStateAutoFullscreen = allowPlaybackStateAutoFullscreen,
                        playbackState = playbackState,
                        playWhenReady = player.playWhenReady,
                        hasAutoEnteredFullscreen = hasAutoEnteredFullscreen,
                        isFullscreen = latestIsFullscreen,
                        previousPlayWhenReady = previousPlayWhenReady,
                        willContinueToNextItem = willContinueToNextAfterEnd(playbackState),
                        autoExitFullscreenMode = latestAutoExitFullscreenMode,
                    )
                ) {
                    if (
                        playbackState == Player.STATE_READY &&
                        player.playWhenReady &&
                        !hasAutoEnteredFullscreen &&
                        !latestIsFullscreen
                    ) {
                        hasAutoEnteredFullscreen = true
                    }
                    latestOnToggleFullscreen()
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                val previousValue = previousPlayWhenReady
                previousPlayWhenReady = playWhenReady
                val playbackState = player.playbackState
                if (shouldToggleAutoFullscreenForPlaybackEvent(
                        autoEnterFullscreenEnabled = autoEnterFullscreenEnabled,
                        autoExitFullscreenEnabled = autoExitFullscreenEnabled,
                        allowPlaybackStateAutoFullscreen = allowPlaybackStateAutoFullscreen,
                        playbackState = playbackState,
                        playWhenReady = playWhenReady,
                        hasAutoEnteredFullscreen = hasAutoEnteredFullscreen,
                        isFullscreen = latestIsFullscreen,
                        previousPlayWhenReady = previousValue,
                        willContinueToNextItem = willContinueToNextAfterEnd(playbackState),
                        autoExitFullscreenMode = latestAutoExitFullscreenMode,
                    )
                ) {
                    hasAutoEnteredFullscreen = true
                    latestOnToggleFullscreen()
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
        }
    }
}

@Composable
private fun rememberVideoHdrPresentationEffect(
    requiresHdrSurface: Boolean,
    controlsVisible: State<Boolean>,
    shouldShowDanmakuLayer: Boolean,
): State<com.android.purebilibili.feature.video.playback.policy.VideoHdrPresentationState> {
    val hdrPresentation = remember(requiresHdrSurface, controlsVisible, shouldShowDanmakuLayer) {
        derivedStateOf(structuralEqualityPolicy()) {
            com.android.purebilibili.feature.video.playback.policy.resolveVideoHdrPresentationState(
                isHdrContent = requiresHdrSurface,
                controlsVisible = requiresHdrSurface && controlsVisible.value,
                danmakuVisible = shouldShowDanmakuLayer,
            )
        }
    }
    val hdrHostActivity = LocalActivity.current
    LaunchedEffect(hdrHostActivity, hdrPresentation) {
        val window = hdrHostActivity?.window ?: return@LaunchedEffect
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            snapshotFlow { hdrPresentation.value.desiredHdrHeadroom }.collect { headroom ->
                window.desiredHdrHeadroom = headroom
            }
        }
    }
    DisposableEffect(hdrHostActivity) {
        onDispose {
            val window = hdrHostActivity?.window
            if (window != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                window.desiredHdrHeadroom = 0f
            }
        }
    }
    return hdrPresentation
}

@Composable
internal fun BoxScope.VideoPlayerFrameCaptureHost(
    bvid: String,
    pendingPostcardHintDraft: com.android.purebilibili.feature.video.postcard.VideoPostcardDraft?,
    onClearPendingHint: () -> Unit,
    onSavePostcardToNote: ((String, String, Long) -> Unit)?,
    showPlayerFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    var activePostcardSheetDraft by remember(bvid) {
        mutableStateOf<com.android.purebilibili.feature.video.postcard.VideoPostcardDraft?>(null)
    }
    var activeFrameOcrDraft by remember(bvid) {
        mutableStateOf<com.android.purebilibili.feature.video.postcard.VideoPostcardDraft?>(null)
    }
    var activeFrameAnnotationDraft by remember(bvid) {
        mutableStateOf<com.android.purebilibili.feature.video.postcard.VideoPostcardDraft?>(null)
    }

    com.android.purebilibili.feature.video.postcard.PostcardCaptureHintPill(
        draft = pendingPostcardHintDraft,
        onOpenPostcard = { draft ->
            onClearPendingHint()
            activePostcardSheetDraft = draft
        },
        onExtractText = { draft ->
            onClearPendingHint()
            activeFrameOcrDraft = draft
        },
        onAnnotateFrame = { draft ->
            onClearPendingHint()
            activeFrameAnnotationDraft = draft
        },
        onShareRawImage = { uri ->
            onClearPendingHint()
            try {
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    clipData = android.content.ClipData.newRawUri("视频截图", uri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(android.content.Intent.createChooser(intent, "分享视频截图"))
            } catch (_: Exception) {
                showPlayerFeedback("无法打开分享，请稍后重试")
            }
        },
        onDismiss = onClearPendingHint,
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(bottom = 58.dp, start = 14.dp),
    )

    activePostcardSheetDraft?.let { postcardDraft ->
        com.android.purebilibili.feature.video.postcard.VideoPostcardSheet(
            draft = postcardDraft,
            onDismiss = { activePostcardSheetDraft = null },
            onSaveToPrivateNote = onSavePostcardToNote,
        )
    }

    activeFrameOcrDraft?.let { ocrDraft ->
        com.android.purebilibili.feature.video.ocr.VideoFrameOcrSheet(
            draft = ocrDraft,
            onDismiss = { activeFrameOcrDraft = null },
            onInsertIntoNote = onSavePostcardToNote,
        )
    }

    activeFrameAnnotationDraft?.let { annotationDraft ->
        com.android.purebilibili.feature.video.annotation.VideoFrameAnnotationSheet(
            draft = annotationDraft,
            onDismiss = { activeFrameAnnotationDraft = null },
            onSaveToPrivateNote = onSavePostcardToNote,
        )
    }
}

private class VideoPlayerDragGestureState {
    val gestureMode = mutableStateOf(VideoGestureMode.None)
    val gesturePercent = mutableFloatStateOf(0f)
    val isGestureVisible = mutableStateOf(false)
    val seekTargetTime = mutableLongStateOf(0L)
    val seekCancelPending = mutableStateOf(false)
    val lastSeekHapticTargetMs = mutableLongStateOf(0L)
    val startPosition = mutableLongStateOf(0L)
    val startVolumeStep = mutableIntStateOf(0)
    val startBrightness = mutableFloatStateOf(0f)
    val totalDragDistanceX = mutableFloatStateOf(0f)
    val totalDragDistanceY = mutableFloatStateOf(0f)
    val swipeToFullscreenHintFraction = mutableFloatStateOf(0f)
    val dragStartX = mutableFloatStateOf(-1f)
}

private class VideoPlayerLongPressGestureState(initialSpeed: Float) {
    val isLongPressing = mutableStateOf(false)
    val effectiveLongPressSpeed = mutableFloatStateOf(initialSpeed)
    val longPressSpeedLocked = mutableStateOf(false)
    val lockedLongPressSpeed = mutableFloatStateOf(1.0f)
    val longPressSpeedStartedAtMs = mutableLongStateOf(0L)
    val longPressSpeedStartX = mutableFloatStateOf(-1f)
    val longPressSpeedStartY = mutableFloatStateOf(-1f)
    val longPressSlideBaseSpeed = mutableFloatStateOf(initialSpeed)
}

private fun Modifier.withPlayerDragGestures(
    currentPlaybackIdentity: String,
    player: Player,
    context: Context,
    audioManager: AudioManager,
    localDensity: Density,
    isInPipMode: Boolean,
    isScreenLockedState: State<Boolean>,
    isFullscreen: Boolean,
    isVerticalVideo: Boolean,
    isPortraitFullscreen: Boolean,
    playerInteractionSettingsState: State<PlayerInteractionSettings>,
    uiLayoutPolicy: VideoPlayerUiLayoutPolicy,
    bottomGestureExclusionHeightDp: Int,
    gestureSeekFallbackDurationMs: Long,
    showControlsState: State<Boolean>,
    dragGestureState: VideoPlayerDragGestureState,
    longPressGestureState: VideoPlayerLongPressGestureState,
    longPressSpeedLockSensitivity: LongPressSpeedLockSensitivityPolicy,
    isMultiTouchActiveState: State<Boolean>,
    sharedSeekSessionState: MutableState<PlaybackSeekSessionState>,
    currentPortraitSwipeDownMinimizeEnabledState: State<Boolean>,
    haptic: HapticFeedback,
    seekSceneHaptic: HapticFeedback,
    danmakuManager: DanmakuManager,
    getActivity: () -> Activity?,
    finishLongPressSpeedGesture: () -> Unit,
    lockLongPressSpeed: () -> Unit,
    latestOnToggleFullscreenState: State<() -> Unit>,
    latestOnBackState: State<() -> Unit>,
): Modifier {
    val isScreenLocked by isScreenLockedState
    var gestureMode by dragGestureState.gestureMode
    var gesturePercent by dragGestureState.gesturePercent
    var isGestureVisible by dragGestureState.isGestureVisible
    var seekTargetTime by dragGestureState.seekTargetTime
    var seekCancelPending by dragGestureState.seekCancelPending
    var lastSeekHapticTargetMs by dragGestureState.lastSeekHapticTargetMs
    var startPosition by dragGestureState.startPosition
    var startVolumeStep by dragGestureState.startVolumeStep
    var startBrightness by dragGestureState.startBrightness
    var totalDragDistanceX by dragGestureState.totalDragDistanceX
    var totalDragDistanceY by dragGestureState.totalDragDistanceY
    var swipeToFullscreenHintFraction by dragGestureState.swipeToFullscreenHintFraction
    var dragStartX by dragGestureState.dragStartX
    val isLongPressing by longPressGestureState.isLongPressing
    val longPressSpeedLocked by longPressGestureState.longPressSpeedLocked
    var sharedSeekSession by sharedSeekSessionState
    val isMultiTouchActive by isMultiTouchActiveState
    val currentPortraitSwipeDownMinimizeEnabled by currentPortraitSwipeDownMinimizeEnabledState
    val latestOnBack by latestOnBackState
    val latestOnToggleFullscreen by latestOnToggleFullscreenState
    val showControls by showControlsState
    val playerInteractionSettings by playerInteractionSettingsState
    val portraitSwipeToFullscreenEnabled = playerInteractionSettings.portraitSwipeToFullscreenEnabled
    val centerSwipeToFullscreenEnabled = playerInteractionSettings.centerSwipeToFullscreenEnabled
    val slideVolumeBrightnessEnabled = playerInteractionSettings.slideVolumeBrightnessEnabled
    val fullscreenSwipeSeekEnabled = playerInteractionSettings.fullscreenSwipeSeekEnabled
    val gestureSensitivity = playerInteractionSettings.gestureSensitivity
    val fullscreenGestureReverse = playerInteractionSettings.fullscreenGestureReverse
    val setSystemBrightnessEnabled = playerInteractionSettings.setSystemBrightnessEnabled
    val longPressSpeedLockEnabled = playerInteractionSettings.longPressSpeedLockEnabled
    return pointerInput(
        currentPlaybackIdentity,
        player,
        isInPipMode,
        isScreenLocked,
        isFullscreen,
        isVerticalVideo,
        portraitSwipeToFullscreenEnabled,
        centerSwipeToFullscreenEnabled,
        slideVolumeBrightnessEnabled,
        fullscreenSwipeSeekEnabled,
        playerInteractionSettings.swipeSeekSeconds,
        gestureSensitivity,
        fullscreenGestureReverse,
        bottomGestureExclusionHeightDp,
        gestureSeekFallbackDurationMs,
        isPortraitFullscreen
    ) {
        if (!shouldEnableInlinePlayerGestures(isPortraitFullscreen)) {
            return@pointerInput
        }
        // A settings/viewport re-key cancels the old pointer coroutine, not necessarily
        // its drag callback. Discard that preview rather than carrying it into a new mode.
        if (gestureMode == VideoGestureMode.Seek) {
            sharedSeekSession = cancelPlaybackSeekInteraction(sharedSeekSession)
            isGestureVisible = false
            seekCancelPending = false
            gestureMode = VideoGestureMode.None
            dragStartX = -1f
        }
        if (!isInPipMode) {
            detectEdgeSafeDragGestures(
                shouldIgnoreStart = { downOffset ->
                    // 边缘防误触检测基于初始落点，避免全屏快速从系统手势边上滑越过排除区
                    val requestedBottomGestureExclusionPx = if (showControls) {
                        // 竖屏全屏的进度条位于底部控制区上方；扩大排除区，
                        // 避免外层“横向滑动快进”与进度条拖动同时响应，导致跨度叠加。
                        val portraitControlsExclusionDp = if (isPortraitFullscreen) {
                            220.dp
                        } else {
                            0.dp
                        }
                        with(localDensity) {
                            maxOf(
                                bottomGestureExclusionHeightDp.dp,
                                portraitControlsExclusionDp
                            ).toPx()
                        }
                    } else {
                        0f
                    }
                    val gestureExclusions = resolveVideoPlayerGestureVerticalExclusions(
                        containerHeightPx = size.height.toFloat(),
                        isFullscreen = isFullscreen,
                        controlsVisible = showControls,
                        requestedBottomControlsExclusionPx = requestedBottomGestureExclusionPx,
                        inlineTopExclusionPx = with(localDensity) { INLINE_PLAYER_TOP_GESTURE_EXCLUSION_DP.dp.toPx() },
                        inlineBottomExclusionPx = with(localDensity) { INLINE_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.dp.toPx() },
                        fullscreenEdgeExclusionPx = with(localDensity) { FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.dp.toPx() },
                        fullscreenBottomExclusionPx = with(localDensity) { FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.dp.toPx() },
                    )
                    shouldIgnoreVideoPlayerDragStart(
                        offsetY = downOffset.y,
                        containerHeightPx = size.height.toFloat(),
                        topGestureExclusionPx = gestureExclusions.topPx,
                        bottomGestureExclusionPx = gestureExclusions.bottomPx
                    ) || shouldIgnoreVideoPlayerHorizontalEdgeDragStart(
                        offsetX = downOffset.x,
                        containerWidthPx = size.width.toFloat(),
                        isFullscreen = isFullscreen,
                        edgeGestureExclusionPx = with(localDensity) { FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.dp.toPx() },
                    )
                },
                onDragStart = { offset ->
                    // 🔒 锁定时禁用拖拽手势
                    if (isScreenLocked) {
                        return@detectEdgeSafeDragGestures
                    }
                    // 长按倍速进行中禁用拖拽：此时竖移在调倍速值。
                    // 仅锁定（手指已松开、倍速固定）不阻断音量/亮度/进度滑动，
                    // 否则锁定 2x 后侧边滑动调音量会完全失效。
                    if (isLongPressing) {
                        return@detectEdgeSafeDragGestures
                    }
                    isGestureVisible = true
                    gestureMode = VideoGestureMode.None
                    dragStartX = offset.x
                    totalDragDistanceY = 0f
                    totalDragDistanceX = 0f

                    startVolumeStep = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    startPosition = resolveGestureSeekStartPositionMs(
                        seekSession = sharedSeekSession,
                        playbackPositionMs = player.currentPosition
                    )
                    seekTargetTime = startPosition
                    seekCancelPending = false

                    val attributes = getActivity()?.window?.attributes
                    val currentWindowBrightness = attributes?.screenBrightness ?: -1f

                    if (currentWindowBrightness < 0) {
                        try {
                            val sysBrightness = Settings.System.getInt(
                                context.contentResolver,
                                Settings.System.SCREEN_BRIGHTNESS
                            )
                            startBrightness = sysBrightness / 255f
                        } catch (e: Exception) {
                            startBrightness = 0.5f
                        }
                    } else {
                        startBrightness = currentWindowBrightness
                    }
                },
                onDragEnd = {
                    val completedGestureMode = gestureMode
                    if (isLongPressing) {
                        finishLongPressSpeedGesture()
                        isGestureVisible = false
                        gestureMode = VideoGestureMode.None
                        dragStartX = -1f
                        sharedSeekSession = resetPlaybackSeekSessionForActivePlayback(
                            state = sharedSeekSession,
                            playbackPositionMs = player.currentPosition
                        )
                        return@detectEdgeSafeDragGestures
                    }
                    if (completedGestureMode == VideoGestureMode.Seek) {
                        val currentPosition = player.currentPosition
                        if (seekCancelPending) {
                            // 手指已拖入「松手取消」逃生口：丢弃本次手势 seek
                            sharedSeekSession = cancelPlaybackSeekInteraction(sharedSeekSession)
                        } else if (shouldCommitGestureSeek(
                                currentPositionMs = currentPosition,
                                targetPositionMs = sharedSeekSession.sliderPositionMs
                            )
                        ) {
                            val commitResult = finishPlaybackSeekInteraction(
                                updatePlaybackSeekInteraction(
                                    state = sharedSeekSession,
                                    positionMs = sharedSeekSession.sliderPositionMs
                                )
                            )
                            sharedSeekSession = commitResult.state
                            seekPlayerFromUserAction(
                                player = player,
                                positionMs = commitResult.committedPositionMs,
                                shouldResumePlaybackOverride = commitResult.shouldResumePlayback
                            )
                            danmakuManager.seekTo(commitResult.committedPositionMs)
                        } else {
                            sharedSeekSession = cancelPlaybackSeekInteraction(sharedSeekSession)
                        }
                    } else if (completedGestureMode == VideoGestureMode.SwipeToFullscreen) {
                        //  阈值判定：上滑超过一定距离触发全屏
                        val swipeThreshold = SwipeToFullscreenDragThresholdDp.toPx()
                        if (
                            shouldTriggerFullscreenBySwipe(
                                isFullscreen = isFullscreen,
                                reverseGesture = fullscreenGestureReverse,
                                totalDragDistanceY = totalDragDistanceY,
                                thresholdPx = swipeThreshold
                            )
                        ) {
                            latestOnToggleFullscreen()
                            // 震动反馈 (可选)
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            com.android.purebilibili.core.util.Logger.d("VideoPlayerSection") {
                                if (isFullscreen) {
                                    "👇 Swipe to exit fullscreen triggered"
                                } else {
                                    "👆 Swipe to fullscreen triggered"
                                }
                            }
                        } else if (
                            shouldTriggerPortraitSwipeDownMinimize(
                                enabled = currentPortraitSwipeDownMinimizeEnabled,
                                isFullscreen = isFullscreen,
                                isPortraitFullscreen = isPortraitFullscreen,
                                isInPipMode = isInPipMode,
                                reverseGesture = fullscreenGestureReverse,
                                totalDragDistanceY = totalDragDistanceY,
                                thresholdPx = PORTRAIT_SWIPE_DOWN_MINIMIZE_THRESHOLD_DP.dp.toPx(),
                            )
                        ) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate)
                            latestOnBack()
                        }
                    }
                    isGestureVisible = false
                    gestureMode = VideoGestureMode.None
                    dragStartX = -1f
                },
                onDragCancel = {
                    if (isLongPressing) {
                        finishLongPressSpeedGesture()
                        isGestureVisible = false
                        gestureMode = VideoGestureMode.None
                        dragStartX = -1f
                        sharedSeekSession = resetPlaybackSeekSessionForActivePlayback(
                            state = sharedSeekSession,
                            playbackPositionMs = player.currentPosition
                        )
                        return@detectEdgeSafeDragGestures
                    }
                    isGestureVisible = false
                    if (gestureMode == VideoGestureMode.Seek) {
                        sharedSeekSession = cancelPlaybackSeekInteraction(sharedSeekSession)
                    }
                    seekCancelPending = false
                    gestureMode = VideoGestureMode.None
                    dragStartX = -1f
                },
                //  [修复点] 使用 dragAmount 而不是 change.positionChange()
                onDrag = { change, dragAmount ->
                    if (shouldConsumeExclusiveLongPressSpeedDrag(
                            isLongPressing = isLongPressing,
                            longPressSpeedLocked = longPressSpeedLocked
                        )
                    ) {
                        if (
                            !shouldEnableLongPressSpeedGesture(
                                isScreenLocked = isScreenLocked,
                                isMultiTouchActive = isMultiTouchActive
                            )
                        ) {
                            change.consume()
                            return@detectEdgeSafeDragGestures
                        }
                        totalDragDistanceY += dragAmount.y
                        val lockZoneHeightPx = longPressSpeedLockSensitivity.lockZoneHeightDp.dp.toPx()
                        val minLockDragDistancePx = longPressSpeedLockSensitivity.minDragDistanceDp.dp.toPx()
                        if (
                            shouldLockLongPressSpeedInTargetZone(
                                longPressSpeedLockEnabled = longPressSpeedLockEnabled,
                                isLongPressing = isLongPressing,
                                alreadyLocked = longPressSpeedLocked,
                                currentPointerY = change.position.y,
                                containerHeightPx = size.height.toFloat(),
                                lockZoneHeightPx = lockZoneHeightPx,
                                accumulatedDragYPx = totalDragDistanceY,
                                minDragDistancePx = minLockDragDistancePx
                            )
                        ) {
                            lockLongPressSpeed()
                        }
                        change.consume()
                        return@detectEdgeSafeDragGestures
                    }
                    // 从排除区域开始的手势不会更新拖动状态。
                    if (!isGestureVisible && gestureMode == VideoGestureMode.None) {
                        return@detectEdgeSafeDragGestures
                    }

                    // [修复] 累积拖动距离，用于更准确的方向判断
                    totalDragDistanceX += dragAmount.x
                    totalDragDistanceY += dragAmount.y

                    // [修复] 等待累积一定距离后再确定手势类型，避免初始噪声导致误判
                    val minDragThreshold = 20.dp.toPx()
                    val totalDrag = kotlin.math.hypot(totalDragDistanceX, totalDragDistanceY)
                    if (gestureMode == VideoGestureMode.None && totalDrag >= minDragThreshold) {
                        // [修复] 使用累积距离判断方向，而非单帧增量
                        if (shouldEngageHorizontalPlayerSeek(totalDragDistanceX, totalDragDistanceY)) {
                            gestureMode = VideoGestureMode.Seek
                            // Lock-in haptic so landscape seek always feels responsive.
                            seekSceneHaptic.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
                            )
                            lastSeekHapticTargetMs = startPosition
                            com.android.purebilibili.core.util.Logger.d("VideoPlayerSection") {
                                "🎯 Gesture: Seek (cumDx=$totalDragDistanceX, cumDy=$totalDragDistanceY)"
                            }
                        } else {
                            // 根据起始 X 坐标判断区域 (左1/3=亮度, 右1/3=音量, 中间1/3=功能区)
                            val width = size.width.toFloat()
                            // 使用 onDragStart 锁定的起点 X，避免拖动中横向偏移导致误触
                            val startX = if (dragStartX >= 0f) dragStartX else change.position.x
                            // 分区边界增加缓冲，避免中间区域在边界附近被误判
                            val boundaryPadding = uiLayoutPolicy.gestureBoundaryPaddingDp.dp.toPx()
                            val leftZoneEnd = (width / 3f - boundaryPadding).coerceAtLeast(0f)
                            val rightZoneStart = (width * 2f / 3f + boundaryPadding).coerceAtMost(width)
                            val isSwipeUp = totalDragDistanceY < 0f

                            gestureMode = resolveVerticalGestureMode(
                                isFullscreen = isFullscreen,
                                isSwipeUp = isSwipeUp,
                                startX = startX,
                                leftZoneEnd = leftZoneEnd,
                                rightZoneStart = rightZoneStart,
                                portraitSwipeToFullscreenEnabled = portraitSwipeToFullscreenEnabled,
                                centerSwipeToFullscreenEnabled = centerSwipeToFullscreenEnabled ||
                                    (currentPortraitSwipeDownMinimizeEnabled && !isFullscreen && !isSwipeUp && !fullscreenGestureReverse),
                                slideVolumeBrightnessEnabled = slideVolumeBrightnessEnabled
                            )

                            // Seed level UI with the starting value as soon as the mode locks in,
                            // so the overlay never opens blank or stuck on a previous gesture percent.
                            when (gestureMode) {
                                VideoGestureMode.Brightness -> {
                                    gesturePercent = startBrightness.coerceIn(0f, 1f)
                                }
                                VideoGestureMode.Volume -> {
                                    val maxVolumeStep = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                    gesturePercent = if (maxVolumeStep > 0) {
                                        startVolumeStep.toFloat() / maxVolumeStep.toFloat()
                                    } else {
                                        0f
                                    }
                                }
                                else -> Unit
                            }

                            // 横屏中间 1/3 的垂直手势直接忽略，避免误触亮度/音量
                            if (isFullscreen && gestureMode == VideoGestureMode.None) {
                                isGestureVisible = false
                                com.android.purebilibili.core.util.Logger.d("VideoPlayerSection") {
                                    "🎯 Gesture ignored in center zone (fullscreen, startX=$startX, width=$width)"
                                }
                                return@detectEdgeSafeDragGestures
                            }

                            com.android.purebilibili.core.util.Logger.d("VideoPlayerSection") {
                                "🎯 Gesture: $gestureMode (startX=$startX, width=$width, isFullscreen=$isFullscreen)"
                            }
                        }
                    }

                    when (gestureMode) {
                        VideoGestureMode.SwipeToFullscreen -> {
                            // 累积 Y 轴距离已在上方处理；这里驱动跟随提示进度。
                            swipeToFullscreenHintFraction = resolveSwipeToFullscreenHintFraction(
                                isFullscreen = isFullscreen,
                                reverseGesture = fullscreenGestureReverse,
                                totalDragDistanceY = totalDragDistanceY,
                                thresholdPx = SwipeToFullscreenDragThresholdDp.toPx()
                            )
                        }
                        VideoGestureMode.Seek -> {
                            if (!sharedSeekSession.isSliderMoving) {
                                sharedSeekSession = startPlaybackSeekInteraction(
                                    state = sharedSeekSession,
                                    player = player,
                                    positionMs = startPosition
                                )
                            }
                            // 距离已在上方累积，直接计算目标位置
                            val duration = resolveGestureSeekableDurationMs(
                                playbackDurationMs = player.duration,
                                fallbackDurationMs = gestureSeekFallbackDurationMs
                            )
                            val seekDelta = resolveHorizontalSeekDeltaMs(
                                totalDragDistanceX = totalDragDistanceX,
                                containerWidthPx = size.width.toFloat(),
                                gestureSensitivity = gestureSensitivity,
                                durationMs = duration,
                                fixedSeekEnabled = playerInteractionSettings.fullscreenSwipeSeekEnabled,
                                fixedSeekSeconds = playerInteractionSettings.swipeSeekSeconds,
                            )
                            if (seekDelta != null) {
                                seekTargetTime = (startPosition + seekDelta).coerceIn(0L, duration)
                                seekCancelPending = isInSeekCancelEscapeZone(
                                    positionX = change.position.x,
                                    positionY = change.position.y,
                                    containerWidthPx = size.width.toFloat(),
                                    containerHeightPx = size.height.toFloat()
                                )
                                if (
                                    shouldTriggerSeekStepHaptic(
                                        previousTargetMs = lastSeekHapticTargetMs,
                                        currentTargetMs = seekTargetTime
                                    )
                                ) {
                                    seekSceneHaptic.performHapticFeedback(
                                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
                                    )
                                    lastSeekHapticTargetMs = seekTargetTime
                                }
                                sharedSeekSession = updatePlaybackSeekInteraction(
                                    state = sharedSeekSession,
                                    positionMs = seekTargetTime
                                )
                            }
                        }
                        VideoGestureMode.Brightness -> {
                            // 距离已在上方累积，使用负值因为上滑是负 Y
                            val screenHeight = context.resources.displayMetrics.heightPixels
                            //  应用灵敏度
                            val deltaPercent = -totalDragDistanceY / screenHeight * gestureSensitivity
                            val newBrightness = (startBrightness + deltaPercent).coerceIn(0f, 1f)

                            //  优化：仅在变化超过阈值时更新（减少 WindowManager 调用）
                            if (kotlin.math.abs(newBrightness - gesturePercent) > 0.02f) {
                                getActivity()?.window?.attributes = getActivity()?.window?.attributes?.apply {
                                    screenBrightness = newBrightness
                                }
                                if (setSystemBrightnessEnabled) {
                                    runCatching {
                                        if (Settings.System.canWrite(context)) {
                                            val value = (newBrightness * 255f).roundToInt().coerceIn(1, 255)
                                            Settings.System.putInt(
                                                context.contentResolver,
                                                Settings.System.SCREEN_BRIGHTNESS,
                                                value
                                            )
                                        }
                                    }
                                }
                                gesturePercent = newBrightness
                            }
                        }
                        VideoGestureMode.Volume -> {
                            val maxVolumeStep = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            val newVolumeStep = resolveSystemStreamVolumeFromGesture(
                                startVolumeStep = startVolumeStep,
                                maxVolumeStep = maxVolumeStep,
                                totalDragDistanceY = totalDragDistanceY,
                                screenHeightPx = context.resources.displayMetrics.heightPixels.toFloat(),
                                gestureSensitivity = gestureSensitivity
                            )
                            audioManager.setStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                newVolumeStep,
                                0
                            )
                            gesturePercent = if (maxVolumeStep > 0) {
                                newVolumeStep.toFloat() / maxVolumeStep.toFloat()
                            } else {
                                0f
                            }
                        }
                        else -> {}
                    }
                }
            )
        }
    }
}

private fun Modifier.withPlayerLongPressSpeedGesture(
    currentPlaybackIdentity: String,
    player: Player,
    isScreenLockedState: State<Boolean>,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    currentAudioQuality: Int,
    longPressSpeed: Float,
    longPressSpeedLockEnabled: Boolean,
    longPressSpeedSlideMode: LongPressSpeedSlideMode,
    longPressSpeedLockSensitivity: LongPressSpeedLockSensitivityPolicy,
    longPressSlideSession: LongPressSlideSpeedSessionState,
    dragGestureState: VideoPlayerDragGestureState,
    longPressGestureState: VideoPlayerLongPressGestureState,
    isMultiTouchActiveState: State<Boolean>,
    haptic: HapticFeedback,
    startLongPressSpeedGesture: (Offset) -> Unit,
    finishLongPressSpeedGesture: () -> Unit,
    unlockLockedLongPressSpeedFromGesture: () -> Unit,
    applyLongPressSpeed: (Float) -> Unit,
    lockLongPressSpeed: () -> Unit,
): Modifier {
    val isScreenLocked by isScreenLockedState
    var totalDragDistanceX by dragGestureState.totalDragDistanceX
    var totalDragDistanceY by dragGestureState.totalDragDistanceY
    val isLongPressing by longPressGestureState.isLongPressing
    var effectiveLongPressSpeed by longPressGestureState.effectiveLongPressSpeed
    val longPressSpeedLocked by longPressGestureState.longPressSpeedLocked
    val longPressSpeedStartedAtMs by longPressGestureState.longPressSpeedStartedAtMs
    val longPressSpeedStartX by longPressGestureState.longPressSpeedStartX
    val longPressSpeedStartY by longPressGestureState.longPressSpeedStartY
    val longPressSlideBaseSpeed by longPressGestureState.longPressSlideBaseSpeed
    val isMultiTouchActive by isMultiTouchActiveState
    val longPressSpeedSlideAdjustEnabled = longPressSpeedSlideMode != LongPressSpeedSlideMode.OFF
    return pointerInput(
        currentPlaybackIdentity,
        player,
        longPressSpeed,
        isScreenLocked,
        currentAudioQuality,
        isFullscreen,
        longPressSpeedLockEnabled,
        longPressSpeedSlideMode,
        isPortraitFullscreen,
    ) {
        if (!shouldEnableInlinePlayerGestures(isPortraitFullscreen)) {
            return@pointerInput
        }
        detectDragGesturesAfterLongPress(
            onDragStart = { startOffset ->
                startLongPressSpeedGesture(startOffset)
            },
            onDragEnd = {
                finishLongPressSpeedGesture()
            },
            onDragCancel = {
                finishLongPressSpeedGesture()
            },
            onDrag = { change, dragAmount ->
                if (
                    !shouldEnableLongPressSpeedGesture(
                        isScreenLocked = isScreenLocked,
                        isMultiTouchActive = isMultiTouchActive
                    )
                ) {
                    change.consume()
                    return@detectDragGesturesAfterLongPress
                }
                totalDragDistanceY += dragAmount.y
                totalDragDistanceX += dragAmount.x
                if (
                    longPressSpeedSlideAdjustEnabled &&
                    isLongPressing &&
                    !longPressSpeedLocked &&
                    kotlin.math.abs(totalDragDistanceX) > kotlin.math.abs(totalDragDistanceY)
                ) {
                    longPressSlideSession.handleHorizontalSlide(
                        mode = longPressSpeedSlideMode,
                        baseSpeed = longPressSlideBaseSpeed,
                        currentSpeed = effectiveLongPressSpeed,
                        accumulatedDragXPx = totalDragDistanceX,
                        deadzonePx = LONG_PRESS_CONTINUOUS_SPEED_DEADZONE_DP.dp.toPx(),
                        continuousStepPx = LONG_PRESS_CONTINUOUS_SPEED_STEP_DP.dp.toPx(),
                        presetStepPx = LONG_PRESS_SLIDE_SPEED_STEP_DP.dp.toPx(),
                        nowMs = android.os.SystemClock.elapsedRealtime(),
                        haptic = haptic,
                        onSpeedChanged = { effectiveLongPressSpeed = it },
                        applySpeed = { speed ->
                            applyLongPressSpeed(speed)
                        },
                    )
                }
                if (!longPressSpeedLockEnabled) {
                    change.consume()
                    return@detectDragGesturesAfterLongPress
                }
                val lockZoneHeightPx = longPressSpeedLockSensitivity.lockZoneHeightDp.dp.toPx()
                val minLockDragDistancePx = longPressSpeedLockSensitivity.minDragDistanceDp.dp.toPx()
                val holdDurationMs = (
                    android.os.SystemClock.elapsedRealtime() - longPressSpeedStartedAtMs
                    ).coerceAtLeast(0L)
                if (
                    shouldUnlockLockedLongPressSpeedFromRightDownDrag(
                        longPressSpeedLocked = longPressSpeedLocked,
                        isLongPressing = isLongPressing,
                        startX = longPressSpeedStartX,
                        startY = longPressSpeedStartY,
                        currentY = change.position.y,
                        containerWidthPx = size.width.toFloat(),
                        holdDurationMs = holdDurationMs,
                        minDownDragPx = minLockDragDistancePx
                    )
                ) {
                    unlockLockedLongPressSpeedFromGesture()
                    change.consume()
                    return@detectDragGesturesAfterLongPress
                }
                if (longPressSpeedLocked) {
                    change.consume()
                    return@detectDragGesturesAfterLongPress
                }
                if (
                    shouldLockLongPressSpeedInTargetZone(
                        longPressSpeedLockEnabled = longPressSpeedLockEnabled,
                        isLongPressing = isLongPressing,
                        alreadyLocked = longPressSpeedLocked,
                        currentPointerY = change.position.y,
                        containerHeightPx = size.height.toFloat(),
                        lockZoneHeightPx = lockZoneHeightPx,
                        accumulatedDragYPx = totalDragDistanceY,
                        minDragDistancePx = minLockDragDistancePx
                    )
                ) {
                    lockLongPressSpeed()
                }
                change.consume()
            }
        )
    }
}

private fun Modifier.withPlayerTapGestures(
    currentPlaybackIdentity: String,
    player: Player,
    context: Context,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    isScreenLockedState: State<Boolean>,
    isPortraitFullscreen: Boolean,
    seekForwardSeconds: Int,
    seekBackwardSeconds: Int,
    doubleTapSeekEnabled: Boolean,
    showControlsState: MutableState<Boolean>,
    danmakuTapEnabledState: State<Boolean>,
    danmakuTapCoordinates: State<LayoutCoordinates?>,
    danmakuManager: DanmakuManager,
    seekFeedbackGenerationState: MutableLongState,
    seekFeedbackTextState: MutableState<String?>,
    seekFeedbackVisibleState: MutableState<Boolean>,
    currentDoubleTapJumpAheadEnabledState: State<Boolean>,
    currentViewPointsState: State<List<ViewPoint>>,
    currentPbpRidgeSamplesState: State<List<PbpRidgeSample>>,
    jumpAheadCandidateState: MutableState<JumpAheadCandidate?>,
    jumpAheadGenerationState: MutableLongState,
    haptic: HapticFeedback,
    seekSceneHaptic: HapticFeedback,
    commitExplicitSeek: (Long) -> Unit,
): Modifier {
    val isScreenLocked by isScreenLockedState
    var seekFeedbackText by seekFeedbackTextState
    var seekFeedbackVisible by seekFeedbackVisibleState
    var seekFeedbackGeneration by seekFeedbackGenerationState
    var jumpAheadCandidate by jumpAheadCandidateState
    var jumpAheadGeneration by jumpAheadGenerationState
    val danmakuTapEnabled by danmakuTapEnabledState
    val currentDoubleTapJumpAheadEnabled by currentDoubleTapJumpAheadEnabledState
    val currentViewPoints by currentViewPointsState
    val currentPbpRidgeSamples by currentPbpRidgeSamplesState
    var showControls by showControlsState
    return pointerInput(
        currentPlaybackIdentity,
        player,
        // Restart the tap stream when the movable player changes presentation.
        isFullscreen,
        isInPipMode,
        seekForwardSeconds,
        seekBackwardSeconds,
        doubleTapSeekEnabled,
        isScreenLocked,
        isPortraitFullscreen,
    ) {
        if (!shouldEnableInlinePlayerGestures(isPortraitFullscreen)) {
            return@pointerInput
        }
        detectPlayerTapGestures(
            doubleTapSlopPx = android.view.ViewConfiguration.get(context).scaledDoubleTapSlop.toFloat(),
            captureSingleTap = { offset ->
                if (!isScreenLocked && danmakuTapEnabled) {
                    danmakuManager.captureTap(danmakuTapCoordinates.value, offset)
                } else null
            },
            onTap = {
                com.android.purebilibili.core.util.Logger.d("VideoInputTrace") {
                    "player_tap fullscreen=$isFullscreen locked=$isScreenLocked controls=$showControls"
                }
                // 🔒 锁定时点击只显示解锁按钮
                if (isScreenLocked) {
                    showControls = !showControls  // 显示/隐藏解锁按钮
                } else {
                    showControls = !showControls
                }
            },
            onDoubleTap = { offset ->
                com.android.purebilibili.core.util.Logger.d("VideoInputTrace") {
                    "player_double_tap fullscreen=$isFullscreen locked=$isScreenLocked " +
                        "playing=${player.isPlaying} playWhenReady=${player.playWhenReady}"
                }
                // 🔒 锁定时禁用双击
                if (isScreenLocked) return@detectPlayerTapGestures
                val screenWidth = size.width.toFloat()
                val relativeX = if (screenWidth > 0f) {
                    offset.x / screenWidth
                } else {
                    0.5f
                }
                when (
                    resolveFullscreenDoubleTapAction(
                        relativeX = relativeX,
                        doubleTapSeekEnabled = doubleTapSeekEnabled,
                        playWhenReady = player.playWhenReady,
                        isPlaying = player.isPlaying,
                        playbackState = player.playbackState
                    )
                ) {
                    FullscreenDoubleTapAction.SeekForward -> {
                        seekSceneHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        val seekMs = seekForwardSeconds * 1000L
                        val newPos = resolveRelativeSeekTargetPosition(
                            currentPositionMs = player.currentPosition,
                            deltaMs = seekMs,
                            durationMs = player.duration
                        )
                        commitExplicitSeek(newPos)
                        val feedback = nextFullscreenSeekFeedbackEvent(
                            previousGeneration = seekFeedbackGeneration,
                            deltaSeconds = seekForwardSeconds
                        )
                        seekFeedbackGeneration = feedback.generation
                        seekFeedbackText = feedback.text
                        seekFeedbackVisible = true
                        if (currentDoubleTapJumpAheadEnabled) {
                            val candidate = com.android.purebilibili.feature.video.ui.overlay
                                .resolveDoubleTapJumpAheadCandidate(
                                    currentPositionMs = newPos,
                                    durationMs = player.duration,
                                    viewPoints = currentViewPoints,
                                    pbpRidgeSamples = currentPbpRidgeSamples,
                                )
                            if (candidate != null) {
                                jumpAheadCandidate = candidate
                                jumpAheadGeneration += 1L
                            }
                        }
                        com.android.purebilibili.core.util.Logger.d("VideoPlayerSection") {
                            "⏩ DoubleTap right: +${seekForwardSeconds}s"
                        }
                    }
                    FullscreenDoubleTapAction.SeekBackward -> {
                        seekSceneHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        val seekMs = seekBackwardSeconds * 1000L
                        val newPos = resolveRelativeSeekTargetPosition(
                            currentPositionMs = player.currentPosition,
                            deltaMs = -seekMs,
                            durationMs = player.duration
                        )
                        commitExplicitSeek(newPos)
                        val feedback = nextFullscreenSeekFeedbackEvent(
                            previousGeneration = seekFeedbackGeneration,
                            deltaSeconds = -seekBackwardSeconds
                        )
                        seekFeedbackGeneration = feedback.generation
                        seekFeedbackText = feedback.text
                        seekFeedbackVisible = true
                        com.android.purebilibili.core.util.Logger.d("VideoPlayerSection") {
                            "⏪ DoubleTap left: -${seekBackwardSeconds}s"
                        }
                    }
                    FullscreenDoubleTapAction.TogglePlayPause -> {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.KeyboardTap)
                        togglePlayerPlaybackFromUserAction(player)
                        com.android.purebilibili.core.util.Logger.d("VideoPlayerSection") {
                            "⏯️ DoubleTap: toggle play/pause"
                        }
                    }
                }
            }
        )
    }
}

private fun Modifier.withPlayerDrawerGesture(
    bvid: String,
    isFullscreen: Boolean,
    fullscreenSwipeUpMoreEnabled: Boolean,
    showControlsState: MutableState<Boolean>,
    isScreenLockedState: State<Boolean>,
    isInPipMode: Boolean,
    hasDrawerVideos: Boolean,
    hasDrawerQueue: Boolean,
    showFullscreenRelatedDrawerState: MutableState<Boolean>,
    haptic: HapticFeedback,
): Modifier {
    val isScreenLocked by isScreenLockedState
    var showControls by showControlsState
    var showFullscreenRelatedDrawer by showFullscreenRelatedDrawerState
    return pointerInput(
        bvid,
        isFullscreen,
        fullscreenSwipeUpMoreEnabled,
        showControlsState,
        isScreenLocked,
        isInPipMode,
        showFullscreenRelatedDrawer,
        hasDrawerVideos,
        hasDrawerQueue,
    ) {
        if (
            !isFullscreen ||
            !fullscreenSwipeUpMoreEnabled ||
            isScreenLocked ||
            isInPipMode ||
            showFullscreenRelatedDrawer ||
            (!hasDrawerVideos && !hasDrawerQueue)
        ) {
            return@pointerInput
        }
        val halfWidthPx = 160.dp.toPx()
        val zoneHeightPx = 64.dp.toPx()
        val triggerDistancePx = 20.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (showControls) return@awaitEachGesture
            val inBottomCenterZone =
                down.position.y >= size.height - zoneHeightPx &&
                kotlin.math.abs(down.position.x - size.width / 2f) <= halfWidthPx
            if (!inBottomCenterZone) return@awaitEachGesture
            var dragX = 0f
            var dragY = 0f
            var lastPosition = down.position
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.size != 1) break
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed || showControls) break
                val delta = change.position - lastPosition
                lastPosition = change.position
                dragX += delta.x
                dragY += delta.y
                if (dragY < -triggerDistancePx && kotlin.math.abs(dragY) > kotlin.math.abs(dragX)) {
                    change.consume()
                    showControls = false
                    showFullscreenRelatedDrawer = true
                    haptic.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
                    )
                    break
                }
            }
        }
    }
}

@Composable
private fun VideoPlayerOutputBindingEffects(
    player: ExoPlayer,
    bvid: String,
    videoOutputRouter: VideoOutputRouter,
    playerViewRef: PlayerView?,
    anime4kSurfaceViewRef: Anime4KGLSurfaceView?,
    anime4kInputSurfaceState: MutableState<Surface?>,
    anime4kDisplayedFirstFrameState: State<Boolean>,
    anime4kPipelineFailedState: MutableState<Boolean>,
    anime4kSurfaceReady: Boolean,
    shouldBindInlinePlayerView: Boolean,
    shouldUseAnime4kPipeline: Boolean,
) {
    var anime4kInputSurface by anime4kInputSurfaceState
    val anime4kDisplayedFirstFrame by anime4kDisplayedFirstFrameState
    var anime4kPipelineFailed by anime4kPipelineFailedState
    com.android.purebilibili.core.ui.performance.VideoSurfaceFrameRateEffect(
        player = player,
        surfaceView = anime4kSurfaceViewRef,
        active = anime4kSurfaceReady && shouldBindInlinePlayerView,
    )
    // In-page collection switches replace the player/router while reusing the same PlayerView.
    // Key the effect by the router so the new player always receives the existing video surface.
    LaunchedEffect(
        videoOutputRouter,
        playerViewRef,
        anime4kInputSurface,
        shouldBindInlinePlayerView,
        shouldUseAnime4kPipeline
    ) {
        videoOutputRouter.update(
            playerView = playerViewRef,
            inputSurface = anime4kInputSurface,
            shouldBindDirectPlayerView = shouldBindInlinePlayerView,
            shouldUseAnime4K = shouldUseAnime4kPipeline
        )
    }
    LaunchedEffect(player, anime4kSurfaceReady, shouldUseAnime4kPipeline) {
        if (!anime4kSurfaceReady || !shouldUseAnime4kPipeline) return@LaunchedEffect
        var playbackIntentStartedAtMs: Long? = null
        while (isActive && shouldUseAnime4kPipeline && !anime4kDisplayedFirstFrame) {
            delay(120L)
            val hasPlaybackIntent = player.playWhenReady && player.mediaItemCount > 0
            if (!hasPlaybackIntent) {
                playbackIntentStartedAtMs = null
                continue
            }
            val nowMs = android.os.SystemClock.elapsedRealtime()
            val startedAtMs = playbackIntentStartedAtMs ?: nowMs.also {
                playbackIntentStartedAtMs = it
            }
            val elapsedMs = nowMs - startedAtMs
            if (
                shouldFallbackAnime4KBeforeFirstFrame(
                    pipelineRequested = shouldUseAnime4kPipeline,
                    inputSurfaceReady = anime4kInputSurface != null,
                    displayedFirstFrame = anime4kDisplayedFirstFrame,
                    playWhenReady = player.playWhenReady,
                    mediaItemCount = player.mediaItemCount,
                    elapsedMs = elapsedMs,
                )
            ) {
                Logger.w(
                    "VideoPlayerSection",
                    "Anime4K first frame timed out after ${ANIME4K_FIRST_FRAME_FALLBACK_TIMEOUT_MS}ms; " +
                        "falling back to direct PlayerView output for bvid=$bvid"
                )
                anime4kPipelineFailed = true
                anime4kInputSurface = null
                break
            }
        }
    }
}

@Composable
private fun VideoPlayerOutputFrameEffects(
    player: Player,
    currentPlaybackIdentity: String,
    playerViewState: State<PlayerView?>,
    anime4kSurfaceReady: Boolean,
    anime4kDisplayedFirstFrameState: State<Boolean>,
    latestAnime4kPipelineRequestedState: State<Boolean>,
    latestAnime4kDisplayedFirstFrameState: State<Boolean>,
    hasCurrentOutputFrameState: MutableState<Boolean>,
    outputHandoffFrameState: MutableState<ImageBitmap?>,
    isFirstFrameRenderedState: MutableState<Boolean>,
    hasStartedSmoothRevealState: MutableState<Boolean>,
    hasRenderedFirstFrameSinceForegroundRecoveryState: MutableState<Boolean>,
    foregroundRecoveryStartedAtMsState: State<Long>,
    coverBootstrapState: VideoPlayerCoverBootstrapState,
    persistedRenderedFirstFrame: Boolean,
) {
    val anime4kDisplayedFirstFrame by anime4kDisplayedFirstFrameState
    val playerViewRef by playerViewState
    val latestAnime4kPipelineRequested by latestAnime4kPipelineRequestedState
    val latestAnime4kDisplayedFirstFrame by latestAnime4kDisplayedFirstFrameState
    var hasCurrentOutputFrame by hasCurrentOutputFrameState
    var outputHandoffFrame by outputHandoffFrameState
    var isFirstFrameRendered by isFirstFrameRenderedState
    var hasStartedSmoothReveal by hasStartedSmoothRevealState
    var hasRenderedFirstFrameSinceForegroundRecovery by hasRenderedFirstFrameSinceForegroundRecoveryState
    val foregroundRecoveryStartedAtMs by foregroundRecoveryStartedAtMsState

    LaunchedEffect(anime4kSurfaceReady, anime4kDisplayedFirstFrame) {
        if (anime4kSurfaceReady && anime4kDisplayedFirstFrame) {
            hasCurrentOutputFrame = true
            isFirstFrameRendered = true
        }
    }

    DisposableEffect(player, currentPlaybackIdentity) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                if (!latestAnime4kPipelineRequested || latestAnime4kDisplayedFirstFrame) {
                    // 已解绑的输出或后台事件不能提前撤掉当前宿主的交接帧。
                    hasCurrentOutputFrame = playerViewRef?.isAttachedToWindow == true
                    isFirstFrameRendered = true
                }
                if (!hasRenderedFirstFrameSinceForegroundRecovery) {
                    hasRenderedFirstFrameSinceForegroundRecovery = true
                    val costMs = (android.os.SystemClock.elapsedRealtime() - foregroundRecoveryStartedAtMs)
                        .coerceAtLeast(0L)
                    Logger.d("VideoPlayerSection") {
                        "✅ Foreground recovery first frame rendered in ${costMs}ms: " +
                            "pos=${player.currentPosition}, buffered=${player.bufferedPosition}"
                    }
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(hasCurrentOutputFrame, outputHandoffFrame) {
        val frame = outputHandoffFrame ?: return@LaunchedEffect
        if (!hasCurrentOutputFrame) return@LaunchedEffect
        // 首帧通知发生在绘制之前，跨过绘制边界后才揭开真实视频。
        withFrameNanos { }
        withFrameNanos { }
        if (hasCurrentOutputFrame && outputHandoffFrame === frame) {
            outputHandoffFrame = null
        }
    }

    // A persisted render event recovers callbacks missed while this section was absent.
    // Reset and bootstrap share one effect so they cannot overwrite each other. In
    // particular, fullscreen frame preservation must survive an empty debug marker.
    LaunchedEffect(
        currentPlaybackIdentity,
        player,
        coverBootstrapState,
        persistedRenderedFirstFrame,
    ) {
        if (coverBootstrapState.isFirstFrameRendered) {
            isFirstFrameRendered = true
        } else if (!persistedRenderedFirstFrame) {
            isFirstFrameRendered = false
            hasStartedSmoothReveal = false
        }
    }
}

private fun Modifier.playerOutputViewport(
    viewportAspectRatio: VideoAspectRatio,
    playerVideoSize: VideoSize,
): Modifier = layout { measurable, constraints ->
    val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
    val resolved = resolveVideoViewportLayout(
        containerWidth = maxW,
        containerHeight = maxH,
        aspectRatio = viewportAspectRatio,
        videoWidth = playerVideoSize.width,
        videoHeight = playerVideoSize.height,
    )
    val targetW = resolved.width.coerceAtLeast(0)
    val targetH = resolved.height.coerceAtLeast(0)
    val placeable = measurable.measure(
        androidx.compose.ui.unit.Constraints.fixed(targetW, targetH)
    )
    layout(targetW, targetH) {
        placeable.placeRelative(0, 0)
    }
}

@Composable
private fun VideoPlayerNativeOutput(
    playerState: VideoPlayerState,
    playerViewState: MutableState<PlayerView?>,
    hasCurrentOutputFrameState: MutableState<Boolean>,
    outputHandoffFrameState: MutableState<ImageBitmap?>,
    measuredPlayerViewportSize: MutableState<IntSize>,
    useTextureSurface: Boolean,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    shouldBindDirectPlayerView: Boolean,
    forceCoverDuringReturnAnimation: Boolean,
    isTransitionActive: State<Boolean>,
    sharedSurfaceVisible: Boolean,
    targetResizeMode: Int,
    keepVideoPlaybackAwakeState: State<Boolean>,
    effectiveSharedSurfaceVisible: Boolean,
    miniPlayerPreviewCoversVideo: Boolean,
    handingOffToMiniPlayer: Boolean,
    anime4kFrameVisible: Boolean,
    keepCoverForManualStart: Boolean,
    modifier: Modifier,
) {
    var playerViewRef by playerViewState
    var hasCurrentOutputFrame by hasCurrentOutputFrameState
    var outputHandoffFrame by outputHandoffFrameState
    AndroidView(
        factory = { ctx ->
            hasCurrentOutputFrame = false
            com.android.purebilibili.core.ui.transition.VideoCardTransitionDiagnostics
                .measureWork(
                    "player_view_create",
                    detail = { "texture=$useTextureSurface fullscreen=$isFullscreen" },
                ) {
                    val layoutRes = if (useTextureSurface) {
                        com.android.purebilibili.R.layout.view_detail_player_texture
                    } else {
                        com.android.purebilibili.R.layout.view_detail_player_surface
                    }
                    (LayoutInflater.from(ctx).inflate(layoutRes, null, false) as PlayerView).apply {
                        // Android 14 下同步 Compose 与 SurfaceView 的尺寸事务，避免分栏进全屏后仍停在旧栏位。
                        setEnableComposeSurfaceSyncWorkaround(true)
                    }
                }
        },
        update = { playerView ->
            // AndroidView 首次挂载也会执行 update。统一在这里交接输出，
            // 在绑定可能立刻派发首帧的小窗播放器前，先注册持久监听。
            playerState.attachPlayerListeners()
            playerViewRef = playerView
            playerView.player = if (shouldBindDirectPlayerView) playerState.player else null
            playerView.setKeepContentOnPlayerReset(
                shouldKeepInlinePlayerContentOnReset(
                    isPortraitFullscreen = isPortraitFullscreen,
                    forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation
                )
            )
            (playerView.videoSurfaceView as? TextureView)?.isOpaque = !isTransitionActive.value && sharedSurfaceVisible
            applyPlayerViewResizeMode(
                playerView = playerView,
                resizeMode = targetResizeMode,
                forceRelayout = false,
            )
            playerView.keepScreenOn = keepVideoPlaybackAwakeState.value
            // Keep the decoder output attached so cancelling the gesture reveals a live frame.
            playerView.alpha = if (effectiveSharedSurfaceVisible) 1f else 0f
            playerView.videoSurfaceView?.alpha = if (miniPlayerPreviewCoversVideo || !effectiveSharedSurfaceVisible) 0f else 1f
            playerView.visibility = if (effectiveSharedSurfaceVisible && !handingOffToMiniPlayer && !anime4kFrameVisible && shouldShowInlinePlayerView(
                    isPortraitFullscreen = isPortraitFullscreen,
                    forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
                    shouldKeepCoverForManualStart = keepCoverForManualStart
                )
            ) {
                View.VISIBLE
            } else {
                View.INVISIBLE
            }
        },
        // 移动到横屏/内联宿主时保留同一 PlayerView 与播放绑定。
        // SDR 在重挂载前保留限尺寸的交接帧，直到实际出画后的绘制边界再撤掉。
        // 不清空播放绑定；HDR 不进行纹理截图或输出面降级。
        onReset = { view ->
            cancelPlayerViewViewportRefresh(view)
            measuredPlayerViewportSize.value = IntSize.Zero
            val texture = view.videoSurfaceView as? TextureView
            if (hasCurrentOutputFrame && texture?.isAvailable == true &&
                texture.width > 0 && texture.height > 0
            ) {
                val ratio = minOf(1f, 640f / maxOf(texture.width, texture.height))
                outputHandoffFrame = try {
                    com.android.purebilibili.core.ui.transition.VideoCardTransitionDiagnostics.measureWork(
                        "output_handoff_readback",
                        detail = { "texture=${texture.width}x${texture.height} ratio=$ratio fullscreen=$isFullscreen" },
                    ) {
                        texture.getBitmap(
                            (texture.width * ratio).roundToInt().coerceAtLeast(1),
                            (texture.height * ratio).roundToInt().coerceAtLeast(1),
                        )?.asImageBitmap()
                    }
                } catch (_: IllegalStateException) {
                    null
                }
            }
            hasCurrentOutputFrame = false
        },
        onRelease = { view ->
            cancelPlayerViewViewportRefresh(view)
            view.player = null
            if (playerViewRef === view) playerViewRef = null
        },
        modifier = modifier,
    )
}

@Composable
private fun VideoPlayerForegroundLifecycleEffect(
    context: Context,
    lifecycleOwner: LifecycleOwner,
    player: Player,
    playerViewRef: PlayerView?,
    videoOutputRouter: VideoOutputRouter,
    danmakuManager: DanmakuManager,
    danmakuHostActive: Boolean,
    isPortraitFullscreen: Boolean,
    isInPipMode: Boolean,
    onRecoveryStarted: (Player, Boolean) -> Unit,
) {
    // Activity 生命周期监听必须只跟随 LifecycleOwner。合集内换片会替换 Player，若把 Player
    // 作为 effect key，重新注册的 observer 会立刻收到当前 ON_RESUME，误触发前台 Surface 恢复。
    val lifecyclePlayer by rememberUpdatedState(player)
    val lifecycleIsPortraitFullscreen by rememberUpdatedState(isPortraitFullscreen)
    val lifecycleIsInPipMode by rememberUpdatedState(isInPipMode)
    val lifecyclePlayerView by rememberUpdatedState(playerViewRef)
    val lifecycleVideoOutputRouter by rememberUpdatedState(videoOutputRouter)
    val lifecycleDanmakuHostActive by rememberUpdatedState(danmakuHostActive)
    val lifecycleDanmakuManager by rememberUpdatedState(danmakuManager)
    val startRecovery by rememberUpdatedState(onRecoveryStarted)
    DisposableEffect(lifecycleOwner) {
        var hasObservedHostPause = false
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    if (!lifecycleDanmakuHostActive) {
                        android.util.Log.d(
                            "VideoPlayerSection",
                            " ON_RESUME: Skip danmaku binding for outgoing detail host"
                        )
                        return@LifecycleEventObserver
                    }
                    android.util.Log.d("VideoPlayerSection", " ON_RESUME: Calibrating danmaku timeline")
                    val player = lifecyclePlayer
                    if (!hasObservedHostPause) {
                        Logger.d("VideoPlayerSection") {
                            "ON_RESUME skipped foreground recovery (initial lifecycle sync)"
                        }
                        return@LifecycleEventObserver
                    }
                    hasObservedHostPause = false
                    if (!shouldBindInlinePlayerViewToPlayer(
                            isPortraitFullscreen = lifecycleIsPortraitFullscreen,
                            hostLifecycleStarted = true,
                            isInPipMode = lifecycleIsInPipMode
                        )
                    ) {
                        return@LifecycleEventObserver
                    }
                    val needsSurfaceRecovery = MiniPlayerManager.getInstance(context)
                        .consumeForegroundSurfaceRecoveryNeed()
                    startRecovery(player, needsSurfaceRecovery)
                    Logger.d("VideoPlayerSection") {
                        "🌅 ON_RESUME recovery start: pos=${player.currentPosition}, buffered=${player.bufferedPosition}, " +
                            "state=${player.playbackState}, playing=${player.isPlaying}, playWhenReady=${player.playWhenReady}, " +
                            "needsSurfaceRecovery=$needsSurfaceRecovery, " +
                            "surface=${lifecyclePlayerView?.videoSurfaceView?.javaClass?.simpleName}"
                    }
                    val shouldRebindSurface = shouldRebindPlayerSurfaceOnForeground(
                        hasPlayerView = lifecyclePlayerView != null,
                        isInPipMode = lifecycleIsInPipMode,
                        videoWidth = player.videoSize.width,
                        videoHeight = player.videoSize.height,
                        needsSurfaceRecovery = needsSurfaceRecovery
                    )
                    if (shouldRebindSurface) {
                        lifecyclePlayerView?.let {
                            lifecycleVideoOutputRouter.rebindDirectSurfaceIfNeeded()
                            Logger.d("VideoPlayerSection") {
                                "🎬 ON_RESUME surface rebind applied"
                            }
                        }
                    } else {
                        Logger.d("VideoPlayerSection") {
                            "🌅 ON_RESUME skipped surface rebind (short-background light mode)"
                        }
                    }
                    if (shouldKickPlaybackAfterSurfaceRecovery(
                            playWhenReady = player.playWhenReady,
                            isPlaying = player.isPlaying,
                            playbackState = player.playbackState,
                            hasPlaybackResumeIntent = true
                        )
                    ) {
                        player.play()
                        Logger.d("VideoPlayerSection") {
                            "▶️ ON_RESUME kicked playback after surface recovery"
                        }
                    }
                    lifecycleDanmakuManager.recoverAfterForeground(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        playWhenReady = player.playWhenReady,
                        playbackState = player.playbackState,
                        preserveTimeline = !needsSurfaceRecovery
                    )
                }
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
                    hasObservedHostPause = true
                }
                androidx.lifecycle.Lifecycle.Event.ON_DESTROY -> Unit
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}

@Composable
private fun VideoPlayerDanmakuLoadingEffects(
    bvid: String,
    uiState: VideoPlaybackUiState,
    player: Player,
    danmakuManager: DanmakuManager,
    loadedDanmakuSettings: DanmakuSettings?,
    danmakuEnabled: Boolean,
    danmakuHostActive: Boolean,
    hostLifecycleStarted: Boolean,
    isPortraitFullscreen: Boolean,
) {
    //  当视频/开关状态变化时更新弹幕加载策略
    val cid = (uiState as? VideoPlaybackUiState.Success)?.info?.cid ?: 0L
    val aid = (uiState as? VideoPlaybackUiState.Success)?.info?.aid ?: 0L
    val danmakuDurationHintMs = player.duration.takeIf { it > 0 } ?: 0L
    val danmakuLoadPolicy = remember(cid, danmakuEnabled) {
        resolveVideoPlayerDanmakuLoadPolicy(
            cid = cid,
            danmakuEnabled = danmakuEnabled,
            durationHintMs = danmakuDurationHintMs
        )
    }
    //  直接加载弹幕，不再等待 duration；仓库层会回退到 metadata/fallback 段数。
    val runDanmakuHostEffects = shouldRunVideoPlayerDanmakuHostEffects(
        danmakuHostActive = danmakuHostActive,
        hostLifecycleStarted = hostLifecycleStarted,
        isPortraitFullscreen = isPortraitFullscreen,
    )
    LaunchedEffect(danmakuManager, loadedDanmakuSettings, runDanmakuHostEffects) {
        if (runDanmakuHostEffects && loadedDanmakuSettings != null) {
            danmakuManager.updateSettings(settings = loadedDanmakuSettings)
        }
    }
    val danmakuSettingsLoaded = loadedDanmakuSettings != null
    LaunchedEffect(danmakuManager, cid, aid, danmakuEnabled, danmakuSettingsLoaded, runDanmakuHostEffects) {
        // 相关推荐 push 会让新旧详情页在转场期间同时处于 STARTED。旧页不得再次
        // Enable/load 同一播放身份的 Session，否则会取消新 cid 请求或把新数据同步到旧播放器。
        if (!runDanmakuHostEffects || !danmakuSettingsLoaded) return@LaunchedEffect
        when (
            resolveVideoPlayerDanmakuEngineSyncAction(
                danmakuEnabled = danmakuEnabled,
                cid = cid
            )
        ) {
            VideoPlayerDanmakuEngineSyncAction.Enable -> {
                danmakuManager.isEnabled = true
            }
            VideoPlayerDanmakuEngineSyncAction.DisableAndClear -> {
                danmakuManager.isEnabled = false
                danmakuManager.clear()
            }
            VideoPlayerDanmakuEngineSyncAction.KeepCurrent -> Unit
        }
        if (!shouldLoadDanmakuForForegroundHost(
                hostLifecycleStarted = hostLifecycleStarted,
                shouldLoadImmediately = danmakuLoadPolicy.shouldLoadImmediately
            )
        ) {
            return@LaunchedEffect
        }

        // 相关推荐/同页切集时新播放器可能尚未就绪（duration=0），
        // 若立刻按 0 加载会降级到 fallback 导致弹幕为空。
        // 等待 duration 就绪后按完整分段加载；超时则按当前可用值加载。
        var durationHintMs = danmakuLoadPolicy.durationHintMs
        if (durationHintMs <= 0L && cid > 0L && danmakuEnabled) {
            var attempts = 0
            while (attempts < DANMAKU_DURATION_WAIT_ATTEMPTS) {
                val currentDuration = player.duration
                if (currentDuration > 0L) {
                    durationHintMs = currentDuration
                    break
                }
                attempts += 1
                delay(DANMAKU_DURATION_WAIT_INTERVAL_MS)
            }
        }

        android.util.Log.d(
            "VideoPlayerSection",
            "🎯 Loading danmaku for cid=$cid, aid=$aid, durationHint=${durationHintMs}ms"
        )
        danmakuManager.loadDanmaku(cid, aid, durationHintMs, bvid)
    }
}

@Composable
private fun VideoPlayerStartupChromeEffect(
    player: Player,
    showControlsState: MutableState<Boolean>,
    hasAutoHiddenControlsForCurrentVideo: MutableState<Boolean>,
    isFirstFrameRendered: () -> Boolean,
    forceCoverDuringReturnAnimation: Boolean,
    observedIsPlaying: Boolean,
    seekSliderMoving: () -> Boolean,
    suppressTransientOverlaysForTransition: Boolean,
) {
    LaunchedEffect(
        showControlsState,
        hasAutoHiddenControlsForCurrentVideo.value,
        isFirstFrameRendered(),
        forceCoverDuringReturnAnimation,
        observedIsPlaying,
        seekSliderMoving(),
        suppressTransientOverlaysForTransition,
    ) {
        if (suppressTransientOverlaysForTransition || hasAutoHiddenControlsForCurrentVideo.value) return@LaunchedEffect
        snapshotFlow {
            shouldAutoHidePlayerChromeOnPlaybackStart(
                showControls = showControlsState.value,
                hasAutoHiddenForCurrentVideo = hasAutoHiddenControlsForCurrentVideo.value,
                isPlaying = player.isPlaying,
                isFirstFrameRendered = isFirstFrameRendered(),
                forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
                isSeekScrubbing = seekSliderMoving(),
            )
        }.first { it }
        showControlsState.value = false
        hasAutoHiddenControlsForCurrentVideo.value = true
    }
}

@Composable
private fun BoxScope.VideoPlayerLongPressSpeedFeedback(
    isLongPressing: Boolean,
    isInPipMode: Boolean,
    longPressSpeedLocked: Boolean,
    longPressSpeedHintDismissed: Boolean,
    longPressSpeedHintHidden: Boolean,
    longPressSlideSession: LongPressSlideSpeedSessionState,
    effectiveLongPressSpeed: () -> Float,
    longPressSpeedHintScale: Float,
    longPressSpeedHintAlpha: Float,
    longPressSpeedHintCloseEnabled: Boolean,
    gestureMotionSpec: VideoGestureMotionSpec,
    longPressSpeedSlideMode: LongPressSpeedSlideMode,
    onDismiss: () -> Unit,
    contentTopInset: Dp,
) {
    val longPressHintActive = shouldShowLongPressSpeedFeedback(
        isLongPressing = isLongPressing,
        isPlaybackSurfaceActive = !isInPipMode,
        hintDismissed = longPressSpeedHintDismissed,
        hintHidden = longPressSpeedHintHidden,
    )
    val manualSpeedHintActive = !longPressHintActive &&
        !isLongPressing &&
        !longPressSpeedHintHidden &&
        !isInPipMode &&
        longPressSlideSession.manualFeedbackVisible
    PlayerLongPressSpeedHint(
        visible = longPressHintActive || manualSpeedHintActive,
        longPressSpeedLocked = longPressSpeedLocked && !manualSpeedHintActive,
        effectiveLongPressSpeed = if (manualSpeedHintActive) {
            longPressSlideSession.manualFeedbackSpeed
        } else {
            effectiveLongPressSpeed()
        },
        longPressSpeedHintScale = longPressSpeedHintScale,
        longPressSpeedHintAlpha = longPressSpeedHintAlpha,
        longPressSpeedHintCloseEnabled = longPressSpeedHintCloseEnabled,
        gestureMotionSpec = gestureMotionSpec,
        onDismiss = onDismiss,
        isManualSwitchFeedback = manualSpeedHintActive,
        slideMode = longPressSpeedSlideMode,
        isSlidingSpeed = longPressSlideSession.isSlidingSpeed,
        // 非沉浸状态栏下继续按系统 inset 避让，沿用原有各材质与窗口布局。
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(
                top = contentTopInset
                    .coerceAtLeast(WindowInsets.statusBars.asPaddingValues().calculateTopPadding()) +
                    16.dp
            ),
    )
}

@Composable
private fun BoxScope.VideoPlayerGestureFeedback(
    tabletopMediaModifier: Modifier,
    tabletopPlayback: Boolean,
    showSeekPreview: Boolean,
    showLevelIndicator: Boolean,
    videoshotData: VideoshotData?,
    player: Player,
    isPortraitFullscreen: Boolean,
    seekTargetTime: () -> Long,
    startPosition: () -> Long,
    compact: Boolean,
    gestureMode: VideoGestureMode,
    gesturePercent: () -> Float,
    pageBackdropCapture: PlayerPageBackdropCapture,
    pageGlassSupported: Boolean,
) {
    val viewportModifier = if (tabletopPlayback) tabletopMediaModifier else Modifier
    Box(modifier = viewportModifier.matchParentSize().zIndex(120f)) {
        PlayerSeekPreview(
            visible = showSeekPreview,
            videoshotData = videoshotData,
            player = player,
            isPortraitFullscreen = isPortraitFullscreen,
            seekTargetTime = seekTargetTime,
            startPosition = startPosition,
            modifier = Modifier.align(Alignment.Center),
        )
        // 悬停态锚定上半屏媒体区，避免居中提示压在折痕上。
        VideoPlayerGestureLevelFeedback(
            visible = showLevelIndicator,
            compact = compact,
            gestureMode = gestureMode,
            gesturePercent = gesturePercent,
            pageBackdropCapture = pageBackdropCapture,
            pageGlassSupported = pageGlassSupported,
        )
    }
}

@Composable
private fun BoxScope.VideoPlayerGestureLevelFeedback(
    visible: Boolean,
    compact: Boolean,
    gestureMode: VideoGestureMode,
    gesturePercent: () -> Float,
    pageBackdropCapture: PlayerPageBackdropCapture,
    pageGlassSupported: Boolean,
) {
    GestureLevelOverlayHost(
        visible = visible,
        compact = compact,
        mode = gestureMode,
        percent = gesturePercent(),
        glassBackdrop = pageBackdropCapture.readyBackdrop,
        glassEnabled = pageGlassSupported,
    )
}

@Composable
private fun BoxScope.VideoPlayerSwipeToFullscreenFeedback(
    gestureMode: VideoGestureMode,
    swipeToFullscreenHintFraction: () -> Float,
    isFullscreen: Boolean,
) {
    // 上滑/下滑进入全屏的拖动跟随反馈；手势结束(mode 复位)即隐藏。
    val swipeFraction = if (gestureMode == VideoGestureMode.SwipeToFullscreen) {
        swipeToFullscreenHintFraction()
    } else {
        0f
    }
    SwipeToFullscreenHint(
        visible = swipeFraction > 0.01f,
        progressProvider = { swipeFraction },
        isFullscreen = isFullscreen,
    )
}

@Composable
private fun BoxScope.VideoPlayerResumeAndSeekFeedbackOverlays(
    bvid: String,
    uiState: VideoPlaybackUiState,
    player: androidx.media3.common.Player,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    isAudioOnly: Boolean,
    isScreenLocked: Boolean,
    danmakuHostActive: Boolean,
    forceCoverOnly: Boolean,
    liveBackPreview: Boolean,
    suppressTransientOverlaysForTransition: Boolean,
    showControls: Boolean,
    isGestureVisible: Boolean,
    landscapeCommentPanelVisible: Boolean,
    danmakuComposerVisible: Boolean,
    gestureMode: VideoGestureMode,
    swipeToFullscreenHintFraction: () -> Float,
    shouldShowSeekIndicator: Boolean,
    seekCancelPending: Boolean,
    seekFeedbackGeneration: Long,
    seekFeedbackVisible: Boolean,
    seekFeedbackText: String?,
    gestureMotionSpec: VideoGestureMotionSpec,
    uiLayoutPolicy: VideoPlayerUiLayoutPolicy,
    onJumpToLastPlayedPart: () -> Unit,
    onDismissPartResumeNotice: () -> Unit,
    resolveNextWatch: () -> com.android.purebilibili.feature.video.playback.next.NextWatchSuggestion?,
    playNextWatch: (com.android.purebilibili.feature.video.playback.next.NextWatchSuggestion) -> Boolean,
    onHideSeekFeedback: () -> Unit,
) {
    // 「上次看到第 N P」提示：点击跳转，左滑移除；画中画/封面态/锁定时不展示。
    val partResumeNotice = (uiState as? VideoPlaybackUiState.Success)?.partResumeNotice
    if (partResumeNotice != null && !isInPipMode && !isScreenLocked &&
        !forceCoverOnly && !liveBackPreview
    ) {
        PartResumeNoticeChip(
            notice = partResumeNotice,
            onJump = onJumpToLastPlayedPart,
            onDismiss = onDismissPartResumeNotice,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 44.dp)
                .zIndex(118f),
        )
    }

    NextWatchOverlay(
        player = player,
        mediaKey = "$bvid:${(uiState as? VideoPlaybackUiState.Success)?.info?.cid}",
        eligible = uiState is VideoPlaybackUiState.Success && danmakuHostActive && !isInPipMode && !isAudioOnly && !isScreenLocked &&
            !forceCoverOnly && !liveBackPreview && !suppressTransientOverlaysForTransition &&
            !showControls && !isGestureVisible && !landscapeCommentPanelVisible && !danmakuComposerVisible,
        resolve = resolveNextWatch,
        play = playNextWatch,
        fallbackFromCountdown = false,
    )

    VideoPlayerSwipeToFullscreenFeedback(
        gestureMode = gestureMode,
        swipeToFullscreenHintFraction = swipeToFullscreenHintFraction,
        isFullscreen = isFullscreen,
    )

    VideoPlayerFirstFullscreenGestureHint(
        isFullscreen = isFullscreen,
        isInPipMode = isInPipMode,
        isGestureVisible = isGestureVisible,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(top = 56.dp, start = 16.dp, end = 16.dp)
            .zIndex(122f),
    )

    PlayerSeekCancelHint(
        visible = shouldShowSeekIndicator && seekCancelPending,
        gestureMotionSpec = gestureMotionSpec,
        modifier = Modifier
            .align(Alignment.Center)
            .padding(top = uiLayoutPolicy.seekCancelHintOffsetDp.dp)
            .zIndex(121f),
    )

    //  [新增] 双击跳转视觉反馈 (±Ns 提示)
    LaunchedEffect(seekFeedbackGeneration) {
        if (seekFeedbackGeneration > 0L) {
            kotlinx.coroutines.delay(800)
            onHideSeekFeedback()
        }
    }

    PlayerSeekFeedback(
        visible = seekFeedbackVisible && !isInPipMode,
        seekFeedbackText = seekFeedbackText,
        uiLayoutPolicy = uiLayoutPolicy,
        modifier = Modifier.align(Alignment.Center),
    )
}

@Composable
private fun ReportVideoDetailEntryFrame(entryCover: VideoDetailEntryCover?, frameVisible: Boolean) {
    LaunchedEffect(entryCover, frameVisible) {
        if (frameVisible) entryCover?.onPlayerFrameVisible()
    }
}

@Composable
private fun Modifier.reportVideoDetailEntryCoverDraw(
    entryCover: VideoDetailEntryCover?,
    coverVisible: () -> Boolean,
): Modifier {
    if (entryCover == null || entryCover.playerMediaReady) return this
    val view = LocalView.current
    return drawWithContent {
        drawContent()
        if (size.width > 0f && size.height > 0f && coverVisible()) {
            entryCover.onPlayerCoverDrawn(view)
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun VideoPlayerCoverLayer(
    coverVisibility: MutableTransitionState<Boolean>,
    disableCoverFadeAnimation: Boolean,
    coverMotionSpec: VideoPlayerCoverMotionSpec,
    coverLayerZIndex: Float,
    videoSharedTransitionVisualSpec: VideoSharedTransitionVisualSpec,
    preserveSourceCardCornerDuringSharedReturn: Boolean,
    coverOverlaySharedBoundsEnabled: Boolean,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    bvid: String,
    forcedReturnCoverSharedElementSourceRoute: String?,
    coverOverlaySharedTransitionMotionSpec: VideoSharedTransitionMotionSpec,
    playerContentModifier: Modifier,
    pageGlassSupported: Boolean,
    pageBackdropCapture: PlayerPageBackdropCapture,
    coverFillsViewport: Boolean,
    entryPresentationSpec: VideoPlayerEntryPresentationSpec,
    manualStartAvailable: Boolean,
    playFromManualStartCover: () -> Unit,
    currentCoverUrl: String,
    useStationaryListCover: Boolean,
    stationaryListKey: String,
    stationaryListCoverDecodeWidthPx: Int,
    stationaryListCoverDecodeHeightPx: Int,
    openingCoverPainter: Painter?,
    entryCover: VideoDetailEntryCover?,
    statusBarBackdrop: InlineVideoStatusBarState?,
    manualStartPlayButtonLayoutSpec: ManualStartPlayButtonLayoutSpec,
    manualStartPlayIcon: Painter,
) {
    AnimatedVisibility(
        visibleState = coverVisibility,
        enter = if (disableCoverFadeAnimation) {
            EnterTransition.None
        } else {
            fadeIn(animationSpec = tween(coverMotionSpec.enterFadeDurationMillis))
        },
        exit = if (disableCoverFadeAnimation) {
            ExitTransition.None
        } else {
            fadeOut(animationSpec = tween(coverMotionSpec.exitFadeDurationMillis))
        },
        modifier = Modifier.zIndex(coverLayerZIndex)
    ) {
        val coverCardShape = RoundedCornerShape(
            resolveVideoPlayerCoverCornerDp(
                sourceCornerDp = videoSharedTransitionVisualSpec.sourceCornerDp,
                playerCornerDp = videoSharedTransitionVisualSpec.targetCornerDp,
                preserveSourceCardCornerDuringSharedReturn =
                    preserveSourceCardCornerDuringSharedReturn,
            ).dp
        )
        val sharedCoverOverlayModifier = if (coverOverlaySharedBoundsEnabled) {
            with(requireNotNull(sharedTransitionScope)) {
                Modifier.sharedBounds(
                    sharedContentState = rememberSharedContentState(
                        key = com.android.purebilibili.core.ui.transition.videoCoverSharedElementKey(
                            bvid,
                            sourceRoute = forcedReturnCoverSharedElementSourceRoute
                        )
                    ),
                    animatedVisibilityScope = requireNotNull(animatedVisibilityScope),
                    boundsTransform = { initialBounds, targetBounds ->
                        videoSharedElementBoundsTransformSpec(
                            motion = coverOverlaySharedTransitionMotionSpec,
                            initialBounds = initialBounds,
                            targetBounds = targetBounds
                        )
                    },
                    resizeMode = com.android.purebilibili.core.ui.transition
                        .resolveVideoCardSharedBoundsResizeMode(),
                    clipInOverlayDuringTransition = OverlayClip(coverCardShape)
                )
            }
        } else {
            Modifier
        }

        Box(
            modifier = playerContentModifier
                .then(if (pageGlassSupported) pageBackdropCapture.coverModifier else Modifier),
        ) {
            val coverContainerModifier = if (coverFillsViewport) {
                sharedCoverOverlayModifier
                    .matchParentSize()
                    .background(Color.Black)
            } else {
                sharedCoverOverlayModifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .aspectRatio(VIDEO_SHARED_COVER_ASPECT_RATIO)
                    .clip(coverCardShape)
                    .background(Color.Black)
            }
            Box(
                modifier = coverContainerModifier
                    .clickable(
                        enabled = entryPresentationSpec.enableManualStartCoverOverlay && manualStartAvailable,
                    ) {
                        playFromManualStartCover()
                    }
            ) {
                val coverContentScale = when (entryPresentationSpec.coverContentScaleMode) {
                    VideoPlayerCoverContentScaleMode.Crop -> ContentScale.Crop
                    VideoPlayerCoverContentScaleMode.Fit -> ContentScale.Fit
                }
                val coverRequest = if (currentCoverUrl.isNotEmpty()) {
                    val sharedCoverCacheKey = if (useStationaryListCover) {
                        stationaryListKey
                    } else {
                        resolveVideoSharedCoverCacheKey(bvid)
                    }
                    val decodeW = stationaryListCoverDecodeWidthPx
                    val decodeH = stationaryListCoverDecodeHeightPx
                    val context = LocalContext.current
                    remember(context, currentCoverUrl, sharedCoverCacheKey, useStationaryListCover, decodeW, decodeH) {
                        coil3.request.ImageRequest.Builder(context)
                            .data(currentCoverUrl)
                            .apply {
                                if (useStationaryListCover) {
                                    homeCoverDecodePolicy()
                                    if (decodeW > 0 && decodeH > 0) size(decodeW, decodeH)
                                }
                            }
                            .placeholderMemoryCacheKey(sharedCoverCacheKey)
                            .memoryCacheKey(sharedCoverCacheKey)
                            .diskCacheKey(sharedCoverCacheKey)
                            .suppressGlobalImagePlaceholder()
                            .crossfade(false)
                            .build()
                    }
                } else null
                val coverDecoded = remember(coverRequest) { mutableStateOf(false) }
                val coverUnderlay = entryCover?.painter ?: entryCover?.previewPainter ?: openingCoverPainter
                var openingCoverNeedsBlend by remember(coverRequest) { mutableStateOf(false) }
                val openingCoverAlpha = if (coverRequest != null && coverUnderlay != null) {
                    val reduceMotion = rememberSystemReduceMotion() ||
                        !com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
                    animateFloatAsState(
                        targetValue = if (coverDecoded.value) 1f else 0f,
                        animationSpec = if (openingCoverNeedsBlend && !reduceMotion) {
                            continuityTween(coverMotionSpec.enterFadeDurationMillis)
                        } else snap(),
                        label = "openingCoverImageBlend",
                    )
                } else null
                // 两种起播方式都保留已显示的封面，直到新图片接管其像素。
                if (coverUnderlay != null) {
                    androidx.compose.foundation.Image(
                        painter = coverUnderlay,
                        contentDescription = null,
                        contentScale = if (coverUnderlay === openingCoverPainter) ContentScale.Crop else coverContentScale,
                        colorFilter = if (coverUnderlay === openingCoverPainter) null else rememberContentImageDimFilter(),
                        alignment = Alignment.Center,
                        modifier = Modifier.matchParentSize().graphicsLayer {
                            alpha = if (openingCoverAlpha == null || !coverDecoded.value ||
                                openingCoverAlpha.value < 1f
                            ) 1f else 0f
                        }.reportVideoDetailEntryCoverDraw(entryCover) {
                            openingCoverAlpha == null || !coverDecoded.value || openingCoverAlpha.value < 1f
                        },
                    )
                }
                if (coverRequest != null) {
                    PageAwareAsyncImage(
                        colorFilter = rememberContentImageDimFilter(),
                        model = coverRequest,
                        contentDescription = null,
                        contentScale = coverContentScale,
                        onSuccess = { success ->
                            openingCoverNeedsBlend = !useStationaryListCover ||
                                success.result.dataSource != coil3.decode.DataSource.MEMORY_CACHE
                            coverDecoded.value = true
                            if (statusBarBackdrop != null) {
                                val bitmap = (success.result.image as? BitmapImage)?.bitmap
                                if (bitmap != null && success.result.request.data == currentCoverUrl) {
                                    statusBarBackdrop.coverImage.value = InlineStatusBarImage(bitmap.asImageBitmap())
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize().then(
                            if (openingCoverAlpha != null) Modifier.graphicsLayer { alpha = openingCoverAlpha.value }
                            else Modifier,
                        ).reportVideoDetailEntryCoverDraw(entryCover) {
                            coverDecoded.value && (openingCoverAlpha?.value ?: 1f) >= 1f
                        },
                    )
                }

                if (entryPresentationSpec.showManualStartPlayButton && manualStartAvailable) {
                    if (manualStartPlayButtonLayoutSpec.showCoverScrim) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.18f))
                        )
                    }
                    AppIconButton(
                        onClick = playFromManualStartCover,
                        modifier = Modifier
                            .align(
                                when (manualStartPlayButtonLayoutSpec.anchor) {
                                    ManualStartPlayButtonAnchor.Center -> Alignment.Center
                                    ManualStartPlayButtonAnchor.CenterEnd -> Alignment.CenterEnd
                                    ManualStartPlayButtonAnchor.BottomEnd -> Alignment.BottomEnd
                                }
                            )
                            .padding(
                                end = manualStartPlayButtonLayoutSpec.endPaddingDp.dp,
                                bottom = if (manualStartPlayButtonLayoutSpec.anchor == ManualStartPlayButtonAnchor.BottomEnd) {
                                    10.dp
                                } else {
                                    0.dp
                                }
                            )
                            .size(
                                width = manualStartPlayButtonLayoutSpec.iconWidthDp.dp,
                                height = manualStartPlayButtonLayoutSpec.iconHeightDp.dp
                            ),
                    ) {
                        AppIcon(
                            painter = manualStartPlayIcon,
                            contentDescription = "播放视频",
                            tint = AppContentColors.accent(),
                            modifier = Modifier.size(60.dp),
                        )
                    }
                }
            }
        }
    }
}
