// 文件路径: feature/video/VideoPlayerSection.kt
package com.android.purebilibili.feature.video.ui.section

import com.android.purebilibili.feature.video.playback.next.PlaybackSwitchKind

import com.android.purebilibili.feature.video.screen.LocalInlinePlayerCovered

import kotlinx.coroutines.flow.SharedFlow
import com.android.purebilibili.feature.video.viewmodel.PlaybackEndResult
import kotlinx.coroutines.flow.collect
import com.android.purebilibili.feature.video.VideoDetailEntryCover
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionVisualSpec
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.foundation.layout.BoxScope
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
import com.android.purebilibili.feature.video.ui.gesture.SwipeSwitchEpisodeHint
import com.android.purebilibili.feature.video.ui.gesture.SwipeSwitchEpisodePreviewSheet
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
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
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
import com.android.purebilibili.feature.video.ui.gesture.detectPlayerSpeedHold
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
import com.android.purebilibili.core.ui.shouldKeepPlayerDanmakuWorkForReturn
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
import com.android.purebilibili.feature.video.screen.LocalLargeScreenInWindowFullscreenMotion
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
import com.android.purebilibili.feature.video.player.playerKeyboardFocusTarget
import com.android.purebilibili.feature.video.player.rememberPlayerKeyboardFocusHandle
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
internal fun VideoPlayerOverlayHost(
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
    val subtitleOwner = uiState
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
    val subtitlePollingIdentity = remember(subtitleOwner.info.bvid, subtitleOwner.info.cid) {
        com.android.purebilibili.feature.video.subtitle.resolveSubtitlePositionPollingIdentity(
            bvid = subtitleOwner.info.bvid,
            cid = subtitleOwner.info.cid,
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
        LocalPlayerFeedbackCapture provides remember { PlayerPageBackdropCapture() },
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
        playerInViewport && !LocalInlinePlayerCovered.current
    val uiState = state.uiState
    val isFullscreen = state.isFullscreen
    val isInPipMode = state.isInPipMode
    val contentTopInset = state.contentTopInset
    val transitionEnabled = state.transitionEnabled
    val danmakuHostActive = state.danmakuHostActive
    val suppressTransientOverlaysForTransition = state.suppressTransientOverlaysForTransition
    val endDrawerRequestKey = state.endDrawerRequestKey
    val landscapeCommentPanelVisible = state.landscapeCommentPanelVisible
    val landscapeCommentPanelOnLeft = state.landscapeCommentPanelOnLeft
    val danmakuComposerVisible = state.danmakuComposerVisible
    val bvid = state.bvid
    val coverUrl = state.coverUrl
    val stationaryListCoverUrl = state.stationaryListCoverUrl
    val stationaryListCoverCacheKey = state.stationaryListCoverCacheKey
    val stationaryListCoverDecodeWidthPx = state.stationaryListCoverDecodeWidthPx
    val stationaryListCoverDecodeHeightPx = state.stationaryListCoverDecodeHeightPx
    val sharedElementBvid = state.sharedElementBvid
    val isAudioOnly = state.isAudioOnly
    val viewPoints = state.viewPoints
    val pbpProgressData = state.pbpProgressData
    val isVerticalVideo = state.isVerticalVideo
    val isPortraitFullscreen = state.isPortraitFullscreen
    val viewportWidthDpOverride = state.viewportWidthDpOverride
    val currentAudioQuality = state.currentAudioQuality
    val relatedVideos = state.relatedVideos
    val detailRelatedVisibility = com.android.purebilibili.feature.video.screen.rememberDetailRelatedVisibility()
    val fullscreenDrawerVideos = fullscreenDrawerRelatedVideos(
        showRelatedPreference = detailRelatedVisibility == com.android.purebilibili.feature.video.screen.DetailRelatedVisibility.VISIBLE,
        videos = relatedVideos,
    )
    val likeStatusKnown = state.likeStatusKnown
    val forceCoverOnly = state.forceCoverOnly
    val preserveCurrentFrameOnFullscreenChange = state.preserveCurrentFrameOnFullscreenChange
    val liveBackPreview = state.liveBackPreview
    // 在详情页挂载时选定输出。手指按下、松开和取消均不改变 PlayerView 的 key。
    val freeDragDestination = com.android.purebilibili.navigation3.LocalVideoFreeDragRegionState.current != null
    val isPlayerSurfaceReady = state.isPlayerSurfaceReady
    val predictiveBackCancelRecoveryGeneration = state.predictiveBackCancelRecoveryGeneration
    val allowLivePlayerSharedElement = state.allowLivePlayerSharedElement
    val sourceRouteForSharedElement = state.sourceRouteForSharedElement
    val preserveSourceCardCornerDuringSharedReturn =
        state.preserveSourceCardCornerDuringSharedReturn
    val subtitleDisplayModePreferenceOverride = state.subtitleDisplayModePreferenceOverride
    val onToggleFullscreen = actions.onToggleFullscreen
    val onBack = actions.onBack
    val onReloadVideo = actions.onReloadVideo
    val onUserSeek = actions.onUserSeek
    val onPlaybackSpeedChange = actions.onPlaybackSpeedChange
    val onToggleLike = actions.onToggleLike
    val onCoin = actions.onCoin
    val onToggleFavorite = actions.onToggleFavorite
    val onTriple = actions.onTriple
    val onPageSelect = actions.onPageSelect
    val onSubtitleDisplayModePreferenceOverrideChange =
        actions.onSubtitleDisplayModePreferenceOverrideChange
    val context = LocalContext.current
    val miniPlayerManagerForOverlay = remember(context) { MiniPlayerManager.getInstance(context) }
    val pendingPostcardHintDraftState = remember(bvid) {
        mutableStateOf<com.android.purebilibili.feature.video.postcard.VideoPostcardDraft?>(null)
    }
    var pendingPostcardHintDraft by pendingPostcardHintDraftState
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
    val anime4kRuntime = rememberVideoPlayerAnime4kRuntime(
        context = context,
        bvid = bvid,
        player = playerState.player,
        anime4kPluginInfo = anime4kPluginInfo,
        anime4kConfig = anime4kConfig,
        videoInputFormat = videoInputFormat,
        isInPipMode = isInPipMode,
        isAudioOnly = isAudioOnly,
        lifecycleState = lifecycleState,
        hostLifecycleStarted = hostLifecycleStarted,
    )
    val anime4kGlesAvailable = anime4kRuntime.glesAvailable
    val anime4kPipelineFailedState = anime4kRuntime.pipelineFailedState
    var anime4kPipelineFailed by anime4kPipelineFailedState
    val anime4kInputSurfaceState = anime4kRuntime.inputSurfaceState
    var anime4kInputSurface by anime4kInputSurfaceState
    val anime4kDisplayedFirstFrameState = anime4kRuntime.displayedFirstFrameState
    var anime4kDisplayedFirstFrame by anime4kDisplayedFirstFrameState
    var anime4kSurfaceViewRef by anime4kRuntime.surfaceViewRefState
    var videoEnhancementSessionOverride by anime4kRuntime.sessionOverrideState
    val videoEnhancementEnabled = anime4kRuntime.videoEnhancementEnabled
    val shouldUseAnime4kPipeline = anime4kRuntime.shouldUsePipeline
    val anime4kBypassReason = anime4kRuntime.bypassReason
    val latestAnime4kPipelineRequestedState = anime4kRuntime.latestPipelineRequestedState
    val latestFullscreenForOrientationRestore by rememberUpdatedState(isFullscreen)
    val latestAnime4kDisplayedFirstFrameState = anime4kRuntime.latestDisplayedFirstFrameState
    val videoOutputRouter = anime4kRuntime.videoOutputRouter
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
    val playerInteractionSettingsState = rememberSectionInteractionSettings(context, lifecycleOwner)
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
    val fullscreenSwipeEpisodeContextState = rememberFullscreenSwipeEpisodeContextState(
        context = context,
        uiState = uiState,
        collectionSwipeSwitchEnabled = playerInteractionSettings.collectionSwipeSwitchEnabled,
        onPageSelect = { index ->
            actions.onPageStep?.invoke(index, PlaybackSwitchKind.Gesture) ?: onPageSelect(index)
        },
        onRelatedVideoClick = actions.onRelatedVideoClick,
    )
    val currentDoubleTapJumpAheadEnabledState = rememberUpdatedState(doubleTapJumpAheadEnabled)
    val currentViewPointsState = rememberUpdatedState(viewPoints)
    val currentPbpRidgeSamplesState = rememberUpdatedState(pbpRidgeSamples)
    val allowPlaybackStateAutoFullscreen = configuration.screenWidthDp > 0 && !isInPipMode && !isAudioOnly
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
    val longPressSpeedHintStyle = playerInteractionSettings.longPressSpeedHintStyle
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
    val longPressSpeedHintDismissedState = remember(bvid) { mutableStateOf(false) }
    var longPressSpeedHintDismissed by longPressSpeedHintDismissedState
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
    val transientUiState = rememberVideoPlayerTransientUiState(
        context = context,
        player = playerState.player,
        bvid = bvid,
        relatedVideos = relatedVideos,
        detailRelatedVisibility = detailRelatedVisibility,
        endScreenNextCountdownEnabled = endScreenNextCountdownEnabled,
        isInPipMode = isInPipMode,
        playerPlaybackWorkAllowed = playerPlaybackWorkAllowed,
        lifecycleOwner = lifecycleOwner,
        playbackMinimumLifecycle = playbackMinimumLifecycle,
        isFullscreen = isFullscreen,
        hiResCompatHintShownPersisted = hiResCompatHintShownPersisted,
    )
    val jumpAheadCandidateState = transientUiState.jumpAheadCandidateState
    var jumpAheadCandidate by jumpAheadCandidateState
    val jumpAheadGenerationState = transientUiState.jumpAheadGenerationState
    var jumpAheadGeneration by jumpAheadGenerationState
    val showFullscreenRelatedDrawerState = transientUiState.showFullscreenRelatedDrawerState
    var showFullscreenRelatedDrawer by showFullscreenRelatedDrawerState
    var endScreenCountdownDismissed by transientUiState.endScreenCountdownDismissedState
    var endScreenCountdownSeconds by transientUiState.endScreenCountdownSecondsState
    var zoomSnapHintText by transientUiState.zoomSnapHintTextState
    var zoomSnapHintGeneration by transientUiState.zoomSnapHintGenerationState
    val fullscreenDrawerQueue = transientUiState.fullscreenDrawerQueue
    val queuedNextItem = transientUiState.queuedNextItem
    val endScreenNextVideo = transientUiState.endScreenNextVideo
    val longPressSpeedLockSensitivity = transientUiState.longPressSpeedLockSensitivity
    val isMultiTouchActiveState = transientUiState.isMultiTouchActiveState
    var isMultiTouchActive by isMultiTouchActiveState
    var twoFingerSpeedFeedbackVisible by transientUiState.twoFingerSpeedFeedbackVisibleState
    var twoFingerSpeedFeedbackRevision by transientUiState.twoFingerSpeedFeedbackRevisionState
    var twoFingerFeedbackSpeed by transientUiState.twoFingerFeedbackSpeedState
    var hasShownHiResCompatHintLocally by transientUiState.hasShownHiResCompatHintLocallyState
    val hasShownHiResCompatHint = transientUiState.hasShownHiResCompatHint
    var hasShownLongPressSpeedLockHintLocally by transientUiState.hasShownLongPressSpeedLockHintLocallyState
    var showLongPressSpeedLockHint by transientUiState.showLongPressSpeedLockHintState
    var longPressSpeedLockHintGeneration by transientUiState.longPressSpeedLockHintGenerationState

    //  [新增] 缓冲状态监听
    val playbackObservationState = rememberVideoPlayerPlaybackObservationState(
        player = playerState.player,
        bvid = bvid,
        uiState = uiState,
        isFullscreen = isFullscreen,
        longPressSpeedLocked = longPressSpeedLocked,
        lockedLongPressSpeed = lockedLongPressSpeed,
        isLongPressing = isLongPressing,
        currentAudioQuality = currentAudioQuality,
        onPlaybackSpeedChange = onPlaybackSpeedChange,
        autoEnterFullscreenEnabled = autoEnterFullscreenEnabled,
        autoExitFullscreenMode = autoExitFullscreenMode,
        allowPlaybackStateAutoFullscreen = allowPlaybackStateAutoFullscreen,
        playbackEnds = actions.playbackEnds,
        onToggleFullscreen = onToggleFullscreen,
    )
    var isBuffering by playbackObservationState.isBufferingState
    var bufferingStartedAtMs by playbackObservationState.bufferingStartedAtMsState
    var foregroundRecoveryGeneration by playbackObservationState.foregroundRecoveryGenerationState
    val foregroundRecoveryStartedAtMsState = playbackObservationState.foregroundRecoveryStartedAtMsState
    var foregroundRecoveryStartedAtMs by foregroundRecoveryStartedAtMsState
    var foregroundRecoveryStartPositionMs by playbackObservationState.foregroundRecoveryStartPositionMsState
    var foregroundRecoveryNeedsSurface by playbackObservationState.foregroundRecoveryNeedsSurfaceState
    val hasRenderedFirstFrameSinceForegroundRecoveryState = playbackObservationState.hasRenderedFirstFrameSinceForegroundRecoveryState
    var hasRenderedFirstFrameSinceForegroundRecovery by hasRenderedFirstFrameSinceForegroundRecoveryState
    var observedPlaybackSpeed by playbackObservationState.observedPlaybackSpeedState
    var observedPlayWhenReady by playbackObservationState.observedPlayWhenReadyState
    var observedIsPlaying by playbackObservationState.observedIsPlayingState
    val keepVideoPlaybackAwakeState = playbackObservationState.keepVideoPlaybackAwakeState
    val effectiveKeepVideoPlaybackAwakeState = remember(
        keepVideoPlaybackAwakeState,
        state.keepScreenOnEnabled,
        isAudioOnly,
    ) {
        derivedStateOf {
            state.keepScreenOnEnabled && !isAudioOnly && keepVideoPlaybackAwakeState.value
        }
    }
    var keepVideoPlaybackAwake by keepVideoPlaybackAwakeState
    val latestOnToggleFullscreenState = playbackObservationState.latestOnToggleFullscreenState
    val latestOnPortraitFullscreenState = rememberUpdatedState(actions.onPortraitFullscreen)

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
    val measuredBottomControlsHeightPxState = remember(bvid) { mutableIntStateOf(0) }
    var measuredBottomControlsHeightPx by measuredBottomControlsHeightPxState
    val persistentChapterBarHeightPxState = remember(bvid) { mutableIntStateOf(0) }
    var persistentChapterBarHeightPx by persistentChapterBarHeightPxState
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
    VideoPlayerScreenLockEffects(
        context = context,
        isFullscreen = isFullscreen,
        isInPipMode = isInPipMode,
        isPortraitFullscreen = isPortraitFullscreen,
        isScreenLocked = isScreenLocked,
        showControlsState = showControlsState,
        latestFullscreenForOrientationRestoreProvider = { latestFullscreenForOrientationRestore },
        onClearScreenLock = { isScreenLocked = false },
        onDismissFullscreenRelatedDrawer = { showFullscreenRelatedDrawer = false },
    )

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
    val currentAspectRatioState = remember(aspectRatioSession) {
        mutableStateOf(
            resolveSafeVideoAspectRatio(
                preferred = sessionAspectRatio ?: fixedFullscreenAspectRatio.toVideoAspectRatio(),
                isVerticalVideo = isVerticalVideo
            )
        )
    }
    var currentAspectRatio by currentAspectRatioState

    //  [新增] 视频翻转状态
    val isFlippedHorizontalState = remember { mutableStateOf(false) }
    var isFlippedHorizontal by isFlippedHorizontalState
    val isFlippedVerticalState = remember { mutableStateOf(false) }
    var isFlippedVertical by isFlippedVerticalState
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
    LaunchedEffect(currentPlaybackIdentity, isFullscreen, isInPipMode, uiState is VideoPlaybackUiState.Error) {
        val leave = !isFullscreen || isInPipMode
        if (!leave && dragGestureState.swipeEpisodeCommitted.value && state.switchKind == PlaybackSwitchKind.Gesture &&
            uiState !is VideoPlaybackUiState.Error
        ) {
            // 同页切换可能在松手的下一帧就进入 Loading。让已提交的预览滑到终点再交接。
            val generation = dragGestureState.swipeEpisodeCommitGeneration
            snapshotFlow { dragGestureState.swipeEpisodeDragOffsetY.isRunning }.first { !it }
            if (generation != dragGestureState.swipeEpisodeCommitGeneration) return@LaunchedEffect
        }
        if (dragGestureState.swipeEpisodeCommitted.value ||
            (leave && (dragGestureState.swipeEpisodeDragOffsetY.value != 0f ||
                dragGestureState.swipeEpisodeActiveTarget.value != null))
        ) {
            dragGestureState.swipeEpisodeCommitJob?.cancel()
            dragGestureState.swipeEpisodeCommitJob = null
            dragGestureState.swipeEpisodeCommitGeneration += 1L
            dragGestureState.swipeEpisodeCommitted.value = false
            dragGestureState.swipeEpisodeActiveTarget.value = null
            dragGestureState.swipeEpisodeDragOffsetY.snapTo(0f)
        }
    }
    // 记录手势起点 X（用于锁定分区，避免拖动过程横向漂移导致误判）
    var dragStartX by dragGestureState.dragStartX

    val latestSuppressTransientOverlays = rememberUpdatedState(suppressTransientOverlaysForTransition)
    val latestGestureVisible = rememberUpdatedState(isGestureVisible)
    VideoPlayerSeekProgressAndRecoveryEffects(
        player = playerState.player,
        bvid = bvid,
        currentSeekSessionCid = currentSeekSessionCid,
        lifecycleOwner = lifecycleOwner,
        playerPlaybackWorkAllowed = playerPlaybackWorkAllowed,
        playbackMinimumLifecycle = playbackMinimumLifecycle,
        showControlsState = showControlsState,
        sharedSeekSessionState = sharedSeekSessionState,
        pendingSeekPosition = pendingSeekPosition,
        latestSuppressTransientOverlays = latestSuppressTransientOverlays,
        latestGestureVisible = latestGestureVisible,
    )

    fun getActivity(): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> context.baseContext as? Activity
        else -> null
    }

    //  [新增] 缩放和平移状态
    val zoomController = rememberVideoPlayerZoomController(
        currentAspectRatio = currentAspectRatio,
        isFullscreen = isFullscreen,
        isPortraitFullscreen = isPortraitFullscreen,
    )
    var scale by zoomController.scaleState
    var panX by zoomController.panXState
    var panY by zoomController.panYState
    fun cancelZoomSettle() = zoomController.cancelSettle()
    fun animateZoomTo(targetScale: Float, targetPanX: Float, targetPanY: Float) =
        zoomController.animateTo(targetScale, targetPanX, targetPanY)

    LaunchedEffect(fixedFullscreenAspectRatio, isVerticalVideo, sessionAspectRatio, aspectRatioSession) {
        currentAspectRatio = resolveSafeVideoAspectRatio(
            preferred = sessionAspectRatio ?: fixedFullscreenAspectRatio.toVideoAspectRatio(),
            isVerticalVideo = isVerticalVideo
        )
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

    // 路线 A：播放器一镜到底由 SettingsSharedContainerTransition 确定性图层容器唯一接管，
    // 不再在热路径订阅空置的 SharedTransitionScope / AnimatedVisibilityScope。
    val sharedTransitionScope: SharedTransitionScope? = null
    val animatedVisibilityScope: AnimatedVisibilityScope? = null
    val hapticsAndDrawerState = rememberVideoPlayerHapticsAndDrawerState(
        player = playerState.player,
        uiState = uiState,
        bvid = bvid,
        currentSeekSessionCid = currentSeekSessionCid,
        currentPlaybackIdentity = currentPlaybackIdentity,
        currentAspectRatio = currentAspectRatio,
        isFullscreen = isFullscreen,
        isPortraitFullscreen = isPortraitFullscreen,
        isInPipMode = isInPipMode,
        danmakuHostActive = danmakuHostActive,
        suppressTransientOverlaysForTransition = suppressTransientOverlaysForTransition,
        forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
        liquidGlassLayoutEnabled = liquidGlassLayoutEnabled,
        endDrawerRequestKey = endDrawerRequestKey,
        configuration = configuration,
        landscapeCommentPanelVisible = landscapeCommentPanelVisible,
        localDensity = localDensity,
        isScrubbingProvider = { sharedSeekSession.isSliderMoving },
        onPostcardDraft = { pendingPostcardHintDraft = it },
        onHideControls = { showControls = false },
    )
    val haptic = hapticsAndDrawerState.haptic
    val seekSceneHaptic = hapticsAndDrawerState.seekSceneHaptic
    val seekAdaptiveTickHaptic = hapticsAndDrawerState.seekAdaptiveTickHaptic
    val playerRichHaptic = hapticsAndDrawerState.playerRichHaptic
    val lockHaptic = hapticsAndDrawerState.lockHaptic
    val danmakuManager = hapticsAndDrawerState.danmakuManager
    val captureScreenshot = hapticsAndDrawerState.captureScreenshot
    val abLoopController = hapticsAndDrawerState.abLoopController
    val danmakuTapCoordinates = hapticsAndDrawerState.danmakuTapCoordinates
    val danmakuTapEnabledState = hapticsAndDrawerState.danmakuTapEnabledState
    val overlayDrawerHazeState = hapticsAndDrawerState.overlayDrawerHazeState
    var showDanmakuPoolSheet by hapticsAndDrawerState.showDanmakuPoolSheetState
    var showEndDrawer by hapticsAndDrawerState.showEndDrawerState
    val endDrawerCloseProgress = hapticsAndDrawerState.endDrawerCloseProgress
    var endDrawerInitialTab by hapticsAndDrawerState.endDrawerInitialTabState
    val endDrawerReservedWidthDp = hapticsAndDrawerState.endDrawerReservedWidthDp
    val panelViewport = hapticsAndDrawerState.panelViewport
    var playerRightInWindow by hapticsAndDrawerState.playerRightInWindowState
    val panelAvoidanceEnabled = hapticsAndDrawerState.panelAvoidanceEnabled
    val endDrawerReservedWidthProvider = hapticsAndDrawerState.endDrawerReservedWidthProvider
    val landscapeCommentReservedWidthDp = hapticsAndDrawerState.landscapeCommentReservedWidthDp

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
        startVideoPlayerLongPressSpeedGesture(
            context = context,
            player = playerState.player,
            settingsScope = settingsScope,
            haptic = haptic,
            isScreenLocked = isScreenLocked,
            isMultiTouchActive = isMultiTouchActive,
            longPressSpeed = longPressSpeed,
            currentAudioQuality = currentAudioQuality,
            longPressSpeedLockEnabled = longPressSpeedLockEnabled,
            playerInteractionSettings = playerInteractionSettings,
            hasShownLongPressSpeedLockHintLocally = hasShownLongPressSpeedLockHintLocally,
            onMarkLongPressSpeedLockHintShown = {
                hasShownLongPressSpeedLockHintLocally = true
                showLongPressSpeedLockHint = true
                longPressSpeedLockHintGeneration += 1
            },
            hasShownHiResCompatHint = hasShownHiResCompatHint,
            onMarkHiResCompatHintShown = { hasShownHiResCompatHintLocally = true },
            showPlayerFeedback = showPlayerFeedback,
            longPressGestureState = longPressGestureState,
            longPressSlideSession = longPressSlideSession,
            dragGestureState = dragGestureState,
            sharedSeekSessionState = sharedSeekSessionState,
            originalPlaybackParametersProvider = { originalPlaybackParameters },
            onOriginalPlaybackParametersChange = { originalPlaybackParameters = it },
            onLongPressSpeedHintDismissedChange = { longPressSpeedHintDismissed = it },
            onLongPressSpeedFeedbackVisibleChange = { longPressSpeedFeedbackVisible = it },
            startOffset = startOffset,
        )
    }

    fun unlockLockedLongPressSpeedFromGesture() {
        unlockVideoPlayerLongPressSpeed(
            player = playerState.player,
            haptic = haptic,
            longPressGestureState = longPressGestureState,
            longPressSlideSession = longPressSlideSession,
            dragGestureState = dragGestureState,
            originalPlaybackParameters = originalPlaybackParameters,
            currentLongPressSpeedLockFeedbackEnabled = currentLongPressSpeedLockFeedbackEnabled,
            showPlayerFeedback = showPlayerFeedback,
            onLongPressSpeedFeedbackVisibleChange = { longPressSpeedFeedbackVisible = it },
        )
    }

    fun finishLongPressSpeedGesture(gestureEnded: Boolean) {
        finishVideoPlayerLongPressSpeedGesture(
            player = playerState.player,
            longPressGestureState = longPressGestureState,
            longPressSlideSession = longPressSlideSession,
            dragGestureState = dragGestureState,
            sharedSeekSessionState = sharedSeekSessionState,
            originalPlaybackParameters = originalPlaybackParameters,
            onLongPressSpeedFeedbackVisibleChange = { longPressSpeedFeedbackVisible = it },
            gestureEnded = gestureEnded,
        )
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

    // 换集/换片后收口侧栏与手势中间态，避免全屏遮罩、锁速状态或 multi-touch 标志卡住。
    LaunchedEffect(currentPlaybackIdentity) {
        showEndDrawer = false
        isScreenLocked = false
        isMultiTouchActive = false
        twoFingerSpeedFeedbackVisible = false
        gestureMode = VideoGestureMode.None
        isGestureVisible = false
        swipeToFullscreenHintFraction = 0f
        cancelZoomSettle()
        scale = 1f
        panX = 0f
        panY = 0f
        zoomSnapHintText = null
        if (isLongPressing) {
            longPressSpeedLocked = false
            finishLongPressSpeedGesture(gestureEnded = true)
        } else if (longPressSpeedLocked) {
            longPressSpeedLocked = false
            longPressSpeedFeedbackVisible = false
            longPressSlideSession.onLongPressEnd(restoredSpeed = playerState.player.playbackParameters.speed)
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

    val recordOverlayDrawerHaze = isFullscreen ||
        showEndDrawer ||
        twoFingerSpeedFeedbackVisible ||
        playerInsightMode != com.android.purebilibili.core.store.player.PlayerSettingsStore.PlayerInsightMode.OFF ||
        uiState is VideoPlaybackUiState.Error

    var rootModifier = Modifier
        .fillMaxSize()
        // Inline control docks may draw beyond the player viewport while being dragged.
        .then(if (isFullscreen) Modifier.clipToBounds() else Modifier)
        .background(Color.Black)
        .then(if (recordOverlayDrawerHaze) Modifier.hazeSourceCompat(overlayDrawerHazeState) else Modifier)
    rootModifier = rememberVideoPlayerKeyboardModifier(
        rootModifier = rootModifier,
        context = context,
        playerState = playerState,
        danmakuManager = danmakuManager,
        audioManager = audioManager,
        settingsScope = settingsScope,
        uiState = uiState,
        isFullscreen = isFullscreen,
        isScreenLocked = isScreenLocked,
        isInPipMode = isInPipMode,
        isPortraitFullscreen = isPortraitFullscreen,
        playerVisualWorkActive = playerVisualWorkActive,
        suppressTransientOverlaysForTransition = suppressTransientOverlaysForTransition,
        danmakuComposerVisible = danmakuComposerVisible,
        landscapeCommentPanelVisible = landscapeCommentPanelVisible,
        showEndDrawer = showEndDrawer,
        showFullscreenRelatedDrawer = showFullscreenRelatedDrawer,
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
    val hasActiveSidePanelOrComposer = danmakuComposerVisible ||
        landscapeCommentPanelVisible ||
        showEndDrawer ||
        showFullscreenRelatedDrawer
    val desktopPointerState = rememberVideoPlayerDesktopPointerState()
    rootModifier = rootModifier.withVideoPlayerDesktopPointerInteractions(
        pointerState = desktopPointerState,
        playerState = playerState,
        danmakuManager = danmakuManager,
        audioManager = audioManager,
        isFullscreen = isFullscreen,
        isScreenLocked = isScreenLocked,
        isInPipMode = isInPipMode,
        controlsVisible = showControls,
        hasActiveSidePanelOrComposer = hasActiveSidePanelOrComposer,
        onShowControls = { showControls = true },
    )
    val adaptiveInfo = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current
    var playerTopInWindowPx by remember { mutableIntStateOf(0) }
    var playerHostSizePx by remember { mutableStateOf(IntSize.Zero) }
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
    val pageBackdropCapture = checkNotNull(LocalPlayerFeedbackCapture.current)
    val transitionAdaptiveInfo = LocalVideoTransitionAdaptiveInfo.current
    val sharedElementResult = rememberVideoPlayerRootSharedElementResult(
        rootModifier = rootModifier,
        bvid = bvid,
        sharedElementBvid = sharedElementBvid,
        sourceRouteForSharedElement = sourceRouteForSharedElement,
        transitionEnabled = transitionEnabled,
        allowLivePlayerSharedElement = allowLivePlayerSharedElement,
        forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
        navigationHdrSurfaceRequired = navigationHdrSurfaceRequired,
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        transitionAdaptiveInfo = transitionAdaptiveInfo,
    )
    rootModifier = sharedElementResult.rootModifier
    val livePlayerSharedTransitionMotionSpec = sharedElementResult.motionSpec
    val resolvedSharedElementBvid = sharedElementResult.resolvedSharedElementBvid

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
                val hostSize = IntSize(bounds.width.roundToInt(), bounds.height.roundToInt())
                if (hostSize != playerHostSizePx) {
                    playerHostSizePx = hostSize
                }
                val rootBounds = it.findRootCoordinates().boundsInWindow()
                playerInViewport = it.isAttached && bounds.width > 0f && bounds.height > 0f && bounds.overlaps(rootBounds)
                playerRightInWindow = it.boundsInWindow().right.roundToInt()
            }
            .videoInputDiagnostics("player") {
                "fullscreen=$isFullscreen portraitFs=$isPortraitFullscreen pip=$isInPipMode " +
                    "locked=$isScreenLocked controls=$showControls playing=${playerState.player.isPlaying} " +
                    "playWhenReady=${playerState.player.playWhenReady} playbackState=${playerState.player.playbackState}"
            }
            .withVideoPlayerSectionGestures(
                context = context,
                bvid = bvid,
                currentPlaybackIdentity = currentPlaybackIdentity,
                player = playerState.player,
                audioManager = audioManager,
                localDensity = localDensity,
                isFullscreen = isFullscreen,
                isInPipMode = isInPipMode,
                isScreenLocked = isScreenLocked,
                isMultiTouchBlockedByPanel = hasActiveSidePanelOrComposer,
                isScreenLockedState = isScreenLockedState,
                isVerticalVideo = isVerticalVideo,
                currentIsVerticalVideoProvider = { currentIsVerticalVideo },
                isPortraitFullscreen = isPortraitFullscreen,
                twoFingerSpeedMode = twoFingerSpeedMode,
                playbackSpeedOptions = playbackSpeedOptions,
                currentAudioQuality = currentAudioQuality,
                playerInteractionSettingsState = playerInteractionSettingsState,
                uiLayoutPolicy = uiLayoutPolicy,
                bottomGestureExclusionHeightDp = bottomGestureExclusionHeightDp,
                gestureSeekFallbackDurationMs = gestureSeekFallbackDurationMs,
                showControlsState = showControlsState,
                dragGestureState = dragGestureState,
                longPressGestureState = longPressGestureState,
                longPressSpeed = longPressSpeed,
                longPressSpeedLockEnabled = longPressSpeedLockEnabled,
                longPressSpeedSlideMode = longPressSpeedSlideMode,
                longPressSpeedLockSensitivity = longPressSpeedLockSensitivity,
                longPressSlideSession = longPressSlideSession,
                isMultiTouchActiveState = isMultiTouchActiveState,
                sharedSeekSessionState = sharedSeekSessionState,
                currentPortraitSwipeDownMinimizeEnabledState = currentPortraitSwipeDownMinimizeEnabledState,
                fullscreenSwipeEpisodeContextState = fullscreenSwipeEpisodeContextState,
                haptic = haptic,
                seekSceneHaptic = seekSceneHaptic,
                seekAdaptiveTickHaptic = seekAdaptiveTickHaptic,
                danmakuManager = danmakuManager,
                danmakuTapEnabledState = danmakuTapEnabledState,
                danmakuTapCoordinates = danmakuTapCoordinates,
                seekForwardSeconds = seekForwardSeconds,
                seekBackwardSeconds = seekBackwardSeconds,
                doubleTapSeekEnabled = doubleTapSeekEnabled,
                seekFeedbackGenerationState = seekFeedbackGenerationState,
                seekFeedbackTextState = seekFeedbackTextState,
                seekFeedbackVisibleState = seekFeedbackVisibleState,
                currentDoubleTapJumpAheadEnabledState = currentDoubleTapJumpAheadEnabledState,
                currentTwoFingerChapterSkipEnabledProvider = { currentTwoFingerChapterSkipEnabled },
                currentPinchZoomSnapAndBadgeEnabledProvider = { currentPinchZoomSnapAndBadgeEnabled },
                currentViewPointsState = currentViewPointsState,
                currentPbpRidgeSamplesState = currentPbpRidgeSamplesState,
                jumpAheadCandidateState = jumpAheadCandidateState,
                jumpAheadGenerationState = jumpAheadGenerationState,
                fullscreenSwipeUpMoreEnabled = fullscreenSwipeUpMoreEnabled,
                hasDrawerVideos = fullscreenDrawerVideos.isNotEmpty(),
                hasDrawerQueue = fullscreenDrawerQueue.isNotEmpty(),
                showFullscreenRelatedDrawerState = showFullscreenRelatedDrawerState,
                scaleProvider = { scale },
                onScaleChange = { scale = it },
                panXProvider = { panX },
                onPanXChange = { panX = it },
                panYProvider = { panY },
                onPanYChange = { panY = it },
                onShowTwoFingerSpeedFeedback = { effectiveSpeed ->
                    twoFingerFeedbackSpeed = effectiveSpeed
                    twoFingerSpeedFeedbackVisible = true
                },
                onZoomSnappedToFill = {
                    zoomSnapHintText = context.getString(R.string.w10v_zoom_fill_toast)
                    zoomSnapHintGeneration += 1L
                },
                onCancelZoomSettle = { cancelZoomSettle() },
                onAnimateZoomRelease = { targetScale, targetPanX, targetPanY ->
                    animateZoomTo(targetScale, targetPanX, targetPanY)
                },
                settingsScope = settingsScope,
                getActivity = ::getActivity,
                startLongPressSpeedGesture = { startLongPressSpeedGesture(it) },
                finishLongPressSpeedGesture = { finishLongPressSpeedGesture(gestureEnded = true) },
                unlockLockedLongPressSpeedFromGesture = ::unlockLockedLongPressSpeedFromGesture,
                applyLongPressSpeed = { applyLongPressPlaybackParameters(originalPlaybackParameters.withSpeed(it)) },
                applyExplicitPlaybackSpeedChange = ::applyExplicitPlaybackSpeedChange,
                lockLongPressSpeed = ::lockLongPressSpeed,
                commitExplicitSeek = { pos, exact -> commitExplicitSeek(pos, seekExactly = exact) },
                latestOnToggleFullscreenState = latestOnToggleFullscreenState,
                latestOnPortraitFullscreenState = latestOnPortraitFullscreenState,
                latestOnBackState = latestOnBackState,
            )
    ) {
        val scope = rememberCoroutineScope()  //  用于设置弹幕开关
        val danmakuRuntime = rememberVideoPlayerDanmakuRuntime(
            context = context,
            lifecycleOwner = lifecycleOwner,
            bvid = bvid,
            uiState = uiState,
            player = playerState.player,
            danmakuManager = danmakuManager,
            isFullscreen = isFullscreen,
            isPortraitFullscreen = isPortraitFullscreen,
            danmakuHostActive = danmakuHostActive,
            hostLifecycleStarted = hostLifecycleStarted,
        )
        val activeDanmakuScope = danmakuRuntime.activeDanmakuScope
        val useFullscreenDanmakuBaseline = danmakuRuntime.useFullscreenDanmakuBaseline
        val danmakuSettings = danmakuRuntime.danmakuSettings
        val danmakuEnabled = danmakuRuntime.danmakuEnabled
        val danmakuHotBarEnabled = danmakuRuntime.danmakuHotBarEnabled
        val danmakuFullscreenPanelWidthMode = danmakuRuntime.danmakuFullscreenPanelWidthMode

        val manualStartState = rememberVideoPlayerManualStartState(
            context = context,
            bvid = bvid,
            requestCid = state.requestCid,
            playbackIdentityBvid = playbackIdentityBvid,
            playbackIdentityCid = playbackIdentityCid,
            currentPlaybackIdentity = currentPlaybackIdentity,
            player = playerState.player,
            uiState = uiState,
            observedPlayWhenReady = observedPlayWhenReady,
            observedIsPlaying = observedIsPlaying,
            hasPlayedCurrentMedia = hasPlayedCurrentMedia,
        )
        val prepareDragTexture = shouldPrepareFreeDragTexture(
            freeDragDestination = freeDragDestination,
            isPortraitFullscreen = isPortraitFullscreen,
            isAudioOnly = isAudioOnly,
            anime4k = shouldUseAnime4kPipeline,
        )
        val revealState = rememberVideoPlayerRevealAndSurfaceState(
            context = context,
            currentPlaybackIdentity = currentPlaybackIdentity,
            player = playerState.player,
            uiState = uiState,
            videoInputFormat = videoInputFormat,
            forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
            persistedRenderedFirstFrame = persistedRenderedFirstFrame,
            shouldUseAnime4kPipeline = shouldUseAnime4kPipeline,
            anime4kFrameVisible = anime4kFrameVisible,
            keepCoverForManualStart = manualStartState.keepCoverForManualStart,
            preserveCurrentFrameOnFullscreenChange = preserveCurrentFrameOnFullscreenChange,
            pageBackdropCapture = pageBackdropCapture,
            pageGlassSupported = pageGlassSupported,
            playerVisualWorkActive = playerVisualWorkActive,
            suppressTransientOverlaysForTransition = suppressTransientOverlaysForTransition ||
                (prepareDragTexture && !sharedSurfaceVisible),
            showControlsProvider = { showControls },
            observedIsPlayingProvider = { observedIsPlaying },
            isGestureVisibleProvider = { isGestureVisible },
            gestureModeProvider = { gestureMode },
            playerViewProvider = { playerViewRef },
            effectiveFlippedHorizontal = effectiveFlippedHorizontal,
            effectiveFlippedVertical = effectiveFlippedVertical,
            liveBackPreview = liveBackPreview,
            isFullscreen = isFullscreen,
            hasUsedLiveBackPreviewTexture = hasUsedLiveBackPreviewTexture,
            useTextureSurfaceForNavigation = state.useTextureSurfaceForNavigation || prepareDragTexture,
            freeDragTexture = prepareDragTexture && !isFullscreen && !isInPipMode,
            sharedSurfaceVisible = sharedSurfaceVisible,
            sharedTextureSurfaceVisible = sharedTextureSurfaceVisible,
        )
        val coverLayerZIndex = resolveVideoPlayerCoverLayerZIndex(
            forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
            shouldKeepCoverForManualStart = manualStartState.keepCoverForManualStart,
            outputReadyForCoverReveal = revealState.outputReadyForCoverReveal,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset {
                    androidx.compose.ui.unit.IntOffset(
                        x = 0,
                        y = dragGestureState.swipeEpisodeDragOffsetY.value.roundToInt(),
                    )
                },
        ) {
        VideoPlayerOutputAndCoverStage(
            context = context,
            lifecycleOwner = lifecycleOwner,
            state = state,
            actions = actions,
            danmakuManager = danmakuManager,
            danmakuRuntime = danmakuRuntime,
            anime4kRuntime = anime4kRuntime,
            anime4kConfig = anime4kConfig,
            manualStartState = manualStartState,
            revealState = revealState,
            sharedElementResult = sharedElementResult,
            settingsScope = settingsScope,
            currentPlaybackIdentity = currentPlaybackIdentity,
            sharedSurfaceVisible = sharedSurfaceVisible,
            hostLifecycleStarted = hostLifecycleStarted,
            playerInViewport = playerInViewport,
            playerVisualWorkActive = playerVisualWorkActive,
            shouldBindDirectPlayerView = shouldBindDirectPlayerView,
            shouldBindInlinePlayerView = shouldBindInlinePlayerView,
            forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
            ambientFlipSettling = ambientFlipSettling,
            shouldCaptureStatusBarAmbientFrame = shouldCaptureStatusBarAmbientFrame,
            statusBarBackdrop = statusBarBackdrop,
            ambientPresentation = ambientPresentation,
            videoSizeState = videoSizeState,
            effectiveFlippedHorizontal = effectiveFlippedHorizontal,
            effectiveFlippedVertical = effectiveFlippedVertical,
            currentAspectRatio = currentAspectRatio,
            playerContentModifier = playerContentModifier,
            tabletopMediaModifier = tabletopMediaModifier,
            pageGlassSupported = pageGlassSupported,
            pageBackdropCapture = pageBackdropCapture,
            playerViewState = playerViewState,
            measuredPlayerViewportSize = measuredPlayerViewportSize,
            keepVideoPlaybackAwakeState = effectiveKeepVideoPlaybackAwakeState,
            anime4kFrameVisible = anime4kFrameVisible,
            anime4kSurfaceReady = anime4kSurfaceReady,
            persistedRenderedFirstFrame = persistedRenderedFirstFrame,
            scaleProvider = { scale },
            panXProvider = { panX },
            panYProvider = { panY },
            foregroundRecoveryGeneration = foregroundRecoveryGeneration,
            foregroundRecoveryNeedsSurfaceProvider = { foregroundRecoveryNeedsSurface },
            hasRenderedFirstFrameSinceForegroundRecoveryState = hasRenderedFirstFrameSinceForegroundRecoveryState,
            foregroundRecoveryStartedAtMsState = foregroundRecoveryStartedAtMsState,
            foregroundRecoveryStartPositionMsProvider = { foregroundRecoveryStartPositionMs },
            onRecoveryStarted = { player, needsSurfaceRecovery ->
                foregroundRecoveryNeedsSurface = needsSurfaceRecovery
                foregroundRecoveryGeneration += 1
                foregroundRecoveryStartedAtMs = android.os.SystemClock.elapsedRealtime()
                foregroundRecoveryStartPositionMs = player.currentPosition.coerceAtLeast(0L)
                hasRenderedFirstFrameSinceForegroundRecovery = false
            },
            coverLayerZIndex = coverLayerZIndex,
            transitionAdaptiveInfo = transitionAdaptiveInfo,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            showControlsState = showControlsState,
            hasAutoHiddenControlsForCurrentVideo = hasAutoHiddenControlsForCurrentVideo,
            observedIsPlaying = observedIsPlaying,
            seekSliderMovingProvider = { seekSliderMoving },
            controlsVisibleProvider = { showControls && !isScreenLocked },
            pipNoDanmakuEnabled = pipNoDanmakuEnabled,
            measuredBottomControlsHeightPx = measuredBottomControlsHeightPx,
            bottomGestureExclusionHeightDp = bottomGestureExclusionHeightDp,
            showPlayerFeedback = showPlayerFeedback,
        )

        VideoPlayerSectionInteractiveAndSuccessStage(
            context = context,
            scope = scope,
            settingsScope = settingsScope,
            localDensity = localDensity,
            configuration = configuration,
            adaptiveInfo = adaptiveInfo,
            audioManager = audioManager,
            state = state,
            actions = actions,
            uiState = uiState,
            playerInteractionSettings = playerInteractionSettings,
            playerInsightMode = playerInsightMode,
            playbackCompletionBehavior = playbackCompletionBehavior,
            uiLayoutWidthDp = uiLayoutWidthDp,
            uiLayoutPolicy = uiLayoutPolicy,
            tabletopMediaModifier = tabletopMediaModifier,
            tabletopPlayback = tabletopPlayback,
            playerTopInWindowPx = playerTopInWindowPx,
            playerHostSizePx = playerHostSizePx,
            pageGlassSupported = pageGlassSupported,
            pageBackdropCapture = pageBackdropCapture,
            playerVisualWorkActive = playerVisualWorkActive,
            hasPlayedCurrentMedia = hasPlayedCurrentMedia,
            coverLayerZIndex = coverLayerZIndex,
            pbpRidgeSamples = pbpRidgeSamples,
            fullscreenDrawerVideos = fullscreenDrawerVideos,
            twoFingerSpeedMode = twoFingerSpeedMode,
            gestureMotionSpec = gestureMotionSpec,
            aspectRatioSession = aspectRatioSession,
            currentAspectRatioState = currentAspectRatioState,
            isFlippedHorizontalState = isFlippedHorizontalState,
            isFlippedVerticalState = isFlippedVerticalState,
            navigationHdrSurfaceRequired = navigationHdrSurfaceRequired,
            effectiveFlippedHorizontal = effectiveFlippedHorizontal,
            effectiveFlippedVertical = effectiveFlippedVertical,
            showControlsState = showControlsState,
            isScreenLockedState = isScreenLockedState,
            measuredPlayerViewportSize = measuredPlayerViewportSize,
            measuredBottomControlsHeightPxState = measuredBottomControlsHeightPxState,
            persistentChapterBarHeightPxState = persistentChapterBarHeightPxState,
            seekFeedbackGeneration = seekFeedbackGeneration,
            seekFeedbackVisibleState = seekFeedbackVisibleState,
            seekFeedbackText = seekFeedbackText,
            sharedSeekSessionState = sharedSeekSessionState,
            seekSliderMoving = seekSliderMoving,
            pendingSeekPosition = pendingSeekPosition,
            longPressSlideSession = longPressSlideSession,
            longPressSpeedHintDismissedState = longPressSpeedHintDismissedState,
            pendingPostcardHintDraftState = pendingPostcardHintDraftState,
            miniPlayerManagerForOverlay = miniPlayerManagerForOverlay,
            playerViewProvider = { playerViewRef },
            videoSizeState = videoSizeState,
            hapticsAndDrawerState = hapticsAndDrawerState,
            dragGestureState = dragGestureState,
            longPressGestureState = longPressGestureState,
            transientUiState = transientUiState,
            playbackObservationState = playbackObservationState,
            danmakuRuntime = danmakuRuntime,
            manualStartState = manualStartState,
            revealState = revealState,
            anime4kRuntime = anime4kRuntime,
            anime4kConfig = anime4kConfig,
            anime4kPluginInfo = anime4kPluginInfo,
            anime4kPlugin = anime4kPlugin,
            zoomController = zoomController,
            commitExplicitSeek = ::commitExplicitSeek,
            finishLongPressSpeedGesture = { finishLongPressSpeedGesture(gestureEnded = true) },
            applyExplicitPlaybackSpeedChange = ::applyExplicitPlaybackSpeedChange,
            showPlayerFeedback = showPlayerFeedback,
            onCopyPlaybackReport = onCopyPlaybackReport,
        )
        }

        VideoPlayerSwipeEpisodeHintOverlay(
            gestureMode = gestureMode,
            dragGestureState = dragGestureState,
        )

        VideoPlayerDesktopContextMenu(
            pointerState = desktopPointerState,
            context = context,
            bvid = bvid,
            videoTitle = (uiState as? VideoPlaybackUiState.Success)?.info?.title.orEmpty(),
            playerState = playerState,
            danmakuManager = danmakuManager,
            settingsScope = settingsScope,
            isPlaying = observedIsPlaying,
            isFullscreen = isFullscreen,
            isInPipMode = isInPipMode,
            seekBackwardSeconds = seekBackwardSeconds,
            seekForwardSeconds = seekForwardSeconds,
            playerViewRef = playerViewRef,
            videoSizeState = videoSizeState,
            onToggleFullscreen = onToggleFullscreen,
            onPipClick = actions.onPipClick,
            captureScreenshot = captureScreenshot,
            showPlayerFeedback = showPlayerFeedback,
        )

        // 拦截系统返回事件 (仅在全屏时拦截：锁屏时提示先解锁，未锁屏时退出全屏；非全屏交给系统预测性返回)
        VideoPlayerBackAndSnackbarChrome(
            isFullscreen = isFullscreen,
            isScreenLocked = isScreenLocked,
            isInPipMode = isInPipMode,
            onUnlockHint = {
                showControls = true
                showPlayerFeedback("请先解锁屏幕")
            },
            onBack = onBack,
            playerSnackbarHostState = playerSnackbarHostState,
            longPressSpeedHintAlpha = longPressSpeedHintAlpha,
        )
    }
}

@Composable
private fun rememberVideoPlayerZoomController(
    currentAspectRatio: VideoAspectRatio,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
): VideoPlayerZoomController {
    val controller = rememberViewportZoomController()
    LaunchedEffect(currentAspectRatio) { controller.reset() }
    LaunchedEffect(isFullscreen, isPortraitFullscreen) { controller.reset() }
    return controller
}

@Composable
private fun rememberVideoPlayerPostcardScreenshotAction(
    player: androidx.media3.exoplayer.ExoPlayer,
    uiState: VideoPlaybackUiState,
    danmakuManager: com.android.purebilibili.feature.video.danmaku.DanmakuManager,
    onPostcardDraft: (com.android.purebilibili.feature.video.postcard.VideoPostcardDraft) -> Unit,
): (PlayerView, Int, Int, String) -> Unit = rememberVideoScreenshotAction(
    onScreenshotSaved = { savedUri ->
        val capturedPosMs = player.currentPosition.coerceAtLeast(0L)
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
        onPostcardDraft(
            com.android.purebilibili.feature.video.postcard.VideoPostcardDraft(
                imageUri = savedUri,
                videoTitle = subtitleSuccess?.info?.title.orEmpty(),
                upName = subtitleSuccess?.info?.owner?.name.orEmpty(),
                positionMs = capturedPosMs,
                initialQuote = initialQuote,
                danmakuCandidates = nearbyDanmaku,
            )
        )
    }
)

@Composable
private fun Modifier.withVideoPlayerSectionGestures(
    context: android.content.Context,
    bvid: String,
    currentPlaybackIdentity: String,
    player: androidx.media3.exoplayer.ExoPlayer,
    audioManager: android.media.AudioManager,
    localDensity: androidx.compose.ui.unit.Density,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    isScreenLocked: Boolean,
    isMultiTouchBlockedByPanel: Boolean,
    isScreenLockedState: State<Boolean>,
    isVerticalVideo: Boolean,
    currentIsVerticalVideoProvider: () -> Boolean,
    isPortraitFullscreen: Boolean,
    twoFingerSpeedMode: TwoFingerSpeedGestureMode,
    playbackSpeedOptions: List<Float>,
    currentAudioQuality: Int,
    playerInteractionSettingsState: State<PlayerInteractionSettings>,
    uiLayoutPolicy: VideoPlayerUiLayoutPolicy,
    bottomGestureExclusionHeightDp: Int,
    gestureSeekFallbackDurationMs: Long,
    showControlsState: MutableState<Boolean>,
    dragGestureState: VideoPlayerDragGestureState,
    longPressGestureState: VideoPlayerLongPressGestureState,
    longPressSpeed: Float,
    longPressSpeedLockEnabled: Boolean,
    longPressSpeedSlideMode: com.android.purebilibili.core.store.LongPressSpeedSlideMode,
    longPressSpeedLockSensitivity: LongPressSpeedLockSensitivityPolicy,
    longPressSlideSession: LongPressSlideSpeedSessionState,
    isMultiTouchActiveState: MutableState<Boolean>,
    sharedSeekSessionState: MutableState<PlaybackSeekSessionState>,
    currentPortraitSwipeDownMinimizeEnabledState: State<Boolean>,
    fullscreenSwipeEpisodeContextState: State<FullscreenSwipeEpisodeContext>,
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
    seekSceneHaptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
    seekAdaptiveTickHaptic: () -> Unit,
    danmakuManager: com.android.purebilibili.feature.video.danmaku.DanmakuManager,
    danmakuTapEnabledState: State<Boolean>,
    danmakuTapCoordinates: MutableState<LayoutCoordinates?>,
    seekForwardSeconds: Int,
    seekBackwardSeconds: Int,
    doubleTapSeekEnabled: Boolean,
    seekFeedbackGenerationState: MutableLongState,
    seekFeedbackTextState: MutableState<String?>,
    seekFeedbackVisibleState: MutableState<Boolean>,
    currentDoubleTapJumpAheadEnabledState: State<Boolean>,
    currentTwoFingerChapterSkipEnabledProvider: () -> Boolean,
    currentPinchZoomSnapAndBadgeEnabledProvider: () -> Boolean,
    currentViewPointsState: State<List<ViewPoint>>,
    currentPbpRidgeSamplesState: State<List<PbpRidgeSample>>,
    jumpAheadCandidateState: MutableState<JumpAheadCandidate?>,
    jumpAheadGenerationState: MutableLongState,
    fullscreenSwipeUpMoreEnabled: Boolean,
    hasDrawerVideos: Boolean,
    hasDrawerQueue: Boolean,
    showFullscreenRelatedDrawerState: MutableState<Boolean>,
    scaleProvider: () -> Float,
    onScaleChange: (Float) -> Unit,
    panXProvider: () -> Float,
    onPanXChange: (Float) -> Unit,
    panYProvider: () -> Float,
    onPanYChange: (Float) -> Unit,
    onShowTwoFingerSpeedFeedback: (Float) -> Unit,
    onZoomSnappedToFill: () -> Unit,
    onCancelZoomSettle: () -> Unit,
    onAnimateZoomRelease: (Float, Float, Float) -> Unit,
    settingsScope: kotlinx.coroutines.CoroutineScope,
    getActivity: () -> android.app.Activity?,
    startLongPressSpeedGesture: (Offset?) -> Unit,
    finishLongPressSpeedGesture: () -> Unit,
    unlockLockedLongPressSpeedFromGesture: () -> Unit,
    applyLongPressSpeed: (Float) -> Unit,
    applyExplicitPlaybackSpeedChange: (Float) -> Unit,
    lockLongPressSpeed: () -> Unit,
    commitExplicitSeek: (Long, Boolean) -> Unit,
    latestOnToggleFullscreenState: State<() -> Unit>,
    latestOnPortraitFullscreenState: State<() -> Unit>,
    latestOnBackState: State<() -> Unit>,
): Modifier {
    val latestCurrentAudioQuality by rememberUpdatedState(currentAudioQuality)
    val latestFinishLongPress by rememberUpdatedState(finishLongPressSpeedGesture)
    val latestApplyExplicitSpeed by rememberUpdatedState(applyExplicitPlaybackSpeedChange)
    val latestShowTwoFingerFeedback by rememberUpdatedState(onShowTwoFingerSpeedFeedback)
    val latestCommitExplicitSeek by rememberUpdatedState(commitExplicitSeek)
    val latestZoomSnappedToFill by rememberUpdatedState(onZoomSnappedToFill)
    val latestCancelZoomSettle by rememberUpdatedState(onCancelZoomSettle)
    val latestAnimateZoomRelease by rememberUpdatedState(onAnimateZoomRelease)
    val zoomDetentRichHaptic = com.android.purebilibili.core.ui.rememberRichHapticFeedback(
        com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES,
    )
    val latestZoomDetentRichHaptic by rememberUpdatedState(zoomDetentRichHaptic)
    val latestSeekAdaptiveTickHaptic by rememberUpdatedState(seekAdaptiveTickHaptic)
    return this
    .videoPlayerMultiTouchGestures(
        currentPlaybackIdentity = currentPlaybackIdentity,
        player = player,
        isFullscreen = isFullscreen,
        isInPipMode = isInPipMode,
        isScreenLocked = isScreenLocked || isMultiTouchBlockedByPanel,
        twoFingerSpeedMode = twoFingerSpeedMode,
        playbackSpeedOptions = playbackSpeedOptions,
        isPortraitFullscreen = isPortraitFullscreen,
        callbacks = remember(player, currentPlaybackIdentity) {
            VideoPlayerMultiTouchCallbacks(
                getScale = scaleProvider,
                setScale = onScaleChange,
                getPanX = panXProvider,
                setPanX = onPanXChange,
                getPanY = panYProvider,
                setPanY = onPanYChange,
                setMultiTouchActive = { isMultiTouchActiveState.value = it },
                isLongPressing = { longPressGestureState.isLongPressing.value },
                onFinishLongPress = { latestFinishLongPress() },
                isVerticalVideo = currentIsVerticalVideoProvider,
                getCurrentAudioQuality = { latestCurrentAudioQuality },
                onHideControlsAndGesture = {
                    showControlsState.value = false
                    dragGestureState.isGestureVisible.value = false
                },
                onApplyPlaybackSpeed = { latestApplyExplicitSpeed(it) },
                onShowTwoFingerSpeedFeedback = { latestShowTwoFingerFeedback(it) },
                isTwoFingerChapterSkipEnabled = {
                    currentTwoFingerChapterSkipEnabledProvider() && currentViewPointsState.value.isNotEmpty()
                },
                getViewPoints = { currentViewPointsState.value },
                onChapterSeek = { positionMs, feedbackText ->
                    seekSceneHaptic.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                    )
                    latestCommitExplicitSeek(positionMs, true)
                    seekFeedbackGenerationState.longValue += 1L
                    seekFeedbackTextState.value = feedbackText
                    seekFeedbackVisibleState.value = true
                },
                isPinchZoomSnapAndBadgeEnabled = currentPinchZoomSnapAndBadgeEnabledProvider,
                onZoomSnappedToFill = {
                    haptic.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                    )
                    latestZoomSnappedToFill()
                },
                onZoomDetentCrossed = { cue ->
                    latestZoomDetentRichHaptic(
                        when (cue) {
                            PlayerPinchDetentCue.ResetToOriginal -> com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_SNAP
                            PlayerPinchDetentCue.MaxBoundary -> com.android.purebilibili.core.ui.AppRichHapticPattern.BOUNDARY_SNAP
                        },
                    )
                },
                onCancelZoomSettle = { latestCancelZoomSettle() },
                onAnimateZoomRelease = { s, x, y -> latestAnimateZoomRelease(s, x, y) },
            )
        },
    )
    .withPlayerDragGestures(
        currentPlaybackIdentity = currentPlaybackIdentity,
        player = player,
        context = context,
        audioManager = audioManager,
        settingsScope = settingsScope,
        localDensity = localDensity,
        isInPipMode = isInPipMode,
        isScreenLockedState = isScreenLockedState,
        isFullscreen = isFullscreen,
        isVerticalVideo = isVerticalVideo,
        isPortraitFullscreen = isPortraitFullscreen,
        isPortraitOrientation = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT,
        isDarkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme(),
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
        fullscreenSwipeEpisodeContextState = fullscreenSwipeEpisodeContextState,
        haptic = haptic,
        seekSceneHaptic = seekSceneHaptic,
        seekAdaptiveTickHaptic = { latestSeekAdaptiveTickHaptic() },
        danmakuManager = danmakuManager,
        getActivity = getActivity,
        finishLongPressSpeedGesture = finishLongPressSpeedGesture,
        lockLongPressSpeed = lockLongPressSpeed,
        latestOnToggleFullscreenState = latestOnToggleFullscreenState,
        latestOnPortraitFullscreenState = latestOnPortraitFullscreenState,
        latestOnBackState = latestOnBackState,
    )
    .withPlayerTapGestures(
        currentPlaybackIdentity = currentPlaybackIdentity,
        player = player,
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
        commitExplicitSeek = { commitExplicitSeek(it, false) },
    )
    // Main 阶段从内向外分发，倍速需在画面点击消费 down 之前检查控件是否已接管。
    .withPlayerLongPressSpeedGesture(
        currentPlaybackIdentity = currentPlaybackIdentity,
        player = player,
        isScreenLockedState = isScreenLockedState,
        isBlockedByPanel = isMultiTouchBlockedByPanel,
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
        startLongPressSpeedGesture = startLongPressSpeedGesture,
        finishLongPressSpeedGesture = finishLongPressSpeedGesture,
        unlockLockedLongPressSpeedFromGesture = unlockLockedLongPressSpeedFromGesture,
        applyLongPressSpeed = applyLongPressSpeed,
        lockLongPressSpeed = lockLongPressSpeed,
    )
    .withPlayerDrawerGesture(
        bvid = bvid,
        isFullscreen = isFullscreen,
        fullscreenSwipeUpMoreEnabled = fullscreenSwipeUpMoreEnabled,
        showControlsState = showControlsState,
        isScreenLockedState = isScreenLockedState,
        isInPipMode = isInPipMode,
        hasDrawerVideos = hasDrawerVideos,
        hasDrawerQueue = hasDrawerQueue,
        showFullscreenRelatedDrawerState = showFullscreenRelatedDrawerState,
        haptic = haptic,
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun BoxScope.VideoPlayerOutputAndCoverStage(
    context: android.content.Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    state: VideoPlayerSectionState,
    actions: VideoPlayerSectionActions,
    danmakuManager: com.android.purebilibili.feature.video.danmaku.DanmakuManager,
    danmakuRuntime: VideoPlayerDanmakuRuntime,
    anime4kRuntime: VideoPlayerAnime4kRuntime,
    anime4kConfig: Anime4KConfig,
    manualStartState: VideoPlayerManualStartState,
    revealState: VideoPlayerRevealAndSurfaceState,
    sharedElementResult: VideoPlayerRootSharedElementResult,
    settingsScope: kotlinx.coroutines.CoroutineScope,
    currentPlaybackIdentity: String,
    sharedSurfaceVisible: Boolean,
    hostLifecycleStarted: Boolean,
    playerInViewport: Boolean,
    playerVisualWorkActive: Boolean,
    shouldBindDirectPlayerView: Boolean,
    shouldBindInlinePlayerView: Boolean,
    forceCoverDuringReturnAnimation: Boolean,
    ambientFlipSettling: Boolean,
    shouldCaptureStatusBarAmbientFrame: Boolean,
    statusBarBackdrop: InlineVideoStatusBarState?,
    ambientPresentation: com.android.purebilibili.feature.video.ambient.AmbientPresentation?,
    videoSizeState: Pair<Int, Int>,
    effectiveFlippedHorizontal: Boolean,
    effectiveFlippedVertical: Boolean,
    currentAspectRatio: VideoAspectRatio,
    playerContentModifier: Modifier,
    tabletopMediaModifier: Modifier,
    pageGlassSupported: Boolean,
    pageBackdropCapture: PlayerPageBackdropCapture,
    playerViewState: MutableState<PlayerView?>,
    measuredPlayerViewportSize: MutableState<IntSize>,
    keepVideoPlaybackAwakeState: State<Boolean>,
    anime4kFrameVisible: Boolean,
    anime4kSurfaceReady: Boolean,
    persistedRenderedFirstFrame: Boolean,
    scaleProvider: () -> Float,
    panXProvider: () -> Float,
    panYProvider: () -> Float,
    foregroundRecoveryGeneration: Int,
    foregroundRecoveryNeedsSurfaceProvider: () -> Boolean,
    hasRenderedFirstFrameSinceForegroundRecoveryState: MutableState<Boolean>,
    foregroundRecoveryStartedAtMsState: MutableLongState,
    foregroundRecoveryStartPositionMsProvider: () -> Long,
    onRecoveryStarted: (Player, Boolean) -> Unit,
    coverLayerZIndex: Float,
    transitionAdaptiveInfo: com.android.purebilibili.core.ui.transition.VideoTransitionAdaptiveInfo,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    showControlsState: MutableState<Boolean>,
    hasAutoHiddenControlsForCurrentVideo: MutableState<Boolean>,
    observedIsPlaying: Boolean,
    seekSliderMovingProvider: () -> Boolean,
    controlsVisibleProvider: () -> Boolean,
    pipNoDanmakuEnabled: Boolean,
    measuredBottomControlsHeightPx: Int,
    bottomGestureExclusionHeightDp: Int,
    showPlayerFeedback: (String) -> Unit,
) {
    val playerState = state.playerState
    val uiState = state.uiState
    val bvid = state.bvid
    val isFullscreen = state.isFullscreen
    val isPortraitFullscreen = state.isPortraitFullscreen
    val isInPipMode = state.isInPipMode
    val videoOutputRouter = anime4kRuntime.videoOutputRouter
    val viewportPlacement = rememberPlayerViewportPlacement(
        isFullscreen = isFullscreen,
        isVerticalVideo = state.isVerticalVideo,
        enabled = !isPortraitFullscreen && !isInPipMode,
    )
    if (state.isVerticalVideo && shouldBindDirectPlayerView && !anime4kRuntime.shouldUsePipeline &&
        !isInPipMode && !isPortraitFullscreen && !state.isAudioOnly
    ) {
        PausedVideoSurfaceSizeEffect(playerState.player, playerViewState.value, currentPlaybackIdentity)
    }
    VideoPlayerOutputRebindEffects(
        bvid = bvid,
        uiState = uiState,
        playerState = playerState,
        playerViewState = playerViewState,
        videoOutputRouter = videoOutputRouter,
        anime4kInputSurfaceState = anime4kRuntime.inputSurfaceState,
        shouldBindInlinePlayerView = shouldBindInlinePlayerView,
        shouldUseAnime4kPipeline = anime4kRuntime.shouldUsePipeline,
        isFullscreen = isFullscreen,
        isInPipMode = isInPipMode,
        isPortraitFullscreen = isPortraitFullscreen,
        viewportPlacement = viewportPlacement,
        hasCurrentOutputFrameState = revealState.hasCurrentOutputFrameState,
    )
    val renderedOutput = remember(playerState.player, currentPlaybackIdentity) { RenderedVideoOutput() }
    val ownsDirectOutput = shouldBindDirectPlayerView && !state.isAudioOnly &&
        !anime4kRuntime.shouldUsePipeline && !isInPipMode && state.danmakuHostActive
    VideoPlayerForegroundRecoveryEffects(
        ownsDirectOutput = ownsDirectOutput,
        renderedOutput = renderedOutput,
        hasOutputFrame = revealState.hasCurrentOutputFrameState,
        bvid = bvid,
        playerState = playerState,
        playerViewState = playerViewState,
        videoOutputRouter = videoOutputRouter,
        danmakuManager = danmakuManager,
        shouldBindInlinePlayerView = shouldBindInlinePlayerView,
        isInPipMode = isInPipMode,
        predictiveBackCancelRecoveryGeneration = state.predictiveBackCancelRecoveryGeneration,
        foregroundRecoveryGeneration = foregroundRecoveryGeneration,
        playbackIdentity = currentPlaybackIdentity,
        directVideoActive = ownsDirectOutput &&
            lifecycleOwner.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED),
        foregroundRecoveryNeedsSurface = foregroundRecoveryNeedsSurfaceProvider,
        hasRenderedFirstFrameSinceForegroundRecovery = { hasRenderedFirstFrameSinceForegroundRecoveryState.value },
        foregroundRecoveryStartedAtMs = { foregroundRecoveryStartedAtMsState.longValue },
        foregroundRecoveryStartPositionMs = foregroundRecoveryStartPositionMsProvider,
    )
    VideoPlayerForegroundLifecycleEffect(
        context = context,
        lifecycleOwner = lifecycleOwner,
        player = playerState.player,
        playerViewRef = playerViewState.value,
        videoOutputRouter = videoOutputRouter,
        danmakuManager = danmakuManager,
        danmakuHostActive = state.danmakuHostActive,
        isPortraitFullscreen = isPortraitFullscreen,
        isInPipMode = isInPipMode,
        recoverPausedVideo = !state.isAudioOnly && !anime4kRuntime.shouldUsePipeline,
        onRecoveryStarted = onRecoveryStarted,
    )

    val hasCurrentOutputFrame = revealState.hasCurrentOutputFrameState.value
    val isFirstFrameRendered = revealState.isFirstFrameRenderedState.value
    val hasStartedSmoothReveal = revealState.hasStartedSmoothRevealState.value
    val hasSurfaceRevealSettled = revealState.hasSurfaceRevealSettledState.value
    val isLandscapeWindow = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val reducedSwitchMotion = !LocalComponentMotionEnabled.current ||
        com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
    val externalPlaylist = if (state.hasExternalPlaylist) {
        com.android.purebilibili.feature.video.player.PlaylistManager.playlist.collectAsStateWithLifecycle().value
    } else emptyList()
    val externalPlaylistIndex = if (state.hasExternalPlaylist) {
        com.android.purebilibili.feature.video.player.PlaylistManager.currentIndex.collectAsStateWithLifecycle().value
    } else -1
    val mediaSwitchSnapshot = remember(
        bvid,
        state.requestCid,
        state.switchKind,
        (uiState as? VideoPlaybackUiState.Success)?.info,
        state.ugcSeason,
        state.hasExternalPlaylist,
        externalPlaylist,
        externalPlaylistIndex,
        state.coverUrl,
    ) {
        buildVideoMediaOrderSnapshot(
            bvid = bvid,
            requestCid = state.requestCid,
            uiState = uiState,
            ugcSeason = state.ugcSeason,
            hasExternalPlaylist = state.hasExternalPlaylist,
            playlist = externalPlaylist,
            playlistCurrentIndex = externalPlaylistIndex,
            kind = state.switchKind,
            coverUrl = state.coverUrl,
        )
    }
    val mediaSwitchMotionState = rememberPlayerMediaSwitchMotionState(
        snapshot = mediaSwitchSnapshot,
        isLandscapeWindow = isLandscapeWindow,
        isFullscreen = isFullscreen,
        isPortraitFullscreen = isPortraitFullscreen,
        isInPipMode = isInPipMode,
        reducedMotion = reducedSwitchMotion,
        frameReady = uiState is VideoPlaybackUiState.Success && uiState.info.bvid == bvid &&
            state.isPlayerSurfaceReady && revealState.outputReadyForCoverReveal &&
            (hasCurrentOutputFrame || hasStartedSmoothReveal),
        enabled = playerVisualWorkActive && !state.isAudioOnly && !forceCoverDuringReturnAnimation &&
            !state.liveBackPreview && !manualStartState.loadFailed,
        preferVideoFrameWhenCoverUnchanged = revealState.useTextureSurface && !anime4kRuntime.shouldUsePipeline,
    )

    VideoPlayerOutputStage(
        params = VideoPlayerOutputStageParams(
            context = context,
            playerState = playerState,
            uiState = uiState,
            bvid = bvid,
            currentPlaybackIdentity = currentPlaybackIdentity,
            currentQualityId = revealState.currentQualityId,
            requiresHdrSurface = revealState.requiresHdrSurface,
            useTextureSurface = revealState.useTextureSurface,
            effectiveSharedSurfaceVisible = revealState.effectiveSharedSurfaceVisible,
            sharedSurfaceVisible = sharedSurfaceVisible,
            isPlayerSurfaceReady = state.isPlayerSurfaceReady,
            isFullscreen = isFullscreen,
            isPortraitFullscreen = isPortraitFullscreen,
            isInPipMode = isInPipMode,
            isAudioOnly = state.isAudioOnly,
            hostLifecycleStarted = hostLifecycleStarted,
            playerVisualWorkActive = playerVisualWorkActive,
            hasCurrentOutputFrame = hasCurrentOutputFrame,
            playing = observedIsPlaying,
            hasCurrentOutputFrameState = revealState.hasCurrentOutputFrameState,
            outputHandoffFrame = revealState.outputHandoffFrameState.value,
            outputHandoffFrameState = revealState.outputHandoffFrameState,
            shouldUseAnime4kPipeline = anime4kRuntime.shouldUsePipeline,
            shouldBindDirectPlayerView = shouldBindDirectPlayerView,
            shouldBindInlinePlayerView = shouldBindInlinePlayerView,
            forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
            liveBackPreview = state.liveBackPreview,
            ambientFlipSettling = ambientFlipSettling,
            isFirstFrameRendered = isFirstFrameRendered,
            hasStartedSmoothReveal = hasStartedSmoothReveal,
            shouldCaptureStatusBarAmbientFrame = shouldCaptureStatusBarAmbientFrame,
            statusBarBackdrop = statusBarBackdrop,
            ambientPresentation = ambientPresentation,
            videoSizeState = videoSizeState,
            effectiveFlippedHorizontal = effectiveFlippedHorizontal,
            effectiveFlippedVertical = effectiveFlippedVertical,
            currentAspectRatio = currentAspectRatio,
            playerContentModifier = playerContentModifier,
            pageGlassSupported = pageGlassSupported,
            pageBackdropCapture = pageBackdropCapture,
            playerSurfaceAlpha = revealState.playerSurfaceAlpha,
            playerViewState = playerViewState,
            measuredPlayerViewportSize = measuredPlayerViewportSize,
            viewportPlacement = viewportPlacement,
            keepVideoPlaybackAwakeState = keepVideoPlaybackAwakeState,
            anime4kFrameVisible = anime4kFrameVisible,
            keepCoverForManualStart = manualStartState.keepCoverForManualStart,
            scaleProvider = scaleProvider,
            panXProvider = panXProvider,
            panYProvider = panYProvider,
            anime4kConfig = anime4kConfig,
            currentAnime4kSurfaceViewRef = { anime4kRuntime.surfaceViewRefState.value },
            onAnime4kSurfaceViewRefChange = { anime4kRuntime.surfaceViewRefState.value = it },
            onAnime4kInputSurfaceChanged = { surface ->
                anime4kRuntime.inputSurfaceState.value = surface
                if (surface == null) anime4kRuntime.displayedFirstFrameState.value = false
            },
            onAnime4kFirstFrameRendered = { anime4kRuntime.displayedFirstFrameState.value = true },
            onAnime4kPipelineFailed = {
                anime4kRuntime.pipelineFailedState.value = true
                anime4kRuntime.inputSurfaceState.value = null
            },
            onReleaseAnime4kSurfaceView = { surfaceView ->
                if (anime4kRuntime.surfaceViewRefState.value === surfaceView) {
                    videoOutputRouter.update(playerViewState.value, null, shouldBindInlinePlayerView, false)
                    anime4kRuntime.surfaceViewRefState.value = null
                    anime4kRuntime.inputSurfaceState.value = null
                    anime4kRuntime.displayedFirstFrameState.value = false
                }
            },
            mediaSwitchMotionState = mediaSwitchMotionState,
            reducedMotionProvider = { reducedSwitchMotion },
        ),
    )

    // Keep the parent gesture stream reachable with hidden controls and native video output.
    PlayerGestureInputSurface(modifier = tabletopMediaModifier.matchParentSize())

    VideoPlayerOutputFrameEffects(
        renderedOutput = renderedOutput,
        player = playerState.player,
        currentPlaybackIdentity = currentPlaybackIdentity,
        playerViewState = playerViewState,
        anime4kSurfaceReady = anime4kSurfaceReady,
        anime4kDisplayedFirstFrameState = anime4kRuntime.displayedFirstFrameState,
        latestAnime4kPipelineRequestedState = anime4kRuntime.latestPipelineRequestedState,
        latestAnime4kDisplayedFirstFrameState = anime4kRuntime.latestDisplayedFirstFrameState,
        hasCurrentOutputFrameState = revealState.hasCurrentOutputFrameState,
        outputHandoffFrameState = revealState.outputHandoffFrameState,
        isFirstFrameRenderedState = revealState.isFirstFrameRenderedState,
        hasStartedSmoothRevealState = revealState.hasStartedSmoothRevealState,
        hasRenderedFirstFrameSinceForegroundRecoveryState =
            hasRenderedFirstFrameSinceForegroundRecoveryState,
        foregroundRecoveryStartedAtMsState = foregroundRecoveryStartedAtMsState,
        coverBootstrapState = revealState.coverBootstrapState,
        persistedRenderedFirstFrame = persistedRenderedFirstFrame,
    )

    VideoPlayerCoverAndRevealHost(
        bvid = bvid,
        requestCid = state.requestCid,
        currentPlaybackIdentity = currentPlaybackIdentity,
        player = playerState.player,
        uiState = uiState,
        resolvedSharedElementBvid = sharedElementResult.resolvedSharedElementBvid,
        coverUrl = state.coverUrl,
        stationaryListCoverUrl = state.stationaryListCoverUrl,
        stationaryListCoverCacheKey = state.stationaryListCoverCacheKey,
        stationaryListCoverDecodeWidthPx = state.stationaryListCoverDecodeWidthPx,
        stationaryListCoverDecodeHeightPx = state.stationaryListCoverDecodeHeightPx,
        hasCurrentOutputFrame = hasCurrentOutputFrame,
        isPlayerSurfaceReady = state.isPlayerSurfaceReady,
        isFirstFrameRendered = isFirstFrameRendered,
        hasStartedSmoothReveal = hasStartedSmoothReveal,
        onHasStartedSmoothRevealChange = { revealState.hasStartedSmoothRevealState.value = it },
        hasSurfaceRevealSettled = hasSurfaceRevealSettled,
        onHasSurfaceRevealSettledChange = { revealState.hasSurfaceRevealSettledState.value = it },
        effectiveSharedSurfaceVisible = revealState.outputReadyForCoverReveal,
        forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
        keepCoverForManualStart = manualStartState.keepCoverForManualStart,
        autoPlayOnOpenEnabled = manualStartState.autoPlayOnOpenEnabled,
        hasManualStartPlaybackIntent = manualStartState.hasManualStartPlaybackIntent,
        sourceRouteForSharedElement = state.sourceRouteForSharedElement,
        isFullscreen = isFullscreen,
        isPortraitFullscreen = isPortraitFullscreen,
        isVerticalVideo = state.isVerticalVideo,
        isInPipMode = isInPipMode,
        transitionAdaptiveInfo = transitionAdaptiveInfo,
        surfaceCanCrossfade = revealState.surfaceCanCrossfade,
        surfaceRevealDurationMillis = revealState.revealMotionSpec.surfaceRevealDurationMillis,
        playerSurfaceAlpha = revealState.playerSurfaceAlpha,
        coverLayerZIndex = coverLayerZIndex,
        transitionEnabled = state.transitionEnabled,
        preserveSourceCardCornerDuringSharedReturn = state.preserveSourceCardCornerDuringSharedReturn,
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        livePlayerSharedTransitionMotionSpec = sharedElementResult.motionSpec,
        playerContentModifier = playerContentModifier,
        pageGlassSupported = pageGlassSupported,
        pageBackdropCapture = pageBackdropCapture,
        manualStartAvailable = manualStartState.manualStartAvailable,
        playFromManualStartCover = manualStartState.playFromManualStartCover,
        statusBarBackdrop = statusBarBackdrop,
        showControlsState = showControlsState,
        hasAutoHiddenControlsForCurrentVideo = hasAutoHiddenControlsForCurrentVideo,
        observedIsPlaying = observedIsPlaying,
        seekSliderMovingProvider = seekSliderMovingProvider,
        suppressTransientOverlaysForTransition = state.suppressTransientOverlaysForTransition,
        controlsVisibleProvider = controlsVisibleProvider,
        mediaSwitchMotionState = mediaSwitchMotionState,
        reducedMotionProvider = { reducedSwitchMotion },
    )

    VideoPlayerDanmakuOverlay(
        state = state,
        actions = actions,
        uiState = uiState,
        danmakuManager = danmakuManager,
        settingsScope = settingsScope,
        danmakuSettings = danmakuRuntime.danmakuSettings,
        danmakuEnabled = danmakuRuntime.danmakuEnabled,
        danmakuHotBarEnabled = danmakuRuntime.danmakuHotBarEnabled,
        pipNoDanmakuEnabled = pipNoDanmakuEnabled,
        hostLifecycleStarted = hostLifecycleStarted,
        playerInViewport = playerInViewport,
        forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
        effectiveSharedSurfaceVisible = revealState.effectiveSharedSurfaceVisible,
        requiresHdrSurface = revealState.requiresHdrSurface,
        controlsVisible = showControlsState,
        observedIsPlaying = observedIsPlaying,
        videoSurfaceView = playerViewState.value?.videoSurfaceView,
        useTextureSurface = revealState.useTextureSurface,
        shouldUseAnime4kPipeline = anime4kRuntime.shouldUsePipeline,
        currentAspectRatio = currentAspectRatio,
        videoSizeState = videoSizeState,
        playerContentModifier = playerContentModifier,
        pageBackdropCapture = pageBackdropCapture.takeIf { pageGlassSupported },
        useFullscreenDanmakuBaseline = danmakuRuntime.useFullscreenDanmakuBaseline,
        measuredBottomControlsHeightPx = measuredBottomControlsHeightPx,
        bottomGestureExclusionHeightDp = bottomGestureExclusionHeightDp,
        showPlayerFeedback = showPlayerFeedback,
    )
}

@Stable
private class VideoPlayerDanmakuRuntime(
    val activeDanmakuScope: DanmakuSettingsScope,
    val useFullscreenDanmakuBaseline: Boolean,
    val danmakuSettings: DanmakuSettings,
    val danmakuEnabled: Boolean,
    val danmakuHotBarEnabled: Boolean,
    val danmakuFullscreenPanelWidthMode: com.android.purebilibili.core.store.DanmakuPanelWidthMode,
)

@Composable
private fun rememberVideoPlayerDanmakuRuntime(
    context: android.content.Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    bvid: String,
    uiState: VideoPlaybackUiState,
    player: androidx.media3.exoplayer.ExoPlayer,
    danmakuManager: com.android.purebilibili.feature.video.danmaku.DanmakuManager,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    danmakuHostActive: Boolean,
    hostLifecycleStarted: Boolean,
): VideoPlayerDanmakuRuntime {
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
    }.collectAsStateWithLifecycle<DanmakuSettings?>(
        initialValue = com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
            .getCachedDanmakuSettings(DanmakuSettingsScope.PORTRAIT),
        lifecycle = lifecycleOwner.lifecycle,
    )
    val fullscreenDanmakuSettings by remember(context) {
        SettingsManager.getDanmakuSettings(context, DanmakuSettingsScope.LANDSCAPE)
    }.collectAsStateWithLifecycle<DanmakuSettings?>(
        initialValue = com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
            .getCachedDanmakuSettings(DanmakuSettingsScope.LANDSCAPE),
        lifecycle = lifecycleOwner.lifecycle,
    )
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
        lifecycle = lifecycleOwner.lifecycle,
    )

    VideoPlayerDanmakuLoadingEffects(
        bvid = bvid,
        uiState = uiState,
        player = player,
        danmakuManager = danmakuManager,
        loadedDanmakuSettings = loadedDanmakuSettings,
        danmakuEnabled = danmakuEnabled,
        danmakuHostActive = danmakuHostActive,
        hostLifecycleStarted = hostLifecycleStarted,
        isPortraitFullscreen = isPortraitFullscreen,
    )

    // 每个 Compose owner 严格成对绑定/解绑；SessionFactory 负责跨渲染目标复用。
    val keepDanmakuHost = shouldKeepVideoPlayerDanmakuHost(
        danmakuHostActive = danmakuHostActive,
        isPortraitFullscreen = isPortraitFullscreen,
    )
    DisposableEffect(danmakuManager, player, keepDanmakuHost) {
        val attachedPlayer = player.takeIf { keepDanmakuHost }
        if (attachedPlayer != null) {
            android.util.Log.d("VideoPlayerSection", " attachPlayer, isFullscreen=$isFullscreen")
            danmakuManager.attachPlayer(attachedPlayer)
        }
        onDispose {
            attachedPlayer?.let { danmakuManager.detachPlayer(it) }
        }
    }

    return VideoPlayerDanmakuRuntime(
        activeDanmakuScope = activeDanmakuScope,
        useFullscreenDanmakuBaseline = useFullscreenDanmakuBaseline,
        danmakuSettings = danmakuSettings,
        danmakuEnabled = danmakuEnabled,
        danmakuHotBarEnabled = danmakuHotBarEnabled,
        danmakuFullscreenPanelWidthMode = danmakuFullscreenPanelWidthMode,
    )
}

@Composable
private fun BoxScope.VideoPlayerBackAndSnackbarChrome(
    isFullscreen: Boolean,
    isScreenLocked: Boolean,
    isInPipMode: Boolean,
    onUnlockHint: () -> Unit,
    onBack: () -> Unit,
    playerSnackbarHostState: SnackbarHostState,
    longPressSpeedHintAlpha: Float,
) {
    com.android.purebilibili.core.ui.LocalNavigationBackHandler(
        enabled = isFullscreen,
    ) {
        if (isScreenLocked) {
            onUnlockHint()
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

@Stable
private class VideoPlayerAnime4kRuntime(
    val glesAvailable: Boolean,
    val pipelineFailedState: MutableState<Boolean>,
    val inputSurfaceState: MutableState<Surface?>,
    val displayedFirstFrameState: MutableState<Boolean>,
    val surfaceViewRefState: MutableState<Anime4KGLSurfaceView?>,
    val sessionOverrideState: MutableState<Boolean?>,
    val videoEnhancementEnabled: Boolean,
    val shouldUsePipeline: Boolean,
    val bypassReason: Anime4KBypassReason,
    val latestPipelineRequestedState: State<Boolean>,
    val latestDisplayedFirstFrameState: State<Boolean>,
    val videoOutputRouter: VideoOutputRouter,
)

@Composable
private fun rememberVideoPlayerAnime4kRuntime(
    context: Context,
    bvid: String,
    player: Player,
    anime4kPluginInfo: com.android.purebilibili.core.plugin.PluginInfo?,
    anime4kConfig: com.android.purebilibili.plugin.sdk.Anime4KConfig,
    videoInputFormat: androidx.media3.common.Format?,
    isInPipMode: Boolean,
    isAudioOnly: Boolean,
    lifecycleState: androidx.lifecycle.Lifecycle.State,
    hostLifecycleStarted: Boolean,
): VideoPlayerAnime4kRuntime {
    val glesAvailable = remember(context) { isAnime4KGles3Available(context) }
    val pipelineFailedState = remember(player) { mutableStateOf(false) }
    var pipelineFailed by pipelineFailedState
    val inputSurfaceState = remember(player) { mutableStateOf<Surface?>(null) }
    val displayedFirstFrameState = remember(bvid, player) { mutableStateOf(false) }
    val surfaceViewRefState = remember(player) { mutableStateOf<Anime4KGLSurfaceView?>(null) }
    val sessionOverrideState = remember(bvid, player) { mutableStateOf<Boolean?>(null) }
    val sessionRequested = sessionOverrideState.value
        ?: resolveInitialVideoEnhancementEnabled(
            pluginEnabled = anime4kPluginInfo?.enabled == true,
            config = anime4kConfig,
        )
    val videoEnhancementEnabled = anime4kPluginInfo?.enabled == true && sessionRequested
    LaunchedEffect(anime4kConfig.algorithm) {
        pipelineFailed = false
    }
    val outputDecision = remember(
        videoEnhancementEnabled,
        glesAvailable,
        pipelineFailed,
        videoInputFormat,
        isInPipMode,
        isAudioOnly,
        lifecycleState,
    ) {
        resolveAnime4KOutputDecision(
            pluginEnabled = videoEnhancementEnabled,
            glAvailable = glesAvailable && !pipelineFailed,
            colorTransfer = videoInputFormat?.colorInfo?.colorTransfer ?: 0,
            sampleMimeType = videoInputFormat?.sampleMimeType,
            isInPipMode = isInPipMode,
            isAudioOnly = isAudioOnly,
            hostLifecycleStarted = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED),
        )
    }
    val shouldUsePipeline = outputDecision.shouldUsePipeline
    val latestPipelineRequestedState = rememberUpdatedState(shouldUsePipeline)
    val latestDisplayedFirstFrameState = rememberUpdatedState(displayedFirstFrameState.value)
    val videoOutputRouter = remember(player) { VideoOutputRouter(player) }
    DisposableEffect(videoOutputRouter) {
        onDispose { videoOutputRouter.release() }
    }
    val surfaceViewRef = surfaceViewRefState.value
    LaunchedEffect(hostLifecycleStarted, shouldUsePipeline, surfaceViewRef) {
        val surfaceView = surfaceViewRef ?: return@LaunchedEffect
        if (shouldUsePipeline && hostLifecycleStarted) {
            surfaceView.onResume()
        } else {
            surfaceView.onPause()
        }
    }
    return VideoPlayerAnime4kRuntime(
        glesAvailable = glesAvailable,
        pipelineFailedState = pipelineFailedState,
        inputSurfaceState = inputSurfaceState,
        displayedFirstFrameState = displayedFirstFrameState,
        surfaceViewRefState = surfaceViewRefState,
        sessionOverrideState = sessionOverrideState,
        videoEnhancementEnabled = videoEnhancementEnabled,
        shouldUsePipeline = shouldUsePipeline,
        bypassReason = outputDecision.bypassReason,
        latestPipelineRequestedState = latestPipelineRequestedState,
        latestDisplayedFirstFrameState = latestDisplayedFirstFrameState,
        videoOutputRouter = videoOutputRouter,
    )
}

@Composable
private fun rememberVideoPlayerKeyboardModifier(
    rootModifier: Modifier,
    context: Context,
    playerState: VideoPlayerState,
    danmakuManager: DanmakuManager,
    audioManager: AudioManager,
    settingsScope: kotlinx.coroutines.CoroutineScope,
    uiState: VideoPlaybackUiState,
    isFullscreen: Boolean,
    isScreenLocked: Boolean,
    isInPipMode: Boolean,
    isPortraitFullscreen: Boolean,
    playerVisualWorkActive: Boolean,
    suppressTransientOverlaysForTransition: Boolean,
    danmakuComposerVisible: Boolean,
    landscapeCommentPanelVisible: Boolean,
    showEndDrawer: Boolean,
    showFullscreenRelatedDrawer: Boolean,
    likeStatusKnown: Boolean,
    playerViewRef: PlayerView?,
    videoSizeState: Pair<Int, Int>,
    onShowControls: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleLike: () -> Unit,
    onCoin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTriple: () -> Unit,
    onToggleScreenLock: () -> Unit,
    onPageSelect: (Int) -> Unit,
    onApplyPlaybackSpeed: (Float) -> Unit,
    captureScreenshot: (PlayerView, Int, Int, String) -> Unit,
    showPlayerFeedback: (String) -> Unit,
): Modifier {
    val inputDevicePolicy = com.android.purebilibili.core.ui.adaptive.resolveInputDevicePolicy(
        com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current,
    )
    if (!inputDevicePolicy.enableKeyboardNavigation) return rootModifier
    val keyboardShortcutOverrides = com.android.purebilibili.core.ui.adaptive.LocalKeyboardShortcutOverrides.current
    val theaterModeController = com.android.purebilibili.feature.video.screen.LocalTabletTheaterModeController.current
    val keyboardFocusHandle = rememberPlayerKeyboardFocusHandle(
        shouldRequestFocus = playerVisualWorkActive && !isInPipMode && !isPortraitFullscreen &&
            !suppressTransientOverlaysForTransition && !danmakuComposerVisible &&
            !landscapeCommentPanelVisible && !showEndDrawer && !showFullscreenRelatedDrawer,
    )
    return rootModifier
        .focusGroup()
        .playerKeyboardFocusTarget(keyboardFocusHandle)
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
                onShowControls = onShowControls,
                onToggleFullscreen = onToggleFullscreen,
                onToggleLike = onToggleLike,
                onCoin = onCoin,
                onToggleFavorite = onToggleFavorite,
                onTriple = onTriple,
                onToggleScreenLock = onToggleScreenLock,
                onPageSelect = onPageSelect,
                onApplyPlaybackSpeed = onApplyPlaybackSpeed,
                captureScreenshot = captureScreenshot,
                showPlayerFeedback = showPlayerFeedback,
            )
        }
        .focusable()
}

private class VideoPlayerRootSharedElementResult(
    val rootModifier: Modifier,
    val motionSpec: com.android.purebilibili.core.ui.transition.VideoSharedTransitionMotionSpec,
    val resolvedSharedElementBvid: String,
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun rememberVideoPlayerRootSharedElementResult(
    rootModifier: Modifier,
    bvid: String,
    sharedElementBvid: String,
    sourceRouteForSharedElement: String?,
    transitionEnabled: Boolean,
    @Suppress("UNUSED_PARAMETER") allowLivePlayerSharedElement: Boolean,
    @Suppress("UNUSED_PARAMETER") forceCoverDuringReturnAnimation: Boolean,
    @Suppress("UNUSED_PARAMETER") navigationHdrSurfaceRequired: Boolean,
    @Suppress("UNUSED_PARAMETER") sharedTransitionScope: SharedTransitionScope?,
    @Suppress("UNUSED_PARAMETER") animatedVisibilityScope: AnimatedVisibilityScope?,
    transitionAdaptiveInfo: com.android.purebilibili.core.ui.transition.VideoTransitionAdaptiveInfo,
): VideoPlayerRootSharedElementResult {
    val sharedTransitionSpeedSettings = LocalVideoSharedTransitionSpeedSettings.current
    val motionSpec = remember(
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
    return VideoPlayerRootSharedElementResult(
        rootModifier = rootModifier,
        motionSpec = motionSpec,
        resolvedSharedElementBvid = resolvedSharedElementBvid,
    )
}

@Stable
private class VideoPlayerRevealAndSurfaceState(
    val hasCurrentOutputFrameState: MutableState<Boolean>,
    val outputHandoffFrameState: MutableState<ImageBitmap?>,
    val coverBootstrapState: VideoPlayerCoverBootstrapState,
    val isFirstFrameRenderedState: MutableState<Boolean>,
    val hasStartedSmoothRevealState: MutableState<Boolean>,
    val hasSurfaceRevealSettledState: MutableState<Boolean>,
    val revealMotionSpec: VideoPlayerRevealMotionSpec,
    val playerSurfaceAlpha: State<Float>,
    val currentQualityId: Int,
    val requiresHdrSurface: Boolean,
    val useTextureSurface: Boolean,
    val surfaceCanCrossfade: Boolean,
    val effectiveSharedSurfaceVisible: Boolean,
    val outputReadyForCoverReveal: Boolean,
)

@Composable
private fun rememberVideoPlayerRevealAndSurfaceState(
    context: Context,
    currentPlaybackIdentity: String,
    player: Player,
    uiState: VideoPlaybackUiState,
    videoInputFormat: androidx.media3.common.Format?,
    forceCoverDuringReturnAnimation: Boolean,
    persistedRenderedFirstFrame: Boolean,
    shouldUseAnime4kPipeline: Boolean,
    anime4kFrameVisible: Boolean,
    keepCoverForManualStart: Boolean,
    preserveCurrentFrameOnFullscreenChange: Boolean,
    pageBackdropCapture: PlayerPageBackdropCapture,
    pageGlassSupported: Boolean,
    playerVisualWorkActive: Boolean,
    suppressTransientOverlaysForTransition: Boolean,
    showControlsProvider: () -> Boolean,
    observedIsPlayingProvider: () -> Boolean,
    isGestureVisibleProvider: () -> Boolean,
    gestureModeProvider: () -> VideoGestureMode,
    playerViewProvider: () -> PlayerView?,
    effectiveFlippedHorizontal: Boolean,
    effectiveFlippedVertical: Boolean,
    liveBackPreview: Boolean,
    isFullscreen: Boolean,
    hasUsedLiveBackPreviewTexture: Boolean,
    useTextureSurfaceForNavigation: Boolean,
    freeDragTexture: Boolean,
    sharedSurfaceVisible: Boolean,
    sharedTextureSurfaceVisible: Boolean,
): VideoPlayerRevealAndSurfaceState {
    val hasCurrentOutputFrameState = remember(currentPlaybackIdentity, player) {
        mutableStateOf(false)
    }
    val hasCurrentOutputFrame by hasCurrentOutputFrameState
    val outputHandoffFrameState = remember(currentPlaybackIdentity, player) {
        mutableStateOf<ImageBitmap?>(null)
    }
    val coverBootstrapState = remember(
        currentPlaybackIdentity,
        player,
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
            hasPersistedRenderedFirstFrame = persistedRenderedFirstFrame &&
                (!shouldUseAnime4kPipeline || anime4kFrameVisible),
            preserveCurrentFrameOnFullscreenChange = preserveCurrentFrameOnFullscreenChange,
            hasCurrentOutputFrame = hasCurrentOutputFrame,
        )
    }
    val isFirstFrameRenderedState = remember(currentPlaybackIdentity, player) {
        mutableStateOf(coverBootstrapState.isFirstFrameRendered)
    }
    PlayerPageBackdropCaptureEffect(
        capture = pageBackdropCapture,
        glassSupported = pageGlassSupported,
        visualWorkActive = playerVisualWorkActive,
        miniMode = MiniPlayerManager.getInstance(context).isMiniMode,
        overlaysSuppressed = suppressTransientOverlaysForTransition,
        requestCapture = {
            showControlsProvider() || !observedIsPlayingProvider() ||
                (isGestureVisibleProvider() &&
                    (gestureModeProvider() == VideoGestureMode.Brightness ||
                        gestureModeProvider() == VideoGestureMode.Volume))
        },
        hasTextureView = { playerViewProvider()?.videoSurfaceView is TextureView },
    )
    val hasStartedSmoothRevealState = remember(currentPlaybackIdentity, player) {
        mutableStateOf(coverBootstrapState.hasStartedSmoothReveal)
    }
    val hasSurfaceRevealSettledState = remember(currentPlaybackIdentity, player) {
        mutableStateOf(coverBootstrapState.hasStartedSmoothReveal)
    }
    val reduceRevealMotion = rememberSystemReduceMotion()
    val revealMotionSpec = remember(reduceRevealMotion) {
        resolveVideoPlayerRevealMotionSpec(reducedMotion = reduceRevealMotion)
    }
    val surfaceRevealSpec = remember(
        forceCoverDuringReturnAnimation,
        keepCoverForManualStart,
        hasStartedSmoothRevealState.value,
    ) {
        resolveVideoPlayerSurfaceRevealSpec(
            forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
            shouldKeepCoverForManualStart = keepCoverForManualStart,
            hasStartedSmoothReveal = hasStartedSmoothRevealState.value,
        )
    }
    val playerSurfaceAlpha = key(currentPlaybackIdentity, player) {
        animateFloatAsState(
            targetValue = surfaceRevealSpec.alpha,
            animationSpec = if (LocalComponentMotionEnabled.current) {
                tween(revealMotionSpec.surfaceRevealDurationMillis)
            } else snap(),
            label = "playerSurfaceAlpha",
        )
    }
    val currentQualityId = (uiState as? VideoPlaybackUiState.Success)?.currentQuality ?: 0
    val requiresHdrSurface = requiresHdrSurfaceOutput(
        currentQualityId = currentQualityId,
        colorTransfer = videoInputFormat?.colorInfo?.colorTransfer ?: 0,
    )
    val useTextureSurface = shouldUsePlayerPageTexture(
        hdr = requiresHdrSurface,
        // 平板分栏、竖屏同窗全屏以及手机连续横竖屏切换共用同一 SDR TextureView 输出：
        // 支持纯 GPU 旋转/缩放变形与切换前同步抓帧垫底，避免跨宿主迁移 SurfaceView 闪黑；HDR 仍由 !hdr 严格保留 SurfaceView。
        inWindowFullscreenHost = !shouldUseAnime4kPipeline && (
            LocalLargeScreenInWindowFullscreenMotion.current != null ||
                com.android.purebilibili.feature.video.screen.LocalPortraitInWindowFullscreenMotion.current != null ||
                com.android.purebilibili.feature.video.screen.LocalContinuousPlayerCollapseMotionSupport.current != null
            ),
        glassSupported = pageGlassSupported,
        existingTextureRequest = shouldUseTextureSurfaceForFlip(
            isFlippedHorizontal = effectiveFlippedHorizontal,
            isFlippedVertical = effectiveFlippedVertical,
            // 整个 SDR 详情会话保持已选定的 TextureView，进出全屏不再翻转回 SurfaceView，
            // 避免触发 key(useTextureSurface) 走 onRelease 销毁重建 PlayerView 导致短暂黑屏。
            liveBackPreview = liveBackPreview || hasUsedLiveBackPreviewTexture,
            navigationTransformEnabled = useTextureSurfaceForNavigation,
            requiresHdrSurfaceOutput = requiresHdrSurface,
        ),
    )
    val surfaceCanCrossfade = canSurfaceParticipateInAlphaCrossfade(
        usesTextureSurface = useTextureSurface,
    )
    val effectiveSharedSurfaceVisible = sharedSurfaceVisible || (
        sharedTextureSurfaceVisible &&
            useTextureSurface &&
            !shouldUseAnime4kPipeline &&
            isFirstFrameRenderedState.value
        )
    val sharedLiveTextureState = com.android.purebilibili.navigation3.LocalNavigationSharedLiveTextureState.current
    val liveTextureMorphReady = !isFullscreen &&
        !keepCoverForManualStart &&
        sharedTextureSurfaceVisible &&
        useTextureSurface &&
        !shouldUseAnime4kPipeline &&
        isFirstFrameRenderedState.value &&
        hasCurrentOutputFrameState.value
    SideEffect {
        if (sharedLiveTextureState != null) {
            sharedLiveTextureState.active = liveTextureMorphReady
        }
    }
    DisposableEffect(sharedLiveTextureState) {
        onDispose {
            if (sharedLiveTextureState != null) {
                sharedLiveTextureState.active = false
            }
        }
    }
    return VideoPlayerRevealAndSurfaceState(
        hasCurrentOutputFrameState = hasCurrentOutputFrameState,
        outputHandoffFrameState = outputHandoffFrameState,
        coverBootstrapState = coverBootstrapState,
        isFirstFrameRenderedState = isFirstFrameRenderedState,
        hasStartedSmoothRevealState = hasStartedSmoothRevealState,
        hasSurfaceRevealSettledState = hasSurfaceRevealSettledState,
        revealMotionSpec = revealMotionSpec,
        playerSurfaceAlpha = playerSurfaceAlpha,
        currentQualityId = currentQualityId,
        requiresHdrSurface = requiresHdrSurface,
        useTextureSurface = useTextureSurface,
        surfaceCanCrossfade = surfaceCanCrossfade,
        effectiveSharedSurfaceVisible = effectiveSharedSurfaceVisible,
        // 仅控制封面层，保留 PlayerView 的绑定和可见性，让新纹理能接收首帧。
        outputReadyForCoverReveal = canRevealFreeDragOutput(
            surfaceVisible = effectiveSharedSurfaceVisible,
            waitForTexture = freeDragTexture && useTextureSurface && !sharedSurfaceVisible,
            currentFrame = hasCurrentOutputFrame,
            handoffFrame = outputHandoffFrameState.value != null,
        ),
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun BoxScope.VideoPlayerCoverAndRevealHost(
    bvid: String,
    requestCid: Long,
    currentPlaybackIdentity: String,
    player: Player,
    uiState: VideoPlaybackUiState,
    resolvedSharedElementBvid: String,
    coverUrl: String,
    stationaryListCoverUrl: String,
    stationaryListCoverCacheKey: String,
    stationaryListCoverDecodeWidthPx: Int,
    stationaryListCoverDecodeHeightPx: Int,
    hasCurrentOutputFrame: Boolean,
    isPlayerSurfaceReady: Boolean,
    isFirstFrameRendered: Boolean,
    hasStartedSmoothReveal: Boolean,
    onHasStartedSmoothRevealChange: (Boolean) -> Unit,
    hasSurfaceRevealSettled: Boolean,
    onHasSurfaceRevealSettledChange: (Boolean) -> Unit,
    effectiveSharedSurfaceVisible: Boolean,
    forceCoverDuringReturnAnimation: Boolean,
    keepCoverForManualStart: Boolean,
    autoPlayOnOpenEnabled: Boolean,
    hasManualStartPlaybackIntent: Boolean,
    sourceRouteForSharedElement: String?,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    isVerticalVideo: Boolean,
    isInPipMode: Boolean,
    transitionAdaptiveInfo: com.android.purebilibili.core.ui.transition.VideoTransitionAdaptiveInfo,
    surfaceCanCrossfade: Boolean,
    surfaceRevealDurationMillis: Int,
    playerSurfaceAlpha: State<Float>,
    coverLayerZIndex: Float,
    transitionEnabled: Boolean,
    preserveSourceCardCornerDuringSharedReturn: Boolean,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    livePlayerSharedTransitionMotionSpec: com.android.purebilibili.core.ui.transition.VideoSharedTransitionMotionSpec,
    playerContentModifier: Modifier,
    pageGlassSupported: Boolean,
    pageBackdropCapture: PlayerPageBackdropCapture,
    manualStartAvailable: Boolean,
    playFromManualStartCover: () -> Unit,
    statusBarBackdrop: com.android.purebilibili.feature.video.ui.overlay.InlineVideoStatusBarState?,
    showControlsState: MutableState<Boolean>,
    hasAutoHiddenControlsForCurrentVideo: MutableState<Boolean>,
    observedIsPlaying: Boolean,
    seekSliderMovingProvider: () -> Boolean,
    suppressTransientOverlaysForTransition: Boolean,
    controlsVisibleProvider: () -> Boolean,
    mediaSwitchMotionState: PlayerMediaSwitchMotionState? = null,
    reducedMotionProvider: () -> Boolean = { false },
) {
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
    val currentCoverUrl = if (useStationaryListCover) {
        stationaryListCover
    } else {
        FormatUtils.fixImageUrl(rawCoverUrl)
    }
    val openingCoverPainter = rememberVideoDetailOpeningCoverImage(bvid)?.painter
    val entryCover = com.android.purebilibili.feature.video.LocalVideoDetailEntryCover.current
        ?.takeIf { it.bvid == bvid }
    ReportVideoDetailEntryFrame(
        entryCover,
        uiState is VideoPlaybackUiState.Success && hasCurrentOutputFrame && hasSurfaceRevealSettled &&
            isPlayerSurfaceReady && !forceCoverDuringReturnAnimation && !keepCoverForManualStart,
    )

    val canRevealFirstFrame = isPlayerSurfaceReady && shouldCommitSmoothCoverReveal(
        isPlaybackConfirmed = uiState is VideoPlaybackUiState.Success,
        isFirstFrameRendered = isFirstFrameRendered,
        forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
        shouldKeepCoverForManualStart = keepCoverForManualStart,
    )
    VideoPlayerSmoothCoverRevealEffects(
        currentPlaybackIdentity = currentPlaybackIdentity,
        player = player,
        bvid = bvid,
        canRevealFirstFrame = canRevealFirstFrame,
        isFirstFrameRenderedProvider = { isFirstFrameRendered },
        hasStartedSmoothReveal = hasStartedSmoothReveal,
        onHasStartedSmoothRevealChange = onHasStartedSmoothRevealChange,
        hasSurfaceRevealSettled = hasSurfaceRevealSettled,
        onHasSurfaceRevealSettledChange = onHasSurfaceRevealSettledChange,
        isPlayerSurfaceReady = isPlayerSurfaceReady,
        forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
        keepCoverForManualStart = keepCoverForManualStart,
        playerSurfaceAlpha = playerSurfaceAlpha,
    )
    val isSurfaceRevealSettling = hasStartedSmoothReveal && !hasSurfaceRevealSettled
    val holdEntryCoverUnderlay = !effectiveSharedSurfaceVisible || !isPlayerSurfaceReady || shouldHoldEntryCoverUnderlay(
        isFirstFrameRendered = isFirstFrameRendered,
        forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
        shouldKeepCoverForManualStart = keepCoverForManualStart,
        hasStartedSmoothReveal = hasStartedSmoothReveal,
        isSurfaceRevealSettling = isSurfaceRevealSettling,
    )
    val showCover = holdEntryCoverUnderlay
    val coverPresentation = rememberVideoPlayerCoverPresentation(
        bvid = bvid,
        requestCid = requestCid,
        player = player,
        showCover = showCover,
        keepCoverForManualStart = keepCoverForManualStart,
        autoPlayOnOpenEnabled = autoPlayOnOpenEnabled,
        hasManualStartPlaybackIntent = hasManualStartPlaybackIntent,
        sourceRouteForSharedElement = sourceRouteForSharedElement,
        forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
        isFullscreen = isFullscreen,
        isPortraitFullscreen = isPortraitFullscreen,
        isVerticalVideo = isVerticalVideo,
        transitionAdaptiveInfo = transitionAdaptiveInfo,
        holdEntryCoverUnderlay = holdEntryCoverUnderlay,
        surfaceCanCrossfade = surfaceCanCrossfade,
        surfaceRevealDurationMillis = surfaceRevealDurationMillis,
        transitionEnabled = transitionEnabled,
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        currentCoverUrl = currentCoverUrl,
        openingCoverPainter = openingCoverPainter,
        entryCover = entryCover,
    )
    val coverVisibility = coverPresentation.coverVisibility
    VideoPlayerCoverLayer(
        coverVisibility = coverVisibility,
        disableCoverFadeAnimation = !coverPresentation.coverMotionSpec.shouldAnimateFade,
        coverMotionSpec = coverPresentation.coverMotionSpec,
        coverLayerZIndex = coverLayerZIndex,
        videoSharedTransitionVisualSpec = coverPresentation.visualSpec,
        preserveSourceCardCornerDuringSharedReturn = preserveSourceCardCornerDuringSharedReturn,
        coverOverlaySharedBoundsEnabled = coverPresentation.coverOverlaySharedBoundsEnabled,
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        bvid = bvid,
        forcedReturnCoverSharedElementSourceRoute = coverPresentation.forcedReturnCoverSharedElementSourceRoute,
        coverOverlaySharedTransitionMotionSpec = livePlayerSharedTransitionMotionSpec,
        playerContentModifier = playerContentModifier,
        pageGlassSupported = pageGlassSupported,
        pageBackdropCapture = pageBackdropCapture,
        coverFillsViewport = coverPresentation.entryPresentationSpec.fillCoverViewport ||
            (!isVerticalVideo && !isFullscreen && !forceCoverDuringReturnAnimation),
        entryPresentationSpec = coverPresentation.entryPresentationSpec,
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
        mediaSwitchMotionState = mediaSwitchMotionState,
        reducedMotionProvider = reducedMotionProvider,
    )
    VideoPlayerStartupChromeEffect(
        player = player,
        showControlsState = showControlsState,
        hasAutoHiddenControlsForCurrentVideo = hasAutoHiddenControlsForCurrentVideo,
        isFirstFrameRendered = { isFirstFrameRendered },
        forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
        observedIsPlaying = observedIsPlaying,
        seekSliderMoving = seekSliderMovingProvider,
        suppressTransientOverlaysForTransition = suppressTransientOverlaysForTransition,
    )
    PlaybackResumeFeedback(
        mediaKey = (uiState as? VideoPlaybackUiState.Success)?.info?.let { "${it.bvid}:${it.cid}" },
        ready = !keepCoverForManualStart && !showCover &&
            coverVisibility.isIdle && !coverVisibility.currentState &&
            !suppressTransientOverlaysForTransition && !forceCoverDuringReturnAnimation &&
            !isInPipMode && !isPortraitFullscreen,
        fullscreen = isFullscreen,
        controlsVisibleProvider = controlsVisibleProvider,
    )
}

@Stable
private class VideoPlayerManualStartState(
    val autoPlayOnOpenEnabled: Boolean,
    val hasManualStartPlaybackIntent: Boolean,
    val manualStartPending: Boolean,
    val sourceRefreshError: VideoPlaybackUiState.Error?,
    val mediaSourceFailed: Boolean,
    val loadFailed: Boolean,
    val manualStartAvailable: Boolean,
    val playFromManualStartCover: () -> Unit,
    val keepCoverForManualStart: Boolean,
)

@Composable
private fun rememberVideoPlayerManualStartState(
    context: Context,
    bvid: String,
    requestCid: Long,
    playbackIdentityBvid: String?,
    playbackIdentityCid: Long?,
    currentPlaybackIdentity: String,
    player: Player,
    uiState: VideoPlaybackUiState,
    observedPlayWhenReady: Boolean,
    observedIsPlaying: Boolean,
    hasPlayedCurrentMedia: Boolean,
): VideoPlayerManualStartState {
    val autoPlayOnOpenEnabled by remember(context) {
        SettingsManager.getClickToPlay(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) { SettingsManager.getClickToPlaySync(context) },
    )
    val currentMediaPrepared = playbackIdentityBvid == bvid &&
        (requestCid <= 0L || playbackIdentityCid == requestCid)
    var hasManualStartPlaybackIntent by remember(currentPlaybackIdentity, player) {
        mutableStateOf(
            currentMediaPrepared && player.mediaItemCount > 0 &&
                (observedPlayWhenReady || observedIsPlaying),
        )
    }
    LaunchedEffect(currentMediaPrepared, observedPlayWhenReady, observedIsPlaying) {
        if (currentMediaPrepared && (observedPlayWhenReady || observedIsPlaying)) {
            hasManualStartPlaybackIntent = true
        }
    }
    var manualStartPending by remember(bvid, requestCid, player) {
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
            playPlayerFromUserAction(player)
        } else if (!loadFailed) {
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
        currentPositionMs = player.currentPosition,
        autoPlayEnabled = autoPlayOnOpenEnabled,
        hasManualStartPlaybackIntent = hasManualStartPlaybackIntent,
        hasPlayedCurrentMedia = hasPlayedCurrentMedia,
    )
    return VideoPlayerManualStartState(
        autoPlayOnOpenEnabled = autoPlayOnOpenEnabled,
        hasManualStartPlaybackIntent = hasManualStartPlaybackIntent,
        manualStartPending = manualStartPending,
        sourceRefreshError = sourceRefreshError,
        mediaSourceFailed = mediaSourceFailed,
        loadFailed = loadFailed,
        manualStartAvailable = manualStartAvailable,
        playFromManualStartCover = playFromManualStartCover,
        keepCoverForManualStart = keepCoverForManualStart,
    )
}

private fun startVideoPlayerLongPressSpeedGesture(
    context: Context,
    player: Player,
    settingsScope: kotlinx.coroutines.CoroutineScope,
    haptic: HapticFeedback,
    isScreenLocked: Boolean,
    isMultiTouchActive: Boolean,
    longPressSpeed: Float,
    currentAudioQuality: Int,
    longPressSpeedLockEnabled: Boolean,
    playerInteractionSettings: PlayerInteractionSettings,
    hasShownLongPressSpeedLockHintLocally: Boolean,
    onMarkLongPressSpeedLockHintShown: () -> Unit,
    hasShownHiResCompatHint: Boolean,
    onMarkHiResCompatHintShown: () -> Unit,
    showPlayerFeedback: (String) -> Unit,
    longPressGestureState: VideoPlayerLongPressGestureState,
    longPressSlideSession: LongPressSlideSpeedSessionState,
    dragGestureState: VideoPlayerDragGestureState,
    sharedSeekSessionState: MutableState<PlaybackSeekSessionState>,
    originalPlaybackParametersProvider: () -> PlaybackParameters,
    onOriginalPlaybackParametersChange: (PlaybackParameters) -> Unit,
    onLongPressSpeedHintDismissedChange: (Boolean) -> Unit,
    onLongPressSpeedFeedbackVisibleChange: (Boolean) -> Unit,
    startOffset: Offset?,
) {
    if (
        !shouldEnableLongPressSpeedGesture(
            isScreenLocked = isScreenLocked,
            isMultiTouchActive = isMultiTouchActive,
        )
    ) {
        return
    }
    val startDecision = resolveLongPressSpeedStartDecision(
        currentPlaybackParameters = player.playbackParameters,
        previousOriginalPlaybackParameters = originalPlaybackParametersProvider(),
        longPressSpeedLocked = longPressGestureState.longPressSpeedLocked.value,
        requestedSpeed = longPressSpeed,
        currentAudioQuality = currentAudioQuality,
    )
    onOriginalPlaybackParametersChange(startDecision.originalPlaybackParameters)
    longPressGestureState.longPressSpeedLockedAtGestureStart.value =
        longPressGestureState.longPressSpeedLocked.value
    if (startDecision.clearExistingLock) {
        longPressGestureState.longPressSpeedLocked.value = false
    }
    val appliedSpeed = startDecision.targetPlaybackParameters.speed
    longPressGestureState.effectiveLongPressSpeed.value = appliedSpeed
    longPressGestureState.longPressSlideBaseSpeed.value = appliedSpeed
    longPressSlideSession.onLongPressStart(
        appliedSpeed = appliedSpeed,
        nowMs = android.os.SystemClock.elapsedRealtime(),
    )
    player.playbackParameters = startDecision.targetPlaybackParameters
    if (!longPressSpeedLockEnabled && !hasShownLongPressSpeedLockHintLocally &&
        !playerInteractionSettings.longPressSpeedLockHintShown
    ) {
        onMarkLongPressSpeedLockHintShown()
        settingsScope.launch {
            SettingsManager.setLongPressSpeedLockHintShown(context, true)
        }
    }
    if (
        shouldShowHiResLongPressCompatHint(
            requestedSpeed = longPressSpeed,
            effectiveSpeed = appliedSpeed,
            hasShownHint = hasShownHiResCompatHint,
        )
    ) {
        onMarkHiResCompatHintShown()
        showPlayerFeedback("当前音源已降低长按倍速，以降低失真")
        settingsScope.launch {
            SettingsManager.setHiResLongPressCompatHintShown(context, true)
        }
    }
    longPressGestureState.isLongPressing.value = true
    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
    dragGestureState.totalDragDistanceY.value = 0f
    dragGestureState.totalDragDistanceX.value = 0f
    longPressGestureState.longPressSpeedStartedAtMs.value = android.os.SystemClock.elapsedRealtime()
    longPressGestureState.longPressSpeedStartX.value = startOffset?.x ?: -1f
    longPressGestureState.longPressSpeedStartY.value = startOffset?.y ?: -1f
    onLongPressSpeedHintDismissedChange(false)
    onLongPressSpeedFeedbackVisibleChange(true)
    dragGestureState.gestureMode.value = VideoGestureMode.None
    dragGestureState.isGestureVisible.value = false
    dragGestureState.dragStartX.value = -1f
    sharedSeekSessionState.value = resetPlaybackSeekSessionForActivePlayback(
        state = sharedSeekSessionState.value,
        playbackPositionMs = player.currentPosition,
    )
    Logger.d("VideoPlayerSection") {
        "⏩ LongPress: speed ${appliedSpeed}x (requested=${longPressSpeed}x, audio=$currentAudioQuality)"
    }
}

private fun unlockVideoPlayerLongPressSpeed(
    player: Player,
    haptic: HapticFeedback,
    longPressGestureState: VideoPlayerLongPressGestureState,
    longPressSlideSession: LongPressSlideSpeedSessionState,
    dragGestureState: VideoPlayerDragGestureState,
    originalPlaybackParameters: PlaybackParameters,
    currentLongPressSpeedLockFeedbackEnabled: Boolean,
    showPlayerFeedback: (String) -> Unit,
    onLongPressSpeedFeedbackVisibleChange: (Boolean) -> Unit,
) {
    if (!longPressGestureState.longPressSpeedLocked.value) return
    longPressGestureState.longPressSpeedLocked.value = false
    longPressGestureState.longPressSpeedLockedAtGestureStart.value = false
    longPressGestureState.lockedLongPressSpeed.value = originalPlaybackParameters.speed
    player.playbackParameters = originalPlaybackParameters
    longPressGestureState.isLongPressing.value = false
    longPressSlideSession.onLongPressEnd(restoredSpeed = originalPlaybackParameters.speed)
    onLongPressSpeedFeedbackVisibleChange(false)
    dragGestureState.totalDragDistanceY.value = 0f
    dragGestureState.totalDragDistanceX.value = 0f
    longPressGestureState.longPressSpeedStartedAtMs.value = 0L
    longPressGestureState.longPressSpeedStartX.value = -1f
    longPressGestureState.longPressSpeedStartY.value = -1f
    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureEnd)
    if (currentLongPressSpeedLockFeedbackEnabled) {
        showPlayerFeedback("已解除倍速锁定")
    }
    Logger.d("VideoPlayerSection") {
        "🔓 LongPress unlocked: speed ${originalPlaybackParameters.speed}x"
    }
}

private fun finishVideoPlayerLongPressSpeedGesture(
    player: Player,
    longPressGestureState: VideoPlayerLongPressGestureState,
    longPressSlideSession: LongPressSlideSpeedSessionState,
    dragGestureState: VideoPlayerDragGestureState,
    sharedSeekSessionState: MutableState<PlaybackSeekSessionState>,
    originalPlaybackParameters: PlaybackParameters,
    onLongPressSpeedFeedbackVisibleChange: (Boolean) -> Unit,
    gestureEnded: Boolean,
) {
    if (!longPressGestureState.isLongPressing.value) return
    val isLocked = longPressGestureState.longPressSpeedLocked.value
    val restoredOriginal = shouldRestorePlaybackParametersAfterLongPressRelease(
        wasLongPressing = true,
        longPressSpeedLocked = isLocked,
        gestureEnded = gestureEnded,
    )
    if (restoredOriginal) {
        player.playbackParameters = originalPlaybackParameters
    }
    longPressGestureState.isLongPressing.value = false
    longPressGestureState.longPressSpeedLockedAtGestureStart.value = false
    longPressSlideSession.onLongPressEnd(
        restoredSpeed = if (restoredOriginal) originalPlaybackParameters.speed else null,
    )
    onLongPressSpeedFeedbackVisibleChange(false)
    dragGestureState.totalDragDistanceY.value = 0f
    dragGestureState.totalDragDistanceX.value = 0f
    longPressGestureState.longPressSpeedStartedAtMs.value = 0L
    longPressGestureState.longPressSpeedStartX.value = -1f
    longPressGestureState.longPressSpeedStartY.value = -1f
    if (dragGestureState.gestureMode.value != VideoGestureMode.Seek) {
        dragGestureState.gestureMode.value = VideoGestureMode.None
        dragGestureState.isGestureVisible.value = false
        dragGestureState.dragStartX.value = -1f
        sharedSeekSessionState.value = resetPlaybackSeekSessionForActivePlayback(
            state = sharedSeekSessionState.value,
            playbackPositionMs = player.currentPosition,
        )
    }
    Logger.d("VideoPlayerSection") {
        if (isLocked) {
            "🔒 LongPress locked: speed ${longPressGestureState.lockedLongPressSpeed.value}x"
        } else {
            "⏹️ LongPress released: speed ${originalPlaybackParameters.speed}x"
        }
    }
}

private data class VideoPlayerCoverPresentation(
    val visualSpec: VideoSharedTransitionVisualSpec,
    val entryPresentationSpec: VideoPlayerEntryPresentationSpec,
    val coverMotionSpec: VideoPlayerCoverMotionSpec,
    val coverOverlaySharedBoundsEnabled: Boolean,
    val forcedReturnCoverSharedElementSourceRoute: String?,
    val coverVisibility: MutableTransitionState<Boolean>,
)

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
private fun rememberVideoPlayerCoverPresentation(
    bvid: String,
    requestCid: Long,
    player: Player,
    showCover: Boolean,
    keepCoverForManualStart: Boolean,
    autoPlayOnOpenEnabled: Boolean,
    hasManualStartPlaybackIntent: Boolean,
    sourceRouteForSharedElement: String?,
    forceCoverDuringReturnAnimation: Boolean,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    isVerticalVideo: Boolean,
    transitionAdaptiveInfo: com.android.purebilibili.core.ui.transition.VideoTransitionAdaptiveInfo,
    holdEntryCoverUnderlay: Boolean,
    surfaceCanCrossfade: Boolean,
    surfaceRevealDurationMillis: Int,
    transitionEnabled: Boolean,
    sharedTransitionScope: androidx.compose.animation.SharedTransitionScope?,
    animatedVisibilityScope: androidx.compose.animation.AnimatedVisibilityScope?,
    currentCoverUrl: String,
    openingCoverPainter: Painter?,
    entryCover: VideoDetailEntryCover?,
): VideoPlayerCoverPresentation {
    val videoSharedPlaybackIntent = remember(
        keepCoverForManualStart,
        autoPlayOnOpenEnabled,
        hasManualStartPlaybackIntent,
    ) {
        val coverFirstBySetting = !autoPlayOnOpenEnabled && !hasManualStartPlaybackIntent
        if (keepCoverForManualStart || coverFirstBySetting) {
            VideoSharedTransitionPlaybackIntent.CoverFirst
        } else {
            resolveVideoSharedTransitionPlaybackIntent(clickToPlayEnabled = autoPlayOnOpenEnabled)
        }
    }
    val transitionSourceCornerDp = LocalVideoCardTransitionBackgroundState.current.sourceCornerDpProvider()
    val visualSpec = remember(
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
        visualSpec.targetMode,
    ) {
        resolveVideoPlayerEntryPresentationSpec(
            shouldKeepCoverForManualStart = keepCoverForManualStart,
            forceCoverDuringReturnAnimation = forceCoverDuringReturnAnimation,
            isVerticalVideo = isVerticalVideo,
            targetMode = visualSpec.targetMode,
        )
    }
    // 换片的封面和输出共用同一进度；首帧揭开仍由原有 surface 时序负责。
    val suppressCoverFade = !LocalComponentMotionEnabled.current || forceCoverDuringReturnAnimation ||
        visualSpec.suppressCoverFade || holdEntryCoverUnderlay
    val coverMotionSpec = remember(
        suppressCoverFade,
        holdEntryCoverUnderlay,
        surfaceCanCrossfade,
        surfaceRevealDurationMillis,
    ) {
        resolveVideoPlayerCoverMotionSpec(
            forceCoverDuringReturnAnimation = suppressCoverFade,
            holdEntryCoverUnderlay = holdEntryCoverUnderlay,
            surfaceRevealDurationMillis = surfaceRevealDurationMillis,
            surfaceCanCrossfade = surfaceCanCrossfade,
        )
    }
    val coverOverlaySharedBoundsEnabled = shouldEnableCoverOverlaySharedBounds(
        useCoverOverlaySharedBounds = entryPresentationSpec.coverUsesSharedBounds,
        transitionEnabled = transitionEnabled,
        hasSharedTransitionScope = sharedTransitionScope != null,
        hasAnimatedVisibilityScope = animatedVisibilityScope != null,
        sourceRoute = sourceRouteForSharedElement,
    )
    val forcedReturnCoverSharedElementSourceRoute = resolveForcedReturnCoverSharedElementSourceRoute(
        sourceRouteForSharedElement
    )
    val hasCoverContent = currentCoverUrl.isNotEmpty() || openingCoverPainter != null ||
        entryCover?.painter != null ||
        entryPresentationSpec.showManualStartPlayButton
    val coverVisibility = remember(bvid, requestCid, player) {
        MutableTransitionState(showCover && hasCoverContent)
    }
    coverVisibility.targetState = showCover && hasCoverContent
    return VideoPlayerCoverPresentation(
        visualSpec = visualSpec,
        entryPresentationSpec = entryPresentationSpec,
        coverMotionSpec = coverMotionSpec,
        coverOverlaySharedBoundsEnabled = coverOverlaySharedBoundsEnabled,
        forcedReturnCoverSharedElementSourceRoute = forcedReturnCoverSharedElementSourceRoute,
        coverVisibility = coverVisibility,
    )
}

@Composable
private fun BoxScope.VideoPlayerInteractiveFeedbackOverlays(
    context: Context,
    settingsScope: kotlinx.coroutines.CoroutineScope,
    state: VideoPlayerSectionState,
    actions: VideoPlayerSectionActions,
    uiState: VideoPlaybackUiState,
    tabletopMediaModifier: Modifier,
    tabletopPlayback: Boolean,
    pageGlassSupported: Boolean,
    pageBackdropCapture: PlayerPageBackdropCapture,
    subtitleControls: VideoPlayerSubtitleControls,
    playerInteractionSettings: PlayerInteractionSettings,
    showControls: Boolean,
    showControlsState: MutableState<Boolean>,
    endDrawerReservedWidthProvider: () -> Dp,
    measuredPlayerViewportSize: MutableState<IntSize>,
    measuredBottomControlsHeightPx: Int,
    persistentChapterBarHeightPx: Int,
    shouldShowSeekIndicator: Boolean,
    shouldShowLevelIndicator: Boolean,
    seekTargetTimeProvider: () -> Long,
    startPositionProvider: () -> Long,
    gestureMode: VideoGestureMode,
    gesturePercentProvider: () -> Float,
    isScreenLocked: Boolean,
    isGestureVisible: Boolean,
    swipeToFullscreenHintFractionProvider: () -> Float,
    seekCancelPending: Boolean,
    seekFeedbackGeneration: Long,
    seekFeedbackVisible: Boolean,
    seekFeedbackText: String?,
    onHideSeekFeedback: () -> Unit,
    gestureMotionSpec: VideoGestureMotionSpec,
    uiLayoutPolicy: VideoPlayerUiLayoutPolicy,
    jumpAheadCandidate: JumpAheadCandidate?,
    jumpAheadGeneration: Long,
    doubleTapJumpAheadEnabled: Boolean,
    seekSceneHaptic: HapticFeedback,
    commitExplicitSeek: (Long) -> Unit,
    onClearJumpAheadCandidate: () -> Unit,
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
    fullscreenDrawerVideos: List<com.android.purebilibili.data.model.response.RelatedVideo>,
    fullscreenDrawerQueue: List<com.android.purebilibili.feature.video.player.PlaylistItem>,
    twoFingerSpeedFeedbackVisible: Boolean,
    twoFingerFeedbackSpeed: Float,
    twoFingerSpeedMode: TwoFingerSpeedGestureMode,
    overlayDrawerHazeState: HazeState,
    zoomSnapHintText: String?,
    isMultiTouchActive: Boolean,
    scaleProvider: () -> Float,
    pinchZoomSnapAndBadgeEnabled: Boolean,
    onRestorePicture: () -> Unit,
    longPressSpeedLockEnabled: Boolean,
    isLongPressing: Boolean,
    longPressSpeedLocked: Boolean,
    longPressSpeedLockSensitivity: LongPressSpeedLockSensitivityPolicy,
    longPressSpeedHintDismissed: Boolean,
    longPressSpeedHintHidden: Boolean,
    longPressSpeedHintStyle: com.android.purebilibili.core.store.LongPressSpeedHintStyle,
    longPressSlideSession: LongPressSlideSpeedSessionState,
    effectiveLongPressSpeedProvider: () -> Float,
    longPressSpeedHintScale: Float,
    longPressSpeedHintAlpha: Float,
    longPressSpeedHintCloseEnabled: Boolean,
    longPressSpeedSlideMode: LongPressSpeedSlideMode,
    onDismissLongPressSpeedHint: () -> Unit,
    showLongPressSpeedLockHint: Boolean,
    onEnableLongPressSpeedLock: () -> Unit,
    onDismissLongPressSpeedLockForever: () -> Unit,
) {
    val playerState = state.playerState
    val bvid = state.bvid
    val isFullscreen = state.isFullscreen
    val isInPipMode = state.isInPipMode
    val isPortraitFullscreen = state.isPortraitFullscreen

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
            isAudioOnly = state.isAudioOnly,
            suppressSubtitleOverlay = state.suppressSubtitleOverlay,
            isFullscreen = isFullscreen,
            controlsVisibleProvider = { showControls && !tabletopPlayback },
            endDrawerReservedWidthProvider = endDrawerReservedWidthProvider,
            playerViewportSizeState = measuredPlayerViewportSize,
            bottomControlsHeightPx = if (tabletopPlayback) 0 else measuredBottomControlsHeightPx,
            persistentBottomOverlayHeightProvider = { if (tabletopPlayback) 0 else persistentChapterBarHeightPx },
        )
    }

    VideoPlayerGestureFeedback(
        tabletopMediaModifier = tabletopMediaModifier,
        tabletopPlayback = tabletopPlayback,
        showSeekPreview = shouldShowSeekIndicator,
        showLevelIndicator = shouldShowLevelIndicator,
        videoshotData = state.videoshotData,
        player = playerState.player,
        isPortraitFullscreen = isPortraitFullscreen,
        seekTargetTime = seekTargetTimeProvider,
        startPosition = startPositionProvider,
        compact = !isFullscreen || uiLayoutPolicy.compactWindowHeight || tabletopPlayback,
        gestureMode = gestureMode,
        gesturePercent = gesturePercentProvider,
        pageBackdropCapture = pageBackdropCapture,
        pageGlassSupported = pageGlassSupported,
    )

    VideoPlayerResumeAndSeekFeedbackOverlays(
        bvid = bvid,
        uiState = uiState,
        player = playerState.player,
        isFullscreen = isFullscreen,
        isInPipMode = isInPipMode,
        isAudioOnly = state.isAudioOnly,
        isScreenLocked = isScreenLocked,
        danmakuHostActive = state.danmakuHostActive,
        forceCoverOnly = state.forceCoverOnly,
        liveBackPreview = state.liveBackPreview,
        suppressTransientOverlaysForTransition = state.suppressTransientOverlaysForTransition,
        showControls = showControls,
        isGestureVisible = isGestureVisible,
        landscapeCommentPanelVisible = state.landscapeCommentPanelVisible,
        danmakuComposerVisible = state.danmakuComposerVisible,
        gestureMode = gestureMode,
        swipeToFullscreenHintFraction = swipeToFullscreenHintFractionProvider,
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
        onHideSeekFeedback = onHideSeekFeedback,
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
        onClearCandidate = onClearJumpAheadCandidate,
    )

    VideoPlayerUpNextAndDrawerOverlays(
        bvid = bvid,
        uiState = uiState,
        isFullscreen = isFullscreen,
        isPortraitFullscreen = isPortraitFullscreen,
        isInPipMode = isInPipMode,
        isScreenLocked = isScreenLocked,
        controlsVisible = showControlsState,
        hasBottomCenterHintSpace = hasBottomCenterHintSpace,
        fullscreenSwipeUpMoreEnabled = fullscreenSwipeUpMoreEnabled,
        showFullscreenRelatedDrawer = showFullscreenRelatedDrawer,
        onShowFullscreenRelatedDrawerChange = onShowFullscreenRelatedDrawerChange,
        playbackCompletionBehavior = playbackCompletionBehavior,
        endScreenNextCountdownEnabled = endScreenNextCountdownEnabled,
        endScreenCountdownDismissed = endScreenCountdownDismissed,
        onDismissEndScreenCountdown = onDismissEndScreenCountdown,
        endScreenNextVideo = endScreenNextVideo,
        endScreenCountdownSeconds = endScreenCountdownSeconds,
        queuedNextItem = queuedNextItem,
        relatedVideos = fullscreenDrawerVideos,
        queuedPlaylist = fullscreenDrawerQueue,
        onRelatedVideoClick = actions.onRelatedVideoClick,
    )

    TwoFingerSpeedFeedbackOverlay(
        visible = twoFingerSpeedFeedbackVisible && !isInPipMode,
        speed = twoFingerFeedbackSpeed,
        mode = twoFingerSpeedMode,
        hazeState = overlayDrawerHazeState,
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
            !isInPipMode && !state.suppressTransientOverlaysForTransition,
        scaleProvider = scaleProvider,
        showScaleBadge = pinchZoomSnapAndBadgeEnabled,
        uiLayoutPolicy = uiLayoutPolicy,
        onRestore = onRestorePicture,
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
        longPressSpeedHintStyle = longPressSpeedHintStyle,
        longPressSlideSession = longPressSlideSession,
        effectiveLongPressSpeed = effectiveLongPressSpeedProvider,
        longPressSpeedHintScale = longPressSpeedHintScale,
        longPressSpeedHintAlpha = longPressSpeedHintAlpha,
        longPressSpeedHintCloseEnabled = longPressSpeedHintCloseEnabled,
        gestureMotionSpec = gestureMotionSpec,
        longPressSpeedSlideMode = longPressSpeedSlideMode,
        longPressSpeedLockEnabled = longPressSpeedLockEnabled,
        onDismiss = onDismissLongPressSpeedHint,
        contentTopInset = state.contentTopInset,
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
        onEnableLock = onEnableLongPressSpeedLock,
        onDismissForever = onDismissLongPressSpeedLockForever,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 62.dp, start = 16.dp, end = 16.dp),
    )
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
    effectiveSharedSurfaceVisible: Boolean,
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
    val covered = LocalInlinePlayerCovered.current
    val navigationTransitionScope = LocalVideoDetailNavigationTransitionScope.current
    val keepDanmakuForReturn = navigationTransitionScope?.let {
        shouldKeepPlayerDanmakuWorkForReturn(it.gestureActive, it.isRemoving)
    } == true
    val danmakuRenderWorkActive =
        (rememberDanmakuRenderWorkActive(state.isInPipMode) || keepDanmakuForReturn) &&
            playerInViewport && !covered
    val shouldShowDanmakuLayer = !covered && state.danmakuHostActive &&
        !forceCoverDuringReturnAnimation && shouldShowDanmakuLayers(
            isInPipMode = state.isInPipMode,
            danmakuEnabled = danmakuEnabled,
            isPortraitFullscreen = state.isPortraitFullscreen,
            pipNoDanmakuEnabled = pipNoDanmakuEnabled,
            hostLifecycleStarted = hostLifecycleStarted,
        )
    val pauseDanmakuForTransition = shouldPauseDanmakuForTransition(
        suppressOverlayControlsForTransition = state.suppressTransientOverlaysForTransition,
        effectiveSharedSurfaceVisible = effectiveSharedSurfaceVisible,
    )
    val hdrPresentation = com.android.purebilibili.feature.video.playback.policy.rememberVideoHdrPresentationEffect(
        requiresHdrSurface = requiresHdrSurface,
        controlsVisible = { controlsVisible.value },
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
            pauseDanmakuForTransition = pauseDanmakuForTransition,
            hdrPresentation = hdrPresentation,
            danmakuHotBarEnabled = danmakuHotBarEnabled,
            danmakuFontScale = danmakuSettings.fontScale,
            danmakuLineHeight = danmakuSettings.lineHeight,
            danmakuFontWeight = danmakuSettings.fontWeight,
            danmakuTextColor = danmakuSettings.textColor,
            danmakuDisplayArea = danmakuSettings.displayArea,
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
    player: androidx.media3.common.Player,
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
        val networkSpeedBytesPerSecond =
            com.android.purebilibili.feature.video.ui.overlay.rememberPlaybackNetworkSpeed(player)
        com.android.purebilibili.feature.video.ui.overlay.PlayerLoadingIndicator(
            label = stringResource(
                if (isBuffering) R.string.w9v_buffering_dots else R.string.w9v_loading_dots,
            ),
            tint = com.android.purebilibili.core.ui.AppContentColors.accent(),
            networkSpeedBytesPerSecond = networkSpeedBytesPerSecond,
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

/** 只用播放器事件触发进入。退出由本次播放结束的实际处理结果触发，避免监听顺序影响。 */
@Composable
internal fun <T> PlayerAutoFullscreenEffect(
    player: Player,
    identity: T?,
    playbackEnds: SharedFlow<PlaybackEndResult<T>>,
    enabled: Boolean,
    isFullscreen: Boolean,
    autoEnter: Boolean,
    exitMode: com.android.purebilibili.core.store.AutoExitFullscreenMode,
    entered: MutableState<Boolean>,
    onToggleFullscreen: () -> Unit,
) {
    val latestEntered by rememberUpdatedState(entered)
    val latestIdentity by rememberUpdatedState(identity)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestFullscreen by rememberUpdatedState(isFullscreen)
    val latestAutoEnter by rememberUpdatedState(autoEnter)
    val latestExitMode by rememberUpdatedState(exitMode)
    val latestToggle by rememberUpdatedState(onToggleFullscreen)
    LaunchedEffect(player, playbackEnds) {
        playbackEnds.collect { end ->
            if (latestEnabled && end.identity == latestIdentity && shouldAutoExitFullscreenOnPlaybackEnded(
                    mode = latestExitMode,
                    isFullscreen = latestFullscreen,
                    playbackState = Player.STATE_ENDED,
                    willContinueToNextItem = end.continued,
                )
            ) {
                latestEntered.value = true
                latestToggle()
            }
        }
    }
    DisposableEffect(player, entered) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                val changed = events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED) ||
                    events.contains(Player.EVENT_PLAY_WHEN_READY_CHANGED)
                if (shouldEnterFullscreenOnPlaybackEvent(
                        playbackChanged = changed,
                        playbackState = player.playbackState,
                        playWhenReady = player.playWhenReady,
                        enabled = latestEnabled && latestAutoEnter,
                        isFullscreen = latestFullscreen,
                        alreadyEntered = entered.value,
                    )
                ) {
                    entered.value = true
                    latestToggle()
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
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
    val lastAppliedVolumeStep = mutableIntStateOf(-1)
    val startBrightness = mutableFloatStateOf(0f)
    val lastAppliedBrightness = mutableFloatStateOf(-1f)
    val totalDragDistanceX = mutableFloatStateOf(0f)
    val totalDragDistanceY = mutableFloatStateOf(0f)
    val swipeToFullscreenHintFraction = mutableFloatStateOf(0f)
    val swipeEpisodeHintFraction = mutableFloatStateOf(0f)
    val swipeEpisodeTargetLabel = mutableStateOf<String?>(null)
    val swipeEpisodeHasTarget = mutableStateOf(false)
    val swipeEpisodeThresholdCrossed = mutableStateOf(false)
    val swipeEpisodeActiveTarget = mutableStateOf<FullscreenSwipeEpisodeTarget?>(null)
    val swipeEpisodeActiveIsSwipeUp = mutableStateOf(true)
    val swipeEpisodeCommitted = mutableStateOf(false)
    val swipeEpisodeDragOffsetY = androidx.compose.animation.core.Animatable(0f)
    var swipeEpisodeCommitJob: kotlinx.coroutines.Job? = null
    var swipeEpisodeCommitGeneration: Long = 0L
    val dragStartX = mutableFloatStateOf(-1f)
    var lastVolumeCapHitAtMs: Long = 0L
    var volumeCapUnlockedForGesture: Boolean = false
    var volumeCapHitDuringCurrentGesture: Boolean = false
    var volumeCapStartFraction: Float = 0f
    var volumeCapHoldUnlockJob: kotlinx.coroutines.Job? = null
    var systemBrightnessDeniedNotified: Boolean = false
}

private data class FullscreenSwipeEpisodeContext(
    val available: Boolean,
    val resolveTarget: (isSwipeUp: Boolean) -> FullscreenSwipeEpisodeTarget?,
    val onSwitchTarget: (FullscreenSwipeEpisodeTarget) -> Unit,
)

@Composable
private fun rememberFullscreenSwipeEpisodeContextState(
    context: Context,
    uiState: VideoPlaybackUiState,
    collectionSwipeSwitchEnabled: Boolean,
    onPageSelect: (Int) -> Unit,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
): State<FullscreenSwipeEpisodeContext> {
    val successInfo = (uiState as? VideoPlaybackUiState.Success)?.info
    val hasExternalPlaylist by com.android.purebilibili.feature.video.player.PlaylistManager
        .isExternalPlaylist.collectAsStateWithLifecycle()
    val ugcSeason = successInfo?.ugc_season
    val reverseSeason = if (ugcSeason != null && !hasExternalPlaylist) {
        val sortMode by remember(context, ugcSeason) {
            SettingsManager.getCollectionSortMode(
                context,
                com.android.purebilibili.feature.video.ui.components.resolveCollectionSubscriptionId(ugcSeason),
            )
        }.collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.feature.video.ui.components.CollectionSortMode.ASCENDING,
        )
        sortMode == com.android.purebilibili.feature.video.ui.components.CollectionSortMode.DESCENDING
    } else {
        false
    }
    val pages = successInfo?.pages.orEmpty()
    val available = resolveFullscreenCollectionSwipeSwitchAvailable(
        collectionSwipeSwitchEnabled = collectionSwipeSwitchEnabled,
        hasExternalPlaylist = hasExternalPlaylist,
        pagesCount = pages.count { it.cid > 0L },
        seasonEpisodesCount = ugcSeason?.sections?.sumOf { it.episodes.size } ?: 0,
    )
    val latestOnPageSelect by rememberUpdatedState(onPageSelect)
    val latestOnRelatedVideoClick by rememberUpdatedState(onRelatedVideoClick)
    val currentBvid = successInfo?.bvid.orEmpty()
    val currentCid = successInfo?.cid ?: 0L
    val fallbackCoverUrl = successInfo?.pic.orEmpty()
    val ownerName = successInfo?.owner?.name.orEmpty()
    val ownerFace = successInfo?.owner?.face.orEmpty()
    val contextValue = remember(
        available,
        pages,
        ugcSeason,
        currentBvid,
        currentCid,
        fallbackCoverUrl,
        ownerName,
        ownerFace,
        reverseSeason,
        hasExternalPlaylist,
    ) {
        val nextTarget = if (available) {
            resolveFullscreenSwipeEpisodeTarget(
                pages = pages,
                ugcSeason = ugcSeason,
                currentBvid = currentBvid,
                currentCid = currentCid,
                reverseSeason = reverseSeason,
                hasExternalPlaylist = hasExternalPlaylist,
                isSwipeUp = true,
                fallbackCoverUrl = fallbackCoverUrl,
                ownerName = ownerName,
                ownerFace = ownerFace,
            )
        } else {
            null
        }
        val prevTarget = if (available) {
            resolveFullscreenSwipeEpisodeTarget(
                pages = pages,
                ugcSeason = ugcSeason,
                currentBvid = currentBvid,
                currentCid = currentCid,
                reverseSeason = reverseSeason,
                hasExternalPlaylist = hasExternalPlaylist,
                isSwipeUp = false,
                fallbackCoverUrl = fallbackCoverUrl,
                ownerName = ownerName,
                ownerFace = ownerFace,
            )
        } else {
            null
        }
        FullscreenSwipeEpisodeContext(
            available = available,
            resolveTarget = { isSwipeUp -> if (isSwipeUp) nextTarget else prevTarget },
            onSwitchTarget = { target ->
                val pageIndex = target.entry.pageIndex
                if (pageIndex != null) {
                    latestOnPageSelect(pageIndex)
                } else {
                    latestOnRelatedVideoClick(
                        target.entry.bvid,
                        com.android.purebilibili.feature.video.screen.buildVideoNavigationOptions(
                            targetCid = target.entry.cid,
                            switchDirection = com.android.purebilibili.feature.video.screen.VIDEO_SWITCH_GESTURE,
                        ),
                    )
                }
            },
        )
    }
    return rememberUpdatedState(contextValue)
}

@Composable
private fun BoxScope.VideoPlayerSwipeEpisodeHintOverlay(
    gestureMode: VideoGestureMode,
    dragGestureState: VideoPlayerDragGestureState,
) {
    val activeTarget = dragGestureState.swipeEpisodeActiveTarget.value
    val isActiveMode = gestureMode == VideoGestureMode.SwipeSwitchEpisode
    if (activeTarget != null) {
        SwipeSwitchEpisodePreviewSheet(
            title = activeTarget.displayLabel,
            coverUrl = activeTarget.coverUrl,
            ownerName = activeTarget.ownerName,
            ownerFace = activeTarget.ownerFace,
            badgeText = activeTarget.badgeText,
            isSwipeUp = dragGestureState.swipeEpisodeActiveIsSwipeUp.value,
            offsetYProvider = { dragGestureState.swipeEpisodeDragOffsetY.value },
        )
    }
    // 首/末集无目标封面时，保留轻提示胶囊告知用户已到边界。
    val showBoundaryHint by remember(isActiveMode, activeTarget) {
        derivedStateOf {
            isActiveMode &&
                activeTarget == null &&
                kotlin.math.abs(dragGestureState.swipeEpisodeHintFraction.floatValue) > 0.01f
        }
    }
    val isSwipeUp by remember(isActiveMode) {
        derivedStateOf {
            dragGestureState.swipeEpisodeHintFraction.floatValue >= 0f
        }
    }
    SwipeSwitchEpisodeHint(
        visible = showBoundaryHint,
        progressProvider = {
            if (isActiveMode) kotlin.math.abs(dragGestureState.swipeEpisodeHintFraction.floatValue) else 0f
        },
        isSwipeUp = isSwipeUp,
        targetLabel = null,
        hasTarget = false,
        thresholdReached = false,
    )
}

private class VideoPlayerLongPressGestureState(initialSpeed: Float) {
    val isLongPressing = mutableStateOf(false)
    val effectiveLongPressSpeed = mutableFloatStateOf(initialSpeed)
    val longPressSpeedLocked = mutableStateOf(false)
    val longPressSpeedLockedAtGestureStart = mutableStateOf(false)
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
    settingsScope: kotlinx.coroutines.CoroutineScope,
    localDensity: Density,
    isInPipMode: Boolean,
    isScreenLockedState: State<Boolean>,
    isFullscreen: Boolean,
    isVerticalVideo: Boolean,
    isPortraitFullscreen: Boolean,
    isPortraitOrientation: Boolean,
    isDarkTheme: Boolean,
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
    fullscreenSwipeEpisodeContextState: State<FullscreenSwipeEpisodeContext>,
    haptic: HapticFeedback,
    seekSceneHaptic: HapticFeedback,
    seekAdaptiveTickHaptic: () -> Unit,
    danmakuManager: DanmakuManager,
    getActivity: () -> Activity?,
    finishLongPressSpeedGesture: () -> Unit,
    lockLongPressSpeed: () -> Unit,
    latestOnToggleFullscreenState: State<() -> Unit>,
    latestOnPortraitFullscreenState: State<() -> Unit>,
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
    var lastAppliedVolumeStep by dragGestureState.lastAppliedVolumeStep
    var startBrightness by dragGestureState.startBrightness
    var lastAppliedBrightness by dragGestureState.lastAppliedBrightness
    var totalDragDistanceX by dragGestureState.totalDragDistanceX
    var totalDragDistanceY by dragGestureState.totalDragDistanceY
    var swipeToFullscreenHintFraction by dragGestureState.swipeToFullscreenHintFraction
    var swipeEpisodeHintFraction by dragGestureState.swipeEpisodeHintFraction
    var swipeEpisodeTargetLabel by dragGestureState.swipeEpisodeTargetLabel
    var swipeEpisodeHasTarget by dragGestureState.swipeEpisodeHasTarget
    var swipeEpisodeThresholdCrossed by dragGestureState.swipeEpisodeThresholdCrossed
    var dragStartX by dragGestureState.dragStartX
    val isLongPressing by longPressGestureState.isLongPressing
    val longPressSpeedLocked by longPressGestureState.longPressSpeedLocked
    var sharedSeekSession by sharedSeekSessionState
    val isMultiTouchActive by isMultiTouchActiveState
    val currentPortraitSwipeDownMinimizeEnabled by currentPortraitSwipeDownMinimizeEnabledState
    val latestOnBack by latestOnBackState
    val latestOnToggleFullscreen by latestOnToggleFullscreenState
    val latestOnPortraitFullscreen by latestOnPortraitFullscreenState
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
        isPortraitFullscreen,
        isVerticalVideo,
        isPortraitOrientation,
        portraitSwipeToFullscreenEnabled,
        centerSwipeToFullscreenEnabled,
        slideVolumeBrightnessEnabled,
        fullscreenSwipeSeekEnabled,
        playerInteractionSettings.swipeSeekSeconds,
        gestureSensitivity,
        fullscreenGestureReverse,
        setSystemBrightnessEnabled,
        playerInteractionSettings.volumeGestureMaxPercent,
        playerInteractionSettings.volumeGestureDarkCapEnabled,
        playerInteractionSettings.volumeGestureDarkMaxPercent,
        isDarkTheme,
        bottomGestureExclusionHeightDp,
        gestureSeekFallbackDurationMs,
    ) {
        if (!shouldEnableInlinePlayerGestures(isPortraitFullscreen)) {
            return@pointerInput
        }
        // A settings/viewport re-key cancels the old pointer coroutine, not necessarily
        // its drag callback. Discard any in-flight gesture overlay rather than freezing it.
        dragGestureState.volumeCapHoldUnlockJob?.cancel()
        dragGestureState.volumeCapHoldUnlockJob = null
        if (gestureMode != VideoGestureMode.None || isGestureVisible) {
            if (gestureMode == VideoGestureMode.Seek) {
                sharedSeekSession = cancelPlaybackSeekInteraction(sharedSeekSession)
            }
            isGestureVisible = false
            seekCancelPending = false
            swipeToFullscreenHintFraction = 0f
            swipeEpisodeHintFraction = 0f
            swipeEpisodeTargetLabel = null
            swipeEpisodeHasTarget = false
            swipeEpisodeThresholdCrossed = false
            if (!dragGestureState.swipeEpisodeCommitted.value) {
                dragGestureState.swipeEpisodeActiveTarget.value = null
                settingsScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    dragGestureState.swipeEpisodeDragOffsetY.snapTo(0f)
                }
            }
            gestureMode = VideoGestureMode.None
            dragStartX = -1f
        }
        var cachedMaxVolumeStep = 0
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
                    cachedMaxVolumeStep = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    dragGestureState.volumeCapHoldUnlockJob?.cancel()
                    dragGestureState.volumeCapHoldUnlockJob = null
                    dragGestureState.volumeCapUnlockedForGesture = false
                    dragGestureState.volumeCapHitDuringCurrentGesture = false
                    dragGestureState.volumeCapStartFraction = if (cachedMaxVolumeStep > 0) {
                        (startVolumeStep.toFloat() / cachedMaxVolumeStep.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    startPosition = resolveGestureSeekStartPositionMs(
                        seekSession = sharedSeekSession,
                        playbackPositionMs = player.currentPosition
                    )
                    seekTargetTime = startPosition
                    seekCancelPending = false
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
                    dragGestureState.volumeCapHoldUnlockJob?.cancel()
                    dragGestureState.volumeCapHoldUnlockJob = null
                    if (completedGestureMode == VideoGestureMode.Volume &&
                        dragGestureState.volumeCapHitDuringCurrentGesture &&
                        !dragGestureState.volumeCapUnlockedForGesture
                    ) {
                        dragGestureState.lastVolumeCapHitAtMs = android.os.SystemClock.elapsedRealtime()
                    }
                    if (completedGestureMode == VideoGestureMode.Brightness && setSystemBrightnessEnabled) {
                        val finalBrightness = gesturePercent.coerceIn(0f, 1f)
                        val appContext = context.applicationContext
                        settingsScope.launch(kotlinx.coroutines.NonCancellable + kotlinx.coroutines.Dispatchers.IO) {
                            val status = com.android.purebilibili.core.util.SystemBrightnessController
                                .writeSystemBrightnessFractionWithStatus(appContext, finalBrightness)
                            if (status == com.android.purebilibili.core.util.SystemBrightnessWriteStatus.SUCCESS) {
                                dragGestureState.systemBrightnessDeniedNotified = false
                            } else {
                                val isDenied = status == com.android.purebilibili.core.util.SystemBrightnessWriteStatus.PERMISSION_DENIED
                                if (!isDenied || !dragGestureState.systemBrightnessDeniedNotified) {
                                    if (isDenied) dragGestureState.systemBrightnessDeniedNotified = true
                                    val message = if (isDenied) {
                                        appContext.getString(R.string.w20_pb_sys_bright_perm_denied)
                                    } else {
                                        appContext.getString(R.string.w20_pb_sys_bright_write_fail)
                                    }
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                        com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(appContext, message)
                                    }
                                }
                            }
                        }
                    } else if (completedGestureMode == VideoGestureMode.Seek) {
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
                            if (
                                shouldEnterPortraitFullscreenBySwipe(
                                    videoPageStoryEnabled = playerInteractionSettingsState.value.videoPageStoryEnabled,
                                    isFullscreen = isFullscreen,
                                    isPortraitFullscreen = isPortraitFullscreen,
                                    isVerticalVideo = isVerticalVideo,
                                    isPortraitOrientation = isPortraitOrientation,
                                )
                            ) {
                                latestOnPortraitFullscreen()
                            } else {
                                latestOnToggleFullscreen()
                            }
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
                    } else if (completedGestureMode == VideoGestureMode.SwipeSwitchEpisode) {
                        val containerHeightPx = size.height.toFloat()
                        val minThresholdPx = FullscreenSwipeEpisodeDragThresholdDp.toPx()
                        val isSwipeUp = totalDragDistanceY < 0f
                        val episodeContext = fullscreenSwipeEpisodeContextState.value
                        val target = episodeContext.resolveTarget(isSwipeUp)
                        val shouldCommit = target != null && shouldCommitFullscreenSwipeEpisode(
                            totalDragDistanceY = totalDragDistanceY,
                            containerHeightPx = containerHeightPx,
                            minThresholdPx = minThresholdPx,
                        )
                        if (shouldCommit) {
                            val committedTarget = checkNotNull(target)
                            dragGestureState.swipeEpisodeCommitJob?.cancel()
                            val commitGeneration = ++dragGestureState.swipeEpisodeCommitGeneration
                            dragGestureState.swipeEpisodeCommitted.value = true
                            dragGestureState.swipeEpisodeActiveTarget.value = committedTarget
                            dragGestureState.swipeEpisodeActiveIsSwipeUp.value = isSwipeUp
                            episodeContext.onSwitchTarget(committedTarget)
                            val finalOffsetY = if (isSwipeUp) -containerHeightPx else containerHeightPx
                            dragGestureState.swipeEpisodeCommitJob =
                                settingsScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                    dragGestureState.swipeEpisodeDragOffsetY.animateTo(
                                        targetValue = finalOffsetY,
                                        animationSpec = androidx.compose.animation.core.spring(
                                            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium,
                                        ),
                                    )
                                    kotlinx.coroutines.delay(1500L)
                                    if (dragGestureState.swipeEpisodeCommitted.value &&
                                        dragGestureState.swipeEpisodeCommitGeneration == commitGeneration
                                    ) {
                                        dragGestureState.swipeEpisodeCommitted.value = false
                                        dragGestureState.swipeEpisodeActiveTarget.value = null
                                        dragGestureState.swipeEpisodeDragOffsetY.snapTo(0f)
                                    }
                                }
                        } else {
                            if (target == null && kotlin.math.abs(totalDragDistanceY) >= minThresholdPx) {
                                com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                                    context,
                                    context.getString(
                                        if (isSwipeUp) R.string.vp_ov_last_episode else R.string.vp_ov_first_episode
                                    ),
                                )
                            }
                            if (dragGestureState.swipeEpisodeDragOffsetY.value != 0f ||
                                dragGestureState.swipeEpisodeActiveTarget.value != null
                            ) {
                                dragGestureState.swipeEpisodeCommitJob?.cancel()
                                val resetGeneration = ++dragGestureState.swipeEpisodeCommitGeneration
                                dragGestureState.swipeEpisodeCommitJob =
                                    settingsScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                        dragGestureState.swipeEpisodeDragOffsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = androidx.compose.animation.core.spring(
                                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                                stiffness = androidx.compose.animation.core.Spring.StiffnessMedium,
                                            ),
                                        )
                                        if (!dragGestureState.swipeEpisodeCommitted.value &&
                                            dragGestureState.swipeEpisodeCommitGeneration == resetGeneration
                                        ) {
                                            dragGestureState.swipeEpisodeActiveTarget.value = null
                                        }
                                    }
                            }
                        }
                    }
                    isGestureVisible = false
                    swipeToFullscreenHintFraction = 0f
                    swipeEpisodeHintFraction = 0f
                    swipeEpisodeTargetLabel = null
                    swipeEpisodeHasTarget = false
                    swipeEpisodeThresholdCrossed = false
                    gestureMode = VideoGestureMode.None
                    dragStartX = -1f
                },
                onDragCancel = {
                    dragGestureState.volumeCapHoldUnlockJob?.cancel()
                    dragGestureState.volumeCapHoldUnlockJob = null
                    if (isLongPressing) {
                        finishLongPressSpeedGesture()
                        isGestureVisible = false
                        swipeToFullscreenHintFraction = 0f
                        gestureMode = VideoGestureMode.None
                        dragStartX = -1f
                        sharedSeekSession = resetPlaybackSeekSessionForActivePlayback(
                            state = sharedSeekSession,
                            playbackPositionMs = player.currentPosition
                        )
                        return@detectEdgeSafeDragGestures
                    }
                    isGestureVisible = false
                    swipeToFullscreenHintFraction = 0f
                    swipeEpisodeHintFraction = 0f
                    swipeEpisodeTargetLabel = null
                    swipeEpisodeHasTarget = false
                    swipeEpisodeThresholdCrossed = false
                    if (!dragGestureState.swipeEpisodeCommitted.value &&
                        (dragGestureState.swipeEpisodeDragOffsetY.value != 0f ||
                            dragGestureState.swipeEpisodeActiveTarget.value != null)
                    ) {
                        dragGestureState.swipeEpisodeCommitJob?.cancel()
                        val cancelGeneration = ++dragGestureState.swipeEpisodeCommitGeneration
                        dragGestureState.swipeEpisodeCommitJob =
                            settingsScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                dragGestureState.swipeEpisodeDragOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium,
                                    ),
                                )
                                if (!dragGestureState.swipeEpisodeCommitted.value &&
                                    dragGestureState.swipeEpisodeCommitGeneration == cancelGeneration
                                ) {
                                    dragGestureState.swipeEpisodeActiveTarget.value = null
                                }
                            }
                    }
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
                                slideVolumeBrightnessEnabled = slideVolumeBrightnessEnabled,
                                reverseGesture = fullscreenGestureReverse,
                                fullscreenCollectionSwipeSwitchAvailable = fullscreenSwipeEpisodeContextState.value.available,
                            )

                            // Seed level UI with the starting value as soon as the mode locks in,
                            // and return on the lock-in frame so the ruler glides from the exact
                            // starting level without a retroactive post-slop jump.
                            when (gestureMode) {
                                VideoGestureMode.Brightness -> {
                                    val attributes = getActivity()?.window?.attributes
                                    val currentWindowBrightness = attributes?.screenBrightness ?: -1f
                                    startBrightness = if (currentWindowBrightness < 0f) {
                                        com.android.purebilibili.core.util.SystemBrightnessController
                                            .readSystemBrightnessFraction(context)
                                    } else {
                                        currentWindowBrightness
                                    }
                                    val initialBrightness = startBrightness.coerceIn(0f, 1f)
                                    gesturePercent = initialBrightness
                                    lastAppliedBrightness = initialBrightness
                                    return@detectEdgeSafeDragGestures
                                }
                                VideoGestureMode.Volume -> {
                                    val maxVolumeStep = cachedMaxVolumeStep.takeIf { it > 0 }
                                        ?: audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                            .also { cachedMaxVolumeStep = it }
                                    gesturePercent = if (maxVolumeStep > 0) {
                                        (startVolumeStep.toFloat() / maxVolumeStep.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                    lastAppliedVolumeStep = startVolumeStep
                                    return@detectEdgeSafeDragGestures
                                }
                                else -> Unit
                            }

                            // 未命中有效手势（如已禁用该分区/方向手势）立即收口可见标志，避免唤醒无用轮询。
                            if (gestureMode == VideoGestureMode.None) {
                                isGestureVisible = false
                                com.android.purebilibili.core.util.Logger.d("VideoPlayerSection") {
                                    "🎯 Gesture ignored (fullscreen=$isFullscreen, startX=$startX, width=$width)"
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
                            // 累积 Y 轴距离已在上方处理；正值驱动全屏提示，负值驱动竖屏下滑最小化提示。
                            val fullscreenFraction = resolveSwipeToFullscreenHintFraction(
                                isFullscreen = isFullscreen,
                                reverseGesture = fullscreenGestureReverse,
                                totalDragDistanceY = totalDragDistanceY,
                                thresholdPx = SwipeToFullscreenDragThresholdDp.toPx()
                            )
                            val minimizeFraction = resolvePortraitSwipeDownMinimizeHintFraction(
                                enabled = currentPortraitSwipeDownMinimizeEnabled,
                                isFullscreen = isFullscreen,
                                isPortraitFullscreen = isPortraitFullscreen,
                                isInPipMode = isInPipMode,
                                reverseGesture = fullscreenGestureReverse,
                                totalDragDistanceY = totalDragDistanceY,
                                thresholdPx = PORTRAIT_SWIPE_DOWN_MINIMIZE_THRESHOLD_DP.dp.toPx()
                            )
                            swipeToFullscreenHintFraction = if (fullscreenFraction > 0f) {
                                fullscreenFraction
                            } else {
                                -minimizeFraction
                            }
                        }
                        VideoGestureMode.SwipeSwitchEpisode -> {
                            val isSwipeUp = totalDragDistanceY < 0f
                            val containerHeightPx = size.height.toFloat()
                            val minThresholdPx = FullscreenSwipeEpisodeDragThresholdDp.toPx()
                            val commitThresholdPx = resolveSwipeSwitchEpisodeCommitThresholdPx(
                                containerHeightPx = containerHeightPx,
                                minThresholdPx = minThresholdPx,
                            )
                            val progress = resolveSwipeSwitchEpisodeProgress(
                                totalDragDistanceY = totalDragDistanceY,
                                thresholdPx = commitThresholdPx,
                            )
                            val target = fullscreenSwipeEpisodeContextState.value.resolveTarget(isSwipeUp)
                            swipeEpisodeTargetLabel = target?.displayLabel
                            swipeEpisodeHasTarget = target != null
                            dragGestureState.swipeEpisodeActiveTarget.value = target
                            dragGestureState.swipeEpisodeActiveIsSwipeUp.value = isSwipeUp
                            swipeEpisodeHintFraction = if (isSwipeUp) progress else -progress
                            val followOffsetY = resolveSwipeSwitchEpisodeTranslationYPx(
                                totalDragDistanceY = totalDragDistanceY,
                                containerHeightPx = containerHeightPx,
                                hasTarget = target != null,
                            )
                            settingsScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                dragGestureState.swipeEpisodeDragOffsetY.snapTo(followOffsetY)
                            }
                            val crossed = progress >= 1f && target != null
                            if (crossed && !swipeEpisodeThresholdCrossed) {
                                haptic.performHapticFeedback(
                                    androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                                )
                            }
                            swipeEpisodeThresholdCrossed = crossed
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
                                    seekAdaptiveTickHaptic()
                                    lastSeekHapticTargetMs = seekTargetTime
                                }
                                sharedSeekSession = updatePlaybackSeekInteraction(
                                    state = sharedSeekSession,
                                    positionMs = seekTargetTime
                                )
                            }
                        }
                        VideoGestureMode.Brightness -> {
                            // 使用播放器容器高度（保底 220dp）替代整屏高度，确保竖屏小窗、分屏与横屏手感一致。
                            val gestureHeightPx = resolveVerticalLevelGestureHeightPx(
                                containerHeightPx = size.height.toFloat(),
                                minBaselinePx = 220.dp.toPx(),
                            )
                            val newBrightness = resolveIncrementalLevelGestureValue(
                                currentFraction = gesturePercent,
                                dragDeltaY = dragAmount.y,
                                gestureHeightPx = gestureHeightPx,
                                gestureSensitivity = gestureSensitivity,
                            )
                            gesturePercent = newBrightness
                            if (shouldApplyGestureBrightnessUpdate(newBrightness, lastAppliedBrightness)) {
                                getActivity()?.window?.attributes = getActivity()?.window?.attributes?.apply {
                                    screenBrightness = newBrightness
                                }
                                lastAppliedBrightness = newBrightness
                            }
                        }
                        VideoGestureMode.Volume -> {
                            val maxVolumeStep = cachedMaxVolumeStep.takeIf { it > 0 }
                                ?: audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                    .also { cachedMaxVolumeStep = it }
                            val gestureHeightPx = resolveVerticalLevelGestureHeightPx(
                                containerHeightPx = size.height.toFloat(),
                                minBaselinePx = 220.dp.toPx(),
                            )
                            val proposedVolumeFraction = resolveIncrementalLevelGestureValue(
                                currentFraction = gesturePercent,
                                dragDeltaY = dragAmount.y,
                                gestureHeightPx = gestureHeightPx,
                                gestureSensitivity = gestureSensitivity,
                            )
                            val capFraction = resolveEffectiveVolumeGestureCapFraction(
                                maxPercent = playerInteractionSettings.volumeGestureMaxPercent,
                                darkCapEnabled = playerInteractionSettings.volumeGestureDarkCapEnabled,
                                darkMaxPercent = playerInteractionSettings.volumeGestureDarkMaxPercent,
                                isDarkTheme = isDarkTheme,
                            )
                            val nowMs = android.os.SystemClock.elapsedRealtime()
                            val capDecision = resolveCappedVolumeGestureFraction(
                                currentFraction = gesturePercent,
                                proposedFraction = proposedVolumeFraction,
                                startFraction = dragGestureState.volumeCapStartFraction,
                                capFraction = capFraction,
                                isUnlockedForGesture = dragGestureState.volumeCapUnlockedForGesture,
                                nowMs = nowMs,
                                lastCapHitAtMs = dragGestureState.lastVolumeCapHitAtMs,
                            )
                            if (capDecision.unlockedByReenter) {
                                dragGestureState.volumeCapUnlockedForGesture = true
                                dragGestureState.lastVolumeCapHitAtMs = 0L
                                dragGestureState.volumeCapHoldUnlockJob?.cancel()
                                dragGestureState.volumeCapHoldUnlockJob = null
                                haptic.performHapticFeedback(
                                    androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                                )
                                com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                                    context,
                                    context.getString(R.string.w20_pb_vol_cap_unlocked_toast),
                                )
                            } else if (capDecision.hitCap) {
                                if (!dragGestureState.volumeCapHitDuringCurrentGesture) {
                                    dragGestureState.volumeCapHitDuringCurrentGesture = true
                                    haptic.performHapticFeedback(
                                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                                    )
                                    val capPct = (capFraction * 100f).roundToInt()
                                    com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                                        context,
                                        context.getString(R.string.w20_pb_vol_cap_hit_toast_fmt, capPct),
                                    )
                                }
                                if (dragGestureState.volumeCapHoldUnlockJob?.isActive != true) {
                                    dragGestureState.volumeCapHoldUnlockJob = settingsScope.launch {
                                        kotlinx.coroutines.delay(VOLUME_GESTURE_CAP_HOLD_UNLOCK_MS)
                                        if (gestureMode == VideoGestureMode.Volume &&
                                            !dragGestureState.volumeCapUnlockedForGesture
                                        ) {
                                            dragGestureState.volumeCapUnlockedForGesture = true
                                            dragGestureState.lastVolumeCapHitAtMs = 0L
                                            haptic.performHapticFeedback(
                                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate
                                            )
                                            com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                                                context,
                                                context.getString(R.string.w20_pb_vol_cap_unlocked_toast),
                                            )
                                        }
                                    }
                                }
                            } else if (proposedVolumeFraction < capFraction - 0.01f) {
                                dragGestureState.volumeCapHoldUnlockJob?.cancel()
                                dragGestureState.volumeCapHoldUnlockJob = null
                            }
                            val newVolumeFraction = capDecision.appliedFraction
                            gesturePercent = newVolumeFraction
                            val newVolumeStep = resolveVolumeStreamStepFromContinuousFraction(
                                volumeFraction = newVolumeFraction,
                                maxVolumeStep = maxVolumeStep,
                            )
                            if (newVolumeStep != lastAppliedVolumeStep) {
                                audioManager.setStreamVolume(
                                    AudioManager.STREAM_MUSIC,
                                    newVolumeStep,
                                    0
                                )
                                lastAppliedVolumeStep = newVolumeStep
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
    isBlockedByPanel: Boolean,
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
    val longPressSpeedLockedAtGestureStart by longPressGestureState.longPressSpeedLockedAtGestureStart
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
        isBlockedByPanel,
        currentAudioQuality,
        isFullscreen,
        longPressSpeedLockEnabled,
        longPressSpeedSlideMode,
        isPortraitFullscreen,
    ) {
        if (isBlockedByPanel || !shouldEnableInlinePlayerGestures(isPortraitFullscreen)) {
            return@pointerInput
        }
        detectPlayerSpeedHold(
            onDragStart = { startOffset ->
                startLongPressSpeedGesture(startOffset)
            },
            onFinish = finishLongPressSpeedGesture,
            onDrag = { change, dragAmount ->
                if (
                    !shouldEnableLongPressSpeedGesture(
                        isScreenLocked = isScreenLocked,
                        isMultiTouchActive = isMultiTouchActive
                    )
                ) {
                    change.consume()
                    return@detectPlayerSpeedHold
                }
                totalDragDistanceY += dragAmount.y
                totalDragDistanceX += dragAmount.x
                if (
                    longPressSpeedSlideAdjustEnabled &&
                    isLongPressing &&
                    !longPressSpeedLocked
                ) {
                    longPressSlideSession.handleSlide(
                        mode = longPressSpeedSlideMode,
                        baseSpeed = longPressSlideBaseSpeed,
                        currentSpeed = effectiveLongPressSpeed,
                        accumulatedDragXPx = totalDragDistanceX,
                        accumulatedDragYPx = totalDragDistanceY,
                        axisLockThresholdPx = LONG_PRESS_SLIDE_AXIS_LOCK_DP.dp.toPx(),
                        allowVerticalSlide = !longPressSpeedLockEnabled,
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
                    return@detectPlayerSpeedHold
                }
                val lockZoneHeightPx = longPressSpeedLockSensitivity.lockZoneHeightDp.dp.toPx()
                val minLockDragDistancePx = longPressSpeedLockSensitivity.minDragDistanceDp.dp.toPx()
                val holdDurationMs = (
                    android.os.SystemClock.elapsedRealtime() - longPressSpeedStartedAtMs
                    ).coerceAtLeast(0L)
                if (
                    shouldUnlockLockedLongPressSpeed(
                        longPressSpeedLocked = longPressSpeedLocked,
                        isLongPressing = isLongPressing,
                        lockedAtGestureStart = longPressSpeedLockedAtGestureStart,
                        startX = longPressSpeedStartX,
                        startY = longPressSpeedStartY,
                        currentY = change.position.y,
                        containerWidthPx = size.width.toFloat(),
                        containerHeightPx = size.height.toFloat(),
                        lockZoneHeightPx = lockZoneHeightPx,
                        accumulatedDragYPx = totalDragDistanceY,
                        holdDurationMs = holdDurationMs,
                        minDragDistancePx = minLockDragDistancePx
                    )
                ) {
                    unlockLockedLongPressSpeedFromGesture()
                    change.consume()
                    return@detectPlayerSpeedHold
                }
                if (longPressSpeedLocked) {
                    change.consume()
                    return@detectPlayerSpeedHold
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
            detectDoubleTap = !isScreenLocked,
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
                        val previousPos = player.currentPosition
                        val newPos = resolveRelativeSeekTargetPosition(
                            currentPositionMs = previousPos,
                            deltaMs = seekMs,
                            durationMs = player.duration
                        )
                        commitExplicitSeek(newPos)
                        val actualSeconds = com.android.purebilibili.feature.video.ui.overlay
                            .resolveDoubleTapSeekDeltaSeconds(
                                requestedSeconds = seekForwardSeconds,
                                previousPositionMs = previousPos,
                                newPositionMs = newPos,
                                durationMs = player.duration,
                            )
                        val feedback = nextFullscreenSeekFeedbackEvent(
                            previousGeneration = seekFeedbackGeneration,
                            deltaSeconds = actualSeconds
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
                            "⏩ DoubleTap right: +${actualSeconds}s"
                        }
                    }
                    FullscreenDoubleTapAction.SeekBackward -> {
                        seekSceneHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        val seekMs = seekBackwardSeconds * 1000L
                        val previousPos = player.currentPosition
                        val newPos = resolveRelativeSeekTargetPosition(
                            currentPositionMs = previousPos,
                            deltaMs = -seekMs,
                            durationMs = player.duration
                        )
                        commitExplicitSeek(newPos)
                        val actualSeconds = com.android.purebilibili.feature.video.ui.overlay
                            .resolveDoubleTapSeekDeltaSeconds(
                                requestedSeconds = seekBackwardSeconds,
                                previousPositionMs = previousPos,
                                newPositionMs = newPos,
                                durationMs = player.duration,
                            )
                        val feedback = nextFullscreenSeekFeedbackEvent(
                            previousGeneration = seekFeedbackGeneration,
                            deltaSeconds = -actualSeconds
                        )
                        seekFeedbackGeneration = feedback.generation
                        seekFeedbackText = feedback.text
                        seekFeedbackVisible = true
                        com.android.purebilibili.core.util.Logger.d("VideoPlayerSection") {
                            "⏪ DoubleTap left: -${actualSeconds}s"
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
        showFullscreenRelatedDrawerState,
        hasDrawerVideos,
        hasDrawerQueue,
    ) {
        if (
            !isFullscreen ||
            !fullscreenSwipeUpMoreEnabled ||
            isScreenLocked ||
            isInPipMode ||
            (!hasDrawerVideos && !hasDrawerQueue)
        ) {
            return@pointerInput
        }
        val halfWidthPx = 160.dp.toPx()
        // 与全屏底边排除区对齐（56dp），避免 56~64dp 区间同时触发外层拖拽与推荐抽屉。
        val zoneHeightPx = FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.dp.toPx()
        val systemBottomEdgeExclusionPx = 24.dp.toPx()
        val triggerDistancePx = 20.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (showControls || showFullscreenRelatedDrawer) return@awaitEachGesture
            val inBottomCenterZone =
                down.position.y >= size.height - zoneHeightPx &&
                down.position.y < size.height - systemBottomEdgeExclusionPx &&
                kotlin.math.abs(down.position.x - size.width / 2f) <= halfWidthPx
            if (!inBottomCenterZone) return@awaitEachGesture
            var dragX = 0f
            var dragY = 0f
            var lastPosition = down.position
            var triggeredDrawer = false
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.size != 1) break
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (triggeredDrawer) {
                    // 触发推荐抽屉后继续消费本次抬指前的剩余移动事件，避免透传给外层全屏滑动手势。
                    change.consume()
                    if (!change.pressed) break
                    continue
                }
                if (!change.pressed || change.isConsumed || showControls || showFullscreenRelatedDrawer) break
                val delta = change.position - lastPosition
                lastPosition = change.position
                dragX += delta.x
                dragY += delta.y
                if (dragY < -triggerDistancePx && kotlin.math.abs(dragY) > kotlin.math.abs(dragX)) {
                    change.consume()
                    triggeredDrawer = true
                    showControls = false
                    showFullscreenRelatedDrawer = true
                    haptic.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
                    )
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
    renderedOutput: RenderedVideoOutput,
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

    DisposableEffect(playerViewRef, player, currentPlaybackIdentity) {
        val view = playerViewRef ?: return@DisposableEffect onDispose { }
        val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit

            override fun onViewDetachedFromWindow(v: View) {
                // movableContentOf 跨宿主迁移或窗口脱离会销毁底层 TextureView/SurfaceView 渲染面：
                // 必须同步清零输出帧标记，避免目标宿主误用旧宿主的脏 true 提前撤掉交接垫底帧。
                if (shouldInvalidateOutputFrameOnViewDetach(latestAnime4kPipelineRequested)) {
                    renderedOutput.identity = null
                    hasCurrentOutputFrame = false
                }
            }
        }
        view.addOnAttachStateChangeListener(attachListener)
        onDispose { view.removeOnAttachStateChangeListener(attachListener) }
    }

    DisposableEffect(player, currentPlaybackIdentity) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                renderedOutput.identity = playerViewRef?.takeIf {
                    !latestAnime4kPipelineRequested && it.isAttachedToWindow && it.player === player
                }?.outputIdentity()
                if (!latestAnime4kPipelineRequested || latestAnime4kDisplayedFirstFrame) {
                    // 已解绑的输出或后台事件不能提前撤掉当前宿主的交接帧。
                    hasCurrentOutputFrame = playerViewRef?.let {
                        it.isAttachedToWindow && (it.player === player || latestAnime4kDisplayedFirstFrame)
                    } == true
                    isFirstFrameRendered = true
                }
                if (hasCurrentOutputFrame && !hasRenderedFirstFrameSinceForegroundRecovery) {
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

internal fun Modifier.playerOutputViewport(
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
internal fun VideoPlayerNativeOutput(
    playerState: VideoPlayerState,
    playerViewState: MutableState<PlayerView?>,
    hasCurrentOutputFrameState: MutableState<Boolean>,
    outputHandoffFrameState: MutableState<ImageBitmap?>,
    measuredPlayerViewportSize: MutableState<IntSize>,
    useTextureSurface: Boolean,
    surfaceRebuildKey: Any? = null,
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
    @Suppress("UNUSED_VARIABLE")
    val ignoredSurfaceRebuildKey = surfaceRebuildKey
    var playerViewRef by playerViewState
    var hasCurrentOutputFrame by hasCurrentOutputFrameState
    var outputHandoffFrame by outputHandoffFrameState
    val portraitHandoff = LocalPortraitTransitionHandoff.current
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
            if (!isPortraitFullscreen && shouldBindDirectPlayerView) {
                portraitHandoff?.activePlayerView = playerView
            }
            if (isPortraitFullscreen) hasCurrentOutputFrame = false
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
            playerView.keepScreenOn = shouldBindDirectPlayerView && keepVideoPlaybackAwakeState.value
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
            val alreadyCapturedSyncHandoff = portraitHandoff?.matchingFrame(playerState.player) != null
            val texture = view.videoSurfaceView as? TextureView
            if (!alreadyCapturedSyncHandoff && hasCurrentOutputFrame && texture?.isAvailable == true &&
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
            if (portraitHandoff?.activePlayerView === view) {
                portraitHandoff.activePlayerView = null
            }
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
    recoverPausedVideo: Boolean,
    onRecoveryStarted: (Player, Boolean) -> Unit,
) {
    // Activity 生命周期监听必须只跟随 LifecycleOwner。合集内换片会替换 Player，若把 Player
    // 作为 effect key，重新注册的 observer 会立刻收到当前 ON_RESUME，误触发前台 Surface 恢复。
    val allowPausedRecovery by rememberUpdatedState(recoverPausedVideo)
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
        var stopped = false
        var pausedOutput: Any? = null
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
                    val recoverPausedOutput = shouldRestorePausedVideo(
                        directVideo = allowPausedRecovery && !lifecycleIsInPipMode,
                        playWhenReady = player.playWhenReady,
                        stopped = stopped,
                        outputLost = pausedOutput == null || pausedOutput != lifecyclePlayerView?.outputIdentity() ||
                            lifecyclePlayerView?.player !== player,
                    )
                    startRecovery(player, needsSurfaceRecovery || recoverPausedOutput)
                    Logger.d("VideoPlayerSection") {
                        "🌅 ON_RESUME recovery start: pos=${player.currentPosition}, buffered=${player.bufferedPosition}, " +
                            "state=${player.playbackState}, playing=${player.isPlaying}, playWhenReady=${player.playWhenReady}, " +
                            "needsSurfaceRecovery=$needsSurfaceRecovery, pausedOutputLost=$recoverPausedOutput, " +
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
                    } else if (!recoverPausedOutput) {
                        Logger.d("VideoPlayerSection") {
                            "🌅 ON_RESUME skipped surface rebind (short-background light mode)"
                        }
                    }
                    if (shouldKickPlaybackAfterSurfaceRecovery(
                            suppressionReason = player.playbackSuppressionReason,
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
                    stopped = false
                    pausedOutput = lifecyclePlayerView?.outputIdentity()
                }
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> stopped = true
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
    val metadataDurationHintMs = (uiState as? VideoPlaybackUiState.Success)
        ?.info
        ?.pages
        ?.firstOrNull { it.cid == cid }
        ?.duration
        ?.times(1_000L)
        ?: 0L
    val danmakuDurationHintMs = resolveDanmakuDurationHintMs(
        playerDurationMs = player.duration,
        metadataDurationMs = metadataDurationHintMs,
    )
    val danmakuLoadPolicy = remember(cid, danmakuEnabled, danmakuDurationHintMs) {
        resolveVideoPlayerDanmakuLoadPolicy(
            cid = cid,
            danmakuEnabled = danmakuEnabled,
            durationHintMs = danmakuDurationHintMs
        )
    }
    // 元数据时长或同集缓存可用时直接加载；仅在两者都缺失时短暂等待播放器时长。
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
    LaunchedEffect(
        danmakuManager,
        cid,
        aid,
        danmakuEnabled,
        danmakuSettingsLoaded,
        danmakuDurationHintMs,
        runDanmakuHostEffects,
    ) {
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

        var durationHintMs = danmakuLoadPolicy.durationHintMs
        if (shouldWaitForDanmakuDuration(
                cid = cid,
                danmakuEnabled = danmakuEnabled,
                hasCachedData = danmakuManager.hasCachedDanmaku(cid),
                durationHintMs = durationHintMs,
            )
        ) {
            var waitedMs = 0L
            while (waitedMs < DANMAKU_DURATION_READY_WAIT_MAX_MS) {
                val currentDuration = player.duration
                if (currentDuration > 0L) {
                    durationHintMs = currentDuration
                    break
                }
                delay(DANMAKU_DURATION_READY_WAIT_INTERVAL_MS)
                waitedMs += DANMAKU_DURATION_READY_WAIT_INTERVAL_MS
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
    longPressSpeedHintStyle: com.android.purebilibili.core.store.LongPressSpeedHintStyle,
    longPressSlideSession: LongPressSlideSpeedSessionState,
    effectiveLongPressSpeed: () -> Float,
    longPressSpeedHintScale: Float,
    longPressSpeedHintAlpha: Float,
    longPressSpeedHintCloseEnabled: Boolean,
    gestureMotionSpec: VideoGestureMotionSpec,
    longPressSpeedSlideMode: LongPressSpeedSlideMode,
    longPressSpeedLockEnabled: Boolean,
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
        hintStyle = longPressSpeedHintStyle,
        longPressSpeedLockEnabled = longPressSpeedLockEnabled,
        isLongPressing = isLongPressing,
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
    val gestureGlassEnabled = resolvePlayerGestureLevelGlassEnabled(
        playerGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.playerGlassEnabled,
    )
    GestureLevelOverlayHost(
        visible = visible,
        compact = compact,
        mode = gestureMode,
        percentProvider = gesturePercent,
        glassBackdrop = pageBackdropCapture.readyBackdrop.takeIf { pageGlassSupported },
        gestureGlassVisible = pageBackdropCapture.gestureGlassVisible.takeIf { pageGlassSupported },
        glassEnabled = gestureGlassEnabled,
    )
}

@Composable
private fun BoxScope.VideoPlayerSwipeToFullscreenFeedback(
    gestureMode: VideoGestureMode,
    swipeToFullscreenHintFraction: () -> Float,
    isFullscreen: Boolean,
) {
    // 上滑/下滑进入全屏及竖屏下滑最小化的拖动跟随反馈；用 derivedStateOf 避免拖动期间每帧触发组合重组。
    val latestFractionProvider by rememberUpdatedState(swipeToFullscreenHintFraction)
    val isActiveMode = gestureMode == VideoGestureMode.SwipeToFullscreen
    val visible by remember(isActiveMode) {
        derivedStateOf {
            isActiveMode && kotlin.math.abs(latestFractionProvider()) > 0.01f
        }
    }
    val isMinimize by remember(isActiveMode) {
        derivedStateOf {
            isActiveMode && latestFractionProvider() < -0.01f
        }
    }
    SwipeToFullscreenHint(
        visible = visible,
        progressProvider = {
            if (isActiveMode) kotlin.math.abs(latestFractionProvider()) else 0f
        },
        isFullscreen = isFullscreen,
        isMinimize = isMinimize,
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
        generation = seekFeedbackGeneration,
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
    mediaSwitchMotionState: PlayerMediaSwitchMotionState? = null,
    reducedMotionProvider: () -> Boolean = { false },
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
        Box(
            modifier = playerContentModifier
                .clipToBounds()
                .then(if (coverFillsViewport) Modifier.background(Color.Black) else Modifier)
                .then(if (pageGlassSupported) pageBackdropCapture.coverModifier else Modifier),
        ) {
            val coverContainerModifier = if (coverFillsViewport) {
                Modifier
                    .matchParentSize()
                    .background(Color.Black)
            } else {
                Modifier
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
                val coverLoad = remember(bvid, coverRequest) { mutableStateOf(OpeningCoverLoad.Loading) }
                val coverUnderlay = entryCover?.painter ?: openingCoverPainter
                if (mediaSwitchMotionState != null &&
                    (coverUnderlay != null || coverLoad.value == OpeningCoverLoad.Decoded)
                ) {
                    SideEffect { mediaSwitchMotionState.onCoverReady() }
                }
                var openingCoverNeedsBlend by remember(bvid, coverRequest) { mutableStateOf(false) }
                val openingCoverAlpha = if (coverRequest != null && coverUnderlay != null) {
                    val reduceMotion = rememberSystemReduceMotion() ||
                        !LocalComponentMotionEnabled.current
                    animateFloatAsState(
                        targetValue = if (coverLoad.value == OpeningCoverLoad.Decoded) 1f else 0f,
                        animationSpec = if (openingCoverNeedsBlend && !reduceMotion) {
                            continuityTween(coverMotionSpec.enterFadeDurationMillis)
                        } else snap(),
                        label = "openingCoverImageBlend",
                    )
                } else null
                // 淡入期间底图始终不透明。新图完全接管后移除底图，无需常驻透明图层。
                val showUnderlay by remember(coverLoad, openingCoverAlpha) {
                    derivedStateOf {
                        coverLoad.value.keepPreview(openingCoverAlpha?.value ?: 1f)
                    }
                }
                // 只移动图像，手动播放按钮和命中区不跟随位移或首帧等待。
                val coverMotion = Modifier.playerMediaSwitchLayer(
                    state = mediaSwitchMotionState,
                    surfaceTransformSupportedProvider = { true },
                    reducedMotionProvider = reducedMotionProvider,
                )
                if (coverUnderlay != null && showUnderlay) {
                    androidx.compose.foundation.Image(
                        painter = coverUnderlay,
                        contentDescription = null,
                        contentScale = if (coverUnderlay === openingCoverPainter) ContentScale.Crop else coverContentScale,
                        colorFilter = if (coverUnderlay === openingCoverPainter) null else rememberContentImageDimFilter(),
                        alignment = Alignment.Center,
                        modifier = Modifier.matchParentSize().then(coverMotion).reportVideoDetailEntryCoverDraw(entryCover) {
                            showUnderlay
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
                            coverLoad.value = OpeningCoverLoad.Decoded
                            mediaSwitchMotionState?.onCoverReady()
                            if (statusBarBackdrop != null) {
                                val bitmap = (success.result.image as? BitmapImage)?.bitmap
                                if (bitmap != null && success.result.request.data == currentCoverUrl) {
                                    statusBarBackdrop.coverImage.value = InlineStatusBarImage(bitmap.asImageBitmap())
                                }
                            }
                        },
                        onError = {
                            // 失败不能撤掉已有预览。没有预览时由实际绘制的手动播放按钮接手。
                            openingCoverNeedsBlend = false
                            coverLoad.value = OpeningCoverLoad.Failed
                        },
                        modifier = Modifier.fillMaxSize().then(coverMotion).then(
                            if (openingCoverAlpha != null) Modifier.graphicsLayer { alpha = openingCoverAlpha.value }
                            else Modifier,
                        ).reportVideoDetailEntryCoverDraw(entryCover) {
                            coverLoad.value == OpeningCoverLoad.Decoded && (openingCoverAlpha?.value ?: 1f) >= 1f
                        },
                    )
                }

                if (entryPresentationSpec.showManualStartPlayButton && manualStartAvailable) {
                    val useButtonFallback = coverLoad.value.usePlayButtonAsFallback(
                        hasRequest = coverRequest != null,
                        hasPreview = coverUnderlay != null,
                    )
                    val manualStartFallbackModifier = if (useButtonFallback) {
                        Modifier.reportVideoDetailEntryCoverDraw(entryCover) { true }
                    } else Modifier
                    Box(modifier = manualStartFallbackModifier.matchParentSize()) {
                        ManualStartCoverPlayButton(onPlay = playFromManualStartCover)
                    }
                }
            }
        }
    }
}

@Composable
internal fun BoxScope.ManualStartCoverPlayButton(
    onPlay: () -> Unit,
) {
    val spec = remember { resolveManualStartPlayButtonLayoutSpec() }
    if (spec.showCoverScrim) {
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.18f)))
    }
    val alignment = when (spec.anchor) {
        ManualStartPlayButtonAnchor.Center -> Alignment.Center
        ManualStartPlayButtonAnchor.CenterEnd -> Alignment.CenterEnd
        ManualStartPlayButtonAnchor.BottomEnd -> Alignment.BottomEnd
    }
    AppIconButton(
        onClick = onPlay,
        modifier = Modifier
            .align(alignment)
            .padding(
                end = spec.endPaddingDp.dp,
                bottom = if (spec.anchor == ManualStartPlayButtonAnchor.BottomEnd) 10.dp else 0.dp,
            )
            .size(width = spec.iconWidthDp.dp, height = spec.iconHeightDp.dp),
    ) {
        AppIcon(
            painter = painterResource(R.drawable.ic_pili_tv_play),
            contentDescription = stringResource(R.string.w10v_play_video),
            tint = AppContentColors.accent(),
            modifier = Modifier.size(60.dp),
        )
    }
}

@Stable
private class VideoPlayerTransientUiState(
    val jumpAheadCandidateState: MutableState<com.android.purebilibili.feature.video.ui.overlay.JumpAheadCandidate?>,
    val jumpAheadGenerationState: MutableLongState,
    val showFullscreenRelatedDrawerState: MutableState<Boolean>,
    val endScreenCountdownDismissedState: MutableState<Boolean>,
    val endScreenCountdownSecondsState: MutableState<Int?>,
    val zoomSnapHintTextState: MutableState<String?>,
    val zoomSnapHintGenerationState: MutableLongState,
    val fullscreenDrawerQueue: List<com.android.purebilibili.feature.video.player.PlaylistItem>,
    val queuedNextItem: com.android.purebilibili.feature.video.player.PlaylistItem?,
    val endScreenNextVideo: com.android.purebilibili.data.model.response.RelatedVideo?,
    val longPressSpeedLockSensitivity: LongPressSpeedLockSensitivityPolicy,
    val isMultiTouchActiveState: MutableState<Boolean>,
    val twoFingerSpeedFeedbackVisibleState: MutableState<Boolean>,
    val twoFingerSpeedFeedbackRevisionState: MutableIntState,
    val twoFingerFeedbackSpeedState: MutableFloatState,
    val hasShownHiResCompatHintLocallyState: MutableState<Boolean>,
    val hasShownHiResCompatHint: Boolean,
    val hasShownLongPressSpeedLockHintLocallyState: MutableState<Boolean>,
    val showLongPressSpeedLockHintState: MutableState<Boolean>,
    val longPressSpeedLockHintGenerationState: MutableIntState,
)

@Composable
private fun rememberVideoPlayerTransientUiState(
    context: Context,
    player: androidx.media3.common.Player,
    bvid: String,
    relatedVideos: List<com.android.purebilibili.data.model.response.RelatedVideo>,
    detailRelatedVisibility: com.android.purebilibili.feature.video.screen.DetailRelatedVisibility,
    endScreenNextCountdownEnabled: Boolean,
    isInPipMode: Boolean,
    playerPlaybackWorkAllowed: Boolean,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    playbackMinimumLifecycle: androidx.lifecycle.Lifecycle.State,
    isFullscreen: Boolean,
    hiResCompatHintShownPersisted: Boolean,
): VideoPlayerTransientUiState {
    val jumpAheadCandidateState = remember(bvid) {
        mutableStateOf<com.android.purebilibili.feature.video.ui.overlay.JumpAheadCandidate?>(null)
    }
    val jumpAheadGenerationState = remember(bvid) { mutableLongStateOf(0L) }
    val showFullscreenRelatedDrawerState = remember(bvid) { mutableStateOf(false) }
    val endScreenCountdownDismissedState = remember(bvid) { mutableStateOf(false) }
    val endScreenCountdownSecondsState = remember(bvid) { mutableStateOf<Int?>(null) }
    val zoomSnapHintTextState = remember(bvid) { mutableStateOf<String?>(null) }
    val zoomSnapHintGenerationState = remember(bvid) { mutableLongStateOf(0L) }
    LaunchedEffect(zoomSnapHintGenerationState.longValue) {
        if (zoomSnapHintGenerationState.longValue > 0L) {
            delay(1200L)
            zoomSnapHintTextState.value = null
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
    VideoPlayerEndScreenCountdownEffect(
        player = player,
        bvid = bvid,
        endScreenNextCountdownEnabled = endScreenNextCountdownEnabled,
        endScreenCountdownDismissed = endScreenCountdownDismissedState.value,
        endScreenNextVideo = endScreenNextVideo,
        isInPipMode = isInPipMode,
        playerPlaybackWorkAllowed = playerPlaybackWorkAllowed,
        lifecycleOwner = lifecycleOwner,
        playbackMinimumLifecycle = playbackMinimumLifecycle,
        onCountdownSecondsChange = { endScreenCountdownSecondsState.value = it },
    )
    val longPressSpeedLockSensitivity = remember(isFullscreen) {
        resolveLongPressSpeedLockSensitivityPolicy(isFullscreen = isFullscreen)
    }
    val isMultiTouchActiveState = remember { mutableStateOf(false) }
    val twoFingerSpeedFeedbackVisibleState = remember { mutableStateOf(false) }
    val twoFingerSpeedFeedbackRevisionState = remember { mutableIntStateOf(0) }
    val twoFingerFeedbackSpeedState = remember { mutableFloatStateOf(1.0f) }
    val hasShownHiResCompatHintLocallyState = remember {
        mutableStateOf(
            com.android.purebilibili.core.store.SettingsManager
                .getHiResLongPressCompatHintShownSync(context)
        )
    }
    val hasShownHiResCompatHint = hiResCompatHintShownPersisted || hasShownHiResCompatHintLocallyState.value
    val hasShownLongPressSpeedLockHintLocallyState = remember {
        mutableStateOf(
            com.android.purebilibili.core.store.SettingsManager
                .getLongPressSpeedLockHintShownSync(context)
        )
    }
    val showLongPressSpeedLockHintState = remember { mutableStateOf(false) }
    val longPressSpeedLockHintGenerationState = remember { mutableIntStateOf(0) }
    LaunchedEffect(hiResCompatHintShownPersisted) {
        if (hiResCompatHintShownPersisted) {
            hasShownHiResCompatHintLocallyState.value = true
        }
    }
    LaunchedEffect(twoFingerSpeedFeedbackVisibleState.value, isMultiTouchActiveState.value) {
        if (twoFingerSpeedFeedbackVisibleState.value && !isMultiTouchActiveState.value) {
            delay(900)
            twoFingerSpeedFeedbackVisibleState.value = false
        }
    }
    return VideoPlayerTransientUiState(
        jumpAheadCandidateState = jumpAheadCandidateState,
        jumpAheadGenerationState = jumpAheadGenerationState,
        showFullscreenRelatedDrawerState = showFullscreenRelatedDrawerState,
        endScreenCountdownDismissedState = endScreenCountdownDismissedState,
        endScreenCountdownSecondsState = endScreenCountdownSecondsState,
        zoomSnapHintTextState = zoomSnapHintTextState,
        zoomSnapHintGenerationState = zoomSnapHintGenerationState,
        fullscreenDrawerQueue = fullscreenDrawerQueue,
        queuedNextItem = queuedNextItem,
        endScreenNextVideo = endScreenNextVideo,
        longPressSpeedLockSensitivity = longPressSpeedLockSensitivity,
        isMultiTouchActiveState = isMultiTouchActiveState,
        twoFingerSpeedFeedbackVisibleState = twoFingerSpeedFeedbackVisibleState,
        twoFingerSpeedFeedbackRevisionState = twoFingerSpeedFeedbackRevisionState,
        twoFingerFeedbackSpeedState = twoFingerFeedbackSpeedState,
        hasShownHiResCompatHintLocallyState = hasShownHiResCompatHintLocallyState,
        hasShownHiResCompatHint = hasShownHiResCompatHint,
        hasShownLongPressSpeedLockHintLocallyState = hasShownLongPressSpeedLockHintLocallyState,
        showLongPressSpeedLockHintState = showLongPressSpeedLockHintState,
        longPressSpeedLockHintGenerationState = longPressSpeedLockHintGenerationState,
    )
}

@Stable
private class VideoPlayerPlaybackObservationState(
    val isBufferingState: MutableState<Boolean>,
    val bufferingStartedAtMsState: MutableLongState,
    val foregroundRecoveryGenerationState: MutableIntState,
    val foregroundRecoveryStartedAtMsState: MutableLongState,
    val foregroundRecoveryStartPositionMsState: MutableLongState,
    val foregroundRecoveryNeedsSurfaceState: MutableState<Boolean>,
    val hasRenderedFirstFrameSinceForegroundRecoveryState: MutableState<Boolean>,
    val observedPlaybackSpeedState: MutableFloatState,
    val observedPlayWhenReadyState: MutableState<Boolean>,
    val observedIsPlayingState: MutableState<Boolean>,
    val keepVideoPlaybackAwakeState: MutableState<Boolean>,
    val latestOnToggleFullscreenState: State<() -> Unit>,
)

@Composable
private fun rememberVideoPlayerPlaybackObservationState(
    player: androidx.media3.common.Player,
    bvid: String,
    uiState: com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState,
    isFullscreen: Boolean,
    longPressSpeedLocked: Boolean,
    lockedLongPressSpeed: Float,
    isLongPressing: Boolean,
    currentAudioQuality: Int,
    onPlaybackSpeedChange: (Float) -> Boolean,
    autoEnterFullscreenEnabled: Boolean,
    autoExitFullscreenMode: com.android.purebilibili.core.store.AutoExitFullscreenMode,
    allowPlaybackStateAutoFullscreen: Boolean,
    playbackEnds: SharedFlow<PlaybackEndResult<Pair<String, Long>>>,
    onToggleFullscreen: () -> Unit,
): VideoPlayerPlaybackObservationState {
    val isBufferingState = remember { mutableStateOf(false) }
    val bufferingStartedAtMsState = remember { mutableLongStateOf(0L) }
    val foregroundRecoveryGenerationState = remember { mutableIntStateOf(0) }
    val foregroundRecoveryStartedAtMsState = remember { mutableLongStateOf(0L) }
    val foregroundRecoveryStartPositionMsState = remember { mutableLongStateOf(0L) }
    val foregroundRecoveryNeedsSurfaceState = remember { mutableStateOf(false) }
    val hasRenderedFirstFrameSinceForegroundRecoveryState = remember { mutableStateOf(true) }
    val observedPlaybackSpeedState = remember(player) {
        mutableFloatStateOf(player.playbackParameters.speed)
    }
    val observedPlayWhenReadyState = remember(player) {
        mutableStateOf(player.playWhenReady)
    }
    val observedIsPlayingState = remember(player) {
        mutableStateOf(player.isPlaying)
    }
    val keepVideoPlaybackAwakeState = remember(player) {
        mutableStateOf(
            shouldKeepVideoPlaybackAwake(
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying,
                playbackState = player.playbackState,
            )
        )
    }
    VideoPlayerPlaybackObservationEffect(
        player = player,
        onBufferingChange = { isBufferingState.value = it },
        bufferingStartedAtMsProvider = { bufferingStartedAtMsState.longValue },
        onBufferingStartedAtMsChange = { bufferingStartedAtMsState.longValue = it },
        onObservedPlayWhenReadyChange = { observedPlayWhenReadyState.value = it },
        onObservedIsPlayingChange = { observedIsPlayingState.value = it },
        onKeepVideoPlaybackAwakeChange = { keepVideoPlaybackAwakeState.value = it },
        onObservedPlaybackSpeedChange = { observedPlaybackSpeedState.floatValue = it },
    )
    VideoPlayerSpeedSafetyEffects(
        player = player,
        observedPlaybackSpeed = observedPlaybackSpeedState.floatValue,
        longPressSpeedLocked = longPressSpeedLocked,
        lockedLongPressSpeed = lockedLongPressSpeed,
        isLongPressing = isLongPressing,
        currentAudioQuality = currentAudioQuality,
        onPlaybackSpeedChange = onPlaybackSpeedChange,
    )
    val latestOnToggleFullscreenState = rememberUpdatedState(onToggleFullscreen)
    val info = (uiState as? VideoPlaybackUiState.Success)?.info
    PlayerAutoFullscreenEffect(
        player = player,
        identity = remember(info?.bvid, info?.cid) { info?.let { it.bvid to it.cid } },
        playbackEnds = playbackEnds,
        enabled = allowPlaybackStateAutoFullscreen,
        isFullscreen = isFullscreen,
        autoEnter = autoEnterFullscreenEnabled,
        exitMode = autoExitFullscreenMode,
        entered = remember(bvid) { mutableStateOf(false) },
        onToggleFullscreen = onToggleFullscreen,
    )
    return VideoPlayerPlaybackObservationState(
        isBufferingState = isBufferingState,
        bufferingStartedAtMsState = bufferingStartedAtMsState,
        foregroundRecoveryGenerationState = foregroundRecoveryGenerationState,
        foregroundRecoveryStartedAtMsState = foregroundRecoveryStartedAtMsState,
        foregroundRecoveryStartPositionMsState = foregroundRecoveryStartPositionMsState,
        foregroundRecoveryNeedsSurfaceState = foregroundRecoveryNeedsSurfaceState,
        hasRenderedFirstFrameSinceForegroundRecoveryState = hasRenderedFirstFrameSinceForegroundRecoveryState,
        observedPlaybackSpeedState = observedPlaybackSpeedState,
        observedPlayWhenReadyState = observedPlayWhenReadyState,
        observedIsPlayingState = observedIsPlayingState,
        keepVideoPlaybackAwakeState = keepVideoPlaybackAwakeState,
        latestOnToggleFullscreenState = latestOnToggleFullscreenState,
    )
}

@Stable
private class VideoPlayerHapticsAndDrawerState(
    val haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
    val seekSceneHaptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
    val seekAdaptiveTickHaptic: () -> Unit,
    val playerRichHaptic: (com.android.purebilibili.core.ui.AppRichHapticPattern) -> Unit,
    val lockHaptic: (com.android.purebilibili.core.util.HapticType) -> Unit,
    val danmakuManager: com.android.purebilibili.feature.video.danmaku.DanmakuManager,
    val captureScreenshot: (PlayerView, Int, Int, String) -> Unit,
    val abLoopController: com.android.purebilibili.feature.video.playback.policy.PlayerAbLoopController,
    val danmakuTapCoordinates: MutableState<LayoutCoordinates?>,
    val danmakuTapEnabledState: State<Boolean>,
    val overlayDrawerHazeState: dev.chrisbanes.haze.HazeState,
    val showDanmakuPoolSheetState: MutableState<Boolean>,
    val showEndDrawerState: MutableState<Boolean>,
    val endDrawerCloseProgress: MutableFloatState,
    val endDrawerInitialTabState: MutableIntState,
    val endDrawerReservedWidthDp: Int,
    val panelViewport: PlayerPanelViewportState,
    val playerRightInWindowState: MutableIntState,
    val panelAvoidanceEnabled: Boolean,
    val endDrawerReservedWidthProvider: () -> Dp,
    val landscapeCommentReservedWidthDp: Int,
)

@Composable
private fun rememberVideoPlayerHapticsAndDrawerState(
    player: androidx.media3.exoplayer.ExoPlayer,
    uiState: com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState,
    bvid: String,
    currentSeekSessionCid: Long,
    currentPlaybackIdentity: Any?,
    currentAspectRatio: VideoAspectRatio,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    isInPipMode: Boolean,
    danmakuHostActive: Boolean,
    suppressTransientOverlaysForTransition: Boolean,
    forceCoverDuringReturnAnimation: Boolean,
    liquidGlassLayoutEnabled: Boolean,
    endDrawerRequestKey: Int,
    configuration: android.content.res.Configuration,
    landscapeCommentPanelVisible: Boolean,
    localDensity: androidx.compose.ui.unit.Density,
    isScrubbingProvider: () -> Boolean,
    onPostcardDraft: (com.android.purebilibili.feature.video.postcard.VideoPostcardDraft) -> Unit,
    onHideControls: () -> Unit,
): VideoPlayerHapticsAndDrawerState {
    val haptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)
    val seekSceneHaptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK)
    val seekAdaptiveTickHaptic = com.android.purebilibili.core.ui.rememberVelocityAdaptiveTickHaptic(
        scene = com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK,
        pattern = com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_TICK,
        minIntervalMs = com.android.purebilibili.feature.video.ui.overlay.SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS,
        crispIntervalMs = com.android.purebilibili.feature.video.ui.overlay.SEEK_ADAPTIVE_TICK_CRISP_INTERVAL_MS,
    )
    val playerRichHaptic = com.android.purebilibili.core.ui.rememberRichHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)
    val lockHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)
    val danmakuManager = rememberDanmakuManager(bvid)
    LaunchedEffect(currentAspectRatio, isFullscreen, isPortraitFullscreen, danmakuManager) {
        val effectiveAspectRatio = if (isFullscreen || isPortraitFullscreen) currentAspectRatio else VideoAspectRatio.FIT
        danmakuManager.updateMaskScaleMode(effectiveAspectRatio.toDanmakuMaskScaleMode())
    }
    val captureScreenshot = rememberVideoPlayerPostcardScreenshotAction(
        player = player,
        uiState = uiState,
        danmakuManager = danmakuManager,
        onPostcardDraft = onPostcardDraft,
    )
    val abLoopController = com.android.purebilibili.feature.video.playback.policy.rememberPlayerAbLoopController(
        player = player,
        identityKey = bvid to currentSeekSessionCid,
        isScrubbingProvider = isScrubbingProvider,
        onSeekedToA = { pointA -> danmakuManager.seekTo(pointA) },
    )
    val danmakuTapCoordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val danmakuTapEnabledState = rememberUpdatedState(
        danmakuHostActive && !isInPipMode && !suppressTransientOverlaysForTransition &&
            !forceCoverDuringReturnAnimation
    )
    val overlayDrawerHazeState = com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState()
    val showDanmakuPoolSheetState = remember { mutableStateOf(false) }
    val showEndDrawerState = remember { mutableStateOf(false) }
    val endDrawerCloseProgress = remember { mutableFloatStateOf(1f) }
    val endDrawerInitialTabState = remember { mutableIntStateOf(0) }
    VideoPlayerEndDrawerEffects(
        endDrawerRequestKey = endDrawerRequestKey,
        isFullscreen = isFullscreen,
        orientation = configuration.orientation,
        showEndDrawer = showEndDrawerState.value,
        landscapeCommentPanelVisible = landscapeCommentPanelVisible,
        onOpenEndDrawerWithDefaultTab = {
            endDrawerInitialTabState.intValue = 0
            showEndDrawerState.value = true
        },
        onDismissEndDrawer = { showEndDrawerState.value = false },
        onHideControls = onHideControls,
    )
    val endDrawerReservedWidthDp = resolveLandscapeEndDrawerReservedWidthDp(
        drawerVisible = showEndDrawerState.value,
        isFullscreen = isFullscreen,
        screenWidthDp = configuration.screenWidthDp,
    )
    val panelViewport = remember(currentPlaybackIdentity, isFullscreen, liquidGlassLayoutEnabled) {
        PlayerPanelViewportState()
    }
    val playerRightInWindowState = remember { mutableIntStateOf(0) }
    val panelAvoidanceEnabled = isFullscreen && !isPortraitFullscreen && !isInPipMode
    val endDrawerReservedWidthProvider: () -> Dp = {
        val drawerInset = endDrawerReservedWidthDp.dp *
            (1f - endDrawerCloseProgress.floatValue.coerceIn(0f, 1f))
        val panelInset = if (panelAvoidanceEnabled) {
            with(localDensity) { panelViewport.endInsetPx(playerRightInWindowState.intValue).toDp() }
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
    return VideoPlayerHapticsAndDrawerState(
        haptic = haptic,
        seekSceneHaptic = seekSceneHaptic,
        seekAdaptiveTickHaptic = seekAdaptiveTickHaptic,
        playerRichHaptic = playerRichHaptic,
        lockHaptic = lockHaptic,
        danmakuManager = danmakuManager,
        captureScreenshot = captureScreenshot,
        abLoopController = abLoopController,
        danmakuTapCoordinates = danmakuTapCoordinates,
        danmakuTapEnabledState = danmakuTapEnabledState,
        overlayDrawerHazeState = overlayDrawerHazeState,
        showDanmakuPoolSheetState = showDanmakuPoolSheetState,
        showEndDrawerState = showEndDrawerState,
        endDrawerCloseProgress = endDrawerCloseProgress,
        endDrawerInitialTabState = endDrawerInitialTabState,
        endDrawerReservedWidthDp = endDrawerReservedWidthDp,
        panelViewport = panelViewport,
        playerRightInWindowState = playerRightInWindowState,
        panelAvoidanceEnabled = panelAvoidanceEnabled,
        endDrawerReservedWidthProvider = endDrawerReservedWidthProvider,
        landscapeCommentReservedWidthDp = landscapeCommentReservedWidthDp,
    )
}

@Composable
private fun rememberSectionInteractionSettings(
    context: android.content.Context,
    lifecycleOwner: LifecycleOwner,
): State<PlayerInteractionSettings> {
    val initialPlayerInteractionSettings = remember(context) {
        com.android.purebilibili.core.store.PlayerInteractionSettings(
            videoPageStoryEnabled = false,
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
            longPressSpeedHintStyle = com.android.purebilibili.core.store.SettingsManager
                .getLongPressSpeedHintStyleSync(context),
            longPressSpeedHintScale = com.android.purebilibili.core.store.SettingsManager
                .getLongPressSpeedHintScaleSync(context),
            longPressSpeedHintAlpha = com.android.purebilibili.core.store.SettingsManager
                .getLongPressSpeedHintAlphaSync(context),
            hiResLongPressCompatHintShown = com.android.purebilibili.core.store.SettingsManager
                .getHiResLongPressCompatHintShownSync(context)
        )
    }
    return remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getPlayerInteractionSettings(context)
    }.collectAsStateWithLifecycle(
        initialValue = initialPlayerInteractionSettings,
        lifecycle = lifecycleOwner.lifecycle,
    )
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun BoxScope.VideoPlayerSectionInteractiveAndSuccessStage(
    context: Context,
    scope: kotlinx.coroutines.CoroutineScope,
    settingsScope: kotlinx.coroutines.CoroutineScope,
    localDensity: androidx.compose.ui.unit.Density,
    configuration: android.content.res.Configuration,
    adaptiveInfo: com.android.purebilibili.core.util.AppWindowAdaptiveInfo,
    audioManager: AudioManager,
    state: VideoPlayerSectionState,
    actions: VideoPlayerSectionActions,
    uiState: VideoPlaybackUiState,
    playerInteractionSettings: PlayerInteractionSettings,
    playerInsightMode: com.android.purebilibili.core.store.player.PlayerSettingsStore.PlayerInsightMode,
    playbackCompletionBehavior: com.android.purebilibili.core.store.PlaybackCompletionBehavior,
    uiLayoutWidthDp: Int,
    uiLayoutPolicy: VideoPlayerUiLayoutPolicy,
    tabletopMediaModifier: Modifier,
    tabletopPlayback: Boolean,
    playerTopInWindowPx: Int,
    playerHostSizePx: IntSize,
    pageGlassSupported: Boolean,
    pageBackdropCapture: PlayerPageBackdropCapture,
    playerVisualWorkActive: Boolean,
    hasPlayedCurrentMedia: Boolean,
    coverLayerZIndex: Float,
    pbpRidgeSamples: List<PbpRidgeSample>,
    fullscreenDrawerVideos: List<com.android.purebilibili.data.model.response.RelatedVideo>,
    twoFingerSpeedMode: TwoFingerSpeedGestureMode,
    gestureMotionSpec: VideoGestureMotionSpec,
    aspectRatioSession: com.android.purebilibili.feature.video.ui.components.PlayerAspectRatioSession,
    currentAspectRatioState: MutableState<VideoAspectRatio>,
    isFlippedHorizontalState: MutableState<Boolean>,
    isFlippedVerticalState: MutableState<Boolean>,
    navigationHdrSurfaceRequired: Boolean,
    effectiveFlippedHorizontal: Boolean,
    effectiveFlippedVertical: Boolean,
    showControlsState: MutableState<Boolean>,
    isScreenLockedState: MutableState<Boolean>,
    measuredPlayerViewportSize: MutableState<IntSize>,
    measuredBottomControlsHeightPxState: androidx.compose.runtime.MutableIntState,
    persistentChapterBarHeightPxState: androidx.compose.runtime.MutableIntState,
    seekFeedbackGeneration: Long,
    seekFeedbackVisibleState: MutableState<Boolean>,
    seekFeedbackText: String?,
    sharedSeekSessionState: MutableState<com.android.purebilibili.feature.video.playback.session.PlaybackSeekSessionState>,
    seekSliderMoving: Boolean,
    pendingSeekPosition: Long?,
    longPressSlideSession: LongPressSlideSpeedSessionState,
    longPressSpeedHintDismissedState: MutableState<Boolean>,
    pendingPostcardHintDraftState: MutableState<com.android.purebilibili.feature.video.postcard.VideoPostcardDraft?>,
    miniPlayerManagerForOverlay: MiniPlayerManager,
    playerViewProvider: () -> PlayerView?,
    videoSizeState: Pair<Int, Int>,
    hapticsAndDrawerState: VideoPlayerHapticsAndDrawerState,
    dragGestureState: VideoPlayerDragGestureState,
    longPressGestureState: VideoPlayerLongPressGestureState,
    transientUiState: VideoPlayerTransientUiState,
    playbackObservationState: VideoPlayerPlaybackObservationState,
    danmakuRuntime: VideoPlayerDanmakuRuntime,
    manualStartState: VideoPlayerManualStartState,
    revealState: VideoPlayerRevealAndSurfaceState,
    anime4kRuntime: VideoPlayerAnime4kRuntime,
    anime4kConfig: Anime4KConfig,
    anime4kPluginInfo: com.android.purebilibili.core.plugin.PluginInfo?,
    anime4kPlugin: VideoEnhancementPluginApi?,
    zoomController: VideoPlayerZoomController,
    commitExplicitSeek: (Long, Boolean) -> Unit,
    finishLongPressSpeedGesture: () -> Unit,
    applyExplicitPlaybackSpeedChange: (Float) -> Unit,
    showPlayerFeedback: (String) -> Unit,
    onCopyPlaybackReport: () -> Unit,
) {
    val playerState = state.playerState
    val isInPipMode = state.isInPipMode
    val gestureMode = dragGestureState.gestureMode.value
    val isGestureVisible = dragGestureState.isGestureVisible.value
    val isBuffering = playbackObservationState.isBufferingState.value
    val observedPlayWhenReady = playbackObservationState.observedPlayWhenReadyState.value
    val observedIsPlaying = playbackObservationState.observedIsPlayingState.value

    val subtitleControls = rememberVideoPlayerSubtitleControls(
        uiState = uiState,
        bvid = state.bvid,
        player = playerState.player,
        audioManager = audioManager,
        uiLayoutWidthDp = uiLayoutWidthDp,
        subtitleAutoPreference = playerInteractionSettings.subtitleAutoPreference,
        subtitleDisplayModePreferenceOverride = state.subtitleDisplayModePreferenceOverride,
        onSubtitleDisplayModePreferenceOverrideChange = actions.onSubtitleDisplayModePreferenceOverrideChange,
        positionLocked = playerInteractionSettings.subtitlePositionLocked,
    )

    // 🖼️ [修复] 手势指示器：仅在亮度/音量/Seek 模式显示，避免上滑全屏时误显示亮度图标
    val shouldShowGestureIndicator = isGestureVisible &&
        !isInPipMode &&
        (gestureMode == VideoGestureMode.Seek ||
            gestureMode == VideoGestureMode.Brightness ||
            gestureMode == VideoGestureMode.Volume)
    val shouldShowSeekIndicator = shouldShowGestureIndicator && gestureMode == VideoGestureMode.Seek
    val shouldShowLevelIndicator = shouldShowGestureIndicator &&
        (gestureMode == VideoGestureMode.Brightness || gestureMode == VideoGestureMode.Volume)

    val manualStartPending = manualStartState.manualStartPending
    val keepCoverForManualStart = manualStartState.keepCoverForManualStart
    val mediaSourceFailed = manualStartState.mediaSourceFailed
    val loadFailed = manualStartState.loadFailed
    val sourceRefreshError = manualStartState.sourceRefreshError
    val isFirstFrameRendered = revealState.isFirstFrameRenderedState.value
    val endScreenNextCountdownEnabled = com.android.purebilibili.core.store.shouldShowBottomRightEndScreenCountdown(
        playerInteractionSettings.endScreenNextPromptMode
    )

    VideoPlayerInteractiveFeedbackOverlays(
        context = context,
        settingsScope = settingsScope,
        state = state,
        actions = actions,
        uiState = uiState,
        tabletopMediaModifier = tabletopMediaModifier,
        tabletopPlayback = tabletopPlayback,
        pageGlassSupported = pageGlassSupported,
        pageBackdropCapture = pageBackdropCapture,
        subtitleControls = subtitleControls,
        playerInteractionSettings = playerInteractionSettings,
        showControls = showControlsState.value,
        showControlsState = showControlsState,
        endDrawerReservedWidthProvider = hapticsAndDrawerState.endDrawerReservedWidthProvider,
        measuredPlayerViewportSize = measuredPlayerViewportSize,
        measuredBottomControlsHeightPx = measuredBottomControlsHeightPxState.intValue,
        persistentChapterBarHeightPx = persistentChapterBarHeightPxState.intValue,
        shouldShowSeekIndicator = shouldShowSeekIndicator,
        shouldShowLevelIndicator = shouldShowLevelIndicator,
        seekTargetTimeProvider = { dragGestureState.seekTargetTime.value },
        startPositionProvider = { dragGestureState.startPosition.value },
        gestureMode = gestureMode,
        gesturePercentProvider = { dragGestureState.gesturePercent.value },
        isScreenLocked = isScreenLockedState.value,
        isGestureVisible = isGestureVisible,
        swipeToFullscreenHintFractionProvider = { dragGestureState.swipeToFullscreenHintFraction.value },
        seekCancelPending = dragGestureState.seekCancelPending.value,
        seekFeedbackGeneration = seekFeedbackGeneration,
        seekFeedbackVisible = seekFeedbackVisibleState.value,
        seekFeedbackText = seekFeedbackText,
        onHideSeekFeedback = { seekFeedbackVisibleState.value = false },
        gestureMotionSpec = gestureMotionSpec,
        uiLayoutPolicy = uiLayoutPolicy,
        jumpAheadCandidate = transientUiState.jumpAheadCandidateState.value,
        jumpAheadGeneration = transientUiState.jumpAheadGenerationState.value,
        doubleTapJumpAheadEnabled = playerInteractionSettings.doubleTapJumpAheadEnabled,
        seekSceneHaptic = hapticsAndDrawerState.seekSceneHaptic,
        commitExplicitSeek = { commitExplicitSeek(it, false) },
        onClearJumpAheadCandidate = { transientUiState.jumpAheadCandidateState.value = null },
        hasBottomCenterHintSpace = (state.viewportWidthDpOverride ?: configuration.screenWidthDp) >= 560,
        fullscreenSwipeUpMoreEnabled = playerInteractionSettings.fullscreenSwipeUpMoreEnabled,
        showFullscreenRelatedDrawer = transientUiState.showFullscreenRelatedDrawerState.value,
        onShowFullscreenRelatedDrawerChange = { transientUiState.showFullscreenRelatedDrawerState.value = it },
        playbackCompletionBehavior = playbackCompletionBehavior,
        endScreenNextCountdownEnabled = endScreenNextCountdownEnabled,
        endScreenCountdownDismissed = transientUiState.endScreenCountdownDismissedState.value,
        onDismissEndScreenCountdown = { transientUiState.endScreenCountdownDismissedState.value = true },
        endScreenNextVideo = transientUiState.endScreenNextVideo,
        endScreenCountdownSeconds = transientUiState.endScreenCountdownSecondsState.value,
        queuedNextItem = transientUiState.queuedNextItem,
        fullscreenDrawerVideos = fullscreenDrawerVideos,
        fullscreenDrawerQueue = transientUiState.fullscreenDrawerQueue,
        twoFingerSpeedFeedbackVisible = transientUiState.twoFingerSpeedFeedbackVisibleState.value,
        twoFingerFeedbackSpeed = transientUiState.twoFingerFeedbackSpeedState.value,
        twoFingerSpeedMode = twoFingerSpeedMode,
        overlayDrawerHazeState = hapticsAndDrawerState.overlayDrawerHazeState,
        zoomSnapHintText = transientUiState.zoomSnapHintTextState.value,
        isMultiTouchActive = transientUiState.isMultiTouchActiveState.value,
        scaleProvider = { zoomController.scaleState.value },
        pinchZoomSnapAndBadgeEnabled = playerInteractionSettings.pinchZoomSnapAndBadgeEnabled,
        onRestorePicture = {
            zoomController.cancelSettle()
            zoomController.scaleState.value = 1f
            zoomController.panXState.value = 0f
            zoomController.panYState.value = 0f
            transientUiState.zoomSnapHintTextState.value = null
        },
        longPressSpeedLockEnabled = playerInteractionSettings.longPressSpeedLockEnabled,
        isLongPressing = longPressGestureState.isLongPressing.value,
        longPressSpeedLocked = longPressGestureState.longPressSpeedLocked.value,
        longPressSpeedLockSensitivity = transientUiState.longPressSpeedLockSensitivity,
        longPressSpeedHintDismissed = longPressSpeedHintDismissedState.value,
        longPressSpeedHintHidden = playerInteractionSettings.longPressSpeedHintHidden,
        longPressSpeedHintStyle = playerInteractionSettings.longPressSpeedHintStyle,
        longPressSlideSession = longPressSlideSession,
        effectiveLongPressSpeedProvider = { longPressGestureState.effectiveLongPressSpeed.value },
        longPressSpeedHintScale = playerInteractionSettings.longPressSpeedHintScale,
        longPressSpeedHintAlpha = playerInteractionSettings.longPressSpeedHintAlpha,
        longPressSpeedHintCloseEnabled = playerInteractionSettings.longPressSpeedHintCloseEnabled,
        longPressSpeedSlideMode = playerInteractionSettings.longPressSpeedSlideMode,
        onDismissLongPressSpeedHint = { longPressSpeedHintDismissedState.value = true },
        showLongPressSpeedLockHint = transientUiState.showLongPressSpeedLockHintState.value,
        onEnableLongPressSpeedLock = {
            transientUiState.showLongPressSpeedLockHintState.value = false
            transientUiState.hasShownLongPressSpeedLockHintLocallyState.value = true
            settingsScope.launch {
                com.android.purebilibili.core.store.SettingsManager
                    .setLongPressSpeedLockEnabled(context, true)
                com.android.purebilibili.core.store.SettingsManager
                    .setLongPressSpeedLockHintShown(context, true)
            }
        },
        onDismissLongPressSpeedLockForever = {
            transientUiState.showLongPressSpeedLockHintState.value = false
            transientUiState.hasShownLongPressSpeedLockHintLocallyState.value = true
            finishLongPressSpeedGesture()
            settingsScope.launch {
                com.android.purebilibili.core.store.SettingsManager
                    .setLongPressSpeedLockHintShown(context, true)
            }
        },
    )

    val startupOverlaysAllowed = !isInPipMode && !state.forceCoverOnly && !state.liveBackPreview &&
        !state.suppressTransientOverlaysForTransition
    val waitingForStartup = manualStartPending || (!keepCoverForManualStart &&
        (uiState is VideoPlaybackUiState.Loading || (isBuffering && observedPlayWhenReady)))
    val startupLoadingCandidate = playerVisualWorkActive && startupOverlaysAllowed &&
        !hasPlayedCurrentMedia && !observedIsPlaying &&
        !(playerState.player.isPlaying && isFirstFrameRendered) &&
        !mediaSourceFailed && waitingForStartup
    VideoPlayerStartupStatus(
        player = playerState.player,
        overlaysAllowed = startupOverlaysAllowed,
        playerVisualWorkActive = playerVisualWorkActive,
        startupLoadingCandidate = startupLoadingCandidate,
        manualStartPending = manualStartPending,
        isBuffering = isBuffering,
        mediaSourceFailed = mediaSourceFailed,
        loadFailed = loadFailed,
        contentTopInset = state.contentTopInset,
        coverLayerZIndex = coverLayerZIndex,
        onRetry = actions.onReloadVideo.takeUnless { sourceRefreshError?.canRetry == false },
        onCopyPlaybackReport = onCopyPlaybackReport,
    )

    if (uiState is VideoPlaybackUiState.Success && !isInPipMode) {
        VideoPlayerSectionSuccessOverlay(
            state = state,
            actions = actions,
            uiState = uiState,
            runtime = VideoPlayerSuccessOverlayRuntime(
                videoPageStoryEnabled = playerInteractionSettings.videoPageStoryEnabled,
                context = context,
                scope = scope,
                settingsScope = settingsScope,
                localDensity = localDensity,
                configuration = configuration,
                adaptiveInfo = adaptiveInfo,
                playerInsightMode = playerInsightMode,
                measuredPlayerViewportSize = measuredPlayerViewportSize,
                playerHostSizePx = playerHostSizePx,
                uiLayoutWidthDp = uiLayoutWidthDp,
                showControls = showControlsState.value,
                onShowControlsChange = { showControlsState.value = it },
                isScreenLocked = isScreenLockedState.value,
                onScreenLockedChange = { isScreenLockedState.value = it },
                gestureMode = gestureMode,
                pendingSeekPosition = pendingSeekPosition,
                isBuffering = isBuffering,
                startupLoadingCandidate = startupLoadingCandidate,
                isFirstFrameRendered = isFirstFrameRendered,
                danmakuEnabled = danmakuRuntime.danmakuEnabled,
                danmakuSettings = danmakuRuntime.danmakuSettings,
                danmakuFullscreenPanelWidthMode = danmakuRuntime.danmakuFullscreenPanelWidthMode,
                activeDanmakuScope = danmakuRuntime.activeDanmakuScope,
                danmakuManager = hapticsAndDrawerState.danmakuManager,
                currentAspectRatio = currentAspectRatioState.value,
                onCurrentAspectRatioChange = { currentAspectRatioState.value = it },
                aspectRatioSession = aspectRatioSession,
                effectiveFlippedHorizontal = effectiveFlippedHorizontal,
                effectiveFlippedVertical = effectiveFlippedVertical,
                navigationHdrSurfaceRequired = navigationHdrSurfaceRequired,
                onToggleFlipHorizontal = { isFlippedHorizontalState.value = !isFlippedHorizontalState.value },
                onToggleFlipVertical = { isFlippedVerticalState.value = !isFlippedVerticalState.value },
                scale = zoomController.scaleState.value,
                onVideoScaleChange = { nextScale ->
                    val clamped = nextScale.coerceIn(0.5f, 2.0f)
                    zoomController.scaleState.value = clamped
                    if (kotlin.math.abs(clamped - 1f) < 0.01f) {
                        zoomController.scaleState.value = 1f
                        zoomController.panXState.value = 0f
                        zoomController.panYState.value = 0f
                    }
                },
                subtitleControls = subtitleControls,
                abLoopController = hapticsAndDrawerState.abLoopController,
                pbpRidgeSamples = pbpRidgeSamples,
                seekSliderMoving = seekSliderMoving,
                isLongPressing = longPressGestureState.isLongPressing.value,
                longPressSpeedLocked = longPressGestureState.longPressSpeedLocked.value,
                sharedSeekSessionState = sharedSeekSessionState,
                commitExplicitSeek = commitExplicitSeek,
                videoEnhancementEnabled = anime4kRuntime.videoEnhancementEnabled,
                anime4kGlesAvailable = anime4kRuntime.glesAvailable,
                anime4kBypassReason = anime4kRuntime.bypassReason,
                anime4kConfig = anime4kConfig,
                anime4kPluginInfo = anime4kPluginInfo,
                anime4kPlugin = anime4kPlugin,
                onAnime4kToggle = { enabled ->
                    anime4kRuntime.pipelineFailedState.value = false
                    anime4kRuntime.sessionOverrideState.value = enabled
                },
                showEndDrawer = hapticsAndDrawerState.showEndDrawerState.value,
                endDrawerInitialTab = hapticsAndDrawerState.endDrawerInitialTabState.value,
                endDrawerReservedWidthDp = hapticsAndDrawerState.endDrawerReservedWidthDp,
                endDrawerCloseProgress = hapticsAndDrawerState.endDrawerCloseProgress,
                endDrawerReservedWidthProvider = hapticsAndDrawerState.endDrawerReservedWidthProvider,
                onShowEndDrawer = { initialTab ->
                    hapticsAndDrawerState.endDrawerInitialTabState.value = initialTab
                    hapticsAndDrawerState.showEndDrawerState.value = true
                },
                onDismissEndDrawer = { hapticsAndDrawerState.showEndDrawerState.value = false },
                overlayDrawerHazeState = hapticsAndDrawerState.overlayDrawerHazeState,
                lockHaptic = hapticsAndDrawerState.lockHaptic,
                onBottomControlsSizeChanged = { measuredBottomControlsHeightPxState.intValue = it },
                onPersistentChapterBarHeightChanged = { persistentChapterBarHeightPxState.intValue = it },
                showPlayerFeedback = showPlayerFeedback,
                playerViewProvider = playerViewProvider,
                videoSizeState = videoSizeState,
                captureScreenshot = hapticsAndDrawerState.captureScreenshot,
                applyExplicitPlaybackSpeedChange = applyExplicitPlaybackSpeedChange,
                showDanmakuPoolSheet = hapticsAndDrawerState.showDanmakuPoolSheetState.value,
                onShowDanmakuPoolSheetChange = { hapticsAndDrawerState.showDanmakuPoolSheetState.value = it },
                tabletopPlayback = tabletopPlayback,
                playerTopInWindowPx = playerTopInWindowPx,
                panelViewport = hapticsAndDrawerState.panelViewport,
                panelAvoidanceEnabled = hapticsAndDrawerState.panelAvoidanceEnabled,
                shouldShowLevelIndicator = shouldShowLevelIndicator,
                pageBackdropCapture = pageBackdropCapture,
                pendingPostcardHintDraft = pendingPostcardHintDraftState.value,
                onClearPendingPostcardHint = { pendingPostcardHintDraftState.value = null },
                miniPlayerManagerForOverlay = miniPlayerManagerForOverlay,
            ),
        )
    }
}
